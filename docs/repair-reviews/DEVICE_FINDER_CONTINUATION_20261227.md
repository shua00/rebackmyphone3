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


## Post-absorption mandatory issue recheck — BC-10

After BC-09 branch convergence closeout, perform BC-10 as a separate downstream quality-closure phase:
- **BC-10A / WS-AUDIT:** recheck U-01–U-38 and AUDIT-001–004 against the post-absorption Integration Blobs. Recover original audit material and honor PAUSE-007 provenance/integrity gate. Do not assume every finding is a defect or still open; preserve original IDs and explicitly classify fixed/reconfirmed/refuted/conditional/superseded/open/deferred/duplicate.
- **BC-10B / WS-FIELD:** recheck PHONE-ISSUE-0001/#4029, LT-01–LT-24, ZTE long-message evidence, Rescue2 899/660-byte ValueError, E4/E5 gaps and all recorded ZTE/Note8/Redmi field feedback. Build message_id-level delivery traces where relevant. Do not say logs are missing without checking the latest evidence inventory; do not claim field resolution from CI/AVD alone.
- Every issue needs source ID, original evidence/hash, current Integration commit/Blob, expected/actual behavior, reproduction, root cause confidence, regression test, exact tested SHA/Run/all jobs, device evidence tier/installed APK SHA if tested, residual risk, energy/resource assessment and final disposition or deferral gate.
- A confirmed defect needs a minimal approved fix and regression proof. Unknown root cause remains UNKNOWN. Not reproduced / no device access is not FIXED.
- Physical-device verification requires explicit user authorization and exact device/build/network/log evidence.
- **Status separation:** BC-09 may close `BRANCH_CONVERGENCE_COMPLETE` while BC-10 remains open. Never claim `AUDIT_RECHECK_COMPLETE`, `FIELD_ISSUE_CLOSURE_COMPLETE` or `DEVICE_VERIFICATION_COMPLETE` until each respective evidence gate is met. Branch absorption does not auto-close audit/field issues.
- BC-10 is sequenced after BC-09 to preserve the user's current priority to finish branch convergence first; it does not delete or downgrade existing WS-AUDIT / WS-FIELD priorities.
- See canonical plan §8 for the complete issue-by-issue process and closure criteria.


## BC-01 live currentization checkpoint — 2026-12-27

- Current detailed status and evidence are recorded in Integration `docs/WORKSTREAM_REGISTER.md` §1314.
- Live heads at checkpoint: Production `cdf81089d2d44a0a32e0887ecaed08d9b1909dec`; Integration before this docs-only checkpoint `ee39ebf60b81ae1b5656b3684660680d9870b920`; RS/CH final `6e5284898c7672e29bb70506da78d030725d33b6`; Source Identity predecessor `6a927db839ac344a77f39b84e5241a68294ed364`.
- Read-only F54/F56/F57/F55 currentization is complete for this checkpoint. F54 and F56 remain security-blocked; F57 current implementation is rejected; F55 is partial evidence only. F56 is inherited from the Source Identity predecessor, not part of RS/CH's 45 unique commits.
- Candidate Run #3768 / ID `49317220470` is associated with the exact RS/CH HEAD: 10 jobs success, Android Build skipped. It predates any remediation and is not a remediation acceptance run.
- **Next single action:** obtain explicit scope approval for Integration-only F54 and F56 code/tooling plus regression-test changes. No code/test/workflow change, PR action, Production promotion, APK install, service restart or device test has been performed or authorized by this checkpoint.


## Concurrent issue-closure rule — 2026-12-27

During each BC-01–BC-09 batch, cross-map the touched feature slices to relevant third-party audit and field issue IDs. If exact current Integration code, regression tests, exact-SHA CI and the required evidence tier prove an issue resolved, record its issue-level closure in that batch; do not defer a proven fix to BC-10. Keep any OEM/physical-device verification layer open until separately authorized device evidence exists. BC-10 remains the mandatory comprehensive residual sweep after BC-09 for every issue not already closed with evidence.


## BC-01 final closeout — 2026-12-27

- Status: COMPLETE. Final Integration HEAD: 46ffb38679ab5dad762ec5ba37b1c5382bc56385.
- F54 package identity/dependency closure and F56 Header Tool path/transaction safety are implemented and verified. The Header Tool is read-only by default; explicit --apply is required for writes/restores.
- Final Actions Run #4711 / 51981507877 on exact HEAD 46ffb38679ab5dad762ec5ba37b1c5382bc56385 completed SUCCESS. All 12 jobs passed, including 660 Python tests (1 skipped), real RS/CH package generation and checksum validation on Ubuntu and Windows, Android E4 process/SQLite isolation, dual-AVD direct bidirectional UDP and Android APK build.
- F57 current ADB downloader remains REJECTED / NOT ABSORBED. F55 isolated-startup harness remains PARTIAL evidence; it is not three-service E2E or full Windows RS/CH lifecycle proof.
- No U-01–U-38 / AUDIT-001–004 or PHONE-ISSUE-0001 / LT-01–LT-24 finding is closed by BC-01 because no exact finding-to-tool mapping was proven. Those issue IDs remain visible for their relevant batches and BC-10 residual sweep.
- Energy/resource: startup identity verification hashes the service source and three shared modules once per RS/CH process start; no recurring polling, timer, scan, discovery traffic, listener, socket, multicast lock, wake lock or background worker was added. Energy impact was not physically measured. Package generation is offline/CI; Header Tool is manual.
- Production remains unchanged at 22ca1da4d741045a8cc9ce944edd8d7fc655ecda. No PR merge/close, Production promotion, install, service restart or physical-device operation occurred.
- Next batch: BC-02 — refresh PR #21 and reconcile the valid 899-byte chat.fragment positive-path test by comparing current test bodies and assertions. Do not infer equivalence from names or hashes.


