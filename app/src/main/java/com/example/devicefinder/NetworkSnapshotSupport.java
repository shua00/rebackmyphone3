package com.example.devicefinder;

import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import org.json.JSONObject;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * Stateless policy and fingerprint helpers for the active-network snapshot.
 *
 * System callback registration, snapshot capture, generation publication and scheduling
 * remain owned by TrackingService. This class deliberately contains no lifecycle state.
 */
final class NetworkSnapshotSupport {
    private NetworkSnapshotSupport() {}

    static boolean isNetworkRefreshGenerationChanged(long previous, long current) {
        return previous >= 0L && current >= 0L && current != previous;
    }

    static boolean isInitialNetworkRefreshGeneration(long previous, long current) {
        return previous < 0L && current >= 0L;
    }

    static boolean isNetworkSnapshotComplete(JSONObject snapshot) {
        return snapshot != null && snapshot.optInt("snapshot_complete", 0) == 1;
    }

    static boolean shouldPublishNetworkSnapshot(
            long captureSequence, long latestSequence, boolean snapshotComplete) {
        return snapshotComplete && captureSequence == latestSequence;
    }

    /** VPN is the active logical transport even when its underlay is Wi-Fi or cellular. */
    static String transportForCapabilities(NetworkCapabilities capabilities) {
        if (capabilities == null) return "UNKNOWN";
        return transportForCapabilities(
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
    }

    static String transportForCapabilities(
            boolean vpn, boolean wifi, boolean cellular, boolean ethernet) {
        if (vpn) return "VPN";
        if (wifi) return "WIFI";
        if (cellular) return "MOBILE";
        if (ethernet) return "ETHERNET";
        return "OTHER";
    }

    /** Stable, order-independent key for default-network routing and resolver configuration. */
    static String buildNetworkLinkFingerprint(LinkProperties links) {
        if (links == null) return "UNAVAILABLE";
        List<String> addresses = new ArrayList<>();
        if (links.getLinkAddresses() != null) {
            for (android.net.LinkAddress address : links.getLinkAddresses()) {
                if (address != null) addresses.add(address.toString());
            }
        }
        List<String> routes = new ArrayList<>();
        if (links.getRoutes() != null) {
            for (RouteInfo route : links.getRoutes()) {
                if (route != null) routes.add(route.toString());
            }
        }
        List<String> dns = new ArrayList<>();
        if (links.getDnsServers() != null) {
            for (java.net.InetAddress server : links.getDnsServers()) {
                if (server != null) dns.add(server.getHostAddress());
            }
        }
        String proxy = links.getHttpProxy() == null ? "" : links.getHttpProxy().toString();
        return buildNetworkLinkFingerprint(links.getInterfaceName(), addresses, routes, dns,
                links.getDomains(), links.getMtu(), proxy);
    }

    static String buildNetworkLinkFingerprint(String interfaceName, List<String> addresses,
            List<String> routes, List<String> dns, String domains, int mtu, String proxy) {
        List<String> sortedAddresses = new ArrayList<>(addresses == null
                ? java.util.Collections.<String>emptyList() : addresses);
        List<String> sortedRoutes = new ArrayList<>(routes == null
                ? java.util.Collections.<String>emptyList() : routes);
        List<String> sortedDns = new ArrayList<>(dns == null
                ? java.util.Collections.<String>emptyList() : dns);
        java.util.Collections.sort(sortedAddresses);
        java.util.Collections.sort(sortedRoutes);
        java.util.Collections.sort(sortedDns);
        return String.valueOf(interfaceName) + "|addr=" + sortedAddresses
                + "|routes=" + sortedRoutes + "|dns=" + sortedDns
                + "|domains=" + String.valueOf(domains)
                + "|mtu=" + mtu + "|proxy=" + String.valueOf(proxy);
    }

    private static String buildNetworkCapabilitiesFingerprint(NetworkCapabilities capabilities) {
        if (capabilities == null) return "UNAVAILABLE";
        return "wifi=" + capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                + "|cell=" + capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                + "|ethernet=" + capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                + "|vpn=" + capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                + "|internet=" + capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                + "|validated=" + capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                + "|captive=" + capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
                + "|notMetered=" + capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
    }
}
