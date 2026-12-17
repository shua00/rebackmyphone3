"""Runtime checks for rescue2 diagnostic upload body/auth/size handling (U-09)."""
import gzip
import importlib.util
import io
import os
from pathlib import Path
import shutil
import sys
import tempfile
import threading
import zipfile
import unittest
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]


class TrackedReader:
    def __init__(self, data=b""):
        self.data = data
        self.requested = []
        self.bytes_returned = 0

    def read(self, size=-1):
        self.requested.append(size)
        result = self.data[:size] if size >= 0 else self.data
        self.bytes_returned += len(result)
        return result


class FakeUploadHandler:
    def __init__(self, module, path, body, content_length=None):
        self.module = module
        self.path = path
        self.headers = {"Content-Length": str(
            len(body) if content_length is None else content_length)}
        self.rfile = TrackedReader(body)
        self.client_address = ("127.0.0.1", 45678)
        self.responses = []
        self.response_headers = []
        self.wfile = io.BytesIO()

    def send_response(self, code):
        self.responses.append(code)

    def send_header(self, name, value):
        self.response_headers.append((name, value))

    def end_headers(self):
        pass

    def _handle_upload_log(self):
        return self.module.LogReceiver._handle_upload_log(self)


class U09Rescue2UploadTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(prefix="u09-rescue2-import-")
        cls.root = Path(cls.tmp.name)
        cls.copy = cls.root / "rescue2.py"
        shutil.copy2(ROOT / "rescue2.py", cls.copy)
        previous = os.environ.get("DF_RESCUE2_DIAG_LOG_PATH")
        os.environ["DF_RESCUE2_DIAG_LOG_PATH"] = str(cls.root / "diag.log")
        try:
            sys.path.insert(0, str(ROOT))
            spec = importlib.util.spec_from_file_location("u09_rescue2", cls.copy)
            cls.module = importlib.util.module_from_spec(spec)
            sys.modules[spec.name] = cls.module
            spec.loader.exec_module(cls.module)
        finally:
            if previous is None:
                os.environ.pop("DF_RESCUE2_DIAG_LOG_PATH", None)
            else:
                os.environ["DF_RESCUE2_DIAG_LOG_PATH"] = previous

    @classmethod
    def tearDownClass(cls):
        sys.path = [entry for entry in sys.path if entry != str(ROOT)]
        logger = getattr(cls.module, "_DIAG_LOGGER", None)
        if logger is not None:
            for handler in list(logger.handlers):
                logger.removeHandler(handler)
                handler.close()
        cls.tmp.cleanup()

    def setUp(self):
        self.case = tempfile.TemporaryDirectory(prefix="u09-case-")
        self.m = self.module
        self.m.LOG_DIR = self.case.name
        self.m.RESCUE_SECRET = "u09-test-secret"
        self.m.RECEIVED_LOGS = 0
        self.m.RECEIVED_DIAGNOSTICS = 0
        self.m.DISCOVERED_DEVICES = {}
        self.m._state_lock = threading.RLock()
        self.m.print_lock = threading.RLock()

    def tearDown(self):
        self.case.cleanup()

    def test_unauthorized_upload_reads_entire_body_before_token_check(self):
        payload = b"X" * (256 * 1024)
        handler = FakeUploadHandler(
            self.m, "/api/upload_log?token=wrong", payload)
        handler._handle_upload_log()
        self.assertEqual(handler.responses, [403])
        self.assertEqual(handler.rfile.bytes_returned, len(payload))
        self.assertEqual(handler.rfile.requested, [len(payload)])
        self.assertEqual(list(Path(self.case.name).iterdir()), [])

    def test_large_content_length_is_passed_directly_to_unbounded_read(self):
        declared = 1_500_000_000
        handler = FakeUploadHandler(
            self.m, "/api/upload_log?token=wrong", b"",
            content_length=declared)
        handler._handle_upload_log()
        self.assertEqual(handler.responses, [403])
        self.assertEqual(handler.rfile.requested, [declared])

    def test_zip_classifier_decompresses_member_without_size_cap(self):
        expanded = b"ZIP diagnostic member " * 180_000
        archive_buffer = io.BytesIO()
        with zipfile.ZipFile(archive_buffer, "w", compression=zipfile.ZIP_DEFLATED) as archive:
            archive.writestr("untrusted-large-member.bin", expanded)
            archive.writestr("manifest.json", b"{}")
            archive.writestr("collection_status.json", b"{}")
            archive.writestr("reports/diagnostic_history.json", b"{}")
        compressed = archive_buffer.getvalue()
        self.assertLess(len(compressed), len(expanded) // 20)
        observed_uncompressed_sizes = []
        original_testzip = zipfile.ZipFile.testzip

        def tracked_testzip(archive):
            observed_uncompressed_sizes.extend(
                info.file_size for info in archive.infolist())
            return original_testzip(archive)

        with mock.patch.object(zipfile.ZipFile, "testzip", tracked_testzip):
            kind, _ = self.m.classify_diagnostic_upload(compressed)
        self.assertEqual(kind, "zip")
        self.assertIn(len(expanded), observed_uncompressed_sizes)

    def test_authenticated_gzip_expands_without_decompressed_size_cap(self):
        expanded = b"U09 diagnostic expansion " * 180_000
        compressed = gzip.compress(expanded, compresslevel=9)
        self.assertLess(len(compressed), len(expanded) // 20)
        handler = FakeUploadHandler(
            self.m, "/api/upload_log?token=u09-test-secret&device_id=u09",
            compressed)
        handler._handle_upload_log()
        self.assertEqual(handler.responses, [200])
        files = list(Path(self.case.name).iterdir())
        self.assertEqual(len(files), 1)
        stored = files[0].read_bytes()
        self.assertEqual(len(stored), len(expanded))
        self.assertEqual(stored, expanded)
        self.assertEqual(self.m.RECEIVED_LOGS, 1)


if __name__ == "__main__":
    unittest.main()
