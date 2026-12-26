# P0 Primary Listener F51/F46/F47/F07 currentization

- Review date: 2026-12-26
- Review type: read-only, source and test inventory comparison
- Status: REVIEWED / ADAPTATION_REQUIRED
- No runtime/test/workflow modification performed.

## 1. Exact comparison baseline

| Item | Ref / SHA |
|---|---|
| Integration HEAD at review start | 0e6ef033aebc4ecd0221542e947ae516830336de |
| Integration TrackingService Blob | fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104 |
| P0 branch HEAD | 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648 |
| P0 TrackingService Blob | 42b94d5f778d8e567b11dfa28399823b935f502e |
| Merge base | 74cce04635644a6e783254684bf1a93cfd835304 |
| Compare | P0 ahead 146 / behind 1382; 17 changed paths |

This is a parallel candidate branch. The ahead/behind count is ancestry evidence, not an absorption size or merge recommendation.

## 2. Unique behavior found

### F51 — failure accounting
Integration finalizer calls revokeLanChatListenerResource(listenerInstance) before checking !listenerInstance.isStopRequested(). The revoke path calls requestStop(), so a genuine bind/receive failure can be classified as intentional stop and not increment the shared backoff counter.

P0 snapshots stopRequestedBeforeCleanup before its own revoke, then uses the snapshot when recording failure. This fixes the direct ordering defect, but still needs a defined outcome for an external stop racing immediately after the snapshot and before cleanup. A deterministic test must lock down that policy.

### F07 — replaceable retry
Integration posts an anonymous Handler callback; there is no stored callback identity. P0 adds pendingLanChatListenerRetry under a dedicated lock, cancels previous callbacks, checks pending identity inside run(), cancels on new admission and onDestroy, and avoids scheduling while a Listener is already active.

Required dynamic coverage: callback already dequeued when cancellation/replacement occurs; duplicate failure/network events; destroy while retry is pending; no stale callback may restart a replacement or destroyed Service.

### F46 — Thread.start failure
Integration cleans up and rethrows RuntimeException from Thread.start(). P0 cleans up, then distinguishes changed generation (event-driven immediate handoff) from same-generation failure (failure accounting and bounded retry).

Required dynamic coverage: injectable Thread starter throws; exact Owner/Lease/Socket/MulticastLock cleanup; one failure count; one retry; no retry after destroy; changed-generation handoff is not counted as a genuine failure.

### F47 — pre-start handoff
Integration attachThread(false) and startAllowed(false) paths can clean up and return without re-admitting when Path/Socket generation changed. P0 checks the generation and triggers the new admission.

Required dynamic coverage: force generation change between publication and thread attachment/start; exactly one new admission; same-generation intentional stop/destroy does not restart.

## 3. Test evidence and gap

- P0 static contract suite: tests/test_ts_net_01_primary_listener_admission_contract.py, Blob a2eb86dd14a804d4c10d04a8084828d1810f3b4d, 12 tests. It verifies source ordering and presence of recovery/callback identity contracts.
- LanChatListenerRetryBackoffTest Blob 297960d6384461e740ea02f61456ca947aa1b1f6 is identical in Integration and P0; it tests initial delay, exponential delay/cap and reset on readiness only.
- No deterministic Java runtime tests were found in the inspected test inventory for F51 failure wiring, stale finalizer vs replacement, F07 dequeued callback identity, F46 Thread.start failure, or F47 pre-start generation handoff.
- Static source checks are useful regression tripwires but cannot establish concurrency behavior or resource cleanup.

## 4. F50 compatibility boundary

Integration has since added exact-owner MulticastLock release via releaseLanMulticastLock(listenerInstance). P0's older code uses releaseLanMulticastLock() without the exact owner parameter. Any adaptation must preserve the current Integration lock owner identity, acquisition-after-ingress-lease contract, and Path Write Gate ordering. Do not transplant P0's full TrackingService block.

## 5. Recommended implementation sequence (not authorized by this review)

1. Add deterministic test seams for listener stop/failure classification and Thread start/attach.
2. Add F51 tests: genuine failure counted once; intentional stop/destroy excluded; stop-vs-snapshot race specified; stale old Listener cannot mutate replacement budget.
3. Add F07 tests: one replaceable retry, stale dequeued Runnable no-op after cancel/replacement/destroy, new admission cancels pending retry.
4. Add F46/F47 tests: Thread.start failure cleanup and bounded retry; generation change before attach/start produces exactly one event-driven handoff.
5. Adapt the smallest cohesive runtime slice while preserving F50 exact-owner lock semantics; run focused tests, full CI to terminal, then dual AVD.
6. Reassess whether F51 should be separated from F07/F46/F47 or implemented as one lifecycle contract batch after the test seam reveals coupling.

No implementation, merge, production sync, install, deployment or device action is authorized by this review.


## 6. Proposed deterministic test seam (design only)

Keep the seam narrow and reuse the existing Robolectric service test harness. Do not add a new runtime executor, timer, watchdog, polling loop or parallel scheduler.

