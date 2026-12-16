package com.example.devicefinder;

import static org.junit.Assert.*;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;

public class LanChatDispatchContextTest {
    private static LanNetworkPath path() throws Exception {
        return LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
}
    @Test public void captureBindsSocketToExactPathLeaseAndOwner() throws Exception {
        LanNetworkPath path = path(); LanPathLifecycle lifecycle = new LanPathLifecycle("context-epoch-A");
        LanPathVersion version = lifecycle.reconcileCompletePlan(Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease lease = runtime.register(path.snapshotFingerprint(), socket, version, owner);
            LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, socket, path.snapshotFingerprint(), lease.generation);
            assertNotNull(context); assertSame(lease, context.lease); assertSame(owner, context.resourceOwner);
            assertSame(version, context.pathVersion); assertEquals("context-epoch-A", context.serviceEpoch);
            assertTrue(context.lease.resourceLeaseId > 0L);
            assertTrue(context.isCurrent());
            assertNull(LanChatDispatchContext.capture(runtime, socket, "path-B", lease.generation));
            assertNull(LanChatDispatchContext.capture(runtime, socket, "path-A", lease.generation + 1L));
        } finally { socket.close(); }
    }
    @Test public void capturedContextCannotDispatchAfterPathOwnerRetirement() throws Exception {
        LanNetworkPath path = path(); LanPathLifecycle lifecycle = new LanPathLifecycle("context-epoch-B");
        LanPathVersion version = lifecycle.reconcileCompletePlan(Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanDispatchGate gate = new LanDispatchGate("context-epoch-B");
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease lease = runtime.register(path.snapshotFingerprint(), socket, version, owner);
            LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, socket, path.snapshotFingerprint(), lease.generation);
            assertNotNull(context); AtomicBoolean sent = new AtomicBoolean(false);
            assertTrue(context.dispatch(gate, lifecycle, () -> sent.set(true))); assertTrue(sent.get());
            gate.withPathWrite(path.identity(), () -> { owner.revoke(); runtime.remove(lease); });
            sent.set(false); assertFalse(context.isCurrent());
            assertFalse(context.dispatch(gate, lifecycle, () -> sent.set(true))); assertFalse(sent.get());
        } finally { socket.close(); }
    }
    @Test public void legacyLeaseCanBeCapturedButCannotUseVersionedDispatchGate() throws Exception {
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease lease = runtime.register("legacy-path", socket, 9L);
            LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, socket, "legacy-path", 9L);
            assertNotNull(context); assertTrue(context.isCurrent());
            assertFalse(context.dispatch(new LanDispatchGate("legacy-epoch"), new LanPathLifecycle("legacy-epoch"),
                    () -> fail("legacy lease must not dispatch")));
        } finally { socket.close(); }
    }
    @Test public void dispatchContextCapturesExactListenerRoleOnSharedPath() throws Exception {
        LanPathIdentity identity = LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255")).identity();
        LanPathLifecycle lifecycle = new LanPathLifecycle("context-role-epoch");
        LanNetworkPath pathSnapshot = path();
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                java.util.Collections.singletonList(pathSnapshot)).current.versionFor(pathSnapshot.identity());
        LanPathResourceOwner unicastOwner = new LanPathResourceOwner(version, lifecycle);
        LanPathResourceOwner broadcastOwner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket unicast = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        DatagramSocket broadcast = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease unicastLease = runtime.register(pathSnapshot.snapshotFingerprint(),
                    LanChatListenerKey.Role.UNICAST, unicast, version, unicastOwner);
            LanChatListenerRuntime.Lease broadcastLease = runtime.register(pathSnapshot.snapshotFingerprint(),
                    LanChatListenerKey.Role.BROADCAST_INGRESS, broadcast, version, broadcastOwner);
            LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, broadcast,
                    pathSnapshot.snapshotFingerprint(), LanChatListenerKey.Role.BROADCAST_INGRESS, broadcastLease.generation);
            assertNotNull(context);
            assertEquals(LanChatListenerKey.Role.BROADCAST_INGRESS, context.role);
            assertSame(broadcastLease, context.lease);
            assertNull(LanChatDispatchContext.capture(runtime, broadcast, pathSnapshot.snapshotFingerprint(),
                    LanChatListenerKey.Role.UNICAST, broadcastLease.generation));
            assertTrue(context.isCurrent());
            assertTrue(runtime.isCurrent(unicastLease));
            AtomicBoolean sentFromIngress = new AtomicBoolean(false);
            assertFalse(context.dispatch(new LanDispatchGate("context-role-epoch"), lifecycle,
                    () -> sentFromIngress.set(true)));
            assertFalse(sentFromIngress.get());
        } finally { unicast.close(); broadcast.close(); }
    }

    @Test public void broadcastIngressResolvesOnlySamePathVersionUnicastReplyLease() throws Exception {
        LanNetworkPath path = path();
        LanPathLifecycle lifecycle = new LanPathLifecycle("reply-context-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                java.util.Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner unicastOwner = new LanPathResourceOwner(version, lifecycle);
        LanPathResourceOwner ingressOwner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket unicast = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        DatagramSocket ingressSocket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease unicastLease = runtime.register(path.snapshotFingerprint(),
                    LanChatListenerKey.Role.UNICAST, unicast, version, unicastOwner);
            LanChatListenerRuntime.Lease ingressLease = runtime.register(path.snapshotFingerprint(),
                    LanChatListenerKey.Role.BROADCAST_INGRESS, ingressSocket, version, ingressOwner);
            LanChatDispatchContext ingress = LanChatDispatchContext.capture(runtime, ingressSocket,
                    path.snapshotFingerprint(), LanChatListenerKey.Role.BROADCAST_INGRESS, ingressLease.generation);
            assertNotNull(ingress);
            LanChatDispatchContext reply = LanChatDispatchContext.captureUnicastReplyContext(runtime, ingress);
            assertNotNull(reply);
            assertSame(unicastLease, reply.lease);
            assertEquals(LanChatListenerKey.Role.UNICAST, reply.role);
            assertEquals(ingress.pathVersion, reply.pathVersion);
            assertSame(unicastOwner, reply.resourceOwner);
            assertTrue(reply.isCurrent());
        } finally { unicast.close(); ingressSocket.close(); }
    }

    @Test public void broadcastIngressCannotResolveReplyWhenIngressOwnerIsRetired() throws Exception {
        LanNetworkPath path = path();
        LanPathLifecycle lifecycle = new LanPathLifecycle("reply-context-stale-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                java.util.Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner ingressOwner = new LanPathResourceOwner(version, lifecycle);
        LanPathResourceOwner unicastOwner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket unicast = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        DatagramSocket ingressSocket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            runtime.register(path.snapshotFingerprint(), LanChatListenerKey.Role.UNICAST, unicast, version, unicastOwner);
            LanChatListenerRuntime.Lease ingressLease = runtime.register(path.snapshotFingerprint(),
                    LanChatListenerKey.Role.BROADCAST_INGRESS, ingressSocket, version, ingressOwner);
            LanChatDispatchContext ingress = LanChatDispatchContext.capture(runtime, ingressSocket,
                    path.snapshotFingerprint(), LanChatListenerKey.Role.BROADCAST_INGRESS, ingressLease.generation);
            assertNotNull(ingress);
            ingressOwner.revoke();
            assertNull(LanChatDispatchContext.captureUnicastReplyContext(runtime, ingress));
        } finally { unicast.close(); ingressSocket.close(); }
    }

    @Test public void retiringAndRebuildingPathADoesNotInvalidatePathBContext() throws Exception {
        LanNetworkPath pathA = LanNetworkPath.localInterfaceCandidate("wlan-a",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
        LanNetworkPath pathB = LanNetworkPath.localInterfaceCandidate("wlan-b",
                (Inet4Address) InetAddress.getByName("192.168.60.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.60.255"));
        LanPathLifecycle lifecycle = new LanPathLifecycle("context-path-a-b-epoch");
        lifecycle.reconcileCompletePlan(java.util.Arrays.asList(pathA, pathB));
        LanPathVersion versionA = lifecycle.versionFor(pathA.identity());
        LanPathVersion versionB = lifecycle.versionFor(pathB.identity());
        LanPathResourceOwner ownerA = new LanPathResourceOwner(versionA, lifecycle);
        LanPathResourceOwner ownerB = new LanPathResourceOwner(versionB, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket socketA = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        DatagramSocket socketB = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease leaseA = runtime.register(pathA.snapshotFingerprint(), socketA, versionA, ownerA);
            LanChatListenerRuntime.Lease leaseB = runtime.register(pathB.snapshotFingerprint(), socketB, versionB, ownerB);
            LanChatDispatchContext contextA = LanChatDispatchContext.capture(
                    runtime, socketA, pathA.snapshotFingerprint(), leaseA.generation);
            LanChatDispatchContext contextB = LanChatDispatchContext.capture(
                    runtime, socketB, pathB.snapshotFingerprint(), leaseB.generation);
            assertNotNull(contextA);
            assertNotNull(contextB);

            LanDispatchGate gate = new LanDispatchGate("context-path-a-b-epoch");
            assertTrue(gate.withPathWrites(java.util.Arrays.asList(pathA.identity(), pathB.identity()), () -> {
                lifecycle.reconcileCompletePlan(java.util.Collections.singletonList(pathB));
                ownerA.revoke();
                runtime.remove(leaseA);
            }));

            assertFalse("retired Path A context must become stale", contextA.isCurrent());
            assertTrue("unaffected Path B context must remain current", contextB.isCurrent());
            assertTrue("Path B Lease must remain installed", runtime.isCurrent(leaseB));
            AtomicBoolean pathBSent = new AtomicBoolean(false);
            assertTrue("Path B must still dispatch after Path A retirement",
                    contextB.dispatch(gate, lifecycle, () -> pathBSent.set(true)));
            assertTrue(pathBSent.get());

            assertTrue(gate.withPathWrites(java.util.Arrays.asList(pathA.identity(), pathB.identity()),
                    () -> lifecycle.reconcileCompletePlan(java.util.Arrays.asList(pathA, pathB))));
            LanPathVersion rebuiltA = lifecycle.versionFor(pathA.identity());
            assertTrue("Path A rebuild must advance only its own generation",
                    rebuiltA.pathGeneration > versionA.pathGeneration);
            assertEquals("Path B generation must remain stable", versionB,
                    lifecycle.versionFor(pathB.identity()));
            assertFalse("old Path A context must not revive after A is rebuilt", contextA.isCurrent());
            assertTrue("Path B context must remain current after A is rebuilt", contextB.isCurrent());
            assertTrue(runtime.isCurrent(leaseB));
        } finally {
            socketA.close();
            socketB.close();
        }
    }
    @Test public void snapshotOnlyChangeInvalidatesOldDispatchContextImmediately()
            throws Exception {
        LanNetworkPath firstPath = path();
        LanNetworkPath pathB = LanNetworkPath.localInterfaceCandidate("wlan1",
                (Inet4Address) InetAddress.getByName("192.168.60.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.60.255"));
        LanPathLifecycle lifecycle = new LanPathLifecycle("snapshot-context-epoch");
        lifecycle.reconcileCompletePlan(java.util.Arrays.asList(firstPath, pathB));
        LanPathVersion versionA = lifecycle.versionFor(firstPath.identity());
        LanPathVersion versionB = lifecycle.versionFor(pathB.identity());
        LanPathResourceOwner ownerA = new LanPathResourceOwner(versionA, lifecycle);
        LanPathResourceOwner ownerB = new LanPathResourceOwner(versionB, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket socketA = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        DatagramSocket socketB = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease leaseA = runtime.register(
                    firstPath.snapshotFingerprint(), socketA, versionA, ownerA);
            LanChatListenerRuntime.Lease leaseB = runtime.register(
                    pathB.snapshotFingerprint(), socketB, versionB, ownerB);
            LanChatDispatchContext contextA = LanChatDispatchContext.capture(runtime, socketA,
                    firstPath.snapshotFingerprint(), leaseA.generation);
            LanChatDispatchContext contextB = LanChatDispatchContext.capture(runtime, socketB,
                    pathB.snapshotFingerprint(), leaseB.generation);
            assertNotNull(contextA);
            assertNotNull(contextB);
            assertTrue(contextA.isCurrent());
            assertTrue(contextB.isCurrent());

            LanNetworkPath changedA = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.51.255"));
            LanPathLifecycle.Reconciliation update = lifecycle.reconcileCompletePlan(
                    java.util.Arrays.asList(changedA, pathB));
            assertEquals(versionA, update.current.versionFor(changedA.identity()));
            assertEquals(versionB, update.current.versionFor(pathB.identity()));
            assertFalse("old Snapshot A must lose authority immediately", contextA.isCurrent());
            assertTrue("unmodified Path B must remain current", contextB.isCurrent());

            AtomicBoolean sentA = new AtomicBoolean(false);
            assertFalse(contextA.dispatch(new LanDispatchGate("snapshot-context-epoch"),
                    lifecycle, () -> sentA.set(true)));
            assertFalse(sentA.get());
            AtomicBoolean sentB = new AtomicBoolean(false);
            assertTrue(contextB.dispatch(new LanDispatchGate("snapshot-context-epoch"),
                    lifecycle, () -> sentB.set(true)));
            assertTrue(sentB.get());
        } finally {
            socketA.close();
            socketB.close();
        }
    }


    @Test public void peerRouteGuardRejectsDatagramInsidePathDispatchGate() throws Exception {
        LanNetworkPath path = path();
        LanPathLifecycle lifecycle = new LanPathLifecycle("context-target-guard-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket senderSocket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        DatagramSocket receiverSocket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        receiverSocket.setSoTimeout(150);
        try {
            LanChatListenerRuntime.Lease lease = runtime.register(
                    path.snapshotFingerprint(), senderSocket, version, owner);
            LanChatDispatchContext context = LanChatDispatchContext.capture(
                    runtime, senderSocket, path.snapshotFingerprint(), lease.generation);
            assertNotNull(context);
            LanChatPathDatagramSender sender = new LanChatPathDatagramSender(
                    new LanDispatchGate("context-target-guard-epoch"), lifecycle);
            AtomicBoolean guardChecked = new AtomicBoolean(false);
            byte[] payload = new byte[]{1, 2, 3};
            java.net.DatagramPacket packet = new java.net.DatagramPacket(
                    payload, payload.length, InetAddress.getByName("127.0.0.1"),
                    receiverSocket.getLocalPort());
            try {
                sender.send(context, packet, () -> {
                    guardChecked.set(true);
                    return false;
                });
                fail("stale Peer×Path binding must prevent the datagram");
            } catch (java.io.IOException expected) {
                assertTrue(expected.getMessage().contains("authorization failed")
                        || expected.getMessage().contains("stale")
                        || expected.getMessage().contains("expired"));
            }
            assertTrue("target guard must execute inside dispatch admission", guardChecked.get());
            try {
                receiverSocket.receive(new java.net.DatagramPacket(new byte[8], 8));
                fail("guard rejection must happen before socket.send");
            } catch (java.net.SocketTimeoutException expected) {
                // Expected: no datagram crossed the final Path Gate.
            }
        } finally {
            senderSocket.close();
            receiverSocket.close();
        }
    }
}
