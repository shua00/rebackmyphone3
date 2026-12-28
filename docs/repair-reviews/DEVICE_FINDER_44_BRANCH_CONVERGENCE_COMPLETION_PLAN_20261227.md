# 44-Branch Convergence Completion Plan

- Plan ID: `DF-44-CONVERGENCE-2026-12-27`
- Date: 2026-12-27 (GMT+8)
- Execution repository: `shua00/rebackmyphone3`
- Sole Integration line: `integration/device-finder-mainline`
- Production authority: `feature/lan-p2p-v2-only`
- Status: `IN_PROGRESS / PASS_B_CURRENTIZATION`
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
- **Status: COMPLETE on Integration only.** Tested code SHA `d4dbaa02ea4887763650e30dbc04146fb5c01305`; Actions Run #4855 / ID `52220156640`, 18/18 Jobs terminal SUCCESS.
- Three services retain one process-level Worker each. Shared `next_outgoing_retry_at_ms()` derives the next deadline from durable Outbox/target state and the currently active, verified, unexpired Peer×Path route. `Event.wait(timeout)` replaces idle 1-second polling; no due work/Listener means indefinite wait.
- Wake sources are durable Outbox creation, authenticated route activation, Fragment ACK, accepted message ACK and Listener bind/rebind. Existing Route token/Path/Lease/Outbox/bitmap final send authorization remains unchanged.
- Each service exposes `stop_v2_recovery_retry_worker(timeout=2.0)` using Stop Event + Wake Event + Join. This is a Worker stop seam, not complete process graceful shutdown; HTTP drain, DB close and all port release remain BC-08B.
- Existing retry backoff is preserved. Storage/schema errors use interruptible 4-second retry wait; Supervisor exceptions use interruptible 1-second backoff; overdue-but-not-dispatchable work uses a bounded 1-second retry. These are failure/backlog-only, not idle periodic polling.
- Windows + Ubuntu matrix passed real idle Worker Stop/Join, chat/Rescue2 process restart recovery, three-service Listener/ACK/port isolation, and Listener restart/durable fragment recovery. Python full suite: 704 tests / 1 skipped / 0 failures.
- **ID collision warning:** do not reuse F62/F63; this slice keeps the descriptive name “Python Recovery Worker lifecycle”.

**BC-07 exit**
- U39 observation ordering/provenance and Python Recovery Worker lifecycle are both COMPLETE on Integration.
- No competing scheduler/worker or duplicate state owner; no idle periodic polling on the adopted path.
- Windows/Linux process, restart, Listener, ACK, port and DB-isolation evidence passed on the exact tested code SHA.
- Full Actions Run #4855 completed 18/18 SUCCESS, including Android E4 process/SQLite isolation, dual-AVD direct UDP smoke and APK build.
- No measured battery/idle-energy claim; OEM/field/ART evidence remains separate.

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


## 8. Post-absorption audit and field-issue second-pass closure (BC-10)

**Purpose and placement**

After BC-01 through BC-09 have completed their Integration absorption/disposition work, perform a separate issue-by-issue second pass over the existing third-party audit findings and real-device/field feedback against the resulting current Integration baseline.

This is a required downstream quality-closure phase before claiming the broader Device Finder audit/field remediation programme is closed or using those claims as Production-promotion evidence. It is **not** an extra branch-absorption batch and does not redefine the narrower `BRANCH_CONVERGENCE_COMPLETE` milestone in BC-09. Branch convergence may be reported complete while BC-10 remains open, but the project must then say `BRANCH_CONVERGENCE_COMPLETE / AUDIT_FIELD_RECHECK_OPEN`, never imply all audit/field issues are fixed.

**Do not restart or blindly reopen old work.** This phase is a fresh current-baseline verification of previously recorded findings, not a repetition of the original audits. Completed findings stay closed unless the new baseline reveals a regression or new evidence. A candidate branch, historical CI pass, static source observation, or successful simulator run is not sufficient proof that a field issue is fixed.

