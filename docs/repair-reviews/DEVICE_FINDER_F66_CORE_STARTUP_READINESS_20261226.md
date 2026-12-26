# F66 — Core startup readiness selective integration closeout

Date: 2026-12-26  
Status: `CLOSED_WITH_EVIDENCE` — Integration only.

## Scope and decision

F66 selectively adapts the INIT-04 Core startup readiness increment on `integration/device-finder-mainline`. Core startup readiness remains distinct from F65 LAN Listener ingress readiness. The existing one-shot `startupThread` is reused. This closeout does not authorize Production promotion, PR merge, deployment, APK installation, service restart, or real-device/OEM testing.

## Implementation

- Promote the foreground Service before accessing startup-state SharedPreferences.
- Persist startup stage, outcome, failure, update time, Service-instance owner and bounded attempt state.
- Keep Core READY independent of LAN Listener READY; Core can be ready while LAN reports `UNAVAILABLE_NO_PATH`.
- Bound startup to two attempts per Service instance (initial attempt plus one recovery); recovery is awakened only by the existing self-heal event.
- Coalesce self-heal wakeups while the startup worker is active.
- Serialize Service owner handoff, worker admission and persisted state writes with `STARTUP_STATE_PROCESS_LOCK`, closing the stale-owner check/admission TOCTOU window.
- Python source contract now checks worker delegation/creation/start and destroy cancellation rather than the obsolete inline-onCreate source shape.

## Code cost

Compared with Integration baseline `50209af457d1a067091b8b0de60d6cded8f9d71e`, final implementation/test tree SHA `cda257f706b5eeb2dae74fda826bb78a14cf77cf` is 7 commits ahead / 0 behind. Net diff:

| File | Additions | Deletions | Role |
|---|---:|---:|---|
| `TrackingService.java` | 203 | 3 | Runtime |
| `TrackingServiceCoreStartupReadinessTest.java` | 351 | 0 | New Android tests |
| `tests/test_lan_p2p_core.py` | 7 | 4 | Static source contract |
| **Total** | **561** | **7** | **3 files** |

No protocol, SQLite schema, dependency, Python service runtime, or workflow change is part of this F66 delta.

## Validation evidence

### Full Build #4705

- Run ID `51962711255`; exact tested SHA `cda257f706b5eeb2dae74fda826bb78a14cf77cf`.
- 10/10 jobs completed successfully.
- Android JUnit report: 712 tests, 0 failures, 0 errors, 0 skipped; F66-specific suite: 7 tests, all passed.
- Debug and slim Release APK build artifacts produced.
- Python, Windows socket binding, cross-platform three-node simulation, Rescue2 Windows/Linux validation, API30 process/SQLite isolation, and dual-AVD direct UDP topology smoke jobs passed.

### E4 Gate 1 #170

- Run ID `51962680859`; runtime SHA `383b88c762b8b91a2ed70c58d961b2cf6bd3e60c`; Attempt 2 terminal success, 1/1 job.
- Two independent cold-boot API30 AVDs were created; production UDP delivery between the independent guests passed; phase timing and diagnostics upload passed.
- Attempt 1 on the same SHA had failed the Wi-Fi-loss Path Revision assertion. The unchanged same-SHA rerun passed. This supports a timing-sensitive/flaky first observation rather than a reproducible failure; it does not prove the race impossible. The assertion was not weakened.
- The `TrackingService.java` runtime blob at the E4 runtime SHA was verified identical to the blob in Build #4705's final tree SHA. The later tree delta is tests/static contract only, so E4 exercises the same F66 runtime implementation as the final Build #4705 tree.

## Benefits

1. Exposes Core startup readiness as a distinct, persisted lifecycle result instead of inferring readiness from Service creation or LAN Listener state.
2. Prevents Core readiness from being blocked by the absence of a LAN path.
3. Makes startup failures diagnosable across Service instances through persisted stage/outcome/failure/attempt information.
4. Prevents unbounded event-triggered startup retries and coalesces duplicate self-heal wakes.
5. Fences stale Service instances from publishing state or admitting workers after ownership changes.
6. Adds direct persistence, retry budget, worker success, LAN-unavailable, self-heal coalescing, and owner/admission concurrency regression coverage.

## Risks and limitations

- The E4 same-SHA attempt 1 failure / attempt 2 success remains recorded; it is not erased by the successful rerun. Keep monitoring Path Revision publication under Wi-Fi loss/recovery.
- No OEM-specific or physical-device startup/recovery test was run.
- No APK installation, deployment, or service restart was performed.
- No measured idle CPU, wakeup, traffic, or battery/power comparison is available.

## Near-zero-energy and lifecycle review

- **Event-driven:** startup is a one-shot worker; recovery is driven by an already-existing self-heal event.
- **Workers/timers/polling/scans:** no second worker, scheduler, periodic timer, polling loop, or scan was added.
- **Idle activity:** persistence writes occur at startup stage/state transitions, not on a periodic idle loop. No measured idle CPU/wakeup/network-traffic comparison is available.
- **Listener/socket/locks:** no new Listener, Socket, WakeLock, or MulticastLock lifecycle was added by F66. Existing F65 Listener lifecycle remains separately governed.
- **Network transitions:** Core readiness is independent of LAN path availability; E4's Wi-Fi-loss Path Revision assertion passed on same-SHA attempt 2. VPN/mobile/hotspot/OEM transitions were not directly exercised by this F66-specific E4 run.
- **Conclusion:** design remains event-driven and bounded, but near-zero energy is not claimed as a measured result.

## Governance boundary

- Integration branch only: `integration/device-finder-mainline`.
- No Production runtime change or promotion.
- PR #22 is closed and unmerged; its temporary source branch remains present because no supported branch-delete action was available in this workflow. Do not treat it as an active integration path.
- No deployment, APK installation, service restart, or real-device/OEM validation.
