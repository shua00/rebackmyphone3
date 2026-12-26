# INIT-04 Core startup readiness selective absorption audit

- Date: 2026-12-26
- Status: READ_ONLY_REVIEWED / ADAPTATION_REQUIRED
- Scope: Core startup readiness increment only; no runtime, test, workflow, schema, dependency, PR, or Production changes.
- Integration review baseline: 7b129f8ca311e28e46a8953ffdc0e227c866d0fe.
- Production authority baseline: 441f4edb8390b8ad83a3cf32fb1a35ec123c9e69.
- Candidate branch: test/lan-p2p-recovery-init04-integration-20261217, HEAD e2e72ea1e1b509f35fbc48379a6ec61fa4576908.
- Historical candidate CI: Build #4029 / Run 49858388723 tested code/test SHA 6bd346eb9cbd642e920212b5c62a048d19ce18f4, 10/10 Jobs success.

## 1. Current Integration baseline

F65 is already closed on Integration and supplies the separate persisted LAN ingress state:
UNKNOWN / UNAVAILABLE_NO_PATH / STARTING / READY / FAILED / DESTROYED.

The current Integration TrackingService still has its original one-shot startupThread created inline in onCreate(). It does not have startupReady, startupStage, startupOutcome, startupFailure, startupWorkerRunning, startup-state persistence keys, or the candidate's startup retry orchestration. This means the Core startup readiness increment remains a real delta; it is not already covered by F65.

## 2. Candidate Core increment

The candidate adds a second, explicitly separate Core capability:
- in-memory startupReady plus stage/outcome/failure and startupWorkerRunning;
- persisted startup_stage_v1, startup_outcome_v1, startup_failure_v1, startup_updated_at_v1, startup_instance_v1 and previous-instance archive fields;
- stage transitions and terminal outcomes, including READY / FAILED / INTERRUPTED / ABORTED / DESTROYED;
- exact Service-instance ownership checks for startup-state writers;
- a named startStartupInitializationWorker() around the existing one-shot startup sequence;
- selfHeal deferral while the worker is active, one coalesced pending health pass, and a full startup retry on a later selfHeal wake after a terminal incomplete outcome;
- foreground-promotion and default/Wi-Fi NetworkCallback prerequisites before Core READY;
- startup state/failure information in diagnostics.

The candidate does not require LAN Listener READY for Core READY, which is the correct semantic separation. A complete empty PathPlan can result in LAN UNAVAILABLE_NO_PATH without making Core initialization fail.

## 3. Ancestry and CI freshness

The candidate's historical Run #4029 is valid evidence for its tested SHA, not for the candidate branch as a whole today. The candidate branch is now 58 commits ahead of that tested SHA and the branch compare reports additional changes across 32 files, including build/workflow, diagnostics, Python, and TrackingService files.

Targeted source comparison shows that the relevant startup methods (archivePreviousStartupState, persistStartupStateLocked, startStartupInitializationWorker, retryFailedStartupInitialization, selfHeal, onCreate and onDestroy) are text-identical between the #4029 tested SHA and the current candidate HEAD. The named startup test methods are also text-identical. The complete TrackingService and TrackingServiceLifecycleTest blobs are not identical, however. Therefore #4029 is useful historical evidence for those unchanged method bodies, but it is not a current full-branch CI result and must not be represented as such.

## 4. Audit findings and required adaptation

### A. Foreground-service promotion ordering

Candidate onCreate() calls archivePreviousStartupState() and recordStartupStage("SERVICE_CREATED") before startForegroundNotification(). Both paths access device_finder_prefs on the main thread. apply() avoids a synchronous disk commit, but getSharedPreferences()/initial preference-file loading can still block. F65 deliberately moved its initial LAN preference write after foreground promotion for this same deadline reason.

Required adaptation: perform foreground promotion first; only then read/archive/publish startup preferences. Keep the main-thread write non-blocking.

### B. Startup retry is event-triggered but has no startup-specific attempt bound

