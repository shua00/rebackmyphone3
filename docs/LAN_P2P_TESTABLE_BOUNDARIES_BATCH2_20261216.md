# LAN P2P testable boundaries — Batch 2 (2026-12-16)

## Scope and branch boundary

- Work branch: `test/lan-p2p-log3776-recovery-20261215`
- Tested code commit: `8d3a512f80bb924d1da67aef686568169f3bd98c`
- CI: Build APK Run #3959, `49753151273`, completed successfully (10/10 jobs).
- No production branch changes, no runtime behavior change intended in this batch, and no server2/rescue2 changes.
- PR #10 remains draft/open and unmerged. Its current base is `test/lan-multipath-unified-repair-20261213`; this batch did not change PR targeting or merge state.

## What was made testable

### 1. Selective-repeat fragment window arithmetic

Added `LanChatFragmentWindowPolicy` and routed `TrackingService.advanceLanChatFragmentWindow()` through it.

The extracted policy covers:
- first missing ACK bit;
- whether the missing bit is at an 8-fragment window boundary;
- clamped end of the next window;
- whether a fragment index is missing.

Tests cover an interior hole at index 6, boundary index 8, the final partial window at 517 fragments, and the all-ACKed bitmap.

This is a behavior-preserving extraction only. It does **not** solve retransmission of an interior hole: index 6 still does not advance the next window. The production retry planner's ability to resend that hole remains for the next implementation batch.

### 2. Receiver full-session read instrumentation

Added a `FragmentSessionLoader` seam to `LanChatFragmentReceiveCoordinator`.
- The production overload delegates directly to `store::loadIncomingFragments`.
- Tests can wrap that exact SQLite read without subclassing the final `LanChatStore`.
- No read scheduling or assembly behavior was changed.

The 517-fragment characterization test drives every fragment through the production coordinator and records:
- full-session reads: **517**
- cumulative rows returned: **133,903** (1 + 2 + ... + 517)
- Inbox commits: **1**
- final `chat.ack`: **1**

This quantitatively confirms the current repeated full-session read pattern. It is not a performance benchmark and does not yet include wall-clock/SQLite query timing. Receiver optimization remains outstanding.

### 3. Outbox eligible-selection boundary

Added `LanChatOutboxEligibilityPolicy.selectEligibleMessageIds()` and unit tests proving that deferred/offline rows do not consume the bounded batch slots ahead of an eligible message.

Important boundary: this policy is currently a pure selection seam and is **not yet wired into** `retryPendingLanChatMessages()`. Therefore it does not claim to fix the observed Outbox scan burst or prove production batch fairness. Runtime integration and end-to-end scheduling tests remain outstanding.

## CI evidence

Run #3959: https://github.com/shua00/rebackmyphone3/actions/runs/49753151273

- All 10 jobs completed successfully.
- Android `testDebugUnitTest`, `assembleDebug`, and slim `assembleRelease -PincludeDiagnostics=false` succeeded.
- Python suite: 737 tests, 2 skipped.
- Windows/Linux three-node simulator, Windows Socket Binding, Windows Server2 lifecycle, Windows/Ubuntu Rescue2 simulator, and Armbian minimal package all passed.
- Android artifact: `app-diagnostic-and-slim-apks`, artifact ID `16978337344`, 916,128 bytes.
- Armbian artifact: `server2-armbian-minimal-candidate`, artifact ID `16978110363`, 123,281 bytes.

Intermediate CI runs failed while this batch was being assembled: the Python source contract still asserted the old inline fragment-window expression and coordinator overload, and an initial query-counter test attempted to subclass final `LanChatStore`. The source contract was updated to follow the extracted policy/loader boundary, and the counter now wraps the loader. Run #3959 is the final full CI result on the tested code SHA.

## Remaining work (not accepted as complete)

