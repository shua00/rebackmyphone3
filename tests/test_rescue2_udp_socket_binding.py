"""Windows single-owner UDP listener socket policy tests."""
import socket
import subprocess
import sys
import unittest
from unittest.mock import patch

import rescue2


class Rescue2UdpSocketBindingTests(unittest.TestCase):
    def test_windows_policy_sets_exclusive_before_broadcast_and_never_reuseaddr(self):
        calls = []
        class FakeSocket:
            def setsockopt(self, *args):
                calls.append(args)
        with patch.object(socket, "SO_EXCLUSIVEADDRUSE", 0x100, create=True):
            policy = rescue2._configure_udp_listener_socket(FakeSocket(), platform="win32")
        self.assertEqual("windows_exclusive", policy)
        self.assertEqual([
            (socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1),
            (socket.SOL_SOCKET, socket.SO_BROADCAST, 1),
        ], calls)

    def test_windows_policy_fails_closed_when_exclusive_option_is_unavailable(self):
        calls = []
        class FakeSocket:
            def setsockopt(self, *args):
                calls.append(args)
        with patch.object(socket, "SO_EXCLUSIVEADDRUSE", None, create=True):
            with self.assertRaisesRegex(OSError, "refusing shared UDP bind"):
                rescue2._configure_udp_listener_socket(FakeSocket(), platform="win32")
        self.assertEqual([], calls)

    def test_non_windows_policy_preserves_reuseaddr(self):
        calls = []
        class FakeSocket:
            def setsockopt(self, *args):
                calls.append(args)
        policy = rescue2._configure_udp_listener_socket(FakeSocket(), platform="linux")
        self.assertEqual("reuseaddr", policy)
        self.assertEqual([
            (socket.SOL_SOCKET, socket.SO_REUSEADDR, 1),
            (socket.SOL_SOCKET, socket.SO_BROADCAST, 1),
        ], calls)

    @unittest.skipUnless(sys.platform == "win32", "Windows exclusive bind integration test")
    def test_second_process_cannot_bind_listener_port_owned_exclusively(self):
        listener = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            rescue2._configure_udp_listener_socket(listener, platform="win32")
            listener.bind(("0.0.0.0", 0))
            port = listener.getsockname()[1]
            child = (
                "import socket,sys; s=socket.socket(socket.AF_INET,socket.SOCK_DGRAM); "
                "s.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1); "
                "s.bind(('0.0.0.0',int(sys.argv[1])))"
            )
            result = subprocess.run([sys.executable, "-c", child, str(port)],
                                    capture_output=True, text=True, timeout=10)
            self.assertNotEqual(0, result.returncode,
                                "a second process unexpectedly shared the exclusive UDP port")
        finally:
            listener.close()


if __name__ == "__main__":
    unittest.main()
