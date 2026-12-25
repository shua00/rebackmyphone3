package com.example.devicefinder;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.Collections;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanHotspotInterfaceRegistryTest {
    @Test public void acceptsOnlyActiveTetherSnapshotAndReplacesItAtomically() {
        LanHotspotInterfaceRegistry registry = new LanHotspotInterfaceRegistry();
        assertFalse(registry.updateFromTetherState(new Intent("unrelated")));
        assertTrue(registry.snapshot().isEmpty());
        Intent active = new Intent(LanHotspotInterfaceRegistry.ACTION_TETHER_STATE_CHANGED)
                .putExtra("activeArray", new String[]{"ap0", "rndis0", "", null});
        assertTrue(registry.updateFromTetherState(active));
        assertEquals(2, registry.snapshot().size());
        assertTrue(registry.snapshot().contains("ap0"));
        assertTrue(registry.snapshot().contains("rndis0"));
        try {
            registry.snapshot().clear();
            fail("published tether snapshot must be immutable");
        } catch (UnsupportedOperationException expected) { }
        Intent stopped = new Intent(LanHotspotInterfaceRegistry.ACTION_TETHER_STATE_CHANGED)
                .putExtra("activeArray", new String[0]);
        assertTrue(registry.updateFromTetherState(stopped));
        assertTrue(registry.snapshot().isEmpty());
    }

    @Test public void missingActiveArrayFailsClosed() {
        LanHotspotInterfaceRegistry registry = new LanHotspotInterfaceRegistry();
        registry.updateFromTetherState(new Intent(LanHotspotInterfaceRegistry.ACTION_TETHER_STATE_CHANGED)
                .putExtra("activeArray", new String[]{"ap0"}));
        assertTrue(registry.updateFromTetherState(
                new Intent(LanHotspotInterfaceRegistry.ACTION_TETHER_STATE_CHANGED)));
        assertEquals(Collections.emptySet(), registry.snapshot());
    }
}
