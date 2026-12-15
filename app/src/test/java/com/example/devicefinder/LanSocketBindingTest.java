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
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanSocketBindingTest {
    @Test public void datagramListenerBindsExactLocalAddressAndRequestedPort() throws Exception {
        Inet4Address loopback = (Inet4Address) InetAddress.getByName("127.0.0.1");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("lo", loopback, 8, null);
        DatagramSocket socket = new DatagramSocket(null);
        try {
            LanSocketBinding.bindDatagramListenerSocket(path, socket, 0x6A31);
            assertTrue("listener socket must be bound after exact-address bind", socket.isBound());
            assertEquals(loopback, socket.getLocalAddress());
            assertEquals(0x6A31, socket.getLocalPort());
            assertTrue(socket.getReuseAddress());
            assertTrue(socket.getBroadcast());
        } finally {
            socket.close();
        }
    }

    @Test public void sameLanApRoamBindsReplacementListenerToNewAndroidNetwork() throws Exception {
        Inet4Address address = (Inet4Address) InetAddress.getByName("192.168.1.42");
        Inet4Address broadcast = (Inet4Address) InetAddress.getByName("192.168.1.255");
        Network oldNetwork = ShadowNetwork.newInstance(601);
        Network replacementNetwork = ShadowNetwork.newInstance(602);
        LanNetworkPath oldPath = LanNetworkPath.fromAndroidNetwork(
                oldNetwork, "wlan0", address, 24, broadcast);
        LanNetworkPath replacementPath = LanNetworkPath.fromAndroidNetwork(
                replacementNetwork, "wlan0", address, 24, broadcast);
        java.util.concurrent.atomic.AtomicReference<Network> boundNetwork =
                new java.util.concurrent.atomic.AtomicReference<>();
        DatagramSocket socket = new DatagramSocket(null);
        try {
            LanSocketBinding.bindDatagramBroadcastListenerSocket(
                    replacementPath, socket, 0x6A32,
                    (network, candidate) -> boundNetwork.set(network));
            assertSame("replacement listener must bind the new Android Network",
                    replacementNetwork, boundNetwork.get());
            assertNotSame("replacement must not reuse the retired Network",
                    oldNetwork, boundNetwork.get());
            assertTrue(socket.isBound());
            assertTrue(socket.getLocalAddress().isAnyLocalAddress());
            assertEquals(0x6A32, socket.getLocalPort());
            assertEquals("both APs share the same L3 tuple in this fixture",
                    oldPath.localAddress, replacementPath.localAddress);
        } finally {
            socket.close();
        }
    }

    @Test public void datagramListenerRejectsInvalidPortAndAlreadyBoundSocket() throws Exception {
        Inet4Address loopback = (Inet4Address) InetAddress.getByName("127.0.0.1");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("lo", loopback, 8, null);
        DatagramSocket socket = new DatagramSocket(null);
        try {
            try {
                LanSocketBinding.bindDatagramListenerSocket(path, socket, 0);
                fail("port zero must be rejected for listener ownership");
            } catch (IllegalArgumentException expected) { }
            socket.bind(new java.net.InetSocketAddress(loopback, 0));
            try {
                LanSocketBinding.bindDatagramListenerSocket(path, socket, 0x6A31);
                fail("already-bound socket must be rejected");
            } catch (java.io.IOException expected) { }
        } finally {
            socket.close();
        }
    }
}
