package com.example.devicefinder;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded per-path duplicate suppression for one HELLO nonce arriving on both the
 * normal UNICAST port and a receive-only AP broadcast-ingress port.
 */
final class LanPeerHelloDeduplicator {
    static final long WINDOW_MS = 5_000L;
    static final int MAX_ENTRIES = 256;

    private final LinkedHashMap<String, Long> seen = new LinkedHashMap<>(16, 0.75f, true);

    synchronized boolean shouldAccept(String peerId, String nonce, String pathFingerprint,
            long nowElapsedMs) {
        if (peerId == null || peerId.isEmpty() || nonce == null || nonce.isEmpty()
                || pathFingerprint == null || pathFingerprint.isEmpty() || nowElapsedMs < 0L) {
            return false;
        }
        Iterator<Map.Entry<String, Long>> iterator = seen.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (nowElapsedMs - entry.getValue() >= WINDOW_MS) iterator.remove();
            else break;
        }
        String key = peerId + "|" + pathFingerprint + "|" + nonce;
        Long previous = seen.get(key);
        if (previous != null && nowElapsedMs - previous < WINDOW_MS) {
            // Touch the entry so expiry follows the latest duplicate, not its first copy.
            seen.put(key, nowElapsedMs);
            return false;
        }
        seen.put(key, nowElapsedMs);
        while (seen.size() > MAX_ENTRIES) {
            Iterator<String> eldest = seen.keySet().iterator();
            if (!eldest.hasNext()) break;
            eldest.next();
            eldest.remove();
        }
        return true;
    }

    synchronized int size() {
        return seen.size();
    }
}
