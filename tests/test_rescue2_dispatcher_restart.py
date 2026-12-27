"""Dispatcher backpressure and durable fragment-session restart tests."""
import os
import sqlite3
from contextlib import closing
import tempfile
import threading
import time
import unittest
from unittest.mock import patch
from lan_p2p_test_support import make_test_loopback_ingress


class Rescue2DispatcherBackpressureTests(unittest.TestCase):
    def test_message_queue_full_rejects_without_blocking_ack_lane(self):
        from lan_p2p_core import BoundedPacketDispatcher

        entered = threading.Event()
        release = threading.Event()
        handled = []
        errors = []

        def handler(envelope, sock, addr):
            packet_type = envelope.get("type")
            if packet_type == "chat.message" and envelope.get("message_id") == "block":
                entered.set()
                release.wait(3.0)
            handled.append(packet_type + ":" + envelope.get("message_id", ""))

        dispatcher = BoundedPacketDispatcher(
            handler, "backpressure-test",
            on_error=lambda exc, lane: errors.append((type(exc).__name__, lane)),
            ack_capacity=1, peer_capacity=1, message_capacity=1)
        addr = ("127.0.0.1", 8887)
        try:
            self.assertTrue(dispatcher.submit(
                {"type": "chat.message", "message_id": "block"}, None, addr))
            self.assertTrue(entered.wait(2.0), "message worker did not enter blocking handler")

            # One message is executing and one occupies the bounded message queue.
            self.assertTrue(dispatcher.submit(
                {"type": "chat.message", "message_id": "queued"}, None, addr))
            self.assertFalse(dispatcher.submit(
                {"type": "chat.message", "message_id": "overflow"}, None, addr))

            # ACK traffic has a separate lane and remains admissible while message
            # processing is blocked and the message lane is full.
            self.assertTrue(dispatcher.submit(
                {"type": "chat.fragment.ack", "message_id": "ack-1"}, None, addr))
            deadline = time.time() + 2.0
            while "chat.fragment.ack:ack-1" not in handled and time.time() < deadline:
                time.sleep(0.01)
            self.assertIn("chat.fragment.ack:ack-1", handled)
            self.assertEqual([], errors)
        finally:
            release.set()
            dispatcher.close(timeout_seconds=2.0)

        self.assertIn("chat.message:block", handled)
        self.assertIn("chat.message:queued", handled)
        self.assertNotIn("chat.message:overflow", handled)

    def test_ack_queue_full_rejects_ack_without_blocking_message_lane(self):
        from lan_p2p_core import BoundedPacketDispatcher

        ack_entered = threading.Event()
        release_ack = threading.Event()
        message_done = threading.Event()
        handled = []

        def handler(envelope, sock, addr):
            packet_type = envelope.get("type")
            message_id = envelope.get("message_id", "")
            if packet_type == "chat.ack" and message_id == "ack-block":
                ack_entered.set()
                release_ack.wait(3.0)
            handled.append(packet_type + ":" + message_id)
            if packet_type == "chat.message":
                message_done.set()

        dispatcher = BoundedPacketDispatcher(
            handler, "ack-backpressure-test",
            ack_capacity=1, peer_capacity=1, message_capacity=1)
        addr = ("127.0.0.1", 8887)
        try:
            self.assertTrue(dispatcher.submit(
                {"type": "chat.ack", "message_id": "ack-block"}, None, addr))
            self.assertTrue(ack_entered.wait(2.0), "ACK worker did not enter blocking handler")
            self.assertTrue(dispatcher.submit(
                {"type": "chat.fragment.ack", "message_id": "ack-queued"}, None, addr))
            self.assertFalse(dispatcher.submit(
                {"type": "chat.ack", "message_id": "ack-overflow"}, None, addr))

            # Message work is independently admissible while ACK lane is full.
            self.assertTrue(dispatcher.submit(
                {"type": "chat.message", "message_id": "message-independent"}, None, addr))
            self.assertTrue(message_done.wait(2.0))
        finally:
            release_ack.set()
            dispatcher.close(timeout_seconds=2.0)

        self.assertIn("chat.fragment.ack:ack-queued", handled)
        self.assertIn("chat.message:message-independent", handled)
        self.assertNotIn("chat.ack:ack-overflow", handled)

    def test_worker_exception_is_reported_and_worker_continues(self):
        from lan_p2p_core import BoundedPacketDispatcher

        handled = []
        errors = []
        done = threading.Event()

        def handler(envelope, sock, addr):
            if envelope.get("message_id") == "raises":
                raise RuntimeError("injected handler failure")
            handled.append(envelope.get("message_id"))
            done.set()

        dispatcher = BoundedPacketDispatcher(
            handler, "worker-exception-test",
            on_error=lambda exc, lane: errors.append((type(exc).__name__, lane)),
            message_capacity=2)
        try:
            addr = ("127.0.0.1", 8887)
            self.assertTrue(dispatcher.submit(
                {"type": "chat.message", "message_id": "raises"}, None, addr))
            self.assertTrue(dispatcher.submit(
                {"type": "chat.message", "message_id": "after-error"}, None, addr))
            self.assertTrue(done.wait(2.0))
        finally:
            dispatcher.close(timeout_seconds=2.0)

        self.assertEqual([("RuntimeError", "message")], errors)
        self.assertEqual(["after-error"], handled)


