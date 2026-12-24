package com.example.devicefinder;

import static org.junit.Assert.*;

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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatRetryProbeAdmissionTest {
    private static final String DB_NAME = "lan_p2p_delivery.db";
    private Context app;
    private LanChatStore store;
    private LanChatTargetDatagramDispatcher dispatcher;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.deleteDatabase(DB_NAME);
        store = new LanChatStore(app);
        dispatcher = new LanChatTargetDatagramDispatcher(
                new LanChatTargetDispatchCoordinator(new LanChatTargetDispatchGate(),
                        new LanChatTargetDispatchCoordinator.TargetState() {
                            @Override public boolean isTargetAcked(String messageId, String peerId) {
                                return store.isTargetAcked(messageId, peerId);
                            }
                            @Override public boolean isTargetFragmentAcked(
                                    String messageId, String peerId, int fragmentIndex) {
                                return store.isTargetFragmentAcked(messageId, peerId, fragmentIndex);
                            }
                        }));
    }

    @After public void tearDown() {
        if (store != null) { store.closeStore(); store = null; }
        app.deleteDatabase(DB_NAME);
    }

    @Test public void queuedProbeIsSuppressedWhenTargetAcksBeforeExecutorDispatches() throws Exception {
        String messageId = "queued-probe-ack-race";
        String peerId = "android-probe-peer";
        InetSocketAddress endpoint = new InetSocketAddress(
                InetAddress.getByName("192.168.60.3"), 8888);
        assertTrue(store.enqueueWithRecipientSnapshot(messageId, "sender-peer", "body",
                1_000L, Collections.singletonMap(peerId, endpoint)));

        ExecutorService probeExecutor = Executors.newSingleThreadExecutor();
        CountDownLatch taskQueued = new CountDownLatch(1);
        CountDownLatch releaseTask = new CountDownLatch(1);
        AtomicBoolean probeInvoked = new AtomicBoolean(false);
        try {
            Future<Boolean> result = probeExecutor.submit(() -> {
                taskQueued.countDown();
                assertTrue(releaseTask.await(2, TimeUnit.SECONDS));
                return dispatcher.dispatchIfPending(messageId, peerId, -1, false,
                        () -> probeInvoked.set(true));
            });
            assertTrue(taskQueued.await(2, TimeUnit.SECONDS));
            assertTrue("ACK commits through the same per-target coordinator",
                    dispatcher.runExclusive(messageId, peerId,
                            () -> store.acknowledge(messageId, peerId)));
            releaseTask.countDown();
            assertFalse("queued challenge must not pass the production target ACK gate",
                    result.get(2, TimeUnit.SECONDS));
            assertFalse("no probe action may run for an ACKed target", probeInvoked.get());
            assertTrue(store.isTargetAcked(messageId, peerId));
        } finally {
            releaseTask.countDown();
            probeExecutor.shutdownNow();
            assertTrue(probeExecutor.awaitTermination(2, TimeUnit.SECONDS));
        }
    }

    @Test public void peerRecoveryOnlySelectsMessagesWithThatPeerStillUnacked() throws Exception {
        String messageId = "peer-recovery-scope";
        String notePeer = "android-note8";
        String fourXPeer = "android-4x";
        Map<String, InetSocketAddress> targets = new HashMap<>();
        targets.put(notePeer, new InetSocketAddress(InetAddress.getByName("192.168.60.5"), 8888));
        targets.put(fourXPeer, new InetSocketAddress(InetAddress.getByName("192.168.60.6"), 8888));
        assertTrue(store.enqueueWithRecipientSnapshot(messageId, "sender-peer", "body",
                1_000L, targets));
        assertTrue(store.acknowledge(messageId, notePeer));

        assertFalse("an ACKed peer must not wake this message", store.hasUnackedTargetForAnyPeer(
                messageId, Collections.singleton(notePeer)));
        assertTrue("the still-unacked peer remains a valid recovery trigger",
                store.hasUnackedTargetForAnyPeer(messageId, Collections.singleton(fourXPeer)));
        assertTrue("one of several recovered peers may still be a fixed pending target",
                store.hasUnackedTargetForAnyPeer(messageId,
                        new HashSet<>(Arrays.asList(notePeer, fourXPeer))));
        assertFalse("an unrelated peer must not wake this message",
                store.hasUnackedTargetForAnyPeer(messageId, Collections.singleton("unrelated-peer")));
    }

    @Test public void unackedTargetStillAllowsOneDirectedProbeAction() throws Exception {
        String messageId = "queued-probe-unacked";
        String peerId = "android-probe-peer";
        InetSocketAddress endpoint = new InetSocketAddress(
                InetAddress.getByName("192.168.60.4"), 8888);
        assertTrue(store.enqueueWithRecipientSnapshot(messageId, "sender-peer", "body",
                1_000L, Collections.singletonMap(peerId, endpoint)));
        AtomicBoolean probeInvoked = new AtomicBoolean(false);
        assertTrue(dispatcher.dispatchIfPending(messageId, peerId, -1, false,
                () -> probeInvoked.set(true)));
        assertTrue(probeInvoked.get());
    }
}