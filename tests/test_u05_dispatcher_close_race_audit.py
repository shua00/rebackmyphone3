"""U-05 deterministic submit/close race reproduction for BoundedPacketDispatcher."""
import threading
import unittest
from pathlib import Path

from lan_p2p_core import BoundedPacketDispatcher


ROOT = Path(__file__).resolve().parents[1]


class U05DispatcherCloseRaceAuditTests(unittest.TestCase):
    def test_submit_can_return_true_after_close_has_joined_all_workers(self):
        lanes = (
            ("chat.ack", "_ack_queue"),
            ("peer.hello", "_peer_queue"),
            ("chat.message", "_message_queue"),
        )
        for packet_type, queue_name in lanes:
            with self.subTest(packet_type=packet_type):
                handled = []
                dispatcher = BoundedPacketDispatcher(
                    lambda envelope, sock, addr: handled.append(envelope["type"]),
                    "u05-" + packet_type.replace(".", "-"),
                    ack_capacity=4, peer_capacity=4, message_capacity=4)
                entered_put = threading.Event()
                release_put = threading.Event()
                result = []
                target_queue = getattr(dispatcher, queue_name)
                original_put_nowait = target_queue.put_nowait

                def blocked_put(item):
                    entered_put.set()
                    if not release_put.wait(3):
                        raise RuntimeError("test barrier timed out")
                    return original_put_nowait(item)

                target_queue.put_nowait = blocked_put
                submit_thread = threading.Thread(
                    target=lambda: result.append(dispatcher.submit(
                        {"type": packet_type, "audit": "u05"},
                        object(), ("127.0.0.1", 8887))),
                    daemon=True)
                try:
                    self.assertTrue(dispatcher.start(timeout_seconds=1.0))
                    submit_thread.start()
                    self.assertTrue(entered_put.wait(1.0),
                                    "submit must pause after its closed check and before queue insertion")

                    # close() sees every queue empty, sets closed, and joins all workers.
                    dispatcher.close(timeout_seconds=2.0)
                    self.assertTrue(all(not worker.is_alive() for worker in dispatcher._workers))

                    # The in-flight submit resumes after every worker has exited.
                    release_put.set()
                    submit_thread.join(2.0)
                    self.assertFalse(submit_thread.is_alive())
                    self.assertEqual([True], result,
                                     "submit reports success even though no worker can consume it")
                    self.assertEqual([], handled)
                    self.assertEqual(1, target_queue.qsize())
                    self.assertEqual(1, target_queue.unfinished_tasks)
                finally:
                    release_put.set()
                    if submit_thread.ident is not None:
                        submit_thread.join(2.0)
                    dispatcher.close(timeout_seconds=1.0)

    def test_submit_before_close_is_consumed_and_submit_after_close_is_rejected(self):
        handled = []
        handled_event = threading.Event()

        def handler(envelope, sock, addr):
            handled.append(envelope["type"])
            handled_event.set()

        dispatcher = BoundedPacketDispatcher(handler, "u05-controls")
        try:
            self.assertTrue(dispatcher.submit(
                {"type": "chat.message", "audit": "before-close"},
                object(), ("127.0.0.1", 8887)))
            self.assertTrue(handled_event.wait(1.0))
        finally:
            dispatcher.close(timeout_seconds=1.0)

        self.assertEqual(["chat.message"], handled)
        self.assertFalse(dispatcher.submit(
            {"type": "chat.message", "audit": "after-close"},
            object(), ("127.0.0.1", 8887)))

    def test_all_three_python_services_submit_from_udp_listener_and_close_at_shutdown(self):
        for filename in ("server2.py", "rescue2.py", "chat.py"):
            with self.subTest(service=filename):
                source = (ROOT / filename).read_text(encoding="utf-8")
                self.assertIn("_V2_PACKET_DISPATCHER.submit(envelope", source)
                self.assertIn("atexit.register(_V2_PACKET_DISPATCHER.close)", source)
                self.assertIn("def udp_listener():", source)
                listener = source[source.index("def udp_listener():"):]
                listener = listener.split("\ndef ", 1)[0]
                self.assertIn("_V2_PACKET_DISPATCHER.submit(envelope", listener)
                self.assertIn("_V2_STOP_EVENT.is_set()", listener)


if __name__ == "__main__":
    unittest.main()
