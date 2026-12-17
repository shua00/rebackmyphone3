package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanChatLegacySetTargetsDeadlineAuditTest {
    private static final String DB_NAME = "u22_legacy_targets_audit.db";
    private Context context;
    private LanChatStore store;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        store = new LanChatStore(context, DB_NAME);
    }

    @After public void tearDown() {
        if (store != null) store.closeStore();
        context.deleteDatabase(DB_NAME);
    }

    private String[] outboxStateAndDeadline(String messageId) {
        Cursor c = store.getReadableDatabase().rawQuery(
                "SELECT state,delivery_deadline_ms FROM lan_outbox WHERE message_id=?",
                new String[]{messageId});
        try {
            assertTrue(c.moveToFirst());
            return new String[]{c.getString(0), String.valueOf(c.getLong(1))};
        } finally {
            c.close();
        }
    }

    @Test public void legacySetTargetsLeavesPendingWithDeadlineButSchedulerIgnoresIt() {
        long created = System.currentTimeMillis();
        assertTrue(store.enqueue("u22-legacy-stale", "sender-peer", "legacy body", created));

        LanChatStore.Target first = new LanChatStore.Target(
                "peer-a", "pending", 0, "192.168.1.31", 8888);
        assertTrue(store.setTargets("u22-legacy-stale", Collections.singletonList(first)));

        String[] row = outboxStateAndDeadline("u22-legacy-stale");
        assertEquals("pending", row[0]);
        long staleDeadline = Long.parseLong(row[1]);
        assertTrue("legacy setTargets creates a nonzero deadline before freezing pending state",
                staleDeadline > 0L);

        assertEquals("pending-state deadline must not enter discovery scheduler",
                -1L, store.getNextDiscoveryDeadlineMs());
        assertEquals("deadline finalizer is state-gated and must not settle this row",
                0, store.finalizeExpiredDiscoveryWindows(staleDeadline + 1L));
        assertEquals(LanChatStore.DISCOVERY_WINDOW_CLOSED,
                store.beginOrReadDiscoveryWindow("u22-legacy-stale"));
        assertFalse(store.isDiscoveryPending("u22-legacy-stale"));

        List<LanChatStore.PendingMessage> pending = store.loadPending(10);
        assertEquals(1, pending.size());
        assertEquals("u22-legacy-stale", pending.get(0).messageId);
        assertEquals("pending", pending.get(0).state);

        assertTrue("the stale discovery deadline does not block normal target reservation",
                store.markAttempt("u22-legacy-stale", "peer-a", "192.168.1.31:8888", ""));
        assertTrue(store.acknowledge("u22-legacy-stale", "peer-a"));
        assertEquals("delivered", store.loadRecentDeliverySummaries(5).get(0).state);
    }

    @Test public void legacySetTargetsDoesNotExpandAfterPendingSnapshotWasFrozen() {
        assertTrue(store.enqueue("u22-legacy-freeze", "sender-peer", "freeze body",
                System.currentTimeMillis()));
        LanChatStore.Target first = new LanChatStore.Target(
                "peer-a", "pending", 0, "192.168.1.31", 8888);
        LanChatStore.Target late = new LanChatStore.Target(
                "peer-b", "pending", 0, "192.168.1.32", 8888);

        assertTrue(store.setTargets("u22-legacy-freeze", Collections.singletonList(first)));
        assertTrue("re-entry remains an idempotent no-op", store.setTargets(
                "u22-legacy-freeze", Collections.singletonList(late)));

        List<LanChatStore.Target> targets = store.loadTargets("u22-legacy-freeze");
        assertEquals(1, targets.size());
        assertEquals("peer-a", targets.get(0).peerId);
        assertEquals("pending", outboxStateAndDeadline("u22-legacy-freeze")[0]);
    }

    @Test public void currentRecipientSnapshotPathKeepsPendingDeadlineAtZero() {
        Map<String, InetSocketAddress> routes = Collections.singletonMap(
                "peer-current", new InetSocketAddress("192.168.1.41", 8888));
        assertTrue(store.enqueueWithRecipientSnapshot("u22-current-snapshot", "sender-peer",
                "current path body", System.currentTimeMillis(), routes));

        String[] row = outboxStateAndDeadline("u22-current-snapshot");
        assertEquals("pending", row[0]);
        assertEquals("0", row[1]);
        assertEquals(-1L, store.getNextDiscoveryDeadlineMs());
        assertEquals(1, store.loadTargets("u22-current-snapshot").size());
    }
}
