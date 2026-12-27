"""OS-process restart coverage for the production Rescue2 UDP receive service."""
import os
import socket
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path


class Rescue2UdpReceiverProcessRestartTests(unittest.TestCase):
    def test_receiver_process_restart_resumes_partial_udp_fragments(self):
        from lan_p2p_core import (
            assemble_chat_fragments,
            decode_packet,
            encode_packet,
            fragment_chat_message,
            load_incoming_chat_fragments,
        )

        receiver_id = "rescue2-os-restart"
        sender_id = "android-os-restart"
        secret = "receiver-os-restart-secret"
        message_id = "receiver-os-restart-long-message"
        body = "真实Rescue2接收进程重启后续收分片🙂 " * 180
        created_at = 1766400000000
        fragments = fragment_chat_message(
            message_id, receiver_id, body, created_at)
        self.assertGreater(len(fragments), 2)

        repo_root = Path(__file__).resolve().parents[1]
        env = os.environ.copy()
        env["PYTHONPATH"]=str(repo_root/"tests")+os.pathsep+str(repo_root)+os.pathsep+env.get("PYTHONPATH","")

        # Reserve a local UDP port for the production listener.
        probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        probe.bind(("127.0.0.1", 0))
        listener_port = probe.getsockname()[1]
        probe.close()
        listener_addr = ("127.0.0.1", listener_port)

        child_code = r"""
import sys
import rescue2
from lan_p2p_test_support import install_test_loopback_enumerator
install_test_loopback_enumerator()
rescue2.UDP_PORT = int(sys.argv[1])
rescue2.PEER_NODE_ID = sys.argv[2]
rescue2.RESCUE_SECRET = sys.argv[3]
rescue2._CHAT_DEDUP_DB = sys.argv[4]
rescue2._diag_event = lambda *args, **kwargs: None
rescue2._diag_exception = lambda *args, **kwargs: None
rescue2._start_v2_recovery_retry_worker = lambda: None
rescue2.send_startup_peer_beacon = lambda *args, **kwargs: True
rescue2.directed_broadcast_addresses = lambda *args, **kwargs: []
rescue2.get_subnet_broadcast = lambda *args, **kwargs: None
rescue2.get_all_local_ips = lambda *args, **kwargs: ["127.0.0.1"]
rescue2.udp_listener()
"""

        with tempfile.TemporaryDirectory() as tmp:
            db_path = str(Path(tmp) / "receiver.sqlite3")
            sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            sender.bind(("127.0.0.1", 8887))
            sender.settimeout(0.35)

            def start_receiver():
                process = subprocess.Popen(
                    [sys.executable, "-c", child_code, str(listener_port),
                     receiver_id, secret, db_path],
                    cwd=str(repo_root), env=env,
                    stdout=subprocess.DEVNULL, stderr=subprocess.PIPE,
                    text=True)
                return process

            def stop_receiver(process):
                if process.poll() is None:
                    process.terminate()
                try:
                    _, stderr = process.communicate(timeout=8)
                except subprocess.TimeoutExpired:
                    process.kill()
                    _, stderr = process.communicate(timeout=3)
                    self.fail("Rescue2 receiver process did not terminate: " + stderr[-2000:])
                self.assertNotEqual(-9, process.returncode, stderr[-2000:])

            def make_packet(index):
                packet = dict(fragments[index])
                packet.update({
                    "sender_peer_id": sender_id,
                    "sender_peer_type": "android",
                    "service_id": "android-main",
                })
                return packet

            def wait_for_ack(expected_type, expected_index=None, attempts=8):
                for _ in range(attempts):
                    try:
                        raw, _addr = sender.recvfrom(4096)
                    except socket.timeout:
                        return None
                    packet = decode_packet(raw, secret)
                    if packet.get("type") != expected_type:
                        continue
                    if expected_index is not None and packet.get("fragment_index") != expected_index:
                        continue
                    return packet
                return None

            def deliver_until_acked(index, expected_type="chat.fragment.ack"):
                packet = encode_packet(make_packet(index), secret)
                for _ in range(8):
                    sender.sendto(packet, listener_addr)
                    ack = wait_for_ack(expected_type, index)
                    if ack is not None:
                        return ack
                self.fail("No %s for fragment %s" % (expected_type, index))

            first_process = start_receiver()
            try:
                # The first OS process receives and durably stores only one fragment.
                first_ack = deliver_until_acked(0)
                self.assertEqual(message_id, first_ack.get("message_id"))
                stop_receiver(first_process)
                first_process = None

                partial = load_incoming_chat_fragments(
                    db_path, "rescue2", sender_id, message_id)
                self.assertEqual([0], [item["fragment_index"] for item in partial])

                # A genuinely new interpreter starts the full production UDP listener
                # against the same SQLite file and receives the remaining fragments.
                second_process = start_receiver()
                try:
                    for index in range(1, len(fragments)):
                        fragment_ack = deliver_until_acked(index)
                        self.assertEqual(message_id, fragment_ack.get("message_id"))
                    final_ack = wait_for_ack("chat.ack", attempts=12)
                    # The final ACK follows the last fragment ACK on the same socket.
                    if final_ack is None:
                        # A duplicate tail fragment must recover a lost final ACK.
                        sender.sendto(
                            encode_packet(make_packet(len(fragments) - 1), secret),
                            listener_addr)
                        final_ack = wait_for_ack("chat.ack", attempts=12)
                    self.assertIsNotNone(final_ack, "production listener did not send final chat.ack")
                    self.assertEqual(message_id, final_ack.get("message_id"))
                    self.assertEqual("stored", final_ack.get("status"))
                finally:
                    stop_receiver(second_process)
            finally:
                if first_process is not None:
                    stop_receiver(first_process)
                sender.close()

            complete = load_incoming_chat_fragments(
                db_path, "rescue2", sender_id, message_id)
            self.assertEqual(len(fragments), len(complete))
            self.assertEqual(body, assemble_chat_fragments(complete))


if __name__ == "__main__":
    unittest.main()
