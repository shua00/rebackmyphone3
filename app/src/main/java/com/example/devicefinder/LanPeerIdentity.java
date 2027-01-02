package com.example.devicefinder;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

/**
 * Durable local LAN peer identity.
 *
 * Existing IDs are retained verbatim. A new random UUID is created only when the
 * application state is demonstrably pristine; ambiguous/missing legacy identity
 * state fails closed rather than silently taking ownership of old peer/outbox data.
 */
final class LanPeerIdentity {
    private static final String PREFS = "device_finder_prefs";
    private static final String PEER_ID = "saved_device_id";
    private static final String INITIALIZED = "peer_identity_initialized_v1";
    private static final String TRANSFER_PREFS = "lan_transfer_secure_credentials";
    private static final String TRANSFER_CIPHER = "sealed_v1";
    private static final String CHAT_DATABASE = "lan_p2p_delivery.db";

    private LanPeerIdentity() {}

    static synchronized String resolve(Context context) {
        if (context == null) throw new IllegalArgumentException("Context is required");
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        SharedPreferences preferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (preferences.contains(PEER_ID)) {
            Object raw = preferences.getAll().get(PEER_ID);
            if (!(raw instanceof String)) {
                throw new IllegalStateException("Stored LAN peer identity is not a string");
            }
            String existing = (String) raw;
            validate(existing);
            return existing;
        }
        if (preferences.contains(INITIALIZED)) {
            throw new IllegalStateException("LAN peer identity marker exists but the identity is missing");
        }
        if (!isPristineInstall(app, preferences)) {
            throw new IllegalStateException(
                    "LAN peer identity is missing while prior application data exists; explicit recovery is required");
        }

        String generated = "android-" + UUID.randomUUID().toString();
        boolean saved = preferences.edit()
                .putString(PEER_ID, generated)
                .putBoolean(INITIALIZED, true)
                .commit();
        if (!saved) throw new IllegalStateException("Unable to persist the new LAN peer identity");

        Object persisted = preferences.getAll().get(PEER_ID);
        if (!(persisted instanceof String) || !generated.equals(persisted)) {
            throw new IllegalStateException("Persisted LAN peer identity could not be verified");
        }
        return generated;
    }

    private static boolean isPristineInstall(Context context, SharedPreferences preferences) {
        // TrackingService persists these lifecycle/readiness fields before its first identity lookup.
        // They are not user data and therefore do not make a clean install ambiguous.
        java.util.Set<String> startupOnly = new java.util.HashSet<>(java.util.Arrays.asList(
                "lan_listener_state_v1", "lan_listener_detail_v1", "lan_listener_updated_at_v1",
                "startup_stage_v1", "startup_outcome_v1", "startup_failure_v1",
                "startup_updated_at_v1", "startup_instance_v1", "startup_attempts_v1",
                "startup_previous_stage_v1", "startup_previous_outcome_v1",
                "startup_previous_failure_v1", "startup_previous_updated_at_v1"));
        for (String key : preferences.getAll().keySet()) {
            if (!startupOnly.contains(key)) return false;
        }
        if (context.getDatabasePath(CHAT_DATABASE).exists()) return false;
        SharedPreferences transfer = context.getSharedPreferences(TRANSFER_PREFS, Context.MODE_PRIVATE);
        return !transfer.contains(TRANSFER_CIPHER);
    }

    private static void validate(String value) {
        if (value == null || !value.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new IllegalStateException("Stored LAN peer identity is malformed; refusing identity replacement");
        }
    }
}
