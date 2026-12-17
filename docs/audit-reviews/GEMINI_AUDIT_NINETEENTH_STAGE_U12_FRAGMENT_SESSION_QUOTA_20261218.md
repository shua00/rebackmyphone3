# U-12 Android fragment-session global quota / per-sender isolation verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether Android's incoming fragment-session cap is global rather than sender-scoped, whether one authenticated peer can consume all slots, and whether a different peer is then unable to start a legitimate session. Also verify recovery after TTL pruning.

## Source findings

- `LanChatStore.MAX_FRAGMENT_SESSIONS` is a single global constant of 32.
- `storeIncomingFragment()` deletes expired sessions, then executes `SELECT COUNT(*) FROM lan_chat_fragment_sessions` without filtering by `receiver_scope` or `sender_peer_id`.
- If the global count is at the cap, a new session is rejected before insertion.
- Session identity is keyed by receiver scope, sender peer ID, and message ID, but quota admission is not partitioned by sender. Thus identity isolation does not imply resource quota isolation.
- Session TTL is 30 minutes; expired rows are pruned when a subsequent fragment arrives.

## Deterministic Android/SQLite runtime test

Added `app/src/test/java/com/example/devicefinder/LanChatFragmentSessionQuotaAuditTest.java` and a dedicated audit-only workflow.

Two tests passed using the actual `LanChatStore.storeIncomingFragment()` and SQLite database:

1. One authenticated sender creates 32 distinct one-fragment sessions. The DB then contains 32 sessions from exactly one sender. A second sender's new legitimate session is rejected, and no row is created for that sender.
2. After the 30-minute TTL boundary, the next sender's fragment causes expired sessions to be pruned first; the new session is accepted and the table contains only that new sender's row.

JUnit XML confirms `tests=2`, `failures=0`, `errors=0`, `skipped=0`.

Final CI:
- Run: [50180722164](https://github.com/shua00/rebackmyphone3/actions/runs/50180722164)
- Head SHA: `6bb400e237c3d84fc4b8847fed8b3054de12b7b2`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4
- Task: ` :app:testDebugUnitTest --tests com.example.devicefinder.LanChatFragmentSessionQuotaAuditTest `
- Result: `BUILD SUCCESSFUL`; 2/2 JUnit tests passed.
- Artifact: [u12-fragment-session-quota-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50180722164/artifacts/17174793693), ID `17174793693`, SHA-256 `8deecaa6e10cfce633b65e96ed257d6f37a9248ad3fb6d84c81d90bef20e528f`, retained through 2026-12-31.

## Conclusion and severity

U-12 is **runtime-confirmed**: a single authenticated peer can occupy all 32 global incoming fragment-session slots and cause a different peer's new message session to be rejected until expiry/cleanup frees capacity. This is a resource-fairness / availability weakness under the shared-key trust model, not an unauthenticated network attack. Keep severity Medium.

The test demonstrates quota exhaustion at the store boundary; it does not measure real-device memory/CPU impact or test many concurrent peers over live UDP. The session cap and TTL behavior are tested, but no per-sender quota currently exists.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.