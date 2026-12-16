import pathlib
import unittest


class AndroidDirectedChallengeBackoffContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = (
            pathlib.Path(__file__).resolve().parents[1]
            / "app/src/main/java/com/example/devicefinder/TrackingService.java"
        ).read_text(encoding="utf-8")

    def test_persisted_endpoint_challenge_obeys_peer_backoff_before_and_after_queueing(self):
        start = self.source.index("int directedChallenges = 0;")
        end = self.source.index('if (directedChallenges > 0)', start)
        dispatch = self.source[start:end]
        self.assertIn("lanPeerDiscoveryBackoff.isDue(target.peerId", dispatch)
        self.assertIn("lanPeerDiscoveryBackoff.isDue(challengePeerId", dispatch)
        self.assertIn("pendingPeerChallengeDispatches.putIfAbsent(challengePeerId", dispatch)

    def test_directed_challenge_timeout_records_miss_only_while_route_is_absent(self):
        start = self.source.index('if (!scheduleLanChatTask("peer-challenge-timeout"')
        end = self.source.index("}, LAN_PEER_CHALLENGE_TIMEOUT_MS))", start)
        timeout = self.source[start:end]
        self.assertIn("expectedPeerId != null", timeout)
        self.assertIn("dispatchContext.isCurrent()", timeout)
        self.assertIn("!hasFreshLanChatPeerRoute(expectedPeerId)", timeout)
        self.assertIn("lanPeerDiscoveryBackoff.recordMissIfDue(expectedPeerId, missAt)", timeout)
        self.assertIn("PEER_BACKOFF_MISS_SUPPRESSED", timeout)

    def test_zero_send_directed_challenge_records_peer_backoff_before_return(self):
        start = self.source.index("if (sentCount == 0) {", self.source.index("private void sendPeerHello(LanChatDispatchContext"))
        end = self.source.index("if (!scheduleLanChatTask(\"peer-challenge-timeout\"", start)
        dispatch_failure = self.source[start:end]
        self.assertIn("expectedPeerId != null", dispatch_failure)
        self.assertIn("dispatchContext.isCurrent()", dispatch_failure)
        self.assertIn("!hasFreshLanChatPeerRoute(expectedPeerId)", dispatch_failure)
        self.assertIn("lanPeerDiscoveryBackoff.recordMissIfDue(expectedPeerId, missAt)", dispatch_failure)
        self.assertIn("PEER_BACKOFF_MISS_SUPPRESSED", dispatch_failure)
        self.assertLess(dispatch_failure.index("recordMissIfDue"), dispatch_failure.index("clearPendingPeerChallenge"))

    def test_authenticated_route_admission_clears_peer_backoff(self):
        self.assertIn("lanPeerDiscoveryBackoff.recordVerified(senderId);", self.source)

    def test_offline_peer_probe_deadline_does_not_block_live_outbox_routes(self):
        policy = (
            pathlib.Path(__file__).resolve().parents[1]
            / "app/src/main/java/com/example/devicefinder/LanChatRetryPolicy.java"
        ).read_text(encoding="utf-8")
        self.assertIn("outboxRetryWakeDelayWithPeerProbeFloor(", policy)
        helper_start = self.source.index("private long nextLanPeerDiscoveryWakeDelayMs(")
        helper_end = self.source.index("private void scheduleLanChatRetryFromOutbox()", helper_start)
        helper = self.source[helper_start:helper_end]
        self.assertIn("if (hasLivePendingRoute) return 0L;", helper)
        self.assertIn("target.peerId, nowElapsedMs, 0L", helper)
        self.assertIn("LanPeerDiscoveryBackoff.GLOBAL_SCOPE, nowElapsedMs, 0L", helper)
        scheduler_start = self.source.index("private void scheduleLanChatRetryFromOutbox()")
        scheduler_end = self.source.index("private void scheduleLanChatDiscoveryFinalizer(", scheduler_start)
        scheduler = self.source[scheduler_start:scheduler_end]
        self.assertIn("outboxRetryWakeDelayWithPeerProbeFloor(", scheduler)


if __name__ == "__main__":
    unittest.main()
