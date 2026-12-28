# Device Finder 44-branch second-pass audit — lineage-first checkpoint

- Date: 2026-12-27
- Repository: `shua00/rebackmyphone3`
- Audit target: `integration/device-finder-mainline` only
- Production authority: `feature/lan-p2p-v2-only`
- Read-only baseline before this report: Integration HEAD `9f4b45b9b0e3ba9aeecde84f0e4ff130a4516d0c`; Production HEAD `1327b49f9768554cbab9b6e9927e8c630acea86b`
- Remote branch snapshot: 44 branches total; 42 source branches after excluding Production and Integration.
- Scope of this checkpoint: refresh all 42 source-branch comparisons against the current Integration HEAD, verify the major lineage edges directly, identify stale lineage/disposition claims, and define the remaining feature-slice currentization queue. This is **not** a claim that all 42 branches' feature semantics have now been fully re-audited.

## 1. Audit rules

1. Preserve prior completed reviews, accepted/rejected decisions, and absorption evidence. Do not restart a completed audit merely because a branch still exists.
2. Verify ancestry with Git compare/merge-base. Branch names, dates, PR labels, and commit counts do not prove inheritance.
3. Where a later branch fully inherits an earlier branch, audit the later node's incremental feature delta; do not repeat the earlier node's inherited code review.
4. If branches diverge, do not infer inheritance. Compare their unique commits and feature slices separately, then map equivalent implementations/tests in current Integration.
5. Branch ancestry narrows the audit scope; it does not prove quality, current Integration coverage, or merge approval.
6. Disposition is feature-slice based. A branch can contain absorbed, superseded, rejected, deferred, and still-unreviewed slices.
7. Do not merge whole branches or cherry-pick long histories. No new working branch is created; all future work remains on the existing Integration line.
8. Completed Integration batches F02, optional-AP ambiguity, F07, F46/F47, F48–F51, F60–F63, F65 and F66 are excluded from re-absorption unless a concrete new regression is found. F61's G-M26 no-ACK/no-Inbox proof is already absorbed; this does not automatically close the separate PR #21 899-byte chat.fragment positive-path candidate.

## 2. Verified lineage graph

### 2.1 INIT-04 / Stage-0

```text
test/zte-init04-ready-gate
  -> test/lan-p2p-recovery-init04-integration
  -> test/stage0-three-service-e2e
  -> test/stage0-cross-platform-faults
```

Direct compare results: 54, 2, and 39 commits added at the successive edges, each with 0 commits behind. Cross-Platform is the final review node for inherited INIT-04/Recovery/Three-Service history. Do not separately re-audit the first three branches' inherited content.

### 2.2 Primary Snapshot / Multipath

```text
test/primary-snapshot-base
  -> fix/primary-snapshot-dispatch
  -> test/network-refresh-idempotency
  -> test/lan-multipath-acceptance-b
  -> test/lan-multipath-runtime-c
  -> test/lan-multipath-unified-repair
  -> test/stage0-cross-platform-faults

test/lan-ap-path-admission-d
  -> test/lan-multipath-unified-repair
```

Direct compare results on the main chain: 324, 71, 214, 8, 219, and 369 commits added respectively, each with 0 behind. AP Admission D is 212 commits behind Unified Repair with 0 commits ahead, so it is also fully inherited by Unified Repair. Audit the Cross-Platform endpoint for the combined later semantics; consult intermediate nodes only to locate first introduction or resolve a specific historical question.

### 2.3 B01 / Startup — corrected direction

The old map reversed the first edge. Direct compare proves the correct order:

```text
fix/dialer-recovery-selfcheck
  -> test/startup-ready-instance-isolation
  -> test/init-b01-b12-fault-injection
  -> test/trackingservice-network-snapshot-extraction
  -> test/lan-p2p-log3776-recovery
  -> test/stage0-cross-platform-faults
```

Direct compare results: 29, 11, 237, 482, and 117 commits added at the successive edges, each with 0 behind. In particular, Startup Ready is an ancestor of B01; B01 is not the predecessor of Dialer. Cross-Platform is the final endpoint for this inherited history.

### 2.4 Build Identity / Header Safety

```text
fix/source-identity-header-safety
  -> fix/rs-ch-minimal-packages
```

Direct compare: RS/CH final adds 45 commits with 0 behind. Review RS/CH final as the endpoint; do not repeat the predecessor's inherited code audit.

### 2.5 ZL03 is not one linear A-D chain

- Batch A -> Batch B: 11 commits, 0 behind.
- Batch B -> Batch C: 4 commits, 0 behind.
- Batch D diverges from Batch A (31 commits unique on D and 51 unique on A from their merge-base).
- `integration/zl03-a-d` is another diverged candidate, not a proven descendant/ancestor of the individual A/B/C/D heads.
- PR #17 is Open and Unmerged. Its branch is not an ancestor of current Integration. Current compare: 199 ahead / 743 behind / 45 changed files. Even against the old 2026-12-25 runtime baseline 69a, it was 199 ahead / 509 behind, so the old ledger statement that its HEAD was already an Integration ancestor is incorrect.
- Preserve the existing feature dispositions: Batch A runtime superseded, F60 test-only delta absorbed; Batch B's older helper is superseded by current OutboxWakePlanner/Backoff; Batch C packet cache is rejected/superseded by the current message-level PayloadCache/WindowBuilder; Batch D's bounded FileLogger behavior is already represented by the current implementation. Do not merge PR #17 as a whole. Reconcile any PR17-only test/documentation changes by feature, not by branch name.

