# Device Finder Audit Resume — 2026-12-25

> Read this file first when resuming the Device Finder audit. It is the short recovery index; detailed evidence lives in `DEVICE_FINDER_CUMULATIVE_AUDIT_LEDGER_20261225.md`.

## 1. Current source of truth

- Repository: `shua00/rebackmyphone3`.
- Production authority: `feature/lan-p2p-v2-only`. Do not treat integration/test branches as production.
- Long-term integration branch: `integration/device-finder-mainline`.
- Runtime/source baseline: `69a035faad62d96dd06499d46d29d7de0b2d80d0`.
- Cumulative audit ledger at this checkpoint: `docs/repair-reviews/DEVICE_FINDER_CUMULATIVE_AUDIT_LEDGER_20261225.md`, latest commit `3c7163175667a24469cd46bca6dc4a63d6d12b7c`, blob `4c1b28cf2149f40ac8b947a4084b96abb0f48ae5` (updated through §14: PR19 173-path currentization, F01–F52/G-M19, U39/U28/U40, P0 retry/listener review, B12/F44, B01–B11/F45, evidence and absorption order).
- Integration branch HEAD at the previous checkpoint was `95fe5356dca661e93830cab9fbc36dfce5089cdd`; latest ledger updates are docs-only through `3c7163175667a24469cd46bca6dc4a63d6d12b7c`. Runtime baseline remains 69a.
- No runtime code, tests, workflows, production branch, deployments, devices, or PR merge has been changed in this audit. Docs-only commits are filtered from Actions; no CI was triggered by these ledger updates.

## 2. What is already complete — do not redo

1. **44-branch inventory**: all 44 remote branch heads compared against runtime baseline 69a; ahead/behind, merge-base, changed-file count and disposition recorded in cumulative ledger §10.
2. **PR19 currentization**: old 173-path inventory retained; 30 integration changes since old baseline mapped in §5.1. PR #19 remains Draft/Open/Unmerged.
3. **Feature/gap/branch/CI indexes**: cumulative ledger §§10–14 contain BRANCH_DISPOSITION, FEATURE_ABSORPTION_LEDGER F01–F52, INTEGRATION_GAP_REGISTER, exact-SHA TEST_CI_EVIDENCE_INDEX and proposed absorption order.
4. **U10**: current WindowBuilder and CrossPlatform WindowPolicy both fail the window-boundary partial-ACK case. Bitmap `1111111101000000` returns `[8,10,11,12,13,14,15]`; expected selective retry is `[8]`. Candidate policy is not ready. Also, duplicate fragment ACKs return true from Store and schedule another advance; no bitmap-progress dedupe exists (§4.12.7).
5. **Path A→B**: current integration already has verified Path B continuation with identical encoded datagram bytes and no new retry epoch. Preserve it; do not replace it with the old CrossPlatform RetryDispatcher callsite.
6. **U11**: markAttempt precedes final per-fragment ACK gate; a concurrent ACK can cause all datagrams to be skipped after attempt_count was charged. Preferred fix: charge-on-first-send inside Target Gate + Path Gate immediately before socket.send; CAS reservation release is fallback only.
7. **517-fragment receive**: current Coordinator reads the full Session on each arrival; CrossPlatform candidate adds indexed scalar completeness check and one full read after completion. Performance candidate, benchmark API25/30/35 first.
8. **P0/R-Discovery lineage correction**: both are parallel branches, not CrossPlatform ancestors. P0 runtime semantics are represented by CrossPlatform's evolved Admission/PathSet; its unique test ideas are listed in §10.2. R-Discovery snapshot code/tests are represented by CrossPlatform; no separate merge.
9. **PR and CI states**:
   - PR #20 Rescue2 receive regression: merged; current baseline 69a, 10/10 checks.
   - PR #21 Rescue2 Fragment 899: Open, one commit ahead of 69a, test-only, 10/10 checks.
   - PR #19 CrossPlatform: Draft/Open, 173 files, selective review only.
   - PR #17 ZL03 A-D: Draft/Open/stale; batch branches diverge; review feature-level.
   - PR #16 Rescue2 diagnostics: Closed/Unmerged; retain tests only.
10. **No duplicate absorption**: ServiceRegistrationGate, ACK Receipt, ListenerRuntime/Lease, OutboxEligibility, evolved Backoff/WakePlanner, Hotspot registry, PayloadCache/WindowBuilder, FileLogger batch writer, fair transmit lock, E4 dual-AVD and Path A→B are already present or evolved. ZL03 C packet cache and TransmitOrderGate are not to be absorbed.

## 3. Highest-priority current gaps

- **High**: U01 Android/Python canonical HMAC byte mismatch; U02 explicit target IP can widen to LAN broadcast; Primary Listener can start without verified LAN Path; Snapshot-only Path change does not invalidate old DispatchContext.
- **Medium**: U03 Python Fragment TTL final ACK; U04/U12 global Fragment quota fairness; U06/U07/U28 Python recovery worker 1s polling/no Stop/non-atomic endpoint provenance; U08 hardcoded Android Peer type; U09 unbounded Rescue2 upload/gzip; U10 boundary selective retry; U11 attempt reservation refund; U27 Pairing ReplayGuard exhaustion.
- **Conditional/low**: U13 lenient JSON parser; U16 storage error classification; U17 point-to-point OEM classification; U18/U31 log controls; U40 stale server2 READY during receive backoff; F46 Primary Thread.start recovery; F47 pre-start handoff re-trigger; F48 absent-primary event wake; F49 HTTP report failure/Listener coupling; F50 MulticastLock before Lease; F51 stop-intent read after self-revoke suppresses retry accounting; F52 stale server2 READY during receive backoff; U15 multipath nonce semantics; remaining U14/U19/U20/U21/U22/U23/U24/U25/U29/U30/U33/U34/U35/U36/U37/U38 are bounded, unconfirmed, already covered, or test-only as documented in §4/§12.

## 4. Current implementation strengths to preserve

- Current Path A→B fallback sends the same encoded bytes through a verified Path B.
- Current Outbox Eligibility policy, PeerDiscoveryBackoff/WakePlanner and HotspotInterfaceRegistry are already integrated (D1 complete; D2/D3 partial).
- Current Listener Runtime, Path/Lease/Owner/Generation, ACK Receipt, ServiceRegistrationGate and fair transmit lock are not to be overwritten.
- Current Fragment PayloadCache + WindowBuilder is message-level and <=8-packet windowed; do not restore per-message×peer full packet cache.
- Current FileLogger has bounded batch writer/queue/cleanup.
- Current E4 dual-AVD tests are daily integration evidence, but do not replace Stage0 three-service independent-process E2E.

## 5. Next work — continue in this order

1. **U10**: implement explicit ACK_CONTINUATION vs INITIAL_OR_TIMEOUT modes; boundary bitmap `1111111101000000` → [8], interior holes → only holes before last ACK, no later ACK → wait, timeout → all missing; suppress duplicate ACKs for already-processed bitmap while retaining final completion probe.
2. **U11**: add beforeSendAdmission inside Target Gate + Path Gate; charge only the first actual datagram; distinguish ACK skip/stale path/budget denial/I/O failure; preserve Path A→B endpoint charge semantics. Use token CAS only if the dual-Gate placement is infeasible.
3. **P0 unique tests**: U40 now confirms stale server2 READY during receive backoff; P0-2 expected READY=true is wrong. P0-4 durable task continuation is a valid test-only candidate but needs dynamic sender ports and explicit no-successful-ACK assertion. P0-3 old Socket outbound send during backoff remains a separate send-capability decision. Continue mapping the four remaining P0 admission contract test intents.
4. **U39/P0_1**: P0 test expects older delayed chat.message task to overwrite newer challenge-only HELLO endpoint; current record_peer writes both as suspect and uses handler completion time. Define observation/evidence precedence before adapting test.
5. **B12/B01–B11**: B12 has three separate Service Instance Ownership tests; current TrackingService lacks activeStartupServiceInstanceId/ownsStartupState and publishes serviceDestroyed late. Current TwoInstance UDP test only starts each Service fully before building the synthetic topology; it does not cover overlapping/stale startup owner. B01–B11 candidate retry matrix exists, but current mainline has no startup retry; candidate retries only on a later selfHeal event (one already pending during startup is replayed once after settle), with no max attempts/backoff. Existing 10-minute watchdog only sends reports; do not extend it. See ledger §4.15–4.15.4.
5. **PR19 path rows**: old 173-path ledger is historical inventory; D1 now implemented, D2/D3 partial, P6 missing, P8 partial. Do not merge PR19.
6. **Final user review**: present the cumulative ledger and ask for explicit approval before any absorption.

## 6. Work rules

- Continue from this file and cumulative ledger; do not re-run completed branch inventory or re-derive confirmed findings.
- Record each new finding in the cumulative ledger before moving to the next topic.
- Keep evidence labels separate: source-confirmed, candidate test, exact-SHA CI, current-HEAD runtime reproduction, real-device evidence.
- “CI not finished = round not finished.” Do not claim candidate CI proves current integration.
- No runtime/production/PR/merge/deployment/device change until explicit user approval.
- No repeated one-file commits during implementation. Finish/review a whole batch, then one consolidated commit and follow CI to terminal state.

## 7. Immediate reading order

