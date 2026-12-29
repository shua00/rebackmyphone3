package com.example.devicefinder;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class E4ThreeGuestProtocolControlTest {
    private static final long TIMEOUT_SECONDS = 70L;

    @Test public void executeRequestedProtocolControlAction() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("e4Role", "");
        String action = args.getString("e4Action", "");
        Class<?> serviceClass = serviceClass(role);
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Intent serviceIntent = new Intent(context, serviceClass);
        assertNotNull("role service must start", context.startService(serviceIntent));
        BoundService bound = bind(context, serviceIntent);
        try {
            Bundle data = new Bundle();
            int command;
            if ("configure".equals(action)) {
                String peerIp = args.getString("e4PeerIp", "");
                assertFalse("configure requires e4PeerIp", peerIp.isEmpty());
                data.putString("e4PeerIp", peerIp);
                data.putBoolean("skipRouteBinding", true);
                command = "sender".equals(role)
                        ? E4CrossProcessSessionHarness.CONFIGURE_SENDER
                        : E4CrossProcessSessionHarness.CONFIGURE_RECEIVER;
            } else if ("peer_readiness".equals(action)) {
                assertEquals("peer_readiness is sender-only", "sender", role);
                putPeerIds(args, data);
                command = E4CrossProcessSessionHarness.PEER_READINESS;
            } else if ("discovery".equals(action)) {
                assertEquals("discovery is sender-only", "sender", role);
                putMessage(args, data);
                command = E4CrossProcessSessionHarness.SEND_BROADCAST_DISCOVERY_MESSAGE;
            } else if ("discovery_status".equals(action)) {
                assertEquals("discovery_status is sender-only", "sender", role);
                putMessageId(args, data);
                putPeerIds(args, data);
                command = E4CrossProcessSessionHarness.DISCOVERY_STATUS;
            } else if ("send_multi".equals(action)) {
                assertEquals("send_multi is sender-only", "sender", role);
                putMessage(args, data);
                putPeerIds(args, data);
                command = E4CrossProcessSessionHarness.SEND_LONG_MESSAGE;
            } else if ("sender_status".equals(action)) {
                assertEquals("sender_status is sender-only", "sender", role);
                putMessageId(args, data);
                putPeerIds(args, data);
                command = E4CrossProcessSessionHarness.SENDER_STATUS;
            } else if ("receiver_status".equals(action)) {
                assertNotEquals("receiver_status is receiver/observer-only", "sender", role);
                putMessageId(args, data);
                command = E4CrossProcessSessionHarness.RECEIVER_STATUS;
            } else if ("stop".equals(action)) {
                command = E4CrossProcessSessionHarness.STOP_SESSION;
            } else if ("probe".equals(action)) {
                command = 1;
            } else {
                throw new AssertionError("unsupported e4Action: " + action);
            }

            Bundle response = request(bound.messenger, command, data);
            assertTrue(response.getString("error", ""), response.getBoolean("ok"));
            JSONObject json = bundleToJson(response);
            json.put("role", role);
            json.put("action", action);
            Bundle status = new Bundle();
            status.putString("E4_PROTOCOL_RESULT", json.toString());
            InstrumentationRegistry.getInstrumentation().sendStatus(0, status);
            System.out.println("E4_PROTOCOL_RESULT=" + json);
        } finally {
            context.unbindService(bound.connection);
        }
    }

    private static Class<?> serviceClass(String role) {
        if ("sender".equals(role)) return E4LocalProcessService.class;
        if ("receiver".equals(role)) return E4RemoteProcessService.class;
        if ("observer".equals(role)) return E4ObserverProcessService.class;
        throw new AssertionError("unsupported e4Role: " + role);
    }

    private static void putMessage(Bundle args, Bundle data) {
        putMessageId(args, data);
        String body = args.getString("e4Body", "");
        if (body.isEmpty()) throw new AssertionError("e4Body is required");
        data.putString("body", body);
    }

    private static void putMessageId(Bundle args, Bundle data) {
        String messageId = args.getString("e4MessageId", "");
        if (messageId.isEmpty()) throw new AssertionError("e4MessageId is required");
        data.putString("messageId", messageId);
    }

    private static void putPeerIds(Bundle args, Bundle data) {
        String encoded = args.getString("e4PeerIds", "");
        if (encoded.isEmpty()) throw new AssertionError("e4PeerIds is required");
        ArrayList<String> peerIds = new ArrayList<>();
        for (String peerId : encoded.split(",")) {
            if (peerId.isEmpty()) throw new AssertionError("e4PeerIds contains an empty identity");
            peerIds.add(peerId);
        }
        data.putStringArrayList("peerIds", peerIds);
    }

    private static BoundService bind(Context context, Intent intent) throws Exception {
        CountDownLatch connected = new CountDownLatch(1);
        Messenger[] messenger = new Messenger[1];
        ServiceConnection connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                messenger[0] = new Messenger(binder);
                connected.countDown();
            }
            @Override public void onServiceDisconnected(ComponentName name) {
                messenger[0] = null;
            }
        };
        assertTrue("role service bind must be accepted",
                context.bindService(intent, connection, Context.BIND_AUTO_CREATE));
        assertTrue("role service Binder did not connect",
                connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertNotNull(messenger[0]);
        return new BoundService(connection, messenger[0]);
    }

    private static Bundle request(Messenger target, int what, Bundle data) throws Exception {
        CountDownLatch replied = new CountDownLatch(1);
        Bundle[] response = new Bundle[1];
        Messenger reply = new Messenger(new Handler(
                InstrumentationRegistry.getInstrumentation().getTargetContext().getMainLooper()) {
            @Override public void handleMessage(Message message) {
                response[0] = message.getData();
                replied.countDown();
            }
        });
        Message message = Message.obtain(null, what);
        message.replyTo = reply;
        if (data != null) message.setData(data);
        target.send(message);
        assertTrue("role service command timed out",
                replied.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertNotNull(response[0]);
        return response[0];
    }

    private static JSONObject bundleToJson(Bundle bundle) throws Exception {
        JSONObject json = new JSONObject();
        for (String key : bundle.keySet()) {
            Object value = bundle.get(key);
            if (value instanceof Bundle) {
                json.put(key, bundleToJson((Bundle) value));
            } else if (value instanceof ArrayList<?>) {
                JSONArray array = new JSONArray();
                for (Object item : (ArrayList<?>) value) {
                    if (item instanceof Bundle) array.put(bundleToJson((Bundle) item));
                    else array.put(item);
                }
                json.put(key, array);
            } else {
                json.put(key, value);
            }
        }
        return json;
    }


    private static final String STOP_ACTION = "com.example.devicefinder.E4_THREE_PEER_STOP";

    /** Keep a real recipient Listener/Service process alive while the sender discovers peers. */
    @Test public void holdReceiverRoleForThreePeerDiscovery() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("e4Role", "");
        assertNotEquals("only recipient roles may hold a Listener", "sender", role);
        String peerIp = args.getString("e4PeerIp", "");
        assertFalse("e4PeerIp is required", peerIp.isEmpty());
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Intent serviceIntent = new Intent(context, serviceClass(role));
        assertNotNull(context.startService(serviceIntent));
        BoundService bound = bind(context, serviceIntent);
        CountDownLatch stop = new CountDownLatch(1);
        android.content.BroadcastReceiver receiver = new android.content.BroadcastReceiver() {
            @Override public void onReceive(Context ignored, Intent intent) {
                stop.countDown();
            }
        };
        android.content.IntentFilter filter = new android.content.IntentFilter(STOP_ACTION);
        boolean registered = false;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(receiver, filter);
            }
            registered = true;
            Bundle config = new Bundle();
            config.putString("e4PeerIp", peerIp);
            config.putBoolean("skipRouteBinding", true);
            Bundle configured = request(bound.messenger,
                    E4CrossProcessSessionHarness.CONFIGURE_RECEIVER, config);
            assertTrue(configured.getString("error", ""), configured.getBoolean("ok"));
            Bundle readyStatus = new Bundle();
            readyStatus.putString("E4_PROTOCOL_SERVER_READY",
                    "role=" + role + " pid=" + configured.getInt("pid")
                            + " local=" + configured.getString("localAddress")
                            + " listenerPort=" + configured.getInt("listenerPort"));
            InstrumentationRegistry.getInstrumentation().sendStatus(0, readyStatus);
            System.out.println("E4_PROTOCOL_SERVER_READY role=" + role
                    + " pid=" + configured.getInt("pid")
                    + " local=" + configured.getString("localAddress")
                    + " listenerPort=" + configured.getInt("listenerPort"));
            assertTrue("host did not request recipient Listener shutdown",
                    stop.await(4, TimeUnit.MINUTES));
            String deliveryMessageId = args.getString("e4MessageId", "");
            String expectedDeliveryBody = args.getString("e4Body", "");
            if (!deliveryMessageId.isEmpty() && !expectedDeliveryBody.isEmpty()) {
                Bundle deliveryRequest = new Bundle();
                deliveryRequest.putString("messageId", deliveryMessageId);
                Bundle deliveryStatus = request(bound.messenger,
                        E4CrossProcessSessionHarness.RECEIVER_STATUS, deliveryRequest);
                assertTrue(deliveryStatus.getString("error", ""), deliveryStatus.getBoolean("ok"));
                assertTrue(role + " did not commit the multi-peer message to Inbox",
                        deliveryStatus.getBoolean("inboxPresent"));
                assertEquals(role + " Inbox body differs from the sender payload",
                        expectedDeliveryBody, deliveryStatus.getString("inboxBody", ""));
                assertEquals(role + " retained partial fragments after Inbox commit",
                        0, deliveryStatus.getInt("partialFragmentCount"));
                assertTrue(role + " Listener socket/Lease must remain current through delivery",
                        deliveryStatus.getBoolean("receiverSocketCurrent")
                                && deliveryStatus.getBoolean("receiverDispatchContextCurrent")
                                && deliveryStatus.getBoolean("receiverPathVersionCurrent")
                                && deliveryStatus.getBoolean("receiverResourceOwnerActive"));
                JSONObject deliveryJson = bundleToJson(deliveryStatus);
                deliveryJson.put("ok", true);
                deliveryJson.put("role", role);
                deliveryJson.put("action", "verify_multi_peer_inbox");
                Bundle deliveryResult = new Bundle();
                deliveryResult.putString("E4_PROTOCOL_SERVER_RESULT", deliveryJson.toString());
                InstrumentationRegistry.getInstrumentation().sendStatus(0, deliveryResult);
                System.out.println("E4_PROTOCOL_SERVER_RESULT=" + deliveryJson);
            }
            Bundle stopped = request(bound.messenger,
                    E4CrossProcessSessionHarness.STOP_SESSION, null);
            assertTrue(stopped.getString("error", ""), stopped.getBoolean("ok"));
            String serverLogs = stopped.getString("serviceMemoryLogs", "");
            Bundle logsStatus = new Bundle();
            logsStatus.putString("E4_PROTOCOL_SERVER_LOGS",
                    serverLogs.length() > 18000 ? serverLogs.substring(serverLogs.length() - 18000) : serverLogs);
            InstrumentationRegistry.getInstrumentation().sendStatus(0, logsStatus);
            System.out.println("E4_PROTOCOL_SERVER_LOGS=" + serverLogs);
            Bundle stoppedStatus = new Bundle();
            stoppedStatus.putString("E4_PROTOCOL_SERVER_STOPPED",
                    "role=" + role + " pid=" + stopped.getInt("pid"));
            InstrumentationRegistry.getInstrumentation().sendStatus(0, stoppedStatus);
            System.out.println("E4_PROTOCOL_SERVER_STOPPED role=" + role
                    + " pid=" + stopped.getInt("pid"));
        } finally {
            if (registered) context.unregisterReceiver(receiver);
            context.unbindService(bound.connection);
        }
    }

    /** One uninterrupted Sender instrumentation process owns ACK ingress for the whole test. */
    @Test public void runSenderDiscoveryScenario() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        assertEquals("sender role required", "sender", args.getString("e4Role", ""));
        String receiverIp = args.getString("e4PeerIp", "");
        String observerIp = args.getString("e4ExpectedObserverIp", "");
        String messageId = args.getString("e4MessageId", "");
        String body = args.getString("e4Body", "");
        int timeoutSeconds = args.getInt("e4TimeoutSeconds", 45);
        assertFalse("e4PeerIp is required", receiverIp.isEmpty());
        assertFalse("observer IP is required", observerIp.isEmpty());
        assertFalse("messageId is required", messageId.isEmpty());
        assertFalse("body is required", body.isEmpty());
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Intent serviceIntent = new Intent(context, E4LocalProcessService.class);
        assertNotNull(context.startService(serviceIntent));
        BoundService bound = bind(context, serviceIntent);
        JSONObject resultJson = new JSONObject();
        try {
            Bundle configure = new Bundle();
            configure.putString("e4PeerIp", receiverIp);
            configure.putBoolean("skipRouteBinding", true);
            Bundle configured = request(bound.messenger,
                    E4CrossProcessSessionHarness.CONFIGURE_SENDER, configure);
            assertTrue(configured.getString("error", ""), configured.getBoolean("ok"));

            ArrayList<String> peerIds = new ArrayList<>();
            peerIds.add("e4_receiver");
            peerIds.add("e4_observer");
            Bundle readinessRequest = new Bundle();
            readinessRequest.putStringArrayList("peerIds", peerIds);
            Bundle initial = request(bound.messenger,
                    E4CrossProcessSessionHarness.PEER_READINESS, readinessRequest);
            assertTrue(initial.getString("error", ""), initial.getBoolean("ok"));
            assertTrue("Sender ACK ingress must remain current in this instrumentation session",
                    initial.getBoolean("senderAckIngressCurrent"));
            assertEmptyReadiness(initial, peerIds);

            String discoveryMode = args.getString("e4DiscoveryMode", "broadcast");
            Bundle dispatched;
            if ("directed_unicast".equals(discoveryMode)) {
                ArrayList<String> directedPeerIds = new ArrayList<>();
                directedPeerIds.add("e4_receiver");
                directedPeerIds.add("e4_observer");
                ArrayList<String> directedPeerIps = new ArrayList<>();
                directedPeerIps.add(receiverIp);
                directedPeerIps.add(observerIp);
                Bundle directed = new Bundle();
                directed.putStringArrayList("peerIds", directedPeerIds);
                directed.putStringArrayList("peerIps", directedPeerIps);
                dispatched = request(bound.messenger,
                        E4CrossProcessSessionHarness.SEND_DIRECTED_DISCOVERY_CHALLENGES, directed);
                assertTrue(dispatched.getString("error", ""), dispatched.getBoolean("ok"));
                assertEquals("both real directed Challenges must complete authenticated route admission", 2,
                        dispatched.getInt("authenticatedRouteCount"));
                assertTrue("peer state must be empty before the first directed Challenge",
                        dispatched.getBoolean("peerRowsEmptyBeforeDispatch"));
            } else {
                Bundle discovery = new Bundle();
                discovery.putString("messageId", messageId);
                discovery.putString("body", body);
                dispatched = request(bound.messenger,
                        E4CrossProcessSessionHarness.SEND_BROADCAST_DISCOVERY_MESSAGE, discovery);
                assertTrue(dispatched.getString("error", ""), dispatched.getBoolean("ok"));
                assertEquals(0, dispatched.getInt("initialTargetCount"));
                assertTrue("production empty-recipient send did not register a fresh peer.hello challenge",
                        dispatched.getBoolean("discoveryBroadcastTriggered"));
            }
            if (!"directed_unicast".equals(discoveryMode)) {
                ArrayList<String> challengeIds = dispatched.getStringArrayList("challengeIds");
                assertNotNull("discovery challenge IDs missing", challengeIds);
                assertEquals("both recipients must have outstanding challenges", 2, challengeIds.size());
            }

            long deadline = android.os.SystemClock.elapsedRealtime()
                    + TimeUnit.SECONDS.toMillis(Math.max(5, timeoutSeconds));
            Bundle latest = null;
            while (android.os.SystemClock.elapsedRealtime() < deadline) {
                latest = request(bound.messenger,
                        E4CrossProcessSessionHarness.PEER_READINESS, readinessRequest);
                assertTrue(latest.getString("error", ""), latest.getBoolean("ok"));
                if (latest.getBoolean("allPeersReady")
                        && latest.getInt("readyPeerCount") == peerIds.size()) break;
                Thread.sleep(500L);
            }
            assertNotNull(latest);
            assertTrue("Sender ACK ingress became stale during first discovery",
                    latest.getBoolean("senderAckIngressCurrent"));
            if (!latest.getBoolean("allPeersReady")) {
                resultJson.put("ok", false);
                resultJson.put("role", "sender");
                resultJson.put("action", "run_discovery_diagnostic");
                resultJson.put("initialReadiness", bundleToJson(initial));
                resultJson.put("finalReadiness", bundleToJson(latest));
                resultJson.put("discoveryTrigger", bundleToJson(dispatched));
                resultJson.put("senderServiceMemoryLogs", latest.getString("serviceMemoryLogs", ""));
                resultJson.put("pendingPeerChallengeCount", latest.getInt("pendingPeerChallengeCount"));
                resultJson.put("lastPeerDiscoveryAt", latest.getLong("lastPeerDiscoveryAt"));
                resultJson.put("peerDiscoveryInFlight", latest.getBoolean("peerDiscoveryInFlight"));
                Bundle diagnosticStatus = new Bundle();
                diagnosticStatus.putString("E4_PROTOCOL_DIAGNOSTIC", resultJson.toString());
                InstrumentationRegistry.getInstrumentation().sendStatus(0, diagnosticStatus);
                System.out.println("E4_PROTOCOL_DIAGNOSTIC=" + resultJson);
            }
            assertTrue("both recipients must publish current authenticated route bindings; "
                            + "readiness=" + bundleToJson(latest)
                            + " senderLogs=" + FileLogger.getMemoryLogs(),
                    latest.getBoolean("allPeersReady"));
            assertAuthenticatedRoutes(latest, receiverIp, observerIp);

            // D1b: freeze the two ACK-authenticated peers into one durable Outbox target
            // snapshot, then use the real sendLocalUdpMessage -> dispatchLanChatTargetPacket path.
            Bundle multiSend = new Bundle();
            multiSend.putString("messageId", messageId);
            multiSend.putString("body", body);
            multiSend.putStringArrayList("peerIds", peerIds);
            Bundle queued = request(bound.messenger,
                    E4CrossProcessSessionHarness.SEND_LONG_MESSAGE, multiSend);
            assertTrue(queued.getString("error", ""), queued.getBoolean("ok"));
            assertEquals("D1b must freeze exactly two authenticated targets",
                    2, queued.getInt("targetCount"));
            ArrayList<String> queuedPeerIds = queued.getStringArrayList("targetPeerIds");
            assertNotNull("D1b target peer snapshot missing", queuedPeerIds);
            assertEquals(new java.util.HashSet<>(peerIds),
                    new java.util.HashSet<>(queuedPeerIds));
            int fragmentCount = queued.getInt("fragmentCount");
            assertTrue("D1b payload must exercise fragmented Chat delivery", fragmentCount > 1);

            Bundle statusRequest = new Bundle();
            statusRequest.putString("messageId", messageId);
            statusRequest.putStringArrayList("peerIds", peerIds);
            long deliveryDeadline = android.os.SystemClock.elapsedRealtime()
                    + TimeUnit.SECONDS.toMillis(Math.max(30, timeoutSeconds));
            Bundle deliveryStatus = null;
            while (android.os.SystemClock.elapsedRealtime() < deliveryDeadline) {
                deliveryStatus = request(bound.messenger,
                        E4CrossProcessSessionHarness.SENDER_STATUS, statusRequest);
                assertTrue(deliveryStatus.getString("error", ""), deliveryStatus.getBoolean("ok"));
                String ackFailure = deliveryStatus.getString("ackReceiverFailure", "");
                assertTrue("Sender ACK ingress failed during D1b: " + ackFailure
                                + " logs=" + deliveryStatus.getString("senderRecentLogs", ""),
                        ackFailure.isEmpty());
                if (deliveryStatus.getBoolean("allTargetsAcked")
                        && deliveryStatus.getInt("ackedTargetCount") == peerIds.size()) break;
                Thread.sleep(150L);
            }
            assertNotNull(deliveryStatus);
            assertTrue("both D1b Outbox targets must be ACKed; status="
                            + bundleToJson(deliveryStatus),
                    deliveryStatus.getBoolean("allTargetsAcked"));
            assertEquals(2, deliveryStatus.getInt("targetCount"));
            assertEquals(2, deliveryStatus.getInt("ackedTargetCount"));
            assertTrue("Sender ACK receiver must remain active",
                    deliveryStatus.getBoolean("ackReceiverRunning"));
            assertTrue("Sender ACK ingress socket, Path, Lease and RouteBinding must remain current",
                    deliveryStatus.getBoolean("sessionSocketCurrent")
                            && deliveryStatus.getBoolean("sessionDispatchContextCurrent")
                            && deliveryStatus.getBoolean("sessionPathVersionCurrent")
                            && deliveryStatus.getBoolean("sessionResourceOwnerActive")
                            && deliveryStatus.getBoolean("sessionRouteBindingCurrent"));
            ArrayList<Bundle> targetStatuses =
                    deliveryStatus.getParcelableArrayList("peerTargets");
            assertNotNull("D1b target status list missing", targetStatuses);
            assertEquals(2, targetStatuses.size());
            java.util.Map<String, String> expectedEndpoints = new java.util.HashMap<>();
            expectedEndpoints.put("e4_receiver", receiverIp + ":8888");
            expectedEndpoints.put("e4_observer", observerIp + ":8888");
            java.util.HashSet<String> ackedPeers = new java.util.HashSet<>();
            for (Bundle target : targetStatuses) {
                String peerId = target.getString("peerId", "");
                assertTrue("unexpected or duplicate D1b target " + peerId,
                        expectedEndpoints.containsKey(peerId) && ackedPeers.add(peerId));
                assertTrue("target did not reach durable ACKED state: " + peerId,
                        target.getBoolean("acked"));
                String bitmap = target.getString("fragmentAckBitmap", "");
                assertEquals("fragment ACK bitmap length differs for " + peerId,
                        fragmentCount, bitmap.length());
                assertFalse("fragment ACK bitmap incomplete for " + peerId,
                        bitmap.contains("0"));
                assertTrue("target RouteBinding changed before completion: " + peerId,
                        target.getBoolean("routeBindingCurrent"));
                String endpoint = target.getString("routeEndpoint", "");
                if (endpoint.startsWith("/")) endpoint = endpoint.substring(1);
                assertEquals(expectedEndpoints.get(peerId), endpoint);
                assertTrue("no production dispatch attempt for " + peerId,
                        target.getInt("attemptCount") > 0);
            }
            assertEquals(new java.util.HashSet<>(peerIds), ackedPeers);
            String senderLogs = deliveryStatus.getString("senderRecentLogs", "");
            assertTrue("production dispatchLanChatTargetPacket fragment evidence missing",
                    senderLogs.contains("E4_DIAG fragment dispatch message=" + messageId));
            assertTrue("production fragment dispatch did not cover Receiver and Observer",
                    senderLogs.contains("peer=e4_receiver") && senderLogs.contains("peer=e4_observer"));

            JSONObject multiPeerDelivery = new JSONObject();
            multiPeerDelivery.put("queued", bundleToJson(queued));
            multiPeerDelivery.put("finalStatus", bundleToJson(deliveryStatus));
            multiPeerDelivery.put("allTargetsAcked", deliveryStatus.getBoolean("allTargetsAcked"));
            multiPeerDelivery.put("fragmentCount", fragmentCount);
            multiPeerDelivery.put("productionDispatchEvidence",
                    "E4_DIAG fragment dispatch entries for both authenticated peers");

            resultJson.put("ok", true);
            resultJson.put("role", "sender");
            resultJson.put("action", "run_discovery_and_multi_peer_delivery");
            resultJson.put("messageId", messageId);
            resultJson.put("discoveryTrigger", bundleToJson(dispatched));
            resultJson.put("multiPeerDelivery", multiPeerDelivery);
            resultJson.put("senderPid", android.os.Process.myPid());
            resultJson.put("senderAckIngressCurrent",
                    deliveryStatus.getBoolean("sessionDispatchContextCurrent"));
            resultJson.put("initialReadiness", bundleToJson(initial));
            resultJson.put("finalReadiness", bundleToJson(latest));
        } finally {
            try {
                Bundle stopped = request(bound.messenger,
                        E4CrossProcessSessionHarness.STOP_SESSION, null);
                assertTrue(stopped.getString("error", ""), stopped.getBoolean("ok"));
                resultJson.put("senderSessionStopped", true);
            } catch (Throwable stopFailure) {
                resultJson.put("senderSessionStopped", false);
                resultJson.put("senderStopError", stopFailure.toString());
            }
            context.unbindService(bound.connection);
        }
        Bundle status = new Bundle();
        status.putString("E4_PROTOCOL_RESULT", resultJson.toString());
        InstrumentationRegistry.getInstrumentation().sendStatus(0, status);
        System.out.println("E4_PROTOCOL_RESULT=" + resultJson);
    }

    private static void assertEmptyReadiness(Bundle response, ArrayList<String> expected) {
        ArrayList<Bundle> items = response.getParcelableArrayList("peerReadiness");
        assertNotNull("initial peerReadiness missing", items);
        assertEquals(expected.size(), items.size());
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (Bundle item : items) {
            String peerId = item.getString("peerId", "");
            assertTrue("unexpected/duplicate initial peer " + peerId,
                    expected.contains(peerId) && seen.add(peerId));
            assertEquals("peer row must be empty before discovery: " + peerId,
                    0, item.getInt("peerRowCount"));
            assertFalse("route binding must not be preseeded: " + peerId,
                    item.getBoolean("routeBindingCurrent"));
            assertFalse("peer must not be ready before discovery: " + peerId,
                    item.getBoolean("ready"));
        }
        assertEquals(new java.util.HashSet<>(expected), seen);
    }

    private static void assertAuthenticatedRoutes(Bundle response,
                                                   String receiverIp, String observerIp) {
        ArrayList<Bundle> items = response.getParcelableArrayList("peerReadiness");
        assertNotNull("final peerReadiness missing", items);
        assertEquals(2, items.size());
        java.util.Map<String, String> expected = new java.util.HashMap<>();
        expected.put("e4_receiver", receiverIp);
        expected.put("e4_observer", observerIp);
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (Bundle item : items) {
            String peerId = item.getString("peerId", "");
            assertTrue("unexpected/duplicate authenticated peer " + peerId,
                    expected.containsKey(peerId) && seen.add(peerId));
            assertTrue("peer row missing for " + peerId, item.getInt("peerRowCount") > 0);
            assertTrue("current RouteBinding missing for " + peerId,
                    item.getBoolean("routeBindingCurrent"));
            assertTrue("ready flag missing for " + peerId, item.getBoolean("ready"));
            String endpoint = item.getString("endpoint", "");
            if (endpoint.startsWith("/")) endpoint = endpoint.substring(1);
            assertEquals(expected.get(peerId) + ":8888", endpoint);
            assertFalse("Path fingerprint missing for " + peerId,
                    item.getString("pathFingerprint", "").isEmpty());
            assertTrue("Listener generation missing for " + peerId,
                    item.getLong("listenerGeneration") > 0L);
        }
        assertEquals(expected.keySet(), seen);
    }

    private static final class BoundService {
        final ServiceConnection connection;
        final Messenger messenger;
        BoundService(ServiceConnection connection, Messenger messenger) {
            this.connection = connection;
            this.messenger = messenger;
        }
    }
}
