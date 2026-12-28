package com.example.devicefinder;

import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe ownership table for independent STA/AP chat listeners and authenticated peer
 * endpoints. Fingerprints isolate paths; they are diagnostic keys, never authentication.
 * Listener and route removal is path-scoped. A stale listener can only remove itself.
 */
public final class LanChatPathRegistry {
    public static final class Listener {
        public final String pathFingerprint;
        public final LanChatListenerKey listenerKey;
        public final LanChatListenerKey.Role role;
        public final DatagramSocket socket;
        /** @deprecated use pathVersion for path-scoped lifecycle. */
        @Deprecated public final long generation;
        public final LanPathVersion pathVersion;
        /** Same object reference held by the Instance and Runtime Lease. */
        public final LanPathResourceOwner resourceOwner;
        private Listener(LanChatListenerKey key, DatagramSocket socket, long generation,
                LanPathVersion pathVersion, LanPathResourceOwner resourceOwner) {
            this.pathFingerprint = key.pathFingerprint; this.listenerKey = key; this.role = key.role;
            this.socket = socket; this.generation = generation;
            this.pathVersion = pathVersion; this.resourceOwner = resourceOwner;
        }
        public boolean isUsable() {
            return socket != null && !socket.isClosed() && socket.isBound()
                    && (resourceOwner == null || resourceOwner.isActive());
        }
    }

    public static final class PeerRoute {
        public final String peerId;
        public final String pathFingerprint;
        public final InetSocketAddress endpoint;
        public final long verifiedAtMs;
        public final long expiresAtMs;
        public final long listenerGeneration;
        public final long observationSequence;
        // A failed outbound UDP send suppresses future dispatch selection, but does not
        // erase authenticated ingress/ACK authority on this still-current Listener lease.
        private boolean dispatchSuppressed;
        private PeerRoute(String peer, String path, InetSocketAddress endpoint,
                long verifiedAt, long expiresAt, long listenerGeneration,
                long observationSequence) {
            this.peerId = peer; this.pathFingerprint = path; this.endpoint = endpoint;
            this.verifiedAtMs = verifiedAt; this.expiresAtMs = expiresAt;
            this.listenerGeneration = listenerGeneration;
            this.observationSequence = observationSequence;
        }
    }

    /** Immutable route + exact listener epoch captured under the registry lock. */
    public static final class RouteBinding {
        public final PeerRoute route;
        public final Listener listener;
        public final LanPathVersion pathVersion;
        private RouteBinding(PeerRoute route, Listener listener) {
            this.route = route;
            this.listener = listener;
            this.pathVersion = listener == null ? null : listener.pathVersion;
        }
        public boolean isCurrentAndUsable() {
            return listener != null && listener.isUsable()
                    && route != null
                    && route.pathFingerprint.equals(listener.pathFingerprint)
                    && route.listenerGeneration == listener.generation;
        }
    }

    private final Map<LanChatListenerKey, Listener> listeners = new HashMap<>();
    private final Map<String, Map<String, PeerRoute>> routes = new HashMap<>();
    private static final int MAX_OBSERVATION_PEERS = 2048;
    private final Map<String, Map<String, Long>> latestObservationSequences =
            new java.util.LinkedHashMap<>();
    // Invalidates every outstanding challenge when bounded watermark eviction occurs.
    private long observationEvictionGeneration = 0L;

    public synchronized long getObservationEvictionGeneration() {
        return observationEvictionGeneration;
    }

    private static void requireKey(String value, String label) {
        if (value == null || value.trim().isEmpty())
            throw new IllegalArgumentException(label + " is required");
    }

    public synchronized Listener registerListener(String path, DatagramSocket socket,
            long generation) {
        return registerListener(path, LanChatListenerKey.Role.UNICAST, socket, generation);
    }

    public synchronized Listener registerListener(String path, LanChatListenerKey.Role role,
            DatagramSocket socket, long generation) {
        LanChatListenerKey key = new LanChatListenerKey(path, role);
        if (socket == null || socket.isClosed() || !socket.isBound() || generation < 0L)
            throw new IllegalArgumentException("Listener must be open, bound, and have a valid generation");
        Listener previous = listeners.get(key);
        if (previous != null && (previous.socket != socket || previous.generation != generation
                || previous.resourceOwner != null)) {
            if (role == LanChatListenerKey.Role.UNICAST) removeRoutesForPath(path);
        }
        Listener value = new Listener(key, socket, generation, null, null);
        listeners.put(key, value);
        return value;
    }

