package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanPeerRecoveryProbePlanTest {
    private static LanPathVersion version(String epoch, long generation) {
        return new LanPathVersion(epoch, new LanPathIdentity(LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE, null, "wlan0"), generation);
    }

    @Test public void startupRecoveryUsesOnlyImmediateTwoSecondAndFiveSecondProbes() {
        assertArrayEquals(new long[]{0L, 2_000L, 5_000L},
                LanPeerRecoveryProbePlan.probeDelaysMs());
        long[] copy = LanPeerRecoveryProbePlan.probeDelaysMs();
        copy[0] = 99L;
        assertEquals(0L, LanPeerRecoveryProbePlan.probeDelaysMs()[0]);
    }

    @Test public void oneBurstKeyIsScopedToPathVersionOrLegacySocketGeneration() {
        LanPathVersion first = version("service-a", 4L);
        assertEquals(first.toString(), LanPeerRecoveryProbePlan.burstKey(first, 11L));
        assertEquals("legacy-socket-generation|11",
                LanPeerRecoveryProbePlan.burstKey(null, 11L));
        assertNotEquals(LanPeerRecoveryProbePlan.burstKey(first, 11L),
                LanPeerRecoveryProbePlan.burstKey(version("service-a", 5L), 11L));
        assertNotEquals(LanPeerRecoveryProbePlan.burstKey(null, 11L),
                LanPeerRecoveryProbePlan.burstKey(null, 12L));
    }

    @Test public void aNewDiscoveryWindowCancelsOldRecoveryRetries() {
        assertTrue(LanPeerRecoveryProbePlan.isSameDiscoveryWindow(10_000L, 10_000L));
        assertFalse(LanPeerRecoveryProbePlan.isSameDiscoveryWindow(10_000L, 40_000L));
        assertFalse(LanPeerRecoveryProbePlan.isSameDiscoveryWindow(10_000L, 0L));
    }

    @Test public void currentListenerAndExactPathGenerationMayDispatch() {
        LanPathVersion current = version("service-a", 4L);
        assertTrue(LanPeerRecoveryProbePlan.shouldDispatch(current, current,
                7L, 7L, false, true, true, true));
    }

    @Test public void obsoletePathGenerationOrServiceEpochCannotDispatch() {
        LanPathVersion old = version("service-a", 4L);
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(old, version("service-a", 5L),
                7L, 7L, false, true, true, true));
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(old, version("service-b", 4L),
                7L, 7L, false, true, true, true));
    }

    @Test public void replacedBurstListenerSocketOrPlanCannotDispatch() {
        LanPathVersion current = version("service-a", 4L);
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(current, current,
                7L, 8L, false, true, true, true));
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(current, current,
                7L, 7L, false, false, true, true));
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(current, current,
                7L, 7L, false, true, false, true));
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(current, current,
                7L, 7L, false, true, true, false));
    }

    @Test public void serviceDestroyRejectsEvenOtherwiseCurrentProbe() {
        LanPathVersion current = version("service-a", 4L);
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(current, current,
                7L, 7L, true, true, true, true));
    }

    @Test public void legacyPathlessListenerStillRequiresItsExactSocketAndBurstEpoch() {
        assertTrue(LanPeerRecoveryProbePlan.shouldDispatch(null, null,
                2L, 2L, false, true, true, true));
        assertFalse(LanPeerRecoveryProbePlan.shouldDispatch(null, null,
                2L, 3L, false, true, true, true));
    }
}
