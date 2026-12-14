"""Regression tests for Rescue2 multi-device ADB installation and permission batching."""
import ast
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "rescue2.py"


def _function_node(name):
    tree = ast.parse(SOURCE.read_text(encoding="utf-8"), filename=str(SOURCE))
    return next(node for node in tree.body
                if isinstance(node, ast.FunctionDef) and node.name == name)


def _load_pure_function(name):
    namespace = {}
    module = ast.Module(body=[_function_node(name)], type_ignores=[])
    exec(compile(module, str(SOURCE), "exec"), namespace)
    return namespace[name]


class Rescue2AdbBatchTests(unittest.TestCase):
    def test_device_selection_supports_single_multiple_and_all(self):
        parse = _load_pure_function("parse_adb_device_selection")
        devices = ["usb-A", "192.168.1.2:5555", "usb-C"]
        self.assertEqual(parse("2", devices), [devices[1]])
        self.assertEqual(parse("1,3,1", devices), [devices[0], devices[2]])
        self.assertEqual(parse("all", devices), devices)
        self.assertEqual(parse("", devices), [devices[0]])

    def test_device_selection_rejects_invalid_indexes(self):
        parse = _load_pure_function("parse_adb_device_selection")
        with self.assertRaises(ValueError): parse("0", ["usb-A"])
        with self.assertRaises(ValueError): parse("1,x", ["usb-A"])

    def test_permission_plan_covers_runtime_appops_and_doze(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertIn("ACCESS_BACKGROUND_LOCATION", source)
        self.assertIn("NEARBY_WIFI_DEVICES", source)
        self.assertIn('"SYSTEM_ALERT_WINDOW"', source)
        self.assertIn('"MANAGE_EXTERNAL_STORAGE"', source)
        self.assertIn('"dumpsys", "deviceidle", "whitelist"', source)
        self.assertIn("无障碍、设备管理", source)
        self.assertNotIn('settings", "put", "secure", "enabled_accessibility_services', source)

    def test_install_command_is_scoped_to_each_serial(self):
        build = _load_pure_function("build_adb_install_command")
        self.assertEqual(build("usb-A", "app.apk"),
                         ["adb", "-s", "usb-A", "install", "-r", "-t", "-d", "-g", "app.apk"])
        self.assertEqual(build("usb-A", "other.apk", False),
                         ["adb", "-s", "usb-A", "install", "-r", "-t", "-d", "other.apk"])

    def test_batch_installer_uses_bounded_parallel_workers(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertIn("ThreadPoolExecutor(max_workers=min(8, len(selected)))", source)
        self.assertIn("pool.submit(adb_install_apk_on_device, device, apk_path,", source)
        self.assertIn("def download_and_install_apk(devices):", source)
        self.assertIn("def install_any_apk(devices=None):", source)
        self.assertIn("configure_devicefinder = package_name == PACKAGE_NAME", source)
        self.assertIn("INSTALL_FAILED_UPDATE_INCOMPATIBLE", source)
        self.assertIn("package_name = package if package not in", source)
        self.assertIn("if allow_uninstall and package_name", source)
        self.assertIn("卸载旧版会清除该应用本地数据", source)


if __name__ == "__main__":
    unittest.main()
