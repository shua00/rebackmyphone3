package com.example.devicefinder;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Compatibility view for file-transfer consumers over the transport-neutral LAN Path Set.
 * It does not own topology discovery or duplicate the immutable path collection.
 */
public final class LanTransferPathSet {
    private final LanPathSet delegate;

    private LanTransferPathSet(LanPathSet delegate) {
        if (delegate == null) throw new IllegalArgumentException("A shared LAN Path Set is required");
        this.delegate = delegate;
    }

    public static LanTransferPathSet from(LanPathSet paths) {
        return new LanTransferPathSet(paths);
    }

    /** Compatibility factory; topology selection is implemented only by the common Path Set. */
    public static LanTransferPathSet select(List<LanNetworkPath> androidNetworkPaths,
            List<LanNetworkPath> localCandidates, Set<String> excludedInterfaces)
            throws IOException {
        return from(LanPathSet.select(androidNetworkPaths, localCandidates, excludedInterfaces));
    }

    /** Returns the exact immutable list shared with Chat and the common lifecycle. */
    public List<LanNetworkPath> paths() { return delegate.paths(); }
    public int size() { return delegate.size(); }
    public String snapshotFingerprint() { return delegate.snapshotFingerprint(); }

    /** Compatibility alias for existing reconciliation code. */
    @Deprecated
    public String diagnosticFingerprint() { return snapshotFingerprint(); }

    public boolean containsIdentity(LanPathIdentity identity) {
        return delegate.containsIdentity(identity);
    }

    public boolean containsFingerprint(String value) {
        return delegate.containsFingerprint(value);
    }
}
