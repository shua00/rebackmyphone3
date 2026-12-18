import os
import sqlite3
import tempfile
import threading
import time
import unittest
from concurrent.futures import ThreadPoolExecutor

from lan_p2p_core import persist_outgoing_message


class U26PythonOutboxCrossConnectionConcurrencyAuditTest(unittest.TestCase):
    def test_concurrent_connections_freeze_one_recipient_snapshot_without_union(self):
        with tempfile.TemporaryDirectory() as directory:
            db_path = os.path.join(directory, "u26-python-outbox.sqlite3")
            barrier = threading.Barrier(2)

            def persist(peer):
                barrier.wait(timeout=5)
                return persist_outgoing_message(
                    db_path, "rescue2.py", "python-u26-sender",
                    "u26-python-concurrent-message", "same immutable body",
                    [peer], created_at_ms=int(time.time() * 1000),
                )

            with ThreadPoolExecutor(max_workers=2) as pool:
                results = list(pool.map(persist, ["python-peer-a", "python-peer-b"]))
            self.assertEqual([True, True], sorted(results))

            conn = sqlite3.connect(db_path, timeout=10)
            try:
                targets = conn.execute(
                    "SELECT peer_id FROM lan_outbox_targets WHERE message_id=?",
                    ("u26-python-concurrent-message",),
                ).fetchall()
                self.assertEqual(1, len(targets))
                self.assertIn(targets[0][0], {"python-peer-a", "python-peer-b"})
            finally:
                conn.close()

            # Re-entry is idempotent and must not add a third recipient.
            self.assertTrue(persist_outgoing_message(
                db_path, "rescue2.py", "python-u26-sender",
                "u26-python-concurrent-message", "same immutable body",
                ["python-peer-c"], created_at_ms=int(time.time() * 1000) + 1,
            ))
            conn = sqlite3.connect(db_path, timeout=10)
            try:
                targets = conn.execute(
                    "SELECT peer_id FROM lan_outbox_targets WHERE message_id=?",
                    ("u26-python-concurrent-message",),
                ).fetchall()
                self.assertEqual(1, len(targets))
                self.assertNotIn("python-peer-c", {row[0] for row in targets})
            finally:
                conn.close()


if __name__ == "__main__":
    unittest.main()
