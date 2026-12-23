package com.example.devicefinder;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import static org.junit.Assert.assertEquals;

public class LanChatOutboxWakePlannerTest {
    @Test public void schedulesEarliestDueTargetOnlyWhenItsRouteIsFresh() {
        LanChatStore.Target slow = new LanChatStore.Target(
                "peer-slow", "pending", 3, "192.168.1.3", 8888, "192.168.1.3:8888", 20_000L);
        LanChatStore.Target fast = new LanChatStore.Target(
                "peer-fast", "pending", 1, "192.168.1.4", 8888, "192.168.1.4:8888", 10_000L);
        assertEquals(10_250L, LanChatOutboxWakePlanner.earliestTargetRetryAtMs(
                Arrays.asList(slow, fast), new HashSet<>(Arrays.asList("peer-slow", "peer-fast"))));
    }

    @Test public void unrouteableUnattemptedAckedAndExhaustedTargetsDoNotArmTimers() {
        LanChatStore.Target noRoute = new LanChatStore.Target(
                "peer-no-route", "pending", 2, "", 0, "192.168.1.2:8888", 10_000L);
        LanChatStore.Target unattempted = new LanChatStore.Target(
                "peer-new", "pending", 0, "", 0, "", 0L);
        LanChatStore.Target acked = new LanChatStore.Target(
                "peer-acked", "acked", 1, "192.168.1.5", 8888, "192.168.1.5:8888", 10_000L);
        LanChatStore.Target exhausted = new LanChatStore.Target(
                "peer-exhausted", "pending", LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                "192.168.1.6", 8888, "192.168.1.6:8888", 10_000L);
        assertEquals(Long.MAX_VALUE, LanChatOutboxWakePlanner.earliestTargetRetryAtMs(
                Arrays.asList(noRoute, unattempted, acked, exhausted),
                new HashSet<>(Arrays.asList("peer-new", "peer-acked", "peer-exhausted"))));
        assertEquals(Long.MAX_VALUE, LanChatOutboxWakePlanner.earliestTargetRetryAtMs(
                Collections.singletonList(noRoute), Collections.<String>emptySet()));
    }

    @Test public void virtualSixtySecondWindowUsesOneLowFrequencyLostAckProbe() {
        LanChatStore.Target offline = new LanChatStore.Target(
                "peer-offline", "pending", 2, "", 0, "192.168.1.7:8888", 10_000L);
        java.util.Map<String, Long> lastProbe = new java.util.HashMap<>();
        lastProbe.put("peer-offline", 0L);
        int offlineWakeCount = 0;
        long virtualNow = 0L;
        long next = LanChatOutboxWakePlanner.earliestRouteProbeAtMs(
                Collections.singletonList(offline), Collections.<String>emptySet(), lastProbe, virtualNow);
        if (next <= 60_000L) {
            offlineWakeCount++;
            virtualNow = next;
            lastProbe.put("peer-offline", virtualNow);
        }
        long nextAfterProbe = LanChatOutboxWakePlanner.earliestRouteProbeAtMs(
                Collections.singletonList(offline), Collections.<String>emptySet(), lastProbe, virtualNow);
        assertEquals("one lost peer.ack fallback is allowed in the first minute", 1, offlineWakeCount);
        assertEquals("the next fallback is another full interval later",
                120_000L, nextAfterProbe);
    }



    @Test public void freshRouteSuppressesProbeAndKeepsRecoveryEventImmediate() {
        LanChatStore.Target target = new LanChatStore.Target(
                "peer-restored", "pending", 0, "", 0, "", 0L);
        java.util.Map<String, Long> lastProbe = new java.util.HashMap<>();
        lastProbe.put("peer-restored", 10_000L);
        assertEquals(Long.MAX_VALUE, LanChatOutboxWakePlanner.earliestRouteProbeAtMs(
                Collections.singletonList(target), Collections.singleton("peer-restored"),
                lastProbe, 10_001L));
    }

    @Test public void endpointRecoveryCanRearmOnlyTheRecoveredPeer() {
        LanChatStore.Target offline = new LanChatStore.Target(
                "peer-offline", "pending", 2, "", 0, "192.168.1.7:8888", 10_000L);
        assertEquals(Long.MAX_VALUE, LanChatOutboxWakePlanner.earliestTargetRetryAtMs(
                Collections.singletonList(offline), Collections.<String>emptySet()));
        assertEquals(10_250L, LanChatOutboxWakePlanner.earliestTargetRetryAtMs(
                Collections.singletonList(offline), Collections.singleton("peer-offline")));
    }
}
