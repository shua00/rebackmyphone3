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

    private static final class BoundService {
        final ServiceConnection connection;
        final Messenger messenger;
        BoundService(ServiceConnection connection, Messenger messenger) {
            this.connection = connection;
            this.messenger = messenger;
        }
    }
}
