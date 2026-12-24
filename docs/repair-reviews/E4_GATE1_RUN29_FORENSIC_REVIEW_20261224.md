# E4 Gate1 Run29 Forensic Review — 2026-12-24

## Result

- Run: #29 / `51543211805`
- Job: `159296934282`
- Commit: `e9f557cd7ce68e9c353ebcd6650425549c47eb84`
- Conclusion: **Gate0 passed; Gate1 production delivery failed**.
- Artifact: `17750073044`, 47,244 bytes
- Artifact SHA-256: `00852646f68d2d73a878e705169dfc31bfc23945f219f17e7791a5d5a0965be2`

## Topology and Gate0

1. Two independent API 30 AVDs booted with distinct WLAN addresses.
2. Both guests had `wlan0` UP and `eth0` DOWN at the captured network snapshots. The sender was `10.0.2.17/24`; receiver was `10.0.2.16/24`.
3. The corrected unmarked route lookup was diagnostic-only and did not abort the workflow.
4. Same-run Gate0 direct guest UDP echo passed in both directions. Thus the actual guest-to-guest Wi-Fi UDP path was verified before production roles.

## Production sender evidence

For message `e4-gate1-g1-51543211805-1-a`:
- Target endpoint: `10.0.2.16:8888`.
- Sender socket: `:::8887`, role `UNICAST`.
- Sender path snapshot: Wi-Fi Network 100 / `wlan0` / `10.0.2.17/24`.
- 42 Debug fragment-dispatch records were captured; each reported `accepted=true`, packet length 846 bytes, with repeated retries across fragment indices.
- Sender Outbox remained pending; target fragment count 9; durable ACK bitmap `000000000`; six attempts.

`accepted=true` means the production dispatch callback reached `DatagramSocket.send()` and it returned without throwing. It does not establish that the peer kernel received the datagram.

## Production receiver evidence

- Receiver socket `:::8888` was bound/current on Wi-Fi Network 100 / `wlan0` / `10.0.2.16/24`.
- Listener thread remained alive and blocked in `DatagramSocket.receive()`.
- 36 primary-listener raw receive records were captured:
  - 30 packets from sender `10.0.2.17:8887`, length 364 bytes.
  - 6 packets from sender `10.0.2.17:8888`, length 419 bytes.
- No 846-byte fragment packet was observed by the production receiver listener.
- No complete message was committed to receiver SQLite Inbox; final partial-fragment count was 0; no authenticated stored ACK was returned.

## Directional kernel-counter evidence

At the final live sample, the two forward observers had identical cumulative counters:
- Sender OUTPUT `E4_G1_S_OUT`: 49 packets / 41,085 bytes.
- Receiver INPUT `E4_G1_R_IN`: 49 packets / 41,085 bytes.

The observer rules match UDP from sender IP `:8887` or `:8888` to receiver IP `:8888` on `wlan0`; the counters are RETURN-only and do not alter firewall verdicts. The matching values show that the same aggregate forward UDP traffic crossed the sender OUTPUT and receiver INPUT hooks. However, because the rule does not classify by packet length, it cannot tell how many of those packets were the 846-byte fragments versus control traffic. It also does not prove socket-queue delivery.

## Interpretation

The test-harness route-query blocker is fixed. Gate0 confirms direct guest UDP reachability. In Gate1, production fragment dispatch reaches the sender's bound Wi-Fi socket and `send()` returns, but the receiver's production listener sees only smaller control-plane datagrams and no fragment-sized datagrams. This narrows the missing boundary to **after the sender's application send call and before the receiver's primary UDP receive loop**.

The current evidence does not yet distinguish among:
- the kernel actually emitting the 846-byte datagrams on the expected IPv4 interface/tuple;
- an address-family or socket binding interaction (the Java local socket is reported as `:::` while the endpoint is IPv4);
- a guest kernel / emulator network filtering or delivery issue;
- the observer's tuple/counter interpretation.

Do not claim any one of these as the root cause yet. The receiver does receive control packets from the same sender IP and source port 8887, so a blanket sender-to-receiver UDP block is not supported.

## Next bounded investigation

1. Use the already corrected sender socket identity (`:::8887`) and inspect the Run29 directional RETURN-only packet/byte counters for exact tuple `10.0.2.17:8887 -> 10.0.2.16:8888`, comparing baseline and live deltas.
2. Add test-only, tuple-specific observation around the actual production fragment send/receive boundary if counters remain ambiguous; avoid changing production dispatch or protocol behavior.
3. Check whether the sender's socket is IPv6 dual-stack or IPv4-mapped for the IPv4 destination, and record the actual packet family / interface used by the kernel. Do not infer this from the `:::` local-address string alone.
4. If packet counters show egress but no receiver ingress, run a minimal same-socket, same-network-bound, same-destination-port 846-byte probe as a controlled comparison against Gate0's ephemeral-port echo. Keep this separate from protocol parsing.

## Scope

No production runtime, retry, route-selection, listener-lease, protocol, or ACK semantics changed in this run. Run29 is **not a Gate1 pass**.
