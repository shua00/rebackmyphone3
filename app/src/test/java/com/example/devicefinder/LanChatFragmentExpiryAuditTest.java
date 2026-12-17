package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Android positive control for U-03. A durable Inbox row must let a post-TTL
 * completion probe re-emit chat.ack even after fragment cache cleanup.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public final class LanChatFragmentExpiryAuditTest {
    @Test
    public void durableInboxReemitsFinalAckAfterFragmentSessionExpiry() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        String databaseName = "u03-fragment-audit-" + UUID.randomUUID() + ".db";
        LanChatStore store = new LanChatStore(context, databaseName);
        try {
            final String receiverScope = "android:u03-test-device";
            final String senderId = "u03-python-sender";
            final String messageId = "u03-android-positive-control";
            final String body = repeat("Android durable Inbox completion probe🙂 ", 140);
            final long createdAtMs = 123456789L;
            final List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
            assertTrue(fragments.size() > 8);

            final AtomicInteger fragmentAckCalls = new AtomicInteger();
            final AtomicInteger finalAckCalls = new AtomicInteger();
            final AtomicInteger inboxCommitCalls = new AtomicInteger();

            LanChatFragmentReceiveCoordinator.IngressGuard ingress =
                    new LanChatFragmentReceiveCoordinator.IngressGuard() {
                        @Override public boolean isCurrent() { return true; }
                    };
            LanChatFragmentReceiveCoordinator.AckSender acks =
                    new LanChatFragmentReceiveCoordinator.AckSender() {
                        @Override public boolean sendFragmentAck() {
                            fragmentAckCalls.incrementAndGet();
                            return true;
                        }
                        @Override public boolean sendFinalAck() {
                            return finalAckCalls.incrementAndGet() > 1;
                        }
                    };
            LanChatFragmentReceiveCoordinator.InboxCommitter inbox =
                    new LanChatFragmentReceiveCoordinator.InboxCommitter() {
                        @Override public boolean commit(String committedBody, String displayName) {
                            inboxCommitCalls.incrementAndGet();
                            return store.storeIncoming(receiverScope, senderId, messageId,
                                    committedBody, displayName, createdAtMs, "u03");
                        }
                    };
            LanChatFragmentReceiveCoordinator.ReceiveGate gate =
                    new LanChatFragmentReceiveCoordinator.ReceiveGate() {
                        private String activeKey;
                        @Override public boolean tryAcquire(String receiveKey) {
                            if (activeKey != null) return false;
                            activeKey = receiveKey;
                            return true;
                        }
                        @Override public void release(String receiveKey) {
                            if (receiveKey.equals(activeKey)) activeKey = null;
                        }
                    };

            LanChatFragmentReceiveCoordinator.Result completed = null;
            for (LanP2pFragments.Fragment fragment : fragments) {
                completed = LanChatFragmentReceiveCoordinator.receive(
                        store, receiverScope, senderId, messageId,
                        fragment.index, fragment.count, fragment.totalBytes,
                        fragment.sha256, createdAtMs, fragment.base64Data,
                        "u03-sender", 1000L + fragment.index,
                        ingress, acks, inbox, gate);
            }

            assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED,
                    completed.status);
            assertFalse("the first final ACK is deliberately lost", completed.finalAckSent);
            assertEquals(1, inboxCommitCalls.get());
            assertEquals(1, finalAckCalls.get());
            assertTrue(store.loadIncomingFragments(
                    receiverScope, senderId, messageId, 2000L).isEmpty());

            // The fragment session is gone and its TTL has elapsed. The durable Inbox
            // record is checked before any new partial session can be created.
            long afterExpiry = 1000L + LanChatStore.FRAGMENT_SESSION_TTL_MS + 1000L;
            LanP2pFragments.Fragment tail = fragments.get(fragments.size() - 1);
            LanChatFragmentReceiveCoordinator.Result recovered =
                    LanChatFragmentReceiveCoordinator.receive(
                            store, receiverScope, senderId, messageId,
                            tail.index, tail.count, tail.totalBytes,
                            tail.sha256, createdAtMs, tail.base64Data,
                            "u03-sender", afterExpiry,
                            ingress, acks, inbox, gate);

            assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED,
                    recovered.status);
            assertTrue(recovered.finalAckSent);
            assertEquals(2, finalAckCalls.get());
            assertEquals(1, inboxCommitCalls.get());
            assertEquals(fragments.size() + 1, fragmentAckCalls.get());
            assertTrue(store.loadIncomingFragments(
                    receiverScope, senderId, messageId, afterExpiry).isEmpty());
        } finally {
            store.close();
            context.deleteDatabase(databaseName);
        }
    }

    private static String repeat(String value, int count) {
        StringBuilder out = new StringBuilder(value.length() * count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }
}
