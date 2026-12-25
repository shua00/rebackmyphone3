# PR #19 Full 173-File Absorption Ledger

> Ledger state: COMPLETE AS AN INVENTORY; absorption state: PARTIAL. Every changed path has an explicit disposition and next action. This does not mean PR #19 is fully absorbed or merged.

## 1. Fixed audit baseline

- PR #19: OPEN / DRAFT; source branch `test/stage0-cross-platform-faults-20261218`; target `integration/device-finder-mainline`; not merged.
- PR source SHA: `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`.
- Integration branch HEAD audited: `a5dda4174f0ca779728ca1deaf7e092f70313d0a`.
- Production authority HEAD at audit start: `55bdcb1f387659509dbe1c7bc10ab3ab6958b568`.
- PR size: 1,407 commits, 173 changed files, +33,134 / -2,109.
- Full source/integration tree comparison: 2 exact blob matches, 85 same-path divergent blobs, 86 source paths absent at the same path in integration.

Important: tree comparison is only a path/blob inventory. A different or missing path does not by itself prove a feature is absent; semantic equivalents, renamed owners and prior selective commits are recorded in dispositions. A test passing does not prove a source-only scenario is covered.

## 2. Disposition counts

| Code | Files |
|---|---:|
| A1 | 2 |
| A2 | 2 |
| D1 | 3 |
| D2 | 3 |
| D3 | 4 |
| D4 | 8 |
| D5 | 1 |
| D6 | 5 |
| D7 | 1 |
| E1 | 28 |
| F1 | 13 |
| P1 | 3 |
| P10 | 26 |
| P11 | 2 |
| P12 | 4 |
| P13 | 10 |
| P14 | 1 |
| P15 | 2 |
| P2 | 4 |
| P3 | 2 |
| P4 | 2 |
| P5 | 3 |
| P6 | 4 |
| P7 | 2 |
| P8 | 6 |
| P9 | 7 |
| R2 | 1 |
| R3 | 2 |
| R4 | 1 |
| R5 | 2 |
| S1 | 1 |
| S2 | 2 |
| T1 | 11 |
| T2 | 4 |
| W1 | 1 |

## 3. Disposition code legend

| Code | Disposition |
|---|---|
| A1 | Exact blob already present; no re-absorption. |
| A2 | NSP-01 and NSP-02 integrated; Service publication gate and real Android adapter verified on dual AVDs. |
| R2 | TrackingService whole-file replacement rejected; selective semantics only. |
| S1 | Source FileLogger superseded by mainline batched logger; ZL-03 D already landed. |
| S2 | FragmentWindowPolicy superseded by mainline Builder and payload cache. |
| R3 | Keep mainline retry timing/ownership; source values not adopted. |
| R4 | Keep evolved mainline store; Outbox eligibility is separate. |
| R5 | Keep mainline receive coordinator; source loader seam not required. |
| D1 | Outbox eligibility accepted design, implementation pending; complete 200-row snapshot, message eligibility then target admission, max 9; no keyset paging. |
| D2 | Peer miss/backoff accepted design, implementation pending; one scheduler/reservation and unified peer state. |
| F1 | Peer Discovery/Recovery fusion already reviewed; no standalone source helper copies or design restart. |
| D3 | Hotspot state-machine/registration-fence direction accepted; implementation/OEM validation pending. |
| P1 | AP broadcast ingress port ownership/alternate-port behavior pending. |
| P2 | Listener path admission/readiness/registration-fence delta pending. |
| P3 | Fragment retry dispatcher delta pending. |
| P4 | Transmit-order gate delta pending. |
| P5 | Build identity helper/fields pending separate review. |
| P6 | chat/server2/lan_p2p_core Stage-0 runtime lifecycle/ports/recovery supervision pending. |
| D5 | Rescue2 ADB/device-selection/diagnostic expansion deferred outside LAN core. |
| P7 | Point-to-point/VPN tunnel exclusion pending. |
| P8 | Accepted cross-platform Stage-0 tests not yet integrated; pair with matching runtime and CI. |
| D6 | Armbian preflight/package deferred to final smoke. |
| W1 | Retain integration workflow; add only selected Stage-0 jobs with matching runtime. |
| E1 | Source docs are evidence only; production branch remains authority. |
| P9 | INIT-04 wake/re-entry/receiver lifecycle delta pending. |
| P10 | Path/Listener/Route snapshot-currentness, instance-token, fresh-route, retry/backoff and binder deltas pending. |
| P11 | Keep current BroadcastIngressPolicy; AP/alternate-port/source constraints pending. |
| P12 | Keep current diagnostic pipeline; build-identity/report metadata pending. |
| P13 | Android Service integration/race/stress/receive tests pending mapping. |
| P14 | Three-node peer path-migration and retired-path ACK recovery tests pending. |
| P15 | ACK ingress ownership assertion separating peer marker from authenticated route binding pending. |
| D4 | Diagnostic bundle/schema/ADB tests deferred; current DiagnosticReport pipeline retained. |
| D7 | Peripheral Device Admin UI flow deferred. |
| T1 | Current same-path test retained; source variant is not a replacement. |
| T2 | Covered/superseded by current Android tests or E4 CI gates. |
| T3 | No same-path current test; test-to-runtime mapping pending. |
| R1 | Retain current integration implementation; source blob is divergent. |

## 4. Functional-domain decisions

