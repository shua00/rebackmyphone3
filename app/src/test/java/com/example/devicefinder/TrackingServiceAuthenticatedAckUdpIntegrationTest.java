package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Handler;
import android.os.Looper;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.InterfaceAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Enumeration;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceAuthenticatedAckUdpIntegrationTest {
    private static final String DB_NAME = "lan_p2p_delivery.db";
    private static final String PEER_ID = "ack-udp-peer";
    private static final String MESSAGE_ID = "ack-udp-real-ingress";
    private ServiceController<TrackingService> controller;
    private TrackingService service;
    private LanChatStore store;
    private DatagramSocket ingressSocket;
    private DatagramSocket peerSocket;
    private LanChatDispatchContext ingressContext;
    private LanChatPathRegistry registry;
    private LanChatListenerRuntime runtime;
    private LanPathLifecycle lifecycle;
    private LanPathResourceOwner owner;
    private LanChatListenerRuntime.Lease lease;
    private String pathKey;
    private Inet4Address localAddress;
    private InetSocketAddress peerEndpoint;

    @Before public void setUp() throws Exception {
        RuntimeEnvironment.getApplication().deleteDatabase(DB_NAME);
        controller = Robolectric.buildService(TrackingService.class).create();
        service = controller.get();
        awaitStartupAndQuiesceLanListeners();
        store = (LanChatStore) getField(service, "lanChatStore");
        assertNotNull(store);
        localAddress = findSiteLocalAddress();
        peerSocket = new DatagramSocket(new InetSocketAddress(localAddress, 8887));
        peerSocket.setSoTimeout(2000);
        ingressSocket = new DatagramSocket(new InetSocketAddress(localAddress, 0));
        ingressSocket.setSoTimeout(2000);

        lifecycle = (LanPathLifecycle) getField(service, "lanPathLifecycle");
        LanDispatchGate gate = (LanDispatchGate) getField(service, "lanDispatchGate");
        registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
        runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        Inet4Address broadcast = findBroadcast(localAddress);
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                "ack-test-iface", localAddress, 24, broadcast);
        pathKey = path.identity().stableKey();
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        owner = new LanPathResourceOwner(version, lifecycle);
        lease = runtime.register(pathKey, ingressSocket, version, owner);
        ingressContext = LanChatDispatchContext.capture(
                runtime, ingressSocket, pathKey, lease.generation);
        assertNotNull(ingressContext);

        peerEndpoint = new InetSocketAddress(localAddress, 8887);
        long now = android.os.SystemClock.elapsedRealtime();
        registry.recordVerifiedPeer(PEER_ID, pathKey, peerEndpoint, now,
                now + 120000L, ingressSocket, lease.generation);
        assertTrue(store.enqueueWithRecipientSnapshot(MESSAGE_ID, "desktop-peer",
                "ack durable test", System.currentTimeMillis(),
                Collections.singletonMap(PEER_ID, peerEndpoint)));
    }

    @After public void tearDown() {
        if (peerSocket != null) peerSocket.close();
        if (ingressSocket != null) ingressSocket.close();
        if (controller != null) controller.destroy();
        RuntimeEnvironment.getApplication().deleteDatabase(DB_NAME);
    }

    @Test public void authenticatedAckArrivesThroughRealUdpSocketAndPersistsOutboxTarget()
            throws Exception {
        LanPeerDiscoveryBackoff backoff =
                (LanPeerDiscoveryBackoff) getField(service, "lanPeerDiscoveryBackoff");
        long probeAt = android.os.SystemClock.elapsedRealtime();
        assertTrue(backoff.recordMissIfDue(PEER_ID, probeAt));
        long backoffDeadline = backoff.deadlineElapsedMs(PEER_ID);
        String reservationToken = "current-ack-reservation";
        assertTrue(backoff.reserve(PEER_ID, reservationToken, backoffDeadline));
        @SuppressWarnings("unchecked")
        java.util.Map<String, Long> probeTimes =
                (java.util.Map<String, Long>) getField(service, "lanChatRouteProbeLastAtElapsedMs");
        probeTimes.put(PEER_ID, probeAt);

        sendAck(PEER_ID, MESSAGE_ID);
        DatagramPacket received = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, received,
                android.os.SystemClock.elapsedRealtime(), ingressContext);
        awaitTargetAck(true);
        assertTrue(store.allTargetsAcked(MESSAGE_ID));
        assertEquals("a current ACK with a current Peer×Path binding clears discovery backoff",
                0, backoff.consecutiveMisses(PEER_ID));
        assertFalse("a current verified ACK releases the matching discovery reservation",
                backoff.release(PEER_ID, reservationToken));
        assertFalse("a current verified ACK clears the Peer probe timestamp",
                probeTimes.containsKey(PEER_ID));

        // A replay is still authenticated but the durable ACK transition is idempotent.
        sendAck(PEER_ID, MESSAGE_ID);
        DatagramPacket duplicate = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, duplicate,
                android.os.SystemClock.elapsedRealtime(), ingressContext);
        Thread.sleep(250L);
        assertTrue("duplicate authenticated ACK must not regress the durable delivered state",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
        assertTrue(store.allTargetsAcked(MESSAGE_ID));
    }

    @Test public void productionPathSenderAndRemoteUdpPeerCompleteMessageAckSession()
            throws Exception {
        LanDispatchGate gate = (LanDispatchGate) getField(service, "lanDispatchGate");
        LanChatPathDatagramSender sender = new LanChatPathDatagramSender(gate, lifecycle);
        String localDeviceId = (String) invoke(service, "getUniqueDeviceId");
        JSONObject message = LanP2pProtocol.create(
                "chat.message", localDeviceId, "android", "android-main");
        message.put("target_peer_id", PEER_ID);
        message.put("message_id", MESSAGE_ID);
        message.put("body", "two-endpoint UDP delivery round trip");
        byte[] bytes = LanP2pProtocol.encode(message, "your_private_secret_key");
        DatagramPacket outbound = new DatagramPacket(
                bytes, bytes.length, peerEndpoint.getAddress(), peerEndpoint.getPort());

        // The production Path-Gated sender emits the actual UDP datagram; the remote
        // endpoint is a separate bound socket, not a mocked DatagramSend callback.
        sender.send(ingressContext, outbound);
        byte[] peerBuffer = new byte[4096];
        DatagramPacket delivered = new DatagramPacket(peerBuffer, peerBuffer.length);
        peerSocket.receive(delivered);
        assertEquals(ingressSocket.getLocalPort(), delivered.getPort());
        JSONObject decoded = LanP2pProtocol.decode(
                delivered.getData(), delivered.getOffset(), delivered.getLength(),
                "your_private_secret_key");
        assertEquals("chat.message", decoded.optString("type"));
        assertEquals(MESSAGE_ID, decoded.optString("message_id"));
        assertEquals("two-endpoint UDP delivery round trip", decoded.optString("body"));

        // The peer returns an authenticated ACK over the reverse UDP direction.
        sendAck(PEER_ID, MESSAGE_ID);
        DatagramPacket returnedAck = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, returnedAck,
                android.os.SystemClock.elapsedRealtime(), ingressContext);
        awaitTargetAck(true);
        assertTrue(store.allTargetsAcked(MESSAGE_ID));
    }

    @Test public void longFragmentMessageArrivesThroughRealUdpIngressAndCommitsInboxBeforeFinalAck()
            throws Exception {
        final String incomingMessageId = "real-udp-long-inbox-commit";
        final String body = repeat('R', 2700);
        final long createdAtMs = System.currentTimeMillis();
        final String receiverScope = "android:" + (String) invoke(service, "getUniqueDeviceId");
        java.util.List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
        assertEquals(9, fragments.size());

        for (int index = 0; index < fragments.size(); index++) {
            LanP2pFragments.Fragment fragment = fragments.get(index);
            JSONObject envelope = LanP2pProtocol.create(
                    "chat.fragment", PEER_ID, "android", "android-main");
            envelope.put("target_peer_id", (String) invoke(service, "getUniqueDeviceId"));
            envelope.put("message_id", incomingMessageId);
            envelope.put("fragment_index", fragment.index);
            envelope.put("fragment_count", fragment.count);
            envelope.put("total_bytes", fragment.totalBytes);
            envelope.put("sha256", fragment.sha256);
            envelope.put("created_at_ms", createdAtMs);
            envelope.put("fragment_data", fragment.base64Data);
            envelope.put("display_name", "remote long-message sender");
            byte[] bytes = LanP2pProtocol.encode(envelope, "your_private_secret_key");
            peerSocket.send(new DatagramPacket(bytes, bytes.length, localAddress,
                    ingressSocket.getLocalPort()));

            DatagramPacket inbound = receiveActualUdpPacket();
            service.handleSecondaryLanRealtimePacket(ingressSocket, inbound,
                    android.os.SystemClock.elapsedRealtime(), ingressContext);

            DatagramPacket fragmentAckPacket = new DatagramPacket(new byte[4096], 4096);
            peerSocket.receive(fragmentAckPacket);
            JSONObject fragmentAck = LanP2pProtocol.decode(fragmentAckPacket.getData(),
                    fragmentAckPacket.getOffset(), fragmentAckPacket.getLength(),
                    "your_private_secret_key");
            assertEquals("each durable fragment must be ACKed over the real reverse UDP socket",
                    "chat.fragment.ack", fragmentAck.getString("type"));
            assertEquals(incomingMessageId, fragmentAck.getString("message_id"));
            assertEquals(index, fragmentAck.getInt("fragment_index"));

            if (index == fragments.size() - 1) {
                DatagramPacket finalAckPacket = new DatagramPacket(new byte[4096], 4096);
                peerSocket.receive(finalAckPacket);
                JSONObject finalAck = LanP2pProtocol.decode(finalAckPacket.getData(),
                        finalAckPacket.getOffset(), finalAckPacket.getLength(),
                        "your_private_secret_key");
                assertEquals("chat.ack", finalAck.getString("type"));
                assertEquals(incomingMessageId, finalAck.getString("message_id"));
                assertEquals("stored", finalAck.getString("status"));
            }
        }

        boolean inboxCommitted = false;
        for (LanChatStore.IncomingMessage incoming : store.loadUndisplayedIncoming(receiverScope, 50)) {
            if (incomingMessageId.equals(incoming.messageId)) {
                assertEquals("the Inbox must contain the exact reassembled UTF-8 body",
                        body, incoming.body);
                inboxCommitted = true;
            }
        }
        assertTrue("the final chat.ack may only follow a durable Inbox commit", inboxCommitted);
        assertTrue("successful Inbox commit must clear the durable partial fragment session",
                store.loadIncomingFragments(receiverScope, PEER_ID, incomingMessageId,
                        System.currentTimeMillis()).isEmpty());
    }

    /**
     * Wait for real Service startup to finish, then retire its callback and Listener owners
     * before installing this test's synthetic Path/Lease. This preserves the real UDP ingress
     * and ACK processing under test while isolating startup reconciliation from the fixture.
     */
    private void awaitStartupAndQuiesceLanListeners() throws Exception {
        Thread startup = (Thread) getField(service, "startupThread");
        if (startup != null && startup != Thread.currentThread()) {
            startup.join(15_000L);
            assertFalse("TrackingService startup worker must finish before synthetic Path installation",
                    startup.isAlive());
        }

        ConnectivityManager connectivity = (ConnectivityManager)
                service.getSystemService(Context.CONNECTIVITY_SERVICE);
        Method cleanupCallbacks = TrackingService.class.getDeclaredMethod(
                "cleanupNetworkCallbacks", ConnectivityManager.class);
        cleanupCallbacks.setAccessible(true);
        assertTrue("startup NetworkCallbacks must be unregistered before fixture installation",
                (Boolean) cleanupCallbacks.invoke(service, connectivity));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        setField(service, "lanChatListenerPathPlan", null);
        LanChatListenerRuntime listenerRuntime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        List<Thread> workers = new ArrayList<>();
        Thread primaryWorker = (Thread) getField(service, "rescueListenerThread");
        if (primaryWorker != null) workers.add(primaryWorker);
        for (LanChatListenerInstance instance : listenerRuntime.instanceSnapshot()) {
            Thread worker = instance == null ? null : instance.thread();
            if (worker != null && !workers.contains(worker)) workers.add(worker);
        }

        Method closeIngress = TrackingService.class.getDeclaredMethod("closeLanChatIngressSocket");
        closeIngress.setAccessible(true);
        closeIngress.invoke(service);
        for (Thread worker : workers) {
            if (worker != Thread.currentThread()) {
                worker.join(5_000L);
                assertFalse("real Listener worker must exit before synthetic Path installation: "
                        + worker.getName(), worker.isAlive());
            }
        }

        ((Handler) getField(service, "handler")).removeCallbacksAndMessages(null);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNull("real primary Listener must be retired before synthetic Path installation",
                getField(service, "activeLanChatListenerInstance"));
        assertFalse("real primary Listener running flag must be cleared",
                (Boolean) getField(service, "isListeningForRescue"));
        assertTrue("all real startup Listener instances must be retired",
                listenerRuntime.instanceSnapshot().isEmpty());
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    @Test public void authenticatedAckFromWrongPeerCannotCompleteRecipientSnapshot()
            throws Exception {
        sendAck("unadmitted-peer", MESSAGE_ID);
        DatagramPacket received = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, received,
                android.os.SystemClock.elapsedRealtime(), ingressContext);
        Thread.sleep(250L);
        assertFalse("authenticated identity alone cannot ACK another peer's target",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
    }

    @Test public void authenticatedAckFromWrongSourceEndpointCannotCompleteRecipientSnapshot()
            throws Exception {
        DatagramSocket alternateEndpoint =
                new DatagramSocket(new InetSocketAddress(localAddress, 8889));
        try {
            sendAckFrom(alternateEndpoint, PEER_ID, MESSAGE_ID);
            DatagramPacket received = receiveActualUdpPacket(8889);
            service.handleSecondaryLanRealtimePacket(ingressSocket, received,
                    android.os.SystemClock.elapsedRealtime(), ingressContext);
            Thread.sleep(250L);
            assertFalse("peer identity from an unverified source endpoint cannot ACK the target",
                    store.isTargetAcked(MESSAGE_ID, PEER_ID));
        } finally {
            alternateEndpoint.close();
        }
    }

    @Test public void ackReceivedAfterLeaseRevocationCannotPersist() throws Exception {
        owner.revoke();
        runtime.remove(lease);
        sendAck(PEER_ID, MESSAGE_ID);
        DatagramPacket received = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, received,
                android.os.SystemClock.elapsedRealtime(), ingressContext);
        Thread.sleep(250L);
        assertFalse("an ACK first observed after lease retirement has no ingress receipt",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
    }

    @Test public void capturedFragmentAckMayPersistAfterLeaseRetirementButCannotAuthorizeContinuation()
            throws Exception {
        final String longMessageId = "fragment-ack-receipt-retired-lease";
        final String body = repeat('F', 2700);
        assertTrue(store.enqueueWithRecipientSnapshot(longMessageId, "desktop-peer", body,
                System.currentTimeMillis(), Collections.singletonMap(PEER_ID, peerEndpoint)));
        assertTrue(store.initializeTargetFragmentProgress(longMessageId, PEER_ID, 9));

        Method capture = TrackingService.class.getDeclaredMethod(
                "captureLanChatAckIngressReceipt", String.class, String.class,
                InetAddress.class, int.class, LanChatDispatchContext.class,
                String.class, int.class);
        capture.setAccessible(true);
        Object receipt = capture.invoke(service, longMessageId, PEER_ID,
                peerEndpoint.getAddress(), peerEndpoint.getPort(), ingressContext,
                "chat.fragment.ack", 0);
        assertNotNull("fragment ACK receipt must be captured before lease retirement", receipt);

        owner.revoke();
        runtime.remove(lease);
        assertFalse(ingressContext.isCurrent());

        Class<?> receiptType = Class.forName("com.example.devicefinder.LanChatAckIngressReceipt");
        Method process = TrackingService.class.getDeclaredMethod(
                "processAuthenticatedLanChatFragmentAck", String.class, String.class,
                InetAddress.class, int.class, int.class, LanChatStore.class,
                LanChatDispatchContext.class, long.class, boolean.class, receiptType);
        process.setAccessible(true);
        process.invoke(service, longMessageId, PEER_ID, peerEndpoint.getAddress(),
                peerEndpoint.getPort(), 0, store, ingressContext,
                android.os.SystemClock.elapsedRealtime(), true, receipt);

        assertEquals("the already-captured fragment ACK may finish only its durable bitmap mutation",
                "100000000", store.loadTargetFragmentAckBitmap(longMessageId, PEER_ID));
        assertFalse("a fragment receipt cannot mark whole-message delivery",
                store.isTargetAcked(longMessageId, PEER_ID));
        peerSocket.setSoTimeout(250);
        try {
            DatagramPacket unexpectedContinuation = new DatagramPacket(new byte[4096], 4096);
            peerSocket.receive(unexpectedContinuation);
            fail("a retired ingress receipt must not authorize a fragment-window continuation send");
        } catch (java.net.SocketTimeoutException expected) {
            // Correct: durable ACK admission survived, but the revoked Listener Lease did not.
        }
    }

    @Test public void ackCapturedUnderCurrentLeaseMayPersistAfterListenerRetirement() throws Exception {
        Method capture = TrackingService.class.getDeclaredMethod(
                "captureLanChatAckIngressReceipt", String.class, String.class,
                InetAddress.class, int.class, LanChatDispatchContext.class,
                String.class, int.class);
        capture.setAccessible(true);
        Object receipt = capture.invoke(service, MESSAGE_ID, PEER_ID,
                peerEndpoint.getAddress(), peerEndpoint.getPort(), ingressContext,
                "chat.ack", -1);
        assertNotNull("the ACK ingress receipt must be captured while Path A is current", receipt);

        // Model the exact race: the UDP ingress thread captured an immutable receipt,
        // then the listener lease is revoked before the queued persistence worker runs.
        owner.revoke();
        runtime.remove(lease);
        assertFalse("the listener context must now be stale", ingressContext.isCurrent());

        LanPeerDiscoveryBackoff backoff =
                (LanPeerDiscoveryBackoff) getField(service, "lanPeerDiscoveryBackoff");
        long probeAt = android.os.SystemClock.elapsedRealtime();
        assertTrue(backoff.recordMissIfDue(PEER_ID, probeAt));
        long backoffDeadline = backoff.deadlineElapsedMs(PEER_ID);
        String reservationToken = "retired-ack-reservation";
        assertTrue(backoff.reserve(PEER_ID, reservationToken, backoffDeadline));
        @SuppressWarnings("unchecked")
        java.util.Map<String, Long> probeTimes =
                (java.util.Map<String, Long>) getField(service, "lanChatRouteProbeLastAtElapsedMs");
        probeTimes.put(PEER_ID, probeAt);

        Class<?> receiptType = Class.forName("com.example.devicefinder.LanChatAckIngressReceipt");
        Method process = TrackingService.class.getDeclaredMethod(
                "processAuthenticatedLanChatAck", String.class, String.class,
                InetAddress.class, int.class, LanChatStore.class, LanChatDispatchContext.class,
                long.class, boolean.class, receiptType);
        process.setAccessible(true);
        process.invoke(service, MESSAGE_ID, PEER_ID, peerEndpoint.getAddress(),
                peerEndpoint.getPort(), store, ingressContext,
                android.os.SystemClock.elapsedRealtime(), true, receipt);

        assertTrue("an ACK captured under the current lease may finish its message-scoped durable mutation",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
        assertTrue("the captured ACK must complete the durable Outbox target",
                store.allTargetsAcked(MESSAGE_ID));
        assertEquals("a retired Receipt must not clear Peer discovery backoff",
                1, backoff.consecutiveMisses(PEER_ID));
        assertEquals("a retired Receipt must preserve the existing Peer backoff deadline",
                backoffDeadline, backoff.deadlineElapsedMs(PEER_ID));
        assertTrue("a retired Receipt must not release a newer Peer probe reservation",
                backoff.release(PEER_ID, reservationToken));
        assertEquals("a retired Receipt must preserve the Peer probe timestamp",
                Long.valueOf(probeAt), probeTimes.get(PEER_ID));
    }

    private void sendAck(String senderId, String messageId) throws Exception {
        sendAckFrom(peerSocket, senderId, messageId);
    }

    private void sendAckFrom(DatagramSocket source, String senderId, String messageId)
            throws Exception {
        String localDeviceId = (String) invoke(service, "getUniqueDeviceId");
        JSONObject ack = LanP2pProtocol.create("chat.ack", senderId, "android", "android-main");
        ack.put("target_peer_id", localDeviceId);
        ack.put("message_id", messageId);
        ack.put("status", "stored");
        byte[] bytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
        source.send(new DatagramPacket(bytes, bytes.length, localAddress,
                ingressSocket.getLocalPort()));
    }

    private DatagramPacket receiveActualUdpPacket() throws Exception {
        return receiveActualUdpPacket(8887);
    }

    private DatagramPacket receiveActualUdpPacket(int expectedSourcePort) throws Exception {
        byte[] buffer = new byte[4096];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        ingressSocket.receive(packet);
        assertEquals("ACK must originate from the expected protocol test port",
                expectedSourcePort, packet.getPort());
        return packet;
    }

    private void awaitTargetAck(boolean expected) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (System.nanoTime() < deadline) {
            if (store.isTargetAcked(MESSAGE_ID, PEER_ID) == expected) return;
            Thread.sleep(10L);
        }
        assertEquals(expected, store.isTargetAcked(MESSAGE_ID, PEER_ID));
    }

    private static Inet4Address findSiteLocalAddress() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            NetworkInterface network = interfaces.nextElement();
            if (!network.isUp() || network.isLoopback()) continue;
            for (InterfaceAddress item : network.getInterfaceAddresses()) {
                InetAddress address = item.getAddress();
                if (address instanceof Inet4Address && address.isSiteLocalAddress()
                        && !address.isLoopbackAddress()) return (Inet4Address) address;
            }
        }
        throw new AssertionError("CI runner has no usable site-local IPv4 interface");
    }

    private static Inet4Address findBroadcast(Inet4Address address) throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            for (InterfaceAddress item : interfaces.nextElement().getInterfaceAddresses()) {
                if (address.equals(item.getAddress()) && item.getBroadcast() instanceof Inet4Address)
                    return (Inet4Address) item.getBroadcast();
            }
        }
        byte[] bytes = address.getAddress().clone();
        bytes[3] = (byte) 255;
        return (Inet4Address) InetAddress.getByAddress(bytes);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static Object invoke(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }
}
