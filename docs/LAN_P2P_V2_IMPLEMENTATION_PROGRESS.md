# LAN P2P v2 实施总路线与交接记录

> 本文件是跨对话恢复工作的权威进度索引。每次阶段完成、架构决策变化、CI 结果变化或准备中断前更新。  
> 本文件记录计划与证据，不把“设计完成/代码可编译”写成“实机验收完成”。

## 0. 当前基线（2026-11-29）

- Live branch: `feature/lan-p2p-v2-only`
- Live HEAD before this follow-up: `89e7d23f62c33e2f0db496f052a89ad5c0f52aeb` (`Implement A4-1a shared Chat listener resource ownership`)
- A4-1a CI at that HEAD: Push Run `46224813443` and PR Run `46224818305` both failed at `:app:testDebugUnitTest`; 342 tests ran, 1 failed. Python and Windows Socket Binding jobs passed.
- Sole failure was the newly added `runtimeRejectsInstallingInstanceWithRevokedOwner`: constructor correctly rejects a revoked Owner immediately, while the test incorrectly expected construction to succeed and Runtime installation to return false. Correcting the test to assert constructor rejection; this is a test expectation correction, not a production code failure.

- Repository: `shua00/rebackmyphone3`
- Branch: `feature/lan-p2p-v2-only`
- HEAD: `2f5c061bbc494749e816f2b5d1e7d18e351aa408`
- HEAD message: `Docs: align B0-A with permanent TrackingService entry`
- Latest associated CI: Run `46223859062`, conclusion `success`
- Working assumption: only the above repository state is authoritative; re-read branch HEAD, source files and CI before every implementation batch.
- No workflow edits and no manually-triggered CI. A normal branch push may trigger the existing workflow automatically.

## 1. Product and architecture invariants (do not regress)

1. Low-resource, event-driven LAN awareness; no meaningless polling, scanning, retry loops, broadcasts or background workers when no useful event/peer/path exists.
2. Current scope: IPv4 single-hop LAN, Android/PC interoperability, authenticated peer/path validation, reliable per-recipient delivery, bounded recovery and network-change handling. Do not prematurely add Mesh/multi-hop flooding, BLE/Wi-Fi Aware, Internet relay, or wholesale QUIC/TLS replacement.
3. Preserve message IDs, fixed Outbox recipient snapshots, per-target budgets/backoff, deduplication/idempotency, ACK source validation, file-task identity and command acknowledgement semantics.
4. Path Identity is logical and stable across dynamic address/prefix/broadcast/route changes. Path Snapshot describes current dynamic network configuration.
5. Path Generation belongs to one logical path lifecycle. Only a complete valid Path Plan proving an Identity disappeared retires its generation. Snapshot-only changes, Listener restart/exception, socket rebind and resource replacement do not advance Path Generation.
6. Service Epoch is the identity of one Android Service instance and reuses `TrackingService.serviceInstanceId`; do not create a duplicate UUID. Process session identity is not a substitute.
7. `LanPathResourceOwner` is a resource-incarnation token, distinct from Path Generation. Different concrete resources on the same path may have different owners while sharing one PathVersion.
8. Chat and Transfer share Path Identity/Path Generation authority, but keep independent listeners, resource owners, credentials, ledgers and retry semantics.
9. `TrackingService` remains the project's single, permanent Android core Service entry/integration hub. Its internal responsibilities must be structurally refactored over time, but the entry point itself is not replaced; do not add a competing always-on coordinator Service. New components must not depend back on TrackingService.
10. No new third-party runtime dependency unless separately justified and approved. Preserve ordinary single-path O(1) fast path.

Authoritative long-term principles: `docs/PROJECT_WIDE_EVENT_DRIVEN_LOW_RESOURCE_DESIGN_PRINCIPLES.md`.  
Protocol and delivery invariants: `docs/LAN_P2P_ARCHITECTURE_DECISIONS.md`, `docs/LAN_P2P_RELIABLE_DELIVERY_DESIGN.md`, and the frozen acceptance matrix.

## 2. B0-A scope and status

B0-A establishes independent path lifecycle and atomic dispatch authorization. It is not complete until production sends, path retirement and Service teardown all participate in the Gate and regression/CI checks pass.

