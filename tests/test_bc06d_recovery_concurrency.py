import json
import os
import platform
import sqlite3
import tempfile
import threading
import time
import unittest
from concurrent.futures import ThreadPoolExecutor
from unittest.mock import patch

from lan_p2p_core import (
    CHAT_FRAGMENT_RAW_BYTES,
    _dispatch_recovery_packets,
    complete_peer_challenge,
    ensure_outbox_retry_schema,
    fragment_chat_message,
    load_recovery_snapshot,
    persist_outgoing_message,
    record_outgoing_fragment_ack,
    record_peer,
    remember_peer_challenge,
    send_outgoing_fragment_window,
)
from lan_p2p_network_paths import IPv4InterfacePath, IngressPath


class BC06DRecoveryConcurrencyTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory(prefix="bc06d-concurrency-")
        self.addCleanup(self.temp_dir.cleanup)
        self.db_path = os.path.join(self.temp_dir.name, "outbox.sqlite3")
        ensure_outbox_retry_schema(self.db_path)
        self.scope = "bc06d-test"
        self.peer_id = "peer-recipient"
        self.sender_id = "peer-sender"
        self.endpoint = ("192.0.2.20", 8888)
        self.path_a = IPv4InterfacePath("test0", "192.0.2.10", 24, "192.0.2.255", 7)
        self.path_b = IPv4InterfacePath("test1", "198.51.100.10", 24, "198.51.100.255", 8)
        self.ingress_a = self._activate(self.path_a, "challenge-a")

    def _activate(self, path, nonce):
        ingress = IngressPath.from_interface(path, path.broadcast_address)
        self.assertTrue(record_peer(
            self.db_path, self.scope, self.peer_id, "python", self.peer_id,
            self.endpoint[0], self.endpoint[1], "suspect", ingress_path=ingress))
        self.assertTrue(remember_peer_challenge(
            self.db_path, self.scope, nonce, self.peer_id,
            self.endpoint[0], self.endpoint[1], expected_path=path))
        self.assertTrue(complete_peer_challenge(
            self.db_path, self.scope, nonce, self.peer_id,
            self.endpoint[0], self.endpoint[1], "python", self.peer_id,
            ingress_path=ingress))
        return ingress

    def _persist(self, message_id, body):
        self.assertTrue(persist_outgoing_message(
            self.db_path, self.scope, self.sender_id, message_id,
            body, [self.peer_id], 123456789))

    def test_ack_and_route_mutations_wait_for_bounded_flight_commit_and_emit_metrics(self):
        message_id = "bc06d-lock-wait"
        body = "x" * (CHAT_FRAGMENT_RAW_BYTES * 10)
        self._persist(message_id, body)
        self.assertGreaterEqual(len(fragment_chat_message(
            message_id, self.peer_id, body, 123456789)), 9)

        send_started = threading.Event()
        release_send = threading.Event()
        ack_started = threading.Event()
        route_started = threading.Event()
        first_send_at = []
        sent_lock = threading.Lock()
        sent_count = []

        class FakeSocket:
            def sendto(self, payload, destination):
                with sent_lock:
                    sent_count.append((payload, destination))
                return len(payload)

        def blocking_path_send(sock, payload, destination, path):
            if not send_started.is_set():
                first_send_at.append(time.perf_counter())
                send_started.set()
                if not release_send.wait(5):
                    raise TimeoutError("test did not release bounded Path flight")
            return sock.sendto(payload, destination)

        def persist_fragment_ack():
            started = time.perf_counter()
            ack_started.set()
            bitmap = record_outgoing_fragment_ack(
                self.db_path, self.scope, message_id, self.peer_id, 0,
                self.endpoint[0], self.endpoint[1], ingress_path=self.ingress_a)
            return bitmap, (time.perf_counter() - started) * 1000.0

        def update_route():
            started = time.perf_counter()
            route_started.set()
            ingress_b = self._activate(self.path_b, "challenge-b")
            return ingress_b, (time.perf_counter() - started) * 1000.0

        sock = FakeSocket()
        with patch("lan_p2p_core.send_datagram_on_path", side_effect=blocking_path_send):
            with ThreadPoolExecutor(max_workers=3) as pool:
                dispatch_started = time.perf_counter()
                send_future = pool.submit(
                    send_outgoing_fragment_window,
                    sock, self.db_path, self.scope, message_id, self.peer_id,
                    body, 123456789, self.endpoint, self.sender_id,
                    "python", self.sender_id, "bc06d-secret",
                    mark_attempt=True, allow_fast_retry=True)
                self.assertTrue(send_started.wait(2), "dispatcher did not reach Path-bound egress")
                ack_future = pool.submit(persist_fragment_ack)
                route_future = pool.submit(update_route)
                self.assertTrue(ack_started.wait(2), "ACK worker did not start")
                self.assertTrue(route_started.wait(2), "Route update worker did not start")
                time.sleep(0.15)
                release_send.set()
                sent = send_future.result(timeout=8)
                dispatch_finished = time.perf_counter()
                ack_bitmap, ack_wait_ms = ack_future.result(timeout=8)
                ingress_b, route_wait_ms = route_future.result(timeout=8)

        writer_hold_proxy_ms = (dispatch_finished - first_send_at[0]) * 1000.0
        metrics = {
            "platform": platform.system(),
            "writer_hold_proxy_ms": round(writer_hold_proxy_ms, 2),
            "ack_wait_ms": round(ack_wait_ms, 2),
            "route_update_wait_ms": round(route_wait_ms, 2),
            "flight_datagrams": sent,
        }
        print("BC06D_SQLITE_LOCK_METRICS " + json.dumps(metrics, sort_keys=True))
        self.assertEqual(8, sent)
        self.assertEqual(8, len(sent_count))
        self.assertIsNotNone(ack_bitmap)
        self.assertNotEqual(self.ingress_a.path_fingerprint, ingress_b.path_fingerprint)
        self.assertGreaterEqual(writer_hold_proxy_ms, 100.0)
        self.assertGreaterEqual(ack_wait_ms, 100.0)
        self.assertGreaterEqual(route_wait_ms, 100.0)

    def test_same_immutable_snapshot_charges_at_most_one_retry_on_this_platform(self):
        message_id = "bc06d-single-attempt"
        self._persist(message_id, "single retry candidate")
        snapshot = load_recovery_snapshot(
            self.db_path, self.scope, message_id, self.peer_id)
        self.assertIsNotNone(snapshot)

        class FakeSocket:
            def __init__(self):
                self.lock = threading.Lock()
                self.sent = 0
            def sendto(self, payload, destination):
                with self.lock:
                    self.sent += 1
                return len(payload)

        sock = FakeSocket()
        with patch("lan_p2p_core.send_datagram_on_path",
                   side_effect=lambda target, payload, destination, path:
                       target.sendto(payload, destination)):
            def dispatch():
                return _dispatch_recovery_packets(
                    sock, self.db_path, snapshot, [b"one-retry"],
                    mark_attempt=True, allow_fast_retry=False)
            with ThreadPoolExecutor(max_workers=2) as pool:
                results = list(pool.map(lambda _index: dispatch(), range(2)))

        self.assertEqual(1, sum(results))
        self.assertEqual(1, sock.sent)
        conn = sqlite3.connect(self.db_path)
        try:
            attempts = conn.execute(
                "SELECT attempt_count FROM lan_outbox_targets "
                "WHERE message_id=? AND peer_id=?", (message_id, self.peer_id)
            ).fetchone()[0]
        finally:
            conn.close()
        self.assertEqual(1, attempts)


if __name__ == "__main__":
    unittest.main()
