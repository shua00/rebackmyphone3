package com.example.devicefinder;

import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Executes expensive per-target packet construction only after route, ACK and retry admission.
 * The caller still owns final transactional markAttempt and live RouteBinding/Lease validation.
 */
// TS 2026-12-23 ZL-05B-5: executable per-target prebuild gate; final send gates remain authoritative.
final class LanChatTargetBuildAdmission {
    private LanChatTargetBuildAdmission() {}

    interface TargetAccess<T> {
        String peerId(T target);
        String status(T target);
        int attemptCount(T target);
        String lastAttemptEndpoint(T target);
        long lastAttemptAtMs(T target);
        boolean isAcked(String peerId) throws Exception;
    }

    interface PacketBuilder<T> {
        void build(T target, InetSocketAddress endpoint) throws Exception;
    }

    interface BuildObserver {
        void onBuild(String peerId, String kind);
    }

    // TS 2026-12-24: test-only observer; null in production and performs no scheduled/idle work.
    private static volatile BuildObserver observerForTests;

    static void setBuildObserverForTests(BuildObserver observer) {
        observerForTests = observer;
    }

    static void recordBuildForTests(String peerId, String kind) {
        BuildObserver observer = observerForTests;
        if (observer != null) observer.onBuild(peerId, kind);
    }

    static final class Result {
        final Set<String> admittedPeerIds;
        final int routeCandidateCount;

        Result(Set<String> admittedPeerIds, int routeCandidateCount) {
            this.admittedPeerIds = Collections.unmodifiableSet(new HashSet<>(admittedPeerIds));
            this.routeCandidateCount = routeCandidateCount;
        }
    }

    static <T> Result buildEligibleTargets(List<T> targets,
            Map<String, InetSocketAddress> routeCandidates, long nowMs,
            TargetAccess<T> access, PacketBuilder<T> builder) throws Exception {
        if (targets == null || routeCandidates == null || access == null || builder == null) {
            throw new IllegalArgumentException("Target build admission inputs are required");
        }
        Set<String> admitted = new HashSet<>();
        for (T target : targets) {
            if (target == null) continue;
            String peerId = access.peerId(target);
            if (peerId == null || peerId.isEmpty() || "acked".equals(access.status(target))) continue;
            InetSocketAddress endpoint = routeCandidates.get(peerId);
            if (endpoint == null || endpoint.getAddress() == null) continue;
            if (access.isAcked(peerId)) continue;
            String endpointKey = endpoint.getAddress().getHostAddress() + ":" + endpoint.getPort();
            if (!LanChatRetryPolicy.isTargetBuildEligible(access.status(target),
                    access.attemptCount(target), access.lastAttemptEndpoint(target),
                    access.lastAttemptAtMs(target), endpointKey, nowMs)) continue;
            // Builder is intentionally invoked only after every cheap admission check.
            builder.build(target, endpoint);
            admitted.add(peerId);
        }
        return new Result(admitted, routeCandidates.size());
    }
}
