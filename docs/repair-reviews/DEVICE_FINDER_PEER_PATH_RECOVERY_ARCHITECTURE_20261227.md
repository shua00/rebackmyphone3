# Peer×Path Recovery Authorization Architecture — 2026-12-27

**Work batch:** BC-06 / U28  
**Status:** BC-06A–F IMPLEMENTED/VERIFIED ON INTEGRATION; U28 CLOSED ON INTEGRATION. U01 ART API30/API35 parity and OEM field validation remain open.  
**Authority:** `integration/device-finder-mainline`  
**Scope:** Python LAN P2P route persistence/recovery dispatch and the Android final target-dispatch gate.  
**Not in scope:** U39 observation ordering (BC-07A), Python recovery worker Event/deadline/Stop lifecycle (BC-07B), U08 ACK Peer-type handling, Stage-0 E2E/shutdown (BC-08), whole-branch PR #19 absorption, Production promotion, deployment, APK installation, or physical-device operation.

## 1. Decision summary

The user approved a maintainability-first architecture upgrade and explicitly allowed dropping compatibility with old internal Python/Android recovery implementations where compatibility would preserve duplicate or unsafe logic.

Adopt these decisions:

1. A Peer is a durable device identity. A Path is one locally observed network attachment. A Route is a verified Peer×Path endpoint lease. An IP address is not an identity and is not a Path.
2. Python route state is stored per `(receiver_scope, peer_id, path_fingerprint)` in `lan_peer_routes`; every authorization-relevant mutation advances a monotonic `route_version`.
3. Historical `last_endpoint` / `last_sent_endpoint` values are provenance only. They never authorize a new send.
4. Recovery uses one immutable, target-level snapshot read from one SQLite read transaction. The snapshot is a candidate, never a capability.
5. A stale snapshot cannot reserve an attempt or emit a datagram. The final dispatch operation rechecks the exact route token, lease, endpoint and Outbox target under SQLite write serialization, then sends on that exact local Path.
6. Python must capture the local interface of each inbound datagram from OS packet metadata. It must never infer Path from the peer source IP, subnet heuristics, or a default route.
7. Android retains its existing PathVersion, Listener Lease, Peer×Path RouteBinding and Path Write Gate. Add the missing exact target RouteBinding guard inside the same gate immediately before `socket.send()`.
8. Keep LAN P2P v2 packet semantics unchanged unless implementation evidence proves a wire-protocol change is unavoidable. Internal database/API compatibility and downgrade compatibility are not requirements.
9. Preserve durable business data during schema migration. Route records without trustworthy local Path provenance are not migrated as verified routes; peers must be reverified.

This is a deliberate internal architecture break, not a whole-product protocol break.

## 2. Why the current design must change

The current Python recovery path combines a due-Peer query, a second known-Peer query, a later pending-target query and a separate attempt update. The queries can observe different database states. Historical endpoint data can keep long-fragment work eligible after the Peer route becomes suspect or expires. The attempt CAS checks Outbox state/backoff but not the current Peer route token.

The current Python `lan_peers` key is `(receiver_scope, peer_id)`; it cannot represent simultaneous routes for the same Peer over STA, AP, VPN or other interfaces. The wildcard UDP listener currently uses `recvfrom()`, which supplies the remote endpoint but not the local destination/interface. Therefore the current code cannot safely assign an inbound observation to a local Path.

Android already has most of the required model, but the current sender revalidates Path/Lease inside the Path Gate without revalidating the exact target RouteBinding in that same critical section. A target route can be replaced while the captured Listener Path remains live.

The Cross-Platform source branch does not close U28: its recovery-scan wrapper still invokes two separate loaders, and its test does not assert endpoint/status/lease coherence.

## 3. Canonical Python data model

### 3.1 Peer identity

Keep `lan_peers` as an identity/metadata table only:

- key: `(receiver_scope, peer_id)`;
- identity metadata: peer type, service ID, protocol/capabilities, peer-advertised network metadata, first/last observation times;
- no endpoint, lease, active/suspect route or dispatch-authorization fields.

Do not retain two authoritative copies of route state in `lan_peers` and `lan_peer_routes`.

### 3.2 Peer×Path route

Create `lan_peer_routes` with the logical key:

```sql
PRIMARY KEY (receiver_scope, peer_id, path_fingerprint)
```

Required fields:

- `receiver_scope`, `peer_id`, `path_fingerprint`;
- `interface_name`, `interface_index`, `local_address`, `prefix_length`;
- `endpoint_ip`, `endpoint_port`;
- `status` (at least suspect, active, retired);
- `last_seen_at`, `last_verified_at`, `lease_expires_at`;
- `route_version` (positive monotonic integer).

`path_fingerprint` is a deterministic hash of normalized interface name + local IPv4 address + prefix length. The OS interface index is stored as a current runtime binding, but is not the sole stable identity. The source endpoint is never used to derive the fingerprint.

Increment `route_version` whenever endpoint, verification, lease, status, interface binding or other authorization-relevant route state changes. A→B→A must not restore an earlier token. Retain route tombstones (e.g. status=retired) rather than deleting and recreating a row with a reset version. Bound/clean up stale identity and route history only through an explicit retention rule that preserves the monotonic token guarantee.

### 3.3 Outbox target provenance

Keep message/target identity, ACK state, attempt count, backoff and fragment bitmap durable. Add path-scoped provenance such as:

- `last_attempt_path_fingerprint`, `last_attempt_route_version`;
- `last_sent_path_fingerprint`, `last_sent_route_version`.

Existing endpoint strings may remain as diagnostic/history fields, but must never appear in route authorization predicates.

A target can have multiple current route candidates. A recovery snapshot may therefore contain one row per unacked target×eligible route. Prefer a previously successful current path where still valid; otherwise use a deterministic, bounded route ordering. A missing route means no unicast recovery send, not a fallback to historical endpoint.

## 4. Trustworthy local Path identity on Python

The current wildcard listener should remain a single listener; do not add one listener thread/socket per interface merely to learn the ingress path.

Implement a small platform adapter in the network-path module:

- **Linux:** enable `IP_PKTINFO`; receive with `recvmsg()`; capture interface index and the local address from `in_pktinfo`. Send with `sendmsg()` and `IP_PKTINFO` so the kernel uses the same local interface/source address.
- **Windows:** enable `IP_PKTINFO`; obtain `WSARecvMsg` and `WSASendMsg` extension pointers through `WSAIoctl(SIO_GET_EXTENSION_FUNCTION_POINTER)`; parse `IN_PKTINFO` (interface index and local/destination address) and send with the matching `IN_PKTINFO` control data.
- Map packet metadata to exactly one current `IPv4InterfacePath`. For broadcast destination metadata, resolve by interface index plus an unambiguous broadcast-address match. If zero or multiple candidates match, Path is unknown and cannot create an active route.
- Validate the stored interface name/index/local address before sending. A stale or unavailable interface fails closed.
- Unsupported OS, missing ancillary data, malformed control data or ambiguous mapping never silently falls back to `recvfrom()` + `sendto()` for a route-authorized unicast.

The adapter must expose a small typed contract (e.g. immutable `IngressPath` / `IPv4InterfacePath`, `recv_datagram_with_path()`, `send_datagram_on_path()`). Keep ctypes/WSA structures isolated inside the Windows adapter; do not spread platform-specific structures into `server2.py` or the recovery database layer.

Official API references:
- Windows `IP_PKTINFO`: https://learn.microsoft.com/en-us/windows/desktop/WinSock/ip-pktinfo
- Windows `WSARecvMsg`: https://learn.microsoft.com/en-us/windows/win32/api/mswsock/nc-mswsock-lpfn_wsarecvmsg
- Windows `IN_PKTINFO`: https://learn.microsoft.com/en-us/windows/win32/api/ws2ipdef/ns-ws2ipdef-in_pktinfo
- Windows `WSASendMsg`: https://learn.microsoft.com/en-us/windows/win32/api/winsock2/nf-winsock2-wsasendmsg
- Linux `IP_PKTINFO`: https://manpages.ubuntu.com/manpages/tenacious/man2/IP_PKTINFO.2const.html

### 4.1 Ingress and challenge binding

Carry the immutable ingress Path metadata through `BoundedPacketDispatcher` to the authenticated handler. A `peer.hello` observation may update identity and mark a changed endpoint suspect, but cannot activate a route. A directed challenge record must bind nonce + expected Peer + endpoint + path fingerprint. Only a matching authenticated `peer.ack` received with the same Path token can activate/renew that Peer×Path route and advance its route version.

Replies to `peer.hello`, chat messages and fragments, and their ACKs must use the observed ingress Path. If Path metadata is unavailable, the message may be durably recorded, but the server must not invent a Path or send an unbound unicast ACK/route-authorizing response. This is fail-closed behavior, not a fallback to a guessed interface.

## 5. Atomic recovery snapshot and dispatch

### 5.1 Snapshot

Replace the separate recovery due-Peer scan + known-Peer scan + pending-target endpoint lookup with one API, e.g. `load_recovery_snapshots()`.

Within one SQLite read transaction, join:

- pending Outbox message;
- exact unacked target and retry/fragment state;
- current active Peer×Path route rows;
- verified timestamp and unexpired lease;
- path fingerprint, interface binding and route version.

The query excludes suspect, retired, unverified, expired, ACKed and terminal rows. It applies the existing retry budget/backoff and a bounded result limit. The returned immutable snapshot contains all fields required to build and send the packet; do not issue a second route lookup that can silently replace its endpoint.

### 5.2 Reservation and final authorization

A snapshot is never send authority. The final dispatch API receives the snapshot token and performs a fresh conditional transaction:

1. `BEGIN IMMEDIATE` serializes this decision against route updates and target ACK/state writes in every process sharing the SQLite ledger.
2. Recheck target identity, ACK/terminal state, retry budget/backoff, route key, exact `route_version`, endpoint, active status, verified timestamp and lease expiry.
3. If any check differs, rollback/return stale without incrementing attempts and without emitting a datagram.
4. If checks pass, emit the datagram using the snapshot's exact local Path metadata through `send_datagram_on_path()` while the write transaction still prevents a route mutation from committing between authorization and egress. Never fall back to ordinary `sendto()` for a fixed target.
5. Record successful endpoint + path/version provenance; on send failure persist the failure/backoff state without claiming successful-send evidence. Storage failure before authorization fails closed.

