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

SECRET = "u31-fixed-secret"
FRAGMENT_SHA = "ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb"
VALID = (
    "controls-all-metadata", "controls-fragment-message-id",
    "long-message-id-chat", "long-message-id-chat-ack",
    "long-message-id-fragment-ack", "fragment-message-id-128",
    "long-display-name", "long-service-id",
    "long-sender-peer-type", "long-network-scope",
)
INVALID = (
    "invalid-peer-id-control", "invalid-target-peer-id-control",
    "invalid-peer-id-129", "fragment-message-id-129",
)


def _common(packet_type="chat.message"):
    return {
        "type": packet_type,
        "sender_peer_id": "android-a",
        "sender_peer_type": "android",
        "service_id": "android-a",
        "target_peer_id": "pc-b",
        "message_id": "u31-message",
        "body": "ok",
    }


def _fragment(message_id):
    fields = _common("chat.fragment")
    fields.update(fragment_data="YQ==", sha256=FRAGMENT_SHA,
                  fragment_index=0, fragment_count=1, total_bytes=1,
                  message_id=message_id)
    return fields


def _valid_fixtures():
    controls = _common()
    controls.update({
        "sender_peer_type": "android\u0001\u001f\u007f\u0085",
        "service_id": "svc\u0001\u001f\u007f\u0085",
        "network_scope": "lan\u0001\u001f\u007f\u0085",
        "display_name": "name\u0001\u001f\u007f\u0085",
        "message_id": "id\u0001\u001f\u007f\u0085",
    })
    fragment_controls = _fragment("id\u0001\u001f\u007f\u0085")
    chat_ack = _common("chat.ack")
    chat_ack.update(message_id="m" * 129, status="stored")
    fragment_ack = _common("chat.fragment.ack")
    fragment_ack.update(message_id="m" * 129, fragment_index=0, status="received")
    exact_fragment = _fragment("m" * 128)

    long_display = _common()
    long_display["display_name"] = "D" * 512
    long_service = _common()
    long_service["service_id"] = "S" * 512
    long_type = _common()
    long_type["sender_peer_type"] = "T" * 512
    long_scope = _common()
    long_scope["network_scope"] = "N" * 512

    long_chat = _common()
    long_chat["message_id"] = "m" * 129

    return {
        "controls-all-metadata": controls,
        "controls-fragment-message-id": fragment_controls,
        "long-message-id-chat": long_chat,
        "long-message-id-chat-ack": chat_ack,
        "long-message-id-fragment-ack": fragment_ack,
        "fragment-message-id-128": exact_fragment,
        "long-display-name": long_display,
        "long-service-id": long_service,
        "long-sender-peer-type": long_type,
        "long-network-scope": long_scope,
    }


def _sign_invalid(fields):
    packet = dict(fields)
    packet["v"] = 2
    packet["auth"] = hmac.new(
        _envelope_key(SECRET), _canonical_envelope_bytes(packet), hashlib.sha256
    ).hexdigest()
    return _canonical_envelope_bytes(packet)


def _invalid_fixtures():
    bad_sender = _common()
    bad_sender["sender_peer_id"] = "android\u0001"
    bad_target = _common()
    bad_target["target_peer_id"] = "pc\u0085"
    long_peer = _common()
    long_peer["sender_peer_id"] = "p" * 129
    long_fragment = _fragment("m" * 129)
    return {
        "invalid-peer-id-control": _sign_invalid(bad_sender),
        "invalid-target-peer-id-control": _sign_invalid(bad_target),
        "invalid-peer-id-129": _sign_invalid(long_peer),
        "fragment-message-id-129": _sign_invalid(long_fragment),
    }


def _prepare_fixtures():
    directory = os.environ.get("U31_FIXTURE_DIR")
    if not directory:
        return
    root = Path(directory)
    root.mkdir(parents=True, exist_ok=True)
    for name, fields in _valid_fixtures().items():
        (root / (name + ".json")).write_bytes(encode_packet(fields, SECRET))
    for name, raw in _invalid_fixtures().items():
        (root / (name + ".json")).write_bytes(raw)


_prepare_fixtures()


class U31OptionalFieldConstraintAuditTests(unittest.TestCase):
    def test_python_accepts_controls_and_per_type_message_id_lengths(self):
        fixtures = _valid_fixtures()
        for name, fields in fixtures.items():
            with self.subTest(name=name):
                packet = decode_packet(encode_packet(fields, SECRET), SECRET)
                for key, value in fields.items():
                    self.assertEqual(value, packet[key], key)
        self.assertEqual(129, len(decode_packet(
            encode_packet(fixtures["long-message-id-chat"], SECRET), SECRET
        )["message_id"]))
        self.assertEqual(128, len(decode_packet(
            encode_packet(fixtures["fragment-message-id-128"], SECRET), SECRET
        )["message_id"]))

    def test_python_rejects_peer_id_controls_and_fragment_id_over_128_bytes(self):
        for name, raw in _invalid_fixtures().items():
            with self.subTest(name=name):
                with self.assertRaises(ValueError):
                    decode_packet(raw, SECRET)

    def test_android_reencoded_optional_fields_are_accepted_by_python(self):
        directory = os.environ.get("U31_ANDROID_OUTPUT_DIR")
        if not directory:
            self.skipTest("Android output is not available in the preparation pass")
        root = Path(directory)
        for name, fields in _valid_fixtures().items():
            with self.subTest(name=name):
                packet = decode_packet((root / (name + ".json")).read_bytes(), SECRET)
                self.assertEqual(fields["type"], packet["type"])
                if name == "controls-all-metadata":
                    self.assertEqual(fields["message_id"], packet["message_id"])
                    self.assertEqual(fields["display_name"], packet["display_name"])


if __name__ == "__main__":
    unittest.main()
