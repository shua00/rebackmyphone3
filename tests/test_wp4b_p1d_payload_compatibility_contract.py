"""P1-D source-contract tests for legacy UDP/HTTP payload compatibility.

These tests intentionally inspect source rather than execute UDP listener branches:
the UDP parser is inline in the listener receive loop, and this batch forbids
opening sockets or starting listener workers. HTTP behavior is exercised separately
by TrackingServiceP1DPayloadCompatibilityTest on the Robolectric path.
"""
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
ANDROID = (ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
    encoding="utf-8"
)
SERVER = (ROOT / "server2.py").read_text(encoding="utf-8")


def between(source, start, end):
    start_at = source.index(start)
    end_at = source.index(end, start_at)
    return source[start_at:end_at]


class P1DPayloadCompatibilityContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.udp = between(
            ANDROID,
            'if (message.startsWith("FIND_ME_SERVER:"))',
            'long udpDispatchCostMs',
        )
        cls.http = between(
            ANDROID,
            "private boolean dispatchHttpCommand(",
            "private void scheduleFastPoll(",
        )
        cls.queue = between(SERVER, "def enqueue_command(", "\ndef process_executed_commands")
        cls.control = between(
            SERVER,
            'elif "POST /api/control" in header_text:',
            'if action == "companion_on":',
        )
        cls.dedup = between(
            ANDROID,
            "private String buildDedupKey(String cmdType, String payload, String cmdId)",
            "/**\n     * Retained legacy local chat presentation helper.",
        )

    def test_udp_sms_cloud_and_elder_mode_trim_but_http_does_not(self):
        self.assertIn('String newNum = parts[2].trim();', self.udp)
        self.assertIn('boolean enable = "1".equals(parts[2].trim());', self.udp)
        self.assertIn('String v = parts[2].trim();', self.udp)
        self.assertIn('putString("emergency_sms_number", payload)', self.http)
        self.assertIn('"1".equals(payload)', self.http)
        self.assertIn('"true".equalsIgnoreCase(payload)', self.http)
        http_sms_cloud = between(self.http, 'case "set_sms_num":', 'case "upload_log":')
        http_elder = between(self.http, 'case "elder_mode":', 'case "companion_on":')
        self.assertNotIn("payload.trim()", http_sms_cloud)
        self.assertNotIn("payload.trim()", http_elder)

    def test_udp_custom_message_trims_before_dedup_but_http_uses_raw_payload(self):
        self.assertIn("String content = floatParts[2].trim();", self.udp)
        self.assertIn('buildDedupKey("custom_msg", content, null)', self.udp)
        self.assertIn('if (payload != null && !payload.isEmpty()) showFloatingMessage(payload);',
                      self.http)
        self.assertIn('return cmdType + "|" + (payload == null ? "" : payload);', self.dedup)

    def test_udp_and_http_clear_operations_target_distinct_local_stores(self):
        self.assertIn("clearMessageHistory();", self.udp)
        self.assertIn('putString("chat_history", "")', self.udp)
        self.assertIn("clearMessageHistory();", self.http)
        self.assertIn('putString("chat_history", "")', self.http)

    def test_udp_server_url_branch_runs_follow_up_even_after_save_helper_can_reject(self):
        server_branch = between(
            self.udp,
            'if (message.startsWith("FIND_ME_SERVER:"))',
            'else if (message.startsWith("FIND_ME_CONFIG:"))',
        )
        self.assertIn("saveNewServerUrl(newUrl);", server_branch)
        self.assertIn("consecutiveFailures = 0;", server_branch)
        self.assertIn("sendReport(true, true);", server_branch)
        self.assertIn("break;", server_branch)
        http_server = between(self.http, 'case "change_server":', 'case "change_config":')
        self.assertIn("if (!isValidUrl(payload)) return false;", http_server)

    def test_udp_config_branch_calls_handler_without_http_outer_validation(self):
        config_branch = between(
            self.udp,
            'else if (message.startsWith("FIND_ME_CONFIG:"))',
            'else if (message.startsWith("FIND_ME_REPORT:"))',
        )
        self.assertIn("handleUpdateConfigUrl(parts[2].trim())", config_branch)
        http_config = between(self.http, 'case "change_config":', 'case "clear_history":')
        self.assertIn("if (!isValidUrl(payload)) return false;", http_config)

    def test_udp_and_http_lock_operations_are_absolute_but_udp_markers_are_written(self):
        self.assertIn("setChatLocked(false);", self.udp)
        self.assertIn("setChatLocked(true);", self.udp)
        self.assertIn('recentExecutions.put("unlock_chat"', self.udp)
        self.assertIn('recentExecutions.put("lock_chat"', self.udp)
        self.assertIn("setChatLocked(true);", self.http)
        self.assertIn("setChatLocked(false);", self.http)

    def test_server_queue_normalizes_only_none_and_control_queues_before_udp_signal(self):
        self.assertIn('payload_str = payload if payload is not None else ""', self.queue)
        self.assertIn('"payload": payload_str', self.queue)
        self.assertIn('payload = cmd_data.get("payload", "")', self.control)
        self.assertIn("enqueue_command(dev_id, action, payload)", self.control)
        self.assertIn("sent_pkts += send_func(cmd_prefix", self.control)


if __name__ == "__main__":
    unittest.main()
