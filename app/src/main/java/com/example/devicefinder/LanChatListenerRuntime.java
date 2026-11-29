package com.example.devicefinder;

import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Path-keyed ownership boundary for LAN chat UDP listeners.
 *
 * This class owns registration epochs, not threads or socket closing: callers create/bind
 * sockets and stop receive loops outside this monitor. A lease is immutable and identifies
 * exactly one path/socket/generation tuple. Removing an old lease can never remove a replacement.
 *
 * The stable single-path case has no worker, timer, polling, or background activity here.
 */
public final class LanChatListenerRuntime {
    public static final class Lease {
        public final String pathFingerprint;
        public final DatagramSocket socket;
        /** @deprecated use pathVersion for path-scoped lifecycle. */
        @Deprecated public final long generation;
        /** Unique concrete Lease identity; unlike Path Generation, changes on resource replacement. */
        public final long resourceLeaseId;
        public final LanPathVersion pathVersion;
        public final LanChatPathRegistry.Listener registryListener;
        /** Same object reference held by the Instance and Registry Listener. */
        public final LanPathResourceOwner resourceOwner;

        private Lease(String path, DatagramSocket socket, long generation, long resourceLeaseId,
                LanPathVersion pathVersion, LanPathResourceOwner resourceOwner,
                LanChatPathRegistry.Listener registryListener) {
            this.pathFingerprint = path;
            this.socket = socket;
            this.generation = generation;
            this.resourceLeaseId = resourceLeaseId;
            this.pathVersion = pathVersion;
            this.resourceOwner = resourceOwner;
            this.registryListener = registryListener;
        }

        public boolean isSocketUsable() {
            return socket != null && !socket.isClosed() && socket.isBound();
        }
    }

    private final LanChatPathRegistry registry;
    private final Map<String, Lease> leases = new HashMap<>();
    private long nextResourceLeaseId = 0L;
    // Socket identity is the receive/dispatch ingress key; lookup stays O(1) and never scans paths.
    private final Map<DatagramSocket, Lease> leasesBySocket = new IdentityHashMap<>();
    // Receive-loop owners are keyed independently from socket leases. This lets lifecycle
    // code coordinate worker identity without putting blocking close/join operations here.
    private final Map<String, LanChatListenerInstance> instances = new HashMap<>();

    public LanChatListenerRuntime(LanChatPathRegistry registry) {
        if (registry == null) throw new IllegalArgumentException("Path registry is required");
        this.registry = registry;
    }

    /** Register only after the caller has successfully bound the socket to this exact path. */
    public synchronized Lease register(String pathFingerprint, DatagramSocket socket,
            long generation) {
        if (pathFingerprint == null || pathFingerprint.trim().isEmpty()
                || socket == null || socket.isClosed() || !socket.isBound() || generation < 0L) {
            throw new IllegalArgumentException("A bound socket, path and valid generation are required");
        }
        ensureSocketAvailable(pathFingerprint, socket);
        long resourceLeaseId = allocateResourceLeaseId();
        LanChatPathRegistry.Listener registered =
                registry.registerListener(pathFingerprint, socket, generation);
        Lease lease = new Lease(pathFingerprint, socket, generation, resourceLeaseId, null, null, registered);
        publishLease(lease);
        return lease;
    }

    /** Preferred registration API carrying the complete Service Epoch + Path Generation. */
    public synchronized Lease register(String pathFingerprint, DatagramSocket socket,
            LanPathVersion pathVersion) {
        return register(pathFingerprint, socket, pathVersion, null);
    }

    /** Register a concrete Chat listener using the one owner shared by all three ownership layers. */
    public synchronized Lease register(String pathFingerprint, DatagramSocket socket,
            LanPathVersion pathVersion, LanPathResourceOwner resourceOwner) {
        if (pathFingerprint == null || pathFingerprint.trim().isEmpty()
                || socket == null || socket.isClosed() || !socket.isBound()
                || pathVersion == null
                || (resourceOwner != null && (!pathVersion.equals(resourceOwner.pathVersion())
                    || !resourceOwner.isActive()))) {
            throw new IllegalArgumentException("A bound socket, path, path version and matching owner are required");
        }
        ensureSocketAvailable(pathFingerprint, socket);
        long resourceLeaseId = allocateResourceLeaseId();
        LanChatPathRegistry.Listener registered =
                registry.registerListener(pathFingerprint, socket, pathVersion, resourceOwner);
        Lease lease = new Lease(pathFingerprint, socket, pathVersion.pathGeneration,
                resourceLeaseId, pathVersion, resourceOwner, registered);
        publishLease(lease);
        return lease;
    }

