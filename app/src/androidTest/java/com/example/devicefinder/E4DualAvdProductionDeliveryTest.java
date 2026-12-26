package com.example.devicefinder;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.FileReader;
import android.os.ParcelFileDescriptor;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/**
 * E4 Gate 1: one role per independently booted AVD. All payload, fragment, ACK,
 * Inbox and final-ACK work is delegated to the production TrackingService path.
 */
@RunWith(AndroidJUnit4.class)
public final class E4DualAvdProductionDeliveryTest {
    private static final String TAG = "E4Gate1";
    private static final long REQUEST_TIMEOUT_SECONDS = 60L;
    private static final long RECEIVER_DEADLINE_SECONDS = 240L;

    @Test public void productionLongMessageDeliveryAcrossIndependentAvds() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("e4Role", "");
        String nonce = args.getString("e4Nonce", "");
        String ownIp = args.getString("e4OwnIp", "");
        String peerIp = args.getString("e4PeerIp", "");
        Assume.assumeTrue("Run only from the dedicated dual-AVD Gate 1 workflow",
                "sender".equals(role) || "receiver".equals(role));
        assertFalse("e4Nonce required", nonce.isEmpty());
        assertFalse("e4OwnIp required", ownIp.isEmpty());
        assertFalse("e4PeerIp required", peerIp.isEmpty());

        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertAndroidDefaultNetworkSnapshot(context, ownIp);
        Class<?> serviceClass = "sender".equals(role)
                ? E4LocalProcessService.class : E4RemoteProcessService.class;
        Bound bound = bind(context, serviceClass);
        try {
            Bundle configure = new Bundle();
            configure.putString("e4PeerIp", peerIp);
            configure.putBoolean("skipRouteBinding", true);
            int command = "sender".equals(role)
                    ? E4CrossProcessSessionHarness.CONFIGURE_SENDER
                    : E4CrossProcessSessionHarness.CONFIGURE_RECEIVER;
            Bundle configured = request(bound.messenger, command, configure);
            assertTrue(configured.getString("error", ""), configured.getBoolean("ok"));
            assertEquals(ownIp, configured.getString("localAddress"));
            assertEquals("sender".equals(role) ? 8887 : 8888,
                    "sender".equals(role) ? configured.getInt("ackPort")
                            : configured.getInt("listenerPort"));
            if ("receiver".equals(role)) {
                assertTrue("ROLE_READY requires the exact primary Listener to own MulticastLock",
                        configured.getBoolean("receiverMulticastLockHeld")
                                && configured.getBoolean("receiverMulticastLockOwnedByActiveListener"));
            } else {
                assertFalse("sender ACK-only socket must not retain the primary Listener MulticastLock",
                        configured.getBoolean("senderMulticastLockHeld"));
            }
            Log.i(TAG, "MULTICAST_LOCK_ROLE_READY role=" + role
                    + " held=" + configured.getBoolean(role + "MulticastLockHeld")
                    + " exactOwner=" + configured.getBoolean(role + "MulticastLockOwnedByActiveListener"));
            assertRoleProcessIsolation(context, role, serviceClass, configured);
            assertEquals("N5 starts with no persisted peer rows", 0, configured.getInt("peerRowCount"));
            assertFalse("N5 starts without a preseeded verified route",
                    configured.getBoolean("routeBindingCurrent"));
            Log.i(TAG, "ROLE_READY role=" + role + " nonce=" + nonce
                    + " pid=" + configured.getInt("pid")
                    + " ownIp=" + ownIp + " peerIp=" + peerIp
                    + " path=" + configured.getString("pathFingerprint"));

            if ("sender".equals(role)) {
                runSender(bound.messenger, nonce);
            } else {
                bound = runReceiver(context, bound, peerIp, nonce);
            }
            Log.i(TAG, "ROLE_DONE role=" + role + " nonce=" + nonce);
        } finally {
            try { request(bound.messenger, E4CrossProcessSessionHarness.STOP_SESSION, null); }
            catch (Exception ignored) { }
            context.unbindService(bound.connection);
            context.stopService(new Intent(context, serviceClass));
        }
    }

    /**
     * Exercise the real AndroidNetworkReader adapter on both independently booted AVDs.
     * The shell topology probe alone cannot prove ConnectivityManager/LinkProperties agree.
     */
    private static void assertAndroidDefaultNetworkSnapshot(Context context, String expectedIp)
            throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        NetworkSnapshotProvider.Snapshot snapshot = null;
        while (System.nanoTime() < deadline) {
            snapshot = NetworkSnapshotProvider.capture(context);
            if (snapshot.isComplete() && expectedIp.equals(snapshot.getLocalIp())) break;
            Thread.sleep(250L);
        }
        assertNotNull("Android default-network snapshot must be captured", snapshot);
        assertTrue("AndroidNetworkReader must return a complete active-network observation: "
                + snapshot.getTransport() + "/" + snapshot.getInterfaceName()
                + "/" + snapshot.getLocalIp(), snapshot.isComplete());
        assertEquals("AVD Wi-Fi is the expected logical default transport",
                "WIFI", snapshot.getTransport());
        assertEquals("LinkProperties IPv4 must match the AVD's wlan0 address",
                expectedIp, snapshot.getLocalIp());
        assertEquals("LinkProperties must identify the actual AVD Wi-Fi interface",
                "wlan0", snapshot.getInterfaceName());
        Log.i(TAG, "ANDROID_NETWORK_SNAPSHOT transport=" + snapshot.getTransport()
                + " interface=" + snapshot.getInterfaceName()
                + " localIp=" + snapshot.getLocalIp()
                + " gateway=" + snapshot.getGatewayIp()
                + " validated=" + snapshot.isValidated());
    }

    private static void assertRoleProcessIsolation(Context context, String role,
            Class<?> serviceClass, Bundle configured) {
        String packageName = context.getPackageName();
        String expectedProcess = packageName
                + ("sender".equals(role) ? ":e4_local" : ":e4_remote");
        String databasePath = configured.getString("databasePath", "");
        assertFalse("Debug role must report its own SQLite database path", databasePath.isEmpty());
        assertTrue("Debug role database must use its isolated prefix: " + databasePath,
                databasePath.contains("sender".equals(role) ? "e4_local_" : "e4_remote_"));

        int servicePid = configured.getInt("pid");
        assertTrue("Debug TrackingService PID must be valid", servicePid > 0);
        assertNotEquals("Debug TrackingService must not run in instrumentation PID",
                android.os.Process.myPid(), servicePid);

        ActivityManager activityManager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        assertNotNull("ActivityManager is required for process ownership assertions", activityManager);
        List<ActivityManager.RunningAppProcessInfo> processes =
                activityManager.getRunningAppProcesses();
        assertNotNull("Running app process snapshot is required", processes);
        boolean expectedProcessFound = false;
        for (ActivityManager.RunningAppProcessInfo process : processes) {
            if (process.pid == servicePid) {
                assertEquals("Service PID must belong to its declared isolated process",
                        expectedProcess, process.processName);
                expectedProcessFound = true;
            }
            // The instrumentation runner may itself appear under the target package process name.
            // Listener ownership is asserted against RunningServiceInfo below, not inferred
            // from the mere presence of a process with this package name.
        }
        assertTrue("Expected isolated process was not visible: " + expectedProcess
                + " pid=" + servicePid, expectedProcessFound);

        List<ActivityManager.RunningServiceInfo> runningServices =
                activityManager.getRunningServices(100);
        assertNotNull("Running Service snapshot is required", runningServices);
        int roleServiceCount = 0;
        for (ActivityManager.RunningServiceInfo running : runningServices) {
            if (running.service == null
                    || !packageName.equals(running.service.getPackageName())) continue;
            if (serviceClass.getName().equals(running.service.getClassName())) {
                roleServiceCount++;
                assertEquals("E4 role Service must run in its declared process",
                        expectedProcess, running.process);
            }
            if ((packageName + ".TrackingService").equals(running.service.getClassName())) {
                assertNotEquals("Default TrackingService process must not own a duplicate Listener",
                        packageName, running.process);
            }
        }
        assertEquals("Exactly one E4 role Service must be running", 1, roleServiceCount);
        Log.i(TAG, "PROCESS_ISOLATION role=" + role + " pid=" + servicePid
                + " process=" + expectedProcess + " databasePath=" + databasePath
                + " roleServiceCount=" + roleServiceCount);
    }

    private static void runSender(Messenger sender, String nonce) throws Exception {
        runNaturalDiscovery(sender, nonce);
        for (int index = 0; index < 2; index++) {
            String suffix = index == 0 ? "a" : "b";
            char fill = index == 0 ? 'E' : 'R';
            String messageId = "e4-gate1-" + nonce + "-" + suffix;
            String body = repeat(fill, 2700);
            Bundle send = new Bundle();
            send.putString("messageId", messageId);
            send.putString("body", body);
            Bundle admitted = request(sender, E4CrossProcessSessionHarness.SEND_LONG_MESSAGE, send);
            assertTrue(admitted.getString("error", ""), admitted.getBoolean("ok"));
            assertEquals("2700 bytes must form nine protocol fragments", 9,
                    admitted.getInt("fragmentCount"));
            assertEquals("one frozen receiver only", 1, admitted.getInt("targetCount"));

            Bundle query = new Bundle();
            query.putString("messageId", messageId);
            Bundle status = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
            while (System.nanoTime() < deadline) {
                status = request(sender, E4CrossProcessSessionHarness.SENDER_STATUS, query);
                assertTrue(status.getString("error", ""), status.getBoolean("ok"));
                String ackFailure = status.getString("ackReceiverFailure", "");
                if (!ackFailure.isEmpty()) {
                    Log.e(TAG, "SENDER_ACK_INGRESS_FAILURE messageId=" + messageId
                            + " failure=" + ackFailure
                            + " socketCurrent=" + status.getBoolean("sessionSocketCurrent")
                            + " dispatchContextCurrent=" + status.getBoolean("sessionDispatchContextCurrent")
                            + " pathVersionCurrent=" + status.getBoolean("sessionPathVersionCurrent")
                            + " resourceOwnerActive=" + status.getBoolean("sessionResourceOwnerActive")
                            + " routeBindingCurrent=" + status.getBoolean("sessionRouteBindingCurrent")
                            + " ackReceiverRunning=" + status.getBoolean("ackReceiverRunning")
                            + " listenerCount=" + status.getInt("runtimeListenerCount")
                            + " senderLogs=" + status.getString("senderRecentLogs", ""));
                }
                assertEquals("ACK ingress must remain healthy; socketCurrent="
                                + status.getBoolean("sessionSocketCurrent")
                                + " dispatchContextCurrent=" + status.getBoolean("sessionDispatchContextCurrent")
                                + " pathVersionCurrent=" + status.getBoolean("sessionPathVersionCurrent")
                                + " resourceOwnerActive=" + status.getBoolean("sessionResourceOwnerActive")
                                + " routeBindingCurrent=" + status.getBoolean("sessionRouteBindingCurrent")
                                + " ackReceiverRunning=" + status.getBoolean("ackReceiverRunning")
                                + " senderLogs=" + status.getString("senderRecentLogs", ""),
                        "", ackFailure);
                if (status.getBoolean("allTargetsAcked")
                        && "111111111".equals(status.getString("ackBitmap"))) break;
                Thread.sleep(150L);
            }
            assertNotNull(status);
            assertEquals("all fragment ACK bits must be durable; targetStatus="
                            + status.getString("targetStatus")
                            + " attempts=" + status.getInt("targetAttemptCount")
                            + " lastAttempt=" + status.getString("lastAttemptEndpoint")
                            + " lastSent=" + status.getString("lastSentEndpoint")
                            + " targetError=" + status.getString("lastTargetError")
                            + " targetFragmentCount=" + status.getInt("targetFragmentCount")
                            + " durableAckBitmap=" + status.getString("durableAckBitmap", "")
                            + " dispatchRouteCount=" + status.getInt("dispatchRouteCount")
                            + " routes=" + status.getString("dispatchRoutes")
                            + " ackFailure=" + status.getString("ackReceiverFailure")
                            + " socketCurrent=" + status.getBoolean("sessionSocketCurrent")
                            + " pathCurrent=" + status.getBoolean("sessionPathVersionCurrent")
                            + " resourceOwnerActive=" + status.getBoolean("sessionResourceOwnerActive")
                            + " routeBindingCurrent=" + status.getBoolean("sessionRouteBindingCurrent")
                            + " serviceSocketPresent=" + status.getBoolean("senderServiceUdpSocketPresent")
                            + " serviceSocketBound=" + status.getBoolean("senderServiceUdpSocketBound")
                            + " serviceSocketClosed=" + status.getBoolean("senderServiceUdpSocketClosed")
                            + " serviceSocketLocal=" + status.getString("senderServiceUdpSocketLocal", "")
                            + " serviceBoundPath=" + status.getString("senderServiceUdpBoundPath", "")
                            + " serviceBoundNetwork=" + status.getString("senderServiceUdpBoundNetwork", "")
                            + " serviceWifiNetwork=" + status.getString("senderServiceUdpWifiNetwork", "")
                            + " defaultNetwork=" + status.getString("senderDefaultNetwork", "")
                            + " defaultCaps=" + status.getString("senderDefaultNetworkCapabilities", "")
                            + " defaultLinks=" + status.getString("senderDefaultNetworkLinkProperties", "")
                            + " allNetworks=" + status.getString("senderAllAndroidNetworks", "")
                            + " senderLogs=" + status.getString("senderRecentLogs", ""),
                    "111111111", status.getString("ackBitmap"));
            assertTrue("final authenticated chat.ack must settle the target",
                    status.getBoolean("targetAcked"));
            assertTrue("ACK socket lease must remain current", status.getBoolean("sessionSocketCurrent"));
            assertTrue("dispatch context must remain current",
                    status.getBoolean("sessionDispatchContextCurrent"));
            assertTrue("PathVersion must remain current",
                    status.getBoolean("sessionPathVersionCurrent"));
            assertTrue("registered route binding must remain current",
                    status.getBoolean("sessionRouteBindingCurrent"));
            assertEquals("sender must own exactly one current unicast Listener",
                    1, status.getInt("runtimeListenerCount"));
            assertEquals("sender Listener registry must contain exactly one current entry",
                    1, status.getInt("registryListenerCount"));
            assertTrue("sender ACK socket must exist and be bound",
                    status.getBoolean("senderServiceUdpSocketPresent")
                            && status.getBoolean("senderServiceUdpSocketBound"));
            assertFalse("sender ACK socket must remain open",
                    status.getBoolean("senderServiceUdpSocketClosed"));
            Log.i(TAG, "SENDER_MESSAGE_STORED messageId=" + messageId
                    + " bitmap=" + status.getString("ackBitmap")
                    + " targetStatus=" + status.getString("targetStatus")
                    + " endpoint=" + status.getString("lastSentEndpoint"));
        }
        runFragmentRestartRecovery(sender, nonce);
        runAckLeaseRevocationRace(sender, nonce);
    }

    /**
     * AVD-N5: no preseeded lan_peers row or RouteBinding. A real broadcast peer.hello
     * may establish a reusable route, but it must not add a message recipient. Only
     * the exact authenticated chat.ack, held until after peer.ack admission, may do so.
     */
    private static void runNaturalDiscovery(Messenger sender, String nonce) throws Exception {
        String messageId = "e4-gate1-" + nonce + "-natural-discovery";
        String body = "E4 N5 first broadcast without a preseeded peer";
        Bundle holdRequest = new Bundle();
        holdRequest.putString("messageId", messageId);
        Bundle held = request(sender, E4CrossProcessSessionHarness.BLOCK_ACK_WORKER, holdRequest);
        assertTrue("N5 ACK persistence executor must be held", held.getBoolean("ackWorkerBlocked"));

        Bundle send = new Bundle();
        send.putString("messageId", messageId);
        send.putString("body", body);
        Bundle dispatched = request(sender,
                E4CrossProcessSessionHarness.SEND_BROADCAST_DISCOVERY_MESSAGE, send);
        assertTrue(dispatched.getString("error", ""), dispatched.getBoolean("ok"));
        assertEquals("first broadcast must start with an empty recipient snapshot",
                0, dispatched.getInt("initialTargetCount"));
        assertTrue("first broadcast must open the bounded discovery window",
                dispatched.getBoolean("discoveryPending"));
        assertEquals("no peer may be preseeded at dispatch", 0,
                dispatched.getInt("initialPeerRowCount"));

        Bundle query = new Bundle();
        query.putString("messageId", messageId);
        Bundle beforeAckCommit = null;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < deadline) {
            beforeAckCommit = request(sender, E4CrossProcessSessionHarness.DISCOVERY_STATUS, query);
            assertTrue(beforeAckCommit.getString("error", ""), beforeAckCommit.getBoolean("ok"));
            assertTrue("broadcast dispatch must not fail: " + beforeAckCommit.getString("sendFailure", ""),
                    beforeAckCommit.getString("sendFailure", "").isEmpty());
            if (beforeAckCommit.getInt("ackIngressPacketsObserved") >= 1
                    && beforeAckCommit.getBoolean("routeBindingCurrent")
                    && beforeAckCommit.getInt("peerRowCount") >= 1
                    && beforeAckCommit.getBoolean("verifiedPeerCacheContains")) break;
            Thread.sleep(50L);
        }
        assertNotNull(beforeAckCommit);
        assertTrue("the receiver must send a real authenticated final chat.ack",
                beforeAckCommit.getInt("ackIngressPacketsObserved") >= 1);
        assertTrue("peer.ack must establish a current route before final chat.ack is persisted",
                beforeAckCommit.getBoolean("routeBindingCurrent"));
        assertTrue("peer.ack may persist peer presence/route",
                beforeAckCommit.getInt("peerRowCount") >= 1);
        assertTrue("verified route cache should be populated by peer.ack",
                beforeAckCommit.getBoolean("verifiedPeerCacheContains"));
        assertTrue("the message discovery window must still be open",
                beforeAckCommit.getBoolean("discoveryPending"));
        assertEquals("peer.ack alone must not expand the Outbox recipient set",
                0, beforeAckCommit.getInt("targetCount"));
        assertTrue("the exact chat.ack must remain queued while the worker is held",
                beforeAckCommit.getBoolean("ackWorkerBlocked"));

        request(sender, E4CrossProcessSessionHarness.RELEASE_ACK_WORKER, null);
        Bundle committed = null;
        long commitDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < commitDeadline) {
            committed = request(sender, E4CrossProcessSessionHarness.DISCOVERY_STATUS, query);
            if (committed.getInt("targetCount") == 1 && committed.getBoolean("allTargetsAcked")) break;
            Thread.sleep(50L);
        }
        assertNotNull(committed);
        assertEquals("only the authenticated chat.ack may create one message-scoped recipient",
                1, committed.getInt("targetCount"));
        assertEquals("newly admitted recipient must already be ACKed",
                "acked", committed.getString("targetStatus"));
        assertTrue("the broadcast message must reach terminal ACK state",
                committed.getBoolean("allTargetsAcked"));
        assertTrue("peer route remains independently verified after message ACK",
                committed.getBoolean("routeBindingCurrent"));
        assertTrue("at least one exact chat.ack ingress must be observed",
                committed.getInt("ackIngressPacketsObserved") >= 1);
        assertFalse("N5 ACK worker must be released", committed.getBoolean("ackWorkerBlocked"));
        Log.i(TAG, "N5_NATURAL_DISCOVERY messageId=" + messageId
                + " initialTargets=0 peerRowsBeforeAck=" + beforeAckCommit.getInt("peerRowCount")
                + " routeBeforeAckCommit=" + beforeAckCommit.getBoolean("routeBindingCurrent")
                + " targetsAfterChatAck=" + committed.getInt("targetCount")
                + " targetStatus=" + committed.getString("targetStatus")
                + " ackPackets=" + committed.getInt("ackIngressPacketsObserved"));
    }

    /**
     * AVD-N4: capture a real UDP final ACK under the current Wi-Fi Listener Lease,
     * hold its asynchronous persistence worker, revoke that Lease via a real Wi-Fi
     * loss callback, then release the worker. The exact captured ACK may persist,
     * but the retired Listener context must remain stale.
     */
    private static void runAckLeaseRevocationRace(Messenger sender, String nonce) throws Exception {
        String messageId = "e4-gate1-" + nonce + "-lease-revoke";
        String body = "E4 N4 ACK ingress captured before Wi-Fi Listener Lease revoke";
        boolean wifiDisabled = false;
        try {
            Bundle holdRequest = new Bundle();
            holdRequest.putString("messageId", messageId);
            Bundle held = request(sender, E4CrossProcessSessionHarness.BLOCK_ACK_WORKER, holdRequest);
            assertTrue("ACK persistence executor must be held before sending", held.getBoolean("ackWorkerBlocked"));

            Bundle send = new Bundle();
            send.putString("messageId", messageId);
            send.putString("body", body);
            Bundle admitted = request(sender, E4CrossProcessSessionHarness.SEND_LONG_MESSAGE, send);
            assertTrue(admitted.getString("error", ""), admitted.getBoolean("ok"));
            assertEquals("race fixture must use one non-fragmented message", 1,
                    admitted.getInt("fragmentCount"));

            Bundle query = new Bundle();
            query.putString("messageId", messageId);
            Bundle ingress = null;
            long ingressDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            while (System.nanoTime() < ingressDeadline) {
                ingress = request(sender, E4CrossProcessSessionHarness.ACK_RACE_STATUS, query);
                assertTrue(ingress.getString("error", ""), ingress.getBoolean("ok"));
                if (ingress.getInt("ackIngressPacketsObserved") >= 1) break;
                Thread.sleep(50L);
            }
            assertNotNull(ingress);
            assertTrue("the receiver's real UDP chat.ack must be captured before Lease revocation",
                    ingress.getInt("ackIngressPacketsObserved") >= 1);
            assertTrue("ACK persistence must still be queued behind the test blocker",
                    ingress.getBoolean("ackWorkerBlocked"));
            assertFalse("ACK must not be committed before the held worker is released",
                    ingress.getBoolean("targetAcked"));

            Bundle baseline = request(sender, E4CrossProcessSessionHarness.NETWORK_STATUS, null);
            assertEquals("N4 begins on Wi-Fi", "WIFI", baseline.getString("snapshotTransport"));
            long baselineGeneration = baseline.getLong("publishedNetworkGeneration");
            long baselineRevision = baseline.getLong("pathRevision");

            String disabled = executeShellCommand("svc wifi disable");
            wifiDisabled = true;
            Log.i(TAG, "N4_WIFI_DISABLE output=" + disabled);
            Bundle offline = null;
            long offlineDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
            while (System.nanoTime() < offlineDeadline) {
                offline = request(sender, E4CrossProcessSessionHarness.NETWORK_STATUS, null);
                if ("OFFLINE".equals(offline.getString("snapshotTransport"))
                        && "NO_WIFI".equals(offline.getString("wifiLanFingerprint", ""))
                        && offline.getLong("publishedNetworkGeneration") > baselineGeneration
                        && offline.getLong("pathRevision") > baselineRevision) break;
                Thread.sleep(100L);
            }
            assertNotNull(offline);
            assertEquals("Wi-Fi loss must publish OFFLINE before ACK persistence resumes",
                    "OFFLINE", offline.getString("snapshotTransport"));
            assertTrue("Network Generation must advance before ACK worker release",
                    offline.getLong("publishedNetworkGeneration") > baselineGeneration);
            assertTrue("Path Revision must advance before ACK worker release",
                    offline.getLong("pathRevision") > baselineRevision);

            request(sender, E4CrossProcessSessionHarness.RELEASE_ACK_WORKER, null);
            Bundle committed = null;
            long commitDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            while (System.nanoTime() < commitDeadline) {
                committed = request(sender, E4CrossProcessSessionHarness.ACK_RACE_STATUS, query);
                if (committed.getBoolean("allTargetsAcked")) break;
                Thread.sleep(50L);
            }
            assertNotNull(committed);
            assertTrue("the exact ACK receipt captured before revocation may commit its durable target",
                    committed.getBoolean("allTargetsAcked") && committed.getBoolean("targetAcked"));
            assertTrue("at least one real ACK ingress packet must be captured before Lease revocation",
                    committed.getInt("ackIngressPacketsObserved") >= 1);
            // The held ACK worker may let the bounded Outbox retry resend the message.
            // Duplicate final ACK ingress is valid and must remain idempotent.
            assertFalse("the retired ACK Listener socket must not become current again",
                    committed.getBoolean("sessionSocketCurrent"));
            assertFalse("the captured old Listener DispatchContext must remain stale",
                    committed.getBoolean("sessionDispatchContextCurrent"));
            assertFalse("the captured old PathVersion must remain stale",
                    committed.getBoolean("sessionPathVersionCurrent"));
            assertFalse("the revoked Listener ResourceOwner must remain inactive",
                    committed.getBoolean("sessionResourceOwnerActive"));
            assertFalse("ACK worker blocker must be released", committed.getBoolean("ackWorkerBlocked"));

            String enabled = executeShellCommand("svc wifi enable");
            wifiDisabled = false;
            Log.i(TAG, "N4_WIFI_ENABLE output=" + enabled);
            Bundle restored = null;
            long restoreDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
            while (System.nanoTime() < restoreDeadline) {
                restored = request(sender, E4CrossProcessSessionHarness.NETWORK_STATUS, null);
                if ("WIFI".equals(restored.getString("snapshotTransport"))
                        && restored.getLong("publishedNetworkGeneration")
                                > offline.getLong("publishedNetworkGeneration")
                        && restored.getLong("pathRevision") > offline.getLong("pathRevision")) break;
                Thread.sleep(100L);
            }
            assertNotNull(restored);
            assertEquals("Wi-Fi must recover after the ACK/Lease race", "WIFI",
                    restored.getString("snapshotTransport"));
            assertTrue("recovery must publish a newer Network Generation",
                    restored.getLong("publishedNetworkGeneration")
                            > offline.getLong("publishedNetworkGeneration"));
            Log.i(TAG, "N4_ACK_COMMITTED_AFTER_LEASE_REVOKE messageId=" + messageId
                    + " ackPackets=" + committed.getInt("ackIngressPacketsObserved")
                    + " networkGeneration=" + restored.getLong("publishedNetworkGeneration")
                    + " pathRevision=" + restored.getLong("pathRevision")
                    + " oldSocketCurrent=" + committed.getBoolean("sessionSocketCurrent")
                    + " oldPathCurrent=" + committed.getBoolean("sessionPathVersionCurrent"));
        } finally {
            try { request(sender, E4CrossProcessSessionHarness.RELEASE_ACK_WORKER, null); }
            catch (Exception ignored) { }
            if (wifiDisabled) {
                try { executeShellCommand("svc wifi enable"); } catch (Exception ignored) { }
            }
        }
    }

    /**
     * AVD-N6 sender: hold selective ACK persistence until the receiver has stored
     * the first eight fragments and restarted its Service process from the same DB.
     */
    private static void runFragmentRestartRecovery(Messenger sender, String nonce) throws Exception {
        String messageId = "e4-gate1-" + nonce + "-fragment-restart";
        String body = repeat('F', 2700);
        Bundle hold = new Bundle();
        hold.putString("messageId", messageId);
        Bundle held = request(sender, E4CrossProcessSessionHarness.BLOCK_ACK_WORKER, hold);
        assertTrue("N6 sender ACK executor must be held", held.getBoolean("ackWorkerBlocked"));

        Bundle send = new Bundle();
        send.putString("messageId", messageId);
        send.putString("body", body);
        Bundle admitted = request(sender, E4CrossProcessSessionHarness.SEND_LONG_MESSAGE, send);
        assertTrue(admitted.getString("error", ""), admitted.getBoolean("ok"));
        assertEquals("N6 2700-byte message must use nine fragments", 9,
                admitted.getInt("fragmentCount"));

        Bundle query = new Bundle();
        query.putString("messageId", messageId);
        Bundle ingress = null;
        long ingressDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
        while (System.nanoTime() < ingressDeadline) {
            ingress = request(sender, E4CrossProcessSessionHarness.ACK_RACE_STATUS, query);
            assertTrue(ingress.getString("error", ""), ingress.getBoolean("ok"));
            if (ingress.getInt("fragmentAckIngressPacketsObserved") >= 8) break;
            Thread.sleep(50L);
        }
        assertNotNull(ingress);
        assertTrue("all eight first-window fragment ACKs must be captured before worker release",
                ingress.getInt("fragmentAckIngressPacketsObserved") >= 8);
        assertTrue("fragment ACK persistence must still be blocked",
                ingress.getBoolean("ackWorkerBlocked"));

        // Give the receiver instrumentation time to kill and recreate only :e4_remote.
        Thread.sleep(5_000L);
        request(sender, E4CrossProcessSessionHarness.RELEASE_ACK_WORKER, null);

        Bundle status = null;
        long completionDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
        while (System.nanoTime() < completionDeadline) {
            status = request(sender, E4CrossProcessSessionHarness.SENDER_STATUS, query);
            assertTrue(status.getString("error", ""), status.getBoolean("ok"));
            if (status.getBoolean("allTargetsAcked")
                    && "111111111".equals(status.getString("ackBitmap"))) break;
            Thread.sleep(150L);
        }
        assertNotNull(status);
        assertTrue("receiver restart must not lose the durable first-window ACK progress",
                status.getBoolean("allTargetsAcked"));
        assertEquals("all nine fragment ACK bits must become durable after restart",
                "111111111", status.getString("ackBitmap"));
        assertTrue("final ACK must settle the target after Inbox reconstruction",
                status.getBoolean("targetAcked"));
        Log.i(TAG, "N6_FRAGMENT_RESTART_RECOVERY messageId=" + messageId
                + " ingressFragmentAcks=" + ingress.getInt("fragmentAckIngressPacketsObserved")
                + " finalBitmap=" + status.getString("ackBitmap")
                + " targetStatus=" + status.getString("targetStatus"));
    }

    private static Bound runReceiver(Context context, Bound initialBound,
            String peerIp, String nonce) throws Exception {
        Bound activeBound = initialBound;
        Messenger receiver = activeBound.messenger;
        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(RECEIVER_DEADLINE_SECONDS);
        for (int index = 0; index < 3; index++) {
            String suffix = index == 0 ? "natural-discovery" : index == 1 ? "a" : "b";
            char fill = index == 1 ? 'E' : 'R';
            String messageId = "e4-gate1-" + nonce + "-" + suffix;
            String expectedBody = index == 0
                    ? "E4 N5 first broadcast without a preseeded peer"
                    : repeat(fill, 2700);
            Bundle query = new Bundle();
            query.putString("messageId", messageId);
            Bundle status = null;
            while (System.nanoTime() < deadline) {
                status = request(receiver, E4CrossProcessSessionHarness.RECEIVER_STATUS, query);
                assertTrue(status.getString("error", ""), status.getBoolean("ok"));
                if (status.getBoolean("inboxPresent")) break;
                Thread.sleep(200L);
            }
            assertNotNull(status);
            String liveUdpSocketTables = status.getBoolean("inboxPresent") ? ""
                    : " liveUdpSockets={" + readUdpSocketRows("/proc/net/udp")
                    + " | " + readUdpSocketRows("/proc/net/udp6") + "}";
            assertTrue("receiver must commit the complete message to its own SQLite Inbox: "
                    + messageId
                    + " serviceSocketPresent=" + status.getBoolean("receiverServiceUdpSocketPresent")
                    + " serviceSocketBound=" + status.getBoolean("receiverServiceUdpSocketBound")
                    + " serviceSocketClosed=" + status.getBoolean("receiverServiceUdpSocketClosed")
                    + " serviceSocketLocal=" + status.getString("receiverServiceUdpSocketLocal", "")
                    + " partialFragmentCount=" + status.getInt("partialFragmentCount")
                    + " receiverListeningFlag=" + status.getBoolean("receiverListeningFlag")
                    + " receiverSocketCurrent=" + status.getBoolean("receiverSocketCurrent")
                    + " receiverDispatchContextCurrent=" + status.getBoolean("receiverDispatchContextCurrent")
                    + " receiverPathVersionCurrent=" + status.getBoolean("receiverPathVersionCurrent")
                    + " receiverResourceOwnerActive=" + status.getBoolean("receiverResourceOwnerActive")
                    + " receiverListenerThreadAlive=" + status.getBoolean("receiverListenerThreadAlive")
                    + " receiverListenerThreadState=" + status.getString("receiverListenerThreadState", "")
                    + " receiverListenerThreadStack=" + status.getString("receiverListenerThreadStack", "")
                    + " receiverRuntimeListenerCount=" + status.getInt("receiverRuntimeListenerCount")
                    + " receiverRegistryListenerCount=" + status.getInt("receiverRegistryListenerCount")
                    + " receiverScope=" + status.getString("receiverScope", "")
                    + " receiverDeviceId=" + status.getString("receiverDeviceId", "")
                    + " receiverActualDeviceId=" + status.getString("receiverActualDeviceId", "")
                    + " receiverSocketFingerprint=" + status.getString("receiverSocketFingerprint", "")
                    + " receiverExpectedFingerprint=" + status.getString("receiverExpectedFingerprint", "")
                    + " serviceBoundPath=" + status.getString("receiverServiceUdpBoundPath", "")
                    + " serviceBoundNetwork=" + status.getString("receiverServiceUdpBoundNetwork", "")
                    + " serviceWifiNetwork=" + status.getString("receiverServiceUdpWifiNetwork", "")
                    + " defaultNetwork=" + status.getString("receiverDefaultNetwork", "")
                    + " allNetworks=" + status.getString("receiverAllAndroidNetworks", "")
                    + liveUdpSocketTables
                    + " logs=" + status.getString("receiverRecentLogs"),
                    status.getBoolean("inboxPresent"));
            assertEquals("durable Inbox body must match exact sender payload",
                    expectedBody, status.getString("inboxBody"));
            assertEquals("fragment cache must be empty after Inbox commit",
                    0, status.getInt("partialFragmentCount"));
            assertTrue("production primary listener socket must remain current",
                    status.getBoolean("receiverSocketCurrent"));
            assertTrue("production listener dispatch context must remain current",
                    status.getBoolean("receiverDispatchContextCurrent"));
            assertTrue("production listener PathVersion must remain current",
                    status.getBoolean("receiverPathVersionCurrent"));
            assertTrue("production listener resource owner must remain active",
                    status.getBoolean("receiverResourceOwnerActive"));
            assertTrue("receiver primary listener flag must remain active",
                    status.getBoolean("receiverListeningFlag"));
            assertTrue("receiver primary listener thread must remain alive",
                    status.getBoolean("receiverListenerThreadAlive"));
            assertEquals("receiver must own exactly one current unicast Listener",
                    1, status.getInt("receiverRuntimeListenerCount"));
            assertEquals("receiver Listener registry must contain exactly one current entry",
                    1, status.getInt("receiverRegistryListenerCount"));
            assertTrue("receiver production UDP socket must exist and be bound",
                    status.getBoolean("receiverServiceUdpSocketPresent")
                            && status.getBoolean("receiverServiceUdpSocketBound"));
            assertFalse("receiver production UDP socket must remain open",
                    status.getBoolean("receiverServiceUdpSocketClosed"));
            Log.i(TAG, "RECEIVER_INBOX_COMMITTED messageId=" + messageId
                    + " bodyLength=" + expectedBody.length()
                    + " partialFragments=" + status.getInt("partialFragmentCount"));
        }
        String restartMessageId = "e4-gate1-" + nonce + "-fragment-restart";
        Bundle restartQuery = new Bundle();
        restartQuery.putString("messageId", restartMessageId);
        Bundle partial = null;
        long partialDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        while (System.nanoTime() < partialDeadline) {
            partial = request(activeBound.messenger, E4CrossProcessSessionHarness.RECEIVER_STATUS,
                    restartQuery);
            assertTrue(partial.getString("error", ""), partial.getBoolean("ok"));
            if (partial.getInt("partialFragmentCount") == 8) break;
            Thread.sleep(100L);
        }
        assertNotNull(partial);
        assertEquals("receiver must persist all eight first-window fragments before restart",
                8, partial.getInt("partialFragmentCount"));
        assertEquals("persisted fragment indices must be contiguous before process death",
                "0,1,2,3,4,5,6,7", partial.getString("partialFragmentIndexes"));
        int oldPid = partial.getInt("pid");
        String oldEpoch = partial.getString("serviceEpoch", "");
        String databasePath = partial.getString("databasePath", "");

        Bundle kill = request(activeBound.messenger, E4CrossProcessSessionHarness.KILL_PROCESS, null);
        assertTrue(kill.getBoolean("killScheduled"));
        assertEquals("the command must kill the dedicated receiver process",
                oldPid, kill.getInt("scheduledPid"));
        context.unbindService(activeBound.connection);
        awaitProcessGone(context, oldPid);

        activeBound = bind(context, E4RemoteProcessService.class);
        Bundle configure = new Bundle();
        configure.putString("e4PeerIp", peerIp);
        Bundle restarted = request(activeBound.messenger,
                E4CrossProcessSessionHarness.CONFIGURE_RECEIVER, configure);
        assertTrue(restarted.getString("error", ""), restarted.getBoolean("ok"));
        assertTrue("receiver Service process must be recreated",
                restarted.getInt("pid") != oldPid);
        assertNotEquals("new Service Epoch must be published after process restart",
                oldEpoch, restarted.getString("serviceEpoch", ""));
        assertEquals("the same durable SQLite database must be reopened",
                databasePath, restarted.getString("databasePath", ""));

        Bundle afterRestart = request(activeBound.messenger,
                E4CrossProcessSessionHarness.RECEIVER_STATUS, restartQuery);
        assertFalse("Inbox must not be committed before the ninth fragment arrives",
                afterRestart.getBoolean("inboxPresent"));
        assertEquals("eight partial fragments must survive the receiver process restart",
                8, afterRestart.getInt("partialFragmentCount"));
        assertEquals("all persisted fragment indices must survive process restart",
                "0,1,2,3,4,5,6,7", afterRestart.getString("partialFragmentIndexes"));
        Log.i(TAG, "N6_RECEIVER_RESTART_RESTORED oldPid=" + oldPid
                + " newPid=" + restarted.getInt("pid")
                + " oldEpoch=" + oldEpoch
                + " newEpoch=" + restarted.getString("serviceEpoch", "")
                + " partialFragments=" + afterRestart.getInt("partialFragmentCount")
                + " databasePath=" + databasePath);

        Bundle completed = null;
        long inboxDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(150);
        while (System.nanoTime() < inboxDeadline) {
            completed = request(activeBound.messenger,
                    E4CrossProcessSessionHarness.RECEIVER_STATUS, restartQuery);
            if (completed.getBoolean("inboxPresent")) break;
            Thread.sleep(150L);
        }
        assertNotNull(completed);
        assertTrue("restarted receiver must complete Inbox after final fragment retransmission",
                completed.getBoolean("inboxPresent"));
        assertEquals("reassembled Inbox body must match the original message",
                repeat('F', 2700), completed.getString("inboxBody"));
        assertEquals("partial fragment cache must be cleared only after Inbox commit",
                0, completed.getInt("partialFragmentCount"));
        Log.i(TAG, "N6_RECEIVER_INBOX_COMMITTED messageId=" + restartMessageId
                + " bodyLength=" + completed.getString("inboxBody").length()
                + " partialFragments=" + completed.getInt("partialFragmentCount")
                + " processPid=" + completed.getInt("pid"));

        String revokeMessageId = "e4-gate1-" + nonce + "-lease-revoke";
        Bundle revokeQuery = new Bundle();
        revokeQuery.putString("messageId", revokeMessageId);
        Bundle revokeInbox = null;
        long revokeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        while (System.nanoTime() < revokeDeadline) {
            revokeInbox = request(activeBound.messenger,
                    E4CrossProcessSessionHarness.RECEIVER_STATUS, revokeQuery);
            if (revokeInbox.getBoolean("inboxPresent")) break;
            Thread.sleep(150L);
        }
        assertNotNull(revokeInbox);
        assertTrue("N4 message must still reach the restarted receiver process",
                revokeInbox.getBoolean("inboxPresent"));
        assertEquals("N4 Inbox body must match the sender payload",
                "E4 N4 ACK ingress captured before Wi-Fi Listener Lease revoke",
                revokeInbox.getString("inboxBody"));
        assertEquals("N4 message must not leave partial fragments",
                0, revokeInbox.getInt("partialFragmentCount"));
        Log.i(TAG, "RECEIVER_INBOX_COMMITTED messageId=" + revokeMessageId
                + " bodyLength=" + revokeInbox.getString("inboxBody").length()
                + " partialFragments=" + revokeInbox.getInt("partialFragmentCount"));
        return activeBound;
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
        throw new AssertionError("receiver process did not exit after test kill; pid=" + oldPid);
    }

    /** Snapshot the live kernel UDP bind table before test teardown closes production sockets. */
    private static String readUdpSocketRows(String path) {
        StringBuilder result = new StringBuilder(path).append(":");
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                if (header) {
                    result.append(line);
                    header = false;
                } else if (line.matches(".*:[0-9A-Fa-f]{4} .*")
                        && line.matches(".*:22[Bb]8\\s+.*")) {
                    result.append(" || ").append(line.trim());
                }
            }
        } catch (Exception error) {
            result.append(" unavailable=").append(error.getClass().getSimpleName())
                    .append(":").append(error.getMessage());
        }
        return result.toString();
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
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
        final CountDownLatch connected = new CountDownLatch(1);
        final Messenger[] messenger = new Messenger[1];
        ServiceConnection connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                messenger[0] = new Messenger(binder);
                connected.countDown();
            }
            @Override public void onServiceDisconnected(ComponentName name) { messenger[0] = null; }
        };
        assertTrue("Debug role Service must bind", context.bindService(intent, connection,
                Context.BIND_AUTO_CREATE));
        assertTrue("Debug role Service did not connect",
                connected.await(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return new Bound(connection, messenger[0]);
    }

    private static Bundle request(Messenger target, int what, Bundle data) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        final Bundle[] response = new Bundle[1];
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
        assertTrue("Debug role Service request timed out",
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
