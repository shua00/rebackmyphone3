# LAN Multipath Unified Repair — 2026-12-13

## Scope and authority

This is an isolated repair branch based on the completed Batch D candidate. It consolidates the remaining LAN multipath work; it is not production authority and does not authorize merge, deployment, APK installation, database migration, or device-side changes.

Branch: `test/lan-multipath-unified-repair-20261213`
Base: `fade9842dba3277bb46b387771bac55248056375` (Batch D)
Field evidence: `tempfs/rz/1213/3573`, with focus on 2026-12-13 23:28:50 onward.

## Field findings

### Topology

- ZTE A2023BH: connected to SSID `402` during the test window, with a brief observed transition between `192.168.1.6` and `192.168.1.70`.
- Redmi Note 8: `192.168.1.103`, SSID `CMCC-gyw1106-5G`.
- Redmi 4X: `192.168.1.42`; the device log records the `192.168.1.0/24` path.
- The observed successful HELLO/ACK and chat delivery across these SSIDs proves this specific cross-SSID topology was reachable. It does not prove that every time/window or every L2 configuration is transparent.

### Correlated message evidence

All cross-device timestamps are wall-clock log timestamps and the devices were not clock-synchronized. Use message IDs and each receiver's durable-RX event as the primary correlation; do not interpret small cross-device timestamp differences as precise network latency.

1. ZTE message `b4e72029-b9a5-487e-b8d0-ddfe6e35d95d`:
   - ZTE first dispatch: 23:29:57; fixed recipients=3, verified routes=1, pending route targets=2.
   - ZTE repeated message-discovery probes at 23:30:27, 23:31:06, and 23:31:42.
   - Note8 initiated its own HELLO/message exchange around 23:31:25; ZTE then verified Note8's route. Note8 logged durable receipt of this ZTE message at 23:31:28.
   - ZTE verified the 4X route at 23:32:12; 4X logged durable receipt of this ZTE message at 23:32:15.
   - This is the clearest evidence that the queued ZTE message waited for recipient route recovery rather than being promptly delivered from its first discovery window.

2. ZTE message `8ffb61fd-c67f-4cdf-b867-ce5d5105ad78`:
   - ZTE dispatch: 23:32:01; fixed recipients=3, verified routes=2, pending=1.
   - Note8 ACK was admitted by ZTE at 23:32:02; 4X ACK was admitted at 23:32:13.
   - ZTE recorded 3/3 persistent ACK at 23:32:13.

3. ZTE message `346cbf0d-f586-4ef5-a7d8-64db9c061a42`:
   - ZTE dispatch: 23:36:30; fixed recipients=3, verified routes=0, pending=3.
   - PC rescue2 received it immediately in its own log.
   - ZTE verified Note8 at 23:37:00; Note8 logged durable receipt at 23:37:02.
   - ZTE verified 4X at 23:37:36; 4X logged durable receipt at 23:37:37.
   - This is the clearest later example of different recipients recovering at different discovery windows. The final 3/3 ACK is eventual success, not immediate delivery.

The PC rescue2 log shows prompt persistence/ACK handling for these messages. It does not support PC-side persistence latency as the primary cause of the phone-to-phone delay.

### Root cause identified in the current sender policy

- `PEER_CHALLENGE_TIMEOUT_MS` is 2.5 seconds.
- `PEER_DISCOVERY_COOLDOWN_MS` is 30 seconds.
- A broadcast challenge uses a one-count latch. The first peer ACK releases the latch, but other fixed recipients may still have no route.
- The sender then suppresses another discovery for the remaining 30-second cooldown, even though the current message still has unacknowledged fixed recipients.
- Field logs show repeated discovery windows roughly 30 seconds apart while missing recipients remain unresolved. Later recipient-originated HELLOs or subsequent broadcast windows finally establish the routes.

This is a discovery-recovery policy gap: one responding peer must not make the broadcast window appear complete when other fixed recipients remain unverified.

## Implemented in this candidate

### Bounded message-scoped fast rediscovery

- Added a maximum of two fast discovery retries per message after its broadcast challenge window closes, but only while the durable message still has a discovery window or unacknowledged fixed recipients.
- Retry delays are bounded at 250 ms and 750 ms after the 2.5-second challenge window.
- The retry reopens only the discovery cooldown; it does not reset per-recipient send-attempt budgets.
- After the two fast retries, normal 30-second discovery cooldown behavior remains in force.
- No idle scan, background polling, unbounded retry, or extra UDP socket is introduced.
- Added deterministic policy tests for pending-recipient gating and retry bounds.

This is intended to shorten the interval in which a responsive peer masks other missing recipients. It is not yet field-accepted and does not guarantee delivery if the AP/router/OEM drops every broadcast.

## Remaining unified closure work

1. **Primary discovery and message delivery**
   - Verify timeout/retry orchestration against durable Outbox state, including one peer ACK with other recipients still pending.
   - Add service-level tests proving fast retry is triggered only for pending recipients and stops when all targets ACK or the bounded retry budget is exhausted.
   - Validate route recovery and delivery independently per recipient; do not use final aggregate 3/3 as proof of first-attempt immediacy.

2. **AP ingress lifecycle**
   - Existing AP candidates currently use exact-address UNICAST listener instances with their own PathVersion, resource owner, socket, and Lease.
   - `LanChatBroadcastIngressPolicy` and the BROADCAST_INGRESS role exist, but no wildcard ingress role is activated in TrackingService.
   - Do not add a second wildcard UDP/8888 socket until Android/OEM SO_REUSEADDR/SO_REUSEPORT and packet-delivery behavior is demonstrated. A second socket must not silently steal unicast ACK delivery or bypass same-path UNICAST reply ownership.
   - Determine whether the existing exact-address listener receives directed broadcasts on supported OEM devices; add a safe runtime lifecycle only if evidence requires it.

3. **Peer×Path persistence and network convergence**
   - Keep the in-memory Peer×Path Registry as the only send authorization; SQLite's one-row-per-peer record remains a compatibility hint.
   - Add restart/re-discovery tests proving stale persisted endpoints never become send-authorized without a fresh authenticated challenge on a current Listener Lease.
   - Add tests for default MOBILE/VPN changes that leave the Wi-Fi LAN path intact, and for one path being retired without revoking unrelated Peer×Path routes.
   - Investigate repeated LinkProperties-driven listener replacement separately from real SSID/address changes. A real Wi-Fi transition must still retire the old path; an unchanged path must retain its current listener and routes.

4. **402 / CMCC-gyw1106 acceptance**
   - Current logs prove successful cross-SSID HELLO, ACK, and chat delivery for this run.
   - Still require evidence of prompt first-window discovery in both directions, current-generation Peer×Path route admission, and delivery to every fixed recipient without waiting for recipient-originated chat.
   - Do not infer full L2 transparency from the matching `192.168.1.0/24` addresses or gateway alone.

## Acceptance gates

- Unit and service-level tests must pass for fast rediscovery, ACK receipt races, listener lease retirement, and multi-recipient partial recovery.
- Full CI must pass before this candidate is considered validated.
- No production merge, deployment, APK installation, or new field test is implied by this document.
