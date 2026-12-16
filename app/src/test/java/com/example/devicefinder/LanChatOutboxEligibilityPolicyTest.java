package com.example.devicefinder;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class LanChatOutboxEligibilityPolicyTest {
    @Test public void deferredOfflineRowsDoNotConsumeEligibleBatchSlots() {
        List<String> pending = Arrays.asList(
                "offline-01", "offline-02", "offline-03", "offline-04", "offline-05",
                "offline-06", "offline-07", "offline-08", "offline-09", "offline-10",
                "reachable-later");
        List<String> selected = LanChatOutboxEligibilityPolicy.selectEligibleMessageIds(
                pending, new HashSet<>(Collections.singletonList("reachable-later")), 9);
        assertEquals(Collections.singletonList("reachable-later"), selected);
    }

    @Test public void selectionPreservesPendingOrderAndCapsOnlyEligibleRows() {
        List<String> pending = Arrays.asList("a", "deferred", "b", "c", "d", "e");
        HashSet<String> eligible = new HashSet<>(Arrays.asList("a", "b", "c", "d", "e"));
        assertEquals(Arrays.asList("a", "b", "c"),
                LanChatOutboxEligibilityPolicy.selectEligibleMessageIds(pending, eligible, 3));
    }

    @Test public void invalidInputsReturnAnEmptySelection() {
        assertTrue(LanChatOutboxEligibilityPolicy.selectEligibleMessageIds(
                null, Collections.singleton("a"), 9).isEmpty());
        assertTrue(LanChatOutboxEligibilityPolicy.selectEligibleMessageIds(
                Collections.singletonList("a"), null, 9).isEmpty());
        assertTrue(LanChatOutboxEligibilityPolicy.selectEligibleMessageIds(
                Collections.singletonList("a"), Collections.singleton("a"), 0).isEmpty());
    }
}
