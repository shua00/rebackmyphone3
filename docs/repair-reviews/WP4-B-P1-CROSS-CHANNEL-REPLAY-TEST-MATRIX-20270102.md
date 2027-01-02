# WP4-B P1 UDP/HTTP Cross-Channel Replay Test Matrix

Date: 2027-01-02  
Branch: `integration/device-finder-mainline`  
Status: **test design / read-only audit; no runtime change authorized**

## 1. Purpose and boundary

P0 validated selected command-feedback persistence, restart recovery, server-side acknowledgement and lost-response behavior. P1 addresses a different question: when one logical control request is delivered through both the UDP fast path and the durable HTTP pending-command fallback, what happens if both paths reach Android, in either order or after a delay?

This matrix is a characterization and fault-injection plan. It must first record current behavior without silently changing compatibility semantics. A failing characterization test is evidence of a behavior/risk, not automatic authorization to alter runtime behavior.

Out of scope:
- Production branch/runtime, server2 general protocol redesign, CI/workflow changes, secret activation.
- Global exactly-once claims or a universal deduplication layer.
- Real alarm/SMS dispatch, real companion media playback, or other user-visible side effects in automated fixtures.
- Changing accepted to succeeded when no authoritative business completion signal exists.

## 2. Confirmed source facts driving the matrix

- server2 control requests enqueue a durable pending command and then attempt UDP fast-path; HTTP report later supplies the fallback command. Offline monitoring can also enqueue `force_report` and `restart_udp`.
- Android dedup keys are not generally shared across transports: HTTP with command ID uses `type|HTTP|cmdId`; UDP uses `type|UDP`. `custom_msg` / `chat_msg` have special shared handling; `force_report_temp` has payload-based handling.
- `isRecentlyExecuted()` uses a 60-second window and a bounded in-memory map (maximum 200 entries), but not every UDP action handler enters the same gate.
- The CompanionModule has a same-URL 8-second suppression window, not a command-ID receipt. HTTP dispatch calls its void handler and immediately returns true. A push action with empty payload can therefore currently be reported as accepted even when no display can occur.
- `accepted` is an entry/dispatch acceptance boundary, not proof that an asynchronous upload, location request, scan, plugin transition, or media rendering completed.
- Existing P0 test infrastructure includes Python isolated server2 tests and Android Robolectric service-restart tests. No P1 cross-transport action matrix has yet been proven.

## 3. Execution order and priorities

### P1-A — non-idempotent / costly side effects (first)

| Case | Action(s) | Delivery sequence | Observable assertion | Risk |
|---|---|---|---|---|
| A1 | `play_alarm` | UDP then same command via HTTP fallback | Count alarm-entry invocations; record whether both transports execute | Duplicate audible alert |
| A2 | `play_alarm` | HTTP then delayed UDP | Same as A1; include delay beyond current short dedup window where controllable | Duplicate audible alert |
| A3 | `test_low_battery` | UDP then HTTP; HTTP then UDP | Count report and SMS-request entry points independently; do not send real SMS | Duplicate notification/report |
| A4 | `upload_log` | UDP then HTTP; HTTP then UDP | Count upload task submissions and destination selection; do not perform network upload | Duplicate upload / network and battery cost |
| A5 | `locate_once` | UDP then HTTP; HTTP then UDP | Count location request registrations and report submissions; no real GPS wait | Duplicate location work |
| A6 | `scan_wifi` | UDP then HTTP; HTTP then UDP | Count scan task submissions; do not start repeated radio scans on real hardware | Duplicate scan / radio cost |

**Acceptance:** each test must distinguish (a) same logical command delivered twice, (b) a genuinely new command with a new ID, and (c) retry after process/service recreation. Record observed current behavior before proposing a fix. For async actions, assert only task submission unless a deterministic completion callback already exists.

### P1-B — Companion / media lifecycle (second)

| Case | Action(s) | Delivery sequence | Observable assertion | Risk / limitation |
|---|---|---|---|---|
| B1 | `companion_on/off` | UDP then HTTP; HTTP then UDP | Count handler calls and verify final plugin state; repeated state-setting should not produce repeated non-idempotent effects | No command-ID cross-channel association today |
| B2 | `push_photo/video/audio/web` | UDP then HTTP within 8 seconds | Count accepted handler/display-launch attempts; verify current URL-window suppression | Same-URL time window is not request identity |
| B3 | `push_*` | UDP then HTTP after 8 seconds | Verify whether same logical request is launched twice after URL window expires | Duplicate display / playback |
| B4 | `push_*` | same URL, distinct command ID | Verify a genuinely new request is not incorrectly swallowed by same-URL suppression; document current compatibility behavior | New request may be indistinguishable from retry |
| B5 | `push_*` | empty payload, malformed URL, unsupported scheme | Verify validation and feedback result separately; never treat `accepted` as rendered | Current server/Android URL scheme validation differs |
| B6 | `push_*` | Activity launch failure / Activity starts but no render callback | Verify feedback remains at entry acceptance; do not assert actual visible media | No authoritative rendering receipt exists |

