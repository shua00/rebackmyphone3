package com.example.devicefinder;
import java.util.List;
import java.util.Set;
// TS 2026-12-23 B1: event-first per-peer fallback, per-target deadlines, dispatch-level probe cooldown.
final class LanChatOutboxWakePlanner {
    private LanChatOutboxWakePlanner() {}
    static long earliestTargetRetryAtMs(List<LanChatStore.Target> targets, Set<String> fresh) {
        return earliestTargetRetryAtMs(targets, fresh, System.currentTimeMillis());
    }
    static long earliestTargetRetryAtMs(List<LanChatStore.Target> targets, Set<String> fresh, long now) {
        if (targets == null || targets.isEmpty() || fresh == null || fresh.isEmpty()) return Long.MAX_VALUE;
        long earliest = Long.MAX_VALUE;
        for (LanChatStore.Target target : targets) {
            if (target == null || target.peerId == null || "acked".equals(target.status)
                    || target.attemptCount >= LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS
                    || !fresh.contains(target.peerId)) continue;
            // Recover unattempted routable rows left by process death or a bounded retry slice.
            long deadline = target.attemptCount <= 0 || target.lastAttemptAtMs <= 0L
                    ? safeAdd(now, LanChatRetryPolicy.OUTBOX_RETRY_FIRST_DELAY_MS)
                    : safeAdd(target.lastAttemptAtMs,
                            LanChatRetryPolicy.retryDelayAfterAttemptMs(target.attemptCount));
            earliest = Math.min(earliest, deadline);
        }
        return earliest;
    }
    static boolean hasProbeEndpoint(LanChatStore.Target target) {
        if (target == null || target.endpointIp == null || target.endpointIp.isEmpty()) return false;
        return target.endpointPort == 8888 || target.endpointPort == 8887
                || target.endpointPort == 8889 || target.endpointPort == 8890;
    }
    static boolean shouldProbePeerNow(Long lastProbeAtMs, long nowMs) {
        return lastProbeAtMs == null || lastProbeAtMs <= 0L
                || nowMs - lastProbeAtMs >= LanChatRetryPolicy.OUTBOX_ROUTE_PROBE_INTERVAL_MS;
    }
    static long earliestRouteProbeAtMs(List<LanChatStore.Target> targets, Set<String> fresh,
            java.util.Map<String, Long> lastProbeAtMs, long now) {
        return earliestRouteProbeAtMs(targets, fresh, lastProbeAtMs, now, null, 0L);
    }
    static long earliestRouteProbeAtMs(List<LanChatStore.Target> targets, Set<String> fresh,
            java.util.Map<String, Long> lastProbeAtMs, long now,
            LanPeerDiscoveryBackoff backoff, long nowElapsedMs) {
        if (targets == null || targets.isEmpty()) return Long.MAX_VALUE;
        long earliest = Long.MAX_VALUE;
        for (LanChatStore.Target target : targets) {
            if (target == null || target.peerId == null || "acked".equals(target.status)
                    || target.attemptCount >= LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS
                    || !hasProbeEndpoint(target)
                    || (fresh != null && fresh.contains(target.peerId))) continue;
            Long last = lastProbeAtMs == null ? null : lastProbeAtMs.get(target.peerId);
            long baseline = last == null || last <= 0L ? now : last;
            long deadline = safeAdd(baseline, LanChatRetryPolicy.OUTBOX_ROUTE_PROBE_INTERVAL_MS);
            if (backoff != null) {
                long backoffDeadlineElapsed = backoff.deadlineElapsedMs(target.peerId);
                if (backoffDeadlineElapsed > 0L) {
                    long remaining = Math.max(0L, backoffDeadlineElapsed - nowElapsedMs);
                    deadline = Math.max(deadline, safeAdd(now, remaining));
                }
            }
            // A due peer behind the bounded 3x3 batch waits one short continuation slice,
            // not a 1ms overdue-timer loop; the shared scheduler rechecks the peer at its effective deadline.
            if (deadline <= now) deadline = safeAdd(now, LanChatRetryPolicy.OUTBOX_RETRY_FIRST_DELAY_MS);
            earliest = Math.min(earliest, deadline);
        }
        return earliest;
    }
    private static long safeAdd(long value, long delta) {
        return value > Long.MAX_VALUE - delta ? Long.MAX_VALUE : value + delta;
    }
}
