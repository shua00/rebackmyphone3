package com.example.devicefinder;

import android.content.Context;
import android.net.Network;

import org.json.JSONObject;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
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
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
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
        store = (LanChatStore) getField(service, "lanChatStore");
        assertNotNull("TrackingService must initialize its durable Outbox", store);
        Context context = service.getApplicationContext();
        // Fixed recipient snapshots intentionally admit only protocol listener ports.
        receiver = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        receiver.setSoTimeout(2500);
        primarySocket = new FailingDatagramSocket();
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

    @After
    public void tearDown() {
        LanChatTargetBuildAdmission.setBuildObserverForTests(null);
        if (primarySocket != null) primarySocket.close();
        if (fallbackSocket != null) fallbackSocket.close();
        if (receiver != null) receiver.close();
        if (controller != null) controller.destroy();
    }

    // TS 2026-12-23: the real authenticated packet builder must hit the bounded cache on ACK continuation.
    @Test
    public void serviceFragmentBuilderReusesPacketsForSamePeerButNeverAcrossPeers() throws Exception {
        final String messageId = "zl03-fragment-cache-service";
        final String body = repeat('C', 2400);
        final long createdAt = 1766500000000L;
        final java.util.List<String> builds = new java.util.concurrent.CopyOnWriteArrayList<>();
        LanChatTargetBuildAdmission.setBuildObserverForTests(
                (peerId, kind) -> builds.add(peerId + ":" + kind));
        try {
            Method builder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatFragmentPackets", String.class, String.class,
                    String.class, String.class, long.class);
            builder.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.List<byte[]> peerAFirst = (java.util.List<byte[]>) builder.invoke(
                    service, "desktop-peer", PEER_ID, messageId, body, createdAt);
            @SuppressWarnings("unchecked")
            java.util.List<byte[]> peerAContinuation = (java.util.List<byte[]>) builder.invoke(
                    service, "desktop-peer", PEER_ID, messageId, body, createdAt);
            @SuppressWarnings("unchecked")
            java.util.List<byte[]> peerB = (java.util.List<byte[]>) builder.invoke(
                    service, "desktop-peer", "another-peer", messageId, body, createdAt);

            assertSame("ACK-window continuation must reuse the original authenticated packet set",
                    peerAFirst, peerAContinuation);
            assertNotSame("another recipient must receive a separately authenticated packet set",
                    peerAFirst, peerB);
            assertEquals("only cache misses perform complete split/SHA/Base64/JSON/HMAC builds",
                    java.util.Arrays.asList(PEER_ID + ":fragment", "another-peer:fragment"), builds);
            JSONObject packetA = LanP2pProtocol.decode(peerAFirst.get(0), "your_private_secret_key");
            JSONObject packetB = LanP2pProtocol.decode(peerB.get(0), "your_private_secret_key");
            assertEquals(PEER_ID, packetA.optString("target_peer_id"));
            assertEquals("another-peer", packetB.optString("target_peer_id"));
            assertEquals(messageId, packetA.optString("message_id"));
            assertEquals(createdAt, packetA.optLong("created_at_ms"));
        } finally {
            LanChatTargetBuildAdmission.setBuildObserverForTests(null);
        }
    }

    @Test
    public void mixedTargetsBuildOnlyEligiblePeerAndUseRealPathAToPathBDispatch() throws Exception {
        final String messageId = "zl03-mixed-target-admission";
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
        assertTrue(store.enqueueWithRecipientSnapshot(messageId, "desktop-peer",
                "mixed target admission short message", System.currentTimeMillis(), recipients));

        assertTrue("ACKed target fixture must persist", store.acknowledge(messageId, ackedPeer));
        String backoffEndpointKey = "192.168.50.13:8887";
        assertTrue(store.markAttempt(messageId, backoffPeer, backoffEndpointKey, "seed"));
        assertTrue(store.markAttempt(messageId, backoffPeer, "192.168.50.99:8887", "seed"));
        assertTrue(store.markAttempt(messageId, backoffPeer, backoffEndpointKey, "seed"));
        String budgetEndpointKey = "192.168.50.15:8887";
        for (int i = 0; i < LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS; i++) {
            String endpoint = (i % 2 == 0) ? budgetEndpointKey : "192.168.50.99:8887";
            assertTrue("budget target fixture attempt " + (i + 1),
                    store.markAttempt(messageId, budgetPeer, endpoint, "seed"));
        }

        java.util.List<String> legacyBuilds = simulateLegacyUnfilteredTargetPrebuild(
                messageId, "mixed target admission short message", new java.util.concurrent.atomic.AtomicInteger());
        assertEquals("the pre-Batch-A loop would prebuild every non-ACK target, including offline/backoff/exhausted peers",
                4, legacyBuilds.size());
        assertTrue(legacyBuilds.contains(noRoutePeer + ":short"));
        assertTrue(legacyBuilds.contains(backoffPeer + ":short"));
        assertTrue(legacyBuilds.contains(budgetPeer + ":short"));

        java.util.List<String> builds = new java.util.concurrent.CopyOnWriteArrayList<>();
        LanChatTargetBuildAdmission.setBuildObserverForTests(
                (peerId, kind) -> builds.add(peerId + ":" + kind));
        try {
            Method send = TrackingService.class.getDeclaredMethod(
                    "sendLocalUdpMessage", String.class, String.class);
            send.setAccessible(true);
            send.invoke(service, "mixed target admission short message", messageId);

            DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
            receiver.receive(received);
            String payload = new String(received.getData(), received.getOffset(),
                    received.getLength(), StandardCharsets.UTF_8);
            assertTrue("eligible peer must receive the real authenticated Path B UDP packet",
                    payload.contains("chat.message"));
            assertTrue(payload.contains(messageId));
            assertEquals("only the one eligible target may enter the packet builder",
                    Collections.singletonList(PEER_ID + ":short"), builds);
        } finally {
            LanChatTargetBuildAdmission.setBuildObserverForTests(null);
        }

        java.util.Map<String, LanChatStore.Target> byPeer = new java.util.HashMap<>();
        for (LanChatStore.Target target : store.loadTargets(messageId)) byPeer.put(target.peerId, target);
        assertEquals("Path A failure and Path B dispatch are the only ready-target attempts",
                2, byPeer.get(PEER_ID).attemptCount);
        assertEquals("backoff target must not consume another attempt",
                3, byPeer.get(backoffPeer).attemptCount);
        assertEquals("exhausted target must remain exhausted",
                LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS, byPeer.get(budgetPeer).attemptCount);
        assertEquals("ACKed target must remain ACKed", "acked", byPeer.get(ackedPeer).status);
        assertEquals("no-route target must remain unattempted", 0, byPeer.get(noRoutePeer).attemptCount);
        assertEquals("Path B endpoint must be the durable final attempted endpoint",
                "192.168.51.12:8887", byPeer.get(PEER_ID).lastAttemptEndpoint);
    }

    @Test
    public void longMixedTargetsBuildFragmentsOnlyForEligiblePeerAndSendWindowOverPathB()
            throws Exception {
        final String messageId = "zl03-long-mixed-target-admission";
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
        String backoffEndpointKey = "192.168.50.13:8887";
        assertTrue(store.markAttempt(messageId, backoffPeer, backoffEndpointKey, "seed"));
        assertTrue(store.markAttempt(messageId, backoffPeer, "192.168.50.99:8887", "seed"));
        assertTrue(store.markAttempt(messageId, backoffPeer, backoffEndpointKey, "seed"));
        String budgetEndpointKey = "192.168.50.15:8887";
        for (int i = 0; i < LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS; i++) {
            String endpoint = (i % 2 == 0) ? budgetEndpointKey : "192.168.50.99:8887";
            assertTrue(store.markAttempt(messageId, budgetPeer, endpoint, "seed"));
        }

        java.util.concurrent.atomic.AtomicInteger legacyFragmentPackets =
                new java.util.concurrent.atomic.AtomicInteger();
        java.util.List<String> legacyBuilds =
                simulateLegacyUnfilteredTargetPrebuild(messageId, body, legacyFragmentPackets);
        assertEquals("legacy prebuild would run short and fragment builders for all four non-ACK targets",
                8, legacyBuilds.size());
        assertEquals("legacy prebuild would encode 4 complete 7-fragment sets",
                28, legacyFragmentPackets.get());
        // The legacy reference helper invokes the real builder and therefore warms this service's cache.
        ((LanChatFragmentPacketCache) getField(service, "lanChatFragmentPacketCache")).clear();

        java.util.List<String> builds = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.CountDownLatch fragmentBuildStarted = new java.util.concurrent.CountDownLatch(1);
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
            assertTrue("long-message target builder must start before waiting for UDP fragments",
                    fragmentBuildStarted.await(8, java.util.concurrent.TimeUnit.SECONDS));

            java.util.Set<Integer> fragmentIndexes = new java.util.HashSet<>();
            for (int i = 0; i < 7; i++) {
                DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
                receiver.receive(received);
                JSONObject packet = LanP2pProtocol.decode(received.getData(),
                        received.getOffset(), received.getLength(), "your_private_secret_key");
                assertEquals("chat.fragment", packet.optString("type"));
                assertEquals(messageId, packet.optString("message_id"));
                assertEquals(PEER_ID, packet.optString("target_peer_id"));
                assertEquals(7, packet.optInt("fragment_count"));
                fragmentIndexes.add(packet.optInt("fragment_index"));
            }
            assertEquals("all first-window fragments must arrive over the real Path B UDP socket",
                    new java.util.HashSet<>(java.util.Arrays.asList(0, 1, 2, 3, 4, 5, 6)),
                    fragmentIndexes);
            assertEquals("only the eligible target may enter short and fragment builders",
                    java.util.Arrays.asList(PEER_ID + ":short", PEER_ID + ":fragment"), builds);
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
    }

    // TS 2026-12-23: exercise the UI-facing overload through durable enqueue and real Path A→B send.
    @Test
    public void singleArgumentUiEntryPersistsAndAutomaticallyFallsBackFromPathAToPathB()
            throws Exception {
        java.util.List<String> builds = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.CountDownLatch targetBuildStarted = new java.util.concurrent.CountDownLatch(1);
        LanChatTargetBuildAdmission.setBuildObserverForTests((peerId, kind) -> {
            builds.add(peerId + ":" + kind);
            if (PEER_ID.equals(peerId)) targetBuildStarted.countDown();
        });
        receiver.setSoTimeout(6000);
        @SuppressWarnings("unchecked")
        java.util.Map<String, InetSocketAddress> verifiedRoutes =
                (java.util.Map<String, InetSocketAddress>) getField(service, "verifiedChatPeers");
        verifiedRoutes.put(PEER_ID,
                new InetSocketAddress(InetAddress.getByName("192.168.50.11"), 8887));

        String body = "single argument UI entry integration";
        Method send = TrackingService.class.getDeclaredMethod("sendLocalUdpMessage", String.class);
        send.setAccessible(true);
        send.invoke(service, body);
        assertTrue("UI persistence/send lane must reach the eligible target builder",
                targetBuildStarted.await(6, java.util.concurrent.TimeUnit.SECONDS));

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
                "192.168.51.12:8887", target.lastAttemptEndpoint);
        assertFalse("Path B UDP send is not an authenticated final chat.ack",
                store.isTargetAcked(accepted.messageId, PEER_ID));
        assertEquals("valid short input must be validated cheaply and built only for its eligible peer",
                Collections.singletonList(PEER_ID + ":short"), builds);
        LanChatTargetBuildAdmission.setBuildObserverForTests(null);
        assertTrue("Path A remains bound; only its send operation failed",
                primarySocket.isBound() && !primarySocket.isClosed());
    }

    @Test
    public void singleArgumentUiEntryRejectsOversizedBodyBeforeOutboxAdmission() throws Exception {
        String oversized = repeat('x', LanP2pFragments.MAX_MESSAGE_BYTES + 1);
        java.util.List<String> builds = new java.util.concurrent.CopyOnWriteArrayList<>();
        LanChatTargetBuildAdmission.setBuildObserverForTests(
                (peerId, kind) -> builds.add(peerId + ":" + kind));
        Method send = TrackingService.class.getDeclaredMethod("sendLocalUdpMessage", String.class);
        send.setAccessible(true);
        send.invoke(service, oversized);

        assertEquals("oversized input must not create another durable Outbox row",
                1, store.loadPending(50).size());
        assertEquals("the pre-existing fixture row must remain unchanged",
                MESSAGE_ID, store.loadPending(50).get(0).messageId);
        assertTrue("oversized input validation must not invoke the fragment/HMAC packet builder",
                builds.isEmpty());
        LanChatTargetBuildAdmission.setBuildObserverForTests(null);
    }

    /**
     * Negative-control reference for the pre-Batch-A loop: build once for every non-ACK
     * target without consulting routes, endpoint changes, retry cooldown or attempt budget.
     * It invokes the real production packet builders; only the old unfiltered orchestration
     * is modelled here, not a claim that the old source commit was checked out and executed.
     */
    @SuppressWarnings("unchecked")
    private java.util.List<String> simulateLegacyUnfilteredTargetPrebuild(
            String messageId, String body, java.util.concurrent.atomic.AtomicInteger fragmentPackets)
            throws Exception {
        Method uniqueId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
        uniqueId.setAccessible(true);
        String senderId = (String) uniqueId.invoke(service);
        Method shortBuilder = TrackingService.class.getDeclaredMethod(
                "buildAuthenticatedLanChatPacket", String.class, String.class, String.class, String.class);
        shortBuilder.setAccessible(true);
        Method fragmentBuilder = TrackingService.class.getDeclaredMethod(
                "buildAuthenticatedLanChatFragmentPackets", String.class, String.class,
                String.class, String.class, long.class);
        fragmentBuilder.setAccessible(true);
        long createdAt = store.getMessageCreatedAtMs(messageId);
        java.util.List<String> events = new java.util.ArrayList<>();
        for (LanChatStore.Target target : store.loadTargets(messageId)) {
            if (target == null || target.peerId == null || "acked".equals(target.status)) continue;
            events.add(target.peerId + ":short");
            try {
                shortBuilder.invoke(service, senderId, target.peerId, messageId, body);
            } catch (InvocationTargetException oversized) {
                events.add(target.peerId + ":fragment");
                java.util.List<byte[]> packets = (java.util.List<byte[]>) fragmentBuilder.invoke(
                        service, senderId, target.peerId, messageId, body, createdAt);
                fragmentPackets.addAndGet(packets.size());
            }
        }
        return events;
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    @Test
    public void realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB()
            throws Exception {
        receiver.setSoTimeout(8000);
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

        LanChatStore.Target target = store.loadTargets(MESSAGE_ID).get(0);
        assertEquals("primary failure and fallback each charge one endpoint attempt",
                2, target.attemptCount);
        assertEquals("fallback attempt must be durably bound to Path B",
                "192.168.51.12:8887", target.lastAttemptEndpoint);
        assertFalse("UDP transport success is not final authenticated chat.ack",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
        assertTrue("Path A test socket remains bound but its send operation failed",
                primarySocket.isBound() && !primarySocket.isClosed());
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        LanChatListenerRuntime.Lease fallbackLease = null;
        String primaryFingerprint = (String) getField(service, "rescueSocketPathFingerprint");
        for (LanChatListenerRuntime.Lease lease : runtime.snapshot()) {
            if (!primaryFingerprint.equals(lease.pathFingerprint)) fallbackLease = lease;
        }
        assertNotNull("Path B lease remains registered", fallbackLease);
        assertTrue("Path B lease remains current", runtime.isCurrent(fallbackLease));
    }

    /** Path A remains a valid bound lease but deterministically fails only at send(). */
    private static final class FailingDatagramSocket extends DatagramSocket {
        FailingDatagramSocket() throws Exception {
            super(0, InetAddress.getLoopbackAddress());
        }
        @Override public void send(DatagramPacket packet) throws IOException {
            throw new SocketException("injected Path A send failure");
        }
    }

    /** Real UDP socket that redirects only the test's synthetic LAN destination to loopback. */
    private static final class RedirectingDatagramSocket extends DatagramSocket {
        private final int receiverPort;
        RedirectingDatagramSocket(int receiverPort) throws Exception {
            super(0, InetAddress.getByName("127.0.0.1"));
            this.receiverPort = receiverPort;
        }
        @Override public void send(DatagramPacket packet) throws IOException {
            byte[] payload = new byte[packet.getLength()];
            System.arraycopy(packet.getData(), packet.getOffset(), payload, 0, packet.getLength());
            super.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), receiverPort));
        }
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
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
            LanNetworkPath pathA = LanNetworkPath.fromAndroidNetwork(networkA, "wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.50.255"));
            LanNetworkPath pathB = LanNetworkPath.fromAndroidNetwork(networkB, "wlan1",
                    (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.51.255"));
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
                    new InetSocketAddress(InetAddress.getByName("192.168.51.12"), peerPort),
                    now, now + 120_000L);
            // These peers have valid path-scoped route candidates, but the test seeds
            // ACK/cooldown/budget state so none may enter the expensive builder.
            String[] gatedPeers = {"service-backoff-peer", "service-acked-peer", "service-budget-peer"};
            String[] pathAIps = {"192.168.50.13", "192.168.50.14", "192.168.50.15"};
            String[] pathBIps = {"192.168.51.13", "192.168.51.14", "192.168.51.15"};
            for (int i = 0; i < gatedPeers.length; i++) {
                registry.recordVerifiedPeer(gatedPeers[i], fingerprintA,
                        new InetSocketAddress(InetAddress.getByName(pathAIps[i]), peerPort),
                        now, now + 120_000L);
                registry.recordVerifiedPeer(gatedPeers[i], fingerprintB,
                        new InetSocketAddress(InetAddress.getByName(pathBIps[i]), peerPort),
                        now, now + 120_000L);
            }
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
