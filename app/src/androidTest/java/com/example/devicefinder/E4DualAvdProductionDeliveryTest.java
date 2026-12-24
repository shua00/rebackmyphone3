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
import java.io.FileReader;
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
            int command = "sender".equals(role)
                    ? E4CrossProcessSessionHarness.CONFIGURE_SENDER
                    : E4CrossProcessSessionHarness.CONFIGURE_RECEIVER;
            Bundle configured = request(bound.messenger, command, configure);
            assertTrue(configured.getString("error", ""), configured.getBoolean("ok"));
            assertEquals(ownIp, configured.getString("localAddress"));
            assertEquals("sender".equals(role) ? 8887 : 8888,
                    "sender".equals(role) ? configured.getInt("ackPort")
                            : configured.getInt("listenerPort"));
            assertRoleProcessIsolation(context, role, serviceClass, configured);
            Log.i(TAG, "ROLE_READY role=" + role + " nonce=" + nonce
                    + " pid=" + configured.getInt("pid")
                    + " ownIp=" + ownIp + " peerIp=" + peerIp
                    + " path=" + configured.getString("pathFingerprint"));

            if ("sender".equals(role)) {
                runSender(bound.messenger, nonce);
            } else {
                runReceiver(bound.messenger, nonce);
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
    }

    private static void runReceiver(Messenger receiver, String nonce) throws Exception {
        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(RECEIVER_DEADLINE_SECONDS);
        for (int index = 0; index < 2; index++) {
            String suffix = index == 0 ? "a" : "b";
            char fill = index == 0 ? 'E' : 'R';
            String messageId = "e4-gate1-" + nonce + "-" + suffix;
            String expectedBody = repeat(fill, 2700);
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
