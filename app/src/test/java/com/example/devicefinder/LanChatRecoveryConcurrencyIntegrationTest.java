package com.example.devicefinder;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Cross-state recovery regression for the low-memory Android 7.1 target:
 * several fixed-recipient messages survive a process/store restart while one
 * recipient is offline and another has already ACKed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class LanChatRecoveryConcurrencyIntegrationTest {
    private static final String DB_NAME = "lan_p2p_recovery_integration.db";
    private Context context;
    private LanChatStore store;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        store = new LanChatStore(context, DB_NAME);
    }

    @After
    public void tearDown() {
        if (store != null) store.closeStore();
        context.deleteDatabase(DB_NAME);
    }

    @Test
    public void sevenBackloggedMessagesSurviveRestartAndRecoverOnlyUnackedFixedPeer() {
        Map<String, InetSocketAddress> frozenRecipients = new LinkedHashMap<>();
        frozenRecipients.put("peer-online-acked", new InetSocketAddress("192.0.2.21", 8888));
        frozenRecipients.put("peer-offline-recovering", new InetSocketAddress("192.0.2.22", 8888));

        long base = System.currentTimeMillis();
        for (int message = 0; message < 7; message++) {
            String messageId = "recovery-backlog-" + message;
            assertTrue("message must be durably queued: " + messageId,
                    store.enqueueWithRecipientSnapshot(messageId, "sender-device",
                            "backlog body " + message, base + message, frozenRecipients));
            assertTrue("online peer ACK is durable and independent",
                    store.acknowledge(messageId, "peer-online-acked"));

            for (int attempt = 1; attempt <= LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS; attempt++) {
                String endpoint = "192.0.2." + (30 + attempt) + ":8888";
                assertTrue("offline peer attempt " + attempt + " for " + messageId,
                        store.markAttempt(messageId, "peer-offline-recovering", endpoint, "",
                                base + (message * 100L) + attempt));
            }
            assertTrue("fixed target exhaustion must pause, not delete, the message",
                    store.loadTargets(messageId).stream().anyMatch(target ->
                            "peer-online-acked".equals(target.peerId)
                                    && "acked".equals(target.status)));
        }

        assertEquals("all seven messages remain durably present but paused",
                0, store.loadPending(50).size());
        store.closeStore();
        store = new LanChatStore(context, DB_NAME);

        assertEquals("recovery event resets seven targets and reopens seven messages", 14,
                store.resumeExhaustedRetriesForRecoveryEvent(System.currentTimeMillis()));
        List<LanChatStore.PendingMessage> afterRestart = store.loadPending(50);
        assertEquals("all seven messages become pending after recovery", 7, afterRestart.size());

        for (LanChatStore.PendingMessage pending : afterRestart) {
            // A late joiner must never be appended to an already frozen recipient snapshot.
            assertFalse(store.acknowledge(pending.messageId, "peer-late-joiner"));
            List<LanChatStore.Target> targets = store.loadTargets(pending.messageId);
            assertEquals(2, targets.size());
            LanChatStore.Target online = targets.stream()
                    .filter(target -> "peer-online-acked".equals(target.peerId))
                    .findFirst().orElse(null);
            LanChatStore.Target offline = targets.stream()
                    .filter(target -> "peer-offline-recovering".equals(target.peerId))
                    .findFirst().orElse(null);
            assertNotNull(online);
            assertNotNull(offline);
            assertEquals("acked", online.status);
            assertTrue("only the offline fixed target is reopened",
                    offline.attemptCount < LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS);
            assertTrue(store.markAttempt(pending.messageId, offline.peerId,
                    "192.0.2.22:8888", "", System.currentTimeMillis() + 10L));
            assertTrue(store.acknowledge(pending.messageId, offline.peerId));
            assertTrue("duplicate ACK remains idempotent",
                    store.acknowledge(pending.messageId, offline.peerId));
            assertTrue(store.allTargetsAcked(pending.messageId));
        }
        assertEquals("all seven messages settle after the recovering peer ACKs",
                0, store.loadPending(50).size());
    }

    @Test
    public void 517FragmentAckBitmapPersistsInteriorHoleAndDuplicateOutOfOrderAcks() {
        Map<String, InetSocketAddress> recipients = new LinkedHashMap<>();
        recipients.put("peer-fragment-recipient",
                new InetSocketAddress("192.0.2.77", 8888));
        long now = System.currentTimeMillis();
        String messageId = "fragment-window-517";

        assertTrue(store.enqueueWithRecipientSnapshot(messageId, "sender-device",
                "large fragmented body", now, recipients));
        assertTrue(store.initializeTargetFragmentProgress(messageId,
                "peer-fragment-recipient", 517));

        // Model the field trace: early ACKs arrive, but fragment 6 is a hole.
        for (int index = 0; index < 6; index++) {
            assertTrue(store.acknowledgeTargetFragment(messageId,
                    "peer-fragment-recipient", index));
        }
        for (int index = 7; index < 16; index++) {
            assertTrue(store.acknowledgeTargetFragment(messageId,
                    "peer-fragment-recipient", index));
        }
        assertTrue("duplicate authenticated ACK is idempotent",
                store.acknowledgeTargetFragment(messageId, "peer-fragment-recipient", 7));

        String bitmap = store.loadTargetFragmentAckBitmap(messageId, "peer-fragment-recipient");
        assertNotNull(bitmap);
        assertEquals(517, bitmap.length());
        assertEquals("the missing interior fragment remains unacknowledged", '0', bitmap.charAt(6));
        assertEquals("later out-of-order ACKs remain durable", '1', bitmap.charAt(7));
        assertEquals("ACK bitmap does not imply whole-target delivery", false,
                store.isTargetAcked(messageId, "peer-fragment-recipient"));

        store.closeStore();
        store = new LanChatStore(context, DB_NAME);
        String afterRestart = store.loadTargetFragmentAckBitmap(
                messageId, "peer-fragment-recipient");
        assertEquals("ACK bitmap survives process/store restart", bitmap, afterRestart);
        assertEquals('0', afterRestart.charAt(6));
        assertEquals('1', afterRestart.charAt(7));
    }

}
