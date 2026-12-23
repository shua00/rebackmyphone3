package com.example.devicefinder;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class LanChatFragmentPacketCacheTest {
    private static List<byte[]> packets(int count, int bytesEach) {
        List<byte[]> result = new ArrayList<>();
        for (int i = 0; i < count; i++) result.add(new byte[bytesEach]);
        return result;
    }

    private static LanChatFragmentPacketCache.Builder builder(
            AtomicInteger calls, int count, int bytesEach) {
        return () -> { calls.incrementAndGet(); return packets(count, bytesEach); };
    }

    @Test public void repeatedAckContinuationReusesTargetScopedAuthenticatedPackets() throws Exception {
        LanChatFragmentPacketCache cache = new LanChatFragmentPacketCache();
        AtomicInteger builds = new AtomicInteger();
        List<byte[]> first = cache.getOrBuild("sender", "peer-A", "message-1",
                "long body", 100L, 1000L, builder(builds, 378, 900));
        List<byte[]> second = cache.getOrBuild("sender", "peer-A", "message-1",
                "long body", 100L, 1100L, builder(builds, 378, 900));
        assertSame(first, second);
        assertEquals(1, builds.get());
        assertEquals(1L, cache.hitsForTests());
        assertEquals(378L * 900L + "long body".length() * 2L + 378L * 32L,
                cache.bytesForTests());
    }

    @Test public void authenticatedPacketBytesAreNeverSharedAcrossRecipients() throws Exception {
        LanChatFragmentPacketCache cache = new LanChatFragmentPacketCache();
        AtomicInteger builds = new AtomicInteger();
        List<byte[]> peerA = cache.getOrBuild("sender", "peer-A", "message-1",
                "same body", 100L, 1000L, builder(builds, 4, 100));
        List<byte[]> peerB = cache.getOrBuild("sender", "peer-B", "message-1",
                "same body", 100L, 1000L, builder(builds, 4, 100));
        assertNotSame(peerA, peerB);
        assertEquals(2, builds.get());
        assertEquals(2, cache.sizeForTests());
    }

    @Test public void changedBodyTimestampOrSenderCannotReuseOldAuthentication() throws Exception {
        LanChatFragmentPacketCache cache = new LanChatFragmentPacketCache();
        AtomicInteger builds = new AtomicInteger();
        cache.getOrBuild("sender", "peer", "message", "body-A", 100L, 1000L,
                builder(builds, 2, 10));
        cache.getOrBuild("sender", "peer", "message", "body-B", 100L, 1001L,
                builder(builds, 2, 10));
        cache.getOrBuild("sender", "peer", "message", "body-B", 101L, 1002L,
                builder(builds, 2, 10));
        cache.getOrBuild("other-sender", "peer", "message", "body-B", 101L, 1003L,
                builder(builds, 2, 10));
        assertEquals(4, builds.get());
        assertEquals(1, cache.sizeForTests());
    }

    @Test public void expiryAndServiceClearCauseSafeRebuild() throws Exception {
        LanChatFragmentPacketCache cache = new LanChatFragmentPacketCache();
        AtomicInteger builds = new AtomicInteger();
        cache.getOrBuild("sender", "peer", "message", "body", 100L, 1000L,
                builder(builds, 2, 10));
        cache.getOrBuild("sender", "peer", "message", "body", 100L,
                1000L + LanChatFragmentPacketCache.TTL_MS, builder(builds, 2, 10));
        assertEquals(2, builds.get());
        assertEquals(1, cache.sizeForTests());
        cache.clear();
        assertEquals(0, cache.sizeForTests());
        assertEquals(0L, cache.bytesForTests());
        cache.getOrBuild("sender", "peer", "message", "body", 100L,
                1001L + LanChatFragmentPacketCache.TTL_MS, builder(builds, 2, 10));
        assertEquals(3, builds.get());
    }

    @Test public void entryAndByteBoundsEvictLeastRecentlyUsedWithoutBackgroundWork() throws Exception {
        LanChatFragmentPacketCache cache = new LanChatFragmentPacketCache();
        AtomicInteger builds = new AtomicInteger();
        for (int i = 0; i < LanChatFragmentPacketCache.MAX_ENTRIES + 1; i++) {
            cache.getOrBuild("sender", "peer", "message-" + i, "body", 100L, 1000L,
                    builder(builds, 1, 100));
        }
        assertEquals(LanChatFragmentPacketCache.MAX_ENTRIES, cache.sizeForTests());
        assertTrue(cache.evictionsForTests() >= 1);
        assertTrue(cache.bytesForTests() <= LanChatFragmentPacketCache.MAX_BYTES);
        cache.getOrBuild("sender", "peer", "oversize", "body", 100L, 1000L,
                builder(builds, 1, (int) LanChatFragmentPacketCache.MAX_BYTES + 1));
        assertTrue(cache.bytesForTests() <= LanChatFragmentPacketCache.MAX_BYTES);
    }
}
