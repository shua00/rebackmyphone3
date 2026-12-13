package com.example.devicefinder;

import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Collections;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** A4 service-level coverage for path removal/re-add and delayed old-generation cleanup. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServicePathGenerationRaceTest {
    private static Object field(Object target, String name) throws Exception {
        Field value = TrackingService.class.getDeclaredField(name);
        value.setAccessible(true);
        return value.get(target);
    }

    private static DatagramSocket socket() throws Exception {
        return new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
    }

    @Test
    public void removedAndReaddedPathRejectsOldAckAndOldCleanupCannotRemoveReplacement()
            throws Exception {
        TrackingService service = new TrackingService();
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        LanChatPathRegistry registry =
                (LanChatPathRegistry) field(service, "lanChatPathRegistry");

        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("a4-wlan0",
                (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.44.255"));
        String fingerprint = path.diagnosticFingerprint();
        DatagramSocket oldSocket = socket();
        DatagramSocket replacementSocket = socket();
        try {
            lifecycle.reconcileCompletePlan(Collections.singletonList(path));
            LanPathVersion oldVersion = lifecycle.versionFor(path.identity());
            assertNotNull(oldVersion);
            LanPathResourceOwner oldOwner = new LanPathResourceOwner(oldVersion, lifecycle);
            LanChatListenerInstance oldInstance =
                    new LanChatListenerInstance(fingerprint, oldVersion, oldOwner);
            assertTrue(runtime.installInstance(oldInstance));
            LanChatListenerRuntime.Lease oldLease =
                    runtime.register(fingerprint, oldSocket, oldVersion, oldOwner);

            // Remove the logical path completely. The old version is permanently retired.
            lifecycle.reconcileCompletePlan(Collections.<LanNetworkPath>emptyList());
            assertFalse(lifecycle.isCurrent(oldVersion));
            assertFalse(oldOwner.isActive());
            assertTrue(runtime.remove(oldLease));
            assertTrue(runtime.removeInstance(oldInstance));

            // Re-add the same interface/address: its diagnostic fingerprint is identical,
            // but its Path Generation must be a new authorization epoch.
            lifecycle.reconcileCompletePlan(Collections.singletonList(path));
            LanPathVersion replacementVersion = lifecycle.versionFor(path.identity());
            assertNotNull(replacementVersion);
            assertTrue("remove/re-add must advance the path generation",
                    replacementVersion.pathGeneration > oldVersion.pathGeneration);
            LanPathResourceOwner replacementOwner =
                    new LanPathResourceOwner(replacementVersion, lifecycle);
            LanChatListenerInstance replacementInstance =
                    new LanChatListenerInstance(fingerprint, replacementVersion, replacementOwner);
            assertTrue(runtime.installInstance(replacementInstance));
            LanChatListenerRuntime.Lease replacementLease =
                    runtime.register(fingerprint, replacementSocket, replacementVersion,
                            replacementOwner);

            // Delayed old-worker finally cleanup is compare-and-remove only. It must not
            // erase the replacement's instance or listener lease on the same path key.
            assertFalse("old finally cannot remove the replacement Lease", runtime.remove(oldLease));
            assertFalse("old finally cannot remove the replacement receive-loop owner",
                    runtime.removeInstance(oldInstance));
            assertSame(replacementLease, runtime.get(fingerprint));
            assertSame(replacementInstance, runtime.getInstance(fingerprint));
            assertTrue(runtime.isCurrent(replacementLease));

            InetSocketAddress endpoint = new InetSocketAddress(
                    InetAddress.getByName("192.168.44.31"), 8888);
            assertFalse("delayed ACK from the retired Path Generation cannot publish a Route",
                    service.admitVerifiedPeerRouteForCurrentIngress("a4-peer", fingerprint,
                            endpoint, oldSocket, oldVersion.pathGeneration,
                            2_000L, 122_000L));
            assertTrue(registry.getFreshPeerRoutes("a4-peer",
                    android.os.SystemClock.elapsedRealtime() + 1L).isEmpty());

            assertTrue("current replacement generation can still admit the peer",
                    service.admitVerifiedPeerRouteForCurrentIngress("a4-peer", fingerprint,
                            endpoint, replacementSocket, replacementVersion.pathGeneration,
                            2_001L, 122_001L));
            LanChatPathRegistry.RouteBinding binding =
                    service.resolveCurrentPeerRouteForDispatch("a4-peer", fingerprint,
                            android.os.SystemClock.elapsedRealtime() + 2L);
            assertNotNull(binding);
            assertSame(replacementSocket, binding.listener.socket);
            assertEquals(replacementVersion.pathGeneration, binding.route.listenerGeneration);
        } finally {
            oldSocket.close();
            replacementSocket.close();
        }
    }
}
