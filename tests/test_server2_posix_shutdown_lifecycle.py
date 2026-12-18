"""POSIX subprocess shutdown and resource-release gates for isolated server2.py."""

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
from urllib.request import urlopen


ROOT = Path(__file__).resolve().parents[1]
TEST_SECRET = "stage0-posix-shutdown-secret"


def _reserve_ports():
    reservations = []
    ports = []
    try:
        for sock_type in (socket.SOCK_STREAM, socket.SOCK_STREAM,
                          socket.SOCK_DGRAM, socket.SOCK_DGRAM):
            sock = socket.socket(socket.AF_INET, sock_type)
            sock.bind(("0.0.0.0", 0))
            reservations.append(sock)
            ports.append(sock.getsockname()[1])
        return tuple(ports)
    finally:
        for sock in reservations:
            sock.close()


def _wait_ready(process, health_port, log_path, timeout=30):
    deadline = time.monotonic() + timeout
    last_error = "health endpoint has not responded"
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise AssertionError(
                "server2.py exited before Ready ({}). Log:\\n{}".format(
                    process.returncode,
                    log_path.read_text(encoding="utf-8", errors="replace")))
        try:
            with urlopen("http://127.0.0.1:{}/health".format(health_port),
                         timeout=0.5) as response:
                payload = json.loads(response.read().decode("utf-8"))
            if (payload.get("ready")
                    and payload.get("udp_status") == "listening"
                    and payload.get("dispatcher_ready")):
                return payload
            last_error = "health not ready: {!r}".format(payload)
        except Exception as exc:
            last_error = str(exc)
        time.sleep(0.1)
    raise AssertionError(
        "server2.py did not become Ready: {}. Log:\\n{}".format(
            last_error, log_path.read_text(encoding="utf-8", errors="replace")))


def _assert_tcp_bound(port):
    probe = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    try:
        try:
            probe.bind(("0.0.0.0", port))
        except OSError:
            return
        raise AssertionError("TCP port {} was unexpectedly available before shutdown".format(port))
    finally:
        probe.close()


def _assert_udp_bound(port):
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        try:
            probe.bind(("0.0.0.0", port))
        except OSError:
            return
        raise AssertionError("UDP port {} was unexpectedly available before shutdown".format(port))
    finally:
        probe.close()


def _wait_ports_released(tcp_ports, udp_ports, timeout=8):
    deadline = time.monotonic() + timeout
    last_error = None
    while time.monotonic() < deadline:
        probes = []
        current_port = ("TCP", None)
        try:
            for port in tcp_ports:
                current_port = ("TCP", port)
                sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
                # The health probe actively closes its HTTP connection; SO_REUSEADDR
                # lets the post-shutdown bind check ignore that harmless TIME_WAIT
                # while still rejecting a live listener.
                sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
                probes.append(sock)
                sock.bind(("0.0.0.0", port))
            for port in udp_ports:
                current_port = ("UDP", port)
                sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
                probes.append(sock)
                sock.bind(("0.0.0.0", port))
            return
        except OSError as exc:
            last_error = (current_port, exc)
            time.sleep(0.1)
        finally:
            for sock in probes:
                sock.close()
    raise AssertionError("listener ports were not released after shutdown: {}".format(last_error))


@unittest.skipUnless(os.name == "posix", "POSIX SIGTERM/SIGINT subprocess gate")
class Server2PosixShutdownLifecycleTests(unittest.TestCase):
    def _run_signal_case(self, process_signal, expected_exit):
        with tempfile.TemporaryDirectory(prefix="df-stage0-posix-shutdown-") as temp:
            root = Path(temp)
            code_dir = root / "code"
            data_dir = root / "data"
            code_dir.mkdir()
            data_dir.mkdir()
            for name in ("server2.py", "build_identity.py",
                         "lan_p2p_core.py", "lan_p2p_network_paths.py"):
                shutil.copy2(ROOT / name, code_dir / name)

            http_port, health_port, udp_port, device_udp_port = _reserve_ports()
            env = os.environ.copy()
            env.update({
                "PYTHONPATH": str(code_dir),
                "PYTHONUNBUFFERED": "1",
                "PYTHONUTF8": "1",
                "PYTHONIOENCODING": "utf-8",
                "DF_HTTP_PORT": str(http_port),
                "DF_HEALTH_PORT": str(health_port),
                "DF_UDP_LISTEN_PORT": str(udp_port),
                "DF_DEVICE_UDP_PORT": str(device_udp_port),
                "DF_LAN_PEER_UDP_PORTS": "{},{}".format(udp_port, device_udp_port),
                "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
                "DF_CONTROL_TOKEN": TEST_SECRET,
                "DF_RESCUE_SECRET": TEST_SECRET,
                "DF_CONTROL_AUTH": "1",
            })
            log_path = root / "server2.log"
            with log_path.open("w+", encoding="utf-8") as log:
                process = subprocess.Popen(
                    [sys.executable, "-u", str(code_dir / "server2.py")],
                    cwd=data_dir, env=env, stdout=log, stderr=subprocess.STDOUT)
                try:
                    health = _wait_ready(process, health_port, log_path)
                    self.assertTrue(health.get("ready"))
                    _assert_tcp_bound(http_port)
                    _assert_tcp_bound(health_port)
                    _assert_udp_bound(udp_port)

                    process.send_signal(process_signal)
                    return_code = process.wait(timeout=15)
                    self.assertEqual(expected_exit, return_code)

                    _wait_ports_released((http_port, health_port), (udp_port,))

                    for database in (code_dir / "chat_dedup.sqlite3",
                                     data_dir / "track_history.db"):
                        if database.exists():
                            connection = sqlite3.connect(str(database), timeout=3)
                            try:
                                self.assertEqual(
                                    "ok", connection.execute(
                                        "PRAGMA integrity_check").fetchone()[0],
                                    "SQLite integrity failed after {}: {}".format(
                                        process_signal, database))
                            finally:
                                connection.close()
                finally:
                    if process.poll() is None:
                        process.kill()
                        process.wait(timeout=5)

    def test_sigterm_stops_server_and_releases_all_listener_ports(self):
        self._run_signal_case(signal.SIGTERM, 128 + int(signal.SIGTERM))

    def test_sigint_stops_server_and_releases_all_listener_ports(self):
        self._run_signal_case(signal.SIGINT, 128 + int(signal.SIGINT))


if __name__ == "__main__":
    unittest.main()
