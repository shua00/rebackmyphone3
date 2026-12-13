package com.example.devicefinder;

/**
 * Separates the in-memory authenticated Path Route commit from the durable
 * one-row-per-Peer compatibility hint. A marker CAS failure cannot revoke a
 * still-current route; it only prevents promotion of the peer-wide cache.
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
