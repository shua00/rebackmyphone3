"""BC-08A: cross-platform three-service production-entrypoint E2E.

The harness starts the real chat.py, rescue2.py and server2.py UDP listeners in
independent processes. It uses isolated temporary working directories and the
same shared chat_dedup.sqlite3 topology used by Rescue2/server2 deployments.
"""
import contextlib
import json
import os
from pathlib import Path
import shutil
import socket
import sqlite3
import subprocess
import sys
import tempfile
import time
import unittest
import urllib.request


_REPO_ROOT = Path(__file__).resolve().parents[1]
_SECRET = "bc08a-three-service-e2e-secret"
_SENDER_ID = "bc08a-rescue2-sender"
_SERVER_ID = "bc08a-server2-receiver"
_CHAT_ID = "bc08a-chat-receiver"
_LATE_ID = "bc08a-late-joiner"
_ACTIVE_LOG_PATHS = []

_PROCESS = r"""
import contextlib, importlib.util, json, os, socket, sys, threading, time, traceback, urllib.request
role, repo, shared_db, chat_db, peer_id, secret, ready, command, result, server_url, tcp_port = sys.argv[1:]
sys.path.insert(0, os.path.join(repo, "tests"))
sys.path.insert(0, repo)
from lan_p2p_test_support import install_test_loopback_enumerator
path = install_test_loopback_enumerator()

def configure_common(module):
    module.RESCUE_SECRET = secret
    module.send_startup_peer_beacon = lambda *args, **kwargs: False
    module.enumerate_ipv4_paths = lambda *args, **kwargs: (path,)
    module.directed_broadcast_addresses = lambda *args, **kwargs: ()
    original_diag_exception = getattr(module, "_diag_exception", None)
    if original_diag_exception is not None:
        def traced_diag_exception(event, *args, **kwargs):
            if event in ("udp_listener_failed", "udp_packet_info_unavailable",
                         "chat_fragment_ack_persist_failed", "chat_recovery_retry_scan_failed",
                         "chat_fragment_window_send_failed", "chat_recovery_send_failed"):
                print("BC08A_DIAG_EXCEPTION event={} fields={}".format(event, kwargs), flush=True)
            return original_diag_exception(event, *args, **kwargs)
        module._diag_exception = traced_diag_exception
    original_diag_event = getattr(module, "_diag_event", None)
    if original_diag_event is not None:
        event_counts = {}
        progress_events = {"chat_fragment_ack_persisted", "chat_fragment_ack_sent",
                           "chat_fragment_session_progress", "chat_fragment_window_advanced",
                           "chat_final_ack_sent", "chat_message_persisted"}
        def traced_diag_event(event, *args, **kwargs):
            if event in progress_events:
                event_counts[event] = event_counts.get(event, 0) + 1
                if event_counts[event] <= 3 or event_counts[event] % 32 == 0:
                    print("BC08A_EVENT event={} count={} fields={}".format(
                        event, event_counts[event], kwargs), flush=True)
            return original_diag_event(event, *args, **kwargs)
        module._diag_event = traced_diag_event
    original_ack = getattr(module, "record_outgoing_fragment_ack", None)
    if original_ack is not None:
        ack_stats = {"accepted": 0, "rejected": 0}
        def traced_ack(*args, **kwargs):
            result = original_ack(*args, **kwargs)
            if result is None:
                ack_stats["rejected"] += 1
                if ack_stats["rejected"] <= 12:
                    print("BC08A_ACK_REJECTED peer={} message={} index={} endpoint={}:{} path={}".format(
                        args[3] if len(args) > 3 else "?",
                        args[2] if len(args) > 2 else "?",
                        args[4] if len(args) > 4 else "?",
                        args[5] if len(args) > 5 else "?",
                        args[6] if len(args) > 6 else "?",
                        kwargs.get("ingress_path")), flush=True)
            else:
                ack_stats["accepted"] += 1
                if ack_stats["accepted"] % 32 == 0:
                    print("BC08A_ACK_ACCEPTED total={} acked={} of {}".format(
                        ack_stats["accepted"], result.count("1"), len(result)), flush=True)
            return result
        module.record_outgoing_fragment_ack = traced_ack
    original_identity = getattr(module, "packet_service_identity_matches", None)
    if original_identity is not None:
        def traced_identity(packet, sender):
            accepted = original_identity(packet, sender)
            if not accepted:
                print("BC08A_IDENTITY_REJECTED sender={} service={} peer_type={}".format(
                    sender, packet.get("service_id"), packet.get("sender_peer_type")),
                    flush=True)
            return accepted
        module.packet_service_identity_matches = traced_identity

def load(name, filename):
    spec = importlib.util.spec_from_file_location(name, os.path.join(repo, filename))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module

def write_marker(pathname, value):
    tmp = pathname + ".tmp"
    with open(tmp, "w", encoding="utf-8") as stream:
        stream.write(value)
    os.replace(tmp, pathname)

try:
    from lan_p2p_network_paths import IngressPath
    if role in ("rescue2", "server2", "chat", "chat-proxy-probe"):
        filename = {"rescue2":"rescue2.py", "server2":"server2.py",
                    "chat":"chat.py", "chat-proxy-probe":"chat.py"}[role]
        module = load("bc08a_" + role.replace("-", "_"), filename)
        configure_common(module)
        if role == "rescue2":
            module._CHAT_DEDUP_DB = shared_db
            module.PEER_NODE_ID = peer_id
            # Windows hosted runners reserve/conflict with UDP 8889; use the
            # protocol-admitted 8888 test endpoint. Server2 uses 8887 and chat 8890.
            module.UDP_PORT = 8888
            module.UDP_DEVICE_PORT = 8888
        elif role == "server2":
            module.CHAT_DEDUP_DB = shared_db
            module.PEER_NODE_ID = peer_id
            module.UDP_LISTEN_PORT = 8887
        elif role == "chat":
            module.CHAT_DB = chat_db
            module.PEER_NODE_ID = peer_id
            module.UDP_PORT = 8890
        else:
            module.SERVER2_URL = server_url
            module.UDP_PORT = 8890
            module.PROXY_MODE = module.is_server2_running()
            if not module.PROXY_MODE:
                threading.Thread(target=module.udp_listener, daemon=True).start()
            if module.PROXY_MODE:
                write_marker(ready, "proxy")
            else:
                deadline = time.monotonic() + 12
                while time.monotonic() < deadline and module.UDP_LISTENER_SOCKET is None:
                    time.sleep(0.02)
                if module.UDP_LISTENER_SOCKET is None:
                    raise RuntimeError("standalone chat listener did not bind")
                write_marker(ready, "standalone")
            while True:
                time.sleep(1)
        threading.Thread(target=module.udp_listener, daemon=True).start()
        deadline = time.monotonic() + 12
        while time.monotonic() < deadline and module.UDP_LISTENER_SOCKET is None:
            time.sleep(0.02)
        if module.UDP_LISTENER_SOCKET is None:
            raise RuntimeError(role + " UDP listener did not bind")
        write_marker(ready, "ready")
        if role == "rescue2":
            while True:
                if os.path.exists(command):
                    with open(command, "r", encoding="utf-8") as stream:
                        request = json.load(stream)
                    os.remove(command)
                    if request.get("action") == "challenge":
                        ingress = IngressPath.from_interface(path, "127.0.0.1")
                        accepted = module.send_directed_peer_challenge(
                            module.UDP_LISTENER_SOCKET, shared_db, "rescue2",
                            module.PEER_NODE_ID, "rescue2", module.PEER_NODE_ID, module.RESCUE_SECRET,
                            module.UDP_PORT, request["target_peer_id"],
                            request["target_ip"], int(request["target_port"]),
                            ingress_path=ingress)
                        write_marker(result, json.dumps({"challenge_sent": bool(accepted)}))
                    else:
                        peer_snapshot = module.list_known_peer_snapshot(shared_db, "rescue2")
                        started_at_ms = int(time.time() * 1000)
                        accepted = module.send_chat_v2(request["body"], request["target_ips"])
                        import sqlite3
                        with contextlib.closing(sqlite3.connect(shared_db, timeout=5)) as conn:
                            message_row = conn.execute(
                                "SELECT message_id FROM lan_outbox WHERE sender_scope='rescue2' "
                                "AND created_at_ms>=? ORDER BY created_at_ms DESC LIMIT 1",
                                (started_at_ms,)).fetchone()
                            actual_message_id = message_row[0] if message_row else ""
                            target_rows = conn.execute(
                                "SELECT peer_id,status,fragment_count,fragment_ack_bitmap "
                                "FROM lan_outbox_targets WHERE message_id=? ORDER BY peer_id",
                                (actual_message_id,)).fetchall() if actual_message_id else []
                        write_marker(result, json.dumps({"accepted": bool(accepted),
                                                         "message_id": actual_message_id,
                                                         "test_label": request["message_id"],
                                                         "peers": peer_snapshot,
                                                         "targets": target_rows}))
                time.sleep(0.02)
        elif role == "server2" and os.path.basename(command).startswith("discovery-server-"):
            while True:
                if os.path.exists(command):
                    with open(command, "r", encoding="utf-8") as stream:
                        request = json.load(stream)
                    os.remove(command)
                    if request.get("action") == "challenge":
                        ingress = IngressPath.from_interface(path, "127.0.0.1")
                        accepted = module.send_directed_peer_challenge(
                            module.UDP_LISTENER_SOCKET, shared_db, "server2",
                            module.PEER_NODE_ID, "server2", module.PEER_NODE_ID, module.RESCUE_SECRET,
                            module.UDP_LISTEN_PORT, request["target_peer_id"],
                            request["target_ip"], int(request["target_port"]),
                            ingress_path=ingress)
                        write_marker(result, json.dumps({"challenge_sent": bool(accepted)}))
                    else:
                        raise ValueError("unsupported server2 E2E command")
                time.sleep(0.02)
        else:
            while True:
                time.sleep(1)
    elif role == "server2-http":
        module = load("bc08a_server2_http", "server2.py")
        configure_common(module)
        module.CHAT_DEDUP_DB = shared_db
        module.PEER_NODE_ID = peer_id
        module.PORT = int(tcp_port)
        module.UDP_LISTEN_PORT = 18887
        threading.Thread(target=module.start_server, daemon=True).start()
        deadline = time.monotonic() + 20
        last_error = None
        opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        while time.monotonic() < deadline:
            try:
                opener.open(server_url + "/api/chat_history", timeout=0.5).read()
                write_marker(ready, "http-ready")
                break
            except Exception as exc:
                last_error = repr(exc)
                time.sleep(0.05)
        else:
            raise RuntimeError("server2 HTTP endpoint did not become ready: " + str(server_url)
                               + " last_error=" + str(last_error))
        while True:
            time.sleep(1)
    else:
        raise ValueError("unknown role " + role)
except BaseException:
    traceback.print_exc()
    raise
"""

