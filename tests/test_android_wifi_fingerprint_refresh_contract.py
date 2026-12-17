"""Contract for one Wi-Fi fingerprint/trust boundary across every active refresh path.

A user-triggered LAN discovery refresh must not bypass the coordinator: Path Plan
reconciliation can retire the primary Listener and advance the fingerprint cursor
before the caller decides whether old Peer trust and Backoff need invalidation.
"""
from pathlib import Path
import unittest


class AndroidWifiFingerprintRefreshContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.root = Path(__file__).resolve().parents[1]
        source = cls.root / "app/src/main/java/com/example/devicefinder/TrackingService.java"
        cls.service = source.read_text(encoding="utf-8")

    def test_user_triggered_discovery_refresh_uses_the_shared_fingerprint_boundary(self):
        start = self.service.index("private void refreshLanTransferDiscoveryNow()")
        end = self.service.index("private void publishPendingLanPairingSessions()", start)
        refresh = self.service[start:end]

        self.assertIn('if (!refreshWifiLanTransport("user requested device refresh")) return;', refresh)
        self.assertNotIn("refreshLanChatListenerPathPlan(", refresh)
        self.assertNotIn("currentLanTransferPathSet(", refresh)
        self.assertNotIn("lanChatListenerRetryBackoff.resetForPathChange()", refresh)

    def test_coordinator_snapshots_before_plan_and_invalidates_after_real_change(self):
        start = self.service.index("private boolean refreshWifiLanTransport(String reason)")
        end = self.service.index("private void refreshLanTransferDiscoveryNow()", start)
        coordinator = self.service[start:end]

        snapshot = coordinator.index("previousWifiFingerprint = wifiLanFingerprint")
        plan = coordinator.index("refreshLanChatListenerPathPlan(cm, reason, paths, false)")
        compare = coordinator.index("shouldInvalidatePeerTrustForWifiFingerprintChange(")
        invalidation = coordinator.index("invalidatePeerRouteTrust(")
        self.assertLess(snapshot, plan)
        self.assertLess(plan, compare)
        self.assertLess(compare, invalidation)
        self.assertIn("primaryGenerationBeforePathPlan != lanSocketGeneration.get()", coordinator)
        self.assertIn("lastPeerDiscoveryAt = 0L", coordinator)
        self.assertIn("return false;", coordinator)
        self.assertIn("return true;", coordinator)

    def test_incomplete_and_first_observation_fingerprints_fail_closed(self):
        start = self.service.index("static boolean shouldInvalidatePeerTrustForWifiFingerprintChange(")
        end = self.service.index("static boolean shouldRestartPrimaryForWifiFingerprintChange(", start)
        predicate = self.service[start:end]
        self.assertIn("previous != null && current != null", predicate)
        self.assertIn('"ERROR".equals(current)', predicate)
        self.assertIn('"UNAVAILABLE".equals(current)', predicate)
        self.assertIn("!previous.equals(current)", predicate)


if __name__ == "__main__":
    unittest.main()
