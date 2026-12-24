# E4 Gate 1 — Dual-AVD Production LAN Chat Delivery Design

**Review date:** 2026-12-24  
**Branch:** `integration/device-finder-mainline`  
**Design baseline:** `d8f0c1ac193abd72c8748fd5aa66d6f82f0e63dd`  
**Production branch:** `feature/lan-p2p-v2-only` (must remain unchanged)  
**Decision:** **DESIGN ACCEPTED FOR IMPLEMENTATION**; no Gate 1 delivery claim is made by this document.

## 1. Purpose and evidence boundary

Gate 0 (#4509, final workflow attempt 3) proves direct UDP unicast between two separately booted Android Emulator guests over their Android Wi-Fi Networks. It uses test port UDP/18888 only.

Gate 1 must prove one complete Device Finder long-message delivery across those two independent guest network namespaces, using:

- the sender's real `TrackingService` Outbox admission and production `sendLocalUdpMessage` path;
- the receiver's production primary LAN chat listener on UDP/8888;
- production fragment storage, assembly, Inbox persistence, and fragment acknowledgement logic;
- the sender's registered UDP/8887 ACK ingress socket and production `handleSecondaryLanRealtimePacket` handler;
- the production authenticated final `chat.ack status=stored` handling which marks the Outbox target terminal.

Gate 1 must not be described as physical-device, OEM, broadcast-discovery, hotspot, VPN, roaming, or Internet-free router acceptance. It is a dual-AVD production-protocol integration test.

## 2. Existing reusable implementation

The current integration branch already contains the following Debug-only harness and test assets:

- `app/src/debug/java/com/example/devicefinder/E4CrossProcessSessionHarness.java`
  - `CONFIGURE_RECEIVER`: waits for TrackingService startup, refreshes the production complete path plan, waits for the current production primary listener lease, and records the sender ACK endpoint as a verified peer route.
  - `CONFIGURE_SENDER`: creates a sender ACK ingress socket on UDP/8887, binds it to the selected Android Wi-Fi Network, registers a versioned production listener lease/resource owner, captures a `LanChatDispatchContext`, records the receiver UDP/8888 route, and starts the receive loop.
  - `SEND_LONG_MESSAGE`: enqueues a durable Outbox message with a one-recipient snapshot and invokes the production `TrackingService.sendLocalUdpMessage` method.
  - ACK receive loop calls `TrackingService.handleSecondaryLanRealtimePacket(socket, packet, elapsedRealtime, context)`; it does not synthesize ACK database writes.
  - `SENDER_STATUS` and `RECEIVER_STATUS` expose durable Outbox/Inbox and lease/route diagnostics.
- `E4ProcessProbeService` and the Debug-only `E4LocalProcessService` / `E4RemoteProcessService` provide role-specific TrackingService instances and separate Debug SQLite files.
- `E4IndependentProcessIsolationTest.longMessageDeliveryUsesProductionUdpAndAckGatesAcrossProcesses` already describes the intended long-message assertions, but is intentionally ignored because two processes in one AVD are not independent UDP hosts.
- `E4DualAvdUdpTopologySmokeTest` establishes the working Android Wi-Fi Network binding pattern, but its test-only UDP/18888 socket is not a Gate 1 substitute.

These assets should be extended/reused. Do not create another parallel E4 service hierarchy or duplicate production protocol implementation.

## 3. Two-AVD role orchestration

The workflow must launch the instrumentation runner separately on each AVD. The instrumentation test is role-driven by arguments and binds only the corresponding Debug TrackingService on that AVD.

### Receiver AVD

1. Boot as a separate cold-boot guest and confirm a distinct wlan0 IPv4 address.
2. Run the receiver-role instrumentation test.
3. Bind `E4RemoteProcessService` and invoke `CONFIGURE_RECEIVER`.
4. Wait until the actual production primary listener is current on UDP/8888, with its production PathVersion, Lease, resource owner, and receive thread.
5. Keep the bound Service and instrumentation alive while sender delivery is running.
6. After sender completion, query the receiver's own SQLite Inbox and assert exact body equality, zero remaining partial-fragment rows, and current listener/lease diagnostics.
7. Stop the Debug session cleanly.

### Sender AVD

1. Boot as a separate cold-boot guest and confirm a distinct wlan0 IPv4 address.
2. Run the sender-role instrumentation test.
3. Bind `E4LocalProcessService` and invoke `CONFIGURE_SENDER`.
4. Register the UDP/8887 ACK ingress socket with the real runtime/registry and capture the production dispatch context.
5. Freeze exactly one recipient: the receiver AVD's stable E4 peer ID and current wlan0 UDP/8888 endpoint.
6. Enqueue the 2700-byte message through the real durable Outbox API and invoke the real `sendLocalUdpMessage` entry point.
7. Poll durable sender status until all nine fragment ACK bits are set and the target is terminal, with a bounded deadline.
8. Assert no ACK receiver failure and no stale session socket/context/PathVersion/Lease/route binding.
9. Stop the Debug session cleanly.

The receiver role must be started and report readiness before the sender role begins. The receiver must not exit merely because the first fragment arrives.

## 4. Network and socket binding requirements

The Gate 0 topology has duplicate eth0/wlan0 routes in the same emulator subnet. Therefore a wlan0 destination address alone does not prove the selected egress path.

- Use two independent AVDs, distinct ADB serials, distinct Linux PIDs, distinct wlan0 MACs, and distinct wlan0 IPv4 addresses.
- Reuse the Gate 0 shared virtual Wi-Fi topology and Emulator >=36.5.
- Do not use host UDP relay, ADB port forwarding, root route mutation, packet injection, or a host-side message bridge.
- The production receiver listener must remain the real TrackingService listener on UDP/8888 and retain its own path/lease lifecycle.
- The sender's UDP/8887 ACK ingress socket is a Debug harness socket, but it must be bound to the selected Android Wi-Fi Network and registered with the production listener runtime/registry. Its packets must enter the production authenticated secondary-packet handler with the captured current context.
- The production sender's actual payload sockets and production receiver listener must use the path selected by the existing production path plan. Do not silently replace them with Gate 0 sockets or manually constructed test-only payload sockets.
- If the production send socket cannot select the Android Wi-Fi Network reliably on this AVD topology, stop and diagnose the production socket-binding seam. Do not claim Gate 1 success by routing around it.

## 5. Message scenario and required assertions

Use two sequential 2700-byte messages in one sender/receiver session, with unique message IDs and distinct payload characters. Each must produce nine fragments and cross the eight-fragment send window boundary.

For each message, require all of the following:

| Stage | Required evidence |
|---|---|
| Outbox admission | Durable message row and exactly one frozen receiver target |
| Fragment dispatch | Production sender dispatch path sends the nine fragments over UDP/8888 |
| Receiver ingress | Production listener receives datagrams under its current Listener Lease/PathVersion |
| Fragment persistence | Receiver stores fragment rows and emits fragment ACKs through its production ACK sender |
| Sender ACK ingress | ACK datagrams arrive on sender UDP/8887 and pass through `handleSecondaryLanRealtimePacket` with current captured context |
| Durable ACK progress | Sender Outbox bitmap becomes exactly `111111111` |
| Inbox commit | Receiver's own SQLite Inbox contains the exact original 2700-byte body |
| Fragment cleanup | Receiver has zero partial fragment rows for that message after commit |
| Final acknowledgement | Authenticated `chat.ack status=stored` is processed by the production handler |
| Terminal state | Sender's durable target is acknowledged and the Outbox message is terminal |

A receiver Inbox row alone is insufficient. A complete fragment bitmap alone is insufficient. Gate 1 passes only when both sides agree and the final authenticated acknowledgement settles the sender's durable target.

## 6. Security and test isolation constraints

- Keep all helper services, role arguments, database prefixes, and test controls in Debug source/manifest or androidTest source only.
- Do not add E4 services, receiver IDs, fixed test routes, or test ports to the production manifest or production runtime.
- Do not bypass `LanChatDispatchContext`, `LanDispatchGate`, `LanChatTargetDispatchGate`, listener Lease checks, authenticated ACK parsing, or durable Outbox/Inbox methods.
- Do not fake fragment ACKs or final ACKs with test callbacks for the UDP delivery test.
- Keep the process-death Inbox fixture separate; it deliberately does not claim UDP or authenticated ingress.
- Keep the existing same-emulator ignored test ignored. Do not un-ignore it; the new dual-AVD role runner supersedes its topology assumption.
- Clean up both AVDs and both Debug services on success and failure. Capture sender and receiver logcat, instrumentation output, IP/interface/network status, and route diagnostics on failure.

## 7. Workflow shape

Add a dedicated dual-AVD Gate 1 job alongside (not instead of) Gate 0:

1. Install Emulator >=36.5 and required headless host libraries.
2. Create two independent AVDs and cold boot with snapshots disabled and wipe-data enabled.
3. Confirm the Wi-Fi guest topology and distinct wlan0 addresses.
4. Build/install Debug app and androidTest APKs on both AVDs.
5. Start receiver-role instrumentation and wait for its explicit `READY` marker after the production UDP/8888 listener is current.
6. Run sender-role instrumentation; it sends two 2700-byte messages and waits for durable completion.
7. Require receiver instrumentation to finish with exact Inbox assertions.
8. Require both instrumentation invocations to report success; collect per-guest logs and cleanly shut down both AVDs.
9. Keep the job timeout bounded and always capture diagnostics before teardown on failure.

The existing Gate 0 job remains a separate topology prerequisite and should continue to run.

## 8. Failure classification

Classify failures before changing code:

- **Topology failure:** AVD boot, Wi-Fi network, distinct guest IP, or direct path not ready.
- **Production listener failure:** receiver has no current UDP/8888 socket/lease/receive thread.
- **Production sender path failure:** Outbox admitted but actual send path does not emit to receiver endpoint or selects an invalid path.
- **Fragment protocol failure:** fragment metadata, ordering, storage, assembly, or eight-fragment window continuation fails.
- **ACK ingress failure:** ACK datagram does not reach the registered UDP/8887 socket or is rejected by the production authenticated handler/context.
- **Durability/final ACK failure:** Inbox commit succeeds but final authenticated ACK or Outbox terminal transition does not complete.
- **Test harness failure:** instrumentation orchestration, Binder lifecycle, timeout, or diagnostics failure without evidence of a production protocol defect.

Do not patch production code for a test-harness or emulator startup failure. A production change requires a reproduced failure in the production code path, a narrowly scoped fix, and its own regression evidence.

## 9. Acceptance gate and next implementation batch

Gate 1 is not accepted until a final GitHub Actions run has all jobs terminal and successful, both dual-AVD role instrumentations pass, and the two-message evidence above is recorded in a separate acceptance review.

The immediate implementation batch is limited to:
- adding role-driven androidTest orchestration around the existing Debug harness;
- adding the dedicated dual-AVD Gate 1 workflow job;
- running CI to terminal state and fixing only demonstrated issues;
- writing a Gate 1 acceptance review only after successful evidence exists.

No production runtime change, production-branch update, or E4 acceptance claim is authorized by this design review.
