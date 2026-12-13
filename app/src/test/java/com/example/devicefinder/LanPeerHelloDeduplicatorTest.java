package com.example.devicefinder;

import static org.junit.Assert.*;

import org.junit.Test;

public class LanPeerHelloDeduplicatorTest {
    @Test public void suppressesDuplicateNonceOnlyWithinSamePeerAndPath() {
        LanPeerHelloDeduplicator deduplicator = new LanPeerHelloDeduplicator();
        assertTrue(deduplicator.shouldAccept("peer-a", "nonce-1", "path-a", 100L));
        assertFalse(deduplicator.shouldAccept("peer-a", "nonce-1", "path-a", 101L));
        assertTrue("same nonce on another path is an independent route proof",
                deduplicator.shouldAccept("peer-a", "nonce-1", "path-b", 101L));
        assertTrue("another peer has an independent identity",
                deduplicator.shouldAccept("peer-b", "nonce-1", "path-a", 101L));
    }

    @Test public void duplicateMayBeAcceptedAfterTheBoundedWindow() {
        LanPeerHelloDeduplicator deduplicator = new LanPeerHelloDeduplicator();
        assertTrue(deduplicator.shouldAccept("peer-a", "nonce-1", "path-a", 100L));
        assertFalse(deduplicator.shouldAccept("peer-a", "nonce-1", "path-a",
                100L + LanPeerHelloDeduplicator.WINDOW_MS - 1L));
        assertTrue(deduplicator.shouldAccept("peer-a", "nonce-1", "path-a",
                100L + LanPeerHelloDeduplicator.WINDOW_MS));
    }

    @Test public void rejectsIncompleteIdentityAndBoundsMemory() {
        LanPeerHelloDeduplicator deduplicator = new LanPeerHelloDeduplicator();
        assertFalse(deduplicator.shouldAccept("", "nonce", "path", 1L));
        assertFalse(deduplicator.shouldAccept("peer", "", "path", 1L));
        assertFalse(deduplicator.shouldAccept("peer", "nonce", "", 1L));
        for (int i = 0; i < LanPeerHelloDeduplicator.MAX_ENTRIES + 10; i++) {
            assertTrue(deduplicator.shouldAccept("peer", "nonce-" + i, "path", 10L + i));
        }
        assertEquals(LanPeerHelloDeduplicator.MAX_ENTRIES, deduplicator.size());
    }
}
