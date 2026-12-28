# Device Finder — SenderService Shared Network Snapshot Reuse (2026-12-28)

## Status

**IMPLEMENTATION + TEST GATES COMPLETE / INTEGRATION ONLY.**

- Repository: shua00/rebackmyphone3
- Branch: integration/device-finder-mainline
- Tested final code/test SHA: a2d37e0e7f96250ea624b26b5e3a5e4ebc793693
- Runtime implementation commit: a967f9dee951f5e07df8e087143936c6176265b0
- Test-only follow-ups: 2c3c83d2905fbffd747c5410abac80d7f23ea342, e6b0507efc1fa627c98f5a9980a24c1093339366, 6422022e1dcd050a8fb4dea43a4a81773d0744ab, a2d37e0e7f96250ea624b26b5e3a5e4ebc793693.
- No Production runtime/docs, PR merge, deployment, APK installation, service restart, Armbian or physical-device operation.

## What changed

1. LanPathReconcileSnapshot.capture(ConnectivityManager, sdkInt) is now the shared Android adapter. TrackingService and the foreground sender use the same adapter instead of maintaining separate NetworkReader implementations.
2. Snapshot support begins at API 21. getActiveNetwork() is read only on API 23+. On API 21/22, exactly one observed Wi-Fi Network can be selected; multiple Wi-Fi Networks remain ambiguous and no arbitrary primary is guessed. API below 21 fails before reading topology.
3. LanTransferSenderService no longer independently enumerates getAllNetworks(), capabilities, LinkProperties and local interfaces, nor calls LanTransferPathSet.select(). It obtains a neutral snapshot through LanPathReconcileSnapshot.capture().
4. LanTransferSenderWorker.NetworkSnapshot is an immutable copy of the complete path list plus the legacy Wi-Fi binding derived from that same observation. Offer sending and each TCP-session attempt obtain one snapshot, then derive endpoint path and socket Network from it. A null endpoint fingerprint uses the first path from that same snapshot instead of calling another provider method.
5. The legacy Wi-Fi-only NetworkProvider fallback remains when no LAN path is available. A local-interface-only path does not invent an Android Network binding.
6. The Gate 2 harness now supplies the per-attempt snapshot API and intentionally throws if Worker calls the old independent path/Network getters. It also reports snapshot acquisition count. A multi-path unit test asserts two independently usable path candidates are retained.

## Verification

| Gate | Run | Result |
|---|---|---|
| Dual-AVD Gate 1 + Gate 2 production transport | E4 Run 52316268721 | 1/1 success |
| Full Build APK / Integration CI | Run 52319211280, SHA above | 24/24 jobs success |
| Python communication suite | Run 52319211280 | 722 tests, 3 skipped, 0 failures |
| Android testDebugUnitTest | Run 52319211280 | 747 tests, 0 skipped, 0 failures |
| Android E4 direct dual-AVD UDP smoke | Run 52319211280 | success |
| Android E4 independent-process / SQLite | Run 52319211280 | 3 tests, 2 passed, 1 skipped, 0 failures |
| Python Recovery Worker / BC-06D / BC-08A / BC-08B / P0 / U39 / three-node simulator / Rescue2 / RS-CH matrix | Run 52319211280 | all jobs success |

Gate 2 exercised production LanTransferSenderWorker.run(), authenticated discovery/pairing, TCP payload transfer, 256 chunks, durable partial state, receiver process restart after 8 committed chunks, final SHA-256 verification, Transfer OFF resource release and Chat-after-OFF delivery. The E4 harness also proved the Worker did not fall back to the old independent NetworkProvider getters.

**Boundary:** Gate 2 uses a debug E4 harness with a NetworkProvider sourced from TrackingService's shared Path Set. It does not claim to execute the full UI/foreground LanTransferSenderService enqueue/queue orchestration or its production retry scheduler. The SenderService adapter call is covered by source-contract assertions and the shared snapshot/API tests, not by a complete foreground-service enqueue E2E. OEM STA+AP, multi-Wi-Fi, VPN, hotspot, firmware and physical-radio behavior remain unverified.

## Code cost

Compare 2bf247505057f08bba7577ec1bf877f2dfd6e104 → a2d37e0e7f96250ea624b26b5e3a5e4ebc793693:

| Area | Additions | Deletions | Net |
|---|---:|---:|---:|
| Production Java source (4 files) | 82 | 94 | **-12** |
| Android tests, E4 harness and Python source contracts (6 files) | 199 | 15 | **+184** |
| Total (10 files) | 281 | 109 | **+172** |

