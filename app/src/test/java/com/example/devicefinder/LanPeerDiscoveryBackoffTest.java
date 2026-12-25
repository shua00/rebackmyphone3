package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

// TS 2026-12-25 P19: pure policy, isolation, atomicity and reservation lifecycle coverage.
public class LanPeerDiscoveryBackoffTest {
    @Test public void retryDelayIncreasesAndCapsAtFifteenMinutes() {
        assertEquals(60_000L, LanPeerDiscoveryBackoff.retryDelayMs(1));
        assertEquals(300_000L, LanPeerDiscoveryBackoff.retryDelayMs(2));
        assertEquals(900_000L, LanPeerDiscoveryBackoff.retryDelayMs(3));
        assertEquals(900_000L, LanPeerDiscoveryBackoff.retryDelayMs(99));
    }

    @Test public void peerStateIsolatedAndVerifiedRecoveryResetsOnlyThatPeer() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.recordMissIfDue("A", 10_000L));
        assertTrue(state.recordMissIfDue("B", 10_000L));
        state.recordVerified("A");
        assertTrue(state.isDue("A", 10_001L));
        assertFalse(state.isDue("B", 10_001L));
        assertEquals(1, state.consecutiveMisses("B"));
    }

    @Test public void reservationDoesNotCountAsMissAndOnlyItsTokenCanRollback() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.reserve("A", "token-1", 1_000L));
        assertFalse(state.reserve("A", "token-2", 1_000L));
        assertEquals(0, state.consecutiveMisses("A"));
        assertFalse(state.release("A", "stale-token"));
        assertTrue(state.release("A", "token-1"));
        assertTrue(state.isDue("A", 1_001L));
    }

    @Test public void confirmedTimeoutConsumesReservationAndStartsCooldown() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.reserve("A", "token-1", 1_000L));
        assertTrue(state.confirmMiss("A", "token-1", 2_000L));
        assertEquals(1, state.consecutiveMisses("A"));
        assertFalse(state.isDue("A", 61_999L));
        assertTrue(state.isDue("A", 62_000L));
        assertFalse(state.confirmMiss("A", "token-1", 62_000L));
    }

    @Test public void staleReservationCannotReleaseOrConsumeNewerReservation() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.reserve("A", "old", 1_000L));
        assertTrue(state.release("A", "old"));
        assertTrue(state.reserve("A", "new", 1_001L));
        assertFalse(state.confirmMiss("A", "old", 2_000L));
        assertFalse(state.release("A", "old"));
        assertEquals(0, state.consecutiveMisses("A"));
        assertTrue(state.confirmMiss("A", "new", 3_000L));
        assertEquals(1, state.consecutiveMisses("A"));
    }

    @Test public void concurrentMissCompletionsAdvanceOnlyOncePerWindow() throws Exception {
        final LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        final java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(8);
        final java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicInteger wins = new java.util.concurrent.atomic.AtomicInteger();
        java.util.List<Thread> threads = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Thread t = new Thread(() -> {
                ready.countDown();
                try { start.await(); } catch (InterruptedException e) {
                    Thread.currentThread().interrupt(); return;
                }
                if (state.recordMissIfDue("A", 5_000L)) wins.incrementAndGet();
            });
            threads.add(t); t.start();
        }
        ready.await(); start.countDown();
        for (Thread t : threads) t.join();
        assertEquals(1, wins.get());
        assertEquals(1, state.consecutiveMisses("A"));
    }

    @Test public void pathInvalidationClearsStateAndReservations() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.reserve("A", "token", 1_000L));
        assertTrue(state.recordMissIfDue("B", 1_000L));
        state.clear();
        assertTrue(state.isDue("A", 1_001L));
        assertTrue(state.isDue("B", 1_001L));
        assertEquals(0, state.size());
    }

    @Test public void deadlineSaturatesAtLongMaxValue() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.recordMissIfDue("A", Long.MAX_VALUE - 100L));
        assertEquals(Long.MAX_VALUE, state.deadlineElapsedMs("A"));
        assertFalse(state.isDue("A", Long.MAX_VALUE - 1L));
        assertTrue(state.isDue("A", Long.MAX_VALUE));
    }

    @Test public void globalEmptyRecipientScopeIsIndependent() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.recordMissIfDue(LanPeerDiscoveryBackoff.GLOBAL_SCOPE, 1_000L));
        assertFalse(state.isDue(LanPeerDiscoveryBackoff.GLOBAL_SCOPE, 2_000L));
        assertTrue(state.isDue("A", 2_000L));
    }

    @Test public void repeatedPeerMissesAdvanceThroughSixtyThreeHundredAndNineHundredSeconds() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.recordMissIfDue("A", 10_000L));
        assertFalse(state.recordMissIfDue("A", 69_999L));
        assertTrue(state.recordMissIfDue("A", 70_000L));
        assertFalse(state.recordMissIfDue("A", 369_999L));
        assertTrue(state.recordMissIfDue("A", 370_000L));
        assertFalse(state.recordMissIfDue("A", 1_269_999L));
        assertTrue(state.isDue("A", 1_270_000L));
        assertEquals(3, state.consecutiveMisses("A"));
    }

    @Test public void authenticatedGlobalDiscoveryResponseResetsOnlyGlobalScope() {
        LanPeerDiscoveryBackoff state = new LanPeerDiscoveryBackoff();
        assertTrue(state.recordMissIfDue(LanPeerDiscoveryBackoff.GLOBAL_SCOPE, 1_000L));
        assertTrue(state.recordMissIfDue("A", 1_000L));
        state.recordVerified(LanPeerDiscoveryBackoff.GLOBAL_SCOPE);
        assertTrue(state.isDue(LanPeerDiscoveryBackoff.GLOBAL_SCOPE, 1_001L));
        assertFalse(state.isDue("A", 1_001L));
    }
}
