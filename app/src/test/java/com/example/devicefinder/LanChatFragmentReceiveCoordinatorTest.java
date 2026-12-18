package com.example.devicefinder;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatFragmentReceiveCoordinatorTest {
    private static final String DB_NAME = "lan_chat_fragment_coordinator_test.db";
    private static final String SENDER_DB_NAME = "lan_chat_sender_ledger_test.db";
    private static final String RECEIVER = "android:receiver";
    private static final String SENDER = "android-sender";
    private static final String MESSAGE = "fragment-coordinator-message";
    private static final long CREATED_AT = 1_000L;
    private static final long NOW = 2_000L;
    private Context context;
    private LanChatStore store;
    private final Set<String> activeReceives = new HashSet<>();

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        store = new LanChatStore(context, DB_NAME);
    }

    @After public void tearDown() {
        if (store != null) store.closeStore();
        context.deleteDatabase(DB_NAME);
    }

    private LanChatFragmentReceiveCoordinator.ReceiveGate gate() {
        return new LanChatFragmentReceiveCoordinator.ReceiveGate() {
            @Override public boolean tryAcquire(String key) { return activeReceives.add(key); }
            @Override public void release(String key) { activeReceives.remove(key); }
        };
    }

    private LanChatFragmentReceiveCoordinator.Result receive(
            LanP2pFragments.Fragment fragment,
            AtomicBoolean current,
            AtomicInteger fragmentAcks,
            AtomicInteger finalAcks,
            AtomicBoolean finalAckResult,
            AtomicInteger inboxCommits,
            AtomicBoolean inboxCommitResult) {
        return receive(store, fragment, current, fragmentAcks, finalAcks,
                finalAckResult, inboxCommits, inboxCommitResult);
    }

    private LanChatFragmentReceiveCoordinator.Result receive(
            LanChatStore targetStore,
            LanP2pFragments.Fragment fragment,
            AtomicBoolean current,
            AtomicInteger fragmentAcks,
            AtomicInteger finalAcks,
            AtomicBoolean finalAckResult,
            AtomicInteger inboxCommits,
            AtomicBoolean inboxCommitResult) {
        return LanChatFragmentReceiveCoordinator.receive(
                targetStore, RECEIVER, SENDER, MESSAGE, fragment.index, fragment.count,
                fragment.totalBytes, fragment.sha256, CREATED_AT, fragment.base64Data,
                "sender", NOW, current::get,
                new LanChatFragmentReceiveCoordinator.AckSender() {
                    @Override public boolean sendFragmentAck() {
                        fragmentAcks.incrementAndGet();
                        return true;
                    }
                    @Override public boolean sendFinalAck() {
                        finalAcks.incrementAndGet();
                        return finalAckResult.get();
                    }
                },
                (body, name) -> {
                    inboxCommits.incrementAndGet();
                    return inboxCommitResult.get()
                            && store.storeIncoming(RECEIVER, SENDER, MESSAGE,
                                    body, name, CREATED_AT, "12:00");
                }, gate());
    }

    @Test public void outOfOrderFragmentsCommitInboxBeforeFinalAckAndClearCache() throws Exception {
        String body = repeat('x', 901);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        AtomicBoolean current = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicBoolean finalAckResult = new AtomicBoolean(true);
        AtomicBoolean inboxCommitResult = new AtomicBoolean(true);

        receive(parts.get(2), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        receive(parts.get(0), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        receive(parts.get(1), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        LanChatFragmentReceiveCoordinator.Result completed =
                receive(parts.get(3), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);

        assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED, completed.status);
        assertTrue(completed.cacheCleared);
        assertTrue(completed.finalAckSent);
        assertEquals(4, fragmentAcks.get());
        assertEquals(1, finalAcks.get());
        assertEquals(1, inboxCommits.get());
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
        assertTrue(store.storeIncoming(RECEIVER, SENDER, MESSAGE, body, "sender", CREATED_AT, "12:00"));
    }

    @Test public void lostFinalAckCompletionProbeRepeatsAckWithoutRecreatingPartialSession() throws Exception {
        String body = repeat('p', 601);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        AtomicBoolean current = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicBoolean finalAckResult = new AtomicBoolean(false);
        AtomicBoolean inboxCommitResult = new AtomicBoolean(true);

        for (LanP2pFragments.Fragment part : parts) {
            receive(part, current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        }
        assertEquals(1, inboxCommits.get());
        assertEquals(1, finalAcks.get());
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());

        finalAckResult.set(true);
        LanChatFragmentReceiveCoordinator.Result probe =
                receive(parts.get(parts.size() - 1), current, fragmentAcks, finalAcks,
                        finalAckResult, inboxCommits, inboxCommitResult);

        assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED, probe.status);
        assertTrue(probe.finalAckSent);
        assertEquals(2, finalAcks.get());
        assertEquals("Inbox must not be written again on a completion probe", 1, inboxCommits.get());
        assertTrue("completion probe must not recreate a partial session",
                store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
    }

    @Test public void inboxCommitFailureWithholdsFinalAckAndRetainsFragmentsForRetry() throws Exception {
        // Exactly two full 300-byte fragments, so the second receive reaches Inbox commit.
        String body = repeat('q', 600);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        AtomicBoolean current = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicBoolean finalAckResult = new AtomicBoolean(true);
        AtomicBoolean inboxCommitResult = new AtomicBoolean(false);

        receive(parts.get(0), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        LanChatFragmentReceiveCoordinator.Result failed =
                receive(parts.get(1), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMIT_FAILED, failed.status);
        assertEquals(0, finalAcks.get());
        assertEquals(2, store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).size());

        inboxCommitResult.set(true);
        LanChatFragmentReceiveCoordinator.Result retried =
                receive(parts.get(1), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED, retried.status);
        assertEquals(1, finalAcks.get());
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
    }

    @Test public void staleIngressDoesNotPersistOrAcknowledgeFragment() throws Exception {
        LanP2pFragments.Fragment part = LanP2pFragments.split(repeat('s', 301)).get(0);
        AtomicBoolean current = new AtomicBoolean(false);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();

        LanChatFragmentReceiveCoordinator.Result result = receive(part, current,
                fragmentAcks, finalAcks, new AtomicBoolean(true),
                inboxCommits, new AtomicBoolean(true));

        assertEquals(LanChatFragmentReceiveCoordinator.Status.STALE, result.status);
        assertEquals(0, fragmentAcks.get());
        assertEquals(0, finalAcks.get());
        assertEquals(0, inboxCommits.get());
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
    }

    @Test public void fragmentAckSendFailureDoesNotLoseDurableFragmentAndDuplicateCanBeAcked()
            throws Exception {
        LanP2pFragments.Fragment part = LanP2pFragments.split(repeat('f', 301)).get(0);
        AtomicBoolean current = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();

        LanChatFragmentReceiveCoordinator.Result first =
                LanChatFragmentReceiveCoordinator.receive(
                        store, RECEIVER, SENDER, MESSAGE, part.index, part.count,
                        part.totalBytes, part.sha256, CREATED_AT, part.base64Data,
                        "sender", NOW, current::get,
                        new LanChatFragmentReceiveCoordinator.AckSender() {
                            @Override public boolean sendFragmentAck() {
                                fragmentAcks.incrementAndGet();
                                return false;
                            }
                            @Override public boolean sendFinalAck() { finalAcks.incrementAndGet(); return false; }
                        },
                        (body, name) -> { inboxCommits.incrementAndGet(); return false; }, gate());
        assertEquals(LanChatFragmentReceiveCoordinator.Status.PARTIAL, first.status);
        assertEquals(1, store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).size());
        assertEquals(1, fragmentAcks.get());

        LanChatFragmentReceiveCoordinator.Result retry =
                receive(part, current, fragmentAcks, finalAcks, new AtomicBoolean(true),
                        inboxCommits, new AtomicBoolean(true));
        assertEquals(LanChatFragmentReceiveCoordinator.Status.PARTIAL, retry.status);
        assertEquals(1, store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).size());
        assertEquals(2, fragmentAcks.get());
        assertEquals(0, finalAcks.get());
    }

    @Test public void staleIngressAfterFragmentCommitWithholdsAckButKeepsDurableFragment()
            throws Exception {
        LanP2pFragments.Fragment part = LanP2pFragments.split(repeat('g', 301)).get(0);
        AtomicInteger guardChecks = new AtomicInteger();
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();

        LanChatFragmentReceiveCoordinator.Result stale =
                LanChatFragmentReceiveCoordinator.receive(
                        store, RECEIVER, SENDER, MESSAGE, part.index, part.count,
                        part.totalBytes, part.sha256, CREATED_AT, part.base64Data,
                        "sender", NOW,
                        () -> guardChecks.incrementAndGet() == 1,
                        new LanChatFragmentReceiveCoordinator.AckSender() {
                            @Override public boolean sendFragmentAck() { fragmentAcks.incrementAndGet(); return true; }
                            @Override public boolean sendFinalAck() { finalAcks.incrementAndGet(); return true; }
                        },
                        (body, name) -> { inboxCommits.incrementAndGet(); return true; }, gate());

        assertEquals(LanChatFragmentReceiveCoordinator.Status.STALE, stale.status);
        assertEquals(0, fragmentAcks.get());
        assertEquals(0, finalAcks.get());
        assertEquals(0, inboxCommits.get());
        assertEquals(1, store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).size());
    }

    @Test public void partialSessionReopenedThenFinalFragmentCompletesThroughProductionCoordinator()
            throws Exception {
        String body = repeat('r', 901);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        AtomicBoolean current = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicBoolean finalAckResult = new AtomicBoolean(true);
        AtomicBoolean inboxCommitResult = new AtomicBoolean(true);

        receive(parts.get(0), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        receive(parts.get(2), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        store.closeStore();
        store = new LanChatStore(context, DB_NAME);

        receive(parts.get(1), current, fragmentAcks, finalAcks, finalAckResult, inboxCommits, inboxCommitResult);
        LanChatFragmentReceiveCoordinator.Result completed =
                receive(parts.get(3), current, fragmentAcks, finalAcks,
                        finalAckResult, inboxCommits, inboxCommitResult);

        assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED, completed.status);
        assertTrue(completed.finalAckSent);
        assertEquals(1, inboxCommits.get());
        assertEquals(1, finalAcks.get());
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
    }

    @Test public void deliveredInboxDigestMismatchIsRejectedWithoutAck() throws Exception {
        String original = repeat('a', 301);
        assertTrue(store.storeIncoming(RECEIVER, SENDER, MESSAGE,
                original, "sender", CREATED_AT, "12:00"));
        LanP2pFragments.Fragment conflicting = LanP2pFragments.split(repeat('b', 301)).get(0);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        LanChatFragmentReceiveCoordinator.Result result = receive(conflicting,
                new AtomicBoolean(true), fragmentAcks, finalAcks,
                new AtomicBoolean(true), inboxCommits, new AtomicBoolean(true));

        assertEquals(LanChatFragmentReceiveCoordinator.Status.REJECTED, result.status);
        assertEquals(0, fragmentAcks.get());
        assertEquals(0, finalAcks.get());
        assertEquals(0, inboxCommits.get());
    }

    @Test public void sameMessageArrivingOnSecondPathReusesInboxAndReturnsFinalAck() throws Exception {
        String body = repeat('m', 601);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        AtomicBoolean pathAIngress = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicBoolean finalAckResult = new AtomicBoolean(true);
        AtomicBoolean inboxCommitResult = new AtomicBoolean(true);

        for (LanP2pFragments.Fragment part : parts) {
            receive(part, pathAIngress, fragmentAcks, finalAcks,
                    finalAckResult, inboxCommits, inboxCommitResult);
        }
        assertEquals("path A commits the message exactly once", 1, inboxCommits.get());
        assertEquals(1, finalAcks.get());

        // A different current ingress path receives a duplicate completion probe.
        AtomicInteger pathBFragmentAcks = new AtomicInteger();
        AtomicInteger pathBFinalAcks = new AtomicInteger();
        LanP2pFragments.Fragment probePart = parts.get(parts.size() - 1);
        LanChatFragmentReceiveCoordinator.Result pathB = LanChatFragmentReceiveCoordinator.receive(
                store, RECEIVER, SENDER, MESSAGE, probePart.index, probePart.count,
                probePart.totalBytes, probePart.sha256, CREATED_AT, probePart.base64Data,
                "sender", NOW, () -> true,
                new LanChatFragmentReceiveCoordinator.AckSender() {
                    @Override public boolean sendFragmentAck() {
                        pathBFragmentAcks.incrementAndGet();
                        return true;
                    }
                    @Override public boolean sendFinalAck() {
                        pathBFinalAcks.incrementAndGet();
                        return true;
                    }
                },
                (duplicateBody, name) -> {
                    inboxCommits.incrementAndGet();
                    return store.storeIncoming(RECEIVER, SENDER, MESSAGE,
                            duplicateBody, name, CREATED_AT, "12:00");
                }, gate());

        assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED, pathB.status);
        assertTrue("the second current path can return the final ACK", pathB.finalAckSent);
        assertEquals(1, pathBFragmentAcks.get());
        assertEquals(1, pathBFinalAcks.get());
        assertEquals("cross-path duplicate must not commit a second inbox row", 1, inboxCommits.get());
        assertTrue("cross-path completion probe must not recreate fragments",
                store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
    }


    @Test public void pathAFinalAckLostThenPathBCompletionProbeConvergesIndependentLedgers()
            throws Exception {
        String body = repeat('p', 601);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        String outboxId = MESSAGE;
        Context senderContext = context;
        senderContext.deleteDatabase(SENDER_DB_NAME);
        LanChatStore senderStore = new LanChatStore(senderContext, SENDER_DB_NAME);
        java.util.Map<String, java.net.InetSocketAddress> routes =
                java.util.Collections.singletonMap("android-sender",
                        new java.net.InetSocketAddress("192.0.2.44", 8888));
        try {
            assertTrue("sender Outbox must be durable before Path A send",
                    senderStore.enqueueWithRecipientSnapshot(outboxId, "desktop-peer", body,
                            CREATED_AT, routes));
            assertTrue(senderStore.markAttempt(outboxId, "android-sender", "192.0.2.44:8888", ""));
            assertTrue(senderStore.recordSuccessfulSendEndpoint(
                    outboxId, "android-sender", "192.0.2.44:8888"));

            AtomicBoolean pathACurrent = new AtomicBoolean(true);
            AtomicInteger fragmentAcks = new AtomicInteger();
            AtomicInteger pathAFinalAcks = new AtomicInteger();
            AtomicInteger inboxCommits = new AtomicInteger();
            AtomicBoolean finalAckTransport = new AtomicBoolean(false); // Path A ACK is lost.
            for (LanP2pFragments.Fragment part : parts) {
                receive(store, part, pathACurrent, fragmentAcks, pathAFinalAcks,
                        finalAckTransport, inboxCommits, new AtomicBoolean(true));
            }
            assertEquals("receiver Inbox commits exactly once despite lost ACK", 1, inboxCommits.get());
            assertFalse("Path A final ACK did not reach sender", finalAckTransport.get());
            assertFalse("sender Outbox remains pending until durable ACK", senderStore.allTargetsAcked(outboxId));
            assertEquals("sender DB must not contain receiver Inbox rows", 0,
                    senderStore.loadUndisplayedIncoming(RECEIVER, 10).size());
            assertEquals("receiver DB must not contain sender Outbox rows", 0,
                    store.loadPending(10).size());

            // Path A is revoked while Path B's completion probe is already queued.
            pathACurrent.set(false);
            CountDownLatch pathBQueued = new CountDownLatch(1);
            CountDownLatch releasePathB = new CountDownLatch(1);
            AtomicInteger pathBFragmentAcks = new AtomicInteger();
            AtomicInteger pathBFinalAcks = new AtomicInteger();
            LanP2pFragments.Fragment probe = parts.get(parts.size() - 1);
            java.util.concurrent.ExecutorService worker =
                    java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                java.util.concurrent.Future<LanChatFragmentReceiveCoordinator.Result> future =
                        worker.submit(() -> {
                            pathBQueued.countDown();
                            if (!releasePathB.await(2, java.util.concurrent.TimeUnit.SECONDS)) {
                                throw new AssertionError("Path B probe was not released");
                            }
                            return LanChatFragmentReceiveCoordinator.receive(
                                    store, RECEIVER, SENDER, MESSAGE, probe.index, probe.count,
                                    probe.totalBytes, probe.sha256, CREATED_AT, probe.base64Data,
                                    "sender", NOW, () -> true,
                                    new LanChatFragmentReceiveCoordinator.AckSender() {
                                        @Override public boolean sendFragmentAck() {
                                            pathBFragmentAcks.incrementAndGet();
                                            return true;
                                        }
                                        @Override public boolean sendFinalAck() {
                                            pathBFinalAcks.incrementAndGet();
                                            return true;
                                        }
                                    },
                                    (duplicateBody, name) -> {
                                        inboxCommits.incrementAndGet();
                                        return store.storeIncoming(RECEIVER, SENDER, MESSAGE,
                                                duplicateBody, name, CREATED_AT, "12:00");
                                    }, gate());
                        });
                assertTrue(pathBQueued.await(2, java.util.concurrent.TimeUnit.SECONDS));
                releasePathB.countDown();
                LanChatFragmentReceiveCoordinator.Result pathB =
                        future.get(3, java.util.concurrent.TimeUnit.SECONDS);
                assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED, pathB.status);
                assertTrue(pathB.finalAckSent);
                assertEquals(1, pathBFragmentAcks.get());
                assertEquals(1, pathBFinalAcks.get());
                assertEquals("Path B must reuse the receiver's durable Inbox row", 1, inboxCommits.get());

                // This remains a ledger-level authenticated-ACK model, not a real UDP ingress.
                assertTrue(senderStore.acknowledge(outboxId, "android-sender"));
                assertTrue(senderStore.allTargetsAcked(outboxId));
                assertEquals(0, senderStore.loadPending(10).size());
                assertEquals(1, store.loadUndisplayedIncoming(RECEIVER, 10).size());
                assertEquals(0, senderStore.loadUndisplayedIncoming(RECEIVER, 10).size());
            } finally {
                releasePathB.countDown();
                worker.shutdownNow();
                assertTrue(worker.awaitTermination(2, java.util.concurrent.TimeUnit.SECONDS));
            }
        } finally {
            senderStore.closeStore();
            senderContext.deleteDatabase(SENDER_DB_NAME);
        }
    }

    @Test public void lateDuplicateTailFragmentsAfterDurableCommitRepeatFinalAckWithoutRecreatingCache()
            throws Exception {
        String body = repeat('z', 8_700);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertEquals("field log reported an 8,700-byte / 29-fragment delivery", 29, parts.size());

        AtomicBoolean current = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicBoolean finalAckResult = new AtomicBoolean(true);
        AtomicBoolean inboxCommitResult = new AtomicBoolean(true);

        for (LanP2pFragments.Fragment part : parts) {
            receive(part, current, fragmentAcks, finalAcks, finalAckResult,
                    inboxCommits, inboxCommitResult);
        }
        assertEquals(1, inboxCommits.get());
        assertEquals(1, finalAcks.get());
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());

        // Reproduce the field-log pattern: a few already-in-flight tail datagrams arrive
        // after the receiver committed Inbox and deleted its partial fragment session.
        for (int index = 24; index <= 28; index++) {
            LanChatFragmentReceiveCoordinator.Result duplicate =
                    receive(parts.get(index), current, fragmentAcks, finalAcks,
                            finalAckResult, inboxCommits, inboxCommitResult);
            assertEquals("late duplicate must be recognized by the durable Inbox row",
                    LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED,
                    duplicate.status);
            assertTrue(duplicate.fragmentAckSent);
            assertTrue("final ACK is replayed so sender can converge after loss",
                    duplicate.finalAckSent);
        }

        assertEquals("late duplicates must not commit Inbox again", 1, inboxCommits.get());
        assertEquals("initial delivery plus five completion ACK replays", 6, finalAcks.get());
        assertEquals("each duplicate tail fragment gets a fragment ACK", 34, fragmentAcks.get());
        assertTrue("late duplicates must not recreate a partial session",
                store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
        assertEquals(1, store.loadUndisplayedIncoming(RECEIVER, 10).size());
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    @Test public void pathRetiredImmediatelyAfterInboxCommitUsesSecondPathCompletionProbe()
            throws Exception {
        String body = repeat('z', 601);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertTrue(parts.size() > 1);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger pathAFinalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();

        // Path A establishes the partial reassembly session while its Lease is current.
        for (int i = 0; i < parts.size() - 1; i++) {
            LanP2pFragments.Fragment part = parts.get(i);
            LanChatFragmentReceiveCoordinator.Result partial =
                    LanChatFragmentReceiveCoordinator.receive(
                            store, RECEIVER, SENDER, MESSAGE, part.index, part.count,
                            part.totalBytes, part.sha256, CREATED_AT, part.base64Data,
                            "sender", NOW, () -> true,
                            new LanChatFragmentReceiveCoordinator.AckSender() {
                                @Override public boolean sendFragmentAck() {
                                    fragmentAcks.incrementAndGet();
                                    return true;
                                }
                                @Override public boolean sendFinalAck() {
                                    pathAFinalAcks.incrementAndGet();
                                    return true;
                                }
                            },
                            (assembled, name) -> {
                                inboxCommits.incrementAndGet();
                                return store.storeIncoming(RECEIVER, SENDER, MESSAGE,
                                        assembled, name, CREATED_AT, "12:00");
                            }, gate());
            assertEquals(LanChatFragmentReceiveCoordinator.Status.PARTIAL, partial.status);
        }

        // Path A is retired only after the Inbox commit has succeeded and the fragment
        // session has been cleared. The coordinator must withhold its final ACK.
        AtomicInteger pathACurrentChecks = new AtomicInteger();
        LanP2pFragments.Fragment finalPart = parts.get(parts.size() - 1);
        LanChatFragmentReceiveCoordinator.Result staleAfterCommit =
                LanChatFragmentReceiveCoordinator.receive(
                        store, RECEIVER, SENDER, MESSAGE, finalPart.index, finalPart.count,
                        finalPart.totalBytes, finalPart.sha256, CREATED_AT, finalPart.base64Data,
                        "sender", NOW, () -> pathACurrentChecks.incrementAndGet() < 5,
                        new LanChatFragmentReceiveCoordinator.AckSender() {
                            @Override public boolean sendFragmentAck() {
                                fragmentAcks.incrementAndGet();
                                return true;
                            }
                            @Override public boolean sendFinalAck() {
                                pathAFinalAcks.incrementAndGet();
                                return true;
                            }
                        },
                        (assembled, name) -> {
                            inboxCommits.incrementAndGet();
                            return store.storeIncoming(RECEIVER, SENDER, MESSAGE,
                                    assembled, name, CREATED_AT, "12:00");
                        }, gate());

        assertEquals("retirement after durable commit is distinct from a failed commit",
                LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED_STALE,
                staleAfterCommit.status);
        assertTrue(staleAfterCommit.cacheCleared);
        assertFalse(staleAfterCommit.finalAckSent);
        assertEquals(1, inboxCommits.get());
        assertEquals(0, pathAFinalAcks.get());
        assertEquals("durable Inbox row survives retirement", 1,
                store.loadUndisplayedIncoming(RECEIVER, 10).size());
        assertTrue("partial session is already cleared after successful Inbox commit",
                store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());

        // A completion probe arriving on a different current path must use the durable
        // delivered marker, not recreate fragments or commit a second Inbox row.
        AtomicInteger pathBFragmentAcks = new AtomicInteger();
        AtomicInteger pathBFinalAcks = new AtomicInteger();
        LanChatFragmentReceiveCoordinator.Result pathB =
                LanChatFragmentReceiveCoordinator.receive(
                        store, RECEIVER, SENDER, MESSAGE, finalPart.index, finalPart.count,
                        finalPart.totalBytes, finalPart.sha256, CREATED_AT, finalPart.base64Data,
                        "sender", NOW, () -> true,
                        new LanChatFragmentReceiveCoordinator.AckSender() {
                            @Override public boolean sendFragmentAck() {
                                pathBFragmentAcks.incrementAndGet();
                                return true;
                            }
                            @Override public boolean sendFinalAck() {
                                pathBFinalAcks.incrementAndGet();
                                return true;
                            }
                        },
                        (assembled, name) -> {
                            inboxCommits.incrementAndGet();
                            return store.storeIncoming(RECEIVER, SENDER, MESSAGE,
                                    assembled, name, CREATED_AT, "12:00");
                        }, gate());

        assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED, pathB.status);
        assertTrue(pathB.finalAckSent);
        assertEquals(1, pathBFragmentAcks.get());
        assertEquals(1, pathBFinalAcks.get());
        assertEquals("path B re-ACK must not re-enter Inbox commit", 1, inboxCommits.get());
        assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
    }


    @Test public void characterizationFullSessionReadOccursForEveryFragmentArrivalAt517Scale()
            throws Exception {
        String body = repeat('Q', 517 * LanP2pFragments.RAW_FRAGMENT_BYTES);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertEquals(517, parts.size());
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicInteger fullSessionReads = new AtomicInteger();
        AtomicLong returnedFragmentRows = new AtomicLong();

        for (LanP2pFragments.Fragment part : parts) {
            LanChatFragmentReceiveCoordinator.Result result =
                    LanChatFragmentReceiveCoordinator.receive(
                            store, (scope, senderId, messageId, nowMs) -> {
                                List<LanChatStore.IncomingFragment> rows =
                                        store.loadIncomingFragments(scope, senderId, messageId, nowMs);
                                fullSessionReads.incrementAndGet();
                                returnedFragmentRows.addAndGet(rows.size());
                                return rows;
                            }, RECEIVER, SENDER, MESSAGE + "-read-count",
                            part.index, part.count, part.totalBytes, part.sha256,
                            CREATED_AT, part.base64Data, "sender", NOW, () -> true,
                            new LanChatFragmentReceiveCoordinator.AckSender() {
                                @Override public boolean sendFragmentAck() { return true; }
                                @Override public boolean sendFinalAck() {
                                    finalAcks.incrementAndGet();
                                    return true;
                                }
                            },
                            (assembled, name) -> {
                                inboxCommits.incrementAndGet();
                                return store.storeIncoming(RECEIVER, SENDER,
                                        MESSAGE + "-read-count", assembled, name,
                                        CREATED_AT, "12:00");
                            }, gate());
            assertTrue("every fragment is accepted or completes the session",
                    result.status == LanChatFragmentReceiveCoordinator.Status.PARTIAL
                            || result.status == LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED);
        }

        assertEquals("ordered full-session SELECT is deferred until completion",
                1, fullSessionReads.get());
        assertEquals("only the completed session is materialized for assembly",
                517L, returnedFragmentRows.get());
        assertEquals(1, inboxCommits.get());
        assertEquals(1, finalAcks.get());
    }

    @Test public void maximumScale517FragmentMessageCommitsOnlyAfterEveryPartAndAcksOnce()
            throws Exception {
        // Mirrors the field failure's declared 517-part scale, not just the usual 2-4 part fixtures.
        String body = repeat('L', 517 * LanP2pFragments.RAW_FRAGMENT_BYTES);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertEquals("fixture must exercise the reported 517-fragment scale", 517, parts.size());

        AtomicBoolean current = new AtomicBoolean(true);
        AtomicInteger fragmentAcks = new AtomicInteger();
        AtomicInteger finalAcks = new AtomicInteger();
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicBoolean finalAckResult = new AtomicBoolean(true);
        AtomicBoolean inboxCommitResult = new AtomicBoolean(true);

        // Persist all but one interior fragment directly. The final missing part enters
        // through the production coordinator, which must reassemble and commit the 517-part
        // session. This avoids making the test itself repeat the currently audited full-session
        // read on every one of the 517 arrivals.
        for (int i = 0; i < parts.size(); i++) {
            if (i == 6) continue;
            assertEquals("stored", store.storeIncomingFragment(RECEIVER, SENDER, MESSAGE,
                    parts.get(i).index, parts.get(i).count, parts.get(i).totalBytes,
                    parts.get(i).sha256, CREATED_AT, parts.get(i).base64Data, NOW));
        }
        assertEquals("partial persistence must never commit the Inbox", 0, inboxCommits.get());
        assertEquals("partial persistence must never send final chat.ack", 0, finalAcks.get());

        LanChatFragmentReceiveCoordinator.Result completed =
                receive(parts.get(6), current, fragmentAcks, finalAcks,
                        finalAckResult, inboxCommits, inboxCommitResult);
        assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED, completed.status);
        assertTrue(completed.finalAckSent);
        assertEquals("only the final missing fragment passes through the coordinator", 1,
                fragmentAcks.get());
        assertEquals(1, inboxCommits.get());
        assertEquals(1, finalAcks.get());
        assertTrue("fragment cache is removed only after durable Inbox commit",
                store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());

        LanChatFragmentReceiveCoordinator.Result completionProbe =
                receive(parts.get(516), current, fragmentAcks, finalAcks,
                        finalAckResult, inboxCommits, inboxCommitResult);
        assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED,
                completionProbe.status);
        assertTrue(completionProbe.finalAckSent);
        assertEquals("completion probe must not commit Inbox twice", 1, inboxCommits.get());
        assertEquals("completion probe repeats final ACK only", 2, finalAcks.get());
    }


    @Test public void concurrentCompleteFragmentArrivalsGateSingleInboxCommitAndAllowRecoveryProbe()
            throws Exception {
        String body = repeat('c', 901);
        List<LanP2pFragments.Fragment> parts = LanP2pFragments.split(body);
        assertTrue(parts.size() >= 3);

        // Model two different ingress paths that both receive the final pieces after
        // the durable fragment ledger is already complete. The coordinator calls below
        // race at the real ReceiveGate/Inbox boundary, not through a HashSet fake.
        for (LanP2pFragments.Fragment part : parts) {
            String state = store.storeIncomingFragment(RECEIVER, SENDER, MESSAGE,
                    part.index, part.count, part.totalBytes, part.sha256,
                    CREATED_AT, part.base64Data, NOW);
            assertTrue("fragment must be durably recorded: " + part.index,
                    "stored".equals(state) || "complete".equals(state));
        }
        assertTrue(store.hasCompleteIncomingFragmentSession(
                RECEIVER, SENDER, MESSAGE, parts.size(), NOW));

        java.util.Set<String> active = java.util.concurrent.ConcurrentHashMap.newKeySet();
        LanChatFragmentReceiveCoordinator.ReceiveGate concurrentGate =
                new LanChatFragmentReceiveCoordinator.ReceiveGate() {
                    @Override public boolean tryAcquire(String key) { return active.add(key); }
                    @Override public void release(String key) { active.remove(key); }
                };

        CountDownLatch bothLoaded = new CountDownLatch(2);
        CountDownLatch releasePathA = new CountDownLatch(1);
        CountDownLatch releasePathB = new CountDownLatch(1);
        CountDownLatch commitEntered = new CountDownLatch(1);
        CountDownLatch releaseCommit = new CountDownLatch(1);
        AtomicBoolean pathACurrent = new AtomicBoolean(true);
        AtomicInteger inboxCommits = new AtomicInteger();
        AtomicInteger pathAFragmentAcks = new AtomicInteger();
        AtomicInteger pathAFinalAcks = new AtomicInteger();
        AtomicInteger pathBFragmentAcks = new AtomicInteger();
        AtomicInteger pathBFinalAcks = new AtomicInteger();

        LanChatFragmentReceiveCoordinator.FragmentSessionLoader loaderA =
                (scope, sender, message, now) -> {
                    List<LanChatStore.IncomingFragment> rows =
                            store.loadIncomingFragments(scope, sender, message, now);
                    bothLoaded.countDown();
                    try {
                        if (!releasePathA.await(3, java.util.concurrent.TimeUnit.SECONDS)) {
                            throw new AssertionError("Path A loader was not released");
                        }
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(interrupted);
                    }
                    return rows;
                };
        LanChatFragmentReceiveCoordinator.FragmentSessionLoader loaderB =
                (scope, sender, message, now) -> {
                    List<LanChatStore.IncomingFragment> rows =
                            store.loadIncomingFragments(scope, sender, message, now);
                    bothLoaded.countDown();
                    try {
                        if (!releasePathB.await(3, java.util.concurrent.TimeUnit.SECONDS)) {
                            throw new AssertionError("Path B loader was not released");
                        }
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(interrupted);
                    }
                    return rows;
                };

        java.util.concurrent.ExecutorService workers =
                java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            LanP2pFragments.Fragment pathAFragment = parts.get(parts.size() - 2);
            LanP2pFragments.Fragment pathBFragment = parts.get(parts.size() - 1);
            java.util.concurrent.Future<LanChatFragmentReceiveCoordinator.Result> pathAFuture =
                    workers.submit(() -> LanChatFragmentReceiveCoordinator.receive(
                            store, loaderA, RECEIVER, SENDER, MESSAGE,
                            pathAFragment.index, pathAFragment.count, pathAFragment.totalBytes,
                            pathAFragment.sha256, CREATED_AT, pathAFragment.base64Data,
                            "sender", NOW, pathACurrent::get,
                            new LanChatFragmentReceiveCoordinator.AckSender() {
                                @Override public boolean sendFragmentAck() {
                                    pathAFragmentAcks.incrementAndGet();
                                    return true;
                                }
                                @Override public boolean sendFinalAck() {
                                    pathAFinalAcks.incrementAndGet();
                                    return true;
                                }
                            },
                            (assembled, name) -> {
                                boolean committed = store.storeIncoming(RECEIVER, SENDER,
                                        MESSAGE, assembled, name, CREATED_AT, "12:00");
                                if (committed) {
                                    inboxCommits.incrementAndGet();
                                    // Retire Path A only after its durable Inbox commit.
                                    pathACurrent.set(false);
                                }
                                commitEntered.countDown();
                                try {
                                    if (!releaseCommit.await(3, java.util.concurrent.TimeUnit.SECONDS)) {
                                        throw new AssertionError("Inbox commit was not released");
                                    }
                                } catch (InterruptedException interrupted) {
                                    Thread.currentThread().interrupt();
                                    throw new AssertionError(interrupted);
                                }
                                return committed;
                            }, concurrentGate));

            java.util.concurrent.Future<LanChatFragmentReceiveCoordinator.Result> pathBFuture =
                    workers.submit(() -> LanChatFragmentReceiveCoordinator.receive(
                            store, loaderB, RECEIVER, SENDER, MESSAGE,
                            pathBFragment.index, pathBFragment.count, pathBFragment.totalBytes,
                            pathBFragment.sha256, CREATED_AT, pathBFragment.base64Data,
                            "sender", NOW, () -> true,
                            new LanChatFragmentReceiveCoordinator.AckSender() {
                                @Override public boolean sendFragmentAck() {
                                    pathBFragmentAcks.incrementAndGet();
                                    return true;
                                }
                                @Override public boolean sendFinalAck() {
                                    pathBFinalAcks.incrementAndGet();
                                    return true;
                                }
                            },
                            (assembled, name) -> {
                                inboxCommits.incrementAndGet();
                                return store.storeIncoming(RECEIVER, SENDER,
                                        MESSAGE, assembled, name, CREATED_AT, "12:00");
                            }, concurrentGate));

            assertTrue("both paths must load the completed durable session",
                    bothLoaded.await(3, java.util.concurrent.TimeUnit.SECONDS));
            releasePathA.countDown();
            assertTrue("Path A must enter the single Inbox commit while holding ReceiveGate",
                    commitEntered.await(3, java.util.concurrent.TimeUnit.SECONDS));
            releasePathB.countDown();

            LanChatFragmentReceiveCoordinator.Result pathB =
                    pathBFuture.get(3, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(LanChatFragmentReceiveCoordinator.Status.ASSEMBLY_BUSY, pathB.status);
            assertEquals(0, pathBFinalAcks.get());

            releaseCommit.countDown();
            LanChatFragmentReceiveCoordinator.Result pathA =
                    pathAFuture.get(3, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(LanChatFragmentReceiveCoordinator.Status.INBOX_COMMITTED_STALE, pathA.status);
            assertTrue(pathA.cacheCleared);
            assertFalse(pathA.finalAckSent);
            assertEquals(1, inboxCommits.get());
            assertEquals(0, pathAFinalAcks.get());
            assertEquals(1, pathAFragmentAcks.get());
            assertEquals(1, pathBFragmentAcks.get());
            assertTrue(store.loadIncomingFragments(RECEIVER, SENDER, MESSAGE, NOW).isEmpty());
            assertEquals(1, store.loadUndisplayedIncoming(RECEIVER, 10).size());

            // The other still-current path's completion probe must recover the final ACK
            // from the durable delivered marker, without a second Inbox commit.
            AtomicInteger recoveryFragmentAcks = new AtomicInteger();
            AtomicInteger recoveryFinalAcks = new AtomicInteger();
            LanChatFragmentReceiveCoordinator.Result recovered = receive(
                    parts.get(parts.size() - 1), new AtomicBoolean(true),
                    recoveryFragmentAcks, recoveryFinalAcks, new AtomicBoolean(true),
                    new AtomicInteger(), new AtomicBoolean(true));
            assertEquals(LanChatFragmentReceiveCoordinator.Status.ALREADY_DELIVERED,
                    recovered.status);
            assertTrue(recovered.finalAckSent);
            assertEquals(1, recoveryFragmentAcks.get());
            assertEquals(1, recoveryFinalAcks.get());
            assertEquals("recovery probe must not duplicate the durable Inbox row", 1,
                    store.loadUndisplayedIncoming(RECEIVER, 10).size());
            assertEquals(1, inboxCommits.get());
        } finally {
            releasePathA.countDown();
            releasePathB.countDown();
            releaseCommit.countDown();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(3, java.util.concurrent.TimeUnit.SECONDS));
        }
    }


}
