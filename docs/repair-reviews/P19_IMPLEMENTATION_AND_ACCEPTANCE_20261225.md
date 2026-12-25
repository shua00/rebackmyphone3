# P19 Implementation and Acceptance — 2026-12-25

## Scope and branch boundary

- Implementation branch: `integration/device-finder-mainline`
- Integration HEAD at acceptance: `6866d54bf82490a9494e544d69c2b49ee6408b52`
- Production branch: `feature/lan-p2p-v2-only`; runtime unchanged.
- PR #19 remains Draft/Open/Unmerged. No merge, deployment, or production promotion occurred.

## P19-PEER-BACKOFF

The agreed peer backoff contract is implemented on the integration branch:

- One peer discovery state owner; reservation is separate from confirmed miss.
- Monotonic `elapsedRealtime` deadlines with 60/300/900-second progression and a 900-second ceiling.
- A miss is committed only after actual dispatch on the current Path/Listener lease, valid nonce/path/generation, and an elapsed challenge window with no authenticated Peer×Path route for the immutable expected-peer snapshot.
- Broadcast/directed misses are atomically deduplicated; authenticated route success resets only that peer; only actual path-trust invalidation clears global state.
- The existing single Outbox wake timer is reused; no second scheduler or periodic scan was introduced.

Evidence:
- Build APK #4626, run `51740000314`: completed successfully.
- E4 Gate 1 #132, run `51738828779`: completed successfully.
- Runtime implementation commit: `e18e9cf1f5d96afa72b58a9cd7ab1109b7e7632d`; source-contract follow-up at `5a85d3998fcc02944199941783156d97fd44bf70`.

## P19-HOTSPOT-LISTENER-FENCE

The agreed AP ingress design is implemented:

- Active tether interfaces are captured from Android's `TETHER_STATE_CHANGED` active-interface snapshot; no interface-name heuristics or polling are used.
- An immutable complete Path snapshot and non-overlapping subnet policy gate wildcard ingress.
- `BROADCAST_INGRESS` is a distinct Listener role/Lease, accepts only source-validated `peer.hello`, and does not send its own discovery beacon or ordinary chat traffic.
- Replies require a current same-Path/Generation UNICAST Lease; the ingress role cannot become a general send path.
- Role-specific retry/revoke behavior reuses the existing Service scheduler and Listener Runtime.

Evidence:
- E4 Gate 1 #133, run `51742315143`: success.
- Build APK #4630, run `51744126132`: `completed/success`, all 10 Jobs successful.
- The run included 632 Python tests (one skipped), Gradle `testDebugUnitTest`, Debug and diagnostics-stripped Release builds, Android API 30 process/SQLite isolation, and dual cold-boot AVD direct bidirectional UDP.
- Runtime implementation commit: `e582532b150877c4ac16ffdbf63740b94c3b889e`; acceptance-only corrections: `f27a7e540d1d728027412a10b970083dce26078b`, `7c153ae607485dd65b708b99c8e0e9f5bda18d45`, `6866d54bf82490a9494e544d69c2b49ee6408b52`.

## P19-OUTBOX-ELIGIBILITY-ACCEPTANCE

Read-only acceptance review completed; no runtime reimplementation was needed.

Verified current integration behavior:

- A bounded 200-row Pending snapshot is read once per retry batch; all message targets are fetched through one bulk target-snapshot query.
- Message-level eligibility is evaluated before the maximum 9-message per-wake cap, so offline/ineligible rows do not consume send slots.
- Empty-recipient discovery rows are eligible only in global discovery scope; peer-scoped recovery cannot reopen unrelated offline recipients.
- ACKed, exhausted, terminal, `waiting_peers`, and `retry_paused` rows do not consume retry slots.
- Per-target endpoint cooldown, authenticated fresh-route state, due directed probes, and peer/global recovery scopes remain distinct.
- Earliest target retry and peer probe deadlines are composed into the existing single Service-owned Outbox wake timer; replanning does not postpone an earlier wake, and final ACK cancels an unnecessary wake.
- TTL expiry is processed before retry snapshotting; terminal history cleanup remains available manually. The established capacity policy remains unchanged: 200 pending rows, at most 9 retry messages per wake, 7-day default TTL, and no automatic eviction of unacknowledged rows.

Acceptance coverage already present and exercised by Build APK #4630 includes:
- `LanChatOutboxEligibilityPolicyTest` — filtering, endpoint cooldown, due probe, peer-scoped/global discovery, ACK/exhausted handling, ordering and cap.
- `LanChatOutboxWakePlannerTest` — earliest deadlines, 60-second peer probe interval, backoff composition, and no busy-loop deadline.
- `LanChatStorePersistenceTest` — >50-row bounded loading, bulk target snapshot, stable ordering, recipient isolation, retry budget and recovery cooldown.
- `TrackingServiceLanFallbackIntegrationTest` — Service-owned wake scheduling, earlier-deadline preservation, final-ACK cancellation, real scheduled Path A failure → Path B fallback, and teardown.
- `tests/test_lan_p2p_core.py` — Service wiring, eligibility-before-cap ordering, bulk target snapshot, and failure/rejection rearming contracts.

**Result:** `OUTBOX_ELIGIBILITY_ACCEPTED / NO_RUNTIME_CHANGE_REQUIRED`.

## Evidence limits and promotion gate

These results are CI/Robolectric/dual-AVD evidence, not physical-device evidence. ZTE/OEM behavior, Wi-Fi hotspot/STA+AP, VPN, multiple simultaneous networks, radio behavior, and physical-device idle energy remain separate hardware acceptance cases. No CI/AVD result authorizes production runtime promotion by itself.

## Final state

`P19_PEER_BACKOFF_ACCEPTED / P19_HOTSPOT_LISTENER_FENCE_ACCEPTED / P19_OUTBOX_ELIGIBILITY_ACCEPTED / PRODUCTION_RUNTIME_UNCHANGED / PR19_UNMERGED / NO_PROMOTION`
