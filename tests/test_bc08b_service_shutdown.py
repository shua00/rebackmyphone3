import os
import shutil
import signal
import socket
import sqlite3
import subprocess
import sys
import tempfile
import threading
import time
import unittest
import urllib.request
from pathlib import Path

_REPO_ROOT = Path(__file__).resolve().parents[1]
if str(_REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(_REPO_ROOT))

from lan_p2p_core import BoundedPacketDispatcher, encode_packet

_SECRET = "your_private_secret_key"
_SERVICES = ("chat.py", "rescue2.py", "server2.py")
_RUNTIME_FILES = (
    "chat.py", "rescue2.py", "server2.py",
    "lan_p2p_core.py", "lan_p2p_network_paths.py", "build_identity.py",
)


def _wait_until(predicate, timeout, description):
    deadline = time.monotonic() + timeout
    last_error = None
    while time.monotonic() < deadline:
        try:
            value = predicate()
            if value:
                return value
        except Exception as exc:
            last_error = exc
        time.sleep(0.1)
    raise AssertionError("Timed out waiting for " + description +
                         (": " + repr(last_error) if last_error else ""))


def _http_get(url):
    with urllib.request.urlopen(url, timeout=2) as response:
        return response.status, response.read()


class BoundedPacketDispatcherShutdownTests(unittest.TestCase):
    def test_close_drains_accepted_packets_and_rejects_late_packets(self):
        entered = threading.Event()
        release = threading.Event()
        handled = []
        def handler(packet, sock, addr):
            entered.set()
            release.wait(2)
            handled.append(packet["message_id"])

        dispatcher = BoundedPacketDispatcher(handler, "bc08b-close")
        self.assertTrue(dispatcher.submit({"type": "chat.message", "message_id": "one"}, None, None))
        self.assertTrue(entered.wait(2), "dispatcher worker did not start")
        result = []
        closer = threading.Thread(target=lambda: result.append(dispatcher.close(3)))
        closer.start()
        self.assertFalse(dispatcher.submit(
            {"type": "chat.message", "message_id": "late"}, None, None))
        release.set()
        closer.join(4)
        self.assertFalse(closer.is_alive(), "dispatcher close did not return")
        self.assertEqual([True], result)
        self.assertEqual(["one"], handled)
        self.assertTrue(dispatcher.close(1))

    def test_submit_close_race_never_strands_an_accepted_packet(self):
        handled = []
        handled_lock = threading.Lock()
        def handler(packet, sock, addr):
            with handled_lock:
                handled.append(packet["message_id"])

        dispatcher = BoundedPacketDispatcher(
            handler, "bc08b-race", ack_capacity=256,
            peer_capacity=256, message_capacity=256)
        accepted = []
        accepted_lock = threading.Lock()
        start = threading.Barrier(5)

        def producer(prefix):
            start.wait()
            for index in range(50):
                ok = dispatcher.submit(
                    {"type": "chat.message", "message_id": prefix + str(index)},
                    None, None)
                if ok:
                    with accepted_lock:
                        accepted.append(prefix + str(index))

        producers = [threading.Thread(target=producer, args=(str(i) + "-",))
                     for i in range(4)]
        for thread in producers:
            thread.start()
        start.wait()
        for thread in producers:
            thread.join(3)
        self.assertTrue(all(not thread.is_alive() for thread in producers))
        self.assertTrue(dispatcher.close(5))
        self.assertEqual(set(accepted), set(handled))
        self.assertFalse(dispatcher.submit(
            {"type": "chat.message", "message_id": "after-close"}, None, None))


