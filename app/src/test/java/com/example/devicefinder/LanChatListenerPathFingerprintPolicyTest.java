package com.example.devicefinder;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LanChatListenerPathFingerprintPolicyTest {
    @Test
    public void unavailablePathSentinelsDoNotRequireIngressLease() {
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresIngressLease(null));
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresIngressLease(""));
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresIngressLease("   "));
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresIngressLease("NO_WIFI"));
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresIngressLease("ERROR"));
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresIngressLease("UNAVAILABLE"));
    }

    @Test
    public void realPathFingerprintRequiresIngressLease() {
        assertTrue(LanChatListenerPathFingerprintPolicy.requiresIngressLease(
                "100|wlan0|192.168.1.83/24"));
    }
    @Test
    public void snapshotOnlyChangeRequiresRebindingEvenWhenPathGenerationSurvives() {
        assertTrue(LanChatListenerPathFingerprintPolicy.requiresSnapshotRebind(
                true, true,
                "wifi|wlan0|192.168.1.133/24",
                "wifi|wlan0|192.168.1.133/24|link-revision-2"));
    }

    @Test
    public void unchangedSnapshotDoesNotCauseListenerChurn() {
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresSnapshotRebind(
                true, true, "path-a|192.168.1.10/24", "path-a|192.168.1.10/24"));
    }

    @Test
    public void retiredGenerationIsHandledByRetirementNotSnapshotRebind() {
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresSnapshotRebind(
                true, false, "path-a|192.168.1.10/24", "path-a|192.168.1.20/24"));
    }

    @Test
    public void missingListenerDoesNotTriggerSnapshotRebind() {
        assertFalse(LanChatListenerPathFingerprintPolicy.requiresSnapshotRebind(
                false, true, null, "path-a|192.168.1.20/24"));
    }

}
