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

import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Disposable Android TV Ethernet gate. This is test-only and is not part of
 * the Device Finder runtime. It requires a non-restricted Ethernet Network
 * on eth1 with the DHCP address assigned by the isolated Host TAP bridge.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidTvEthernetProbeTest {
    private static final String TAG = "AndroidTvEthProbe";
    private static final String IFACE = "eth1";
    private static final String OWN_IP = "192.168.77.111";
    private static final String HOST_IP = "192.168.77.1";

    @Test
    public void ethernetNetworkIsNonRestrictedAndSocketBindable() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull("ConnectivityManager unavailable", manager);

        InetAddress ownAddress = InetAddress.getByName(OWN_IP);
        long deadline = SystemClock.elapsedRealtime() + 90000L;
        String last = "No matching Ethernet Network observed";
        Network selected = null;

        while (SystemClock.elapsedRealtime() < deadline) {
            for (Network network : manager.getAllNetworks()) {
                NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
                LinkProperties properties = manager.getLinkProperties(network);
                if (capabilities == null || properties == null
                        || !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                        || !IFACE.equals(properties.getInterfaceName())) {
                    continue;
                }

                boolean ownsAddress = false;
                for (android.net.LinkAddress address : properties.getLinkAddresses()) {
                    if (ownAddress.equals(address.getAddress())) {
                        ownsAddress = true;
                        break;
                    }
                }
                last = "network=" + network + " capabilities=" + capabilities
                        + " linkProperties=" + properties + " ownsAddress=" + ownsAddress;
                if (ownsAddress
                        && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)) {
                    selected = network;
                    break;
                }
            }
            if (selected != null) break;
            SystemClock.sleep(500);
        }

        assertNotNull("No non-restricted TRANSPORT_ETHERNET Network on eth1: " + last,
                selected);

        try (DatagramSocket socket = new DatagramSocket(null)) {
            selected.bindSocket(socket);
            socket.bind(new InetSocketAddress(ownAddress, 0));
            byte[] payload = "DF-ANDROID-TV-ETHERNET-BIND".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName(HOST_IP), 18887));
            Log.i(TAG, "ETHERNET_GATE_PASS network=" + selected
                    + " local=" + socket.getLocalSocketAddress()
                    + " remote=" + HOST_IP + ":18887");
        }

        assertTrue("Selected Network must expose NOT_RESTRICTED",
                manager.getNetworkCapabilities(selected)
                        .hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED));
    }
}
