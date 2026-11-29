package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;

public class LanDispatchGateTest {
    private LanNetworkPath path(String iface, String address) throws Exception {
        return LanNetworkPath.localInterfaceCandidate(iface,
                (Inet4Address) InetAddress.getByName(address), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
    }

    private static void await(CountDownLatch latch) throws Exception {
        assertTrue("timed out waiting for test coordination",
                latch.await(2, TimeUnit.SECONDS));
    }

    @Test public void pathWriteExcludesSamePathDispatchButNotOtherPaths() throws Exception {
        LanNetworkPath a = path("wlan0", "192.168.50.2");
        LanNetworkPath b = path("wlan1", "192.168.60.2");
        LanPathLifecycle lifecycle = new LanPathLifecycle("epoch-A");
        LanPathLifecycle.Reconciliation initial = lifecycle.reconcileCompletePlan(
                java.util.Arrays.asList(a, b));
        LanPathVersion va = initial.current.versionFor(a.identity());
        LanPathVersion vb = initial.current.versionFor(b.identity());
        LanPathResourceOwner oa = new LanPathResourceOwner(va, lifecycle);
        LanPathResourceOwner ob = new LanPathResourceOwner(vb, lifecycle);
        LanDispatchGate gate = new LanDispatchGate("epoch-A");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch writerEntered = new CountDownLatch(1);
        CountDownLatch releaseWriter = new CountDownLatch(1);
        CountDownLatch sameDispatchEntered = new CountDownLatch(1);
        try {
            Future<?> writer = pool.submit(() -> gate.withPathWrite(a.identity(), () -> {
                writerEntered.countDown();
                try { await(releaseWriter); }
                catch (Exception e) { throw new AssertionError(e); }
            }));
            await(writerEntered);

            AtomicBoolean sameDispatched = new AtomicBoolean(false);
            Future<Boolean> same = pool.submit(() -> gate.dispatch(va, oa, lifecycle,
                    () -> { sameDispatched.set(true); sameDispatchEntered.countDown(); }));
            assertFalse("same-path dispatch must remain blocked",
                    sameDispatchEntered.await(150, TimeUnit.MILLISECONDS));

            AtomicBoolean otherDispatched = new AtomicBoolean(false);
            assertTrue(gate.dispatch(vb, ob, lifecycle, () -> otherDispatched.set(true)));
            assertTrue("independent path should not be blocked", otherDispatched.get());

            releaseWriter.countDown();
            writer.get(2, TimeUnit.SECONDS);
            assertTrue(same.get(2, TimeUnit.SECONDS));
            assertTrue(sameDispatched.get());
        } finally {
            releaseWriter.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(2, TimeUnit.SECONDS));
        }
    }

    @Test public void serviceWriteExcludesDispatchUntilPublicationCompletes() throws Exception {
        LanNetworkPath path = path("wlan0", "192.168.50.2");
        LanPathLifecycle lifecycle = new LanPathLifecycle("epoch-A");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanDispatchGate gate = new LanDispatchGate("epoch-A");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch writerEntered = new CountDownLatch(1);
        CountDownLatch releaseWriter = new CountDownLatch(1);
        CountDownLatch dispatchEntered = new CountDownLatch(1);
        try {
            Future<?> writer = pool.submit(() -> gate.closeService(() -> {
                writerEntered.countDown();
                try { await(releaseWriter); }
                catch (Exception e) { throw new AssertionError(e); }
            }));
            await(writerEntered);
            Future<Boolean> dispatch = pool.submit(() -> gate.dispatch(version, owner, lifecycle,
                    dispatchEntered::countDown));
            assertFalse(dispatchEntered.await(150, TimeUnit.MILLISECONDS));
            releaseWriter.countDown();
            writer.get(2, TimeUnit.SECONDS);
            assertFalse("dispatch must be rejected after service teardown publication",
                    dispatch.get(2, TimeUnit.SECONDS));
            assertEquals("closed service must never execute a queued dispatch",
                    1L, dispatchEntered.getCount());
        } finally {
            releaseWriter.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(2, TimeUnit.SECONDS));
        }
    }

    @Test public void serviceClosePermanentlyRejectsLaterDispatches() throws Exception {
        LanNetworkPath path = path("wlan0", "192.168.50.2");
        LanPathLifecycle lifecycle = new LanPathLifecycle("epoch-A");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanDispatchGate gate = new LanDispatchGate("epoch-A");
        gate.closeService(() -> { });
        assertTrue(gate.isServiceClosed());
        assertFalse(gate.dispatch(version, owner, lifecycle, () -> fail("must not dispatch")));
    }

    @Test public void closedServiceRejectsLaterPathMutations() throws Exception {
        LanNetworkPath path = path("wlan0", "192.168.50.2");
        LanDispatchGate gate = new LanDispatchGate("epoch-A");
        gate.closeService(() -> { });
        AtomicBoolean mutated = new AtomicBoolean(false);
        gate.withPathWrite(path.identity(), () -> mutated.set(true));
        assertFalse("closed service must reject later path mutations", mutated.get());
    }

    @Test public void dispatchRejectsWrongEpochRetiredPathAndRevokedOwner() throws Exception {
        LanNetworkPath path = path("wlan0", "192.168.50.2");
        LanPathLifecycle lifecycle = new LanPathLifecycle("epoch-A");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanDispatchGate gate = new LanDispatchGate("epoch-A");
        AtomicBoolean invoked = new AtomicBoolean(false);

        assertFalse(gate.dispatch(new LanPathVersion("epoch-B", path.identity(), 1L),
                owner, lifecycle, () -> invoked.set(true)));
        assertTrue(owner.revoke());
        assertFalse(gate.dispatch(version, owner, lifecycle, () -> invoked.set(true)));
        assertFalse(invoked.get());

        LanPathResourceOwner retiredOwner = new LanPathResourceOwner(version, lifecycle);
        lifecycle.reconcileCompletePlan(Collections.<LanNetworkPath>emptyList());
        assertFalse(gate.dispatch(version, retiredOwner, lifecycle, () -> invoked.set(true)));
        assertFalse(invoked.get());
    }
}
