# E4 Gate1 Run24 Forensic Review — 2026-12-24

## Result

- Run: #24 / `51535816736`
- Job: `159272696937`
- Commit: `1826c60ab5dd551c49a78b2cf0e50ee7021f3c92`
- Conclusion: **failure in production delivery assertions**, not emulator startup.
- Artifact: `17746994177`, 48,291 bytes
- Artifact SHA-256: `9bde11511400da2c7fe5ab3222770f2961bd8d53ceeec3cfdbfd071f97289752`
- Companion Build #4520: **success**, all 10 jobs completed successfully.

## Infrastructure and Gate0

1. Both independent cold-boot API 30 AVDs created and booted.
2. ADB root/reconnect and Wi-Fi-only preparation completed.
3. Same-run Gate0 direct guest-to-guest UDP topology smoke passed.
4. All workflow steps, including diagnostic artifact upload and cleanup, reached terminal state.

## Production socket and listener evidence

Receiver:
- UDP listener `:::8888`, bound/open/current on Wi-Fi Network 101, wlan0 `10.0.2.17/24`.
- Listener flag true; dispatch context current; PathVersion current; resource owner active.
- Runtime listener count 1; registry listener count 1.
- Listener thread alive, state RUNNABLE, stack blocked in `DatagramSocket.receive()` from `TrackingService.startRescueListener`.
- Expected and actual socket path fingerprints match exactly.
- Partial fragment cache count 0.
- No matching Inbox row.

Sender:
- UDP ACK ingress `:::8887`, bound/open/current on Wi-Fi Network 100, wlan0 `10.0.2.16/24`.
- Socket/path/resource-owner/route-binding diagnostics all current.
- Target endpoint `10.0.2.17:8888`, one dispatch route.
- Target fragment count 9; durable ACK bitmap `000000000`; six attempts.

## Crucial new narrowing

The Receiver's production listener was not stopped, stale, replaced, or obviously blocked on application work: its sole listener thread was alive and waiting in the socket receive call, with matching current lease/path diagnostics. Yet the listener-side fragment cache remained zero and no Inbox commit was recorded.

Sender logs show route discovery did eventually verify a route to `e4_receiver` at `10.0.2.17:8888`; one send cycle reported build admission 1 / verified route 1. Other cycles still reported build admission 0 and retained the Outbox record. Thus the intermittent admission clue remains real, but it cannot alone explain the absence of any receiver-side fragment/cache evidence.

This separates the current leading possibilities:
1. Target fragments are not actually emitted on the verified send cycle (e.g. admission/dispatch race or a later send-boundary rejection).
2. Fragments leave the sender but do not reach the receiver's UDP/8888 socket, despite control-plane traffic.
3. Fragments reach the socket but are not surfaced in the receiver's captured recent logs; current instrumentation does not yet provide raw datagram receive counts/type classification.

The four directional observer counters are aggregate UDP traffic and cannot identify message-fragment datagrams. They must not be used as proof of fragment delivery.

## Next investigation — avoid another blind full rerun

1. Inspect the exact production fragment send call path and its final lease/route checks, including whether the test's verified route binding is the same binding used for each fragment.
2. Add a test-only monotonic receive counter at the actual `DatagramSocket.receive()` return boundary (before decode), plus safe metadata: source IP/port, packet length, listener role/path generation. Do not log payloads, keys, HMACs, or message bodies.
3. Add test-only sender per-fragment send results tied to the exact message ID/index, including final admission and socket send outcome. No change to retry semantics or route gates.
4. Re-run Gate1 only after those diagnostics distinguish: no send, send exception, packet absent at receiver socket, or decode/admission rejection.

## Scope

No production runtime code changed in Run24. No route/lease/ACK checks were weakened. Gate1 remains **not passed**; Gate0 and Build #4520 passed.
