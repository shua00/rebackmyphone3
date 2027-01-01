"""Shared, dependency-free persistence primitives for LAN P2P services."""
import ipaddress
import os
import queue
from collections import OrderedDict
import sqlite3
import threading
import time
import uuid
from contextlib import nullcontext
from dataclasses import dataclass

from lan_p2p_network_paths import IPv4InterfacePath, send_datagram_on_path


def resolve_sqlite_database_path(script_file, env_var, default_filename):
    """Resolve one durable SQLite path; reject ambiguous overrides and never fall back."""
    configured = os.environ.get(env_var)
    if configured is None:
        candidate = os.path.join(
            os.path.dirname(os.path.abspath(script_file)), default_filename)
    else:
        if not isinstance(configured, str) or not configured.strip():
            raise ValueError("{} must be a non-empty absolute file path".format(env_var))
        configured = os.path.expanduser(configured.strip())
        if not os.path.isabs(configured):
            raise ValueError("{} must be an absolute file path".format(env_var))
        candidate = configured

    resolved = os.path.realpath(os.path.abspath(candidate))
    if os.path.isdir(resolved):
        raise ValueError("SQLite database path points to a directory")
    parent = os.path.dirname(resolved)
    try:
        os.makedirs(parent, exist_ok=True)
    except OSError as exc:
        raise RuntimeError("cannot prepare SQLite database directory") from exc
    if not os.path.isdir(parent):
        raise RuntimeError("SQLite database parent is not a directory")
    return resolved


_ACK_ENDPOINT_LOCK = threading.RLock()
# Fixed-size lock striping serializes discovery dispatches for the same message
# without retaining an unbounded per-message lock registry.
_DISCOVERY_DISPATCH_LOCKS = tuple(threading.Lock() for _ in range(64))


# Must match Android LanChatStore.FIRST_DISCOVERY_WINDOW_MS.
FIRST_DISCOVERY_WINDOW_MS = 10_000
MAX_PEER_ID_BYTES = 128
MAX_DATAGRAM_BYTES = 1200
MAX_OUTBOX_TARGET_ATTEMPTS = 8
OUTBOX_RETRY_RECOVERY_COOLDOWN_MS = 60_000
_PEER_ROUTE_SCHEMA_VERSION = 2
_PEER_ROUTE_SCHEMA_LOCK = threading.RLock()
_PEER_ROUTE_SCHEMA_READY = set()
_OUTBOX_SCHEMA_INIT_LOCK = threading.RLock()
_OUTBOX_SCHEMA_READY = {}


def _read_system_boot_id():
    """Return an OS boot identity shared by every process on this machine."""
    try:
        with open("/proc/sys/kernel/random/boot_id", "r", encoding="ascii") as source:
            value = source.read(128).strip()
        return value if value else ""
    except (OSError, UnicodeError):
        # Windows and other non-proc platforms still need a process-independent boot epoch.
        # Wall-clock minus monotonic uptime is stable across processes; minute rounding
        # absorbs small read-time differences. A clock correction fails closed by resetting
        # short-lived challenges rather than retaining an incomparable monotonic watermark.
        try:
            boot_time = int(round((time.time() - time.monotonic()) / 60.0) * 60)
            return "boot-time:" + str(boot_time)
        except Exception:
            return ""

def shutdown_deadline(timeout_seconds, default_seconds=5.0):
    try:
        timeout = float(timeout_seconds)
    except (TypeError, ValueError, OverflowError):
        timeout = float(default_seconds)
    return time.monotonic() + max(0.0, timeout)


def remaining_shutdown_time(deadline):
    return max(0.0, float(deadline) - time.monotonic())


class LanP2PStorageError(RuntimeError):
    """A durable LAN P2P ledger operation failed; callers must not treat it as empty state."""


@dataclass(frozen=True)
class RecoverySnapshot:
    """Immutable coherent candidate for one Outbox recipient and exact Peer×Path."""
    sender_scope: str
    message_id: str
    peer_id: str
    sender_peer_id: str
    body: str
    created_at_ms: int
    outbox_state: str
    target_status: str
    attempt_count: int
    last_attempt_at: int
    last_attempt_endpoint: str
    last_attempt_path_fingerprint: str
    last_attempt_route_version: int
    fragment_count: int
    fragment_ack_bitmap: str
    endpoint_ip: str
    endpoint_port: int
    path_fingerprint: str
    route_version: int
    interface_name: str
    interface_index: int
    local_address: str
    prefix_length: int
    last_verified_at: float
    lease_expires_at: float

    @property
    def endpoint(self):
        return (self.endpoint_ip, self.endpoint_port)

    @property
    def path(self):
        return IPv4InterfacePath(self.interface_name, self.local_address,
                                 self.prefix_length, None, self.interface_index)


class DispatchedPacket(dict):
    """Authenticated envelope carrying OS-derived ingress metadata outside the wire fields."""
    def __init__(self, envelope, ingress_path=None, observation_sequence=0,
                 prior_observation_sequence=0, listener_socket=None, datagram_sha256=None):
        super().__init__(envelope)
        self.ingress_path = ingress_path
        self.observation_sequence = int(observation_sequence)
        self.prior_observation_sequence = int(prior_observation_sequence)
        self.datagram_sha256 = str(datagram_sha256 or "") or None
        self.listener_socket_id = id(listener_socket) if listener_socket is not None else None
        try:
            self.listener_socket_fd = listener_socket.fileno() if listener_socket is not None else None
        except Exception:
            self.listener_socket_fd = None

    def is_listener_current(self, listener_socket):
        if self.listener_socket_id is None or id(listener_socket) != self.listener_socket_id:
            return self.listener_socket_id is None
        if self.listener_socket_fd is None:
            return True
        try:
            return listener_socket.fileno() == self.listener_socket_fd and self.listener_socket_fd >= 0
        except Exception:
            return False


class BoundedPacketDispatcher:
    """Bounded ACK, peer-control, and chat-message lanes for authenticated LAN packets.

    ACK work cannot queue behind peer discovery or durable chat-message writes.
    Peer hello/ack retain FIFO ordering in their own lane. Full queues reject the
    datagram; existing message IDs, duplicate ACKs, and nonce challenges recover it.
    """
    PEER_PACKET_TYPES = frozenset(("peer.hello", "peer.ack"))

    def __init__(self, handler, name, on_error=None, ack_capacity=64,
                 peer_capacity=64, message_capacity=128):
        if not callable(handler):
            raise ValueError("packet handler must be callable")
        if min(int(ack_capacity), int(peer_capacity), int(message_capacity)) < 1:
            raise ValueError("packet dispatcher capacities must be positive")
        self._handler = handler
        self._name = str(name or "lan")
        self._on_error = on_error
        self._ack_queue = queue.Queue(maxsize=int(ack_capacity))
        self._peer_queue = queue.Queue(maxsize=int(peer_capacity))
        self._message_queue = queue.Queue(maxsize=int(message_capacity))
        self._start_lock = threading.Lock()
        # Serializes admission with close(): once close begins, no packet may
        # slip into a queue after workers have observed an empty closed queue.
        self._admission_lock = threading.Lock()
        self._workers = []
        self._closed = threading.Event()
        self._observation_lock = threading.Lock()
        self._latest_observations = OrderedDict()

    def _start_workers(self):
        with self._start_lock:
            if self._closed.is_set():
                return False
            if not self._workers:
                for lane, target_queue in (
                        ("ack", self._ack_queue),
                        ("peer", self._peer_queue),
                        ("message", self._message_queue)):
                    worker = threading.Thread(
                        target=self._run_lane,
                        args=(target_queue, lane),
                        daemon=True,
                        name="lan-p2p-" + self._name + "-" + lane)
                    self._workers.append(worker)
                    worker.start()
            return True

    def submit(self, envelope, sock, addr, ingress_path=None, datagram_sha256=None):
        if not isinstance(envelope, dict):
            return False
        with self._admission_lock:
            if self._closed.is_set():
                return False
            if not self._start_workers():
                return False
            packet_type = envelope.get("type")
            if packet_type in ("chat.ack", "chat.fragment.ack"):
                target_queue = self._ack_queue
            elif packet_type in self.PEER_PACKET_TYPES:
                target_queue = self._peer_queue
            else:
                target_queue = self._message_queue
            observation_sequence = time.monotonic_ns()
            peer_id = str(envelope.get("sender_peer_id") or "")
            path_fingerprint = str(getattr(ingress_path, "path_fingerprint", "") or "")
            observation_key = (peer_id, path_fingerprint) if peer_id and path_fingerprint else None
            prior_observation_sequence = 0
            if observation_key is not None:
                with self._observation_lock:
                    prior_observation_sequence = int(self._latest_observations.get(observation_key, 0))
                    if (packet_type in ("peer.hello", "chat.message", "chat.fragment")
                            and observation_sequence > prior_observation_sequence):
                        self._latest_observations[observation_key] = observation_sequence
                        self._latest_observations.move_to_end(observation_key)
                        while len(self._latest_observations) > 4096:
                            self._latest_observations.popitem(last=False)
            try:
                target_queue.put_nowait((DispatchedPacket(envelope, ingress_path,
                    observation_sequence, prior_observation_sequence, sock, datagram_sha256), sock, addr))
                return True
            except queue.Full:
                return False

    def _run_lane(self, target_queue, lane):
        while not self._closed.is_set() or not target_queue.empty():
            try:
                item = target_queue.get(timeout=0.1)
            except queue.Empty:
                continue
            try:
                envelope, sock, addr = item
                if isinstance(envelope, DispatchedPacket) and not envelope.is_listener_current(sock):
                    continue
                self._handler(envelope, sock, addr)
            except Exception as exc:
                if self._on_error is not None:
                    try:
                        self._on_error(exc, lane)
                    except Exception:
                        pass
            finally:
                target_queue.task_done()

    def close(self, timeout_seconds=1.0):
        """Reject new packets, drain accepted queue items, and join every lane."""
        with self._admission_lock:
            self._closed.set()
        try:
            timeout = max(0.0, float(timeout_seconds))
        except (TypeError, ValueError):
            timeout = 1.0
        deadline = time.monotonic() + timeout
        for worker in self._workers:
            remaining = max(0.0, deadline - time.monotonic())
            if worker is not threading.current_thread():
                worker.join(remaining)
        return (all(not worker.is_alive() for worker in self._workers)
                and all(target.unfinished_tasks == 0 for target in
                        (self._ack_queue, self._peer_queue, self._message_queue)))

def _safe_rollback(conn):
    """Best-effort rollback that never masks the original storage failure."""
    if conn is not None:
        try:
            conn.rollback()
        except Exception:
            pass


def _safe_close(conn):
    """Best-effort close; a cleanup failure must not replace the operation result."""
    if conn is not None:
        try:
            conn.close()
        except Exception:
            pass




def _sqlite_table_columns(conn, table_name):
    """Return declared columns for a fixed internal table name."""
    return tuple(row[1] for row in conn.execute(
        "PRAGMA table_info(" + str(table_name) + ")"))


def _sqlite_primary_key(conn, table_name):
    """Return primary-key columns in their declared ordinal order."""
    rows = conn.execute(
        "PRAGMA table_info(" + str(table_name) + ")").fetchall()
    return tuple(row[1] for row in sorted(
        (row for row in rows if int(row[5]) > 0), key=lambda row: int(row[5])))


def _validate_peer_route_schema_layout(conn, identity_columns):
    """Fail closed unless versioned Peer×Path tables have exact keys, nullability and indexes."""
    expected_identity = set(identity_columns)
    expected_routes = {
        "receiver_scope", "peer_id", "path_fingerprint", "interface_name",
        "interface_index", "local_address", "prefix_length", "endpoint_ip",
        "endpoint_port", "status", "last_seen_at", "last_verified_at",
        "lease_expires_at", "route_version", "last_observation_sequence",
    }
    expected_challenges = {
        "receiver_scope", "nonce", "expected_peer_id", "expected_ip",
        "expected_port", "expected_path_fingerprint", "expected_interface_name",
        "expected_interface_index", "expected_local_address",
        "expected_prefix_length", "expires_at", "candidate_observation_sequence",
    }

    def validate_columns(table, expected, defaults):
        rows = conn.execute("PRAGMA table_info(" + table + ")").fetchall()
        if {row[1] for row in rows} != set(expected):
            raise LanP2PStorageError(table + " columns do not match its versioned schema")
        for row in rows:
            name, not_null, default_value = row[1], int(row[3]), row[4]
            if not not_null:
                raise LanP2PStorageError(table + "." + name + " must be NOT NULL")
            if name in defaults and default_value != defaults[name]:
                raise LanP2PStorageError(table + "." + name + " has an invalid default")
            if name not in defaults and default_value is not None:
                raise LanP2PStorageError(table + "." + name + " has an unexpected default")

    validate_columns("lan_peers", expected_identity, {
        "peer_type": "'unknown'", "service_id": "''", "protocol_version": "2",
        "capabilities": "''", "network_scope": "''", "first_seen_at": "0",
        "last_seen_at": "0",
    })
    if _sqlite_primary_key(conn, "lan_peers") != ("receiver_scope", "peer_id"):
        raise LanP2PStorageError("lan_peers primary key is not (receiver_scope, peer_id)")
    validate_columns("lan_peer_routes", expected_routes, {
        "status": "'suspect'", "last_seen_at": "0", "last_verified_at": "0",
        "lease_expires_at": "0", "route_version": "1",
        "last_observation_sequence": "0",
    })
    if _sqlite_primary_key(conn, "lan_peer_routes") != (
            "receiver_scope", "peer_id", "path_fingerprint"):
        raise LanP2PStorageError("lan_peer_routes primary key is not Peer×Path")
    validate_columns("lan_peer_challenges", expected_challenges, {
        "expected_peer_id": "''", "expected_ip": "''", "expected_port": "0",
        "candidate_observation_sequence": "0",
    })
    if _sqlite_primary_key(conn, "lan_peer_challenges") != ("receiver_scope", "nonce"):
        raise LanP2PStorageError("lan_peer_challenges primary key is invalid")

    route_sql_row = conn.execute(
        "SELECT sql FROM sqlite_master WHERE type='table' AND name='lan_peer_routes'"
    ).fetchone()
    route_sql = "".join(str(route_sql_row[0] or "").lower().split()) if route_sql_row else ""
    if ("check(statusin('suspect','active','retired'))" not in route_sql
            or "check(route_version>0)" not in route_sql):
        raise LanP2PStorageError("lan_peer_routes is missing status/version constraints")

    expected_indexes = {
        "idx_lan_peer_routes_active": (
            "receiver_scope", "status", "lease_expires_at", "last_verified_at"),
        "idx_lan_peer_routes_peer": (
            "receiver_scope", "peer_id", "status", "last_seen_at"),
    }
    index_rows = {
        row[1]: row for row in conn.execute("PRAGMA index_list(lan_peer_routes)")
    }
    for index_name, expected_columns in expected_indexes.items():
        index_row = index_rows.get(index_name)
        if index_row is None:
            raise LanP2PStorageError("missing Peer×Path index: " + index_name)
        if int(index_row[2]) != 0 or (len(index_row) > 4 and int(index_row[4]) != 0):
            raise LanP2PStorageError("Peer×Path index must be non-unique and non-partial: " + index_name)
        actual_columns = tuple(row[2] for row in conn.execute(
            "PRAGMA index_info(" + index_name + ")"))
        if actual_columns != expected_columns:
            raise LanP2PStorageError("invalid Peer×Path index: " + index_name)

    target_exists = conn.execute(
        "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_outbox_targets'"
    ).fetchone() is not None
    if target_exists:
        target_info = {
            row[1]: row for row in conn.execute("PRAGMA table_info(lan_outbox_targets)")
        }
        required_tokens = {
            "last_attempt_path_fingerprint": "''",
            "last_attempt_route_version": "0",
            "last_sent_path_fingerprint": "''",
            "last_sent_route_version": "0",
        }
        for column, default_value in required_tokens.items():
            row = target_info.get(column)
            if row is None or int(row[3]) != 1 or row[4] != default_value:
                raise LanP2PStorageError(
                    "lan_outbox_targets has invalid fixed-target Path token: " + column)


