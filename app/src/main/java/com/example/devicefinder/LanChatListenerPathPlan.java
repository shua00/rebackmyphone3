package com.example.devicefinder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Deterministic plan for chat ingress listeners derived from an already validated LAN path set.
 *
 * This class performs no interface enumeration, probing, socket creation, or thread creation.
 * Callers build a path set only at an explicit network/topology reconciliation boundary.
 * A LOCAL_INTERFACE_CANDIDATE is not assumed to be an AP merely from its interface name; it
 * remains an unrepresented local LAN candidate whose exact-address bind must succeed.
 */
public final class LanChatListenerPathPlan {
    private final LanNetworkPath primary;
    private final List<LanNetworkPath> secondary;
    private final String fingerprint;

    private LanChatListenerPathPlan(LanNetworkPath primary, List<LanNetworkPath> secondary) {
        this.primary = primary;
        this.secondary = Collections.unmodifiableList(new ArrayList<>(secondary));
        StringBuilder key = new StringBuilder(primary.snapshotFingerprint());
        for (LanNetworkPath path : secondary) key.append("||").append(path.snapshotFingerprint());
        this.fingerprint = key.toString();
    }

    public static LanChatListenerPathPlan from(LanPathSet paths) {
        return from(paths, (android.net.Network) null);
    }

    /**
     * Prefer the same active Wi-Fi Network selected by the legacy primary socket binder.
     * This keeps the existing single-listener fast path and its path identity aligned when
     * Android exposes more than one Wi-Fi Network concurrently.
     */
    public static LanChatListenerPathPlan from(LanPathSet paths,
            android.net.Network preferredNetwork) {
        if (paths == null || paths.size() == 0)
            throw new IllegalArgumentException("A non-empty validated LAN path set is required");
        LanNetworkPath primary = null;
        List<LanNetworkPath> secondary = new ArrayList<>();
        if (preferredNetwork != null) {
            for (LanNetworkPath path : paths.paths()) {
                if (path == null) throw new IllegalArgumentException("Path set contains a null path");
                if (path.kind == LanNetworkPath.Kind.ANDROID_NETWORK
                        && preferredNetwork.equals(path.network)) {
                    primary = path;
                    break;
                }
            }
            if (primary == null)
                throw new IllegalArgumentException("Preferred Wi-Fi Network is absent from validated path set");
        }
        // Without an explicit preferred Network, prefer a ConnectivityManager-backed path.
        if (primary == null) {
            for (LanNetworkPath path : paths.paths()) {
                if (path == null) throw new IllegalArgumentException("Path set contains a null path");
                if (primary == null && path.kind == LanNetworkPath.Kind.ANDROID_NETWORK) {
                    primary = path;
                }
            }
        }
        if (primary == null) primary = paths.paths().get(0);
        return fromSelectedPrimary(paths, primary);
    }

    /** Retain a previously selected logical primary when current Wi-Fi selection is ambiguous. */
    public static LanChatListenerPathPlan from(LanPathSet paths,
            LanPathIdentity preferredIdentity) {
        if (paths == null || paths.size() == 0 || preferredIdentity == null)
            throw new IllegalArgumentException("A non-empty path set and preferred identity are required");
        for (LanNetworkPath path : paths.paths()) {
            if (path == null) throw new IllegalArgumentException("Path set contains a null path");
            if (preferredIdentity.equals(path.identity()))
                return fromSelectedPrimary(paths, path);
        }
        throw new IllegalArgumentException("Previously selected primary is absent from current path set");
    }

    private static LanChatListenerPathPlan fromSelectedPrimary(
            LanPathSet paths, LanNetworkPath primary) {
        List<LanNetworkPath> secondary = new ArrayList<>();
        for (LanNetworkPath path : paths.paths()) {
            if (path != primary) secondary.add(path);
        }
        return new LanChatListenerPathPlan(primary, secondary);
    }

    public LanNetworkPath primary() { return primary; }
    public List<LanNetworkPath> secondary() { return secondary; }

    /** Immutable complete snapshot used by fail-closed listener admission policies. */
    public List<LanNetworkPath> allPaths() {
        List<LanNetworkPath> paths = new ArrayList<>(1 + secondary.size());
        paths.add(primary);
        paths.addAll(secondary);
        return Collections.unmodifiableList(paths);
    }
    public int listenerCount() { return 1 + secondary.size(); }
    public boolean isMultiPath() { return !secondary.isEmpty(); }
    public String diagnosticFingerprint() { return fingerprint; }
}
