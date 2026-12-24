# E4-Dual-AVD UDP Topology — Feasibility and Test Design

**Review date:** 2026-12-24  
**Branch:** `integration/device-finder-mainline`  
**Purpose:** Define a valid independent-host Android UDP test topology before changing the E4 harness.  
**Decision:** Feasible in principle with the Android Emulator 36.5+ shared virtual Wi-Fi network. Do not reuse the two-process/single-AVD topology as a network-host substitute.

## 1. Why a new topology is required

Two Android Service processes inside one emulator have distinct Linux PIDs and can use separate SQLite files, but they share the emulator's network namespace, interfaces, addresses, and routing table. They are not independent LAN hosts.

The current CI emulator log identifies Emulator 37.3.10, which is newer than the 36.5 networking change. Android's current documentation says Emulator 36.5+ instances can share a virtual Wi-Fi network and communicate as distinct devices; earlier versions isolate instances behind separate virtual routers and require explicit redirection.

References:
- Android Emulator interconnect documentation: https://developer.android.com/studio/run/emulator-networking-interconnect
- Android Developers Blog, 2026-04-13: https://developer.android.com/blog/posts/test-multi-device-interactions-with-the-android-emulator

## 2. Proposed topology

Run two independent AVD instances on the same Ubuntu GitHub Actions runner:

| Role | AVD | Emulator console / ADB | App role |
|---|---|---|---|
| A | `e4_sender` | 5554 / 5555 | Sender TrackingService + Outbox |
| B | `e4_receiver` | 5556 / 5557 | Receiver TrackingService + UDP/8888 listener |

Requirements:

- Emulator binary version >= 36.5; fail fast if the runner supplies an older emulator.
- Use the default shared Wi-Fi networking feature; do not pass `-feature -WiFiPacketStream`.
- Confirm each AVD has a distinct `wlan0` IPv4 address and that both addresses are mutually reachable before starting the protocol test.
- Keep each AVD's SQLite database independent by virtue of separate Android instances; retain the existing Debug-only database isolation logic where useful for same-device process tests.
- Do not use host-side UDP relay, adb TCP forwarding, or a Messenger bridge as a substitute for the device-to-device UDP path in the acceptance test.

## 3. Test orchestration design

The existing single-device instrumentation test cannot directly bind Messenger objects across two AVDs. Replace that cross-device orchestration layer, not the production protocol path.

Recommended host orchestration:

1. Build/install the same Debug APK and AndroidTest APK on both AVDs.
2. Start the receiver-role instrumentation on AVD B. It starts the Debug receiver Service, waits for the production primary UDP listener on port 8888, and reports a ready marker through instrumentation output/logcat.
3. Start the sender-role instrumentation on AVD A. It starts the Debug sender Service and invokes the real production Outbox/send entry point.
4. The receiver must receive fragments through its actual production UDP listener and ingress path, commit the complete body to its own SQLite Inbox, and emit the authenticated final `chat.ack` over the actual UDP route.
5. The sender must receive fragment ACKs and final authenticated `chat.ack` through the production ingress/validation path, persist the ACK bitmap and terminal Outbox state.
6. The host script waits for both instrumentation processes, checks their exit codes, and collects per-device logcat on failure.

The instrumentation contracts should be role-specific so each AVD runs only its assigned role. Avoid launching the full test class on both devices if that would duplicate sender and receiver roles.

## 4. Stage gates

### Gate 0 — Network topology smoke (no production protocol claims)

- Boot both AVDs simultaneously.
- Record emulator version, AVD serials, `wlan0` addresses, routes, and interface capabilities.
- Verify distinct IP addresses and direct bidirectional UDP echo between the two Android guests.
- Verify the dedicated test UDP/18888 receiver socket binds to the receiver's wlan0 address and receives packets from the sender's wlan0 address.
- Fail closed if the runner falls back to isolated per-emulator NAT or the two guest IPs are not distinct.

This gate validates the test network only; it is not E4 message-delivery acceptance.

### Gate 1 — Production-path long-message E2E

- One 2700-byte message (9 fragments) through actual sender Outbox and receiver production listener/fragment coordinator.
- Assert receiver Inbox commit precedes final authenticated `chat.ack`.
- Assert sender fragment ACK bitmap is `111111111`.
- Assert sender Outbox becomes terminal only after the final authenticated ACK.
- Assert receiver fragment staging is cleared after Inbox commit.
- Repeat a second message on the same peer pair to catch first-window/continuation races.
- Capture per-device PIDs, database paths, guest IPs, listener/lease/path generation evidence, ACK bitmap, and final ACK status.

## 5. Resource and CI considerations

Two simultaneous x86_64 AVDs will increase memory and CPU use. Start with 2 cores and 1536–2048 MB per AVD, but measure runner stability before treating the configuration as reliable. Boot and readiness waits must be bounded. Always terminate both emulator processes in a workflow cleanup trap.

Keep the current single-AVD process/SQLite and process-restart tests as a separate, cheaper test job. The dual-AVD job should be a separate E4 network job so a topology startup failure is distinguishable from a protocol regression.

## 6. Explicit non-goals

- This emulator topology does not prove physical Wi-Fi, hotspot, STA+AP, VPN, roaming, multicast discovery, or OEM-specific behavior.
- A successful unicast UDP path does not prove broadcast/multicast behavior.
- Do not change production runtime code merely to accommodate the CI emulator topology.
- Do not re-enable the ignored same-emulator UDP test as a substitute.

## 7. Gate 0 result and next implementation batch

Gate 0 was accepted on 2026-12-24 by Run #4509 (final workflow attempt 3, 10/10 jobs successful); Run #4508 is an earlier corroborating pass. See `E4_DUAL_AVD_GATE0_ACCEPTANCE_REVIEW_20261224.md` for the complete evidence and limits. The direct UDP smoke explicitly binds sockets to Android's `TRANSPORT_WIFI` Network and their wlan0 local addresses; this avoids ambiguous duplicate eth0/wlan0 subnet routes without root route mutation.

Next implement Gate 1: role-specific sender/receiver instrumentation across the two AVDs, using the actual Device Finder Outbox, UDP/8888 production listener, fragment ACK ingress, Inbox commit, and authenticated final `chat.ack`. Keep Gate 1 separate from this Gate 0 topology acceptance and do not change production runtime classes merely to accommodate CI.
