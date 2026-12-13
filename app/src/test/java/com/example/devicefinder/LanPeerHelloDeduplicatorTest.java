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

    @Test public void duplicateCopyExtendsOnlyItsOwnSuppressionWindow() {
        LanPeerHelloDeduplicator deduplicator = new LanPeerHelloDeduplicator();
        assertTrue(deduplicator.shouldAccept("peer-a", "nonce-a", "path-a", 100L));
        assertTrue(deduplicator.shouldAccept("peer-b", "nonce-b", "path-a", 200L));
        assertFalse(deduplicator.shouldAccept("peer-a", "nonce-a", "path-a", 4_000L));
        assertFalse("touched peer entry remains suppressed",
                deduplicator.shouldAccept("peer-a", "nonce-a", "path-a", 4_500L));
        assertTrue("untouched peer entry expires from its original timestamp",
                deduplicator.shouldAccept("peer-b", "nonce-b", "path-a",
                        200L + LanPeerHelloDeduplicator.WINDOW_MS));
        assertTrue("touched entry expires after the latest duplicate",
                deduplicator.shouldAccept("peer-a", "nonce-a", "path-a",
                        4_500L + LanPeerHelloDeduplicator.WINDOW_MS));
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
