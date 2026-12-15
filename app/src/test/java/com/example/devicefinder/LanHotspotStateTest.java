package com.example.devicefinder;

import static org.junit.Assert.assertEquals;

import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanHotspotStateTest {
    @Test public void mapsAllKnownPlatformSoftApStates() {
        assertEquals(LanHotspotState.DISABLING, LanHotspotState.fromPlatformState(10));
        assertEquals(LanHotspotState.DISABLED, LanHotspotState.fromPlatformState(11));
        assertEquals(LanHotspotState.ENABLING, LanHotspotState.fromPlatformState(12));
        assertEquals(LanHotspotState.ENABLED, LanHotspotState.fromPlatformState(13));
        assertEquals(LanHotspotState.FAILED, LanHotspotState.fromPlatformState(14));
    }

    @Test public void missingOrUnknownPlatformStateRemainsUnknown() {
        assertEquals(LanHotspotState.UNKNOWN, LanHotspotState.fromPlatformState(-1));
        assertEquals(LanHotspotState.UNKNOWN, LanHotspotState.fromPlatformState(0));
        assertEquals(LanHotspotState.UNKNOWN,
                LanHotspotState.fromBroadcastIntent(new Intent("android.net.wifi.WIFI_AP_STATE_CHANGED")));
        assertEquals(LanHotspotState.UNKNOWN, LanHotspotState.fromBroadcastIntent(null));
    }

    @Test public void parsesStateOnlyFromTheExpectedExtra() {
        Intent enabled = new Intent("android.net.wifi.WIFI_AP_STATE_CHANGED")
                .putExtra("wifi_state", 13);
        assertEquals(LanHotspotState.ENABLED, LanHotspotState.fromBroadcastIntent(enabled));
        Intent wrongExtra = new Intent("android.net.wifi.WIFI_AP_STATE_CHANGED")
                .putExtra("state", 13);
        assertEquals(LanHotspotState.UNKNOWN, LanHotspotState.fromBroadcastIntent(wrongExtra));
    }
}
