package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.*;

public class LanChatFragmentWindowPolicyTest {
    @Test public void interiorHoleIsSelectivelyRetransmittedWithoutAckedFragments() {
        String bitmap = acknowledgedExcept(24, 6);
        assertEquals(6, LanChatFragmentWindowPolicy.firstMissing(bitmap));
        assertEquals(0, LanChatFragmentWindowPolicy.windowStart(6));
        assertFalse(LanChatFragmentWindowPolicy.shouldAdvanceWindow(6));
        assertArrayEquals(new int[]{6},
                LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap));
        assertFalse(LanChatFragmentWindowPolicy.isMissing(bitmap, 7));
    }

    @Test public void multipleHolesResendOnlyMissingIndicesBeforeLaterAck() {
        String bitmap = acknowledgedExcept(24, 2, 6, 9);
        assertArrayEquals(new int[]{2, 6},
                LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap));
        assertEquals(0, LanChatFragmentWindowPolicy.windowStart(2));
    }

    @Test public void trailingUnacknowledgedFragmentsAreNotMistakenForLostFragments() {
        String bitmap = "1".repeat(6) + "00" + "0".repeat(16);
        assertArrayEquals(new int[0],
                LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap));
    }

    @Test public void completedWindowMakesNextWindowReadyForInitialSend() {
        String bitmap = "1".repeat(8) + "0".repeat(16);
        assertArrayEquals(new int[]{8, 9, 10, 11, 12, 13, 14, 15},
                LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap));
    }

    @Test public void completedWindowAdvancesExactlyEightFragments() {
        String bitmap = "1".repeat(8) + "0".repeat(9);
        int firstMissing = LanChatFragmentWindowPolicy.firstMissing(bitmap);
        assertEquals(8, firstMissing);
        assertTrue(LanChatFragmentWindowPolicy.shouldAdvanceWindow(firstMissing));
        assertEquals(8, LanChatFragmentWindowPolicy.windowStart(firstMissing));
        assertEquals(16, LanChatFragmentWindowPolicy.windowEnd(firstMissing, 517));
    }

    @Test public void finalPartialWindowIsClampedAndAllAckedBitmapHasNoMissingPart() {
        String bitmap = "1".repeat(512) + "00000";
        int firstMissing = LanChatFragmentWindowPolicy.firstMissing(bitmap);
        assertEquals(512, firstMissing);
        assertTrue(LanChatFragmentWindowPolicy.shouldAdvanceWindow(firstMissing));
        assertEquals(512, LanChatFragmentWindowPolicy.windowStart(firstMissing));
        assertEquals(517, LanChatFragmentWindowPolicy.windowEnd(firstMissing, 517));
        assertArrayEquals(new int[]{512, 513, 514, 515, 516},
                LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap));
        assertEquals(-1, LanChatFragmentWindowPolicy.firstMissing("1".repeat(517)));
        assertEquals(-1, LanChatFragmentWindowPolicy.windowEnd(-1, 517));
    }

    private static String acknowledgedExcept(int count, int... missingIndices) {
        StringBuilder bitmap = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            boolean missing = false;
            for (int index : missingIndices) if (index == i) missing = true;
            bitmap.append(missing ? '0' : '1');
        }
        return bitmap.toString();
    }
}
