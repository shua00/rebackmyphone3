package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanChatAckGraceRouteRefreshPolicyTest {
    @Test public void routeCandidateHeldByBackoffDoesNotTriggerDiscovery() {
        assertEquals(LanChatAckGraceRouteRefreshPolicy.Decision.ROUTE_CANDIDATE_HELD_BEFORE_UDP,
                LanChatAckGraceRouteRefreshPolicy.evaluate(3, 2, 0, false, false));
        assertFalse(LanChatAckGraceRouteRefreshPolicy.evaluate(3, 2, 0, false, false).requestsRefresh());
    }
    @Test public void buildAdmittedButNoDatagramAttemptDoesNotPretendDeliveryWasAttempted() {
        assertEquals(LanChatAckGraceRouteRefreshPolicy.Decision.ROUTE_CANDIDATE_HELD_BEFORE_UDP,
                LanChatAckGraceRouteRefreshPolicy.evaluate(2, 1, 1, false, false));
    }
    @Test public void missingRouteCandidateRequestsOneBoundedRefresh() {
        assertTrue(LanChatAckGraceRouteRefreshPolicy.evaluate(2, 0, 0, false, false).requestsRefresh());
    }
    @Test public void actualUdpAttemptWithMissingAckRequestsBoundedRefresh() {
        assertTrue(LanChatAckGraceRouteRefreshPolicy.evaluate(2, 2, 2, true, false).requestsRefresh());
    }
    @Test public void durableAllAckedStateSuppressesRefreshEvenIfAttemptWasMade() {
        assertEquals(LanChatAckGraceRouteRefreshPolicy.Decision.ALL_TARGETS_ACKED,
                LanChatAckGraceRouteRefreshPolicy.evaluate(2, 2, 2, true, true));
        assertFalse(LanChatAckGraceRouteRefreshPolicy.evaluate(2, 2, 2, true, true).requestsRefresh());
    }
    @Test public void emptyDiscoveryMessageRemainsOwnedByItsSeparateWindowPolicy() {
        assertEquals(LanChatAckGraceRouteRefreshPolicy.Decision.NO_FIXED_TARGETS,
                LanChatAckGraceRouteRefreshPolicy.evaluate(0, 0, 0, false, false));
    }
    @Test(expected = IllegalArgumentException.class)
    public void impossibleBuildAdmissionCountIsRejected() {
        LanChatAckGraceRouteRefreshPolicy.evaluate(2, 1, 2, false, false);
    }
}