### 2.6 Parallel branches — no inherited shortcut

- P0 Primary Listener is parallel to Cross-Platform; similar Path/Admission semantics do not imply complete ancestry.
- R-Discovery is parallel to Unified Repair/Cross-Platform; it has 8 commits unique relative to Unified Repair. Its detailed audit is already complete and its branch is not a direct absorption target; remaining current-mainline gaps should be handled through the final Cross-Platform feature matrix.
- Fragment Build Observability is parallel to Cross-Platform: Cross-Platform has 99 unique commits and the observability branch has 16 unique commits from their merge-base. Relative to Cross-Platform, the observability branch's net unique surface is 4 paths, not its 161-path comparison against current Integration.
- R-ACK Receipt and Retry Gate branches diverge from a common base; neither should be treated as a fully inherited copy of the other. Their core semantics are already represented in Integration; any residual tests must be checked by method/assertion equivalence.
- The three TS Listener/registration branches are separate historical deltas, not a single linear chain; current ServiceRegistrationGate and registration rollback semantics are already represented.
- P0 no-WiFi and P0 Primary are separate/diverged; no-WiFi's path-fingerprint/reserved-target behavior is recorded as functionally present, not a reason to merge the branch.

## 3. Current branch comparisons against Integration HEAD 9f4b45b9

Counts below are Git history/file comparison metadata, not feature counts or absorption counts. `A/B/F` means source branch commits ahead of Integration / Integration commits ahead of source / changed files in the compare response.

| # | Source branch | A/B/F | Preliminary lineage-first disposition |
|---:|---|---:|---|
| 1 | `archive/rescue2-diagnostics-2026-11-27` | 0/3091/0 | Historical archive; no action |
| 2 | `audit/lan-p2p-third-party-package-20261217` | 2011/1007/300 | Audit evidence only; do not merge audit branch |
| 3 | `feature/lan-p2p-v2-only2` | 0/3149/0 | Historical ancestor; no action |
| 4 | `fix/ci-test-lifecycle-races-20261203` | 4/1498/2 | Existing/superseded test semantics; no branch absorption |
| 5 | `fix/dialer-recovery-selfcheck-20261212` | 531/1007/59 | B01/Startup lineage predecessor; review only via later endpoint |
| 6 | `fix/lan-p2p-vpn-path-filter` | 0/2444/0 | Historical ancestor; no action |
| 7 | `fix/p0-ts-net-01-no-wifi-lease-20261209` | 6/1021/6 | Path fingerprint/reserved-target functionally present; no branch merge |
| 8 | `fix/p0-ts-net-01-primary-ingress-lease-20261203` | 146/1496/17 | Parallel candidate; completed F48–F51/F46/F47/F07 slices excluded; verify any residual unique slices |
| 9 | `fix/primary-snapshot-dispatch-20261210` | 526/1007/56 | Snapshot/Multipath lineage predecessor; review only via Cross-Platform endpoint |
| 10 | `fix/rs-ch-minimal-packages-20261213` | 910/1007/100 | Final Build Identity/package/Header/ADB candidate; selective review, no branch merge |
| 11 | `fix/source-identity-header-safety-20261213` | 865/1007/96 | RS/CH lineage predecessor; review only via final RS/CH node |
| 12 | `integration/rescue2-fragment-899-regression-20261225` | 1/234/2 | PR #21 Open/Unmerged; unique 899-byte chat.fragment positive-path test remains to reconcile; await separate approval |
| 13 | `integration/rescue2-receive-regression-20261225` | 1/235/2 | PR #20 merged by squash; no re-absorption |
| 14 | `integration/ts-lc-listener-ack-20261209` | 11/1020/5 | Existing/superseded ServiceRegistrationGate/listener semantics |
| 15 | `integration/ts-lc-listener-ack-gate-20261209` | 10/1019/6 | Existing/superseded ServiceRegistrationGate semantics |
| 16 | `integration/ts-reg-03-unregister-cleanup-20261209` | 15/1018/6 | Existing/superseded API23 registration rollback semantics |
| 17 | `integration/zl03-a-d-20261223` | 199/743/45 | PR #17 Open/Unmerged; aggregate candidate, not an Integration ancestor; feature-level reconciliation only |
| 18 | `main` | 15/4332/1 | Historical baseline; no absorption |
| 19 | `test/fragment-build-observability-20261222` | 1324/1007/161 | Parallel to Cross-Platform; only 16 commits / 4 paths unique vs Cross-Platform; timing diagnostic selective, WakeLock deferred |
| 20 | `test/init-b01-b12-fault-injection-20261212` | 571/1007/61 | B01/Startup lineage predecessor; review only via later endpoint |
| 21 | `test/lan-ap-path-admission-d-20261213` | 826/1007/88 | Fully inherited by Unified Repair/Cross-Platform; no separate review |
| 22 | `test/lan-multipath-acceptance-b-20261213` | 811/1007/86 | Fully inherited by Unified Repair/Cross-Platform; no separate review |
| 23 | `test/lan-multipath-runtime-c-20261213` | 819/1007/87 | Fully inherited by Unified Repair/Cross-Platform; no separate review |
| 24 | `test/lan-multipath-unified-repair-20261213` | 1038/1007/118 | Fully inherited by Cross-Platform; no separate review |
| 25 | `test/lan-p2p-log3776-recovery-20261215` | 1290/1007/158 | B01/Startup lineage predecessor; review only via Cross-Platform endpoint |
| 26 | `test/lan-p2p-recovery-init04-integration-20261217` | 1366/1007/169 | INIT-04/Stage-0 lineage predecessor; review only via Cross-Platform endpoint |
| 27 | `test/network-refresh-idempotency-20261212` | 597/1007/61 | Snapshot/Multipath lineage predecessor; review only via Cross-Platform endpoint |
| 28 | `test/primary-snapshot-base-20261210` | 202/1007/24 | Snapshot/Multipath lineage base; review only via Cross-Platform endpoint |
| 29 | `test/r-ack-receipt-race-20261210` | 13/1011/12 | Core already represented; residual tests only if assertion-level gap remains |
| 30 | `test/r-ack-retry-gate-cleanup-20261210` | 7/1011/11 | Overlapping/diverged R-ACK candidate; no separate runtime absorption |
| 31 | `test/r-discovery-resource-characterization-20261210` | 210/1007/27 | Detailed audit complete; no direct branch absorption; route residual gaps through Cross-Platform |
| 32 | `test/rescue2-fragment-diagnostics-20261222` | 29/770/11 | Runtime/tests already represented or superseded; no branch absorption |
| 33 | `test/stage0-cross-platform-faults-20261218` | 1407/1007/173 | Final convergent review node for INIT-04, Snapshot/Multipath and B01/Startup lineages; PR #19 Draft/Open/Unmerged |
| 34 | `test/stage0-three-service-e2e-20261218` | 1368/1007/169 | Fully inherited by Cross-Platform; no separate review |
| 35 | `test/startup-ready-instance-isolation-20261212` | 560/1007/61 | Fully inherited by B01/NetworkSnapshot/Cross-Platform; no separate review |
| 36 | `test/trackingservice-network-snapshot-extraction-20261212` | 808/1007/85 | B01/Startup lineage predecessor; review only via Cross-Platform endpoint |
| 37 | `test/zl03-batch-a-20261223` | 180/743/34 | A→B→C lineage predecessor; runtime superseded; F60 test-only slice already absorbed |
| 38 | `test/zl03-batch-b-20261223` | 191/743/36 | A→B→C lineage predecessor; old implementation superseded by current OutboxWakePlanner/Backoff |
| 39 | `test/zl03-batch-c-20261223` | 195/743/38 | A→B→C final node; old per-message×peer packet cache rejected/superseded |
| 40 | `test/zl03-batch-d-20261223` | 160/743/25 | Diverged from A/B/C; bounded FileLogger behavior represented by current implementation |
| 41 | `test/zl04-target-admission-20261223` | 0/534/0 | Current Integration ancestor; no action |
| 42 | `test/zte-init04-ready-gate-20261216` | 1312/1007/159 | INIT-04/Stage-0 lineage predecessor; review only via Cross-Platform endpoint |

