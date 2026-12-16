package com.example.devicefinder;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Deterministic target-eligibility filter for bounded Outbox batches.
 * Apply peer/path/backoff eligibility before the batch-size cap so deferred rows
 * cannot occupy slots ahead of a currently reachable message.
 */
final class LanChatOutboxEligibilityPolicy {
    private LanChatOutboxEligibilityPolicy() {}

    static List<String> selectEligibleMessageIds(List<String> pendingOrder,
            Set<String> eligibleMessageIds, int limit) {
        ArrayList<String> selected = new ArrayList<>();
        if (pendingOrder == null || eligibleMessageIds == null || limit <= 0) return selected;
        for (String messageId : pendingOrder) {
            if (messageId == null || messageId.isEmpty()
                    || !eligibleMessageIds.contains(messageId)) continue;
            selected.add(messageId);
            if (selected.size() >= limit) break;
        }
        return selected;
    }
}
