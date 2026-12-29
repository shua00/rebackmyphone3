# Device Finder AVD Three-Role Orchestration Design

Date: 2026-12-29  
Target branch: `integration/device-finder-mainline`  
Design baseline: `d0016b65db972a6ada3ac46fdaceb6373716254d`  
Status: **STAGES A–C VERIFIED / STAGE D1a VERIFIED / MULTI-PEER PROTOCOL E2E NOT IMPLEMENTED**

## 1. Purpose and non-goals

Extend the existing reusable E4 AVD validation platform from a fixed two-Guest host script toward role-driven orchestration that can optionally host Sender, Receiver and Observer. This is an additive platform capability. The current two-AVD Gate 0/1/2 path remains the default daily integration gate.

This batch does not change production Android runtime code, LAN protocol behavior, Release manifest/permissions, production branch, deployment, APK installation, real devices or Armbian. It does not start a third Guest merely to increase device count.

## 2. Audited baseline

The Integration branch was verified at `d0016b65db972a6ada3ac46fdaceb6373716254d`.

Existing reusable capabilities:
- Gate 0: independent cold-boot Guests and direct Guest-to-Guest UDP topology preflight.
- Gate 1: production Chat delivery/ACK, receiver persistence/restart, Wi-Fi loss/recovery and callback-burst/listener-boundedness scenarios.
- Gate 2: production File Transfer Discovery, authenticated Pairing, TCP listener, foreground SenderService enqueue/queue, 64 MiB transfer (256 × 256 KiB), receiver restart after 8 durable chunks, final SHA-256, Transfer resource cleanup and Chat-after-Transfer-OFF.
- Existing E4 role-specific Debug services, independent processes/SQLite namespaces, instrumentation profiles, phase timings, per-role logcat, artifacts and bounded cleanup are retained.

The current `.github/workflows/e4-gate1-dual-avd.yml` is about 62 KB and contains approximately 154 references tied to fixed emulator serials, fixed AVD names, role PID/IP variables and diagnostics. The hard-coded references are spread across boot, network readiness, route validation, iptables, instrumentation, failure capture and cleanup. Therefore a superficial replacement of only the launch serials is unsafe.

## 3. Role model

A role is a logical scenario participant, not a device index.

Initial stable role IDs:
- `sender`
- `receiver`
- `observer`

The role ID is the key used by scenario code and diagnostics. The ADB serial and AVD name are runtime assignments and must never be used as role identity.

Each selected scenario declares its required roles and capability modules. Examples:
- `gate0_topology`: sender + receiver.
- `gate1_chat`: sender + receiver.
- `gate2_transfer`: sender + receiver.
- `three_role_lifecycle`: sender + receiver + observer; Guest lifecycle only, with protocol assertions explicitly NOT RUN.
- `three_peer_isolation`: reserved and not exposed until Stage D implements and validates the production protocol scenario.

The Observer is an actual independent Guest and process identity. It is not a host-side packet sniffer, a second process on another Guest, or a fake peer.

## 4. Role-to-Guest assignment contract

Use one validated role manifest as the source of truth. A role assignment contains:
- role ID;
- AVD name;
- emulator console port / derived ADB serial;
- required modules for that role;
- expected app process/service profile;
- diagnostic label.

Validation must reject before any emulator starts:
1. missing required role;
2. unknown or duplicate role ID;
3. duplicate emulator port or derived ADB serial;
4. duplicate AVD name;
5. invalid/odd/out-of-range emulator console port;
6. role assignment that omits a required capability;
7. a scenario declaring Observer while providing only two roles.

For compatibility, the default two-role assignment preserves the existing AVD definitions and ports: sender on 5554 and receiver on 5556. The optional third role uses a distinct port (initially 5558) and its own AVD name. These are defaults, not semantic identities. Scenario logic must resolve serials through the role map.

Do not infer role from array position, lexical ordering, AVD name, or serial suffix. Do not derive one role's peer from “the other device” once three roles exist; peer relationships must be explicit in the scenario contract.

## 5. Lifecycle contract per role

Every Guest follows the same independently tracked lifecycle:
1. planned;
2. AVD created/verified;
3. emulator process launched and PID/process group recorded;
4. ADB transport ready;
5. Android boot completed;
6. required package/process ready;
7. network ready for the selected scenario;
8. scenario active;
9. diagnostics captured;
10. cleanup requested;
11. emulator stopped and process group reaped.

