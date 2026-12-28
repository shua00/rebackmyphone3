package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.Network;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class LanTransferSenderNetworkSnapshotTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static LanNetworkPath path(Network network) throws Exception {
        return LanNetworkPath.fromAndroidNetwork(network, "wlan0",
                ip("192.168.70.2"), 24, ip("192.168.70.255"));
    }

    @Test public void networkSnapshotCopiesPathsAndDerivesWifiFromTheSamePathObservation()
            throws Exception {
        Network wifi = ShadowNetwork.newInstance(7101);
        LanNetworkPath path = path(wifi);
        List<LanNetworkPath> source = new java.util.ArrayList<>();
        source.add(path);

        LanTransferSenderWorker.NetworkSnapshot snapshot =
                new LanTransferSenderWorker.NetworkSnapshot(source);

        source.clear();
        assertEquals(1, snapshot.paths().size());
        assertSame(path, snapshot.firstPath());
        assertSame(wifi, snapshot.wifiNetwork());
        try {
            snapshot.paths().clear();
            fail("Worker network snapshot must be immutable");
        } catch (UnsupportedOperationException expected) { }
    }

    @Test public void networkSnapshotRetainsMultipleIndependentPathsForMultiPeerRouting()
            throws Exception {
        Network firstWifi = ShadowNetwork.newInstance(7105);
        Network secondWifi = ShadowNetwork.newInstance(7106);
        LanNetworkPath first = path(firstWifi);
        LanNetworkPath second = LanNetworkPath.fromAndroidNetwork(secondWifi, "wlan1",
                ip("192.168.72.2"), 24, ip("192.168.72.255"));

        LanTransferSenderWorker.NetworkSnapshot snapshot =
                new LanTransferSenderWorker.NetworkSnapshot(
                        java.util.Arrays.asList(first, second));

        assertEquals("A shared observation must retain every independently usable path",
                2, snapshot.paths().size());
        assertSame(first, snapshot.paths().get(0));
        assertSame(second, snapshot.paths().get(1));
        assertSame(firstWifi, snapshot.wifiNetwork());
    }

    @Test public void defaultProviderReadsPathListOnceAndDoesNotRequeryWifiWhenPathExists()
            throws Exception {
        Network wifi = ShadowNetwork.newInstance(7102);
        LanNetworkPath path = path(wifi);
        final int[] pathReads = {0};
        final int[] wifiReads = {0};
        LanTransferSenderWorker.NetworkProvider provider =
                new LanTransferSenderWorker.NetworkProvider() {
            @Override public Network currentWifiNetwork() {
                wifiReads[0]++;
                return wifi;
            }
            @Override public List<LanNetworkPath> currentLanNetworkPaths() {
                pathReads[0]++;
                return Collections.singletonList(path);
            }
        };

        LanTransferSenderWorker.NetworkSnapshot snapshot = provider.currentNetworkSnapshot();

        assertEquals(1, pathReads[0]);
        assertEquals("Network binding must come from the same immutable path observation",
                0, wifiReads[0]);
        assertSame(path, snapshot.firstPath());
        assertSame(wifi, snapshot.wifiNetwork());
    }

    @Test public void legacyWifiOnlyProviderIsPreservedWhenNoLanPathExists() throws Exception {
        Network wifi = ShadowNetwork.newInstance(7103);
        final int[] pathReads = {0};
        final int[] wifiReads = {0};
        LanTransferSenderWorker.NetworkProvider provider =
                new LanTransferSenderWorker.NetworkProvider() {
            @Override public Network currentWifiNetwork() {
                wifiReads[0]++;
                return wifi;
            }
            @Override public List<LanNetworkPath> currentLanNetworkPaths() {
                pathReads[0]++;
                return Collections.emptyList();
            }
        };

        LanTransferSenderWorker.NetworkSnapshot snapshot = provider.currentNetworkSnapshot();

        assertEquals(1, pathReads[0]);
        assertEquals(1, wifiReads[0]);
        assertTrue(snapshot.paths().isEmpty());
        assertSame(wifi, snapshot.wifiNetwork());
    }

    @Test public void aLocalOnlyPathDoesNotInventAnAndroidWifiNetwork() throws Exception {
        LanNetworkPath local = LanNetworkPath.localInterfaceCandidate(
                "ap0", ip("192.168.71.1"), 24, ip("192.168.71.255"));

        LanTransferSenderWorker.NetworkSnapshot snapshot =
                new LanTransferSenderWorker.NetworkSnapshot(Collections.singletonList(local),
                        ShadowNetwork.newInstance(7104));

        assertSame(local, snapshot.firstPath());
        assertNull("a local AP candidate is not an Android Network binding",
                snapshot.wifiNetwork());
    }
}
