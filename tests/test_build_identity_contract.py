import ast
import hashlib
import json
import os
import re
import runpy
import shutil
import tempfile
import unittest
from unittest import mock

ROOT = os.path.dirname(os.path.dirname(__file__))


class BuildIdentityContractTests(unittest.TestCase):
    def read(self, relative_path):
        with open(os.path.join(ROOT, relative_path), "r", encoding="utf-8") as stream:
            return stream.read()

    def assert_python_identity(self, path, component, startup_event):
        source = self.read(path)
        self.assertIn('COMPONENT = "' + component + '"', source)
        self.assertIn("RUNTIME_INSTANCE_ID = uuid.uuid4().hex", source)
        self.assertIn("def _build_identity_fields():", source)
        self.assertIn("hashlib.sha256(", source)
        for field in (
            '"component": COMPONENT',
            '"build_version": BUILD_VERSION',
            '"protocol_version": PROTOCOL_VERSION',
            '"git_commit": git_commit',
            '"build_time_gmt8":',
            '"build_dirty": build_dirty',
            '"runtime_instance_id": RUNTIME_INSTANCE_ID',
            '"config_fingerprint": config_fingerprint',
        ):
            self.assertIn(field, source)
        for env_name in ("DF_GIT_COMMIT", "DF_BUILD_TIME_GMT8", "DF_BUILD_DIRTY"):
            self.assertIn(env_name, source)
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
        for field in ("component", "git_commit", "build_time_gmt8",
                      "build_dirty", "runtime_instance_id", "config_fingerprint"):
            self.assertIn('"' + field + '"', source)

    def load_identity_function(self, relative_path, component):
        source = self.read(relative_path)
        tree = ast.parse(source, filename=relative_path)
        function = next(node for node in tree.body
                        if isinstance(node, ast.FunctionDef)
                        and node.name == "_build_identity_fields")
        module = ast.Module(body=[function], type_ignores=[])
        namespace = {
            "hashlib": hashlib,
            "_json": json,
            "os": os,
            "re": re,
            "COMPONENT": component,
            "BUILD_VERSION": "test-build-version",
            "PROTOCOL_VERSION": 2,
            "RUNTIME_INSTANCE_ID": "test-runtime-instance",
            "CONFIG_FINGERPRINT_INPUT": {"port": 8888, "mode": "test"},
        }
        exec(compile(module, relative_path, "exec"), namespace)
        return namespace["_build_identity_fields"]

    def test_python_identity_fields_are_runtime_values(self):
        for path, component in (
            ("rescue2.py", "RS"),
            ("server2.py", "SV"),
            ("chat.py", "CH"),
        ):
            build_identity = self.load_identity_function(path, component)
            with mock.patch.dict(os.environ, {
                "DF_GIT_COMMIT": "a" * 40,
                "DF_BUILD_TIME_GMT8": "2026-12-13T15:00:00+08:00",
                "DF_BUILD_DIRTY": "false",
            }):
                identity = build_identity()
            self.assertEqual(identity["component"], component)
            self.assertEqual(identity["build_version"], "test-build-version")
            self.assertEqual(identity["protocol_version"], 2)
            self.assertEqual(identity["git_commit"], "a" * 40)
            self.assertEqual(identity["build_time_gmt8"], "2026-12-13T15:00:00+08:00")
            self.assertEqual(identity["build_dirty"], "false")
            self.assertEqual(identity["runtime_instance_id"], "test-runtime-instance")
            self.assertRegex(identity["config_fingerprint"], r"^[0-9a-f]{16}$")

    def test_python_identity_invalid_environment_is_unavailable(self):
        build_identity = self.load_identity_function("chat.py", "CH")
        with mock.patch.dict(os.environ, {
            "DF_GIT_COMMIT": "not-a-commit",
            "DF_BUILD_TIME_GMT8": "",
            "DF_BUILD_DIRTY": "maybe",
        }):
            identity = build_identity()
        self.assertEqual(identity["git_commit"], "unavailable")
        self.assertEqual(identity["build_time_gmt8"], "unavailable")
        self.assertEqual(identity["build_dirty"], "unavailable")

    def test_python_services_emit_startup_identity_events(self):
        with tempfile.TemporaryDirectory() as temp_root:
            env = {
                "DF_GIT_COMMIT": "b" * 40,
                "DF_BUILD_TIME_GMT8": "2026-12-13T15:30:00+08:00",
                "DF_BUILD_DIRTY": "false",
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
                        local_copy = os.path.join(temp_root, filename)
                        shutil.copyfile(os.path.join(ROOT, filename), local_copy)
                        namespace = runpy.run_path(local_copy)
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
                self.assertIn("b" * 40, log_text)
                self.assertIn("2026-12-13T15:30:00+08:00", log_text)
                self.assertIn("runtime_instance_id", log_text)
                self.assertIn("config_fingerprint", log_text)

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
