# Device Finder — 2027-01-01 Real-Device Repair Batch Proposal

**Status:** Proposal only — no implementation authorization  
**Analysis source:** `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`  
**Analysis freeze:** Integration `8511457cb3f2acdabfce525229880b3c0af3e039`  
**Runtime code baseline:** `251e35b8ea7615bffa2ea5e3fbfbfa6d4db7a72a`  
**Production runtime freeze baseline:** `815e646ed6a6fa73601e24daaa037cc265a458ca`

## 1. Governance and scope

- This proposal follows the frozen Phase A offline analysis. It does not change code, tests, workflows, build configuration, database schema, APKs or branches.
- Any implementation, CI/AVD run, PR or device validation requires explicit user authorization.
- Implementation target, if authorized, is the latest `integration/device-finder-mainline` only. Re-read the current HEAD immediately before work; the hashes above are the analysis/proposal baselines, not permission to roll back or ignore intervening changes.
- `feature/lan-p2p-v2-only` remains Production/release authority. Production runtime code remains frozen.
- Do not mix these real-device findings into U01–U39. Do not redesign LAN P2P or create a second transport.
- Redmi Note 8 location F-LOC-01 is explicitly out of scope for this cycle. Other Note 8 issues remain in scope.
- Preserve the security rules: IP is not identity; a different Peer ID at the same endpoint must not satisfy an old directed challenge; only a current authenticated Peer×Path Route may authorize payload dispatch.

## 2. Recommended order

| Order | Work package | Priority | Benefit | Estimated code/test cost | Energy impact |
|---|---|---|---|---|---|
| 1 | PC Path/ACK + Windows listener ownership | P1 | Restore Android→PC route verification and prevent ambiguous multi-instance UDP ownership | Medium: ~3–5 runtime/deployment files, ~4–6 test files; roughly 150–300 changed LOC | No polling; reuse event-driven Path snapshots |
| 2 | Stable identity + explicit trusted re-pair/Outbox continuity | P1 | Stop unintended Peer ID churn and prevent old fixed recipients from remaining stranded | Medium–Large: CI signing + PC DB-location contract + Android re-pair/Outbox tests; ~4–7 files, 120–300 LOC depending on migration UX | No new periodic work |
| 3 | PC log upload URL + receiver receipt observability | P2, low cost/high benefit | Make log upload target reachable on the Android-facing LAN and prove receipt | Small–Medium: ~2–3 runtime files + 2–3 tests; ~60–140 LOC | Only compute route on explicit upload command |
| 4 | HTTP 200/HTML response contract | P2 | Avoid treating an HTML/proxy page as an accepted report and preserve command feedback safely | Medium: ~1–3 Android files plus server-contract coordination; ~60–160 LOC | No new wake source |
| 5 | Listener/Peer diagnostic precision + coverage gaps | P2 | Separate no-path from dead listener, freshness rejection from DB failure, and stale epoch from generic exception | Small–Medium: ~2–4 runtime files + focused tests; ~60–150 LOC | No polling; log only transitions/failures |
| 6 | Idle wake-source reduction | P2, measure-first | Reduce redundant Alarm/Job/report wake opportunities while preserving service survival | Medium–Large: ~2–4 Android files + scheduler/Doze tests; ~100–220 LOC | Intended to reduce idle wakeups; must be measured, not assumed |

LOC and file ranges are planning estimates, not a code diff commitment. They may change after implementation-time source revalidation.

## 3. Work package details

### WP1 — PC Path/ACK and Windows UDP listener ownership

**Target source/test areas**
- `rescue2.py`
- `lan_p2p_network_paths.py`
- `requirements-lan-p2p.txt`, `requirements-rescue2-admin.txt`, deployment/package instructions
- `tools/package_python_component.py`
- Existing/new tests around Path enumeration, Packet Info receive/send, UDP listener integration and package/dependency contract

**Proposed changes**
1. Make the `psutil` runtime dependency explicit and diagnosable. Missing dependency must not silently look like “no LAN interface”.
2. Preserve fresh per-datagram Path resolution: the listener blocks while idle and `recv_datagram_with_path(..., paths=None)` enumerates interfaces only when a datagram arrives. Do not pass the startup beacon's static Path snapshot into receive; that snapshot can become stale after network changes. Any future cache must have explicit network-change invalidation and regression tests.
3. Keep strict ingress Path validation for HELLO ACK, chat ACK and fragment ACK. No unauthenticated `sendto()` fallback.
4. On Windows, make UDP 8889 single-instance ownership deterministic. Evaluate `SO_EXCLUSIVEADDRUSE` or an explicit process lock before bind; a second instance should fail with an actionable message instead of sharing the port ambiguously.
5. Add reason-coded diagnostics: Packet Info missing/truncated, Path enumeration empty, ifIndex unmapped, destination mismatch, Path fingerprint mismatch, and actual send syscall failure.

