"""U-28 reproduction harness against the real lan_p2p_core module.

These tests intentionally reproduce the current recovery dispatch behavior; they
are not assertions that sending to an unverified route is the desired contract.
Run locally from the repository root with:
    python -m unittest discover -s tests -p 'test_u28_recovery_loopback.py' -v
"""
import os
import socket
import sqlite3
import tempfile
import time
import unittest

from lan_p2p_core import (
    ensure_outbox_retry_schema,
    persist_outgoing_message,
    record_peer,
    list_due_outgoing_peers,
    list_known_peer_snapshot,
    scan_recovery_peer_snapshot,
    load_pending_outgoing_for_peer,
    mark_outgoing_attempt,
    encode_packet,
    decode_packet,
    send_outgoing_packet,
    send_outgoing_fragment_window,
    load_outgoing_fragment_targets_for_peer,
    peer_endpoint_matches,
)


class U28RecoveryLoopbackTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory(prefix="u28-recovery-loopback-")
        self.db_path = os.path.join(self.temp_dir.name, "outbox.sqlite3")
        self.sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.receiver_a = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.receiver_b = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.receiver_a.bind(("127.0.0.1", 0))
        self.receiver_b.bind(("127.0.0.1", 0))
        self.receiver_a.settimeout(1.0)
        self.receiver_b.settimeout(1.0)
        self.endpoint_a = self.receiver_a.getsockname()
        self.endpoint_b = self.receiver_b.getsockname()
        self.secret = "u28-loopback-test-secret"
        self.assertTrue(ensure_outbox_retry_schema(self.db_path))

    def tearDown(self):
        self.sender.close()
        self.receiver_a.close()
        self.receiver_b.close()
        self.temp_dir.cleanup()

    def _seed(self, message_id, body, peer_id="peer-u28"):
        self.assertTrue(record_peer(
            self.db_path, "server2", peer_id, "android", "android-main",
            self.endpoint_a[0], self.endpoint_a[1], status="active"))
        self.assertTrue(persist_outgoing_message(
            self.db_path, "server2", "server-u28", message_id, body, [peer_id],
            int(time.time() * 1000)))
        return peer_id

    def _expire_lease(self, peer_id):
        with sqlite3.connect(self.db_path) as conn:
            conn.execute(
                "UPDATE lan_peers SET lease_expires_at=?,status='suspect' "
                "WHERE receiver_scope='server2' AND peer_id=?",
                (time.time() - 1.0, peer_id))

    def _change_to_unverified_endpoint(self, peer_id):
        # A HELLO from a new endpoint updates the observed endpoint but leaves the
        # Peer suspect until the reverse challenge verifies the new route.
        self.assertTrue(record_peer(
            self.db_path, "server2", peer_id, "android", "android-main",
            self.endpoint_b[0], self.endpoint_b[1], status="suspect"))
        self._expire_lease(peer_id)

    def _short_packet(self, message_id, peer_id, body):
        return encode_packet({
            "type": "chat.message",
            "sender_peer_id": "server-u28",
            "sender_peer_type": "server2",
            "service_id": "server-u28",
            "target_peer_id": peer_id,
            "message_id": message_id,
            "created_at_ms": int(time.time() * 1000),
            "body": body,
        }, self.secret)

    def _dispatch_short_like_recovery_worker(self, row, peer_id):
        endpoint = (row["endpoint_ip"], int(row["endpoint_port"]))
        admitted = mark_outgoing_attempt(
            self.db_path, row["message_id"], peer_id,
            endpoint[0], endpoint[1], allow_fast_retry=False)
        self.assertTrue(admitted)
        raw = self._short_packet(row["message_id"], peer_id, row["body"])
        self.assertTrue(send_outgoing_packet(
            self.sender, raw, endpoint, self.db_path, "server2",
            row["message_id"], peer_id))
        return endpoint

    def test_active_lease_positive_control_sends_to_verified_endpoint(self):
        peer_id = self._seed("u28-active-control", "active route body")
        pending_peers, known_peers = scan_recovery_peer_snapshot(
            self.db_path, "server2")
        self.assertIn(peer_id, pending_peers)
        self.assertEqual("active", known_peers[peer_id]["status"])
        rows = load_pending_outgoing_for_peer(self.db_path, "server2", peer_id)
        self.assertEqual(1, len(rows))

        endpoint = self._dispatch_short_like_recovery_worker(rows[0], peer_id)
        raw, _source = self.receiver_a.recvfrom(4096)
        decoded = decode_packet(raw, self.secret)
        self.assertEqual(self.endpoint_a, endpoint)
        self.assertEqual("u28-active-control", decoded["message_id"])
        self.assertTrue(peer_endpoint_matches(
            self.db_path, "server2", peer_id,
            self.endpoint_a[0], self.endpoint_a[1]))

    def test_short_retry_scan_snapshot_can_dispatch_to_new_suspect_expired_route(self):
        peer_id = self._seed("u28-short-race", "short body")

        # The worker's due scan sees the old active lease. Before it obtains the
        # peer snapshot, a new HELLO changes the stored endpoint to an unverified
        # route and the lease expires.
        def due_loader(db_path, sender_scope, limit=500):
            due = list_due_outgoing_peers(db_path, sender_scope, limit=limit)
            self.assertIn(peer_id, due)
            self._change_to_unverified_endpoint(peer_id)
            return due

        pending_peers, known_peers = scan_recovery_peer_snapshot(
            self.db_path, "server2", due_peer_loader=due_loader,
            known_peer_loader=list_known_peer_snapshot)
        self.assertIn(peer_id, pending_peers)
        self.assertEqual("suspect", known_peers[peer_id]["status"])
        self.assertLess(known_peers[peer_id]["lease_expires_at"], time.time())

        rows = load_pending_outgoing_for_peer(self.db_path, "server2", peer_id)
        self.assertEqual(["u28-short-race"], [row["message_id"] for row in rows])
        endpoint = self._dispatch_short_like_recovery_worker(rows[0], peer_id)

        raw, source = self.receiver_b.recvfrom(4096)
        decoded = decode_packet(raw, self.secret)
        self.assertEqual(self.endpoint_b, endpoint)
        self.assertEqual("u28-short-race", decoded["message_id"])
        self.assertFalse(peer_endpoint_matches(
            self.db_path, "server2", peer_id,
            self.endpoint_b[0], self.endpoint_b[1]))
        with self.assertRaises(socket.timeout):
            self.receiver_a.recvfrom(4096)

    def test_fragment_retry_scan_can_dispatch_to_new_suspect_expired_route(self):
        peer_id = self._seed("u28-fragment-race", "x" * 4000)

        # Establish real message-scoped endpoint evidence at endpoint A.
        initial_count = send_outgoing_fragment_window(
            self.sender, self.db_path, "server2", "u28-fragment-race", peer_id,
            "x" * 4000, int(time.time() * 1000), self.endpoint_a,
            "server-u28", "server2", "server-u28", self.secret,
            mark_attempt=True, allow_fast_retry=True)
        self.assertEqual(8, initial_count)
        for _ in range(initial_count):
            self.receiver_a.recvfrom(4096)

        # Make the persisted retry due, then change the Peer record to a new
        # suspect endpoint. The scan's fragment branch admits historical work.
        with sqlite3.connect(self.db_path) as conn:
            conn.execute(
                "UPDATE lan_outbox_targets SET last_attempt_at=0 "
                "WHERE message_id='u28-fragment-race' AND peer_id=?", (peer_id,))
        self._change_to_unverified_endpoint(peer_id)

        pending_peers, known_peers = scan_recovery_peer_snapshot(
            self.db_path, "server2", known_peer_loader=list_known_peer_snapshot)
        self.assertIn(peer_id, pending_peers)
        self.assertEqual("suspect", known_peers[peer_id]["status"])

        rows = load_pending_outgoing_for_peer(self.db_path, "server2", peer_id)
        self.assertEqual(["u28-fragment-race"], [row["message_id"] for row in rows])
        row = rows[0]
        sent = send_outgoing_fragment_window(
            self.sender, self.db_path, "server2", row["message_id"], peer_id,
            row["body"], row["created_at_ms"],
            (row["endpoint_ip"], int(row["endpoint_port"])),
            "server-u28", "server2", "server-u28", self.secret,
            mark_attempt=True, allow_fast_retry=False)
        self.assertEqual(8, sent)

        received = [self.receiver_b.recvfrom(4096)[0] for _ in range(sent)]
        decoded = [decode_packet(raw, self.secret) for raw in received]
        self.assertTrue(all(packet["message_id"] == "u28-fragment-race"
                            for packet in decoded))
        self.assertTrue(all(packet["type"] == "chat.fragment" for packet in decoded))
        for packet in decoded:
            self.assertFalse(peer_endpoint_matches(
                self.db_path, "server2", peer_id,
                self.endpoint_b[0], self.endpoint_b[1]))

    def test_fragment_target_helper_pins_last_successful_endpoint_when_peer_is_suspect(self):
        peer_id = self._seed("u28-fragment-pinned", "y" * 4000)
        sent = send_outgoing_fragment_window(
            self.sender, self.db_path, "server2", "u28-fragment-pinned", peer_id,
            "y" * 4000, int(time.time() * 1000), self.endpoint_a,
            "server-u28", "server2", "server-u28", self.secret,
            mark_attempt=True, allow_fast_retry=True)
        self.assertEqual(8, sent)
        for _ in range(sent):
            self.receiver_a.recvfrom(4096)

        self._change_to_unverified_endpoint(peer_id)
        rows = load_outgoing_fragment_targets_for_peer(
            self.db_path, "server2", peer_id)
        self.assertEqual(1, len(rows))
        # The dedicated fragment-window path preserves the last successfully
        # used endpoint; contrast this with the generic pending-row loader above.
        self.assertEqual(self.endpoint_a[0], rows[0]["endpoint_ip"])
        self.assertEqual(self.endpoint_a[1], rows[0]["endpoint_port"])


if __name__ == "__main__":
    unittest.main()
