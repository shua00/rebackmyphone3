package com.example.devicefinder;

import java.util.HashMap;
import java.util.Map;

/**
 * In-memory, peer-scoped discovery backoff. A broadcast response from one peer must not
 * reset the retry budget of another missing fixed recipient. No timers or workers are owned here.
 */
final class LanPeerDiscoveryBackoff {
    static final String GLOBAL_SCOPE = "__lan_discovery_without_fixed_recipient__";
    static final long FIRST_RETRY_DELAY_MS = 60_000L;
    static final long SECOND_RETRY_DELAY_MS = 5L * 60L * 1000L;
    static final long MAX_RETRY_DELAY_MS = 15L * 60L * 1000L;

    private static final class State {
        int consecutiveMisses;
        long nextAllowedAtElapsedMs;
    }

    private final Map<String, State> states = new HashMap<>();

    synchronized boolean isDue(String peerId, long nowElapsedMs) {
        if (peerId == null || peerId.isEmpty()) return false;
        State state = states.get(peerId);
        return state == null || nowElapsedMs >= state.nextAllowedAtElapsedMs;
    }

    synchronized void recordMiss(String peerId, long nowElapsedMs) {
        if (peerId == null || peerId.isEmpty()) return;
        State state = states.get(peerId);
        if (state == null) {
            state = new State();
            states.put(peerId, state);
        }
        if (state.consecutiveMisses < Integer.MAX_VALUE) state.consecutiveMisses++;
        long delay = retryDelayMs(state.consecutiveMisses);
        state.nextAllowedAtElapsedMs = nowElapsedMs > Long.MAX_VALUE - delay
                ? Long.MAX_VALUE : nowElapsedMs + delay;
    }

    /**
     * Atomically records at most one miss per peer during an active backoff window.
     * Different discovery mechanisms may complete concurrently for the same peer.
     */
    synchronized boolean recordMissIfDue(String peerId, long nowElapsedMs) {
        if (!isDue(peerId, nowElapsedMs)) return false;
        recordMiss(peerId, nowElapsedMs);
        return true;
    }

    synchronized void recordVerified(String peerId) {
        if (peerId != null) states.remove(peerId);
    }

    synchronized long remainingDelayMs(String peerId, long nowElapsedMs, long firstProbeDelayMs) {
        if (peerId == null || peerId.isEmpty()) return Math.max(1L, firstProbeDelayMs);
        State state = states.get(peerId);
        if (state == null) return Math.max(1L, firstProbeDelayMs);
        return Math.max(1L, state.nextAllowedAtElapsedMs - nowElapsedMs);
    }

    synchronized int size() {
        return states.size();
    }

    synchronized int consecutiveMisses(String peerId) {
        State state = peerId == null ? null : states.get(peerId);
        return state == null ? 0 : state.consecutiveMisses;
    }

    synchronized void clear() {
        states.clear();
    }

    static long retryDelayMs(int consecutiveMisses) {
        if (consecutiveMisses <= 0) return 0L;
        if (consecutiveMisses == 1) return FIRST_RETRY_DELAY_MS;
        if (consecutiveMisses == 2) return SECOND_RETRY_DELAY_MS;
        return MAX_RETRY_DELAY_MS;
    }
}