For bounded fragment recovery, the same operation revalidates the route token and ACK bitmap, then emits at most one existing 8-datagram flight (or the existing completion probe) on that Path. ACK-driven continuation also requires a current route token even when it does not consume a retry attempt. Do not create an unbounded transaction or send loop.

The bounded write transaction may briefly serialize ACK/route writes during one datagram or one maximum-8-packet fragment flight. Measure lock duration and queue impact in tests. Message IDs, fragment deduplication and ACK bitmaps retain at-least-once recovery semantics if a process dies after a datagram leaves but before SQLite commit.

### 5.3 No alternate authorization path

Audit every Python unicast chat/recovery call site, including short messages, fragment retries, ACK-driven fragment continuation and any legacy `send_outbox_to_active_peers()` helper. No function may send a fixed recipient to a historical endpoint merely because an Outbox row contains one. Discovery broadcast remains a separate bounded discovery operation and must use explicit per-interface broadcast Path metadata.

## 6. Android final dispatch guard

Retain existing Android route registry and lifecycle model; do not create a second Android route database/model for this fix.

Adapt the narrow Cross-Platform `DispatchGuard` idea:

- carry the exact `RouteBinding` (Peer, Path fingerprint, Listener/PathVersion and endpoint) with each target dispatch;
- evaluate a side-effect-free in-memory guard inside `LanChatPathDatagramSender`'s existing `LanDispatchGate` critical section, immediately before `socket.send()`;
- the guard verifies that the exact binding is still current, usable and dispatch-eligible, and still matches the intended Peer/endpoint;
- route registry mutations/revocations must use the same Path Write Gate, so the check and send share one serialization boundary;
- do not perform SQLite reads, network calls, waits or logging-heavy work inside the Path Gate;
- a failed Path A send may try Path B only through the real dispatch failure path and a freshly captured, independently verified Path B binding. No cached endpoint-only fallback.

Preserve fragment window bounds, ACK/target serialization and existing listener/socket/MulticastLock ownership.

## 7. Schema migration and compatibility policy

This upgrade does **not** require compatibility with old internal recovery APIs, old Python route table semantics, or database downgrade to old code.

Migration requirements:

- introduce an explicit LAN P2P schema version/migration gate;
- rebuild `lan_peers` as identity-only and create `lan_peer_routes`;
- copy durable Peer identity/metadata and last-observed timestamps;
- do **not** migrate old endpoint/lease rows into active routes: old rows have no trustworthy local Path provenance and must be reverified;
- preserve Outbox messages, fixed recipient snapshots, target ACK/attempt/backoff state, fragment ACK bitmaps, Inbox/deduplication records, stable service identity and unrelated server data;
- retain old endpoint strings only as provenance where useful; all new send code must ignore them for authorization;
- fail closed if migration is partial or schema version is unknown; migration must be atomic and idempotent;
- no dual-read/dual-write compatibility mode and no downgrade guarantee.

The LAN P2P v2 wire envelope remains unchanged in this batch. A peer running older software can still participate in basic authenticated communication, but the older sender cannot inherit the new local route-authorization guarantees. This limitation must be explicit in release/verification notes.

## 8. Required race and regression matrix

At minimum:

1. Snapshot read vs route endpoint update.
2. Route A→B→A; old route token cannot become current again.
3. Lease expires after snapshot.
4. Same-endpoint observation becomes suspect/verification cleared.
5. Changed suspect endpoint cannot be used.
6. Historical `last_endpoint` / `last_sent_endpoint` without active route gives no send.
7. ACK or terminal Outbox state arrives after snapshot.
8. Two workers race; at most one attempt/send wins.
9. Route update races final dispatch; either update wins and send is rejected, or dispatch wins and completes on the exact old Path before update commits.
10. Path metadata absent, malformed, ambiguous, interface removed or interface index/name no longer matches.
11. Windows WSARecvMsg/WSASendMsg real UDP metadata and source-interface behavior.
12. Linux recvmsg/sendmsg IP_PKTINFO real UDP metadata and source-interface behavior.
13. Android RouteBinding retires while Listener PathVersion remains current.
14. Path A send fails and Path B succeeds only after fresh verified binding.
15. Fragment bitmap/continuation uses the same route token and bounded window.
16. SQLite busy/IO/corrupt/schema migration failure: no unauthorized datagram and no false attempt-success evidence.
17. Upgrade migration preserves all business rows and intentionally invalidates unverifiable old routes.
18. Mixed-version basic LAN protocol smoke; do not claim old-version send safety.

Use two SQLite connections/process barriers, deterministic fake sockets, and loopback UDP tests. Assert both database effects and datagram counts; query-result size alone is insufficient.

## 9. Resource, energy and maintainability guardrails

- No periodic interface polling, peer scans, recovery polling, new timers, or background workers in BC-06.
- Packet metadata is captured on the existing receive event. Interface mapping is local-only and bounded; cache only if invalidation remains event/demand-driven and cannot authorize a stale interface.
- Reuse the existing single wildcard UDP listener and bounded dispatcher; no per-interface listener fleet.
- Keep ctypes/OS socket details isolated in one adapter. Recovery SQL and policy remain platform-neutral.
- Snapshot is bounded; fragment flight remains at most 8 datagrams; SQLite authorization transaction has a strict bounded send section.
- No new listener/socket/MulticastLock/WakeLock. Existing resource ownership and stop semantics remain unchanged; worker lifecycle changes belong to BC-07B.
- Expected benefits: remove duplicate inconsistent reads; prevent stale/suspect/expired route sends; support simultaneous Python Peer×Path routes; bind actual egress to the route that was verified; eliminate parallel compatibility branches.
- Costs/risks: platform-specific Windows Winsock adapter and SQLite write-lock duration. These are justified only if both Windows and Linux tests prove correct and bounded behavior.
- No near-zero-energy claim without device measurements or suitable idle/resource proxies. CI can establish no new idle wakeups/timers/workers, not physical battery consumption.

## 10. Implementation sequence and exit gates

Execute one sub-batch at a time on Integration; do not create a temporary branch.

- **BC-06A — Design baseline (this document):** approved decisions, source references, migration and race matrix. Exit: documentation synchronized.
- **BC-06B — Python Path metadata:** Linux/Windows receive/send adapter, immutable Path identity, dispatcher propagation, challenge bound to Path. Exit: Windows + Ubuntu real loopback metadata/source-path tests pass; ambiguous metadata fails closed.
- **BC-06C — Python schema and route lifecycle:** atomic versioned migration, identity-only Peer table, Peer×Path route upsert/tombstone/version, challenge activation, route query APIs. Exit: migration preservation/idempotence and route A→B→A tests pass.
- **BC-06D — Python recovery/dispatch:** one transaction snapshot, final route/target CAS and path-bound send; fragment and all unicast call sites audited. Exit: race matrix + fake-socket no-send/no-attempt assertions pass.
- **BC-06E — Android final guard:** exact target RouteBinding check inside Path Gate; production entry/fallback/fragment tests. Exit: target-binding retirement race is rejected; verified Path B fallback still succeeds through real dispatch path.
- **BC-06F — Cross-platform integration and CI:** mixed-version basic protocol, Windows/Linux simulators, Python suite, Android unit/build, E4 process/SQLite, dual-AVD UDP where workflow triggers. Exit only when every applicable Actions job reaches terminal state and exact tested SHA is recorded.

After each sub-batch, assess code benefit/cost, test coverage, energy/resource effects, and map related third-party audit/field issues individually. No issue is auto-closed by a code change or CI pass.

## 11. Explicit boundaries

- Integration only: `integration/device-finder-mainline`.
- Production branch remains unchanged.
- PR #17 and PR #19 remain Open/Draft/Unmerged; no merge or close.
- No Production promotion, deployment, APK installation, service restart or physical-device action.
- BC-07A, BC-07B, U08 and BC-08 remain separate; do not silently absorb them into U28.
- BC-06/U28 is not closed until code, tests, exact-SHA CI, documentation, race matrix and audit/field cross-map are complete.

## 12. BC-06B implementation evidence — CLOSED 2026-12-27

**Tested Integration SHA:** `e31c0a6423422168d6803ca9d4433a7a388f0852`  
**Actions Run:** #4731 / `52028335664` — all applicable jobs terminal SUCCESS; Android APK build was SKIPPED by change detection because no Android source changed.

Implemented:
- `lan_p2p_network_paths.py`: immutable `IPv4InterfacePath` / `IngressPath`, stable path fingerprint, exact Linux and Windows ingress resolvers, Linux IP_PKTINFO `recvmsg/sendmsg`, Windows IP_PKTINFO `WSARecvMsg/WSASendMsg` adapter isolated behind one module API.
- `server2.py`, `rescue2.py`, `chat.py`: enable packet metadata on existing wildcard UDP sockets and pass exact ingress metadata to the existing bounded dispatcher. No per-interface listener fleet.
- `lan_p2p_core.py`: `DispatchedPacket` carries OS metadata as an internal attribute outside wire JSON; remote packet fields cannot spoof it.
- Tests cover exact interface/address matching, broadcast ambiguity rejection, missing Path fail-closed behavior, real UDP loopback receive and path-bound send on Linux and Windows, and dispatcher propagation.
- Workflow `.github/workflows/build.yml` now runs the Path adapter integration test on Windows so WSARecvMsg/WSASendMsg is exercised by CI.

Verification:
- Ubuntu Python suite: 669 tests passed, 1 skipped.
- Windows Path metadata suite: 10 tests passed, 0 skipped; the real UDP loopback test exercised WSARecvMsg and WSASendMsg.
- Windows socket binding suite: 14 tests, 1 platform-specific skip.
- Windows + Ubuntu RS/CH package validation passed.
- Windows + Ubuntu three-node simulator passed.
- Windows + Ubuntu Rescue2 diagnostic model passed.
- Android E4 process/SQLite isolation passed.
- Android API30 dual-AVD direct bidirectional UDP passed.
- Android APK build was skipped by change detection (no Android source changed); it is not counted as a success.

First CI attempt exposed three listener-test harness assumptions (recvfrom-only wrappers and an old import-line assertion); those were updated. Windows-specific CI then exposed and drove a fix for source-address normalization between `IPv4InterfacePath` and `IngressPath`. The final exact-SHA run above passed.

