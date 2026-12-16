import pathlib
import unittest


class AndroidOutboxRouteDiagnosticsContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = (
            pathlib.Path(__file__).resolve().parents[1]
            / "app/src/main/java/com/example/devicefinder/TrackingService.java"
        ).read_text(encoding="utf-8")

    def test_route_counts_are_scoped_to_unacked_fixed_targets(self):
        start = self.source.index("java.util.Set<String> pendingTargetIds")
        end = self.source.index("if (pendingTargetIds.isEmpty())", start)
        snapshot = self.source[start:end]
        self.assertIn('if ("acked".equals(target.status))', snapshot)
        self.assertIn("snapshotAckedTargetCount++", snapshot)
        self.assertIn("pendingTargetIds.add(target.peerId)", snapshot)

        route_start = self.source.index("java.util.Set<String> verifiedRoutePeerIds")
        route_end = self.source.index("final int fixedTargetCount", route_start)
        route_lookup = self.source[route_start:route_end]
        self.assertIn('"acked".equals(target.status)', route_lookup)
        self.assertIn("store.isTargetAcked(messageId, target.peerId)", route_lookup)
        self.assertIn("verifiedRoutePeerIds.add(target.peerId)", route_lookup)

    def test_diagnostic_log_separates_snapshot_ack_pending_and_endpoint_counts(self):
        start = self.source.index('FileLogger.log(this, "CHAT", "⏱️ P2P UDP 开始发送"')
        end = self.source.index("long ackLoopStartedAt", start)
        diagnostic = self.source[start:end]
        for field in (
            "固定目标快照=",
            "快照中已 ACK=",
            "待 ACK 目标=",
            "待 ACK 目标中已验证路径路由=",
            "待 ACK 目标中可用发送端点=",
            "待路径验证目标（无可用发送端点）=",
        ):
            self.assertIn(field, diagnostic)
        self.assertIn("snapshotAckedTargetCount", diagnostic)
        self.assertIn("fixedTargetCount", diagnostic)
        self.assertIn("verifiedRouteCount", diagnostic)
        self.assertIn("reachablePeerCount", diagnostic)


if __name__ == "__main__":
    unittest.main()
