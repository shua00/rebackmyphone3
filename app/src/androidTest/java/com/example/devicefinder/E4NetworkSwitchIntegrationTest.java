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
 * AVD-N1: change the real guest Wi-Fi network while a production TrackingService
 * owns its primary UDP Listener, then verify callback-published network/path state
 * and Listener ownership recover on the new Wi-Fi Network.
 */
@RunWith(AndroidJUnit4.class)
public final class E4NetworkSwitchIntegrationTest {
    private static final String TAG = "E4NetworkSwitch";
    private static final long REQUEST_TIMEOUT_SECONDS = 20L;

    @Test
    public void wifiLossAndRecoveryAdvanceProductionNetworkAndPathLifecycle() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Bundle args = InstrumentationRegistry.getArguments();
        String peerIp = args.getString("e4PeerIp", "");
        Assume.assumeTrue(
                "AVD-N1 is invoked only by the dual-AVD workflow with e4PeerIp",
                !peerIp.isEmpty());

        Bound bound = bind(context, E4RemoteProcessService.class);
        boolean receiverConfigured = false;
        try {
            Bundle initial = awaitStatus(bound.messenger, "initial Wi-Fi",
                    45L, status -> "WIFI".equals(status.getString("snapshotTransport"))
                            && status.getBoolean("snapshotComplete")
                            && status.getBoolean("networkCallbacksRegistered")
                            && status.getLong("pathRevision", -1L) > 0L
                            && !status.getString("wifiLanFingerprint", "").isEmpty());
            String ownIp = initial.getString("snapshotLocalIp", "");
            assertFalse("initial Wi-Fi must expose its own LinkProperties IPv4", ownIp.isEmpty());
            assertEquals("AVD Wi-Fi interface must be wlan0", "wlan0",
                    initial.getString("snapshotInterfaceName"));

            Bundle configure = new Bundle();
            configure.putString("e4PeerIp", peerIp);
            Bundle configured = request(bound.messenger,
                    E4CrossProcessSessionHarness.CONFIGURE_RECEIVER, configure);
            assertTrue(configured.getString("error", ""), configured.getBoolean("ok"));
            assertEquals("receiver Listener must bind to the observed Wi-Fi address",
                    ownIp, configured.getString("localAddress"));
            assertEquals("production primary UDP Listener must bind port 8888",
                    8888, configured.getInt("listenerPort"));
            receiverConfigured = true;

            Bundle baseline = awaitStatus(bound.messenger, "primary Listener ready",
                    30L, status -> "WIFI".equals(status.getString("snapshotTransport"))
                            && status.getBoolean("activeListenerPresent")
                            && status.getBoolean("activeListenerSocketOpen")
                            && status.getBoolean("activeListenerPathCurrent")
                            && status.getBoolean("activeListenerOwnerActive")
                            && !status.getBoolean("activeListenerStopRequested")
                            && status.getBoolean("multicastLockHeld")
                            && status.getBoolean("multicastLockOwnedByActiveListener"));
            long baselineNetworkGeneration = baseline.getLong("publishedNetworkGeneration");
            long baselinePathRevision = baseline.getLong("pathRevision");
            String baselineListenerFingerprint =
                    baseline.getString("activeListenerPathFingerprint", "");
            long baselineListenerPathGeneration =
                    baseline.getLong("activeListenerPathGeneration", -1L);
            assertTrue("initial listener PathVersion must be observable",
                    !baselineListenerFingerprint.isEmpty() && baselineListenerPathGeneration >= 0L);
            assertTrue("current primary Listener must own its MulticastLock",
                    baseline.getBoolean("multicastLockHeld")
                            && baseline.getBoolean("multicastLockOwnedByActiveListener"));

            String disableOutput = executeShellCommand("svc wifi disable");
            Log.i(TAG, "WIFI_DISABLE commandOutput=" + disableOutput);
            Bundle offline = awaitStatus(bound.messenger, "Wi-Fi loss callback",
                    45L, status -> "OFFLINE".equals(status.getString("snapshotTransport"))
                            && status.getBoolean("snapshotComplete")
                            && "NO_WIFI".equals(status.getString("wifiLanFingerprint"))
                            && status.getLong("publishedNetworkGeneration") > baselineNetworkGeneration
                            && status.getLong("pathRevision") > baselinePathRevision
                            && !status.getBoolean("multicastLockHeld")
                            && !status.getBoolean("multicastLockOwnedByActiveListener"));
            assertEquals("disabling the only enabled guest transport must publish OFFLINE",
                    "OFFLINE", offline.getString("snapshotTransport"));
            assertTrue("Wi-Fi loss must advance the Service Network Generation",
                    offline.getLong("publishedNetworkGeneration") > baselineNetworkGeneration);
            assertTrue("Wi-Fi loss must reconcile the complete LAN Path Set",
                    offline.getLong("pathRevision") > baselinePathRevision);
            assertFalse("retired primary Listener must release MulticastLock",
                    offline.getBoolean("multicastLockHeld"));
            assertFalse("retired Listener must no longer own the MulticastLock",
                    offline.getBoolean("multicastLockOwnedByActiveListener"));
            String offlineListenerFingerprint =
                    offline.getString("activeListenerPathFingerprint", "");
            if (baselineListenerFingerprint.equals(offlineListenerFingerprint)
                    && offline.getBoolean("activeListenerPresent")) {
                assertFalse("the old Wi-Fi Listener PathVersion must be retired",
                        offline.getBoolean("activeListenerPathCurrent"));
            }
            Log.i(TAG, "WIFI_LOST networkGeneration="
                    + offline.getLong("publishedNetworkGeneration")
                    + " pathRevision=" + offline.getLong("pathRevision")
                    + " wifiFingerprint=" + offline.getString("wifiLanFingerprint")
                    + " paths=" + offline.getString("pathSummary")
                    + " listenerPresent=" + offline.getBoolean("activeListenerPresent")
                    + " listenerPathCurrent=" + offline.getBoolean("activeListenerPathCurrent"));

            String enableOutput = executeShellCommand("svc wifi enable");
            Log.i(TAG, "WIFI_ENABLE commandOutput=" + enableOutput);
            Bundle restored = awaitStatus(bound.messenger, "Wi-Fi recovery callback and Listener rebind",
                    60L, status -> "WIFI".equals(status.getString("snapshotTransport"))
                            && status.getBoolean("snapshotComplete")
                            && !status.getString("snapshotLocalIp", "").isEmpty()
                            && "wlan0".equals(status.getString("snapshotInterfaceName"))
                            && !"NO_WIFI".equals(status.getString("wifiLanFingerprint"))
                            && status.getLong("publishedNetworkGeneration")
                                    > offline.getLong("publishedNetworkGeneration")
                            && status.getLong("pathRevision") > offline.getLong("pathRevision")
                            && status.getBoolean("activeListenerPresent")
                            && status.getBoolean("activeListenerSocketOpen")
                            && status.getBoolean("activeListenerPathCurrent")
                            && status.getBoolean("activeListenerOwnerActive")
                            && !status.getBoolean("activeListenerStopRequested")
                            && status.getBoolean("multicastLockHeld")
                            && status.getBoolean("multicastLockOwnedByActiveListener"));
            assertEquals("restored Wi-Fi must use the expected guest interface",
                    "wlan0", restored.getString("snapshotInterfaceName"));
            assertTrue("Wi-Fi recovery must publish a later Network Generation",
                    restored.getLong("publishedNetworkGeneration")
                            > offline.getLong("publishedNetworkGeneration"));
            assertTrue("Wi-Fi recovery must publish a later Path Lifecycle revision",
                    restored.getLong("pathRevision") > offline.getLong("pathRevision"));
            assertTrue("recovered primary Listener must own a live socket and current PathVersion",
                    restored.getBoolean("activeListenerSocketOpen")
                            && restored.getBoolean("activeListenerPathCurrent")
                            && restored.getBoolean("activeListenerOwnerActive"));
            assertTrue("replacement Listener must reacquire its exact MulticastLock",
                    restored.getBoolean("multicastLockHeld")
                            && restored.getBoolean("multicastLockOwnedByActiveListener"));
            String restoredListenerFingerprint =
                    restored.getString("activeListenerPathFingerprint", "");
            long restoredListenerPathGeneration =
                    restored.getLong("activeListenerPathGeneration", -1L);
            if (baselineListenerFingerprint.equals(restoredListenerFingerprint)) {
                assertTrue("recreated same Path Identity must receive a newer Path Generation",
                        restoredListenerPathGeneration > baselineListenerPathGeneration);
            } else {
                assertNotEquals("a replacement Network must not retain the old Listener fingerprint",
                        baselineListenerFingerprint, restoredListenerFingerprint);
            }
            Log.i(TAG, "WIFI_RESTORED networkGeneration="
                    + restored.getLong("publishedNetworkGeneration")
                    + " pathRevision=" + restored.getLong("pathRevision")
                    + " localIp=" + restored.getString("snapshotLocalIp")
                    + " wifiFingerprint=" + restored.getString("wifiLanFingerprint")
                    + " paths=" + restored.getString("pathSummary")
                    + " listenerPath=" + restoredListenerFingerprint
                    + " listenerPathGeneration=" + restoredListenerPathGeneration
                    + " leaseId=" + restored.getLong("activeListenerResourceLeaseId"));
        } finally {
            // Keep the shared AVD usable even if an assertion fails mid-transition.
            try { executeShellCommand("svc wifi enable"); } catch (Exception ignored) { }
            if (receiverConfigured) {
                try { request(bound.messenger, E4CrossProcessSessionHarness.STOP_SESSION, null); }
                catch (Exception ignored) { }
            }
            context.unbindService(bound.connection);
            context.stopService(new Intent(context, E4RemoteProcessService.class));
        }
    }

    /**
     * AVD-N2: repeated real Wi-Fi Network transitions generate bursts of
     * onAvailable/onCapabilitiesChanged/onLinkPropertiesChanged/onLost callbacks.
     * Verify stable epochs do not keep reconciling or leak Listener instances/leases.
     */
    @Test
    public void wifiCallbackBurstsKeepListenerStateBounded() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Bundle args = InstrumentationRegistry.getArguments();
        String peerIp = args.getString("e4PeerIp", "");
        Assume.assumeTrue(
                "AVD-N2 is invoked only by the dual-AVD workflow with e4PeerIp",
                !peerIp.isEmpty());

        Bound bound = bind(context, E4RemoteProcessService.class);
        boolean receiverConfigured = false;
        try {
            Bundle initial = awaitStatus(bound.messenger, "N2 initial Wi-Fi",
                    45L, status -> "WIFI".equals(status.getString("snapshotTransport"))
                            && status.getBoolean("networkCallbacksRegistered")
                            && status.getBoolean("snapshotComplete"));
            String ownIp = initial.getString("snapshotLocalIp", "");
            assertFalse("N2 requires an initial Wi-Fi IPv4 address", ownIp.isEmpty());

            Bundle configure = new Bundle();
            configure.putString("e4PeerIp", peerIp);
            Bundle configured = request(bound.messenger,
                    E4CrossProcessSessionHarness.CONFIGURE_RECEIVER, configure);
            assertTrue(configured.getString("error", ""), configured.getBoolean("ok"));
            assertEquals(8888, configured.getInt("listenerPort"));
            receiverConfigured = true;

            Bundle baseline = awaitStatus(bound.messenger, "N2 baseline Listener",
                    30L, status -> "WIFI".equals(status.getString("snapshotTransport"))
                            && status.getBoolean("activeListenerPresent")
                            && status.getBoolean("activeListenerSocketOpen")
                            && status.getBoolean("activeListenerPathCurrent")
                            && status.getBoolean("activeListenerOwnerActive")
                            && !status.getBoolean("activeListenerStopRequested")
                            && status.getInt("listenerInstanceCount") == 1
                            && status.getInt("listenerLeaseCount") == 1
                            && status.getInt("listenerPlanCount") == 1
                            && status.getBoolean("multicastLockHeld")
                            && status.getBoolean("multicastLockOwnedByActiveListener"));
            long previousNetworkGeneration =
                    baseline.getLong("publishedNetworkGeneration");
            long previousPathRevision = baseline.getLong("pathRevision");
            long previousLeaseId = baseline.getLong("activeListenerResourceLeaseId");
            assertTrue("baseline must expose an active resource lease", previousLeaseId > 0L);

            for (int cycle = 1; cycle <= 3; cycle++) {
                final long cycleBaselineNetworkGeneration = previousNetworkGeneration;
                final long cycleBaselinePathRevision = previousPathRevision;
                String disabled = executeShellCommand("svc wifi disable");
                Log.i(TAG, "N2_CYCLE_" + cycle + " WIFI_DISABLE " + disabled);
                Bundle offline = awaitStatus(bound.messenger, "N2 Wi-Fi loss cycle " + cycle,
                        45L, status -> "OFFLINE".equals(status.getString("snapshotTransport"))
                                && status.getBoolean("snapshotComplete")
                                && "NO_WIFI".equals(status.getString("wifiLanFingerprint"))
                                && status.getLong("publishedNetworkGeneration")
                                        > cycleBaselineNetworkGeneration
                                && status.getLong("pathRevision") >= cycleBaselinePathRevision);
                // LanPathLifecycle revisions change when the complete path snapshot fingerprint
                // changes. Wi-Fi capability loss can leave the same LanNetworkPath candidate
                // in the snapshot while retiring its Listener Lease; assert resource retirement.
                assertFalse("the retired Wi-Fi listener path must not remain current",
                        offline.getBoolean("activeListenerPathCurrent"));
                assertFalse("offline state must not retain an active Listener",
                        offline.getBoolean("activeListenerPresent"));
                assertFalse("offline state must not retain the Listener socket",
                        offline.getBoolean("activeListenerSocketOpen"));
                assertFalse("offline state must not retain the Listener ResourceOwner",
                        offline.getBoolean("activeListenerOwnerActive"));
                assertEquals("offline state must retire all Listener instances",
                        0, offline.getInt("listenerInstanceCount"));
                assertEquals("offline state must retire all Listener leases",
                        0, offline.getInt("listenerLeaseCount"));
                assertFalse("offline state must release the Listener MulticastLock",
                        offline.getBoolean("multicastLockHeld"));

                String enabled = executeShellCommand("svc wifi enable");
                Log.i(TAG, "N2_CYCLE_" + cycle + " WIFI_ENABLE " + enabled);
                Bundle restored = awaitStatus(bound.messenger, "N2 Wi-Fi recovery cycle " + cycle,
                        60L, status -> "WIFI".equals(status.getString("snapshotTransport"))
                                && status.getBoolean("snapshotComplete")
                                && "wlan0".equals(status.getString("snapshotInterfaceName"))
                                && !"NO_WIFI".equals(status.getString("wifiLanFingerprint"))
                                && status.getLong("publishedNetworkGeneration")
                                        > offline.getLong("publishedNetworkGeneration")
                                && status.getLong("pathRevision") >= offline.getLong("pathRevision")
                                && status.getBoolean("activeListenerPresent")
                                && status.getBoolean("activeListenerSocketOpen")
                                && status.getBoolean("activeListenerPathCurrent")
                                && status.getBoolean("activeListenerOwnerActive")
                                && !status.getBoolean("activeListenerStopRequested")
                                && status.getInt("listenerInstanceCount") == 1
                                && status.getInt("listenerLeaseCount") == 1
                                && status.getInt("listenerPlanCount") == 1
                                && status.getBoolean("multicastLockHeld")
                                && status.getBoolean("multicastLockOwnedByActiveListener"));
                String kernelRoute = awaitKernelPeerRoute(peerIp, 30L);

                // Allow late duplicate framework notifications and maintenance work to drain.
                Thread.sleep(5_000L);
                Bundle settled = request(bound.messenger,
                        E4CrossProcessSessionHarness.NETWORK_STATUS, null);
                assertTrue(settled.getString("error", ""), settled.getBoolean("ok"));
                assertEquals("stable callback burst must not keep advancing Network Generation",
                        restored.getLong("publishedNetworkGeneration"),
                        settled.getLong("publishedNetworkGeneration"));
                assertEquals("stable callback burst must not keep reconciling the Path Set",
                        restored.getLong("pathRevision"), settled.getLong("pathRevision"));
                assertEquals("one Wi-Fi path should own one listener plan",
                        1, settled.getInt("listenerPlanCount"));
                assertEquals("one active path must not accumulate Listener instances",
                        1, settled.getInt("listenerInstanceCount"));
                assertEquals("one active path must not accumulate Resource Leases",
                        1, settled.getInt("listenerLeaseCount"));
                assertTrue("callback tracking must remain bounded",
                        settled.getInt("trackedNetworkCount") <= 8);
                assertTrue("the current Listener must retain a live socket, PathVersion and exact MulticastLock",
                        settled.getBoolean("activeListenerSocketOpen")
                                && settled.getBoolean("activeListenerPathCurrent")
                                && settled.getBoolean("activeListenerOwnerActive")
                                && settled.getBoolean("multicastLockHeld")
                                && settled.getBoolean("multicastLockOwnedByActiveListener"));
                assertEquals("the settled Listener lease must not change after duplicate callbacks",
                        restored.getLong("activeListenerResourceLeaseId"),
                        settled.getLong("activeListenerResourceLeaseId"));
                assertEquals("the settled Listener path must not churn after duplicate callbacks",
                        restored.getString("activeListenerPathFingerprint"),
                        settled.getString("activeListenerPathFingerprint"));
                assertTrue("each real Wi-Fi replacement must allocate a newer Listener lease",
                        settled.getLong("activeListenerResourceLeaseId") > previousLeaseId);
                Log.i(TAG, "N2_CYCLE_" + cycle
                        + " networkGeneration=" + settled.getLong("publishedNetworkGeneration")
                        + " pathRevision=" + settled.getLong("pathRevision")
                        + " listenerInstances=" + settled.getInt("listenerInstanceCount")
                        + " listenerLeases=" + settled.getInt("listenerLeaseCount")
                        + " trackedNetworks=" + settled.getInt("trackedNetworkCount")
                        + " leaseId=" + settled.getLong("activeListenerResourceLeaseId")
                        + " kernelRoute=" + kernelRoute.replace('\n', ';'));

                previousNetworkGeneration = settled.getLong("publishedNetworkGeneration");
                previousPathRevision = settled.getLong("pathRevision");
                previousLeaseId = settled.getLong("activeListenerResourceLeaseId");
            }
        } finally {
            try { executeShellCommand("svc wifi enable"); } catch (Exception ignored) { }
            if (receiverConfigured) {
                try { request(bound.messenger, E4CrossProcessSessionHarness.STOP_SESSION, null); }
                catch (Exception ignored) { }
            }
            context.unbindService(bound.connection);
            context.stopService(new Intent(context, E4RemoteProcessService.class));
        }
    }

    private static String awaitKernelPeerRoute(String peerIp, long timeoutSeconds)
            throws Exception {
        String[] octets = peerIp.split("\\.");
        assertEquals("AVD peer IPv4 must have four octets", 4, octets.length);
        String peerSubnet = octets[0] + "." + octets[1] + "." + octets[2] + ".0/24";
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        String lastRoutes = "";
        while (System.nanoTime() < deadline) {
            lastRoutes = executeShellCommand("ip route show table wlan0");
            if (lastRoutes.contains(peerSubnet + " dev wlan0")) return lastRoutes.trim();
            Thread.sleep(250L);
        }
        throw new AssertionError("Wi-Fi Network did not install kernel peer route "
                + peerSubnet + " in table wlan0; last routes=" + lastRoutes);
    }

    private interface StatusCondition {
        boolean matches(Bundle status);
    }

    private static Bundle awaitStatus(Messenger messenger, String stage,
            long timeoutSeconds, StatusCondition condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        Bundle last = null;
        while (System.nanoTime() < deadline) {
            last = request(messenger, E4CrossProcessSessionHarness.NETWORK_STATUS, null);
            assertTrue("NETWORK_STATUS failed at " + stage + ": " + last.getString("error", ""),
                    last.getBoolean("ok"));
            if (condition.matches(last)) return last;
            Thread.sleep(250L);
        }
        throw new AssertionError("Timed out at " + stage + "; last status=" + describe(last));
    }

    private static String describe(Bundle status) {
        if (status == null) return "null";
        return "transport=" + status.getString("snapshotTransport")
                + " complete=" + status.getBoolean("snapshotComplete")
                + " ip=" + status.getString("snapshotLocalIp")
                + " callbacks=" + status.getBoolean("networkCallbacksRegistered")
                + " networkGeneration=" + status.getLong("publishedNetworkGeneration")
                + " pathRevision=" + status.getLong("pathRevision")
                + " wifiFingerprint=" + status.getString("wifiLanFingerprint")
                + " paths=" + status.getString("pathSummary")
                + " listenerPresent=" + status.getBoolean("activeListenerPresent")
                + " listenerOpen=" + status.getBoolean("activeListenerSocketOpen")
                + " listenerPathCurrent=" + status.getBoolean("activeListenerPathCurrent")
                + " listenerOwnerActive=" + status.getBoolean("activeListenerOwnerActive")
                + " listenerPath=" + status.getString("activeListenerPathFingerprint")
                + " listenerPathGeneration=" + status.getLong("activeListenerPathGeneration");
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
        assertTrue("Debug TrackingService role must bind",
                context.bindService(intent, connection, Context.BIND_AUTO_CREATE));
        assertTrue("Debug TrackingService role did not connect",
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
        assertTrue("Debug TrackingService request timed out",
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