## 4. Important PR / feature corrections

### 4.1 PR #17 / ZL03 aggregate branch

GitHub currently reports PR #17 Open and Unmerged. The branch is not an ancestor of Integration; compare against current Integration is 199/743 with 45 changed files. Correct the old cumulative-ledger row that called it `ANCESTOR_ALREADY_INTEGRATED`. Existing A/B/C/D feature dispositions remain valid as individual feature decisions; they do not prove PR #17 as a whole was merged or fully absorbed.

### 4.2 PR #21 versus F61 G-M26

PR #21 remains Open and Unmerged. Its source test file Blob is `1032a7cf8f144bedab4429d8818a6e046d3f6160`; current Integration test Blob is `57736883970104259c579bfb251887af535e9ef5`. The PR21 test includes a schema-valid 899-byte `chat.fragment` positive-path case and a bad-HMAC fragment case. The already absorbed F61 G-M26 test uses a unique invalid ID and proves no UDP response/no Inbox row for an invalid 899-byte `chat.message`; it does not replace the PR21 positive-path fragment coverage. Reconcile the test intent separately; do not cherry-pick PR21 and do not treat F61 closeout as PR21 closeout.

### 4.3 PR #19 / Cross-Platform

PR #19 remains Draft/Open/Unmerged. Current compare is 1407/1007 with 173 changed files. The 173-path inventory and original file-level dispositions already exist; do not recreate them. The remaining work is current-head Blob/semantic currentization and feature-slice disposition, especially U28/U39 endpoint authority, Python Recovery Worker lifecycle, Stage-0 service isolation/shutdown, and the remaining Android Path/ACK/Fragment/Listener gaps. Audit Cross-Platform as the convergent endpoint, subtracting all already-reviewed inherited history and completed Integration batches.

### 4.4 PR #20 / Rescue2 receive

PR #20 is Closed/Merged by squash. The source branch is not expected to be an ancestry ancestor after squash; do not re-absorb it.

## 5. Second-pass work queue

### Pass A — completed in this checkpoint

- Refresh current remote branch inventory: 44/44.
- Recompute current Integration compare metadata for all 42 source branches.
- Verify direct ancestry for the four main lineage groups and the ZL03 A/B/C/D topology.
- Identify the B01 direction error and PR #17 stale disposition.
- Confirm PR #17/#19/#21 remain open/unmerged and PR #20 is merged.

### Pass B — feature-level currentization, IN PROGRESS

