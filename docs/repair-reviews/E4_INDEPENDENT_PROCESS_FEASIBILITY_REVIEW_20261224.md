# E4 Independent Android Process Feasibility Review — 2026-12-24

## Decision boundary

E3 automated evidence now includes:
- Service-owned Outbox deadline planning, real scheduled wake callback, ACK cancellation, and timer shutdown.
- Two independent `TrackingService` instances with independent SQLite ledgers completing a 2,700-byte / 9-fragment message, ACK-window continuation, receiver Inbox commit, final authenticated `chat.ack`, and sender Outbox terminal state.

E3 remains Robolectric/JVM evidence. This review determines what is required for a real Android process boundary (E4). It does not implement E4 and does not authorize production manifest/runtime changes.

## Current repository facts

1. `app/src/main/AndroidManifest.xml` declares `.TrackingService` once with `enabled=true`, `exported=false`, and `stopWithTask=false`; it has no `android:process`. It therefore runs in the application's default process.
2. The repository currently has no `app/src/androidTest` or `app/src/debug` source-set directory.
3. `app/build.gradle` configures JVM unit tests with Robolectric 4.12.2 and JUnit 4.13.2. It has no `testInstrumentationRunner`, no `androidTestImplementation` dependencies, and no connected instrumentation test configuration.
4. `.github/workflows/build.yml` runs `gradle testDebugUnitTest assembleDebug` and `gradle assembleRelease -PincludeDiagnostics=false`; it does not boot an emulator or run `connectedAndroidTest`.
5. `TrackingServiceTwoInstanceUdpSessionIntegrationTest` creates two Service objects and two independent SQLite files, but both run in the same Robolectric/JVM process. Its receiver uses the Service primary listener; sender ACK ingress is a test-owned UDP socket forwarded into the production authenticated packet handler. It is not E4.

## Recommended E4 harness (test-only)

- Add a debug-only subclass of `TrackingService` in `app/src/debug/java` and declare it only in `app/src/debug/AndroidManifest.xml` with a private process name such as `:e4_remote`. Keep the existing main `TrackingService` declaration and the release manifest unchanged.
- Give the debug-only remote harness a test identity and a prefixed SQLite database, and expose only a narrow test Binder API for setup, send, ACK-ingress observation, and durable-state assertions.
- Add Android instrumentation tests and an AndroidJUnitRunner. Use the main app process for one Service and the debug-only remote process for the other; assert their Linux PIDs differ before starting protocol traffic.
- Add a dedicated GitHub Actions emulator job for the E4 instrumentation suite. Keep the existing JVM/Robolectric jobs; do not replace them with emulator-only coverage.
- Reuse the proven 2,700-byte / 9-fragment scenario and the existing Path/Listener/Route gates. Do not weaken peer identity, source endpoint, lease, generation, ACK, or Outbox terminal checks to make emulator setup easier.

## E4 acceptance gates

1. Two Services report different process IDs and different SQLite database paths.
2. Both process identities are independent and stable for the test session.
3. A 2,700-byte message crosses the 8-fragment first window and sends the ninth fragment only after durable ACK bitmap progress.
4. Receiver Inbox commit precedes its final authenticated `chat.ack`.
5. Sender's independent Outbox target becomes terminal only after that final ACK is processed.
6. A process teardown/recreation check demonstrates that durable state remains in SQLite and stale process-local Listener/Route permissions are not reused.
7. Emulator CI completes all JVM, instrumentation, Debug APK, and Slim Release gates. Emulator success is E4 evidence only, not E5 physical-device evidence.

## Risks to resolve before implementation

- Android 14 foreground-service start/type/notification restrictions in instrumentation.
- Emulator interface selection and binding: the test must use a grounded local-interface Path snapshot and must not assume a Wi-Fi radio exists in the emulator.
- UDP port ownership and startup ordering between the default and remote processes.
- Cross-process test Binder lifecycle and deterministic cleanup if either process dies.
- Isolated database naming and identity preferences must be verified from each process, not inferred from test-side object references.

## Current state

- Status: `E4_FEASIBILITY_AUDITED / IMPLEMENTATION_NOT_STARTED`.
- No main manifest, release manifest, runtime class, workflow, schema, or production branch was changed for E4.
- Implementation should be confined to the integration branch and test-only/debug source sets. Any proposal to alter the production Service process model requires a separate design decision and explicit authorization.
