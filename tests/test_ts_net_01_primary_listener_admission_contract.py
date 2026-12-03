"""Static regression contract for P0 TS-NET-01.

These checks lock down ordering and event-driven admission in the production
TrackingService source. They complement Java policy tests; they do not replace
Android runtime, OEM hotspot, or real network-switch validation.
"""
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
SERVICE = ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java"


class TsNet01PrimaryListenerAdmissionContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = SERVICE.read_text(encoding="utf-8")

    def method(self, start_marker, end_marker):
        start = self.source.index(start_marker)
        end = self.source.index(end_marker, start)
        return self.source[start:end]

    def test_startup_readiness_is_published_only_after_complete_path_snapshot(self):
        refresh = self.method(
            "private void refreshLanChatListenerPathPlan(",
            "static boolean requiresPathOwnedPrimaryListenerRestart(",
        )
        self.assertIn("if (!published || update[0] == null) return;", refresh)
        self.assertLess(
            refresh.index("if (!published || update[0] == null) return;"),
            refresh.index("lanChatPathPlanReady = true;"),
        )
        self.assertIn("if (!lanChatPathPlanReady)", self.source)

    def test_no_path_returns_before_start_and_live_listener_does_not_poll(self):
        trigger = self.method(
            "private void triggerRescueListener()",
            "private void sendLocalUdpMessage(",
        )
        self.assertIn("!lanChatPathPlanReady", trigger)
        self.assertIn("!hasPlannedPrimary && !legacyWifiFallback", trigger)
        self.assertLess(
            trigger.index("!hasPlannedPrimary && !legacyWifiFallback"),
            trigger.index("if (alreadyListening)"),
        )
        already_running = trigger[trigger.index("if (alreadyListening)"):]
        self.assertIn("return;", already_running)
        self.assertNotIn("scheduleLanChatTask", trigger)
        self.assertNotIn("rescue-listener-retry", self.source)
        self.assertNotIn("rescueListenerRetryScheduled", self.source)

    def test_path_plan_retirement_publishes_generation_before_primary_owner_revocation(self):
        retirement = self.method(
            "private void revokeRetiredLanPathOwnerTokens(",
            "private void cleanupRetiredLanPathResources(",
        )
        self.assertIn("retired.contains(activePrimary.pathVersion)", retirement)
        self.assertLess(
            retirement.index("lanSocketGeneration.incrementAndGet()"),
            retirement.index("instance.requestStop()"),
        )
        self.assertLess(
            retirement.index("lanSocketGeneration.incrementAndGet()"),
            retirement.index("revokeLanChatListenerLease(instance)"),
        )
        refresh = self.method(
            "private void refreshLanChatListenerPathPlan(",
            "static boolean requiresPathOwnedPrimaryListenerRestart(",
        )
        self.assertLess(
            refresh.index("withPathWrites("),
            refresh.index("revokeRetiredLanPathOwnerTokens(update[0].retiredVersions)"),
        )

    def test_handoff_generation_is_published_before_owner_lease_revocation(self):
        retirement = self.method(
            "private DatagramSocket retireActivePrimaryListenerForRestart(",
            "private void requestRescueListenerRestart(",
        )
        self.assertLess(
            retirement.index("lanSocketGeneration.incrementAndGet()"),
            retirement.index("revokeLanChatListenerResource(observed)"),
        )
        self.assertIn("intentional path handoff", retirement)
        self.assertIn("finally observes the advanced generation", retirement)

    def test_primary_admission_rejects_sentinel_before_owner_or_socket_start(self):
        start = self.method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        self.assertIn("LanChatListenerPathAdmissionPolicy.canStart(", start)
        self.assertLess(
            start.index("LanChatListenerPathAdmissionPolicy.canStart("),
            start.index("Runnable publishListenerInstance"),
        )
        self.assertIn("LOCAL_INTERFACE_CANDIDATE", start)

    def test_multicast_lock_is_acquired_only_after_ingress_lease_capture(self):
        start = self.method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        self.assertIn("LanChatDispatchContext.capture(", start)
        self.assertIn("primaryIngressContext.isCurrent()", start)
        self.assertLess(
            start.index("LanChatDispatchContext.capture("),
            start.index("multicastLock.acquire()"),
        )

    def test_failure_backoff_snapshots_stop_intent_before_own_cleanup_revokes_instance(self):
        start = self.method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        cleanup = start[start.index("} finally {"):]
        snapshot = cleanup.index("stopRequestedBeforeCleanup = listenerInstance.isStopRequested()")
        revoke = cleanup.index("revokeLanChatListenerResource(listenerInstance)")
        failure_count = cleanup.index("lanChatListenerRetryBackoff.recordFailure()")
        self.assertLess(snapshot, revoke)
        self.assertLess(revoke, failure_count)
        self.assertIn("&& !stopRequestedBeforeCleanup", cleanup)
        self.assertNotIn("&& !listenerInstance.isStopRequested()", cleanup)

    def test_listener_retries_are_single_replaceable_and_cancelled_by_new_admission(self):
        start = self.method(
            "private void startRescueListener()",
            "private void cancelLanChatListenerRetry()",
        )
        self.assertIn("cancelLanChatListenerRetry();", start)
        retry_helper = self.method(
            "private void cancelLanChatListenerRetry()",
            "private void releaseLanMulticastLock()",
        )
        self.assertIn("handler.removeCallbacks(pendingLanChatListenerRetry)", retry_helper)
        self.assertIn("pendingLanChatListenerRetry != this", retry_helper)
        self.assertIn("pendingLanChatListenerRetry = retry", retry_helper)
        self.assertIn("handler.postDelayed(retry", retry_helper)
        self.assertIn("synchronized (rescueLock)", retry_helper)
        self.assertIn("if (isListeningForRescue || serviceDestroyed) return;", retry_helper)
        self.assertEqual(
            self.source.count("scheduleLanChatListenerRetry(retryDelayMs);"),
            2,
        )
        self.assertNotIn("handler.postDelayed(() ->", start)
        destroy_start = self.source.index("public void onDestroy()")
        destroy_cancel = self.source.index("cancelLanChatListenerRetry();", destroy_start)
        destroy_cleanup = self.source.index("closeLanTransferResources();", destroy_start)
        self.assertLess(destroy_start, destroy_cancel)
        self.assertLess(destroy_cancel, destroy_cleanup)

    def test_thread_start_failure_has_recovery_without_receive_loop_finally(self):
        start = self.method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        failure = start[start.index("catch (RuntimeException startFailure)"):]
        self.assertIn("listenerGeneration != lanSocketGeneration.get()", failure)
        self.assertIn("triggerRescueListener()", failure)
        self.assertIn("lanChatListenerRetryBackoff.recordFailure()", failure)
        self.assertIn("handler.postDelayed", failure)
        self.assertNotIn("throw startFailure", failure)

    def test_prestart_handoff_cannot_drop_the_only_primary_restart_trigger(self):
        start = self.method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        attach_failure = start[
            start.index("if (!listenerInstance.attachThread(listenerThread))"):
            start.index("boolean startAllowed;")
        ]
        start_denied = start[
            start.index("if (!startAllowed)"):
            start.index("try {\n            listenerThread.start();")
        ]
        for branch in (attach_failure, start_denied):
            self.assertIn("listenerGeneration != lanSocketGeneration.get()", branch)
            self.assertIn("triggerRescueListener()", branch)

    def test_http_report_failure_does_not_restart_udp_listener(self):
        marker = "if (consecutiveFailures >= 1 && !serviceDestroyed)"
        index = self.source.index(marker)
        block = self.source[index:index + 300]
        self.assertNotIn("triggerRescueListener()", block)
        self.assertIn("fetchRemoteConfig()", block)

    def test_hotspot_and_network_path_events_can_wake_an_absent_primary(self):
        hotspot = self.method(
            "private void registerLanHotspotStateReceiver()",
            "private void registerNetworkCallback()",
        )
        network = self.method(
            "private void refreshWifiLanTransport(",
            "private void refreshLanTransferDiscoveryNow(",
        )
        self.assertIn("refreshLanChatListenerPathPlan(cm, reason)", hotspot)
        self.assertIn("triggerRescueListener()", hotspot)
        self.assertIn("refreshLanChatListenerPathPlan(cm, reason)", network)
        self.assertIn("triggerRescueListener()", network)


if __name__ == "__main__":
    unittest.main()