1. **Cross-Platform / PR #19 (final endpoint):** reuse 173/173 inventory and prior 30-path mapping; update only current Blob and feature coverage for rows not closed by F02/F48–F51/F60–F66 or other completed batches. Resolve U28 atomic Peer/Path/Lease snapshot, U39 observation provenance/Endpoint Authority, Python Recovery Worker event/deadline lifecycle, and Stage-0 three-service isolation/shutdown.
2. **P0 Primary parallel branch:** verify current coverage after F48–F51, F46/F47/F07. Do not repeat closed slices. Any residual unique P0 delta must have a separate feature ID, current Blob, race matrix, and exact test gap.
3. **RS/CH final branch:** inspect only the 45-commit increment beyond Source Identity predecessor, then map Build Identity, minimal package, Header Tool, and ADB batch separately. Keep F54/F56/F57 security blockers; no runtime/package absorption before their closure.
4. **PR #17 / ZL03:** map its 45 changed paths against the already completed Batch A/B/C/D reviews and current Integration. Correct the stale branch-level disposition; no PR merge or whole-branch absorption.
5. **PR #21:** decide whether the valid 899-byte chat.fragment test is still missing after comparing behavior and assertions. Keep it test-only and approval-gated; F61 G-M26 is a separate completed test slice.
6. **Fragment Build Observability:** inspect only the 16 commits / 4 paths unique relative to Cross-Platform. Timing diagnostics may be adapted; WakeLock stays deferred pending API21/30/35 screen-off/Doze latency and incremental energy evidence.
7. **R-Discovery:** no second full audit. Use the completed audit as evidence; transfer only unresolved feature gaps into the Cross-Platform matrix.

### Pass C — final disposition and next absorption

For every one of the 42 source branches, record:
- branch-level class: `ABSORBED_FEATURES_COMPLETE`, `SELECTIVE_FEATURES_REMAIN`, `LINEAGE_PREDECESSOR`, `SUPERSEDED/NO_DELTA`, `AUDIT_ASSET_ONLY`, `DEFERRED`, or `UNREVIEWED`;
- feature-slice status: `ABSORB`, `PARTIAL`, `SUPERSEDED`, `REJECT`, `DEFER`, `NO_DELTA`, or `UNREVIEWED`;
- exact source commit(s), merge-base, current Integration Blob(s), dependency, tests, CI/AVD evidence, and reason;
- explicit pointer to prior audit/closeout when reusing existing evidence.

Only after Pass B identifies a dependency-closed, high-value, independently testable slice should the next runtime absorption batch be selected. Do not stop all development for a fresh inventory exercise, and do not start a new branch.

## 6. Energy/resource review boundary

This checkpoint is read-only and changes no runtime behavior. It adds no worker, timer, polling, scan, network traffic, Listener/Socket/MulticastLock/WakeLock lifetime, or wakeup. No idle-power measurement was performed. For every future absorbed runtime slice, explicitly review event-driven triggers, idle CPU/wakeups/network traffic, polling/timers/scans, Listener/Socket/MulticastLock/WakeLock lifetimes, and Wi-Fi/mobile/VPN/hotspot/path-change behavior. Do not claim near-zero energy without measurements or suitable proxies.

## 7. Non-goals / permissions

- No runtime/test/workflow changes in this checkpoint.
- No branch creation, deletion, cherry-pick, merge, PR closure, deployment, APK install, service restart, or real-device operation.
- Production branch remains authoritative and untouched by runtime changes.
- Integration remains the sole working line.
- Stage-0 remains `IN_PROGRESS / NOT EXIT`; WS-ARCH remains `PAUSED`.

## 8. Pass B currentization checkpoint — Cross-Platform / PR #19 (2026-12-28)

### 8.1 Live ref reconciliation
- Repository currently has 46 refs. The 42 candidate refs in the historical Pass A table remain present; two new candidates are the AVD experiment and its selective integration branch. Production and Integration are the two control refs. Final Pass C must disposition 44 candidates plus 2 controls.
- Current Integration `e0747dc656aab6b80551bcf066997adc854d90c1`; Production `8985c98eee153055bafe3ce443b06057f4d862c6`.
- PR #19 remains Draft/Open/Unmerged; source head `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`; base remains stale at `9b286cb34e9e65df253b777a6faf57a1d8f9aa7c`; current compare against Integration is 1407 ahead / 1320 behind / 173 changed paths, merge base `3f48995e857212dd42b94063f9e2e398511f8161`. The 173-path inventory remains authoritative; do not recreate it.

### 8.2 New AVD candidate refs
- `integration/avd-tv-ethernet-gates-20261228` SHA `bf4aabe2fc97f735bebe9941ee8cae1bf9e08172`: PR #23 closed/merged at `061400695ee9d9a58b36532c1deb2aad30d1abf4`. The current Integration blobs for the three selectively absorbed paths match exactly: dual-Guest workflow `3c57c868293f7fdfd107943720c754184c6be996`, instrumentation `1dcc444f70bebdd5b6e3a94f69cdb44b8616449f`, Debug Manifest `dcd6f1977ba22c3c2d3ab72df375a69ceb83939d`. Branch disposition: `SUPERSEDED_NO_DELTA / HISTORICAL_AFTER_SELECTIVE_ABSORPTION`.
- `experiment/avd-tv-single-guest-20261228` SHA `c0c96408496a28aa8e58e3c32997ebbd26540b2b`: dual-Guest evidence already selectively absorbed through PR #23; standalone single-Guest workflow `94917923ef9c51319ba7fe78f3230f2100bdb2dc` and test `97a1e6df882b299b155e28c073bac56b26e52ddf` remain absent from Integration. PR #23 records ADB/TAP NO-CARRIER/DHCP and `/dev/net/tun` permission preflight failures before instrumentation; classify standalone single-Guest slice `DEFERRED / ENVIRONMENT`, not a failed Android assertion. Branch disposition: `SELECTIVE_FEATURES_REMAIN` (only deferred standalone single-Guest slice).

