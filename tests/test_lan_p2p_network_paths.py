import select
import socket
import sys
import unittest
from types import SimpleNamespace
from unittest.mock import patch

from lan_p2p_network_paths import (
    IPv4InterfacePath,
    PathMetadataUnavailable,
    directed_broadcast_addresses,
    enable_packet_info,
    enumerate_ipv4_paths,
    recv_datagram_with_path,
    resolve_linux_ingress_path,
    resolve_windows_ingress_path,
    send_datagram_on_path,
)


def _recv_datagram_with_path_when_readable(sock, *, timeout, paths):
    """Bound the wait before entering the platform-specific receive adapter."""
    readable, _writable, exceptional = select.select([sock], [], [sock], timeout)
    if exceptional:
        raise AssertionError("UDP receiver entered an exceptional state")
    if not readable:
        raise AssertionError(
            "UDP datagram was not readable within {:.3f}s".format(timeout))
    return recv_datagram_with_path(sock, 4096, paths=paths)


class LanNetworkPathEnumerationTests(unittest.TestCase):
    def fake_psutil(self, entries, stats=None):
        return SimpleNamespace(
            net_if_stats=lambda: stats or {name: SimpleNamespace(isup=True) for name in entries},
            net_if_addrs=lambda: entries,
        )

    def test_enumerates_multiple_offline_private_subnets_without_external_probe(self):
        psutil = self.fake_psutil({
            "eth0": [SimpleNamespace(family=2, address="192.168.20.4",
                netmask="255.255.255.0", broadcast="192.168.20.255")],
            "wlan0": [SimpleNamespace(family=2, address="10.42.0.1",
                netmask="255.255.0.0", broadcast="10.42.255.255")],
        })
        paths = enumerate_ipv4_paths(psutil)
        self.assertEqual(("eth0", "wlan0"), tuple(p.interface_name for p in paths))
        self.assertEqual(("10.42.255.255", "192.168.20.255"),
            directed_broadcast_addresses(paths))

    def test_filters_loopback_link_local_and_invalid_addresses(self):
        psutil = self.fake_psutil({
            "lo": [SimpleNamespace(family=2, address="127.0.0.1",
                netmask="255.0.0.0", broadcast="127.255.255.255")],
            "bad": [SimpleNamespace(family=2, address="169.254.1.2",
                netmask="255.255.0.0", broadcast="169.254.255.255")],
            "invalid": [SimpleNamespace(family=2, address="not-an-ip",
                netmask="255.255.255.0", broadcast=None)],
        })
        self.assertEqual((), enumerate_ipv4_paths(psutil))

    def test_ignores_down_interfaces_and_missing_broadcast(self):
        psutil = self.fake_psutil({
            "down": [SimpleNamespace(family=2, address="192.168.1.2",
                netmask="255.255.255.0", broadcast="192.168.1.255")],
            "p2p": [SimpleNamespace(family=2, address="10.0.0.2",
                netmask="255.255.255.252", broadcast=None)],
        }, stats={"down": SimpleNamespace(isup=False), "p2p": SimpleNamespace(isup=True)})
        paths = enumerate_ipv4_paths(psutil)
        self.assertEqual(("p2p",), tuple(p.interface_name for p in paths))
        self.assertEqual((), directed_broadcast_addresses(paths))

    def test_missing_psutil_fails_closed_with_distinct_diagnostic(self):
        import builtins
        original_import = builtins.__import__
        def import_without_psutil(name, *args, **kwargs):
            if name == "psutil":
                raise ImportError("psutil deliberately unavailable")
            return original_import(name, *args, **kwargs)
        events = []
        with patch("builtins.__import__", side_effect=import_without_psutil):
            self.assertEqual((), enumerate_ipv4_paths(
                diagnostics=lambda reason, **fields: events.append((reason, fields))))
        self.assertEqual("psutil_missing", events[0][0])

    def test_interface_query_exception_is_distinct_from_empty_interfaces(self):
        broken = SimpleNamespace(
            net_if_stats=lambda: (_ for _ in ()).throw(RuntimeError("query failed")),
            net_if_addrs=lambda: {})
        events = []
        self.assertEqual((), enumerate_ipv4_paths(
            broken, diagnostics=lambda reason, **fields: events.append((reason, fields))))
        self.assertEqual("interface_query_failed", events[0][0])

    def test_valid_empty_interface_set_has_no_usable_path_diagnostic(self):
        events = []
        empty = SimpleNamespace(net_if_stats=lambda: {}, net_if_addrs=lambda: {})
        self.assertEqual((), enumerate_ipv4_paths(
            empty, diagnostics=lambda reason, **fields: events.append((reason, fields))))
        self.assertEqual("no_usable_ipv4_interfaces", events[0][0])


