package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanPathCandidateAdmissionTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    @Test public void unrepresentedInterfaceOnSameSubnetAsWifiIsNotAnIndependentPath()
            throws Exception {
        LanNetworkPath wifi = LanNetworkPath.fromAndroidNetwork(
                ShadowNetwork.newInstance(8801), "wlan0",
                ip("10.0.2.16"), 24, ip("10.0.2.255"));
        LanNetworkPath radio = LanNetworkPath.localInterfaceCandidate(
                "radio0", ip("10.0.2.15"), 24, ip("10.0.2.255"));

        LanPathSet paths = LanPathSet.select(
                Collections.singletonList(wifi),
                Collections.singletonList(radio),
                Collections.<String>emptySet());

        assertEquals("same-subnet unrepresented interface must not become a secondary path",
                1, paths.size());
        assertTrue(paths.containsIdentity(wifi.identity()));
        assertFalse(paths.containsIdentity(radio.identity()));
    }
}
