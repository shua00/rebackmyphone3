"""Real UDP-socket integration for Rescue2's authenticated fragment handler."""
import os
import socket
import sqlite3
from contextlib import closing
import tempfile
import threading
import unittest
from unittest.mock import patch
from lan_p2p_core import DispatchedPacket
from lan_p2p_test_support import make_test_loopback_ingress


class Rescue2RealUdpFragmentTests(unittest.TestCase):
    def test_378_fragments_over_real_udp_with_retransmission_and_final_ack_loss(self):
        import rescue2
        from lan_p2p_core import (
            assemble_chat_fragments, decode_packet, encode_packet,
            fragment_chat_message, load_incoming_chat_fragments,
        )

        ingress_path=make_test_loopback_ingress()
        receiver_id = "rescue2-real-udp"
        sender_id = "android-real-udp"
        secret = "real-udp-fragment-test-secret"
        message_id = "zte-real-udp-378"
        body = "Z" * 113186
        fragments = fragment_chat_message(
            message_id, receiver_id, body, created_at_ms=1766400000000)
        self.assertEqual(378, len(fragments))

        with tempfile.TemporaryDirectory() as tmp:
            db_path = os.path.join(tmp, "rescue2.sqlite3")
            receiver = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            receiver.bind(("127.0.0.1", 0))
            sender.bind(("127.0.0.1", 8887))
            receiver.settimeout(2.0)
            sender.settimeout(2.0)
            receiver_addr = receiver.getsockname()
            stop = threading.Event()
            errors = []
            events = []

            patches = [
                patch.object(rescue2, "PEER_NODE_ID", receiver_id),
                patch.object(rescue2, "RESCUE_SECRET", secret),
                patch.object(rescue2, "_CHAT_DEDUP_DB", db_path),
                patch.object(rescue2, "_diag_event",
                             side_effect=lambda name, *args, **kwargs:
                             events.append((name, kwargs))),
            ]
            for item in patches:
                item.start()

            def receive_loop():
                while not stop.is_set():
                    try:
                        raw, addr = receiver.recvfrom(4096)
                    except socket.timeout:
                        continue
                    except OSError:
                        return
                    try:
                        envelope = decode_packet(raw, secret)
                        rescue2._handle_authenticated_v2_packet(DispatchedPacket(envelope,ingress_path),receiver,addr)
                    except Exception as exc:
                        errors.append(exc)
                        return

            worker = threading.Thread(target=receive_loop, daemon=True)
            worker.start()

            def send_fragment(index):
                packet = dict(fragments[index])
                packet.update({
                    "sender_peer_id": sender_id,
                    "sender_peer_type": "android",
                    "service_id": "android-main",
                })
                sender.sendto(encode_packet(packet, secret), receiver_addr)

            def receive_type(expected_type):
                while True:
                    raw, addr = sender.recvfrom(4096)
                    self.assertEqual(receiver_addr, addr)
                    packet = decode_packet(raw, secret)
                    if packet.get("type") == expected_type:
                        return packet

            try:
                # Reverse-order delivery over actual loopback UDP sockets.
                for index in range(377, -1, -1):
                    if index == 17:
                        continue
                    send_fragment(index)
                    ack = receive_type("chat.fragment.ack")
                    self.assertEqual(index, ack.get("fragment_index"))

                    if index == 200:
                        # The first ACK has reached the sender socket but is
                        # deliberately discarded as a network-loss simulation.
                        send_fragment(index)
                        retry_ack = receive_type("chat.fragment.ack")
                        self.assertEqual(index, retry_ack.get("fragment_index"))

                self.assertFalse(any(name == "chat_final_ack_sent" for name, _ in events))

                # Last missing fragment completes durable storage and emits two ACKs.
                send_fragment(17)
                missing_ack = receive_type("chat.fragment.ack")
                self.assertEqual(17, missing_ack.get("fragment_index"))
                first_final_ack = receive_type("chat.ack")
                self.assertEqual(message_id, first_final_ack.get("message_id"))
                # Simulate final ACK loss: the sender discards this valid datagram.

                # Retry a previously received fragment. Completed-session handling
                # skips fragment ACK and must re-send the message-level ACK.
                send_fragment(377)
                retry_final_ack = receive_type("chat.ack")
                self.assertEqual(message_id, retry_final_ack.get("message_id"))
                self.assertEqual("stored", retry_final_ack.get("status"))

                self.assertFalse(errors, repr(errors))
                cached = load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, message_id)
                self.assertEqual(378, len(cached))
                self.assertEqual(body, assemble_chat_fragments(cached))

                with closing(sqlite3.connect(db_path)) as conn:
                    rows = conn.execute(
                        "SELECT sender,message_key,content FROM received_chat_messages "
                        "WHERE receiver_scope='rescue2' AND sender=? AND message_key=?",
                        (sender_id, message_id),
                    ).fetchall()
                self.assertEqual([(sender_id, message_id, body)], rows)
                self.assertEqual(1, len([
                    1 for name, _ in events if name == "chat_message_persisted"
                    and _.get("result") == "inserted"
                ]))
                # One final ACK for first completion and one after retransmission.
                self.assertEqual(2, len([
                    1 for name, _ in events if name == "chat_final_ack_sent"
                ]))
                # 377 initial arrivals + duplicate fragment ACK retry + missing
                # fragment completion + durable-Inbox tail completion probe.
                # The tail retry is reported as "delivered", not complete_duplicate,
                # because the Inbox fast path now restores the final ACK directly.
                store_events = [fields for name, fields in events
                                if name == "chat_fragment_store_result"]
                self.assertEqual(380, len(store_events))
                self.assertEqual(1, len([
                    fields for fields in store_events
                    if fields.get("result") == "delivered"
                ]))
                self.assertEqual(1, len([
                    1 for name, fields in events
                    if name == "chat_final_ack_sent"
                    and fields.get("reason_code") == "durable_inbox_completion_probe"
                ]))
            finally:
                stop.set()
                receiver.close()
                sender.close()
                worker.join(timeout=2)
                for item in reversed(patches):
                    item.stop()


if __name__ == "__main__":
    unittest.main()