**Concurrent issue closure during BC-01–BC-09 (mandatory; do not wait for BC-10):** At the start and closeout of every convergence batch, cross-map the batch's changed/absorbed/superseded feature slices to relevant third-party IDs (U-01–U-38, AUDIT-001–004) and field IDs (PHONE-ISSUE-0001/#4029, LT-01–LT-24 and linked device findings). If the exact current Integration implementation, regression tests, exact-SHA CI and required evidence tier already prove an issue resolved, record its issue-level disposition and close it in that batch's closeout; preserve the original source ID and evidence chain. Do not defer a verified fix merely to BC-10. If a finding needs OEM/physical-device evidence, close only the code/CI portion and keep device verification open until separately authorized device evidence exists. A batch must not claim an entire issue fixed when only one layer is verified. BC-10 remains mandatory after BC-09 as the comprehensive residual sweep for every audit/field item not already closed with evidence, plus independent confirmation that no IDs were lost during convergence.

### BC-10A — Third-party audit findings

**Sources to reconcile**
- Existing third-party audit package and its `U-01`–`U-38` findings/workflows/tests (the audit-only source branch/package is evidence; its `.audit` material explicitly prohibits copying it wholesale into Production).
- Existing audit result IDs `AUDIT-001`–`AUDIT-004`, including prior classifications such as source-refuted, conditional compatibility concern, unconfirmed, or growth/observation item.
- `WS-AUDIT` owns third-party audit finding review, source-material integrity/completion and current Production/Integration mapping.
- Keep `WS-SOURCE-AUDIT` (internal source/module coverage) and `WS-THIRD-PARTY` (auditor/vendor qualification and audit-process governance) separate; neither substitutes for issue remediation.

**Steps**
1. Recover the original audit package, report, evidence, hashes and exact baseline commit. Respect the existing PAUSE-007 material-integrity/reconstruction gate; do not mark the source package complete from a reconstructed or incomplete copy without provenance verification.
2. Inventory every U-01–U-38 item and AUDIT-001–004 result. Link duplicates to one canonical issue while preserving all source IDs; do not assume every U item is a confirmed defect or remains open.
3. For each finding, compare its original evidence and claimed failure condition with the post-BC Integration code and tests at exact Blob/commit SHAs.
4. Re-evaluate severity, applicability, reproducibility, root-cause confidence, whether prior fixes were absorbed, whether later code superseded the affected path, and whether a regression exists.
5. Assign one explicit outcome: `FIXED_AND_VERIFIED`, `ALREADY_CLOSED_RECONFIRMED`, `SOURCE_REFUTED`, `CONDITIONAL_NOT_REPRODUCED`, `SUPERSEDED_NOT_APPLICABLE`, `OPEN_CONFIRMED`, `OPEN_UNCONFIRMED`, `DEFERRED_WITH_GATE`, or `DUPLICATE_LINKED`.
6. For confirmed defects, create a minimal remediation slice with regression tests and dependency/compatibility analysis. Do not import the third-party package wholesale or treat its test harness/workflow as product code.
7. Re-run relevant current-baseline tests and CI after each approved fix. Security, protocol, endpoint authority, fragment/ACK and resource-lifecycle findings require tests at the real production seam where applicable.

**Known examples that must be re-evaluated, not prejudged**
- U-24 Listener READY owner/lease revocation semantics.
- U-10 fragment-window boundary and redundant fragment behavior after ACK.
- AUDIT-001 source-refutation evidence.
- AUDIT-002 conditional Python UDP port compatibility.
- AUDIT-003 unconfirmed finding.
- AUDIT-004 unbounded/growing-record observation, including the previously noted `LanPeerDiscoveryBackoff` map capacity question.

### BC-10B — Real-device and field-feedback issues

**Sources to reconcile**
- `WS-FIELD` and the `PHONE-ISSUE-0001` / #4029 field issue record.
- `ZTE_LOG_AUDIT_ISSUE_REGISTER_20261222.md` (LT-01–LT-24).
- `ZTE_LONG_MESSAGE_E2E_EVIDENCE_20261222.md` and its message-level evidence.
- Existing Rescue2 899/660-byte ValueError, authentication/decode/fragment assembly/final ACK observations.
- Existing E4/E5 real-process/device acceptance gaps and ZTE / Note8 / Redmi 4X feedback.
- Existing CI/AVD matrices and device/build evidence; distinguish synthetic, loopback, emulator, independent-process and physical-device evidence.

