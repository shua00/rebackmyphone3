# E4-C Process Death and Service Restart — Acceptance Review

**Review date:** 2026-12-24  
**Branch:** `integration/device-finder-mainline`  
**Reviewed HEAD:** `896e5b704246b18642118064723c3cfa030e3080`  
**Status:** ACCEPTED for Debug-only process-death / durable-Inbox restart evidence. E4-B independent-host UDP delivery remains deferred.

## 1. Scope and change boundary

This substage validates that a Debug-only receiver Service can commit an Inbox record, have its Linux process killed while a Service binding is held, be recreated with a fresh Service Epoch, and reopen the same durable SQLite database with the committed Inbox row intact.

Production runtime classes and the production manifest were not changed for this substage. The fixture uses production fragment preparation/coordinator and the production Inbox persistence committer. It deliberately does not claim authenticated UDP ingress or real ACK transport.

Relevant implementation commits:

- `8aebe19b80ea7f01e4ecf047fcd4570d10db5a3b` — Debug-only restart fixture using production fragment coordinator and Inbox committer.
- `65db404511f79ce3f95c7d42f757bf2f71eeae33` — expose Service Epoch through Debug probe.
- `e2429e4a23408454ae2810f4afc7d1e89fb0973d` — process-death / restart instrumentation scenario; no UDP dependency.
- `ad63392f6df1bfb7e0a34d5c2065b1918d462370` — mark same-emulator UDP test ignored pending a real dual-AVD topology.
- `896e5b704246b18642118064723c3cfa030e3080` — fix missing reflection import in Debug probe.

## 2. CI evidence

Latest relevant run: [Run #4499](https://github.com/shua00/rebackmyphone3/actions/runs/51492270380)  
Run ID: `51492270380`  
Head SHA: `896e5b704246b18642118064723c3cfa030e3080`

All **9/9 jobs completed successfully**:

- Android E4 Debug process and SQLite isolation (API 30 emulator)
- Build APK (Debug unit tests, Debug APK, Slim Release APK)
- Python communication-service validation
- Windows Socket Binding validation
- Three-node simulator regression on Ubuntu and Windows
- Rescue2 diagnostic reference model on Ubuntu and Windows
- Android change detection

The Android instrumentation task reported three test cases discovered; the invalid same-emulator UDP case was explicitly **SKIPPED** by `@Ignore`. The remaining process/SQLite isolation and process-death/restart cases ran under the successful `connectedDebugAndroidTest` task. The instrumentation job and full workflow both concluded success.

## 3. Assertions covered

### Process and SQLite isolation

- Two Debug Service instances report different Linux PIDs.
- They open different SQLite database paths.
- A committed marker written to one database is absent from the other database and remains readable in its own database.

### Process death and restart

- The receiver commits an Inbox fixture through the production fragment receive coordinator and production Inbox committer.
- Before process death, the Inbox body is queryable and partial fragment state is cleared.
- The receiver Linux process is killed while its Service binding is held.
- The binding observes process disconnection and a recreated Service exposes a new Binder.
- The recreated process has a different PID, the same SQLite database path, and a different Service Epoch.
- The committed Inbox body remains present after restart, with no partial fragment state recreated.

## 4. Artifact

- Artifact: `app-diagnostic-and-slim-apks`
- Artifact ID: `17729619512`
- ZIP size: `870,818` bytes
- Artifact SHA-256 digest: `bc37cad0be892acbe66064bc150437822703783fed4b385bafb04b7da85c312f`
- Expires: 2027-03-24

## 5. Evidence boundaries and explicit exclusions

This acceptance proves Debug-only process isolation, SQLite isolation, and persistence of an already committed Inbox row across receiver process death and Service recreation on one API 30 emulator.

It does **not** prove:

- Independent-host UDP delivery or true cross-device LAN messaging.
- Authenticated UDP ACK ingress or final `chat.ack` transport in the restart fixture.
- Wi-Fi, hotspot, STA+AP, VPN, roaming, or physical-device behavior.
- That two Android Service processes in one emulator are two independent network hosts.

The previous E4-B same-emulator UDP test is retained only as historical same-emulator evidence and is ignored in current CI. It must not be described as independent-device network proof. A true UDP end-to-end test requires two independent AVDs (or an emulator plus a separate physical device) with independently routed network identities.

## 6. Next stage

Proceed with a feasibility/design pass for a two-AVD topology before implementing another UDP E2E test. Preserve the current production-code boundary: Debug-only test harness changes are acceptable; do not modify production runtime classes merely to make the test pass. Define explicit source/destination addresses, network reachability, listener ownership, ACK return path, and teardown behavior before writing the test.

---

**Acceptance decision:** E4-C process-death / durable-Inbox restart substage accepted on Run #4499. E4-B independent-host UDP delivery remains open and unproven.
