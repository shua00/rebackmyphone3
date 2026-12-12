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
    public void routeOnlyAndAddressChangesAreDetectedButExactLinkPropertiesAreDeduplicated()
            throws Exception {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = ShadowNetwork.newInstance(401);

        android.net.LinkProperties first = linkProperties(
                "wlan0", "192.168.40.10", "192.168.40.1", "2001:db8:40::10");
        android.net.LinkProperties same = linkProperties(
                "wlan0", "192.168.40.10", "192.168.40.1", "2001:db8:40::10");
        android.net.LinkProperties gatewayChanged = linkProperties(
                "wlan0", "192.168.40.10", "192.168.40.254", "2001:db8:40::10");
        android.net.LinkProperties addressChanged = linkProperties(
                "wlan0", "192.168.40.11", "192.168.40.254", "2001:db8:40::10");
        android.net.LinkProperties ipv6Changed = linkProperties(
                "wlan0", "192.168.40.11", "192.168.40.254", "2001:db8:40::11");

        assertTrue(filter.shouldRefreshForLinkProperties(network, first));
        assertFalse("same interface, all addresses and routes must be deduplicated",
                filter.shouldRefreshForLinkProperties(network, same));
        assertTrue("gateway/default-route change must be visible even when IPv4 is unchanged",
                filter.shouldRefreshForLinkProperties(network, gatewayChanged));
        assertTrue("IPv4 address change must be visible",
                filter.shouldRefreshForLinkProperties(network, addressChanged));
        assertTrue("LinkProperties address set must not silently ignore IPv6 changes",
                filter.shouldRefreshForLinkProperties(network, ipv6Changed));
        assertFalse("identical final snapshot remains idempotent",
                filter.shouldRefreshForLinkProperties(network, ipv6Changed));
    }

    private static android.net.LinkProperties linkProperties(
            String iface, String ipv4, String gateway, String ipv6) throws Exception {
        android.net.LinkProperties properties = new android.net.LinkProperties();
        properties.setInterfaceName(iface);
        properties.addLinkAddress(new android.net.LinkAddress(
                java.net.InetAddress.getByName(ipv4), 24));
        properties.addLinkAddress(new android.net.LinkAddress(
                java.net.InetAddress.getByName(ipv6), 64));
        properties.addRoute(new android.net.RouteInfo(
                new android.net.IpPrefix("0.0.0.0/0"),
                java.net.InetAddress.getByName(gateway), iface));
        properties.addRoute(new android.net.RouteInfo(
                new android.net.IpPrefix("192.168.40.0/24"), null, iface));
        return properties;
    }

    @Test
    public void repeatedAvailableDoesNotEraseKnownLinkSnapshotOrRequestAnotherRefresh() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = ShadowNetwork.newInstance(1050);
        assertTrue("first available event requires one path refresh", filter.onAvailable(network));
        assertTrue(filter.shouldRefreshForLinkSnapshot(network, "wlan0|192.168.50.10/24"));
        assertFalse("duplicate available event is idempotent", filter.onAvailable(network));
        assertFalse("duplicate available must preserve the previous LinkProperties baseline",
                filter.shouldRefreshForLinkSnapshot(network, "wlan0|192.168.50.10/24"));
        assertTrue("a real LinkProperties change remains visible",
                filter.shouldRefreshForLinkSnapshot(network, "wlan0|192.168.50.11/24"));
        assertTrue("the first loss retires this observed Network", filter.onLost(network));
        assertFalse("a duplicate loss must not request another reconciliation", filter.onLost(network));
        assertTrue("a reappearing Network requires a fresh reconciliation",
                filter.onAvailable(network));
    }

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


    @Test
    public void callbackOrderKeepsNewLanPathAndSuppressesUnchangedEvents() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network oldSta = ShadowNetwork.newInstance(105);
        Network newSta = ShadowNetwork.newInstance(106);

        // onAvailable is authoritative and can precede complete capabilities/LinkProperties.
        filter.onAvailable(oldSta);
        assertFalse("the initial Wi-Fi membership is already known",
                filter.shouldRefreshForWifiLanMembership(oldSta, true));
        assertTrue("the first usable link snapshot must be considered",
                filter.shouldRefreshForLinkSnapshot(oldSta, "wlan0|192.168.1.20/24"));
        assertFalse("duplicate LinkProperties must not request another enumeration",
                filter.shouldRefreshForLinkSnapshot(oldSta, "wlan0|192.168.1.20/24"));

        // A later VPN classification wins; its changing tunnel address is irrelevant to LAN.
        assertTrue("capability classification must remove the VPN overlay",
                filter.shouldRefreshForWifiLanMembership(oldSta, false));
        assertFalse("VPN LinkProperties cannot cause another Path Set refresh",
                filter.shouldRefreshForLinkSnapshot(oldSta, "tun0|10.8.0.2/24"));
        assertFalse("repeated VPN LinkProperties stay suppressed",
                filter.shouldRefreshForLinkSnapshot(oldSta, "tun0|10.8.0.3/24"));

        // New STA becomes available before the old STA reports loss: overlap must be safe.
        filter.onAvailable(newSta);
        assertFalse("available already records the new Wi-Fi membership",
                filter.shouldRefreshForWifiLanMembership(newSta, true));
        assertTrue("the new STA snapshot is admitted",
                filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.8.20/24"));
        assertFalse("an unchanged new STA snapshot is suppressed",
                filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.8.20/24"));

        filter.onLost(oldSta);
        assertTrue("the replacement STA remains tracked after old STA loss",
                filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.8.21/24"));
    }

    @Test
    public void stableNetworkEventBurstDoesNotRequestRepeatedPathSetRefreshes() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network sta = ShadowNetwork.newInstance(301);
        filter.onAvailable(sta);

        int refreshDecisions = 0;
        if (filter.shouldRefreshForWifiLanMembership(sta, true)) refreshDecisions++;
        if (filter.shouldRefreshForLinkSnapshot(sta, "wlan0|192.168.30.10/24")) refreshDecisions++;

        // Model a long stable epoch with repeated framework capability and link callbacks.
        for (int i = 0; i < 10000; i++) {
            if (filter.shouldRefreshForWifiLanMembership(sta, true)) refreshDecisions++;
            if (filter.shouldRefreshForLinkSnapshot(sta, "wlan0|192.168.30.10/24")) refreshDecisions++;
        }

        assertEquals("a stable epoch must enumerate only for its first usable link snapshot",
                1, refreshDecisions);
        assertEquals("stable callback bookkeeping must stay bounded",
                1, filter.trackedNetworkCountForTest());
    }

    @Test
    public void rapidStaOverlapAndLateLossPreserveReplacementAndOnlyAdmitRealChanges() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network oldSta = ShadowNetwork.newInstance(302);
        Network newSta = ShadowNetwork.newInstance(303);
        filter.onAvailable(oldSta);
        assertTrue(filter.shouldRefreshForLinkSnapshot(oldSta, "wlan0|192.168.31.10/24"));

        filter.onAvailable(newSta);
        assertTrue(filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.32.10/24"));
        assertFalse("repeated replacement callbacks must not churn the path set",
                filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.32.10/24"));

        // The old Network's delayed loss must not erase the replacement's cache.
        filter.onLost(oldSta);
        assertFalse("late old-STA loss cannot make the new STA look uninitialized",
                filter.shouldRefreshForWifiLanMembership(newSta, true));
        assertFalse("the replacement's unchanged link snapshot remains suppressed",
                filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.32.10/24"));
        assertTrue("a real replacement address change must be admitted",
                filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.32.11/24"));
        assertEquals(1, filter.trackedNetworkCountForTest());
    }

}