- **Failure classification:** extract a package-private pure decision helper receiving listenerFailed, serviceDestroyed, generationChanged, stopIntentCaptured and exactOwnerCurrent. Test that only a genuine failure from the still-current owner consumes the shared failure budget. The stop-intent snapshot is the classification linearization point: a stop request already visible at snapshot time wins; a stop arriving after the snapshot does not retroactively reclassify a failure already observed. If that semantic is unacceptable, replace the boolean with an explicit atomic terminal-cause transition before implementation.
- **F51 snapshot race:** use a bounded CountDownLatch test barrier around the snapshot/cleanup boundary. Test stop-before-snapshot (no count), failure snapshot then stop (count once), and cleanup's own revoke (must not suppress the already-classified failure). No sleeps or timing guesses.
- **Stale finalizer:** hold old Listener finalization, publish a replacement owner/lease/generation, then release old finalizer. Assert the replacement's failure budget, active owner, lease and MulticastLock are unchanged.
- **F07 retry identity:** capture retry A, replace/cancel it with retry B, invoke A directly after it was dequeued; A must no-op. Verify B is the only pending retry, new Listener admission cancels it, and onDestroy makes it inert.
- **F46 Thread.start failure:** add one package-private overridable start method whose production implementation calls Thread.start(). Test subclass throws a controlled RuntimeException. Assert exact old Owner/Lease/Socket/MulticastLock cleanup; same-generation failure is counted once and gets one bounded retry; changed generation gets one immediate event-driven handoff and no failure count; destroyed Service gets no retry.
- **F47 pre-start handoff:** add a narrow attach/start barrier or wrapper so the test can advance Path/Service generation after Instance publication but before thread attachment/start. Assert exactly one re-admission for a changed generation, and no retry/re-admission for intentional same-generation stop or destroy.
- **F50 compatibility:** all tests must assert old Listener cleanup cannot release a replacement owner's MulticastLock. Use the existing owner-identity release path; do not reintroduce an unowned release helper.

### Acceptance matrix before runtime adaptation

| Scenario | Expected result |
|---|---|
| Genuine bind/receive failure, current owner | failureCount +1 exactly once |
| Intentional stop visible before snapshot | no failure increment |
| Stop after failure snapshot | failure classification remains deterministic per documented linearization point |
| Old Listener finalizer after replacement READY | no replacement state/budget/lock mutation |
| Cancelled/dequeued stale retry A | no-op; retry B remains authoritative |
| New admission or Service destroy with retry pending | retry cancelled/inert |
| Thread.start throws, same generation | cleanup + one bounded retry |
| Thread.start throws, generation changed | one event-driven handoff; no failure penalty |
| Pre-start attach/start loses to new generation | exactly one new admission |
| Old owner cleanup after new owner acquired lock | new owner lock remains held |

These are implementation acceptance requirements, not evidence that the tests or runtime behavior already exist.


## 7. Authorized test-seam batch — 2026-12-26

- User authorization: add narrow package-private test seams in `TrackingService` and deterministic seam tests only; no runtime defect correction in this batch.
- Integration commit: `d51e3c593473bb905b3ef4ccca82202ae269bbff`.
- `TrackingService.java` new Blob: `bb931f3dce11d19402bdd23b25c3f483d1f14eca`.
- New test: `TrackingServiceListenerLifecycleSeamTest.java`, Blob `cc6e198adadefb2581de431f03d226d3b16aef93`.
- Added package-private `startLanChatListenerThread(Thread)`, defaulting to `Thread.start()`, and `postLanChatListenerRetry(Runnable,long)`, defaulting to the existing `Handler.postDelayed()`. Production call sites now pass through these exact-delegation seams. No retry identity, cancellation, failure-classification, generation-handoff or recovery behavior was added.
- Four focused tests cover default Thread delegation, injected start exception propagation at the seam, default Handler delay behavior, and deterministic capture/invocation of a retry callback.
- **Coverage limitation:** these tests prove seam operation and default delegation only. They do not yet prove F51 failure accounting, stale-finalizer isolation, F07 replace/cancel/dequeued callback semantics, F46 cleanup/retry recovery, or F47 pre-start re-admission. Those remain open and must not be marked fixed.
- CI for this commit is still running at this documentation snapshot: Build APK Run `51907829193`; E4 Gate 1 Run `51907829261`. Several non-Android validation jobs have passed, but no full-run conclusion or Android unit-test report is available yet.
- Next gate: follow both runs and all jobs to terminal state. Build APK must execute `testDebugUnitTest`; inspect its XML report for the new seam test class and full suite totals. E4 runs are acceptance regressions, not proof of F51/F46/F47/F07 behavior. Update this section with final Run/Job/artifact evidence only after terminal results.
- No production branch sync, PR merge, release, install, deployment or real-device action.


## 8. Source-contract correction and CI retry — 2026-12-26

- First Build APK Run `51907829193` reached `validate-python` and failed one of 633 tests: `test_primary_listener_rechecks_destroy_state_before_thread_start_and_socket_bind` still searched for the literal `listenerThread.start()`, which moved behind the new exact-delegation seam. The failure was a stale source-text expectation, not an Android runtime or network failure. The Build job was skipped because its validation dependency failed.
- Corrective commit: `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`, changing only `tests/test_lan_secondary_listener_contract.py`. The contract now checks that `startLanChatListenerThread(listenerThread)` remains after the `startAllowed` gate and separately asserts that the seam's default implementation still contains `listenerThread.start();`. No check was removed or relaxed.
- Retry Build APK Run: `51908033563`, head SHA `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`, in progress at this checkpoint. Its Android unit-test/build job has not yet reached terminal state.
- E4 Gate 1 Run `51907829261`, tested app/source SHA `d51e3c593473bb905b3ef4ccca82202ae269bbff`, remains in progress. It tests the same Android app code as the retry SHA; the retry commit only changes a Python source-contract test.
- Continue following all jobs in the retry Build and E4 Gate 1 runs to terminal state. Do not call the batch complete until the full Build passes, `testDebugUnitTest` reports the new Java seam test class, and the applicable E4 run is terminal.

## 9. CI / dual-AVD terminal evidence — 2026-12-26

