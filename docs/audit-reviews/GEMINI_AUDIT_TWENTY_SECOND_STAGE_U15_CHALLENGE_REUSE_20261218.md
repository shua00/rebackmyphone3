# U-15 broadcast challenge nonce reuse and peer endpoint update verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether a broadcast `peer.hello` challenge with `expectedPeerId == null` remains pending after one peer ACK, whether the same peer can reuse that still-live nonce from another source endpoint, and whether the peer-wide durable endpoint record is updated. Preserve the intended positive control that one broadcast challenge can collect multiple distinct peers, and verify directed challenges remain endpoint-bound.

## Source/call-path findings

- `LanPeerChallengeAckPolicy.evaluate()` accepts a broadcast ACK when the nonce is pending, the captured ingress path is current, the sender identity is nonempty/non-self, and the source port is supported. When `expectedPeerId == null`, it does not bind the response to an expected source endpoint.
- In `TrackingService`, the `peer.ack` handler removes the pending nonce immediately only when `expectedPeerId != null` (directed challenge). For broadcast challenge, the latch/map entry remains live until the scheduled timeout callback clears it.
- The timeout is `LanChatRetryPolicy.PEER_CHALLENGE_TIMEOUT_MS = 2500ms`. The latch `countDown()` on the first ACK does not remove the broadcast nonce from `pendingPeerChallenges`.
- Each accepted ACK calls `LanChatStore.upsertPeer()`, which uses a peer-ID keyed replace and updates the peer-wide endpoint. The path registry stores one route per Peer×Path; a later accepted ACK on the same path replaces that path's endpoint.
- This behavior supports collecting multiple peers from one broadcast nonce, but also allows repeated ACKs from the same peer during the same short window to replace that peer's endpoint. Whether this is a defect depends on the intended same-peer multi-endpoint/roaming semantics and the shared-secret trust model.

## Deterministic Android/SQLite runtime test

Added `app/src/test/java/com/example/devicefinder/LanPeerChallengeReplayAuditTest.java` and a dedicated audit-only workflow.

Three tests passed using the actual `LanPeerChallengeAckPolicy` and `LanChatStore.upsertPeer()` SQLite implementation:
1. Reuse the same still-live broadcast challenge state for the same peer from two different source IPs. Both ACK admission decisions return ACCEPT; the second upsert replaces the stored peer endpoint.
2. One broadcast challenge can still collect two distinct peers (positive control).
3. A directed challenge remains restricted to the exact expected peer and endpoint (positive control).

JUnit XML confirms `tests=3`, `failures=0`, `errors=0`, `skipped=0`.

Final CI:
- Run: [50183310549](https://github.com/shua00/rebackmyphone3/actions/runs/50183310549)
- Head SHA: `5ddaf6e944d91d66c6c5dcdffeded3def90ff7ba`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4
- Task: ` :app:testDebugUnitTest --tests com.example.devicefinder.LanPeerChallengeReplayAuditTest `
- Result: `BUILD SUCCESSFUL`; 3/3 JUnit tests passed.
- Artifact: [u15-broadcast-challenge-reuse-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50183310549/artifacts/17177071259), ID `17177071259`, SHA-256 `f5d1f33dd0a6ad3b350284ce4396aaa199cf3507680e4abd3b44420e7f80bce8`, retained through 2026-12-31.

## Conclusion and severity calibration

U-15 is **mechanism-confirmed at policy/store level and source-confirmed in the service lifecycle**: during the 2.5-second broadcast challenge window, the same sender identity can present another accepted ACK from a different endpoint and overwrite the peer-wide endpoint record. Distinct peers must remain able to answer the same broadcast nonce, so consuming the nonce globally on the first ACK would break discovery.

The finding is **conditional**, not a demonstrated unauthenticated attack: the sender must possess the shared LAN secret and send during the live challenge window. It may also overlap with intended same-peer roaming/multi-endpoint behavior. Keep it **Medium / Pending** until product semantics clarify whether one peer may legitimately update its endpoint multiple times during one broadcast challenge and whether this can invalidate a still-valid Peer×Path route.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.