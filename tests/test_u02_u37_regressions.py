import sqlite3
import tempfile
import unittest
from pathlib import Path

from lan_p2p_core import ensure_outbox_retry_schema, persist_outgoing_message


class U37DisplayNamePersistenceTests(unittest.TestCase):
    def test_new_outbox_row_persists_original_display_name(self):
        with tempfile.TemporaryDirectory() as directory:
            db = str(Path(directory) / "outbox.sqlite3")
            self.assertTrue(persist_outgoing_message(
                db, "chat.py", "peer-sender", "msg-1", "hello", ["peer-target"],
                1234, "Mum's tablet"))
            with sqlite3.connect(db) as conn:
                row = conn.execute(
                    "SELECT display_name FROM lan_outbox WHERE message_id='msg-1'"
                ).fetchone()
            self.assertEqual(row[0], "Mum's tablet")

    def test_legacy_outbox_schema_migrates_without_losing_rows(self):
        with tempfile.TemporaryDirectory() as directory:
            db = str(Path(directory) / "legacy.sqlite3")
            with sqlite3.connect(db) as conn:
                conn.execute("""CREATE TABLE lan_outbox (
                    message_id TEXT PRIMARY KEY NOT NULL, sender_scope TEXT NOT NULL,
                    sender_peer_id TEXT NOT NULL, message_type TEXT NOT NULL DEFAULT 'chat',
                    body TEXT NOT NULL, created_at_ms INTEGER NOT NULL,
                    protocol_version INTEGER NOT NULL DEFAULT 2,
                    state TEXT NOT NULL DEFAULT 'discovery_pending',
                    delivery_deadline_ms INTEGER NOT NULL DEFAULT 0)""")
                conn.execute("""INSERT INTO lan_outbox
                    (message_id,sender_scope,sender_peer_id,body,created_at_ms)
                    VALUES('old','chat.py','peer-sender','legacy',1)""")
            self.assertTrue(ensure_outbox_retry_schema(db))
            with sqlite3.connect(db) as conn:
                row = conn.execute(
                    "SELECT body,display_name FROM lan_outbox WHERE message_id='old'"
                ).fetchone()
                columns = {item[1] for item in conn.execute("PRAGMA table_info(lan_outbox)")}
            self.assertEqual(row, ("legacy", ""))
            self.assertIn("display_name", columns)

    def test_retry_builders_use_the_persisted_name_not_a_new_default(self):
        root = Path(__file__).resolve().parents[1]
        source = (root / "chat.py").read_text(encoding="utf-8")
        self.assertIn('pending.get("display_name") or "Web_Guest"', source)
        self.assertIn('row.get("display_name") or "Web_Guest"', source)
        core = (root / "lan_p2p_core.py").read_text(encoding="utf-8")
        self.assertIn('"display_name": row[4]', core)
        self.assertIn('"display_name": row[3]', core)


if __name__ == "__main__":
    unittest.main()
