package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanPathReconcileSnapshotTest {
    private static final class FakeReader implements LanPathReconcileSnapshot.NetworkReader {
        final Network[] firstNetworks;
        final Network[] laterNetworks;
        final Network active;
        final Map<Network, NetworkCapabilities> capabilities = new HashMap<>();
        final Map<Network, LinkProperties> links = new HashMap<>();
        final List<LanNetworkPath> localCandidates;
        int sdk = 34;
        int allNetworksCalls;
        int activeCalls;
        int capabilitiesCalls;
        int linkPropertiesCalls;
        int localCandidatesCalls;

        FakeReader(Network[] firstNetworks, Network[] laterNetworks, Network active,
                List<LanNetworkPath> localCandidates) {
            this.firstNetworks = firstNetworks;
            this.laterNetworks = laterNetworks;
            this.active = active;
            this.localCandidates = localCandidates;
        }

        @Override public int sdkInt() { return sdk; }
        @Override public Network[] allNetworks() {
            allNetworksCalls++;
            return allNetworksCalls == 1 ? firstNetworks : laterNetworks;
        }
        @Override public Network activeNetwork() {
            activeCalls++;
            return active;
        }
        @Override public NetworkCapabilities capabilities(Network network) {
            capabilitiesCalls++;
            return capabilities.get(network);
        }
        @Override public LinkProperties linkProperties(Network network) {
            linkPropertiesCalls++;
            return links.get(network);
        }
        @Override public List<LanNetworkPath> localInterfaceCandidates() {
            localCandidatesCalls++;
            return localCandidates;
        }
    }

    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static NetworkCapabilities caps(int transport) {
        NetworkCapabilities result = new NetworkCapabilities();
        ReflectionHelpers.callInstanceMethod(result, "addTransportType",
                ReflectionHelpers.ClassParameter.from(int.class, transport));
        return result;
    }

    private static LinkProperties links(String iface, String address) throws Exception {
        LinkProperties result = new LinkProperties();
        result.setInterfaceName(iface);
        if (address != null) {
            LinkAddress linkAddress = ReflectionHelpers.callConstructor(LinkAddress.class,
                    ReflectionHelpers.ClassParameter.from(InetAddress.class, ip(address)),
                    ReflectionHelpers.ClassParameter.from(int.class, 24));
            ReflectionHelpers.callInstanceMethod(result, "addLinkAddress",
                    ReflectionHelpers.ClassParameter.from(LinkAddress.class, linkAddress));
        }
        return result;
    }

    private static LanNetworkPath candidate(String iface, String address, String broadcast)
            throws Exception {
        return LanNetworkPath.localInterfaceCandidate(iface, ip(address), 24, ip(broadcast));
    }

    @Test public void oneCaptureFeedsIndependentChatAndTransferViewsWithoutReenumeration()
            throws Exception {
        Network wifi = ShadowNetwork.newInstance(3101);
        Network cellular = ShadowNetwork.newInstance(3102);
        Network changedAfterFirstRead = ShadowNetwork.newInstance(3199);
        FakeReader reader = new FakeReader(new Network[] { wifi, cellular },
                new Network[] { changedAfterFirstRead }, wifi,
                Arrays.asList(candidate("ap0", "192.168.43.1", "192.168.43.255"),
                        candidate("rmnet0", "10.0.0.2", "10.0.0.255")));
        reader.capabilities.put(wifi, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.capabilities.put(cellular, caps(NetworkCapabilities.TRANSPORT_CELLULAR));
        reader.links.put(wifi, links("wlan0", "192.168.10.2"));
        reader.links.put(cellular, links("rmnet0", null));

        LanPathReconcileSnapshot snapshot = LanPathReconcileSnapshot.capture(reader);

        assertEquals(1, reader.allNetworksCalls);
        assertEquals(1, reader.activeCalls);
        assertEquals(2, reader.capabilitiesCalls);
        assertEquals(2, reader.linkPropertiesCalls);
        assertEquals(1, reader.localCandidatesCalls);
        assertTrue(snapshot.pathSet().containsIdentity(
                LanNetworkPath.fromAndroidNetwork(wifi, "wlan0", ip("192.168.10.2"), 24,
                        ip("192.168.10.255")).identity()));
        assertTrue(snapshot.pathSet().containsIdentity(
                candidate("ap0", "192.168.43.1", "192.168.43.255").identity()));
        assertFalse(snapshot.pathSet().containsIdentity(
                candidate("rmnet0", "10.0.0.2", "10.0.0.255").identity()));
        assertFalse(snapshot.pathSet().containsIdentity(
                LanNetworkPath.fromAndroidNetwork(changedAfterFirstRead, "wlan9",
                        ip("192.168.99.2"), 24, ip("192.168.99.255")).identity()));
        assertSame(wifi, snapshot.preferredWifiNetwork());
        assertTrue(snapshot.wifiFingerprint().contains(wifi.toString()));
        assertTrue(snapshot.wifiFingerprint().contains("wlan0"));

        LanChatListenerPathPlan chat = LanChatListenerPathPlan.from(
                snapshot.pathSet(), snapshot.preferredWifiNetwork());
        LanTransferPathSet transfer = LanTransferPathSet.from(snapshot.pathSet());
        assertEquals(snapshot.pathSet().snapshotFingerprint(), transfer.snapshotFingerprint());
        assertEquals(snapshot.pathSet().paths(), chat.allPaths());
        assertSame(snapshot.pathSet().paths(), transfer.paths());
        for (LanNetworkPath path : chat.allPaths()) {
            boolean shared = false;
            for (LanNetworkPath transferPath : transfer.paths()) shared |= path == transferPath;
            assertTrue("Chat and Transfer must consume the same immutable path objects", shared);
        }
    }

    @Test public void api21SingleWifiUsesUniqueObservedNetworkWithoutCallingActiveNetwork()
            throws Exception {
        Network wifi = ShadowNetwork.newInstance(3501);
        FakeReader reader = new FakeReader(new Network[] { wifi }, new Network[0], null,
                Collections.<LanNetworkPath>emptyList());
        reader.sdk = 21;
        reader.capabilities.put(wifi, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.links.put(wifi, links("wlan0", "192.168.50.2"));
        LanPathReconcileSnapshot snapshot = LanPathReconcileSnapshot.capture(reader);
        assertEquals(1, snapshot.pathSet().size());
        assertSame(wifi, snapshot.preferredWifiNetwork());
        assertFalse(snapshot.hasAmbiguousWifiSelection());
        assertEquals(0, reader.activeCalls);
        assertEquals(1, reader.allNetworksCalls);
        assertEquals(1, reader.localCandidatesCalls);
    }

    @Test public void api22MultipleWifiNetworksRemainAmbiguousWithoutGuessing()
            throws Exception {
        Network first = ShadowNetwork.newInstance(3601);
        Network second = ShadowNetwork.newInstance(3602);
        FakeReader reader = new FakeReader(new Network[] { first, second }, new Network[0], null,
                Collections.<LanNetworkPath>emptyList());
        reader.sdk = 22;
        reader.capabilities.put(first, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.capabilities.put(second, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.links.put(first, links("wlan0", "192.168.51.2"));
        reader.links.put(second, links("wlan1", "192.168.52.2"));
        LanPathReconcileSnapshot snapshot = LanPathReconcileSnapshot.capture(reader);
        assertEquals(2, snapshot.pathSet().size());
        assertTrue(snapshot.hasAmbiguousWifiSelection());
        assertNull(snapshot.preferredWifiNetwork());
        assertEquals("UNAVAILABLE", snapshot.wifiFingerprint());
        assertEquals(0, reader.activeCalls);
    }

    @Test public void api20IsRejectedBeforeAnyNetworkRead() throws Exception {
        FakeReader reader = new FakeReader(new Network[0], new Network[0], null,
                Collections.<LanNetworkPath>emptyList());
        reader.sdk = 20;
        try {
            LanPathReconcileSnapshot.capture(reader);
            fail("API below 21 cannot provide the complete Network observation contract");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("API 21+"));
        }
        assertEquals(0, reader.allNetworksCalls);
    }

    @Test public void apOnlySnapshotIsCompleteAndDoesNotInventWifiFingerprint() throws Exception {
        LanNetworkPath ap = candidate("vendor_ap", "192.168.43.1", "192.168.43.255");
        FakeReader reader = new FakeReader(new Network[0], new Network[0], null,
                Collections.singletonList(ap));

        LanPathReconcileSnapshot snapshot = LanPathReconcileSnapshot.capture(reader);

        assertEquals(1, snapshot.pathSet().size());
        assertNull(snapshot.preferredWifiNetwork());
        assertEquals("NO_WIFI", snapshot.wifiFingerprint());
        assertSame(ap, LanChatListenerPathPlan.from(snapshot.pathSet()).primary());
        assertEquals(1, reader.allNetworksCalls);
        assertEquals(1, reader.localCandidatesCalls);
    }

    @Test public void incompleteNetworkSnapshotFailsClosedBeforeLocalInterfaceEnumeration()
            throws Exception {
        Network wifi = ShadowNetwork.newInstance(3201);
        FakeReader reader = new FakeReader(new Network[] { wifi }, new Network[0], wifi,
                Collections.<LanNetworkPath>emptyList());
        // Missing capabilities means the observation cannot prove whether this Network is Wi-Fi.

        try {
            LanPathReconcileSnapshot.capture(reader);
            fail("incomplete Network observations must not publish a partial Path Set");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("Incomplete Network topology"));
        }
        assertEquals(1, reader.allNetworksCalls);
        assertEquals(1, reader.capabilitiesCalls);
        assertEquals(0, reader.localCandidatesCalls);
    }

    @Test public void multipleNonDefaultWifiNetworksRemainCompleteForTransferButAmbiguousForChat()
            throws Exception {
        Network first = ShadowNetwork.newInstance(3301);
        Network second = ShadowNetwork.newInstance(3302);
        FakeReader reader = new FakeReader(new Network[] { first, second },
                new Network[0], null, Collections.<LanNetworkPath>emptyList());
        reader.capabilities.put(first, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.capabilities.put(second, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.links.put(first, links("wlan0", "192.168.1.2"));
        reader.links.put(second, links("wlan1", "192.168.2.2"));

        LanPathReconcileSnapshot snapshot = LanPathReconcileSnapshot.capture(reader);

        assertTrue(snapshot.hasAmbiguousWifiSelection());
        assertNull(snapshot.preferredWifiNetwork());
        assertEquals("UNAVAILABLE", snapshot.wifiFingerprint());
        assertEquals(2, snapshot.pathSet().size());
        assertEquals(1, reader.allNetworksCalls);
        assertEquals(1, reader.localCandidatesCalls);
    }

    @Test public void incompleteWifiLinkPropertiesCannotPublishOtherValidPaths() throws Exception {
        Network good = ShadowNetwork.newInstance(3401);
        Network incomplete = ShadowNetwork.newInstance(3402);
        FakeReader reader = new FakeReader(new Network[] { good, incomplete },
                new Network[0], good, Collections.<LanNetworkPath>emptyList());
        reader.capabilities.put(good, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.capabilities.put(incomplete, caps(NetworkCapabilities.TRANSPORT_WIFI));
        reader.links.put(good, links("wlan0", "192.168.1.2"));
        reader.links.put(incomplete, null);

        try {
            LanPathReconcileSnapshot.capture(reader);
            fail("one incomplete Wi-Fi Network must prevent partial publication");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("Incomplete Network topology"));
        }
        assertEquals(1, reader.allNetworksCalls);
        assertEquals(0, reader.localCandidatesCalls);
    }
}
