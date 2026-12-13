"""
============================================================
chat.py — 局域网对讲机 Web 前端（代理/独立双模，v2-only）
------------------------------------------------------------
构建批次 : 20261122-P2P-r2
协议版本 : v2-only
最后修改 : 2026-11-22（v2-only；安全文本渲染；peer challenge 与 ACK）
------------------------------------------------------------
本轮约束 : 独立模式不依赖 server2；使用带 message_id 的 v2 聊天帧，响应随机 nonce peer challenge；服务 peer ID 持久化保存，进程重启后保持不变。
改动记录（倒序，仅列最近 3 条，更早见 CHANGELOG.txt）:
  2026-11-12 22:45  v2.0 通道可视化 + v2.0.1 架构优化 + 修复版本常量
  2026-11-11 19:45  注释规范统一（无逻辑改动）
============================================================
"""

import socket
import atexit
import signal
import threading
import datetime
import json
import re
_json = json
import hashlib
import time                                      # [F1] 子网广播重试间隔需要
import uuid
import urllib.request
import os
import sqlite3
import logging
from logging.handlers import RotatingFileHandler
from http.server import BaseHTTPRequestHandler, HTTPServer

# ================= 配置区 =================
def _read_env_port(name, default):
    raw = os.environ.get(name)
    if raw is None or not raw.strip():
        return int(default)
    try:
        value = int(raw)
    except ValueError as exc:
        raise ValueError("{} must be an integer port".format(name)) from exc
    if not 1 <= value <= 65535:
        raise ValueError("{} must be between 1 and 65535".format(name))
    return value


def _read_env_port_value(raw, name):
    try:
        value = int(raw)
    except ValueError as exc:
        raise ValueError("{} contains a non-integer port".format(name)) from exc
    if not 1 <= value <= 65535:
        raise ValueError("{} contains a port outside 1..65535".format(name))
    return value


def _read_peer_ports():
    ports = [UDP_DEVICE_PORT]
    raw = os.environ.get("DF_LAN_PEER_UDP_PORTS", "8887,8888,8889,8890")
    for item in raw.split(","):
        item = item.strip()
        if item:
            port = _read_env_port_value(item, "DF_LAN_PEER_UDP_PORTS")
            if port not in ports:
                ports.append(port)
    return tuple(port for port in ports if port != UDP_PORT)


WEB_PORT = _read_env_port("DF_CHAT_WEB_PORT", 8082)
UDP_DEVICE_PORT = _read_env_port("DF_CHAT_UDP_DEVICE_PORT", 8888)
UDP_PORT = _read_env_port("DF_CHAT_UDP_LISTEN_PORT", 8890)
UDP_LISTENER_SOCKET = None
_V2_STOP_EVENT = threading.Event()
UDP_CHAT_SEND_LOCK = threading.Lock()
_V2_RECOVERY_RETRY_PEERS = set()
_V2_FRAGMENT_WINDOW_PEERS = set()
_V2_RECOVERY_RETRY_LOCK = threading.Lock()
_V2_RECOVERY_WAKE_EVENT = threading.Event()
_V2_RECOVERY_INFLIGHT = set()
_V2_RECOVERY_WORKER_STARTED = False
_V2_RECOVERY_SCHEMA_READY = False


RESCUE_SECRET = "your_private_secret_key"  # ⚠️ 必须与手机端一致
from lan_p2p_core import LanP2PStorageError, is_supported_peer_udp_port, assemble_chat_fragments, store_incoming_chat_fragment, load_incoming_chat_fragments, record_outgoing_fragment_ack, load_outgoing_fragment_targets_for_peer, send_outgoing_fragment_window, build_authenticated_chat_fragment_packets, send_discovery_fragment_window, build_chat_discovery_destinations, max_peer_id_budget_probe, load_stable_peer_id, record_peer, decode_packet, encode_packet, persist_outgoing_message, acknowledge_outgoing_message, load_pending_outgoing_for_peer, mark_outgoing_attempt, send_outgoing_packet, BoundedPacketDispatcher, list_known_peers, peer_endpoint_matches, outgoing_ack_endpoint_matches, list_known_peer_snapshot, send_startup_peer_beacon, complete_peer_challenge, send_directed_peer_challenge, validate_incoming_message_claim, is_outgoing_discovery_pending, send_outbox_to_active_peers, send_broadcast_packet_with_retries, send_discovery_broadcast_with_retries, load_active_pending_targets, begin_outgoing_discovery_window, ensure_outbox_retry_schema, prepare_outgoing_peer_recovery, next_peer_recovery_eligible_at_ms, list_due_outgoing_peers, next_outgoing_retry_due_at_ms, recovery_scan_wait_timeout_seconds, scan_recovery_peer_snapshot, classify_recovery_scan_error, recovery_scan_retry_delay_seconds, process_recovery_work_batch, supervise_recovery_worker, packet_service_identity_matches
CHAT_DB = os.environ.get(
    "DF_CHAT_DB_PATH",
    os.path.join(os.path.dirname(os.path.abspath(__file__)), "chat_history.sqlite3"))
PEER_NODE_ID = load_stable_peer_id(CHAT_DB, "chat.py")
SERVER2_URL = os.environ.get("DF_CHAT_SERVER2_URL", "http://127.0.0.1:8080").rstrip("/")
SERVER2_HEALTH_URL = os.environ.get(
    "DF_CHAT_HEALTH_URL", SERVER2_URL.replace(":8080", ":8081"))
CHAT_MODE = os.environ.get("DF_CHAT_MODE", "auto").strip().lower()
if CHAT_MODE not in ("auto", "standalone", "proxy"):
    raise ValueError("DF_CHAT_MODE must be auto, standalone, or proxy")

BUILD_VERSION = "20261122-P2P-r2"
PROTOCOL_VERSION = 2
COMPONENT = "CH"
RUNTIME_INSTANCE_ID = uuid.uuid4().hex
CONFIG_FINGERPRINT_INPUT = {
    "web_port": WEB_PORT,
    "udp_listen_port": UDP_PORT,
    "udp_device_port": UDP_DEVICE_PORT,
    "mode": CHAT_MODE,
    "peer_ports": list(_read_peer_ports()),
}


def _build_identity_fields():
    config_fingerprint = hashlib.sha256(
        _json.dumps(CONFIG_FINGERPRINT_INPUT, sort_keys=True,
                    separators=(",", ":")).encode("utf-8")
    ).hexdigest()[:16]
    git_commit = os.environ.get("DF_GIT_COMMIT", "unavailable").strip() or "unavailable"
    if git_commit != "unavailable" and not re.fullmatch(r"[0-9a-fA-F]{7,40}", git_commit):
        git_commit = "unavailable"
    build_dirty = os.environ.get("DF_BUILD_DIRTY", "unavailable").strip().lower()
    if build_dirty not in ("true", "false", "unavailable"):
        build_dirty = "unavailable"
    return {
        "component": COMPONENT,
        "build_version": BUILD_VERSION,
        "protocol_version": PROTOCOL_VERSION,
        "git_commit": git_commit,
        "build_time_gmt8": os.environ.get("DF_BUILD_TIME_GMT8", "unavailable").strip() or "unavailable",
        "build_dirty": build_dirty,
        "runtime_instance_id": RUNTIME_INSTANCE_ID,
        "config_fingerprint": config_fingerprint,
    }
# ==========================================

PROXY_MODE = False          # 由启动时探测决定
print_lock = threading.Lock()

