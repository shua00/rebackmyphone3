package com.example.devicefinder;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only message-level Outbox eligibility.
 *
 * Eligibility is evaluated against one bounded PendingMessage snapshot and one bulk target
 * snapshot. It never mutates ACK, attempt, retry-budget, or recipient state; the existing
 * per-target build gate and transactional markAttempt() remain authoritative at dispatch.
 */
final class LanChatOutboxEligibilityPolicy {
    // TS 2026-12-25: evaluate one bounded candidate snapshot before the 9-message retry cap.
    private LanChatOutboxEligibilityPolicy() {}

    static List<LanChatStore.PendingMessage> selectEligibleMessages(
            List<LanChatStore.PendingMessage> pendingOrder,
            Map<String, List<LanChatStore.Target>> targetsByMessage,
            Map<String, InetSocketAddress> freshRouteEndpoints,
            Set<String> probeDuePeerIds,
            boolean globalDiscoveryDue,
            long nowMs,
            int limit) {
        ArrayList<LanChatStore.PendingMessage> selected = new ArrayList<>();
        if (pendingOrder == null || targetsByMessage == null || limit <= 0) return selected;
        Map<String, InetSocketAddress> routes = freshRouteEndpoints == null
                ? java.util.Collections.emptyMap() : freshRouteEndpoints;
        Set<String> probeDue = probeDuePeerIds == null
                ? java.util.Collections.emptySet() : probeDuePeerIds;
        for (LanChatStore.PendingMessage message : pendingOrder) {
            if (message == null || message.messageId == null || message.messageId.isEmpty()
                    || message.body == null || message.body.isEmpty()
                    || !isEligible(message, targetsByMessage.get(message.messageId),
                            routes, probeDue, globalDiscoveryDue, nowMs)) continue;
            selected.add(message);
            if (selected.size() >= limit) break;
        }
        return selected;
    }

    static boolean isEligible(LanChatStore.PendingMessage message,
            List<LanChatStore.Target> targets,
            Map<String, InetSocketAddress> freshRouteEndpoints,
            Set<String> probeDuePeerIds,
            boolean globalDiscoveryDue,
            long nowMs) {
        if (message == null || message.messageId == null || message.messageId.isEmpty()
                || message.body == null || message.body.isEmpty()) return false;
        if ("delivered".equals(message.state) || "expired".equals(message.state)
                || "waiting_peers".equals(message.state) || "retry_paused".equals(message.state)) {
            return false;
        }
        // No fixed recipients means discovery scope, not an implicit broadcast on a peer event.
        if (targets == null || targets.isEmpty()) return globalDiscoveryDue;

        Map<String, InetSocketAddress> routes = freshRouteEndpoints == null
                ? java.util.Collections.emptyMap() : freshRouteEndpoints;
        Set<String> probeDue = probeDuePeerIds == null
                ? java.util.Collections.emptySet() : probeDuePeerIds;
        for (LanChatStore.Target target : targets) {
            if (target == null || target.peerId == null || target.peerId.isEmpty()
                    || "acked".equals(target.status)
                    || target.attemptCount >= LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS) {
                continue;
            }

            InetSocketAddress route = routes.get(target.peerId);
            if (route != null && route.getAddress() != null && route.getPort() > 0) {
                String endpointKey = route.getAddress().getHostAddress() + ":" + route.getPort();
                if (LanChatRetryPolicy.isTargetBuildEligible(target.status,
                        target.attemptCount, target.lastAttemptEndpoint,
                        target.lastAttemptAtMs, endpointKey, nowMs)) return true;
                // A live route exists but this target is still inside its persisted retry
                // cooldown. Do not turn that into a probe merely to occupy a batch slot.
                continue;
            }

            // Without a current authenticated route, only an already-due directed probe
            // may make this target (and therefore its message) eligible.
            if (probeDue.contains(target.peerId) && LanChatOutboxWakePlanner.hasProbeEndpoint(target)) {
                return true;
            }
        }
        return false;
    }

    /** Stable, order-preserving cap applied only after message eligibility has been evaluated. */
    static List<String> selectEligibleMessageIds(
            List<String> pendingOrder, Set<String> eligibleMessageIds, int limit) {
        ArrayList<String> selected = new ArrayList<>();
        if (pendingOrder == null || eligibleMessageIds == null || limit <= 0) return selected;
        Set<String> seen = new HashSet<>();
        for (String messageId : pendingOrder) {
            if (messageId == null || messageId.isEmpty() || !seen.add(messageId)
                    || !eligibleMessageIds.contains(messageId)) continue;
            selected.add(messageId);
            if (selected.size() >= limit) break;
        }
        return selected;
    }
}
