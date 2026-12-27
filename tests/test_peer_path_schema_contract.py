"""Peer×Path SQLite schema integrity and migration contract tests."""
import os
import sqlite3
import tempfile
import unittest

import lan_p2p_core


IDENTITY_DDL = """CREATE TABLE lan_peers (
    receiver_scope TEXT NOT NULL,
    peer_id TEXT NOT NULL,
    peer_type TEXT NOT NULL DEFAULT 'unknown',
    service_id TEXT NOT NULL DEFAULT '',
    protocol_version INTEGER NOT NULL DEFAULT 2,
    capabilities TEXT NOT NULL DEFAULT '',
    network_scope TEXT NOT NULL DEFAULT '',
    first_seen_at REAL NOT NULL DEFAULT 0,
    last_seen_at REAL NOT NULL DEFAULT 0,
    PRIMARY KEY(peer_id, receiver_scope)
)"""


class PeerPathSchemaIntegrityTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.db = os.path.join(self.temp.name, "peer-path.sqlite3")
        lan_p2p_core._PEER_ROUTE_SCHEMA_READY.discard(os.path.abspath(self.db))

    def tearDown(self):
        lan_p2p_core._PEER_ROUTE_SCHEMA_READY.discard(os.path.abspath(self.db))
        self.temp.cleanup()

    def test_version_zero_identity_columns_with_wrong_primary_key_are_rebuilt(self):
        with sqlite3.connect(self.db) as conn:
            conn.execute(IDENTITY_DDL)
            conn.execute("""INSERT INTO lan_peers
                (receiver_scope,peer_id,peer_type,service_id,protocol_version,
                 capabilities,network_scope,first_seen_at,last_seen_at)
                VALUES('server2','peer-a','android','svc',2,'','lan',1,2)""")
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            info = conn.execute("PRAGMA table_info(lan_peers)").fetchall()
            pk = tuple(row[1] for row in sorted(
                (row for row in info if row[5]), key=lambda row: row[5]))
            row = conn.execute(
                "SELECT receiver_scope,peer_id FROM lan_peers").fetchone()
        self.assertEqual(("receiver_scope", "peer_id"), pk)
        self.assertEqual(("server2", "peer-a"), row)

    def test_version_one_wrong_peer_path_primary_key_fails_closed(self):
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            conn.execute("DROP TABLE lan_peer_routes")
            conn.execute("""CREATE TABLE lan_peer_routes (
                receiver_scope TEXT NOT NULL, peer_id TEXT NOT NULL,
                path_fingerprint TEXT NOT NULL, interface_name TEXT NOT NULL,
                interface_index INTEGER NOT NULL, local_address TEXT NOT NULL,
                prefix_length INTEGER NOT NULL, endpoint_ip TEXT NOT NULL,
                endpoint_port INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'suspect'
                    CHECK(status IN ('suspect','active','retired')),
                last_seen_at REAL NOT NULL DEFAULT 0,
                last_verified_at REAL NOT NULL DEFAULT 0,
                lease_expires_at REAL NOT NULL DEFAULT 0,
                route_version INTEGER NOT NULL DEFAULT 1 CHECK(route_version > 0),
                PRIMARY KEY(peer_id, receiver_scope, path_fingerprint)
            )""")
        lan_p2p_core._PEER_ROUTE_SCHEMA_READY.discard(os.path.abspath(self.db))
        with self.assertRaises(lan_p2p_core.LanP2PStorageError):
            lan_p2p_core._ensure_peer_route_schema(self.db)

    def test_version_one_missing_route_version_constraint_fails_closed(self):
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            conn.execute("DROP TABLE lan_peer_routes")
            conn.execute("""CREATE TABLE lan_peer_routes (
                receiver_scope TEXT NOT NULL, peer_id TEXT NOT NULL,
                path_fingerprint TEXT NOT NULL, interface_name TEXT NOT NULL,
                interface_index INTEGER NOT NULL, local_address TEXT NOT NULL,
                prefix_length INTEGER NOT NULL, endpoint_ip TEXT NOT NULL,
                endpoint_port INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'suspect'
                    CHECK(status IN ('suspect','active','retired')),
                last_seen_at REAL NOT NULL DEFAULT 0,
                last_verified_at REAL NOT NULL DEFAULT 0,
                lease_expires_at REAL NOT NULL DEFAULT 0,
                route_version INTEGER NOT NULL DEFAULT 1,
                PRIMARY KEY(receiver_scope, peer_id, path_fingerprint)
            )""")
        lan_p2p_core._PEER_ROUTE_SCHEMA_READY.discard(os.path.abspath(self.db))
        with self.assertRaises(lan_p2p_core.LanP2PStorageError):
            lan_p2p_core._ensure_peer_route_schema(self.db)

    def test_version_one_wrong_challenge_primary_key_fails_closed(self):
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            conn.execute("DROP TABLE lan_peer_challenges")
            conn.execute("""CREATE TABLE lan_peer_challenges (
                receiver_scope TEXT NOT NULL, nonce TEXT NOT NULL,
                expected_peer_id TEXT NOT NULL DEFAULT '',
                expected_ip TEXT NOT NULL DEFAULT '',
                expected_port INTEGER NOT NULL DEFAULT 0,
                expected_path_fingerprint TEXT NOT NULL,
                expected_interface_name TEXT NOT NULL,
                expected_interface_index INTEGER NOT NULL,
                expected_local_address TEXT NOT NULL,
                expected_prefix_length INTEGER NOT NULL,
                expires_at REAL NOT NULL,
                PRIMARY KEY(nonce, receiver_scope)
            )""")
        lan_p2p_core._PEER_ROUTE_SCHEMA_READY.discard(os.path.abspath(self.db))
        with self.assertRaises(lan_p2p_core.LanP2PStorageError):
            lan_p2p_core._ensure_peer_route_schema(self.db)


    def test_route_columns_must_be_not_null(self):
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            conn.execute("DROP TABLE lan_peer_routes")
            conn.execute("""CREATE TABLE lan_peer_routes (
                receiver_scope TEXT NOT NULL, peer_id TEXT NOT NULL,
                path_fingerprint TEXT NOT NULL, interface_name TEXT NOT NULL,
                interface_index INTEGER NOT NULL, local_address TEXT NOT NULL,
                prefix_length INTEGER NOT NULL, endpoint_ip TEXT,
                endpoint_port INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'suspect'
                    CHECK(status IN ('suspect','active','retired')),
                last_seen_at REAL NOT NULL DEFAULT 0,
                last_verified_at REAL NOT NULL DEFAULT 0,
                lease_expires_at REAL NOT NULL DEFAULT 0,
                route_version INTEGER NOT NULL DEFAULT 1 CHECK(route_version > 0),
                PRIMARY KEY(receiver_scope,peer_id,path_fingerprint)
            )""")
            conn.execute("""CREATE INDEX idx_lan_peer_routes_active
                ON lan_peer_routes(receiver_scope,status,lease_expires_at,last_verified_at)""")
            conn.execute("""CREATE INDEX idx_lan_peer_routes_peer
                ON lan_peer_routes(receiver_scope,peer_id,status,last_seen_at)""")
            with self.assertRaises(lan_p2p_core.LanP2PStorageError):
                lan_p2p_core._validate_peer_route_schema_layout(conn, (
                    "receiver_scope", "peer_id", "peer_type", "service_id",
                    "protocol_version", "capabilities", "network_scope",
                    "first_seen_at", "last_seen_at"))

    def test_route_index_must_not_be_unique_or_partial(self):
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            conn.execute("DROP INDEX idx_lan_peer_routes_active")
            conn.execute("""CREATE UNIQUE INDEX idx_lan_peer_routes_active
                ON lan_peer_routes(receiver_scope,status,lease_expires_at,last_verified_at)""")
            with self.assertRaises(lan_p2p_core.LanP2PStorageError):
                lan_p2p_core._validate_peer_route_schema_layout(conn, (
                    "receiver_scope", "peer_id", "peer_type", "service_id",
                    "protocol_version", "capabilities", "network_scope",
                    "first_seen_at", "last_seen_at"))

    def test_target_path_token_columns_are_required(self):
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            conn.execute("""CREATE TABLE lan_outbox_targets (
                message_id TEXT NOT NULL, peer_id TEXT NOT NULL,
                last_attempt_path_fingerprint TEXT NOT NULL DEFAULT '',
                last_attempt_route_version INTEGER NOT NULL DEFAULT 0,
                last_sent_path_fingerprint TEXT NOT NULL DEFAULT '',
                PRIMARY KEY(message_id,peer_id))""")
            with self.assertRaises(lan_p2p_core.LanP2PStorageError):
                lan_p2p_core._validate_peer_route_schema_layout(conn, (
                    "receiver_scope", "peer_id", "peer_type", "service_id",
                    "protocol_version", "capabilities", "network_scope",
                    "first_seen_at", "last_seen_at"))


    def test_challenge_columns_and_partial_route_indexes_are_strict(self):
        self.assertTrue(lan_p2p_core._ensure_peer_route_schema(self.db))
        with sqlite3.connect(self.db) as conn:
            conn.execute("DROP INDEX idx_lan_peer_routes_active")
            conn.execute("""CREATE INDEX idx_lan_peer_routes_active
                ON lan_peer_routes(receiver_scope,status,lease_expires_at,last_verified_at)
                WHERE status='active'""")
            with self.assertRaises(lan_p2p_core.LanP2PStorageError):
                lan_p2p_core._validate_peer_route_schema_layout(conn, (
                    "receiver_scope","peer_id","peer_type","service_id","protocol_version",
                    "capabilities","network_scope","first_seen_at","last_seen_at"))
            conn.execute("DROP INDEX idx_lan_peer_routes_active")
            conn.execute("""CREATE INDEX idx_lan_peer_routes_active
                ON lan_peer_routes(receiver_scope,status,lease_expires_at,last_verified_at)""")
            conn.execute("DROP TABLE lan_peer_challenges")
            conn.execute("""CREATE TABLE lan_peer_challenges (
                receiver_scope TEXT NOT NULL, nonce TEXT NOT NULL,
                expected_peer_id TEXT NOT NULL DEFAULT '', expected_ip TEXT NOT NULL DEFAULT '',
                expected_port INTEGER NOT NULL DEFAULT 0, expected_path_fingerprint TEXT,
                expected_interface_name TEXT NOT NULL, expected_interface_index INTEGER NOT NULL,
                expected_local_address TEXT NOT NULL, expected_prefix_length INTEGER NOT NULL,
                expires_at REAL NOT NULL, PRIMARY KEY(receiver_scope,nonce))""")
            with self.assertRaises(lan_p2p_core.LanP2PStorageError):
                lan_p2p_core._validate_peer_route_schema_layout(conn, (
                    "receiver_scope","peer_id","peer_type","service_id","protocol_version",
                    "capabilities","network_scope","first_seen_at","last_seen_at"))

    def test_future_schema_version_fails_closed_without_mutating_business_rows(self):
        with sqlite3.connect(self.db) as conn:
            conn.execute("""CREATE TABLE lan_p2p_schema_meta (
                schema_name TEXT PRIMARY KEY NOT NULL, schema_version INTEGER NOT NULL,
                updated_at REAL NOT NULL)""")
            conn.execute("INSERT INTO lan_p2p_schema_meta VALUES('peer_path_routes',99,123)")
            conn.execute("CREATE TABLE lan_outbox(message_id TEXT PRIMARY KEY,body TEXT NOT NULL)")
            conn.execute("INSERT INTO lan_outbox VALUES('keep-me','durable')")
        with self.assertRaises(lan_p2p_core.LanP2PStorageError):
            lan_p2p_core._ensure_peer_route_schema(self.db)
        self.assertNotIn(os.path.abspath(self.db),lan_p2p_core._PEER_ROUTE_SCHEMA_READY)
        with sqlite3.connect(self.db) as conn:
            self.assertEqual((99,123),conn.execute(
                "SELECT schema_version,updated_at FROM lan_p2p_schema_meta").fetchone())
            self.assertEqual(("keep-me","durable"),conn.execute(
                "SELECT message_id,body FROM lan_outbox").fetchone())
            self.assertIsNone(conn.execute(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_peers'").fetchone())

    def test_failed_version_zero_migration_rolls_back_ddl_and_preserves_business_rows(self):
        with sqlite3.connect(self.db) as conn:
            conn.execute(IDENTITY_DDL)
            conn.execute("""INSERT INTO lan_peers
                (receiver_scope,peer_id,peer_type,service_id,protocol_version,capabilities,
                 network_scope,first_seen_at,last_seen_at)
                VALUES('server2','legacy-peer','android','svc',2,'','lan',1,2)""")
            conn.execute("""CREATE TABLE lan_peer_routes (
                receiver_scope TEXT NOT NULL,peer_id TEXT NOT NULL,path_fingerprint TEXT NOT NULL,
                interface_name TEXT NOT NULL,interface_index INTEGER NOT NULL,local_address TEXT NOT NULL,
                prefix_length INTEGER NOT NULL,endpoint_ip TEXT,endpoint_port INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'suspect' CHECK(status IN ('suspect','active','retired')),
                last_seen_at REAL NOT NULL DEFAULT 0,last_verified_at REAL NOT NULL DEFAULT 0,
                lease_expires_at REAL NOT NULL DEFAULT 0,route_version INTEGER NOT NULL DEFAULT 1
                CHECK(route_version>0),PRIMARY KEY(receiver_scope,peer_id,path_fingerprint))""")
            conn.execute("CREATE TABLE lan_outbox(message_id TEXT PRIMARY KEY NOT NULL,body TEXT NOT NULL)")
            conn.execute("INSERT INTO lan_outbox VALUES('outbox-keep','message')")
            conn.execute("""CREATE TABLE lan_outbox_targets (
                message_id TEXT NOT NULL,peer_id TEXT NOT NULL,status TEXT NOT NULL DEFAULT 'pending',
                attempt_count INTEGER NOT NULL DEFAULT 0,PRIMARY KEY(message_id,peer_id))""")
            conn.execute("INSERT INTO lan_outbox_targets VALUES('outbox-keep','peer-a','sent',2)")
            conn.execute("""CREATE TABLE received_chat_messages (
                receiver_scope TEXT NOT NULL,sender TEXT NOT NULL,message_key TEXT NOT NULL,
                content TEXT NOT NULL,PRIMARY KEY(receiver_scope,sender,message_key))""")
            conn.execute("INSERT INTO received_chat_messages VALUES('server2','peer-a','inbox-keep','inbox')")
        with self.assertRaises(lan_p2p_core.LanP2PStorageError):
            lan_p2p_core._ensure_peer_route_schema(self.db)
        self.assertNotIn(os.path.abspath(self.db),lan_p2p_core._PEER_ROUTE_SCHEMA_READY)
        with sqlite3.connect(self.db) as conn:
            self.assertEqual(("legacy-peer",),conn.execute("SELECT peer_id FROM lan_peers").fetchone())
            self.assertEqual(("outbox-keep","message"),conn.execute("SELECT message_id,body FROM lan_outbox").fetchone())
            self.assertEqual(("outbox-keep","peer-a","sent",2),conn.execute(
                "SELECT message_id,peer_id,status,attempt_count FROM lan_outbox_targets").fetchone())
            self.assertEqual(("inbox-keep","inbox"),conn.execute(
                "SELECT message_key,content FROM received_chat_messages").fetchone())
            cols={r[1] for r in conn.execute("PRAGMA table_info(lan_outbox_targets)")}
            self.assertNotIn("last_attempt_path_fingerprint",cols)
            self.assertIsNone(conn.execute(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_p2p_schema_meta'").fetchone())
            self.assertIsNone(conn.execute(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name='lan_peer_challenges'").fetchone())


if __name__ == "__main__":
    unittest.main()
