import copy
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from tools.e4_avd_role_plan import RolePlanError, resolve_role_plan


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_PLAN = ROOT / "tools" / "e4_avd_roles.json"


class E4AvdRolePlanTests(unittest.TestCase):
    def setUp(self):
        self.plan = json.loads(DEFAULT_PLAN.read_text(encoding="utf-8"))

    def test_default_full_plan_preserves_existing_two_guest_assignment(self):
        result = resolve_role_plan(self.plan, "full")
        self.assertEqual(result["roles"]["sender"]["avd_name"], "e4_gate1_sender")
        self.assertEqual(result["roles"]["sender"]["adb_serial"], "emulator-5554")
        self.assertEqual(result["roles"]["receiver"]["avd_name"], "e4_gate1_receiver")
        self.assertEqual(result["roles"]["receiver"]["adb_serial"], "emulator-5556")
        self.assertNotIn("observer", result["roles"])

    def test_three_role_plan_is_resolved_by_role_not_input_order(self):
        plan = copy.deepcopy(self.plan)
        plan["roles"] = {
            "observer": {"avd_name": "e4_gate1_observer", "console_port": 5558},
            "receiver": plan["roles"]["receiver"],
            "sender": plan["roles"]["sender"],
        }
        result = resolve_role_plan(plan, "three_role_lifecycle")
        self.assertEqual(list(result["roles"]), ["observer", "receiver", "sender"])
        self.assertEqual(result["roles"]["observer"]["adb_serial"], "emulator-5558")

    def test_duplicate_console_port_is_rejected(self):
        plan = copy.deepcopy(self.plan)
        plan["roles"]["receiver"]["console_port"] = 5554
        with self.assertRaisesRegex(RolePlanError, "duplicate emulator port"):
            resolve_role_plan(plan, "full")

    def test_duplicate_avd_name_is_rejected(self):
        plan = copy.deepcopy(self.plan)
        plan["roles"]["receiver"]["avd_name"] = plan["roles"]["sender"]["avd_name"]
        with self.assertRaisesRegex(RolePlanError, "duplicate AVD name"):
            resolve_role_plan(plan, "full")

    def test_missing_observer_is_rejected_before_launch(self):
        with self.assertRaisesRegex(RolePlanError, "missing roles"):
            resolve_role_plan(self.plan, "three_role_lifecycle")

    def test_three_peer_discovery_profile_requires_three_roles_and_capabilities(self):
        plan = copy.deepcopy(self.plan)
        plan["roles"]["observer"] = {
            "avd_name": "e4_gate1_observer",
            "console_port": 5558,
        }
        plan["capabilities"].extend([
            "authenticated_peer_discovery", "peer_route_binding_validation",
        ])
        result = resolve_role_plan(plan, "three_peer_discovery")
        self.assertEqual(set(result["roles"]), {"sender", "receiver", "observer"})
        plan["capabilities"].remove("peer_route_binding_validation")
        with self.assertRaisesRegex(RolePlanError, "missing capabilities"):
            resolve_role_plan(plan, "three_peer_discovery")

    def test_three_peer_protocol_profile_is_not_exposed_before_stage_d(self):
        plan = copy.deepcopy(self.plan)
        plan["roles"]["observer"] = {
            "avd_name": "e4_gate1_observer",
            "console_port": 5558,
        }
        with self.assertRaisesRegex(RolePlanError, "unknown scenario"):
            resolve_role_plan(plan, "three_peer_isolation")

    def test_invalid_console_ports_are_rejected(self):
        for port in (5553, 5555, 5684, True, "5558"):
            with self.subTest(port=port):
                plan = copy.deepcopy(self.plan)
                plan["roles"]["sender"]["console_port"] = port
                with self.assertRaises(RolePlanError):
                    resolve_role_plan(plan, "full")

    def test_missing_capability_is_rejected(self):
        plan = copy.deepcopy(self.plan)
        plan["capabilities"].remove("gate2_file_transfer")
        with self.assertRaisesRegex(RolePlanError, "missing capabilities"):
            resolve_role_plan(plan, "full")

    def test_duplicate_capability_is_rejected(self):
        plan = copy.deepcopy(self.plan)
        plan["capabilities"].append("gate2_file_transfer")
        with self.assertRaisesRegex(RolePlanError, "must not contain duplicates"):
            resolve_role_plan(plan, "full")

    def test_unknown_role_is_rejected(self):
        plan = copy.deepcopy(self.plan)
        plan["roles"]["relay"] = {"avd_name": "relay", "console_port": 5558}
        with self.assertRaisesRegex(RolePlanError, "unknown role IDs"):
            resolve_role_plan(plan, "full")

    def test_cli_emits_role_scoped_serials(self):
        completed = subprocess.run(
            [
                sys.executable,
                str(ROOT / "tools" / "e4_avd_role_plan.py"),
                "--plan", str(DEFAULT_PLAN),
                "--scenario", "full",
                "--format", "github-env",
            ],
            check=True,
            capture_output=True,
            text=True,
        )
        self.assertIn("E4_SENDER_SERIAL=emulator-5554", completed.stdout)
        self.assertIn("E4_RECEIVER_SERIAL=emulator-5556", completed.stdout)
        self.assertNotIn("OBSERVER", completed.stdout)


if __name__ == "__main__":
    unittest.main()