# Bounded, privacy-safe diagnostics for standalone chat.py operation.
_DIAG_LOG_PATH = os.environ.get(
    "DF_CHAT_DIAG_LOG_PATH",
    os.path.join(os.path.dirname(os.path.abspath(__file__)), "chat_runtime.log"))
_DIAG_LOGGER = logging.getLogger("chat.runtime")
_DIAG_LOGGER.setLevel(logging.INFO)
_DIAG_LOGGER.propagate = False
if not _DIAG_LOGGER.handlers:
    try:
        _diag_handler = RotatingFileHandler(
            _DIAG_LOG_PATH, maxBytes=4 * 1024 * 1024,
            backupCount=4, encoding="utf-8")
    except OSError:
        _diag_handler = logging.StreamHandler()
    _diag_handler.setFormatter(logging.Formatter(
        "%(asctime)s %(levelname)s [%(threadName)s] %(message)s"))
    _DIAG_LOGGER.addHandler(_diag_handler)

_DIAG_ALLOWED_FIELDS = frozenset((
    "peer_id", "message_id", "source_ip", "source_port",
    "destination_ip", "destination_port", "bytes", "listen_port",
    "packet_type", "status", "is_new", "accepted", "persisted",
    "active_route", "sent_endpoint_route", "discovery_window",
    "acknowledged", "error_type", "lane", "component", "build_version",
    "protocol_version", "git_commit", "build_time_gmt8", "build_dirty",
    "runtime_instance_id", "config_fingerprint", "pid", "mode",
    "proxy_mode", "web_port", "udp_listen_port"
))


def _diag_event(event, level=logging.INFO, **fields):
    """Emit bounded structured events; only explicitly safe metadata is retained."""
    safe_fields = []
    for key, value in sorted(fields.items()):
        if key not in _DIAG_ALLOWED_FIELDS:
            continue
        rendered = str(value).replace("\\n", " ").replace("\\r", " ")[:160]
        safe_fields.append("{}={}".format(key, rendered))
    try:
        suffix = " " + " ".join(safe_fields) if safe_fields else ""
        _DIAG_LOGGER.log(level, "%s%s", str(event)[:80], suffix)
    except Exception:
        # Diagnostics must never take down the listener or message handler.
        return


def _claim_chat_message(sender, message_id, content):
    """Persist independent chat-mode message body and ID before ACK."""
    key = str(message_id or content or "")
    if not key:
        return None
    now = time.time()
    display_time = datetime.datetime.now().strftime("%H:%M:%S")
    try:
        conn = sqlite3.connect(CHAT_DB, timeout=5)
        try:
            conn.execute("PRAGMA busy_timeout=5000")
            conn.execute("""CREATE TABLE IF NOT EXISTS received_chat_messages (
                receiver_scope TEXT NOT NULL, sender TEXT NOT NULL, message_key TEXT NOT NULL,
                content TEXT NOT NULL, received_at REAL NOT NULL, display_time TEXT NOT NULL,
                PRIMARY KEY(receiver_scope, sender, message_key))""")
            conn.execute("BEGIN IMMEDIATE")
            cur = conn.execute("""INSERT OR IGNORE INTO received_chat_messages
                (receiver_scope,sender,message_key,content,received_at,display_time)
                VALUES(?,?,?,?,?,?)""", ("chat.py", str(sender), key, str(content), now, display_time))
            claim = validate_incoming_message_claim(
                conn, cur.rowcount, "chat.py", str(sender), key, str(content))
            if claim is None:
                conn.rollback()
                print("⚠️ chat.py message_id payload conflict; refusing stored ACK")
                return None
            conn.commit()
            return claim
        finally:
            conn.close()
    except Exception as e:
        print(f"⚠️ 聊天消息持久化失败，本条不确认: {type(e).__name__}")
        return None


def _load_chat_history():
    try:
        conn = sqlite3.connect(CHAT_DB, timeout=5)
        try:
            conn.execute("PRAGMA busy_timeout=5000")
            conn.execute("""CREATE TABLE IF NOT EXISTS received_chat_messages (
                receiver_scope TEXT NOT NULL, sender TEXT NOT NULL, message_key TEXT NOT NULL,
                content TEXT NOT NULL, received_at REAL NOT NULL, display_time TEXT NOT NULL,
                PRIMARY KEY(receiver_scope, sender, message_key))""")
            rows = conn.execute("""SELECT display_time,sender,content FROM received_chat_messages
                WHERE receiver_scope=? ORDER BY received_at DESC LIMIT 100""", ("chat.py",)).fetchall()
            return [{"time": row[0], "sender": row[1], "content": row[2]} for row in reversed(rows)]
        finally:
            conn.close()
    except Exception as e:
        print(f"⚠️ 对讲历史恢复失败: {type(e).__name__}")
        return []


CHAT_MESSAGES = _load_chat_history()

# 极简 HTML 网页（与原来完全一致，无需改动）
HTML_PAGE = """<!DOCTYPE html>
<html><head><meta charset='utf-8'>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
<title>局域网对讲机</title>
<style>
* { -webkit-tap-highlight-color: transparent !important; outline: none !important; box-sizing: border-box; }
body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Helvetica, Arial, sans-serif; margin: 0; background: #f6f8fa; color: #24292f; height: 100vh; display: flex; flex-direction: column; }
.header { background: #fff; border-bottom: 1px solid #d0d7de; padding: 12px 20px; font-weight: 600; font-size: 16px; text-align: center; }
#chatBox { flex: 1; display: flex; flex-direction: column; max-width: 900px; margin: 20px auto; width: 95%; background: #fff; border-radius: 8px; border: 1px solid #d0d7de; box-shadow: 0 2px 8px rgba(0,0,0,0.05); overflow: hidden; }
#chatMessages { flex: 1; overflow-y: auto; padding: 20px; font-size: 14px; line-height: 1.6; }
.chat-msg { margin-bottom: 12px; }
.chat-time { color: #8c959f; font-size: 12px; margin-right: 8px; }
.chat-sender { font-weight: 600; margin-right: 8px; }
.chat-content { background: #f0f3f6; padding: 6px 12px; border-radius: 6px; display: inline-block; word-break: break-all; }
.chat-input-area { display: flex; padding: 15px; border-top: 1px solid #d0d7de; background: #f6f8fa; gap: 10px; }
input[type="text"] { flex: 1; padding: 10px 14px; border: 1px solid #d0d7de; border-radius: 6px; font-size: 15px; }
input[type="text"]:focus { border-color: #0969da; box-shadow: 0 0 0 3px rgba(9,105,218,0.3); }
button { padding: 10px 20px; background: #24292f; color: #fff; border: none; border-radius: 6px; font-size: 15px; font-weight: 600; cursor: pointer; }
button:hover { background: #1b1f24; }
</style>
</head>
<body>
<div class="header">🗣️ 局域网对讲机 (轻量版)</div>
<div id="chatBox">
    <div id="chatMessages"></div>
    <div class="chat-input-area">
        <input type="text" id="chatInput" placeholder="输入消息发送..." onkeypress="handleEnter(event)">
        <button onclick="sendChat()">发送</button>
    </div>
</div>
<script>
var lastLen = 0;
const myName = "Guest_" + Math.floor(Math.random() * 900 + 100);

function handleEnter(e) { if (e.key === 'Enter') sendChat(); }

async function sendChat() {
    let msg = document.getElementById('chatInput').value.trim();
    if(!msg) return;
    document.getElementById('chatInput').value = "";
    await fetch('/send', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({content: msg, sender: myName})
    });
    setTimeout(fetchChatHistory, 200);
}

async function fetchChatHistory() {
    try {
        const res = await fetch('/history');
        const data = await res.json();
        const chatDiv = document.getElementById('chatMessages');

        if (data.length === lastLen) return;
        lastLen = data.length;

        // 使用 DOM + textContent，聊天内容按纯文本显示，防止局域网成员注入 HTML/脚本。
        chatDiv.replaceChildren();
        data.forEach(item => {
            const row = document.createElement("div");
            row.className = "chat-msg";
            const time = document.createElement("span");
            time.className = "chat-time";
            time.textContent = item.time || "";
            const sender = document.createElement("span");
            sender.className = "chat-sender";
            sender.style.color = String(item.sender || "").includes("Guest") ? "#8b949e" : "#0969da";
            sender.textContent = "[" + (item.sender || "Unknown") + "]";
            const content = document.createElement("div");
            content.className = "chat-content";
            content.textContent = item.content || "";
            row.append(time, sender, content);
            chatDiv.appendChild(row);
        });
        chatDiv.scrollTop = chatDiv.scrollHeight;
    } catch(e) {}
    setTimeout(fetchChatHistory, 1500);
}
fetchChatHistory();
</script>
</body></html>"""


