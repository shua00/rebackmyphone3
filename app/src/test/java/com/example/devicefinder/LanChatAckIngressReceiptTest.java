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

import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatAckIngressReceiptTest {
    private static final String DB_NAME = "lan_p2p_delivery.db";
    private Context app;
    private LanChatStore store;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.deleteDatabase(DB_NAME);
        store = new LanChatStore(app);
    }

    @After public void tearDown() {
        if (store != null) { store.closeStore(); store = null; }
        app.deleteDatabase(DB_NAME);
    }

    private static final class Fixture implements AutoCloseable {
        final LanNetworkPath path;
        final String pathKey;
        final String peer = "android-ack-peer";
        final InetAddress peerAddress;
        final int peerPort = 8888;
        final InetSocketAddress endpoint;
        final LanPathLifecycle lifecycle = new LanPathLifecycle("ack-receipt-test-epoch");
        final LanDispatchGate gate = new LanDispatchGate("ack-receipt-test-epoch");
        final LanChatPathRegistry registry = new LanChatPathRegistry();
        final LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        final DatagramSocket socket;
        final LanPathVersion version;
        final LanPathResourceOwner owner;
        final LanChatListenerRuntime.Lease lease;
        final LanChatDispatchContext context;

        Fixture() throws Exception {
            path = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.50.255"));
            pathKey = path.identity().stableKey();
            peerAddress = InetAddress.getByName("192.168.50.3");
            endpoint = new InetSocketAddress(peerAddress, peerPort);
            version = lifecycle.reconcileCompletePlan(Collections.singletonList(path))
                    .current.versionFor(path.identity());
            owner = new LanPathResourceOwner(version, lifecycle);
            socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
            lease = runtime.register(pathKey, socket, version, owner);
            registry.recordVerifiedPeer(peer, pathKey, endpoint, 100L, 100_000L,
                    socket, lease.generation);
            context = LanChatDispatchContext.capture(runtime, socket, pathKey, lease.generation);
            assertNotNull(context);
        }

        LanChatAckIngressReceipt capture(String messageId, String type, int fragmentIndex) {
            return LanChatAckIngressReceipt.capture(messageId, peer, peerAddress, peerPort,
                    context, type, fragmentIndex, gate, lifecycle, registry, 200L);
        }

        void retire() {
            gate.withPathWrite(path.identity(), () -> {
                owner.revoke();
                runtime.remove(lease);
            });
        }

        @Override public void close() { socket.close(); }
    }

    @Test public void ordinaryAckReceiptSurvivesListenerRetirementForOnlyItsDurableMutation()
            throws Exception {
        try (Fixture f = new Fixture()) {
            String messageId = "ack-receipt-ordinary";
            LanChatAckIngressReceipt receipt = f.capture(messageId, "chat.ack", -1);
            assertNotNull("receipt must be captured on the live authenticated route", receipt);
            f.retire();

            boolean receiptAdmitted = receipt.matches(messageId, f.peer, f.peerAddress,
                    f.peerPort, f.context, "chat.ack", -1);
            assertTrue("captured receipt remains valid for the exact ACK after retirement",
                    receiptAdmitted);
            assertTrue(LanChatAckIngressReceipt.isPersistenceAllowed(
                    true, f.peerAddress, f.context, receiptAdmitted));
            assertFalse("retired context cannot authorize a payload/reply dispatch",
                    f.context.dispatch(f.gate, f.lifecycle,
                            () -> fail("retired listener must not dispatch")));

            assertTrue(store.enqueueWithRecipientSnapshot(messageId, "desktop-peer", "body",
                    300L, Collections.singletonMap(f.peer, f.endpoint)));
            ExecutorService ackWorker = Executors.newSingleThreadExecutor();
            try {
                Future<Boolean> persisted = ackWorker.submit(() -> {
                    boolean admitted = receipt.matches(messageId, f.peer, f.peerAddress,
                            f.peerPort, f.context, "chat.ack", -1);
                    if (!LanChatAckIngressReceipt.isPersistenceAllowed(
                            true, f.peerAddress, f.context, admitted)) return false;
                    return store.acknowledge(messageId, f.peer);
                });
                assertTrue("the delayed ACK worker must persist the authorized message ACK",
                        persisted.get(2, TimeUnit.SECONDS));
            } finally {
                ackWorker.shutdownNow();
                assertTrue(ackWorker.awaitTermination(2, TimeUnit.SECONDS));
            }
            assertTrue(store.allTargetsAcked(messageId));
            assertNull("receipt retirement must not restore a peer route",
                    f.registry.getFreshPeerRouteBinding(f.peer, f.pathKey, 300L));
        }
    }

    @Test public void fragmentAckReceiptPreservesExactFragmentIndexButNoOtherIndex()
            throws Exception {
        try (Fixture f = new Fixture()) {
            LanChatAckIngressReceipt receipt =
                    f.capture("ack-receipt-fragment", "chat.fragment.ack", 3);
            assertNotNull(receipt);
            assertTrue(store.enqueueWithRecipientSnapshot("ack-receipt-fragment",
                    "desktop-peer", "fragment body", 300L,
                    Collections.singletonMap(f.peer, f.endpoint)));
            assertTrue(store.initializeTargetFragmentProgress(
                    "ack-receipt-fragment", f.peer, 4));
            f.retire();
            boolean receiptAdmitted = receipt.matches("ack-receipt-fragment", f.peer,
                    f.peerAddress, f.peerPort, f.context, "chat.fragment.ack", 3);
            assertTrue(receiptAdmitted);

            ExecutorService ackWorker = Executors.newSingleThreadExecutor();
            try {
                Future<Boolean> persisted = ackWorker.submit(() -> {
                    boolean admitted = receipt.matches("ack-receipt-fragment", f.peer,
                            f.peerAddress, f.peerPort, f.context, "chat.fragment.ack", 3);
                    if (!LanChatAckIngressReceipt.isPersistenceAllowed(
                            true, f.peerAddress, f.context, admitted)) return false;
                    return store.acknowledgeTargetFragment(
                            "ack-receipt-fragment", f.peer, 3);
                });
                assertTrue("the delayed fragment ACK worker must persist its exact bitmap bit",
                        persisted.get(2, TimeUnit.SECONDS));
            } finally {
                ackWorker.shutdownNow();
                assertTrue(ackWorker.awaitTermination(2, TimeUnit.SECONDS));
            }
            assertEquals("0001", store.loadTargetFragmentAckBitmap(
                    "ack-receipt-fragment", f.peer));
            assertFalse("fragment receipt cannot dispatch after retirement",
                    f.context.dispatch(f.gate, f.lifecycle,
                            () -> fail("retired listener must not dispatch")));
            assertFalse(receipt.matches("ack-receipt-fragment", f.peer, f.peerAddress,
                    f.peerPort, f.context, "chat.fragment.ack", 4));
            assertFalse(receipt.matches("ack-receipt-fragment", f.peer, f.peerAddress,
                    f.peerPort, f.context, "chat.ack", 3));
        }
    }

    @Test public void captureRejectsUnknownAckKindsAndInvalidFragmentIndexes() throws Exception {
        try (Fixture f = new Fixture()) {
            assertNull(f.capture("invalid-ordinary-index", "chat.ack", 0));
            assertNull(f.capture("invalid-fragment-index", "chat.fragment.ack", -1));
            assertNull(f.capture("invalid-fragment-range", "chat.fragment.ack",
                    LanP2pFragments.MAX_FRAGMENTS));
            assertNull(f.capture("unknown-ack-kind", "chat.unknown.ack", -1));
        }
    }

    @Test public void receiptCannotBeCapturedAfterListenerLeaseRetirement() throws Exception {
        try (Fixture f = new Fixture()) {
            f.retire();
            assertNull(f.capture("ack-after-retire", "chat.ack", -1));
            assertFalse(LanChatAckIngressReceipt.isPersistenceAllowed(
                    true, f.peerAddress, f.context, false));
        }
    }

    @Test public void receiptIdentityRejectsWrongMessagePeerEndpointAndLease() throws Exception {
        try (Fixture f = new Fixture()) {
            LanChatAckIngressReceipt receipt = f.capture("ack-identity", "chat.ack", -1);
            assertNotNull(receipt);
            assertFalse(receipt.matches("other-message", f.peer, f.peerAddress,
                    f.peerPort, f.context, "chat.ack", -1));
            assertFalse(receipt.matches("ack-identity", "other-peer", f.peerAddress,
                    f.peerPort, f.context, "chat.ack", -1));
            assertFalse(receipt.matches("ack-identity", f.peer, InetAddress.getByName("192.168.50.4"),
                    f.peerPort, f.context, "chat.ack", -1));
            assertFalse(receipt.matches("ack-identity", f.peer, f.peerAddress,
                    f.peerPort + 1, f.context, "chat.ack", -1));

            DatagramSocket replacementSocket = new DatagramSocket(
                    0, InetAddress.getByName("127.0.0.1"));
            try {
                LanPathResourceOwner replacementOwner =
                        new LanPathResourceOwner(f.version, f.lifecycle);
                LanChatListenerRuntime.Lease replacementLease = f.runtime.register(
                        f.pathKey, replacementSocket, f.version, replacementOwner);
                LanChatDispatchContext replacementContext = LanChatDispatchContext.capture(
                        f.runtime, replacementSocket, f.pathKey, replacementLease.generation);
                assertNotNull(replacementContext);
                assertFalse("a replacement listener Lease cannot reuse the old receipt",
                        receipt.matches("ack-identity", f.peer, f.peerAddress,
                                f.peerPort, replacementContext, "chat.ack", -1));
            } finally {
                replacementSocket.close();
            }
        }
    }

    @Test public void pathRetirementWinningTheGateRacePreventsReceiptCapture() throws Exception {
        try (Fixture f = new Fixture()) {
            ExecutorService pool = Executors.newSingleThreadExecutor();
            CountDownLatch writerEntered = new CountDownLatch(1);
            CountDownLatch releaseWriter = new CountDownLatch(1);
            try {
                Future<?> writer = pool.submit(() -> f.gate.withPathWrite(f.path.identity(), () -> {
                    writerEntered.countDown();
                    try {
                        assertTrue(releaseWriter.await(2, TimeUnit.SECONDS));
                        f.owner.revoke();
                        f.runtime.remove(f.lease);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(interrupted);
                    }
                }));
                assertTrue(writerEntered.await(2, TimeUnit.SECONDS));
                Future<LanChatAckIngressReceipt> capture = pool.submit(
                        () -> f.capture("ack-race-lost", "chat.ack", -1));
                releaseWriter.countDown();
                writer.get(2, TimeUnit.SECONDS);
                assertNull("capture queued behind retirement must fail", capture.get(2, TimeUnit.SECONDS));
            } finally {
                releaseWriter.countDown();
                pool.shutdownNow();
                assertTrue(pool.awaitTermination(2, TimeUnit.SECONDS));
            }
        }
    }
}