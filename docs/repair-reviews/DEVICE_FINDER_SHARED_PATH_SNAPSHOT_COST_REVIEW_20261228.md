# Device Finder — Shared LAN Path Snapshot Code-Cost Review (2026-12-28)

## Status

**READ-ONLY REVIEW COMPLETE / NO RUNTIME CHANGE.** Reviewed against tested Integration code SHA `e9e795d134568829be139c51507e6a580f44068b`.

## Measured code cost

| Batch | Files | Additions | Deletions | Net |
|---|---:|---:|---:|---:|
| Shared snapshot refactor (`fafa1be2` → `1cb07119`) | 20 | 954 | 358 | **+596** |
| Gate 2 E2E/decoupling follow-up (`9f2ee247` → `e9e795d1`) | 8 | 1,164 | 42 | **+1,122** |
| Combined | 28 file-change entries (some paths overlap) | 2,118 | 400 | **+1,718** |

- Original shared snapshot production source: +591/-311 = +280 net. New common classes add 336 lines; Transfer adapter + selector together net -118; TrackingService net +43; Chat plan net +19.
- Gate 2 follow-up production source: TrackingService +23/-19 = +4; Worker diagnostics +14. Combined production source: +628/-330 = +298 net.
- Combined tests/harness/workflow: +1,490/-70 = +1,420 net. Gate 2 alone adds a 511-line instrumentation test, a 464-line debug role harness, 111 workflow additions, E4 probe routing and Python contract updates.

**Conclusion:** sharing did not reduce source LOC. It centralized a topology observation and removed some Transfer-specific selection code, but the common abstractions and E4 validation add substantial explicit code. Runtime consistency improved; lower total maintenance cost is not yet demonstrated.

## Responsibility review

- `LanPathReconcileSnapshot` (180 lines): captures one raw ConnectivityManager observation—Networks, capabilities, LinkProperties, active Network, local interfaces, preferred Wi-Fi and fingerprint/ambiguity metadata.
- `LanPathSet` (117 lines): deterministic immutable path collection, identity conflict handling, AP-candidate ambiguity, ordering, set fingerprint and membership.
- `LanPathValidator` (42 lines): path-object invariants for Android Network and local-interface paths.

These roles are distinct; merging them would reduce file count, not conceptual complexity. The clearest small duplication is IPv4 directed-broadcast calculation in `LanPathReconcileSnapshot.computeBroadcastAddress`, `LanPathValidator.broadcast`, `TrackingService.computeLanBroadcastAddress` and `LanTransferIpv4Subnet.directedBroadcast`.

## Adapter and selector

- `LanTransferPathSet` is a 47-line delegating compatibility view and still has a production call site in `LanTransferSenderService.currentLanNetworkPaths()`. It is not dead code.
- `LanTransferPathSelector` is used by `TrackingService.currentLanNetworkPath()` for single-source socket binding. That is not the same job as building a complete multi-path `LanPathSet`; do not merge blindly.
- Do not remove either until SenderService is migrated and API 21/22 compatibility is preserved. `LanPathReconcileSnapshot.capture()` explicitly requires API 23+, while minSdk is 21.

## Largest remaining reuse gap

`LanTransferSenderService.currentLanNetworkPaths()` still independently calls `ConnectivityManager.getAllNetworks()`, reads capabilities/LinkProperties, enumerates local interfaces and uses `LanTransferPathSet.select(...)`. Its Worker `NetworkProvider` methods call `currentLanNetworkPaths()` independently, so one send/retry path may recapture topology multiple times.

The private `selectWifiNetwork()` method in that service has no call site within the file; check test/reflection references before removing it. The Gate 2 E4 harness exercises production `LanTransferSenderWorker.run()` and the TrackingService shared Path Set provider, not the full UI/foreground `LanTransferSenderService` enqueue/queue orchestration.

## Decision

1. Do not merge/delete the three common classes now; their responsibilities are distinct.
2. Keep `LanTransferPathSet`; it remains used and may protect API 21/22 behavior.
3. If separately authorized, the next focused code batch should make SenderService obtain one neutral path observation per worker network-attempt boundary and derive path list/preferred Network from that observation, preserving a tested API 21/22 fallback. Then reassess the adapter and unused helper.
4. Centralize broadcast calculation only if callers' validation semantics match.
5. Keep Gate 2 E4 as a reusable validation capability; do not split its 975-line test/helper merely to reduce line count before another scenario needs reuse.

## Sensing and energy

No runtime change was made. Shared coordination remains event-driven. SenderService repeated captures occur at transfer/network-attempt boundaries, not as an idle polling loop, but repeated captures within one attempt are avoidable work. No new timer, scan, thread, socket, listener, multicast lock or wake lock is proposed. No CPU/wakeup/battery measurements; no near-zero-energy claim.

Stage-0 remains `IN_PROGRESS / NOT EXIT`; WS-ARCH remains paused. Integration only; no Production change, PR merge, deployment, APK installation, service restart, Armbian or physical-device operation.

## Follow-up result — SenderService migration completed（2026-12-28）

The previously identified largest reuse gap is now closed at the Worker network-attempt boundary:

- SenderService no longer enumerates getAllNetworks(), capabilities, LinkProperties or local interface candidates itself, and no longer calls LanTransferPathSet.select().
- It obtains one neutral LanPathReconcileSnapshot per Worker network attempt; Worker derives both the path list and socket Network from the same immutable NetworkSnapshot.
- API21/22 is supported by the common capture adapter without calling getActiveNetwork(); multi-Wi-Fi remains ambiguous rather than guessed.
- The SenderService production call to LanTransferPathSet has been removed. The adapter and its 12-test compatibility suite remain pending a complete cross-source reference audit and migration of the tests to neutral LanPathSet; it is not deleted in this batch.
- Exact final verification: Build APK Run #52319211280 24/24 success; Python 722 tests / 3 skipped; Android unit tests 747 / 0 skipped; E4 Gate2 Run #52316268721 1/1 success. Full report: DEVICE_FINDER_SENDER_NETWORK_SNAPSHOT_REUSE_20261228.md.

