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

            assertTrue("the first payload may register its ingress for ACK",
                    pending.addAckTarget("original payload", pathA));
            assertFalse("a conflicting body under the same sender/message ID is rejected",
                    pending.addAckTarget("different payload", pathB));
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

            assertTrue(pending.addAckTarget("same payload", pathA));
            assertTrue(pending.addAckTarget("same payload", pathB));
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
            assertTrue(pending.addAckTarget("durable payload", first));
            pending.completed = true;
            assertFalse(pending.addAckTarget("durable payload", late));
            assertEquals("completed receive uses immediate ACK handling, not late fan-out",
                    1, pending.ackTargets.size());
        }
    }
}
