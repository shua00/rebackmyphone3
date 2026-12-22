package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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
        assertArrayEquals(new long[] {5L, 0L, 0L},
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
}
