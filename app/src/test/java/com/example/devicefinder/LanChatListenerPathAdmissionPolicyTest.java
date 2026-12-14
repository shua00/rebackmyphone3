package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanChatListenerPathAdmissionPolicyTest {
    @Test public void startupCannotAdmitBeforeCompletePathPlanEvenWithTransportFingerprint() {
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                false, true, false, "transport|wlan0|192.168.1.8/24"));
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                false, false, true, "transport|wlan0|192.168.1.8/24"));
    }

    @Test public void sentinelsNeverBecomePrimaryPathIdentitiesOrLegacyFallbacks() {
        for (String sentinel : new String[] {"NO_WIFI", "UNAVAILABLE", "ERROR", "", "  ", null}) {
            assertFalse(LanChatListenerPathAdmissionPolicy.isUsableFingerprint(sentinel));
            assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                    true, true, false, sentinel));
            assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                    true, false, true, sentinel));
        }
    }

    @Test public void validatedStaAndApOnlyPathsRemainAdmissible() {
        assertTrue(LanChatListenerPathAdmissionPolicy.canStart(
                true, true, false, "ANDROID_NETWORK|wlan0|192.168.1.8/24"));
        assertTrue(LanChatListenerPathAdmissionPolicy.canStart(
                true, true, false, "LOCAL_INTERFACE_CANDIDATE|vendor_ap|192.168.43.1/24"));
    }

    @Test public void completeEmptyPlanDoesNotStartModernPrimaryListener() {
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                true, false, false, "transport|wlan0|192.168.1.8/24"));
    }

    @Test public void preMCompatibilityRequiresVerifiedLegacyWifiFallback() {
        assertTrue(LanChatListenerPathAdmissionPolicy.canStart(
                true, false, true, "legacy-wifi|192.168.1.8/24"));
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                true, false, false, "legacy-wifi|192.168.1.8/24"));
    }

    @Test public void legacyFallbackCannotOverrideAnInvalidPlannedPrimary() {
        assertFalse(LanChatListenerPathAdmissionPolicy.canStart(
                true, true, true, "NO_WIFI"));
    }
}