class ThreeServiceGracefulShutdownTests(unittest.TestCase):
    def _start(self, name, root, logs):
        log_path = root / (name.replace(".", "-") + ".log")
        log_handle = open(log_path, "w", encoding="utf-8")
        env = os.environ.copy()
        env["PYTHONPATH"] = str(root) + os.pathsep + str(_REPO_ROOT)
        env["PYTHONUNBUFFERED"] = "1"
        env["PYTHONIOENCODING"] = "utf-8"
        env["NO_PROXY"] = "127.0.0.1,localhost"
        env["no_proxy"] = "127.0.0.1,localhost"
        kwargs = {}
        if os.name == "nt":
            kwargs["creationflags"] = subprocess.CREATE_NEW_PROCESS_GROUP
        else:
            kwargs["start_new_session"] = True
        process = subprocess.Popen(
            [sys.executable, "-u", str(root / name)],
            cwd=str(root), env=env, stdin=subprocess.PIPE,
            stdout=log_handle, stderr=subprocess.STDOUT, **kwargs)
        process._bc08b_log_path = log_path
        process._bc08b_log_handle = log_handle
        logs.append(process)
        return process

    def _stop_signal(self, process):
        if process.poll() is not None:
            return
        if os.name == "nt":
            process.send_signal(signal.CTRL_BREAK_EVENT)
        else:
            process.send_signal(signal.SIGINT)

    def _assert_port_released(self, port, kind):
        sock = socket.socket(socket.AF_INET,
                             socket.SOCK_DGRAM if kind == "udp" else socket.SOCK_STREAM)
        try:
            if kind == "tcp":
                sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            sock.bind(("127.0.0.1", port))
        finally:
            sock.close()

    def _wait_for_udp_listener(self, process, description, timeout=20):
        log_path = process._bc08b_log_path
        _wait_until(
            lambda: "UDP 监听已启动" in Path(log_path).read_text(
                encoding="utf-8", errors="replace"),
            timeout, description)

    def _wait_for_process_exit(self, process):
        # server2 has a bounded 5s recovery + 10s dispatcher + 30s HTTP drain
        # window; keep the test deadline beyond that production shutdown bound.
        timeout = 55 if str(process.args[-1]).endswith("server2.py") else 25
        try:
            process.wait(timeout=timeout)
        except subprocess.TimeoutExpired as exc:
            log_text = Path(process._bc08b_log_path).read_text(
                encoding="utf-8", errors="replace")
            raise AssertionError(
                str(exc) + "\\nprocess log tail:\\n" + log_text[-12000:]) from exc

    def test_three_services_drain_workers_persisted_messages_and_release_ports(self):
        with tempfile.TemporaryDirectory(prefix="bc08b-") as temp:
            root = Path(temp)
            for name in _RUNTIME_FILES:
                shutil.copy2(_REPO_ROOT / name, root / name)

            processes = []
            try:
                # Start chat first so its standalone UDP listener is exercised.
                chat = self._start("chat.py", root, processes)
                _wait_until(lambda: _http_get("http://127.0.0.1:8082/")[0] == 200,
                            20, "chat HTTP listener")
                self._wait_for_udp_listener(chat, "chat UDP listener")
                server = self._start("server2.py", root, processes)
                _wait_until(lambda: _http_get("http://127.0.0.1:8081/health")[0] in (200, 503),
                            25, "server2 health listener")
                _wait_until(lambda: _http_get("http://127.0.0.1:8080/health")[0] == 200,
                            25, "server2 business HTTP listener")
                self._wait_for_udp_listener(server, "server2 UDP listener")
                rescue = self._start("rescue2.py", root, processes)
                try:
                    _wait_until(lambda: _http_get("http://127.0.0.1:9090/")[0] == 200,
                                25, "rescue2 HTTP receiver")
                except AssertionError as exc:
                    rescue_log = Path(rescue._bc08b_log_path).read_text(
                        encoding="utf-8", errors="replace")
                    raise AssertionError(
                        str(exc) + "\nrescue2 process poll=" + repr(rescue.poll())
                        + "\nrescue2 startup log:\n" + rescue_log[-12000:]) from exc
                self._wait_for_udp_listener(rescue, "rescue2 UDP listener")

                # Send an authenticated message from a source port accepted by all
                # three production ingress paths, then wait for durable commit.
                packet = {
                    "type": "chat.message",
                    "sender_peer_id": "bc08b-shutdown-sender",
                    "sender_peer_type": "bc08b-test",
                    "service_id": "bc08b-shutdown-sender",
                    "target_peer_id": "*",
                    "message_id": "bc08b-durable-before-shutdown",
                    "created_at_ms": int(time.time() * 1000),
                    "display_name": "BC08B",
                    "body": "committed before graceful shutdown",
                }
                raw = encode_packet(packet, _SECRET)
                sender = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
                try:
                    sender.bind(("127.0.0.1", 8888))
                    for port in (8887, 8889, 8890):
                        sender.sendto(raw, ("127.0.0.1", port))
                finally:
                    sender.close()

                chat_db = root / "chat_history.sqlite3"
                shared_db = root / "chat_dedup.sqlite3"
                last_durable_state = {}

                def durable_rows():
                    found = {}
                    for scope, db in (("chat.py", chat_db),
                                      ("server2", shared_db),
                                      ("rescue2", shared_db)):
                        if not db.exists():
                            last_durable_state.clear()
                            last_durable_state.update(found)
                            return None
                        try:
                            conn = sqlite3.connect(str(db), timeout=1)
                        except sqlite3.OperationalError:
                            last_durable_state.clear()
                            last_durable_state.update(found)
                            return None
                        try:
                            row = conn.execute(
                                "SELECT COUNT(*) FROM received_chat_messages "
                                "WHERE receiver_scope=? AND sender=? AND message_key=?",
                                (scope, "bc08b-shutdown-sender",
                                 "bc08b-durable-before-shutdown")).fetchone()
                            found[scope] = row[0]
                        except sqlite3.OperationalError:
                            last_durable_state.clear()
                            last_durable_state.update(found)
                            return None
                        finally:
                            conn.close()
                    last_durable_state.clear()
                    last_durable_state.update(found)
                    return found if all(value == 1 for value in found.values()) else None

                try:
                    durable_result = _wait_until(
                        durable_rows, 20, "durable message commit on all services")
                except AssertionError as exc:
                    process_diagnostics = []
                    for process in processes:
                        log_text = Path(process._bc08b_log_path).read_text(
                            encoding="utf-8", errors="replace")
                        process_diagnostics.append(
                            str(process.args[-1]) + " poll=" + repr(process.poll())
                            + "\n" + log_text[-6000:])
                    raise AssertionError(
                        str(exc) + "\nper-service durable rows="
                        + repr(last_durable_state) + "\nprocess logs:\n"
                        + "\n".join(process_diagnostics)) from exc
                self.assertEqual({"chat.py": 1, "server2": 1, "rescue2": 1},
                                 durable_result)

                # Rescue2 exits through its real menu; the other foreground
                # servers receive the same console interrupt used by operators.
                rescue.stdin.write(b"0\n")
                rescue.stdin.flush()
                self._stop_signal(chat)
                self._stop_signal(server)

                for process in processes:
                    self._wait_for_process_exit(process)
                    process._bc08b_log_handle.close()
                    self.assertEqual(0, process.returncode,
                                     Path(process._bc08b_log_path).read_text(
                                         encoding="utf-8", errors="replace")[-10000:])

                server_log = Path(server._bc08b_log_path).read_text(
                    encoding="utf-8", errors="replace")
                self.assertIn("server2 graceful shutdown complete", server_log)
                rescue_log = Path(rescue._bc08b_log_path).read_text(
                    encoding="utf-8", errors="replace")
                self.assertNotIn("shutdown deadline exceeded", rescue_log)
                chat_log = Path(chat._bc08b_log_path).read_text(
                    encoding="utf-8", errors="replace")
                self.assertNotIn("shutdown deadline exceeded", chat_log)

                # A clean process exit must leave durable rows readable and
                # every TCP/UDP listener port immediately reusable.
                self.assertEqual({"chat.py": 1, "server2": 1, "rescue2": 1},
                                 durable_rows())
                for db in (chat_db, shared_db, root / "track_history.db"):
                    conn = sqlite3.connect(str(db), timeout=2)
                    try:
                        self.assertEqual(("ok",), conn.execute("PRAGMA integrity_check").fetchone())
                    finally:
                        conn.close()
                for port in (8887, 8889, 8890):
                    self._assert_port_released(port, "udp")
                for port in (8080, 8081, 8082, 9090):
                    self._assert_port_released(port, "tcp")
            finally:
                for process in reversed(processes):
                    if process.poll() is None:
                        try:
                            if process.args[-1].endswith("rescue2.py"):
                                process.stdin.write(b"0\n")
                                process.stdin.flush()
                            else:
                                self._stop_signal(process)
                            process.wait(timeout=10)
                        except Exception:
                            process.kill()
                            process.wait(timeout=5)
                    if not process._bc08b_log_handle.closed:
                        process._bc08b_log_handle.close()


if __name__ == "__main__":
    unittest.main(verbosity=2)
