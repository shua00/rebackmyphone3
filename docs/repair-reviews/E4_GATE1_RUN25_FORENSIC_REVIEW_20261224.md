# E4 Gate1 Run25 Forensic Review — 2026-12-24

## Result

- Run: #25 / `51537907109`
- Job: `159279535845`
- Commit: `046096d6c7b64e5411d80824af5fe0b3b1bb4010`
- Conclusion: **failure in production delivery assertions**, not build or emulator startup.
- Artifact: `17748916958`, 48,027 bytes
- Artifact SHA-256: `266d91eff7b0e0c420febfb4fa9de077612cd7a549ceabb42951aa068c7b8866`
- Companion Build #4521: **success**, all 10 jobs completed successfully.

## Infrastructure and Gate0

1. Both independent cold-boot API 30 AVDs booted.
2. ADB root/reconnect and Wi-Fi-only preparation completed.
3. Same-run Gate0 direct guest-to-guest UDP topology smoke passed.
4. Diagnostic artifact upload and cleanup completed.

## Production evidence

Receiver:
- UDP listener `:::8888`, bound/open/current on Wi-Fi Network 100, wlan0 `10.0.2.17/24`.
- Listener flag true; dispatch context, PathVersion and resource owner current.
- Listener thread alive/RUNNABLE and blocked in `DatagramSocket.receive()`.
- Runtime and registry listener counts both 1.
- Partial fragment cache count 0; no matching SQLite Inbox row.
- Authenticated control traffic was received: `peer.hello RX` from sender `10.0.2.16:8887`; receiver emitted `peer.ack TX` to that endpoint.

Sender:
- ACK ingress `:::8887`, bound/open/current on Wi-Fi Network 100, wlan0 `10.0.2.16/24`.
- Dispatch socket/path/resource-owner/route-binding diagnostics current.
- Frozen target `10.0.2.17:8888`, one dispatch route, nine target fragments, six attempts.
- Durable ACK bitmap remained `000000000`; no authenticated stored ACK.

## Instrumentation defect found

The newly added boundary diagnostics in commit `046096d` used `FileLogger.logD()`. The implementation of `logD` writes to Android logcat only; it deliberately does **not** enter FileLogger's memory snapshot or persisted `device_log.txt`. The Gate1 artifact's role diagnostics are collected from the FileLogger snapshot, and the workflow did not preserve the relevant app logcat stream. Therefore neither `E4_DIAG primary UDP receive` nor `E4_DIAG fragment dispatch` appears in the artifact.

This is a **diagnostic capture defect**, not evidence that those boundaries were never reached. Run25 consequently does not resolve whether fragment dispatch occurred or whether a fragment returned from the receiver socket.

## Follow-up

Commit `31842e4abb71810b8a5e76f2c459226a6bbdb98c` changes only the two Debug-gated boundary traces from logcat-only `logD` to the existing FileLogger snapshot/file path. The messages still contain metadata only (message ID/index, source or target endpoint, byte length, path fingerprint and generation); no payload or authentication material is logged. Release builds remain unaffected because both call sites are guarded by `BuildConfig.DEBUG`.

The next Gate1 run must verify that these traces are actually present, then correlate:
1. sender per-fragment dispatch accepted/rejected results;
2. receiver raw UDP receive source/port/length;
3. receiver fragment cache and Inbox state;
4. sender durable ACK bitmap and final authenticated `chat.ack status=stored`.

## Scope

No production release behavior, protocol semantics, route selection, lease checks, retry policy or ACK gates were changed. Gate1 remains **not passed**. Gate0 and Build #4521 passed.
