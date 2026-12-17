# U-13 Android/Python JSON parser strictness differential verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether Android's production LAN P2P decoder accepts authenticated JSON byte sequences that Python's standard `json.loads` rejects, specifically trailing bytes after a top-level object and non-standard single-quoted JSON strings. Exercise the real HMAC codec on Android API 30 and 34, and retain Python strict-parser controls.

## Source findings

- `LanP2pProtocol.decode()` strictly decodes UTF-8, then constructs `new JSONObject(raw)`.
- The Android `JSONObject/JSONTokener` parsing path is lenient: it parses the first top-level object and accepts trailing non-whitespace bytes; it also accepts single-quoted strings.
- The decoder then validates the parsed object and verifies HMAC over the canonicalized parsed object. Consequently, appended trailing bytes are not part of the authenticated semantic object and are ignored by Android.
- Python's standard `json.loads` rejects both extra data after a complete object and single-quoted strings.

## Cross-runtime runtime tests

Added:
- `app/src/test/java/com/example/devicefinder/LanP2pJsonStrictnessAuditTest.java`
- `tests/test_u13_python_json_strictness.py`
- Dedicated workflow `.github/workflows/u13-json-strictness-audit.yml`

Android tests generate a valid signed production packet with `LanP2pProtocol.encode()`, then exercise `LanP2pProtocol.decode()` with:
1. The unchanged valid packet (positive control).
2. The valid packet plus trailing ` trailing-garbage`.
3. The valid packet transformed to single-quoted JSON syntax while preserving the parsed key/value content and HMAC.

The Android JUnit class runs under Robolectric API 30 and 34: 6 test executions, 0 failures, 0 errors, 0 skipped. Python 3.13 strictness controls: 2 tests, both reject the corresponding malformed/non-standard JSON forms.

Final CI:
- Run: [50181245519](https://github.com/shua00/rebackmyphone3/actions/runs/50181245519)
- Head SHA: `0d185a6aeb595d797cba5b9ed01179bd76641b7c`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4; Python: 3.13
- Android: ` :app:testDebugUnitTest --tests com.example.devicefinder.LanP2pJsonStrictnessAuditTest `; BUILD SUCCESSFUL, 6/6 executions passed across API 30/34.
- Python: `Ran 2 tests / OK`.
- Artifact: [u13-json-strictness-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50181245519/artifacts/17173944474), ID `17173944474`, SHA-256 `70a7e63aaca9b568b2451efd6e390ee682019fc31c13a7187913570b0623dc5b`, retained through 2026-12-31.

## Conclusion and severity calibration

U-13 is **cross-runtime behavior confirmed**: Android API 30/34 accepts the signed packet with trailing garbage and the signed packet expressed with single-quoted JSON syntax, while Python's strict parser rejects those byte sequences.

This is a parser strictness/interoperability differential. It is **not evidence of HMAC bypass, authentication forgery, or alteration of authenticated fields**: Android verifies the HMAC over the parsed/canonicalized semantic object, and the tests do not modify any authenticated field. The trailing suffix is simply ignored by Android. Keep the current Medium rating provisionally as a protocol consistency issue; do not describe it as an authentication bypass.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.