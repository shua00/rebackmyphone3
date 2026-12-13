package com.example.devicefinder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Assigns collision-free receive-only AP discovery ports.
 *
 * The normal UNICAST/ACK listener continues to own UDP/8888. Wildcard AP ingress
 * uses only alternate HELLO destination ports already emitted by the protocol.
 * Each candidate gets a unique port because wildcard sockets cannot safely share
 * one port across multiple unrepresented interfaces on Android/OEM runtimes.
 */
final class LanChatBroadcastIngressPortPolicy {
    private static final int[] ALTERNATE_HELLO_PORTS = {8887, 8889, 8890};

    private LanChatBroadcastIngressPortPolicy() { }

    static Map<String, Integer> assignPorts(List<LanNetworkPath> completeActivePaths) {
        if (completeActivePaths == null || completeActivePaths.isEmpty()) {
            return Collections.emptyMap();
        }
        List<LanNetworkPath> candidates = new ArrayList<>();
        for (LanNetworkPath path : completeActivePaths) {
            if (LanChatBroadcastIngressPolicy.canOpenWildcardIngress(path, completeActivePaths)) {
                candidates.add(path);
            }
        }
        Collections.sort(candidates, Comparator.comparing(LanNetworkPath::diagnosticFingerprint));
        // The complete plan is ordered primary-first. Preserve ingress for an AP-only
        // primary even when more than three disjoint candidates compete for alternate ports.
        if (!completeActivePaths.isEmpty() && completeActivePaths.get(0) != null) {
            String primaryFingerprint = completeActivePaths.get(0).diagnosticFingerprint();
            for (int i = 0; i < candidates.size(); i++) {
                if (primaryFingerprint.equals(candidates.get(i).diagnosticFingerprint())) {
                    LanNetworkPath primary = candidates.remove(i);
                    candidates.add(0, primary);
                    break;
                }
            }
        }
        Map<String, Integer> assigned = new LinkedHashMap<>();
        int count = Math.min(candidates.size(), ALTERNATE_HELLO_PORTS.length);
        for (int i = 0; i < count; i++) {
            assigned.put(candidates.get(i).diagnosticFingerprint(), ALTERNATE_HELLO_PORTS[i]);
        }
        return Collections.unmodifiableMap(assigned);
    }

    static boolean isReservedIngressPort(int port) {
        for (int candidate : ALTERNATE_HELLO_PORTS) {
            if (candidate == port) return true;
        }
        return false;
    }

    static int maximumIngressPaths() {
        return ALTERNATE_HELLO_PORTS.length;
    }
}
