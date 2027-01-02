package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.RuntimeEnvironment;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceCrossChannelReplayTest {
    private static final List<String> ACTIONS = Arrays.asList(
            "play_alarm", "test_low_battery", "upload_log", "locate_once", "scan_wifi");

    private static ServiceController<TrackingService> createService() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        Field startupField = TrackingService.class.getDeclaredField("startupThread");
        startupField.setAccessible(true);
        Thread startup = (Thread) startupField.get(controller.get());
        if (startup != null && startup != Thread.currentThread()) {
            startup.interrupt();
            startup.join(2_000L);
            assertTrue("startup worker must stop before replay assertions", !startup.isAlive());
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

    private static JSONObject pendingResponse(String commandId, String action)
            throws Exception {
        JSONObject command = new JSONObject().put("id", commandId)
                .put("type", action).put("payload", "");
        return new JSONObject().put("pending_commands", new JSONArray().put(command))
                .put("next_poll_seconds", 0);
    }

    private static void installCountingExecutor(TrackingService service, List<String> calls)
            throws Exception {
        Field executor = TrackingService.class.getDeclaredField("crossChannelCommandExecutor");
        executor.setAccessible(true);
        executor.set(service, (TrackingService.CrossChannelCommandExecutor)
                (action, payload, clearAfter, source) -> {
                    calls.add(source + ":" + action);
                    return true;
                });
    }

    private static void deliverUdp(TrackingService service, String action) {
        service.dispatchUdpCrossChannelAction(action, null, null, false);
        // play_alarm intentionally posts to the main Handler to keep audio work off UDP ingress.
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void deliverHttp(TrackingService service, String commandId, String action)
            throws Exception {
        Method parseResponse = TrackingService.class.getDeclaredMethod(
                "parseResponse", JSONObject.class);
        parseResponse.setAccessible(true);
        parseResponse.invoke(service, pendingResponse(commandId, action));
    }

    @Test
    public void udpThenHttpFallbackUsesSeparateDedupNamespacesForSideEffectActions()
            throws Exception {
        for (String action : ACTIONS) {
            ServiceController<TrackingService> controller = null;
            try {
                RuntimeEnvironment.getApplication().getSharedPreferences(
                        "device_finder_prefs", 0).edit().clear().commit();
                controller = createService();
                TrackingService service = controller.get();
                List<String> calls = new ArrayList<>();
                installCountingExecutor(service, calls);

                deliverUdp(service, action);
                assertEquals("UDP fast path should enter the action once: " + action,
                        Arrays.asList("UDP:" + action), calls);

                // This HTTP command is the durable fallback for the same logical server request.
                deliverHttp(service, "wp4b-cross-channel-" + action, action);
                assertEquals("same logical request reaches the action through both transports: " + action,
                        Arrays.asList("UDP:" + action, "HTTP:" + action), calls);
            } finally {
                destroyService(controller);
            }
        }
    }

    @Test
    public void httpThenUdpFastPathUsesSeparateDedupNamespacesForSideEffectActions()
            throws Exception {
        for (String action : ACTIONS) {
            ServiceController<TrackingService> controller = null;
            try {
                RuntimeEnvironment.getApplication().getSharedPreferences(
                        "device_finder_prefs", 0).edit().clear().commit();
                controller = createService();
                TrackingService service = controller.get();
                List<String> calls = new ArrayList<>();
                installCountingExecutor(service, calls);

                deliverHttp(service, "wp4b-cross-channel-reverse-" + action, action);
                assertEquals("HTTP fallback path should enter the action once: " + action,
                        Arrays.asList("HTTP:" + action), calls);

                // The UDP fast path carries no command ID, so it cannot match the HTTP key.
                deliverUdp(service, action);
                assertEquals("reverse delivery also reaches the action twice: " + action,
                        Arrays.asList("HTTP:" + action, "UDP:" + action), calls);
            } finally {
                destroyService(controller);
            }
        }
    }
}
