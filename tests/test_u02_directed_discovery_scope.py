"""U-02 service send-path audit: preserve selected-IP scope during first discovery.

The harness imports the production server2.py/rescue2.py send functions from
isolated temporary copies and captures real UDP loopback datagrams. Only
interface-broadcast enumeration and destination construction are replaced
with deterministic loopback destinations; Outbox, discovery gates, packet
encoding, send helpers, and service call paths remain production code.
"""
import importlib.util
import os
from pathlib import Path
import shutil
import socket
import sqlite3
import sys
import tempfile
import threading
import time
import unittest

import lan_p2p_core as core


ROOT = Path(__file__).resolve().parents[1]
SECRET = "u02-directed-discovery-secret"


def _import_service(name, source_path):
    module_name = "u02_directed_discovery_" + name
    spec = importlib.util.spec_from_file_location(module_name, source_path)
    if spec is None or spec.loader is None:
        raise RuntimeError("cannot load service module " + name)
    module = importlib.util.module_from_spec(spec)
    sys.modules[module_name] = module
    spec.loader.exec_module(module)
    return module


class U02DirectedDiscoveryScopeTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls._module_root = tempfile.TemporaryDirectory(prefix="u02-service-imports-")
        root = Path(cls._module_root.name)
        cls.modules = {}
        sys.path.insert(0, str(ROOT))
        env_names = (
            "DF_CHAT_DB_PATH", "DF_CHAT_DIAG_LOG_PATH", "DF_CHAT_MODE",
            "DF_RESCUE_DB_PATH", "DF_RESCUE_DIAG_LOG_PATH",
            "DF_SERVER2_DIAG_LOG_PATH",
        )
        previous = {key: os.environ.get(key) for key in env_names}
        try:
            os.environ.update({
                "DF_CHAT_DB_PATH": str(root / "chat-import.sqlite3"),
                "DF_CHAT_DIAG_LOG_PATH": str(root / "chat-import.log"),
                "DF_CHAT_MODE": "standalone",
                "DF_RESCUE_DB_PATH": str(root / "rescue-import.sqlite3"),
                "DF_RESCUE_DIAG_LOG_PATH": str(root / "rescue-import.log"),
                "DF_SERVER2_DIAG_LOG_PATH": str(root / "server2-import.log"),
            })
            for name in ("server2", "rescue2"):
                service_dir = root / name
                service_dir.mkdir()
                copied = service_dir / (name + ".py")
                shutil.copy2(ROOT / (name + ".py"), copied)
                cls.modules[name] = _import_service(name, copied)
        finally:
            for key, value in previous.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    @classmethod
    def tearDownClass(cls):
        sys.path = [entry for entry in sys.path if entry != str(ROOT)]
        for module in cls.modules.values():
            logger = getattr(module, "_DIAG_LOGGER", None)
            if logger is not None:
                for handler in list(logger.handlers):
                    logger.removeHandler(handler)
                    handler.close()
        cls._module_root.cleanup()

    def setUp(self):
        self._case_dir = tempfile.TemporaryDirectory(prefix="u02-send-case-")
        self.db_path = str(Path(self._case_dir.name) / "outbox.sqlite3")
        self.sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.receiver = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.receiver.bind(("127.0.0.1", 0))
        self.receiver.settimeout(0.2)
        self.receiver_port = self.receiver.getsockname()[1]

    def tearDown(self):
        self.sender.close()
        self.receiver.close()
        self._case_dir.cleanup()

    def _destinations(self, seen_addresses):
        def build(addresses, _port):
            values = [str(ip) for ip in addresses]
            seen_addresses.extend(values)
            return [(ip, self.receiver_port) for ip in values]
        return build

    def _configure_server2(self):
        module = self.modules["server2"]
        module.CHAT_DEDUP_DB = self.db_path
        module.ALL_DEVICES_STATUS = {}
        module.PEER_NODE_ID = "u02-server2-sender"
        module.RESCUE_SECRET = SECRET
        module.UDP_LISTENER_SOCKET = self.sender
        module.UDP_CHAT_SEND_LOCK = threading.Lock()
        module._V2_RECOVERY_RETRY_LOCK = threading.Lock()
        module._V2_RECOVERY_WAKE_EVENT = threading.Event()
        module._lan_discovery_broadcast_addresses = lambda: ["127.0.0.1"]
        module._server2_interface_snapshot = lambda: [{
            "ifname": "u02-loopback", "local_ip": "127.0.0.1",
            "broadcast": "127.0.0.1",
        }]
        seen = []
        module.build_chat_discovery_destinations = self._destinations(seen)
        return module, seen

    def _configure_rescue2(self):
        module = self.modules["rescue2"]
        module._CHAT_DEDUP_DB = self.db_path
        module.PEER_NODE_ID = "u02-rescue2-sender"
        module.RESCUE_SECRET = SECRET
        module.UDP_LISTENER_SOCKET = self.sender
        module.UDP_CHAT_SEND_LOCK = threading.Lock()
        module._V2_RECOVERY_RETRY_LOCK = threading.Lock()
        module._V2_RECOVERY_WAKE_EVENT = threading.Event()
        module.get_subnet_broadcasts = lambda: ["127.0.0.1"]
        seen = []
        module.build_chat_discovery_destinations = self._destinations(seen)
        return module, seen

    def _receive_all(self, timeout_seconds=2.0):
        packets = []
        deadline = time.monotonic() + timeout_seconds
        while time.monotonic() < deadline:
            try:
                raw, source = self.receiver.recvfrom(65535)
                packets.append((raw, source))
            except socket.timeout:
                break
        return packets

    def _assert_discovery_open(self, scope, message_id):
        conn = sqlite3.connect(self.db_path)
        try:
            row = conn.execute(
                "SELECT state,delivery_deadline_ms FROM lan_outbox "
                "WHERE sender_scope=? AND message_id=?",
                (scope, message_id),
            ).fetchone()
        finally:
            conn.close()
        self.assertIsNotNone(row)
        self.assertEqual("discovery_pending", row[0])
        self.assertGreater(int(row[1]), int(time.time() * 1000))
        return row

    def test_server2_explicit_all_groupcast_keeps_lan_broadcast(self):
        module, seen = self._configure_server2()
        fixed_ids = module.resolve_target_devices("all")
        self.assertEqual([], fixed_ids)
        commands = module._build_version_aware_commands(
            fixed_ids, "chat_msg", "explicit groupcast", message_id="u02-server2-all",
            allow_discovery=True)
        self.assertEqual(1, len(commands))
        self.assertGreater(
            module.send_server2_v2_chat_from_outbox(commands[0], fixed_ids), 0)
        received = self._receive_all()
        self.assertTrue(received)
        self.assertEqual(["127.0.0.1"], seen)
        decoded = [core.decode_packet(raw, SECRET) for raw, _source in received]
        self.assertTrue(all(packet["type"] == "chat.message" for packet in decoded))
        self.assertTrue(all(packet["target_peer_id"] == "*" for packet in decoded))
        self.assertTrue(all(packet["body"] == "explicit groupcast" for packet in decoded))
        self._assert_discovery_open("server2", "u02-server2-all")

    def _run_server2_directed_unknown(self, body, message_id):
        module, seen = self._configure_server2()
        selected_ip = "192.0.2.77"
        fixed_ids = module.resolve_target_devices(selected_ip)
        self.assertEqual([], fixed_ids, "the selected IP has no HTTP device mapping")
        commands = module._build_version_aware_commands(
            fixed_ids, "chat_msg", body, message_id=message_id,
            allow_discovery=False)
        self.assertEqual(1, len(commands))
        self.assertEqual("*", core.decode_packet(
            commands[0].encode("utf-8"), SECRET)["target_peer_id"])
        sent = module.send_server2_v2_chat_from_outbox(commands[0], fixed_ids)
        self.assertGreater(sent, 0)
        received = self._receive_all()
        self.assertTrue(received, "expected a real UDP loopback datagram")
        self.assertEqual(["127.0.0.1"], seen)
        self.assertNotIn(selected_ip, seen,
                         "server2 discarded the explicit IP and used interface broadcast")
        decoded = [core.decode_packet(raw, SECRET) for raw, _source in received]
        self.assertTrue(all(packet["target_peer_id"] == "*" for packet in decoded))
        if len(body.encode("utf-8")) > 1200:
            self.assertTrue(all(packet["type"] == "chat.fragment" for packet in decoded))
            self.assertTrue(all(packet["fragment_count"] > 8 for packet in decoded))
        else:
            self.assertTrue(all(packet["type"] == "chat.message" for packet in decoded))
            self.assertTrue(all(packet["body"] == body for packet in decoded))
        self._assert_discovery_open("server2", message_id)
        self.assertTrue(core.acknowledge_outgoing_message(
            self.db_path, "server2", message_id, "u02-unknown-ack-peer"))
        return len(received), decoded

    def test_server2_directed_unknown_ip_is_broadened_to_lan_broadcast_short(self):
        count, decoded = self._run_server2_directed_unknown(
            "directed-only content", "u02-server2-short")
        self.assertGreaterEqual(count, 1)
        self.assertEqual("directed-only content", decoded[0]["body"])

    def test_server2_directed_unknown_ip_is_broadened_to_lan_broadcast_fragments(self):
        body = "L" * 12000
        count, decoded = self._run_server2_directed_unknown(
            body, "u02-server2-long")
        self.assertEqual(8, count)
        self.assertTrue(all(packet["type"] == "chat.fragment" for packet in decoded))
        self.assertTrue(all(packet["target_peer_id"] == "*" for packet in decoded))
        self.assertTrue(all(packet["fragment_count"] > 8 for packet in decoded))

    def _run_rescue2_directed_unknown(self, body):
        module, seen = self._configure_rescue2()
        self.assertTrue(core.ensure_outbox_retry_schema(self.db_path))
        selected_ip = "127.0.0.1"
        result = module.send_chat_v2(body, [selected_ip])
        self.assertTrue(result)
        received = self._receive_all()
        self.assertTrue(received, "expected a real UDP loopback datagram")
        self.assertEqual([selected_ip], seen,
                         "rescue2 should preserve the selected-IP discovery scope")
        decoded = [core.decode_packet(raw, SECRET) for raw, _source in received]
        self.assertTrue(all(packet["target_peer_id"] == "*" for packet in decoded))
        conn = sqlite3.connect(self.db_path)
        try:
            rows = conn.execute(
                "SELECT message_id FROM lan_outbox WHERE sender_scope='rescue2'").fetchall()
        finally:
            conn.close()
        self.assertEqual(1, len(rows))
        message_id = rows[0][0]
        self._assert_discovery_open("rescue2", message_id)
        self.assertTrue(core.acknowledge_outgoing_message(
            self.db_path, "rescue2", message_id, "u02-unknown-ack-peer"))
        return decoded

    def test_rescue2_directed_unknown_ip_stays_on_selected_ip_short(self):
        decoded = self._run_rescue2_directed_unknown(
            "selected-IP first-discovery content")
        self.assertTrue(all(packet["type"] == "chat.message" for packet in decoded))
        self.assertTrue(all(packet["body"] == "selected-IP first-discovery content"
                            for packet in decoded))

    def test_rescue2_directed_unknown_ip_stays_on_selected_ip_fragments(self):
        decoded = self._run_rescue2_directed_unknown("R" * 12000)
        self.assertEqual(8, len(decoded))
        self.assertTrue(all(packet["type"] == "chat.fragment" for packet in decoded))
        self.assertTrue(all(packet["fragment_count"] > 8 for packet in decoded))


if __name__ == "__main__":
    unittest.main()
