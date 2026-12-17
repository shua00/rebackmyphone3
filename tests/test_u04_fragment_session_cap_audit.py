"""U-04 reproduction: completed Python fragment sessions consume global slots."""
import os
import sqlite3
import tempfile
import unittest

import lan_p2p_core as core


class U04FragmentSessionCapAuditTests(unittest.TestCase):
    def setUp(self):
        fd, self.db_path = tempfile.mkstemp(prefix="u04-fragment-cap-")
        os.close(fd)
        self.addCleanup(lambda: os.path.exists(self.db_path) and os.unlink(self.db_path))

    def test_one_peer_can_fill_global_slots_with_completed_sessions_and_block_another(self):
        self.assertEqual(32, core.MAX_CHAT_FRAGMENT_SESSIONS)
        self.assertEqual(30 * 60 * 1000, core.CHAT_FRAGMENT_SESSION_TTL_MS)
        self.assertEqual(2 * 1024 * 1024, core.MAX_CHAT_FRAGMENT_CACHE_CHARS)

        sender_peer = "u04-peer-a"
        created = 100000
        body_prefix = "completed-fragment-session-"
        completed_ids = []

        # Alternate receiver scopes to prove the cap is global to the SQLite database,
        # not partitioned by server2/rescue2. A single authenticated peer owns all slots.
        for index in range(core.MAX_CHAT_FRAGMENT_SESSIONS):
            receiver_scope = "server2" if index % 2 == 0 else "rescue2"
            message_id = "u04-completed-%02d" % index
            body = body_prefix + ("%03d" % index) + ("x" * 480)
            fragments = core.fragment_chat_message(
                message_id, "u04-target-peer", body, created + index)
            self.assertEqual(2, len(fragments))
            self.assertEqual("stored", core.store_incoming_chat_fragment(
                self.db_path, receiver_scope, sender_peer, fragments[0], now_ms=1000))
            self.assertEqual("completed", core.store_incoming_chat_fragment(
                self.db_path, receiver_scope, sender_peer, fragments[1], now_ms=1000))
            completed_ids.append((receiver_scope, message_id))

        conn = sqlite3.connect(self.db_path)
        try:
            sessions, distinct_senders, distinct_scopes, min_expiry, max_expiry = conn.execute(
                "SELECT COUNT(*),COUNT(DISTINCT sender_peer_id),"
                "COUNT(DISTINCT receiver_scope),MIN(expires_at_ms),MAX(expires_at_ms) "
                "FROM lan_chat_fragment_sessions").fetchone()
            fragment_rows = conn.execute(
                "SELECT COUNT(*) FROM lan_chat_fragments").fetchone()[0]
            cached_chars = conn.execute(
                "SELECT COALESCE(SUM(LENGTH(fragment_data)),0) FROM lan_chat_fragments"
            ).fetchone()[0]
        finally:
            conn.close()

        self.assertEqual(32, sessions)
        self.assertEqual(1, distinct_senders)
        self.assertEqual(2, distinct_scopes)
        self.assertEqual(64, fragment_rows)
        self.assertEqual(1000 + core.CHAT_FRAGMENT_SESSION_TTL_MS, min_expiry)
        self.assertEqual(1000 + core.CHAT_FRAGMENT_SESSION_TTL_MS, max_expiry)
        self.assertLess(cached_chars, core.MAX_CHAT_FRAGMENT_CACHE_CHARS,
                        "the reproduction must isolate the 32-slot cap, not the 2 MiB byte cap")

        # A different peer and a third receiver scope are rejected even though the
        # completed messages are already durably reconstructable and byte usage is low.
        overflow = core.fragment_chat_message(
            "u04-overflow-message", "u04-target-peer", "new long message " + ("y" * 480), 200000)
        self.assertEqual(2, len(overflow))
        self.assertEqual("rejected", core.store_incoming_chat_fragment(
            self.db_path, "chat.py", "u04-peer-b", overflow[0], now_ms=1001))

        conn = sqlite3.connect(self.db_path)
        try:
            self.assertEqual(32, conn.execute(
                "SELECT COUNT(*) FROM lan_chat_fragment_sessions").fetchone()[0])
            self.assertEqual(64, conn.execute(
                "SELECT COUNT(*) FROM lan_chat_fragments").fetchone()[0])
        finally:
            conn.close()

        # The only automatic reclamation is the fixed TTL cleanup on a later fragment.
        conn = sqlite3.connect(self.db_path)
        try:
            conn.execute(
                "UPDATE lan_chat_fragment_sessions SET expires_at_ms=?",
                (1000,))
            conn.commit()
        finally:
            conn.close()
        self.assertEqual("stored", core.store_incoming_chat_fragment(
            self.db_path, "chat.py", "u04-peer-b", overflow[0], now_ms=2000))
        conn = sqlite3.connect(self.db_path)
        try:
            self.assertEqual(1, conn.execute(
                "SELECT COUNT(*) FROM lan_chat_fragment_sessions").fetchone()[0])
            self.assertEqual(1, conn.execute(
                "SELECT COUNT(*) FROM lan_chat_fragments").fetchone()[0])
        finally:
            conn.close()


if __name__ == "__main__":
    unittest.main()
