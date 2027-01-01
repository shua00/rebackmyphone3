"""Local IPv4 Path identity and path-bound UDP I/O for LAN P2P.

Path identity is derived from OS packet metadata (interface index + local address),
never from the remote source IP or a guessed subnet. Linux uses IP_PKTINFO with
recvmsg/sendmsg. Windows uses IP_PKTINFO with WSARecvMsg/WSASendMsg.
Unsupported or ambiguous metadata fails closed for route-authorized unicast.
"""
from __future__ import annotations

from dataclasses import dataclass
import hashlib
import ipaddress
import socket
import struct
import sys
import threading
import weakref
from typing import Iterable


class PathMetadataUnavailable(OSError):
    """The OS did not provide enough trustworthy information to identify a local Path."""


def _emit_path_diagnostic(callback, reason: str, **fields) -> None:
    """Emit optional diagnostics without changing fail-closed Path decisions."""
    if callback is None:
        return
    try:
        callback(reason, **fields)
    except Exception:
        pass


def _path_fingerprint(interface_name: str, address: str, prefix_length: int) -> str:
    normalized = (str(interface_name).strip(), str(ipaddress.IPv4Address(address)),
                  int(prefix_length))
    material = ("lan-p2p-path-v1\0" + normalized[0] + "\0" + normalized[1]
                + "\0" + str(normalized[2])).encode("utf-8")
    return hashlib.sha256(material).hexdigest()


@dataclass(frozen=True)
class IPv4InterfacePath:
    interface_name: str
    address: str
    prefix_length: int
    broadcast_address: str | None
    interface_index: int = 0

    @property
    def path_fingerprint(self) -> str:
        return _path_fingerprint(self.interface_name, self.address, self.prefix_length)


@dataclass(frozen=True)
class IngressPath:
    """Immutable local interface identity captured for one received UDP datagram."""
    interface_name: str
    interface_index: int
    local_address: str
    prefix_length: int
    destination_address: str
    path_fingerprint: str

    @classmethod
    def from_interface(cls, path: IPv4InterfacePath, destination_address: str = "") -> "IngressPath":
        return cls(path.interface_name, path.interface_index, path.address,
                   path.prefix_length, str(destination_address or path.address),
                   path.path_fingerprint)


def enumerate_ipv4_paths(psutil_module=None, diagnostics=None) -> tuple[IPv4InterfacePath, ...]:
    """Return active usable IPv4 interfaces; report why enumeration is empty."""
    if psutil_module is None:
        try:
            import psutil as psutil_module  # type: ignore[no-redef]
        except ImportError as exc:
            _emit_path_diagnostic(diagnostics, "psutil_missing",
                                  error_type=type(exc).__name__)
            return ()
    try:
        stats = psutil_module.net_if_stats()
        addresses = psutil_module.net_if_addrs()
    except Exception as exc:
        _emit_path_diagnostic(diagnostics, "interface_query_failed",
                              error_type=type(exc).__name__)
        return ()
    result: list[IPv4InterfacePath] = []
    for name in sorted(addresses):
        stat = stats.get(name)
        if stat is None or not getattr(stat, "isup", False):
            continue
        try:
            interface_index = int(socket.if_nametoindex(name))
        except (AttributeError, OSError, ValueError):
            interface_index = 0
        for item in addresses.get(name, ()):
            if getattr(item, "family", None) not in (2, getattr(socket, "AF_INET", 2)):
                continue
            raw_address = getattr(item, "address", None)
            raw_netmask = getattr(item, "netmask", None)
            if not raw_address or not raw_netmask:
                continue
            try:
                address = ipaddress.IPv4Address(raw_address.split("%", 1)[0])
                interface = ipaddress.IPv4Interface(f"{address}/{raw_netmask}")
            except (ipaddress.AddressValueError, ipaddress.NetmaskValueError, ValueError):
                continue
            if (address.is_unspecified or address.is_loopback or address.is_link_local
                    or address.is_multicast or address.is_reserved):
                continue
            prefix = interface.network.prefixlen
            if prefix < 1 or prefix > 32:
                continue
            raw_broadcast = getattr(item, "broadcast", None)
            try:
                broadcast = str(ipaddress.IPv4Address(raw_broadcast)) if raw_broadcast else None
            except ipaddress.AddressValueError:
                broadcast = None
            result.append(IPv4InterfacePath(
                name, str(address), prefix, broadcast, interface_index))
    paths = tuple(result)
    if not paths:
        _emit_path_diagnostic(diagnostics, "no_usable_ipv4_interfaces")
    elif any(path.interface_index <= 0 for path in paths):
        _emit_path_diagnostic(
            diagnostics, "interface_index_unavailable",
            interfaces=",".join(path.interface_name for path in paths
                                if path.interface_index <= 0))
    return paths


