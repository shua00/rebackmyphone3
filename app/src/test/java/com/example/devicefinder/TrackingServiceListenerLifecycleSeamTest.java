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

        @Override
        void startLanChatListenerThread(Thread listenerThread) {
            observedThread = listenerThread;
            if (injectedStartFailure != null) throw injectedStartFailure;
            super.startLanChatListenerThread(listenerThread);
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
            assertFalse(worker.isAlive());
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

}