    /** Preferred registration API carrying the complete Service Epoch + Path Generation. */
    public synchronized Listener registerListener(String path, DatagramSocket socket,
            LanPathVersion pathVersion) {
        return registerListener(path, LanChatListenerKey.Role.UNICAST, socket, pathVersion, null);
    }

    public synchronized Listener registerListener(String path, LanChatListenerKey.Role role,
            DatagramSocket socket, LanPathVersion pathVersion) {
        return registerListener(path, role, socket, pathVersion, null);
    }

    /** Register the exact resource incarnation shared with the Chat Instance and Runtime Lease. */
    public synchronized Listener registerListener(String path, DatagramSocket socket,
            LanPathVersion pathVersion, LanPathResourceOwner resourceOwner) {
        return registerListener(path, LanChatListenerKey.Role.UNICAST, socket, pathVersion, resourceOwner);
    }

    public synchronized Listener registerListener(String path, LanChatListenerKey.Role role,
            DatagramSocket socket, LanPathVersion pathVersion, LanPathResourceOwner resourceOwner) {
        LanChatListenerKey key = new LanChatListenerKey(path, role);
        if (socket == null || socket.isClosed() || !socket.isBound() || pathVersion == null
                || (resourceOwner != null && (!pathVersion.equals(resourceOwner.pathVersion()) || !resourceOwner.isActive())))
            throw new IllegalArgumentException("Listener must be bound and have a matching path version/owner");
        Listener previous = listeners.get(key);
        if (previous != null && (previous.socket != socket
                || !pathVersion.equals(previous.pathVersion)
                || previous.resourceOwner != resourceOwner)) {
            if (role == LanChatListenerKey.Role.UNICAST) removeRoutesForPath(path);
        }
        Listener value = new Listener(key, socket, pathVersion.pathGeneration, pathVersion, resourceOwner);
        listeners.put(key, value);
        return value;
    }

    /** Compatibility overload; lifecycle owners should also supply their generation. */
    public synchronized boolean removeListener(String path, DatagramSocket expectedSocket) {
        return removeListener(path, LanChatListenerKey.Role.UNICAST, expectedSocket);
    }

    public synchronized boolean removeListener(String path, LanChatListenerKey.Role role,
            DatagramSocket expectedSocket) {
        Listener current = listeners.get(new LanChatListenerKey(path, role));
        return current != null && current.resourceOwner == null
                && removeListener(path, role, expectedSocket, current.generation);
    }

    /** Compare-and-remove by socket AND epoch: stale receive loops cannot revoke a newer owner. */
    public synchronized boolean removeListener(String path, DatagramSocket expectedSocket,
            long expectedGeneration) {
        return removeListener(path, LanChatListenerKey.Role.UNICAST, expectedSocket, expectedGeneration);
    }

    public synchronized boolean removeListener(String path, LanChatListenerKey.Role role,
            DatagramSocket expectedSocket, long expectedGeneration) {
        LanChatListenerKey key = new LanChatListenerKey(path, role);
        Listener current = listeners.get(key);
        if (current == null || current.resourceOwner != null || current.socket != expectedSocket
                || current.generation != expectedGeneration) return false;
        listeners.remove(key);
        if (role == LanChatListenerKey.Role.UNICAST) removeRoutesForPath(path);
        return true;
    }

    /** Compare-and-remove using the full Service Epoch + Path Generation token. */
    public synchronized boolean removeListener(String path, DatagramSocket expectedSocket,
            LanPathVersion expectedVersion) {
        return removeListener(path, LanChatListenerKey.Role.UNICAST, expectedSocket, expectedVersion, null);
    }

    /** Compare-and-remove the exact resource incarnation, including owner object identity. */
    public synchronized boolean removeListener(String path, DatagramSocket expectedSocket,
            LanPathVersion expectedVersion, LanPathResourceOwner expectedOwner) {
        return removeListener(path, LanChatListenerKey.Role.UNICAST, expectedSocket, expectedVersion, expectedOwner);
    }

