# E3 Two-Service Long-Message ACK / Outbox Acceptance Review — 2026-12-24

## Scope

Close the remaining automated E3 gap identified in the production-authoritative governance records: long-message delivery across two independent `TrackingService` instances and independent SQLite ledgers, including fragment-window continuation, durable receiver Inbox commit, final authenticated `chat.ack`, and sender Outbox terminal state.

This is integration evidence on `integration/device-finder-mainline` only. It does not authorize production promotion.

## Test implementation

Added `twoIndependentServicesCompleteLongFragmentOutboxAckAndInboxSession` to:

- `app/src/test/java/com/example/devicefinder/TrackingServiceTwoInstanceUdpSessionIntegrationTest.java`

The test reuses the existing two-Service harness, which creates:

- Sender Service identity `two-service-sender` with its own prefixed SQLite database.
- Receiver Service identity `two-service-receiver` with a different prefixed SQLite database.
- A real receiver-side production primary UDP listener on port 8888.
- A sender-side test-owned UDP socket on port 8887 registered to the sender Service's current PathVersion / Listener Lease and used as the reverse ACK ingress.

The new test sends a 2,700-byte body (9 fragments) through the sender's actual `sendLocalUdpMessage(String,String)` Service entry. The receiver's production listener receives the fragment datagrams, persists fragments and Inbox state, and emits fragment ACKs over UDP. The sender test-owned ingress socket receives those ACK datagrams and forwards them into the same production authenticated `handleSecondaryLanRealtimePacket` handler. The durable ACK bitmap drives the continuation beyond the first 8-fragment window. The receiver's final authenticated `chat.ack` is then processed by the sender Service and must complete its independent Outbox target.

Assertions cover:

- Distinct sender/receiver SQLite database paths.
- 9 unique durable fragment ACK indexes and the complete `111111111` sender bitmap.
- Exact reassembled body in the receiver's own Inbox.
- Receiver partial fragment session cleanup after Inbox commit.
- Final `chat.ack` with `status=stored`.
- Sender target ACK and Outbox terminal state only after the final authenticated ACK.

## Verification

- Branch: `integration/device-finder-mainline`
- Code/test commit: `de7601b316b7aeca55e7b691ca669e2bb9a1594e`
- GitHub Actions run: [#4435](https://github.com/shua00/rebackmyphone3/actions/runs/51430566471)
- Result: 8/8 jobs completed successfully.
- Android `testDebugUnitTest` succeeded; Debug and Slim Release APK builds both reported `BUILD SUCCESSFUL`.
- Windows and Ubuntu Rescue2 reference-model, three-node simulator, Windows socket-binding, and Python validation jobs all succeeded.
- APK artifact: `17702059687`, `app-diagnostic-and-slim-apks`, 858,826 bytes, SHA-256 `4a85b938d7e62bede015c2063b04845a824d6d25cc625a0c33a561eba9c4598a`.

## Evidence limits

- Both Service instances and both independent SQLite ledgers run in one Robolectric/JVM test process. This is not independent OS-process E4.
- Receiver ingress uses the actual Service-owned primary UDP listener. Sender ACK ingress uses a test-owned bound UDP socket and explicitly forwards received datagrams into the production authenticated packet handler; it does not prove the sender's independently running OS listener thread receives the ACK.
- UDP runs on the CI host's local LAN interface/loopback-capable test network, not a physical Wi-Fi LAN, hotspot, VPN, STA+AP, or OEM radio environment.
- No ZTE/Note8/Redmi device test, Doze/process-kill/reboot test, CPU measurement, disk-I/O measurement, or energy measurement is included.
- This closes the automated dual-Service / independent-SQLite long-message E3 gap only within the stated Robolectric boundary. E4 independent process and E5/E6 real-device matrix remain pending.

## Branch and promotion boundary

- No production branch commit, merge, PR, APK installation, or deployment was made.
- The authoritative production branch `feature/lan-p2p-v2-only` remains at the previously recorded baseline `dff559b8f63446e6ab8a90b5058cf5771dd0d120`.
- This review is integration evidence only. E4/E5 acceptance and explicit user authorization remain required before production promotion.
