package com.example.devicefinder;

/**
 * Admission policy for the primary LAN chat receive loop.
 *
 * A complete Path Plan publication is a prerequisite on every platform. Modern Android
 * requires a concrete planned primary. API 21-22 may use only an independently verified
 * legacy Wi-Fi transport fingerprint because Network-bound sockets are unavailable there.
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
        if (!pathPlanReady || !isUsableFingerprint(fingerprint)) return false;
        if (hasPlannedPrimary) return true;
        return verifiedLegacyWifiFallback;
    }
}
