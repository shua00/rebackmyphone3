# Device Finder Integration Continuation — 2026-12-27

> This is the current Integration-side handoff for the 44-branch convergence programme. It supersedes older continuation documents' “next task” suggestions for this programme; their historical evidence remains valid where explicitly cited. It does not supersede Production governance or grant implementation/promotion authorization.

## Programme identity and status

- Programme ID: `DF-44-CONVERGENCE-2026-12-27`
- Status: `PLANNED / READY_TO_RESUME`
- Canonical execution plan: `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md`
- Second-pass audit: `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md`
- Integration register pointer: `docs/WORKSTREAM_REGISTER.md` §1311 (and this handoff).
- Production authority pointers: `feature/lan-p2p-v2-only:docs/GOVERNANCE_MASTER.md` §4.10 and `docs/WORKSTREAM_REGISTER.md` §1311.
- Cold-start entry: `feature/lan-p2p-v2-only:docs/NEW_SESSION_RESUME_PROMPT.md` §10.

## What is already known

- Second-pass Pass A is documented complete: 44 branches total / 42 source branches at the audit snapshot; all 42 source comparisons were refreshed against the then-current Integration baseline and major lineage relationships were checked.
- Pass B feature-level currentization and final branch/feature disposition remain open. Do not interpret Pass A as full 42-source-feature closure.
- Reuse existing lineage maps, the 173/173 PR #19 inventory, prior feature audits, and completed batch evidence. Do not restart inherited predecessor reviews.
- PR #17, PR #19 and PR #21 were recorded Open/Unmerged in the second-pass audit snapshot; refresh live state before any conclusion.
- ZL03 A-D already have feature-level absorb/supersede/reject decisions. PR #17 still needs residual aggregate test/documentation path reconciliation.
- F61 G-M26 no-response/no-Inbox evidence is closed on Integration. It does not by itself close PR #21's distinct valid 899-byte `chat.fragment` positive-path assertion.
- P0 F02, optional-AP ambiguity, F07, F46/F47 and F48–F51 are already closed; the remaining P0 task is mapping its 12 static contract assertions to current implementation/tests, not reabsorbing runtime.
- Fragment Timing may be adapted; candidate WakeLock remains deferred pending appropriate API21/30/35 screen-off/Doze latency and incremental energy evidence.
- Integration F62 and F63 already identify closed Peer×Path route-admission and outbound-suppression slices. Do not reuse these IDs for Cross-Platform E2E or Python Recovery Worker.

## First resume action

1. Refresh live Production and Integration branch HEADs.
2. Refresh RS/CH final branch and Source Identity predecessor refs/merge-base.
3. Fetch current Integration and source Blobs for F54/F56/F57/F55 relevant paths.
4. Build the BC-01 remediation/disposition matrix; do not implement until the specific scope is explicitly authorized.
5. If live facts contradict this handoff/plan, mark `NEEDS_RECONCILIATION` and stop dependent actions.

## Batch queue

Follow the canonical plan's stable IDs and exit criteria:
- BC-01 RS/CH security and package boundary.
- BC-02 PR #21 chat.fragment positive-path assertion reconciliation.
- BC-03 P0 12 static contract mapping.
- BC-04 Fragment Build Observability.
- BC-05 PR #17 ZL03 aggregate residual reconciliation.
- BC-06 Cross-Platform U28 atomic Recovery Snapshot.
- BC-07A U39 provenance, then BC-07B Python Recovery Worker lifecycle.
- BC-08A three-service E2E, then BC-08B graceful shutdown.
- BC-09 final branch/feature disposition and independent cold-start rehearsal.

Cross-Platform stays last among source-lineage work. U28 precedes U39/Recovery Worker; E2E/shutdown follow stable runtime seams.

## Evidence and authorization boundaries

- The second-pass audit's Integration SHA `9f4b45b9b0e3ba9aeecde84f0e4ff130a4516d0c` and Production SHA `1327b49f9768554cbab9b6e9927e8c630acea86b` are historical pre-audit anchors, not current HEADs.
- Every batch must bind exact source/Integration Blob SHAs, tested SHA, Run ID, all job conclusions, and residual evidence limits.
- Every runtime batch must assess benefit, code cost, compatibility, event-driven behavior, idle CPU/wakeups/network traffic, polling/timers/scans, Listener/Socket/MulticastLock/WakeLock lifetimes and path-change behavior. No measured near-zero-energy claim without measurements/proxies.
- No new/temporary branch, whole-branch cherry-pick, PR merge/closure, Production runtime promotion, branch deletion, deployment, APK install, service restart or device action without the separate required authorization.
- This programme's plan is documentation only. Stage-0 remains governed by its own exit gates; branch convergence does not imply Stage-0 Exit or Production promotion.

## Interruption protocol

Before stopping or switching batches, update the Integration register and this handoff with:
- BC batch status and last completed step;
- current Production/Integration/source refs and key Blob SHAs;
- commits and exact tested SHA;
- CI Run and every job's terminal conclusion;
- tests, artifacts/logs and hashes;
- blockers, dependencies, unknowns and residual risks;
- energy/resource assessment;
- explicit authorization/prohibitions;
- next single action.

If a tool call may have committed before interruption, inspect the remote commit and file contents before retrying. Never infer success from the attempted call alone.
