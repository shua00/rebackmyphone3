package com.example.devicefinder;

/**
 * Pure selective-repeat window arithmetic shared by the production ACK continuation
 * and regression tests. A window advances only after every bit in that window is ACKed.
 */
final class LanChatFragmentWindowPolicy {
    static final int WINDOW_SIZE = 8;

    private LanChatFragmentWindowPolicy() {}

    static int firstMissing(String bitmap) {
        return bitmap == null ? -1 : bitmap.indexOf('0');
    }

    static boolean shouldAdvanceWindow(int firstMissing) {
        return firstMissing >= 0 && firstMissing % WINDOW_SIZE == 0;
    }

    static int windowStart(int firstMissing) {
        return firstMissing < 0 ? -1 : (firstMissing / WINDOW_SIZE) * WINDOW_SIZE;
    }

    static int windowEnd(int firstMissing, int fragmentCount) {
        int start = windowStart(firstMissing);
        if (start < 0 || fragmentCount < 0) return -1;
        return Math.min(fragmentCount, start + WINDOW_SIZE);
    }

    /**
     * Return holes in the active flight window. At a window boundary the previous window is
     * complete, so the next window is ready for its initial send. Inside a window, retransmit
     * only holes preceding a later ACK; trailing zero bits may simply still be in flight.
     */
    static int[] missingIndicesInCurrentWindow(String bitmap) {
        int firstMissing = firstMissing(bitmap);
        int start = windowStart(firstMissing);
        if (start < 0 || bitmap == null) return new int[0];
        int end = Math.min(bitmap.length(), start + WINDOW_SIZE);
        int lastAcked = -1;
        for (int i = start; i < end; i++) {
            if (bitmap.charAt(i) == '1') lastAcked = i;
        }
        if (firstMissing % WINDOW_SIZE == 0) lastAcked = end - 1;
        if (lastAcked < start) return new int[0];
        int count = 0;
        for (int i = start; i <= lastAcked; i++) if (bitmap.charAt(i) == '0') count++;
        int[] result = new int[count];
        int cursor = 0;
        for (int i = start; i <= lastAcked; i++) {
            if (bitmap.charAt(i) == '0') result[cursor++] = i;
        }
        return result;
    }

    static boolean isMissing(String bitmap, int index) {
        return bitmap != null && index >= 0 && index < bitmap.length()
                && bitmap.charAt(index) == '0';
    }
}
