# LAN Multi-Path Runtime Integration — Batch C

Baseline: `631d9bddf76d2ee22242293d4a1a5dcb423f25b6` (Batch B accepted)  
Branch: `test/lan-multipath-runtime-c-20261213`

## Implemented in Batch C

### C1 — Per-message discovery on live secondary paths

`TrackingService` now repeats authenticated peer discovery on every current secondary path during the existing bounded message-discovery window.

The dispatch:
- Reads the immutable current `LanChatListenerPathPlan`.
- Iterates only its secondary paths.
- Resolves the exact `UNICAST` listener instance and Runtime Lease for each path.
- Requires the instance, socket, Lease, service epoch, path generation and planned-path membership to remain current.
- Calls the existing secondary HELLO path, which captures a path-specific `LanChatDispatchContext`, registers the nonce against that ingress context, and sends using that path's own socket and broadcast address.
- Does not borrow the primary socket for a secondary interface.
- Leaves the existing bounded nonce timeout and per-path listener retry policy unchanged.
- Records the number of secondary paths selected for discovery in the message-discovery log.

This closes the gap where a secondary listener emitted only a one-time startup HELLO and then remained silent during later message-discovery windows. It does not create an idle scan loop: secondary discovery is coupled to the existing message-triggered discovery event.

### C2 — Regression contracts

Added Python source-contract tests requiring:
- Every message discovery invokes secondary discovery only while the primary listener remains current.
- Secondary discovery enumerates the current Path Plan rather than arbitrary local interfaces.
- Each secondary send resolves its own current UNICAST instance, socket and Lease.
- Each path's nonce/ACK context remains bound to that exact path.
- The existing AP exact-address listener binding remains in place.

The Batch B tests for same-subnet distinct Android Networks and multiple represented secondary networks remain unchanged.

## Compatibility and safety invariants retained

- Peer Identity remains independent of IP, SSID, gateway and Path Identity.
- Peer×Path Registry remains authoritative for live verified routes.
- Every secondary send is authorized by its own current Listener Lease and Path Generation.
- Listener retirement and service destruction revoke the exact owner before socket teardown.
- The primary listener's single-path fast path remains unchanged.
- Existing AP exact-address binding is retained. The AP wildcard ingress helper is **not** wired into the service in this batch: its receive-only role, source filter, same-path UNICAST reply lease and port-sharing behavior still require a dedicated lifecycle design and device-level validation. We deliberately do not weaken the current AP isolation policy.
- SQLite peer compatibility rows are not used as multi-path route restoration authority.
- No SSID filter, unbounded retry, idle polling, or discovery loop is introduced.

## Explicitly not claimed complete

1. AP wildcard ingress runtime integration and its receive-only lifecycle.
2. Android/OEM proof that exact-address AP-bound UDP sockets receive broadcast datagrams on all target devices.
3. Physical L2 reachability between 402 and CMCC-gyw1106; same gateway and same subnet alone do not prove client-to-client broadcast reachability.
4. Multiple unrepresented local-interface candidate admission; existing fail-closed ambiguity rejection remains.

## CI acceptance

The branch workflow must pass the complete Python suite and Android `testDebugUnitTest assembleDebug` plus Slim Release build. CI does not replace Android OEM broadcast-delivery evidence.
