package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanP2pFragmentsTest {
    private interface ThrowingAction { void run() throws Exception; }

    private static void assertThrows(Class<? extends Throwable> expected,
                                     ThrowingAction action) {
        try {
            action.run();
        } catch (Throwable actual) {
            assertTrue("unexpected exception: " + actual, expected.isInstance(actual));
            return;
        }
        fail("expected " + expected.getSimpleName());
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    @Test public void cheapAdmissionValidationCountsUtf8AndRejectsInvalidOrOversizedBodies() {
        assertEquals(1, LanP2pFragments.validateMessageBody("a"));
        assertEquals(2, LanP2pFragments.validateMessageBody("é"));
        assertEquals(3, LanP2pFragments.validateMessageBody("中"));
        assertEquals(4, LanP2pFragments.validateMessageBody("🙂"));
        assertEquals(300, LanP2pFragments.validateMessageBody(repeat('x', 300)));
        assertEquals(LanP2pFragments.MAX_MESSAGE_BYTES,
                LanP2pFragments.validateMessageBody(repeat('x', LanP2pFragments.MAX_MESSAGE_BYTES)));
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pFragments.validateMessageBody(repeat('x', LanP2pFragments.MAX_MESSAGE_BYTES + 1)));
        assertThrows(IllegalArgumentException.class, () -> LanP2pFragments.validateMessageBody(""));
        assertThrows(IllegalArgumentException.class, () -> LanP2pFragments.validateMessageBody(null));
        assertThrows(IllegalArgumentException.class, () -> LanP2pFragments.validateMessageBody(Character.toString((char) 0xD800)));
        assertThrows(IllegalArgumentException.class, () -> LanP2pFragments.validateMessageBody(Character.toString((char) 0xDC00)));
    }

    @Test public void protocolPreflightReportsExactUtf8AndFragmentBoundaries() {
        LanP2pFragments.Preflight shortBody = LanP2pFragments.preflightMessageBody(repeat('a', 300));
        assertEquals(300, shortBody.totalBytes);
        assertEquals(1, shortBody.fragmentCount);
        assertFalse(shortBody.fragmented);
        LanP2pFragments.Preflight longBody = LanP2pFragments.preflightMessageBody(repeat('b', 301));
        assertEquals(301, longBody.totalBytes);
        assertEquals(2, longBody.fragmentCount);
        assertTrue(longBody.fragmented);
        assertEquals(4, LanP2pFragments.preflightMessageBody("🙂").totalBytes);
    }

    @Test public void preparedMessageIsImmutableAndMatchesLegacySplitWirePayload() throws Exception {
        String body = repeat('中', 401);
        LanP2pFragments.PreparedMessage prepared = LanP2pFragments.prepare(body);
        List<LanP2pFragments.Fragment> split = LanP2pFragments.split(body);
        assertEquals(prepared.totalBytes, prepared.fragments.get(0).totalBytes);
        assertEquals(prepared.fragmentCount, split.size());
        assertEquals(prepared.sha256, split.get(0).sha256);
        for (int i = 0; i < split.size(); i++) {
            assertEquals(split.get(i).base64Data, prepared.fragments.get(i).base64Data);
            assertEquals(split.get(i).index, prepared.fragments.get(i).index);
        }
        assertEquals(body, LanP2pFragments.assemble(prepared.fragments));
        try {
            prepared.fragments.clear();
            fail("prepared fragment payload must be immutable");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
    }

    @Test public void utf8BodySplitsAndReassemblesOutOfOrder() throws Exception {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 240; i++) body.append("设备🙂-").append(i).append('|');
        List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body.toString());
        assertTrue(fragments.size() > 1);
        List<LanP2pFragments.Fragment> reversed = new ArrayList<>(fragments);
        Collections.reverse(reversed);
        assertEquals(body.toString(), LanP2pFragments.assemble(reversed));
    }

    @Test public void byteBoundariesAndMaximumMessageSizeAreEnforced() throws Exception {
        assertEquals(1, LanP2pFragments.split(repeat('a',
                LanP2pFragments.RAW_FRAGMENT_BYTES)).size());
        assertEquals(2, LanP2pFragments.split(repeat('b',
                LanP2pFragments.RAW_FRAGMENT_BYTES + 1)).size());

        String maximum = repeat('c', LanP2pFragments.MAX_MESSAGE_BYTES);
        List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(maximum);
        assertEquals(874, fragments.size());
        assertEquals(maximum, LanP2pFragments.assemble(fragments));
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pFragments.split(repeat('x', LanP2pFragments.MAX_MESSAGE_BYTES + 1)));
        assertThrows(IllegalArgumentException.class, () -> LanP2pFragments.split(""));
    }

    @Test public void missingDuplicateAndInconsistentFragmentsFailClosed() throws Exception {
        List<LanP2pFragments.Fragment> fragments =
                LanP2pFragments.split(repeat('d', LanP2pFragments.RAW_FRAGMENT_BYTES + 1));
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pFragments.assemble(fragments.subList(0, 1)));
        List<LanP2pFragments.Fragment> duplicate = new ArrayList<>();
        duplicate.add(fragments.get(0));
        duplicate.add(fragments.get(0));
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pFragments.assemble(duplicate));

        LanP2pFragments.Fragment first = fragments.get(0);
        LanP2pFragments.Fragment inconsistent = new LanP2pFragments.Fragment(
                1, first.count + 1, first.totalBytes, first.sha256,
                fragments.get(1).base64Data);
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pFragments.assemble(java.util.Arrays.asList(first, inconsistent)));
    }

    @Test public void malformedBase64DigestMismatchAndInvalidUnicodeAreRejected() throws Exception {
        LanP2pFragments.Fragment valid = LanP2pFragments.split("a").get(0);
        LanP2pFragments.Fragment malformed = new LanP2pFragments.Fragment(
                0, 1, 1, valid.sha256, "!");
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pFragments.assemble(java.util.Collections.singletonList(malformed)));

        LanP2pFragments.Fragment wrongDigest = new LanP2pFragments.Fragment(
                0, 1, 1, valid.sha256, "Yg==");
        assertThrows(SecurityException.class, () ->
                LanP2pFragments.assemble(java.util.Collections.singletonList(wrongDigest)));
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pFragments.split("\uD800"));
    }
}
