import ast
import io
import json
import hashlib
import pathlib
import re
import unittest
import zipfile


class Rescue2DiagnosticPullTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        root = pathlib.Path(__file__).resolve().parents[1]
        cls.source = (root / "rescue2.py").read_text(encoding="utf-8")
        cls.tree = ast.parse(cls.source)
        node = next(item for item in cls.tree.body
                    if isinstance(item, ast.FunctionDef)
                    and item.name == "classify_diagnostic_upload")
        isolated = ast.Module(body=[node], type_ignores=[])
        namespace = {"io": io, "zipfile": zipfile, "_json": json, "re": re, "hashlib": hashlib}
        exec(compile(isolated, "rescue2.py", "exec"), namespace)
        cls.classify = staticmethod(namespace["classify_diagnostic_upload"])

    def _bundle(self, include_required=True, malformed_manifest=False):
        output = io.BytesIO()
        with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as archive:
            entries = []
            if include_required:
                collection = json.dumps({"schemaVersion": 1}).encode("utf-8")
                history = json.dumps(
                    {"schemaVersion": 1, "reports": []}).encode("utf-8")
                for path, content in (
                        ("collection_status.json", collection),
                        ("reports/diagnostic_history.json", history)):
                    entries.append({
                        "path": path,
                        "bytes": len(content),
                        "sha256": __import__("hashlib").sha256(content).hexdigest(),
                    })
                    archive.writestr(path, content)
            manifest = {
                "bundleSchemaVersion": 2,
                "entries": entries,
            }
            archive.writestr(
                "manifest.json",
                "{" if malformed_manifest else json.dumps(manifest))
            archive.writestr("logs/device_log.txt", "P2P evidence")
        return output.getvalue()
    def test_classifier_accepts_only_complete_schema_valid_crc_valid_diagnostic_bundle(self):
        kind, entries = self.classify(self._bundle())
        self.assertEqual("diagnostic", kind)
        self.assertIn("manifest.json", entries)
        self.assertIn("collection_status.json", entries)
        self.assertIn("reports/diagnostic_history.json", entries)

    def test_classifier_distinguishes_plain_logs_incomplete_zips_and_corrupt_zips(self):
        self.assertEqual("log", self.classify(b"ordinary device log")[0])
        self.assertEqual("zip", self.classify(self._bundle(include_required=False))[0])
        self.assertEqual("invalid_zip", self.classify(b"PK\x03\x04broken")[0])

    def test_classifier_rejects_crc_valid_zip_with_malformed_diagnostic_json(self):
        self.assertEqual("zip", self.classify(self._bundle(malformed_manifest=True))[0])

    def test_rescue_receiver_stores_and_counts_only_verified_diagnostic_bundles(self):
        start = self.source.index("    def _handle_upload_log(self):")
        end = self.source.index("    def _handle_report(self):", start)
        handler = self.source[start:end]
        self.assertIn("global RECEIVED_LOGS, RECEIVED_DIAGNOSTICS", handler)
        self.assertIn('".diag.zip"', handler)
        self.assertIn('info["last_diagnostic"] = received_at', handler)
        self.assertIn('info["last_diagnostic_filename"] = filename', handler)
        self.assertIn('info["last_diagnostic_size"] = len(data)', handler)
        self.assertIn('"diagnostic_valid": upload_kind == "diagnostic"', handler)
        self.assertIn("ZIP 校验失败或文件损坏", handler)

    def test_one_click_pull_reuses_existing_android_upload_command_and_checks_bundle_receipt(self):
        start = self.source.index("def pull_diagnostics_multi(")
        end = self.source.index("# ===== ADB 核心模块 =====", start)
        pull = self.source[start:end]
        self.assertIn("FIND_ME_UPLOAD_LOG:", pull)
        self.assertIn("last_diagnostic", pull)
        self.assertIn("time.time() + 90", pull)
        self.assertNotIn(":clear", pull)
        self.assertIn("不是完整诊断 ZIP", pull)
        self.assertIn('receiver_url = "http://{}:{}/api/report"', self.source)

    def test_existing_android_upload_command_resolves_rescue_base_to_upload_log_endpoint(self):
        root = pathlib.Path(__file__).resolve().parents[1]
        android = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8")
        self.assertIn("uploadLog(tempUrl, clearAfter);", android)
        self.assertIn('buildApiUrl(baseUrl, "upload_log")', android)
        self.assertIn('return scheme + "://" + authority + "/api/" + apiName;', android)

    def test_diagnostic_pull_is_exposed_as_diagnostic_menu_item(self):
        start = self.source.index("def menu_d_diagnostic():")
        end = self.source.index("def menu_f_todo():", start)
        menu = self.source[start:end]
        self.assertIn("[6] 一键拉取诊断 ZIP", menu)
        self.assertIn('"6"', menu)
        self.assertIn("pull_diagnostics_multi(targets, receiver_url)", menu)


if __name__ == "__main__":
    unittest.main()
