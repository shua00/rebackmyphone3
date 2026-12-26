import contextlib
import importlib.util
import io
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest import mock

MODULE_PATH = os.path.join(os.path.dirname(os.path.dirname(__file__)), "unify_headers.py")
SPEC = importlib.util.spec_from_file_location("unify_headers", MODULE_PATH)
unify_headers = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(unify_headers)


class HeaderBatchSafetyTests(unittest.TestCase):
    def setUp(self):
        unify_headers.TARGET_BUILD_BATCH = "BC-01-TEST"
        unify_headers.TARGET_CHANGE_TIME = "2026-12-27 12:00 +08:00"
        unify_headers.TARGET_CHANGE_SUMMARY = "transaction safety test"
        self.config = {"kind": "java", "style": "single", "title": "Fixture"}

    def _run_main(self, root):
        with mock.patch.dict(unify_headers.FILES_CONFIG, {
            "A.java": self.config, "B.java": self.config
        }, clear=True):
            with mock.patch.object(sys, "argv", ["unify_headers.py", "--root", str(root), "--apply"]):
                with contextlib.redirect_stdout(io.StringIO()):
                    unify_headers.main()

    def test_default_mode_is_read_only_and_creates_no_backup(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            root.mkdir()
            original = b"class A {}\n"
            (root / "A.java").write_bytes(original)
            with mock.patch.dict(unify_headers.FILES_CONFIG, {"A.java": self.config}, clear=True):
                with mock.patch.object(sys, "argv", ["unify_headers.py", "--root", str(root)]):
                    output = io.StringIO()
                    with contextlib.redirect_stdout(output):
                        with self.assertRaises(SystemExit) as raised:
                            unify_headers.main()
            self.assertEqual(raised.exception.code, 0)
            self.assertEqual((root / "A.java").read_bytes(), original)
            self.assertFalse((root / unify_headers.BACKUP_DIR).exists())
            self.assertIn("read-only", output.getvalue())

    def test_backup_root_symlink_is_rejected_before_source_write(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            outside = Path(temp) / "outside"
            root.mkdir()
            outside.mkdir()
            (root / "A.java").write_text("class A {}\n", encoding="utf-8")
            (root / "B.java").write_text("class B {}\n", encoding="utf-8")
            try:
                (root / unify_headers.BACKUP_DIR).symlink_to(outside, target_is_directory=True)
            except (OSError, NotImplementedError):
                self.skipTest("symlinks are unavailable on this runner")
            original = (root / "A.java").read_bytes()
            with self.assertRaises(SystemExit):
                self._run_main(root)
            self.assertEqual((root / "A.java").read_bytes(), original)
            self.assertEqual(list(outside.iterdir()), [])

    def test_nested_symlink_parent_is_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            outside = Path(temp) / "outside"
            root.mkdir()
            outside.mkdir()
            try:
                (root / "nested").symlink_to(outside, target_is_directory=True)
            except (OSError, NotImplementedError):
                self.skipTest("symlinks are unavailable on this runner")
            with self.assertRaisesRegex(ValueError, "symlink"):
                unify_headers._assert_safe_repo_path(str(root), "nested/file.java")

    def test_mid_batch_write_failure_rolls_back_prior_source_writes(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            root.mkdir()
            originals = {"A.java": b"class A {}\n", "B.java": b"class B {}\n"}
            for name, data in originals.items():
                (root / name).write_bytes(data)
            real_write = unify_headers._atomic_write_bytes
            calls = {"count": 0}

            def fail_second_write(path, data, mode):
                calls["count"] += 1
                if calls["count"] == 2:
                    raise OSError("injected second-file failure")
                return real_write(path, data, mode)

            with mock.patch.object(unify_headers, "_atomic_write_bytes", side_effect=fail_second_write):
                with self.assertRaises(SystemExit):
                    self._run_main(root)
            for name, data in originals.items():
                self.assertEqual((root / name).read_bytes(), data)
            self.assertTrue((root / unify_headers.BACKUP_DIR / "A.java").is_file())
            self.assertTrue((root / unify_headers.BACKUP_DIR / "B.java").is_file())

    def test_existing_backup_collision_blocks_whole_batch(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            root.mkdir()
            (root / "A.java").write_text("class A {}\n", encoding="utf-8")
            (root / "B.java").write_text("class B {}\n", encoding="utf-8")
            backup = root / unify_headers.BACKUP_DIR / "A.java"
            backup.parent.mkdir()
            backup.write_text("old backup", encoding="utf-8")
            original = (root / "A.java").read_bytes()
            with self.assertRaises(SystemExit):
                self._run_main(root)
            self.assertEqual((root / "A.java").read_bytes(), original)
            self.assertEqual(backup.read_text(encoding="utf-8"), "old backup")


if __name__ == "__main__":
    unittest.main()
