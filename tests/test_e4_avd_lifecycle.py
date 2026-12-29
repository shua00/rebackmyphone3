import subprocess
import sys
import unittest
from unittest.mock import patch
from pathlib import Path

from tools.e4_avd_lifecycle import (
    AvdLifecycle,
    LifecycleError,
    validate_guest_observations,
    validate_instrumentation_result,
)


ROOT = __import__("pathlib").Path(__file__).resolve().parents[1]


class E4AvdLifecycleTests(unittest.TestCase):
    def test_adb_diagnostics_replace_non_utf8_output_instead_of_aborting(self):
        lifecycle = AvdLifecycle(
            plan={}, runner_temp=Path("."), android_home=Path("."),
            avd_home=Path("."),
        )
        completed = subprocess.CompletedProcess(
            args=["adb"], returncode=0, stdout="diagnostic\ufffdtext"
        )
        with patch("tools.e4_avd_lifecycle.subprocess.run", return_value=completed) as run:
            result = lifecycle._run(["adb", "logcat"], timeout=5, check=False)
        self.assertIn("\ufffd", result.stdout)
        self.assertEqual("replace", run.call_args.kwargs["errors"])

    def test_three_independent_guest_observations_are_accepted(self):
        validate_guest_observations({
            "sender": {"android_id": "a1", "wlan0_ipv4": "10.0.2.16"},
            "receiver": {"android_id": "b2", "wlan0_ipv4": "10.0.2.17"},
            "observer": {"android_id": "c3", "wlan0_ipv4": "10.0.2.18"},
        })

    def test_duplicate_android_identity_is_rejected(self):
        with self.assertRaisesRegex(LifecycleError, "duplicate Android ID"):
            validate_guest_observations({
                "sender": {"android_id": "same", "wlan0_ipv4": "10.0.2.16"},
                "observer": {"android_id": "same", "wlan0_ipv4": "10.0.2.18"},
            })

    def test_duplicate_guest_address_is_rejected(self):
        with self.assertRaisesRegex(LifecycleError, "duplicate wlan0 IPv4"):
            validate_guest_observations({
                "sender": {"android_id": "a1", "wlan0_ipv4": "10.0.2.16"},
                "receiver": {"android_id": "b2", "wlan0_ipv4": "10.0.2.16"},
            })

    def test_missing_network_identity_is_rejected(self):
        with self.assertRaisesRegex(LifecycleError, "did not expose wlan0 IPv4"):
            validate_guest_observations({
                "observer": {"android_id": "c3", "wlan0_ipv4": ""},
            })

    def test_role_instrumentation_requires_matching_wifi_bound_identity(self):
        output = (
            "E4_ROLE_READY role=observer peer=e4_sender pid=1234 "
            "android_id=abc123 network=101 interface=wlan0 local=10.0.2.18\n"
            "OK (1 test)"
        )
        result = validate_instrumentation_result(
            "observer", output, "10.0.2.18"
        )
        self.assertEqual("e4_sender", result["peer"])
        self.assertEqual("wlan0", result["interface"])

    def test_role_instrumentation_rejects_wrong_interface(self):
        output = (
            "E4_ROLE_READY role=sender peer=e4_receiver pid=1234 "
            "android_id=abc123 network=101 interface=eth0 local=10.0.2.18\n"
            "OK (1 test)"
        )
        with self.assertRaisesRegex(LifecycleError, "unexpected interface"):
            validate_instrumentation_result("sender", output, "10.0.2.18")

    def test_cli_help_works_when_run_as_script(self):
        completed = subprocess.run(
            [sys.executable, str(ROOT / "tools" / "e4_avd_lifecycle.py"), "--help"],
            capture_output=True, text=True, check=True,
        )
        self.assertIn("--scenario", completed.stdout)


if __name__ == "__main__":
    unittest.main()
