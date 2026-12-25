package com.example.devicefinder;

import android.content.Intent;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Event-only immutable snapshot of interfaces Android currently reports as tethered. */
public final class LanHotspotInterfaceRegistry {
    public static final String ACTION_TETHER_STATE_CHANGED =
            "android.net.conn.TETHER_STATE_CHANGED";
    private static final String EXTRA_ACTIVE_TETHER = "activeArray";
    private volatile Set<String> activeInterfaces = Collections.emptySet();

    /** Replace the complete active-tether snapshot; missing extras fail closed to empty. */
    public boolean updateFromTetherState(Intent intent) {
        if (intent == null || !ACTION_TETHER_STATE_CHANGED.equals(intent.getAction())) return false;
        String[] names = intent.getStringArrayExtra(EXTRA_ACTIVE_TETHER);
        Set<String> next = new HashSet<>();
        if (names != null) {
            for (String name : names) {
                if (name != null && !name.trim().isEmpty()) next.add(name.trim());
            }
        }
        activeInterfaces = Collections.unmodifiableSet(next);
        return true;
    }

    public Set<String> snapshot() { return activeInterfaces; }
}