### Build APK
- Workflow Run `51908033563`, terminal conclusion `success`, tested commit `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`; all 10/10 jobs succeeded.
- Build job `160487028817`: `testDebugUnitTest assembleDebug` and `assembleRelease -PincludeDiagnostics=false` both completed successfully; diagnostic and production-slim APK variants uploaded.
- Downloaded and inspected artifact `17895424674` (`android-unit-test-reports`). Parsed 101 XML test suites: **663 tests, 0 failures, 0 errors, 0 skipped**. New `TrackingServiceListenerLifecycleSeamTest` XML is present with 4 tests, 0 failures/errors/skips; HTML class report is also present.
- Other artifacts: `17896890335` (`app-diagnostic-and-slim-apks`), `17896910903` (`e4-dual-avd-network-diagnostics`), `17896219001` (`android-e4-process-isolation-reports`).

### E4 Gate 1 and dual-AVD acceptance
- E4 Gate 1 Run `51907829261`, terminal conclusion `success`, app source commit `d51e3c593473bb905b3ef4ccca82202ae269bbff`; job `160485957897` succeeded.
- Distinct cold-boot API 30 sender/receiver AVDs were created. Gate phases all returned success: AVD boot/guest readiness (52,074 ms), guest network/route readiness (15,513 ms), install (4,438 ms), topology UDP preflight (5,536 ms), production receiver startup/ROLE_READY (1,203 ms), production sender delivery/durable ACK (21,639 ms), receiver completion join (14 ms), N1 Wi-Fi loss/recovery (6,456 ms), N2 network callback burst (30,134 ms). Cleanup was best-effort (3,024 ms).
- Gate 1 diagnostics artifact: `17896661104` (`e4-gate1-dual-avd-diagnostics`).
- Build-run dual-AVD topology smoke job `160486598879` succeeded: direct guest-to-guest UDP echo plus production long-message delivery between independent AVDs. E4 process/SQLite isolation job `160486598711` succeeded, and its workflow verified both required process/SQLite isolation test cases.
- These results establish CI and dual-AVD acceptance for the current F50 baseline plus the test-seam-only code. They are not real-device/OEM verification and do not establish F51/F46/F47/F07 lifecycle race correctness.

### Disposition / next work
- The narrow seam scaffold is **CI_VERIFIED / DUAL_AVD_REGRESSION_VERIFIED**. Its four tests verify exact default delegation and deterministic injection/capture only.
- Do not label F51/F46/F47/F07 fixed or fully tested. Remaining missing behavior-level tests include failure-accounting/stop snapshot races, stale finalizer vs replacement ownership, dequeued stale retry callback identity/cancellation, start-failure cleanup and bounded recovery, and pre-start generation-change re-admission.
- Next technical step is a separately reviewed, behavior-level deterministic test design. The existing two seams alone are not sufficient evidence for those race contracts; decide whether to introduce a richer test harness / narrow injectable collaborators, or move to an explicitly authorized minimal runtime adaptation with tests. No runtime adaptation is included in this completed batch.
- No production branch sync, PR merge, APK installation, deployment, or real-device operation occurred.


## 10. F46/F47 minimal runtime adaptation — CI and dual-AVD terminal evidence (2026-12-26)

- Authorized integration-only runtime/test commit: `fb6acc2d50afbce0b860393ab6e9883979b67b49`, parent `d516c21577d1dddb4984b9d3876dc2eacc197170`.
- Changed paths and exact cost: `TrackingService.java` +51/-1; `TrackingServiceListenerLifecycleSeamTest.java` +40; `tests/test_lan_secondary_listener_contract.py` +23. Total +114/-1 across 3 files (115 changed lines). No dependency, new worker, polling loop, or new module.
- Runtime change: a pure `PrimaryListenerStartRecovery` decision classifies service-destroyed/same-generation intentional stop as NONE, generation change as immediate HANDOFF, and same-generation genuine Thread.start failure as BACKOFF_RETRY. The classification is used in attachThread(false), startAllowed(false), and Thread.start RuntimeException paths. Cleanup retains exact-owner `releaseLanMulticastLock(listenerInstance)`.
- Tests: lifecycle suite now has 9 tests. Four test the Thread/Handler exact-delegation and injection seams; five test deterministic recovery-decision outcomes (same-generation failure, changed-generation handoff, destroyed service, intentional stop, and pre-start generation loss). Python source-contract suite also checks the guarded call sites and exact default Thread.start delegation.
- Build APK Run `51909618146`, attempt 2, commit `fb6acc2d50afbce0b860393ab6e9883979b67b49`: terminal success, all 10/10 jobs succeeded. Android unit report artifact `17896079947`: 101 XML suites, 668 tests, 0 failures, 0 errors, 0 skipped; lifecycle suite 9/9 passed. APK artifacts `17896802781`; dual-AVD topology diagnostics `17896663050`; process-isolation report `17897012566`.
- E4 Gate 1 Run `51909618209`, attempt 2, same commit: terminal success, job `160494184317` and every step succeeded. Diagnostics artifact `17897861246`.
- Gate 1 logs prove natural discovery began with 0 targets, authenticated `chat.ack` expanded targets to 1, route cache was populated, and two 2700-character messages reached durable ACK with bitmap `111111111`. Receiver restart recovered 8 partial fragments and committed the completed message. Lease-revoke ACK completed after the old socket/path became non-current. N1 Wi-Fi loss/recovery and N2 callback-burst instrumentation both passed.
- Phase timings: cold AVD boot 71,891 ms; network/route readiness 11,010 ms; APK install 4,246 ms; UDP topology preflight 3,973 ms; receiver ROLE_READY 1,187 ms; production sender delivery/durable ACK 21,286 ms; receiver join 25 ms; N1 recovery 5,972 ms; N2 callback burst 29,547 ms; cleanup best-effort 3,013 ms.
- The earlier asynchronous `verifiedPeerCacheContains` assertion did not recur. This run's log explicitly shows `routeBeforeAckCommit=true`, `targetsAfterChatAck=1`, and subsequent successful delivery. The evidence supports a test synchronization race in the earlier attempt, not a stable production route-cache failure.
- **Coverage boundary:** all CI and E4 gates pass, but the five new Java behavior tests exercise the pure recovery classifier, not the complete private `startRescueListener()` side-effect path under a forced Thread.start exception or attach/start race. E4 proves normal production delivery/network lifecycle, not injected F46/F47 failure recovery. Therefore mark implementation **CI_VERIFIED / DUAL_AVD_REGRESSION_VERIFIED**, while retaining a targeted residual test item for end-to-end failure cleanup/retry/handoff side effects before claiming exhaustive lifecycle-race proof.
- No production branch source/docs were changed, no merge/PR, APK install outside CI, deployment, or real-device test occurred.