def is_server2_running():
    """探测 server2.py 的 Web 端口是否在线（1 秒超时）。"""
    try:
        urllib.request.urlopen(SERVER2_URL + "/api/chat_history", timeout=1)
        return True
    except Exception:
        return False


# [F1] 仅从本机活动接口枚举子网；不探测公网、不猜测 /24。
from lan_p2p_network_paths import enumerate_ipv4_paths, directed_broadcast_addresses


def get_subnet_broadcasts():
    """Return explicit directed broadcasts, with a deterministic harness override."""
    configured = os.environ.get("DF_LAN_DISCOVERY_BROADCAST_ADDRESSES")
    if configured is not None:
        return tuple(dict.fromkeys(
            item.strip() for item in configured.split(",") if item.strip()))
    try:
        return directed_broadcast_addresses(enumerate_ipv4_paths())
    except Exception:
        return ()


def get_subnet_broadcast():
    """Compatibility wrapper for legacy callers; prefer get_subnet_broadcasts()."""
    targets = get_subnet_broadcasts()
    return targets[0] if targets else "255.255.255.255"


def get_peer_discovery_targets():
    """Use the explicit harness targets exclusively; retain production fallback otherwise."""
    targets = list(get_subnet_broadcasts())
    if os.environ.get("DF_LAN_DISCOVERY_BROADCAST_ADDRESSES") is None:
        targets.append("255.255.255.255")
    return tuple(dict.fromkeys(targets))


# [F1] 独立模式聊天广播：逐活动接口定向广播 + 全局广播，每目标有限重试
def broadcast_chat_message(payload_str):
    data = payload_str.encode('utf-8')
    targets = list(get_peer_discovery_targets())

    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
    try:
        for t in targets:
            for target_port in _read_peer_ports():
                for _ in range(3):
                    try:
                        sock.sendto(data, (t, target_port))
                        time.sleep(0.05)
                    except Exception:
                        pass
    finally:
        sock.close()


def send_chat_v2(body, display_name, message_id):
    """Durable standalone chat sender; ACKs return to the bound 8890 listener."""
    # Fixed recipient set includes previously known devices even when their lease expired.
    peer_snapshot = list_known_peer_snapshot(CHAT_DB, "chat.py")
    target_ids = [peer["peer_id"] for peer in peer_snapshot]
    created = int(time.time() * 1000)
    probe = {"type": "chat.message", "sender_peer_id": PEER_NODE_ID,
             "sender_peer_type": "chat.py", "service_id": PEER_NODE_ID,
             "target_peer_id": "*", "message_id": message_id,
             "created_at_ms": created, "display_name": display_name, "body": body}
    try:
        broadcast_bytes = encode_packet(probe, RESCUE_SECRET)
        long_message = False
        if target_ids:
            for peer_id in target_ids:
                targeted = dict(probe)
                targeted["target_peer_id"] = peer_id
                encode_packet(targeted, RESCUE_SECRET)
        else:
            budget = dict(probe)
            budget["target_peer_id"] = max_peer_id_budget_probe()
            encode_packet(budget, RESCUE_SECRET)
    except ValueError:
        try:
            if target_ids:
                for peer_id in target_ids:
                    build_authenticated_chat_fragment_packets(
                        message_id, peer_id, body, created, PEER_NODE_ID, "chat.py",
                        PEER_NODE_ID, RESCUE_SECRET, display_name)
            else:
                build_authenticated_chat_fragment_packets(
                    message_id, max_peer_id_budget_probe(), body, created,
                    PEER_NODE_ID, "chat.py", PEER_NODE_ID, RESCUE_SECRET, display_name)
            broadcast_bytes = None
            long_message = True
        except ValueError:
            return False
    if not persist_outgoing_message(
            CHAT_DB, "chat.py", PEER_NODE_ID, message_id, body, target_ids,
            created, allow_discovery=True):
        return False
    sock = UDP_LISTENER_SOCKET
    if sock is None or sock.fileno() < 0:
        print("⚠️ chat.py UDP listener not ready; message is persisted for retry after peer discovery.")
        return True
    try:
        # Standalone chat.py's all-known-peers action is GROUPCAST. Open its
        # message-scoped discovery window before fixed-target ACKs can change state.
        targets = list(get_peer_discovery_targets())
        destinations = build_chat_discovery_destinations(targets, UDP_PORT)
        if long_message:
            send_discovery_fragment_window(
                sock, CHAT_DB, "chat.py", message_id, body, created,
                destinations, PEER_NODE_ID, "chat.py", PEER_NODE_ID,
                RESCUE_SECRET, send_lock=UDP_CHAT_SEND_LOCK,
                display_name=display_name)
        else:
            send_discovery_broadcast_with_retries(
                sock, CHAT_DB, "chat.py", message_id, broadcast_bytes, destinations,
                send_lock=UDP_CHAT_SEND_LOCK, attempts=3, retry_delay_seconds=0.25)
        if target_ids:
            if long_message:
                active_targets = {
                    peer["peer_id"]: peer
                    for peer in load_active_pending_targets(CHAT_DB, "chat.py", message_id)
                }
                for peer_id in target_ids:
                    peer = active_targets.get(peer_id)
                    if not peer:
                        continue
                    endpoint_ip = peer.get("endpoint_ip") or ""
                    endpoint_port = int(peer.get("endpoint_port") or UDP_DEVICE_PORT)
                    if endpoint_ip and is_supported_peer_udp_port(endpoint_port):
                        send_outgoing_fragment_window(
                            sock, CHAT_DB, "chat.py", message_id, peer["peer_id"],
                            body, created, (endpoint_ip, endpoint_port), PEER_NODE_ID,
                            "chat.py", PEER_NODE_ID, RESCUE_SECRET,
                            send_lock=UDP_CHAT_SEND_LOCK, display_name=display_name,
                            mark_attempt=True, allow_fast_retry=True)
            else:
                # Fixed identities remain immutable; short messages use active routes.
                send_outbox_to_active_peers(
                    sock, CHAT_DB, "chat.py", message_id, probe, RESCUE_SECRET,
                    send_lock=UDP_CHAT_SEND_LOCK, attempts=1, retry_delay_seconds=0.25)
        return True
    except Exception as e:
        print(f"⚠️ chat.py LAN send failed; message remains pending: {type(e).__name__}")
        return True


