package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceLanFallbackIntegrationTest {
    private static final String MESSAGE_ID = "tracking-service-path-a-to-b";
    private static final String PEER_ID = "service-fallback-peer";
    private ServiceController<TrackingService> controller;
    private TrackingService service;
    private LanChatStore store;
    private DatagramSocket receiver;
    private DatagramSocket primarySocket;
    private DatagramSocket fallbackSocket;

    @Before
    public void setUp() throws Exception {
        // Each service test owns a clean durable Outbox; stale rows must not consume its retry budget.
        RuntimeEnvironment.getApplication().deleteDatabase("lan_p2p_delivery.db");
        controller = Robolectric.buildService(TrackingService.class).create();
        service = controller.get();
        // TrackingService starts a real asynchronous startup worker in onCreate(). Do not
        // publish synthetic Path A/B resources until that worker and its Listener owners are
        // fully quiescent; otherwise startup reconciliation can retire the test's Path A.
        awaitStartupAndQuiesceLanListeners();
        store = (LanChatStore) getField(service, "lanChatStore");
        assertNotNull("TrackingService must initialize its durable Outbox", store);
        Context context = service.getApplicationContext();
        // Fixed recipient snapshots intentionally admit only protocol listener ports.
        receiver = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        receiver.setSoTimeout(2500);
        primarySocket = new FailingDatagramSocket(findSiteLocalAddress());
        fallbackSocket = new RedirectingDatagramSocket(receiver.getLocalPort());

        InetAddress primaryPeerAddress = InetAddress.getByName("192.168.50.11");
        InetSocketAddress primaryEndpoint =
                new InetSocketAddress(primaryPeerAddress, 8887);
        assertTrue(store.enqueueWithRecipientSnapshot(MESSAGE_ID, "desktop-peer",
                "service fallback integration", System.currentTimeMillis(),
                Collections.singletonMap(PEER_ID, primaryEndpoint)));
        LanChatPathLifecycleAccess.install(service, primarySocket, fallbackSocket,
                primaryPeerAddress, 8887);
    }

    /**
     * Establish a deterministic boundary between real Service startup and synthetic LAN
     * path installation. This is test-fixture isolation only; production send/fallback and
     * Listener lifecycle code remain untouched.
     */
    private void awaitStartupAndQuiesceLanListeners() throws Exception {
        Thread startup = (Thread) getField(service, "startupThread");
        if (startup != null && startup != Thread.currentThread()) {
            startup.join(15_000L);
            assertFalse("TrackingService startup worker must finish before Path A/B injection",
                    startup.isAlive());
        }

        ConnectivityManager connectivity = (ConnectivityManager)
                service.getSystemService(Context.CONNECTIVITY_SERVICE);
        Method cleanupCallbacks = TrackingService.class.getDeclaredMethod(
                "cleanupNetworkCallbacks", ConnectivityManager.class);
        cleanupCallbacks.setAccessible(true);
        assertTrue("startup NetworkCallbacks must be unregistered before fixture installation",
                (Boolean) cleanupCallbacks.invoke(service, connectivity));
        // Deliver any callback already queued before unregister completed.
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // The real Listener's finally block reconciles against this plan. Publish an empty
        // desired set before closing it so the old worker cannot recreate a secondary owner.
        setField(service, "lanChatListenerPathPlan", null);
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        List<Thread> workers = new ArrayList<>();
        Thread primaryWorker = (Thread) getField(service, "rescueListenerThread");
        if (primaryWorker != null) workers.add(primaryWorker);
        for (LanChatListenerInstance instance : runtime.instanceSnapshot()) {
            Thread worker = instance == null ? null : instance.thread();
            if (worker != null && !workers.contains(worker)) workers.add(worker);
        }

        Method closeIngress = TrackingService.class.getDeclaredMethod("closeLanChatIngressSocket");
        closeIngress.setAccessible(true);
        closeIngress.invoke(service);
        for (Thread worker : workers) {
            if (worker != Thread.currentThread()) {
                worker.join(5_000L);
                assertFalse("startup Listener worker must exit before synthetic path installation: "
                        + worker.getName(), worker.isAlive());
            }
        }

        // Remove startup-only delayed retry callbacks. These tests exercise the real send
        // dispatch and fallback path, not Service startup retry scheduling.
        ((Handler) getField(service, "handler")).removeCallbacksAndMessages(null);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNull("real primary Listener must be retired before installing synthetic Path A",
                getField(service, "activeLanChatListenerInstance"));
        assertFalse("real primary Listener running flag must be cleared",
                (Boolean) getField(service, "isListeningForRescue"));
        assertTrue("all real startup Listener instances must be retired",
                runtime.instanceSnapshot().isEmpty());
    }

    @After
    public void tearDown() {
        if (primarySocket != null) primarySocket.close();
        if (fallbackSocket != null) fallbackSocket.close();
        if (receiver != null) receiver.close();
        if (controller != null) controller.destroy();
    }

    // TS 2026-12-23: exercise the UI-facing overload through durable enqueue and real Path A→B send.
    @Test
    public void singleArgumentUiEntryPersistsAndAutomaticallyFallsBackFromPathAToPathB()
            throws Exception {
        @SuppressWarnings("unchecked")
        java.util.Map<String, InetSocketAddress> verifiedRoutes =
                (java.util.Map<String, InetSocketAddress>) getField(service, "verifiedChatPeers");
        verifiedRoutes.put(PEER_ID,
                new InetSocketAddress(InetAddress.getByName("192.168.50.11"), 8887));

        String body = "single argument UI entry integration";
        Method send = TrackingService.class.getDeclaredMethod("sendLocalUdpMessage", String.class);
        send.setAccessible(true);
        send.invoke(service, body);

        DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
        receiver.receive(received);
        String payload = new String(received.getData(), received.getOffset(),
                received.getLength(), StandardCharsets.UTF_8);
        assertTrue("single-argument UI entry must reach the real Path B UDP send",
                payload.contains("chat.message"));
        assertTrue("the delivered packet must retain the accepted body", payload.contains(body));

        LanChatStore.PendingMessage accepted = null;
        for (LanChatStore.PendingMessage pending : store.loadPending(50)) {
            if (body.equals(pending.body)) {
                accepted = pending;
                break;
            }
        }
        assertNotNull("the UI entry must persist the message before network dispatch", accepted);
        assertFalse("the generated message id must be durable and non-empty",
                accepted.messageId == null || accepted.messageId.isEmpty());
        LanChatStore.Target target = store.loadTargets(accepted.messageId).get(0);
        assertEquals("the real Path A failure and Path B send each charge one attempt",
                2, target.attemptCount);
        assertEquals("Path B endpoint must be the durable last attempted endpoint",
                expectedPathBEndpoint(), target.lastAttemptEndpoint);
        assertFalse("Path B UDP send is not an authenticated final chat.ack",
                store.isTargetAcked(accepted.messageId, PEER_ID));
        assertTrue("Path A remains bound; only its send operation failed",
                primarySocket.isBound() && !primarySocket.isClosed());
    }

    @Test
    public void singleArgumentUiEntryRejectsOversizedBodyBeforeOutboxAdmission() throws Exception {
        String oversized = repeat('x', LanP2pFragments.MAX_MESSAGE_BYTES + 1);
        Method send = TrackingService.class.getDeclaredMethod("sendLocalUdpMessage", String.class);
        send.setAccessible(true);
        send.invoke(service, oversized);

        assertEquals("oversized input must not create another durable Outbox row",
                1, store.loadPending(50).size());
        assertEquals("the pre-existing fixture row must remain unchanged",
                MESSAGE_ID, store.loadPending(50).get(0).messageId);
    }



    @Test
    public void directedChallengeRecordsPeerMissOnlyAfterRealCurrentLeaseDispatchAndTimeout()
            throws Exception {
        LanPeerDiscoveryBackoff backoff =
                (LanPeerDiscoveryBackoff) getField(service, "lanPeerDiscoveryBackoff");
        String token = "service-timeout-" + java.util.UUID.randomUUID();
        long now = android.os.SystemClock.elapsedRealtime();
        assertTrue(backoff.reserve(PEER_ID, token, now));

        Method capture = TrackingService.class.getDeclaredMethod(
                "captureLanChatDispatchContext", DatagramSocket.class);
        capture.setAccessible(true);
        LanChatDispatchContext context = (LanChatDispatchContext) capture.invoke(service, fallbackSocket);
        assertNotNull("fallback Listener must expose a current dispatch lease", context);
        assertTrue(context.isCurrent());

        Method send = TrackingService.class.getDeclaredMethod("sendDirectedPeerChallenge",
                LanChatDispatchContext.class, DatagramSocket.class, String.class,
                InetAddress.class, int.class, String.class);
        send.setAccessible(true);
        InetAddress peerAddress = InetAddress.getByName("192.168.50.11");
        send.invoke(service, context, fallbackSocket, PEER_ID, peerAddress, 8888, token);

        receiver.setSoTimeout(10_000);
        DatagramPacket challenge = new DatagramPacket(new byte[4096], 4096);
        receiver.receive(challenge);
        String wire = new String(challenge.getData(), challenge.getOffset(),
                challenge.getLength(), StandardCharsets.UTF_8);
        assertTrue("the production Service must really dispatch peer.hello", wire.contains("peer.hello"));

        long deadline = android.os.SystemClock.elapsedRealtime()
                + LanChatRetryPolicy.PEER_CHALLENGE_TIMEOUT_MS + 3_000L;
        while (backoff.consecutiveMisses(PEER_ID) == 0
                && android.os.SystemClock.elapsedRealtime() < deadline) {
            Thread.sleep(20L);
        }
        assertEquals("a real dispatched challenge with no authenticated ACK records one miss",
                1, backoff.consecutiveMisses(PEER_ID));
        assertFalse("the confirmed miss must close this peer's retry window", backoff.isDue(
                PEER_ID, android.os.SystemClock.elapsedRealtime()));
    }

    @Test
    public void directedChallengeSendFailureReleasesReservationWithoutRecordingMiss()
            throws Exception {
        LanPeerDiscoveryBackoff backoff =
                (LanPeerDiscoveryBackoff) getField(service, "lanPeerDiscoveryBackoff");
        String token = "service-send-failure-" + java.util.UUID.randomUUID();
        assertTrue(backoff.reserve(PEER_ID, token, android.os.SystemClock.elapsedRealtime()));

        Method capture = TrackingService.class.getDeclaredMethod(
                "captureLanChatDispatchContext", DatagramSocket.class);
        capture.setAccessible(true);
        LanChatDispatchContext context = (LanChatDispatchContext) capture.invoke(service, primarySocket);
        assertNotNull("Path A test Listener must expose a current dispatch lease", context);

        Method send = TrackingService.class.getDeclaredMethod("sendDirectedPeerChallenge",
                LanChatDispatchContext.class, DatagramSocket.class, String.class,
                InetAddress.class, int.class, String.class);
        send.setAccessible(true);
        InetAddress peerAddress = InetAddress.getByName("192.168.50.11");
        send.invoke(service, context, primarySocket, PEER_ID, peerAddress, 8888, token);

        assertEquals("a failed socket send is not a peer miss", 0, backoff.consecutiveMisses(PEER_ID));
        assertTrue("failed dispatch must release its reservation", backoff.isDue(
                PEER_ID, android.os.SystemClock.elapsedRealtime()));
        assertEquals("Path A send failure must be observable", 1, ((FailingDatagramSocket) primarySocket)
                .attemptedPayloadCount());
    }

    // TS 2026-12-23 B4: mixed fixed recipients must remain independently gated.
    @Test
    public void mixedTargetsKeepAckedAndBackoffPeersIsolatedWhileLivePeerUsesPathBFallback()
            throws Exception {
        final String mixedMessageId = "mixed-target-path-a-to-b";
        final String ackedPeerId = "already-acked-peer";
        final String offlinePeerId = "offline-backoff-peer";
        java.util.Map<String, InetSocketAddress> recipients = new java.util.LinkedHashMap<>();
        recipients.put(ackedPeerId, new InetSocketAddress(
                InetAddress.getByName("192.168.50.13"), 8887));
        recipients.put(PEER_ID, new InetSocketAddress(
                InetAddress.getByName("192.168.50.11"), 8887));
        recipients.put(offlinePeerId, new InetSocketAddress(
                InetAddress.getByName("192.168.50.14"), 8887));
        assertTrue(store.enqueueWithRecipientSnapshot(mixedMessageId, "desktop-peer",
                "mixed recipient integration", System.currentTimeMillis(), recipients));
        assertTrue("the first target must be durably ACKed before the send snapshot",
                store.acknowledge(mixedMessageId, ackedPeerId));
        assertTrue("the no-route target starts in persisted retry backoff",
                store.markAttempt(mixedMessageId, offlinePeerId,
                        "192.168.50.14:8887", "prior-no-route"));

        Method send = TrackingService.class.getDeclaredMethod(
                "sendLocalUdpMessage", String.class, String.class);
        send.setAccessible(true);
        send.invoke(service, "mixed recipient integration", mixedMessageId);

        DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
        try {
            receiver.receive(received);
        } catch (java.net.SocketTimeoutException timeout) {
            LanChatStore.Target active = null;
            for (LanChatStore.Target item : store.loadTargets(mixedMessageId)) {
                if (PEER_ID.equals(item.peerId)) active = item;
            }
            System.err.println("MIXED Path B timeout activeTarget="
                    + (active == null ? "missing" : active.status + "/" + active.attemptCount
                            + "/" + active.lastAttemptEndpoint)
                    + " pathAAttempts=" + ((FailingDatagramSocket) primarySocket).attemptedPayloadCount()
                    + " pathBDelivered=" + ((RedirectingDatagramSocket) fallbackSocket).deliveredPayloadCount());
            throw timeout;
        }
        String payload = new String(received.getData(), received.getOffset(),
                received.getLength(), StandardCharsets.UTF_8);
        assertTrue("only the live fixed target should receive the Path B packet",
                payload.contains(mixedMessageId) && payload.contains("mixed recipient integration"));

        java.util.Map<String, LanChatStore.Target> targets = new java.util.HashMap<>();
        for (LanChatStore.Target target : store.loadTargets(mixedMessageId)) {
            targets.put(target.peerId, target);
        }
        assertEquals("ACKed target must not be sent again", 0,
                targets.get(ackedPeerId).attemptCount);
        assertEquals("primary failure and one distinct Path B endpoint each consume one attempt",
                2, targets.get(PEER_ID).attemptCount);
        assertEquals("no-route/backoff target must not be charged again in this pass", 1,
                targets.get(offlinePeerId).attemptCount);
        assertEquals("fallback endpoint evidence belongs only to the active peer",
                expectedPathBEndpoint(), targets.get(PEER_ID).lastAttemptEndpoint);
        assertTrue("the ACKed target remains durably ACKed",
                store.isTargetAcked(mixedMessageId, ackedPeerId));
        assertFalse("Path B UDP send alone must not mark the active peer delivered",
                store.isTargetAcked(mixedMessageId, PEER_ID));
        assertFalse("a mixed target set cannot become terminal while two targets remain pending",
                store.allTargetsAcked(mixedMessageId));
        assertTrue("Path A listener remains bound after send-only failure",
                primarySocket.isBound() && !primarySocket.isClosed());
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        String primaryFingerprint = (String) getField(service, "rescueSocketPathFingerprint");
        boolean currentFallbackLease = false;
        for (LanChatListenerRuntime.Lease lease : runtime.snapshot()) {
            if (!primaryFingerprint.equals(lease.pathFingerprint)
                    && runtime.isCurrent(lease)) currentFallbackLease = true;
        }
        assertTrue("Path B fallback must still be backed by a current Listener Lease",
                currentFallbackLease);
    }

    // TS 2026-12-24 ZL03-A: real Service/UDP path proves only admitted long-message targets build.
    @Test
    public void longMixedTargetsBuildFragmentsOnlyForEligiblePeerAndUsePathBFallback()
            throws Exception {
        final String messageId = "mainline-long-mixed-target-admission";
        final String backoffPeer = "service-backoff-peer";
        final String ackedPeer = "service-acked-peer";
        final String budgetPeer = "service-budget-peer";
        final String noRoutePeer = "service-no-route-peer";
        final InetSocketAddress readyEndpoint =
                new InetSocketAddress(InetAddress.getByName("192.168.50.11"), 8887);
        final InetSocketAddress backoffEndpoint =
                new InetSocketAddress(InetAddress.getByName("192.168.50.13"), 8887);
        final InetSocketAddress ackedEndpoint =
                new InetSocketAddress(InetAddress.getByName("192.168.50.14"), 8887);
        final InetSocketAddress budgetEndpoint =
                new InetSocketAddress(InetAddress.getByName("192.168.50.15"), 8887);
        final InetSocketAddress noRouteEndpoint =
                new InetSocketAddress(InetAddress.getByName("192.168.50.16"), 8887);
        java.util.Map<String, InetSocketAddress> recipients = new java.util.LinkedHashMap<>();
        recipients.put(PEER_ID, readyEndpoint);
        recipients.put(backoffPeer, backoffEndpoint);
        recipients.put(ackedPeer, ackedEndpoint);
        recipients.put(budgetPeer, budgetEndpoint);
        recipients.put(noRoutePeer, noRouteEndpoint);
        String body = repeat('L', 2000);
        assertTrue(store.enqueueWithRecipientSnapshot(messageId, "desktop-peer",
                body, System.currentTimeMillis(), recipients));
        assertTrue(store.acknowledge(messageId, ackedPeer));
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                // Advance the durable clock between same-endpoint attempts without sleeping in CI.
                store.getWritableDatabase().execSQL(
                        "UPDATE lan_outbox_targets SET last_attempt_at=? WHERE message_id=? AND peer_id=?",
                        new Object[]{System.currentTimeMillis() - 300L, messageId, backoffPeer});
            }
            assertTrue(store.markAttempt(messageId, backoffPeer, "192.168.50.13:8887", "seed"));
        }
        for (int i = 0; i < LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS; i++) {
            assertTrue(store.markAttempt(messageId, budgetPeer,
                    (i % 2 == 0) ? "192.168.50.15:8887" : "192.168.50.99:8887", "seed"));
        }
        @SuppressWarnings("unchecked")
        java.util.Map<String, InetSocketAddress> verifiedRoutes =
                (java.util.Map<String, InetSocketAddress>) getField(service, "verifiedChatPeers");
        verifiedRoutes.put(PEER_ID, readyEndpoint);
        verifiedRoutes.put(backoffPeer, backoffEndpoint);
        verifiedRoutes.put(ackedPeer, ackedEndpoint);
        verifiedRoutes.put(budgetPeer, budgetEndpoint);

        java.util.List<String> builds = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.CountDownLatch fragmentBuildStarted =
                new java.util.concurrent.CountDownLatch(1);
        LanChatTargetBuildAdmission.setBuildObserverForTests((peerId, kind) -> {
            builds.add(peerId + ":" + kind);
            if (PEER_ID.equals(peerId) && "fragment".equals(kind)) fragmentBuildStarted.countDown();
        });
        receiver.setSoTimeout(8000);
        try {
            Method send = TrackingService.class.getDeclaredMethod(
                    "sendLocalUdpMessage", String.class, String.class);
            send.setAccessible(true);
            send.invoke(service, body, messageId);
            assertTrue("long-message target builder must start before UDP receive",
                    fragmentBuildStarted.await(8, java.util.concurrent.TimeUnit.SECONDS));
            java.util.Set<Integer> indexes = new java.util.HashSet<>();
            for (int i = 0; i < 7; i++) {
                DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
                receiver.receive(received);
                JSONObject packet = LanP2pProtocol.decode(received.getData(),
                        received.getOffset(), received.getLength(), "your_private_secret_key");
                assertEquals("chat.fragment", packet.optString("type"));
                assertEquals(messageId, packet.optString("message_id"));
                assertEquals(PEER_ID, packet.optString("target_peer_id"));
                assertEquals(7, packet.optInt("fragment_count"));
                indexes.add(packet.optInt("fragment_index"));
            }
            assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(0, 1, 2, 3, 4, 5, 6)),
                    indexes);
            assertEquals(java.util.Arrays.asList(PEER_ID + ":short", PEER_ID + ":fragment"), builds);
        } finally {
            LanChatTargetBuildAdmission.setBuildObserverForTests(null);
        }
        java.util.Map<String, LanChatStore.Target> byPeer = new java.util.HashMap<>();
        for (LanChatStore.Target target : store.loadTargets(messageId)) byPeer.put(target.peerId, target);
        assertEquals(2, byPeer.get(PEER_ID).attemptCount);
        assertEquals(3, byPeer.get(backoffPeer).attemptCount);
        assertEquals(LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                byPeer.get(budgetPeer).attemptCount);
        assertEquals("acked", byPeer.get(ackedPeer).status);
        assertEquals(0, byPeer.get(noRoutePeer).attemptCount);
        assertEquals(expectedPathBEndpoint(), byPeer.get(PEER_ID).lastAttemptEndpoint);
    }

    // TS 2026-12-23 B3.1-C: long-message fallback must send only the current bounded window.
    @Test
    public void longFragmentWindowFallsBackThroughProductionSendEntryWithoutBuildingTail() throws Exception {
        final String longMessageId = "long-window-path-a-to-b";
        final String body = repeat('L', 2700); // 9 fragments: first dispatch must be bounded to 8.
        assertTrue(store.enqueueWithRecipientSnapshot(longMessageId, "desktop-peer", body,
                System.currentTimeMillis(), Collections.singletonMap(PEER_ID,
                        new InetSocketAddress(InetAddress.getByName("192.168.50.11"), 8887))));

        Method send = TrackingService.class.getDeclaredMethod(
                "sendLocalUdpMessage", String.class, String.class);
        send.setAccessible(true);
        send.invoke(service, body, longMessageId);

        java.util.Set<Integer> receivedIndexes = new java.util.HashSet<>();
        for (int i = 0; i < 8; i++) {
            DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
            receiver.receive(received);
            JSONObject decoded = LanP2pProtocol.decode(received.getData(),
                    received.getOffset(), received.getLength(), "your_private_secret_key");
            assertEquals("chat.fragment", decoded.getString("type"));
            assertEquals(longMessageId, decoded.getString("message_id"));
            assertEquals(9, decoded.getInt("fragment_count"));
            assertEquals(PEER_ID, decoded.getString("target_peer_id"));
            receivedIndexes.add(decoded.getInt("fragment_index"));
        }
        assertEquals("Path B must receive exactly one first window, not all nine fragments",
                8, receivedIndexes.size());
        for (int index = 0; index < 8; index++) {
            assertTrue("first window must contain fragment " + index, receivedIndexes.contains(index));
        }

        LanChatStore.Target target = store.loadTargets(longMessageId).get(0);
        assertEquals("primary and fallback endpoint each charge exactly one durable attempt",
                2, target.attemptCount);
        assertEquals("fallback send must record Path B endpoint",
                expectedPathBEndpoint(), target.lastAttemptEndpoint);
        assertEquals("fragment transport ACKs are not implied by UDP send",
                "000000000", store.loadTargetFragmentAckBitmap(longMessageId, PEER_ID));
        assertFalse("sending a bounded fragment window is not final delivery",
                store.isTargetAcked(longMessageId, PEER_ID));
    }

    // TS 2026-12-23 B3.1-C: ACK continuation must reuse the same encoded frame on Path B.
    @Test
    public void continuationWindowPathAFailureFallsBackWithIdenticalDatagramBytes() throws Exception {
        final String longMessageId = "continuation-window-path-a-to-b";
        final String body = repeat('C', 2700); // 9 fragments; the ACKed first window leaves index 8.
        assertTrue(store.enqueueWithRecipientSnapshot(longMessageId, "desktop-peer", body,
                System.currentTimeMillis(), Collections.singletonMap(PEER_ID,
                        new InetSocketAddress(InetAddress.getByName("192.168.50.11"), 8887))));

        Method send = TrackingService.class.getDeclaredMethod(
                "sendLocalUdpMessage", String.class, String.class);
        send.setAccessible(true);
        send.invoke(service, body, longMessageId);

        for (int i = 0; i < 8; i++) {
            DatagramPacket firstWindowPacket = new DatagramPacket(new byte[4096], 4096);
            receiver.receive(firstWindowPacket);
            JSONObject decoded = LanP2pProtocol.decode(firstWindowPacket.getData(),
                    firstWindowPacket.getOffset(), firstWindowPacket.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.fragment", decoded.getString("type"));
            assertEquals(i, decoded.getInt("fragment_index"));
        }

        // The ACK enters through an actual UDP socket bound to Path A. Its authenticated
        // source endpoint is installed as the current peer route for this listener lease.
        DatagramSocket peerSocket = new DatagramSocket(
                new InetSocketAddress(findSiteLocalAddress(), 8887));
        peerSocket.setSoTimeout(2500);
        primarySocket.setSoTimeout(2500);
        try {
            String primaryFingerprint = (String) getField(service, "rescueSocketPathFingerprint");
            LanChatPathRegistry registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
            LanChatListenerRuntime.Lease primaryLease = null;
            for (LanChatListenerRuntime.Lease lease : runtime.snapshot()) {
                if (primaryFingerprint.equals(lease.pathFingerprint)) primaryLease = lease;
            }
            assertNotNull("Path A must still own a current Listener Lease", primaryLease);
            long now = android.os.SystemClock.elapsedRealtime();
            registry.recordVerifiedPeer(PEER_ID, primaryFingerprint,
                    new InetSocketAddress(peerSocket.getLocalAddress(), peerSocket.getLocalPort()),
                    now, now + 120000L, primarySocket, primaryLease.generation,
                    android.os.SystemClock.elapsedRealtimeNanos() + 1_000_000_000L);
            LanChatDispatchContext ingress = LanChatDispatchContext.capture(
                    runtime, primarySocket, primaryFingerprint, primaryLease.generation);
            assertNotNull("ACK ingress must be bound to the current Path A lease", ingress);

            Method deviceIdMethod = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            deviceIdMethod.setAccessible(true);
            String localDeviceId = (String) deviceIdMethod.invoke(service);
            for (int index = 0; index < 8; index++) {
                JSONObject ack = LanP2pProtocol.create(
                        "chat.fragment.ack", PEER_ID, "android", "android-main");
                ack.put("target_peer_id", localDeviceId);
                ack.put("message_id", longMessageId);
                ack.put("fragment_index", index);
                ack.put("status", "received");
                byte[] bytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
                peerSocket.send(new DatagramPacket(bytes, bytes.length,
                        primarySocket.getLocalAddress(), primarySocket.getLocalPort()));
                DatagramPacket receivedAck = new DatagramPacket(new byte[4096], 4096);
                primarySocket.receive(receivedAck);
                service.handleSecondaryLanRealtimePacket(primarySocket, receivedAck,
                        android.os.SystemClock.elapsedRealtime(), ingress);
            }

            long deadline = System.currentTimeMillis() + 4000L;
            String bitmap = "";
            while (System.currentTimeMillis() < deadline) {
                bitmap = store.loadTargetFragmentAckBitmap(longMessageId, PEER_ID);
                if ("111111110".equals(bitmap)) break;
                Thread.sleep(20L);
            }
            assertEquals("all eight durable fragment ACKs must advance the bitmap",
                    "111111110", bitmap);

            boolean continuationReceived = false;
            long continuationDeadline = System.currentTimeMillis() + 4000L;
            while (System.currentTimeMillis() < continuationDeadline) {
                DatagramPacket candidate = new DatagramPacket(new byte[4096], 4096);
                try {
                    receiver.receive(candidate);
                } catch (java.net.SocketTimeoutException timeout) {
                    break;
                }
                JSONObject decoded = LanP2pProtocol.decode(candidate.getData(),
                        candidate.getOffset(), candidate.getLength(), "your_private_secret_key");
                if (longMessageId.equals(decoded.optString("message_id"))
                        && decoded.optInt("fragment_index", -1) == 8) {
                    continuationReceived = true;
                    break;
                }
            }
            assertTrue("the ACKed first window must eventually dispatch fragment 8",
                    continuationReceived);
            byte[] pathAContinuation = findFragmentPayload(
                    ((FailingDatagramSocket) primarySocket).attemptedPayloadCount(),
                    ((FailingDatagramSocket) primarySocket)::attemptedPayload,
                    longMessageId, 8);
            byte[] pathBContinuation = findFragmentPayload(
                    ((RedirectingDatagramSocket) fallbackSocket).deliveredPayloadCount(),
                    ((RedirectingDatagramSocket) fallbackSocket)::deliveredPayload,
                    longMessageId, 8);
            assertNotNull("Path A must have attempted the continuation datagram", pathAContinuation);
            assertNotNull("Path B must have delivered the continuation datagram", pathBContinuation);
            assertArrayEquals("Path B must reuse the exact Path A continuation datagram bytes",
                    pathAContinuation, pathBContinuation);
            assertNotNull("partial Path A dispatch must preserve its authenticated route for ACK continuity",
                    registry.getFreshPeerRouteBinding(PEER_ID, primaryFingerprint,
                            android.os.SystemClock.elapsedRealtime()));
            assertEquals("continuation dispatch must not charge a new Outbox retry epoch",
                    2, store.loadTargets(longMessageId).get(0).attemptCount);
            assertFalse("a continuation UDP send is not final durable delivery",
                    store.isTargetAcked(longMessageId, PEER_ID));
        } finally {
            peerSocket.close();
        }
    }

    private interface PayloadAt { byte[] get(int index); }

    private static byte[] findFragmentPayload(int count, PayloadAt payloadAt,
            String messageId, int fragmentIndex) throws Exception {
        for (int i = 0; i < count; i++) {
            byte[] payload = payloadAt.get(i);
            JSONObject decoded = LanP2pProtocol.decode(payload, 0, payload.length,
                    "your_private_secret_key");
            if (messageId.equals(decoded.optString("message_id"))
                    && decoded.optInt("fragment_index", -1) == fragmentIndex) return payload;
        }
        return null;
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    // TS 2026-12-23 B3.1-C: real Service Outbox sender, fragment windows, completion probe and final ACK.
    @Test
    public void longOutboxDeliveryAdvancesWindowsProbesCompletionAndPersistsFinalAck()
            throws Exception {
        final String longMessageId = "real-udp-long-outbox-completion";
        final String body = repeat('O', 2700);
        final Inet4Address localAddress = findSiteLocalAddress();
        DatagramSocket peerSocket = new DatagramSocket(new InetSocketAddress(localAddress, 8887));
        peerSocket.setSoTimeout(500);
        primarySocket.setSoTimeout(2500);
        try {
            ((RedirectingDatagramSocket) fallbackSocket).redirectTo(localAddress, peerSocket.getLocalPort());
            String primaryFingerprint = (String) getField(service, "rescueSocketPathFingerprint");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
            LanChatListenerRuntime.Lease primaryLease = runtime.get(primaryFingerprint);
            assertNotNull("Path A must retain its current Listener Lease", primaryLease);
            LanChatDispatchContext ingress = LanChatDispatchContext.capture(
                    runtime, primarySocket, primaryFingerprint, primaryLease.generation);
            assertNotNull("the test sender must use the current Path A dispatch context", ingress);
            LanChatPathRegistry registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
            long now = android.os.SystemClock.elapsedRealtime();
            InetSocketAddress peerEndpoint = new InetSocketAddress(
                    peerSocket.getLocalAddress(), peerSocket.getLocalPort());
            // Path A binds the actual peer source endpoint so reverse ACK ingress is authenticated.
            // Path B uses a different synthetic endpoint in the same subnet; its UDP test socket
            // redirects that endpoint to the real peer emulator, preserving distinct attempt keys.
            registry.recordVerifiedPeer(PEER_ID, primaryFingerprint, peerEndpoint,
                    now, now + 120000L, primarySocket, primaryLease.generation,
                    android.os.SystemClock.elapsedRealtimeNanos() + 1_000_000_000L);
            // Path B's test interface shares the CI runner's LAN subnet so its real
            // receive filter admits the UDP peer source. Interface identity remains distinct
            // (wlan0 vs wlan1); the sender socket redirects to the peer emulator locally.
            LanChatPathRegistry.RouteBinding fallbackBinding = null;
            for (LanChatPathRegistry.RouteBinding binding :
                    registry.getFreshPeerRouteBindings(PEER_ID, now)) {
                if (binding.route != null
                        && !primaryFingerprint.equals(binding.route.pathFingerprint)) {
                    fallbackBinding = binding;
                    break;
                }
            }
            assertNotNull("Path B must retain a second verified route for the same peer", fallbackBinding);
            String fallbackFingerprint = fallbackBinding.route.pathFingerprint;
            assertEquals("Path B route must be the distinct synthetic endpoint in the CI peer subnet",
                    expectedPathBEndpoint().split(":")[0],
                    fallbackBinding.route.endpoint.getAddress().getHostAddress());
            LanChatListenerRuntime.Lease fallbackLease = runtime.get(fallbackFingerprint);
            assertNotNull("Path B must retain its current Listener Lease", fallbackLease);
            LanChatDispatchContext receiverIngress = LanChatDispatchContext.capture(
                    runtime, fallbackSocket, fallbackFingerprint, fallbackLease.generation);
            assertNotNull("the receiver must use the current Path B dispatch context", receiverIngress);
            fallbackSocket.setSoTimeout(2500);
            String localDeviceId = (String) invoke(service, "getUniqueDeviceId");
            assertTrue(store.enqueueWithRecipientSnapshot(longMessageId, "desktop-peer", body,
                    System.currentTimeMillis(), Collections.singletonMap(PEER_ID,
                            new InetSocketAddress(InetAddress.getByName("192.168.50.11"), 8887))));

            Method send = TrackingService.class.getDeclaredMethod(
                    "sendLocalUdpMessage", String.class, String.class);
            send.setAccessible(true);
            send.invoke(service, body, longMessageId);

            // Path A fails; Path B delivers the initial bounded 8-frame flight to the UDP peer.
            List<JSONObject> initialFragments = new ArrayList<>();
            for (int index = 0; index < 8; index++) {
                JSONObject fragment;
                try {
                    fragment = receivePeerFragment(peerSocket, longMessageId, index);
                } catch (AssertionError missingWindow) {
                    LanChatStore.Target diagnosticTarget = store.loadTargets(longMessageId).get(0);
                    System.err.println("B3.1-C initial-window diagnostic index=" + index
                            + " attempts=" + diagnosticTarget.attemptCount
                            + " lastEndpoint=" + diagnosticTarget.lastAttemptEndpoint
                            + " pathAAttempts=" + ((FailingDatagramSocket) primarySocket).attemptedPayloadCount()
                            + " pathBDelivered=" + ((RedirectingDatagramSocket) fallbackSocket).deliveredPayloadCount());
                    throw missingWindow;
                }
                assertEquals(9, fragment.getInt("fragment_count"));
                initialFragments.add(fragment);
            }
            // The peer ACKs only after its reverse fragment has passed the Service's durable receive path.
            for (int index = 0; index < 8; index++) {
                JSONObject fragment = initialFragments.get(index);
                sendReverseFragmentToReceiver(peerSocket, fallbackSocket, service,
                        receiverIngress, localDeviceId, fragment);
                receiveReceiverFragmentAck(peerSocket, longMessageId, index, localDeviceId);
                sendFragmentAckToService(peerSocket, primarySocket, service, ingress,
                        longMessageId, index);
            }
            awaitFragmentBitmap(longMessageId, "111111110");

            JSONObject continuation = receivePeerFragment(peerSocket, longMessageId, 8);
            assertEquals("the next window must contain only fragment 8",
                    8, continuation.getInt("fragment_index"));
            drainPeerSocket(peerSocket);
            // Drop the first final ACK at the actual UDP socket boundary, not by racing
            // the peer-side receive helper against the receiver's asynchronous Inbox commit.
            ((RedirectingDatagramSocket) fallbackSocket).dropFirstFinalAckForMessage(longMessageId);
            sendReverseFragmentToReceiver(peerSocket, fallbackSocket, service,
                    receiverIngress, localDeviceId, continuation);
            receiveReceiverFragmentAck(peerSocket, longMessageId, 8, localDeviceId);
            sendFragmentAckToService(peerSocket, primarySocket, service, ingress,
                    longMessageId, 8);
            awaitFragmentBitmap(longMessageId, "111111111");
            awaitInboxCommitted("android:" + localDeviceId, PEER_ID, longMessageId);
            awaitFirstFinalAckDropped(longMessageId);
            // The sender must probe because the receiver's first committed ACK was lost.
            // Replaying the final fragment must hit the durable Inbox identity and re-ACK.
            JSONObject completionProbe = receivePeerFragment(peerSocket, longMessageId, 8);
            assertEquals("the sender must probe completion by repeating the last fragment",
                    8, completionProbe.getInt("fragment_index"));
            // The peer must feed that probe back through the real receiver Service path;
            // observing the probe alone cannot trigger durable Inbox reassembly.
            sendReverseFragmentToReceiver(peerSocket, fallbackSocket, service,
                    receiverIngress, localDeviceId, completionProbe);
            // A completed reassembly transitions directly to final chat.ack; it does not
            // emit another ordinary fragment ACK for the completion probe.
            JSONObject receiverFinalAck = receivePeerFinalAck(peerSocket, longMessageId);
            assertEquals("the receiver Service must emit final ACK only after Inbox commit",
                    "stored", receiverFinalAck.getString("status"));
            assertEquals("the receiver final ACK must be emitted by this Service's local identity",
                    localDeviceId, receiverFinalAck.getString("sender_peer_id"));
            assertEquals(PEER_ID, receiverFinalAck.getString("target_peer_id"));
            String receiverScope = "android:" + localDeviceId;
            // Inbox projection may mark the row displayed immediately after commit. Query
            // the durable table directly; delivery evidence must not depend on UI projection timing.
            android.database.Cursor inboxRow = store.getReadableDatabase().rawQuery(
                    "SELECT body,created_at_ms FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{receiverScope, PEER_ID, longMessageId});
            try {
                assertTrue("the reverse UDP receive chain must durably commit the reassembled Inbox message",
                        inboxRow.moveToFirst());
                assertEquals("Inbox body must equal the reassembled UTF-8 message", body, inboxRow.getString(0));
                assertEquals("Inbox creation time must preserve the sender's fragment-session identity",
                        completionProbe.getLong("created_at_ms"), inboxRow.getLong(1));
            } finally {
                inboxRow.close();
            }
            assertTrue("all durable fragments must be released after Inbox commit",
                    store.loadIncomingFragments(receiverScope, PEER_ID, longMessageId,
                            android.os.SystemClock.elapsedRealtime()).isEmpty());

            JSONObject finalAck = LanP2pProtocol.create(
                    "chat.ack", PEER_ID, "android", "android-main");
            finalAck.put("target_peer_id", (String) invoke(service, "getUniqueDeviceId"));
            finalAck.put("message_id", longMessageId);
            finalAck.put("status", "stored");
            byte[] finalAckBytes = LanP2pProtocol.encode(finalAck, "your_private_secret_key");
            peerSocket.send(new DatagramPacket(finalAckBytes, finalAckBytes.length,
                    primarySocket.getLocalAddress(), primarySocket.getLocalPort()));
            DatagramPacket inboundFinalAck = new DatagramPacket(new byte[4096], 4096);
            primarySocket.receive(inboundFinalAck);
            service.handleSecondaryLanRealtimePacket(primarySocket, inboundFinalAck,
                    android.os.SystemClock.elapsedRealtime(), ingress);

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (System.nanoTime() < deadline && !store.isTargetAcked(longMessageId, PEER_ID)) {
                Thread.sleep(10L);
            }
            assertTrue("authenticated final chat.ack must persist the Outbox target terminal state",
                    store.isTargetAcked(longMessageId, PEER_ID));
            assertTrue("the one-recipient Outbox row must be terminal only after final chat.ack",
                    store.allTargetsAcked(longMessageId));
            assertEquals("continuation fallback must remain in the initial Path A/B attempt epoch",
                    2, store.loadTargets(longMessageId).get(0).attemptCount);
        } finally {
            peerSocket.close();
            ((RedirectingDatagramSocket) fallbackSocket).redirectTo(
                    InetAddress.getByName("127.0.0.1"), receiver.getLocalPort());
        }
    }

    private static void drainPeerSocket(DatagramSocket peerSocket) throws Exception {
        int previousTimeout = peerSocket.getSoTimeout();
        peerSocket.setSoTimeout(1);
        try {
            while (true) {
                DatagramPacket stale = new DatagramPacket(new byte[4096], 4096);
                try {
                    peerSocket.receive(stale);
                } catch (java.net.SocketTimeoutException drained) {
                    return;
                }
            }
        } finally {
            peerSocket.setSoTimeout(previousTimeout);
        }
    }

    private static JSONObject receivePeerFragment(DatagramSocket peerSocket,
            String messageId, int expectedIndex) throws Exception {
        return receivePeerFragment(peerSocket, messageId, expectedIndex, null);
    }

    private static JSONObject receivePeerFragment(DatagramSocket peerSocket,
            String messageId, int expectedIndex,
            java.util.concurrent.atomic.AtomicBoolean droppedFinalAck) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
            try {
                peerSocket.receive(packet);
            } catch (java.net.SocketTimeoutException timeout) {
                continue;
            }
            JSONObject decoded = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                    packet.getLength(), "your_private_secret_key");
            if ("chat.ack".equals(decoded.optString("type"))
                    && messageId.equals(decoded.optString("message_id"))) {
                // TS 2026-12-23 B3.1-C: deliberately drop the first final ACK to model UDP loss.
                if (droppedFinalAck != null) droppedFinalAck.set(true);
                System.err.println("B3.1-C simulated loss of first final chat.ack message=" + messageId);
                continue;
            }
            if ("chat.fragment".equals(decoded.optString("type"))
                    && messageId.equals(decoded.optString("message_id"))
                    && decoded.optInt("fragment_index", -1) == expectedIndex) return decoded;
        }
        System.err.println("B3.1-C peer fragment timeout expectedIndex=" + expectedIndex
                + " message=" + messageId + " peerPort=" + peerSocket.getLocalPort());
        throw new AssertionError("timed out waiting for peer fragment " + expectedIndex
                + " message=" + messageId);
    }

    private static void sendReverseFragmentToReceiver(DatagramSocket peerSocket,
            DatagramSocket receiverSocket, TrackingService service,
            LanChatDispatchContext receiverIngress, String localDeviceId,
            JSONObject outgoingFragment) throws Exception {
        JSONObject inbound = LanP2pProtocol.create(
                "chat.fragment", PEER_ID, "android", "android-main");
        inbound.put("target_peer_id", localDeviceId);
        inbound.put("message_id", outgoingFragment.getString("message_id"));
        inbound.put("fragment_index", outgoingFragment.getInt("fragment_index"));
        inbound.put("fragment_count", outgoingFragment.getInt("fragment_count"));
        inbound.put("total_bytes", outgoingFragment.getInt("total_bytes"));
        inbound.put("sha256", outgoingFragment.getString("sha256"));
        inbound.put("created_at_ms", outgoingFragment.getLong("created_at_ms"));
        inbound.put("fragment_data", outgoingFragment.getString("fragment_data"));
        inbound.put("display_name", "remote-peer");
        byte[] bytes = LanP2pProtocol.encode(inbound, "your_private_secret_key");
        peerSocket.send(new DatagramPacket(bytes, bytes.length,
                receiverSocket.getLocalAddress(), receiverSocket.getLocalPort()));
        DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
        receiverSocket.receive(received);
        service.handleSecondaryLanRealtimePacket(receiverSocket, received,
                android.os.SystemClock.elapsedRealtime(), receiverIngress);
        System.err.println("B3.1-C reverse receive index=" + outgoingFragment.getInt("fragment_index")
                + " source=" + received.getAddress().getHostAddress() + ":" + received.getPort()
                + " bytes=" + received.getLength()
                + " ingressCurrent=" + receiverIngress.isCurrent()
                + " pathBDelivered=" + ((RedirectingDatagramSocket) receiverSocket).deliveredPayloadCount());
    }

    private static void receiveReceiverFragmentAck(DatagramSocket peerSocket,
            String messageId, int expectedIndex, String receiverDeviceId) throws Exception {
        System.err.println("B3.1-C waiting receiver ACK expectedIndex=" + expectedIndex
                + " expectedSender=" + receiverDeviceId);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
            try {
                peerSocket.receive(packet);
            } catch (java.net.SocketTimeoutException timeout) {
                continue;
            }
            JSONObject decoded = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                    packet.getLength(), "your_private_secret_key");
            System.err.println("B3.1-C peer inbound type=" + decoded.optString("type")
                    + " message=" + decoded.optString("message_id")
                    + " index=" + decoded.optInt("fragment_index", -1)
                    + " sender=" + decoded.optString("sender_peer_id"));
            if ("chat.fragment.ack".equals(decoded.optString("type"))
                    && messageId.equals(decoded.optString("message_id"))
                    && expectedIndex == decoded.optInt("fragment_index", -1)
                    && receiverDeviceId.equals(decoded.optString("sender_peer_id"))) {
                System.err.println("B3.1-C matched receiver ACK index=" + expectedIndex);
                return;
            }
        }
        throw new AssertionError("timed out waiting for durable receiver fragment ACK index="
                + expectedIndex + " message=" + messageId);
    }

    private static JSONObject receiveCompletionProbeAndReceiverFinalAck(
            DatagramSocket peerSocket, String messageId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        boolean completionProbeSeen = false;
        JSONObject finalAck = null;
        while (System.nanoTime() < deadline && (!completionProbeSeen || finalAck == null)) {
            DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
            try {
                peerSocket.receive(packet);
            } catch (java.net.SocketTimeoutException timeout) {
                continue;
            }
            JSONObject decoded = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                    packet.getLength(), "your_private_secret_key");
            if ("chat.fragment".equals(decoded.optString("type"))
                    && messageId.equals(decoded.optString("message_id"))
                    && decoded.optInt("fragment_index", -1) == 8) {
                completionProbeSeen = true;
            } else if ("chat.ack".equals(decoded.optString("type"))
                    && messageId.equals(decoded.optString("message_id"))) {
                finalAck = decoded;
            }
        }
        assertTrue("the sender must emit a completion probe after all durable fragment ACKs",
                completionProbeSeen);
        if (finalAck == null) throw new AssertionError(
                "timed out waiting for receiver final chat.ack message=" + messageId);
        return finalAck;
    }

    private static JSONObject receivePeerFinalAck(DatagramSocket peerSocket,
            String messageId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        while (System.nanoTime() < deadline) {
            DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
            try {
                peerSocket.receive(packet);
            } catch (java.net.SocketTimeoutException timeout) {
                continue;
            }
            JSONObject decoded = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                    packet.getLength(), "your_private_secret_key");
            if ("chat.ack".equals(decoded.optString("type"))
                    && messageId.equals(decoded.optString("message_id"))) return decoded;
        }
        throw new AssertionError("timed out waiting for receiver final chat.ack message=" + messageId);
    }

    private static void sendFragmentAckToService(DatagramSocket peerSocket,
            DatagramSocket ingressSocket, TrackingService service, LanChatDispatchContext ingress,
            String messageId, int index) throws Exception {
        JSONObject ack = LanP2pProtocol.create(
                "chat.fragment.ack", PEER_ID, "android", "android-main");
        ack.put("target_peer_id", (String) invoke(service, "getUniqueDeviceId"));
        ack.put("message_id", messageId);
        ack.put("fragment_index", index);
        ack.put("status", "received");
        byte[] bytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
        peerSocket.send(new DatagramPacket(bytes, bytes.length,
                ingressSocket.getLocalAddress(), ingressSocket.getLocalPort()));
        DatagramPacket inbound = new DatagramPacket(new byte[4096], 4096);
        ingressSocket.receive(inbound);
        service.handleSecondaryLanRealtimePacket(ingressSocket, inbound,
                android.os.SystemClock.elapsedRealtime(), ingress);
    }

    private void awaitFragmentBitmap(String messageId, String expected) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        String actual = null;
        while (System.nanoTime() < deadline) {
            actual = store.loadTargetFragmentAckBitmap(messageId, PEER_ID);
            if (expected.equals(actual)) return;
            Thread.sleep(10L);
        }
        System.err.println("B3.1-C bitmap timeout message=" + messageId
                + " expected=" + expected + " actual=" + actual);
        assertEquals("durable selective ACK bitmap must reach the expected window boundary",
                expected, actual);
    }

    private void awaitInboxCommitted(String receiverScope, String senderId,
            String messageId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            android.database.Cursor cursor = store.getReadableDatabase().rawQuery(
                    "SELECT 1 FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{receiverScope, senderId, messageId});
            try {
                if (cursor.moveToFirst()) return;
            } finally {
                cursor.close();
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("receiver did not durably commit Inbox before final ACK loss");
    }

    private void awaitFirstFinalAckDropped(String messageId) throws Exception {
        RedirectingDatagramSocket redirect = (RedirectingDatagramSocket) fallbackSocket;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (redirect.wasFirstFinalAckDropped()) return;
            Thread.sleep(10L);
        }
        throw new AssertionError("receiver did not attempt the first final chat.ack for " + messageId);
    }

    @Test
    public void realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB()
            throws Exception {
        Method send = TrackingService.class.getDeclaredMethod(
                "sendLocalUdpMessage", String.class, String.class);
        send.setAccessible(true);
        send.invoke(service, "service fallback integration", MESSAGE_ID);

        DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
        receiver.receive(received);
        String payload = new String(received.getData(), received.getOffset(),
                received.getLength(), StandardCharsets.UTF_8);
        assertTrue("Path B must receive the authenticated production chat packet",
                payload.contains("chat.message"));
        assertTrue("Path B packet must contain the fixed message id",
                payload.contains(MESSAGE_ID));

        // Assert Path A ownership at the dispatch boundary, before the later ACK-grace
        // route planner can legitimately schedule a separate refresh.
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        String primaryFingerprint = (String) getField(service, "rescueSocketPathFingerprint");
        LanChatListenerRuntime.Lease primaryLease = runtime.get(primaryFingerprint);
        assertTrue("Path A send failure must not retire its still-current listener: "
                        + ((FailingDatagramSocket) primarySocket).closeDiagnostics()
                        + " primaryLeaseCurrent=" + runtime.isCurrent(primaryLease),
                primarySocket.isBound() && !primarySocket.isClosed()
                        && runtime.isCurrent(primaryLease));

        LanChatStore.Target target = store.loadTargets(MESSAGE_ID).get(0);
        assertEquals("primary failure and fallback each charge one endpoint attempt",
                2, target.attemptCount);
        assertEquals("fallback attempt must be durably bound to Path B",
                expectedPathBEndpoint(), target.lastAttemptEndpoint);
        assertFalse("UDP transport success is not final authenticated chat.ack",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
        LanChatListenerRuntime.Lease fallbackLease = null;
        for (LanChatListenerRuntime.Lease lease : runtime.snapshot()) {
            if (!primaryFingerprint.equals(lease.pathFingerprint)) fallbackLease = lease;
        }
        assertNotNull("Path B lease remains registered", fallbackLease);
        assertTrue("Path B lease remains current", runtime.isCurrent(fallbackLease));
        LanChatPathRegistry registry =
                (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
        long routeCheckAt = android.os.SystemClock.elapsedRealtime();
        LanChatPathRegistry.RouteBinding failedPrimary =
                registry.getFreshPeerRouteBinding(PEER_ID, primaryFingerprint, routeCheckAt);
        assertNotNull("Path A remains a valid authenticated ingress route for reverse ACKs", failedPrimary);
        assertFalse("Path A is suppressed only for future outbound dispatch",
                registry.isDispatchEligible(failedPrimary));
        LanChatPathRegistry.RouteBinding verifiedFallback =
                registry.getFreshPeerRouteBinding(PEER_ID, fallbackLease.pathFingerprint, routeCheckAt);
        assertNotNull("verified Path B route must remain current", verifiedFallback);
        assertTrue(registry.isDispatchEligible(verifiedFallback));
    }

    @Test
    public void serviceOutboxPlannerArmsOneDeadlineAndCancelsItAfterFinalAck() throws Exception {
        LanChatOutboxWakeTimer timer =
                (LanChatOutboxWakeTimer) getField(service, "lanChatOutboxWakeTimer");
        Method plan = TrackingService.class.getDeclaredMethod("scheduleLanChatRetryFromOutbox");
        plan.setAccessible(true);

        long before = System.currentTimeMillis();
        plan.invoke(service);
        assertTrue("real Service planner must arm its owned scheduled wake",
                timer.hasPendingWake());
        long firstDeadline = timer.deadlineAtMs();
        assertTrue("unattempted fixed target uses the first bounded retry delay",
                firstDeadline >= before + LanChatRetryPolicy.OUTBOX_RETRY_FIRST_DELAY_MS - 100L
                        && firstDeadline <= before + LanChatRetryPolicy.OUTBOX_RETRY_FIRST_DELAY_MS + 1000L);
        long firstGeneration = timer.generation();

        plan.invoke(service);
        assertEquals("replanning later must not replace or postpone the earlier wake",
                firstGeneration, timer.generation());
        assertEquals(firstDeadline, timer.deadlineAtMs());

        assertTrue("authenticated final ACK must commit the only target",
                store.acknowledge(MESSAGE_ID, PEER_ID));
        plan.invoke(service);
        assertFalse("terminal Outbox rows must not retain a scheduled retry wake",
                timer.hasPendingWake());
        assertEquals(Long.MAX_VALUE, timer.deadlineAtMs());
        assertTrue("cancellation must invalidate the earlier callback generation",
                timer.generation() > firstGeneration);
    }

    @Test
    public void realServiceScheduledWakeRunsRetryAndUsesPathBFallback() throws Exception {
        assertTrue("seed a persisted completed attempt so the Service computes a near deadline",
                store.markAttempt(MESSAGE_ID, PEER_ID, "192.168.50.11:8887", "wake-seed"));
        LanChatOutboxWakeTimer timer =
                (LanChatOutboxWakeTimer) getField(service, "lanChatOutboxWakeTimer");
        Method plan = TrackingService.class.getDeclaredMethod("scheduleLanChatRetryFromOutbox");
        plan.setAccessible(true);

        long before = System.currentTimeMillis();
        plan.invoke(service);
        assertTrue("the Service must arm the real scheduler, not a test-only wake path",
                timer.hasPendingWake());
        assertTrue("the persisted first-attempt backoff should be near 250ms",
                timer.deadlineAtMs() >= before + 100L
                        && timer.deadlineAtMs() <= before + 1000L);

        DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
        receiver.receive(received);
        String payload = new String(received.getData(), received.getOffset(),
                received.getLength(), StandardCharsets.UTF_8);
        assertTrue("scheduled Service wake must enter the production chat send path",
                payload.contains("chat.message") && payload.contains(MESSAGE_ID));
        assertTrue("the scheduled retry must exercise the injected Path A send failure",
                ((FailingDatagramSocket) primarySocket).attemptedPayloadCount() > 0);

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        LanChatStore.Target target = null;
        while (System.nanoTime() < deadline) {
            List<LanChatStore.Target> targets = store.loadTargets(MESSAGE_ID);
            if (!targets.isEmpty()) target = targets.get(0);
            if (target != null && target.attemptCount >= 3) break;
            Thread.sleep(10L);
        }
        assertNotNull("the durable target must remain present after scheduled retry", target);
        assertTrue("the wake must persist Path A failure and Path B fallback attempts",
                target.attemptCount >= 3);
        assertEquals("the final attempted endpoint must be the verified Path B route",
                expectedPathBEndpoint(), target.lastAttemptEndpoint);
        assertFalse("UDP fallback success is not a final authenticated ACK",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
    }

    @Test
    public void serviceDestroyClosesItsOutboxWakeTimerAndInvalidatesCallback() throws Exception {
        LanChatOutboxWakeTimer timer =
                (LanChatOutboxWakeTimer) getField(service, "lanChatOutboxWakeTimer");
        assertTrue(timer.scheduleAt(System.currentTimeMillis() + 60_000L));
        assertTrue(timer.hasPendingWake());

        controller.destroy();
        controller = null;

        assertFalse("Service teardown must cancel the owned wake", timer.hasPendingWake());
        assertEquals(Long.MAX_VALUE, timer.deadlineAtMs());
        assertFalse("a destroyed Service timer cannot accept another wake",
                timer.scheduleAt(System.currentTimeMillis() + 1L));
    }

    @Test
    public void currentVersionedIngressLeaseAcquiresAndReleasesMulticastLockExactlyOnce() throws Exception {
        LockProbe probe = prepareLockProbe(primarySocket);
        WifiManager.MulticastLock lock = (WifiManager.MulticastLock) getField(service, "multicastLock");
        assertNotNull(lock);
        assertFalse("quiesced startup must not retain a Listener lock", lock.isHeld());
        assertTrue("current exact Listener/Socket/Lease/Owner may acquire", acquireLock(probe, true));
        assertTrue("lock must be held before READY/receive", lock.isHeld());
        assertSame(probe.instance, getField(service, "multicastLockOwner"));
        releaseLock(probe.instance);
        assertFalse("owner retirement releases lock", lock.isHeld());
        assertNull(getField(service, "multicastLockOwner"));
        releaseLock(probe.instance);
        assertFalse("duplicate release is idempotent", lock.isHeld());
    }

    @Test
    public void rejectedAdmissionStaleLeaseAndLegacyNoLeaseNeverAcquireMulticastLock() throws Exception {
        LockProbe probe = prepareLockProbe(primarySocket);
        WifiManager.MulticastLock lock = (WifiManager.MulticastLock) getField(service, "multicastLock");
        assertFalse("legacy/no-lease admission must not acquire", acquireLock(probe, false));
        assertFalse(lock.isHeld());
        assertFalse("missing exact DispatchContext must not acquire", invokeAcquire(probe, null, true));
        assertFalse(lock.isHeld());
        setField(service, "rescueSocketRef", null);
        assertFalse("bind/publication failure must not acquire before the exact Socket is published",
                acquireLock(probe, true));
        assertFalse(lock.isHeld());
        setField(service, "rescueSocketRef", probe.socket);
        probe.instance.requestStop();
        assertFalse("revoked/stale Lease must not acquire", acquireLock(probe, true));
        assertFalse(lock.isHeld());
        setField(service, "activeLanChatListenerInstance", null);
        assertFalse("rejected/replaced admission must not acquire", acquireLock(probe, true));
        assertFalse(lock.isHeld());
    }

    @Test
    public void staleListenerReleaseCannotReleaseReplacementOwnersMulticastLock() throws Exception {
        LockProbe oldProbe = prepareLockProbe(primarySocket);
        assertTrue(acquireLock(oldProbe, true));
        releaseLock(oldProbe.instance);
        LanChatListenerRuntime runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        LanChatListenerRuntime.Lease replacementLease = null;
        for (LanChatListenerRuntime.Lease lease : runtime.snapshot()) {
            if (lease.socket == fallbackSocket) replacementLease = lease;
        }
        assertNotNull("Path B must expose its exact Runtime Lease", replacementLease);
        LanChatListenerInstance replacement = new LanChatListenerInstance(
                replacementLease.pathFingerprint, replacementLease.pathVersion, replacementLease.resourceOwner);
        assertTrue(replacement.attachSocket(fallbackSocket));
        Thread replacementThread = new Thread(() -> { }, "test-replacement-listener");
        assertTrue(replacement.attachThread(replacementThread));
        setField(service, "activeLanChatListenerInstance", replacement);
        setField(service, "rescueListenerThread", replacementThread);
        setField(service, "rescueSocketRef", fallbackSocket);
        setField(service, "rescueSocketPathFingerprint", replacement.pathFingerprint);
        LockProbe replacementProbe = new LockProbe(replacement, fallbackSocket, replacementThread,
                replacementLease.pathVersion, LanChatDispatchContext.capture(runtime, fallbackSocket,
                        replacementLease.pathFingerprint, replacementLease.generation));
        assertNotNull(replacementProbe.context);
        assertTrue("replacement current owner may acquire after old owner releases",
                acquireLock(replacementProbe, true));
        WifiManager.MulticastLock lock = (WifiManager.MulticastLock) getField(service, "multicastLock");
        assertTrue(lock.isHeld());
        releaseLock(oldProbe.instance);
        assertTrue("stale old Listener must not release replacement owner's lock", lock.isHeld());
        assertSame(replacement, getField(service, "multicastLockOwner"));
        releaseLock(replacement);
        assertFalse(lock.isHeld());
    }

    private LockProbe prepareLockProbe(DatagramSocket socket) throws Exception {
        LanChatListenerInstance instance =
                (LanChatListenerInstance) getField(service, "activeLanChatListenerInstance");
        assertNotNull("synthetic Path A Listener must be installed", instance);
        LanChatListenerRuntime runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        LanChatListenerRuntime.Lease lease = runtime.get(instance.pathFingerprint, instance.role);
        assertNotNull("Path A must have a current Runtime Lease", lease);
        Thread thread = new Thread(() -> { }, "test-primary-listener");
        assertTrue(instance.attachThread(thread));
        setField(service, "rescueListenerThread", thread);
        setField(service, "rescueSocketRef", socket);
        LanChatDispatchContext context = LanChatDispatchContext.capture(runtime, socket,
                instance.pathFingerprint, lease.generation);
        assertNotNull(context);
        return new LockProbe(instance, socket, thread, lease.pathVersion, context);
    }

    private boolean acquireLock(LockProbe probe, boolean required) throws Exception {
        return invokeAcquire(probe, probe.context, required);
    }

    private boolean invokeAcquire(LockProbe probe, LanChatDispatchContext context, boolean required)
            throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(
                "acquireLanMulticastLockForCurrentListener", LanChatListenerInstance.class,
                DatagramSocket.class, Thread.class, long.class, LanPathVersion.class,
                LanChatDispatchContext.class, boolean.class);
        method.setAccessible(true);
        long generation = ((AtomicLong) getField(service, "lanSocketGeneration")).get();
        return (Boolean) method.invoke(service, probe.instance, probe.socket, probe.thread,
                generation, probe.pathVersion, context, required);
    }

    private void releaseLock(LanChatListenerInstance owner) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(
                "releaseLanMulticastLock", LanChatListenerInstance.class);
        method.setAccessible(true);
        method.invoke(service, owner);
    }

    private static final class LockProbe {
        final LanChatListenerInstance instance;
        final DatagramSocket socket;
        final Thread thread;
        final LanPathVersion pathVersion;
        final LanChatDispatchContext context;
        LockProbe(LanChatListenerInstance instance, DatagramSocket socket, Thread thread,
                LanPathVersion pathVersion, LanChatDispatchContext context) {
            this.instance = instance; this.socket = socket; this.thread = thread;
            this.pathVersion = pathVersion; this.context = context;
        }
    }

    /** Path A remains a valid bound lease but deterministically fails only at send(). */
    private static final class FailingDatagramSocket extends DatagramSocket {
        private final List<byte[]> attemptedPayloads = Collections.synchronizedList(new ArrayList<byte[]>());
        private final java.util.concurrent.atomic.AtomicInteger closeCalls =
                new java.util.concurrent.atomic.AtomicInteger();
        private volatile String firstCloseStack = "";
        FailingDatagramSocket(InetAddress bindAddress) throws Exception {
            super(0, bindAddress);
        }
        @Override public void send(DatagramPacket packet) throws IOException {
            byte[] payload = new byte[packet.getLength()];
            System.arraycopy(packet.getData(), packet.getOffset(), payload, 0, packet.getLength());
            attemptedPayloads.add(payload);
            throw new SocketException("injected Path A send failure");
        }
        @Override public void close() {
            if (closeCalls.incrementAndGet() == 1) {
                StringBuilder trace = new StringBuilder();
                for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
                    trace.append(frame).append(" <- ");
                    if (trace.length() >= 1800) break;
                }
                firstCloseStack = trace.toString();
            }
            super.close();
        }
        String closeDiagnostics() {
            return "bound=" + isBound() + ",closed=" + isClosed()
                    + ",closeCalls=" + closeCalls.get() + ",firstCloseStack=" + firstCloseStack;
        }
        int attemptedPayloadCount() { return attemptedPayloads.size(); }
        byte[] attemptedPayload(int index) { return attemptedPayloads.get(index).clone(); }
    }

    /** Real UDP socket that redirects only the test's synthetic LAN destination to loopback. */
    private static final class RedirectingDatagramSocket extends DatagramSocket {
        private volatile InetAddress destinationAddress = InetAddress.getLoopbackAddress();
        private volatile int receiverPort;
        private volatile String dropFirstFinalAckMessageId;
        private final java.util.concurrent.atomic.AtomicBoolean firstFinalAckDropped =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        private final DatagramSocket siteLocalRelay;
        private final List<byte[]> deliveredPayloads = Collections.synchronizedList(new ArrayList<byte[]>());
        RedirectingDatagramSocket(int receiverPort) throws Exception {
            // Keep the ordinary fallback fixture on loopback; a separate real UDP relay is
            // used only when a test explicitly redirects the remote peer to a LAN address.
            super(0, InetAddress.getByName("127.0.0.1"));
            this.receiverPort = receiverPort;
            this.siteLocalRelay = new DatagramSocket(0, findSiteLocalAddress());
        }
        void redirectTo(InetAddress address, int port) {
            this.destinationAddress = address;
            this.receiverPort = port;
        }
        void dropFirstFinalAckForMessage(String messageId) {
            dropFirstFinalAckMessageId = messageId;
            firstFinalAckDropped.set(false);
        }
        boolean wasFirstFinalAckDropped() { return firstFinalAckDropped.get(); }
        @Override public void send(DatagramPacket packet) throws IOException {
            byte[] payload = new byte[packet.getLength()];
            System.arraycopy(packet.getData(), packet.getOffset(), payload, 0, packet.getLength());
            String dropMessageId = dropFirstFinalAckMessageId;
            if (dropMessageId != null) {
                String wire = new String(payload, StandardCharsets.UTF_8);
                if (wire.contains("\"type\":\"chat.ack\"")
                        && wire.contains("\"message_id\":\"" + dropMessageId + "\"")
                        && firstFinalAckDropped.compareAndSet(false, true)) {
                    return;
                }
            }
            deliveredPayloads.add(payload.clone());
            DatagramPacket redirected = new DatagramPacket(payload, payload.length,
                    destinationAddress, receiverPort);
            if (destinationAddress.isLoopbackAddress()) super.send(redirected);
            else siteLocalRelay.send(redirected);
        }
        @Override public void close() {
            super.close();
            siteLocalRelay.close();
        }
        int deliveredPayloadCount() { return deliveredPayloads.size(); }
        byte[] deliveredPayload(int index) { return deliveredPayloads.get(index).clone(); }
    }

    private static InterfaceAddress findSiteLocalInterfaceAddress() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            NetworkInterface network = interfaces.nextElement();
            if (!network.isUp() || network.isLoopback()) continue;
            for (InterfaceAddress item : network.getInterfaceAddresses()) {
                InetAddress address = item.getAddress();
                if (address instanceof Inet4Address && address.isSiteLocalAddress()
                        && !address.isLoopbackAddress()) return item;
            }
        }
        throw new AssertionError("CI runner has no usable site-local IPv4 interface");
    }

    private static Inet4Address alternateAddressInSameSubnet(Inet4Address address,
            short prefixLength) throws Exception {
        return alternateAddressInSameSubnet(address, prefixLength, null);
    }

    private static Inet4Address alternateAddressInSameSubnet(Inet4Address address,
            short prefixLength, Inet4Address excluded) throws Exception {
        int prefix = prefixLength & 0xffff;
        if (prefix < 1 || prefix > 30) {
            throw new AssertionError("CI LAN prefix must leave usable IPv4 host addresses: " + prefix);
        }
        byte[] bytes = address.getAddress();
        long ip = ((bytes[0] & 0xffL) << 24) | ((bytes[1] & 0xffL) << 16)
                | ((bytes[2] & 0xffL) << 8) | (bytes[3] & 0xffL);
        long mask = (0xffffffffL << (32 - prefix)) & 0xffffffffL;
        long network = ip & mask;
        long broadcast = network | (~mask & 0xffffffffL);
        for (long candidate = network + 1; candidate < broadcast; candidate++) {
            if (candidate == ip) continue;
            byte[] alternate = new byte[] {
                    (byte) (candidate >>> 24), (byte) (candidate >>> 16),
                    (byte) (candidate >>> 8), (byte) candidate };
            Inet4Address result = (Inet4Address) InetAddress.getByAddress(alternate);
            if (excluded == null || !excluded.equals(result)) return result;
        }
        throw new AssertionError("cannot choose a distinct Path B host in CI LAN subnet");
    }

    private static String expectedPathBEndpoint() throws Exception {
        InterfaceAddress local = findSiteLocalInterfaceAddress();
        Inet4Address pathBPeer = alternateAddressInSameSubnet(
                (Inet4Address) local.getAddress(), local.getNetworkPrefixLength(),
                alternateAddressInSameSubnet((Inet4Address) local.getAddress(),
                        local.getNetworkPrefixLength()));
        return pathBPeer.getHostAddress() + ":8887";
    }

    private static Inet4Address findSiteLocalAddress() throws Exception {
        return (Inet4Address) findSiteLocalInterfaceAddress().getAddress();
    }

    private static Inet4Address calculateBroadcast(Inet4Address address, int prefixLength)
            throws Exception {
        byte[] bytes = address.getAddress().clone();
        for (int bit = prefixLength; bit < 32; bit++) {
            int byteIndex = bit / 8;
            bytes[byteIndex] = (byte) (bytes[byteIndex] | (1 << (7 - (bit % 8))));
        }
        return (Inet4Address) InetAddress.getByAddress(bytes);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object invoke(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    /**
     * Installs two independently versioned real socket leases into the Service-owned
     * registries. No fake dispatcher or alternate fallback implementation is used.
     */
    private static final class LanChatPathLifecycleAccess {
        static void install(TrackingService service, DatagramSocket socketA, DatagramSocket socketB,
                InetAddress peerAddress, int peerPort) throws Exception {
            LanPathLifecycle lifecycle = (LanPathLifecycle) getField(service, "lanPathLifecycle");
            LanChatPathRegistry registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
            // Android hides Network construction from application code. Robolectric can
            // instantiate the SDK stub reflectively; distinct interface names keep path identities
            // independent while sharing the same synthetic Network object.
            Constructor<Network> networkConstructor = Network.class.getDeclaredConstructor();
            networkConstructor.setAccessible(true);
            Network networkA = networkConstructor.newInstance();
            Network networkB = networkA;
            InterfaceAddress localInterface = findSiteLocalInterfaceAddress();
            Inet4Address localAddress = (Inet4Address) localInterface.getAddress();
            Inet4Address localBroadcast = localInterface.getBroadcast() instanceof Inet4Address
                    ? (Inet4Address) localInterface.getBroadcast()
                    : calculateBroadcast(localAddress, localInterface.getNetworkPrefixLength());
            LanNetworkPath pathA = LanNetworkPath.fromAndroidNetwork(networkA, "wlan0",
                    localAddress, localInterface.getNetworkPrefixLength(), localBroadcast);
            // Use the same physical LAN subnet for the loopback peer emulator while keeping
            // a distinct interface identity so Path A and Path B still have separate leases.
            Inet4Address pathBLocalAddress = alternateAddressInSameSubnet(
                    localAddress, localInterface.getNetworkPrefixLength());
            Inet4Address pathBPeerAddress = alternateAddressInSameSubnet(localAddress,
                    localInterface.getNetworkPrefixLength(), pathBLocalAddress);
            LanNetworkPath pathB = LanNetworkPath.fromAndroidNetwork(networkB, "wlan1",
                    pathBLocalAddress, localInterface.getNetworkPrefixLength(), localBroadcast);
            LanTransferPathSet pathSet = LanTransferPathSet.select(
                    Arrays.asList(pathA, pathB), Collections.<LanNetworkPath>emptyList(),
                    Collections.<String>emptySet());
            LanChatListenerPathPlan listenerPlan =
                    LanChatListenerPathPlan.from(pathSet, networkA);
            LanPathLifecycle.Reconciliation plan = lifecycle.reconcileCompletePlan(Arrays.asList(pathA, pathB));
            LanPathVersion versionA = plan.current.versionFor(pathA.identity());
            LanPathVersion versionB = plan.current.versionFor(pathB.identity());
            LanPathResourceOwner ownerA = new LanPathResourceOwner(versionA, lifecycle);
            LanPathResourceOwner ownerB = new LanPathResourceOwner(versionB, lifecycle);
            String fingerprintA = pathA.diagnosticFingerprint();
            String fingerprintB = pathB.diagnosticFingerprint();
            runtime.register(fingerprintA, socketA, versionA, ownerA);
            runtime.register(fingerprintB, socketB, versionB, ownerB);
            LanChatListenerInstance primaryInstance =
                    new LanChatListenerInstance(fingerprintA, versionA, ownerA);
            assertTrue(primaryInstance.attachSocket(socketA));
            assertTrue(runtime.installInstance(primaryInstance));
            setField(service, "activeLanChatListenerInstance", primaryInstance);
            setField(service, "lanChatListenerPathPlan", listenerPlan);
            setField(service, "rescueSocketBoundPath", pathA);
            setField(service, "lanChatBoundWifiNetwork", networkA);
            // Runtime.register atomically publishes its exact Listener into PathRegistry.
            // Do not register a second Listener here: replacing that object would invalidate
            // the Runtime Lease's identity-based currentness check.
            long now = android.os.SystemClock.elapsedRealtime();
            registry.recordVerifiedPeer(PEER_ID, fingerprintA,
                    new InetSocketAddress(peerAddress, peerPort), now, now + 120_000L);
            registry.recordVerifiedPeer(PEER_ID, fingerprintB,
                    new InetSocketAddress(pathBPeerAddress, peerPort),
                    now, now + 120_000L);
            Field primaryPath = service.getClass().getDeclaredField("rescueSocketPathFingerprint");
            primaryPath.setAccessible(true);
            primaryPath.set(service, fingerprintA);
            Field primarySocket = service.getClass().getDeclaredField("rescueSocketRef");
            primarySocket.setAccessible(true);
            primarySocket.set(service, socketA);
            ((AtomicLong) getField(service, "lanSocketGeneration")).set(0L);
        }
    }
}
