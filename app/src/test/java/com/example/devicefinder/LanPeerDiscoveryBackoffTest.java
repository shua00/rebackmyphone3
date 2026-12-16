package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanPeerDiscoveryBackoffTest {
    @Test public void missingPeerUsesOneMinuteThenFiveThenFifteenMinuteBackoff() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        long first = 10_000L;
        assertTrue(backoff.isDue("offline-peer", first));

        backoff.recordMiss("offline-peer", first);
        assertFalse(backoff.isDue("offline-peer", first + 59_999L));
        assertTrue(backoff.isDue("offline-peer", first + 60_000L));

        long second = first + 60_000L;
        backoff.recordMiss("offline-peer", second);
        assertFalse(backoff.isDue("offline-peer", second + 299_999L));
        assertTrue(backoff.isDue("offline-peer", second + 300_000L));

        long third = second + 300_000L;
        backoff.recordMiss("offline-peer", third);
        assertFalse(backoff.isDue("offline-peer", third + 899_999L));
        assertTrue(backoff.isDue("offline-peer", third + 900_000L));
        assertEquals(900_000L, LanPeerDiscoveryBackoff.retryDelayMs(99));
    }

    @Test public void onePeerRecoveryDoesNotResetAnotherPeersBackoff() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        backoff.recordMiss("offline-peer", 1_000L);
        backoff.recordMiss("other-peer", 1_000L);
        backoff.recordVerified("other-peer");
        assertFalse(backoff.isDue("offline-peer", 60_999L));
        assertTrue(backoff.isDue("other-peer", 1_001L));
    }

    @Test public void directedChallengeTimeoutUsesPeerBackoffUntilFreshAuthentication() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        long timeoutAt = 20_000L;

        // A directed challenge that receives no authenticated ACK records one peer miss.
        backoff.recordMiss("stale-endpoint-peer", timeoutAt);
        assertFalse(backoff.isDue("stale-endpoint-peer", timeoutAt + 59_999L));
        assertTrue(backoff.isDue("stale-endpoint-peer", timeoutAt + 60_000L));

        // A later authenticated route admission immediately reopens this peer only.
        backoff.recordVerified("stale-endpoint-peer");
        assertTrue(backoff.isDue("stale-endpoint-peer", timeoutAt + 1L));
    }

    @Test public void pathInvalidationClearsPeerBackoffAndAllowsImmediateReprobe() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        backoff.recordMiss("offline-peer", 5_000L);
        backoff.clear();
        assertTrue(backoff.isDue("offline-peer", 5_001L));
    }

    @Test public void emptyRecipientDiscoveryHasAnIndependentGlobalScope() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        backoff.recordMiss(LanPeerDiscoveryBackoff.GLOBAL_SCOPE, 1_000L);
        assertFalse(backoff.isDue(LanPeerDiscoveryBackoff.GLOBAL_SCOPE, 2_000L));
        assertTrue(backoff.isDue("fixed-peer", 2_000L));
    }

    @Test public void schedulerDelayTracksTheEarliestPeerDeadline() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        backoff.recordMiss("offline-peer", 1_000L);
        assertEquals(60_000L, backoff.remainingDelayMs("offline-peer", 1_000L, 60_000L));
        assertEquals(30_000L, backoff.remainingDelayMs("offline-peer", 31_000L, 60_000L));
        // An unseen peer gets its first probe from the immediate send/recovery path;
        // do not invent a 60s delay when no miss has actually been recorded.
        assertEquals(1L, backoff.remainingDelayMs("unseen-peer", 1_000L, 0L));
    }

    @Test public void diagnosticCountersExposePeerScopedBackoffWithoutChangingDeadlines() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        assertEquals(0, backoff.size());
        assertEquals(0, backoff.consecutiveMisses("offline-peer"));

        backoff.recordMiss("offline-peer", 1_000L);
        backoff.recordMiss("offline-peer", 2_000L);
        backoff.recordMiss("other-peer", 2_000L);

        assertEquals(2, backoff.size());
        assertEquals(2, backoff.consecutiveMisses("offline-peer"));
        assertEquals(1, backoff.consecutiveMisses("other-peer"));
        assertFalse(backoff.isDue("offline-peer", 2_001L));

        backoff.recordVerified("offline-peer");
        assertEquals(1, backoff.size());
        assertEquals(0, backoff.consecutiveMisses("offline-peer"));
        assertTrue(backoff.isDue("offline-peer", 2_001L));
    }

    @Test public void elapsedRealtimeDeadlineSaturatesWithoutOverflow() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        backoff.recordMiss("peer", Long.MAX_VALUE - 1_000L);
        assertFalse(backoff.isDue("peer", Long.MAX_VALUE - 1L));
        assertTrue(backoff.isDue("peer", Long.MAX_VALUE));
    }

    @Test public void concurrentDiscoveryMechanismsCannotAdvancePeerBackoffTwice() {
        LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        long first = 30_000L;

        assertTrue(backoff.recordMissIfDue("same-peer", first));
        assertFalse("a second mechanism completing in the same backoff window must be suppressed",
                backoff.recordMissIfDue("same-peer", first + 1L));
        assertEquals(1, backoff.consecutiveMisses("same-peer"));
        assertEquals(LanPeerDiscoveryBackoff.FIRST_RETRY_DELAY_MS,
                backoff.remainingDelayMs("same-peer", first, 0L));

        long nextDue = first + LanPeerDiscoveryBackoff.FIRST_RETRY_DELAY_MS;
        assertTrue(backoff.recordMissIfDue("same-peer", nextDue));
        assertEquals(2, backoff.consecutiveMisses("same-peer"));
        assertFalse(backoff.recordMissIfDue("same-peer", nextDue + 1L));
    }

    @Test public void recordMissIfDueIsAtomicAcrossConcurrentMechanisms() throws Exception {
        final LanPeerDiscoveryBackoff backoff = new LanPeerDiscoveryBackoff();
        final java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(8);
        final java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicInteger admitted = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.List<Thread> threads = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Thread thread = new Thread(() -> {
                ready.countDown();
                try { start.await(); } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
                if (backoff.recordMissIfDue("racing-peer", 50_000L)) admitted.incrementAndGet();
            });
            threads.add(thread);
            thread.start();
        }
        ready.await();
        start.countDown();
        for (Thread thread : threads) thread.join();

        assertEquals(1, admitted.get());
        assertEquals(1, backoff.consecutiveMisses("racing-peer"));
    }
}
