package com.example.devicefinder;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.provider.Settings;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/**
 * One-Guest-at-a-time readiness contract for the three-role E4 runner.
 * This proves role process startup and an explicitly Wi-Fi-bound local UDP socket only;
 * it does not perform peer discovery, send protocol packets, or assert ACK behavior.
 */
@RunWith(AndroidJUnit4.class)
public final class E4ThreeGuestRoleReadinessTest {
    private static final long TIMEOUT_SECONDS = 40L;

    @Test public void selectedRoleServiceAndWifiNetworkAreReady() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String role = args.getString("e4Role", "");
        Class<?> serviceClass;
        String expectedDevice;
        String expectedPeer;
        String expectedDbPrefix;
        boolean expectedSender;
        if ("sender".equals(role)) {
            serviceClass = E4LocalProcessService.class;
            expectedDevice = "e4_sender";
            expectedPeer = "e4_receiver";
            expectedDbPrefix = "e4_local_";
            expectedSender = true;
        } else if ("receiver".equals(role)) {
            serviceClass = E4RemoteProcessService.class;
            expectedDevice = "e4_receiver";
            expectedPeer = "e4_sender";
            expectedDbPrefix = "e4_remote_";
            expectedSender = false;
        } else if ("observer".equals(role)) {
            serviceClass = E4ObserverProcessService.class;
            expectedDevice = "e4_observer";
            expectedPeer = "e4_sender";
            expectedDbPrefix = "e4_observer_";
            expectedSender = false;
        } else {
            throw new AssertionError("unsupported e4Role: " + role);
        }

        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Intent serviceIntent = new Intent(context, serviceClass);
        assertNotNull("role service must start", context.startService(serviceIntent));
        final CountDownLatch connected = new CountDownLatch(1);
        final Messenger[] service = new Messenger[1];
        ServiceConnection connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                service[0] = new Messenger(binder);
                connected.countDown();
            }
            @Override public void onServiceDisconnected(ComponentName name) {
                service[0] = null;
            }
        };
        assertTrue("role service bind must be accepted",
                context.bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE));
        try {
            assertTrue("role service did not become ready",
                    connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            Bundle info = request(service[0]);
            assertTrue(info.getString("error", ""), info.getBoolean("ok"));
            assertEquals(expectedDevice, info.getString("e4DeviceId"));
            assertEquals(expectedPeer, info.getString("e4PeerId"));
            assertEquals(expectedSender, info.getBoolean("e4IsSender"));
            assertTrue("role service must run in a dedicated process",
                    info.getInt("pid") > 0 && info.getInt("pid") != Process.myPid());
            assertTrue("role service must publish a Service Epoch",
                    !info.getString("serviceEpoch", "").isEmpty());
            assertTrue("role service must use its role-scoped SQLite namespace",
                    info.getString("databasePath", "").contains(expectedDbPrefix));

            WifiBinding wifi = bindWifiNetwork(context);
            String androidId = Settings.Secure.getString(
                    context.getContentResolver(), Settings.Secure.ANDROID_ID);
            assertNotNull(androidId);
            String evidence = "E4_ROLE_READY role=" + role
                    + " peer=" + expectedPeer
                    + " pid=" + info.getInt("pid")
                    + " android_id=" + androidId
                    + " network=" + wifi.networkHandle
                    + " interface=wlan0"
                    + " local=" + wifi.localIpv4;
            Bundle status = new Bundle();
            status.putString("E4_ROLE_READY", evidence);
            InstrumentationRegistry.getInstrumentation().sendStatus(0, status);
            System.out.println(evidence);
        } finally {
            context.unbindService(connection);
            // The service was explicitly startService()'d and intentionally remains alive
            // for the next scenario phase. The host runner force-stops the package at cleanup.
        }
    }

    private static Bundle request(Messenger target) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        final Bundle[] response = new Bundle[1];
        Messenger reply = new Messenger(new Handler(Looper.getMainLooper()) {
            @Override public void handleMessage(Message message) {
                response[0] = message.getData();
                latch.countDown();
            }
        });
        Message message = Message.obtain(null, 1);
        message.replyTo = reply;
        target.send(message);
        assertTrue("role probe request timed out",
                latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return response[0];
    }

    private static WifiBinding bindWifiNetwork(Context context) throws Exception {
        ConnectivityManager connectivity = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        assertNotNull(connectivity);
        List<Network> wifiNetworks = new ArrayList<>();
        for (Network network : connectivity.getAllNetworks()) {
            NetworkCapabilities caps = connectivity.getNetworkCapabilities(network);
            LinkProperties links = connectivity.getLinkProperties(network);
            if (caps != null && links != null
                    && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    && "wlan0".equals(links.getInterfaceName())) {
                wifiNetworks.add(network);
            }
        }
        assertEquals("exactly one Wi-Fi Network bound to wlan0 is required",
                1, wifiNetworks.size());
        Network network = wifiNetworks.get(0);
        LinkProperties links = connectivity.getLinkProperties(network);
        String wlanIp = "";
        for (LinkAddress address : links.getLinkAddresses()) {
            if (address.getAddress() instanceof java.net.Inet4Address) {
                wlanIp = address.getAddress().getHostAddress();
                break;
            }
        }
        assertFalse("wlan0 must expose IPv4", wlanIp.isEmpty());

        InetAddress gateway = null;
        for (RouteInfo route : links.getRoutes()) {
            if (route.hasGateway()
                    && route.getDestination().getPrefixLength() == 0
                    && route.getGateway() instanceof java.net.Inet4Address) {
                gateway = route.getGateway();
                break;
            }
        }
        assertNotNull("Wi-Fi Network must expose a default gateway", gateway);

        try (DatagramSocket socket = new DatagramSocket(null)) {
            network.bindSocket(socket);
            // UDP connect selects a local source address but emits no packet.
            socket.connect(gateway, 9);
            String boundLocal = socket.getLocalAddress().getHostAddress();
            assertEquals("Network.bindSocket must select wlan0's source address",
                    wlanIp, boundLocal);
            return new WifiBinding(network.getNetworkHandle(), boundLocal);
        }
    }

    private static final class WifiBinding {
        final long networkHandle;
        final String localIpv4;
        WifiBinding(long networkHandle, String localIpv4) {
            this.networkHandle = networkHandle;
            this.localIpv4 = localIpv4;
        }
    }
}
