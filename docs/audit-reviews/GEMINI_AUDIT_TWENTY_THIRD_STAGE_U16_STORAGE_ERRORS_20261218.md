# U-16 Python storage API boolean failure-class collapse verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether selected Python LAN P2P storage APIs return the same boolean `False` for ordinary business rejection and actual SQLite/storage failures, despite the module defining `LanP2PStorageError` for durable ledger failures.

## Source findings

The following functions catch broad `Exception` and return `False`:
- `record_peer()`
- `remember_peer_challenge()`
- `complete_peer_challenge()`
- `acknowledge_outgoing_message()`
- `record_successful_send_endpoint()`

Other core paths, such as `ensure_outbox_retry_schema()`, wrap SQLite failures in `LanP2PStorageError`. The API contract is therefore inconsistent: some storage failures are surfaced distinctly, while the listed boolean APIs make them indistinguishable from invalid input, unknown nonce/message, wrong peer identity, or missing target rows.

## Deterministic runtime tests

Added `tests/test_u16_storage_error_semantics.py` and a dedicated audit-only workflow.

Six tests passed:
1. `record_peer()`: invalid empty peer ID and SQLite open failure both return `False`.
2. `remember_peer_challenge()`: missing nonce and SQLite open failure both return `False`.
3. `complete_peer_challenge()`: wrong peer against a valid live directed nonce and SQLite open failure both return `False`.
4. `acknowledge_outgoing_message()`: unknown message business rejection and missing-table SQLite failure both return `False`.
5. `record_successful_send_endpoint()`: invalid port and missing-table SQLite failure both return `False`.
6. Positive contrast: `ensure_outbox_retry_schema()` raises `LanP2PStorageError` for an unusable database path.

The storage failures are real SQLite errors (directory path cannot be opened, or required table does not exist), not mocked exceptions.

Final CI:
- Run: [50183949441](https://github.com/shua00/rebackmyphone3/actions/runs/50183949441)
- Head SHA: `7bc4d796aa5dfc0480329de2efbd126a246cb119`
- Conclusion: `completed / success`
- Python: 3.13.18
- Compile: `py_compile` succeeded
- Tests: `Ran 6 tests in 0.025s / OK`
- Artifact: [u16-storage-error-semantics-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50183949441/artifacts/17176832391), ID `17176832391`, SHA-256 `c3411c300dc2e42e4685632291521e7283235f615dc44feddd630cb015e6f74e`, retained through 2026-12-31.

## Conclusion and severity

U-16 is **runtime-confirmed**: the selected storage APIs collapse real SQLite failures and normal business rejection into the same `False` result, while another core API exposes `LanP2PStorageError`.

Operational impact is loss of fault classification and inability for callers to distinguish transient storage failure from invalid/replayed protocol input. Depending on call site, this can silently drop an authenticated peer route or ACK and prevent appropriate retry/backoff/diagnostics. Keep severity Medium. This stage verifies the API behavior, not a live disk-full or sustained lock-contention incident.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.