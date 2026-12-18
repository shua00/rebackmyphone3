import json
import os
import statistics
import tempfile
import time
import unittest

import lan_p2p_core as core


ACK_COUNT = 128
ROUNDS = 3
SENDER_SCOPE = "u35-benchmark"
SENDER_ID = "peer-u35-sender"
TARGET_ID = "peer-u35-target"
ENDPOINT_IP = "192.0.2.35"
ENDPOINT_PORT = 8888
NOW_MS = 1_800_000_000_000


def _prepare_database(path, message_id):
    body = "x" * (core.CHAT_FRAGMENT_RAW_BYTES * (ACK_COUNT - 1) + 1)
    if not core.persist_outgoing_message(
            path, SENDER_SCOPE, SENDER_ID, message_id, body, [TARGET_ID],
            created_at_ms=NOW_MS):
        raise AssertionError("could not prepare benchmark Outbox row")
    if not core.initialize_outgoing_fragment_progress(
            path, message_id, TARGET_ID, ACK_COUNT):
        raise AssertionError("could not initialize benchmark fragment bitmap")


def _measure(path, message_id, skip_repeated_schema_check):
    counters = {
        "connections": 0,
        "ensure_calls": 0,
        "pragma_table_info": 0,
    }
    original_connect = core.sqlite3.connect
    original_ensure = core.ensure_outbox_retry_schema

    def trace(sql):
        normalized = sql.strip().upper()
        if normalized.startswith("PRAGMA TABLE_INFO"):
            counters["pragma_table_info"] += 1

    def counted_connect(*args, **kwargs):
        counters["connections"] += 1
        connection = original_connect(*args, **kwargs)
        connection.set_trace_callback(trace)
        return connection

    def counted_ensure(db_path):
        counters["ensure_calls"] += 1
        return original_ensure(db_path)

    core.sqlite3.connect = counted_connect
    core.ensure_outbox_retry_schema = (
        (lambda _db_path: True) if skip_repeated_schema_check else counted_ensure
    )
    started = time.perf_counter_ns()
    try:
        for index in range(ACK_COUNT):
            bitmap = core.record_outgoing_fragment_ack(
                path, SENDER_SCOPE, message_id, TARGET_ID, index,
                ENDPOINT_IP, ENDPOINT_PORT, now_ms=NOW_MS + index)
            if bitmap is None or len(bitmap) != ACK_COUNT or bitmap[index] != "1":
                raise AssertionError("fragment ACK was not durably recorded at index %d" % index)
    finally:
        elapsed_ms = (time.perf_counter_ns() - started) / 1_000_000.0
        core.sqlite3.connect = original_connect
        core.ensure_outbox_retry_schema = original_ensure

    return {
        "elapsed_ms": elapsed_ms,
        "ms_per_ack": elapsed_ms / ACK_COUNT,
        "connections": counters["connections"],
        "ensure_calls": counters["ensure_calls"],
        "pragma_table_info": counters["pragma_table_info"],
    }


class U35FragmentAckSchemaBenchmarkTests(unittest.TestCase):
    def test_fragment_ack_repeats_schema_introspection_on_every_ack(self):
        baseline_runs = []
        cached_runs = []
        with tempfile.TemporaryDirectory(prefix="u35-fragment-ack-") as directory:
            for round_index in range(ROUNDS):
                baseline_path = os.path.join(directory, "baseline-%d.sqlite3" % round_index)
                cached_path = os.path.join(directory, "cached-%d.sqlite3" % round_index)
                baseline_message = "u35-baseline-%d" % round_index
                cached_message = "u35-cached-%d" % round_index

                _prepare_database(baseline_path, baseline_message)
                baseline_runs.append(_measure(
                    baseline_path, baseline_message, skip_repeated_schema_check=False))

                _prepare_database(cached_path, cached_message)
                cached_runs.append(_measure(
                    cached_path, cached_message, skip_repeated_schema_check=True))

        baseline_median = statistics.median(item["ms_per_ack"] for item in baseline_runs)
        cached_median = statistics.median(item["ms_per_ack"] for item in cached_runs)
        baseline_counts = {
            key: sum(item[key] for item in baseline_runs) // ROUNDS
            for key in ("connections", "ensure_calls", "pragma_table_info")
        }
        cached_counts = {
            key: sum(item[key] for item in cached_runs) // ROUNDS
            for key in ("connections", "ensure_calls", "pragma_table_info")
        }

        self.assertEqual(ACK_COUNT * 2, baseline_counts["connections"])
        self.assertEqual(ACK_COUNT, baseline_counts["ensure_calls"])
        self.assertEqual(ACK_COUNT, baseline_counts["pragma_table_info"])
        self.assertEqual(ACK_COUNT, cached_counts["connections"])
        self.assertEqual(0, cached_counts["ensure_calls"])
        self.assertEqual(0, cached_counts["pragma_table_info"])

        report = {
            "ack_count_per_round": ACK_COUNT,
            "rounds": ROUNDS,
            "baseline_median_ms_per_ack": round(baseline_median, 6),
            "schema_ready_reference_median_ms_per_ack": round(cached_median, 6),
            "median_ratio_baseline_over_reference": (
                round(baseline_median / cached_median, 3) if cached_median else None
            ),
            "baseline_average_counters_per_round": baseline_counts,
            "schema_ready_reference_average_counters_per_round": cached_counts,
            "interpretation": (
                "The reference skips repeated schema initialization only after the same "
                "database schema has been initialized once; it is a measurement control, "
                "not a production code change."
            ),
        }
        print("U35_BENCHMARK_JSON=" + json.dumps(report, sort_keys=True))
        self.assertGreater(baseline_median, 0.0)
        self.assertGreater(cached_median, 0.0)


if __name__ == "__main__":
    unittest.main()