1. Prove an authenticated ACK with an interior missing fragment causes that exact fragment to be retransmitted without resending ACKed fragments or consuming the wrong retry budget.
2. Optimize receiver assembly so partial arrivals do not repeatedly materialize the complete fragment session; retain duplicate/final-ACK recovery and Inbox-before-final-ACK ordering.
3. Integrate per-message/per-target eligibility into the real Outbox scheduler, including fairness beyond the first nine selected rows, while preserving fixed recipient snapshots and authenticated recovery semantics.
4. Re-run full CI, then verify on ZTE/Note8/Redmi 4X. CI success is not real-device acceptance.

## Acceptance statement

Batch 2 establishes testable boundaries and a quantified receiver read-amplification baseline. It does not claim that long-message delivery, missing-fragment recovery, receiver efficiency, or Outbox fairness has been fixed. Production Stage 0 remains not passed.


---

## Batch 3 — selective-repeat / receiver / Outbox runtime integration (2026-12-16)

### Scope and exact code SHA

- Work branch: `test/lan-p2p-log3776-recovery-20261215`
- Final tested code SHA: `85b7b302d63c92b4467e6ddf47d2c307917ab563`
- Code commits in this batch:
  - `756126a64e5af7bb8a80d9532f55e116830a902b` — scalar fragment-session completeness query.
  - `82a9b0f8ed4558634a50115b6bfb585e035634a2` — defer ordered fragment materialization until complete.
  - `9b5986128950957735c56718adbecfcfa2a811bc` — 517-fragment receiver read-count regression expectation.
  - `85b7b302d63c92b4467e6ddf47d2c307917ab563` — runtime Outbox eligibility before bounded batch selection.
- No production branch update, PR merge, installation, or deployment.

### 1. Sender selective-repeat audit

The current production send path already reads the per-target ACK bitmap, aligns the first missing index to its original 8-fragment flight window, and skips ACKed bits. The primary path and Path B fallback both use this selective bitmap behavior. When every fragment bit is ACKed but the whole-message ACK has not arrived, the sender emits a final-fragment completion probe.

No duplicate sender algorithm was introduced in this batch. The remaining sender acceptance gap is an explicit fault-injection/integration test that drives an authenticated interior-hole ACK through the real continuation and verifies the exact missing fragment is resent, ACKed fragments are not resent, and a Path A failure transfers only the still-missing window to Path B. Static source audit is not a substitute for that test.

### 2. Receiver read amplification removed

Added `LanChatStore.hasCompleteIncomingFragmentSession(...)`, a scalar count query over the durable session/fragment join. The receive coordinator now:
- persists the authenticated fragment;
- sends its fragment ACK under the existing ingress-current checks;
- uses the scalar count to return PARTIAL for incomplete sessions;
- loads the ordered fragment rows only when the durable count reaches the declared fragment count;
- retains whole-message assembly/digest validation and Inbox commit before final ACK;
- retains delivered-message completion-probe behavior.

The 517-fragment characterization now expects:
- full ordered session materializations: **1** (instead of 517);
- rows materialized for assembly: **517** (instead of 133,903 cumulative rows);
- Inbox commits: **1**;
- final ACK attempts: **1**.

This is a query-count regression assertion, not a wall-clock performance claim. Duplicate fragments after a failed Inbox commit still reach the completeness check and can retry assembly; already-delivered messages retain the separate completion-probe path.

### 3. Outbox target eligibility wired into runtime

Before the existing 3 batches × 3 messages cap, `retryPendingLanChatMessages()` now builds an eligible message set from each message's still-unACKed fixed targets:
- a target is eligible when it has a fresh authenticated Peer×Path route, or its peer-scoped discovery backoff is due;
- an empty target snapshot is eligible only while its first-discovery window is pending and the global discovery backoff is due;
- ACKed targets do not make a message eligible;
- peer-scoped recovery filtering still runs first and continues to restrict the batch to messages containing the recovered peer;
- the existing pending order is preserved, then the 9-message cap is applied to eligible rows only.

