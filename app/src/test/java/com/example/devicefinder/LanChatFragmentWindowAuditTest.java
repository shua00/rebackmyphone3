package com.example.devicefinder;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/**
 * U-10 audit reproduction. This deliberately records the current production result rather
 * than changing the policy: the assertions demonstrate that the boundary branch retransmits
 * trailing zero bits after a later fragment in the same window has already been ACKed.
 */
public class LanChatFragmentWindowAuditTest {
    private static final String BOUNDARY_HOLE_WITH_LATER_ACK =
            "1111111101000000";

    @Test public void boundaryHoleWithLaterAckReproducesTrailingWindowRetransmission() {
        int[] actual = LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(
                BOUNDARY_HOLE_WITH_LATER_ACK);

        assertArrayEquals(new int[]{8, 10, 11, 12, 13, 14, 15}, actual);
        assertFalse("only the first missing fragment should be retried once index 9 is ACKed",
                Arrays.equals(new int[]{8}, actual));
    }

    @Test public void productionRetryDispatcherSendsTheSameRedundantIndices() throws Exception {
        List<Integer> sent = new ArrayList<>();
        LanChatFragmentRetryDispatcher.Result result =
                LanChatFragmentRetryDispatcher.dispatch(
                        BOUNDARY_HOLE_WITH_LATER_ACK, 16, () -> true, index -> {
                            sent.add(index);
                            return true;
                        });

        assertEquals(Arrays.asList(8, 10, 11, 12, 13, 14, 15), sent);
        assertEquals(7, result.attempted);
        assertEquals(7, result.sent);
        assertFalse(result.stoppedBecauseStale);
    }

    @Test public void aFreshWindowWithNoAckStillSendsItsInitialEightFragments() {
        int[] actual = LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(
                "1111111100000000");
        assertArrayEquals(new int[]{8, 9, 10, 11, 12, 13, 14, 15}, actual);
    }

    @Test public void interiorHoleDoesNotRetransmitTrailingUnacknowledgedFragments() {
        int[] actual = LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(
                "1111110110000000");
        assertArrayEquals(new int[]{6}, actual);
    }
}
