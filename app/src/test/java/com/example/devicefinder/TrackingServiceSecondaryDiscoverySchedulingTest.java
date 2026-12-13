package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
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
        assertTrue(captured.isSamePlanInstance(captured));
        assertFalse("queued work must not silently retarget a replacement plan",
                captured.isSamePlanInstance(replacement));
    }
}