1. This resume file.
2. Cumulative ledger §11 (Feature Absorption Ledger).
3. Cumulative ledger §12 (Integration Gap Register).
4. Cumulative ledger §13 (Test/CI Evidence Index).
5. For next task, read §4.12 (U10/U11/Path A→B), §4.15 (B12/F45), §4.17 (P0 backoff/dispatcher/U40), §4.18 (P0 Primary Listener F46–F49), §4.19 (F50/F51 lock/retry accounting), §10.2 (P0/R-Discovery) and §9 (next queue).



## 8. New checkpoint — P0 Listener Backoff review (2026-12-25)

- Latest cumulative ledger section: §4.17, commit `a62dafe78f954af996facc128aac01fb470d9c23`, blob `b7d4d3a467d4d24a13da08985333960440fd1434`.
- U40 confirmed: current server2 keeps UDP_LISTENING=true while receive-loop exception handler sleeps before finally; health endpoint reports ready=true during a period when no receive loop is running. Stage0 candidate has same ordering; its static liveness/readiness test does not exercise this failure window. Correct behavior: alive=true, ingress readiness=false immediately on receive failure.
- P0-4 is a useful test-only candidate: durable Inbox tasks survive Listener rebind; ACK send through closed old socket fails. Convert fixed sender ports 8887/8888/8889 to dynamic, and assert no successful ACK reaches sender.
- P0-3 old Socket outbound send during receive backoff is a separate conditional behavior. Do not conflate outbound send capability with ingress readiness or transplant Python behavior into Android Lease retirement.
- Next: finish P0 admission contract unique test mapping (thread-start failure recovery, pre-start handoff trigger retention, HTTP report failure isolation, hotspot/network event waking absent primary); then continue U39 endpoint provenance test semantics and B12 implementation/test acceptance mapping. Keep read-only and update ledger before switching topics.


## 9. New checkpoint — P0 Primary Listener admission review (2026-12-25)

- Latest ledger: §4.18, commit 071642264ad14cc697b59b03108284b3badf3fde, blob 0d8f56137267bd47d7437733776f2232611bae9e.
- F46: current Primary Listener Thread.start catch cleans then rethrows; no bounded retry because receive-loop finally never starts. P0/CrossPlatform catch and schedule bounded retry, but dedicated runtime fault-injection test is still needed.
- F47: current attachThread=false and startAllowed=false branches clear the Instance then return without generation-checked re-trigger. CrossPlatform has runtime test pathGenerationChangeBeforeWorkerAttachCompletesPrimaryHandoff; current mainline lacks equivalent code/test.
- F48: current Wi-Fi fingerprint unchanged/null branch returns without checking absent Primary; hotspot receiver only refreshes Path Plan/Transfer. A complete Path Plan can exist while Primary Listener remains absent. Candidate checks isPrimaryListenerMissing and re-admits once.
- F49: current and CrossPlatform sendReport failure still call triggerRescueListener; P0 removes this unrelated HTTP→LAN coupling.
- P0-4 old Dispatcher task persistence test is valuable test-only, but must use dynamic sender ports and assert no successful ACK after old Socket close. P0-2 ready=true during receive backoff is wrong; U40 says alive=true / ingress-ready=false.
- Next: add detailed method-level mapping for the remaining P0 admission contract test ideas and reconcile F46–F49 with current test suite; then continue U39 endpoint provenance test plan and PR19 row-by-row update. No runtime changes or absorption.


## 10. New checkpoint — Listener retry accounting and lock ordering (2026-12-25)

- Latest cumulative ledger: §4.19, commit 85b722a9e3eb0f1e7247bbb43574072dc06460cc, blob 54dc6937ea231a21b6c623262bb0a11140a8805b.
- F51 confirmed in both current and CrossPlatform: revokeLanChatListenerResource calls instance.requestStop(); finally then checks !instance.isStopRequested() before recordFailure. The cleanup itself set the flag, so ordinary receive/bind failures do not increment the budget. CrossPlatform MAX_CONSECUTIVE_FAILURES=5 is therefore ineffective until stop intent is snapshotted before revoke and failure publication is serialized against replacement owner/generation.
- F50: current and CrossPlatform acquire MulticastLock before exact DispatchContext/ingress Lease capture; P0 moves acquisition after capture/currentness and before Thread.start. Selective energy candidate; keep acquire outside Path Write Gate.
- Current Primary retry has no pendingLanChatListenerRetry identity slot; it posts anonymous handler Runnable. P0/CrossPlatform have a single replaceable slot with cancel/identity checks. Keep this in F07/F46/F51 batch.
- Next: finish remaining P0 contract mapping; then U39 endpoint provenance/worker snapshot tests and PR19 path-level status. No code changes.


## 11. New checkpoint — P0 contract mapping complete (2026-12-25)

- Latest ledger: §4.19, commit ce649b17512376a10563c8c1e1ded581e1cd7cdb, blob 77dec80cd39f5ea55dee8bbcbceca2da6c864d5a.
- P0 contract 6: current and CrossPlatform acquire MulticastLock before exact ingress DispatchContext/Lease capture; P0 captures and validates first, then acquires before Thread.start. F50 selective energy candidate.
- P0 contract 7: current and CrossPlatform both revoke Instance (requestStop) before checking isStopRequested for failure accounting; this makes ordinary failure appear intentionally stopped. Failure count does not increment; CrossPlatform max-five retry cap is ineffective. P0 snapshots stop intent before revoke; combine with current-owner/generation guard. F51.
- P0 contract 8: current has anonymous handler.postDelayed retry and no pending identity slot; P0/CrossPlatform have one replaceable pending retry Runnable with identity checks. Track with F07/F46/F51, do not create another retry scheduler.
- Remaining P0 contract intents are now mapped in §4.18.5 and §4.19.4; do not re-open the 12-test inventory from scratch.
- Next task: continue U39 endpoint provenance and U28 recovery worker atomic snapshot design; then rebase PR19 path rows to current integration baseline. 


## 12. New checkpoint — U39/U28 provenance test plan (2026-12-25)

- Latest ledger: §4.20, commit f01122db3bac3d7e45fa19da4c67153009d848f8, blob dd5a4657644f8d14a68b7b9fc50fa6fc612c882b.
- Current tests already assert that a genuinely newer IP/port change invalidates the previous verified route; preserve this behavior. U39 is specifically about an older ingress observation whose Handler completes later, not about preventing all endpoint changes.
- Current record_peer() uses Handler completion time and single row per receiver_scope/peer_id; old delayed chat.message can overwrite a newer verified route and reset it to suspect.
- Capture observed_at at UDP recvfrom before Dispatcher submit; propagate through BoundedPacketDispatcher to record_peer/complete_peer_challenge. Compare observation/evidence order, not Handler completion/SQL commit order.
- U28 worker currently does due Peer IDs, known Peer snapshot, then pending row endpoint as separate DB reads; fragment due can be selected by historical last_endpoint but pending loader JOINs current lan_peers endpoint without active/lease filter.
- Next: build current test coverage matrix around U39-A/B/D and U28 atomic snapshot; then update PR19 173-file path rows. Do not change code.


## 13. New checkpoint — U39/U28 current-test coverage refined (2026-12-25)

- Latest ledger: §4.20.7, commit 8001cbdebac70644bfcfdf5a268f56cf3cce5de8, blob 8b7ab2e46e2b664908b9acb2287c509841bdbd59.
- Existing tests already protect intended newer route change: test_same_endpoint_hello_keeps_verified_status_but_route_change_invalidates_it; test_unverified_same_endpoint_hello_cannot_extend_verified_peer_lease; test_ack_route_requires_active_peer_and_rejects_changed_suspect_endpoint. Preserve these semantics.
- test_python_peer_endpoint_change_bypasses_stale_retry_backoff proves a new verified endpoint can bypass old retry deadline.
- test_python_broadcast_fragment_target_retries_without_active_peer_lease proves ACK-driven fragment loader uses target.last_endpoint when no active lease, then prefers new active route. Preserve this behavior.
- Missing tests: delayed old chat.message Handler after newer active peer.ack (U39-A/B/D); due scan A active then route B suspect before known/pending reads; worker must not send B. Current ACK-driven fragment helper has safe last_endpoint policy, but due-scan worker path through _resume_pending_v2_for_peer/load_pending_outgoing_for_peer can bypass it.
- Next: trace exact Dispatcher submit metadata and Worker scheduling to define timestamp propagation + atomic snapshot helper boundaries; then PR19 path rows.


## 14. New checkpoint — Ingress metadata and U28 send authorization (2026-12-25)

- Latest ledger: §4.21, commit 624fb6d72100a829939f12dfb20eee75248aab4a, blob 277d5f8614a32fc13861867cc0e2ec0c46bb295e.
- BoundedPacketDispatcher currently queues only (envelope,sock,addr); all three Python UDP listener callsites can capture ingress time immediately after recvfrom and pass optional metadata without modifying authenticated packet JSON/HMAC.
- Existing Dispatcher tests use three-argument handlers; keep backward compatibility for submit() without metadata or use an explicit metadata-aware handler option.
- U28 is now confirmed as a send authorization gap: mark_outgoing_attempt checks Outbox state/backoff only, not Peer route status/lease/endpoint/version; load_pending_outgoing_for_peer has no active lease filter. A suspect current endpoint can reach sendto after stale due scan.
- Preserve load_outgoing_fragment_targets_for_peer's active-lease-or-last_endpoint behavior and its existing test; the problem is generic due-worker _resume_pending_v2_for_peer path bypassing that helper.
- Proposed narrow contract: atomic PeerRecoverySnapshot + route_version compare-and-authorize at attempt admission; distinguish CURRENT_VERIFIED_ROUTE from LAST_SUCCESSFUL_ENDPOINT. No long DB transaction across sendto, no 1s poller.
- Next: PR19 row-by-row currentization, then final consolidated absorption dependency list and user review. No runtime changes.


