package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanChatListenerPathAdmissionPolicyTest {
    @Test public void startupCannotAdmitBeforeCompletePathPlan() {
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                false, true, false, "sta|192.168.1.8/24"));
    }

    @Test public void sentinelsNeverBecomePrimaryPathIdentities() {
        for (String sentinel : new String[] {"NO_WIFI", "UNAVAILABLE", "ERROR", "", "  ", null}) {
            assertFalse(LanChatListenerPathAdmissionPolicy.isUsableFingerprint(sentinel));
            assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                    true, true, false, sentinel));
        }
    }

    @Test public void validatedStaAndApOnlyPathsRemainAdmissible() {
        assertTrue(LanChatListenerPathAdmissionPolicy.canStart(
                true, true, false, "ANDROID_NETWORK|wlan0|192.168.1.8/24"));
        assertTrue(LanChatListenerPathAdmissionPolicy.canStart(
                true, true, false, "LOCAL_INTERFACE_CANDIDATE|wlan1|192.168.43.1/24"));
    }

    @Test public void completeEmptyPlanDoesNotStartModernPrimaryListener() {
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                true, false, false, "NO_WIFI"));
    }

    @Test public void preMCompatibilityRequiresVerifiedLegacyWifiFallback() {
        assertTrue(LanChatListenerPathAdmissionPolicy.canStart(
                true, false, true, null));
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                true, false, false, null));
    }

    @Test public void invalidFingerprintCannotBeSmuggledThroughLegacyFallbackWhenPrimaryExists() {
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                true, true, true, "UNAVAILABLE"));
    }

    @Test public void hotspotPrimaryIsAdmittedWithoutAStaWifiPath() {
        // NO_WIFI describes the missing STA path, not the absence of every local LAN path.
        assertFalse(LanChatListenerPathAdmissionPolicy.isUsableFingerprint("NO_WIFI"));
        assertTrue(LanChatListenerPathAdmissionPolicy.canStart(
                true, true, false,
                "LOCAL_INTERFACE_CANDIDATE|vendor_ap|192.168.43.1/24"));
    }
}
