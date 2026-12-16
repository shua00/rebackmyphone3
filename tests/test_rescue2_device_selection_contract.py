"""Contract tests for consistent Rescue2 multi-device selection defaults."""
import ast
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "rescue2.py"


def function_node(tree, name):
    return next(node for node in tree.body
                if isinstance(node, ast.FunctionDef) and node.name == name)


class Rescue2DeviceSelectionTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = SOURCE.read_text(encoding="utf-8")
        cls.tree = ast.parse(cls.source, filename=str(SOURCE))
        node = function_node(cls.tree, "parse_adb_device_selection")
        isolated = ast.Module(body=[node], type_ignores=[])
        namespace = {}
        exec(compile(isolated, "rescue2.py", "exec"), namespace)
        cls.parse_adb = staticmethod(namespace["parse_adb_device_selection"])

    def test_adb_blank_input_selects_all_online_devices(self):
        devices = ["zte-serial", "note8-serial", "redmi-serial"]
        self.assertEqual(devices, self.parse_adb("", devices))
        self.assertEqual(devices, self.parse_adb("  ", devices))

    def test_adb_explicit_indexes_select_only_requested_devices(self):
        devices = ["zte-serial", "note8-serial", "redmi-serial"]
        self.assertEqual(["zte-serial"], self.parse_adb("1", devices))
        self.assertEqual(["zte-serial", "redmi-serial"],
                         self.parse_adb("1,3", devices))
        self.assertEqual(devices, self.parse_adb("all", devices))

    def test_adb_cancel_is_not_treated_as_all(self):
        devices = ["zte-serial", "note8-serial"]
        self.assertEqual([], self.parse_adb("0", devices))
        self.assertEqual([], self.parse_adb("q", devices))

    def test_adb_prompt_and_menu_document_all_devices_default(self):
        chooser = function_node(self.tree, "choose_adb_devices")
        chooser_source = ast.get_source_segment(self.source, chooser)
        menu = function_node(self.tree, "menu_e_adb_manager")
        menu_source = ast.get_source_segment(self.source, menu)
        self.assertIn("回车全部设备", chooser_source)
        self.assertIn("回车=全部在线设备", menu_source)
        self.assertIn("devices = choose_adb_devices()", menu_source)

    def test_udp_selector_already_defaults_to_all_known_devices(self):
        chooser = function_node(self.tree, "choose_targets_multi")
        chooser_source = ast.get_source_segment(self.source, chooser)
        self.assertIn("if not choice:", chooser_source)
        self.assertIn("for info in devices.values()", chooser_source)
        self.assertIn("回车全选", chooser_source)

    def test_diagnostic_and_legacy_log_pull_share_the_udp_selector(self):
        diagnostic = function_node(self.tree, "menu_d_diagnostic")
        main = function_node(self.tree, "main")
        diagnostic_source = ast.get_source_segment(self.source, diagnostic)
        main_source = ast.get_source_segment(self.source, main)
        self.assertIn("targets = choose_targets_multi()", diagnostic_source)
        self.assertIn("targets = choose_targets_multi()", main_source)
        self.assertIn("pull_diagnostics_multi(targets, receiver_url)", diagnostic_source)
        self.assertIn("pull_logs_multi(targets,", main_source)


if __name__ == "__main__":
    unittest.main()
