package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

/**
 * Production-class integration tests for the primary listener resource handoff.
 *
 * This deliberately uses the real PathLifecycle, ResourceOwner, ListenerRuntime,
 * DispatchContext and DispatchGate. It is not a Robolectric TrackingService test:
 * Android callback ordering and the Service coordinator remain a separate gate.
 */
public class LanPrimaryListenerLifecycleIntegrationTest {
    private static LanNetworkPath path(String iface, String ip, String broadcast) throws Exception {
        return LanNetworkPath.localInterfaceCandidate(iface,
                (Inet4Address) InetAddress.getByName(ip), 24,
                (Inet4Address) InetAddress.getByName(broadcast));
    }

    private static final class Installed {
        final LanNetworkPath path;
        final LanPathVersion version;
        final LanPathResourceOwner owner;
        final DatagramSocket socket;
        final LanChatListenerRuntime.Lease lease;
        final LanChatDispatchContext context;

        Installed(LanNetworkPath path, LanPathVersion version, LanPathResourceOwner owner,
                DatagramSocket socket, LanChatListenerRuntime.Lease lease,
                LanChatDispatchContext context) {
            this.path = path;
            this.version = version;
            this.owner = owner;
            this.socket = socket;
            this.lease = lease;
            this.context = context;
        }

        void close() {
            if (socket != null && !socket.isClosed()) socket.close();
        }
    }

    private static Installed install(LanPathLifecycle lifecycle, LanChatListenerRuntime runtime,
            LanDispatchGate gate, LanNetworkPath path, LanPathVersion version) throws Exception {
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        AtomicReference<LanChatListenerRuntime.Lease> registered = new AtomicReference<>();
        boolean published = gate.withPathWrites(Collections.singletonList(path.identity()), () -> {
            if (lifecycle.isCurrent(version)) {
                registered.set(runtime.register(path.snapshotFingerprint(), socket, version, owner));
            }
        });
        if (!published || registered.get() == null) {
            owner.revoke();
            socket.close();
            throw new IllegalStateException("Path changed before Lease publication");
        }
        LanChatListenerRuntime.Lease lease = registered.get();
        LanChatDispatchContext context = LanChatDispatchContext.capture(
                runtime, socket, path.snapshotFingerprint(), lease.generation);
        assertNotNull("new Snapshot must produce a capturable Lease", context);
        assertTrue(context.isCurrent());
        return new Installed(path, version, owner, socket, lease, context);
    }

    private static void retire(LanDispatchGate gate, LanChatListenerRuntime runtime,
            Installed installed) {
        assertTrue(gate.withPathWrites(Collections.singletonList(installed.path.identity()), () -> {
            installed.owner.revoke();
            runtime.remove(installed.lease);
        }));
        // Physical close is intentionally outside the Path Write Gate.
        installed.close();
    }

    private static boolean dispatch(LanChatDispatchContext context, LanDispatchGate gate,
            LanPathLifecycle lifecycle) throws Exception {
        AtomicBoolean sent = new AtomicBoolean(false);
        boolean accepted = context.dispatch(gate, lifecycle, () -> sent.set(true));
        assertEquals("dispatch result must match actual action invocation", accepted, sent.get());
        return accepted;
    }

    @Test
    public void snapshotOnlyChangeReplacesConcreteLeaseWithoutChangingPathGeneration() throws Exception {
        LanNetworkPath first = path("ap0", "192.168.44.2", "192.168.44.255");
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-handoff-epoch");
        LanPathLifecycle.Snapshot initial = lifecycle.reconcileCompletePlan(
                Collections.singletonList(first)).current;
        LanPathVersion version = initial.versionFor(first.identity());
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanDispatchGate gate = new LanDispatchGate("primary-handoff-epoch");
        Installed old = install(lifecycle, runtime, gate, first, version);
        assertTrue(dispatch(old.context, gate, lifecycle));

        LanNetworkPath changed = path("ap0", "192.168.45.2", "192.168.45.255");
        assertTrue(gate.withPathWrites(Collections.singletonList(first.identity()),
                () -> lifecycle.reconcileCompletePlan(Collections.singletonList(changed))));
        assertEquals("Snapshot-only update must preserve logical generation", version,
                lifecycle.versionFor(changed.identity()));
        assertFalse("old Context must lose authority immediately", old.context.isCurrent());
        assertFalse(dispatch(old.context, gate, lifecycle));

        retire(gate, runtime, old);
        Installed replacement = install(lifecycle, runtime, gate, changed, version);
        try {
            assertNotEquals("resource incarnation must change", old.lease.resourceLeaseId,
                    replacement.lease.resourceLeaseId);
            assertEquals(changed.snapshotFingerprint(), replacement.lease.pathFingerprint);
            assertTrue("new Snapshot Lease must dispatch", dispatch(replacement.context, gate, lifecycle));
            assertEquals(1, runtime.listenerCount());
        } finally {
            retire(gate, runtime, replacement);
        }
    }

