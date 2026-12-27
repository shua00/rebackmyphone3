"""TS 2026-12-27: shared Python/Android v2 chat protocol golden vectors."""
import json
from pathlib import Path
import unittest

from lan_p2p_core import decode_packet, encode_packet


class LanP2PProtocolCrossLanguageVectorTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        fixture_path = (Path(__file__).resolve().parents[1]
                        / "app" / "src" / "test" / "resources"
                        / "lan_p2p_chat_vectors.json")
        cls.fixture = json.loads(fixture_path.read_text(encoding="utf-8"))
        cls.secret = cls.fixture["secret"]

    def test_python_encoder_matches_shared_android_v2_vectors_and_decoder_accepts_them(self):
        self.assertEqual(6, len(self.fixture["vectors"]))
        for vector in self.fixture["vectors"]:
            with self.subTest(vector=vector["name"]):
                expected = bytes.fromhex(vector["wire_hex"])
                self.assertEqual(expected, encode_packet(vector["fields"], self.secret))
                decoded = decode_packet(expected, self.secret)
                self.assertEqual(2, decoded["v"])
                for key, value in vector["fields"].items():
                    self.assertEqual(value, decoded[key], vector["name"] + "." + key)

    def test_v2_only_decoder_rejects_authenticated_v1_chat_and_legacy_plain_text(self):
        v1 = bytes.fromhex(self.fixture["version1_chat_message_wire_hex"])
        with self.assertRaisesRegex(ValueError, "unsupported LAN P2P protocol version"):
            decode_packet(v1, self.secret)
        with self.assertRaises(ValueError):
            decode_packet(b"legacy plain chat text", self.secret)


if __name__ == "__main__":
    unittest.main()
