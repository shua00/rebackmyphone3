package com.example.devicefinder;

import android.content.Intent;

/**
 * Last explicitly observed platform Soft AP state.
 *
 * UNKNOWN is intentional: broadcasts may be unavailable or may not have been delivered
 * since service startup. Tethering events are not evidence of Wi-Fi Soft AP state.
 */
enum LanHotspotState {
    UNKNOWN,
    DISABLING,
    DISABLED,
    ENABLING,
    ENABLED,
    FAILED;

    private static final String EXTRA_WIFI_AP_STATE = "wifi_state";

    /** Only stable/terminal Soft AP observations may publish a new Path Snapshot. */
    boolean shouldReconcilePathSnapshot() {
        return this == ENABLED || this == DISABLED || this == FAILED;
    }

    static LanHotspotState fromBroadcastIntent(Intent intent) {
        if (intent == null || !intent.hasExtra(EXTRA_WIFI_AP_STATE)) return UNKNOWN;
        return fromPlatformState(intent.getIntExtra(EXTRA_WIFI_AP_STATE, -1));
    }

    static LanHotspotState fromPlatformState(int state) {
        switch (state) {
            case 10: return DISABLING;
            case 11: return DISABLED;
            case 12: return ENABLING;
            case 13: return ENABLED;
            case 14: return FAILED;
            default: return UNKNOWN;
        }
    }
}
