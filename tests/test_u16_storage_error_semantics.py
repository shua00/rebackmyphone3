"""U-16 verifies business rejection vs SQLite failures for bool-returning APIs."""
import os
from pathlib import Path
import tempfile
import unittest

import lan_p2p_core as core


class U16StorageErrorSemanticsTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(prefix="u16-storage-")
        self.root = Path(self.tmp.name)
        self.good_db = str(self.root / "good.sqlite3")
        self.bad_db = str(self.root)  # sqlite3.connect(directory) raises OperationalError

    def tearDown(self):
        self.tmp.cleanup()

    def test_record_peer_returns_same_false_for_invalid_input_and_open_failure(self):
        self.assertFalse(core.record_peer(
            self.good_db, "scope", "", "android", "service",
            "192.168.1.10", 8888))
        self.assertFalse(core.record_peer(
            self.bad_db, "scope", "peer-a", "android", "service",
            "192.168.1.10", 8888))

    def test_remember_peer_challenge_collapses_invalid_nonce_and_storage_failure(self):
        self.assertFalse(core.remember_peer_challenge(
            self.good_db, "scope", ""))
        self.assertFalse(core.remember_peer_challenge(
            self.bad_db, "scope", "nonce-valid"))

    def test_complete_peer_challenge_collapses_identity_rejection_and_storage_failure(self):
        self.assertTrue(core.remember_peer_challenge(
            self.good_db, "scope", "nonce-u16",
            expected_peer_id="peer-a", expected_ip="192.168.1.20",
            expected_port=8888))
        # A valid, unexpired nonce with the wrong peer identity is a business rejection.
        self.assertFalse(core.complete_peer_challenge(
            self.good_db, "scope", "nonce-u16", "peer-b",
            "192.168.1.20", 8888))
        # The same API also returns False when SQLite cannot open the database.
        self.assertFalse(core.complete_peer_challenge(
            self.bad_db, "scope", "nonce-u16", "peer-a",
            "192.168.1.20", 8888))

    def test_acknowledge_outgoing_message_collapses_unknown_message_and_missing_schema(self):
        self.assertTrue(core.ensure_outbox_retry_schema(self.good_db))
        # Unknown message is a normal business rejection.
        self.assertFalse(core.acknowledge_outgoing_message(
            self.good_db, "sender", "unknown-message", "peer-a"))
        # A blank DB has no lan_outbox table; SQLite OperationalError is swallowed too.
        blank_db = str(self.root / "blank.sqlite3")
        self.assertFalse(core.acknowledge_outgoing_message(
            blank_db, "sender", "message-id", "peer-a"))

    def test_successful_send_endpoint_collapses_invalid_endpoint_and_sqlite_failure(self):
        self.assertFalse(core.record_successful_send_endpoint(
            self.good_db, "sender", "message-id", "peer-a", "192.168.1.10", 0))
        # Valid arguments reach SQLite; the missing target table raises OperationalError,
        # but the API still returns the same False as the invalid endpoint case.
        blank_db = str(self.root / "no_schema.sqlite3")
        self.assertFalse(core.record_successful_send_endpoint(
            blank_db, "sender", "message-id", "peer-a", "192.168.1.10", 8888))

    def test_storage_error_type_is_available_on_other_core_paths(self):
        with self.assertRaises(core.LanP2PStorageError):
            core.ensure_outbox_retry_schema(self.bad_db)


if __name__ == "__main__":
    unittest.main()
