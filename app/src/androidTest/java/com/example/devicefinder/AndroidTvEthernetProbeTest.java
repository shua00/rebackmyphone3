package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.EthernetNetworkSpecifier;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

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
    private static final int NETWORK_TIMEOUT_SECONDS = 30;

    @Test
    public void ethernetNetworkIsNonRestrictedAndSocketBindable() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull("ConnectivityManager unavailable", manager);

        NetworkRequest request = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                .setNetworkSpecifier(new EthernetNetworkSpecifier(IFACE))
                .build();
        CountDownLatch networkReady = new CountDownLatch(1);
        AtomicReference<Network> ethernetRef = new AtomicReference<>();
        AtomicReference<String> lastState =
                new AtomicReference<>("Waiting for eth1 Network");

        ConnectivityManager.NetworkCallback callback =
                new ConnectivityManager.NetworkCallback() {
                    private void inspect(Network network) {
                        NetworkCapabilities capabilities =
                                manager.getNetworkCapabilities(network);
                        LinkProperties properties = manager.getLinkProperties(network);
                        lastState.set("network=" + network
                                + " capabilities=" + capabilities
                                + " linkProperties=" + properties);
                        if (capabilities == null || properties == null
                                || !capabilities.hasTransport(
                                        NetworkCapabilities.TRANSPORT_ETHERNET)
                                || !capabilities.hasCapability(
                                        NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                                || !IFACE.equals(properties.getInterfaceName())) {
                            return;
                        }
                        for (android.net.LinkAddress address : properties.getLinkAddresses()) {
                            if (OWN_IP.equals(address.getAddress().getHostAddress())) {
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
                    public void onLinkPropertiesChanged(Network network,
                            LinkProperties properties) {
                        inspect(network);
                    }

                    @Override
                    public void onUnavailable() {
                        lastState.set("Requested eth1 Ethernet Network unavailable");
                    }
                };

        manager.requestNetwork(request, callback, NETWORK_TIMEOUT_SECONDS * 1000);
        try {
            assertTrue("Timed out acquiring non-restricted eth1 Network; last="
                            + lastState.get(),
                    networkReady.await(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            Network selected = ethernetRef.get();
            assertNotNull("Ethernet Network callback returned no Network", selected);

            InetAddress ownAddress = InetAddress.getByName(OWN_IP);
            try (DatagramSocket socket = new DatagramSocket(null)) {
                selected.bindSocket(socket);
                socket.bind(new InetSocketAddress(ownAddress, 0));
                byte[] payload = "DF-ANDROID-TV-ETHERNET-BIND"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(payload, payload.length,
                        InetAddress.getByName(HOST_IP), 18887));
                Log.i(TAG, "ETHERNET_GATE_PASS network=" + selected
                        + " local=" + socket.getLocalSocketAddress()
                        + " remote=" + HOST_IP + ":18887");
            }

            assertTrue("Selected Network must expose NOT_RESTRICTED",
                    manager.getNetworkCapabilities(selected)
                            .hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED));
        } finally {
            manager.unregisterNetworkCallback(callback);
        }
    }
}