## BC-02 final closeout — 2026-12-27

- **Status:** CLOSED_WITH_EVIDENCE / SELECTIVE TEST-ONLY ABSORPTION. Final Integration HEAD at code acceptance: `be40d30611add0697a74987c16cafb52c6bd3cb1`; test Blob: `1bce50214426050813161b8f02cdc3e31060e047`.
- Live PR #21 remains OPEN / UNMERGED (head `bed89f22bcc81a6adc2afbd64d3766f8c92dd866`, base `integration/device-finder-mainline`). Current compare to Integration: 1 ahead / 259 behind, merge-base `69a035faad62d96dd06499d46d29d7de0b2d80d0`. No merge, close, branch deletion or workflow-filter carry-over.
- The missing Integration coverage was specifically a schema-valid 899-byte `chat.fragment` positive path; old 899-byte `chat.message` tests and the 378-fragment flow did not substitute for it. The PR's test idea was adopted selectively, with stronger final ACK and durable Inbox assertions, a separate same-size bad-HMAC fragment ID, no-response/no-cache/no-Inbox rejection assertions, and preservation of the existing `chat.message` rejection test.
- Integration test commits: `f7efd052ec846ab34bee15bb4eff223d382e6de1` (initial; Run #4712 exposed invalid test padding construction), then `be40d30611add0697a74987c16cafb52c6bd3cb1` (same-byte-length invalid ID correction). Initial Run #4712 / `51982939826` failed only `validate-python`; all jobs reached terminal. Final Run #4713 / `51983154208` on exact SHA `be40d30611add0697a74987c16cafb52c6bd3cb1` completed SUCCESS: 660 Python tests, 1 skipped; all 11 non-build jobs passed, including Android E4 independent-process/SQLite and dual-AVD direct bidirectional UDP. The Android build job was explicitly SKIPPED by change detection because no Android inputs changed. No jobs remained pending.
- Audit/field issue mapping: no U/AUDIT/PHONE/LT finding is closed. U-10 fragment-window/redundant-after-ACK semantics remain outside this test. The original Rescue2 899/660-byte field ValueError was not reproduced; PHONE-ISSUE-0001/#4029 root cause remains UNKNOWN. Emulator evidence is not physical OEM/device evidence.
- Energy/resource: test-only; no production runtime behavior or app idle scheduling changed. No app polling/timer/scan/discovery traffic/listener/socket/lock/worker was added. The test uses temporary listener/dispatcher resources and bounded harness waits, then closes them. No energy measurement was performed.
- Production HEAD remains `22ca1da4d741045a8cc9ce944edd8d7fc655ecda`; no Production changes, deployment, install, service restart or device action.
- **Next single action:** BC-03 — map P0's 12 static contract assertions against current Integration code/tests; do not absorb its superseded TrackingService runtime.


## BC-03 final closeout — 2026-12-27

- Status: CLOSED_WITH_EVIDENCE. P0 source branch fix/p0-ts-net-01-primary-ingress-lease-20261203 was refreshed at HEAD 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648; original 12-assertion contract Blob a2eb86dd14a804d4c10d04a8084828d1810f3b4d.
- All 12 source assertions were mapped individually to current Integration implementation and tests. Ten are covered by current architecture-equivalent implementation plus existing static/dynamic tests; two ordering gaps were closed with new static tests: path snapshot reconciliation → retired owner revocation → plan publication under the Path Write Gate, and current published ingress lease/owner validation before MulticastLock acquire.
- No P0 TrackingService runtime code was absorbed. Existing F02, F07, F46/F47 and F48–F51 closures were not reopened. No Android runtime or Java test source changed.
- Code commit aa1d2b99b02490f1f501d25dee9039e0f1a466ac; only tests/test_primary_listener_path_admission_contract.py changed (46 additions, 0 deletions), final Blob e4aaca52e7c4f7195b0b6ddd76fb9bc92bdd0915.
- Final Actions Run #4714 / ID 52020021456 on exact SHA aa1d2b99b02490f1f501d25dee9039e0f1a466ac completed SUCCESS. All 11 non-build jobs succeeded; Android build was SKIPPED by change detection because no Android build input changed. Python: 662 tests, 1 skipped. Android E4 process/SQLite tests passed, including separate service processes/SQLite ledgers and durable Inbox across receiver process death/fresh service epoch. API30 dual-AVD direct guest UDP echo passed between 10.0.2.16 and 10.0.2.17; receiver echoed and sender received the echo. Artifacts: process isolation 17940061684; dual-AVD network diagnostics 17940307584. No jobs pending.
- Resource/energy: test-only; no runtime behavior, recurring work, polling, timer, scan, discovery traffic, listener/socket lifetime, MulticastLock or WakeLock was added. Idle listener blocking/no-polling remains covered. Energy was not measured.
- Audit/field: no U-01–U-38 / AUDIT-001–004 / PHONE-ISSUE-0001 / LT-01–LT-24 finding is auto-closed. BC-10 remains mandatory. Emulator evidence is not OEM physical-device evidence.
- Production remains unchanged at 22ca1da4d741045a8cc9ce944edd8d7fc655ecda. No PR state, branch inventory, deployment, APK installation, service restart or physical device was changed/operated.
- Next single action: BC-04 — inspect only Fragment Build Observability's 16 unique commits / 4 paths against current builder admission. Adapt timing diagnostics only if still useful and correctly attributable; keep the candidate 60-second partial CPU WakeLock deferred pending API21/30/35 screen-off/Doze latency and incremental energy evidence.


## BC-04 final closeout — 2026-12-27

- Status: CLOSED_WITH_EVIDENCE / NO ABSORPTION. Source branch test/fragment-build-observability-20261222 has 16 unique commits / 4 paths relative to Cross-Platform baseline 4331df0185300fc3ccc3e00cb03c8de0e6f03a29; merge base 6bd346eb9cbd642e920212b5c62a048d19ce18f4.
- Reviewed all four paths: TrackingService.java, LanChatBuildWakeLockGuard.java, FragmentBuildTimingTest.java and .github/workflows/build.yml. Source Blobs: TrackingService cdcee2df51375d62013422e9a3e00c5538b250b0; guard 3e4aa30caa7c72f50ac5a0e904a046ee402509e8; test c7b853247e51b73dad2b8380f7c5ee83df1f28b8; workflow 4f5acae72b6214f3d481179374aa90785783b6dd.
- Current Integration TrackingService Blob c4a0044f0e49c2fdb0b45575f871f92dc7747a5f has no candidate whole-message helper. Current message-scoped payload cache + per-target admission + bounded 8-datagram ACK-window builder materially changes what should be timed. Existing >=50 ms aggregate packet prebuild and queue/lock/dispatch telemetry already provide a first slow-path signal. No repeatable slow-window evidence justifies adding per-window thread CPU/sleep/power-state logs now; defer a no-WakeLock, thresholded window-only metric until traces show the existing aggregate cannot localize a real bottleneck.
- The candidate 60-second partial CPU WakeLock is rejected/deferred: it wraps enqueue-validation, broadcast prebuild, target prebuild and ACK-window continuation, not just a proven screen-off send need. Fake-lock tests do not establish real Doze latency or incremental energy benefit. Require API21/30/35 screen-off/Doze latency and incremental energy evidence before reconsidering a tightly scoped actual-send-only lock. No WakeLock was absorbed.
- Branch-only workflow filter and orphan candidate tests were not absorbed. No current Integration runtime or test file changed.
- Energy: no new recurring work, polling, timer, scan, network traffic, listener/socket, lock or worker. Current cache expiry is lazy/demand-driven; energy was not measured.
- No U/AUDIT/PHONE/LT issue closed. Production unchanged; no PR, deployment, APK install, service restart or device operation.
- Next single action: BC-05 — live refresh PR #17 and compare its remaining aggregate residual test/documentation paths with current Integration. Keep ZL03 A-D prior runtime dispositions closed; no PR merge/close.


## BC-05 current checkpoint — PR #17 refreshed, selective test-only repair staged

- PR #17 is still Draft/Open/Unmerged. PR head 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1; PR base snapshot 9ba7d19f52e2fa43b497c018e5a9842ed198a073. The refreshed PR file list remains 45 paths. Current Integration before this test-only change was 9f66f174650eb57e506023c0c6a3233c833f66c6; current compare to PR head is 199 ahead / 775 behind, merge base 6d48010604b84ab0e2e235f703e82c1efdaed69c. No whole-PR merge.
- A-D runtime dispositions remain unchanged. Residual tests were mapped to current tests; current Outbox planner and message-scoped payload/window builder are more evolved than the older candidate helpers. FileLogger behavior and tests are already represented in current Integration.
- One actual residual test-stability gap was corrected: DiagnosticExecutorTest now waits (bounded 10s) for the shared PROBE_WORKER_SLOT before classifying injected IO/Security failures, preventing a previous timed-out-but-still-running probe from making the next assertion observe WORKER_BUSY. DiagnosticExecutor production source is identical to the source branch; no runtime change.
- Test commit 734e431d81cea548d6f1afd37de29e111f319d9b; DiagnosticExecutorTest Blob 415dc84234676aaf6b7b7f8655da82bef44081a4. Only one test file changed (+12/-1).
- No docs copied from PR #17: A-D reports/resource audit already summarized in current branch convergence map and cumulative ledger; current governance docs are newer; candidate knowledge/standards include stale ZL03 candidate statuses and unverified cross-project generalizations. Keep possible standalone governance-standard adoption separate from this PR residual batch.
- Exact-SHA CI is now running: Run #4715 / ID 52021432677 on SHA 734e431d81cea548d6f1afd37de29e111f319d9b. Python 662 tests / 1 skipped passed; Windows/Ubuntu simulators, RS/CH package validation, Rescue2 reference models and Windows Socket Binding passed. Android Build, E4 process/SQLite and dual-AVD UDP remain in_progress. BC-05 remains open until all Jobs are terminal.
- Production unchanged; PR #17 remains Draft/Open/Unmerged; no deployment/install/device operation.


## BC-05 final closeout — 2026-12-27

- Status: CLOSED_WITH_EVIDENCE / SELECTIVE TEST-ONLY ABSORPTION. Tested code SHA: 734e431d81cea548d6f1afd37de29e111f319d9b. Only `app/src/test/java/com/example/devicefinder/diagnostics/DiagnosticExecutorTest.java` changed (+12/-1); final test Blob 415dc84234676aaf6b7b7f8655da82bef44081a4. No app runtime source changed.
- Exact-SHA Actions Run #4715 / ID 52021432677 completed SUCCESS on attempt 2; all 12/12 latest-attempt Jobs reached terminal SUCCESS, none pending. Attempt 1 failed only the dual-AVD smoke when instrumentation could not observe a Wi-Fi Network after transient emulator association loss; Netsim diagnostics recorded Deauth. The preceding system snapshot had shown association/routes, and the same test had passed on Run #4714. No source code was changed between attempts. The failed-attempt diagnostics remain available as artifact 17939779263.
- Attempt 2 cold-booted two independent API 30 AVDs. Receiver 10.0.2.16 and sender 10.0.2.17 each reported WIFI_NETWORK_READY and bound Wi-Fi Network 100. Receiver emitted RECEIVED_AND_ECHOED and sender emitted SENDER_ECHO_OK on the first attempt. This proves the direct guest UDP request/echo path in the emulator topology only; it is not OEM physical-device or real-router LAN evidence. Successful diagnostics artifact 17940592582, ZIP SHA256 d10226f8e656ace6c8401c11f5d309b1b0b5d0fcc3b95c34836fa7008a284c01d.
- validate-python: 662 tests, 1 skipped, 0 failures. Android E4 process/SQLite passed both required cases: independent service processes/SQLite ledgers and durable Inbox across receiver process death with a fresh service epoch. Android Debug/unit + APK build completed successfully (BUILD SUCCESSFUL). Artifacts: app-diagnostic-and-slim-apks ID 17941295325, ZIP SHA256 e0488df8bcf3f193cb54ab324933afc424a80177c95a7989084dc0ada0a1f8d6; android-unit-test-reports ID 17941240455, ZIP SHA256 427db844e691094cf828e3d62cfa0bde836c8243c0900092eebb13cfe1e0c052.
- Remaining successful Jobs: Windows/Ubuntu three-node simulators; Windows/Ubuntu RS/CH minimal packages; Windows/Ubuntu Rescue2 diagnostic reference models; Windows Socket Binding; Android change detection. Full Run: https://github.com/shua00/rebackmyphone3/actions/runs/52021432677
- Test stabilization: a bounded 10-second wait for the shared `PROBE_WORKER_SLOT` to become available prevents a prior intentionally timed-out probe from contaminating subsequent injected IO_FAILURE / SECURITY_REJECTED classification. The wait exists only in the test. It adds no application timer, polling, worker, listener, socket or lock.
- Near-zero-energy/resource assessment: no runtime change; no new recurring work, scans, discovery packets, listener/socket lifetime, MulticastLock or WakeLock. The app's idle energy was not measured; no near-zero-energy claim is made from CI.
- Issue cross-map: no U-01–U-38 / AUDIT-001–004 / PHONE-ISSUE-0001 / LT-01–LT-24 finding is automatically closed by this test-only fix. BC-10 remains mandatory.
- PR #17 remains Draft/Open/Unmerged; no merge/close action. Production remains unchanged at 22ca1da4d741045a8cc9ce944edd8d7fc655ecda. No deployment, APK installation, service restart or physical-device operation occurred.
- Next single batch: BC-06 — Cross-Platform U28 atomic Recovery Snapshot. Preserve BC-05 as closed; reopen only on concrete new evidence.


## BC-06 approved architecture and implementation checkpoint — 2026-12-27

- User approved architecture design and implementation; optimize maintainability and maximum benefit. Old internal Python/Android recovery compatibility and database downgrade support are not requirements; preserve LAN P2P v2 wire protocol unless evidence proves otherwise.
- Canonical design: `docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md`.
- BC-06A design baseline CLOSED.
- BC-06B Path metadata CLOSED on exact Integration SHA `e31c0a6423422168d6803ca9d4433a7a388f0852`, Actions Run #4731 / ID `52028335664`. Linux IP_PKTINFO and Windows WSARecvMsg/WSASendMsg adapters are implemented; server2/rescue2/chat receive loops propagate OS-derived Path metadata through the existing bounded dispatcher, outside wire JSON. Ubuntu 669 Python tests pass/1 skipped; Windows real UDP WSA loopback 10/10; Windows socket binding 14 tests/1 skip; simulators/packages/reference models, Android E4 process/SQLite and API30 dual-AVD UDP pass. APK build skipped by change detection (no Android source changed).
- BC-06B first CI failures were fixed: receive wrappers now proxy recvmsg, static import assertion updated, Windows Path object source-address normalization fixed. Final exact-SHA run terminal success.
- Energy: no new listener/socket/thread/timer/poll/scan/lock; ancillary metadata on existing sockets. Interface enumeration currently runs on packet ingress only; measure active fragment-burst CPU before considering demand-driven cache. No battery claim.
- Next sole task BC-06C: atomic versioned schema migration, identity-only `lan_peers`, Peer×Path `lan_peer_routes`, route tombstones/monotonic route_version and challenge-bound route activation. Do not start BC-06D dispatch until migration and route lifecycle tests close.
- BC-06D atomic RecoverySnapshot/final send authorization; BC-06E Android in-gate RouteBinding guard; BC-06F cross-platform race/CI closeout remain subsequent batches.
- BC-07A/07B, U08 and BC-08 remain separate. Production unchanged; PR #17/#19 remain Open/Draft/Unmerged; no deployment/install/restart/device operation. U28 remains OPEN.

## BC-08 closeout checkpoint — 2026-12-28

- BC-08A complete: tested code SHA c99073386871df699a4719b9c3d0ebe5dc0a5c46, Run #4882 / ID 52235702555; 19 success, Android Build skipped by change detection.
- BC-08B complete after squash: final code commit 1428a856fbd61aeb020cb2d9e28a531867050a34, final code tree c5c46c55b8d4ad3693a452ecb00598e6c95eed96; squash verification Run #4901 / ID 52259983732, 22/22 success, no skipped/failed/active jobs. Pre-squash Run #4900 remains historical evidence; its tested tree matches the final squash tree.
- Integration docs checkpoint before this calibration: 9b286cb34e9e65df253b777a6faf57a1d8f9aa7c. Register §1351 and Roadmap addendum are the evidence-chain correction; BC-08B shutdown caveat remains: no active HTTP straggler/non-socket stuck-handler hard-timeout proof.
- Next planned work: BC-09 Pass B feature-level currentization and final branch/feature disposition. Refresh live refs first; historical 44-branch/42-source inventory is not a current count. Keep BC-10 audit/field recheck separate; Stage-0 remains NOT EXIT.
- Scope remains Integration only. No Production docs/runtime changes, PR actions, deployment, install, service restart, Armbian or physical-device operation.

## BC-09 Pass B checkpoint — 2026-12-28

- Live repository inventory: 46 refs = 44 candidate refs + Production/Integration control refs. All 42 source rows from the historical audit remain; two AVD candidate refs were added. Production SHA `8985c98eee153055bafe3ce443b06057f4d862c6`; Integration SHA `5111d6126bba59d6c632ad57b06bdc622474cbf8`.
- PR #19 remains Draft/Open/Unmerged; head `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`, stale base `9b286cb34e9e65df253b777a6faf57a1d8f9aa7c`, current compare 1407/1293/173. Keep it unmerged.
- AVD branch dispositions: PR #23 selective dual-Guest gate is merged; current Integration has exact matching workflow/test/Debug Manifest blobs. The standalone single-Guest workflow/test remains deferred on the experiment branch due environment preflight failure before instrumentation.
- PR #19 feature currentization: U28, U39, Python Recovery Worker, BC-08A and BC-08B are already complete on Integration; no reabsorption. Remaining candidate is exact assertion mapping for 16 source tests in `TrackingServiceCrossCallbackReconciliationTest`, especially rejected maintenance submission and callback-filter recovery interaction.
- Potential event-loss interleaving is a hypothesis only: filter state is updated before maintenance queue acceptance; rejection resets coalescing state and relies on a later callback, while duplicate callbacks may be filtered. Next action is assertion-level mapping and one targeted real-seam regression design. No runtime patch yet.
- This checkpoint is docs-only; no Production edit, runtime/test/workflow change, PR action, deployment, install, service restart, Armbian or device action. Stage-0 NOT EXIT.

## PR #19 assertion-mapping checkpoint — 2026-12-28

- Mapped all 16 methods from source `TrackingServiceCrossCallbackReconciliationTest` Blob `c0a19db39b7b9537037df2c245476b340f5e032f` against current Integration tests/code. Two have direct current equivalents; several are partial replacements; executor rejection/replay recovery and cross-consumer same-generation assertions remain open. Full matrix is in WORKSTREAM_REGISTER §1353 and second-pass audit §9.
- Highest-priority hypothesis: maintenance queue rejection can occur after `LanNetworkEventFilter` records membership/link state; identical subsequent callbacks may be filtered while `executeCoalescedMaintenance` relies on a later callback. Not reproduced; do not call it a confirmed bug.
- Next action: bounded test at the real NetworkCallback → filter → coalesced maintenance seam; test rejection, duplicate replay, queue recovery and destroy. No runtime patch before this evidence.

## P0 Primary currentization checkpoint — 2026-12-28

- P0 branch HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`; compare to Integration 146 ahead / 1785 behind / 17 changed paths. Exact branch HEAD has no returned Actions run record.
- BC-03's 12 static assertions remain closed; AdmissionPolicy and TransferPathSet code/tests are identical to Integration; old TrackingService is superseded. Python test file has 10 source-only methods (317 source / 335 current / 307 common).
- P0-1..P0-4 real endpoint overwrite, health during listener backoff, send during backoff, and old dispatcher persistence after rebind still require assertion-level mapping. Keep P0 branch `SELECTIVE_FEATURES_REMAIN`; no whole-branch merge or old runtime copy.
- See WORKSTREAM_REGISTER §1354 and second-pass audit §10. Next action is read-only mapping of P0-1..P0-4; any test-only batch is separate and requires explicit scope.

## P0-1..P0-4 semantics checkpoint — 2026-12-28

- Current code keeps the old UDP socket published/open through the 5s/10s interruptible listener retry wait; server2 health remains ready during that window; send paths can use the old socket; already-entered dispatcher handlers can finish durable persistence after rebind. Direct current regression tests for P0-2/P0-3/P0-4 were not found.
- P0-1 source test asserts the old bug. U39 watermark fixes the core stale-observation overwrite; any new all-service real-dispatcher test must invert the assertion.
- Proposed test-only batch: four real-process regressions for P0-1..P0-4. Not started; awaiting separate explicit scope authorization. No runtime/test/workflow changes made.

## P0-1..P0-4 targeted regression result — 2026-12-28

- The four proposed P0 tests have now been implemented and passed against the current Integration service/process harness.
- Exact tested SHA `72950235bda22dd49230ad65a57f70a90c1b2104`; Run #4919 / ID `52272724102`: terminal success, 23 successful jobs and one Android Build skip; no failures. Full Python validation passed. P0 matrix: Windows 4/4 and Ubuntu 4/4.
- P0-1 now asserts newer HELLO authority wins over delayed old Message work. P0-2 checks server2 health during retry backoff. P0-3 checks send-entry use of the still-open listener socket during backoff. P0-4 distinguishes already-admitted durable work from ACK transmission over a retired socket.
- Status: these four targeted behavior gaps are closed for Integration. This does not close the entire P0 branch, does not resolve the PR #19 callback-reconciliation gap, and does not establish physical LAN/OEM behavior.
- The batch changes tests only. No runtime energy/sensing behavior changed and no power measurements were made. Stage-0 remains IN_PROGRESS / NOT EXIT.


## 2026-12-28 latest handoff — PR #19 Cross-Callback recovery closed

- Current Integration: e0747dc656aab6b80551bcf066997adc854d90c1.
- Completed feature slice: Path Set maintenance queue rejection recovery across default Network and Wi-Fi callbacks. Implementation commit ec6d913c76cc256f22ffa9a9094c79472bb1ca1c; one consolidated correction commit e0747dc656aab6b80551bcf066997adc854d90c1. No further code commits are needed for this slice.
- Validation: Run #4921 / ID 52276423715, 24/24 Jobs success; Python 715/3 skipped; Gradle unit tests, Debug and Slim Release builds passed. E4 Gate 1 #213 / ID 52276423700, 1/1 success; production independent-process UDP, natural authenticated discovery, 2700-character messages, durable fragment restart recovery, ACK after lease revoke, AVD-N1 and AVD-N2 passed.
- Runtime behavior: event-driven coordinator reuses existing scheduler/executor; 100ms one-shot debounce; at most two 250ms retries after rejection; dirty state persists after exhaustion and is awakened only by a new platform event; one follow-up while running; Service destroy cancels future. No periodic polling or new worker/socket/listener/lock.
- Remaining Pass B: continue assertion-level work on same immutable Path Set generation across Chat/Transfer, VPN + Wi-Fi exactly-once capture, STA/AP latest topology enumeration, pre-dispatch debounce cancellation, endpoint-hint retention, manual-refresh Listener retry-budget preservation. Do not recreate the 173-path PR #19 inventory or merge PR #19 wholesale.
- Live PR #19: Draft/Open/Unmerged; source 4331df0185300fc3ccc3e00cb03c8de0e6f03a29, stale base 9b286cb34e9e65df253b777a6faf57a1d8f9aa7c, current compare 1407 ahead / 1320 behind / 173 paths; merge base 3f48995e857212dd42b94063f9e2e398511f8161.
- Permissions: Integration only. Production, Armbian, deployment, APK install, service restart and real devices untouched. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.


## 2026-12-28 follow-on — shared LAN Path Snapshot refactor closed

This is a separate Integration architecture batch after the Cross-Callback maintenance-rejection recovery record above; it does not alter the 44-branch programme's source-branch disposition or authorize Production promotion.

- Current Integration HEAD: `1cb0711927da647474861a0ae82a9ceb9067146f`.
- One logical code commit, 20 paths. Chat and File Transfer now consume independent projections from one transport-neutral immutable `LanPathReconcileSnapshot` / `LanPathSet`; the common lifecycle is published once. Chat no longer depends on `LanTransferPathSet`.
- File Transfer OFF stops its Pairing Control Host, pairing initiators, Discovery and TCP listener resources before any Transfer-only capture. Chat's shared topology sensing remains active. Multi-Wi-Fi ambiguity does not cause Chat to guess a primary; Transfer retains the complete Path Set.
- Build APK #4927 / ID 52293637594: 24/24 jobs success. Python 720 tests / 3 skipped; Android unit tests 739 / 0 skipped. E4 Gate 1 #219 / ID 52293637535: 1/1 success, including independent-AVD direct UDP, production long-message + durable ACK, receiver restart/process isolation, Wi-Fi recovery and callback-burst listener boundedness.
- Detailed evidence and artifact IDs: `docs/repair-reviews/DEVICE_FINDER_SHARED_PATH_SNAPSHOT_REFACTOR_20261228.md`; register §1357.
- Follow-up gap: no new two-AVD end-to-end File Transfer payload test in this batch. Preserve this as a separate E4 Discovery → Pairing → TCP → fragment/ACK/restart validation item.
- Sensing/energy: one shared event-triggered topology capture; no new polling/recurring timers/scans/threads/sockets/listeners/locks. Transfer OFF closes Transfer-owned resources without extra capture. No power/wakeup measurements; no near-zero-energy claim.
- No Production, PR merge, deployment, APK installation, service restart, Armbian or physical-device operation. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.

## 2026-12-28 follow-on — dual-AVD File Transfer Gate 2 closed

- Current tested Integration SHA: `e9e795d134568829be139c51507e6a580f44068b`.
- Build APK Run #4933 / ID `52309899825`: 24/24 jobs success; Python 722 tests / 3 skipped; Android unit tests 739 / 0 skipped. E4 Gate 1 + Gate 2 Run #224 / ID `52309899928`: 1/1 success.
- Gate 2: 4 MiB, 256 × 16 KiB TCP chunks, SHA-256 `59f41f46fe52079f24edc303087a25634c91bee7491b53d99695c39c4d934696`. Receiver process PID 6516 was killed after 8 durable chunks; PID 6662 restored the durable partial state and completed all 256 chunks. Hash verified.
- E4 did not configure Chat sessions before Transfer discovery/pairing/payload. File Transfer OFF asserted all Transfer resource maps empty, listeners stopped/terminated and Path Owner tokens inactive; Chat was configured afterward and delivered a message.
- `TrackingService` now publishes neutral Path Lifecycle before Chat projection; Chat projection is best-effort and cannot veto Transfer refresh. The E4 test uses the production `LanTransferSenderWorker.run()` entry. It does not claim full UI/foreground SenderService enqueue/queue orchestration.
- Sensing/energy: no new production polling/recurring timers/scans/threads/sockets/listeners/multicast locks/wake locks. Test-only status polling; no power/CPU/wakeup measurements. No near-zero-energy claim.
- Separate Android E4 process/SQLite CI job had 2 pass / 1 skipped due emulator startup; the dedicated Gate 1 + Gate 2 run passed 1/1. AVD does not prove OEM/radio behavior.
- Detailed record: `repair-reviews/DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md`; register §1358. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused. No Production, deployment, APK installation, service restart, Armbian or physical-device operation.
- Next: lightweight code-cost review as agreed; no further runtime refactor before that review.

## 2026-12-28 follow-on — shared Path Snapshot code-cost review complete

- Read-only review against tested code SHA `e9e795d134568829be139c51507e6a580f44068b`; no runtime code changed.
- Measured source cost: shared snapshot +954/-358; Gate 2 follow-up +1164/-42; combined +2118/-400 (net +1718). Production source net +298; test/harness/workflow net +1420. Therefore sharing has not reduced LOC; its demonstrated value is one coherent topology observation and independent consumer projection.
- Snapshot, PathSet and Validator have distinct responsibilities. The clearest small duplication is broadcast-address math in Snapshot, Validator, TrackingService and `LanTransferIpv4Subnet`.
- `LanTransferPathSet` remains used by `LanTransferSenderService.currentLanNetworkPaths()`; do not remove yet. SenderService still enumerates Networks/LinkProperties/local candidates itself, and Worker NetworkProvider calls can recapture topology multiple times per attempt. The new snapshot requires API 23+, so API 21/22 fallback must be retained.
- Decision: no immediate cleanup/refactor. If separately authorized, next focused batch should migrate SenderService to one neutral snapshot per worker network-attempt boundary, preserve API 21/22 compatibility, then reassess the adapter and duplicated broadcast helper. `selectWifiNetwork()` in SenderService has no call site within that file; verify test/reflection references before removing.
- Detailed report: `repair-reviews/DEVICE_FINDER_SHARED_PATH_SNAPSHOT_COST_REVIEW_20261228.md`. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.

## 2026-12-28 follow-on — SenderService shared snapshot reuse complete

- Final tested SHA a2d37e0e7f96250ea624b26b5e3a5e4ebc793693; runtime implementation commit a967f9dee951f5e07df8e087143936c6176265b0.
- SenderService now consumes the neutral common snapshot and no longer enumerates Networks/Capabilities/LinkProperties/local interfaces itself. Worker uses one immutable NetworkSnapshot per Offer/TCP-session attempt; path and Network binding derive from the same capture.
- API21/22 behavior: no getActiveNetwork() call; one Wi-Fi path is eligible, multiple Wi-Fi paths remain ambiguous. API20 and lower fail closed.
- Build APK Run #52319211280: 24/24 jobs success; Python 722 tests / 3 skipped; Android unit tests 747 / 0 skipped. E4 direct dual-AVD UDP and process/SQLite isolation passed. Gate2 Run #52316268721 1/1 success.
- Production source net -12 lines; tests/Harness/contracts net +184. Full diff: 10 files, +281/-109. Runtime implementation is one commit; four test-only follow-up commits were made from CI findings.
- E4/Gate2 enhancements remain and the multi-path snapshot is tested. 3-AVD is not executed or claimed ready: the current host workflow remains two fixed serials. Existing Sender/Receiver/Observer platform design remains the base; host role-to-serial mapping and Observer orchestration remain a future task.
- Boundary: Gate2 exercises production Worker and E4 provider, not the full foreground SenderService queue/retry scheduler. No OEM/physical-radio or idle-power measurements; no near-zero-energy claim. Stage-0 remains IN_PROGRESS / NOT EXIT; WS-ARCH paused.
- Detailed report: repair-reviews/DEVICE_FINDER_SENDER_NETWORK_SNAPSHOT_REUSE_20261228.md.


## 2026-12-29 follow-on — Gate 2 full foreground SenderService queue E2E passed

- Exact tested Integration SHA: `21bdb8000a408b23d07fe4e1f9547377efcf2585`.
- Build APK Run #4943 / ID `52372796170`: 24/24 Jobs success; Python 722 / 3 skipped; Android unit tests 747 / 0 skipped; Debug and Slim Release APKs built. Gate 1+2 Run #230 / ID `52372796484`: 1/1 success. Direct dual-AVD UDP topology smoke passed.
- Gate 2 now exercises the production foreground SenderService enqueue/queue lifecycle, not just Worker.run(): durable single active job, second simultaneous job rejected, foreground Service active during transfer, 64 MiB payload using 256 × 256 KiB production chunks, sender terminal ledger, queue clear and foreground Service stop.
- Receiver persisted 8 chunks, restarted from PID 6416 to 6557 with a new process/service epoch, restored the durable state, completed all 256 chunks and verified the published file hash against the source.
- File Transfer OFF released Transfer-owned resources on both roles. Chat was configured only afterward and completed final ACK/inbox commit.
- Same-run Gate 1 retained production Chat durable delivery, receiver restart/fragment recovery, Wi-Fi loss/recovery and callback-burst/listener boundedness. Gate 2 phase 45.677 s; sender/receiver instrumentation each passed 1/1.
- Earlier Gate2 failures were harness-specific and retained in the report: sender-role TCP listener readiness; old 16 KiB fixture against 256 KiB production default; stale 4 MiB receiver-size assertion. Final exact-SHA Gate 1+2 run passed. No production runtime patch was used to make these assertions pass.
- Code cost from `a2d37e0e` to final SHA: +207/-134 across test/harness/workflow (net +73); production source 0. No production recurring work or resource lifetime change. No power measurements.
- Keep E4 role harness, scenario modules, diagnostics and cleanup for future 3-AVD work. The host currently has two fixed AVD serials; Observer role, role-to-serial map and third-Guest orchestration remain future scope. This is a reusable foundation, not 3-AVD completion.
- Detailed report and artifacts: `repair-reviews/DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md`. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH paused. No Production/deployment/device/Armbian side effects.
