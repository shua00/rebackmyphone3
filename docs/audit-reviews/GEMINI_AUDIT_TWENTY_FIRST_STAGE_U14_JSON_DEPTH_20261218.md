# U-14 Android JSON nesting depth: bounded-datagram negative reproduction result

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Investigate the third-party claim that recursive JSON validation/canonicalization can trigger an uncaught `StackOverflowError` within the 1200-byte LAN datagram limit. The source has recursive traversal and no explicit maximum nesting depth; this stage tests maximum-depth signed payloads through the actual decoder under Robolectric API 30 and 34.

## Source facts

- `LanP2pProtocol.decode()` constructs `new JSONObject(raw)`, then recursively traverses nested values in `validateUnicodeScalars()` and `validateCanonicalNumbers()`, and finally recursively canonicalizes the parsed object for HMAC verification.
- No explicit JSON nesting-depth limit is present in these methods.
- `TrackingService.handleLanRealtimePacket()` catches `Exception`, not `Error`; if a `StackOverflowError` occurs inside decode, that catch would not intercept it. This is a conditional consequence, not proof that the current datagram limit can trigger it.

## Bounded-datagram runtime tests

Added `app/src/test/java/com/example/devicefinder/LanP2pJsonDepthAuditTest.java` and a dedicated audit-only workflow.

The tests generate valid HMAC-signed packets (so the recursive canonical/HMAC path is exercised), constrained to the production 1200-byte maximum:
- 530 levels of nested arrays, packet length within 1200 bytes.
- 175 levels of nested objects, packet length within 1200 bytes.

Both payloads were accepted by the actual `LanP2pProtocol.decode()` under Robolectric API 30 and 34. JUnit XML confirms `tests=4`, `failures=0`, `errors=0`, `skipped=0`.

Final CI:
- Run: [50182526704](https://github.com/shua00/rebackmyphone3/actions/runs/50182526704)
- Head SHA: `49f53064c159f6289e569cbb59d6d654087b5044`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4
- Task: ` :app:testDebugUnitTest --tests com.example.devicefinder.LanP2pJsonDepthAuditTest `
- Result: `BUILD SUCCESSFUL`; 4/4 JUnit executions passed.
- Artifact: [u14-json-depth-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50182526704/artifacts/17176166429), ID `17176166429`, SHA-256 `893827c26b3c2d628299c651ebdb4d5ee39132375e0036dfa8c2823912c8dd8d`, retained through 2026-12-31.

## Conclusion and severity calibration

The original U-14 StackOverflow claim is **not reproduced** in the bounded-datagram Robolectric API 30/34 environment, even with valid HMAC and maximum-depth array/object payloads. The source-level absence of an explicit depth cap remains true, but the claimed practical trigger within 1200 bytes is not established by these tests.

Do not label U-14 as a confirmed crash or DoS. Reclassify as **Pending / Low defensive-hardening concern** until an actual ART runtime test on target Android devices establishes whether the same payload can overflow the real listener thread stack. Robolectric runs on a host JVM and cannot settle OEM/ART stack behavior. The source-level `catch (Exception)` boundary remains a conditional risk only if a StackOverflowError is independently reproduced.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.