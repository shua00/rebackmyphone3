package com.example.devicefinder;

import android.content.Context;
import android.database.Cursor;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatFragmentSessionQuotaAuditTest {
    private static final String DB_NAME = "lan_chat_fragment_quota_audit.db";
    private static final String RECEIVER = "android:quota-audit";
    private static final String SENDER_A = "android-peer-a";
    private static final String SENDER_B = "android-peer-b";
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

    @Test public void oneAuthenticatedPeerCanExhaustGlobalQuotaAndBlockAnotherPeer()
            throws Exception {
        LanP2pFragments.Fragment single = LanP2pFragments.split("x").get(0);
        long now = 50_000L;

        for (int i = 0; i < LanChatStore.MAX_FRAGMENT_SESSIONS; i++) {
            assertEquals("complete", store.storeIncomingFragment(
                    RECEIVER, SENDER_A, "peer-a-session-" + i, 0, 1, 1,
                    single.sha256, now + i, single.base64Data, now + i));
        }

        assertEquals("all global slots are occupied by one sender", 32,
                countSessions());
        assertEquals("a different authenticated peer cannot allocate a session",
                "rejected", store.storeIncomingFragment(
                        RECEIVER, SENDER_B, "peer-b-legitimate", 0, 1, 1,
                        single.sha256, now + 100, single.base64Data, now + 100));

        assertEquals(32, countSessions());
        assertEquals(1, countDistinctSenders());
        assertTrue("the rejecting peer has no persisted session",
                store.loadIncomingFragments(RECEIVER, SENDER_B,
                        "peer-b-legitimate", now + 101).isEmpty());
    }

    @Test public void expiredGlobalSessionsArePrunedBeforeAnotherPeerAllocates()
            throws Exception {
        LanP2pFragments.Fragment single = LanP2pFragments.split("y").get(0);
        long now = 80_000L;
        for (int i = 0; i < LanChatStore.MAX_FRAGMENT_SESSIONS; i++) {
            assertEquals("complete", store.storeIncomingFragment(
                    RECEIVER, SENDER_A, "ttl-session-" + i, 0, 1, 1,
                    single.sha256, now, single.base64Data, now));
        }

        long expiredAt = now + LanChatStore.FRAGMENT_SESSION_TTL_MS;
        assertEquals("complete", store.storeIncomingFragment(
                RECEIVER, SENDER_B, "peer-b-after-ttl", 0, 1, 1,
                single.sha256, expiredAt, single.base64Data, expiredAt));
        assertEquals(1, countSessions());
        assertEquals(1, countDistinctSenders());
    }

    private int countSessions() {
        Cursor cursor = store.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM lan_chat_fragment_sessions WHERE receiver_scope=?",
                new String[]{RECEIVER});
        try {
            assertTrue(cursor.moveToFirst());
            return cursor.getInt(0);
        } finally {
            cursor.close();
        }
    }

    private int countDistinctSenders() {
        Cursor cursor = store.getReadableDatabase().rawQuery(
                "SELECT COUNT(DISTINCT sender_peer_id) FROM lan_chat_fragment_sessions " +
                        "WHERE receiver_scope=?", new String[]{RECEIVER});
        try {
            assertTrue(cursor.moveToFirst());
            return cursor.getInt(0);
        } finally {
            cursor.close();
        }
    }
}
