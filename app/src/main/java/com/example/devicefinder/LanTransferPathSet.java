package com.example.devicefinder;

import android.net.Network;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable snapshot of independently usable LAN paths.
 *
 * A device may have more than one LAN attachment at once (for example Wi-Fi STA plus a
 * hotspot AP interface). Paths are transport endpoints, not peer identities. This class
 * deliberately does not claim that different subnets can route to one another.
 */
public final class LanTransferPathSet {
    private final List<LanNetworkPath> paths;
    private final String fingerprint;
    private final Network primaryWifiNetwork;
    private final String primaryWifiRouteFingerprint;

    private LanTransferPathSet(List<LanNetworkPath> paths, Network primaryWifiNetwork,
            String primaryWifiRouteFingerprint) {
        this.paths = Collections.unmodifiableList(new ArrayList<>(paths));
        StringBuilder value = new StringBuilder();
        for (LanNetworkPath path : paths) {
            if (value.length() > 0) value.append("||");
            value.append(path.snapshotFingerprint());
        }
        this.fingerprint = value.toString();
        this.primaryWifiNetwork = primaryWifiNetwork;
        this.primaryWifiRouteFingerprint = primaryWifiRouteFingerprint == null
                || primaryWifiRouteFingerprint.isEmpty() ? "UNAVAILABLE" : primaryWifiRouteFingerprint;
    }

    /**
     * Build a path set from all verified Android Wi-Fi Network paths and every safely
     * distinguishable unrepresented local-interface candidate (normally OEM hotspot/AP
     * interfaces). Candidate paths are admitted only when their subnets are disjoint from
     * every already selected path and from one another. This preserves exact-address
     * listener isolation and prevents ambiguous same-subnet egress/ingress selection.
     *
     * Interfaces already represented by Android Networks, or explicitly classified as
     * cellular/VPN by the caller, are never admitted as local-interface candidates.
     */
    public static LanTransferPathSet select(List<LanNetworkPath> androidNetworkPaths,
            List<LanNetworkPath> localCandidates, Set<String> excludedInterfaces)
            throws IOException {
        return select(androidNetworkPaths, localCandidates, excludedInterfaces, null, "NO_WIFI");
    }

