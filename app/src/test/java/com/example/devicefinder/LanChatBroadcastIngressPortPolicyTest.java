package com.example.devicefinder;

import static org.junit.Assert.*;

import android.net.Network;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatBroadcastIngressPortPolicyTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    private static LanNetworkPath ap(String iface, String address) throws Exception {
        Inet4Address local = ip(address);
        byte[] raw = local.getAddress();
        raw[3] = (byte) 255;
        return LanNetworkPath.localInterfaceCandidate(iface, local, 24,
                (Inet4Address) InetAddress.getByAddress(raw));
    }

    private static LanNetworkPath wifi(String iface, String address, int id) throws Exception {
        return LanNetworkPath.fromAndroidNetwork(ShadowNetwork.newInstance(id), iface,
                ip(address), 24, ip("192.168.1.255"));
    }

    @Test public void assignsUniqueAlternatePortsAndNeverUsesUnicastPort8888() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath apA = ap("ap0", "192.168.43.1");
        LanNetworkPath apB = ap("ap1", "192.168.44.1");
        LanNetworkPath apC = ap("ap2", "192.168.45.1");
        Map<String, Integer> ports = LanChatBroadcastIngressPortPolicy.assignPorts(
                Arrays.asList(sta, apA, apB, apC));

        assertEquals(3, ports.size());
        assertTrue(ports.containsKey(apA.diagnosticFingerprint()));
        assertTrue(ports.containsKey(apB.diagnosticFingerprint()));
        assertTrue(ports.containsKey(apC.diagnosticFingerprint()));
        assertTrue(ports.values().contains(8887));
        assertTrue(ports.values().contains(8889));
        assertTrue(ports.values().contains(8890));
        assertFalse(ports.values().contains(8888));
    }

    @Test public void portAssignmentIsIndependentOfPathEnumerationOrder() throws Exception {
        LanNetworkPath apA = ap("ap0", "192.168.43.1");
        LanNetworkPath apB = ap("ap1", "192.168.44.1");
        LanNetworkPath apC = ap("ap2", "192.168.45.1");
        Map<String, Integer> first = LanChatBroadcastIngressPortPolicy.assignPorts(
                Arrays.asList(apA, apB, apC));
        Map<String, Integer> second = LanChatBroadcastIngressPortPolicy.assignPorts(
                Arrays.asList(apA, apC, apB));
        assertEquals(first, second);
    }

    @Test public void moreCandidatesThanAlternatePortsFailClosedForTheRemainder() throws Exception {
        LanNetworkPath apPrimary = ap("apZ", "192.168.46.1");
        LanNetworkPath apA = ap("ap0", "192.168.43.1");
        LanNetworkPath apB = ap("ap1", "192.168.44.1");
        LanNetworkPath apC = ap("ap2", "192.168.45.1");
        Map<String, Integer> ports = LanChatBroadcastIngressPortPolicy.assignPorts(
                Arrays.asList(apPrimary, apA, apB, apC));
        assertEquals(LanChatBroadcastIngressPortPolicy.maximumIngressPaths(), ports.size());
        assertTrue("the plan's primary AP path wins a scarce ingress port",
                ports.containsKey(apPrimary.diagnosticFingerprint()));
        assertFalse(ports.containsKey(apC.diagnosticFingerprint()));
    }

    @Test public void onlyValidatedUnrepresentedCandidatesReceiveIngressPorts() throws Exception {
        LanNetworkPath sta = wifi("wlan0", "192.168.1.20", 1);
        LanNetworkPath overlapping = ap("ap0", "192.168.1.30");
        assertTrue(LanChatBroadcastIngressPortPolicy.assignPorts(
                Arrays.asList(sta, overlapping)).isEmpty());
        assertFalse(LanChatBroadcastIngressPortPolicy.isReservedIngressPort(8888));
        assertTrue(LanChatBroadcastIngressPortPolicy.isReservedIngressPort(8887));
    }
}
