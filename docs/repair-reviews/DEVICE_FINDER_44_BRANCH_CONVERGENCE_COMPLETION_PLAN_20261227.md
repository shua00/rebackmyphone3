# 44-Branch Convergence Completion Plan

- Plan ID: `DF-44-CONVERGENCE-2026-12-27`
- Date: 2026-12-27 (GMT+8)
- Execution repository: `shua00/rebackmyphone3`
- Sole Integration line: `integration/device-finder-mainline`
- Production authority: `feature/lan-p2p-v2-only`
- Status: `PLANNED / READY_TO_RESUME`
- Authority: user requested this plan be persisted in project documentation. This authorizes documentation of the plan only; it does not authorize runtime/test/workflow/schema/build changes, PR merge/closure, Production promotion, branch deletion, deployment, APK installation, service restart, or device testing.
- Audit input: `DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md` (Pass A complete; Pass B feature-level currentization remains).
- Lineage input: `DEVICE_FINDER_BRANCH_CONVERGENCE_MAP_20261226.md` plus the cumulative audit ledger and completed batch closeouts.

## 1. Objective and completion meaning

Close the current 44-branch convergence programme by completing the remaining feature-level currentization, selective Integration work, and a final 44-branch disposition reconciliation.

**Branch Convergence Complete does not mean all 44 branches are merged or every candidate feature is absorbed.** It means:
1. all 44 branches have a final branch-level disposition;
2. every meaningful unique feature delta has a feature-level disposition;
3. required, approved Integration slices are selectively absorbed and their required CI reaches terminal success;
4. non-absorbed slices are explicitly classified as superseded, rejected, no-delta, deferred with exit criteria, or evidence-only;
5. no unexplained unique delta or silently unreviewed item remains;
6. audit ledger, convergence map, Integration workstream register, Production authority summary, and cold-start pointers agree with GitHub facts.

Production promotion is a separate user-authorized programme and is not part of this plan's exit criteria.

## 2. Baseline and mandatory recovery rules

The second-pass audit recorded a **pre-audit** baseline of Integration `9f4b45b9b0e3ba9aeecde84f0e4ff130a4516d0c`, Production `1327b49f9768554cbab9b6e9927e8c630acea86b`, and 44 branches total / 42 source branches. These SHAs are historical audit anchors, **not guaranteed current HEADs**.

At the start of every resumed batch:
1. refresh Production and Integration HEADs;
2. refresh only the relevant source branch/PR refs and compare/merge-base;
3. fetch the target files and record current Blob SHAs;
4. verify exact PR state/base/head and relevant Actions runs, tested SHAs, and every job conclusion;
5. compare live facts with this plan and the audit report; mark `NEEDS_RECONCILIATION` and stop if material facts conflict;
6. check whether the batch was already committed before repeating any write/action.

Use Git ancestry rather than branch names or dates. Fully inherited predecessors are not independent review/absorption tasks. Reuse the existing 173/173 PR #19 inventory and prior audit/closeout evidence; do not rebuild it.

No temporary or new remote branches. All approved Integration changes stay on the existing Integration line. Never cherry-pick or merge a whole source branch merely to close its branch-level status.

## 3. Stable batch sequence

The sequence below is the planned order. Each batch is a separate closeout unit. A batch may conclude with `ABSORB`, `PARTIAL`, `SUPERSEDED`, `REJECT`, `DEFER`, or `NO_DELTA`; code absorption is not mandatory if evidence supports another disposition.

### BC-01 — RS/CH security and package boundary

**Scope**
- F54: minimal Python package dependency identity closure; symlink-safe dependency reads, manifest verification of runtime dependencies, and identity-output path containment.
- F56: Header Tool backup-root path safety and transactional rollback for multi-file apply.
- F57: explicitly reject the current ADB batch downloader implementation unless a separately reviewed safe redesign is proposed; do not carry forward permissive token-host matching, credential-forwarding redirects, or unbounded download/archive expansion.
- F55: reconcile isolated-startup evidence and list what it does and does not prove.

**Steps**
1. Refresh the RS/CH final branch and its 45-commit increment beyond Source Identity predecessor; do not repeat inherited identity/header history.
2. Map each security finding to exact current Integration/source Blobs and exploit/negative tests.
3. Separate security repair design from package feature absorption; define symlink, redirect, host allowlist, archive limits, atomicity and rollback tests.
4. Do not implement until the specific batch scope is authorized. A security issue being documented does not itself grant runtime/tooling write permission.

**Exit**
- F54/F56 each have a tested remediation or an explicit reject/defer disposition with risk and unblock criteria.
- F57 current implementation is explicitly rejected/no-absorption.
- F55 evidence is accurately bounded.
- Any code/test change has exact-SHA CI with all required jobs terminal.

