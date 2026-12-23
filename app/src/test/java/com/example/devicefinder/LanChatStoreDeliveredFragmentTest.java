package com.example.devicefinder;

import android.content.Context;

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
public class LanChatStoreDeliveredFragmentTest {
    private static final String DB_NAME = "lan_chat_delivered_fragment_test.db";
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

    @Test public void identicalCompletionProbeRecognizesInboxAndDoesNotCreatePartialSession()
            throws Exception {
        String body = repeat('z', 601);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertTrue(store.storeIncoming(RECEIVER, SENDER, "delivered-message",
                body, "sender", 1_000L, "12:00"));

        LanP2pFragments.Fragment completionProbe = parts.get(parts.size() - 1);
        assertEquals("delivered", store.storeIncomingFragment(RECEIVER, SENDER,
                "delivered-message", completionProbe.index, completionProbe.count,
                completionProbe.totalBytes, completionProbe.sha256, 1_000L,
                completionProbe.base64Data, 2_000L));
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER,
                "delivered-message", 2_000L).isEmpty());
    }

    @Test public void legacyInboxTimestampDoesNotBlockIdenticalCompletionProbe() throws Exception {
        String body = repeat('a', 301);
        assertTrue(store.storeIncoming(RECEIVER, SENDER, "legacy-message",
                body, "sender", 1_000L, "12:00"));
        LanP2pFragments.Fragment sameBody = LanP2pFragments.split(body).get(0);

        // Legacy Inbox rows stored local receive time, not the sender's immutable timestamp.
        assertEquals("delivered", store.storeIncomingFragment(RECEIVER, SENDER,
                "legacy-message", 0, 2, 301, sameBody.sha256, 9_999L,
                sameBody.base64Data, 2_000L));
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER,
                "legacy-message", 2_000L).isEmpty());

        LanP2pFragments.Fragment conflicting = LanP2pFragments.split(repeat('b', 301)).get(0);
        assertEquals("rejected", store.storeIncomingFragment(RECEIVER, SENDER,
                "legacy-message", 0, 2, 301, conflicting.sha256, 9_999L,
                conflicting.base64Data, 2_000L));
    }

    @Test public void incompleteFragmentSessionStillRequiresExactCreationTimestamp() throws Exception {
        String body = repeat('c', 601);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertEquals("stored", store.storeIncomingFragment(RECEIVER, SENDER,
                "partial-message", parts.get(0).index, parts.get(0).count,
                parts.get(0).totalBytes, parts.get(0).sha256, 1_000L,
                parts.get(0).base64Data, 2_000L));
        assertEquals("rejected", store.storeIncomingFragment(RECEIVER, SENDER,
                "partial-message", parts.get(1).index, parts.get(1).count,
                parts.get(1).totalBytes, parts.get(1).sha256, 1_001L,
                parts.get(1).base64Data, 2_000L));
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }
}
