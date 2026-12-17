"""U-01 cross-runtime assertions against the Android Robolectric output."""
import os
from pathlib import Path
import unittest

from lan_p2p_core import decode_packet, encode_packet


SECRET = "u01-fixed-secret"


def packet(body):
    return {
        "type": "chat.message",
        "sender_peer_id": "android-a",
        "sender_peer_type": "android",
        "service_id": "devicefinder",
        "target_peer_id": "pc-b",
        "message_id": "u01-message",
        "created_at_ms": 123456,
        "body": body,
    }


class U01PythonAcceptsAndroidOutput(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        output = os.environ.get("U01_OUTPUT_DIR")
        if not output:
            raise RuntimeError("U01_OUTPUT_DIR must be set by the audit workflow")
        cls.output_dir = Path(output)

    def read_android(self, name):
        path = self.output_dir / (name + ".json")
        self.assertTrue(path.is_file(), "Android test did not produce " + str(path))
        return path.read_bytes()

    def test_clean_android_packet_is_accepted_and_matches_python(self):
        android = self.read_android("clean")
        python = encode_packet(packet("plain text"), SECRET)
        self.assertEqual(python, android)
        self.assertEqual("plain text", decode_packet(android, SECRET)["body"])

    def test_android_slash_packet_is_rejected_by_python_hmac(self):
        android = self.read_android("slash")
        python = encode_packet(packet("open https://example.com/a/b"), SECRET)
        self.assertNotEqual(python, android)
        with self.assertRaisesRegex(ValueError, "authentication"):
            decode_packet(android, SECRET)

    def test_android_nonbmp_key_packet_is_rejected_by_python_hmac(self):
        fields = packet("plain text")
        fields["\uE000"] = "bmp"
        fields["\U00010000"] = "supplementary"
        android = self.read_android("nonbmp")
        python = encode_packet(fields, SECRET)
        self.assertNotEqual(python, android)
        with self.assertRaisesRegex(ValueError, "authentication"):
            decode_packet(android, SECRET)


if __name__ == "__main__":
    unittest.main()
