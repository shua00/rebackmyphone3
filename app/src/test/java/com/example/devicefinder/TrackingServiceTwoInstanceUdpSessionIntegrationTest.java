package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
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
import java.util.Collections;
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

    private ServiceController<IsolatedIdentityService> receiverController;
    private ServiceController<IsolatedIdentityService> senderController;
    private IsolatedIdentityService receiver;
    private IsolatedIdentityService sender;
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
        receiverController = Robolectric.buildService(IsolatedIdentityService.class).create();
        receiver = receiverController.get();
        receiver.useIdentity("df_two_receiver_prefs", RECEIVER_ID);
        receiverStore = replaceStore(receiver, "df_two_receiver_");
        receiverRuntime = (LanChatListenerRuntime) getField(receiver, "lanChatListenerRuntime");
        receiverRegistry = (LanChatPathRegistry) getField(receiver, "lanChatPathRegistry");
        receiverLifecycle = (LanPathLifecycle) getField(receiver, "lanPathLifecycle");
        publishPrimaryReceiverPathAndStart();

        // The second Service is a distinct service instance. Its normal 8888 listener
        // cannot own the same local port, so its authenticated ingress is represented by
        // a dedicated test socket on the protocol-approved peer port 8887.
        senderController = Robolectric.buildService(IsolatedIdentityService.class).create();
        sender = senderController.get();
        sender.useIdentity("df_two_sender_prefs", SENDER_ID);
        senderStore = replaceStore(sender, "df_two_sender_");
        senderRuntime = (LanChatListenerRuntime) getField(sender, "lanChatListenerRuntime");
        senderRegistry = (LanChatPathRegistry) getField(sender, "lanChatPathRegistry");
        senderLifecycle = (LanPathLifecycle) getField(sender, "lanPathLifecycle");
        awaitSenderStartupListenerAttempt();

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

    @After public void tearDown() {
        if (senderLease != null && senderRuntime != null) senderRuntime.remove(senderLease);
        if (senderSocket != null) senderSocket.close();
        if (senderController != null) senderController.destroy();
        if (receiverController != null) receiverController.destroy();
        if (senderStore != null) senderStore.close();
        if (receiverStore != null) receiverStore.close();
        Context app = RuntimeEnvironment.getApplication();
        app.deleteDatabase("df_two_sender_lan_p2p_delivery.db");
        app.deleteDatabase("df_two_receiver_lan_p2p_delivery.db");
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
        DatagramPacket firstAck = receiveFromSenderSocket(8888);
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

        DatagramPacket secondMessage = receiveFromSenderSocket(8888);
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

    private void publishPrimaryReceiverPathAndStart() throws Exception {
        LanTransferPathSet pathSet = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(),
                Collections.singletonList(path),
                Collections.<String>emptySet());
        setField(receiver, "lanChatListenerPathPlan", LanChatListenerPathPlan.from(pathSet));
        receiverLifecycle.reconcileCompletePlan(Collections.singletonList(path));

        awaitStartupListenerSettled(receiver);
        Object startupSocket = getField(receiver, "rescueSocketRef");
        if (startupSocket instanceof DatagramSocket && !((DatagramSocket) startupSocket).isClosed()) {
            invoke(receiver, "requestRescueListenerRestart",
                    new Class<?>[]{String.class}, "two-service-integration-test");
        } else {
            invoke(receiver, "triggerRescueListener");
        }
        awaitListenerReady(receiver, receiverRuntime, pathFingerprint);
    }

    private void awaitSenderStartupListenerAttempt() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            Object listening = getField(sender, "isListeningForRescue");
            Object socketValue = getField(sender, "rescueSocketRef");
            if (socketValue instanceof DatagramSocket) {
                DatagramSocket socket = (DatagramSocket) socketValue;
                if (!socket.isClosed()) {
                    Thread worker = (Thread) getField(sender, "rescueListenerThread");
                    LanChatListenerInstance instance =
                            (LanChatListenerInstance) getField(sender, "activeLanChatListenerInstance");
                    assertNotNull("second Service must expose the exact startup listener owner", instance);
                    invoke(sender, "revokeLanChatListenerResource",
                            new Class<?>[]{LanChatListenerInstance.class}, instance);
                    socket.close();
                    awaitThreadStopped(worker);
                }
                return;
            }
            if (Boolean.FALSE.equals(listening)) return;
            Thread.sleep(10L);
        }
        fail("second Service did not settle its initial UDP/8888 listener attempt");
    }

    private static void awaitThreadStopped(Thread thread) throws Exception {
        if (thread == null) return;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline && thread.isAlive()) Thread.sleep(5L);
        assertFalse("retiring the exact listener socket must wake its receive worker", thread.isAlive());
    }

    private DatagramPacket receiveFromSenderSocket(int expectedSourcePort) throws Exception {
        byte[] buffer = new byte[4096];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        senderSocket.receive(packet);
        assertEquals("UDP packet must originate from the other Service's listener port",
                expectedSourcePort, packet.getPort());
        return packet;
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

    private static void awaitStartupListenerSettled(TrackingService service) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            Object socket = getField(service, "rescueSocketRef");
            Object listening = getField(service, "isListeningForRescue");
            if (socket instanceof DatagramSocket || Boolean.FALSE.equals(listening)) return;
            Thread.sleep(10L);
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

    private static LanChatStore replaceStore(TrackingService service, String prefix) throws Exception {
        LanChatStore old = (LanChatStore) getField(service, "lanChatStore");
        if (old != null) old.close();
        LanChatStore isolated = new LanChatStore(new IsolatedDatabaseContext(service, prefix));
        setField(service, "lanChatStore", isolated);
        return isolated;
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
        Field field = target.getClass().getSuperclass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field;
        try { field = target.getClass().getDeclaredField(name); }
        catch (NoSuchFieldException inherited) { field = getDeclaredField(target, name); }
        field.setAccessible(true);
        return field.get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field;
        try { field = target.getClass().getDeclaredField(name); }
        catch (NoSuchFieldException inherited) { field = getDeclaredField(target, name); }
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object invoke(Object target, String name) throws Exception {
        return invoke(target, name, new Class<?>[0]);
    }

    private static Object invoke(Object target, String name,
            Class<?>[] parameterTypes, Object... arguments) throws Exception {
        Method method = target.getClass().getSuperclass().getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(target, arguments);
    }

    private static final class IsolatedIdentityService extends TrackingService {
        private SharedPreferences identityPreferences;

        void useIdentity(String preferencesName, String deviceId) {
            identityPreferences = getApplicationContext().getSharedPreferences(
                    preferencesName, Context.MODE_PRIVATE);
            identityPreferences.edit().putString("saved_device_id", deviceId).commit();
        }

        @Override public SharedPreferences getSharedPreferences(String name, int mode) {
            if ("device_finder_prefs".equals(name) && identityPreferences != null) {
                return identityPreferences;
            }
            return super.getSharedPreferences(name, mode);
        }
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
