import os
import unittest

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
