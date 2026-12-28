# Device Finder — Dual-AVD File Transfer E2E Gate 2 (2026-12-28)

## Status

**CLOSED_WITH_EVIDENCE / INTEGRATION VERIFIED** for the dual-AVD File Transfer payload/restart gate and the tested Chat/Transfer session-independence boundary. This is not Production promotion and does not close Stage-0.

- Repository: `shua00/rebackmyphone3`
- Branch: `integration/device-finder-mainline`
- Exact tested code SHA: `e9e795d134568829be139c51507e6a580f44068b`
- Parent of exact tested SHA: `5f74b6229e6d4b6d766e5d16685a92fa586571f2`
- Shared snapshot implementation baseline: `1cb0711927da647474861a0ae82a9ceb9067146f`
- Gate 2 code commits: `bb5bc256733a7cb38093562c24ffb7b276e378a5` (initial E4 Gate 2 harness), `c6c31c4768739698de2c0c33038736cbdfada027` (worker failure diagnostics), `e751a2c5e11c4a0ae4dd401ad5df61679466ac01` (neutral lifecycle publication before Chat projection and production Worker diagnostic), `5f74b6229e6d4b6d766e5d16685a92fa586571f2` (role endpoint context correction), and `e9e795d134568829be139c51507e6a580f44068b` (treat transient sender pause as retry state). These are one logical Gate 2 validation batch with corrective commits; no per-file commits.

## Architecture boundary verified

1. Chat and File Transfer consume the same transport-neutral `LanPathSet` / `LanPathReconcileSnapshot`, while retaining independent projections and resource ownership.
2. `TrackingService.reconcileLanPathSnapshot()` now publishes the complete neutral `LanPathLifecycle` before attempting Chat-specific projection. Chat projection is best-effort; its failure is not allowed to veto Transfer refresh.
3. The E4 sender and receiver roles do not configure a Chat session before File Transfer discovery, pairing and payload transfer. The common topology coordinator may still project the Chat listener path plan; no Chat session/route binding is established by the test before Transfer completes.
4. The production `LanTransferSenderWorker.run()` Runnable entry is exercised. The debug harness records a compact failure diagnostic (exception class/message) and progress. A transient `paused` state during receiver process restart is treated as retry progress, not as terminal failure.
5. The test source file is created inside the production `files/lan-transfer-outbox` directory.

## Exact CI and AVD evidence

| Evidence | Result |
|---|---|
| Build APK Run #4933 / ID `52309899825` | **24/24 jobs success**, 0 failed, 0 skipped at job level |
| Python `validate-python` | **722 tests**, 3 skipped, 0 failures |
| Android `testDebugUnitTest` | **739 tests**, 0 skipped, 0 failures |
| E4 Gate 1 + Gate 2 Dual-AVD Run #224 / ID `52309899928` | **1/1 job success** |
| Gate 2 sender instrumentation | **1/1 test passed** |
| Gate 2 receiver instrumentation | **1/1 test passed** |
| Debug APK + Slim Release APK | Both built and uploaded |

The separate Android E4 process/SQLite isolation CI job in Build APK Run #4933 had 2 tests pass and 1 test skipped because of its existing emulator-startup gate. The dedicated Gate 1 + Gate 2 workflow above completed successfully; this one skipped subtest is retained as a CI caveat rather than represented as a Gate 2 failure.

Artifacts:
- Gate 1 + Gate 2 diagnostics: `18056861711`
- Android unit-test report: `18054479639`
- Android E4 process-isolation report: `18056411375`
- Debug + Slim Release APKs: `18057135686`
- Build-run dual-AVD network diagnostics: `18057535693`

## Gate 2 payload and recovery result

- Payload size: **4,194,304 bytes (4 MiB)**.
- Chunk size: **16,384 bytes**; total **256 chunks**.
- SHA-256: `59f41f46fe52079f24edc303087a25634c91bee7491b53d99695c39c4d934696`.
- Receiver persisted the first **8 chunks**, then its Android process was killed and recreated. Receiver PID changed from `6516` to `6662`; the service epoch also changed.
- The restarted receiver restored the durable partial state and completed all 256 chunks. Final SHA-256 verification passed.
- Sender Worker final progress: **256/256**.
- Gate 2 phase duration: **31.001 s**.
- Sender and receiver instrumentation each reported `OK (1 test)`.