### Benefit and code-cost assessment

- Benefit: closes the two identified recovery-decision gaps in the integration runtime; generation change is not penalized by same-generation backoff, genuine same-generation start failure selects bounded retry, and stale pre-start admission only hands off when the generation actually changed. F50 owner-aware lock release is preserved. All 668 Android unit tests and the full 10-job Build plus E4 Gate 1 dual-AVD workflow pass.
- Code cost: 51 net runtime lines (51 additions, 1 deletion) plus 63 test lines across two test files; 3 files touched; no dependency/module/thread/timer growth. Maintenance cost is one small enum + pure classifier and three explicit call-site decisions. The existing Handler retry mechanism is reused.
- Net: favorable and localized, but the evidence is sufficient for integration-branch CI/AVD acceptance, not yet a claim that forced start-failure cleanup and every race side effect have been exhaustively exercised. F51/F07 remain open and separate.


## 11. F46/F47 production-entry failure-path tests and E4 harness route repair — terminal evidence (2026-12-26)

> 本节更新并 supersede §10 中“缺少真实 startRescueListener() failure side-effect test”的残余项：新增的四个生产入口 Robolectric 场景已在 Run #4650 全部通过；§10 保留为此前验收时点的历史记录。

### CI and Android unit tests

- E4 harness route-preflight commit: `a803639910632a67408c5c7d1c12898afec32992` (workflow only; `.github/workflows/build.yml` +37/-4).
- First Run #4649 / ID `51922515158`: dual-AVD direct UDP job and E4 process/SQLite isolation job both passed. The build job exposed one unrelated test timing race: `defaultThreadSeamStartsTheSuppliedThread` asserted `!worker.isAlive()` immediately after a CountDownLatch was released by the worker. The latch proves the task ran, not that the thread has terminated.
- Test-only correction commit: `2150756b1e2194ef1e894e081e8c0f17047be5ea`, parent `a803639910632a67408c5c7d1c12898afec32992`; only `TrackingServiceListenerLifecycleSeamTest.java` changed (+2/-1). It joins the supplied worker before asserting termination; the assertion remains strict.
- Final Run #4650 / ID `51922925860`, tested HEAD `2150756b1e2194ef1e894e081e8c0f17047be5ea`: **10/10 Jobs completed/success**. Build job `160534714470` completed `testDebugUnitTest`, Debug APK build, and `assembleRelease -PincludeDiagnostics=false`.
- Downloaded unit-test artifact `17902162300`; parsed all XML reports: **672 tests, 0 failures, 0 errors, 0 skipped**. The four real `startRescueListener()` production-entry scenarios passed:
  - `sameGenerationStartFailureCleansOwnerAndSchedulesExactlyOneBackoff`
  - `generationChangeDuringStartFailureHandsOffWithoutBackoff`
  - `preStartAdmissionLossOnlyHandsOffWhenGenerationChanged`
  - `sameGenerationFailedAttachDoesNotScheduleRestart`
- The lifecycle suite also passed `defaultThreadSeamStartsTheSuppliedThread` after the join-order correction. The prior #4649 failure was a test assertion race, not a production runtime failure.

### Dual-AVD route diagnosis and direct UDP

- Run #4649 AVD job `160532903268` passed direct UDP, but both AVDs happened to have the peer IPv4 route in the `wlan0` policy table; the new conditional repair branch was not exercised in that run.
- Run #4650 AVD job `160534238840` naturally reproduced the missing-route condition on receiver `emulator-5556`: its active default was Wi-Fi Network 100 and its active `LinkProperties` advertised `10.0.2.0/24` on `wlan0`, while the `wlan0` policy table lacked that route.
- The harness applied the guarded route repair and logged:
  - `HARNESS_ROUTE_REPAIR: emulator-5556 ...`
  - mark `0x10064`: `10.0.2.16 from 10.0.2.17 dev wlan0 table wlan0`
  - mark `0x64`: `10.0.2.16 from 10.0.2.17 dev wlan0 table wlan0`
  - `HARNESS_ROUTE_REPAIRED`
- The job then completed both bound-network UDP directions: sender `SENDER_ECHO_OK`, receiver `RECEIVED_AND_ECHOED`, and both instrumentation invocations reported `OK (1 test)`. This proves the repaired policy route was usable by the Wi-Fi-bound UDP sockets; it is no longer merely a route-table text assertion.
- E4 process/SQLite job `160534238741` also passed and explicitly verified both independent-process ledger isolation and recovery after receiver process death with a fresh Service Epoch.
- Run #4650 artifacts: `17902631599` dual-AVD network diagnostics; `17902506396` process-isolation reports; `17902162300` unit-test reports; `17902092540` diagnostic and slim APK variants.

### Code cost, resource principles, and final disposition