def _ensure_peer_route_schema(db_path):
    """Atomically migrate legacy Peer rows to identity-only + Peer×Path route storage."""
    if not db_path:
        raise LanP2PStorageError("LAN peer route schema requires a database path")
    key = os.path.abspath(os.fspath(db_path))
    with _PEER_ROUTE_SCHEMA_LOCK:
        if key in _PEER_ROUTE_SCHEMA_READY:
            return True
        conn = None
        try:
            conn = sqlite3.connect(db_path, timeout=10)
            conn.execute("PRAGMA busy_timeout=10000")
            conn.execute("BEGIN IMMEDIATE")
            conn.execute("""CREATE TABLE IF NOT EXISTS lan_p2p_schema_meta (
                schema_name TEXT PRIMARY KEY NOT NULL,
                schema_version INTEGER NOT NULL,
                updated_at REAL NOT NULL,
                boot_id TEXT NOT NULL DEFAULT ''
            )""")
            meta_columns = {
                row[1] for row in conn.execute("PRAGMA table_info(lan_p2p_schema_meta)")
            }
            if "boot_id" not in meta_columns:
                conn.execute("ALTER TABLE lan_p2p_schema_meta ADD COLUMN boot_id TEXT NOT NULL DEFAULT ''")
            version_row = conn.execute(
                "SELECT schema_version FROM lan_p2p_schema_meta WHERE schema_name='peer_path_routes'"
            ).fetchone()
            version = int(version_row[0]) if version_row else 0
            if version > _PEER_ROUTE_SCHEMA_VERSION:
                raise LanP2PStorageError("LAN Peer×Path schema is newer than this runtime")

            identity_columns = (
                "receiver_scope", "peer_id", "peer_type", "service_id",
                "protocol_version", "capabilities", "network_scope",
                "first_seen_at", "last_seen_at",
            )
            route_columns = {
                "endpoint_ip", "endpoint_port", "last_verified_at",
                "lease_expires_at", "status",
            }
            table_exists = conn.execute(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_peers'"
            ).fetchone() is not None

            if version == 0:
                if table_exists:
                    old_columns = {row[1] for row in conn.execute("PRAGMA table_info(lan_peers)")}
                    if not {"receiver_scope", "peer_id"}.issubset(old_columns):
                        raise LanP2PStorageError("legacy lan_peers table has no durable identity key")
                    if (route_columns.intersection(old_columns)
                            or set(identity_columns) != old_columns
                            or _sqlite_primary_key(conn, "lan_peers") != ("receiver_scope", "peer_id")):
                        conn.execute("DROP TABLE IF EXISTS lan_peers_identity_new")
                        conn.execute("""CREATE TABLE lan_peers_identity_new (
                            receiver_scope TEXT NOT NULL,
                            peer_id TEXT NOT NULL,
                            peer_type TEXT NOT NULL DEFAULT 'unknown',
                            service_id TEXT NOT NULL DEFAULT '',
                            protocol_version INTEGER NOT NULL DEFAULT 2,
                            capabilities TEXT NOT NULL DEFAULT '',
                            network_scope TEXT NOT NULL DEFAULT '',
                            first_seen_at REAL NOT NULL DEFAULT 0,
                            last_seen_at REAL NOT NULL DEFAULT 0,
                            PRIMARY KEY(receiver_scope, peer_id)
                        )""")
                        defaults = {
                            "peer_type": "'unknown'", "service_id": "''",
                            "protocol_version": "2", "capabilities": "''",
                            "network_scope": "''", "first_seen_at": "0",
                            "last_seen_at": "0",
                        }
                        expressions = [
                            name if name in old_columns else defaults[name]
                            for name in identity_columns
                        ]
                        conn.execute(
                            "INSERT OR IGNORE INTO lan_peers_identity_new (" +
                            ",".join(identity_columns) + ") SELECT " +
                            ",".join(expressions) + " FROM lan_peers")
                        conn.execute("DROP TABLE lan_peers")
                        conn.execute("ALTER TABLE lan_peers_identity_new RENAME TO lan_peers")
                else:
                    conn.execute("""CREATE TABLE lan_peers (
                        receiver_scope TEXT NOT NULL,
                        peer_id TEXT NOT NULL,
                        peer_type TEXT NOT NULL DEFAULT 'unknown',
                        service_id TEXT NOT NULL DEFAULT '',
                        protocol_version INTEGER NOT NULL DEFAULT 2,
                        capabilities TEXT NOT NULL DEFAULT '',
                        network_scope TEXT NOT NULL DEFAULT '',
                        first_seen_at REAL NOT NULL DEFAULT 0,
                        last_seen_at REAL NOT NULL DEFAULT 0,
                        PRIMARY KEY(receiver_scope, peer_id)
                    )""")

                conn.execute("""CREATE TABLE IF NOT EXISTS lan_peer_routes (
                    receiver_scope TEXT NOT NULL,
                    peer_id TEXT NOT NULL,
                    path_fingerprint TEXT NOT NULL,
                    interface_name TEXT NOT NULL,
                    interface_index INTEGER NOT NULL,
                    local_address TEXT NOT NULL,
                    prefix_length INTEGER NOT NULL,
                    endpoint_ip TEXT NOT NULL,
                    endpoint_port INTEGER NOT NULL,
                    status TEXT NOT NULL DEFAULT 'suspect'
                        CHECK(status IN ('suspect','active','retired')),
                    last_seen_at REAL NOT NULL DEFAULT 0,
                    last_verified_at REAL NOT NULL DEFAULT 0,
                    lease_expires_at REAL NOT NULL DEFAULT 0,
                    route_version INTEGER NOT NULL DEFAULT 1 CHECK(route_version > 0),
                    last_observation_sequence INTEGER NOT NULL DEFAULT 0 CHECK(last_observation_sequence >= 0),
                    PRIMARY KEY(receiver_scope, peer_id, path_fingerprint)
                )""")
                conn.execute("""CREATE INDEX IF NOT EXISTS idx_lan_peer_routes_active
                    ON lan_peer_routes(receiver_scope,status,lease_expires_at,last_verified_at)""")
                conn.execute("""CREATE INDEX IF NOT EXISTS idx_lan_peer_routes_peer
                    ON lan_peer_routes(receiver_scope,peer_id,status,last_seen_at)""")

                challenge_exists = conn.execute(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_peer_challenges'"
                ).fetchone() is not None
                if challenge_exists:
                    challenge_columns = {
                        row[1] for row in conn.execute("PRAGMA table_info(lan_peer_challenges)")
                    }
                    if (set(challenge_columns) != {
                            "receiver_scope", "nonce", "expected_peer_id", "expected_ip",
                            "expected_port", "expected_path_fingerprint", "expected_interface_name",
                            "expected_interface_index", "expected_local_address",
                            "expected_prefix_length", "expires_at"}
                            or _sqlite_primary_key(conn, "lan_peer_challenges")
                            != ("receiver_scope", "nonce")):
                        # Challenges are short-lived authorization tokens, not business data.
                        # Recreate malformed/legacy leases rather than risk reusing a weak token.
                        conn.execute("DROP TABLE lan_peer_challenges")
                conn.execute("""CREATE TABLE IF NOT EXISTS lan_peer_challenges (
                    receiver_scope TEXT NOT NULL,
                    nonce TEXT NOT NULL,
                    expected_peer_id TEXT NOT NULL DEFAULT '',
                    expected_ip TEXT NOT NULL DEFAULT '',
                    expected_port INTEGER NOT NULL DEFAULT 0,
                    expected_path_fingerprint TEXT NOT NULL,
                    expected_interface_name TEXT NOT NULL,
                    expected_interface_index INTEGER NOT NULL,
                    expected_local_address TEXT NOT NULL,
                    expected_prefix_length INTEGER NOT NULL,
                    expires_at REAL NOT NULL,
                    candidate_observation_sequence INTEGER NOT NULL DEFAULT 0 CHECK(candidate_observation_sequence >= 0),
                    PRIMARY KEY(receiver_scope, nonce)
                )""")
                target_exists = conn.execute(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_outbox_targets'"
                ).fetchone() is not None
                if target_exists:
                    target_columns = {
                        row[1] for row in conn.execute("PRAGMA table_info(lan_outbox_targets)")
                    }
                    for column, declaration in (
                        ("last_attempt_path_fingerprint", "TEXT NOT NULL DEFAULT ''"),
                        ("last_attempt_route_version", "INTEGER NOT NULL DEFAULT 0"),
                        ("last_sent_path_fingerprint", "TEXT NOT NULL DEFAULT ''"),
                        ("last_sent_route_version", "INTEGER NOT NULL DEFAULT 0"),
                    ):
                        if column not in target_columns:
                            conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN " +
                                         column + " " + declaration)
                conn.execute("""INSERT INTO lan_p2p_schema_meta
                    (schema_name,schema_version,updated_at) VALUES('peer_path_routes',?,?)
                    ON CONFLICT(schema_name) DO UPDATE SET
                        schema_version=excluded.schema_version,updated_at=excluded.updated_at""",
                    (_PEER_ROUTE_SCHEMA_VERSION, time.time()))
            else:
                peer_columns = {
                    row[1] for row in conn.execute("PRAGMA table_info(lan_peers)")
                }
                route_table_exists = conn.execute(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_peer_routes'"
                ).fetchone() is not None
                if (not set(identity_columns).issubset(peer_columns)
                        or route_columns.intersection(peer_columns)
                        or not route_table_exists):
                    raise LanP2PStorageError("Peer×Path schema version and table layout disagree")
                challenge_columns = {
                    row[1] for row in conn.execute("PRAGMA table_info(lan_peer_challenges)")
                }
                if "expected_path_fingerprint" not in challenge_columns:
                    raise LanP2PStorageError("Peer challenge schema lacks Path binding")
                target_exists = conn.execute(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_outbox_targets'"
                ).fetchone() is not None
                if target_exists:
                    target_columns = {
                        row[1] for row in conn.execute("PRAGMA table_info(lan_outbox_targets)")
                    }
                    for column, declaration in (
                        ("last_attempt_path_fingerprint", "TEXT NOT NULL DEFAULT ''"),
                        ("last_attempt_route_version", "INTEGER NOT NULL DEFAULT 0"),
                        ("last_sent_path_fingerprint", "TEXT NOT NULL DEFAULT ''"),
                        ("last_sent_route_version", "INTEGER NOT NULL DEFAULT 0"),
                    ):
                        if column not in target_columns:
                            conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN " +
                                         column + " " + declaration)
            # Schema v2 adds receive-order tokens without discarding existing route data.
            route_columns_now = {row[1] for row in conn.execute("PRAGMA table_info(lan_peer_routes)")}
            if "last_observation_sequence" not in route_columns_now:
                conn.execute("ALTER TABLE lan_peer_routes ADD COLUMN last_observation_sequence INTEGER NOT NULL DEFAULT 0")
            challenge_columns_now = {row[1] for row in conn.execute("PRAGMA table_info(lan_peer_challenges)")}
            if "candidate_observation_sequence" not in challenge_columns_now:
                conn.execute("ALTER TABLE lan_peer_challenges ADD COLUMN candidate_observation_sequence INTEGER NOT NULL DEFAULT 0")
            conn.execute("""INSERT INTO lan_p2p_schema_meta
                (schema_name,schema_version,updated_at) VALUES('peer_path_routes',?,?)
                ON CONFLICT(schema_name) DO UPDATE SET
                    schema_version=excluded.schema_version,updated_at=excluded.updated_at""",
                (_PEER_ROUTE_SCHEMA_VERSION, time.time()))
            # Indexes are part of the bounded query contract; restore absent indexes
            # before validating the complete versioned layout.
            conn.execute("""CREATE INDEX IF NOT EXISTS idx_lan_peer_routes_active
                ON lan_peer_routes(receiver_scope,status,lease_expires_at,last_verified_at)""")
            conn.execute("""CREATE INDEX IF NOT EXISTS idx_lan_peer_routes_peer
                ON lan_peer_routes(receiver_scope,peer_id,status,last_seen_at)""")
            _validate_peer_route_schema_layout(conn, identity_columns)
            # Monotonic receive tokens survive process restarts within one OS boot.
            # Only an actual boot-identity change invalidates old watermarks/challenges.
            current_boot_id = _read_system_boot_id()
            stored_boot_row = conn.execute(
                "SELECT boot_id FROM lan_p2p_schema_meta WHERE schema_name='peer_path_routes'"
            ).fetchone()
            stored_boot_id = str(stored_boot_row[0] or "") if stored_boot_row else ""
            if current_boot_id and current_boot_id != stored_boot_id:
                conn.execute("UPDATE lan_peer_routes SET last_observation_sequence=0")
                conn.execute("DELETE FROM lan_peer_challenges")
                conn.execute(
                    "UPDATE lan_p2p_schema_meta SET boot_id=?,updated_at=? "
                    "WHERE schema_name='peer_path_routes'",
                    (current_boot_id, time.time()))
            conn.commit()
            _PEER_ROUTE_SCHEMA_READY.add(key)
            return True
        except Exception as exc:
            if conn is not None:
                _safe_rollback(conn)
            if isinstance(exc, LanP2PStorageError):
                raise
            raise LanP2PStorageError("failed to migrate LAN Peer×Path schema") from exc
        finally:
            _safe_close(conn)


def _route_path_fields(ingress_path):
    """Validate immutable OS-derived Path metadata before it can enter route authority."""
    if ingress_path is None:
        return None
    try:
        fingerprint = str(ingress_path.path_fingerprint)
        interface_name = str(ingress_path.interface_name)
        interface_index = int(ingress_path.interface_index)
        local_address_value = getattr(ingress_path, "local_address", None)
        if local_address_value is None:
            # Interface snapshots expose address; receive receipts expose local_address.
            local_address_value = getattr(ingress_path, "address")
        local_address = str(ipaddress.IPv4Address(local_address_value))
        prefix_length = int(ingress_path.prefix_length)
        if (len(fingerprint) != 64 or any(ch not in "0123456789abcdef" for ch in fingerprint)
                or not interface_name or interface_index <= 0
                or not 1 <= prefix_length <= 32):
            return None
        return {
            "path_fingerprint": fingerprint,
            "interface_name": interface_name,
            "interface_index": interface_index,
            "local_address": local_address,
            "prefix_length": prefix_length,
        }
    except (AttributeError, TypeError, ValueError):
        return None


def record_peer(db_path, receiver_scope, peer_id, peer_type, service_id,
                endpoint_ip, endpoint_port, status="suspect", ingress_path=None,
                observation_sequence=None):
    """Persist Peer identity and a suspect observation on one exact local Path.

    This function never activates or renews a route. Only a matching nonce challenge
    response received on the same Path can grant active/verified route authority.
    """
    if not peer_id or not receiver_scope:
        return False
    try:
        observation_sequence = int(observation_sequence or time.monotonic_ns())
    except (TypeError, ValueError, OverflowError):
        return False
    if observation_sequence < 0:
        return False
    try:
        _ensure_peer_route_schema(db_path)
        now = time.time()
        conn = sqlite3.connect(db_path, timeout=10)
        try:
            conn.execute("PRAGMA busy_timeout=10000")
            conn.execute("BEGIN IMMEDIATE")
            path = _route_path_fields(ingress_path)
            try:
                endpoint_ip = str(ipaddress.IPv4Address(endpoint_ip))
                endpoint_port = int(endpoint_port)
            except (TypeError, ValueError):
                path = None
            if path is not None and endpoint_port in (8887, 8888, 8889, 8890):
                row = conn.execute("""SELECT endpoint_ip,endpoint_port,status,
                        interface_name,interface_index,local_address,prefix_length,route_version,
                        last_observation_sequence
                    FROM lan_peer_routes
                    WHERE receiver_scope=? AND peer_id=? AND path_fingerprint=?""",
                    (receiver_scope, str(peer_id), path["path_fingerprint"])).fetchone()
                if row is None:
                    conn.execute("""INSERT INTO lan_peer_routes
                        (receiver_scope,peer_id,path_fingerprint,interface_name,interface_index,
                         local_address,prefix_length,endpoint_ip,endpoint_port,status,
                         last_seen_at,last_verified_at,lease_expires_at,route_version,
                         last_observation_sequence)
                        VALUES(?,?,?,?,?,?,?,?,?,'suspect',?,0,0,1,?)""",
                        (receiver_scope, str(peer_id), path["path_fingerprint"],
                         path["interface_name"], path["interface_index"], path["local_address"],
                         path["prefix_length"], endpoint_ip, endpoint_port, now,
                         observation_sequence))
                else:
                    # Dispatcher lanes can finish out of receive order. Reject stale
                    # observations before they mutate endpoint or trust state.
                    if observation_sequence <= int(row[8]):
                        conn.commit()
                        return False
                    binding_changed = (
                        str(row[0]) != endpoint_ip or int(row[1]) != endpoint_port
                        or str(row[3]) != path["interface_name"]
                        or int(row[4]) != path["interface_index"]
                        or str(row[5]) != path["local_address"]
                        or int(row[6]) != path["prefix_length"]
                        or str(row[2]) == "retired"
                    )
                    if binding_changed:
                        conn.execute("""UPDATE lan_peer_routes SET
                            interface_name=?,interface_index=?,local_address=?,prefix_length=?,
                            endpoint_ip=?,endpoint_port=?,status='suspect',
                            last_seen_at=?,last_verified_at=0,lease_expires_at=0,
                            route_version=route_version+1,last_observation_sequence=?
                            WHERE receiver_scope=? AND peer_id=? AND path_fingerprint=?""",
                            (path["interface_name"], path["interface_index"], path["local_address"],
                             path["prefix_length"], endpoint_ip, endpoint_port, now,
                             observation_sequence, receiver_scope, str(peer_id), path["path_fingerprint"]))
                    else:
                        # Same-endpoint HELLO/message observations refresh only last_seen.
                        # They cannot extend a lease or turn suspect into active.
                        conn.execute("""UPDATE lan_peer_routes SET last_seen_at=?,
                                last_observation_sequence=?
                            WHERE receiver_scope=? AND peer_id=? AND path_fingerprint=?""",
                            (now, observation_sequence, receiver_scope, str(peer_id), path["path_fingerprint"]))
            conn.execute("""INSERT INTO lan_peers
                (receiver_scope,peer_id,peer_type,service_id,protocol_version,
                 first_seen_at,last_seen_at)
                VALUES(?,?,?,?,2,?,?)
                ON CONFLICT(receiver_scope,peer_id) DO UPDATE SET
                    peer_type=excluded.peer_type,
                    service_id=excluded.service_id,
                    last_seen_at=excluded.last_seen_at""",
                (receiver_scope, str(peer_id), peer_type or "unknown",
                 service_id or "", now, now))
            conn.commit()
            return True
        finally:
            _safe_close(conn)
    except LanP2PStorageError:
        raise
    except Exception as exc:
        raise LanP2PStorageError("failed to record LAN peer observation") from exc


def load_stable_peer_id(db_path, service_name):
    """Return a durable logical service identity; never a process-session UUID."""
    conn = sqlite3.connect(db_path, timeout=10)
    try:
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("""CREATE TABLE IF NOT EXISTS lan_service_identity (
            service_name TEXT PRIMARY KEY,
            peer_id TEXT NOT NULL UNIQUE,
            created_at REAL NOT NULL
        )""")
        conn.execute("BEGIN IMMEDIATE")
        row = conn.execute(
            "SELECT peer_id FROM lan_service_identity WHERE service_name=?",
            (service_name,)
        ).fetchone()
        if row and row[0]:
            peer_id = str(row[0])
        else:
            import uuid
            peer_id = service_name + "-" + uuid.uuid4().hex
            conn.execute(
                "INSERT INTO lan_service_identity(service_name,peer_id,created_at) VALUES(?,?,?)",
                (service_name, peer_id, time.time())
            )
        conn.commit()
        return peer_id
    except Exception:
        _safe_rollback(conn)
        raise
    finally:
        _safe_close(conn)


def _canonical_envelope_bytes(fields):
    import json
    return json.dumps(fields, sort_keys=True, separators=(",", ":"),
                      ensure_ascii=False).encode("utf-8")


def _envelope_key(secret):
    import hashlib
    if not isinstance(secret, str) or not secret:
        raise ValueError("shared secret is required")
    return hashlib.sha256(b"lan-p2p-v2\x00" + secret.encode("utf-8")).digest()


def max_peer_id_budget_probe():
    """Return a valid maximum-length ID with worst-case JSON quote escaping."""
    return '"' * MAX_PEER_ID_BYTES


def is_valid_peer_id(peer_id):
    """Shared identity predicate for packet codecs and durable recipient snapshots."""
    if not isinstance(peer_id, str) or not peer_id:
        return False
    try:
        if len(peer_id.encode("utf-8")) > MAX_PEER_ID_BYTES:
            return False
    except UnicodeError:
        return False
    return not any(ord(char) < 32 or 127 <= ord(char) <= 159 for char in peer_id)


def _validate_peer_id_fields(packet):
    for field in ("sender_peer_id", "target_peer_id"):
        if field not in packet and field == "target_peer_id":
            continue
        if not is_valid_peer_id(packet.get(field)):
            raise ValueError("invalid " + field)


def is_valid_message_id(message_id):
    """Message IDs are opaque UTF-8 identifiers, but must not carry log/control characters."""
    if not isinstance(message_id, str) or not message_id:
        return False
    try:
        message_id.encode("utf-8", errors="strict")
    except UnicodeError:
        return False
    return not any(ord(char) < 32 or 127 <= ord(char) <= 159 for char in message_id)


def _require_packet_string(packet, field, allow_empty=False):
    value = packet.get(field)
    if not isinstance(value, str) or (not allow_empty and not value):
        raise ValueError("invalid or missing " + field)
    if field == "message_id" and not is_valid_message_id(value):
        raise ValueError("invalid message_id")


def _require_packet_integer(packet, field, minimum=0, maximum=(1 << 63) - 1):
    value = packet.get(field)
    if type(value) is not int or value < minimum or value > maximum:
        raise ValueError("invalid " + field)


