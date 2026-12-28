package com.example.devicefinder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Compatibility selector; validation rules are centralized in LanPathValidator. */
public final class LanTransferPathSelector {
    private LanTransferPathSelector() { }

    public static LanNetworkPath select(LanNetworkPath preferredNetworkPath,
            List<LanNetworkPath> localCandidates) throws IOException {
        if (preferredNetworkPath != null) {
            if (!LanPathValidator.isCompleteAndroidNetworkPath(preferredNetworkPath))
                throw new IOException("Preferred Android LAN path is incomplete");
            return preferredNetworkPath;
        }
        List<LanNetworkPath> eligible = new ArrayList<>();
        if (localCandidates != null) {
            for (LanNetworkPath candidate : localCandidates) {
                if (candidate != null
                        && candidate.kind == LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE
                        && candidate.network == null) {
                    if (!LanPathValidator.isCompleteLocalInterfaceCandidate(candidate))
                        throw new IOException("Local LAN interface candidate is incomplete");
                    eligible.add(candidate);
                }
            }
        }
        if (eligible.isEmpty()) throw new IOException("No unambiguous local LAN interface candidate");
        if (eligible.size() != 1)
            throw new IOException("Multiple local LAN interface candidates; refusing ambiguous path");
        return eligible.get(0);
    }
}
