# E4 Gate 1 Run #16 forensic review — 2026-12-24

## Scope

This review covers Gate 1 run `51517948372`, commit `6bfa80502adb69ddcee794e5230fb46ffba793a8`, on `integration/device-finder-mainline`. It is diagnostic evidence only. It does not authorize production runtime changes or weakening the Gate 1 protocol assertions.

## Final CI result

- Workflow conclusion: `failure`.
- Job `159214675857`: `failure`.
- Build and both independent cold-boot AVD setup steps succeeded.
- The production delivery step failed and then reached its 25-minute step timeout.
- Diagnostic artifact: `e4-gate1-dual-avd-diagnostics`, artifact ID `17742001307`, 43,664 bytes, SHA-256 `c2ddedd7ed28fa41f9bcc9cc00f9cd5aaa88927e8c4f3f78273712204b88a333`.

## Protocol failure evidence

The sender instrumentation reported:

- Expected fragment ACK bitmap `111111111`; observed `000000000`.
- Outbox target status remained `sent`; target attempt count was 6.
- Sender ACK ingress socket was present, bound, open, and reported current; path/resource/route-binding flags were also current.
- The configured destination was receiver WLAN address `10.0.2.17:8888`.

The receiver instrumentation independently failed because the expected message was not committed to its SQLite Inbox. Its production listener socket was present, bound, open, and reported current. Thus the run did not establish fragment delivery, durable Inbox commit, or authenticated final ACK.

## Network topology anomaly to investigate

The pre-test network captures show both guests had two IPv4 interfaces in the same `10.0.2.0/24` prefix:

- Sender: `wlan0=10.0.2.16`, `eth0=10.0.2.15`.
- Receiver: `wlan0=10.0.2.17`, `eth0=10.0.2.15`.

The `eth0` address `10.0.2.15` is therefore duplicated across the two guests, while the intended WLAN addresses are distinct. Receiver logs show a peer HELLO arriving from `10.0.2.15:8888` and a peer ACK sent back to that address. Sender logs also show peer-route verification against `10.0.2.15:8888`, while the test's frozen destination is `10.0.2.17:8888`.

This is a concrete address/identity inconsistency and a strong investigation lead, not yet a proven sole root cause. The captured `ip route get` results for the intended WLAN peer selected `wlan0`, but no post-failure packet counters or complete failure-time network captures were uploaded. Do not infer successful production UDP delivery from HELLO/route-verification logs.

## Failure-path timeout defect

The sender and receiver instrumentation logs both contain JUnit failures, but the shell step did not reach its normal failure-handling branch before the enclosing 25-minute timeout. Existing GNU `timeout` invocations used only the initial TERM deadline; they did not specify a kill-after deadline. A stalled ADB client can therefore keep the timeout wrapper waiting after TERM, preventing the shell from progressing to cleanup and diagnostics.

## Corrective action in the next workflow revision

Commit `6eaabe05fa7a17d51637a0c3c0326bc66b983ff3` changes the E4 workflow only:

- Add `timeout --signal=TERM --kill-after=5s` to existing bounded ADB calls.
- In receiver cleanup, issue bounded remote `am force-stop` calls before waiting for the local instrumentation client.
- Keep the 25-minute core step cap and all original production protocol assertions.

This is a failure-containment change, not a protocol fix. The next run must confirm that a failed instrumentation command reaches cleanup and uploads failure-time diagnostics promptly. The address/identity anomaly remains open for separate evidence-led investigation.

## Non-goals and guardrails

- No production runtime source changes.
- No host UDP relay, ADB port forwarding, or host bridge.
- No reduction of the 9-fragment ACK bitmap, final authenticated `chat.ack status=stored`, Outbox terminal, Inbox exact-body, or fragment-cleanup assertions.
- Gate 1 remains not passed.