### BC-02 — PR #21 chat.fragment positive-path test

**Scope**
- Reconcile the schema-valid 899-byte `chat.fragment` positive path, fragment ACK, final `chat.ack`, and bad-HMAC rejection.
- Keep this test-only unless a separately justified runtime defect is demonstrated.

**Steps**
1. Refresh PR #21 state, base/head and source/current test Blobs.
2. Compare actual test bodies and assertions, not just file Blob identity or function names. The continuation and second-pass audit contain different snapshots of whether the relevant functions are byte-identical; resolve this against live content.
3. Keep F61 G-M26 invalid 899-byte `chat.message` no-response/no-Inbox proof distinct; it does not by itself prove valid `chat.fragment` assembly and ACK.
4. Decide whether a true assertion-level gap remains. If none, mark `NO_DELTA/SUPERSEDED`; if yes, prepare the smallest test-only adaptation and obtain any required explicit absorption approval.
5. Do not merge or close PR #21 as a side effect.

**Exit**
- Positive-path coverage is either present and proven in current Integration, selectively added with full CI, or explicitly rejected/deferred with reason.
- PR status is reported accurately and remains independently governed.

### BC-03 — P0 Primary Listener residual contract reconciliation

**Scope**
- P0 runtime slices F02, F07, F46/F47, F48–F51 are already recorded closed on Integration and must not be reopened without concrete regression evidence.
- Reconcile the P0 branch's 12 static contract assertions against current Integration implementation and tests.

**Steps**
1. Refresh P0 branch and current Integration Blobs.
2. Map all 12 assertions one by one to implementation and test evidence.
3. Classify each as equivalent implementation + equivalent test, implementation-only, test-only, no longer applicable, or genuine gap.
4. Add only genuinely missing, deterministic tests if explicitly authorized. Do not restore old TrackingService code or weaken current owner-aware MulticastLock/Path/Lease/Generation gates.

**Exit**
- 12/12 assertions have explicit dispositions and evidence pointers.
- No duplicate runtime absorption; any genuine residual has its own stable feature ID and test matrix.

### BC-04 — Fragment Build Observability

**Scope**
- Timing diagnostics only: map timing/thread CPU/sleep approximation/power-state observations onto the current fragment build admission and builder path.
- The candidate's 60-second partial CPU WakeLock is a separate runtime behavior and remains deferred.

**Steps**
1. Inspect only the 16 commits / 4 unique paths relative to Cross-Platform; do not re-review inherited Cross-Platform code.
2. Determine whether no-WakeLock instrumentation is still useful and where it belongs in the current implementation.
3. Estimate log volume, execution overhead, privacy/data sensitivity and diagnostic lifecycle.
4. Keep WakeLock deferred until API21/30/35 screen-off/Doze latency and incremental energy evidence justify it; do not infer energy benefit from timing logs.

**Exit**
- Timing is adapted, rejected, or deferred with exact mapping and cost; WakeLock remains a separate explicit disposition.
- No periodic timer, scan, polling, or persistent lock is introduced merely for observability.

### BC-05 — ZL03 PR #17 aggregate residual reconciliation

**Scope**
- Reuse the existing A-D feature decisions: A's runtime replaced and F60 test-only already absorbed; B superseded by current OutboxWakePlanner/Backoff; C's old per-message×peer packet cache rejected/superseded; D's bounded FileLogger behavior represented by current implementation.
- Review only PR #17's remaining aggregate test/documentation differences (45 changed paths in the recorded audit snapshot).

**Steps**
1. Refresh PR #17 state and compare/merge-base; it was recorded Open/Unmerged and not an Integration ancestor.
2. Map each residual path against existing A-D reviews, current Integration and closed batches.
3. Correct stale branch-level disposition without rewriting completed feature decisions.
4. Do not merge the aggregate PR or absorb duplicate A-D behavior.

**Exit**
- Every residual path has a feature-level disposition and pointer; PR #17 is not mislabeled merged or wholly absorbed.

### BC-06 — Cross-Platform U28 atomic Recovery Snapshot

**Priority:** highest dependency gate within Cross-Platform currentization.

**Scope**
- Coherent recovery read of Peer, Path, Lease, Route Version, pending target and related send eligibility.
- Immutable Recovery Snapshot and send-time validity/authorization check.

