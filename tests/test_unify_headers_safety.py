import contextlib
import importlib.util
import io
import os
import sys
import tempfile
import unittest
from unittest import mock

MODULE_PATH = os.path.join(os.path.dirname(os.path.dirname(__file__)), "unify_headers.py")
SPEC = importlib.util.spec_from_file_location("unify_headers", MODULE_PATH)
unify_headers = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(unify_headers)


class HeaderSafetyTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        unify_headers.TARGET_BUILD_BATCH = "TEST-BATCH"
        unify_headers.TARGET_CHANGE_TIME = "2026-12-13 09:00 +08:00"
        unify_headers.TARGET_CHANGE_SUMMARY = "test fixture"

    def test_crlf_input_never_generates_crcrlf(self):
        with tempfile.TemporaryDirectory() as root:
            path = os.path.join(root, "Example.java")
            with open(path, "wb") as stream:
                stream.write(b"package example;\r\nclass Example {}\r\n")
            status, output = unify_headers.process_file(
                path, {"kind": "java", "style": "single", "title": "Example"}
            )
            self.assertEqual(status, "added")
            encoded = output.encode("utf-8")
            self.assertNotIn(b"\r\r\n", encoded)
            self.assertIn(b"\r\n", encoded)
            self.assertNotIn(b"\n", encoded.replace(b"\r\n", b""))

    def test_lf_input_stays_lf(self):
        with tempfile.TemporaryDirectory() as root:
            path = os.path.join(root, "Example.java")
            with open(path, "wb") as stream:
                stream.write(b"package example;\nclass Example {}\n")
            _, output = unify_headers.process_file(
                path, {"kind": "java", "style": "single", "title": "Example"}
            )
            self.assertNotIn("\r", output)

    def test_config_uses_repository_relative_paths(self):
        self.assertIn('app/src/main/java/com/example/devicefinder/TrackingService.java', unify_headers.FILES_CONFIG)
        self.assertNotIn('TrackingService.java', unify_headers.FILES_CONFIG)

    def test_restore_requires_exact_relative_path(self):
        with self.assertRaises(ValueError):
            unify_headers._safe_relative_path("../TrackingService.java")
        with self.assertRaises(ValueError):
            unify_headers._safe_relative_path("C:\\temp\\TrackingService.java")
        self.assertEqual(
            unify_headers._safe_relative_path("app/src/A.java"),
            "app/src/A.java"
        )

    def test_restore_dry_run_does_not_write(self):
        with tempfile.TemporaryDirectory() as root:
            rel = "app/src/Example.java"
            target = os.path.join(root, rel)
            backup = os.path.join(root, unify_headers.BACKUP_DIR, rel)
            os.makedirs(os.path.dirname(target), exist_ok=True)
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(target, "wb") as stream:
                stream.write(b"current")
            with open(backup, "wb") as stream:
                stream.write(b"original")
            output = io.StringIO()
            with mock.patch.object(sys, "argv", ["unify_headers.py", "--root", root,
                                                  "--restore", rel, "--dry-run"]):
                with contextlib.redirect_stdout(output):
                    unify_headers.main()
            with open(target, "rb") as stream:
                self.assertEqual(stream.read(), b"current")
            self.assertIn("DRY-RUN", output.getvalue())

    def test_restore_uses_exact_backup_path(self):
        with tempfile.TemporaryDirectory() as root:
            rel = "app/src/Example.java"
            target = os.path.join(root, rel)
            backup = os.path.join(root, unify_headers.BACKUP_DIR, rel)
            os.makedirs(os.path.dirname(target), exist_ok=True)
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(target, "wb") as stream:
                stream.write(b"current")
            with open(backup, "wb") as stream:
                stream.write(b"original")
            with mock.patch.object(sys, "argv", ["unify_headers.py", "--root", root,
                                                  "--restore", rel]):
                with contextlib.redirect_stdout(io.StringIO()):
                    with self.assertRaises(SystemExit) as raised:
                        unify_headers.main()
            self.assertEqual(raised.exception.code, 0)
            with open(target, "rb") as stream:
                self.assertEqual(stream.read(), b"original")

    def test_existing_backup_blocks_batch_before_source_write(self):
        with tempfile.TemporaryDirectory() as root:
            rel = "src/Example.java"
            target = os.path.join(root, rel)
            backup = os.path.join(root, unify_headers.BACKUP_DIR, rel)
            os.makedirs(os.path.dirname(target), exist_ok=True)
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            original = b"package example;\nclass Example {}\n"
            with open(target, "wb") as stream:
                stream.write(original)
            with open(backup, "wb") as stream:
                stream.write(b"older-backup")
            cfg = {"kind": "java", "style": "single", "title": "Example"}
            with mock.patch.dict(unify_headers.FILES_CONFIG, {rel: cfg}, clear=True):
                with mock.patch.object(sys, "argv", ["unify_headers.py", "--root", root, "--apply",
                                                  "--build-batch", "TEST-BATCH",
                                                  "--change-time", "2026-12-13 09:00 +08:00",
                                                  "--change-summary", "test fixture"]):
                    with contextlib.redirect_stdout(io.StringIO()):
                        with self.assertRaises(SystemExit) as raised:
                            unify_headers.main()
            self.assertEqual(raised.exception.code, 1)
            with open(target, "rb") as stream:
                self.assertEqual(stream.read(), original)

    def test_default_mode_is_read_only_structural_audit(self):
        with tempfile.TemporaryDirectory() as root:
            rel = "src/Example.java"
            path = os.path.join(root, rel)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            original = b"package example;\\nclass Example {}\\n"
            with open(path, "wb") as stream:
                stream.write(original)
            with mock.patch.dict(unify_headers.FILES_CONFIG, {rel: {
                "kind": "java", "style": "single", "title": "Example"
            }}, clear=True):
                with mock.patch.object(sys, "argv", ["unify_headers.py", "--root", root]):
                    output = io.StringIO()
                    with contextlib.redirect_stdout(output):
                        unify_headers.main()
            with open(path, "rb") as stream:
                self.assertEqual(stream.read(), original)
            self.assertIn("missing", output.getvalue())
            self.assertFalse(os.path.exists(os.path.join(root, unify_headers.BACKUP_DIR)))

    def test_planned_dry_run_requires_explicit_metadata(self):
        with mock.patch.object(sys, "argv", ["unify_headers.py", "--dry-run"]):
            with contextlib.redirect_stderr(io.StringIO()):
                with self.assertRaises(SystemExit) as raised:
                    unify_headers.main()
        self.assertEqual(raised.exception.code, 2)

    def test_change_time_requires_explicit_gmt8_offset(self):
        with tempfile.TemporaryDirectory() as root:
            with mock.patch.object(sys, "argv", [
                "unify_headers.py", "--dry-run", "--root", root,
                "--build-batch", "TEST", "--change-time", "2026-12-13 09:00 +00:00",
                "--change-summary", "test"
            ]):
                with contextlib.redirect_stderr(io.StringIO()):
                    with self.assertRaises(SystemExit) as raised:
                        unify_headers.main()
            self.assertEqual(raised.exception.code, 2)

    def test_history_parser_preserves_gmt8_offset(self):
        header = """/*
改动记录（倒序）:
  2026-12-13 09:00 +08:00 显式时区测试
*/"""
        entries = unify_headers.extract_history_entries(header, "java")
        self.assertEqual(entries[0][0], "2026-12-13 09:00 +08:00")
        self.assertEqual(entries[0][1], "显式时区测试")


if __name__ == "__main__":
    unittest.main()
