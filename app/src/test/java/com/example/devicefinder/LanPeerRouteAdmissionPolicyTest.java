package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanPeerRouteAdmissionPolicyTest {
    @Test public void supersededCompatibilityMarkerDoesNotBlockCurrentPathRouteCompletion() {
        assertTrue(LanPeerRouteAdmissionPolicy.shouldReleaseChallengeWaiter(true, true));
        assertFalse(LanPeerRouteAdmissionPolicy.shouldPromoteCompatibilityCache(false));
    }

    @Test public void staleIngressOrRetiredPathStillBlocksChallengeCompletion() {
        assertFalse(LanPeerRouteAdmissionPolicy.shouldReleaseChallengeWaiter(false, true));
        assertFalse(LanPeerRouteAdmissionPolicy.shouldReleaseChallengeWaiter(true, false));
        assertTrue(LanPeerRouteAdmissionPolicy.shouldPromoteCompatibilityCache(true));
    }
}