This prevents a live route for one recipient from repeatedly pulling unrelated offline-only messages into send preparation. It also prevents the first nine deferred rows from consuming all bounded batch slots ahead of a later eligible row. The existing route-binding/send gate, immutable recipient snapshot, per-peer retry budget, and reservation refund boundary remain in their existing dispatch/store layers.

### 4. Full CI evidence

Run #3963: https://github.com/shua00/rebackmyphone3/actions/runs/49755287285

- Final code SHA: `85b7b302d63c92b4467e6ddf47d2c307917ab563`
- Conclusion: **completed / success**, all 10 jobs successful.
- Android: `testDebugUnitTest`, `assembleDebug`, and slim `assembleRelease -PincludeDiagnostics=false` all completed successfully.
- Python: **737 tests passed, 2 skipped**.
- Windows/Linux three-node simulators, Windows Socket Binding, Windows Server2 lifecycle, Windows/Ubuntu Rescue2 reference tests, and Armbian minimal package all succeeded.
- Android artifact: `app-diagnostic-and-slim-apks`, ID `16978362599`, 917,477 bytes, SHA-256 `10a5ffe9f30bbb42c12cfd2db562503d65e55690292e6fc64cc4a656f955cd39`.
- Armbian artifact: `server2-armbian-minimal-candidate`, ID `16978731598`, 123,281 bytes, SHA-256 `f63c9f51111ceb40f6e103b4c003e044c92b6416e0a4da88c8b8310e38443e86`.

### Acceptance boundary

