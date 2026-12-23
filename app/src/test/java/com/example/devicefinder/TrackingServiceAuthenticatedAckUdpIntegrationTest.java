package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.net.Network;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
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
import java.util.Collections;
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
        store = (LanChatStore) getField(service, "lanChatStore");
        assertNotNull(store);
        InterfaceAddress localInterface = findSiteLocalInterfaceAddress();
        localAddress = (Inet4Address) localInterface.getAddress();
        Inet4Address broadcast = localInterface.getBroadcast() instanceof Inet4Address
                ? (Inet4Address) localInterface.getBroadcast()
                : calculateBroadcast(localAddress, localInterface.getNetworkPrefixLength());
        peerSocket = new DatagramSocket(new InetSocketAddress(localAddress, 8887));
        peerSocket.setSoTimeout(2000);
        ingressSocket = new DatagramSocket(new InetSocketAddress(localAddress, 0));
        ingressSocket.setSoTimeout(2000);

        lifecycle = (LanPathLifecycle) getField(service, "lanPathLifecycle");
        LanDispatchGate gate = (LanDispatchGate) getField(service, "lanDispatchGate");
        registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
        runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        Network testNetwork = Network.class.getDeclaredConstructor(int.class).newInstance(9876);
        LanNetworkPath path = LanNetworkPath.fromAndroidNetwork(testNetwork,
                "ack-test-iface", localAddress, localInterface.getNetworkPrefixLength(), broadcast);
        pathKey = path.identity().stableKey();
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        owner = new LanPathResourceOwner(version, lifecycle);
        lease = runtime.register(pathKey, ingressSocket, version, owner);
        ingressContext = LanChatDispatchContext.capture(
                runtime, ingressSocket, pathKey, lease.generation);
        assertNotNull(ingressContext);

        // Install the same real Path/Listener ownership tuple used by the Service send gate.
        // This keeps hasUsableWifiLanPath() and the Outbox dispatch path on this exact socket.
        LanTransferPathSet pathSet = LanTransferPathSet.select(
                Collections.singletonList(path), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        LanChatListenerPathPlan listenerPlan = LanChatListenerPathPlan.from(pathSet, testNetwork);
        LanChatListenerInstance primaryInstance =
                new LanChatListenerInstance(pathKey, version, owner);
        assertTrue(primaryInstance.attachSocket(ingressSocket));
        assertTrue(runtime.installInstance(primaryInstance));
        setField(service, "activeLanChatListenerInstance", primaryInstance);
        setField(service, "lanChatListenerPathPlan", listenerPlan);
        setField(service, "rescueSocketBoundPath", path);
        setField(service, "rescueSocketPathFingerprint", pathKey);
        setField(service, "rescueSocketRef", ingressSocket);
        setField(service, "lanChatBoundWifiNetwork", testNetwork);
        ((java.util.concurrent.atomic.AtomicLong) getField(service, "lanSocketGeneration")).set(0L);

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
        sendAck(PEER_ID, MESSAGE_ID);
        DatagramPacket received = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, received,
                android.os.SystemClock.elapsedRealtime(), ingressContext);
        awaitTargetAck(true);
        assertTrue(store.allTargetsAcked(MESSAGE_ID));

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

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    @Test public void longOutboxDeliveryAdvancesWindowsProbesCompletionAndPersistsFinalAck()
            throws Exception {
        final String longMessageId = "real-udp-long-outbox-completion";
        final String body = repeat('O', 2700);
        final String localDeviceId = (String) invoke(service, "getUniqueDeviceId");
        assertTrue(store.enqueueWithRecipientSnapshot(longMessageId, localDeviceId, body,
                System.currentTimeMillis(), Collections.singletonMap(PEER_ID, peerEndpoint)));
        @SuppressWarnings("unchecked")
        java.util.Map<String, InetSocketAddress> verifiedRoutes =
                (java.util.Map<String, InetSocketAddress>) getField(service, "verifiedChatPeers");
        verifiedRoutes.put(PEER_ID, peerEndpoint);

        Method send = TrackingService.class.getDeclaredMethod(
                "sendLocalUdpMessage", String.class, String.class);
        send.setAccessible(true);
        send.invoke(service, body, longMessageId);

        // The real Service sender emits only the initial eight-fragment window.
        for (int index = 0; index < 8; index++) {
            DatagramPacket outbound = new DatagramPacket(new byte[4096], 4096);
            peerSocket.receive(outbound);
            JSONObject fragment = LanP2pProtocol.decode(outbound.getData(), outbound.getOffset(),
                    outbound.getLength(), "your_private_secret_key");
            assertEquals("chat.fragment", fragment.getString("type"));
            assertEquals(longMessageId, fragment.getString("message_id"));
            assertEquals(index, fragment.getInt("fragment_index"));
            assertEquals(9, fragment.getInt("fragment_count"));
        }

        for (int index = 0; index < 8; index++) {
            sendFragmentAckAndDispatch(longMessageId, localDeviceId, index);
        }
        awaitFragmentBitmap(longMessageId, "111111110");

        JSONObject continuationFragment = receiveFragmentIndex(longMessageId, 8);
        assertEquals("the next window must contain only the first missing fragment",
                8, continuationFragment.getInt("fragment_index"));

        sendFragmentAckAndDispatch(longMessageId, localDeviceId, 8);
        awaitFragmentBitmap(longMessageId, "111111111");

        // A completion probe repeats the final fragment after all durable fragment ACKs.
        JSONObject completionProbe = receiveFragmentIndex(longMessageId, 8);
        assertEquals("completion probe must be the final fragment, not a new data window",
                8, completionProbe.getInt("fragment_index"));

        JSONObject finalAck = LanP2pProtocol.create(
                "chat.ack", PEER_ID, "android", "android-main");
        finalAck.put("target_peer_id", localDeviceId);
        finalAck.put("message_id", longMessageId);
        finalAck.put("status", "stored");
        byte[] finalAckBytes = LanP2pProtocol.encode(finalAck, "your_private_secret_key");
        peerSocket.send(new DatagramPacket(finalAckBytes, finalAckBytes.length,
                localAddress, ingressSocket.getLocalPort()));
        DatagramPacket inboundFinalAck = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, inboundFinalAck,
                android.os.SystemClock.elapsedRealtime(), ingressContext);

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline && !store.isTargetAcked(longMessageId, PEER_ID)) {
            Thread.sleep(10L);
        }
        assertTrue("authenticated final chat.ack must persist the Outbox target terminal state",
                store.isTargetAcked(longMessageId, PEER_ID));
        assertTrue("the one-recipient Outbox row must become terminal only after final chat.ack",
                store.allTargetsAcked(longMessageId));
    }

    private JSONObject receiveFragmentIndex(String messageId, int expectedIndex) throws Exception {
        int previousTimeout = peerSocket.getSoTimeout();
        peerSocket.setSoTimeout(500);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        try {
            while (System.nanoTime() < deadline) {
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
                        && decoded.optInt("fragment_index", -1) == expectedIndex) return decoded;
            }
            throw new AssertionError("timed out waiting for fragment " + expectedIndex
                    + " of " + messageId);
        } finally {
            peerSocket.setSoTimeout(previousTimeout);
        }
    }

    private void sendFragmentAckAndDispatch(String messageId, String localDeviceId, int index)
            throws Exception {
        JSONObject ack = LanP2pProtocol.create(
                "chat.fragment.ack", PEER_ID, "android", "android-main");
        ack.put("target_peer_id", localDeviceId);
        ack.put("message_id", messageId);
        ack.put("fragment_index", index);
        ack.put("status", "received");
        byte[] bytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
        peerSocket.send(new DatagramPacket(bytes, bytes.length, localAddress,
                ingressSocket.getLocalPort()));
        DatagramPacket inbound = receiveActualUdpPacket();
        service.handleSecondaryLanRealtimePacket(ingressSocket, inbound,
                android.os.SystemClock.elapsedRealtime(), ingressContext);
    }

    private void awaitFragmentBitmap(String messageId, String expected) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        String actual = null;
        while (System.nanoTime() < deadline) {
            actual = store.loadTargetFragmentAckBitmap(messageId, PEER_ID);
            if (expected.equals(actual)) return;
            Thread.sleep(10L);
        }
        assertEquals("durable selective ACK bitmap must reach the expected window boundary",
                expected, actual);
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

    private static Inet4Address calculateBroadcast(Inet4Address address, int prefixLength)
            throws Exception {
        byte[] bytes = address.getAddress().clone();
        for (int bit = prefixLength; bit < 32; bit++) {
            int byteIndex = bit / 8;
            bytes[byteIndex] = (byte) (bytes[byteIndex] | (1 << (7 - (bit % 8))));
        }
        return (Inet4Address) InetAddress.getByAddress(bytes);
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

    private static Object invoke(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }
}