**Safety:** Robolectric/shadow or injected fake launcher only. Do not launch real media, open a real browser, enable companion on a user's device, or claim visible/playback success. Preserve current HTTP/HTTPS-only Android validation unless a separate product decision explicitly changes it.

### P1-C — lifecycle-gated operations (third)

| Case | Action(s) | Delivery sequence | Observable assertion |
|---|---|---|---|
| C1 | `force_report` | UDP then HTTP; HTTP then UDP | Count report scheduling/entry and verify existing report coalescing/lifecycle gate |
| C2 | `restart_udp` | UDP then HTTP; HTTP then UDP | Count listener restart requests and verify generation/lease gate prevents overlapping restart work |
| C3 | `force_report`, `restart_udp` | repeat same command after service restart | Verify recovery behavior and whether an already-completed lifecycle request can be repeated |

**Acceptance:** do not add a second timer, polling loop, worker, or global queue to make these tests pass. Tests should inspect existing gate behavior and distinguish request coalescing from command-level deduplication.

### P1-D — state-setting and payload compatibility (fourth)

Cover representative actions `lock_chat`, `unlock_chat`, `clear_history`, `clear_chat`, `set_sms_num`, `set_cloud_log`, `change_server`, `change_config`, `elder_mode`, and `custom_msg` (with `chat_msg` kept on its dedicated LAN v2 path).

For each representative:
1. UDP then HTTP and HTTP then UDP.
2. Same command retry vs new command ID with same payload.
3. Empty, malformed, or wrong-type payload where accepted by current API surface.
4. Assert final local state / invocation count and feedback status separately.

Do not change legacy coercion or empty-payload behavior as a side effect of writing tests. Capture it first, then decide whether it is a defect or compatibility contract.

## 4. Test implementation constraints

- Prefer existing Robolectric/JUnit and Python unittest patterns; no new test framework or workflow.
- Use fake counters/spies at the narrowest existing boundary. If a seam does not exist, first determine whether reflection or existing dependency substitution can observe it without production edits.
- Do not introduce runtime test hooks, public APIs, timers, threads, sockets, wake locks, or polling.
- Python tests should continue to use isolated temporary server2 copies, temp SQLite/database state, and mocked transport.
- Android tests should use deterministic test time for 8/60-second windows where the existing test harness supports it; otherwise document the limit rather than sleeping in tests.
- Keep the command ID and transport explicit in every test fixture. Do not accidentally use a different command ID when simulating a fallback for the same request.
- Separate server enqueue deduplication from Android execution deduplication: server2 may reuse a queued ID for same action+payload while still retrying UDP on every API call.

## 5. Required result record for each case

Record:
- Exact action, payload class (redacted/synthetic), command ID, transport order, and delay.
- Number of handler/task submissions per transport.
- Local state after each delivery.
- Feedback state and what it actually proves (received / executing / accepted / terminal).
- Whether service restart changes the result.
- Proven fact vs inference vs unobservable outcome.
- Test name, CI run, artifact/report, and pass/fail.

No result may describe `accepted` as business completion. No test may claim exactly-once unless it demonstrates the complete end-to-end failure model and durable identity semantics, which this P1 plan does not attempt.

## 6. Proposed batch sequence

1. Read-only inspect the current UDP and HTTP dispatch paths and identify existing test seams for A1–A6. Do not implement runtime changes.
2. Implement P1-A characterization tests as one test-only batch.
3. Run the existing full validation workflow once; only rerun failed jobs if a failure is isolated and retry is justified. Wait for every required job before starting the next batch.
4. Implement P1-B tests in a separate batch, preserving the no-real-side-effect boundary.
5. Proceed to P1-C and P1-D only after A/B results are recorded, unless the test harness makes a larger consolidated test-only batch demonstrably lower-cost.
6. Review observed failures and propose the smallest action-specific behavior correction. Request explicit authorization before any runtime change.

## 7. Current status

- P0: Build #5084 completed green; D1/D2/D4/D5/D6/D7/D8 have automated coverage; D3 recovery state is covered by D2, but actual external side effect occurrence is not proven.
- P1: this matrix is the approved next investigation/test-design scope; no P1 test implementation or runtime fix is claimed by this document.
- Runtime changes: **0 lines authorized**.
- Workflow/CI changes: **0**.
- Production runtime changes: **0**.
- New polling/timer/thread/wake lock/socket: **0**.
- Secrets: remain disabled.


## 8. First read-only dispatch-path inspection (2027-01-02)

Inspected the current Integration source around the HTTP pending-command loop and UDP receive dispatch. This is static evidence only; no action was executed.

### 8.1 Confirmed cross-transport key split

