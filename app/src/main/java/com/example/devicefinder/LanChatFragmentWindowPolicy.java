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

    static int windowEnd(int firstMissing, int fragmentCount) {
        if (firstMissing < 0 || fragmentCount < 0) return -1;
        return Math.min(fragmentCount, firstMissing + WINDOW_SIZE);
    }

    static boolean isMissing(String bitmap, int index) {
        return bitmap != null && index >= 0 && index < bitmap.length()
                && bitmap.charAt(index) == '0';
    }
}