def _validate_packet_schema(packet):
    """Enforce the v2 message-type contract before authentication on both peers."""
    for field in ("sender_peer_type", "service_id", "network_scope", "display_name"):
        if field in packet and not isinstance(packet[field], str):
            raise ValueError("invalid " + field)

    packet_type = packet.get("type")
    if packet_type == "peer.hello":
        _require_packet_string(packet, "nonce")
        if "challenge_only" in packet and type(packet["challenge_only"]) is not bool:
            raise ValueError("invalid challenge_only")
        if "listen_port" in packet:
            _require_packet_integer(packet, "listen_port", 1, 65535)
        if "capabilities" in packet:
            capabilities = packet["capabilities"]
            if not isinstance(capabilities, list) or any(not isinstance(x, str) for x in capabilities):
                raise ValueError("invalid capabilities")
    elif packet_type == "peer.ack":
        _require_packet_string(packet, "reply_nonce")
        if "listen_port" in packet:
            _require_packet_integer(packet, "listen_port", 1, 65535)
    elif packet_type == "chat.message":
        _require_packet_string(packet, "message_id")
        _require_packet_string(packet, "target_peer_id")
        _require_packet_string(packet, "body", allow_empty=True)
        if "created_at_ms" in packet:
            _require_packet_integer(packet, "created_at_ms")
    elif packet_type == "chat.ack":
        _require_packet_string(packet, "message_id")
        _require_packet_string(packet, "target_peer_id")
        if packet.get("status") != "stored":
            raise ValueError("invalid chat ACK status")
    elif packet_type == "chat.fragment":
        _require_packet_string(packet, "message_id")
        _require_packet_string(packet, "target_peer_id")
        _require_packet_string(packet, "fragment_data")
        _require_packet_string(packet, "sha256")
        if len(packet["message_id"].encode("utf-8")) > 128:
            raise ValueError("message_id exceeds limit")
        _require_packet_integer(packet, "fragment_index", 0, 1023)
        _require_packet_integer(packet, "fragment_count", 1, 1024)
        _require_packet_integer(packet, "total_bytes", 1, 262144)
        if packet["fragment_index"] >= packet["fragment_count"]:
            raise ValueError("fragment index exceeds count")
        if len(packet["sha256"]) != 64 or any(c not in "0123456789abcdef" for c in packet["sha256"]):
            raise ValueError("invalid fragment digest")
        if len(packet["fragment_data"]) > 400:
            raise ValueError("fragment data exceeds limit")
        if "created_at_ms" in packet:
            _require_packet_integer(packet, "created_at_ms")
    elif packet_type == "chat.fragment.ack":
        _require_packet_string(packet, "message_id")
        _require_packet_string(packet, "target_peer_id")
        _require_packet_integer(packet, "fragment_index", 0, 1023)
        if packet.get("status") != "received":
            raise ValueError("invalid fragment ACK status")
    else:
        raise ValueError("unsupported LAN P2P packet type")


def _validate_unicode_scalars(value):
    """Reject strings that cannot be encoded as strict UTF-8 on every platform."""
    if isinstance(value, str):
        try:
            value.encode("utf-8", errors="strict")
        except UnicodeEncodeError as exc:
            raise ValueError("JSON string contains an unpaired surrogate") from exc
        return
    if isinstance(value, dict):
        for key, item in value.items():
            if not isinstance(key, str):
                raise ValueError("JSON object keys must be strings")
            _validate_unicode_scalars(key)
            _validate_unicode_scalars(item)
        return
    if isinstance(value, list):
        for item in value:
            _validate_unicode_scalars(item)


def _validate_canonical_numbers(value):
    """Reject JSON numbers whose textual form can diverge across Python/Android."""
    if isinstance(value, bool) or value is None or isinstance(value, str):
        return
    if isinstance(value, int):
        if value < -(1 << 63) or value > (1 << 63) - 1:
            raise ValueError("JSON integer is outside signed 64-bit range")
        return
    if isinstance(value, float):
        raise ValueError("non-integer JSON numbers are unsupported")
    if isinstance(value, dict):
        for item in value.values():
            _validate_canonical_numbers(item)
        return
    if isinstance(value, list):
        for item in value:
            _validate_canonical_numbers(item)


def encode_packet(fields, secret, max_bytes=1200):
    """Encode and authenticate a bounded v2 JSON datagram."""
    import hashlib
    import hmac
    if not isinstance(fields, dict):
        raise ValueError("packet fields must be a dict")
    packet = dict(fields)
    packet.pop("auth", None)
    _validate_unicode_scalars(packet)
    _validate_canonical_numbers(packet)
    packet["v"] = 2
    packet_type = packet.get("type")
    if packet_type not in ("peer.hello", "peer.ack", "chat.message", "chat.ack", "chat.fragment", "chat.fragment.ack"):
        raise ValueError("unsupported LAN P2P packet type")
    _validate_peer_id_fields(packet)
    _validate_packet_schema(packet)
    unsigned = _canonical_envelope_bytes(packet)
    packet["auth"] = hmac.new(_envelope_key(secret), unsigned, hashlib.sha256).hexdigest()
    raw = _canonical_envelope_bytes(packet)
    if len(raw) > int(max_bytes):
        raise ValueError("LAN P2P datagram exceeds size limit")
    return raw




def _validate_json_depth(value, max_depth=16):
    """Bound nested JSON containers before recursive canonical/schema validation."""
    pending = [(value, 1)]
    while pending:
        current, depth = pending.pop()
        if isinstance(current, dict):
            if depth > max_depth:
                raise ValueError("JSON nesting depth exceeds limit")
            pending.extend((child, depth + 1) for child in current.values()
                           if isinstance(child, (dict, list)))
        elif isinstance(current, list):
            if depth > max_depth:
                raise ValueError("JSON nesting depth exceeds limit")
            pending.extend((child, depth + 1) for child in current
                           if isinstance(child, (dict, list)))