    private long allocateResourceLeaseId() {
        if (nextResourceLeaseId == Long.MAX_VALUE) {
            throw new IllegalStateException("Chat resource Lease identity space exhausted");
        }
        return ++nextResourceLeaseId;
    }

    private void ensureSocketAvailable(String pathFingerprint, DatagramSocket socket) {
        Lease indexed = leasesBySocket.get(socket);
        if (indexed != null && !pathFingerprint.equals(indexed.pathFingerprint)) {
            throw new IllegalArgumentException("A UDP socket cannot be leased by multiple paths");
        }
    }

    /** Publish the path and socket indexes together under this runtime monitor. */
    private void publishLease(Lease lease) {
        Lease previous = leases.put(lease.pathFingerprint, lease);
        if (previous != null && previous.socket != lease.socket
                && leasesBySocket.get(previous.socket) == previous) {
            leasesBySocket.remove(previous.socket);
        }
        leasesBySocket.put(lease.socket, lease);
    }

    /** O(1), identity-based ingress lookup; no listener or peer enumeration. */
    public synchronized Lease getBySocket(DatagramSocket socket) {
        return socket == null ? null : leasesBySocket.get(socket);
    }

    /**
     * Compare-and-remove the exact lease. Socket closing and receive-thread joining must happen
     * outside this monitor to avoid blocking path registration or other listener teardown.
     */
    public synchronized boolean remove(Lease expected) {
        if (expected == null || leases.get(expected.pathFingerprint) != expected) return false;
        boolean removed = expected.pathVersion == null
                ? registry.removeListener(expected.pathFingerprint, expected.socket,
                        expected.generation)
                : registry.removeListener(expected.pathFingerprint, expected.socket,
                        expected.pathVersion, expected.resourceOwner);
        // Another lifecycle event may already have invalidated this exact lease in the
        // underlying registry. Retire our local owner record either way; never retain a
        // dead lease merely because path invalidation won the race.
        leases.remove(expected.pathFingerprint);
        if (leasesBySocket.get(expected.socket) == expected) {
            leasesBySocket.remove(expected.socket);
        }
        return removed;
    }

    public synchronized boolean isCurrent(Lease lease) {
        return lease != null && leases.get(lease.pathFingerprint) == lease
                && leasesBySocket.get(lease.socket) == lease
                && lease.isSocketUsable()
                && registry.getListener(lease.pathFingerprint) == lease.registryListener
                && (lease.pathVersion == null
                    || lease.pathVersion.equals(lease.registryListener.pathVersion))
                && lease.resourceOwner == lease.registryListener.resourceOwner
                && (lease.resourceOwner == null || lease.resourceOwner.isActive());
    }

    public synchronized Lease get(String pathFingerprint) {
        return leases.get(pathFingerprint);
    }

    /** Snapshot is allocated only for lifecycle/diagnostic operations, never per packet. */
    public synchronized List<Lease> snapshot() {
        if (leases.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableList(new ArrayList<>(leases.values()));
    }

    /** Claim one receive-loop owner for a path; caller creates/starts its worker outside this monitor. */
    public synchronized boolean installInstance(LanChatListenerInstance instance) {
        if (instance == null || instance.pathFingerprint == null
                || instance.pathFingerprint.trim().isEmpty()
                || (instance.resourceOwner != null && !instance.resourceOwner.isActive())) return false;
        if (instances.containsKey(instance.pathFingerprint)) return false;
        instances.put(instance.pathFingerprint, instance);
        return true;
    }

    /** Compare-and-remove by object identity so an old worker cannot remove its replacement. */
    public synchronized boolean removeInstance(LanChatListenerInstance expected) {
        if (expected == null || expected.pathFingerprint == null
                || instances.get(expected.pathFingerprint) != expected) return false;
        instances.remove(expected.pathFingerprint);
        return true;
    }

    public synchronized LanChatListenerInstance getInstance(String pathFingerprint) {
        return instances.get(pathFingerprint);
    }

    /** Immutable lifecycle snapshot; never called from a packet-processing fast path. */
    public synchronized List<LanChatListenerInstance> instanceSnapshot() {
        if (instances.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableList(new ArrayList<>(instances.values()));
    }

    public synchronized int instanceCount() {
        return instances.size();
    }

    public synchronized int listenerCount() {
        return leases.size();
    }
}
