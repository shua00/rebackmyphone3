package com.example.devicefinder;

import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.InetAddress;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LanNetworkEventFilterTest {
    @Test
    public void repeatedCapabilitiesOnlyRefreshWhenWifiLanMembershipChanges() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = new Network(101L);
        NetworkCapabilities wifi = new NetworkCapabilities();
        wifi.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        NetworkCapabilities vpnOverWifi = new NetworkCapabilities();
        vpnOverWifi.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        vpnOverWifi.addTransportType(NetworkCapabilities.TRANSPORT_VPN);

        filter.onAvailable(network);
        assertFalse("onAvailable already requested a fresh Path Set", 
                filter.shouldRefreshForCapabilities(network, wifi));
        assertTrue("VPN transport removes this Network from the Wi-Fi LAN Path Set",
                filter.shouldRefreshForCapabilities(network, vpnOverWifi));
        assertFalse("repeated VPN capabilities must not enumerate again",
                filter.shouldRefreshForCapabilities(network, vpnOverWifi));
        assertTrue("VPN removal restores the Wi-Fi LAN path",
                filter.shouldRefreshForCapabilities(network, wifi));
        assertFalse("unchanged Wi-Fi membership must be suppressed",
                filter.shouldRefreshForCapabilities(network, wifi));
    }

    @Test
    public void linkPropertiesOnlyRefreshWhenInterfaceOrUsableIpv4PrefixChanges() throws Exception {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = new Network(102L);
        LinkProperties first = linkProperties("wlan0", "192.168.1.20", 24);
        LinkProperties same = linkProperties("wlan0", "192.168.1.20", 24);
        LinkProperties addressChanged = linkProperties("wlan0", "192.168.1.21", 24);
        LinkProperties interfaceChanged = linkProperties("ap0", "192.168.1.21", 24);

        assertTrue(filter.shouldRefreshForLinkProperties(network, first));
        assertFalse("identical relevant LinkProperties must be suppressed",
                filter.shouldRefreshForLinkProperties(network, same));
        assertTrue("IPv4 address changes must trigger a new Path Set",
                filter.shouldRefreshForLinkProperties(network, addressChanged));
        assertTrue("interface changes must trigger a new Path Set",
                filter.shouldRefreshForLinkProperties(network, interfaceChanged));
    }

    @Test
    public void lostNetworkDropsCachedStateAndNetworkTrackingIsBounded() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network network = new Network(103L);
        NetworkCapabilities wifi = new NetworkCapabilities();
        wifi.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        filter.onAvailable(network);
        assertFalse(filter.shouldRefreshForCapabilities(network, wifi));
        filter.onLost(network);
        assertTrue("a newly observed network must be reconsidered after loss",
                filter.shouldRefreshForCapabilities(network, wifi));

        for (int i = 0; i < 48; i++) filter.onAvailable(new Network(200L + i));
        assertTrue("callback bookkeeping must remain bounded",
                filter.trackedNetworkCountForTest() <= 32);
    }

    private static LinkProperties linkProperties(String iface, String address, int prefix)
            throws Exception {
        LinkProperties properties = new LinkProperties();
        properties.setInterfaceName(iface);
        properties.addLinkAddress(new LinkAddress(InetAddress.getByName(address), prefix));
        return properties;
    }
}
