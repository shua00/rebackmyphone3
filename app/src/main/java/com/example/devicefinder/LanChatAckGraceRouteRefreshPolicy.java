package com.example.devicefinder;

/**
 * Decides whether an expired ACK observation window warrants bounded route discovery.
 * Route availability, packet-build admission, actual datagram attempts and durable ACKs
 * are independent facts; retry backoff must not masquerade as route loss.
 */
// TS 2026-12-23 B2: explicit ACK-grace route-refresh decision over four independent states.
final class LanChatAckGraceRouteRefreshPolicy {
    private LanChatAckGraceRouteRefreshPolicy() {}

    enum Decision {
        NO_FIXED_TARGETS,
        ALL_TARGETS_ACKED,
        UDP_ATTEMPTED_WITH_MISSING_ACK,
        NO_ROUTE_CANDIDATE,
        ROUTE_CANDIDATE_HELD_BEFORE_UDP;

        boolean requestsRefresh() {
            return this == UDP_ATTEMPTED_WITH_MISSING_ACK || this == NO_ROUTE_CANDIDATE;
        }
    }

    static Decision evaluate(int fixedTargetCount, int routeCandidateCount,
            int buildAdmittedCount, boolean hadUdpDispatchAttempt, boolean allTargetsAcked) {
        if (fixedTargetCount < 0 || routeCandidateCount < 0 || buildAdmittedCount < 0
                || routeCandidateCount > fixedTargetCount || buildAdmittedCount > routeCandidateCount) {
            throw new IllegalArgumentException("ACK-grace counters are inconsistent");
        }
        if (fixedTargetCount == 0) return Decision.NO_FIXED_TARGETS;
        if (allTargetsAcked) return Decision.ALL_TARGETS_ACKED;
        if (hadUdpDispatchAttempt) return Decision.UDP_ATTEMPTED_WITH_MISSING_ACK;
        if (routeCandidateCount == 0) return Decision.NO_ROUTE_CANDIDATE;
        // A candidate may remain outside this build because its retry deadline has not arrived.
        return Decision.ROUTE_CANDIDATE_HELD_BEFORE_UDP;
    }
}
