package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.IpPrefix;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.util.ReflectionHelpers;

import java.net.InetAddress;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NetworkSnapshotProviderTest {
    private static final Network NETWORK = ShadowNetworkFactory.network(7101);

    private static final class FakeReader implements NetworkSnapshotProvider.NetworkReader {
        int sdk = 34;
        boolean cm = true;
        Network active = NETWORK;
        NetworkCapabilities caps = NetworkSnapshotProviderTest.capabilities(true, true, false, false);
        LinkProperties links = defaultLinks();

        private static LinkProperties defaultLinks() {
            try {
                return NetworkSnapshotProviderTest.links("wlan0", "192.168.1.42", "192.168.1.1");
            } catch (Exception e) {
                throw new IllegalStateException("Unable to create fake LinkProperties", e);
            }
        }
        boolean connected = true;
        int type = ConnectivityManager.TYPE_WIFI;
        String wifiIdentity = "legacy-wifi|1";
        String wifiIp = "192.168.1.99";
        @Override public int sdkInt() { return sdk; }
        @Override public boolean hasConnectivityManager() { return cm; }
        @Override public Network activeNetwork() { return active; }
        @Override public NetworkCapabilities capabilities(Network n) { return caps; }
        @Override public LinkProperties linkProperties(Network n) { return links; }
        @Override public boolean legacyConnected() { return connected; }
        @Override public int legacyType() { return type; }
        @Override public String legacyWifiRouteIdentity(Context c) { return wifiIdentity; }
        @Override public String legacyWifiLocalIp(Context c) { return wifiIp; }
    }

    @Test public void vpnIsLogicalTransportAndUsesOnlyActiveNetworkLinkProperties() throws Exception {
        FakeReader r = new FakeReader();
        r.caps = NetworkSnapshotProviderTest.capabilities(true, true, false, true);
        r.links = links("tun0", "10.8.0.2", "10.8.0.1");
        NetworkSnapshotProvider.Snapshot s =
                NetworkSnapshotProvider.capture(RuntimeEnvironment.getApplication(), r);
        assertEquals("VPN", s.getTransport());
        assertEquals("10.8.0.2", s.getLocalIp());
        assertEquals("tun0", s.getInterfaceName());
        assertEquals("10.8.0.1", s.getGatewayIp());
        assertTrue(s.isComplete());
    }

    @Test public void api23PlusNeverFillsDefaultNetworkIpv4FromAnotherInterface() throws Exception {
        FakeReader r = new FakeReader();
        r.links = links("tun0", null, null);
        r.wifiIp = "192.168.1.99";
        NetworkSnapshotProvider.Snapshot s =
                NetworkSnapshotProvider.capture(RuntimeEnvironment.getApplication(), r);
        assertEquals("", s.getLocalIp());
        assertEquals("", s.getSubnetPrefix());
        assertTrue("IPv6-only/no-IPv4 LinkProperties can still be a complete observation",
                s.isComplete());
    }

    @Test public void missingCapabilitiesOrLinkPropertiesMakesActiveSnapshotIncomplete() throws Exception {
        FakeReader r = new FakeReader();
        r.caps = null;
        assertFalse(NetworkSnapshotProvider.capture(RuntimeEnvironment.getApplication(), r).isComplete());
        r.caps = NetworkSnapshotProviderTest.capabilities(true, false, false, false);
        r.links = null;
        assertFalse(NetworkSnapshotProvider.capture(RuntimeEnvironment.getApplication(), r).isComplete());
    }

    @Test public void api21MobileDoesNotBorrowConnectedWifiAddress() throws Exception {
        FakeReader r = new FakeReader();
        r.sdk = 21;
        r.active = null;
        r.caps = null;
        r.links = null;
        r.type = ConnectivityManager.TYPE_MOBILE;
        r.wifiIp = "192.168.1.99";
        NetworkSnapshotProvider.Snapshot s =
                NetworkSnapshotProvider.capture(RuntimeEnvironment.getApplication(), r);
        assertEquals("MOBILE", s.getTransport());
        assertEquals("", s.getLocalIp());
        assertFalse("do not publish a connected legacy mobile snapshot without a bound address",
                s.isComplete());
    }

    @Test public void api21WifiUsesOnlyWifiDhcpAddressAndRouteIdentity() throws Exception {
        FakeReader r = new FakeReader();
        r.sdk = 22;
        r.active = null;
        r.caps = null;
        r.links = null;
        r.type = ConnectivityManager.TYPE_WIFI;
        r.wifiIp = "192.168.1.88";
        NetworkSnapshotProvider.Snapshot s =
                NetworkSnapshotProvider.capture(RuntimeEnvironment.getApplication(), r);
        assertEquals("WIFI", s.getTransport());
        assertEquals("192.168.1.88", s.getLocalIp());
        assertTrue(s.isComplete());
        r.wifiIdentity = "";
        assertFalse(NetworkSnapshotProvider.capture(RuntimeEnvironment.getApplication(), r).isComplete());
    }

    @Test public void staleOrIncompleteCaptureCannotPublish() {
        assertTrue(NetworkSnapshotProvider.shouldPublishNetworkSnapshot(9, 9, true));
        assertFalse(NetworkSnapshotProvider.shouldPublishNetworkSnapshot(8, 9, true));
        assertFalse(NetworkSnapshotProvider.shouldPublishNetworkSnapshot(9, 9, false));
    }

    private static NetworkCapabilities capabilities(boolean wifi, boolean cellular,
            boolean ethernet, boolean vpn) {
        NetworkCapabilities c = new NetworkCapabilities();
        if (wifi) ReflectionHelpers.callInstanceMethod(c, "addTransportType", ReflectionHelpers.ClassParameter.from(int.class, NetworkCapabilities.TRANSPORT_WIFI));
        if (cellular) ReflectionHelpers.callInstanceMethod(c, "addTransportType", ReflectionHelpers.ClassParameter.from(int.class, NetworkCapabilities.TRANSPORT_CELLULAR));
        if (ethernet) ReflectionHelpers.callInstanceMethod(c, "addTransportType", ReflectionHelpers.ClassParameter.from(int.class, NetworkCapabilities.TRANSPORT_ETHERNET));
        if (vpn) ReflectionHelpers.callInstanceMethod(c, "addTransportType", ReflectionHelpers.ClassParameter.from(int.class, NetworkCapabilities.TRANSPORT_VPN));
        ReflectionHelpers.callInstanceMethod(c, "addCapability", ReflectionHelpers.ClassParameter.from(int.class, NetworkCapabilities.NET_CAPABILITY_INTERNET));
        return c;
    }

    private static LinkProperties links(String iface, String ip, String gateway) throws Exception {
        LinkProperties p = new LinkProperties();
        p.setInterfaceName(iface);
        if (ip != null) {
            LinkAddress address = ReflectionHelpers.callConstructor(LinkAddress.class,
                    ReflectionHelpers.ClassParameter.from(InetAddress.class, InetAddress.getByName(ip)),
                    ReflectionHelpers.ClassParameter.from(int.class, 24));
            ReflectionHelpers.callInstanceMethod(p, "addLinkAddress",
                    ReflectionHelpers.ClassParameter.from(LinkAddress.class, address));
        }
        if (gateway != null) {
            IpPrefix destination = ReflectionHelpers.callConstructor(IpPrefix.class,
                    ReflectionHelpers.ClassParameter.from(InetAddress.class, InetAddress.getByName("0.0.0.0")),
                    ReflectionHelpers.ClassParameter.from(int.class, 0));
            RouteInfo route = ReflectionHelpers.callConstructor(RouteInfo.class,
                    ReflectionHelpers.ClassParameter.from(IpPrefix.class, destination),
                    ReflectionHelpers.ClassParameter.from(InetAddress.class, InetAddress.getByName(gateway)),
                    ReflectionHelpers.ClassParameter.from(String.class, iface));
            ReflectionHelpers.callInstanceMethod(p, "addRoute",
                    ReflectionHelpers.ClassParameter.from(RouteInfo.class, route));
        }
        return p;
    }

    private static final class ShadowNetworkFactory {
        static Network network(int id) {
            return ReflectionHelpers.callConstructor(Network.class,
                    ReflectionHelpers.ClassParameter.from(int.class, id));
        }
    }
}
