package com.example.devicefinder;

import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;

import java.net.Inet4Address;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Suppresses NetworkCallback notifications that cannot change the current LAN Path Set.
 *
 * This is a semantic event filter, not a timer or polling mechanism. It only compares the
 * fields consumed by LanNetworkPath: Wi-Fi-vs-VPN membership, interface name, IPv4 address
 * and prefix. DNS, validation, signal-strength and unrelated capabilities do not cause a
 * local-interface enumeration. onAvailable/onLost remain authoritative refresh events.
 */
public final class LanNetworkEventFilter {
    private static final int MAX_TRACKED_NETWORKS = 32;

    private final Map<Network, Boolean> wifiLanMembership = new LinkedHashMap<>();
    private final Map<Network, String> linkSnapshots = new LinkedHashMap<>();

    /**
     * Records a newly available Wi-Fi callback Network. Repeated onAvailable notifications
     * for the same still-member Network must not erase its LinkProperties baseline or trigger
     * another full LAN Path Set enumeration.
     *
     * @return true only for a new/re-entering Network membership that needs reconciliation.
     */
    public synchronized boolean onAvailable(Network network) {
        if (network == null) return false;
        // The callback is registered for Wi-Fi transport. A later capabilities event can
        // correct this to false if the Network is actually a VPN overlay.
        Boolean previous = wifiLanMembership.put(network, Boolean.TRUE);
        boolean changed = previous == null || !previous.booleanValue();
        if (changed) linkSnapshots.remove(network);
        trim(wifiLanMembership, network);
        return changed;
    }

    public synchronized void onLost(Network network) {
        if (network == null) return;
        wifiLanMembership.remove(network);
        linkSnapshots.remove(network);
    }

    /** True only when Wi-Fi LAN membership is new or changed. */
    public synchronized boolean shouldRefreshForCapabilities(
            Network network, NetworkCapabilities capabilities) {
        if (network == null || capabilities == null) return true;
        return shouldRefreshForWifiLanMembership(
                network, LanNetworkPath.isWifiLanNetwork(capabilities));
    }

    synchronized boolean shouldRefreshForWifiLanMembership(Network network, boolean current) {
        if (network == null) return true;
        Boolean previous = wifiLanMembership.put(network, current);
        trim(wifiLanMembership, network);
        return previous == null ? current : previous.booleanValue() != current;
    }

    /**
     * True only when a member Wi-Fi LAN Network's path-relevant LinkProperties changed.
     * Once capabilities exclude a Network (for example a VPN overlay), its link updates
     * cannot affect the LAN Path Set and must not trigger interface enumeration.
     */
    public synchronized boolean shouldRefreshForLinkProperties(
            Network network, LinkProperties properties) {
        if (network == null) return true;
        if (Boolean.FALSE.equals(wifiLanMembership.get(network))) return false;
        if (properties == null) return true;
        return shouldRefreshForLinkSnapshot(network, linkSnapshot(properties));
    }

    synchronized boolean shouldRefreshForLinkSnapshot(Network network, String current) {
        if (network == null) return true;
        if (Boolean.FALSE.equals(wifiLanMembership.get(network))) return false;
        if (current == null) return true;
        String previous = linkSnapshots.put(network, current);
        trim(linkSnapshots, network);
        return previous == null || !previous.equals(current);
    }

    private static String linkSnapshot(LinkProperties properties) {
        List<String> addresses = new ArrayList<>();
        List<LinkAddress> linkAddresses = properties.getLinkAddresses();
        if (linkAddresses != null) {
            for (LinkAddress linkAddress : linkAddresses) {
                if (linkAddress == null || !(linkAddress.getAddress() instanceof Inet4Address))
                    continue;
                Inet4Address address = (Inet4Address) linkAddress.getAddress();
                if (!LanNetworkPath.isUsableLanIpv4(address)) continue;
                addresses.add(address.getHostAddress() + "/" + linkAddress.getPrefixLength());
            }
        }
        Collections.sort(addresses);
        StringBuilder joined = new StringBuilder();
        for (String address : addresses) {
            if (joined.length() > 0) joined.append(',');
            joined.append(address);
        }
        return String.valueOf(properties.getInterfaceName()) + "|" + joined;
    }

    private static <T> void trim(Map<Network, T> values, Network keep) {
        while (values.size() > MAX_TRACKED_NETWORKS) {
            Network remove = null;
            for (Network candidate : values.keySet()) {
                if (!candidate.equals(keep)) {
                    remove = candidate;
                    break;
                }
            }
            if (remove == null) return;
            values.remove(remove);
        }
    }

    synchronized int trackedNetworkCountForTest() {
        return Math.max(wifiLanMembership.size(), linkSnapshots.size());
    }
}