# UDP 监听线程：仅独立模式启动
def _resume_pending_v2_for_peer(sock, peer_id, addr, recovery_event=False):
    """Replay due durable rows; verified peer recovery is throttled and finite."""
    with _V2_RECOVERY_RETRY_LOCK:
        # Consume a queued event only when this invocation can own the work.
        # If another invocation is active, put it back for the next worker pass.
        queued_recovery_event = peer_id in _V2_RECOVERY_RETRY_PEERS
        _V2_RECOVERY_RETRY_PEERS.discard(peer_id)
        if peer_id in _V2_RECOVERY_INFLIGHT:
            _V2_RECOVERY_RETRY_PEERS.add(peer_id)
            return
        _V2_RECOVERY_INFLIGHT.add(peer_id)
        recovery_event = recovery_event or queued_recovery_event
    try:
        try:
            if recovery_event:
                prepare_outgoing_peer_recovery(CHAT_DB, "chat.py", peer_id)
            pending_rows = load_pending_outgoing_for_peer(
                CHAT_DB, "chat.py", peer_id, limit=10)
            if recovery_event:
                next_eligible_at = next_peer_recovery_eligible_at_ms(CHAT_DB, "chat.py", peer_id)
                if next_eligible_at is not None:
                    with _V2_RECOVERY_RETRY_LOCK:
                        _V2_RECOVERY_RETRY_PEERS.add(peer_id)
        except Exception as e:
            with print_lock:
                print(f"⚠️ chat.py LAN outbox recovery deferred; durable ledger read failed: {type(e).__name__}")
            if recovery_event:
                with _V2_RECOVERY_RETRY_LOCK:
                    _V2_RECOVERY_RETRY_PEERS.add(peer_id)
            return
        for pending in pending_rows:
            chat_packet = {"type": "chat.message", "sender_peer_id": PEER_NODE_ID,
                           "sender_peer_type": "chat.py", "service_id": PEER_NODE_ID,
                           "target_peer_id": peer_id, "message_id": pending["message_id"],
                           "created_at_ms": pending["created_at_ms"],
                           "display_name": "Web_Guest", "body": pending["body"]}
            try:
                target_port = int(pending.get("endpoint_port") or addr[1])
                try:
                    raw = encode_packet(chat_packet, RESCUE_SECRET)
                    long_message = False
                except ValueError:
                    raw = None
                    long_message = True
            except Exception as e:
                with print_lock:
                    print(f"⚠️ chat.py pending chat retry payload preparation failed peer={peer_id}: {type(e).__name__}")
                return
            # Let the fragment sender admit long-message retries only after
            # it has selected a missing flight; short-message admission is unchanged.
            if not long_message:
                try:
                    attempt_admitted = mark_outgoing_attempt(
                        CHAT_DB, pending["message_id"], peer_id,
                        pending["endpoint_ip"], target_port, allow_fast_retry=False)
                except LanP2PStorageError as e:
                    if recovery_event:
                        with _V2_RECOVERY_RETRY_LOCK:
                            _V2_RECOVERY_RETRY_PEERS.add(peer_id)
                    with print_lock:
                        print(f"⚠️ chat.py pending chat attempt admission failed; recovery retained: {type(e).__name__}")
                    return
                if not attempt_admitted:
                    continue
            try:
                if long_message:
                    send_outgoing_fragment_window(
                        sock, CHAT_DB, "chat.py", pending["message_id"], peer_id,
                        pending["body"], pending["created_at_ms"],
                        (pending["endpoint_ip"], target_port), PEER_NODE_ID, "chat.py",
                        PEER_NODE_ID, RESCUE_SECRET, send_lock=UDP_CHAT_SEND_LOCK,
                        display_name="Web_Guest", mark_attempt=True, allow_fast_retry=False)
                else:
                    send_outgoing_packet(
                        sock, raw, (pending["endpoint_ip"], target_port),
                        CHAT_DB, "chat.py", pending["message_id"], peer_id,
                        send_lock=UDP_CHAT_SEND_LOCK)
            except LanP2PStorageError as e:
                # The durable attempt is already consumed; let normal persisted backoff
                # take over instead of force-reopening the same retry epoch.
                with print_lock:
                    print(f"⚠️ chat.py pending chat send stopped; backoff retained: {type(e).__name__}")
                return
            except Exception as e:
                with print_lock:
                    print(f"⚠️ chat.py pending chat retry failed peer={peer_id}: {type(e).__name__}")
                return
    finally:
        with _V2_RECOVERY_RETRY_LOCK:
            # A new event may have arrived during this batch; never erase it here.
            _V2_RECOVERY_INFLIGHT.discard(peer_id)


def _advance_v2_fragment_windows(sock, peer_id, fallback_addr=None, retry_round=False):
    """Advance a completed 8-fragment flight without consuming a retry epoch."""
    try:
        rows = load_outgoing_fragment_targets_for_peer(CHAT_DB, "chat.py", peer_id, limit=50)
    except Exception as exc:
        with print_lock:
            print(f"⚠️ chat.py fragment window load failed: {type(exc).__name__}")
        return
    for row in rows:
        endpoint_ip = row.get("endpoint_ip") or ""
        endpoint_port = int(row.get("endpoint_port") or 0)
        if (not endpoint_ip or not is_supported_peer_udp_port(endpoint_port)) and fallback_addr:
            endpoint_ip, endpoint_port = fallback_addr[0], int(fallback_addr[1])
        if not endpoint_ip or not is_supported_peer_udp_port(endpoint_port):
            continue
        try:
            send_outgoing_fragment_window(
                sock, CHAT_DB, "chat.py", row["message_id"], peer_id,
                row["body"], row["created_at_ms"], (endpoint_ip, endpoint_port),
                PEER_NODE_ID, "chat.py", PEER_NODE_ID, RESCUE_SECRET,
                send_lock=UDP_CHAT_SEND_LOCK, display_name="Web_Guest",
                mark_attempt=retry_round, allow_fast_retry=False)
        except Exception as exc:
            with print_lock:
                print(f"⚠️ chat.py fragment window send failed: {type(exc).__name__}")


