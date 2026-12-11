package com.example.devicefinder;

import static org.junit.Assert.*;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetwork;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanSocketBindingBroadcastListenerTest {
    private static Inet4Address ip(String value) throws Exception {
        return (Inet4Address) InetAddress.getByName(value);
    }

    @Test public void androidNetworkListenerUsesNetworkBoundWildcardReceiveAddress() throws Exception {
        android.net.Network network = ShadowNetwork.newInstance(4242);
        LanNetworkPath path = LanNetworkPath.fromAndroidNetwork(network, "wlan0",
                ip("192.168.1.20"), 24, ip("192.168.1.255"));
        DatagramSocket socket = new DatagramSocket(null);
        try {
            LanSocketBinding.bindDatagramBroadcastListenerSocket(path, socket, 0x6A32);
            assertTrue(socket.isBound());
            assertTrue("Network-backed broadcast ingress must be wildcard-bound after Network.bindSocket",
                    socket.getLocalAddress().isAnyLocalAddress());
            assertEquals(0x6A32, socket.getLocalPort());
            assertTrue(socket.getReuseAddress());
            assertTrue(socket.getBroadcast());
        } finally {
            socket.close();
        }
    }


    @Test public void networkBindingUsesExactPlannedNetworkBeforeWildcardBind() throws Exception {
        android.net.Network planned = ShadowNetwork.newInstance(4243);
        android.net.Network other = ShadowNetwork.newInstance(4244);
        LanNetworkPath path = LanNetworkPath.fromAndroidNetwork(planned, "wlan0",
                ip("192.168.2.20"), 24, ip("192.168.2.255"));
        DatagramSocket socket = new DatagramSocket(null);
        final int[] calls = {0};
        try {
            LanSocketBinding.bindDatagramBroadcastListenerSocket(path, socket, 0x6A34,
                    (actualNetwork, candidate) -> {
                        calls[0]++;
                        assertSame("socket must be bound to the Network in the immutable Path",
                                planned, actualNetwork);
                        assertNotSame(other, actualNetwork);
                        assertFalse("Network.bindSocket must run before local port bind", candidate.isBound());
                    });
            assertEquals("one exact Network binding per listener socket", 1, calls[0]);
            assertTrue(socket.isBound());
            assertTrue(socket.getLocalAddress().isAnyLocalAddress());
            assertEquals(0x6A34, socket.getLocalPort());
        } finally {
            socket.close();
        }
    }

    @Test public void networkBindingFailureDoesNotFallBackToWildcardListener() throws Exception {
        android.net.Network planned = ShadowNetwork.newInstance(4245);
        LanNetworkPath path = LanNetworkPath.fromAndroidNetwork(planned, "wlan0",
                ip("192.168.3.20"), 24, ip("192.168.3.255"));
        DatagramSocket socket = new DatagramSocket(null);
        try {
            try {
                LanSocketBinding.bindDatagramBroadcastListenerSocket(path, socket, 0x6A35,
                        (actualNetwork, candidate) -> {
                            assertSame(planned, actualNetwork);
                            throw new java.io.IOException("simulated Network.bindSocket failure");
                        });
                fail("failed Network binding must abort listener setup");
            } catch (java.io.IOException expected) {
                assertEquals("simulated Network.bindSocket failure", expected.getMessage());
            }
            assertFalse("failed Network binding must not publish a wildcard-bound socket", socket.isBound());
        } finally {
            socket.close();
        }
    }

    @Test public void unrepresentedApCandidateRetainsExactAddressIsolation() throws Exception {
        Inet4Address loopback = ip("127.0.0.1");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("ap-test", loopback, 8, null);
        DatagramSocket socket = new DatagramSocket(null);
        try {
            LanSocketBinding.bindDatagramBroadcastListenerSocket(path, socket, 0x6A33);
            assertTrue(socket.isBound());
            assertEquals(loopback, socket.getLocalAddress());
            assertEquals(0x6A33, socket.getLocalPort());
        } finally {
            socket.close();
        }
    }
}
