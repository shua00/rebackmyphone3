package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.EthernetNetworkSpecifier;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.os.SystemClock;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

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
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull("ConnectivityManager unavailable", manager);

        // A passive getAllNetworks() lookup does not keep an Ethernet Network alive.
        // Request the exact eth1 Network and retain this callback until UDP exchange ends.
        NetworkRequest request = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                .setNetworkSpecifier(new EthernetNetworkSpecifier(IFACE))
                .build();
        CountDownLatch networkReady = new CountDownLatch(1);
        AtomicReference<Network> ethernetRef = new AtomicReference<>();
        AtomicReference<String> lastState = new AtomicReference<>("Waiting for eth1 Network");
        ConnectivityManager.NetworkCallback callback =
                new ConnectivityManager.NetworkCallback() {
                    private void inspect(Network network) {
                        NetworkCapabilities caps = manager.getNetworkCapabilities(network);
                        LinkProperties links = manager.getLinkProperties(network);
                        lastState.set("network=" + network + " caps=" + caps + " links=" + links);
                        if (caps == null || links == null
                                || !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                                || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                                || !IFACE.equals(links.getInterfaceName())) return;
                        for (android.net.LinkAddress address : links.getLinkAddresses()) {
                            if (ownIp.equals(address.getAddress().getHostAddress())) {
                                ethernetRef.set(network);
                                networkReady.countDown();
                                return;
                            }
                        }
                    }

                    @Override
                    public void onAvailable(Network network) {
                        inspect(network);
                    }

                    @Override
                    public void onLinkPropertiesChanged(Network network, LinkProperties links) {
                        inspect(network);
                    }
                };

        manager.requestNetwork(request, callback, 30000);
        try {
            assertTrue("Timed out acquiring non-restricted eth1 Network for " + ownIp
                    + "; last=" + lastState.get(),
                    networkReady.await(30, TimeUnit.SECONDS));
            Network ethernet = ethernetRef.get();
            assertNotNull("Ethernet Network callback returned no Network", ethernet);

            InetAddress ownAddress = InetAddress.getByName(ownIp);
            InetAddress peerAddress = InetAddress.getByName(peerIp);
            try (DatagramSocket socket = new DatagramSocket(null)) {
                ethernet.bindSocket(socket);
                socket.setSoTimeout(TIMEOUT_MS);
                socket.bind(new InetSocketAddress(ownAddress, receiver ? RECEIVER_PORT : 0));

                if (receiver) {
                    DatagramPacket ping = receive(socket, "DF-TV-PING");
                    byte[] pong = "DF-TV-PONG".getBytes(StandardCharsets.UTF_8);
                    socket.send(new DatagramPacket(pong, pong.length,
                            ping.getAddress(), ping.getPort()));

                    byte[] reverse = "DF-TV-REVERSE".getBytes(StandardCharsets.UTF_8);
                    socket.send(new DatagramPacket(reverse, reverse.length,
                            ping.getAddress(), ping.getPort()));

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
        } finally {
            manager.unregisterNetworkCallback(callback);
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

}