A role may fail at any stage without preventing cleanup of already-started roles. The orchestrator installs its EXIT cleanup trap before launching the first Guest. It records each launched process immediately, not after all launches succeed.

All host-side ADB calls use the role map. Readiness checks are bounded and stage-specific: ADB transport, boot, package/process and network readiness are separate results. A generic “device connected” check is not sufficient evidence of guest network readiness.

Stage C's generic lifecycle profile intentionally stops at ADB/boot/Android ID/wlan0 IPv4 readiness; it does not claim app package/process readiness. Stage D must add role-specific production service readiness before protocol actions.

Cleanup is per-role and best-effort but bounded:
- stop only processes/services owned by this run;
- bound remote ADB commands;
- terminate the exact emulator process group recorded for that role;
- use the matching emulator console serial for `emu kill`;
- continue cleanup for remaining roles after one cleanup failure;
- preserve the original test exit code while recording cleanup failures separately.

Do not use an unbounded `wait`, broad process-name kill, shared mutable PID slot, or one role's instrumentation stop command against another role.

## 6. Network and peer contract

Network readiness is a separate capability module, not part of generic emulator boot. Each role reports its own:
- ADB serial and AVD identity;
- guest boot state;
- interface inventory and IPv4/IPv6 addresses;
- selected interface and route evidence;
- connectivity/network snapshot needed by the scenario.

The scenario explicitly declares which role pairs must be mutually reachable and over which interface/protocol. A three-role scenario must not assume every pair is reachable merely because Sender can reach Receiver.

Retain the existing production UDP/8888 and ACK/data-plane checks. No host relay, ADB port forwarding, synthetic route, fake ACK, same-Guest role simulation or test-only replacement for the production transport may be used to make a peer pair pass.

## 7. Capability modules and profiles

Keep capabilities independently selectable and composable:
- `avd_boot`
- `guest_network_preflight`
- `gate0_udp_topology`
- `gate1_chat_delivery`
- `network_loss_recovery`
- `callback_burst`
- `gate2_file_transfer`
- `process_restart_recovery`
- `per_role_diagnostics`
- `bounded_cleanup`

Existing manual profiles (`smoke`, `delivery`, `network`, `transfer`, `full`) retain their current meaning and two-role behavior. Push/PR continues to resolve to the existing full two-role Gate 0/1/2 suite. A new opt-in `three-peer` profile may be added only when its scenario and three-role orchestration are implemented and validated. Selecting a profile must not silently skip a required capability.

The orchestration layer owns Guest lifecycle and role resolution. Scenario modules own protocol actions and assertions. Instrumentation remains responsible for production Android behavior; the host runner must not reimplement application protocol semantics.

## 8. First genuine three-Guest scenario

Do not add Observer without a distinct assertion that two Guests cannot establish.

Candidate first scenario: **three-peer route and ACK isolation**.
- Sender establishes independent authenticated peer relationships with Receiver and Observer.
- Sender sends uniquely identified traffic to both peers.
- Both peers produce their own authenticated ACK/receipt evidence.
- The test proves that one peer's ACK, endpoint update, route generation or process restart cannot overwrite, satisfy or revoke the other peer's binding.
- Restart Receiver while Observer remains live; verify Observer's session/route remains valid and Receiver recovers independently.
- Verify per-peer durable delivery state and final payload identity at both recipients.

This tests a multi-peer invariant, not merely three-way UDP reachability. Before implementation, confirm the existing production protocol has a valid way to represent and assert this scenario; do not invent a test-only protocol or claim relay behavior unless production relay exists.

## 9. Staged implementation and acceptance

### Stage A — role-plan and contract tests
- Introduce the role assignment schema and a host-side validator.
- Unit-test valid two-role compatibility, valid three-role assignment, shuffled role order, duplicate role/serial/AVD, missing role, invalid port, unknown role and scenario/capability mismatch.
- No emulator launch and no production source changes in this stage.

### Stage B — migrate existing two-role workflow
- Route every serial/AVD/PID/network/log/cleanup lookup through the role map.
- Preserve current sender/receiver assignments by default.
- Keep the existing scenario command sequence and assertions unchanged.
- Add an explicit compatibility assertion that the default plan resolves to the current two AVD names and serials.
- Run Build APK CI and the full existing Gate 0/1/2 dual-AVD workflow on the exact migrated SHA. Compare scenario results, phase records and artifact presence with the prior baseline.