- Total code/test change across the two commits: 2 files, `.github/workflows/build.yml` (+37/-4) and `TrackingServiceListenerLifecycleSeamTest.java` (+2/-1), total **+39/-5**. No Android production runtime source, protocol, schema, dependency, or application configuration changed.
- Harness route repair is strictly conditional on active Wi-Fi Network identity, the same active Network's LinkProperties advertising the peer route on `wlan0`, and the expected local IPv4 being assigned to `wlan0`. It then verifies both policy fwmarks before allowing the UDP test to proceed. If preconditions or route selection fail, the job remains red and captures diagnostics; it does not bypass the gate.
- Energy/complexity: no production listener, socket, multicast lock, thread, timer, polling, scan, or wakeup behavior was added. The existing bounded CI topology wait remains harness-only; route repair itself is a one-shot operation. No real-device idle-power measurement was performed or implied.
- F46/F47 status: **IMPLEMENTATION + PRODUCTION-ENTRY FAILURE TESTS + FULL CI + DUAL-AVD REGRESSION VERIFIED on the integration branch**. The direct injected failure/attach branches are exercised by Robolectric production-entry tests; dual AVD proves normal Wi-Fi-bound UDP and process/network regression behavior, not forced failure injection on a physical device.
- F51 and F07 remain separate/open; this batch does not close their failure-accounting or replaceable-retry contracts. No production branch sync, PR merge, APK installation outside CI, deployment, or real-device operation occurred.


## 12. F51/F07 — Primary Listener failure accounting and single replaceable retry (2026-12-26)

**Status: CLOSED on `integration/device-finder-mainline` only.** This is an Integration implementation and verification closeout, not production promotion.

Final tested code HEAD: `2ac6c09c207bef39ed3cccc89eebaa41d57e8455`.

### F51 — failure accounting and stop/owner races

- Capture the Listener's stop intent at the start of `finally`, before `revokeLanChatListenerResource()` performs its own stop request. Cleanup can no longer erase the distinction between an external intentional stop and a genuine bind/receive failure.
- Determine exact current ownership under `rescueLock`; only the still-current Listener instance/thread may update the primary failure budget, clear primary state, release its exact-owner MulticastLock, or request recovery.
- Record the failure count while `rescueLock` still serializes retirement against replacement admission/READY. A stale finalizer cannot charge a replacement Listener's budget.
- A stop visible before the snapshot is not counted or retried. A stop arriving after a failure snapshot cannot retroactively reclassify that already-observed failure. A generation change still takes the immediate event-driven handoff path.

### F07 — one replaceable retry callback

- Both primary start-thread failure and receive-loop finalization now use one service-owned pending callback identity on the existing main-thread `Handler`.
- A new retry replaces the old callback; a callback already dequeued but no longer authoritative is inert.
- Retry scheduling is rejected while a primary Listener is active. A new admission cancels stale work both at entry and after successful publication, closing the post/cancel/admission race. Service destruction cancels the pending callback.
- A failed Handler post clears the pending identity; it cannot leave phantom retry state.
- F50 exact-owner MulticastLock release semantics remain intact.

### Deterministic verification

Ten new Java tests cover the F51/F07 contracts: six retry-scheduler/admission/destroy cases and four production-listener finalizer cases. The final Android unit report is **682 tests / 0 failures / 0 errors / 0 skipped**. The Python source-contract suite is **636 tests / 0 failures**.

Final CI evidence:

- Build workflow **Run #4656 / ID `51926678975`** on the final tested SHA: **10/10 jobs success**.
- Android unit report artifact: `17903832972`.
- Diagnostic Debug and diagnostics-stripped unsigned Release APK artifact: `17904132266` (552,680-byte diagnostic APK; 362,903-byte slim Release APK). These artifacts were not installed on a real device.
- Dual-AVD direct UDP artifact: `17904132257`; sender and receiver each passed `directGuestToGuestUdpEcho`.
- Process/SQLite isolation artifact: `17904037179`; the two applicable API 30 tests passed: `servicesRunInDifferentProcessesWithIndependentSqliteLedgers` and `completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch`. Five tests were intentionally skipped by their dedicated-workflow assumptions.
- Standalone **E4 Gate 1 Run #150 / ID `51926679044`** on the final tested SHA: success; diagnostics artifact `17903618490`. Production long-message delivery and durable ACK passed. N1 Wi-Fi loss/recovery passed. N2 completed three Wi-Fi disable/enable cycles; the observed Network Generation/Path Revision pairs advanced through 3, 5, and 7 while each settled cycle retained exactly one Listener, one Lease, and one tracked Network.

### Repair evaluation, code cost, and tradeoffs

- Production runtime cost: `TrackingService.java` **+83/-25 lines**. The change adds one retry lock, one pending Runnable reference, stop-snapshot/failure-eligibility logic, and replace/cancel methods. It adds no class, module, dependency, worker thread, executor, or second scheduler.
- Test/contract cost: two Java test files **+325/-8 lines** and two Python contract files **+53/-3 lines**. Across the five changed code/test files: **+461/-36 lines**.
- Benefit: genuine same-generation failures now consume the bounded retry budget exactly once; intentional stops do not; stale finalizers cannot corrupt replacement ownership; duplicate retry callbacks cannot accumulate or restart a replacement.
- Tradeoff: one explicit service-level lock and callback identity add a small amount of lifecycle state, but bound the scheduler to O(1) pending work and remove the former untracked anonymous callbacks.
- Sensing/energy review: no polling, periodic timer, scan, or new idle network traffic was added. The existing Handler posts one delayed callback only after a failure/controlled listener exit; it is replaced or canceled on admission/publication/destroy. No Listener, socket, or MulticastLock lifetime was lengthened by a new background component; F50 exact-owner release remains. N1/N2 validate event-driven network/path changes and bounded Listener/Lease counts, but do not measure CPU, wakeups, or idle power. **Near-zero energy is not claimed as a measured result.**
- Coverage boundary: final AVD evidence covers Wi-Fi loss/recovery, callback bursts, direct guest UDP, and process/SQLite isolation. It does not replace real-device OEM validation or independently prove mobile-only, VPN, hotspot, STA+AP, or idle-power behavior.

