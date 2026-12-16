package com.example.devicefinder;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.SocketException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatTargetDatagramDispatcherTest {
    private static final String DB_NAME = "lan_p2p_delivery.db";
    private Context context;
    private LanChatStore store;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        store = new LanChatStore(context);
    }

    @After
    public void tearDown() {
        if (store != null) {
            store.closeStore();
            store = null;
        }
        context.deleteDatabase(DB_NAME);
    }

    private static LanNetworkPath testPath() throws Exception {
        return LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
    }

    @Test
    public void realLoopbackDatagramIsSerializedWithAckAndIsolatedPerPeer() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        DatagramSocket receiver = new DatagramSocket(0, loopback);
        DatagramSocket senderSocket = new DatagramSocket(0, loopback);
        LanPathLifecycle lifecycle = new LanPathLifecycle("udp-dispatch-epoch");
        LanNetworkPath path = testPath();
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanChatListenerRuntime.Lease lease = runtime.register(
                path.snapshotFingerprint(), senderSocket, version, owner);
        LanChatDispatchContext dispatchContext = LanChatDispatchContext.capture(
                runtime, senderSocket, path.snapshotFingerprint(), lease.generation);
        assertTrue(dispatchContext != null && dispatchContext.isCurrent());
        LanDispatchGate pathGate = new LanDispatchGate("udp-dispatch-epoch");
        LanChatPathDatagramSender pathSender = new LanChatPathDatagramSender(pathGate, lifecycle);
        receiver.setSoTimeout(2500);
        String messageId = "udp-dispatch-ack-race";
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        // Route metadata must use a protocol port; the real loopback receiver deliberately
        // binds an ephemeral port so the test does not contend with the app's UDP listener.
        routes.put("android-a", new InetSocketAddress(loopback, 8888));
        routes.put("android-b", new InetSocketAddress(loopback, 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(
                messageId, "desktop-peer", "loopback integration body", 1234L, routes));

        LanChatTargetDispatchGate gate = new LanChatTargetDispatchGate();
        LanChatTargetDispatchCoordinator coordinator =
                new LanChatTargetDispatchCoordinator(gate, new LanChatTargetDispatchCoordinator.TargetState() {
                    @Override public boolean isTargetAcked(String id, String peerId) {
                        return store.isTargetAcked(id, peerId);
                    }
                    @Override public boolean isTargetFragmentAcked(String id, String peerId, int index) {
                        return store.isTargetFragmentAcked(id, peerId, index);
                    }
                });
        LanChatTargetDatagramDispatcher dispatcher = new LanChatTargetDatagramDispatcher(coordinator);

        CountDownLatch peerASendEntered = new CountDownLatch(1);
        CountDownLatch releasePeerASend = new CountDownLatch(1);
        CountDownLatch ackStarted = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            byte[] peerABytes = "peer-a-first".getBytes(StandardCharsets.UTF_8);
            DatagramPacket peerAPacket = new DatagramPacket(
                    peerABytes, peerABytes.length, loopback, receiver.getLocalPort());
            Future<Boolean> peerASend = workers.submit(() ->
                    dispatcher.dispatchIfPending(messageId, "android-a", -1, false, () -> {
                        peerASendEntered.countDown();
                        assertTrue("release peer A send", releasePeerASend.await(5, TimeUnit.SECONDS));
                        pathSender.send(dispatchContext, peerAPacket);
                    }));
            assertTrue("peer A must enter the production dispatch callback",
                    peerASendEntered.await(5, TimeUnit.SECONDS));

            Future<Boolean> peerAAck = workers.submit(() -> {
                ackStarted.countDown();
                return dispatcher.runExclusive(messageId, "android-a",
                        () -> store.acknowledge(messageId, "android-a"));
            });
            assertTrue(ackStarted.await(5, TimeUnit.SECONDS));
            long queueDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!gate.hasQueuedWaitersForTest(messageId, "android-a")
                    && System.nanoTime() < queueDeadline) {
                Thread.yield();
            }
            assertTrue("ACK must queue behind the in-flight peer A datagram",
                    gate.hasQueuedWaitersForTest(messageId, "android-a"));

            // A different target has an independent gate and must send while A is held.
            byte[] peerBBytes = "peer-b-independent".getBytes(StandardCharsets.UTF_8);
            DatagramPacket peerBPacket = new DatagramPacket(
                    peerBBytes, peerBBytes.length, loopback, receiver.getLocalPort());
            assertTrue(dispatcher.dispatchIfPending(messageId, "android-b", -1, false,
                    () -> pathSender.send(dispatchContext, peerBPacket)));

            releasePeerASend.countDown();
            assertTrue(peerASend.get(5, TimeUnit.SECONDS));
            assertTrue(peerAAck.get(5, TimeUnit.SECONDS));

            // The durable ACK has acquired the same target gate; no later A datagram may escape.
            byte[] peerARetryBytes = "peer-a-must-not-send".getBytes(StandardCharsets.UTF_8);
            DatagramPacket peerARetry = new DatagramPacket(
                    peerARetryBytes, peerARetryBytes.length, loopback, receiver.getLocalPort());
            assertFalse(dispatcher.dispatchIfPending(messageId, "android-a", -1, false,
                    () -> pathSender.send(dispatchContext, peerARetry)));

            Set<String> received = new HashSet<>();
            for (int i = 0; i < 2; i++) {
                DatagramPacket packet = new DatagramPacket(new byte[128], 128);
                receiver.receive(packet);
                received.add(new String(packet.getData(), packet.getOffset(),
                        packet.getLength(), StandardCharsets.UTF_8));
            }
            assertEquals(new HashSet<>(Arrays.asList("peer-a-first", "peer-b-independent")), received);

            try {
                DatagramPacket unexpected = new DatagramPacket(new byte[128], 128);
                receiver.receive(unexpected);
                throw new AssertionError("ACKed peer A must not emit another UDP datagram");
            } catch (SocketTimeoutException expected) {
                // Exactly two real UDP datagrams reached the loopback receiver.
            }
            assertTrue(store.isTargetAcked(messageId, "android-a"));
            assertFalse(store.isTargetAcked(messageId, "android-b"));

            // Retire the exact listener Lease under the Path Gate. The same production
            // sender must reject the stale context before a third datagram reaches UDP.
            pathGate.withPathWrite(path.identity(), () -> {
                owner.revoke();
                runtime.remove(lease);
            });
            byte[] stalePathBytes = "stale-path-must-not-send".getBytes(StandardCharsets.UTF_8);
            DatagramPacket stalePathPacket = new DatagramPacket(
                    stalePathBytes, stalePathBytes.length, loopback, receiver.getLocalPort());
            try {
                dispatcher.dispatchIfPending(messageId, "android-b", -1, false,
                        () -> pathSender.send(dispatchContext, stalePathPacket));
                throw new AssertionError("retired Path Lease must reject UDP dispatch");
            } catch (SocketException expected) {
                // Path Gate / Lease validation prevented the socket send.
            }
            try {
                DatagramPacket unexpected = new DatagramPacket(new byte[128], 128);
                receiver.receive(unexpected);
                throw new AssertionError("stale Path Lease must not emit a UDP datagram");
            } catch (SocketTimeoutException expected) {
                // No third datagram was emitted after Path Lease retirement.
            }
        } finally {
            releasePeerASend.countDown();
            workers.shutdownNow();
            senderSocket.close();
            receiver.close();
        }
    }

    @Test
    public void socketClosedWhileTargetDispatchIsHeldFailsWithoutReportingSuccess() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        DatagramSocket receiver = new DatagramSocket(0, loopback);
        DatagramSocket senderSocket = new DatagramSocket(0, loopback);
        LanPathLifecycle lifecycle = new LanPathLifecycle("udp-socket-close-epoch");
        LanNetworkPath path = testPath();
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanChatListenerRuntime.Lease lease = runtime.register(
                path.snapshotFingerprint(), senderSocket, version, owner);
        LanChatDispatchContext dispatchContext = LanChatDispatchContext.capture(
                runtime, senderSocket, path.snapshotFingerprint(), lease.generation);
        LanDispatchGate pathGate = new LanDispatchGate("udp-socket-close-epoch");
        LanChatPathDatagramSender pathSender = new LanChatPathDatagramSender(pathGate, lifecycle);
        receiver.setSoTimeout(500);
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put("android-a", new InetSocketAddress(loopback, 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(
                "udp-socket-close-message", "desktop-peer", "socket close body", 1235L, routes));
        LanChatTargetDispatchCoordinator coordinator =
                new LanChatTargetDispatchCoordinator(new LanChatTargetDispatchGate(),
                        new LanChatTargetDispatchCoordinator.TargetState() {
                            @Override public boolean isTargetAcked(String id, String peerId) {
                                return store.isTargetAcked(id, peerId);
                            }
                            @Override public boolean isTargetFragmentAcked(String id, String peerId, int index) {
                                return store.isTargetFragmentAcked(id, peerId, index);
                            }
                        });
        LanChatTargetDatagramDispatcher dispatcher = new LanChatTargetDatagramDispatcher(coordinator);
        CountDownLatch dispatchEntered = new CountDownLatch(1);
        CountDownLatch allowSocketSend = new CountDownLatch(1);
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            byte[] bytes = "must-not-send-after-close".getBytes(StandardCharsets.UTF_8);
            DatagramPacket packet = new DatagramPacket(bytes, bytes.length, loopback, receiver.getLocalPort());
            Future<Boolean> send = worker.submit(() -> dispatcher.dispatchIfPending(
                    "udp-socket-close-message", "android-a", -1, false, () -> {
                        dispatchEntered.countDown();
                        assertTrue("release after socket close",
                                allowSocketSend.await(5, TimeUnit.SECONDS));
                        pathSender.send(dispatchContext, packet);
                    }));
            assertTrue("target dispatch entered", dispatchEntered.await(5, TimeUnit.SECONDS));
            // Close the exact leased Socket while the target gate is held but before UDP send.
            senderSocket.close();
            allowSocketSend.countDown();
            try {
                send.get(5, TimeUnit.SECONDS);
                throw new AssertionError("closed Socket must not be reported as a successful dispatch");
            } catch (ExecutionException expected) {
                assertTrue("failure must be a SocketException",
                        expected.getCause() instanceof SocketException);
            }
            try {
                receiver.receive(new DatagramPacket(new byte[128], 128));
                throw new AssertionError("closed Socket must not emit a UDP datagram");
            } catch (SocketTimeoutException expected) {
                // No datagram reached the receiver.
            }
            assertFalse(store.isTargetAcked("udp-socket-close-message", "android-a"));
        } finally {
            allowSocketSend.countDown();
            worker.shutdownNow();
            senderSocket.close();
            receiver.close();
        }
    }

    @Test
    public void oldContextCannotBorrowReplacementLeaseAfterPathGenerationChanges() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        DatagramSocket receiver = new DatagramSocket(0, loopback);
        DatagramSocket oldSocket = new DatagramSocket(0, loopback);
        DatagramSocket replacementSocket = new DatagramSocket(0, loopback);
        LanPathLifecycle lifecycle = new LanPathLifecycle("udp-generation-replacement-epoch");
        LanNetworkPath path = testPath();
        LanPathIdentity identity = path.identity();
        LanPathVersion oldVersion = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(identity);
        LanPathResourceOwner oldOwner = new LanPathResourceOwner(oldVersion, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanChatListenerRuntime.Lease oldLease = runtime.register(
                path.snapshotFingerprint(), oldSocket, oldVersion, oldOwner);
        LanChatDispatchContext oldContext = LanChatDispatchContext.capture(
                runtime, oldSocket, path.snapshotFingerprint(), oldLease.generation);
        LanDispatchGate pathGate = new LanDispatchGate("udp-generation-replacement-epoch");
        LanChatPathDatagramSender pathSender = new LanChatPathDatagramSender(pathGate, lifecycle);
        receiver.setSoTimeout(500);
        try {
            assertTrue(oldContext != null);
            assertTrue(oldContext.isCurrent());

            final LanPathVersion[] replacementVersion = new LanPathVersion[1];
            final LanChatDispatchContext[] replacementContext = new LanChatDispatchContext[1];
            pathGate.withPathWrite(identity, () -> {
                oldOwner.revoke();
                runtime.remove(oldLease);
                lifecycle.reconcileCompletePlan(Collections.<LanNetworkPath>emptyList());
                replacementVersion[0] = lifecycle.reconcileCompletePlan(
                        Collections.singletonList(path)).current.versionFor(identity);
                LanPathResourceOwner replacementOwner =
                        new LanPathResourceOwner(replacementVersion[0], lifecycle);
                LanChatListenerRuntime.Lease replacementLease = runtime.register(
                        path.snapshotFingerprint(), replacementSocket, replacementVersion[0], replacementOwner);
                replacementContext[0] = LanChatDispatchContext.capture(runtime, replacementSocket,
                        path.snapshotFingerprint(), replacementLease.generation);
            });
            assertTrue("recreated identity must advance Path Generation",
                    replacementVersion[0].pathGeneration > oldVersion.pathGeneration);
            assertFalse("old context must remain stale after replacement registration", oldContext.isCurrent());
            assertTrue(replacementContext[0] != null);
            assertTrue(replacementContext[0].isCurrent());

            byte[] staleBytes = "old-context-must-not-borrow-new-lease".getBytes(StandardCharsets.UTF_8);
            DatagramPacket stalePacket = new DatagramPacket(
                    staleBytes, staleBytes.length, loopback, receiver.getLocalPort());
            try {
                pathSender.send(oldContext, stalePacket);
                throw new AssertionError("old Context must not dispatch through replacement Path Generation");
            } catch (SocketException expected) {
                // The exact captured old Lease/PathVersion is stale; replacement is not substituted.
            }

            byte[] currentBytes = "replacement-generation-valid".getBytes(StandardCharsets.UTF_8);
            DatagramPacket currentPacket = new DatagramPacket(
                    currentBytes, currentBytes.length, loopback, receiver.getLocalPort());
            pathSender.send(replacementContext[0], currentPacket);
            DatagramPacket received = new DatagramPacket(new byte[128], 128);
            receiver.receive(received);
            assertEquals("replacement-generation-valid", new String(received.getData(),
                    received.getOffset(), received.getLength(), StandardCharsets.UTF_8));
            try {
                receiver.receive(new DatagramPacket(new byte[128], 128));
                throw new AssertionError("stale old Context must not emit a second datagram");
            } catch (SocketTimeoutException expected) {
                // Only the replacement context emitted a UDP datagram.
            }
        } finally {
            oldSocket.close();
            replacementSocket.close();
            receiver.close();
        }
    }



    @Test
    public void failedPrimaryPathFallsBackToSecondAuthenticatedPathExactlyOnce() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        DatagramSocket receiver = new DatagramSocket(0, loopback);
        DatagramSocket primarySocket = new DatagramSocket(0, loopback);
        DatagramSocket fallbackSocket = new DatagramSocket(0, loopback);
        receiver.setSoTimeout(1800);

        LanNetworkPath primaryPath = LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
        LanNetworkPath fallbackPath = LanNetworkPath.localInterfaceCandidate("ap0",
                (Inet4Address) InetAddress.getByName("192.168.43.1"), 24,
                (Inet4Address) InetAddress.getByName("192.168.43.255"));
        LanPathLifecycle lifecycle = new LanPathLifecycle("two-path-fallback-epoch");
        LanPathVersion primaryVersion = lifecycle.reconcileCompletePlan(
                Arrays.asList(primaryPath, fallbackPath)).current.versionFor(primaryPath.identity());
        LanPathVersion fallbackVersion = lifecycle.currentSnapshot().versionFor(fallbackPath.identity());
        LanPathResourceOwner primaryOwner = new LanPathResourceOwner(primaryVersion, lifecycle);
        LanPathResourceOwner fallbackOwner = new LanPathResourceOwner(fallbackVersion, lifecycle);

        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanChatListenerRuntime.Lease primaryLease = runtime.register(
                primaryPath.snapshotFingerprint(), primarySocket, primaryVersion, primaryOwner);
        LanChatListenerRuntime.Lease fallbackLease = runtime.register(
                fallbackPath.snapshotFingerprint(), fallbackSocket, fallbackVersion, fallbackOwner);
        long now = android.os.SystemClock.elapsedRealtime();
        // Route endpoints model authenticated LAN peers; loopback is used only by the
        // actual UDP receiver below because registry admission correctly rejects loopback.
        InetSocketAddress primaryEndpoint = new InetSocketAddress(
                InetAddress.getByName("192.168.50.3"), 8888);
        InetSocketAddress fallbackEndpoint = new InetSocketAddress(
                InetAddress.getByName("192.168.43.2"), 8888);
        registry.recordVerifiedPeer("peer-two-path", primaryPath.snapshotFingerprint(),
                primaryEndpoint, now + 1L, now + 60000L);
        registry.recordVerifiedPeer("peer-two-path", fallbackPath.snapshotFingerprint(),
                fallbackEndpoint, now, now + 60000L);

        LanChatPathRegistry.RouteBinding primaryBinding =
                LanAdaptiveRouteSelector.selectPrimaryBinding(registry, "peer-two-path",
                        primaryPath.snapshotFingerprint(), now + 2L);
        assertNotNull(primaryBinding);
        assertEquals(primaryPath.snapshotFingerprint(), primaryBinding.route.pathFingerprint);
        LanChatDispatchContext primaryContext = LanChatDispatchContext.capture(runtime,
                primarySocket, primaryPath.snapshotFingerprint(), primaryLease.generation);
        LanChatDispatchContext fallbackContext = LanChatDispatchContext.capture(runtime,
                fallbackSocket, fallbackPath.snapshotFingerprint(), fallbackLease.generation);
        assertNotNull(primaryContext);
        assertNotNull(fallbackContext);

        LanDispatchGate pathGate = new LanDispatchGate("two-path-fallback-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(pathGate, lifecycle);
        String messageId = "two-path-fallback-message";
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put("peer-two-path", primaryEndpoint);
        assertTrue(store.enqueueWithRecipientSnapshot(
                messageId, "desktop-peer", "fallback-delivery", 2234L, routes));
        LanChatTargetDispatchCoordinator coordinator =
                new LanChatTargetDispatchCoordinator(new LanChatTargetDispatchGate(),
                        new LanChatTargetDispatchCoordinator.TargetState() {
                            @Override public boolean isTargetAcked(String id, String peerId) {
                                return store.isTargetAcked(id, peerId);
                            }
                            @Override public boolean isTargetFragmentAcked(String id, String peerId, int index) {
                                return store.isTargetFragmentAcked(id, peerId, index);
                            }
                        });
        LanChatTargetDatagramDispatcher dispatcher = new LanChatTargetDatagramDispatcher(coordinator);
        try {
            // Capture a valid primary context, then simulate its socket failing before send.
            primarySocket.close();
            try {
                dispatcher.dispatchIfPending(messageId, "peer-two-path", -1, false, () ->
                        sender.send(primaryContext, new DatagramPacket(
                                "primary-must-fail".getBytes(StandardCharsets.UTF_8),
                                "primary-must-fail".length(), loopback, receiver.getLocalPort())));
                fail("closed primary socket must not dispatch");
            } catch (SocketException expected) {
                // The primary failure activates the bounded fallback plan below.
            }

            java.util.List<LanChatPathRegistry.RouteBinding> fallbackBindings =
                    LanAdaptiveRouteSelector.selectFallbackBindings(registry, "peer-two-path",
                            primaryBinding, null, now + 3L, 2);
            assertEquals(1, fallbackBindings.size());
            assertEquals(fallbackPath.snapshotFingerprint(),
                    fallbackBindings.get(0).route.pathFingerprint);
            assertTrue(registry.isCurrentBinding(fallbackBindings.get(0)));
            assertTrue(dispatcher.dispatchIfPending(messageId, "peer-two-path", -1, false, () ->
                    sender.send(fallbackContext, new DatagramPacket(
                            "fallback-once".getBytes(StandardCharsets.UTF_8),
                            "fallback-once".length(), loopback, receiver.getLocalPort()))));

            DatagramPacket received = new DatagramPacket(new byte[128], 128);
            receiver.receive(received);
            assertEquals("fallback-once", new String(received.getData(), received.getOffset(),
                    received.getLength(), StandardCharsets.UTF_8));
            assertTrue(store.acknowledge(messageId, "peer-two-path"));
            assertFalse(dispatcher.dispatchIfPending(messageId, "peer-two-path", -1, false, () -> {
                fail("ACKed fallback target must not dispatch again");
            }));
            try {
                receiver.receive(new DatagramPacket(new byte[128], 128));
                fail("fallback must emit exactly one datagram");
            } catch (SocketTimeoutException expected) {
                // No duplicate fallback send.
            }
            assertTrue(store.isTargetAcked(messageId, "peer-two-path"));
        } finally {
            primarySocket.close();
            fallbackSocket.close();
            receiver.close();
        }
    }


    @Test
    public void attemptReservationIsNotFinalAckAndFragmentBitmapRemainsAuthoritative() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        String messageId = "reserved-state-is-not-acked";
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put("android-a", new InetSocketAddress(loopback, 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(
                messageId, "desktop-peer", "reservation state body", 1236L, routes));

        assertTrue("fragment progress initializes while target is pending",
                store.initializeTargetFragmentProgress(messageId, "android-a", 2));
        assertTrue("authenticated fragment zero ACK is persisted",
                store.acknowledgeTargetFragment(messageId, "android-a", 0));
        assertTrue("attempt budget reservation succeeds",
                store.markAttempt(messageId, "android-a", "127.0.0.1:8888", ""));

        assertFalse("reserved send state must not be mistaken for final delivery ACK",
                store.isTargetAcked(messageId, "android-a"));
        assertTrue("the acknowledged fragment remains suppressed",
                store.isTargetFragmentAcked(messageId, "android-a", 0));
        assertFalse("unacknowledged fragment remains eligible after attempt reservation",
                store.isTargetFragmentAcked(messageId, "android-a", 1));

        LanChatTargetDispatchCoordinator coordinator =
                new LanChatTargetDispatchCoordinator(new LanChatTargetDispatchGate(),
                        new LanChatTargetDispatchCoordinator.TargetState() {
                            @Override public boolean isTargetAcked(String id, String peerId) {
                                return store.isTargetAcked(id, peerId);
                            }
                            @Override public boolean isTargetFragmentAcked(String id, String peerId, int index) {
                                return store.isTargetFragmentAcked(id, peerId, index);
                            }
                        });
        java.util.concurrent.atomic.AtomicInteger sends = new java.util.concurrent.atomic.AtomicInteger();
        assertTrue("reserved target may send its remaining fragment",
                coordinator.dispatchIfPending(messageId, "android-a", 1, false, () -> {
                    sends.incrementAndGet();
                    return true;
                }));
        assertFalse("already ACKed fragment must remain suppressed",
                coordinator.dispatchIfPending(messageId, "android-a", 0, false, () -> {
                    sends.incrementAndGet();
                    return true;
                }));
        assertEquals(1, sends.get());

        assertTrue("final authenticated ACK commits",
                coordinator.runExclusive(messageId, "android-a",
                        () -> store.acknowledge(messageId, "android-a")));
        assertTrue("only final ACK closes the target",
                store.isTargetAcked(messageId, "android-a"));
        assertFalse("final ACK suppresses subsequent fragment sends",
                coordinator.dispatchIfPending(messageId, "android-a", 1, false, () -> {
                    sends.incrementAndGet();
                    return true;
                }));
        assertEquals(1, sends.get());
    }


    @Test
    public void fragmentedFallbackResumesOnlyUnackedWindowAndKeepsFinalAckSeparate()
            throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        DatagramSocket receiver = new DatagramSocket(0, loopback);
        DatagramSocket primarySocket = new DatagramSocket(0, loopback);
        DatagramSocket fallbackSocket = new DatagramSocket(0, loopback);
        receiver.setSoTimeout(1200);

        LanNetworkPath primaryPath = LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
        LanNetworkPath fallbackPath = LanNetworkPath.localInterfaceCandidate("ap0",
                (Inet4Address) InetAddress.getByName("192.168.43.1"), 24,
                (Inet4Address) InetAddress.getByName("192.168.43.255"));
        LanPathLifecycle lifecycle = new LanPathLifecycle("fragment-fallback-epoch");
        lifecycle.reconcileCompletePlan(Arrays.asList(primaryPath, fallbackPath));
        LanPathVersion primaryVersion = lifecycle.versionFor(primaryPath.identity());
        LanPathVersion fallbackVersion = lifecycle.versionFor(fallbackPath.identity());
        LanPathResourceOwner primaryOwner = new LanPathResourceOwner(primaryVersion, lifecycle);
        LanPathResourceOwner fallbackOwner = new LanPathResourceOwner(fallbackVersion, lifecycle);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanChatListenerRuntime.Lease primaryLease = runtime.register(
                primaryPath.snapshotFingerprint(), primarySocket, primaryVersion, primaryOwner);
        LanChatListenerRuntime.Lease fallbackLease = runtime.register(
                fallbackPath.snapshotFingerprint(), fallbackSocket, fallbackVersion, fallbackOwner);
        long now = android.os.SystemClock.elapsedRealtime();
        InetSocketAddress primaryEndpoint = new InetSocketAddress(
                InetAddress.getByName("192.168.50.3"), 8888);
        InetSocketAddress fallbackEndpoint = new InetSocketAddress(
                InetAddress.getByName("192.168.43.2"), 8888);
        registry.recordVerifiedPeer("peer-fragment-fallback", primaryPath.snapshotFingerprint(),
                primaryEndpoint, now + 1L, now + 60000L);
        registry.recordVerifiedPeer("peer-fragment-fallback", fallbackPath.snapshotFingerprint(),
                fallbackEndpoint, now, now + 60000L);

        LanChatPathRegistry.RouteBinding primaryBinding =
                LanAdaptiveRouteSelector.selectPrimaryBinding(registry,
                        "peer-fragment-fallback", primaryPath.snapshotFingerprint(), now + 2L);
        assertNotNull(primaryBinding);
        LanChatDispatchContext primaryContext = LanChatDispatchContext.capture(runtime,
                primarySocket, primaryPath.snapshotFingerprint(), primaryLease.generation);
        LanChatDispatchContext fallbackContext = LanChatDispatchContext.capture(runtime,
                fallbackSocket, fallbackPath.snapshotFingerprint(), fallbackLease.generation);
        assertNotNull(primaryContext);
        assertNotNull(fallbackContext);

        String messageId = "fragment-fallback-resume";
        String body = new String(new char[901]).replace('\0', 'x');
        java.util.List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
        assertTrue("fixture must exercise multiple bounded fragment windows", fragments.size() > 1);
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put("peer-fragment-fallback", primaryEndpoint);
        assertTrue(store.enqueueWithRecipientSnapshot(
                messageId, "desktop-peer", body, 3234L, routes));
        assertTrue(store.initializeTargetFragmentProgress(
                messageId, "peer-fragment-fallback", fragments.size()));
        assertTrue("fragment zero was durably ACKed on Path A",
                store.acknowledgeTargetFragment(messageId, "peer-fragment-fallback", 0));

        LanDispatchGate pathGate = new LanDispatchGate("fragment-fallback-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(pathGate, lifecycle);
        LanChatTargetDispatchCoordinator coordinator =
                new LanChatTargetDispatchCoordinator(new LanChatTargetDispatchGate(),
                        new LanChatTargetDispatchCoordinator.TargetState() {
                            @Override public boolean isTargetAcked(String id, String peerId) {
                                return store.isTargetAcked(id, peerId);
                            }
                            @Override public boolean isTargetFragmentAcked(String id, String peerId, int index) {
                                return store.isTargetFragmentAcked(id, peerId, index);
                            }
                        });
        LanChatTargetDatagramDispatcher dispatcher = new LanChatTargetDatagramDispatcher(coordinator);
        try {
            primarySocket.close();
            try {
                sender.send(primaryContext, new DatagramPacket(new byte[]{0}, 1,
                        loopback, receiver.getLocalPort()));
                fail("closed primary socket must not send");
            } catch (SocketException expected) {
                // The durable target remains pending and its fragment bitmap is authoritative.
            }

            java.util.List<LanChatPathRegistry.RouteBinding> fallbackBindings =
                    LanAdaptiveRouteSelector.selectFallbackBindings(registry,
                            "peer-fragment-fallback", primaryBinding, null, now + 3L, 2);
            assertEquals(1, fallbackBindings.size());
            assertEquals(fallbackPath.snapshotFingerprint(),
                    fallbackBindings.get(0).route.pathFingerprint);

            for (int i = 0; i < fragments.size(); i++) {
                final int index = i;
                byte[] frame = ("fragment-" + i).getBytes(StandardCharsets.UTF_8);
                boolean sent = dispatcher.dispatchIfPending(messageId,
                        "peer-fragment-fallback", index, false, () ->
                                sender.send(fallbackContext, new DatagramPacket(frame, frame.length,
                                        loopback, receiver.getLocalPort())));
                assertEquals("only unacknowledged fragments may transfer to Path B",
                        i != 0, sent);
            }

            for (int i = 1; i < fragments.size(); i++) {
                DatagramPacket received = new DatagramPacket(new byte[64], 64);
                receiver.receive(received);
                assertEquals("fragment-" + i, new String(received.getData(),
                        received.getOffset(), received.getLength(), StandardCharsets.UTF_8));
                assertTrue(store.acknowledgeTargetFragment(
                        messageId, "peer-fragment-fallback", i));
            }
            StringBuilder completeBitmap = new StringBuilder(fragments.size());
            for (int i = 0; i < fragments.size(); i++) completeBitmap.append('1');
            assertEquals(completeBitmap.toString(),
                    store.loadTargetFragmentAckBitmap(messageId, "peer-fragment-fallback"));

            String fallbackKey = fallbackEndpoint.getAddress().getHostAddress()
                    + ":" + fallbackEndpoint.getPort();
            assertTrue(store.recordSuccessfulSendEndpoint(
                    messageId, "peer-fragment-fallback", fallbackKey));
            assertTrue(store.matchesExpectedAckEndpoint(messageId, "peer-fragment-fallback",
                    fallbackEndpoint.getAddress().getHostAddress(), fallbackEndpoint.getPort()));

            byte[] completionProbe = "completion-probe".getBytes(StandardCharsets.UTF_8);
            assertTrue("all fragment ACKs still require a separate completion probe",
                    dispatcher.dispatchIfPending(messageId, "peer-fragment-fallback", -1, true, () ->
                            sender.send(fallbackContext, new DatagramPacket(completionProbe,
                                    completionProbe.length, loopback, receiver.getLocalPort()))));
            DatagramPacket probe = new DatagramPacket(new byte[64], 64);
            receiver.receive(probe);
            assertEquals("completion-probe", new String(probe.getData(),
                    probe.getOffset(), probe.getLength(), StandardCharsets.UTF_8));

            assertTrue("only the final message ACK closes delivery",
                    dispatcher.runExclusive(messageId, "peer-fragment-fallback",
                            () -> store.acknowledge(messageId, "peer-fragment-fallback")));
            assertFalse(dispatcher.dispatchIfPending(messageId, "peer-fragment-fallback",
                    fragments.size() - 1, false, () -> fail("final ACK must suppress fragment resend")));
            assertTrue(store.allTargetsAcked(messageId));
        } finally {
            primarySocket.close();
            fallbackSocket.close();
            receiver.close();
        }
    }


    @Test
    public void queuedUdpProbeIsRejectedAfterSnapshotPublishWithoutAffectingOtherPath()
            throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        DatagramSocket receiverSta = new DatagramSocket(0, loopback);
        DatagramSocket receiverAp = new DatagramSocket(0, loopback);
        DatagramSocket senderSta = new DatagramSocket(0, loopback);
        DatagramSocket senderAp = new DatagramSocket(0, loopback);
        receiverSta.setSoTimeout(350);
        receiverAp.setSoTimeout(350);

        LanNetworkPath sta = LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
        LanNetworkPath ap = LanNetworkPath.localInterfaceCandidate("ap0",
                (Inet4Address) InetAddress.getByName("192.168.43.1"), 24,
                (Inet4Address) InetAddress.getByName("192.168.43.255"));
        LanPathLifecycle lifecycle = new LanPathLifecycle("queued-snapshot-probe-epoch");
        lifecycle.reconcileCompletePlan(Arrays.asList(sta, ap));
        LanPathVersion staVersion = lifecycle.versionFor(sta.identity());
        LanPathVersion apVersion = lifecycle.versionFor(ap.identity());
        LanPathResourceOwner staOwner = new LanPathResourceOwner(staVersion, lifecycle);
        LanPathResourceOwner apOwner = new LanPathResourceOwner(apVersion, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        LanChatListenerRuntime.Lease staLease = runtime.register(
                sta.snapshotFingerprint(), senderSta, staVersion, staOwner);
        LanChatListenerRuntime.Lease apLease = runtime.register(
                ap.snapshotFingerprint(), senderAp, apVersion, apOwner);
        LanChatDispatchContext staContext = LanChatDispatchContext.capture(runtime, senderSta,
                sta.snapshotFingerprint(), staLease.generation);
        LanChatDispatchContext apContext = LanChatDispatchContext.capture(runtime, senderAp,
                ap.snapshotFingerprint(), apLease.generation);
        assertTrue(staContext != null && staContext.isCurrent());
        assertTrue(apContext != null && apContext.isCurrent());

        LanDispatchGate gate = new LanDispatchGate("queued-snapshot-probe-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        ExecutorService queuedProbe = Executors.newSingleThreadExecutor();
        CountDownLatch staQueued = new CountDownLatch(1);
        CountDownLatch releaseSta = new CountDownLatch(1);
        CountDownLatch apQueued = new CountDownLatch(1);
        CountDownLatch releaseAp = new CountDownLatch(1);
        try {
            DatagramPacket staPacket = new DatagramPacket(new byte[]{1}, 1,
                    loopback, receiverSta.getLocalPort());
            Future<Boolean> staleStaSend = queuedProbe.submit(() -> {
                staQueued.countDown();
                if (!releaseSta.await(2, TimeUnit.SECONDS)) {
                    throw new AssertionError("STA queued probe release timed out");
                }
                try {
                    sender.send(staContext, staPacket);
                    return true;
                } catch (SocketException staleContext) {
                    return false;
                }
            });
            assertTrue("STA probe must reach the queue barrier", staQueued.await(1, TimeUnit.SECONDS));

            LanNetworkPath changedSta = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.51.255"));
            gate.withPathWrite(sta.identity(), () -> lifecycle.reconcileCompletePlan(
                    Arrays.asList(changedSta, ap)));
            releaseSta.countDown();
            assertFalse("queued STA probe must be rejected after new Snapshot publication",
                    staleStaSend.get(1, TimeUnit.SECONDS));
            try {
                receiverSta.receive(new DatagramPacket(new byte[64], 64));
                throw new AssertionError("stale STA Snapshot must not emit a UDP datagram");
            } catch (SocketTimeoutException expected) { }

            assertTrue("unmodified AP Path must retain dispatch authority", apContext.isCurrent());
            DatagramPacket apPacket = new DatagramPacket(new byte[]{2}, 1,
                    loopback, receiverAp.getLocalPort());
            sender.send(apContext, apPacket);
            DatagramPacket receivedAp = new DatagramPacket(new byte[64], 64);
            receiverAp.receive(receivedAp);
            assertEquals(2, receivedAp.getData()[0] & 0xff);

            Future<Boolean> staleApSend = queuedProbe.submit(() -> {
                apQueued.countDown();
                if (!releaseAp.await(2, TimeUnit.SECONDS)) {
                    throw new AssertionError("AP queued probe release timed out");
                }
                try {
                    sender.send(apContext, apPacket);
                    return true;
                } catch (SocketException staleContext) {
                    return false;
                }
            });
            assertTrue("AP probe must reach the queue barrier", apQueued.await(1, TimeUnit.SECONDS));
            LanNetworkPath changedAp = LanNetworkPath.localInterfaceCandidate("ap0",
                    (Inet4Address) InetAddress.getByName("192.168.44.1"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            gate.withPathWrite(ap.identity(), () -> lifecycle.reconcileCompletePlan(
                    Arrays.asList(changedSta, changedAp)));
            releaseAp.countDown();
            assertFalse("queued AP probe must be rejected after its Snapshot changes",
                    staleApSend.get(1, TimeUnit.SECONDS));
            try {
                receiverAp.receive(new DatagramPacket(new byte[64], 64));
                throw new AssertionError("stale AP Snapshot must not emit another UDP datagram");
            } catch (SocketTimeoutException expected) { }
        } finally {
            releaseSta.countDown();
            releaseAp.countDown();
            queuedProbe.shutdownNow();
            senderSta.close();
            senderAp.close();
            receiverSta.close();
            receiverAp.close();
        }
    }


}
