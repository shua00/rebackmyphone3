import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest import mock
import zipfile

from build_identity import load_build_identity
from tools.package_python_component import build_component_package
from tools.generate_build_identity import generate_build_identity

FIXED_TIME = "2026-12-27T12:00:00+08:00"
COMMON = ("build_identity.py", "lan_p2p_core.py", "lan_p2p_network_paths.py")


class PythonComponentPackageTests(unittest.TestCase):
    def setUp(self):
        self.github_sha_patcher = mock.patch.dict(os.environ, {"GITHUB_SHA": ""})
        self.github_sha_patcher.start()
        self.identity_path_patcher = mock.patch.dict(os.environ, {"DF_BUILD_IDENTITY_PATH": ""})
        self.identity_path_patcher.start()

    def tearDown(self):
        self.identity_path_patcher.stop()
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
        (root / "requirements-lan-p2p.txt").write_text(
            "psutil>=5.9,<8\n", encoding="utf-8")
        subprocess.run(["git", "-C", str(root), "init"], check=True, stdout=subprocess.DEVNULL)
        subprocess.run(["git", "-C", str(root), "config", "user.email", "ci@example.invalid"], check=True)
        subprocess.run(["git", "-C", str(root), "config", "user.name", "CI Test"], check=True)
        subprocess.run(["git", "-C", str(root), "add", *sources.keys(), *COMMON, "requirements-lan-p2p.txt"], check=True)
        subprocess.run(["git", "-C", str(root), "commit", "-m", "fixture"], check=True,
                       stdout=subprocess.DEVNULL)

    def test_rs_package_verifies_component_and_all_shared_runtime_files(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            output = Path(temp) / "dist"
            deploy = Path(temp) / "deploy"
            root.mkdir()
            self.make_repo(root)
            archive, _, manifest = build_component_package(
                root, output, "RS", build_time_gmt8=FIXED_TIME)
            with zipfile.ZipFile(archive) as package:
                expected = {"rescue2.py", *COMMON, "requirements-lan-p2p.txt",
                            "build_identity.json", "DEPLOYMENT_README.md",
                            "manifest.json", "SHA256SUMS"}
                self.assertEqual(set(package.namelist()), expected)
                package.extractall(deploy)
                readme = package.read("DEPLOYMENT_README.md").decode("utf-8")
                self.assertIn("pip install -r requirements-lan-p2p.txt", readme)
                self.assertIn("psutil>=5.9,<8",
                              package.read("requirements-lan-p2p.txt").decode("utf-8"))
                package_manifest = json.loads(package.read("manifest.json").decode("utf-8"))
                self.assertEqual("requirements-lan-p2p.txt",
                                 package_manifest["external_dependencies"]["requirements_file"])
                self.assertNotIn("chat_dedup.sqlite3", package.namelist())
            identity = load_build_identity("RS", "rs-test-r1", 2, deploy / "rescue2.py",
                                           "runtime-1", "cfg")
            self.assertEqual(identity["build_identity_status"], "verified")
            self.assertEqual(set(manifest["runtime_files"]), {"rescue2.py", *COMMON})
            self.assertEqual("requirements-lan-p2p.txt",
                             manifest["external_dependencies"]["requirements_file"])
            for name, item in manifest["runtime_files"].items():
                self.assertEqual(item["sha256"], hashlib.sha256((deploy / name).read_bytes()).hexdigest())

            (deploy / "lan_p2p_core.py").write_text("# tampered\n", encoding="utf-8")
            invalid = load_build_identity("RS", "rs-test-r1", 2, deploy / "rescue2.py",
                                          "runtime-2", "cfg")
            self.assertEqual(invalid["build_identity_status"], "invalid")

    def test_rejects_symlinked_runtime_dependency(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            root.mkdir()
            self.make_repo(root)
            external = Path(temp) / "outside.py"
            external.write_text("# external\n", encoding="utf-8")
            try:
                (root / "lan_p2p_core.py").unlink()
                (root / "lan_p2p_core.py").symlink_to(external)
            except (OSError, NotImplementedError):
                self.skipTest("symlinks are unavailable on this runner")
            with self.assertRaisesRegex(ValueError, "symlink"):
                build_component_package(root, Path(temp) / "dist", "RS",
                                        build_time_gmt8=FIXED_TIME)

    def test_rejects_symlinked_identity_manifest_at_runtime(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "deploy"
            root.mkdir()
            (root / "rescue2.py").write_text('BUILD_VERSION = "rs-test-r1"\n', encoding="utf-8")
            (root / "build_identity.json").symlink_to(Path(temp) / "outside.json")
            result = load_build_identity("RS", "rs-test-r1", 2, root / "rescue2.py", "id", "cfg")
            self.assertEqual(result["build_identity_status"], "invalid")

    def test_runtime_manifest_must_cover_exact_shared_dependency_closure(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            deploy = Path(temp) / "deploy"
            root.mkdir()
            self.make_repo(root)
            archive, _, _ = build_component_package(
                root, Path(temp) / "dist", "RS", build_time_gmt8=FIXED_TIME)
            with zipfile.ZipFile(archive) as package:
                package.extractall(deploy)
            manifest_path = deploy / "build_identity.json"
            manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
            del manifest["runtime_files"]["lan_p2p_core.py"]
            manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
            result = load_build_identity("RS", "rs-test-r1", 2, deploy / "rescue2.py", "id", "cfg")
            self.assertEqual(result["build_identity_status"], "invalid")

    def test_build_identity_output_cannot_escape_or_follow_symlink(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            root.mkdir()
            self.make_repo(root)
            with self.assertRaisesRegex(ValueError, "inside source root|normalized"):
                generate_build_identity(root, root / ".." / "outside.json",
                                        build_time_gmt8=FIXED_TIME)
            target = Path(temp) / "outside.json"
            try:
                (root / "build_identity.json").symlink_to(target)
            except (OSError, NotImplementedError):
                self.skipTest("symlinks are unavailable on this runner")
            with self.assertRaisesRegex(ValueError, "symlink"):
                generate_build_identity(root, root / "build_identity.json",
                                        build_time_gmt8=FIXED_TIME)

    def test_missing_shared_runtime_dependency_is_invalid(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "repo"
            deploy = Path(temp) / "deploy"
            root.mkdir()
            self.make_repo(root)
            archive, _, _ = build_component_package(
                root, Path(temp) / "dist", "RS", build_time_gmt8=FIXED_TIME)
            with zipfile.ZipFile(archive) as package:
                package.extractall(deploy)
            (deploy / "lan_p2p_network_paths.py").unlink()
            result = load_build_identity("RS", "rs-test-r1", 2, deploy / "rescue2.py", "id", "cfg")
            self.assertEqual(result["build_identity_status"], "invalid")

    def test_missing_identity_is_unavailable_not_verified(self):
        with tempfile.TemporaryDirectory() as temp:
            source = Path(temp) / "rescue2.py"
            source.write_text('BUILD_VERSION = "rs-test-r1"\n', encoding="utf-8")
            result = load_build_identity("RS", "rs-test-r1", 2, source, "id", "cfg")
            self.assertEqual(result["build_identity_status"], "unavailable")


if __name__ == "__main__":
    unittest.main()
