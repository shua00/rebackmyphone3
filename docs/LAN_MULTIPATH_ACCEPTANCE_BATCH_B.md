# LAN Multi-Path Acceptance — Batch B

Baseline: `522961efe2b96b35705867580c7d5a2a52cbbe13`  
Branch: `test/lan-multipath-acceptance-b-20261213`  
Scope: regression-test contracts and acceptance boundaries only. No production transport behavior is changed in this batch.

## Compatibility invariants to preserve

1. **Peer identity is not an IP, SSID, gateway, or Path Identity.** Authentication remains protocol/nonce based.
2. **Peer×Path Registry remains authoritative for live routes.** Every route remains tied to its exact listener role, socket owner, service epoch, and Path Generation.
3. **Listener roles remain independent.** A receive-only `BROADCAST_INGRESS` may admit only `peer.hello`; it cannot become a general chat ingress or send replies directly.
4. **AP wildcard ingress remains fail-closed.** It requires a complete matching path snapshot, a unique non-overlapping candidate subnet, and source-IP filtering. Do not weaken this to an unfiltered wildcard socket.
5. **Existing Android Network behavior remains intact.** Network-backed listeners must bind the selected Android Network before wildcard receive bind. A failed Network bind must not fall back to the process default network.
6. **Existing AP exact-address isolation remains intact** until the dedicated AP ingress lifecycle is wired and proven. Do not silently replace it with a wildcard bind.
7. **Stale Listener Lease / Generation / Service epoch must never regain send authority.** Retirement of one path must not retire an independent healthy path.
8. **SQLite `lan_peers` remains a compatibility hint, not a multi-path route authority.** Do not restore an old endpoint as a current authorized route after service restart.
9. **No SSID-based rejection.** Two distinct Android Network paths with the same IPv4 subnet must remain representable independently; actual peer reachability still depends on network isolation and routing policy.
10. **Bounded discovery and retry only.** No idle scan loops, unbounded per-path retry, or discovery storms.

## Batch B test additions

- `LanChatListenerPathPlanTest.sameSubnetAndroidNetworksRemainIndependentForCrossSsidLan`
  - Two distinct Android Network handles, different interfaces, same `192.168.1.0/24`.
  - Both paths remain in the immutable Path Set; selected active Network remains primary; the other is secondary.
  - This tests absence of SSID/subnet-based path collapse, not physical L2 reachability.
- `LanChatListenerPathPlanTest.everyRepresentedSecondaryNetworkIsRetainedInListenerPlan`
  - More than one Android-backed secondary path is retained.
  - No path is silently dropped from the listener plan.

## Required follow-up integration tests (not claimed complete by Batch B)

### B1 — Per-message multi-path discovery
- Given a complete current Path Plan with STA and AP paths, one broadcast message discovery dispatches a bounded HELLO on every eligible path.
- Each HELLO uses that path's own dispatch context, broadcast address, socket, Listener Lease, and Generation.
- A path revoked between plan capture and send emits no datagram.
- A failed path does not suppress healthy-path discovery; duplicate path entries do not cause duplicate HELLOs.
- Discovery remains bounded by existing nonce/challenge and retry limits.

### B2 — AP broadcast ingress lifecycle
- AP wildcard ingress starts only after policy admission against the complete active Path Snapshot.
- It is receive-only and accepts only authenticated `peer.hello` from the candidate subnet.
- It obtains a same-path current UNICAST reply Lease before ACK; it never replies on the wildcard ingress socket.
- Overlap, incomplete snapshot, stale generation, owner revocation, bind failure, and service destruction all leave no published lease/worker.
- Existing exact-address AP listener behavior and Android Network-bound wildcard behavior remain covered as compatibility controls.

### B3 — Multi-interface and cross-SSID regression
- Same-subnet/different-SSID represented Android Networks are independently planned; SSID is not a filter.
- Different-subnet STA/AP paths retain independent listener leases and Peer×Path routes.
- Overlapping unrepresented AP candidates remain fail-closed until interface roles and ingress disambiguation are explicit.
- Retiring/changing one path preserves the other path's lease, route, and ability to discover.
- Same default gateway alone is not treated as proof of a shared L2 broadcast domain.

## Exit criteria

Batch B is complete when the regression tests above pass in CI and the required integration tests are either implemented or explicitly carried into the production integration batch. Passing this batch does **not** claim that per-message multi-path discovery or AP wildcard ingress is already wired into `TrackingService`.
