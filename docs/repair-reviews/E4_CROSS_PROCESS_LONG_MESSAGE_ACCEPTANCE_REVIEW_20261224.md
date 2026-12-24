# E4-B Cross-Process Long-Message Delivery — Acceptance Review

**Review date:** 2026-12-24  
**Scope:** E4-B — prove long-message Outbox → UDP fragments → Inbox commit → fragment ACK window progression → final authenticated `chat.ack` across two distinct Android Linux processes.  
**Status:** ACCEPTED for same-emulator cross-process automated evidence. Physical-device LAN evidence remains open.

## 1. Baseline and change boundary

- Repository: `shua00/rebackmyphone3`
- Working branch: `integration/device-finder-mainline`
- Accepted code/test HEAD: `8df478312375e3530ed5c95b91993ac13f590978`
- Parent E4 process/SQLite substage review: `docs/repair-reviews/E4_PROCESS_SQLITE_ISOLATION_ACCEPTANCE_REVIEW_20261224.md`
- GitHub Actions: [Run #4484](https://github.com/shua00/rebackmyphone3/actions/runs/51477883355)
- Final run status: **completed / success**, run attempt 2; all 9 jobs succeeded.
- Production branch: `feature/lan-p2p-v2-only`, verified unchanged at `dff559b8f63446e6ab8a90b5058cf5771dd0d120`.

No production runtime class was modified for E4. The test Services, test Binder protocol, identity overrides, database prefixing, and process declarations remain in Debug-only source sets. The production main manifest and release manifest remain unchanged.

## 2. Implementation under review

The E4-B harness extends the previously accepted Debug-only process/SQLite probe:

- `E4LocalProcessService` and `E4RemoteProcessService` run as separate private Android processes (`:e4_local` and `:e4_remote`).
- Each Service inherits the production `TrackingService` runtime class and uses a Debug-only ContextWrapper to isolate its SQLite database name.
- A private Messenger command bridge configures the two process roles, sends a message, and reads durable state from each process.
- The sender invokes the production `sendLocalUdpMessage(String,String)` entry point. Production Outbox admission, target snapshot, packet construction, Path/Listener validation, Dispatch Gate, and UDP datagram sender remain in use.
- The receiver receives the fragments through its production primary UDP/8888 Listener and the normal authenticated LAN packet handler.
- The sender's reverse ACK ingress is a test-owned UDP/8887 socket registered to the sender process's current PathVersion / Listener Lease. Its receive thread forwards received ACK datagrams into the production authenticated `handleSecondaryLanRealtimePacket` handler. This boundary is explicit: the sender's production listener receive loop is not independently exercised by this test.
- No helper-only fake ACK or direct Outbox bitmap mutation is used.

## 3. Acceptance evidence

The Android Emulator job ran on API 30 and completed `gradle connectedDebugAndroidTest --stacktrace` with `BUILD SUCCESSFUL`.

The instrumentation suite covers:

### A. Process and SQLite isolation

- Two Debug Services bind through Messenger.
- Their Linux PIDs are different.
- Their SQLite database paths are different.
- A marker committed to one process's database is absent from the other process's database and remains readable in its owning database.

### B. Cross-process long-message delivery

The test sends two sequential 2,700-byte messages over the same pair of independent processes and emulator LAN path. Each body is split into 9 fragments, crossing the 8-fragment ACK window.

For each message, the test verifies:

1. The sender admits exactly one frozen recipient into its durable Outbox.
2. The production send entry point dispatches the long message through the production path-authorized UDP send path.
3. The receiver's production UDP/8888 listener accepts the fragments and commits the exact reassembled body into its own SQLite Inbox.
4. The sender receives and authenticates the fragment ACKs through its production ACK handler; the durable sender bitmap reaches `111111111`.
5. The receiver's final authenticated `chat.ack` with `status=stored` settles the sender's Outbox target.
6. Receiver partial-fragment rows are cleaned after durable Inbox commit.
7. The second message succeeds after the first on the same process pair and path, exercising reuse after the first completion.

### C. Complete CI

Final Run #4484, attempt 2:

- Android E4 Debug process and SQLite isolation: success.
- Build (`testDebugUnitTest`, Debug APK, Slim Release APK): success.
- Python validation: success.
- Windows Socket Binding validation: success.
- Three-node simulator: Ubuntu and Windows success.
- Rescue2 diagnostic reference model: Ubuntu and Windows success.
- Android change detection: success.

The first attempt's build job had one failure in the existing Robolectric test `TrackingServiceLanFallbackIntegrationTest.realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB` at line 909. The Android E4 instrumentation job itself succeeded. Only the failed build job was rerun; the complete unit-test and APK-build job then succeeded. Treat this as an observed intermittent test failure, not as a hidden or waived failure.

### D. APK artifact

- Artifact: `app-diagnostic-and-slim-apks`
- Artifact ID: `17723944188`
- ZIP size: 869,428 bytes
- ZIP SHA-256: `9260303bd95cdfe2e8c92b91d1307e02143a564ed11d79e76b6c1097f4bdf7dc`

## 4. Evidence boundaries and non-claims

This review proves an automated cross-process protocol round trip on one API 30 Android emulator. It does **not** prove:

- Two physical Android devices communicating over a real Wi-Fi LAN.
- Hotspot/AP, STA+AP, VPN, roaming, multiple simultaneous network paths, or OEM-specific behavior.
- Sender-side production listener receive-loop operation for ACKs; the sender uses a test-owned UDP ingress socket and forwards packets into the production authenticated handler.
- Process death/restart recovery during an in-flight message, Doze behavior, reboot recovery, or real-device background restrictions.
- Battery, CPU, wakeup, disk-I/O, or idle-resource measurements.
- E5 physical-device matrix or field acceptance.

The emulator's local interface and same-host process pair are not substitutes for ZTE/Note8/Redmi field tests. No claim is made that E4 is complete across all real network topologies.

## 5. Test-harness corrections during verification

Earlier attempts exposed an ownership gap in the Debug ACK-ingress fixture: its receive thread was not attached to its Listener Instance and the Service's listener-active fields were not synchronized with that fixture. The harness was corrected to attach the thread to the exact Listener owner, maintain the corresponding active-listener state, and clean up its registration on teardown.

Additional diagnostics were added for the receiver Lease, Path Version, socket, thread, durable sender target progress, and per-process logs. The final passing run demonstrates the resulting fixture can complete both cross-process message round trips. These were Debug/test-harness changes; no production runtime-class patch was made.

## 6. Branch and promotion boundary

- Accepted evidence exists only on `integration/device-finder-mainline`.
- `feature/lan-p2p-v2-only` remains unchanged at `dff559b8f63446e6ab8a90b5058cf5771dd0d120`.
- No production merge, PR merge, deployment, or physical-device installation was performed.
- This acceptance closes the E4-B same-emulator cross-process automated gap only. Physical-device E4/E5 networking, OEM path matrix, and explicit production-promotion authorization remain separate gates.

---

**Acceptance decision:** E4-B same-emulator cross-process long-message / durable ACK flow accepted on Run #4484, attempt 2. Physical-device LAN acceptance remains open.