class LanPeerPathIdentityTests(unittest.TestCase):
    def test_udp_receive_wait_helper_fails_within_deadline_when_no_datagram_arrives(self):
        receiver = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            receiver.bind(("127.0.0.1", 0))
            with self.assertRaisesRegex(AssertionError, "not readable within"):
                _recv_datagram_with_path_when_readable(
                    receiver, timeout=0.05, paths=())
        finally:
            receiver.close()

    def setUp(self):
        self.path_a = IPv4InterfacePath(
            "eth-test-a", "192.168.10.2", 24, "192.168.10.255", 7)
        self.path_b = IPv4InterfacePath(
            "eth-test-b", "192.168.20.2", 24, "192.168.20.255", 8)

    def test_interface_enumeration_records_interface_index(self):
        fake_psutil = SimpleNamespace(
            net_if_stats=lambda: {"eth-test-a": SimpleNamespace(isup=True)},
            net_if_addrs=lambda: {"eth-test-a": [SimpleNamespace(
                family=socket.AF_INET, address="192.168.10.2",
                netmask="255.255.255.0", broadcast="192.168.10.255")]},
        )
        with patch("lan_p2p_network_paths.socket.if_nametoindex", return_value=7):
            paths = enumerate_ipv4_paths(fake_psutil)
        self.assertEqual(1, len(paths))
        self.assertEqual(7, paths[0].interface_index)
        self.assertEqual(64, len(paths[0].path_fingerprint))

    def test_zero_interface_index_never_resolves_a_path(self):
        zero_path = IPv4InterfacePath("eth-zero", "192.168.10.2", 24,
                                      "192.168.10.255", 0)
        self.assertIsNone(resolve_linux_ingress_path(0, "192.168.10.2", paths=(zero_path,)))
        self.assertIsNone(resolve_windows_ingress_path(0, "192.168.10.2", paths=(zero_path,)))

    def test_linux_ingress_requires_exact_interface_and_local_address(self):
        resolved = resolve_linux_ingress_path(
            7, "192.168.10.2", "192.168.10.255", (self.path_a, self.path_b))
        self.assertEqual(self.path_a.path_fingerprint, resolved.path_fingerprint)
        self.assertIsNone(resolve_linux_ingress_path(
            7, "192.168.10.99", "192.168.10.255", (self.path_a, self.path_b)))
        self.assertIsNone(resolve_linux_ingress_path(
            99, "192.168.10.2", "192.168.10.255", (self.path_a, self.path_b)))

    def test_receive_reports_truncated_and_missing_linux_packet_info(self):
        class FakeSocket:
            def __init__(self, flags, ancillary):
                self.flags, self.ancillary = flags, ancillary
            def recvmsg(self, *_args):
                return b"packet", self.ancillary, self.flags, ("192.0.2.10", 4000)
        events = []
        with (
            patch("lan_p2p_network_paths.sys.platform", "linux"),
            patch("lan_p2p_network_paths.socket.CMSG_SPACE", return_value=12, create=True),
            patch("lan_p2p_network_paths.socket.MSG_CTRUNC", 8, create=True),
        ):
            _data, _addr, path = recv_datagram_with_path(
                FakeSocket(getattr(socket, "MSG_CTRUNC", 8), ()),
                diagnostics=lambda reason, **fields: events.append(reason))
            self.assertIsNone(path)
            self.assertEqual("packet_info_truncated", events[-1])
            _data, _addr, path = recv_datagram_with_path(
                FakeSocket(0, ()), diagnostics=lambda reason, **fields: events.append(reason))
            self.assertIsNone(path)
            self.assertEqual("packet_info_missing", events[-1])

    def test_each_datagram_resolves_against_current_interface_set(self):
        import struct
        path_b = IPv4InterfacePath("eth-test-b", "192.168.20.2", 24,
                                   "192.168.20.255", 8)
        class FakeSocket:
            def __init__(self):
                self.calls = 0
            def recvmsg(self, *_args):
                self.calls += 1
                local = "192.168.10.2" if self.calls == 1 else "192.168.20.2"
                index = 7 if self.calls == 1 else 8
                ancillary = [(socket.IPPROTO_IP, getattr(socket, "IP_PKTINFO", 8),
                              struct.pack("=I4s4s", index, socket.inet_aton(local),
                                          socket.inet_aton(local)))]
                return b"packet", ancillary, 0, ("192.0.2.10", 4000)
        fake_socket = FakeSocket()
        with (
            patch("lan_p2p_network_paths.sys.platform", "linux"),
            patch("lan_p2p_network_paths.socket.CMSG_SPACE", return_value=12, create=True),
            patch("lan_p2p_network_paths.enumerate_ipv4_paths",
                  side_effect=[(self.path_a,), (path_b,)]) as enumerate_paths,
        ):
            first = recv_datagram_with_path(fake_socket, paths=None)[2]
            second = recv_datagram_with_path(fake_socket, paths=None)[2]
        self.assertEqual(self.path_a.path_fingerprint, first.path_fingerprint)
        self.assertEqual(path_b.path_fingerprint, second.path_fingerprint)
        self.assertEqual(2, enumerate_paths.call_count)

    def test_windows_ingress_reports_destination_mismatch(self):
        events = []
        class FakeAdapter:
            def recvfrom_with_info(self, _max_bytes):
                return b"packet", ("192.0.2.10", 4000), (7, "192.168.10.99")
        with (
            patch("lan_p2p_network_paths.sys.platform", "win32"),
            patch("lan_p2p_network_paths._windows_adapter", return_value=FakeAdapter()),
            patch("lan_p2p_network_paths.enumerate_ipv4_paths", return_value=(self.path_a,)),
        ):
            _data, _addr, path = recv_datagram_with_path(
                object(), diagnostics=lambda reason, **fields: events.append(reason))
        self.assertIsNone(path)
        self.assertEqual(["ingress_path_unresolved"], events)

    def test_windows_ingress_resolves_unicast_and_directed_broadcast(self):
        unicast = resolve_windows_ingress_path(
            7, "192.168.10.2", (self.path_a, self.path_b))
        broadcast = resolve_windows_ingress_path(
            7, "192.168.10.255", (self.path_a, self.path_b))
        self.assertEqual(self.path_a.path_fingerprint, unicast.path_fingerprint)
        self.assertEqual(self.path_a.path_fingerprint, broadcast.path_fingerprint)

    def test_windows_limited_broadcast_fails_closed_when_ambiguous(self):
        one = resolve_windows_ingress_path(7, "255.255.255.255", (self.path_a,))
        self.assertEqual(self.path_a.path_fingerprint, one.path_fingerprint)
        second = IPv4InterfacePath(
            "eth-test-a", "192.168.10.3", 24, "192.168.10.255", 7)
        self.assertIsNone(resolve_windows_ingress_path(
            7, "255.255.255.255", (self.path_a, second)))

    def test_missing_socket_or_path_cannot_be_sent(self):
        with self.assertRaises(PathMetadataUnavailable):
            send_datagram_on_path(None, b"x", ("192.168.10.9", 8888), self.path_a)

    @unittest.skipUnless(sys.platform.startswith("linux") or sys.platform == "win32",
                         "packet-info integration is supported on Linux and Windows")
    def test_udp_loopback_receive_and_send_preserve_exact_path(self):
        interfaces = dict(socket.if_nameindex())
        loopback_index = None
        for index, name in interfaces.items():
            lowered = name.lower()
            if (name == "lo" or "loopback" in lowered):
                loopback_index = index
                break
        if loopback_index is None and sys.platform == "win32":
            try:
                candidate_name = socket.if_indextoname(1)
                if "loopback" in candidate_name.lower():
                    loopback_index = 1
            except (AttributeError, OSError, ValueError):
                pass
        if loopback_index is None:
            self.skipTest("OS did not expose a named IPv4 loopback interface")
        loopback_name = socket.if_indextoname(loopback_index)
        loopback = IPv4InterfacePath(
            loopback_name, "127.0.0.1", 8, None, loopback_index)
        receiver = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            receiver.bind(("127.0.0.1", 0))
            sender.bind(("127.0.0.1", 0))
            receiver.settimeout(3)
            self.assertTrue(enable_packet_info(receiver))
            self.assertTrue(enable_packet_info(sender))
            send_datagram_on_path(
                sender, b"path-bound-udp", receiver.getsockname(), loopback)
            payload, remote, ingress = _recv_datagram_with_path_when_readable(
                receiver, timeout=3.0, paths=(loopback,))
            self.assertEqual(b"path-bound-udp", payload)
            self.assertEqual("127.0.0.1", remote[0])
            self.assertIsNotNone(ingress)
            self.assertEqual(loopback.path_fingerprint, ingress.path_fingerprint)
        finally:
            receiver.close()
            sender.close()

    @unittest.skipUnless(sys.platform == "win32", "Windows wildcard UDP packet-info smoke test")
    def test_windows_wildcard_udp_receive_with_listener_socket_options(self):
        interfaces = dict(socket.if_nameindex())
        loopback_index = next(
            (index for index, name in interfaces.items()
             if "loopback" in name.casefold()), None)
        if loopback_index is None:
            self.skipTest("Windows loopback interface is unavailable")
        loopback_name = socket.if_indextoname(loopback_index)
        loopback = IPv4InterfacePath(
            loopback_name, "127.0.0.1", 8, "127.255.255.255", loopback_index)
        receiver = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            receiver.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            receiver.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
            receiver.bind(("0.0.0.0", 0))
            receiver.settimeout(3)
            sender.bind(("127.0.0.1", 0))
            self.assertTrue(enable_packet_info(receiver))
            self.assertTrue(enable_packet_info(sender))
            send_datagram_on_path(
                sender, b"wildcard-path-bound-udp",
                ("127.0.0.1", receiver.getsockname()[1]), loopback)
            payload, remote, ingress = _recv_datagram_with_path_when_readable(
                receiver, timeout=3.0, paths=(loopback,))
            self.assertEqual(b"wildcard-path-bound-udp", payload)
            self.assertEqual("127.0.0.1", remote[0])
            self.assertIsNotNone(ingress)
            self.assertEqual(loopback.path_fingerprint, ingress.path_fingerprint)
        finally:
            receiver.close()
            sender.close()


if __name__ == "__main__":
    unittest.main()
