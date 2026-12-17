"""Deterministically verify whether standalone chat senders wake an idle retry worker.

The real service send_chat_v2 functions and real SQLite Outbox persistence are used.
Only network discovery send helpers are stubbed; the worker's Event.wait is observed.
"""
import importlib.util
import os
from pathlib import Path
import shutil
import socket
import sys
import tempfile
import threading
import time
import unittest
from unittest import mock

import lan_p2p_core as core

ROOT = Path(__file__).resolve().parents[1]


class ObservedEvent:
    def __init__(self):
        self._event = threading.Event()
        self.wait_entered = threading.Event()

    def wait(self, timeout=None):
        self.wait_entered.set()
        return self._event.wait(timeout)

    def set(self):
        self._event.set()

    def clear(self):
        self._event.clear()

    def is_set(self):
        return self._event.is_set()


class U06OutboxWakeTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(prefix="u06-imports-")
        cls.root = Path(cls.tmp.name)
        cls.modules = {}
        sys.path.insert(0, str(ROOT))
        env_names = ("DF_CHAT_DB_PATH", "DF_CHAT_DIAG_LOG_PATH", "DF_CHAT_MODE",
                     "DF_RESCUE_DB_PATH", "DF_RESCUE_DIAG_LOG_PATH")
        cls.previous = {key: os.environ.get(key) for key in env_names}
        os.environ.update({
            "DF_CHAT_DB_PATH": str(cls.root / "chat-import.sqlite3"),
            "DF_CHAT_DIAG_LOG_PATH": str(cls.root / "chat-import.log"),
            "DF_CHAT_MODE": "standalone",
            "DF_RESCUE_DB_PATH": str(cls.root / "rescue-import.sqlite3"),
            "DF_RESCUE_DIAG_LOG_PATH": str(cls.root / "rescue-import.log"),
        })
        try:
            for name in ("chat", "rescue2"):
                dest = cls.root / name
                dest.mkdir()
                source = ROOT / (name + ".py")
                copied = dest / (name + ".py")
                shutil.copy2(source, copied)
                spec = importlib.util.spec_from_file_location("u06_" + name, copied)
                module = importlib.util.module_from_spec(spec)
                sys.modules[spec.name] = module
                spec.loader.exec_module(module)
                cls.modules[name] = module
        finally:
            for key, value in cls.previous.items():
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
        cls.tmp.cleanup()

    def _exercise(self, name):
        module = self.modules[name]
        case_dir = tempfile.TemporaryDirectory(prefix="u06-case-")
        sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        worker = None
        try:
            db_path = str(Path(case_dir.name) / "outbox.sqlite3")
            if name == "chat":
                module.CHAT_DB = db_path
                scope = "chat.py"
            else:
                module._CHAT_DEDUP_DB = db_path
                scope = "rescue2"
            self.assertTrue(core.ensure_outbox_retry_schema(db_path))
            module.PEER_NODE_ID = "u06-sender-" + name
            module.RESCUE_SECRET = "u06-secret"
            module.UDP_LISTENER_SOCKET = sender
            module.UDP_CHAT_SEND_LOCK = threading.Lock()
            module._V2_STOP_EVENT = threading.Event()
            observed = ObservedEvent()
            module._V2_RECOVERY_WAKE_EVENT = observed
            module._V2_RECOVERY_RETRY_LOCK = threading.Lock()
            module._V2_RECOVERY_RETRY_PEERS = set()
            module._V2_FRAGMENT_WINDOW_PEERS = set()
            module._V2_RECOVERY_INFLIGHT = set()
            module._V2_RECOVERY_SCHEMA_READY = True

            worker = threading.Thread(target=module._retry_deferred_v2_peer_recoveries,
                                      daemon=True)
            worker.start()
            self.assertTrue(observed.wait_entered.wait(2), "worker did not enter Event.wait")

            message_id = "u06-" + name
            if name == "chat":
                with mock.patch.object(module, "get_peer_discovery_targets", return_value=[]), \
                     mock.patch.object(module, "send_discovery_broadcast_with_retries", return_value=0):
                    self.assertTrue(module.send_chat_v2("wake test", "U06", message_id))
            else:
                fake_uuid = mock.Mock(hex=message_id)
                with mock.patch.object(module.uuid, "uuid4", return_value=fake_uuid), \
                     mock.patch.object(module, "get_subnet_broadcasts", return_value=["127.0.0.1"]), \
                     mock.patch.object(module, "send_discovery_broadcast_with_retries", return_value=0):
                    self.assertTrue(module.send_chat_v2("wake test", []))

            stored = core.load_outgoing_message(db_path, scope, message_id)
            self.assertIsNotNone(stored, "send path did not persist its Outbox row")
            self.assertFalse(observed.is_set(),
                             "send path unexpectedly woke the already-idle recovery worker")
        finally:
            module._V2_STOP_EVENT.set()
            module._V2_RECOVERY_WAKE_EVENT.set()
            if worker is not None:
                worker.join(2)
            sender.close()
            case_dir.cleanup()

    def test_chat_standalone_outbox_write_does_not_wake_idle_worker(self):
        self._exercise("chat")

    def test_rescue2_outbox_write_does_not_wake_idle_worker(self):
        self._exercise("rescue2")


if __name__ == "__main__":
    unittest.main()
