"""Tests for the minimal, reproducible Armbian server2 deployment package."""
import hashlib
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest import mock
import zipfile

from tools.package_server2_deploy import RUNTIME_FILES, build_package

ROOT = Path(__file__).resolve().parents[1]
FIXED_BUILD_TIME = "2026-12-13T15:30:00+08:00"


class Server2DeployPackageTests(unittest.TestCase):
    def test_package_contains_runtime_modules_and_verified_identity_metadata(self):
        with tempfile.TemporaryDirectory() as temp:
            with mock.patch.dict(os.environ, {"DF_BUILD_TIME_GMT8": FIXED_BUILD_TIME}):
                archive_path, checksum_path, manifest = build_package(ROOT, temp)
            self.assertTrue(archive_path.is_file())
            self.assertTrue(checksum_path.is_file())
            self.assertEqual(set(manifest["runtime_files"]), set(RUNTIME_FILES))
            identity = manifest["build_identity"]
            self.assertEqual(identity["schema_version"], 1)
            self.assertRegex(identity["git_commit"], r"^[0-9a-f]{40}$")
            self.assertEqual(identity["build_time_gmt8"], FIXED_BUILD_TIME)
            self.assertIsInstance(identity["build_dirty"], bool)
            self.assertEqual(set(identity["components"]), {"SV", "RS", "CH"})
            self.assertEqual(
                len({v["build_version"] for v in identity["components"].values()}), 3)
            with zipfile.ZipFile(archive_path) as archive:
                names = set(archive.namelist())
                self.assertEqual(names, set(RUNTIME_FILES) | {
                    "DEPLOYMENT_README.md", "manifest.json", "SHA256SUMS",
                    "armbian_candidate_preflight.py", "build_identity.json"})
                self.assertNotIn("track_history.db", names)
                self.assertNotIn("chat_dedup.sqlite3", names)
                self.assertFalse(any(name.startswith("uploads/") for name in names))
                packaged_manifest = json.loads(archive.read("manifest.json"))
                self.assertEqual(packaged_manifest["build_identity"], identity)
                packaged_identity = json.loads(archive.read("build_identity.json"))
                self.assertEqual(packaged_identity, identity)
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
                sums = archive.read("SHA256SUMS").decode("utf-8")
                self.assertIn("build_identity.json", sums)
                self.assertIn("build_identity.py", sums)
                self.assertIn("回滚".encode("utf-8"), archive.read("DEPLOYMENT_README.md"))
            expected = hashlib.sha256(archive_path.read_bytes()).hexdigest()
            checksum_text = checksum_path.read_text(encoding="ascii")
            self.assertIn(expected, checksum_text)

    def test_identical_inputs_and_identity_produce_identical_archives(self):
        with tempfile.TemporaryDirectory() as temp:
            with mock.patch.dict(os.environ, {"DF_BUILD_TIME_GMT8": FIXED_BUILD_TIME}):
                first, _, _ = build_package(ROOT, Path(temp) / "one")
                second, _, _ = build_package(ROOT, Path(temp) / "two")
            self.assertEqual(first.read_bytes(), second.read_bytes())


if __name__ == "__main__":
    unittest.main()