- HTTP `parseResponse()` builds `buildDedupKey(cmdType, cmdPayload, cmdId)`, checks `isRecentlyExecuted()`, then calls `dispatchHttpCommand()`. On accepted dispatch it records the HTTP key and the command ID in the legacy executed-ID set.
- The UDP receive loop calls `buildDedupKey(action, payload, null)` for selected actions. The resulting key is the UDP namespace, not the HTTP command-ID namespace.
- Therefore the same logical command that executes on UDP and subsequently arrives through HTTP fallback does not hit the same dedup key. The reverse order is also not joined by the current key scheme.
- The HTTP executed-ID set protects repeated HTTP delivery of the same command ID; it is not populated by the UDP fast path and therefore does not bridge the two paths.

### 8.2 P1-A source-level findings

| Action | UDP path | HTTP path | Static conclusion |
|---|---|---|---|
| `play_alarm` | `isRecentlyExecuted(play_alarm|UDP)` before posting `playAlarm()` | dispatch calls `playAlarm()`; HTTP key contains command ID | Cross-channel key mismatch; possible duplicate alarm |
| `test_low_battery` | UDP key gate, then report + low-battery SMS request | dispatch report + SMS request; HTTP key contains command ID | Cross-channel key mismatch; possible duplicate report/SMS request |
| `upload_log` | UDP key gate includes temp URL/clear flags, then `uploadLog()` | dispatch calls `uploadLog(null, false)` with HTTP command-ID key | Cross-channel key mismatch; also note UDP payload variants are not necessarily the same operation as HTTP default payload |
| `locate_once` | UDP key gate, then location request | dispatch calls location request with HTTP command-ID key | Cross-channel key mismatch; possible duplicate location task |
| `scan_wifi` | UDP key gate, then starts scan thread | dispatch starts scan thread with HTTP command-ID key | Cross-channel key mismatch; possible duplicate scan task |

The UDP receive loop currently performs action dispatch inline in its socket receive loop; no narrow public/package-private action-dispatch seam was found in this inspection. The existing Robolectric recovery tests exercise HTTP pending-command processing and feedback persistence, not injection into the UDP receive branch. Consequently, a test that only calls `buildDedupKey()` / `isRecentlyExecuted()` can prove namespace separation but cannot prove the real side-effect invocation count.

### 8.3 P1-A test feasibility decision

Before adding tests, inspect whether the current test dependencies support safe spying/substitution for the relevant Android services and methods. Preferred order:
1. Test the HTTP path using the existing service + pending-response fixture, with safe test doubles around side-effect boundaries if already supported.
2. Test the UDP key-gate behavior as a separate unit-level characterization, clearly labelled as key semantics rather than full UDP dispatch.
3. Only claim end-to-end UDP→HTTP invocation counts if the existing code/test infrastructure can inject a datagram or dispatch action without changing runtime code and without triggering real side effects.
4. If a minimal extraction of the UDP action dispatcher is the only reliable test seam, stop and propose it separately; it is a runtime refactor and requires explicit authorization. Do not quietly add test hooks or refactor production code as part of a test-only batch.

### 8.4 Additional P1-C observation

- UDP `force_report` uses the UDP dedup key before `sendReport()`; HTTP uses its HTTP command-ID key before `dispatchHttpCommand()`. These are likewise separate gates.
- UDP `restart_udp` currently records a `recentExecutions` marker and exits the listener loop; the observed branch does not call the same `isRecentlyExecuted()` gate. HTTP invokes `requestRescueListenerRestart("restart_udp")`. P1-C must inspect the lifecycle gate downstream before claiming duplicate restart requests are absorbed.

**Decision:** P1-A remains the first test batch, but the existing seam is insufficient to assert real dual-channel side-effect counts directly. Do not manufacture a passing test from helper-level key assertions and label it end-to-end. Continue read-only feasibility inspection, then either implement a clearly scoped characterization test with honest coverage labels or request authorization for the smallest dispatcher extraction.


### 8.5 Existing test-seam constraints and lifecycle gate

- `app/build.gradle` currently declares JUnit and Robolectric for local unit tests, but no Mockito dependency. The existing recovery test uses reflection to invoke private service methods and SharedPreferences as durable backing state.
- `playAlarm()` directly obtains AudioManager/Ringtone/Vibrator and performs real system-facing operations; `sendLowBatterySms()` directly obtains SmsManager and calls `sendTextMessage()`; `uploadLog()` starts a raw Thread; HTTP `scan_wifi` also starts a raw Thread. There is no injected side-effect interface in these paths visible in the inspected code.
- Therefore the current Robolectric harness can safely test pure key construction and HTTP command-state handling, but cannot honestly count all these business invocations without either (a) reliable existing Robolectric shadows for each exact platform side effect, or (b) a production seam/refactor. Do not start these operations merely to test them.
- `requestRescueListenerRestart()` synchronizes on `lanPathReconcileLock`, retires the active listener, advances socket generation, reconciles secondary listeners, closes the old socket, or triggers a listener start if no active socket exists. Calling this directly in a generic Robolectric service fixture may enter real listener lifecycle code; do not treat it as a harmless counter-only operation.
- The synchronized lock serializes restart transitions; the inspected method itself does not show a duplicate-request suppression key or debounce. Therefore serialization must not be reported as deduplication/coalescing. The UDP restart branch and HTTP restart method also enter different paths.
- **P1-A implementation constraint:** no runtime-free, narrow side-effect counter seam is confirmed yet. The next safe test-only slice can characterize key namespace and HTTP same-ID retry behavior, but it must be labelled helper/HTTP coverage, not end-to-end cross-channel side-effect validation. To prove actual duplicate invocation counts, the smallest safe dispatcher extraction/injected side-effect boundary would be a runtime refactor and must receive explicit approval first.
- **P1-C implementation constraint:** inspect existing listener lifecycle tests and injectable lifecycle state before calling the restart method. If no isolated seam exists, keep it read-only until a separately approved minimal seam is designed.


