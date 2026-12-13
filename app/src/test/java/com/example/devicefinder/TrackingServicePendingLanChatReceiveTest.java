package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.InetAddress;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;

/** Deterministic concurrency tests for ordinary-message ACK target admission. */
public class TrackingServicePendingLanChatReceiveTest {
    private static TrackingService.PendingLanChatAckTarget target(long generation) throws Exception {
        return new TrackingService.PendingLanChatAckTarget(
                null, InetAddress.getByName("192.0.2.10"), 8888,
                "path-" + generation, generation, null);
    }

    @Test public void duplicateIngressBeforeCompletionJoinsSingleAckSnapshot() throws Exception {
        TrackingService.PendingLanChatReceive receive = new TrackingService.PendingLanChatReceive("payload");
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(1)));
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(2)));
        List<TrackingService.PendingLanChatAckTarget> snapshot = receive.completeAndSnapshot(true);
        assertEquals(2, snapshot.size());
        assertTrue(receive.stored);
        assertTrue(receive.completed);
    }

    @Test public void duplicateIngressAfterDurableCompletionMustAckOnItsOwnPath() throws Exception {
        TrackingService.PendingLanChatReceive receive = new TrackingService.PendingLanChatReceive("payload");
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(1)));
        List<TrackingService.PendingLanChatAckTarget> snapshot = receive.completeAndSnapshot(true);
        assertEquals(1, snapshot.size());
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.ACK_NOW,
                receive.registerAckTarget("payload", target(2)));
        assertEquals(1, snapshot.size());
    }

    @Test public void completionAndDuplicateAdmissionAreSerializedByReceiveMonitor() throws Exception {
        TrackingService.PendingLanChatReceive receive = new TrackingService.PendingLanChatReceive("payload");
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(1)));
        CountDownLatch completionPublished = new CountDownLatch(1);
        CountDownLatch duplicateFinished = new CountDownLatch(1);
        AtomicReference<List<TrackingService.PendingLanChatAckTarget>> snapshot =
                new AtomicReference<>();
        AtomicReference<Throwable> threadFailure = new AtomicReference<>();
        Thread completer = new Thread(() -> {
            try {
                snapshot.set(receive.completeAndSnapshot(true));
            } catch (Throwable failure) {
                threadFailure.compareAndSet(null, failure);
            } finally {
                completionPublished.countDown();
            }
        });
        Thread duplicate = new Thread(() -> {
            try {
                assertTrue(completionPublished.await(2, TimeUnit.SECONDS));
                assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.ACK_NOW,
                        receive.registerAckTarget("payload", target(2)));
            } catch (Throwable failure) {
                threadFailure.compareAndSet(null, failure);
            } finally {
                duplicateFinished.countDown();
            }
        });
        completer.start();
        duplicate.start();
        assertTrue(duplicateFinished.await(3, TimeUnit.SECONDS));
        completer.join(1000);
        duplicate.join(1000);
        assertNull(threadFailure.get());
        assertEquals(1, snapshot.get().size());
        assertTrue(receive.completed);
        assertTrue(receive.stored);
    }

    @Test public void ackTargetLimitAndPayloadConflictNeverAuthorizeExtraAck() throws Exception {
        TrackingService.PendingLanChatReceive receive = new TrackingService.PendingLanChatReceive("payload");
        for (int i = 0; i < TrackingService.PendingLanChatReceive.MAX_ACK_TARGETS; i++) {
            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    receive.registerAckTarget("payload", target(i + 1)));
        }
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                receive.registerAckTarget("payload", target(99)));
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                receive.registerAckTarget("different payload", target(100)));
        assertEquals(8, receive.completeAndSnapshot(true).size());
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.ACK_NOW,
                receive.registerAckTarget("payload", target(101)));
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                receive.registerAckTarget("different payload", target(102)));
    }

    @Test public void failedDurableCommitNeverAllowsLateDuplicateAck() throws Exception {
        TrackingService.PendingLanChatReceive receive = new TrackingService.PendingLanChatReceive("payload");
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(1)));
        assertEquals(1, receive.completeAndSnapshot(false).size());
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                receive.registerAckTarget("payload", target(2)));
        assertFalse(receive.stored);
    }
    @Test public void duplicateSameIngressDoesNotConsumeAnotherAckTargetSlot() throws Exception {
        TrackingService.PendingLanChatReceive receive = new TrackingService.PendingLanChatReceive("payload");
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(7)));
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(7)));
        assertEquals("same socket/path lease is coalesced", 1, receive.completeAndSnapshot(true).size());
    }

    @Test public void conflictingPayloadCannotJoinPendingIngressSnapshot() throws Exception {
        TrackingService.PendingLanChatReceive receive = new TrackingService.PendingLanChatReceive("payload");
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                receive.registerAckTarget("payload", target(11)));
        assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                receive.registerAckTarget("conflicting body", target(12)));
        assertEquals("conflicting ingress is excluded from the durable ACK snapshot",
                1, receive.completeAndSnapshot(true).size());
    }

}
