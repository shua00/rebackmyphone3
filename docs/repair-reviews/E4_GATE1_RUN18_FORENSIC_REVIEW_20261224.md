# E4 Gate 1 Run #18 forensic review — 2026-12-24

## Scope and final run state

- Run ID: `51523268703`
- Job ID: `159231880841`
- Branch: `integration/device-finder-mainline`
- Tested commit: `86c888fdbfa7165841c72f053233a8a50e8a26ef`
- Final run conclusion: `cancelled` (manual cancellation by the user).
- The first nine workflow steps succeeded. The production-delivery step was cancelled; the diagnostics-upload step and all post/cleanup steps completed successfully.
- Diagnostic artifact: `e4-gate1-dual-avd-diagnostics`, ID `17744181174`, 46,096 bytes, SHA-256 `cd099d1d720026a79f5992d0967af8ad16955970402dd137747ebe2dcb58b3cf`.

This is a failed/incomplete Gate 1 attempt, not a pass and not an automatically concluded timeout.

## Production protocol evidence

Both role instrumentations actually ran:

- Sender instrumentation failed with `all fragment ACK bits must be durable`; expected bitmap `111111111`, observed `000000000`. The target remained `sent`, with six attempts; last attempted/sent endpoint was `10.0.2.17:8888`.
- Sender ACK ingress socket `:::8887` was present, bound, open, and reported current. The dispatch context, PathVersion, resource owner, and route binding were also reported current. No ACK receiver failure string was reported.
- Receiver instrumentation failed after `243.089` seconds because the complete message was absent from its own SQLite Inbox.
- Receiver production UDP/8888 listener was present, bound, open, and reported current.
- Receiver logs contain the production listener-ready event and peer HELLO processing, but no evidence of fragment receipt, durable fragment ACKs, Inbox commit, or final authenticated `chat.ack status=stored`.

Thus the production delivery path did not pass. The logs show a real protocol-path failure, not merely an AVD boot or instrumentation-start failure.

## Network evidence and unresolved root cause

The captured pre-test topology was:

| Guest | wlan0 | eth0 |
|---|---|---|
| Sender | `10.0.2.16/24` | `10.0.2.15/24` |
| Receiver | `10.0.2.17/24` | `10.0.2.15/24` |

Both AVDs therefore expose the same `eth0` IPv4 address in addition to their distinct WLAN addresses.

The intended WLAN unicast route was present on both guests:

- Sender route lookup to `10.0.2.17 from 10.0.2.16` selected `wlan0`.
- Receiver route lookup to `10.0.2.16 from 10.0.2.17` selected `wlan0`.
- Neighbor tables showed the peer WLAN IP on `wlan0` with distinct MAC addresses.

However, the production peer-discovery logs expose a conflicting identity/endpoint observation:

- Receiver logged sender `peer.hello` source as `10.0.2.15:8888`, then sent `peer.ack` to `10.0.2.15:8888`.
- Sender logged the receiver's verified peer route as `10.0.2.15:8888`.
- `10.0.2.15` is simultaneously each guest's own `eth0` address, not the other guest's WLAN address.

The production listener is Network-bound but wildcard-bound for broadcast reception. The accepted Gate 0 smoke instead binds its test socket to the exact WLAN local address after `Network.bindSocket`. Gate 0 therefore does not establish that the wildcard-bound production listener's outbound discovery datagrams use the WLAN source address in this topology.

This duplicate `eth0` address and the observed `.15` peer endpoint are confirmed topology contamination and a strong investigation lead. They are not yet proven to be the sole cause of the missing production data fragments: the captured route lookup to the intended `.17` WLAN endpoint selected `wlan0`, and the artifact lacks post-failure packet/iptables counters. Do not change production runtime code based only on this correlation.

## Why the workflow remained active after instrumentation failures

The instrumentation output proves that the sender and receiver tests had already failed, while the enclosing workflow step did not reach a terminal result before manual cancellation.

The failure branch currently calls `stop_receiver_instrumentation()` before capturing failure-time diagnostics. That helper issues remote ADB force-stop commands and then waits for the local instrumentation ADB process. The EXIT cleanup also invokes unbounded `adb emu kill` commands and unbounded `wait` calls for emulator processes.

This makes the failure path capable of masking the actual test failure and holding the CI step open. The uploaded artifact contains only the two initial network snapshots; it has no post-failure network snapshots, consistent with diagnostics not being reached before the user cancelled the run.

## Corrective batch

1. Capture sender/receiver logcat, instrumentation output, UDP counters, routes, socket state, and firewall counters immediately when the sender instrumentation fails, before stopping the receiver.
2. Put hard upper bounds on every remote force-stop, emulator shutdown, process-group termination, and wait. Do not allow EXIT cleanup to wait indefinitely.
3. Isolate this WLAN-only Gate 1 AVD topology from the emulator's duplicate-address cellular `eth0` path, then assert the resulting interface/route state before starting production instrumentation.
4. Run the existing Gate 0 direct guest-to-guest UDP echo as a fast preflight on the same AVD pair after topology isolation. It must complete before production services are started.
5. Keep all production Outbox, nine-fragment ACK bitmap, Inbox exact-body, fragment cleanup, authenticated final ACK, and terminal-state assertions unchanged.

No production runtime changes are authorized by this review. No host UDP relay, ADB port forwarding, or host bridge is permitted. Gate 1 remains not accepted.
