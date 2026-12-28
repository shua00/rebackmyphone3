# Device Finder AVD Three-Role Orchestration Design

Date: 2026-12-29  
Target branch: `integration/device-finder-mainline`  
Design baseline: `d0016b65db972a6ada3ac46fdaceb6373716254d`  
Status: **DESIGN BASELINE — no 3-AVD execution claimed**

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
- `three_peer_isolation`: sender + receiver + observer.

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

## 12. Current status and next action

At this design baseline:
- existing dual-AVD Gate 0/1/2 is accepted and must remain intact;
- role-specific Debug services, artifacts and bounded cleanup already exist;
- host orchestration is still fixed to two AVDs;
- the 3-AVD role map, lifecycle manager and Observer scenario are not implemented.

Next implementation unit is Stage A: add and test the role-plan validator without touching the production app or rewriting the 62 KB workflow. Only after that validator is green should Stage B migrate the existing workflow in one controlled batch.
