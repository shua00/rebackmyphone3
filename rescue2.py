#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
============================================================
rescue2.py — 局域网救援/调试终端（Ultimate v2 协议）
------------------------------------------------------------
构建批次 : 20261216-DIAG-PULL-r1
协议版本 : v2-only
最后修改 : 2026-12-16（Rescue2 一键诊断 ZIP 拉取与校验）
------------------------------------------------------------
本轮约束 : 保留救援、ADB、日志与陪护能力；LAN 对讲使用 v2 JSON chat.message/chat.ack 和稳定 message_id；响应随机 nonce peer challenge；服务 peer ID 持久化保存。
改动记录（倒序，仅列最近 3 条，更早见 CHANGELOG.txt）:
  2026-11-20 1:30  v2.0.2 新增p远程陪伴特权推流
  2026-11-13 00:30  v2.0.2 紧急三连击 + ADB 安装工具箱 + 并发防弹
  2026-11-12 22:45  v2.0 通道可视化 + v2.0.1 架构优化 + 修复版本常量
  2026-11-11 19:45  注释规范统一（无逻辑改动）
============================================================
"""

"""
DeviceFinder 局域网救援/调试终端 (Ultimate 终极完全体)
============================================================
版本：见 BUILD_VERSION 常量（YYYYMMDD-HHMM 构建时间戳）
核心架构：原生 Socket + ThreadingHTTPServer + ThreadPool 探测 + ADB 跨端控制
============================================================

【一、核心功能】
- 内置接收端 9090：HTTP 上报/日志接收，浏览器访问 / 可健康检查
- 局域网扫描：ARP 表优先 + 全网段探测，多网卡场景遍历所有本机网段
- 多设备定向：单播 / 子网广播 / 全局广播 三档，按 IP 或设备编号选择
- 拉日志：并发下发 + 统一等待 30s，结果汇总缺失清单
- 对讲机：LAN 使用 v2 JSON chat.message/chat.ack，逐消息 ID 持久化、逐 peer 确认；PC 自身消息不记入手机设备列表
- UDP 8888 监听：断线自愈，指数退避重试，避免端口被占用后永久失聪

【二、协议 v2-only】
- 悬浮留言 custom_msg：继续使用独立 FIND_ME_FLOAT 通道，不并入对讲 Inbox/历史
- LAN 对讲 chat_msg：发送 v2 JSON chat.message，携带稳定 message_id；接收后持久化再回 chat.ack
- 逐设备确认：按 peer_id 记录 ACK，只补发未确认目标；重试沿用原 message_id
- 发现握手：peer.hello/peer.ack 使用随机 nonce；启动监听后一次性广播，不做周期性高频扫描
- FIND_ME_CHAT_LOCK/UNLOCK：仅是原有聊天窗口锁定控制命令，不是聊天消息协议，继续保留
- 版本上报  ：_handle_report 记录 build_version / protocol_version 到 DISCOVERED_DEVICES
- 设备列表  ：show_devices / 选择目标列表 显示 build_version，便于分辨新旧 APK

【三、ADB 超级调试台 (E 菜单) - 稳定防弹版】
- 🔧 一键注入：前台豁免、隐藏权限、白名单
- 📦 极速安装：自动扫描最新 APK，支持签名冲突/防卸载装甲自动强卸重装
- 🩸 生命周期：强制停止、清空数据、拉起界面
- 📸 媒体抓取：截屏、录屏直接保存到电脑
- 🩺 深度体检：抓取系统属性、内核版本、开机时长、后台状态、传感器、基站
- 📥 物理拉日志：无视手机休眠，通过 exec-out 瞬间抽干本地日志
- 🛠️ 指令发射：模拟开机广播、断网、发 ACTION
- 🔍 权限检查：强制 UTF-8 解析，防止 Windows GBK 报错闪退
- 🛡️ Root Shell：通过 su 请求目标设备 Root 授权，获批后提供不设命令白名单的交互式 Shell

【四、未来功能预演 (T 菜单)】
- 🏃 传感器探底：一键获取硬件层全量传感器（气压计/计步器/光线）
- 🛰️ 基站探底：抓取 CellIdentity，预演 LBS 基站反查
- 📍 缓存探底：查看系统底层最后已知位置，预演 FMD 降级定位

【五、Termux 加速与运行提示】
    pkg install iproute2 net-tools android-tools
扫描从 15s 降到 3s（ip neigh / arp 表可用，无需全网段盲扫）。
Termux 运行前强烈建议执行：termux-wake-lock

【重要提醒】
- 测试扫描/拉日志/悬浮窗时，手机必须保持亮屏（锁屏时 HTTP 上报和悬浮窗被系统限制）
- 端口 8888 被 server2.py/chat.py 占用时，监听会 10 秒自愈重试，不会永久失聪
- 拉日志不能用广播地址（代码会拦截并提示），必须选具体设备编号或 all
- 手机切 4G 后 source_ip 会变公网 IP，但 source_ip_lan 保留最后局域网 IP，
  显示与单播目标优先 source_ip_lan，能正常控制回局域网
