package com.example.devicefinder;

import java.util.Objects;

/**
 * Pure policy for the finite event-driven LAN peer recovery burst.
 * It owns no timer, thread, socket, or persistent state.
 */
final class LanPeerRecoveryProbePlan {
    private static final long[] PROBE_DELAYS_MS = {0L, 2_000L, 5_000L};

    private LanPeerRecoveryProbePlan() {}

    static long[] probeDelaysMs() {
        return PROBE_DELAYS_MS.clone();
    }

    static String burstKey(LanPathVersion pathVersion, long socketGeneration) {
        return pathVersion == null
                ? "legacy-socket-generation|" + socketGeneration
                : pathVersion.toString();
    }

    static boolean isSameDiscoveryWindow(long capturedWindowAt, long currentWindowAt) {
        return capturedWindowAt == currentWindowAt;
    }

    static boolean shouldDispatch(LanPathVersion capturedPathVersion,
            LanPathVersion currentPathVersion, long capturedEpoch, long currentEpoch,
            boolean serviceDestroyed, boolean listenerStillOwner,
            boolean socketStillCurrent, boolean pathPlanStillCurrent) {
        return !serviceDestroyed && listenerStillOwner && socketStillCurrent
                && pathPlanStillCurrent && capturedEpoch == currentEpoch
                && Objects.equals(capturedPathVersion, currentPathVersion);
    }
}