## 9. Test-branch implementation status (2027-01-02)

Test branch: `test/wp4b-cross-channel-replay-20270102`  
Base: `integration/device-finder-mainline` at `97f51e3de62b359820e9bfa1ecab7ab3182071b7`.

### 9.1 Minimal action-entry seam

- Added package-local `CrossChannelCommandExecutor` and a per-Service executor field, defaulting to the existing production action implementations.
- Extracted only the five P1-A action entries: `play_alarm`, `test_low_battery`, `upload_log`, `locate_once`, `scan_wifi`.
- The UDP receive branch now calls `dispatchUdpCrossChannelAction()`; its key remains `type|UDP`, including the original upload-log payload/clear suffix. Alarm work remains posted to the main Handler. Existing UDP packet-level dedup remains in place.
- HTTP continues to pass through the existing `parseResponse()` command-ID feedback / executed-ID gates and then `dispatchHttpCommand()`; these five actions call the same executor with source `HTTP`, retaining `type|HTTP|cmdId` at the existing outer gate.
- The executor's default implementation preserves the previous side-effect methods and transport-specific scan/log behavior. The test swaps the executor with a counter; no real SMS, alarm, upload, location or Wi-Fi scan is started by the replay tests.
- This is a test seam/refactor only. It intentionally does **not** unify the transport keys or fix cross-channel duplication.

### 9.2 Tests added

File: `app/src/test/java/com/example/devicefinder/TrackingServiceCrossChannelReplayTest.java`

- `udpThenHttpFallbackUsesSeparateDedupNamespacesForSideEffectActions`
- `httpThenUdpFastPathUsesSeparateDedupNamespacesForSideEffectActions`

Both tests exercise all five P1-A actions in both delivery orders. HTTP goes through the real `parseResponse()` pending-command path; UDP invokes the exact extracted action-entry helper used by the receive branch. The tests assert that the fake executor receives one UDP and one HTTP invocation for the same logical fallback request. They do not emulate socket receive/authentication or assert real side-effect completion.

### 9.3 Validation and limits

- Implementation commits: `5480192`, `a124d76`, `dce9701`, `2e88a7d`; test commit: `864e8f6`.
- Source-level review confirms both directions retain distinct key namespaces and call the injected executor separately.
- Automated tests have **not yet been executed**. The existing `build.yml` push branch allowlist does not include this new test branch; no workflow file was changed. The connected GitHub actions interface available in this session exposes run/job reads and reruns, but no workflow-dispatch action. A local clone/build was also unavailable because the execution environment could not resolve github.com.
- Therefore there is no build/test pass claim yet. Next validation must run the existing workflow through an authorized route without modifying workflow definitions, or obtain explicit approval for the minimal branch allowlist addition.
- Current status: P1-A seam + tests implemented on the isolated test branch; validation pending. P1-A is **not closed**; P1-B/C/D not implemented. No fix to cross-channel duplication is included.


### 9.4 Full CI validation (Build #5085, 2027-01-02)

- To validate this isolated test branch, explicit approval was obtained to add exactly one push-branch allowlist entry to this branch's existing `.github/workflows/build.yml`; no other workflow or workflow logic was changed. Workflow-only commit: `552e856eedbd696826f3e4bc3356057a0dec0d67`.
- Build #5085 / run `53278607355` completed with all 24 jobs successful, including Android E4 dual-AVD direct UDP topology smoke, Android E4 Debug process/SQLite isolation, Python full validation, Windows/Linux recovery/process tests, and Android build.
- Android report artifact `18457797786` was downloaded and parsed: 804 tests, 0 failures, 0 errors, 0 skipped. The new `TrackingServiceCrossChannelReplayTest` suite contains exactly 2 tests, both passed: UDP→HTTP and HTTP→UDP; each covers all five P1-A actions.
- Debug APK and slim Release APK build steps both succeeded; APK artifact `18457797788` uploaded. E4 dual-AVD diagnostics artifact `18457298448` also uploaded.
- **Conclusion:** P1-A seam and both directional characterization tests pass the full existing CI on the isolated test branch. The tests demonstrate current separate UDP/HTTP dedup namespaces and dual invocation; they do not implement a fix, prove socket receive/authentication, prove business-side effect completion, or establish exactly-once. P1-A behavior remediation remains open; P1-B/C/D remain unstarted.
- Cost/boundary: only one branch allowlist line added to the test branch workflow; no other workflow logic changed. No new dependency, polling, timer, worker, wake lock, socket, or persistent background cost. Integration and Production remain untouched.