def decode_packet(data, secret, max_bytes=1200):
    """Decode and authenticate a v2 datagram; raises ValueError on any invalid packet."""
    import hashlib
    import hmac
    import json
    if not isinstance(data, (bytes, bytearray)):
        raise ValueError("packet must be bytes")
    if len(data) == 0 or len(data) > int(max_bytes):
        raise ValueError("invalid LAN P2P datagram size")
    def _unique_object(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("duplicate JSON object key")
            result[key] = value
        return result

    def _reject_json_constant(value):
        raise ValueError("non-standard JSON constant")

    try:
        packet = json.loads(
            bytes(data).decode("utf-8", errors="strict"),
            object_pairs_hook=_unique_object,
            parse_constant=_reject_json_constant,
        )
    except Exception as exc:
        raise ValueError("invalid LAN P2P JSON") from exc
    if not isinstance(packet, dict):
        raise ValueError("invalid LAN P2P envelope")
    _validate_json_depth(packet)
    _validate_unicode_scalars(packet)
    _validate_canonical_numbers(packet)
    if type(packet.get("v")) is not int or packet.get("v") != 2:
        raise ValueError("unsupported LAN P2P protocol version")
    if packet.get("type") not in ("peer.hello", "peer.ack", "chat.message", "chat.ack", "chat.fragment", "chat.fragment.ack"):
        raise ValueError("unsupported LAN P2P packet type")
    _validate_peer_id_fields(packet)
    _validate_packet_schema(packet)
    supplied = packet.get("auth")
    if not isinstance(supplied, str):
        raise ValueError("missing packet authentication")
    unsigned = dict(packet)
    unsigned.pop("auth", None)
    expected = hmac.new(_envelope_key(secret), _canonical_envelope_bytes(unsigned),
                        hashlib.sha256).hexdigest()
    if not hmac.compare_digest(supplied, expected):
        raise ValueError("invalid packet authentication")
    return packet


## SV 2026-12-24: diagnostic-only fragment rejection classification; storage remains authoritative.
def chat_fragment_rejection_reason(packet):
    """Return a safe, stable reason code for a structurally invalid chat fragment.

    This is diagnostic-only: storage admission, cache limits and transaction semantics
    remain owned by store_incoming_chat_fragment().
    """
    import base64
    if not isinstance(packet, dict) or packet.get("type") != "chat.fragment":
        return "invalid_metadata"
    message_id = packet.get("message_id")
    target_peer_id = packet.get("target_peer_id")
    count = packet.get("fragment_count")
    total = packet.get("total_bytes")
    index = packet.get("fragment_index")
    digest = packet.get("sha256")
    created = packet.get("created_at_ms", 0)
    encoded = packet.get("fragment_data")
    try:
        valid_message_id = (is_valid_message_id(message_id)
                            and len(message_id.encode("utf-8", errors="strict")) <= 128)
    except UnicodeError:
        valid_message_id = False
    if (not valid_message_id or not isinstance(target_peer_id, str) or not target_peer_id
            or type(count) is not int or not 1 <= count <= MAX_CHAT_MESSAGE_FRAGMENTS
            or type(total) is not int or not 1 <= total <= MAX_CHAT_MESSAGE_BYTES
            or type(index) is not int or not 0 <= index < count
            or count != (total + CHAT_FRAGMENT_RAW_BYTES - 1) // CHAT_FRAGMENT_RAW_BYTES
            or type(created) is not int or created < 0
            or not isinstance(digest, str) or len(digest) != 64
            or any(ch not in "0123456789abcdef" for ch in digest)
            or not isinstance(encoded, str) or not encoded or len(encoded) > 400):
        return "invalid_metadata"
    try:
        raw = base64.b64decode(encoded.encode("ascii"), validate=True)
        if base64.b64encode(raw).decode("ascii") != encoded:
            return "invalid_fragment_encoding"
    except Exception:
        return "invalid_fragment_encoding"
    expected = (CHAT_FRAGMENT_RAW_BYTES if index < count - 1
                else total - CHAT_FRAGMENT_RAW_BYTES * (count - 1))
    if len(raw) != expected:
        return "invalid_fragment_length"
    return None


def validate_incoming_message_claim(conn, insert_rowcount, receiver_scope,
                                    sender_peer_id, message_id, body):
    """Return True for a new row, False for an identical duplicate, None for payload conflict."""
    if conn is None or not receiver_scope or not sender_peer_id or not message_id:
        return None
    if int(insert_rowcount or 0) == 1:
        return True
    row = conn.execute("""SELECT content FROM received_chat_messages
        WHERE receiver_scope=? AND sender=? AND message_key=?""",
        (str(receiver_scope), str(sender_peer_id), str(message_id))).fetchone()
    if row is None or str(row[0]) != str(body):
        return None
    return False


def persist_outgoing_message(db_path, sender_scope, sender_peer_id, message_id,
                             body, target_peer_ids, created_at_ms=None, display_name=""):
    """Atomically persist a Python-originated chat message and its fixed recipient snapshot."""
    if not sender_scope or not is_valid_peer_id(sender_peer_id) or not message_id or body is None:
        return False
    persisted_at_ms = int(time.time() * 1000)
    now_ms = int(created_at_ms if created_at_ms is not None else persisted_at_ms)
    targets = sorted(set(str(peer) for peer in (target_peer_ids or []) if peer))
    if any(not is_valid_peer_id(peer) for peer in targets):
        return False
    conn = sqlite3.connect(db_path, timeout=10)
    try:
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("""CREATE TABLE IF NOT EXISTS lan_outbox (
            message_id TEXT PRIMARY KEY NOT NULL,
            sender_scope TEXT NOT NULL,
            sender_peer_id TEXT NOT NULL,
            message_type TEXT NOT NULL DEFAULT 'chat',
            body TEXT NOT NULL,
            created_at_ms INTEGER NOT NULL,
            protocol_version INTEGER NOT NULL DEFAULT 2,
            state TEXT NOT NULL DEFAULT 'discovery_pending',
            delivery_deadline_ms INTEGER NOT NULL DEFAULT 0,
            display_name TEXT NOT NULL DEFAULT ''
        )""")
        outbox_columns = {row[1] for row in conn.execute("PRAGMA table_info(lan_outbox)")}
        if "display_name" not in outbox_columns:
            conn.execute("ALTER TABLE lan_outbox ADD COLUMN display_name TEXT NOT NULL DEFAULT ''")
        conn.execute("""CREATE TABLE IF NOT EXISTS lan_outbox_targets (
            message_id TEXT NOT NULL,
            peer_id TEXT NOT NULL,
            status TEXT NOT NULL DEFAULT 'pending',
            attempt_count INTEGER NOT NULL DEFAULT 0,
            last_attempt_at INTEGER NOT NULL DEFAULT 0,
            last_ack_at INTEGER NOT NULL DEFAULT 0,
            last_endpoint TEXT NOT NULL DEFAULT '',
            last_attempt_endpoint TEXT NOT NULL DEFAULT '',
            last_sent_endpoint TEXT NOT NULL DEFAULT '',
            last_error TEXT NOT NULL DEFAULT '',
            last_recovery_at_ms INTEGER NOT NULL DEFAULT 0,
            fragment_count INTEGER NOT NULL DEFAULT 0,
            fragment_ack_bitmap TEXT NOT NULL DEFAULT '',
            last_attempt_path_fingerprint TEXT NOT NULL DEFAULT '',
            last_attempt_route_version INTEGER NOT NULL DEFAULT 0,
            last_sent_path_fingerprint TEXT NOT NULL DEFAULT '',
            last_sent_route_version INTEGER NOT NULL DEFAULT 0,
            last_ack_endpoint TEXT NOT NULL DEFAULT '',
            last_ack_path_fingerprint TEXT NOT NULL DEFAULT '',
            PRIMARY KEY(message_id, peer_id)
        )""")
        target_columns = {row[1] for row in conn.execute("PRAGMA table_info(lan_outbox_targets)")}
        if "last_recovery_at_ms" not in target_columns:
            conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN last_recovery_at_ms INTEGER NOT NULL DEFAULT 0")
        for column in ("last_attempt_endpoint", "last_sent_endpoint"):
            if column not in target_columns:
                conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN " + column + " TEXT NOT NULL DEFAULT ''")
        if "fragment_count" not in target_columns:
            conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN fragment_count INTEGER NOT NULL DEFAULT 0")
        if "fragment_ack_bitmap" not in target_columns:
            conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN fragment_ack_bitmap TEXT NOT NULL DEFAULT ''")
        if "last_ack_endpoint" not in target_columns:
            conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN last_ack_endpoint TEXT NOT NULL DEFAULT ''")
        if "last_ack_path_fingerprint" not in target_columns:
            conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN last_ack_path_fingerprint TEXT NOT NULL DEFAULT ''")
        conn.execute("BEGIN IMMEDIATE")
        existing = conn.execute(
            "SELECT sender_scope,sender_peer_id,body FROM lan_outbox WHERE message_id=?",
            (message_id,)
        ).fetchone()
        if existing is not None:
            # A retry may resume the original outbox row, but it must never mutate
            # the original payload or enlarge the frozen recipient snapshot.
            same_message = (existing[0] == sender_scope
                            and existing[1] == sender_peer_id
                            and existing[2] == str(body))
            if not same_message:
                _safe_rollback(conn)
                return False
            conn.commit()
            return True

        # Empty-recipient discovery starts only when a real UDP dispatch begins.
        # A queued message with no ready socket must not burn its discovery window.
        discovery_deadline_ms = 0
        conn.execute("""INSERT INTO lan_outbox
            (message_id,sender_scope,sender_peer_id,message_type,body,created_at_ms,
             protocol_version,state,delivery_deadline_ms,display_name)
            VALUES(?,?,?,'chat',?,?,2,?,?,?)""",
            (message_id, sender_scope, sender_peer_id, str(body), now_ms,
             "pending" if targets else "discovery_pending", discovery_deadline_ms,
             str(display_name or "")))
        for peer_id in targets:
            conn.execute("""INSERT INTO lan_outbox_targets
                (message_id,peer_id,status) VALUES(?,?,'pending')""", (message_id, peer_id))
        conn.commit()
        return True
    except Exception:
        _safe_rollback(conn)
        return False
    finally:
        _safe_close(conn)


def _initialize_outbox_retry_schema(db_path):
    """Create/migrate the durable per-target retry ledger before recovery workers start."""
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("""CREATE TABLE IF NOT EXISTS lan_outbox (
            message_id TEXT PRIMARY KEY NOT NULL, sender_scope TEXT NOT NULL,
            sender_peer_id TEXT NOT NULL, message_type TEXT NOT NULL DEFAULT 'chat',
            body TEXT NOT NULL, created_at_ms INTEGER NOT NULL,
            protocol_version INTEGER NOT NULL DEFAULT 2,
            state TEXT NOT NULL DEFAULT 'discovery_pending',
            delivery_deadline_ms INTEGER NOT NULL DEFAULT 0,
            display_name TEXT NOT NULL DEFAULT '')""")
        outbox_columns = {row[1] for row in conn.execute("PRAGMA table_info(lan_outbox)")}
        if "display_name" not in outbox_columns:
            conn.execute("ALTER TABLE lan_outbox ADD COLUMN display_name TEXT NOT NULL DEFAULT ''")
        conn.execute("""CREATE TABLE IF NOT EXISTS lan_outbox_targets (
            message_id TEXT NOT NULL, peer_id TEXT NOT NULL,
            status TEXT NOT NULL DEFAULT 'pending',
            attempt_count INTEGER NOT NULL DEFAULT 0,
            last_attempt_at INTEGER NOT NULL DEFAULT 0,
            last_ack_at INTEGER NOT NULL DEFAULT 0,
            last_endpoint TEXT NOT NULL DEFAULT '',
            last_attempt_endpoint TEXT NOT NULL DEFAULT '',
            last_sent_endpoint TEXT NOT NULL DEFAULT '',
            last_error TEXT NOT NULL DEFAULT '',
            last_recovery_at_ms INTEGER NOT NULL DEFAULT 0,
            fragment_count INTEGER NOT NULL DEFAULT 0,
            fragment_ack_bitmap TEXT NOT NULL DEFAULT '',
            last_attempt_path_fingerprint TEXT NOT NULL DEFAULT '',
            last_attempt_route_version INTEGER NOT NULL DEFAULT 0,
            last_sent_path_fingerprint TEXT NOT NULL DEFAULT '',
            last_sent_route_version INTEGER NOT NULL DEFAULT 0,
            last_ack_endpoint TEXT NOT NULL DEFAULT '',
            last_ack_path_fingerprint TEXT NOT NULL DEFAULT '',
            PRIMARY KEY(message_id, peer_id))""")
        columns = {row[1] for row in conn.execute("PRAGMA table_info(lan_outbox_targets)")}
        migrations = {
            "status": "TEXT NOT NULL DEFAULT 'pending'",
            "attempt_count": "INTEGER NOT NULL DEFAULT 0",
            "last_attempt_at": "INTEGER NOT NULL DEFAULT 0",
            "last_ack_at": "INTEGER NOT NULL DEFAULT 0",
            "last_endpoint": "TEXT NOT NULL DEFAULT ''",
            "last_attempt_endpoint": "TEXT NOT NULL DEFAULT ''",
            "last_sent_endpoint": "TEXT NOT NULL DEFAULT ''",
            "last_error": "TEXT NOT NULL DEFAULT ''",
            "last_recovery_at_ms": "INTEGER NOT NULL DEFAULT 0",
            "fragment_count": "INTEGER NOT NULL DEFAULT 0",
            "fragment_ack_bitmap": "TEXT NOT NULL DEFAULT ''",
            "last_attempt_path_fingerprint": "TEXT NOT NULL DEFAULT ''",
            "last_attempt_route_version": "INTEGER NOT NULL DEFAULT 0",
            "last_sent_path_fingerprint": "TEXT NOT NULL DEFAULT ''",
            "last_sent_route_version": "INTEGER NOT NULL DEFAULT 0",
            "last_ack_endpoint": "TEXT NOT NULL DEFAULT ''",
            "last_ack_path_fingerprint": "TEXT NOT NULL DEFAULT ''",
        }
        for column, declaration in migrations.items():
            if column not in columns:
                conn.execute("ALTER TABLE lan_outbox_targets ADD COLUMN " + column + " " + declaration)
        # The deadline-driven retry worker scans by recipient and due time; keep it indexed.
        conn.execute("CREATE INDEX IF NOT EXISTS idx_lan_outbox_targets_retry "
                     "ON lan_outbox_targets(peer_id,status,attempt_count,last_attempt_at)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_lan_outbox_sender_state "
                     "ON lan_outbox(sender_scope,state)")
        conn.commit()
        _ensure_peer_route_schema(db_path)
        return True
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to initialize LAN outbox retry schema") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def ensure_outbox_retry_schema(db_path):
    """Initialize retry schema once per database file identity."""
    try:
        raw_path = os.fspath(db_path)
    except TypeError:
        raw_path = str(db_path)
    if not isinstance(raw_path, str):
        raw_path = os.fsdecode(raw_path)
    if raw_path == ":memory:" or raw_path.startswith("file:"):
        return _initialize_outbox_retry_schema(db_path)
    route_schema_key = os.path.abspath(raw_path)
    canonical_path = os.path.realpath(route_schema_key)
    with _OUTBOX_SCHEMA_INIT_LOCK:
        try:
            stat = os.stat(canonical_path)
            identity = (stat.st_dev, stat.st_ino)
        except OSError:
            identity = None
        previous_identity = _OUTBOX_SCHEMA_READY.get(route_schema_key)
        if identity is not None and previous_identity == identity:
            return True
        if previous_identity is not None and previous_identity != identity:
            with _PEER_ROUTE_SCHEMA_LOCK:
                _PEER_ROUTE_SCHEMA_READY.discard(route_schema_key)
        result = _initialize_outbox_retry_schema(db_path)
        try:
            stat = os.stat(canonical_path)
            _OUTBOX_SCHEMA_READY[route_schema_key] = (stat.st_dev, stat.st_ino)
        except OSError:
            _OUTBOX_SCHEMA_READY.pop(route_schema_key, None)
        return result


def prepare_outgoing_peer_recovery(db_path, sender_scope, peer_id, now_ms=None):
    """Throttle verified-route recovery and reopen exhausted targets after cooldown."""
    if not sender_scope or not peer_id:
        return 0
    conn = None
    now = int(now_ms if now_ms is not None else time.time() * 1000)
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("BEGIN IMMEDIATE")
        cur = conn.execute("""UPDATE lan_outbox_targets
            SET attempt_count=CASE WHEN attempt_count>=? THEN 0 ELSE attempt_count END,
                last_attempt_at=CASE WHEN attempt_count>=? THEN 0 ELSE last_attempt_at END,
                last_error=CASE WHEN attempt_count>=? THEN '' ELSE last_error END,
                last_recovery_at_ms=?
            WHERE peer_id=? AND status!='acked' AND attempt_count>=? AND last_recovery_at_ms<=?
              AND EXISTS (SELECT 1 FROM lan_outbox o
                          WHERE o.message_id=lan_outbox_targets.message_id
                            AND o.sender_scope=?
                            AND o.state NOT IN ('delivered','expired','waiting_peers'))""",
            (MAX_OUTBOX_TARGET_ATTEMPTS, MAX_OUTBOX_TARGET_ATTEMPTS,
             MAX_OUTBOX_TARGET_ATTEMPTS, now, str(peer_id), MAX_OUTBOX_TARGET_ATTEMPTS,
             now - OUTBOX_RETRY_RECOVERY_COOLDOWN_MS, str(sender_scope)))
        conn.commit()
        return int(cur.rowcount or 0)
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to prepare LAN peer recovery retry epoch") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def next_peer_recovery_eligible_at_ms(db_path, sender_scope, peer_id, now_ms=None):
    """Return the persisted cooldown deadline for one exhausted peer, or None."""
    if not sender_scope or not peer_id:
        return None
    conn = None
    now = int(now_ms if now_ms is not None else time.time() * 1000)
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        row = conn.execute("""SELECT MIN(t.last_recovery_at_ms + ?)
            FROM lan_outbox_targets t JOIN lan_outbox o ON o.message_id=t.message_id
            WHERE o.sender_scope=? AND t.peer_id=? AND t.status!='acked'
              AND t.attempt_count>=? AND t.last_recovery_at_ms>?
              AND o.state NOT IN ('delivered','expired','waiting_peers')""",
            (OUTBOX_RETRY_RECOVERY_COOLDOWN_MS, str(sender_scope), str(peer_id),
             MAX_OUTBOX_TARGET_ATTEMPTS, now - OUTBOX_RETRY_RECOVERY_COOLDOWN_MS)).fetchone()
        return int(row[0]) if row and row[0] is not None else None
    except Exception as exc:
        raise LanP2PStorageError("failed to read peer LAN recovery cooldown deadline") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def list_due_outgoing_peers(db_path, sender_scope, limit=500, now_ms=None):
    """Find due recipients only when an active, verified, unexpired Peer×Path route exists."""
    conn = None
    now = int(now_ms if now_ms is not None else time.time() * 1000)
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        rows = conn.execute("""SELECT DISTINCT t.peer_id
            FROM lan_outbox o
            JOIN lan_outbox_targets t ON t.message_id=o.message_id
            JOIN lan_peer_routes r ON r.receiver_scope=? AND r.peer_id=t.peer_id
            WHERE o.sender_scope=? AND o.state NOT IN ('delivered','expired','waiting_peers')
              AND t.status!='acked' AND t.attempt_count<?
              AND r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
              AND (t.attempt_count=0
                   OR t.last_attempt_endpoint != (r.endpoint_ip || ':' || r.endpoint_port)
                   OR (t.last_attempt_path_fingerprint != '' AND t.last_attempt_path_fingerprint != r.path_fingerprint)
                   OR t.last_attempt_at +
                      CASE t.attempt_count WHEN 1 THEN 1500 WHEN 2 THEN 4000
                        WHEN 3 THEN 10000 WHEN 4 THEN 20000 WHEN 5 THEN 40000
                        ELSE 60000 END <= ?)
            ORDER BY t.peer_id LIMIT ?""",
            (sender_scope, sender_scope, MAX_OUTBOX_TARGET_ATTEMPTS,
             now / 1000.0, now, max(1, min(500, int(limit))))).fetchall()
        return [str(row[0]) for row in rows]
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to scan due LAN outbox peer retries") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def next_outgoing_retry_at_ms(db_path, sender_scope, now_ms=None):
    """Return the next persisted retry deadline for an active verified Peer×Path route."""
    if not db_path or not sender_scope:
        return None
    conn = None
    now = int(now_ms if now_ms is not None else time.time() * 1000)
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        row = conn.execute("""SELECT MIN(
                CASE
                    WHEN t.attempt_count=0
                      OR t.last_attempt_endpoint != (r.endpoint_ip || ':' || r.endpoint_port)
                      OR (t.last_attempt_path_fingerprint != ''
                          AND t.last_attempt_path_fingerprint != r.path_fingerprint)
                    THEN ?
                    ELSE t.last_attempt_at +
                        CASE t.attempt_count WHEN 1 THEN 1500 WHEN 2 THEN 4000
                            WHEN 3 THEN 10000 WHEN 4 THEN 20000 WHEN 5 THEN 40000
                            ELSE 60000 END
                END)
            FROM lan_outbox o
            JOIN lan_outbox_targets t ON t.message_id=o.message_id
            JOIN lan_peer_routes r ON r.receiver_scope=? AND r.peer_id=t.peer_id
            WHERE o.sender_scope=? AND o.state NOT IN ('delivered','expired','waiting_peers')
              AND t.status!='acked' AND t.attempt_count<?
              AND r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
            """, (now, str(sender_scope), str(sender_scope),
                  MAX_OUTBOX_TARGET_ATTEMPTS, now / 1000.0)).fetchone()
        return int(row[0]) if row and row[0] is not None else None
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to read next LAN outbox retry deadline") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def encode_chat_http_fallback_payload(message_id, sender_peer_id, display_name, body):
    """Serialize the HTTP fallback for a v2 LAN chat using the identical message identity."""
    import json
    if not message_id or not sender_peer_id or body is None:
        raise ValueError("chat fallback requires message_id, sender_peer_id and body")
    envelope = {
        "transport": "lan-p2p-v2",
        "message_id": str(message_id),
        "sender_peer_id": str(sender_peer_id),
        "display_name": str(display_name or sender_peer_id),
        "body": str(body),
    }
    return json.dumps(envelope, ensure_ascii=False, separators=(",", ":"))


def decode_chat_http_fallback_payload(payload):
    """Return a validated shared-ID HTTP fallback envelope, or None for legacy text commands."""
    import json
    if not isinstance(payload, str):
        return None
    try:
        envelope = json.loads(payload)
    except Exception:
        return None
    if not isinstance(envelope, dict) or envelope.get("transport") != "lan-p2p-v2":
        return None
    message_id = envelope.get("message_id")
    sender_peer_id = envelope.get("sender_peer_id")
    body = envelope.get("body")
    display_name = envelope.get("display_name") or sender_peer_id
    if not isinstance(message_id, str) or not message_id:
        return None
    if not isinstance(sender_peer_id, str) or not sender_peer_id:
        return None
    if not isinstance(body, str):
        return None
    if not isinstance(display_name, str) or not display_name:
        return None
    return {
        "transport": "lan-p2p-v2",
        "message_id": message_id,
        "sender_peer_id": sender_peer_id,
        "display_name": display_name,
        "body": body,
    }


def acknowledge_outgoing_message(db_path, sender_scope, message_id, peer_id,
                                 endpoint_ip=None, endpoint_port=None, ingress_path=None):
    """Validate authenticated ACK ingress and persist it in one SQLite writer transaction."""
    if not sender_scope or not message_id or not peer_id:
        return False
    require_ingress = endpoint_ip is not None or endpoint_port is not None or ingress_path is not None
    path = _route_path_fields(ingress_path) if require_ingress else None
    if require_ingress and (not endpoint_ip or type(endpoint_port) is not int
                            or not 1 <= endpoint_port <= 65535 or path is None):
        return False
    endpoint = str(endpoint_ip) + ":" + str(endpoint_port) if require_ingress else ""
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("BEGIN IMMEDIATE")
        message = conn.execute("""SELECT state,delivery_deadline_ms FROM lan_outbox
            WHERE sender_scope=? AND message_id=?""", (sender_scope, message_id)).fetchone()
        if message is None or message[0] == "expired":
            _safe_rollback(conn)
            return False
        target = conn.execute("""SELECT status,last_sent_endpoint,last_sent_path_fingerprint,
                last_ack_endpoint,last_ack_path_fingerprint,last_ack_at,fragment_count
            FROM lan_outbox_targets WHERE message_id=? AND peer_id=?""",
            (message_id, peer_id)).fetchone()
        now_ms = int(time.time() * 1000)
        if require_ingress:
            if target is None:
                deadline = int(message[1] or 0)
                if message[0] != "discovery_pending" or deadline <= 0 or now_ms >= deadline:
                    _safe_rollback(conn)
                    return False
                conn.execute("""INSERT INTO lan_outbox_targets
                    (message_id,peer_id,status,last_ack_at,last_ack_endpoint,last_ack_path_fingerprint)
                    VALUES(?,?,'acked',?,?,?)""",
                    (message_id, peer_id, now_ms, endpoint, path["path_fingerprint"]))
                conn.commit()
                return True
            latest_egress = bool(target[1] and target[1] == endpoint
                                 and target[2] == path["path_fingerprint"])
            discovery_admission = bool(
                not target[1] and target[3] == endpoint
                and target[4] == path["path_fingerprint"]
                and int(target[5] or 0) > 0 and int(target[6] or 0) > 1
                and int(message[1] or 0) > 0 and int(target[5]) <= int(message[1]))
            if not (latest_egress or discovery_admission):
                _safe_rollback(conn)
                return False
        if target is not None and target[0] == "acked":
            conn.commit()
            return True
        cur = conn.execute("""UPDATE lan_outbox_targets
            SET status='acked',last_ack_at=?,
                last_ack_endpoint=CASE WHEN ?='' THEN last_ack_endpoint ELSE ? END,
                last_ack_path_fingerprint=CASE WHEN ?='' THEN last_ack_path_fingerprint ELSE ? END
            WHERE message_id=? AND peer_id=? AND status!='acked'""",
            (now_ms, endpoint, endpoint, endpoint,
             path["path_fingerprint"] if path else "", message_id, peer_id))
        if cur.rowcount != 1:
            _safe_rollback(conn)
            return False
        total, acked = conn.execute("""SELECT COUNT(*),
            SUM(CASE WHEN status='acked' THEN 1 ELSE 0 END)
            FROM lan_outbox_targets WHERE message_id=?""", (message_id,)).fetchone()
        discovery_open = bool(message[0] == "discovery_pending"
                              and message[1] and now_ms < int(message[1]))
        if not discovery_open and total > 0 and total == (acked or 0):
            conn.execute("UPDATE lan_outbox SET state='delivered' WHERE message_id=?", (message_id,))
        elif not discovery_open:
            conn.execute("UPDATE lan_outbox SET state='partial' WHERE message_id=?", (message_id,))
        conn.commit()
        return True
    except Exception:
        if conn is not None:
            _safe_rollback(conn)
        return False
    finally:
        if conn is not None:
            _safe_close(conn)



def _finalize_expired_discovery_windows(conn, sender_scope, now_ms):
    """Settle expired discovery snapshots exactly once, including empty snapshots."""
    conn.execute("""UPDATE lan_outbox SET state=CASE
            WHEN EXISTS (SELECT 1 FROM lan_outbox_targets t
                         WHERE t.message_id=lan_outbox.message_id)
            THEN CASE
                WHEN NOT EXISTS (SELECT 1 FROM lan_outbox_targets t
                                WHERE t.message_id=lan_outbox.message_id AND t.status!='acked')
                THEN 'delivered'
                ELSE 'pending'
            END
            ELSE 'waiting_peers'
        END
        WHERE sender_scope=? AND state='discovery_pending'
          AND delivery_deadline_ms>0 AND delivery_deadline_ms<=?""",
        (sender_scope, now_ms))


def load_pending_outgoing_for_peer(db_path, sender_scope, peer_id, limit=10):
    """Load due targets with one current verified route; historical endpoints are never used."""
    conn = None
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        now_ms = int(time.time() * 1000)
        conn.execute("BEGIN")
        rows = conn.execute("""SELECT o.message_id,o.sender_peer_id,o.body,o.created_at_ms,
                    o.display_name,r.endpoint_ip,r.endpoint_port,r.path_fingerprint,r.route_version,
                    r.interface_name,r.interface_index,r.local_address,r.prefix_length
            FROM lan_outbox o
            JOIN lan_outbox_targets t ON t.message_id=o.message_id
            JOIN lan_peer_routes r ON r.receiver_scope=? AND r.peer_id=t.peer_id
            WHERE r.path_fingerprint=(
                SELECT r2.path_fingerprint FROM lan_peer_routes r2
                WHERE r2.receiver_scope=r.receiver_scope AND r2.peer_id=r.peer_id
                  AND r2.status='active' AND r2.last_verified_at>0 AND r2.lease_expires_at>?
                ORDER BY r2.last_verified_at DESC,r2.route_version DESC,r2.path_fingerprint LIMIT 1)
              AND r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
              AND o.sender_scope=? AND t.peer_id=? AND t.status!='acked'
              AND o.state NOT IN ('delivered','expired','waiting_peers')
              AND t.attempt_count<?
              AND (t.attempt_count=0
                   OR t.last_attempt_endpoint != (r.endpoint_ip || ':' || r.endpoint_port)
                   OR (t.last_attempt_path_fingerprint != '' AND t.last_attempt_path_fingerprint != r.path_fingerprint)
                   OR t.last_attempt_at +
                      CASE t.attempt_count WHEN 1 THEN 1500 WHEN 2 THEN 4000
                        WHEN 3 THEN 10000 WHEN 4 THEN 20000 WHEN 5 THEN 40000
                        ELSE 60000 END <= ?)
            ORDER BY o.created_at_ms LIMIT ?""",
            (sender_scope, now_ms / 1000.0, now_ms / 1000.0, sender_scope,
             peer_id, MAX_OUTBOX_TARGET_ATTEMPTS, now_ms,
             max(1, min(50, int(limit))))).fetchall()
        return [{
            "message_id": row[0], "sender_peer_id": row[1], "body": row[2],
            "created_at_ms": row[3], "display_name": row[4],
            "endpoint_ip": row[5], "endpoint_port": int(row[6]),
            "path_fingerprint": row[7], "route_version": int(row[8]),
            "interface_name": row[9], "interface_index": int(row[10]),
            "local_address": row[11], "prefix_length": int(row[12]),
        } for row in rows]
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to load pending LAN outbox rows for peer") from exc
    finally:
        if conn is not None:
            _safe_close(conn)

def initialize_outgoing_fragment_progress(db_path, message_id, peer_id, fragment_count):
    """Create a durable zeroed selective-ACK bitmap for one fixed recipient."""
    if (not db_path or not message_id or not is_valid_peer_id(peer_id)
            or type(fragment_count) is not int
            or not 1 <= fragment_count <= MAX_CHAT_MESSAGE_FRAGMENTS):
        return False
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        ensure_outbox_retry_schema(db_path)
        conn.execute("BEGIN IMMEDIATE")
        row = conn.execute("""SELECT fragment_count,fragment_ack_bitmap,status
            FROM lan_outbox_targets WHERE message_id=? AND peer_id=?""",
            (message_id, peer_id)).fetchone()
        if row is None:
            _safe_rollback(conn)
            return False
        existing_count, bitmap, status = int(row[0] or 0), row[1] or "", row[2]
        if status == "acked":
            conn.commit()
            return True
        if existing_count not in (0, fragment_count):
            _safe_rollback(conn)
            return False
        if existing_count == fragment_count and len(bitmap) == fragment_count:
            conn.commit()
            return True
        conn.execute("""UPDATE lan_outbox_targets
            SET fragment_count=?,fragment_ack_bitmap=?
            WHERE message_id=? AND peer_id=? AND status!='acked'""",
            (fragment_count, "0" * fragment_count, message_id, peer_id))
        conn.commit()
        return True
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to initialize outgoing fragment ACK bitmap") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def record_outgoing_fragment_ack(db_path, sender_scope, message_id, peer_id,
                                 fragment_index, endpoint_ip, endpoint_port,
                                 now_ms=None, ingress_path=None):
    """Validate fragment ACK ingress and persist its bitmap atomically."""
    if (not db_path or not sender_scope or not message_id or not is_valid_peer_id(peer_id)
            or type(fragment_index) is not int or not 0 <= fragment_index < MAX_CHAT_MESSAGE_FRAGMENTS
            or not endpoint_ip or type(endpoint_port) is not int or not 1 <= endpoint_port <= 65535):
        return None
    path = _route_path_fields(ingress_path)
    if path is None:
        return None
    now = int(now_ms if now_ms is not None else time.time() * 1000)
    endpoint = str(endpoint_ip) + ":" + str(endpoint_port)
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        ensure_outbox_retry_schema(db_path)
        conn.execute("BEGIN IMMEDIATE")
        message = conn.execute("""SELECT body,state,delivery_deadline_ms
            FROM lan_outbox WHERE sender_scope=? AND message_id=?""",
            (sender_scope, message_id)).fetchone()
        if message is None:
            _safe_rollback(conn)
            return None
        body, state, deadline = message
        raw_size = len(str(body).encode("utf-8", errors="strict"))
        count = (raw_size + CHAT_FRAGMENT_RAW_BYTES - 1) // CHAT_FRAGMENT_RAW_BYTES
        if not 2 <= count <= MAX_CHAT_MESSAGE_FRAGMENTS or fragment_index >= count:
            _safe_rollback(conn)
            return None
        target = conn.execute("""SELECT fragment_count,fragment_ack_bitmap,status,
                last_sent_endpoint,last_sent_path_fingerprint,last_ack_endpoint,
                last_ack_path_fingerprint,last_ack_at
            FROM lan_outbox_targets WHERE message_id=? AND peer_id=?""",
            (message_id, peer_id)).fetchone()
        if target is None:
            if state != "discovery_pending" or not deadline or now >= int(deadline) or fragment_index >= 8:
                _safe_rollback(conn)
                return None
            target_count = conn.execute(
                "SELECT COUNT(*) FROM lan_outbox_targets WHERE message_id=?",
                (message_id,)).fetchone()[0]
            if int(target_count or 0) >= MAX_FRAGMENT_DISCOVERY_TARGETS:
                _safe_rollback(conn)
                return None
            conn.execute("""INSERT INTO lan_outbox_targets
                (message_id,peer_id,status,attempt_count,last_ack_at,last_ack_endpoint,
                 last_ack_path_fingerprint,fragment_count,fragment_ack_bitmap)
                VALUES(?,?,'pending',0,?,?,?,?,?)""",
                (message_id, peer_id, now, endpoint, path["path_fingerprint"],
                 count, "0" * count))
            target = (count, "0" * count, "pending", "", "")
        existing_count, bitmap, status = int(target[0] or 0), target[1] or "", target[2]
        if existing_count not in (0, count):
            _safe_rollback(conn)
            return None
        if target[3]:
            if target[3] != endpoint or target[4] != path["path_fingerprint"]:
                _safe_rollback(conn)
                return None
        elif status == "acked":
            discovery_duplicate = bool(
                target[5] == endpoint and target[6] == path["path_fingerprint"]
                and int(target[7] or 0) > 0 and int(deadline or 0) > 0
                and int(target[7]) <= int(deadline))
            if not discovery_duplicate:
                _safe_rollback(conn)
                return None
        elif state != "discovery_pending" or not deadline or now >= int(deadline) or fragment_index >= 8:
            _safe_rollback(conn)
            return None
        if status == "acked":
            conn.commit()
            return bitmap if len(bitmap) == count else "1" * count
        if existing_count == 0:
            bitmap = "0" * count
        if len(bitmap) != count or any(ch not in "01" for ch in bitmap):
            _safe_rollback(conn)
            return None
        updated = bitmap[:fragment_index] + "1" + bitmap[fragment_index + 1:]
        conn.execute("""UPDATE lan_outbox_targets SET fragment_count=?,fragment_ack_bitmap=?,
            last_ack_at=?,last_ack_endpoint=?,last_ack_path_fingerprint=?
            WHERE message_id=? AND peer_id=? AND status!='acked'""",
            (count, updated, now, endpoint, path["path_fingerprint"], message_id, peer_id))
        conn.commit()
        return updated
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to persist outgoing fragment ACK") from exc
    finally:
        if conn is not None:
            _safe_close(conn)