### 8.3 PR #19 feature-slice currentization
- **U28:** already closed by BC-06A–F; current provider/test/integration test blobs are `cab86e13894346c4b101a06e2a18f7e0fe75b094`, `8106050430935669d9a3d6b050e071ee544ada3e`, `2814057fc4ae9f6fcd5ceee6fcf511d38a5e3817`. BC-06 code SHA `0eb79f960a584c5a3b7b9048c848d745f92f14e0`, Run #52087552403 14/14 success. No re-absorption.
- **U39:** already closed by BC-07A; current `tests/test_u39_observation_order.py` blob `7b5b05d4da8920d115f996392680b70dc8b1367e`; code SHA `eeb63094012e0bf4e8fb95f27afee8e174bef574`, Run #4847 / ID `52212573867`, 16/16 success. No re-absorption.
- **Python Recovery Worker:** already closed by BC-07B; current `chat.py` / `rescue2.py` / `server2.py` blobs are `f6a24413f02fbd92f2745816e55d1c0c8df19061`, `4fef2af166cd7520b9efc3793aa3f17a18bf9568`, `9fddae896390833eb5613a45f63532fa029c731f`; code SHA `d4dbaa02ea4887763650e30dbc04146fb5c01305`, Run #4855 / ID `52220156640`, 18/18 success. No re-absorption.
- **Three-service E2E/shutdown:** BC-08A SHA `c99073386871df699a4719b9c3d0ebe5dc0a5c46`, Run #4882 / ID `52235702555`; BC-08B final squash SHA `1428a856fbd61aeb020cb2d9e28a531867050a34`, Run #4901 / ID `52259983732`, 22/22 success. No re-absorption; retain HTTP straggler/non-socket stuck-handler caveat.
- **Android callback/path/ACK/fragment/listener:** current Integration has broad replacement coverage in `LanNetworkEventFilterTest`, `LanPathGenerationRegistryTest`, `LanChatDispatchContextTest`, `LanChatAckIngressReceiptTest`, `LanChatFragmentReceiveCoordinatorTest`, `LanChatListenerRuntimeTest`, `LanChatTargetDatagramDispatcherTest`, `TrackingServiceLifecycleTest`, `TrackingServicePrimaryListenerUdpLoopIntegrationTest`, and `TrackingServiceAuthenticatedAckUdpIntegrationTest` (exact current Blobs in WORKSTREAM_REGISTER §1352).

### 8.4 Explicit residual assertion gap
- Source `TrackingServiceCrossCallbackReconciliationTest` blob `c0a19db39b7b9537037df2c245476b340f5e032f` (760 lines / 16 test methods) is not present in the current Integration tree. Current event-filter and network-snapshot tests replace several behaviors, but do not establish assertion-level equivalence for executor rejection recovery, event coalescing while submission is rejected, bounded rejection recovery/new-event wake, or service-destroy cancellation of pending retry/debounce.
- Current `TrackingService.java` blob `f7f91e0ec54fce8544209195f8c725f0d6608d89` uses `executeCoalescedMaintenance`; queue rejection resets the coalescing state and relies on a later callback. Current `LanNetworkEventFilter.java` blob `f132f0df2dea768a0aa42f71d107a78d5dd9319a` records membership/LinkProperties before the maintenance task is accepted. A later identical callback may be filtered. This is a **testable recovery-race hypothesis**, not a proven runtime defect.
- Disposition: PR #19 remains `SELECTIVE_FEATURES_REMAIN`; U28/U39/Worker/BC-08 are `ABSORBED_COMPLETE`; callback rejection recovery is `PARTIAL / TARGETED_REGRESSION_REQUIRED`; endpoint-hint retention and unchanged-path retry-budget assertions remain `UNREVIEWED_ASSERTION_MAPPING` until their current tests are inspected at assertion level. No whole-PR merge.

### 8.5 Energy/resource and authorization
- This checkpoint is read-only and adds no runtime energy cost. Existing callback flow is event-driven; `LanNetworkEventFilter` is bounded to 32 tracked Networks; maintenance executor is one worker with queue size 8; no new idle polling/scan/socket/listener/lock/wakelock. No CPU/wakeup/battery measurement was made.
- No runtime/test/workflow changes, branch operations, PR merge/closure, Production edits, deployment, APK install, service restart, Armbian or physical-device operation. Stage-0 remains `IN_PROGRESS / NOT EXIT`.

### 8.6 Next single action
- Map each of the 16 source test methods to exact current Integration tests/assertions, then design one bounded fault-injection test at the real NetworkCallback → LanNetworkEventFilter → executeCoalescedMaintenance boundary. Do not implement a runtime retry policy until the assertion gap and intended recovery contract are established.

## 9. PR #19 Cross-Callback source-test assertion mapping (2026-12-28)