"""

import socket
import atexit
import signal
import time
import sqlite3
import uuid
import sys
import json as _json
import gzip
import io
import hashlib
from build_identity import load_build_identity
import os
import re
import subprocess
import shlex
import threading
import concurrent.futures
import urllib.request
import tempfile
import zipfile
import shutil
import logging
from logging.handlers import RotatingFileHandler
from http.server import BaseHTTPRequestHandler
from urllib.parse import urlparse, parse_qs
from datetime import datetime

# 解决 Windows 下 stdout 编码报错问题
if sys.platform == "win32":
    try:
        sys.stdout.reconfigure(encoding='utf-8')
        sys.stderr.reconfigure(encoding='utf-8')
    except AttributeError:
        pass

try:
    from http.server import ThreadingHTTPServer
except ImportError:
    import socketserver
    from http.server import HTTPServer
    class ThreadingHTTPServer(socketserver.ThreadingMixIn, HTTPServer):
        daemon_threads = True
        allow_reuse_address = True

# ============================================================
# 脚本自身元数据 (Script Metadata)
# ============================================================
BUILD_VERSION = "20261216-1700"
PROTOCOL_VERSION = 2
PACKAGE_NAME = "com.example.devicefinder"

# ===== 配置区 =====
RESCUE_SECRET = "your_private_secret_key"
from lan_p2p_network_paths import enumerate_ipv4_paths, directed_broadcast_addresses
from lan_p2p_core import LanP2PStorageError, is_supported_peer_udp_port, assemble_chat_fragments, store_incoming_chat_fragment, load_incoming_chat_fragments, record_outgoing_fragment_ack, load_outgoing_fragment_targets_for_peer, send_outgoing_fragment_window, build_authenticated_chat_fragment_packets, send_discovery_fragment_window, build_chat_discovery_destinations, max_peer_id_budget_probe, is_outgoing_discovery_pending, load_stable_peer_id, record_peer, decode_packet, encode_packet, persist_outgoing_message, acknowledge_outgoing_message, load_pending_outgoing_for_peer, mark_outgoing_attempt, send_outgoing_packet, BoundedPacketDispatcher, list_known_peers, peer_endpoint_matches, outgoing_ack_endpoint_matches, list_known_peer_snapshot, send_startup_peer_beacon, complete_peer_challenge, send_directed_peer_challenge, validate_incoming_message_claim, send_outbox_to_active_peers, send_broadcast_packet_with_retries, send_discovery_broadcast_with_retries, load_active_pending_targets, begin_outgoing_discovery_window, ensure_outbox_retry_schema, prepare_outgoing_peer_recovery, next_peer_recovery_eligible_at_ms, list_due_outgoing_peers, next_outgoing_retry_due_at_ms, recovery_scan_wait_timeout_seconds, scan_recovery_peer_snapshot, process_recovery_work_batch, classify_recovery_scan_error, recovery_scan_retry_delay_seconds, packet_service_identity_matches, configure_udp_listener_socket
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


def _read_peer_ports():
    ports = [UDP_DEVICE_PORT]
    raw = os.environ.get("DF_LAN_PEER_UDP_PORTS", "8887,8888,8889,8890")
    for item in raw.split(","):
        item = item.strip()
        if not item:
            continue
        try:
            port = int(item)
        except ValueError as exc:
            raise ValueError("DF_LAN_PEER_UDP_PORTS contains a non-integer port") from exc
        if not 1 <= port <= 65535:
            raise ValueError("DF_LAN_PEER_UDP_PORTS contains a port outside 1..65535")
        if port not in ports:
            ports.append(port)
    return tuple(port for port in ports if port != UDP_PORT)


DEFAULT_SERVER_URL = "http://dingwei.bai001.de5.net/api/report"
DEFAULT_CONFIG_URL = "https://your-config-url.com/config.txt"
LOG_PORT = _read_env_port("DF_RESCUE_LOG_PORT", 9090)
UDP_DEVICE_PORT = _read_env_port("DF_RESCUE_UDP_DEVICE_PORT", 8888)
UDP_PORT = _read_env_port("DF_RESCUE_UDP_LISTEN_PORT", 8889)  # 独立监听端口

COMPONENT = "RS"
RUNTIME_INSTANCE_ID = uuid.uuid4().hex
CONFIG_FINGERPRINT_INPUT = {
    "log_port": LOG_PORT,
    "udp_device_port": UDP_DEVICE_PORT,
    "udp_listen_port": UDP_PORT,
    "peer_ports": list(_read_peer_ports()),
}


def _build_identity_fields():
    config_fingerprint = hashlib.sha256(
        _json.dumps(CONFIG_FINGERPRINT_INPUT, sort_keys=True,
                    separators=(",", ":")).encode("utf-8")
    ).hexdigest()[:16]
    return load_build_identity(
        COMPONENT, BUILD_VERSION, PROTOCOL_VERSION, __file__,
        RUNTIME_INSTANCE_ID, config_fingerprint
    )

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


LOG_DIR = "received_logs"

# ============================================================
# 智能表情自适应策略 (兼容 Windows CMD/IDLE)
# ============================================================
USE_EMOJI = True
if os.name == "nt":
    if not os.environ.get("WT_SESSION"):
        USE_EMOJI = False

class I:
    ok   = "✅" if USE_EMOJI else "[成功]"
    err  = "❌" if USE_EMOJI else "[错误]"
    warn = "⚠️" if USE_EMOJI else "[警告]"
    send = "📡" if USE_EMOJI else "[发送]"
    recv = "📥" if USE_EMOJI else "[接收]"
    loc  = "📍" if USE_EMOJI else "[定位]"
    chat = "🗣️" if USE_EMOJI else "[对讲]"
    dev  = "📱" if USE_EMOJI else "[设备]"
    term = "🛠️" if USE_EMOJI else ">>"
    ping = "💡" if USE_EMOJI else "[提示]"
    doc  = "🩺" if USE_EMOJI else "[体检]"

# ===== 全局状态 =====
DISCOVERED_DEVICES = {}
_state_lock = threading.Lock()
RECEIVED_REPORTS = 0
RECEIVED_LOGS = 0
RECEIVED_DIAGNOSTICS = 0
RECEIVER_OK = False
UDP_OK = False
_LAST_UDP_MSG = {}
_LAST_UDP_MSG_TTL = 10
_CHAT_DEDUP_DB = os.environ.get(
    "DF_RESCUE_DB_PATH",
    os.path.join(os.path.dirname(os.path.abspath(__file__)), "chat_dedup.sqlite3"))
PEER_NODE_ID = load_stable_peer_id(_CHAT_DEDUP_DB, "rescue2")
_CHAT_DEDUP_LOCK = threading.Lock()
print_lock = threading.Lock()  # v2.0.2 补丁：全局打印锁，防多线程输出错乱

# Bounded local diagnostics: never write packet bodies, chat content or credentials.
_DIAG_LOG_PATH = os.environ.get(
    "DF_RESCUE_DIAG_LOG_PATH",
    os.path.join(os.path.dirname(os.path.abspath(__file__)), "rescue2_runtime.log"))
_DIAG_LOGGER = logging.getLogger("rescue2.runtime")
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


def _diag_event(event, level=logging.INFO, **fields):
    """Write bounded structured diagnostics while filtering sensitive field names."""
    safe_fields = []
    blocked = ("secret", "token", "password", "body", "content", "payload", "raw", "auth")
    for key, value in sorted(fields.items()):
        if any(part in key.lower() for part in blocked):
            continue
        rendered = str(value).replace("\\n", " ").replace("\\r", " ")[:240]
        safe_fields.append("{}={}".format(key, rendered))
    suffix = " " + " ".join(safe_fields) if safe_fields else ""
    _DIAG_LOGGER.log(level, "%s%s", event, suffix)


def _diag_exception(event, **fields):
    """Call inside an except block to retain a traceback in the rotating log."""
    _diag_event(event, logging.ERROR, **fields)
    _DIAG_LOGGER.exception("traceback event=%s", event)


def classify_diagnostic_upload(data):
    """Classify an uploaded payload without trusting its filename or MIME type."""
    if not data.startswith(b"PK\x03\x04"):
        return "log", ()
    try:
        with zipfile.ZipFile(io.BytesIO(data), "r") as archive:
            bad_member = archive.testzip()
            names = set(archive.namelist())
            required = {"manifest.json", "collection_status.json",
                        "reports/diagnostic_history.json"}
            if bad_member is not None:
                return "invalid_zip", tuple(sorted(names))
            if not required.issubset(names):
                return "zip", tuple(sorted(names))

            # A CRC-valid ZIP is not enough: verify that its three diagnostic
            # control documents are parseable and match the current bundle schema.
            try:
                manifest = _json.loads(archive.read("manifest.json").decode("utf-8"))
                collection = _json.loads(
                    archive.read("collection_status.json").decode("utf-8"))
                history = _json.loads(
                    archive.read("reports/diagnostic_history.json").decode("utf-8"))
            except (UnicodeDecodeError, ValueError, KeyError):
                return "zip", tuple(sorted(names))

            if (not isinstance(manifest, dict)
                    or manifest.get("bundleSchemaVersion") != 2
                    or not isinstance(collection, dict)
                    or collection.get("schemaVersion") != 1
                    or not isinstance(history, dict)
                    or history.get("schemaVersion") != 1
                    or not isinstance(history.get("reports"), list)):
                return "zip", tuple(sorted(names))

            manifest_entries = manifest.get("entries")
            if not isinstance(manifest_entries, list):
                return "zip", tuple(sorted(names))
            manifest_hashes = {}
            for entry in manifest_entries:
                if not isinstance(entry, dict):
                    continue
                path = entry.get("path")
                digest = entry.get("sha256")
                byte_count = entry.get("bytes")
                if (isinstance(path, str) and isinstance(digest, str)
                        and re.fullmatch(r"[0-9a-f]{64}", digest)
                        and isinstance(byte_count, int) and byte_count >= 0):
                    manifest_hashes[path] = (digest, byte_count)
            for path in ("collection_status.json",
                         "reports/diagnostic_history.json"):
                expected = manifest_hashes.get(path)
                if expected is None:
                    return "zip", tuple(sorted(names))
                content = archive.read(path)
                if (len(content) != expected[1]
                        or hashlib.sha256(content).hexdigest() != expected[0]):
                    return "zip", tuple(sorted(names))
            return "diagnostic", tuple(sorted(names))
    except Exception:
        return "invalid_zip", ()

def _on_v2_dispatch_error(exc, lane):
    _diag_exception("v2_dispatch_failed", lane=lane,
                    error_type=type(exc).__name__)



def _restore_chat_history():
    """Return the last 20 messages accepted by rescue2 for terminal recovery."""
    try:
        conn = sqlite3.connect(_CHAT_DEDUP_DB, timeout=5)
        try:
            conn.execute("PRAGMA busy_timeout=5000")
            conn.execute("""CREATE TABLE IF NOT EXISTS received_chat_messages (
                receiver_scope TEXT NOT NULL, sender TEXT NOT NULL, message_key TEXT NOT NULL,
                content TEXT NOT NULL, received_at REAL NOT NULL, display_time TEXT NOT NULL,
                PRIMARY KEY(receiver_scope, sender, message_key))""")
            return conn.execute("""SELECT display_time,sender,content FROM received_chat_messages
                WHERE receiver_scope=? ORDER BY received_at DESC LIMIT 20""",
                ("rescue2",)).fetchall()[::-1]
        finally:
            conn.close()
    except Exception as e:
        _diag_exception("chat_history_restore_failed", error_type=type(e).__name__)
        with print_lock:
            print(f"{I.warn} 对讲历史恢复失败: {type(e).__name__}")
        return []


def _claim_chat_message(sender, message_id, content):
    """Persist body and ID atomically in a receiver-specific namespace before ACK."""
    key = str(message_id or content or "")
    if not key: return None
    now = time.time()
    display_time = time.strftime("%H:%M:%S", time.localtime(now))
    try:
        with _CHAT_DEDUP_LOCK:
            conn = sqlite3.connect(_CHAT_DEDUP_DB, timeout=5)
            try:
                conn.execute("PRAGMA busy_timeout=5000")
                conn.execute("""CREATE TABLE IF NOT EXISTS received_chat_messages (
                    receiver_scope TEXT NOT NULL, sender TEXT NOT NULL, message_key TEXT NOT NULL,
                    content TEXT NOT NULL, received_at REAL NOT NULL, display_time TEXT NOT NULL,
                    PRIMARY KEY(receiver_scope, sender, message_key))""")
                conn.execute("BEGIN IMMEDIATE")
                cur = conn.execute("""INSERT OR IGNORE INTO received_chat_messages
                    (receiver_scope,sender,message_key,content,received_at,display_time) VALUES(?,?,?,?,?,?)""",
                    ("rescue2", str(sender), key, str(content), now, display_time))
                claim = validate_incoming_message_claim(
                    conn, cur.rowcount, "rescue2", str(sender), key, str(content))
                if claim is None:
                    conn.rollback()
                    with print_lock:
                        print("⚠️ rescue2 message_id payload conflict; refusing stored ACK")
                    return None
                conn.commit()
                return claim
            finally: conn.close()
    except Exception as e:
        _diag_exception("chat_message_persist_failed", error_type=type(e).__name__)
        with print_lock: print(f"⚠️ 聊天消息持久化失败，本条不确认: {type(e).__name__}")
        return None

# ===== 环境检测 =====
def is_termux():
    return "com.termux" in os.environ.get("PREFIX", "") or "TERMUX_VERSION" in os.environ

def env_name():
    if os.name == "nt": return "Windows"
    if is_termux(): return "Termux (Android)"
    return "Linux"

# ===== 基础工具 =====
def is_valid_ip(ip):
    parts = ip.split(".")
    if len(parts) != 4: return False
    try: return all(0 <= int(p) <= 255 for p in parts)
    except Exception: return False

def is_valid_url(url):
    if not url: return False
    if "://" not in url: return False
    if len(url) < 10: return False
    return True

def _get_counter(wait_type):
    with _state_lock:
        return RECEIVED_REPORTS if wait_type == "report" else RECEIVED_LOGS

def get_local_ip():
    for target in [("8.8.8.8", 80), ("114.114.114.114", 53)]:
        try:
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.settimeout(1)
            s.connect(target)
            ip = s.getsockname()[0]
            s.close()
            if ip and not ip.startswith("127.") and ip != "0.0.0.0": return ip
        except Exception: pass
    try:
        with open("/proc/net/fib_trie", "r") as f:
            lines = f.readlines()
        for i, line in enumerate(lines):
            if "LOCAL" in line and i > 0:
                m = re.search(r"(\d+\.\d+\.\d+\.\d+)", lines[i - 1])
                if m:
                    ip = m.group(1)
                    if is_valid_ip(ip) and not ip.startswith("127.") and not ip.endswith(".0"): return ip
    except Exception: pass
    if os.name == "nt":
        try:
            result = subprocess.run(["ipconfig"], capture_output=True, encoding="utf-8", errors="ignore", timeout=3)
            for match in re.finditer(r"IPv4.*?[:：]\s*(\d+\.\d+\.\d+\.\d+)", result.stdout):
                ip = match.group(1)
                if is_valid_ip(ip) and not ip.startswith("127."): return ip
        except Exception: pass
    return "127.0.0.1"

def get_network_prefix(ip):
    parts = ip.split(".")
    if len(parts) == 4: return ".".join(parts[:3])
    return "192.168.1"

def get_all_local_ips():
    ips = []
    seen = set()
    def _add(ip):
        if is_valid_ip(ip) and not ip.startswith("127.") and not ip.endswith(".0") and ip not in seen:
            seen.add(ip)
            ips.append(ip)
    try:
        with open("/proc/net/fib_trie", "r") as f:
            lines = f.readlines()
        for i, line in enumerate(lines):
            if "LOCAL" in line and i > 0:
                m = re.search(r"(\d+\.\d+\.\d+\.\d+)", lines[i - 1])
                if m: _add(m.group(1))
    except Exception: pass
    if not ips:
        try:
            result = subprocess.run(["ip", "-4", "addr"], capture_output=True, encoding="utf-8", errors="ignore", timeout=3)
            for line in result.stdout.split("\n"):
                line = line.strip()
                if line.startswith("inet ") and "127.0.0.1" not in line:
                    parts = line.split()
                    if len(parts) >= 2: _add(parts[1].split("/")[0])
        except Exception: pass
    if os.name == "nt" and not ips:
        try:
            result = subprocess.run(["ipconfig"], capture_output=True, encoding="utf-8", errors="ignore", timeout=3)
            for match in re.finditer(r"IPv4.*?[:：]\s*(\d+\.\d+\.\d+\.\d+)", result.stdout):
                _add(match.group(1))
        except Exception: pass
    return ips


def get_subnet_broadcasts():
    """Enumerate active-interface broadcasts, with a deterministic harness override."""
    configured = os.environ.get("DF_LAN_DISCOVERY_BROADCAST_ADDRESSES")
    if configured is not None:
        return list(dict.fromkeys(
            item.strip() for item in configured.split(",") if item.strip()))
    try:
        return list(directed_broadcast_addresses(enumerate_ipv4_paths()))
    except Exception:
        return []


def get_subnet_broadcast():
    """Compatibility fallback for older call sites."""
    targets = get_subnet_broadcasts()
    return targets[0] if targets else "255.255.255.255"


def _is_private_ip(ip):
    if not is_valid_ip(ip): return False
    parts = [int(p) for p in ip.split(".")]
    if parts[0] == 10: return True
    if parts[0] == 172 and 16 <= parts[1] <= 31: return True
    if parts[0] == 192 and parts[1] == 168: return True
    return False

# ===== UDP 发送 =====
def send_udp(command_str, target_ip="255.255.255.255", quiet=False, no_retry=False):
    if isinstance(target_ip, (list, tuple)):
        if not target_ip:
            if not quiet: print(f"{I.warn} 无有效目标，未发送")
            _diag_event("udp_tx_skipped", reason="empty_target_list")
            return
        for ip in target_ip: send_udp(command_str, ip, quiet=quiet, no_retry=no_retry)
        return
    command_type = str(command_str).split(":", 1)[0][:64]
    is_broadcast = (target_ip == "255.255.255.255") or target_ip.endswith(".255")
    send_times = 1 if no_retry else (3 if is_broadcast else 2)
    gap = 0.5 if is_broadcast else 0.15
    sent_count = 0
    _diag_event("udp_tx_start", target=target_ip, port=UDP_DEVICE_PORT,
                command_type=command_type, attempts=send_times, broadcast=is_broadcast)
    if not quiet: print(f"\\n{I.send} 发送指令至 {target_ip}: {command_type}")
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
        for i in range(send_times):
            try:
                sock.sendto(command_str.encode('utf-8'), (target_ip, UDP_DEVICE_PORT))
                sent_count += 1
            except Exception as e:
                _diag_exception("udp_tx_failed", target=target_ip, port=UDP_DEVICE_PORT,
                                command_type=command_type, attempt=i + 1,
                                error_type=type(e).__name__)
                if not quiet: print(f"   [{i+1}/{send_times}] 发送失败: {type(e).__name__}")
                break
            if not quiet and send_times > 1: print(f"   [{i+1}/{send_times}] 发送中...")
            if i < send_times - 1: time.sleep(gap)
    except Exception as e:
        _diag_exception("udp_tx_socket_failed", target=target_ip, port=UDP_DEVICE_PORT,
                        error_type=type(e).__name__)
        raise
    finally:
        sock.close()
    _diag_event("udp_tx_complete", target=target_ip, port=UDP_DEVICE_PORT,
                command_type=command_type, sent=sent_count, attempts=send_times)
    if not quiet: print(f"{I.ok} 发送完毕。")

def wait_for_response(before, wait_sec, wait_type):
    start = time.time()
    while time.time() - start < wait_sec:
        time.sleep(0.1)
        if _get_counter(wait_type) > before: return time.time() - start
    return None

def send_udp_and_wait(command_str, target_ip="255.255.255.255", wait_sec=15, wait_type="report"):
    if wait_type is None:
        send_udp(command_str, target_ip)
        return
    before = _get_counter(wait_type)
    send_udp(command_str, target_ip)
    is_broadcast = isinstance(target_ip, str) and (target_ip == "255.255.255.255" or target_ip.endswith(".255"))
    mode_desc = "广播" if is_broadcast else ("多台单播" if isinstance(target_ip, (list, tuple)) else "单播")
    if not is_broadcast:
        elapsed = wait_for_response(before, wait_sec, wait_type)
        print(f"{I.ok} {mode_desc}收到响应（{elapsed:.1f}s）" if elapsed else f"{I.warn} {mode_desc}超时未响应")
        return
    elapsed = wait_for_response(before, 5, wait_type)
    if elapsed is not None:
        print(f"{I.ok} 广播收到响应（{elapsed:.1f}s）")
        return
    with _state_lock:
        known = [(dev_id, info.get("source_ip_lan") or info.get("source_ip") or info.get("ip")) for dev_id, info in DISCOVERED_DEVICES.items() if (info.get("source_ip_lan") or info.get("source_ip") or info.get("ip")) not in (None, "", "0.0.0.0")]
    if not known:
        print(f"{I.warn} 广播无响应，且无已知设备")
        return
    print(f"{I.warn} 广播无响应，尝试对 {len(known)} 台设备单播...")
    for dev_id, ip in known:
        before = _get_counter(wait_type)
        send_udp(command_str, ip, quiet=True)
        elapsed = wait_for_response(before, 3, wait_type)
        if elapsed is not None:
            print(f"{I.ok} {dev_id} 响应（{elapsed:.1f}s）")
            return
    print(f"{I.warn} 所有设备未响应")

def choose_targets_multi(prompt="选择目标 (编号/逗号/all/回车全选/0返回/IP/scan): "):
    """Select UDP targets consistently; explicit cancel never becomes broadcast."""
    with _state_lock:
        devices = dict(DISCOVERED_DEVICES)
    dev_list = list(devices.items())
    if devices:
        print("\n当前已知设备（{} 台）：".format(len(devices)))
        now = time.time()
        for i, (dev_id, info) in enumerate(dev_list, 1):
            ip = info.get("source_ip_lan") or info.get("source_ip") or info.get("ip", "?")
            batt = "{}%".format(info.get("battery", "?"))
            last = max(info.get("last_seen", 0), info.get("last_log", 0), info.get("last_chat", 0))
            ago = max(0, int(now - last))
            ago_str = "{}秒前".format(ago) if ago < 60 else ("{}分钟前".format(ago // 60) if ago < 3600 else "{}小时前".format(ago // 3600))
            tag = "" if info.get("last_seen", 0) > 0 else " [仅UDP]"
            print("  {}. {:<26} ({:<15}){:<10} {:<8} {}".format(i, dev_id, ip, tag, batt, ago_str))
    else: print("\n当前没有已知设备")
    print("\n请选择目标: 编号(1,2)/all/回车全选/0返回/IP/scan")
    choice = input(prompt).strip()
    lowered = choice.lower()
    if lowered in ("0", "q", "quit", "back", "返回", "取消"):
        print("{} 已取消目标选择。".format(I.ping)); return []
    if not choice:
        if not devices:
            print("{} 未发现已知设备，按回车将使用 UDP 广播；输入 0 可取消。".format(I.warn))
            return ["255.255.255.255"]
        selected = [(info.get("source_ip_lan") or info.get("source_ip") or info.get("ip")) for info in devices.values()]
        selected = [ip for ip in selected if ip not in (None, "", "0.0.0.0")]
        if not selected: print("{} 已知设备没有可用 IP，操作已取消。".format(I.warn))
        return selected
    if lowered == "scan":
        scan_lan_devices(); return choose_targets_multi(prompt)
    if lowered in ("all", "*", "全部", "所有"):
        if not devices: return ["255.255.255.255"]
        selected = [(info.get("source_ip_lan") or info.get("source_ip") or info.get("ip")) for info in devices.values()]
        selected = [ip for ip in selected if ip not in (None, "", "0.0.0.0")]
        if not selected: print("{} 已知设备没有可用 IP，操作已取消。".format(I.warn))
        return selected
    if is_valid_ip(choice): return [choice]
    try:
        parts = [part.strip() for part in choice.replace("，", ",").split(",")]
        if not parts or any(not part.isdigit() for part in parts): raise ValueError("请输入有效设备编号、all、IP、scan 或 0 返回")
        indexes = [int(part) for part in parts]
        if any(index < 1 or index > len(dev_list) for index in indexes): raise ValueError("设备编号超出范围，请重新选择")
        selected = []
        for index in indexes:
            info = dev_list[index - 1][1]
            ip = info.get("source_ip_lan") or info.get("source_ip") or info.get("ip")
            if ip and ip != "0.0.0.0" and ip not in selected: selected.append(ip)
        if not selected: raise ValueError("所选设备没有可用 IP")
        return selected
    except ValueError as exc:
        print("{} {}；本次操作未执行。".format(I.err, exc)); return []

# ===== HTTP 接收端 =====
class LogReceiver(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path in ("/health", "/ready"):
            db_ok = False
            try:
                db_conn = sqlite3.connect(_CHAT_DEDUP_DB, timeout=1)
                db_conn.execute("SELECT 1").fetchone()
                db_conn.close()
                db_ok = True
            except Exception:
                pass
            dispatcher_ready = _V2_PACKET_DISPATCHER.is_ready
            udp_ready = bool(UDP_OK and UDP_LISTENER_SOCKET is not None and dispatcher_ready)
            ready = bool(RECEIVER_OK and db_ok and udp_ready)
            health = {"status": "ok" if ready else "degraded", "alive": True,
                      "ready": ready, "db_status": "ok" if db_ok else "error",
                      "receiver_status": "ready" if RECEIVER_OK else "not_ready",
                      "udp_status": "ready" if udp_ready else "not_ready",
                      "dispatcher_ready": dispatcher_ready}
            status = 200 if self.path == "/health" or ready else 503
            data = _json.dumps(health, ensure_ascii=False).encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return
        try:
            with _state_lock: n = len(DISCOVERED_DEVICES); r = RECEIVED_REPORTS; l = RECEIVED_LOGS
            body = f"DeviceFinder receiver OK\ndevices={n}\nreports={r}\nlogs={l}\nlog_dir={os.path.abspath(LOG_DIR)}\n"
            data = body.encode("utf-8")
            self.send_response(200); self.send_header("Content-Type", "text/plain; charset=utf-8"); self.send_header("Content-Length", str(len(data))); self.end_headers()
            self.wfile.write(data)
        except Exception: pass

    def do_POST(self):
        try:
            if self.path.startswith("/api/upload_log"): self._handle_upload_log()
            elif self.path.startswith("/api/report"): self._handle_report()
            else: self.send_response(404); self.end_headers()
        except Exception as e: print(f"{I.err} HTTP 接收异常: {e}")

    def _handle_upload_log(self):
        global RECEIVED_LOGS, RECEIVED_DIAGNOSTICS
        length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(length)
        query = parse_qs(urlparse(self.path).query)
        if query.get("token", [""])[0] != RESCUE_SECRET:
            self.send_response(403); self.end_headers(); return
        try: data = gzip.decompress(body)
        except Exception: data = body
        upload_kind, archive_entries = classify_diagnostic_upload(data)
        device_id = query.get("device_id", ["unknown"])[0]
        safe_id = "".join(c for c in device_id if c.isalnum() or c in "_-")
        suffix = ".diag.zip" if upload_kind == "diagnostic" else (".zip" if upload_kind in ("zip", "invalid_zip") else ".log")
        filename = f"{safe_id}_{datetime.now().strftime('%Y%m%d_%H%M%S_%f')}{suffix}"
        filepath = os.path.join(LOG_DIR, filename)
        os.makedirs(LOG_DIR, exist_ok=True)
        with open(filepath, "wb") as f: f.write(data)
        received_at = time.time()
        with _state_lock:
            RECEIVED_LOGS += 1
            info = DISCOVERED_DEVICES.setdefault(device_id, {})
            client_ip = self.client_address[0]
            info["source_ip"] = client_ip
            if _is_private_ip(client_ip): info["source_ip_lan"] = client_ip
            info["last_log"] = received_at
            if upload_kind == "diagnostic":
                RECEIVED_DIAGNOSTICS += 1
                info["last_diagnostic"] = received_at
                info["last_diagnostic_filename"] = filename
                info["last_diagnostic_size"] = len(data)
        with print_lock:
            label = "诊断 ZIP" if upload_kind == "diagnostic" else ("非完整 ZIP" if upload_kind in ("zip", "invalid_zip") else "日志")
            print(f"\n{I.recv} 收到{label}: {filename} ({len(data)} bytes) -> {os.path.abspath(filepath)}")
            if upload_kind == "invalid_zip":
                print(f"{I.warn} ZIP 校验失败或文件损坏，未计入诊断包成功")
            elif upload_kind == "zip":
                print(f"{I.warn} 收到 ZIP，但缺少诊断包必需条目，未计入诊断包成功")
        response = _json.dumps({
            "status": "ok", "filename": filename, "size": len(data),
            "kind": upload_kind, "diagnostic_valid": upload_kind == "diagnostic",
            "entries": len(archive_entries),
        }).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(response)))
        self.end_headers()
        self.wfile.write(response)

    def _handle_report(self):
        global RECEIVED_REPORTS
        length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(length).decode('utf-8', errors='ignore')
        try:
            data = _json.loads(body)
            if data.get("token") != RESCUE_SECRET:
                self.send_response(403); self.end_headers(); return
            dev_id = data.get("device_id", "?")
            batt = data.get("battery", {}).get("level", "?")
            is_chg = data.get("battery", {}).get("is_charging", False)
            wifi = data.get("network", {}).get("wifi_ssid", "?")
            local_ip = data.get("network", {}).get("local_ip", "?")
            loc = data.get("location", {})
            lat, lng = loc.get("latitude"), loc.get("longitude")
            acc, provider = loc.get("accuracy", -1), loc.get("provider", "?")
            loc_str = f"{lat},{lng} (精度 {float(acc):.0f}m, {provider})" if lat else "无定位"
            chg_str = "充电中" if is_chg else "未充电"
            with print_lock:
                print(f"\n{I.recv} [{dev_id}] 电量 {batt}% ({chg_str}) | WiFi {wifi} | IP {local_ip}")
                print(f"   位置: {loc_str} | 周围热点: {len(data.get('nearby_wifi', []))} 个")
            with _state_lock:
                RECEIVED_REPORTS += 1
                info = DISCOVERED_DEVICES.setdefault(dev_id, {})
                client_ip = self.client_address[0]
                info.update({"ip": local_ip, "source_ip": client_ip, "last_seen": time.time(), "battery": batt, "wifi": wifi, "build_version": data.get("build_version") or "旧版"})
                if _is_private_ip(client_ip): info["source_ip_lan"] = client_ip
        except Exception as e: print(f"{I.warn} 解析上报失败: {e}")
        resp = b'{"status":"success"}'
        self.send_response(200); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(resp))); self.end_headers()
        self.wfile.write(resp)

    def log_message(self, format, *args): pass

def start_log_receiver():
    global RECEIVER_OK
    try:
        os.makedirs(LOG_DIR, exist_ok=True)
        server = ThreadingHTTPServer(("0.0.0.0", LOG_PORT), LogReceiver)
        RECEIVER_OK = True
        local_ip = get_local_ip()
        identity_fields = _build_identity_fields()
        _diag_event("http_log_receiver_started", bind="0.0.0.0",
                    port=LOG_PORT, advertised_ip=local_ip,
                    build_identity_status=identity_fields.get(
                        "build_identity_status", "unavailable"),
                    build_version=identity_fields.get("build_version", BUILD_VERSION))
        print(f"{I.recv} 内置接收端已启动: http://{local_ip}:{LOG_PORT}/")
        server.serve_forever()
    except Exception as e:
        RECEIVER_OK = False
        _diag_exception("http_log_receiver_failed", port=LOG_PORT,
                        error_type=type(e).__name__)
        print(f"{I.warn} 接收端启动失败: {type(e).__name__}")

def _resume_pending_v2_for_peer(sock, peer_id, addr, recovery_event=False):
    """Replay due durable rows; verified peer recovery is throttled and finite."""
    _diag_event("chat_recovery_peer_started", peer_id=peer_id,
                endpoint_ip=addr[0], endpoint_port=addr[1],
                recovery_event=recovery_event)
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
                prepare_outgoing_peer_recovery(_CHAT_DEDUP_DB, "rescue2", peer_id)
            pending_rows = load_pending_outgoing_for_peer(
                _CHAT_DEDUP_DB, "rescue2", peer_id, limit=10)
            _diag_event("chat_recovery_pending_loaded", peer_id=peer_id,
                        pending_count=len(pending_rows), recovery_event=recovery_event)
            if recovery_event:
                next_eligible_at = next_peer_recovery_eligible_at_ms(_CHAT_DEDUP_DB, "rescue2", peer_id)
                if next_eligible_at is not None:
                    with _V2_RECOVERY_RETRY_LOCK:
                        _V2_RECOVERY_RETRY_PEERS.add(peer_id)
        except Exception as e:
            _diag_exception("chat_recovery_ledger_read_failed", peer_id=peer_id,
                            error_type=type(e).__name__, recovery_event=recovery_event)
            with print_lock:
                print(f"⚠️ rescue2 LAN outbox recovery deferred; durable ledger read failed: {type(e).__name__}")
            if recovery_event:
                with _V2_RECOVERY_RETRY_LOCK:
                    _V2_RECOVERY_RETRY_PEERS.add(peer_id)
            return
        for pending in pending_rows:
            chat_packet = {"type": "chat.message", "sender_peer_id": PEER_NODE_ID,
                           "sender_peer_type": "rescue2", "service_id": PEER_NODE_ID,
                           "target_peer_id": peer_id, "message_id": pending["message_id"],
                           "created_at_ms": pending["created_at_ms"],
                           "display_name": "PC_Terminal", "body": pending["body"]}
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
                    print(f"⚠️ rescue2 pending chat retry payload preparation failed peer={peer_id}: {type(e).__name__}")
                return
            # Long-message admission belongs to the fragment sender: it first
            # determines the missing flight, then consumes retry budget only for
            # an actual recovery send. Short messages retain the original admission.
            if not long_message:
                try:
                    attempt_admitted = mark_outgoing_attempt(
                        _CHAT_DEDUP_DB, pending["message_id"], peer_id,
                        pending["endpoint_ip"], target_port, allow_fast_retry=False)
                except LanP2PStorageError as e:
                    _diag_exception("chat_recovery_attempt_admission_failed", peer_id=peer_id,
                                    message_id=pending["message_id"], error_type=type(e).__name__)
                    if recovery_event:
                        with _V2_RECOVERY_RETRY_LOCK:
                            _V2_RECOVERY_RETRY_PEERS.add(peer_id)
                    with print_lock:
                        print(f"⚠️ rescue2 pending chat attempt admission failed; recovery retained: {type(e).__name__}")
                    return
                if not attempt_admitted:
                    _diag_event("chat_recovery_attempt_not_admitted", peer_id=peer_id,
                                message_id=pending["message_id"])
                    continue
            try:
                _diag_event("chat_recovery_send_started", peer_id=peer_id,
                            message_id=pending["message_id"], endpoint_ip=pending["endpoint_ip"],
                            endpoint_port=target_port)
                if long_message:
                    sent = send_outgoing_fragment_window(
                        sock, _CHAT_DEDUP_DB, "rescue2", pending["message_id"], peer_id,
                        pending["body"], pending["created_at_ms"],
                        (pending["endpoint_ip"], target_port), PEER_NODE_ID, "rescue2",
                        PEER_NODE_ID, RESCUE_SECRET, send_lock=UDP_CHAT_SEND_LOCK,
                        display_name="PC_Terminal", mark_attempt=True, allow_fast_retry=False)
                else:
                    send_outgoing_packet(
                        sock, raw, (pending["endpoint_ip"], target_port),
                        _CHAT_DEDUP_DB, "rescue2", pending["message_id"], peer_id,
                        send_lock=UDP_CHAT_SEND_LOCK)
                    sent = 1
                _diag_event("chat_recovery_send_submitted", peer_id=peer_id,
                            message_id=pending["message_id"], endpoint_ip=pending["endpoint_ip"],
                            endpoint_port=target_port, long_message=long_message,
                            fragments_sent=sent if long_message else 0)
            except LanP2PStorageError as e:
                _diag_exception("chat_recovery_send_storage_failed", peer_id=peer_id,
                                message_id=pending["message_id"], error_type=type(e).__name__)
                # The durable attempt is already consumed; let normal persisted backoff
                # take over instead of force-reopening the same retry epoch.
                with print_lock:
                    print(f"⚠️ rescue2 pending chat send stopped; backoff retained: {type(e).__name__}")
                return
            except Exception as e:
                _diag_exception("chat_recovery_send_failed", peer_id=peer_id,
                                message_id=pending["message_id"], error_type=type(e).__name__)
                with print_lock:
                    print(f"⚠️ rescue2 pending chat retry failed peer={peer_id}: {type(e).__name__}")
                return
    finally:
        _diag_event("chat_recovery_peer_finished", peer_id=peer_id)
        with _V2_RECOVERY_RETRY_LOCK:
            # A new event may have arrived during this batch; never erase it here.
            _V2_RECOVERY_INFLIGHT.discard(peer_id)


def _advance_v2_fragment_windows(sock, peer_id, fallback_addr=None, retry_round=False):
    """Advance only fully ACKed 8-fragment flights; never consume a retry epoch."""
    try:
        rows = load_outgoing_fragment_targets_for_peer(
            _CHAT_DEDUP_DB, "rescue2", peer_id, limit=50)
    except Exception as exc:
        _diag_exception("chat_fragment_window_load_failed", peer_id=peer_id,
                        error_type=type(exc).__name__)
        return
    for row in rows:
        endpoint_ip = row.get("endpoint_ip") or ""
        endpoint_port = int(row.get("endpoint_port") or 0)
        if (not endpoint_ip or not is_supported_peer_udp_port(endpoint_port)) and fallback_addr:
            endpoint_ip, endpoint_port = fallback_addr[0], int(fallback_addr[1])
        if not endpoint_ip or not is_supported_peer_udp_port(endpoint_port):
            continue
        try:
            sent = send_outgoing_fragment_window(
                sock, _CHAT_DEDUP_DB, "rescue2", row["message_id"], peer_id,
                row["body"], row["created_at_ms"], (endpoint_ip, endpoint_port),
                PEER_NODE_ID, "rescue2", PEER_NODE_ID, RESCUE_SECRET,
                send_lock=UDP_CHAT_SEND_LOCK, display_name="PC_Terminal",
                mark_attempt=retry_round, allow_fast_retry=False)
            if sent:
                _diag_event("chat_fragment_window_advanced", peer_id=peer_id,
                            message_id=row["message_id"], sent=sent)
        except Exception as exc:
            _diag_exception("chat_fragment_window_send_failed", peer_id=peer_id,
                            message_id=row["message_id"], error_type=type(exc).__name__)


def _retry_deferred_v2_peer_recoveries():
    """Event-driven worker for ACK-timeout retries and deferred storage failures."""
    global _V2_RECOVERY_SCHEMA_READY
    consecutive_scan_failures = 0
    next_scan_at_ms = None
    while not _V2_STOP_EVENT.is_set():
        # After a storage failure, preserve queued events but do not rescan before
        # the bounded backoff deadline. In normal idle state, None means wait forever.
        woke_for_new_work = False
        while next_scan_at_ms is not None:
            remaining = recovery_scan_wait_timeout_seconds(next_scan_at_ms)
            if remaining is None or remaining <= 0:
                break
            # A new ACK/fragment ACK/peer-challenge event invalidates the old
            # deadline. Reconcile immediately; do not re-enter an indefinite wait.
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
                ensure_outbox_retry_schema(_CHAT_DEDUP_DB)
                _V2_RECOVERY_SCHEMA_READY = True
            except Exception as exc:
                _diag_exception("chat_recovery_schema_retry_failed",
                                error_type=type(exc).__name__)
                with print_lock:
                    print(f"⚠️ rescue2 LAN retry schema initialization still deferred: {type(exc).__name__}")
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
            # Listener publication signals the same event; no socket/DB polling.
            next_scan_at_ms = None
            continue
        try:
            recovery_scan = scan_recovery_peer_snapshot(
                _CHAT_DEDUP_DB, "rescue2", pending_peer_ids,
                fragment_window_peers,
                socket_is_open=lambda: sock.fileno() >= 0)
            if recovery_scan is None:
                with _V2_RECOVERY_RETRY_LOCK:
                    _V2_RECOVERY_RETRY_PEERS.update(recovery_event_peers)
                    _V2_FRAGMENT_WINDOW_PEERS.update(fragment_window_peers)
                # A closed socket waits for listener publication, not a 1s retry loop.
                next_scan_at_ms = None
                continue
            pending_peer_ids, known_peers = recovery_scan
            if not pending_peer_ids and not fragment_window_peers:
                next_scan_at_ms = next_outgoing_retry_due_at_ms(
                    _CHAT_DEDUP_DB, "rescue2")
                continue
        except Exception as exc:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_RECOVERY_RETRY_PEERS.update(recovery_event_peers)
                _V2_FRAGMENT_WINDOW_PEERS.update(fragment_window_peers)
            _diag_exception("chat_recovery_retry_scan_failed",
                            recovery_peer_count=len(recovery_event_peers),
                            error_type=type(exc).__name__)
            consecutive_scan_failures += 1
            failure_class = classify_recovery_scan_error(exc)
            if failure_class == "transient":
                retry_delay = recovery_scan_retry_delay_seconds(
                    consecutive_scan_failures, base_seconds=1.0, max_seconds=15.0)
            else:
                retry_delay = recovery_scan_retry_delay_seconds(
                    consecutive_scan_failures, base_seconds=10.0, max_seconds=60.0)
            _diag_event("chat_recovery_scan_retry_scheduled",
                        failure_class=failure_class,
                        attempt=consecutive_scan_failures,
                        delay_seconds=retry_delay)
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
            _diag_event("chat_fragment_recovery_batch_deferred",
                        completed=len(completed_fragments),
                        deferred=len(deferred_fragments),
                        error_type=type(fragment_error).__name__ if fragment_error else "none")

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
            _diag_event("chat_peer_recovery_batch_deferred",
                        completed=len(completed_peers),
                        deferred=len(deferred_peers),
                        error_type=type(peer_error).__name__ if peer_error else "none")
        if unresolved_recovery_peers:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_RECOVERY_RETRY_PEERS.update(unresolved_recovery_peers)

        # No periodic polling: wait until the next persisted retry/cooldown deadline,
        # or indefinitely when the durable Outbox and event queues are idle.
        try:
            next_scan_at_ms = next_outgoing_retry_due_at_ms(
                _CHAT_DEDUP_DB, "rescue2")
        except Exception as exc:
            _diag_exception("chat_recovery_retry_deadline_lookup_failed",
                            error_type=type(exc).__name__)
            next_scan_at_ms = int(time.time() * 1000) + 5000


def _run_v2_recovery_retry_worker():
    """Supervise the long-lived retry loop so transient failures do not strand the worker."""
    global _V2_RECOVERY_WORKER_STARTED
    try:
        while not _V2_STOP_EVENT.is_set():
            try:
                _retry_deferred_v2_peer_recoveries()
            except Exception as exc:
                with print_lock:
                    print(f"⚠️ rescue2 LAN recovery worker recovered from unexpected failure: {type(exc).__name__}")
            # The retry loop is expected to block forever; a return is treated as
            # an unexpected exit and restarted after a bounded pause.
            time.sleep(1.0)
    finally:
        # BaseException / interpreter shutdown must not leave a stale singleton flag.
        with _V2_RECOVERY_RETRY_LOCK:
            _V2_RECOVERY_WORKER_STARTED = False


def _start_v2_recovery_retry_worker():
    """Start one worker even if schema migration is temporarily locked; it retries migration."""
    global _V2_RECOVERY_WORKER_STARTED, _V2_RECOVERY_SCHEMA_READY
    try:
        ensure_outbox_retry_schema(_CHAT_DEDUP_DB)
        _V2_RECOVERY_SCHEMA_READY = True
    except Exception as exc:
        _V2_RECOVERY_SCHEMA_READY = False
        with print_lock:
            print(f"⚠️ rescue2 LAN retry schema initialization deferred to recovery worker: {type(exc).__name__}")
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
        # A failed Thread.start() must not leave the singleton guard stuck true.
        with _V2_RECOVERY_RETRY_LOCK:
            _V2_RECOVERY_WORKER_STARTED = False
        raise
    _diag_event("chat_recovery_worker_started", schema_ready=_V2_RECOVERY_SCHEMA_READY)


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
            _diag_event("peer_hello_rejected", logging.WARNING,
                        source_ip=addr[0], source_port=addr[1],
                        has_sender=bool(sender), has_nonce=bool(nonce))
            return
        _diag_event("peer_hello_received", peer_id=sender,
                    source_ip=addr[0], source_port=addr[1],
                    challenge_only=bool(envelope.get("challenge_only", False)))
        # Receipt proves inbound reachability only. Keep the route suspect until
        # our own nonce-bound challenge receives a matching peer.ack.
        if not record_peer(_CHAT_DEDUP_DB, "rescue2", sender,
                           envelope.get("sender_peer_type", "unknown"),
                           envelope.get("service_id", ""), addr[0], addr[1], "suspect"):
            _diag_event("peer_hello_persist_failed", logging.ERROR, peer_id=sender,
                        source_ip=addr[0], source_port=addr[1])
            print(f"⚠️ rescue2 peer HELLO persistence failed; withholding peer.ack")
            return
        reply = {"type": "peer.ack", "sender_peer_id": PEER_NODE_ID,
                 "sender_peer_type": "rescue2", "service_id": PEER_NODE_ID,
                 "reply_nonce": nonce, "listen_port": UDP_PORT}
        try:
            sock.sendto(encode_packet(reply, RESCUE_SECRET), addr)
        except OSError as exc:
            _diag_exception("peer_hello_ack_send_failed", peer_id=sender,
                            source_ip=addr[0], source_port=addr[1],
                            error_type=type(exc).__name__)
            return
        _diag_event("peer_hello_ack_sent", peer_id=sender,
                    source_ip=addr[0], source_port=addr[1])
        # Normal HELLO triggers a reverse challenge. challenge_only receives only
        # the response; it must not activate the source endpoint on this side.
        if not envelope.get("challenge_only", False):
            send_directed_peer_challenge(
                sock, _CHAT_DEDUP_DB, "rescue2", PEER_NODE_ID, "rescue2",
                PEER_NODE_ID, RESCUE_SECRET, UDP_PORT,
                sender, addr[0], addr[1])
        return
    if packet_type == "peer.ack":
        reply_nonce = str(envelope.get("reply_nonce") or "")
        challenge_ok = bool(reply_nonce) and complete_peer_challenge(
            _CHAT_DEDUP_DB, "rescue2", reply_nonce, sender, addr[0], addr[1],
            envelope.get("sender_peer_type", "unknown"),
            envelope.get("service_id", ""))
        _diag_event("peer_challenge_result", peer_id=sender,
                    source_ip=addr[0], source_port=addr[1],
                    nonce_present=bool(reply_nonce), verified=bool(challenge_ok))
        if challenge_ok:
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
        active_route = peer_endpoint_matches(_CHAT_DEDUP_DB, "rescue2", sender, addr[0], addr[1])
        sent_endpoint_route = outgoing_ack_endpoint_matches(
            _CHAT_DEDUP_DB, "rescue2", message_id, sender, addr[0], addr[1])
        discovery_flight = fragment_index < 8 and is_outgoing_discovery_pending(
            _CHAT_DEDUP_DB, "rescue2", message_id)
        if not (active_route or sent_endpoint_route or discovery_flight):
            return
        try:
            bitmap = record_outgoing_fragment_ack(
                _CHAT_DEDUP_DB, "rescue2", message_id, sender, fragment_index,
                addr[0], int(addr[1]))
        except LanP2PStorageError as exc:
            _diag_exception("chat_fragment_ack_persist_failed", peer_id=sender,
                            message_id=message_id, fragment_index=fragment_index,
                            error_type=type(exc).__name__)
            return
        if bitmap is not None:
            with _V2_RECOVERY_RETRY_LOCK:
                _V2_FRAGMENT_WINDOW_PEERS.add(sender)
            _V2_RECOVERY_WAKE_EVENT.set()
            _diag_event("chat_fragment_ack_persisted", peer_id=sender,
                        message_id=message_id, fragment_index=fragment_index,
                        acked=bitmap.count("1"), fragment_count=len(bitmap))
        return
    if packet_type == "chat.ack":
        if not packet_service_identity_matches(envelope, sender):
            return
        message_id = str(envelope.get("message_id") or "")
        target = str(envelope.get("target_peer_id") or "")
        active_route = peer_endpoint_matches(_CHAT_DEDUP_DB, "rescue2", sender, addr[0], addr[1])
        sent_endpoint_route = outgoing_ack_endpoint_matches(
            _CHAT_DEDUP_DB, "rescue2", message_id, sender, addr[0], addr[1])
        discovery_pending = is_outgoing_discovery_pending(
            _CHAT_DEDUP_DB, "rescue2", message_id)
        ack_accepted = (target == PEER_NODE_ID and envelope.get("status") == "stored"
                        and sender and is_supported_peer_udp_port(addr[1])
                        and (active_route or sent_endpoint_route or discovery_pending))
        _diag_event("chat_ack_received", peer_id=sender, message_id=message_id,
                    status=envelope.get("status", "unknown"),
                    active_route=bool(active_route), sent_endpoint_route=bool(sent_endpoint_route),
                    discovery_window=bool(discovery_pending), accepted=bool(ack_accepted),
                    source_ip=addr[0], source_port=addr[1])
        if ack_accepted:
            acknowledged = acknowledge_outgoing_message(
                _CHAT_DEDUP_DB, "rescue2", message_id, sender)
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
            stored = store_incoming_chat_fragment(
                _CHAT_DEDUP_DB, "rescue2", sender, envelope)
        except LanP2PStorageError as exc:
            _diag_exception("chat_fragment_persist_failed", peer_id=sender,
                            message_id=message_id, error_type=type(exc).__name__)
            return
        if stored == "rejected":
            _diag_event("chat_fragment_rejected", logging.WARNING,
                        peer_id=sender, message_id=message_id,
                        fragment_index=envelope.get("fragment_index"))
            return
        fragment_index = int(envelope.get("fragment_index", -1))
        fragment_ack = {"type": "chat.fragment.ack", "sender_peer_id": PEER_NODE_ID,
                        "sender_peer_type": "rescue2", "service_id": PEER_NODE_ID,
                        "target_peer_id": sender, "message_id": message_id,
                        "fragment_index": fragment_index, "status": "received"}
        if stored != "complete_duplicate":
            try:
                sock.sendto(encode_packet(fragment_ack, RESCUE_SECRET), addr)
            except OSError:
                return
        cached = load_incoming_chat_fragments(
            _CHAT_DEDUP_DB, "rescue2", sender, message_id)
        if not cached or len(cached) != int(envelope.get("fragment_count", -1)):
            return
        try:
            body = assemble_chat_fragments(cached)
        except ValueError as exc:
            _diag_exception("chat_fragment_reassembly_failed", peer_id=sender,
                            message_id=message_id, error_type=type(exc).__name__)
            return
        claim_result = _claim_chat_message(sender, message_id, body)
        if claim_result is None:
            return
        record_peer(_CHAT_DEDUP_DB, "rescue2", sender,
                    envelope.get("sender_peer_type", "unknown"),
                    envelope.get("service_id", ""), addr[0], addr[1], "suspect")
        final_ack = {"type": "chat.ack", "sender_peer_id": PEER_NODE_ID,
                     "sender_peer_type": "rescue2", "service_id": PEER_NODE_ID,
                     "target_peer_id": sender, "message_id": message_id, "status": "stored"}
        try:
            sock.sendto(encode_packet(final_ack, RESCUE_SECRET), addr)
        except OSError:
            return
        if not claim_result:
            return
        print(f"\\n{I.chat} [{display_sender}] {body}  (来自 {addr[0]})")
        with _state_lock:
            info = DISCOVERED_DEVICES.setdefault(sender, {})
            info["source_ip"] = addr[0]
            info["last_chat"] = time.time()
        return
    if packet_type != "chat.message":
        return
    target = envelope.get("target_peer_id", "*")
    if target not in ("*", PEER_NODE_ID):
        _diag_event("chat_message_not_for_this_peer", peer_id=sender,
                    target_peer_id=target, message_id=envelope.get("message_id", ""))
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
    record_peer(_CHAT_DEDUP_DB, "rescue2", sender, envelope.get("sender_peer_type", "unknown"),
                envelope.get("service_id", ""), addr[0], addr[1], "suspect")
    ack_packet = {"type": "chat.ack", "sender_peer_id": PEER_NODE_ID,
                  "sender_peer_type": "rescue2", "service_id": PEER_NODE_ID,
                  "target_peer_id": sender, "message_id": message_id, "status": "stored"}
    try:
        ack_bytes = encode_packet(ack_packet, RESCUE_SECRET)
        ack_sent = sock.sendto(ack_bytes, addr)
        _diag_event("chat_ack_sent", peer_id=sender, message_id=message_id,
                    bytes=ack_sent, source_ip=addr[0], source_port=addr[1])
    except OSError as exc:
        _diag_exception("chat_ack_send_failed", peer_id=sender, message_id=message_id,
                        source_ip=addr[0], source_port=addr[1],
                        error_type=type(exc).__name__)
    if not claim_result:
        _diag_event("chat_duplicate_message_suppressed", peer_id=sender,
                    message_id=message_id)
        return
    print(f"\\n{I.chat} [{display_sender}] {body}  (来自 {addr[0]})")
    with _state_lock:
        info = DISCOVERED_DEVICES.setdefault(sender, {})
        info["source_ip"] = addr[0]
        info["last_chat"] = time.time()


def send_chat_v2(body, target_ips):
    """Persist PC-originated chat and send from bound UDP 8889 so ACKs return here."""
    message_id = uuid.uuid4().hex
    _diag_event("chat_send_requested", message_id=message_id,
                body_bytes=len(str(body).encode("utf-8")),
                target_count=len(target_ips or []))
    peer_snapshot = list_known_peer_snapshot(_CHAT_DEDUP_DB, "rescue2")
    selected_ips = set(target_ips or [])
    broadcast_all = not selected_ips or "255.255.255.255" in selected_ips
    if broadcast_all:
        selected_ips = {"255.255.255.255"}
        target_ids = [p["peer_id"] for p in peer_snapshot]
    else:
        # Preserve known offline recipients selected by their last recorded address.
        target_ids = [p["peer_id"] for p in peer_snapshot if p["endpoint_ip"] in selected_ips]
    created = int(time.time() * 1000)
    probe = {"type": "chat.message", "sender_peer_id": PEER_NODE_ID,
             "sender_peer_type": "rescue2", "service_id": PEER_NODE_ID,
             "target_peer_id": "*", "message_id": message_id,
             "created_at_ms": created, "display_name": "PC_Terminal", "body": body}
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
                        message_id, peer_id, body, created, PEER_NODE_ID, "rescue2",
                        PEER_NODE_ID, RESCUE_SECRET, "PC_Terminal")
            else:
                build_authenticated_chat_fragment_packets(
                    message_id, max_peer_id_budget_probe(), body, created,
                    PEER_NODE_ID, "rescue2", PEER_NODE_ID, RESCUE_SECRET, "PC_Terminal")
            broadcast_bytes = None
            long_message = True
        except ValueError as exc:
            _diag_event("chat_send_packet_encode_failed", logging.WARNING,
                        message_id=message_id, error_type=type(exc).__name__)
            print("⚠️ 对讲消息超过长消息支持上限，未发送。")
            return False
    if not persist_outgoing_message(
            _CHAT_DEDUP_DB, "rescue2", PEER_NODE_ID, message_id, body, target_ids,
            created, allow_discovery=broadcast_all):
        _diag_event("chat_send_persist_failed", logging.ERROR, message_id=message_id,
                    target_peer_count=len(target_ids))
        print("⚠️ 对讲消息无法写入持久化队列，已阻止发送。")
        return False
    _diag_event("chat_send_persisted", message_id=message_id,
                target_peer_count=len(target_ids))
    sock = UDP_LISTENER_SOCKET
    if sock is None or sock.fileno() < 0:
        _diag_event("chat_send_waiting_for_listener", logging.WARNING,
                    message_id=message_id, listener_available=False)
        print("⚠️ rescue2 UDP 监听尚未就绪，消息已保存，等待设备重新发现后补发。")
        return False
    try:
        if broadcast_all:
            # Start the bounded GROUPCAST window before any known peer can ACK.
            subnet_broadcasts = get_subnet_broadcasts()
            destinations = build_chat_discovery_destinations(
                (subnet_broadcasts or ["255.255.255.255"]), UDP_PORT)
            if long_message:
                send_discovery_fragment_window(
                    sock, _CHAT_DEDUP_DB, "rescue2", message_id, body, created,
                    destinations, PEER_NODE_ID, "rescue2", PEER_NODE_ID, RESCUE_SECRET,
                    send_lock=UDP_CHAT_SEND_LOCK, display_name="PC_Terminal")
            else:
                send_discovery_broadcast_with_retries(
                    sock, _CHAT_DEDUP_DB, "rescue2", message_id, broadcast_bytes, destinations,
                    send_lock=UDP_CHAT_SEND_LOCK, attempts=3, retry_delay_seconds=0.25)
        if target_ids:
            # Fixed identities remain immutable; only active, unexpired routes are
            # used for direct unicast and long-message fragment flights.
            if long_message:
                active_targets = {
                    peer["peer_id"]: peer
                    for peer in load_active_pending_targets(
                        _CHAT_DEDUP_DB, "rescue2", message_id)
                }
                for peer_id in target_ids:
                    peer = active_targets.get(peer_id)
                    if not peer:
                        continue
                    endpoint_ip = peer.get("endpoint_ip") or ""
                    endpoint_port = int(peer.get("endpoint_port") or UDP_DEVICE_PORT)
                    if endpoint_ip and is_supported_peer_udp_port(endpoint_port):
                        send_outgoing_fragment_window(
                            sock, _CHAT_DEDUP_DB, "rescue2", message_id, peer["peer_id"],
                            body, created, (endpoint_ip, endpoint_port), PEER_NODE_ID,
                            "rescue2", PEER_NODE_ID, RESCUE_SECRET,
                            send_lock=UDP_CHAT_SEND_LOCK, display_name="PC_Terminal",
                            mark_attempt=True, allow_fast_retry=True)
            else:
                send_outbox_to_active_peers(
                    sock, _CHAT_DEDUP_DB, "rescue2", message_id, probe, RESCUE_SECRET,
                    send_lock=UDP_CHAT_SEND_LOCK, attempts=1, retry_delay_seconds=0.25)
        elif selected_ips and not broadcast_all:
            # A specifically requested IP with no known peer identity is a directed
            # first-discovery probe, never a fallback to a historical endpoint.
            destinations = build_chat_discovery_destinations(
                [ip for ip in selected_ips if ip != "255.255.255.255"], UDP_PORT)
            if long_message:
                send_discovery_fragment_window(
                    sock, _CHAT_DEDUP_DB, "rescue2", message_id, body, created,
                    destinations, PEER_NODE_ID, "rescue2", PEER_NODE_ID, RESCUE_SECRET,
                    send_lock=UDP_CHAT_SEND_LOCK, display_name="PC_Terminal")
            else:
                send_discovery_broadcast_with_retries(
                    sock, _CHAT_DEDUP_DB, "rescue2", message_id, broadcast_bytes, destinations,
                    send_lock=UDP_CHAT_SEND_LOCK, attempts=3, retry_delay_seconds=0.25)
        _diag_event("chat_send_submitted", message_id=message_id,
                    target_peer_count=len(target_ids), broadcast=broadcast_all)
        print(f"{I.ok} 对讲消息已提交发送队列: {message_id}")
        return True
    except Exception as e:
        _diag_exception("chat_send_failed", message_id=message_id,
                        target_peer_count=len(target_ids), error_type=type(e).__name__)
        print(f"{I.warn} 对讲发送失败，消息保留待补发: {type(e).__name__}")
        return False


_V2_PACKET_DISPATCHER = BoundedPacketDispatcher(
    _handle_authenticated_v2_packet,
    "rescue2",
    on_error=_on_v2_dispatch_error)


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
    global UDP_OK, UDP_LISTENER_SOCKET
    while not _V2_STOP_EVENT.is_set():
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            configure_udp_listener_socket(sock)
            sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
            sock.bind(('0.0.0.0', UDP_PORT))
            sock.settimeout(0.5)
            if not _V2_PACKET_DISPATCHER.start():
                raise RuntimeError("LAN packet dispatcher workers did not become ready")
            UDP_LISTENER_SOCKET = sock
            _V2_RECOVERY_WAKE_EVENT.set()
            _start_v2_recovery_retry_worker()
            UDP_OK = True
            _diag_event("udp_listener_bound", bind="0.0.0.0", port=UDP_PORT,
                        socket_fd=sock.fileno())
            try:
                subnet_broadcasts = list(get_subnet_broadcasts())
            except Exception as broadcast_error:
                subnet_broadcasts = []
                _diag_exception("udp_broadcast_address_failed", fallback="limited-broadcast",
                                error_type=type(broadcast_error).__name__)
            if not subnet_broadcasts:
                try:
                    fallback_broadcast = get_subnet_broadcast()
                    if fallback_broadcast:
                        subnet_broadcasts.append(fallback_broadcast)
                except Exception as broadcast_error:
                    _diag_exception("udp_broadcast_fallback_failed",
                                    error_type=type(broadcast_error).__name__)
            if os.environ.get("DF_LAN_DISCOVERY_BROADCAST_ADDRESSES") is None:
                subnet_broadcasts.append("255.255.255.255")
            subnet_broadcasts = list(dict.fromkeys(subnet_broadcasts))
            announced = send_startup_peer_beacon(
                sock, PEER_NODE_ID, "rescue2", PEER_NODE_ID, RESCUE_SECRET,
                UDP_PORT, list(_read_peer_ports()),
                subnet_broadcasts,
                db_path=_CHAT_DEDUP_DB, receiver_scope="rescue2")
            _diag_event("udp_listener_started", bind="0.0.0.0", port=UDP_PORT,
                        local_ips=",".join(get_all_local_ips()) or "unavailable",
                        subnet_broadcasts=",".join(subnet_broadcasts), beacon_sent=announced)
            print(f"{I.ok} UDP 监听已启动...")
            print(f"{I.send} rescue2 startup peer beacon sent={announced}")
            while not _V2_STOP_EVENT.is_set():
                try:
                    data, addr = sock.recvfrom(4096)
                except socket.timeout:
                    continue
                if data[:1] == b"{":
                    try:
                        envelope = decode_packet(data, RESCUE_SECRET)
                    except ValueError as decode_error:
                        _diag_event("udp_v2_packet_rejected", logging.WARNING,
                                    source_ip=addr[0], source_port=addr[1],
                                    bytes=len(data), error_type=type(decode_error).__name__,
                                    error_reason=str(decode_error)[:160])
                        continue
                    packet_type = envelope.get("type", "unknown")
                    _diag_event("udp_v2_packet_received", source_ip=addr[0],
                                source_port=addr[1], bytes=len(data), packet_type=packet_type)
                    if not _V2_PACKET_DISPATCHER.submit(envelope, sock, addr):
                        _diag_event("udp_v2_dispatch_queue_full", logging.WARNING,
                                    source_ip=addr[0], source_port=addr[1],
                                    packet_type=packet_type)
                        print("⚠️ rescue2 LAN packet queue full; sender retry required: " + str(packet_type))
                    continue
        except Exception as listener_error:
            if _V2_STOP_EVENT.is_set():
                break
            UDP_OK = False
            _diag_exception("udp_listener_failed", bind="0.0.0.0", port=UDP_PORT,
                            error_type=type(listener_error).__name__, retry_delay_seconds=10)
            time.sleep(10)
        finally:
            if UDP_LISTENER_SOCKET is sock:
                UDP_LISTENER_SOCKET = None
            try:
                sock.close()
                _diag_event("udp_listener_socket_closed", port=UDP_PORT)
            except Exception as close_error:
                _diag_exception("udp_listener_socket_close_failed",
                                error_type=type(close_error).__name__)

# ===== ARP 查询 / 局域网扫描 =====
def _try_ip_neigh(prefix):
    ips = set()
    try:
        result = subprocess.run(["ip", "neigh"], capture_output=True, encoding="utf-8", errors="ignore", timeout=3)
        for line in result.stdout.split("\n"):
            for token in line.split():
                if token.startswith(prefix + ".") and is_valid_ip(token): ips.add(token)
    except Exception: pass
    return ips

def _try_arp_a(prefix):
    ips = set()
    try:
        result = subprocess.run(["arp", "-a"], capture_output=True, encoding="utf-8", errors="ignore", timeout=3)
        for match in re.finditer(r"(\d+\.\d+\.\d+\.\d+)", result.stdout):
            ip = match.group(1)
            if ip.startswith(prefix + ".") and is_valid_ip(ip): ips.add(ip)
    except Exception: pass
    return ips

def _try_proc_net_arp(prefix):
    ips = set()
    try:
        if not os.path.exists("/proc/net/arp"): return ips
        with open("/proc/net/arp", "r") as f:
            for line in f.readlines()[1:]:
                parts = line.split()
                if len(parts) >= 1 and parts[0].startswith(prefix + ".") and is_valid_ip(parts[0]): ips.add(parts[0])
    except Exception: pass
    return ips

def get_arp_ips(prefix):
    ips = set()
    ips.update(_try_ip_neigh(prefix))
    ips.update(_try_arp_a(prefix))
    ips.update(_try_proc_net_arp(prefix))
    return list(ips)

def _probe_ips(ips, local_ip, scan_id=None):
    temp_url = f"http://{local_ip}:{LOG_PORT}/api/report"
    cmd = f"FIND_ME_REPORT_TEMP:{RESCUE_SECRET}:{temp_url}"
    probe_stats = {"sent": 0, "failed": 0}
    probe_stats_lock = threading.Lock()
    def probe(ip):
        s = None
        try:
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.sendto(cmd.encode(), (ip, UDP_DEVICE_PORT))
            with probe_stats_lock:
                probe_stats["sent"] += 1
        except Exception:
            with probe_stats_lock:
                probe_stats["failed"] += 1
        finally:
            if s is not None:
                try:
                    s.close()
                except OSError:
                    pass
    with concurrent.futures.ThreadPoolExecutor(max_workers=50) as ex:
        list(ex.map(probe, ips))
    _diag_event("lan_probe_batch_complete", scan_id=scan_id or "unscoped",
                candidate_count=len(ips),
                sent_count=probe_stats["sent"], failed_count=probe_stats["failed"],
                target_port=UDP_DEVICE_PORT)
    return probe_stats

def scan_lan_devices():
    real_local_ips = [ip for ip in get_all_local_ips() if not ip.startswith("127.")] or ["127.0.0.1"]
    seen_prefix = set()
    targets = []
    for ip in real_local_ips:
        p = get_network_prefix(ip)
        if p not in seen_prefix:
            seen_prefix.add(p)
            targets.append((p, ip))
    scan_id = uuid.uuid4().hex[:12]
    _diag_event("lan_scan_started", scan_id=scan_id, local_ip_count=len(real_local_ips),
                local_ips=",".join(real_local_ips), network_count=len(targets))
    print(f"\n{I.ping} 正在扫描局域网 ...")
    print(f"   本机 IP: {', '.join(real_local_ips)}")
    print(f"   网段: {', '.join(p + '.x' for p, _ in targets)}")
    scan_start = time.time()
    arp_hit = False
    for prefix, local_ip in targets:
        arp_ips = [ip for ip in get_arp_ips(prefix) if ip != local_ip]
        if not arp_ips: continue
        arp_hit = True
        print(f"   [{prefix}.x] ARP 表里找到 {len(arp_ips)} 个 IP，先探测...")
        _probe_ips(arp_ips, local_ip, scan_id)
        time.sleep(3)
    if not arp_hit: print(f"{I.warn} ARP 表为空")
    with _state_lock:
        found = len([d for d in DISCOVERED_DEVICES.values() if d.get("last_seen", 0) >= scan_start])
    if found == 0:
        print(f"{I.warn} ARP 未命中，开始全网段扫描 ...")
        for prefix, local_ip in targets:
            all_ips = [f"{prefix}.{i}" for i in range(1, 255) if f"{prefix}.{i}" != local_ip]
            _probe_ips(all_ips, local_ip, scan_id)
    print(f"{I.ping} 等待手机响应（10 秒）...")
    time.sleep(10)
    with _state_lock:
        new_devices = {dev_id: info for dev_id, info in DISCOVERED_DEVICES.items() if info.get("last_seen", 0) >= scan_start}
    if not new_devices:
        _diag_event("lan_scan_completed", logging.WARNING, scan_id=scan_id,
                    discovered_count=0, duration_ms=int((time.time()-scan_start)*1000))
        print(f"\n{I.err} 未发现任何运行中的手机")
        # v2.0.2 补丁：跨网段提示
        print(f"{I.ping} 提示：如果手机连接的是 4G 或其他网段，局域网扫描无法发现它。")
        print(f"      可以尝试在菜单直接输入手机的公网/局域网 IP 进行定向控制。")
        return
    _diag_event("lan_scan_completed", scan_id=scan_id,
                discovered_count=len(new_devices),
                duration_ms=int((time.time()-scan_start)*1000),
                device_ids=",".join(list(new_devices.keys())[:20]))
    print(f"\n{I.ok} 发现 {len(new_devices)} 台手机：")
    for dev_id, info in new_devices.items():
        ip = info.get("source_ip_lan") or info.get("source_ip") or info.get("ip", "?")
        print(f"  {dev_id:<28} {ip:<16} {info.get('battery', '?')}%")

def periodic_probe(target_ip):
    s = input("探测间隔秒数（回车默认 60，0返回）: ").strip()
    if s == "0": return
    if s and (not s.isdigit() or int(s) < 1):
        print("{} 间隔必须是正整数，本次操作已取消。".format(I.err)); return
    interval = int(s) if s else 60
    s = input("总探测时长秒数（回车默认 600，0返回）: ").strip()
    if s == "0": return
    if s and (not s.isdigit() or int(s) < 1):
        print("{} 时长必须是正整数，本次操作已取消。".format(I.err)); return
    duration = int(s) if s else 600
    local_ip = get_local_ip()
    cmd = f"FIND_ME_REPORT_TEMP:{RESCUE_SECRET}:http://{local_ip}:{LOG_PORT}/api/report"
    print(f"\n{I.ping} 每 {interval} 秒探测一次，持续 {duration} 秒...")
    end = time.time() + duration
    probe_count = respond_count = 0
    try:
        while time.time() < end:
            probe_count += 1
            before = _get_counter("report")
            print(f"\n--- 第 {probe_count} 次探测 ---")
            send_udp(cmd, target_ip, quiet=True)
            wait_until = time.time() + 10
            got = False
            while time.time() < wait_until:
                time.sleep(0.2)
                if _get_counter("report") > before: got = True; break
            if got: respond_count += 1; print(f"   {I.ok} 收到响应")
            else: print(f"   {I.warn} 未响应")
            remaining = end - time.time()
            if remaining > interval: time.sleep(interval)
            elif remaining > 0: time.sleep(remaining)
    except KeyboardInterrupt: print("\n探测已手动停止")
    print(f"\n{I.ok} 探测结果: {probe_count} 次发送，{respond_count} 次响应")

def pull_logs_multi(target_ips, temp_url, clear_after):
    if not target_ips or target_ips == ["255.255.255.255"]:
        print(f"{I.warn} 未选择有效目标或使用了广播，已取消操作")
        return
    cmd = f"FIND_ME_UPLOAD_LOG:{RESCUE_SECRET}:{temp_url}" + (":clear" if clear_after else "")
    send_time = time.time()
    print(f"\n{I.send} 向 {len(target_ips)} 台设备发送拉日志指令...")
    for ip in target_ips:
        send_udp(cmd, ip, quiet=True, no_retry=True)
        time.sleep(0.1)
    print(f"{I.ping} 等待手机上传（最多 30 秒）...")     
    deadline = time.time() + 30                   
    received_ips = set()
    while time.time() < deadline:
        time.sleep(0.5)
        with _state_lock:
            for dev_id, info in DISCOVERED_DEVICES.items():
                src_ip = info.get("source_ip_lan") or info.get("source_ip")
                if src_ip in target_ips and src_ip not in received_ips and info.get("last_log", 0) >= send_time:
                    received_ips.add(src_ip)
                    print(f"   {I.ok} {src_ip} 已上传 ({dev_id})")
        if len(received_ips) >= len(target_ips): break
    print(f"\n{I.ping} 完成: {len(received_ips)}/{len(target_ips)} 台成功")
    missing = [ip for ip in target_ips if ip not in received_ips]
    if missing: print(f"{I.warn} 未响应: {', '.join(missing)}")

def pull_diagnostics_multi(target_ips, temp_url):
    """Ask selected phones to upload a verified diagnostic ZIP to this Rescue2 receiver."""
    if not target_ips or target_ips == ["255.255.255.255"]:
        print(f"{I.warn} 未选择有效目标或使用了广播，已取消操作")
        return
    cmd = f"FIND_ME_UPLOAD_LOG:{RESCUE_SECRET}:{temp_url}"
    send_time = time.time()
    print(f"\n{I.send} 向 {len(target_ips)} 台设备一键拉取诊断包...")
    print(f"{I.ping} 接收端: http://{get_local_ip()}:{LOG_PORT}/api/upload_log")
    for ip in target_ips:
        send_udp(cmd, ip, quiet=True, no_retry=True)
        time.sleep(0.1)
    print(f"{I.ping} 等待诊断 ZIP 上传并校验（最多 90 秒）...")
    deadline = time.time() + 90
    received_ips = set()
    non_bundle_ips = set()
    while time.time() < deadline:
        time.sleep(0.5)
        with _state_lock:
            for dev_id, info in DISCOVERED_DEVICES.items():
                src_ip = info.get("source_ip_lan") or info.get("source_ip")
                if src_ip not in target_ips or src_ip in received_ips:
                    continue
                if info.get("last_diagnostic", 0) >= send_time:
                    received_ips.add(src_ip)
                    non_bundle_ips.discard(src_ip)
                    print("   {} {} 已收到并验证诊断 ZIP ({}) · {} bytes · {}".format(
                        I.ok, src_ip, dev_id,
                        info.get("last_diagnostic_size", "?"),
                        info.get("last_diagnostic_filename", "诊断包")))
                elif info.get("last_log", 0) >= send_time:
                    non_bundle_ips.add(src_ip)
        if len(received_ips) >= len(target_ips):
            break
    print(f"\n{I.ping} 诊断包完成: {len(received_ips)}/{len(target_ips)} 台有效")
    if non_bundle_ips:
        print("{} 收到上传但不是完整诊断 ZIP（可能是 slim/旧版 APK 或 ZIP 不完整）: {}".format(
            I.warn, ", ".join(sorted(non_bundle_ips))))
    missing = [ip for ip in target_ips if ip not in received_ips and ip not in non_bundle_ips]
    if missing:
        print(f"{I.warn} 未收到上传: {', '.join(missing)}")


# ===== ADB 核心模块 =====
def get_adb_devices():
    try:
        result = subprocess.run(["adb", "devices"], capture_output=True, encoding="utf-8", errors="ignore", timeout=5)
        return [line.split("\t")[0] for line in result.stdout.strip().split("\n")[1:] if "\tdevice" in line]
    except Exception: return []

def parse_adb_device_selection(raw, devices):
    """Parse 1-based indexes, comma-separated indexes, or all; blank means all."""
    available = list(devices or [])
    if not available: return []
    value = str(raw or "").strip().lower()
    if not value: return available[:]
    if value in ("0", "q", "quit", "back", "返回", "取消"):
        return []
    if value in ("all", "*", "全部", "所有"): return available[:]
    selected = []
    for item in value.replace("，", ",").split(","):
        item = item.strip()
        if not item.isdigit(): raise ValueError("请输入设备编号，多个编号用逗号分隔，或输入 all")
        index = int(item)
        if index < 1 or index > len(available): raise ValueError("设备编号超出范围: {}".format(item))
        device = available[index - 1]
        if device not in selected: selected.append(device)
    return selected


def choose_adb_devices(prompt="选择目标设备 (编号/逗号分隔/all，回车全部设备，0返回): "):
    devices = get_adb_devices()
    if not devices:
        print("{} ADB 未发现已连接且已授权的设备！".format(I.err))
        return []
    print("\nADB 在线设备（{} 台）：".format(len(devices)))
    for i, dev in enumerate(devices, 1): print("  {}. {}".format(i, dev))
    try: selected = parse_adb_device_selection(input(prompt), devices)
    except ValueError as exc:
        print("{} {}".format(I.err, exc))
        return []
    print("{} 本次目标：{}".format(I.ping, ", ".join(selected)))
    return selected


def choose_adb_device():
    devices = get_adb_devices()
    if not devices:
        print("{} ADB 未连接或未授权！".format(I.err))
        return None
    if len(devices) == 1:
        return devices[0]
    print("\n多个 ADB 设备：")
    for index, device in enumerate(devices, 1):
        print("  {}. {}".format(index, device))
    raw = input("选择单台设备 (回车默认1): ").strip()
    if not raw:
        return devices[0]
    if raw.isdigit() and 0 < int(raw) <= len(devices):
        return devices[int(raw) - 1]
    print("{} 设备编号无效。".format(I.err))
    return None


def build_adb_permission_commands():
    """ADB-grantable permissions declared by the app; UI-only special access is excluded."""
    runtime = (
        "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "ACCESS_BACKGROUND_LOCATION",
        "POST_NOTIFICATIONS", "READ_PHONE_STATE", "RECEIVE_SMS", "SEND_SMS",
        "ACTIVITY_RECOGNITION", "NEARBY_WIFI_DEVICES",
        "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE",
    )
    commands = [
        ["pm", "grant", PACKAGE_NAME, "android.permission." + name] for name in runtime
    ]
    commands.extend([
        ["cmd", "appops", "set", PACKAGE_NAME, "SYSTEM_ALERT_WINDOW", "allow"],
        ["cmd", "appops", "set", PACKAGE_NAME, "START_FOREGROUND", "allow"],
        ["cmd", "appops", "set", PACKAGE_NAME, "RUN_IN_BACKGROUND", "allow"],
        ["cmd", "appops", "set", PACKAGE_NAME, "INSTANT_APP_START_FOREGROUND", "allow"],
        ["dumpsys", "deviceidle", "whitelist", "+" + PACKAGE_NAME],
    ])
    return commands

def build_adb_install_command(device, apk_path, grant_permissions=False):
    """Install without PackageInstaller's privileged INSTALL_GRANT_RUNTIME_PERMISSIONS flag.

    Runtime permissions are handled explicitly after installation via pm grant, where
    unsupported permissions can be classified against the device Android version.
    The legacy argument remains accepted for call-site compatibility but is ignored.
    """
    return ["adb", "-s", device, "install", "-r", "-t", "-d", apk_path]




def build_adb_one_click_injection_commands():
    """Legacy Rescue2 keep-alive/hidden-access batch; failures are reported per command."""
    return [
        ["cmd", "appops", "set", PACKAGE_NAME, "START_FOREGROUND", "allow"],
        ["cmd", "appops", "set", PACKAGE_NAME, "RUN_IN_BACKGROUND", "allow"],
        ["cmd", "appops", "set", PACKAGE_NAME, "INSTANT_APP_START_FOREGROUND", "allow"],
        ["pm", "grant", PACKAGE_NAME, "android.permission.WRITE_SECURE_SETTINGS"],
        ["dumpsys", "deviceidle", "whitelist", "+" + PACKAGE_NAME],
        ["cmd", "appops", "write-settings"],
        ["cmd", "appops", "set", PACKAGE_NAME, "SYSTEM_ALERT_WINDOW", "allow"],
    ]


def adb_inject_keepalive_and_hidden_permissions(device):
    """Run the historical one-click injection sequence on exactly one ADB serial."""
    results = []
    for command in build_adb_one_click_injection_commands():
        try:
            result = subprocess.run(
                ["adb", "-s", device, "shell"] + command,
                stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                encoding="utf-8", errors="replace", timeout=15)
            output = (result.stdout or "").strip()
            results.append({"command": command, "ok": result.returncode == 0,
                            "detail": output})
        except Exception as exc:
            results.append({"command": command, "ok": False,
                            "detail": "{}: {}".format(type(exc).__name__, exc)})
    succeeded = sum(1 for item in results if item["ok"])
    failed = len(results) - succeeded
    with print_lock:
        print("\n{} {} 一键注入：成功 {} 项，失败/系统不支持 {} 项".format(
            I.ok if failed == 0 else I.warn, device, succeeded, failed))
        for item in results:
            command_text = " ".join(item["command"])
            detail = (" -> " + item["detail"][:180]) if item["detail"] else ""
            print("  {} {}{}".format(I.ok if item["ok"] else I.warn,
                                      command_text, detail))
        print("  {} WRITE_SECURE_SETTINGS 等受系统版本、签名/权限级别限制；失败会如实列出，不伪报成功。".format(I.ping))
        print("  {} 无障碍、设备管理等系统页面授权仍需用户确认。".format(I.ping))
    return {"device": device, "succeeded": succeeded, "failed": failed,
            "results": results}


def run_adb_device_batch(devices, operation, label):
    """Run one independent operation per selected serial with bounded concurrency."""
    targets = list(dict.fromkeys(devices or []))
    if not targets:
        print("{} 未选择 ADB 目标设备。".format(I.warn))
        return []
    results_by_device = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=min(8, len(targets))) as pool:
        futures = {pool.submit(operation, device): device for device in targets}
        for future in concurrent.futures.as_completed(futures):
            device = futures[future]
            try:
                result = future.result()
                if not isinstance(result, dict):
                    result = {"ok": bool(result), "detail": str(result)}
                elif "ok" not in result:
                    if "failed" in result:
                        result = {**result, "ok": result["failed"] == 0,
                                  "detail": "成功 {} 项，失败/不适用 {} 项".format(
                                      result.get("succeeded", 0), result.get("failed", 0))}
                    else:
                        result = {**result, "ok": True,
                                  "detail": result.get("detail", "检查流程已完成；详见逐项状态输出")}
            except Exception as exc:
                result = {"ok": False, "detail": "{}: {}".format(type(exc).__name__, exc)}
            results_by_device[device] = result
    ordered = []
    for device in targets:
        result = results_by_device[device]
        ordered.append({"device": device, **result})
        with print_lock:
            print("  {} {}: {}".format(I.ok if result.get("ok") else I.err,
                                        device, result.get("detail", "")))
    success = sum(1 for item in ordered if item.get("ok"))
    print("{} {} 完成：{}/{} 台成功".format(
        I.ok if success == len(targets) else I.warn, label, success, len(targets)))
    return ordered


def _adb_safe_serial_name(device):
    return re.sub(r"[^A-Za-z0-9_.-]+", "_", str(device))[:80] or "device"


def _adb_unique_artifact_name(device, prefix, suffix):
    """Build a collision-resistant local/remote artifact name for one ADB operation."""
    return "{}_{}_{}{}".format(
        prefix, _adb_safe_serial_name(device), uuid.uuid4().hex, suffix)


def adb_grant_all_permissions(device):
    results = []
    for command in build_adb_permission_commands():
        try:
            result = subprocess.run(
                ["adb", "-s", device, "shell"] + command,
                stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                encoding="utf-8", errors="replace", timeout=15)
            output = (result.stdout or "").strip()
            unsupported = (
                "Unknown permission:" in output
                or "not a changeable permission type" in output
                or "does not exist" in output and "permission" in output.lower()
            )
            status = "not_applicable" if unsupported else (
                "success" if result.returncode == 0 else "failed")
            results.append((command, status, output))
        except Exception as exc:
            results.append((command, "failed", "{}: {}".format(type(exc).__name__, exc)))
    succeeded = sum(1 for _, status, _ in results if status == "success")
    not_applicable = sum(1 for _, status, _ in results if status == "not_applicable")
    failed = sum(1 for _, status, _ in results if status == "failed")
    with print_lock:
        print("\n{} {} 权限执行：成功 {} 项，不适用 {} 项，失败 {} 项".format(
            I.ok if failed == 0 else I.warn, device, succeeded, not_applicable, failed))
        for command, status, output in results:
            marker = I.ok if status == "success" else I.ping if status == "not_applicable" else I.warn
            suffix = " [N/A]" if status == "not_applicable" else ""
            print("  {} {}{}{}".format(marker, " ".join(command[1:]), suffix,
                  (" -> " + output[:160]) if output else ""))
        print("  {} 无障碍、设备管理、忽略电池优化、精确闹钟、全屏通知等特殊授权仍需系统页面确认；不会覆盖其他无障碍服务。".format(I.ping))
    return {"device": device, "succeeded": succeeded, "not_applicable": not_applicable,
            "failed": failed, "results": results}


def _adb_install_once(device, apk_path, configure_devicefinder):
    return subprocess.run(
        build_adb_install_command(device, apk_path, configure_devicefinder),
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        encoding="utf-8", errors="replace", timeout=180)


def _adb_reconnect_tcp_device(device):
    """Reconnect one selected TCP ADB serial once; never reset the global ADB server."""
    if ":" not in device or device.startswith("adb-"):
        return False, "非 TCP/IP serial，未自动重连"
    try:
        disconnect = subprocess.run(
            ["adb", "disconnect", device], stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, encoding="utf-8", errors="replace", timeout=8)
        disconnect_output = (disconnect.stdout or "").strip()
        connect = subprocess.run(
            ["adb", "connect", device], stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, encoding="utf-8", errors="replace", timeout=10)
        connect_output = (connect.stdout or "").strip()
        state = subprocess.run(
            ["adb", "-s", device, "get-state"], stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, encoding="utf-8", errors="replace", timeout=8)
        state_output = (state.stdout or "").strip()
        online = state.returncode == 0 and state_output == "device"
        return online, "disconnect={} | connect={} | state={}".format(
            disconnect_output[:100], connect_output[:160], state_output[:80])
    except Exception as exc:
        return False, "{}: {}".format(type(exc).__name__, exc)


def adb_install_apk_on_device(device, apk_path, package_name=None,
                             configure_devicefinder=False, allow_uninstall=False):
    if not os.path.isfile(apk_path):
        return {"device": device, "ok": False, "detail": "APK 文件不存在",
                "installed": False}
    try:
        result = _adb_install_once(device, apk_path, configure_devicefinder)
        output = (result.stdout or "").strip()
        if result.returncode != 0 and ("device offline" in output.lower()
                                       or "no devices/emulators found" in output.lower()):
            recovered, recovery_detail = _adb_reconnect_tcp_device(device)
            if recovered:
                result = _adb_install_once(device, apk_path, configure_devicefinder)
                output = (result.stdout or "").strip()
            else:
                return {"device": device, "ok": False, "installed": False,
                        "offline": True, "detail": "ADB 设备离线；单设备重连未恢复: " +
                                                   recovery_detail + " | " + output[:240]}
        if result.returncode != 0 or "Success" not in output:
            if allow_uninstall and package_name and "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in output:
                print("{} {} 检测到签名冲突，按用户确认尝试移除旧包...".format(I.warn, device))
                uninstall = subprocess.run(
                    ["adb", "-s", device, "uninstall", package_name],
                    stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                    encoding="utf-8", errors="replace", timeout=60)
                uninstall_output = (uninstall.stdout or "").strip()
                if uninstall.returncode != 0 or "Success" not in uninstall_output:
                    shell_uninstall = subprocess.run(
                        ["adb", "-s", device, "shell", "pm", "uninstall", package_name],
                        stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                        encoding="utf-8", errors="replace", timeout=60)
                    uninstall_output += " | " + (shell_uninstall.stdout or "").strip()
                    if shell_uninstall.returncode != 0 or "Success" not in (shell_uninstall.stdout or ""):
                        return {"device": device, "ok": False, "installed": False,
                                "detail": "签名冲突；卸载未成功，未禁用旧应用，也未继续安装: " +
                                          uninstall_output[:500], "signature_conflict": True}
                result = _adb_install_once(device, apk_path, configure_devicefinder)
                output = (result.stdout or "").strip()
            if result.returncode != 0 or "Success" not in output:
                return {"device": device, "ok": False, "installed": False,
                        "detail": output or "adb install 失败",
                        "signature_conflict": bool(package_name) and
                            "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in output}
        permission_result = {"failed": 0, "not_applicable": 0, "succeeded": 0}
        launch_ok = None
        if configure_devicefinder:
            permission_result = adb_grant_all_permissions(device)
            launch = subprocess.run(
                ["adb", "-s", device, "shell", "am", "start", "-n",
                 PACKAGE_NAME + "/.MainActivity"],
                stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                encoding="utf-8", errors="replace", timeout=20)
            launch_output = (launch.stdout or "").strip()
            launch_ok = launch.returncode == 0 and "Error:" not in launch_output
        configuration_ok = permission_result["failed"] == 0 and (
            launch_ok is True if configure_devicefinder else True)
        detail = output
        if configure_devicefinder:
            detail += " | 权限失败 {} 项 | 不适用 {} 项 | 启动请求 {}".format(
                permission_result["failed"], permission_result["not_applicable"],
                "已提交" if launch_ok else "失败")
        return {"device": device, "ok": configuration_ok, "installed": True,
                "configuration_ok": configuration_ok, "detail": detail,
                "permission_failed": permission_result["failed"],
                "permission_not_applicable": permission_result["not_applicable"],
                "launch_ok": launch_ok}
    except subprocess.TimeoutExpired:
        return {"device": device, "ok": False, "installed": False,
                "detail": "ADB 操作超时（安装 180 秒）"}
    except Exception as exc:
        return {"device": device, "ok": False, "installed": False,
                "detail": "{}: {}".format(type(exc).__name__, exc)}


def adb_install_apk_batch(devices, apk_path):
    targets = list(dict.fromkeys(devices or []))
    if not targets:
        print("{} 未选择 ADB 目标设备。".format(I.warn))
        return []
    # Rescue2 的 E-3/E-16 安装入口在本项目中专用于 DeviceFinder Candidate。
    # 不让 APK 元数据解析器的“未知/读取失败”结果阻断签名冲突回退；
    # 卸载目标与安装后配置统一使用项目固定包名。
    package_name = PACKAGE_NAME
    configure_devicefinder = True
    print("\n{} 并行覆盖安装 {} -> {} 台设备".format(
        I.send, os.path.basename(apk_path), len(targets)))
    print("{} 安装目标包名固定为 {}；先 adb install -r，只有签名冲突才进入卸载重装回退。".format(
        I.ping, PACKAGE_NAME))
    def run_batch(selected, allow_uninstall=False):
        results = []
        with concurrent.futures.ThreadPoolExecutor(max_workers=min(8, len(selected))) as pool:
            futures = {
                pool.submit(adb_install_apk_on_device, device, apk_path, package_name,
                            configure_devicefinder, allow_uninstall): device
                for device in selected
            }
            for future in concurrent.futures.as_completed(futures):
                device = futures[future]
                try:
                    result = future.result()
                except Exception as exc:
                    result = {"device": device, "ok": False, "detail": type(exc).__name__}
                results.append(result)
        results.sort(key=lambda item: selected.index(item["device"]))
        return results
    results = run_batch(targets)
    conflicts = [item["device"] for item in results if item.get("signature_conflict")]
    if conflicts and input(
            "{} 以下设备存在签名冲突：{}。卸载旧版会清除该应用本地数据，是否继续？(y/N): ".format(
                I.warn, ", ".join(conflicts))).strip().lower() == "y":
        retry = run_batch(conflicts, allow_uninstall=True)
        retry_by_device = {item["device"]: item for item in retry}
        results = [retry_by_device.get(item["device"], item) for item in results]
    for result in results:
        status = I.ok if result["ok"] else I.warn if result.get("installed") else I.err
        print("  {} {}: {}".format(status, result["device"], result.get("detail", "")))
        if result.get("installed") and configure_devicefinder and not result["ok"]:
            print("    APK 已安装，但后续授权/启动存在失败项；请按逐项结果处理。")
    installed_count = sum(1 for result in results if result.get("installed"))
    configured_count = sum(1 for result in results if result.get("configuration_ok"))
    failed_count = len(targets) - installed_count
    print("{} APK 安装结果：{}/{} 台已安装，{} 台安装未完成".format(
        I.ok if installed_count == len(targets) else I.warn,
        installed_count, len(targets), failed_count))
    if configure_devicefinder:
        print("{} 后续配置结果：{}/{} 台权限配置与启动均完成；不适用权限不计为失败".format(
            I.ok if configured_count == installed_count else I.warn,
            configured_count, installed_count))
    return results


def run_adb(device, shell_cmd, timeout=15):
    cmd = ["adb", "-s", device, "shell"] + shell_cmd
    try:
        if ":" in device:
            check = subprocess.run(["adb", "-s", device, "get-state"], capture_output=True, encoding="utf-8", errors="ignore", timeout=3)
            if "device" not in check.stdout:
                subprocess.run(["adb", "connect", device], capture_output=True, timeout=5)
                time.sleep(1)
        subprocess.run(cmd, check=True, capture_output=True, timeout=timeout)
        return True, ""
    except subprocess.CalledProcessError as e:
        return False, e.stderr.decode('utf-8', errors='ignore').strip() if e.stderr else "未知错误"
    except Exception as e: return False, str(e)

def get_apk_info(apk_path):
    for tool in ["aapt", "aapt2"]:
        try:
            res = subprocess.run([tool, "dump", "badging", apk_path], capture_output=True, encoding="utf-8", errors="ignore", timeout=5)
            if res.returncode == 0:
                for line in res.stdout.split('\n'):
                    if line.startswith("package:"):
                        match = re.search(r"name='([^']+)'", line)
                        if match: return match.group(1), f"({tool})"
        except Exception: pass
    try:
        with zipfile.ZipFile(apk_path, 'r') as z:
            data = z.read('AndroidManifest.xml')
            if PACKAGE_NAME.encode('utf-8') in data: return PACKAGE_NAME, "(特征匹配)"
            return "未知", "(zip匹配失败)"
    except Exception: return "读取失败", "异常"

def adb_collect_system_info(device):
    print(f"\n{I.doc} 设备环境深度采集... (请稍候，正在扫描底层硬件、网络与全部状态)")
    
    def get_prop(key):
        try: return subprocess.run(["adb", "-s", device, "shell", "getprop", key], capture_output=True, encoding="utf-8", errors="ignore", timeout=5).stdout.strip() or "未知"
        except: return "获取失败"

    def run_cmd(cmd):
        try: return subprocess.run(["adb", "-s", device, "shell"] + cmd, capture_output=True, encoding="utf-8", errors="ignore", timeout=8).stdout.strip()
        except: return ""

    def get_setting(namespace, key):
        val = run_cmd(["settings", "get", namespace, key])
        return val if val and val != "null" else "未知"

    try:
        brand = get_prop("ro.product.brand")
        model = get_prop("ro.product.model")
        android_ver = get_prop("ro.build.version.release")
        sdk_ver = get_prop("ro.build.version.sdk")
        patch = get_prop("ro.build.version.security_patch")
        cpu_abi = get_prop("ro.product.cpu.abi")
        
        mem_info = run_cmd(["cat", "/proc/meminfo"])
        mem_total, mem_avail = "未知", "未知"
        for line in mem_info.split("\n"):
            if "MemTotal" in line: mem_total = f"{int(line.split()[1]) // 1024} MB"
            if "MemAvailable" in line: mem_avail = f"{int(line.split()[1]) // 1024} MB"
            
        df_info = run_cmd(["df", "-h", "/data"]).split("\n")
        storage = "未知"
        if len(df_info) > 1:
            parts = df_info[1].split()
            if len(parts) >= 4: storage = f"{parts[2]} 已用 / {parts[1]} 总量 (剩 {parts[3]})"

        bat_info = run_cmd(["dumpsys", "battery"])
        bat_level, bat_temp, bat_status = "未知", "未知", "未知"
        for line in bat_info.split("\n"):
            if "level:" in line: 
                lvl = line.split(":")[1].strip()
                bat_level = f"{lvl}%" if lvl != "-1" else "读取异常(-1)"
            if "temperature:" in line: bat_temp = f"{int(line.split(':')[1].strip()) / 10.0} °C"
            if "status:" in line: bat_status = line.split(":")[1].strip()

        screen_size = run_cmd(["wm", "size"]).replace("Physical size: ", "")
        screen_state = "亮屏" if "mWakefulness=Awake" in run_cmd(["dumpsys", "power"]) else "息屏"
        lock_state = "已锁屏" if ("mDreamingLockscreen=true" in run_cmd(["dumpsys", "window"]) or "isStatusBarKeyguard=true" in run_cmd(["dumpsys", "window"])) else "未锁屏"

        airplane = get_setting("global", "airplane_mode_on")
        air_str = "开启" if airplane == "1" else "关闭" if airplane == "0" else "未知"
        mobile_data = get_setting("global", "mobile_data")
        mob_str = "开启" if mobile_data == "1" else "关闭" if mobile_data == "0" else "未知"
        bluetooth = get_setting("global", "bluetooth_on")
        bt_str = "开启" if bluetooth == "1" else "关闭" if bluetooth == "0" else "未知"
        nfc = get_setting("global", "nfc_on")
        nfc_str = "开启" if nfc == "1" else "关闭" if nfc == "0" else "未知"
        gps_mode = get_setting("secure", "location_mode")
        gps_str = {"0": "全关", "1": "仅GPS", "2": "仅网络", "3": "高精度"}.get(gps_mode, "未知")
        dnd_mode = get_setting("global", "zen_mode")
        dnd_str = "关闭" if dnd_mode == "0" else "已开启" if dnd_mode in ("1", "2", "3") else "未知"
        alarm_vol = get_setting("system", "volume_alarm")
        alarm_str = f"{alarm_vol}/15" if alarm_vol != "未知" else "未知"

        ip_addr = "无"
        ip_info = run_cmd(["ip", "addr", "show", "wlan0"])
        for line in ip_info.split("\n"):
            if "inet " in line: ip_addr = line.split()[1].split("/")[0]; break
            
        wifi_ssid = "未连接"
        wifi_rssi = ""
        wifi_status = run_cmd(["cmd", "wifi", "status"])
        if "connected to" in wifi_status:
            match = re.search(r'connected to "([^"]+)"', wifi_status)
            if match: wifi_ssid = match.group(1)
            match_rssi = re.search(r'RSSI:\s*(-\d+)', wifi_status)
            if match_rssi: wifi_rssi = match_rssi.group(1) + " dBm"
        else:
            wifi_info = run_cmd(["dumpsys", "wifi"])
            for line in wifi_info.split("\n"):
                if "mWifiInfo" in line and "SSID:" in line:
                    match = re.search(r'SSID:\s*"?([^",]+)"?', line)
                    if match and match.group(1).strip() != "<unknown ssid>":
                        wifi_ssid = match.group(1).strip()
                        match_rssi = re.search(r'RSSI:\s*(-\d+)', line)
                        if match_rssi: wifi_rssi = match_rssi.group(1) + " dBm"
                        break

        pkg_out = run_cmd(["dumpsys", "package", PACKAGE_NAME])
        ver, stopped, signature = "未安装", "未知", "未知"
        for i, line in enumerate(pkg_out.split("\n")):
            if "versionName=" in line: ver = line.strip().split("versionName=")[1].split(" ")[0]
            if "stopped=" in line: stopped = line.strip().split("stopped=")[1].split(" ")[0]
            if "signatures=" in line: signature = line.split("signatures=")[1].strip()
            
        apk_paths = [l.split(":")[1] for l in run_cmd(["pm", "path", PACKAGE_NAME]).split("\n") if l.startswith("package:")]
        app_size = "未知"
        if apk_paths:
            du_res = run_cmd(["ls", "-lh", apk_paths[0]]).split()
            if len(du_res) >= 5: app_size = du_res[4] + " (仅APK)"

        sensors_out = run_cmd(["dumpsys", "sensorservice"])
        sensor_list = []
        for line in sensors_out.split("\n"):
            line = line.strip()
            if any(k in line.upper() for k in ["ACCELEROMETER", "GYROSCOPE", "LIGHT", "PROXIMITY", "PRESSURE", "STEP_COUNTER", "SIGNIFICANT_MOTION"]):
                if "|" not in line and "handle" not in line and len(line) < 100 and "pid=" not in line:
                    sensor_list.append(line)
        sensor_list = list(set(sensor_list))

        tele_out = run_cmd(["dumpsys", "telephony.registry"])
        cell_lines = [l.strip() for l in tele_out.split("\n") if "CellIdentity" in l or "cid=" in l or "lac=" in l]
        
        loc_out = run_cmd(["dumpsys", "location"])
        last_loc = []
        capture = False
        for line in loc_out.split("\n"):
            if "last location" in line.lower() or "last known" in line.lower(): capture = True
            if capture:
                last_loc.append(line.strip())
                if len(last_loc) >= 4: break

        print("\n" + "=" * 55)
        print("【 硬件与系统 】")
        print(f"  品牌型号 : {brand} {model}")
        print(f"  安卓版本 : Android {android_ver} (API {sdk_ver}) | 补丁: {patch}")
        print(f"  CPU 架构 : {cpu_abi}")
        
        print("\n【 存储与内存 】")
        print(f"  运行内存 : 可用 {mem_avail} / 总计 {mem_total}")
        print(f"  存储空间 : {storage}")

        print("\n【 电池、屏幕与系统开关 】")
        print(f"  电池状态 : {bat_level} | {bat_temp} | 状态码:{bat_status}")
        print(f"  屏幕状态 : {screen_state} | {lock_state} | 分辨率: {screen_size}")
        print(f"  勿扰模式 : {dnd_str}")
        print(f"  闹钟音量 : {alarm_str}")
        print(f"  飞行模式 : {air_str} | 移动数据: {mob_str}")
        print(f"  蓝牙/NFC : 蓝牙 {bt_str} | NFC {nfc_str}")

        print("\n【 网络与定位 】")
        print(f"  WiFi状态 : SSID: {wifi_ssid} {wifi_rssi}")
        print(f"  WiFi IP  : {ip_addr}")
        print(f"  GPS 开关 : {gps_str}")

        print("\n【 App 运行状态 】")
        print(f"  版本号   : {ver}")
        print(f"  冻结状态 : {'已被冻结 (stopped=true)' if stopped == 'true' else '正常运行' if stopped == 'false' else '未知'}")
        print(f"  占用空间 : {app_size}")
        print(f"  应用签名 : {signature}")

        print("\n【 硬件传感器 (手环预演) 】")
        if sensor_list:
            for s in sensor_list[:10]: print(f"  {I.ok} {s}")
        else: print(f"  {I.err} 未发现核心传感器")

        print("\n【 基站与定位缓存 (降级预演) 】")
        if cell_lines:
            for c in cell_lines[:2]: print(f"  {I.send} {c[:80]}...")
        else: print(f"  {I.err} 无法获取基站")
            
        if last_loc:
            for l in last_loc[:2]: print(f"  {I.loc} {l[:80]}...")
        else: print(f"  {I.err} 无底层定位缓存")
            
        print("=" * 55)
        return True

    except Exception as e:
        print(f"{I.err} 采集失败: {e}")
        return False

def adb_check_permissions(device):
    print(f"\n{I.doc} 检查 {device} 权限状态...")
    try:
        subprocess.run(["adb", "connect", device], capture_output=True, timeout=5)
        time.sleep(0.5)
        pkg_res = subprocess.run(["adb", "-s", device, "shell", "dumpsys", "package", PACKAGE_NAME], stdout=subprocess.PIPE, encoding="utf-8", errors="ignore", timeout=10)
        pkg_out = pkg_res.stdout or ""
        if not pkg_out.strip():
            print(f"{I.err} 读取 Package 信息为空！")
            return
        if "stopped=true" in pkg_out:
            print(f"{I.warn} App 处于冻结状态！请先按 7 启动。")
            print("-" * 50)
    except Exception as e:
        print(f"{I.err} 获取状态失败: {e}")
        return

    runtime_perms = {
        "精确定位": "ACCESS_FINE_LOCATION", "粗略定位": "ACCESS_COARSE_LOCATION",
        "后台定位": "ACCESS_BACKGROUND_LOCATION", "通知权限": "POST_NOTIFICATIONS",
        "读取电话": "READ_PHONE_STATE", "接收短信": "RECEIVE_SMS", "发送短信": "SEND_SMS",
        "活动识别": "ACTIVITY_RECOGNITION", "周围WiFi": "NEARBY_WIFI_DEVICES",
        "读存储(旧)": "READ_EXTERNAL_STORAGE", "写存储(旧)": "WRITE_EXTERNAL_STORAGE",
        "修改安全": "WRITE_SECURE_SETTINGS"
    }
    app_ops = {
        "悬浮窗权限": "SYSTEM_ALERT_WINDOW", "前台豁免": "START_FOREGROUND",
        "后台运行": "RUN_IN_BACKGROUND", "瞬间前台": "INSTANT_APP_START_FOREGROUND",
        "所有文件": "MANAGE_EXTERNAL_STORAGE"
    }

    print("-" * 50)
    granted_section = False
    for line in pkg_out.split("\n"):
        if "grantedPermissions:" in line: granted_section = True
        elif "requested permissions:" in line or "install permissions:" in line or "runtime permissions:" in line: granted_section = False
        if granted_section:
            for name, pkg_perm in list(runtime_perms.items()):
                if pkg_perm in line and pkg_perm in runtime_perms.values():
                    print(f"  {I.ok} {name:<10} : 已授权")
                    del runtime_perms[pkg_perm]
                    
    for name, pkg_perm in runtime_perms.items():
        print(f"  {I.err} {name:<10} : 未授权")

    for name, op in app_ops.items():
        res = subprocess.run(["adb", "-s", device, "shell", "cmd", "appops", "get", PACKAGE_NAME, op], stdout=subprocess.PIPE, encoding="utf-8", errors="ignore", timeout=5)
        out_str = (res.stdout or "").lower()
        found = "allow" in out_str or "allowed" in out_str
        print(f"  {I.ok if found else I.err} {name:<10} : {'已授权' if found else '未授权'}")

    doze_res = subprocess.run(["adb", "-s", device, "shell", "dumpsys", "deviceidle", "whitelist"], stdout=subprocess.PIPE, encoding="utf-8", errors="ignore", timeout=5)
    doze_ok = PACKAGE_NAME in (doze_res.stdout or "")
    print(f"  {I.ok if doze_ok else I.err} {'电池白名单':<10} : {'已加入' if doze_ok else '未加入'}")

    acc_res = subprocess.run(["adb", "-s", device, "shell", "settings", "get", "secure", "enabled_accessibility_services"], stdout=subprocess.PIPE, encoding="utf-8", errors="ignore", timeout=5)
    acc_ok = PACKAGE_NAME in (acc_res.stdout or "")
    print(f"  {I.ok if acc_ok else I.err} {'无障碍服务':<10} : {'已开启' if acc_ok else '未开启'}")

    dpm_res = subprocess.run(["adb", "-s", device, "shell", "dumpsys", "device_policy"], stdout=subprocess.PIPE, encoding="utf-8", errors="ignore", timeout=5)
    dpm_ok = PACKAGE_NAME in (dpm_res.stdout or "")
    print(f"  {I.ok if dpm_ok else I.err} {'防卸载装甲':<10} : {'已激活' if dpm_ok else '未激活'}")

    print("-" * 50)
    print(f"{I.ping} 提示：如果有未授权项，请直接按 E -> 1 给这台设备一键注入权限！")
    return {"ok": True, "detail": "权限状态检查完成；未授权项请按上方逐项结果处理"}

def _safe_extract_zip(archive, destination):
    """Reject ZIP members whose resolved paths escape the extraction directory."""
    root = os.path.realpath(destination)
    for member in archive.infolist():
        target = os.path.realpath(os.path.join(root, member.filename))
        try:
            inside = os.path.commonpath((root, target)) == root
        except ValueError:
            inside = False
        if not inside:
            raise ValueError("ZIP 成员路径越界: {}".format(member.filename))
    archive.extractall(root)


def download_and_install_apk(devices):
    url = input("\n下载链接 (URL，0返回): ").strip()
    if not url or url == "0": return
    token = input("GitHub Token (回车跳过): ").strip() if "github" in url.lower() else ""
    filename = url.split("/")[-1].split("?")[0] or "downloaded_file"
    suffix = ".zip" if filename.lower().endswith(".zip") else (
        ".apk" if filename.lower().endswith(".apk") else "")
    fd, local_path = tempfile.mkstemp(prefix="rescue2_download_", suffix=suffix)
    os.close(fd)
    headers = {"User-Agent": "Mozilla/5.0"}
    if token: headers["Authorization"] = "Bearer " + token
    print("{} 下载至临时文件: {}".format(I.ping, local_path))
    extract_dir = None
    try:
        req = urllib.request.Request(url, headers=headers)
        with urllib.request.urlopen(req, timeout=60) as response, open(local_path, "wb") as out_file:
            shutil.copyfileobj(response, out_file)
        print("{} 下载完成。".format(I.ok))
        apk_to_install = None
        if filename.lower().endswith(".zip"):
            extract_dir = tempfile.mkdtemp(prefix="apk_extract_")
            with zipfile.ZipFile(local_path, "r") as archive:
                _safe_extract_zip(archive, extract_dir)
            candidates = [os.path.join(root, name) for root, _, files in os.walk(extract_dir)
                          for name in files if name.lower().endswith(".apk")]
            if candidates: apk_to_install = max(candidates, key=os.path.getsize)
        elif filename.lower().endswith(".apk"):
            apk_to_install = local_path
        if apk_to_install:
            adb_install_apk_batch(devices, apk_to_install)
        else:
            print("{} 下载内容中未找到 APK。".format(I.err))
    except Exception as exc:
        print("{} 下载/处理失败: {}: {}".format(I.err, type(exc).__name__, exc))
    finally:
        if extract_dir:
            shutil.rmtree(extract_dir, ignore_errors=True)
        try:
            if os.path.exists(local_path):
                os.remove(local_path)
        except OSError as exc:
            print("{} 临时下载文件清理失败: {}".format(I.warn, exc))

def install_any_apk(devices=None):
    while True:
        print("\n--- 任意 APK 安装工具箱 ---")
        print("  [1] 安装本机 APK（可多文件）")
        print("  [2] 在线下载并安装（URL）")
        print("  [3] 扫描下载目录批量安装")
        print("  [0] 返回上一层")
        choice = input("请选择 (0-3): ").strip()
        if choice == "0": return
        if choice not in ("1", "2", "3"):
            print("{} 无效菜单编号，请输入 0-3。".format(I.err)); continue
        targets = []
        if choice == "1":
            raw = input("请输入本地 APK 路径（支持引号包裹的空格路径，0返回）: ").strip()
            if raw == "0": return
            if not raw: continue
            targets = re.findall(r'"([^"]+)"|([^\s]+)', raw)
            targets = [quoted or plain for quoted, plain in targets]
        elif choice == "2":
            url = input("下载链接 (URL，0返回): ").strip()
            if url == "0": return
            if not url: continue
            filename = url.split("/")[-1].split("?")[0] or "downloaded_file.apk"
            if not filename.lower().endswith(".apk"): filename += ".apk"
            fd, save_path = tempfile.mkstemp(
                prefix="rescue2_apk_", suffix=".apk", dir=tempfile.gettempdir())
            os.close(fd)
            try:
                request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
                with urllib.request.urlopen(request, timeout=60) as response, open(save_path, "wb") as out_file:
                    shutil.copyfileobj(response, out_file)
                targets = [save_path]
            except Exception as exc:
                try:
                    if os.path.exists(save_path): os.remove(save_path)
                except OSError:
                    pass
                print("{} 下载失败: {}".format(I.err, exc))
                continue
        elif choice == "3":
            dirs = (["/sdcard/Download", os.path.expanduser("~/storage/downloads")]
                    if is_termux() else [])
            dirs.append(os.getcwd())
            seen = set()
            for directory in dirs:
                if os.path.isdir(directory):
                    for name in os.listdir(directory):
                        path = os.path.abspath(os.path.join(directory, name))
                        if name.lower().endswith(".apk") and path not in seen:
                            seen.add(path)
                            targets.append(path)
            if not targets:
                print("{} 默认目录中未找到 APK。".format(I.warn))
                continue
            print("\n找到 {} 个 APK：".format(len(targets)))
            for index, path in enumerate(targets, 1):
                print("  {}. {} ({:.1f}MB)".format(index, path, os.path.getsize(path)/1024/1024))
            raw = input("选择编号（逗号分隔/all，回车取消）: ").strip()
            if not raw: continue
            if raw == "0": continue
            if raw.lower() == "all": pass
            else:
                try:
                    parts = [item.strip() for item in raw.replace("，", ",").split(",")]
                    if not parts or any(not item.isdigit() for item in parts): raise ValueError("编号格式无效")
                    indexes = [int(item) for item in parts]
                    if any(index < 1 or index > len(targets) for index in indexes): raise ValueError("编号超出范围")
                    targets = list(dict.fromkeys(targets[index - 1] for index in indexes))
                except ValueError as exc:
                    print("{} {}，未执行安装。".format(I.err, exc)); continue
        if targets:
            selected_devices = list(devices or []) or choose_adb_devices()
            if not selected_devices:
                if choice == "2":
                    try:
                        if os.path.exists(save_path): os.remove(save_path)
                    except OSError:
                        pass
                continue
            try:
                for apk in targets:
                    adb_install_apk_batch(selected_devices, apk)
            finally:
                if choice == "2":
                    try:
                        if os.path.exists(save_path): os.remove(save_path)
                    except OSError as exc:
                        print("{} 临时 APK 清理失败: {}".format(I.warn, exc))

def adb_root_shell_console(device):
    """Request target-device superuser access through its installed su/root manager."""
    if not device:
        return
    print(f"\n{I.warn} 正在请求设备 {device} 的 Root Shell 授权...")
    print("如果设备安装了 Magisk 等 Root 管理器，请在设备端处理授权提示。")
    try:
        probe = subprocess.run(
            ["adb", "-s", device, "shell", "su -c " + shlex.quote("id")],
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            encoding="utf-8", errors="replace", timeout=30)
    except subprocess.TimeoutExpired:
        print(f"{I.err} Root 授权等待超时；请检查设备端授权提示。")
        return
    except Exception as exc:
        print(f"{I.err} Root 请求失败: {exc}")
        return

    probe_output = (probe.stdout or "").strip()
    if probe_output:
        print(probe_output)
    if probe.returncode != 0 or "uid=0" not in probe_output:
        print(f"{I.warn} 未获得 Root 权限（可能未 Root、授权被拒绝或 su 不可用）。")
        return

    print(f"{I.ok} 已获得目标设备 Root Shell。")
    print("输入任意 Shell 命令执行；输入 exit / quit 返回。")
    while True:
        try:
            command = input(f"root@{device}:# ").strip()
        except (EOFError, KeyboardInterrupt):
            print("\n退出 Root Shell。")
            return
        if command.lower() in ("exit", "quit"):
            return
        if not command:
            continue
        try:
            remote_command = "su -c " + shlex.quote(command)
            result = subprocess.run(
                ["adb", "-s", device, "shell", remote_command],
                stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                encoding="utf-8", errors="replace", timeout=300)
            if result.stdout:
                print(result.stdout, end="" if result.stdout.endswith("\n") else "\n")
            if result.returncode != 0:
                print(f"{I.warn} 命令退出码: {result.returncode}")
        except subprocess.TimeoutExpired:
            print(f"{I.err} 命令执行超时（300 秒）。")
        except Exception as exc:
            print(f"{I.err} 命令执行失败: {exc}")


def menu_e_adb_manager():
    while True:
        print("\n" + "=" * 50)
        print("  E. ADB 设备管理控制台")
        print("=" * 50)
        print("  [1] 一键注入保活与隐藏权限（回车全部设备；输入序号指定）")
        print("  [2] 批量授权普通权限（回车全部设备；输入序号指定）")
        print("  [3] 批量安装/覆盖安装 APK（回车全部设备；输入序号指定）")
        print("  [4] 强制停止 (Force-Stop)")
        print("  [5] 清除 App 数据")
        print("  [6] 截屏")
        print("  [7] 录屏 10 秒")
        print("  [8] 启动 App 主界面")
        print("  [9] 发送 ACTION 调试指令")
        print("  [10] 模拟系统环境 (断网/恢复/开机广播)")
        print("  [11] 抓取最近 50 行运行日志")
        print("  [12] 设备环境深度体检")
        print("  [13] ADB 强制拉取全量日志")
        print("  [14] 在线下载并批量安装 APK")
        print("  [15] 检查全量关键权限状态")
        print("  [16] 任意 APK 安装（支持多设备批量）")
        print("  设备选择规则：回车=全部在线设备；输入序号/逗号序号=指定设备；0=取消")
        print("  [0] 返回上一级")
        print("=" * 50)
        c = input("请输入编号 (0-16): ").strip()
        if c == "0":
            return
        if c in ("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16"):
            devices = choose_adb_devices()
            if not devices:
                continue
        else:
            print("{} 无效菜单编号。".format(I.err))
            continue

        if c == "1":
            print("\n{} 正在恢复原版一键注入流程...".format(I.term))
            run_adb_device_batch(devices, adb_inject_keepalive_and_hidden_permissions,
                                 "一键注入保活与隐藏权限")
        elif c == "2":
            print("\n{} 对所选设备批量执行 ADB 可授予的普通权限...".format(I.term))
            run_adb_device_batch(devices, adb_grant_all_permissions, "普通权限授权")
        elif c == "3":
            apks = [name for name in os.listdir(".") if name.lower().endswith(".apk")]
            if not apks:
                print("{} 未找到 APK。".format(I.err))
                continue
            apks.sort(key=lambda path: os.path.getmtime(path), reverse=True)
            print("\n找到以下 APK：")
            apk_info = []
            for index, apk in enumerate(apks, 1):
                package, _tool = get_apk_info(apk)
                apk_info.append((apk, package))
                print("  {}. {} ({:.1f}MB) {}".format(
                    index, apk, os.path.getsize(apk)/1024/1024,
                    "{} 包名匹配".format(I.ok) if package == PACKAGE_NAME else
                    "{} 包名不符/未知 ({})".format(I.warn, package)))
            raw = input("选择 APK 编号（回车默认1，0返回）: ").strip()
            if raw == "0":
                continue
            if raw and (not raw.isdigit() or not 1 <= int(raw) <= len(apks)):
                print("{} APK 编号无效。".format(I.err))
                continue
            index = int(raw)-1 if raw else 0
            apk_path, package = os.path.abspath(apks[index]), apk_info[index][1]
            if package not in (PACKAGE_NAME, "未知", "读取失败"):
                if input("{} 包名不符，仍继续？(y/N): ".format(I.warn)).strip().lower() != "y":
                    continue
            adb_install_apk_batch(devices, apk_path)
        elif c == "4":
            if input("{} 对 {} 台设备执行强制停止？(y/N): ".format(I.warn, len(devices))).strip().lower() != "y":
                continue
            run_adb_device_batch(devices, lambda d: _adb_simple_command(
                d, ["am", "force-stop", PACKAGE_NAME]), "强制停止")
        elif c == "5":
            if input("{} 清除 {} 台设备的 App 数据会删除本地数据，确认？(y/N): ".format(
                    I.warn, len(devices))).strip().lower() != "y":
                continue
            run_adb_device_batch(devices, lambda d: _adb_simple_command(
                d, ["pm", "clear", PACKAGE_NAME]), "清除 App 数据")
        elif c in ("6", "7"):
            media_dir = "screenshots"
            os.makedirs(media_dir, exist_ok=True)
            def capture(device):
                artifact = _adb_unique_artifact_name(
                    device, "screen", ".png" if c == "6" else ".mp4")
                remote = "/sdcard/rescue2_{}".format(artifact)
                local = os.path.abspath(os.path.join(media_dir, artifact))
                saved = False
                try:
                    if c == "6":
                        shot = subprocess.run(
                            ["adb", "-s", device, "shell", "screencap", "-p", remote],
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                            encoding="utf-8", errors="replace", timeout=20)
                    else:
                        shot = subprocess.run(
                            ["adb", "-s", device, "shell", "screenrecord",
                             "--time-limit", "10", remote],
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                            encoding="utf-8", errors="replace", timeout=25)
                    if shot.returncode != 0:
                        return {"ok": False, "detail": (shot.stdout or "采集失败")[:240]}
                    pulled = subprocess.run(
                        ["adb", "-s", device, "pull", remote, local],
                        stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                        encoding="utf-8", errors="replace", timeout=30)
                    if pulled.returncode != 0:
                        return {"ok": False, "detail": (pulled.stdout or "拉取失败")[:240]}
                    if not os.path.isfile(local) or os.path.getsize(local) == 0:
                        return {"ok": False, "detail": "拉取命令结束但本地文件不存在或为空"}
                    saved = True
                    return {"ok": True, "detail": "已保存 {}".format(local)}
                except Exception as exc:
                    return {"ok": False, "detail": "{}: {}".format(type(exc).__name__, exc)}
                finally:
                    try:
                        subprocess.run(
                            ["adb", "-s", device, "shell", "rm", "-f", remote],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=8)
                    except Exception:
                        pass
                    if not saved and os.path.exists(local):
                        try:
                            os.remove(local)
                        except OSError:
                            pass
            run_adb_device_batch(devices, capture, "截屏" if c == "6" else "录屏")
        elif c == "8":
            run_adb_device_batch(devices, lambda d: _adb_simple_command(
                d, ["am", "start", "-n", PACKAGE_NAME + "/.MainActivity"]), "启动 App")
        elif c == "9":
            print("\n--- ACTION 调试指令 ---")
            print("  [1] 强制上报\n  [2] 定位+上报\n  [3] 扫描 WiFi\n  [4] 拉日志上传\n  [5] 播放报警\n  [8] 改上报间隔为 1 分钟\n  [0] 返回")
            ac = input("请选择: ").strip()
            if ac == "0":
                continue
            action_map = {
                "1": ["am", "startservice", "-n", PACKAGE_NAME + "/.TrackingService", "-a", "ACTION_FORCE_REPORT"],
                "2": ["am", "startservice", "-n", PACKAGE_NAME + "/.TrackingService", "-a", "ACTION_LOCATE_ONCE"],
                "3": ["am", "startservice", "-n", PACKAGE_NAME + "/.TrackingService", "-a", "ACTION_SCAN_WIFI"],
                "4": ["am", "startservice", "-n", PACKAGE_NAME + "/.TrackingService", "-a", "ACTION_UPLOAD_LOG"],
                "5": ["am", "startservice", "-n", PACKAGE_NAME + "/.TrackingService", "-a", "ACTION_PLAY_ALARM"],
                "8": ["am", "startservice", "-n", PACKAGE_NAME + "/.TrackingService", "-a",
                      "ACTION_UPDATE_RUNTIME_CONFIG", "--es", "report_interval_seconds", "60"],
            }
            if ac not in action_map:
                print("{} 无效指令，0 返回。".format(I.warn))
                continue
            run_adb_device_batch(devices, lambda d: _adb_simple_command(d, action_map[ac]),
                                 "ACTION 调试指令")
        elif c == "10":
            print("\n--- 模拟系统环境 ---")
            print("  [1] 断网\n  [2] 恢复网络\n  [3] 模拟开机广播\n  [0] 返回")
            ec = input("请选择: ").strip()
            if ec == "0":
                continue
            if ec == "1":
                commands = [["svc", "wifi", "disable"], ["svc", "data", "disable"]]
            elif ec == "2":
                commands = [["svc", "wifi", "enable"], ["svc", "data", "enable"]]
            elif ec == "3":
                commands = [["am", "broadcast", "-a", "android.intent.action.BOOT_COMPLETED",
                             "-p", PACKAGE_NAME]]
            else:
                print("{} 无效指令，0 返回。".format(I.warn))
                continue
            if ec in ("1", "2") and input("{} 将改变所选设备的 Wi-Fi/移动数据状态，确认？(y/N): ".format(
                    I.warn)).strip().lower() != "y":
                continue
            def simulate(device):
                outputs = []
                ok = True
                for command in commands:
                    result = _adb_simple_command(device, command)
                    ok = ok and result["ok"]
                    outputs.append(result["detail"])
                return {"ok": ok, "detail": " | ".join(outputs)}
            run_adb_device_batch(devices, simulate, "模拟系统环境")
        elif c == "11":
            def tail_log(device):
                remote = "/sdcard/Android/data/{}/files/device_log.txt".format(PACKAGE_NAME)
                result = subprocess.run(["adb", "-s", device, "shell", "tail", "-n", "50", remote],
                                        stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                        encoding="utf-8", errors="replace", timeout=15)
                return {"ok": result.returncode == 0 and bool((result.stdout or "").strip()),
                        "detail": (result.stdout or "日志为空或读取失败")[:4000]}
            run_adb_device_batch(devices, tail_log, "抓取最近50行日志")
        elif c == "12":
            run_adb_device_batch(devices, adb_collect_system_info, "设备环境深度体检")
        elif c == "13":
            def pull_full_log(device):
                remote = "/sdcard/Android/data/{}/files/device_log.txt".format(PACKAGE_NAME)
                os.makedirs("received_logs", exist_ok=True)
                artifact = _adb_unique_artifact_name(device, "adb_pull", ".log")
                local = os.path.abspath(os.path.join("received_logs", artifact))
                result = subprocess.run(["adb", "-s", device, "exec-out", "cat", remote],
                                        stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=30)
                if result.returncode != 0 or not result.stdout:
                    return {"ok": False, "detail": "文件不存在、无权限或为空"}
                try:
                    with open(local, "wb") as output:
                        output.write(result.stdout)
                    return {"ok": True, "detail": "{} ({:.1f}KB)".format(local, len(result.stdout)/1024)}
                except Exception:
                    try:
                        if os.path.exists(local):
                            os.remove(local)
                    except OSError:
                        pass
                    raise
            run_adb_device_batch(devices, pull_full_log, "ADB 强制拉取全量日志")
        elif c == "14":
            download_and_install_apk(devices)
        elif c == "15":
            run_adb_device_batch(devices, adb_check_permissions, "检查全量关键权限")
        elif c == "16":
            install_any_apk(devices)


def _adb_simple_command(device, shell_command, timeout=20):
    try:
        result = subprocess.run(
            ["adb", "-s", device, "shell"] + list(shell_command),
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            encoding="utf-8", errors="replace", timeout=timeout)
        detail = (result.stdout or "").strip() or "exit={}".format(result.returncode)
        return {"ok": result.returncode == 0, "detail": detail[:400]}
    except Exception as exc:
        return {"ok": False, "detail": "{}: {}".format(type(exc).__name__, exc)}


# ===== 其他二级菜单 =====
def menu_a_server_config():
    while True:
        print("\n" + "=" * 50 + "\n  A. 服务器与配置\n" + "=" * 50)
        print("  [1] 换主服务器\n  [2] 换配置中心\n  [3] 改上报间隔（给出 ADB 命令）\n  [4] 临时服务器上报\n  [0] 返回")
        c = input("请选择 (0-4): ").strip()
        if c == "0": return
        if c not in ("1", "2", "3", "4"):
            print("{} 无效菜单编号，请输入 0-4。".format(I.err)); continue
        if c in ("1", "2", "4"):
            default_url = DEFAULT_CONFIG_URL if c == "2" else DEFAULT_SERVER_URL
            label = "新配置中心 URL" if c == "2" else ("临时 URL" if c == "4" else "新主服务器 URL")
            url = input("{} (回车默认 {}，0返回): ".format(label, default_url)).strip()
            if url == "0": continue
            url = url or default_url
            if not is_valid_url(url):
                print("{} URL 格式无效，未发送。".format(I.err)); continue
            targets = choose_targets_multi()
            if not targets: continue
            command = "FIND_ME_CONFIG" if c == "2" else ("FIND_ME_REPORT_TEMP" if c == "4" else "FIND_ME_SERVER")
            send_udp("{}:{}:{}".format(command, RESCUE_SECRET, url), targets)
        else:
            sec = input("上报间隔秒数（回车默认 1800，0返回）: ").strip()
            if sec == "0": continue
            if sec and (not sec.isdigit() or int(sec) < 1):
                print("{} 间隔必须是正整数，未生成命令。".format(I.err)); continue
            sec = sec or "1800"
            print("\n{} 需在目标设备上通过 ADB 执行：\nadb shell am startservice -n {}/.TrackingService -a ACTION_UPDATE_RUNTIME_CONFIG --es report_interval_seconds {}".format(I.warn, PACKAGE_NAME, sec))


def menu_b_cloud_switch():
    actions = {"1": ("FIND_ME_CLOUD_LOG", ":1"), "2": ("FIND_ME_CLOUD_LOG", ":0"),
               "3": ("FIND_ME_CHAT_LOCK", ""), "4": ("FIND_ME_CHAT_UNLOCK", "")}
    while True:
        print("\n" + "=" * 50 + "\n  B. 云端与开关\n" + "=" * 50)
        print("  [1] 开启云端日志\n  [2] 关闭云端日志\n  [3] 锁定聊天\n  [4] 解锁聊天\n  [0] 返回")
        c = input("请选择 (0-4): ").strip()
        if c == "0": return
        if c not in actions:
            print("{} 无效菜单编号，请输入 0-4。".format(I.err)); continue
        targets = choose_targets_multi()
        if targets:
            command, suffix = actions[c]
            send_udp("{}:{}{}".format(command, RESCUE_SECRET, suffix), targets)


def menu_c_message_cleanup(local_ip):
    while True:
        print("\n" + "=" * 50 + "\n  C. 消息与清理\n" + "=" * 50)
        print("  [1] 悬浮文字（需手机亮屏）\n  [2] 清空留言\n  [3] 设置紧急号码\n  [4] 拉日志（自定义 URL）\n  [0] 返回")
        c = input("请选择 (0-4): ").strip()
        if c == "0": return
        if c not in ("1", "2", "3", "4"):
            print("{} 无效菜单编号，请输入 0-4。".format(I.err)); continue
        value = ""
        if c == "1":
            value = input("悬浮文字内容（0返回）: ").strip()
            if not value or value == "0": continue
        elif c == "3":
            value = input("报警短信手机号（0返回）: ").strip()
            if not value or value == "0": continue
        elif c == "4":
            default_url = "http://{}:{}/api/report".format(local_ip, LOG_PORT)
            value = input("接收 URL (回车默认 {}，0返回): ".format(default_url)).strip()
            if value == "0": continue
            value = value or default_url
            if not is_valid_url(value):
                print("{} URL 格式无效，未发送。".format(I.err)); continue
        targets = choose_targets_multi()
        if not targets: continue
        if c == "1": send_udp("FIND_ME_FLOAT:{}:{}".format(RESCUE_SECRET, value), targets)
        elif c == "2": send_udp("FIND_ME_CLEAR_HISTORY:{}".format(RESCUE_SECRET), targets)
        elif c == "3": send_udp("FIND_ME_SET_SMS_NUM:{}:{}".format(RESCUE_SECRET, value), targets)
        elif c == "4":
            clear_choice = input("上传后清空手机本地日志？(y/N，0取消): ").strip().lower()
            if clear_choice != "0": pull_logs_multi(targets, value, clear_choice == "y")


def menu_d_diagnostic():
    actions = {"1": "FIND_ME_SCAN_WIFI", "2": "FIND_ME_RESTART_UDP", "3": "FIND_ME_TEST_LOW_BATTERY"}
    while True:
        print("\n" + "=" * 50 + "\n  D. 诊断工具\n" + "=" * 50)
        print("  [1] 扫描 WiFi\n  [2] 重启 UDP\n  [3] 模拟低电量\n  [4] 定时探测\n  [5] 扫描局域网\n  [6] 一键拉取诊断 ZIP\n  [0] 返回")
        c = input("请选择 (0-6): ").strip()
        if c == "0": return
        if c not in ("1", "2", "3", "4", "5", "6"):
            print("{} 无效菜单编号，请输入 0-6。".format(I.err)); continue
        if c == "5": scan_lan_devices(); continue
        targets = choose_targets_multi()
        if not targets: continue
        if c == "4": periodic_probe(targets)
        elif c == "6":
            receiver_url = "http://{}:{}/api/report".format(get_local_ip(), LOG_PORT)
            pull_diagnostics_multi(targets, receiver_url)
        else: send_udp("{}:{}".format(actions[c], RESCUE_SECRET), targets)


def menu_f_todo():
    print("\n" + "=" * 50 + "\n  未来功能规划 (TODO)\n" + "=" * 50)
    print("  [已完成] H1b 串行化离线补发\n  [已完成] ADB 一键保活与设备控制\n  [计划中] FMD 定位降级\n  [计划中] Cell 基站双源反查\n  [计划中] Veto 紧急宏指令\n  [计划中] Traccar 运动状态机\n  [计划中] HealthMonitor 手环化\n" + "=" * 50)
    input("按回车或输入 0 返回...")


def menu_g_admin_identity():
    """Manage the independent Rescue2 administrator identity; never touches RESCUE_SECRET."""
    try:
        from rescue2_admin_identity import Rescue2AdminIdentity
        identity = Rescue2AdminIdentity(Rescue2AdminIdentity.default_key_path()).load_or_create()
    except Exception as exc:
        print("{} 管理员身份不可用: {}: {}".format(I.err, type(exc).__name__, exc))
        print("不会回退到 RESCUE_SECRET，也不会降低旧版救援功能。")
        input("按回车返回..."); return
    while True:
        print("\n" + "=" * 50 + "\n  G. Rescue2 超级管理员身份\n" + "=" * 50)
        print("  管理员密钥已就绪（Windows 当前用户 DPAPI 保护）")
        print("  SHA-256 指纹: {}".format(identity.fingerprint))
        print("  [1] 导出公钥信任文件（可复制到 Android 导入）")
        print("  [0] 返回")
        choice = input("请选择 (0-1): ").strip()
        if choice == "0": return
        if choice != "1":
            print("{} 无效菜单编号，请输入 0 或 1。".format(I.err)); continue
        try:
            export_dir = os.path.abspath("admin_identity_exports")
            filename = "rescue2_admin_" + time.strftime("%Y%m%d_%H%M%S") + ".json"
            path = identity.export_public_identity_file(os.path.join(export_dir, filename))
            print("{} 已导出公钥文件: {}".format(I.ok, path))
            print("文件仅包含公钥、指纹和协议版本，不包含私钥。")
        except Exception as exc:
            print("{} 公钥导出失败: {}: {}".format(I.err, type(exc).__name__, exc))

# ===== 主菜单 =====
def show_devices():
    with _state_lock: devices = dict(DISCOVERED_DEVICES)
    if not devices: print("\n暂无已发现设备"); return
    now = time.time()
    print(f"\n已发现设备（{len(devices)} 台）：")
    print(f"{'设备ID':<28} {'IP':<16} {'电量':<6} {'WiFi':<20} {'最后活跃':<10}")
    print("-" * 90)
    for dev_id, info in devices.items():
        last = max(info.get("last_seen", 0), info.get("last_log", 0), info.get("last_chat", 0))
        ago = max(0, int(now - last))
        ago_str = (f"{ago}秒前" if ago < 60 else f"{ago // 60}分钟前" if ago < 3600 else f"{ago // 3600}小时前" if ago < 86400 else "很久前") if last > 0 else "从未"
        ip = info.get("source_ip_lan") or info.get("source_ip") or info.get("ip", "?")
        batt = f"{info.get('battery', '?')}%"
        wifi = str(info.get("wifi", "?"))[:18]
        tag = "" if info.get("last_seen", 0) > 0 else " [仅UDP]"
        _bv = str(info.get("build_version", "旧版"))[:20]
        print(f"{dev_id:<28} {ip:<16}{tag:<10} {batt:<8} {wifi:<20} {ago_str:<10} {_bv}")
    print()

def status_line():
    with _state_lock:
        dev_count = len(DISCOVERED_DEVICES)
        latest = max([max(info.get("last_seen", 0), info.get("last_log", 0), info.get("last_chat", 0)) for info in DISCOVERED_DEVICES.values()] or [0])
    ago_str = "无"
    if latest > 0:
        ago = max(0, int(time.time() - latest))
        ago_str = f"{ago}秒前" if ago < 60 else f"{ago // 60}分钟前" if ago < 3600 else f"{ago // 3600}小时前"
    
    recv_str = I.ok if RECEIVER_OK else I.err
    udp_str = I.ok if UDP_OK else I.err
    
    return f"{I.ping} 设备 {dev_count} 台 | 接收端 {LOG_PORT} {recv_str} | UDP {udp_str} | 最近活动 {ago_str}"

def print_main_menu(local_ip):
    print("\n" + "=" * 50)
    print(f"  {I.term} DeviceFinder 救援终端 (Ultimate)")
    print(f"  环境: {env_name()}  |  IP: {local_ip}")
    print("=" * 50)
    
    print("\n【 高频操作 】")
    print("  [1] 强制上报        [2] 定位+上报")
    print("  [3] 拉取日志        [4] 查看设备")
    print("  [5] 播放警报        [6] 对讲机        [P] 远程陪伴(推URL)")
    
    print("\n【 系统级保活与紧急指令 】")
    print("  [7] 注入 ADB 保活   [8] 紧急寻找")
    
    print("\n【 设备管理与规划 】")
    print("  [E] ADB 控制台      [G] Rescue2 管理员身份\n  [T] 未来规划 (TODO)")
    
    print("\n【 更多分类 】")
    if is_termux():
        print("  [A] 服务器/配置     [B] 云端与开关")
        print("  [C] 消息与清理      [D] 诊断工具")
    else:
        print("  [A] 服务器与配置    -> 换 URL / 改间隔 / 临时上报")
        print("  [B] 云端与开关      -> 云端日志 / 聊天锁")
        print("  [C] 消息与清理      -> 悬浮 / 留言 / 短信 / 自定义拉日志")
        print("  [D] 诊断工具        -> 扫描 / 探测 / 重启")
        
    print("\n  [X] 扫描局域网      [0] 退出")
    print("=" * 50)
    print(status_line())
    print("=" * 50)

def send_emergency():
    print(f"\n{I.warn} 即将发送紧急宏指令！")
    targets = choose_targets_multi("请选择紧急呼叫目标: ")
    if targets:
        # v2.0.2 补丁：拆解为客户端支持的 3 个真实指令，顺序为 定位 -> 上报 -> 警报
        print(f"{I.send} [1/3] 唤醒手机定位模块...")
        send_udp(f"FIND_ME_LOCATE_ONCE:{RESCUE_SECRET}", targets, quiet=True)
        
        print(f"{I.send} [2/3] 触发强力上报...")
        send_udp(f"FIND_ME_REPORT:{RESCUE_SECRET}", targets, quiet=True)
        
        print(f"{I.send} [3/3] 播放最高警报...")
        send_udp(f"FIND_ME_ALARM:{RESCUE_SECRET}", targets, quiet=True)
        
        print(f"{I.ok} 紧急三连击指令已全部下发。")
        print(f"{I.ping} 提示：手机收到指令后，会将最新位置上报至其【已配置的主服务器(server2)】。")
        print(f"      如果你需要让手机直接上报到本机(PC/Termux)，请使用主菜单 [1] 或 [C] 菜单进行临时定向抓包。")

def main():
    local_ip = get_local_ip()
    while True:
        print_main_menu(local_ip)
        choice = input("请输入 (0-8, A-G, T, X, P): ").strip().upper().rstrip(".、,，")
        if choice == '0': print("退出。"); break
        elif choice == 'X': scan_lan_devices()
        elif choice == 'A': menu_a_server_config()
        elif choice == 'B': menu_b_cloud_switch()
        elif choice == 'C': menu_c_message_cleanup(local_ip)
        elif choice == 'D': menu_d_diagnostic()
        elif choice == 'E': menu_e_adb_manager()
        elif choice == 'G': menu_g_admin_identity()
        elif choice == 'T': menu_f_todo()
        elif choice == '1':
            targets = choose_targets_multi()
            if targets:
                send_udp_and_wait(f"FIND_ME_REPORT_TEMP:{RESCUE_SECRET}:http://{local_ip}:{LOG_PORT}/api/report", targets, 15)
        elif choice == '2':
            target = choose_targets_multi()
            if target:
                send_udp(f"FIND_ME_LOCATE_ONCE:{RESCUE_SECRET}", target)
                time.sleep(5)
                send_udp_and_wait(f"FIND_ME_REPORT_TEMP:{RESCUE_SECRET}:http://{local_ip}:{LOG_PORT}/api/report", target, 15)
        elif choice == '3':
            targets = choose_targets_multi()
            if targets:
                clear_choice = input("上传后清空手机本地日志？(y/N，0取消): ").strip().lower()
                if clear_choice != "0":
                    pull_logs_multi(targets, f"http://{local_ip}:{LOG_PORT}/api/report", clear_choice == "y")
        elif choice == '4': show_devices()
        elif choice == '5':
            targets = choose_targets_multi()
            if targets: send_udp(f"FIND_ME_ALARM:{RESCUE_SECRET}", targets)
        elif choice == '6':
            chat = input("对讲消息内容: ").strip()
            if chat and chat != "0":
                targets = choose_targets_multi()
                if targets: send_chat_v2(chat, targets)
        # 2026-11-20 ：1:45 精准插入以下独立特权流处理分支：
        elif choice == 'P':
            input_val = input("\n请输入远程陪伴媒体 URL / 直播源 / H5 网页地址（0返回）: ").strip()
            if not input_val or input_val == "0": continue
            
            # 🌟 1. 协议自适应防重叠补全门：100% 对齐我们昨晚确定的双反斜杠强逃逸安全法则
            media_url = input_val
            if not re.match(r"^[a-zA-Z]+://", media_url):
                media_url = "http://" + media_url
                
            lower_url = media_url.toLowerCase() if hasattr(media_url, "toLowerCase") else media_url.lower()
            
            # 🌟 2. 多路强感知网关：零提示、全自动无痕分流判型
            action = "push_photo" # 默认归图
            
            # 视频流特征识别（含直播源 m3u8 / 商业分流直播特征）
            if (".mp4" in lower_url or ".webm" in lower_url or ".m3u8" in lower_url or "live" in lower_url or "stream" in lower_url):
                action = "push_video"
            # 🎵 音频流特征识别（网络电台/相声戏曲）
            elif (".mp3" in lower_url or ".wma" in lower_url or ".aac" in lower_url or "audio" in lower_url or "radio" in lower_url or "fm" in lower_url):
                action = "push_audio"
            # 🌐 全屏网页 H5 路由特征自愈
            elif (".jpg" not in lower_url and ".png" not in lower_url and ".gif" not in lower_url and ".jpeg" not in lower_url and ".bmp" not in lower_url and ".webp" not in lower_url):
                action = "push_web"
                
            # 🌟 3. 选择要远端开屏的老人手机目标
            targets = choose_targets_multi(f"请选择接收该 [{action}] 媒体的目标设备: ")
            if targets:
                print(f"{I.send} 正在通过独立陪伴网关同步下发信令 [{action}] -> {media_url}")
                send_udp(f"FIND_ME_{action.upper()}:{RESCUE_SECRET}:{media_url}", targets)
        elif choice == '7':
            devices = choose_adb_devices()
            if devices:
                run_adb_device_batch(devices, adb_inject_keepalive_and_hidden_permissions,
                                     "一键注入保活与隐藏权限")
        elif choice == '8': send_emergency()
        else: print(f"{I.err} 无效输入: {choice!r}，请输入 0-8, A-G, T, X, P")

if __name__ == "__main__":
    _install_shutdown_handlers()
    print(f"[RS] rescue2.py Ultimate {BUILD_VERSION} (协议 v{PROTOCOL_VERSION})")
    print("\n正在启动内置服务...")
    print(f"   环境: {env_name()}")
    print(f"   本机 IP: {get_local_ip()}")
    print(f"   运行日志: {_DIAG_LOG_PATH}")
    _diag_event("rescue2_startup", **_build_identity_fields(),
                environment=env_name(), local_ip=get_local_ip(),
                pid=os.getpid(), log_path=_DIAG_LOG_PATH)
    restored_chat = _restore_chat_history()
    if restored_chat:
        print(f"\n{I.chat} 已恢复最近 {len(restored_chat)} 条本机对讲记录：")
        for msg_time, sender, content in restored_chat:
            print(f"  [{msg_time}] [{sender}] {content}")


    if is_termux():
        print("\n" + "!" * 50)
        print("[Termux 运行提示]")
        missing_deps = []
        if not shutil.which("adb"): missing_deps.append("android-tools")
        if not shutil.which("ip"): missing_deps.append("iproute2")
        if not shutil.which("arp"): missing_deps.append("net-tools")
        if missing_deps:
            print(f"{I.warn} 检测到缺少依赖包: {', '.join(missing_deps)}")
            print(f"请先执行: pkg install {' '.join(missing_deps)}")
        else:
            print(f"{I.ok} 依赖环境检测通过 (adb, ip, arp 已安装)")
        print(f"{I.warn} 警告：手机息屏后 Termux 可能会被系统挂起！")
        print(f"强烈建议在另一个 Termux 窗口执行: termux-wake-lock")
        if not get_adb_devices():
            print(f"{I.send} 提示：当前未检测到 ADB 设备。如使用无线调试，请执行:")
            print("   adb connect <手机IP>:<端口>")
        print("!" * 50 + "\n")

    threading.Thread(target=start_log_receiver, daemon=True).start()
    time.sleep(0.3)
    threading.Thread(target=udp_listener, daemon=True).start()
    time.sleep(0.3)
    if os.environ.get("DF_RESCUE_HEADLESS", "0").strip() == "1":
        print("[RS] headless listener harness ready", flush=True)
        while not _V2_STOP_EVENT.wait(0.25):
            pass
    else:
        try:
            main()
        except KeyboardInterrupt:
            _V2_STOP_EVENT.set()
            _V2_PACKET_DISPATCHER.close()
            print("\n手动中断退出。")
            sys.exit(0)