def load_outgoing_message(db_path, sender_scope, message_id):
    """Read the immutable durable Outbox payload for a shared-ID sender path."""
    if not db_path or not sender_scope or not message_id:
        return None
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        row = conn.execute("""SELECT body,created_at_ms,state FROM lan_outbox
            WHERE sender_scope=? AND message_id=?""",
            (sender_scope, message_id)).fetchone()
        if row is None:
            return None
        return {"body": row[0], "created_at_ms": int(row[1]), "state": row[2]}
    except Exception as exc:
        raise LanP2PStorageError("failed to load durable LAN Outbox payload") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def load_outgoing_fragment_ack_bitmap(db_path, message_id, peer_id):
    """Return the durable selective-ACK bitmap, or None for a short/uninitialized target."""
    if not db_path or not message_id or not peer_id:
        return None
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        row = conn.execute("""SELECT fragment_count,fragment_ack_bitmap
            FROM lan_outbox_targets WHERE message_id=? AND peer_id=?""",
            (message_id, peer_id)).fetchone()
        if row is None:
            return None
        count, bitmap = int(row[0] or 0), row[1] or ""
        return bitmap if 1 <= count <= MAX_CHAT_MESSAGE_FRAGMENTS and len(bitmap) == count else None
    except Exception as exc:
        raise LanP2PStorageError("failed to read outgoing fragment ACK bitmap") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def build_authenticated_chat_fragment_packets(message_id, target_peer_id, body,
        created_at_ms, sender_peer_id, sender_peer_type, service_id, secret, display_name=""):
    """Build authenticated, datagram-bounded packets for one fixed target."""
    fragments = fragment_chat_message(message_id, target_peer_id, body, created_at_ms)
    packets = []
    for fields in fragments:
        fields.update({
            "sender_peer_id": sender_peer_id,
            "sender_peer_type": sender_peer_type,
            "service_id": service_id,
        })
        if display_name:
            fields["display_name"] = str(display_name)
        raw = encode_packet(fields, secret)
        if len(raw) > MAX_DATAGRAM_BYTES:
            raise ValueError("chat fragment datagram exceeds protocol limit")
        packets.append(raw)
    return packets