**Steps**
1. Reuse the existing 173/173 PR #19 inventory; currentize only relevant Blobs and call paths.
2. Trace current `list_due_outgoing_peers()`, `list_known_peer_snapshot()`, `mark_outgoing_attempt()` and the real dispatch/send path.
3. Design a transactionally coherent snapshot (or another provably equivalent consistency boundary); do not assume two independent DB reads are atomic.
4. Define immutable snapshot contents, owner/version semantics, invalidation and send-time revalidation.
5. Ensure stale snapshots fail closed and wait for state-change events rather than triggering polling.
6. Preserve ACK/Outbox semantics and the real Path-A dispatch failure → Path-B verified fallback path.
7. Present the minimum design, race matrix and test seams before runtime/schema changes. Any data-model or authorization semantic change requires explicit user approval.

**Exit**
- Tests force peer/endpoint/lease/path/route changes between snapshot acquisition, reservation and actual send.
- Stale authorization is rejected; valid current paths still send; real Path-A failure can use verified Path B.
- No whole-file replacement or unreviewed schema change.

### BC-07 — Cross-Platform endpoint provenance and Python recovery lifecycle

This batch has three ordered sub-batches; do not start 7B until 7A's dependency review is complete.

**BC-07A — U39 Endpoint Observation Provenance**
- Carry ingress observation time, Peer×Path sequence/evidence kind and trust/provenance into endpoint updates.
- Prevent late handler completion from overwriting a newer observation or demoting a newer trusted route.
- Define ordering, equal-time, replay, authentication and path-replacement tests.
- Keep IP distinct from peer identity.

**BC-07B — Python Recovery Worker lifecycle**
- Current Integration's `rescue2.py`, `chat.py`, and `server2.py` have periodic 1-second wait/sleep paths in the audit snapshot.
- Evaluate event wake + deadline wait + Stop Event + interruptible exception backoff; remove idle periodic wakeups only where correctness and bounded recovery are preserved.
- Keep per-service port/DB/log isolation and lifecycle ownership explicit.
- Do not copy whole candidate files. A remaining `time.sleep(1.0)` exception path must be made interruptible if the worker design is adopted.
- **ID collision warning:** do not reuse F62/F63 for this work. Integration's closed F62 and F63 identify different Peer×Path feature slices. Use the descriptive name “Python Recovery Worker lifecycle” until a unique feature ID is allocated in the authoritative ledger.

**BC-07 exit**
- U39 has deterministic out-of-order observation tests and explicit provenance rules.
- Worker waits are event/deadline/stop-driven, no unnecessary periodic wakeups remain on the adopted path, and stop is prompt.
- No new competing scheduler/worker or duplicate state owner.
- Include Windows/Linux process tests and relevant service restart/port/DB isolation evidence.

### BC-08 — Cross-Platform Stage-0 E2E and shutdown acceptance

**BC-08A — Three-service E2E**
- Extend the existing harness rather than rebuilding it.
- Cover independent chat/rescue2/server2 processes, startup order, proxy mode, production-like shared DB topology, Rescue2 active sending, fixed recipients, offline recovery, sender/receiver restart combinations, and 378/517-fragment long messages.
- Add known-bad/fault-injection cases that must fail; avoid tests that merely prove harness startup.

**BC-08B — Three-service graceful shutdown**
- Cover all three processes, UDP/HTTP/health port release, active HTTP drain, executor stop, DB close, worker stop/no delayed restart, and dynamic port assignment.
- POSIX and Windows behavior must be explicit; server2-only shutdown evidence is insufficient.

**Exit**
- Required scenarios pass on exact tested SHA; known-bad cases fail as expected.
- All required CI jobs reach terminal success; no skipped required job is silently counted as success.
- Harness evidence is clearly distinguished from physical LAN/OEM/device evidence.

### BC-09 — 44-branch final disposition and convergence closeout

**Steps**
1. Refresh the live branch inventory and reconcile the 44-branch audit snapshot against current refs; if branch count changed, explain additions/deletions without assuming cleanup.
2. For every branch, assign one branch-level class: `ABSORBED_FEATURES_COMPLETE`, `SELECTIVE_FEATURES_REMAIN`, `LINEAGE_PREDECESSOR`, `SUPERSEDED_NO_DELTA`, `AUDIT_ASSET_ONLY`, `DEFERRED`, or `UNREVIEWED`.
3. For every meaningful feature delta, assign `ABSORB`, `PARTIAL`, `SUPERSEDED`, `REJECT`, `DEFER`, `NO_DELTA`, or `UNREVIEWED`.
4. Include source commits, merge-base, current Integration Blob(s), dependencies, exact tests, tested SHA, CI/AVD evidence, and the prior closeout pointer.
5. Ensure inherited predecessors are not redundantly audited; their unique historical contribution is accounted for through the final descendant or a separate divergent delta.
6. Resolve all `UNREVIEWED` items or explicitly document why the scope cannot be closed; do not declare completion while unexplained unique deltas remain.
7. Update the cumulative audit ledger, convergence map, Integration WORKSTREAM_REGISTER, Production WORKSTREAM_REGISTER/GOVERNANCE_MASTER summary and a final handoff. Update the cold-start pointer only, not duplicate technical detail.
8. Run a documentation-only independent cold-start rehearsal: a reader with no chat history must find the plan, recover the current batch, know what is closed/open/deferred, and identify the single next action.

