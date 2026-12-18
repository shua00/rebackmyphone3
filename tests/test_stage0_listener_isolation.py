"""Isolated subprocess smoke tests for chat.py and rescue2.py listeners.

The test uses temporary SQLite/log paths and non-production ports. It never
connects to the default server2 endpoint and never binds production ports.
"""
import json
import os
import socket
import sqlite3
import subprocess
import shutil
import sys
import tempfile
import time
import unittest
import urllib.request
from pathlib import Path
from unittest import mock

from lan_p2p_core import configure_udp_listener_socket, load_pending_outgoing_for_peer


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


def _wait_json_ready(url, process, timeout=15):
    deadline = time.monotonic() + timeout
    last_error = None
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise AssertionError("listener process exited early: {}".format(process.returncode))
        try:
            with urllib.request.urlopen(url, timeout=0.5) as response:
                payload = json.loads(response.read().decode("utf-8"))
                if response.status == 200 and payload.get("ready"):
                    return payload
                last_error = payload
        except Exception as exc:
            last_error = exc
        time.sleep(0.1)
    raise AssertionError("JSON listener did not become ready: {}".format(last_error))


def _wait_udp_bound(port, process, timeout=12):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise AssertionError("listener process exited early: {}".format(process.returncode))
        probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            probe.bind(("0.0.0.0", port))
            probe.close()
        except OSError:
            probe.close()
            return
        time.sleep(0.1)
    raise AssertionError("UDP listener did not bind port {}".format(port))


def _wait_active_peer_routes(database, scope, expected, timeout=12):
    deadline = time.monotonic() + timeout
    last_rows = []
    while time.monotonic() < deadline:
        try:
            connection = sqlite3.connect(database, timeout=1)
            try:
                last_rows = connection.execute(
                    "SELECT peer_type,endpoint_ip,endpoint_port,status "
                    "FROM lan_peers WHERE receiver_scope=?", (scope,)).fetchall()
            finally:
                connection.close()
            active = {
                peer_type: (endpoint_ip, endpoint_port)
                for peer_type, endpoint_ip, endpoint_port, status in last_rows
                if status == "active"
            }
            if all(active.get(peer_type) == endpoint
                   for peer_type, endpoint in expected.items()):
                return active
        except sqlite3.Error:
            pass
        time.sleep(0.1)
    raise AssertionError(
        "peer routes did not become active for {}: expected={} actual={}".format(
            scope, expected, last_rows))


