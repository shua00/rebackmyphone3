"""Real UDP listener queue-overflow and sender-retry recovery integration test."""
import os
import socket
import tempfile
import threading
import time
import unittest
from unittest.mock import patch
from lan_p2p_test_support import make_test_loopback_ingress


class Rescue2UdpQueueOverflowIntegrationTests(unittest.TestCase):
    def test_real_listener_reports_full_message_lane_and_retry_recovers(self):
        import rescue2
        from lan_p2p_core import BoundedPacketDispatcher, decode_packet, encode_packet

        receiver_id = "rescue2-overflow-integration"
        sender_id = "android-overflow-integration"
        secret = "overflow-integration-secret"

        with tempfile.TemporaryDirectory() as tmp:
            db_path = os.path.join(tmp, "overflow.sqlite3")
            probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            probe.bind(("127.0.0.1", 0))
            listener_port = probe.getsockname()[1]
            probe.close()

            sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            sender.bind(("127.0.0.1", 8887))
            sender.settimeout(0.15)
            listener_addr = ("127.0.0.1", listener_port)
            stop = threading.Event()
            first_entered = threading.Event()
            release_first = threading.Event()
            events = []
            errors = []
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

            def gated_production_handler(envelope, sock, addr):
                if envelope.get("message_id") == "overflow-blocker":
                    first_entered.set()
                    if not release_first.wait(5.0):
                        raise RuntimeError("test did not release blocked message worker")
                rescue2._handle_authenticated_v2_packet(envelope, sock, addr)

            dispatcher = BoundedPacketDispatcher(
                gated_production_handler, "udp-overflow-integration",
                on_error=lambda exc, lane: errors.append((type(exc).__name__, lane)),
                ack_capacity=4, peer_capacity=4, message_capacity=1)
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
                    errors.append(("listener", repr(exc)))

            listener_thread = threading.Thread(
                target=listener_main, daemon=True, name="test-rescue2-udp-overflow")
            listener_thread.start()

            def send_message(message_id):
                packet = {
                    "type": "chat.message",
                    "sender_peer_id": sender_id,
                    "sender_peer_type": "android",
                    "service_id": "android-main",
                    "target_peer_id": receiver_id,
                    "message_id": message_id,
                    "body": "queue overflow retry " + message_id,
                }
                sender.sendto(encode_packet(packet, secret), listener_addr)

            def receive_ack(message_id, timeout=3.0):
                deadline = time.monotonic() + timeout
                while time.monotonic() < deadline:
                    sender.settimeout(max(0.05, deadline - time.monotonic()))
                    raw, _ = sender.recvfrom(4096)
                    packet = decode_packet(raw, secret)
                    if packet.get("type") == "chat.ack" and packet.get("message_id") == message_id:
                        return packet
                raise AssertionError("missing chat.ack for " + message_id)

            try:
                deadline = time.monotonic() + 3.0
                while time.monotonic() < deadline and not any(
                        name == "udp_listener_bound" for name, _ in events):
                    time.sleep(0.01)
                self.assertTrue(any(name == "udp_listener_bound" for name, _ in events))

                send_message("overflow-blocker")
                self.assertTrue(first_entered.wait(2.0), "first message did not block worker")
                send_message("overflow-queued")
                deadline = time.monotonic() + 2.0
                while time.monotonic() < deadline and not any(
                        name == "udp_v2_packet_received"
                        and fields.get("packet_type") == "chat.message"
                        for name, fields in events):
                    time.sleep(0.01)
                send_message("overflow-retry")
                deadline = time.monotonic() + 2.0
                while time.monotonic() < deadline and not any(
                        name == "udp_v2_dispatch_queue_full"
                        and fields.get("packet_type") == "chat.message"
                        for name, fields in events):
                    time.sleep(0.01)
                self.assertTrue(any(
                    name == "udp_v2_dispatch_queue_full"
                    and fields.get("packet_type") == "chat.message"
                    for name, fields in events),
                    "production UDP receive loop did not report dispatcher overflow")

                # The overflow datagram is not ACKed because it never reaches the
                # worker. Release capacity, then retry the same message ID.
                release_first.set()
                receive_ack("overflow-blocker")
                receive_ack("overflow-queued")
                sender.settimeout(0.2)
                with self.assertRaises(socket.timeout):
                    while True:
                        raw, _ = sender.recvfrom(4096)
                        packet = decode_packet(raw, secret)
                        self.assertNotEqual("overflow-retry", packet.get("message_id"))

                send_message("overflow-retry")
                retry_ack = receive_ack("overflow-retry")
                self.assertEqual("stored", retry_ack.get("status"))
                self.assertFalse(errors, repr(errors))
                self.assertEqual(1, len([
                    1 for name, fields in events
                    if name == "udp_v2_dispatch_queue_full"
                    and fields.get("packet_type") == "chat.message"
                ]))
            finally:
                release_first.set()
                stop.set()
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


if __name__ == "__main__":
    unittest.main()
