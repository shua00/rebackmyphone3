package com.example.devicefinder;

import java.net.Inet4Address;

/** Shared validation for transport-neutral LAN path observations. */
public final class LanPathValidator {
    private LanPathValidator() { }

    public static boolean isCompleteAndroidNetworkPath(LanNetworkPath path) {
        return path != null
                && path.kind == LanNetworkPath.Kind.ANDROID_NETWORK
                && path.network != null
                && path.interfaceName != null && !path.interfaceName.isEmpty()
                && LanNetworkPath.isUsableLanIpv4(path.localAddress)
                && path.prefixLength >= 1 && path.prefixLength <= 32;
    }

    public static boolean isCompleteLocalInterfaceCandidate(LanNetworkPath path) {
        if (path == null || path.kind != LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE
                || path.network != null || path.interfaceName == null || path.interfaceName.isEmpty()
                || !LanNetworkPath.isUsableLanIpv4(path.localAddress)
                || path.prefixLength < 1 || path.prefixLength > 30) return false;
        Inet4Address expected = broadcast(path.localAddress, path.prefixLength);
        return expected != null && expected.equals(path.broadcastAddress);
    }

    private static Inet4Address broadcast(Inet4Address address, int prefix) {
        try {
            byte[] raw = address.getAddress();
            int value = ((raw[0] & 255) << 24) | ((raw[1] & 255) << 16)
                    | ((raw[2] & 255) << 8) | (raw[3] & 255);
            int mask = (int) (0xffffffffL << (32 - prefix));
            int result = (value & mask) | (~mask);
            return (Inet4Address) java.net.InetAddress.getByAddress(new byte[] {
                    (byte) (result >>> 24), (byte) (result >>> 16),
                    (byte) (result >>> 8), (byte) result });
        } catch (Exception invalid) {
            return null;
        }
    }
}
