import os
import sqlite3
import socket
import tempfile
import unittest
from unittest.mock import patch

from lan_p2p_core import (BoundedPacketDispatcher, DispatchedPacket,
                          complete_peer_challenge, record_peer, remember_peer_challenge)
from lan_p2p_network_paths import IPv4InterfacePath, IngressPath


PATH_A = IngressPath.from_interface(
    IPv4InterfacePath("u39a", "192.0.2.1", 24, "192.0.2.255", 11),
    "192.0.2.255")
PATH_B = IngressPath.from_interface(
    IPv4InterfacePath("u39b", "198.51.100.1", 24, "198.51.100.255", 12),
    "198.51.100.255")


class U39ObservationOrderTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.db = os.path.join(self.temp.name, "u39.sqlite")

    def tearDown(self):
        self.temp.cleanup()

    def test_late_old_observation_cannot_replace_new_endpoint(self):
        self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                    "192.0.2.10", 8888, ingress_path=PATH_A,
                                    observation_sequence=200))
        self.assertFalse(record_peer(self.db, "svc", "peer", "android", "svc",
                                     "192.0.2.9", 8888, ingress_path=PATH_A,
                                     observation_sequence=100))
        conn = sqlite3.connect(self.db)
        try:
            row = conn.execute(
                "SELECT endpoint_ip,last_observation_sequence FROM lan_peer_routes"
            ).fetchone()
        finally:
            conn.close()
        self.assertEqual(("192.0.2.10", 200), row)

    def test_ordering_isolated_per_peer_path(self):
        self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                    "192.0.2.10", 8888, ingress_path=PATH_A,
                                    observation_sequence=500))
        self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                    "198.51.100.10", 8888, ingress_path=PATH_B,
                                    observation_sequence=10))
        conn = sqlite3.connect(self.db)
        try:
            rows = conn.execute(
                "SELECT last_observation_sequence FROM lan_peer_routes"
            ).fetchall()
        finally:
            conn.close()
        self.assertEqual({10, 500}, {row[0] for row in rows})

    def test_newer_candidate_invalidates_older_challenge(self):
        self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                    "192.0.2.10", 8888, ingress_path=PATH_A,
                                    observation_sequence=300))
        self.assertTrue(remember_peer_challenge(
            self.db, "svc", "nonce", "peer", "192.0.2.10", 8888,
            expected_path=PATH_A))
        self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                    "192.0.2.11", 8888, ingress_path=PATH_A,
                                    observation_sequence=301))
        self.assertFalse(complete_peer_challenge(
            self.db, "svc", "nonce", "peer", "192.0.2.10", 8888,
            "android", "svc", ingress_path=PATH_A))

    def test_queued_newer_observation_invalidates_before_database_commit(self):
        self.assertTrue(remember_peer_challenge(
            self.db, "svc", "queued", "peer", "192.0.2.10", 8888,
            expected_path=PATH_A))
        self.assertFalse(complete_peer_challenge(
            self.db, "svc", "queued", "peer", "192.0.2.10", 8888,
            "android", "svc", ingress_path=PATH_A,
            prior_observation_sequence=1))

    def test_queued_packet_is_bound_to_original_listener_socket(self):
        listener = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        packet = DispatchedPacket({}, PATH_A, 1, 0, listener)
        try:
            self.assertTrue(packet.is_listener_current(listener))
            listener.close()
            self.assertFalse(packet.is_listener_current(listener))
        finally:
            try:
                listener.close()
            except OSError:
                pass

    def test_boot_identity_has_cross_process_fallback_without_proc_filesystem(self):
        import lan_p2p_core
        with patch("builtins.open", side_effect=OSError("proc unavailable")), \
                patch("lan_p2p_core.time.time", return_value=1_700_000_000.0), \
                patch("lan_p2p_core.time.monotonic", return_value=123.0):
            first = lan_p2p_core._read_system_boot_id()
        with patch("builtins.open", side_effect=OSError("proc unavailable")), \
                patch("lan_p2p_core.time.time", return_value=1_700_000_001.0), \
                patch("lan_p2p_core.time.monotonic", return_value=124.0):
            second = lan_p2p_core._read_system_boot_id()
        self.assertTrue(first.startswith("boot-time:"))
        self.assertEqual(first, second)

    def test_process_restart_preserves_watermark_and_challenge_until_os_reboot(self):
        import lan_p2p_core

        with patch("lan_p2p_core._read_system_boot_id", return_value="boot-a"):
            self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                        "192.0.2.10", 8888, ingress_path=PATH_A,
                                        observation_sequence=900))
            self.assertTrue(remember_peer_challenge(
                self.db, "svc", "pending", "peer", "192.0.2.10", 8888,
                expected_path=PATH_A))

        lan_p2p_core._PEER_ROUTE_SCHEMA_READY.discard(os.path.abspath(self.db))
        with patch("lan_p2p_core._read_system_boot_id", return_value="boot-a"):
            self.assertFalse(record_peer(self.db, "svc", "peer", "android", "svc",
                                         "192.0.2.11", 8888, ingress_path=PATH_A,
                                         observation_sequence=10))
            conn = sqlite3.connect(self.db)
            try:
                challenge_count = conn.execute(
                    "SELECT COUNT(*) FROM lan_peer_challenges WHERE receiver_scope='svc' AND nonce='pending'"
                ).fetchone()[0]
                watermark = conn.execute(
                    "SELECT last_observation_sequence FROM lan_peer_routes "
                    "WHERE receiver_scope='svc' AND peer_id='peer'"
                ).fetchone()[0]
            finally:
                conn.close()
            self.assertEqual(1, challenge_count)
            self.assertEqual(900, watermark)

        lan_p2p_core._PEER_ROUTE_SCHEMA_READY.discard(os.path.abspath(self.db))
        with patch("lan_p2p_core._read_system_boot_id", return_value="boot-b"):
            self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                        "192.0.2.11", 8888, ingress_path=PATH_A,
                                        observation_sequence=10))
            conn = sqlite3.connect(self.db)
            try:
                challenge_count = conn.execute(
                    "SELECT COUNT(*) FROM lan_peer_challenges WHERE receiver_scope='svc'"
                ).fetchone()[0]
                watermark = conn.execute(
                    "SELECT last_observation_sequence FROM lan_peer_routes "
                    "WHERE receiver_scope='svc' AND peer_id='peer'"
                ).fetchone()[0]
            finally:
                conn.close()
            self.assertEqual(0, challenge_count)
            self.assertEqual(10, watermark)

    def test_dispatcher_watermark_eviction_keeps_durable_challenge_ordering(self):
        self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                    "192.0.2.10", 8888, ingress_path=PATH_A,
                                    observation_sequence=100))
        self.assertTrue(remember_peer_challenge(
            self.db, "svc", "stale-after-eviction", "peer", "192.0.2.10", 8888,
            expected_path=PATH_A))
        self.assertTrue(record_peer(self.db, "svc", "peer", "android", "svc",
                                    "192.0.2.11", 8888, ingress_path=PATH_A,
                                    observation_sequence=101))

        dispatcher = BoundedPacketDispatcher(lambda envelope, sock, addr: None,
                                             "u39-eviction", peer_capacity=1)
        listener = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            for index in range(4097):
                peer_id = "peer" if index == 0 else "eviction-peer-" + str(index)
                dispatcher.submit({"type": "peer.hello", "sender_peer_id": peer_id},
                                   listener, ("127.0.0.1", 8888), PATH_A)
            with dispatcher._observation_lock:
                self.assertEqual(4096, len(dispatcher._latest_observations))
                self.assertNotIn(("peer", PATH_A.path_fingerprint),
                                 dispatcher._latest_observations)
        finally:
            dispatcher.close()
            listener.close()

        # Even after the dispatcher's bounded LRU forgets this peer, the SQLite
        # route watermark remains authoritative and rejects its older challenge.
        self.assertFalse(complete_peer_challenge(
            self.db, "svc", "stale-after-eviction", "peer", "192.0.2.10", 8888,
            "android", "svc", ingress_path=PATH_A,
            prior_observation_sequence=0, observation_sequence=102))

if __name__ == "__main__":
    unittest.main()