| Stage | Scope | Status at recorded HEAD |
|---|---|---|
| A1 | Path Identity separated from dynamic Snapshot; path sets keyed by Identity | Complete |
| A2 | Path Generation per Identity plus Service Epoch | Complete |
| A3 | Independent `LanPathLifecycle`; Chat/Transfer path authority and resource ownership groundwork | Complete |
| A4-0 | `LanDispatchGate` primitive and deterministic concurrency tests | Complete |
| A4-1a | Give Chat Listener Instance, Runtime Lease and Registry Listener the same stable ResourceOwner | Complete; Push + PR CI passed (Runs `46225698407`, `46225701567`) |
| A4-1b | Wire stable Chat owner creation/replacement/revocation into TrackingService | Implemented; CI pending |
| A4-2 | Multi-path write transaction for complete Plan publication; Service Write teardown; lock-order proof | Not started |
| A4-3 | Gate every production UDP send through Service + Path read authorization; no bypass paths | Not started |
| A4-4 | Gate-aware path retirement/resource revocation; snapshot-only resource replacement semantics | Not started |
| A4-5 | Regression audit of ingress/target binding/ACK/fragment paths and compatibility APIs | Not started |
| A5 | Minimal TrackingService integration, compatibility cleanup and B0-A acceptance review | Not started |

### A4-0 evidence already present

- `LanDispatchGate.java` exists with Service Read/Write, per-Path Read/Write and token checks (Service Epoch, PathVersion, ResourceOwner).
- `LanDispatchGateTest.java` exists; earlier fixes:
  - `69e1f5b` — Service-close dispatch expectation
  - `817fbfa` — disallow Path Mutation after Service close
  - `4cbbe63e8ba9e892d44c4ff5a4a29bb8a61760f8` — true two-thread Service Gate exclusion and closed-Service mutation coverage
- CI Run `46222182540` passed for that stage.
- Later documentation commits `23ba1fc7e5c51729cd67040cc6f733009e33907b` and `2f5c061bbc494749e816f2b5d1e7d18e351aa408` clarified the permanent TrackingService entry and Service Epoch rules.

## 3. A4 production integration findings (initial audit baseline HEAD 2f5c061; revalidate live source before each change)

### 3.1 Chat resource owner gap

Current `LanChatListenerInstance`, `LanChatListenerRuntime.Lease`, and `LanChatPathRegistry.Listener` carry PathVersion or legacy generation/socket identity, but none carries a shared `LanPathResourceOwner`. They therefore cannot yet prove that all three records refer to the same concrete listener incarnation.

Required object graph:

```
LanChatListenerInstance
  └── one stable LanPathResourceOwner
       ├── LanChatListenerRuntime.Lease (same object reference)
       └── LanChatPathRegistry.Listener (same object reference)
```

- Owner is created exactly once when the concrete Chat Listener resource incarnation is created.
- It is passed through Instance -> Runtime registration -> Registry registration.
- Replacement revokes the old owner before the replacement becomes dispatch-authorized, and creates a new owner even if PathVersion is unchanged.
- Old remove/stop operations must compare exact object identity and must never revoke/remove a replacement.
- Do not construct a fresh owner at send time.
- Transfer resource owners remain independent.

### 3.2 Gate must cover both sides of the race

Wrapping only `sendLanUdpPacket()` is insufficient. Complete Plan publication and owner revocation must be serialized against dispatch.

- Multi-path Plan mutation needs one API such as `withPathWrites(identities, mutation)`.
- Deduplicate identities and acquire Path Write locks in `LanPathIdentity.stableKey()` order.
- Lock order: Service Gate -> ordered Path Gates -> in-memory lifecycle/owner publication. Release in reverse order.
- Publish the complete lifecycle state and revoke affected owners atomically while all relevant Path Write locks are held.
- Socket close, thread interruption/join, Listener stop and resource reconstruction happen after releasing Gate locks.
- Service teardown obtains Service Write, marks the Gate closed and publishes invalidation before blocking cleanup.
- Gate critical sections must not perform SQLite, JSON encoding, retry waits, file operations, ACK waits, socket close, thread join or worker shutdown.
- No `rescueLock` around UDP dispatch.
- Snapshot-only changes retain Path Generation. Revoke only concrete resource owners whose resources are actually replaced; do not mechanically revoke all resources.
- `LanPathLifecycle` caps tracked Path Identities per Service Epoch, so the Gate lock table is bounded by the same cap; do not add a cleanup timer.

### 3.3 Production send coverage

