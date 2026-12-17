"""U-06 reproduction: standalone sender persists Outbox without waking idle retry worker."""
import importlib.util
import os
from pathlib import Path
import shutil
import sqlite3
import sys
import tempfile
import threading
import time
import unittest

import lan_p2p_core as core


ROOT = Path(__file__).resolve().parents[1]
SECRET = "u06-recovery-wake-secret"


class FakeSocket:
    def __init__(self):
        self.sent = []

    def fileno(self):
        return 7

    def sendto(self, data, address):
        self.sent.append((bytes(data), address))
        return len(data)


class ObservedEvent:
    def __init__(self, initially_set=True):
        self._event = threading.Event()
        if initially_set:
            self._event.set()
        self._lock = threading.Lock()
        self.wait_calls = []
        self.idle_wait_entered = threading.Event()

    def wait(self, timeout=None):
        with self._lock:
            self.wait_calls.append(timeout)
            if timeout is None and len(self.wait_calls) >= 2:
                self.idle_wait_entered.set()
        return self._event.wait(timeout)

    def set(self):
        self._event.set()

    def clear(self):
        self._event.clear()

    def is_set(self):
        return self._event.is_set()


def _load_module(module_name, source_path):
    spec = importlib.util.spec_from_file_location(module_name, source_path)
    if spec is None or spec.loader is None:
        raise RuntimeError("cannot load " + module_name)
    module = importlib.util.module_from_spec(spec)
    sys.modules[module_name] = module
    spec.loader.exec_module(module)
    return module


