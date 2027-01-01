"""Rescue2 production-handler fault injection for long chat fragment delivery.

These tests call the real authenticated packet handler and real SQLite storage.
The UDP sender is represented by a deterministic socket double so ACK loss can be
injected without replacing the production receive/fragment/claim logic.
"""
import contextlib
import os
import sqlite3
import tempfile
import unittest
from unittest.mock import patch
from lan_p2p_core import DispatchedPacket
from lan_p2p_test_support import make_test_loopback_ingress


class Rescue2FragmentFaultInjectionTests(unittest.TestCase):
    def setUp(self):
        import rescue2
        self.module = rescue2
        self.temp = tempfile.TemporaryDirectory()
        self.db_path = os.path.join(self.temp.name, "rescue2.sqlite3")
        self.peer_id = "rescue2-fault-injection"
        self.sender_id = "android-fault-injection"
        self.secret = "rescue2-fragment-fault-injection-secret"
        self.ingress_path=make_test_loopback_ingress()
        self.events = []
        self.sent = []
        self.delivered = []
        self.drop_fragment_ack_once = {200}
        self.drop_final_ack_once = True

        class AckSocket:
            def __init__(inner):
                inner.owner = self

            def sendto(inner, raw, address):
                from lan_p2p_core import decode_packet
                packet = decode_packet(raw, self.secret)
                self.sent.append((packet, address))
                if packet.get("type") == "chat.fragment.ack":
                    index = packet.get("fragment_index")
                    if index in self.drop_fragment_ack_once:
                        self.drop_fragment_ack_once.remove(index)
                        return len(raw)  # Simulate a datagram lost after sendto succeeds.
                    self.delivered.append(packet)
                    return len(raw)
                if packet.get("type") == "chat.ack":
                    if self.drop_final_ack_once:
                        self.drop_final_ack_once = False
                        raise OSError("injected final ACK loss")
                    self.delivered.append(packet)
                    return len(raw)
                raise AssertionError("unexpected outgoing packet type: " + str(packet.get("type")))

        self.sock = AckSocket()
        self.patches = [
            patch.object(self.module, "PEER_NODE_ID", self.peer_id),
            patch.object(self.module, "RESCUE_SECRET", self.secret),
            patch.object(self.module, "_CHAT_DEDUP_DB", self.db_path),
            patch.object(self.module,"send_datagram_on_path",side_effect=lambda sock,raw,addr,path:sock.sendto(raw,addr)),
            patch.object(self.module, "_diag_event",
                         side_effect=lambda name, *args, **kwargs:
                         self.events.append((name, kwargs))),
        ]
        for item in self.patches:
            item.start()

    def tearDown(self):
        for item in reversed(self.patches):
            item.stop()
        self.temp.cleanup()

    def _dispatch(self, packet):
        self.module._handle_authenticated_v2_packet(
            DispatchedPacket(packet,self.ingress_path),self.sock,("127.0.0.1",8887))

    def test_378_fragment_out_of_order_missing_duplicate_and_ack_loss(self):
        from lan_p2p_core import (
            fragment_chat_message, load_incoming_chat_fragments,
            assemble_chat_fragments,
        )

        body = "x" * 113186
        message_id = "zte-378-fragment-fault-injection"
        fragments = fragment_chat_message(
            message_id, self.peer_id, body, created_at_ms=1766400000000)
        self.assertEqual(378, len(fragments))
        self.assertEqual(113186, sum(
            len(__import__("base64").b64decode(item["fragment_data"]))
            for item in fragments))

        def authenticated(item):
            packet = dict(item)
            packet.update({
                "sender_peer_id": self.sender_id,
                "sender_peer_type": "android",
                "service_id": "android-main",
            })
            return packet

        # Reverse delivery proves index order, not arrival order, controls reassembly.
        # Leave one fragment absent to verify partial sessions never emit final ACK.
        for index in range(377, -1, -1):
            if index == 17:
                continue
            self._dispatch(authenticated(fragments[index]))

        self.assertFalse(any(p.get("type") == "chat.ack" for p, _ in self.sent))
        partial = load_incoming_chat_fragments(
            self.db_path, "rescue2", self.sender_id, message_id)
        self.assertEqual(377, len(partial))

        # The first fragment ACK for index 200 was lost; retransmission is idempotent
        # and must produce another fragment ACK without creating another stored row.
        self._dispatch(authenticated(fragments[200]))
        self.assertTrue(any(
            p.get("type") == "chat.fragment.ack" and p.get("fragment_index") == 200
            for p in self.delivered))

        # Supplying the missing fragment completes the session. The first final ACK
        # is deliberately lost after the durable message claim.
        self._dispatch(authenticated(fragments[17]))
        self.assertFalse(any(p.get("type") == "chat.ack" for p in self.delivered))
        self.assertFalse(self.drop_final_ack_once)

        # A retry of the tail fragment sees a completed tombstone and re-sends only
        # the message-level ACK; the message row must remain unique.
        self._dispatch(authenticated(fragments[-1]))
        final_acks = [p for p in self.delivered if p.get("type") == "chat.ack"]
        self.assertEqual(1, len(final_acks))
        self.assertEqual(message_id, final_acks[0].get("message_id"))
        self.assertEqual("stored", final_acks[0].get("status"))

        cached = load_incoming_chat_fragments(
            self.db_path, "rescue2", self.sender_id, message_id)
        self.assertEqual(378, len(cached))
        self.assertEqual(body, assemble_chat_fragments(cached))

        with contextlib.closing(sqlite3.connect(self.db_path)) as conn:
            rows = conn.execute(
                "SELECT sender,message_key,content FROM received_chat_messages "
                "WHERE receiver_scope='rescue2' AND sender=? AND message_key=?",
                (self.sender_id, message_id)).fetchall()
        self.assertEqual([(self.sender_id, message_id, body)], rows)

        store_results = [fields.get("result") for name, fields in self.events
                         if name == "chat_fragment_store_result"]
        self.assertIn("duplicate", store_results)
        self.assertIn("completed", store_results)
        self.assertIn("delivered", store_results)
        delivered_events = [fields for name, fields in self.events
                            if name == "chat_fragment_store_result"
                            and fields.get("result") == "delivered"]
        self.assertEqual(1, len(delivered_events))
        self.assertTrue(any(
            name == "chat_final_ack_sent"
            and fields.get("reason_code") == "durable_inbox_completion_probe"
            for name, fields in self.events))
        persisted = [fields.get("result") for name, fields in self.events
                     if name == "chat_message_persisted"]
        # The durable-Inbox completion probe returns before claiming or inserting again.
        self.assertEqual(["inserted"], persisted)
        self.assertEqual(1, len([
            1 for name, _ in self.events if name == "chat_final_ack_send_failed"]))
        self.assertEqual(1, len([
            1 for name, _ in self.events if name == "chat_final_ack_sent"]))

    def test_899_byte_datagram_size_is_valid_but_bad_authentication_is_rejected(self):
        from lan_p2p_core import encode_packet, decode_packet

        packet = {
            "type": "chat.message",
            "sender_peer_id": "android-a",
            "target_peer_id": "android-b",
            "message_id": "exact-899-byte-probe",
            "body": "",
        }
        raw = None
        for size in range(0, 1200):
            packet["body"] = "x" * size
            candidate = encode_packet(packet, self.secret)
            if len(candidate) == 899:
                raw = candidate
                break
            if len(candidate) > 899:
                break
        self.assertIsNotNone(raw, "could not construct a valid 899-byte authenticated envelope")
        self.assertEqual(899, len(raw))
        self.assertEqual("chat.message", decode_packet(raw, self.secret)["type"])

        tampered = bytearray(raw)
        marker = b'"auth":"'
        auth_start = tampered.index(marker) + len(marker)
        tampered[auth_start] = ord("0") if tampered[auth_start] != ord("0") else ord("1")
        self.assertEqual(899, len(tampered))
        with self.assertRaisesRegex(ValueError, "invalid packet authentication") as auth_error:
            decode_packet(bytes(tampered), self.secret)
        self.assertEqual("authentication_failed",
                         self.module._packet_rejection_reason(auth_error.exception))

        with self.assertRaisesRegex(ValueError, "invalid LAN P2P JSON") as json_error:
            decode_packet(b"!" * 899, self.secret)
        self.assertEqual("invalid_json",
                         self.module._packet_rejection_reason(json_error.exception))


if __name__ == "__main__":
    unittest.main()