def directed_broadcast_addresses(paths: Iterable[IPv4InterfacePath]) -> tuple[str, ...]:
    """Unique explicit interface broadcast addresses; no inferred broadcast values."""
    return tuple(sorted({p.broadcast_address for p in paths if p.broadcast_address}))


def resolve_linux_ingress_path(interface_index: int, local_address: str,
                               destination_address: str = "",
                               paths: Iterable[IPv4InterfacePath] | None = None) -> IngressPath | None:
    """Resolve Linux in_pktinfo (ifindex, ipi_spec_dst, ipi_addr) exactly."""
    try:
        index = int(interface_index)
        local = str(ipaddress.IPv4Address(local_address))
    except (TypeError, ValueError):
        return None
    if index <= 0:
        return None
    candidates = tuple(enumerate_ipv4_paths() if paths is None else paths)
    matches = [p for p in candidates if p.interface_index == index and p.address == local]
    if len(matches) != 1:
        return None
    return IngressPath.from_interface(matches[0], destination_address or local)


def resolve_windows_ingress_path(interface_index: int, destination_address: str,
                                 paths: Iterable[IPv4InterfacePath] | None = None) -> IngressPath | None:
    """Resolve Windows IN_PKTINFO (ifindex + destination address) without guessing."""
    try:
        index = int(interface_index)
        destination = str(ipaddress.IPv4Address(destination_address))
    except (TypeError, ValueError):
        return None
    if index <= 0:
        return None
    candidates = tuple(enumerate_ipv4_paths() if paths is None else paths)
    on_interface = [p for p in candidates if p.interface_index == index]
    matches = [p for p in on_interface
               if p.address == destination or p.broadcast_address == destination]
    if not matches and destination == "255.255.255.255" and len(on_interface) == 1:
        matches = on_interface
    if len(matches) != 1:
        return None
    return IngressPath.from_interface(matches[0], destination)


# The Windows adapter is deliberately isolated here. No Winsock structures or ctypes
# details leak into server2.py, the dispatcher, or the route database layer.
_WINDOWS_ADAPTERS = weakref.WeakKeyDictionary()
_WINDOWS_ADAPTER_LOCK = threading.Lock()