### CI failures and retest closure

The path to the final green run included test/contract corrections, not unaddressed runtime failures: the first Python run exposed an obsolete assertion for the old `rescueListenerThread == null` condition; a subsequent compile caught a test's direct access to a private field; the first finalizer integration run exposed reflection helpers that did not search the `TrackingService` superclass; and the next run exposed cleanup of a synthetic replacement registry entry. Each was corrected and rerun. One intermediate E4 Gate 1 run also timed out at the N1 Wi-Fi-loss callback; the same-code retest and final-SHA Run #150 both passed, with the final diagnostics confirming path revision advancement and recovery. The final Run #4656 and Gate 1 Run #150 are the acceptance evidence.

### Boundary and next gate

- No production runtime source was changed; no PR/merge, deployment, APK installation, or real-device test was performed.
- F46/F47 remain closed from the preceding Integration closeout; F51/F07 are now also closed on Integration.
- Next priority is selective branch feature convergence, using Git ancestry and incremental differences first. Do not merge whole branches or re-audit inherited code repeatedly.

## 13. F02 complete PathPlan / Primary Admission gate — Integration closeout (2026-12-26)

**Status: CLOSED on Integration only.** Final tested Integration HEAD: `7714233479a1bffafa74f63fbaf60b3b2e076f89`. Production runtime remains unchanged.

### Runtime behavior

- Added `lanChatPathPlanReady`, set true only after `refreshLanChatListenerPathPlan()` successfully publishes a complete Path Lifecycle snapshot. A complete empty snapshot is also ready and means no modern Primary Listener is admissible.
- `triggerRescueListener()` now defers before readiness and, after readiness, requires either a concrete planned primary or the existing verified pre-M legacy Wi-Fi fallback. A live Listener still returns immediately; no polling/retry loop was introduced.
- `startRescueListener()` independently applies `LanChatListenerPathAdmissionPolicy.canStart()` before publishing an owner, acquiring a lease, creating a worker, or opening a socket. Direct/internal callers cannot bypass the trigger gate.
- Sentinels `NO_WIFI`, `UNAVAILABLE`, `ERROR`, blank and null cannot become modern path identities. API 21–22 compatibility remains limited to a separately verified legacy Wi-Fi path. A validated AP-only primary remains admissible even when STA Wi-Fi is absent.

### Tests and exact evidence

- Added pure `LanChatListenerPathAdmissionPolicy` and 7 Java tests for incomplete plan, empty plan, sentinel rejection, valid STA/AP paths, AP-only primary, and verified pre-M fallback.
- Added 3 Python source-contract tests proving readiness publication ordering, trigger gating without timers, and direct-start defense-in-depth.
- Updated lifecycle seam fixture to use a complete synthetic PathPlan; updated the two production UDP integration fixtures to mark their explicitly published test plan ready.
- Build Run **#4658 / ID `51930618638`**, final tested SHA above: **10/10 jobs completed/success**.
- Android unit artifact `17904902880`: **689 tests / 0 failures / 0 errors / 0 skipped**. The 7 Admission policy tests, 19 Listener lifecycle seam tests, 6 Primary Listener UDP loop tests, and 2 two-Service durable UDP tests all passed.
- Python validation: **639 tests**, including all 3 new path-admission contracts, passed.
- Debug build and diagnostics-stripped `assembleRelease -PincludeDiagnostics=false` succeeded. APK artifact `17905845054`; no APK was installed.
- Dual-AVD direct UDP on final SHA: job `160558549255`, artifact `17904953624`; both cold-boot API 30 guests passed `directGuestToGuestUdpEcho`, with `SENDER_ECHO_OK` and `RECEIVED_AND_ECHOED`.
- API 30 process/SQLite isolation job `160558548913`, artifact `17905930173`: `servicesRunInDifferentProcessesWithIndependentSqliteLedgers` and `completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch` passed. Five other cases were intentionally skipped by dedicated-workflow assumptions.
- E4 Gate 1 Run **#151 / ID `51930163000`** passed on preceding SHA `4e30c0ac9424d097a437f0c8d6f6daaa349c2981`. The later `77142334` commit changes only the two-Service test fixture; production `TrackingService.java` Blob remains identical (`8f216a6577151320aec1214a492c394fa7e8fb91`). Gate 1 diagnostics artifact `17905037787` confirms production long-message delivery/durable ACK, N1 Wi-Fi loss/recovery, and N2 three Wi-Fi disable/enable cycles. Settled N2 cycles advanced Network Generation/Path Revision through 3/5/7 while retaining exactly one Listener, one Lease and one tracked Network.

### Failure / correction history

The first Build Run #4657 on `4e30c0ac` had two failures in `TrackingServiceTwoInstanceUdpSessionIntegrationTest`: its receiver fixture published a synthetic PathPlan but did not set the new readiness bit, so the production admission gate correctly refused startup. The Store-close assertions were secondary teardown noise after setup failed. The fixture was corrected in `77142334` to set readiness only after publishing the complete Path Lifecycle and PathPlan. Final Run #4658 passes both tests; no production guard was relaxed.

### Cost, benefit and energy review

- Seven code/test files: **+192/-8 lines**. Production runtime: `TrackingService.java` **+37/-3 lines** plus a pure policy class **+28 lines**. Remaining changes are Java/Python tests and fixture readiness.
- Benefit: prevents pathless/incomplete-plan Listener admission on modern Android and prevents cellular/VPN/default-route fallback from masquerading as LAN ingress; distinguishes “not yet observed” from a complete empty path set.
- Trade-off: one volatile readiness bit and one small pure policy class add bounded state, while startup may wait for the first complete network snapshot. This is preferable to opening a wildcard or non-LAN socket before path authority exists.
- Sensing/energy: no timer, polling, scan, executor, worker, socket, Listener or MulticastLock was added. Readiness is published on the existing event-driven path reconciliation; failed/incomplete snapshots remain deferred until a later callback. No new idle CPU/wakeup/network traffic is introduced. No idle-power measurement was made; near-zero energy is not claimed as a measured result.
- No production merge/PR, deployment, APK installation, or real-device/OEM validation. The AVD evidence is CI-only.

