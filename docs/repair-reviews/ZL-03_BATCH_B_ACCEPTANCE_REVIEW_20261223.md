# ZL-03 Batch B Acceptance Review — Per-target Outbox Wake Scheduling

**Date:** 2026-12-23  
**Status:** Candidate verified by full CI; production runtime merge not authorized.

## 1. Baseline and candidate

- Production authority branch: feature/lan-p2p-v2-only; production runtime was not modified.
- Batch A candidate baseline: bd45f12aa40428142f24af1d430aad684cda1dbb.
- Candidate branch: test/zl03-batch-b-20261223.
- Final candidate HEAD: bacdec84dbf61071a044c6dcdbada4ec2dd6d220.
- Final CI: [Run #4284 / 51275824332](https://github.com/shua00/rebackmyphone3/actions/runs/51275824332), **8/8 jobs success**.
- Artifact: app-diagnostic-and-slim-apks, ID 17638971267, 838,129 bytes. It was not installed.

## 2. Problem confirmed

The prior scheduler collapsed per-target retry state into a message-level minimumAttempts and a shared wake. An unrouteable target could force a five-second global Outbox wake. The previous boolean-only wake ownership did not retain a replaceable deadline/future, so an immediate route/recovery event could leave a stale later timer in place.

The problem was not solved by merely increasing the five-second constant: that would reduce wake frequency but could still delay a healthy target behind a stale timer, and fully removing fallback probing could strand a target after a lost initial peer.ack.

## 3. Candidate implementation

1. LanChatOutboxWakePlanner.earliestTargetRetryAtMs() calculates each eligible target's lastAttemptAt + retryDelay; ACKed, unattempted, exhausted, no-fresh-route and invalid-timestamp targets do not create this retry deadline.
2. Network/Peer/Path recovery remains the primary no-route wake. A per-peer 60-second low-frequency fallback remains to recover a lost first peer.ack; it is not the primary discovery mechanism.
3. One Outbox timer owns a ScheduledFuture, absolute deadline and generation. Earlier deadlines replace later ones; immediate retry events cancel the old timer; generation prevents a stale callback from clearing a newer timer; service teardown cancels the future.
4. Route lookups are coalesced per peer within one plan. loadPending() uses the complete bounded policy capacity (200 rather than truncating at 50). Legacy no-target rows retain the prior compatibility fallback.
5. The existing lanChatScheduler is reused. No new thread, database schema, wire field or third-party dependency was added.

## 4. Tests and final CI

- LanChatOutboxWakePlannerTest: earliest per-target deadline; ACKed/unattempted/exhausted exclusions; no-route fallback; recovered-route suppression; a virtual 60-second window with one fallback and the next deadline at 120 seconds.
- tests/test_lan_p2p_core.py: source contracts for complete bounded pending rows, per-peer route lookup coalescing, timer ownership, deadline replacement/cancellation and generation.
- Existing Path A→Path B service test retained its assertions; its loopback receive timeout was increased from 2.5 seconds to 8 seconds to remove an overly short CI wait window.
- Final Run #4284: Python 615 tests, 1 skipped; Windows Socket Binding 14 tests, 1 skipped; three-node simulator 57 tests each on Windows and Ubuntu; Rescue2 diagnostic reference model 15 tests each on Windows and Ubuntu; Android testDebugUnitTest, assembleDebug, and assembleRelease -PincludeDiagnostics=false all succeeded.
- Intermediate failures were not hidden: stale source-contract expectations, a virtual-time fixture using timestamp zero, a 2.5-second loopback receive timeout, and one missing planner method were corrected; final full CI is #4284.

## 5. Cost

Relative to Batch A candidate baseline: **7 files, +292 / -48**.

| Area | Files | Added | Deleted |
|---|---:|---:|---:|
| Production Java | 4 | 184 | 33 |
| Tests | 3 | 108 | 15 |
| Total | 7 | 292 | 48 |

Largest change: TrackingService.java +119/-32. New planner: 62 lines. No database schema, protocol wire fields, dependency, or new worker thread.

## 6. Evidence boundary

| Claim | Result |
|---|---|
| Per-target deadline policy | E2 deterministic planner tests: PASS |
| 60-second fallback policy in virtual time | E2: PASS; one fallback in first 60s, next at 120s |
| Source contracts / bounded pending capacity / timer ownership | PASS |
| Full CI | 8/8 jobs: PASS |
| Actual Android Service wall-clock timer with controllable scheduler | NOT TESTED |
| Runtime wake count / database rows scanned / CPU time | NOT MEASURED |
| Battery / energy | NOT MEASURED |
| Independent process / physical device (E4/E5) | NOT TESTED |
| Production merge / deployment / APK install | NOT DONE |

The 60-second interval is a policy setting, not measured energy savings. The virtual-time test invokes the pure planner, not the Android Service's actual scheduler. The low-frequency fallback still wakes the shared Outbox batch; it is not claimed to be fully peer-scoped I/O.

## 7. Decision and next work

**Batch B is candidate-verified and accepted within the evidence boundary above.** It is not production-merged or device-validated. Do not close ZL-03.

Next:
- Batch C: ACK-window fragment rebuild and safe bounded reuse.
- Batch D: FileLogger I/O batching/cleanup cadence, preserving log order, flush, rotation and retention semantics.