The worker may enter a transient `paused` state while the receiver process is unavailable. The worker's existing retry path remains active; the test waits for durable progress (at least 8 chunks), tolerates that transient state, and fails only on a true `failed` state or a captured exception diagnostic. This avoids confusing normal reconnect behavior with terminal failure.

## File Transfer OFF and Chat independence

Before disabling File Transfer, each role had one TCP listener, one Pairing Control Host and one Discovery resource. The OFF assertion then verified:

- feature flag is false;
- TCP listener, Pairing Control Host, Discovery and pairing-initiator maps are empty;
- captured TCP listeners are stopped and terminated;
- captured Pairing/Discovery resources are stopped;
- associated Path Owner tokens are inactive.

Only after these assertions did the test configure Chat sessions. A Chat message sent after Transfer OFF was received successfully. Thus the test covers both directions of the intended separation: Transfer does not require a preconfigured Chat session, and Chat remains usable after Transfer-owned resources are released.

## Gate 1 and network regression evidence in the same run

- Direct guest-to-guest UDP preflight: 3.558 s.
- Production sender delivery + durable ACK: 21.369 s; receiver role total 24.438 s.
- AVD-N1 Wi-Fi loss/recovery: 5.829 s.
- AVD-N2 callback-burst/listener-boundedness: 29.759 s.
- Gate 2 file transfer: 31.001 s.
- Cleanup: best-effort 2.841 s.

## Scope and limitations

- This validates the production Transfer discovery/pairing/TCP payload path, fragmentation, durable partial state, receiver process restart and the production Worker `run()` entry on two independent AVD guests.
- The E4 harness starts the production Worker directly; it does **not** claim to exercise the complete UI/foreground `LanTransferSenderService` enqueue/queue orchestration or its production retry scheduler. The Worker retry path itself is exercised.
- AVD evidence does not establish OEM-specific STA+AP, multi-Wi-Fi, VPN, hotspot, firmware or real-radio behavior.
- No Production branch change, PR merge, deployment, APK installation, service restart, Armbian or physical-device operation was performed.
- Stage-0 remains `IN_PROGRESS / NOT EXIT`; WS-ARCH remains paused.

## Sensing, resource and energy assessment

- Production runtime: no new polling loop, recurring timer, periodic scan, worker thread, socket, listener, multicast lock or wake lock was added by this Gate 2 batch. The Worker failure diagnostic is a passive in-memory field; it adds no wakeup or recurring work.
- The common topology coordinator remains event-driven. One complete snapshot is captured per reconciliation and then projected independently to Chat and Transfer.
- File Transfer OFF releases Transfer-owned resources; shared topology sensing and Chat listener lifecycle remain available to Chat.
- The E4 instrumentation test uses bounded status polling as test orchestration only; it is not shipped runtime behavior.
- No idle CPU, wakeup, network-traffic or battery measurements were taken. **No near-zero-energy claim is made.**

## Next step

The agreed lightweight code-cost review is complete; see `DEVICE_FINDER_SHARED_PATH_SNAPSHOT_COST_REVIEW_20261228.md`. No immediate runtime cleanup is recommended. The next possible separately authorized code batch is a focused SenderService snapshot-reuse migration with API 21/22 compatibility preserved. Do not begin that migration without separate scope authorization.

## 2026-12-28 Sender NetworkSnapshot follow-on

- After Gate 2 passed, the foreground SenderService's separate path enumeration was removed. It now calls the neutral LanPathReconcileSnapshot.capture(); Worker Offer and TCP-session attempts consume one immutable NetworkSnapshot.
- Gate 2 harness was upgraded to the new per-attempt Worker contract. Its provider throws if old independent path/Network getters are called; the Gate 2 run passed with this guard active.
- API21/22 snapshot behavior is covered by tests: no getActiveNetwork() call; unique Wi-Fi may be selected, multiple Wi-Fi remains ambiguous. Multi-path retention is explicitly tested.
- Build APK Run #52319211280 passed 24/24 jobs; Python 722/3 skipped; Android unit tests 747/0 skipped. Detailed implementation/cost/boundaries: DEVICE_FINDER_SENDER_NETWORK_SNAPSHOT_REUSE_20261228.md.
- **Remaining boundary:** Gate 2 still starts production LanTransferSenderWorker.run() from the E4 harness; it does not exercise full UI/foreground SenderService enqueue/queue orchestration or its production retry scheduler. This remains explicit, not claimed covered.

