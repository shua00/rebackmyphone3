package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class E4MultiPeerHarnessValidationTest {
    @Test
    public void preservesDistinctPeerOrder() {
        List<String> result = E4CrossProcessSessionHarness.validatePeerIds(
                Arrays.asList("e4_receiver", "e4_observer"), "e4_sender");
        assertEquals(Arrays.asList("e4_receiver", "e4_observer"), result);
    }

    @Test
    public void rejectsSinglePeerExplicitMultiPeerRequest() {
        assertThrows(IllegalArgumentException.class, () ->
                E4CrossProcessSessionHarness.validatePeerIds(
                        Collections.singletonList("e4_receiver"), "e4_sender"));
    }

    @Test
    public void rejectsDuplicatePeerIdentity() {
        assertThrows(IllegalArgumentException.class, () ->
                E4CrossProcessSessionHarness.validatePeerIds(
                        Arrays.asList("e4_receiver", "e4_receiver"), "e4_sender"));
    }

    @Test
    public void rejectsSenderAsRecipient() {
        assertThrows(IllegalArgumentException.class, () ->
                E4CrossProcessSessionHarness.validatePeerIds(
                        Arrays.asList("e4_receiver", "e4_sender"), "e4_sender"));
    }

    @Test
    public void rejectsInvalidPeerIdentity() {
        assertThrows(IllegalArgumentException.class, () ->
                E4CrossProcessSessionHarness.validatePeerIds(
                        Arrays.asList("e4_receiver", ""), "e4_sender"));
    }

    @Test
    public void peerReadinessUsesCurrentPathBindingNotCompatibilityCache() {
        assertTrue(E4CrossProcessSessionHarness.isPeerReadinessSatisfied(1, true));
        assertFalse(E4CrossProcessSessionHarness.isPeerReadinessSatisfied(0, true));
        assertFalse(E4CrossProcessSessionHarness.isPeerReadinessSatisfied(1, false));
    }

    @Test
    public void rejectsMoreThanEightRecipients() {
        assertThrows(IllegalArgumentException.class, () ->
                E4CrossProcessSessionHarness.validatePeerIds(
                        Arrays.asList("e4_p1", "e4_p2", "e4_p3", "e4_p4",
                                "e4_p5", "e4_p6", "e4_p7", "e4_p8", "e4_p9"),
                        "e4_sender"));
    }
}