| Domain | Final disposition | Integration mapping / remaining boundary |
|---|---|---|
| Wi-Fi NetworkCallback filter | Exact absorbed | `LanNetworkEventFilter.java` and its test have exact blobs; TrackingService callback hookup is a separately fused mainline change. Build #4541 Attempt 3 and E4 #55 were recorded as passing. |
| NetworkSnapshotProvider | NSP-01 + NSP-02 absorbed and verified | Provider capture/assembly remains on the current `NetworkReader` seam. NSP-02 wires `TrackingService.buildNetworkSnapshot()` through Provider, serializes capture-sequence allocation/publication under `NETWORK_STATE_LOCK`, publishes Generation only for the latest complete capture, and removes process-wide IP backfill from report construction. Three Service integration tests pass; dual-AVD API30 real `AndroidNetworkReader` reports WIFI/wlan0 and the exact guest IPv4 on both devices. |
| Hotspot | Design accepted, implementation pending | Preserve source state-machine plus registration-fence direction. Do not copy whole TrackingService; complete bounded state/lease/receiver slice and validate on AVD/OEM. |
| Fragment window | Source policy rejected/superseded | Keep `LanChatFragmentWindowBuilder` and payload cache. Do not add `LanChatFragmentWindowPolicy` in parallel. `LanChatFragmentRetryDispatcher` is a separate unreviewed delta and remains pending. |
| Outbox eligibility | Design accepted, implementation pending | Complete 200-row bounded snapshot; message-level eligibility after snapshot; target-level admission owns route/ACK/attempt/endpoint; max 9 messages per pass; no keyset paging. Default TTL 7 days; terminal-history retention separate; reuse existing manual cleanup entry; capacity pools/fairness remain deferred. |
| Peer Discovery/Recovery | Prior fusion review retained | One Outbox timer, event-driven wake, reservation/rollback, unified peer miss ownership; one authenticated failure counted once; one peer recovery cannot clear another peer's backoff; path invalidation is not peer-offline; broadcast discovery is separately counted. No standalone source helper classes are copied or re-designed here. |
| TrackingService | Whole-file replacement rejected | Keep integration implementation. Only selected method/semantic changes may be fused under explicit test gates. |
| Path / Listener / Route | Mainline retained; bounded deltas pending | Source-only deltas include snapshot-currentness/fingerprint, listener instance token/readiness, fresh-only peer route lookup, dispatch-failure accounting, retry/backoff, and path role/binder seams. Keep current generation/lease/dispatch owners until each delta is mapped and tested. |
| Broadcast ingress / transmit order | Targeted review pending | Existing BroadcastIngressPolicy remains; port ownership/alternate-port constraints and transmit-order gate have no final recorded disposition. |
| Python Stage-0 runtime and tests | Selective candidates pending | `chat.py`, `server2.py`, `lan_p2p_core.py` and cross-platform lifecycle/real-socket tests are candidates; integrate only with matching Windows/POSIX process tests and CI. |
| Rescue2 / diagnostics / build identity | Deferred or separately scoped | Keep current DiagnosticReport pipeline. Bundle exporter, ADB multi-device diagnostics, and build identity metadata are not prerequisites for LAN core closure. |
| Armbian package/preflight | Deferred | Windows/CI remains primary; Armbian candidate packaging/preflight is reserved for final smoke only. |
| PR documentation | Evidence only | Do not copy source docs into integration. Production branch documents remain authoritative; decisions are summarized here. |

## 5. Source-only test deltas found during same-path comparison

- `tests/test_lan_p2p_core.py`: 28 source-only Stage-0 lifecycle/recovery tests; current integration version also has 8 current-only tests. Keep the larger current suite and selectively add source scenarios only with the corresponding runtime slice.
- `tests/test_lan_p2p_three_node_simulator.py`: 5 source-only scenarios for both peers migrating to a new LAN path, stable recipient set, path preservation and retired-path ACK recovery.
- `tests/test_lan_p2p_network_paths.py`: 1 source-only test for excluding a point-to-point tunnel even when an adapter reports broadcast.
- `tests/test_lan_chat_ingress_ownership_contract.py`: 1 source-only assertion separating peer compatibility marker from authenticated path/route binding.
- `tests/test_lan_hotspot_event_contract.py`: 3 source-only shared-snapshot/coordinator-cancellation cases.
- `tests/test_lan_secondary_listener_contract.py`: 8 source-only AP readiness, alternate-port, receive-only ingress, revoke-before-close and bounded bind-retry cases.
- `tests/test_lan_transfer_event_driven_contract.py`: 3 source-only shared-reconcile-lock/snapshot cases.
- `tests/test_server2_active_peer_discovery_ui.py`: 1 source-only limited-broadcast fallback case.
- `LanChatListenerRetryBackoffTest.java`: 4 source-only retry-budget/reset cases; keep the current test file and map missing behavior in the path/listener batch.
- `LanChatStorePersistenceTest.java`: 5 source-only reservation/path cases and 5 current-only cases. The current final-SHA suite has 39 tests, including `finalMessageAckCompletesFragmentBitmapWhenLastFragmentAckRaces`; do not replace it with the source test file.
- `tests/test_lan_transfer_discovery.py` and `tests/test_lan_multi_peer_acceptance.py`: test method names match the current versions; keep the current integration files.

## 6. AVD batch evidence on the audited integration SHA

> **Numbering correction (2026-12-25):** Run ID `51685111361` is GitHub Build **#4552**, not #4553. The previous #4553 label in this ledger was a documentation error. The run completed successfully with all 10 jobs successful. The matching E4 Gate 1 run `51685111266` is workflow run #65 and also completed successfully. This correction is scoped to that historical Run ID only: the later, distinct Run ID `51689603108` is a real Build **#4553** for the NSP-02 implementation batch.

- Final tested integration SHA: `a5dda4174f0ca779728ca1deaf7e092f70313d0a`.
- Build #4552 / Run `51685111361`: 10/10 Jobs success.
- E4 Gate 1 #65 / Run `51685111266`: success; sender and receiver instrumentation each report `OK (1 test)` for `productionLongMessageDeliveryAcrossIndependentAvds`; diagnostic artifact `17808619152`.
- Unit-test artifact `17808811751`: `LanChatStorePersistenceTest` 39/39, failures=0, errors=0; final-fragment ACK race test is present and passed.
- Process-isolation artifact `17809096627`: both `servicesRunInDifferentProcessesWithIndependentSqliteLedgers` and `completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch` are present and passed.
- Dual-AVD topology smoke: both guests published Wi-Fi Network 100 with local address and peer route in LinkProperties; direct guest-to-guest UDP echo passed. The callback/readiness wait is test Harness only.
- Coverage boundary: fixed Wi-Fi/API 30 dual-AVD delivery does not establish VPN, hotspot/STA+AP, active network switching, system Path-A-to-B fallback, natural discovery end-to-end, or Listener ACK-revoke race coverage.
- No production runtime change was made in BATCH-AVD-01. No PR #19 merge was performed.

## 6.1 P19-NSP-02 final evidence (2026-12-25)