## 10. P1-B companion/media cross-channel read-only audit (2027-01-02)

### 10.1 Current dispatch and dedup facts

- UDP receive handles FIND_ME_PUSH_* and FIND_ME_PLUGIN:companion: by posting CompanionModule.handleUdp() to the main Handler. HTTP dispatch maps companion_on/off and push_photo/video/audio/web into the same CompanionModule wire-message format.
- Unlike P1-A, media push has a shared process-local URL dedup gate in CompanionModule: same URL is suppressed for 8 seconds regardless of UDP/HTTP source or HTTP command ID; a different URL is not suppressed. After 8 seconds the same URL can launch again. This is not durable, device/action/command-scoped idempotency.
- companion_on/off has no corresponding duplicate-command gate. PluginRegistry.setEnabled() commits the preference each time; turning off also calls CompanionModule.cleanup() and broadcasts shutdown.
- AUTO_ARM_ON_PUSH=true: when a media push arrives while companion is disabled, the module enables it and continues. Thus a push arriving after companion_off can re-enable the plugin; this is existing documented product behavior, not automatically a defect to change.

### 10.2 Acceptance and payload compatibility gaps

- HTTP dispatch returns true for companion_on/off and each push action after calling the void CompanionModule.handleUdp(); empty push payload skips the call and still returns true. Invalid/non-http(s) URL is rejected inside CompanionModule, but the HTTP dispatch path still returns true. Therefore HTTP accepted/feedback is command-entry acceptance, not proof of media admission or rendering.
- CompanionModule accepts only http:// and https://. The admin upload UI recognises rtmp, rtsp, srt, ws, and hls schemes as remote URLs, but these are rejected by the Android module's current validator. Do not broaden protocol support without product approval; test the mismatch explicitly.
- RemoteDisplayActivity routes explicit photo/video/audio/web types. startActivity() returning without exception and the subsequent launched log do not prove that the Activity became visible or that media rendered. Video/audio have asynchronous prepared callbacks; WebView has page-finished callback; image completion has its own path. Tests must distinguish dispatch accepted, Activity launch attempted, and actual render completion.

### 10.3 Safe P1-B test matrix proposal

- Use fake display/launch and plugin-state boundaries; never start a real Activity, WebView, VideoView, MediaPlayer, network fetch, or media stream in Robolectric.
- Cover UDP→HTTP and HTTP→UDP for same URL inside 8 seconds (second dispatch suppressed); same URL after 8 seconds (admitted); different URL inside 8 seconds (admitted); same URL with a new HTTP command ID inside 8 seconds (still suppressed by URL-only gate).
- Cover companion_on/off repeated delivery and off→push auto-arm behavior; assert preference transitions/cleanup intent separately from visible UI.
- Cover empty payload and invalid/unsupported schemes: HTTP path currently reports dispatch true while the CompanionModule no-ops/rejects; record this compatibility behavior without silently changing it.
- Cover explicit type routing contract for photo/video/audio/web at the pure routing/policy boundary; no real rendering claim.

### 10.4 Implementation constraint and status

- Current CompanionModule API is static/void and owns static URL-window state plus a main-thread Handler; it has no injected launcher/clock/plugin-state seam. Existing test tree contains no Companion/RemoteDisplay-specific test class.
- A small test seam is needed to safely count launch attempts and control time without launching Android UI or media. Keep the seam narrow; preserve the 8-second URL semantics and AUTO_ARM_ON_PUSH behavior unless a separate behavior-change approval is given.
- This is a read-only audit and test-design update only. No P1-B runtime or test implementation has been made. P1-B remains open.


## 11. P1-B deterministic companion seam and Robolectric characterization (2027-01-02)

### 11.1 Minimal seam

- Added package-local `CompanionModule.DisplayTestHooks` with only two injectable operations: current time and display-launch request.
- Production default still uses `System.currentTimeMillis()` and the original Activity-launch implementation. Tests replace the hook with a fake clock and a launch recorder; no Activity is started.
- Existing URL state, 8-second comparison, URL validation, message parsing, type mapping, plugin preference logic, cleanup call, and `AUTO_ARM_ON_PUSH=true` remain unchanged. No new timer, worker, dependency, network operation, or persistent state was added.

### 11.2 Automated coverage

New file: `app/src/test/java/com/example/devicefinder/CompanionModuleReplayTest.java`

- UDP→HTTP and HTTP→UDP same-URL delivery inside 8 seconds: second launch request is suppressed.
- Same URL at the 8-second boundary: admitted; a different URL inside the window is also admitted.
- Two distinct HTTP command IDs carrying the same URL: the URL-only gate still suppresses the second launch request.
- Repeated companion_on/off and off→push: persisted plugin state follows current behavior and a push auto-arms the plugin.
- Empty HTTP payload and unsupported RTSP URL: HTTP dispatch remains accepted/no-op while no launch request occurs.
- Photo/video/audio/web retain their existing display type mapping.

