package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.RouteInfo;
import android.os.Build;
import android.net.wifi.DhcpInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import org.json.JSONObject;

import java.net.Inet4Address;
import java.util.ArrayList;
import java.util.List;

/**
 * Android platform adapter for capturing one coherent default-network observation.
 *
 * It owns no callbacks, threads, timers, generation counters or mutable lifecycle state.
 * TrackingService remains responsible for capture ordering, publication and scheduling.
 */
final class NetworkSnapshotProvider {
    private NetworkSnapshotProvider() {}

    static Snapshot capture(Context context) throws Exception {
        ConnectivityManager cm = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network active = null;
        NetworkCapabilities caps = null;
        LinkProperties links = null;
        NetworkInfo legacyInfo = cm == null ? null : cm.getActiveNetworkInfo();
        if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            active = cm.getActiveNetwork();
            if (active != null) {
                caps = cm.getNetworkCapabilities(active);
                links = cm.getLinkProperties(active);
            }
        }

        String transport = "OFFLINE";
        if (caps != null) {
            transport = transportForCapabilities(caps);
        } else if (legacyInfo != null && legacyInfo.isConnected()) {
            if (legacyInfo.getType() == ConnectivityManager.TYPE_WIFI) transport = "WIFI";
            else if (legacyInfo.getType() == ConnectivityManager.TYPE_MOBILE) transport = "MOBILE";
            else transport = "OTHER";
        }

        String localIp = "";
        String subnetPrefix = "";
        String interfaceName = "";
        String gatewayIp = "";
        if (links != null) {
            interfaceName = links.getInterfaceName() != null ? links.getInterfaceName() : "";
            try {
                List<RouteInfo> routes = links.getRoutes();
                if (routes != null) {
                    for (RouteInfo route : routes) {
                        if (route != null && route.isDefaultRoute()
                                && route.getGateway() instanceof Inet4Address) {
                            gatewayIp = route.getGateway().getHostAddress();
                            if (gatewayIp != null && !gatewayIp.isEmpty()) break;
                        }
                    }
                }
            } catch (Exception ignored) {}
            List<LinkAddress> addresses = links.getLinkAddresses();
            if (addresses != null) {
                for (LinkAddress address : addresses) {
                    if (address == null || !(address.getAddress() instanceof Inet4Address)) continue;
                    String candidate = address.getAddress().getHostAddress();
                    if (candidate == null || candidate.startsWith("127.")
                            || candidate.startsWith("169.254.")) continue;
                    localIp = candidate;
                    subnetPrefix = candidate + "/" + address.getPrefixLength();
                    break;
                }
            }
        }

        // API 23+ has the active Network's authoritative LinkProperties. Never fill
        // an IPv4 hole from an unrelated interface (for example Wi-Fi under a VPN).
        // Only API 21-22 need the legacy process-wide address fallback.
        if (localIp.isEmpty() && Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            String fallbackIp = DeviceInfoUtils.getLocalIpAddress();
            if (fallbackIp != null && !fallbackIp.isEmpty()) localIp = fallbackIp;
        }

        boolean hasInternet = caps != null
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        boolean validated = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && caps != null
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        String networkIdentity = active != null ? active.toString() : "";
        String legacyWifiIdentity = "";
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M && "WIFI".equals(transport)) {
            legacyWifiIdentity = buildLegacyWifiRouteIdentity(context);
            if (!legacyWifiIdentity.isEmpty()) networkIdentity = legacyWifiIdentity;
        }

        // Never publish a generation from a partial system snapshot. On API 23+ an
        // active Network needs both capabilities and LinkProperties; on API 21-22 a
        // connected legacy network needs its route identity (Wi-Fi) or local address.
        boolean complete;
        if (cm == null) {
            complete = false;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            complete = active == null
                    ? legacyInfo == null || !legacyInfo.isConnected()
                    : caps != null && links != null;
        } else if (legacyInfo == null || !legacyInfo.isConnected()) {
            complete = true;
        } else if ("WIFI".equals(transport)) {
            complete = !legacyWifiIdentity.isEmpty();
        } else {
            complete = !localIp.isEmpty();
        }

        String linkFingerprint = buildNetworkLinkFingerprint(links);
        String capabilitiesFingerprint = buildNetworkCapabilitiesFingerprint(caps);
        String signature = networkIdentity + "|" + transport + "|" + localIp + "|" + subnetPrefix
                + "|" + interfaceName + "|" + gatewayIp + "|" + hasInternet + "|" + validated
                + "|" + capabilitiesFingerprint + "|" + linkFingerprint;
        String subtype = "MOBILE".equals(transport)
                ? "cellular" : transport.toLowerCase(java.util.Locale.US);
        return new Snapshot(transport, localIp, subnetPrefix, interfaceName, gatewayIp,
                hasInternet, validated, complete, subtype, signature);
    }

    private static String buildLegacyWifiRouteIdentity(Context context) {
        try {
            WifiManager wifiManager = (WifiManager)
                    context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) return "";
            WifiInfo info = wifiManager.getConnectionInfo();
            DhcpInfo dhcp = wifiManager.getDhcpInfo();
            if (info == null || dhcp == null || dhcp.ipAddress == 0) return "";
            String bssid = info.getBSSID() != null ? info.getBSSID() : "";
            return "legacy-wifi|" + info.getNetworkId() + "|" + bssid + "|"
                    + dhcp.ipAddress + "|" + dhcp.netmask + "|" + dhcp.gateway;
        } catch (Exception unavailable) {
            return "";
        }
    }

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
            for (LinkAddress address : links.getLinkAddresses()) {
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

    static String buildNetworkCapabilitiesFingerprint(NetworkCapabilities capabilities) {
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

    /** Immutable observation facts; generation/publication remain outside this value. */
    static final class Snapshot {
        private final String transport;
        private final String localIp;
        private final String subnetPrefix;
        private final String interfaceName;
        private final String gatewayIp;
        private final boolean hasInternet;
        private final boolean validated;
        private final boolean complete;
        private final String networkSubtype;
        private final String signature;

        Snapshot(String transport, String localIp, String subnetPrefix, String interfaceName,
                String gatewayIp, boolean hasInternet, boolean validated, boolean complete,
                String networkSubtype, String signature) {
            this.transport = transport == null ? "UNKNOWN" : transport;
            this.localIp = localIp == null ? "" : localIp;
            this.subnetPrefix = subnetPrefix == null ? "" : subnetPrefix;
            this.interfaceName = interfaceName == null ? "" : interfaceName;
            this.gatewayIp = gatewayIp == null ? "" : gatewayIp;
            this.hasInternet = hasInternet;
            this.validated = validated;
            this.complete = complete;
            this.networkSubtype = networkSubtype == null ? "unknown" : networkSubtype;
            this.signature = signature == null ? "" : signature;
        }

        String getTransport() { return transport; }
        String getLocalIp() { return localIp; }
        String getSubnetPrefix() { return subnetPrefix; }
        String getInterfaceName() { return interfaceName; }
        String getGatewayIp() { return gatewayIp; }
        boolean hasInternet() { return hasInternet; }
        boolean isValidated() { return validated; }
        boolean isComplete() { return complete; }
        String getNetworkSubtype() { return networkSubtype; }
        String getSignature() { return signature; }
    }
}
