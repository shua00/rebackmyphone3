# E4 Gate1 Run26 Forensic Review — 2026-12-24

## Result

- Run: #26 / `51539360043`
- Job: `159284262622`
- Commit: `31842e4abb71810b8a5e76f2c459226a6bbdb98c`
- Conclusion: **production delivery assertions failed**.
- Artifact: `17749575789`, 56,187 bytes
- Artifact SHA-256: `cd12ee5ff6cd9afe28cc3b6620636456717e96a5c9b687de9cbca36e07cceccb`
- Companion Build #4522: **success**, all 10 jobs passed.

## Gate0 and production listener state

1. Both independent API 30 AVDs booted.
2. Same-run Gate0 direct guest-to-guest UDP echo passed.
3. Production receiver listener remained bound/open/current on Wi-Fi Network 100, wlan0 `10.0.2.17/24`; listener thread was alive and blocked in `DatagramSocket.receive()`.
4. Sender ACK ingress remained bound/open/current on Wi-Fi Network 100, wlan0 `10.0.2.16/24`.
5. Receiver partial fragment cache remained 0 and no matching SQLite Inbox row was committed.

## New boundary evidence

Sender's Debug FileLogger snapshot now contains `E4_DIAG fragment dispatch` for the target message `e4-gate1-g1-51539360043-1-a`:
- Target endpoint: `10.0.2.17:8888`
- Packet length: 846 bytes
- Multiple fragment indices were recorded with `accepted=true` (including indices 1–7 in one send window and 0–7 in a later retry window).
- In production code, this trace is emitted after `dispatchIfPending()` returns. Its callback calls `LanChatPathDatagramSender.send()`, which invokes `DatagramSocket.send()` inside the existing Path/Service dispatch gate. Thus the application send call returned without an exception; this is not proof of peer receive.

Receiver's `E4_DIAG primary UDP receive` trace is present and proves the instrumentation works. It records control packets from the sender (source ports 8888 and 8887; observed lengths 419 and 364 bytes), but no corresponding 846-byte fragment datagrams. The listener then remained waiting in `receive()`; no fragment cache entry, Inbox row, or authenticated stored ACK appeared.

The receive loop explicitly calls `packet.setLength(buffer.length)` before each receive, so stale DatagramPacket length/truncation from a previous smaller datagram is **not** the explanation.

## Topology and observer caveats

- The sender's network snapshot showed `eth0` DOWN, but the receiver's snapshot showed `eth0` UP with the duplicate emulator cellular address `10.0.2.15/24`, despite the earlier Wi-Fi-only setup check. This is topology-isolation drift and must be corrected/rechecked after Gate0 and immediately before production roles. It is a plausible confounder, not yet proven to be the packet-loss cause.
- The four directional RETURN-only observers are not sufficient to identify the fragment traffic: the forward observer currently matches sender source port 8887, while the sender fragment dispatch trace does not record its local socket port. The receiver sees control traffic from both 8888 and 8887. Aggregate counters therefore cannot be attributed to the 846-byte fragments.

## Next bounded investigation

1. Add the actual local socket address/port and listener role to the Debug-only fragment-dispatch trace.
2. Make the test harness disable cellular data and reassert `eth0` DOWN after Gate0, then verify both guests remain Wi-Fi-only immediately before production receiver startup.
3. Correct the test-only directional observers to include the actual production fragment source port once confirmed (or separately count both 8888 and 8887).
4. Re-run Gate1 once with these corrections. Do not change production retry, routing, lease, protocol, or ACK semantics.

## Scope

No production release behavior or protocol gates changed. Run26 is **not a Gate1 pass**. Gate0 and Build #4522 passed.
