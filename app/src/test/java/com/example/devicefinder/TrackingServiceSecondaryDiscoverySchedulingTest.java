package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

/** Service-level regression coverage for independent, snapshot-bound secondary discovery. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceSecondaryDiscoverySchedulingTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static LanNetworkPath wifi(String iface, String address, int id) throws Exception {
        return LanNetworkPath.fromAndroidNetwork(ShadowNetwork.newInstance(id), iface,
                ip(address), 24, ip(address.substring(0, address.lastIndexOf('.') + 1) + "255"));
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    @Test
    public void secondaryPathsAreQueuedWithoutAnyCurrentPrimaryListener() throws Exception {
        TrackingService service = new TrackingService();
        LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 101);
        LanNetworkPath secondaryA = wifi("wlan1", "10.10.0.20", 102);
        LanNetworkPath secondaryB = wifi("wlan2", "172.20.0.20", 103);
        LanTransferPathSet paths = LanTransferPathSet.select(
                Arrays.asList(primary, secondaryA, secondaryB),
                Collections.<LanNetworkPath>emptyList(), Collections.<String>emptySet());
        LanChatListenerPathPlan captured = LanChatListenerPathPlan.from(paths, primary.network);
        setField(service, "lanChatListenerPathPlan", captured);
        assertEquals("the discovery window owns the exact captured immutable plan",
                captured, getField(service, "lanChatListenerPathPlan"));

        // No primary Listener Socket/Lease is installed on this Service instance.
        Method schedule = TrackingService.class.getDeclaredMethod(
                "scheduleSecondaryPathPeerHellos", LanChatListenerPathPlan.class);
        schedule.setAccessible(true);
        int queued = (Integer) schedule.invoke(service, captured);
        assertEquals("every captured secondary path receives its own bounded task", 2, queued);

        @SuppressWarnings("unchecked")
        Set<String> pending = (Set<String>) getField(service, "pendingSecondaryDiscoveryPaths");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (!pending.isEmpty() && System.nanoTime() < deadline) Thread.yield();
        assertTrue("secondary tasks must finish or reject stale resources promptly", pending.isEmpty());

        ExecutorService executor = (ExecutorService) getField(service, "lanChatProbeExecutor");
        executor.shutdownNow();
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS));
    }

    @Test
    public void replacementPlanCanQueueWhileOldSameFingerprintTaskIsStillPending()
            throws Exception {
        TrackingService service = new TrackingService();
        ExecutorService executor = (ExecutorService) getField(service, "lanChatProbeExecutor");
        CountDownLatch blockersStarted = new CountDownLatch(2);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch releaseSecond = new CountDownLatch(1);
        CountDownLatch betweenTasksStarted = new CountDownLatch(1);
        CountDownLatch releaseBetweenTasks = new CountDownLatch(1);
        executor.execute(() -> {
            blockersStarted.countDown();
            try { releaseFirst.await(3, TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        executor.execute(() -> {
            blockersStarted.countDown();
            try { releaseSecond.await(3, TimeUnit.SECONDS); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        try {
            assertTrue("both bounded probe workers must be held before discovery is queued",
                    blockersStarted.await(2, TimeUnit.SECONDS));

            LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 121);
            LanNetworkPath secondary = wifi("wlan1", "10.10.0.20", 122);
            LanTransferPathSet paths = LanTransferPathSet.select(
                    Arrays.asList(primary, secondary), Collections.<LanNetworkPath>emptyList(),
                    Collections.<String>emptySet());
            LanChatListenerPathPlan oldPlan = LanChatListenerPathPlan.from(paths, primary.network);
            LanChatListenerPathPlan replacement = LanChatListenerPathPlan.from(paths, primary.network);
            assertEquals(oldPlan.diagnosticFingerprint(), replacement.diagnosticFingerprint());
            setField(service, "lanChatListenerPathPlan", oldPlan);

            Method schedule = TrackingService.class.getDeclaredMethod(
                    "scheduleSecondaryPathPeerHellos", LanChatListenerPathPlan.class);
            schedule.setAccessible(true);
            assertEquals(1, ((Integer) schedule.invoke(service, oldPlan)).intValue());

            @SuppressWarnings("unchecked")
            Set<String> pending = (Set<String>) getField(service, "pendingSecondaryDiscoveryPaths");
            assertEquals("old plan owns one pending token", 1, pending.size());

            // Place a controlled barrier between the old task and replacement task in the
            // executor FIFO. This proves the old finally cleanup without relying on worker
            // scheduling luck or a busy-spin observation window.
            executor.execute(() -> {
                betweenTasksStarted.countDown();
                try { releaseBetweenTasks.await(3, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            });
            setField(service, "lanChatListenerPathPlan", replacement);
            assertEquals("replacement plan must not be suppressed by the old same-fingerprint task",
                    1, ((Integer) schedule.invoke(service, replacement)).intValue());
            assertEquals("both plan instances retain independent in-flight tokens", 2, pending.size());

            releaseFirst.countDown();
            assertTrue("old task must finish before the controlled barrier",
                    betweenTasksStarted.await(2, TimeUnit.SECONDS));
            assertEquals("old task finally must remove only its own token", 1, pending.size());

            releaseBetweenTasks.countDown();
            // Keep the second worker blocked while the first drains the replacement task and
            // this FIFO completion barrier. That makes the barrier a proof of task completion,
            // not merely proof that another worker picked up the barrier concurrently.
            executor.submit(() -> { }).get(2, TimeUnit.SECONDS);
            assertTrue("both stale/current tasks must exit without listener resources", pending.isEmpty());
            releaseSecond.countDown();
        } finally {
            releaseFirst.countDown();
            releaseBetweenTasks.countDown();
            releaseSecond.countDown();
            executor.shutdownNow();
            assertTrue("probe executor must terminate after deterministic queue cleanup",
                    executor.awaitTermination(2, TimeUnit.SECONDS));
        }
    }

    @Test
    public void capturedPlanIdentityRejectsReplacementEvenWhenTopologyFingerprintMatches()
            throws Exception {
        LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 111);
        LanNetworkPath secondary = wifi("wlan1", "10.10.0.20", 112);
        LanTransferPathSet paths = LanTransferPathSet.select(
                Arrays.asList(primary, secondary), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        LanChatListenerPathPlan captured = LanChatListenerPathPlan.from(paths, primary.network);
        LanChatListenerPathPlan replacement = LanChatListenerPathPlan.from(paths, primary.network);

        assertEquals(captured.diagnosticFingerprint(), replacement.diagnosticFingerprint());
        assertNotEquals("equal topology fingerprints still require distinct task identities",
                captured.instanceToken(), replacement.instanceToken());
        assertTrue(captured.isSamePlanInstance(captured));
        assertFalse("queued work must not silently retarget a replacement plan",
                captured.isSamePlanInstance(replacement));
    }
}
