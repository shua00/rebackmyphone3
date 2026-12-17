# U-07 server2 recovery worker and service shutdown verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify server2's recovery-worker stop behavior and inspect the HTTP service/executor cleanup path. Audit-only: no runtime source modifications.

## Confirmed source behavior

1. `_retry_deferred_v2_peer_recoveries()` uses an unconditional `while True`. It checks `_V2_STOP_EVENT` only after the wake wait returns. In the idle state it can block on `_V2_RECOVERY_WAKE_EVENT.wait(None)`.
2. `_handle_process_signal()` sets `_V2_STOP_EVENT` and closes the published UDP socket, but does not set `_V2_RECOVERY_WAKE_EVENT`.
3. `_run_v2_recovery_retry_worker()` invokes `supervise_recovery_worker()` without a `stop_event`, so the supervisor itself is not bounded by the service stop event.
4. `start_server()` creates a local HTTP listening socket and a `ThreadPoolExecutor`. The function has no encompassing `finally` that closes that HTTP socket or calls `executor.shutdown()`. Its KeyboardInterrupt branch closes the UDP socket and packet dispatcher, but not those two resources.

## Deterministic tests

Added `tests/test_u07_server2_shutdown_lifecycle.py` and a dedicated audit-only workflow. Four checks passed:

- Actual `_retry_deferred_v2_peer_recoveries()` worker remains alive after only the stop event is set while blocked in an indefinite wake wait; after an explicit wake it exits.
- Actual `_handle_process_signal()` sets stop, closes the UDP socket, and leaves the recovery wake event unset.
- Actual `_run_v2_recovery_retry_worker()` invokes the supervisor without a `stop_event` argument.
- AST inspection of the actual `start_server()` body confirms there is no `server.close()`, `server.shutdown()`, or `executor.shutdown()` call.

Final CI:
- Run: [50178007174](https://github.com/shua00/rebackmyphone3/actions/runs/50178007174)
- Head SHA: `4b58ce98e88067e4e9886c4362332ffb84084eb9`
- Conclusion: `completed / success`
- Python: 3.13.18
- Compile: `py_compile` succeeded
- Tests: `Ran 4 tests in 0.929s / OK`
- Artifact: [u07-server2-shutdown-log](https://github.com/shua00/rebackmyphone3/actions/runs/50178007174/artifacts/17173601740), ID `17173601740`, SHA-256 `f1918d18a1cae308f219ac6077c22dd5a195301d8b792f68ec6decc098cc3dc2`, retained through 2026-12-31.

## Conclusion and limits

U-07 is **confirmed at worker/signal-handler level**: the recovery worker does not respond to the stop event alone while blocked in its indefinite wait, and its supervisor has no stop-event boundary. The missing explicit HTTP listening-socket and executor cleanup in `start_server()` is confirmed by source inspection.

This stage did not launch a separate OS process and deliver a real SIGTERM/CTRL_BREAK signal, nor did it measure process-exit latency or active HTTP request draining. Therefore the evidence establishes a shutdown lifecycle defect, but not a claim that every deployment is permanently unable to exit. Keep the original Medium rating provisionally until process-level shutdown behavior is tested.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime code was modified, fixed, merged, deployed, built into an APK, or tested on a device. The production build workflow was not triggered.