def _retry_deferred_v2_peer_recoveries():
    """Event-driven worker for ACK-timeout retries and deferred storage failures."""
    global _V2_RECOVERY_SCHEMA_READY
    consecutive_scan_failures = 0
    next_scan_at_ms = None
    while not _V2_STOP_EVENT.is_set():
        # Persisted retry deadlines replace periodic polling. A new ACK,
        # fragment ACK, peer challenge, or listener publication wakes the worker.
        woke_for_new_work = False
        while next_scan_at_ms is not None:
            remaining = recovery_scan_wait_timeout_seconds(next_scan_at_ms)
            if remaining is None or remaining <= 0:
                break
            woke_for_new_work = _V2_RECOVERY_WAKE_EVENT.wait(remaining)
            if woke_for_new_work:
                next_scan_at_ms = None
                break
        if not woke_for_new_work:
            wait_timeout = recovery_scan_wait_timeout_seconds(next_scan_at_ms)
            _V2_RECOVERY_WAKE_EVENT.wait(wait_timeout)
        # Clear under the producer lock so an event racing the queue snapshot
        # cannot be lost between Event.clear() and draining the peer sets.
        with _V2_RECOVERY_RETRY_LOCK:
            _V2_RECOVERY_WAKE_EVENT.clear()
        if _V2_STOP_EVENT.is_set():
            return
        if not _V2_RECOVERY_SCHEMA_READY:
            try:
                ensure_outbox_retry_schema(CHAT_DB)
                _V2_RECOVERY_SCHEMA_READY = True
            except Exception as exc:
                with print_lock:
                    print(f"⚠️ chat.py LAN retry schema initialization still deferred: {type(exc).__name__}")
                next_scan_at_ms = int(time.time() * 1000) + 4000
                continue
        with _V2_RECOVERY_RETRY_LOCK:
            recovery_event_peers = set(_V2_RECOVERY_RETRY_PEERS)
            fragment_window_peers = set(_V2_FRAGMENT_WINDOW_PEERS)
            _V2_RECOVERY_RETRY_PEERS.clear()
            _V2_FRAGMENT_WINDOW_PEERS.clear()
            pending_peer_ids = set(recovery_event_peers)
        sock = UDP_LISTENER_SOCKET
        if sock is None:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_RECOVERY_RETRY_PEERS.update(recovery_event_peers)
                _V2_FRAGMENT_WINDOW_PEERS.update(fragment_window_peers)
            # Listener publication sets the wake event; no socket/DB polling.
            next_scan_at_ms = None
            continue
        try:
            recovery_scan = scan_recovery_peer_snapshot(
                CHAT_DB, "chat.py", pending_peer_ids, fragment_window_peers,
                socket_is_open=lambda: sock.fileno() >= 0)
            if recovery_scan is None:
                with _V2_RECOVERY_RETRY_LOCK:
                    _V2_RECOVERY_RETRY_PEERS.update(recovery_event_peers)
                    _V2_FRAGMENT_WINDOW_PEERS.update(fragment_window_peers)
                # A closed listener is retried only when a new listener is published.
                next_scan_at_ms = None
                continue
            pending_peer_ids, known_peers = recovery_scan
            if not pending_peer_ids and not fragment_window_peers:
                next_scan_at_ms = next_outgoing_retry_due_at_ms(CHAT_DB, "chat.py")
                continue
        except Exception as exc:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_RECOVERY_RETRY_PEERS.update(recovery_event_peers)
                _V2_FRAGMENT_WINDOW_PEERS.update(fragment_window_peers)
            with print_lock:
                print("⚠️ chat.py LAN recovery retry scan deferred: "
                      "stage={} error={}".format(
                          getattr(exc, "stage", "recovery_scan"),
                          type(exc).__name__))
            consecutive_scan_failures += 1
            failure_class = classify_recovery_scan_error(exc)
            if failure_class == "transient":
                retry_delay = recovery_scan_retry_delay_seconds(
                    consecutive_scan_failures, base_seconds=1.0, max_seconds=15.0)
            else:
                retry_delay = recovery_scan_retry_delay_seconds(
                    consecutive_scan_failures, base_seconds=10.0, max_seconds=60.0)
            with print_lock:
                print("ℹ️ chat.py LAN recovery scan retry scheduled: "
                      "class={} attempt={} delay_seconds={:.1f}".format(
                          failure_class, consecutive_scan_failures, retry_delay))
            next_scan_at_ms = int(time.time() * 1000) + int(retry_delay * 1000)
            continue
        consecutive_scan_failures = 0

        def _advance_fragment_peer(fragment_peer_id):
            peer = known_peers.get(fragment_peer_id)
            fallback_addr = ((peer["endpoint_ip"], int(peer.get("endpoint_port") or 0))
                             if peer and peer.get("endpoint_ip") else None)
            _advance_v2_fragment_windows(sock, fragment_peer_id, fallback_addr)

        completed_fragments, deferred_fragments, fragment_error = process_recovery_work_batch(
            sorted(fragment_window_peers), _advance_fragment_peer)
        if deferred_fragments:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_FRAGMENT_WINDOW_PEERS.update(deferred_fragments)
            with print_lock:
                print("⚠️ chat.py LAN fragment recovery batch deferred: "
                      "completed={} deferred={} error={}".format(
                          len(completed_fragments), len(deferred_fragments),
                          type(fragment_error).__name__ if fragment_error else "none"))

        unresolved_recovery_peers = recovery_event_peers - set(known_peers)
        with _V2_RECOVERY_RETRY_LOCK:
            _V2_RECOVERY_RETRY_PEERS.update(unresolved_recovery_peers)

        def _resume_recovery_peer(peer_id):
            peer = known_peers.get(peer_id)
            if not peer or not peer.get("endpoint_ip"):
                _advance_v2_fragment_windows(sock, peer_id, retry_round=True)
                if peer_id in recovery_event_peers:
                    unresolved_recovery_peers.add(peer_id)
                return
            try:
                target_port = int(peer.get("endpoint_port") or 0)
            except (TypeError, ValueError):
                target_port = 0
            if not is_supported_peer_udp_port(target_port):
                _advance_v2_fragment_windows(sock, peer_id, retry_round=True)
                if peer_id in recovery_event_peers:
                    unresolved_recovery_peers.add(peer_id)
                return
            _resume_pending_v2_for_peer(
                sock, peer_id, (peer["endpoint_ip"], target_port),
                recovery_event=peer_id in recovery_event_peers)

        completed_peers, deferred_peers, peer_error = process_recovery_work_batch(
            sorted(pending_peer_ids), _resume_recovery_peer)
        if deferred_peers:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_RECOVERY_RETRY_PEERS.update(deferred_peers)
            with print_lock:
                print("⚠️ chat.py LAN peer recovery batch deferred: "
                      "completed={} deferred={} error={}".format(
                          len(completed_peers), len(deferred_peers),
                          type(peer_error).__name__ if peer_error else "none"))
        if unresolved_recovery_peers:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_RECOVERY_RETRY_PEERS.update(unresolved_recovery_peers)
        try:
            next_scan_at_ms = next_outgoing_retry_due_at_ms(CHAT_DB, "chat.py")
        except Exception as exc:
            with print_lock:
                print("⚠️ chat.py LAN retry deadline lookup deferred: {}".format(
                    type(exc).__name__))
            next_scan_at_ms = int(time.time() * 1000) + 5000


def _run_v2_recovery_retry_worker():
    """Supervise unexpected worker exits with a stop-aware bounded restart delay."""
    global _V2_RECOVERY_WORKER_STARTED

    def _log_worker_error(exc):
        with print_lock:
            print("⚠️ chat.py LAN recovery worker recovered from unexpected failure: "
                  "{}".format(type(exc).__name__))

    try:
        supervise_recovery_worker(
            _retry_deferred_v2_peer_recoveries,
            stop_event=_V2_STOP_EVENT,
            on_error=_log_worker_error,
            restart_delay_seconds=1.0,
            sleep_fn=_V2_STOP_EVENT.wait)
    finally:
        with _V2_RECOVERY_RETRY_LOCK:
            _V2_RECOVERY_WORKER_STARTED = False