class Rescue2FragmentRestartTests(unittest.TestCase):
    def test_partial_fragments_and_final_ack_recover_across_dispatcher_restarts(self):
        import rescue2
        from lan_p2p_core import (
            BoundedPacketDispatcher, assemble_chat_fragments, decode_packet,
            encode_packet, fragment_chat_message, load_incoming_chat_fragments,
        )

        receiver_id = "rescue2-restart-receiver"
        sender_id = "android-restart-sender"
        secret = "restart-durable-secret"
        message_id = "restart-378-session"
        body = "R" * 113186
        fragments = fragment_chat_message(
            message_id, receiver_id, body, created_at_ms=1766400000000)
        self.assertEqual(378, len(fragments))

        with tempfile.TemporaryDirectory() as tmp:
            db_path = os.path.join(tmp, "restart.sqlite3")
            ingress_path=make_test_loopback_ingress()
            events = []
            ack_attempts = []
            delivered_acks = []
            fail_final_once = {"remaining": 1}

            class AckSocket:
                def sendto(self, raw, addr):
                    packet = decode_packet(raw, secret)
                    ack_attempts.append(packet)
                    if packet.get("type") == "chat.ack" and fail_final_once["remaining"]:
                        fail_final_once["remaining"] -= 1
                        raise OSError("injected final ACK loss across restart")
                    delivered_acks.append(packet)
                    return len(raw)

            sock = AckSocket()
            addr = ("127.0.0.1", 8887)
            patches = [
                patch.object(rescue2, "PEER_NODE_ID", receiver_id),
                patch.object(rescue2, "RESCUE_SECRET", secret),
                patch.object(rescue2, "_CHAT_DEDUP_DB", db_path),
                patch.object(rescue2,"send_datagram_on_path",side_effect=lambda sock,raw,addr,path:sock.sendto(raw,addr)),
                patch.object(rescue2, "_diag_event",
                             side_effect=lambda name, *args, **kwargs:
                             events.append((name, kwargs))),
            ]
            for item in patches:
                item.start()

            def packet(index):
                result = dict(fragments[index])
                result.update({
                    "sender_peer_id": sender_id,
                    "sender_peer_type": "android",
                    "service_id": "android-main",
                })
                return result

            def new_dispatcher(label):
                return BoundedPacketDispatcher(
                    rescue2._handle_authenticated_v2_packet,
                    label, on_error=rescue2._on_v2_dispatch_error,
                    message_capacity=512)

            def submit_and_drain(dispatcher, indices):
                for index in indices:
                    self.assertTrue(dispatcher.submit(packet(index),sock,addr,ingress_path=ingress_path))
                dispatcher._message_queue.join()

            try:
                # First process lifetime: store 377/378 fragments, then stop.
                first = new_dispatcher("restart-before")
                submit_and_drain(first, [i for i in range(378) if i != 17])
                first.close(timeout_seconds=2.0)
                partial = load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, message_id)
                self.assertEqual(377, len(partial))

                # Reopen the same durable SQLite file with a fresh dispatcher.
                second = new_dispatcher("restart-after")
                submit_and_drain(second, [17])
                second.close(timeout_seconds=2.0)

                # The complete message is already durable, but its first final ACK
                # failed. A later process lifetime receives the tail retry and
                # must re-ACK without inserting a second message row.
                self.assertEqual(1, len([
                    p for p in ack_attempts if p.get("type") == "chat.ack"
                ]))
                self.assertEqual(0, fail_final_once["remaining"])
                third = new_dispatcher("restart-final-ack-retry")
                submit_and_drain(third, [377])
                third.close(timeout_seconds=2.0)

                final_acks = [p for p in delivered_acks if p.get("type") == "chat.ack"]
                self.assertEqual(1, len(final_acks))
                self.assertEqual(message_id, final_acks[0].get("message_id"))
                self.assertEqual("stored", final_acks[0].get("status"))

                cached = load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, message_id)
                self.assertEqual(378, len(cached))
                self.assertEqual(body, assemble_chat_fragments(cached))
                with closing(sqlite3.connect(db_path)) as conn:
                    rows = conn.execute(
                        "SELECT sender,message_key,content FROM received_chat_messages "
                        "WHERE receiver_scope='rescue2' AND sender=? AND message_key=?",
                        (sender_id, message_id)).fetchall()
                self.assertEqual([(sender_id, message_id, body)], rows)
                self.assertFalse(any(
                    name == "chat_fragment_rejected" for name, _ in events))
            finally:
                for item in reversed(patches):
                    item.stop()


if __name__ == "__main__":
    unittest.main()