    public synchronized boolean removeListener(String path, LanChatListenerKey.Role role,
            DatagramSocket expectedSocket, LanPathVersion expectedVersion, LanPathResourceOwner expectedOwner) {
        LanChatListenerKey key = new LanChatListenerKey(path, role);
        Listener current = listeners.get(key);
        if (current == null || current.socket != expectedSocket || expectedVersion == null
                || current.pathVersion == null || !expectedVersion.equals(current.pathVersion)
                || current.resourceOwner != expectedOwner) return false;
        listeners.remove(key);
        if (role == LanChatListenerKey.Role.UNICAST) removeRoutesForPath(path);
        return true;
    }

    public synchronized Listener getListener(String path) {
        return getListener(path, LanChatListenerKey.Role.UNICAST);
    }

    public synchronized Listener getListener(LanChatListenerKey key) {
        return key == null ? null : listeners.get(key);
    }

    public synchronized Listener getListener(String path, LanChatListenerKey.Role role) {
        if (path == null || role == null) return null;
        return listeners.get(new LanChatListenerKey(path, role));
    }

    /** Call only after authenticated challenge/response and durable peer-route commit. */
    public synchronized PeerRoute recordVerifiedPeer(String peer, String path,
            InetSocketAddress endpoint, long verifiedAt, long expiresAt) {
        return recordVerifiedPeerLocked(peer, path, endpoint, verifiedAt, expiresAt,
                null, -1L, android.os.SystemClock.elapsedRealtimeNanos());
    }

    /** Explicit sequence overload for deterministic authenticated-route admission. */
    public synchronized PeerRoute recordVerifiedPeer(String peer, String path,
            InetSocketAddress endpoint, long verifiedAt, long expiresAt, long observationSequence) {
        return recordVerifiedPeerLocked(peer, path, endpoint, verifiedAt, expiresAt,
                null, -1L, observationSequence);
    }

    public synchronized PeerRoute recordVerifiedPeer(String peer, String path,
            InetSocketAddress endpoint, long verifiedAt, long expiresAt,
            DatagramSocket expectedSocket, long expectedGeneration, long observationSequence) {
        if (expectedSocket == null || expectedGeneration < 0L)
            throw new IllegalArgumentException("Expected listener socket and generation are required");
        return recordVerifiedPeerLocked(peer, path, endpoint, verifiedAt, expiresAt,
                expectedSocket, expectedGeneration, observationSequence);
    }

    /** Record authenticated low-trust ingress ordering without granting route authority. */
    public synchronized boolean recordPeerObservation(String peer, String path,
            InetSocketAddress endpoint, long observationSequence) {
        requireKey(peer, "peer id"); requireKey(path, "path fingerprint");
        if (endpoint == null || endpoint.isUnresolved() || observationSequence <= 0L) return false;
        Map<String, Long> peerSequences = latestObservationSequences.get(peer);
        if (peerSequences == null) {
            if (latestObservationSequences.size() >= MAX_OBSERVATION_PEERS) {
                Iterator<Map.Entry<String, Map<String, Long>>> oldest =
                        latestObservationSequences.entrySet().iterator();
                if (oldest.hasNext()) {
                    String evictedPeer = oldest.next().getKey();
                    oldest.remove();
                    // Invalidate all outstanding challenge snapshots before dropping this peer's
                    // watermark; otherwise a delayed ACK could recreate the evicted route.
                    observationEvictionGeneration++;
                    routes.remove(evictedPeer);
                }
            }
            peerSequences = new HashMap<>();
            latestObservationSequences.put(peer, peerSequences);
        }
        Long previous = peerSequences.get(path);
        if (previous != null && observationSequence <= previous) return false;
        peerSequences.put(path, observationSequence);
        Map<String, PeerRoute> peerRoutes = routes.get(peer);
        PeerRoute route = peerRoutes == null ? null : peerRoutes.get(path);
        if (route != null && !route.endpoint.equals(endpoint)) {
            peerRoutes.remove(path);
            if (peerRoutes.isEmpty()) routes.remove(peer);
        }
        return true;
    }