**Steps**
1. Preserve every original field report, log, message_id, timestamp, device/build identity and topology. Do not request re-upload of artifacts already present; first reconcile the latest issue register and evidence inventory.
2. For each field issue, establish whether it is a reproducible product defect, environment/OEM compatibility condition, intermittent observation, diagnostic gap, or evidence-insufficient item.
3. Build an end-to-end evidence chain for message delivery where applicable: sender Outbox → fragment build/admission → per-target dispatch/retry → fragment ACK bitmap/continuation → receiver authentication/assembly → durable Inbox → final authenticated `chat.ack` → sender ACK ingress/listener/route binding → terminal Outbox state.
4. For PHONE-ISSUE-0001/#4029, retain `UNKNOWN` until the actual message-level evidence supports a root cause. The historical Run #4029 CI success and APK artifact do not prove the installed APK byte identity or field resolution. Reconcile the latest raw-log availability and exact installed APK SHA from current records; do not repeat stale “logs missing” statements if they have since been supplied.
5. For Rescue2 899/660-byte ValueError, require the original datagram/fragment index, authentication/decode/assembly stage, traceback/reason code and a known-bad red / corrected green reproduction before claiming a fix.
6. Recheck all LT-01–LT-24 individually against the post-absorption Integration baseline. Long-message duplicate build/log amplification, EBADF, Note8 location behavior, durable assembly/final ACK, and log-volume attribution must each retain separate outcomes unless evidence proves a shared root cause.
7. Plan physical-device validation only after the relevant code/CI/AVD gates and with explicit user authorization. Record exact installed APK SHA, app build, Android/API/OEM, network topology (Wi-Fi/mobile/VPN/hotspot/STA+AP/roaming as relevant), reproduction steps, sender/receiver/service logs, and result. Do not substitute CI or AVD evidence for OEM/physical LAN validation.

**Issue-level closeout fields (mandatory for every canonical issue)**
- canonical issue ID plus all source IDs (U-xx / AUDIT-xx / LT-xx / PHONE-ISSUE / field report);
- origin and original evidence pointer/hash;
- severity/priority and affected component/protocol/device/build/topology;
- expected vs actual behavior and exact reproduction conditions;
- root cause and confidence, or explicit unknown;
- current Integration commit and relevant Blob SHA(s);
- fix commit/PR (if any), exact regression test(s), tested SHA, CI Run and every job conclusion;
- AVD/process/device evidence tier and exact installed APK SHA where physical testing occurred;
- residual risk, compatibility and near-zero-energy/resource assessment;
- final disposition, closure approver/evidence, or deferral reason/unblock criteria.

**Close criteria**
- Every original U-01–U-38, AUDIT-001–004, LT-01–LT-24 and recorded field issue is either linked to a canonical issue and has an explicit current-baseline disposition, or is documented as unavailable with a named provenance/evidence blocker. No finding silently disappears because its source branch was absorbed or superseded.
- Every confirmed, in-scope defect has a remediation decision. Approved fixes have regression tests and exact-SHA CI terminal success.
- Physical-device-only claims are closed only with authorized physical-device evidence. If a device cannot be tested, the item remains `NOT_DEVICE_VERIFIED` or `DEFERRED_WITH_GATE`, not fixed.
- Root-cause unknowns remain visibly unknown; they are not converted to “not reproducible” or “fixed” merely because current CI is green.
- Update WS-AUDIT / WS-FIELD records, issue register, relevant specialist reports, Integration register, Production authority summary and cold-start/handoff pointers.
- Final programme status must distinguish `BRANCH_CONVERGENCE_COMPLETE`, `AUDIT_RECHECK_COMPLETE`, `FIELD_ISSUE_CLOSURE_COMPLETE`, and `DEVICE_VERIFICATION_COMPLETE`. These are separate claims and may have different dates.

