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
