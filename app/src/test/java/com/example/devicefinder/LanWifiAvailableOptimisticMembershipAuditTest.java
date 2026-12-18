package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanWifiAvailableOptimisticMembershipAuditTest {
    private static LanNetworkPath stablePath() throws Exception {
        return LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.1.42"), 24,
                (Inet4Address) InetAddress.getByName("192.168.1.255"));
    }

    @Test public void optimisticAvailableThenVpnCorrectionMayRequestOneExtraRefreshButDoesNotChurnPath()
            throws Exception {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network callbackNetwork = ShadowNetwork.newInstance(2401);

        LanPathLifecycle lifecycle = new LanPathLifecycle("u25-stable-path-epoch");
        LanNetworkPath stable = stablePath();
        LanPathLifecycle.Snapshot initial = lifecycle.reconcileCompletePlan(
                Collections.singletonList(stable)).current;
        LanPathVersion version = initial.versionFor(stable.identity());
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease lease = runtime.register(
                    stable.snapshotFingerprint(), socket, version, owner);
            assertTrue(runtime.isCurrent(lease));

            int refreshRequests = 0;
            if (filter.onAvailable(callbackNetwork)) {
                refreshRequests++;
                lifecycle.reconcileCompletePlan(Collections.singletonList(stable));
            }

            NetworkCapabilities wifiVpnOverlay = new NetworkCapabilities();
            wifiVpnOverlay.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
            wifiVpnOverlay.addTransportType(NetworkCapabilities.TRANSPORT_VPN);
            assertFalse("Wi-Fi transport carried by a VPN overlay is not a LAN Wi-Fi path",
                    LanNetworkPath.isWifiLanNetwork(wifiVpnOverlay));
            if (filter.shouldRefreshForCapabilities(callbackNetwork, wifiVpnOverlay)) {
                refreshRequests++;
                lifecycle.reconcileCompletePlan(Collections.singletonList(stable));
            }

            assertEquals("optimistic onAvailable plus one corrective VPN classification",
                    2, refreshRequests);
            assertFalse("VPN LinkProperties cannot request another LAN path refresh",
                    filter.shouldRefreshForLinkProperties(callbackNetwork, new LinkProperties()));
            assertFalse("repeated VPN capabilities must not request another refresh",
                    filter.shouldRefreshForCapabilities(callbackNetwork, wifiVpnOverlay));

            assertSame("same complete Path Set must reuse the exact immutable Snapshot",
                    initial, lifecycle.currentSnapshot());
            assertEquals("PathGeneration must remain stable across the redundant reconcile",
                    version, lifecycle.versionFor(stable.identity()));
            assertSame("existing listener Lease must not be replaced by a no-op reconcile",
                    lease, runtime.get(stable.snapshotFingerprint()));
            assertTrue("unaffected current listener remains usable",
                    runtime.isCurrent(lease));
            assertEquals(1L, version.pathGeneration);
        } finally {
            owner.revoke();
            socket.close();
        }
    }

    @Test public void normalWifiCapabilitiesDoNotCauseCorrectionAfterAvailable()
            throws Exception {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = ShadowNetwork.newInstance(2402);
        assertTrue(filter.onAvailable(network));

        NetworkCapabilities wifiOnly = new NetworkCapabilities();
        wifiOnly.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        assertTrue(LanNetworkPath.isWifiLanNetwork(wifiOnly));
        assertFalse("onAvailable already records Wi-Fi membership",
                filter.shouldRefreshForCapabilities(network, wifiOnly));
        assertFalse(filter.shouldRefreshForCapabilities(network, wifiOnly));
        assertTrue(filter.onLost(network));
        assertFalse(filter.onLost(network));
    }
}