    /**
     * Exact-ingress admission: socket identity and generation are checked atomically with
     * route insertion under the same monitor used by listener registration/replacement.
     * A response received by an old socket can therefore never be stamped with a new epoch.
     */
    public synchronized PeerRoute recordVerifiedPeer(String peer, String path,
            InetSocketAddress endpoint, long verifiedAt, long expiresAt,
            DatagramSocket expectedSocket, long expectedGeneration) {
        if (expectedSocket == null || expectedGeneration < 0L)
            throw new IllegalArgumentException("Expected listener socket and generation are required");
        return recordVerifiedPeerLocked(peer, path, endpoint, verifiedAt, expiresAt,
                expectedSocket, expectedGeneration, android.os.SystemClock.elapsedRealtimeNanos());
    }

    private PeerRoute recordVerifiedPeerLocked(String peer, String path,
            InetSocketAddress endpoint, long verifiedAt, long expiresAt,
            DatagramSocket expectedSocket, long expectedGeneration, long observationSequence) {
        requireKey(peer, "peer id"); requireKey(path, "path fingerprint");
        if (endpoint == null || endpoint.isUnresolved()
                || !(endpoint.getAddress() instanceof Inet4Address)
                || !endpoint.getAddress().isSiteLocalAddress()
                || endpoint.getAddress().isLoopbackAddress()
                || endpoint.getAddress().isAnyLocalAddress()
                || endpoint.getPort() < 1 || endpoint.getPort() > 65535
                || expiresAt <= verifiedAt)
            throw new IllegalArgumentException("Invalid verified LAN endpoint or lease");
        Listener listener = listeners.get(LanChatListenerKey.unicast(path));
        if (listener == null || !listener.isUsable())
            throw new IllegalStateException("Cannot verify a peer route without its active path listener");
        if (expectedSocket != null && (listener.socket != expectedSocket
                || listener.generation != expectedGeneration))
            throw new IllegalStateException("Ingress listener epoch changed before peer route admission");
        Map<String, Long> peerSequences = latestObservationSequences.get(peer);
        Long latestSequence = peerSequences == null ? null : peerSequences.get(path);
        if (latestSequence != null && observationSequence <= latestSequence)
            throw new IllegalStateException("Peer observation advanced after challenge ingress");
        if (peerSequences == null) {
            peerSequences = new HashMap<>();
            latestObservationSequences.put(peer, peerSequences);
        }
        peerSequences.put(path, observationSequence);
        Map<String, PeerRoute> peerRoutes = routes.get(peer);
        if (peerRoutes == null) { peerRoutes = new HashMap<>(); routes.put(peer, peerRoutes); }
        PeerRoute route = new PeerRoute(peer, path, endpoint, verifiedAt, expiresAt,
                listener.generation, observationSequence);
        peerRoutes.put(path, route);
        return route;
    }

    /**
     * Capture each fresh authenticated route together with the exact listener/socket epoch.
     * This is the preferred send-side API: callers must not re-resolve a listener by path
     * after obtaining a route, because a listener replacement could otherwise cross epochs.
     */
    public synchronized List<RouteBinding> getFreshPeerRouteBindings(String peer, long now) {
        Map<String, PeerRoute> peerRoutes = routes.get(peer);
        if (peerRoutes == null) return Collections.emptyList();
        // TS 2026-12-27 BC-06E: candidate reads never revoke or prune authorization state.
        // Expired/stale entries are filtered here; lifecycle removal remains an explicit
        // mutation under Path Write Gate, while re-authentication replaces this peer/path slot.
        List<RouteBinding> result = new ArrayList<>();
        for (PeerRoute route : peerRoutes.values()) {
            if (now >= route.expiresAtMs) continue;
            Listener listener = listeners.get(LanChatListenerKey.unicast(route.pathFingerprint));
            if (listener == null || !listener.isUsable()
                    || listener.generation != route.listenerGeneration) continue;
            result.add(new RouteBinding(route, listener));
        }
        Collections.sort(result, new Comparator<RouteBinding>() {
            @Override public int compare(RouteBinding a, RouteBinding b) {
                int newest = Long.compare(b.route.verifiedAtMs, a.route.verifiedAtMs);
                return newest != 0 ? newest
                        : a.route.pathFingerprint.compareTo(b.route.pathFingerprint);
            }
        });
        return Collections.unmodifiableList(result);
    }

