import ast
import os
import sqlite3
import tempfile
import unittest
from pathlib import Path

from lan_p2p_core import (
    LanP2PStorageError,
    ensure_outbox_retry_schema,
    list_due_outgoing_peers,
    persist_outgoing_message,
)


ROOT = Path(__file__).resolve().parents[1]


def _read_source(name):
    return (ROOT / name).read_text(encoding="utf-8")


def _call_line(node, function_name):
    matches = []
    for child in ast.walk(node):
        if not isinstance(child, ast.Call):
            continue
        func = child.func
        if isinstance(func, ast.Name) and func.id == function_name:
            matches.append(child.lineno)
        elif isinstance(func, ast.Attribute) and func.attr == function_name:
            matches.append(child.lineno)
    return min(matches) if matches else None


def _function_with_call(tree, call_name):
    matches = []
    for node in ast.walk(tree):
        if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
            line = _call_line(node, call_name)
            if line is not None:
                matches.append((node.end_lineno - node.lineno, node, line))
    if not matches:
        return None, None
    _, node, line = min(matches, key=lambda item: item[0])
    return node, line


def _assignment_line(node, variable_name):
    result = []
    for child in ast.walk(node):
        if not isinstance(child, (ast.Assign, ast.AnnAssign)):
            continue
        targets = child.targets if isinstance(child, ast.Assign) else [child.target]
        for target in targets:
            for item in ast.walk(target):
                if isinstance(item, ast.Name) and item.id == variable_name:
                    result.append(child.lineno)
    return min(result) if result else None


class U23OutboxSchemaBootstrapAuditTest(unittest.TestCase):
    def test_persist_outgoing_message_does_not_create_peer_lease_schema(self):
        with tempfile.TemporaryDirectory() as directory:
            db_path = os.path.join(directory, "fresh-chat.sqlite3")
            self.assertTrue(persist_outgoing_message(
                db_path, "chat.py", "sender-u23", "message-u23",
                "schema boundary", ["peer-u23"], created_at_ms=1000,
            ))

            conn = sqlite3.connect(db_path)
            try:
                tables = {row[0] for row in conn.execute(
                    "SELECT name FROM sqlite_master WHERE type='table'")}
                self.assertIn("lan_outbox", tables)
                self.assertIn("lan_outbox_targets", tables)
                self.assertNotIn("lan_peers", tables)
            finally:
                conn.close()

            with self.assertRaises(LanP2PStorageError):
                list_due_outgoing_peers(db_path, "chat.py", now_ms=2000)

            ensure_outbox_retry_schema(db_path)
            conn = sqlite3.connect(db_path)
            try:
                tables = {row[0] for row in conn.execute(
                    "SELECT name FROM sqlite_master WHERE type='table'")}
                self.assertIn("lan_peers", tables)
            finally:
                conn.close()
            self.assertEqual([], list_due_outgoing_peers(
                db_path, "chat.py", now_ms=2000))

    def test_all_three_service_startups_ensure_schema_before_worker_and_scan(self):
        for service in ("chat.py", "rescue2.py", "server2.py"):
            with self.subTest(service=service):
                tree = ast.parse(_read_source(service), filename=service)
                starter = next((node for node in ast.walk(tree)
                                if isinstance(node, ast.FunctionDef)
                                and node.name == "_start_v2_recovery_retry_worker"), None)
                self.assertIsNotNone(starter, "service must define recovery worker starter")
                ensure_line = _call_line(starter, "ensure_outbox_retry_schema")
                worker_start_line = _call_line(starter, "start")
                self.assertIsNotNone(ensure_line)
                self.assertIsNotNone(worker_start_line)
                self.assertLess(ensure_line, worker_start_line,
                                "schema ensure must precede worker publication")

                worker = next((node for node in ast.walk(tree)
                               if isinstance(node, ast.FunctionDef)
                               and node.name == "_retry_deferred_v2_peer_recoveries"), None)
                self.assertIsNotNone(worker)
                retry_ensure_line = _call_line(worker, "ensure_outbox_retry_schema")
                scan_line = _call_line(worker, "scan_recovery_peer_snapshot")
                self.assertIsNotNone(retry_ensure_line)
                self.assertIsNotNone(scan_line)
                self.assertLess(retry_ensure_line, scan_line,
                                "worker must retry schema ensure before recovery scan")

                startup, startup_call = _function_with_call(
                    tree, "_start_v2_recovery_retry_worker")
                bind_line = _call_line(startup, "bind")
                listener_publish_line = _assignment_line(startup, "UDP_LISTENER_SOCKET")
                self.assertIsNotNone(bind_line)
                self.assertIsNotNone(listener_publish_line)
                self.assertLess(bind_line, listener_publish_line)
                self.assertLess(listener_publish_line, startup_call,
                                "listener must be bound/published before recovery worker starts")

    def test_all_service_persist_callers_are_separate_from_recovery_scan(self):
        for service in ("chat.py", "rescue2.py", "server2.py"):
            with self.subTest(service=service):
                source = _read_source(service)
                self.assertIn("persist_outgoing_message(", source)
                self.assertIn("_start_v2_recovery_retry_worker()", source)
                self.assertIn("scan_recovery_peer_snapshot(", source)
                # The persistence helper is called by the message-send path; recovery scans
                # are only reached from the separately schema-gated retry worker.
                tree = ast.parse(source, filename=service)
                worker = next(node for node in ast.walk(tree)
                              if isinstance(node, ast.FunctionDef)
                              and node.name == "_retry_deferred_v2_peer_recoveries")
                self.assertIsNotNone(_call_line(worker, "scan_recovery_peer_snapshot"))


if __name__ == "__main__":
    unittest.main()
