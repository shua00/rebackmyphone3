package com.example.devicefinder;

import static org.junit.Assert.*;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatListenerPathPlanTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static LanNetworkPath wifi(String iface, String address, int id) throws Exception {
        return LanNetworkPath.fromAndroidNetwork(ShadowNetwork.newInstance(id), iface,
                ip(address), 24, ip("192.168.1.255"));
    }

    private static LanNetworkPath candidate(String iface, String address, String broadcast)
            throws Exception {
        return LanNetworkPath.localInterfaceCandidate(iface, ip(address), 24, ip(broadcast));
    }

    @Test public void singleWifiPathProducesExactlyOneListenerAndNoSecondaryWork() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanTransferPathSet set = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(set);
        assertSame(sta, plan.primary());
        assertTrue(plan.secondary().isEmpty());
        assertEquals(1, plan.listenerCount());
        assertFalse(plan.isMultiPath());
    }

    @Test public void wifiStaRemainsPrimaryAndHotspotCandidateBecomesSecondary() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath ap = candidate("vendor_iface", "192.168.43.1", "192.168.43.255");
        LanTransferPathSet set = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.singletonList(ap),
                Collections.<String>emptySet());
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(set);
        assertSame(sta, plan.primary());
        assertEquals(1, plan.secondary().size());
        assertSame(ap, plan.secondary().get(0));
        assertEquals(2, plan.listenerCount());
        assertTrue(plan.isMultiPath());
    }

    @Test public void selectedActiveWifiNetworkRemainsPrimaryWhenSeveralWifiNetworksExist()
            throws Exception {
        LanNetworkPath first = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath active = wifi("wlan1", "10.0.0.20", 2);
        LanTransferPathSet set = LanTransferPathSet.select(
                Arrays.asList(first, active), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(set, active.network);
        assertSame(active, plan.primary());
        assertEquals(1, plan.secondary().size());
        assertSame(first, plan.secondary().get(0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsPreferredWifiNetworkMissingFromValidatedPathSet() throws Exception {
        LanNetworkPath available = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath missing = wifi("wlan1", "10.0.0.20", 2);
        LanTransferPathSet set = LanTransferPathSet.select(
                Collections.singletonList(available), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        LanChatListenerPathPlan.from(set, missing.network);
    }

    @Test public void localCandidateCanBePrimaryWhenNoAndroidWifiNetworkExists() throws Exception {
        LanNetworkPath ap = candidate("vendor_iface", "192.168.43.1", "192.168.43.255");
        LanTransferPathSet set = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(), Collections.singletonList(ap),
                Collections.<String>emptySet());
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(set);
        assertSame(ap, plan.primary());
        assertEquals(1, plan.listenerCount());
    }

    @Test public void primarySelectionIsIndependentOfInputEnumerationOrder() throws Exception {
        LanNetworkPath ap = candidate("vendor_iface", "192.168.43.1", "192.168.43.255");
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanTransferPathSet first = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.singletonList(ap),
                Collections.<String>emptySet());
        LanTransferPathSet second = LanTransferPathSet.select(
                Collections.singletonList(sta), Collections.singletonList(ap),
                Collections.<String>emptySet());
        LanChatListenerPathPlan a = LanChatListenerPathPlan.from(first);
        LanChatListenerPathPlan b = LanChatListenerPathPlan.from(second);
        assertEquals(a.diagnosticFingerprint(), b.diagnosticFingerprint());
        assertSame(sta, a.primary());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNullPathSet() {
        LanChatListenerPathPlan.from(null);
    }
    @Test public void primaryListenerLeaseFingerprintMustMatchLifecycleSnapshot() throws Exception {
        LanNetworkPath first = wifi("wlan0", "192.168.1.20", 1);
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-snapshot-lease");
        LanPathLifecycle.Snapshot initial = lifecycle.reconcileCompletePlan(Collections.singletonList(first)).current;
        LanPathVersion version = initial.versionFor(first.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance listener = new LanChatListenerInstance(first.snapshotFingerprint(), version, 1L, owner);
        assertEquals(initial.pathSnapshotFingerprint(first.identity()), listener.pathFingerprint);
        assertTrue(owner.matchesCurrentSnapshot(listener.pathFingerprint));
    }

    @Test public void primaryListenerSnapshotOnlyChangeRequiresResourceReplacement() throws Exception {
        LanNetworkPath first = wifi("wlan0", "192.168.1.20", 1);
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-snapshot-refresh");
        LanPathLifecycle.Snapshot initial = lifecycle.reconcileCompletePlan(Collections.singletonList(first)).current;
        LanPathVersion version = initial.versionFor(first.identity());
        LanPathResourceOwner oldOwner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance oldListener = new LanChatListenerInstance(first.snapshotFingerprint(), version, 1L, oldOwner);
        LanNetworkPath changed = wifi("wlan0", "192.168.1.21", 1);
        LanPathLifecycle.Snapshot updated = lifecycle.reconcileCompletePlan(Collections.singletonList(changed)).current;
        assertEquals(version, updated.versionFor(changed.identity()));
        assertFalse(oldOwner.matchesCurrentSnapshot(oldListener.pathFingerprint));
        assertNotEquals(oldListener.pathFingerprint, updated.pathSnapshotFingerprint(changed.identity()));
        oldOwner.revoke();
        LanPathResourceOwner replacementOwner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance replacement = new LanChatListenerInstance(changed.snapshotFingerprint(), version, 2L, replacementOwner);
        assertTrue(replacementOwner.matchesCurrentSnapshot(replacement.pathFingerprint));
    }

    @Test public void snapshotChangeOnSecondaryPathDoesNotInvalidatePrimaryOwner() throws Exception {
        LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath secondary = wifi("wlan1", "10.0.0.20", 2);
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-secondary-isolation");
        LanPathLifecycle.Snapshot initial = lifecycle.reconcileCompletePlan(Arrays.asList(primary, secondary)).current;
        LanPathVersion primaryVersion = initial.versionFor(primary.identity());
        LanPathResourceOwner primaryOwner = new LanPathResourceOwner(primaryVersion, lifecycle);
        LanChatListenerInstance primaryListener = new LanChatListenerInstance(primary.snapshotFingerprint(), primaryVersion, 1L, primaryOwner);
        LanNetworkPath changedSecondary = wifi("wlan1", "10.0.0.21", 2);
        LanPathLifecycle.Snapshot updated = lifecycle.reconcileCompletePlan(Arrays.asList(primary, changedSecondary)).current;
        assertEquals(primaryVersion, updated.versionFor(primary.identity()));
        assertTrue(primaryOwner.matchesCurrentSnapshot(primaryListener.pathFingerprint));
    }
    @Test public void primaryListenerFingerprintUsesSnapshotNotTransportChangeDigest() throws Exception {
        LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 1);
        String transportChangeDigest = "Network{1}|wlan0|LinkProperties routes";
        assertEquals(primary.snapshotFingerprint(),
                LanChatListenerPathPlan.primaryListenerFingerprint(primary, transportChangeDigest));
        assertNotEquals(transportChangeDigest,
                LanChatListenerPathPlan.primaryListenerFingerprint(primary, transportChangeDigest));
        assertEquals("legacy-before-plan",
                LanChatListenerPathPlan.primaryListenerFingerprint(null, "legacy-before-plan"));
    }

    @Test public void productionPrimarySnapshotDecisionDetectsWrongLeaseFingerprint() throws Exception {
        LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 1);
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-fingerprint-contract");
        LanPathLifecycle.Snapshot current = lifecycle.reconcileCompletePlan(Collections.singletonList(primary)).current;
        LanPathVersion version = current.versionFor(primary.identity());
        LanPathResourceOwner wrongOwner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance wrongListener = new LanChatListenerInstance(
                "Network{1}|wlan0|LinkProperties routes", version, 1L, wrongOwner);
        assertTrue(LanChatListenerPathPlan.primaryListenerSnapshotIsStale(wrongListener, current));
        LanPathResourceOwner correctOwner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance correctListener = new LanChatListenerInstance(
                primary.snapshotFingerprint(), version, 2L, correctOwner);
        assertFalse(LanChatListenerPathPlan.primaryListenerSnapshotIsStale(correctListener, current));
    }

    @Test public void productionPrimarySnapshotDecisionRetiresOnlyChangedPrimarySnapshot() throws Exception {
        LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath secondary = wifi("wlan1", "10.0.0.20", 2);
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-snapshot-decision");
        LanPathLifecycle.Snapshot initial = lifecycle.reconcileCompletePlan(Arrays.asList(primary, secondary)).current;
        LanPathVersion version = initial.versionFor(primary.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance listener = new LanChatListenerInstance(primary.snapshotFingerprint(), version, 1L, owner);
        LanNetworkPath changedSecondary = wifi("wlan1", "10.0.0.21", 2);
        LanPathLifecycle.Snapshot secondaryChanged = lifecycle.reconcileCompletePlan(Arrays.asList(primary, changedSecondary)).current;
        assertFalse(LanChatListenerPathPlan.primaryListenerSnapshotIsStale(listener, secondaryChanged));
        LanNetworkPath changedPrimary = wifi("wlan0", "192.168.1.21", 1);
        LanPathLifecycle.Snapshot primaryChanged = lifecycle.reconcileCompletePlan(Arrays.asList(changedPrimary, changedSecondary)).current;
        assertEquals(version, primaryChanged.versionFor(changedPrimary.identity()));
        assertTrue(LanChatListenerPathPlan.primaryListenerSnapshotIsStale(listener, primaryChanged));
    }

    @Test public void selectedPrimarySwitchRetiresOldListenerRoleEvenWhenOldPathRemainsLive()
            throws Exception {
        LanNetworkPath first = wifi("wlan0", "192.168.1.20", 81);
        LanNetworkPath second = wifi("wlan1", "10.0.0.20", 82);
        LanTransferPathSet paths = LanTransferPathSet.select(
                Arrays.asList(first, second), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        LanPathLifecycle lifecycle = new LanPathLifecycle("primary-role-handoff");
        LanPathLifecycle.Snapshot snapshot =
                lifecycle.reconcileCompletePlan(paths.paths()).current;
        LanPathVersion firstVersion = snapshot.versionFor(first.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(firstVersion, lifecycle);
        LanChatListenerInstance activeFirst =
                new LanChatListenerInstance(first.snapshotFingerprint(), firstVersion, 1L, owner);

        LanChatListenerPathPlan unchanged = LanChatListenerPathPlan.from(paths, first.network);
        assertFalse(LanChatListenerPathPlan.primaryListenerPathDiffersFromPlan(activeFirst, unchanged));

        LanChatListenerPathPlan switched = LanChatListenerPathPlan.from(paths, second.network);
        assertSame(second, switched.primary());
        assertTrue("the old path is still valid but cannot remain the selected primary listener",
                lifecycle.isCurrent(firstVersion));
        assertTrue(LanChatListenerPathPlan.primaryListenerPathDiffersFromPlan(activeFirst, switched));
        assertEquals("both paths remain in the complete plan", 2, switched.listenerCount());
    }

    @Test public void sameSubnetAndroidNetworksRemainIndependentForCrossSsidLan() throws Exception {
        // SSID is intentionally absent from LanNetworkPath identity. Two Android Network
        // handles on the same IPv4 subnet must remain distinct paths rather than being
        // collapsed or rejected merely because their addressing overlaps.
        LanNetworkPath cmcc = LanNetworkPath.fromAndroidNetwork(
                ShadowNetwork.newInstance(81), "wlan0", ip("192.168.1.70"), 24,
                ip("192.168.1.255"));
        LanNetworkPath gatewayWifi = LanNetworkPath.fromAndroidNetwork(
                ShadowNetwork.newInstance(82), "wlan1", ip("192.168.1.102"), 24,
                ip("192.168.1.255"));

        LanTransferPathSet paths = LanTransferPathSet.select(
                Arrays.asList(cmcc, gatewayWifi), Collections.<LanNetworkPath>emptyList(),
                Collections.<String>emptySet());
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(paths, gatewayWifi.network);

        assertEquals(2, paths.size());
        assertNotEquals(cmcc.identity(), gatewayWifi.identity());
        assertSame(gatewayWifi, plan.primary());
        assertEquals(1, plan.secondary().size());
        assertSame(cmcc, plan.secondary().get(0));
        assertEquals(2, plan.listenerCount());
    }

    @Test public void everyRepresentedSecondaryNetworkIsRetainedInListenerPlan() throws Exception {
        LanNetworkPath primary = wifi("wlan0", "192.168.1.20", 91);
        LanNetworkPath secondaryA = wifi("wlan1", "10.10.0.20", 92);
        LanNetworkPath secondaryB = wifi("wlan2", "172.20.0.20", 93);
        LanTransferPathSet paths = LanTransferPathSet.select(
                Arrays.asList(primary, secondaryA, secondaryB),
                Collections.<LanNetworkPath>emptyList(), Collections.<String>emptySet());

        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(paths, primary.network);

        assertSame(primary, plan.primary());
        assertEquals(2, plan.secondary().size());
        assertTrue(plan.secondary().contains(secondaryA));
        assertTrue(plan.secondary().contains(secondaryB));
        assertEquals(3, plan.listenerCount());
    }

}
