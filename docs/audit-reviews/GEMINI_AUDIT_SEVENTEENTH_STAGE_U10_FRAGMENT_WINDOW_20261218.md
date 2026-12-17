# U-10 Android fragment selective-repeat window boundary verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify the reported U-10 boundary condition in `LanChatFragmentWindowPolicy`, establish whether the production retry dispatcher emits the redundant indices, and preserve positive controls for a fresh window and an interior hole. No production runtime source was changed.

## Source and production call-path evidence

- `LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow()` finds the last ACKed bit in the active window, but then unconditionally overrides `lastAcked = end - 1` whenever `firstMissing % WINDOW_SIZE == 0`.
- That override is required when the next window is genuinely fresh and has no ACKed bits yet. It is incorrect when a later fragment in that same window has already been ACKed: the trailing zero bits may still be in flight and are not evidence of loss.
- `TrackingService.processAuthenticatedLanChatAck()`'s fragment-window continuation loads the persisted ACK bitmap and passes it to `LanChatFragmentRetryDispatcher.dispatch()`.
- `LanChatFragmentRetryDispatcher.dispatch()` obtains its indices from `LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow()` and sends each selected fragment through the guarded callback. Thus the policy result is used by the production continuation path.

## Deterministic Android unit verification

Added `app/src/test/java/com/example/devicefinder/LanChatFragmentWindowAuditTest.java` and a dedicated audit-only workflow.

Four tests passed:
1. Boundary hole + later ACK: bitmap `1111111101000000` currently returns `[8, 10, 11, 12, 13, 14, 15]`; the selective-repeat expectation is only `[8]`.
2. The production `LanChatFragmentRetryDispatcher` emits the same seven indices from that bitmap.
3. A genuinely fresh next window `1111111100000000` still correctly schedules its initial eight fragments `[8..15]`.
4. An interior hole retains selective behavior and does not resend trailing unacknowledged fragments.

JUnit XML from the uploaded artifact confirms `tests=4`, `failures=0`, `errors=0`, `skipped=0`.

Final CI:
- Run: [50179242652](https://github.com/shua00/rebackmyphone3/actions/runs/50179242652)
- Head SHA: `855f5d1d745752fa827c383029e6e4c874ef84ad`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4
- Task: ` :app:testDebugUnitTest --tests com.example.devicefinder.LanChatFragmentWindowAuditTest `
- Result: `BUILD SUCCESSFUL`; 4/4 JUnit tests passed.
- Artifact: [u10-fragment-window-audit-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50179242652/artifacts/17174527498), ID `17174527498`, SHA-256 `bd34313ad5f2d44f51be15c35b015f2a3081b78ad5cb87f61c670dbdc07848b3`, retained through 2026-12-31.

## Conclusion and severity

U-10 is **runtime-confirmed in the Android unit environment**: when the first bit of a window is missing but a later bit in that same window is already ACKed, the current policy retransmits every trailing zero bit through the end of the window. The production retry dispatcher emits those redundant indices. This is a selective-repeat efficiency defect and potential bandwidth amplification, not evidence of message corruption or ACK loss. Keep severity Medium.

The positive control demonstrates why a blanket removal of the boundary special case would be wrong: a truly fresh window with no ACKed bits must still send its initial eight fragments. Any later consolidated repair must distinguish a fresh unsent window from a window where a later ACK proves transmission has begun.

## Limits and isolation

This stage executes the actual Android policy and retry dispatcher in Gradle/JUnit, and statically verifies the TrackingService call path. It does not instantiate the Android service or exercise live UDP sockets on physical devices. No production runtime code was modified, fixed, merged, deployed, or packaged into an APK. The workflow ran only the targeted `testDebugUnitTest` task; production `build.yml` was not triggered.