package com.example.devicefinder;

import static org.junit.Assert.assertEquals;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.List;

import org.junit.Test;

/** Regression coverage for ordinary-message ACK fan-out during concurrent multi-path RX. */
public class PendingLanChatReceiveTest {
    private static DatagramSocket socket() throws Exception {
        return new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
    }

    private static TrackingService.PendingLanChatAckTarget target(
            DatagramSocket socket, String path, long generation) throws Exception {
        return new TrackingService.PendingLanChatAckTarget(socket,
                InetAddress.getByName("192.0.2.10"), 8888, path, generation, null);
    }

    @Test
    public void concurrentPathsJoinOnlyTheSameImmutableMessageAndCanAckAfterCommit()
            throws Exception {
        DatagramSocket pathA = socket();
        DatagramSocket pathB = socket();
        try {
            TrackingService.PendingLanChatReceive receive =
                    new TrackingService.PendingLanChatReceive("immutable body");
            TrackingService.PendingLanChatAckTarget a =
                    target(pathA, "sta|wlan0|192.168.1.2/24", 11L);
            TrackingService.PendingLanChatAckTarget aDuplicate =
                    target(pathA, "sta|wlan0|192.168.1.2/24", 11L);
            TrackingService.PendingLanChatAckTarget b =
                    target(pathB, "ap|ap0|192.168.43.1/24", 22L);

            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    receive.registerAckTarget("immutable body", a));
            assertEquals("the same ingress lease is not added twice",
                    TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    receive.registerAckTarget("immutable body", aDuplicate));
            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    receive.registerAckTarget("immutable body", b));
            assertEquals("a conflicting body cannot join the ACK fan-out",
                    TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                    receive.registerAckTarget("different body", b));

            List<TrackingService.PendingLanChatAckTarget> snapshot =
                    receive.completeAndSnapshot(true);
            assertEquals(2, snapshot.size());
            assertEquals("the already-committed matching duplicate may be ACKed immediately",
                    TrackingService.PendingLanChatReceive.AckTargetRegistration.ACK_NOW,
                    receive.registerAckTarget("immutable body", aDuplicate));
            assertEquals("a conflicting retransmission is never ACKed",
                    TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                    receive.registerAckTarget("different body", b));
        } finally {
            pathA.close();
            pathB.close();
        }
    }

    @Test
    public void failedInboxCommitNeverTurnsDuplicateIntoAckNow() throws Exception {
        DatagramSocket path = socket();
        try {
            TrackingService.PendingLanChatReceive receive =
                    new TrackingService.PendingLanChatReceive("body");
            TrackingService.PendingLanChatAckTarget ingress =
                    target(path, "sta|wlan0|192.168.1.2/24", 31L);
            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.QUEUED,
                    receive.registerAckTarget("body", ingress));
            receive.completeAndSnapshot(false);
            assertEquals(TrackingService.PendingLanChatReceive.AckTargetRegistration.REJECTED,
                    receive.registerAckTarget("body", ingress));
        } finally {
            path.close();
        }
    }
}
