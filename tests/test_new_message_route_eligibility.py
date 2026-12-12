import sqlite3
import tempfile
import unittest
from pathlib import Path

from lan_p2p_core import (
    persist_outgoing_message,
    record_peer,
    send_outbox_to_active_peers,
)


class _RecordingSocket:
    def __init__(self):
        self.sent = []

    def sendto(self, payload, destination):
        self.sent.append((bytes(payload), destination))
        return len(payload)


class NewMessageRouteEligibilityTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.db_path = str(Path(self.temp.name) / "chat.sqlite3")
        self.sock = _RecordingSocket()

    def tearDown(self):
        self.temp.cleanup()

    def _persist_message(self, message_id, peer_id):
        self.assertTrue(record_peer(
            self.db_path, "server2", peer_id, "android", "android-main",
            "192.168.10.20", 8888, status="active"))
        self.assertTrue(persist_outgoing_message(
            self.db_path, "server2", "server2-node", message_id,
            "hello", [peer_id], created_at_ms=1_800_000_000_000))

    def test_new_message_dispatch_requires_active_unexpired_peer_lease(self):
        self._persist_message("active-message", "peer-active")
        self._persist_message("expired-message", "peer-expired")
        with sqlite3.connect(self.db_path) as conn:
            conn.execute(
                "UPDATE lan_peers SET lease_expires_at=0 "
                "WHERE receiver_scope='server2' AND peer_id='peer-expired'")

        packet = {
            "type": "chat.message",
            "sender_peer_id": "server2-node",
            "sender_peer_type": "server2",
            "service_id": "server2-node",
            "target_peer_id": "*",
            "message_id": "active-message",
            "created_at_ms": 1_800_000_000_000,
            "display_name": "server2",
            "body": "hello",
        }
        self.assertEqual(1, send_outbox_to_active_peers(
            self.sock, self.db_path, "server2", "active-message",
            packet, "test-secret", attempts=1))
        self.assertEqual(1, len(self.sock.sent))
        self.assertEqual(("192.168.10.20", 8888), self.sock.sent[0][1])

        packet["message_id"] = "expired-message"
        self.assertEqual(0, send_outbox_to_active_peers(
            self.sock, self.db_path, "server2", "expired-message",
            packet, "test-secret", attempts=1))
        self.assertEqual(1, len(self.sock.sent))

    def test_all_python_long_message_first_dispatch_paths_require_active_routes(self):
        root = Path(__file__).resolve().parents[1]
        cases = (
            ("server2.py", "send_server2_v2_chat_from_outbox"),
            ("rescue2.py", "send_chat_v2"),
            ("chat.py", "send_chat_v2"),
        )
        import ast
        for filename, function_name in cases:
            source = (root / filename).read_text(encoding="utf-8")
            module = ast.parse(source, filename=filename)
            node = next(item for item in module.body
                        if isinstance(item, ast.FunctionDef)
                        and item.name == function_name)
            body = ast.get_source_segment(source, node)
            self.assertIn("load_active_pending_targets", body, filename)
            self.assertIn("active_targets =", body, filename)
            self.assertTrue(
                "for peer_id in target_ids" in body
                or "for peer_id in fixed_target_ids" in body,
                filename,
            )
            self.assertNotIn("for peer in peer_snapshot:", body, filename)

    def test_python_groupcast_keeps_known_targets_and_opens_bounded_discovery(self):
        root = Path(__file__).resolve().parents[1]
        rescue = (root / "rescue2.py").read_text(encoding="utf-8")
        self.assertIn("created, allow_discovery=broadcast_all", rescue)
        self.assertIn("if broadcast_all:", rescue)
        self.assertIn("elif selected_ips and not broadcast_all:", rescue)
        self.assertIn("send_discovery_broadcast_with_retries(", rescue)
        self.assertIn("send_discovery_fragment_window(", rescue)

        standalone = (root / "chat.py").read_text(encoding="utf-8")
        self.assertIn("created, allow_discovery=True", standalone)
        self.assertIn("targets = list(get_peer_discovery_targets())", standalone)
        self.assertIn("send_discovery_broadcast_with_retries(", standalone)
        self.assertIn("send_discovery_fragment_window(", standalone)

    def test_groupcast_discovery_dispatch_precedes_fixed_target_unicast(self):
        root = Path(__file__).resolve().parents[1]
        server = (root / "server2.py").read_text(encoding="utf-8")
        server_start = server.index("def send_server2_v2_chat_from_outbox")
        server_end = server.index("\n\n_V2_PACKET_DISPATCHER", server_start)
        server_sender = server[server_start:server_end]
        self.assertLess(
            server_sender.index("send_discovery_broadcast_with_retries("),
            server_sender.index("send_outbox_to_active_peers("),
        )
        self.assertLess(
            server_sender.index("send_discovery_fragment_window("),
            server_sender.index("load_active_pending_targets("),
        )

        rescue = (root / "rescue2.py").read_text(encoding="utf-8")
        rescue_start = rescue.index("def send_chat_v2")
        rescue_end = rescue.index("\n\n_V2_PACKET_DISPATCHER", rescue_start)
        rescue_sender = rescue[rescue_start:rescue_end]
        rescue_dispatch = rescue_sender[rescue_sender.index("sock = UDP_LISTENER_SOCKET"):]
        self.assertLess(rescue_dispatch.index("if broadcast_all:"), rescue_dispatch.index("if target_ids:"))

        standalone = (root / "chat.py").read_text(encoding="utf-8")
        chat_start = standalone.index("def send_chat_v2")
        chat_end = standalone.index("\n\n# UDP 监听线程", chat_start)
        chat_sender = standalone[chat_start:chat_end]
        chat_dispatch = chat_sender[chat_sender.index("sock = UDP_LISTENER_SOCKET"):]
        self.assertLess(
            chat_dispatch.index("targets = list(get_peer_discovery_targets())"),
            chat_dispatch.index("if target_ids:"),
        )


if __name__ == "__main__":
    unittest.main()
