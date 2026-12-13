package com.example.devicefinder;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.DatagramSocket;
import java.net.InetAddress;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatPendingReceiveTest {

    @Test public void sameMessageIdentityCannotAcknowledgeDifferentBodyOnSecondPath()
            throws Exception {
        try (DatagramSocket socket = new DatagramSocket()) {
            TrackingService.PendingLanChatReceive pending =
                    new TrackingService.PendingLanChatReceive("original payload");
            TrackingService.PendingLanChatAckTarget pathA =
                    new TrackingService.PendingLanChatAckTarget(socket,
                            InetAddress.getByName("192.168.50.3"), 8888,
                            "path-a", 1L, null);
            TrackingService.PendingLanChatAckTarget pathB =
                    new TrackingService.PendingLanChatAckTarget(socket,
                            InetAddress.getByName("192.168.43.3"), 8888,
                            "path-b", 2L, null);

            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    pending.registerAckTarget("original payload", pathA));
            assertEquals("a conflicting body under the same sender/message ID is rejected",
                    TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                    pending.registerAckTarget("different payload", pathB));
            assertEquals("conflicting ingress must never enter the ACK fan-out",
                    1, pending.ackTargets.size());
            assertSame(pathA, pending.ackTargets.get(0));
        }
    }

    @Test public void identicalPayloadOnAnotherCurrentPathMayJoinOneDurableCommit()
            throws Exception {
        try (DatagramSocket socket = new DatagramSocket()) {
            TrackingService.PendingLanChatReceive pending =
                    new TrackingService.PendingLanChatReceive("same payload");
            TrackingService.PendingLanChatAckTarget pathA =
                    new TrackingService.PendingLanChatAckTarget(socket,
                            InetAddress.getByName("192.168.50.3"), 8888,
                            "path-a", 1L, null);
            TrackingService.PendingLanChatAckTarget pathB =
                    new TrackingService.PendingLanChatAckTarget(socket,
                            InetAddress.getByName("192.168.43.3"), 8888,
                            "path-b", 2L, null);

            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    pending.registerAckTarget("same payload", pathA));
            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    pending.registerAckTarget("same payload", pathB));
            assertEquals("identical cross-path copies share one inbox commit and two ACK routes",
                    2, pending.ackTargets.size());
        }
    }

    @Test public void completedReceiveDoesNotCollectLateAckTargetsAsPendingWork()
            throws Exception {
        try (DatagramSocket socket = new DatagramSocket()) {
            TrackingService.PendingLanChatReceive pending =
                    new TrackingService.PendingLanChatReceive("durable payload");
            TrackingService.PendingLanChatAckTarget first =
                    new TrackingService.PendingLanChatAckTarget(socket,
                            InetAddress.getByName("192.168.50.3"), 8888,
                            "path-a", 1L, null);
            TrackingService.PendingLanChatAckTarget late =
                    new TrackingService.PendingLanChatAckTarget(socket,
                            InetAddress.getByName("192.168.43.3"), 8888,
                            "path-b", 2L, null);
            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    pending.registerAckTarget("durable payload", first));
            java.util.List<TrackingService.PendingLanChatAckTarget> snapshot =
                    pending.completeAndSnapshot(true);
            assertEquals("completed receive uses immediate ACK handling, not late fan-out",
                    TrackingService.PendingLanChatReceive.AckTargetRegistration.ACK_NOW,
                    pending.registerAckTarget("durable payload", late));
            assertEquals(1, snapshot.size());
            assertEquals(1, pending.ackTargets.size());
        }
    }
}
