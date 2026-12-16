package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.shadows.ShadowNetworkCapabilities;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanNetworkSnapshotBuilderTest {
    private static final class CountingReader implements TrackingService.LanNetworkSnapshotReader {
        final Network[] networks;
        final Map<Network, NetworkCapabilities> capabilities = new IdentityHashMap<>();
        final Map<Network, LinkProperties> links = new IdentityHashMap<>();
        final Map<Network, Integer> capabilityReads = new IdentityHashMap<>();
        final Map<Network, Integer> linkReads = new IdentityHashMap<>();
        Network active;
        int allNetworksReads;
        int activeReads;

        CountingReader(Network... networks) { this.networks = networks; }

        @Override public Network[] getAllNetworks() {
            allNetworksReads++;
            return networks;
        }

        @Override public NetworkCapabilities getNetworkCapabilities(Network network) {
            increment(capabilityReads, network);
            return capabilities.get(network);
        }

        @Override public LinkProperties getLinkProperties(Network network) {
            increment(linkReads, network);
            return links.get(network);
        }

        @Override public Network getActiveNetwork() {
            activeReads++;
            return active;
        }

        private static void increment(Map<Network, Integer> counts, Network network) {
            counts.put(network, counts.containsKey(network) ? counts.get(network) + 1 : 1);
        }

        int capabilityReads(Network network) {
            Integer count = capabilityReads.get(network);
            return count == null ? 0 : count;
        }

        int linkReads(Network network) {
            Integer count = linkReads.get(network);
            return count == null ? 0 : count;
        }

        CountingReader capabilities(Network network, int... transports) {
            NetworkCapabilities value = ShadowNetworkCapabilities.newInstance();
            for (int transport : transports) ReflectionHelpers.callInstanceMethod(value, "addTransportType",
                    ReflectionHelpers.ClassParameter.from(int.class, transport));
            capabilities.put(network, value);
            return this;
        }

        CountingReader links(Network network, String iface, String address) throws Exception {
            LinkProperties value = new LinkProperties();
            value.setInterfaceName(iface);
            LinkAddress linkAddress = ReflectionHelpers.callConstructor(LinkAddress.class,
                    ReflectionHelpers.ClassParameter.from(InetAddress.class, InetAddress.getByName(address)),
                    ReflectionHelpers.ClassParameter.from(int.class, 24));
            ReflectionHelpers.callInstanceMethod(value, "addLinkAddress",
                    ReflectionHelpers.ClassParameter.from(LinkAddress.class, linkAddress));
            links.put(network, value);
            return this;
        }
    }

    private static Network network(int id) { return ShadowNetwork.newInstance(id); }

    private static LanNetworkPath candidate(String iface, String address) throws Exception {
        Inet4Address local = (Inet4Address) InetAddress.getByName(address);
        byte[] raw = local.getAddress();
        raw[3] = (byte) 255;
        return LanNetworkPath.localInterfaceCandidate(iface, local, 24,
                (Inet4Address) InetAddress.getByAddress(raw));
    }

    @Test public void oneEnumerationReadsEachRelevantNetworkObjectExactlyOnceAndKeepsStaPlusAp() throws Exception {
        Network sta = network(101);
        Network cellular = network(102);
        Network vpn = network(103);
        Network ethernet = network(104);
        CountingReader reader = new CountingReader(sta, cellular, vpn, ethernet)
                .capabilities(sta, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(cellular, NetworkCapabilities.TRANSPORT_CELLULAR)
                .capabilities(vpn, NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_VPN)
                .capabilities(ethernet, NetworkCapabilities.TRANSPORT_ETHERNET)
                .links(sta, "wlan0", "192.168.10.2")
                .links(cellular, "rmnet_data0", "10.0.0.2")
                .links(vpn, "tun0", "10.8.0.2");
        reader.active = sta;

        List<LanNetworkPath> candidates = Arrays.asList(
                candidate("ap0", "192.168.43.1"),
                candidate("rmnet_data0", "10.0.0.3"),
                candidate("tun0", "10.8.0.3"));
        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(reader, candidates);

        assertEquals(1, reader.allNetworksReads);
        for (Network item : reader.networks) assertEquals(1, reader.capabilityReads(item));
        assertEquals(1, reader.linkReads(sta));
        assertEquals(1, reader.linkReads(cellular));
        assertEquals(1, reader.linkReads(vpn));
        assertEquals("non-Wi-Fi/non-cellular/non-VPN networks need no LinkProperties read",
                0, reader.linkReads(ethernet));
        assertEquals(1, reader.activeReads);
        assertEquals(sta, paths.primaryWifiNetwork());
        assertTrue(paths.primaryWifiRouteFingerprint().contains("wlan0"));
        assertEquals("only the STA Network and unrepresented AP candidate survive filtering",
                2, paths.size());
        assertTrue(paths.paths().stream().anyMatch(p -> "ap0".equals(p.interfaceName)));
        assertFalse(paths.paths().stream().anyMatch(p -> "rmnet_data0".equals(p.interfaceName)));
        assertFalse(paths.paths().stream().anyMatch(p -> "tun0".equals(p.interfaceName)));
    }

    @Test public void activeWifiWinsAmongMultipleStaCandidatesWithoutExtraReads() throws Exception {
        Network first = network(111);
        Network active = network(112);
        CountingReader reader = new CountingReader(first, active)
                .capabilities(first, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(active, NetworkCapabilities.TRANSPORT_WIFI)
                .links(first, "wlan_aux", "192.168.11.2")
                .links(active, "wlan0", "192.168.12.2");
        reader.active = active;

        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(reader,
                Collections.<LanNetworkPath>emptyList());

        assertEquals(active, paths.primaryWifiNetwork());
        assertTrue(paths.primaryWifiRouteFingerprint().contains("wlan0"));
        assertEquals(1, reader.allNetworksReads);
        assertEquals(1, reader.capabilityReads(first));
        assertEquals(1, reader.capabilityReads(active));
        assertEquals(1, reader.linkReads(first));
        assertEquals(1, reader.linkReads(active));
        assertEquals(1, reader.activeReads);
    }

    @Test public void uniqueWifiFallbackWorksWhenActiveNetworkIsCellular() throws Exception {
        Network wifi = network(121);
        Network cellular = network(122);
        CountingReader reader = new CountingReader(wifi, cellular)
                .capabilities(wifi, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(cellular, NetworkCapabilities.TRANSPORT_CELLULAR)
                .links(wifi, "wlan0", "192.168.20.2")
                .links(cellular, "rmnet_data1", "10.1.0.2");
        reader.active = cellular;

        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(reader,
                Collections.<LanNetworkPath>emptyList());

        assertEquals(wifi, paths.primaryWifiNetwork());
        assertEquals(1, reader.allNetworksReads);
        assertEquals(1, reader.linkReads(wifi));
        assertEquals(1, reader.linkReads(cellular));
    }


    @Test public void mobileDefaultAndVpnOverlayRetainUnderlyingWifiAndIndependentApPath()
            throws Exception {
        Network wifi = network(125);
        Network mobile = network(126);
        Network vpn = network(127);
        CountingReader reader = new CountingReader(wifi, mobile, vpn)
                .capabilities(wifi, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(mobile, NetworkCapabilities.TRANSPORT_CELLULAR)
                .capabilities(vpn, NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_VPN)
                .links(wifi, "wlan0", "192.168.25.2")
                .links(mobile, "rmnet_data0", "10.25.0.2")
                .links(vpn, "tun0", "10.8.25.2");
        // The Internet default is mobile/VPN, but the independently represented Wi-Fi
        // Network and unrepresented hotspot AP remain valid LAN paths.
        reader.active = mobile;
        LanNetworkPath ap = candidate("ap0", "192.168.43.1");
        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(
                reader, Collections.singletonList(ap));

        assertEquals(wifi, paths.primaryWifiNetwork());
        assertEquals("Wi-Fi LAN route remains the selected chat primary", 2, paths.size());
        assertTrue(paths.paths().stream().anyMatch(p -> p.kind == LanNetworkPath.Kind.ANDROID_NETWORK
                && wifi.equals(p.network)));
        assertTrue(paths.paths().stream().anyMatch(p -> "ap0".equals(p.interfaceName)));
        assertFalse(paths.paths().stream().anyMatch(p -> "rmnet_data0".equals(p.interfaceName)));
        assertFalse(paths.paths().stream().anyMatch(p -> "tun0".equals(p.interfaceName)));
        assertTrue(paths.primaryWifiRouteFingerprint().contains("wlan0"));
    }

    @Test public void multipleNonDefaultWifiNetworksRetainFullPathInventoryWithoutGuessingPrimary()
            throws Exception {
        Network first = network(131);
        Network second = network(132);
        Network cellular = network(133);
        CountingReader reader = new CountingReader(first, second, cellular)
                .capabilities(first, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(second, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(cellular, NetworkCapabilities.TRANSPORT_CELLULAR)
                .links(first, "wlan0", "192.168.30.2")
                .links(second, "wlan1", "192.168.31.2")
                .links(cellular, "rmnet_data2", "10.2.0.2");
        reader.active = cellular;

        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(reader,
                Collections.<LanNetworkPath>emptyList());

        assertNull("do not guess which Wi-Fi Network is the legacy default route",
                paths.primaryWifiNetwork());
        assertEquals("UNAVAILABLE", paths.primaryWifiRouteFingerprint());
        assertEquals("both independently valid Wi-Fi paths remain observable", 2, paths.size());
        assertTrue(paths.paths().stream().anyMatch(p -> first.equals(p.network)
                && "wlan0".equals(p.interfaceName)));
        assertTrue(paths.paths().stream().anyMatch(p -> second.equals(p.network)
                && "wlan1".equals(p.interfaceName)));

        // No selected egress primary is needed to build a deterministic ingress plan.
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(paths, null);
        assertEquals(2, plan.listenerCount());
        assertNotNull(plan.primary());
        assertEquals(1, plan.secondary().size());

        // Network enumeration order must not change the selected ingress role or snapshot.
        CountingReader reversed = new CountingReader(second, first, cellular)
                .capabilities(first, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(second, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(cellular, NetworkCapabilities.TRANSPORT_CELLULAR)
                .links(first, "wlan0", "192.168.30.2")
                .links(second, "wlan1", "192.168.31.2")
                .links(cellular, "rmnet_data2", "10.2.0.2");
        reversed.active = cellular;
        LanTransferPathSet reversedPaths = TrackingService.buildLanTransferPathSet(
                reversed, Collections.<LanNetworkPath>emptyList());
        LanChatListenerPathPlan reversedPlan = LanChatListenerPathPlan.from(reversedPaths, null);
        assertEquals(paths.snapshotFingerprint(), reversedPaths.snapshotFingerprint());
        assertEquals(plan.primary().identity(), reversedPlan.primary().identity());

        assertEquals(1, reader.allNetworksReads);
        for (Network item : reader.networks) assertEquals(1, reader.capabilityReads(item));
        assertEquals(1, reader.linkReads(first));
        assertEquals(1, reader.linkReads(second));
        assertEquals(1, reader.linkReads(cellular));
    }

    @Test public void incompleteWifiLinkPropertiesRejectsWholeSnapshotWithoutPublishingPartialPaths() throws Exception {
        Network good = network(141);
        Network incomplete = network(142);
        CountingReader reader = new CountingReader(good, incomplete)
                .capabilities(good, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(incomplete, NetworkCapabilities.TRANSPORT_WIFI)
                .links(good, "wlan0", "192.168.40.2");
        // Deliberately omit LinkProperties for the second Wi-Fi Network.
        try {
            TrackingService.buildLanTransferPathSet(reader,
                    Collections.<LanNetworkPath>emptyList());
            fail("incomplete Wi-Fi snapshot must not publish the first Network alone");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("Incomplete Network path snapshot"));
        }
        assertEquals(1, reader.allNetworksReads);
        assertEquals(1, reader.capabilityReads(good));
        assertEquals(1, reader.capabilityReads(incomplete));
        assertEquals(1, reader.linkReads(good));
        assertEquals(1, reader.linkReads(incomplete));
        assertEquals(0, reader.activeReads);
    }

    @Test public void wifiWithoutUsableLanIpv4DoesNotPublishAnInvalidPath() throws Exception {
        Network wifi = network(148);
        CountingReader reader = new CountingReader(wifi)
                .capabilities(wifi, NetworkCapabilities.TRANSPORT_WIFI)
                .links(wifi, "wlan0", "169.254.10.2");
        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(reader,
                Collections.<LanNetworkPath>emptyList());

        assertEquals("a metadata-complete but non-LAN Wi-Fi Network is not a partial snapshot",
                0, paths.size());
        assertEquals("NO_WIFI", paths.primaryWifiRouteFingerprint());
        assertEquals(1, reader.allNetworksReads);
        assertEquals(1, reader.capabilityReads(wifi));
        assertEquals(1, reader.linkReads(wifi));
        assertEquals(1, reader.activeReads);
    }

    @Test public void wifiWithoutUsableLanIpv4DoesNotBlockIndependentApCandidate() throws Exception {
        Network wifi = network(149);
        CountingReader reader = new CountingReader(wifi)
                .capabilities(wifi, NetworkCapabilities.TRANSPORT_WIFI)
                .links(wifi, "wlan0", "169.254.10.2");
        LanNetworkPath ap = candidate("wlan1", "192.168.102.1");

        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(reader,
                Collections.singletonList(ap));

        assertEquals("the independent AP candidate must survive an unusable STA Network",
                1, paths.size());
        assertEquals("wlan1", paths.paths().get(0).interfaceName);
        assertEquals("192.168.102.1", paths.paths().get(0).localAddress.getHostAddress());
        assertNull(paths.primaryWifiNetwork());
        assertEquals("NO_WIFI", paths.primaryWifiRouteFingerprint());
        assertEquals(1, reader.allNetworksReads);
        assertEquals(1, reader.linkReads(wifi));
    }

    @Test public void incompleteCapabilitiesAndCellularVpnLinkPropertiesAlsoFailClosed() throws Exception {
        Network unknown = network(151);
        CountingReader missingCapabilities = new CountingReader(unknown);
        try {
            TrackingService.buildLanTransferPathSet(missingCapabilities,
                    Collections.<LanNetworkPath>emptyList());
            fail("null capabilities must be treated as incomplete");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("Incomplete Network path snapshot"));
        }
        assertEquals(1, missingCapabilities.allNetworksReads);
        assertEquals(1, missingCapabilities.capabilityReads(unknown));
        assertEquals(0, missingCapabilities.linkReads(unknown));

        Network wifi = network(152);
        Network vpn = network(153);
        CountingReader missingVpnLinks = new CountingReader(wifi, vpn)
                .capabilities(wifi, NetworkCapabilities.TRANSPORT_WIFI)
                .capabilities(vpn, NetworkCapabilities.TRANSPORT_VPN)
                .links(wifi, "wlan0", "192.168.50.2");
        try {
            TrackingService.buildLanTransferPathSet(missingVpnLinks,
                    Collections.<LanNetworkPath>emptyList());
            fail("missing VPN interface metadata must not admit unsafe candidates");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("Incomplete Network path snapshot"));
        }
        assertEquals(1, missingVpnLinks.allNetworksReads);
        assertEquals(1, missingVpnLinks.capabilityReads(wifi));
        assertEquals(1, missingVpnLinks.capabilityReads(vpn));
        assertEquals(1, missingVpnLinks.linkReads(wifi));
        assertEquals(1, missingVpnLinks.linkReads(vpn));
    }

    @Test public void sameIpv4InterfaceCandidateBridgesWifiNetworkCallbackHandoff() throws Exception {
        LanNetworkPath observedInterface = candidate("wlan0", "192.168.1.42");
        Network oldWifi = network(161);
        CountingReader beforeHandoff = new CountingReader(oldWifi)
                .capabilities(oldWifi, NetworkCapabilities.TRANSPORT_WIFI)
                .links(oldWifi, "wlan0", "192.168.1.42");
        beforeHandoff.active = oldWifi;
        LanTransferPathSet before = TrackingService.buildLanTransferPathSet(
                beforeHandoff, Collections.singletonList(observedInterface));
        assertEquals(oldWifi, before.primaryWifiNetwork());
        assertEquals(LanNetworkPath.Kind.ANDROID_NETWORK, before.paths().get(0).kind);

        // Android has reported the old Network lost, but the full local-interface snapshot
        // still exposes the same IPv4 interface while the replacement Network is not yet listed.
        CountingReader handoff = new CountingReader();
        LanTransferPathSet duringHandoff = TrackingService.buildLanTransferPathSet(
                handoff, Collections.singletonList(observedInterface));
        assertNull(duringHandoff.primaryWifiNetwork());
        assertEquals("the complete snapshot must retain the still-present IPv4 interface candidate",
                1, duringHandoff.size());
        assertEquals(LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE,
                duringHandoff.paths().get(0).kind);
        assertEquals("192.168.1.42", duringHandoff.paths().get(0).localAddress.getHostAddress());

        Network replacementWifi = network(162);
        CountingReader afterHandoff = new CountingReader(replacementWifi)
                .capabilities(replacementWifi, NetworkCapabilities.TRANSPORT_WIFI)
                .links(replacementWifi, "wlan0", "192.168.1.42");
        afterHandoff.active = replacementWifi;
        LanTransferPathSet after = TrackingService.buildLanTransferPathSet(
                afterHandoff, Collections.singletonList(observedInterface));
        assertEquals(replacementWifi, after.primaryWifiNetwork());
        assertEquals(LanNetworkPath.Kind.ANDROID_NETWORK, after.paths().get(0).kind);
        assertEquals("192.168.1.42", after.paths().get(0).localAddress.getHostAddress());
    }

    @Test public void noAndroidNetworkAndNoLocalIpv4CandidateProducesACompleteEmptyPathSet()
            throws Exception {
        CountingReader reader = new CountingReader();
        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(
                reader, Collections.<LanNetworkPath>emptyList());
        assertNull(paths.primaryWifiNetwork());
        assertEquals("NO_WIFI", paths.primaryWifiRouteFingerprint());
        assertEquals(0, paths.size());
    }

    @Test public void noAndroidNetworksStillAllowsSingleUnrepresentedApCandidate() throws Exception {
        CountingReader reader = new CountingReader();
        LanTransferPathSet paths = TrackingService.buildLanTransferPathSet(reader,
                Collections.singletonList(candidate("vendor_ap", "192.168.43.1")));

        assertEquals(1, reader.allNetworksReads);
        assertEquals(1, reader.activeReads);
        assertNull(paths.primaryWifiNetwork());
        assertEquals("NO_WIFI", paths.primaryWifiRouteFingerprint());
        assertEquals(1, paths.size());
        assertEquals("vendor_ap", paths.paths().get(0).interfaceName);
    }
}
