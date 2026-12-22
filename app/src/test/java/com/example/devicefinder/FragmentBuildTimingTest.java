package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNull;

public class FragmentBuildTimingTest {
    @Test
    public void separatesThreadCpuSleepAndAwakeNonCurrentTime() {
        long[] actual = TrackingService.calculateFragmentBuildTiming(
                120_000L, 119_000L, 1_000_000_000L, 3_000_000_000L);
        assertArrayEquals(new long[] {2_000L, 1_000L, 117_000L}, actual);
    }

    @Test
    public void marksUnavailableCpuReadingsAsMinusOne() {
        assertArrayEquals(new long[] {-1L, 1_000L, -1L},
                TrackingService.calculateFragmentBuildTiming(
                        120_000L, 119_000L, -1L, 3_000_000_000L));
    }

    @Test
    public void rejectsCpuCounterThatMovesBackwards() {
        assertArrayEquals(new long[] {-1L, 1_000L, -1L},
                TrackingService.calculateFragmentBuildTiming(
                        120_000L, 119_000L, 3_000_000_000L, 2_000_000_000L));
    }

    @Test
    public void clampsNegativeDurationsAndAwakeRemainder() {
        assertArrayEquals(new long[] {0L, 0L, 0L},
                TrackingService.calculateFragmentBuildTiming(
                        -10L, -20L, 10L, 10L));
        assertArrayEquals(new long[] {5L, 8L, 0L},
                TrackingService.calculateFragmentBuildTiming(
                        10L, 2L, 0L, 5_000_000L));
    }

    @Test
    public void powerSnapshotFailureDoesNotEscapeIntoBuildPath() {
        assertEquals("unavailable",
                TrackingService.safeCaptureLanPowerDiagnosticSnapshot(
                        () -> { throw new IllegalStateException("snapshot unavailable"); }));
        assertEquals("unavailable",
                TrackingService.safeCaptureLanPowerDiagnosticSnapshot(() -> null));
    }

    @Test
    public void timingLogContractContainsAllRequiredFields() {
        String fields = TrackingService.formatFragmentBuildTimingFields(
                120_000L, 119_000L, 1_000_000_000L, 3_000_000_000L,
                "LanChat-Immediate", 42L,
                "screenOn=true deviceIdle=false cpuWakeLockHeld=false",
                "screenOn=false deviceIdle=true cpuWakeLockHeld=false");
        assertTrue(fields.contains("elapsedMs=120000"));
        assertTrue(fields.contains("uptimeMs=119000"));
        assertTrue(fields.contains("threadCpuMs=2000"));
        assertTrue(fields.contains("sleepApproxMs=1000"));
        assertTrue(fields.contains("awakeNonCurrentThreadMs=117000"));
        assertTrue(fields.contains("threadName=LanChat-Immediate"));
        assertTrue(fields.contains("threadId=42"));
        assertTrue(fields.contains("powerStart={screenOn=true"));
        assertTrue(fields.contains("powerEnd={screenOn=false"));
    }

    private static final class FakeWakeLock implements LanChatBuildWakeLockGuard.Lock {
        final java.util.concurrent.atomic.AtomicBoolean held =
                new java.util.concurrent.atomic.AtomicBoolean();
        final java.util.concurrent.atomic.AtomicInteger acquireCount =
                new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger releaseCount =
                new java.util.concurrent.atomic.AtomicInteger();
        volatile long timeoutMs;

        @Override public void acquire(long timeout) {
            timeoutMs = timeout;
            acquireCount.incrementAndGet();
            held.set(true);
        }
        @Override public boolean isHeld() { return held.get(); }
        @Override public void release() {
            releaseCount.incrementAndGet();
            held.set(false);
        }
    }

    @Test
    public void wakeLockIsAcquiredAndReleasedAroundSuccessfulBuild() throws Exception {
        FakeWakeLock lock = new FakeWakeLock();
        String result = LanChatBuildWakeLockGuard.run(() -> lock, () -> {
            assertTrue(lock.held.get());
            return "built";
        }, ignored -> { });
        assertEquals("built", result);
        assertEquals(1, lock.acquireCount.get());
        assertEquals(1, lock.releaseCount.get());
        assertEquals(60_000L, lock.timeoutMs);
        assertTrue(!lock.held.get());
    }

