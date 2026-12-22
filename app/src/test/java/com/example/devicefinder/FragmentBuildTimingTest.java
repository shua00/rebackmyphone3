package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;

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
}
