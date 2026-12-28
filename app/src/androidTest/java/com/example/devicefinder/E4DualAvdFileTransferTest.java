package com.example.devicefinder;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.ConnectivityManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/**
 * E4 Gate 2: independent dual-AVD File Transfer discovery, authenticated pairing,
 * production TCP payload delivery, durable chunk recovery after receiver process death,
 * Transfer-owned resource teardown, and Chat operation while File Transfer is OFF.
 */
@RunWith(AndroidJUnit4.class)
public final class E4DualAvdFileTransferTest {
    private static final String TAG = "E4Gate2";
    private static final long REQUEST_TIMEOUT_SECONDS = 60L;
    private static final long TRANSFER_TIMEOUT_SECONDS = 240L;

    @Test public void fileTransferDiscoveryPairingTcpRestartAndChatIsolationAcrossIndependentAvds()
            throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("e4Role", "");
        String nonce = args.getString("e4Nonce", "");
        String ownIp = args.getString("e4OwnIp", "");
        String peerIp = args.getString("e4PeerIp", "");
        String transferId = args.getString("e4TransferId", "");
        Assume.assumeTrue("Run only from the dedicated dual-AVD Gate 2 workflow",
                "sender".equals(role) || "receiver".equals(role));
        assertFalse("e4Nonce required", nonce.isEmpty());
        assertFalse("e4OwnIp required", ownIp.isEmpty());
        assertFalse("e4PeerIp required", peerIp.isEmpty());
        assertFalse("e4TransferId required", transferId.isEmpty());

        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertAndroidNetworkSnapshot(context, ownIp);
        Class<?> serviceClass = "sender".equals(role)
                ? E4ForegroundSenderProcessService.class : E4RemoteProcessService.class;
        Bound bound = bind(context, serviceClass);
        try {
            Bundle enabled = request(bound.messenger, E4FileTransferProbeHarness.ENABLE, null);
            assertTrue(enabled.getString("error", ""), enabled.getBoolean("ok"));
            assertTrue("File Transfer feature must be ON for Gate 2", enabled.getBoolean("featureEnabled"));
            assertNotEquals("Gate 2 role must run in its independent service process",
                    android.os.Process.myPid(), enabled.getInt("pid"));
            assertTrue("Pairing Control Host must be owned by the production Service",
                    enabled.getInt("pairingHostCount") > 0);
            assertTrue("Independent File Transfer Discovery must be running",
                    enabled.getInt("discoveryCount") > 0);
            Log.i(TAG, "ROLE_READY role=" + role + " nonce=" + nonce
                    + " pid=" + enabled.getInt("pid")
                    + " ownIp=" + ownIp + " peerIp=" + peerIp
                    + " pairingHosts=" + enabled.getInt("pairingHostCount")
                    + " discoveries=" + enabled.getInt("discoveryCount"));

            if ("sender".equals(role)) {
                runSender(bound.messenger, peerIp, ownIp, nonce, transferId, enabled.getInt("pid"));
            } else {
                bound = runReceiver(context, bound, peerIp, ownIp, nonce, transferId);
            }
            Log.i(TAG, "ROLE_DONE role=" + role + " nonce=" + nonce);
        } finally {
            if ("sender".equals(role)) {
                try {
                    Bundle cleanup = request(bound.messenger,
                            E4FileTransferProbeHarness.CANCEL_SENDER_SERVICE, null);
                    if (cleanup.getBoolean("senderQueuePending") || cleanup.getBoolean("senderServiceRunning"))
                        waitForSenderServiceStopped(bound.messenger, transferId, 30L);
                } catch (Exception ignored) { }
            }
            try { request(bound.messenger, E4CrossProcessSessionHarness.STOP_SESSION, null); }
            catch (Exception ignored) { }
            try { context.unbindService(bound.connection); } catch (Exception ignored) { }
            context.stopService(new Intent(context, serviceClass));
        }
    }

    private static void runSender(Messenger sender, String peerIp, String ownIp,
            String nonce, String transferId, int senderRolePid)
            throws Exception {
        Bundle candidate = waitForCandidate(sender, 45L, true);
        assertTrue("File Transfer candidate must expose a pairing endpoint",
                candidate.getInt("candidatePairingPort") > 0);
        Bundle started = request(sender, E4FileTransferProbeHarness.PAIR_START, null);
        assertTrue(started.getString("error", ""), started.getBoolean("ok"));
        assertTrue("production Pairing Initiator must be created", started.getBoolean("pairingFound"));
        assertEquals("initiator", started.getString("pairingRole"));
        assertFalse("initiator SAS must be present", started.getString("pairingSas", "").isEmpty());

        Bundle confirmed = request(sender, E4FileTransferProbeHarness.PAIR_CONFIRM, null);
        assertTrue(confirmed.getString("error", ""), confirmed.getBoolean("ok"));
        assertTrue("initiator must persist its local SAS confirmation",
                confirmed.getBoolean("paired")
                        || "WAITING_REMOTE_CONFIRMATION".equals(confirmed.getString("pairingState"))
                        || "READY_TO_COMMIT".equals(confirmed.getString("pairingState"))
                        || "PAIRED".equals(confirmed.getString("pairingState")));

        Bundle paired = waitForPaired(sender, 45L);
        assertTrue("sender must commit the authenticated peer secret", paired.getBoolean("paired"));
        Bundle refreshed = request(sender, E4FileTransferProbeHarness.REFRESH, null);
        assertTrue(refreshed.getString("error", ""), refreshed.getBoolean("ok"));
        assertTrue("sender production TCP listener must be active after pairing",
                refreshed.getBoolean("tcpListenerRunning"));
        assertEquals(LanTransferTcpListener.DEFAULT_PORT, refreshed.getInt("tcpListenerPort"));

        Bundle fileEndpoint = waitForCandidate(sender, 30L, false);
        assertEquals("discovery must advertise the production file TCP listener",
                LanTransferTcpListener.DEFAULT_PORT, fileEndpoint.getInt("candidateFilePort"));

        Bundle start = new Bundle();
        start.putString("transferId", transferId);
        Bundle startedTransfer = request(sender, E4FileTransferProbeHarness.START_SENDER_SERVICE, start);
        assertTrue(startedTransfer.getString("error", ""), startedTransfer.getBoolean("ok"));
        assertEquals(256, startedTransfer.getInt("expectedChunks"));
        assertEquals("Gate 2 must use the production SenderService default chunk size",
                LanTransferStore.DEFAULT_CHUNK_SIZE, startedTransfer.getInt("chunkSizeBytes"));
        assertEquals("256 production-sized chunks must retain the prior restart/ACK coverage",
                64L * 1024L * 1024L, startedTransfer.getLong("sourceSize"));
        assertTrue("sender must capture a current common LAN Path Set",
                startedTransfer.getInt("initialPathCount") > 0);
        assertTrue("production enqueue must persist the single active job before returning",
                startedTransfer.getBoolean("queuePersisted"));
        assertTrue("production queue must reject a second simultaneous job",
                startedTransfer.getBoolean("duplicateQueueRejected"));
        Log.i(TAG, "SENDER_CONTEXT_PARITY " + startedTransfer.getString("contextParity"));
        Log.i(TAG, "FOREGROUND_SENDER_ENQUEUED id=" + transferId
                + " bytes=" + startedTransfer.getLong("sourceSize")
                + " chunks=" + startedTransfer.getInt("expectedChunks")
                + " sha256=" + startedTransfer.getString("sourceSha256")
                + " queuePersisted=" + startedTransfer.getBoolean("queuePersisted"));

        assertTrue("sender source must be inside the production outbox",
                startedTransfer.getString("sourcePath").contains("/lan-transfer-outbox/"));
        Bundle serviceActive = waitForSenderServiceActive(sender, transferId, senderRolePid, 90L);
        assertTrue(serviceActive.getBoolean("sourceExists"));
        assertEquals(startedTransfer.getLong("sourceSize"), serviceActive.getLong("sourceLength"));
        assertEquals(LanTransferStore.DEFAULT_CHUNK_SIZE, serviceActive.getInt("chunkSizeBytes"));
        assertTrue("production SenderService must be a foreground service while the job is active",
                serviceActive.getBoolean("senderServiceForeground"));
        Bundle completed = waitForTransferState(sender, transferId, "completed",
                TRANSFER_TIMEOUT_SECONDS);
        assertEquals("sender durable ledger must mark the outgoing task completed",
                "completed", completed.getString("transferState"));
        assertEquals(256, completed.getInt("totalChunks"));
        Bundle serviceStopped = waitForSenderServiceStopped(sender, transferId, 30L);
        assertFalse("terminal completion must clear the persisted active queue item",
                serviceStopped.getBoolean("senderQueuePending"));
        assertFalse("production foreground SenderService must stop after terminal completion",
                serviceStopped.getBoolean("senderServiceRunning"));
        Log.i(TAG, "FOREGROUND_SENDER_COMPLETED id=" + transferId
                + " queueCleared=" + !serviceStopped.getBoolean("senderQueuePending")
                + " serviceStopped=" + !serviceStopped.getBoolean("senderServiceRunning"));

        Bundle disabled = request(sender, E4FileTransferProbeHarness.FEATURE_OFF, null);
        assertTrue(disabled.getString("error", ""), disabled.getBoolean("ok"));
        assertFalse("feature OFF must persist", disabled.getBoolean("featureEnabled"));
        assertTrue("sender must release every Transfer-owned resource",
                disabled.getBoolean("allTransferResourcesReleased"));
        assertTrue(disabled.getInt("tcpBefore") > 0);
        assertTrue(disabled.getInt("pairingBefore") > 0);
        assertTrue(disabled.getInt("discoveryBefore") > 0);
        assertEquals(0, disabled.getInt("tcpAfter"));
        assertEquals(0, disabled.getInt("pairingAfter"));
        assertEquals(0, disabled.getInt("discoveryAfter"));
        assertEquals(0, disabled.getInt("initiatorsAfter"));
        Log.i(TAG, "TRANSFER_OFF_RELEASED role=sender tcp=" + disabled.getInt("tcpBefore")
                + " pairing=" + disabled.getInt("pairingBefore")
                + " discovery=" + disabled.getInt("discoveryBefore"));

        configureChat(sender, "sender", peerIp, ownIp);
        // Chat is configured only after File Transfer has been disabled.
        Thread.sleep(2500L);
        String messageId = "e4-gate2-chat-" + nonce;
        String body = "E4 Gate 2: Chat remains independent while File Transfer is OFF. " + nonce;
        Bundle send = new Bundle();
        send.putString("messageId", messageId);
        send.putString("body", body);
        Bundle admitted = request(sender, E4CrossProcessSessionHarness.SEND_LONG_MESSAGE, send);
        assertTrue(admitted.getString("error", ""), admitted.getBoolean("ok"));
        Bundle acked = waitForChatAck(sender, messageId, 60L);
        assertTrue("Chat final ACK must succeed with File Transfer disabled",
                acked.getBoolean("allTargetsAcked"));
        Log.i(TAG, "CHAT_INDEPENDENT_AFTER_TRANSFER_OFF messageId=" + messageId);
    }

    private static Bound runReceiver(Context context, Bound receiver, String peerIp,
            String ownIp, String nonce, String transferId) throws Exception {
        Messenger active = receiver.messenger;
        Bundle pairing = waitForPairingRequest(active, 45L);
        assertEquals("responder", pairing.getString("pairingRole"));
        assertFalse("responder must receive an independent pairing SAS",
                pairing.getString("pairingSas", "").isEmpty());
        Bundle confirmed = request(active, E4FileTransferProbeHarness.PAIR_CONFIRM, null);
        assertTrue(confirmed.getString("error", ""), confirmed.getBoolean("ok"));
        Bundle paired = waitForPaired(active, 45L);
        assertTrue("receiver must commit the authenticated peer secret", paired.getBoolean("paired"));

        Bundle refreshed = request(active, E4FileTransferProbeHarness.REFRESH, null);
        assertTrue(refreshed.getString("error", ""), refreshed.getBoolean("ok"));
        assertTrue("receiver production TCP listener must be active after pairing",
                refreshed.getBoolean("tcpListenerRunning"));
        assertEquals(LanTransferTcpListener.DEFAULT_PORT, refreshed.getInt("tcpListenerPort"));
        request(active, E4FileTransferProbeHarness.ANNOUNCE, null);

        Bundle offered = waitForTransferState(active, transferId, "offered", 90L);
        assertTrue("incoming Offer must be persisted before user acceptance",
                offered.getBoolean("transferExists"));
        assertEquals("offered", offered.getString("transferState"));
        Bundle accept = new Bundle();
        accept.putString("transferId", transferId);
        Bundle accepted = request(active, E4FileTransferProbeHarness.ACCEPT, accept);
        assertTrue(accepted.getString("error", ""), accepted.getBoolean("ok"));

        Bundle partial = waitForPartialChunks(active, transferId, 8, 90L);
        assertEquals("transferring", partial.getString("transferState"));
        int oldPid = partial.getInt("pid");
        String oldEpoch = partial.getString("serviceEpoch", "");
        String databasePath = partial.getString("transferDatabasePath", "");
        assertFalse(databasePath.isEmpty());
        Log.i(TAG, "RECEIVER_PARTIAL_CHUNKS id=" + transferId
                + " count=" + partial.getInt("durableChunkCount")
                + " pid=" + oldPid + " epoch=" + oldEpoch);

        Bundle kill = request(active, E4CrossProcessSessionHarness.KILL_PROCESS, null);
        assertTrue(kill.getBoolean("killScheduled"));
        assertEquals(oldPid, kill.getInt("scheduledPid"));
        context.unbindService(receiver.connection);
        awaitProcessGone(context, oldPid);

        Bound restarted = bind(context, E4RemoteProcessService.class);
        active = restarted.messenger;
        Bundle refreshAfterRestart = request(active, E4FileTransferProbeHarness.REFRESH, null);
        assertTrue(refreshAfterRestart.getString("error", ""), refreshAfterRestart.getBoolean("ok"));
        Bundle restored = request(active, E4FileTransferProbeHarness.STATUS, transferId(transferId));
        assertTrue(restored.getString("error", ""), restored.getBoolean("ok"));
        assertTrue("receiver process must be recreated", restored.getInt("pid") != oldPid);
        assertNotEquals("Service Epoch must change after receiver process restart",
                oldEpoch, restored.getString("serviceEpoch", ""));
        assertEquals("receiver must reopen the same durable transfer database",
                databasePath, restored.getString("transferDatabasePath", ""));
        assertTrue("durable partial chunks must survive receiver process death",
                restored.getInt("durableChunkCount") >= 8);
        Log.i(TAG, "RECEIVER_RESTART_RESTORED id=" + transferId
                + " oldPid=" + oldPid + " newPid=" + restored.getInt("pid")
                + " chunks=" + restored.getInt("durableChunkCount"));

        Bundle completed = waitForTransferState(active, transferId, "completed",
                TRANSFER_TIMEOUT_SECONDS);
        assertEquals("all expected chunks must be durably acknowledged",
                completed.getInt("totalChunks"), completed.getInt("durableChunkCount"));
        assertTrue("receiver must atomically publish the whole-file verified payload",
                completed.getBoolean("publishedFileExists")
                        && completed.getBoolean("publishedFileHashMatches"));
        assertEquals(64L * 1024L * 1024L, completed.getLong("publishedFileSize"));
        Log.i(TAG, "RECEIVER_TRANSFER_COMPLETED id=" + transferId
                + " chunks=" + completed.getInt("durableChunkCount")
                + " sha256Verified=" + completed.getBoolean("publishedFileHashMatches"));

        Bundle disabled = request(active, E4FileTransferProbeHarness.FEATURE_OFF, null);
        assertTrue(disabled.getString("error", ""), disabled.getBoolean("ok"));
        assertFalse(disabled.getBoolean("featureEnabled"));
        assertTrue("receiver must release every Transfer-owned resource",
                disabled.getBoolean("allTransferResourcesReleased"));
        assertTrue(disabled.getInt("tcpBefore") > 0);
        assertTrue(disabled.getInt("pairingBefore") > 0);
        assertTrue(disabled.getInt("discoveryBefore") > 0);
        assertEquals(0, disabled.getInt("tcpAfter"));
        assertEquals(0, disabled.getInt("pairingAfter"));
        assertEquals(0, disabled.getInt("discoveryAfter"));
        assertEquals(0, disabled.getInt("initiatorsAfter"));
        configureChat(active, "receiver", peerIp, ownIp);

        String messageId = "e4-gate2-chat-" + nonce;
        Bundle query = new Bundle();
        query.putString("messageId", messageId);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        Bundle received = null;
        while (System.nanoTime() < deadline) {
            received = request(active, E4CrossProcessSessionHarness.RECEIVER_STATUS, query);
            assertTrue(received.getString("error", ""), received.getBoolean("ok"));
            if (received.getBoolean("inboxPresent")) break;
            Thread.sleep(100L);
        }
        assertNotNull(received);
        assertTrue("Chat message must arrive after File Transfer OFF", received.getBoolean("inboxPresent"));
        assertEquals("E4 Gate 2: Chat remains independent while File Transfer is OFF. " + nonce,
                received.getString("inboxBody"));
        Log.i(TAG, "CHAT_RECEIVED_AFTER_TRANSFER_OFF messageId=" + messageId);
        return restarted;
    }

    private static Bundle waitForCandidate(Messenger messenger, long seconds,
            boolean requirePairingOnly) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(messenger, E4FileTransferProbeHarness.ANNOUNCE, null);
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            if (last.getInt("candidateCount") > 0
                    && last.getInt("candidatePairingPort") > 0
                    && (requirePairingOnly || last.getInt("candidateFilePort") > 0)) return last;
            Thread.sleep(250L);
        }
        throw new AssertionError("Independent File Transfer discovery did not produce a usable candidate: "
                + (last == null ? "no response" : last));
    }

    private static Bundle waitForPairingRequest(Messenger receiver, long seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(receiver, E4FileTransferProbeHarness.PAIR_STATUS, null);
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            if (last.getBoolean("pairingFound")
                    && "responder".equals(last.getString("pairingRole"))) return last;
            Thread.sleep(100L);
        }
        throw new AssertionError("Production Pairing Control Host did not receive the initiator request");
    }

    private static Bundle waitForPaired(Messenger messenger, long seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(messenger, E4FileTransferProbeHarness.PAIR_STATUS, null);
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            if (last.getBoolean("paired")) return last;
            Thread.sleep(250L);
        }
        throw new AssertionError("Authenticated Pairing did not commit peer credentials: "
                + (last == null ? "no response" : last));
    }

    private static Bundle waitForSenderServiceActive(Messenger messenger, String id,
            int expectedPid, long seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(messenger, E4FileTransferProbeHarness.STATUS, transferId(id));
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            if (last.getBoolean("transferExists") && last.getBoolean("senderQueuePending")
                    && last.getBoolean("senderServiceRunning")) {
                assertEquals("SenderService must run in the same E4 sender process as its durable identity",
                        expectedPid, last.getInt("senderServicePid"));
                assertTrue("SenderService must be hosted in the E4 sender role process",
                        last.getString("senderServiceProcess", "").endsWith(":e4_sender_foreground"));
                return last;
            }
            if ("failed".equals(last.getString("transferState"))
                    || last.getString("senderServiceLogs", "").contains("Sender job failed:"))
                throw new AssertionError("Production foreground SenderService failed: " + last);
            Thread.sleep(100L);
        }
        Bundle diagnostics = request(messenger, E4FileTransferProbeHarness.DIAGNOSTICS, transferId(id));
        throw new AssertionError("Production foreground SenderService did not start its queued job: "
                + (last == null ? "no response" : last) + " diagnostics=" + diagnostics);
    }

    private static Bundle waitForSenderServiceStopped(Messenger messenger, String id,
            long seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(messenger, E4FileTransferProbeHarness.STATUS, transferId(id));
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            if (!last.getBoolean("senderQueuePending") && !last.getBoolean("senderServiceRunning"))
                return last;
            Thread.sleep(100L);
        }
        throw new AssertionError("Production SenderService did not clear/stop after completion: "
                + (last == null ? "no response" : last));
    }

    private static Bundle waitForTransferState(Messenger messenger, String id, String state,
            long seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle query = transferId(id);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(messenger, E4FileTransferProbeHarness.STATUS, query);
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            if (last.getBoolean("transferExists") && state.equals(last.getString("transferState"))) return last;
            if ("failed".equals(last.getString("transferState"))
                    || last.getString("senderServiceLogs", "").contains("Sender job failed:"))
                throw new AssertionError("Production foreground SenderService failed: " + last);
            Thread.sleep(100L);
        }
        Bundle diagnostics = request(messenger, E4FileTransferProbeHarness.DIAGNOSTICS, query);
        throw new AssertionError("Transfer did not reach state=" + state + ": "
                + (last == null ? "no response" : last) + " diagnostics=" + diagnostics);
    }

    private static Bundle waitForPartialChunks(Messenger messenger, String id, int minimum,
            long seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle query = transferId(id);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(messenger, E4FileTransferProbeHarness.STATUS, query);
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            int count = last.getInt("durableChunkCount");
            if (last.getBoolean("transferExists") && count >= minimum
                    && count < last.getInt("totalChunks")) {
                assertEquals("transferring", last.getString("transferState"));
                // The test sender throttles each chunk; scheduling variance may make
                // the observed durable window slightly larger than the threshold.
                return last;
            }
            Thread.sleep(25L);
        }
        throw new AssertionError("Receiver did not expose a partial durable chunk window: "
                + (last == null ? "no response" : last));
    }

    private static Bundle waitForChatAck(Messenger sender, String messageId, long seconds)
            throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        Bundle query = new Bundle();
        query.putString("messageId", messageId);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(sender, E4CrossProcessSessionHarness.SENDER_STATUS, query);
            assertTrue(last.getString("error", ""), last.getBoolean("ok"));
            if (last.getBoolean("allTargetsAcked")) return last;
            Thread.sleep(100L);
        }
        throw new AssertionError("Chat final ACK did not complete while File Transfer was OFF");
    }

    private static void configureChat(Messenger messenger, String role, String peerIp, String ownIp)
            throws Exception {
        Bundle configure = new Bundle();
        configure.putString("e4PeerIp", peerIp);
        configure.putBoolean("skipRouteBinding", false);
        int command = "sender".equals(role)
                ? E4CrossProcessSessionHarness.CONFIGURE_SENDER
                : E4CrossProcessSessionHarness.CONFIGURE_RECEIVER;
        Bundle ready = request(messenger, command, configure);
        assertTrue(ready.getString("error", ""), ready.getBoolean("ok"));
        assertEquals(ownIp, ready.getString("localAddress"));
    }

    private static Bundle transferId(String id) {
        Bundle data = new Bundle();
        data.putString("transferId", id);
        return data;
    }

    private static void assertAndroidNetworkSnapshot(Context context, String expectedIp)
            throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        NetworkSnapshotProvider.Snapshot snapshot = null;
        while (System.nanoTime() < deadline) {
            snapshot = NetworkSnapshotProvider.capture(context);
            if (snapshot.isComplete() && expectedIp.equals(snapshot.getLocalIp())) break;
            Thread.sleep(250L);
        }
        assertNotNull(snapshot);
        assertTrue("Android NetworkSnapshot must be complete", snapshot.isComplete());
        assertEquals("WIFI", snapshot.getTransport());
        assertEquals(expectedIp, snapshot.getLocalIp());
        assertEquals("wlan0", snapshot.getInterfaceName());
    }

    private static void awaitProcessGone(Context context, int oldPid) throws Exception {
        String processName = context.getPackageName() + ":e4_remote";
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < deadline) {
            String pids = executeShellCommand("pidof " + processName);
            boolean oldPidPresent = false;
            for (String value : pids.split("\\s+")) {
                if (String.valueOf(oldPid).equals(value.trim())) oldPidPresent = true;
            }
            if (!oldPidPresent) return;
            Thread.sleep(100L);
        }
        throw new AssertionError("receiver process did not exit after Gate 2 restart; pid=" + oldPid);
    }

    private static String executeShellCommand(String command) throws Exception {
        ParcelFileDescriptor descriptor = InstrumentationRegistry.getInstrumentation()
                .getUiAutomation().executeShellCommand(command);
        try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(descriptor);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int count;
            while ((count = input.read(buffer)) >= 0) output.write(buffer, 0, count);
            return output.toString("UTF-8").trim();
        }
    }

    private static Bound bind(Context context, Class<?> serviceClass) throws Exception {
        Intent intent = new Intent(context, serviceClass);
        CountDownLatch connected = new CountDownLatch(1);
        Messenger[] messenger = new Messenger[1];
        ServiceConnection connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                messenger[0] = new Messenger(binder);
                connected.countDown();
            }
            @Override public void onServiceDisconnected(ComponentName name) { messenger[0] = null; }
        };
        assertTrue("Debug role Service must bind",
                context.bindService(intent, connection, Context.BIND_AUTO_CREATE));
        assertTrue("Debug role Service did not connect",
                connected.await(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return new Bound(connection, messenger[0]);
    }

    private static Bundle request(Messenger target, int what, Bundle data) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Bundle[] response = new Bundle[1];
        Messenger reply = new Messenger(new Handler(
                InstrumentationRegistry.getInstrumentation().getTargetContext().getMainLooper()) {
            @Override public void handleMessage(Message message) {
                response[0] = message.getData();
                latch.countDown();
            }
        });
        Message message = Message.obtain(null, what);
        message.replyTo = reply;
        if (data != null) message.setData(data);
        target.send(message);
        assertTrue("Gate 2 Debug Service request timed out",
                latch.await(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return response[0];
    }

    private static final class Bound {
        final ServiceConnection connection;
        final Messenger messenger;
        Bound(ServiceConnection connection, Messenger messenger) {
            this.connection = connection;
            this.messenger = messenger;
        }
    }
}