`TrackingService.sendLanUdpPacket()` is the Chat UDP common send boundary and is used by HELLO/Beacon/ACK, message/unicast/broadcast fragments, retransmit/completion probes and peer/chat ACK paths. At this baseline it checks socket state and sends; production Gate authorization is not yet wired.

Before marking A4 complete, enumerate every direct UDP send call and prove each Chat production send either:
- passes the Service Gate and the exact Path Gate with the matching stable Owner/PathVersion; or
- is explicitly outside the Chat v2 dispatch scope with a documented reason.

Do not migrate only HELLO/Beacon first. Avoid a half-protected state where some sends use the Gate but lifecycle retirement does not.

## 4. Next execution sequence (resume from here)

1. Re-fetch branch HEAD, commit history, relevant source/test files and CI. Abort/reconcile if HEAD differs from this record.
2. A4-1a: implement shared Owner propagation across Instance/Runtime Lease/Registry Listener and unit tests. Do not yet migrate UDP sends.
3. A4-1b: wire Owner creation, install, replacement and revocation into TrackingService for primary and secondary Chat listeners. Keep all cleanup blocking work outside Gate locks.
4. A4-2: add ordered multi-path write API; make complete Plan publication/revocation atomic; add Service Write teardown integration and concurrency tests.
5. A4-3/A4-4: only after both dispatch and mutation sides are gated, migrate all production UDP send call sites and lifecycle invalidation.
6. A4-5/A5: audit ingress binding, ACK endpoint evidence, fragment/retransmit paths, compatibility overloads, and run regression/CI checks.
7. Update this document with exact commit SHAs, changed files, tests, CI run IDs, remaining risks and the next precise task. Do not claim real-device acceptance from CI alone.

## 5. Current in-flight batch (2026-11-29)

A4-1a implementation has been added but is not declared complete until CI passes:
- `LanChatListenerInstance`, `LanChatListenerRuntime.Lease`, and `LanChatPathRegistry.Listener` carry the same `LanPathResourceOwner` reference through owner-aware constructors and registration overloads.
- Owner PathVersion must match; revoked owners are rejected at construction, resource attachment, Runtime installation and registration. Revoking the shared owner makes Runtime Lease and Registry Listener/RouteBinding non-current.
- Replacing an owner on the same PathVersion is a new concrete resource incarnation; old routes are invalidated. Compare-and-remove includes exact owner identity.
- Legacy overloads remain for compatibility; owner-bearing resources cannot be removed through owner-less legacy removal APIs.
- Tests cover shared object identity, revocation, same-PathVersion replacement, mismatched owner rejection and owner-specific compare-and-remove.
- Implementation began at `89e7d23f62c33e2f0db496f052a89ad5c0f52aeb`; the initial test expectation was corrected in `4f5fae147feed0ea0d8ef93a94d512025d4f106b` without weakening production fail-closed checks.
- Push Run `46225698407` and PR Run `46225701567` both completed successfully. All jobs passed: Android build, Python validation, Windows Socket Binding and Android change detection. A4-1a is CI-verified; this is not a real-device acceptance claim.

## 6. Completed implementation history (selected)

- A1:
  - `ce55e7c` — separate Path Identity and Snapshot
  - `4db2b48` — key path sets by logical Identity
  - `9f2ea230422dacb2cfc5f0aa32e3a6d52b5ca979` — snapshot fingerprint/tests
- A2/A3:
  - `98f880c3861beb4c1d286fb5a6cf39c0b9bc6043` — fix Transfer resource revocation loop scope
  - CI Run `46220736412` passed
- A4-0:
  - `69e1f5b`, `817fbfa`, `4cbbe63e8ba9e892d44c4ff5a4a29bb8a61760f8`
  - CI Run `46222182540` passed
- TrackingService architecture documentation:
  - `566fb63832a9567218df3cb42e31c8f816a25ccc`
  - `23ba1fc7e5c51729cd67040cc6f733009e33907b`
  - `2f5c061bbc494749e816f2b5d1e7d18e351aa408`
- Latest recorded CI at HEAD `2f5c061`: Run `46223859062`, success.

## 7. Deferred work and acceptance boundaries

