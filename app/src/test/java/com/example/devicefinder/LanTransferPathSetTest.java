package com.example.devicefinder;

import static org.junit.Assert.*;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanTransferPathSetTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static LanNetworkPath wifi(String iface, String address, int id) throws Exception {
        return LanNetworkPath.fromAndroidNetwork(ShadowNetwork.newInstance(id), iface,
                ip(address), 24, ip("192.168.1.255"));
    }

    private static LanNetworkPath ap(String iface, String address) throws Exception {
        Inet4Address local = ip(address);
        byte[] raw = local.getAddress();
        raw[3] = (byte) 255;
        return LanNetworkPath.localInterfaceCandidate(iface, local, 24,
                (Inet4Address) InetAddress.getByAddress(raw));
    }

    @Test public void retainsStaAndOneUnrepresentedHotspotApPath() throws Exception {
        LanNetworkPath sta = wifi("wlan_sta", "192.168.1.20", 1);
        LanNetworkPath hotspot = ap("vendor_ap", "192.168.43.1");
        LanTransferPathSet paths = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.singletonList(hotspot),
                Collections.<String>emptySet());
        assertEquals(2, paths.size());
        assertTrue(paths.containsFingerprint(sta.diagnosticFingerprint()));
        assertTrue(paths.containsFingerprint(hotspot.diagnosticFingerprint()));
    }

    @Test public void excludesCandidatesAlreadyRepresentedByAndroidNetwork() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath duplicate = ap("wlan0", "192.168.1.21");
        LanTransferPathSet paths = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.singletonList(duplicate),
                Collections.<String>emptySet());
        assertEquals(1, paths.size());
    }

    @Test public void excludesCellularAndVpnInterfaces() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanTransferPathSet paths = LanTransferPathSet.select(
                Collections.singletonList(sta),
                Arrays.asList(ap("rmnet_data0", "10.0.0.2"), ap("tun0", "10.9.0.2")),
                new HashSet<>(Arrays.asList("rmnet_data0", "tun0")));
        assertEquals(1, paths.size());
    }

    @Test public void admitsMultipleDisjointUnrepresentedCandidates() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath hotspot = ap("ap0", "192.168.43.1");
        LanNetworkPath ethernet = ap("eth0", "192.168.44.1");
        LanTransferPathSet paths = LanTransferPathSet.select(Collections.singletonList(sta),
                Arrays.asList(hotspot, ethernet), Collections.<String>emptySet());
        assertEquals(3, paths.size());
        assertTrue(paths.containsFingerprint(hotspot.diagnosticFingerprint()));
        assertTrue(paths.containsFingerprint(ethernet.diagnosticFingerprint()));
    }

    @Test public void rejectsOnlyOverlappingUnrepresentedCandidatesAndKeepsIndependentPaths()
            throws Exception {
        // C4 contract: reject the conflict set, not the entire LAN candidate snapshot.
        LanNetworkPath first = ap("ap0", "192.168.43.1");
        LanNetworkPath overlapping = ap("eth0", "192.168.43.2");
        LanNetworkPath independent = ap("usb0", "192.168.55.1");
        LanTransferPathSet paths = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(),
                Arrays.asList(first, overlapping, independent), Collections.<String>emptySet());
        assertEquals("the ambiguous pair is rejected without discarding the independent path",
                1, paths.size());
        assertTrue(paths.containsFingerprint(independent.snapshotFingerprint()));
        assertFalse(paths.containsFingerprint(first.snapshotFingerprint()));
        assertFalse(paths.containsFingerprint(overlapping.snapshotFingerprint()));
    }

    @Test public void rejectsOnlyCandidateOverlappingAnAndroidNetworkPath() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath overlapping = ap("ap0", "192.168.1.99");
        LanNetworkPath independent = ap("usb0", "192.168.55.1");
        LanTransferPathSet paths = LanTransferPathSet.select(Collections.singletonList(sta),
                Arrays.asList(overlapping, independent), Collections.<String>emptySet());
        assertEquals(2, paths.size());
        assertTrue(paths.containsFingerprint(sta.snapshotFingerprint()));
        assertTrue(paths.containsFingerprint(independent.snapshotFingerprint()));
        assertFalse(paths.containsFingerprint(overlapping.snapshotFingerprint()));
    }

    @Test public void conflictingCandidateIdentityDoesNotDiscardOtherCandidatePaths()
            throws Exception {
        LanNetworkPath first = ap("ap0", "192.168.43.1");
        LanNetworkPath changedSameIdentity = ap("ap0", "192.168.44.1");
        LanNetworkPath independent = ap("usb0", "192.168.55.1");
        LanTransferPathSet paths = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(),
                Arrays.asList(first, changedSameIdentity, independent),
                Collections.<String>emptySet());
        assertEquals(1, paths.size());
        assertTrue(paths.containsFingerprint(independent.snapshotFingerprint()));
    }

    @Test public void acceptsCompleteEmptyPathSet() throws Exception {
        LanTransferPathSet paths = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(),
                Collections.<LanNetworkPath>emptyList(), Collections.<String>emptySet());
        assertEquals(0, paths.size());
        assertTrue(paths.paths().isEmpty());
    }

    @Test public void rejectsConflictingSnapshotsForTheSameAndroidPathIdentity() throws Exception {
        LanNetworkPath first = wifi("wlan0", "192.168.1.20", 7);
        LanNetworkPath changedAddress = wifi("wlan0", "192.168.1.21", 7);
        assertEquals(first.identity(), changedAddress.identity());
        assertNotEquals(first.snapshotFingerprint(), changedAddress.snapshotFingerprint());
        try {
            LanTransferPathSet.select(Arrays.asList(first, changedAddress),
                    Collections.<LanNetworkPath>emptyList(), Collections.<String>emptySet());
            fail("one logical path cannot have two competing snapshots in one path set");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("path identity"));
        }
    }

    @Test public void deduplicatesRepeatedAndroidPathSnapshot() throws Exception {
        LanNetworkPath path = wifi("wlan0", "192.168.1.20", 1);
        LanTransferPathSet paths = LanTransferPathSet.select(
                Arrays.asList(path, path), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        assertEquals(1, paths.size());
    }

    @Test public void snapshotFingerprintChangesWhenOnePathConfigurationChangesButIdentityRemains() throws Exception {
        LanTransferPathSet first = LanTransferPathSet.select(
                Collections.singletonList(wifi("wlan0", "192.168.1.20", 1)),
                Collections.singletonList(ap("ap0", "192.168.43.1")),
                Collections.<String>emptySet());
        LanTransferPathSet second = LanTransferPathSet.select(
                Collections.singletonList(wifi("wlan0", "192.168.1.20", 1)),
                Collections.singletonList(ap("ap0", "192.168.44.1")),
                Collections.<String>emptySet());
        // Android-backed path sorts before the local-interface candidate.
        assertEquals(first.paths().get(1).identity(), second.paths().get(1).identity());
        assertNotEquals(first.snapshotFingerprint(), second.snapshotFingerprint());
    }

    @Test public void snapshotFingerprintIsIndependentOfNetworkEnumerationOrder() throws Exception {
        LanNetworkPath staA = wifi("wlan_sta", "192.168.1.20", 1);
        LanNetworkPath staB = wifi("wlan_aux", "192.168.2.20", 2);
        LanNetworkPath ap = ap("vendor_ap", "192.168.43.1");
        LanTransferPathSet first = LanTransferPathSet.select(
                Arrays.asList(staA, staB), Collections.singletonList(ap),
                Collections.<String>emptySet());
        LanTransferPathSet second = LanTransferPathSet.select(
                Arrays.asList(staB, staA), Collections.singletonList(ap),
                Collections.<String>emptySet());
        assertEquals(first.snapshotFingerprint(), second.snapshotFingerprint());
    }

    @Test public void routeOnlyChangeUpdatesPrimaryFingerprintWithoutChangingPathSetIdentity() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 41);
        LanTransferPathSet first = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet(), sta.network, "network|wlan0|address|default-route-A");
        LanTransferPathSet second = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet(), sta.network, "network|wlan0|address|default-route-B");

        assertEquals(first.snapshotFingerprint(), second.snapshotFingerprint());
        assertEquals(first.paths().get(0).identity(), second.paths().get(0).identity());
        assertEquals(sta.network, first.primaryWifiNetwork());
        assertNotEquals(first.primaryWifiRouteFingerprint(), second.primaryWifiRouteFingerprint());
    }

    @Test public void primaryWifiSelectionPrefersActiveThenAllowsOnlyOneFallback() throws Exception {
        android.net.Network first = ShadowNetwork.newInstance(51);
        android.net.Network second = ShadowNetwork.newInstance(52);

        assertEquals(first, TrackingService.selectPrimaryWifiNetwork(first, Arrays.asList(first, second)));
        assertEquals(second, TrackingService.selectPrimaryWifiNetwork(null, Collections.singletonList(second)));
        assertNull(TrackingService.selectPrimaryWifiNetwork(null, Collections.<android.net.Network>emptyList()));
    }

    @Test public void primaryWifiSelectionRejectsAmbiguousMultipleNonDefaultNetworks() throws Exception {
        android.net.Network first = ShadowNetwork.newInstance(61);
        android.net.Network second = ShadowNetwork.newInstance(62);
        try {
            TrackingService.selectPrimaryWifiNetwork(null, Arrays.asList(first, second));
            fail("must not choose an arbitrary non-default Wi-Fi Network");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("Multiple non-default Wi-Fi"));
        }
    }

    @Test public void ambiguousPrimaryRouteMetadataDoesNotChooseAPath() throws Exception {
        LanTransferPathSet paths = LanTransferPathSet.select(
                Arrays.asList(wifi("wlan0", "192.168.1.20", 71),
                        wifi("wlan1", "192.168.2.20", 72)),
                Collections.<LanNetworkPath>emptyList(), Collections.<String>emptySet(),
                null, "UNAVAILABLE");
        assertNull(paths.primaryWifiNetwork());
        assertEquals("UNAVAILABLE", paths.primaryWifiRouteFingerprint());
        assertEquals(2, paths.size());
    }

    @Test public void returnedPathListIsImmutable() throws Exception {
        LanTransferPathSet paths = LanTransferPathSet.select(
                Collections.singletonList(wifi("wlan0", "192.168.1.20", 1)),
                Collections.<LanNetworkPath>emptyList(), Collections.<String>emptySet());
        try {
            paths.paths().clear();
            fail("path snapshot must be immutable");
        } catch (UnsupportedOperationException expected) { }
    }
}