def _start_v2_recovery_retry_worker():
    """Start one worker even if schema migration is temporarily locked; it retries migration."""
    global _V2_RECOVERY_WORKER_STARTED, _V2_RECOVERY_SCHEMA_READY
    try:
        ensure_outbox_retry_schema(CHAT_DB)
        _V2_RECOVERY_SCHEMA_READY = True
    except Exception as exc:
        _V2_RECOVERY_SCHEMA_READY = False
        with print_lock:
            print(f"⚠️ chat.py LAN retry schema initialization deferred to recovery worker: {type(exc).__name__}")
    with _V2_RECOVERY_RETRY_LOCK:
        if _V2_RECOVERY_WORKER_STARTED:
            return
        _V2_RECOVERY_WORKER_STARTED = True
    worker = threading.Thread(target=_run_v2_recovery_retry_worker, daemon=True,
                               name="lan-v2-recovery-retry")
    try:
        worker.start()
        _V2_RECOVERY_WAKE_EVENT.set()
    except Exception:
        with _V2_RECOVERY_RETRY_LOCK:
            _V2_RECOVERY_WORKER_STARTED = False
        raise


def _handle_authenticated_v2_packet(envelope, sock, addr):
    packet_type = envelope.get("type")
    sender = str(envelope.get("sender_peer_id") or "")
    if sender == PEER_NODE_ID:
        return
    display_sender = str(envelope.get("display_name") or sender)
    if packet_type == "peer.hello":
        nonce = str(envelope.get("nonce") or "")
        if (not sender or not nonce
                or not is_supported_peer_udp_port(addr[1])):
            return
        # Receipt proves inbound reachability only. Keep the route suspect until
        # our own nonce-bound challenge receives a matching peer.ack.
        if not record_peer(CHAT_DB, "chat.py", sender,
                           envelope.get("sender_peer_type", "unknown"),
                           envelope.get("service_id", ""), addr[0], addr[1], "suspect"):
            print(f"⚠️ chat.py peer HELLO persistence failed; withholding peer.ack")
            return
        reply = {"type": "peer.ack", "sender_peer_id": PEER_NODE_ID,
                 "sender_peer_type": "chat.py", "service_id": PEER_NODE_ID,
                 "reply_nonce": nonce, "listen_port": UDP_PORT}
        try:
            sock.sendto(encode_packet(reply, RESCUE_SECRET), addr)
        except OSError:
            return
        # Normal HELLO triggers a reverse challenge. challenge_only receives only
        # the response; it must not activate the source endpoint on this side.
        if not envelope.get("challenge_only", False):
            send_directed_peer_challenge(
                sock, CHAT_DB, "chat.py", PEER_NODE_ID, "chat.py",
                PEER_NODE_ID, RESCUE_SECRET, UDP_PORT,
                sender, addr[0], addr[1])
        return
    if packet_type == "peer.ack":
        reply_nonce = str(envelope.get("reply_nonce") or "")
        if reply_nonce and complete_peer_challenge(
                CHAT_DB, "chat.py", reply_nonce, sender, addr[0], addr[1],
                envelope.get("sender_peer_type", "unknown"),
                envelope.get("service_id", "")):
            # Keep the UDP receive loop free for incoming messages and ACKs.
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_RECOVERY_RETRY_PEERS.add(sender)
            _V2_RECOVERY_WAKE_EVENT.set()
        return
    if packet_type == "chat.fragment.ack":
        if not packet_service_identity_matches(envelope, sender):
            return
        message_id = str(envelope.get("message_id") or "")
        target = str(envelope.get("target_peer_id") or "")
        fragment_index = envelope.get("fragment_index")
        if (target != PEER_NODE_ID or envelope.get("status") != "received"
                or not sender or type(fragment_index) is not int
                or not is_supported_peer_udp_port(addr[1])):
            return
        active_route = peer_endpoint_matches(CHAT_DB, "chat.py", sender, addr[0], addr[1])
        sent_endpoint_route = outgoing_ack_endpoint_matches(
            CHAT_DB, "chat.py", message_id, sender, addr[0], addr[1])
        discovery_flight = fragment_index < 8 and is_outgoing_discovery_pending(
            CHAT_DB, "chat.py", message_id)
        if not (active_route or sent_endpoint_route or discovery_flight):
            return
        try:
            bitmap = record_outgoing_fragment_ack(
                CHAT_DB, "chat.py", message_id, sender, fragment_index,
                addr[0], int(addr[1]))
        except LanP2PStorageError as exc:
            print(f"⚠️ chat.py fragment ACK persistence failed: {type(exc).__name__}")
            return
        if bitmap is not None:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_FRAGMENT_WINDOW_PEERS.add(sender)
            _V2_RECOVERY_WAKE_EVENT.set()
        return
    if packet_type == "chat.ack":
        if not packet_service_identity_matches(envelope, sender):
            return
        message_id = str(envelope.get("message_id") or "")
        target = str(envelope.get("target_peer_id") or "")
        active_route = peer_endpoint_matches(CHAT_DB, "chat.py", sender, addr[0], addr[1])
        sent_endpoint_route = outgoing_ack_endpoint_matches(
            CHAT_DB, "chat.py", message_id, sender, addr[0], addr[1])
        discovery_pending = is_outgoing_discovery_pending(
            CHAT_DB, "chat.py", message_id)
        accepted = bool(target == PEER_NODE_ID and envelope.get("status") == "stored"
                        and sender and is_supported_peer_udp_port(addr[1])
                        and (active_route or sent_endpoint_route or discovery_pending))
        _diag_event("chat_ack_received", peer_id=sender, message_id=message_id,
                    source_ip=addr[0], source_port=addr[1], accepted=accepted,
                    active_route=active_route, sent_endpoint_route=sent_endpoint_route,
                    discovery_window=discovery_pending)
        if accepted:
            acknowledged = acknowledge_outgoing_message(
                CHAT_DB, "chat.py", message_id, sender)
            _diag_event("chat_ack_persisted", peer_id=sender, message_id=message_id,
                        acknowledged=bool(acknowledged))
        return
    if packet_type == "chat.fragment":
        target = envelope.get("target_peer_id", "*")
        message_id = str(envelope.get("message_id") or "")
        if (target not in ("*", PEER_NODE_ID) or not sender or not message_id
                or not is_supported_peer_udp_port(addr[1])):
            return
        try:
            stored = store_incoming_chat_fragment(CHAT_DB, "chat.py", sender, envelope)
        except LanP2PStorageError as exc:
            print(f"⚠️ chat.py fragment persistence failed: {type(exc).__name__}")
            return
        if stored == "rejected":
            return
        fragment_index = int(envelope.get("fragment_index", -1))
        fragment_ack = {"type": "chat.fragment.ack", "sender_peer_id": PEER_NODE_ID,
                        "sender_peer_type": "chat.py", "service_id": PEER_NODE_ID,
                        "target_peer_id": sender, "message_id": message_id,
                        "fragment_index": fragment_index, "status": "received"}
        if stored != "complete_duplicate":
            try:
                sock.sendto(encode_packet(fragment_ack, RESCUE_SECRET), addr)
            except OSError:
                return
        cached = load_incoming_chat_fragments(CHAT_DB, "chat.py", sender, message_id)
        if not cached or len(cached) != int(envelope.get("fragment_count", -1)):
            return
        try:
            body = assemble_chat_fragments(cached)
        except ValueError as exc:
            print(f"⚠️ chat.py fragment reassembly failed: {type(exc).__name__}")
            return
        claim_result = _claim_chat_message(sender, message_id, body)
        if claim_result is None:
            return
        record_peer(CHAT_DB, "chat.py", sender,
                    envelope.get("sender_peer_type", "unknown"),
                    envelope.get("service_id", ""), addr[0], addr[1], "suspect")
        final_ack = {"type": "chat.ack", "sender_peer_id": PEER_NODE_ID,
                     "sender_peer_type": "chat.py", "service_id": PEER_NODE_ID,
                     "target_peer_id": sender, "message_id": message_id, "status": "stored"}
        try:
            sock.sendto(encode_packet(final_ack, RESCUE_SECRET), addr)
        except OSError:
            return
        if not claim_result:
            return
        ts = datetime.datetime.now().strftime("%H:%M:%S")
        with print_lock:
            print(f"\\n🗣️ [对讲机] {display_sender} 说: {body}")
            CHAT_MESSAGES.append({"time": ts, "sender": display_sender, "content": body})
            if len(CHAT_MESSAGES) > 100: CHAT_MESSAGES.pop(0)
        return
    if packet_type != "chat.message":
        return
    target = envelope.get("target_peer_id", "*")
    if target not in ("*", PEER_NODE_ID):
        return
    message_id = str(envelope.get("message_id") or "")
    body = str(envelope.get("body") or "")
    if not sender or not message_id:
        return
    # Every authenticated v2 message is persisted before it can receive a stored ACK.
    # Display names are presentation metadata, never sender identity or a persistence bypass.
    claim_result = _claim_chat_message(sender, message_id, body)
    if claim_result is None:
        _diag_event("chat_message_persist_rejected", logging.WARNING,
                    peer_id=sender, message_id=message_id,
                    source_ip=addr[0], source_port=addr[1])
        return
    _diag_event("chat_message_persisted", peer_id=sender, message_id=message_id,
                is_new=bool(claim_result), source_ip=addr[0], source_port=addr[1])
    record_peer(CHAT_DB, "chat.py", sender, envelope.get("sender_peer_type", "unknown"),
                envelope.get("service_id", ""), addr[0], addr[1], "suspect")
    ack_packet = {"type": "chat.ack", "sender_peer_id": PEER_NODE_ID,
                  "sender_peer_type": "chat.py", "service_id": PEER_NODE_ID,
                  "target_peer_id": sender, "message_id": message_id, "status": "stored"}
    try:
        ack_bytes = encode_packet(ack_packet, RESCUE_SECRET)
        ack_sent = sock.sendto(ack_bytes, addr)
        _diag_event("chat_ack_sent", peer_id=sender, message_id=message_id,
                    bytes=ack_sent, destination_ip=addr[0], destination_port=addr[1])
    except OSError as ack_error:
        _diag_event("chat_ack_send_failed", logging.WARNING,
                    peer_id=sender, message_id=message_id,
                    destination_ip=addr[0], destination_port=addr[1],
                    error_type=type(ack_error).__name__)
    if not claim_result:
        _diag_event("chat_duplicate_message_suppressed", peer_id=sender,
                    message_id=message_id)
        return
    ts = datetime.datetime.now().strftime("%H:%M:%S")
    with print_lock:
        print(f"\\n🗣️ [对讲机] {display_sender} 说: {body}")
        CHAT_MESSAGES.append({"time": ts, "sender": display_sender, "content": body})
        if len(CHAT_MESSAGES) > 100: CHAT_MESSAGES.pop(0)


