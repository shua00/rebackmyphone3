"""WP4-B command-feedback lifecycle tests with isolated server2 SQLite state.

The server module is copied into a temporary working directory before import:
its import-time stable peer identity and relative SQLite paths therefore never
touch the checkout or a developer's real server database.
"""
import importlib.util
import os
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from contextlib import contextmanager
from unittest import mock


@contextmanager
def _working_directory(path):
    previous = os.getcwd()
    os.chdir(path)
    try:
        yield
    finally:
        os.chdir(previous)


class Server2CommandFeedbackLifecycleTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.repo_root = Path(__file__).resolve().parents[1]
        cls.temp_root = tempfile.TemporaryDirectory(prefix="wp4b-server2-")
        cls.runtime_dir = Path(cls.temp_root.name)
        isolated_server = cls.runtime_dir / "server2_isolated.py"
        shutil.copy2(cls.repo_root / "server2.py", isolated_server)
        sys.path.insert(0, str(cls.repo_root))
        cls.module_name = "_wp4b_server2_isolated"
        spec = importlib.util.spec_from_file_location(cls.module_name, isolated_server)
        cls.server = importlib.util.module_from_spec(spec)
        sys.modules[cls.module_name] = cls.server
        with _working_directory(cls.runtime_dir):
            spec.loader.exec_module(cls.server)

    @classmethod
    def tearDownClass(cls):
        sys.modules.pop(cls.module_name, None)
        try:
            sys.path.remove(str(cls.repo_root))
        except ValueError:
            pass
        cls.temp_root.cleanup()

    def setUp(self):
        self.dev_id = "wp4b-device"
        with _working_directory(self.runtime_dir):
            with self.server._cmd_lock:
                self.server.PENDING_COMMANDS.clear()
            with self.server.db_write_lock:
                conn = self.server.sqlite3.connect("track_history.db")
                try:
                    conn.execute("DELETE FROM pending_commands")
                    conn.execute("DELETE FROM command_feedback")
                    conn.commit()
                finally:
                    conn.close()

    def _enqueue(self, action="force_report", payload=""):
        with _working_directory(self.runtime_dir):
            self.assertTrue(self.server.enqueue_command(self.dev_id, action, payload))
            return dict(self.server.PENDING_COMMANDS[self.dev_id][-1])

    def _feedback_rows(self, command_id):
        with _working_directory(self.runtime_dir):
            conn = self.server.sqlite3.connect("track_history.db")
            try:
                return conn.execute(
                    "SELECT status, action FROM command_feedback "
                    "WHERE command_id=? AND device_id=?",
                    (command_id, self.dev_id),
                ).fetchall()
            finally:
                conn.close()

    def _pending_ids(self):
        with self.server._cmd_lock:
            return [item["id"] for item in self.server.PENDING_COMMANDS.get(self.dev_id, [])]

    def test_accepted_feedback_retires_normal_command_without_legacy_id(self):
        command = self._enqueue()
        with _working_directory(self.runtime_dir):
            accepted = self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "accepted"}]
            )
        self.assertEqual(accepted, 1)
        self.assertEqual(self._feedback_rows(command["id"]), [("accepted", "force_report")])
        self.assertNotIn(command["id"], self._pending_ids())

    def test_retry_wait_persists_but_keeps_command_until_accepted(self):
        command = self._enqueue()
        with _working_directory(self.runtime_dir):
            self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "retry_wait"}]
            )
        self.assertEqual(self._feedback_rows(command["id"]), [("retry_wait", "force_report")])
        self.assertIn(command["id"], self._pending_ids())
        with _working_directory(self.runtime_dir):
            self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "accepted"}]
            )
        self.assertNotIn(command["id"], self._pending_ids())

    def test_executing_feedback_and_legacy_executed_id_are_independent(self):
        command = self._enqueue()
        with _working_directory(self.runtime_dir):
            self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "executing"}]
            )
            self.server.process_executed_commands(self.dev_id, [command["id"]])
        self.assertEqual(self._feedback_rows(command["id"]), [("executing", "force_report")])
        self.assertNotIn(command["id"], self._pending_ids())

    def test_invalid_feedback_is_ignored_but_legacy_id_remains_compatible(self):
        command = self._enqueue()
        with _working_directory(self.runtime_dir):
            accepted = self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "not-a-status"}]
            )
            self.server.process_executed_commands(self.dev_id, [command["id"]])
        self.assertEqual(accepted, 0)
        self.assertEqual(self._feedback_rows(command["id"]), [])
        self.assertNotIn(command["id"], self._pending_ids())

    def test_duplicate_accepted_feedback_is_idempotent(self):
        command = self._enqueue()
        item = {"command_id": command["id"], "status": "accepted"}
        with _working_directory(self.runtime_dir):
            self.server.process_command_feedback(self.dev_id, [item, item])
        self.assertEqual(len(self._feedback_rows(command["id"])), 1)
        self.assertNotIn(command["id"], self._pending_ids())

    def test_late_executing_feedback_cannot_regress_accepted(self):
        command = self._enqueue()
        with _working_directory(self.runtime_dir):
            self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "accepted"}]
            )
            self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "executing"}]
            )
        self.assertEqual(self._feedback_rows(command["id"]), [("accepted", "force_report")])

    def test_queue_persist_failure_keeps_committed_feedback_and_restores_memory_queue(self):
        command = self._enqueue()
        with _working_directory(self.runtime_dir):
            with mock.patch.object(
                self.server, "_persist_command_queue_locked",
                side_effect=OSError("injected queue persistence failure"),
            ):
                self.server.process_command_feedback(
                    self.dev_id, [{"command_id": command["id"], "status": "accepted"}]
                )
        self.assertEqual(self._feedback_rows(command["id"]), [("accepted", "force_report")])
        self.assertIn(command["id"], self._pending_ids())
        with _working_directory(self.runtime_dir):
            self.server.process_command_feedback(
                self.dev_id, [{"command_id": command["id"], "status": "accepted"}]
            )
        self.assertNotIn(command["id"], self._pending_ids())

    def test_legacy_queue_persist_failure_restores_memory_and_disk_queue(self):
        command = self._enqueue()
        with _working_directory(self.runtime_dir):
            with mock.patch.object(
                self.server, "_persist_command_queue_locked",
                side_effect=OSError("injected queue persistence failure"),
            ):
                self.server.process_executed_commands(self.dev_id, [command["id"]])
            conn = self.server.sqlite3.connect("track_history.db")
            try:
                durable = conn.execute(
                    "SELECT id FROM pending_commands WHERE device_id=?", (self.dev_id,)
                ).fetchall()
            finally:
                conn.close()
        self.assertIn(command["id"], self._pending_ids())
        self.assertEqual(durable, [(command["id"],)])


if __name__ == "__main__":
    unittest.main()
