import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest import mock
import zipfile

from tools.package_python_component import build_component_package

FIXED_TIME = "2026-12-13T17:00:00+08:00"
COMMON = ("build_identity.py", "lan_p2p_core.py", "lan_p2p_network_paths.py")


class PythonComponentPackageTests(unittest.TestCase):
    def setUp(self):
        self.github_sha_patcher = mock.patch.dict(os.environ, {"GITHUB_SHA": ""})
        self.github_sha_patcher.start()

    def tearDown(self):
        self.github_sha_patcher.stop()

    def make_repo(self, root):
        root = Path(root)
        sources = {
            "server2.py": 'BUILD_VERSION = "sv-test-r1"\n',
            "rescue2.py": 'BUILD_VERSION = "rs-test-r1"\n',
            "chat.py": 'BUILD_VERSION = "ch-test-r1"\n',
        }
        for name, content in sources.items():
            (root / name).write_text(content, encoding="utf-8")
        for name in COMMON:
            (root / name).write_text("# fixture " + name + "\n", encoding="utf-8")
        subprocess.run(["git", "-C", str(root), "init"], check=True,
                       stdout=subprocess.DEVNULL)
        subprocess.run(["git", "-C", str(root), "config", "user.email", "ci@example.invalid"],
                       check=True)
        subprocess.run(["git", "-C", str(root), "config", "user.name", "CI Test"],
                       check=True)
        subprocess.run(["git", "-C", str(root), "add", *sources.keys(), *COMMON],
                       check=True)
        subprocess.run(["git", "-C", str(root), "commit", "-m", "fixture"],
                       check=True, stdout=subprocess.DEVNULL)

    def test_rs_and_ch_archives_have_exact_minimal_closure_and_verified_identity(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            output = Path(temp) / "dist"
            root.mkdir()
            self.make_repo(root)
            for component, source in (("RS", "rescue2.py"), ("CH", "chat.py")):
                archive, checksum, manifest = build_component_package(
                    root, output, component, build_time_gmt8=FIXED_TIME)
                expected = {
                    source, *COMMON, "build_identity.json",
                    "DEPLOYMENT_README.md", "manifest.json", "SHA256SUMS"
                }
                with zipfile.ZipFile(archive) as package:
                    self.assertEqual(set(package.namelist()), expected)
                    data = {name: package.read(name) for name in package.namelist()}
                self.assertEqual(manifest["component"], component)
                self.assertFalse(manifest["build_identity"]["build_dirty"])
                item = manifest["build_identity"]["components"][component]
                self.assertEqual(item["source_sha256"], hashlib.sha256(data[source]).hexdigest())
                self.assertEqual(json.loads(data["build_identity.json"]), manifest["build_identity"])
                self.assertNotIn("server2.py", data)
                self.assertNotIn("chat.py" if component == "RS" else "rescue2.py", data)
                self.assertNotIn("track_history.db", data)
                self.assertNotIn("chat_dedup.sqlite3", data)
                if component == "RS":
                    readme = data["DEPLOYMENT_README.md"].decode("utf-8")
                    self.assertIn("Windows DPAPI administrator identity feature is unavailable", readme)
                self.assertTrue(checksum.is_file())
                checksum_lines = data["SHA256SUMS"].decode("ascii").splitlines()
                listed = {}
                for line in checksum_lines:
                    digest, name = line.split("  ", 1)
                    listed[name] = digest
                self.assertEqual(set(listed), expected - {"SHA256SUMS"})
                for name, digest in listed.items():
                    self.assertEqual(hashlib.sha256(data[name]).hexdigest(), digest)
                repeat_archive, _, _ = build_component_package(
                    root, output, component, build_time_gmt8=FIXED_TIME)
                self.assertEqual(archive.read_bytes(), repeat_archive.read_bytes())

    def test_rejects_unknown_component_and_missing_runtime_file(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            root.mkdir()
            self.make_repo(root)
            with self.assertRaisesRegex(ValueError, "component must be"):
                build_component_package(root, Path(temp) / "dist", "SV",
                                        build_time_gmt8=FIXED_TIME)
            (root / "lan_p2p_core.py").unlink()
            with self.assertRaisesRegex(FileNotFoundError, "lan_p2p_core.py"):
                build_component_package(root, Path(temp) / "dist", "CH",
                                        build_time_gmt8=FIXED_TIME)

    def test_rejects_unversioned_component_source(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            root.mkdir()
            self.make_repo(root)
            (root / "chat.py").write_text("print('no version')\n", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "BUILD_VERSION not found"):
                build_component_package(root, Path(temp) / "dist", "CH",
                                        build_time_gmt8=FIXED_TIME)


if __name__ == "__main__":
    unittest.main()
