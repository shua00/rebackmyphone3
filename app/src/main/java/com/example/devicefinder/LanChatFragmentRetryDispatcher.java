package com.example.devicefinder;

/**
 * Drives the selected fragment retry indices through the caller's guarded production
 * dispatch callback. Keeping the currentness check adjacent to each callback makes a
 * Listener Lease retirement stop the remainder of the flight immediately.
 */
final class LanChatFragmentRetryDispatcher {
    interface Currentness {
        boolean isCurrent();
    }

    interface FragmentSender {
        boolean send(int fragmentIndex) throws Exception;
    }

    static final class Result {
        final int firstMissing;
        final int windowStart;
        final int windowEnd;
        final int attempted;
        final int sent;
        final boolean stoppedBecauseStale;

        Result(int firstMissing, int windowStart, int windowEnd,
                int attempted, int sent, boolean stoppedBecauseStale) {
            this.firstMissing = firstMissing;
            this.windowStart = windowStart;
            this.windowEnd = windowEnd;
            this.attempted = attempted;
            this.sent = sent;
            this.stoppedBecauseStale = stoppedBecauseStale;
        }
    }

    private LanChatFragmentRetryDispatcher() {}

    static Result dispatch(String bitmap, int fragmentCount,
            Currentness currentness, FragmentSender sender) throws Exception {
        if (bitmap == null || bitmap.length() != fragmentCount
                || fragmentCount < 0 || currentness == null || sender == null) {
            return new Result(-1, -1, -1, 0, 0, false);
        }
        int firstMissing = LanChatFragmentWindowPolicy.firstMissing(bitmap);
        if (firstMissing < 0) return new Result(-1, -1, -1, 0, 0, false);

        int windowStart = LanChatFragmentWindowPolicy.windowStart(firstMissing);
        int windowEnd = LanChatFragmentWindowPolicy.windowEnd(firstMissing, fragmentCount);
        int attempted = 0;
        int sent = 0;
        for (int index : LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap)) {
            if (!currentness.isCurrent()) {
                return new Result(firstMissing, windowStart, windowEnd,
                        attempted, sent, true);
            }
            attempted++;
            if (sender.send(index)) sent++;
        }
        return new Result(firstMissing, windowStart, windowEnd, attempted, sent, false);
    }
}
