import hashlib
import json
import os
import re
import runpy
import shutil
import tempfile
import unittest
from unittest import mock

from build_identity import load_build_identity

ROOT = os.path.dirname(os.path.dirname(__file__))
BUILD_TIME = "2026-12-13T15:30:00+08:00"
COMMIT = "b" * 40
COMPONENTS = (("rescue2.py", "RS"), ("server2.py", "SV"), ("chat.py", "CH"))


class BuildIdentityContractTests(unittest.TestCase):
    def read(self, relative_path):
        with open(os.path.join(ROOT, relative_path), "r", encoding="utf-8") as stream:
            return stream.read()

    def component_manifest(self, root, filenames=None):
        filenames = filenames or [name for name, _ in COMPONENTS]
        components = {}
        for filename, component in COMPONENTS:
            source_path = os.path.join(root, filename)
            if filename not in filenames:
                continue
            source = open(source_path, "rb").read()
            source_text = source.decode("utf-8")
            match = re.search(r'^BUILD_VERSION\s*=\s*["\']([^"\']+)["\']',
                              source_text, re.MULTILINE)
            self.assertIsNotNone(match, filename)
            components[component] = {
                "build_version": match.group(1),
                "source_sha256": hashlib.sha256(source).hexdigest(),
                "source_file": filename,
            }
        return {
            "schema_version": 1,
            "git_commit": COMMIT,
            "build_time_gmt8": BUILD_TIME,
            "build_dirty": False,
            "components": components,
        }

    def assert_python_identity(self, path, component, startup_event):
        source = self.read(path)
        self.assertIn('COMPONENT = "' + component + '"', source)
        self.assertIn("RUNTIME_INSTANCE_ID = uuid.uuid4().hex", source)
        self.assertIn("def _build_identity_fields():", source)
        self.assertIn("from build_identity import load_build_identity", source)
        self.assertIn("return load_build_identity(", source)
        self.assertIn(startup_event, source)

    def test_rescue2_identity_contract(self):
        self.assert_python_identity(
            "rescue2.py", "RS",
            '_diag_event("rescue2_startup", **_build_identity_fields()'
        )

    def test_server2_identity_contract(self):
        self.assert_python_identity(
            "server2.py", "SV",
            '_diag_event("server2_startup", **_build_identity_fields()'
        )

    def test_chat_identity_contract(self):
        source = self.read("chat.py")
        self.assertIn('BUILD_VERSION = "20261122-P2P-r2"', source)
        self.assertIn('PROTOCOL_VERSION = 2', source)
        self.assert_python_identity(
            "chat.py", "CH",
            '_diag_event("chat_startup", **_build_identity_fields()'
        )

    def test_component_versions_remain_independent(self):
        versions = {}
        for filename, component in COMPONENTS:
            match = re.search(r'^BUILD_VERSION\s*=\s*["\']([^"\']+)["\']',
                              self.read(filename), re.MULTILINE)
            self.assertIsNotNone(match)
            versions[component] = match.group(1)
        self.assertEqual(set(versions), {"RS", "SV", "CH"})
        self.assertEqual(len(versions), 3)
        self.assertEqual(len(set(versions.values())), 3)

    def test_python_identity_fields_are_manifest_verified(self):
        with tempfile.TemporaryDirectory() as temp_root:
            for filename, _ in COMPONENTS:
                shutil.copyfile(os.path.join(ROOT, filename),
                                os.path.join(temp_root, filename))
            manifest = self.component_manifest(temp_root)
            manifest_path = os.path.join(temp_root, "build_identity.json")
            with open(manifest_path, "w", encoding="utf-8") as stream:
                json.dump(manifest, stream)
            with mock.patch.dict(os.environ, {"DF_BUILD_IDENTITY_PATH": manifest_path}):
                for filename, component in COMPONENTS:
                    item = manifest["components"][component]
                    identity = load_build_identity(
                        component, item["build_version"], 2,
                        os.path.join(temp_root, filename), "runtime-test", "a" * 16
                    )
                    self.assertEqual(identity["component"], component)
                    self.assertEqual(identity["git_commit"], COMMIT)
                    self.assertEqual(identity["build_time_gmt8"], BUILD_TIME)
                    self.assertEqual(identity["build_dirty"], "false")
                    self.assertEqual(identity["build_identity_status"], "verified")
                    self.assertEqual(identity["runtime_instance_id"], "runtime-test")

    def test_missing_or_mismatched_manifest_fails_closed(self):
        with tempfile.TemporaryDirectory() as temp_root:
            source_path = os.path.join(temp_root, "chat.py")
            shutil.copyfile(os.path.join(ROOT, "chat.py"), source_path)
            missing = load_build_identity("CH", "20261122-P2P-r2", 2,
                                          source_path, "runtime", "f" * 16)
            self.assertEqual(missing["git_commit"], "unavailable")
            self.assertEqual(missing["build_identity_status"], "unavailable")
            manifest = self.component_manifest(ROOT)
            manifest["components"]["CH"]["source_sha256"] = "0" * 64
            manifest_path = os.path.join(temp_root, "build_identity.json")
            with open(manifest_path, "w", encoding="utf-8") as stream:
                json.dump(manifest, stream)
            with mock.patch.dict(os.environ, {"DF_BUILD_IDENTITY_PATH": manifest_path}):
                invalid = load_build_identity("CH", "20261122-P2P-r2", 2,
                                              source_path, "runtime", "f" * 16)
            self.assertEqual(invalid["git_commit"], "unavailable")
            self.assertEqual(invalid["build_identity_status"], "invalid")

    def test_python_services_emit_startup_identity_events(self):
        with tempfile.TemporaryDirectory() as temp_root:
            for filename, _ in COMPONENTS:
                shutil.copyfile(os.path.join(ROOT, filename),
                                os.path.join(temp_root, filename))
            manifest = self.component_manifest(temp_root)
            manifest_path = os.path.join(temp_root, "build_identity.json")
            with open(manifest_path, "w", encoding="utf-8") as stream:
                json.dump(manifest, stream)
            env = {
                "DF_BUILD_IDENTITY_PATH": manifest_path,
                "DF_RESCUE_DB_PATH": os.path.join(temp_root, "rescue.sqlite"),
                "DF_RESCUE_DIAG_LOG_PATH": os.path.join(temp_root, "rescue.log"),
                "DF_CHAT_DB_PATH": os.path.join(temp_root, "chat.sqlite"),
                "DF_CHAT_DIAG_LOG_PATH": os.path.join(temp_root, "chat.log"),
                "DF_SERVER2_DIAG_LOG_PATH": os.path.join(temp_root, "server2.log"),
            }
            previous_cwd = os.getcwd()
            if ROOT not in __import__("sys").path:
                __import__("sys").path.insert(0, ROOT)
            try:
                os.chdir(temp_root)
                with mock.patch.dict(os.environ, env):
                    for filename, event_name in (
                        ("rescue2.py", "rescue2_startup"),
                        ("server2.py", "server2_startup"),
                        ("chat.py", "chat_startup"),
                    ):
                        namespace = runpy.run_path(os.path.join(temp_root, filename))
                        namespace["_diag_event"](
                            event_name, **namespace["_build_identity_fields"]()
                        )
            finally:
                os.chdir(previous_cwd)
            for log_name, component in (
                ("rescue.log", "RS"),
                ("server2.log", "SV"),
                ("chat.log", "CH"),
            ):
                with open(os.path.join(temp_root, log_name), "r", encoding="utf-8") as stream:
                    log_text = stream.read()
                self.assertIn(component, log_text)
                self.assertIn(COMMIT, log_text)
                self.assertIn(BUILD_TIME, log_text)
                self.assertIn("build_identity_status", log_text)
                self.assertIn("verified", log_text)

    def test_android_build_identity_is_injected_and_logged(self):
        gradle = self.read("app/build.gradle")
        build_info = self.read("app/src/main/java/com/example/devicefinder/BuildInfo.java")
        tracking = self.read("app/src/main/java/com/example/devicefinder/TrackingService.java")
        for field in ("GIT_COMMIT", "BUILD_DIRTY", "BUILD_TIME_GMT8", "CONFIG_FINGERPRINT"):
            self.assertIn('"' + field + '"', gradle)
            self.assertIn("BuildConfig." + field, build_info)
        for field in ("git_commit", "build_time_gmt8", "build_dirty",
                      "runtime_instance_id", "config_fingerprint"):
            self.assertIn(field, tracking)


if __name__ == "__main__":
    unittest.main()
