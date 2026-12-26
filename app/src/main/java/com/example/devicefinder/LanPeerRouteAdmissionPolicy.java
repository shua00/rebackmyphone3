package com.example.devicefinder;

/**
 * Keeps path-scoped authenticated route completion independent from the peer-wide
 * SQLite compatibility marker. The marker may be superseded by another path.
 */
final class LanPeerRouteAdmissionPolicy {
    private LanPeerRouteAdmissionPolicy() { }

    static boolean shouldReleaseChallengeWaiter(boolean ingressCurrent,
            boolean pathRouteCurrent) {
        return ingressCurrent && pathRouteCurrent;
    }

    static boolean shouldPromoteCompatibilityCache(boolean registryMarkerCommitted) {
        return registryMarkerCommitted;
    }
}
