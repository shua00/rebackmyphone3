import sqlite3
from contextlib import closing
import tempfile
import time
import unittest
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from unittest.mock import Mock

from lan_p2p_core import (
    LanP2PRecoveryScanError,
    ensure_outbox_retry_schema,
    list_due_outgoing_peers,
    list_known_peer_snapshot,
    persist_outgoing_message,
    next_outgoing_retry_due_at_ms,
    recovery_scan_wait_timeout_seconds,
    record_peer,
    scan_recovery_peer_snapshot,
    recovery_scan_retry_delay_seconds,
    classify_recovery_scan_error,
    process_recovery_work_batch,
    supervise_recovery_worker,
)


class LanP2PRecoveryScanTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.db_path = str(Path(self.temp_dir.name) / "recovery.sqlite3")
        self.assertTrue(ensure_outbox_retry_schema(self.db_path))

    def tearDown(self):
        self.temp_dir.cleanup()

    def test_concurrent_event_flood_coalesces_wakes_without_losing_peer_sets(self):
        import threading

        lock = threading.Lock()
        wake = threading.Event()
        peers = set()
        fragments = set()
        producer_count = 12
        events_per_producer = 1200

        def producer(index):
            for event_index in range(events_per_producer):
                peer_id = "peer-{}".format(event_index % 37)
                fragment_id = "fragment-{}".format((event_index + index) % 19)
                with lock:
                    peers.add(peer_id)
                    fragments.add(fragment_id)
                    wake.set()

        producers = [
            threading.Thread(target=producer, args=(index,))
            for index in range(producer_count)
        ]
        for thread in producers:
            thread.start()
        for thread in producers:
            thread.join(timeout=10)
            self.assertFalse(thread.is_alive(), "event producer did not finish")

        self.assertTrue(wake.wait(1.0))
        with lock:
            wake.clear()
            drained_peers = set(peers)
            drained_fragments = set(fragments)
            peers.clear()
            fragments.clear()
        self.assertEqual(len(drained_peers), 37)
        self.assertEqual(len(drained_fragments), 19)
        self.assertFalse(peers)
        self.assertFalse(fragments)
        self.assertFalse(wake.is_set())

    def test_retry_scheduler_drains_large_due_backlog_then_returns_idle(self):
        now = int(time.time() * 1000)
        with closing(sqlite3.connect(self.db_path)) as connection, connection:
            connection.executemany(
                """INSERT INTO lan_outbox
                   (message_id,sender_scope,sender_peer_id,body,created_at_ms,state)
                   VALUES(?,?,?,?,?,'pending')""",
                [("bulk-msg-{}".format(i), "server2", "sender-node",
                  "payload", now) for i in range(300)])
            connection.executemany(
                """INSERT INTO lan_outbox_targets
                   (message_id,peer_id,status,attempt_count,last_attempt_at)
                   VALUES(?,?,'sent',1,?)""",
                [("bulk-msg-{}".format(i), "bulk-peer-{}".format(i), now - 5000)
                 for i in range(300)])
            connection.executemany(
                """INSERT INTO lan_peers
                   (receiver_scope,peer_id,peer_type,service_id,endpoint_ip,
                    endpoint_port,last_seen_at,last_verified_at,lease_expires_at,status)
                   VALUES('server2',?,'python',?,'192.0.2.20',8888,?,?,?,'active')""",
                [("bulk-peer-{}".format(i), "bulk-peer-{}".format(i),
                  now / 1000.0, now / 1000.0, now / 1000.0 + 300)
                 for i in range(300)])
        due = list_due_outgoing_peers(self.db_path, "server2", limit=500, now_ms=now)
        self.assertEqual(len(due), 300)
        self.assertLessEqual(next_outgoing_retry_due_at_ms(
            self.db_path, "server2", now_ms=now), now)
        with closing(sqlite3.connect(self.db_path)) as connection, connection:
            connection.execute(
                "UPDATE lan_outbox_targets SET status='acked' WHERE message_id LIKE 'bulk-msg-%'")
        self.assertIsNone(next_outgoing_retry_due_at_ms(
            self.db_path, "server2", now_ms=now))

    def test_server_worker_waits_for_events_or_durable_deadlines_not_one_second_polling(self):
        server_source = (Path(__file__).resolve().parents[1] / "server2.py").read_text(
            encoding="utf-8")
        worker_start = server_source.index("def _retry_deferred_v2_peer_recoveries")
        worker_end = server_source.index("def _run_v2_recovery_retry_worker", worker_start)
        worker = server_source[worker_start:worker_end]
        self.assertIn("_V2_RECOVERY_WAKE_EVENT.wait(wait_timeout)", worker)
        self.assertNotIn("_V2_RECOVERY_WAKE_EVENT.wait(1.0)", worker)
        self.assertIn("next_outgoing_retry_due_at_ms", worker)
        send_start = server_source.index("def send_server2_v2_chat_from_outbox")
        send_end = server_source.index("\n\n_V2_PACKET_DISPATCHER", send_start)
        send_path = server_source[send_start:send_end]
        self.assertIn("_wake_retry_scheduler()", send_path)

    def test_rescue2_worker_waits_for_events_or_durable_deadlines_not_one_second_polling(self):
        rescue_source = (Path(__file__).resolve().parents[1] / "rescue2.py").read_text(
            encoding="utf-8")
        worker_start = rescue_source.index("def _retry_deferred_v2_peer_recoveries")
        worker_end = rescue_source.index("def _run_v2_recovery_retry_worker", worker_start)
        worker = rescue_source[worker_start:worker_end]
        self.assertIn("_V2_RECOVERY_WAKE_EVENT.wait(wait_timeout)", worker)
        self.assertNotIn("_V2_RECOVERY_WAKE_EVENT.wait(1.0)", worker)
        self.assertNotIn("time.sleep(4)", worker)
        self.assertIn("next_outgoing_retry_due_at_ms", worker)
        self.assertIn("recovery_scan_wait_timeout_seconds", worker)
        self.assertIn("scan_recovery_peer_snapshot", worker)
        self.assertIn("process_recovery_work_batch", worker)
        self.assertIn("while not _V2_STOP_EVENT.is_set()", worker)

        signal_start = rescue_source.index("def _handle_process_signal")
        signal_end = rescue_source.index("def _install_shutdown_handlers", signal_start)
        self.assertIn("_V2_RECOVERY_WAKE_EVENT.set()", rescue_source[signal_start:signal_end])

        listener_start = rescue_source.index("def udp_listener")
        listener_end = rescue_source.index("def ", listener_start + 10)
        listener = rescue_source[listener_start:listener_end]
        publish = listener.index("UDP_LISTENER_SOCKET = sock")
        self.assertIn("_V2_RECOVERY_WAKE_EVENT.set()", listener[publish:publish + 180])

    def test_idle_ledger_has_no_scheduled_retry_or_poll_timeout(self):
        self.assertIsNone(next_outgoing_retry_due_at_ms(self.db_path, "server2"))
        self.assertIsNone(recovery_scan_wait_timeout_seconds(None, now_ms=1000))

    def test_retry_scheduler_tracks_persisted_attempt_backoff(self):
        now = int(time.time() * 1000)
        self.assertTrue(persist_outgoing_message(
            self.db_path, "server2", "sender-node", "scheduled-retry",
            "payload", ["peer-node"], created_at_ms=now))
        self.assertTrue(record_peer(
            self.db_path, "server2", "peer-node", "python", "peer-node",
            "192.0.2.10", 8888, status="active"))
        with closing(sqlite3.connect(self.db_path)) as connection, connection:
            connection.execute(
                "UPDATE lan_outbox_targets SET attempt_count=1,last_attempt_at=? "
                "WHERE message_id=? AND peer_id=?",
                (now, "scheduled-retry", "peer-node"))
        deadline = next_outgoing_retry_due_at_ms(self.db_path, "server2", now_ms=now)
        self.assertEqual(deadline, now + 1500)
        self.assertEqual(
            recovery_scan_wait_timeout_seconds(deadline, now_ms=now), 1.5)
        self.assertEqual(
            recovery_scan_wait_timeout_seconds(deadline, now_ms=now + 2000), 0.0)

    def test_retry_scheduler_tracks_exhausted_peer_cooldown(self):
        now = int(time.time() * 1000)
        self.assertTrue(persist_outgoing_message(
            self.db_path, "server2", "sender-node", "scheduled-cooldown",
            "payload", ["peer-cooldown"], created_at_ms=now))
        with closing(sqlite3.connect(self.db_path)) as connection, connection:
            connection.execute(
                "UPDATE lan_outbox_targets SET attempt_count=8,last_recovery_at_ms=? "
                "WHERE message_id=? AND peer_id=?",
                (now, "scheduled-cooldown", "peer-cooldown"))
        deadline = next_outgoing_retry_due_at_ms(self.db_path, "server2", now_ms=now)
        self.assertEqual(deadline, now + 60_000)

    def test_closed_listener_skips_database_scans(self):
        due = Mock(side_effect=AssertionError("due scan must not run"))
        known = Mock(side_effect=AssertionError("known scan must not run"))
        result = scan_recovery_peer_snapshot(
            self.db_path, "server2", {"event-peer"}, {"fragment-peer"},
            socket_is_open=lambda: False,
            due_peer_loader=due, known_peer_loader=known)
        self.assertIsNone(result)
        due.assert_not_called()
        known.assert_not_called()

    def test_empty_scan_does_not_run_known_peer_query(self):
        known = Mock(side_effect=AssertionError("unneeded known-peer query"))
        result = scan_recovery_peer_snapshot(
            self.db_path, "server2", socket_is_open=lambda: True,
            due_peer_loader=lambda *args, **kwargs: [],
            known_peer_loader=known)
        self.assertEqual(result, (set(), {}))
        known.assert_not_called()

    def test_due_query_failure_reports_exact_stage_and_preserves_cause(self):
        failure = sqlite3.OperationalError("database is locked")
        with self.assertRaises(LanP2PRecoveryScanError) as raised:
            scan_recovery_peer_snapshot(
                self.db_path, "server2", socket_is_open=lambda: True,
                due_peer_loader=Mock(side_effect=failure))
        self.assertEqual(raised.exception.stage, "list_due_outgoing_peers")
        self.assertIs(raised.exception.__cause__, failure)

    def test_known_peer_query_failure_reports_exact_stage_and_preserves_cause(self):
        failure = sqlite3.OperationalError("database is unavailable")
        with self.assertRaises(LanP2PRecoveryScanError) as raised:
            scan_recovery_peer_snapshot(
                self.db_path, "server2", {"event-peer"},
                socket_is_open=lambda: True,
                due_peer_loader=lambda *args, **kwargs: [],
                known_peer_loader=Mock(side_effect=failure))
        self.assertEqual(raised.exception.stage, "list_known_peer_snapshot")
        self.assertIs(raised.exception.__cause__, failure)

    def test_failure_classification_distinguishes_transient_and_persistent_causes(self):
        transient = LanP2PRecoveryScanError("list_due_outgoing_peers")
        transient.__cause__ = sqlite3.OperationalError("database is locked")
        self.assertEqual(classify_recovery_scan_error(transient), "transient")

        busy = sqlite3.OperationalError("database is busy")
        self.assertEqual(classify_recovery_scan_error(busy), "transient")

        unavailable = sqlite3.OperationalError("no such table: lan_peers")
        self.assertEqual(classify_recovery_scan_error(unavailable), "persistent")

        malformed = sqlite3.ProgrammingError("incorrect number of bindings")
        self.assertEqual(classify_recovery_scan_error(malformed), "persistent")

        self.assertEqual(classify_recovery_scan_error(RuntimeError("unknown")), "unknown")

    def test_persistent_failures_use_slower_bounded_retry_schedule(self):
        delays = [recovery_scan_retry_delay_seconds(
            n, base_seconds=10.0, max_seconds=60.0) for n in range(1, 6)]
        self.assertEqual(delays, [10.0, 20.0, 40.0, 60.0, 60.0])

    def test_retry_backoff_is_exponential_and_capped(self):
        self.assertEqual(
            [recovery_scan_retry_delay_seconds(n) for n in range(1, 7)],
            [1.0, 2.0, 4.0, 8.0, 15.0, 15.0])
        self.assertEqual(recovery_scan_retry_delay_seconds(1, base_seconds=0.2), 0.2)
        self.assertEqual(recovery_scan_retry_delay_seconds(5, base_seconds=0.2), 3.2)
        self.assertEqual(recovery_scan_retry_delay_seconds(0), 1.0)
        self.assertEqual(recovery_scan_retry_delay_seconds("invalid"), 1.0)

    def test_scan_failure_does_not_mutate_caller_owned_pending_sets(self):
        pending = {"event-peer"}
        fragments = {"fragment-peer"}
        with self.assertRaises(LanP2PRecoveryScanError):
            scan_recovery_peer_snapshot(
                self.db_path, "server2", pending, fragments,
                socket_is_open=lambda: True,
                due_peer_loader=Mock(side_effect=sqlite3.OperationalError("database is busy")))
        self.assertEqual(pending, {"event-peer"})
        self.assertEqual(fragments, {"fragment-peer"})

    def test_worker_supervisor_restarts_after_exception_and_unexpected_return(self):
        stop_event = __import__("threading").Event()
        calls = []
        errors = []
        delays = []

        def worker_loop():
            calls.append(len(calls) + 1)
            if len(calls) == 1:
                raise RuntimeError("worker loop crashed")
            if len(calls) == 3:
                stop_event.set()

        supervise_recovery_worker(
            worker_loop, stop_event=stop_event, on_error=errors.append,
            restart_delay_seconds=1.0, sleep_fn=delays.append)
        self.assertEqual(calls, [1, 2, 3])
        self.assertEqual(len(errors), 1)
        self.assertIsInstance(errors[0], RuntimeError)
        self.assertEqual(delays, [1.0, 1.0])

    def test_worker_supervisor_stops_without_an_extra_restart(self):
        stop_event = __import__("threading").Event()
        calls = []
        def worker_loop():
            calls.append("run")
            stop_event.set()
        supervise_recovery_worker(
            worker_loop, stop_event=stop_event, sleep_fn=lambda _: self.fail("must not sleep"))
        self.assertEqual(calls, ["run"])

    def test_recovery_batch_stress_preserves_all_items_across_repeated_failures(self):
        total = 2500
        attempts = {}
        completed = set()
        pending = ["peer-{}".format(index) for index in range(total)]
        failure_budget = {"peer-{}".format(index): 1 for index in range(0, total, 113)}

        passes = 0
        while pending:
            passes += 1
            self.assertLessEqual(passes, 40)
            def handler(peer_id):
                attempts[peer_id] = attempts.get(peer_id, 0) + 1
                if failure_budget.get(peer_id, 0):
                    failure_budget[peer_id] -= 1
                    raise OSError("injected transient worker failure")
                completed.add(peer_id)
            processed, deferred, error = process_recovery_work_batch(pending, handler)
            self.assertTrue(set(processed).issubset(completed))
            self.assertTrue(set(processed).isdisjoint(deferred))
            pending = deferred
            if error is not None:
                self.assertIsInstance(error, OSError)
        self.assertEqual(len(completed), total)
        self.assertEqual(set(attempts), {"peer-{}".format(i) for i in range(total)})
        self.assertTrue(all(count <= 2 for count in attempts.values()))
        self.assertGreater(passes, 1)

    def test_batch_failure_returns_current_and_remaining_work_for_requeue(self):
        visited = []
        def handler(item):
            visited.append(item)
            if item == "peer-c":
                raise RuntimeError("simulated send failure")

        completed, deferred, error = process_recovery_work_batch(
            ["peer-a", "peer-b", "peer-c", "peer-d", "peer-e"], handler)
        self.assertEqual(completed, ["peer-a", "peer-b"])
        self.assertEqual(deferred, ["peer-c", "peer-d", "peer-e"])
        self.assertIsInstance(error, RuntimeError)
        self.assertEqual(visited, ["peer-a", "peer-b", "peer-c"])

    def test_batch_success_consumes_all_items_without_requeue(self):
        visited = []
        completed, deferred, error = process_recovery_work_batch(
            ["fragment-a", "fragment-b", "fragment-c"], visited.append)
        self.assertEqual(completed, ["fragment-a", "fragment-b", "fragment-c"])
        self.assertEqual(deferred, [])
        self.assertIsNone(error)
        self.assertEqual(visited, completed)

    def test_batch_retry_can_complete_deferred_suffix_on_next_pass(self):
        first_pass, deferred, first_error = process_recovery_work_batch(
            ["peer-a", "peer-b", "peer-c"],
            lambda item: (_ for _ in ()).throw(OSError("temporary socket error"))
            if item == "peer-b" else None)
        self.assertEqual(first_pass, ["peer-a"])
        self.assertEqual(deferred, ["peer-b", "peer-c"])
        self.assertIsInstance(first_error, OSError)

        second_pass, still_deferred, second_error = process_recovery_work_batch(
            deferred, lambda item: None)
        self.assertEqual(second_pass, ["peer-b", "peer-c"])
        self.assertEqual(still_deferred, [])
        self.assertIsNone(second_error)

    def test_concurrent_recovery_scans_and_peer_updates_remain_consistent(self):
        self.assertTrue(record_peer(
            self.db_path, "server2", "peer-seed", "android", "android-main",
            "192.0.2.10", 8888, "active"))

        def scan_many(_):
            for _ in range(20):
                pending, known = scan_recovery_peer_snapshot(
                    self.db_path, "server2", {"peer-seed"},
                    socket_is_open=lambda: True)
                self.assertIn("peer-seed", pending)
                self.assertIn("peer-seed", known)

        def update_many(worker):
            for index in range(12):
                peer_id = "peer-{}-{}".format(worker, index)
                self.assertTrue(record_peer(
                    self.db_path, "server2", peer_id, "android", "android-main",
                    "192.0.2.{}".format((index % 200) + 1), 8888, "active"))

        with ThreadPoolExecutor(max_workers=7) as executor:
            futures = [executor.submit(scan_many, index) for index in range(5)]
            futures.extend(executor.submit(update_many, index) for index in range(2))
            for future in futures:
                future.result(timeout=20)

        snapshot = list_known_peer_snapshot(self.db_path, "server2", limit=500)
        self.assertGreaterEqual(len(snapshot), 25)
        self.assertEqual(list_due_outgoing_peers(self.db_path, "server2", limit=500), [])


if __name__ == "__main__":
    unittest.main()