def _wait_for(predicate, timeout, description, interval=0.05):
    deadline = time.monotonic() + timeout
    last = None
    while time.monotonic() < deadline:
        try:
            last = predicate()
            if last:
                return last
        except (OSError, sqlite3.Error):
            pass
        time.sleep(interval)
    tails = []
    for log_path in _ACTIVE_LOG_PATHS[-8:]:
        try:
            tails.append("\\n--- " + log_path + " ---\\n" +
                         Path(log_path).read_text(encoding="utf-8", errors="replace")[-7000:])
        except OSError:
            pass
    raise AssertionError("timed out waiting for " + description + "; last=" +
                         repr(last) + "".join(tails))


def _stop_process(process):
    if process is None:
        return
    if process.poll() is None:
        process.terminate()
    try:
        process.wait(timeout=8)
    except subprocess.TimeoutExpired:
        process.kill()
        process.wait(timeout=5)
    handle = getattr(process, "_bc08a_log_handle", None)
    if handle is not None and not handle.closed:
        handle.flush()
        handle.close()


def _remove_sqlite_artifacts(directory):
    import gc
    for name in ("shared.sqlite3", "chat.sqlite3", "track_history.db"):
        for suffix in ("", "-wal", "-shm"):
            path = os.path.join(directory, name + suffix)
            for _ in range(40):
                try:
                    os.remove(path)
                    break
                except FileNotFoundError:
                    break
                except PermissionError:
                    gc.collect()
                    time.sleep(0.05)


