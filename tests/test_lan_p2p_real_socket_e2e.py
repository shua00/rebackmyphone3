"""Real-socket multi-instance acceptance for production LAN P2P handlers.

The logical three-node simulator remains a scenario model. These tests launch
isolated server2 processes for UDP discovery/chat and a real TransferTcpServer
for authenticated TCP offer/chunk/resume/completion.
"""
import hashlib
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
from lan_p2p_transfer import TransferLimits, TransferOffer, TransferState
from lan_p2p_transfer_auth import authenticate_tcp_client, authenticate_tcp_server
from lan_p2p_transfer_files import TransferFilesystem
from lan_p2p_transfer_network import TransferTcpServer, connect_transfer_peer
from lan_p2p_transfer_store import TransferStore
from lan_p2p_transfer_tcp import TransferFrame, recv_frame, send_frame


ROOT = Path(__file__).resolve().parents[1]
UDP_SECRET = "real-socket-three-node-test-secret"
CONTROL_TOKEN = "real-socket-three-node-control-token"
DEVICE_TOKEN = "real-socket-three-node-device-token"
TCP_SECRET = b"real-socket-transfer-session-secret"


def _free_port(sock_type):
    probe = socket.socket(socket.AF_INET, sock_type)
    try:
        probe.bind(("127.0.0.1", 0))
        return int(probe.getsockname()[1])
    finally:
        probe.close()


def _http_json(port, path, payload=None, timeout=3):
    body = None if payload is None else json.dumps(payload).encode("utf-8")
    headers = {"Content-Type": "application/json"} if body is not None else {}
    request = Request("http://127.0.0.1:{}{}".format(port, path),
                      data=body, headers=headers, method="POST" if body is not None else "GET")
    with urlopen(request, timeout=timeout) as response:
        return json.loads(response.read().decode("utf-8"))


