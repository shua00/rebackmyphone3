# E4 Gate 1 Run 21 Forensic Review — 2026-12-24

## Result

- Workflow: E4 Gate 1 Dual-AVD Production Delivery
- Run: #21, ID `51531198042`
- Branch: `integration/device-finder-mainline`
- Commit: `b983b2fccc3a7dbba08aeeff86ccdd117ed20a7b`
- Conclusion: `failure`
- Job: `159257708032`, completed; build, two cold-boot AVD creation, and diagnostics upload succeeded. The production UDP delivery instrumentation failed.
- Artifact: `17745834497`, 59,131 bytes, SHA-256 `ea70f19ec264bc26ec1ad1340e92fe44ca8dc7c08eed0899b1ef9a6decac8a7e`.

## Topology and network facts

- Sender guest: `10.0.2.17` on `wlan0`; Receiver guest: `10.0.2.16` on `wlan0`.
- Both guests had `eth0` administratively down, but retained its `10.0.2.15/24` address and Android Connectivity still exposed a cellular NetworkAgent. Therefore this was not a fully cellular-free Android network stack.
- Sender Wi-Fi Network ID was 101 and its default Network ID was 100 (cellular). Receiver Wi-Fi Network ID was 100 and its cellular Network ID was 101. Network IDs are local to each Android instance and must not be compared across guests.
- Sender ACK ingress socket was bound to Wi-Fi Network 101; Receiver production listener was on Wi-Fi Network 100. Both corresponded to their respective local Wi-Fi network, despite differing numeric IDs.
- Receiver logs show authenticated `peer.hello RX` from Sender `10.0.2.17:8887` and `peer.ack TX` back to that endpoint. This proves the control-plane UDP exchange reached the receiver application; it does not prove message fragments were received.

## Delivery outcome

- Sender Outbox remained `sent`, attempts=6, last target `10.0.2.16:8888`.
- ACK bitmap remained `000000000` (expected `111111111`).
- Receiver did not commit the target message to Inbox; no final authenticated `chat.ack status=stored` evidence was present.
- Sender socket/path/resource-owner/route-binding diagnostics reported current/active.
- Sender log repeatedly alternated between:
  - `构建准入 0`, `已验证路径路由 0`, `未纳入本轮ACK等待 1`
  - and `构建准入 1`, `已验证路径路由 1`, `未纳入本轮ACK等待 0`.
  This is evidence of changing route/build admission across retry rounds. It is not, by itself, proof that a fragment send syscall occurred or that a send failed.
- Instrumentation assertion failed with `expected 111111111 but was 000000000`.

## New packet-counter evidence and limitation

- The RETURN-only observer chain was present and its aggregate counter rose from zero to 71 packets / 47,081 bytes on each guest during sampling.
- This proves matching traffic crossed the observer hooks, but the current implementation merges the two tuple directions through a shared chain per guest (INPUT and OUTPUT both jump to the same chain). The 71-packet value cannot distinguish Sender egress from Receiver ingress, nor Receiver ACK egress from Sender ACK ingress.
- The counters therefore do not yet establish whether the 9 message fragments left Sender, reached Receiver's INPUT hook, or whether ACK packets returned.
- The chain target is RETURN, so it does not terminate packet processing. This avoids the previous Run20 observer's terminal ACCEPT semantic risk.
- The live samples plateaued at 71 packets / 47,081 bytes; later samples showed no additional matching traffic.

## Interpretation

Run21 is not an AVD boot/topology failure. It is a production delivery failure with successful guest-to-guest control traffic and an incomplete message/ACK path. The available evidence still cannot locate the break between:
1. Sender dispatch/build admission and actual UDP egress;
2. Receiver kernel ingress and production listener receive;
3. fragment validation/reassembly and durable Inbox commit;
4. Receiver durable ACK generation/egress and Sender ACK ingress/authentication.

The network state is also asymmetric: Sender's default network remained cellular while the service socket was explicitly Wi-Fi-bound; Receiver's Wi-Fi was its default network. This is a valid multi-network scenario, not sufficient proof of a defect. It is a plausible factor to isolate in a controlled follow-up.

## Next diagnostic batch — instrumentation only

Do not change production runtime code yet. Replace the shared per-guest observer with four independent RETURN-only counters, preserving packet traversal:
- Sender OUTPUT: `10.0.2.17:8887 -> 10.0.2.16:8888`
- Receiver INPUT: same forward tuple
- Receiver OUTPUT: `10.0.2.16:8888 -> 10.0.2.17:8887`
- Sender INPUT: same reverse tuple

Capture each chain's exact packet/byte counters at baseline and once per second during delivery. Confirm the jump rules are exact and non-terminating, and retain full INPUT/OUTPUT rule snapshots for audit. The next run should answer the first binary question: did the forward tuple leave Sender and arrive at Receiver? Only then add the next layer of production receive/fragment-stage diagnostics if required.

Keep the current Gate0 preflight, bounded cleanup, and artifact upload. Do not use host UDP relay or ADB port forwarding. Do not modify production runtime code based on Run21 alone.
