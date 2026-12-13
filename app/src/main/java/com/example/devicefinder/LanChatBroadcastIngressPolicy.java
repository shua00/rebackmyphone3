package com.example.devicefinder;

import java.util.List;

/**
 * Fail-closed admission policy for receive-only wildcard HELLO ingress on an unrepresented AP interface.
 * The wildcard socket uses a unique alternate HELLO destination port (never UDP/8888), filters
 * source IPv4 to this exact candidate subnet, and admits only peer.hello. Every response and
 * directed challenge must use the same path's separately owned UNICAST Lease.
 * Android Network-backed paths use Network.bindSocket and do not use this policy.
 */
public final class LanChatBroadcastIngressPolicy {
    private LanChatBroadcastIngressPolicy() { }

    /**
     * Wildcard ingress is allowed only when the candidate is present in the same complete
     * immutable path snapshot and its IPv4 subnet does not overlap any other active path.
     * Source-IP filtering cannot disambiguate two interfaces with overlapping subnets.
     */
    /** Only broadcast HELLO discovery is admitted on this receive-only role. */
    public static boolean allowsFrameType(String frameType) {
        return "peer.hello".equals(frameType);
    }

    /** Source IPv4 must be inside the exact candidate subnet; unknown source is rejected. */
    public static boolean acceptsSource(LanNetworkPath candidate, java.net.InetAddress source) {
        if (candidate == null || !(source instanceof java.net.Inet4Address)) return false;
        java.net.Inet4Address sourceIpv4 = (java.net.Inet4Address) source;
        return LanNetworkPath.isUsableLanIpv4(sourceIpv4)
                && !candidate.localAddress.equals(sourceIpv4)
                && (candidate.broadcastAddress == null
                    || !candidate.broadcastAddress.equals(sourceIpv4))
                && LanTransferIpv4Subnet.contains(candidate.localAddress,
                        candidate.prefixLength, sourceIpv4);
    }

    public static boolean canOpenWildcardIngress(LanNetworkPath candidate,
            List<LanNetworkPath> completeActivePaths) {
        if (candidate == null
                || candidate.kind != LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE
                || candidate.network != null
                || !LanNetworkPath.isUsableLanIpv4(candidate.localAddress)
                || candidate.prefixLength < 1 || candidate.prefixLength > 30
                || candidate.broadcastAddress == null
                || completeActivePaths == null || completeActivePaths.isEmpty()) return false;

        java.net.Inet4Address expectedBroadcast =
                LanTransferIpv4Subnet.directedBroadcast(candidate.localAddress, candidate.prefixLength);
        if (expectedBroadcast == null || !expectedBroadcast.equals(candidate.broadcastAddress)) return false;

        boolean foundCandidate = false;
        for (LanNetworkPath other : completeActivePaths) {
            if (other == null || !LanNetworkPath.isUsableLanIpv4(other.localAddress)
                    || other.prefixLength < 1 || other.prefixLength > 32) return false;
            if (candidate.identity().equals(other.identity())) {
                if (foundCandidate || !candidate.snapshotFingerprint().equals(other.snapshotFingerprint()))
                    return false;
                foundCandidate = true;
                continue;
            }
            if (LanTransferIpv4Subnet.overlaps(candidate.localAddress, candidate.prefixLength,
                    other.localAddress, other.prefixLength)) return false;
        }
        return foundCandidate;
    }
}
