package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.ConnectivityManager;
import android.net.Network;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Real Service coordinator tests for cross-callback Path Set admission and recovery. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceCrossCallbackReconciliationTest {

    public static class TestTrackingService extends TrackingService {
        final AtomicInteger submitAttempts = new AtomicInteger();
        final AtomicInteger refreshRuns = new AtomicInteger();
        final AtomicInteger rejectsRemaining = new AtomicInteger();
        volatile CountDownLatch submitEvents = new CountDownLatch(0);
        volatile CountDownLatch refreshEvents = new CountDownLatch(1);
        volatile CountDownLatch submitEntered;
        volatile CountDownLatch releaseSubmit;
        volatile CountDownLatch refreshEntered;
        volatile CountDownLatch releaseRefresh;
        final LinkedBlockingQueue<String> observations = new LinkedBlockingQueue<>();
        volatile long networkGeneration = 10L;
        volatile boolean snapshotComplete = true;

        @Override
        void submitLanPathReconcileTask(Runnable task) {
            submitAttempts.incrementAndGet();
            submitEvents.countDown();
            CountDownLatch entered = submitEntered;
            if (entered != null) entered.countDown();
            CountDownLatch release = releaseSubmit;
            if (release != null) {
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) {
                        throw new java.util.concurrent.RejectedExecutionException(
                                "test did not release maintenance submission");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new java.util.concurrent.RejectedExecutionException(
                            "maintenance submission interrupted", interrupted);
                }
            }
            if (rejectsRemaining.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
                throw new java.util.concurrent.RejectedExecutionException(
                        "injected maintenance executor rejection");
            }
            task.run();
        }

        @Override
        void runLanPathReconcileRefresh(String reason, boolean refreshDefaultNetwork,
                boolean refreshWifiLan) {
            refreshRuns.incrementAndGet();
            observations.offer(reason + "|default=" + refreshDefaultNetwork
                    + "|wifi=" + refreshWifiLan);
            refreshEvents.countDown();
            CountDownLatch entered = refreshEntered;
            if (entered != null) entered.countDown();
            CountDownLatch release = releaseRefresh;
            if (release != null) {
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("test did not release Path Set refresh");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Path Set refresh interrupted", interrupted);
                }
            }
        }

        @Override
        JSONObject buildNetworkSnapshotForNetworkRefresh() {
            JSONObject snapshot = new JSONObject();
            try {
                snapshot.put("snapshot_complete", snapshotComplete ? 1 : 0);
                snapshot.put("network_generation", networkGeneration);
            } catch (JSONException impossible) {
                throw new AssertionError(impossible);
            }
            return snapshot;
        }
    }

    private static Object field(Object target, String name) throws Exception {
        Field value = TrackingService.class.getDeclaredField(name);
        value.setAccessible(true);
        return value.get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static ServiceController<TestTrackingService> registeredService() throws Exception {
        ServiceController<TestTrackingService> controller =
                Robolectric.buildService(TestTrackingService.class).create();
        Method register = TrackingService.class.getDeclaredMethod("registerNetworkCallback");
        register.setAccessible(true);
        register.invoke(controller.get());
        return controller;
    }

    private static void awaitTrue(java.util.function.BooleanSupplier condition, String message)
            throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(10L);
        }
        assertTrue(message, condition.getAsBoolean());
    }

    @Test
    public void duplicateWifiCallbackCannotLoseARejectedRefreshAfterFilterAdmission() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.rejectsRemaining.set(1);
        service.submitEvents = new CountDownLatch(2);
        service.refreshEvents = new CountDownLatch(1);
        try {
            ConnectivityManager.NetworkCallback callback =
                    (ConnectivityManager.NetworkCallback) field(service, "wifiLanNetworkCallback");
            Network wifi = ShadowNetwork.newInstance(7601);
            callback.onAvailable(wifi);
            callback.onAvailable(wifi); // filtered duplicate must not be needed to wake recovery

            assertTrue("initial rejected submit and one bounded retry must both occur",
                    service.submitEvents.await(5, TimeUnit.SECONDS));
            assertTrue("the retained dirty Path Set refresh must eventually run",
                    service.refreshEvents.await(5, TimeUnit.SECONDS));
            assertEquals(2, service.submitAttempts.get());
            assertEquals(1, service.refreshRuns.get());
            String observed = service.observations.poll(1, TimeUnit.SECONDS);
            assertNotNull(observed);
            assertTrue(observed.contains("|default=false|wifi=true"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void callbacksDuringRejectedSubmissionMergeIntoOneRecoveryCapture() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.rejectsRemaining.set(1);
        service.submitEvents = new CountDownLatch(2);
        service.refreshEvents = new CountDownLatch(1);
        service.submitEntered = new CountDownLatch(1);
        service.releaseSubmit = new CountDownLatch(1);
        try {
            service.requestLanPathReconcile("first Wi-Fi callback");
            assertTrue("submission must reach the controlled rejection point",
                    service.submitEntered.await(5, TimeUnit.SECONDS));
            service.requestLanPathReconcile("second LinkProperties callback");
            service.requestDefaultNetworkPathReconcile("default route changed during submit");
            service.releaseSubmit.countDown();

            assertTrue(service.submitEvents.await(5, TimeUnit.SECONDS));
            assertTrue(service.refreshEvents.await(5, TimeUnit.SECONDS));
            assertEquals(2, service.submitAttempts.get());
            assertEquals(1, service.refreshRuns.get());
            String observed = service.observations.poll(1, TimeUnit.SECONDS);
            assertNotNull(observed);
            assertTrue(observed.contains("first Wi-Fi callback"));
            assertTrue(observed.contains("second LinkProperties callback"));
            assertTrue(observed.contains("default route changed during submit"));
            assertTrue(observed.contains("|default=true|wifi=true"));
            assertNull("merged callbacks must not create a redundant capture",
                    service.observations.poll(350, TimeUnit.MILLISECONDS));
        } finally {
            service.releaseSubmit.countDown();
            controller.destroy();
        }
    }

    @Test
    public void rejectionBudgetExhaustionPreservesDirtyStateUntilANewPlatformEvent() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.rejectsRemaining.set(20);
        service.submitEvents = new CountDownLatch(
                TrackingService.LAN_PATH_RECONCILE_MAX_REJECT_RETRIES + 1);
        try {
            service.requestLanPathReconcile("preserve original dirty Path Set");
            assertTrue("initial submit plus bounded retries must be attempted",
                    service.submitEvents.await(5, TimeUnit.SECONDS));
            awaitTrue(() -> {
                try { return (Boolean) field(service, "lanPathReconcileRetryExhausted"); }
                catch (Exception failure) { throw new AssertionError(failure); }
            }, "retry budget must become exhausted");
            assertEquals(TrackingService.LAN_PATH_RECONCILE_MAX_REJECT_RETRIES + 1,
                    service.submitAttempts.get());
            assertTrue(((Set<?>) field(service, "pendingLanPathReconcileReasons"))
                    .contains("preserve original dirty Path Set"));
            assertNull("exhaustion must not retain a self-retry future",
                    field(service, "lanPathReconcileFuture"));

            service.rejectsRemaining.set(0);
            service.submitEvents = new CountDownLatch(1);
            service.refreshEvents = new CountDownLatch(1);
            service.submitAttempts.set(0);
            ConnectivityManager.NetworkCallback callback =
                    (ConnectivityManager.NetworkCallback) field(service, "networkCallback");
            callback.onAvailable(ShadowNetwork.newInstance(7603));
            assertTrue("new event must wake the preserved dirty coordinator",
                    service.submitEvents.await(5, TimeUnit.SECONDS));
            assertTrue(service.refreshEvents.await(5, TimeUnit.SECONDS));
            assertEquals(1, service.refreshRuns.get());
            assertEquals(0, field(service, "lanPathReconcileRejectRetryCount"));
            assertFalse((Boolean) field(service, "lanPathReconcileRetryExhausted"));
            assertTrue(((Set<?>) field(service, "pendingLanPathReconcileReasons")).isEmpty());
            String observed = service.observations.poll(1, TimeUnit.SECONDS);
            assertNotNull(observed);
            assertTrue(observed.contains("preserve original dirty Path Set"));
            assertTrue(observed.contains("default network available/switch"));
            assertTrue(observed.contains("|default=true|wifi=true"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void serviceDestroyCancelsPendingRejectionRetryAndClearsDirtyReasons() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.rejectsRemaining.set(10);
        service.submitEvents = new CountDownLatch(1);
        service.requestLanPathReconcile("reject then destroy");
        assertTrue(service.submitEvents.await(5, TimeUnit.SECONDS));
        awaitTrue(() -> {
            try { return field(service, "lanPathReconcileFuture") != null; }
            catch (Exception failure) { throw new AssertionError(failure); }
        }, "one retry must be pending before destroy");
        ScheduledFuture<?> retry =
                (ScheduledFuture<?>) field(service, "lanPathReconcileFuture");

        controller.destroy();

        assertTrue("destroy must cancel the scheduled retry", retry.isCancelled());
        assertTrue(((Set<?>) field(service, "pendingLanPathReconcileReasons")).isEmpty());
        assertEquals(0, field(service, "lanPathReconcileRejectRetryCount"));
        assertEquals(1, service.submitAttempts.get());
    }

    @Test
    public void callbacksDuringRefreshRequestOnlyOneFollowupCapture() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.refreshEvents = new CountDownLatch(2);
        service.refreshEntered = new CountDownLatch(1);
        service.releaseRefresh = new CountDownLatch(1);
        try {
            service.requestLanPathReconcile("first STA event");
            assertTrue(service.refreshEntered.await(5, TimeUnit.SECONDS));
            service.requestLanPathReconcile("AP appeared during refresh");
            service.requestLanPathReconcile("STA LinkProperties changed during refresh");
            service.requestDefaultNetworkPathReconcile("VPN default changed during refresh");
            service.releaseRefresh.countDown();

            assertTrue("one coalesced follow-up capture must run",
                    service.refreshEvents.await(5, TimeUnit.SECONDS));
            assertEquals(2, service.refreshRuns.get());
            assertNotNull("first capture must be observed",
                    service.observations.poll(1, TimeUnit.SECONDS));
            assertNotNull("coalesced follow-up capture must be observed",
                    service.observations.poll(1, TimeUnit.SECONDS));
            assertNull("events during a capture must not schedule a third capture",
                    service.observations.poll(350, TimeUnit.MILLISECONDS));
            assertEquals(2, service.refreshRuns.get());
        } finally {
            service.releaseRefresh.countDown();
            controller.destroy();
        }
    }

    @Test
    public void defaultNetworkCallbacksEnterTheSharedCoordinator() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.submitEvents = new CountDownLatch(1);
        service.refreshEvents = new CountDownLatch(1);
        try {
            ConnectivityManager.NetworkCallback callback =
                    (ConnectivityManager.NetworkCallback) field(service, "networkCallback");
            callback.onAvailable(ShadowNetwork.newInstance(7602));
            assertTrue(service.submitEvents.await(5, TimeUnit.SECONDS));
            assertTrue(service.refreshEvents.await(5, TimeUnit.SECONDS));
            String observed = service.observations.poll(1, TimeUnit.SECONDS);
            assertNotNull(observed);
            assertTrue(observed.contains("|default=true|wifi=false"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void defaultRouteGenerationRequiresACompleteChangedSnapshotBeforePathRefresh()
            throws Exception {
        ServiceController<TestTrackingService> controller =
                Robolectric.buildService(TestTrackingService.class).create();
        TestTrackingService service = controller.get();
        try {
            setField(service, "lastPeerRouteGeneration", 10L);
            service.networkGeneration = 11L;
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshPeerRoutesForNetworkChange", String.class);
            refresh.setAccessible(true);
            assertTrue((Boolean) refresh.invoke(service, "generation changed"));
            assertEquals(11L, field(service, "lastPeerRouteGeneration"));

            assertFalse((Boolean) refresh.invoke(service, "same generation"));
            service.networkGeneration = 12L;
            service.snapshotComplete = false;
            assertFalse((Boolean) refresh.invoke(service, "incomplete snapshot"));
            assertEquals("incomplete capture must not advance the generation cursor",
                    11L, field(service, "lastPeerRouteGeneration"));
        } finally {
            controller.destroy();
        }
    }
}