retryFailedStartupInitialization() accepts FAILED / INTERRUPTED / ABORTED whenever no worker is running and the Service is not destroyed. selfHeal() calls it on a later existing wake. There is no startup-specific attempt counter, maximum, or backoff in this predicate or retry method. The KeepAliveJobService start-retry budget is a different mechanism and does not bound full startup-worker retries.

This is not a new periodic loop, but repeated existing wake events can each trigger another full startup attempt. The retry budget and exhaustion semantics must be decided before absorption; do not silently import an unbounded retry policy.

### C. Persistence is not directly verified by the candidate test named for it

injectedStartupStageFailureIsPersistedAndRetryable verifies in-memory stage/outcome fields and invokes retryFailedStartupInitialization(). It does not read back startup_stage_v1 / startup_outcome_v1 / startup_failure_v1 from SharedPreferences. No test assertion was found for the startup_* persistence keys.

Required test: verify actual persisted values after a stage failure, READY, interruption, and Service replacement/archive; include the instance owner and timestamp behavior.

### D. Cross-instance writer fence has an untested check-to-commit window

persistStartupStateLocked() checks the static activeStartupServiceInstanceId and then commits preferences. A replacement Service changes that static owner without using the same process-wide lock as the old writer's check-and-commit operation. The current stale-owner test changes the owner before invoking the old writer; it does not exercise an old writer that passed the owner check and is paused before commit while a replacement Service takes ownership and writes its state.

This is a potential stale-persistence race, not a reproduced failure. Before adoption, serialize owner handoff and preference writes under one process-wide lock and add a deterministic interleaving test.

### E. Core READY success and Core/LAN independence are not proven through the full worker

The candidate has useful predicate tests for foreground promotion, network observer registration, and LAN state mapping. However, coreAndLanListenerReadinessAreIndependentCapabilities exercises the LAN state resolver; it does not run the full startup worker and prove startupReady=true while LAN is UNAVAILABLE_NO_PATH. No full successful worker test was found. The injected stage-failure test covers a failure/retry path, not successful completion.

Required tests: run the real startup worker to successful Core READY with a complete empty LAN plan; separately prove a usable LAN path can remain STARTING while Core is READY; assert Core READY never precedes foreground and both required observers.

### F. Self-heal overlap behavior needs a production-entry regression

The candidate defers selfHeal resource repair while startupWorkerRunning and replays one coalesced pending pass after the worker settles. Existing tests exercise the decision helpers, but a deterministic production-entry test should prove multiple wake sources during startup do not duplicate registration, Listener admission, or location work and produce at most one follow-up health pass.

## 5. Resource and energy review

- The candidate still uses one one-shot startup worker; it does not add a second persistent worker, scheduler, timer, polling loop, or network scan.
- selfHeal deferral is tied to existing wake events and coalesces pending work; no new idle wake source is introduced.
- Startup state is committed synchronously from the background worker at stage transitions. This is startup-time disk I/O (multiple stage writes), not idle activity; the cost should be measured or bounded, and no write should occur on every packet or periodic timer.
- Repeated full startup retries can repeat location/network registration and other initialization work when existing wake events recur. This is why a finite retry policy is required.
- No Listener, Socket, WakeLock, or MulticastLock class/lifetime addition is necessary for the Core state itself. Existing resource owners must remain unchanged.
- No idle CPU, wakeup, disk-I/O, or power measurement was made. No measured near-zero-energy claim is made.

## 6. Recommendation and next gate

Do not absorb the candidate Core startup implementation as-is and do not copy the candidate TrackingService.java. The feature is potentially useful, but it combines persistent state, startup-worker refactoring, self-heal serialization, and retry policy; it is not a simple follow-on to F65.

