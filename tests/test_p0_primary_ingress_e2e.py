"""P0 primary-ingress lease audit: real service process regressions.

Copied from the isolated P0 source audit and rebased as tests only. P0-1 is
intentionally inverted: the delayed old Message-lane observation must not
overwrite the newer HELLO endpoint.
"""
import json
import os
from pathlib import Path
import shutil
import socket
import sqlite3
import subprocess
import sys
import tempfile
import time
import unittest

class PythonRealServiceP0IngressLeaseAuditTests(unittest.TestCase):
    """Real loopback/SQLite checks for listener-generation and endpoint races."""

    SERVICE_CASES = (
        ("chat.py", "chat.py", "CHAT_DB", "UDP_PORT", "chat.py"),
        ("rescue2.py", "rescue2", "_CHAT_DEDUP_DB", "UDP_PORT", "rescue2"),
        ("server2.py", "server2", "CHAT_DEDUP_DB", "UDP_LISTEN_PORT", "server2"),
    )

    @staticmethod
    def _env(repo_root):
        env = os.environ.copy()
        env["PYTHONPATH"] = str(repo_root) + os.pathsep + env.get("PYTHONPATH", "")
        env["PYTHONUNBUFFERED"] = "1"
        env["PYTHONIOENCODING"] = "utf-8"
        return env

    @staticmethod
    def _wait_file(path, proc, timeout=12):
        deadline = time.time() + timeout
        while time.time() < deadline and not os.path.exists(path):
            if proc.poll() is not None:
                out, err = proc.communicate(timeout=5)
                raise AssertionError("child exited early:\n" + (out or "") + "\n" + (err or ""))
            time.sleep(0.02)
        if not os.path.exists(path):
            raise AssertionError("timed out waiting for " + path)

    @staticmethod
    def _wait_file_diagnostic(path, proc, diagnostic_paths, timeout=12):
        try:
            PythonRealServiceP0IngressLeaseAuditTests._wait_file(path, proc, timeout)
        except AssertionError as exc:
            details = [str(exc)]
            for diagnostic_path in diagnostic_paths:
                try:
                    if os.path.isfile(diagnostic_path):
                        with open(diagnostic_path, "r", encoding="utf-8", errors="replace") as stream:
                            content = stream.read()
                        if content:
                            details.append("--- {} ---\\n{}".format(diagnostic_path, content[-12000:]))
                except Exception as read_error:
                    details.append("--- {} read failed: {} ---".format(diagnostic_path, repr(read_error)))
            raise AssertionError("\\n".join(details)) from exc

    @staticmethod
    def _peer_row(db_path, scope, peer_id):
        deadline = time.time() + 8
        while time.time() < deadline:
            try:
                conn = sqlite3.connect(db_path, timeout=1)
                try:
                    row = conn.execute(
                        "SELECT endpoint_ip,endpoint_port,status FROM lan_peer_routes "
                        "WHERE receiver_scope=? AND peer_id=? "
                        "ORDER BY last_seen_at DESC LIMIT 1",
                        (scope, peer_id)).fetchone()
                finally:
                    conn.close()
                if row:
                    return row
            except sqlite3.Error:
                pass
            time.sleep(0.02)
        return None

    @staticmethod
    def _listener_child_code():
        return r"""
import importlib.util, json, os, socket as real_socket, sqlite3, sys, threading, time as rt
path, kind, port, db_path, mode, marker, release, trigger, rebound, request, result = sys.argv[1:]
spec = importlib.util.spec_from_file_location("isolated_service", path)
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)
scope = kind
m.PEER_NODE_ID = "local-" + kind
m.RESCUE_SECRET = "p0-audit-secret"
if kind == "rescue2":
    m._CHAT_DEDUP_DB = db_path
elif kind == "chat.py":
    m.CHAT_DB = db_path
else:
    m.CHAT_DEDUP_DB = db_path
if kind == "server2":
    m.UDP_LISTEN_PORT = int(port)
else:
    m.UDP_PORT = int(port)
m._start_v2_recovery_retry_worker = lambda: None
m.send_startup_peer_beacon = lambda *a, **k: 0
# Force recvfrom only for retry/backoff injections. P0-1 must retain real
# packet-info Path metadata so dispatcher observation watermarks are exercised.
if mode in ("send", "generation"):
    m.enable_packet_info = lambda sock: False
elif mode == "race":
    # Keep a stable real local Path on both ingress packets, even on Windows
    # runners where native UDP packet-info support differs.
    from types import SimpleNamespace
    # The dispatcher needs a stable Path fingerprint for its observation key.
    # A synthetic loopback Path keeps this test independent of host NIC naming.
    test_path = SimpleNamespace(path_fingerprint="a" * 64,
                                interface_name="p0-test", interface_index=1,
                                local_address="127.0.0.1", address="127.0.0.1",
                                prefix_length=8)
    m.enable_packet_info = lambda sock: True
    def receive_with_test_path(sock, size, **kwargs):
        data, addr = sock.recvfrom(size)
        return data, addr, test_path
    m.recv_datagram_with_path = receive_with_test_path

if mode in ("race", "generation"):
    # Preserve the production listener socket while isolating the final ACK
    # transport from OS-specific packet-info control-message support.
    m.send_datagram_on_path = lambda sock, payload, destination, path: sock.sendto(
        payload, destination)

created = []
class WrappedSocket:
    def __init__(self, real):
        self.real = real
        self.closed = False
        self.fail_once = (mode == "send" and len(created) == 0)
        self.send_after_close = 0
    def recvfrom(self, size):
        if self.fail_once:
            self.fail_once = False
            raise OSError("injected first recvfrom failure")
        data, addr = self.real.recvfrom(size)
        if mode == "generation" and data == b"TRIGGER_FAIL":
            raise OSError("injected generation rollover")
        return data, addr
    def sendto(self, data, addr):
        if self.closed:
            self.send_after_close += 1
            try:
                with open(result + ".closed-send", "w") as f:
                    f.write(str(self.send_after_close))
            except Exception:
                pass
        return self.real.sendto(data, addr)
    def close(self):
        self.closed = True
        return self.real.close()
    def __getattr__(self, name):
        return getattr(self.real, name)

def socket_factory(*a, **k):
    obj = WrappedSocket(real_socket.socket(*a, **k))
    created.append(obj)
    return obj

m.socket = type("SocketNamespace", (), {
    "socket": staticmethod(socket_factory),
    "AF_INET": real_socket.AF_INET, "SOCK_DGRAM": real_socket.SOCK_DGRAM,
    "SOL_SOCKET": real_socket.SOL_SOCKET, "SO_REUSEADDR": real_socket.SO_REUSEADDR,
    "SO_EXCLUSIVEADDRUSE": getattr(real_socket, "SO_EXCLUSIVEADDRUSE", None),
    "SO_BROADCAST": real_socket.SO_BROADCAST,
})

def controlled_sleep(seconds):
    rt.sleep(min(float(seconds), 0.01))
if mode in ("send", "generation"):
    # Proxy the time module rather than mutating the process-wide module object.
    # All APIs except sleep remain the real clock; rt.sleep remains unpatched.
    class TimeNamespace:
        sleep = staticmethod(controlled_sleep)
        def __getattr__(self, name):
            return getattr(rt, name)
    m.time = TimeNamespace()

real_stop_event = threading.Event()
class ControlledStopEvent:
    def is_set(self):
        return real_stop_event.is_set()
    def set(self):
        return real_stop_event.set()
    def wait(self, seconds=None):
        # BC-08B moved listener retry waits to SERVICE_STOP_EVENT.wait().
        if mode in ("send", "generation") and not os.path.exists(marker):
            with open(marker, "w") as f:
                json.dump({"published": m.UDP_LISTENER_SOCKET is created[0],
                           "old_fd": created[0].fileno(),
                           "flag": getattr(m, "UDP_LISTENING",
                                           getattr(m, "UDP_OK", None))}, f)
            deadline = rt.time() + 15
            while not os.path.exists(release) and rt.time() < deadline:
                rt.sleep(0.01)
            if not os.path.exists(release):
                raise RuntimeError("backoff barrier was not released")
            return False
        return real_stop_event.wait(seconds)
m.SERVICE_STOP_EVENT = ControlledStopEvent()
if mode in ("race", "generation"):
    original_claim = m._claim_chat_message
    def blocked_claim(*a, **k):
        target_message = "race-message" if mode == "race" else "generation-a"
        if len(a) > 1 and a[1] == target_message:
            # Hold the real handler inside its claim seam, before durable write.
            with open(marker + ".claim", "w") as f: f.write("entered")
            deadline = rt.time() + 15
            while not os.path.exists(release + ".claim") and rt.time() < deadline:
                rt.sleep(0.01)
            if not os.path.exists(release + ".claim"):
                raise RuntimeError("claim barrier was not released")
        return original_claim(*a, **k)
    m._claim_chat_message = blocked_claim
if mode == "race":
    def race_diag(stage, **fields):
        with open(result + ".race.diag", "a", encoding="utf-8") as stream:
            stream.write(json.dumps({"stage": stage, "fields": fields,
                                     "at": rt.time()}, sort_keys=True) + "\n")
    dispatcher = m._V2_PACKET_DISPATCHER
    original_handler = dispatcher._handler
    def observed_race_handler(envelope, sock, addr):
        race_diag("handler_enter", packet_type=envelope.get("type"),
                  sender=envelope.get("sender_peer_id"),
                  message_id=envelope.get("message_id"),
                  path_fingerprint=getattr(getattr(envelope, "ingress_path", None),
                                            "path_fingerprint", None))
        try:
            value = original_handler(envelope, sock, addr)
        except Exception as exc:
            race_diag("handler_error", error_type=type(exc).__name__, error=str(exc))
            raise
        race_diag("handler_exit")
        return value
    dispatcher._handler = observed_race_handler
    original_submit = dispatcher.submit
    def observed_race_submit(envelope, sock, addr, **kwargs):
        race_diag("submit", packet_type=envelope.get("type"),
                  sender=envelope.get("sender_peer_id"),
                  path_fingerprint=getattr(kwargs.get("ingress_path"), "path_fingerprint", None))
        return original_submit(envelope, sock, addr, **kwargs)
    dispatcher.submit = observed_race_submit
if mode == "generation":
    original_submit = m._V2_PACKET_DISPATCHER.submit
    def tracked_submit(envelope, sock, addr, **kwargs):
        if envelope.get("type") == "chat.message" and envelope.get("sender_peer_id") == "peer-b":
            with open(marker + ".queued", "w") as f: f.write("queued")
        return original_submit(envelope, sock, addr, **kwargs)
    m._V2_PACKET_DISPATCHER.submit = tracked_submit

# Rescue2-only observation hooks for P0-4. They record stage boundaries without
# changing packet contents, dispatcher decisions, handler results or DB behavior.
if kind == "rescue2" and mode == "generation":
    def audit_stage(stage, **fields):
        record = {"stage": stage, "fields": fields, "at": rt.time()}
        with open(result + ".diag", "a", encoding="utf-8") as stream:
            stream.write(json.dumps(record, sort_keys=True) + "\\n")

    original_diag_event = m._diag_event
    def observed_diag_event(event, *a, **k):
        audit_stage("diag_event", event=event, **k)
        if event == "udp_listener_started":
            with open(result + ".listener-started", "w") as stream:
                stream.write("ready")
        return original_diag_event(event, *a, **k)
    m._diag_event = observed_diag_event

    original_decode = m.decode_packet
    def observed_decode(data, secret):
        audit_stage("decode_enter")
        try:
            envelope = original_decode(data, secret)
        except Exception as exc:
            audit_stage("decode_error", error_type=type(exc).__name__, error=str(exc))
            raise
        audit_stage("decode_ok", packet_type=envelope.get("type") if isinstance(envelope, dict) else None)
        return envelope
    m.decode_packet = observed_decode

    dispatcher = m._V2_PACKET_DISPATCHER
    original_handler = dispatcher._handler
    def observed_handler(envelope, sock, addr):
        audit_stage("handler_enter", packet_type=envelope.get("type"), sender=envelope.get("sender_peer_id"))
        try:
            value = original_handler(envelope, sock, addr)
        except Exception as exc:
            audit_stage("handler_error", error_type=type(exc).__name__, error=str(exc))
            raise
        audit_stage("handler_exit", packet_type=envelope.get("type"))
        return value
    dispatcher._handler = observed_handler

    original_claim_observer = m._claim_chat_message
    def observed_claim(*a, **k):
        audit_stage("claim_enter", argument_count=len(a))
        try:
            value = original_claim_observer(*a, **k)
        except Exception as exc:
            audit_stage("claim_error", error_type=type(exc).__name__, error=str(exc))
            raise
        audit_stage("claim_exit", persisted=bool(value))
        return value
    m._claim_chat_message = observed_claim

    original_submit_observer = dispatcher.submit
    def observed_submit(envelope, sock, addr, **kwargs):
        audit_stage("dispatcher_submit_enter", packet_type=envelope.get("type"), sender=envelope.get("sender_peer_id"))
        accepted = original_submit_observer(envelope, sock, addr, **kwargs)
        audit_stage("dispatcher_submit_result", accepted=bool(accepted))
        return accepted
    dispatcher.submit = observed_submit

if mode == "send":
    # Keep each real production send entry and Listener Socket. Localize only
    # the final discovery transport to a deterministic loopback UDP receiver.
    def loopback_discovery_send(sock, db_path, sender_scope, message_id,
                                packet_bytes, destinations, send_lock=None,
                                **kwargs):
        if send_lock is not None:
            with send_lock:
                return sock.sendto(packet_bytes, ("127.0.0.1", 8888))
        return sock.sendto(packet_bytes, ("127.0.0.1", 8888))
    m.send_discovery_broadcast_with_retries = loopback_discovery_send
    def loopback_active_send(sock, db_path, sender_scope, message_id,
                             packet, secret, send_lock=None, **kwargs):
        raw = m.encode_packet(packet, secret)
        if send_lock is not None:
            with send_lock:
                return sock.sendto(raw, ("127.0.0.1", 8888))
        return sock.sendto(raw, ("127.0.0.1", 8888))
    m.send_outbox_to_active_peers = loopback_active_send
if mode == "health":
    sqlite3.connect("track_history.db").close()
    threading.Thread(target=m.health_server, daemon=True).start()

threading.Thread(target=m.udp_listener, daemon=True).start()
deadline = rt.time() + 12
while rt.time() < deadline and getattr(m, "UDP_LISTENER_SOCKET", None) is None:
    rt.sleep(0.01)
if getattr(m, "UDP_LISTENER_SOCKET", None) is None:
    raise RuntimeError("listener failed to bind")
with open(rebound + ".initial", "w") as f: f.write("bound")

while True:
    if mode in ("send", "generation") and os.path.exists(marker) and len(created) >= 2:
        if m.UDP_LISTENER_SOCKET is created[-1] and created[0].closed and not os.path.exists(rebound):
            with open(rebound, "w") as f:
                json.dump({"old_closed": created[0].closed,
                           "new_published": m.UDP_LISTENER_SOCKET is created[-1]}, f)
    if mode == "send" and os.path.exists(request) and not os.path.exists(result):
        try:
            if kind == "chat.py":
                value = m.send_chat_v2("p0 old socket probe", "audit", "p0-chat-send")
            elif kind == "rescue2":
                value = m.send_chat_v2("p0 old socket probe", ["127.0.0.1"])
            elif request.endswith(".legacy"):
                value = m.send_udp_chat_from_listener("p0 legacy probe", "127.0.0.1")
            else:
                message_id = "p0-server2-send"
                created_ms = int(rt.time() * 1000)
                m.persist_outgoing_message(db_path, "server2", m.PEER_NODE_ID,
                    message_id, "p0 old socket probe", ["receiver-peer"], created_ms)
                packet = {"type":"chat.message","sender_peer_id":m.PEER_NODE_ID,
                    "sender_peer_type":"server2","service_id":m.PEER_NODE_ID,
                    "target_peer_id":"receiver-peer","message_id":message_id,
                    "created_at_ms":created_ms,"display_name":"audit",
                    "body":"p0 old socket probe"}
                value = m.send_server2_v2_chat_from_outbox(
                    m.encode_packet(packet, m.RESCUE_SECRET).decode("utf-8"),
                    ["receiver-peer"])
            with open(result, "w") as f:
                json.dump({"value": value, "old_socket": m.UDP_LISTENER_SOCKET is created[0],
                           "sendto_calls": created[0].send_after_close}, f)
        except Exception as exc:
            with open(result, "w") as f: json.dump({"error":repr(exc)}, f)
    rt.sleep(0.01)
"""

    def test_p0_1_real_dispatcher_endpoint_overwrite_race_all_services(self):
        import shutil
        from lan_p2p_core import encode_packet
        repo_root = Path(__file__).resolve().parents[1]
        child_code = self._listener_child_code()
        for filename, kind, db_name, port_name, scope in self.SERVICE_CASES:
            with self.subTest(service=kind), tempfile.TemporaryDirectory() as td:
                service = os.path.join(td, filename)
                shutil.copyfile(repo_root / filename, service)
                probe = __import__("socket").socket(__import__("socket").AF_INET, __import__("socket").SOCK_DGRAM)
                probe.bind(("127.0.0.1", 0)); port = probe.getsockname()[1]; probe.close()
                db = os.path.join(td, "service.sqlite3")
                marker, release = os.path.join(td,"claim"), os.path.join(td,"release")
                rebound, request, result = (os.path.join(td,x) for x in ("rebound","request","result"))
                proc = subprocess.Popen([sys.executable,"-u","-c",child_code,service,kind,str(port),db,
                    "race",marker,release,os.path.join(td,"trigger"),rebound,request,result],
                    cwd=td,env=self._env(repo_root),stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True, encoding="utf-8", errors="replace")
                a = b = None
                try:
                    self._wait_file(rebound + ".initial", proc)
                    import socket
                    a=socket.socket(socket.AF_INET,socket.SOCK_DGRAM); a.bind(("127.0.0.1",8887))
                    b=socket.socket(socket.AF_INET,socket.SOCK_DGRAM); b.bind(("127.0.0.1",8888))
                    a.sendto(encode_packet({"type":"chat.message","sender_peer_id":"race-peer",
                        "sender_peer_type":"python","service_id":"race-peer","target_peer_id":"local-"+kind,
                        "message_id":"race-message","created_at_ms":int(time.time() * 1000),
                        "display_name":"audit","body":"claim before route write"},"p0-audit-secret"),
                        ("127.0.0.1",port))
                    self._wait_file_diagnostic(marker+".claim",proc,[result+".race.diag"])
                    b.sendto(encode_packet({"type":"peer.hello","sender_peer_id":"race-peer",
                        "sender_peer_type":"python","service_id":"race-peer","nonce":"race-nonce",
                        "listen_port":8888,"challenge_only":True},"p0-audit-secret"),
                        ("127.0.0.1",port))
                    row_b = None
                    hello_deadline = time.time() + 8
                    while time.time() < hello_deadline:
                        row_b = self._peer_row(db,scope,"race-peer")
                        if row_b and row_b[1] == 8888:
                            break
                        time.sleep(0.02)
                    self.assertIsNotNone(row_b,"new HELLO endpoint was not persisted; diagnostics=" +
                        (open(result+".race.diag",encoding="utf-8").read()
                         if os.path.exists(result+".race.diag") else "missing"))
                    self.assertEqual(row_b[1],8888)
                    open(release+".claim","w").close()
                    # The delayed Message-lane task carries an older observation
                    # sequence. Releasing it must not roll the authoritative endpoint
                    # back from the newer HELLO endpoint (8888) to 8887.
                    deadline=time.time()+8
                    final_row=None
                    while time.time()<deadline:
                        final_row=self._peer_row(db,scope,"race-peer")
                        if final_row and final_row[1]==8888: break
                        time.sleep(0.02)
                    self.assertIsNotNone(final_row)
                    self.assertEqual(final_row[1],8888,
                        "stale Message-lane task overwrote the newer HELLO endpoint")
                finally:
                    if a: a.close()
                    if b: b.close()
                    if proc.poll() is None: proc.terminate()
                    proc.communicate(timeout=5)

    def test_p0_2_server2_health_reports_ready_during_real_listener_backoff(self):
        import shutil, socket, urllib.request, urllib.error, json
        probe=socket.socket(socket.AF_INET,socket.SOCK_STREAM)
        try:
            probe.bind(("0.0.0.0",8081))
        except OSError:
            self.skipTest("health port 8081 is occupied; environment conflict, not a pass")
        finally:
            probe.close()
        repo_root=Path(__file__).resolve().parents[1]
        with tempfile.TemporaryDirectory() as td:
            service=os.path.join(td,"server2.py"); shutil.copyfile(repo_root/"server2.py",service)
            udp=socket.socket(socket.AF_INET,socket.SOCK_DGRAM); udp.bind(("127.0.0.1",0))
            port=udp.getsockname()[1]; udp.close()
            marker=os.path.join(td,"backoff"); release=os.path.join(td,"release")
            rebound=os.path.join(td,"rebound")
            code=r"""
import importlib.util,os,socket as rs,sys,threading,time as rt,json
path,port,marker,release,rebound=sys.argv[1:]
sp=importlib.util.spec_from_file_location("health_service",path);m=importlib.util.module_from_spec(sp);sp.loader.exec_module(m)
m.CHAT_DEDUP_DB=os.path.join(os.path.dirname(path),"chat.sqlite3");m.UDP_LISTEN_PORT=int(port)
m._start_v2_recovery_retry_worker=lambda:None;m.send_startup_peer_beacon=lambda *a,**k:0
m.enable_packet_info=lambda sock:False
created=[]
class W:
 def __init__(self,s): self.s=s;self.closed=False;self.fail=len(created)==0
 def recvfrom(self,n):
  if self.fail:self.fail=False;raise OSError("health audit recv failure")
  return self.s.recvfrom(n)
 def close(self):self.closed=True;return self.s.close()
 def __getattr__(self,n):return getattr(self.s,n)
def sf(*a,**k):
 if len(a)>1 and a[1]==rs.SOCK_DGRAM:
  x=W(rs.socket(*a,**k));created.append(x);return x
 return rs.socket(*a,**k)
m.socket=type("S",(),{"socket":staticmethod(sf),"AF_INET":rs.AF_INET,"SOCK_DGRAM":rs.SOCK_DGRAM,"SOCK_STREAM":rs.SOCK_STREAM,"SOL_SOCKET":rs.SOL_SOCKET,"SO_REUSEADDR":rs.SO_REUSEADDR,"SO_BROADCAST":rs.SO_BROADCAST})
real_stop=threading.Event()
class ControlledStop:
 def is_set(self):return real_stop.is_set()
 def set(self):return real_stop.set()
 def wait(self,seconds=None):
  if len(created)==1 and not os.path.exists(marker):
   open(marker,"w").close();deadline=rt.time()+15
   while not os.path.exists(release) and rt.time()<deadline:rt.sleep(.01)
   if not os.path.exists(release):raise RuntimeError("release timeout")
   return False
  return real_stop.wait(seconds)
m.SERVICE_STOP_EVENT=ControlledStop()
threading.Thread(target=m.health_server,daemon=True).start();threading.Thread(target=m.udp_listener,daemon=True).start()
deadline=rt.time()+15
while rt.time()<deadline:
 if len(created)>1 and m.UDP_LISTENER_SOCKET is created[-1] and created[0].closed:
  open(rebound,"w").close();break
 rt.sleep(.01)
while True:rt.sleep(1)
"""
            proc=subprocess.Popen([sys.executable,"-u","-c",code,service,str(port),marker,release,rebound],
                cwd=td,env=self._env(repo_root),stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True, encoding="utf-8", errors="replace")
            def health():
                req=urllib.request.Request("http://127.0.0.1:8081/health")
                try:
                    with urllib.request.urlopen(req,timeout=2) as response:
                        return response.status,json.loads(response.read().decode())
                except urllib.error.HTTPError as exc:
                    return exc.code,json.loads(exc.read().decode())
            try:
                self._wait_file(marker,proc)
                health_result = None
                health_deadline = time.time() + 5
                while time.time() < health_deadline:
                    try:
                        health_result = health()
                        break
                    except (urllib.error.URLError, ConnectionError, TimeoutError):
                        time.sleep(0.05)
                self.assertIsNotNone(health_result, "health listener did not finish binding")
                status,payload=health_result
                self.assertEqual(status,200)
                self.assertTrue(payload["ready"])
                self.assertEqual(payload["udp_status"],"listening")
                open(release,"w").close()
                self._wait_file(rebound,proc)
                status_after,payload_after=health()
                self.assertEqual(status_after,200)
                self.assertTrue(payload_after["ready"])
            finally:
                if proc.poll() is None:proc.terminate()
                proc.communicate(timeout=5)

    def test_p0_3_real_send_entries_use_old_socket_during_backoff(self):
        import shutil, socket, json
        from lan_p2p_core import decode_packet
        repo_root=Path(__file__).resolve().parents[1]
        child_code=self._listener_child_code()
        cases=(("chat.py","chat.py","v2"),("rescue2.py","rescue2","v2"),
               ("server2.py","server2","v2"),("server2.py","server2","legacy"))
        for filename,kind,entry in cases:
            with self.subTest(service=kind,entry=entry),tempfile.TemporaryDirectory() as td:
                service=os.path.join(td,filename);shutil.copyfile(repo_root/filename,service)
                receiver=socket.socket(socket.AF_INET,socket.SOCK_DGRAM)
                try: receiver.bind(("127.0.0.1",8888))
                except OSError:
                    receiver.close();self.skipTest("UDP 8888 occupied; environment conflict")
                receiver.settimeout(8)
                udp=socket.socket(socket.AF_INET,socket.SOCK_DGRAM);udp.bind(("127.0.0.1",0))
                port=udp.getsockname()[1];udp.close()
                db=os.path.join(td,"service.sqlite3")
                marker,release,rebound,request,result=(os.path.join(td,x) for x in
                    ("backoff","release","rebound","request"+(".legacy" if entry=="legacy" else ""),"result"))
                proc=subprocess.Popen([sys.executable,"-u","-c",child_code,service,kind,str(port),db,
                    "send",marker,release,os.path.join(td,"trigger"),rebound,request,result],
                    cwd=td,env=self._env(repo_root),stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True, encoding="utf-8", errors="replace")
                try:
                    self._wait_file(marker,proc)
                    open(request,"w").close()
                    self._wait_file(result,proc)
                    with open(result,encoding="utf-8") as f: sent=json.load(f)
                    self.assertNotIn("error",sent)
                    self.assertTrue(sent["old_socket"],"sender did not obtain the published old Listener Socket")
                    self.assertTrue(sent["value"])
                    raw,addr=receiver.recvfrom(1200)
                    if entry=="legacy":
                        self.assertEqual(raw,b"p0 legacy probe")
                    else:
                        packet=decode_packet(raw,"p0-audit-secret")
                        self.assertEqual(packet["type"],"chat.message")
                        self.assertEqual(packet["body"],"p0 old socket probe")
                    open(release,"w").close()
                finally:
                    receiver.close()
                    if proc.poll() is None:proc.terminate()
                    proc.communicate(timeout=5)

    def test_p0_4_old_dispatcher_tasks_finish_persistence_after_listener_rebind(self):
        import shutil, socket
        from lan_p2p_core import encode_packet
        repo_root=Path(__file__).resolve().parents[1]
        child_code=self._listener_child_code()
        for filename,kind,db_name,port_name,scope in self.SERVICE_CASES:
            with self.subTest(service=kind),tempfile.TemporaryDirectory() as td:
                service=os.path.join(td,filename);shutil.copyfile(repo_root/filename,service)
                udp=socket.socket(socket.AF_INET,socket.SOCK_DGRAM);udp.bind(("127.0.0.1",0))
                port=udp.getsockname()[1];udp.close()
                db=os.path.join(td,"service.sqlite3")
                marker,release,trigger,rebound,request,result=(os.path.join(td,x) for x in
                    ("backoff","release","trigger","rebound","request","result"))
                stdout_path=os.path.join(td,"child.stdout.log")
                stderr_path=os.path.join(td,"child.stderr.log")
                stdout_stream=open(stdout_path,"w",encoding="utf-8")
                stderr_stream=open(stderr_path,"w",encoding="utf-8")
                proc=subprocess.Popen([sys.executable,"-u","-c",child_code,service,kind,str(port),db,
                    "generation",marker,release,trigger,rebound,request,result],
                    cwd=td,env=self._env(repo_root),stdout=stdout_stream,stderr=stderr_stream,text=True, encoding="utf-8", errors="replace")
                runtime_log=os.path.join(td,"rescue2_runtime.log")
                diagnostics=[result+".diag",runtime_log,stdout_path,stderr_path]
                a=b=c=None
                try:
                    ready_path=result+".listener-started" if kind=="rescue2" else rebound+".initial"
                    self._wait_file_diagnostic(ready_path,proc,diagnostics,timeout=20)
                    a=socket.socket(socket.AF_INET,socket.SOCK_DGRAM);a.bind(("127.0.0.1",8887))
                    b=socket.socket(socket.AF_INET,socket.SOCK_DGRAM);b.bind(("127.0.0.1",8888))
                    c=socket.socket(socket.AF_INET,socket.SOCK_DGRAM);c.bind(("127.0.0.1",8889))
                    def msg(sender,mid):
                        return encode_packet({"type":"chat.message","sender_peer_id":sender,
                            "sender_peer_type":"python","service_id":sender,
                            "target_peer_id":"local-"+kind,"message_id":mid,
                            "created_at_ms":int(time.time() * 1000),"display_name":"audit","body":mid},
                            "p0-audit-secret")
                    a.sendto(msg("peer-a","generation-a"),("127.0.0.1",port))
                    self._wait_file_diagnostic(marker+".claim",proc,diagnostics)
                    b.sendto(msg("peer-b","generation-b"),("127.0.0.1",port))
                    self._wait_file_diagnostic(marker+".queued",proc,diagnostics)
                    c.sendto(b"TRIGGER_FAIL",("127.0.0.1",port))
                    self._wait_file_diagnostic(marker,proc,diagnostics)
                    open(release,"w").close()
                    self._wait_file_diagnostic(rebound,proc,diagnostics,timeout=20)
                    open(release+".claim","w").close()
                    deadline=time.time()+10
                    count=0
                    while time.time()<deadline:
                        conn=None
                        try:
                            conn=sqlite3.connect(db,timeout=1)
                            count=conn.execute("SELECT COUNT(*) FROM received_chat_messages WHERE receiver_scope=?",
                                               (scope,)).fetchone()[0]
                        except sqlite3.Error:
                            pass
                        finally:
                            if conn is not None:
                                conn.close()
                        if count>=2:break
                        time.sleep(0.03)
                    self.assertEqual(count,1,
                        "the admitted in-flight Message-lane task did not finish its durable claim after rebind")
                    conn=sqlite3.connect(db,timeout=1)
                    try:
                        keys={row[0] for row in conn.execute(
                            "SELECT message_key FROM received_chat_messages WHERE receiver_scope=?",
                            (scope,)).fetchall()}
                    finally:
                        conn.close()
                    self.assertIn("generation-a",keys)
                    self.assertNotIn("generation-b",keys,
                        "queued work from the retired Listener Socket must not enter its handler after rebind")
                    closed_send= os.path.exists(result+".closed-send")
                    self.assertTrue(closed_send,
                        "test did not observe old task attempting ACK through its closed Listener Socket")
                finally:
                    for sock in (a,b,c):
                        if sock:sock.close()
                    if proc.poll() is None:proc.terminate()
                    try:
                        proc.wait(timeout=5)
                    finally:
                        stdout_stream.close()
                        stderr_stream.close()
