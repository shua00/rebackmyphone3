# Device Finder Integration Continuation — 2026-12-26

## Latest verified baseline
- Documentation-only Integration commits after the tested runtime HEAD include f467b5ec529aec96a9d95cf1926a175aefa152af and 1d0d4e14c9208391c88aaa2dee4a9b428d3a50cb; neither changes runtime/test/workflow. Re-read the branch ref on every resume rather than treating a handoff SHA as perpetually current.
- E4 Gate 1 tested Integration HEAD: 9c36de33b75b7caafd31d68b324ea22406a79f4c.
- Runtime implementation baseline for F50: 43938e777c6c56c414f623357f9ff163e307243c.
- F51 currentization source review was based on Integration HEAD 0e6ef033aebc4ecd0221542e947ae516830336de; the current TrackingService Blob remains fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104.
- Build Run 51901351299: success, 10/10 Jobs.
- E4 Gate 1 Run 51905571090: success; Job 160478760357 all steps success.
- Artifact 17895267391, 236845 bytes, SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f.
- F50 = CI_VERIFIED / AVD_VERIFIED; not DEVICE_VERIFIED and not production-synced.

## F50 evidence summary
Receiver ROLE_READY held=true exactOwner=true. Sender held=false is expected for the non-listener sender role. Natural discovery, two 2700-character messages, receiver restart recovery of 8 unfinished fragments, Inbox persistence, ACK after lease revoke, N1 Wi-Fi loss/recovery and N2 callback burst passed. The route-readiness gate remained strict; only bounded environment Wi-Fi re-registration was used.

## Next short-term work
1. F51 failure accounting currentization and race matrix.
2. F46 Thread.start failure recovery, F47 generation handoff, F07 single replaceable retry scheduler dependency audit.
3. Selective branch feature convergence based on current Integration deltas and genealogy; no whole-branch merges.
4. F48 only after complete PathPlan/Primary Admission.
5. Keep F60/F61 as separate test-only candidates; F61 requires G-M26 and separate PR #21 approval.

## Long-term work
- Complete 44-branch unique-delta audit/currentization.
- Cross-Platform/Stage-0: U28/U39 endpoint authority, Python recovery lifecycle, proxy/shared DB, long fragments, Rescue2 reverse send, three-service graceful shutdown.
- Strengthen dual AVD as daily integration acceptance; reserve real devices for OEM, hardware, complex wireless, Doze/screen-off and release-critical risks.
- Keep WS-ARCH PAUSED and Stage-0 NOT EXIT until explicit gates pass.

## User priority correction
#4029 and Rescue2 authentication/ValueError remain independent issue tracks but are not the current first priority. The main focus is orderly functional convergence and selective absorption of audited branches.

## Safety and governance
No whole-branch merge, no TrackingService whole-file replacement, no duplicate timers/workers or high-frequency polling. No auth weakening or fragment-size change. No runtime/test/workflow implementation, PR merge, production sync, APK install, deployment or device action without the corresponding explicit authorization.


## F51/F46/F47/F07 currentization completed — next gate is dynamic race-test design

Current Integration source Blob fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104 and P0 candidate Blob 42b94d5f778d8e567b11dfa28399823b935f502e were compared from merge-base 74cce04635644a6e783254684bf1a93cfd835304. P0 is 146 commits ahead and 1382 behind; the compare reports 17 changed paths. No branch merge is proposed.

F51: Integration reads stopRequested after revoke; P0 captures before cleanup. F07: P0 adds a replaceable identity-checked retry Runnable. F46/F47: P0 adds Thread.start failure recovery and pre-start generation handoff. P0's 12 Python static tests check source contracts, but no deterministic Java runtime tests for these races were found; Java backoff tests cover arithmetic only.

Important compatibility constraint: retain Integration F50 exact-owner MulticastLock release; do not copy P0's old releaseLanMulticastLock() implementation.

Next: specify and add deterministic tests for failure accounting, stop/snapshot race, stale Listener finalizer vs replacement, dequeued stale retry callback, Thread.start failure, and pre-start generation change. Then present the smallest adaptation slice for explicit authorization.


## Current execution checkpoint — 2026-12-26

The earlier read-only checkpoint has advanced under explicit user authorization for test seams and tests only. Integration commit `d51e3c593473bb905b3ef4ccca82202ae269bbff` adds two package-private exact-delegation seams in `TrackingService` and four seam tests. It does not implement the P0 runtime behaviors. F51/F46/F47/F07 remain open. Build APK Run `51907829193` and E4 Gate 1 Run `51907829261` are in progress; all required jobs must reach terminal state before this batch is closed. The current coverage limitations and acceptance boundary are recorded in `DEVICE_FINDER_F51_F46_F47_F07_CURRENTIZATION_20261226.md`.


## 8. Source-contract correction and CI retry — 2026-12-26

- First Build APK Run `51907829193` reached `validate-python` and failed one of 633 tests: `test_primary_listener_rechecks_destroy_state_before_thread_start_and_socket_bind` still searched for the literal `listenerThread.start()`, which moved behind the new exact-delegation seam. The failure was a stale source-text expectation, not an Android runtime or network failure. The Build job was skipped because its validation dependency failed.
- Corrective commit: `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`, changing only `tests/test_lan_secondary_listener_contract.py`. The contract now checks that `startLanChatListenerThread(listenerThread)` remains after the `startAllowed` gate and separately asserts that the seam's default implementation still contains `listenerThread.start();`. No check was removed or relaxed.
- Retry Build APK Run: `51908033563`, head SHA `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`, in progress at this checkpoint. Its Android unit-test/build job has not yet reached terminal state.
- E4 Gate 1 Run `51907829261`, tested app/source SHA `d51e3c593473bb905b3ef4ccca82202ae269bbff`, remains in progress. It tests the same Android app code as the retry SHA; the retry commit only changes a Python source-contract test.
- Continue following all jobs in the retry Build and E4 Gate 1 runs to terminal state. Do not call the batch complete until the full Build passes, `testDebugUnitTest` reports the new Java seam test class, and the applicable E4 run is terminal.

## Current execution checkpoint — 2026-12-26 (CI terminal)

The listener test-seam scaffold and the corrected Python source-contract assertion are now CI-verified. Build Run `51908033563` passed 10/10 jobs on `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`. The archived Android unit-test report was downloaded and parsed: 101 suites, 663 tests, 0 failures, 0 errors, 0 skipped; the new seam test class is present with 4/4 passing. E4 Gate 1 Run `51907829261` passed on app source `d51e3c593473bb905b3ef4ccca82202ae269bbff`, including distinct API 30 AVDs, production receiver ROLE_READY, sender delivery/durable ACK, N1 Wi-Fi loss/recovery and N2 callback burst. Build-run dual-AVD UDP/long-message smoke and E4 process/SQLite isolation jobs also passed. Artifacts and phase durations are recorded in the currentization document.

This closes the narrow **seam scaffold** CI/AVD gate only. F51/F46/F47/F07 remain open: the four new tests exercise delegation/injection points, not the actual lifecycle race contracts. Next: design a behavior-level deterministic harness or seek explicit authorization for a minimal runtime adaptation; do not infer those defects are fixed from this pass.
