# U-06 Outbox recovery wake verification

Date: 2026-12-18  
Audit branch: `audit/lan-p2p-third-party-package-20261217`  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether the standalone `chat.py` sender and `rescue2.py` sender wake an already-idle event-driven recovery worker after persisting a new Outbox row. This is an audit-only test; no runtime source was changed.

## Source-path findings

- `chat.py::send_chat_v2()` persists the outgoing row through `persist_outgoing_message()`, then submits the initial discovery/unicast send. The function has no corresponding `_V2_RECOVERY_WAKE_EVENT.set()` after the Outbox write or send submission.
- `rescue2.py::send_chat_v2()` likewise persists through `persist_outgoing_message()` and submits the initial send, but does not set `_V2_RECOVERY_WAKE_EVENT` on that path.
- Both recovery loops use `_V2_RECOVERY_WAKE_EVENT.wait(wait_timeout)`; in the normal idle state `next_scan_at_ms is None`, so `recovery_scan_wait_timeout_seconds(None)` yields an indefinite wait.
- `server2.py::send_server2_v2_chat_from_outbox()` defines `_wake_retry_scheduler()` and calls it on each successful dispatch branch, providing a source-level positive comparison.

## Deterministic runtime test

Added `tests/test_u06_outbox_wakeup.py`. The test imports the actual service modules from isolated temporary copies, initializes real SQLite Outbox schemas, starts each service's actual `_retry_deferred_v2_peer_recoveries()` worker, and waits until the worker enters the actual wake-event wait. It then calls the actual service `send_chat_v2()` and verifies the Outbox row was persisted while the wake event remained unset.

Only the discovery network-send helper is stubbed to keep the test deterministic and offline. The production sender function, SQLite persistence function, worker function, and event wait are not replaced.

Final CI:
- Run: [50177753808](https://github.com/shua00/rebackmyphone3/actions/runs/50177753808)
- Head SHA: `f98da1f1711dca0de51c900d48790593a62c10fa`
- Conclusion: `completed / success`
- Python: 3.13.18
- Compile: `py_compile` succeeded
- Tests: `Ran 2 tests in 0.180s / OK`
- Artifact: [u06-outbox-wake-log](https://github.com/shua00/rebackmyphone3/actions/runs/50177753808/artifacts/17172846800), ID `17172846800`, SHA-256 `0e45c5a5b77487aef25ac746d8988e57c6c03b8e9bda0b387e2a31b174fc5694`, retained through 2026-12-31.

## Calibration history

- Initial Run [50177680244](https://github.com/shua00/rebackmyphone3/actions/runs/50177680244) failed one test because the rescue2 sender generates its own UUID and the harness incorrectly queried the caller-supplied ID. The chat.py case passed. The harness was corrected to pin rescue2's UUID generator; no production code or expected behavior was changed.
- The corrected full run 50177753808 passed both cases.

## Conclusion and limits

U-06 is **runtime-confirmed for both chat.py standalone mode and rescue2**: each real sender persists a new Outbox message while the already-idle real recovery worker remains asleep because no wake signal is emitted. The server2 positive comparison is source-level in this stage; this test does not execute the server2 sender.

The demonstrated condition is an already-running worker in indefinite idle wait when a new Outbox item is persisted. A later peer challenge, ACK, listener event, process restart, or other wake producer may eventually wake it; therefore this is a retry scheduling/liveness defect, not evidence that the durable Outbox row is lost. Keep severity at Medium pending broader interaction testing.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker material was added or updated on the audit branch. No production runtime source was changed; no fix, merge, APK build, deployment, device test, or production build workflow was run.