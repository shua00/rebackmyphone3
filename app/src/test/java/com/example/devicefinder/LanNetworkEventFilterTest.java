package com.example.devicefinder;

import android.net.Network;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import org.robolectric.shadows.ShadowNetwork;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LanNetworkEventFilterTest {
    @Test
    public void repeatedCapabilitiesOnlyRefreshWhenWifiLanMembershipChanges() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = ShadowNetwork.newInstance(101);
        filter.onAvailable(network);
        assertFalse("onAvailable already requested a fresh Path Set",
                filter.shouldRefreshForWifiLanMembership(network, true));
        assertTrue("VPN transport removes this Network from the Wi-Fi LAN Path Set",
                filter.shouldRefreshForWifiLanMembership(network, false));
        assertFalse("repeated VPN capabilities must not enumerate again",
                filter.shouldRefreshForWifiLanMembership(network, false));
        assertTrue("VPN removal restores the Wi-Fi LAN path",
                filter.shouldRefreshForWifiLanMembership(network, true));
        assertFalse("unchanged Wi-Fi membership must be suppressed",
                filter.shouldRefreshForWifiLanMembership(network, true));
    }

    @Test
    public void linkPropertiesOnlyRefreshWhenInterfaceOrUsableIpv4PrefixChanges() throws Exception {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = ShadowNetwork.newInstance(102);
        String first = "wlan0|192.168.1.20/24";
        String same = "wlan0|192.168.1.20/24";
        String addressChanged = "wlan0|192.168.1.21/24";
        String interfaceChanged = "ap0|192.168.1.21/24";

        assertTrue(filter.shouldRefreshForLinkSnapshot(network, first));
        assertFalse("identical relevant LinkProperties must be suppressed",
                filter.shouldRefreshForLinkSnapshot(network, same));
        assertTrue("IPv4 address changes must trigger a new Path Set",
                filter.shouldRefreshForLinkSnapshot(network, addressChanged));
        assertTrue("interface changes must trigger a new Path Set",
                filter.shouldRefreshForLinkSnapshot(network, interfaceChanged));
    }

    @Test
    public void vpnLinkPropertyChangesAreIgnoredUntilWifiLanMembershipReturns() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = ShadowNetwork.newInstance(104);
        filter.onAvailable(network);
        assertTrue("VPN capability transition must trigger one reconciliation",
                filter.shouldRefreshForWifiLanMembership(network, false));
        assertFalse("VPN LinkProperties changes cannot affect the LAN Path Set",
                filter.shouldRefreshForLinkSnapshot(network, "tun0|10.8.0.2/24"));
        assertFalse("repeated VPN LinkProperties changes remain suppressed",
                filter.shouldRefreshForLinkSnapshot(network, "tun0|10.8.0.3/24"));
        assertTrue("restoring Wi-Fi LAN membership must trigger reconciliation",
                filter.shouldRefreshForWifiLanMembership(network, true));
        assertTrue("the restored LAN snapshot must be considered afresh",
                filter.shouldRefreshForLinkSnapshot(network, "wlan0|192.168.1.20/24"));
    }

    @Test
    public void lostNetworkDropsCachedStateAndNetworkTrackingIsBounded() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = ShadowNetwork.newInstance(103);
        filter.onAvailable(network);
        assertFalse(filter.shouldRefreshForWifiLanMembership(network, true));
        filter.onLost(network);
        assertTrue("a newly observed network must be reconsidered after loss",
                filter.shouldRefreshForWifiLanMembership(network, true));

        for (int i = 0; i < 48; i++) filter.onAvailable(ShadowNetwork.newInstance(200 + i));
        assertTrue("callback bookkeeping must remain bounded",
                filter.trackedNetworkCountForTest() <= 32);
    }

}