class RealServer2ThreeNodeSocketTests(unittest.TestCase):
    """Three independent production server2 processes, isolated DBs and UDP sockets."""

    @classmethod
    def setUpClass(cls):
        cls.temp_root = tempfile.TemporaryDirectory(prefix="lan-real-three-node-")
        cls.root = Path(cls.temp_root.name)
        cls.nodes = {}
        cls.processes = []
        cls.log_handles = []
        cls.udp_ports = [_free_port(socket.SOCK_DGRAM) for _ in range(3)]
        cls.http_ports = [_free_port(socket.SOCK_STREAM) for _ in range(3)]
        cls.health_ports = [_free_port(socket.SOCK_STREAM) for _ in range(3)]
        peer_ports = ",".join(str(port) for port in cls.udp_ports)

        try:
            for index, name in enumerate(("node-a", "node-b", "node-c")):
                node_root = cls.root / name
                code_dir = node_root / "code"
                data_dir = node_root / "data"
                code_dir.mkdir(parents=True)
                data_dir.mkdir(parents=True)
                for source in ("server2.py", "lan_p2p_core.py", "lan_p2p_network_paths.py"):
                    shutil.copy2(ROOT / source, code_dir / source)
                log_path = node_root / "server2.log"
                log_handle = log_path.open("w", encoding="utf-8")
                cls.log_handles.append(log_handle)

                env = os.environ.copy()
                env.update({
                    "PYTHONUNBUFFERED": "1",
                    "DF_RESCUE_SECRET": UDP_SECRET,
                    "DF_CONTROL_TOKEN": CONTROL_TOKEN,
                    "DF_AUTH_TOKEN": DEVICE_TOKEN,
                    "DF_CONTROL_AUTH": "1",
                    "DF_HTTP_PORT": str(cls.http_ports[index]),
                    "DF_HEALTH_PORT": str(cls.health_ports[index]),
                    "DF_UDP_LISTEN_PORT": str(cls.udp_ports[index]),
                    "DF_DEVICE_UDP_PORT": str(cls.udp_ports[index]),
                    "DF_LAN_PEER_UDP_PORTS": peer_ports,
                    # Use loopback unicast destinations to exercise the production
                    # discovery/send path deterministically on hosted CI runners.
                    "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
                })
                creationflags = (subprocess.CREATE_NEW_PROCESS_GROUP
                                 if os.name == "nt" else 0)
                process = subprocess.Popen(
                    [sys.executable, "-u", str(code_dir / "server2.py")],
                    cwd=str(data_dir), env=env, stdout=log_handle,
                    stderr=subprocess.STDOUT, creationflags=creationflags)
                cls.processes.append(process)
                cls.nodes[name] = {
                    "process": process, "code_dir": code_dir, "data_dir": data_dir,
                    "db": code_dir / "chat_dedup.sqlite3",
                    "log": log_path, "http": cls.http_ports[index],
                    "health": cls.health_ports[index], "udp": cls.udp_ports[index],
                }

            for name, node in cls.nodes.items():
                cls._wait_ready(name, node)

            # Repeat the real production beacon through the authenticated control
            # endpoint after every listener is ready, eliminating startup-order races.
            for node in cls.nodes.values():
                result = _http_json(node["http"], "/api/discovery/refresh",
                                    {"token": CONTROL_TOKEN})
                if result.get("status") not in ("ok", "throttled"):
                    raise AssertionError("peer discovery refresh failed: {!r}".format(result))

            for name, node in cls.nodes.items():
                cls._wait_active_peers(name, node)
        except Exception:
            cls._stop_processes()
            cls.temp_root.cleanup()
            raise

    @classmethod
    def _wait_ready(cls, name, node, timeout=35):
        deadline = time.monotonic() + timeout
        last = "health endpoint not ready"
        while time.monotonic() < deadline:
            if node["process"].poll() is not None:
                raise AssertionError("{} exited before Ready. Log:\n{}".format(
                    name, node["log"].read_text(encoding="utf-8", errors="replace")))
            try:
                health = _http_json(node["health"], "/health", timeout=1)
                if (health.get("ready")
                        and health.get("udp_status") == "listening"
                        and health.get("dispatcher_ready")):
                    return
                last = repr(health)
            except Exception as exc:
                last = str(exc)
            time.sleep(0.1)
        raise AssertionError("{} did not become Ready: {}. Log:\n{}".format(
            name, last, node["log"].read_text(encoding="utf-8", errors="replace")))

    @classmethod
    def _db_rows(cls, database, sql, params=()):
        connection = sqlite3.connect(str(database), timeout=2)
        try:
            return connection.execute(sql, params).fetchall()
        finally:
            connection.close()

    @classmethod
    def _wait_active_peers(cls, name, node, timeout=12):
        expected = {item[0] for other_name, other in cls.nodes.items()
                    if other_name != name
                    for item in cls._db_rows(
                        other["db"],
                        "SELECT peer_id FROM lan_service_identity WHERE service_name='server2'")}
        deadline = time.monotonic() + timeout
        last = []
        while time.monotonic() < deadline:
            try:
                last = cls._db_rows(
                    node["db"],
                    "SELECT peer_id,status FROM lan_peers WHERE receiver_scope='server2'")
                active = {peer_id for peer_id, status in last if status == "active"}
                if expected.issubset(active) and len(expected) == 2:
                    return
            except sqlite3.Error:
                pass
            time.sleep(0.1)
        raise AssertionError("{} did not establish both nonce-verified peer routes; "
                             "expected={!r}, observed={!r}. Log:\n{}".format(
                                 name, sorted(expected), last,
                                 node["log"].read_text(encoding="utf-8", errors="replace")))

    @classmethod
    def _peer_id(cls, node):
        rows = cls._db_rows(
            node["db"],
            "SELECT peer_id FROM lan_service_identity WHERE service_name='server2'")
        if len(rows) != 1:
            raise AssertionError("server2 stable peer identity is missing")
        return rows[0][0]

    @classmethod
    def _wait_message(cls, node, sender_id, body, timeout=8):
        deadline = time.monotonic() + timeout
        last = []
        while time.monotonic() < deadline:
            try:
                last = cls._db_rows(
                    node["db"],
                    "SELECT message_key,content FROM received_chat_messages "
                    "WHERE receiver_scope='server2' AND sender=? AND content=?",
                    (sender_id, body))
                if last:
                    return last
            except sqlite3.Error:
                pass
            time.sleep(0.05)
        raise AssertionError("message was not durably received by {}: {!r}. Log:\n{}".format(
            node["log"].parent.name, body[:80],
            node["log"].read_text(encoding="utf-8", errors="replace")))

    @classmethod
    def _send_chat(cls, node, body):
        result = _http_json(node["http"], "/api/control", {
            "token": CONTROL_TOKEN, "action": "chat_msg",
            "payload": body, "target_ip": "all",
        }, timeout=8)
        if result.get("status") != "ok":
            raise AssertionError("server2 chat control did not accept message: {!r}".format(result))
        rows = cls._db_rows(
            node["db"],
            "SELECT message_id,created_at_ms,state FROM lan_outbox "
            "WHERE sender_scope='server2' AND body=? ORDER BY created_at_ms DESC LIMIT 1",
            (body,))
        if len(rows) != 1:
            raise AssertionError("chat message was not committed to sender Outbox")
        return rows[0]

    @classmethod
    def _wait_acked_targets(cls, node, message_id, expected_peer_ids, timeout=8,
                            expected_fragment_count=None):
        deadline = time.monotonic() + timeout
        last = []
        while time.monotonic() < deadline:
            try:
                last = cls._db_rows(
                    node["db"],
                    "SELECT peer_id,status,fragment_count,fragment_ack_bitmap "
                    "FROM lan_outbox_targets WHERE message_id=?",
                    (message_id,))
                complete = {
                    row[0] for row in last
                    if row[1] == "acked"
                    and (expected_fragment_count is None
                         or row[2] == expected_fragment_count)
                }
                if expected_peer_ids.issubset(complete):
                    return last
            except sqlite3.Error:
                pass
            time.sleep(0.05)
        raise AssertionError("sender did not persist complete ACK state for all recipients; "
                             "expected_peers={!r}, expected_fragment_count={!r}, "
                             "observed={!r}. Log:\\n{}".format(
                                 sorted(expected_peer_ids), expected_fragment_count, last,
                                 node["log"].read_text(encoding="utf-8", errors="replace")))

    def test_online_peer_delivery_survives_offline_peer_long_tail_recovery(self):
        a, b, c = (self.nodes[name] for name in ("node-a", "node-b", "node-c"))
        peer_a, peer_b, peer_c = (self._peer_id(node) for node in (a, b, c))

        # Keep the sender and one recipient online while the second known peer is
        # genuinely offline. The fixed recipient snapshot must not make the online
        # peer wait for the unavailable device.
        # Seed the real control-plane recipient snapshot with the two verified
        # server2 peer identities. This makes both recipients fixed targets even
        # though one process is about to be offline.
        for peer_id in (peer_b, peer_c):
            report = _http_json(a["http"], "/api/report", {
                "token": DEVICE_TOKEN,
                "device_id": peer_id,
                "network": {"local_ip": "127.0.0.1"},
                "battery": {},
                "location": {},
                "nearby_wifi": [],
            })
            self.assertEqual("success", report.get("status"), report)

        offline_process = c["process"]
        if os.name == "nt":
            offline_process.send_signal(signal.CTRL_BREAK_EVENT)
        else:
            offline_process.terminate()
        offline_process.wait(timeout=8)
        self.assertIsNotNone(offline_process.poll(), "offline peer process did not stop")

        body = "online-peer-progresses-while-offline-peer-recovers"
        message_id, _created_at, _state = self._send_chat(a, body)
        self._wait_message(b, peer_a, body, timeout=10)
        first_acks = self._wait_acked_targets(a, message_id, {peer_b}, timeout=10)
        first_targets = {row[0]: row[1:] for row in first_acks}
        self.assertEqual("acked", first_targets[peer_b][0])
        self.assertIn(peer_c, first_targets)
        self.assertNotEqual("acked", first_targets[peer_c][0])

        # Model a genuinely long-tail offline recipient deterministically: its
        # durable per-peer budget is exhausted and its previous recovery cooldown
        # has elapsed. Mark the stale lease suspect so ordinary due-peer scans
        # cannot treat the dead endpoint as a live route.
        exhausted_at_ms = int(time.time() * 1000)
        with sqlite3.connect(str(a["db"]), timeout=10) as connection:
            connection.execute("PRAGMA busy_timeout=10000")
            connection.execute(
                "UPDATE lan_outbox_targets SET attempt_count=8,last_attempt_at=?,"
                "last_recovery_at_ms=?,last_error='simulated_offline_budget_exhaustion' "
                "WHERE message_id=? AND peer_id=?",
                (exhausted_at_ms, exhausted_at_ms - 60_001, message_id, peer_c))
            connection.execute(
                "UPDATE lan_peers SET status='suspect',lease_expires_at=0 "
                "WHERE receiver_scope='server2' AND peer_id=?",
                (peer_c,))
            connection.commit()

        time.sleep(1.25)
        offline_target = self._db_rows(
            a["db"],
            "SELECT status,attempt_count FROM lan_outbox_targets "
            "WHERE message_id=? AND peer_id=?",
            (message_id, peer_c))
        online_target = self._db_rows(
            a["db"],
            "SELECT status FROM lan_outbox_targets WHERE message_id=? AND peer_id=?",
            (message_id, peer_b))
        self.assertEqual([("sent", 8)], offline_target)
        self.assertEqual([("acked",)], online_target)

        # Restart the same server2 identity and database on the same UDP port.
        # A fresh nonce-verified peer route must reopen only this peer's exhausted
        # retry epoch and replay the original durable message.
        index = 2
        env = os.environ.copy()
        env.update({
            "PYTHONUNBUFFERED": "1",
            "DF_RESCUE_SECRET": UDP_SECRET,
            "DF_CONTROL_TOKEN": CONTROL_TOKEN,
            "DF_AUTH_TOKEN": DEVICE_TOKEN,
            "DF_CONTROL_AUTH": "1",
            "DF_HTTP_PORT": str(self.http_ports[index]),
            "DF_HEALTH_PORT": str(self.health_ports[index]),
            "DF_UDP_LISTEN_PORT": str(self.udp_ports[index]),
            "DF_DEVICE_UDP_PORT": str(self.udp_ports[index]),
            "DF_LAN_PEER_UDP_PORTS": ",".join(str(port) for port in self.udp_ports),
            "DF_LAN_DISCOVERY_BROADCAST_ADDRESSES": "127.0.0.1",
        })
        creationflags = (subprocess.CREATE_NEW_PROCESS_GROUP if os.name == "nt" else 0)
        restarted = subprocess.Popen(
            [sys.executable, "-u", str(c["code_dir"] / "server2.py")],
            cwd=str(c["data_dir"]), env=env, stdout=self.log_handles[index],
            stderr=subprocess.STDOUT, creationflags=creationflags)
        self.processes.append(restarted)
        c["process"] = restarted
        self._wait_ready("node-c-restarted", c)
        refresh = _http_json(c["http"], "/api/discovery/refresh",
                             {"token": CONTROL_TOKEN})
        self.assertIn(refresh.get("status"), ("ok", "throttled"), refresh)

        self._wait_active_peers("node-a-after-peer-recovery", a, timeout=18)
        self._wait_message(c, peer_a, body, timeout=18)
        final_acks = self._wait_acked_targets(
            a, message_id, {peer_b, peer_c}, timeout=18)
        final_targets = {row[0]: row[1:] for row in final_acks}
        self.assertEqual("acked", final_targets[peer_b][0])
        self.assertEqual("acked", final_targets[peer_c][0])
        recovered_retry = self._db_rows(
            a["db"],
            "SELECT attempt_count,last_recovery_at_ms FROM lan_outbox_targets "
            "WHERE message_id=? AND peer_id=?",
            (message_id, peer_c))
        self.assertEqual(1, recovered_retry[0][0],
                         "verified recovery must reopen only the exhausted peer retry epoch")
        self.assertGreater(recovered_retry[0][1], exhausted_at_ms)

        for node in (b, c):
            received = self._db_rows(
                node["db"],
                "SELECT COUNT(*) FROM received_chat_messages "
                "WHERE receiver_scope='server2' AND sender=? AND message_key=?",
                (peer_a, message_id))
            self.assertEqual(1, received[0][0],
                             "online and recovered peers must each persist the message once")

    def test_real_udp_discovery_bidirectional_groupcast_long_message_and_duplicate(self):
        a, b, c = (self.nodes[name] for name in ("node-a", "node-b", "node-c"))
        peer_a, peer_b, peer_c = (self._peer_id(node) for node in (a, b, c))

        # Short groupcast A -> B,C: HTTP control, durable Outbox, production UDP
        # send function, real server2 recv loop/dispatcher/handler, SQLite store,
        # then real UDP chat.ack and sender-side ACK handler.
        short_body = "real-udp-three-node-short-message"
        message_id, _created_at, _state = self._send_chat(a, short_body)
        self._wait_message(b, peer_a, short_body)
        self._wait_message(c, peer_a, short_body)
        ack_rows = self._wait_acked_targets(a, message_id, {peer_b, peer_c})
        self.assertEqual({peer_b, peer_c}, {row[0] for row in ack_rows if row[1] == "acked"})

        # Reverse direction proves the topology is not a one-way receive fixture.
        reverse_body = "real-udp-three-node-reverse-message"
        reverse_id, _created_at, _state = self._send_chat(b, reverse_body)
        self._wait_message(a, peer_b, reverse_body)
        self._wait_message(c, peer_b, reverse_body)
        reverse_acks = self._wait_acked_targets(b, reverse_id, {peer_a, peer_c})
        self.assertEqual({peer_a, peer_c},
                         {row[0] for row in reverse_acks if row[1] == "acked"})

        # Long chat uses the production 8-fragment selective-ACK windows. 8700
        # ASCII bytes produce 29 fragments with the current 300-byte fragment body.
        long_body = "L" * 8700
        long_id, _created_at, _state = self._send_chat(a, long_body)
        self._wait_message(b, peer_a, long_body, timeout=10)
        self._wait_message(c, peer_a, long_body, timeout=10)
        long_acks = self._wait_acked_targets(a, long_id, {peer_b, peer_c}, timeout=20,
                                                    expected_fragment_count=29)
        for peer_id in (peer_b, peer_c):
            row = next(item for item in long_acks if item[0] == peer_id)
            self.assertEqual("acked", row[1])
            self.assertEqual(29, row[2])
            # A final durable chat.ack is the terminal delivery proof. It may
            # arrive before every selective fragment ACK has been dispatched
            # through the bounded ACK lane, so the historical bitmap is allowed
            # to remain partial and must not be rewritten as synthetic evidence.
            self.assertEqual(29, len(row[3]))
            self.assertTrue(set(row[3]).issubset({"0", "1"}))

        # Re-inject the exact authenticated short packet twice over a real UDP
        # socket.  The production receive handler must ACK both deliveries while
        # its durable message key prevents a second persisted row.
        created_rows = self._db_rows(
            a["db"], "SELECT created_at_ms FROM lan_outbox WHERE message_id=?", (message_id,))
        packet = {
            "type": "chat.message", "sender_peer_id": peer_a,
            "sender_peer_type": "server2", "service_id": peer_a,
            "target_peer_id": "*", "message_id": message_id,
            "created_at_ms": created_rows[0][0], "display_name": "duplicate-test",
            "body": short_body,
        }
        raw = encode_packet(packet, UDP_SECRET)
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as injector:
            injector.settimeout(2)
            injector.sendto(raw, ("127.0.0.1", b["udp"]))
            injector.sendto(raw, ("127.0.0.1", b["udp"]))
            received_acks = []
            deadline = time.monotonic() + 3
            while len(received_acks) < 2 and time.monotonic() < deadline:
                try:
                    ack_raw, _address = injector.recvfrom(4096)
                    ack = decode_packet(ack_raw, UDP_SECRET)
                    if ack.get("type") == "chat.ack" and ack.get("message_id") == message_id:
                        received_acks.append(ack)
                except socket.timeout:
                    break
        self.assertEqual(2, len(received_acks), "duplicate deliveries should still receive idempotent ACKs")
        duplicate_rows = self._db_rows(
            b["db"],
            "SELECT COUNT(*) FROM received_chat_messages "
            "WHERE receiver_scope='server2' AND sender=? AND message_key=?",
            (peer_a, message_id))
        self.assertEqual(1, duplicate_rows[0][0], "duplicate datagrams must not duplicate durable chat rows")

        # Bad HMAC must be rejected before the production packet handler mutates storage.
        forged = encode_packet({
            "type": "chat.message", "sender_peer_id": "forged-peer",
            "sender_peer_type": "server2", "service_id": "forged-peer",
            "target_peer_id": "*", "message_id": "forged-message-id",
            "created_at_ms": int(time.time() * 1000), "display_name": "forged",
            "body": "must-not-persist",
        }, "different-test-secret")
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as injector:
            injector.sendto(forged, ("127.0.0.1", b["udp"]))
        deadline = time.monotonic() + 0.5
        while time.monotonic() < deadline:
            rows = self._db_rows(
                b["db"],
                "SELECT COUNT(*) FROM received_chat_messages "
                "WHERE receiver_scope='server2' AND sender='forged-peer' "
                "AND message_key='forged-message-id'")
            if rows and rows[0][0] == 0:
                time.sleep(0.05)
            else:
                break
        self.assertEqual(0, rows[0][0], "unauthenticated UDP packets must never reach durable storage")

    @classmethod
    def _stop_processes(cls):
        for process in getattr(cls, "processes", []):
            if process.poll() is None:
                try:
                    if os.name == "nt":
                        process.send_signal(signal.CTRL_BREAK_EVENT)
                    else:
                        process.terminate()
                except Exception:
                    process.kill()
        for process in getattr(cls, "processes", []):
            if process.poll() is None:
                try:
                    process.wait(timeout=8)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait(timeout=5)
        for handle in getattr(cls, "log_handles", []):
            try:
                handle.close()
            except Exception:
                pass

    @classmethod
    def tearDownClass(cls):
        cls._stop_processes()
        cls.temp_root.cleanup()