if sys.platform == "win32":
    import ctypes
    import uuid

    class _GUID(ctypes.Structure):
        _fields_ = [("Data1", ctypes.c_uint32), ("Data2", ctypes.c_uint16),
                    ("Data3", ctypes.c_uint16), ("Data4", ctypes.c_ubyte * 8)]

    class _WSABUF(ctypes.Structure):
        _fields_ = [("len", ctypes.c_ulong), ("buf", ctypes.c_void_p)]

    class _WSAMSG(ctypes.Structure):
        _fields_ = [("name", ctypes.c_void_p), ("namelen", ctypes.c_int),
                    ("lpBuffers", ctypes.POINTER(_WSABUF)),
                    ("dwBufferCount", ctypes.c_ulong), ("Control", _WSABUF),
                    ("dwFlags", ctypes.c_ulong)]

    class _WSACMSGHDR(ctypes.Structure):
        _fields_ = [("cmsg_len", ctypes.c_size_t), ("cmsg_level", ctypes.c_int),
                    ("cmsg_type", ctypes.c_int)]

    class _IN_PKTINFO(ctypes.Structure):
        _fields_ = [("ipi_addr", ctypes.c_uint32), ("ipi_ifindex", ctypes.c_ulong)]

    _WSA_EXTENSION_IOCTL = 0xC8000006
    _IP_PKTINFO_WINDOWS = 19
    _MSG_CTRUNC_WINDOWS = 0x0200

    class _WindowsPacketInfoAdapter:
        def __init__(self, sock):
            self._sock = sock
            self._dll = ctypes.WinDLL("Ws2_32.dll")
            # WSAGetLastError reads Winsock's thread-local error directly. Do not
            # enable ctypes' use_last_error swap on this DLL, or it can mask the
            # error just set by WSARecvMsg/WSASendMsg.
            self._dll.WSAGetLastError.argtypes = []
            self._dll.WSAGetLastError.restype = ctypes.c_int
            self._recv = self._load_extension(
                "f689d7c8-6f1f-436b-8a53-e54fe351c322")
            self._send = self._load_extension(
                "a441e712-754f-43ca-84a7-0dee44cf606d")
            self._recv_proto = ctypes.WINFUNCTYPE(
                ctypes.c_int, ctypes.c_size_t, ctypes.POINTER(_WSAMSG),
                ctypes.POINTER(ctypes.c_ulong), ctypes.c_void_p, ctypes.c_void_p)
            self._send_proto = ctypes.WINFUNCTYPE(
                ctypes.c_int, ctypes.c_size_t, ctypes.POINTER(_WSAMSG),
                ctypes.c_ulong, ctypes.POINTER(ctypes.c_ulong),
                ctypes.c_void_p, ctypes.c_void_p)
            self._recv_fn = self._recv_proto(self._recv)
            self._send_fn = self._send_proto(self._send)
            # Prevent asynchronous ICMP Port Unreachable notifications from
            # surfacing as WSAECONNRESET on the long-lived unconnected UDP socket.
            disable_connreset = ctypes.c_ulong(0)
            returned = ctypes.c_ulong(0)
            result = self._dll.WSAIoctl(
                self._sock.fileno(), 0x9800000C,
                ctypes.byref(disable_connreset), ctypes.sizeof(disable_connreset),
                None, 0, ctypes.byref(returned), None, None)
            if result != 0:
                error = self._dll.WSAGetLastError()
                raise OSError(error, "WSAIoctl SIO_UDP_CONNRESET failed")

        def _load_extension(self, guid_text):
            guid = _GUID.from_buffer_copy(uuid.UUID(guid_text).bytes_le)
            output = ctypes.c_void_p()
            returned = ctypes.c_ulong(0)
            ioctl = self._dll.WSAIoctl
            ioctl.argtypes = [ctypes.c_size_t, ctypes.c_ulong, ctypes.c_void_p,
                              ctypes.c_ulong, ctypes.c_void_p, ctypes.c_ulong,
                              ctypes.POINTER(ctypes.c_ulong), ctypes.c_void_p,
                              ctypes.c_void_p]
            ioctl.restype = ctypes.c_int
            result = ioctl(self._sock.fileno(), _WSA_EXTENSION_IOCTL,
                           ctypes.byref(guid), ctypes.sizeof(guid),
                           ctypes.byref(output), ctypes.sizeof(output),
                           ctypes.byref(returned), None, None)
            if result != 0 or not output.value:
                error = self._dll.WSAGetLastError()
                raise OSError(error, "WSAIoctl could not load Winsock message extension")
            return output.value

        @staticmethod
        def _sockaddr_in(address):
            ip, port = str(address[0]), int(address[1])
            raw = (struct.pack("=H", socket.AF_INET) + struct.pack("!H", port)
                   + socket.inet_aton(ip) + (b"\0" * 8))
            return ctypes.create_string_buffer(raw, len(raw))

        @staticmethod
        def _parse_sockaddr_in(buffer):
            raw = ctypes.string_at(buffer, 16)
            family = struct.unpack("=H", raw[:2])[0]
            if family != socket.AF_INET:
                raise PathMetadataUnavailable("Winsock returned a non-IPv4 peer address")
            port = struct.unpack("!H", raw[2:4])[0]
            return socket.inet_ntoa(raw[4:8]), port

        def recvfrom_with_info(self, max_bytes):
            data_buffer = ctypes.create_string_buffer(int(max_bytes))
            data_wsabuf = _WSABUF(int(max_bytes), ctypes.cast(data_buffer, ctypes.c_void_p))
            control_buffer = ctypes.create_string_buffer(128)
            control_wsabuf = _WSABUF(
                ctypes.sizeof(control_buffer), ctypes.cast(control_buffer, ctypes.c_void_p))
            name_buffer = ctypes.create_string_buffer(128)
            message = _WSAMSG(
                ctypes.cast(name_buffer, ctypes.c_void_p), 128,
                ctypes.pointer(data_wsabuf), 1, control_wsabuf, 0)
            received = ctypes.c_ulong(0)
            result = self._recv_fn(self._sock.fileno(), ctypes.byref(message),
                                   ctypes.byref(received), None, None)
            if result == -1:
                error = self._dll.WSAGetLastError()
                raise OSError(error, "WSARecvMsg failed")
            if message.dwFlags & _MSG_CTRUNC_WINDOWS:
                return data_buffer.raw[:received.value], self._parse_sockaddr_in(name_buffer), None
            header_size = ctypes.sizeof(_WSACMSGHDR)
            offset = 0
            control_length = int(message.Control.len)
            packet_info = None
            while offset + header_size <= control_length:
                header = _WSACMSGHDR.from_buffer_copy(
                    control_buffer.raw[offset:offset + header_size])
                cmsg_len = int(header.cmsg_len)
                if cmsg_len < header_size or offset + cmsg_len > control_length:
                    break
                if header.cmsg_level == socket.IPPROTO_IP and header.cmsg_type == _IP_PKTINFO_WINDOWS:
                    payload = control_buffer.raw[offset + header_size:offset + cmsg_len]
                    if len(payload) >= ctypes.sizeof(_IN_PKTINFO):
                        info = _IN_PKTINFO.from_buffer_copy(payload[:ctypes.sizeof(_IN_PKTINFO)])
                        local_or_destination = socket.inet_ntoa(
                            struct.pack("=I", int(info.ipi_addr)))
                        packet_info = (int(info.ipi_ifindex), local_or_destination)
                        break
                alignment = ctypes.sizeof(ctypes.c_size_t)
                offset += (cmsg_len + alignment - 1) & ~(alignment - 1)
            return (data_buffer.raw[:received.value],
                    self._parse_sockaddr_in(name_buffer), packet_info)

        def sendto_with_path(self, payload, destination, path):
            data = bytes(payload)
            data_buffer = ctypes.create_string_buffer(data, len(data))
            data_wsabuf = _WSABUF(len(data), ctypes.cast(data_buffer, ctypes.c_void_p))
            name_buffer = self._sockaddr_in(destination)
            local_address = (path.local_address if isinstance(path, IngressPath)
                             else path.address)
            info = _IN_PKTINFO(
                struct.unpack("=I", socket.inet_aton(local_address))[0],
                int(path.interface_index))
            header_size = ctypes.sizeof(_WSACMSGHDR)
            cmsg_len = header_size + ctypes.sizeof(info)
            alignment = ctypes.sizeof(ctypes.c_size_t)
            control_length = (cmsg_len + alignment - 1) & ~(alignment - 1)
            control_buffer = ctypes.create_string_buffer(control_length)
            header = _WSACMSGHDR.from_buffer(control_buffer)
            header.cmsg_len = cmsg_len
            header.cmsg_level = socket.IPPROTO_IP
            header.cmsg_type = _IP_PKTINFO_WINDOWS
            ctypes.memmove(ctypes.addressof(control_buffer) + header_size,
                           ctypes.byref(info), ctypes.sizeof(info))
            control_wsabuf = _WSABUF(
                control_length, ctypes.cast(control_buffer, ctypes.c_void_p))
            message = _WSAMSG(
                ctypes.cast(name_buffer, ctypes.c_void_p), 16,
                ctypes.pointer(data_wsabuf), 1, control_wsabuf, 0)
            sent = ctypes.c_ulong(0)
            result = self._send_fn(self._sock.fileno(), ctypes.byref(message), 0,
                                   ctypes.byref(sent), None, None)
            if result == -1:
                error = self._dll.WSAGetLastError()
                raise OSError(error, "WSASendMsg failed")
            if sent.value != len(data):
                raise OSError("WSASendMsg reported a short UDP datagram send")
            return int(sent.value)