HTTP cases run through the real `TrackingService.parseResponse()` pending-command path. UDP cases call the actual `CompanionModule.handleUdp()` parser/dispatch entry directly; they do not emulate UDP socket receive/authentication. The fake launch recorder proves only that a launch request would be attempted. It does not prove Activity visibility or media render completion.

### 11.3 Boundaries and status

- No actual Activity, WebView, VideoView, MediaPlayer, network fetch, media stream, or real UI rendering is invoked.
- No behavior fix is included: URL dedup remains process-local and URL-only; command IDs do not scope it; off→push auto-arm remains enabled; unsupported schemes remain rejected by Android while HTTP dispatch reports entry acceptance.
- No workflow changes were made in this P1-B batch; the already-authorized test-branch allowlist remains the only workflow delta from P1-A.
- Approximate cost: a small package-local runtime seam (about 20 lines), one Robolectric test class (about 230 lines), zero new dependencies. No new background resource cost; Production and Integration remain untouched.
- **Status:** P1-B seam and characterization tests are implemented on the isolated test branch; CI validation is pending. P1-B behavior remediation and actual render-completion observability remain open.


### 11.4 Full CI validation (Build #5087, 2027-01-02)

- Commit under test: `b4303f2e8492b40c6406e3065524100e71489be8`; workflow run `53282621203`; all **24/24 jobs succeeded**.
- Android XML artifact `18460156482` parsed locally: **119 suites, 811 tests, 0 failures, 0 errors, 0 skipped**. `CompanionModuleReplayTest` passed **7/7**.
- Debug and slim Release APK build steps both succeeded; APK artifact `18459109050`. Android E4 dual-AVD direct UDP topology smoke and E4 Debug process/SQLite isolation succeeded; Python, Windows/Linux recovery and process-validation jobs all succeeded.
- An earlier seam-only Build #5086 had one failure in the pre-existing `TrackingServiceAuthenticatedAckUdpIntegrationTest.longFragmentMessageArrivesThroughRealUdpIngressAndCommitsInboxBeforeFinalAck` at line 213 (804 tests, 1 failure). The final test-bearing Build #5087 completed the full suite with zero failures; no change was made to that unrelated test or its runtime.
- **Conclusion:** P1-B seam and seven characterization tests pass the complete CI. This validates only parser/dispatch policy and launch-request behavior. It does not prove UDP socket ingress/authentication, Activity visibility, media render completion, durable command-level idempotency, or exactly-once execution. P1-B behavior remediation remains open.


## 12. P1-C force_report / restart_udp read-only audit (2027-01-02)

### 12.1 Server-side queue and fast path

- `server2.py` `enqueue_command()` coalesces a pending row by the same device + action + payload, retaining the existing command ID and refreshing its timestamp. Once feedback/executed-ID processing removes that row, a later management request can create a new command ID.
- The management `/api/control` path queues ordinary actions for each target device before executing the UDP fast path. `force_report` and `restart_udp` both have UDP signal branches.
- The offline detector is a separate path: after a device crosses the configured offline threshold, it queues `force_report` and `restart_udp` once per offline-alert transition; it does not itself call the management UDP fast path.
- Therefore, a management operation can have both a UDP fast path and an HTTP queued fallback; queue coalescing is server-side pending-row coalescing, not Android cross-channel idempotency.

### 12.2 force_report findings

- UDP `FIND_ME_REPORT` builds `force_report|UDP` and uses the 60-second `isRecentlyExecuted()` gate before `sendReport(true, true)`.
- HTTP pending-command processing builds `force_report|HTTP|<commandId>` before dispatch. The key is distinct from the UDP key; a UDP-first / HTTP-fallback pair is not suppressed by the shared recent-execution map.
- HTTP `dispatchHttpCommand("force_report")` calls `sendReport(true, true)` and returns true. A same-ID HTTP retry is protected by executed-ID/feedback state; a new command ID is a new HTTP dedup key. The server's pending queue coalesces identical action/payload rows only while the row remains pending.
- Consequence: the two channels can each enter the report path for one logical management operation. This is a duplicate report/dispatch opportunity, not evidence of duplicate server-side command execution or exactly-once failure in every timing order.

### 12.3 restart_udp findings

