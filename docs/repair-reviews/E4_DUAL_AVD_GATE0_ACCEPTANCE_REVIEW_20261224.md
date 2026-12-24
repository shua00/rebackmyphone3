# E4 Dual-AVD Gate 0 — Direct Wi-Fi UDP Topology Acceptance

**Review date:** 2026-12-24  
**Branch:** `integration/device-finder-mainline`  
**Accepted implementation commit:** `a24d56be6d7ba0e6b84a1c41a928e8ae66a98f4b`  
**Production branch:** `feature/lan-p2p-v2-only` (unchanged)  
**Decision:** <b>ACCEPTED</b> for direct bidirectional UDP unicast between two independently booted Android Emulator guests over their virtual Wi-Fi networks.

## 1. CI acceptance

Primary final acceptance: [Build APK — Run #4509](https://github.com/shua00/rebackmyphone3/actions/runs/51500629791)

- Run ID: `51500629791`
- Head SHA: `a24d56be6d7ba0e6b84a1c41a928e8ae66a98f4b`
- Final run attempt: **3**
- Final result: **10/10 jobs successful** after retrying failed jobs; every job is terminal.
- The dual-AVD Gate 0 job passed on the initial #4509 attempt and remained successful through the final run. The build job passed on the final retry.
- Corroborating earlier pass: [Run #4508](https://github.com/shua00/rebackmyphone3/actions/runs/51499577954), also 10/10 jobs successful with the one-shot UDP echo before bounded retries were added.
- The accepted run includes the existing Android API 30 process/SQLite instrumentation, JVM tests/APK build, Python, Windows Socket Binding, Ubuntu/Windows three-node simulator, and Ubuntu/Windows Rescue2 reference-model jobs.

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

Run #4509, final workflow attempt 3, log evidence:

- Receiver bound its UDP socket to wlan0 address `10.0.2.17:18888`, using its local Android Wi-Fi Network handle `100`.
- Receiver emitted `READY` for nonce `e4-gate0-51500629791-1`.
- Sender bound its UDP socket to wlan0 address `10.0.2.16`, using its local Android Wi-Fi Network handle `100`. Network handles are scoped to each Android guest and are not cross-device identifiers.
- Sender sent the nonce-tagged UDP datagram to `10.0.2.17:18888`; the bounded probe retried once after the first 500 ms receive window elapsed.
- Receiver logged `RECEIVED_AND_ECHOED`, reporting sender address `10.0.2.16` and ephemeral source port `50241`, then received the explicit `RECEIVER_DONE` completion packet.
- Sender logged `SENDER_ECHO_OK attempts=2`, reporting local sender `10.0.2.16` and echo source receiver `10.0.2.17:18888`.
- Both sender-role and receiver-role instrumentation invocations reported `OK (1 test)`.

This proves that the two independent AVD guests can exchange direct UDP unicast over their Android Wi-Fi Networks, with the packet source and echo source matching their respective wlan0 addresses.

## 4. Changes included in the accepted implementation

- `app/src/androidTest/java/com/example/devicefinder/E4DualAvdUdpTopologySmokeTest.java`: role-specific receiver/sender smoke test; binds each DatagramSocket to the Android Wi-Fi Network and corresponding wlan0 address; sender retries bounded UDP probes (500 ms receive windows, 10 s total deadline), and receiver stays open until an explicit DONE packet after echo.
- `.github/workflows/build.yml`: dual-AVD API 30 job; installs Emulator 36.5+ and headless host libraries; creates two distinct cold-boot AVDs; installs app/test APKs on both; starts receiver instrumentation, then sender instrumentation; bounds startup and job duration; captures per-device diagnostics on failure; always shuts down both emulators.
- No production Java runtime class or production manifest changes were made for Gate 0.

## 5. Build artifact

- Artifact: `app-diagnostic-and-slim-apks`
- Artifact ID: `17732573878`
- ZIP size: `870,368` bytes
- SHA-256: `c03a510cde10773061e17f21da9e2e342816c5f22d824e997c8579d4c82ba7d4`
- Expires: 2027-03-24
- Expires: 2027-03-24

## 6. Earlier failed attempts and what they established

- Initial dual-AVD run failed before boot because the headless QEMU binary lacked `libpulse.so.0`; the workflow now installs `libpulse0` and related host libraries.
- First UDP attempt confirmed distinct wlan0 IPs but timed out because the guest routing tables also contained eth0 in the same /24. It established that distinct wlan0 addresses alone are insufficient evidence of interface selection.
- A subsequent attempt to add explicit /32 routes using root failed with `RTNETLINK answers: Network is unreachable`; this route-mutation approach was discarded.
- The accepted approach uses Android's public `Network.bindSocket` API to bind each test socket to the connected Wi-Fi Network, then binds the socket to that guest's wlan0 address. A single-datagram test remained timing-sensitive; the final test now retries at bounded intervals and keeps the receiver open until an explicit DONE handshake. Both #4508 and #4509 passed end-to-end; #4509 logs show the first probe timeout followed by a successful second attempt and receiver completion.
- The existing Robolectric `TrackingServiceLanFallbackIntegrationTest` had intermittent `SocketTimeoutException` failures in intermediate #4507/#4509 build attempts. The final #4509 attempt 3 build completed successfully with all 602 JVM tests. An additional build retry briefly failed to fetch the Robolectric `android-all-instrumented` Maven artifact; that external dependency-fetch failure was also cleared by the final successful attempt. These are recorded as separate test-infrastructure/flakiness observations; no production patch was made for them in this Gate 0 batch.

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