def enable_packet_info(sock) -> bool:
    """Enable OS packet metadata on an existing IPv4 UDP socket.

    Returns False on unsupported platforms. Errors are not hidden: callers may keep
    receiving unbound packets, but those packets cannot establish an authorized Path.
    """
    if sock is None:
        return False
    if sys.platform.startswith("linux"):
        option = getattr(socket, "IP_PKTINFO", 8)
        sock.setsockopt(socket.IPPROTO_IP, option, 1)
        return True
    if sys.platform == "win32":
        sock.setsockopt(socket.IPPROTO_IP, 19, 1)
        with _WINDOWS_ADAPTER_LOCK:
            _WINDOWS_ADAPTERS[sock] = _WindowsPacketInfoAdapter(sock)
        return True
    return False


def _windows_adapter(sock):
    with _WINDOWS_ADAPTER_LOCK:
        adapter = _WINDOWS_ADAPTERS.get(sock)
        if adapter is None:
            enable_packet_info(sock)
            adapter = _WINDOWS_ADAPTERS.get(sock)
        if adapter is None:
            raise PathMetadataUnavailable("Windows packet metadata adapter is unavailable")
        return adapter


def recv_datagram_with_path(sock, max_bytes=4096,
                            paths: Iterable[IPv4InterfacePath] | None = None,
                            diagnostics=None):
    """Receive a datagram with exact OS Path metadata when available.

    If paths is omitted, current interfaces are resolved for each datagram. Do not
    pass a startup snapshot: Wi-Fi/VPN/adapter changes can make it stale.
    """
    if sys.platform.startswith("linux"):
        option = getattr(socket, "IP_PKTINFO", 8)
        ancillary_size = socket.CMSG_SPACE(struct.calcsize("=I4s4s"))
        data, ancillary, flags, addr = sock.recvmsg(int(max_bytes), ancillary_size)
        if flags & getattr(socket, "MSG_CTRUNC", 0):
            _emit_path_diagnostic(diagnostics, "packet_info_truncated")
            return data, addr, None
        for level, kind, payload in ancillary:
            if level == socket.IPPROTO_IP and kind == option:
                if len(payload) < 12:
                    _emit_path_diagnostic(diagnostics, "packet_info_malformed",
                                          bytes=len(payload))
                    return data, addr, None
                interface_index, spec_dst, destination = struct.unpack("=I4s4s", payload[:12])
                local_address = socket.inet_ntoa(spec_dst)
                destination_address = socket.inet_ntoa(destination)
                resolved = resolve_linux_ingress_path(
                    interface_index, local_address, destination_address, paths)
                if resolved is None:
                    reason = "invalid_ifindex" if int(interface_index) <= 0 else "ingress_path_unresolved"
                    _emit_path_diagnostic(diagnostics, reason,
                                          interface_index=interface_index,
                                          destination_address=destination_address)
                return data, addr, resolved
        _emit_path_diagnostic(diagnostics, "packet_info_missing")
        return data, addr, None
    if sys.platform == "win32":
        data, addr, packet_info = _windows_adapter(sock).recvfrom_with_info(max_bytes)
        if packet_info is None:
            _emit_path_diagnostic(diagnostics, "packet_info_missing")
            return data, addr, None
        interface_index, destination_address = packet_info
        resolved = resolve_windows_ingress_path(interface_index, destination_address, paths)
        if resolved is None:
            reason = "invalid_ifindex" if int(interface_index) <= 0 else "ingress_path_unresolved"
            _emit_path_diagnostic(diagnostics, reason,
                                  interface_index=interface_index,
                                  destination_address=destination_address)
        return data, addr, resolved
    data, addr = sock.recvfrom(int(max_bytes))
    _emit_path_diagnostic(diagnostics, "packet_info_unsupported")
    return data, addr, None


