import unittest

import lan_p2p_core as core


class U18MessageIdControlTests(unittest.TestCase):
    SECRET = "u18-message-id-control-secret"

    def test_python_chat_message_codec_accepts_c0_and_c1_message_id_controls(self):
        message_id = "u18-" + chr(1) + chr(31) + chr(127) + chr(0x85) + "-end"
        packet = {
            "type": "chat.message",
            "sender_peer_id": "android-u18",
            "sender_peer_type": "android",
            "service_id": "devicefinder",
            "target_peer_id": "desktop-u18",
            "message_id": message_id,
            "created_at_ms": 123456,
            "body": "message id control audit",
        }
        encoded = core.encode_packet(packet, self.SECRET)
        decoded = core.decode_packet(encoded, self.SECRET)
        self.assertEqual(message_id, decoded["message_id"])

    def test_peer_identity_rejects_the_same_control_characters(self):
        self.assertFalse(core.is_valid_peer_id("peer-" + chr(1)))
        self.assertFalse(core.is_valid_peer_id("peer-" + chr(0x85)))


if __name__ == "__main__":
    unittest.main()
