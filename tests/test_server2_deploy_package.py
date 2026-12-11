"""Tests for the minimal Armbian server2 deployment package."""
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import zipfile

from tools.package_server2_deploy import RUNTIME_FILES, build_package

ROOT = Path(__file__).resolve().parents[1]


class Server2DeployPackageTests(unittest.TestCase):
    def test_package_contains_only_runtime_modules_and_auditable_metadata(self):
        with tempfile.TemporaryDirectory() as temp:
            archive_path, checksum_path, manifest = build_package(ROOT, temp)
            self.assertTrue(archive_path.is_file())
            self.assertTrue(checksum_path.is_file())
            self.assertEqual(set(manifest["runtime_files"]), set(RUNTIME_FILES))
            with zipfile.ZipFile(archive_path) as archive:
                names = set(archive.namelist())
                self.assertEqual(names, set(RUNTIME_FILES) | {
                    "DEPLOYMENT_README.md", "manifest.json", "SHA256SUMS",
                    "armbian_candidate_preflight.py"})
                self.assertNotIn("track_history.db", names)
                self.assertNotIn("chat_dedup.sqlite3", names)
                self.assertFalse(any(name.startswith("uploads/") for name in names))
                packaged_manifest = json.loads(archive.read("manifest.json"))
                self.assertEqual(
                    set(packaged_manifest["isolated_validation"]["environment"]),
                    {"DF_HTTP_PORT", "DF_HEALTH_PORT", "DF_UDP_LISTEN_PORT"})
                self.assertIn(
                    "WorkingDirectory/track_history.db",
                    packaged_manifest["isolated_validation"]["data_layout"]["track_history.db"])
                for name in RUNTIME_FILES:
                    data = archive.read(name)
                    self.assertEqual(hashlib.sha256(data).hexdigest(),
                                     packaged_manifest["runtime_files"][name]["sha256"])
                preflight = archive.read("armbian_candidate_preflight.py")
                self.assertEqual(
                    hashlib.sha256(preflight).hexdigest(),
                    packaged_manifest["preflight_tool"]["armbian_candidate_preflight.py"]["sha256"])
                self.assertIn("回滚".encode("utf-8"), archive.read("DEPLOYMENT_README.md"))
            expected = hashlib.sha256(archive_path.read_bytes()).hexdigest()
            checksum_text = checksum_path.read_text(encoding="ascii")
            self.assertIn(expected, checksum_text)
            with zipfile.ZipFile(archive_path) as archive:\n                sums_text = archive.read("SHA256SUMS").decode("utf-8")\n            self.assertIn("armbian_candidate_preflight.py", sums_text)

    def test_identical_inputs_produce_identical_archives(self):
        with tempfile.TemporaryDirectory() as temp:
            first, _, _ = build_package(ROOT, Path(temp) / "one")
            second, _, _ = build_package(ROOT, Path(temp) / "two")
            self.assertEqual(first.read_bytes(), second.read_bytes())


if __name__ == "__main__":
    unittest.main()