Batch 3 code and CI are complete. This is **not** real-device acceptance and does not prove the reported 517-fragment field message now completes end-to-end. Next acceptance step is to run the diagnostic APK on ZTE/Note8/Redmi 4X with a controlled long-message case, capture sender ACK bitmap progression and receiver completion/Inbox/final-ACK events, and inspect durable Outbox target state. Production Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`; PR #10 remains draft/open/unmerged and retains its existing test-branch base.


---

## Batch 4 — sender interior-hole selective continuation (2026-12-16)

### Scope and exact code SHA

- Work branch: `test/lan-p2p-log3776-recovery-20261215`
- Final code SHA: `c0b8599cb6db8a36908c566a133e73281ec88414`
- CI: Run #3970, ID `49758225817`, final attempt 2 completed successfully (10/10 jobs).
- This batch changes only Android fragment-window policy/service continuation, its unit/source-contract tests, and this evidence document. No server2/rescue2 runtime changes.
- No production branch update, PR merge, installation, or deployment.

### 1. Interior-hole selective retransmission

The earlier continuation only advanced when the first missing ACK bit was at an 8-fragment boundary. An interior gap (for example, fragment 6 missing while fragment 7 is already ACKed) therefore did not trigger a targeted continuation.

Added `LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap)` and aligned window helpers:

- `windowStart(firstMissing)` aligns the first missing fragment to its containing 8-fragment flight window.
- `windowEnd(firstMissing, fragmentCount)` clamps that window to the declared fragment count.
- When the first missing fragment is at a window boundary, the prior window is complete and all missing bits in the next window are returned for initial transmission.
- Within an active window, only missing bits before/through a later ACK are treated as proven interior holes and selected for retransmission.
- Trailing zero bits without a later ACK are not immediately resent: they may still be in flight.
- ACKed fragments are never selected by this helper.

`TrackingService.advanceLanChatFragmentWindow()` now dispatches those selected fragment indices through the existing `dispatchLanChatTargetPacket(...)` path, retaining its original ingress context and route-binding/currentness checks. It emits `CHAT_FRAGMENT_SELECTIVE_RETRY` with window bounds and sent count. This selective retry is not charged as a new retry-budget reservation (`retryBudgetCharged=false`); it does not bypass the existing send gate.

Unit coverage includes:
- one interior hole at index 6 while index 7 is ACKed: resend only index 6;
- multiple holes in the active window: resend only holes preceding a later ACK;
- trailing unACKed fragments without later ACK evidence: do not prematurely retransmit;
- completed 8-fragment window: prepare the next window;
- final partial window clamped at 517 fragments.

This is a targeted sender continuation improvement, not proof of end-to-end long-message delivery. The current unit tests cover policy selection and the Python source-contract test checks the production worker wiring; a dedicated real dispatch/fault-injection integration test is still outstanding.

### 2. Boundary-test correction

The first CI run on the implementation exposed a mistaken final-window test fixture. It represented 512 ACKed fragments followed by five zero bits, which is an active final window with possibly in-flight tail fragments—not a completed prior window ready for initial send. The fixture was corrected to represent 512 ACKed fragments followed by the five final fragments to be sent as the next window. Production policy was not weakened to satisfy the incorrect expectation.

### 3. Full CI evidence and retry history

Run #3969 (ID `49757172335`) failed its Android build/test job on the above final-window boundary expectation. The test was corrected in commit `c0b8599cb6db8a36908c566a133e73281ec88414`.

Run #3970: https://github.com/shua00/rebackmyphone3/actions/runs/49758225817

- Final workflow status: **completed / success**, attempt 2, all **10/10 jobs successful**.
- Android: `testDebugUnitTest`, `assembleDebug`, and slim `assembleRelease -PincludeDiagnostics=false` all succeeded.
- Python: **737 tests passed, 2 skipped** on the successful attempt.
- Windows/Linux three-node simulator, Windows Socket Binding, Windows Server2 lifecycle, Windows/Ubuntu Rescue2 reference tests, and Armbian minimal package all succeeded.
- Attempt 1 of Run #3970 had one Python isolated-listener integration test fail because the expected Peer×Path route did not become active within its bounded wait. The failed job was rerun; attempt 2 passed the complete 737-test suite. Record this as a transient integration-test timing failure, not as a code defect proven fixed by this batch.
- Android artifact: `app-diagnostic-and-slim-apks`, ID `16979729844`, 917,904 bytes, SHA-256 `b11e9bf172131b914eb5bf4d0ae24ff7abb1bef88a587e30e828ff8e2c399fa1`.
- Armbian artifact: `server2-armbian-minimal-candidate`, ID `16979612041`, 123,281 bytes, SHA-256 `fe3d4b09eafdde991ed4c90db0af8077660a9b2e458e7e0a61de5d99fc6f2ac1`.

### Acceptance boundary and remaining work

Batch 4 code and full CI are complete. This does **not** establish that a 517-fragment message now completes across ZTE/Note8/Redmi 4X, nor does it prove the sender dispatch chain under a real socket/route failure. Remaining acceptance work:

1. Add a production-call-chain fault-injection test that drives a real authenticated interior-hole ACK through the sender continuation and asserts only the proven missing fragments are resent, with ACKed fragments untouched.
2. Run a controlled 517-fragment field case and capture sender ACK bitmap progression beyond the first flight window, receiver full-session assembly/digest validation, Inbox commit, final ACK, and durable per-target Outbox state.
3. Confirm no regression in Path A → verified Path B recovery and route/listener generation checks.

Production Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`. PR #10 remains draft/open/unmerged with its existing test-branch base. CI success is not real-device acceptance.


---

## Batch 5 — guarded production selective-dispatch seam (2026-12-16)

### Scope and exact code SHA

- Work branch: `test/lan-p2p-log3776-recovery-20261215`
- Final tested code SHA: `aa27dda478e87dea3a20f225e3cbf0d42a74d659`
- CI: Build APK Run #3973, ID `49761058180`, completed successfully; all 10 jobs passed.
- This batch adds a small dispatcher seam and routes the existing TrackingService selective-retry continuation through it. No server2/rescue2 runtime changes.
- No production branch update, PR merge, installation, or deployment.

### 1. Selective dispatch through an independently testable callback boundary

