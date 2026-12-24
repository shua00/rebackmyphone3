# E4 Dual-AVD Gate 0 — Direct Wi-Fi UDP Topology Acceptance

**Review date:** 2026-12-24  
**Branch:** `integration/device-finder-mainline`  
**Accepted commit:** `4783cf62d340edbb31540ea2dba58c87c43b4088`  
**Production branch:** `feature/lan-p2p-v2-only` (unchanged)  
**Decision:** <b>ACCEPTED</b> for direct bidirectional UDP unicast between two independently booted Android Emulator guests over their virtual Wi-Fi networks.

## 1. CI acceptance

- Workflow: [Build APK — Run #4508](https://github.com/shua00/rebackmyphone3/actions/runs/51499577954)
- Run ID: `51499577954`
- Head SHA: `4783cf62d340edbb31540ea2dba58c87c43b4088`
- Result: **10/10 jobs successful**.
- The dual-AVD job completed successfully, as did the existing Android API 30 process/SQLite instrumentation job, JVM test/APK build, Python, Windows Socket Binding, Ubuntu/Windows three-node simulator, and Ubuntu/Windows Rescue2 reference-model jobs.

## 2. Topology observed

- Android Emulator version: **37.3** (the job enforces >=36.5).
- Two separately created AVDs: `e4_sender` and `e4_receiver`.
- Separate emulator instances: ADB serials `emulator-5554` and `emulator-5556`.
- Both were cold-booted with snapshots disabled and wipe-data enabled.
- Both reported Wi-Fi connected to `AndroidWifi`, BSSID `02:15:b2:00:00:01`.
- Sender wlan0: `10.0.2.17`; receiver wlan0: `10.0.2.16`.
- Distinct Wi-Fi MACs were observed: sender `02:15:b4:00:00:00`; receiver `02:15:b2:00:00:00`.
- The guest routing tables contain both `eth0` and `wlan0` routes in `10.0.2.0/24`. This duplicate-subnet condition is important: merely targeting a wlan0 IP does not prove the kernel selected wlan0.

## 3. Final socket-binding and UDP evidence

The accepted instrumentation uses Android's `ConnectivityManager` to find a `Network` whose capabilities include `TRANSPORT_WIFI`, then calls `Network.bindSocket(DatagramSocket)` before binding each socket to its wlan0 local address. No root access, host UDP relay, ADB port forwarding, Messenger packet bridge, or production runtime modification is used.

Run #4508 log evidence:

- Receiver bound its UDP socket to wlan0 address `10.0.2.16:18888`, using Android Wi-Fi Network handle `100`.
- Receiver emitted `READY` for nonce `e4-gate0-51499577954-1`.
- Sender bound its UDP socket to wlan0 address `10.0.2.17`, using Android Wi-Fi Network handle `101`.
- Sender sent the nonce-tagged UDP datagram to `10.0.2.16:18888`.
- Receiver logged `RECEIVED_AND_ECHOED`, reporting sender address `10.0.2.17` and ephemeral source port `44906`.
- Sender logged `SENDER_ECHO_OK`, reporting local sender `10.0.2.17` and echo source receiver `10.0.2.16:18888`.
- Both sender-role and receiver-role instrumentation invocations reported `OK (1 test)`.

This proves that the two independent AVD guests can exchange direct UDP unicast over their Android Wi-Fi Networks, with the packet source and echo source matching their respective wlan0 addresses.

## 4. Changes included in the accepted implementation

- `app/src/androidTest/java/com/example/devicefinder/E4DualAvdUdpTopologySmokeTest.java`: role-specific receiver/sender smoke test; binds each DatagramSocket to the Android Wi-Fi Network and the corresponding wlan0 address; validates peer source address and echo response.
- `.github/workflows/build.yml`: dual-AVD API 30 job; installs Emulator 36.5+ and headless host libraries; creates two distinct cold-boot AVDs; installs app/test APKs on both; starts receiver instrumentation, then sender instrumentation; bounds startup and job duration; captures per-device diagnostics on failure; always shuts down both emulators.
- No production Java runtime class or production manifest changes were made for Gate 0.

## 5. Build artifact

- Artifact: `app-diagnostic-and-slim-apks`
- Artifact ID: `17732677037`
- ZIP size: `870,545` bytes
- SHA-256: `d0b06750f6dcc30f689bb66c52c46230d5800f9eb0b778e1ea4afdfc68b345f2`
- Expires: 2027-03-24

## 6. Earlier failed attempts and what they established

- Initial dual-AVD run failed before boot because the headless QEMU binary lacked `libpulse.so.0`; the workflow now installs `libpulse0` and related host libraries.
- First UDP attempt confirmed distinct wlan0 IPs but timed out because the guest routing tables also contained eth0 in the same /24. It established that distinct wlan0 addresses alone are insufficient evidence of interface selection.
- A subsequent attempt to add explicit /32 routes using root failed with `RTNETLINK answers: Network is unreachable`; this route-mutation approach was discarded.
- The accepted approach uses Android's public `Network.bindSocket` API to bind each test socket to the connected Wi-Fi Network, then binds the socket to that guest's wlan0 address. Run #4508 passed end-to-end.
- Some intermediate workflow runs also had a transient timeout in the existing Robolectric `TrackingServiceLanFallbackIntegrationTest`; the complete accepted Run #4508 reran all 602 JVM tests successfully. No production patch was made for that transient failure in this Gate 0 batch.

## 7. Evidence boundaries

Gate 0 proves **direct UDP unicast between two independent Android Emulator guests over their virtual Wi-Fi Networks**. It does not prove:

- Device Finder production Outbox/fragment/ACK/Inbox protocol delivery.
- UDP/8888 production listener behavior or authenticated `chat.ack`.
- Broadcast or multicast discovery.
- 2700-byte fragmented long-message delivery.
- Physical-device Wi-Fi, hotspot, STA+AP, VPN, roaming, or OEM-specific behavior.
- Internet-free behavior on physical routers or mixed physical/emulator networks.

The Gate 0 receiver uses a dedicated test-only UDP port `18888`; it is not the production listener on UDP/8888.

## 8. Next stage

Proceed to Gate 1 only: role-specific instrumentation on the two AVDs exercising the actual Device Finder sender Outbox, production UDP/8888 receiver listener, fragment ACK ingress, durable Inbox commit, and authenticated final `chat.ack`. Preserve the same Wi-Fi Network binding discipline. Gate 1 must have its own acceptance record and must not be conflated with this topology smoke result.