- Final integration SHA: `bdb9549ca8eeaf8ae31ef5758bc5518e352d28ba`.
- Build #4556 / Run `51690112082` on SHA `6b241cb7cdf3c1f2dbc8d0598db3b25243e7daeb`: 10/10 Jobs success; E4 Gate 1 #68 / Run `51690112028`: success.
- Build #4557 / Run `51690329842` on final SHA `bdb9549...`: 10/10 Jobs success; E4 Gate 1 #69 / Run `51690329886`: success.
- Unit-test artifact `17810781548`: 96 suites, 623 tests, 0 failures, 0 errors; `TrackingServiceNetworkSnapshotIntegrationTest` 3/3 passed. Build #4556 artifact `17811320237` independently reported the same 623/0/0.
- Real Android adapter on Gate 1 #69: receiver `WIFI / wlan0 / 10.0.2.17`, sender `WIFI / wlan0 / 10.0.2.16`, gateway `10.0.2.2`; both values matched the actual AVD guest `wlan0` IPv4. Sender `validated=false`, receiver `validated=true`; both snapshots complete.
- Gate 1 #69 delivered two 2700-character messages per direction/role test, each 9 fragments with ACK bitmap `111111111`; sender Outbox status `acked`, receiver Inbox committed. Process isolation and SQLite ledgers passed.
- Failure history retained: #4553 and #4554 failed the obsolete Python source contract; contract updated to Provider ownership and passed in #4555 onward. #4555 attempt 1 topology UDP echo failed; attempt 2 passed. Build #4556 and #4557 topology smoke passed. No failure was hidden or deleted.
- Coverage boundary: AVD validates API30 Wi-Fi adapter and Service publication behavior, not VPN/mobile/Hotspot/OEM network behavior. Those remain separate NET-CB/Hotspot/real-device work.
- No production runtime change; no PR #19 merge.

## 7. Next execution order

1. `P19-OUTBOX-ELIGIBILITY`: implement only the accepted minimum message-level eligibility + target-level admission contract; no capacity pools or keyset paging.
2. `P19-PEER-DISCOVERY-RECOVERY`: implement the already reviewed unified peer-state/backoff fusion; no second timer or standalone competing owner.
3. `P19-HOTSPOT-LISTENER-FENCE`: implement the accepted source state-machine/registration-fence direction with AVD and OEM acceptance.
4. `P19-STAGE0-CROSSPLATFORM`: integrate real-socket E2E, recovery scan, listener process isolation, and Windows/POSIX server2 lifecycle tests with their runtime changes.
5. Review remaining path-snapshot/instance-token/fresh-route, broadcast-port, fragment-retry, transmit-order, INIT-04 and build-identity deltas only as bounded batches. Diagnostics bundle and Armbian packaging remain deferred.

## 8. Complete file-level register (173/173)

Tree comparison values: `EXACT` = same blob; `DIFFERENT` = same path exists but blob differs; `MISSING` = no same path in integration. Disposition is semantic and takes precedence over this raw tree status.