Resource/energy:
- No new listener socket, thread, timer, periodic interface poll, peer scan, multicast lock or wake lock.
- Existing UDP sockets gained ancillary packet metadata; all three existing Python receive loops carry it through the existing bounded dispatcher.
- Interface enumeration is local-only and currently occurs on Path resolution during packet ingress; this is active-traffic CPU work, not idle polling. Measure it under fragment bursts before considering a demand-driven cache. Do not claim battery savings or near-zero energy from CI.

**BC-06B status: CLOSED.** This closes only Path metadata capture/propagation, not route persistence, recovery authorization, or U28. Next: BC-06C schema migration and Peer×Path route lifecycle. Production unchanged; PR #17/#19 remain Open/Draft/Unmerged.


## BC-06C implementation note — schema fail-closed boundary (2026-12-27)

The Integration implementation now validates the complete Peer×Path schema layout before accepting a cold-start schema: identity-only Peer columns and ordered `(receiver_scope, peer_id)` primary key; route columns and ordered `(receiver_scope, peer_id, path_fingerprint)` primary key; Path-bound challenge columns and ordered `(receiver_scope, nonce)` primary key; route status and positive route-version CHECK constraints; and the two required route indexes with exact column order. A version-0 `lan_peers` table with the correct columns but an incorrect primary-key order is rebuilt while preserving identity rows. A version-1 database with a malformed route or challenge layout fails closed rather than dropping route authority. Short-lived malformed challenges may be recreated only during version-0 migration. This is a schema-integrity slice of BC-06C, not closure of route lifecycle/tombstone semantics, BC-06D recovery dispatch, BC-06E Android gating, or U28.

## 13. G0/G1 cross-module contract calibration — 2026-12-27

**Review identity:** ARCH-G0G1-20261227-01  
**Decision:** DEC-20261227-001  
**Code baseline:** Integration runtime source at 2489db78f2279d075d5f8b7f24f8a0b2198b774c; Integration HEAD 1fb163366553e043191bcc1a0158127de7f1f7c1 adds only the G0/G1 register pointer.  
**Review status:** contract calibration recorded; implementation not started by this note.

### 13.1 Android exact RouteBinding and Path Write Gate

The current LanChatPathDatagramSender accepts only LanChatDispatchContext and packet. LanChatDispatchContext.dispatch() checks Service Epoch, PathVersion, ResourceOwner, Path Lifecycle and current Listener Lease, but does not check the intended Peer×Path RouteBinding. RouteBinding.pathVersion already exposes the corresponding LanPathVersion; no second Path identity map is required.

The BC-06E final send contract is:

1. The target send carries the exact captured RouteBinding plus intended peer identity; the packet destination must equal binding.route.endpoint.
2. binding.pathVersion must equal the dispatch context PathVersion; binding.listener must be the exact Registry Listener held by the context Lease; socket, path fingerprint and listener generation must agree.
3. Immediately before socket.send(), while the existing LanDispatchGate Path Read Gate is held, verify that the exact binding object is still current, outbound-eligible, not dispatch-suppressed, and elapsedRealtime() < route.expiresAtMs.
4. Do not replace the existing Path Gate, add a second gate, perform SQLite/network work, encode packets, wait or log heavily inside it.
5. Route authorization mutations must use the same Path Write Gate: authenticated recordVerifiedPeer() publication and recordDispatchFailure() suppression. The current production call sites in TrackingService.java around lines 9435 and 8682 are outside that gate. Listener registration/removal and Path retirement are already performed under the Path Write Gate in their lifecycle paths.
6. Lock order is Path Gate → Registry monitor. Never acquire the Path Gate while holding the Registry monitor. Existing Registry synchronized methods may remain the short in-memory serialization mechanism inside the Path Gate.
7. getFreshPeerRouteBinding(s) becomes side-effect-free: expired or stale bindings are omitted, not deleted during a read. Any memory pruning is an explicit bounded mutation under the relevant Path Write Gate; no cleanup timer or worker is added.

isCurrentBinding() / isDispatchEligible() currently do not independently reject an expired route. The final guard must include the lease deadline, rather than relying on an earlier “fresh route” query. Path-A → Path-B remains the real production failure chain; Path B must be freshly captured and independently verified.

### 13.2 Python fixed-target egress: use the existing token fields and one final path-bound API

The current target schema already contains last_attempt_path_fingerprint, last_attempt_route_version, last_sent_path_fingerprint, and last_sent_route_version. The route-aware loaders (load_pending_outgoing_for_peer(), load_outgoing_fragment_targets_for_peer(), and load_pending_fixed_targets()) already return Path fingerprint, route version and local interface metadata. These are currently only candidate data: service wrappers discard the token and pass endpoint tuples to sendto() helpers. Do not add duplicate token columns.

The complete audit scope is every fixed-target send in all three services:

- initial short-message fixed-target sends through send_outbox_to_active_peers();
- initial long-message sends through send_outgoing_fragment_window();
- short and long pending recovery in _resume_pending_v2_for_peer();
- ACK-driven fragment continuation and completion probes in _advance_v2_fragment_windows();
- all legacy/helper call sites, including the shared send_outbox_to_active_peers() implementation.

The shared helper currently documents that it can send a persisted endpoint even when its route is suspect or expired. All three service wrappers call it. The fragment continuation wrappers can substitute fallback_addr when the route endpoint is missing. Both are forbidden as fixed-target authorization. A missing/stale route means no unicast; obtain a fresh independently verified route or wait for a later event.

One final dispatch contract must consume the immutable candidate token and, under SQLite write serialization, recheck exact (receiver_scope, peer_id, path_fingerprint, route_version), interface name/index/local address/prefix, endpoint, active status, verified timestamp, lease, target ACK/terminal state, retry eligibility and current fragment bitmap. The actual UDP egress must call the existing send_datagram_on_path() adapter with that exact local Path. There is no fallback to ordinary sendto() after a Path-bound failure.

Discovery broadcast is a separate bounded operation, not fixed-target unicast authorization. However, send_discovery_broadcast_with_retries() and send_discovery_fragment_window() currently send endpoint tuples with ordinary sendto(). The discovery destination model must retain the selected local IPv4InterfacePath and use the existing Path-bound send adapter for each explicit interface broadcast. No Peer Route token is required for broadcast, and a broadcast ACK must not become a unicast route.

### 13.3 ACK ingress provenance is distinct from local successful-send evidence

The current `last_sent_*` fields are a single latest-successful-egress slot per fixed target, not a per-fragment history.

Contract:

- `last_sent_endpoint`, `last_sent_path_fingerprint` and `last_sent_route_version` are written only by the local successful fixed-target send operation, after the OS accepts a datagram. They describe the most recent successful egress binding; failed sends never overwrite them.
- ACK processing writes separate ACK-ingress provenance (remote endpoint and OS-derived local ingress Path metadata) plus ACK bitmap/time. It never mutates successful-send provenance or retry-attempt provenance.
- For a known fixed target, accept an ACK only when its remote endpoint and OS-derived ingress Path fingerprint match the latest successful-egress slot for that target. The stored route version is retained as local audit provenance for the send that populated the slot; ACK acceptance does not require that route version to remain the current active route.
- **Latest-binding-only is intentional.** If a fragment was sent on Path A and a later successful send for the same target overwrites the slot with Path B, a late ACK arriving on A is rejected—even if A really carried that earlier fragment. The receiver may retransmit the still-unacknowledged fragment on the currently authorized Path. This permits bounded benign retransmission; it does not permit accepting an ACK based only on an active route or endpoint string.
- Within a single maximum-eight flight, all datagrams use the same exact Path token. The slot therefore represents that flight's Path until a later successful send overwrites it. A failed Path-B send leaves the prior successful Path-A slot intact.
- Preserve the bounded first-discovery exception: an authenticated ACK may admit an unknown recipient only while that message's initial discovery window is open and only for the first eight fragments. Store discovery admission/ingress evidence separately; it is not local unicast egress evidence and must not authorize later fixed-target sends.
- `last_attempt_endpoint` / attempt Path token remain attempt facts; ACK source must not rewrite them. Retry eligibility compares the current route endpoint against `last_attempt_endpoint`, not an ACK-overwritten generic endpoint field.

No historical egress ledger/table is added. Do not infer fragment-specific historical proof from this single slot, and do not create a second Peer/Route registry. The exact minimal ACK-ingress persistence fields are to be finalized while tracing the discovery-vs-fixed-target handler branches; they must remain distinct from the existing attempt and successful-egress facts.

### 13.4 SQLite authorization transaction: retain the approved bounded-flight contract

BC-06A §5.2 already permits the final authorization transaction to cover either one datagram or one bounded flight of at most eight fragments. The current calibrated baseline is to retain one bounded transaction per fixed-target flight (maximum eight datagrams), not to silently change the contract to one transaction per fragment.

Inside BEGIN IMMEDIATE:

1. Recheck the exact Route token, endpoint, Path metadata, active/verified/unexpired lease, target state, retry/backoff and latest ACK bitmap.
2. Consume at most one retry attempt for the flight (ACK-driven continuation still does not consume a new retry attempt).
3. Send no more than the already-built missing fragments in the current eight-fragment window, each through send_datagram_on_path() on the same captured Path.
4. Record successful-send provenance only for datagrams whose OS send succeeds. If a send fails, retain the consumed attempt and all earlier successful-send facts; do not claim success for the failed datagram and do not fall back to sendto().
5. Commit before releasing the authorization boundary. A storage/commit failure after a datagram escaped is fail-closed for ACK evidence; durable message/fragment identity preserves at-least-once replay behavior.

Packet encoding, interface enumeration, sleeps, retry delays and unbounded work remain outside the transaction. ACK and route writers may wait behind the bounded flight, so BC-06D tests must record maximum and percentile write-lock hold time, ACK persistence wait, route-update wait, partial-flight failure and datagram counts on Windows and Linux. If measured lock/ACK latency is unacceptable, changing to per-datagram transactions requires a separate explicit contract revision; it is not assumed here.

### 13.5 BC-06C schema and route-lifecycle completion gaps

The four current test_peer_path_schema_contract.py tests cover wrong identity/route/challenge primary-key order and missing route-version CHECK. The current validator checks table column sets, ordered primary keys, route status/version CHECK text and required index column order, but does not yet assert every column's NOT NULL property or reject unexpected UNIQUE/partial indexes. The target Path-token columns are not part of _validate_peer_route_schema_layout() validation.

