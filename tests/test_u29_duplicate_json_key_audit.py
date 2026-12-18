import json
import os
from pathlib import Path
import unittest

from lan_p2p_core import decode_packet, encode_packet

SECRET = "u29-fixed-secret"
ACCEPTED = ("duplicate-type", "escaped-duplicate-type", "duplicate-body", "duplicate-auth")
REJECTED = ("tampered-body", "tampered-auth")


def _base_fields():
    return {
        "type": "chat.message",
        "sender_peer_id": "android-a",
        "sender_peer_type": "android",
        "service_id": "devicefinder",
        "target_peer_id": "pc-b",
        "message_id": "u29-message",
        "created_at_ms": 123456,
        "body": "payload",
    }


def _replace_once(source, before, after):
    if before not in source:
        raise AssertionError("expected canonical JSON field missing: " + before)
    return source.replace(before, after, 1)


def _python_fixtures():
    base = encode_packet(_base_fields(), SECRET).decode("utf-8")
    auth_key = '"auth":"'
    auth_start = base.index(auth_key) + len(auth_key)
    auth_end = base.index('"', auth_start)
    auth = base[auth_start:auth_end]
    zero_auth = "0" * 64
    return {
        "duplicate-type": _replace_once(base, '"type":"chat.message"',
                                        '"type":"peer.hello","type":"chat.message"'),
        "escaped-duplicate-type": _replace_once(
            base, '"type":"chat.message"',
            '"type":"peer.hello","t\\u0079pe":"chat.message"'),
        "duplicate-body": _replace_once(base, '"body":"payload"',
                                        '"body":"attacker","body":"payload"'),
        "duplicate-auth": _replace_once(base, auth_key + auth + '"',
                                        auth_key + zero_auth + '",' + auth_key + auth + '"'),
        "tampered-body": _replace_once(base, '"body":"payload"',
                                       '"body":"payload","body":"tampered"'),
        "tampered-auth": _replace_once(base, auth_key + auth + '"',
                                       auth_key + auth + '",' + auth_key + zero_auth + '"'),
    }


def _write_python_fixtures():
    directory = os.environ.get("U29_FIXTURE_DIR")
    if not directory:
        return
    root = Path(directory)
    root.mkdir(parents=True, exist_ok=True)
    for name, raw in _python_fixtures().items():
        (root / (name + ".json")).write_bytes(raw.encode("utf-8"))


_write_python_fixtures()


class U29DuplicateJsonKeyAuditTests(unittest.TestCase):
    def test_python_parser_uses_last_duplicate_key_and_hmacs_effective_object(self):
        fixtures = _python_fixtures()
        for name in ACCEPTED:
            with self.subTest(name=name):
                packet = decode_packet(fixtures[name].encode("utf-8"), SECRET)
                self.assertEqual("chat.message", packet["type"])
                self.assertEqual("payload", packet["body"])
        for name in REJECTED:
            with self.subTest(name=name):
                with self.assertRaisesRegex(ValueError, "authentication"):
                    decode_packet(fixtures[name].encode("utf-8"), SECRET)

    def test_android_generated_duplicate_key_packets_match_python_parser(self):
        directory = os.environ.get("U29_ANDROID_OUTPUT_DIR")
        if not directory:
            self.skipTest("Android fixture output is not available in the preparation pass")
        root = Path(directory)
        for name in ACCEPTED:
            with self.subTest(name=name):
                packet = decode_packet((root / (name + ".json")).read_bytes(), SECRET)
                self.assertEqual("chat.message", packet["type"])
                self.assertEqual("payload", packet["body"])
        for name in REJECTED:
            with self.subTest(name=name):
                with self.assertRaisesRegex(ValueError, "authentication"):
                    decode_packet((root / (name + ".json")).read_bytes(), SECRET)


if __name__ == "__main__":
    unittest.main()