## 15. New checkpoint — PR19 173-path currentization complete (2026-12-25)

- Latest ledger: §5.1.3–§5.1.4, commit fd3edf602ab9b54cff4b3ecdee9ed21663021da7, blob 94630608a04d493b24534d2de48af15a1723c841.
- PR #19 rechecked live: OPEN / DRAFT / UNMERGED; source 4331df0185300fc3ccc3e00cb03c8de0e6f03a29; base dfd5f6a4bde551a13501f26799266277e4870f7a; compare against runtime 69a035fa is diverged, source +1407 / integration +773, merge-base 3f48995e857212dd42b94063f9e2e398511f8161, 173 changed paths.
- Old production PR19 ledger remains unchanged and retains 173/173 file inventory. Integration cumulative ledger now has 30-path currentization (§5.1.2) plus semantic row overrides for key rows in §5.1.3–§5.1.4. Do not treat old disposition counts as current.
- D1 rows 20/62 implemented/current equivalent; D2 31/77 partial; D3 26/71 partial; R5 receive coordinator has a selective performance candidate; S2 structure superseded but U10 semantics still broken; P10 rows need the explicit F/U corrections; P6 Python runtime remains missing in current integration.
- PR19 path statuses are now currentized; no merge/absorption performed.
- Next: reconcile final Feature Absorption Ledger F01–F51 with current evidence index and ordered batch gates; prepare one consolidated review package for user approval. No runtime changes.


## 16. New checkpoint — final feature/evidence/batch reconciliation (2026-12-25)

- Latest cumulative ledger: commit 3c7163175667a24469cd46bca6dc4a63d6d12b7c, blob 4c1b28cf2149f40ac8b947a4084b96abb0f48ae5; sections F01–F52, G-M19, evidence index and batch order reconciled.
- F52/U40: current server2 and CrossPlatform Stage0 both keep UDP ingress READY through retry sleep; readiness must clear immediately while process liveness remains true.
- P0 final head 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648 Run 47493794802: 6 checks success, validate-python failed, Android build skipped. Do not describe P0 final branch as green or Java-build verified.
- CrossPlatform source-equivalent SHA da36a6bf371ea9db638de4d018b9bed48cb891fe: 10 successful, 1 skipped (Android Build); candidate Java runtime is not validated by that Android Build.
- Current integration runtime baseline 69a035faad62d96dd06499d46d29d7de0b2d80d0: 10/10 checks success, including build and E4 dual-AVD tests. All later commits are docs-only.
- PR19 remains Draft/Open/Unmerged, 173 paths. Old production 173/173 inventory untouched; integration cumulative ledger has currentization and semantic overrides.
- Next: final audit consistency check (all 44 branches/173 PR paths/F52/gap/test evidence references), then prepare concise user review summary and wait for explicit approval before any absorption. No code changes.


## 17. Explicit completeness status — do not restart or overclaim (2026-12-25)

- Current remote branch inventory: 44; cumulative ledger §10 has 44 branch rows. All 44 have relationship snapshot and initial disposition. This is inventory/lineage registration, not proof that all 44 unique commit/file deltas have been audited.
- Detailed final-tree/unique-increment audits completed and checkpointed: P0 Primary Listener (146 commits/17 net paths); R-Discovery (8 commits/7 paths); Fragment Build Observability (16 commits/4 paths); Build Identity/Header Safety lineage (Header predecessor +45 commits to RS/CH final, 21-path + 7-path delta); Rescue2 Fragment Diagnostics (29 commits/11 paths); ZL03 Batch A parallel branch (180/584 vs current, 34 paths). See ledger §10.2.1–§10.2.8 and F48–F64.
- P0 is no whole-branch merge; F48–F51 are P0-only selective fixes. R-Discovery semantics/tests are represented by CrossPlatform candidate, not current integration. Fragment timing is selective; WakeLock deferred. Build Identity/package/header tools have F54–F56 blockers; ADB batch F57 is separate and blocked by token/ZIP security.
- Rescue2 diagnostics runtime events and rejection callbacks are already present in current integration; all five new test files are exact-Blob identical in current integration, and the two diagnostic reason tests moved to `test_lan_p2p_fragment_diagnostics.py`; no runtime/test absorption. Current synchronous per-fragment logging has privacy/latency review F59/G-M24.
- Remaining branch/PR work: PR #21 audit complete, F61 test-only candidate awaiting user approval and G-M26 minor hardening; ZL03 Batch A audit complete with F60 one test-only candidate; Stage0 F62–F64 candidate runtime/test work remains: proxy mode, shared DB, long fragments in the combined topology, rescue2 reverse send in that topology, and graceful shutdown/drain for all services; and PR19 173-row current Blob/disposition currentization.
- PR19: 173/173 path names are inventoried; currentization has mapped 30 changed paths and key semantic overrides, but is not a fresh source/blob/disposition review of every row.
- Corrected ZL03 row 19: head 5cadabf54fd4 is already an ancestor of integration 69a035fa; PR17 original 45-file delta is already in mainline; no merge action. A/B/D retain semantic/test review; C is not absorbed.
- Current total status: 44/44 inventory/relationship/initial disposition complete; 6 focused branch-line audits complete with selective candidates/blockers; overall unique-delta audit and PR19 currentization remain in progress; no absorption authorized or executed.
- Latest cumulative ledger: commit bc5720fc72bfe5837e7fe3545dc3e292f24f5c47; blob d1cb2e61f3d3f10090df637195c0dffd47d13634.
- Next work starts at Stage0 three-service E2E gap closure and PR19 173-row currentization, not from a fresh branch scan. No code changes, no merge, no absorption.

## 18. P0 Primary parallel-branch audit completed and corrected (2026-12-25)