If separately approved, implement a narrow adaptation on current Integration:
1. reuse the existing one-shot startupThread; no second worker/scheduler/timer;
2. keep Core READY semantically independent from F65 LAN Listener READY;
3. move all startup preference access after foreground promotion;
4. define a finite, event-driven startup retry budget before implementing retries;
5. serialize active-instance ownership changes with startup-state persistence;
6. add real worker success, persisted-state, stale-writer interleaving, retry-bound, and selfHeal coalescing tests;
7. complete full CI and dual-AVD acceptance on the exact resulting SHA.

No runtime or test code was changed by this audit. Production remains unchanged; no PR, merge, APK installation, deployment, service restart, or real-device/OEM test occurred.


## 7. F66 implementation after explicit authorization (2026-12-26)

- User authorization: approved the narrow F66 Core startup readiness adaptation; this does not authorize Production promotion.
- Implementation branch: `fix/f66-core-startup-readiness-20261226`.
- PR: #22, open and not merged: https://github.com/shua00/rebackmyphone3/pull/22.
- Current code/test head at this checkpoint: `b65e0823d06025a1ca866a0769cd9f75849dce3d`.
- Integration base: `50209af457d1a067091b8b0de60d6cded8f9d71e`; branch is 10 commits ahead, 0 behind.
- Exact diff against Integration: `TrackingService.java` +198/-3; new `TrackingServiceCoreStartupReadinessTest.java` +263; total +461/-3. No protocol, database schema, dependency, build, Python, or workflow changes.

### Implemented adaptation

1. Core `startupReady` is an instance-scoped capability and remains independent from F65 LAN Listener state.
2. Existing one-shot startup sequence is extracted into a reusable start method; no parallel startup worker is added.
3. Foreground promotion occurs before startup preference reads/writes and prior-instance archival.
4. Persisted stage/outcome/failure/updated-at/instance/attempt fields are written on transitions.
5. A single process-wide lock serializes active Service owner handoff with the owner check and preference commit.
6. Startup is bounded to two attempts per Service instance (initial attempt plus at most one recovery attempt). A retry can occur only on an already-existing self-heal wake; no retry timer or periodic loop is added.
7. Self-heal events arriving during startup are coalesced into at most one follow-up health pass.

### Added regression coverage

- Persisted failure stage/outcome/failure and attempt count; exercise the existing self-heal entry for the single permitted retry and assert no third attempt.
- Run the startup worker to Core READY while a test-injected LAN state is `UNAVAILABLE_NO_PATH`, proving Core READY does not depend on LAN Listener READY.
- Multiple self-heal entries during an in-flight startup retain the same worker and coalesce.
- Replacement Service archives an unfinished prior startup as INTERRUPTED.
- Deterministic process-lock owner handoff ensures a stale writer cannot publish after replacement ownership.

### Validation status at this checkpoint

- Source/test changes are committed on the isolated F66 branch and PR #22 is open.
- No Actions run has been observed for the exact branch head yet. The current Build APK workflow is configured for path-filtered pushes to a fixed branch allowlist and workflow_dispatch; the available GitHub connection exposes run reads but not workflow_dispatch. The E4 Gate 1 workflow is similarly integration-push/workflow_dispatch based. Therefore no CI or dual-AVD pass is claimed. Exact-head Build APK and E4 Gate 1 dispatch remain required before closeout.
- No Production runtime or documentation promotion, merge, deployment, APK installation, service restart, or real-device/OEM test has occurred.

### Updated resource/energy review

- No second worker, scheduler, timer, polling loop, scan, or new idle wake source was added.
- Retry uses existing self-heal wake events and is bounded to one recovery attempt per Service instance.
- Self-heal events during startup are coalesced; no duplicate resource repair runs in parallel with the startup worker.
- Startup persistence performs bounded transition writes (including background commits) during startup only; no per-packet or periodic state writes were introduced.
- No new Listener, Socket, WakeLock, or MulticastLock lifecycle was introduced by Core readiness state.
- The startup worker retains existing resource acquisition/release behavior; repeated initialization is limited to one retry after a failed/incomplete first attempt.
- No idle CPU, wakeup, disk-I/O, or power measurement has been performed. Near-zero-energy behavior is not claimed as measured.
