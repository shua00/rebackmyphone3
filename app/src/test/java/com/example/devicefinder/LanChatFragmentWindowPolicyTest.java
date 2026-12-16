package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.*;

public class LanChatFragmentWindowPolicyTest {
    @Test public void interiorHoleKeepsCurrentWindowAndDoesNotAdvance() {
        String bitmap = acknowledgedExcept(24, 6);
        assertEquals(6, LanChatFragmentWindowPolicy.firstMissing(bitmap));
        assertFalse(LanChatFragmentWindowPolicy.shouldAdvanceWindow(6));
        assertTrue(LanChatFragmentWindowPolicy.isMissing(bitmap, 6));
        assertFalse(LanChatFragmentWindowPolicy.isMissing(bitmap, 7));
    }

    @Test public void completedWindowAdvancesExactlyEightFragments() {
        String bitmap = "1".repeat(8) + "0".repeat(9);
        int firstMissing = LanChatFragmentWindowPolicy.firstMissing(bitmap);
        assertEquals(8, firstMissing);
        assertTrue(LanChatFragmentWindowPolicy.shouldAdvanceWindow(firstMissing));
        assertEquals(16, LanChatFragmentWindowPolicy.windowEnd(firstMissing, 517));
    }

    @Test public void finalPartialWindowIsClampedAndAllAckedBitmapHasNoMissingPart() {
        String bitmap = "1".repeat(513) + "0000";
        int firstMissing = LanChatFragmentWindowPolicy.firstMissing(bitmap);
        assertEquals(513, firstMissing);
        assertFalse(LanChatFragmentWindowPolicy.shouldAdvanceWindow(firstMissing));
        assertEquals(517, LanChatFragmentWindowPolicy.windowEnd(512, 517));
        assertEquals(-1, LanChatFragmentWindowPolicy.firstMissing("1".repeat(517)));
        assertEquals(-1, LanChatFragmentWindowPolicy.windowEnd(-1, 517));
    }

    private static String acknowledgedExcept(int count, int missingIndex) {
        StringBuilder bitmap = new StringBuilder(count);
        for (int i = 0; i < count; i++) bitmap.append(i == missingIndex ? '0' : '1');
        return bitmap.toString();
    }
}