class BC08AThreeServiceProcessE2ETests(unittest.TestCase):
    maxDiff = None

    def setUp(self):
        _ACTIVE_LOG_PATHS.clear()

    def _start(self, role, temp_dir, peer_id, ready_name, command_name="command.json",
               result_name="result.json", server_url="", tcp_port=0):
        ready = os.path.join(temp_dir, ready_name)
        command = os.path.join(temp_dir, command_name)
        result = os.path.join(temp_dir, result_name)
        log_path = os.path.join(temp_dir, role + "-" + str(time.time_ns()) + ".log")
        log = open(log_path, "w", encoding="utf-8")
        env = os.environ.copy()
        env["PYTHONPATH"] = (str(_REPO_ROOT / "tests") + os.pathsep +
                             str(_REPO_ROOT) + os.pathsep + env.get("PYTHONPATH", ""))
        env["PYTHONUNBUFFERED"] = "1"
        env["PYTHONIOENCODING"] = "utf-8"
        env["NO_PROXY"] = "127.0.0.1,localhost"
        env["no_proxy"] = "127.0.0.1,localhost"
        process = subprocess.Popen(
            [sys.executable, "-u", "-c", _PROCESS, role, str(_REPO_ROOT),
             os.path.join(temp_dir, "shared.sqlite3"),
             os.path.join(temp_dir, "chat.sqlite3"), peer_id, _SECRET,
             ready, command, result, server_url, str(tcp_port)],
            cwd=temp_dir, env=env, stdout=log, stderr=subprocess.STDOUT)
        process._bc08a_log_path = log_path
        process._bc08a_log_handle = log
        _ACTIVE_LOG_PATHS.append(log_path)
        return process, ready, command, result

    def _await_ready(self, process, marker, expected="ready", timeout=15):
        def ready():
            if process.poll() is not None:
                raise AssertionError("process exited before ready; log=" +
                                     Path(process._bc08a_log_path).read_text(
                                         encoding="utf-8", errors="replace")[-12000:])
            if os.path.exists(marker):
                return Path(marker).read_text(encoding="utf-8")
            return None
        value = _wait_for(ready, timeout, "process " + expected)
        self.assertEqual(expected, value)
        return value

    def _send(self, command, result, message_id, body):
        if os.path.exists(result):
            os.remove(result)
        payload = {"message_id": message_id, "body": body,
                   "target_ips": ["127.0.0.1"]}
        tmp = command + ".tmp"
        Path(tmp).write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
        os.replace(tmp, command)
        value = _wait_for(
            lambda: json.loads(Path(result).read_text(encoding="utf-8"))
            if os.path.exists(result) else None,
            20, "Rescue2 production send entrypoint")
        self.assertTrue(value["accepted"], value)
        self.assertTrue(value["message_id"], value)
        self.assertEqual(message_id, value["test_label"])
        self.assertEqual({_SERVER_ID, _CHAT_ID},
                         {peer["peer_id"] for peer in value["peers"]
                          if peer.get("endpoint_ip") == "127.0.0.1"}, value["peers"])
        self.assertEqual({_SERVER_ID, _CHAT_ID},
                         {row[0] for row in value["targets"]}, value["targets"])
        return value["message_id"]

    @staticmethod
    def _target_rows(db_path, message_id):
        if not os.path.exists(db_path):
            return []
        conn = sqlite3.connect(db_path, timeout=2)
        try:
            return conn.execute(
                "SELECT peer_id,status,fragment_count,fragment_ack_bitmap "
                "FROM lan_outbox_targets WHERE message_id=? ORDER BY peer_id",
                (message_id,)).fetchall()
        finally:
            conn.close()

    def _wait_peer_acked(self, db_path, message_id, peer_id, fragment_count, timeout=240):
        last_report = [0.0]
        latest = [None]
        def complete():
            rows = self._target_rows(db_path, message_id)
            row = next((item for item in rows if item[0] == peer_id), None)
            latest[0] = row
            now = time.monotonic()
            if now - last_report[0] >= 15:
                last_report[0] = now
                if row:
                    bitmap = row[3] or ""
                    print("BC08A_PROGRESS peer={} status={} fragments={}/{}".format(
                        peer_id, row[1], bitmap.count("1"), fragment_count), flush=True)
            return row if row and row[1] == "acked" else None
        try:
            return _wait_for(complete, timeout, "peer " + peer_id + " ACK " + message_id)
        except AssertionError as exc:
            row = latest[0]
            progress = None if row is None else (
                row[0], row[1], row[2], (row[3] or "").count("1"), len(row[3] or ""))
            raise AssertionError(str(exc) + " peer_progress=" + repr(progress)) from exc

    def _wait_acked(self, db_path, message_id, expected_peers, timeout=240):
        def complete():
            rows = self._target_rows(db_path, message_id)
            return rows if (len(rows) == len(expected_peers) and
                            {row[0] for row in rows} == set(expected_peers) and
                            all(row[1] == "acked" for row in rows)) else None
        try:
            return _wait_for(complete, timeout, "all fixed recipients ACK " + message_id)
        except AssertionError as exc:
            rows = self._target_rows(db_path, message_id)
            progress = [(row[0], row[1], row[2], (row[3] or "").count("1"),
                         len(row[3] or "")) for row in rows]
            raise AssertionError(str(exc) + " target_progress=" + repr(progress)) from exc

    def _challenge_peer(self, command, result, peer_id, port):
        if os.path.exists(result):
            os.remove(result)
        payload = {"action": "challenge", "target_peer_id": peer_id,
                   "target_ip": "127.0.0.1", "target_port": int(port)}
        tmp = command + ".tmp"
        Path(tmp).write_text(json.dumps(payload), encoding="utf-8")
        os.replace(tmp, command)
        value = _wait_for(
            lambda: json.loads(Path(result).read_text(encoding="utf-8"))
            if os.path.exists(result) else None,
            15, "directed peer challenge dispatch")
        self.assertTrue(value["challenge_sent"], value)

    def _send_discovered_peer(self, command, result, message_id, body):
        if os.path.exists(result):
            os.remove(result)
        payload = {"message_id": message_id, "body": body,
                   "target_ips": ["127.0.0.1"]}
        tmp = command + ".tmp"
        Path(tmp).write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
        os.replace(tmp, command)
        value = _wait_for(
            lambda: json.loads(Path(result).read_text(encoding="utf-8"))
            if os.path.exists(result) else None,
            20, "send using discovered peer route")
        self.assertTrue(value["accepted"], value)
        self.assertEqual({_SERVER_ID}, {peer["peer_id"] for peer in value["peers"]
                                        if peer.get("endpoint_ip") == "127.0.0.1"}, value)
        self.assertEqual({_SERVER_ID}, {row[0] for row in value["targets"]}, value)
        return value["message_id"]

    def test_two_fresh_service_processes_complete_mutual_nonce_discovery_before_send(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            shared_db = os.path.join(temp_dir, "shared.sqlite3")
            sender = receiver = None
            try:
                sender, sender_ready, sender_command, sender_result = self._start(
                    "rescue2", temp_dir, _SENDER_ID, "discovery-sender.ready",
                    command_name="discovery-sender-command.json",
                    result_name="discovery-sender-result.json")
                receiver, receiver_ready, receiver_command, receiver_result = self._start(
                    "server2", temp_dir, _SERVER_ID, "discovery-server.ready",
                    command_name="discovery-server-command.json",
                    result_name="discovery-server-result.json")
                self._await_ready(sender, sender_ready)
                self._await_ready(receiver, receiver_ready)

                # Both listeners are live, but neither database scope has a seeded Peer or Route.
                with sqlite3.connect(shared_db, timeout=5) as conn:
                    tables = {row[0] for row in conn.execute(
                        "SELECT name FROM sqlite_master WHERE type='table'")}
                    if "lan_peers" in tables:
                        self.assertEqual(0, conn.execute(
                            "SELECT COUNT(*) FROM lan_peers WHERE receiver_scope IN ('rescue2','server2')"
                        ).fetchone()[0])
                    if "lan_peer_routes" in tables:
                        self.assertEqual(0, conn.execute(
                            "SELECT COUNT(*) FROM lan_peer_routes WHERE receiver_scope IN ('rescue2','server2')"
                        ).fetchone()[0])

                # Each process initiates a real authenticated, nonce-bound UDP challenge.
                self._challenge_peer(sender_command, sender_result, _SERVER_ID, 8887)
                self._challenge_peer(receiver_command, receiver_result, _SENDER_ID, 8888)

                def mutually_verified():
                    with contextlib.closing(sqlite3.connect(shared_db, timeout=2)) as conn:
                        rows = conn.execute(
                            "SELECT receiver_scope,peer_id,status,last_verified_at,lease_expires_at "
                            "FROM lan_peer_routes WHERE "
                            "(receiver_scope='rescue2' AND peer_id=?) OR "
                            "(receiver_scope='server2' AND peer_id=?)",
                            (_SERVER_ID, _SENDER_ID)).fetchall()
                    active = {(row[0], row[1]) for row in rows
                              if row[2] == "active" and row[3] > 0 and row[4] > time.time()}
                    return active if active == {("rescue2", _SERVER_ID),
                                                ("server2", _SENDER_ID)} else None

                routes = _wait_for(mutually_verified, 20, "mutually verified fresh peer routes")
                self.assertEqual({("rescue2", _SERVER_ID), ("server2", _SENDER_ID)},
                                 {(row[0], row[1]) for row in routes})

                body = "message sent only after real nonce-bound route discovery"
                message_id = self._send_discovered_peer(
                    sender_command, sender_result,
                    "bc08a-fresh-discovery-route-message", body)
                self._wait_peer_acked(shared_db, message_id, _SERVER_ID, 1, timeout=45)
                with contextlib.closing(sqlite3.connect(shared_db, timeout=5)) as conn:
                    received = conn.execute(
                        "SELECT sender,content FROM received_chat_messages "
                        "WHERE receiver_scope='server2' AND message_key=?",
                        (message_id,)).fetchone()
                self.assertEqual((_SENDER_ID, body), received)
            finally:
                _stop_process(sender)
                _stop_process(receiver)
                _remove_sqlite_artifacts(temp_dir)

    def test_rescue2_active_send_fixed_recipients_offline_and_restart_378_517_fragments(self):
        from lan_p2p_test_support import record_verified_peer
        from lan_p2p_core import load_incoming_chat_fragments, assemble_chat_fragments

        expected_peers = {_SERVER_ID, _CHAT_ID}
        with tempfile.TemporaryDirectory() as temp_dir:
            shared_db = os.path.join(temp_dir, "shared.sqlite3")
            chat_db = os.path.join(temp_dir, "chat.sqlite3")
            # Rescue2 and server2 share the production chat_dedup.sqlite3 file;
            # chat.py keeps its independent chat_history.sqlite3 ledger.
            self.assertTrue(record_verified_peer(
                shared_db, "rescue2", _SERVER_ID, "server2", _SERVER_ID,
                "127.0.0.1", 8887))
            self.assertTrue(record_verified_peer(
                shared_db, "rescue2", _CHAT_ID, "chat.py", _CHAT_ID,
                "127.0.0.1", 8890))
            lease_conn = sqlite3.connect(shared_db, timeout=5)
            try:
                lease_conn.execute(
                    "UPDATE lan_peer_routes SET lease_expires_at=? WHERE receiver_scope='rescue2'",
                    (time.time() + 1200,))
                lease_conn.commit()
            finally:
                lease_conn.close()

            chat, chat_ready, _, _ = self._start("chat", temp_dir, _CHAT_ID, "chat.ready")
            sender = None
            server = None
            try:
                self._await_ready(chat, chat_ready)
                sender, sender_ready, command, result = self._start(
                    "rescue2", temp_dir, _SENDER_ID, "sender.ready")
                self._await_ready(sender, sender_ready)

                # First receiver is online; server2 is deliberately offline.
                # Rescue2 must freeze both recipients and retain server2's target.
                body_378 = "A" * (378 * 300)
                message_378 = "bc08a-378-fragment-offline-sender-restart"
                message_378 = self._send(command, result, message_378, body_378)
                self._wait_peer_acked(
                    shared_db, message_378, _CHAT_ID, 378, timeout=240)
                rows = self._target_rows(shared_db, message_378)
                self.assertEqual(expected_peers, {row[0] for row in rows})
                self.assertTrue(any(row[0] == _SERVER_ID and row[1] != "acked"
                                    for row in rows), rows)

                # A peer appearing after the Outbox snapshot must not be admitted.
                self.assertTrue(record_verified_peer(
                    shared_db, "rescue2", _LATE_ID, "python", _LATE_ID,
                    "127.0.0.2", 8888))
                self.assertNotIn(_LATE_ID, {row[0] for row in self._target_rows(
                    shared_db, message_378)})

                # Abrupt sender death, then receiver online and sender process restart.
                _stop_process(sender)
                sender = None
                server, server_ready, _, _ = self._start(
                    "server2", temp_dir, _SERVER_ID, "server.ready")
                self._await_ready(server, server_ready)
                sender, sender_ready, command, result = self._start(
                    "rescue2", temp_dir, _SENDER_ID, "sender-restarted.ready",
                    command_name="restart-command.json", result_name="restart-result.json")
                self._await_ready(sender, sender_ready)
                rows = self._wait_acked(shared_db, message_378, expected_peers)
                self.assertTrue(all(row[2] == 378 for row in rows), rows)
                cached_server = load_incoming_chat_fragments(
                    shared_db, "server2", _SENDER_ID, message_378)
                cached_chat = load_incoming_chat_fragments(
                    chat_db, "chat.py", _SENDER_ID, message_378)
                self.assertEqual(body_378, assemble_chat_fragments(cached_server))
                self.assertEqual(body_378, assemble_chat_fragments(cached_chat))

                # Second message exercises 517 fragments and receiver restart.
                body_517 = "B" * (517 * 300)
                message_517 = "bc08a-517-fragment-receiver-restart"
                message_517 = self._send(command, result, message_517, body_517)

                def partial_chat_receive():
                    if not os.path.exists(chat_db):
                        return None
                    conn = sqlite3.connect(chat_db, timeout=1)
                    try:
                        row = conn.execute(
                            "SELECT COUNT(*) FROM lan_chat_fragments "
                            "WHERE receiver_scope='chat.py' AND message_id=?",
                            (message_517,)).fetchone()
                    finally:
                        conn.close()
                    return row[0] if row and 0 < row[0] < 517 else None

                _wait_for(partial_chat_receive, 45, "partial 517-fragment chat.py persistence")
                _stop_process(chat)
                chat = None
                chat, chat_ready, _, _ = self._start(
                    "chat", temp_dir, _CHAT_ID, "chat-restarted.ready",
                    command_name="chat-unused-command.json",
                    result_name="chat-unused-result.json")
                self._await_ready(chat, chat_ready)
                rows = self._wait_acked(shared_db, message_517, expected_peers, timeout=240)
                self.assertTrue(all(row[2] == 517 for row in rows), rows)
                self.assertNotIn(_LATE_ID, {row[0] for row in self._target_rows(
                    shared_db, message_517)})
                cached_server = load_incoming_chat_fragments(
                    shared_db, "server2", _SENDER_ID, message_517)
                cached_chat = load_incoming_chat_fragments(
                    chat_db, "chat.py", _SENDER_ID, message_517)
                self.assertEqual(body_517, assemble_chat_fragments(cached_server))
                self.assertEqual(body_517, assemble_chat_fragments(cached_chat))
            finally:
                _stop_process(sender)
                _stop_process(chat)
                _stop_process(server)
                for process in (sender, chat, server):
                    if (process is not None and hasattr(process, "_bc08a_log_handle")
                            and not process._bc08a_log_handle.closed):
                        process._bc08a_log_handle.close()
                _remove_sqlite_artifacts(temp_dir)

    def test_chat_startup_order_selects_proxy_only_when_server2_preexists(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            probe = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            probe.bind(("127.0.0.1", 0))
            tcp_port = probe.getsockname()[1]
            probe.close()
            server_url = "http://127.0.0.1:" + str(tcp_port)
            chat = server = None
            try:
                # chat.py starts first: no server2 endpoint, so standalone UDP listener.
                chat, marker, _, _ = self._start(
                    "chat-proxy-probe", temp_dir, "bc08a-chat-startup",
                    "chat-mode-first.ready", server_url=server_url)
                self._await_ready(chat, marker, expected="standalone")

                # Start the real server2 HTTP/UDP process after chat.py.
                server, server_ready, _, _ = self._start(
                    "server2-http", temp_dir, "bc08a-server2-http",
                    "server2-http.ready", server_url=server_url, tcp_port=tcp_port)
                self._await_ready(server, server_ready, expected="http-ready", timeout=25)
                self.assertEqual("standalone", Path(marker).read_text(encoding="utf-8"))

                # Existing chat process does not silently change mode. Restarting it
                # after server2 is ready must select proxy mode and leave UDP 8890 free.
                _stop_process(chat)
                chat = None
                chat, marker, _, _ = self._start(
                    "chat-proxy-probe", temp_dir, "bc08a-chat-restarted",
                    "chat-mode-restarted.ready", server_url=server_url)
                self._await_ready(chat, marker, expected="proxy")
                udp_probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
                try:
                    udp_probe.bind(("127.0.0.1", 8890))
                finally:
                    udp_probe.close()
            finally:
                _stop_process(chat)
                _stop_process(server)
                for process in (chat, server):
                    if process is not None and hasattr(process, "_bc08a_log_handle"):
                        process._bc08a_log_handle.close()
                _remove_sqlite_artifacts(temp_dir)


if __name__ == "__main__":
    unittest.main()