### Next dependency gate

F02 now satisfies the prerequisite that F48 must not start a Listener on an incomplete/pathless plan. Before implementing F48 event wake, absorb the separate narrow `LanTransferPathSet` behavior: when multiple optional unrepresented AP candidates are ambiguous, preserve already-validated Android STA paths but continue failing closed if no verified Wi-Fi path exists. Then implement F48's event-driven absent-primary wake across Wi-Fi fingerprint-unchanged and hotspot/tethering events. Keep these as separate batches.


## 14. Optional AP ambiguity preservation — Integration closeout (2026-12-26)

**Status: CLOSED on Integration only.** Final tested code SHA: `096304116174fda58b6045943db47a84204f9926`.

### Behavior

- `LanTransferPathSet.select()` no longer lets multiple ambiguous unrepresented local-interface candidates invalidate already validated Android Network/STA paths.
- When more than one optional candidate remains and `selected` already contains validated Android paths, the ambiguous optional candidate set is cleared; validated paths remain.
- When no validated Android path exists, multiple unrepresented candidates still throw `IOException`. A single unrepresented candidate remains eligible for the existing AP-only path behavior.
- Cellular/VPN-only interfaces remain excluded and cannot manufacture a LAN primary.

### Evidence

- Only two files changed: `LanTransferPathSet.java` and `LanTransferPathSetTest.java`, **+31/-4 lines**.
- `LanTransferPathSetTest`: **12 tests**, all passed, including STA preservation, fail-closed with no validated path, and cellular/VPN-only rejection.
- Build Run **#4659 / ID `51931712460`**, final SHA above: **10/10 jobs success**; Android unit reports artifact `17904764757`: **691 tests / 0 failures / 0 errors / 0 skipped**; Python validation: **639 tests**, passed.
- Dual-AVD direct guest UDP job `160562001117`, artifact `17905892019`: sender and receiver instrumentation each `OK (1 test)`, with `SENDER_ECHO_OK` and `RECEIVED_AND_ECHOED`.
- API 30 process/SQLite isolation job `160562001111`, artifact `17905787848`: both applicable independent-process/SQLite tests passed; five tests were intentionally skipped by dedicated-workflow assumptions.
- E4 Gate 1 **Run #152 / ID `51931712342`** passed on the exact final code SHA; diagnostics artifact `17905034168`. Production long-message delivery/durable ACK passed. N1 Wi-Fi loss/recovery advanced Network Generation/Path Revision from 2 to 3 and restored the current Wi-Fi Listener/Lease. N2 completed three Wi-Fi disable/enable cycles; settled states advanced generation/revision through 3, 5, 7 and retained exactly one Listener, one Lease and one tracked Network.

### Cost and energy

- Runtime/test cost is localized to two files, **+31/-4**. No `TrackingService` change, new dependency, class, module, listener, socket, worker, scheduler, timer, polling, scan or interface-role guess.
- Benefit: an ambiguous optional AP candidate set can no longer take down a known-good STA LAN path. Fail-closed behavior remains when no verified path exists.
- Trade-off: when AP candidates are ambiguous but a validated STA exists, all optional candidates are discarded for that snapshot; AP-only discovery waits for an unambiguous candidate set.
- Sensing/energy: this is selection over an already collected snapshot; it performs no additional enumeration or network activity. It may retain the existing STA path rather than suppressing it. No idle-power measurement was made; no measured near-zero-energy claim.

### Next

Proceed to F48: event-driven wake of an absent Primary Listener after a complete non-empty PathPlan becomes available, including Wi-Fi fingerprint-unchanged and hotspot/tethering events. Preserve the F02 readiness gate and F50/F51/F07 ownership semantics. No production merge/PR/deploy/install/real-device validation.


## 15. F48 absent-primary event wake — Integration closeout (2026-12-26)

**Status: CLOSED on Integration only.** Final tested tree SHA: `9ae0754b390a6b61a4a3ffb1cbba482048b58d4c`; production runtime Blob for `TrackingService.java`: `e712c5a1b1dcca14cdb7f3d92d151a3a8b3a55b5`.

### Behavior

- Wi-Fi path refresh now distinguishes unchanged STA fingerprint from a changed fingerprint without returning before the event wake. After the complete PathPlan refresh, an unchanged fingerprint can still wake a newly available Primary (for example, an AP path appeared while STA remained stable).
- Hotspot/tethering receiver now invokes the same event wake after its existing registry update and complete PathPlan refresh. The receiver remains best-effort; no OEM interface-name guess or polling fallback was added.
- User-requested LAN refresh also invokes the wake helper.
- The shared helper requires service alive, F02 `lanChatPathPlanReady`, and a concrete planned primary before calling the existing `triggerRescueListener()`.
- `triggerRescueListener()` now refuses to bypass a pending F07 retry callback. The original replaceable Handler callback remains the authority until it runs and performs the existing handoff. Already-listening state remains a no-op.

### Deterministic tests and exact evidence

