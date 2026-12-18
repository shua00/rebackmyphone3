import hashlib
import hmac
import os
from pathlib import Path
import unittest

from lan_p2p_core import (
    _canonical_envelope_bytes,
    _envelope_key,
    decode_packet,
    encode_packet,
)

SECRET = "u30-fixed-secret"
TYPES = ("peer.hello", "peer.ack", "chat.message", "chat.ack",
         "chat.fragment", "chat.fragment.ack")
INVALID = (
    "invalid-peer-hello-challenge", "invalid-peer-ack-nonce",
    "invalid-chat-ack-status", "invalid-chat-fragment-bounds",
    "invalid-fragment-ack-status", "invalid-created-at-float",
    "tampered-extension",
)
FRAGMENT_SHA = "ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb"


def _common(packet_type):
    return {
        "type": packet_type,
        "sender_peer_id": "android-a",
        "sender_peer_type": "android",
        "service_id": "devicefinder",
        "target_peer_id": "pc-b",
        "network_scope": "lan",
        "display_name": "Node A",
        "x_audit": {"arr": ["x", True], "k": "v", "n": 1},
    }


def _packet_matrix():
    hello = _common("peer.hello")
    hello.update(nonce="u30-nonce", challenge_only=True, listen_port=8888,
                 capabilities=["chat.v2", "fragment.v1"])
    ack = _common("peer.ack")
    ack.update(reply_nonce="u30-nonce", listen_port=8888)
    message = _common("chat.message")
    message.update(message_id="u30-message", body="plain text", created_at_ms=123456)
    stored = _common("chat.ack")
    stored.update(message_id="u30-message", status="stored")
    fragment = _common("chat.fragment")
    fragment.update(message_id="u30-message", fragment_data="YQ==",
                    sha256=FRAGMENT_SHA, fragment_index=0, fragment_count=1,
                    total_bytes=1, created_at_ms=123456)
    fragment_ack = _common("chat.fragment.ack")
    fragment_ack.update(message_id="u30-message", fragment_index=0, status="received")
    return {
        "peer.hello": hello,
        "peer.ack": ack,
        "chat.message": message,
        "chat.ack": stored,
        "chat.fragment": fragment,
        "chat.fragment.ack": fragment_ack,
    }


def _sign_invalid(fields):
    packet = dict(fields)
    packet["v"] = 2
    packet["auth"] = hmac.new(
        _envelope_key(SECRET), _canonical_envelope_bytes(packet), hashlib.sha256
    ).hexdigest()
    return _canonical_envelope_bytes(packet)


def _invalid_fixtures():
    base = _packet_matrix()
    hello = _common("peer.hello")
    hello.update(nonce="u30-nonce", challenge_only="yes")
    ack = _common("peer.ack")
    ack.update(reply_nonce=7)
    bad_chat_ack = _common("chat.ack")
    bad_chat_ack.update(message_id="u30-message", status="received")
    bad_fragment = _common("chat.fragment")
    bad_fragment.update(message_id="u30-message", fragment_data="YQ==",
                        sha256=FRAGMENT_SHA, fragment_index=1, fragment_count=1,
                        total_bytes=1, created_at_ms=123456)
    bad_fragment_ack = _common("chat.fragment.ack")
    bad_fragment_ack.update(message_id="u30-message", fragment_index=0, status="stored")
    bad_float = _common("chat.message")
    bad_float.update(message_id="u30-message", body="plain text", created_at_ms=123456.5)

    tampered_extension = encode_packet(base["chat.message"], SECRET).replace(
        b'"k":"v"', b'"k":"changed"', 1
    )
    return {
        "invalid-peer-hello-challenge": _sign_invalid(hello),
        "invalid-peer-ack-nonce": _sign_invalid(ack),
        "invalid-chat-ack-status": _sign_invalid(bad_chat_ack),
        "invalid-chat-fragment-bounds": _sign_invalid(bad_fragment),
        "invalid-fragment-ack-status": _sign_invalid(bad_fragment_ack),
        "invalid-created-at-float": _sign_invalid(bad_float),
        "tampered-extension": tampered_extension,
    }


def _prepare_fixtures():
    directory = os.environ.get("U30_FIXTURE_DIR")
    if not directory:
        return
    root = Path(directory)
    root.mkdir(parents=True, exist_ok=True)
    for packet_type, fields in _packet_matrix().items():
        name = packet_type.replace(".", "-")
        (root / (name + ".json")).write_bytes(encode_packet(fields, SECRET))
    for name, raw in _invalid_fixtures().items():
        (root / (name + ".json")).write_bytes(raw)


_prepare_fixtures()


class U30LanP2pCodecCrossLanguageAuditTests(unittest.TestCase):
    def test_python_all_six_packet_types_and_invalid_matrix(self):
        for packet_type, fields in _packet_matrix().items():
            with self.subTest(packet_type=packet_type):
                raw = encode_packet(fields, SECRET)
                decoded = decode_packet(raw, SECRET)
                self.assertEqual(packet_type, decoded["type"])
                self.assertEqual("v", decoded["x_audit"]["k"])
        for name, raw in _invalid_fixtures().items():
            with self.subTest(name=name):
                with self.assertRaises(ValueError) as caught:
                    decode_packet(raw, SECRET)
                if name == "tampered-extension":
                    self.assertIn("authentication", str(caught.exception))

    def test_android_output_matches_python_bytes_and_decodes(self):
        output = os.environ.get("U30_ANDROID_OUTPUT_DIR")
        if not output:
            self.skipTest("Android output is not available in the preparation pass")
        root = Path(output)
        for packet_type, fields in _packet_matrix().items():
            with self.subTest(packet_type=packet_type):
                name = packet_type.replace(".", "-")
                android_raw = (root / (name + ".json")).read_bytes()
                python_raw = encode_packet(fields, SECRET)
                self.assertEqual(python_raw, android_raw)
                self.assertEqual(packet_type, decode_packet(android_raw, SECRET)["type"])


if __name__ == "__main__":
    unittest.main()