- P0 branch `fix/p0-ts-net-01-primary-ingress-lease-20261203` HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`; merge-base with current integration and CrossPlatform is `74cce04635644a6e783254684bf1a93cfd835304`; 146 branch-only commits, 1262 integration-only, 17 net changed files. CrossPlatform has 1896 branch-only commits vs P0; branches are parallel, no ancestry.
- P0 runtime review is complete at the final-tree/17-file scope. Do not call it fully superseded by CrossPlatform: PathSet/AdmissionPolicy prefer CrossPlatform, F46/F47/F07 have CrossPlatform equivalents, but P0-only valid fixes F48-F51 are not in CrossPlatform/current integration.
- F48 P0 wakes an absent Primary Listener on stable complete PathPlan + hotspot event; current/CrossPlatform do not.
- F49 P0 removes the incorrect HTTP report failure -> local UDP Listener restart coupling; current/CrossPlatform still contain it.
- F50 P0 acquires MulticastLock only after socket publication and exact current ingress Context/Lease/Owner/Generation validation; current/CrossPlatform acquire too early.
- F51 P0 snapshots external stop intent before self-revoke; current/CrossPlatform revoke first and therefore suppress ordinary failure accounting.
- P0 final CI Run 47493794802: 6 checks success, validate-python failed (629 tests, 4 failures, 1 skipped), Android Build skipped. All 12 P0 static TrackingService contract tests passed. P0_1 three service subcases timed out before the endpoint assertion; P0_4 rescue2 explicitly failed because its test TimeNamespace stub omitted strftime. P0_1 expected old Handler to overwrite newer HELLO, which is the wrong assertion direction; invert it for U39. P0_2 expected ready=true during receive backoff; invert to alive=true/ready=false for U40/F52. P0_3 old socket outbound send remains a policy candidate, not an approved behavior. P0_4 durable Inbox persistence after Listener rebind is valid test-only intent but needs harness fix and dynamic source ports.
- P0 Python chat.ack route guard test and fragment ACK continuation test are already present in current integration; fragment continuation has evolved to WindowBuilder/PayloadCache/Path-B exact-byte fallback, so do not import P0 old method.
- Latest cumulative ledger update: commit 80fdaecb5250f1c15f31f8ad2c565e5701fb132d; blob 39aa2909aaa2e8ec4c7ed8433810fc21ade2700e.
- No runtime code changed, no PR merged, no build triggered by this documentation update.

### Next audit starting point
Continue from §10.2 remaining list:
1. Finish R-Discovery branch 8 unique commits: verify commit/file delta and each test/behavior against current Path/DispatchContext, then record final disposition.
2. Audit Fragment Build Observability 16 commits/4 files and its energy evidence boundary.
3. Audit RS/CH Build Identity + Header Safety branches as separate candidate pair.
4. Audit Rescue2 Fragment Diagnostics test assets one by one, including dynamic ports, queue/backpressure, restart and privacy boundaries.
5. Audit ZL03 Batch A unique test candidate and PR #21 final review.
6. Finish PR19 173-row current Blob/status currentization.
7. Stage0 E2E remaining scenarios: proxy/shared DB/long fragments/rescue2 reverse send/all-service graceful drain.
Each item must be checkpointed in this resume file and cumulative ledger immediately after completion. Do not rescan all 44 branches; do not start absorption without explicit user approval.

## 19. R-Discovery parallel branch audit completed (2026-12-25)

- Branch `test/r-discovery-resource-characterization-20261210` final HEAD `9ad1fa201d3cc84f9fd093b0b346d1fe80ee52d7`; 8 unique commits vs Unified Repair `81404edc...` (merge-base `84bb5b17...`), 7 net changed paths; 210 branch-only / 773 integration-only vs current integration (merge-base `3f48995e...`).
- 8 unique commits: 42ab0c9 exact snapshot fingerprint; b491c57 tests; 0a825a4/e29b195/619815c docs; 2cb9842 predicate tests; 9b001fb snapshot-only rebind; 9ad1fa2 tests.
- Runtime changes: use Path Snapshot fingerprint rather than transport digest for primary Listener Lease; rebuild Listener resource on Snapshot-only change while Path Generation remains current.
- CrossPlatform has evolved equivalent methods in LanChatListenerPathPlan (`primaryListenerFingerprint`, `primaryListenerSnapshotIsStale`, `primaryListenerPathDiffersFromPlan`) and TrackingService actively calls them. CrossPlatform PathPlan SHA 0da63fc5; TrackingService 8aeaad3e. CrossPlatform PathPlan tests 16 include all R-Discovery's 10 test intents plus expanded cases.
- Current integration does not yet have these helpers or TrackingService decisions; F03/F04 remain gaps. Therefore R branch is not production absorbed, but its unique behavior/tests are represented by CrossPlatform candidate.
- PR #8 closed/unmerged. Final R-Discovery HEAD and its two key fix commits have no Check Runs. Earlier ancestor 6389c6c4 Run #3030 8/8 is not final-head evidence (final head is 12 commits later). CrossPlatform equivalent SHA da36a6bf has 10 success/1 skipped (Android Build).
- Final disposition: `PARALLEL_AUDIT_COMPLETE / NO_DIRECT_ABSORPTION`; runtime `REIMPLEMENTED_IN_CROSSPLATFORM_CANDIDATE`; tests `COVERED_BY_CROSSPLATFORM_CANDIDATE`.
- Latest cumulative ledger commit: 6fac9619a617b0493c4e8daac817335db4b2c1d8; blob 3afcdcbfe31954067646d9e9ad409214da08f8d1.
- No runtime changes, no merge, no build triggered.

### Next audit
Continue with `test/fragment-build-observability-20261222` (16 unique commits / 4 files): inspect final source diff, determine whether timing instrumentation is behavior-neutral, whether WakeLock changes affect idle energy or lock lifetime, compare to current/CrossPlatform and CI evidence, then checkpoint. After that: RS/CH Build Identity/Header Safety, Rescue2 diagnostics test assets, ZL03 Batch A/PR21, PR19 173-row currentization, Stage0 E2E missing scenarios.

## 20. Fragment Build Observability branch audit completed (2026-12-25)

- Branch `test/fragment-build-observability-20261222` HEAD `0acdc263e3cab423dc3a4400c909a5f868e33bf6`; 16 commits / 4 net changed paths vs CrossPlatform, merge-base `6bd346eb9cbd642e920212b5c62a048d19ce18f4`.
- Final HEAD Run 51036379229 is 10/10 success, including Android Build and Armbian package. The workflow diff only enables CI for this experiment branch; do not absorb its branch-specific filter.
- Candidate adds `LanChatBuildWakeLockGuard` (3e4aa30c), TrackingService timing/WakeLock wrapper (cdcee2df), and 12 tests (c7b85324). Guard uses an independent partial WakeLock with 60s timeout and finally release; fake-lock tests cover success/failure/concurrency/timeout.
- Critical energy finding: `sendLocalUdpMessage()` invokes fragment packet construction for every outgoing message preflight, so the candidate obtains WakeLock even when the message is a single fragment. It also acquires on oversize prebuild and ACK-window continuation. No real API21/30/35, Doze, battery or latency benefit evidence exists.
- Diagnostic mismatch: power snapshot `cpuWakeLockHeld` reads the TrackingService member WakeLock, not the local per-build guard lock; current timing logs cannot prove this candidate lock is held. `sleepApproxMs` is elapsedRealtime-uptime (device deep-sleep approximation), not thread sleep; `awakeNonCurrentThreadMs` is also approximate.
- Current integration has no Guard/timing helpers and uses PayloadCache + WindowBuilder, unlike the candidate's repeated full packet construction. Do not copy TrackingService method or replace the file. Timing diagnostics are selective candidate after adapting to current architecture; WakeLock runtime remains deferred pending measured benefit.
- Latest cumulative ledger commit: bc931d0234af474463e8b37b4023d7fa84441ee5; blob 76eada9ee511a7e997b974594786cf342db2f482.
- No runtime changes, no merge, no build triggered by documentation update.

### Next audit
Continue with `fix/rs-ch-minimal-packages-20261213` and `fix/source-identity-header-safety-20261213` as a separate Build Identity/package provenance workstream. Verify exact branch ancestry, final source/manifest/runtime dependency closure, dirty-build policy, header tool behavior and CI; do not combine with Stage0 runtime or Diagnostic Bundle.

## 21. Build Identity / minimal package / Header Tool workline audited (2026-12-25)

- `fix/source-identity-header-safety-20261213` HEAD 6a927db839ac is an ancestor of `fix/rs-ch-minimal-packages-20261213` HEAD 6e5284898c76 by 45 commits; treat as one lineage, not two merge candidates.
- Header predecessor vs CrossPlatform: 69 ahead/611 behind, merge-base 909f454d, 21 changed paths. RS final vs CrossPlatform: 114 ahead/611 behind, same merge-base, 24 changed paths. Current integration comparisons: Header 865/839, RS 910/839; no direct merge.
- Header/Identity predecessor Run 49085054851: 10/10 including Android Build. RS final Run 49317220470: 10 executed checks success, Android Build skipped; final 45 commits did not change Android source paths, so predecessor Android build validates unchanged Android tree but is not final SHA Android evidence.
- Android BuildInfo identity fields and Python SV/RS/CH identity reader/generator are selective candidates. Current Gradle already has diagnostics toggle and slim release build; do not re-add it. CONFIG_FINGERPRINT covers only appId/minSdk/targetSdk/diagnostics/protocol subset.
- Runtime `build_identity.py` verifies only component source hash, not shared `lan_p2p_core.py`/`lan_p2p_network_paths.py`; package manifest hashes are not enforced at runtime. Generator and package builders follow symlinked source/output paths. F54.
- Minimal SV/RS/CH packages have exact file lists, deterministic ZIP, checksums, README, and isolated startup/health/identity/shutdown tests. No real peer message/ACK or DB integrity test; Armbian internal SHA256SUMS omits manifest/README. F55.
- Current integration `unify_headers.py` defaults to writing all configured files and restores by basename; candidate improves default read-only, explicit apply, per-file manifest and exact path restore. But `.header_backup` symlink root can escape repository, and mid-batch write failure does not rollback earlier files. 12 tests miss both. F56.
- RS final branch also adds 26-test ADB batch console (not required for package). It uses bounded concurrency and explicit confirmations, but `download_and_install_apk` sends Bearer token whenever URL contains substring 'github', not host-validated; downloads/ZIP expansion have no byte/file caps. Do not absorb until security fixes and separate user approval. F57.
- Latest cumulative ledger commit: 0d1e8b97e899033903204f7dca3a061026239c06; blob 804dddbaa8bc1542d08eb3c607df912383d3370a.
- No runtime changes, no merge, no build triggered by this documentation update.

### Next audit
Rescue2 Fragment Diagnostics completed in §10.2.5; continue with `test/zl03-batch-a-20261223` and its changed-verified-endpoint bypass-cooldown test, then PR #21 final review. Keep the F58 test-only gaps and F59 logging privacy/latency risk in the ledger.

## 22. Rescue2 Fragment Diagnostics branch audit completed (2026-12-25)

- Branch `test/rescue2-fragment-diagnostics-20261222` HEAD `a9f2658d8d97df2260a9ef65907be15e0d91f212`; 29 branch-only / 606 integration-only, merge-base `9d2a27c068e888d2a39b80596b9c784640a17e1e`, 11 paths. PR #16 closed/unmerged.
- Final HEAD Run 51054382293 conclusion success: 7 checks success, Android Build skipped.
- The 23 fragment/ACK/reassembly diagnostic event names, `chat_fragment_rejection_reason`, diagnostic callback, and rotating logger are already in current integration `rescue2.py`/`lan_p2p_core.py`; no runtime absorption and no whole-file replacement.
- Current tests include exact same five test-file Blob SHAs as the branch, plus current listener integration and dedicated diagnostic-reason tests. All branch test assets are already present; no test-only absorption remains.
- The five new test files are exact Blob matches in current integration (fault injection, real UDP, receiver process restart, queue overflow, dispatcher restart): all 9 test methods already run from current mainline. Two diagnostic reason tests were moved to `tests/test_lan_p2p_fragment_diagnostics.py`; the old preflight assertion was superseded. No test-only absorption remains.
- Candidate diagnostics are synchronous RotatingFileHandler writes before some ACKs; bounded 4 MiB × 4 but no per-fragment latency/redaction test. Peer ID, message ID, source IP/port, fragment index are not redacted. Track F59/G-M24; do not log body; any export needs redaction/consent.
- Latest cumulative ledger commit: bc5720fc72bfe5837e7fe3545dc3e292f24f5c47; blob d1cb2e61f3d3f10090df637195c0dffd47d13634.
- No runtime changes, no merge, no build triggered by documentation update.

### Next audit
ZL03 Batch A completed in §10.2.6; runtime/tests/docs are superseded by current integration/production authority, with only F60 ACK-before-reservation Store race test retained. PR #21 completed in §10.2.7; F61 is a test-only candidate awaiting user approval. Continue with Stage0 E2E gap review, then PR19 173-row currentization.

## 23. ZL03 Batch A branch audit completed (2026-12-25)

- Branch `test/zl03-batch-a-20261223` HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`; vs current integration 180 ahead/584 behind, merge-base `6d48010604b84ab0e2e235f703e82c1efdaed69c`, 34 paths. Vs `integration/zl03-a-d-20261223`: 51 ahead/70 behind, merge-base `99b4010e7b07d2082f4c24118481275a160a815b`, 16 paths. Parallel branch, no PR.
- Run 51261595705: 8/8 checks success including Android Build.
- Current integration contains evolved versions of all seven runtime classes; TargetBuildAdmission caller receives only current binding/fresh verified route candidates, and send path revalidates RouteBinding/Lease. Changed verified endpoint bypass is already tested by current `LanChatRetryPolicyTest.targetBuildAdmissionMirrorsTransactionalRetryRules`.
- Current `TrackingServiceLanFallbackIntegrationTest` has 13 tests vs branch 5; current NetworkCallback rollback tests match; current Protocol Admission 6 vs 4; Fragments 7 vs 5; RetryPolicy 9 vs 7; Store Persistence 43 vs 37. Current Python tests supersede branch's old UI preflight semantics and ingress contract.
- One branch-only Store test remains: `ackBetweenBuildAdmissionAndAttemptReservationRejectsNewDispatch`; current tests cover ACK before send and ACK after reservation, but not the exact interval. Retain F60 test-only, not runtime.
- All 17 doc paths are present in production authoritative branch at same or newer revisions. Some are exact same blobs (experience/issue/evidence standards, ZL-05B review, selected knowledge docs); others are newer in production (governance master/register/roadmap/asset/events, source audit coverage, branch lifecycle, ZTE register, ZL03 resource audit, knowledge design/failure/rejected/test patterns). No docs absorption.
- Final disposition: no cherry-pick/merge/whole-file replacement; F60 only selective test candidate. No runtime change or CI triggered by this docs update.
- Latest cumulative ledger: commit 529f9dbffc7c4f430b71891d8e8fcaff377191ec; blob 2253b2605517d5c07b79aa19b8e0a2028a420246.

