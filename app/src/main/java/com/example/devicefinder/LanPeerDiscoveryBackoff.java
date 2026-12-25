package com.example.devicefinder;

import java.util.HashMap;
import java.util.Map;

/**
 * TS 2026-12-25: peer-scoped, in-memory discovery backoff state.
 * Owns policy and reservation identity only; it never owns a worker or timer.
 */
final class LanPeerDiscoveryBackoff {
    static final String GLOBAL_SCOPE = "__lan_discovery_without_fixed_recipient__";
    static final long FIRST_RETRY_DELAY_MS = 60_000L;
    static final long SECOND_RETRY_DELAY_MS = 300_000L;
    static final long MAX_RETRY_DELAY_MS = 900_000L;

    private static final class State {
        int misses;
        long deadlineElapsedMs;
    }

    private final Map<String, State> states = new HashMap<>();
    private final Map<String, String> reservations = new HashMap<>();

    synchronized boolean isDue(String peerId, long nowElapsedMs) {
        if (peerId == null || peerId.isEmpty() || reservations.containsKey(peerId)) return false;
        State state = states.get(peerId);
        return state == null || nowElapsedMs >= state.deadlineElapsedMs;
    }

    /** Reserve a due probe. Reservation never increments the confirmed miss count. */
    synchronized boolean reserve(String peerId, String token, long nowElapsedMs) {
        if (peerId == null || peerId.isEmpty() || token == null || token.isEmpty()
                || !isDue(peerId, nowElapsedMs)) return false;
        reservations.put(peerId, token);
        return true;
    }

    /** Release only the reservation still owned by this token. */
    synchronized boolean release(String peerId, String token) {
        if (peerId == null || token == null || !token.equals(reservations.get(peerId))) return false;
        reservations.remove(peerId);
        return true;
    }

    /**
     * Convert a live reservation into one confirmed miss after a real dispatch timeout.
     * Stale callbacks cannot consume a newer reservation.
     */
    synchronized boolean confirmMiss(String peerId, String token, long nowElapsedMs) {
        if (!release(peerId, token)) return false;
        recordMiss(peerId, nowElapsedMs);
        return true;
    }

    /** Atomic completion path for mechanisms without a directed reservation. */
    synchronized boolean recordMissIfDue(String peerId, long nowElapsedMs) {
        if (peerId == null || peerId.isEmpty() || reservations.containsKey(peerId) || !isDue(peerId, nowElapsedMs)) {
            return false;
        }
        recordMiss(peerId, nowElapsedMs);
        return true;
    }

    private void recordMiss(String peerId, long nowElapsedMs) {
        State state = states.get(peerId);
        if (state == null) {
            state = new State();
            states.put(peerId, state);
        }
        if (state.misses < Integer.MAX_VALUE) state.misses++;
        long delay = retryDelayMs(state.misses);
        state.deadlineElapsedMs = nowElapsedMs > Long.MAX_VALUE - delay
                ? Long.MAX_VALUE : nowElapsedMs + delay;
    }

    synchronized void recordVerified(String peerId) {
        if (peerId == null) return;
        states.remove(peerId);
        reservations.remove(peerId);
    }

    /** A trusted path invalidation invalidates all peer state and in-flight reservations. */
    synchronized void clear() {
        states.clear();
        reservations.clear();
    }

    synchronized long deadlineElapsedMs(String peerId) {
        State state = peerId == null ? null : states.get(peerId);
        return state == null ? 0L : state.deadlineElapsedMs;
    }

    synchronized int consecutiveMisses(String peerId) {
        State state = peerId == null ? null : states.get(peerId);
        return state == null ? 0 : state.misses;
    }

    synchronized int size() { return states.size(); }

    static long retryDelayMs(int misses) {
        if (misses <= 0) return 0L;
        if (misses == 1) return FIRST_RETRY_DELAY_MS;
        if (misses == 2) return SECOND_RETRY_DELAY_MS;
        return MAX_RETRY_DELAY_MS;
    }
}