- B0-A is foundational authorization/lifecycle integration, not the end of LAN P2P reliability work.
- After B0-A, conduct a separate read-only compatibility and full migration review before authorizing the next implementation generation. Do not silently expand B0-A into unrelated features.
- Future network environment adapters should plug into stable Path Identity/Snapshot and lifecycle interfaces; avoid architectural redesign for each new network type.
- TrackingService internal refactor remains mandatory future work, but is staged and incremental; the single core Service entry remains.
- Real-device acceptance remains separate: at minimum retain ordinary two-Android LAN bidirectional baseline (#1035 reference), three-device tests, Android/PC interop, network switch/disconnect/reconnect, process restart, hotspot/AP transitions, and idle-resource checks. CI is not a substitute.
- Existing user acceptance and constraints in the project acceptance matrix remain authoritative; append new requirements rather than deleting/weaking prior criteria.

## 8. Handoff protocol

At the start of every resumed implementation session:
1. Read this file and the long-term principles document.
2. Re-check actual branch HEAD and CI; this record is a handoff map, not a substitute for live verification.
3. Re-read all files to be changed at the live HEAD and inspect call sites/tests.
4. State the exact stage and scope before edits; do not redo completed stages.
5. Do not modify workflows or manually trigger CI.
6. After a meaningful completed stage, update this file in the same logical delivery and include evidence.
7. If a conversation is interrupted, resume from the latest committed version of this file, not from assumptions about chat history.

## 9. TrackingService core topology decision (2026-11-29)

Follow-up commit: `4f5fae147feed0ea0d8ef93a94d512025d4f106b` — records the single-core-Service/multi-component decision, corrects the revoked-Owner test expectation, and updates this handoff. CI Push Run `46225698407` was queued at the time of this record; acceptance remains pending.


User asked whether TrackingService should become a dual/multi-core design. Decision recorded in the long-term principles document §11.6:

- Keep exactly one Android core Service entry: `TrackingService`.
- Treat it as the stable lifecycle entry/composition root, not a monolithic business implementation.
- Split responsibilities into independent domain/platform components with single state ownership and explicit interfaces.
- Do not add parallel always-on CoreService/ManagerService or extra process by default.
- Consider a specialized additional Android Service only for a demonstrated Android platform requirement (e.g. distinct foreground-service type/user-visible lifecycle) or a justified fault/security isolation boundary; never give it competing global lifecycle authority.
- CPU parallelism is a separate concern: use bounded executors according to I/O/control/persistence/data-transfer workload, not one Service per CPU core or one unbounded pool per component.
- The TrackingService structural refactor remains mandatory and incremental; preserve its core entry role.

A4-1a current test correction: the revoked Owner is correctly rejected by the `LanChatListenerInstance` constructor. The test must assert `IllegalArgumentException` at construction; do not weaken the production fail-closed check to satisfy the previous incorrect test expectation.


## 10. Live handoff update (2026-11-29, after HEAD 33ebcb9)

- Live HEAD at the start of A4-1b was `e5f9c6f184a2ec3bc5054cbde887925a56005557`.
- A4-1a is complete and CI-verified by Push Run `46225698407` and PR Run `46225701567`; all jobs passed.
- A4-1b implementation was committed as `33ebcb9cbb2400872b521d3986ab76403dba174f`; a follow-up source review found and corrected a duplicate local declaration in `revokeLanChatListenerLease` before accepting the batch. The correction commit is the current handoff target.
- A lifecycle-bound owner is created per concrete primary/secondary Chat Listener and the same reference is passed through Instance -> Runtime Lease -> Registry Listener. Listener stop revokes the owner before lease/socket teardown; exact owner identity is checked during secondary-current and remove operations.
- Legacy fallback listener instances without a valid PathVersion remain on compatibility constructors and do not fabricate a PathVersion.
- A4-1b does not migrate UDP sends or integrate Dispatch Gate. Those remain blocked until both path mutation and send sides are gated in later A4 stages.


### A4-1b CI feedback (2026-11-29)

- The first automatic CI on the initial A4-1b wiring commit `33ebcb9cbb2400872b521d3986ab76403dba174f` failed in three Python source-contract assertions, not in the Android build: the tests expected the old one-line destroy guard and owner-less listener registration.
- The implementation intentionally revokes the newly-created owner before early return and uses the owner-aware Runtime registration overload. The tests are being updated to assert these stronger lifecycle contracts rather than require obsolete source text.
- A follow-up source review also corrected a duplicate local declaration before accepting the next candidate. The current branch HEAD and the subsequent CI must be rechecked before A4-1b is marked complete.