Source file `TrackingServiceCrossCallbackReconciliationTest.java` (Blob `c0a19db39b7b9537037df2c245476b340f5e032f`) has 16 test methods. It is absent from current Integration; use the following behavior-level mapping rather than treating file absence as a feature loss:

| # | Source test | Current Integration mapping | Disposition |
|---:|---|---|---|
| 1 | `snapshotImplementationMethodsRemainPrivateBehindPackageTestSeams` | Old coordinator seams were removed/replaced; current `refreshLanChatListenerPathPlan` and event-filter design use different boundaries. No direct method-visibility equivalent. | `SUPERSEDED / REMAP_REQUIRED` |
| 2 | `ipv6OnlyLinkPropertiesChangesDoNotChangeIpv4SocketFingerprint` | `LanNetworkEventFilterTest.ipv6OnlyLinkPropertiesChangesAreFilteredForIpv4LanPathReconciliation`. | `COVERED` |
| 3 | `defaultNetworkGenerationAndWifiMembershipShareOnePathSetCapture` | Default-route and Wi-Fi callback domains now enter one coordinator; rejection-recovery test proves both dirty flags/reasons merge into one dispatch. The test seam observes merged flags, but does not yet prove Chat and Transfer consumed one identical immutable Path Set generation. | `PARTIAL` |
| 4 | `vpnDefaultGenerationChangeWithoutWifiMembershipStillReconcilesOnce` | VPN snapshot isolation plus `vpnLinkPropertyChangesAreIgnoredUntilWifiLanMembershipReturns`; no exactly-once Path Set reconciliation assertion. | `PARTIAL` |
| 5 | `staApMembershipBurstIsDebouncedIntoOneLatestTopologyRead` | 10,000-event stable burst and STA replacement/late-loss are tested; actual latest topology enumeration count across STA+AP callbacks is not asserted. | `PARTIAL` |
| 6 | `eventsDuringReconcileRequestAtMostOneFollowupCapture` | callbacksDuringRefreshRequestOnlyOneFollowupCapture blocks the active refresh, injects STA/AP/LinkProperties/default-route events, and asserts exactly one coalesced follow-up capture. | `COVERED` |
| 7 | `unchangedDefaultGenerationDoesNotRequestPathSetReconciliation` | defaultRouteGenerationRequiresACompleteChangedSnapshotBeforePathRefresh proves unchanged generation returns false and incomplete snapshot does not advance the generation cursor; the production coordinator refreshes the Path Set only when this check requests it. | `COVERED` |
| 8 | `serviceDestroyCancelsPendingDebouncedPathReconcile` | cancelLanPathReconcile() cancels both debounce/retry futures; the direct destroy test covers cancellation of a pending rejection retry and dirty-state clearing. A separate pre-dispatch debounce-only cancellation assertion remains absent. | `PARTIAL` |
| 9 | `nonEmptyPathSetIsPublishedToChatAndTransferDiscoveryAsOneVersion` | Chat PathLifecycle + immutable listener plan publish under `LanDispatchGate`; Transfer refresh is sequenced under the same reconcile lock, but no current assertion proves Chat/TCP/discovery all consumed the same captured generation and retained all three on incomplete snapshot. | `PARTIAL` |
| 10 | `oneMaintenanceRejectionRetriesOnceAndThenCompletes` | duplicateWifiCallbackCannotLoseARejectedRefreshAfterFilterAdmission drives the real Wi-Fi callback/filter boundary: the duplicate is filtered, the initial submit is rejected, and one bounded retry still completes the Path Set refresh. | `COVERED` |
| 11 | `callbacksDuringRejectedSubmissionAreMergedIntoSingleRecoveryPass` | callbacksDuringRejectedSubmissionMergeIntoOneRecoveryCapture blocks submission, injects Wi-Fi and default-route events, rejects the initial submit, then verifies one recovery pass retains all reasons and both dirty flags. | `COVERED` |
| 12 | `repeatedMaintenanceRejectionStopsAtBudgetAndNewEventWakesDirtyState` | rejectionBudgetExhaustionPreservesDirtyStateUntilANewPlatformEvent verifies initial submit plus two retries, no self-retry after exhaustion, dirty-state retention, and wake-up through a new default Network callback. | `COVERED` |
| 13 | `serviceDestroyCancelsPendingMaintenanceRejectionRetry` | serviceDestroyCancelsPendingRejectionRetryAndClearsDirtyReasons verifies the scheduled retry is cancelled and pending reasons/retry state are cleared during Service destroy. | `COVERED` |
| 14 | `pathChangeRetainsPeerEndpointHintsButDoesNotAuthorizeCurrentPathRoute` | `LanChatPathRegistryTest` proves exact Path/Lease/generation authorization and no cross-path route borrowing; it does not prove retention of a separate peer endpoint hint across path change. | `PARTIAL / HINT_SEMANTICS_UNRESOLVED` |
| 15 | `manualRefreshOnUnchangedWifiPathPreservesPrimaryListenerRetryBudget` | Unchanged fingerprint returns without listener restart; listener seam tests cover same-generation/backoff preservation, but no explicit manual-refresh assertion. | `PARTIAL` |
| 16 | `incompleteSnapshotKeepsLastCompletePathGenerationAndRevision` | `LanPathLifecycleTest.invalidOrIncompletePlanCannotReplaceLastCompleteSnapshot` plus `TrackingServiceNetworkSnapshotIntegrationTest.incompleteCaptureDoesNotAdvanceGenerationOrChangedAt`. | `COVERED` |

