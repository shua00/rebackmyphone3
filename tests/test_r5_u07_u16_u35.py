import tempfile
import time
import unittest
from pathlib import Path
from unittest.mock import patch

import lan_p2p_core as core


class R5OutboxSchemaCacheTests(unittest.TestCase):
    def test_successful_initialization_is_cached_for_same_file_identity(self):
        with tempfile.TemporaryDirectory() as temp:
            db_path = str(Path(temp) / "state.sqlite3")
            original = core._initialize_outbox_retry_schema
            with patch.object(core, "_initialize_outbox_retry_schema",
                              wraps=original) as initialize:
                self.assertTrue(core.ensure_outbox_retry_schema(db_path))
                self.assertTrue(core.ensure_outbox_retry_schema(db_path))
                self.assertEqual(1, initialize.call_count)

    def test_replaced_database_file_invalidates_schema_cache(self):
        with tempfile.TemporaryDirectory() as temp:
            db_path = Path(temp) / "state.sqlite3"
            replacement = Path(temp) / "replacement.sqlite3"
            original = core._initialize_outbox_retry_schema
            with patch.object(core, "_initialize_outbox_retry_schema",
                              wraps=original) as initialize:
                self.assertTrue(core.ensure_outbox_retry_schema(str(db_path)))
                replacement.write_bytes(b"")
                replacement.replace(db_path)
                self.assertTrue(core.ensure_outbox_retry_schema(str(db_path)))
                self.assertEqual(2, initialize.call_count)

    def test_failed_initialization_is_not_cached_and_can_retry(self):
        with tempfile.TemporaryDirectory() as temp:
            db_path = str(Path(temp) / "state.sqlite3")
            original = core._initialize_outbox_retry_schema
            calls = {"count": 0}
            def fail_once(path):
                calls["count"] += 1
                if calls["count"] == 1:
                    raise core.LanP2PStorageError("injected initialization failure")
                return original(path)
            with patch.object(core, "_initialize_outbox_retry_schema",
                              side_effect=fail_once) as initialize:
                with self.assertRaises(core.LanP2PStorageError):
                    core.ensure_outbox_retry_schema(db_path)
                self.assertTrue(core.ensure_outbox_retry_schema(db_path))
                self.assertEqual(2, initialize.call_count)

    def test_memory_database_is_not_cached(self):
        original = core._initialize_outbox_retry_schema
        with patch.object(core, "_initialize_outbox_retry_schema",
                          wraps=original) as initialize:
            self.assertTrue(core.ensure_outbox_retry_schema(":memory:"))
            self.assertTrue(core.ensure_outbox_retry_schema(":memory:"))
            self.assertEqual(2, initialize.call_count)


class R5ShutdownDeadlineTests(unittest.TestCase):
    def test_remaining_budget_is_shared_and_never_negative(self):
        deadline = core.shutdown_deadline(0.15)
        first = core.remaining_shutdown_time(deadline)
        time.sleep(0.03)
        second = core.remaining_shutdown_time(deadline)
        self.assertGreater(first, second)
        time.sleep(0.14)
        self.assertEqual(0.0, core.remaining_shutdown_time(deadline))

    def test_invalid_timeout_uses_documented_default(self):
        before = time.monotonic()
        deadline = core.shutdown_deadline("invalid", default_seconds=0.2)
        remaining = core.remaining_shutdown_time(deadline)
        self.assertLessEqual(remaining, 0.2)
        self.assertGreater(remaining, 0.0)
        self.assertGreaterEqual(deadline, before + 0.19)


if __name__ == "__main__":
    unittest.main(verbosity=2)
