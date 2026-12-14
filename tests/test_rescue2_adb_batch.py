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
    namespace = {"PACKAGE_NAME": "com.example.devicefinder"}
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
        self.assertEqual(parse("0", devices), [])
        self.assertEqual(parse("返回", devices), [])

    def test_device_selection_rejects_invalid_indexes(self):
        parse = _load_pure_function("parse_adb_device_selection")
        with self.assertRaises(ValueError): parse("2", ["usb-A"])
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


    def test_legacy_one_click_injection_sequence_is_restored(self):
        build = _load_pure_function("build_adb_one_click_injection_commands")
        commands = build()
        self.assertEqual(commands[:6], [
            ["cmd", "appops", "set", "com.example.devicefinder", "START_FOREGROUND", "allow"],
            ["cmd", "appops", "set", "com.example.devicefinder", "RUN_IN_BACKGROUND", "allow"],
            ["cmd", "appops", "set", "com.example.devicefinder", "INSTANT_APP_START_FOREGROUND", "allow"],
            ["pm", "grant", "com.example.devicefinder", "android.permission.WRITE_SECURE_SETTINGS"],
            ["dumpsys", "deviceidle", "whitelist", "+com.example.devicefinder"],
            ["cmd", "appops", "write-settings"],
        ])
        self.assertIn(["cmd", "appops", "set", "com.example.devicefinder",
                       "SYSTEM_ALERT_WINDOW", "allow"], commands)

    def test_all_adb_device_menu_actions_use_shared_three_mode_selector(self):
        source = SOURCE.read_text(encoding="utf-8")
        menu = source[source.index("def menu_e_adb_manager():"):
                      source.index("# ===== 其他二级菜单 =====")]
        self.assertIn("devices = choose_adb_devices()", menu)
        self.assertIn("run_adb_device_batch(devices", menu)
        self.assertIn("def run_adb_device_batch(devices, operation, label):", source)
        self.assertIn('if ac == "0":', menu)
        self.assertIn('if ec == "0":', menu)
        self.assertIn("请输入编号 (0-16)", menu)

    def test_batch_executor_is_bounded_and_keeps_device_results_isolated(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertIn("ThreadPoolExecutor(max_workers=min(8, len(targets)))", source)
        self.assertIn("results_by_device[device] = result", source)
        self.assertIn("for device in targets:", source)
        self.assertIn("def _adb_safe_serial_name(device):", source)


    def test_unique_artifact_names_do_not_collide_for_same_or_sanitized_serial(self):
        import uuid
        node = _function_node("_adb_unique_artifact_name")
        safe = _function_node("_adb_safe_serial_name")
        module = ast.Module(body=[safe, node], type_ignores=[])
        namespace = {"re": __import__("re"), "uuid": uuid}
        exec(compile(module, str(SOURCE), "exec"), namespace)
        build = namespace["_adb_unique_artifact_name"]
        first = build("192.168.1.2:5555", "screen", ".png")
        second = build("192.168.1.2:5555", "screen", ".png")
        sanitized_collision = build("usb/A", "screen", ".png")
        self.assertNotEqual(first, second)
        self.assertNotEqual(first, sanitized_collision)
        self.assertTrue(first.startswith("screen_192.168.1.2_5555_"))
        self.assertTrue(first.endswith(".png"))

    def test_keepalive_injection_runs_seven_commands_on_exact_serial_and_reports_each(self):
        import subprocess
        import threading
        import uuid
        build = _function_node("build_adb_one_click_injection_commands")
        inject = _function_node("adb_inject_keepalive_and_hidden_permissions")
        calls = []
        class FakeResult:
            def __init__(self, returncode, stdout):
                self.returncode, self.stdout = returncode, stdout
        def fake_run(command, **kwargs):
            calls.append(command)
            return FakeResult(0 if len(calls) != 4 else 1,
                              "ok" if len(calls) != 4 else "permission denied")
        namespace = {
            "PACKAGE_NAME": "com.example.devicefinder",
            "subprocess": type("Subprocess", (), {
                "run": staticmethod(fake_run), "PIPE": -1, "STDOUT": -2})(),
            "print_lock": threading.Lock(),
            "print": lambda *args, **kwargs: None,
            "I": type("Icons", (), {"ok":"+","warn":"!","ping":"?"})(),
        }
        module = ast.Module(body=[build, inject], type_ignores=[])
        exec(compile(module, str(SOURCE), "exec"), namespace)
        result = namespace["adb_inject_keepalive_and_hidden_permissions"]("usb-A")
        self.assertEqual(len(calls), 7)
        self.assertTrue(all(call[:3] == ["adb", "-s", "usb-A"] for call in calls))
        self.assertEqual(result["succeeded"], 6)
        self.assertEqual(result["failed"], 1)
        self.assertFalse(result["results"][3]["ok"])
        self.assertEqual(result["results"][3]["detail"], "permission denied")

    def test_media_and_full_log_artifacts_use_per_operation_unique_names(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertIn('"screen", ".png" if c == "6" else ".mp4"', source)
        self.assertIn('_adb_unique_artifact_name(device, "adb_pull", ".log")', source)
        self.assertIn('remote = "/sdcard/rescue2_{}".format(artifact)', source)

    def test_udp_target_picker_cancel_and_invalid_selection_are_safe(self):
        import threading
        import time
        node = _function_node("choose_targets_multi")
        calls = iter(["0", "1,x", "1,2", ""])
        namespace = {
            "_state_lock": threading.Lock(),
            "DISCOVERED_DEVICES": {
                "phone-A": {"ip": "192.168.1.10", "battery": 80, "last_seen": time.time()},
                "phone-B": {"ip": "192.168.1.11", "battery": 70, "last_seen": time.time()},
            },
            "time": time, "input": lambda prompt: next(calls),
            "is_valid_ip": lambda value: False, "scan_lan_devices": lambda: None,
            "I": type("Icons", (), {"ping":"*","warn":"!","err":"x"})(),
            "print": lambda *args, **kwargs: None,
        }
        module = ast.Module(body=[node], type_ignores=[])
        exec(compile(module, str(SOURCE), "exec"), namespace)
        choose = namespace["choose_targets_multi"]
        self.assertEqual(choose(), [])
        self.assertEqual(choose(), [])
        self.assertEqual(choose(), ["192.168.1.10", "192.168.1.11"])
        self.assertEqual(choose(), ["192.168.1.10", "192.168.1.11"])

    def test_all_menu_groups_have_consistent_back_and_invalid_input(self):
        source = SOURCE.read_text(encoding="utf-8")
        for name in ("menu_a_server_config", "menu_b_cloud_switch",
                     "menu_c_message_cleanup", "menu_d_diagnostic",
                     "menu_e_adb_manager", "menu_g_admin_identity"):
            start = source.index("def " + name + "(")
            next_def = source.find("\ndef ", start + 5)
            body = source[start: next_def if next_def >= 0 else len(source)]
            self.assertIn("无效菜单编号", body)
            self.assertIn('"0"', body)
        chooser = source[source.index("def choose_targets_multi("):source.index("# ===== HTTP 接收端")]
        self.assertIn("0返回", chooser)
        self.assertIn("未发现已知设备，按回车将使用 UDP 广播", chooser)
        main = source[source.index("def main():"):]
        self.assertIn("无效输入", main)
        self.assertIn("input_val == \"0\"", main)

    def test_apk_directory_selection_rejects_partial_invalid_indexes(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index("def install_any_apk(")
        end = source.index("\ndef adb_root_shell_console(", start)
        body = source[start:end]
        self.assertIn("any(not item.isdigit() for item in parts)", body)
        self.assertIn("any(index < 1 or index > len(targets) for index in indexes)", body)
        self.assertIn('if raw == "0": continue', body)

    def test_batch_executor_keeps_partial_success_and_device_isolation(self):
        import concurrent.futures
        import threading
        node = _function_node("run_adb_device_batch")
        namespace = {"concurrent": concurrent, "print_lock": threading.Lock(),
                     "I": type("Icons", (), {"warn":"!","ok":"+","err":"x"})()}
        module = ast.Module(body=[node], type_ignores=[])
        exec(compile(module, str(SOURCE), "exec"), namespace)
        def operation(device):
            if device == "usb-B": raise RuntimeError("offline")
            return {"ok": True, "detail": "installed"}
        result = namespace["run_adb_device_batch"](["usb-A","usb-B","usb-C"], operation, "fake install")
        self.assertEqual([item["device"] for item in result], ["usb-A","usb-B","usb-C"])
        self.assertEqual([item["ok"] for item in result], [True,False,True])
        self.assertIn("offline", result[1]["detail"])

    def test_device_selection_cancel_is_not_treated_as_invalid_index(self):
        parse = _load_pure_function("parse_adb_device_selection")
        for cancel in ("0","q","back","返回","取消"):
            self.assertEqual(parse(cancel, ["usb-A","usb-B"]), [])

    def test_interactive_selector_supports_single_multi_all_and_cancel(self):
        import builtins
        node = _function_node("choose_adb_devices")
        parser = _function_node("parse_adb_device_selection")
        namespace = {"get_adb_devices": lambda: ["usb-A","usb-B","usb-C"],
                     "parse_adb_device_selection": None,
                     "input": None, "print": lambda *args, **kwargs: None,
                     "I": type("Icons", (), {"err":"x","ping":"* "})()}
        module = ast.Module(body=[parser, node], type_ignores=[])
        exec(compile(module, str(SOURCE), "exec"), namespace)
        namespace["parse_adb_device_selection"] = namespace["parse_adb_device_selection"]
        for raw, expected in (("2",["usb-B"]), ("1,3",["usb-A","usb-C"]),
                              ("all",["usb-A","usb-B","usb-C"]), ("0",[])):
            namespace["input"] = lambda prompt, value=raw: value
            self.assertEqual(namespace["choose_adb_devices"](), expected)

    def test_e_menu_device_picker_zero_returns_to_menu_without_running_action(self):
        import builtins
        menu = _function_node("menu_e_adb_manager")
        chooser = _function_node("choose_adb_devices")
        parser = _function_node("parse_adb_device_selection")
        values = iter(["1", "0", "0"])
        namespace = {"get_adb_devices": lambda: ["usb-A","usb-B"],
                     "parse_adb_device_selection": None, "input": lambda prompt: next(values),
                     "print": lambda *args, **kwargs: None,
                     "I": type("Icons", (), {"err":"x","ping":"*","term":"$","warn":"!"})()}
        module = ast.Module(body=[parser, chooser, menu], type_ignores=[])
        exec(compile(module, str(SOURCE), "exec"), namespace)
        self.assertIsNone(namespace["menu_e_adb_manager"]())


    def test_devicefinder_install_result_does_not_hide_permission_or_launch_failures(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index("def adb_install_apk_on_device(")
        end = source.index("\ndef adb_install_apk_batch(", start)
        body = source[start:end]
        self.assertIn('"ok": operation_ok, "installed": True', body)
        self.assertIn('permission_result["failed"] == 0', body)
        self.assertIn('launch_ok is True if configure_devicefinder else True', body)
        self.assertIn('"Error:" not in launch_output', body)

    def test_media_capture_cleanup_runs_even_when_adb_command_raises(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index('            def capture(device):')
        end = source.index('            run_adb_device_batch(devices, capture,', start)
        body = source[start:end]
        self.assertIn('finally:', body)
        self.assertIn('["adb", "-s", device, "shell", "rm", "-f", remote]', body)
        self.assertIn('if not saved and os.path.exists(local):', body)
        self.assertIn('if not os.path.isfile(local) or os.path.getsize(local) == 0:', body)

    def test_full_log_partial_file_is_removed_when_local_write_fails(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index('            def pull_full_log(device):')
        end = source.index('            run_adb_device_batch(devices, pull_full_log,', start)
        body = source[start:end]
        self.assertIn('except Exception:', body)
        self.assertIn('os.remove(local)', body)
        self.assertIn('raise', body)


    def test_downloaded_apk_and_zip_extract_paths_are_temporary_and_guarded(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertIn('tempfile.mkstemp(prefix="rescue2_download_"', source)
        self.assertIn('os.remove(local_path)', source)
        self.assertIn('shutil.rmtree(extract_dir, ignore_errors=True)', source)
        self.assertIn('def _safe_extract_zip(archive, destination):', source)
        self.assertIn('os.path.commonpath((root, target)) == root', source)
        self.assertIn('_safe_extract_zip(archive, extract_dir)', source)

    def test_any_apk_online_download_uses_unique_temp_file_and_finally_cleanup(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index("def install_any_apk(")
        end = source.index("\ndef adb_root_shell_console(", start)
        body = source[start:end]
        self.assertIn('prefix="rescue2_apk_"', body)
        self.assertIn('finally:', body)
        self.assertIn('os.remove(save_path)', body)


    def test_http_listener_ready_event_includes_build_identity_status(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index('def start_log_receiver():')
        end = source.index('\ndef _resume_pending_v2_for_peer(', start)
        body = source[start:end]
        self.assertIn('build_identity_status=identity_fields.get(', body)
        self.assertIn('"build_identity_status", "unavailable"', body)


    def test_signature_conflict_does_not_disable_old_app_when_uninstall_fails(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index("def adb_install_apk_on_device(")
        end = source.index("\ndef adb_install_apk_batch(", start)
        body = source[start:end]
        self.assertIn("未禁用旧应用，也未继续安装", body)
        self.assertNotIn('"disable-user"', body)
        self.assertIn('"signature_conflict": True', body)

    def test_failed_media_pull_removes_partial_local_artifact(self):
        source = SOURCE.read_text(encoding="utf-8")
        start = source.index('            def capture(device):')
        end = source.index('            run_adb_device_batch(devices, capture,', start)
        body = source[start:end]
        self.assertIn("saved = False", body)
        self.assertIn("saved = True", body)
        self.assertIn("if not saved and os.path.exists(local):", body)

if __name__ == "__main__":
    unittest.main()
