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
    private static final java.util.concurrent.atomic.AtomicLong NEXT_INSTANCE_TOKEN =
            new java.util.concurrent.atomic.AtomicLong();

    private final long instanceToken;
    private final LanNetworkPath primary;
    private final List<LanNetworkPath> secondary;
    private final String fingerprint;

    private LanChatListenerPathPlan(LanNetworkPath primary, List<LanNetworkPath> secondary) {
        long token = NEXT_INSTANCE_TOKEN.incrementAndGet();
        if (token <= 0L) throw new IllegalStateException("Path Plan instance token space exhausted");
        this.instanceToken = token;
        this.primary = primary;
        this.secondary = Collections.unmodifiableList(new ArrayList<>(secondary));
        StringBuilder key = new StringBuilder(primary.snapshotFingerprint());
        for (LanNetworkPath path : secondary) key.append("||").append(path.snapshotFingerprint());
        this.fingerprint = key.toString();
    }

    public static LanChatListenerPathPlan from(LanTransferPathSet paths) {
        return from(paths, null);
    }

    /**
     * Prefer the same active Wi-Fi Network selected by the legacy primary socket binder.
     * This keeps the existing single-listener fast path and its path identity aligned when
     * Android exposes more than one Wi-Fi Network concurrently.
     */
    public static LanChatListenerPathPlan from(LanTransferPathSet paths,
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
        for (LanNetworkPath path : paths.paths()) {
            if (path != primary) secondary.add(path);
        }
        return new LanChatListenerPathPlan(primary, secondary);
    }

    /** Primary Lease authorization uses the Lifecycle Snapshot, never a transport-change digest. */
    static String primaryListenerFingerprint(LanNetworkPath plannedPrimaryPath,
            String legacyTransportFingerprint) {
        return plannedPrimaryPath != null
                ? plannedPrimaryPath.snapshotFingerprint()
                : legacyTransportFingerprint;
    }

    /** Snapshot-only changes retire the concrete primary resource, not the logical Path Generation. */
    static boolean primaryListenerSnapshotIsStale(LanChatListenerInstance active,
            LanPathLifecycle.Snapshot current) {
        if (active == null || active.pathVersion == null || current == null) return false;
        String expected = current.pathSnapshotFingerprint(active.pathVersion.pathIdentity);
        return expected != null && !expected.equals(active.pathFingerprint);
    }

    /**
     * A still-live old Path may cease to be the selected primary when Android changes its
     * preferred Wi-Fi Network. The old Path Generation remains valid, but its primary listener
     * role must move to the newly selected path; otherwise the new primary has no owner.
     */
    static boolean primaryListenerPathDiffersFromPlan(
            LanChatListenerInstance active, LanChatListenerPathPlan plan) {
        return active != null && active.pathVersion != null && plan != null
                && !plan.primary().identity().equals(active.pathVersion.pathIdentity);
    }

    /** True only for the exact immutable plan object captured by a discovery window. */
    boolean isSamePlanInstance(LanChatListenerPathPlan candidate) {
        return this == candidate;
    }

    /** Unique process-local identity used only to scope in-flight work de-duplication. */
    long instanceToken() { return instanceToken; }

    public LanNetworkPath primary() { return primary; }
    public List<LanNetworkPath> secondary() { return secondary; }
    public int listenerCount() { return 1 + secondary.size(); }
    public boolean isMultiPath() { return !secondary.isEmpty(); }
    public String diagnosticFingerprint() { return fingerprint; }
}
