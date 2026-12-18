package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.Network;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanNetworkEventFilterEvictionSupplementTest {
    @Test public void evictionIsBoundedAndReentryKeepsCurrentNetworkAndResetsItsSnapshot() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network[] membershipNetworks = new Network[33];
        Network[] snapshotOnlyNetworks = new Network[32];

        for (int i = 0; i < 33; i++) {
            membershipNetworks[i] = ShadowNetwork.newInstance(2600 + i);
            assertTrue(filter.onAvailable(membershipNetworks[i]));
        }
        for (int i = 0; i < 32; i++) {
            snapshotOnlyNetworks[i] = ShadowNetwork.newInstance(2700 + i);
            assertTrue(filter.shouldRefreshForLinkSnapshot(
                    snapshotOnlyNetworks[i], "wlan" + i + "|192.168." + i + ".2/24"));
        }

        Map<Network, Boolean> membership =
                ReflectionHelpers.getField(filter, "wifiLanMembership");
        Map<Network, String> snapshots =
                ReflectionHelpers.getField(filter, "linkSnapshots");
        assertEquals(32, membership.size());
        assertEquals(32, snapshots.size());
        assertFalse("membership map contains only the newest bounded window",
                membership.containsKey(membershipNetworks[0]));
        assertTrue(membership.containsKey(membershipNetworks[32]));
        assertTrue("link snapshot cache is independently bounded",
                snapshots.containsKey(snapshotOnlyNetworks[31]));

        // Re-admit an active Network whose membership was evicted. The current Network
        // is protected by trim(..., keep); the oldest remaining member is evicted instead.
        assertTrue(filter.onAvailable(snapshotOnlyNetworks[0]));
        assertTrue(membership.containsKey(snapshotOnlyNetworks[0]));
        assertFalse(membership.containsKey(membershipNetworks[1]));
        assertTrue(membership.containsKey(membershipNetworks[32]));
        assertFalse("onAvailable re-entry clears any stale LinkProperties baseline",
                snapshots.containsKey(snapshotOnlyNetworks[0]));
        assertTrue(filter.shouldRefreshForLinkSnapshot(
                snapshotOnlyNetworks[0], "wlan0|192.168.0.2/24"));
        assertFalse(filter.shouldRefreshForLinkSnapshot(
                snapshotOnlyNetworks[0], "wlan0|192.168.0.2/24"));
        assertFalse(filter.shouldRefreshForWifiLanMembership(snapshotOnlyNetworks[0], true));

        assertTrue("both independent maps remain capped at 32",
                membership.size() <= 32 && snapshots.size() <= 32);
        assertTrue("test seam reports the bounded maximum map size",
                filter.trackedNetworkCountForTest() <= 32);
        assertTrue(filter.onLost(snapshotOnlyNetworks[0]));
        assertFalse(filter.onLost(snapshotOnlyNetworks[0]));
    }

    @Test public void repeatedCapabilitiesForEvictedActiveNetworkCausesOnlyOneReadmission() {
        LanNetworkEventFilter filter = new LanNetworkEventFilter();
        Network[] networks = new Network[33];
        for (int i = 0; i < networks.length; i++) {
            networks[i] = ShadowNetwork.newInstance(2800 + i);
            assertTrue(filter.onAvailable(networks[i]));
        }
        assertTrue(filter.trackedNetworkCountForTest() <= 32);

        assertTrue("the oldest still-active Network was evicted and must be readmitted",
                filter.shouldRefreshForWifiLanMembership(networks[0], true));
        assertFalse("repeated capabilities after re-admission are deduplicated",
                filter.shouldRefreshForWifiLanMembership(networks[0], true));
        assertTrue("the just-readmitted Network is protected from its own trim",
                filter.shouldRefreshForLinkSnapshot(networks[0], "wlan0|192.168.80.2/24"));
        assertFalse(filter.shouldRefreshForLinkSnapshot(
                networks[0], "wlan0|192.168.80.2/24"));
        assertTrue(filter.trackedNetworkCountForTest() <= 32);
    }
}
