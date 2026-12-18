package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatStoreMultiHelperConcurrencyAuditTest {
    private static final String DB_NAME = "u26_multi_helper_concurrency.db";
    private Context context;
    private LanChatStore first;
    private LanChatStore second;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        first = new LanChatStore(context, DB_NAME);
        second = new LanChatStore(context, DB_NAME);
        first.getWritableDatabase();
        second.getWritableDatabase();
    }

    @After public void tearDown() {
        if (first != null) first.closeStore();
        if (second != null) second.closeStore();
        context.deleteDatabase(DB_NAME);
    }

    @Test public void twoSqliteHelpersCannotUnionConcurrentFixedRecipientSnapshots()
            throws Exception {
        final long createdAt = System.currentTimeMillis();
        Map<String, InetSocketAddress> routeA = Collections.singletonMap(
                "android-u26-peer-a", new InetSocketAddress("192.168.1.10", 8888));
        Map<String, InetSocketAddress> routeB = Collections.singletonMap(
                "android-u26-peer-b", new InetSocketAddress("192.168.1.11", 8888));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> a = workers.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) return false;
                return first.enqueueWithRecipientSnapshot("u26-cross-helper-outbox",
                        "android-u26-sender", "same immutable payload", 1_700_000_000_000L,
                        routeA);
            });
            Future<Boolean> b = workers.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) return false;
                return second.enqueueWithRecipientSnapshot("u26-cross-helper-outbox",
                        "android-u26-sender", "same immutable payload", 1_700_000_000_000L,
                        routeB);
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertTrue(a.get(10, TimeUnit.SECONDS));
            assertTrue(b.get(10, TimeUnit.SECONDS));

            List<LanChatStore.Target> targets = first.loadTargets("u26-cross-helper-outbox");
            assertEquals("one transaction wins; the competing helper cannot union recipients",
                    1, targets.size());
            assertTrue("the frozen recipient is exactly one concurrent caller's snapshot",
                    "android-u26-peer-a".equals(targets.get(0).peerId)
                            || "android-u26-peer-b".equals(targets.get(0).peerId));
            assertTrue("idempotent re-entry with a third peer cannot expand the snapshot",
                    second.enqueueWithRecipientSnapshot("u26-cross-helper-outbox",
                            "android-u26-sender", "same immutable payload",
                            createdAt + 1L, Collections.singletonMap(
                                    "android-u26-peer-c",
                                    new InetSocketAddress("192.168.1.12", 8888))));
            assertEquals(1, second.loadTargets("u26-cross-helper-outbox").size());
        } finally {
            start.countDown();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test public void concurrentInboxCopiesAcrossIndependentHelpersCommitOneDurableRow()
            throws Exception {
        final long createdAt = System.currentTimeMillis();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> a = workers.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) return false;
                return first.storeIncoming("android:u26-receiver", "android-u26-sender",
                        "u26-cross-helper-inbox", "same authenticated payload",
                        "sender", createdAt, "12:00:00");
            });
            Future<Boolean> b = workers.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) return false;
                return second.storeIncoming("android:u26-receiver", "android-u26-sender",
                        "u26-cross-helper-inbox", "same authenticated payload",
                        "sender", createdAt, "12:00:00");
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertTrue(a.get(10, TimeUnit.SECONDS));
            assertTrue(b.get(10, TimeUnit.SECONDS));
            assertEquals(1, first.loadUndisplayedIncoming("android:u26-receiver", 10).size());
            assertFalse(second.storeIncoming("android:u26-receiver", "android-u26-sender",
                    "u26-cross-helper-inbox", "conflicting payload", "sender",
                    createdAt, "12:00:00"));
            assertEquals(1, second.loadUndisplayedIncoming("android:u26-receiver", 10).size());
        } finally {
            start.countDown();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test public void attemptReservationIsCompareAndSetAcrossIndependentHelpers()
            throws Exception {
        final long now = System.currentTimeMillis();
        Map<String, InetSocketAddress> route = Collections.singletonMap(
                "android-u26-cas-peer", new InetSocketAddress("192.168.1.20", 8888));
        assertTrue(first.enqueueWithRecipientSnapshot("u26-cross-helper-reservation",
                "android-u26-sender", "reservation body", 1_700_000_000_000L, route));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> a = workers.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) return false;
                return first.markAttempt("u26-cross-helper-reservation", "android-u26-cas-peer",
                        "192.168.1.20:8888", "", 1_700_000_000_100L);
            });
            Future<Boolean> b = workers.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) return false;
                return second.markAttempt("u26-cross-helper-reservation", "android-u26-cas-peer",
                        "192.168.1.20:8888", "", 1_700_000_000_100L);
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            boolean aReserved = a.get(10, TimeUnit.SECONDS);
            boolean bReserved = b.get(10, TimeUnit.SECONDS);
            assertNotEquals("only one connection may reserve this exact attempt",
                    aReserved, bReserved);
            assertEquals(1, first.loadTargets("u26-cross-helper-reservation").get(0).attemptCount);
            assertTrue(second.acknowledge("u26-cross-helper-reservation", "android-u26-cas-peer"));
            assertTrue(first.allTargetsAcked("u26-cross-helper-reservation"));
        } finally {
            start.countDown();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS));
        }
    }
}