**Red/green acceptance**
- Red tests reproduce missing psutil, empty Path snapshot, unresolved ifIndex, truncated ancillary data, and second-process bind.
- Green Windows tests demonstrate a single listener receiving Android HELLO, sending ACK on the exact verified ingress Path, and completing Route verification.
- Group-chat payload, fragment ACK and final ACK complete on the same authorized Path.
- A second Rescue2 process cannot silently share UDP 8889.
- Linux/Windows unit tests must not be substituted for a real Windows multi-interface LAN acceptance test.

**Energy rule:** enumerate on startup/network events and reuse the Path plan; no interface polling loop or global scan.

### WP2 — Stable identity and safe Outbox continuity

**Target source/test areas**
- `.github/workflows/build.yml`, `app/build.gradle` and CI secret configuration for a stable diagnostic Debug signing key
- `lan_p2p_core.py` and PC deployment/upgrade instructions for stable `chat_dedup.sqlite3` location
- `TrackingService.java`, `LanChatStore.java` only if an explicit trusted re-pair/identity migration is approved
- APK certificate, upgrade-install, peer identity and Outbox recipient-snapshot tests

**Proposed changes**
1. Use a fixed diagnostic Debug signing identity across trusted Integration CI builds; keep it separate from Production/release signing material. Current Gradle/workflow does not define one. Verify the APK certificate fingerprint; builds without protected signing secrets are test-only and not field-upgrade compatible.
2. Implement the already-documented `DF_RESCUE_DB_PATH` override (currently absent from `rescue2.py`) while preserving the existing script-directory default. Explain how multiple portable directories behave. Do not silently merge unrelated DBs.
3. Do not automatically rewrite old recipient snapshots because an endpoint/IP matches. Provide an explicit authenticated re-pair or identity replacement flow, with user confirmation and audit trail, if the product requires continuity after a trusted device reinstall/signing change.
4. Keep strict directed Peer ID and nonce checks. Split old-Outbox trusted re-pair/migration into a separate WP2B design gate; it is not part of WP2A and must never auto-migrate by IP.

**Red/green acceptance**
- Consecutive CI diagnostic APKs have the same certificate fingerprint and can update-install without clearing app data.
- A same-device upgrade retains the same Peer ID on API30/API35.
- A new physical device at the same IP is not accepted as the old Peer ID.
- Old Outbox messages remain durable; explicit trusted migration moves only the approved recipient binding and preserves message/ACK history.
- PC upgrades in the same configured data directory retain Peer ID; a different data directory is visibly identified as a separate installation.

**Energy rule:** identity work is install/upgrade/event-driven; no periodic peer scans.

### WP3 — PC log upload URL and receipt evidence

**Target source/test areas**
- `rescue2.py:get_local_ip()`, menu URL construction and `pull_logs_multi()`
- `LogReceiver` request handler
- Tests for multi-interface route selection and upload receipt

**Proposed changes**
1. Stop using the public default-route address as the Android-facing upload address.
2. Resolve the local source address for each target Android IP (or its selected LAN Path) at the time the upload command is sent. If targets are on different subnets, send a target-specific temporary URL.
3. Record a compact upload receipt event: request ID, device ID, client IP, bytes, endpoint and success/failure. Do not log file contents or sensitive payloads.
4. Keep receiver binding separate from the advertised target address.

**Red/green acceptance**
- With a virtual adapter owning the default route and Android on `192.168.1.0/24`, the PC advertises `192.168.1.178`, not `172.18.0.1`.
- Android log upload succeeds and PC records the matching receipt.
- Network changes between command creation and upload are handled with a clear stale-URL failure and bounded retry; no background polling.

### WP4 — HTTP 200/HTML response contract

**Target source/test areas**
- `TrackingService.java:sendReport()` and `postReportDirectly()`
- Existing report queue/command_feedback persistence tests
- Server contract documentation or backend implementation, if available

