# ZL-03 Batch C Acceptance Review — ACK-window Authenticated Fragment Packet Reuse

**Date:** 2026-12-23  
**Status:** Candidate verified by full CI; production runtime merge not authorized.

## 1. Baseline and candidate

- Production authority branch: feature/lan-p2p-v2-only; production runtime was not modified.
- Batch B candidate baseline: bacdec84dbf61071a044c6dcdbada4ec2dd6d220.
- Candidate branch: test/zl03-batch-c-20261223.
- Final candidate HEAD: 115451c1ca5c79b323ce59121bd9ffd14a7ee434.
- Final CI: [Run #4288 / 51280081514](https://github.com/shua00/rebackmyphone3/actions/runs/51280081514), **8/8 jobs success**.
- Artifact: app-diagnostic-and-slim-apks, ID 17638734583, 842,497 bytes. Not installed.

## 2. Confirmed defect

advanceLanChatFragmentWindow() rebuilt the entire target-specific authenticated fragment packet set after each accepted fragment ACK: split the full body, calculate SHA-256, Base64-encode each chunk, build every JSON envelope and HMAC, then read the ACK bitmap and send only the current eight-fragment window or final completion probe.

The existing field-log record for one 378-fragment message showed 143 ACK-window continuation full rebuilds, approximately 54,054 fragment-build records. That is historical evidence, not a benchmark performed in this batch.

## 3. Candidate implementation

- Added LanChatFragmentPacketCache around the existing authenticated fragment builder. Initial eligible-target build populates the cache; ACK continuation uses the same builder entry and reuses the packet set on hit.
- Cache key is messageId × peerId. Every hit rechecks senderPeerId, targetPeerId, messageId, exact body and stable createdAtMs.
- Encoded bytes include target_peer_id and HMAC, so packet sets are never shared between peers.
- Bounds: maximum 8 entries, 4 MiB estimated retained bytes (encoded packets + retained body chars + packet/list references), 30-minute TTL and access-order LRU. Expiry is lazy on cache access; no cleanup timer or worker.
- Service destroy clears the process-local cache. Restart, expiry, eviction or identity mismatch causes a safe rebuild. Durable Outbox and ACK bitmap remain authoritative.
- Existing packet size validation and per-fragment HMAC remain in the cache-miss builder. No DB schema, wire field, dependency, thread or timer was added.

## 4. Tests and final CI

- LanChatFragmentPacketCacheTest: repeated same-key hit invokes builder once; peer isolation; sender/body/timestamp mismatch; TTL expiry; explicit clear; entry and byte bounds; safe oversized non-cache result.
- TrackingServiceLanFallbackIntegrationTest: invokes the real TrackingService authenticated packet builder twice for the same peer/key and asserts identical packet-list reuse; another peer builds independently; both packet sets decode with valid HMAC and retain their own target_peer_id/message_id/created_at_ms.
- Python source contract asserts ACK continuation uses the shared cache wrapper and the expensive split/digest/Base64/JSON/HMAC path remains in the cache-miss builder.
- Final Run #4288: 8/8 jobs success. Python 615 tests (1 skipped); Windows Socket Binding 14 tests (1 skipped); three-node simulator 57 tests each on Windows and Ubuntu; Rescue2 diagnostic reference model 15 tests each on Windows and Ubuntu; Android testDebugUnitTest, assembleDebug and assembleRelease -PincludeDiagnostics=false succeeded.
- Intermediate failures were corrected and rerun: #4285 exposed an outdated Python source contract; #4287 exposed test-fixture cache warming by the legacy reference helper, which prevented the observer latch from seeing a miss. The fixture now clears the cache after the reference calculation. Final full CI is #4288.

## 5. Cost

Relative to Batch B candidate baseline: **5 files, +292 / -4**.

| Area | Files | Added | Deleted |
|---|---:|---:|---:|
| Production Java | 2 | 143 | 2 |
| Tests and source contract | 3 | 149 | 2 |
| Total | 5 | 292 | 4 |

No database schema, protocol wire fields, dependency, worker thread or timer was added.

## 6. Evidence boundary

| Claim | Result |
|---|---|
| Cache identity, hit/miss, TTL, LRU and byte/entry bounds | E2 deterministic tests: PASS |
| Real TrackingService packet builder reuse | E2 integration test: PASS |
| Target-specific packet HMAC and target_peer_id decode | E2 integration test: PASS |
| ACK continuation calls the shared cached builder | Python source contract: PASS |
| Full CI | 8/8 jobs: PASS |
| Full authenticated ACK ingress → continuation → actual UDP dispatch repetition | NOT TESTED |
| Independent process / physical device (E4/E5) | NOT TESTED |
| CPU time / allocation profile / energy | NOT MEASURED |
| Production merge / deployment / APK install | NOT DONE |

The 143 × 378 ≈ 54,054 avoided fragment builds is a mechanism-based estimate for a cache hit on every continuation of the cited field-log case. It is not a measured CPU-time or energy reduction. Cache expiry, capacity eviction and service restart deliberately fall back to rebuilding.

## 7. Decision and next work

**Batch C is candidate-verified and accepted within the evidence boundary above.** It is not production-merged or device-validated. Do not close ZL-03.

Next: Batch D — FileLogger I/O batching and cleanup cadence, preserving log order, flush, rotation, retention and diagnostic usefulness. After Batch D, reassess whether ZL-03 needs additional E3/E4/E5 validation before production integration.