Added `LanChatFragmentRetryDispatcher` with:
- `Currentness` callback to revalidate the captured ingress/listener context before each fragment dispatch;
- `FragmentSender` callback to send a selected fragment index;
- a result recording first missing index, current window bounds, attempts, successful sends, and whether dispatch stopped because the ingress became stale.

`TrackingService.advanceLanChatFragmentWindow()` now delegates selected indices to this dispatcher. Its production sender callback constructs the fragment datagram and calls the existing `dispatchLanChatTargetPacket(..., "CHAT_FRAGMENT_SELECTIVE_RETRY", index, false)` path. The currentness callback is `ingressContext::isCurrent`.

Consequences and preserved boundaries:
- only indices selected by `LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow()` reach the send callback;
- ingress/listener currentness is checked before each callback, and a stale context stops further sends;
- actual socket dispatch still passes through the existing route-binding and send gate;
- the selective retry remains `retryBudgetCharged=false`;
- checked dispatch exceptions propagate through the callback contract rather than being swallowed.

### 2. Dispatcher regression coverage

Added seven `LanChatFragmentRetryDispatcherTest` cases covering:
- one interior hole;
- multiple interior holes in the active window;
- trailing unACKed fragments without later-ACK evidence;
- the next window after a completed 8-fragment window;
- listener/ingress retirement stopping subsequent dispatch;
- a failed datagram being counted as a failed attempt without hiding later selected holes;
- malformed or fully ACKed bitmaps producing no callback.

The Python source-contract test also checks the TrackingService dispatcher wiring, the ingress-currentness callback, and that the callback reaches `dispatchLanChatTargetPacket` with the selective-retry event and uncharged retry-budget flag.

This is stronger than the Batch 4 pure-policy test boundary: the worker's callback-selection/currentness orchestration is now directly unit-tested. It is still not a live socket/route fault-injection test and does not prove end-to-end 517-fragment delivery.

### 3. Full CI evidence

Run #3973: https://github.com/shua00/rebackmyphone3/actions/runs/49761058180

- Tested code SHA: `aa27dda478e87dea3a20f225e3cbf0d42a74d659`
- Workflow conclusion: **completed / success**, all **10/10 jobs successful**.
- Android `Build APK` job completed successfully, including APK build, variant labeling, and artifact upload.
- Python suite: **737 tests passed, 2 skipped**.
- Linux/Windows three-node simulator, Windows Socket Binding, Windows Server2 lifecycle, Linux/Windows Rescue2 reference tests, and Armbian minimal package all passed.
- Android artifact: `app-diagnostic-and-slim-apks`, ID `16981875320`, 919,382 bytes; GitHub artifact archive digest SHA-256 `3911b469cd8393a00e14d94e31975e7ed0223bd18385f161fe3736aef0ef1f5f`.
- Armbian artifact: `server2-armbian-minimal-candidate`, ID `16980772026`, 123,281 bytes; SHA-256 `4cb6c36b90f6818b1b7741ce7ae75a2d5b3b1b5787d94016ca81cf47880263e2`.

During assembly, an earlier source-contract assertion used the wrong callback variable names; it was corrected. A later run exposed that the sender callback needed to declare the checked exception thrown by the production dispatch method; the callback interface and test signatures were corrected. The final successful Run #3973 is on the exact code SHA above. A previous retry also encountered transient Maven Central HTTP 429/dependency-cache failures; this is not the final run and is not counted as acceptance evidence.

### Acceptance boundary and next step

Batch 5 code and full CI are complete. This does **not** prove the original 517-fragment incident is fixed on real devices. Remaining acceptance work:

1. Run a controlled 517-fragment message on ZTE/Note8/Redmi 4X using the exact candidate APK, recording the installed APK SHA and build/commit identity.
2. Confirm sender ACK bitmap advances beyond the first flight window, and that only proven interior holes are retransmitted while ACKed fragments remain untouched.
3. Confirm receiver assembly, digest validation, durable Inbox commit, and final whole-message ACK.
4. Inspect durable Outbox per-target state and verify no duplicate user-visible message.
5. Exercise a real Path A send failure and verify the existing guarded recovery/Path B behavior remains intact.

