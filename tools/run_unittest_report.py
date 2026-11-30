#!/usr/bin/env python3
"""Run a unittest discovery target and emit a stable machine-readable summary.

This runner uses only the Python standard library. Run it from any directory;
discovery is performed relative to the repository root.
"""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import platform
import sys
import time
import unittest


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--start-dir", default="tests")
    parser.add_argument("--pattern", default="test*.py")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parents[1]
    os.chdir(repo_root)
    sys.path.insert(0, str(repo_root))

    total_started = time.perf_counter()
    discovery_started = time.perf_counter()
    suite = unittest.defaultTestLoader.discover(
        start_dir=args.start_dir,
        pattern=args.pattern,
    )
    discovery_seconds = time.perf_counter() - discovery_started
    discovered = suite.countTestCases()

    execution_started = time.perf_counter()
    result = unittest.TextTestRunner(verbosity=2).run(suite)
    execution_seconds = time.perf_counter() - execution_started
    total_seconds = time.perf_counter() - total_started

    failures = len(result.failures)
    errors = len(result.errors)
    skipped = len(result.skipped)
    expected_failures = len(result.expectedFailures)
    unexpected_successes = len(result.unexpectedSuccesses)
    passed = max(
        0,
        result.testsRun - failures - errors - skipped
        - expected_failures - unexpected_successes,
    )
    exit_code = 0 if result.wasSuccessful() and discovered > 0 else 1

    report = {
        "schema_version": 1,
        "status": "success" if exit_code == 0 else "failure",
        "start_dir": args.start_dir,
        "pattern": args.pattern,
        "discovered": discovered,
        "tests_run": result.testsRun,
        "passed": passed,
        "failed": failures,
        "errors": errors,
        "skipped": skipped,
        "expected_failures": expected_failures,
        "unexpected_successes": unexpected_successes,
        "discovery_seconds": round(discovery_seconds, 6),
        "execution_seconds": round(execution_seconds, 6),
        "total_seconds": round(total_seconds, 6),
        "python": sys.version.split()[0],
        "platform": platform.platform(),
        "exit_code": exit_code,
    }
    print("TEST_REPORT_JSON=" + json.dumps(
        report, ensure_ascii=False, sort_keys=True
    ))
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