    /**
     * O(1) preferred-path lookup for the common single-path fast path. Unlike
     * getFreshPeerRouteBindings(), this does not allocate or enumerate a route list.
     */
    public synchronized RouteBinding getFreshPeerRouteBinding(String peer, String path, long now) {
        if (peer == null || peer.trim().isEmpty() || path == null || path.trim().isEmpty())
            return null;
        Listener listener = listeners.get(LanChatListenerKey.unicast(path));
        if (listener == null || !listener.isUsable()) return null;
        Map<String, PeerRoute> peerRoutes = routes.get(peer);
        if (peerRoutes == null) return null;
        PeerRoute route = peerRoutes.get(path);
        if (route == null) return null;
        if (now >= route.expiresAtMs || route.listenerGeneration != listener.generation) return null;
        return new RouteBinding(route, listener);
    }

    /**
     * Resolve an authenticated ACK/source endpoint only within the exact ingress path epoch.
     * Direct path lookup keeps the single-path ACK fast path O(1); it never searches other
     * interfaces or borrows another path's authentication.
     */
    public synchronized RouteBinding findCurrentPeerRouteBinding(String peer, String path,
            DatagramSocket expectedSocket, long expectedGeneration,
            InetSocketAddress expectedEndpoint, long now) {
        if (peer == null || peer.trim().isEmpty() || path == null || path.trim().isEmpty()
                || expectedSocket == null || expectedEndpoint == null
                || expectedEndpoint.isUnresolved()) return null;
        Listener listener = listeners.get(LanChatListenerKey.unicast(path));
        if (listener == null || listener.socket != expectedSocket
                || listener.generation != expectedGeneration || !listener.isUsable()) return null;
        Map<String, PeerRoute> peerRoutes = routes.get(peer);
        if (peerRoutes == null) return null;
        PeerRoute route = peerRoutes.get(path);
        if (route == null) return null;
        if (now >= route.expiresAtMs || route.listenerGeneration != expectedGeneration
                || !route.endpoint.equals(expectedEndpoint)) return null;
        return new RouteBinding(route, listener);
    }

    /**
     * Revalidate a previously captured binding immediately before dispatch. This does not
     * hold the registry lock across socket I/O; callers must still check socket/generation
     * ownership at the send boundary and treat a failed check as a stale-path retry.
     */
    /**
     * Record a real UDP dispatch failure against only the exact current Peer×Path binding.
     * Suppress that endpoint for outbound selection while retaining its authenticated
     * binding for reverse ACK ingress. A stale caller cannot suppress a replacement route,
     * another peer, or another path.
     */
    public synchronized boolean recordDispatchFailure(RouteBinding failedBinding) {
        if (failedBinding == null || failedBinding.route == null || failedBinding.listener == null)
            return false;
        String peer = failedBinding.route.peerId;
        String path = failedBinding.route.pathFingerprint;
        Listener currentListener = listeners.get(LanChatListenerKey.unicast(path));
        Map<String, PeerRoute> peerRoutes = routes.get(peer);
        if (currentListener != failedBinding.listener || peerRoutes == null
                || peerRoutes.get(path) != failedBinding.route
                || !isCurrentBinding(failedBinding)
                || failedBinding.route.dispatchSuppressed) return false;
        failedBinding.route.dispatchSuppressed = true;
        return true;
    }

    /**
     * Outbound eligibility is distinct from authenticated ingress authority. A route can
     * remain current for ACK validation after its UDP send endpoint is suppressed.
     */
    public synchronized boolean isDispatchEligible(RouteBinding binding) {
        return isCurrentBinding(binding) && !binding.route.dispatchSuppressed;
    }

    /** Time-aware candidate check; final send repeats this inside the Path Read Gate. */
    public synchronized boolean isDispatchEligible(RouteBinding binding, long nowElapsedMs) {
        return binding != null && nowElapsedMs < binding.route.expiresAtMs
                && isCurrentBinding(binding) && !binding.route.dispatchSuppressed;
    }

