"""Windows-native server2.py process, UDP peer-handshake, and shutdown gate."""
import json
import os
from pathlib import Path
import shutil
import signal
import socket
import sqlite3
import subprocess
import sys
import tempfile
import time
import unittest
from urllib.request import Request, urlopen

from lan_p2p_core import decode_packet, encode_packet


ROOT = Path(__file__).resolve().parents[1]
SERVER_PORT = 18080
HEALTH_PORT = 18081
SERVER_UDP_PORT = 8887
PEER_UDP_PORT = 8888
TEST_SECRET = "windows-ci-server2-lifecycle-secret"


@unittest.skipUnless(os.name == "nt", "Windows process-control integration gate")
class Server2WindowsLifecycleTests(unittest.TestCase):
    def _assert_ports_available(self):
        for port, sock_type in (
                (SERVER_PORT, socket.SOCK_STREAM),
                (HEALTH_PORT, socket.SOCK_STREAM),
                (SERVER_UDP_PORT, socket.SOCK_DGRAM),
                (PEER_UDP_PORT, socket.SOCK_DGRAM)):
            probe = socket.socket(socket.AF_INET, sock_type)
            try:
                probe.bind(("0.0.0.0", port))
            except OSError as exc:
                self.fail("required integration-test port {} is unavailable: {}".format(port, exc))
            finally:
                probe.close()

    def _wait_ready(self, process, log_path, timeout=30):
        deadline = time.monotonic() + timeout
        last_error = "health endpoint has not responded"
        while time.monotonic() < deadline:
            if process.poll() is not None:
                self.fail("server2.py exited before Ready ({}). Log:\n{}".format(
                    process.returncode, log_path.read_text(encoding="utf-8", errors="replace")))
            try:
                with urlopen("http://127.0.0.1:{}/health".format(HEALTH_PORT), timeout=1) as response:
                    health = json.loads(response.read().decode("utf-8"))
                if health.get("ready") and health.get("udp_status") == "listening" and health.get("dispatcher_ready"):
                    return health
                last_error = "health not ready: {!r}".format(health)
            except Exception as exc:
                last_error = str(exc)
            time.sleep(0.2)
        self.fail("server2.py did not become Ready: {}. Log:\n{}".format(
            last_error, log_path.read_text(encoding="utf-8", errors="replace")))

    def _complete_peer_handshake(self, peer_socket, log_path):
        peer_id = "windows-ci-peer"
        hello = {
            "type": "peer.hello",
            "sender_peer_id": peer_id,
            "sender_peer_type": "android",
            "service_id": peer_id,
            "nonce": "windows-ci-initial-hello-nonce",
            "listen_port": PEER_UDP_PORT,
            "network_scope": "windows-ci-loopback",
            "capabilities": ["chat.text", "chat.ack"],
            "challenge_only": False,
        }
        peer_socket.sendto(encode_packet(hello, TEST_SECRET),
                          ("127.0.0.1", SERVER_UDP_PORT))
        deadline = time.monotonic() + 12
        received_ack = False
        answered_challenge = False
        while time.monotonic() < deadline and not answered_challenge:
            try:
                raw, address = peer_socket.recvfrom(4096)
            except socket.timeout:
                continue
            packet = decode_packet(raw, TEST_SECRET)
            if packet.get("type") == "peer.ack" and packet.get("reply_nonce") == hello["nonce"]:
                received_ack = True
            elif packet.get("type") == "peer.hello" and packet.get("challenge_only") is True:
                challenge_reply = {
                    "type": "peer.ack",
                    "sender_peer_id": peer_id,
                    "sender_peer_type": "android",
                    "service_id": peer_id,
                    "reply_nonce": packet["nonce"],
                    "listen_port": PEER_UDP_PORT,
                }
                peer_socket.sendto(encode_packet(challenge_reply, TEST_SECRET), address)
                answered_challenge = True
        self.assertTrue(received_ack, "server2.py did not return peer.ack for HELLO")
        self.assertTrue(answered_challenge, "server2.py did not issue a reverse nonce challenge")
        db_path = log_path.parent / "code" / "chat_dedup.sqlite3"
        deadline = time.monotonic() + 10
        while time.monotonic() < deadline:
            if db_path.exists():
                try:
                    connection = sqlite3.connect(str(db_path), timeout=1)
                    try:
                        row = connection.execute(
                            "SELECT status FROM lan_peers WHERE receiver_scope=? AND peer_id=?",
                            ("server2", peer_id)).fetchone()
                    finally:
                        connection.close()
                    if row and row[0] == "active":
                        return
                except sqlite3.Error:
                    pass
            time.sleep(0.2)
        self.fail("nonce-bound peer endpoint did not become active. Log:\n{}".format(
            log_path.read_text(encoding="utf-8", errors="replace")))

    def test_server2_starts_handshakes_and_releases_udp_on_ctrl_break(self):
        self._assert_ports_available()
        with tempfile.TemporaryDirectory(prefix="server2-windows-ci-") as temp:
            workdir = Path(temp)
            code_dir = workdir / "code"
            data_dir = workdir / "data"
            code_dir.mkdir()
            data_dir.mkdir()
            for name in ("server2.py", "build_identity.py", "lan_p2p_core.py", "lan_p2p_network_paths.py"):
                shutil.copy2(ROOT / name, code_dir / name)
            log_path = workdir / "server2.log"
            env = os.environ.copy()
            env.update({
                "PYTHONUNBUFFERED": "1",
                "DF_RESCUE_SECRET": TEST_SECRET,
                "DF_CONTROL_AUTH": "1",
                "DF_HTTP_PORT": str(SERVER_PORT),
                "DF_HEALTH_PORT": str(HEALTH_PORT),
                "DF_UDP_LISTEN_PORT": str(SERVER_UDP_PORT),
            })
            with log_path.open("w", encoding="utf-8") as log:
                process = subprocess.Popen(
                    [sys.executable, "-u", str(code_dir / "server2.py")],
                    cwd=str(data_dir), env=env, stdout=log, stderr=subprocess.STDOUT,
                    creationflags=subprocess.CREATE_NEW_PROCESS_GROUP)
                try:
                    health = self._wait_ready(process, log_path)
                    self.assertTrue(health["dispatcher_ready"])
                    self.assertEqual(health["port"], HEALTH_PORT)

                    # The business HTTP listener must dispatch accepted sockets,
                    # independently of the dedicated health listener.
                    request = Request(
                        "http://127.0.0.1:{}/".format(SERVER_PORT),
                        method="OPTIONS")
                    with urlopen(request, timeout=3) as response:
                        self.assertEqual(200, response.status)
                        self.assertIn("GET", response.headers.get("Access-Control-Allow-Methods", ""))

                    self.assertTrue((data_dir / "track_history.db").is_file())
                    self.assertTrue((data_dir / "uploads" / "logs").is_dir())
                    self.assertTrue((data_dir / "uploads" / "media").is_dir())
                    self.assertTrue((code_dir / "chat_dedup.sqlite3").is_file())
                    self.assertFalse((data_dir / "chat_dedup.sqlite3").exists())
                    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as peer:
                        peer.bind(("127.0.0.1", PEER_UDP_PORT))
                        peer.settimeout(0.5)
                        self._complete_peer_handshake(peer, log_path)

                    process.send_signal(signal.CTRL_BREAK_EVENT)
                    try:
                        exit_code = process.wait(timeout=12)
                    except subprocess.TimeoutExpired:
                        self.fail("server2.py did not exit after CTRL_BREAK_EVENT. Log:\n{}".format(
                            log_path.read_text(encoding="utf-8", errors="replace")))
                    self.assertIsNotNone(exit_code)
                    self.assertEqual(process.poll(), exit_code)

                    # Process exit must release the actual service UDP listener.
                    deadline = time.monotonic() + 5
                    last_error = None
                    while time.monotonic() < deadline:
                        probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
                        try:
                            probe.bind(("0.0.0.0", SERVER_UDP_PORT))
                            return
                        except OSError as exc:
                            last_error = exc
                            time.sleep(0.2)
                        finally:
                            probe.close()
                    self.fail("UDP {} was not released after graceful exit: {}. Log:\n{}".format(
                        SERVER_UDP_PORT, last_error,
                        log_path.read_text(encoding="utf-8", errors="replace")))
                finally:
                    if process.poll() is None:
                        process.kill()
                        process.wait(timeout=5)


if __name__ == "__main__":
    unittest.main()
