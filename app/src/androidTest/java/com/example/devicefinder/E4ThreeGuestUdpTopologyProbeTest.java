package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;
import android.os.Bundle;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class E4ThreeGuestUdpTopologyProbeTest {
    private static final String TAG = "E4ThreeGuestTopology";
    private static final int PORT = 18889;
    private static final int PACKET_TIMEOUT_MS = 18000;

    private static final class WifiPath {
        final Network network;
        final LinkProperties links;
        final Inet4Address local;
        final Inet4Address broadcast;
        WifiPath(Network n, LinkProperties lp, Inet4Address ip, Inet4Address bc) {
            network = n; links = lp; local = ip; broadcast = bc;
        }
    }

    private static WifiPath wifiPath(String ownIp) throws Exception {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull(cm);
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities caps = cm.getNetworkCapabilities(n);
            LinkProperties lp = cm.getLinkProperties(n);
            if (caps == null || lp == null
                    || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
            for (LinkAddress la : lp.getLinkAddresses()) {
                if (!(la.getAddress() instanceof Inet4Address)
                        || !ownIp.equals(la.getAddress().getHostAddress())) continue;
                int prefix = la.getPrefixLength();
                byte[] address = la.getAddress().getAddress();
                int mask = prefix == 0 ? 0 : (int)(0xffffffffL << (32 - prefix));
                int value = ((address[0] & 255) << 24) | ((address[1] & 255) << 16)
                        | ((address[2] & 255) << 8) | (address[3] & 255);
                int bc = value | ~mask;
                byte[] bytes = new byte[] {(byte)(bc >>> 24), (byte)(bc >>> 16),
                        (byte)(bc >>> 8), (byte)bc};
                Inet4Address broadcast = (Inet4Address) InetAddress.getByAddress(bytes);
                Log.i(TAG, "WIFI_PATH network=" + n + " local=" + ownIp
                        + " prefix=" + prefix + " broadcast=" + broadcast.getHostAddress()
                        + " routes=" + lp.getRoutes() + " links=" + lp);
                return new WifiPath(n, lp, (Inet4Address) la.getAddress(), broadcast);
            }
        }
        throw new AssertionError("No Wi-Fi Network owns wlan0 address " + ownIp);
    }

    @Test public void listenOnTestPort() throws Exception {
        String role = args().getString("e4Role", "");
        String ownIp = args().getString("e4OwnIp", "");
        String expectedSender = args().getString("e4SenderIp", "");
        assertTrue(role.equals("receiver") || role.equals("observer"));
        WifiPath path = wifiPath(ownIp);
        try (DatagramSocket socket = new DatagramSocket(null)) {
            path.network.bindSocket(socket);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(path.local, PORT));
            socket.setSoTimeout(PACKET_TIMEOUT_MS);
            String ready = "LISTENER_READY role=" + role + " local=" + socket.getLocalSocketAddress()
                    + " network=" + path.network + " expectedSender=" + expectedSender;
            Log.i(TAG, ready);
            emitStatus(ready);
            for (int i = 0; i < 3; i++) {
                byte[] buf = new byte[512];
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                socket.receive(packet);
                String payload = new String(packet.getData(), packet.getOffset(),
                        packet.getLength(), StandardCharsets.UTF_8);
                String source = packet.getAddress().getHostAddress();
                String received = "PACKET role=" + role + " payload=" + payload + " source="
                        + source + ":" + packet.getPort() + " local=" + ownIp;
                Log.i(TAG, received);
                emitStatus(received);
                assertTrue("unknown probe payload", payload.startsWith("E4TOPO|"));
                byte[] reply = ("E4ECHO|" + payload).getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(reply, reply.length, packet.getAddress(), packet.getPort()));
                Log.i(TAG, "ECHO_SENT role=" + role + " source=" + source + " payload=" + payload);
            }
        }
    }

    @Test public void sendUnicastAndDirectedBroadcast() throws Exception {
        String ownIp = args().getString("e4OwnIp", "");
        String receiverIp = args().getString("e4ReceiverIp", "");
        String observerIp = args().getString("e4ObserverIp", "");
        String nonce = args().getString("e4Nonce", "");
        assertFalse(ownIp.isEmpty()); assertFalse(receiverIp.isEmpty());
        assertFalse(observerIp.isEmpty()); assertFalse(nonce.isEmpty());
        WifiPath path = wifiPath(ownIp);
        List<String> outcomes = new ArrayList<>();
        sendOne(null, ownIp, receiverIp, "default-receiver", nonce, outcomes);
        sendOne(null, ownIp, observerIp, "default-observer", nonce, outcomes);
        sendOne(path.network, ownIp, receiverIp, "wifi-receiver", nonce, outcomes);
        sendOne(path.network, ownIp, observerIp, "wifi-observer", nonce, outcomes);
        sendBroadcast(path, ownIp, nonce, outcomes);
        for (String outcome : outcomes) Log.i(TAG, "RESULT " + outcome);
        assertEquals("all four unicast controls and directed broadcast must echo", 5, outcomes.size());
        String complete = "PROBE_COMPLETE local=" + ownIp + " broadcast="
                + path.broadcast.getHostAddress() + " outcomes=" + outcomes;
        Log.i(TAG, complete);
        emitStatus(complete);
    }

    private static void sendOne(Network network, String ownIp, String peerIp,
                                String mode, String nonce, List<String> outcomes) throws Exception {
        try (DatagramSocket s = new DatagramSocket(null)) {
            if (network != null) network.bindSocket(s);
            s.bind(new InetSocketAddress(InetAddress.getByName(ownIp), 0));
            s.setSoTimeout(2500);
            String payload = "E4TOPO|" + mode + "|" + nonce;
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            InetAddress peer = InetAddress.getByName(peerIp);
            s.send(new DatagramPacket(bytes, bytes.length, peer, PORT));
            byte[] buf = new byte[512];
            DatagramPacket response = new DatagramPacket(buf, buf.length);
            s.receive(response);
            String actual = new String(response.getData(), response.getOffset(),
                    response.getLength(), StandardCharsets.UTF_8);
            assertEquals("echo payload " + mode, "E4ECHO|" + payload, actual);
            outcomes.add(mode + " src=" + s.getLocalAddress().getHostAddress() + ":" + s.getLocalPort()
                    + " echo=" + response.getAddress().getHostAddress() + ":" + response.getPort());
        }
    }

    private static void sendBroadcast(WifiPath path, String ownIp, String nonce,
                                      List<String> outcomes) throws Exception {
        try (DatagramSocket s = new DatagramSocket(null)) {
            path.network.bindSocket(s);
            s.setBroadcast(true);
            s.bind(new InetSocketAddress(path.local, 0));
            s.setSoTimeout(2500);
            String payload = "E4TOPO|directed-broadcast|" + nonce;
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            s.send(new DatagramPacket(bytes, bytes.length, path.broadcast, PORT));
            byte[] buf = new byte[512];
            long until = SystemClock.elapsedRealtime() + 5000;
            int echoes = 0;
            while (SystemClock.elapsedRealtime() < until && echoes < 2) {
                DatagramPacket response = new DatagramPacket(buf, buf.length);
                try {
                    s.receive(response);
                    String actual = new String(response.getData(), response.getOffset(),
                            response.getLength(), StandardCharsets.UTF_8);
                    assertEquals("broadcast echo payload", "E4ECHO|" + payload, actual);
                    outcomes.add("directed-broadcast echo=" + response.getAddress().getHostAddress()
                            + ":" + response.getPort());
                    echoes++;
                } catch (SocketTimeoutException timeout) { break; }
            }
            assertTrue("no recipient echoed directed broadcast", echoes > 0);
        }
    }

    private static void emitStatus(String message) {
        Bundle status = new Bundle();
        status.putString("E4_TOPOLOGY_EVENT", message);
        InstrumentationRegistry.getInstrumentation().sendStatus(0, status);
    }

    private static android.os.Bundle args() {
        return InstrumentationRegistry.getArguments();
    }
}