- The previously identified Path Set rejection/filter lost-refresh interleaving is now closed by the coordinator and seven direct Android tests. Generic executeCoalescedMaintenance still owns unrelated maintenance categories; no general retry guarantee is claimed for those categories.
- Remaining assertion gaps are shared immutable Path Set publication across Chat/Transfer, VPN+Wi-Fi exactly-once capture, STA/AP latest-topology enumeration, pre-dispatch debounce cancellation, endpoint-hint retention, and manual-refresh Listener retry-budget preservation.
- Do not repeat the closed rejection batch. Select the next dependency-closed slice from remaining partial rows; keep same-generation Chat/Transfer publication and endpoint-hint semantics separate if their dependencies differ.
- PR #19 stays `SELECTIVE_FEATURES_REMAIN`; the current Integration feature slice is verified, but no whole-branch merge or Production change is authorized.

## 10. P0 Primary parallel branch currentization (2026-12-28)

- Live source branch `fix/p0-ts-net-01-primary-ingress-lease-20261203` HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`; current Integration at start of this review `d753fa318f0a99da2cd9c3704063ca5d6347cb1e`. Compare: 146 ahead / 1785 behind / 17 changed paths. No Actions run was returned for the exact source HEAD.
- BC-03 already closed the 12 static primary-admission assertions; this does not close the separate P0-1..P0-4 process/race tests. AdmissionPolicy + Test and TransferPathSet + Test are byte-identical to Integration; old source TrackingService Blob `42b94d5f778d8e567b11dfa28399823b935f502e` is superseded by current Blob `f7f91e0ec54fce8544209195f8c725f0d6608d89`.
- `tests/test_lan_p2p_core.py`: source Blob `ae7e6b32e6a2c74771200b59c9d4de0d1f522640` (317 methods), current Blob `47ad2c366a91fd84727fab0590f58e2474bd6147` (335 methods), 307 common, 10 source-only, 28 current-only. Current replacements include lease-gated MulticastLock, stricter suspect-endpoint policy, exact Path Gate route binding, updated peer-budget preflight, listener no-retry-while-active, U39 observation ordering, and current recovery/fragment/fallback tests.

| Source-only test in P0 branch | Current Integration evidence | Disposition |
|---|---|---|
| `test_android_listener_multicast_lock_admission_and_release_are_lifecycle_serialized` | Current Python contract test `test_android_listener_multicast_lock_is_lease_gated_before_ready_and_owner_released`; Java lifecycle tests also enforce exact lease ownership/release. | `REPLACED_BY_STRONGER_LEASE_GATE` |
| `test_suspect_peer_endpoint_can_be_attempted_and_ack_is_endpoint_bound` | Current policy is intentionally stricter: `test_suspect_peer_endpoint_cannot_be_attempted_or_ack_bound`; suspect endpoints are not send-authorized. | `SUPERSEDED_BY_POLICY_CHANGE` |
| `test_fixed_target_payload_requires_a_current_path_scoped_verified_route` | Current `test_fixed_target_payload_requires_exact_route_binding_inside_path_gate`, plus Path/Lease registry and final sender tests. | `COVERED_BY_STRONGER_ROUTE_GATE` |
| `test_android_and_python_share_worst_case_recipient_preflight` | Current `test_android_and_python_share_peer_budget_while_ui_uses_cheap_body_admission`; shared protocol peer budget remains, UI admission is intentionally cheaper. | `REPLACED_BY_UPDATED_BUDGET_CONTRACT` |
| `test_already_running_primary_listener_does_not_schedule_recurring_wakeup` | Current `TrackingServiceListenerLifecycleSeamTest.retryIsNotScheduledWhilePrimaryListenerIsAlreadyActive` and listener runtime no-background-work assertions. | `COVERED` |
| `test_real_listener_retains_old_socket_until_backoff_finishes_then_rebinds` | Current Python services use the event/deadline-driven Recovery Worker and current listener ownership; no direct current test establishes the old-socket-during-backoff contract across all services. | `UNREVIEWED / SEMANTIC_REMAP_REQUIRED` |
| `test_p0_1_real_dispatcher_endpoint_overwrite_race_all_services` | U39 observation-order tests cover stale observation/challenge invalidation; Android ACK/route tests and three-service E2E cover adjacent seams, but no direct all-service real-listener overwrite race equivalent was identified. | `PARTIAL / CROSS_SERVICE_RACE_GAP` |
| `test_p0_2_server2_health_reports_ready_during_real_listener_backoff` | Current server2 health server and BC-08 service lifecycle are present; no current test was found that holds the UDP listener in backoff while querying real `/health`. | `UNVERIFIED / TARGETED_TEST_REQUIRED` |
| `test_p0_3_real_send_entries_use_old_socket_during_backoff` | Current route-bound send/fallback and listener lease tests cover newer semantics; no direct test establishes whether send entry may use a prior listener socket during backoff. Old expectation may be superseded. | `UNVERIFIED / CONTRACT_DECISION_REQUIRED` |
| `test_p0_4_old_dispatcher_tasks_finish_persistence_after_listener_rebind` | Android ACK ingress receipt/lifecycle tests and BC-08 process tests cover adjacent durability/teardown behavior; no direct Python all-service old-dispatcher-after-rebind equivalent was identified. | `PARTIAL / PYTHON_REBIND_RACE_GAP` |

- P0-1..P0-4 remain separate feature slices; adjacent current evidence is not automatically equivalent. P0-2 has no current test holding the real UDP listener in backoff while querying `/health`; P0-3 has no current test establishing whether send entry may use an old listener socket during backoff; P0-4 has Android ACK receipt/BC-08 process evidence but no direct Python all-service old-dispatcher-after-rebind equivalent.
- Branch disposition: `SELECTIVE_FEATURES_REMAIN`; no whole-branch merge, no old TrackingService cherry-pick. The source branch's 12 static assertions remain closed under BC-03; no duplicate absorption.
- Resource assessment: read-only; no runtime energy cost. Current Python Recovery Worker is event/deadline-driven; idle listener blocks; no new polling/timer/scan/socket/listener/lock. No energy measurement.
- Next: complete the P0-1..P0-4 assertion matrix against current source/test seams, then decide whether a narrow Integration test-only batch is needed. Do not restore legacy old-socket/backoff behavior without a current architecture decision.

## 11. P0-1..P0-4 code-path semantic verification (2026-12-28)

- P0-1 source test asserts the historical defect (older Message-lane task overwrites a newer HELLO endpoint). Current `BoundedPacketDispatcher` stamps monotonic observation sequences; `record_peer` and `complete_peer_challenge` reject stale candidates. U39 direct tests prove the core invariant. Any real all-service regression must invert the source assertion so the newer endpoint remains authoritative.
- P0-2 current `server2.py` health returns 200/ready while DB is healthy and `UDP_LISTENING` remains true. The listener clears that flag in `finally`, after the retry wait; therefore current code matches ready-during-backoff behavior, but no direct current test verifies it.
- P0-3 current chat/rescue2/server2 retain the published listener socket until the retry wait completes; send/recovery entry points read the global socket and can use it during the wait. This behavior remains in current code; no direct current test verifies it.
- P0-4 current dispatcher validates socket identity before handler entry; a handler already admitted can continue durable persistence after listener rebind, while a final ACK over the retired socket may fail. The intended distinction matches current code, but no direct Python all-service regression verifies it.
- The old listener-retention, health-ready, old-socket-send, and old-dispatcher-persistence tests remain applicable after adaptation. P0-1 must be inverted. A narrow test-only batch is proposed but **not started** pending explicit authorization.
- No runtime/test/workflow change in this checkpoint. No CI claim for the P0 source branch head; the exact source head had no Actions workflow run returned.

## §10 — P0-1..P0-4 current Integration evidence update (2026-12-28)

- The previously proposed four-test-only P0 batch is complete. Exact tested SHA `72950235bda22dd49230ad65a57f70a90c1b2104`; Actions Run #4919 / ID `52272724102` is terminal success: 23 success, one path-filtered Android Build skip, zero failures. Full Python validation passed.
- Windows P0 matrix: 4 tests / 34.613s / OK. Ubuntu P0 matrix: 4 tests / 32.187s / OK.
- P0-1 delayed old Message vs newer HELLO, P0-2 server2 health during listener backoff, P0-3 send entry during backoff, and P0-4 admitted old dispatcher persistence after rebind are now directly covered on both OSes.
- This closes only those four feature/test gaps. P0 branch-level status remains `SELECTIVE_FEATURES_REMAIN` until remaining source-only assertions are individually dispositioned. No whole-branch merge; old TrackingService is not absorbed.
- Test-only change: no runtime energy/sensing behavior change, no power measurements, no near-zero-energy claim. No Production/field/Armbian/device action; Stage-0 remains IN_PROGRESS / NOT EXIT.


## 11. BC-09 Pass B — Cross-Callback rejection recovery implemented and verified (2026-12-28)

- Exact tested Integration SHA e0747dc656aab6b80551bcf066997adc854d90c1; implementation commit ec6d913c76cc256f22ffa9a9094c79472bb1ca1c plus one consolidated correction commit.
- Runtime change: shared coordinator for default Network + Wi-Fi callbacks; dirty reasons/flags survive rejection, two bounded one-shot retries, new platform event wakes exhausted dirty state, one follow-up for in-flight events, destroy cancels pending futures. coalescedMaintenanceStates remains for unrelated service maintenance categories.
- Current-source mapping update: rows 6,7,10,11,12,13 become COVERED; row 3 remains PARTIAL because same immutable generation consumption by Chat and Transfer is not directly proven; rows 4,5,8,9,14,15 remain partial. Total 16 rows: 8 covered, 7 partial, 1 superseded/remap.
- Seven direct Android Service tests cover the coordinator. Run #4921 / ID 52276423715: 24/24 Jobs success, 0 skipped. Python 715 tests / 3 skipped / 0 failed; Gradle testDebugUnitTest, Debug assemble and Slim Release assemble all succeeded.
- E4 Gate 1 Run #213 / ID 52276423700: 1/1 Job success; real independent Android processes/DBs; natural discovery via authenticated chat.ack; two 2700-character messages durable/acked; fragment restart recovery; ACK after lease revoke; N1 Wi-Fi loss/recovery and N2 callback burst/listener boundedness passed.
- Resource review: no new worker, recurring polling, scan, listener/socket, multicast lock or wake lock. Existing scheduler provides one-shot 100ms debounce and at most two 250ms retries after rejection. No energy measurements; no near-zero-energy claim.
- PR #19 remains Draft/Open/Unmerged and selective-only; Production untouched; Stage-0 remains NOT EXIT.