Before BC-06C closes, add focused tests for:
- all identity/route/challenge/target Path-token NOT NULL and default contracts;
- required indexes' exact columns, uniqueness and partial-index flags;
- schema-version/table-layout mismatch and future schema version;
- migration failure after partial DDL/data copy: old business rows, old schema version and in-process ready cache remain consistent after rollback/retry;
- preservation of Outbox, target ACK/attempt/backoff/fragment bitmap, Inbox/deduplication and unrelated service data;
- route version monotonicity for first observation, changed binding, challenge success and A→B→A; ordinary same-binding observation must not extend a lease;
- no legacy endpoint migration into an active route.

Do not add a migration framework. Keep the current single atomic schema gate and fail closed on malformed versioned state. Do not add route-retirement polling or infer local Path disappearance without a reliable event source; expired leases are immediately ineligible at final send even if their historical row remains.

### 13.6 Test and resource acceptance

BC-06D/E/F must exercise real service entry points, not only helpers. Required coverage includes all three services' short/long initial sends, recovery and continuation; route mutation racing final send; lease expiry after snapshot; endpoint/path/version mismatch; Path A failure followed only by a fresh Path B; ACK arriving during a bounded flight; discovery ACK admission versus fixed-target ACK validation; Windows WSA and Linux IP_PKTINFO source-path behavior; SQLite failure and partial-flight behavior.

No new polling, interface scan, worker, timer, socket, lock or multicast/wake lock is authorized by this calibration. Existing per-datagram interface enumeration is active-burst CPU cost. The former one-second recovery Event wait was replaced by BC-07B deadline-driven scheduling; with no due Outbox/recovery deadline the Worker blocks without periodic wakeups (see §18). No CPU/battery measurement is claimed.

### 13.7 Current verification boundary

The code baseline 2489db78f2279d075d5f8b7f24f8a0b2198b774c remains associated with Run #4749 / 52035518822: Python 673 tests with 23 failures, 15 errors and 1 skipped; the failure set matched Run #4748. Other applicable jobs completed successfully. This calibration ran no tests or CI and does not alter that evidence. BC-06C remains OPEN; BC-06D/E/F remain not implemented/closed.


## 14. Run #4749 Python failure baseline — test-fixture and contract triage

**Run:** #4749 / 52035518822  
**Code SHA:** 2489db78f2279d075d5f8b7f24f8a0b2198b774c  
**Python job:** 160891892121  
**Terminal result:** 12 jobs total; 10 SUCCESS, Python job FAILURE, Android APK build SKIPPED by change detection. Python: 673 tests, 23 failures, 15 errors, 1 skipped.

The full Python job log was re-read for this triage. The failure groups are not all equivalent and must not be bulk-labelled “test-only”:

1. **Old-schema test queries (3 errors):** historical tests still query endpoint/lease columns on lan_peers. The current contract intentionally moved them to lan_peer_routes. Update those assertions to the new tables; do not restore duplicated route columns.
2. **Source-anchor tests (3 errors):** one source-contract test still searches for sock.sendto() inside handlers after the implementation moved ingress replies to send_datagram_on_path(). Update the test to assert Path-bound send and the persist-before-ACK ordering, not the old spelling.
3. **Dynamic handler test harness (3 errors):** AST-executed handlers run in a synthetic namespace that omits the imported send_datagram_on_path symbol. All three production modules import the adapter at module scope. Inject a deterministic fake adapter into the test namespace and assert the supplied ingress Path is forwarded.
4. **Legacy route fixtures and obsolete expectations (multiple failures):** a number of tests call record_peer(..., status="active") without ingress_path. The current function intentionally records identity/suspect observation only; status text cannot activate a route. Tests that need an active route must create a concrete local Path, persist the matching challenge and call complete_peer_challenge() with the same ingress Path. The tests expecting suspect endpoints to be returned/sent, or expecting fragment retry without an active Peer×Path lease, contradict the approved fail-closed contract and must be rewritten to assert no unicast.
5. **Subprocess helper-name drift (4 failure sites):** process-restart scripts import _record_peer but call record_peer. Correct the test subprocess imports; do not add a production compatibility alias solely for stale test scripts.
6. **Loopback Path fail-closed (multiple ACK timeouts):** real listener logs show fragment packets are durably stored, but no ACK is emitted when ingress metadata resolves to no local Path. The tests use 127.0.0.1; production enumerate_ipv4_paths() intentionally excludes loopback, so this is the expected fail-closed result. Add a test-only injected loopback IPv4InterfacePath/IngressPath at the adapter seam; do not allow loopback in production enumeration.
7. **Startup beacon fixture:** send_startup_peer_beacon() now requires explicit interface_paths and persists a nonce challenge per Path. Tests that omit Path metadata or expect the old mock call must supply a deterministic test Path and assert challenge/Path binding.
8. **Retry endpoint provenance:** mark_outgoing_attempt() writes last_attempt_endpoint, while ACK processing currently also writes last_endpoint. The due-query currently uses last_endpoint for endpoint-change/backoff selection. BC-06D must move that predicate to last_attempt_endpoint and keep ACK ingress in its own fields; this is a real state-fact separation defect, not merely a test rename.

**Important boundary:** the listener ACK timeouts do not prove a production LAN ACK regression; the observed packets were stored and the missing Path was deliberately rejected. Conversely, this baseline does not prove the new final-send authorization is complete: fixed-target egress still has endpoint-only paths identified in §13.2. After fixture repairs, rerun the exact-SHA Python suite and inspect any residual failure from fresh logs before deciding whether it is runtime or test behavior.

### 14.1 BC-06C recovery batch proposal

One consolidated Integration-only batch should:
- repair the stale schema queries and active-route test fixture helper;
- invert tests that currently expect suspect/expired endpoint sends;
- inject send_datagram_on_path and test-only loopback Path in synthetic/real UDP harnesses;
- fix subprocess helper imports and source-contract anchors;
- extend schema validation/tests for NOT NULL/defaults, index uniqueness/partial flags, target Path-token columns, migration rollback/cache and business-row preservation;
- add explicit route-version lifecycle tests and keep the current challenge-only activation rule.

Do not modify Production runtime, wire protocol, worker lifecycle, discovery policy or device deployment in this batch. Run the Python suite first, then the full applicable Actions matrix on the exact tested SHA. All jobs must reach terminal state; any remaining failures require a fresh classification and repair.


## 15. BC-06C Integration implementation closeout (2026-12-27)

**Status: COMPLETE on Integration only. This is not a Production promotion.**

- Integration code SHA: 605b678505c031409d24fd06636c66c278ad7f26.
- Consolidated implementation/test commits: 270d8f30, 7e7d7659, 01070388, 605b6785. The preceding Integration baseline already contained the retry due-query correction 141dde10, which this batch regression-tested.
- Exact-SHA Actions Run #4756 / ID 52054207601: completed successfully; all 12 jobs terminal, 11 SUCCESS and APK build SKIPPED by Android change detection.
- Python: 680 tests, 1 skipped, all passed. Windows socket binding, Ubuntu/Windows three-node simulators, Ubuntu/Windows Rescue2 reference model, Ubuntu/Windows RS/CH minimal packages, Android E4 process/SQLite isolation, and Android E4 dual-AVD direct bidirectional UDP topology smoke all passed.
- Dual-AVD diagnostics artifact ID: 17953897063. APK build was skipped because this batch made no Android source changes; the E4 jobs independently built and exercised their test APKs.

### Implemented and verified

1. _route_path_fields() now accepts both receive-side IngressPath.local_address and interface-snapshot IPv4InterfacePath.address. This fixes challenge persistence for startup HELLOs built from the interface enumerator; the startup beacon now imports the standard-library UUID generator it uses.
2. load_active_pending_targets() now joins the outbox state and rejects exhausted targets and terminal/waiting_peers messages before returning an active fixed target. This prevents repeated selection of targets that exhausted their retry budget or are not dispatchable.
3. The existing due-query correction to use last_attempt_endpoint rather than ACK-overwritten last_endpoint is covered by endpoint-change retry regression tests. ACK ingress is not treated as successful local egress evidence.
4. Schema and lifecycle tests cover strict challenge/index layout, future schema-version fail-closed behavior, atomic migration rollback, business-row preservation, ready-cache rollback, route-version monotonicity across A→B→A, and no lease extension from an unauthenticated same-binding observation.
5. Listener/UDP tests carry explicit test-only loopback ingress Path metadata and forward sendmsg through socket doubles. Production interface enumeration still excludes loopback; no production relaxation was made.

### Resource and energy review

- No new production threads, timers, polling loops, scans, sockets, multicast locks, or background cleanup workers were added.
- Path-field acceptance is pure validation. The outbox query adds a join and eligibility predicates only on the existing dispatch path; it adds no idle wakeups or network traffic. Query-cost impact was not benchmarked, so no measured near-zero-energy claim is made.
- Loopback Path injection is test-only and has no runtime energy effect. Wire protocol and persisted schema version were not changed by this batch.

### Boundaries and next dependency

- Production runtime remains at code baseline efc1d93ea0cb409276efcf5757c15ccf315dd304; no BC-06C code was promoted, no deployment or physical-device operation occurred, and PR #17/#19 remain Draft/Open/Unmerged.
- CI AVD evidence does not replace OEM field evidence. ZTE/Note8/Redmi field verification and Armbian final smoke remain separate and were not performed in this batch.
- BC-06C is closed on Integration. The next dependent slice is BC-06D: immutable RecoverySnapshot, CAS/revalidation, and final path-bound dispatch. It requires its own implementation authorization; do not infer authorization from this closeout.


## 16. BC-06D first implementation-readiness audit (2026-12-27)

**Design audit / preparation only. No runtime implementation or schema change has been made.**

Audited Integration runtime SHA: 605b678505c031409d24fd06636c66c278ad7f26. Integration docs head: e51b108a7b442f9d33dcdd732f36ec23a3910dec.

### Confirmed gaps