- UDP `FIND_ME_RESTART_UDP` writes `recentExecutions["restart_udp"] = now` and exits the current primary listener receive loop with `break`. The complete TrackingService source has no read/check of that key; it is not an effective dedup gate.
- The UDP receive-loop `finally` retires the concrete listener instance and, absent a generation change or explicit stop intent, schedules the existing listener retry/backoff path. This is not the same operation as calling `requestRescueListenerRestart()`.
- HTTP `dispatchHttpCommand("restart_udp")` calls `requestRescueListenerRestart()`. That method serializes with `lanPathReconcileLock`, retires the active primary listener, increments `lanSocketGeneration`, reconciles secondary listeners, closes the old socket or triggers listener startup when no socket is published. The old listener's cleanup detects the changed generation and performs immediate handoff.
- The lifecycle lock and generation/lease protections are real protections on the HTTP/path-reconcile restart route; they do not make the UDP marker effective or unify UDP and HTTP restart semantics.
- Consequence: one management action can cause the UDP listener loop to exit/retry and later cause the HTTP fallback to request another explicit generation restart. Exact occurrence depends on delivery/report timing; source proves the two independent paths and missing shared gate, not that every operation produces two restarts.

### 12.4 Safe test proposal and boundaries

- `force_report`: fake the report-entry boundary; cover UDP→HTTP and HTTP→UDP for one logical operation, same HTTP command ID retry, and a distinct HTTP command ID. Assert entry counts and dedup-key behavior without making network reports.
- `restart_udp`: use a fake listener lifecycle boundary / pure decision helper to assert UDP receive-loop retirement intent versus HTTP generation-restart request, including duplicate UDP signal, UDP→HTTP fallback, and repeated HTTP IDs. Do not bind/close a real port or start a listener worker in Robolectric.
- Add a concurrency characterization only if it can exercise the existing generation/owner decision with deterministic fakes; do not simulate a live Wi-Fi path change or introduce polling.
- HTTP accepted/feedback means the command entry returned true. For `force_report`, it does not prove the server received a subsequent report. For `restart_udp`, it does not prove the replacement listener reached READY or received a packet.
- No P1-C runtime or test code has been changed in this audit. Proposed test seams are not yet authorized. No behavior change, dedup-window change, retry/backoff change, or lifecycle-policy change is proposed by this read-only finding.

### 12.5 Cost and status

- Read-only source audit and documentation only: runtime 0 lines, test 0 lines, workflow 0 lines, dependency 0, new background resources 0.
- **Status:** P1-C minimal test seam and deterministic characterization tests are implemented on the isolated test branch and passed full CI. Behavior remediation and end-to-end report/listener outcome verification remain open.

### 12.6 P1-C approved test seam and CI closure (2027-01-02)

- User approved the minimal P1-C test seam and characterization tests on the isolated test branch only. No behavior change, dedup-window change, retry/backoff change, listener lifecycle policy change, or workflow change was authorized.
- `TrackingServiceP1CReplayTest`: 5 tests passed. It characterizes force_report channel ordering/same-ID HTTP retry/new-ID behavior and restart_udp UDP marker/HTTP generation-restart entry semantics with fakes; it does not send a real report or bind/close a real socket.
- The same full run also passed the pre-existing `TrackingServiceCrossChannelReplayTest` 2/2 and `TrackingServiceListenerLifecycleSeamTest` 23/23. These suites do not start a real listener worker or assert a real replacement listener READY/ingress.
- Final GitHub Actions run #5090 (run ID `53284450876`): 24/24 jobs success. Android XML: 120 suites / 816 tests, 0 failures, 0 errors, 0 skipped; new P1-C class 5/5 and the pre-existing cross-channel/lifecycle suites 2/2 and 23/23. `testDebugUnitTest`, `assembleDebug`, and `assembleRelease -PincludeDiagnostics=false` all succeeded. Python full validation, Windows/Linux checks, E4 dual-AVD topology smoke, and Android E4 process/SQLite isolation also succeeded.
- One earlier CI attempt failed a Python static source contract because the first test seam changed the visible HTTP restart call form. The seam was adjusted so the default path still directly invokes the original `requestRescueListenerRestart("restart_udp")`; the subsequent full run passed all 24 jobs. The static contract was preserved, not weakened.
- **Cost:** narrow package-private test seams and fake-backed tests only; no new dependency, timer, polling, thread, wakelock, socket, network side effect, or background resource. Workflow unchanged. No Integration/Production source changes.
- **Coverage boundary:** these are deterministic entry/lifecycle characterization tests, not proof of exactly-once behavior, server receipt of a follow-up report, actual socket restart, listener READY, or packet ingress. P1-C test automation is closed; behavior fix and field-level outcome verification remain open.



## 13. WP4-B P1-D state-setting and payload compatibility read-only audit (2027-01-02)

### 13.1 Server queue and transport model

- `POST /api/control` reads `action` and `payload` from JSON without a per-action payload type/schema check (server2.py around lines 3170–3218). For supported actions, it resolves targets and enqueues the HTTP command before attempting the UDP fast path.
- `enqueue_command()` converts only Python `None` to an empty queue payload; otherwise it preserves the supplied value. A pending row with the same action and payload reuses its command ID and refreshes its timestamp. UDP signal construction interpolates the original payload into a string, so JSON null/non-string payloads can differ from the queued HTTP representation.
- Android HTTP pending commands use `JSONObject.optString("payload", "")` and then `dispatchHttpCommand()` (TrackingService.java around lines 12044 onward). UDP action parsing remains inline in the primary listener receive loop (around lines 11592–11714).