    @Test
    public void staleSnapshotContextEmitsNoUdpAndReplacementContextEmitsRealDatagram() throws Exception {
        LanNetworkPath first = path("wlan0", "192.168.44.2", "192.168.44.255");
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-udp-dispatch-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(first)).current.versionFor(first.identity());
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanDispatchGate gate = new LanDispatchGate("primary-udp-dispatch-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        DatagramSocket receiver = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        receiver.setSoTimeout(250);
        Installed old = install(lifecycle, runtime, gate, first, version);
        Installed replacement = null;
        try {
            LanNetworkPath changed = path("wlan0", "192.168.45.2", "192.168.45.255");
            assertTrue(gate.withPathWrites(Collections.singletonList(first.identity()),
                    () -> lifecycle.reconcileCompletePlan(Collections.singletonList(changed))));
            assertFalse("Snapshot-only update must invalidate old dispatch context",
                    old.context.isCurrent());

            byte[] stalePayload = "stale-must-not-cross-udp".getBytes("UTF-8");
            java.net.DatagramPacket stalePacket = new java.net.DatagramPacket(stalePayload,
                    stalePayload.length, InetAddress.getByName("127.0.0.1"), receiver.getLocalPort());
            boolean staleRejected = false;
            try {
                sender.send(old.context, stalePacket);
            } catch (java.net.SocketException expected) {
                staleRejected = true;
            }
            assertTrue("old Snapshot context must be rejected by the production UDP sender",
                    staleRejected);
            try {
                receiver.receive(new java.net.DatagramPacket(new byte[128], 128));
                fail("stale Context must not emit a real UDP datagram");
            } catch (java.net.SocketTimeoutException expected) {
                // No datagram reached the real loopback socket.
            }

            retire(gate, runtime, old);
            replacement = install(lifecycle, runtime, gate, changed, version);
            byte[] currentPayload = "current-snapshot-udp".getBytes("UTF-8");
            java.net.DatagramPacket currentPacket = new java.net.DatagramPacket(currentPayload,
                    currentPayload.length, InetAddress.getByName("127.0.0.1"), receiver.getLocalPort());
            sender.send(replacement.context, currentPacket);

            java.net.DatagramPacket received = new java.net.DatagramPacket(new byte[128], 128);
            receiver.receive(received);
            assertEquals("current Snapshot datagram must reach the real UDP receiver",
                    new String(currentPayload, "UTF-8"),
                    new String(received.getData(), received.getOffset(), received.getLength(), "UTF-8"));
        } finally {
            if (replacement != null) retire(gate, runtime, replacement);
            else if (!old.socket.isClosed()) retire(gate, runtime, old);
            receiver.close();
        }
    }

