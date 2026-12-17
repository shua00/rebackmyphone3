import logging
import os
import tempfile
import unittest
from unittest import mock

import server2
from lan_p2p_network_paths import IPv4InterfacePath


class Server2DiagnosticLoggingTest(unittest.TestCase):
    def test_diag_event_redacts_message_body_and_authentication_material(self):
        rendered = server2._format_server2_diag_event("chat_ack_rx", {
            "message_id": "message-1",
            "peer_id": "peer-1",
            "source_ip": "192.168.1.230",
            "body": "private chat text",
            "token": "secret-token",
            "nonce": "challenge-nonce",
            "accepted": True,
        })
        self.assertIn("message_id", rendered)
        self.assertIn("192.168.1.230", rendered)
        self.assertNotIn("private chat text", rendered)
        self.assertNotIn("secret-token", rendered)
        self.assertNotIn("challenge-nonce", rendered)

    def test_diag_event_honors_explicit_warning_level(self):
        with mock.patch.object(server2, "SERVER2_DIAG_LOGGER") as logger:
            logger.handlers = [object()]
            server2._diag_event("udp_v2_packet_rejected", logging.WARNING,
                                source_ip="192.168.1.230", error_type="ValueError",
                                error_reason="invalid fragment data")
            logger.log.assert_called_once_with(
                logging.WARNING, "%s", server2._format_server2_diag_event(
                    "udp_v2_packet_rejected", {
                        "source_ip": "192.168.1.230", "error_type": "ValueError",
                        "error_reason": "invalid fragment data"}))

    def test_rotating_file_handler_writes_and_bounds_diagnostic_history(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "server2_runtime.log")
            handler = server2._build_server2_diag_handler(
                path, max_bytes=220, backup_count=2)
            logger = logging.getLogger("server2.diag.test." + str(id(handler)))
            logger.setLevel(logging.INFO)
            logger.addHandler(handler)
            try:
                for index in range(12):
                    logger.info("%s", server2._format_server2_diag_event(
                        "test_event", {"message_id": "m{}".format(index),
                                       "source_ip": "192.168.1.230",
                                       "status": "persisted"}))
                handler.flush()
                self.assertTrue(os.path.isfile(path))
                self.assertTrue(os.path.isfile(path + ".1"))
            finally:
                logger.removeHandler(handler)
                handler.close()

    def test_discovery_uses_explicit_interface_broadcasts_without_global_fanout(self):
        paths = (
            IPv4InterfacePath("Wi-Fi", "192.168.1.178", 24, "192.168.1.255"),
        )
        with mock.patch.dict(os.environ, {}, clear=True):
            with mock.patch.object(server2, "enumerate_ipv4_paths", return_value=paths):
                self.assertEqual(("192.168.1.255",),
                    server2._lan_discovery_broadcast_addresses())

    def test_discovery_uses_limited_broadcast_only_when_no_interface_broadcast_exists(self):
        with mock.patch.dict(os.environ, {}, clear=True):
            with mock.patch.object(server2, "enumerate_ipv4_paths", return_value=()):
                self.assertEqual(("255.255.255.255",),
                    server2._lan_discovery_broadcast_addresses())

    def test_interface_snapshot_preserves_each_active_ipv4_path(self):
        paths = (
            IPv4InterfacePath("Wi-Fi", "192.168.1.178", 24, "192.168.1.255"),
            IPv4InterfacePath("V2Ray", "172.20.112.1", 20, "172.20.127.255"),
        )
        with mock.patch.object(server2, "enumerate_ipv4_paths", return_value=paths):
            snapshot = server2._server2_interface_snapshot()
        self.assertEqual(2, len(snapshot))
        self.assertEqual(
            [("Wi-Fi", "192.168.1.178", "192.168.1.255"),
             ("V2Ray", "172.20.112.1", "172.20.127.255")],
            [(item["interface"], item["address"], item["broadcast"]) for item in snapshot])


if __name__ == "__main__":
    unittest.main()
