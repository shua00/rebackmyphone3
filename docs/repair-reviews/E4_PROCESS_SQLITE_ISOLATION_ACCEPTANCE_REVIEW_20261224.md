# E4 Process and SQLite Isolation — Acceptance Review

**Review date:** 2026-12-24  
**Scope:** E4 first substage only — prove that two Debug-only `TrackingService` instances run in distinct Android Linux processes and own independent SQLite databases.  
**Status:** ACCEPTED for this substage; full E4 message-delivery acceptance remains open.

## 1. Baseline and change boundary

- Repository: `shua00/rebackmyphone3`
- Working branch: `integration/device-finder-mainline`
- Initial Debug harness commit: `3b75bf26f3341381c182aa75fc18795c7403dd56`
- UDP test packet-correlation commit: `90b3b7e0f1a4f80395940c20c4603c1ca1599888`
- CI/KVM environment correction commit: `d99f541ed485abb068669fe26927494801549588`
- Acceptance CI: [Run #4441](https://github.com/shua00/rebackmyphone3/actions/runs/51460964089)
- Production branch: `feature/lan-p2p-v2-only`, verified unchanged at `dff559b8f63446e6ab8a90b5058cf5771dd0d120`.

No production runtime class was modified. The production and release manifests were not changed. E4 test services and their process declarations are Debug-source-set only.

## 2. Implementation under review

The Debug-only harness adds:

- `E4ProcessProbeService`, a Debug subclass of `TrackingService` that exposes a private Messenger probe for PID and database facts.
- `E4LocalProcessService` and `E4RemoteProcessService`, declared in `app/src/debug/AndroidManifest.xml` with distinct private process names (`:e4_local` and `:e4_remote`).
- A Debug-only `ContextWrapper` that prefixes the database name for each service before calling `TrackingService.onCreate()`. It redirects database path/open/delete operations without changing production store code.
- `E4IndependentProcessIsolationTest`, an Android Instrumentation test that binds both services and checks their process and database isolation.
- Instrumentation runner and test dependencies in `app/build.gradle`, plus an emulator-backed CI job.

The probe uses the existing `lan_meta(key,value)` table for a small durable marker. It does not create a new production protocol or production service API.

## 3. Acceptance evidence

Run #4441 completed with **9/9 jobs successful**:

- Android E4 Debug process and SQLite isolation
- Android build and APK artifact upload
- Python communication-service validation
- Windows Socket Binding validation
- Three-node simulator on Ubuntu and Windows
- Rescue2 diagnostic reference model on Ubuntu and Windows
- Android change detection

The Android job ran on API 30. The hosted Ubuntu runner initially lacked KVM access for its user. The workflow now applies the Android Emulator Runner's documented KVM udev permission rule before starting the emulator. The accepted run logged:

- `disable Linux hardware acceleration: false`
- Emulator boot completed in approximately 25 seconds
- `Starting 1 tests on emulator-5554`
- `:app:connectedDebugAndroidTest` completed with `BUILD SUCCESSFUL`

The Android job had non-fatal DDMLIB/emulator-console warnings, but the instrumentation task completed successfully and the job concluded success.

### Assertions exercised

The single instrumentation test, `servicesRunInDifferentProcessesWithIndependentSqliteLedgers`, verifies:

1. Both Debug services bind and respond through Messenger.
2. Their `Process.myPid()` values differ.
3. Their opened SQLite database paths differ.
4. A marker written and committed in the local service database is absent from the remote service database.
5. The marker remains present and readable in the local service database.

This is evidence of two distinct Linux processes and isolated SQLite ledgers on the same Android emulator.

### Build artifact

- Artifact: `app-diagnostic-and-slim-apks`
- Artifact ID: `17715124382`
- ZIP size: `860,908` bytes
- ZIP SHA-256: `91f2b91163ce319e76e0c1ab874e2438177965a2d418bc8fe364308036af3297`

## 4. Evidence boundaries

This acceptance does **not** establish:

- Cross-process LAN P2P message transmission.
- Long-message fragmentation/reassembly between the two processes.
- Production fragment ACK bitmap progression or final authenticated `chat.ack` across process boundaries.
- Real Wi-Fi, hotspot, STA+AP, VPN, roaming, or physical-device behavior.
- Two separate Android devices or two separate emulator instances.

The test proves process separation and database isolation only. It does not prove E4 end-to-end message delivery.

## 5. Next required substage

Proceed to **E4-B: real cross-process long-message delivery** using the Debug-only Messenger harness and production send/receive/ACK gates. The next test must prove, across the two Linux processes:

1. Sender Service creates a durable Outbox entry through the production entry point.
2. Receiver Service accepts actual UDP fragments through its production listener/ingress path.
3. Receiver persists the complete body in its own SQLite Inbox before final ACK.
4. Sender persists all fragment ACKs and the final authenticated `chat.ack` in its own SQLite Outbox.
5. Partial fragment state is cleaned after durable Inbox commit.
6. Test evidence remains explicitly scoped to same-emulator, separate-process execution until real-device networking is separately exercised.

Do not add production runtime-class changes for this stage. If the Debug-only harness cannot exercise the real production gates without such a change, stop and document the boundary rather than replacing it with helper-only assertions.

---

**Acceptance decision:** E4 process/SQLite isolation substage accepted on Run #4441. Full E4 remains open pending E4-B.
