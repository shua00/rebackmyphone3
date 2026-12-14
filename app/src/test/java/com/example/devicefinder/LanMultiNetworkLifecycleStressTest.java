package com.example.devicefinder;

import android.net.Network;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanMultiNetworkLifecycleStressTest {
    private static final class Resource {
        final LanNetworkPath path;
        final LanPathVersion version;
        final LanPathResourceOwner owner;
        final DatagramSocket socket;

        Resource(LanNetworkPath path, LanPathVersion version,
                LanPathResourceOwner owner, DatagramSocket socket) {
            this.path = path;
            this.version = version;
            this.owner = owner;
            this.socket = socket;
        }
    }

    /** Test coordinator deliberately composes the production filter, lifecycle and registry. */
    private static final class Harness {
        final LanNetworkEventFilter filter = new LanNetworkEventFilter();
        final LanPathLifecycle lifecycle = new LanPathLifecycle("multi-network-stress");
        final LanChatPathRegistry registry = new LanChatPathRegistry();
        final Map<LanPathIdentity, Resource> resources = new LinkedHashMap<>();
        int pathSetEnumerations;
        int reconcileCalls;
        int leasePublications;
        int leaseRevocations;
        int socketCreations;
        int socketClosures;

        void publishCompletePathSet(List<LanNetworkPath> paths) throws Exception {
            pathSetEnumerations++;
            reconcileCalls++;
            LanPathLifecycle.Reconciliation result = lifecycle.reconcileCompletePlan(paths);
            Map<LanPathIdentity, LanNetworkPath> desired = new LinkedHashMap<>();
            for (LanNetworkPath path : result.current.paths()) desired.put(path.identity(), path);

            for (LanPathIdentity identity : new ArrayList<>(resources.keySet())) {
                Resource existing = resources.get(identity);
                LanNetworkPath next = desired.get(identity);
                boolean sameSnapshot = next != null
                        && existing.path.snapshotFingerprint().equals(next.snapshotFingerprint())
                        && existing.version.equals(result.current.versionFor(identity));
                if (!sameSnapshot) retire(identity, existing);
            }
            for (LanNetworkPath path : result.current.paths()) {
                LanPathIdentity identity = path.identity();
                if (resources.containsKey(identity)) continue;
                LanPathVersion version = result.current.versionFor(identity);
                LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
                DatagramSocket socket = new DatagramSocket(0,
                        InetAddress.getByName("127.0.0.1"));
                registry.registerListener(path.snapshotFingerprint(), socket, version, owner);
                resources.put(identity, new Resource(path, version, owner, socket));
                leasePublications++;
                socketCreations++;
            }
        }

        private void retire(LanPathIdentity identity, Resource resource) {
            resources.remove(identity);
            assertTrue("exact listener incarnation must be removed",
                    registry.removeListener(resource.path.snapshotFingerprint(), resource.socket,
                            resource.version, resource.owner));
            resource.owner.revoke();
            resource.socket.close();
            leaseRevocations++;
            socketClosures++;
        }

        void closeAll() {
            for (Map.Entry<LanPathIdentity, Resource> entry
                    : new ArrayList<>(resources.entrySet())) retire(entry.getKey(), entry.getValue());
        }
    }

    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static LanNetworkPath androidPath(Network network, String iface, String address)
            throws Exception {
        return LanNetworkPath.fromAndroidNetwork(network, iface, ip(address), 24,
                ip(address.substring(0, address.lastIndexOf('.') + 1) + "255"));
    }

    private static LanNetworkPath apPath(String address) throws Exception {
        return LanNetworkPath.localInterfaceCandidate("ap0", ip(address), 24,
                ip("192.168.43.255"));
    }

    private static LanNetworkPath candidatePath(String iface, String address) throws Exception {
        Inet4Address local = ip(address);
        byte[] raw = local.getAddress();
        raw[3] = (byte) 255;
        return LanNetworkPath.localInterfaceCandidate(iface, local, 24,
                (Inet4Address) InetAddress.getByAddress(raw));
    }

    @Test
    public void staApVpnOverlapLateLossAndStableBurstKeepPathAndResourceCountsBounded()
            throws Exception {
        Harness h = new Harness();
        Network oldSta = ShadowNetwork.newInstance(701);
        Network newSta = ShadowNetwork.newInstance(702);
        Network vpn = ShadowNetwork.newInstance(703);
        LanNetworkPath oldPath = androidPath(oldSta, "wlan0", "192.168.1.20");
        LanNetworkPath newPath = androidPath(newSta, "wlan1", "192.168.8.20");
        LanNetworkPath ap = apPath("192.168.43.1");

        try {
            // Initial STA + independent AP coexistence.
            assertTrue(h.filter.onAvailable(oldSta));
            h.publishCompletePathSet(Arrays.asList(oldPath, ap));
            assertFalse("duplicate available cannot schedule another complete Path Set",
                    h.filter.onAvailable(oldSta));
            LanPathVersion oldVersion = h.lifecycle.currentSnapshot().versionFor(oldPath.identity());
            LanPathVersion apVersion = h.lifecycle.currentSnapshot().versionFor(ap.identity());
            assertEquals(2, h.registry.listenerCount());

            // VPN is excluded from LAN membership; tunnel LinkProperties do not enumerate paths.
            assertFalse(h.filter.shouldRefreshForWifiLanMembership(vpn, false));
            for (int i = 0; i < 250; i++) {
                assertFalse(h.filter.shouldRefreshForWifiLanMembership(vpn, false));
                assertFalse(h.filter.shouldRefreshForLinkSnapshot(vpn, "tun0|10.8.0."
                        + ((i % 200) + 1) + "/24"));
            }

            // New STA appears before old STA loss: retain both during overlap.
            assertTrue(h.filter.onAvailable(newSta));
            h.publishCompletePathSet(Arrays.asList(oldPath, newPath, ap));
            assertFalse("overlap duplicate available remains idempotent",
                    h.filter.onAvailable(newSta));
            LanPathVersion newVersion = h.lifecycle.currentSnapshot().versionFor(newPath.identity());
            assertNotNull(newVersion);
            assertEquals(3, h.registry.listenerCount());

            // Late loss for old STA retires only that path; AP and replacement STA survive.
            h.filter.onLost(oldSta);
            h.publishCompletePathSet(Arrays.asList(newPath, ap));
            assertFalse(h.lifecycle.isCurrent(oldVersion));
            assertTrue(h.lifecycle.isCurrent(newVersion));
            assertTrue(h.lifecycle.isCurrent(apVersion));
            assertEquals(2, h.registry.listenerCount());
            assertNotNull(h.registry.getListener(newPath.snapshotFingerprint()));
            assertNotNull(h.registry.getListener(ap.snapshotFingerprint()));

            // 10,000 unchanged capability/link callbacks are suppressed before Path Set work.
            int refreshDecisions = 0;
            assertFalse(h.filter.shouldRefreshForWifiLanMembership(newSta, true));
            assertTrue(h.filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.8.20/24"));
            refreshDecisions++;
            for (int i = 0; i < 10000; i++) {
                if (h.filter.shouldRefreshForWifiLanMembership(newSta, true)) refreshDecisions++;
                if (h.filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|192.168.8.20/24"))
                    refreshDecisions++;
            }
            assertEquals(1, refreshDecisions);
            assertEquals("only initial, overlap, and old-path retirement enumerate complete sets",
                    3, h.pathSetEnumerations);
            assertEquals(3, h.reconcileCalls);
            assertEquals(3, h.socketCreations);
            assertEquals(1, h.socketClosures);
            assertEquals(3, h.leasePublications);
            assertEquals(1, h.leaseRevocations);
            assertEquals(2, h.registry.listenerCount());

            // Complete teardown retires the remaining two resources exactly once.
            h.publishCompletePathSet(Collections.<LanNetworkPath>emptyList());
            assertEquals(0, h.registry.listenerCount());
            assertEquals(3, h.socketCreations);
            assertEquals(3, h.socketClosures);
            assertEquals(3, h.leasePublications);
            assertEquals(3, h.leaseRevocations);
        } finally {
            h.closeAll();
        }
    }


    @Test
    public void independentlyAdmittedCandidatesKeepSeparateGenerationsAndRoutes()
            throws Exception {
        Harness h = new Harness();
        LanNetworkPath conflictA = candidatePath("ap0", "192.168.43.1");
        LanNetworkPath conflictB = candidatePath("eth0", "192.168.43.2");
        LanNetworkPath validA = candidatePath("usb0", "192.168.55.1");
        LanNetworkPath validB = candidatePath("eth1", "192.168.66.1");
        try {
            LanTransferPathSet selected = LanTransferPathSet.select(
                    Collections.<LanNetworkPath>emptyList(),
                    Arrays.asList(conflictA, conflictB, validA, validB),
                    Collections.<String>emptySet());
            assertEquals("one conflicting candidate pair must not suppress two independent paths",
                    2, selected.size());
            assertTrue(selected.containsFingerprint(validA.snapshotFingerprint()));
            assertTrue(selected.containsFingerprint(validB.snapshotFingerprint()));
            assertFalse(selected.containsFingerprint(conflictA.snapshotFingerprint()));
            assertFalse(selected.containsFingerprint(conflictB.snapshotFingerprint()));

            h.publishCompletePathSet(selected.paths());
            LanPathVersion oldA = h.lifecycle.currentSnapshot().versionFor(validA.identity());
            LanPathVersion stableB = h.lifecycle.currentSnapshot().versionFor(validB.identity());
            Resource resourceA = h.resources.get(validA.identity());
            Resource resourceB = h.resources.get(validB.identity());
            assertNotNull(oldA);
            assertNotNull(stableB);
            assertTrue(h.registry.recordVerifiedPeer("multi-peer", validA.snapshotFingerprint(),
                    new java.net.InetSocketAddress("192.168.55.20", 8888),
                    10_000L, 130_000L, resourceA.socket, oldA.pathGeneration) != null);
            assertTrue(h.registry.recordVerifiedPeer("multi-peer", validB.snapshotFingerprint(),
                    new java.net.InetSocketAddress("192.168.66.20", 8888),
                    10_001L, 130_001L, resourceB.socket, stableB.pathGeneration) != null);

            // Retire only candidate A. Candidate B keeps its exact Generation, Lease and Route.
            h.publishCompletePathSet(Collections.singletonList(validB));
            assertFalse(h.lifecycle.isCurrent(oldA));
            assertTrue(h.lifecycle.isCurrent(stableB));
            assertNull(h.registry.getFreshPeerRouteBinding(
                    "multi-peer", validA.snapshotFingerprint(), 10_010L));
            assertNotNull(h.registry.getFreshPeerRouteBinding(
                    "multi-peer", validB.snapshotFingerprint(), 10_010L));

            // Reintroducing A creates a new Generation; the retired route is not resurrected.
            h.publishCompletePathSet(Arrays.asList(validA, validB));
            LanPathVersion newA = h.lifecycle.currentSnapshot().versionFor(validA.identity());
            assertNotNull(newA);
            assertNotEquals(oldA, newA);
            assertTrue(h.lifecycle.isCurrent(stableB));
            assertNull(h.registry.getFreshPeerRouteBinding(
                    "multi-peer", validA.snapshotFingerprint(), 10_020L));
            assertNotNull(h.registry.getFreshPeerRouteBinding(
                    "multi-peer", validB.snapshotFingerprint(), 10_020L));

            Resource replacementA = h.resources.get(validA.identity());
            assertTrue(h.registry.recordVerifiedPeer("multi-peer", validA.snapshotFingerprint(),
                    new java.net.InetSocketAddress("192.168.55.21", 8888),
                    10_021L, 130_021L, replacementA.socket, newA.pathGeneration) != null);
            assertNotNull(h.registry.getFreshPeerRouteBinding(
                    "multi-peer", validA.snapshotFingerprint(), 10_022L));
            assertNotNull(h.registry.getFreshPeerRouteBinding(
                    "multi-peer", validB.snapshotFingerprint(), 10_022L));
        } finally {
            h.closeAll();
        }
    }


    @Test
    public void pathSnapshotReorderingDoesNotAdvanceRevisionOrRecreateResources() throws Exception {
        Harness h = new Harness();
        Network sta = ShadowNetwork.newInstance(704);
        LanNetworkPath wifi = androidPath(sta, "wlan0", "192.168.20.2");
        LanNetworkPath ap = apPath("192.168.43.1");
        try {
            h.publishCompletePathSet(Arrays.asList(wifi, ap));
            long revision = h.lifecycle.currentSnapshot().revision();
            h.publishCompletePathSet(Arrays.asList(ap, wifi));
            assertEquals(revision, h.lifecycle.currentSnapshot().revision());
            assertEquals(2, h.socketCreations);
            assertEquals(0, h.socketClosures);
            assertEquals(2, h.registry.listenerCount());
        } finally {
            h.closeAll();
        }
    }
}