def send_datagram_on_path(sock, payload: bytes, destination,
                          path: IngressPath | IPv4InterfacePath, diagnostics=None):
    """Send a UDP datagram on the exact local Path captured/verified for the route."""
    if sock is None or path is None:
        _emit_path_diagnostic(diagnostics, "send_path_missing")
        raise PathMetadataUnavailable("socket and verified local Path are required")
    if not isinstance(destination, (tuple, list)) or len(destination) != 2:
        raise ValueError("UDP destination must be an (IPv4, port) pair")
    if int(path.interface_index) <= 0:
        _emit_path_diagnostic(diagnostics, "send_ifindex_invalid",
                              interface_index=path.interface_index)
        raise PathMetadataUnavailable("local Path has no valid interface index")
    try:
        current_name = socket.if_indextoname(int(path.interface_index))
    except (AttributeError, OSError, ValueError) as exc:
        _emit_path_diagnostic(diagnostics, "send_ifindex_unavailable",
                              interface_index=path.interface_index)
        raise PathMetadataUnavailable("local Path interface index is no longer valid") from exc
    if current_name != path.interface_name:
        _emit_path_diagnostic(diagnostics, "send_interface_binding_changed",
                              interface_index=path.interface_index,
                              expected_name=path.interface_name, current_name=current_name)
        raise PathMetadataUnavailable("local Path interface index/name binding changed")
    if _path_fingerprint(path.interface_name, path.local_address if isinstance(path, IngressPath)
                         else path.address, path.prefix_length) != path.path_fingerprint:
        _emit_path_diagnostic(diagnostics, "send_path_fingerprint_mismatch")
        raise PathMetadataUnavailable("local Path fingerprint does not match its interface identity")
    try:
        if sys.platform.startswith("linux"):
            option = getattr(socket, "IP_PKTINFO", 8)
            local_address = path.local_address if isinstance(path, IngressPath) else path.address
            packet_info = struct.pack("=I4s4s", int(path.interface_index),
                                      socket.inet_aton(local_address), b"\0\0\0\0")
            return sock.sendmsg([bytes(payload)],
                                [(socket.IPPROTO_IP, option, packet_info)], 0,
                                (str(destination[0]), int(destination[1])))
        if sys.platform == "win32":
            return _windows_adapter(sock).sendto_with_path(
                payload, (str(destination[0]), int(destination[1])), path)
    except OSError as exc:
        _emit_path_diagnostic(diagnostics, "send_syscall_failed",
                              error_type=type(exc).__name__, errno=getattr(exc, "errno", None),
                              winerror=getattr(exc, "winerror", None))
        raise
    _emit_path_diagnostic(diagnostics, "send_platform_unsupported")
    raise PathMetadataUnavailable("path-bound UDP send is unsupported on this platform")
