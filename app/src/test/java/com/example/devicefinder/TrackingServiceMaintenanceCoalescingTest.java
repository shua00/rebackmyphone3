package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Deterministic concurrency coverage for the production per-key maintenance coalescer. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceMaintenanceCoalescingTest {

    private static Object field(Object target, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    @Test
    public void defaultNetworkFingerprintDetectsRouteDnsAndVpnChangesWithoutOrderNoise() {
        java.util.List<String> addresses = java.util.Arrays.asList(
                "192.168.40.10/24", "2001:db8:40::10/64");
        java.util.List<String> routes = java.util.Arrays.asList(
                "0.0.0.0/0 via 192.168.40.1", "192.168.40.0/24");
        java.util.List<String> dns = java.util.Collections.singletonList("192.168.40.1");
        String first = NetworkSnapshotProvider.buildNetworkLinkFingerprint(
                "wlan0", addresses, routes, dns, "local", 1500, "");
        String sameDifferentOrder = NetworkSnapshotProvider.buildNetworkLinkFingerprint(
                "wlan0", java.util.Arrays.asList(addresses.get(1), addresses.get(0)),
                java.util.Arrays.asList(routes.get(1), routes.get(0)), dns, "local", 1500, "");
        assertEquals("identical LinkProperties in different enumeration order must have the same key",
                first, sameDifferentOrder);

        String routeChanged = NetworkSnapshotProvider.buildNetworkLinkFingerprint(
                "wlan0", addresses,
                java.util.Arrays.asList("0.0.0.0/0 via 192.168.40.254", routes.get(1)),
                dns, "local", 1500, "");
        assertFalse("a secondary/default route change must alter the default-network key",
                first.equals(routeChanged));

        String dnsChanged = NetworkSnapshotProvider.buildNetworkLinkFingerprint(
                "wlan0", addresses, routes, java.util.Arrays.asList("1.1.1.1"),
                "local", 1500, "");
        assertFalse("resolver changes must alter the default-network key",
                first.equals(dnsChanged));

        assertEquals("VPN must not be misclassified as direct Wi-Fi",
                "VPN", NetworkSnapshotProvider.transportForCapabilities(true, true, false, false));
        assertEquals("Wi-Fi remains the direct transport when no VPN is present",
                "WIFI", NetworkSnapshotProvider.transportForCapabilities(false, true, false, false));
    }

    @Test
    public void staleConcurrentNetworkSnapshotCannotPublishOverNewerCapture() {
        assertTrue(NetworkSnapshotProvider.shouldPublishNetworkSnapshot(12L, 12L, true));
        assertFalse("older capture must not overwrite a newer capture",
                NetworkSnapshotProvider.shouldPublishNetworkSnapshot(11L, 12L, true));
        assertFalse("incomplete latest capture must not publish",
                NetworkSnapshotProvider.shouldPublishNetworkSnapshot(12L, 12L, false));
    }

    @Test
    public void incompleteNetworkSnapshotCannotAuthorizeGenerationProcessing() throws Exception {
        org.json.JSONObject complete = new org.json.JSONObject();
        complete.put("snapshot_complete", 1);
        org.json.JSONObject incomplete = new org.json.JSONObject();
        incomplete.put("snapshot_complete", 0);
        org.json.JSONObject missing = new org.json.JSONObject();

        assertTrue(NetworkSnapshotProvider.isNetworkSnapshotComplete(complete));
        assertFalse(NetworkSnapshotProvider.isNetworkSnapshotComplete(incomplete));
        assertFalse(NetworkSnapshotProvider.isNetworkSnapshotComplete(missing));
        assertFalse(NetworkSnapshotProvider.isNetworkSnapshotComplete(null));
    }

    @Test
    public void networkRefreshOnlyTreatsANewEffectiveGenerationAsAChange() {
        assertFalse("first observation establishes a baseline, not a transition",
                NetworkSnapshotProvider.isNetworkRefreshGenerationChanged(-1L, 7L));
        assertTrue("first observation is still recognized for startup recovery",
                NetworkSnapshotProvider.isInitialNetworkRefreshGeneration(-1L, 7L));
        assertFalse(NetworkSnapshotProvider.isNetworkRefreshGenerationChanged(7L, 7L));
        assertTrue(NetworkSnapshotProvider.isNetworkRefreshGenerationChanged(7L, 8L));
        assertFalse(NetworkSnapshotProvider.isNetworkRefreshGenerationChanged(7L, -1L));
        assertFalse(NetworkSnapshotProvider.isInitialNetworkRefreshGeneration(7L, 8L));
        assertFalse(NetworkSnapshotProvider.isInitialNetworkRefreshGeneration(-1L, -1L));
    }

    @Test
    public void callbackBurstDuringRefreshProducesOnlyOneNecessaryRerun() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        CountDownLatch firstRunEntered = new CountDownLatch(1);
        CountDownLatch releaseFirstRun = new CountDownLatch(1);
        CountDownLatch rerunEntered = new CountDownLatch(1);
        CountDownLatch executorDrained = new CountDownLatch(1);
        AtomicInteger executions = new AtomicInteger();

        Method execute = TrackingService.class.getDeclaredMethod(
                "executeCoalescedMaintenance", String.class, Runnable.class);
        execute.setAccessible(true);
        ExecutorService maintenance = (ExecutorService) field(service, "maintenanceExecutor");
        assertNotNull(maintenance);

        Runnable refresh = () -> {
            int run = executions.incrementAndGet();
            if (run == 1) {
                firstRunEntered.countDown();
                try {
                    if (!releaseFirstRun.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("test did not release first refresh");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(interrupted);
                }
            } else if (run == 2) {
                rerunEntered.countDown();
            }
        };

        try {
            execute.invoke(service, "wifi-lan-refresh", refresh);
            assertTrue("first refresh must enter before the callback burst",
                    firstRunEntered.await(5, TimeUnit.SECONDS));

            // All callbacks arrive while the same refresh is running. They may request
            // one fresh-state rerun, but must not enqueue one task per callback.
            for (int i = 0; i < 1000; i++) {
                execute.invoke(service, "wifi-lan-refresh", refresh);
            }

            releaseFirstRun.countDown();
            assertTrue("one necessary rerun must execute after the in-flight refresh",
                    rerunEntered.await(5, TimeUnit.SECONDS));

            // A FIFO barrier proves the worker has returned and its state has been settled.
            maintenance.execute(executorDrained::countDown);
            assertTrue("maintenance executor must drain the refresh before the barrier",
                    executorDrained.await(5, TimeUnit.SECONDS));

            assertEquals("a thousand callback arrivals collapse to the initial pass plus one rerun",
                    2, executions.get());
            java.util.concurrent.ConcurrentHashMap<?, ?> stateMap =
                    (java.util.concurrent.ConcurrentHashMap<?, ?>)
                            field(service, "coalescedMaintenanceStates");
            java.util.concurrent.atomic.AtomicInteger state =
                    (java.util.concurrent.atomic.AtomicInteger) stateMap.get("wifi-lan-refresh");
            assertNotNull(state);
            assertEquals("coalescer returns to idle after the bounded rerun", 0, state.get());
        } finally {
            releaseFirstRun.countDown();
            controller.destroy();
        }
    }

    @Test
    public void serializedSnapshotCaptureAndPublicationCannotBeOvertakenByNewerRefresh()
            throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        Object reconcileLock = field(service, "lanPathReconcileLock");
        assertNotNull(reconcileLock);

        LanPathLifecycle lifecycle = new LanPathLifecycle("service-snapshot-race");
        java.net.Inet4Address oldAddress =
                (java.net.Inet4Address) java.net.InetAddress.getByName("192.168.70.10");
        java.net.Inet4Address newAddress =
                (java.net.Inet4Address) java.net.InetAddress.getByName("192.168.71.10");
        LanNetworkPath oldPath = LanNetworkPath.localInterfaceCandidate("wlan0", oldAddress, 24,
                (java.net.Inet4Address) java.net.InetAddress.getByName("192.168.70.255"));
        LanNetworkPath newPath = LanNetworkPath.localInterfaceCandidate("wlan0", newAddress, 24,
                (java.net.Inet4Address) java.net.InetAddress.getByName("192.168.71.255"));

        CountDownLatch oldSnapshotCaptured = new CountDownLatch(1);
        CountDownLatch releaseOldPublication = new CountDownLatch(1);
        CountDownLatch newRefreshAttempting = new CountDownLatch(1);
        CountDownLatch newRefreshPublished = new CountDownLatch(1);
        java.util.concurrent.ExecutorService pool =
                java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Future<?> oldRefresh = pool.submit(() -> {
                synchronized (reconcileLock) {
                    oldSnapshotCaptured.countDown();
                    try {
                        if (!releaseOldPublication.await(5, TimeUnit.SECONDS)) {
                            throw new AssertionError("test did not release old snapshot publication");
                        }
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(interrupted);
                    }
                    lifecycle.reconcileCompletePlan(java.util.Collections.singletonList(oldPath));
                }
            });
            assertTrue(oldSnapshotCaptured.await(5, TimeUnit.SECONDS));

            java.util.concurrent.Future<?> newRefresh = pool.submit(() -> {
                newRefreshAttempting.countDown();
                synchronized (reconcileLock) {
                    lifecycle.reconcileCompletePlan(java.util.Collections.singletonList(newPath));
                    newRefreshPublished.countDown();
                }
            });

            // The newer refresh has reached the lock boundary but cannot capture/publish
            // while the older transaction owns the same production monitor.
            assertTrue(newRefreshAttempting.await(5, TimeUnit.SECONDS));
            assertEquals(1L, newRefreshPublished.getCount());
            releaseOldPublication.countDown();
            oldRefresh.get(5, TimeUnit.SECONDS);
            newRefresh.get(5, TimeUnit.SECONDS);
            assertTrue(newRefreshPublished.await(5, TimeUnit.SECONDS));

            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            assertEquals("newer snapshot must be the final published topology",
                    newPath.snapshotFingerprint(), current.paths().get(0).snapshotFingerprint());
            assertEquals(2L, current.revision());
            assertEquals("same logical interface keeps its Path Generation",
                    1L, current.versionFor(newPath.identity()).pathGeneration);
        } finally {
            releaseOldPublication.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
            controller.destroy();
        }
    }


    @Test
    public void networkSnapshotValueKeepsCapturedFactsAndPublicationBoundarySeparate() {
        NetworkSnapshotProvider.Snapshot snapshot = new NetworkSnapshotProvider.Snapshot(
                "VPN", "192.168.44.8", "192.168.44.8/24", "wlan0", "192.168.44.1",
                true, true, true, "vpn", "active-net|vpn|link-config");

        assertEquals("VPN", snapshot.getTransport());
        assertEquals("192.168.44.8", snapshot.getLocalIp());
        assertEquals("192.168.44.8/24", snapshot.getSubnetPrefix());
        assertEquals("wlan0", snapshot.getInterfaceName());
        assertEquals("192.168.44.1", snapshot.getGatewayIp());
        assertTrue(snapshot.hasInternet());
        assertTrue(snapshot.isValidated());
        assertTrue(snapshot.isComplete());
        assertEquals("vpn", snapshot.getNetworkSubtype());
        assertEquals("active-net|vpn|link-config", snapshot.getSignature());
    }

    @Test
    public void differentNetworkRefreshKeysCanEachScheduleTheirOwnRerun() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        CountDownLatch peerRouteEntered = new CountDownLatch(1);
        CountDownLatch releasePeerRoute = new CountDownLatch(1);
        CountDownLatch wifiRefreshEntered = new CountDownLatch(1);
        CountDownLatch executorDrained = new CountDownLatch(1);
        AtomicInteger peerRouteRuns = new AtomicInteger();
        AtomicInteger wifiRefreshRuns = new AtomicInteger();

        Method execute = TrackingService.class.getDeclaredMethod(
                "executeMaintenance", String.class, Runnable.class);
        execute.setAccessible(true);
        ExecutorService maintenance = (ExecutorService) field(service, "maintenanceExecutor");

        Runnable peerRouteRefresh = () -> {
            int run = peerRouteRuns.incrementAndGet();
            if (run == 1) {
                peerRouteEntered.countDown();
                try {
                    if (!releasePeerRoute.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("test did not release peer-route refresh");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(interrupted);
                }
            }
        };
        Runnable wifiRefresh = () -> {
            wifiRefreshRuns.incrementAndGet();
            wifiRefreshEntered.countDown();
        };

        try {
            execute.invoke(service, "peer-route-refresh", peerRouteRefresh);
            assertTrue("default-network refresh must enter first",
                    peerRouteEntered.await(5, TimeUnit.SECONDS));

            // The second event source requests a distinct production task key while the
            // first key is still running. Each key then receives its own callback burst.
            execute.invoke(service, "wifi-lan-refresh", wifiRefresh);
            for (int i = 0; i < 100; i++) {
                execute.invoke(service, "peer-route-refresh", peerRouteRefresh);
                execute.invoke(service, "wifi-lan-refresh", wifiRefresh);
            }

            releasePeerRoute.countDown();
            assertTrue("Wi-Fi refresh must eventually execute on the serialized worker",
                    wifiRefreshEntered.await(5, TimeUnit.SECONDS));

            maintenance.execute(executorDrained::countDown);
            assertTrue("maintenance executor must drain both keys before the barrier",
                    executorDrained.await(5, TimeUnit.SECONDS));

            assertEquals("peer-route key performs its initial pass plus one rerun",
                    2, peerRouteRuns.get());
            assertEquals("Wi-Fi key independently performs its initial pass plus one rerun",
                    2, wifiRefreshRuns.get());

            java.util.concurrent.ConcurrentHashMap<?, ?> stateMap =
                    (java.util.concurrent.ConcurrentHashMap<?, ?>)
                            field(service, "coalescedMaintenanceStates");
            java.util.concurrent.atomic.AtomicInteger peerState =
                    (java.util.concurrent.atomic.AtomicInteger) stateMap.get("peer-route-refresh");
            java.util.concurrent.atomic.AtomicInteger wifiState =
                    (java.util.concurrent.atomic.AtomicInteger) stateMap.get("wifi-lan-refresh");
            assertNotNull(peerState);
            assertNotNull(wifiState);
            assertEquals("peer-route coalescer returns to idle", 0, peerState.get());
            assertEquals("Wi-Fi coalescer returns to idle", 0, wifiState.get());
        } finally {
            releasePeerRoute.countDown();
            controller.destroy();
        }
    }

}
