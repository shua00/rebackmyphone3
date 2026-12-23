"""Focused tests for stable fragment rejection diagnostics; no protocol policy changes."""
import base64
import tempfile
import unittest
from unittest.mock import patch


class LanP2pFragmentDiagnosticReasonTests(unittest.TestCase):
    def test_rejection_reason_classifies_metadata_encoding_and_length(self):
        from lan_p2p_core import fragment_chat_message, chat_fragment_rejection_reason
        packet = fragment_chat_message("reason-test", "peer-b", "x" * 301)[0]
        self.assertIsNone(chat_fragment_rejection_reason(packet))
        self.assertEqual("invalid_metadata", chat_fragment_rejection_reason(
            dict(packet, fragment_index=-1)))
        self.assertEqual("invalid_fragment_encoding", chat_fragment_rejection_reason(
            dict(packet, fragment_data="%%%")))
        self.assertEqual("invalid_fragment_length", chat_fragment_rejection_reason(
            dict(packet, fragment_data=base64.b64encode(b"x").decode("ascii"))))

    def test_storage_rejection_callback_reports_stable_reasons(self):
        from lan_p2p_core import fragment_chat_message, store_incoming_chat_fragment
        with tempfile.TemporaryDirectory() as directory:
            db = directory + "/fragment-reasons.sqlite3"
            reasons = []
            fragments = fragment_chat_message("storage-reasons", "peer-b", "a" * 600)
            self.assertEqual("stored", store_incoming_chat_fragment(
                db, "rescue2", "peer-b", fragments[0], now_ms=1000))
            metadata_conflict = dict(fragments[1], sha256="0" * 64)
            self.assertEqual("rejected", store_incoming_chat_fragment(
                db, "rescue2", "peer-b", metadata_conflict, now_ms=1001,
                diagnostic_callback=reasons.append))
            self.assertEqual("session_metadata_conflict", reasons.pop())
            content_conflict = dict(
                fragments[0], fragment_data=base64.b64encode(b"b" * 300).decode("ascii"))
            self.assertEqual("rejected", store_incoming_chat_fragment(
                db, "rescue2", "peer-b", content_conflict, now_ms=1002,
                diagnostic_callback=reasons.append))
            self.assertEqual("fragment_content_conflict", reasons.pop())
            with patch("lan_p2p_core.MAX_CHAT_FRAGMENT_SESSIONS", 0):
                self.assertEqual("rejected", store_incoming_chat_fragment(
                    db, "rescue2", "peer-c", fragments[0], now_ms=1003,
                    diagnostic_callback=reasons.append))
            self.assertEqual("session_limit_reached", reasons.pop())
            with patch("lan_p2p_core.MAX_CHAT_FRAGMENT_CACHE_CHARS", 0):
                self.assertEqual("rejected", store_incoming_chat_fragment(
                    db, "rescue2", "peer-c", fragments[0], now_ms=1004,
                    diagnostic_callback=reasons.append))
            self.assertEqual("cache_limit_reached", reasons.pop())
            self.assertEqual([], reasons)


if __name__ == "__main__":
    unittest.main()
