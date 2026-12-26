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
            "private void refreshLanChatListenerPathPlan(",
            "static boolean requiresPathOwnedPrimaryListenerRestart(",
        )
        self.assertIn("if (!published || update[0] == null) return;", refresh)
        self.assertLess(
            refresh.index("if (!published || update[0] == null) return;"),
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


if __name__ == "__main__":
    unittest.main()
