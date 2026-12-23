package com.example.devicefinder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bounded process-local reuse of already authenticated long-chat packets.
 * Identity is message + recipient; every hit rechecks all durable message identity fields.
 * Encoded packets are never shared across peers. Eviction only causes a safe rebuild.
 */
final class LanChatFragmentPacketCache {
    static final int MAX_ENTRIES = 8;
    static final long MAX_BYTES = 4L * 1024L * 1024L;
    static final long TTL_MS = 30L * 60L * 1000L;

    interface Builder { List<byte[]> build() throws Exception; }

    private static final class Entry {
        final String senderPeerId, targetPeerId, messageId, body;
        final long createdAtMs, cachedAtElapsedMs, bytes;
        final List<byte[]> packets;

        Entry(String sender, String target, String id, String body, long createdAt,
                long cachedAt, List<byte[]> packets, long bytes) {
            senderPeerId = sender; targetPeerId = target; messageId = id; this.body = body;
            createdAtMs = createdAt; cachedAtElapsedMs = cachedAt;
            this.packets = packets; this.bytes = bytes;
        }

        boolean matches(String sender, String target, String id, String candidateBody,
                long createdAt, long now) {
            return now >= cachedAtElapsedMs && now - cachedAtElapsedMs < TTL_MS
                    && createdAtMs == createdAt && senderPeerId.equals(sender)
                    && targetPeerId.equals(target) && messageId.equals(id)
                    && body.equals(candidateBody);
        }
    }

    private final LinkedHashMap<String, Entry> entries =
            new LinkedHashMap<>(16, 0.75f, true);
    private long cachedBytes, hits, misses, evictions;

    List<byte[]> getOrBuild(String senderPeerId, String targetPeerId, String messageId,
            String body, long createdAtMs, long nowElapsedMs, Builder builder) throws Exception {
        if (senderPeerId == null || targetPeerId == null || messageId == null
                || body == null || createdAtMs <= 0L || builder == null) {
            throw new IllegalArgumentException("Invalid fragment packet cache key");
        }
        final String key = messageId + "\u0000" + targetPeerId;
        synchronized (this) {
            expireLocked(nowElapsedMs);
            Entry entry = entries.get(key);
            if (entry != null && entry.matches(senderPeerId, targetPeerId, messageId,
                    body, createdAtMs, nowElapsedMs)) {
                hits++;
                return entry.packets;
            }
            if (entry != null) removeLocked(key, entry);
            misses++;
        }

        // Expensive crypto/encoding runs outside the monitor: unrelated peers never serialize.
        List<byte[]> built = builder.build();
        if (built == null || built.isEmpty()) {
            throw new IllegalStateException("Fragment packet builder returned no packets");
        }
        long packetBytes = 0L;
        for (byte[] packet : built) {
            if (packet == null || packet.length == 0) {
                throw new IllegalStateException("Fragment packet builder returned an invalid packet");
            }
            packetBytes += packet.length;
            if (packetBytes > MAX_BYTES) return built;
        }
        // Account for retained body chars and per-packet/list references as well as encoded bytes.
        long retainedBytes = packetBytes + body.length() * 2L + built.size() * 32L;
        if (retainedBytes > MAX_BYTES) return built;
        List<byte[]> immutable = Collections.unmodifiableList(new ArrayList<>(built));
        Entry replacement = new Entry(senderPeerId, targetPeerId, messageId, body,
                createdAtMs, nowElapsedMs, immutable, retainedBytes);
        synchronized (this) {
            expireLocked(nowElapsedMs);
            Entry prior = entries.put(key, replacement);
            if (prior != null) cachedBytes -= prior.bytes;
            cachedBytes += retainedBytes;
            trimLocked();
        }
        return immutable;
    }

    synchronized void clear() { entries.clear(); cachedBytes = 0L; }
    synchronized int sizeForTests() { return entries.size(); }
    synchronized long bytesForTests() { return cachedBytes; }
    synchronized long hitsForTests() { return hits; }
    synchronized long missesForTests() { return misses; }
    synchronized long evictionsForTests() { return evictions; }

    private void expireLocked(long nowElapsedMs) {
        Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next().getValue();
            if (nowElapsedMs < entry.cachedAtElapsedMs
                    || nowElapsedMs - entry.cachedAtElapsedMs >= TTL_MS) {
                cachedBytes -= entry.bytes;
                iterator.remove();
            }
        }
    }

    private void trimLocked() {
        Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator();
        while ((entries.size() > MAX_ENTRIES || cachedBytes > MAX_BYTES) && iterator.hasNext()) {
            Entry entry = iterator.next().getValue();
            cachedBytes -= entry.bytes;
            iterator.remove();
            evictions++;
        }
    }

    private void removeLocked(String key, Entry entry) {
        if (entries.remove(key, entry)) cachedBytes -= entry.bytes;
    }
}
