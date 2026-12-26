package com.example.devicefinder;

import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceListenerLifecycleSeamTest {

    public static class InjectableService extends TrackingService {
        Thread observedThread;
        int startCount;
        Runnable observedRetry;
        long observedDelayMs;
        final List<Runnable> observedRetries = new ArrayList<>();
        final List<Long> observedDelays = new ArrayList<>();
        boolean rejectRetryPost;
        RuntimeException injectedStartFailure;
        boolean failAttach;
        boolean changeGenerationBeforeStartFailure;
        boolean injectRetryAfterFirstCancel;
        int handoffRequests;

        @Override
        void startLanChatListenerThread(Thread listenerThread) {
            observedThread = listenerThread;
            startCount++;
            if (changeGenerationBeforeStartFailure) {
                changeGenerationBeforeStartFailure = false;
                incrementListenerGeneration(this);
            }
            if (injectedStartFailure != null) throw injectedStartFailure;
            // Lifecycle seam tests exercise admission/ownership without starting a socket worker.
        }

        @Override
        boolean attachLanChatListenerThread(LanChatListenerInstance instance, Thread listenerThread) {
            if (failAttach) {
                if (changeGenerationBeforeStartFailure) {
                    changeGenerationBeforeStartFailure = false;
                    incrementListenerGeneration(this);
                }
                return false;
            }
            return super.attachLanChatListenerThread(instance, listenerThread);
        }

        @Override
        void requestLanChatListenerHandoff() {
            handoffRequests++;
        }

        @Override
        void cancelLanChatListenerRetry() {
            super.cancelLanChatListenerRetry();
            if (injectRetryAfterFirstCancel) {
                injectRetryAfterFirstCancel = false;
                scheduleLanChatListenerRetry(1000L);
            }
        }

        @Override
        boolean postLanChatListenerRetry(Runnable retryCallback, long delayMs) {
            observedRetry = retryCallback;
            observedDelayMs = delayMs;
            observedRetries.add(retryCallback);
            observedDelays.add(delayMs);
            return !rejectRetryPost;
        }
    }

    @Test
    public void defaultThreadSeamStartsTheSuppliedThread() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        CountDownLatch ran = new CountDownLatch(1);
        Thread worker = new Thread(ran::countDown, "listener-seam-default-thread");
        try {
            service.startLanChatListenerThread(worker);
            assertTrue("default seam must start the supplied worker",
                    ran.await(5, TimeUnit.SECONDS));
            worker.join(1000L);
            assertFalse("worker must terminate after its task completes", worker.isAlive());
        } finally {
            worker.join(1000L);
            controller.destroy();
        }
    }

    @Test
    public void threadStartFailureCanBeInjectedWithoutChangingDefaultBehavior() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        Thread worker = new Thread(() -> { }, "listener-seam-injected-failure");
        RuntimeException expected = new IllegalStateException("deterministic start failure");
        service.injectedStartFailure = expected;
        try {
            try {
                service.startLanChatListenerThread(worker);
                fail("injected start failure must be propagated");
            } catch (RuntimeException actual) {
                assertSame(expected, actual);
            }
            assertSame("the seam must receive the exact production worker", worker,
                    service.observedThread);
            assertFalse("injected failure must not start the worker", worker.isAlive());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void defaultRetrySeamUsesTheMainHandlerDelayQueue() {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        AtomicBoolean ran = new AtomicBoolean(false);
        try {
            assertTrue(service.postLanChatListenerRetry(() -> ran.set(true), 500L));
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(499, TimeUnit.MILLISECONDS);
            assertFalse("retry must not run before its requested delay", ran.get());
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.MILLISECONDS);
            assertTrue("retry must run at its requested delay", ran.get());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void retryCallbackAndDelayCanBeCapturedDeterministically() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        AtomicBoolean ran = new AtomicBoolean(false);
        Runnable callback = () -> ran.set(true);
        try {
            assertTrue(service.postLanChatListenerRetry(callback, 1234L));
            assertSame("scheduler seam must expose the exact callback", callback,
                    service.observedRetry);
            assertEquals(1234L, service.observedDelayMs);
            assertFalse(ran.get());
            service.observedRetry.run();
            assertTrue(ran.get());
        } finally {
            controller.destroy();
        }
    }


    @Test
    public void sameGenerationThreadStartFailureSelectsBoundedBackoff() {
        assertEquals(TrackingService.PrimaryListenerStartRecovery.BACKOFF_RETRY,
                TrackingService.classifyPrimaryListenerStartRecovery(
                        false, false, 7L, 7L, true));
    }

    @Test
    public void changedGenerationWinsOverRevocationStopAndSelectsHandoff() {
        assertEquals(TrackingService.PrimaryListenerStartRecovery.HANDOFF,
                TrackingService.classifyPrimaryListenerStartRecovery(
                        false, true, 7L, 8L, true));
    }

    @Test
    public void destroyedServiceNeverSchedulesRecovery() {
        assertEquals(TrackingService.PrimaryListenerStartRecovery.NONE,
                TrackingService.classifyPrimaryListenerStartRecovery(
                        true, false, 7L, 8L, true));
    }

    @Test
    public void sameGenerationIntentionalStopDoesNotConsumeFailureBudget() {
        assertEquals(TrackingService.PrimaryListenerStartRecovery.NONE,
                TrackingService.classifyPrimaryListenerStartRecovery(
                        false, true, 7L, 7L, true));
    }

    @Test
    public void preStartAdmissionLossOnlyHandsOffWhenGenerationChanged() {
        assertEquals(TrackingService.PrimaryListenerStartRecovery.HANDOFF,
                TrackingService.classifyPrimaryListenerStartRecovery(
                        false, false, 7L, 8L, false));
        assertEquals(TrackingService.PrimaryListenerStartRecovery.NONE,
                TrackingService.classifyPrimaryListenerStartRecovery(
                        false, false, 7L, 7L, false));
    }

    @Test
    public void successfulAdmissionCancelsRetryPostedBetweenInitialCancelAndPublication() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        service.injectRetryAfterFirstCancel = true;
        try {
            invokeStartRescueListener(service);
            Runnable racedRetry = service.observedRetries.get(0);

            assertTrue((Boolean) field(service, "isListeningForRescue"));
            assertNotNull(service.observedThread);
            assertNull("successful admission must cancel a retry posted during its publication window",
                    field(service, "pendingLanChatListenerRetry"));
            racedRetry.run();
            assertEquals(0, service.handoffRequests);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void onlyOneRetryRemainsAuthoritativeAndDequeuedStaleCallbackIsInert() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        try {
            service.scheduleLanChatListenerRetry(1000L);
            Runnable first = service.observedRetries.get(0);
            service.scheduleLanChatListenerRetry(2000L);
            Runnable replacement = service.observedRetries.get(1);

            assertNotSame(first, replacement);
            assertSame(replacement, field(service, "pendingLanChatListenerRetry"));
            first.run();
            assertEquals("a dequeued callback replaced by a newer retry must be inert",
                    0, service.handoffRequests);
            assertSame(replacement, field(service, "pendingLanChatListenerRetry"));

            replacement.run();
            assertEquals(1, service.handoffRequests);
            assertNull(field(service, "pendingLanChatListenerRetry"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void newListenerAdmissionCancelsOldRetryBeforeSchedulingItsOwnFailureRetry() throws Exception {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        try {
            // Settle Service startup before injecting the retry/admission interleaving.
            awaitStartup(service);
            service.injectedStartFailure = new IllegalStateException("replacement start failed");
            service.scheduleLanChatListenerRetry(1000L);
            Runnable stale = service.observedRetries.get(0);
            invokeStartRescueListener(service);
            Runnable current = service.observedRetries.get(1);

            assertNotSame(stale, current);
            assertSame(current, field(service, "pendingLanChatListenerRetry"));
            stale.run();
            assertEquals(0, service.handoffRequests);
            current.run();
            assertEquals(1, service.handoffRequests);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void serviceDestroyCancelsPendingRetryAndMakesDequeuedCallbackInert() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        service.scheduleLanChatListenerRetry(1000L);
        Runnable stale = service.observedRetries.get(0);
        controller.destroy();

        assertEquals("DESTROYED", field(service, "lanListenerState"));
        assertFalse((Boolean) field(service, "lanListenerReady"));
        assertEquals("DESTROYED", service.getSharedPreferences(
                "device_finder_prefs", android.content.Context.MODE_PRIVATE)
                .getString("lan_listener_state_v1", ""));
        stale.run();
        assertEquals(0, service.handoffRequests);
        assertNull(field(service, "pendingLanChatListenerRetry"));
    }

    @Test
    public void failedHandlerPostDoesNotLeaveAPhantomPendingRetry() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        service.rejectRetryPost = true;
        try {
            service.scheduleLanChatListenerRetry(1000L);
            Runnable rejected = service.observedRetries.get(0);
            assertNull(field(service, "pendingLanChatListenerRetry"));
            rejected.run();
            assertEquals(0, service.handoffRequests);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void retryIsNotScheduledWhilePrimaryListenerIsAlreadyActive() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        setField(service, "isListeningForRescue", true);
        try {
            service.scheduleLanChatListenerRetry(1000L);
            assertTrue(service.observedRetries.isEmpty());
            assertNull(field(service, "pendingLanChatListenerRetry"));
        } finally {
            controller.destroy();
        }
    }

    private static void incrementListenerGeneration(TrackingService service) {
        try {
            java.lang.reflect.Field field = TrackingService.class.getDeclaredField("lanSocketGeneration");
            field.setAccessible(true);
            ((java.util.concurrent.atomic.AtomicLong) field.get(service)).incrementAndGet();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    private static Object field(TrackingService service, String name) {
        try {
            java.lang.reflect.Field field = TrackingService.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(service);
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    private static void setField(TrackingService service, String name, Object value) {
        try {
            java.lang.reflect.Field field = TrackingService.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(service, value);
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    private static void awaitStartup(TrackingService service) throws Exception {
        Thread startup = (Thread) field(service, "startupThread");
        if (startup != null) {
            startup.join(5000L);
            assertFalse("service startup worker must finish before the event-wake fixture is installed",
                    startup.isAlive());
        }
    }

    private static void installSyntheticPrimaryPathPlan(TrackingService service) throws Exception {
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                "robolectric-primary", (Inet4Address) InetAddress.getByName("192.168.1.8"),
                24, (Inet4Address) InetAddress.getByName("192.168.1.255"));
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(
                LanTransferPathSet.select(Collections.<LanNetworkPath>emptyList(),
                        Collections.singletonList(path), Collections.<String>emptySet()));
        ((LanPathLifecycle) field(service, "lanPathLifecycle"))
                .reconcileCompletePlan(Collections.singletonList(path));
        setField(service, "lanChatListenerPathPlan", plan);
        setField(service, "lanChatPathPlanReady", true);
        setField(service, "wifiLanFingerprint", "robolectric-primary-path");
    }

    private static void invokeStartRescueListener(TrackingService service) {
        // Exercise the production primary admission path with a complete synthetic LAN plan.
        try {
            installSyntheticPrimaryPathPlan(service);
            java.lang.reflect.Method method = TrackingService.class.getDeclaredMethod("startRescueListener");
            method.setAccessible(true);
            method.invoke(service);
        } catch (java.lang.reflect.InvocationTargetException failure) {
            throw new AssertionError(failure.getCause());
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    @Test
    public void lanListenerReadinessStatesSeparatePathAvailabilityFromIngressHealth() {
        assertEquals("UNKNOWN", TrackingService.resolveLanListenerState(false, false, false, false));
        assertEquals("UNAVAILABLE_NO_PATH",
                TrackingService.resolveLanListenerState(true, false, false, false));
        assertEquals("STARTING", TrackingService.resolveLanListenerState(true, true, false, false));
        assertEquals("READY", TrackingService.resolveLanListenerState(true, true, true, false));
        assertEquals("DESTROYED", TrackingService.resolveLanListenerState(true, true, true, true));
    }

    @Test
    public void pathEventWakesAbsentPrimaryOnceAfterCompletePlanPublication() throws Exception {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        try {
            awaitStartup(service);
            installSyntheticPrimaryPathPlan(service);
            service.wakeAbsentPrimaryListenerAfterPathEvent("Wi-Fi fingerprint unchanged");
            assertEquals(1, service.startCount);
            assertTrue((Boolean) field(service, "isListeningForRescue"));
            assertEquals("STARTING", field(service, "lanListenerState"));
            assertFalse((Boolean) field(service, "lanListenerReady"));
            Thread admitted = service.observedThread;

            // A second network/hotspot event must not create a duplicate Listener.
            service.wakeAbsentPrimaryListenerAfterPathEvent("hotspot callback");
            assertEquals(1, service.startCount);
            assertSame(admitted, service.observedThread);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void pathEventDoesNotWakeBeforeReadinessOrForACompleteEmptyPlan() throws Exception {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        try {
            awaitStartup(service);
            setField(service, "lanChatPathPlanReady", false);
            setField(service, "lanChatListenerPathPlan", null);
            service.wakeAbsentPrimaryListenerAfterPathEvent("plan not ready");
            assertEquals(0, service.startCount);

            setField(service, "lanChatPathPlanReady", true);
            service.wakeAbsentPrimaryListenerAfterPathEvent("complete empty plan");
            assertEquals(0, service.startCount);
            java.lang.reflect.Method publishState = TrackingService.class.getDeclaredMethod(
                    "recordLanListenerStateForCurrentPlan", String.class);
            publishState.setAccessible(true);
            publishState.invoke(service, "complete empty plan");
            assertEquals("UNAVAILABLE_NO_PATH", field(service, "lanListenerState"));
            assertFalse((Boolean) field(service, "lanListenerReady"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void pathEventDoesNotBypassPendingFailureBackoff() throws Exception {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        try {
            awaitStartup(service);
            installSyntheticPrimaryPathPlan(service);
            service.scheduleLanChatListenerRetry(30_000L);
            Runnable scheduledRetry = service.observedRetry;
            assertNotNull(scheduledRetry);

            service.wakeAbsentPrimaryListenerAfterPathEvent("same-fingerprint network callback");
            assertEquals(0, service.startCount);
            assertSame(scheduledRetry, service.observedRetry);

            // The existing retry identity remains authoritative until its own callback fires.
            scheduledRetry.run();
            assertEquals(1, service.handoffRequests);
            assertEquals(0, service.startCount);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void sameGenerationStartFailureCleansOwnerAndSchedulesExactlyOneBackoff() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        service.injectedStartFailure = new IllegalStateException("start failed");
        try {
            invokeStartRescueListener(service);
            LanChatListenerRetryBackoff backoff =
                    (LanChatListenerRetryBackoff) field(service, "lanChatListenerRetryBackoff");
            assertEquals(1, backoff.failureCount());
            assertEquals(15_000L, service.observedDelayMs);
            assertNotNull(service.observedRetry);
            assertFalse((Boolean) field(service, "isListeningForRescue"));
            assertNull(field(service, "activeLanChatListenerInstance"));
            assertNull(field(service, "rescueListenerThread"));
            assertEquals("FAILED", field(service, "lanListenerState"));
            assertFalse((Boolean) field(service, "lanListenerReady"));
            assertEquals(0, service.handoffRequests);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void generationChangeDuringStartFailureHandsOffWithoutBackoff() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        service.injectedStartFailure = new IllegalStateException("stale generation");
        service.changeGenerationBeforeStartFailure = true;
        try {
            invokeStartRescueListener(service);
            LanChatListenerRetryBackoff backoff =
                    (LanChatListenerRetryBackoff) field(service, "lanChatListenerRetryBackoff");
            assertEquals(0, backoff.failureCount());
            assertNull(service.observedRetry);
            assertEquals(1, service.handoffRequests);
            assertFalse((Boolean) field(service, "isListeningForRescue"));
            assertNull(field(service, "activeLanChatListenerInstance"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void failedAttachReAdmitsOnlyWhenGenerationChanged() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        service.failAttach = true;
        service.changeGenerationBeforeStartFailure = true;
        try {
            invokeStartRescueListener(service);
            LanChatListenerRetryBackoff backoff =
                    (LanChatListenerRetryBackoff) field(service, "lanChatListenerRetryBackoff");
            assertEquals(0, backoff.failureCount());
            assertNull(service.observedRetry);
            assertEquals(1, service.handoffRequests);
            assertFalse((Boolean) field(service, "isListeningForRescue"));
            assertNull(field(service, "activeLanChatListenerInstance"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void sameGenerationFailedAttachDoesNotScheduleRestart() {
        ServiceController<InjectableService> controller =
                Robolectric.buildService(InjectableService.class).create();
        InjectableService service = controller.get();
        service.failAttach = true;
        try {
            invokeStartRescueListener(service);
            LanChatListenerRetryBackoff backoff =
                    (LanChatListenerRetryBackoff) field(service, "lanChatListenerRetryBackoff");
            assertEquals(0, backoff.failureCount());
            assertNull(service.observedRetry);
            assertEquals(0, service.handoffRequests);
            assertFalse((Boolean) field(service, "isListeningForRescue"));
            assertNull(field(service, "activeLanChatListenerInstance"));
            assertEquals("FAILED", field(service, "lanListenerState"));
            assertFalse((Boolean) field(service, "lanListenerReady"));
        } finally {
            controller.destroy();
        }
    }

}
