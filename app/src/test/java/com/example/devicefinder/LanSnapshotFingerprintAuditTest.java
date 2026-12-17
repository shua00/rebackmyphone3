package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.Network;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanSnapshotFingerprintAuditTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static LanNetworkPath candidate(String name, String address, int prefix,
            String broadcast) throws Exception {
        return LanNetworkPath.localInterfaceCandidate(name, ip(address), prefix,
                broadcast == null ? null : ip(broadcast));
    }

    @Test public void linuxSizedInterfaceNamesAndValidIpv4FieldsDoNotCollide()
            throws Exception {
        // Linux netdevice names are limited to IFNAMSIZ-1 bytes (15); '|' is not
        // among the kernel's forbidden characters, so include it in realistic names.
        String[] names = {"wlan0", "ap0", "p2p0", "wlan|x", "wlan|10.0.0.1",
                "x|192.168.1", "veth|12345678"};
        String[] addresses = {"10.0.0.1", "10.0.0.2", "172.16.0.1", "192.168.1.2"};
        int[] prefixes = {8, 16, 24, 32};
        String[] broadcasts = {null, "10.0.0.255", "172.16.0.255", "192.168.1.255"};

        Set<String> fingerprints = new HashSet<>();
        int expected = 0;
        for (String name : names) {
            assertTrue("interface name exceeds Linux IFNAMSIZ-1: " + name,
                    name.getBytes("UTF-8").length <= 15);
            for (String address : addresses) {
                for (int prefix : prefixes) {
                    for (String broadcast : broadcasts) {
                        LanNetworkPath path = candidate(name, address, prefix, broadcast);
                        assertTrue("duplicate fingerprint for distinct snapshot: "
                                + path.snapshotFingerprint(),
                                fingerprints.add(path.snapshotFingerprint()));
                        expected++;
                    }
                }
            }
        }
        assertEquals(expected, fingerprints.size());
    }

    @Test public void androidNetworkRenderingAndInterfaceNameRemainDistinct()
            throws Exception {
        Network firstNetwork = ShadowNetwork.newInstance(101);
        Network secondNetwork = ShadowNetwork.newInstance(102);
        LanNetworkPath first = LanNetworkPath.fromAndroidNetwork(firstNetwork, "wlan0",
                ip("192.168.1.2"), 24, ip("192.168.1.255"));
        LanNetworkPath second = LanNetworkPath.fromAndroidNetwork(secondNetwork, "wlan0",
                ip("192.168.1.2"), 24, ip("192.168.1.255"));
        LanNetworkPath delimiterName = LanNetworkPath.fromAndroidNetwork(firstNetwork,
                "wlan|10.0.0.1", ip("192.168.1.2"), 24, ip("192.168.1.255"));

        assertNotEquals(first.snapshotFingerprint(), second.snapshotFingerprint());
        assertNotEquals(first.snapshotFingerprint(), delimiterName.snapshotFingerprint());
        assertNotEquals(first.identity(), second.identity());
        assertNotEquals(first.identity(), delimiterName.identity());
        assertFalse(firstNetwork.toString().contains("|"));
        assertFalse(secondNetwork.toString().contains("|"));
    }

    @Test public void distinctPathFingerprintsRemainSeparateAcrossLifecycleAndListenerKeys()
            throws Exception {
        LanNetworkPath wlan = candidate("wlan0", "192.168.1.2", 24, "192.168.1.255");
        LanNetworkPath delimiter = candidate("wlan|10.0.0.1", "192.168.1.2", 24,
                "192.168.1.255");
        LanPathLifecycle lifecycle = new LanPathLifecycle("u20-audit-epoch");
        LanPathLifecycle.Snapshot snapshot = lifecycle.reconcileCompletePlan(
                Arrays.asList(wlan, delimiter)).current;

        String first = snapshot.pathSnapshotFingerprint(wlan.identity());
        String second = snapshot.pathSnapshotFingerprint(delimiter.identity());
        assertNotEquals(first, second);
        assertNotEquals(wlan.identity(), delimiter.identity());
        assertNotEquals(new LanChatListenerKey(first, LanChatListenerKey.Role.UNICAST),
                new LanChatListenerKey(second, LanChatListenerKey.Role.UNICAST));
        assertNotNull(snapshot.versionFor(wlan.identity()));
        assertNotNull(snapshot.versionFor(delimiter.identity()));
        assertEquals(2, snapshot.versions().size());
    }

    @Test public void snapshotOnlyMutationChangesFingerprintWithoutAdvancingGeneration()
            throws Exception {
        LanNetworkPath original = candidate("wlan|x", "192.168.1.2", 24, "192.168.1.255");
        LanPathLifecycle lifecycle = new LanPathLifecycle("u20-snapshot-epoch");
        LanPathLifecycle.Snapshot before = lifecycle.reconcileCompletePlan(
                Collections.singletonList(original)).current;
        LanPathVersion oldVersion = before.versionFor(original.identity());

        LanNetworkPath changed = candidate("wlan|x", "192.168.2.2", 24, "192.168.2.255");
        LanPathLifecycle.Snapshot after = lifecycle.reconcileCompletePlan(
                Collections.singletonList(changed)).current;

        assertNotEquals(before.snapshotFingerprint(), after.snapshotFingerprint());
        assertEquals(oldVersion, after.versionFor(changed.identity()));
        assertEquals(1L, after.versionFor(changed.identity()).pathGeneration);
    }
}
