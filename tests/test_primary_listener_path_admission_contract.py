"""Static regression contract for complete primary Listener path admission."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SERVICE = ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java"


class PrimaryListenerPathAdmissionContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = SERVICE.read_text(encoding="utf-8")

    def method(self, start_marker, end_marker):
        start = self.source.index(start_marker)
        end = self.source.index(end_marker, start)
        return self.source[start:end]

    def test_readiness_is_published_only_after_complete_path_snapshot(self):
        refresh = self.method(
            "private boolean reconcileLanPathSnapshot(",
            "static boolean requiresPathOwnedPrimaryListenerRestart(",
        )
        self.assertIn("if (!published || update[0] == null) return false;", refresh)
        self.assertLess(
            refresh.index("if (!published || update[0] == null) return false;"),
            refresh.index("lanChatPathPlanReady = true;"),
        )

    def test_trigger_defers_before_readiness_and_without_a_verified_path(self):
        trigger = self.method(
            "private void triggerRescueListener()",
            "private void sendLocalUdpMessage(",
        )
        self.assertIn("if (!lanChatPathPlanReady)", trigger)
        self.assertIn("!hasPlannedPrimary && !legacyWifiFallback", trigger)
        self.assertLess(
            trigger.index("!hasPlannedPrimary && !legacyWifiFallback"),
            trigger.index("if (alreadyListening)"),
        )
        self.assertNotIn("scheduleLanChatTask", trigger)
        self.assertNotIn("handler.postDelayed", trigger)

    def test_direct_start_cannot_bypass_primary_admission_policy(self):
        start = self.method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        self.assertIn("LanChatListenerPathAdmissionPolicy.canStart(", start)
        self.assertLess(
            start.index("LanChatListenerPathAdmissionPolicy.canStart("),
            start.index("Runnable publishListenerInstance"),
        )
        self.assertIn("isUsableFingerprint(candidatePathFingerprint)", start)


    def test_wifi_fingerprint_unchanged_path_event_can_wake_absent_primary(self):
        network = self.method(
            "private void refreshWifiLanTransport(",
            "private void refreshLanTransferDiscoveryNow(",
        )
        self.assertIn("reconcileLanPathSnapshot(snapshot, reason)", network)
        unchanged = network.index("if (fingerprintUnchanged)")
        self.assertIn("wakeAbsentPrimaryListenerAfterPathEvent(reason)", network[unchanged:])

    def test_hotspot_and_user_refresh_events_wake_absent_primary(self):
        hotspot = self.method(
            "private void registerLanHotspotStateReceiver()",
            "private void registerNetworkCallback()",
        )
        user_refresh = self.method(
            "private void refreshLanTransferDiscoveryNow()",
            "private void publishPendingLanPairingSessions()",
        )
        self.assertIn("reconcileLanPathSnapshot(snapshot, reason)", hotspot)
        self.assertIn("wakeAbsentPrimaryListenerAfterPathEvent(reason)", hotspot)
        self.assertIn("reconcileLanPathSnapshot(snapshot, \"user requested device refresh\")", user_refresh)
        self.assertIn("wakeAbsentPrimaryListenerAfterPathEvent(\"user requested device refresh\")", user_refresh)

    def test_event_wake_preserves_plan_readiness_and_pending_retry(self):
        wake = self.method(
            "void wakeAbsentPrimaryListenerAfterPathEvent(String reason)",
            "private void startRescueListener()",
        )
        trigger = self.method(
            "private void triggerRescueListener()",
            "private void sendLocalUdpMessage(",
        )
        self.assertIn("lanChatPathPlanReady", wake)
        self.assertIn("currentPlan.primary()", wake)
        self.assertIn("hasPendingLanChatListenerRetry()", trigger)
        self.assertNotIn("handler.postDelayed", wake)
        self.assertNotIn("scheduleLanChatTask", wake)


    def test_http_report_failure_does_not_wake_primary_listener(self):
        report = self.method(
            "private void sendReport(final boolean withNearbyWifi, boolean force, final String overrideUrl)",
            "private String getNetworkTypeDesc(",
        )
        self.assertNotIn("triggerRescueListener()", report)
        self.assertIn("if (consecutiveFailures >= 1 && !serviceDestroyed)", report)
        self.assertIn("fetchRemoteConfig()", report)
        self.assertIn("scheduleNextReport()", report)


    def test_path_generation_snapshot_precedes_retired_owner_revocation_under_path_write_gate(self):
        refresh = self.method(
            "private boolean reconcileLanPathSnapshot(",
            "static boolean requiresPathOwnedPrimaryListenerRestart(",
        )
        self.assertIn("lanDispatchGate.withPathWrites(affected, () -> {", refresh)
        reconcile = refresh.index(
            "update[0] = lanPathLifecycle.reconcileCompletePlan(paths.paths());"
        )
        revoke = refresh.index(
            "revokeRetiredLanPathOwnerTokens(update[0].retiredVersions);"
        )
        publish_plan = refresh.index("lanChatListenerPathPlan = nextPlan;")
        self.assertLess(reconcile, revoke)
        self.assertLess(revoke, publish_plan)

    def test_multicast_lock_waits_for_current_published_ingress_lease(self):
        start = self.method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        capture = start.index(
            "LanChatDispatchContext.capture(lanChatListenerRuntime, publishedSocket"
        )
        acquire = start.index("acquireLanMulticastLockForCurrentListener(")
        self.assertLess(capture, acquire)

        helper = self.method(
            "private boolean acquireLanMulticastLockForCurrentListener(",
            "private void releaseLanMulticastLock(",
        )
        for guard in (
            "!listenerInstance.ownsSocket(publishedSocket)",
            "!listenerInstance.ownsThread(listenerThread)",
            "!listenerInstance.resourceOwner.isActive()",
            "!lanPathLifecycle.isCurrent(listenerPathVersion)",
            "!ingressContext.isCurrent()",
        ):
            self.assertIn(guard, helper)
        self.assertLess(
            helper.index("!ingressContext.isCurrent()"),
            helper.index("multicastLock.acquire()"),
        )



if __name__ == "__main__":
    unittest.main()
