package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class LanPathLifecycleCapacityAtomicityAuditTest {
    private static LanNetworkPath path(String name) throws Exception {
        return LanNetworkPath.localInterfaceCandidate(name,
                (Inet4Address) InetAddress.getByName("192.168.1.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.1.255"));
    }

    private static List<LanNetworkPath> paths(int count) throws Exception {
        List<LanNetworkPath> result = new ArrayList<>();
        for (int i = 0; i < count; i++) result.add(path("if" + i));
        return result;
    }

    @Test public void replacingOneRetainedIdentityAtCapacityFailsBeforeAnyMutation()
            throws Exception {
        LanPathLifecycle lifecycle = new LanPathLifecycle("u21-capacity-epoch");
        List<LanNetworkPath> initialPaths =
                paths(LanPathGenerationRegistry.MAX_TRACKED_PATHS);
        LanPathLifecycle.Snapshot before =
                lifecycle.reconcileCompletePlan(initialPaths).current;
        assertEquals(LanPathGenerationRegistry.MAX_TRACKED_PATHS,
                lifecycle.trackedPathCount());

        List<LanNetworkPath> overLimitPlan = new ArrayList<>(
                initialPaths.subList(0, initialPaths.size() - 1));
        LanNetworkPath newIdentity = path("if-overflow");
        overLimitPlan.add(newIdentity);

        try {
            lifecycle.reconcileCompletePlan(overLimitPlan);
            fail("a new identity beyond the retained per-service cap must fail closed");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("limit"));
        }

        assertSame("the published complete snapshot must remain untouched",
                before, lifecycle.currentSnapshot());
        assertEquals(1L, lifecycle.currentSnapshot().revision());
        assertEquals(LanPathGenerationRegistry.MAX_TRACKED_PATHS,
                lifecycle.trackedPathCount());
        assertNull("the rejected identity must not be partially allocated",
                lifecycle.versionFor(newIdentity.identity()));
        for (LanNetworkPath original : initialPaths) {
            LanPathVersion version = before.versionFor(original.identity());
            assertNotNull(version);
            assertTrue("existing PathVersion must remain current after rejected plan",
                    lifecycle.isCurrent(version));
        }
    }

    @Test public void oversizedInitialPlanLeavesLifecycleCompletelyUninitialized()
            throws Exception {
        LanPathLifecycle lifecycle = new LanPathLifecycle("u21-initial-capacity-epoch");
        List<LanNetworkPath> tooMany =
                paths(LanPathGenerationRegistry.MAX_TRACKED_PATHS + 1);
        try {
            lifecycle.reconcileCompletePlan(tooMany);
            fail("initial plan above the cap must fail closed");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("limit"));
        }
        assertNull(lifecycle.currentSnapshot());
        assertEquals(0, lifecycle.trackedPathCount());
    }
}
