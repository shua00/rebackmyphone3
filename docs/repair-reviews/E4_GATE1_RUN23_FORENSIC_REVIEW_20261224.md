# E4 Gate1 Run23 Forensic Review — 2026-12-24

## Result

- Workflow: E4 Gate 1 Dual-AVD Production Delivery
- Run: #23 / `51533620468`
- Job: `159265577470`
- Branch: `integration/device-finder-mainline`
- Tested commit: `26ec25b687269786a4a2b24c07c9819b1ecd6ac8`
- Conclusion: **failure** (production delivery assertions), not an ADB/preflight failure.
- Artifact: `17747172019`, 47,274 bytes
- Artifact SHA-256: `9ced03ad58b35f38d79ccd84d4853bbb0f6cf129a8270194c01840c24cd42e0c`

## What passed

1. Both independent API 30 AVDs cold-booted.
2. The revised `adb root` lifecycle recovered from the adbd restart and proceeded through root verification and Wi-Fi-only setup.
3. Gate0 direct guest-to-guest UDP echo passed on the same two guests.
4. Production UDP sockets remained open, bound, and current:
   - Sender ACK ingress: `:::8887`, Android Wi-Fi Network 100, wlan0 `10.0.2.17/24`.
   - Receiver listener: `:::8888`, Android Wi-Fi Network 100, wlan0 `10.0.2.16/24`.
5. Sender dispatch diagnostics reported current socket/path/resource owner/route binding at failure time.

## Production delivery result

- Message: `e4-gate1-g1-51533620468-1-a`
- Sender target: `e4_receiver -> 10.0.2.16:8888`
- Outbox target status: `sent`
- Attempts: 6
- Last sent endpoint: `10.0.2.16:8888`
- Durable fragment ACK bitmap: `000000000` (expected `111111111`)
- Receiver SQLite Inbox: no matching row
- Receiver fragment cache: no successful completion/commit evidence
- No authenticated final `chat.ack status=stored` evidence

## Directional UDP observer

The four RETURN-only observer chains produced matching counters at the final live sample:

| Direction | Packets | Bytes |
|---|---:|---:|
| Sender OUTPUT → Receiver UDP/8888 | 49 | 42,237 |
| Receiver INPUT from Sender UDP/8888 | 49 | 42,237 |
| Receiver OUTPUT → Sender UDP/8887 | 21 | 6,296 |
| Sender INPUT from Receiver UDP/8887 | 21 | 6,296 |

This proves matching guest-kernel traffic in both directions for the observed tuples. It does **not** prove that all forward packets were the target message's fragments or that reverse packets were authenticated fragment/final ACKs. The application logs show repeated peer discovery/control traffic, so packet identity must not be inferred from these aggregate counters.

## Most useful application-level clue

Sender in-memory logs for the target show repeated send cycles where the target was not admitted into the ACK wait set:

- At 07:16:59, 07:17:02 and 07:17:03: fixed target count 1, build admission 0, and the target was reported as offline/retained in Outbox.
- At 07:17:39 one cycle reported build admission 1 and one verified route; another cycle at the same timestamp again reported build admission 0.
- The final status still shows 6 attempts and bitmap `000000000`.

Receiver logs prove it received authenticated `peer.hello` packets from `e4_sender` and returned `peer.ack` to the sender on port 8887. These are control-plane exchanges, not proof of fragment processing. The receiver's captured in-memory logs contain no durable long-message receive/Inbox commit event and no explicit fragment rejection event.

The evidence therefore narrows the failure beyond generic connectivity: route/build admission is intermittent, and the current receiver diagnostics do not expose enough per-datagram classification to determine whether the target fragment frames are sent, received by the listener, rejected during authenticated decode, or rejected later by fragment/session validation.

## Next bounded investigation

1. Do not change production runtime behavior or relax any route/lease/ACK gate based on this run.
2. Add narrowly scoped, test-only observability at the production receive seam:
   - datagram source endpoint, destination listener role/port, and payload length;
   - authenticated envelope decode outcome and decoded packet type;
   - fragment message ID/index/count admission outcome;
   - fragment persistence result and final Inbox/ACK outcome.
   Keep payload/body, HMAC material, and secrets out of logs.
3. Add a matching sender-side per-message trace for build admission, route binding selection, each fragment send result, and retry/backoff reason.
4. Correlate those traces by the exact message ID and compare them with the four directional counters. Only then decide whether the defect is sender admission/dispatch, receiver ingress/decode, or fragment persistence.

## Scope and safety

This review records evidence only. No production runtime code was changed for Run23. Gate1 remains **not passed**. Gate0 remains passed.
