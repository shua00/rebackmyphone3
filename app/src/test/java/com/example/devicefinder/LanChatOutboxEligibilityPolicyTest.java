package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class LanChatOutboxEligibilityPolicyTest {

    private static LanChatStore.PendingMessage message(String id, long createdAt, String state) {
        return new LanChatStore.PendingMessage(id, "sender", "body-" + id, createdAt, state, 0);
    }

    private static LanChatStore.Target target(String peer, String status, int attempts,
            String ip, int port, String lastEndpoint, long lastAttemptAt) {
        return new LanChatStore.Target(peer, status, attempts, ip, port, lastEndpoint, lastAttemptAt);
    }

    private static Map<String, List<LanChatStore.Target>> targets(
            String messageId, LanChatStore.Target... values) {
        Map<String, List<LanChatStore.Target>> map = new HashMap<>();
        map.put(messageId, Arrays.asList(values));
        return map;
    }

    @Test
    public void offlineRowsDoNotConsumeNineEligibleSlotsAheadOfReachableMessage() {
        List<LanChatStore.PendingMessage> pending = new ArrayList<>();
        Map<String, List<LanChatStore.Target>> targetMap = new HashMap<>();
        for (int i = 0; i < 50; i++) {
            String id = String.format(java.util.Locale.US, "offline-%02d", i);
            pending.add(message(id, i, "pending"));
            targetMap.put(id, Collections.singletonList(
                    target("offline-peer-" + i, "pending", 0, "192.0.2.10", 8888, "", 0L)));
        }
        pending.add(message("reachable-later", 100L, "pending"));
        targetMap.put("reachable-later", Collections.singletonList(
                target("reachable-peer", "pending", 0, "", 0, "", 0L)));
        Map<String, InetSocketAddress> routes = Collections.singletonMap(
                "reachable-peer", new InetSocketAddress("192.0.2.80", 8888));

        List<LanChatStore.PendingMessage> selected =
                LanChatOutboxEligibilityPolicy.selectEligibleMessages(
                        pending, targetMap, routes, Collections.emptySet(), false, 10_000L, 9);

        assertEquals(1, selected.size());
        assertEquals("reachable-later", selected.get(0).messageId);
    }

    @Test
    public void freshRouteStillRespectsPersistedTargetRetryCooldown() {
        LanChatStore.PendingMessage pending = message("cooldown", 1L, "pending");
        List<LanChatStore.Target> targetRows = Collections.singletonList(
                target("peer-a", "pending", 1, "192.0.2.20", 8888, "192.0.2.20:8888", 9_800L));
        Map<String, InetSocketAddress> routes = Collections.singletonMap(
                "peer-a", new InetSocketAddress("192.0.2.20", 8888));

        assertFalse(LanChatOutboxEligibilityPolicy.isEligible(
                pending, targetRows, routes, Collections.emptySet(), false, 10_000L));
        assertTrue(LanChatOutboxEligibilityPolicy.isEligible(
                pending, targetRows, routes, Collections.emptySet(), false, 10_060L));
    }

    @Test
    public void endpointChangeCanMakeTargetEligibleBeforeOldEndpointCooldownExpires() {
        LanChatStore.PendingMessage pending = message("route-changed", 1L, "pending");
        List<LanChatStore.Target> targetRows = Collections.singletonList(
                target("peer-a", "pending", 3, "192.0.2.20", 8888, "192.0.2.10:8888", 9_999L));
        Map<String, InetSocketAddress> routes = Collections.singletonMap(
                "peer-a", new InetSocketAddress("192.0.2.20", 8888));

        assertTrue(LanChatOutboxEligibilityPolicy.isEligible(
                pending, targetRows, routes, Collections.emptySet(), false, 10_000L));
    }

    @Test
    public void dueDirectedProbeCanMakeTargetEligibleWithoutFreshRoute() {
        LanChatStore.PendingMessage pending = message("probe-due", 1L, "pending");
        List<LanChatStore.Target> targetRows = Collections.singletonList(
                target("peer-a", "pending", 2, "192.0.2.30", 8888, "192.0.2.30:8888", 9_000L));

        assertTrue(LanChatOutboxEligibilityPolicy.isEligible(
                pending, targetRows, Collections.emptyMap(),
                Collections.singleton("peer-a"), false, 10_000L));
        assertFalse(LanChatOutboxEligibilityPolicy.isEligible(
                pending, targetRows, Collections.emptyMap(),
                Collections.singleton("other-peer"), false, 10_000L));
    }

    @Test
    public void peerScopedRecoveryOnlyMakesTheRecoveredPeerProbeDue() {
        LanChatStore.PendingMessage peerA = message("peer-a-message", 1L, "pending");
        LanChatStore.PendingMessage peerB = message("peer-b-message", 2L, "pending");
        Map<String, List<LanChatStore.Target>> targetMap = new HashMap<>();
        targetMap.put("peer-a-message", Collections.singletonList(
                target("peer-a", "pending", 1, "192.0.2.41", 8888, "", 0L)));
        targetMap.put("peer-b-message", Collections.singletonList(
                target("peer-b", "pending", 1, "192.0.2.42", 8888, "", 0L)));
        Set<String> recoveredPeerA = Collections.singleton("peer-a");

        List<LanChatStore.PendingMessage> selected =
                LanChatOutboxEligibilityPolicy.selectEligibleMessages(
                        Arrays.asList(peerA, peerB), targetMap, Collections.emptyMap(),
                        recoveredPeerA, false, 10_000L, 9);

        assertEquals(1, selected.size());
        assertEquals("peer-a-message", selected.get(0).messageId);
    }

    @Test
    public void discoveryOnlyMessagesRequireGlobalDiscoveryScopeAndWaitingPeersNeverReopen() {
        LanChatStore.PendingMessage discovery = message("discovery", 1L, "discovery_pending");
        LanChatStore.PendingMessage frozen = message("frozen", 2L, "waiting_peers");

        assertFalse(LanChatOutboxEligibilityPolicy.isEligible(discovery,
                Collections.emptyList(), Collections.emptyMap(), Collections.emptySet(),
                false, 10_000L));
        assertTrue(LanChatOutboxEligibilityPolicy.isEligible(discovery,
                Collections.emptyList(), Collections.emptyMap(), Collections.emptySet(),
                true, 10_000L));
        assertFalse(LanChatOutboxEligibilityPolicy.isEligible(frozen,
                Collections.emptyList(), Collections.emptyMap(), Collections.emptySet(),
                true, 10_000L));
    }

    @Test
    public void ackedAndExhaustedTargetsCannotMakeMessageEligible() {
        LanChatStore.PendingMessage pending = message("terminal-targets", 1L, "pending");
        List<LanChatStore.Target> targetRows = Arrays.asList(
                target("acked-peer", "acked", 1, "", 0, "", 0L),
                target("exhausted-peer", "pending", LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                        "192.0.2.50", 8888, "", 0L));
        Map<String, InetSocketAddress> routes = Collections.singletonMap(
                "exhausted-peer", new InetSocketAddress("192.0.2.50", 8888));

        assertFalse(LanChatOutboxEligibilityPolicy.isEligible(
                pending, targetRows, routes, Collections.singleton("exhausted-peer"),
                false, 10_000L));
    }

    @Test
    public void selectionPreservesPendingOrderAndCapsOnlyEligibleRows() {
        List<LanChatStore.PendingMessage> pending = new ArrayList<>();
        Map<String, List<LanChatStore.Target>> targetMap = new HashMap<>();
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        for (int i = 0; i < 12; i++) {
            String id = "message-" + i;
            String peer = "peer-" + i;
            pending.add(message(id, i, "pending"));
            targetMap.put(id, Collections.singletonList(target(peer, "pending", 0, "", 0, "", 0L)));
            routes.put(peer, new InetSocketAddress("192.0.2." + (60 + i), 8888));
        }

        List<LanChatStore.PendingMessage> selected =
                LanChatOutboxEligibilityPolicy.selectEligibleMessages(
                        pending, targetMap, routes, Collections.emptySet(), false, 10_000L, 9);

        assertEquals(9, selected.size());
        for (int i = 0; i < 9; i++) assertEquals("message-" + i, selected.get(i).messageId);
    }

    @Test
    public void invalidInputsReturnAnEmptySelection() {
        assertTrue(LanChatOutboxEligibilityPolicy.selectEligibleMessages(
                null, Collections.emptyMap(), Collections.emptyMap(),
                Collections.emptySet(), false, 1L, 9).isEmpty());
        assertTrue(LanChatOutboxEligibilityPolicy.selectEligibleMessages(
                Collections.emptyList(), null, Collections.emptyMap(),
                Collections.emptySet(), false, 1L, 9).isEmpty());
        assertTrue(LanChatOutboxEligibilityPolicy.selectEligibleMessages(
                Collections.emptyList(), Collections.emptyMap(), Collections.emptyMap(),
                Collections.emptySet(), false, 1L, 0).isEmpty());
    }
}