**Proposed changes**
1. Validate response Content-Type and expected JSON acknowledgement schema, not HTTP status alone.
2. Separate report-body acceptance from downlink-command/feedback acknowledgement.
3. On HTTP 200 with HTML/empty/malformed response, retain an explicit ambiguous delivery state. Do not silently discard the report; use a request/idempotency key so retries cannot duplicate server-side records.
4. Preserve `command_feedback` until a valid explicit acknowledgement is received.

**Red/green acceptance**
- JSON accepted response removes only the acknowledged report/feedback.
- HTML 200, empty body, malformed JSON, redirects and proxy error pages do not count as a valid application acknowledgement.
- Retrying an ambiguous report is idempotent and does not create duplicate records.
- Tests cover normal JSON, HTTP 200 HTML, 4xx/5xx, timeout, disconnect and missing feedback acknowledgement.

**Dependency:** server-side response contract/logs may be needed to establish the true acceptance semantics before implementation.

### WP5 — Listener and Peer admission diagnostic precision

**Target source/test areas**
- `TrackingService.java:selfHeal()`, `logPeerChallengeStageFailure()`, registry catch
- `LanChatStore.java:upsertPeer()`
- `LanChatPathRegistry.java`
- Tests for no-path, listener failure, stale observation, SQLite failure and Path-generation races

**Proposed changes**
1. Do not log “UDP listener dead” when state is `UNAVAILABLE_NO_PATH`; distinguish no Path, starting, ready and genuinely failed.
2. Return typed peer-store outcomes (e.g. stale observation, invalid context, SQLite error) instead of mapping every false result to `write_failed`.
3. Log stable registry rejection reason codes: listener missing, listener epoch changed, observation advanced, Path Lease retired.
4. Include challenge nonce/runtime correlation fields where safe, without logging chat payloads.

**Acceptance:** each protected rejection has a deterministic reason and tests prove stale routes are never published.

### WP6 — Idle wake-source reduction (measure first)

**Target source/test areas**
- `TrackingService.java` keep-alive Alarm, report Alarm and in-memory report scheduling
- `KeepAliveJobService.java`
- Scheduler/Doze/reboot tests on API30/API35 and OEM field coverage

**Proposed changes**
1. First measure and model which trigger is the required OS fallback and which are redundant.
2. Evaluate one primary fallback strategy with a single bounded backup, rather than independent 15-minute Alarm and Job loops both doing maintenance.
3. Keep report cadence separate from service-liveness cadence; do not use periodic service wakeups as a substitute for network events.
4. Retain bounded WakeLock only around actual report work; do not introduce a permanent WakeLock or polling.

**Acceptance:** service survival across process death/reboot/Doze is maintained while idle wake opportunities and measured CPU/radio activity decrease. The target is near-zero idle cost; no energy claim without controlled before/after measurement.

## 4. Shared test and delivery policy

- Build red tests first for each failure mode; then implementation and green tests.
- Use unit tests for pure logic, Windows simulation for ancillary-data edge cases, Windows multi-interface integration for real socket behavior, and AVD for Android lifecycle/scheduler regressions.
- Real-device validation remains necessary for Windows adapters/firewall, Android OEM background policy, hotspot/STA+AP/VPN, and actual energy behavior.
- Do not run repeated CI for small fragments. Consolidate related changes and execute one complete verification round per approved batch. A batch is not complete until all required CI jobs, AVD gates and reports finish.
- Each batch report must state: user-visible benefit, runtime code cost, test cost, resource/energy implications, security invariants preserved, and unresolved limitations.

## 5. Explicit non-goals

- No redesign of LAN P2P v2, no second transport and no broad refactor of TrackingService.
- No weakening of Peer ID, nonce, Path Lease or Path Generation checks.
- No automatic identity substitution based on IP/port.
- No Note 8 location investigation in this cycle.
- No Production runtime changes, APK deployment or release merge.
- No new U01–U39 audit items.

## 6. Approval boundary

This proposal is ready for review only. It does **not** authorize code edits, commits, PRs, CI/AVD runs, APK builds/installs or real-device tests. Implementation should begin only after the user approves the batch scope and the current Integration HEAD is revalidated.


## Addendum — WP1/WP2 file-level plan

The detailed, current file list and red/green test matrix are maintained in `docs/repair-reviews/REAL_DEVICE_WP1_WP2_FILE_TEST_PLAN_20270101.md`. It supersedes the earlier static Path snapshot suggestion: current receive-time enumeration is fresh per datagram and incurs no periodic idle polling. It also records the `DF_RESCUE_DB_PATH` documentation/code mismatch and separates WP2A stable identity from WP2B trusted re-pair/Outbox migration.
