"""Regression contract for path-scoped persisted endpoint challenge admission.

This complements Robolectric store tests: a historical Outbox endpoint must not
reach the directed-challenge dispatch unless its durable peer proof matches the
current Path, Listener Generation, Service Instance and unexpired lease.
"""
from pathlib import Path
import unittest


class AndroidEndpointProvenanceContractTest(unittest.TestCase):
    def test_queued_challenge_revalidates_exact_snapshot_and_durable_lease_before_tx(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )
        start = service.index("private void transmitLocalUdpMessageInternal(")
        end = service.index("private void sendLanUdpPacket(", start)
        send = service[start:end]

        queue_start = send.index("lanChatProbeExecutor.execute(")
        queue_end = send.index("if (!challengeDispatched) return;", queue_start)
        queued_probe = send[queue_start:queue_end]
        dispatch_gate = queued_probe.index("() -> {")
        tx_call = queued_probe.index("sendDirectedPeerChallenge(socketDispatchContext, socket,")
        self.assertIn("socketDispatchContext.isCurrent()", queued_probe[dispatch_gate:tx_call])
        self.assertIn("store.hasFreshVerifiedPeerRoute(challengePeerId", queued_probe[dispatch_gate:tx_call])
        self.assertIn("socketDispatchContext.pathFingerprint", queued_probe[dispatch_gate:tx_call])
        self.assertIn("socketDispatchContext.listenerGeneration", queued_probe[dispatch_gate:tx_call])
        self.assertIn("serviceInstanceId", queued_probe[dispatch_gate:tx_call])
        self.assertLess(dispatch_gate, tx_call)

    def test_saved_endpoint_challenge_is_gated_by_current_path_provenance(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )
        store = (root / "app/src/main/java/com/example/devicefinder/LanChatStore.java").read_text(
            encoding="utf-8"
        )

        start = service.index("private void transmitLocalUdpMessageInternal(")
        end = service.index("private void sendLanUdpPacket(", start)
        send = service[start:end]

        provenance_gate = send.index("store.hasFreshVerifiedPeerRoute(target.peerId")
        challenge_admission = send.index("pendingPeerChallengeDispatches.putIfAbsent(", provenance_gate)
        challenge_dispatch = send.index("lanChatProbeExecutor.execute(", challenge_admission)
        self.assertLess(provenance_gate, challenge_admission)
        self.assertLess(challenge_admission, challenge_dispatch)
        self.assertIn("socketDispatchContext.pathFingerprint", send[provenance_gate:challenge_admission])
        self.assertIn("socketDispatchContext.listenerGeneration", send[provenance_gate:challenge_admission])
        self.assertIn("serviceInstanceId", send[provenance_gate:challenge_admission])
        self.assertIn("target.endpointIp", send)
        self.assertIn("target.endpointPort", send)
        self.assertIn("sendDirectedPeerChallenge(socketDispatchContext, socket,", send)

        helper_start = store.index("public boolean hasFreshVerifiedPeerRoute(")
        helper_end = store.index("\n    }", helper_start)
        helper = store[helper_start:helper_end]
        for required_proof in (
            "lease_expires_at>?",
            "verified_path_fingerprint=?",
            "verified_listener_generation=?",
            "verified_listener_instance_id=?",
            "verified_route_admitted=1",
        ):
            self.assertIn(required_proof, helper)


if __name__ == "__main__":
    unittest.main()
