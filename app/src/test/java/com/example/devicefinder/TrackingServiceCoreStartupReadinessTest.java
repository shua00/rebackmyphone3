package com.example.devicefinder;

import android.content.SharedPreferences;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceCoreStartupReadinessTest {
    private static Field field(Class<?> type, String name) throws Exception {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException missingHere) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object value(Object target, String name) throws Exception {
        return field(target.getClass(), name).get(target);
    }

    private static void joinStartup(TrackingService service) throws Exception {
        Thread worker = (Thread) value(service, "startupThread");
        if (worker != null) {
            worker.join(10000L);
            assertFalse("startup worker must settle within the bounded test window", worker.isAlive());
        }
    }

    public static class FailingStageService extends TrackingService {
        final CountDownLatch failedAtStage = new CountDownLatch(1);

        @Override
        void onStartupStageTransition(String stage) {
            if ("LOCATION_AND_NETWORK_OBSERVERS".equals(stage)) {
                failedAtStage.countDown();
                throw new IllegalStateException("F66 injected startup-stage failure");
            }
        }
    }

    public static class BlockingStageService extends TrackingService {
        final CountDownLatch stageEntered = new CountDownLatch(1);
        final CountDownLatch allowStage = new CountDownLatch(1);

        @Override
        void onStartupStageTransition(String stage) {
            if ("POWER_AND_NETWORK_RESOURCES".equals(stage)) {
                stageEntered.countDown();
                try {
                    if (!allowStage.await(5L, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("test stage barrier timed out");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("test stage barrier interrupted", interrupted);
                }
            }
        }
    }

    public static class NoLanPathStartupService extends TrackingService {
        @Override
        void onStartupStageTransition(String stage) {
            if ("READY_GATES".equals(stage)) {
                try {
                    field(TrackingService.class, "lanListenerState")
                            .set(this, "UNAVAILABLE_NO_PATH");
                    field(TrackingService.class, "lanListenerReady").setBoolean(this, false);
                } catch (Exception failure) {
                    throw new AssertionError(failure);
                }
            }
        }
    }

    @Test
    public void failedStageIsPersistedAndRetryBudgetIsFinite() throws Exception {
        ServiceController<FailingStageService> controller =
                Robolectric.buildService(FailingStageService.class).create();
        FailingStageService service = controller.get();
        assertTrue("the injected stage must be reached",
                service.failedAtStage.await(5L, TimeUnit.SECONDS));
        joinStartup(service);

        SharedPreferences prefs = service.getSharedPreferences("device_finder_prefs", 0);
        assertEquals("LOCATION_AND_NETWORK_OBSERVERS",
                prefs.getString("startup_stage_v1", ""));
        assertEquals("FAILED", prefs.getString("startup_outcome_v1", ""));
        assertTrue(prefs.getString("startup_failure_v1", "").contains("F66 injected"));
        assertEquals(1, prefs.getInt("startup_attempts_v1", 0));
        assertFalse((Boolean) value(service, "startupReady"));

        assertTrue(TrackingService.shouldRetryStartupInitialization(
                false, false, false, 1, 2, "FAILED"));
        assertFalse("the per-Service retry budget must stop after one recovery attempt",
                TrackingService.shouldRetryStartupInitialization(
                        false, false, false, 2, 2, "FAILED"));
        assertFalse(TrackingService.shouldRetryStartupInitialization(
                true, false, false, 1, 2, "FAILED"));

        Method selfHeal = TrackingService.class.getDeclaredMethod("selfHeal");
        selfHeal.setAccessible(true);
        selfHeal.invoke(service); // Existing self-heal wake is the only retry trigger.
        joinStartup(service);
        assertEquals(2, ((Integer) value(service, "startupAttemptCount")).intValue());
        Thread secondWorker = (Thread) value(service, "startupThread");
        selfHeal.invoke(service);
        assertSame("exhausted retry budget must not start a third startup worker",
                secondWorker, value(service, "startupThread"));
        assertEquals(2, ((Integer) value(service, "startupAttemptCount")).intValue());
        assertEquals(2, prefs.getInt("startup_attempts_v1", 0));
        controller.destroy();
    }

    @Test
    public void fullStartupWorkerCanReachCoreReadyWithoutLanReady() throws Exception {
        ServiceController<NoLanPathStartupService> controller =
                Robolectric.buildService(NoLanPathStartupService.class).create();
        NoLanPathStartupService service = controller.get();
        joinStartup(service);

        assertTrue("Core READY is published only after startup gates pass",
                (Boolean) value(service, "startupReady"));
        assertEquals("READY", value(service, "startupOutcome"));
        assertEquals("UNAVAILABLE_NO_PATH", value(service, "lanListenerState"));
        assertFalse("Core READY must not promote LAN Listener readiness",
                (Boolean) value(service, "lanListenerReady"));
        SharedPreferences prefs = service.getSharedPreferences("device_finder_prefs", 0);
        assertEquals("READY", prefs.getString("startup_stage_v1", ""));
        assertEquals("READY", prefs.getString("startup_outcome_v1", ""));
        assertEquals(value(service, "serviceInstanceId"),
                prefs.getString("startup_instance_v1", ""));
        assertTrue(prefs.getLong("startup_updated_at_v1", 0L) > 0L);
        controller.destroy();
    }

    @Test
    public void selfHealWakesDuringStartupCoalesceWithoutStartingAnotherWorker() throws Exception {
        ServiceController<BlockingStageService> controller =
                Robolectric.buildService(BlockingStageService.class).create();
        BlockingStageService service = controller.get();
        assertTrue(service.stageEntered.await(5L, TimeUnit.SECONDS));
        Thread original = (Thread) value(service, "startupThread");

        Method selfHeal = TrackingService.class.getDeclaredMethod("selfHeal");
        selfHeal.setAccessible(true);
        selfHeal.invoke(service);
        selfHeal.invoke(service);

        assertSame("self-heal must defer rather than create a parallel startup worker",
                original, value(service, "startupThread"));
        assertTrue((Boolean) value(service, "startupWorkerRunning"));
        java.util.concurrent.atomic.AtomicBoolean pending =
                (java.util.concurrent.atomic.AtomicBoolean) value(service, "selfHealPendingDuringStartup");
        assertTrue(pending.get());

        service.allowStage.countDown();
        joinStartup(service);
        controller.destroy();
    }

    @Test
    public void replacementServiceArchivesInterruptedStartupState() throws Exception {
        SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences("device_finder_prefs", 0);
        prefs.edit()
                .putString("startup_instance_v1", "prior-service-instance")
                .putString("startup_stage_v1", "NETWORK_OBSERVERS")
                .putString("startup_outcome_v1", "RUNNING")
                .putString("startup_failure_v1", "")
                .putLong("startup_updated_at_v1", 12345L)
                .apply();

        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        assertEquals("NETWORK_OBSERVERS", prefs.getString("startup_previous_stage_v1", ""));
        assertEquals("INTERRUPTED", prefs.getString("startup_previous_outcome_v1", ""));
        assertEquals("Previous Service instance ended before READY",
                prefs.getString("startup_previous_failure_v1", ""));
        assertEquals(12345L, prefs.getLong("startup_previous_updated_at_v1", 0L));
        controller.destroy();
    }

    @Test
    public void ownerHandoffAndPersistedWriteShareOneProcessLock() throws Exception {
        ServiceController<TrackingService> firstController =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService oldService = firstController.get();
        Thread oldWorker = (Thread) value(oldService, "startupThread");
        if (oldWorker != null) {
            oldWorker.interrupt();
            oldWorker.join(2000L);
        }

        Field processLockField = field(TrackingService.class, "STARTUP_STATE_PROCESS_LOCK");
        Object processLock = processLockField.get(null);
        Field activeOwnerField = field(TrackingService.class, "activeStartupServiceInstanceId");
        Field instanceField = field(TrackingService.class, "serviceInstanceId");
        String oldId = (String) instanceField.get(oldService);

        ServiceController<TrackingService> newController =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService newService = newController.get();
        Thread newWorker = (Thread) value(newService, "startupThread");
        if (newWorker != null) {
            newWorker.interrupt();
            newWorker.join(2000L);
        }
        String newId = (String) instanceField.get(newService);

        Method persist = TrackingService.class.getDeclaredMethod("persistStartupStateLocked");
        persist.setAccessible(true);
        CountDownLatch writerStarted = new CountDownLatch(1);
        Thread staleWriter;
        synchronized (processLock) {
            activeOwnerField.set(null, oldId);
            staleWriter = new Thread(() -> {
                writerStarted.countDown();
                try {
                    persist.invoke(oldService);
                } catch (Exception failure) {
                    throw new AssertionError(failure);
                }
            });
            staleWriter.start();
            assertTrue(writerStarted.await(2L, TimeUnit.SECONDS));
            // Owner handoff linearizes while holding the same lock; the old writer
            // cannot pass its owner check and commit across this handoff.
            activeOwnerField.set(null, newId);
        }
        staleWriter.join(3000L);
        assertFalse(staleWriter.isAlive());

        field(TrackingService.class, "startupStage").set(newService, "READY");
        field(TrackingService.class, "startupOutcome").set(newService, "READY");
        persist.invoke(newService);
        SharedPreferences prefs = newService.getSharedPreferences("device_finder_prefs", 0);
        assertEquals("replacement Service must remain the persisted state owner",
                newId, prefs.getString("startup_instance_v1", ""));
        firstController.destroy();
        newController.destroy();
    }

 
    @Test
    public void previousServiceCannotStartRetryAfterReplacementTakesOwnership() throws Exception {
        ServiceController<TrackingService> oldController =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService oldService = oldController.get();
        Thread oldWorker = (Thread) value(oldService, "startupThread");
        if (oldWorker != null) {
            oldWorker.interrupt();
            oldWorker.join(5000L);
            assertFalse(oldWorker.isAlive());
        }
        int oldAttempts = ((Integer) value(oldService, "startupAttemptCount")).intValue();

        ServiceController<TrackingService> newController =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService newService = newController.get();
        Thread newWorker = (Thread) value(newService, "startupThread");
        if (newWorker != null) {
            newWorker.interrupt();
            newWorker.join(5000L);
            assertFalse(newWorker.isAlive());
        }

        Field processLockField = field(TrackingService.class, "STARTUP_STATE_PROCESS_LOCK");
        Object processLock = processLockField.get(null);
        Field activeOwnerField = field(TrackingService.class, "activeStartupServiceInstanceId");
        String oldId = (String) value(oldService, "serviceInstanceId");
        String newId = (String) value(newService, "serviceInstanceId");
        Method startWorker = TrackingService.class.getDeclaredMethod("startStartupInitializationWorker");
        startWorker.setAccessible(true);
        CountDownLatch starterEntered = new CountDownLatch(1);
        Thread staleStarter;

        synchronized (processLock) {
            activeOwnerField.set(null, oldId);
            staleStarter = new Thread(() -> {
                starterEntered.countDown();
                try {
                    startWorker.invoke(oldService);
                } catch (Exception failure) {
                    throw new AssertionError(failure);
                }
            });
            staleStarter.start();
            assertTrue(starterEntered.await(2L, TimeUnit.SECONDS));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (staleStarter.getState() != Thread.State.BLOCKED
                    && System.nanoTime() < deadline) {
                Thread.yield();
            }
            assertEquals("startup admission must wait behind the owner-handoff lock",
                    Thread.State.BLOCKED, staleStarter.getState());
            activeOwnerField.set(null, newId);
        }

        staleStarter.join(3000L);
        assertFalse(staleStarter.isAlive());
        assertSame("a replaced Service must not create a second startup worker",
                oldWorker, value(oldService, "startupThread"));
        assertEquals(oldAttempts,
                ((Integer) value(oldService, "startupAttemptCount")).intValue());
        oldController.destroy();
        newController.destroy();
    }

    @Test
    public void destroyedServiceCannotBeRewrittenByUnwindingStartupWorker() throws Exception {
        ServiceController<BlockingStageService> controller =
                Robolectric.buildService(BlockingStageService.class).create();
        BlockingStageService service = controller.get();
        assertTrue(service.stageEntered.await(5L, TimeUnit.SECONDS));
        Thread worker = (Thread) value(service, "startupThread");

        controller.destroy();
        if (worker != null) {
            worker.join(5000L);
            assertFalse("destroyed startup worker must settle", worker.isAlive());
        }

        assertFalse((Boolean) value(service, "startupReady"));
        assertEquals("DESTROYED", value(service, "startupStage"));
        assertEquals("DESTROYED", value(service, "startupOutcome"));
        SharedPreferences prefs = service.getSharedPreferences("device_finder_prefs", 0);
        assertEquals("DESTROYED", prefs.getString("startup_stage_v1", ""));
        assertEquals("DESTROYED", prefs.getString("startup_outcome_v1", ""));
    }
}