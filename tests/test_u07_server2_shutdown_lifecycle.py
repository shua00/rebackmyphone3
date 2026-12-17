"""Deterministic server2 shutdown lifecycle checks for U-07."""
import ast
import importlib.util
import os
from pathlib import Path
import shutil
import signal
import sys
import tempfile
import threading
import time
import unittest
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]


class ObservedEvent:
    def __init__(self):
        self._event = threading.Event()
        self.wait_entered = threading.Event()

    def wait(self, timeout=None):
        self.wait_entered.set()
        return self._event.wait(timeout)

    def set(self):
        self._event.set()

    def clear(self):
        self._event.clear()

    def is_set(self):
        return self._event.is_set()


class FakeSocket:
    def __init__(self):
        self.closed = False

    def close(self):
        self.closed = True


class U07Server2ShutdownTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(prefix="u07-server2-import-")
        cls.root = Path(cls.tmp.name)
        cls.copy = cls.root / "server2.py"
        shutil.copy2(ROOT / "server2.py", cls.copy)
        env_names = ("DF_SERVER2_DIAG_LOG_PATH",)
        cls.previous = {key: os.environ.get(key) for key in env_names}
        os.environ["DF_SERVER2_DIAG_LOG_PATH"] = str(cls.root / "server2.log")
        try:
            sys.path.insert(0, str(ROOT))
            spec = importlib.util.spec_from_file_location("u07_server2", cls.copy)
            cls.module = importlib.util.module_from_spec(spec)
            sys.modules[spec.name] = cls.module
            spec.loader.exec_module(cls.module)
        finally:
            for key, value in cls.previous.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    @classmethod
    def tearDownClass(cls):
        sys.path = [entry for entry in sys.path if entry != str(ROOT)]
        logger = getattr(cls.module, "SERVER2_DIAG_LOGGER", None)
        if logger is not None:
            for handler in list(logger.handlers):
                logger.removeHandler(handler)
                handler.close()
        cls.tmp.cleanup()

    def _configure_worker(self):
        m = self.module
        m._V2_STOP_EVENT = threading.Event()
        m._V2_RECOVERY_WAKE_EVENT = ObservedEvent()
        m._V2_RECOVERY_RETRY_LOCK = threading.Lock()
        m._V2_RECOVERY_RETRY_PEERS = set()
        m._V2_FRAGMENT_WINDOW_PEERS = set()
        m._V2_RECOVERY_SCHEMA_READY = True
        m.UDP_LISTENER_SOCKET = None
        return m

    def test_stop_event_alone_does_not_release_worker_from_indefinite_wait(self):
        m = self._configure_worker()
        worker = threading.Thread(target=m._retry_deferred_v2_peer_recoveries, daemon=True)
        worker.start()
        self.assertTrue(m._V2_RECOVERY_WAKE_EVENT.wait_entered.wait(2))
        m._V2_STOP_EVENT.set()
        time.sleep(0.1)
        self.assertTrue(worker.is_alive(), "worker unexpectedly exited without wake event")
        m._V2_RECOVERY_WAKE_EVENT.set()
        worker.join(2)
        self.assertFalse(worker.is_alive(), "worker did not exit after explicit wake")

    def test_signal_handler_sets_stop_but_not_recovery_wake(self):
        m = self._configure_worker()
        fake_socket = FakeSocket()
        m.UDP_LISTENER_SOCKET = fake_socket
        with self.assertRaises(SystemExit):
            m._handle_process_signal(getattr(signal, "SIGTERM", 15), None)
        self.assertTrue(m._V2_STOP_EVENT.is_set())
        self.assertFalse(m._V2_RECOVERY_WAKE_EVENT.is_set())
        self.assertTrue(fake_socket.closed)

    def test_supervisor_is_invoked_without_stop_event(self):
        m = self._configure_worker()
        captured = {}

        def capture(worker_loop, **kwargs):
            captured.update(kwargs)

        m._V2_RECOVERY_WORKER_STARTED = True
        with mock.patch.object(m, "supervise_recovery_worker", side_effect=capture):
            m._run_v2_recovery_retry_worker()
        self.assertNotIn("stop_event", captured)

    def test_start_server_has_no_finally_resource_shutdown(self):
        source = (ROOT / "server2.py").read_text(encoding="utf-8")
        tree = ast.parse(source)
        start = next(node for node in tree.body
                     if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef))
                     and node.name == "start_server")
        calls = []
        for node in ast.walk(start):
            if isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute):
                calls.append((ast.unparse(node.func.value), node.func.attr))
        self.assertNotIn(("executor", "shutdown"), calls)
        self.assertNotIn(("server", "close"), calls)
        self.assertNotIn(("server", "shutdown"), calls)


if __name__ == "__main__":
    unittest.main()
