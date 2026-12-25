# Device Finder Audit Resume — 2026-12-25

> Read this file first when resuming the Device Finder audit. It is the short recovery index; detailed evidence lives in `DEVICE_FINDER_CUMULATIVE_AUDIT_LEDGER_20261225.md`.

## 1. Current source of truth

- Repository: `shua00/rebackmyphone3`.
- Production authority: `feature/lan-p2p-v2-only`. Do not treat integration/test branches as production.
- Long-term integration branch: `integration/device-finder-mainline`.
- Runtime/source baseline: `69a035faad62d96dd06499d46d29d7de0b2d80d0`.
- Cumulative audit ledger at this checkpoint: `docs/repair-reviews/DEVICE_FINDER_CUMULATIVE_AUDIT_LEDGER_20261225.md`, latest commit `ac7e1f1ccde0ac5f857d1d593cbe8fc45a0ebc3d`, blob `7baf08f5951b8d939f452be352b190bf212df71d` (updated with U39, B12/F44, B01–B11/F45, event-triggered retry, persistence tradeoffs and cross-file test dedupe; sections 4–14).
- Integration branch HEAD at the previous checkpoint was `b1d9566016047c6551672de6cf00bd62f550410a`; this resume update itself is docs-only. Runtime baseline remains 69a.
- No runtime code, tests, workflows, production branch, deployments, devices, or PR merge has been changed in this audit. Docs-only commits are filtered from Actions; no CI was triggered by these ledger updates.

## 2. What is already complete — do not redo

1. **44-branch inventory**: all 44 remote branch heads compared against runtime baseline 69a; ahead/behind, merge-base, changed-file count and disposition recorded in cumulative ledger §10.
2. **PR19 currentization**: old 173-path inventory retained; 30 integration changes since old baseline mapped in §5.1. PR #19 remains Draft/Open/Unmerged.
3. **Feature/gap/branch/CI indexes**: cumulative ledger §§10–14 contain BRANCH_DISPOSITION, FEATURE_ABSORPTION_LEDGER F01–F42, INTEGRATION_GAP_REGISTER, exact-SHA TEST_CI_EVIDENCE_INDEX and proposed absorption order.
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
- **Conditional/low**: U13 lenient JSON parser; U16 storage error classification; U17 point-to-point OEM classification; U18/U31 log controls; U15 multipath nonce semantics; remaining U14/U19/U20/U21/U22/U23/U24/U25/U29/U30/U33/U34/U35/U36/U37/U38 are bounded, unconfirmed, already covered, or test-only as documented in §4/§12.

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
3. **P0 unique tests**: resolve endpoint evidence precedence; evaluate old Listener socket during backoff against Lease/Generation rules; adapt old-task durable persistence-after-rebind test with dynamic ports.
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
5. For next task, read §4.12 (U10/U11/Path A→B), §10.2 (P0/R-Discovery) and §9 (next queue).