### Next audit
PR #21 completed in §10.2.7: keep only the 899-byte chat.fragment test delta, omit branch-specific workflow filter, and add G-M26 no-ACK/no-Inbox assertion before absorption. Next close Stage0 E2E scenario gaps (proxy/shared DB/long fragments/rescue2 reverse send/all-service graceful drain), then finish PR19 173-row currentization.

## 24. PR #21 exact 899-byte chat.fragment regression audit completed (2026-12-25)

- PR #21 head `bed89f22bcc81a6adc2afbd64d3766f8c92dd866`, base snapshot `69a035faad62d96dd06499d46d29d7de0b2d80d0`; Open, non-Draft, unmerged, mergeable=true. Run 51759581004: 10/10 checks success including build, Python, simulators, E4 dual-AVD and process/SQLite isolation.
- Current integration is 81 commits ahead of PR base, but the only 3 changed paths since 69a are docs; no runtime/workflow/test files changed. PR patch applies cleanly to current test file.
- PR adds valid 899-byte `chat.fragment` with 300-byte payload, expects fragment ACK + final ACK, then sends same-size invalid-HMAC fragment and checks rejection plus listener recovery. Current already covers 899-byte `chat.message`; PR fills the fragment-type gap. 899 is a specific wire-size regression, not MAX_DATAGRAM_BYTES (1200).
- Minor G-M26: invalid HMAC packet reuses the valid fragment message_id and test does not explicitly assert no ACK/no new Inbox row. Strengthen with same-length unique invalid ID, no ACK, no Inbox row, then post-reject valid packet succeeds.
- Exclude `.github/workflows/build.yml` branch-specific trigger addition. Selective test-only candidate F61 awaits user approval; no merge or code changes.
- Latest cumulative ledger commit: ce681ebc1859f192f664b30a4d386384f4c1c70e; blob bc19be00604b91f5ec6ab3f4682e447ba0299096.
- No runtime changes, no merge, no build triggered by this docs update.

### Next audit
Continue with Stage0 three-service E2E missing scenarios and then PR19 173-row current-baseline currentization. Do not rescan completed branch lineages.

## 25. Stage0 three-service E2E and lifecycle gap audit (2026-12-25)

