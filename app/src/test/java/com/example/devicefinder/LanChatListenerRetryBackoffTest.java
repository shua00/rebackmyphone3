package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LanChatListenerRetryBackoffTest {
    @Test
    public void initialFailureUsesExistingFiveSecondBaseDelay() {
        LanChatListenerRetryBackoff state = new LanChatListenerRetryBackoff();
        assertEquals(0, state.failureCount());
        assertTrue(state.shouldRetry());
        assertEquals(5_000L, state.nextDelayMs());
    }

    @Test
    public void primaryFailuresUseBackoffAndStopAtFiniteBudget() {
        LanChatListenerRetryBackoff state = new LanChatListenerRetryBackoff();
        assertEquals(1, state.recordFailure());
        assertEquals(15_000L, state.nextDelayMs());
        assertEquals(2, state.recordFailure());
        assertEquals(45_000L, state.nextDelayMs());
        assertEquals(3, state.recordFailure());
        assertEquals(135_000L, state.nextDelayMs());
        assertEquals(4, state.recordFailure());
        assertEquals(300_000L, state.nextDelayMs());
        assertEquals(5, state.recordFailure());
        assertFalse(state.shouldRetry());
        assertEquals(LanChatListenerRetryBackoff.NO_RETRY, state.nextDelayMs());
    }

    @Test
    public void successfulReadinessResetsFailureBudget() {
        LanChatListenerRetryBackoff state = new LanChatListenerRetryBackoff();
        for (int i = 0; i < LanChatListenerRetryBackoff.MAX_CONSECUTIVE_FAILURES; i++) {
            state.recordFailure();
        }
        assertFalse(state.shouldRetry());
        state.markReady();
        assertEquals(0, state.failureCount());
        assertTrue(state.shouldRetry());
        assertEquals(5_000L, state.nextDelayMs());
    }

    @Test
    public void aNewPathEventReactivatesPrimaryRetryBudget() {
        LanChatListenerRetryBackoff state = new LanChatListenerRetryBackoff();
        for (int i = 0; i < LanChatListenerRetryBackoff.MAX_CONSECUTIVE_FAILURES; i++) {
            state.recordFailure();
        }
        assertFalse(state.shouldRetry());
        state.resetForPathChange();
        assertEquals(0, state.failureCount());
        assertTrue(state.shouldRetry());
    }

    @Test
    public void secondaryRetryScheduleIsFiniteAndExponential() {
        assertEquals(5_000L, LanChatListenerRetryBackoff.secondaryRetryDelayMs(1));
        assertEquals(15_000L, LanChatListenerRetryBackoff.secondaryRetryDelayMs(2));
        assertEquals(45_000L, LanChatListenerRetryBackoff.secondaryRetryDelayMs(3));
        assertEquals(135_000L, LanChatListenerRetryBackoff.secondaryRetryDelayMs(4));
        assertEquals(LanChatListenerRetryBackoff.NO_RETRY,
                LanChatListenerRetryBackoff.secondaryRetryDelayMs(5));
    }
}
