# LAN AP Path Admission and Ingress Boundary — Batch D

Baseline: `63e4babc82f0de629366edf9c7208af6475f1404` (Batch C accepted)  
Branch: `test/lan-ap-path-admission-d-20261213`

## Batch D outcome

Batch D replaces the former blanket rejection of multiple unrepresented local-interface candidates with bounded, deterministic admission of **multiple disjoint candidates**. It also locks down the AP ingress role boundary so the existing exact-address UNICAST listener remains the only active UDP/8888 owner per path.

## D1 — Multi-candidate admission

`LanTransferPathSet.select()` now:

- Collects all eligible unrepresented local-interface candidates after excluding interfaces already represented by Android Networks and cellular/VPN interfaces.
- Retains the existing strict candidate validation for IPv4, prefix and directed broadcast.
- Deduplicates identical snapshots by `LanPathIdentity`; conflicting snapshots for one identity fail closed.
- Rejects a candidate whose subnet overlaps any already selected Android LAN path.
- Rejects overlapping unrepresented candidate subnets.
- Admits every remaining disjoint candidate into the same immutable, deterministically sorted Path Set.

This is not a blanket “accept all interfaces” change. Ambiguous candidates still fail closed, and verified Android paths are not silently discarded.

## D2 — Independent AP Listener ownership

Existing `TrackingService.reconcileLanChatSecondaryListeners()` already iterates every secondary path and creates a path-specific Listener Instance, PathVersion, ResourceOwner, Socket and Runtime Lease. Batch D preserves and regression-tests that lifecycle for the newly admitted candidates:

- Each candidate uses its own exact local-address UDP/8888 binding.
- Each Listener has its own path identity and Generation.
- Each receive loop filters source packets against its selected path.
- Retirement revokes that exact owner/Lease before socket close.
- One path failure/retry does not retire another disjoint candidate.
- No wildcard socket is substituted into the existing UNICAST role.

## D3 — AP wildcard ingress decision

The standalone `bindDatagramApBroadcastIngressSocket()` and `LanChatBroadcastIngressPolicy` remain available and fail-closed, but Batch D deliberately does **not** activate a second wildcard socket on UDP/8888.

Reason: the current per-path UNICAST listener owns UDP/8888 and is responsible for both authenticated HELLO ingress and same-path ACK/UNICAST traffic. A second wildcard socket on the same port introduces Android/OEM-dependent port-sharing and packet-delivery behavior. The wildcard role is receive-only and permits only `peer.hello`; it cannot replace the UNICAST socket without a separate design for ACK ingress and same-path reply ownership. Enabling it without that proof would weaken, not unify, the lifecycle boundary.

The source-contract tests now explicitly prevent accidental activation from `TrackingService`. This preserves current behavior while keeping the helper/policy available for a separately validated implementation.

## Compatibility and safety invariants

- Peer Identity remains independent of IP, SSID and interface name.
- No SSID-based filtering or authentication rule is added.
- Android Network paths retain exact Network binding and Network-scoped wildcard receive.
- Unrepresented AP candidates retain exact local-address binding.
- No unbounded scan, idle discovery loop, new worker type, or global listener is introduced.
- Existing Listener Lease, Path Generation, ResourceOwner, dispatch gate, challenge and ACK path binding remain authoritative.
- Candidate subnet overlap is rejected rather than guessed or routed by interface enumeration order.

## Automated regression coverage added

- Multiple disjoint unrepresented candidates are admitted.
- Overlapping candidate subnets are rejected.
- A candidate overlapping an Android Network path is rejected.
- Secondary listener reconciliation iterates all planned paths.
- AP candidate listeners retain exact-address binding.
- The wildcard AP helper remains policy-gated and is not started as a second UDP/8888 listener by `TrackingService`.

## Explicitly not claimed complete

1. Android/OEM proof that exact-address-bound AP UDP sockets receive subnet broadcast datagrams on all supported devices.
2. Runtime activation of the separate AP wildcard receive-only role.
3. Physical L2 reachability or broadcast forwarding between SSIDs 402 and CMCC-gyw1106.
4. End-to-end multi-device acceptance on ZTE/Redmi devices; no new device test was initiated in this batch.

## CI acceptance

The full workflow must pass: Python suite, Windows socket/lifecycle gates, three-node and Rescue2 simulator gates, Armbian package checks, Android `testDebugUnitTest`, Debug APK and Slim Release APK. CI verifies code contracts, not OEM kernel broadcast delivery.