_V2_PACKET_DISPATCHER = BoundedPacketDispatcher(
    _handle_authenticated_v2_packet,
    "chat.py",
    on_error=lambda exc, lane: print(
        "LAN packet handler failed (chat.py/" + lane + "): " + type(exc).__name__))


def _handle_process_signal(signum, frame):
    _V2_STOP_EVENT.set()
    _V2_RECOVERY_WAKE_EVENT.set()
    sock = UDP_LISTENER_SOCKET
    if sock is not None:
        try:
            sock.close()
        except OSError:
            pass
    raise SystemExit(128 + int(signum))


def _install_shutdown_handlers():
    signal.signal(signal.SIGTERM, _handle_process_signal)
    signal.signal(signal.SIGINT, _handle_process_signal)


atexit.register(_V2_PACKET_DISPATCHER.close)


def udp_listener():
    global UDP_LISTENER_SOCKET
    while not _V2_STOP_EVENT.is_set():
        udp_sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        udp_sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        udp_sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
        try:
            udp_sock.bind(('0.0.0.0', UDP_PORT))
            udp_sock.settimeout(0.5)
            if not _V2_PACKET_DISPATCHER.start():
                raise RuntimeError("LAN packet dispatcher workers did not become ready")
            UDP_LISTENER_SOCKET = udp_sock
            _V2_RECOVERY_WAKE_EVENT.set()
            _start_v2_recovery_retry_worker()
            subnet_broadcasts = list(get_peer_discovery_targets())
            announced = send_startup_peer_beacon(
                udp_sock, PEER_NODE_ID, "chat.py", PEER_NODE_ID, RESCUE_SECRET,
                UDP_PORT, list(_read_peer_ports()),
                list(dict.fromkeys(subnet_broadcasts)),
                db_path=CHAT_DB, receiver_scope="chat.py")
            print(f"🎧 UDP 监听已启动 (端口 {UDP_PORT})，等待对讲机消息...")
            print(f"📡 chat.py startup peer beacon sent={announced}")
            while not _V2_STOP_EVENT.is_set():
                # [B2] 1024 → 4096，避免长消息被 UDP 层截断
                try:
                    data, addr = udp_sock.recvfrom(4096)
                except socket.timeout:
                    continue
                if data[:1] == b"{":
                    _diag_event("udp_v2_packet_received", source_ip=addr[0],
                                source_port=addr[1], bytes=len(data), listen_port=UDP_PORT)
                    try:
                        envelope = decode_packet(data, RESCUE_SECRET)
                    except ValueError as decode_error:
                        _diag_event("udp_v2_packet_rejected", logging.WARNING,
                                    source_ip=addr[0], source_port=addr[1],
                                    bytes=len(data), listen_port=UDP_PORT,
                                    error_type=type(decode_error).__name__)
                        envelope = None
                    if envelope is not None:
                        packet_type = envelope.get("type", "unknown")
                        _diag_event("udp_v2_packet_authenticated", source_ip=addr[0],
                                    source_port=addr[1], bytes=len(data),
                                    listen_port=UDP_PORT, packet_type=packet_type)
                        if not _V2_PACKET_DISPATCHER.submit(envelope, udp_sock, addr):
                            _diag_event("udp_v2_dispatch_queue_full", logging.WARNING,
                                        source_ip=addr[0], source_port=addr[1],
                                        listen_port=UDP_PORT, packet_type=packet_type)
                            print("⚠️ chat.py LAN packet queue full; sender retry required: " + str(packet_type))
                        continue
        except OSError as e:
            if _V2_STOP_EVENT.is_set():
                break
            if e.errno in (98, 10048) or "Address already in use" in str(e):
                print(f"❌ UDP {UDP_PORT} 暂时被占用，10s 后重试: {e}")
                time.sleep(10)
            else:
                print(f"❌ UDP 监听异常，5s 后重试: {e}")
                time.sleep(5)
        except Exception as e:
            if _V2_STOP_EVENT.is_set():
                break
            print(f"❌ UDP 监听异常，5s 后重试: {e}")
            time.sleep(5)
        finally:
            if UDP_LISTENER_SOCKET is udp_sock:
                UDP_LISTENER_SOCKET = None
            try: udp_sock.close()
            except Exception: pass


