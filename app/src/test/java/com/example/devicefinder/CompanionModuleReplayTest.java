package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 34)
public class CompanionModuleReplayTest {
    private static final String SECRET = "your_private_secret_key";
    private static final String SAME_URL = "https://example.test/media/same.jpg";

    private static final class FakeDisplayHooks implements CompanionModule.DisplayTestHooks {
        long now = 1_000_000L;
        final List<String> launches = new ArrayList<>();

        @Override public long currentTimeMillis() { return now; }

        @Override public void launch(Context context, String type, String url) {
            launches.add(type + "|" + url);
        }
    }

    private FakeDisplayHooks hooks;

    @Before
    public void setUp() {
        RuntimeEnvironment.getApplication().getSharedPreferences(
                "device_finder_prefs", Context.MODE_PRIVATE).edit().clear().commit();
        hooks = new FakeDisplayHooks();
        CompanionModule.setDisplayTestHooks(hooks);
        CompanionModule.cleanup(RuntimeEnvironment.getApplication());
    }

    @After
    public void tearDown() {
        CompanionModule.setDisplayTestHooks(null);
        CompanionModule.cleanup(RuntimeEnvironment.getApplication());
        RuntimeEnvironment.getApplication().getSharedPreferences(
                "device_finder_prefs", Context.MODE_PRIVATE).edit().clear().commit();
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
            assertFalse("startup worker must stop", startup.isAlive());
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

    private static JSONObject pendingResponse(String id, String action, String payload)
            throws Exception {
        JSONObject command = new JSONObject().put("id", id)
                .put("type", action).put("payload", payload);
        return new JSONObject().put("pending_commands", new JSONArray().put(command))
                .put("next_poll_seconds", 0);
    }

    private static void deliverHttp(TrackingService service, String id, String action,
                                    String payload) throws Exception {
        Method parseResponse = TrackingService.class.getDeclaredMethod(
                "parseResponse", JSONObject.class);
        parseResponse.setAccessible(true);
        parseResponse.invoke(service, pendingResponse(id, action, payload));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void deliverUdp(TrackingService service, String type, String url) {
        String message;
        if ("companion_on".equals(type)) {
            message = "FIND_ME_PLUGIN:companion:" + SECRET + ":on";
        } else if ("companion_off".equals(type)) {
            message = "FIND_ME_PLUGIN:companion:" + SECRET + ":off";
        } else {
            String wireType = "photo".equals(type) ? "PHOTO"
                    : "video".equals(type) ? "VIDEO"
                    : "audio".equals(type) ? "AUDIO" : "WEB";
            message = "FIND_ME_PUSH_" + wireType + ":" + SECRET + ":" + url;
        }
        CompanionModule.handleUdp(service, message);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void sameUrlIsSuppressedAcrossUdpThenHttpWithinEightSeconds() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            PluginRegistry.setEnabled(service, PluginRegistry.PLUGIN_COMPANION, true);
            deliverUdp(service, "photo", SAME_URL);
            deliverHttp(service, "companion-p1b-a", "push_photo", SAME_URL);
            assertEquals(Arrays.asList("push_photo|" + SAME_URL), hooks.launches);
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void sameUrlIsSuppressedAcrossHttpThenUdpWithinEightSeconds() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            PluginRegistry.setEnabled(service, PluginRegistry.PLUGIN_COMPANION, true);
            deliverHttp(service, "companion-p1b-b", "push_video", SAME_URL);
            deliverUdp(service, "video", SAME_URL);
            assertEquals(Arrays.asList("video|" + SAME_URL), hooks.launches);
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void sameUrlIsAdmittedAtEightSecondsAndDifferentUrlIsAdmittedImmediately()
            throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            PluginRegistry.setEnabled(service, PluginRegistry.PLUGIN_COMPANION, true);
            deliverUdp(service, "photo", SAME_URL);
            hooks.now += 8_000L;
            deliverHttp(service, "companion-p1b-c", "push_photo", SAME_URL);
            deliverHttp(service, "companion-p1b-d", "push_photo",
                    "https://example.test/media/other.jpg");
            assertEquals(3, hooks.launches.size());
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void aNewHttpCommandIdDoesNotBypassTheSharedUrlWindow() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            PluginRegistry.setEnabled(service, PluginRegistry.PLUGIN_COMPANION, true);
            deliverHttp(service, "companion-p1b-e1", "push_photo", SAME_URL);
            deliverHttp(service, "companion-p1b-e2", "push_photo", SAME_URL);
            assertEquals(1, hooks.launches.size());
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void companionOnOffAndOffThenPushPreserveCurrentAutoArmBehavior()
            throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            deliverHttp(service, "companion-p1b-on1", "companion_on", "");
            deliverHttp(service, "companion-p1b-on2", "companion_on", "");
            assertTrue(PluginRegistry.isEnabled(service, PluginRegistry.PLUGIN_COMPANION));

            deliverHttp(service, "companion-p1b-off1", "companion_off", "");
            deliverHttp(service, "companion-p1b-off2", "companion_off", "");
            assertFalse(PluginRegistry.isEnabled(service, PluginRegistry.PLUGIN_COMPANION));

            deliverUdp(service, "photo", SAME_URL);
            assertTrue("AUTO_ARM_ON_PUSH remains enabled",
                    PluginRegistry.isEnabled(service, PluginRegistry.PLUGIN_COMPANION));
            assertEquals(1, hooks.launches.size());
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpEmptyAndUnsupportedUrlsRemainAcceptedNoOps() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            PluginRegistry.setEnabled(service, PluginRegistry.PLUGIN_COMPANION, true);
            deliverHttp(service, "companion-p1b-empty", "push_photo", "");
            deliverHttp(service, "companion-p1b-invalid", "push_video",
                    "rtsp://example.test/live");
            assertTrue(PluginRegistry.isEnabled(service, PluginRegistry.PLUGIN_COMPANION));
            assertTrue("no Activity/media launch should be attempted", hooks.launches.isEmpty());
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void photoVideoAudioAndWebKeepTheirExistingDisplayTypeMapping() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            PluginRegistry.setEnabled(service, PluginRegistry.PLUGIN_COMPANION, true);
            deliverHttp(service, "companion-p1b-photo", "push_photo", "https://example.test/p.jpg");
            deliverHttp(service, "companion-p1b-video", "push_video", "https://example.test/v.mp4");
            deliverHttp(service, "companion-p1b-audio", "push_audio", "https://example.test/a.mp3");
            deliverHttp(service, "companion-p1b-web", "push_web", "https://example.test/page");
            assertEquals(Arrays.asList(
                    "push_photo|https://example.test/p.jpg",
                    "video|https://example.test/v.mp4",
                    "push_audio|https://example.test/a.mp3",
                    "push_web|https://example.test/page"), hooks.launches);
        } finally {
            destroyService(controller);
        }
    }
}