**Priority boundary**
- BC-10 begins after BC-09 branch convergence closeout unless the user explicitly reprioritizes a P0 safety/reliability issue.
- This sequencing preserves the current user priority to finish the branch convergence programme first. It does not erase, downgrade or declare resolved WS-AUDIT / WS-FIELD findings while waiting.
- The known #4029 / PHONE-ISSUE-0001 and Rescue2 field issues remain separately tracked; their historical priority, UNKNOWN root cause and evidence constraints must be refreshed from the latest authoritative register before action.


## BC-05 live reconciliation addendum — 2026-12-27

- Refreshed PR #17: Draft/Open/Unmerged; head 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1; base snapshot 9ba7d19f52e2fa43b497c018e5a9842ed198a073; 45 changed paths. Current Integration→PR head compare at refresh: 199 ahead / 775 behind, merge base 6d48010604b84ab0e2e235f703e82c1efdaed69c. PR is not an Integration ancestor.
- Runtime A-D decisions remain unchanged; no duplicate runtime absorption. Test paths have been mapped against current stronger tests. One genuine test-only stability gap in DiagnosticExecutorTest was fixed: bounded wait for PROBE_WORKER_SLOT release before failure classification; no runtime code changed.
- Test commit: 734e431d81cea548d6f1afd37de29e111f319d9b; single file, +12/-1; resulting test Blob 415dc84234676aaf6b7b7f8655da82bef44081a4.
- Docs disposition: current map/ledger already preserve A-D and resource audit; current governance docs supersede PR snapshots; new candidate standards/knowledge assets deferred from this functional residual batch to avoid importing stale candidate status and unverified cross-project generalizations.
- Exact-SHA CI for 734e431d81cea548d6f1afd37de29e111f319d9b is not yet available. BC-05 remains IN_PROGRESS / CI_PENDING. Obtain full Actions Run on this exact SHA before closure. PR #17 remains Open/Unmerged; no merge/close action.


### BC-05 final CI closeout — 2026-12-27

- Exact-SHA Actions Run #4715 / ID 52021432677 on 734e431d81cea548d6f1afd37de29e111f319d9b completed SUCCESS on attempt 2. All 12/12 latest-attempt Jobs reached terminal SUCCESS; none pending.
- Attempt 1's only failure was the API30 dual-AVD smoke, where instrumentation did not observe a Wi-Fi Network after transient emulator association loss; Netsim diagnostics recorded Deauth. Attempt 2 changed no source and passed after two independent cold boots: receiver 10.0.2.16 and sender 10.0.2.17 bound Network 100; receiver logged RECEIVED_AND_ECHOED and sender logged SENDER_ECHO_OK on the first attempt.
- Python 662 tests / 1 skipped. Android E4 independent-process/SQLite and durable Inbox across receiver process death/fresh service epoch passed. Android Debug/unit + APK build succeeded. Windows/Ubuntu simulators, RS/CH minimal packages, Rescue2 reference models and Windows Socket Binding all passed.
- One test-only DiagnosticExecutorTest stability repair (+12/-1) remains the sole source change; no runtime absorption. The bounded 10-second semaphore wait has no app-runtime scheduling/resource effect.
- No U/AUDIT/PHONE/LT issue auto-closed. CI/AVD evidence is not OEM physical-device evidence. No idle-energy measurement; no near-zero-energy claim.
- PR #17 remains Draft/Open/Unmerged. Production remains unchanged at 22ca1da4d741045a8cc9ce944edd8d7fc655ecda. No deployment, installation, service restart or physical-device operation.
- BC-05: CLOSED_WITH_EVIDENCE. Next: BC-06 — Cross-Platform U28 atomic Recovery Snapshot.


## BC-06 approved architecture and implementation plan — 2026-12-27

