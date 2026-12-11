"""Isolated subprocess smoke tests for chat.py and rescue2.py listeners.

The test uses temporary SQLite/log paths and non-production ports. It never
connects to the default server2 endpoint and never binds production ports.
"""
import json
import os
import socket
import subprocess
import sys
import tempfile
import time
import unittest
import urllib.request
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]


def _free_port(kind=socket.SOCK_STREAM):
    sock = socket.socket(socket.AF_INET, kind)
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]
    sock.close()
    return port


def _wait_http(url, process, timeout=12):
    deadline = time.monotonic() + timeout
    last_error = None
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise AssertionError("listener process exited early: {}".format(process.returncode))
        try:
            with urllib.request.urlopen(url, timeout=0.5) as response:
                return response.status, response.read()
        except Exception as exc:
            last_error = exc
            time.sleep(0.1)
    raise AssertionError("HTTP listener did not become ready: {}".format(last_error))


class Stage0ListenerIsolationTests(unittest.TestCase):
    def test_core_peer_challenge_accepts_configured_isolated_udp_ports(self):
        with tempfile.TemporaryDirectory(prefix="df-stage0-core-") as tmp:
            port = _free_port(socket.SOCK_DGRAM)
            env = os.environ.copy()
            env["PYTHONPATH"] = str(ROOT)
            env["DF_LAN_PEER_UDP_PORTS"] = str(port)
            script = """
import sys
from pathlib import Path
import lan_p2p_core as core
db = str(Path(sys.argv[1]) / "peer.sqlite3")
port = int(sys.argv[2])
assert core.LAN_CHAT_DISCOVERY_PORTS == (port,)
assert core.is_supported_peer_udp_port(port)
assert not core.is_supported_peer_udp_port(8888)
assert core.remember_peer_challenge(
    db, "harness", "nonce-1", "peer-custom", "127.0.0.1", port, ttl_seconds=30)
assert core.complete_peer_challenge(
    db, "harness", "nonce-1", "peer-custom", "127.0.0.1", port,
    peer_type="chat.py", service_id="harness-service")
"""
            result = subprocess.run(
                [sys.executable, "-c", script, tmp, str(port)],
                cwd=tmp, env=env, capture_output=True, text=True, timeout=10)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    @unittest.skipUnless(os.name == "posix", "POSIX signal semantics required")
    def test_chat_and_rescue_listeners_use_only_isolated_ports_and_databases(self):
        with tempfile.TemporaryDirectory(prefix="df-stage0-listeners-") as tmp:
            work = Path(tmp)
            chat_web = _free_port()
            chat_udp = _free_port(socket.SOCK_DGRAM)
            rescue_http = _free_port()
            rescue_udp = _free_port(socket.SOCK_DGRAM)
            chat_db = work / "chat.sqlite3"
            rescue_db = work / "rescue.sqlite3"
            common_ports = "{},{}".format(chat_udp, rescue_udp)

            chat_env = os.environ.copy()
            chat_env.update({
                "PYTHONPATH": str(ROOT),
                "DF_CHAT_MODE": "standalone",
                "DF_CHAT_WEB_PORT": str(chat_web),
                "DF_CHAT_UDP_LISTEN_PORT": str(chat_udp),
                "DF_CHAT_UDP_DEVICE_PORT": str(_free_port(socket.SOCK_DGRAM)),
                "DF_CHAT_DB_PATH": str(chat_db),
                "DF_LAN_PEER_UDP_PORTS": common_ports,
                "PYTHONUNBUFFERED": "1",
            })
            rescue_env = os.environ.copy()
            rescue_env.update({
                "PYTHONPATH": str(ROOT),
                "DF_RESCUE_HEADLESS": "1",
                "DF_RESCUE_LOG_PORT": str(rescue_http),
                "DF_RESCUE_UDP_LISTEN_PORT": str(rescue_udp),
                "DF_RESCUE_UDP_DEVICE_PORT": str(_free_port(socket.SOCK_DGRAM)),
                "DF_RESCUE_DB_PATH": str(rescue_db),
                "DF_RESCUE_DIAG_LOG_PATH": str(work / "rescue-runtime.log"),
                "DF_LAN_PEER_UDP_PORTS": common_ports,
                "PYTHONUNBUFFERED": "1",
            })

            protected_db_state = {}
            for name in ("chat_history.sqlite3", "chat_dedup.sqlite3"):
                path = ROOT / name
                protected_db_state[name] = path.read_bytes() if path.exists() else None

            chat_log = (work / "chat.log").open("w+")
            rescue_log = (work / "rescue.log").open("w+")
            processes = []
            try:
                chat_proc = subprocess.Popen(
                    [sys.executable, str(ROOT / "chat.py")], cwd=work,
                    env=chat_env, stdout=chat_log, stderr=subprocess.STDOUT)
                processes.append(chat_proc)
                status, body = _wait_http(
                    "http://127.0.0.1:{}/health".format(chat_web), chat_proc)
                health = json.loads(body.decode("utf-8"))
                self.assertEqual(status, 200)
                self.assertTrue(health.get("alive"))
                self.assertTrue(health.get("ready"))
                self.assertFalse(health.get("proxy_mode"))

                rescue_proc = subprocess.Popen(
                    [sys.executable, str(ROOT / "rescue2.py")], cwd=work,
                    env=rescue_env, stdout=rescue_log, stderr=subprocess.STDOUT)
                processes.append(rescue_proc)
                deadline = time.monotonic() + 12
                while time.monotonic() < deadline:
                    if rescue_proc.poll() is not None:
                        raise AssertionError("rescue2 exited early: {}".format(rescue_proc.returncode))
                    try:
                        with socket.create_connection(("127.0.0.1", rescue_http), timeout=0.2):
                            break
                    except OSError:
                        time.sleep(0.1)
                else:
                    raise AssertionError("rescue2 HTTP log listener did not become ready")

                self.assertTrue(chat_db.exists())
                self.assertTrue(rescue_db.exists())
                self.assertEqual(chat_db.parent, work)
                self.assertEqual(rescue_db.parent, work)
                for name, original in protected_db_state.items():
                    path = ROOT / name
                    current = path.read_bytes() if path.exists() else None
                    self.assertEqual(current, original,
                                     "isolated listener modified repository database {}".format(name))
            finally:
                for process in reversed(processes):
                    if process.poll() is None:
                        process.terminate()
                        try:
                            process.wait(timeout=5)
                        except subprocess.TimeoutExpired:
                            process.kill()
                            process.wait(timeout=5)
                chat_log.close()
                rescue_log.close()


if __name__ == "__main__":
    unittest.main()
