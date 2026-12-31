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

    private static final class RecordingDatagramSocket extends DatagramSocket {
        volatile int sendCount;
        volatile CountDownLatch sendEntered;
        volatile CountDownLatch releaseSend;
        RecordingDatagramSocket() throws SocketException {
            super(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        }
        @Override public void send(DatagramPacket packet) throws java.io.IOException {
            sendCount++;
            if (sendEntered != null) sendEntered.countDown();
            if (releaseSend != null) {
                try {
                    if (!releaseSend.await(5, TimeUnit.SECONDS)) throw new SocketException("send barrier timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new SocketException("send barrier interrupted");
                }
            }
        }
    }

    private static void assertTargetSendRejected(LanChatPathDatagramSender sender,
            LanChatDispatchContext context, RecordingDatagramSocket socket,
            LanChatPathRegistry registry, LanChatPathRegistry.RouteBinding binding,
            String peerId, InetSocketAddress endpoint) throws Exception {
        byte[] bytes = new byte[]{1, 2, 3};
        try {
            sender.sendTarget(context, new DatagramPacket(bytes, bytes.length,
                    endpoint.getAddress(), endpoint.getPort()), registry, binding, peerId);
            throw new AssertionError("stale or mismatched target binding must not send");
        } catch (SocketException expected) { }
        assertEquals(0, socket.sendCount);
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
                "udp-loopback-path", senderSocket, version, owner);
        LanChatDispatchContext dispatchContext = LanChatDispatchContext.capture(
                runtime, senderSocket, "udp-loopback-path", lease.generation);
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
    public void ackThatWinsTargetGateDoesNotRunAttemptReservation() throws Exception {
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put("android-a", new InetSocketAddress(InetAddress.getLoopbackAddress(), 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(
                "ack-before-reservation", "desktop-peer", "body", 1234L, routes));
        assertTrue(store.acknowledge("ack-before-reservation", "android-a"));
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
        final int[] reservations = new int[]{0};
        final int[] sends = new int[]{0};
        boolean dispatched = dispatcher.dispatchIfPending(
                "ack-before-reservation", "android-a", -1, false,
                () -> {
                    reservations[0]++;
                    return store.markAttempt("ack-before-reservation", "android-a", "192.0.2.1:8888", "");
                },
                () -> sends[0]++);
        assertFalse(dispatched);
        assertEquals(0, reservations[0]);
        assertEquals(0, sends[0]);
        assertEquals(0, store.loadTargets("ack-before-reservation").get(0).attemptCount);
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
                "udp-socket-close-path", senderSocket, version, owner);
        LanChatDispatchContext dispatchContext = LanChatDispatchContext.capture(
                runtime, senderSocket, "udp-socket-close-path", lease.generation);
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
    public void finalSenderRejectsReplacedRouteWrongPeerAndWrongEndpoint() throws Exception {
        RecordingDatagramSocket socket = new RecordingDatagramSocket();
        LanPathLifecycle lifecycle = new LanPathLifecycle("target-binding-replacement-epoch");
        LanNetworkPath path = testPath();
        LanPathVersion version = lifecycle.reconcileCompletePlan(Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanChatListenerRuntime.Lease lease = runtime.register("udp-target-binding-path", socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, socket, "udp-target-binding-path", lease.generation);
        LanDispatchGate gate = new LanDispatchGate("target-binding-replacement-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        long now = android.os.SystemClock.elapsedRealtime();
        long observationSequence = android.os.SystemClock.elapsedRealtimeNanos();
        InetSocketAddress a = new InetSocketAddress(InetAddress.getByName("192.168.50.31"), 8888);
        InetSocketAddress b = new InetSocketAddress(InetAddress.getByName("192.168.50.32"), 8888);
        try {
            assertNotNull(context);
            registry.recordVerifiedPeer("peer-a", "udp-target-binding-path", a, now, now + 60_000L, socket, lease.generation, observationSequence);
            LanChatPathRegistry.RouteBinding old = registry.getFreshPeerRouteBinding("peer-a", "udp-target-binding-path", now + 1L);
            assertNotNull(old);
            registry.recordVerifiedPeer("peer-a", "udp-target-binding-path", b, now + 2L, now + 60_002L, socket, lease.generation, observationSequence + 1L);
            assertTargetSendRejected(sender, context, socket, registry, old, "peer-a", a);
            LanChatPathRegistry.RouteBinding current = registry.getFreshPeerRouteBinding("peer-a", "udp-target-binding-path", now + 3L);
            assertNotNull(current);
            assertTargetSendRejected(sender, context, socket, registry, current, "peer-b", b);
            assertTargetSendRejected(sender, context, socket, registry, current, "peer-a", a);
            byte[] bytes = new byte[]{4, 5, 6};
            sender.sendTarget(context, new DatagramPacket(bytes, bytes.length, b.getAddress(), b.getPort()),
                    registry, current, "peer-a");
            assertEquals(1, socket.sendCount);
        } finally {
            owner.revoke();
            runtime.remove(lease);
            socket.close();
        }
    }

    @Test
    public void finalSenderRejectsExpiredAndSuppressedRoutes() throws Exception {
        RecordingDatagramSocket socket = new RecordingDatagramSocket();
        LanPathLifecycle lifecycle = new LanPathLifecycle("target-binding-expiry-epoch");
        LanNetworkPath path = testPath();
        LanPathVersion version = lifecycle.reconcileCompletePlan(Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanChatListenerRuntime.Lease lease = runtime.register("udp-target-expiry-path", socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, socket, "udp-target-expiry-path", lease.generation);
        LanDispatchGate gate = new LanDispatchGate("target-binding-expiry-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        long now = android.os.SystemClock.elapsedRealtime();
        long observationSequence = android.os.SystemClock.elapsedRealtimeNanos();
        InetSocketAddress endpoint = new InetSocketAddress(InetAddress.getByName("192.168.50.33"), 8888);
        try {
            assertNotNull(context);
            registry.recordVerifiedPeer("peer-a", "udp-target-expiry-path", endpoint,
                    now - 2_000L, now - 1_000L, socket, lease.generation, observationSequence);
            LanChatPathRegistry.RouteBinding expired = registry.findCurrentPeerRouteBinding(
                    "peer-a", "udp-target-expiry-path", socket, lease.generation, endpoint, now - 1_500L);
            assertNotNull(expired);
            assertTargetSendRejected(sender, context, socket, registry, expired, "peer-a", endpoint);
            long fresh = android.os.SystemClock.elapsedRealtime();
            registry.recordVerifiedPeer("peer-a", "udp-target-expiry-path", endpoint,
                    fresh, fresh + 60_000L, socket, lease.generation, observationSequence + 1L);
            LanChatPathRegistry.RouteBinding suppressed = registry.getFreshPeerRouteBinding(
                    "peer-a", "udp-target-expiry-path", fresh + 1L);
            assertNotNull(suppressed);
            assertTrue(registry.recordDispatchFailure(suppressed));
            assertTargetSendRejected(sender, context, socket, registry, suppressed, "peer-a", endpoint);
        } finally {
            owner.revoke();
            runtime.remove(lease);
            socket.close();
        }
    }

    @Test
    public void routeWriteGateWaitsForAnAlreadyAuthorizedDatagram() throws Exception {
        RecordingDatagramSocket socket = new RecordingDatagramSocket();
        LanPathLifecycle lifecycle = new LanPathLifecycle("target-binding-gate-race-epoch");
        LanNetworkPath path = testPath();
        LanPathVersion version = lifecycle.reconcileCompletePlan(Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanChatListenerRuntime.Lease lease = runtime.register("udp-target-gate-race-path", socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, socket, "udp-target-gate-race-path", lease.generation);
        LanDispatchGate gate = new LanDispatchGate("target-binding-gate-race-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        long now = android.os.SystemClock.elapsedRealtime();
        InetSocketAddress a = new InetSocketAddress(InetAddress.getByName("192.168.50.34"), 8888);
        InetSocketAddress b = new InetSocketAddress(InetAddress.getByName("192.168.50.35"), 8888);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        CountDownLatch updateStarted = new CountDownLatch(1), updateFinished = new CountDownLatch(1);
        try {
            assertNotNull(context);
            long observationSequence = android.os.SystemClock.elapsedRealtimeNanos();
            registry.recordVerifiedPeer("peer-a", "udp-target-gate-race-path", a, now, now + 60_000L, socket, lease.generation, observationSequence);
            LanChatPathRegistry.RouteBinding old = registry.getFreshPeerRouteBinding("peer-a", "udp-target-gate-race-path", now + 1L);
            assertNotNull(old);
            socket.sendEntered = entered;
            socket.releaseSend = release;
            Future<?> dispatch = workers.submit(() -> {
                byte[] bytes = new byte[]{7, 8, 9};
                sender.sendTarget(context, new DatagramPacket(bytes, bytes.length, a.getAddress(), a.getPort()),
                        registry, old, "peer-a");
                return null;
            });
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            Future<?> update = workers.submit(() -> {
                updateStarted.countDown();
                try {
                    gate.withPathWrite(path.identity(), () -> registry.recordVerifiedPeer(
                            "peer-a", "udp-target-gate-race-path", b,
                            android.os.SystemClock.elapsedRealtime(),
                            android.os.SystemClock.elapsedRealtime() + 60_000L, socket, lease.generation,
                            observationSequence + 1L));
                } finally { updateFinished.countDown(); }
                return null;
            });
            assertTrue(updateStarted.await(5, TimeUnit.SECONDS));
            assertFalse(updateFinished.await(150, TimeUnit.MILLISECONDS));
            release.countDown();
            dispatch.get(5, TimeUnit.SECONDS);
            update.get(5, TimeUnit.SECONDS);
            assertTrue(updateFinished.await(1, TimeUnit.SECONDS));
            assertEquals(1, socket.sendCount);
            LanChatPathRegistry.RouteBinding replacement = registry.getFreshPeerRouteBinding(
                    "peer-a", "udp-target-gate-race-path", android.os.SystemClock.elapsedRealtime());
            assertNotNull(replacement);
            assertEquals(b, replacement.route.endpoint);
            socket.sendCount = 0;
            assertTargetSendRejected(sender, context, socket, registry, old, "peer-a", a);
        } finally {
            release.countDown();
            workers.shutdownNow();
            owner.revoke();
            runtime.remove(lease);
            socket.close();
        }
    }

    @Test
    public void pathWriteGateWinsBeforeTargetDispatchAndStaleBindingSendsNothing() throws Exception {
        RecordingDatagramSocket socket = new RecordingDatagramSocket();
        LanPathLifecycle lifecycle = new LanPathLifecycle("target-binding-update-wins-epoch");
        LanNetworkPath path = testPath();
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanChatListenerRuntime.Lease lease = runtime.register(
                "udp-target-update-wins-path", socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(
                runtime, socket, "udp-target-update-wins-path", lease.generation);
        LanDispatchGate gate = new LanDispatchGate("target-binding-update-wins-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        long now = android.os.SystemClock.elapsedRealtime();
        long observationSequence = android.os.SystemClock.elapsedRealtimeNanos();
        InetSocketAddress a = new InetSocketAddress(InetAddress.getByName("192.168.50.36"), 8888);
        InetSocketAddress b = new InetSocketAddress(InetAddress.getByName("192.168.50.37"), 8888);
        CountDownLatch updateCommitted = new CountDownLatch(1);
        CountDownLatch releaseUpdate = new CountDownLatch(1);
        CountDownLatch dispatchStarted = new CountDownLatch(1);
        CountDownLatch unexpectedSend = new CountDownLatch(1);
        socket.sendEntered = unexpectedSend;
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            assertNotNull(context);
            registry.recordVerifiedPeer("peer-a", "udp-target-update-wins-path",
                    a, now, now + 60_000L, socket, lease.generation, observationSequence);
            LanChatPathRegistry.RouteBinding old = registry.getFreshPeerRouteBinding(
                    "peer-a", "udp-target-update-wins-path", now + 1L);
            assertNotNull(old);

            Future<?> update = workers.submit(() -> {
                gate.withPathWrite(path.identity(), () -> {
                    registry.recordVerifiedPeer("peer-a", "udp-target-update-wins-path",
                            b, android.os.SystemClock.elapsedRealtime(),
                            android.os.SystemClock.elapsedRealtime() + 60_000L,
                            socket, lease.generation, observationSequence + 1L);
                    updateCommitted.countDown();
                    try {
                        if (!releaseUpdate.await(5, TimeUnit.SECONDS))
                            throw new AssertionError("update-wins barrier timed out");
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError("update-wins barrier interrupted", interrupted);
                    }
                });
                return null;
            });
            assertTrue("Path Write Gate must publish Route B before dispatch starts",
                    updateCommitted.await(5, TimeUnit.SECONDS));

            Future<?> dispatch = workers.submit(() -> {
                dispatchStarted.countDown();
                byte[] bytes = new byte[]{10, 11, 12};
                sender.sendTarget(context, new DatagramPacket(bytes, bytes.length,
                        a.getAddress(), a.getPort()), registry, old, "peer-a");
                return null;
            });
            assertTrue(dispatchStarted.await(5, TimeUnit.SECONDS));
            assertFalse("target send must remain outside while Route B owns Path Write Gate",
                    unexpectedSend.await(150, TimeUnit.MILLISECONDS));
            assertEquals(0, socket.sendCount);

            releaseUpdate.countDown();
            update.get(5, TimeUnit.SECONDS);
            try {
                dispatch.get(5, TimeUnit.SECONDS);
                throw new AssertionError("stale Route A must be rejected after Route B publication");
            } catch (ExecutionException expected) {
                assertTrue("stale binding must fail as a socket dispatch rejection",
                        expected.getCause() instanceof SocketException);
            }
            assertEquals("stale Route A must emit no datagram", 0, socket.sendCount);
            assertEquals("no send may enter the socket", 1L, unexpectedSend.getCount());
        } finally {
            releaseUpdate.countDown();
            workers.shutdownNow();
            owner.revoke();
            runtime.remove(lease);
            socket.close();
        }
    }

    @Test
    public void finalSenderRejectsMismatchedListenerSocketGenerationPathVersionAndOwner()
            throws Exception {
        RecordingDatagramSocket socketA = new RecordingDatagramSocket();
        RecordingDatagramSocket socketB = new RecordingDatagramSocket();
        LanPathLifecycle lifecycle = new LanPathLifecycle("target-binding-context-mismatch-epoch");
        LanNetworkPath pathA = testPath();
        LanNetworkPath pathB = LanNetworkPath.localInterfaceCandidate("wlan1",
                (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.51.255"));
        LanPathLifecycle.Reconciliation plan = lifecycle.reconcileCompletePlan(
                Arrays.asList(pathA, pathB));
        LanPathVersion versionA = plan.current.versionFor(pathA.identity());
        LanPathVersion versionB = plan.current.versionFor(pathB.identity());
        LanPathResourceOwner ownerA = new LanPathResourceOwner(versionA, lifecycle);
        LanPathResourceOwner ownerB = new LanPathResourceOwner(versionB, lifecycle);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanChatListenerRuntime.Lease leaseA = runtime.register(
                "udp-target-mismatch-a", socketA, versionA, ownerA);
        LanChatListenerRuntime.Lease leaseB = runtime.register(
                "udp-target-mismatch-b", socketB, versionB, ownerB);
        LanChatDispatchContext contextA = LanChatDispatchContext.capture(
                runtime, socketA, "udp-target-mismatch-a", leaseA.generation);
        LanChatDispatchContext contextB = LanChatDispatchContext.capture(
                runtime, socketB, "udp-target-mismatch-b", leaseB.generation);
        LanDispatchGate gate = new LanDispatchGate("target-binding-context-mismatch-epoch");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        long now = android.os.SystemClock.elapsedRealtime();
        InetSocketAddress endpoint = new InetSocketAddress(
                InetAddress.getByName("192.168.50.38"), 8888);
        try {
            assertNotNull(contextA);
            assertNotNull(contextB);
            registry.recordVerifiedPeer("peer-a", "udp-target-mismatch-a",
                    endpoint, now, now + 60_000L, socketA, leaseA.generation);
            LanChatPathRegistry.RouteBinding binding = registry.getFreshPeerRouteBinding(
                    "peer-a", "udp-target-mismatch-a", now + 1L);
            assertNotNull(binding);

            assertFalse(registry.isCurrentDispatchBinding(binding, "peer-a", endpoint,
                    "udp-target-mismatch-b", leaseA.registryListener, socketA,
                    versionA, ownerA, leaseA.generation, now + 2L));
            assertFalse(registry.isCurrentDispatchBinding(binding, "peer-a", endpoint,
                    "udp-target-mismatch-a", leaseB.registryListener, socketA,
                    versionA, ownerA, leaseA.generation, now + 2L));
            assertFalse(registry.isCurrentDispatchBinding(binding, "peer-a", endpoint,
                    "udp-target-mismatch-a", leaseA.registryListener, socketB,
                    versionA, ownerA, leaseA.generation, now + 2L));
            assertFalse(registry.isCurrentDispatchBinding(binding, "peer-a", endpoint,
                    "udp-target-mismatch-a", leaseA.registryListener, socketA,
                    versionB, ownerA, leaseA.generation, now + 2L));
            assertFalse(registry.isCurrentDispatchBinding(binding, "peer-a", endpoint,
                    "udp-target-mismatch-a", leaseA.registryListener, socketA,
                    versionA, ownerB, leaseA.generation, now + 2L));
            assertFalse(registry.isCurrentDispatchBinding(binding, "peer-a", endpoint,
                    "udp-target-mismatch-a", leaseA.registryListener, socketA,
                    versionA, ownerA, leaseA.generation + 1L, now + 2L));

            assertTargetSendRejected(sender, contextB, socketB, registry,
                    binding, "peer-a", endpoint);
            byte[] bytes = new byte[]{13, 14, 15};
            sender.sendTarget(contextA, new DatagramPacket(bytes, bytes.length,
                    endpoint.getAddress(), endpoint.getPort()), registry, binding, "peer-a");
            assertEquals(1, socketA.sendCount);
            assertEquals(0, socketB.sendCount);
        } finally {
            ownerA.revoke();
            ownerB.revoke();
            runtime.remove(leaseA);
            runtime.remove(leaseB);
            socketA.close();
            socketB.close();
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
                "udp-generation-path", oldSocket, oldVersion, oldOwner);
        LanChatDispatchContext oldContext = LanChatDispatchContext.capture(
                runtime, oldSocket, "udp-generation-path", oldLease.generation);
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
                        "udp-generation-path", replacementSocket, replacementVersion[0], replacementOwner);
                replacementContext[0] = LanChatDispatchContext.capture(runtime, replacementSocket,
                        "udp-generation-path", replacementLease.generation);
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
    public void failedPrimaryLeaseSelectsVerifiedFallbackAndSendsRealUdpDatagram() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        DatagramSocket receiver = new DatagramSocket(0, loopback);
        DatagramSocket primarySocket = new DatagramSocket(0, loopback);
        DatagramSocket fallbackSocket = new DatagramSocket(0, loopback);
        receiver.setSoTimeout(2500);
        String messageId = "path-a-to-path-b-real-udp";
        String peerId = "android-fallback-peer";
        InetAddress primaryAddress = InetAddress.getByName("192.168.50.11");
        InetAddress fallbackAddress = InetAddress.getByName("192.168.50.12");
        Map<String, InetSocketAddress> recipients = new LinkedHashMap<>();
        recipients.put(peerId, new InetSocketAddress(primaryAddress, 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(
                messageId, "desktop-peer", "fallback integration body", 12345L, recipients));
        assertTrue(store.markAttempt(messageId, peerId, "192.168.50.11:8888", ""));

        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanPathLifecycle lifecycle = new LanPathLifecycle("fallback-real-udp");
        LanNetworkPath pathA = testPath();
        LanNetworkPath pathB = LanNetworkPath.localInterfaceCandidate("wlan1",
                (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.51.255"));
        LanPathLifecycle.Reconciliation pathPlan = lifecycle.reconcileCompletePlan(
                Arrays.asList(pathA, pathB));
        LanPathVersion versionA = pathPlan.current.versionFor(pathA.identity());
        LanPathVersion versionB = pathPlan.current.versionFor(pathB.identity());
        LanPathResourceOwner ownerA = new LanPathResourceOwner(versionA, lifecycle);
        LanPathResourceOwner ownerB = new LanPathResourceOwner(versionB, lifecycle);
        LanChatListenerRuntime.Lease primaryLease = runtime.register("path-a", primarySocket, versionA, ownerA);
        LanChatListenerRuntime.Lease fallbackLease = runtime.register("path-b", fallbackSocket, versionB, ownerB);
        long verifiedAt = 10_000L;
        registry.recordVerifiedPeer(peerId, "path-a",
                new InetSocketAddress(primaryAddress, 8888), verifiedAt, verifiedAt + 120_000L);
        registry.recordVerifiedPeer(peerId, "path-b",
                new InetSocketAddress(fallbackAddress, 8888), verifiedAt, verifiedAt + 120_000L);

        LanChatPathRegistry.RouteBinding primary = LanAdaptiveRouteSelector.selectPrimaryBinding(
                registry, peerId, "path-a", verifiedAt + 1L);
        assertNotNull(primary);
        assertEquals("path-a", primary.route.pathFingerprint);

        // Simulate the actual Path A send failure: its socket is closed before fallback selection.
        primarySocket.close();
        assertFalse(primaryLease.isSocketUsable());
        java.util.List<LanChatPathRegistry.RouteBinding> fallbacks =
                LanAdaptiveRouteSelector.selectFallbackBindings(
                        registry, peerId, primary, "path-a", verifiedAt + 2L,
                        LanAdaptiveRouteSelector.MAX_FALLBACK_ROUTES);
        assertEquals(1, fallbacks.size());
        LanChatPathRegistry.RouteBinding fallback = fallbacks.get(0);
        assertEquals("path-b", fallback.route.pathFingerprint);
        assertTrue(registry.isCurrentBinding(fallback));
        assertTrue(runtime.isCurrent(fallbackLease));
        assertTrue(store.markAttempt(messageId, peerId, "192.168.50.12:8888", "primary-path-failed"));

        LanChatDispatchContext fallbackContext = LanChatDispatchContext.capture(
                runtime, fallbackSocket, "path-b", fallbackLease.generation);
        assertNotNull(fallbackContext);
        assertTrue(fallbackContext.isCurrent());
        LanChatPathDatagramSender pathSender =
                new LanChatPathDatagramSender(new LanDispatchGate("fallback-real-udp"), lifecycle);
        LanChatTargetDatagramDispatcher dispatcher = new LanChatTargetDatagramDispatcher(
                new LanChatTargetDispatchCoordinator(new LanChatTargetDispatchGate(),
                        new LanChatTargetDispatchCoordinator.TargetState() {
                            @Override public boolean isTargetAcked(String id, String peer) {
                                return store.isTargetAcked(id, peer);
                            }
                            @Override public boolean isTargetFragmentAcked(String id, String peer, int index) {
                                return store.isTargetFragmentAcked(id, peer, index);
                            }
                        }));
        byte[] payload = "fallback-path-b-datagram".getBytes(StandardCharsets.UTF_8);
        DatagramPacket outbound = new DatagramPacket(
                payload, payload.length, loopback, receiver.getLocalPort());
        assertTrue(dispatcher.dispatchIfPending(messageId, peerId, -1, false,
                () -> pathSender.send(fallbackContext, outbound)));

        DatagramPacket inbound = new DatagramPacket(new byte[128], 128);
        receiver.receive(inbound);
        assertEquals("fallback-path-b-datagram",
                new String(inbound.getData(), inbound.getOffset(), inbound.getLength(), StandardCharsets.UTF_8));
        assertFalse("Path A must remain closed", primaryLease.isSocketUsable());
        assertTrue("Path B lease must remain current", fallbackContext.isCurrent());

        receiver.close();
        fallbackSocket.close();
    }
}
