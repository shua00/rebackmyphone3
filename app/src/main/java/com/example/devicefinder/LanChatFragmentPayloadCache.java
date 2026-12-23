package com.example.devicefinder;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Small demand-filled cache of immutable message-scoped fragment payloads.
 * It never caches target-specific authenticated packets and starts no worker/timer.
 */
// TS 2026-12-23 B3: bounded, lazy fragment payload reuse across target/window dispatches.
final class LanChatFragmentPayloadCache {
    static final int MAX_ENTRIES = 4;
    static final int MAX_BASE64_CHARS = 768 * 1024;
    // Short-lived send-path reuse only; expiry is lazy and never wakes an idle service.
    static final long TTL_MS = 2L * 60L * 1000L;

    private static final class Entry {
        final String body;
        final LanP2pFragments.PreparedMessage prepared;
        final long expiresAtMs;
        final int chars;

        Entry(String body, LanP2pFragments.PreparedMessage prepared, long expiresAtMs, int chars) {
            this.body = body;
            this.prepared = prepared;
            this.expiresAtMs = expiresAtMs;
            this.chars = chars;
        }
    }

    private final LinkedHashMap<String, Entry> entries =
            new LinkedHashMap<>(8, 0.75f, true);
    private int cachedChars;
    private boolean closed;

    synchronized LanP2pFragments.PreparedMessage getOrPrepare(
            String messageId, String body, long nowElapsedMs) throws Exception {
        if (messageId == null || messageId.isEmpty() || body == null || nowElapsedMs < 0L) {
            throw new IllegalArgumentException("Invalid fragment cache key or body");
        }
        // A teardown racing an already-running send may still need the payload, but must
        // not repopulate memory after the Service has released its cache.
        if (closed) return LanP2pFragments.prepare(body);
        pruneExpired(nowElapsedMs);
        Entry existing = entries.get(messageId);
        if (existing != null) {
            if (existing.body.equals(body)) return existing.prepared;
            remove(messageId, existing);
        }

        LanP2pFragments.PreparedMessage prepared = LanP2pFragments.prepare(body);
        int chars = 0;
        for (LanP2pFragments.Fragment fragment : prepared.fragments) {
            chars += fragment.base64Data.length();
        }
        if (chars <= 0 || chars > MAX_BASE64_CHARS) return prepared;

        long expiresAt = nowElapsedMs > Long.MAX_VALUE - TTL_MS
                ? Long.MAX_VALUE : nowElapsedMs + TTL_MS;
        entries.put(messageId, new Entry(body, prepared, expiresAt, chars));
        cachedChars += chars;
        while (entries.size() > MAX_ENTRIES || cachedChars > MAX_BASE64_CHARS) {
            Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator();
            if (!iterator.hasNext()) break;
            Map.Entry<String, Entry> eldest = iterator.next();
            cachedChars -= eldest.getValue().chars;
            iterator.remove();
        }
        return prepared;
    }

    synchronized void clear() {
        entries.clear();
        cachedChars = 0;
    }

    synchronized void close() {
        clear();
        closed = true;
    }

    synchronized int size() { return entries.size(); }
    synchronized int cachedChars() { return cachedChars; }

    private void pruneExpired(long nowElapsedMs) {
        Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next().getValue();
            if (entry.expiresAtMs <= nowElapsedMs) {
                cachedChars -= entry.chars;
                iterator.remove();
            }
        }
    }

    private void remove(String messageId, Entry entry) {
        Entry current = entries.get(messageId);
        if (current == entry) {
            entries.remove(messageId);
            cachedChars -= entry.chars;
        }
    }
}