- Added 3 Java lifecycle-seam tests: event wake starts one absent primary once; not-ready/complete-empty plans do not wake; a pending failure backoff is not bypassed. The seam class now has 22 passing tests.
- Added 3 Python source contracts for unchanged-fingerprint Network events, hotspot/user-refresh wiring, and preservation of readiness plus pending retry identity.
- Build Run **#4661 / ID `51933431803`**, final tree SHA above: **10/10 jobs success**.
- Android unit artifact `17906268276`: **694 tests / 0 failures / 0 errors / 0 skipped**.
- Python validation: **642 tests**, passed.
- Debug and diagnostics-stripped Release build succeeded; APK artifact `17906537820`.
- Dual-AVD direct UDP job `160567442286`, artifact `17907000784`: both independent API30 guests passed; sender `SENDER_ECHO_OK`, receiver `RECEIVED_AND_ECHOED`.
- API30 process/SQLite isolation job `160567442523`, artifact `17905569012`: both applicable independent-process/SQLite tests passed; five other cases were intentionally skipped by dedicated-workflow assumptions.
- E4 Gate 1 **Run #153 / ID `51932946073`** passed on preceding SHA `39c3dd6c06639c826efd0995397cb335b469df7a`. The final `9ae0754b` commit changes only a test field-name typo; production `TrackingService.java` Blob remains identical. Gate 1 artifact `17907015144` confirms production long-message Inbox commit/durable ACK, N1 Wi-Fi loss/recovery, and N2 three Wi-Fi disable/enable cycles. Settled N2 cycles advanced Network Generation/Path Revision through 3/5/7 while retaining exactly one Listener, one Lease and one tracked Network.

### Failure / correction history

Build Run #4660 initially failed one new test because the fixture spelled `lanChatPathPlanReady` as `lanChatListenerPathPlanReady`. The production code and Python contracts passed. The test-only field-name correction was committed as `9ae0754b`; final Build #4661 passes all 694 Android tests. No runtime guard or assertion was relaxed.

### Cost, benefit and sensing/energy review

- Three files: **+163/-15 lines**. Runtime `TrackingService.java`: **+31/-4**; remaining additions are three Java tests and three Python source contracts.
- Benefit: a complete non-empty PathPlan can now admit a missing Primary on Network/hotspot/user-refresh events even when the STA fingerprint itself did not change. This closes the absent-primary wake gap without a recurring mechanism.
- Trade-off: hotspot/tethering broadcast delivery is OEM/best-effort. If unavailable, the existing NetworkCallback and explicit user refresh remain event paths; no polling fallback is introduced.
- F07 compatibility: a pending failure backoff callback blocks event-triggered admission; its identity and deadline are not canceled by a repeated Network/hotspot event. The retry callback itself clears its identity before the existing handoff.
- Sensing/energy: event-only work on existing NetworkCallback, hotspot/tethering BroadcastReceiver and explicit user refresh. No timer, polling, scan, new executor/worker, scheduler, socket, Listener or MulticastLock. No new idle CPU/wakeup/network traffic. No idle-power measurement; no measured near-zero-energy claim.
- No production merge/PR, deployment, APK installation or real-device/OEM validation.

### Next

F48 is closed. The remaining smallest P0 delta is **F49 HTTP/report and LAN Listener decoupling**: remove the unrelated `triggerRescueListener()` call from the HTTP/report failure path while preserving report/config retry. Audit its exact callsite and tests; do not copy the P0 `TrackingService.java` wholesale. F49 is independent of F48 and must remain a separate batch.


## 16. F49 HTTP/report and LAN Listener decoupling — already satisfied (2026-12-26)

**Status: CLOSED as an existing Integration behavior; no runtime absorption required.** Final tested tree SHA: 2df36a3a973fa0131649585c31edc9ae13105136. TrackingService.java is unchanged from F48 closeout (Blob e712c5a1b1dcca14cdb7f3d92d151a3a8b3a55b5).

### Source audit

- Current Integration sendReport(withNearbyWifi, force, overrideUrl) contains no triggerRescueListener() call anywhere in the method.
- The failure path still increments report failure accounting and invokes fetchRemoteConfig() where applicable.
- The existing report schedule remains in finally via scheduleNextReport(); executor rejection retains its existing report retry.
- The P0 candidate has the same no-Listener-wake behavior. Its nearby comment describes the decoupling but does not represent a missing runtime delta.

### Regression contract and CI

- Added one Python source-contract test: HTTP/report failure cannot call triggerRescueListener(), while remote-config refresh and report scheduling remain.
- Test-only delta: one file, +11/-0 lines. No Android runtime or Java test file changed.
- Build Run #4662 / ID 51934535554 on final tree SHA: all jobs terminal; 9 success, 1 Build job skipped by detect-android-changes because no Android source changed.
- Python validation: 643 tests, passed.
- Dual-AVD direct UDP job 160570968607, artifact 17907310456: both guests passed; sender SENDER_ECHO_OK, receiver RECEIVED_AND_ECHOED.
- API30 process/SQLite isolation job 160570968728, artifact 17907450516: both applicable independent-process/SQLite tests passed; five cases were intentionally skipped by dedicated-workflow assumptions.
- Android unit tests were not rerun in #4662 because the Android build was correctly skipped. The exact same Android runtime Blob was tested in Build #4661: 694 tests / 0 failures / 0 errors / 0 skipped; E4 Gate 1 #153 also passed on that same runtime Blob.

### Evaluation and next gate

- No runtime code cost, no new dependency, class, worker, timer, polling, scan, socket, Listener or MulticastLock.
- The source contract prevents accidental reintroduction of cross-domain coupling. It is a source-level regression guard, not a new dynamic HTTP integration test; the absence of runtime delta makes a runtime patch unnecessary.
- No new idle activity or network traffic; no idle-power measurement.
- The P0 Primary Listener selective-absorption set F49/F50/F51/F46/F47/F07/F48 now has no remaining identified runtime delta in this slice.

**Next:** audit the independent F60 ZL03 Batch A Store race test-only candidate. Keep F61 PR #21 isolated: it requires G-M26 and separate explicit approval. #4029/Rescue2 remain separate/later tracks.
