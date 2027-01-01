import os
from pathlib import Path
import shutil
import sqlite3
import tempfile
import unittest
from unittest import mock

from lan_p2p_core import load_stable_peer_id, resolve_sqlite_database_path


class Rescue2DatabasePathTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)

    def tearDown(self):
        self.temp.cleanup()

    def resolve(self, script_file, env):
        with mock.patch.dict(os.environ, env, clear=True):
            return resolve_sqlite_database_path(
                str(script_file), "DF_RESCUE_DB_PATH", "chat_dedup.sqlite3")

    def test_unset_override_preserves_script_directory_default(self):
        script = self.root / "portable" / "rescue2.py"
        script.parent.mkdir()
        actual = self.resolve(script, {})
        self.assertEqual(str((script.parent / "chat_dedup.sqlite3").resolve()), actual)

    def test_absolute_override_is_canonical_and_creates_parent(self):
        target = self.root / "data" / "nested" / ".." / "nested" / "rescue.sqlite3"
        actual = self.resolve(self.root / "rescue2.py",
                              {"DF_RESCUE_DB_PATH": str(target)})
        self.assertEqual(str((self.root / "data" / "nested" / "rescue.sqlite3").resolve()), actual)
        self.assertTrue(Path(actual).parent.is_dir())

    def test_relative_and_empty_overrides_fail_closed(self):
        for value in ("relative.sqlite3", ""):
            with self.subTest(value=value):
                with self.assertRaises(ValueError):
                    self.resolve(self.root / "rescue2.py",
                                 {"DF_RESCUE_DB_PATH": value})

    def test_existing_directory_cannot_be_used_as_database_file(self):
        directory = self.root / "database-dir"
        directory.mkdir()
        with self.assertRaises(ValueError):
            self.resolve(self.root / "rescue2.py",
                         {"DF_RESCUE_DB_PATH": str(directory)})

    def test_non_directory_parent_fails_without_fallback(self):
        blocker = self.root / "not-a-directory"
        blocker.write_text("block", encoding="utf-8")
        with self.assertRaises(RuntimeError):
            self.resolve(self.root / "rescue2.py",
                         {"DF_RESCUE_DB_PATH": str(blocker / "rescue.sqlite3")})

    def test_database_copy_preserves_peer_identity_and_existing_rows(self):
        original = self.root / "original.sqlite3"
        copied = self.root / "moved" / "rescue.sqlite3"
        copied.parent.mkdir()
        original_id = load_stable_peer_id(str(original), "rescue2")
        with sqlite3.connect(original) as connection:
            connection.execute("CREATE TABLE migration_probe (value TEXT NOT NULL)")
            connection.execute("INSERT INTO migration_probe(value) VALUES ('preserved')")
        shutil.copy2(original, copied)
        self.assertEqual(original_id, load_stable_peer_id(str(copied), "rescue2"))
        with sqlite3.connect(copied) as connection:
            self.assertEqual(("preserved",),
                             connection.execute("SELECT value FROM migration_probe").fetchone())
        separate = self.root / "separate.sqlite3"
        self.assertNotEqual(original_id, load_stable_peer_id(str(separate), "rescue2"))

    def test_rescue2_identity_and_persistence_use_the_same_resolved_path(self):
        source = Path(__file__).resolve().parents[1] / "rescue2.py"
        text = source.read_text(encoding="utf-8")
        resolution = '_CHAT_DEDUP_DB = resolve_sqlite_database_path(__file__, "DF_RESCUE_DB_PATH", "chat_dedup.sqlite3")'
        identity = 'PEER_NODE_ID = load_stable_peer_id(_CHAT_DEDUP_DB, "rescue2")'
        self.assertEqual(1, text.count(resolution))
        self.assertEqual(1, text.count(identity))
        self.assertLess(text.index(resolution), text.index(identity))


if __name__ == "__main__":
    unittest.main()