Production Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`. PR #10 remains draft/open/unmerged with its existing test-branch base. CI success is not real-device acceptance.


---

## Batch 6 — Android discovery and fragment observability (2026-12-16)

### Scope and implementation boundary

- Work branch: `test/lan-p2p-log3776-recovery-20261215`
- This batch adds diagnostic evidence only. It does not tune discovery, route, ACK, retry, or WakeLock behavior.
- PC `server2.py` and `rescue2.py` are treated as the current work-branch versions; no Python service implementation was changed or re-audited in this batch.
- No production branch update, PR merge, installation, or deployment.

### 1. Peer challenge timing and power-state evidence

`TrackingService` now records a monotonic start timestamp for each pending peer challenge. Timeout logs include elapsed time and a power-state snapshot:

- screen interactive state;
- Android device-idle / Doze state (API 23+);
- battery-optimization exemption state (API 23+);
- CPU WakeLock, Wi-Fi Lock, and MulticastLock held states.

Accepted and rejected `peer.ack` events include elapsed time from challenge registration. A bounded, short-lived history of timed-out nonces (60 seconds, at most 256 entries) allows the first subsequently observed `peer.ack` for that nonce to be logged as `late_after_timeout`. This is diagnostic classification only; it does not reopen the expired challenge or admit a route.

The challenge window remains 2.5 seconds. The 120-second route/endpoint leases, 30-second refresh policy, retry budget and peer backoff values are unchanged. No persistent or additional WakeLock was introduced.

### 2. Discovery send-attempt versus delivery evidence

Primary message discovery and secondary-path discovery now log:
- datagrams attempted;
- guarded dispatch calls that returned;
- caught send failures;
- `deliveryConfirmed=false`.

A successful local dispatch call is explicitly not treated as proof that a peer received the broadcast or authenticated a response. Existing HELLO/ACK and route-admission gates remain unchanged.

### 3. Fragment-build cost attribution

All production call sites that construct authenticated long-message fragments now use a measured wrapper. Each successful or failed build records its reason, message ID, target ID, fragment count (on success), body character count, elapsed build time, and failure type (on failure).

Reasons distinguish:
- enqueue-time worst-case validation;
- wildcard broadcast prebuild;
- per-fixed-target prebuild;
- ACK-driven fragment-window continuation.

This batch does not cache fragment byte arrays or change construction frequency. The resulting logs will establish the actual build multiplicity and per-call cost before a reuse/cache design is selected.

### 4. Regression coverage and acceptance limits

Added `tests/test_android_lan_diagnostics_contract.py` to assert:
- challenge timeout and ACK latency instrumentation;
- API-gated Doze/battery state inspection and lock-held diagnostics;
- bounded late-ACK classification;
- distinction between local dispatch return and confirmed delivery;
- measured wrapper coverage of every production fragment-build call site;
- unchanged 2.5-second challenge, 30-second route refresh and 8-attempt retry defaults.

These are source-contract checks, not simulated Doze behavior, real broadcast delivery, or a 517-fragment performance benchmark. The next field run must capture the same challenge nonce across TX, ACK/rejection, timeout and late-ACK events, and correlate every fragment-build event by message/target/reason.

### Acceptance boundary

- No change to challenge timeout, route TTL, ACK timeout, fragment window size, retry backoff, retry budget, or WakeLock policy.
- No proof yet that Note8 passive receive latency or cross-band broadcast delivery is fixed.
- No proof yet that long-message end-to-end delivery completes for all fixed recipients.
- Production Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`.
- PR #10 remains open/unmerged with its existing test-branch base.


### 5. Full CI evidence and transient failure history

Final validation run #3977: https://github.com/shua00/rebackmyphone3/actions/runs/49781888124

