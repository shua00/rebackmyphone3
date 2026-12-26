package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
import android.net.ConnectivityManager;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;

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

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Enumeration;
import java.util.concurrent.TimeUnit;

/**
 * Two independent TrackingService objects with isolated identities and SQLite ledgers.
 * Receiver-side delivery/ACK is handled by the real primary listener; the sender's
 * test-owned ingress socket feeds the same production authenticated packet handler.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceTwoInstanceUdpSessionIntegrationTest {
    private static final String SENDER_ID = "two-service-sender";
    private static final String RECEIVER_ID = "two-service-receiver";
    private static final String FIRST_MESSAGE_ID = "two-service-a-to-b";
    private static final String SECOND_MESSAGE_ID = "two-service-b-to-a";
    private static final String SECRET = "your_private_secret_key";

    private ServiceController<ReceiverService> receiverController;
    private ServiceController<SenderService> senderController;
    private ReceiverService receiver;
    private SenderService sender;
    private LanChatStore receiverStore;
    private LanChatStore senderStore;
    private LanChatListenerRuntime receiverRuntime;
    private LanChatListenerRuntime senderRuntime;
    private LanChatPathRegistry receiverRegistry;
    private LanChatPathRegistry senderRegistry;
    private LanPathLifecycle receiverLifecycle;
    private LanPathLifecycle senderLifecycle;
    private LanNetworkPath path;
    private String pathFingerprint;
    private DatagramSocket senderSocket;
    private LanChatDispatchContext senderContext;
    private LanChatDispatchContext receiverContext;
    private LanChatPathDatagramSender senderDatagramSender;
    private LanChatPathDatagramSender receiverDatagramSender;
    private Inet4Address localAddress;
    private LanChatListenerRuntime.Lease receiverLease;
    private LanChatListenerRuntime.Lease senderLease;
    private LanChatListenerInstance senderTestInstance;

    @Before public void setUp() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.deleteDatabase("lan_p2p_delivery.db");
        app.deleteDatabase("df_two_sender_lan_p2p_delivery.db");
        app.deleteDatabase("df_two_receiver_lan_p2p_delivery.db");

        localAddress = findSiteLocalAddress();
        int prefix = findPrefixLength(localAddress);
        path = LanNetworkPath.localInterfaceCandidate(
                "two-service-test-iface", localAddress, prefix, findBroadcast(localAddress));
        pathFingerprint = path.diagnosticFingerprint();

        // Receiver first: it owns the real production UDP/8888 primary receive loop.
        receiverController = Robolectric.buildService(ReceiverService.class).create();
        receiver = receiverController.get();
        receiverStore = (LanChatStore) getField(receiver, "lanChatStore");
        receiverRuntime = (LanChatListenerRuntime) getField(receiver, "lanChatListenerRuntime");
        receiverRegistry = (LanChatPathRegistry) getField(receiver, "lanChatPathRegistry");
        receiverLifecycle = (LanPathLifecycle) getField(receiver, "lanPathLifecycle");
        awaitStartupAndQuiesceService(receiver, receiverRuntime);
        publishPrimaryReceiverPathAndStart();

        // The second Service is a distinct service instance. Its normal 8888 listener
        // cannot own the same local port, so its authenticated ingress is represented by
        // a dedicated test socket on the protocol-approved peer port 8887.
        senderController = Robolectric.buildService(SenderService.class).create();
        sender = senderController.get();
        senderStore = (LanChatStore) getField(sender, "lanChatStore");
        senderRuntime = (LanChatListenerRuntime) getField(sender, "lanChatListenerRuntime");
        senderRegistry = (LanChatPathRegistry) getField(sender, "lanChatPathRegistry");
        senderLifecycle = (LanPathLifecycle) getField(sender, "lanPathLifecycle");
        awaitStartupAndQuiesceService(sender, senderRuntime);

        senderSocket = new DatagramSocket(new InetSocketAddress(localAddress, 8887));
        senderSocket.setSoTimeout(5000);
        LanPathVersion senderVersion = senderLifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        assertNotNull(senderVersion);
        LanPathResourceOwner senderOwner = new LanPathResourceOwner(senderVersion, senderLifecycle);
        senderLease = senderRuntime.register(pathFingerprint, senderSocket, senderVersion, senderOwner);
        senderContext = LanChatDispatchContext.capture(
                senderRuntime, senderSocket, pathFingerprint, senderLease.generation);
        assertNotNull(senderContext);

        receiverLease = receiverRuntime.get(pathFingerprint);
        assertNotNull(receiverLease);
        receiverContext = LanChatDispatchContext.capture(
                receiverRuntime, receiverLease.socket, pathFingerprint, receiverLease.generation);
        assertNotNull(receiverContext);

        long now = android.os.SystemClock.elapsedRealtime();
        assertNotNull(senderRegistry.recordVerifiedPeer(RECEIVER_ID, pathFingerprint,
                new InetSocketAddress(localAddress, 8888), now, now + 120000L,
                senderSocket, senderLease.generation));
        assertNotNull(receiverRegistry.recordVerifiedPeer(SENDER_ID, pathFingerprint,
                new InetSocketAddress(localAddress, 8887), now, now + 120000L,
                receiverLease.socket, receiverLease.generation));

        senderDatagramSender = new LanChatPathDatagramSender(
                (LanDispatchGate) getField(sender, "lanDispatchGate"), senderLifecycle);
        receiverDatagramSender = new LanChatPathDatagramSender(
                (LanDispatchGate) getField(receiver, "lanDispatchGate"), receiverLifecycle);
    }

    @After public void tearDown() throws Exception {
        List<Thread> senderWorkers = collectListenerWorkers(sender, senderRuntime);
        List<Thread> receiverWorkers = collectListenerWorkers(receiver, receiverRuntime);
        Thread senderStartup = sender == null ? null : (Thread) getField(sender, "startupThread");
        Thread receiverStartup = receiver == null ? null : (Thread) getField(receiver, "startupThread");
        List<DatagramSocket> serviceSockets = new ArrayList<>();
        collectServiceSockets(sender, senderRuntime, serviceSockets);
        collectServiceSockets(receiver, receiverRuntime, serviceSockets);

        // Keep the complete synthetic Lease/Instance tuple visible to onDestroy so the
        // production Service teardown can revoke its owner and close the attached socket.
        if (senderController != null) senderController.destroy();
        if (receiverController != null) receiverController.destroy();

        joinWorker(senderStartup, "sender startup");
        joinWorker(receiverStartup, "receiver startup");
        for (Thread worker : senderWorkers) joinWorker(worker, "sender listener");
        for (Thread worker : receiverWorkers) joinWorker(worker, "receiver listener");

        // The long-message fixture publishes a synthetic primary Instance but deliberately
        // has no receive worker (the test thread owns its UDP receive loop). Service.onDestroy
        // revokes the owner and closes its socket; retire only this fixture-owned bookkeeping
        // after Service teardown, rather than pre-removing its Lease and hiding it from onDestroy.
        if (senderTestInstance != null) {
            assertNull("synthetic sender Instance must not claim a production receive worker",
                    senderTestInstance.thread());
            senderTestInstance.requestStop();
        }
        // Both topologies register this fixture-owned sender Lease. The short-message
        // topology has no synthetic Instance, so Service.onDestroy has no Instance worker
        // finalizer to retire that Lease; remove only the exact Lease created by this fixture.
        if (senderRuntime != null) {
            LanChatListenerRuntime.Lease remainingSenderLease =
                    senderRuntime.get(pathFingerprint);
            if (remainingSenderLease != null) {
                assertSame("only the fixture's exact sender Lease may remain",
                        senderLease, remainingSenderLease);
                assertTrue("fixture-owned sender Lease must retire after Service destroy",
                        senderRuntime.remove(senderLease));
            }
            if (senderTestInstance != null
                    && senderRuntime.getInstance(pathFingerprint) == senderTestInstance) {
                assertTrue("fixture-owned synthetic Instance must retire after Service destroy",
                        senderRuntime.removeInstance(senderTestInstance));
            }
        }

        // The sender's 8887 socket is test-owned in the short-message topology and is
        // attached to the Service Instance only in the long-message topology.
        if (senderSocket != null && !senderSocket.isClosed()) senderSocket.close();
        for (DatagramSocket socket : serviceSockets) {
            assertTrue("both Service instances must close every captured ingress socket",
                    socket.isClosed());
        }
        if (senderRuntime != null) {
            assertTrue("sender Runtime must contain no Listener instances after destroy",
                    senderRuntime.instanceSnapshot().isEmpty());
            assertNull("sender test Lease must be removed", senderRuntime.get(pathFingerprint));
        }
        if (receiverRuntime != null) {
            assertTrue("receiver Runtime must contain no Listener instances after destroy",
                    receiverRuntime.instanceSnapshot().isEmpty());
            assertNull("receiver primary Lease must be removed", receiverRuntime.get(pathFingerprint));
        }

        awaitStoreClosed(senderStore, "sender");
        awaitStoreClosed(receiverStore, "receiver");
        Context app = RuntimeEnvironment.getApplication();
        assertTrue("sender database deletion must happen after Store close",
                app.deleteDatabase("df_two_sender_lan_p2p_delivery.db"));
        assertTrue("receiver database deletion must happen after Store close",
                app.deleteDatabase("df_two_receiver_lan_p2p_delivery.db"));
    }

    @Test public void twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession()
            throws Exception {
        assertNotEquals("sender and receiver must use separate SQLite files",
                senderStore.getReadableDatabase().getPath(),
                receiverStore.getReadableDatabase().getPath());

        // A -> B: sender's production path-gated socket emits the authenticated message.
        assertTrue(senderStore.enqueueWithRecipientSnapshot(FIRST_MESSAGE_ID, SENDER_ID,
                "service A to service B", System.currentTimeMillis(),
                Collections.singletonMap(RECEIVER_ID,
                        new InetSocketAddress(localAddress, 8888))));
        sendMessage(senderDatagramSender, senderContext, SENDER_ID, RECEIVER_ID,
                FIRST_MESSAGE_ID, "service A to service B",
                new InetSocketAddress(localAddress, 8888));

        // B's real primary listener receives, authenticates, commits Inbox, then emits ACK.
        DatagramPacket firstAck = receivePacketForSenderSession(
                8888, "chat.ack", FIRST_MESSAGE_ID);
        assertTrue("receiver Inbox must be durable before its ACK is processed",
                hasInboxRecord(receiverStore, RECEIVER_ID, SENDER_ID, FIRST_MESSAGE_ID));
        sender.handleSecondaryLanRealtimePacket(senderSocket, firstAck,
                android.os.SystemClock.elapsedRealtime(), senderContext);
        awaitOutboxDelivered(senderStore, FIRST_MESSAGE_ID, RECEIVER_ID);

        // B -> A: the other Service instance sends through its own production listener
        // socket; A receives on its independent bound socket and enters its production
        // authenticated receive/ACK handler. B's primary listener receives the return ACK.
        assertTrue(receiverStore.enqueueWithRecipientSnapshot(SECOND_MESSAGE_ID, RECEIVER_ID,
                "service B to service A", System.currentTimeMillis(),
                Collections.singletonMap(SENDER_ID,
                        new InetSocketAddress(localAddress, 8887))));
        sendMessage(receiverDatagramSender, receiverContext, RECEIVER_ID, SENDER_ID,
                SECOND_MESSAGE_ID, "service B to service A",
                new InetSocketAddress(localAddress, 8887));

        DatagramPacket secondMessage = receivePacketForSenderSession(
                8888, "chat.message", SECOND_MESSAGE_ID);
        sender.handleSecondaryLanRealtimePacket(senderSocket, secondMessage,
                android.os.SystemClock.elapsedRealtime(), senderContext);
        // A sends its ACK only after its independent Inbox database commits.
        awaitInboxRecord(senderStore, SENDER_ID, RECEIVER_ID, SECOND_MESSAGE_ID);
        awaitOutboxDelivered(receiverStore, SECOND_MESSAGE_ID, SENDER_ID);

        assertTrue(hasInboxRecord(receiverStore, RECEIVER_ID, SENDER_ID, FIRST_MESSAGE_ID));
        assertTrue(hasInboxRecord(senderStore, SENDER_ID, RECEIVER_ID, SECOND_MESSAGE_ID));
        assertTrue(senderStore.allTargetsAcked(FIRST_MESSAGE_ID));
        assertTrue(receiverStore.allTargetsAcked(SECOND_MESSAGE_ID));
    }

    @Test public void twoIndependentServicesCompleteLongFragmentOutboxAckAndInboxSession()
            throws Exception {
        final String messageId = "two-service-long-outbox-e2e";
        final String body = repeat('L', 2700);
        final long createdAtMs = System.currentTimeMillis();
        final String receiverScope = "android:" + RECEIVER_ID;
        assertEquals("the test body must cross the 8-fragment window boundary",
                9, LanP2pFragments.split(body).size());

        installSenderSocketAsServicePrimary();
        assertNotEquals("sender and receiver must retain independent SQLite ledgers",
                senderStore.getReadableDatabase().getPath(),
                receiverStore.getReadableDatabase().getPath());
        assertTrue("sender must durably snapshot the receiver before any send",
                senderStore.enqueueWithRecipientSnapshot(messageId, SENDER_ID, body, createdAtMs,
                        Collections.singletonMap(RECEIVER_ID,
                                new InetSocketAddress(localAddress, 8888))));

        // Enter the actual Service Outbox send path. The receiver's production primary
        // listener owns UDP/8888; this Service's test-owned socket is the real UDP/8887
        // send/ACK ingress endpoint and its packets enter the production authenticated handler.
        invoke(sender, "sendLocalUdpMessage",
                new Class<?>[]{String.class, String.class}, body, messageId);

        java.util.Set<Integer> fragmentAcks = new java.util.HashSet<>();
        boolean finalAckReceived = false;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < deadline
                && (fragmentAcks.size() < 9 || !finalAckReceived)) {
            DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
            try {
                senderSocket.receive(packet);
            } catch (java.net.SocketTimeoutException timeout) {
                continue;
            }
            JSONObject ack = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                    packet.getLength(), SECRET);
            String type = ack.getString("type");
            // A live listener can emit peer/control traffic alongside the ACK window.
            // Feed unrelated authenticated packets through the production ingress path,
            // but count only ACKs bound to this exact message and receiver identity.
            if (!("chat.fragment.ack".equals(type) || "chat.ack".equals(type))
                    || !RECEIVER_ID.equals(ack.optString("sender_peer_id", ""))
                    || !messageId.equals(ack.optString("message_id", ""))) {
                sender.handleSecondaryLanRealtimePacket(senderSocket, packet,
                        android.os.SystemClock.elapsedRealtime(), senderContext);
                continue;
            }
            if ("chat.fragment.ack".equals(type)) {
                fragmentAcks.add(ack.getInt("fragment_index"));
            } else {
                assertEquals("receiver must report a committed Inbox delivery",
                        "stored", ack.getString("status"));
                finalAckReceived = true;
            }
            sender.handleSecondaryLanRealtimePacket(senderSocket, packet,
                    android.os.SystemClock.elapsedRealtime(), senderContext);
        }

        assertEquals("receiver must emit all nine fragment ACKs across two windows",
                9, fragmentAcks.size());
        for (int index = 0; index < 9; index++) {
            assertTrue("fragment ACK index " + index + " must be observed",
                    fragmentAcks.contains(index));
        }
        assertTrue("final authenticated chat.ack must return over the real UDP socket",
                finalAckReceived);
        awaitOutboxDelivered(senderStore, messageId, RECEIVER_ID);
        awaitFragmentAckBitmap(senderStore, messageId, RECEIVER_ID, "111111111");
        assertEquals("sender's durable fragment bitmap must cover all nine fragments",
                "111111111", senderStore.loadTargetFragmentAckBitmap(messageId, RECEIVER_ID));

        assertTrue("receiver Inbox must commit before final ACK is accepted",
                hasInboxRecord(receiverStore, RECEIVER_ID, SENDER_ID, messageId));
        // The Service may asynchronously append a committed Inbox row to legacy chat
        // history and mark it displayed before this assertion runs. Query the durable
        // Inbox ledger directly; undisplayed UI state is not the delivery source of truth.
        Cursor inboxCursor = receiverStore.getReadableDatabase().rawQuery(
                "SELECT body FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                new String[]{receiverScope, SENDER_ID, messageId});
        try {
            assertTrue("receiver must persist the complete message in its own Inbox",
                    inboxCursor.moveToFirst());
            assertEquals("reassembled body must match the sender's original UTF-8 content",
                    body, inboxCursor.getString(0));
        } finally {
            inboxCursor.close();
        }
        assertTrue("committed receiver Inbox must release its partial fragment session",
                receiverStore.loadIncomingFragments(receiverScope, SENDER_ID, messageId,
                        System.currentTimeMillis()).isEmpty());
        assertTrue("only the final authenticated ACK may complete the sender target",
                senderStore.isTargetAcked(messageId, RECEIVER_ID)
                        && senderStore.allTargetsAcked(messageId));
    }

    private void installSenderSocketAsServicePrimary() throws Exception {
        LanTransferPathSet pathSet = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(),
                Collections.singletonList(path),
                Collections.<String>emptySet());
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(pathSet);
        LanChatListenerInstance instance = new LanChatListenerInstance(
                pathFingerprint, senderLease.pathVersion, senderLease.resourceOwner);
        senderTestInstance = instance;
        assertTrue("test-owned sender UDP socket must attach to the exact PathVersion owner",
                instance.attachSocket(senderSocket));
        assertTrue("sender runtime must publish the exact current listener instance",
                senderRuntime.installInstance(instance));

        setField(sender, "activeLanChatListenerInstance", instance);
        setField(sender, "lanChatListenerPathPlan", plan);
        setField(sender, "rescueSocketBoundPath", path);
        setField(sender, "lanChatBoundWifiNetwork", null);
        setField(sender, "rescueSocketPathFingerprint", pathFingerprint);
        setField(sender, "rescueSocketRef", senderSocket);
        ((java.util.concurrent.atomic.AtomicLong) getField(sender, "lanSocketGeneration"))
                .set(senderLease.generation);
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }

    private void publishPrimaryReceiverPathAndStart() throws Exception {
        LanTransferPathSet pathSet = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(),
                Collections.singletonList(path),
                Collections.<String>emptySet());
        setField(receiver, "lanChatListenerPathPlan", LanChatListenerPathPlan.from(pathSet));
        receiverLifecycle.reconcileCompletePlan(Collections.singletonList(path));
        setField(receiver, "lanChatPathPlanReady", true);

        // Startup and its initial Listener were fully retired before the synthetic Path
        // snapshot was published. Start exactly one fresh production primary receive loop.
        invoke(receiver, "triggerRescueListener");
        awaitListenerReady(receiver, receiverRuntime, pathFingerprint);
    }

    private static void awaitThreadStopped(Thread thread) throws Exception {
        if (thread == null) return;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline && thread.isAlive()) Thread.sleep(5L);
        assertFalse("retiring the exact listener socket must wake its receive worker", thread.isAlive());
    }

    private DatagramPacket receivePacketForSenderSession(int expectedSourcePort,
            String expectedType, String expectedMessageId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < deadline) {
            byte[] buffer = new byte[4096];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                senderSocket.receive(packet);
            } catch (java.net.SocketTimeoutException timeout) {
                continue;
            }
            assertEquals("UDP packet must originate from the other Service's listener port",
                    expectedSourcePort, packet.getPort());
            JSONObject envelope = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                    packet.getLength(), SECRET);
            if (expectedType.equals(envelope.optString("type", ""))
                    && expectedMessageId.equals(envelope.optString("message_id", ""))) {
                return packet;
            }
            // Do not mistake unrelated peer discovery/control traffic for this session's
            // message or ACK. Preserve production ingress handling while waiting.
            sender.handleSecondaryLanRealtimePacket(senderSocket, packet,
                    android.os.SystemClock.elapsedRealtime(), senderContext);
        }
        fail("timed out waiting for " + expectedType + " for message " + expectedMessageId);
        return null;
    }

    private static void sendMessage(LanChatPathDatagramSender sender,
            LanChatDispatchContext context, String senderId, String targetId,
            String messageId, String body, InetSocketAddress endpoint) throws Exception {
        JSONObject message = LanP2pProtocol.create(
                "chat.message", senderId, "android", "android-main");
        message.put("target_peer_id", targetId);
        message.put("message_id", messageId);
        message.put("created_at_ms", System.currentTimeMillis());
        message.put("body", body);
        byte[] bytes = LanP2pProtocol.encode(message, SECRET);
        sender.send(context, new DatagramPacket(bytes, bytes.length,
                endpoint.getAddress(), endpoint.getPort()));
    }

    private static boolean hasInboxRecord(LanChatStore store, String receiverId,
            String senderId, String messageId) {
        Cursor cursor = store.getReadableDatabase().rawQuery(
                "SELECT 1 FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                new String[]{"android:" + receiverId, senderId, messageId});
        try { return cursor.moveToFirst(); }
        finally { cursor.close(); }
    }

    private static void awaitInboxRecord(LanChatStore store, String receiverId,
            String senderId, String messageId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (hasInboxRecord(store, receiverId, senderId, messageId)) return;
            Thread.sleep(10L);
        }
        assertTrue("independent receiver SQLite Inbox was not committed",
                hasInboxRecord(store, receiverId, senderId, messageId));
    }

    private static void awaitFragmentAckBitmap(LanChatStore store,
            String messageId, String targetPeerId, String expectedBitmap) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (expectedBitmap.equals(
                    store.loadTargetFragmentAckBitmap(messageId, targetPeerId))) return;
            Thread.sleep(10L);
        }
        assertEquals("fragment ACKs received over UDP must become durable in the Outbox",
                expectedBitmap, store.loadTargetFragmentAckBitmap(messageId, targetPeerId));
    }

    private static void awaitOutboxDelivered(LanChatStore store,
            String messageId, String targetPeerId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (store.isTargetAcked(messageId, targetPeerId) && store.allTargetsAcked(messageId)) return;
            Thread.sleep(10L);
        }
        assertTrue("recipient target must be ACKed in the sending Service's SQLite database",
                store.isTargetAcked(messageId, targetPeerId));
        assertTrue("Outbox must reach delivered only after its recipient ACK",
                store.allTargetsAcked(messageId));
    }

    /**
     * Retire real asynchronous startup independently for each Service before publishing
     * the synthetic two-node Path topology. The Service remains active: callbacks are
     * unregistered explicitly rather than using serviceDestroyed as a test shortcut.
     */
    private static void awaitStartupAndQuiesceService(TrackingService service,
            LanChatListenerRuntime runtime) throws Exception {
        Thread startup = (Thread) getField(service, "startupThread");
        if (startup != null && startup != Thread.currentThread()) {
            startup.join(15_000L);
            assertFalse("each Service startup worker must finish before fixture setup",
                    startup.isAlive());
        }

        ConnectivityManager connectivity = (ConnectivityManager)
                service.getSystemService(Context.CONNECTIVITY_SERVICE);
        Method cleanupCallbacks = TrackingService.class.getDeclaredMethod(
                "cleanupNetworkCallbacks", ConnectivityManager.class);
        cleanupCallbacks.setAccessible(true);
        assertTrue("each Service must unregister startup NetworkCallbacks",
                (Boolean) cleanupCallbacks.invoke(service, connectivity));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        setField(service, "lanChatListenerPathPlan", null);
        List<Thread> workers = collectListenerWorkers(service, runtime);
        List<DatagramSocket> sockets = new ArrayList<>();
        collectServiceSockets(service, runtime, sockets);
        Method closeIngress = TrackingService.class.getDeclaredMethod("closeLanChatIngressSocket");
        closeIngress.setAccessible(true);
        closeIngress.invoke(service);
        for (Thread worker : workers) joinWorker(worker, "startup listener");
        for (DatagramSocket socket : sockets) {
            assertTrue("startup ingress socket must be closed before synthetic Path setup",
                    socket.isClosed());
        }

        ((Handler) getField(service, "handler")).removeCallbacksAndMessages(null);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNull("startup Listener Instance must be retired", getField(service,
                "activeLanChatListenerInstance"));
        assertFalse("startup Listener running flag must be false",
                (Boolean) getField(service, "isListeningForRescue"));
        assertTrue("startup Runtime must contain no Listener instances",
                runtime.instanceSnapshot().isEmpty());
        assertFalse("quiescing test setup must not destroy the Service",
                (Boolean) getField(service, "serviceDestroyed"));
    }

    private static List<Thread> collectListenerWorkers(TrackingService service,
            LanChatListenerRuntime runtime) throws Exception {
        List<Thread> workers = new ArrayList<>();
        if (service == null) return workers;
        Object primary = getField(service, "rescueListenerThread");
        if (primary instanceof Thread && !workers.contains(primary)) workers.add((Thread) primary);
        Object active = getField(service, "activeLanChatListenerInstance");
        if (active instanceof LanChatListenerInstance) {
            Thread worker = ((LanChatListenerInstance) active).thread();
            if (worker != null && !workers.contains(worker)) workers.add(worker);
        }
        if (runtime != null) {
            for (LanChatListenerInstance instance : runtime.instanceSnapshot()) {
                Thread worker = instance == null ? null : instance.thread();
                if (worker != null && !workers.contains(worker)) workers.add(worker);
            }
        }
        return workers;
    }

    private static void collectServiceSockets(TrackingService service,
            LanChatListenerRuntime runtime, List<DatagramSocket> sockets) throws Exception {
        if (service == null) return;
        Object primary = getField(service, "rescueSocketRef");
        if (primary instanceof DatagramSocket && !sockets.contains(primary)) {
            sockets.add((DatagramSocket) primary);
        }
        Object active = getField(service, "activeLanChatListenerInstance");
        if (active instanceof LanChatListenerInstance) {
            DatagramSocket socket = ((LanChatListenerInstance) active).socket();
            if (socket != null && !sockets.contains(socket)) sockets.add(socket);
        }
        if (runtime != null) {
            for (LanChatListenerInstance instance : runtime.instanceSnapshot()) {
                DatagramSocket socket = instance == null ? null : instance.socket();
                if (socket != null && !sockets.contains(socket)) sockets.add(socket);
            }
        }
    }

    private static void joinWorker(Thread worker, String role) throws Exception {
        if (worker == null || worker == Thread.currentThread()) return;
        worker.join(5_000L);
        assertFalse(role + " worker must terminate: " + worker.getName(), worker.isAlive());
    }

    private static void awaitStoreClosed(LanChatStore store, String role) throws Exception {
        if (store == null) return;
        Field databaseField = getDeclaredField(store, "mDatabase");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            SQLiteDatabase database = (SQLiteDatabase) databaseField.get(store);
            boolean databaseClosed = database == null || !database.isOpen();
            boolean closerAlive = false;
            for (Thread thread : Thread.getAllStackTraces().keySet()) {
                if (("LanChat-Store-Close".equals(thread.getName())) && thread.isAlive()) {
                    closerAlive = true;
                    break;
                }
            }
            if (databaseClosed && !closerAlive) return;
            Thread.sleep(10L);
        }
        SQLiteDatabase database = (SQLiteDatabase) databaseField.get(store);
        assertTrue(role + " Store closer must finish and SQLite handle must be closed",
                database == null || !database.isOpen());
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            assertFalse(role + " Store close worker must terminate",
                    "LanChat-Store-Close".equals(thread.getName()) && thread.isAlive());
        }
    }

    private static void awaitListenerReady(TrackingService service,
            LanChatListenerRuntime runtime, String path) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            Object socket = getField(service, "rescueSocketRef");
            LanChatListenerRuntime.Lease lease = runtime.get(path);
            if (socket instanceof DatagramSocket && lease != null
                    && lease.socket == socket && runtime.isCurrent(lease)) return;
            Thread.sleep(10L);
        }
        fail("receiver Service primary Listener did not publish a current UDP/8888 Lease");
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

    private static int findPrefixLength(Inet4Address address) throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            for (InterfaceAddress item : interfaces.nextElement().getInterfaceAddresses()) {
                if (address.equals(item.getAddress())) {
                    short prefix = item.getNetworkPrefixLength();
                    if (prefix >= 1 && prefix <= 30) return prefix;
                }
            }
        }
        throw new AssertionError("CI site-local IPv4 interface has no broadcast-capable prefix");
    }

    private static Inet4Address findBroadcast(Inet4Address address) throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            for (InterfaceAddress item : interfaces.nextElement().getInterfaceAddresses()) {
                if (address.equals(item.getAddress())
                        && item.getBroadcast() instanceof Inet4Address)
                    return (Inet4Address) item.getBroadcast();
            }
        }
        byte[] bytes = address.getAddress().clone();
        bytes[3] = (byte) 255;
        return (Inet4Address) InetAddress.getByAddress(bytes);
    }

    private static Field getDeclaredField(Object target, String name) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException missing) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object getField(Object target, String name) throws Exception {
        return getDeclaredField(target, name).get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        getDeclaredField(target, name).set(target, value);
    }

    private static Object invoke(Object target, String name) throws Exception {
        return invoke(target, name, new Class<?>[0]);
    }

    private static Object invoke(Object target, String name,
            Class<?>[] parameterTypes, Object... arguments) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Method method = type.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method.invoke(target, arguments);
            } catch (NoSuchMethodException missing) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchMethodException(name);
    }

    private abstract static class IsolatedIdentityService extends TrackingService {
        private Context databaseContext;
        private SharedPreferences identityPreferences;

        protected abstract String databasePrefix();
        protected abstract String preferencesName();
        protected abstract String deviceId();

        @Override public Context getApplicationContext() {
            return databaseContext == null ? super.getApplicationContext() : databaseContext;
        }

        @Override public SharedPreferences getSharedPreferences(String name, int mode) {
            if ("device_finder_prefs".equals(name) && identityPreferences != null) {
                return identityPreferences;
            }
            return super.getSharedPreferences(name, mode);
        }

        @Override public void onCreate() {
            databaseContext = new IsolatedDatabaseContext(this, databasePrefix());
            identityPreferences = super.getSharedPreferences(
                    preferencesName(), Context.MODE_PRIVATE);
            identityPreferences.edit().putString("saved_device_id", deviceId()).commit();
            super.onCreate();
        }
    }

    private static final class ReceiverService extends IsolatedIdentityService {
        @Override protected String databasePrefix() { return "df_two_receiver_"; }
        @Override protected String preferencesName() { return "df_two_receiver_prefs"; }
        @Override protected String deviceId() { return RECEIVER_ID; }
    }

    private static final class SenderService extends IsolatedIdentityService {
        @Override protected String databasePrefix() { return "df_two_sender_"; }
        @Override protected String preferencesName() { return "df_two_sender_prefs"; }
        @Override protected String deviceId() { return SENDER_ID; }
    }

    /** Prefixes SQLiteOpenHelper's fixed DB name so each Service has an independent ledger. */
    private static final class IsolatedDatabaseContext extends ContextWrapper {
        private final String prefix;

        IsolatedDatabaseContext(Context base, String prefix) {
            super(base);
            this.prefix = prefix;
        }

        @Override public Context getApplicationContext() { return this; }

        private String scoped(String name) { return prefix + name; }

        @Override public File getDatabasePath(String name) {
            return getBaseContext().getDatabasePath(scoped(name));
        }

        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                SQLiteDatabase.CursorFactory factory) {
            return getBaseContext().openOrCreateDatabase(scoped(name), mode, factory);
        }

        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler errorHandler) {
            return getBaseContext().openOrCreateDatabase(scoped(name), mode, factory, errorHandler);
        }

        @Override public boolean deleteDatabase(String name) {
            return getBaseContext().deleteDatabase(scoped(name));
        }
    }
}
