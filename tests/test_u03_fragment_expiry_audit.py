"""U-03 reproduction: Python completion probe after 30-minute receiver-session expiry."""
import importlib.util
import os
from pathlib import Path
import shutil
import socket
import sqlite3
import sys
import tempfile
import threading
import time
import unittest

import lan_p2p_core as core


ROOT = Path(__file__).resolve().parents[1]
SECRET = "u03-fragment-expiry-secret"


def _import_server2(source_path, module_name):
    spec = importlib.util.spec_from_file_location(module_name, source_path)
    if spec is None or spec.loader is None:
        raise RuntimeError("cannot load isolated server2")
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


class _DropFinalAckRelay:
    """Deliver real fragment ACK datagrams but deliberately drop final chat.ack."""
    def __init__(self, receiver_socket):
        self.receiver_socket = receiver_socket
        self.final_acks = []

    def sendto(self, raw, address):
        packet = core.decode_packet(raw, SECRET)
        if packet.get("type") == "chat.ack":
            self.final_acks.append(packet)
            return len(raw)
        return self.receiver_socket.sendto(raw, address)


class U03FragmentExpiryAuditTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls._module_root = tempfile.TemporaryDirectory(prefix="u03-server-import-")
        root = Path(cls._module_root.name)
        receiver_copy = root / "server2-receiver.py"
        sender_copy = root / "server2-sender.py"
        shutil.copy2(ROOT / "server2.py", receiver_copy)
        shutil.copy2(ROOT / "server2.py", sender_copy)
        sys.path.insert(0, str(ROOT))
        env_names = (
            "DF_CHAT_DB_PATH", "DF_CHAT_DIAG_LOG_PATH", "DF_CHAT_MODE",
            "DF_RESCUE_DB_PATH", "DF_RESCUE_DIAG_LOG_PATH",
            "DF_SERVER2_DIAG_LOG_PATH",
        )
        previous = {key: os.environ.get(key) for key in env_names}
        try:
            os.environ.update({
                "DF_CHAT_DB_PATH": str(root / "chat-import.sqlite3"),
                "DF_CHAT_DIAG_LOG_PATH": str(root / "chat-import.log"),
                "DF_CHAT_MODE": "standalone",
                "DF_RESCUE_DB_PATH": str(root / "rescue-import.sqlite3"),
                "DF_RESCUE_DIAG_LOG_PATH": str(root / "rescue-import.log"),
                "DF_SERVER2_DIAG_LOG_PATH": str(root / "server2-import.log"),
            })
            cls.server2 = _import_server2(receiver_copy, "u03_receiver_server2")
            cls.sender_service = _import_server2(sender_copy, "u03_sender_server2")
        finally:
            for key, value in previous.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    @classmethod
    def tearDownClass(cls):
        sys.path = [entry for entry in sys.path if entry != str(ROOT)]
        for module in (cls.server2, cls.sender_service):
            logger = getattr(module, "SERVER2_DIAG_LOGGER", None)
            if logger is not None:
                for handler in list(logger.handlers):
                    logger.removeHandler(handler)
                    handler.close()
        cls._module_root.cleanup()

    def setUp(self):
        self._case_dir = tempfile.TemporaryDirectory(prefix="u03-fragment-case-")
        self.sender_db = str(Path(self._case_dir.name) / "sender.sqlite3")
        self.receiver_db = str(Path(self._case_dir.name) / "receiver.sqlite3")
        self.sender_id = "u03-sender-server2"
        self.receiver_id = "u03-receiver-peer"
        self.message_id = "u03-message-expiry-1"
        self.created_at_ms = 123456789
        self.body = "U03 long-message recovery🙂 " * 190
        self.sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.receiver = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.sender.bind(("127.0.0.1", 8887))
        self.receiver.bind(("127.0.0.1", 8888))
        self.sender.settimeout(2.0)
        self.receiver.settimeout(2.0)

        module = self.server2
        module.CHAT_DEDUP_DB = self.receiver_db
        module.CHAT_DEDUP_LOCK = threading.RLock()
        module.PEER_NODE_ID = self.receiver_id
        module.RESCUE_SECRET = SECRET
        module.print_lock = threading.Lock()
        module._diag_event = lambda *args, **kwargs: None
        module.record_peer = lambda *args, **kwargs: True
        module._remove_chat_fallback_for_message = lambda *args, **kwargs: None

        sender_module = self.sender_service
        sender_module.CHAT_DEDUP_DB = self.sender_db
        sender_module.PEER_NODE_ID = self.sender_id
        sender_module.RESCUE_SECRET = SECRET
        sender_module.print_lock = threading.Lock()
        sender_module.UDP_CHAT_SEND_LOCK = threading.Lock()
        sender_module._V2_RECOVERY_RETRY_LOCK = threading.RLock()
        sender_module._V2_RECOVERY_RETRY_PEERS = set()
        sender_module._V2_RECOVERY_INFLIGHT = set()
        sender_module._diag_event = lambda *args, **kwargs: None

        self.relay = _DropFinalAckRelay(self.receiver)

        core.ensure_outbox_retry_schema(self.sender_db)
        core.ensure_outbox_retry_schema(self.receiver_db)
        self.assertTrue(core.record_peer(
            self.sender_db, "server2", self.receiver_id, "android",
            "android-main", "127.0.0.1", 8888, "active"))
        self.fragments = core.fragment_chat_message(
            self.message_id, self.receiver_id, self.body, self.created_at_ms)
        self.assertGreater(len(self.fragments), 8)
        self.assertTrue(core.persist_outgoing_message(
            self.sender_db, "server2", self.sender_id, self.message_id,
            self.body, [self.receiver_id], self.created_at_ms))

    def tearDown(self):
        self.sender.close()
        self.receiver.close()
        self._case_dir.cleanup()

    def _send_window_and_process(self, mark_attempt):
        sent = core.send_outgoing_fragment_window(
            self.sender, self.sender_db, "server2", self.message_id,
            self.receiver_id, self.body, self.created_at_ms,
            ("127.0.0.1", 8888), self.sender_id, "server2",
            self.sender_id, SECRET, mark_attempt=mark_attempt)
        self.assertGreater(sent, 0)
        for _ in range(sent):
            raw, source = self.receiver.recvfrom(1200)
            envelope = core.decode_packet(raw, SECRET)
            self.assertEqual("chat.fragment", envelope["type"])
            self.server2._handle_authenticated_v2_packet(envelope, self.relay, source)
            ack_raw, ack_source = self.sender.recvfrom(1200)
            ack = core.decode_packet(ack_raw, SECRET)
            self.assertEqual("chat.fragment.ack", ack["type"])
            self.assertEqual(envelope["fragment_index"], ack["fragment_index"])
            bitmap = core.record_outgoing_fragment_ack(
                self.sender_db, "server2", self.message_id, self.receiver_id,
                ack["fragment_index"], ack_source[0], int(ack_source[1]))
            self.assertIsNotNone(bitmap)
        return sent

    def _send_completion_probe(self, expect_fragment_ack):
        # The real recovery worker only probes after retry backoff is due.
        # Age the persisted attempt timestamp to model that due-scan admission.
        conn = sqlite3.connect(self.sender_db)
        try:
            conn.execute(
                "UPDATE lan_outbox_targets SET last_attempt_at=? "
                "WHERE message_id=? AND peer_id=?",
                (int(time.time() * 1000) - 120000, self.message_id, self.receiver_id))
            conn.commit()
        finally:
            conn.close()
        self.sender_service._resume_pending_v2_for_peer(
            self.sender, self.receiver_id, ("127.0.0.1", 8888), recovery_event=False)
        raw, source = self.receiver.recvfrom(1200)
        envelope = core.decode_packet(raw, SECRET)
        self.assertEqual("chat.fragment", envelope["type"])
        self.assertEqual(len(self.fragments) - 1, envelope["fragment_index"])
        before_final = len(self.relay.final_acks)
        self.server2._handle_authenticated_v2_packet(envelope, self.relay, source)
        if expect_fragment_ack:
            ack_raw, ack_source = self.sender.recvfrom(1200)
            ack = core.decode_packet(ack_raw, SECRET)
            self.assertEqual("chat.fragment.ack", ack["type"])
            core.record_outgoing_fragment_ack(
                self.sender_db, "server2", self.message_id, self.receiver_id,
                ack["fragment_index"], ack_source[0], int(ack_source[1]))
        self.assertEqual(
            before_final + (0 if expect_fragment_ack else 1),
            len(self.relay.final_acks))
        return envelope

    def test_all_fragment_acks_then_expired_receiver_session_cannot_recover_final_ack(self):
        # Complete every selective-repeat flight. The receiver commits the whole message,
        # but the relay drops its final chat.ack to simulate the one lost delivery ACK.
        first_window = True
        while True:
            self._send_window_and_process(mark_attempt=first_window)
            first_window = False
            bitmap = core.load_outgoing_fragment_ack_bitmap(
                self.sender_db, self.message_id, self.receiver_id)
            self.assertIsNotNone(bitmap)
            if bitmap == "1" * len(self.fragments):
                break

        conn = sqlite3.connect(self.receiver_db)
        try:
            inbox = conn.execute(
                "SELECT content FROM received_chat_messages "
                "WHERE receiver_scope='server2' AND sender=? AND message_key=?",
                (self.sender_id, self.message_id)).fetchone()
            self.assertIsNotNone(inbox, "receiver must have durably committed the body")
            self.assertEqual(self.body, inbox[0])
        finally:
            conn.close()
        self.assertEqual(1, len(self.relay.final_acks),
                         "initial final chat.ack was generated but deliberately dropped")

        # Positive control: while the complete 30-minute fragment tombstone still exists,
        # the real server2 recovery worker sends the final-fragment probe and the receiver
        # re-emits chat.ack.
        self._send_completion_probe(expect_fragment_ack=False)
        self.assertEqual(2, len(self.relay.final_acks))

        # Simulate 30-minute expiry deterministically without sleeping. The receiver's
        # production handler will perform the normal expiry cleanup on the next fragment.
        conn = sqlite3.connect(self.receiver_db)
        try:
            changed = conn.execute(
                "UPDATE lan_chat_fragment_sessions SET expires_at_ms=? "
                "WHERE receiver_scope='server2' AND sender_peer_id=? AND message_id=?",
                (int(time.time() * 1000) - 1, self.sender_id, self.message_id)).rowcount
            conn.commit()
            self.assertEqual(1, changed)
        finally:
            conn.close()

        # After expiry, the same production server2 recovery worker still sends only the tail.
        # The Python receiver starts a fresh partial session with that one fragment,
        # emits only fragment.ack, and never reaches whole-message reassembly/final ACK.
        self._send_completion_probe(expect_fragment_ack=True)
        self.assertEqual(2, len(self.relay.final_acks))
        self._send_completion_probe(expect_fragment_ack=True)
        self.assertEqual(2, len(self.relay.final_acks))

        bitmap = core.load_outgoing_fragment_ack_bitmap(
            self.sender_db, self.message_id, self.receiver_id)
        self.assertEqual("1" * len(self.fragments), bitmap)
        conn = sqlite3.connect(self.sender_db)
        try:
            target = conn.execute(
                "SELECT status,fragment_ack_bitmap FROM lan_outbox_targets "
                "WHERE message_id=? AND peer_id=?",
                (self.message_id, self.receiver_id)).fetchone()
        finally:
            conn.close()
        self.assertEqual("sent", target[0])
        self.assertEqual("1" * len(self.fragments), target[1])

        conn = sqlite3.connect(self.receiver_db)
        try:
            partial = conn.execute(
                "SELECT COUNT(*) FROM lan_chat_fragments "
                "WHERE receiver_scope='server2' AND sender_peer_id=? AND message_id=?",
                (self.sender_id, self.message_id)).fetchone()[0]
            inbox = conn.execute(
                "SELECT COUNT(*) FROM received_chat_messages "
                "WHERE receiver_scope='server2' AND sender=? AND message_key=?",
                (self.sender_id, self.message_id)).fetchone()[0]
        finally:
            conn.close()
        self.assertEqual(1, partial, "post-expiry session contains only the probed tail")
        self.assertEqual(1, inbox, "original durable inbox message remains present")


if __name__ == "__main__":
    unittest.main()