class RealTransferTcpSocketEndToEndTests(unittest.TestCase):
    def test_authenticated_real_tcp_offer_missing_chunk_resume_and_completion(self):
        with tempfile.TemporaryDirectory(prefix="lan-real-tcp-transfer-") as temp:
            root = Path(temp)
            store = TransferStore(str(root / "receiver.sqlite3"),
                                  TransferLimits(chunk_size_bytes=4096))
            filesystem = TransferFilesystem(
                store, str(root / "staging"), str(root / "received"))
            errors = []
            now_ms = lambda: int(time.time() * 1000)

            def authorize(sock, _address):
                return authenticate_tcp_server(
                    sock, "receiver", TCP_SECRET,
                    authorize_peer=lambda peer_id: peer_id == "sender")

            server = TransferTcpServer(
                store, filesystem, local_peer_id="receiver",
                authenticate_peer=authorize, now_ms=now_ms,
                host="127.0.0.1", port=0, max_connections=1,
                socket_timeout_seconds=5, max_frames=12,
                on_error=errors.append,
            ).start()
            payload = bytes((index * 37) % 256 for index in range(8193))
            transfer_id = "real-tcp-resume-001"
            offer = TransferOffer(
                transfer_id, "sender", "receiver", "three-node-proof.bin",
                len(payload), hashlib.sha256(payload).hexdigest(),
                now_ms(), "application/octet-stream")
            metadata = {
                "filename": offer.filename, "size_bytes": offer.size_bytes,
                "sha256": offer.sha256, "created_at_ms": offer.created_at_ms,
                "mime_type": offer.mime_type, "chunk_size_bytes": 4096,
            }
            try:
                connection = connect_transfer_peer(
                    "127.0.0.1", server.address[1],
                    authenticate_peer=lambda sock: authenticate_tcp_client(
                        sock, "sender", "receiver", TCP_SECRET),
                    timeout_seconds=5)
                with connection:
                    self.assertEqual("receiver", connection.peer_id)
                    send_frame(connection.sock, TransferFrame(
                        "offer", transfer_id, "sender", "receiver",
                        metadata=metadata), connection.session_secret)
                    offer_ack = recv_frame(
                        connection.sock, connection.session_secret,
                        expected_sender_peer_id="receiver",
                        expected_target_peer_id="sender")
                    self.assertEqual("offer_ack", offer_ack.kind)
                    self.assertEqual("offered", offer_ack.metadata["state"])
                    self.assertEqual(3, offer_ack.metadata["total_chunks"])

                    store.transition(transfer_id, TransferState.ACCEPTED, now_ms())
                    store.transition(transfer_id, TransferState.TRANSFERRING, now_ms())

                    # Deliberately omit chunk 1 to exercise the real TCP missing-page
                    # request/response, then resume and verify the complete file.
                    for index in (0, 2):
                        chunk = payload[index * 4096:(index + 1) * 4096]
                        send_frame(connection.sock, TransferFrame(
                            "chunk", transfer_id, "sender", "receiver",
                            index=index, payload=chunk), connection.session_secret)
                        ack = recv_frame(
                            connection.sock, connection.session_secret,
                            expected_sender_peer_id="receiver",
                            expected_target_peer_id="sender")
                        self.assertEqual("chunk_ack", ack.kind)
                        self.assertEqual(index, ack.metadata["index"])

                    send_frame(connection.sock, TransferFrame(
                        "complete", transfer_id, "sender", "receiver"),
                        connection.session_secret)
                    missing = recv_frame(
                        connection.sock, connection.session_secret,
                        expected_sender_peer_id="receiver",
                        expected_target_peer_id="sender")
                    self.assertEqual("missing", missing.kind)
                    self.assertEqual([1], missing.metadata["indexes"])
                    self.assertFalse(missing.metadata["more"])

                    chunk = payload[4096:8192]
                    send_frame(connection.sock, TransferFrame(
                        "chunk", transfer_id, "sender", "receiver",
                        index=1, payload=chunk), connection.session_secret)
                    chunk_ack = recv_frame(
                        connection.sock, connection.session_secret,
                        expected_sender_peer_id="receiver",
                        expected_target_peer_id="sender")
                    self.assertEqual("chunk_ack", chunk_ack.kind)

                    send_frame(connection.sock, TransferFrame(
                        "complete", transfer_id, "sender", "receiver"),
                        connection.session_secret)
                    complete = recv_frame(
                        connection.sock, connection.session_secret,
                        expected_sender_peer_id="receiver",
                        expected_target_peer_id="sender")
                    self.assertEqual("complete", complete.kind)
                    self.assertEqual("completed", complete.metadata["state"])

                record = store.get_transfer(transfer_id)
                self.assertEqual(TransferState.COMPLETED, record.state)
                # The production filesystem prefixes a stable transfer-key hash
                # to the sanitized filename to prevent cross-transfer collisions.
                received_files = list(filesystem.received_root.glob("*-three-node-proof.bin"))
                self.assertEqual(1, len(received_files))
                received_file = received_files[0]
                self.assertEqual(payload, received_file.read_bytes())
                self.assertFalse(errors, "real TCP listener reported unexpected session errors")
            finally:
                server.shutdown()


if __name__ == "__main__":
    unittest.main()