### Stage C — optional third-role lifecycle
- Add Observer to the validated role plan and lifecycle manager.
- Validate all three Guests boot, reach ADB, expose independent identity/network evidence, produce role-scoped diagnostics and clean up independently.
- Do not yet claim three-peer production protocol behavior based only on boot/network smoke.

### Stage D — three-peer scenario
- Implement the scenario only after the production protocol invariant and expected evidence are specified.
- Run three independent cold-boot Guests.
- Preserve the full two-role Gate 0/1/2 suite as a separate profile and CI baseline.
- Report per-role and per-peer outcomes, not a single aggregate pass alone.

A stage is complete only when the exact tested code SHA is known, every applicable CI job is terminal, the relevant Guest workflow is terminal, diagnostics are retained, and failures are classified as code/test/environment rather than silently retried away.

## 10. Prior failure modes explicitly guarded against

- Fixed serial references scattered beyond emulator launch: all host operations must resolve from one role map.
- Startup race between role processes/services and credential/database initialization: retain independent process/SQLite namespaces and explicit role readiness; never make two roles race on a shared default service/database.
- Listener not ready immediately after pairing: wait for the production listener readiness condition with a bounded diagnostic timeout; do not infer readiness from Pairing success.
- Worker-only testing mistaken for production queue acceptance: Gate 2 must continue through production SenderService enqueue/foreground queue lifecycle.
- Test chunk-size mismatch (16 KiB test-only vs production 256 KiB) and stale 4 MiB assertion: derive expected chunk count/size from the production configuration and assert both source length and final published length.
- Receiver restart mistaken for terminal failure while Worker is paused/retrying: distinguish durable progress, retryable paused state and terminal failed state.
- Database namespace regression: preserve Gate 1's `e4_local_` isolation and the Gate 2 sender-role's independent process identity.
- Build/compile success mistaken for E2E success: keep separate terminal Build and Guest workflow evidence.
- Cleanup hanging or masking the original failure: every remote command and process termination is bounded; cleanup outcome is reported separately.
- AVD infrastructure failure mislabeled as app failure: classify host/KVM/TAP/ADB/image preflight separately from instrumentation assertion failures.

## 11. Cost, energy and scope

The orchestration is CI-only and event-driven by workflow execution. It must not add production polling, timers, scans, sockets, listeners, wake locks or multicast locks. Host readiness polling is bounded test infrastructure, not app runtime behavior.

Three AVDs consume more host CPU/RAM and lengthen CI. Therefore:
- two AVDs remain the default;
- third Guest is opt-in until the scenario proves its value;
- do not parallelize all Guests blindly under the current runner memory budget;
- record per-role boot time, scenario time, cleanup time and peak resource observations where available;
- do not claim near-zero energy or physical-device behavior from emulator results.

## 12. Verified execution status

### Stage A — role plan and validator

- Code: `48e13d05f2a6a310caf714341161393f057b5524`.
- Added `tools/e4_avd_role_plan.py`, two-role default plan, three-role plan, and role-plan unit tests.
- Build APK Run #52378180699: 24/24 jobs success.
- The default sender/receiver mapping remains `e4_gate1_sender/emulator-5554` and `e4_gate1_receiver/emulator-5556`; Observer is optional and uses its own AVD/port.

### Stage B — existing dual-AVD workflow role mapping

