"""Regression guard for the LAN P2P automation acceptance gate.

This test checks that the documented evidence layers remain connected to
executable CI entry points and that logical simulation is not mislabeled as
real-socket end-to-end coverage.
"""
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
WORKFLOW = ROOT / ".github" / "workflows" / "build.yml"
REGISTER = ROOT / "docs" / "engineering" / "LAN_MULTIPATH_UNIFIED_REPAIR_TASK_REGISTER.md"


class LanP2PAcceptanceGateTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.workflow = WORKFLOW.read_text(encoding="utf-8")
        cls.register = REGISTER.read_text(encoding="utf-8")

    def test_required_automation_jobs_are_present(self):
        required = (
            "detect-android-changes:",
            "validate-python:",
            "validate-windows-socket-binding:",
            "validate-windows-server2-lifecycle:",
            "validate-three-node-simulator:",
            "validate-rescue2-diagnostic-simulator:",
            "package-server2-armbian:",
            "build:",
        )
        for job in required:
            with self.subTest(job=job):
                self.assertIn(job, self.workflow)

    def test_python_full_suite_includes_real_socket_acceptance(self):
        self.assertIn("python3 -m unittest discover -s tests -v", self.workflow)
        self.assertTrue((ROOT / "tests" / "test_lan_p2p_real_socket_e2e.py").is_file())
        self.assertIn("test_lan_p2p_real_socket_e2e.py", self.register)

    def test_simulator_and_real_socket_evidence_are_distinguished(self):
        simulator = ROOT / "lan_p2p_three_node_simulator.py"
        self.assertTrue(simulator.is_file())
        simulator_text = simulator.read_text(encoding="utf-8").lower()
        self.assertIn("deterministic three-node lan p2p reference simulator", simulator_text)
        self.assertIn("scenario oracle", simulator_text)
        real_socket_text = (ROOT / "tests" / "test_lan_p2p_real_socket_e2e.py").read_text(
            encoding="utf-8"
        ).lower()
        self.assertIn("socket", real_socket_text)
        self.assertIn("subprocess", real_socket_text)
        self.assertIn("loopback", real_socket_text)
        self.assertIn("deterministic logical-time scenario model", self.register)
        self.assertIn("loopback", self.register.lower())

    def test_android_build_is_conditional_but_other_validation_jobs_are_not(self):
        self.assertIn("if: needs.detect-android-changes.outputs.build_apk == 'true'", self.workflow)
        for job in (
            "validate-python:",
            "validate-windows-socket-binding:",
            "validate-windows-server2-lifecycle:",
            "validate-three-node-simulator:",
            "validate-rescue2-diagnostic-simulator:",
        ):
            self.assertIn(job, self.workflow)
        self.assertIn("app/**", self.workflow)
        self.assertIn("tests/**", self.workflow)

    def test_documented_d5_gate_and_device_only_boundaries_exist(self):
        for phrase in (
            "D5 自动化准入门槛与真机最小矩阵",
            "需求—测试—CI—证据追溯矩阵",
            "真机最小矩阵",
            "自动化门槛失败时先修复测试分支，不得转交真机",
            "真实 Wi-Fi 广播",
            "OEM ConnectivityManager",
            "后台冻结",
        ):
            with self.subTest(phrase=phrase):
                self.assertIn(phrase, self.register)


if __name__ == "__main__":
    unittest.main()
