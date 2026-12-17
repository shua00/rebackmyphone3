"""Exercise each real service recovery loop against isolated SQLite + UDP peers.

The test starts the production retry-loop function from chat.py, rescue2.py and
server2.py. It injects only a deterministic route-change seam at the existing
scan helper boundary; the scan implementation, work-batch processor, per-service
_resume_pending_v2_for_peer function, packet encoding and UDP send helpers remain
the real project implementations.

Run:
    python -m unittest discover -s tests -p 'test_u28_recovery_worker_integration.py' -v
"""
import importlib.util
import os
from pathlib import Path
import select
import shutil
import socket
import sqlite3
import sys
import tempfile
import threading
import time
import traceback
import unittest

import lan_p2p_core as core


ROOT = Path(__file__).resolve().parents[1]
SERVICES = ("chat", "rescue2", "server2")
SCOPES = {"chat": "chat.py", "rescue2": "rescue2", "server2": "server2"}


def _import_service(name, source_path):
    module_name = "u28_worker_integration_" + name
    spec = importlib.util.spec_from_file_location(module_name, source_path)
    if spec is None or spec.loader is None:
        raise RuntimeError("cannot load service module " + name)
    module = importlib.util.module_from_spec(spec)
    sys.modules[module_name] = module
    spec.loader.exec_module(module)
    return module


class U28RecoveryWorkerIntegrationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls._module_root = tempfile.TemporaryDirectory(prefix="u28-service-imports-")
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
            for name in SERVICES:
                service_dir = root / name
                service_dir.mkdir()
                source = ROOT / (name + ".py")
                copied = service_dir / (name + ".py")
                shutil.copy2(source, copied)
                cls.modules[name] = _import_service(name, copied)
            cls.original_scanners = {
                name: module.scan_recovery_peer_snapshot
                for name, module in cls.modules.items()
            }
            cls._original_resumes = {
                name: module._resume_pending_v2_for_peer
                for name, module in cls.modules.items()
            }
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

    def _configure_module(self, name, db_path, sender):
        module = self.modules[name]
        if name == "chat":
            module.CHAT_DB = db_path
        elif name == "rescue2":
            module._CHAT_DEDUP_DB = db_path
        else:
            module.CHAT_DEDUP_DB = db_path
        module.PEER_NODE_ID = "u28-worker-sender-" + name
        module.RESCUE_SECRET = "u28-worker-integration-secret"
        module.UDP_LISTENER_SOCKET = sender
        module.UDP_CHAT_SEND_LOCK = threading.Lock()
        module._V2_STOP_EVENT = threading.Event()
        module._V2_RECOVERY_WAKE_EVENT = threading.Event()
        module._V2_RECOVERY_RETRY_LOCK = threading.Lock()
        module._V2_RECOVERY_RETRY_PEERS = set()
        module._V2_FRAGMENT_WINDOW_PEERS = set()
        module._V2_RECOVERY_INFLIGHT = set()
        module._V2_RECOVERY_SCHEMA_READY = True
        module._V2_RECOVERY_WORKER_STARTED = False
        return module

    def _run_real_worker(self, service_name, route_race):
        module_temp = tempfile.TemporaryDirectory(prefix="u28-worker-case-")
        sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        receiver_a = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        receiver_b = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        receivers = (receiver_a, receiver_b)
        worker = None
        module = None
        try:
            # Recovery orchestration rejects ports outside the protocol allowlist.
            # Use two reserved test endpoints from the default supported port set.
            receiver_a.bind(("127.0.0.1", 8887))
            receiver_b.bind(("127.0.0.1", 8888))
            receiver_a.setblocking(False)
            receiver_b.setblocking(False)
            endpoint_a = receiver_a.getsockname()
            endpoint_b = receiver_b.getsockname()
            db_path = str(Path(module_temp.name) / "outbox.sqlite3")
            module = self._configure_module(service_name, db_path, sender)
            scope = SCOPES[service_name]
            peer_id = "u28-worker-peer-" + service_name
            secret = module.RESCUE_SECRET
            sender_id = module.PEER_NODE_ID
            now_ms = int(time.time() * 1000)

            self.assertTrue(core.ensure_outbox_retry_schema(db_path))
            self.assertTrue(core.record_peer(
                db_path, scope, peer_id, "android", "android-main",
                endpoint_a[0], endpoint_a[1], status="active"))
            short_id = "u28-worker-short-" + service_name
            fragment_id = "u28-worker-fragment-" + service_name
            short_body = "short recovery through " + service_name
            fragment_body = "F" * 4000
            self.assertTrue(core.persist_outgoing_message(
                db_path, scope, sender_id, short_id, short_body, [peer_id], now_ms))
            self.assertTrue(core.persist_outgoing_message(
                db_path, scope, sender_id, fragment_id, fragment_body, [peer_id], now_ms + 1))

            # Establish real message-scoped fragment evidence at endpoint A before
            # forcing the generic recovery loader to observe endpoint B.
            initial_fragments = core.send_outgoing_fragment_window(
                sender, db_path, scope, fragment_id, peer_id, fragment_body,
                now_ms + 1, endpoint_a, sender_id, service_name, sender_id, secret,
                mark_attempt=True, allow_fast_retry=True)
            self.assertEqual(8, initial_fragments)
            initial_packets = []
            deadline = time.monotonic() + 2
            while len(initial_packets) < initial_fragments and time.monotonic() < deadline:
                ready, _, _ = select.select([receiver_a], [], [], 0.1)
                if ready:
                    initial_packets.append(receiver_a.recvfrom(65535)[0])
            self.assertEqual(initial_fragments, len(initial_packets))
            self.assertTrue(all(core.decode_packet(raw, secret)["type"] == "chat.fragment"
                                for raw in initial_packets))

            conn = sqlite3.connect(db_path)
            try:
                conn.execute(
                    "UPDATE lan_outbox_targets SET last_attempt_at=0 "
                    "WHERE message_id=? AND peer_id=?",
                    (fragment_id, peer_id))
                conn.commit()
            finally:
                conn.close()

            original_scan = self.original_scanners[service_name]
            original_resume = module._resume_pending_v2_for_peer
            scan_calls = []
            resume_calls = []
            scan_seen = threading.Event()

            def due_loader(path, sender_scope, limit=500):
                due = core.list_due_outgoing_peers(path, sender_scope, limit=limit)
                self.assertIn(peer_id, due, "peer must be due before route changes")
                self.assertTrue(core.record_peer(
                    path, sender_scope, peer_id, "android", "android-main",
                    endpoint_b[0], endpoint_b[1], status="suspect"))
                conn = sqlite3.connect(path)
                try:
                    conn.execute(
                        "UPDATE lan_peers SET status='suspect',lease_expires_at=? "
                        "WHERE receiver_scope=? AND peer_id=?",
                        (time.time() - 1.0, sender_scope, peer_id))
                    conn.commit()
                finally:
                    conn.close()
                return due

            def tracking_scan(path, sender_scope, pending_peer_ids=None,
                              fragment_window_peers=None, socket_is_open=None):
                if len(scan_calls) < 5:
                    scan_calls.append((sender_scope, set(pending_peer_ids or ())))
                scan_seen.set()
                if route_race:
                    return core.scan_recovery_peer_snapshot(
                        path, sender_scope, pending_peer_ids, fragment_window_peers,
                        socket_is_open, due_peer_loader=due_loader)
                return original_scan(
                    path, sender_scope, pending_peer_ids, fragment_window_peers,
                    socket_is_open)

            def tracking_resume(*args, **kwargs):
                resume_calls.append((args[1], args[2]))
                return original_resume(*args, **kwargs)

            module.scan_recovery_peer_snapshot = tracking_scan
            module._resume_pending_v2_for_peer = tracking_resume

            # Start the actual long-lived service worker. It drains the real event
            # queue, performs the production scan/snapshot + work-batch sequence,
            # and calls that service's actual _resume_pending_v2_for_peer().
            module._V2_RECOVERY_RETRY_PEERS.add(peer_id)
            module._V2_RECOVERY_WAKE_EVENT.set()
            worker_errors = []

            def run_worker():
                try:
                    module._retry_deferred_v2_peer_recoveries()
                except BaseException as exc:
                    worker_errors.append(exc)

            worker = threading.Thread(
                target=run_worker, name="u28-" + service_name + "-worker", daemon=True)
            worker.start()

            scan_seen.wait(3)
            worker_stack = ""
            if not scan_seen.is_set() and worker.ident is not None:
                frame = sys._current_frames().get(worker.ident)
                if frame is not None:
                    worker_stack = "".join(traceback.format_stack(frame))
            expected_socket = receiver_b if route_race else receiver_a
            unexpected_socket = receiver_a if route_race else receiver_b
            received_expected = []
            received_unexpected = []
            deadline = time.monotonic() + 5
            while len(received_expected) < 9 and time.monotonic() < deadline:
                ready, _, _ = select.select(
                    [expected_socket, unexpected_socket], [], [],
                    max(0.0, deadline - time.monotonic()))
                if not ready:
                    break
                for active_socket in ready:
                    raw, _source = active_socket.recvfrom(65535)
                    if active_socket is expected_socket:
                        received_expected.append(raw)
                    else:
                        received_unexpected.append(raw)

            module._V2_STOP_EVENT.set()
            module._V2_RECOVERY_WAKE_EVENT.set()
            worker.join(timeout=3)
            self.assertFalse(worker.is_alive(), service_name + " recovery worker did not stop")
            self.assertEqual([], worker_errors, repr(worker_errors))
            self.assertEqual([], received_unexpected,
                             service_name + " sent to the wrong endpoint")
            self.assertEqual(
                9, len(received_expected),
                "{} did not send one short packet + eight fragments; scans={!r}; resumes={!r}; "
                "queued={!r}; wake={!r}; worker_stack={!r}".format(
                    service_name, scan_calls, resume_calls,
                    module._V2_RECOVERY_RETRY_PEERS,
                    module._V2_RECOVERY_WAKE_EVENT.is_set(), worker_stack))

            expected_endpoint = endpoint_b if route_race else endpoint_a
            self.assertGreaterEqual(len(scan_calls), 1, service_name + " worker never scanned")
            self.assertEqual(
                [(peer_id, expected_endpoint)], resume_calls,
                service_name + " did not invoke its real _resume_pending_v2_for_peer "
                "with the snapshot endpoint")

            decoded = [core.decode_packet(raw, secret) for raw in received_expected]
            short_packets = [p for p in decoded if p.get("type") == "chat.message"]
            fragment_packets = [p for p in decoded if p.get("type") == "chat.fragment"]
            self.assertEqual([short_id], [p.get("message_id") for p in short_packets])
            self.assertEqual(8, len(fragment_packets))
            self.assertTrue(all(p.get("message_id") == fragment_id for p in fragment_packets))

            if route_race:
                self.assertFalse(core.peer_endpoint_matches(
                    db_path, scope, peer_id, endpoint_b[0], endpoint_b[1]))
                conn = sqlite3.connect(db_path)
                try:
                    status, lease = conn.execute(
                        "SELECT status,lease_expires_at FROM lan_peers "
                        "WHERE receiver_scope=? AND peer_id=?",
                        (scope, peer_id)).fetchone()
                finally:
                    conn.close()
                self.assertEqual("suspect", status)
                self.assertLess(lease, time.time())
            else:
                self.assertTrue(core.peer_endpoint_matches(
                    db_path, scope, peer_id, endpoint_a[0], endpoint_a[1]))
        finally:
            if module is not None:
                module._V2_STOP_EVENT.set()
                module._V2_RECOVERY_WAKE_EVENT.set()
                module.scan_recovery_peer_snapshot = self.original_scanners[service_name]
                module._resume_pending_v2_for_peer = self._original_resumes[service_name]
            if worker is not None and worker.is_alive():
                worker.join(timeout=3)
            sender.close()
            for receiver in receivers:
                receiver.close()
            module_temp.cleanup()

    def test_chat_worker_active_endpoint_positive_control(self):
        self._run_real_worker("chat", route_race=False)

    def test_rescue2_worker_active_endpoint_positive_control(self):
        self._run_real_worker("rescue2", route_race=False)

    def test_server2_worker_active_endpoint_positive_control(self):
        self._run_real_worker("server2", route_race=False)

    def test_chat_worker_short_and_fragment_retry_route_change_race(self):
        self._run_real_worker("chat", route_race=True)

    def test_rescue2_worker_short_and_fragment_retry_route_change_race(self):
        self._run_real_worker("rescue2", route_race=True)

    def test_server2_worker_short_and_fragment_retry_route_change_race(self):
        self._run_real_worker("server2", route_race=True)


if __name__ == "__main__":
    unittest.main()
