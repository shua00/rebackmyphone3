package com.example.devicefinder;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertFalse;

import android.content.BroadcastReceiver;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Verifies the hotspot receiver is published inside the Service teardown registration fence. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceHotspotReceiverLifecycleTest {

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
        // Remove any receiver the startup worker may have installed before the test took control.
        BroadcastReceiver existing = (BroadcastReceiver) field(service, "lanHotspotStateReceiver");
        if (existing != null) {
            try { service.unregisterReceiver(existing); } catch (IllegalArgumentException ignored) { }
            Field receiverField = TrackingService.class.getDeclaredField("lanHotspotStateReceiver");
            receiverField.setAccessible(true);
            receiverField.set(service, null);
        }
        // Keep the instance logically live while independently testing the closed gate.
        destroyed.setBoolean(service, false);
    }

    private static void register(TrackingService service) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod("registerLanHotspotStateReceiver");
        method.setAccessible(true);
        method.invoke(service);
    }

    @Test
    public void closedRegistrationGateRejectsHotspotReceiverBeforeFrameworkRegistration()
            throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        try {
            stopStartupWorker(service);
            ServiceRegistrationGate gate =
                    (ServiceRegistrationGate) field(service, "registrationGate");
            gate.close();

            register(service);

            assertNull("a closed registration gate must not publish a hotspot receiver",
                    field(service, "lanHotspotStateReceiver"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void successfulHotspotRegistrationIsRevokedByServiceDestroy() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        stopStartupWorker(service);
        try {
            register(service);
            assertNotNull("successful registration must publish its cleanup handle",
                    field(service, "lanHotspotStateReceiver"));
        } finally {
            controller.destroy();
        }
        assertNull("destroy must revoke the receiver handle",
                field(service, "lanHotspotStateReceiver"));
        assertFalse("destroy must leave the registration gate closed",
                ((ServiceRegistrationGate) field(service, "registrationGate")).runIfOpen(() -> { }));
    }
}
