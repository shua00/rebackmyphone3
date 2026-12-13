"""Cross-platform generator tests for shared Python component build identity."""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest import mock

from tools.generate_build_identity import generate_build_identity, write_build_identity

FIXED_TIME = "2026-12-13T16:00:00+08:00"


class GenerateBuildIdentityTests(unittest.TestCase):
    def make_repository(self, root):
        root = Path(root)
        for filename, version in (
            ("server2.py", "20261212-ports-r7"),
            ("rescue2.py", "20261126-1445"),
            ("chat.py", "20261122-P2P-r2"),
        ):
            (root / filename).write_text(
                'BUILD_VERSION = "{}"\\n'.format(version), encoding="utf-8")
        subprocess.run(["git", "-C", str(root), "init"], check=True,
                       stdout=subprocess.DEVNULL)
        subprocess.run(["git", "-C", str(root), "config", "user.email", "ci@example.invalid"],
                       check=True)
        subprocess.run(["git", "-C", str(root), "config", "user.name", "CI Test"],
                       check=True)
        subprocess.run(["git", "-C", str(root), "add", "server2.py", "rescue2.py", "chat.py"],
                       check=True)
        subprocess.run(["git", "-C", str(root), "commit", "-m", "fixture"],
                       check=True, stdout=subprocess.DEVNULL)
        return subprocess.check_output(
            ["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()

    def test_generates_manifest_and_ignores_its_own_output_for_dirty_state(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            commit = self.make_repository(root)
            output = root / "build_identity.json"
            with mock.patch.dict(os.environ, {"GITHUB_SHA": ""}):
                manifest = generate_build_identity(
                    root, output_path=output, build_time_gmt8=FIXED_TIME)
                self.assertFalse(manifest["build_dirty"])
                self.assertEqual(manifest["git_commit"], commit)
                self.assertEqual(set(manifest["components"]), {"SV", "RS", "CH"})
                self.assertEqual(
                    {item["build_version"] for item in manifest["components"].values()},
                    {"20261212-ports-r7", "20261126-1445", "20261122-P2P-r2"})
                write_build_identity(manifest, output)
                second = generate_build_identity(
                    root, output_path=output, build_time_gmt8=FIXED_TIME)
            self.assertFalse(second["build_dirty"])
            self.assertEqual(json.loads(output.read_text(encoding="utf-8")), manifest)
            self.assertFalse(list(root.glob("build_identity.json.*.tmp")))

    def test_single_component_change_keeps_independent_versions_and_marks_dirty(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self.make_repository(root)
            baseline = generate_build_identity(
                root, output_path=root / "build_identity.json",
                build_time_gmt8=FIXED_TIME, expected_commit="")
            (root / "chat.py").write_text(
                'BUILD_VERSION = "20261213-chat-r3"\\n', encoding="utf-8")
            updated = generate_build_identity(
                root, output_path=root / "build_identity.json",
                build_time_gmt8=FIXED_TIME, expected_commit="")
            self.assertTrue(updated["build_dirty"])
            self.assertEqual(
                updated["components"]["CH"]["build_version"], "20261213-chat-r3")
            self.assertEqual(
                updated["components"]["SV"]["build_version"],
                baseline["components"]["SV"]["build_version"])
            self.assertEqual(
                updated["components"]["RS"]["build_version"],
                baseline["components"]["RS"]["build_version"])
            self.assertNotEqual(
                updated["components"]["CH"]["source_sha256"],
                baseline["components"]["CH"]["source_sha256"])

    def test_rejects_commit_mismatch_and_invalid_build_time(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            commit = self.make_repository(root)
            with self.assertRaisesRegex(ValueError, "does not match"):
                generate_build_identity(root, expected_commit="a" * 40)
            with self.assertRaisesRegex(ValueError, "ISO 8601"):
                generate_build_identity(
                    root, expected_commit=commit, build_time_gmt8="2026-12-13 16:00")


if __name__ == "__main__":
    unittest.main()
