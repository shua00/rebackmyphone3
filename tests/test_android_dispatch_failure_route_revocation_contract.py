import unittest
from pathlib import Path


class DispatchFailureOutboundSuppressionContractTest(unittest.TestCase):
    def test_real_primary_send_failure_suppresses_only_exact_path_before_fallback(self):
        tracking = Path(
            "app/src/main/java/com/example/devicefinder/TrackingService.java"
        ).read_text(encoding="utf-8")
        registry = Path(
            "app/src/main/java/com/example/devicefinder/LanChatPathRegistry.java"
        ).read_text(encoding="utf-8")
        policy = Path(
            "app/src/main/java/com/example/devicefinder/LanChatRetryPolicy.java"
        ).read_text(encoding="utf-8")

        self.assertIn(
            "messageId, peerId, routeBinding, peerData, peerFragments, store, e, dispatchedAny);",
            tracking,
        )
        signatures = [
            m.start() for m in __import__("re").finditer(
                r"boolean handleLanChatPrimaryDispatchFailure\(", tracking
            )
        ]
        self.assertGreaterEqual(len(signatures), 2)
        handler_start = signatures[1]
        handler_end = tracking.index("private boolean handleLanChatContinuationDispatchFailure(", handler_start)
        handler = tracking[handler_start:handler_end]
        self.assertIn("failure instanceof java.io.IOException && !partialDispatchSucceeded", handler)
        self.assertIn("recordLanChatDispatchFailure(primaryBinding)", handler)
        self.assertIn("tryLanChatFallbackDispatch(", handler)

        fallback_start = tracking.index("private boolean tryLanChatFallbackDispatch(")
        fallback_end = tracking.index("private boolean runLanChatTargetAckMutation(", fallback_start)
        fallback = tracking[fallback_start:fallback_end]
        self.assertIn("failure instanceof java.io.IOException && !dispatched", fallback)
        self.assertIn("recordLanChatDispatchFailure(fallback)", fallback)

        revoke_start = tracking.index("private void recordLanChatDispatchFailure(")
        revoke_end = tracking.index("boolean handleLanChatPrimaryDispatchFailure(", revoke_start)
        revoke = tracking[revoke_start:revoke_end]
        self.assertIn("lanDispatchGate.withPathWrites(", revoke)
        self.assertIn("failedBinding.pathVersion.pathIdentity", revoke)
        self.assertIn("lanChatPathRegistry.recordDispatchFailure(failedBinding)", revoke)
        self.assertIn("LanAdaptiveRouteSelector.selectPrimaryBinding", revoke)
        self.assertIn("shouldResetDiscoveryAfterDispatchFailure", revoke)
        self.assertIn("lastPeerDiscoveryAt = 0L", revoke)

        target_binding_start = tracking.index("private boolean isCurrentLanChatTargetBinding(")
        target_binding_end = tracking.index("void executeLanChatFragmentAdvance(", target_binding_start)
        target_binding = tracking[target_binding_start:target_binding_end]
        self.assertIn("peerId.equals(binding.route.peerId)", target_binding)
        self.assertIn("endpoint.equals(binding.route.endpoint)", target_binding)
        self.assertIn("isDispatchEligible(", target_binding)
        self.assertIn("SystemClock.elapsedRealtime()", target_binding)
        self.assertNotIn("getFreshPeerRouteBinding(", target_binding)

        registry_start = registry.index("public synchronized boolean recordDispatchFailure(")
        registry_end = registry.index("public synchronized boolean isCurrentBinding(", registry_start)
        registry_method = registry[registry_start:registry_end]
        self.assertIn("currentListener != failedBinding.listener", registry_method)
        self.assertIn("peerRoutes.get(path) != failedBinding.route", registry_method)
        self.assertIn("failedBinding.route.dispatchSuppressed = true", registry_method)
        eligibility_start = registry.index("public synchronized boolean isDispatchEligible(")
        eligibility_end = registry.index("public synchronized boolean isCurrentBinding(", eligibility_start)
        self.assertIn("!binding.route.dispatchSuppressed", registry[eligibility_start:eligibility_end])
        self.assertIn("return routeSuppressed && !alternateRouteAvailable;", policy)

    def test_fallback_integration_enters_through_real_service_send_api(self):
        test_source = Path(
            "app/src/test/java/com/example/devicefinder/TrackingServiceLanFallbackIntegrationTest.java"
        ).read_text(encoding="utf-8")
        start = test_source.index(
            "public void realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB"
        )
        end = test_source.index("\n    @Test", start)
        body = test_source[start:end]
        self.assertIn('"sendLocalUdpMessage"', body)
        self.assertIn("receiver.receive", body)
        self.assertIn("getFreshPeerRouteBinding", body)
        self.assertNotIn("handleLanChatPrimaryDispatchFailure", body)


if __name__ == "__main__":
    unittest.main()
