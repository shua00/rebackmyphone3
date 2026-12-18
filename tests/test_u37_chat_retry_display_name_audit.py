import importlib
import os
import sqlite3
import tempfile
import unittest
from unittest import mock

import lan_p2p_core


class U37ChatRetryDisplayNameTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tempdir = tempfile.TemporaryDirectory(prefix="u37-chat-display-")
        cls.temp_db = os.path.join(cls.tempdir.name, "chat_history.sqlite3")
        original_connect = sqlite3.connect

        def redirected_connect(path, *args, **kwargs):
            if str(path).endswith("chat_history.sqlite3"):
                path = cls.temp_db
            return original_connect(path, *args, **kwargs)

        with mock.patch.object(
                lan_p2p_core, "load_stable_peer_id", return_value="chat-peer-u37"), \
             mock.patch("sqlite3.connect", side_effect=redirected_connect):
            cls.chat = importlib.import_module("chat")

        cls.chat.CHAT_DB = cls.temp_db
        cls.chat.UDP_LISTENER_SOCKET = None

    @classmethod
    def tearDownClass(cls):
        cls.tempdir.cleanup()

    def setUp(self):
        self.chat = self.chat_module = self.__class__.chat
        self.chat._V2_RECOVERY_RETRY_PEERS.clear()
        self.chat._V2_RECOVERY_INFLIGHT.clear()
        self.chat.UDP_LISTENER_SOCKET = None

    def test_initial_dynamic_guest_name_is_replaced_by_web_guest_on_short_and_long_retry(self):
        self.assertIn('const myName = "Guest_"', self.chat.HTML_PAGE)
        self.assertIn("sender: myName", self.chat.HTML_PAGE)

        initial_packets = []

        def capture_initial(packet, _secret):
            initial_packets.append(dict(packet))
            return b"initial-wire"

        with mock.patch.object(self.chat, "list_known_peer_snapshot", return_value=[]), \
             mock.patch.object(self.chat, "max_peer_id_budget_probe", return_value="peer-budget"), \
             mock.patch.object(self.chat, "encode_packet", side_effect=capture_initial), \
             mock.patch.object(self.chat, "persist_outgoing_message", return_value=True):
            self.assertTrue(self.chat.send_chat_v2("first message", "Guest_417", "u37-msg-1"))

        self.assertEqual("Guest_417", initial_packets[0]["display_name"])

        short_retry_packets = []

        def capture_short_retry(packet, _secret):
            short_retry_packets.append(dict(packet))
            return b"retry-wire"

        short_row = {
            "message_id": "u37-msg-1",
            "created_at_ms": 123456,
            "body": "first message",
            "endpoint_ip": "192.0.2.37",
            "endpoint_port": 8888,
        }
        with mock.patch.object(self.chat, "load_pending_outgoing_for_peer",
                               return_value=[short_row]), \
             mock.patch.object(self.chat, "encode_packet", side_effect=capture_short_retry), \
             mock.patch.object(self.chat, "mark_outgoing_attempt", return_value=True), \
             mock.patch.object(self.chat, "send_outgoing_packet", return_value=True):
            self.chat._resume_pending_v2_for_peer(
                object(), "peer-u37-target", ("192.0.2.37", 8888))

        self.assertEqual("Web_Guest", short_retry_packets[0]["display_name"])

        long_retry_calls = []
        long_row = dict(short_row)
        long_row.update(message_id="u37-msg-long", body="x" * 5000)

        with mock.patch.object(self.chat, "load_pending_outgoing_for_peer",
                               return_value=[long_row]), \
             mock.patch.object(self.chat, "encode_packet", side_effect=ValueError("packet too large")), \
             mock.patch.object(self.chat, "send_outgoing_fragment_window",
                               side_effect=lambda *args, **kwargs: long_retry_calls.append(
                                   {"args": args, "kwargs": kwargs})):
            self.chat._resume_pending_v2_for_peer(
                object(), "peer-u37-target", ("192.0.2.37", 8888))

        self.assertEqual(1, len(long_retry_calls))
        self.assertEqual("Web_Guest", long_retry_calls[0]["kwargs"]["display_name"])


if __name__ == "__main__":
    unittest.main()