1. No immutable RecoverySnapshot exists. Route-aware loaders return mutable dictionaries from separate reads. load_pending_outgoing_for_peer() also mutates/finalizes expired discovery windows while acting as a loader.
2. All three service wrappers discard the route token and pass endpoint tuples to send_outgoing_packet()/send_outgoing_fragment_window(). _advance_v2_fragment_windows() may substitute fallback_addr.
3. mark_outgoing_attempt() commits separately and validates attempt/backoff plus Outbox state, but not exact Peer×Path token, endpoint, Path metadata or lease. There is no final Route/target CAS.
4. send_outgoing_packet() still calls sock.sendto(); record_successful_send_endpoint() writes only last_sent_endpoint after that call. Existing send_datagram_on_path() is available and validates interface index/name and Path fingerprint for Linux sendmsg / Windows WSASendMsg, but fixed-target sends do not use it. Four Path-token columns are schema-only; runtime has no readers/writers for them.
5. send_outgoing_fragment_window() sends each fragment through a separate send_outgoing_packet() call. There is no single BEGIN IMMEDIATE transaction for one maximum-eight flight, no one-attempt-per-flight atomicity, and no latest ACK bitmap re-read under final authorization.
6. ACK prevalidation and persistence are separate. Service handlers accept active_route OR endpoint-only sent_endpoint_route before a separate ACK mutation. The sent-evidence check has no ingress_path argument; active route alone can currently satisfy the check without proving this message/fragment was sent on that Path.
7. send_discovery_fragment_window() and send_broadcast_packet_with_retries() still use ordinary sendto() over endpoint tuples. Discovery is not fixed-target Route authorization, but explicit interface broadcasts still need Path-bound egress.

### Corrected provenance description

The earlier §13.3 statement that record_outgoing_fragment_ack() writes last_sent_endpoint is stale. Current code writes last_ack_at/last_endpoint; first-discovery admission also writes last_endpoint, not last_sent_endpoint. record_successful_send_endpoint() writes endpoint-only last_sent_endpoint after sendto(). The four last_attempt/last_sent Path token columns are declared/migrated/validated by schema code but are not consumed by runtime.

### Recommended RecoverySnapshot / final dispatcher

Use one frozen, bounded snapshot per (sender_scope, message_id, peer_id), containing immutable message identity/body/timestamp; exact Route token (scope, peer, fingerprint, version, endpoint, interface name/index, local address, prefix and lease expiry); an IPv4InterfacePath reconstructed from those exact fields; Outbox/target status; attempt/backoff facts; fragment count/ACK bitmap; and a diagnostic snapshot timestamp. The timestamp itself never grants send authorization.

Candidate loading must read Outbox + target + exact Route in one side-effect-free read transaction. Discovery-window settlement remains a separate lifecycle mutation.

The final dispatcher receives that immutable snapshot plus already encoded short bytes or prebuilt fragments. It acquires the existing socket send lock before BEGIN IMMEDIATE, then re-reads and validates exact Route token/all Path fields/endpoint, active+verified+unexpired lease, Outbox and target eligibility, latest attempt/backoff, and latest fragment bitmap. Changed ACK bitmap is re-evaluated from durable state; an ACKed/terminal target is not sent. A competing retry dispatcher must lose the atomic attempt admission. Consume at most one retry attempt per maximum-eight flight; ACK-driven continuation consumes none but still requires exact Route authorization. Send at most the current missing portion of one eight-fragment window using send_datagram_on_path() on the exact snapshot Path. Persist successful-send evidence only after OS send success. On Path-bound failure, stop the flight, retain attempt and earlier successes, do not record failed send, and never fall back to sendto(). Commit before releasing authorization.

Encoding, interface enumeration, sleeps and retry delay remain outside the transaction. No new locks/workers are required. Measure maximum/p95 SQLite writer hold, ACK wait and Route-update wait on Windows/Linux.

### Blocking design clarification: multi-Path historical ACK evidence

The four existing last_sent_* fields are single-slot. They cannot represent multiple outstanding fragments successfully sent over different local Paths/endpoints. complete_peer_challenge() increments route_version on each successful verification, including same-Path renewal, so retention/aggregation must be explicit.

The prior contract requires late ACKs to remain valid after the original Route is no longer active. A single last_sent_endpoint plus current-route check cannot prove this for multiple outstanding Paths; accepting any active route is too permissive.

**Decision — APPROVED: latest-successful-egress single-slot binding.** Do not add a historical egress-evidence ledger or table. For each fixed target, the existing `last_sent_endpoint`, `last_sent_path_fingerprint` and `last_sent_route_version` fields describe only the most recent successful local egress. A known-target ACK is accepted only when its remote endpoint and OS-derived ingress Path fingerprint match that slot. The route version is retained as audit provenance; the route need not still be current/active when the ACK arrives.

If a later successful send on Path B overwrites a previous Path-A binding, a late ACK arriving on A is rejected, even if A carried an earlier fragment. The unacknowledged fragment may be retransmitted over the currently authorized Path. This is an explicit reliability/cost trade-off: at-least-once delivery remains, with possible bounded benign retransmission; no false historical proof is inferred from a single slot. A failed datagram does not overwrite the slot. If earlier datagrams in the same Path-B flight succeeded, those successful B datagrams already made B the latest slot; a later failed datagram leaves that B slot unchanged. Discovery admission remains a separate bounded exception and never populates unicast egress evidence.

This decision keeps schema and cleanup complexity lower. It does not authorize endpoint-only ACK acceptance, active-route-only acceptance, or ordinary `sendto()` fallback. ACK ingress provenance remains separate from attempt and successful-egress provenance.

### Required tests and resource boundary

Test snapshot immutability/coherent read; every route/path/version/endpoint/lease mismatch; ACK/terminal/backoff races; same-snapshot concurrent dispatch; Path A failure then fresh verified Path B only; short/long initial/recovery/continuation/completion across all three services; one max-eight transaction/one retry charge; partial send failure; ACK arriving during flight; discovery admission separation; Path-bound explicit broadcast; Linux/Windows socket path; SQLite lock/ACK/Route wait distributions and commit failure after send.

No new polling, timer, worker, listener, socket, multicast/wake lock or scan. Work remains demand-driven; measure bounded transaction latency. No battery/near-zero-energy claim. At the time of this first readiness audit, BC-06D implementation had not started; the subsequent Integration implementation and verification are recorded in §16.6.


### 16.5 Approved ACK evidence policy and BC-06D frozen contract — 2026-12-27

The user approved the latest-successful-egress single-slot policy. This resolves the previous §16 blocking clarification and supersedes the ledger recommendation in the earlier draft of this section.

1. **No egress history table.** Reuse the existing per-target latest-successful-egress fields; do not add a per-fragment/per-Path evidence ledger or background retention/cleanup mechanism.
2. **ACK acceptance:** for known fixed targets, require authenticated ACK + exact remote endpoint + OS-derived ingress Path fingerprint to match the latest successful-egress slot. The slot's route version is audit provenance and need not equal the current route version. Missing/ambiguous ingress Path or missing/mismatched egress evidence fails closed.
3. **Late ACK trade-off:** once a later successful send overwrites the slot, an ACK arriving on the older Path is rejected. The remaining unacknowledged fragment can be retransmitted through a fresh current route. This is accepted bounded benign retransmission, not a reason to add a history table.
4. **Provenance separation:** ACK ingress writes only dedicated ACK-ingress facts and ACK state; attempt writes only attempt facts; successful send writes only successful-egress facts after OS send success. ACK must never rewrite `last_attempt_endpoint` or `last_sent_*`.
5. **Snapshot/CAS/send:** one frozen target snapshot from a side-effect-free coherent read; snapshot is candidate only. Final `BEGIN IMMEDIATE` rechecks exact route key/version, endpoint, all Path metadata, verified active lease, Outbox/target state, retry/backoff and latest ACK bitmap. Acquire the existing socket send lock before the DB writer transaction. Every fixed-target datagram uses `send_datagram_on_path()`; no endpoint-only or `sendto()` fallback.
6. **Fragment flight:** at most one prebuilt eight-datagram window per authorization transaction; one retry charge per retry flight; ACK-driven continuation consumes no retry charge but repeats exact Route authorization. Stop on first Path-bound send failure; preserve the attempt and prior successful-send evidence; do not mark the failed datagram successful.
7. **Discovery:** explicit-interface broadcasts use the selected local Path-bound send adapter but do not require a Peer Route token. First-discovery ACK admission remains restricted to the open initial window and first eight fragments; it never becomes fixed-target egress evidence.
8. **No new idle work:** no new worker, timer, polling, interface scan, socket, listener, multicast lock or background cleanup. Record active-traffic interface enumeration cost and benchmark SQLite writer hold/ACK wait/Route-update wait on Windows and Linux. Do not claim near-zero energy without measurement.

At the time this design freeze was recorded, runtime implementation had not started. The user subsequently authorized Integration-only implementation; implementation and verification evidence are recorded in §16.6. Production runtime remains untouched.

### 16.6 BC-06D Integration runtime implementation and verification — 2026-12-27

**Status: COMPLETE on Integration; not promoted to Production.** Runtime implementation was authorized separately after the §16.5 design freeze. Tested code head: `ee304613713c42d6e55be67a2cb1104f21b3dde9`; Actions Run #4765 / ID `52060577896`.

#### Implemented contract

1. `RecoverySnapshot` is a frozen value built from one coherent, side-effect-free read transaction. It captures immutable message identity/body/creation time, Outbox and target state, retry attempt provenance (endpoint + Path fingerprint/version), latest ACK bitmap, and the exact active verified Route token with endpoint, interface name/index, local address/prefix and Lease expiry.
2. The final dispatcher acquires the existing socket send lock **before** `BEGIN IMMEDIATE`, then re-reads and validates sender identity, Outbox state, target state, exact Route key/version, endpoint, all Path metadata, verified/unexpired Lease, retry/backoff and the latest durable ACK bitmap. Snapshot values are candidates, never send authorization.
3. Every fixed-target datagram in `server2.py`, `rescue2.py` and `chat.py` consumes the Route token and goes through `send_datagram_on_path()`. No fixed-target endpoint-only or ordinary `sendto()` fallback remains. A stale snapshot is rejected without charging an attempt.
4. A fragment flight is prebuilt outside the writer transaction and sends at most eight datagrams under one final authorization transaction. A retry flight charges one attempt; ACK-driven continuation does not. The first Path-bound send failure stops that flight. The failed datagram is never recorded as successful; successful datagrams earlier in a partially failed flight remain the latest egress evidence.
5. Retry cooldown is bound to endpoint **and** last-attempt Path fingerprint. A newly verified Path may retry immediately even if the remote endpoint string is unchanged; an unknown legacy attempt Path remains conservatively cooldown-bound.
6. Fragment ACK validation/persistence and final ACK validation/persistence are atomic with OS-derived ingress Path metadata. Known-target ACKs must match the latest successful-egress endpoint + Path slot. A late ACK on an overwritten Path is rejected; this intentionally permits benign retransmission. ACK ingress, retry attempt and successful egress are separate persisted facts.
7. Explicit-interface discovery broadcast destinations carry their local Path and use `send_datagram_on_path()`. Discovery admission remains a separate bounded exception and does not create unicast Route evidence.

