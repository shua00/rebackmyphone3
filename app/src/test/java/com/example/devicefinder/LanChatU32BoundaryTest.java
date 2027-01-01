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
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatU32BoundaryTest {
    private static final String DB_NAME = "lan_chat_u32_boundary_test.db";
    private static final String RECEIVER = "android:receiver";
    private static final String SENDER = "android-sender";
    private Context context;
    private LanChatStore store;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        store = new LanChatStore(context);
    }

    @After public void tearDown() {
        if (store != null) store.closeStore();
        context.deleteDatabase(DB_NAME);
    }

    @Test public void competingCompletionReceiveRetriesAsDeliveredAfterFirstInboxCommit()
            throws Exception {
        String body = repeat('u', 601);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertEquals(3, parts.size());
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        CountDownLatch firstCommitEntered = new CountDownLatch(1);
        CountDownLatch releaseFirstCommit = new CountDownLatch(1);
        Set<String> active = ConcurrentHashMap.newKeySet();
        LanChatFragmentReceiveCoordinator.ReceiveGate gate =
                new LanChatFragmentReceiveCoordinator.ReceiveGate() {
                    @Override public boolean tryAcquire(String key) { return active.add(key); }
                    @Override public void release(String key) { active.remove(key); }
                };
        LanChatFragmentReceiveCoordinator.AckSender acks =
                new LanChatFragmentReceiveCoordinator.AckSender() {
                    @Override public boolean sendFragmentAck() {
                        fragmentAcks.incrementAndGet();
                        return true;
                    }
                    @Override public boolean sendFinalAck() {
                        finalAcks.incrementAndGet();
                        return true;
                    }
                };
        LanChatFragmentReceiveCoordinator.IngressGuard current = () -> true;
        LanChatFragmentReceiveCoordinator.InboxCommitter firstCommit = (received, name) -> {
            assertEquals(body, received);
            firstCommitEntered.countDown();
            try {
                if (!releaseFirstCommit.await(5, TimeUnit.SECONDS)) return false;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
            boolean committed = store.storeIncoming(RECEIVER, SENDER, "u32-receive-race",
                    received, name, 1_000L, "12:00");
            if (committed) inboxCommits.incrementAndGet();
            return committed;
        };
        LanChatFragmentReceiveCoordinator.InboxCommitter unexpectedCommit = (received, name) -> {
            inboxCommits.incrementAndGet();
            return store.storeIncoming(RECEIVER, SENDER, "u32-receive-race",
                    received, name, 1_000L, "12:00");
        };

        assertEquals("stored", store.storeIncomingFragment(RECEIVER, SENDER,
                "u32-receive-race", parts.get(0).index, parts.get(0).count,
                parts.get(0).totalBytes, parts.get(0).sha256, 1_000L,
                parts.get(0).base64Data, 2_000L));
        assertEquals("stored", store.storeIncomingFragment(RECEIVER, SENDER,
                "u32-receive-race", parts.get(1).index, parts.get(1).count,
                parts.get(1).totalBytes, parts.get(1).sha256, 1_000L,
                parts.get(1).base64Data, 2_000L));

        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<LanChatFragmentReceiveCoordinator.Result> first = worker.submit(() ->
                    LanChatFragmentReceiveCoordinator.receive(
                            store, RECEIVER, SENDER, "u32-receive-race",
                            parts.get(2).index, parts.get(2).count, parts.get(2).totalBytes,
                            parts.get(2).sha256, 1_000L, parts.get(2).base64Data,
                            "sender", 2_001L, current, acks, firstCommit, gate));
            assertTrue("first receive must reach Inbox commit",
                    firstCommitEntered.await(5, TimeUnit.SECONDS));

            LanChatFragmentReceiveCoordinator.Result competing =
                    LanChatFragmentReceiveCoordinator.receive(
                            store, RECEIVER, SENDER, "u32-receive-race",
                            parts.get(2).index, parts.get(2).count, parts.get(2).totalBytes,
                            parts.get(2).sha256, 1_000L, parts.get(2).base64Data,
                            "sender", 2_002L, current, acks, unexpectedCommit, gate);
            assertEquals(LanChatFragmentReceiveCoordinator.Status.ASSEMBLY_BUSY,
                    competing.status);
            assertEquals("competing receive must not commit Inbox", 0, inboxCommits.get());

            releaseFirstCommit.countDown();
            LanChatFragmentReceiveCoordinator.Result committed = first.get(5, TimeUnit.SECONDS);
            assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED,
                    committed.status);
            assertTrue(committed.finalAckSent);
            assertEquals(1, inboxCommits.get());

            // The competing receiver's retry is now an authenticated completion probe.
            LanChatFragmentReceiveCoordinator.Result completionProbe =
                    LanChatFragmentReceiveCoordinator.receive(
                            store, RECEIVER, SENDER, "u32-receive-race",
                            parts.get(2).index, parts.get(2).count, parts.get(2).totalBytes,
                            parts.get(2).sha256, 1_000L, parts.get(2).base64Data,
                            "sender", 2_003L, current, acks, unexpectedCommit, gate);
            assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED,
                    completionProbe.status);
            assertTrue(completionProbe.finalAckSent);
            assertEquals(2, finalAcks.get());
            assertEquals("Inbox commit must remain exactly once", 1, inboxCommits.get());
            assertTrue(store.loadIncomingFragments(
                    RECEIVER, SENDER, "u32-receive-race", 2_004L).isEmpty());
        } finally {
            releaseFirstCommit.countDown();
            worker.shutdownNow();
        }
    }

    @Test public void authenticatedLateAckAfterUserCancellationCompletesDeliveryAndStopsRetry() {
        long now = System.currentTimeMillis();
        assertTrue(store.enqueueWithRecipientSnapshot(
                "u32-cancel-late-ack", "desktop-peer", "cancel then late ack", now,
                Collections.singletonMap("android-late-peer",
                        new InetSocketAddress("192.0.2.80", 8888))));
        assertTrue(store.markAttempt("u32-cancel-late-ack", "android-late-peer",
                "192.0.2.80:8888", ""));
        assertFalse(store.isTargetAcked("u32-cancel-late-ack", "android-late-peer"));

        assertTrue(store.cancelPendingMessage("u32-cancel-late-ack"));
        assertFalse(store.cancelPendingMessage("u32-cancel-late-ack"));

        // The caller admits this only after authenticating chat.ack from the fixed recipient.
        assertTrue(store.acknowledge("u32-cancel-late-ack", "android-late-peer"));
        assertTrue(store.isTargetAcked("u32-cancel-late-ack", "android-late-peer"));
        assertTrue(store.allTargetsAcked("u32-cancel-late-ack"));

        android.database.Cursor row = store.getReadableDatabase().rawQuery(
                "SELECT state,terminal_reason FROM lan_outbox WHERE message_id=?",
                new String[]{"u32-cancel-late-ack"});
        try {
            assertTrue(row.moveToFirst());
            assertEquals("delivered", row.getString(0));
            assertEquals("", row.getString(1));
        } finally {
            row.close();
        }
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }
}
