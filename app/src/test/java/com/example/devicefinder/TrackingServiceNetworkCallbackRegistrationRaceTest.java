package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.net.ConnectivityManager;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowConnectivityManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Models the startup and self-heal paths entering the same production registration seam
 * concurrently, then asserts the framework-side observer set rather than only Service fields.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class TrackingServiceNetworkCallbackRegistrationRaceTest {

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

    @After
    public void resetProcessCleanupOwner() {
        TrackingService.NetworkCallbackCleanupOwner.resetForTest();
    }

    @Test
    public void concurrentStartupAndSelfHealRegistrationPublishOnlyOneFrameworkPair()
            throws Exception {
        TrackingService.NetworkCallbackCleanupOwner.resetForTest();
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        stopStartupWorker(service);

        ConnectivityManager manager = service.getSystemService(ConnectivityManager.class);
        ShadowConnectivityManager shadow = Shadows.shadowOf(manager);
        Method cleanup = TrackingService.class.getDeclaredMethod(
                "cleanupNetworkCallbacks", ConnectivityManager.class);
        cleanup.setAccessible(true);
        cleanup.invoke(service, manager);
        assertEquals("startup's initial observer pair must be removed before the race",
                0, shadow.getNetworkCallbacks().size());
        Method register = TrackingService.class.getDeclaredMethod("registerNetworkCallback");
        register.setAccessible(true);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        Runnable startupRegistration = () -> invokeRegistration(register, service, ready, start, done, failure);
        Runnable selfHealRegistration = () -> invokeRegistration(register, service, ready, start, done, failure);
        Thread startup = new Thread(startupRegistration, "test-startup-network-registration");
        Thread selfHeal = new Thread(selfHealRegistration, "test-self-heal-network-registration");

        try {
            startup.start();
            selfHeal.start();
            assertTrue("both lifecycle paths must reach the same registration barrier",
                    ready.await(3L, TimeUnit.SECONDS));
            start.countDown();
            assertTrue("both registration attempts must finish", done.await(5L, TimeUnit.SECONDS));
            startup.join(1000L);
            selfHeal.join(1000L);
            if (failure.get() != null) throw new AssertionError("registration failed", failure.get());

            ConnectivityManager.NetworkCallback defaultCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "networkCallback");
            ConnectivityManager.NetworkCallback wifiCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "wifiLanNetworkCallback");
            assertNotNull(defaultCallback);
            assertNotNull(wifiCallback);
            assertTrue((Boolean) field(service, "networkCallbacksRegistered"));
            assertEquals("the framework must contain exactly one default and one Wi-Fi observer",
                    2, shadow.getNetworkCallbacks().size());
            assertTrue(shadow.getNetworkCallbacks().contains(defaultCallback));
            assertTrue(shadow.getNetworkCallbacks().contains(wifiCallback));
        } finally {
            start.countDown();
            controller.destroy();
        }

        assertEquals("destroy must remove both framework-side observers",
                0, shadow.getNetworkCallbacks().size());
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
    }

    private static void invokeRegistration(Method register, TrackingService service,
            CountDownLatch ready, CountDownLatch start, CountDownLatch done,
            AtomicReference<Throwable> failure) {
        ready.countDown();
        try {
            if (!start.await(3L, TimeUnit.SECONDS)) {
                throw new AssertionError("registration start barrier timed out");
            }
            register.invoke(service);
        } catch (Throwable problem) {
            failure.compareAndSet(null, problem);
        } finally {
            done.countDown();
        }
    }
}
