package com.example.devicefinder;

import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceListenerLifecycleSeamTest {

    public static class InjectableService extends TrackingService {
        Thread observedThread;
        Runnable observedRetry;
        long observedDelayMs;
        RuntimeException injectedStartFailure;
        boolean failAttach;
        boolean changeGenerationBeforeStartFailure;
        int handoffRequests;

        @Override
        void startLanChatListenerThread(Thread listenerThread) {
            observedThread = listenerThread;
            if (changeGenerationBeforeStartFailure) {
                changeGenerationBeforeStartFailure = false;
                incrementListenerGeneration(this);
            }
            if (injectedStartFailure != null) throw injectedStartFailure;
            super.startLanChatListenerThread(listenerThread);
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
        boolean postLanChatListenerRetry(Runnable retryCallback, long delayMs) {
            observedRetry = retryCallback;
            observedDelayMs = delayMs;
            return true;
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

    private static void invokeStartRescueListener(TrackingService service) {
        // Exercise the production legacy-admission path with a valid LAN identity.
        // Without this fixture, the service's cold-start null fingerprint fails in
        // LanChatListenerKey before any lifecycle branch under test is reached.
        setField(service, "wifiLanFingerprint", "robolectric-primary-path");
        try {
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
        } finally {
            controller.destroy();
        }
    }

}