**Final exit**
- 44/44 branch-level dispositions (or a newly refreshed inventory count with explained delta).
- 100% of identified meaningful unique feature deltas have explicit final disposition.
- Every absorbed Integration batch has exact tested SHA and all required CI jobs terminal.
- No whole-branch merge, unauthorized Production promotion, or unresolved documentation/GitHub contradiction.
- Final status is `BRANCH_CONVERGENCE_COMPLETE`; Production promotion and Stage-0 Exit remain separate.

## 4. Global batch gates (apply to every BC batch)

Before work:
- unique Batch ID, exact scope and exclusions;
- current Integration/Production HEAD and relevant source refs/Blobs;
- dependency and cross-workstream impact;
- explicit authorization status;
- architecture invariants: immediate reliable communication, project awareness, event-driven operation and near-zero idle-energy design.

During work:
- one cohesive batch at a time;
- no new branch, no branch sprawl, no whole-branch cherry-pick;
- tests exercise production call paths where applicable, not only helper methods;
- keep exact tested SHA distinct from later docs-only HEAD;
- all CI jobs followed to terminal state.

At closeout, record:
- benefit and code/test/documentation cost;
- compatibility: Android API21/30/35, Wi-Fi, mobile-only, VPN, hotspot/AP, STA+AP, roaming and path changes where relevant;
- idle CPU, wakeups, network traffic, polling/timers/scans, Listener/Socket/MulticastLock/WakeLock lifetime;
- evidence versus assumptions and any missing device/energy measurement;
- tests, CI Run, exact tested SHA, every job conclusion, artifacts and hashes;
- disposition, residual risks, next single task and authorization boundary.

**Energy claim rule:** do not claim measured near-zero energy without device measurements or defensible proxies. State design intent and unverified assumptions separately.

## 5. Cross-branch authority and safety boundaries

- Production authority remains `feature/lan-p2p-v2-only`; Integration is the only day-to-day absorption line.
- This plan is an Integration convergence plan, not Production runtime authorization.
- Integration CI/AVD success is not Production merge/promotion/deploy/install/device acceptance.
- PR #17/#19/#21 remain independently governed; this plan does not authorize merge or closure.
- No branch deletion, temporary branch creation, deployment, APK installation, service restart or real-device operation.
- Existing closed F batches remain closed unless concrete new regression evidence appears.
- If a high-risk design requires a schema/data-model/authorization change, stop at design and request explicit approval before implementation.

## 6. Interruption and cold-start resume protocol

**Canonical resume order**
1. Production `docs/GOVERNANCE_MASTER.md` — global priority and authorization.
2. Production `docs/WORKSTREAM_REGISTER.md` — cross-branch programme status and this plan pointer.
3. This plan: `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md`.
4. Integration `docs/WORKSTREAM_REGISTER.md` — current technical batch, exact evidence and closeout.
5. Integration `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md` and convergence map / cumulative ledger.
6. Refresh live GitHub refs, Blobs, PRs and CI; never resume from remembered SHAs alone.

**On every interruption or session end**
- write the current BC batch state as `NOT_STARTED`, `IN_PROGRESS`, `BLOCKED`, `DEFERRED`, or `CLOSED_WITH_EVIDENCE`;
- record last completed step, current source/Integration Blob, commit, tested SHA, Run and all job conclusions;
- record unknowns, blockers, dependency, next single action and explicit prohibitions;
- if a write may have succeeded before interruption, inspect GitHub commit and file content before retrying;
- do not claim background progress while the conversation is inactive.

**Next action on first resume:** refresh live Production/Integration HEAD and the BC-01 RS/CH source/current Blobs; inspect the exact F54/F56/F57/F55 residuals and prepare the smallest safe remediation/disposition matrix. Do not begin implementation until its scope is explicitly authorized.

## 7. Change control

This plan is a controlled execution roadmap. Reordering is allowed only when a verified dependency, security blocker, new user instruction or concrete regression justifies it. Record the reason and affected batches in the Integration register and Production authority summary. Suggestions in this plan are not accepted architecture decisions; design choices remain subject to review and, where required, explicit user approval.