- Tested source/test commit: `5f79319aa043f1f9d45bd2ba1479801ee7c2bf96`
- Final workflow conclusion: **completed / success**, all **10/10 jobs successful**.
- Android: `testDebugUnitTest`, `assembleDebug`, and slim `assembleRelease -PincludeDiagnostics=false` all succeeded.
- Python suite: **743 tests passed, 2 skipped**. The six new Android source-contract checks all passed.
- Windows/Linux three-node simulator, Windows Socket Binding, Windows Server2 lifecycle, Windows/Ubuntu Rescue2 reference checks, and Armbian minimal package all passed.
- Android artifact: `app-diagnostic-and-slim-apks`, ID `16992156968`, 923,462 bytes; GitHub artifact archive digest SHA-256 `19ff476a3883a98abbce04fb642c68ed9e9a21d29b2b877b1ae790e0a8489510`.
- Armbian artifact: `server2-armbian-minimal-candidate`, ID `16993380626`, 123,281 bytes; SHA-256 `48b99752d903c9a031d40cdaaa66f48cc3d46f2c591bec026167ce4055696f1f`.

Run #3975 (intermediate commit `844e5ad3b5a29b174aa58218b27b11b408480261`) had one Android lifecycle test failure:
`TrackingServiceLifecycleTest.pathRefreshListenerReadyAutomaticallyResumesProductionOutboxToRealAck` at line 3745. The production source compiled; the failure occurred in the existing end-to-end lifecycle test. The same Android unit/build workflow passed on the subsequent source commit in Run #3976 and again on final Run #3977. Treat #3975 as a transient test failure, not as accepted evidence; final acceptance is based on #3977.

The final tested commit is the pre-documentation source/test commit; this section records its completed CI evidence. No device installation or field test was performed by CI.


### 6. Follow-up correction and final CI evidence

Two diagnostic-edge corrections were made after Run #3977:
- Late-ACK classification now enforces the 60-second age bound at lookup time as well as pruning old entries. A stale map entry can no longer be mislabeled as a recent late ACK merely because no newer challenge has triggered pruning.
- Secondary-path send counters are now declared outside the send try-block, and the failure path emits the attempted/returned/failed counts with `deliveryConfirmed=false`, rather than losing the counts when the first failed send exits the loop.

Run #3978 validated the source correction commit `b8bcbed048a5cae564ee23aa151985c1deb8dce5`: completed/success, all **10/10 jobs passed**.

Final run #3979 validated source plus updated regression checks at `0b37653c4e9f2b10c36e34048754d229f513d72f`:
https://github.com/shua00/rebackmyphone3/actions/runs/49782900736

- Workflow: **completed / success**, all **10/10 jobs successful**.
- Python: **743 tests passed, 2 skipped**; the updated late-ACK age-bound and secondary-send-failure contract checks passed.
- Android: `testDebugUnitTest`, `assembleDebug`, and `assembleRelease -PincludeDiagnostics=false` all succeeded.
- Windows/Linux three-node simulator, Windows Socket Binding, Windows Server2 lifecycle, Windows/Ubuntu Rescue2 reference checks, and Armbian minimal package all passed.
- Android artifact: `app-diagnostic-and-slim-apks`, ID `16990823360`, 923,734 bytes; archive digest SHA-256 `0c76fb8aa10b1a374170cbddb26e368b050814c23f644db003e31081f01c55c3`.
- Armbian artifact: `server2-armbian-minimal-candidate`, ID `16992306565`, 123,281 bytes; SHA-256 `db8326f7f566e62d8538e8441a159bde5c0442f337215cf782f765d76b1b3b8e`.

The earlier single Android lifecycle-test failure in Run #3975 did not recur in Runs #3976, #3977, #3978 or final Run #3979. The final code/test state is CI-complete, but remains a candidate only: no APK was installed, no Note8 Doze/passive-receive field run was performed, and no 2.4/5GHz broadcast or full 517-fragment end-to-end acceptance is claimed.
