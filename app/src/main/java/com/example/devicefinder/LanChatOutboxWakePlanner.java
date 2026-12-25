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
            if (deadline <= now) deadline = safeAdd(now, LanChatRetryPolicy.OUTBOX_RETRY_FIRST_DELAY_MS);
            earliest = Math.min(earliest, deadline);
        }
        return earliest;
    }
    // TS 2026-12-25 P19: combine monotonic peer deadlines with the existing single wall-clock wake.
    static long earliestRouteProbeAtMs(List<LanChatStore.Target> targets, Set<String> fresh,
            java.util.Map<String, Long> lastProbeAtElapsedMs, long nowWallMs,
            LanPeerDiscoveryBackoff backoff, long nowElapsedMs) {
        if (targets == null || targets.isEmpty()) return Long.MAX_VALUE;
        long earliest = Long.MAX_VALUE;
        for (LanChatStore.Target target : targets) {
            if (target == null || target.peerId == null || "acked".equals(target.status)
                    || target.attemptCount >= LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS
                    || !hasProbeEndpoint(target)
                    || (fresh != null && fresh.contains(target.peerId))) continue;
            Long last = lastProbeAtElapsedMs == null ? null : lastProbeAtElapsedMs.get(target.peerId);
            long baselineElapsed = last == null || last <= 0L ? nowElapsedMs : last;
            long deadlineElapsed = safeAdd(baselineElapsed, LanChatRetryPolicy.OUTBOX_ROUTE_PROBE_INTERVAL_MS);
            if (backoff != null) {
                long backoffDeadlineElapsed = backoff.deadlineElapsedMs(target.peerId);
                if (backoffDeadlineElapsed > 0L) deadlineElapsed = Math.max(deadlineElapsed, backoffDeadlineElapsed);
            }
            // Keep the one existing wall-clock scheduler, converting monotonic remaining time
            // only at the boundary; cooldown decisions themselves never depend on wall-clock jumps.
            if (deadlineElapsed <= nowElapsedMs) {
                deadlineElapsed = safeAdd(nowElapsedMs, LanChatRetryPolicy.OUTBOX_RETRY_FIRST_DELAY_MS);
            }
            long deadlineWall = safeAdd(nowWallMs, Math.max(0L, deadlineElapsed - nowElapsedMs));
            earliest = Math.min(earliest, deadlineWall);
        }
        return earliest;
    }
    private static long safeAdd(long value, long delta) {
        return value > Long.MAX_VALUE - delta ? Long.MAX_VALUE : value + delta;
    }
}