The production source reduction is primarily the 72-line SenderService topology enumerator/selector removal and 15-line TrackingService adapter replacement, offset by the immutable Worker snapshot API and common API21+ Android adapter. This is a real source LOC reduction, paid for by stronger tests and a stricter Worker contract.

The runtime implementation was one logical commit. Four follow-up commits corrected/strengthened tests based on actual CI evidence; no additional runtime behavior was added after the implementation commit.

## Compatibility adapter disposition

- The SenderService production call to LanTransferPathSet.select() has been removed.
- LanTransferPathSet and its dedicated 12-test compatibility suite remain for now. The wrapper itself delegates to neutral LanPathSet; do not delete it until a complete production reference audit is finished and the selection-contract tests are moved to the neutral type.
- LanTransferPathSelector remains used by TrackingService for single-source socket binding. It is not interchangeable with a full multi-path PathSet.
- The unused private SenderService selectWifiNetwork() helper was removed with the old enumeration block.

## AVD reuse and 3-AVD foundation

- Gate 2 and the reusable E4 process/role harness are retained; no AVD workflow, diagnostics, or scenario module was deleted.
- The Worker snapshot explicitly preserves all observed paths, and a multi-path test protects that contract. This gives future multi-peer/third-role scenarios a neutral multi-path input without adding Chat↔Transfer dependencies.
- The current E4 host workflow still launches two fixed AVD serials. **This batch does not claim 3-AVD execution or a completed 3-AVD host orchestrator.**
- The existing AVD platform plan's Sender/Receiver/Observer role model remains the foundation. Before a third guest is run, generalize host-side serial-to-role mapping, role-specific setup/cleanup and diagnostics, then add a scenario-specific Observer gate. Keep 3-AVD deferred until a distinct third-node scenario requires it; do not add a third guest merely to increase device count.

## Sensing, resource and energy

- No new recurring timer, polling loop, scan, thread, socket, listener, multicast lock or wake lock was added.
- SenderService now captures one shared topology observation per Worker network-attempt boundary instead of separately enumerating topology through several provider methods.
- The shared coordinator remains event-driven. Transfer OFF resource behavior and Chat independence were revalidated by Gate 2.
- No idle CPU, wakeup, network-traffic or battery measurements were taken. **No near-zero-energy claim is made.**

Stage-0 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.

## 2026-12-29 Gate 2 foreground SenderService queue follow-on

The earlier boundary above is superseded by the dedicated Gate 2 follow-on: exact Integration code SHA 21bdb8000a408b23d07fe4e1f9547377efcf2585; Build APK Run #4943 / ID 52372796170 24/24 success; Gate 1+2 Run #230 / ID 52372796484 1/1 success.

- Gate 2 now drives the production foreground LanTransferSenderService enqueue/queue lifecycle in addition to the Worker data path: persisted one-item queue, second simultaneous enqueue rejected, foreground state asserted while active, terminal ledger completion, queue clear and Service stop.
- Two independent AVDs transferred 64 MiB over production TCP using 256 × 256 KiB chunks. Receiver persisted 8 chunks, restarted from PID 6416 to 6557 under a new process/service epoch, restored the durable state, completed 256 chunks and verified the published-file hash against source SHA-256 601fc533f64b11042a9ae821c272064871306a99496652afb5758c8979d8834d.
- File Transfer OFF released TCP/Pairing/Discovery/initiator resources; Chat configured afterward and delivered/committed successfully.
- Gate 2 sender/receiver instrumentation each passed 1/1; phase 45.677 s. Build Python 722/3 skipped; Android unit 747/0 skipped. E4 process/SQLite separate job 2 passed / 1 skipped.
- Code delta from a2d37e0 to final SHA: five test/harness/workflow paths +207/-134 (net +73); production source delta 0. The Debug-only sender-role service isolates credential refresh within the Gate 2 sender process.
- E4 is now evidence for both shared per-attempt NetworkSnapshot use and the production foreground enqueue/queue completion path. It still does not prove UI file-picker behavior or failure-injected production retry scheduler semantics.
- Keep the E4 modules, per-role diagnostics, timing, artifact and cleanup contracts. Host orchestration remains two fixed AVD serials; 3-AVD Observer role and dynamic role-to-serial mapping remain future work, not claimed complete.
- Full run and artifact IDs are recorded in DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md. Stage-0 remains IN_PROGRESS / NOT EXIT; no Production, deployment, real-device or Armbian side effects.
