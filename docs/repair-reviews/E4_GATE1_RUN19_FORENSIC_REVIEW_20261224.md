# E4 Gate 1 Run 19 Forensic Review — 2026-12-24

## Verdict

Run 19 is a completed **failure**, not a Gate 1 pass. The workflow and cleanup changes in this run behaved as intended: both AVDs booted, both Gate 0 guest-to-guest UDP smoke roles passed, the production-delivery step terminated, and diagnostics uploaded successfully. No production runtime source was changed by the Run 19 workflow patch.

- Workflow run: https://github.com/shua00/rebackmyphone3/actions/runs/51528080272
- Run ID: `51528080272`; job ID: `159247538717`
- Branch: `integration/device-finder-mainline`
- Tested commit: `a70a2ba1bed42b630fc016081325e5551d04ecbe`
- Conclusion: `failure`
- Artifact: `e4-gate1-dual-avd-diagnostics.zip`, ID `17745195484`, 44,951 bytes
- Artifact SHA-256: `b52a8b77ef741ae6439cb4a36433016b0c39039c116125b0b88ec22a4e038279`

## What Run 19 proves

1. Both independent AVDs cold-booted and the Android instrumentation APKs built successfully.
2. The receiver and sender roles each passed `E4DualAvdUdpTopologySmokeTest#directGuestToGuestUdpEcho`. This is Gate 0 only: it proves direct guest-to-guest UDP on the selected Wi-Fi path, not the production chat protocol.
3. The workflow disabled guest `eth0` for this Gate 1 attempt and checked the peer route selected `wlan0`. The captured snapshots show:
   - Sender Wi-Fi: `10.0.2.16/24`
   - Receiver Wi-Fi: `10.0.2.17/24`
   - Both peer route lookups selected `wlan0`.
   - The cellular/eth0 network remains visible in Android connectivity diagnostics even though the workflow disabled the guest interface; do not describe the entire Android network stack as Wi-Fi-only.
4. The receiver production listener remained bound/open/current on `:::8888`, associated with Android Wi-Fi Network 100.
5. The sender ACK ingress remained bound/open/current on `:::8887`; its dispatch context, PathVersion, resource owner, and registered route binding all remained current. No ACK ingress failure was reported.

## Production delivery failure

The sender failed the first message, `e4-gate1-g1-51528080272-1-a`:

- Payload: 2,700 bytes; expected 9 fragments.
- Durable ACK bitmap: `000000000`, expected `111111111`.
- Target status: `sent`; attempt count: 6.
- Last attempted and last successfully-sent endpoint recorded by Outbox: `10.0.2.17:8888`.
- The receiver did not find the message in its own SQLite Inbox.
- The receiver did not report a durable fragment ACK, Inbox commit, or final authenticated `chat.ack status=stored`.

The receiver's recent logs do show authenticated peer-discovery traffic from the sender at `10.0.2.16:8887`, and the receiver sent peer.ack responses to that endpoint. This is useful evidence that the production listener can receive and respond to control traffic on the selected Wi-Fi path. It does **not** establish that the chat.fragment datagrams arrived or passed production ingress validation.

The sender log shows an initial period with one route candidate but zero build-admitted/verified routes, followed later by one build-admitted and verified route. Nevertheless, no fragment ACK bits became durable. The ACK socket remained healthy, so the current evidence does not point to a closed/stale ACK listener.

## What is not proven

- The sender's persisted `last_sent_endpoint` proves the local UDP send call returned successfully; it does not prove the receiver kernel or application accepted the datagrams.
- The post-failure UDP counters have no synchronized pre-send baseline, so they cannot identify which incoming datagrams were chat fragments.
- The receiver logs have no fragment-ingress/fragment-commit evidence. The present instrumentation cannot distinguish (a) fragment packets not reaching the guest, (b) packets reaching the socket but failing the authenticated envelope/target/ingress checks, or (c) packets accepted but failing downstream processing before durable fragment storage.
- The remaining eth0/cellular NetworkAgent diagnostics mean this run is not sufficient to conclude that every non-Wi-Fi route influence has been eliminated.
- Do not change production runtime code based only on these correlations.

## Workflow efficiency and cleanup

The failure path now completed and uploaded the artifact without the prolonged cleanup stall observed in Run 18. The 25-minute core-step timeout did not cause this run's duration; the test failed on its own assertions and the workflow exited normally. Avoid changing timeout values as a substitute for protocol diagnosis.

## Next investigation — debug-only evidence, no production runtime changes

1. Extend the debug-only E4 harness to capture receiver UDP receive counters and the port-8888 socket state immediately before the sender starts, then sample them during/after the sender's bounded send window. Record timestamps and deltas in the artifact.
2. Add a debug-only packet/ingress evidence strategy that can distinguish fragment arrival from peer-discovery traffic without replacing the production receive path or binding a competing socket to port 8888.
3. Capture the exact sender dispatch count and endpoint for each of the nine fragments, alongside the receiver's observed counter delta.
4. Only after the evidence separates network delivery from production ingress rejection should a narrowly scoped production fix be considered and tested.

## Governance

All work remains on `integration/device-finder-mainline`. Do not merge into `feature/lan-p2p-v2-only`. Keep Gate 0 and Gate 1 results distinct. Gate 1 remains blocked until both messages satisfy the full sender Outbox, nine-fragment durable ACK bitmap, receiver SQLite Inbox exact-body, fragment-cache cleanup, and final authenticated stored-ACK assertions.
