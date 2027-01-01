package com.example.devicefinder;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.Ignore;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/** Proves three Debug TrackingService roles have distinct Linux PIDs and SQLite files. */
@RunWith(AndroidJUnit4.class)
public final class E4IndependentProcessIsolationTest {
    private static final long TIMEOUT_SECONDS = 60L;

    @Test public void servicesRunInDifferentProcessesWithIndependentSqliteLedgers()
            throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        BoundService local = bind(context, E4LocalProcessService.class);
        BoundService remote = bind(context, E4RemoteProcessService.class);
        BoundService observer = bind(context, E4ObserverProcessService.class);
        try {
            Bundle localInfo = request(local.currentMessenger(), 1, null);
            Bundle remoteInfo = request(remote.currentMessenger(), 1, null);
            Bundle observerInfo = request(observer.currentMessenger(), 1, null);
            assertTrue(localInfo.getString("error", ""), localInfo.getBoolean("ok"));
            assertTrue(remoteInfo.getString("error", ""), remoteInfo.getBoolean("ok"));
            assertTrue(observerInfo.getString("error", ""), observerInfo.getBoolean("ok"));

            assertEquals("sender role identity", "e4_sender", localInfo.getString("e4DeviceId"));
            assertEquals("receiver role identity", "e4_receiver", remoteInfo.getString("e4DeviceId"));
            assertEquals("observer role identity", "e4_observer", observerInfo.getString("e4DeviceId"));
            assertEquals("sender role must target receiver", "e4_receiver", localInfo.getString("e4PeerId"));
            assertEquals("receiver role must target sender", "e4_sender", remoteInfo.getString("e4PeerId"));
            assertEquals("observer role must target sender", "e4_sender", observerInfo.getString("e4PeerId"));
            assertTrue(localInfo.getBoolean("e4IsSender"));
            assertFalse(remoteInfo.getBoolean("e4IsSender"));
            assertFalse(observerInfo.getBoolean("e4IsSender"));

            int localPid = localInfo.getInt("pid");
            int remotePid = remoteInfo.getInt("pid");
            int observerPid = observerInfo.getInt("pid");
            assertNotEquals("Sender and Receiver must be different Linux processes", localPid, remotePid);
            assertNotEquals("Sender and Observer must be different Linux processes", localPid, observerPid);
            assertNotEquals("Receiver and Observer must be different Linux processes", remotePid, observerPid);

            String localDb = localInfo.getString("databasePath");
            String remoteDb = remoteInfo.getString("databasePath");
            String observerDb = observerInfo.getString("databasePath");
            assertNotEquals("Sender and Receiver must own distinct SQLite files", localDb, remoteDb);
            assertNotEquals("Sender and Observer must own distinct SQLite files", localDb, observerDb);
            assertNotEquals("Receiver and Observer must own distinct SQLite files", remoteDb, observerDb);
            assertTrue("Observer database must use its own namespace", observerDb.contains("e4_observer_"));
            assertFalse("all roles must publish a Service Epoch", localInfo.getString("serviceEpoch", "").isEmpty());
            assertFalse("all roles must publish a Service Epoch", remoteInfo.getString("serviceEpoch", "").isEmpty());
            assertFalse("all roles must publish a Service Epoch", observerInfo.getString("serviceEpoch", "").isEmpty());

            Bundle localWrite = new Bundle();
            localWrite.putString("key", "e4-three-role-local-marker");
            localWrite.putString("value", "local-only");
            assertTrue(request(local.currentMessenger(), 2, localWrite).getBoolean("ok"));

            Bundle remoteWrite = new Bundle();
            remoteWrite.putString("key", "e4-three-role-remote-marker");
            remoteWrite.putString("value", "remote-only");
            assertTrue(request(remote.currentMessenger(), 2, remoteWrite).getBoolean("ok"));

            Bundle observerWrite = new Bundle();
            observerWrite.putString("key", "e4-three-role-observer-marker");
            observerWrite.putString("value", "observer-only");
            assertTrue(request(observer.currentMessenger(), 2, observerWrite).getBoolean("ok"));

            assertFalse("Sender marker must not leak into Receiver SQLite",
                    request(remote.currentMessenger(), 3, localWrite).getBoolean("present"));
            assertFalse("Sender marker must not leak into Observer SQLite",
                    request(observer.currentMessenger(), 3, localWrite).getBoolean("present"));
            assertFalse("Receiver marker must not leak into Sender SQLite",
                    request(local.currentMessenger(), 3, remoteWrite).getBoolean("present"));
            assertFalse("Receiver marker must not leak into Observer SQLite",
                    request(observer.currentMessenger(), 3, remoteWrite).getBoolean("present"));
            assertFalse("Observer marker must not leak into Sender SQLite",
                    request(local.currentMessenger(), 3, observerWrite).getBoolean("present"));
            assertFalse("Observer marker must not leak into Receiver SQLite",
                    request(remote.currentMessenger(), 3, observerWrite).getBoolean("present"));

            assertEquals("Sender must retain its own marker", "local-only",
                    request(local.currentMessenger(), 3, localWrite).getString("value"));
            assertEquals("Receiver must retain its own marker", "remote-only",
                    request(remote.currentMessenger(), 3, remoteWrite).getString("value"));
            assertEquals("Observer must retain its own marker", "observer-only",
                    request(observer.currentMessenger(), 3, observerWrite).getString("value"));
        } finally {
            context.unbindService(local.connection);
            context.unbindService(remote.connection);
            context.unbindService(observer.connection);
            context.stopService(new Intent(context, E4LocalProcessService.class));
            context.stopService(new Intent(context, E4RemoteProcessService.class));
            context.stopService(new Intent(context, E4ObserverProcessService.class));
        }
    }

    @Ignore("Deferred: two Service processes in one emulator are not independent UDP hosts; retain #4484 as historical same-emulator evidence until dual-AVD topology exists.")
    @Test public void longMessageDeliveryUsesProductionUdpAndAckGatesAcrossProcesses()
            throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        BoundService sender = bind(context, E4LocalProcessService.class);
        BoundService receiver = bind(context, E4RemoteProcessService.class);
        try {
            Bundle receiverInfo = request(receiver.currentMessenger(),
                    E4CrossProcessSessionHarness.CONFIGURE_RECEIVER, null);
            assertTrue(receiverInfo.getString("error", ""), receiverInfo.getBoolean("ok"));
            Bundle senderInfo = request(sender.currentMessenger(),
                    E4CrossProcessSessionHarness.CONFIGURE_SENDER, null);
            assertTrue(senderInfo.getString("error", ""), senderInfo.getBoolean("ok"));

            assertNotEquals("sender and receiver must be separate Linux processes",
                    senderInfo.getInt("pid"), receiverInfo.getInt("pid"));
            assertNotEquals("sender and receiver must own separate SQLite files",
                    senderInfo.getString("databasePath"), receiverInfo.getString("databasePath"));
            assertEquals("receiver must expose its production primary UDP listener",
                    8888, receiverInfo.getInt("listenerPort"));
            assertEquals("sender must expose its test-owned ACK ingress socket",
                    8887, senderInfo.getInt("ackPort"));
            assertEquals("both processes must reconcile the same emulator LAN path",
                    receiverInfo.getString("pathFingerprint"),
                    senderInfo.getString("pathFingerprint"));

            // Run two independent durable messages over the same process pair and path.
            // This catches a first-window/continuation race that a single successful send
            // could otherwise miss.
            assertLongMessageRoundTrip(sender.currentMessenger(), receiver.currentMessenger(),
                    "e4-cross-process-long-20261224-a", 'E');
            assertLongMessageRoundTrip(sender.currentMessenger(), receiver.currentMessenger(),
                    "e4-cross-process-long-20261224-b", 'R');
        } finally {
            try { request(sender.currentMessenger(), E4CrossProcessSessionHarness.STOP_SESSION, null); }
            catch (Exception ignored) { }
            try { request(receiver.currentMessenger(), E4CrossProcessSessionHarness.STOP_SESSION, null); }
            catch (Exception ignored) { }
            context.unbindService(sender.connection);
            context.unbindService(receiver.connection);
            context.stopService(new Intent(context, E4LocalProcessService.class));
            context.stopService(new Intent(context, E4RemoteProcessService.class));
        }
    }

    @Test public void completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch()
            throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        BoundService receiver = bind(context, E4RemoteProcessService.class);
        BoundService restartedReceiver = null;
        String stage = "initial bind";
        final String messageId = "e4-process-restart-inbox-20261224";
        final String body = "E4 durable Inbox survives receiver process death and recreation";
        final String senderId = "e4_sender";
        try {
            Bundle beforeDeath = request(receiver.currentMessenger(), 1, null);
            assertTrue(beforeDeath.getString("error", ""), beforeDeath.getBoolean("ok"));
            int oldPid = beforeDeath.getInt("pid");
            String oldDatabasePath = beforeDeath.getString("databasePath");
            String oldServiceEpoch = beforeDeath.getString("serviceEpoch");
            assertNotNull("TrackingService must expose its persisted Peer ID",
                    beforeDeath.getString("actualDeviceId"));
            assertNotNull(oldDatabasePath);
            assertNotNull(oldServiceEpoch);
            assertFalse("TrackingService must publish a non-empty Service Epoch",
                    oldServiceEpoch.isEmpty());
            assertNotEquals("instrumentation must not kill its own process",
                    android.os.Process.myPid(), oldPid);

            stage = "commit Inbox through production fragment coordinator";
            Bundle fixture = new Bundle();
            fixture.putString("messageId", messageId);
            fixture.putString("body", body);
            fixture.putString("senderId", senderId);
            Bundle committed = request(receiver.currentMessenger(),
                    E4CrossProcessSessionHarness.COMMIT_RESTART_FIXTURE, fixture);
            assertTrue(committed.getString("error", ""), committed.getBoolean("ok"));
            assertEquals("INBOX_COMMITTED", committed.getString("receiveStatus"));
            assertTrue(committed.getBoolean("inboxCommitted"));
            assertTrue(committed.getBoolean("fragmentCacheCleared"));

            stage = "verify durable Inbox before death";
            Bundle query = new Bundle();
            query.putString("messageId", messageId);
            Bundle inboxBeforeDeath = request(receiver.currentMessenger(),
                    E4CrossProcessSessionHarness.RECEIVER_STATUS, query);
            assertTrue(inboxBeforeDeath.getBoolean("inboxPresent"));
            assertEquals(body, inboxBeforeDeath.getString("inboxBody"));
            assertEquals(0, inboxBeforeDeath.getInt("partialFragmentCount"));

            stage = "persist a non-default Peer ID through the production resolver";
            final String persistedPeerId = "e4-persisted-peer-identity-20270101";
            Bundle identityFixture = new Bundle();
            identityFixture.putString("deviceId", persistedPeerId);
            Bundle identitySaved = request(receiver.currentMessenger(),
                    E4CrossProcessSessionHarness.SET_TEST_DEVICE_ID, identityFixture);
            assertTrue(identitySaved.getString("error", ""), identitySaved.getBoolean("ok"));
            assertEquals(persistedPeerId, identitySaved.getString("actualDeviceId"));

            // Kill the process while its Service binding is held: no onDestroy cleanup may
            // masquerade as process-death persistence. The test intentionally performs no UDP.
            stage = "kill receiver Linux process";
            android.os.Process.killProcess(oldPid);
            assertTrue("ServiceConnection must observe receiver process death",
                    receiver.awaitDisconnected(15L, TimeUnit.SECONDS));
            stage = "wait for automatic bound-Service recreation";
            if (!receiver.awaitReconnected(10L, TimeUnit.SECONDS)) {
                restartedReceiver = bind(context, E4RemoteProcessService.class);
            }
            stage = "probe recreated receiver";
            Messenger restartedMessenger = receiver.currentMessenger();
            if (restartedMessenger == null && restartedReceiver != null) {
                restartedMessenger = restartedReceiver.currentMessenger();
            }
            assertNotNull("recreated Service must expose a fresh Binder", restartedMessenger);
            Bundle restartedProbe = request(restartedMessenger, 1, null);
            assertTrue(restartedProbe.getString("error", ""), restartedProbe.getBoolean("ok"));
            assertNotEquals("receiver must be recreated in a new Linux process",
                    oldPid, restartedProbe.getInt("pid"));
            assertEquals("recreated process must reopen the same durable SQLite file",
                    oldDatabasePath, restartedProbe.getString("databasePath"));
            assertNotEquals("new Service Epoch must invalidate old process-local PathVersions",
                    oldServiceEpoch, restartedProbe.getString("serviceEpoch"));
            assertEquals("saved Peer ID must survive process death without being regenerated",
                    persistedPeerId, restartedProbe.getString("actualDeviceId"));

            stage = "verify durable Inbox after restart";
            Bundle afterRestart = request(restartedMessenger,
                    E4CrossProcessSessionHarness.RECEIVER_STATUS, query);
            assertTrue("durable Inbox row must survive receiver process death",
                    afterRestart.getBoolean("inboxPresent"));
            assertEquals(body, afterRestart.getString("inboxBody"));
            assertEquals("committed message must not recreate partial fragment state",
                    0, afterRestart.getInt("partialFragmentCount"));
        } catch (Throwable failure) {
            throw new AssertionError("E4-C process-restart evidence failed at stage=" + stage
                    + ", cause=" + failure, failure);
        } finally {
            context.unbindService(receiver.connection);
            if (restartedReceiver != null) context.unbindService(restartedReceiver.connection);
            context.stopService(new Intent(context, E4RemoteProcessService.class));
        }
    }

    private static void assertLongMessageRoundTrip(Messenger sender, Messenger receiver,
            String messageId, char fill) throws Exception {
        final String body = repeat(fill, 2700); // 9 fragments; exercises the 8-fragment window.
        Bundle send = new Bundle();
        send.putString("messageId", messageId);
        send.putString("body", body);
        Bundle admitted = request(sender, E4CrossProcessSessionHarness.SEND_LONG_MESSAGE, send);
        assertTrue(admitted.getString("error", ""), admitted.getBoolean("ok"));
        assertEquals("message must be fragmented into nine protocol fragments",
                9, admitted.getInt("fragmentCount"));
        assertEquals("E4 must freeze only its explicit cross-process receiver",
                1, admitted.getInt("targetCount"));

        Bundle query = new Bundle();
        query.putString("messageId", messageId);
        Bundle senderStatus = null;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
        while (System.nanoTime() < deadline) {
            senderStatus = request(sender, E4CrossProcessSessionHarness.SENDER_STATUS, query);
            assertTrue(senderStatus.getString("error", ""), senderStatus.getBoolean("ok"));
            String ingressFailure = senderStatus.getString("ackReceiverFailure", "");
            assertTrue("sender production ACK ingress failed: " + ingressFailure,
                    ingressFailure.isEmpty());
            if (senderStatus.getBoolean("allTargetsAcked")
                    && "111111111".equals(senderStatus.getString("ackBitmap"))) break;
            Thread.sleep(100L);
        }
        assertNotNull(senderStatus);
        if (!senderStatus.getBoolean("allTargetsAcked")) {
            Bundle receiverDiagnostic = request(receiver,
                    E4CrossProcessSessionHarness.RECEIVER_STATUS, query);
            fail("cross-process long-message delivery did not reach final authenticated ACK; "
                    + "messageId=" + messageId
                    + ", bitmap=" + senderStatus.getString("ackBitmap")
                    + ", targetAcked=" + senderStatus.getBoolean("targetAcked")
                    + ", receiverInbox=" + receiverDiagnostic.getBoolean("inboxPresent")
                    + ", partialFragments=" + receiverDiagnostic.getInt("partialFragmentCount")
                    + ", receiverListeningFlag="
                    + receiverDiagnostic.getBoolean("receiverListeningFlag")
                    + ", receiverSocketCurrent="
                    + receiverDiagnostic.getBoolean("receiverSocketCurrent")
                    + ", receiverDispatchContextCurrent="
                    + receiverDiagnostic.getBoolean("receiverDispatchContextCurrent")
                    + ", receiverPathVersionCurrent="
                    + receiverDiagnostic.getBoolean("receiverPathVersionCurrent")
                    + ", receiverResourceOwnerActive="
                    + receiverDiagnostic.getBoolean("receiverResourceOwnerActive")
                    + ", receiverRuntimeListenerCount="
                    + receiverDiagnostic.getInt("receiverRuntimeListenerCount")
                    + ", receiverRegistryListenerCount="
                    + receiverDiagnostic.getInt("receiverRegistryListenerCount")
                    + ", receiverSocketFingerprint="
                    + receiverDiagnostic.getString("receiverSocketFingerprint")
                    + ", receiverExpectedFingerprint="
                    + receiverDiagnostic.getString("receiverExpectedFingerprint")
                    + ", receiverListenerThreadAlive="
                    + receiverDiagnostic.getBoolean("receiverListenerThreadAlive")
                    + ", receiverListenerThreadName="
                    + receiverDiagnostic.getString("receiverListenerThreadName")
                    + ", receiverDeviceId=" + receiverDiagnostic.getString("receiverDeviceId")
                    + ", receiverActualDeviceId=" + receiverDiagnostic.getString("receiverActualDeviceId")
                    + ", receiverListenerThreadState="
                    + receiverDiagnostic.getString("receiverListenerThreadState")
                    + ", receiverListenerThreadStack="
                    + receiverDiagnostic.getString("receiverListenerThreadStack")
                    + ", receiverRecentLogs=" + receiverDiagnostic.getString("receiverRecentLogs")
                    + ", senderDeviceId=" + senderStatus.getString("senderDeviceId")
                    + ", senderActualDeviceId=" + senderStatus.getString("senderActualDeviceId")
                    + ", senderRecentLogs=" + senderStatus.getString("senderRecentLogs")
                    + ", usableWifiLanPath=" + senderStatus.getBoolean("usableWifiLanPath")
                    + ", sessionSocketCurrent=" + senderStatus.getBoolean("sessionSocketCurrent")
                    + ", sessionDispatchContextCurrent="
                    + senderStatus.getBoolean("sessionDispatchContextCurrent")
                    + ", sessionPathVersionCurrent="
                    + senderStatus.getBoolean("sessionPathVersionCurrent")
                    + ", sessionResourceOwnerActive="
                    + senderStatus.getBoolean("sessionResourceOwnerActive")
                    + ", dispatchGateAllowsNoop="
                    + senderStatus.getBoolean("dispatchGateAllowsNoop")
                    + ", sessionRouteBindingCurrent="
                    + senderStatus.getBoolean("sessionRouteBindingCurrent")
                    + ", runtimeListenerCount=" + senderStatus.getInt("runtimeListenerCount")
                    + ", registryListenerCount=" + senderStatus.getInt("registryListenerCount")
                    + ", activeFragmentAdvanceCount="
                    + senderStatus.getInt("activeFragmentAdvanceCount")
                    + ", pendingFragmentAdvanceCount="
                    + senderStatus.getInt("pendingFragmentAdvanceCount")
                    + ", targetCount=" + senderStatus.getInt("targetCount")
                    + ", targets=" + senderStatus.getString("targets")
                    + ", targetStatus=" + senderStatus.getString("targetStatus")
                    + ", targetAttemptCount=" + senderStatus.getInt("targetAttemptCount")
                    + ", lastAttemptEndpoint=" + senderStatus.getString("lastAttemptEndpoint")
                    + ", lastSentEndpoint=" + senderStatus.getString("lastSentEndpoint")
                    + ", lastTargetError=" + senderStatus.getString("lastTargetError")
                    + ", targetFragmentCount=" + senderStatus.getInt("targetFragmentCount")
                    + ", durableAckBitmap=" + senderStatus.getString("durableAckBitmap")
                    + ", dispatchRouteCount=" + senderStatus.getInt("dispatchRouteCount")
                    + ", dispatchRoutes=" + senderStatus.getString("dispatchRoutes")
                    + ", ackReceiverRunning=" + senderStatus.getBoolean("ackReceiverRunning")
                    + ", ackReceiverFailure=" + senderStatus.getString("ackReceiverFailure"));
        }

        assertEquals("all nine fragment ACKs must be durable in sender Outbox",
                "111111111", senderStatus.getString("ackBitmap"));
        assertTrue("the final authenticated chat.ack must settle the target",
                senderStatus.getBoolean("targetAcked"));

        Bundle receiverStatus = request(receiver,
                E4CrossProcessSessionHarness.RECEIVER_STATUS, query);
        assertTrue(receiverStatus.getString("error", ""), receiverStatus.getBoolean("ok"));
        assertTrue("receiver must commit the complete message to its own SQLite Inbox",
                receiverStatus.getBoolean("inboxPresent"));
        assertEquals("receiver Inbox body must match the original UTF-8 payload",
                body, receiverStatus.getString("inboxBody"));
        assertEquals("partial fragment rows must be cleaned after durable Inbox commit",
                0, receiverStatus.getInt("partialFragmentCount"));
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }

    private static BoundService bind(Context context, Class<?> serviceClass) throws Exception {
        Intent intent = new Intent(context, serviceClass);
        ConnectionState state = new ConnectionState();
        ServiceConnection connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                state.onConnected(binder);
            }
            @Override public void onServiceDisconnected(ComponentName name) {
                state.onDisconnected();
            }
        };
        assertTrue("Debug test Service must bind", context.bindService(intent, connection,
                Context.BIND_AUTO_CREATE));
        assertTrue("Debug test Service did not connect",
                state.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return new BoundService(connection, state);
    }

    private static Bundle request(Messenger target, int what, Bundle data) throws Exception {
        CountDownLatch replyLatch = new CountDownLatch(1);
        final Bundle[] response = new Bundle[1];
        Messenger reply = new Messenger(new android.os.Handler(
                InstrumentationRegistry.getInstrumentation().getTargetContext().getMainLooper()) {
            @Override public void handleMessage(Message message) {
                response[0] = message.getData();
                replyLatch.countDown();
            }
        });
        Message message = Message.obtain(null, what);
        message.replyTo = reply;
        if (data != null) message.setData(data);
        target.send(message);
        assertTrue("Debug Service probe did not respond", replyLatch.await(TIMEOUT_SECONDS,
                TimeUnit.SECONDS));
        return response[0];
    }

    private static final class ConnectionState {
        final CountDownLatch connected = new CountDownLatch(1);
        final CountDownLatch disconnected = new CountDownLatch(1);
        final CountDownLatch reconnected = new CountDownLatch(1);
        volatile Messenger messenger;
        private int connectionCount;

        synchronized void onConnected(IBinder binder) {
            messenger = new Messenger(binder);
            connectionCount++;
            if (connectionCount == 1) connected.countDown();
            else reconnected.countDown();
        }

        void onDisconnected() {
            messenger = null;
            disconnected.countDown();
        }
    }

    private static final class BoundService {
        final ServiceConnection connection;
        final ConnectionState state;
        BoundService(ServiceConnection connection, ConnectionState state) {
            this.connection = connection;
            this.state = state;
        }
        Messenger currentMessenger() { return state.messenger; }
        boolean awaitDisconnected(long timeout, TimeUnit unit) throws InterruptedException {
            return state.disconnected.await(timeout, unit);
        }
        boolean awaitReconnected(long timeout, TimeUnit unit) throws InterruptedException {
            return state.reconnected.await(timeout, unit);
        }
    }
}