    @Test
    public void wakeLockIsReleasedWhenFragmentBuildThrows() {
        FakeWakeLock lock = new FakeWakeLock();
        try {
            LanChatBuildWakeLockGuard.run(() -> lock, () -> {
                throw new IllegalStateException("build failed");
            }, ignored -> { });
            throw new AssertionError("expected build failure");
        } catch (IllegalStateException expected) {
            assertEquals("build failed", expected.getMessage());
        } catch (Exception unexpected) {
            throw new AssertionError(unexpected);
        }
        assertEquals(1, lock.releaseCount.get());
        assertTrue(!lock.held.get());
    }

    @Test
    public void wakeLockAcquireFailureDoesNotBlockFragmentBuild() throws Exception {
        java.util.concurrent.atomic.AtomicInteger diagnostics =
                new java.util.concurrent.atomic.AtomicInteger();
        String result = LanChatBuildWakeLockGuard.run(() -> new LanChatBuildWakeLockGuard.Lock() {
            @Override public void acquire(long timeoutMs) {
                throw new IllegalStateException("power unavailable");
            }
            @Override public boolean isHeld() { return false; }
            @Override public void release() { throw new AssertionError("must not release failed acquire"); }
        }, () -> "still-built", ignored -> diagnostics.incrementAndGet());
        assertEquals("still-built", result);
        assertEquals(1, diagnostics.get());
    }

    @Test
    public void concurrentBuildsOwnIndependentWakeLocks() throws Exception {
        java.util.concurrent.ConcurrentHashMap<Integer, FakeWakeLock> locks =
                new java.util.concurrent.ConcurrentHashMap<>();
        java.util.concurrent.CountDownLatch bothEntered =
                new java.util.concurrent.CountDownLatch(2);
        java.util.concurrent.CountDownLatch finishFirst =
                new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch finishSecond =
                new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger sequence =
                new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<Throwable> failure =
                new java.util.concurrent.atomic.AtomicReference<>();

        Runnable worker = () -> {
            int index = sequence.getAndIncrement();
            try {
                LanChatBuildWakeLockGuard.run(() -> {
                    FakeWakeLock lock = new FakeWakeLock();
                    locks.put(index, lock);
                    return lock;
                }, () -> {
                    bothEntered.countDown();
                    java.util.concurrent.CountDownLatch finish =
                            index == 0 ? finishFirst : finishSecond;
                    if (!finish.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                        throw new IllegalStateException("test release timeout");
                    }
                    return null;
                }, ignored -> { });
            } catch (Throwable error) {
                failure.compareAndSet(null, error);
            }
        };

        Thread first = new Thread(worker, "fragment-build-test-1");
        Thread second = new Thread(worker, "fragment-build-test-2");
        first.start();
        second.start();
        assertTrue("both builds should enter", bothEntered.await(5,
                java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(2, locks.size());
        assertTrue(locks.get(0).held.get());
        assertTrue(locks.get(1).held.get());

        finishFirst.countDown();
        first.join(5_000L);
        assertTrue(!first.isAlive());
        assertEquals(1, locks.get(0).releaseCount.get());
        assertTrue("finishing one build must not release the other",
                locks.get(1).held.get());
        assertEquals(0, locks.get(1).releaseCount.get());

        finishSecond.countDown();
        second.join(5_000L);
        assertTrue(!second.isAlive());
        assertEquals(1, locks.get(1).releaseCount.get());
        assertNull(failure.get());
    }

    @Test
    public void timedOutWakeLockIsNotReleasedTwice() throws Exception {
        FakeWakeLock lock = new FakeWakeLock();
        LanChatBuildWakeLockGuard.run(() -> lock, () -> {
            lock.held.set(false); // Simulate Android's acquire(timeout) expiry.
            return null;
        }, ignored -> { });
        assertEquals(0, lock.releaseCount.get());
    }

    @Test
    public void missingWakeLockAndDiagnosticFailureDoNotBlockBuild() throws Exception {
        assertEquals("built", LanChatBuildWakeLockGuard.run(() -> null,
                () -> "built", ignored -> { throw new IllegalStateException("logger failed"); }));
    }
}