    @Test
    public void repeatedStableSnapshotDoesNotChurnSocketOwnerOrLease() throws Exception {
        LanNetworkPath path = path("wlan0", "192.168.50.2", "192.168.50.255");
        LanPathLifecycle lifecycle = new LanPathLifecycle("stable-primary-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(Collections.singletonList(path))
                .current.versionFor(path.identity());
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanDispatchGate gate = new LanDispatchGate("stable-primary-epoch");
        Installed active = install(lifecycle, runtime, gate, path, version);
        try {
            long leaseId = active.lease.resourceLeaseId;
            for (int i = 0; i < 100; i++) {
                assertTrue(gate.withPathWrites(Collections.singletonList(path.identity()),
                        () -> lifecycle.reconcileCompletePlan(Collections.singletonList(path))));
                assertSame("stable reconciliation must retain the same Lease",
                        active.lease, runtime.get(path.snapshotFingerprint()));
                assertEquals(leaseId, runtime.get(path.snapshotFingerprint()).resourceLeaseId);
                assertTrue(active.context.isCurrent());
            }
            assertEquals(1, runtime.listenerCount());
            assertTrue(dispatch(active.context, gate, lifecycle));
        } finally {
            retire(gate, runtime, active);
        }
    }

    @Test
    public void changingPrimarySnapshotDoesNotRetireIndependentSecondaryPath() throws Exception {
        LanNetworkPath primary = path("wlan0", "192.168.60.2", "192.168.60.255");
        LanNetworkPath secondary = path("ap0", "192.168.70.2", "192.168.70.255");
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-secondary-epoch");
        LanPathLifecycle.Snapshot initial = lifecycle.reconcileCompletePlan(
                Arrays.asList(primary, secondary)).current;
        LanPathVersion primaryVersion = initial.versionFor(primary.identity());
        LanPathVersion secondaryVersion = initial.versionFor(secondary.identity());
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanDispatchGate gate = new LanDispatchGate("primary-secondary-epoch");
        Installed activePrimary = install(lifecycle, runtime, gate, primary, primaryVersion);
        Installed activeSecondary = install(lifecycle, runtime, gate, secondary, secondaryVersion);
        try {
            LanNetworkPath changedPrimary = path("wlan0", "192.168.61.2", "192.168.61.255");
            assertTrue(gate.withPathWrites(Arrays.asList(primary.identity(), secondary.identity()),
                    () -> lifecycle.reconcileCompletePlan(Arrays.asList(changedPrimary, secondary))));
            assertFalse(activePrimary.context.isCurrent());
            assertTrue("unmodified secondary Context must remain current",
                    activeSecondary.context.isCurrent());
            assertTrue(dispatch(activeSecondary.context, gate, lifecycle));
            assertEquals(secondaryVersion, lifecycle.versionFor(secondary.identity()));
        } finally {
            retire(gate, runtime, activePrimary);
            retire(gate, runtime, activeSecondary);
        }
    }

    @Test
    public void delayedOldLeaseRemovalCannotRemoveReplacementLease() throws Exception {
        LanNetworkPath samePath = path("wlan0", "192.168.80.2", "192.168.80.255");
        LanPathLifecycle lifecycle = new LanPathLifecycle("late-cleanup-epoch");
        LanPathVersion oldVersion = lifecycle.reconcileCompletePlan(
                Collections.singletonList(samePath)).current.versionFor(samePath.identity());
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanDispatchGate gate = new LanDispatchGate("late-cleanup-epoch");
        Installed old = install(lifecycle, runtime, gate, samePath, oldVersion);

        // Revoke and retire the logical generation, then recreate the same Listener Key.
        assertTrue(gate.withPathWrites(Collections.singletonList(samePath.identity()), () -> {
            old.owner.revoke();
            lifecycle.reconcileCompletePlan(Collections.emptyList());
            lifecycle.reconcileCompletePlan(Collections.singletonList(samePath));
        }));
        LanPathVersion newVersion = lifecycle.versionFor(samePath.identity());
        assertNotEquals("re-added Path must receive a new generation", oldVersion, newVersion);
        Installed replacement = install(lifecycle, runtime, gate, samePath, newVersion);
        try {
            assertNotEquals(old.lease.resourceLeaseId, replacement.lease.resourceLeaseId);
            assertFalse("late compare-and-remove must reject the superseded Lease",
                    runtime.remove(old.lease));
            assertSame("replacement Lease must remain indexed under the same Listener Key",
                    replacement.lease, runtime.get(samePath.snapshotFingerprint()));
            assertTrue(dispatch(replacement.context, gate, lifecycle));
            assertFalse(old.context.isCurrent());
        } finally {
            old.close();
            retire(gate, runtime, replacement);
        }
    }}
