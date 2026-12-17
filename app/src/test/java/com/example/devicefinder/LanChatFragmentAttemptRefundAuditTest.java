package com.example.devicefinder;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatFragmentAttemptRefundAuditTest {
    private static final String DB_NAME = "lan_p2p_u11_attempt_refund.db";
    private Context context;
    private LanChatStore store;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        store = new LanChatStore(context);
    }

    @After public void tearDown() {
        if (store != null) {
            store.closeStore();
            store = null;
        }
        context.deleteDatabase(DB_NAME);
    }

    private LanChatTargetDatagramDispatcher dispatcher() {
        LanChatTargetDispatchCoordinator coordinator =
                new LanChatTargetDispatchCoordinator(new LanChatTargetDispatchGate(),
                        new LanChatTargetDispatchCoordinator.TargetState() {
                            @Override public boolean isTargetAcked(String id, String peerId) {
                                return store.isTargetAcked(id, peerId);
                            }
                            @Override public boolean isTargetFragmentAcked(
                                    String id, String peerId, int fragmentIndex) {
                                return store.isTargetFragmentAcked(id, peerId, fragmentIndex);
                            }
                        });
        return new LanChatTargetDatagramDispatcher(coordinator);
    }

    private void assertFragmentAckRaceConsumesReservation(String messageId) throws Exception {
        String peerId = "peer-u11";
        String endpoint = "127.0.0.1:8888";
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put(peerId, new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(
                messageId, "sender-u11", "fragment attempt reservation race", 1234L, routes));
        assertTrue(store.initializeTargetFragmentProgress(messageId, peerId, 2));

        // Production takes the fragment bitmap after reserving the message-level attempt.
        String snapshotBeforeAck = store.loadTargetFragmentAckBitmap(messageId, peerId);
        assertEquals("00", snapshotBeforeAck);
        long reservationAt = System.currentTimeMillis();
        assertTrue(store.markAttempt(messageId, peerId, endpoint, "", reservationAt));

        // Both fragment ACKs win after the bitmap snapshot but before dispatchIfPending.
        assertTrue(store.acknowledgeTargetFragment(messageId, peerId, 0));
        assertTrue(store.acknowledgeTargetFragment(messageId, peerId, 1));
        assertEquals("11", store.loadTargetFragmentAckBitmap(messageId, peerId));
        assertFalse("fragment ACKs are not the final message-level chat.ack",
                store.isTargetAcked(messageId, peerId));

        AtomicInteger datagrams = new AtomicInteger();
        LanChatTargetDatagramDispatcher dispatcher = dispatcher();
        boolean dispatchedAny = false;
        for (int index = 0; index < snapshotBeforeAck.length(); index++) {
            if (snapshotBeforeAck.charAt(index) != '0') continue;
            dispatchedAny |= dispatcher.dispatchIfPending(
                    messageId, peerId, index, false, datagrams::incrementAndGet);
        }

        assertFalse("the dispatch gate must suppress both already-ACKed fragments", dispatchedAny);
        assertEquals("no UDP send callback ran", 0, datagrams.get());

        // Mirrors TrackingService's outer refund predicate: only a message-level ACK
        // qualifies here. Fragment bitmap completion alone does not.
        if (!dispatchedAny && store.isTargetAcked(messageId, peerId)) {
            store.releaseAttemptReservation(messageId, peerId, endpoint, reservationAt);
        }

        LanChatStore.Target target = store.loadTargets(messageId).get(0);
        assertEquals("attempt reservation remains charged despite zero datagrams",
                1, target.attemptCount);
        assertEquals(LanChatDeliveryState.TARGET_ATTEMPT_RESERVED, target.status);
    }

    @Test public void primaryFragmentAckRaceSkipsAllDatagramsButConsumesAttempt() throws Exception {
        assertFragmentAckRaceConsumesReservation("u11-primary-race");
    }

    @Test public void fallbackFragmentAckRaceSkipsAllDatagramsButConsumesAttempt() throws Exception {
        assertFragmentAckRaceConsumesReservation("u11-fallback-race");
    }

    @Test public void finalMessageAckStillAllowsExactReservationRefund() throws Exception {
        String peerId = "peer-u11-final";
        String endpoint = "127.0.0.1:8888";
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put(peerId, new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(
                "u11-final-ack-control", "sender-u11", "final ack refund control", 1235L, routes));
        long reservationAt = System.currentTimeMillis();
        assertTrue(store.markAttempt("u11-final-ack-control", peerId, endpoint, "", reservationAt));
        assertTrue(store.acknowledge("u11-final-ack-control", peerId));
        assertTrue(store.isTargetAcked("u11-final-ack-control", peerId));
        assertTrue(store.releaseAttemptReservation(
                "u11-final-ack-control", peerId, endpoint, reservationAt));
        assertEquals(0, store.loadTargets("u11-final-ack-control").get(0).attemptCount);
    }
}
