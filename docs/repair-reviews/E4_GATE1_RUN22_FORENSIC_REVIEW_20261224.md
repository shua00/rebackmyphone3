# E4 Gate 1 Run 22 Forensic Review — 2026-12-24

## Result

- Run: #22, ID `51532854834`
- Branch: `integration/device-finder-mainline`
- Commit: `68413656908ec3401d53a59757e0ef459ee5e697`
- Conclusion: `failure`
- Job: `159263061121`; build and both cold-boot AVDs completed.
- Artifact: `17747005033`, 6,825 bytes, SHA-256 `12e77cf7f10b06707e6e8a92de6ab7fb53de0873d48afe11be57dd9ad7fdae6e`.

## Evidence

- Both AVDs booted successfully; Sender Wi-Fi IP `10.0.2.17`, Receiver Wi-Fi IP `10.0.2.16`.
- The workflow failed immediately at the privileged topology-isolation stage. The runner log reports `adb: unable to connect for root: closed`.
- The script invoked `adb root` and expected the same command to return successfully before calling `wait-for-device`. Since `adb root` restarts adbd, a transient client-channel close can make that command return nonzero even while the guest is restarting. Under shell `-e`, the workflow exited before reconnection could be checked.
- No instrumentation APK install, Gate0 preflight, production listener role, Sender role, packet counter setup, or production delivery assertion ran.
- Artifact contains only the two emulator startup logs. There is no packet-counter or protocol evidence.

## Classification

This is a workflow/ADB lifecycle failure, not a Gate1 production delivery result and not evidence of an AVD network failure. Run22 provides no new evidence about the production UDP path.

## Corrective change

Commit `26ec25b687269786a4a2b24c07c9819b1ecd6ac8` changes the root transition to:
1. Treat a nonzero `adb root` client result as a possible daemon-restart disconnect, not immediate fatal proof.
2. Wait for device with a hard 60-second bound.
3. Verify `id -u == 0` before changing interfaces or installing packet observers.
4. Fail explicitly with device/build diagnostics if reconnection or root privilege is not achieved.

No production runtime code was changed. No host UDP relay or ADB port forwarding was introduced.

## Next

Run the corrected workflow once. If root transition succeeds, inspect the four independent RETURN-only packet counters. If root is unavailable, stop relying on guest iptables and redesign the observer using an unprivileged, non-invasive mechanism rather than weakening the production test topology.
