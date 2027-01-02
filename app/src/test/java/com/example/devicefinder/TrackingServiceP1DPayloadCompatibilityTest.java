package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceP1DPayloadCompatibilityTest {
    private static final String PREFS = "device_finder_prefs";

    @Before
    public void clearPreferences() {
        RuntimeEnvironment.getApplication().getSharedPreferences(PREFS, 0)
                .edit().clear().commit();
    }

    private static ServiceController<TrackingService> createService() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        Field startupField = TrackingService.class.getDeclaredField("startupThread");
        startupField.setAccessible(true);
        Thread startup = (Thread) startupField.get(controller.get());
        if (startup != null && startup != Thread.currentThread()) {
            startup.interrupt();
            startup.join(2_000L);
            assertFalse("startup worker must stop before payload assertions", startup.isAlive());
        }
        return controller;
    }

    private static void destroyService(ServiceController<TrackingService> controller)
            throws Exception {
        if (controller == null) return;
        Field startupField = TrackingService.class.getDeclaredField("startupThread");
        startupField.setAccessible(true);
        Thread startup = (Thread) startupField.get(controller.get());
        if (startup != null && startup != Thread.currentThread() && startup.isAlive()) {
            startup.interrupt();
            startup.join(2_000L);
        }
        controller.destroy();
    }

    private static boolean dispatch(TrackingService service, String action, String payload)
            throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(
                "dispatchHttpCommand", String.class, String.class);
        method.setAccessible(true);
        return (Boolean) method.invoke(service, action, payload);
    }

    private static SharedPreferences prefs() {
        return RuntimeEnvironment.getApplication().getSharedPreferences(PREFS, 0);
    }

    @Test
    public void httpSmsSetterPreservesWhitespaceAndEmptyPayloadDoesNotOverwrite() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();
            prefs().edit().putString("emergency_sms_number", "previous").commit();

            assertTrue(dispatch(service, "set_sms_num", " 12345 "));
            assertEquals("HTTP path stores the raw non-empty payload",
                    " 12345 ", prefs().getString("emergency_sms_number", null));

            assertTrue(dispatch(service, "set_sms_num", ""));
            assertEquals("empty HTTP payload is accepted but leaves the old value intact",
                    " 12345 ", prefs().getString("emergency_sms_number", null));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpSmsWhitespaceOnlyPayloadIsStoredWithoutTrimming() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();
            prefs().edit().putString("emergency_sms_number", "previous").commit();

            assertTrue(dispatch(service, "set_sms_num", "   "));
            assertEquals("whitespace-only is non-empty on the HTTP path",
                    "   ", prefs().getString("emergency_sms_number", null));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpSmsNullPayloadDoesNotOverwriteExistingNumber() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();
            prefs().edit().putString("emergency_sms_number", "previous").commit();

            assertTrue(dispatch(service, "set_sms_num", null));
            assertEquals("null HTTP payload is accepted but does not overwrite",
                    "previous", prefs().getString("emergency_sms_number", null));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpCloudLogSetterRequiresExactUntrimmedOne() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();

            assertTrue(dispatch(service, "set_cloud_log", "1"));
            assertTrue(prefs().getBoolean("enable_cloud_log", false));

            assertTrue(dispatch(service, "set_cloud_log", " 1 "));
            assertFalse("HTTP does not trim the payload",
                    prefs().getBoolean("enable_cloud_log", true));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpElderModeSetterRequiresExactUntrimmedValue() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();

            assertTrue(dispatch(service, "elder_mode", "true"));
            assertTrue(prefs().getBoolean("elder_mode", false));

            assertTrue(dispatch(service, "elder_mode", " true "));
            assertFalse("HTTP does not trim the payload",
                    prefs().getBoolean("elder_mode", true));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpLockAndUnlockAreAbsoluteRepeatableStateSetters() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();

            assertTrue(dispatch(service, "lock_chat", ""));
            assertTrue(prefs().getBoolean("chat_locked", false));
            assertTrue(dispatch(service, "lock_chat", ""));
            assertTrue(prefs().getBoolean("chat_locked", false));

            assertTrue(dispatch(service, "unlock_chat", ""));
            assertFalse(prefs().getBoolean("chat_locked", true));
            assertTrue(dispatch(service, "unlock_chat", ""));
            assertFalse(prefs().getBoolean("chat_locked", true));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpRejectsInvalidServerAndConfigUrlsBeforeUpdatingPreferences() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();
            prefs().edit()
                    .putString("saved_server_url", "https://server.example/api")
                    .putString("saved_config_url", "https://config.example/config.json")
                    .commit();

            assertFalse(dispatch(service, "change_server", "not a URL"));
            assertFalse(dispatch(service, "change_config", "not a URL"));
            assertEquals("https://server.example/api",
                    prefs().getString("saved_server_url", null));
            assertEquals("https://config.example/config.json",
                    prefs().getString("saved_config_url", null));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void emptyHttpCustomMessageIsAcceptedWithoutAppendingHistory() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();
            prefs().edit().putString("msg_history", "existing-history").commit();

            assertTrue(dispatch(service, "custom_msg", ""));
            assertEquals("empty HTTP custom_msg is a no-op",
                    "existing-history", prefs().getString("msg_history", null));
        } finally {
            destroyService(controller);
        }
    }
}
