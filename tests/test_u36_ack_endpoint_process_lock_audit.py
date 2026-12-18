import concurrent.futures
import multiprocessing
import os
import tempfile
import threading
import unittest

import lan_p2p_core as core


SENDER_PEER = "u36-sender"
TARGET_PEER = "u36-target"
ENDPOINT_IP = "192.0.2.36"
ENDPOINT_PORT = 8888
NOW_MS = 1_800_000_000_000


def _child_check_ack_route(send_pipe, db_path, sender_scope, message_id, peer_id):
    # Spawn starts a new interpreter and imports a new module-level RLock.
    import lan_p2p_core as child_core
    try:
        send_pipe.send(child_core.outgoing_ack_endpoint_matches(
            db_path, sender_scope, message_id, peer_id, ENDPOINT_IP, ENDPOINT_PORT))
    finally:
        send_pipe.close()


def _prepare_sent_target(db_path, sender_scope, message_id):
    if not core.persist_outgoing_message(
            db_path, sender_scope, SENDER_PEER, message_id, "u36 payload",
            [TARGET_PEER], created_at_ms=NOW_MS):
        raise AssertionError("could not create Outbox target")
    if not core.mark_outgoing_attempt(
            db_path, message_id, TARGET_PEER, ENDPOINT_IP, ENDPOINT_PORT):
        raise AssertionError("could not reserve send attempt")


class U36AckEndpointProcessLockTests(unittest.TestCase):
    def test_process_local_lock_does_not_cover_same_scope_cross_process_send_window(self):
        with tempfile.TemporaryDirectory(prefix="u36-ack-race-") as directory:
            db_path = os.path.join(directory, "shared.sqlite3")
            message_id = "u36-server2-message"
            sender_scope = "server2"
            _prepare_sent_target(db_path, sender_scope, message_id)

            send_entered = threading.Event()
            release_send = threading.Event()

            class BlockingSocket:
                def sendto(self, payload, destination):
                    self.assert_payload = bool(payload)
                    self.assert_destination = destination
                    send_entered.set()
                    if not release_send.wait(5):
                        raise AssertionError("test did not release blocked sendto")

            blocking_socket = BlockingSocket()
            executor = concurrent.futures.ThreadPoolExecutor(max_workers=2)
            child = None
            recv_pipe = send_pipe = None
            try:
                send_future = executor.submit(
                    core.send_outgoing_packet, blocking_socket, b"signed packet",
                    (ENDPOINT_IP, ENDPOINT_PORT), db_path, sender_scope,
                    message_id, TARGET_PEER)
                self.assertTrue(send_entered.wait(3),
                                "send_outgoing_packet must hold the process lock around sendto")

                # A second process has a distinct threading.RLock and can inspect the
                # shared DB while the first process is between sendto and endpoint commit.
                context = multiprocessing.get_context("spawn")
                recv_pipe, send_pipe = context.Pipe(duplex=False)
                child = context.Process(
                    target=_child_check_ack_route,
                    args=(send_pipe, db_path, sender_scope, message_id, TARGET_PEER))
                child.start()
                self.assertTrue(recv_pipe.poll(5), "child ACK-route check timed out")
                child_match = recv_pipe.recv()
                child.join(5)
                self.assertEqual(0, child.exitcode)
                self.assertFalse(child_match,
                                 "other process observes no successful-send endpoint before commit")

                # A same-process ACK reader waits on the shared RLock, then sees the
                # committed endpoint; this is the protection the lock actually provides.
                same_process_ack = executor.submit(
                    core.outgoing_ack_endpoint_matches,
                    db_path, sender_scope, message_id, TARGET_PEER,
                    ENDPOINT_IP, ENDPOINT_PORT)
                release_send.set()
                self.assertTrue(send_future.result(timeout=5))
                self.assertTrue(same_process_ack.result(timeout=5))
                self.assertTrue(core.outgoing_ack_endpoint_matches(
                    db_path, sender_scope, message_id, TARGET_PEER,
                    ENDPOINT_IP, ENDPOINT_PORT))
            finally:
                release_send.set()
                if child is not None and child.is_alive():
                    child.terminate()
                    child.join(2)
                if recv_pipe is not None:
                    recv_pipe.close()
                if send_pipe is not None:
                    send_pipe.close()
                executor.shutdown(wait=True, cancel_futures=True)

    def test_server2_and_rescue2_sender_scopes_isolate_shared_database_rows(self):
        with tempfile.TemporaryDirectory(prefix="u36-scope-isolation-") as directory:
            db_path = os.path.join(directory, "chat_dedup.sqlite3")
            server_message = "u36-server2-message"
            rescue_message = "u36-rescue2-message"
            _prepare_sent_target(db_path, "server2", server_message)
            _prepare_sent_target(db_path, "rescue2", rescue_message)

            self.assertTrue(core.record_successful_send_endpoint(
                db_path, "server2", server_message, TARGET_PEER,
                ENDPOINT_IP, ENDPOINT_PORT))
            self.assertTrue(core.record_successful_send_endpoint(
                db_path, "rescue2", rescue_message, TARGET_PEER,
                ENDPOINT_IP, ENDPOINT_PORT))

            self.assertTrue(core.outgoing_ack_endpoint_matches(
                db_path, "server2", server_message, TARGET_PEER,
                ENDPOINT_IP, ENDPOINT_PORT))
            self.assertTrue(core.outgoing_ack_endpoint_matches(
                db_path, "rescue2", rescue_message, TARGET_PEER,
                ENDPOINT_IP, ENDPOINT_PORT))
            self.assertFalse(core.outgoing_ack_endpoint_matches(
                db_path, "rescue2", server_message, TARGET_PEER,
                ENDPOINT_IP, ENDPOINT_PORT))
            self.assertFalse(core.outgoing_ack_endpoint_matches(
                db_path, "server2", rescue_message, TARGET_PEER,
                ENDPOINT_IP, ENDPOINT_PORT))

            # Peer rows are likewise namespaced by receiver_scope in the composite key.
            self.assertTrue(core.record_peer(
                db_path, "server2", TARGET_PEER, "android", "android-main",
                ENDPOINT_IP, ENDPOINT_PORT, "active"))
            self.assertTrue(core.record_peer(
                db_path, "rescue2", TARGET_PEER, "desktop", "rescue2",
                ENDPOINT_IP, ENDPOINT_PORT, "active"))
            import sqlite3
            with sqlite3.connect(db_path) as conn:
                rows = conn.execute(
                    "SELECT receiver_scope,peer_type FROM lan_peers "
                    "WHERE peer_id=? ORDER BY receiver_scope", (TARGET_PEER,)).fetchall()
            self.assertEqual([("rescue2", "desktop"), ("server2", "android")], rows)


if __name__ == "__main__":
    unittest.main()