def load_recovery_snapshot(db_path, sender_scope, message_id, peer_id, candidate=None):
    """Read one immutable Outbox/target/Route candidate in a side-effect-free snapshot."""
    if not db_path or not sender_scope or not message_id or not peer_id:
        return None
    conn = None
    try:
        ensure_outbox_retry_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("BEGIN")
        now = time.time()
        row = conn.execute("""SELECT o.sender_peer_id,o.body,o.created_at_ms,o.state,
                t.status,t.attempt_count,t.last_attempt_at,t.last_attempt_endpoint,
                t.last_attempt_path_fingerprint,t.last_attempt_route_version,
                t.fragment_count,t.fragment_ack_bitmap,
                r.endpoint_ip,r.endpoint_port,r.path_fingerprint,r.route_version,
                r.interface_name,r.interface_index,r.local_address,r.prefix_length,
                r.last_verified_at,r.lease_expires_at
            FROM lan_outbox o JOIN lan_outbox_targets t ON t.message_id=o.message_id
            JOIN lan_peer_routes r ON r.receiver_scope=? AND r.peer_id=t.peer_id
            WHERE o.sender_scope=? AND o.message_id=? AND t.peer_id=?
              AND r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
              AND r.path_fingerprint=(
                SELECT r2.path_fingerprint FROM lan_peer_routes r2
                WHERE r2.receiver_scope=r.receiver_scope AND r2.peer_id=r.peer_id
                  AND r2.status='active' AND r2.last_verified_at>0 AND r2.lease_expires_at>?
                ORDER BY r2.last_verified_at DESC,r2.route_version DESC,r2.path_fingerprint LIMIT 1)
            LIMIT 1""",
            (sender_scope, sender_scope, message_id, peer_id, now, now)).fetchone()
        if row is None:
            _safe_rollback(conn)
            return None
        snapshot = RecoverySnapshot(
            str(sender_scope), str(message_id), str(peer_id), str(row[0]), str(row[1]),
            int(row[2]), str(row[3]), str(row[4]), int(row[5]), int(row[6]),
            str(row[7] or ""), str(row[8] or ""), int(row[9] or 0),
            int(row[10] or 0), str(row[11] or ""),
            str(row[12]), int(row[13]), str(row[14]), int(row[15]), str(row[16]),
            int(row[17]), str(row[18]), int(row[19]), float(row[20]), float(row[21]))
        if candidate is not None:
            expected = {
                "endpoint_ip": snapshot.endpoint_ip, "endpoint_port": snapshot.endpoint_port,
                "path_fingerprint": snapshot.path_fingerprint, "route_version": snapshot.route_version,
                "interface_name": snapshot.interface_name, "interface_index": snapshot.interface_index,
                "local_address": snapshot.local_address, "prefix_length": snapshot.prefix_length,
            }
            if any(str(candidate.get(key)) != str(value) for key, value in expected.items()):
                _safe_rollback(conn)
                return None
        conn.commit()
        return snapshot
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to load immutable LAN recovery snapshot") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def _dispatch_recovery_packets(sock, db_path, snapshot, packets, send_lock=None,
                               mark_attempt=True, allow_fast_retry=True,
                               fragment_flight=False, diagnostic_callback=None):
    """Authorize and emit one packet or one bounded eight-fragment flight atomically."""
    if sock is None or not isinstance(snapshot, RecoverySnapshot) or not packets:
        return 0
    sent = 0
    send_error = None
    conn = None
    lock_context = send_lock if send_lock is not None else nullcontext()
    with lock_context:  # Lock order: existing socket send lock, then SQLite writer reservation.
        try:
            conn = sqlite3.connect(db_path, timeout=10)
            conn.execute("PRAGMA busy_timeout=10000")
            conn.execute("BEGIN IMMEDIATE")
            now = time.time()
            route = conn.execute("""SELECT endpoint_ip,endpoint_port,path_fingerprint,
                    route_version,interface_name,interface_index,local_address,prefix_length,
                    last_verified_at,lease_expires_at
                FROM lan_peer_routes
                WHERE receiver_scope=? AND peer_id=? AND path_fingerprint=?
                  AND status='active' AND last_verified_at>0 AND lease_expires_at>?
                  AND path_fingerprint=(
                    SELECT r2.path_fingerprint FROM lan_peer_routes r2
                    WHERE r2.receiver_scope=lan_peer_routes.receiver_scope
                      AND r2.peer_id=lan_peer_routes.peer_id
                      AND r2.status='active' AND r2.last_verified_at>0 AND r2.lease_expires_at>?
                    ORDER BY r2.last_verified_at DESC,r2.route_version DESC,r2.path_fingerprint LIMIT 1)""",
                (snapshot.sender_scope, snapshot.peer_id, snapshot.path_fingerprint, now, now)).fetchone()
            if route is None or (
                str(route[0]) != snapshot.endpoint_ip or int(route[1]) != snapshot.endpoint_port
                or str(route[2]) != snapshot.path_fingerprint or int(route[3]) != snapshot.route_version
                or str(route[4]) != snapshot.interface_name or int(route[5]) != snapshot.interface_index
                or str(route[6]) != snapshot.local_address or int(route[7]) != snapshot.prefix_length
                or float(route[8]) != snapshot.last_verified_at
                or float(route[9]) != snapshot.lease_expires_at):
                _safe_rollback(conn)
                return 0
            row = conn.execute("""SELECT o.sender_peer_id,o.body,o.created_at_ms,o.state,
                    t.status,t.attempt_count,t.last_attempt_at,t.last_attempt_endpoint,
                    t.last_attempt_path_fingerprint,t.last_attempt_route_version,
                    t.fragment_count,t.fragment_ack_bitmap
                FROM lan_outbox o JOIN lan_outbox_targets t ON t.message_id=o.message_id
                WHERE o.sender_scope=? AND o.message_id=? AND t.peer_id=?""",
                (snapshot.sender_scope, snapshot.message_id, snapshot.peer_id)).fetchone()
            if (row is None or str(row[0]) != snapshot.sender_peer_id
                    or str(row[1]) != snapshot.body or int(row[2]) != snapshot.created_at_ms):
                _safe_rollback(conn)
                return 0
            if row[3] in ("delivered", "expired", "waiting_peers") or row[4] == "acked":
                _safe_rollback(conn)
                return 0
            attempt_count, last_attempt_at = int(row[5]), int(row[6])
            last_attempt_endpoint = str(row[7] or "")
            last_attempt_path_fingerprint = str(row[8] or "")
            endpoint = snapshot.endpoint_ip + ":" + str(snapshot.endpoint_port)
            if mark_attempt and attempt_count >= MAX_OUTBOX_TARGET_ATTEMPTS:
                _safe_rollback(conn)
                return 0
            if (mark_attempt and not allow_fast_retry and attempt_count > 0
                    and last_attempt_endpoint == endpoint
                    and (not last_attempt_path_fingerprint
                         or last_attempt_path_fingerprint == snapshot.path_fingerprint)):
                cooldown = {1:1500,2:4000,3:10000,4:20000,5:40000}.get(attempt_count,60000)
                if last_attempt_at + cooldown > int(time.time() * 1000):
                    _safe_rollback(conn)
                    return 0
            indices = list(range(len(packets)))
            if fragment_flight:
                fragment_count = len(packets)
                existing_count = int(row[10] or 0)
                bitmap = str(row[11] or "")
                if existing_count not in (0, fragment_count):
                    _safe_rollback(conn)
                    return 0
                if existing_count == 0:
                    bitmap = "0" * fragment_count
                if len(bitmap) != fragment_count or any(ch not in "01" for ch in bitmap):
                    _safe_rollback(conn)
                    return 0
                first_missing = bitmap.find("0")
                if first_missing < 0:
                    if not mark_attempt:
                        _safe_rollback(conn)
                        return 0
                    indices = [fragment_count - 1]
                else:
                    if not mark_attempt and first_missing % 8 != 0:
                        _safe_rollback(conn)
                        return 0
                    start = (first_missing // 8) * 8
                    indices = [i for i in range(start, min(fragment_count, start + 8))
                               if bitmap[i] == "0"]
                if not indices:
                    _safe_rollback(conn)
                    return 0
                conn.execute("""UPDATE lan_outbox_targets SET fragment_count=?,fragment_ack_bitmap=?
                    WHERE message_id=? AND peer_id=?""",
                    (fragment_count, bitmap, snapshot.message_id, snapshot.peer_id))
            if mark_attempt:
                cur = conn.execute("""UPDATE lan_outbox_targets SET status='sent',
                    attempt_count=attempt_count+1,last_attempt_at=?,last_attempt_endpoint=?,
                    last_attempt_path_fingerprint=?,last_attempt_route_version=?,last_error=''
                    WHERE message_id=? AND peer_id=? AND status!='acked' AND attempt_count=?""",
                    (int(time.time()*1000), endpoint, snapshot.path_fingerprint,
                     snapshot.route_version, snapshot.message_id, snapshot.peer_id, attempt_count))
                if cur.rowcount != 1:
                    _safe_rollback(conn)
                    return 0
            for index in indices:
                try:
                    payload = packets[index]
                    if diagnostic_callback is not None:
                        try:
                            diagnostic_callback(index, payload, snapshot.endpoint, snapshot.peer_id,
                                                snapshot.message_id)
                        except Exception:
                            pass
                    result = send_datagram_on_path(sock, payload, snapshot.endpoint, snapshot.path)
                    if result is not None and int(result) != len(payload):
                        raise OSError("short path-bound UDP send")
                    cur = conn.execute("""UPDATE lan_outbox_targets SET last_sent_endpoint=?,
                        last_sent_path_fingerprint=?,last_sent_route_version=?
                        WHERE message_id=? AND peer_id=? AND status!='acked'""",
                        (endpoint, snapshot.path_fingerprint, snapshot.route_version,
                         snapshot.message_id, snapshot.peer_id))
                    if cur.rowcount != 1:
                        raise LanP2PStorageError("target changed while persisting successful egress")
                    sent += 1
                except Exception as exc:
                    send_error = exc
                    conn.execute("UPDATE lan_outbox_targets SET last_error=? WHERE message_id=? AND peer_id=?",
                                 (type(exc).__name__, snapshot.message_id, snapshot.peer_id))
                    break
            conn.commit()
        except Exception as exc:
            if conn is not None:
                _safe_rollback(conn)
            if isinstance(exc, LanP2PStorageError):
                raise
            raise LanP2PStorageError("final path-bound recovery dispatch failed") from exc
        finally:
            if conn is not None:
                _safe_close(conn)
    if send_error is not None:
        raise send_error
    return sent


def send_outgoing_fragment_window(sock, db_path, sender_scope, message_id, peer_id,
        body, created_at_ms, endpoint, sender_peer_id, sender_peer_type,
        service_id, secret, send_lock=None, display_name="", mark_attempt=False,
        allow_fast_retry=False, path_token=None, diagnostic_callback=None):
    """Send one current missing eight-fragment flight under one final Route/target transaction."""
    if sock is None or not endpoint or len(endpoint) != 2:
        return 0
    packets = build_authenticated_chat_fragment_packets(
        message_id, peer_id, body, created_at_ms, sender_peer_id,
        sender_peer_type, service_id, secret, display_name)
    snapshot = load_recovery_snapshot(db_path, sender_scope, message_id, peer_id, path_token)
    if snapshot is None or snapshot.body != str(body) or snapshot.created_at_ms != int(created_at_ms):
        return 0
    if snapshot.endpoint != (str(endpoint[0]), int(endpoint[1])):
        return 0
    return _dispatch_recovery_packets(
        sock, db_path, snapshot, packets, send_lock=send_lock,
        mark_attempt=mark_attempt, allow_fast_retry=allow_fast_retry,
        fragment_flight=True, diagnostic_callback=diagnostic_callback)



def send_discovery_fragment_window(sock, db_path, sender_scope, message_id,
        body, created_at_ms, destinations, sender_peer_id, sender_peer_type,
        service_id, secret, send_lock=None, display_name="", diagnostic_callback=None):
    """Send only the first eight discovery fragments through explicit local Path bindings."""
    if sock is None or not db_path or not sender_scope or not message_id:
        return 0
    packets = build_authenticated_chat_fragment_packets(
        message_id, "*", body, created_at_ms, sender_peer_id,
        sender_peer_type, service_id, secret, display_name)
    if not begin_outgoing_discovery_window(db_path, sender_scope, message_id):
        return 0
    targets = []
    for destination in (destinations or []):
        if not isinstance(destination, (tuple, list)) or len(destination) != 3:
            continue
        ip, port, path = str(destination[0]), int(destination[1]), destination[2]
        if ip and path is not None and 1 <= port <= 65535:
            targets.append((ip, port, path))
    sent = 0
    lock_context = send_lock if send_lock is not None else nullcontext()
    try:
        for index, raw in enumerate(packets[:8]):
            for ip, port, path in targets:
                try:
                    if diagnostic_callback is not None:
                        try:
                            diagnostic_callback(index, raw, (ip, port), "*", message_id)
                        except Exception:
                            pass
                    with lock_context:
                        result = send_datagram_on_path(sock, raw, (ip, port), path)
                    if result is None or int(result) == len(raw):
                        sent += 1
                except OSError:
                    continue
    finally:
        if sent == 0:
            _reset_unsent_discovery_window(db_path, sender_scope, message_id)
    return sent


def load_outgoing_fragment_targets_for_peer(db_path, sender_scope, peer_id, limit=50):
    """Load fragment recipients only when a current verified Peer×Path lease exists."""
    if not db_path or not sender_scope or not peer_id:
        return []
    conn = None
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        now = time.time()
        rows = conn.execute("""SELECT o.message_id,o.body,o.created_at_ms,o.display_name,
                    t.fragment_count,t.fragment_ack_bitmap,r.endpoint_ip,r.endpoint_port,
                    r.path_fingerprint,r.route_version,r.interface_name,r.interface_index,
                    r.local_address,r.prefix_length
            FROM lan_outbox o JOIN lan_outbox_targets t ON t.message_id=o.message_id
            JOIN lan_peer_routes r ON r.receiver_scope=? AND r.peer_id=t.peer_id
            WHERE r.path_fingerprint=(
                SELECT r2.path_fingerprint FROM lan_peer_routes r2
                WHERE r2.receiver_scope=r.receiver_scope AND r2.peer_id=r.peer_id
                  AND r2.status='active' AND r2.last_verified_at>0 AND r2.lease_expires_at>?
                ORDER BY r2.last_verified_at DESC,r2.route_version DESC,r2.path_fingerprint LIMIT 1)
              AND r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
              AND o.sender_scope=? AND t.peer_id=? AND t.status!='acked'
              AND t.fragment_count>1
              AND o.state NOT IN ('delivered','expired','waiting_peers')
            ORDER BY o.created_at_ms LIMIT ?""",
            (sender_scope, now, now, sender_scope, peer_id,
             max(1, min(100, int(limit))))).fetchall()
        return [{
            "message_id": row[0], "body": row[1], "created_at_ms": int(row[2]),
            "display_name": row[3], "fragment_count": int(row[4]),
            "fragment_ack_bitmap": row[5] or "", "endpoint_ip": row[6],
            "endpoint_port": int(row[7]), "path_fingerprint": row[8],
            "route_version": int(row[9]), "interface_name": row[10],
            "interface_index": int(row[11]), "local_address": row[12],
            "prefix_length": int(row[13]),
        } for row in rows]
    except Exception as exc:
        raise LanP2PStorageError("failed to load outgoing fragment targets") from exc
    finally:
        if conn is not None:
            _safe_close(conn)

def mark_outgoing_attempt(db_path, message_id, peer_id, endpoint_ip, endpoint_port,
                         allow_fast_retry=True, path_token=None):
    """Persist a send attempt before network I/O; this is not ACK evidence.

    Recovery workers must revalidate the persisted backoff.

    The initial bounded burst may retry quickly. Background workers pass
    allow_fast_retry=False so a peer/message selected by an earlier due scan
    cannot be sent again after another dispatcher has already advanced its
    retry timestamp.
    """
    conn = None
    now_ms = int(time.time() * 1000)
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        endpoint = str(endpoint_ip) + ":" + str(endpoint_port)
        if isinstance(path_token, dict):
            path_fingerprint = str(path_token.get("path_fingerprint") or "")
            interface_name = str(path_token.get("interface_name") or "")
            interface_index = int(path_token.get("interface_index") or 0)
            local_address = str(path_token.get("local_address") or "")
            prefix_length = int(path_token.get("prefix_length") or 0)
            if (len(path_fingerprint) != 64 or not interface_name or interface_index <= 0
                    or not 1 <= prefix_length <= 32):
                return False
            ipaddress.IPv4Address(local_address)
            route_version = int(path_token.get("route_version") or 0)
        else:
            path = _route_path_fields(path_token)
            path_fingerprint = path["path_fingerprint"] if path else ""
            route_version = 0
        cur = conn.execute("""UPDATE lan_outbox_targets SET status='sent',
            attempt_count=attempt_count+1,last_attempt_at=?,
            last_attempt_endpoint=?,last_attempt_path_fingerprint=?,
            last_attempt_route_version=?,last_error=''
            WHERE message_id=? AND peer_id=? AND status!='acked' AND attempt_count<?
              AND (?=1 OR attempt_count=0 OR last_attempt_endpoint<>?
                   OR (?<>'' AND last_attempt_path_fingerprint<>'' AND last_attempt_path_fingerprint<>?) OR last_attempt_at +
                   CASE attempt_count WHEN 1 THEN 1500 WHEN 2 THEN 4000
                     WHEN 3 THEN 10000 WHEN 4 THEN 20000 WHEN 5 THEN 40000
                     ELSE 60000 END <= ?)
              AND EXISTS (SELECT 1 FROM lan_outbox o
                          WHERE o.message_id=lan_outbox_targets.message_id
                            AND o.state NOT IN ('delivered','expired','waiting_peers'))""",
            (now_ms, endpoint, path_fingerprint, route_version, message_id, peer_id,
             MAX_OUTBOX_TARGET_ATTEMPTS, 1 if allow_fast_retry else 0, endpoint,
             path_fingerprint, path_fingerprint, now_ms))
        conn.commit()
        return cur.rowcount > 0
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to persist LAN outbox send attempt") from exc
    finally:
        if conn is not None:
            _safe_close(conn)



def list_known_peers(db_path, receiver_scope, limit=100):
    """Return active verified Peer×Path routes; identity-only rows are not send targets."""
    conn = None
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        now = time.time()
        rows = conn.execute("""SELECT p.peer_id,p.peer_type,p.service_id,
                    r.endpoint_ip,r.endpoint_port,r.last_seen_at,r.lease_expires_at,r.status,
                    r.path_fingerprint,r.route_version,r.interface_name,r.interface_index,
                    r.local_address,r.prefix_length
            FROM lan_peer_routes r JOIN lan_peers p
              ON p.receiver_scope=r.receiver_scope AND p.peer_id=r.peer_id
            WHERE r.receiver_scope=? AND r.status='active'
              AND r.last_verified_at>0 AND r.lease_expires_at>?
            ORDER BY r.last_verified_at DESC,r.route_version DESC,r.peer_id,r.path_fingerprint
            LIMIT ?""",
            (receiver_scope, now, max(1, min(500, int(limit))))).fetchall()
        return [{
            "peer_id": row[0], "peer_type": row[1], "service_id": row[2],
            "endpoint_ip": row[3], "endpoint_port": int(row[4]),
            "last_seen_at": row[5], "lease_expires_at": row[6], "status": row[7],
            "path_fingerprint": row[8], "route_version": int(row[9]),
            "interface_name": row[10], "interface_index": int(row[11]),
            "local_address": row[12], "prefix_length": int(row[13]),
        } for row in rows]
    except Exception as exc:
        raise LanP2PStorageError("failed to load known LAN peers") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def list_known_peer_snapshot(db_path, receiver_scope, limit=500):
    """Return durable Peer identities; endpoint fields exist only for a valid route."""
    conn = None
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        now = time.time()
        rows = conn.execute("""SELECT p.peer_id,p.peer_type,p.service_id,
                    CASE WHEN r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
                         THEN r.endpoint_ip ELSE '' END,
                    CASE WHEN r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
                         THEN r.endpoint_port ELSE 0 END,
                    p.last_seen_at,COALESCE(r.lease_expires_at,0),
                    CASE WHEN r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
                         THEN 'active'
                         WHEN r.status='active' THEN 'expired'
                         ELSE COALESCE(r.status,'offline') END,
                    COALESCE(r.path_fingerprint,''),COALESCE(r.route_version,0),
                    COALESCE(r.interface_name,''),COALESCE(r.interface_index,0),
                    COALESCE(r.local_address,''),COALESCE(r.prefix_length,0)
            FROM lan_peers p
            LEFT JOIN lan_peer_routes r
              ON r.receiver_scope=p.receiver_scope AND r.peer_id=p.peer_id
             AND r.path_fingerprint=(
                SELECT r2.path_fingerprint FROM lan_peer_routes r2
                WHERE r2.receiver_scope=p.receiver_scope AND r2.peer_id=p.peer_id
                ORDER BY CASE WHEN r2.status='active' AND r2.last_verified_at>0
                                   AND r2.lease_expires_at>? THEN 0 ELSE 1 END,
                         r2.last_seen_at DESC,r2.route_version DESC,r2.path_fingerprint LIMIT 1)
            WHERE p.receiver_scope=?
            ORDER BY p.last_seen_at DESC LIMIT ?""",
            (now, now, now, now, receiver_scope,
             max(1, min(1000, int(limit))))).fetchall()
        return [{
            "peer_id": row[0], "peer_type": row[1], "service_id": row[2],
            "endpoint_ip": row[3], "endpoint_port": int(row[4]),
            "last_seen_at": row[5], "lease_expires_at": row[6], "status": row[7],
            "path_fingerprint": row[8], "route_version": int(row[9]),
            "interface_name": row[10], "interface_index": int(row[11]),
            "local_address": row[12], "prefix_length": int(row[13]),
        } for row in rows]
    except Exception as exc:
        raise LanP2PStorageError("failed to load LAN peer recipient snapshot") from exc
    finally:
        if conn is not None:
            _safe_close(conn)

def add_discovery_target(db_path, sender_scope, message_id, peer_id):
    """Add a peer only during the first bounded discovery window of an unknown-recipient message."""
    if not sender_scope or not message_id or not peer_id:
        return False
    conn = sqlite3.connect(db_path, timeout=10)
    try:
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("BEGIN IMMEDIATE")
        row = conn.execute("SELECT state,delivery_deadline_ms FROM lan_outbox "
                           "WHERE sender_scope=? AND message_id=?",
                           (sender_scope, message_id)).fetchone()
        if row is None or row[0] != "discovery_pending":
            _safe_rollback(conn)
            return False
        now_ms = int(time.time() * 1000)
        deadline = int(row[1] or 0)
        # Only the first actual UDP dispatch may open this window. A peer
        # handshake or helper call while the message is merely queued must not.
        if not deadline or now_ms >= deadline:
            _safe_rollback(conn)
            return False
        conn.execute("""INSERT OR IGNORE INTO lan_outbox_targets
            (message_id,peer_id,status) VALUES(?,?,'pending')""", (message_id, peer_id))
        conn.commit()
        return True
    except Exception:
        _safe_rollback(conn)
        return False
    finally:
        _safe_close(conn)


def add_discovery_targets_for_peer(db_path, sender_scope, peer_id):
    """Deprecated compatibility shim; route discovery never admits message recipients.

    A recipient may join an empty-snapshot message only through its own authenticated
    message ACK (or the corresponding message-scoped fragment ACK path), never because
    this peer happened to complete route discovery. Keep the old helper temporarily so
    older callers fail safe while they are migrated.
    """
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("BEGIN IMMEDIATE")
        _finalize_expired_discovery_windows(conn, sender_scope, int(time.time() * 1000))
        conn.commit()
        return 0
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to finalize LAN discovery windows") from exc
    finally:
        if conn is not None:
            _safe_close(conn)

def remember_peer_challenge(db_path, receiver_scope, nonce, expected_peer_id="",
                            expected_ip="", expected_port=0, ttl_seconds=5,
                            expected_path=None):
    """Persist a nonce bound to the exact local Path used for the challenge."""
    if not db_path or not receiver_scope or not nonce:
        return False
    path = _route_path_fields(expected_path)
    if path is None:
        return False
    try:
        _ensure_peer_route_schema(db_path)
        now = time.time()
        conn = sqlite3.connect(db_path, timeout=10)
        try:
            conn.execute("PRAGMA busy_timeout=10000")
            conn.execute("DELETE FROM lan_peer_challenges WHERE expires_at<=?", (now,))
            candidate_sequence = 0
            if expected_peer_id:
                candidate = conn.execute("""SELECT last_observation_sequence
                    FROM lan_peer_routes WHERE receiver_scope=? AND peer_id=?
                    AND path_fingerprint=?""",
                    (receiver_scope, str(expected_peer_id), path["path_fingerprint"])).fetchone()
                candidate_sequence = int(candidate[0]) if candidate else 0
            conn.execute("""INSERT OR REPLACE INTO lan_peer_challenges
                (receiver_scope,nonce,expected_peer_id,expected_ip,expected_port,
                 expected_path_fingerprint,expected_interface_name,expected_interface_index,
                 expected_local_address,expected_prefix_length,expires_at,candidate_observation_sequence)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?)""",
                (receiver_scope, str(nonce), str(expected_peer_id or ""),
                 str(expected_ip or ""), int(expected_port or 0),
                 path["path_fingerprint"], path["interface_name"], path["interface_index"],
                 path["local_address"], path["prefix_length"],
                 now + max(1.0, min(30.0, float(ttl_seconds))), candidate_sequence))
            conn.commit()
            return True
        finally:
            _safe_close(conn)
    except Exception:
        return False


def complete_peer_challenge(db_path, receiver_scope, nonce, peer_id,
                            endpoint_ip, endpoint_port, peer_type="unknown",
                            service_id="", ingress_path=None, lease_seconds=120,
                            prior_observation_sequence=0, observation_sequence=0):
    """Activate/renew exactly one Peer×Path route after a matching challenge response."""
    if not db_path or not receiver_scope or not nonce or not peer_id:
        return False
    path = _route_path_fields(ingress_path)
    if path is None:
        return False
    try:
        endpoint_ip = str(ipaddress.IPv4Address(endpoint_ip))
        endpoint_port = int(endpoint_port)
        if endpoint_port not in (8887, 8888, 8889, 8890):
            return False
        _ensure_peer_route_schema(db_path)
        now = time.time()
        conn = sqlite3.connect(db_path, timeout=10)
        try:
            conn.execute("PRAGMA busy_timeout=10000")
            conn.execute("BEGIN IMMEDIATE")
            challenge = conn.execute("""SELECT expected_peer_id,expected_ip,expected_port,
                    expected_path_fingerprint,expected_interface_name,expected_interface_index,
                    expected_local_address,expected_prefix_length,expires_at,
                    candidate_observation_sequence
                FROM lan_peer_challenges WHERE receiver_scope=? AND nonce=?""",
                (receiver_scope, str(nonce))).fetchone()
            if challenge is None or float(challenge[8]) <= now:
                _safe_rollback(conn)
                return False
            if (challenge[0] and challenge[0] != str(peer_id)) or (
                    challenge[1] and challenge[1] != endpoint_ip) or (
                    challenge[2] and int(challenge[2]) != endpoint_port):
                _safe_rollback(conn)
                return False
            if (challenge[3] != path["path_fingerprint"]
                    or challenge[4] != path["interface_name"]
                    or int(challenge[5]) != path["interface_index"]
                    or challenge[6] != path["local_address"]
                    or int(challenge[7]) != path["prefix_length"]):
                _safe_rollback(conn)
                return False
            current_observation = conn.execute("""SELECT last_observation_sequence
                FROM lan_peer_routes WHERE receiver_scope=? AND peer_id=?
                AND path_fingerprint=?""",
                (receiver_scope, str(peer_id), path["path_fingerprint"])).fetchone()
            newest_candidate = max(
                int(current_observation[0]) if current_observation else 0,
                int(prior_observation_sequence or 0))
            if newest_candidate > int(challenge[9]):
                _safe_rollback(conn)
                return False
            conn.execute("""INSERT INTO lan_peers
                (receiver_scope,peer_id,peer_type,service_id,protocol_version,
                 first_seen_at,last_seen_at)
                VALUES(?,?,?,?,2,?,?)
                ON CONFLICT(receiver_scope,peer_id) DO UPDATE SET
                    peer_type=excluded.peer_type,service_id=excluded.service_id,
                    last_seen_at=excluded.last_seen_at""",
                (receiver_scope, str(peer_id), peer_type or "unknown",
                 service_id or "", now, now))
            current = conn.execute("""SELECT route_version FROM lan_peer_routes
                WHERE receiver_scope=? AND peer_id=? AND path_fingerprint=?""",
                (receiver_scope, str(peer_id), path["path_fingerprint"])).fetchone()
            next_version = int(current[0]) + 1 if current else 1
            conn.execute("""INSERT INTO lan_peer_routes
                (receiver_scope,peer_id,path_fingerprint,interface_name,interface_index,
                 local_address,prefix_length,endpoint_ip,endpoint_port,status,last_seen_at,
                 last_verified_at,lease_expires_at,route_version,last_observation_sequence)
                VALUES(?,?,?,?,?,?,?,?,?,'active',?,?,?,?,?)
                ON CONFLICT(receiver_scope,peer_id,path_fingerprint) DO UPDATE SET
                    interface_name=excluded.interface_name,
                    interface_index=excluded.interface_index,
                    local_address=excluded.local_address,
                    prefix_length=excluded.prefix_length,
                    endpoint_ip=excluded.endpoint_ip,endpoint_port=excluded.endpoint_port,
                    status='active',last_seen_at=excluded.last_seen_at,
                    last_verified_at=excluded.last_verified_at,
                    lease_expires_at=excluded.lease_expires_at,
                    route_version=excluded.route_version,
                    last_observation_sequence=excluded.last_observation_sequence""",
                (receiver_scope, str(peer_id), path["path_fingerprint"],
                 path["interface_name"], path["interface_index"], path["local_address"],
                 path["prefix_length"], endpoint_ip, endpoint_port, now, now,
                 now + max(5.0, min(600.0, float(lease_seconds))), next_version,
                 max(int(challenge[9]), int(observation_sequence or time.monotonic_ns()))))
            # A broadcast nonce can collect multiple peers on the same Path. Directed
            # challenges are bound to one identity and are single-use.
            if challenge[0]:
                conn.execute("DELETE FROM lan_peer_challenges WHERE receiver_scope=? AND nonce=?",
                             (receiver_scope, str(nonce)))
            conn.commit()
            return True
        finally:
            _safe_close(conn)
    except Exception:
        return False


def send_directed_peer_challenge(sock, db_path, receiver_scope, sender_peer_id,
                                 sender_peer_type, service_id, secret, listen_port,
                                 target_peer_id, target_ip, target_port,
                                 ingress_path=None, ttl_seconds=5):
    """Challenge one observed route; send and bind the nonce to the exact ingress Path."""
    if (sock is None or not ingress_path or not target_peer_id or not target_ip
            or int(target_port or 0) not in (8887, 8888, 8889, 8890)):
        return False
    nonce = uuid.uuid4().hex
    if not remember_peer_challenge(
            db_path, receiver_scope, nonce, target_peer_id, target_ip, target_port,
            ttl_seconds=ttl_seconds, expected_path=ingress_path):
        return False
    packet = {
        "type": "peer.hello",
        "sender_peer_id": str(sender_peer_id),
        "sender_peer_type": str(sender_peer_type or "unknown"),
        "service_id": str(service_id),
        "nonce": nonce,
        "listen_port": int(listen_port),
        "network_scope": "",
        "capabilities": ["chat.text", "chat.ack"],
        "challenge_only": True,
    }
    try:
        send_datagram_on_path(sock, encode_packet(packet, secret),
                              (str(target_ip), int(target_port)), ingress_path)
        return True
    except Exception:
        return False


def send_startup_peer_beacon(sock, peer_id, peer_type, service_id, secret,
                             listen_port, target_ports, interface_paths=None,
                             db_path=None, receiver_scope=None):
    """Send one authenticated, independently challenged HELLO on each local Path."""
    import uuid
    paths = tuple(interface_paths or ())
    ports = sorted(set(int(port) for port in (target_ports or [])
                       if 1 <= int(port) <= 65535))
    if sock is None or not peer_id or not service_id or not paths or not ports:
        return 0
    sent = 0
    for path in paths:
        broadcast = getattr(path, "broadcast_address", None)
        if not broadcast or not _route_path_fields(path):
            continue
        nonce = uuid.uuid4().hex
        if db_path and receiver_scope:
            if not remember_peer_challenge(
                    db_path, receiver_scope, nonce, ttl_seconds=5, expected_path=path):
                continue
        packet = {
            "type": "peer.hello",
            "sender_peer_id": str(peer_id),
            "sender_peer_type": str(peer_type or "unknown"),
            "service_id": str(service_id),
            "nonce": nonce,
            "listen_port": int(listen_port),
            "network_scope": "",
            "capabilities": ["chat.text", "chat.ack"],
            "challenge_only": False,
        }
        try:
            raw = encode_packet(packet, secret)
        except Exception:
            continue
        for port in ports:
            try:
                send_datagram_on_path(sock, raw, (str(broadcast), int(port)), path)
                sent += 1
            except Exception:
                continue
    return sent


def begin_outgoing_discovery_window(db_path, sender_scope, message_id,
                                    window_ms=FIRST_DISCOVERY_WINDOW_MS):
    """Start an empty-recipient discovery deadline on first actual UDP dispatch."""
    if not db_path or not sender_scope or not message_id:
        return False
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("BEGIN IMMEDIATE")
        row = conn.execute(
            "SELECT state,delivery_deadline_ms FROM lan_outbox "
            "WHERE sender_scope=? AND message_id=?",
            (sender_scope, message_id),
        ).fetchone()
        if row is None or row[0] != "discovery_pending":
            _safe_rollback(conn)
            return False
        now_ms = int(time.time() * 1000)
        deadline = int(row[1] or 0)
        if deadline > 0:
            if now_ms >= deadline:
                _finalize_expired_discovery_windows(conn, sender_scope, now_ms)
                conn.commit()
                return False
            conn.commit()
            return True  # Already open; never extend the original window.
        bounded_window = max(1000, min(30000, int(window_ms)))
        conn.execute(
            "UPDATE lan_outbox SET delivery_deadline_ms=? "
            "WHERE sender_scope=? AND message_id=? AND state='discovery_pending' "
            "AND delivery_deadline_ms=0",
            (now_ms + bounded_window, sender_scope, message_id),
        )
        conn.commit()
        return True
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to start LAN discovery window") from exc
    finally:
        if conn is not None:
            _safe_close(conn)



def _reset_unsent_discovery_window(db_path, sender_scope, message_id):
    """Re-arm a discovery row only when no peer has joined its recipient ledger."""
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        conn.execute("BEGIN IMMEDIATE")
        row = conn.execute(
            "SELECT state,delivery_deadline_ms FROM lan_outbox "
            "WHERE sender_scope=? AND message_id=?",
            (sender_scope, message_id),
        ).fetchone()
        if row is None or row[0] != "discovery_pending" or int(row[1] or 0) <= 0:
            conn.commit()
            return False
        target_count = conn.execute(
            "SELECT COUNT(*) FROM lan_outbox_targets WHERE message_id=?",
            (message_id,),
        ).fetchone()[0]
        if target_count:
            conn.commit()
            return False
        changed = conn.execute(
            "UPDATE lan_outbox SET delivery_deadline_ms=0 "
            "WHERE sender_scope=? AND message_id=? AND state='discovery_pending' "
            "AND delivery_deadline_ms=?",
            (sender_scope, message_id, int(row[1])),
        ).rowcount
        conn.commit()
        return changed == 1
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        # Unknown persistence state must fail closed: leave the deadline in place.
        raise LanP2PStorageError("failed to re-arm unsent LAN discovery window") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def send_discovery_broadcast_with_retries(
        sock, db_path, sender_scope, message_id, packet_bytes, destinations,
        send_lock=None, attempts=3, retry_delay_seconds=0.25):
    """Open the first-discovery window only for an actual dispatch attempt.

    Dispatches for one message are serialized in-process. If every sendto fails,
    the deadline is cleared so a later network-ready retry gets a fresh window.
    Any exception after dispatch starts leaves the deadline intact conservatively,
    because the caller cannot prove that no datagram escaped.
    """
    if sock is None or not packet_bytes or not db_path or not sender_scope or not message_id:
        return 0
    lock_index = hash((str(db_path), str(sender_scope), str(message_id))) % len(
        _DISCOVERY_DISPATCH_LOCKS)
    with _DISCOVERY_DISPATCH_LOCKS[lock_index]:
        conn = None
        try:
            conn = sqlite3.connect(db_path, timeout=10)
            conn.execute("PRAGMA busy_timeout=10000")
            row = conn.execute(
                "SELECT state,delivery_deadline_ms FROM lan_outbox "
                "WHERE sender_scope=? AND message_id=?",
                (sender_scope, message_id),
            ).fetchone()
            if row is None or row[0] != "discovery_pending":
                return 0
            opened_by_this_dispatch = int(row[1] or 0) <= 0
        except Exception as exc:
            raise LanP2PStorageError("failed to inspect LAN discovery dispatch state") from exc
        finally:
            if conn is not None:
                _safe_close(conn)
        if not begin_outgoing_discovery_window(db_path, sender_scope, message_id):
            return 0
        if not is_outgoing_discovery_pending(db_path, sender_scope, message_id):
            return 0
        sent = send_broadcast_packet_with_retries(
            sock, packet_bytes, destinations, send_lock=send_lock,
            attempts=attempts, retry_delay_seconds=retry_delay_seconds,
            should_continue=lambda: is_outgoing_discovery_pending(
                db_path, sender_scope, message_id))
        # Only the dispatch that opened this deadline may undo it. A later
        # duplicate dispatch that fails must not erase an earlier successful send.
        if sent == 0 and opened_by_this_dispatch:
            _reset_unsent_discovery_window(db_path, sender_scope, message_id)
        return sent


def is_outgoing_discovery_pending(db_path, sender_scope, message_id):
    """Return true only while this message's bounded first-discovery ACK window is open."""
    if not db_path or not sender_scope or not message_id:
        return False
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        _finalize_expired_discovery_windows(conn, sender_scope, int(time.time() * 1000))
        conn.commit()
        row = conn.execute("""SELECT state,delivery_deadline_ms FROM lan_outbox
            WHERE sender_scope=? AND message_id=?""",
            (sender_scope, message_id)).fetchone()
        if row is None or row[0] != "discovery_pending":
            return False
        deadline = int(row[1] or 0)
        return deadline <= 0 or deadline > int(time.time() * 1000)
    except Exception:
        return False
    finally:
        if conn is not None:
            _safe_close(conn)


def load_active_pending_targets(db_path, sender_scope, message_id, limit=500):
    """Return pending fixed targets with one current verified route per Peer."""
    conn = None
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        now = time.time()
        rows = conn.execute("""SELECT t.peer_id,r.endpoint_ip,r.endpoint_port,
                    r.path_fingerprint,r.route_version,r.interface_name,r.interface_index,
                    r.local_address,r.prefix_length
            FROM lan_outbox_targets t
            JOIN lan_outbox o ON o.message_id=t.message_id
            JOIN lan_peer_routes r ON r.receiver_scope=? AND r.peer_id=t.peer_id
            WHERE t.message_id=? AND t.status!='acked'
              AND t.attempt_count<?
              AND o.state NOT IN ('delivered','expired','waiting_peers')
              AND r.path_fingerprint=(
                SELECT r2.path_fingerprint FROM lan_peer_routes r2
                WHERE r2.receiver_scope=r.receiver_scope AND r2.peer_id=r.peer_id
                  AND r2.status='active' AND r2.last_verified_at>0 AND r2.lease_expires_at>?
                ORDER BY r2.last_verified_at DESC,r2.route_version DESC,r2.path_fingerprint LIMIT 1)
              AND r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
            ORDER BY t.peer_id LIMIT ?""",
            (sender_scope, message_id, MAX_OUTBOX_TARGET_ATTEMPTS, now, now,
             max(1, min(1000, int(limit))))).fetchall()
        return [{
            "peer_id": row[0], "endpoint_ip": row[1], "endpoint_port": int(row[2]),
            "path_fingerprint": row[3], "route_version": int(row[4]),
            "interface_name": row[5], "interface_index": int(row[6]),
            "local_address": row[7], "prefix_length": int(row[8]),
        } for row in rows]
    except Exception as exc:
        raise LanP2PStorageError("failed to load active pending targets") from exc
    finally:
        if conn is not None:
            _safe_close(conn)

def load_pending_fixed_targets(db_path, sender_scope, message_id, limit=500):
    """Return unacked fixed targets only when a current verified route exists.

    Historical last_endpoint/last_sent_endpoint values are provenance only and are
    deliberately never returned as an endpoint fallback.
    """
    conn = None
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        now = time.time()
        rows = conn.execute("""SELECT t.peer_id,r.endpoint_ip,r.endpoint_port,
                    r.path_fingerprint,r.route_version,r.interface_name,r.interface_index,
                    r.local_address,r.prefix_length
            FROM lan_outbox_targets t JOIN lan_peer_routes r
              ON r.receiver_scope=? AND r.peer_id=t.peer_id
            WHERE t.message_id=? AND t.status!='acked'
              AND r.path_fingerprint=(
                SELECT r2.path_fingerprint FROM lan_peer_routes r2
                WHERE r2.receiver_scope=r.receiver_scope AND r2.peer_id=r.peer_id
                  AND r2.status='active' AND r2.last_verified_at>0 AND r2.lease_expires_at>?
                ORDER BY r2.last_verified_at DESC,r2.route_version DESC,r2.path_fingerprint LIMIT 1)
              AND r.status='active' AND r.last_verified_at>0 AND r.lease_expires_at>?
            ORDER BY t.peer_id LIMIT ?""",
            (sender_scope, message_id, now, now, max(1, min(1000, int(limit))))).fetchall()
        return [{
            "peer_id": row[0], "endpoint_ip": row[1], "endpoint_port": int(row[2]),
            "path_fingerprint": row[3], "route_version": int(row[4]),
            "interface_name": row[5], "interface_index": int(row[6]),
            "local_address": row[7], "prefix_length": int(row[8]),
        } for row in rows]
    except Exception as exc:
        raise LanP2PStorageError("failed to load pending fixed targets") from exc
    finally:
        if conn is not None:
            _safe_close(conn)

def record_successful_send_endpoint(db_path, sender_scope, message_id, peer_id,
                                     endpoint_ip, endpoint_port, path_token=None):
    """Persist latest successful local egress provenance after the UDP socket accepted the datagram."""
    path = _route_path_fields(path_token)
    if (not db_path or not sender_scope or not message_id or not peer_id
            or not endpoint_ip or not 1 <= int(endpoint_port or 0) <= 65535 or path is None):
        return False
    conn = None
    endpoint = str(endpoint_ip) + ":" + str(int(endpoint_port))
    try:
        with _ACK_ENDPOINT_LOCK:
            conn = sqlite3.connect(db_path, timeout=10)
            conn.execute("PRAGMA busy_timeout=10000")
            if isinstance(path_token, dict):
                route_version = int(path_token.get("route_version") or 0)
            else:
                route_row = conn.execute("""SELECT route_version FROM lan_peer_routes
                    WHERE receiver_scope=? AND peer_id=? AND path_fingerprint=?""",
                    (sender_scope, peer_id, path["path_fingerprint"])).fetchone()
                if route_row is None:
                    return False
                route_version = int(route_row[0])
            cur = conn.execute("""UPDATE lan_outbox_targets
                SET last_sent_endpoint=?,last_sent_path_fingerprint=?,last_sent_route_version=?
                WHERE message_id=? AND peer_id=?
                  AND EXISTS (SELECT 1 FROM lan_outbox o
                              WHERE o.message_id=lan_outbox_targets.message_id
                                AND o.sender_scope=?
                                AND o.state NOT IN ('expired','waiting_peers'))""",
                (endpoint, path["path_fingerprint"], route_version,
                 message_id, peer_id, sender_scope))
            conn.commit()
            return cur.rowcount == 1
    except Exception:
        if conn is not None:
            _safe_rollback(conn)
        return False
    finally:
        _safe_close(conn)


def send_outgoing_packet(sock, packet_bytes, destination, db_path, sender_scope,
                         message_id, peer_id, send_lock=None, path_token=None,
                         mark_attempt=True, allow_fast_retry=True):
    """Send one fixed-target datagram through final Path/Route/target CAS."""
    if sock is None or not destination or len(destination) != 2:
        raise ValueError("invalid LAN outgoing datagram destination")
    snapshot = load_recovery_snapshot(db_path, sender_scope, message_id, peer_id, path_token)
    if snapshot is None or snapshot.endpoint != (str(destination[0]), int(destination[1])):
        return False
    return _dispatch_recovery_packets(
        sock, db_path, snapshot, [bytes(packet_bytes)], send_lock=send_lock,
        mark_attempt=mark_attempt, allow_fast_retry=allow_fast_retry) == 1


def send_outbox_to_active_peers(sock, db_path, sender_scope, message_id,
                                packet_template, secret, send_lock=None,
                                attempts=3, retry_delay_seconds=0.25):
    """Send to unacked targets only through their current verified Peer×Path lease."""
    if sock is None or not db_path or not sender_scope or not message_id:
        return 0
    max_attempts = max(1, min(3, int(attempts)))
    delay = max(0.0, min(1.0, float(retry_delay_seconds)))
    sent_total = 0
    for attempt in range(max_attempts):
        targets = load_pending_fixed_targets(db_path, sender_scope, message_id)
        if not targets:
            break
        path_failed = False
        for target in targets:
            packet = dict(packet_template or {})
            packet["target_peer_id"] = target["peer_id"]
            destination = (target["endpoint_ip"], int(target["endpoint_port"]))
            try:
                raw = encode_packet(packet, secret)
                sent_total += send_outgoing_packet(
                    sock, raw, destination, db_path, sender_scope, message_id,
                    target["peer_id"], send_lock=send_lock, path_token=target,
                    mark_attempt=True, allow_fast_retry=True)
            except LanP2PStorageError:
                raise
            except OSError:
                # A failed Path-bound send is not retried on the same stale binding.
                path_failed = True
                continue
            except Exception:
                continue
        if path_failed:
            break
        if attempt + 1 < max_attempts and delay > 0:
            # Recheck once per round: do not sleep/retry when every target ACKed.
            if load_pending_fixed_targets(db_path, sender_scope, message_id):
                time.sleep(delay)
    return sent_total



def send_broadcast_packet_with_retries(sock, packet_bytes, destinations,
                                       send_lock=None, attempts=3,
                                       retry_delay_seconds=0.25,
                                       should_continue=None):
    """Bounded broadcast; an optional durable gate is rechecked before every send."""
    if sock is None or not packet_bytes:
        return 0
    max_attempts = max(1, min(3, int(attempts)))
    delay = max(0.0, min(1.0, float(retry_delay_seconds)))
    targets = []
    for destination in (destinations or []):
        if not isinstance(destination, (tuple, list)) or len(destination) != 3:
            continue
        ip, port, path = str(destination[0]), int(destination[1]), destination[2]
        if ip and path is not None and 1 <= port <= 65535:
            targets.append((ip, port, path))
    targets = list(dict.fromkeys(targets))
    sent_total = 0
    for attempt in range(max_attempts):
        if should_continue is not None and not should_continue():
            break
        for destination in targets:
            # The first-discovery window may expire during a retry round. Recheck
            # before each destination so no later peer receives an out-of-window replay.
            if should_continue is not None and not should_continue():
                break
            try:
                ip, port, path = destination
                lock_context = send_lock if send_lock is not None else nullcontext()
                with lock_context:
                    result = send_datagram_on_path(sock, packet_bytes, (ip, port), path)
                if result is None or int(result) == len(packet_bytes):
                    sent_total += 1
            except OSError:
                continue
        if attempt + 1 < max_attempts and delay > 0:
            if should_continue is not None and not should_continue():
                break
            time.sleep(delay)
    return sent_total



def packet_service_identity_matches(packet, sender_peer_id):
    """Require ACK service identity to remain bound to its authenticated peer ID."""
    if not isinstance(packet, dict) or not is_valid_peer_id(sender_peer_id):
        return False
    peer_type = packet.get("sender_peer_type")
    if not isinstance(peer_type, str) or not peer_type.strip():
        return False
    expected_service_id = "android-main" if peer_type == "android" else sender_peer_id
    return (packet.get("sender_peer_id") == sender_peer_id
            and packet.get("service_id") == expected_service_id)


def peer_endpoint_matches(db_path, receiver_scope, peer_id, endpoint_ip,
                         endpoint_port, ingress_path=None):
    """Match only the exact active, verified Peer×Path route that received the packet."""
    if not receiver_scope or not peer_id or not endpoint_ip or not endpoint_port:
        return False
    path = _route_path_fields(ingress_path)
    if path is None:
        return False
    conn = None
    try:
        _ensure_peer_route_schema(db_path)
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        row = conn.execute("""SELECT 1 FROM lan_peer_routes
            WHERE receiver_scope=? AND peer_id=? AND path_fingerprint=?
              AND interface_name=? AND interface_index=? AND local_address=?
              AND prefix_length=? AND endpoint_ip=? AND endpoint_port=?
              AND status='active' AND last_verified_at>0 AND lease_expires_at>?""",
            (receiver_scope, str(peer_id), path["path_fingerprint"],
             path["interface_name"], path["interface_index"], path["local_address"],
             path["prefix_length"], str(endpoint_ip), int(endpoint_port), time.time())).fetchone()
        return row is not None
    except Exception:
        return False
    finally:
        if conn is not None:
            _safe_close(conn)

def outgoing_ack_endpoint_matches(db_path, sender_scope, message_id, peer_id,
                                 endpoint_ip, endpoint_port, ingress_path=None):
    """Match ACK endpoint and OS-derived ingress Path to the latest successful egress slot."""
    path = _route_path_fields(ingress_path)
    if not db_path or not sender_scope or not message_id or not peer_id or not endpoint_ip or path is None:
        return False
    try:
        with _ACK_ENDPOINT_LOCK:
            conn = sqlite3.connect(db_path, timeout=10)
            try:
                conn.execute("PRAGMA busy_timeout=10000")
                row = conn.execute("""SELECT 1 FROM lan_outbox o
                    JOIN lan_outbox_targets t ON t.message_id=o.message_id
                    WHERE o.sender_scope=? AND o.message_id=? AND t.peer_id=?
                      AND o.state NOT IN ('expired','waiting_peers')
                      AND t.status='sent' AND t.attempt_count>0
                      AND t.last_sent_endpoint=? AND t.last_sent_path_fingerprint=? LIMIT 1""",
                    (sender_scope, message_id, peer_id,
                     str(endpoint_ip) + ":" + str(int(endpoint_port)),
                     path["path_fingerprint"])).fetchone()
                return row is not None
            finally:
                _safe_close(conn)
    except Exception:
        return False


# Long chat messages remain one logical message. Fragment payloads are Base64 so
# UTF-8 code points may safely cross fragment boundaries and be validated after reassembly.
MAX_CHAT_MESSAGE_BYTES = 256 * 1024
CHAT_FRAGMENT_RAW_BYTES = 300
MAX_CHAT_MESSAGE_FRAGMENTS = 1024


def fragment_chat_message(message_id, target_peer_id, body, created_at_ms=0):
    """Build bounded authenticated-envelope fields for one logical long message."""
    import base64
    import hashlib
    if not isinstance(message_id, str) or not message_id or len(message_id.encode("utf-8", errors="strict")) > 128:
        raise ValueError("invalid message_id")
    if type(created_at_ms) is not int or created_at_ms < 0:
        raise ValueError("invalid created_at_ms")
    if not is_valid_peer_id(target_peer_id):
        raise ValueError("invalid target_peer_id")
    if not isinstance(body, str):
        raise ValueError("message body must be text")
    raw = body.encode("utf-8", errors="strict")
    if not raw or len(raw) > MAX_CHAT_MESSAGE_BYTES:
        raise ValueError("long chat message size is outside supported range")
    digest = hashlib.sha256(raw).hexdigest()
    count = (len(raw) + CHAT_FRAGMENT_RAW_BYTES - 1) // CHAT_FRAGMENT_RAW_BYTES
    if count > MAX_CHAT_MESSAGE_FRAGMENTS:
        raise ValueError("too many chat fragments")
    result = []
    for index in range(count):
        chunk = raw[index * CHAT_FRAGMENT_RAW_BYTES:(index + 1) * CHAT_FRAGMENT_RAW_BYTES]
        result.append({
            "type": "chat.fragment",
            "message_id": message_id,
            "target_peer_id": target_peer_id,
            "created_at_ms": int(created_at_ms),
            "fragment_index": index,
            "fragment_count": count,
            "total_bytes": len(raw),
            "sha256": digest,
            "fragment_data": base64.b64encode(chunk).decode("ascii"),
        })
    return result


def assemble_chat_fragments(fragments):
    """Validate and reassemble fragments; return one UTF-8 body or raise ValueError."""
    import base64
    import hashlib
    if not isinstance(fragments, (list, tuple)) or not fragments:
        raise ValueError("no chat fragments")
    first = fragments[0]
    required = ("message_id", "target_peer_id", "fragment_count", "total_bytes", "sha256")
    if not isinstance(first, dict) or any(key not in first for key in required):
        raise ValueError("invalid fragment metadata")
    if (not isinstance(first["message_id"], str) or not first["message_id"]
            or len(first["message_id"].encode("utf-8", errors="strict")) > 128
            or not is_valid_peer_id(first["target_peer_id"])):
        raise ValueError("invalid fragment identity")
    count = first["fragment_count"]
    total = first["total_bytes"]
    digest = first["sha256"]
    if type(count) is not int or not 1 <= count <= MAX_CHAT_MESSAGE_FRAGMENTS:
        raise ValueError("invalid fragment count")
    if type(total) is not int or not 1 <= total <= MAX_CHAT_MESSAGE_BYTES:
        raise ValueError("invalid total message size")
    expected_count = (total + CHAT_FRAGMENT_RAW_BYTES - 1) // CHAT_FRAGMENT_RAW_BYTES
    if count != expected_count or len(fragments) != count:
        raise ValueError("incomplete or inconsistent chat fragment count")
    if (not isinstance(digest, str) or len(digest) != 64
            or any(char not in "0123456789abcdef" for char in digest)):
        raise ValueError("invalid fragment digest")
    if "created_at_ms" in first and (
            type(first["created_at_ms"]) is not int or first["created_at_ms"] < 0):
        raise ValueError("invalid fragment timestamp")
    chunks = {}
    for packet in fragments:
        if not isinstance(packet, dict):
            raise ValueError("invalid fragment")
        if any(packet.get(key) != first[key] for key in required):
            raise ValueError("inconsistent fragment metadata")
        if ("created_at_ms" in first) != ("created_at_ms" in packet):
            raise ValueError("inconsistent fragment timestamp presence")
        if "created_at_ms" in first and packet["created_at_ms"] != first["created_at_ms"]:
            raise ValueError("inconsistent fragment timestamp")
        index = packet.get("fragment_index")
        if type(index) is not int or not 0 <= index < count or index in chunks:
            raise ValueError("duplicate or invalid fragment index")
        encoded = packet.get("fragment_data")
        if not isinstance(encoded, str) or len(encoded) > 400:
            raise ValueError("invalid fragment data")
        try:
            chunk = base64.b64decode(encoded.encode("ascii"), validate=True)
        except Exception as exc:
            raise ValueError("invalid fragment base64") from exc
        expected_length = (CHAT_FRAGMENT_RAW_BYTES if index < count - 1
                           else total - CHAT_FRAGMENT_RAW_BYTES * (count - 1))
        if len(chunk) != expected_length:
            raise ValueError("invalid fragment byte length")
        chunks[index] = chunk
    raw = b"".join(chunks[index] for index in range(count))
    if len(raw) != total or hashlib.sha256(raw).hexdigest() != digest:
        raise ValueError("chat message digest or length mismatch")
    try:
        return raw.decode("utf-8", errors="strict")
    except UnicodeDecodeError as exc:
        raise ValueError("reassembled chat message is not valid UTF-8") from exc


CHAT_FRAGMENT_SESSION_TTL_MS = 30 * 60 * 1000
MAX_CHAT_FRAGMENT_SESSIONS = 32
MAX_CHAT_FRAGMENT_SESSIONS_PER_PEER = 16
MAX_CHAT_FRAGMENT_CACHE_CHARS = 2 * 1024 * 1024
MAX_CHAT_FRAGMENT_CACHE_CHARS_PER_PEER = 1024 * 1024
MAX_FRAGMENT_DISCOVERY_TARGETS = 64


def _ensure_chat_fragment_schema(conn):
    conn.execute("PRAGMA foreign_keys=ON")
    conn.execute("""CREATE TABLE IF NOT EXISTS lan_chat_fragment_sessions (
        receiver_scope TEXT NOT NULL,
        sender_peer_id TEXT NOT NULL,
        message_id TEXT NOT NULL,
        fragment_count INTEGER NOT NULL,
        total_bytes INTEGER NOT NULL,
        sha256 TEXT NOT NULL,
        created_at_ms INTEGER NOT NULL,
        first_seen_at_ms INTEGER NOT NULL,
        expires_at_ms INTEGER NOT NULL,
        PRIMARY KEY(receiver_scope,sender_peer_id,message_id))""")
    conn.execute("""CREATE TABLE IF NOT EXISTS lan_chat_fragments (
        receiver_scope TEXT NOT NULL,
        sender_peer_id TEXT NOT NULL,
        message_id TEXT NOT NULL,
        fragment_index INTEGER NOT NULL,
        fragment_data TEXT NOT NULL,
        PRIMARY KEY(receiver_scope,sender_peer_id,message_id,fragment_index),
        FOREIGN KEY(receiver_scope,sender_peer_id,message_id)
            REFERENCES lan_chat_fragment_sessions(receiver_scope,sender_peer_id,message_id)
            ON DELETE CASCADE)""")
    conn.execute("CREATE INDEX IF NOT EXISTS idx_lan_chat_fragment_expiry "
                 "ON lan_chat_fragment_sessions(expires_at_ms)")


def store_incoming_chat_fragment(db_path, receiver_scope, sender_peer_id,
                                 packet, now_ms=None, diagnostic_callback=None):
    """Persist one authenticated fragment before ACK; completed sessions remain as short-lived
    tombstones so a duplicate tail fragment can trigger another final chat.ack after ACK loss.
    """
    def _report_rejection(reason_code):
        if diagnostic_callback is not None:
            try:
                diagnostic_callback(reason_code)
            except Exception:
                pass

    import base64
    if not db_path or not isinstance(receiver_scope, str) or not receiver_scope:
        _report_rejection("invalid_receiver_scope")
        return "rejected"
    if not is_valid_peer_id(sender_peer_id):
        _report_rejection("invalid_sender_peer")
        return "rejected"
    if not isinstance(packet, dict) or packet.get("type") != "chat.fragment":
        _report_rejection("invalid_metadata")
        return "rejected"
    message_id = packet.get("message_id")
    target_peer_id = packet.get("target_peer_id")
    count = packet.get("fragment_count")
    total = packet.get("total_bytes")
    index = packet.get("fragment_index")
    digest = packet.get("sha256")
    created = packet.get("created_at_ms", 0)
    encoded = packet.get("fragment_data")
    if (not isinstance(message_id, str) or not message_id
            or len(message_id.encode("utf-8", errors="strict")) > 128
            or not isinstance(target_peer_id, str) or not target_peer_id
            or type(count) is not int or not 1 <= count <= MAX_CHAT_MESSAGE_FRAGMENTS
            or type(total) is not int or not 1 <= total <= MAX_CHAT_MESSAGE_BYTES
            or type(index) is not int or not 0 <= index < count
            or count != (total + CHAT_FRAGMENT_RAW_BYTES - 1) // CHAT_FRAGMENT_RAW_BYTES
            or type(created) is not int or created < 0
            or not isinstance(digest, str) or len(digest) != 64
            or any(ch not in "0123456789abcdef" for ch in digest)):
        _report_rejection("invalid_metadata")
        return "rejected"
    if not isinstance(encoded, str) or not encoded or len(encoded) > 400:
        _report_rejection("invalid_fragment_encoding")
        return "rejected"
    try:
        raw = base64.b64decode(encoded.encode("ascii"), validate=True)
        if base64.b64encode(raw).decode("ascii") != encoded:
            _report_rejection("invalid_fragment_encoding")
            return "rejected"
        expected = (CHAT_FRAGMENT_RAW_BYTES if index < count - 1
                    else total - CHAT_FRAGMENT_RAW_BYTES * (count - 1))
        if len(raw) != expected:
            _report_rejection("invalid_fragment_length")
            return "rejected"
    except Exception:
        _report_rejection("invalid_fragment_encoding")
        return "rejected"

    now = int(now_ms if now_ms is not None else time.time() * 1000)
    if now < 0:
        _report_rejection("invalid_clock")
        return "rejected"
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        _ensure_chat_fragment_schema(conn)
        conn.execute("BEGIN IMMEDIATE")
        conn.execute("DELETE FROM lan_chat_fragment_sessions WHERE expires_at_ms<=?", (now,))
        session = conn.execute("""SELECT fragment_count,total_bytes,sha256,created_at_ms
            FROM lan_chat_fragment_sessions
            WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?""",
            (receiver_scope, sender_peer_id, message_id)).fetchone()
        # A completion probe can outlive the fragment-session TTL. Before
        # recreating a partial session, consult the durable inbox and restore
        # the final ACK only when the authenticated message key and body digest
        # identify the exact message already committed by this receiver.
        inbox_table = conn.execute("""SELECT 1 FROM sqlite_master
            WHERE type='table' AND name='received_chat_messages'""").fetchone()
        if inbox_table is not None:
            delivered = conn.execute("""SELECT content FROM received_chat_messages
                WHERE receiver_scope=? AND sender=? AND message_key=?""",
                (receiver_scope, sender_peer_id, message_id)).fetchone()
            if delivered is not None:
                import hashlib
                body_bytes = str(delivered[0]).encode("utf-8", errors="strict")
                if len(body_bytes) != total or hashlib.sha256(body_bytes).hexdigest() != digest:
                    _safe_rollback(conn)
                    _report_rejection("delivered_message_conflict")
                    return "rejected"
                conn.commit()
                return "delivered"
        if session is not None and session != (count, total, digest, created):
            _safe_rollback(conn)
            _report_rejection("session_metadata_conflict")
            return "rejected"
        if session is None:
            sessions = conn.execute(
                "SELECT COUNT(*) FROM lan_chat_fragment_sessions").fetchone()[0]
            peer_sessions = conn.execute("""SELECT COUNT(*) FROM lan_chat_fragment_sessions
                WHERE receiver_scope=? AND sender_peer_id=?""",
                (receiver_scope, sender_peer_id)).fetchone()[0]
            if (int(sessions or 0) >= MAX_CHAT_FRAGMENT_SESSIONS
                    or int(peer_sessions or 0) >= MAX_CHAT_FRAGMENT_SESSIONS_PER_PEER):
                _safe_rollback(conn)
                _report_rejection("session_limit_reached")
                return "rejected"
            conn.execute("""INSERT INTO lan_chat_fragment_sessions
                (receiver_scope,sender_peer_id,message_id,fragment_count,total_bytes,sha256,
                 created_at_ms,first_seen_at_ms,expires_at_ms)
                VALUES(?,?,?,?,?,?,?,?,?)""",
                (receiver_scope, sender_peer_id, message_id, count, total, digest,
                 created, now, now + CHAT_FRAGMENT_SESSION_TTL_MS))
        existing = conn.execute("""SELECT fragment_data FROM lan_chat_fragments
            WHERE receiver_scope=? AND sender_peer_id=? AND message_id=? AND fragment_index=?""",
            (receiver_scope, sender_peer_id, message_id, index)).fetchone()
        if existing is not None:
            if existing[0] != encoded:
                _safe_rollback(conn)
                _report_rejection("fragment_content_conflict")
                return "rejected"
            received = conn.execute("""SELECT COUNT(*) FROM lan_chat_fragments
                WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?""",
                (receiver_scope, sender_peer_id, message_id)).fetchone()[0]
            conn.commit()
            return "complete_duplicate" if int(received) == count else "duplicate"
        cached_chars = conn.execute(
            "SELECT COALESCE(SUM(LENGTH(fragment_data)),0) FROM lan_chat_fragments").fetchone()[0]
        peer_cached_chars = conn.execute("""SELECT COALESCE(SUM(LENGTH(fragment_data)),0)
            FROM lan_chat_fragments WHERE receiver_scope=? AND sender_peer_id=?""",
            (receiver_scope, sender_peer_id)).fetchone()[0]
        if (int(cached_chars or 0) + len(encoded) > MAX_CHAT_FRAGMENT_CACHE_CHARS
                or int(peer_cached_chars or 0) + len(encoded) > MAX_CHAT_FRAGMENT_CACHE_CHARS_PER_PEER):
            _safe_rollback(conn)
            _report_rejection("cache_limit_reached")
            return "rejected"
        conn.execute("""INSERT INTO lan_chat_fragments
            (receiver_scope,sender_peer_id,message_id,fragment_index,fragment_data)
            VALUES(?,?,?,?,?)""",
            (receiver_scope, sender_peer_id, message_id, index, encoded))
        received = conn.execute("""SELECT COUNT(*) FROM lan_chat_fragments
            WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?""",
            (receiver_scope, sender_peer_id, message_id)).fetchone()[0]
        conn.commit()
        return "completed" if int(received) == count else "stored"
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to persist incoming LAN chat fragment") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


def load_incoming_chat_fragments(db_path, receiver_scope, sender_peer_id,
                                 message_id, now_ms=None):
    """Load a durable partial or complete fragment session in index order."""
    if not db_path or not receiver_scope or not sender_peer_id or not message_id:
        return []
    now = int(now_ms if now_ms is not None else time.time() * 1000)
    conn = None
    try:
        conn = sqlite3.connect(db_path, timeout=10)
        conn.execute("PRAGMA busy_timeout=10000")
        _ensure_chat_fragment_schema(conn)
        conn.execute("BEGIN IMMEDIATE")
        conn.execute("DELETE FROM lan_chat_fragment_sessions WHERE expires_at_ms<=?", (now,))
        rows = conn.execute("""SELECT s.fragment_count,s.total_bytes,s.sha256,s.created_at_ms,
                    f.fragment_index,f.fragment_data
            FROM lan_chat_fragment_sessions s
            JOIN lan_chat_fragments f ON f.receiver_scope=s.receiver_scope
                AND f.sender_peer_id=s.sender_peer_id AND f.message_id=s.message_id
            WHERE s.receiver_scope=? AND s.sender_peer_id=? AND s.message_id=?
              AND s.expires_at_ms>? ORDER BY f.fragment_index""",
            (receiver_scope, sender_peer_id, message_id, now)).fetchall()
        conn.commit()
        if not rows:
            return []
        first = rows[0]
        return [{
            "type": "chat.fragment",
            "message_id": message_id,
            "target_peer_id": "*",
            "fragment_count": int(first[0]),
            "total_bytes": int(first[1]),
            "sha256": first[2],
            "created_at_ms": int(first[3]),
            "fragment_index": int(row[4]),
            "fragment_data": row[5],
        } for row in rows]
    except Exception as exc:
        if conn is not None:
            _safe_rollback(conn)
        raise LanP2PStorageError("failed to load incoming LAN chat fragments") from exc
    finally:
        if conn is not None:
            _safe_close(conn)


LAN_CHAT_DISCOVERY_PORTS = (8888, 8887, 8889, 8890)


def build_chat_discovery_destinations(ip_addresses, own_port, paths=None):
    """Build deduplicated destinations paired with the local interface Path used for egress."""
    try:
        excluded_port = int(own_port)
    except (TypeError, ValueError):
        return []
    if paths is None:
        from lan_p2p_network_paths import enumerate_ipv4_paths
        paths = enumerate_ipv4_paths()
    ips = []
    for value in (ip_addresses or []):
        ip = str(value or "").strip()
        if ip and ip not in ips:
            ips.append(ip)
    destinations = []
    seen = set()
    for path in paths or ():
        for ip in ips:
            for port in LAN_CHAT_DISCOVERY_PORTS:
                if port == excluded_port:
                    continue
                key = (ip, port, path.path_fingerprint)
                if key not in seen:
                    seen.add(key)
                    destinations.append((ip, port, path))
    return destinations