- The existing dual-AVD workflow now resolves sender/receiver AVD names, serials and console ports from the validated role plan. Role identities are not inferred from list position or fixed serial literals.
- The workflow's original Gate 0/1/2 command sequence and assertions remain the daily two-Guest path.
- The migration had corrective workflow commits for GitHub Actions environment-variable step scope and shell validation. These were workflow-only corrections; no production Android runtime changes were made.
- Final exact-code validation is recorded with the Stage C/diagnostic follow-up at SHA `053519a0d4f2fe47d01cc2835e3ca4e8f6b9dd79`: Build APK Run #52411027322, 24/24 jobs success; E4 Gate 1+2 Run #52411027319, 1/1 job success.
- One intervening Gate 1+2 run (#52408055818) failed at Gate 2 because the foreground SenderService was no longer running when the test timed out; Gate 0, Gate 1 and the preceding network scenarios had passed. The failure did not reproduce in the subsequent read-only diagnostic run. No root cause was established, so retain it as a non-reproduced CI failure rather than deleting it from the history.

### Stage C — optional three-role Guest lifecycle

- Implementation chain: `433b4117ed2d09c23fda42f7fd25784c8b653d77` (lifecycle manager/workflow/tests), `08c39ad76938f54178a6e296a164c66110fa6789` (direct-script import correction), and `96c3c6282d8d1f022b1e172c0d70b37ef1d7dc12` (separate lifecycle profile from future peer isolation).
- The three-role profile is now `three_role_lifecycle`. The `three_peer_isolation` protocol profile is deliberately unavailable until Stage D exists.
- E4 Observer lifecycle Run #52408056737: 1/1 job success at SHA `96c3c6282d8d1f022b1e172c0d70b37ef1d7dc12`; artifact `18095854525`.
- All three Guests reached ADB and Android boot readiness, reported unique Android IDs and unique wlan0 IPv4 addresses, produced per-role diagnostics, and were stopped independently. The report says `protocol_assertions=NOT_RUN`.
- Guest observations:
  - Observer: Android ID `e44124abdc4f34b6`, wlan0 `10.0.2.16`.
  - Receiver: Android ID `4e7acc230f3cbd1b`, wlan0 `10.0.2.17`.
  - Sender: Android ID `1c296b49c357724b`, wlan0 `10.0.2.18`.
- Lifecycle timing on the CI runner: Observer boot/readiness 134.5 s; Receiver 155.4 s; Sender 162.9 s; per-role diagnostics about 6 s; all three cleanup operations completed in about 4 s. Guests are launched sequentially and each is configured with one vCPU and 1 GiB guest RAM. Host peak RAM/CPU was not measured.
- Network observation matters for Stage D: Sender and Receiver reported active default Network 100 on Wi-Fi/wlan0. Observer reported active default Network 101, which is also Wi-Fi/wlan0; it additionally had a connected Cellular Network 100 on eth0. The Cellular Network appeared first in the `dumpsys connectivity` listing, so the parser must match the active-default ID to its NetworkAgentInfo rather than treating the first listed network as default. All three also exposed the same `eth0` address `10.0.2.15`, while their wlan0 addresses were unique. Stage D must explicitly select/bind the Wi-Fi Network and verify the source interface; it must not infer the active transport from list order or use the duplicate eth0 address as peer identity.
- The per-role `ip -o link show` diagnostic returned Permission denied on the emulator image. Interface addresses, routes, connectivity and Wi-Fi diagnostics were still captured; this is a diagnostic completeness caveat, not a lifecycle pass assertion.
- The lifecycle readiness polling is CI-host-only, bounded (2-second intervals with stage-specific deadlines). No production polling, scans, timers, sockets, listeners, wake locks or multicast locks were added.

## 13. Stage D production-protocol audit and implementation contract

### 13.1 Read-only production audit at SHA `053519a0d4f2fe47d01cc2835e3ca4e8f6b9dd79`

The production Chat model already has the necessary multi-peer primitives:

- `LanChatPathRegistry` stores routes by Peer × Path; a peer-specific route update does not overwrite another peer's route on the same path.
- `LanChatStore` stores Outbox targets with composite identity `(message_id, peer_id)`. Final ACK state and fragment ACK bitmaps are peer-scoped.
- `LanChatAckIngressReceipt` binds ACK evidence to message, peer, endpoint, socket/listener generation and lease identity; a receipt for the wrong peer/endpoint/lease is rejected.
- `TrackingService` dispatches each pending target independently and acknowledges a target using the authenticated sender Peer ID.
- Existing tests cover route updates for one Peer without overwriting another, rejection of mismatched ACK receipt identity, and per-target fragment ACK isolation.

The missing proof is in the E4 fixture, not a demonstrated production data-model limitation:

- `E4CrossProcessSessionHarness` still models one `sessionPeerAddress` and one `e4PeerId`.
- The current long-message helper builds a `Collections.singletonMap(...)` recipient snapshot and asserts one target.
- Sender status reports one peer's ACK bitmap.
- D1a now provides a distinct Observer Debug process and SQLite namespace. The E4 session harness still models one `sessionPeerAddress` and one `e4PeerId`.

Therefore the existing multi-peer unit tests do not constitute a real three-Guest production UDP/ACK E2E test.

### 13.2 Important Path Generation distinction

A Path Generation is path/listener scoped, not a per-peer generation. If the sender's listener lease or Path Generation on one shared Wi-Fi path changes, every peer binding tied to that listener generation is expected to become stale and reauthenticate. Stage D must not incorrectly assert that a shared listener-generation change revokes only one peer.

Conversely, a peer-specific endpoint/route update or authenticated ACK from Receiver must not overwrite, satisfy or revoke Observer's peer-scoped route/target state while the sender's shared listener generation remains current.

### 13.3 Stage D scenario contract

Use three independent Guest and process identities:

- Sender: `e4_sender`.
- Receiver: `e4_receiver`.
- Observer: `e4_observer`, with its own Debug service process and database namespace.

The first genuine scenario should:

1. Boot three cold-boot Guests and verify each role's package/service readiness.
2. Confirm each Guest has a Wi-Fi Network on `wlan0`; explicitly bind production test sockets to that Wi-Fi Network. Verify Sender↔Receiver and Sender↔Observer UDP reachability in both directions. Do not use host relay, ADB port forwarding, duplicate `eth0` addresses or a default-route assumption.
3. Establish both peer routes through the production authenticated discovery/ACK flow. Do not pre-seed the production route registry from the test harness.
4. Freeze one message's recipient snapshot with exactly Receiver and Observer. Temporarily block one peer's inbound production UDP listener at the Guest network boundary; assert the live peer's ACK marks only its own target and the blocked peer remains pending. Remove the fault and verify the pending target retries and completes.
5. Restart Receiver's app service process while Observer remains live. Verify Observer continues to receive/ACK independently, then verify Receiver reauthenticates and recovers its durable transfer/message state.
6. Assert per-peer final ACK and fragment ACK bitmaps, durable Inbox state and final payload identity at both recipients.
7. Capture per-role and per-peer evidence, then independently clean up all three Guests.

The scenario tests Sender↔Receiver and Sender↔Observer. It does not require Receiver↔Observer peer communication unless a later requirement explicitly adds it.

### 13.4 Staged next implementation units

- **D1a — Observer process/SQLite identity (VERIFIED):** add a third Debug-only process and prove three role IDs, PIDs and SQLite ledgers remain independent. Keep this separate from protocol assertions.
- **D1b — multi-peer E4 session harness (VERIFIED):** extend the E4 harness from one peer to an explicit peer list and per-target status/ACK bitmap. Existing single-receiver calls remain backward-compatible. No production runtime change.
- **D2 — reusable three-Guest scenario runner:** compose the validated role plan and lifecycle manager with app install, role-specific instrumentation startup, Wi-Fi Network preflight/binding, per-role diagnostics and bounded cleanup.
- **D3 — production multi-peer assertions:** natural authenticated discovery, two-recipient target snapshot, isolated ACK/fragment state, one-peer fault injection, Receiver process restart while Observer remains active, durable completion and payload hash.
- Keep the two-AVD Gate 0/1/2 suite as a separate unchanged default profile. Do not expose `three_peer_isolation` until D3's actual protocol assertions and all applicable CI jobs are terminal success.

### 13.5 Cost and authorization boundary

- Role-plan and three-role lifecycle platform additions: approximately +794/-11 lines across host tools, role configuration, tests and CI workflow (net +783); no production Android source changes.
- Gate 2 diagnostic follow-up: approximately +140/-13 lines in Debug/test harness only (net +127); no production source change. The final diagnostic reads existing identity preferences without creating an ID and reads the database path without opening the database.
- D1a Observer identity/isolation plus UDP smoke teardown correction: +90/-28 lines across Debug service, manifest, instrumentation and test (net +62); no production runtime source changes.
- Three AVDs increase CI host CPU/RAM and run time; measured boot/readiness/cleanup times are above, but peak host resource use is not measured. No near-zero-energy claim is made from AVD results.
- Integration only. No Production branch change, merge/promotion, deployment, APK installation, physical-device operation, service restart on a real device or Armbian operation. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.

### 13.6 D1a execution evidence (2026-12-29)

- Code commit `8430fd9be5a354c0e9621dfbfe9bba2e40a112d1` adds `E4ObserverProcessService` in process `:e4_observer`, role ID `e4_observer`, peer ID `e4_sender`, and database prefix `e4_observer_`. `E4ProcessProbeService` now reports role identity metadata to Debug probes.
- `E4IndependentProcessIsolationTest` now binds Sender, Receiver and Observer in one Guest and asserts three distinct Linux PIDs, three role identities, three SQLite paths, and bidirectional non-visibility of each role's committed marker. This validates process/storage isolation only; it does not validate three independent Guest network paths.
- The first D1a Build run #52412826530 had 23/24 Jobs success. The new three-role process/SQLite test passed, but the existing direct UDP smoke receiver timed out waiting for a one-shot `DONE` teardown datagram after the sender had already received the UDP Echo. This was a test-harness teardown defect, not evidence of a production transport regression.
- Corrective test-only commit `af59c995a727ad5dc27eac9cc250faee7170e03f` removes the non-essential `DONE` datagram: Receiver returns after validating the request and sending Echo; Sender verifies Echo payload, source IP and receiver listener port.
- Final Build APK Run #52413999352 at SHA `af59c995a727ad5dc27eac9cc250faee7170e03f`: 24/24 Jobs success, 0 failed, 0 skipped. The direct UDP smoke passed on both Guest instrumentation sides (Sender 1/1; Receiver 1/1). Artifact `18100760125`.
- Final dual-AVD Gate 1+2 Run #52413999298 at the same SHA: 1/1 Job success. Android TV dual-Guest Ethernet UDP Gate Run #52412826492: 1/1 Job success.
- The E4 process/SQLite test report in the final Build run records the three-role isolation test as passed; the separate legacy long-message instrumentation case remains skipped by its own startup gate. No Production source, permissions, protocol or manifest was changed.
- D1a cost: +87/-21 lines in the Observer/process-isolation commit and +3/-7 in the UDP smoke correction (combined +90/-28, net +62), all Debug/test only. No runtime polling/scans/timers/listeners/sockets/wake locks were added by D1a; the Observer process starts only when the test explicitly binds it.


### 13.7 D1b multi-peer E4 session harness (2026-12-29)

- **Exact Integration code SHA:** `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`. Initial implementation commit `bfc61f7291dc368a46643fa0e8cdb20b6d25b526`; one test-vector correction `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`.
- **Scope:** Debug-only `E4CrossProcessSessionHarness.java` plus `E4MultiPeerHarnessValidationTest.java`. The harness accepts an explicit multi-peer list (2–8 recipients), rejects invalid/duplicate identities and sender-as-recipient, preserves recipient order, and keeps the legacy single-receiver call path when no peer list is supplied.
- **Production-state discipline:** Multi-peer route resolution reads only current authenticated `LanChatPathRegistry.RouteBinding` state and validates route freshness, listener/socket identity, path fingerprint, endpoint and UDP/8888 port. It does not seed or mutate routes, synthesize ACKs, or bypass the production send/receive path. The frozen Outbox recipient snapshot is checked against the requested Peer set. Per-peer status exposes target/ACK/attempt/endpoint/fragment-bitmap and current binding information.
- **Validation details:** Six unit cases cover order preservation, explicit single-recipient rejection, duplicate peer, sender as recipient, invalid empty peer identity, and the 8-recipient ceiling. The first Build attempt exposed a test assumption mismatch: the protocol's existing `isValidPeerId` accepts the string `"not valid"`; the test was corrected to use the actually invalid empty string rather than changing or tightening production protocol semantics.
- **CI:** Build APK Run [#4953](https://github.com/shua00/rebackmyphone3/actions/runs/52418447889), Run ID `52418447889`, completed/success at the exact SHA above: **24/24 Jobs success, 0 failed, 0 skipped**. This includes the full Build APK matrix, Python validation, Android E4 process/SQLite isolation, and dual-AVD direct UDP topology smoke. Artifacts: unit-test reports `18102945044`; E4 process-isolation reports `18100902970`; app diagnostic/slim APKs `18100689451`; dual-AVD network diagnostics `18099704641`.
- **Acceptance boundary:** D1b validates harness contracts and status/reporting capability. It does not start three Guests, prove two authenticated production peer routes simultaneously, run two-recipient production UDP/ACK delivery, inject a peer-specific fault, or prove Receiver restart while Observer remains live. Those remain D2/D3 acceptance, not passed results.
- **Code cost:** harness/test implementation `+192/-9` lines; test-vector correction `+1/-1`; combined `+193/-10` (net +183). This is Debug/test harness cost only; production runtime source delta is zero.
- **Sensing/energy:** no production polling, timers, scans, workers, sockets, listeners, wake locks or multicast locks were added. CI-hosted AVD/instrumentation costs are real but host peak CPU/RAM and energy were not measured; no near-zero-energy claim is made.
- **Next:** D2 reusable three-Guest scenario runner. Keep the current two-AVD Gate 0/1/2 default path unchanged. Do not enable `three_peer_isolation` until D3 executes the production protocol assertions and all applicable CI/Guest workflows are terminal success.

### 13.8 D2 three-Guest lifecycle runner acceptance (2026-12-29)

- **Exact tested Integration code SHA:** `678b396fb91d637ee491dde6686578e00cfc5ab2`.
- **CI:** Observer lifecycle Run `52424248362` completed with conclusion `success`; the single Job `Provision, inspect and clean up three independent AVD Guests` completed all 17 steps successfully, including Debug App/instrumentation APK build, role-plan/lifecycle unit tests, KVM + Emulator/API 30 setup, `Run three-role Guest lifecycle`, summary publication, diagnostics upload and final cleanup.
- **Artifact:** `18104174395`, `e4-three-role-observer-lifecycle-diagnostics` (100,613 bytes). Lifecycle JSON reports `status=passed`, empty error, and `protocol_assertions=NOT_RUN`.
- **Independent Guest observations:** Sender `emulator-5554` / `e4_gate1_sender` / wlan0 `10.0.2.18`; Receiver `emulator-5556` / `e4_gate1_receiver` / wlan0 `10.0.2.17`; Observer `emulator-5558` / `e4_gate1_observer` / wlan0 `10.0.2.16`. All three Android IDs and wlan0 IPv4 addresses are distinct; all three Guests reached boot-completed.
- **App/service readiness:** All three isolated instrumentation invocations report `OK (1 test)`. Sender service: role=sender, app peer=e4_receiver, PID 3635; Receiver: role=receiver, app peer=e4_sender, PID 6269; Observer: role=observer, app peer=e4_sender, PID 6172. Each role reports the Wi-Fi Network handle, interface `wlan0`, and a UDP socket source address matching that Guest's observed wlan0 IPv4. The Android instrumentation check confirms exactly one Wi-Fi Network mapped to wlan0, a default gateway, a dedicated service process, Service Epoch, and role-scoped SQLite path.
- **Cleanup:** `cleanup_ok=true`; sender, receiver and observer are each recorded as `stopped`.
- **Important boundary:** This is three independent Guest lifecycle + per-role service/Wi-Fi readiness evidence. It does not prove inter-Guest reachability, authenticated discovery, simultaneous production route bindings, multi-recipient chat delivery, ACK/fragment isolation, receiver restart recovery, or protocol behavior. The harness explicitly records production protocol assertions as `NOT_RUN`; do not describe D3 as passed or enable `three_peer_isolation` yet.
- **Failure/correction history:** The prior run exposed an instrumentation invocation that unintentionally ran the entire APK test suite; an unrelated legacy `AndroidTvDualGuestUdpTest` required a `role` argument. The lifecycle runner now passes AndroidJUnitRunner's `class` selector for `E4ThreeGuestRoleReadinessTest` only. No unrelated test was deleted, skipped globally, or weakened.
- **Code cost since the D1b acceptance SHA:** seven Integration commits, `+351/-6` lines (net +345) across the Observer lifecycle workflow, one Debug instrumentation test, lifecycle host tool/unit tests, and this design record. Production runtime source delta is zero. This is a platform/harness cost, not a reduction in production code size.
- **Sensing/energy:** No production polling, timers, scans, workers, wake locks or multicast locks were added. The readiness test enumerates current Android Network state, binds a short-lived UDP socket to the selected Wi-Fi Network, uses UDP connect only to select/check the source address (no protocol payload is sent), then closes the socket. The three-Guest CI host cost is real; peak CPU/RAM and energy remain unmeasured. No near-zero-energy claim is made.
- **Next D3 gate:** Build a separate three-Guest protocol scenario on top of this lifecycle layer. It must prove independent Guest reachability and actual production-path authenticated route establishment, then send a two-recipient message using the D1b harness, verify independent ACK/fragment completion and durable Outbox state per recipient, inject a recipient-specific failure, and test Receiver restart while Observer remains live. Preserve the existing two-AVD Gate 0/1/2 default profile. Each assertion must have a failure-injection or negative control where practical; the test must not seed RouteBindings or synthesize ACKs. Keep the three-peer profile unavailable until all applicable CI jobs and protocol evidence are terminal success.