#### Schema, protocol and resource boundary

- Added ACK-ingress provenance fields to the existing `lan_outbox_targets` table through additive migration. No egress history table/ledger and no second Peer/Route registry.
- No wire protocol change, new dependency, socket, listener, worker, timer, polling loop, multicast/wake lock or background cleanup.
- Interface enumeration remains demand-driven by existing discovery events; it is not added to idle sensing.
- Battery/idle-energy was not measured. These results do **not** establish a quantified near-zero-energy claim.

#### Verification evidence

Run #4765 completed with overall conclusion **success** on the exact tested head above:
- Python: **686 passed, 1 skipped**.
- Windows socket binding; Windows and Ubuntu three-node simulator; Windows and Ubuntu Rescue2 diagnostic reference model; Windows and Ubuntu RS/CH minimal packages: passed.
- BC-06D SQLite concurrency test on both Ubuntu and Windows: passed.
- Android E4 process/SQLite isolation and dual-AVD direct bidirectional UDP topology smoke: passed.
- APK build: skipped by change detection (no Android source change).

The targeted lock test intentionally blocks the first send in one bounded flight for approximately 150 ms and records the dispatcher hold proxy plus ACK/Route writer wait. Results (milliseconds):

| Platform | Writer-hold proxy | ACK wait | Route-update wait |
|---|---:|---:|---:|
| Ubuntu/Linux | 163.49 | 344.65 | 254.67 |
| Windows | 176.30 | 252.81 | 292.56 |

The writer-hold value is measured from first datagram egress to dispatcher completion; ACK/Route values include lock wait and function overhead. These are synthetic contention measurements, not production network latency or idle-energy measurements.

Loopback ingress in service-process regression tests uses a test-only injected Path enumerator. Production interface enumeration continues to exclude loopback.

#### Explicit non-actions and next dependency

No Production runtime modification, PR merge/closure, deployment, APK installation, physical-device action or Armbian smoke was performed. OEM field evidence remains outstanding. BC-06E (Android final RouteBinding Gate) is the next dependent slice and requires its own audit/authorization; BC-06F remains the cross-platform race/closeout gate.

## 16.7 BC-06E Android final RouteBinding Gate — source audit — 2026-12-27

**Audit status: COMPLETE; implementation not started.** Audited Integration HEAD `3f9ca7dc75e7fdcb297ae166c846c77eaf22207b`. This is an Integration-only source audit; it does not authorize runtime edits or Production promotion.

### Audited source baseline

| File | Blob SHA |
|---|---|
| `LanChatPathDatagramSender.java` | `8ad34ea00bd2816c2b483f417d0aed2d3b88c125` |
| `LanChatDispatchContext.java` | `4ab22200e67a15a889d9e231933b9afc363998a3` |
| `LanChatPathRegistry.java` | `14cb3749d21bf999f08dec7938958d655d4ee77c` |
| `LanChatListenerRuntime.java` | `0e622ca4365b0b96f082c2dde5ffa5a206b61c6d` |
| `LanChatAckIngressReceipt.java` | `7113dbec02959888fddc0f117fc1fe1ea1dc5d08` |
| `LanChatTargetDispatchGate.java` | `55cf934a70c45a3c5f96f9299d47f5e77ae301ab` |
| `TrackingService.java` | `c4a0044f0e49c2fdb0b45575f871f92dc7747a5f` |

### Confirmed implementation gaps

1. **The final sender has no target binding input.** `LanChatPathDatagramSender.send()` accepts only `LanChatDispatchContext` and `DatagramPacket`. It checks the context through `context.dispatch()` and then calls `socket.send()`. This proves Service Epoch / PathVersion / Owner / Listener Lease currentness, but not the intended Peer×Path RouteBinding.
2. **The target check is outside the Path Gate.** `dispatchLanChatTargetPacket()` serializes target ACK state with `LanChatTargetDispatchGate`, then calls `sendLanUdpPacket()`. `isCurrentLanChatTargetBinding()` is called before this final Path Gate section. A Route may be replaced or suppressed after that check while the Listener Path remains current.
3. **The current helper does not compare the intended target.** For a non-null binding, `isCurrentLanChatTargetBinding(binding, ..., peerId, endpoint)` returns only `binding.isCurrentAndUsable() && registry.isCurrentBinding(binding)`; it does not compare `binding.route.peerId` to `peerId`, does not compare `binding.route.endpoint` to the packet destination, and does not check outbound suppression.
4. **Expiry is not part of current-binding validation.** `RouteBinding.isCurrentAndUsable()`, `isCurrentBinding()` and `isDispatchEligible()` do not independently reject an elapsed `expiresAtMs`. A binding captured while fresh can reach a later send boundary after its lease deadline.
5. **Two authorization-relevant mutations bypass Path Write Gate.** Authenticated `recordVerifiedPeer()` publication (TrackingService around the current line 9435) and `recordDispatchFailure()` outbound suppression (around line 8682) call the synchronized Registry directly. The Registry monitor serializes its own method bodies but is released before socket I/O; it does not serialize these changes with the Path Gate read-side send.
6. **Ordinary Registry reads mutate.** `getFreshPeerRouteBindings()`, `getFreshPeerRouteBinding()` and `findCurrentPeerRouteBinding()` prune expired or stale route entries while serving reads. These removals do not acquire the Path Write Gate.
7. **A cached endpoint-only dispatch candidate remains.** `resolveLanChatTargetRoutes()` can place a durable cached endpoint in `dispatchEndpoints` without a captured `RouteBinding`. The later null-binding helper re-resolves Registry state instead of carrying the exact binding captured for the target. Fixed-target payload egress must fail closed when no exact binding is captured; the persisted endpoint may remain a directed-challenge hint only.

### Existing boundaries to preserve

- `LanChatTargetDispatchGate` already serializes a target's durable ACK state with its datagram decision. Preserve it; do not merge it with Path/Listener ownership.
- `LanChatDispatchContext` and `LanDispatchGate` correctly protect Service Epoch, PathVersion, ResourceOwner, Listener Lease and the actual socket send.
- `LanChatAckIngressReceipt` is correctly message/peer/endpoint/socket/generation/lease scoped. A captured receipt may finish only its durable ACK mutation after retirement; it never restores send or fragment-continuation authority.
- Real Path-A failure already traverses `handleLanChatPrimaryDispatchFailure()` and `tryLanChatFallbackDispatch()`; Path B is selected from a fresh verified binding. Keep this production route rather than adding a test-only fallback path.

### Frozen BC-06E implementation contract

1. Pass the exact captured `RouteBinding`, intended peer ID and exact packet destination through `dispatchLanChatTargetPacket()` into the production sender. A missing binding is not authorized fixed-target unicast.
2. Inside the existing `LanChatDispatchContext.dispatch()` Path Read Gate, immediately before `socket.send()`, validate:
   - binding object is still the current Registry Peer×Path route;
   - `binding.route.peerId` equals the intended peer;
   - `binding.route.endpoint` equals the packet destination (address and port);
   - binding path fingerprint, Listener object, socket, listener generation, PathVersion and ResourceOwner match the dispatch context and its exact Runtime Lease;
   - route is outbound-eligible (not dispatch-suppressed), usable and `elapsedRealtime() < route.expiresAtMs`.
3. Publish authenticated `recordVerifiedPeer()` and apply `recordDispatchFailure()` suppression under `LanDispatchGate.withPathWrite(s)` for that binding's `pathVersion.pathIdentity`. The Registry monitor remains the short in-memory map lock inside the Path Gate.
4. Keep lock order **target ACK gate → Path Read Gate → Registry monitor** for target dispatch. Route mutation is **Path Write Gate → Registry monitor** and must never acquire the target ACK gate. Never acquire a Path Gate while holding the Registry monitor.
5. Make ordinary route lookup side-effect-free. Expired/stale bindings are filtered from returned candidates but are not deleted during a read. Any pruning must be an explicit bounded mutation under the relevant Path Write Gate; do not add a cleanup timer, worker or polling.
6. Remove the null-binding cached-endpoint unicast path. A durable endpoint without a current in-memory RouteBinding can seed discovery/challenge only.
7. Keep SQLite, encoding, logging-heavy diagnostics, waits and network work outside the Path Gate. Do not add a second gate, route registry, socket or worker.

**Attempt-accounting note:** current Android `markAttempt()` is persisted before final Path-Gate admission. If a Route update wins after that reservation but before the final gate, the datagram must be rejected while the durable attempt may remain charged. Do not move SQLite into the Path Gate to hide this race. The implementation should expose this bounded conservative reservation in tests; any compensation/rollback would be a separate design change.

### Required BC-06E regression matrix

- Captured Route A replaced by Route B on the **same still-current Listener/PathVersion** before final send → zero datagrams from A.
- Route update races a blocked socket send: if dispatch acquired Path Read Gate first, update waits until that one send completes; if update acquired Path Write Gate first, stale binding sends zero datagrams.
- Wrong peer ID, wrong packet address, wrong packet port, wrong Listener object, wrong socket, wrong generation, wrong PathVersion or wrong Owner → zero datagrams.
- Route lease expires after snapshot but before final send → zero datagrams.
- `dispatchSuppressed` set before final send → zero datagrams; a stale failure callback cannot suppress a replacement Route.
- Registry candidate lookups do not mutate route membership; explicit prune/revoke is serialized by Path Write Gate.
- No-binding persisted endpoint cannot send a fixed-target payload.
- Existing real Path-A socket failure → freshly captured verified Path-B sends the same payload through the production failure chain.
- Short message, each fragment, ACK-driven continuation and completion probe all use the same exact-binding sender contract.
- ACK capture/persistence after Listener retirement retains its existing narrow semantics and cannot authorize a send.
- Preserve the existing target ACK gate race tests and verify the lock order has no deadlock.

