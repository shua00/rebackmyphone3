package com.example.devicefinder;

/** Shared predicate for deciding whether a primary UDP listener has a path-scoped ingress Lease. */
final class LanChatListenerPathFingerprintPolicy {
    private LanChatListenerPathFingerprintPolicy() {}

    static boolean requiresIngressLease(String fingerprint) {
        return fingerprint != null && !fingerprint.trim().isEmpty()
                && !"NO_WIFI".equals(fingerprint)
                && !"ERROR".equals(fingerprint)
                && !"UNAVAILABLE".equals(fingerprint);
    }

    /**
     * A Path Generation may remain current while its immutable network snapshot changes.
     * In that case the old Listener Lease/Resource Owner is stale and must be rebound.
     * Missing listeners and retired generations are handled by the lifecycle coordinator.
     */
    static boolean requiresSnapshotRebind(boolean hasActiveListener,
            boolean pathGenerationCurrent, String activeFingerprint,
            String currentFingerprint) {
        return hasActiveListener && pathGenerationCurrent
                && activeFingerprint != null && currentFingerprint != null
                && !activeFingerprint.equals(currentFingerprint);
    }
}