class Stage0ListenerIsolationTests(unittest.TestCase):
    def test_windows_udp_listener_disables_icmp_connection_reset(self):
        class FakeSocket:
            def fileno(self):
                return 123

        fake_wsa_ioctl = mock.Mock(return_value=0)
        fake_ws2_32 = mock.Mock(WSAIoctl=fake_wsa_ioctl)
        fake_ws2_32.WSAGetLastError.return_value = 0
        with mock.patch("lan_p2p_core.os.name", "nt"), \
             mock.patch("lan_p2p_core.socket.SIO_UDP_CONNRESET", 0x9800000C, create=True), \
             mock.patch("lan_p2p_core.ctypes.WinDLL", return_value=fake_ws2_32, create=True):
            self.assertTrue(configure_udp_listener_socket(FakeSocket()))
        self.assertEqual(123, fake_wsa_ioctl.call_args.args[0])
        self.assertEqual(0x9800000C, fake_wsa_ioctl.call_args.args[1])
        disabled = fake_wsa_ioctl.call_args.args[2]
        self.assertEqual(0, __import__("ctypes").cast(
            disabled, __import__("ctypes").POINTER(__import__("ctypes").c_ulong)).contents.value)
        self.assertEqual(__import__("ctypes").sizeof(__import__("ctypes").c_ulong),
                         fake_wsa_ioctl.call_args.args[3])

    def test_non_windows_udp_listener_configuration_is_unchanged(self):
        class FakeSocket:
            pass

        with mock.patch("lan_p2p_core.os.name", "posix"):
            self.assertFalse(configure_udp_listener_socket(FakeSocket()))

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

    def test_explicit_discovery_targets_are_exclusive_across_chat_send_paths(self):
        with tempfile.TemporaryDirectory(prefix="df-stage0-broadcast-") as tmp:
            env = os.environ.copy()
            env.update({
                "PYTHONPATH": str(ROOT),
                "DF_CHAT_DB_PATH": str(Path(tmp) / "chat.sqlite3"),
                "DF_CHAT_MODE": "standalone",
                "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
                "DF_LAN_PEER_UDP_PORTS": "18887,18888",
            })
            script = """
import ast
from pathlib import Path
import chat
assert chat.get_peer_discovery_targets() == ("127.0.0.1",)
tree = ast.parse(Path(chat.__file__).read_text(encoding="utf-8"))
functions = {
    node.name: node for node in tree.body if isinstance(node, ast.FunctionDef)
}
for name in ("broadcast_chat_message", "send_chat_v2", "udp_listener"):
    calls = {
        node.func.id for node in ast.walk(functions[name])
        if isinstance(node, ast.Call) and isinstance(node.func, ast.Name)
    }
    assert "get_peer_discovery_targets" in calls, name
"""
            result = subprocess.run(
                [sys.executable, "-c", script], cwd=tmp, env=env,
                capture_output=True, text=True, timeout=10)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_server2_chat_and_rescue_listeners_use_only_isolated_ports_and_databases(self):
        with tempfile.TemporaryDirectory(prefix="df-stage0-listeners-") as tmp:
            work = Path(tmp)
            code_dir = work / "code"
            data_dir = work / "data"
            code_dir.mkdir()
            data_dir.mkdir()
            for name in ("server2.py", "chat.py", "rescue2.py", "build_identity.py",
                         "lan_p2p_core.py", "lan_p2p_network_paths.py"):
                shutil.copy2(ROOT / name, code_dir / name)

            server_http = _free_port()
            server_health = _free_port()
            server_udp = _free_port(socket.SOCK_DGRAM)
            server_device_udp = _free_port(socket.SOCK_DGRAM)
            chat_web = _free_port()
            chat_udp = _free_port(socket.SOCK_DGRAM)
            chat_device_udp = _free_port(socket.SOCK_DGRAM)
            rescue_http = _free_port()
            rescue_udp = _free_port(socket.SOCK_DGRAM)
            rescue_device_udp = _free_port(socket.SOCK_DGRAM)
            chat_db = work / "chat.sqlite3"
            rescue_db = work / "rescue.sqlite3"
            common_ports = ",".join(str(port) for port in (
                server_udp, server_device_udp, chat_udp, chat_device_udp,
                rescue_udp, rescue_device_udp))
            python_path = str(code_dir)

            server_env = os.environ.copy()
            server_env.update({
                "PYTHONPATH": python_path,
                "DF_HTTP_PORT": str(server_http),
                "DF_HEALTH_PORT": str(server_health),
                "DF_UDP_LISTEN_PORT": str(server_udp),
                "DF_DEVICE_UDP_PORT": str(server_device_udp),
                "DF_LAN_PEER_UDP_PORTS": common_ports,
                "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
                "DF_CONTROL_TOKEN": "stage0-isolated-test-token",
                "PYTHONUNBUFFERED": "1",
                "PYTHONIOENCODING": "utf-8",
            })
            chat_env = os.environ.copy()
            chat_env.update({
                "PYTHONPATH": python_path,
                "DF_CHAT_MODE": "standalone",
                "DF_CHAT_SERVER2_URL": "http://127.0.0.1:{}".format(server_http),
                "DF_CHAT_HEALTH_URL": "http://127.0.0.1:{}/health".format(server_health),
                "DF_CHAT_WEB_PORT": str(chat_web),
                "DF_CHAT_UDP_LISTEN_PORT": str(chat_udp),
                "DF_CHAT_UDP_DEVICE_PORT": str(chat_device_udp),
                "DF_CHAT_DB_PATH": str(chat_db),
                "DF_LAN_PEER_UDP_PORTS": common_ports,
                "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
                "PYTHONUNBUFFERED": "1",
                "PYTHONIOENCODING": "utf-8",
            })
            rescue_env = os.environ.copy()
            rescue_env.update({
                "PYTHONPATH": python_path,
                "DF_RESCUE_HEADLESS": "1",
                "DF_RESCUE_LOG_PORT": str(rescue_http),
                "DF_RESCUE_UDP_LISTEN_PORT": str(rescue_udp),
                "DF_RESCUE_UDP_DEVICE_PORT": str(rescue_device_udp),
                "DF_RESCUE_DB_PATH": str(rescue_db),
                "DF_RESCUE_DIAG_LOG_PATH": str(work / "rescue-runtime.log"),
                "DF_LAN_PEER_UDP_PORTS": common_ports,
                "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
                "PYTHONUNBUFFERED": "1",
                "PYTHONIOENCODING": "utf-8",
            })

            protected_db_state = {}
            for name in ("chat_history.sqlite3", "chat_dedup.sqlite3"):
                path = ROOT / name
                protected_db_state[name] = path.read_bytes() if path.exists() else None

            server_log = (work / "server2.log").open("w+")
            chat_log = (work / "chat.log").open("w+")
            rescue_log = (work / "rescue.log").open("w+")
            processes = []
            try:
                server_proc = subprocess.Popen(
                    [sys.executable, str(code_dir / "server2.py")], cwd=data_dir,
                    env=server_env, stdout=server_log, stderr=subprocess.STDOUT)
                processes.append(server_proc)
                server_health_body = _wait_http(
                    "http://127.0.0.1:{}/health".format(server_health), server_proc, timeout=20)
                self.assertEqual(200, server_health_body[0])
                server_health_json = json.loads(server_health_body[1].decode("utf-8"))
                self.assertTrue(server_health_json.get("ready"))

                chat_proc = subprocess.Popen(
                    [sys.executable, str(code_dir / "chat.py")], cwd=work,
                    env=chat_env, stdout=chat_log, stderr=subprocess.STDOUT)
                processes.append(chat_proc)
                try:
                    chat_health = _wait_json_ready(
                        "http://127.0.0.1:{}/health".format(chat_web), chat_proc)
                except AssertionError as exc:
                    chat_log.flush()
                    chat_log.seek(0)
                    self.fail("{}\\nchat.py process log:\\n{}".format(exc, chat_log.read()))
                self.assertTrue(chat_health.get("alive"))
                self.assertFalse(chat_health.get("proxy_mode"))

                rescue_proc = subprocess.Popen(
                    [sys.executable, str(code_dir / "rescue2.py")], cwd=work,
                    env=rescue_env, stdout=rescue_log, stderr=subprocess.STDOUT)
                processes.append(rescue_proc)
                deadline = time.monotonic() + 15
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

                for port, process in (
                    (server_udp, server_proc), (chat_udp, chat_proc), (rescue_udp, rescue_proc)):
                    _wait_udp_bound(port, process)

                try:
                    _wait_active_peer_routes(
                        code_dir / "chat_dedup.sqlite3", "server2",
                        {"chat.py": ("127.0.0.1", chat_udp),
                         "rescue2": ("127.0.0.1", rescue_udp)})
                except AssertionError as exc:
                    diagnostics = []
                    for label, log_handle in (
                            ("server2", server_log), ("chat.py", chat_log),
                            ("rescue2", rescue_log)):
                        log_handle.flush()
                        log_handle.seek(0)
                        diagnostics.append("[{}]\\n{}".format(label, log_handle.read()))
                    self.fail("{}\\n\\n{}".format(exc, "\\n\\n".join(diagnostics)))
                _wait_active_peer_routes(
                    chat_db, "chat.py",
                    {"server2": ("127.0.0.1", server_udp),
                     "rescue2": ("127.0.0.1", rescue_udp)})
                _wait_active_peer_routes(
                    rescue_db, "rescue2",
                    {"server2": ("127.0.0.1", server_udp),
                     "chat.py": ("127.0.0.1", chat_udp)})

                # Create a durable partial-delivery message, then restart the sender
                # while rescue2 is offline and its fixed recipient remains unacked.
                rescue_proc.terminate()
                rescue_proc.wait(timeout=8)
                sender_restart_body = "stage0-sender-restart-{}".format(time.time_ns())
                sender_restart_request = urllib.request.Request(
                    "http://127.0.0.1:{}/send".format(chat_web),
                    data=json.dumps({"sender": "Stage0Harness",
                                     "content": sender_restart_body}).encode("utf-8"),
                    headers={"Content-Type": "application/json"},
                    method="POST")
                with urllib.request.urlopen(sender_restart_request, timeout=5) as response:
                    self.assertEqual(200, response.status)

                partial_deadline = time.monotonic() + 25
                partial_state = {}
                while time.monotonic() < partial_deadline:
                    # chat.py now uses the same bounded GROUPCAST window as server2.
                    # Let the durable window settle before asserting the partial Outbox state.
                    load_pending_outgoing_for_peer(chat_db, "chat.py", "rescue2")
                    connection = sqlite3.connect(code_dir / "chat_dedup.sqlite3", timeout=1)
                    try:
                        server_received = connection.execute(
                            "SELECT COUNT(*) FROM received_chat_messages "
                            "WHERE receiver_scope='server2' AND content=?",
                            (sender_restart_body,)).fetchone()
                    finally:
                        connection.close()
                    connection = sqlite3.connect(chat_db, timeout=1)
                    try:
                        outbox = connection.execute(
                            "SELECT message_id,state,delivery_deadline_ms FROM lan_outbox "
                            "WHERE sender_scope='chat.py' AND body=?",
                            (sender_restart_body,)).fetchone()
                        targets = (connection.execute(
                            "SELECT p.peer_type,t.status FROM lan_outbox_targets t "
                            "LEFT JOIN lan_peers p ON p.receiver_scope='chat.py' AND p.peer_id=t.peer_id "
                            "WHERE t.message_id=? ORDER BY p.peer_type",
                            (outbox[0],)).fetchall() if outbox else [])
                    finally:
                        connection.close()
                    partial_state = {
                        "server2_received": bool(server_received and server_received[0] == 1),
                        "outbox_state": outbox[1] if outbox else None,
                        "discovery_deadline_ms": outbox[2] if outbox else None,
                        "targets": targets,
                    }
                    if (partial_state["server2_received"]
                            and partial_state["outbox_state"] in ("partial", "pending")
                            and len(targets) == 2
                            and sorted(status for _, status in targets) == ["acked", "sent"]):
                        break
                    time.sleep(0.1)
                else:
                    self.fail("sender restart precondition was not reached: {}".format(partial_state))

                chat_proc.terminate()
                chat_proc.wait(timeout=8)
                chat_proc = subprocess.Popen(
                    [sys.executable, str(code_dir / "chat.py")], cwd=work,
                    env=chat_env, stdout=chat_log, stderr=subprocess.STDOUT)
                processes.append(chat_proc)
                restarted_chat_health = _wait_json_ready(
                    "http://127.0.0.1:{}/health".format(chat_web), chat_proc)
                self.assertTrue(restarted_chat_health.get("alive"))
                self.assertFalse(restarted_chat_health.get("proxy_mode"))
                _wait_udp_bound(chat_udp, chat_proc)
                _wait_active_peer_routes(
                    chat_db, "chat.py", {"server2": ("127.0.0.1", server_udp)})

                rescue_proc = subprocess.Popen(
                    [sys.executable, str(code_dir / "rescue2.py")], cwd=work,
                    env=rescue_env, stdout=rescue_log, stderr=subprocess.STDOUT)
                processes.append(rescue_proc)
                deadline = time.monotonic() + 15
                while time.monotonic() < deadline:
                    if rescue_proc.poll() is not None:
                        raise AssertionError("rescue2 exited early after sender restart: {}".format(
                            rescue_proc.returncode))
                    try:
                        with socket.create_connection(("127.0.0.1", rescue_http), timeout=0.2):
                            break
                    except OSError:
                        time.sleep(0.1)
                else:
                    raise AssertionError("rescue2 listener did not return after sender restart")
                _wait_udp_bound(rescue_udp, rescue_proc)
                _wait_active_peer_routes(
                    chat_db, "chat.py", {"rescue2": ("127.0.0.1", rescue_udp)})

                sender_recovery_deadline = time.monotonic() + 12
                sender_recovery_complete = False
                while time.monotonic() < sender_recovery_deadline:
                    connection = sqlite3.connect(rescue_db, timeout=1)
                    try:
                        received = connection.execute(
                            "SELECT COUNT(*) FROM received_chat_messages "
                            "WHERE receiver_scope='rescue2' AND content=?",
                            (sender_restart_body,)).fetchone()
                    finally:
                        connection.close()
                    connection = sqlite3.connect(chat_db, timeout=1)
                    try:
                        outbox = connection.execute(
                            "SELECT message_id,state FROM lan_outbox "
                            "WHERE sender_scope='chat.py' AND body=?",
                            (sender_restart_body,)).fetchone()
                        targets = (connection.execute(
                            "SELECT status FROM lan_outbox_targets WHERE message_id=?",
                            (outbox[0],)).fetchall() if outbox else [])
                    finally:
                        connection.close()
                    if (received and received[0] == 1 and outbox
                            and outbox[1] == "delivered" and len(targets) == 2
                            and all(row[0] == "acked" for row in targets)):
                        sender_recovery_complete = True
                        break
                    time.sleep(0.1)
                self.assertTrue(sender_recovery_complete,
                                "sender outbox did not auto-recover after chat.py restart")

                # Exercise a real chat.py HTTP send through all three live UDP peers.
                message_body = "stage0-three-process-{}".format(time.time_ns())
                request = urllib.request.Request(
                    "http://127.0.0.1:{}/send".format(chat_web),
                    data=json.dumps({"sender": "Stage0Harness", "content": message_body}).encode("utf-8"),
                    headers={"Content-Type": "application/json"},
                    method="POST")
                with urllib.request.urlopen(request, timeout=5) as response:
                    self.assertEqual(200, response.status)
                    self.assertEqual("ok", json.loads(response.read().decode("utf-8"))["status"])

                delivery_deadline = time.monotonic() + 20
                delivery_state = {}
                while time.monotonic() < delivery_deadline:
                    # GROUPCAST remains discovery-pending until its first bounded
                    # admission window closes, even when every known peer ACKed.
                    load_pending_outgoing_for_peer(chat_db, "chat.py", "server2")
                    load_pending_outgoing_for_peer(chat_db, "chat.py", "rescue2")
                    delivery_state = {}
                    for database, scope in (
                            (code_dir / "chat_dedup.sqlite3", "server2"),
                            (rescue_db, "rescue2")):
                        connection = sqlite3.connect(database, timeout=1)
                        try:
                            row = connection.execute(
                                "SELECT COUNT(*) FROM received_chat_messages "
                                "WHERE receiver_scope=? AND content=?",
                                (scope, message_body)).fetchone()
                            delivery_state[scope] = bool(row and row[0] == 1)
                        finally:
                            connection.close()

                    connection = sqlite3.connect(chat_db, timeout=1)
                    try:
                        outbox = connection.execute(
                            "SELECT message_id,state FROM lan_outbox "
                            "WHERE sender_scope='chat.py' AND body=?",
                            (message_body,)).fetchone()
                        if outbox:
                            targets = connection.execute(
                                "SELECT peer_id,status FROM lan_outbox_targets "
                                "WHERE message_id=? ORDER BY peer_id",
                                (outbox[0],)).fetchall()
                        else:
                            targets = []
                        delivery_state["outbox_state"] = outbox[1] if outbox else None
                        delivery_state["targets"] = targets
                    finally:
                        connection.close()

                    if (delivery_state.get("server2") and delivery_state.get("rescue2")
                            and delivery_state.get("outbox_state") == "delivered"
                            and len(delivery_state.get("targets", [])) == 2
                            and all(status == "acked" for _, status in delivery_state["targets"])):
                        break
                    time.sleep(0.1)
                else:
                    self.fail("three-process chat delivery/ACK did not close: {}".format(delivery_state))

                # Take rescue2 offline after it was a fixed recipient. The outbox must
                # retain that target and deliver automatically after the same peer returns.
                rescue_proc.terminate()
                rescue_proc.wait(timeout=8)
                recovery_body = "stage0-listener-restart-{}".format(time.time_ns())
                recovery_request = urllib.request.Request(
                    "http://127.0.0.1:{}/send".format(chat_web),
                    data=json.dumps({"sender": "Stage0Harness", "content": recovery_body}).encode("utf-8"),
                    headers={"Content-Type": "application/json"},
                    method="POST")
                with urllib.request.urlopen(recovery_request, timeout=5) as response:
                    self.assertEqual(200, response.status)

                pending_deadline = time.monotonic() + 20
                pending_state = {}
                while time.monotonic() < pending_deadline:
                    load_pending_outgoing_for_peer(chat_db, "chat.py", "rescue2")
                    connection = sqlite3.connect(code_dir / "chat_dedup.sqlite3", timeout=1)
                    try:
                        server_row = connection.execute(
                            "SELECT COUNT(*) FROM received_chat_messages "
                            "WHERE receiver_scope='server2' AND content=?",
                            (recovery_body,)).fetchone()
                    finally:
                        connection.close()
                    connection = sqlite3.connect(chat_db, timeout=1)
                    try:
                        outbox = connection.execute(
                            "SELECT message_id,state,delivery_deadline_ms FROM lan_outbox "
                            "WHERE sender_scope='chat.py' AND body=?",
                            (recovery_body,)).fetchone()
                        targets = (connection.execute(
                            "SELECT p.peer_type,t.status FROM lan_outbox_targets t "
                            "LEFT JOIN lan_peers p ON p.receiver_scope='chat.py' AND p.peer_id=t.peer_id "
                            "WHERE t.message_id=? ORDER BY p.peer_type",
                            (outbox[0],)).fetchall() if outbox else [])
                    finally:
                        connection.close()
                    pending_state = {
                        "server2_received": bool(server_row and server_row[0] == 1),
                        "outbox_state": outbox[1] if outbox else None,
                        "discovery_deadline_ms": outbox[2] if outbox else None,
                        "targets": targets,
                    }
                    if (pending_state["server2_received"]
                            and pending_state["outbox_state"] in ("partial", "pending")
                            and len(targets) == 2
                            and sorted(status for _, status in targets) == ["acked", "sent"]):
                        break
                    time.sleep(0.1)
                else:
                    self.fail("offline rescue2 target was not retained as unacked: {}".format(pending_state))

                rescue_proc = subprocess.Popen(
                    [sys.executable, str(code_dir / "rescue2.py")], cwd=work,
                    env=rescue_env, stdout=rescue_log, stderr=subprocess.STDOUT)
                processes.append(rescue_proc)
                deadline = time.monotonic() + 15
                while time.monotonic() < deadline:
                    if rescue_proc.poll() is not None:
                        raise AssertionError("restarted rescue2 exited early: {}".format(rescue_proc.returncode))
                    try:
                        with socket.create_connection(("127.0.0.1", rescue_http), timeout=0.2):
                            break
                    except OSError:
                        time.sleep(0.1)
                else:
                    raise AssertionError("restarted rescue2 HTTP listener did not become ready")
                _wait_udp_bound(rescue_udp, rescue_proc)
                _wait_active_peer_routes(
                    chat_db, "chat.py", {"rescue2": ("127.0.0.1", rescue_udp)})
                _wait_active_peer_routes(
                    rescue_db, "rescue2",
                    {"server2": ("127.0.0.1", server_udp),
                     "chat.py": ("127.0.0.1", chat_udp)})

                recovery_deadline = time.monotonic() + 12
                recovery_complete = False
                while time.monotonic() < recovery_deadline:
                    connection = sqlite3.connect(rescue_db, timeout=1)
                    try:
                        received = connection.execute(
                            "SELECT COUNT(*) FROM received_chat_messages "
                            "WHERE receiver_scope='rescue2' AND content=?",
                            (recovery_body,)).fetchone()
                    finally:
                        connection.close()
                    connection = sqlite3.connect(chat_db, timeout=1)
                    try:
                        outbox = connection.execute(
                            "SELECT message_id,state FROM lan_outbox "
                            "WHERE sender_scope='chat.py' AND body=?",
                            (recovery_body,)).fetchone()
                        targets = (connection.execute(
                            "SELECT status FROM lan_outbox_targets WHERE message_id=?",
                            (outbox[0],)).fetchall() if outbox else [])
                    finally:
                        connection.close()
                    if (received and received[0] == 1 and outbox and outbox[1] == "delivered"
                            and len(targets) == 2 and all(row[0] == "acked" for row in targets)):
                        recovery_complete = True
                        break
                    time.sleep(0.1)
                self.assertTrue(recovery_complete,
                                "outbox did not auto-recover after rescue2 restart")

                # Restart server2 independently after both peer services have recovered.
                # Its stable identity and Outbox live in chat_dedup.sqlite3 and must survive.
                server_proc.terminate()
                server_proc.wait(timeout=8)
                server_proc = subprocess.Popen(
                    [sys.executable, str(code_dir / "server2.py")], cwd=data_dir,
                    env=server_env, stdout=server_log, stderr=subprocess.STDOUT)
                processes.append(server_proc)
                restarted_server_health = _wait_http(
                    "http://127.0.0.1:{}/health".format(server_health),
                    server_proc, timeout=20)
                self.assertEqual(200, restarted_server_health[0])
                restarted_server_json = json.loads(
                    restarted_server_health[1].decode("utf-8"))
                self.assertTrue(restarted_server_json.get("ready"))
                _wait_udp_bound(server_udp, server_proc)

                # Verify the other two independently running processes have re-established
                # authenticated routes to the restarted server2 listener.
                _wait_active_peer_routes(
                    chat_db, "chat.py", {"server2": ("127.0.0.1", server_udp)})
                _wait_active_peer_routes(
                    rescue_db, "rescue2", {"server2": ("127.0.0.1", server_udp)})

                # Exercise the reverse direction: server2 -> chat.py and rescue2.
                server_message_body = "stage0-server2-origin-{}".format(time.time_ns())
                server_message_request = urllib.request.Request(
                    "http://127.0.0.1:{}/api/control".format(server_http),
                    data=json.dumps({
                        "token": "stage0-isolated-test-token",
                        "action": "chat_msg",
                        "payload": server_message_body,
                        "target_ip": "all",
                    }).encode("utf-8"),
                    headers={"Content-Type": "application/json"},
                    method="POST")
                with urllib.request.urlopen(server_message_request, timeout=8) as response:
                    self.assertEqual(200, response.status)
                    self.assertEqual(
                        "ok", json.loads(response.read().decode("utf-8"))["status"])

                reverse_delivery_deadline = time.monotonic() + 25
                reverse_delivery_state = {}
                server_db = code_dir / "chat_dedup.sqlite3"
                while time.monotonic() < reverse_delivery_deadline:
                    load_pending_outgoing_for_peer(server_db, "server2", "chat.py")
                    load_pending_outgoing_for_peer(server_db, "server2", "rescue2")
                    reverse_delivery_state = {}
                    for database, scope in (
                            (chat_db, "chat.py"), (rescue_db, "rescue2")):
                        connection = sqlite3.connect(database, timeout=1)
                        try:
                            row = connection.execute(
                                "SELECT COUNT(*) FROM received_chat_messages "
                                "WHERE receiver_scope=? AND content=?",
                                (scope, server_message_body)).fetchone()
                            reverse_delivery_state[scope] = bool(row and row[0] == 1)
                        finally:
                            connection.close()
                    connection = sqlite3.connect(server_db, timeout=1)
                    try:
                        outbox = connection.execute(
                            "SELECT message_id,state FROM lan_outbox "
                            "WHERE sender_scope='server2' AND body=?",
                            (server_message_body,)).fetchone()
                        targets = (connection.execute(
                            "SELECT status FROM lan_outbox_targets WHERE message_id=?",
                            (outbox[0],)).fetchall() if outbox else [])
                    finally:
                        connection.close()
                    reverse_delivery_state["outbox_state"] = outbox[1] if outbox else None
                    reverse_delivery_state["target_statuses"] = targets
                    if (reverse_delivery_state.get("chat.py")
                            and reverse_delivery_state.get("rescue2")
                            and reverse_delivery_state.get("outbox_state") == "delivered"
                            and len(targets) == 2
                            and all(row[0] == "acked" for row in targets)):
                        break
                    time.sleep(0.1)
                else:
                    self.fail(
                        "server2 reverse-direction delivery/ACK did not close: {}".format(
                            reverse_delivery_state))

                self.assertTrue((code_dir / "chat_dedup.sqlite3").exists())
                self.assertTrue((data_dir / "track_history.db").exists())
                self.assertTrue(chat_db.exists())
                self.assertTrue(rescue_db.exists())
                for path in (code_dir / "chat_dedup.sqlite3", data_dir / "track_history.db",
                             chat_db, rescue_db):
                    self.assertEqual(path.parent, code_dir if path.name == "chat_dedup.sqlite3"
                                     else data_dir if path.name == "track_history.db" else work)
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
                            process.wait(timeout=8)
                        except subprocess.TimeoutExpired:
                            process.kill()
                            process.wait(timeout=5)
                server_log.close()
                chat_log.close()
                rescue_log.close()


    @unittest.skipUnless(os.name == "posix", "POSIX process-exit behavior; Windows listener gate is separate")
    def test_server2_business_http_port_conflict_is_detected_and_state_is_observable(self):
        with tempfile.TemporaryDirectory(prefix="df-stage0-port-conflict-") as tmp:
            work = Path(tmp)
            code_dir = work / "code"
            data_dir = work / "data"
            code_dir.mkdir()
            data_dir.mkdir()
            for name in ("server2.py", "build_identity.py", "lan_p2p_core.py",
                         "lan_p2p_network_paths.py"):
                shutil.copy2(ROOT / name, code_dir / name)

            occupied = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            occupied.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            occupied.bind(("127.0.0.1", 0))
            occupied.listen(1)
            occupied_port = occupied.getsockname()[1]
            health_port = _free_port()
            udp_port = _free_port(socket.SOCK_DGRAM)
            device_udp_port = _free_port(socket.SOCK_DGRAM)
            env = os.environ.copy()
            env.update({
                "PYTHONPATH": str(code_dir),
                "PYTHONUNBUFFERED": "1",
                "PYTHONIOENCODING": "utf-8",
                "DF_HTTP_PORT": str(occupied_port),
                "DF_HEALTH_PORT": str(health_port),
                "DF_UDP_LISTEN_PORT": str(udp_port),
                "DF_DEVICE_UDP_PORT": str(device_udp_port),
                "DF_LAN_PEER_UDP_PORTS": ",".join(
                    str(port) for port in (udp_port, device_udp_port)),
                "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
                "DF_CONTROL_TOKEN": "stage0-port-conflict-token",
            })
            log_path = work / "server2-port-conflict.log"
            process = None
            try:
                with log_path.open("w+", encoding="utf-8") as log:
                    process = subprocess.Popen(
                        [sys.executable, "-u", str(code_dir / "server2.py")],
                        cwd=data_dir, env=env, stdout=log, stderr=subprocess.STDOUT)
                    deadline = time.monotonic() + 10
                    health = None
                    process_exited = False
                    last_error = None
                    while time.monotonic() < deadline:
                        if process.poll() is not None:
                            process_exited = True
                            break
                        try:
                            with socket.create_connection(("127.0.0.1", health_port), timeout=0.5) as conn:
                                conn.sendall(
                                    b"GET /health HTTP/1.1\\r\\nHost: 127.0.0.1\\r\\n"
                                    b"Connection: close\\r\\n\\r\\n")
                                response = conn.recv(8192).decode("utf-8", "replace")
                            if "\\r\\n\\r\\n" in response:
                                health = json.loads(response.split("\\r\\n\\r\\n", 1)[1])
                                break
                        except Exception as exc:
                            last_error = exc
                            time.sleep(0.1)
                    self.assertTrue(
                        process_exited or health is not None,
                        "neither process exit nor health response observed: {}".format(last_error))
                    if health is not None:
                        self.assertTrue(health.get("alive"))
                    log.flush()
                    log.seek(0)
                    output = log.read()
                self.assertIn(str(occupied_port), output)
                self.assertIn("绑定失败", output)
            finally:
                if process is not None and process.poll() is None:
                    process.terminate()
                    process.wait(timeout=5)
                occupied.close()



if __name__ == "__main__":
    unittest.main()
