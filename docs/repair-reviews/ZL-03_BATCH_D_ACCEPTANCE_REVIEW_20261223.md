# ZL-03 Batch D Acceptance Review — FileLogger Batch I/O and Retention Throttling

**Date:** 2026-12-23  
**Status:** Candidate verified by full CI; production runtime merge not authorized.

## 1. Baseline and candidate

- Production authority branch before documentation sync: `feature/lan-p2p-v2-only`, HEAD `bd3ff1653e36e8661e55796d92b4b9e4df7754b5`.
- Candidate branch: `test/zl03-batch-d-20261223`.
- Final candidate HEAD: `41af6b6f623171ed8ae487c341f566802aff999b`.
- Final CI: [Run #4298 / 51289131055](https://github.com/shua00/rebackmyphone3/actions/runs/51289131055), **8/8 jobs success**.
- Artifact: `app-diagnostic-and-slim-apks`, ID `17643604350`, 833,346 bytes; SHA-256 `d6519c1b787ee5d82dc983bcc063ab3c20869b84da84dde27ad2b32e7884067f`. Not installed.

## 2. Confirmed defect

The production `FileLogger.log()` path submitted one executor task per record. Each task independently opened `device_log.txt`, appended one line, flushed, closed, then called `cleanOldLogs()`, which listed and checked the archive directory. The 2026-12-21 field sample contained 132,422 CHAT lines; under the audited implementation this implied up to the same number of append/open/flush/close operations and cleanup-directory scans, although not every log tag necessarily represented the same workload.

This is a secondary I/O amplification mechanism, not the source of the original CHAT log volume. The upstream excessive fragment-build/send/retry logging was addressed in Batches A–C; Batch D reduces the cost of persisting the records that are still emitted. It does not reduce log severity or delete ordinary diagnostic events.

## 3. Candidate implementation

- Replaced per-record executor submissions with a bounded pending queue and one coalesced drain on the existing single writer thread.
- First queued record schedules a one-shot 100ms coalescing delay; no periodic polling loop or additional worker thread.
- Each normal batch is limited to 64 records and approximately 64KiB of estimated retained String memory. The writer performs UTF-8 encoding off the caller thread, appends records in FIFO order, and flushes/closes once per batch. A file-size rotation may close/archive/reopen within a batch.
- Pending queue is bounded at 2,048 records or 1MiB estimated retained memory. On overflow, oldest queued file records are dropped (or an individually oversized record is rejected) and a count marker is written when the writer drains. The immediate Logcat write and 50-entry memory snapshot still receive each call. This is an explicit overload fallback, not silent loss.
- The first successful batch after process start performs retention cleanup; subsequent scans are throttled to at most once per 24 hours per process. There is no background cleanup timer. A process restart resets the cadence and the next successful batch checks retention.
- Preserved UTF-8 line encoding, CR/LF escaping, FIFO order for retained records, 5MiB active-file limit, unique archive names, cross-day rollover check, seven-day archive retention and archive-failure source preservation.
- DEBUG remains Logcat-only. INFO/WARN/ERROR still enter Logcat and the memory snapshot immediately.
- No DB schema, protocol field, dependency or additional worker thread was added.

## 4. Tests and final CI

FileLogger tests now cover:
1. Newline and embedded CR/LF encoding.
2. Three-record batch writes with one append stream/open and one flush, preserving order.
3. Cleanup throttling within a 24-hour window.
4. Expired archive removal while recent archives remain.
5. Cross-day archive-before-write behavior.
6. 5MiB size rotation before an append would exceed the limit.
7. Asynchronous log API queue drain and FIFO ordering.
8. Pending queue record-count overflow drops oldest and writes an explicit dropped-count marker.
9. Pending queue estimated retained-memory limit and overflow marker.
10. Archive rename failure preserves the original file.
11. Existing peer-challenge failure memory snapshot coverage.

The batch writer exposes package-private write statistics for deterministic tests; those counters are test evidence for the exercised writer path, not field telemetry.

Final Run #4298: 8/8 jobs success:
- Python: 613 tests, 1 skipped.
- Windows Socket Binding: 14 tests, 1 skipped.
- Three-node simulator: 57 tests on Windows and 57 on Ubuntu.
- Rescue2 diagnostic reference model: 15 tests on Windows and 15 on Ubuntu.
- Android `testDebugUnitTest`, `assembleDebug`, and `assembleRelease -PincludeDiagnostics=false` succeeded.

Intermediate CI corrections:
- Run #4289 first attempt had one failure in the existing DiagnosticExecutor failure-code test; retry attempt 2 succeeded. Later review found this assertion could race with the process-wide diagnostic worker slot, so the test now waits for slot availability before asserting classification.
- Run #4290 and #4291 succeeded on intermediate candidate SHAs.
- Run #4292 failed because an attempted test stabilization changed `execute()`'s expected-case-count argument to 5000; this was corrected.
- Run #4293 failed compilation because the test method had not declared the checked exception from the wait helper; the signature was corrected.
- Run #4294 passed before the final overflow/archive-failure tests were added.
- Runs #4295, #4296 and #4297 all completed 8/8 success on intermediate queue-test revisions.
- Final Run #4298 covers the final candidate HEAD, including queue count/memory overflow and archive rename failure tests, and is 8/8 green.

## 5. Cost

Relative to the production baseline: **4 files, +504 / -63**.

| Area | Files | Added | Deleted |
|---|---:|---:|---:|
| Production Java (`FileLogger.java`) | 1 | 289 | 60 |
| FileLogger tests | 1 | 202 | 2 |
| Existing diagnostic test stabilization | 1 | 12 | 1 |
| Candidate CI branch filter | 1 | 1 | 0 |
| Total | 4 | 504 | 63 |

The production Java net change is +229 lines. No dependency, schema or wire-protocol change.

## 6. Evidence boundary and trade-offs

| Claim | Result |
|---|---|
| Multiple records use one append stream and one flush in the normal batch path | E2 filesystem test: PASS |
| FIFO ordering for queued records | E2 asynchronous queue test: PASS |
| Record-count and estimated-memory queue bounds, overflow marker | E2 queue tests: PASS |
| Archive rename failure preserves source | E2 injected failure test: PASS |
| Size and day rollover behavior | E2 filesystem tests: PASS |
| Retention cleanup cadence and seven-day expiry | E2 filesystem tests: PASS |
| Full CI | 8/8 jobs: PASS |
| Real-device disk I/O count / bytes written / fsync latency | NOT MEASURED |
| CPU time, allocation profile, battery/energy impact | NOT MEASURED |
| Sustained field overload and queue-overflow frequency | NOT MEASURED |
| E4/E5 device validation | NOT TESTED |
| Production merge / deployment / APK install | NOT DONE |

The 100ms coalescing window means a process killed abruptly may lose records still pending in memory; Logcat and the in-memory snapshot are updated immediately. The bounded queue can drop oldest pending file records under sustained overload, but records remain in Logcat and a file marker reports the dropped count once draining resumes. File write exceptions are reported to Logcat; the failed batch is not retried because a partial append retry could duplicate records.

The historical 132,422 CHAT lines/day is a source-based upper bound on the old per-line I/O/cleanup pattern, not a measurement of actual disk syscalls or energy. The candidate's exact field reduction must be measured after an authorized install with before/after I/O and queue telemetry.

## 7. Decision and next work

**Batch D is candidate-verified and accepted within the evidence boundary above.** It is not production-merged, installed or device-validated. Do not close ZL-03 solely on this batch.

Next work is a ZL-03 cross-batch integration review: evaluate whether A/B/C/D candidates compose cleanly on one shared baseline, add any missing integrated regression coverage, and decide whether E3 ACK-continuation and field-device E4/E5 checks are required before any production integration. Keep CPU/energy and actual FileLogger I/O claims NOT_MEASURED until instrumented evidence exists.