- CrossPlatform Stage0 test assets are not in current integration: `tests/test_stage0_listener_isolation.py` (6 tests), `tests/test_lan_p2p_recovery_scan.py` (22), `tests/test_server2_posix_shutdown_lifecycle.py` (2), `tests/test_server2_windows_lifecycle.py` (1). Source-equivalent SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe` passed 10 checks, 1 skipped (Android Build); final CrossPlatform HEAD has 8 docs-only commits after it.
- Current mainline has pairwise process/UDP coverage and 378-fragment/restart tests, but no single test running server2.py + chat.py + rescue2.py simultaneously with isolated ports/DBs. Current pairwise test covers rescue2→chat, chat→server2, server2→rescue2; the Stage0 combined test covers chat/server2→other peers, sender/receiver restart and fixed-recipient offline recovery.
- Stage0 combined E2E runs chat.py standalone, uses separate DBs and short messages; does not combine proxy startup/forwarding, shared production DB (server2/rescue2 both default to chat_dedup.sqlite3), 378/517-fragment payload, rescue2-originated send, or graceful shutdown of all three services. Current tests cover long fragments and rescue2 reverse send separately, not in the combined process topology.
- Current chat/server2/rescue2 still have 1.0s polling/wait and no service Stop Event; candidate Stage0 adds event/deadline-driven recovery, Stop Event/signal handling and DF_* port/DB/log overrides. F63 is high priority; preserve U28 endpoint provenance guard before enabling recovery sends.
- Lifecycle tests only exercise server2. No chat/rescue graceful stop, active HTTP drain, health server close or executor shutdown proof. Windows test uses fixed ports 18080/18081/8887/8888; POSIX/Stage0 free-port helpers close reservation before child bind. Track F64/G-M29.
- Latest cumulative ledger commit: bc5720fc72bfe5837e7fe3545dc3e292f24f5c47; blob d1cb2e61f3d3f10090df637195c0dffd47d13634.
- No runtime changes, no merge, no build triggered by docs update.

### Next audit
Continue with PR19 173-row current-baseline currentization. Do not restart completed branch lineages; use F62–F64 as candidate gates, not approval to absorb Stage0 wholesale.


## 26. 2026-12-26 对话恢复后的唯一接续点（防重复）

### 已核对来源
- 完整阅读 `tempfs/rz/1217/4029/1226/c1.log`–`c8.log`，并回看 `1225` 与 `zte18-22` 原始日志分析。
- 当前 production 权威综合入口：`docs/PROJECT_RECONCILIATION_2026-12-26.md`。
- 本累计台账基线仍是 integration runtime `69a035faad62d96dd06499d46d29d7de0b2d80d0`；当前 integration docs HEAD `9ba7d19f52e2fa43b497c018e5a9842ed198a073`。

### 明确不重复
- 不重做 P19 三项、NSP-01/02、ZL-03 A/B/D、ZL-04 B1–B4/B3.1-C、BATCH-AVD-01。
- 不重做 PR20 receive continuity tests（已合并，post-merge CI 10/10）。
- 不重复搬运 Rescue2 diagnostics runtime 或五个已相同的测试文件。
- 不重新索要/从头分析 ZTE 日志；原始日志已在 tempfs，#4029 Android prebuild escape 与 899-byte authentication observations 已有统计。
- 不重新扫描 44 个分支谱系；仅处理 §10.2/§10.3 标明的未审增量。

### 当前状态
- 44/44 分支盘点和谱系登记完成；六组独有增量专题审计完成，另 PR21 PR-level review 完成；其余独有增量仍待审。
- PR19 173-path inventory 完成，但最新主线逐行 currentization 未完成。
- #4029：Android 发送侧重复构建逃逸确认；现场规模 red/green、安装 APK SHA、逐包关联未完成，P0 不关闭。
- Rescue2：8 次 authentication_failed + 5 次未分类 ValueError；PR20 已合并测试，PR21 仍 Open/Unmerged 测试候选；根因未确认。
- Stage0：F62–F64 组合场景未补；WS-ARCH PAUSED / Stage0 NOT EXIT。

### 下一项工作
先完成 #4029 证据矩阵与 known-bad red / corrected green 设计，不改 runtime。复用已存日志；将安装 APK SHA、消息 ID、378-fragment 时间线、Rescue2 逐包认证字段关联到同一证据链。完成后进入 Rescue2 同包认证对照。所有新测试/实现须整批完成后一次提交，CI 跟踪到全部 Jobs 终态。


## 27. 2026-12-26 分支收敛方法确认与接续点

### 已确认的长期方法
- 采用谱系优先审计：先核实 ancestry、merge-base、继承完整性和相邻分支关系，再看独有增量，避免重复分析继承代码。
- 采用小到大渐进收敛：先小型、独立、低耦合、可独立验证的分支，再逐步推进更完整、更大型、高集成度分支。
- 依赖和风险可以改变默认顺序；不得为了规模小而跳过必要基础依赖。
- 继承关系不等于质量证明或合并批准；每项增量必须选择性处置并保留证据。
- 重要耗时工作、结论、否决理由、SHA、测试/CI终态、唯一下一接续点必须进入项目文档。

### 规则文档
- Production 权威规则：`docs/BRANCH_LINEAGE_FIRST_CONVERGENCE.md`。
- Production 全局入口：`docs/GOVERNANCE_MASTER.md` §3.121；综合状态：`docs/PROJECT_RECONCILIATION_2026-12-26.md` §9。

### 唯一下一接续点
利用已有 44 分支清点、HEAD/谱系快照和已完成专题审计，整理可执行的“分支继承关系图 + 独有增量规模 + 依赖关系 + 小到大吸收顺序”。先复用已有数据，只有谱系或增量信息不足以排序时才补查。不得重新扫描全部 44 分支，不得重做已完成专题，不得把规则确认误报为吸收授权。

### 当前未完成边界
- 44/44 分支 HEAD、谱系和初步 disposition 登记是已完成快照，不等于所有分支增量审计完成。
- 继承关系图和实际吸收顺序尚未整理完成。
- 本记录没有批准合并 PR、修改 runtime 或同步生产代码。


## 28. 2026-12-26 分支谱系图与渐进收敛路线（第一版）

- 新建路线图：`docs/repair-reviews/DEVICE_FINDER_BRANCH_CONVERGENCE_MAP_20261226.md`。
- 已整理 INIT-04/Stage0、Primary Snapshot/Multipath、B01/Startup、Build Identity 四条继承链；区分 P0 Primary Listener、R-Discovery、ZL03 Batch A-D、PR21 等平行/独立候选。
- 远端分支列表刷新为 44 项；当前 integration HEAD 为 `68d0de93265748a88fccc4115b5e37dd9c18fb68`，代码审计基线仍为 `69a035faad62d96dd06499d46d29d7de0b2d80d0`（后续为 docs-only）。本轮未对 44 个分支全部重算 compare，路线图明确标注此限制。
- 推荐顺序：先小型独立测试/功能增量（F60、F61 分开处理），再 P0 F48-F51 独有 Listener 增量，再逐步推进 B01/Startup、Primary Snapshot/Multipath、Fragment ACK/Retry，最后处理 Cross-Platform/Stage0 大型集成增量与 Python Recovery/Endpoint Authority；Build Identity、Header Tool、Diagnostic Bundle 独立排后。
- **下一接续点**：只审查 P0 F48-F51 的最小独有增量与 Path Plan/Primary Admission/Listener Lease 前置依赖；不重审 P0 146 个提交或 Cross-Platform 1407 个提交，不重做已完成批次。F60/F61 仍为独立 test-only 候选，不自动吸收。
- 此路线图是审查和批次排序，不是合并/运行时代码修改授权。


## 29. 2026-12-26 P0 Primary Listener 独有增量切分

- 专题切分文档：`docs/repair-reviews/P0_PRIMARY_LISTENER_SELECTIVE_ABSORPTION_PLAN_20261226.md`。
- 已对照 Integration/P0/Cross-Platform 的 TrackingService Blob：Integration `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`；P0 `42b94d5f778d8e567b11dfa28399823b935f502e`；Cross-Platform `8aeaad3e948101b33b96a433397d3ed4d30f9d61`。
- P0 不是 Cross-Platform 的祖先，不能整分支合并。F48-F51 逐项切片；F46/F47 为 P0 与 Cross-Platform 都有的前置恢复语义，F07 是单一 retry scheduler 约束。
- 推荐小到大顺序：F49（HTTP/report 与 LAN Listener 解耦）→ F50（MulticastLock acquire 时点）→ F51（cleanup 前 stop-intent snapshot + exact Owner/Generation 保护）→ F46/F47/F07（启动失败/预启动 handoff/retry 闭环）→ F48（完整 PathPlan 后事件唤醒缺失 Primary）。F48 依赖 F02 complete PathPlan/Admission；F51 是可信 retry budget 的前置。
- 当前只完成源码差异与测试契约切分；没有修改 runtime/tests、没有 cherry-pick、没有吸收授权。
- **唯一下一接续点**：从 F49 最小 slice 开始做当前 integration 适配设计/测试审查；先定位 sendReport failure 分支和相关 Listener admission test，形成精确改动清单，等待用户批准后才实现。不得重审 P0 146 commits 或 Cross-Platform 1407 commits。


## 30. 2026-12-26 P0 F49 当前 Integration 适配审查（READ-ONLY）

### 基线与核对对象
- 当前恢复入口 Blob：`c9c9bec2674ede8fffaa434b046014ad886cbeb9`。
- Integration `app/src/main/java/com/example/devicefinder/TrackingService.java` Blob：`9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`。
- 当前已核对的测试：`app/src/test/java/com/example/devicefinder/TrackingServiceLanFallbackIntegrationTest.java` Blob：`cd8c8a2000c4a51bdcdccd6c19dcb2b08c3f2a6a`。
- 本轮只读；未改 runtime/tests、未提交代码、未触发 CI、未合并 PR。

### F49 精确定位
- `TrackingService.sendReport(boolean, boolean, String)` 位于 TrackingService.java 约 5338 行。
- report worker 完成 HTTP 处理并执行资源释放、`reportInFlight=false`、正常上报重排后，在 worker 尾部区分 success/failure。
- success 分支：回收已确认 command ACK、清零 `consecutiveFailures`、更新 last-success 时间，并在 Service 未销毁时 `fetchRemoteConfig()`。
- failure 分支当前为：仅在 `overrideUrl == null` 时递增 `consecutiveFailures`；当计数达到 1 且 Service 未销毁时，先调用 `triggerRescueListener()`，再调用 `fetchRemoteConfig()`。
- 因此 F49 最小差异就是删除 failure 分支中的 `triggerRescueListener()` 调用；保留 `consecutiveFailures` 递增条件、`fetchRemoteConfig()`、report queue、`reportInFlight` 释放、`scheduleNextReport()`、过载退避和所有 overrideUrl 语义。
- 不应删除/改动 NetworkCallback、Hotspot、PathPlan、Service startup、Heartbeat 等其他拥有独立因果关系的 Listener admission 入口。当前源文件中这些入口仍独立存在。

### 当前测试覆盖观察
- `TrackingServiceLanFallbackIntegrationTest` 有 13 个测试，覆盖真实 Service 发送入口、Path A→B fallback、Outbox/ACK/窗口推进和 retry wake；它不覆盖 HTTP/report failure 对 Primary admission 的副作用。
- 本轮尚未确认一个现有测试可直接、确定性地驱动 sendReport 的 HTTP 失败并观察远程配置拉取及 Listener admission。因此不能把现有 LAN fallback 测试误报为 F49 回归覆盖。
- 新测试应隔离真实 Service startup Listener，使用本地可控 HTTP endpoint 触发非 200/连接失败，并验证失败后没有新增 Primary admission；同时验证 remote-config fetch 仍发生、report retry/requeue 语义保持。需避免把 startup admission 或 Network/Hotspot 事件造成的 Listener 启动误判为 report failure 的副作用。
- Network/Hotspot/Path 事件触发 Listener 的现有行为应作为保留回归项；测试应验证这些事件仍可独立 admission，而不是通过删除所有 `triggerRescueListener()` 调用来达到单测通过。

### F49 适配结论与边界
- F49 与当前 Integration 的适配边界清晰，属于低耦合的单调用删除；不需要复制 P0/Cross-Platform 的 TrackingService 文件，也不应借机重构 report pipeline。
- 预计 runtime 改动仅 1 处；测试改动应围绕 report failure 的因果隔离和既有 retry/config 行为，不引入新的 Listener scheduler、轮询或额外 timer。
- **状态：`REVIEWED / READY_FOR_IMPLEMENTATION_APPROVAL`，不是已吸收。**
- 尚未获得本 slice 的 runtime/test 修改授权；不得开始代码修改、提交或合并。

### 唯一下一接续点
等待用户明确批准 F49 实现。获批后，在 Integration 当前最新 HEAD 上完成一个完整批次：最小 runtime 删除 + 确定性 report-failure 回归测试 + 必要的 Network/Hotspot admission 保留测试；集中提交一次，并跟踪该提交触发的全部 Actions Jobs 至终态。若测试 seam 需要扩大 TrackingService 职责，先改用窄接口/独立组件，不增加第二套 Listener 控制机制。


## 31. 2026-12-26 功能销项闭环台账与 F49 实施授权

- 功能吸收原则已明确：**以功能切片为吸收单位，以分支谱系为审计范围和来源追溯依据**；不按分支整包吸收。Ancestry/merge-base 用于去重和缩小审查范围，不代表质量证明或合并批准。
- 已核实此前已有 §10 `BRANCH_DISPOSITION`、`FEATURE_ABSORPTION_LEDGER`、`INTEGRATION_GAP_REGISTER`、§13 `TEST_CI_EVIDENCE_INDEX`，但缺少统一连接“审查→授权→实现→CI→AVD/设备验收→关闭”的功能级生命周期视图。
- 已在累计审计台账新增 §28「功能吸收与销项闭环台账」，不另建平行总表；含状态定义、必填字段、迁移规则，并为 F49 初始化销项行。
- 台账提交：`7a65c272f36a04d4a20ebe75ce6f7e4496d22c96`；累计台账新 Blob：`1ee98face5a0ef067f0d1ba2b180d8a725f4382c`。
- 用户于 2026-12-26 明确批准 F49 实现。当前 F49 状态由 `REVIEWED` 更新为 `APPROVED`；仍未修改 runtime/tests，尚未提交实现，也没有 CI/AVD 验收证据。
- F49 来源：P0 Primary Listener 分支；只吸收 HTTP/report failure 与本地 UDP Listener admission 解耦这一功能切片，不 cherry-pick 整个 P0 分支，不替换 TrackingService 整文件。
- **唯一下一接续点：开始 F49 实现批次。** 在最新 Integration HEAD 上先复核源码/测试 Blob 未变化，再完成最小 runtime 调整和确定性测试；确保 report retry、remote config fetch、Network/Hotspot/Path 独立 admission 不退化。整个批次完成后集中提交一次，跟踪精确提交的全部 Actions Jobs 至终态，并更新 F49 销项状态。不得把代码进入 Integration 当作销项关闭。


## 32. 2026-12-26 F49 实现提交与 CI 跟踪

- 用户已明确批准 F49；本批次已按单一功能切片实现并一次性提交，没有整分支 cherry-pick/merge。
- Integration 实现提交：`58eb95bc33d2544e2a2a564d9e9f8f3c5a7d305b`。
- runtime 只删除 `sendReport()` failure branch 中的 `triggerRescueListener()`；保留 failure counter 与 `fetchRemoteConfig()`，没有改动其他 Listener admission 入口。
- 新增 `TrackingServiceReportFailureIsolationTest`：本地 HTTP fixture 返回 report 503 并提供 config GET；断言 config fetch 仍发生、failure counter 保留、没有 Primary Listener owner/admission。
- runtime Blob：`479e82de7686f0d8129ac629ad8ca0a800c5faac`；新增测试 Blob：`6806815fd33b2e979cec6602e544a2c2aac21aa1`。
- 该提交触发两项工作流：
  - Build APK Run #4636 / ID `51893082582`；
  - E4 Gate 1 Dual-AVD Production Delivery Run #135 / ID `51893082578`。
- 当前状态：两个 Runs 均为 `in_progress`；部分 Python/三节点/Windows socket validation Jobs 已 success，Android build/unit test 与 AVD Jobs 尚未到终态。不得提前宣称本轮 CI 通过。
- F49 销项状态为 `INTEGRATED / CI_PENDING`，不是 `CLOSED`。CI 完成后按精确提交 SHA 记录全部 Job 终态；若失败，定位并修复后重新跑到全绿。E4 Gate 1 仅在完整双 AVD 场景通过后标记 `AVD_VERIFIED`。
- **唯一下一接续点：持续跟踪 Run #4636 和 #135 至全部 Jobs 终态，重点核对新增 Robolectric report-failure 测试结果；必要时修复并重测。**


## 33. 2026-12-26 F49 全部验收完成与 AVD 工具下一批

### F49 最终销项
- 精确实现 SHA：`58eb95bc33d2544e2a2a564d9e9f8f3c5a7d305b`。
- Build APK #4636 / Run `51893082582`：completed / success，10/10 Jobs 全部 success。JUnit XML 汇总 656 tests、0 failures、0 errors、0 skipped；`TrackingServiceReportFailureIsolationTest` 定向测试 1/1 pass。
- E4 Gate 1 #135 / Run `51893082578`：completed / success，1/1 Job success。两侧真实 production UDP instrumentation 均通过；两条 2700-byte、各 9 fragments 的消息完成 durable ACK bitmap `111111111`、authenticated final ACK 和 Inbox 持久化；N1 Wi-Fi loss/recovery 与 N2 NetworkCallback burst 均通过。
- 证据 artifacts：Build unit tests `17890521736`；Gate1 dual-AVD diagnostics `17889749134`。
- F49 状态更新为 `CLOSED`，累计台账 §28.4/§28.6 已记录完整证据。F49 的 HTTP 503 控制流隔离由确定性 Robolectric 测试直接覆盖；该 fixture 不需要复制到 AVD。Gate1 是同 SHA 的生产 UDP/Network lifecycle regression，不声称为 HTTP 503 专项 AVD 测试。
- F49 不需要额外真机/OEM 验收；没有 production runtime sync、PR merge 或部署。

### AVD 验收工具复核与增强方向
- 已复核 `E4_AVD_PLATFORM_EFFICIENCY_AUDIT_20261224.md`、Gate1 workflow 与本次 diagnostics artifact；现有双 AVD 工具已覆盖真实 production Listener/Outbox/ACK/Inbox、两条 2700-byte 长消息、Wi-Fi loss/recovery、NetworkCallback burst、独立进程/SQLite 及失败诊断采集。
- 本次真实 instrumentation 时间：sender 20.301s、receiver 17.515s、N1 4.471s、N2 28.072s；但 workflow 仍把 guest boot、network readiness、APK install、receiver readiness、sender/receiver delivery 等阶段部分合并在长 shell step 中，缺少统一 phase timing summary。
- **AVD-TOOL-01（下一批，instrumentation-only）**：在现有 E4 Gate1 workflow 中加入阶段计时和机器可读 timing artifact/Job Summary，至少区分 AVD boot/readiness、network/IP readiness、APK install、receiver ROLE_READY、sender production delivery、receiver finalization、N1、N2、cleanup、artifact upload。保持当前所有断言、超时、失败分类、诊断采集和 clean-boot 行为不变；不改生产 runtime、不引入第二套 AVD harness、不先做 SDK cache 优化。先在 Integration 单批实施，完整 CI/双 AVD 到终态并核对 timings 后再决定后续缓存/复用优化。
- F50 Primary Listener Lock timing 暂不启动；先完成 AVD-TOOL-01，以免同时改动两个批次。
- **唯一下一接续点：只读拆解 `.github/workflows/e4-gate1-dual-avd.yml` 的阶段边界与清理路径，形成 AVD-TOOL-01 最小 patch 设计；确认计时不会改变执行顺序/失败语义后，再集中实施一个批次。**


## 34. 2026-12-26 AVD-TOOL-01 完成与 F50 接续

### AVD-TOOL-01 结果
- 在现有 `.github/workflows/e4-gate1-dual-avd.yml` 上完成 instrumentation-only 阶段计时；没有新增平行 harness，没有修改生产 runtime、androidTest 断言、路由门槛、超时或冷启动策略。
- Integration workflow commits：
  - `27c54e6b1647a86b9997f18a8399fcc98a6e96d6`：第一版阶段计时、Job Summary 和 artifact；
  - `d2743a98acaa408f0a0a13fd699052fcb89340c3`：修正 TSV Summary 解析，补接收端完整生命周期计时，cleanup 标记为 best-effort；
  - `d548b96d9c629dcd15b39c17b577121686469925`：失败时补传 peer-route-failure 快照。
- Run #136 / `51895265053`：success，1/1 Job；第一版计时 artifact `17890499699` 已生成。
- Run #137 / `51895876630`：failure，失败发生在生产测试前的 AVD guest network setup：emulator-5554 未在 wlan0 route table 安装 peer subnet `10.0.2.0/24`。不是应用测试失败；保留严格路由断言，不放宽条件。该次 artifact 未包含 route-failure 文件，故随后修复上传 glob。
- Run #138 / `51896429838`：精确 head SHA `d548b96d9c629dcd15b39c17b577121686469925`，completed / success，1/1 Job。Gate1 全部 AVD 阶段通过，Job Summary 步骤成功，诊断/timing artifact `17892116083` 上传。
- Run #137 的同类环境问题在后续重跑中未复现；没有生产代码变化，判断为 AVD guest network readiness 的瞬态波动，严格拓扑门槛保持不变。

### Run #138 计时基线（毫秒）
| Phase | Duration | Result |
|---|---:|---|
| AVD boot + guest ready | 32,140 | success |
| Guest network + peer route ready | 13,053 | success |
| APK install on both guests | 1,981 | success |
| Gate0 direct guest UDP preflight | 4,609 | success |
| Production receiver startup + ROLE_READY | 1,140 | success |
| Production sender delivery + durable ACK | 20,864 | success |
| Production receiver role total | 22,257 | success |
| Receiver completion join after sender | 11 | success |
| AVD-N1 Wi-Fi loss/recovery | 5,533 | success |
| AVD-N2 NetworkCallback burst | 29,064 | success |
| Cleanup | 3,009 | best_effort |

- Instrumentation logs：sender 20.188s、receiver 17.345s、N1 4.443s、N2 27.829s；与 phase timing artifact 互补。receiver role total 包含 receiver 启动、并行等待消息、Inbox/final ACK 完成的整个生命周期；completion join 只表示 sender 完成后的最后等待，不再误作 receiver 总耗时。
- **AVD-TOOL-01 状态：CLOSED。** 后续 Gate1 运行继续复用该 TSV/Job Summary；在积累多次 clean run 前不实施 SDK cache、跨 run AVD reuse 或其他未测量优化。

### 下一接续点
- 回到 P0 Primary Listener 功能切片 F50，先进行只读适配审查；不直接开始实现。
- F50 的审查焦点：MulticastLock acquisition timing 是否应从 Listener 初始化前移到 exact Ingress Lease / DispatchContext capture 且 currentness 验证之后、Thread.start 之前；同时核实 owner/lease/generation 对应的释放时机和异常路径。
- 保持 F49 已 CLOSED，不重开；不重复 AVD-TOOL-01，不重复 F49 CI/AVD。
- **唯一下一接续点：F50 read-only source/test adaptation review。**


## 35. 2026-12-26 F50 read-only adaptation review complete

### Exact source identity (verified)
- Repository: `shua00/rebackmyphone3`
- P0 source branch: `fix/p0-ts-net-01-primary-ingress-lease-20261203`
- P0 branch HEAD: `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`
- P0 TrackingService blob: `42b94d5f778d8e567b11dfa28399823b935f502e`
- P0 static contract test blob: `a2eb86dd14a804d4c10d04a8084828d1810f3b4d`
- Current Integration TrackingService blob: `479e82de7686f0d8129ac629ad8ca0a800c5faac`.

### Important correction to prior F50 interpretation
- Current Integration acquires MulticastLock in the outer `startRescueListener()` path immediately after Listener Instance admission, before Socket create/bind/publish and before exact DispatchContext capture.
- P0 captures and validates exact DispatchContext after Socket publication, then acquires inside the Listener Thread Runnable. Although the source text places `multicastLock.acquire()` above the later `listenerThread.start()` call, it is inside the lambda and therefore executes **after Thread.start**, but before Listener `markReady()`, peer beacon/outbox scheduling, and first `receive()`.
- P0 static test only asserts the text index of `capture()` is before `acquire()`; it does not validate runtime ordering, lock state, failure admission, or acquire/release races. Previous documentation saying P0 acquires before Thread.start was incorrect and is now corrected in the cumulative ledger.
- Correct target: acquire after exact current Socket/Ingress Lease/Owner/Generation/DispatchContext validation, but before Listener READY and the first receive. It is not necessary to acquire before Thread.start because the Listener thread has not entered its receive loop yet.
- Preserve current Integration's `LanChatListenerPathFingerprintPolicy.requiresIngressLease(listenerPathFingerprint)` gate. P0's acquisition block is unconditional when `multicastLock != null`, including a possible legacy/no-context path; do not copy that widening.
- Keep acquisition outside Path Write Gate; revalidate serviceDestroyed, exact active Instance, socket ownership, Owner active, PathVersion current and DispatchContext current in the existing rescueLock/lifecycle synchronization boundary.
- Existing release helper is serialized by `rescueLock`; keep release owner-specific and exactly once. A stale old Listener must never release a replacement owner's lock.

### Test/AVD design
- Current `TrackingServiceLanFallbackIntegrationTest` has no MulticastLock assertions; P0's Python contract test is static only.
- Required deterministic coverage: rejected admission, bind failure, Lease capture failure, and stale Lease before acquire leave lock unheld; valid Listener acquires once before READY/first receive; destroy/retire releases exactly once; stale old Listener does not release replacement owner.
- AVD is appropriate for this Android resource lifecycle: extend debug-only `E4CrossProcessSessionHarness` read-only status with `multicastLockHeld`; Gate1 receiver asserts held after ROLE_READY, released after N1 path retirement, reacquired after recovery. AVD does not prove actual OEM multicast power behavior; retain true-device Doze/screen-off/multicast verification for hardware-specific acceptance.
- Status: `REVIEWED / SELECTIVE_ENERGY_CANDIDATE / APPROVAL_PENDING`. No F50 runtime or test code has been changed.

### Unique next step
- Obtain explicit approval for the corrected F50 implementation boundary and test/AVD scope. Until approved, do not modify TrackingService or start F50 implementation. AVD-TOOL-01 is already CLOSED; do not repeat it.


## 36. 2026-12-26 F50 implementation complete; Gate1 verification pending

- User approved F50 implementation.
- Runtime + Robolectric + debug harness + E4 instrumentation changes are committed in e25e351f20e9bff67c800d70e782bd906fee90d9.
- Follow-up test contract and unpublished Socket test commits: 4cdd8c2ed26f9babe32a9202d66e72ac8c35d3e9, de96731942e06c548690b474010b8488e32c2a48.
- Latest Build APK Run #142 / 51899695510: all Jobs success; 659 Android unit tests pass (0 failures/errors/skips); F50 suite 16/16 pass. E4 direct UDP topology smoke and Debug process/SQLite isolation success.
- E4 Gate1 Run #139 / 51899481803 attempt 1 failed before production tests because receiver table wlan0 did not contain the IPv4 peer route; diagnostic artifact 17893247636 confirms Wi-Fi LinkProperties had the route while the kernel per-network table did not. No application lock assertion ran; route gate remains strict.
- Gate1 attempt 2 is currently running on Job 160461140854; current active step at last check: Build Debug app and instrumentation APKs. Do not close F50 until Gate1 roles + N1 lock release/reacquire assertions finish successfully.
- F50 runtime implementation status: INTEGRATED / CI_PENDING / AVD_GATE1_PENDING.
- Unique next step: continue monitoring Gate1 Run #139 attempt 2 to terminal; if it succeeds, inspect lock assertions and timing artifact, then close F50; if it fails again at route readiness, diagnose AVD guest per-network route installation rather than relaxing the route gate.


## 36. F50 Gate1 retry outcome and next action (2026-12-26)

- Build Run 51901351299 targeted retry Job 160473521113: completed success; all 10 Jobs in the run are success. The previous FileLogger pending-queue test failure did not recur.
- Gate1 Run 51901351355 Job 160473532356: terminal failure in guest network/route readiness, before production Sender/Receiver instrumentation. Artifact 17895315824 confirms Wi-Fi CONNECTED and LinkProperties/main-table IPv4 route, but missing IPv4 route in policy table wlan0; peer route lookup returns ENETUNREACH. Previous attempt showed the same defect on the opposite guest.
- Do not loosen the route gate. Apply only the one-time, bounded Wi-Fi re-registration in the E4 workflow, require wlan0 IPv4 removal before re-enable, refresh both guest addresses/subnets, and repeat the exact strict kernel policy-route checks. Then follow the new Gate1 run to terminal status and inspect production ROLE_READY MulticastLockHeld, N1 release/reacquire, and N2 callback-burst results.
- F50 remains open; no production sync, PR merge, or deployment.


## 37. F50 final CI/AVD result and handoff (2026-12-26)

- Build Run 51901351299: head 43938e777c6c56c414f623357f9ff163e307243c, completed/success, 10/10 Jobs.
- E4 Gate 1 Run 51905571090: head 9c36de33b75b7caafd31d68b324ea22406a79f4c, completed/success; Job 160478760357 all steps success.
- Artifact 17895267391, 236845 bytes, SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f.
- Receiver exact Listener owner MulticastLock held at ROLE_READY; Sender held=false is expected for non-listener Sender role. Natural discovery, 2700-character delivery, receiver process restart recovery, Inbox persistence, ACK after lease revoke, N1 Wi-Fi loss/recovery, N2 callback burst all passed.
- F50 now CI_VERIFIED / AVD_VERIFIED. No physical-device/OEM/Doze proof; no production sync or deployment.
- Diagnostic-only head 9c36de3 does not alter runtime. Do not reopen F50 absent changed runtime or new failure evidence.
- Next: F51/F46/F47/F07 dependency currentization and race-matrix review, followed by orderly selective branch feature convergence. F48 waits for complete PathPlan/Primary Admission. F60/F61 remain separate test-only candidates; PR #21 requires G-M26 and separate approval.
- The latest user decision supersedes earlier #4029-first queue: #4029 and Rescue2 auth/ValueError remain independent issue tracks but are not the current top priority ahead of feature convergence.
- Continue updating this resume file, cumulative ledger, branch convergence map, P0 slice plan, and production-authoritative governance docs at each meaningful state transition.


## 38. P0 lifecycle currentization and next test gate (2026-12-26)

Integration source Blob fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104 (HEAD at review start 0e6ef033aebc4ecd0221542e947ae516830336de) was compared with P0 candidate Blob 42b94d5f778d8e567b11dfa28399823b935f502e (branch HEAD 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648). Merge-base 74cce04635644a6e783254684bf1a93cfd835304; P0 ahead 146 / behind 1382.

Findings:
- F51: Integration checks isStopRequested after revoke has called requestStop; genuine listener failures may never increment backoff. P0 snapshots before cleanup.
- F07: Integration anonymous delayed retry; P0 replaceable pending Runnable with identity checks and cancellation.
- F46: Integration Thread.start failure cleans then rethrows; P0 distinguishes generation handoff from same-generation failure and retries.
- F47: Integration pre-start attach/start admission failures can return without generation handoff; P0 retries admission if generation changed.
- P0's Python static contract suite has 12 tests; the inspected Java backoff test is shared with Integration and only covers delay arithmetic. No deterministic Java race tests for these lifecycle cases were found.
- P0 lock-release code predates F50 owner-aware MulticastLock changes. Any adaptation must preserve current F50 exact-owner release.
- Status REVIEWED / ADAPTATION_REQUIRED; no runtime authorization.

Next: design the dynamic test seam and race matrix before proposing the smallest F51/F46/F47/F07 adaptation slice. Keep #4029 and Rescue2 auth/ValueError separate from the current feature-convergence priority.
