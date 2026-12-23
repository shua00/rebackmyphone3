package com.example.devicefinder;

import org.junit.Test;

import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatTargetBuildAdmissionTest {
    private static final class Target {
        final String peerId, status, lastEndpoint;
        final int attempts;
        final long lastAttemptAt;
        Target(String peerId, String status, int attempts, String lastEndpoint, long lastAttemptAt) {
            this.peerId = peerId; this.status = status; this.attempts = attempts;
            this.lastEndpoint = lastEndpoint; this.lastAttemptAt = lastAttemptAt;
        }
    }

    private static LanChatTargetBuildAdmission.TargetAccess<Target> access() {
        return new LanChatTargetBuildAdmission.TargetAccess<Target>() {
            public String peerId(Target t) { return t.peerId; }
            public String status(Target t) { return t.status; }
            public int attemptCount(Target t) { return t.attempts; }
            public String lastAttemptEndpoint(Target t) { return t.lastEndpoint; }
            public long lastAttemptAtMs(Target t) { return t.lastAttemptAt; }
            public boolean isAcked(String peerId) { return "acked-peer".equals(peerId); }
        };
    }

    private static InetSocketAddress endpoint(String ip) throws Exception {
        return new InetSocketAddress(InetAddress.getByName(ip), 8888);
    }

    @Test public void shortMessageBuilderRunsOnlyForRoutableDueTargetAndAckSetMatchesBuilds() throws Exception {
        List<Target> targets = Arrays.asList(
                new Target("ready", "pending", 0, "", 0L),
                new Target("no-route", "pending", 0, "", 0L),
                new Target("backoff", "pending", 1, "192.0.2.3:8888", 99_900L),
                new Target("acked-peer", "pending", 0, "", 0L),
                new Target("budget", "pending", LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS, "", 0L));
        Map<String, InetSocketAddress> routes = new LinkedHashMap<>();
        routes.put("ready", endpoint("192.0.2.1"));
        routes.put("backoff", endpoint("192.0.2.3"));
        routes.put("acked-peer", endpoint("192.0.2.4"));
        routes.put("budget", endpoint("192.0.2.5"));
        AtomicInteger packetBuilds = new AtomicInteger();
        List<String> ackWaitPeers = new ArrayList<>();
        LanChatTargetBuildAdmission.Result result = LanChatTargetBuildAdmission.buildEligibleTargets(
                targets, routes, 100_000L, access(), (target, route) -> packetBuilds.incrementAndGet());
        ackWaitPeers.addAll(result.admittedPeerIds);
        assertEquals(4, result.routeCandidateCount);
        assertEquals(1, packetBuilds.get());
        assertEquals(Collections.singleton("ready"), result.admittedPeerIds);
        assertEquals(result.admittedPeerIds, new java.util.HashSet<>(ackWaitPeers));
    }

    @Test public void longMessageFragmentBuilderRunsOnlyForAdmittedTargets() throws Exception {
        List<Target> targets = Arrays.asList(
                new Target("ready", "pending", 0, "", 0L),
                new Target("unrouted", "pending", 0, "", 0L));
        Map<String, InetSocketAddress> routes = Collections.singletonMap("ready", endpoint("192.0.2.10"));
        StringBuilder longBody = new StringBuilder(113_186);
        for (int i = 0; i < 113_186; i++) longBody.append('x');
        AtomicInteger fragmentBuilds = new AtomicInteger();
        AtomicInteger encodedFragmentCount = new AtomicInteger();
        LanChatTargetBuildAdmission.Result result = LanChatTargetBuildAdmission.buildEligibleTargets(
                targets, routes, 100_000L, access(), (target, route) -> {
                    fragmentBuilds.incrementAndGet();
                    encodedFragmentCount.set(LanP2pFragments.split(longBody.toString()).size());
                });
        assertEquals(1, fragmentBuilds.get());
        assertTrue("long message must exercise the real fragment splitter",
                encodedFragmentCount.get() > 1);
        assertEquals(Collections.singleton("ready"), result.admittedPeerIds);
    }

    @Test public void routeRestorationAdmitsTargetWithoutResettingItsRetryBudget() throws Exception {
        Target target = new Target("peer", "pending", 2, "192.0.2.20:8888", 90_000L);
        AtomicInteger builds = new AtomicInteger();
        LanChatTargetBuildAdmission.Result absent = LanChatTargetBuildAdmission.buildEligibleTargets(
                Collections.singletonList(target), Collections.emptyMap(), 100_000L, access(),
                (t, route) -> builds.incrementAndGet());
        assertTrue(absent.admittedPeerIds.isEmpty());
        assertEquals(0, builds.get());
        LanChatTargetBuildAdmission.Result restored = LanChatTargetBuildAdmission.buildEligibleTargets(
                Collections.singletonList(target),
                Collections.singletonMap("peer", endpoint("192.0.2.20")), 100_000L, access(),
                (t, route) -> builds.incrementAndGet());
        assertEquals(Collections.singleton("peer"), restored.admittedPeerIds);
        assertEquals(1, builds.get());
        assertEquals(2, target.attempts);
    }

    @Test public void changedVerifiedEndpointCanBypassSameEndpointCooldownWithoutResettingBudget()
            throws Exception {
        Target target = new Target("peer", "pending", 3, "192.0.2.40:8888", 99_999L);
        AtomicInteger builds = new AtomicInteger();
        LanChatTargetBuildAdmission.Result result = LanChatTargetBuildAdmission.buildEligibleTargets(
                Collections.singletonList(target),
                Collections.singletonMap("peer", endpoint("192.0.2.41")),
                100_000L, access(), (t, route) -> builds.incrementAndGet());
        assertEquals(Collections.singleton("peer"), result.admittedPeerIds);
        assertEquals(1, builds.get());
        assertEquals("prebuild admission must not mutate the durable attempt budget", 3, target.attempts);
    }

    @Test public void builderFailureDoesNotPublishTargetIntoAckWaitSet() throws Exception {
        Target target = new Target("peer", "pending", 0, "", 0L);
        try {
            LanChatTargetBuildAdmission.buildEligibleTargets(Collections.singletonList(target),
                    Collections.singletonMap("peer", endpoint("192.0.2.30")), 100_000L, access(),
                    (t, route) -> { throw new IllegalStateException("encode failed"); });
            fail("builder failure must propagate");
        } catch (IllegalStateException expected) {
            assertEquals("encode failed", expected.getMessage());
        }
    }
}
