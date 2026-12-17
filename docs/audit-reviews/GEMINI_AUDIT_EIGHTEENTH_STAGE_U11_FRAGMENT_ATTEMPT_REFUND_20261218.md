# U-11 Android fragment ACK race and attempt-reservation refund verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether fragment ACKs that arrive after the initial ACK-bitmap snapshot but before the per-fragment dispatch gate can suppress every candidate datagram while leaving the message-level attempt reservation charged. Verify the distinction between fragment ACK and final message ACK, and preserve the positive control for exact reservation refund after final ACK.

## Source/call-path evidence

- `TrackingService` reserves the target attempt with `store.markAttempt(...)` before the fragment-window dispatch helper.
- The primary fragment-window helper reads the bitmap, iterates its zero bits, and calls `dispatchLanChatTargetPacket(...)` for each candidate.
- The fallback fragment-window path likewise iterates candidate fragments and calls the same guarded dispatch seam.
- `LanChatTargetDispatchCoordinator.dispatchIfPending()` serializes each send with ACK mutation and returns false when the fragment is already ACKed; `LanChatTargetDatagramDispatcher` delegates to it.
- The outer no-send refund predicate in `TrackingService` is conditioned on `store.isTargetAcked(messageId, peerId)`, i.e. the final message-level ACK. It does not treat a complete fragment bitmap as a final delivery ACK.
- `LanChatStore.acknowledgeTargetFragment()` updates only the fragment bitmap and does not change target status to `acked`. `releaseAttemptReservation()` can refund the exact reservation after target status is ACKED, but a fragment-only ACK bitmap does not satisfy that state predicate.

## Deterministic Android/SQLite runtime test

Added `app/src/test/java/com/example/devicefinder/LanChatFragmentAttemptRefundAuditTest.java` and a dedicated audit-only workflow.

Three tests passed using the actual `LanChatStore` SQLite implementation, `LanChatTargetDatagramDispatcher`, `LanChatTargetDispatchCoordinator`, and `LanChatTargetDispatchGate`:

1. Snapshot bitmap `00`, reserve one attempt, persist both fragment ACKs before dispatch, then submit both snapshot candidates through the real target gate. Both sends are suppressed; zero send callbacks execute; the target remains non-final-ACKed with `attempt_count=1` and status `attempt_reserved`.
2. Repeat the same deterministic race scenario under the fallback-labelled case; same zero-send/charged-attempt result through the shared target gate.
3. Positive control: after a real final `store.acknowledge()`, the exact timestamp-bound reservation refund succeeds and attempt_count returns to zero.

JUnit XML confirms `tests=3`, `failures=0`, `errors=0`, `skipped=0`.

Final CI:
- Run: [50180280941](https://github.com/shua00/rebackmyphone3/actions/runs/50180280941)
- Head SHA: `d6369a91259958641e71e13db57fd7b188bd3923`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4
- Task: ` :app:testDebugUnitTest --tests com.example.devicefinder.LanChatFragmentAttemptRefundAuditTest `
- Result: `BUILD SUCCESSFUL`; 3/3 JUnit tests passed.
- Artifact: [u11-fragment-attempt-refund-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50180280941/artifacts/17172933900), ID `17172933900`, SHA-256 `1bc1b5239e47593cfc44c077404586421cf44c7fd2a75fe83169e315bcb2062b`, retained through 2026-12-31.

## Calibration history

- Run [50179802775](https://github.com/shua00/rebackmyphone3/actions/runs/50179802775) reached JUnit but Robolectric could not fetch `android-all-instrumented` because Maven Central returned HTTP 429.
- Run [50180110312](https://github.com/shua00/rebackmyphone3/actions/runs/50180110312) failed during Gradle dependency resolution because the Maven POM parent `org.ow2:ow2:1.5` could not be resolved.
- Neither failure was a test assertion or production-code failure. Third run [50180280941](https://github.com/shua00/rebackmyphone3/actions/runs/50180280941) completed successfully and all tests passed. No production code or test expectation was weakened to obtain the passing result.

## Conclusion and evidence limits

U-11 is **runtime-confirmed at the store + target-gate integration seam**: fragment ACKs can win after the caller's bitmap snapshot but before the per-fragment dispatch gate; the gate correctly suppresses all now-ACKed fragments, yet the message-level refund condition remains false and the attempt stays charged despite zero datagrams.

The test invokes the real SQLite store and dispatch gate but does not instantiate `TrackingService` or call its private primary/fallback window helper methods. The primary and fallback call paths and their outer refund predicate were verified by source inspection. Therefore this is not claimed as full TrackingService end-to-end runtime coverage. Keep severity Medium pending broader retry-budget lifecycle tests.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime code was changed, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.