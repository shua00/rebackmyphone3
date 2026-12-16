"""Contract for Path/Listener-scoped Outbox attempt reservations.

The durable attempt counter is charged before UDP so retries survive process death.
If the exact captured Peer×Path admission expires before any datagram, only that
reservation may be refunded. The final route guard runs inside the Path Dispatch Gate.
"""
from pathlib import Path
import unittest


class AndroidOutboxPathReservationContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.root = Path(__file__).resolve().parents[1]
        base = cls.root / "app/src/main/java/com/example/devicefinder"
        cls.store = (base / "LanChatStore.java").read_text(encoding="utf-8")
        cls.service = (base / "TrackingService.java").read_text(encoding="utf-8")
        cls.sender = (base / "LanChatPathDatagramSender.java").read_text(encoding="utf-8")

    def test_reservation_timestamp_is_the_durable_compare_and_set_token(self):
        start = self.store.index("public boolean markAttempt(String messageId, String peerId, String endpoint,")
        end = self.store.index("public boolean releaseAttemptReservation(", start)
        reserve = self.store[start:end]
        self.assertIn("long reservationAtMs", reserve)
        self.assertIn("long now = reservationAtMs", reserve)
        self.assertIn("last_attempt_at=?", reserve)
        self.assertIn("update.bindLong(2, now)", reserve)

    def test_refund_is_transactional_exact_and_ack_or_newer_attempt_wins(self):
        start = self.store.index("public boolean releaseAttemptReservation(")
        end = self.store.index("public void recordTargetSendError(", start)
        refund = self.store[start:end]
        self.assertIn("db.beginTransaction()", refund)
        self.assertIn("attempt_count=attempt_count-1", refund)
        self.assertIn("status=?", refund)
        self.assertIn("last_attempt_endpoint=?", refund)
        self.assertIn("last_attempt_at=?", refund)
        self.assertIn("LanChatDeliveryState.TARGET_ATTEMPT_RESERVED", refund)
        self.assertIn("LanChatDeliveryState.TARGET_ACKED", refund)
        self.assertIn("releaseAcked", refund)
        self.assertIn("last_attempt_endpoint='',last_attempt_at=0", refund)
        self.assertIn("LanChatDeliveryState.TARGET_PENDING", refund)
        self.assertIn("db.setTransactionSuccessful()", refund)
        self.assertIn("db.endTransaction()", refund)
        self.assertIn("changed == 1", refund)
        self.assertIn("LanChatDeliveryState.RETRY_PAUSED", refund)

    def test_target_route_binding_is_revalidated_inside_path_gate_before_socket_send(self):
        dispatch = self.sender.index("dispatched = context.dispatch(gate, lifecycle, () -> {")
        guard = self.sender.index("targetGuard != null && !targetGuard.isCurrent()", dispatch)
        send = self.sender.index("socket.send(packet)", dispatch)
        self.assertLess(dispatch, guard)
        self.assertLess(guard, send)
        self.assertIn("Peer route binding expired inside dispatch gate", self.sender)

        service_start = self.service.index("private void sendLanUdpPacket(LanChatDispatchContext dispatchContext, DatagramPacket packet, String kind,")
        service_end = self.service.index("/**\n     * A reboot or a newly published Listener Lease", service_start)
        guarded_send = self.service[service_start:service_end]
        self.assertIn("lanChatPathDatagramSender.send(dispatchContext, packet, () ->", guarded_send)
        self.assertIn("isCurrentLanChatTargetBinding(targetBinding", guarded_send)
        self.assertIn("targetBinding.pathVersion == dispatchContext.pathVersion", guarded_send)
        self.assertIn("dispatchContext.listenerGeneration", guarded_send)
        self.assertIn("peerId.equals(binding.route.peerId)", self.service)
        self.assertIn("endpoint.equals(binding.route.endpoint)", self.service)
        self.assertIn("isLanChatPathAdmissionRejection", self.service)
        self.assertIn("!isLanChatPathAdmissionRejection(failure)", self.service)
        self.assertIn("targetBinding == null", guarded_send)
        self.assertIn("? dispatchContext.isCurrent()", guarded_send)
        self.assertNotIn("hasFreshVerifiedPeerRoute", guarded_send)

    def test_primary_and_fallback_reservations_are_refunded_only_for_stale_unsent_routes(self):
        self.assertIn("nextLanChatAttemptReservationTimestamp()", self.service)
        self.assertIn("store.markAttempt(messageId, peerId, attemptedEndpoint, \"\",", self.service)
        self.assertIn("store.markAttempt(messageId, peerId, endpointKey, \"primary-path-failed\",", self.service)
        self.assertIn("store.releaseAttemptReservation(messageId, peerId,", self.service)
        self.assertIn("!dispatchedAny && targetAttemptReservedAt > 0L", self.service)
        self.assertIn("isLanChatPathAdmissionRejection(failure)", self.service)
        self.assertIn("store.isTargetAcked(messageId, peerId)", self.service)
        self.assertIn("partial fragment window is a real send attempt", self.service)
        self.assertIn("targetBinding);", self.service)
        self.assertIn("enforceTargetBinding", self.service)
        self.assertIn("if (enforceTargetBinding)", self.service)


if __name__ == "__main__":
    unittest.main()