- User approval: complete design and implementation under project principles; maximize maintainability and benefit; old internal recovery compatibility and database downgrade are not required. Keep LAN P2P v2 wire semantics unchanged unless evidence proves otherwise.
- Canonical design: `docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md`.
- **BC-06A CLOSED:** architecture decisions and migration/race matrix documented.
- **BC-06B CLOSED:** Linux IP_PKTINFO recvmsg/sendmsg + Windows WSARecvMsg/WSASendMsg Path adapter; all three Python receive services propagate ingress metadata through existing dispatcher. Exact SHA `e31c0a6423422168d6803ca9d4433a7a388f0852`; Actions Run #4731 / ID `52028335664`; all applicable jobs terminal SUCCESS. Ubuntu 669 tests/1 skipped; Windows WSA loopback 10/10; packages/simulators/reference models, Android E4 and dual-AVD pass. Android build skipped because no Android source changed.
- **BC-06A–F COMPLETE on Integration**; U28 is closed at the code/CI authorization layer on Integration. Separate ZTE→Rescue2 field ACK evidence remains unverified.
- **BC-07A U39 COMPLETE** and **BC-07B Python Recovery Worker lifecycle COMPLETE** on Integration; exact BC-07B tested code SHA `d4dbaa02ea4887763650e30dbc04146fb5c01305`, Run #4855 / ID `52220156640`, 18/18 SUCCESS.
- U01 ART API30/API35 parity and remaining codec edge cases remain OPEN; U08 ACK Peer-type handling and BC-08 Stage-0 E2E/shutdown remain separate.
- Resource guardrails: no idle polling, duplicate worker/scheduler, new socket/Listener/MulticastLock/WakeLock; no near-zero-energy claim without measurements/proxies.
- Production unchanged; PR #17/#19 remain Draft/Open/Unmerged; no merge/close, deployment, install, restart or physical-device operation.

## 8. Live inventory delta and BC-09 Pass B checkpoint (2026-12-28)

- **Execution status:** `IN_PROGRESS / PASS_B_CURRENTIZATION` (the original 2026-12-27 44-branch audit remains a historical snapshot, not the live inventory).
- **Live inventory:** 46 repository refs. All 42 candidate refs listed in the second-pass audit table still exist; two new candidate refs are `experiment/avd-tv-single-guest-20261228` and `integration/avd-tv-ethernet-gates-20261228`. The other two refs are the Production authority and Integration working line. The current closeout therefore has 44 candidate refs plus 2 control refs.
- **Production / Integration:** Production `feature/lan-p2p-v2-only` SHA `8985c98eee153055bafe3ce443b06057f4d862c6`; Integration `integration/device-finder-mainline` SHA `5111d6126bba59d6c632ad57b06bdc622474cbf8`.
- **PR #19 current state:** Draft/Open/Unmerged; source head `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`; PR base SHA remains `9b286cb34e9e65df253b777a6faf57a1d8f9aa7c`; current Integration/source compare 1407 ahead / 1293 behind / 173 changed paths. Reuse the existing 173-path inventory and 30-path mapping.
- **AVD branch delta:** PR #23 is closed/merged at `061400695ee9d9a58b36532c1deb2aad30d1abf4`; its three dual-Guest workflow/instrumentation/Debug Manifest blobs are identical on current Integration. Classify `integration/avd-tv-ethernet-gates-20261228` as already selectively absorbed / historical. The standalone single-Guest workflow and test remain only on `experiment/avd-tv-single-guest-20261228`; keep them DEFERRED due environment preflight failures, not as failed Android assertions.
- **Cross-Platform currentization:** BC-06 U28, BC-07A U39, BC-07B Python Recovery Worker, BC-08A three-service E2E and BC-08B graceful shutdown are already complete on current Integration; their exact code/test SHA and CI bindings are recorded in WORKSTREAM_REGISTER §1352. Do not reabsorb these slices from PR #19.
- **Residual test audit:** source `TrackingServiceCrossCallbackReconciliationTest` (Blob `c0a19db39b7b9537037df2c245476b340f5e032f`, 16 methods) is absent from current Integration. Some behaviors are replaced by `LanNetworkEventFilterTest` and `TrackingServiceNetworkSnapshotIntegrationTest`; executor rejection recovery, queued-event coalescing during rejection, bounded retry/new-event wake, and destroy-cancels-retry require explicit assertion-level mapping. Current filter updates membership/link snapshot before the coalesced maintenance submission; if that submission is rejected, the code relies on a later callback, while duplicate callbacks may be filtered. This is a targeted regression hypothesis, not a confirmed defect.
- **Next single action:** map all 16 source test methods against current Integration assertions and design one production-seam fault-injection regression for rejected maintenance submission. No runtime change until the exact gap and batch scope are separately authorized.
- **Non-actions:** no branch creation/deletion, cherry-pick, PR merge/closure, Production change, runtime/test/workflow change, deployment, APK install, service restart, Armbian or device action. Stage-0 remains NOT EXIT.

