package com.example.devicefinder;

/**
 * Admission policy for the primary LAN chat receive loop.
 *
 * A path plan must have been initialized from a complete snapshot. Modern Android paths
 * require a concrete planned primary and a non-sentinel fingerprint. The only pathless
 * compatibility exception is a pre-M device whose active Wi-Fi LAN path was independently
 * verified by the legacy transport check.
 */
final class LanChatListenerPathAdmissionPolicy {
    private LanChatListenerPathAdmissionPolicy() { }

    static boolean isUsableFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.trim().isEmpty()) return false;
        String value = fingerprint.trim();
        return !"NO_WIFI".equals(value)
                && !"UNAVAILABLE".equals(value)
                && !"ERROR".equals(value);
    }

    static boolean canStart(boolean pathPlanReady, boolean hasPlannedPrimary,
            boolean verifiedLegacyWifiFallback, String fingerprint) {
        if (!pathPlanReady) return false;
        if (hasPlannedPrimary) return isUsableFingerprint(fingerprint);
        return verifiedLegacyWifiFallback;
    }
}
