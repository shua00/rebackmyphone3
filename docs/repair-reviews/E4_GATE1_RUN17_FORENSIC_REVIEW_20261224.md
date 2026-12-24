# E4 Gate 1 Run #17 forensic review — 2026-12-24

## Scope and result

- Run: `51522446696` (#17)
- Workflow head SHA: `6eaabe05fa7a17d51637a0c3c0326bc66b983ff3`
- Conclusion: `failure`
- Job: `159229237412`
- Core dual-AVD step concluded in approximately 3 minutes, not by the 25-minute timeout.
- Diagnostic artifact: `17742995156`, 6,724 bytes, SHA-256 `cda949118728999580159e4c8a9ba57182f43cad7c99d590378c152b0927152f`.

## What improved

The bounded ADB commands now use GNU timeout with `--kill-after=5s`. The workflow exited promptly and uploaded its diagnostics. This is evidence that failure containment improved. It is not evidence of production protocol delivery.

## P0: checkout did not match the workflow head SHA

The run metadata identifies head SHA `6eaabe05...`, but the checkout log shows the workflow checked out branch `integration/device-finder-mainline` and actually built commit `bb1227d7be1dad45d72c61a21901a3f595aec268`.

A docs-only commit advanced the branch between run creation and checkout. Therefore the run's declared head SHA and checked-out source were different. This breaks reproducibility and invalidates any claim that #17 tested exactly its declared workflow commit.

Correction committed as `86c888fdbfa7165841c72f053233a8a50e8a26ef`: checkout now uses `${{ github.sha }}`, pinning source to the triggering commit.

## P0: two AVD guests received the same WLAN IPv4 address

The workflow printed:

- Sender `emulator-5554 wlan0=10.0.2.16`
- Receiver `emulator-5556 wlan0=10.0.2.16`

The script correctly rejected this duplicate before installing/running the production instrumentation. Consequently, #17 did not exercise UDP/8888, ACK/8887, Outbox, fragment receive, or Inbox. It is a topology-preflight failure, not a production protocol failure.

The existing run uploaded only emulator and instrumentation logs (6,724 bytes); it did not preserve the full guest network state at the duplicate-IP rejection point.

Correction committed in the same workflow revision `86c888f...`: on duplicate WLAN address, collect each guest's IPv4 interfaces, routes, Wi-Fi status, and ConnectivityManager state into artifact-matched network files before failing.

## Investigation boundary

The prior #16 address observation (`eth0=10.0.2.15` on both guests) and #17 duplicate WLAN address (`10.0.2.16` on both guests) are consistent with both standard Android Emulator instances using the same per-instance NAT address plan. This is a topology limitation to verify from complete diagnostics; it is not proof of a broken Android LAN P2P implementation.

Do not proceed by simply selecting `eth0` or rewriting peer IPs. Gate 1 requires two independently addressable guest endpoints and genuine guest-to-guest UDP, with no host relay, adb forwarding, or host bridge. The network substrate must first be demonstrated.

## Guardrails

- No production runtime source was changed.
- The Gate 1 assertions remain unchanged.
- #17 is not a Gate 1 pass and does not provide a valid production-delivery failure result.
- The next decision must be based on complete duplicate-IP diagnostics and an explicit guest-network topology proof, not guessed address substitutions.
