package com.example.devicefinder;

import android.util.Log;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.RouteInfo;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.Assume;
import org.junit.runner.RunWith;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Gate-0 only: proves direct UDP reachability between two independently booted AVD guests.
 * Run the receiver role on one AVD and the sender role on the other; never run both roles
 * inside one emulator or route packets through the host.
 */
@RunWith(AndroidJUnit4.class)
public final class E4DualAvdUdpTopologySmokeTest {
    private static final String TAG = "E4DualAvdUdpSmoke";
    private static final int RECEIVER_PORT = 18888;
    private static final int RECEIVE_TIMEOUT_MS = 45000;

    @Test
    public void directGuestToGuestUdpEcho() throws Exception {
        android.os.Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("e4Role", "");
        String nonce = args.getString("e4Nonce", "");
        Assume.assumeTrue("This test is driven only by the dedicated dual-AVD workflow",
                role.equals("receiver") || role.equals("sender"));
        assertTrue("e4Nonce is required", !nonce.isEmpty());

        if ("receiver".equals(role)) {
            runReceiver(nonce, args.getString("e4OwnIp", ""),
                    args.getString("e4ExpectedPeerIp", ""));
        } else {
            String receiverIp = args.getString("e4ReceiverIp", "");
            assertNotNull("e4ReceiverIp is required for sender role", receiverIp);
            runSender(receiverIp, args.getString("e4OwnIp", ""), nonce);
        }
    }