| # | PR source path | Source blob | Integration blob | Path comparison | Disposition | File-specific note |
|---:|---|---|---|---|---|---|
| 1 | `.github/workflows/build.yml` | `147194f0a2fa` | `a10a5ec34523` | DIFFERENT | W1 | Keep current workflow; add only selected Stage-0 jobs with matching runtime. |
| 2 | `app/build.gradle` | `f9158893c815` | `aa609d080b1f` | DIFFERENT | P5 | Build identity build configuration/helper pending separate review. |
| 3 | `app/src/main/java/com/example/devicefinder/BootReceiver.java` | `847b50fc3158` | `aaa24392db81` | DIFFERENT | P9 | INIT-04 wake/re-entry receiver delta not finally disposed. |
| 4 | `app/src/main/java/com/example/devicefinder/BuildInfo.java` | `0d935533da73` | `e5c6b1e3e4ab` | DIFFERENT | P5 | Build identity fields absent/divergent; separate review, not LAN runtime absorption. |
| 5 | `app/src/main/java/com/example/devicefinder/DialerReceiver.java` | `887e7dde0e5c` | `b2f7ead7498f` | DIFFERENT | P9 | INIT-04 recovery wake/action delta not finally disposed. |
| 6 | `app/src/main/java/com/example/devicefinder/DirectedChallengeAdmissionRegistry.java` | `a6361663c559` | — | MISSING | F1 | Peer Discovery/Recovery fusion previously reviewed; no standalone helper copy. |
| 7 | `app/src/main/java/com/example/devicefinder/FileLogger.java` | `e0a0caa6c46f` | `b0dbc3592726` | DIFFERENT | S1 | Source version superseded by the more advanced mainline batched logger; ZL-03 D already landed. |
| 8 | `app/src/main/java/com/example/devicefinder/KeepAliveJobService.java` | `532c2219f902` | `8564efea8390` | DIFFERENT | P9 | INIT-04 keepalive retry/re-entry delta not finally disposed. |
| 9 | `app/src/main/java/com/example/devicefinder/LanAdaptiveRouteSelector.java` | `66750346e66c` | `b87b4e3d60a5` | DIFFERENT | P10 | Source fresh peer-route binding selection delta pending. |
| 10 | `app/src/main/java/com/example/devicefinder/LanChatBroadcastIngressPolicy.java` | `aafbd1af89a0` | `e9a29e1ee55c` | DIFFERENT | P11 | Keep current ingress policy; AP/alternate-port/source constraints need targeted port/lease review. |
| 11 | `app/src/main/java/com/example/devicefinder/LanChatBroadcastIngressPortPolicy.java` | `f825cf6254d3` | — | MISSING | P1 | No final prior disposition; alternate-port ownership and receive-only AP ingress need targeted review. |
| 12 | `app/src/main/java/com/example/devicefinder/LanChatDispatchContext.java` | `817381be7232` | `4ab22200e67a` | DIFFERENT | P10 | Source matchesCurrentSnapshot guard delta pending. |
| 13 | `app/src/main/java/com/example/devicefinder/LanChatFragmentReceiveCoordinator.java` | `d6e35a8d4ec3` | `b5c7ba71304a` | DIFFERENT | R5 | Keep mainline receive coordinator; source primarily adds a loader test seam. |
| 14 | `app/src/main/java/com/example/devicefinder/LanChatFragmentRetryDispatcher.java` | `649563616d40` | — | MISSING | P3 | No final prior disposition; compare with current receive coordinator, dispatch gate and ACK continuation. |
| 15 | `app/src/main/java/com/example/devicefinder/LanChatFragmentWindowPolicy.java` | `2221dd8965d4` | — | MISSING | S2 | Superseded by LanChatFragmentWindowBuilder plus payload cache. |
| 16 | `app/src/main/java/com/example/devicefinder/LanChatListenerInstance.java` | `c53aa7d9d2f8` | `8d436b7374d8` | DIFFERENT | P10 | Source ingressReady/startup grace delta pending. |
| 17 | `app/src/main/java/com/example/devicefinder/LanChatListenerPathAdmissionPolicy.java` | `89ddeeb9d6a1` | — | MISSING | P2 | No final prior disposition; compare with current ListenerRuntime/Lease before adoption. |
| 18 | `app/src/main/java/com/example/devicefinder/LanChatListenerPathPlan.java` | `0da63fc52939` | `a4c927f2a7a6` | DIFFERENT | P10 | Source listener instance-token delta pending. |
| 19 | `app/src/main/java/com/example/devicefinder/LanChatListenerRetryBackoff.java` | `dd9187578187` | `64316f821b7d` | DIFFERENT | P10 | Source bounded retry/failure reset delta pending. |
| 20 | `app/src/main/java/com/example/devicefinder/LanChatOutboxEligibilityPolicy.java` | `183d7d8fe73e` | — | MISSING | D1 | Accepted design, not implemented: complete 200-row snapshot, message eligibility then target admission, max 9; no keyset paging. |
| 21 | `app/src/main/java/com/example/devicefinder/LanChatPathDatagramSender.java` | `49f4fc5ee15a` | `8ad34ea00bd2` | DIFFERENT | P10 | Source target DispatchGuard delta pending against current LanDispatchGate. |
| 22 | `app/src/main/java/com/example/devicefinder/LanChatPathRegistry.java` | `3b1172f97850` | `8b39a146f8e7` | DIFFERENT | P10 | Source fresh-route-only lookup and dispatch-failure accounting delta pending. |
| 23 | `app/src/main/java/com/example/devicefinder/LanChatRetryPolicy.java` | `cecaaa6da98c` | `a910099952ff` | DIFFERENT | R3 | Keep mainline timing/ownership policy; source timing values conflict with chosen single scheduler/reservation. |
| 24 | `app/src/main/java/com/example/devicefinder/LanChatStore.java` | `ab27b72feb19` | `493d3132fcb8` | DIFFERENT | R4 | Keep evolved mainline store/Outbox/fragment ledger; eligibility remains a separate accepted design. |
| 25 | `app/src/main/java/com/example/devicefinder/LanChatTransmitOrderGate.java` | `8a2d2a18816b` | — | MISSING | P4 | No final prior disposition; verify whether current dispatch executor/gate already supplies per-peer order. |
| 26 | `app/src/main/java/com/example/devicefinder/LanHotspotState.java` | `90920f1d50c3` | — | MISSING | D3 | Hotspot state-machine plus registration-fence direction accepted; implementation pending. |
| 27 | `app/src/main/java/com/example/devicefinder/LanNetworkEventFilter.java` | `f132f0df2dea` | `f132f0df2dea` | EXACT | A1 | Exact source blob already present. |
| 28 | `app/src/main/java/com/example/devicefinder/LanNetworkPath.java` | `d8a4fdcc0358` | `c7706047a283` | DIFFERENT | P10 | Source explicit path Role classification delta pending. |
| 29 | `app/src/main/java/com/example/devicefinder/LanPathLifecycle.java` | `4aaecbc6948e` | `d82042b0fb04` | DIFFERENT | P10 | Source path-snapshot fingerprint/currentness delta pending. |
| 30 | `app/src/main/java/com/example/devicefinder/LanPathResourceOwner.java` | `5ab293933aad` | `1de8c516333b` | DIFFERENT | P10 | Source matchesCurrentSnapshot owner guard delta pending. |
| 31 | `app/src/main/java/com/example/devicefinder/LanPeerDiscoveryBackoff.java` | `cba7683d3390` | — | MISSING | D2 | Accepted peer-miss/backoff design, implementation pending; one scheduler/reservation, no second timer. |
| 32 | `app/src/main/java/com/example/devicefinder/LanPeerHelloDeduplicator.java` | `52eb2de66707` | — | MISSING | F1 | Peer Discovery/Recovery fusion previously reviewed; no standalone helper copy. |
| 33 | `app/src/main/java/com/example/devicefinder/LanPeerRecoveryProbePlan.java` | `f7594232eedb` | — | MISSING | F1 | Peer Discovery/Recovery fusion previously reviewed; no standalone helper copy. |
| 34 | `app/src/main/java/com/example/devicefinder/LanPeerRouteAdmissionPolicy.java` | `0ed15b6c78c8` | — | MISSING | F1 | Peer Discovery/Recovery fusion previously reviewed; no standalone helper copy. |
| 35 | `app/src/main/java/com/example/devicefinder/LanSocketBinding.java` | `3777f6bc0aa7` | `0cb4cbc1c960` | DIFFERENT | P10 | Source Android socket-binder test seam/bind-order delta pending. |
| 36 | `app/src/main/java/com/example/devicefinder/LanTransferPathSet.java` | `c947c3b05c82` | `a4791169baf9` | DIFFERENT | P10 | Source primaryWifiNetwork/route fingerprint delta pending. |
| 37 | `app/src/main/java/com/example/devicefinder/MainActivity.java` | `a11ecb076fdd` | `673f43c3b6d2` | DIFFERENT | P9 | INIT-04 UI/re-entry delta not finally disposed. |
| 38 | `app/src/main/java/com/example/devicefinder/MyAccessibilityService.java` | `6522ddf5c6e2` | `2c283cff15eb` | DIFFERENT | P9 | INIT-04 wake/re-entry delta not finally disposed. |
| 39 | `app/src/main/java/com/example/devicefinder/NetworkSnapshotProvider.java` | `f400285175d0` | `cab86e138943` | DIFFERENT | A2 | NSP-01/02 integrated; real Android adapter exercised on both API30 AVDs; Provider seam retained. |
| 40 | `app/src/main/java/com/example/devicefinder/SmsReceiver.java` | `a778496c0b50` | `6efd51f4bf47` | DIFFERENT | P9 | INIT-04 SMS wake/re-entry delta not finally disposed. |
| 41 | `app/src/main/java/com/example/devicefinder/TrackingService.java` | `8aeaad3e9481` | `b3002c4393d2` | DIFFERENT | R2 | Whole-file source replacement rejected; NSP-02 Provider-backed snapshot, serialized latest-complete Generation publication and no global IP backfill selectively integrated. |
| 42 | `app/src/main/java/com/example/devicefinder/diagnostics/DiagnosticBundleExporter.java` | `67ebb09e87e8` | — | MISSING | D4 | Bundle exporter absent; defer until a concrete diagnostic need. |
| 43 | `app/src/main/java/com/example/devicefinder/diagnostics/DiagnosticHistoryActivity.java` | `1579083e376b` | `0078042d8d63` | DIFFERENT | P12 | Keep current diagnostic UI; source metadata additions pending. |
| 44 | `app/src/main/java/com/example/devicefinder/diagnostics/DiagnosticJsonReport.java` | `fff81474fddc` | `ef3678b86e11` | DIFFERENT | P12 | Keep current report model; source build-identity metadata pending. |
| 45 | `app/src/main/java/com/example/devicefinder/diagnostics/DiagnosticReportRenderer.java` | `80e3c47ab66a` | `865c8fa68e2d` | DIFFERENT | P12 | Keep current renderer; source report metadata pending. |
| 46 | `app/src/main/java/com/example/devicefinder/diagnostics/DiagnosticRun.java` | `4caad86bd360` | `63ef0ca2eb75` | DIFFERENT | P12 | Keep current run model; source metadata additions pending. |
| 47 | `app/src/test/java/com/example/devicefinder/DirectedChallengeAdmissionRegistryTest.java` | `c55e5cc023a0` | — | MISSING | F1 | Map to existing admission owners in the authorized peer batch; do not recreate source registry. |
| 48 | `app/src/test/java/com/example/devicefinder/DirectedChallengeAdmissionServiceTest.java` | `2e418d28d09c` | — | MISSING | F1 | Map to existing admission owners in the authorized peer batch. |
| 49 | `app/src/test/java/com/example/devicefinder/LanAdaptiveRouteSelectorTest.java` | `5a042d4343ef` | `f95d0405c988` | DIFFERENT | P10 | Source fresh-route-only selection delta pending. |
| 50 | `app/src/test/java/com/example/devicefinder/LanChatAckIngressReceiptTest.java` | `d562249d6c12` | `cc9973f06325` | DIFFERENT | P15 | Source ACK route/peer-marker ownership assertion remains a targeted gap. |
| 51 | `app/src/test/java/com/example/devicefinder/LanChatBroadcastIngressPolicyTest.java` | `0c10185b0ca4` | `60bf4a63ed1b` | DIFFERENT | P11 | Keep current tests; source AP ingress constraints remain pending. |
| 52 | `app/src/test/java/com/example/devicefinder/LanChatBroadcastIngressPortPolicyTest.java` | `e65cb9babb75` | — | MISSING | P1 | Port-policy test pending with its unadopted helper. |
| 53 | `app/src/test/java/com/example/devicefinder/LanChatDispatchContextTest.java` | `7b0c44089d2d` | `65d214e997ad` | DIFFERENT | P10 | Source current-snapshot dispatch guard delta pending. |
| 54 | `app/src/test/java/com/example/devicefinder/LanChatFragmentReceiveCoordinatorTest.java` | `289fd722e707` | `03cd45db614a` | DIFFERENT | R5 | Keep mainline coordinator tests; source loader seam is not required for current production path. |
| 55 | `app/src/test/java/com/example/devicefinder/LanChatFragmentRetryDispatcherTest.java` | `a7d4282f06ef` | — | MISSING | P3 | Fragment retry dispatcher test pending targeted review. |
| 56 | `app/src/test/java/com/example/devicefinder/LanChatFragmentWindowPolicyTest.java` | `a161c7f9d448` | — | MISSING | S2 | Do not add parallel policy test; mainline Builder/cache tests are authoritative. |
| 57 | `app/src/test/java/com/example/devicefinder/LanChatListenerInstanceTest.java` | `9f87e93ef14a` | `1b9f0be1a1ce` | DIFFERENT | P10 | Source ingress-ready/startup-grace delta pending. |
| 58 | `app/src/test/java/com/example/devicefinder/LanChatListenerPathAdmissionPolicyTest.java` | `17d232f5f35c` | — | MISSING | P2 | Listener admission test pending with bounded path/lease review. |
| 59 | `app/src/test/java/com/example/devicefinder/LanChatListenerPathPlanTest.java` | `3c72a9892114` | `d19644c4d024` | DIFFERENT | P10 | Source instance-token/currentness delta not covered by identical test names; keep current test and map delta. |
| 60 | `app/src/test/java/com/example/devicefinder/LanChatListenerRetryBackoffTest.java` | `1a2fa35ec6d0` | `297960d63844` | DIFFERENT | P10 | Four source-only retry-budget/reset cases remain for bounded path/listener review. |
| 61 | `app/src/test/java/com/example/devicefinder/LanChatListenerRuntimeTest.java` | `06b3b27d15a9` | `2881c7dd2cde` | DIFFERENT | P10 | Keep current runtime tests; source lease/readiness delta remains bounded review. |
| 62 | `app/src/test/java/com/example/devicefinder/LanChatOutboxEligibilityPolicyTest.java` | `82a0f77cc836` | — | MISSING | D1 | Accepted Outbox eligibility design test pending implementation. |
| 63 | `app/src/test/java/com/example/devicefinder/LanChatPathRegistryTest.java` | `0d0da4ca6fea` | `767f654cf7d3` | DIFFERENT | P10 | Source fresh-route lookup/dispatch-failure accounting delta pending. |
| 64 | `app/src/test/java/com/example/devicefinder/LanChatPendingReceiveTest.java` | `b9eb26ae0da5` | — | MISSING | P13 | Pending receive test pending mapping to current receive coordinator. |
| 65 | `app/src/test/java/com/example/devicefinder/LanChatRecoveryConcurrencyIntegrationTest.java` | `de7290539fa4` | — | MISSING | F1 | Peer recovery integration coverage belongs to the already reviewed fusion batch. |
| 66 | `app/src/test/java/com/example/devicefinder/LanChatRetryPolicyTest.java` | `6d5247f5343d` | `832f2b3077a2` | DIFFERENT | R3 | Keep mainline retry-policy tests; source timing variant is not a replacement. |
| 67 | `app/src/test/java/com/example/devicefinder/LanChatStoreCachedRouteTest.java` | `31dbc99a8138` | `23db7b203748` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 68 | `app/src/test/java/com/example/devicefinder/LanChatStorePersistenceTest.java` | `ee15a59dd22b` | `ac7d210d5019` | DIFFERENT | P10 | Five source-only reservation/path cases remain; keep current 39-test suite and its final-ACK race test. |
| 69 | `app/src/test/java/com/example/devicefinder/LanChatTargetDatagramDispatcherTest.java` | `c93f2ca2fc67` | `78a178b7c0ef` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 70 | `app/src/test/java/com/example/devicefinder/LanChatTransmitOrderGateTest.java` | `7d4ed6395eb2` | — | MISSING | P4 | Transmit-order gate test pending targeted review. |
| 71 | `app/src/test/java/com/example/devicefinder/LanHotspotStateTest.java` | `c864911c4cfd` | — | MISSING | D3 | Hotspot state-machine test pending implementation. |
| 72 | `app/src/test/java/com/example/devicefinder/LanMultiNetworkLifecycleStressTest.java` | `45957d0016a3` | — | MISSING | P13 | Source multi-network stress test has no exact current equivalent. |
| 73 | `app/src/test/java/com/example/devicefinder/LanNetworkEventFilterTest.java` | `04a80dae46d8` | `04a80dae46d8` | EXACT | A1 | Exact source blob already present. |
| 74 | `app/src/test/java/com/example/devicefinder/LanNetworkPathTest.java` | `ac835853f6b9` | `eb922aa3a365` | DIFFERENT | P10 | Source path-role classification delta pending. |
| 75 | `app/src/test/java/com/example/devicefinder/LanNetworkSnapshotBuilderTest.java` | `92af5e952dbd` | — | MISSING | A2 | Source test file not copied; its capture/assembly semantics map to current Provider tests plus the new Service publication tests and Gate 1 real-adapter smoke. |
| 76 | `app/src/test/java/com/example/devicefinder/LanPathLifecycleTest.java` | `7fd4fd1375cb` | `ad1d57fdd396` | DIFFERENT | P10 | Source path-snapshot fingerprint delta pending. |
| 77 | `app/src/test/java/com/example/devicefinder/LanPeerDiscoveryBackoffTest.java` | `e388347b0f38` | — | MISSING | D2 | Backoff test pending with the accepted unified peer-state implementation. |
| 78 | `app/src/test/java/com/example/devicefinder/LanPeerHelloDeduplicatorTest.java` | `574cd8a942d2` | — | MISSING | F1 | Map dedupe semantics to the existing peer-state owner. |
| 79 | `app/src/test/java/com/example/devicefinder/LanPeerRecoveryProbePlanTest.java` | `e0c4f92ccded` | — | MISSING | F1 | Map probe semantics to the existing single scheduler/reservation. |
| 80 | `app/src/test/java/com/example/devicefinder/LanPeerRouteAdmissionPolicyTest.java` | `be4b2dd0e597` | — | MISSING | F1 | Map route admission to existing target/ACK owners. |
| 81 | `app/src/test/java/com/example/devicefinder/LanPrimaryListenerLifecycleIntegrationTest.java` | `dff8c535bd0c` | — | MISSING | T2 | Covered in part by current TrackingServicePrimaryListenerUdpLoopIntegrationTest and ListenerRuntime/Lease tests. |
| 82 | `app/src/test/java/com/example/devicefinder/LanSocketBindingBroadcastListenerTest.java` | `58990899c4b3` | `1d5040f5984f` | DIFFERENT | P1 | Broadcast listener/alternate-port test delta pending with port-policy review. |
| 83 | `app/src/test/java/com/example/devicefinder/LanSocketBindingTest.java` | `3d2144f47ab1` | `6f809c9ee8c5` | DIFFERENT | P10 | Source binder seam/bind-order delta pending. |
| 84 | `app/src/test/java/com/example/devicefinder/LanTransferDiscoveryTest.java` | `11a59ae6913d` | `01cf9b9ee3d7` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 85 | `app/src/test/java/com/example/devicefinder/LanTransferPairingControlHostTest.java` | `d4b75ffb9e12` | `b62a3337c521` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 86 | `app/src/test/java/com/example/devicefinder/LanTransferPathSetTest.java` | `960711aa6e25` | `cf1b693a2da5` | DIFFERENT | P10 | Source primary-Wi-Fi route identity delta pending. |
| 87 | `app/src/test/java/com/example/devicefinder/LanTransferTcpListenerTest.java` | `a7c1a773aba2` | `7ecb1e2bbe68` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 88 | `app/src/test/java/com/example/devicefinder/MainActivityDeviceAdminFlowTest.java` | `2fa4c4e2fc54` | — | MISSING | D7 | Peripheral Device Admin UI flow deferred until core LAN P2P/INIT-04 requires it. |
| 89 | `app/src/test/java/com/example/devicefinder/PendingLanChatReceiveTest.java` | `3e6d920d7698` | — | MISSING | P13 | Pending receive test pending mapping to current receive coordinator. |
| 90 | `app/src/test/java/com/example/devicefinder/TrackingServiceCrossCallbackReconciliationTest.java` | `c0a19db39b7b` | — | MISSING | P13 | Cross-callback reconciliation test needs mapping to current callback lifecycle tests. |
| 91 | `app/src/test/java/com/example/devicefinder/TrackingServiceHotspotReceiverLifecycleTest.java` | `457f8c90b4e9` | — | MISSING | D3 | Hotspot receiver lifecycle test pending implementation. |
| 92 | `app/src/test/java/com/example/devicefinder/TrackingServiceLifecycleTest.java` | `6daff31e1372` | `c957452422e7` | DIFFERENT | P9 | Source lifecycle assertions map to INIT-04 bounded review; retain current lifecycle test. |
| 93 | `app/src/test/java/com/example/devicefinder/TrackingServiceMaintenanceCoalescingTest.java` | `7292e477fed2` | — | MISSING | P13 | Maintenance coalescing test has no exact current equivalent. |
| 94 | `app/src/test/java/com/example/devicefinder/TrackingServiceNetworkCallbackLifecycleTest.java` | `7d00007a1a40` | `466e57cf2c56` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 95 | `app/src/test/java/com/example/devicefinder/TrackingServiceNetworkCallbackRegistrationDestroyRaceTest.java` | `156419ee0454` | — | MISSING | P13 | Destroy/register race coverage pending. |
| 96 | `app/src/test/java/com/example/devicefinder/TrackingServiceNetworkCallbackRegistrationRaceTest.java` | `e0bb5bbd73de` | — | MISSING | P13 | Registration race coverage pending. |
| 97 | `app/src/test/java/com/example/devicefinder/TrackingServiceNetworkCallbackRegistrationRollbackTest.java` | `5889c21edade` | `1f155e47fae9` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 98 | `app/src/test/java/com/example/devicefinder/TrackingServicePathGenerationRaceTest.java` | `00b1107ef1ca` | — | MISSING | P13 | Path-generation race coverage pending mapping to current registry tests. |
| 99 | `app/src/test/java/com/example/devicefinder/TrackingServicePeerRouteAdmissionIntegrationTest.java` | `a80fb27e06e1` | — | MISSING | F1 | Map to current target admission and ACK ingress owners. |
| 100 | `app/src/test/java/com/example/devicefinder/TrackingServicePendingLanChatReceiveTest.java` | `bc6e2ca7a08f` | — | MISSING | P13 | Service pending-receive integration test has no exact current equivalent. |
| 101 | `app/src/test/java/com/example/devicefinder/TrackingServiceSecondaryDiscoverySchedulingTest.java` | `acb24a442b84` | — | MISSING | F1 | Map to the single Outbox scheduler and unified peer state. |
| 102 | `app/src/test/java/com/example/devicefinder/TrackingServiceSecondaryIngressIntegrationTest.java` | `3288621db3ab` | — | MISSING | P13 | Secondary ingress integration test pending mapping. |
| 103 | `app/src/test/java/com/example/devicefinder/diagnostics/DiagnosticBundleExporterTest.java` | `819991115358` | — | MISSING | D4 | Bundle exporter test deferred with exporter. |
| 104 | `app/src/test/java/com/example/devicefinder/diagnostics/DiagnosticExecutorTest.java` | `beaba1a0ac1b` | `f47983e94f6b` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 105 | `app/src/test/java/com/example/devicefinder/diagnostics/DiagnosticJsonReportCompatibilityTest.java` | `c1cbdc929d57` | — | MISSING | D4 | Schema compatibility test deferred with build identity/report metadata. |
| 106 | `app/src/test/java/com/example/devicefinder/diagnostics/DiagnosticRunTest.java` | `73d37b16c734` | `7fd039a9ec61` | DIFFERENT | T1 | Current same-path integration test retained; source variant is not a replacement. |
| 107 | `build_identity.py` | `56c5a3b9f76d` | — | MISSING | P5 | Build identity metadata helper absent; separate diagnostics/build-identity review. |
| 108 | `chat.py` | `b50fe3add517` | `a52f3fec6ee8` | DIFFERENT | P6 | Stage-0 runtime candidate: configurable ports, shutdown/lifecycle, worker supervision; selective integration pending. |
| 109 | `deploy/armbian-server2/README.md` | `1d8927074970` | — | MISSING | D6 | Armbian candidate/package work deferred to final smoke. |
| 110 | `docs/ANDROID_IDENTITY_AND_BUILD_IDENTITY_DESIGN_20261217.md` | `200492f387b6` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 111 | `docs/DIAGNOSTIC_P2P_EVIDENCE_BUNDLE_20261216.md` | `b2d5aa53e9bf` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 112 | `docs/DOCUMENT_CATALOG_P4-18.md` | `82b971c23b92` | `05d02cb105d5` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 113 | `docs/GOVERNANCE_EVENTS/2026-12.md` | `ddf9c18eebcf` | `7ade66c770ee` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 114 | `docs/GOVERNANCE_MASTER.md` | `1fff0be99333` | `b838a39ac07d` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 115 | `docs/INIT04_CORE_AND_LAN_READY_SEPARATION_20261216.md` | `b9774126c999` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 116 | `docs/LAN_AP_PATH_ADMISSION_BATCH_D.md` | `0f032fe46608` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 117 | `docs/LAN_MULTIPATH_ACCEPTANCE_BATCH_B.md` | `de4760498b7f` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 118 | `docs/LAN_MULTIPATH_RUNTIME_BATCH_C.md` | `2e3b33c64bd1` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 119 | `docs/LAN_MULTIPATH_UNIFIED_REPAIR_2026-12-13.md` | `9eee1a5a1f53` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 120 | `docs/LAN_P2P_4_BATCH_AUDIT_20261217.md` | `1b63bfae6180` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 121 | `docs/LAN_P2P_LONG_MESSAGE_OUTBOX_REGRESSION_BATCH1_20261216.md` | `9205c275298a` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 122 | `docs/LAN_P2P_TESTABLE_BOUNDARIES_BATCH2_20261216.md` | `33601d06f6c6` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 123 | `docs/LAN_P2P_TODO.md` | `6a5e0ceddf72` | `c94f5eb2b5ab` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 124 | `docs/LAN_P2P_V2_FINAL_ACCEPTANCE_MATRIX.md` | `17c329ef83bf` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 125 | `docs/LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` | `a0c0a74a1c93` | `f2873bfa2d7c` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 126 | `docs/README.md` | `b5361a52da53` | `d6983b576b06` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 127 | `docs/RESCUE2_DEVICE_SELECTION_POLICY_20261216.md` | `79777d06f2a7` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 128 | `docs/RESCUE2_DIAGNOSTICS_ARCHIVE.md` | `1b1183e7534e` | `00008fdd6a44` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 129 | `docs/RESCUE2_ONE_CLICK_DIAGNOSTIC_PULL_20261216.md` | `5d31824df221` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 130 | `docs/RESCUE2_RDS_SIMULATION_PILOT_SUMMARY.md` | `d68b25025268` | `8f882a1ae3d3` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 131 | `docs/R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md` | `83bf5a12c514` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 132 | `docs/STAGE0_ROUND4_CONSOLIDATED_AUDIT.md` | `e369aa055d8b` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 133 | `docs/TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md` | `858d6a0bb317` | `7d58f4aa0027` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 134 | `docs/TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` | `2e10c1376d71` | `3a4942026905` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 135 | `docs/UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md` | `84819746a10e` | `f68cbbac13b8` | DIFFERENT | E1 | Evidence/design/history only; production branch remains document authority. |
| 136 | `docs/ZTE_WHOLE_APP_STOP_RECOVERY_AUDIT_20261216.md` | `f3a871c6fc07` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 137 | `docs/engineering/LAN_MULTIPATH_UNIFIED_REPAIR_TASK_REGISTER.md` | `1f11f7c30284` | — | MISSING | E1 | Evidence/design/history only; production branch remains document authority. |
| 138 | `lan_p2p_core.py` | `1107e1632c73` | `0d947c83e3eb` | DIFFERENT | P6 | Stage-0 runtime candidate: socket configuration and recovery worker supervision; selective integration pending. |
| 139 | `lan_p2p_network_paths.py` | `a0ff69059cc0` | `53dd385d5e6a` | DIFFERENT | P7 | Source adds point-to-point/VPN tunnel exclusion even when adapter reports broadcast; current code lacks this scenario. |
| 140 | `rescue2.py` | `e3cdab130f5b` | `018cb187a811` | DIFFERENT | D5 | Large ADB/device-selection/diagnostic-pull expansion deferred outside LAN core. |
| 141 | `server2.py` | `a03c8ee79e9c` | `72b4709d5a78` | DIFFERENT | P6 | Stage-0 runtime candidate: ports, diagnostics, interface snapshot, shutdown and recovery supervision; selective integration pending. |
| 142 | `tests/test_android_directed_challenge_backoff_contract.py` | `568f1366844c` | — | MISSING | D2 | Backoff contract test pending with accepted peer-state implementation. |
| 143 | `tests/test_android_endpoint_provenance_contract.py` | `ce8d36dd732e` | — | MISSING | P10 | Endpoint provenance assertions need mapping to current route/lease ownership tests. |
| 144 | `tests/test_android_lan_diagnostics_contract.py` | `7c22f0ddf3a4` | — | MISSING | D4 | Diagnostic contract test deferred; current DiagnosticReport pipeline retained. |
| 145 | `tests/test_android_outbox_path_reservation_contract.py` | `5eb193edc420` | — | MISSING | P10 | Reservation assertions need mapping to current Outbox/path rollback owners. |
| 146 | `tests/test_android_outbox_route_diagnostics_contract.py` | `6433520b3202` | — | MISSING | D4 | Diagnostic contract test deferred; current DiagnosticReport pipeline retained. |
| 147 | `tests/test_android_wifi_fingerprint_refresh_contract.py` | `cb88ae799b27` | — | MISSING | T2 | Covered by current NetworkEventFilter and TrackingService callback lifecycle tests. |
| 148 | `tests/test_armbian_candidate_preflight.py` | `5a7ce2b2c8c3` | — | MISSING | D6 | Defer to final Armbian smoke. |
| 149 | `tests/test_lan_chat_ingress_ownership_contract.py` | `bf22a3093df9` | `bab437b022b1` | DIFFERENT | P15 | One source-only ACK path/peer compatibility-marker ownership assertion remains. |
| 150 | `tests/test_lan_hotspot_event_contract.py` | `1dee30589a4c` | `a05408bf5e0d` | DIFFERENT | D3 | Three source-only shared-snapshot/coordinator-cancellation tests remain with Hotspot implementation. |
| 151 | `tests/test_lan_multi_peer_acceptance.py` | `8766cd2ac5ff` | `44067974f35a` | DIFFERENT | T1 | Current and source test method names match; retain current integration test. |
| 152 | `tests/test_lan_network_event_filter_contract.py` | `6a67e26dc38f` | — | MISSING | T2 | Covered by current Android NetworkEventFilter tests; no duplicate static contract. |
| 153 | `tests/test_lan_p2p_acceptance_gate.py` | `dc1e0c3646e0` | — | MISSING | T2 | Superseded by Build workflow and E4 Gate 0/1; no duplicate top-level gate. |
| 154 | `tests/test_lan_p2p_core.py` | `12234cca60bc` | `964675e81d84` | DIFFERENT | P8 | Keep larger current suite; 28 source-only Stage-0 lifecycle/recovery tests still need matching runtime and CI. Python contract was updated to assert Provider-owned pre-M DHCP identity and Service Provider wiring. |
| 155 | `tests/test_lan_p2p_network_paths.py` | `767fa1818864` | `54f27f847b51` | DIFFERENT | P7 | One source-only point-to-point tunnel exclusion test remains. |
| 156 | `tests/test_lan_p2p_real_socket_e2e.py` | `22bb45fa630f` | — | MISSING | P8 | Accepted cross-platform real-socket Stage-0 test, not yet integrated. |
| 157 | `tests/test_lan_p2p_recovery_scan.py` | `167b7c1d18ab` | — | MISSING | P8 | Accepted recovery-scan Stage-0 test, not yet integrated. |
| 158 | `tests/test_lan_p2p_three_node_simulator.py` | `dacc8ce3068d` | `056dcb4a203f` | DIFFERENT | P14 | Five source-only both-peers-path-migration and retired-path ACK recovery scenarios remain. |
| 159 | `tests/test_lan_secondary_listener_contract.py` | `b54abfdd0f5b` | `dc63b1ca38b5` | DIFFERENT | P2 | Eight source-only AP readiness/alternate-port/revoke-before-close/retry scenarios remain with listener fence. |
| 160 | `tests/test_lan_transfer_discovery.py` | `8d3fdb87dfa9` | `6e3e2b37a684` | DIFFERENT | T1 | Current and source test method names match; retain current integration test. |
| 161 | `tests/test_lan_transfer_event_driven_contract.py` | `d4fe3abb02a0` | `ef7360bc35fe` | DIFFERENT | P2 | Three source-only shared-reconcile-lock/snapshot scenarios remain with Hotspot/listener lifecycle. |
| 162 | `tests/test_new_message_route_eligibility.py` | `348b0697c229` | — | MISSING | D1 | Accepted Outbox eligibility design test pending implementation. |
| 163 | `tests/test_rescue2_device_selection_contract.py` | `ab0bf8f26928` | — | MISSING | D4 | Rescue2 device-selection diagnostic test deferred. |
| 164 | `tests/test_rescue2_diagnostic_pull_contract.py` | `c4901465d342` | — | MISSING | D4 | Rescue2 diagnostic-pull test deferred. |
| 165 | `tests/test_server2_active_peer_discovery_ui.py` | `5000dd913fed` | `3a481a94f489` | DIFFERENT | P6 | One source-only limited-broadcast fallback case remains with server2 selective integration. |
| 166 | `tests/test_server2_deploy_package.py` | `9e970eaf5e10` | — | MISSING | D6 | Defer to final Armbian smoke. |
| 167 | `tests/test_server2_diagnostic_logging.py` | `9df6daa41d31` | — | MISSING | D4 | Server2 diagnostic logging test deferred with diagnostic bundle work. |
| 168 | `tests/test_server2_mixed_recipient_discovery.py` | `079b17806d1c` | — | MISSING | F1 | Peer Discovery/Recovery test; integrate only with the existing unified owner. |
| 169 | `tests/test_server2_posix_shutdown_lifecycle.py` | `b0d096b11a85` | — | MISSING | P8 | Accepted POSIX server2 shutdown test, not yet integrated. |
| 170 | `tests/test_server2_windows_lifecycle.py` | `2cc17f2510de` | — | MISSING | P8 | Accepted Windows server2 lifecycle test, not yet integrated. |
| 171 | `tests/test_stage0_listener_isolation.py` | `362dd7f3bc9b` | — | MISSING | P8 | Accepted isolated-process listener test, not yet integrated. |
| 172 | `tools/armbian_candidate_preflight.py` | `e96dd6842a7e` | — | MISSING | D6 | Armbian candidate/package work deferred to final smoke. |
| 173 | `tools/package_server2_deploy.py` | `90381dd2454f` | — | MISSING | D6 | Defer package generation to final Armbian smoke. |

---

Ledger prepared on 2026-12-25. Re-audit only if PR source SHA changes or a later selective absorption changes the integration mapping.
