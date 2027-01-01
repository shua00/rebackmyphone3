import unittest

from lan_p2p_core import (
    chat_fragment_rejection_reason,
    encode_packet,
    is_valid_message_id,
)


class U18MessageIdControlCharacterTests(unittest.TestCase):
    def _packet(self, packet_type, message_id):
        packet = {
            "v": 2,
            "type": packet_type,
            "sender_peer_id": "sender-peer",
            "sender_peer_type": "desktop",
            "service_id": "desktop-main",
            "target_peer_id": "target-peer",
            "message_id": message_id,
        }
        if packet_type == "chat.message":
            packet["body"] = "body"
        elif packet_type == "chat.ack":
            packet["status"] = "stored"
        elif packet_type == "chat.fragment":
            packet.update({
                "fragment_data": "AA",
                "sha256": "a" * 64,
                "fragment_index": 0,
                "fragment_count": 1,
                "total_bytes": 1,
            })
        elif packet_type == "chat.fragment.ack":
            packet.update({"fragment_index": 0, "status": "received"})
        return packet

    def test_all_message_packet_types_reject_c0_and_c1_controls(self):
        invalid_ids = tuple(
            "id" + chr(codepoint) + "tail"
            for codepoint in (*range(0x20), *range(0x7f, 0xa0))
        )
        packet_types = (
            "chat.message", "chat.ack", "chat.fragment", "chat.fragment.ack"
        )
        for packet_type in packet_types:
            for message_id in invalid_ids:
                with self.subTest(packet_type=packet_type, message_id=repr(message_id)):
                    self.assertFalse(is_valid_message_id(message_id))
                    with self.assertRaisesRegex(ValueError, "message_id"):
                        encode_packet(self._packet(packet_type, message_id),
                                      "r6-message-id-test-secret")

    def test_valid_unicode_message_id_remains_accepted(self):
        message_id = "message-你好-123"
        self.assertTrue(is_valid_message_id(message_id))
        raw = encode_packet(self._packet("chat.message", message_id),
                            "r6-message-id-test-secret")
        self.assertTrue(raw)

    def test_fragment_rejection_classifier_rejects_control_message_id(self):
        packet = self._packet("chat.fragment", "bad\x1bid")
        self.assertEqual("invalid_metadata", chat_fragment_rejection_reason(packet))


if __name__ == "__main__":
    unittest.main()
