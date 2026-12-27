package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Isolated E2 TAP probe. Both endpoints bind UDP sockets to the Android Network
 * whose LinkProperties interface is eth0; no Host UDP relay is involved.
 */
@RunWith(AndroidJUnit4.class)
public final class E2TapNetworkPathTest {
    private static final String TAG = "E2TapPath";
    private static final int PORT = 18887;
    private static final int TIMEOUT_MS = 20000;

    @Test
    public void directTapUnicastAndBroadcast() throws Exception {
        android.os.Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("e2Role", "");
        String ownIp = args.getString("e2OwnIp", "");
        String peerIp = args.getString("e2PeerIp", "");
        Assume.assumeTrue("E2 TAP probe is invoked only by its dedicated workflow",
                "sender".equals(role) || "receiver".equals(role));
        assertTrue("e2OwnIp is required", !ownIp.isEmpty());
        assertTrue("e2PeerIp is required", !peerIp.isEmpty());

        Network network = awaitTapNetwork(ownIp, peerIp);
        if ("receiver".equals(role)) {
            receive(network, ownIp, peerIp);
        } else {
            send(network, ownIp, peerIp);
        }
    }

    private static Network awaitTapNetwork(String ownIp, String peerIp) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull("ConnectivityManager unavailable", manager);
        InetAddress own = InetAddress.getByName(ownIp);
        InetAddress peer = InetAddress.getByName(peerIp);
        long deadline = SystemClock.elapsedRealtime() + 30000L;
        String last = "no eth0 Network";
        while (SystemClock.elapsedRealtime() < deadline) {
            for (Network network : manager.getAllNetworks()) {
                LinkProperties properties = manager.getLinkProperties(network);
                NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
                if (properties == null || !"eth1".equals(properties.getInterfaceName())
                        || capabilities == null) {
                    continue;
                }
                boolean ownsAddress = false;
                for (android.net.LinkAddress address : properties.getLinkAddresses()) {
                    if (own.equals(address.getAddress())) {
                        ownsAddress = true;
                        break;
                    }
                }
                boolean hasPeerRoute = false;
                for (android.net.RouteInfo route : properties.getRoutes()) {
                    if (route.matches(peer)) {
                        hasPeerRoute = true;
                        break;
                    }
                }
                last = "network=" + network + " capabilities=" + capabilities
                        + " linkProperties=" + properties
                        + " ownsAddress=" + ownsAddress + " hasPeerRoute=" + hasPeerRoute;
                if (ownsAddress && hasPeerRoute) {
                    Log.i(TAG, "TAP_NETWORK_READY own=" + ownIp + " peer=" + peerIp
                            + " " + last);
                    return network;
                }
            }
            SystemClock.sleep(500);
        }
        throw new AssertionError("No usable eth0 Android Network: " + last);
    }

    private static void receive(Network network, String ownIp, String peerIp)
            throws Exception {
        DatagramSocket socket = new DatagramSocket(null);
        try {
            socket.setReuseAddress(true);
            network.bindSocket(socket);
            socket.bind(new InetSocketAddress(PORT));
            socket.setSoTimeout(TIMEOUT_MS);
            socket.setBroadcast(true);
            Log.i(TAG, "RECEIVER_READY own=" + ownIp + " peer=" + peerIp
                    + " network=" + network);
            Set<String> received = new HashSet<>();
            byte[] buffer = new byte[256];
            while (received.size() < 2) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                String value = new String(packet.getData(), packet.getOffset(),
                        packet.getLength(), StandardCharsets.UTF_8);
                Log.i(TAG, "RECEIVED payload=" + value + " from="
                        + packet.getAddress().getHostAddress() + ":" + packet.getPort());
                received.add(value);
            }
            assertTrue("Unicast datagram not received: " + received,
                    received.contains("DF-E2-UNICAST"));
            assertTrue("Broadcast datagram not received: " + received,
                    received.contains("DF-E2-BROADCAST"));
            assertEquals(2, received.size());
        } finally {
            socket.close();
        }
    }

    private static void send(Network network, String ownIp, String peerIp)
            throws Exception {
        DatagramSocket socket = new DatagramSocket(null);
        try {
            network.bindSocket(socket);
            socket.setBroadcast(true);
            socket.bind(new InetSocketAddress(InetAddress.getByName(ownIp), 0));
            byte[] unicast = "DF-E2-UNICAST".getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(unicast, unicast.length,
                    InetAddress.getByName(peerIp), PORT));
            byte[] broadcast = "DF-E2-BROADCAST".getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(broadcast, broadcast.length,
                    InetAddress.getByName("192.168.77.255"), PORT));
            Log.i(TAG, "SENDER_SENT own=" + ownIp + " peer=" + peerIp
                    + " sourcePort=" + socket.getLocalPort() + " network=" + network);
        } finally {
            socket.close();
        }
    }
}
