package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatFragmentPayloadCacheTest {
    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    @Test public void sameMessageReusesOneImmutablePayloadAcrossTargetsAndWindows() throws Exception {
        LanChatFragmentPayloadCache cache = new LanChatFragmentPayloadCache();
        String body = repeat('a', 4097);
        LanP2pFragments.PreparedMessage first = cache.getOrPrepare("message-a", body, 100L);
        LanP2pFragments.PreparedMessage second = cache.getOrPrepare("message-a", body, 200L);
        assertSame(first, second);
        assertEquals(1, cache.size());
        assertTrue(cache.cachedChars() > 0);
        try {
            first.fragments.clear();
            fail("prepared fragment list must be immutable");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
        cache.clear();
        assertEquals(0, cache.size());
        assertEquals(0, cache.cachedChars());
    }

    @Test public void changedBodyUnderSameMessageIdReplacesOldPayload() throws Exception {
        LanChatFragmentPayloadCache cache = new LanChatFragmentPayloadCache();
        LanP2pFragments.PreparedMessage first =
                cache.getOrPrepare("message-b", repeat('b', 901), 100L);
        LanP2pFragments.PreparedMessage second =
                cache.getOrPrepare("message-b", repeat('c', 901), 200L);
        assertNotSame(first, second);
        assertNotEquals(first.sha256, second.sha256);
        assertEquals(1, cache.size());
    }

    @Test public void expiredEntriesAreRemovedLazilyWithoutTimer() throws Exception {
        LanChatFragmentPayloadCache cache = new LanChatFragmentPayloadCache();
        LanP2pFragments.PreparedMessage first =
                cache.getOrPrepare("message-c", repeat('d', 901), 100L);
        LanP2pFragments.PreparedMessage second =
                cache.getOrPrepare("message-c", repeat('d', 901),
                        100L + LanChatFragmentPayloadCache.TTL_MS);
        assertNotSame(first, second);
        assertEquals(1, cache.size());
    }

    @Test public void closedCacheDoesNotRetainPayloadFromInFlightTeardownWork() throws Exception {
        LanChatFragmentPayloadCache cache = new LanChatFragmentPayloadCache();
        cache.getOrPrepare("message-close", repeat('f', 901), 100L);
        cache.close();
        LanP2pFragments.PreparedMessage afterClose =
                cache.getOrPrepare("message-after-close", repeat('g', 901), 200L);
        assertNotNull(afterClose);
        assertEquals(0, cache.size());
        assertEquals(0, cache.cachedChars());
    }

    @Test public void entryCountAndPayloadBudgetEvictLeastRecentlyUsedEntries() throws Exception {
        LanChatFragmentPayloadCache cache = new LanChatFragmentPayloadCache();
        String body = repeat('e', 901);
        for (int i = 0; i < LanChatFragmentPayloadCache.MAX_ENTRIES; i++) {
            cache.getOrPrepare("message-" + i, body, 100L + i);
        }
        assertEquals(LanChatFragmentPayloadCache.MAX_ENTRIES, cache.size());
        cache.getOrPrepare("message-new", body, 200L);
        assertEquals(LanChatFragmentPayloadCache.MAX_ENTRIES, cache.size());
        assertTrue(cache.cachedChars() <= LanChatFragmentPayloadCache.MAX_BASE64_CHARS);
        assertNotNull(cache.getOrPrepare("message-new", body, 201L));
    }
}
