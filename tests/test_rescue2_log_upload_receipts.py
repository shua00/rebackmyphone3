"""Regression tests for target-routed, request-correlated Rescue2 log uploads."""
import gzip
import json
import os
from pathlib import Path
import tempfile
import threading
import unittest
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from http.server import ThreadingHTTPServer
from unittest.mock import patch
import uuid


class Rescue2LogUploadReceiptTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        import rescue2
        cls.rescue2 = rescue2

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.old_log_dir = self.rescue2.LOG_DIR
        self.old_db = self.rescue2._LOG_UPLOAD_RECEIPT_DB
        self.rescue2.LOG_DIR = self.temp.name
        self.rescue2._LOG_UPLOAD_RECEIPT_DB = os.path.join(self.temp.name, "receipts.sqlite3")
        self.rescue2.RECEIVED_LOGS = 0
        self.rescue2.DISCOVERED_DEVICES = {}
        self.rescue2.RESCUE_SECRET = "wp3-test-secret"
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), self.rescue2.LogReceiver)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=2)
        self.rescue2.LOG_DIR = self.old_log_dir
        self.rescue2._LOG_UPLOAD_RECEIPT_DB = self.old_db
        self.temp.cleanup()

    def post(self, request_id, device_id, data=b"test log"):
        query = "token=wp3-test-secret&device_id={}&request_id={}".format(device_id, request_id)
        url = "http://127.0.0.1:{}/api/upload_log?{}".format(self.server.server_port, query)
        request = Request(url, data=gzip.compress(data), headers={"Content-Type": "application/gzip"})
        with urlopen(request, timeout=3) as response:
            return response.status, json.loads(response.read().decode("utf-8"))

    def test_upload_persists_file_and_correlated_receipt(self):
        request_id = str(uuid.uuid4())
        status, receipt = self.post(request_id, "android-a")
        self.assertEqual(200, status)
        self.assertEqual("ok", receipt["status"])
        self.assertEqual(request_id, receipt["request_id"])
        self.assertEqual("android-a", receipt["device_id"])
        self.assertEqual(8, receipt["size"])
        self.assertTrue((Path(self.temp.name) / receipt["filename"]).is_file())
        stored = self.rescue2._load_log_upload_receipt(request_id)
        self.assertEqual(receipt["sha256"], stored["sha256"])

    def test_same_request_and_same_content_replays_original_receipt_once(self):
        request_id = str(uuid.uuid4())
        _, first = self.post(request_id, "android-a")
        _, second = self.post(request_id, "android-a")
        self.assertEqual(first["filename"], second["filename"])
        self.assertEqual(first["received_at"], second["received_at"])
        self.assertEqual(1, self.rescue2.RECEIVED_LOGS)
        self.assertEqual(1, len(list(Path(self.temp.name).glob("*.log"))))

    def test_replay_restores_missing_log_file_before_returning_receipt(self):
        request_id = str(uuid.uuid4())
        _, first = self.post(request_id, "android-a")
        stored_path = Path(self.temp.name) / first["filename"]
        stored_path.unlink()
        _, replay = self.post(request_id, "android-a")
        self.assertEqual(first["filename"], replay["filename"])
        self.assertTrue(stored_path.is_file())
        self.assertEqual(b"test log", stored_path.read_bytes())

    def test_same_request_with_different_device_or_content_conflicts(self):
        request_id = str(uuid.uuid4())
        self.post(request_id, "android-a", b"original")
        with self.assertRaises(HTTPError) as device_error:
            self.post(request_id, "android-b", b"original")
        self.assertEqual(409, device_error.exception.code)
        with self.assertRaises(HTTPError) as content_error:
            self.post(request_id, "android-a", b"changed")
        self.assertEqual(409, content_error.exception.code)
        self.assertEqual(1, self.rescue2.RECEIVED_LOGS)

    def test_legacy_request_without_id_remains_uncorrelated_compatible(self):
        url = "http://127.0.0.1:{}/api/upload_log?token=wp3-test-secret&device_id=legacy".format(
            self.server.server_port)
        request = Request(url, data=gzip.compress(b"legacy log"))
        with urlopen(request, timeout=3) as response:
            receipt = json.loads(response.read().decode("utf-8"))
        self.assertEqual("ok", receipt["status"])
        self.assertNotIn("request_id", receipt)
        self.assertTrue((Path(self.temp.name) / receipt["filename"]).is_file())

    def test_invalid_request_id_is_rejected(self):
        url = "http://127.0.0.1:{}/api/upload_log?token=wp3-test-secret&device_id=android-a&request_id=bad".format(
            self.server.server_port)
        request = Request(url, data=gzip.compress(b"test"))
        with self.assertRaises(HTTPError) as error:
            urlopen(request, timeout=3)
        self.assertEqual(400, error.exception.code)

    def test_corrupt_gzip_is_rejected_without_creating_a_log(self):
        request_id = str(uuid.uuid4())
        query = "token=wp3-test-secret&device_id=android-a&request_id={}".format(request_id)
        url = "http://127.0.0.1:{}/api/upload_log?{}".format(self.server.server_port, query)
        request = Request(url, data=b"\\x1f\\x8bnot-a-gzip-stream")
        with self.assertRaises(HTTPError) as error:
            urlopen(request, timeout=3)
        self.assertEqual(400, error.exception.code)
        self.assertEqual([], list(Path(self.temp.name).glob("*.log")))

    def test_route_selection_uses_os_selected_source_address(self):
        fake_socket = unittest.mock.Mock()
        fake_socket.getsockname.return_value = ("192.168.50.10", 0)
        with patch.object(self.rescue2.socket, "socket", return_value=fake_socket):
            self.assertEqual("192.168.50.10",
                             self.rescue2._route_source_ip_for_target("192.168.50.20"))
        fake_socket.connect.assert_called_once_with(("192.168.50.20", self.rescue2.UDP_DEVICE_PORT))
        fake_socket.close.assert_called_once()

    def test_local_url_is_rewritten_and_gets_unique_request_id(self):
        with patch.object(self.rescue2, "get_all_local_ips", return_value=["192.168.1.10"]), \
             patch.object(self.rescue2, "get_local_ip", return_value="192.168.1.10"), \
             patch.object(self.rescue2, "_route_source_ip_for_target", return_value="192.168.50.10"):
            first_id, second_id = str(uuid.uuid4()), str(uuid.uuid4())
            first, correlated = self.rescue2._build_target_log_upload_url(
                "http://192.168.1.10:9090/api/report?mode=manual", "192.168.50.20", first_id)
            second, _ = self.rescue2._build_target_log_upload_url(
                "http://192.168.1.10:9090/api/report?mode=manual", "192.168.50.21", second_id)
        self.assertEqual(first_id, correlated)
        self.assertIn("192.168.50.10:9090", first)
        self.assertIn("mode=manual", first)
        self.assertIn("request_id=" + first_id, first)
        self.assertIn("request_id=" + second_id, second)
        self.assertNotEqual(first, second)

    def test_external_url_is_not_rewritten_or_correlated(self):
        with patch.object(self.rescue2, "get_all_local_ips", return_value=["192.168.1.10"]), \
             patch.object(self.rescue2, "get_local_ip", return_value="192.168.1.10"), \
             patch.object(self.rescue2, "_route_source_ip_for_target") as route:
            url, request_id = self.rescue2._build_target_log_upload_url(
                "https://logs.example.net/api/report", "192.168.50.20", str(uuid.uuid4()))
        self.assertEqual("https://logs.example.net/api/report", url)
        self.assertIsNone(request_id)
        route.assert_not_called()


if __name__ == "__main__":
    unittest.main()
