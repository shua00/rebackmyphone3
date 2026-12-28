package com.example.devicefinder;

import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One complete, immutable observation shared by independent LAN consumers.
 * Capture performs one ConnectivityManager Network enumeration and one local-interface
 * enumeration. Chat and file transfer derive their own plans without depending on each other.
 */
public final class LanPathReconcileSnapshot {
    public interface NetworkReader {
        int sdkInt();
        Network[] allNetworks() throws Exception;
        Network activeNetwork() throws Exception;
        NetworkCapabilities capabilities(Network network) throws Exception;
        LinkProperties linkProperties(Network network) throws Exception;
        List<LanNetworkPath> localInterfaceCandidates() throws Exception;
    }

    private final LanPathSet pathSet;
    private final Network preferredWifiNetwork;
    private final String wifiFingerprint;
    private final boolean ambiguousWifiSelection;

    private LanPathReconcileSnapshot(LanPathSet pathSet, Network preferredWifiNetwork,
            String wifiFingerprint, boolean ambiguousWifiSelection) {
        if (pathSet == null || wifiFingerprint == null)
            throw new IllegalArgumentException("A complete LAN path observation is required");
        this.pathSet = pathSet;
        this.preferredWifiNetwork = preferredWifiNetwork;
        this.wifiFingerprint = wifiFingerprint;
        this.ambiguousWifiSelection = ambiguousWifiSelection;
    }

    /** Android adapter shared by TrackingService and the foreground sender. */
    public static LanPathReconcileSnapshot capture(ConnectivityManager manager, int sdkInt)
            throws IOException {
        if (manager == null) throw new IOException("ConnectivityManager unavailable");
        return capture(new NetworkReader() {
            @Override public int sdkInt() { return sdkInt; }
            @Override public Network[] allNetworks() { return manager.getAllNetworks(); }
            @Override public Network activeNetwork() {
                return sdkInt >= 23 ? manager.getActiveNetwork() : null;
            }
            @Override public NetworkCapabilities capabilities(Network network) {
                return manager.getNetworkCapabilities(network);
            }
            @Override public LinkProperties linkProperties(Network network) {
                return manager.getLinkProperties(network);
            }
            @Override public List<LanNetworkPath> localInterfaceCandidates() throws Exception {
                return LanNetworkPath.enumerateLocalInterfaceCandidates();
            }
        });
    }