    private static Network requireWifiNetwork(String ownIp, String peerIp) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull("ConnectivityManager must be available", manager);
        InetAddress ownAddress = InetAddress.getByName(ownIp);
        InetAddress peerAddress = InetAddress.getByName(peerIp);
        long deadline = SystemClock.elapsedRealtime() + 15000L;
        String lastCandidate = "no WIFI transport candidate";
        do {
            for (Network network : manager.getAllNetworks()) {
                NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
                if (capabilities == null
                        || !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    continue;
                }
                LinkProperties properties = manager.getLinkProperties(network);
                if (properties == null) {
                    lastCandidate = "network=" + network + " has no LinkProperties";
                    continue;
                }
                boolean ownsLocalAddress = false;
                for (android.net.LinkAddress address : properties.getLinkAddresses()) {
                    if (ownAddress.equals(address.getAddress())) {
                        ownsLocalAddress = true;
                        break;
                    }
                }
                boolean hasPeerRoute = false;
                for (RouteInfo route : properties.getRoutes()) {
                    if (route.matches(peerAddress)) {
                        hasPeerRoute = true;
                        break;
                    }
                }
                lastCandidate = "network=" + network
                        + " ownsLocalAddress=" + ownsLocalAddress
                        + " hasPeerRoute=" + hasPeerRoute
                        + " linkProperties=" + properties;
                if (ownsLocalAddress && hasPeerRoute) {
                    Log.i(TAG, "WIFI_NETWORK_READY own=" + ownIp + " peer=" + peerIp
                            + " network=" + network + " routes=" + properties.getRoutes());
                    return network;
                }
            }
            SystemClock.sleep(250L);
        } while (SystemClock.elapsedRealtime() < deadline);
        throw new AssertionError("No WIFI Network with local address " + ownIp
                + " and route to peer " + peerIp + " after bounded wait; lastCandidate="
                + lastCandidate);
    }

    private static void runReceiver(String nonce, String ownIp, String expectedPeerIp) throws Exception {
        String expected = "E4-AVD-UDP-SMOKE:" + nonce;
        String done = "E4-AVD-UDP-DONE:" + nonce;
        assertTrue("e4OwnIp is required for receiver role", !ownIp.isEmpty());
        assertTrue("e4ExpectedPeerIp is required for receiver role", !expectedPeerIp.isEmpty());
        try (DatagramSocket socket = new DatagramSocket(null)) {
            Network wifi = requireWifiNetwork(ownIp, expectedPeerIp);
            wifi.bindSocket(socket);
            socket.bind(new InetSocketAddress(InetAddress.getByName(ownIp), RECEIVER_PORT));
            Log.i(TAG, "WIFI_NETWORK_BOUND role=receiver network=" + wifi);
            socket.setSoTimeout(RECEIVE_TIMEOUT_MS);
            Log.i(TAG, "READY nonce=" + nonce + " port=" + RECEIVER_PORT);
            byte[] buffer = new byte[512];
            while (true) {
                DatagramPacket incoming = new DatagramPacket(buffer, buffer.length);
                socket.receive(incoming);
                String payload = new String(incoming.getData(), incoming.getOffset(),
                        incoming.getLength(), StandardCharsets.UTF_8);
                assertEquals("packet must arrive from the sender wlan0 address", expectedPeerIp,
                        incoming.getAddress().getHostAddress());
                if (done.equals(payload)) {
                    Log.i(TAG, "RECEIVER_DONE nonce=" + nonce);
                    break;
                }
                assertEquals("receiver got unexpected UDP payload", expected, payload);
                byte[] response = ("E4-AVD-UDP-ECHO:" + nonce).getBytes(StandardCharsets.UTF_8);
                DatagramPacket outgoing = new DatagramPacket(response, response.length,
                        incoming.getAddress(), incoming.getPort());
                socket.send(outgoing);
                Log.i(TAG, "RECEIVED_AND_ECHOED nonce=" + nonce
                        + " sender=" + incoming.getAddress().getHostAddress()
                        + " senderPort=" + incoming.getPort());
            }
        }
    }

    private static void runSender(String receiverIp, String senderIp, String nonce) throws Exception {
        InetAddress receiver = InetAddress.getByName(receiverIp);
        byte[] payload = ("E4-AVD-UDP-SMOKE:" + nonce).getBytes(StandardCharsets.UTF_8);
        byte[] done = ("E4-AVD-UDP-DONE:" + nonce).getBytes(StandardCharsets.UTF_8);
        assertTrue("e4OwnIp is required for sender role", !senderIp.isEmpty());
        try (DatagramSocket socket = new DatagramSocket(null)) {
            Network wifi = requireWifiNetwork(senderIp, receiverIp);
            wifi.bindSocket(socket);
            socket.bind(new InetSocketAddress(InetAddress.getByName(senderIp), 0));
            Log.i(TAG, "WIFI_NETWORK_BOUND role=sender network=" + wifi);
            socket.setSoTimeout(500);
            byte[] buffer = new byte[512];
            DatagramPacket response = new DatagramPacket(buffer, buffer.length);
            long deadline = System.nanoTime() + 10_000_000_000L;
            int attempts = 0;
            boolean echoReceived = false;
            while (!echoReceived && System.nanoTime() < deadline) {
                socket.send(new DatagramPacket(payload, payload.length, receiver, RECEIVER_PORT));
                attempts++;
                response.setLength(buffer.length);
                try {
                    socket.receive(response);
                    String actual = new String(response.getData(), response.getOffset(),
                            response.getLength(), StandardCharsets.UTF_8);
                    assertEquals("receiver echo payload mismatch",
                            "E4-AVD-UDP-ECHO:" + nonce, actual);
                    assertEquals("UDP echo must come from the receiver guest IP",
                            receiver.getHostAddress(), response.getAddress().getHostAddress());
                    echoReceived = true;
                } catch (SocketTimeoutException retry) {
                    Log.i(TAG, "UDP_PROBE_RETRY nonce=" + nonce + " attempt=" + attempts);
                }
            }
            assertTrue("no UDP echo received after bounded probe retries; attempts=" + attempts,
                    echoReceived);
            assertEquals("sender socket must use its wlan0 address", senderIp,
                    socket.getLocalAddress().getHostAddress());
            socket.send(new DatagramPacket(done, done.length, receiver, RECEIVER_PORT));
            Log.i(TAG, "SENDER_ECHO_OK nonce=" + nonce
                    + " attempts=" + attempts
                    + " sender=" + socket.getLocalAddress().getHostAddress()
                    + " receiver=" + receiver.getHostAddress()
                    + " receiverPort=" + RECEIVER_PORT);
        }
    }
}
