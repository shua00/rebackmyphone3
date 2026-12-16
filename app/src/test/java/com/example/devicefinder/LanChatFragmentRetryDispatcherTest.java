package com.example.devicefinder;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.Test;

public class LanChatFragmentRetryDispatcherTest {
    @Test public void interiorHoleFlowsThroughDispatchCallbackAndSkipsAckedFragments() throws Exception {
        String bitmap = "1".repeat(6) + "01" + "0".repeat(8);
        List<Integer> sent = new ArrayList<>();

        LanChatFragmentRetryDispatcher.Result result =
                LanChatFragmentRetryDispatcher.dispatch(bitmap, bitmap.length(),
                        () -> true, index -> { sent.add(index); return true; });

        assertEquals(Arrays.asList(6), sent);
        assertEquals(1, result.attempted);
        assertEquals(1, result.sent);
        assertEquals(0, result.windowStart);
        assertEquals(8, result.windowEnd);
        assertFalse(result.stoppedBecauseStale);
    }

    @Test public void multipleInteriorHolesAreSentOnlyWhenLaterAckProvesThem() throws Exception {
        String bitmap = "11010110";
        List<Integer> sent = new ArrayList<>();

        LanChatFragmentRetryDispatcher.Result result =
                LanChatFragmentRetryDispatcher.dispatch(bitmap, bitmap.length(),
                        () -> true, index -> { sent.add(index); return true; });

        assertEquals(Arrays.asList(2, 4), sent);
        assertEquals(2, result.attempted);
        assertEquals(2, result.sent);
    }

    @Test public void trailingUnackedFlightTailDoesNotEnterDispatchCallback() throws Exception {
        String bitmap = "11111100";
        List<Integer> sent = new ArrayList<>();

        LanChatFragmentRetryDispatcher.Result result =
                LanChatFragmentRetryDispatcher.dispatch(bitmap, bitmap.length(),
                        () -> true, index -> { sent.add(index); return true; });

        assertTrue(sent.isEmpty());
        assertEquals(0, result.attempted);
        assertEquals(0, result.sent);
    }

    @Test public void completedWindowDispatchesNextEightFragmentsAsInitialFlight() throws Exception {
        String bitmap = "1".repeat(8) + "0".repeat(8);
        List<Integer> sent = new ArrayList<>();

        LanChatFragmentRetryDispatcher.Result result =
                LanChatFragmentRetryDispatcher.dispatch(bitmap, bitmap.length(),
                        () -> true, index -> { sent.add(index); return true; });

        assertEquals(Arrays.asList(8, 9, 10, 11, 12, 13, 14, 15), sent);
        assertEquals(8, result.windowStart);
        assertEquals(16, result.windowEnd);
        assertEquals(8, result.sent);
    }

    @Test public void listenerRetirementStopsFurtherDispatchImmediately() throws Exception {
        String bitmap = "11010110";
        List<Integer> sent = new ArrayList<>();
        AtomicBoolean current = new AtomicBoolean(true);

        LanChatFragmentRetryDispatcher.Result result =
                LanChatFragmentRetryDispatcher.dispatch(bitmap, bitmap.length(),
                        current::get, index -> {
                            sent.add(index);
                            current.set(false);
                            return true;
                        });

        assertEquals(Arrays.asList(2), sent);
        assertEquals(1, result.attempted);
        assertEquals(1, result.sent);
        assertTrue(result.stoppedBecauseStale);
    }

    @Test public void failedDatagramDispatchIsCountedButDoesNotHideLaterHole() throws Exception {
        String bitmap = "11010110";
        List<Integer> attempted = new ArrayList<>();

        LanChatFragmentRetryDispatcher.Result result =
                LanChatFragmentRetryDispatcher.dispatch(bitmap, bitmap.length(),
                        () -> true, index -> {
                            attempted.add(index);
                            return index != 2;
                        });

        assertEquals(Arrays.asList(2, 4), attempted);
        assertEquals(2, result.attempted);
        assertEquals(1, result.sent);
    }

    @Test public void invalidOrAllAckedBitmapNeverCallsDispatch() throws Exception {
        AtomicBoolean called = new AtomicBoolean();
        LanChatFragmentRetryDispatcher.FragmentSender sender = index -> {
            called.set(true);
            return true;
        };

        LanChatFragmentRetryDispatcher.Result malformed =
                LanChatFragmentRetryDispatcher.dispatch("000", 4, () -> true, sender);
        LanChatFragmentRetryDispatcher.Result complete =
                LanChatFragmentRetryDispatcher.dispatch("1111", 4, () -> true, sender);

        assertEquals(0, malformed.attempted);
        assertEquals(0, complete.attempted);
        assertFalse(called.get());
    }
}
