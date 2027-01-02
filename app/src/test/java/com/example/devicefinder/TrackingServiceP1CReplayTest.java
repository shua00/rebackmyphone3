package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceP1CReplayTest {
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

    private static void installCountingCommandExecutor(
            TrackingService service, List<String> calls) throws Exception {
        Field executor = TrackingService.class.getDeclaredField("crossChannelCommandExecutor");
        executor.setAccessible(true);
        executor.set(service, (TrackingService.CrossChannelCommandExecutor)
                (action, payload, clearAfter, source) -> {
                    calls.add(source + ":" + action);
                    return true;
                });
    }

    private static void installCountingRestartExecutor(
            TrackingService service, List<String> calls) throws Exception {
        Field executor = TrackingService.class.getDeclaredField("listenerRestartExecutor");
        executor.setAccessible(true);
        executor.set(service, (TrackingService.ListenerRestartExecutor)
                reason -> calls.add(reason));
    }

    private static void deliverUdpForceReport(TrackingService service) {
        service.dispatchUdpCrossChannelAction("force_report", null, null, false);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void deliverHttp(
            TrackingService service, String commandId, String action) throws Exception {
        Method parseResponse = TrackingService.class.getDeclaredMethod(
                "parseResponse", JSONObject.class);
        parseResponse.setAccessible(true);
        parseResponse.invoke(service, pendingResponse(commandId, action));
    }

    @Test
    public void forceReportUdpAndHttpKeepSeparateDedupNamespacesInBothOrders()
            throws Exception {
        for (boolean udpFirst : new boolean[]{true, false}) {
            ServiceController<TrackingService> controller = null;
            try {
                RuntimeEnvironment.getApplication().getSharedPreferences(
                        "device_finder_prefs", 0).edit().clear().commit();
                controller = createService();
                TrackingService service = controller.get();
                List<String> calls = new ArrayList<>();
                installCountingCommandExecutor(service, calls);

                if (udpFirst) {
                    deliverUdpForceReport(service);
                    deliverUdpForceReport(service);
                    assertEquals(Arrays.asList("UDP:force_report"), calls);
                    deliverHttp(service, "p1c-force-report-udp-first", "force_report");
                } else {
                    deliverHttp(service, "p1c-force-report-http-first", "force_report");
                    deliverUdpForceReport(service);
                }

                assertEquals("UDP and HTTP use distinct namespaces for one logical request",
                        udpFirst
                                ? Arrays.asList("UDP:force_report", "HTTP:force_report")
                                : Arrays.asList("HTTP:force_report", "UDP:force_report"),
                        calls);
            } finally {
                destroyService(controller);
            }
        }
    }

    @Test
    public void forceReportSameHttpCommandIdIsSuppressedButNewIdIsDistinct()
            throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            RuntimeEnvironment.getApplication().getSharedPreferences(
                    "device_finder_prefs", 0).edit().clear().commit();
            controller = createService();
            TrackingService service = controller.get();
            List<String> calls = new ArrayList<>();
            installCountingCommandExecutor(service, calls);

            deliverHttp(service, "p1c-force-report-same-id", "force_report");
            deliverHttp(service, "p1c-force-report-same-id", "force_report");
            assertEquals(Arrays.asList("HTTP:force_report"), calls);

            deliverHttp(service, "p1c-force-report-new-id", "force_report");
            assertEquals(Arrays.asList("HTTP:force_report", "HTTP:force_report"), calls);
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void udpRestartRequestsReceiveLoopExitWithoutCallingExplicitRestartExecutor()
            throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            RuntimeEnvironment.getApplication().getSharedPreferences(
                    "device_finder_prefs", 0).edit().clear().commit();
            controller = createService();
            TrackingService service = controller.get();
            List<String> restarts = new ArrayList<>();
            installCountingRestartExecutor(service, restarts);

            assertTrue(service.dispatchUdpRestartCommand());
            assertTrue(service.dispatchUdpRestartCommand());

            Field recentField = TrackingService.class.getDeclaredField("recentExecutions");
            recentField.setAccessible(true);
            Map<?, ?> recent = (Map<?, ?>) recentField.get(service);
            assertTrue("legacy marker remains recorded", recent.containsKey("restart_udp"));
            assertTrue("UDP route does not invoke explicit generation restart", restarts.isEmpty());
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void httpRestartUsesLifecycleExecutorAndSameCommandIdDoesNotRepeat()
            throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            RuntimeEnvironment.getApplication().getSharedPreferences(
                    "device_finder_prefs", 0).edit().clear().commit();
            controller = createService();
            TrackingService service = controller.get();
            List<String> restarts = new ArrayList<>();
            installCountingRestartExecutor(service, restarts);

            deliverHttp(service, "p1c-restart-same-id", "restart_udp");
            deliverHttp(service, "p1c-restart-same-id", "restart_udp");
            assertEquals(Arrays.asList("restart_udp"), restarts);

            deliverHttp(service, "p1c-restart-new-id", "restart_udp");
            assertEquals(Arrays.asList("restart_udp", "restart_udp"), restarts);
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void udpAndHttpRestartPathsRemainDistinctInEitherOrder()
            throws Exception {
        for (boolean udpFirst : new boolean[]{true, false}) {
            ServiceController<TrackingService> controller = null;
            try {
                RuntimeEnvironment.getApplication().getSharedPreferences(
                        "device_finder_prefs", 0).edit().clear().commit();
                controller = createService();
                TrackingService service = controller.get();
                List<String> restarts = new ArrayList<>();
                installCountingRestartExecutor(service, restarts);

                if (udpFirst) {
                    assertTrue(service.dispatchUdpRestartCommand());
                    assertTrue(restarts.isEmpty());
                    deliverHttp(service, "p1c-restart-udp-first", "restart_udp");
                } else {
                    deliverHttp(service, "p1c-restart-http-first", "restart_udp");
                    assertEquals(Arrays.asList("restart_udp"), restarts);
                    assertTrue(service.dispatchUdpRestartCommand());
                }

                assertEquals("only the HTTP route requests explicit lifecycle restart",
                        Arrays.asList("restart_udp"), restarts);
            } finally {
                destroyService(controller);
            }
        }
    }
}