def _runtime_health_snapshot():
    db_ok = False
    try:
        conn = sqlite3.connect(CHAT_DB, timeout=1)
        conn.execute("SELECT 1").fetchone()
        conn.close()
        db_ok = True
    except Exception:
        pass
    dispatcher_ready = _V2_PACKET_DISPATCHER.is_ready
    if PROXY_MODE:
        try:
            with urllib.request.urlopen(SERVER2_HEALTH_URL + "/health", timeout=1) as response:
                backend = json.loads(response.read().decode("utf-8", errors="replace"))
            udp_ready = bool(backend.get("ready"))
        except Exception:
            udp_ready = False
    else:
        udp_ready = bool(UDP_LISTENER_SOCKET is not None and dispatcher_ready)
    ready = bool(db_ok and udp_ready)
    return {"status": "ok" if ready else "degraded", "alive": True,
            "ready": ready, "db_status": "ok" if db_ok else "error",
            "udp_status": "ready" if udp_ready else "not_ready",
            "dispatcher_ready": dispatcher_ready, "proxy_mode": bool(PROXY_MODE)}


class RequestHandler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path in ("/health", "/ready"):
            health = _runtime_health_snapshot()
            status = 200 if self.path == "/health" or health["ready"] else 503
            body = json.dumps(health, ensure_ascii=False).encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        if self.path == '/history':
            if PROXY_MODE:
                # 代理模式：从 server2.py 拉取
                try:
                    raw = urllib.request.urlopen(SERVER2_URL + "/api/chat_history", timeout=3).read()
                    payload = json.loads(raw)
                    out = json.dumps(payload.get("messages", []))
                except Exception:
                    out = json.dumps([])
            else:
                with print_lock:
                    out = json.dumps(CHAT_MESSAGES)
            self.send_response(200)
            self.send_header('Content-Type', 'application/json')
            self.send_header('Access-Control-Allow-Origin', '*')
            self.end_headers()
            self.wfile.write(out.encode('utf-8'))
        else:
            self.send_response(200)
            self.send_header('Content-Type', 'text/html; charset=utf-8')
            self.end_headers()
            self.wfile.write(HTML_PAGE.encode('utf-8'))

    def do_POST(self):
        if self.path == '/send':
            # [F2] json.loads 加保护，非法 body 不再抛 500
            try:
                length = int(self.headers.get('Content-Length', 0))
                body = self.rfile.read(length).decode('utf-8', errors='ignore')
                data = json.loads(body) if body else {}
            except Exception:
                self.send_response(400)
                self.send_header('Content-Type', 'application/json')
                self.end_headers()
                self.wfile.write(b'{"status":"bad_request"}')
                return

            sender = str(data.get("sender", "Web_Guest"))[:64]
            content = str(data.get("content", ""))
            # [F3] content 截断到 4000 字符，避免单条 UDP 包撑爆 MTU
            if len(content) > 4000:
                content = content[:4000]

            if content:
                if PROXY_MODE:
                    # 代理模式：交给 server2.py 的 /api/control 统一广播 + 记录
                    try:
                        req = urllib.request.Request(
                            SERVER2_URL + "/api/control",
                            data=json.dumps({
                                "action": "chat_msg",
                                "payload": content,
                                "target_ip": "all"
                            }).encode('utf-8'),
                            headers={"Content-Type": "application/json"})
                        urllib.request.urlopen(req, timeout=3)
                    except Exception as e:
                        print(f"❌ 代理发送失败: {e}")
                else:
                    # 独立模式：先验证单个 UDP 数据包可编码，再写本地历史并发送。
                    ts = datetime.datetime.now().strftime("%H:%M:%S")
                    message_id = str(uuid.uuid4())
                    packet = {"type": "chat.message", "sender_peer_id": PEER_NODE_ID,
                              "sender_peer_type": "chat.py", "service_id": PEER_NODE_ID,
                              "target_peer_id": "*", "message_id": message_id,
                              "created_at_ms": int(time.time() * 1000),
                              "display_name": sender, "body": content}
                    try:
                        encoded_packet = encode_packet(packet, RESCUE_SECRET)
                    except ValueError:
                        try:
                            build_authenticated_chat_fragment_packets(
                                message_id, "*", content, packet["created_at_ms"],
                                PEER_NODE_ID, "chat.py", PEER_NODE_ID,
                                RESCUE_SECRET, sender)
                            encoded_packet = None
                        except ValueError:
                            self.send_response(413)
                            self.send_header('Content-Type', 'application/json')
                            self.end_headers()
                            self.wfile.write(b'{"status":"message_too_large"}')
                            return
                    local_saved = _claim_chat_message(sender, message_id, content)
                    if local_saved is None:
                        print("⚠️ 本机网页消息历史持久化失败，仍按原有方式发送")
                    with print_lock:
                        print(f"\n💻 [网页] {sender} 说: {content}")
                        CHAT_MESSAGES.append({"time": ts, "sender": sender, "content": content})
                        if len(CHAT_MESSAGES) > 100: CHAT_MESSAGES.pop(0)
                    # 逐设备单播优先；无已知成员时才使用子网广播。
                    if not send_chat_v2(content, sender, message_id):
                        self.send_response(503)
                        self.send_header('Content-Type', 'application/json')
                        self.end_headers()
                        self.wfile.write(b'{"status":"outbox_persistence_failed"}')
                        return

            self.send_response(200)
            self.send_header('Content-Type', 'application/json')
            self.send_header('Access-Control-Allow-Origin', '*')
            self.end_headers()
            self.wfile.write(b'{"status":"ok"}')

    def log_message(self, format, *args):
        pass


if __name__ == '__main__':
    _install_shutdown_handlers()
    PROXY_MODE = (CHAT_MODE == "proxy" or
                   (CHAT_MODE == "auto" and is_server2_running()))
    if CHAT_MODE == "proxy" and not is_server2_running():
        raise RuntimeError("DF_CHAT_MODE=proxy but configured server2 endpoint is unavailable")
    _diag_event("chat_startup", **_build_identity_fields(),
                pid=os.getpid(), mode=CHAT_MODE, proxy_mode=PROXY_MODE,
                web_port=WEB_PORT, udp_listen_port=UDP_PORT)

    print("=" * 50)
    if PROXY_MODE:
        print("🔗 检测到 server2.py 在线 → chat.py 进入【代理模式】")
        print(f"   聊天记录从 {SERVER2_URL}/api/chat_history 拉取")
        print(f"   发送走 {SERVER2_URL}/api/control (action=chat_msg)")
        print("   不再 bind UDP 8888，与 server2.py 零冲突")
        print("   提示：启动后 server2.py 若重启/掉线，本进程不会自动切换模式，需重启 chat.py")
    else:
        print("🔌 未检测到 server2.py → chat.py 进入【独立模式】")
        print(f"   自行监听 UDP {UDP_PORT}，广播目标端口: {_read_peer_ports()}")
        subnet = get_subnet_broadcast()
        print(f"   当前子网广播地址: {subnet if subnet != '255.255.255.255' else '(未检测到内网 IP，仅全局广播)'}")
        threading.Thread(target=udp_listener, daemon=True).start()
    print(f"👉 浏览器访问: http://127.0.0.1:{WEB_PORT}")
    print("=" * 50)

    server = HTTPServer(('0.0.0.0', WEB_PORT), RequestHandler)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        _V2_STOP_EVENT.set()
        _V2_RECOVERY_WAKE_EVENT.set()
        _V2_PACKET_DISPATCHER.close()
        print("\n👋 退出。")
