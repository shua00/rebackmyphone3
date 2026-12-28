# Device Finder — Shared LAN Path Snapshot Refactor (2026-12-28)

## Status

**CLOSED_WITH_EVIDENCE / INTEGRATION VERIFIED** for the shared snapshot refactor and the subsequent dual-AVD File Transfer Gate 2 follow-up.

- Repository: `shua00/rebackmyphone3`
- Branch: `integration/device-finder-mainline`
- Original shared-snapshot code SHA: `1cb0711927da647474861a0ae82a9ceb9067146f` (parent `fafa1be2f7f7125fb0e2d4c8e6a8479001e80d13`).
- Exact tested Integration HEAD after Gate 2 and decoupling corrections: `e9e795d134568829be139c51507e6a580f44068b`.
- The original refactor was one code commit (20 paths). The subsequent Gate 2 harness and corrections are recorded as a separate logical validation batch in `DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md`; that batch required corrective commits after CI/E4 findings.
- Production branch, PR promotion, deployment, APK installation, service restart, Armbian and physical-device operations: **not performed**.

## Problem and scope

Before this batch, Chat and File Transfer could independently enumerate the same LAN topology during one reconciliation. The Chat listener plan was also built from `LanTransferPathSet`, and Transfer refresh paths separately recaptured the path set for pairing, discovery and TCP listener updates. Besides duplicated work, multiple ConnectivityManager reads could observe different topology generations during one logical reconciliation.

The batch replaces that hidden coupling with a transport-neutral immutable snapshot. It does not change the Chat or File Transfer wire protocol, message identity, ACK semantics, pairing protocol or TCP transfer protocol.

## Resulting architecture

1. `LanPathReconcileSnapshot` captures one topology observation: one `getAllNetworks()` enumeration, one capabilities read per Network, relevant LinkProperties reads once per Network, one active-network read, and one local-interface candidate enumeration. Incomplete capture fails closed; no partial Path Set is published.
2. `LanPathSet` is the common immutable, transport-neutral path collection. `LanPathValidator` centralizes path completeness checks.
3. The neutral reconciliation coordinator publishes the complete `LanPathLifecycle` plan and retirement state once for the captured snapshot.
4. Chat independently projects `LanChatListenerPathPlan` from `LanPathSet`; the Chat plan no longer imports or accepts `LanTransferPathSet`.
5. Transfer independently consumes the same snapshot's `LanPathSet` for Pairing Control Host, Discovery and TCP listener refresh. `LanTransferPathSet` remains only as a compatibility adapter delegating to the common Path Set; it does not own discovery.
6. When File Transfer is OFF, Transfer-owned Pairing Control Host, pairing initiators, Discovery and TCP listener resources are stopped before any Transfer-only capture. The shared topology snapshot remains available to Chat. When ON, Transfer consumers use the already-captured Path Set.
7. If multiple Wi-Fi Networks make Chat's primary selection ambiguous, the full captured Path Set remains available to Transfer. Chat retains its prior primary only if that identity is still present; it does not choose an arbitrary new primary.

## Changed paths

20 paths: `TrackingService.java`; new `LanPathReconcileSnapshot.java`, `LanPathSet.java`, `LanPathValidator.java`; Chat plan and Transfer compatibility adapter/selector; snapshot and Chat-plan tests; E4 cross-process harness; four existing TrackingService Android test fixtures migrated to the common Path Set; and five Python source-contract tests updated to assert the new coordinator boundary.

## Validation — exact tested SHA

| Evidence | Result |
|---|---|
| Build APK Run #4927 / ID `52293637594` | **24/24 jobs success**, 0 failed, 0 skipped |
| Python `validate-python` | **720 tests**, 3 skipped, 0 failures |
| Android `testDebugUnitTest` | **739 tests**, 0 skipped, 0 failures |
| Android E4 process/SQLite isolation | 3 tests, 1 skipped, 0 failures |
| E4 Gate 1 Dual-AVD Production Delivery Run #219 / ID `52293637535` | **1/1 job success** |
| Debug APK / Slim Release APK | Both built and uploaded |

