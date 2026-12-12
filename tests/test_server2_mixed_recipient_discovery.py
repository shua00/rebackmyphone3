import sqlite3
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from lan_p2p_core import (
    acknowledge_outgoing_message,
    begin_outgoing_discovery_window,
    is_outgoing_discovery_pending,
    persist_outgoing_message,
)


ROOT = Path(__file__).resolve().parents[1]


class Server2MixedRecipientDiscoveryTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.db_path = str(Path(self.temp_dir.name) / "chat.db")

    def tearDown(self):
        self.temp_dir.cleanup()

    def _outbox_state(self, message_id):
        with sqlite3.connect(self.db_path) as conn:
            return conn.execute(
                "SELECT state,delivery_deadline_ms FROM lan_outbox WHERE message_id=?",
                (message_id,),
            ).fetchone()

    def _targets(self, message_id):
        with sqlite3.connect(self.db_path) as conn:
            return dict(conn.execute(
                "SELECT peer_id,status FROM lan_outbox_targets WHERE message_id=?",
                (message_id,),
            ).fetchall())

    def test_groupcast_keeps_known_targets_and_admits_new_peer_only_inside_window(self):
        with patch("lan_p2p_core.time.time", return_value=1000.0):
            self.assertTrue(persist_outgoing_message(
                self.db_path, "server2", "server2-id", "mixed-group",
                "hello group", ["known-zte", "known-note8"],
                allow_discovery=True,
            ))
            state, deadline = self._outbox_state("mixed-group")
            self.assertEqual(state, "discovery_pending")
            self.assertEqual(deadline, 0)
            self.assertTrue(begin_outgoing_discovery_window(
                self.db_path, "server2", "mixed-group"))
            self.assertTrue(is_outgoing_discovery_pending(
                self.db_path, "server2", "mixed-group"))
            self.assertTrue(acknowledge_outgoing_message(
                self.db_path, "server2", "mixed-group", "known-zte"))
            self.assertTrue(acknowledge_outgoing_message(
                self.db_path, "server2", "mixed-group", "unknown-r4x"))

        self.assertEqual(self._targets("mixed-group"), {
            "known-zte": "acked",
            "known-note8": "pending",
            "unknown-r4x": "acked",
        })

        with patch("lan_p2p_core.time.time", return_value=1011.0):
            self.assertFalse(is_outgoing_discovery_pending(
                self.db_path, "server2", "mixed-group"))
            self.assertFalse(acknowledge_outgoing_message(
                self.db_path, "server2", "mixed-group", "late-peer"))
        self.assertNotIn("late-peer", self._targets("mixed-group"))
        self.assertEqual(self._outbox_state("mixed-group")[0], "pending")

    def test_individual_fixed_recipient_does_not_open_unknown_peer_admission(self):
        with patch("lan_p2p_core.time.time", return_value=1000.0):
            self.assertTrue(persist_outgoing_message(
                self.db_path, "server2", "server2-id", "individual",
                "private target", ["known-r4x"],
            ))
            self.assertEqual(self._outbox_state("individual")[0], "pending")
            self.assertFalse(begin_outgoing_discovery_window(
                self.db_path, "server2", "individual"))
            self.assertFalse(acknowledge_outgoing_message(
                self.db_path, "server2", "individual", "other-peer"))
            self.assertTrue(acknowledge_outgoing_message(
                self.db_path, "server2", "individual", "known-r4x"))

    def test_groupcast_does_not_append_global_broadcast_when_interface_paths_exist(self):
        source = (ROOT / "server2.py").read_text(encoding="utf-8")
        self.assertIn('discovery_addresses = list(_lan_discovery_broadcast_addresses())', source)
        self.assertNotIn('list(_lan_discovery_broadcast_addresses()) + ["255.255.255.255"]', source)

    def test_server2_groupcast_dispatches_fixed_and_bounded_discovery_paths(self):
        source = (ROOT / "server2.py").read_text(encoding="utf-8")
        self.assertIn(
            'allow_discovery=(target_ip in ("all", "255.255.255.255") or not target_ip)',
            source,
        )
        self.assertIn('discovery_pending = stored.get("state") == "discovery_pending"', source)
        self.assertIn("if discovery_pending:", source)
        self.assertIn("send_outbox_to_active_peers(", source)
        self.assertIn("send_discovery_broadcast_with_retries(", source)
        self.assertIn("send_discovery_fragment_window(", source)
        self.assertIn('discovery_pending = is_outgoing_discovery_pending(', source)
        self.assertIn('(active_route or sent_endpoint_route or discovery_pending)', source)
        self.assertIn("discovery_destinations", source)
        self.assertIn("_server2_interface_snapshot()", source)


if __name__ == "__main__":
    unittest.main()
