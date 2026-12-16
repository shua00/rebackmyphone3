package com.example.devicefinder;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LanChatTransmitOrderGateTest {
    @Test public void laterPreparedSenderCannotOvertakeEarlierFifoTicket() throws Exception {
        LanChatTransmitOrderGate gate = new LanChatTransmitOrderGate();
        long first = gate.reserve();
        long second = gate.reserve();
        List<Long> dispatched = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch secondPrepared = new CountDownLatch(1);
        CountDownLatch secondDispatched = new CountDownLatch(1);

        Thread later = new Thread(() -> {
            secondPrepared.countDown();
            if (gate.awaitTurn(second)) {
                dispatched.add(second);
                secondDispatched.countDown();
            }
            gate.complete(second);
        });
        later.start();
        assertTrue(secondPrepared.await(1, TimeUnit.SECONDS));
        assertFalse("later sender must wait for the earlier route preparation",
                secondDispatched.await(100, TimeUnit.MILLISECONDS));

        assertTrue(gate.awaitTurn(first));
        dispatched.add(first);
        gate.complete(first);
        assertTrue(secondDispatched.await(1, TimeUnit.SECONDS));
        later.join(1000L);
        assertEquals(java.util.Arrays.asList(first, second), dispatched);
    }

    @Test public void outOfOrderPreparationCompletionIsRetiredAfterHeadTicket() {
        LanChatTransmitOrderGate gate = new LanChatTransmitOrderGate();
        long first = gate.reserve();
        long second = gate.reserve();
        long third = gate.reserve();

        // A later preparation may fail early; its ticket is remembered but cannot skip the head.
        gate.complete(third);
        gate.complete(second);
        assertTrue(gate.awaitTurn(first));
        gate.complete(first);

        // Both completed tickets are drained in order and cannot block future work.
        long fourth = gate.reserve();
        assertTrue(gate.awaitTurn(fourth));
        gate.complete(fourth);
    }

    @Test public void interruptedWaitDoesNotConsumeAnotherSendersTurn() throws Exception {
        LanChatTransmitOrderGate gate = new LanChatTransmitOrderGate();
        long first = gate.reserve();
        long second = gate.reserve();
        Thread.currentThread().interrupt();
        assertFalse(gate.awaitTurn(second));
        assertTrue(Thread.interrupted());
        assertTrue(gate.awaitTurn(first));
        gate.complete(first);
        assertTrue(gate.awaitTurn(second));
        gate.complete(second);
    }
}