Artifacts:
- Android unit-test report: `18050715259`
- Android E4 process-isolation report: `18050075551`
- Diagnostic Debug + Slim Release APKs: `18049472271`
- Build-run dual-AVD network diagnostics: `18047774232`
- E4 Gate 1 diagnostics: `18049826274`

### E4 details

- Two independent AVD guests passed direct guest-to-guest UDP echo.
- `productionLongMessageDeliveryAcrossIndependentAvds` passed on sender and receiver.
- `wifiCallbackBurstsKeepListenerStateBounded` passed.
- Independent-process/SQLite tests passed for production UDP + ACK gates, separate process/SQLite ledgers, and completed Inbox recovery after receiver-process death; one additional case was skipped by the existing test gate.
- Phase timings from the Gate 1 diagnostics: receiver startup/role-ready 1.212 s; sender delivery + durable ACK 20.994 s; receiver role total 22.933 s; AVD-N1 Wi-Fi loss/recovery 5.509 s; AVD-N2 callback-burst scenario 29.387 s. Cleanup was best-effort 3.008 s.

## Regression and evidence boundaries

- All existing Android unit tests passed, including the Transfer discovery, pairing, path selection, TCP listener/session, frame codec and store suites.
- Existing Python service and source-contract suite passed in full.
- E4 confirms Chat production UDP/ACK behavior and callback/listener boundedness on independent AVD processes.
- **Gate 2 follow-up now closed:** a dedicated dual-AVD Discovery → Pairing → TCP payload → 256-chunk completion → receiver process restart after 8 durable chunks → final SHA-256 verification passed. File Transfer OFF resource release and Chat-after-OFF delivery also passed. See `DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md`.
- **Remaining boundary:** the Gate 2 harness drives production `LanTransferSenderWorker.run()` and the production Transfer data path; it does not claim the full UI/foreground `LanTransferSenderService` enqueue/queue orchestration. No OEM/physical STA+AP, multi-Wi-Fi, VPN, hotspot or real-radio behavior is established.
- No OEM/physical-device STA+AP, multi-Wi-Fi, VPN, hotspot or real-radio behavior is established by AVD evidence.

## Sensing, resource and energy assessment

- Event-driven only: existing network callbacks and explicit feature-toggle/user actions trigger reconciliation. No new polling loop, recurring timer, periodic scan, worker thread, wake lock, multicast lock, socket or listener was added.
- Per reconciliation, Chat and Transfer now share one topology capture rather than separately re-enumerating Networks/LinkProperties/interface candidates.
- Transfer OFF releases Transfer-owned sockets/listeners/discovery/initiators; Chat's shared topology sensing remains because Chat still requires it. The OFF path does not initiate an extra Transfer-only topology capture.
- AVD callback-burst/listener-boundedness and snapshot single-capture tests are useful proxies, not direct idle CPU, wakeup, network-traffic or battery measurements. **No near-zero-energy claim is made.**

## Follow-up

The agreed lightweight code-cost review is complete; see `DEVICE_FINDER_SHARED_PATH_SNAPSHOT_COST_REVIEW_20261228.md`. No immediate runtime simplification is recommended. The largest remaining reuse gap is the SenderService's independent path enumeration; a future separately authorized batch may migrate it to one neutral snapshot per worker network-attempt boundary while preserving API 21/22 compatibility.

Stage-0 remains `IN_PROGRESS / NOT EXIT`; WS-ARCH remains paused.

## SenderService follow-up completed（2026-12-28）

The previously recorded SenderService enumeration gap is closed for Worker network attempts. SenderService now uses LanPathReconcileSnapshot.capture(); the Worker receives one immutable snapshot per Offer/TCP-session attempt. API21/22 does not call getActiveNetwork(); multiple Wi-Fi networks remain ambiguous. Multi-path retention is explicitly tested.

The SenderService LanTransferPathSet.select() call is removed. Keep the adapter and its compatibility tests until a complete reference audit and test migration to neutral LanPathSet are finished. Gate 2 E4 remains reusable and passed with old independent Worker getters configured to throw.

See DEVICE_FINDER_SENDER_NETWORK_SNAPSHOT_REUSE_20261228.md for full LOC, CI, AVD and remaining boundaries. The full foreground SenderService queue/retry orchestration is not claimed E2E-covered. 3-AVD remains deferred; current host workflow is still two fixed serials.

