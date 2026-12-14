package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Characterizes the real TrackingService callback-to-maintenance path.
 * The snapshot seams replace only Android's external network facts; callback routing,
 * per-key coalescing, the maintenance executor and refresh call sites remain production code.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceCrossCallbackReconciliationTest {

    public static class TestTrackingService extends TrackingService {
        final AtomicInteger pathSetCaptures = new AtomicInteger();
        volatile long networkGeneration = 10L;

        @Override
        JSONObject buildNetworkSnapshotForNetworkRefresh() {
            JSONObject snapshot = new JSONObject();
            try {
                snapshot.put("snapshot_complete", 1);
                snapshot.put("network_generation", networkGeneration);
                snapshot.put("transport", "VPN");
                snapshot.put("local_ip", "10.8.0.2");
                snapshot.put("subnet_prefix", "10.8.0.0/24");
            } catch (JSONException impossible) {
                throw new AssertionError(impossible);
            }
            return snapshot;
        }

        @Override
        LanTransferPathSet captureLanPathSetForRefresh(ConnectivityManager cm) throws IOException {
            pathSetCaptures.incrementAndGet();
            return LanTransferPathSet.select(Collections.<LanNetworkPath>emptyList(),
                    Collections.<LanNetworkPath>emptyList(),
                    Collections.<String>emptySet());
        }
    }

    private static Object field(Object target, String name) throws Exception {
        Field value = TrackingService.class.getDeclaredField(name);
        value.setAccessible(true);
        return value.get(target);
    }

    @Test
    public void snapshotImplementationMethodsRemainPrivateBehindPackageTestSeams() throws Exception {
        assertTrue(java.lang.reflect.Modifier.isPrivate(
                TrackingService.class.getDeclaredMethod(
                        "currentLanTransferPathSet", ConnectivityManager.class).getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isPrivate(
                TrackingService.class.getDeclaredMethod("buildNetworkSnapshot").getModifiers()));
        int captureModifiers = TestTrackingService.class.getDeclaredMethod(
                "captureLanPathSetForRefresh", ConnectivityManager.class).getModifiers();
        assertTrue(!java.lang.reflect.Modifier.isPrivate(captureModifiers)
                && !java.lang.reflect.Modifier.isPublic(captureModifiers));
    }

    @Test
    public void defaultNetworkGenerationAndWifiMembershipCallbacksCanEnumerateLanPathSetTwice()
            throws Exception {
        ServiceController<TestTrackingService> controller =
                Robolectric.buildService(TestTrackingService.class).create();
        TestTrackingService service = controller.get();
        try {
            Method register = TrackingService.class.getDeclaredMethod("registerNetworkCallback");
            register.setAccessible(true);
            register.invoke(service);

            ConnectivityManager.NetworkCallback defaultCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "networkCallback");
            ConnectivityManager.NetworkCallback wifiCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "wifiLanNetworkCallback");
            ExecutorService maintenance = (ExecutorService) field(service, "maintenanceExecutor");
            assertNotNull(defaultCallback);
            assertNotNull(wifiCallback);
            assertNotNull(maintenance);

            // Registration establishes generation 10. A VPN/default-network transition to
            // generation 11 requests an additional Wi-Fi Path Set refresh from peer-route work.
            service.networkGeneration = 11L;
            service.pathSetCaptures.set(0);

            CountDownLatch blockerEntered = new CountDownLatch(1);
            CountDownLatch releaseBlocker = new CountDownLatch(1);
            CountDownLatch firstDrain = new CountDownLatch(1);
            CountDownLatch finalDrain = new CountDownLatch(1);
            Method execute = TrackingService.class.getDeclaredMethod(
                    "executeMaintenance", String.class, Runnable.class);
            execute.setAccessible(true);

            execute.invoke(service, "c3-test-blocker", (Runnable) () -> {
                blockerEntered.countDown();
                try {
                    if (!releaseBlocker.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("test did not release maintenance blocker");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(interrupted);
                }
            });
            assertTrue(blockerEntered.await(5, TimeUnit.SECONDS));

            Network wifiNetwork = ShadowNetwork.newInstance(3401);
            // Wi-Fi membership callback queues the first full Path Set refresh.
            wifiCallback.onAvailable(wifiNetwork);
            // The default-network callback queues peer-route work. Its changed generation
            // then independently requests another Wi-Fi refresh after the first key drains.
            defaultCallback.onCapabilitiesChanged(wifiNetwork, new NetworkCapabilities());

            releaseBlocker.countDown();
            maintenance.execute(firstDrain::countDown);
            assertTrue("first callback-triggered maintenance wave must drain",
                    firstDrain.await(5, TimeUnit.SECONDS));
            // peer-route work may enqueue its Wi-Fi refresh behind the first barrier.
            maintenance.execute(finalDrain::countDown);
            assertTrue("follow-up Path Set refresh must drain before assertions",
                    finalDrain.await(5, TimeUnit.SECONDS));

            assertEquals("the current independent keys allow two sequential full Path Set captures",
                    2, service.pathSetCaptures.get());
        } finally {
            controller.destroy();
        }
    }
}
