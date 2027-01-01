"""End-to-end UDP listener tests for Rescue2 receive, decode, dispatch and ACK."""
import contextlib
import os
import socket
import sqlite3
import tempfile
import threading
import unittest
from unittest.mock import patch
from lan_p2p_test_support import make_test_loopback_ingress


class Rescue2UdpListenerIntegrationTests(unittest.TestCase):
    def test_real_listener_dispatches_378_fragments_and_rejects_bad_899_byte_packet(self):
        import rescue2
        from lan_p2p_core import (
            BoundedPacketDispatcher, assemble_chat_fragments, decode_packet,
            encode_packet, fragment_chat_message, load_incoming_chat_fragments,
        )

        receiver_id = "rescue2-listener-integration"
        sender_id = "android-listener-integration"
        secret = "listener-integration-secret"
        message_id = "zte-listener-378"
        body = "L" * 113186
        fragments = fragment_chat_message(
            message_id, receiver_id, body, created_at_ms=1766400000000)
        self.assertEqual(378, len(fragments))

        with tempfile.TemporaryDirectory() as tmp:
            db_path = os.path.join(tmp, "listener.sqlite3")
            probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            probe.bind(("127.0.0.1", 0))
            listener_port = probe.getsockname()[1]
            probe.close()

            sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            sender.bind(("127.0.0.1", 8887))
            sender.settimeout(5.0)
            listener_addr = ("127.0.0.1", listener_port)
            stop = threading.Event()
            listener_errors = []
            events = []
            original_socket = socket.socket
            listener_sockets = []

            class ControlledUdpSocket:
                def __init__(self, family, sock_type):
                    self.inner = original_socket(family, sock_type)
                    listener_sockets.append(self)

                def setsockopt(self, *args):
                    return self.inner.setsockopt(*args)

                def bind(self, address):
                    return self.inner.bind(address)

                def recvfrom(self, size):
                    data, addr = self.inner.recvfrom(size)
                    if stop.is_set():
                        raise SystemExit()
                    return data, addr

                def recvmsg(self, *args):
                    result = self.inner.recvmsg(*args)
                    if stop.is_set():
                        raise SystemExit()
                    return result

                def sendto(self, data, address):
                    return self.inner.sendto(data, address)
                def sendmsg(self, buffers, ancdata=(), flags=0, address=None):
                    return self.inner.sendmsg(buffers, ancdata, flags, address)

                def fileno(self):
                    return self.inner.fileno()

                def close(self):
                    return self.inner.close()

            dispatcher = BoundedPacketDispatcher(
                rescue2._handle_authenticated_v2_packet,
                "udp-listener-integration",
                on_error=rescue2._on_v2_dispatch_error,
            )
            test_ingress_path = make_test_loopback_ingress()
            def recv_with_test_path(sock, max_bytes, **_kwargs):
                data, addr = sock.recvfrom(max_bytes)
                return data, addr, test_ingress_path
            patches = [
                patch.object(rescue2, "recv_datagram_with_path",
                             side_effect=recv_with_test_path),
                patch.object(rescue2, "PEER_NODE_ID", receiver_id),
                patch.object(rescue2, "RESCUE_SECRET", secret),
                patch.object(rescue2, "_CHAT_DEDUP_DB", db_path),
                patch.object(rescue2, "UDP_PORT", listener_port),
                patch.object(rescue2, "_V2_PACKET_DISPATCHER", dispatcher),
                patch.object(rescue2, "_PACKET_TRACE_ENABLED", True),
                patch.object(rescue2, "_start_v2_recovery_retry_worker", lambda: None),
                patch.object(rescue2, "send_startup_peer_beacon", return_value=True),
                patch.object(rescue2, "directed_broadcast_addresses", return_value=[]),
                patch.object(rescue2, "get_subnet_broadcast", return_value=None),
                patch.object(rescue2, "get_all_local_ips", return_value=["127.0.0.1"]),
                patch.object(rescue2, "_diag_event",
                             side_effect=lambda name, *args, **kwargs:
                             events.append((name, kwargs))),
                patch.object(rescue2.socket, "socket", side_effect=ControlledUdpSocket),
            ]
            for item in patches:
                item.start()

            def listener_main():
                try:
                    rescue2.udp_listener()
                except SystemExit:
                    pass
                except BaseException as exc:
                    listener_errors.append(exc)

            listener_thread = threading.Thread(
                target=listener_main, daemon=True, name="test-rescue2-udp-listener")
            listener_thread.start()

            def receive_packet(expected_type, timeout=3.0):
                sender.settimeout(timeout)
                while True:
                    raw, addr = sender.recvfrom(4096)
                    packet = decode_packet(raw, secret)
                    if packet.get("type") == expected_type:
                        return packet

            def send_fragment(index):
                packet = dict(fragments[index])
                packet.update({
                    "sender_peer_id": sender_id,
                    "sender_peer_type": "android",
                    "service_id": "android-main",
                })
                sender.sendto(encode_packet(packet, secret), listener_addr)

            try:
                bound = threading.Event()
                for _ in range(100):
                    if any(name == "udp_listener_bound" for name, _ in events):
                        bound.set()
                        break
                    threading.Event().wait(0.02)
                self.assertTrue(bound.is_set(), "production udp_listener did not bind")

                # All datagrams pass through udp_listener.recvfrom, decode_packet,
                # dispatcher.submit, a real dispatcher worker and the production handler.
                for index in range(377, -1, -1):
                    if index == 17:
                        continue
                    send_fragment(index)
                    ack = receive_packet("chat.fragment.ack")
                    self.assertEqual(index, ack.get("fragment_index"))
                    if index == 200:
                        # Discard one received ACK and verify sender retry is re-ACKed.
                        send_fragment(index)
                        retry_ack = receive_packet("chat.fragment.ack")
                        self.assertEqual(index, retry_ack.get("fragment_index"))

                send_fragment(17)
                self.assertEqual(17, receive_packet("chat.fragment.ack").get("fragment_index"))
                first_final_ack = receive_packet("chat.ack")
                self.assertEqual(message_id, first_final_ack.get("message_id"))
                received_fragment_events = [fields for name, fields in events
                    if name == "udp_v2_packet_received" and fields.get("packet_type") == "chat.fragment"
                    and fields.get("message_id") == message_id]
                stored_fragment_events = [fields for name, fields in events
                    if name == "chat_fragment_store_result" and fields.get("message_id") == message_id]
                self.assertTrue(received_fragment_events)
                self.assertTrue(stored_fragment_events)
                received_by_index = {fields["fragment_index"]: fields["datagram_sha256"]
                                     for fields in received_fragment_events}
                stored_by_index = {fields["fragment_index"]: fields["datagram_sha256"]
                                   for fields in stored_fragment_events}
                self.assertRegex(received_by_index[377], r"^[0-9a-f]{64}$")
                self.assertEqual(received_by_index[377], stored_by_index[377])
                # Simulate loss of the first final ACK at the sender.
                send_fragment(377)
                retry_final_ack = receive_packet("chat.ack")
                self.assertEqual(message_id, retry_final_ack.get("message_id"))

                cached = load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, message_id)
                self.assertEqual(378, len(cached))
                self.assertEqual(body, assemble_chat_fragments(cached))

                # A syntactically valid authenticated 899-byte chat.message must
                # pass the listener and receive a stored ACK.
                probe_packet = {
                    "type": "chat.message",
                    "sender_peer_id": sender_id,
                    "target_peer_id": receiver_id,
                    "message_id": "listener-valid-899",
                    "body": "",
                }
                valid_raw = None
                for size in range(1200):
                    probe_packet["body"] = "p" * size
                    candidate = encode_packet(probe_packet, secret)
                    if len(candidate) == 899:
                        valid_raw = candidate
                        break
                    if len(candidate) > 899:
                        break
                self.assertIsNotNone(valid_raw)
                self.assertEqual(899, len(valid_raw))
                sender.sendto(valid_raw, listener_addr)
                valid_ack = receive_packet("chat.ack")
                self.assertEqual("listener-valid-899", valid_ack.get("message_id"))

                # Same datagram size, but use a distinct message_id for the
                # invalid packet so a missing Inbox row/ACK cannot be confused
                # with the preceding valid message.
                invalid_packet = dict(probe_packet)
                invalid_message_id = "listener-invalid-899"
                invalid_packet["message_id"] = invalid_message_id
                invalid_raw = None
                for size in range(1200):
                    invalid_packet["body"] = "q" * size
                    candidate = encode_packet(invalid_packet, secret)
                    if len(candidate) == 899:
                        invalid_raw = bytearray(candidate)
                        break
                    if len(candidate) > 899:
                        break
                self.assertIsNotNone(invalid_raw)
                self.assertEqual(899, len(invalid_raw))

                # Corrupt only the authentication field; retain valid schema,
                # packet size and the unique invalid message_id.
                marker = b'"auth":"'
                auth_start = invalid_raw.index(marker) + len(marker)
                invalid_raw[auth_start] = (
                    ord("0") if invalid_raw[auth_start] != ord("0") else ord("1"))
                sender.sendto(bytes(invalid_raw), listener_addr)

                rejected = threading.Event()
                for _ in range(100):
                    if any(name == "udp_v2_packet_rejected"
                           and fields.get("reason_code") == "authentication_failed"
                           and fields.get("bytes") == 899
                           for name, fields in events):
                        rejected.set()
                        break
                    threading.Event().wait(0.02)
                self.assertTrue(rejected.is_set(), "899-byte bad-HMAC packet not diagnosed")
                # Only the authenticated 899-byte packet reaches the
                # received event; the bad-HMAC datagram is rejection-only.
                self.assertEqual(1, len([
                    1 for name, fields in events
                    if name == "udp_v2_packet_received"
                    and fields.get("bytes") == 899
                ]))
                self.assertEqual(1, len([
                    1 for name, fields in events
                    if name == "udp_v2_packet_rejected"
                    and fields.get("bytes") == 899
                    and fields.get("reason_code") == "authentication_failed"
                ]))

                # No response of any kind is allowed for the rejected ID.
                sender.settimeout(0.25)
                try:
                    unexpected_raw, _ = sender.recvfrom(4096)
                    self.fail(
                        f"rejected invalid message produced a UDP response "
                        f"({len(unexpected_raw)} bytes)")
                except socket.timeout:
                    pass

                with contextlib.closing(sqlite3.connect(db_path)) as conn:
                    invalid_row = conn.execute(
                        "SELECT COUNT(*) FROM received_chat_messages "
                        "WHERE receiver_scope='rescue2' AND message_key=?",
                        (invalid_message_id,),
                    ).fetchone()
                self.assertEqual((0,), invalid_row,
                                 "rejected invalid message created an Inbox row")
                sender.settimeout(5.0)

                # A schema-valid 899-byte chat.fragment with a full 300-byte
                # payload must pass the real listener, persist, and receive
                # both the fragment receipt ACK and the final stored ACK.
                fragment_message_id = "listener-valid-899-fragment"
                fragment_packet = fragment_chat_message(
                    fragment_message_id, receiver_id, "f" * 300,
                    created_at_ms=1766400000002)[0]
                fragment_packet.update({
                    "sender_peer_id": sender_id,
                    "sender_peer_type": "android",
                    "service_id": "android-main",
                })
                valid_fragment_raw = None
                for padding_size in range(400):
                    fragment_packet["display_name"] = "d" * padding_size
                    candidate = encode_packet(fragment_packet, secret)
                    if len(candidate) == 899:
                        valid_fragment_raw = candidate
                        break
                    if len(candidate) > 899:
                        break
                self.assertIsNotNone(
                    valid_fragment_raw,
                    "could not construct a schema-valid 899-byte chat.fragment")
                self.assertEqual(899, len(valid_fragment_raw))
                sender.sendto(valid_fragment_raw, listener_addr)
                fragment_ack = receive_packet("chat.fragment.ack")
                self.assertEqual(fragment_message_id, fragment_ack.get("message_id"))
                self.assertEqual(0, fragment_ack.get("fragment_index"))
                self.assertEqual("received", fragment_ack.get("status"))
                self.assertEqual(sender_id, fragment_ack.get("target_peer_id"))
                fragment_final_ack = receive_packet("chat.ack")
                self.assertEqual(fragment_message_id, fragment_final_ack.get("message_id"))
                self.assertEqual("stored", fragment_final_ack.get("status"))
                self.assertEqual(sender_id, fragment_final_ack.get("target_peer_id"))

                fragment_cached = load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, fragment_message_id)
                self.assertEqual(1, len(fragment_cached))
                self.assertEqual("f" * 300, assemble_chat_fragments(fragment_cached))
                with contextlib.closing(sqlite3.connect(db_path)) as conn:
                    fragment_inbox = conn.execute(
                        "SELECT content FROM received_chat_messages "
                        "WHERE receiver_scope='rescue2' AND message_key=?",
                        (fragment_message_id,),
                    ).fetchone()
                self.assertEqual(("f" * 300,), fragment_inbox,
                                 "final chat.ack must follow durable Inbox persistence")

                # A distinct, same-size chat.fragment with a corrupted HMAC
                # must be rejected before dispatch and receive no ACK.
                # Keep the replacement ID byte-for-byte the same length so
                # the already calibrated display_name preserves the exact wire size.
                invalid_fragment_id = "listener-bad---899-fragment"
                self.assertEqual(len(fragment_message_id), len(invalid_fragment_id))
                invalid_fragment_packet = dict(fragment_packet)
                invalid_fragment_packet["message_id"] = invalid_fragment_id
                invalid_fragment_raw = bytearray(
                    encode_packet(invalid_fragment_packet, secret))
                self.assertEqual(899, len(invalid_fragment_raw))
                marker_auth = b'"auth":"'
                auth_start = invalid_fragment_raw.index(marker_auth) + len(marker_auth)
                invalid_fragment_raw[auth_start] = (
                    ord("0") if invalid_fragment_raw[auth_start] != ord("0") else ord("1"))
                sender.sendto(bytes(invalid_fragment_raw), listener_addr)

                fragment_rejected = threading.Event()
                for _ in range(100):
                    rejected_count = sum(
                        1 for name, fields in events
                        if name == "udp_v2_packet_rejected"
                        and fields.get("reason_code") == "authentication_failed"
                        and fields.get("bytes") == 899)
                    if rejected_count >= 2:
                        fragment_rejected.set()
                        break
                    threading.Event().wait(0.02)
                self.assertTrue(
                    fragment_rejected.is_set(),
                    "899-byte bad-HMAC chat.fragment was not diagnosed")
                self.assertEqual(2, len([
                    1 for name, fields in events
                    if name == "udp_v2_packet_received"
                    and fields.get("bytes") == 899
                ]))
                self.assertEqual(2, len([
                    1 for name, fields in events
                    if name == "udp_v2_packet_rejected"
                    and fields.get("bytes") == 899
                    and fields.get("reason_code") == "authentication_failed"
                ]))
                sender.settimeout(0.25)
                try:
                    unexpected_raw, _ = sender.recvfrom(4096)
                    self.fail(
                        "rejected bad-HMAC chat.fragment produced a UDP response "
                        f"({len(unexpected_raw)} bytes)")
                except socket.timeout:
                    pass
                self.assertEqual([], load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, invalid_fragment_id))
                with contextlib.closing(sqlite3.connect(db_path)) as conn:
                    invalid_fragment_inbox = conn.execute(
                        "SELECT COUNT(*) FROM received_chat_messages "
                        "WHERE receiver_scope='rescue2' AND message_key=?",
                        (invalid_fragment_id,),
                    ).fetchone()
                self.assertEqual((0,), invalid_fragment_inbox,
                                 "bad-HMAC fragment must not create an Inbox row")
                sender.settimeout(5.0)
                # A rejected datagram must not poison or stop the receive loop.
                # The next valid fragment must still be stored and acknowledged.
                post_reject_message_id = "listener-fragment-after-reject"
                post_reject_fragments = fragment_chat_message(
                    post_reject_message_id, receiver_id, "valid-after-reject",
                    created_at_ms=1766400000001)
                self.assertEqual(1, len(post_reject_fragments))
                post_reject_packet = dict(post_reject_fragments[0])
                post_reject_packet.update({
                    "sender_peer_id": sender_id,
                    "sender_peer_type": "android",
                    "service_id": "android-main",
                })
                sender.sendto(encode_packet(post_reject_packet, secret), listener_addr)
                post_reject_fragment_ack = receive_packet("chat.fragment.ack")
                self.assertEqual(post_reject_message_id,
                                 post_reject_fragment_ack.get("message_id"))
                self.assertEqual(0, post_reject_fragment_ack.get("fragment_index"))
                post_reject_final_ack = receive_packet("chat.ack")
                self.assertEqual(post_reject_message_id,
                                 post_reject_final_ack.get("message_id"))
                post_reject_cached = load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, post_reject_message_id)
                self.assertEqual(1, len(post_reject_cached))
                self.assertEqual("valid-after-reject",
                                 assemble_chat_fragments(post_reject_cached))

                with contextlib.closing(sqlite3.connect(db_path)) as conn:
                    row = conn.execute(
                        "SELECT COUNT(*) FROM received_chat_messages "
                        "WHERE receiver_scope='rescue2' AND message_key='listener-valid-899'"
                    ).fetchone()
                self.assertEqual((1,), row)
                self.assertFalse(listener_errors, repr(listener_errors))
            finally:
                stop.set()
                # Wake the blocking production recvfrom with a local datagram.
                # The wrapper exits via SystemExit only after the wake-up; no
                # artificial socket timeout is used, so production retry logic
                # is not accidentally triggered by the test harness.
                wake = original_socket(socket.AF_INET, socket.SOCK_DGRAM)
                try:
                    wake.sendto(b"test-stop", listener_addr)
                finally:
                    wake.close()
                listener_thread.join(timeout=2.0)
                dispatcher.close(timeout_seconds=2.0)
                sender.close()
                for item in reversed(patches):
                    item.stop()
                self.assertFalse(listener_thread.is_alive(),
                                 "production udp_listener did not stop cleanly")


    def test_packet_rejection_reason_maps_decoder_errors_to_stable_codes(self):
        import rescue2

        cases = {
            "invalid LAN P2P datagram size": "invalid_datagram_size",
            "invalid LAN P2P JSON": "invalid_json",
            "invalid packet authentication": "authentication_failed",
            "unsupported LAN P2P protocol version": "unsupported_version",
            "unsupported LAN P2P packet type": "unsupported_packet_type",
            "missing required field in packet schema": "invalid_schema",
            "invalid peer identity": "invalid_peer_identity",
            "invalid UTF-8 packet text": "invalid_text_encoding",
            "unclassified decoder failure": "invalid_packet",
        }
        for message, expected in cases.items():
            with self.subTest(message=message):
                self.assertEqual(expected, rescue2._packet_rejection_reason(ValueError(message)))


if __name__ == "__main__":
    unittest.main()