    public static LanPathReconcileSnapshot capture(NetworkReader reader) throws IOException {
        if (reader == null) throw new IOException("Network reader unavailable");
        if (reader.sdkInt() < 21) throw new IOException("LAN Network binding requires API 21+");

        try {
            Network[] networks = reader.allNetworks();
            if (networks == null) throw new IOException("ConnectivityManager returned no Network snapshot");

            List<LanNetworkPath> wifiPaths = new ArrayList<>();
            List<Network> wifiNetworks = new ArrayList<>();
            Set<String> excludedInterfaces = new HashSet<>();
            Map<Network, LinkProperties> linkSnapshots = new HashMap<>();
            boolean incomplete = false;

            for (Network network : networks) {
                if (network == null) {
                    incomplete = true;
                    continue;
                }
                NetworkCapabilities capabilities = reader.capabilities(network);
                if (capabilities == null) {
                    incomplete = true;
                    continue;
                }
                boolean wifi = LanNetworkPath.isWifiLanNetwork(capabilities);
                boolean excludedTransport = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
                if (!wifi && !excludedTransport) continue;

                LinkProperties links = reader.linkProperties(network);
                linkSnapshots.put(network, links);
                if (excludedTransport) {
                    if (links == null || links.getInterfaceName() == null
                            || links.getInterfaceName().isEmpty()) {
                        incomplete = true;
                    } else {
                        excludedInterfaces.add(links.getInterfaceName());
                    }
                }
                if (!wifi) continue;

                wifiNetworks.add(network);
                if (links == null || links.getInterfaceName() == null
                        || links.getInterfaceName().isEmpty() || links.getLinkAddresses() == null) {
                    incomplete = true;
                    continue;
                }
                boolean foundIpv4 = false;
                for (LinkAddress item : links.getLinkAddresses()) {
                    if (item == null || !(item.getAddress() instanceof java.net.Inet4Address)) continue;
                    java.net.Inet4Address address = (java.net.Inet4Address) item.getAddress();
                    int prefix = item.getPrefixLength();
                    if (!LanNetworkPath.isUsableLanIpv4(address) || prefix < 1 || prefix > 32) continue;
                    wifiPaths.add(LanNetworkPath.fromAndroidNetwork(network,
                            links.getInterfaceName(), address, prefix,
                            computeBroadcastAddress(address, prefix)));
                    foundIpv4 = true;
                }
                if (!foundIpv4) incomplete = true;
            }

            if (incomplete)
                throw new IOException("Incomplete Network topology; refusing partial LAN Path Set");

            // ConnectivityManager.getActiveNetwork() is API 23+. On API 21/22, only
            // a single observed Wi-Fi Network is eligible for deterministic selection.
            Network active = reader.sdkInt() >= 23 ? reader.activeNetwork() : null;
            Network preferred = null;
            boolean ambiguous = false;
            if (!wifiNetworks.isEmpty()) {
                if (active != null && wifiNetworks.contains(active)) {
                    preferred = active;
                } else if (wifiNetworks.size() == 1) {
                    preferred = wifiNetworks.get(0);
                } else {
                    // The topology is complete for Transfer, but Chat must retain its prior
                    // primary rather than guess among multiple non-default Wi-Fi Networks.
                    ambiguous = true;
                }
            }

            List<LanNetworkPath> localCandidates = reader.localInterfaceCandidates();
            if (localCandidates == null) localCandidates = Collections.emptyList();
            LanPathSet paths = LanPathSet.select(wifiPaths, localCandidates, excludedInterfaces);
            String fingerprint = ambiguous ? "UNAVAILABLE" : buildWifiFingerprint(preferred,
                    preferred == null ? null : linkSnapshots.get(preferred));
            if ("UNAVAILABLE".equals(fingerprint) && !ambiguous)
                throw new IOException("Selected Wi-Fi LinkProperties snapshot is incomplete");
            return new LanPathReconcileSnapshot(paths, preferred, fingerprint, ambiguous);
        } catch (IOException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IOException("Unable to capture one complete LAN Path Reconcile Snapshot",
                    failure);
        }
    }

    private static java.net.Inet4Address computeBroadcastAddress(
            java.net.Inet4Address address, int prefix) throws IOException {
        if (prefix < 1 || prefix > 32) throw new IOException("Invalid LAN prefix");
        if (prefix > 30) return null;
        byte[] raw = address.getAddress();
        int value = ((raw[0] & 255) << 24) | ((raw[1] & 255) << 16)
                | ((raw[2] & 255) << 8) | (raw[3] & 255);
        int mask = (int) (0xffffffffL << (32 - prefix));
        int broadcast = (value & mask) | (~mask);
        return (java.net.Inet4Address) java.net.InetAddress.getByAddress(new byte[] {
                (byte) (broadcast >>> 24), (byte) (broadcast >>> 16),
                (byte) (broadcast >>> 8), (byte) broadcast });
    }

    private static String buildWifiFingerprint(Network selected, LinkProperties links) {
        if (selected == null) return "NO_WIFI";
        if (links == null || links.getInterfaceName() == null
                || links.getInterfaceName().isEmpty()
                || links.getLinkAddresses() == null || links.getLinkAddresses().isEmpty())
            return "UNAVAILABLE";
        List<String> addresses = new ArrayList<>();
        for (LinkAddress address : links.getLinkAddresses()) addresses.add(address.toString());
        Collections.sort(addresses);
        List<String> routes = new ArrayList<>();
        List<RouteInfo> linkRoutes = links.getRoutes();
        if (linkRoutes != null) {
            for (RouteInfo route : linkRoutes) routes.add(route.toString());
        }
        Collections.sort(routes);
        return selected.toString() + '|' + links.getInterfaceName() + '|'
                + addresses + '|' + routes;
    }

    public LanPathSet pathSet() { return pathSet; }
    public Network preferredWifiNetwork() { return preferredWifiNetwork; }
    public String wifiFingerprint() { return wifiFingerprint; }
    public boolean hasAmbiguousWifiSelection() { return ambiguousWifiSelection; }
}