class U06RecoveryWakeAuditTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls._module_root = tempfile.TemporaryDirectory(prefix="u06-service-import-")
        root = Path(cls._module_root.name)
        sys.path.insert(0, str(ROOT))
        env_names = (
            "DF_CHAT_DB_PATH", "DF_CHAT_DIAG_LOG_PATH", "DF_CHAT_MODE",
            "DF_RESCUE_DB_PATH", "DF_RESCUE_DIAG_LOG_PATH",
            "DF_SERVER2_DIAG_LOG_PATH",
        )
        previous = {key: os.environ.get(key) for key in env_names}
        try:
            paths = {}
            for name in ("server2", "rescue2", "chat"):
                service_root = root / name
                service_root.mkdir()
                source = service_root / (name + ".py")
                shutil.copy2(ROOT / (name + ".py"), source)
                paths[name] = source
            os.environ.update({
                "DF_CHAT_DB_PATH": str(root / "chat-import.sqlite3"),
                "DF_CHAT_DIAG_LOG_PATH": str(root / "chat-import.log"),
                "DF_CHAT_MODE": "standalone",
                "DF_RESCUE_DB_PATH": str(root / "rescue-import.sqlite3"),
                "DF_RESCUE_DIAG_LOG_PATH": str(root / "rescue-import.log"),
                "DF_SERVER2_DIAG_LOG_PATH": str(root / "server2-import.log"),
            })
            cls.server2 = _load_module("u06_server2", paths["server2"])
            cls.rescue2 = _load_module("u06_rescue2", paths["rescue2"])
            cls.chat = _load_module("u06_chat", paths["chat"])
        finally:
            for key, value in previous.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    @classmethod
    def tearDownClass(cls):
        sys.path = [entry for entry in sys.path if entry != str(ROOT)]
        for module in (cls.server2, cls.rescue2, cls.chat):
            for logger_name in ("SERVER2_DIAG_LOGGER", "_DIAG_LOGGER"):
                logger = getattr(module, logger_name, None)
                if logger is not None:
                    for handler in list(logger.handlers):
                        logger.removeHandler(handler)
                        handler.close()
        cls._module_root.cleanup()

    def _configure_worker(self, module, db_path, scope, peer_id):
        core.ensure_outbox_retry_schema(db_path)
        module.PEER_NODE_ID = peer_id
        module.RESCUE_SECRET = SECRET
        module.UDP_LISTENER_SOCKET = FakeSocket()
        module.UDP_CHAT_SEND_LOCK = threading.Lock()
        module._V2_STOP_EVENT = threading.Event()
        module._V2_RECOVERY_WAKE_EVENT = ObservedEvent(initially_set=True)
        module._V2_RECOVERY_RETRY_LOCK = threading.RLock()
        module._V2_RECOVERY_RETRY_PEERS = set()
        module._V2_FRAGMENT_WINDOW_PEERS = set()
        module._V2_RECOVERY_INFLIGHT = set()
        module._V2_RECOVERY_SCHEMA_READY = True
        module._V2_LISTENER_READY_EVENT = threading.Event()
        module._V2_LISTENER_READY_EVENT.set()
        module.print_lock = threading.Lock()
        module._diag_event = lambda *args, **kwargs: None
        if hasattr(module, "_diag_exception"):
            module._diag_exception = lambda *args, **kwargs: None
        if scope == "server2":
            module.CHAT_DEDUP_DB = db_path
            module.UDP_LISTEN_PORT = 8887
            module._lan_discovery_broadcast_addresses = lambda: ["127.0.0.1"]
            module._server2_interface_snapshot = lambda: []
        elif scope == "rescue2":
            module._CHAT_DEDUP_DB = db_path
            module.UDP_PORT = 8889
            module.get_subnet_broadcasts = lambda: ["127.0.0.1"]
        else:
            module.CHAT_DB = db_path
            module.UDP_PORT = 8890
            module.get_peer_discovery_targets = lambda: ["127.0.0.1"]
        module.build_chat_discovery_destinations = (
            lambda addresses, port: [("127.0.0.1", 8888)])
        scan_lock = threading.Lock()
        scan_state = {"count": 0}
        original_scan = module.scan_recovery_peer_snapshot

        def tracked_scan(*args, **kwargs):
            result = original_scan(*args, **kwargs)
            with scan_lock:
                scan_state["count"] += 1
            return result

        module.scan_recovery_peer_snapshot = tracked_scan
        return scan_state, scan_lock

    def _wait_for_scan_count(self, state, lock, expected, timeout=2.0):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            with lock:
                if state["count"] >= expected:
                    return True
            time.sleep(0.01)
        return False

    def _exercise_service(self, name, module, scope, send_callable, should_wake):
        with tempfile.TemporaryDirectory(prefix="u06-" + name + "-") as temp:
            db_path = str(Path(temp) / (name + ".sqlite3"))
            peer_id = "u06-" + name + "-sender"
            target_peer_id = "u06-" + name + "-target"
            state, lock = self._configure_worker(module, db_path, scope, peer_id)
            self.assertTrue(core.record_peer(
                db_path, scope, target_peer_id, "android", "android-main",
                "127.0.0.1", 8888, "active"))
            wake = module._V2_RECOVERY_WAKE_EVENT
            stop = module._V2_STOP_EVENT
            worker = threading.Thread(
                target=module._retry_deferred_v2_peer_recoveries,
                name="u06-" + name + "-worker", daemon=True)
            worker.start()
            try:
                self.assertTrue(wake.idle_wait_entered.wait(2.0),
                                name + " worker must reach indefinite idle wait")
                self.assertTrue(self._wait_for_scan_count(state, lock, 1),
                                name + " initial empty scan must complete")
                self.assertIn(None, wake.wait_calls,
                              name + " idle worker must be waiting without a timeout")

                sent_before = len(module.UDP_LISTENER_SOCKET.sent)
                self.assertTrue(send_callable(module, db_path, peer_id, target_peer_id),
                                name + " real send path must persist and submit")
                conn = sqlite3.connect(db_path)
                try:
                    row = conn.execute(
                        "SELECT message_id FROM lan_outbox WHERE sender_scope=? "
                        "ORDER BY created_at_ms DESC LIMIT 1", (scope,)).fetchone()
                finally:
                    conn.close()
                self.assertIsNotNone(row, name + " Outbox row must exist")
                message_id = row[0]
                self.assertGreater(len(module.UDP_LISTENER_SOCKET.sent), sent_before,
                                   name + " initial send must use the fake UDP socket")

                if should_wake:
                    self.assertTrue(self._wait_for_scan_count(state, lock, 2),
                                    name + " send path should wake the idle recovery worker")
                else:
                    time.sleep(0.2)
                    with lock:
                        self.assertEqual(1, state["count"],
                                         name + " send path must not trigger a retry scan")
                    self.assertFalse(wake.is_set(),
                                     name + " send path leaves the wake event unset")

                # The initial attempt is made due deterministically. A later wake should
                # make the real worker discover the fixed recipient and transmit a retry.
                conn = sqlite3.connect(db_path)
                try:
                    conn.execute(
                        "UPDATE lan_outbox_targets SET last_attempt_at=? "
                        "WHERE message_id=? AND peer_id=?",
                        (int(time.time() * 1000) - 120000, message_id, target_peer_id))
                    conn.commit()
                finally:
                    conn.close()
                retry_scan_target = 3 if should_wake else 2
                wake.set()
                self.assertTrue(self._wait_for_scan_count(state, lock, retry_scan_target),
                                name + " a wake must trigger the due retry scan")
                deadline = time.monotonic() + 2.0
                while len(module.UDP_LISTENER_SOCKET.sent) <= sent_before and time.monotonic() < deadline:
                    time.sleep(0.01)
                self.assertGreater(len(module.UDP_LISTENER_SOCKET.sent), sent_before,
                                   name + " real recovery worker must send the due retry")
            finally:
                stop.set()
                wake.set()
                worker.join(2.0)
                self.assertFalse(worker.is_alive(), name + " worker must stop cleanly")

    def test_rescue2_and_chat_standalone_send_fail_to_wake_idle_worker_server2_is_positive_control(self):
        def send_rescue2(module, db_path, peer_id, target_peer_id):
            return module.send_chat_v2("U06 rescue2 message", ["127.0.0.1"])

        def send_chat(module, db_path, peer_id, target_peer_id):
            return module.send_chat_v2("U06 chat.py standalone message", "audit", "u06-chat-message")

        def send_server2(module, db_path, peer_id, target_peer_id):
            message_id = "u06-server2-message"
            created = int(time.time() * 1000)
            body = "U06 server2 positive control"
            if not core.persist_outgoing_message(
                    db_path, "server2", peer_id, message_id, body, [target_peer_id], created,
                    allow_discovery=False):
                return False
            packet = {
                "type": "chat.message", "sender_peer_id": peer_id,
                "sender_peer_type": "server2", "service_id": peer_id,
                "target_peer_id": target_peer_id, "message_id": message_id,
                "created_at_ms": created, "display_name": "audit", "body": body,
            }
            command = core.encode_packet(packet, SECRET).decode("utf-8")
            return module.send_server2_v2_chat_from_outbox(command, [target_peer_id]) > 0

        self._exercise_service("rescue2", self.rescue2, "rescue2",
                               send_rescue2, should_wake=False)
        self._exercise_service("chat", self.chat, "chat.py",
                               send_chat, should_wake=False)
        self._exercise_service("server2", self.server2, "server2",
                               send_server2, should_wake=True)


if __name__ == "__main__":
    unittest.main()