    /** Build the same immutable path set together with its selected primary Wi-Fi route view. */
    public static LanTransferPathSet select(List<LanNetworkPath> androidNetworkPaths,
            List<LanNetworkPath> localCandidates, Set<String> excludedInterfaces,
            Network primaryWifiNetwork, String primaryWifiRouteFingerprint)
            throws IOException {
        if (primaryWifiNetwork != null) {
            boolean represented = false;
            if (androidNetworkPaths != null) {
                for (LanNetworkPath path : androidNetworkPaths) {
                    if (path != null && primaryWifiNetwork.equals(path.network)
                            && path.kind == LanNetworkPath.Kind.ANDROID_NETWORK) {
                        represented = true;
                        break;
                    }
                }
            }
            if (!represented) throw new IOException("Primary Wi-Fi Network is absent from the Path Set");
            if (primaryWifiRouteFingerprint == null || primaryWifiRouteFingerprint.isEmpty()
                    || "NO_WIFI".equals(primaryWifiRouteFingerprint)
                    || "UNAVAILABLE".equals(primaryWifiRouteFingerprint)) {
                throw new IOException("Selected primary Wi-Fi route snapshot is incomplete");
            }
        }
        Map<LanPathIdentity, LanNetworkPath> selected = new LinkedHashMap<>();
        Set<String> representedInterfaces = new HashSet<>();
        Set<String> representedAddresses = new HashSet<>();

        if (androidNetworkPaths != null) {
            for (LanNetworkPath path : androidNetworkPaths) {
                if (path == null) continue;
                LanTransferPathSelector.select(path, Collections.<LanNetworkPath>emptyList());
                LanPathIdentity key = path.identity();
                LanNetworkPath previous = selected.put(key, path);
                if (previous != null && !samePath(previous, path))
                    throw new IOException("Conflicting Android LAN snapshots share one path identity");
                representedInterfaces.add(path.interfaceName);
                representedAddresses.add(path.localAddress.getHostAddress());
            }
        }

        Map<LanPathIdentity, LanNetworkPath> eligibleByIdentity = new LinkedHashMap<>();
        Set<LanPathIdentity> conflictingIdentities = new HashSet<>();
        if (localCandidates != null) {
            for (LanNetworkPath candidate : localCandidates) {
                if (candidate == null
                        || candidate.kind != LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE
                        || candidate.network != null) continue;
                if (excludedInterfaces != null && excludedInterfaces.contains(candidate.interfaceName))
                    continue;
                if (representedInterfaces.contains(candidate.interfaceName)
                        || representedAddresses.contains(candidate.localAddress.getHostAddress()))
                    continue;
                // Validate candidates independently. A malformed or unbindable AP candidate
                // must not discard unrelated, otherwise-valid LAN paths in this snapshot.
                try {
                    LanTransferPathSelector.select(null, Collections.singletonList(candidate));
                } catch (IOException invalidCandidate) {
                    continue;
                }
                LanPathIdentity identity = candidate.identity();
                LanNetworkPath duplicate = eligibleByIdentity.get(identity);
                if (duplicate == null && !conflictingIdentities.contains(identity)) {
                    eligibleByIdentity.put(identity, candidate);
                } else if (duplicate != null && !samePath(duplicate, candidate)) {
                    // Two different snapshots for one logical interface identity are
                    // ambiguous; reject that identity only, not the entire candidate set.
                    eligibleByIdentity.remove(identity);
                    conflictingIdentities.add(identity);
                }
            }
        }

        // Conflicts are isolated to the candidate paths involved. A candidate overlapping
        // an Android Network cannot be safely used; two overlapping unrepresented candidates
        // are mutually ambiguous. Preserve every unrelated candidate and all Android paths.
        List<LanNetworkPath> eligibleCandidates = new ArrayList<>(eligibleByIdentity.values());
        Set<LanPathIdentity> rejectedCandidates = new HashSet<>();
        for (int i = 0; i < eligibleCandidates.size(); i++) {
            LanNetworkPath candidate = eligibleCandidates.get(i);
            for (LanNetworkPath active : selected.values()) {
                if (LanTransferIpv4Subnet.overlaps(candidate.localAddress, candidate.prefixLength,
                        active.localAddress, active.prefixLength)) {
                    rejectedCandidates.add(candidate.identity());
                    break;
                }
            }
            for (int j = i + 1; j < eligibleCandidates.size(); j++) {
                LanNetworkPath other = eligibleCandidates.get(j);
                if (LanTransferIpv4Subnet.overlaps(candidate.localAddress, candidate.prefixLength,
                        other.localAddress, other.prefixLength)) {
                    rejectedCandidates.add(candidate.identity());
                    rejectedCandidates.add(other.identity());
                }
            }
        }
        for (LanNetworkPath candidate : eligibleCandidates) {
            if (rejectedCandidates.contains(candidate.identity())) continue;
            LanPathIdentity identity = candidate.identity();
            LanNetworkPath previous = selected.put(identity, candidate);
            if (previous != null && !samePath(previous, candidate))
                throw new IOException("Conflicting local LAN snapshots share one path identity");
        }
        List<LanNetworkPath> ordered = new ArrayList<>(selected.values());
        // Network enumeration order is not stable across Android callbacks/reboots. A
        // deterministic fingerprint prevents needless listener churn on identical snapshots.
        Collections.sort(ordered, (left, right) -> {
            int identityOrder = left.identity().stableKey().compareTo(right.identity().stableKey());
            return identityOrder != 0 ? identityOrder
                    : left.snapshotFingerprint().compareTo(right.snapshotFingerprint());
        });
        return new LanTransferPathSet(ordered, primaryWifiNetwork, primaryWifiRouteFingerprint);
    }

    private static boolean samePath(LanNetworkPath left, LanNetworkPath right) {
        return left.kind == right.kind
                && (left.network == null ? right.network == null : left.network.equals(right.network))
                && left.interfaceName.equals(right.interfaceName)
                && left.localAddress.equals(right.localAddress)
                && left.prefixLength == right.prefixLength
                && (left.broadcastAddress == null
                    ? right.broadcastAddress == null
                    : left.broadcastAddress.equals(right.broadcastAddress));
    }

    public List<LanNetworkPath> paths() { return paths; }
    public int size() { return paths.size(); }
    /** Snapshot-set fingerprint; changes when any member path configuration changes. */
    public String snapshotFingerprint() { return fingerprint; }

    /** Selected socket-bound Wi-Fi Network from this same enumeration, or null when absent/ambiguous. */
    public Network primaryWifiNetwork() { return primaryWifiNetwork; }

    /**
     * Full selected Wi-Fi LinkProperties fingerprint. Deliberately separate from the Path Set
     * fingerprint so route-only changes can rebind the primary socket without changing Path Identity.
     */
    public String primaryWifiRouteFingerprint() { return primaryWifiRouteFingerprint; }

    /** Compatibility alias for existing reconciliation code. */
    @Deprecated
    public String diagnosticFingerprint() { return snapshotFingerprint(); }

    public boolean containsIdentity(LanPathIdentity identity) {
        if (identity == null) return false;
        for (LanNetworkPath path : paths)
            if (identity.equals(path.identity())) return true;
        return false;
    }

    /** Compatibility lookup for callers that still hold a snapshot fingerprint. */
    public boolean containsFingerprint(String value) {
        if (value == null) return false;
        for (LanNetworkPath path : paths)
            if (value.equals(path.snapshotFingerprint())) return true;
        return false;
    }
}
