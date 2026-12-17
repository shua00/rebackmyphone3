"""Exercise server2's real chat.ack handler against isolated SQLite for U-08."""
import importlib.util
import os
from pathlib import Path
import shutil
import sqlite3
import sys
import tempfile
import threading
import time
import unittest
from unittest import mock

import lan_p2p_core as core

ROOT = Path(__file__).resolve().parents[1]


class U08AckIdentityTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(prefix="u08-server2-import-")
        cls.root = Path(cls.tmp.name)
        cls.copy = cls.root / "server2.py"
        shutil.copy2(ROOT / "server2.py", cls.copy)
        previous = os.environ.get("DF_SERVER2_DIAG_LOG_PATH")
        os.environ["DF_SERVER2_DIAG_LOG_PATH"] = str(cls.root / "server2.log")
        try:
            sys.path.insert(0, str(ROOT))
            spec = importlib.util.spec_from_file_location("u08_server2", cls.copy)
            cls.module = importlib.util.module_from_spec(spec)
            sys.modules[spec.name] = cls.module
            spec.loader.exec_module(cls.module)
        finally:
            if previous is None:
                os.environ.pop("DF_SERVER2_DIAG_LOG_PATH", None)
            else:
                os.environ["DF_SERVER2_DIAG_LOG_PATH"] = previous

    @classmethod
    def tearDownClass(cls):
        sys.path = [entry for entry in sys.path if entry != str(ROOT)]
        logger = getattr(cls.module, "SERVER2_DIAG_LOGGER", None)
        if logger is not None:
            for handler in list(logger.handlers):
                logger.removeHandler(handler)
                handler.close()
        cls.tmp.cleanup()

    def _send_ack(self, original_type, original_service_id):
        m = self.module
        case = tempfile.TemporaryDirectory(prefix="u08-case-")
        try:
            db = str(Path(case.name) / "outbox.sqlite3")
            m.CHAT_DEDUP_DB = db
            m.PEER_NODE_ID = "u08-server2"
            m.RESCUE_SECRET = "u08-secret"
            m._V2_RECOVERY_RETRY_LOCK = threading.Lock()
            m._V2_RECOVERY_WAKE_EVENT = threading.Event()
            peer_id = "u08-peer-" + original_type
            endpoint = ("127.0.0.1", 8887)
            message_id = "u08-message-" + original_type
            self.assertTrue(core.ensure_outbox_retry_schema(db))
            self.assertTrue(core.record_peer(
                db, "server2", peer_id, original_type, original_service_id,
                endpoint[0], endpoint[1], status="active"))
            self.assertTrue(core.persist_outgoing_message(
                db, "server2", m.PEER_NODE_ID, message_id, "ack identity test",
                [peer_id], int(time.time() * 1000)))
            envelope = {
                "type": "chat.ack",
                "sender_peer_id": peer_id,
                "sender_peer_type": original_type,
                "service_id": original_service_id,
                "target_peer_id": m.PEER_NODE_ID,
                "message_id": message_id,
                "status": "stored",
            }
            with mock.patch.object(m, "_remove_chat_fallback_for_message"):
                m._handle_authenticated_v2_packet(envelope, object(), endpoint)
            conn = sqlite3.connect(db)
            try:
                row = conn.execute(
                    "SELECT peer_type,service_id FROM lan_peers "
                    "WHERE receiver_scope='server2' AND peer_id=?", (peer_id,)
                ).fetchone()
            finally:
                conn.close()
            return row
        finally:
            case.cleanup()

    def test_non_android_active_peer_ack_is_rewritten_as_android(self):
        row = self._send_ack("rescue2", "rescue2-pc-service")
        self.assertEqual(row, ("android", "android-main"))

    def test_android_active_peer_ack_keeps_android_identity(self):
        row = self._send_ack("android", "android-main")
        self.assertEqual(row, ("android", "android-main"))


if __name__ == "__main__":
    unittest.main()