### Resource and implementation boundary

No new runtime primitive is required: reuse the existing Path Read/Write Gate, Registry monitor, target ACK gate, sender and RouteBinding. No SQLite/network/encoding work is added inside the Path Gate; no polling, timer, scan, socket, listener, worker, multicast lock or wake lock is added. Existing read-side pruning must be replaced by explicit gate-protected mutation without adding background cleanup. No idle-energy measurement is available; no near-zero-energy claim is made.

**Exit:** audit and implementation contract are ready. Runtime implementation remains NOT STARTED and requires separate explicit authorization. BC-06F remains open; U28 remains open until BC-06F plus audit/field cross-map closeout.


## 16.8 BC-06E Integration runtime implementation and verification — 2026-12-27

**Status: COMPLETE on Integration only.** BC-06E closes the Android final Peer×Path RouteBinding Gate implementation slice; it does not close BC-06F or U28.

### Implementation and final code baseline

- Source audit baseline: `3f9ca7dc75e7fdcb297ae166c846c77eaf22207b` (§16.7). Runtime implementation was then committed on Integration, principally by `dcd94265d522ead4e0608642b01ade1c4a1895e5`; follow-up contract/test corrections include `2de0f7b0b70d03aafc8637bef134538b655f281a`, `3d6a87ac083f15d87c5ba76fbf5263374bdb6372`, and `68a09333b5676765f63942c6a99b7220cf73e5ce`.
- Final test-only race coverage commit: `b3657f7985cd400f86cf42558e3f63f43cc8514f`. It changes only `app/src/test/java/com/example/devicefinder/LanChatTargetDatagramDispatcherTest.java`.
- Tested Integration HEAD: **`b3657f7985cd400f86cf42558e3f63f43cc8514f`**.
- Key final source blobs: `TrackingService.java` `90f8873471c2f6b346833111a5b85e66d85ffa10`; `LanChatPathDatagramSender.java` `74670b7cd81396638dfd40b4f593ea1422587803`; `LanChatPathRegistry.java` `fd84c28001df1b27d29d96b39a0eb85ee9cd8967`.

### Implemented authorization contract

1. Fixed-target sends carry the exact captured `RouteBinding`, intended peer ID and packet destination through `dispatchLanChatTargetPacket()` into `LanChatPathDatagramSender.sendTarget()`.
2. Immediately before `socket.send()`, inside the existing `LanChatDispatchContext.dispatch()` Path Read Gate, `isCurrentDispatchBinding()` checks current Registry object identity, intended peer, exact address/port, Path fingerprint, Listener object, socket, generation, PathVersion, ResourceOwner, active owner, Listener usability, outbound suppression and elapsed Lease expiry.
3. Authenticated `recordVerifiedPeer()` publication and `recordDispatchFailure()` suppression are serialized under the matching Path Write Gate. Candidate Registry reads no longer prune or mutate route membership.
4. A persisted endpoint without a current captured RouteBinding is challenge-only; the fixed-target dispatch boundary rejects a null binding. Existing target ACK serialization and narrow ACK-ingress receipt semantics remain intact.
5. Lock order is target ACK gate → Path Read Gate → ListenerRuntime/Registry synchronization; route publication is Path Write Gate → current-Lease validation → Registry mutation, and suppression is Path Write Gate → Registry mutation. No code acquires a Path Gate while holding the Registry monitor. SQLite, packet encoding, waits and network work remain outside the Path Gate.
6. The conservative reservation boundary remains intentional: `markAttempt()` may be charged before final Path-Gate admission. If a Route update wins after reservation, the stale datagram is rejected but the attempt can remain charged. No SQLite rollback or database work was moved into the Path Gate.

### Regression and integration evidence

- `LanChatTargetDatagramDispatcherTest`: 10/10 pass, including same-Listener Route A→B replacement, wrong peer/endpoint, expired/suppressed binding, Listener/socket/PathVersion/Owner/generation/fingerprint mismatch, dispatch-wins barrier and update-wins barrier. The update-wins test proves that after Route B is published under Path Write Gate, stale Route A emits zero datagrams.
- `LanChatPathRegistryTest`: 31/31 pass, including side-effect-free expired lookups and exact route/suppression identity behavior.
- `TrackingServiceLanFallbackIntegrationTest`: 16/16 pass. Real `TrackingService.sendLocalUdpMessage()` exercises Path-A failure → fresh verified Path-B through the production fallback chain; long-fragment initial window, ACK-driven continuation, completion probe, final ACK and Inbox commit are covered.
- `TrackingServiceAuthenticatedAckUdpIntegrationTest`: 8/8 pass, preserving ACK ingress receipt behavior and preventing retired Listener receipts from authorizing continuation.
- Discovery-window fragment ACK regression proves the durable ACK bitmap may be committed without a reusable RouteBinding, but cannot submit fixed-target continuation.
- Exact-head Build APK Run **#52079858428** / ID `52079858428`: **14/14 jobs success**. Android report artifact `17964381986`: 104 suites, **718 tests, 0 failures, 0 errors, 0 skipped**. Debug and slim Release builds succeeded. Python: 686 tests, 1 existing skip. Windows socket binding; Windows/Ubuntu three-node simulators, Rescue2 reference models and RS/CH minimal packages; Windows/Ubuntu BC-06D contention tests; Android E4 process/SQLite isolation; and dual-AVD direct UDP topology smoke all passed.
- Independent E4 Gate 1 Run **#52066769081** / Job `160992079869` passed on parent SHA `2fb65ff9ca12694bc24237a64ea8b87485c1a8fd`. The only difference between that SHA and final tested SHA `b3657f7` is the test-only file above; the Gate 1 workflow excludes `app/src/test/**`, so the production Android source tree is identical. Gate 1 logs confirm natural discovery started with zero recipients and admitted one recipient only after authenticated `chat.ack`; two 2700-character messages reached bitmap `111111111` and ACKed state; fragment-restart recovery completed; Inbox rows committed with zero partial fragments; Wi-Fi loss/recovery and callback-burst phases passed. This is runtime-source-equivalent Gate 1 evidence, not a claim that the workflow ran on the exact full commit SHA.

### Resource, energy and promotion boundary

- No new production thread, timer, polling loop, interface scan, socket, Listener, multicast lock, wake lock or background cleanup was added. Final authorization is synchronous and demand-driven; Registry lookups are now read-only. No idle/battery energy measurement exists, so no near-zero-energy claim is made.
- Production runtime remains unchanged. Production file blobs remain distinct from Integration: `TrackingService.java` `b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03`; `LanChatPathDatagramSender.java` `8ad34ea00bd2816c2b483f417d0aed2d3b88c125`; `LanChatPathRegistry.java` `8b39a146f8e716daf65d0489be332a3a5fa27b99`.
- PR #17 and #19 remain Draft/Open/Unmerged. No Production runtime promotion, PR merge/closure, deployment, APK installation, physical-device action or Armbian smoke occurred. OEM RF, multi-interface STA/AP/VPN, OEM power-management and field evidence remain outstanding.
- **Next dependency:** BC-06F cross-platform race/closeout and audit/field cross-map. U28 remains OPEN until BC-06F and the required closeout evidence are complete.


## 16.9 BC-06F cross-platform integration, protocol vectors and closeout — 2026-12-27

**Status: BC-06F COMPLETE ON INTEGRATION ONLY. U28 recovery-authorization finding is closed on Integration with CI evidence and explicit field cross-map. This does not close U01's remaining ART-version test gap or the separate OEM field issues.**

### Exact tested baseline and CI

