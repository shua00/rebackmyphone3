# E3 Service-Owned Outbox Wake Acceptance Review — 2026-12-24

## Scope

Validate the Android Service orchestration around the LAN Chat durable Outbox wake timer, beyond the existing pure planner/timer unit tests:

- Service computes and arms one useful retry deadline from persisted target rows and current route state.
- Replanning does not postpone or replace an earlier pending deadline.
- A final authenticated target ACK removes the now-useless Outbox wake.
- The real Service-owned scheduled executor callback enters the normal retry path and exercises Path A failure followed by Path B fallback.
- Service destruction revokes the timer and rejects future scheduling for that Service instance.

This review applies only to `integration/device-finder-mainline`. It does not authorize production promotion.

## Changes

1. `TrackingService.onDestroy()` now calls `lanChatOutboxWakeTimer.close()` instead of merely cancelling the current wake. The timer's generation is invalidated, pending work is cancelled, and the closed state prevents a destroyed Service instance from accepting another wake.
2. `TrackingServiceLanFallbackIntegrationTest` adds three Service-level tests:
   - `serviceOutboxPlannerArmsOneDeadlineAndCancelsItAfterFinalAck`
   - `realServiceScheduledWakeRunsRetryAndUsesPathBFallback`
   - `serviceDestroyClosesItsOutboxWakeTimerAndInvalidatesCallback`

The scheduled-wake test uses the Service's actual `ScheduledExecutorService` and timer instance. It seeds a durable target attempt, waits for the timer callback, receives the Path B UDP packet, and verifies durable attempt accounting and that UDP success is not mistaken for final ACK.

## Verification

- Branch: `integration/device-finder-mainline`
- Code/test commits:
  - `3b4454894c3b35b4ebc8806909ba1905cf2703e1` — close the Outbox wake timer during Service teardown.
  - `b4efd6fc526fd333eb9f5f8298d30531e3f9539b` — Service-level Outbox wake lifecycle and retry tests.
- GitHub Actions run: [#4434](https://github.com/shua00/rebackmyphone3/actions/runs/51429279935)
- Result: 8/8 jobs completed successfully.
- Android job completed `testDebugUnitTest`, `assembleDebug`, and `assembleRelease -PincludeDiagnostics=false`; Gradle reported `BUILD SUCCESSFUL` for Debug/test and Slim Release.
- Windows and Ubuntu Rescue2 reference-model, three-node simulator, Windows socket-binding, and Python validation jobs all succeeded.
- APK artifact: `17702164610`, `app-diagnostic-and-slim-apks`, 858,923 bytes, SHA-256 `2b6b192c173222cdea2f596e65859052443e1e30902207341dbff6368b68a76e`.

## Evidence limits

- This is Robolectric/JVM integration evidence using the real Service scheduling code and real Java scheduled executor, not an Android handset test.
- It does not establish behavior under Doze, OEM process suspension/kill, reboot recovery timing, or physical-device power consumption.
- It does not measure wakeups, CPU time, or energy on ZTE hardware.
- It does not change the event-first route recovery policy, per-target retry budget, ACK semantics, or Path Generation / Listener Lease ownership.

## Branch and promotion boundary

- No production branch commit, merge, PR, or deployment was made.
- The authoritative production branch `feature/lan-p2p-v2-only` remains at the previously recorded baseline `dff559b8f63446e6ab8a90b5058cf5771dd0d120`.
- This review is integration evidence only. Real-device E4/E5 acceptance and explicit user authorization remain required before any production promotion.
