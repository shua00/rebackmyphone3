package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Two-Guest TAP Ethernet unicast proof.
 * Role=receiver runs on 192.168.77.112; Role=sender runs on .111.
 * Both sockets are explicitly bound to the non-restricted Ethernet Network.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidTvDualGuestUdpTest {
    private static final String IFACE = "eth1";
    private static final String SENDER_IP = "192.168.77.111";
    private static final String RECEIVER_IP = "192.168.77.112";
    private static final int RECEIVER_PORT = 18887;
    private static final int TIMEOUT_MS = 20000;

    @Test
    public void exchangeUdpInBothDirectionsOverEthernetNetwork() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("role", "");
        boolean receiver = "receiver".equals(role);
        assertTrue("Pass instrumentation argument -e role receiver|sender", receiver || "sender".equals(role));

        String ownIp = receiver ? RECEIVER_IP : SENDER_IP;
        String peerIp = receiver ? SENDER_IP : RECEIVER_IP;
        Network ethernet = findEthernetNetwork(ownIp);
        InetAddress ownAddress = InetAddress.getByName(ownIp);
        InetAddress peerAddress = InetAddress.getByName(peerIp);

        try (DatagramSocket socket = new DatagramSocket(null)) {
            ethernet.bindSocket(socket);
            socket.setSoTimeout(TIMEOUT_MS);
            socket.bind(new InetSocketAddress(ownAddress, receiver ? RECEIVER_PORT : 0));

            if (receiver) {
                DatagramPacket request = receive(socket, "DF-TV-PING");
                byte[] pong = "DF-TV-PONG".getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(pong, pong.length,
                        request.getAddress(), request.getPort()));

                byte[] reverse = "DF-TV-REVERSE".getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(reverse, reverse.length,
                        request.getAddress(), request.getPort()));

                DatagramPacket finalAck = receive(socket, "DF-TV-FINAL");
                assertEquals(SENDER_IP, finalAck.getAddress().getHostAddress());
            } else {
                byte[] ping = "DF-TV-PING".getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(ping, ping.length, peerAddress, RECEIVER_PORT));

                DatagramPacket pong = receive(socket, "DF-TV-PONG");
                assertEquals(RECEIVER_IP, pong.getAddress().getHostAddress());

                DatagramPacket reverse = receive(socket, "DF-TV-REVERSE");
                assertEquals(RECEIVER_IP, reverse.getAddress().getHostAddress());

                byte[] ack = "DF-TV-FINAL".getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(ack, ack.length, peerAddress, RECEIVER_PORT));
            }
        }
    }

    private static DatagramPacket receive(DatagramSocket socket, String expected) throws Exception {
        byte[] buffer = new byte[128];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        socket.receive(packet);
        String actual = new String(packet.getData(), packet.getOffset(),
                packet.getLength(), StandardCharsets.UTF_8);
        assertEquals(expected, actual);
        return packet;
    }

    private static Network findEthernetNetwork(String ownIp) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull("ConnectivityManager unavailable", manager);
        InetAddress expected = InetAddress.getByName(ownIp);
        long deadline = SystemClock.elapsedRealtime() + 90000L;
        String last = "No matching Ethernet Network";
        while (SystemClock.elapsedRealtime() < deadline) {
            for (Network network : manager.getAllNetworks()) {
                NetworkCapabilities caps = manager.getNetworkCapabilities(network);
                LinkProperties links = manager.getLinkProperties(network);
                if (caps == null || links == null
                        || !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                        || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                        || !IFACE.equals(links.getInterfaceName())) continue;
                for (android.net.LinkAddress address : links.getLinkAddresses()) {
                    if (expected.equals(address.getAddress())) return network;
                }
                last = "Network=" + network + " caps=" + caps + " links=" + links;
            }
            SystemClock.sleep(500);
        }
        throw new AssertionError("No non-restricted Ethernet Network on eth1 for "
                + ownIp + "; last=" + last);
    }
}
