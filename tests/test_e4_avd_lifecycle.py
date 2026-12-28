import subprocess
import sys
import unittest

from tools.e4_avd_lifecycle import LifecycleError, validate_guest_observations


ROOT = __import__("pathlib").Path(__file__).resolve().parents[1]


class E4AvdLifecycleTests(unittest.TestCase):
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

    def test_cli_help_works_when_run_as_script(self):
        completed = subprocess.run(
            [sys.executable, str(ROOT / "tools" / "e4_avd_lifecycle.py"), "--help"],
            capture_output=True, text=True, check=True,
        )
        self.assertIn("--scenario", completed.stdout)


if __name__ == "__main__":
    unittest.main()
