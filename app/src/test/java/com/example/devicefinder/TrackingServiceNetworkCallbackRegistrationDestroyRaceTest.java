package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.net.ConnectivityManager;
import android.net.NetworkRequest;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowConnectivityManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds ConnectivityManager's real registration seam open while Service teardown starts.
 * This verifies the application gate and cleanup ordering against a framework-side observer set;
 * it does not claim to emulate OEM Binder behavior.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25, shadows = TrackingServiceNetworkCallbackRegistrationDestroyRaceTest.BlockingConnectivityManagerShadow.class)
public class TrackingServiceNetworkCallbackRegistrationDestroyRaceTest {

    @Implements(ConnectivityManager.class)
    public static class BlockingConnectivityManagerShadow extends ShadowConnectivityManager {
        static volatile CountDownLatch registrationEntered;
        static volatile CountDownLatch allowRegistrationToFinish;
        static final Set<ConnectivityManager.NetworkCallback> callbacks =
                Collections.synchronizedSet(new HashSet<>());

        static void reset() {
            registrationEntered = null;
            allowRegistrationToFinish = null;
            callbacks.clear();
        }

        @Implementation(minSdk = 24)
        protected void registerDefaultNetworkCallback(
                ConnectivityManager.NetworkCallback callback) {
            CountDownLatch entered = registrationEntered;
            CountDownLatch release = allowRegistrationToFinish;
            if (entered != null && release != null) {
                entered.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("registration barrier timed out");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(interrupted);
                }
            }
            callbacks.add(callback);
        }

        @Implementation(minSdk = 21)
        protected void registerNetworkCallback(
                NetworkRequest request, ConnectivityManager.NetworkCallback callback) {
            callbacks.add(callback);
        }

        @Implementation(minSdk = 21)
        protected void unregisterNetworkCallback(ConnectivityManager.NetworkCallback callback) {
            callbacks.remove(callback);
        }
    }

    @After
    public void resetProcessState() {
        BlockingConnectivityManagerShadow.reset();
        TrackingService.NetworkCallbackCleanupOwner.resetForTest();
    }

    private static Object field(TrackingService service, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(service);
    }

    private static void stopStartupWorker(TrackingService service) throws Exception {
        Field destroyed = TrackingService.class.getDeclaredField("serviceDestroyed");
        destroyed.setAccessible(true);
        destroyed.setBoolean(service, true);
        Thread startup = (Thread) field(service, "startupThread");
        if (startup != null) {
            startup.interrupt();
            startup.join(5000L);
            if (startup.isAlive()) throw new AssertionError("startup worker did not stop");
        }
        destroyed.setBoolean(service, false);
    }

    private static boolean isBlockedInsideRegistrationGate(Thread thread) {
        if (thread.getState() != Thread.State.BLOCKED) return false;
        for (StackTraceElement frame : thread.getStackTrace()) {
            if ("com.example.devicefinder.ServiceRegistrationGate".equals(frame.getClassName())
                    && "close".equals(frame.getMethodName())) return true;
        }
        return false;
    }

    @Test
    public void destroyWaitsForInFlightFrameworkRegistrationThenRemovesBothCallbacks()
            throws Exception {
        // Other TrackingService tests may leave a process-owned uncertain callback handle.
        // This test owns its framework observer set and must begin from a clean process owner.
        TrackingService.NetworkCallbackCleanupOwner.resetForTest();
        assertEquals("test must begin with no process-owned callback cleanup handles", 0,
                TrackingService.NetworkCallbackCleanupOwner.pendingCountForTest());
        BlockingConnectivityManagerShadow.reset();
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        stopStartupWorker(service);

        ConnectivityManager manager = service.getSystemService(ConnectivityManager.class);
        Method cleanup = TrackingService.class.getDeclaredMethod(
                "cleanupNetworkCallbacks", ConnectivityManager.class);
        cleanup.setAccessible(true);
        cleanup.invoke(service, manager);
        assertEquals("test must begin with no framework observers", 0,
                BlockingConnectivityManagerShadow.callbacks.size());

        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        BlockingConnectivityManagerShadow.registrationEntered = entered;
        BlockingConnectivityManagerShadow.allowRegistrationToFinish = release;

        Method register = TrackingService.class.getDeclaredMethod("registerNetworkCallback");
        register.setAccessible(true);
        AtomicReference<Throwable> registrationFailure = new AtomicReference<>();
        Thread registration = new Thread(() -> {
            try {
                register.invoke(service);
            } catch (Throwable failure) {
                registrationFailure.set(failure);
            }
        }, "network-callback-registration-race");
        registration.start();
        assertTrue("registration must enter ConnectivityManager",
                entered.await(3, TimeUnit.SECONDS));

        Thread lifecycleThread = Thread.currentThread();
        AtomicBoolean destroyReachedGate = new AtomicBoolean(false);
        Thread releaseAfterGateObservation = new Thread(() -> {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (System.nanoTime() < deadline) {
                if (isBlockedInsideRegistrationGate(lifecycleThread)) {
                    destroyReachedGate.set(true);
                    break;
                }
                Thread.yield();
            }
            release.countDown();
        }, "release-after-registration-gate-observation");
        releaseAfterGateObservation.start();

        // Robolectric lifecycle callbacks run on the test/main thread, as Android does.
        service.onDestroy();
        releaseAfterGateObservation.join(5000L);
        registration.join(5000L);

        assertFalse("registration thread must finish", registration.isAlive());
        assertFalse("gate observer thread must finish", releaseAfterGateObservation.isAlive());
        assertTrue("onDestroy must be blocked specifically in ServiceRegistrationGate.close()",
                destroyReachedGate.get());
        assertEquals("registration must not fail", null, registrationFailure.get());
        assertEquals("all framework callbacks must be removed after teardown", 0,
                BlockingConnectivityManagerShadow.callbacks.size());
        assertEquals("default callback handle must be cleared", null,
                field(service, "networkCallback"));
        assertEquals("Wi-Fi callback handle must be cleared", null,
                field(service, "wifiLanNetworkCallback"));
    }
}