### Pass B — P0 Primary parallel branch checkpoint (2026-12-28)
- P0 12 static assertions and the shared Admission Policy/Transfer Path Set slices are already closed/identical on Integration. The old P0 `TrackingService.java` is superseded and must not be copied.
- The P0 source `tests/test_lan_p2p_core.py` has 10 methods absent by name from current Integration (317 source methods / 335 current methods / 307 common). P0-1 to P0-4 real listener/endpoint/health/send/persistence scenarios remain under assertion-level currentization; source branch HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` has no returned Actions run record.
- Keep branch disposition `SELECTIVE_FEATURES_REMAIN` until P0-1..P0-4 are either mapped to exact current evidence or split into dependency-closed test-only batches. No old runtime cherry-pick or whole-branch merge.

### Pass B — P0 primary-ingress targeted test batch complete (2026-12-28)

- Authorized test-only batch is complete on Integration. Exact tested SHA: `72950235bda22dd49230ad65a57f70a90c1b2104`.
- P0-1..P0-4 each passed in real independent-service process tests on Windows and Ubuntu. Run #4919 / ID `52272724102` is terminal success (23 success, Android Build skipped, no failures); complete Python validation passed.
- These four feature slices are `CLOSED / INTEGRATION VERIFIED`. P0 branch itself remains `SELECTIVE_FEATURES_REMAIN` until the other source-only assertions are dispositioned. No whole-branch merge and no old TrackingService copy.
- Next BC-09 Pass B work remains the PR #19 cross-callback reconciliation gap mapping, especially maintenance executor rejection/replay recovery and same-version Chat/Transfer publication. Keep this separate from P0.
- Test-only: no runtime or energy behavior change; no power measurements. Production and field/device operations remain unauthorized; Stage-0 remains NOT EXIT.


### Pass B — Cross-Callback maintenance rejection recovery closed (2026-12-28)

- The Integration-only runtime batch is implemented and verified. Exact tested SHA: e0747dc656aab6b80551bcf066997adc854d90c1.
- Default Network and Wi-Fi LAN callbacks now share one bounded Path Set coordinator. Queue rejection preserves dirty reasons/flags; one initial attempt plus at most two 250ms retries; retry exhaustion stops self-scheduling until a new platform event; callbacks during submission merge; callbacks during active refresh cause at most one follow-up; Service destroy cancels the future and clears state.
- Seven direct Android Service tests cover the coordinator. Python source-contract tests now assert the callback-to-coordinator-to-maintenance boundary rather than the removed direct-callback implementation.
- Exact CI: Run #4921 / ID 52276423715, 24/24 Jobs success; Python 715 tests / 3 skipped / 0 failures; testDebugUnitTest, Debug and Slim Release builds succeeded. E4 Gate 1 #213 / ID 52276423700, 1/1 success; natural authenticated discovery, durable 2700-character message delivery, fragment restart recovery, ACK after Lease revoke, AVD-N1 and AVD-N2 all passed.
- Branch disposition unchanged: PR #19 is still Draft/Open/Unmerged and SELECTIVE_FEATURES_REMAIN; only the cross-callback rejection/recovery feature slice is closed. Remaining rows are same-generation Chat/Transfer publication, VPN/STA/AP callback enumeration, pending debounce cancellation, endpoint-hint retention and manual refresh/Listener retry budget.
- No Production merge/promotion or Stage-0 exit. No Armbian, deployment, APK install, service restart or physical-device operation.