    /**
     * Final fixed-target authorization. Caller holds the matching Path Read Gate, so route
     * publication/suppression under Path Write Gate cannot race this check and the send.
     */
    public synchronized boolean isCurrentDispatchBinding(RouteBinding binding, String peerId,
            InetSocketAddress endpoint, String expectedPathFingerprint,
            Listener expectedListener, DatagramSocket expectedSocket,
            LanPathVersion expectedPathVersion, LanPathResourceOwner expectedOwner,
            long expectedGeneration, long nowElapsedMs) {
        if (binding == null || binding.route == null || binding.listener == null
                || peerId == null || peerId.trim().isEmpty() || endpoint == null
                || endpoint.isUnresolved() || expectedPathFingerprint == null
                || expectedListener == null || expectedSocket == null
                || expectedPathVersion == null || expectedOwner == null
                || expectedGeneration < 0L || nowElapsedMs < 0L) return false;
        PeerRoute route = binding.route;
        Listener listener = binding.listener;
        return peerId.equals(route.peerId)
                && expectedPathFingerprint.equals(route.pathFingerprint)
                && expectedPathFingerprint.equals(listener.pathFingerprint)
                && endpoint.equals(route.endpoint)
                && binding.pathVersion != null && expectedPathVersion.equals(binding.pathVersion)
                && listener == expectedListener
                && listener.role == LanChatListenerKey.Role.UNICAST
                && listener.socket == expectedSocket
                && listener.generation == expectedGeneration
                && listener.pathVersion != null && expectedPathVersion.equals(listener.pathVersion)
                && listener.resourceOwner == expectedOwner
                && expectedOwner.isActive()
                && listener.isUsable()
                && nowElapsedMs < route.expiresAtMs
                && !route.dispatchSuppressed
                && isCurrentBinding(binding);
    }

    public synchronized boolean isCurrentBinding(RouteBinding binding) {
        if (binding == null || binding.route == null || binding.listener == null
                || !binding.listener.isUsable()
                || (binding.pathVersion == null ? binding.listener.pathVersion != null
                    : !binding.pathVersion.equals(binding.listener.pathVersion))) return false;
        Listener current = listeners.get(LanChatListenerKey.unicast(binding.route.pathFingerprint));
        if (current != binding.listener
                || current.generation != binding.route.listenerGeneration) return false;
        Map<String, PeerRoute> peerRoutes = routes.get(binding.route.peerId);
        return peerRoutes != null
                && peerRoutes.get(binding.route.pathFingerprint) == binding.route;
    }

    /** Compatibility view for callers that only need endpoint metadata. */
    public synchronized List<PeerRoute> getFreshPeerRoutes(String peer, long now) {
        List<RouteBinding> bindings = getFreshPeerRouteBindings(peer, now);
        if (bindings.isEmpty()) return Collections.emptyList();
        List<PeerRoute> result = new ArrayList<>(bindings.size());
        for (RouteBinding binding : bindings) result.add(binding.route);
        return Collections.unmodifiableList(result);
    }

    public synchronized void invalidatePath(String path) {
        if (path == null) return;
        listeners.remove(LanChatListenerKey.unicast(path));
        listeners.remove(LanChatListenerKey.broadcastIngress(path));
        removeRoutesForPath(path);
    }

    private void removeRoutesForPath(String path) {
        Iterator<Map.Entry<String, Map<String, PeerRoute>>> iterator = routes.entrySet().iterator();
        while (iterator.hasNext()) {
            Map<String, PeerRoute> peerRoutes = iterator.next().getValue();
            peerRoutes.remove(path);
            if (peerRoutes.isEmpty()) iterator.remove();
        }
        Iterator<Map.Entry<String, Map<String, Long>>> sequenceIterator =
                latestObservationSequences.entrySet().iterator();
        while (sequenceIterator.hasNext()) {
            Map<String, Long> peerSequences = sequenceIterator.next().getValue();
            peerSequences.remove(path);
            if (peerSequences.isEmpty()) sequenceIterator.remove();
        }
    }

    /** Total resource listeners across all roles, used for lifecycle diagnostics. */
    public synchronized int listenerCount() { return listeners.size(); }

    /** Send-capable path count; ingress-only roles must not disable the single-path fast path. */
    public synchronized int unicastListenerCount() {
        int count = 0;
        for (LanChatListenerKey key : listeners.keySet()) {
            if (key.role == LanChatListenerKey.Role.UNICAST) count++;
        }
        return count;
    }
}
