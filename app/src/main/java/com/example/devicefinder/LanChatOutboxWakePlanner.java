package com.example.devicefinder;

import java.util.List;
import java.util.Set;

/**
 * Computes the next useful fixed-target retry deadline.
 *
 * A timer is only justified when a target has previously consumed an attempt and
 * currently has a fresh authenticated route. Targets without routes wait for the
 * corresponding network/path/peer recovery event instead of periodic polling.
 */
final class LanChatOutboxWakePlanner {
    private LanChatOutboxWakePlanner() {}

    static long earliestTargetRetryAtMs(
            List<LanChatStore.Target> targets, Set<String> peersWithFreshRoutes) {
        if (targets == null || targets.isEmpty()
                || peersWithFreshRoutes == null || peersWithFreshRoutes.isEmpty()) {
            return Long.MAX_VALUE;
        }
        long earliest = Long.MAX_VALUE;
        for (LanChatStore.Target target : targets) {
            if (target == null || target.peerId == null
                    || "acked".equals(target.status)
                    || target.attemptCount <= 0
                    || target.attemptCount >= LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS
                    || !peersWithFreshRoutes.contains(target.peerId)
                    || target.lastAttemptAtMs <= 0L) {
                continue;
            }
            long delay = LanChatRetryPolicy.retryDelayAfterAttemptMs(target.attemptCount);
            long deadline = target.lastAttemptAtMs > Long.MAX_VALUE - delay
                    ? Long.MAX_VALUE : target.lastAttemptAtMs + delay;
            earliest = Math.min(earliest, deadline);
        }
        return earliest;
    }
    static long earliestRouteProbeAtMs(
            List<LanChatStore.Target> targets,
            Set<String> peersWithFreshRoutes,
            java.util.Map<String, Long> lastProbeAtMs,
            long nowMs) {
        if (targets == null || targets.isEmpty()) return Long.MAX_VALUE;
        long earliest = Long.MAX_VALUE;
        for (LanChatStore.Target target : targets) {
            if (target == null || target.peerId == null
                    || "acked".equals(target.status)
                    || target.attemptCount >= LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS
                    || (peersWithFreshRoutes != null && peersWithFreshRoutes.contains(target.peerId))) {
                continue;
            }
            Long lastProbe = lastProbeAtMs == null ? null : lastProbeAtMs.get(target.peerId);
            long baseline = lastProbe == null || lastProbe <= 0L ? nowMs : lastProbe;
            long interval = LanChatRetryPolicy.OUTBOX_ROUTE_PROBE_INTERVAL_MS;
            long deadline = baseline > Long.MAX_VALUE - interval
                    ? Long.MAX_VALUE : baseline + interval;
            earliest = Math.min(earliest, deadline);
        }
        return earliest;
    }
}
