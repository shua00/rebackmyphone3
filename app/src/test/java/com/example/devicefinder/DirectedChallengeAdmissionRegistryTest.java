package com.example.devicefinder;

import org.junit.After;
import org.junit.Test;
import java.net.DatagramSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

// Isolated candidate: atomic nonce admission regression coverage.
public class DirectedChallengeAdmissionRegistryTest {
    private final List<DatagramSocket> sockets = new ArrayList<>();

    private LanChatDispatchContext context(String interfaceName, long generation) throws Exception {
        LanPathIdentity identity = new LanPathIdentity(
                LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE, null, interfaceName);
        LanPathVersion version = new LanPathVersion("admission-epoch", identity, generation);
        LanPathResourceOwner owner = new LanPathResourceOwner(version);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket socket = new DatagramSocket(0, java.net.InetAddress.getByName("127.0.0.1"));
        sockets.add(socket);
        LanChatListenerRuntime.Lease lease = runtime.register(interfaceName, socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(
                runtime, socket, interfaceName, lease.generation);
        assertNotNull(context);
        return context;
    }

    @After public void closeSockets() {
        for (DatagramSocket socket : sockets) socket.close();
    }

    @Test public void samePeerAndSameLeaseHasOnlyOneAdmission() throws Exception {
        DirectedChallengeAdmissionRegistry registry = new DirectedChallengeAdmissionRegistry();
        LanChatDispatchContext context = context("admission-a", 1L);
        DirectedChallengeAdmissionRegistry.Admission first = registry.tryAcquire("peer", context);
        assertNotNull(first);
        assertNull(registry.tryAcquire("peer", context));
        assertEquals(1, registry.size());
        assertTrue(registry.release(first));
        assertFalse(registry.release(first));
        DirectedChallengeAdmissionRegistry.Admission replacement =
                registry.tryAcquire("peer", context);
        assertNotNull(replacement);
        assertFalse("a stale nonce must not release its replacement", registry.release(first));
        assertEquals(1, registry.size());
        assertTrue(registry.release(replacement));
    }

    @Test public void differentPeersAndDifferentPathGenerationsRemainIndependent() throws Exception {
        DirectedChallengeAdmissionRegistry registry = new DirectedChallengeAdmissionRegistry();
        LanChatDispatchContext generationOne = context("admission-a", 1L);
        LanChatDispatchContext generationTwo = context("admission-a", 2L);
        LanChatDispatchContext otherPath = context("admission-b", 1L);
        assertNotNull(registry.tryAcquire("peer-a", generationOne));
        assertNotNull(registry.tryAcquire("peer-b", generationOne));
        assertNotNull(registry.tryAcquire("peer-a", generationTwo));
        assertNotNull(registry.tryAcquire("peer-a", otherPath));
        assertEquals(4, registry.size());
    }

    @Test public void concurrentEntrantsForSamePeerAndLeaseHaveSingleWinner() throws Exception {
        final DirectedChallengeAdmissionRegistry registry = new DirectedChallengeAdmissionRegistry();
        final LanChatDispatchContext context = context("admission-race", 1L);
        final CountDownLatch ready = new CountDownLatch(2);
        final CountDownLatch start = new CountDownLatch(1);
        final AtomicInteger winners = new AtomicInteger();
        Runnable contender = () -> {
            ready.countDown();
            try { start.await(); } catch (InterruptedException e) {
                Thread.currentThread().interrupt(); return;
            }
            if (registry.tryAcquire("peer", context) != null) winners.incrementAndGet();
        };
        Thread first = new Thread(contender);
        Thread second = new Thread(contender);
        first.start(); second.start();
        ready.await(); start.countDown();
        first.join(); second.join();
        assertEquals(1, winners.get());
        assertEquals(1, registry.size());
    }
}