### 13.2 Confirmed action-specific behavior differences

- **change_server:** UDP trims the URL and calls `saveNewServerUrl()`, then resets `consecutiveFailures`, calls `sendReport(true,true)`, and exits the receive loop even when `saveNewServerUrl()` rejects the URL (the helper logs/rejects but returns void). HTTP validates with `isValidUrl()` first and returns false without those follow-up effects for invalid input. UDP dedup resolves to the action-only `change_server|UDP` key, so a different URL can also be suppressed within the existing 60-second window; HTTP uses a command-ID key.
- **change_config:** UDP calls `handleUpdateConfigUrl(trimmedPayload)` without an outer URL validity check. The helper calls `saveRemoteConfigUrl()` and then resets the fetch time and invokes `fetchRemoteConfig()`; the save helper rejects invalid URLs but does not report that rejection to the caller. HTTP checks `isValidUrl()` first and returns false for invalid/empty input. No UDP recent-execution gate was found for this action.
- **set_sms_num:** UDP trims and writes the third split field even when it is empty. HTTP writes only when payload is non-null/non-empty and stores it without trimming. Empty, whitespace-only, and padded values therefore can produce different stored values. A JSON null is normalized to an empty HTTP queue payload by server2, while the UDP f-string representation can become the literal `None`.
- **set_cloud_log:** UDP trims then treats only `"1"` as true; HTTP treats only the exact untrimmed `"1"` as true. For example, `" 1 "` produces true over UDP and false over HTTP. Other values map to false on both paths.
- **elder_mode:** UDP trims and accepts `1` or case-insensitive `true`; HTTP accepts those values without trimming. A normal management request includes the payload delimiter, so an empty payload means false on both routes. A bare UDP frame with no third field takes the legacy toggle branch, while HTTP empty/missing payload sets false.
- **custom_msg:** UDP trims content before building the content-based dedup key and calling `showFloatingMessage()`; HTTP dedup uses the raw payload and dispatches only when non-empty. Whitespace differences can bypass cross-channel content dedup; an empty UDP content can reach the display/history path while empty HTTP is accepted as a no-op. `showFloatingMessage()` also writes message history and calls server sync, so duplicate display entry can repeat more than a visual update.
- **clear_history / clear_chat:** both transports call the corresponding same local action, but they clear different stores: `msg_history` versus `chat_history`. UDP writes recent-execution markers for these actions, but no matching marker read/gate was found. Repeated delivery leaves the same cleared final state but can repeat UI notification/log side effects.
- **lock_chat / unlock_chat:** both transports call the same absolute `setChatLocked(true/false)` operation. UDP marker writes are not read as dedup gates. Repeating the same action is state-idempotent; opposite actions remain order-sensitive. UDP also posts a toast that HTTP does not.

### 13.3 Safe test feasibility and proposed coverage

- HTTP can be exercised through the existing private `parseResponse(JSONObject)` pending-command path using Robolectric, as in P1-C. Pure state helpers such as `setChatLocked` and `setElderMode` can be inspected/invoked reflectively without real network or media effects.
- No general injectable UDP command dispatcher exists for these P1-D actions; their parsing and effects are inline in the listener loop. Existing listener integration tests use datagram sockets, but P1-D constraints prohibit adding socket/thread/network side effects. Do not reuse that path for this batch without a revised explicit boundary.
- First-pass tests should cover fixed setters (`lock_chat`, `unlock_chat`), local store isolation (`clear_history`, `clear_chat`), payload coercion (`set_sms_num`, `set_cloud_log`, `elder_mode`), URL validity and follow-up invocation (`change_server`, `change_config`), and content normalization/empty payload (`custom_msg`). Include UDP→HTTP and HTTP→UDP, same command ID retry/new ID, normal/empty/whitespace/null/wrong-type payload classes where safely observable.
- `change_server` requires a fake report/restart boundary; `change_config` requires a fake config-fetch boundary; `custom_msg` requires a fake display/history/server-sync boundary. No such general action-specific fake seam was found in this read-only inspection. If those transport branches must be behavior-tested rather than source-contract checked, a narrowly scoped pure dispatcher extraction/fake boundary will need separate explicit approval.
- Keep `chat_msg` excluded: it remains on the dedicated LAN v2 message identity/Outbox/ACK path. Do not change legacy coercion, empty payload, URL validation, or toggle behavior as a side effect of characterization.

### 13.4 Cost and status

- This P1-D pass is read-only: runtime 0 lines, tests 0 lines, workflow 0 lines, dependencies 0, new background resources 0.
- Findings are source-confirmed; effects requiring report/config fetch/display are identified as invocation-level outcomes, not proof of successful network delivery or visible UI completion.
- **Status:** P1-D source audit and proposed safe test matrix recorded. No implementation is authorized by this audit. Await explicit approval before adding any seam or tests. P1-A/B/C characterization status is unchanged; WP4-B/P1 remains open.
