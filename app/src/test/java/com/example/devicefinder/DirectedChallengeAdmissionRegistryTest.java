package com.example.devicefinder;

import org.junit.Test;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class DirectedChallengeAdmissionRegistryTest {
    private LanChatDispatchContext context(String interfaceName, int suffix) throws Exception {
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(interfaceName,
                (Inet4Address) InetAddress.getByName("192.168.50." + suffix), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
        LanPathLifecycle lifecycle = new LanPathLifecycle("admission-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        LanChatListenerRuntime.Lease lease = runtime.register(interfaceName, socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(
                runtime, socket, interfaceName, lease.generation);
        assertNotNull(context);
        return context;
    }

    @Test public void samePeerAndSameLeaseHasOnlyOneAdmission() throws Exception {
        DirectedChallengeAdmissionRegistry registry = new DirectedChallengeAdmissionRegistry();
        LanChatDispatchContext context = context("admission-a", 2);
        DirectedChallengeAdmissionRegistry.Admission first = registry.tryAcquire("peer", context);
        assertNotNull(first);
        assertNull(registry.tryAcquire("peer", context));
        assertEquals(1, registry.size());
        assertTrue(registry.release(first));
        assertFalse(registry.release(first));
        assertNotNull(registry.tryAcquire("peer", context));
    }

    @Test public void differentPeersAndDifferentPathGenerationsRemainIndependent() throws Exception {
        DirectedChallengeAdmissionRegistry registry = new DirectedChallengeAdmissionRegistry();
        LanChatDispatchContext a1 = context("admission-a", 3);
        LanChatDispatchContext a2 = context("admission-a", 4);
        LanChatDispatchContext b1 = context("admission-b", 5);
        assertNotNull(registry.tryAcquire("peer-a", a1));
        assertNotNull(registry.tryAcquire("peer-b", a1));
        assertNotNull(registry.tryAcquire("peer-a", a2));
        assertNotNull(registry.tryAcquire("peer-a", b1));
        assertEquals(4, registry.size());
    }

    @Test public void concurrentEntrantsForSamePeerAndLeaseHaveSingleWinner() throws Exception {
        final DirectedChallengeAdmissionRegistry registry = new DirectedChallengeAdmissionRegistry();
        final LanChatDispatchContext context = context("admission-race", 6);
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
