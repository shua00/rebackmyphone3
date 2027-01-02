package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceCommandFeedbackRecoveryTest {
    private static final String PREFS = "device_finder_prefs";
    private static final String FEEDBACK_KEY = "command_feedback_v1";
    private static final String EXECUTED_KEY = "executed_cmd_ids";

    @Before
    public void clearPersistentCommandState() {
        RuntimeEnvironment.getApplication().getSharedPreferences(PREFS, 0)
                .edit().clear().commit();
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes,
            Object... args) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(target, args);
    }

    private static ServiceController<TrackingService> createService() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        Field startupField = TrackingService.class.getDeclaredField("startupThread");
        startupField.setAccessible(true);
        Thread startup = (Thread) startupField.get(service);
        if (startup != null && startup != Thread.currentThread()) {
            startup.interrupt();
            startup.join(2000L);
            assertTrue("startup worker must stop before recovery assertions", !startup.isAlive());
        }
        return controller;
    }

    private static void destroyService(ServiceController<TrackingService> controller)
            throws Exception {
        if (controller == null) return;
        TrackingService service = controller.get();
        Field startupField = TrackingService.class.getDeclaredField("startupThread");
        startupField.setAccessible(true);
        Thread startup = (Thread) startupField.get(service);
        if (startup != null && startup != Thread.currentThread() && startup.isAlive()) {
            startup.interrupt();
            startup.join(2000L);
        }
        controller.destroy();
    }

    private static JSONObject pendingResponse(String commandId, String action) throws Exception {
        JSONObject command = new JSONObject().put("id", commandId)
                .put("type", action).put("payload", "");
        return new JSONObject().put("pending_commands", new JSONArray().put(command))
                .put("next_poll_seconds", 0);
    }

    @Test
    public void executingCommandAfterServiceRestartBecomesUncertainWithoutReplay() throws Exception {
        ServiceController<TrackingService> first = null;
        ServiceController<TrackingService> recovered = null;
        try {
            first = createService();
            invoke(first.get(), "recordCommandFeedback",
                    new Class<?>[]{String.class, String.class, String.class, String.class},
                    "wp4b-executing-restart", "force_report", "executing", "test crash window");
            destroyService(first);
            first = null;

            recovered = createService();
            invoke(recovered.get(), "parseResponse", new Class<?>[]{JSONObject.class},
                    pendingResponse("wp4b-executing-restart", "force_report"));
            String status = (String) invoke(recovered.get(), "getCommandFeedbackStatus",
                    new Class<?>[]{String.class}, "wp4b-executing-restart");
            @SuppressWarnings("unchecked")
            Set<String> executed = (Set<String>) invoke(recovered.get(), "loadExecutedCmdIds",
                    new Class<?>[]{});
            assertEquals("uncertain", status);
            assertTrue("restart must persist the no-replay receipt",
                    executed.contains("wp4b-executing-restart"));
        } finally {
            destroyService(first);
            destroyService(recovered);
        }
    }

    @Test
    public void acceptedCommandAfterServiceRestartIsNotDispatchedAgain() throws Exception {
        ServiceController<TrackingService> first = null;
        ServiceController<TrackingService> recovered = null;
        try {
            first = createService();
            invoke(first.get(), "recordCommandFeedback",
                    new Class<?>[]{String.class, String.class, String.class, String.class},
                    "wp4b-accepted-restart", "force_report", "accepted", "accepted before crash");
            destroyService(first);
            first = null;

            recovered = createService();
            invoke(recovered.get(), "parseResponse", new Class<?>[]{JSONObject.class},
                    pendingResponse("wp4b-accepted-restart", "force_report"));
            String status = (String) invoke(recovered.get(), "getCommandFeedbackStatus",
                    new Class<?>[]{String.class}, "wp4b-accepted-restart");
            @SuppressWarnings("unchecked")
            Set<String> executed = (Set<String>) invoke(recovered.get(), "loadExecutedCmdIds",
                    new Class<?>[]{});
            assertEquals("accepted", status);
            assertTrue("accepted receipt must rebuild the legacy executed ID",
                    executed.contains("wp4b-accepted-restart"));
        } finally {
            destroyService(first);
            destroyService(recovered);
        }
    }

    @Test
    public void retryWaitCommandRemainsEligibleForAnotherAttempt() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();
            invoke(service, "recordCommandFeedback",
                    new Class<?>[]{String.class, String.class, String.class, String.class},
                    "wp4b-retry-wait", "unsupported_test_action", "retry_wait", "previous attempt declined");
            invoke(service, "parseResponse", new Class<?>[]{JSONObject.class},
                    pendingResponse("wp4b-retry-wait", "unsupported_test_action"));
            String status = (String) invoke(service, "getCommandFeedbackStatus",
                    new Class<?>[]{String.class}, "wp4b-retry-wait");
            @SuppressWarnings("unchecked")
            Set<String> executed = (Set<String>) invoke(service, "loadExecutedCmdIds", new Class<?>[]{});
            assertEquals("retry_wait", status);
            assertTrue("unaccepted command must not be marked executed",
                    !executed.contains("wp4b-retry-wait"));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void feedbackSurvivesRestartAndOnlyExplicitServerReceiptClearsIt() throws Exception {
        ServiceController<TrackingService> first = null;
        ServiceController<TrackingService> recovered = null;
        try {
            first = createService();
            TrackingService initial = first.get();
            invoke(initial, "recordCommandFeedback",
                    new Class<?>[]{String.class, String.class, String.class, String.class},
                    "wp4b-response-lost", "force_report", "accepted", "server may have committed");
            destroyService(first);
            first = null;

            recovered = createService();
            TrackingService service = recovered.get();
            JSONArray persisted = (JSONArray) invoke(service, "loadCommandFeedback", new Class<?>[]{});
            assertEquals("unacknowledged feedback must survive process restart", 1, persisted.length());
            JSONObject item = persisted.getJSONObject(0);
            JSONObject retrySnapshot = new JSONObject().put("command_feedback",
                    new JSONArray().put(new JSONObject(item.toString())));

            invoke(service, "ackCommandFeedbackIfConfirmed",
                    new Class<?>[]{JSONObject.class, JSONObject.class},
                    retrySnapshot, new JSONObject().put("feedback_accepted", 0));
            JSONArray afterUnconfirmed = (JSONArray) invoke(service, "loadCommandFeedback",
                    new Class<?>[]{});
            assertEquals("missing server confirmation must retain feedback", 1,
                    afterUnconfirmed.length());

            invoke(service, "ackCommandFeedbackIfConfirmed",
                    new Class<?>[]{JSONObject.class, JSONObject.class},
                    retrySnapshot, new JSONObject().put("feedback_accepted", 1));
            JSONArray afterConfirmed = (JSONArray) invoke(service, "loadCommandFeedback",
                    new Class<?>[]{});
            assertEquals("explicit server confirmation may reclaim the exact snapshot", 0,
                    afterConfirmed.length());
        } finally {
            destroyService(first);
            destroyService(recovered);
        }
    }

    @Test
    public void staleServerReceiptCannotDeleteNewerLocalFeedbackState() throws Exception {
        ServiceController<TrackingService> controller = null;
        try {
            controller = createService();
            TrackingService service = controller.get();
            JSONObject current = new JSONObject().put("command_id", "wp4b-stale-ack")
                    .put("action", "force_report").put("status", "succeeded")
                    .put("detail", "newer local completion").put("updated_at", 200L);
            RuntimeEnvironment.getApplication().getSharedPreferences(PREFS, 0).edit()
                    .putString(FEEDBACK_KEY, new JSONArray().put(current).toString()).commit();
            JSONObject sent = new JSONObject().put("command_feedback", new JSONArray().put(
                    new JSONObject().put("command_id", "wp4b-stale-ack")
                            .put("action", "force_report").put("status", "accepted")
                            .put("detail", "older snapshot").put("updated_at", 100L)));
            JSONObject response = new JSONObject().put("feedback_accepted", 1);
            invoke(service, "ackCommandFeedbackIfConfirmed",
                    new Class<?>[]{JSONObject.class, JSONObject.class}, sent, response);
            JSONArray after = new JSONArray(RuntimeEnvironment.getApplication()
                    .getSharedPreferences(PREFS, 0).getString(FEEDBACK_KEY, "[]"));
            assertEquals(1, after.length());
            assertEquals("succeeded", after.getJSONObject(0).getString("status"));
            assertEquals(200L, after.getJSONObject(0).getLong("updated_at"));
        } finally {
            destroyService(controller);
        }
    }

    @Test
    public void receivedCommandAfterServiceRestartRemainsEligibleForDispatch() throws Exception {
        ServiceController<TrackingService> first = null;
        ServiceController<TrackingService> recovered = null;
        try {
            first = createService();
            invoke(first.get(), "recordCommandFeedback",
                    new Class<?>[]{String.class, String.class, String.class, String.class},
                    "wp4b-received-restart", "unsupported_test_action", "received", "received before crash");
            destroyService(first);
            first = null;

            recovered = createService();
            invoke(recovered.get(), "parseResponse", new Class<?>[]{JSONObject.class},
                    pendingResponse("wp4b-received-restart", "unsupported_test_action"));
            String status = (String) invoke(recovered.get(), "getCommandFeedbackStatus",
                    new Class<?>[]{String.class}, "wp4b-received-restart");
            @SuppressWarnings("unchecked")
            Set<String> executed = (Set<String>) invoke(recovered.get(), "loadExecutedCmdIds",
                    new Class<?>[]{});
            assertEquals("received is nonterminal and must reach the dispatch attempt", "retry_wait", status);
            assertTrue("an unaccepted attempt must not be marked executed",
                    !executed.contains("wp4b-received-restart"));
        } finally {
            destroyService(first);
            destroyService(recovered);
        }
    }

    @Test
    public void acceptedCommandWithPersistedExecutedIdSurvivesLostResponseWithoutRedispatch() throws Exception {
        ServiceController<TrackingService> first = null;
        ServiceController<TrackingService> recovered = null;
        try {
            first = createService();
            SharedPreferences prefs = RuntimeEnvironment.getApplication()
                    .getSharedPreferences(PREFS, 0);
            String commandId = "wp4b-accepted-executed-response-lost";
            invoke(first.get(), "recordCommandFeedback",
                    new Class<?>[]{String.class, String.class, String.class, String.class},
                    commandId, "unsupported_test_action", "accepted", "accepted before response loss");
            prefs.edit().putString(EXECUTED_KEY, new JSONArray().put(commandId).toString()).commit();
            destroyService(first);
            first = null;

            recovered = createService();
            invoke(recovered.get(), "parseResponse", new Class<?>[]{JSONObject.class},
                    pendingResponse(commandId, "unsupported_test_action"));
            String status = (String) invoke(recovered.get(), "getCommandFeedbackStatus",
                    new Class<?>[]{String.class}, commandId);
            @SuppressWarnings("unchecked")
            Set<String> executed = (Set<String>) invoke(recovered.get(), "loadExecutedCmdIds",
                    new Class<?>[]{});
            assertEquals("persisted accepted receipt must remain unchanged", "accepted", status);
            assertTrue("persisted legacy executed ID must suppress redispatch",
                    executed.contains(commandId));
        } finally {
            destroyService(first);
            destroyService(recovered);
        }
    }

}
