package com.example.devicefinder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Transport-neutral immutable snapshot of independently observed local LAN paths.
 * Paths are endpoint observations, not peer identities or proof of cross-subnet reachability.
 */
public final class LanPathSet {
    private final List<LanNetworkPath> paths;
    private final String fingerprint;

    private LanPathSet(List<LanNetworkPath> paths) {
        this.paths = Collections.unmodifiableList(new ArrayList<>(paths));
        StringBuilder value = new StringBuilder();
        for (LanNetworkPath path : paths) {
            if (value.length() > 0) value.append("||");
            value.append(path.snapshotFingerprint());
        }
        this.fingerprint = value.toString();
    }

    /**
     * Build a complete path set from verified Android Wi-Fi paths and at most one
     * unrepresented local-interface candidate. Ambiguous AP candidates fail closed.
     */
    public static LanPathSet select(List<LanNetworkPath> androidNetworkPaths,
            List<LanNetworkPath> localCandidates, Set<String> excludedInterfaces)
            throws IOException {
        Map<LanPathIdentity, LanNetworkPath> selected = new LinkedHashMap<>();
        Set<String> representedInterfaces = new HashSet<>();
        Set<String> representedAddresses = new HashSet<>();

        if (androidNetworkPaths != null) {
            for (LanNetworkPath path : androidNetworkPaths) {
                if (path == null) continue;
                if (!LanPathValidator.isCompleteAndroidNetworkPath(path))
                    throw new IOException("Incomplete Android LAN path");
                LanPathIdentity key = path.identity();
                LanNetworkPath previous = selected.put(key, path);
                if (previous != null && !samePath(previous, path))
                    throw new IOException("Conflicting Android LAN snapshots share one path identity");
                representedInterfaces.add(path.interfaceName);
                representedAddresses.add(path.localAddress.getHostAddress());
            }
        }

        List<LanNetworkPath> eligibleCandidates = new ArrayList<>();
        if (localCandidates != null) {
            for (LanNetworkPath candidate : localCandidates) {
                if (!LanPathValidator.isCompleteLocalInterfaceCandidate(candidate)) continue;
                if (excludedInterfaces != null && excludedInterfaces.contains(candidate.interfaceName))
                    continue;
                if (representedInterfaces.contains(candidate.interfaceName)
                        || representedAddresses.contains(candidate.localAddress.getHostAddress())
                        || overlapsSelectedSubnet(candidate, selected.values()))
                    continue;
                eligibleCandidates.add(candidate);
            }
        }

        if (eligibleCandidates.size() > 1) {
            if (selected.isEmpty())
                throw new IOException("Multiple unrepresented LAN candidates; refusing ambiguous AP path");
            eligibleCandidates.clear();
        }
        if (eligibleCandidates.size() == 1) {
            LanNetworkPath candidate = eligibleCandidates.get(0);
            LanPathIdentity identity = candidate.identity();
            LanNetworkPath previous = selected.put(identity, candidate);
            if (previous != null && !samePath(previous, candidate))
                throw new IOException("Conflicting local LAN snapshots share one path identity");
        }

        List<LanNetworkPath> ordered = new ArrayList<>(selected.values());
        Collections.sort(ordered, (left, right) -> {
            int identityOrder = left.identity().stableKey().compareTo(right.identity().stableKey());
            return identityOrder != 0 ? identityOrder
                    : left.snapshotFingerprint().compareTo(right.snapshotFingerprint());
        });
        return new LanPathSet(ordered);
    }

    /**
     * An unrepresented interface is not an independent LAN path when its IPv4 subnet
     * overlaps a Network-backed path already in the snapshot. This rejects duplicate
     * host-side interfaces (for example emulator radio0 beside wlan0) without relying
     * on OEM interface names; distinct-subnet AP/tether candidates remain eligible.
     */
    private static boolean overlapsSelectedSubnet(LanNetworkPath candidate,
            Iterable<LanNetworkPath> selectedPaths) {
        int candidateAddress = ipv4Value(candidate.localAddress.getAddress());
        for (LanNetworkPath selected : selectedPaths) {
            int prefix = Math.min(candidate.prefixLength, selected.prefixLength);
            int mask = (int) (0xffffffffL << (32 - prefix));
            int selectedAddress = ipv4Value(selected.localAddress.getAddress());
            if ((candidateAddress & mask) == (selectedAddress & mask)) return true;
        }
        return false;
    }

    private static int ipv4Value(byte[] address) {
        return ((address[0] & 255) << 24) | ((address[1] & 255) << 16)
                | ((address[2] & 255) << 8) | (address[3] & 255);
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
    public String snapshotFingerprint() { return fingerprint; }
    public boolean containsIdentity(LanPathIdentity identity) {
        if (identity == null) return false;
        for (LanNetworkPath path : paths)
            if (identity.equals(path.identity())) return true;
        return false;
    }
    public boolean containsFingerprint(String value) {
        if (value == null) return false;
        for (LanNetworkPath path : paths)
            if (value.equals(path.snapshotFingerprint())) return true;
        return false;
    }
}