- Tested Integration HEAD: `0eb79f960a584c5a3b7b9048c848d745f92f14e0`.
- Canonical Java/Python serializer fix commits: `f8a9b5e019d340ea9cfa4fe50b68583cf243c8bf` (Unicode code-point key comparator) and `cd9650f19ec10646e75cd982db4a12c8bea0022d` (Python-compatible slash escaping). Final HEAD commit `0eb79f960a584c5a3b7b9048c848d745f92f14e0` changes only `.github/workflows/build.yml` to bound ADB execution.
- Exact-SHA Build Run [#52087552403](https://github.com/shua00/rebackmyphone3/actions/runs/52087552403): **14/14 jobs terminal SUCCESS; 0 failures; 0 cancellations**.
- Android unit report artifact `17967701335`: **105 suites / 720 tests / 0 failures / 0 errors / 0 skips**. The two new `LanP2pProtocolCrossLanguageVectorTest` tests passed. This test class uses Robolectric; it is not an ART/API30 or ART/API35 execution.
- Python: **688 passed / 1 existing skipped** on Ubuntu. The full 688-test suite was not run on Windows. Selected cross-platform suites did run on both Windows and Linux: three-node simulator 57/57 each; BC-06D contention tests 2/2 each; Rescue2 reference model and RS/CH minimal-package jobs; Windows socket binding.
- Android Debug and slim Release APK builds succeeded. E4 process/SQLite job passed its two required independent-process/SQLite cases; unrelated instrumentation classes were intentionally skipped by that focused job.
- Dual-AVD direct UDP smoke ran on the exact tested HEAD: both instrumentation roles returned `OK (1 test)`; sender emitted `SENDER_ECHO_OK` on its first attempt, receiver emitted `RECEIVED_AND_ECHOED` and `RECEIVER_DONE`. Diagnostics artifact: `17967900268`.
- Separate production E4 Gate 1 Run [#52085010794](https://github.com/shua00/rebackmyphone3/actions/runs/52085010794) passed on parent SHA `cd9650f19ec10646e75cd982db4a12c8bea0022d`. The only delta to the final tested HEAD is the ADB-timeout-only `.github/workflows/build.yml` commit; runtime and test sources are unchanged. Treat Gate 1 as runtime/test-source-equivalent evidence, not exact full-HEAD evidence. Its logs prove two independent API30 AVDs, two 2700-character messages with full fragment ACK bitmaps, receiver restart recovery, durable Inbox commits, ACK after Lease revoke, Wi-Fi loss/recovery and callback-burst stability.
- The cancelled earlier Build Run `52085010766` remains a historical cancelled attempt; it is superseded for current acceptance by exact-SHA Run `52087552403`, not rewritten as a pass.

### ADB harness correction

- Commit `0eb79f960a584c5a3b7b9048c848d745f92f14e0` changes only the Build workflow's dual-AVD smoke harness. All ADB invocations in that step now pass through a bounded wrapper: default 45s, instrumentation 100s, APK install 120s, logcat/dumpsys 12s, emulator kill 8s, and device boot wait 300s. This prevents a completed guest instrumentation process from leaving an unbounded host-side ADB client.
- The wrapper's Bash syntax was independently checked with `bash -n`; the exact-SHA CI then exercised it and completed all jobs. No production Android/Python runtime code was changed by this harness repair.

### Cross-platform RecoverySnapshot/Route authorization evidence

- Current `lan_p2p_core.py` blob: `3a025545d6cadb609f00cf72be546b57ea5cac05`. `load_recovery_snapshot()` reads one immutable Outbox/target/Route candidate; `_dispatch_recovery_packets()` performs final transactional Route/Path/Lease/Outbox/target/retry/latest-bitmap revalidation and Path-bound egress.
- Service wrapper blobs: `server2.py` `bb4d3b149cb418f473e959966de44e520028f3a1`; `rescue2.py` `bcabe8e6d8b2ac0b13fa1a9e7c967edc6bd96ecd`; `chat.py` `e2ff91331f5c66125b0c7bd46813c153f80ee582`. Their fixed-target short/fragment/retry call sites pass the exact target row as `path_token`; core dispatch re-snapshots and validates it before send.
- Cross-platform race test file `tests/test_bc06d_recovery_concurrency.py` runs on both Windows and Linux. It proves an eight-datagram bounded flight blocks concurrent ACK and Route mutations until commit, and that two concurrent dispatches from the same immutable snapshot charge/send at most one retry.
- Synthetic lock metrics (writer-hold proxy / ACK wait / Route-update wait, ms): Linux **152.17 / 230.40 / 192.14**; Windows **176.96 / 204.31 / 303.81**. The fake first egress is deliberately blocked; these are bounded test contention measurements, not production network latency, battery or idle-energy measurements.
- Android BC-06E final sender RouteBinding tests are included in the 720-test exact-SHA Android unit report. They cover exact target/endpoint/Listener/socket/generation/PathVersion/Owner/fingerprint, expiry/suppression, both Path Gate race orderings, no-binding no-send and real Path-A→fresh Path-B integration.
- U28's original due-Peer versus known-Peer snapshot TOCTOU is closed at the send-authorization boundary: the outer due query is only a candidate; no endpoint from that stale candidate authorizes egress. Each target is re-read as an immutable RecoverySnapshot and the final Route/Lease/target token is revalidated transactionally immediately before the bounded flight. BC-07B worker wait/scan lifecycle, U39 ingress-observation ordering and U08 Peer-type handling remain separate work; they are not silently absorbed into U28.

### U01 / U30 protocol audit cross-map

- Shared fixture: `app/src/test/resources/lan_p2p_chat_vectors.json` blob `28fb3259f8d4a2a657f5484fecdb4358dcca1703`; six v2 packet kinds: `peer.hello`, `peer.ack`, `chat.message`, `chat.ack`, `chat.fragment`, `chat.fragment.ack`. It includes Chinese/Unicode punctuation/newline, URL and `</script>` slash sequences, and mixed BMP U+E000/non-BMP U+10000 extension keys participating in HMAC.
- Python test blob `e801a39988e2a64f3788e9326d9eacf0d394b39a`; Android test blob `7b79e4029e5ded1c7941a2a0f409452a2cd0d041`; Android protocol blob `be138f3504fda65fc2d984fc066e74de477241c9`. Each side independently encodes to the shared exact wire bytes and decodes those bytes; both sides reject a v1-tagged chat envelope and legacy plaintext on the v2-only decoder path.
- The Java canonical serializer now sorts keys by Unicode code point rather than UTF-16 code unit and removes `\/` slash escaping to match Python `json.dumps(ensure_ascii=False)`. HMAC derivation/domain separation, packet fields, v2 version and Python production codec were not changed.
- **U30:** the six packet-type test asset is now adopted as a shared fixture and exercised by Python + Android unit tests; it is no longer merely an unabsorbed candidate.
- **U01:** the confirmed slash and non-BMP key-order serializer defects are corrected in Integration and covered by the shared vectors. U01 remains **PARTIALLY_FIXED / ART_VALIDATION_OPEN** because the Android vector test uses Robolectric, not actual ART API30/API35. The current fixture also does not yet exhaust quote/backslash/all C0 control escapes, malformed UTF-8 and duplicate-key policy. Do not claim full U01 closure or an authentication bypass.
- This is byte-level codec evidence against one shared fixture, not a live Android↔Python LAN deployment test. The separate API30 Gate 1 verifies production Android↔Android delivery; it does not substitute for API30/API35 ART↔Python protocol vectors.

### Audit and field cross-map / non-promotion

- U28 code authorization is closed on Integration only. The related field record remains separate: the previously audited ZTE→Rescue2 long-message sample still lacks a field-confirmed final ACK for the Rescue2 target; no current installed-server/APK identity or post-change field trace was supplied in this batch. Do not infer that this field issue is fixed by simulator/AVD CI.
- OEM STA/AP, VPN, hotspot, roaming, OEM power-management and idle-energy measurements remain unverified. The AVD tests use a controlled Wi-Fi topology and do not model OEM multi-interface routing.
- No new runtime worker, timer, polling, scan, socket, Listener, multicast lock or wake lock was added by BC-06F. The ADB timeout wrapper is CI-only. No battery measurement; no near-zero-energy claim.
- Production branch remains separate; no Production runtime change, PR merge/closure, deployment, APK installation, Armbian operation or physical-device action. PR #17/#19 remain Draft/Open/Unmerged.
- **Exit:** BC-06F is COMPLETE on Integration with exact-SHA CI and explicit audit/field cross-map. U28 is CLOSED on Integration at the code/CI authorization layer; field validation remains open as a separate evidence item. U01 remains partially fixed and open for ART/edge-case parity.
## 17. Long-term architecture authority and TrackingService boundary — 2026-12-27

This document remains the detailed implementation contract for BC-06 Peer×Path recovery authorization. It supplements, and does not replace, the project-wide architecture authorities:

- `docs/UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md`: project-wide Network Awareness, Route Registry, Selector, transport separation and staged acceptance.
- `docs/TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md`: Android Service lifecycle, ownership and orchestration boundaries.
- `docs/GOVERNANCE_MASTER.md` and `docs/WORKSTREAM_REGISTER.md`: current state, evidence, authorization and next-work sequencing.
- Production authority branch `feature/lan-p2p-v2-only`: [G0/G1 static architecture map and TrackingService future refactor boundary](https://github.com/shua00/rebackmyphone3/blob/feature/lan-p2p-v2-only/docs/repair-reviews/DEVICE_FINDER_LAN_P2P_G0_G1_ARCHITECTURE_AUDIT_20261227.md).

BC-06 does not overturn the overall architecture. It makes the trusted route and reliable-dispatch boundary concrete: Peer Identity is distinct from Path and Endpoint; Peer×Path RouteBinding is the only trusted route authorization; OS ingress Path metadata is local/non-wire evidence; RecoverySnapshot is only a candidate snapshot; final dispatch revalidates exact Route/Path/Lease/target/outbox/ACK state; ACK ingress, attempt and successful-egress provenance remain separate.

`TrackingService` remains the Android service lifecycle and orchestration entry point. It must consume the Path lifecycle, Listener/Socket ownership, Peer×Path Registry, Selector, final Path Gate and durable business-store boundaries. It must not grow a parallel route registry, lease/version authority or final authorization path. Any future refactor is incremental by audited responsibility seam; do not split the entire class in one batch.

### Current cross-document state

| Layer | Authority / status |
|---|---|
| Overall network architecture | `UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md`; P0-A/B implementation status is now split between Integration code/CI completion and outstanding OEM/field acceptance. |
| Peer×Path / recovery implementation contract | This document; BC-06A–F COMPLETE on Integration at exact tested SHA `0eb79f960a584c5a3b7b9048c848d745f92f14e0`, Run #52087552403 (14/14 SUCCESS). |
| TrackingService ownership | `TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md` plus G0/G1 audit; future extraction remains incremental, not whole-class. |
| Production runtime | Not synchronized/promoted; PR #17/#19 remain Draft/Open/Unmerged. |
| Remaining evidence | U01 ART API30/API35 Run #52090413360 FAILED and remains open; OEM STA/AP/VPN/roaming, three-device field matrix, ZTE→Rescue2 final ACK and energy measurements remain open/unverified. |

Any future change to Peer/Path/RouteBinding, Gate, transaction, ACK provenance or resource lifetime must update this contract, the overall network architecture and Workstream Register in the same documentation batch. If TrackingService ownership changes, update its ownership document too. Keep Integration, Production, CI/AVD and OEM/field status distinct.



## 18. BC-07B Python Recovery Worker lifecycle cross-reference — 2026-12-28

BC-07B is implemented and verified on Integration; this does not change the BC-06 route-authorization contract documented above.

- **Tested code:** `d4dbaa02ea4887763650e30dbc04146fb5c01305`; Actions Run #4855 / ID `52220156640`, all 18 Jobs terminal SUCCESS.
- All three Python services retain one existing process-level recovery Worker. The shared core query `next_outgoing_retry_at_ms()` computes the next durable retry deadline only from Outbox targets with a currently active, verified and unexpired Peer×Path route.
- The Worker waits on its existing Event until an event or that deadline. Outbox creation, authenticated route activation, Fragment ACK, accepted message ACK and Listener bind/rebind wake it. No due work means no periodic idle poll.
- `stop_v2_recovery_retry_worker()` provides an explicit Stop Event + Wake Event + bounded Join seam in each service. Full process shutdown, HTTP drain, DB closure and UDP/HTTP/health port release remain BC-08B.
- Existing Outbox retry/backoff, final Route token validation, Path-bound send and fragment-flight limits are unchanged. No schema migration, wire protocol change, extra scheduler, per-peer worker, socket, Listener, scan or lock was introduced.
- Windows + Ubuntu lifecycle/process matrix passed; Python suite 704 tests / 1 skipped. No battery/idle-energy measurement is available, so this is a code-structure/CI resource assessment, not a near-zero-energy claim.
- Detailed batch evidence and next action are in `docs/WORKSTREAM_REGISTER.md` §1347 and the BC-07 section of the 44-branch completion plan.
