# E4 Gate1 Run28 Forensic Review — 2026-12-24

## Result

- Run: #28 / `51541343605`
- Job: `159290768248`
- Commit: `b669424e7a97376c0bcaf240843184306d079f50`
- Conclusion: **failed in the test harness before Gate0 and before production roles**.
- Artifact: `17749981390`, 38,138 bytes
- Artifact SHA-256: `bc05522eec6f7180a31f5e18bf59d44f0900a21cf38ab4088427808f2322b56f`
- Companion Build #4523 (`b5451939392bd6faa90bb5fadd2d86123896a1b9)): **success**, all 10 jobs passed.

## What the evidence proves

1. Both independent API 30 AVDs booted and obtained distinct WLAN addresses:
   - Sender `emulator-5554`: `10.0.2.16/24`
   - Receiver `emulator-5556`: `10.0.2.17/24`
2. Wi-Fi-only isolation ran on both guests. Captured link state shows `wlan0` UP and `eth0` DOWN on both. The inactive `eth0` still retains the emulator's duplicate `10.0.2.15/24` address, but it is not administratively UP.
3. The workflow then ran an unmarked root-shell query:
   `ip route get <peer> from <own-wlan-ip>`.
   - Sender query returned `RTNETLINK answers: Network is unreachable`.
   - Receiver query returned a route through `wlan0`.
   - Sender policy rules include a final `32000: from all unreachable` rule. The diagnostic query does not reproduce the app's `Network.bindSocket()` network selection/marking.
4. The shell command substitution propagated the sender query's nonzero exit under `set -euo pipefail`, terminating the step (exit code 2). The Gate0 receiver/sender instrumentation was never started; no Gate1 production instrumentation logs exist in this artifact.

## Interpretation

This is a **test-harness false-negative precondition**, not evidence of a production UDP delivery failure. The result does not establish whether the production fragment path works or fails. In particular, Run28 provides no sender fragment dispatch, receiver raw UDP receive, Inbox, ACK bitmap, or stored-ACK evidence.

The Wi-Fi topology itself is not disproven by the unmarked route query. Gate0's actual bidirectional guest-to-guest UDP exchange, using the app's Wi-Fi Network binding, remains the authoritative path proof.

## Corrective action

Commit `e9f557cd7ce68e9c353ebcd6650425549c47eb84` on `integration/device-finder-mainline` changes the unmarked route query to diagnostic-only output and tolerates its nonzero status. It does not remove the actual Gate0 bidirectional UDP assertion, and it does not change production runtime code.

## Scope and status

- No production runtime, retry, route-selection, listener-lease, protocol, or ACK semantics changed.
- Run28 is **not a Gate0 pass and not a Gate1 result**; it stopped before either protocol test.
- Build #4523 passed all 10 jobs.
- Follow-up Gate1 Run #29 (`51543211805`) was queued at the time this review was written. Its terminal status and artifact must be inspected before drawing further conclusions.
