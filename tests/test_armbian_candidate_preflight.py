"""Read-only Armbian candidate preflight tests."""
import socket
import tempfile
from pathlib import Path
import unittest

from tools.armbian_candidate_preflight import (
    run_preflight, validate_layout, validate_ports,
)


class ArmbianCandidatePreflightTests(unittest.TestCase):
    def _fixture(self, root):
        protected = root / "production"
        code = root / "candidate" / "code"
        data = root / "candidate" / "data"
        protected.mkdir()
        code.mkdir(parents=True)
        data.mkdir(parents=True)
        for name in ("server2.py", "lan_p2p_core.py",
                     "lan_p2p_network_paths.py", "requirements-lan-p2p.txt"):
            (code / name).write_text("# fixture\n", encoding="utf-8")
        return protected, code, data

    def test_layout_separates_code_and_data_and_preserves_expected_paths(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            protected, code, data = self._fixture(root)
            result = validate_layout(code, data, protected)
            self.assertEqual(result["chat_dedup_db"], str(code / "chat_dedup.sqlite3"))
            self.assertEqual(result["track_history_db"], str(data / "track_history.db"))
            self.assertEqual(result["uploads_dir"], str(data / "uploads"))

    def test_rejects_code_or_data_under_production_root(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            protected = root / "production"
            protected.mkdir()
            code = protected / "candidate"
            data = root / "data"
            code.mkdir()
            data.mkdir()
            for name in ("server2.py", "lan_p2p_core.py",
                         "lan_p2p_network_paths.py", "requirements-lan-p2p.txt"):
                (code / name).write_text("# fixture\n", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "protected production root"):
                validate_layout(code, data, protected)

    def test_rejects_overlapping_code_and_data_directories(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            protected, code, data = self._fixture(root)
            nested = code / "nested"
            nested.mkdir()
            with self.assertRaisesRegex(ValueError, "non-overlapping"):
                validate_layout(code, nested, protected)

    def test_rejects_missing_runtime_file(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            protected, code, data = self._fixture(root)
            (code / "lan_p2p_core.py").unlink()
            with self.assertRaisesRegex(ValueError, "missing runtime files"):
                validate_layout(code, data, protected)

    def test_rejects_equal_http_and_health_ports(self):
        with self.assertRaisesRegex(ValueError, "must be different"):
            validate_ports(18080, 18080, 18887)

    def test_rejects_port_already_in_use(self):
        def free_port(kind):
            typ = socket.SOCK_STREAM if kind == "tcp" else socket.SOCK_DGRAM
            with socket.socket(socket.AF_INET, typ) as sock:
                sock.bind(("0.0.0.0", 0))
                return sock.getsockname()[1]
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as occupied:
            occupied.bind(("0.0.0.0", 0))
            occupied.listen(1)
            port = occupied.getsockname()[1]
            health, udp = free_port("tcp"), free_port("udp")
            while health == port:
                health = free_port("tcp")
            with self.assertRaisesRegex(ValueError, "unavailable"):
                validate_ports(port, health, udp)

    def test_preflight_is_read_only_and_reports_no_start(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            protected, code, data = self._fixture(root)
            # Use distinct dynamically allocated ports; preflight releases each.
            def free_port(kind):
                typ = socket.SOCK_STREAM if kind == "tcp" else socket.SOCK_DGRAM
                with socket.socket(socket.AF_INET, typ) as sock:
                    sock.bind(("0.0.0.0", 0))
                    return sock.getsockname()[1]
            http, health, udp = free_port("tcp"), free_port("tcp"), free_port("udp")
            while health == http:
                health = free_port("tcp")
            result = run_preflight(code, data, http, health, udp, protected)
            self.assertEqual(result["status"], "PASS")
            self.assertEqual(result["side_effects"],
                             "none; ports were bound briefly and released")
            self.assertFalse((data / "track_history.db").exists())
            self.assertFalse((data / "uploads").exists())
            self.assertFalse((code / "chat_dedup.sqlite3").exists())


if __name__ == "__main__":
    unittest.main()
