# Device Finder — WP1 / WP2 File-Level Change and Red/Green Test Plan

**Status:** Read-only implementation plan. No code change or implementation authorization.  
**Integration source baseline checked:** `5c45c22ba3ce2c23a0a5d2d784e4924148007f99`  
**Production runtime remains frozen:** `815e646ed6a6fa73601e24daaa037cc265a458ca`  
**Parent analysis:** `REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`  
**Parent proposal:** `REAL_DEVICE_REPAIR_BATCH_PROPOSAL_20270101.md`

## 1. Corrections and new source facts

### 1.1 Do not replace per-datagram Path resolution with a static startup snapshot

At the checked Integration HEAD:

- `rescue2.py:1415-1420` captures `interface_paths` for the startup beacon.
- `rescue2.py:1430` calls `recv_datagram_with_path(sock, 4096)` without a `paths` argument.
- `lan_p2p_network_paths.py:139-159` shows that when `paths is None`, Windows ingress resolution calls `enumerate_ipv4_paths()` at receive time.
- The UDP listener uses blocking receive; therefore this interface enumeration is triggered by an incoming datagram, not by an idle polling timer.

**Decision:** Keep the fresh per-datagram resolution in WP1. Do not pass the startup `interface_paths` tuple into the receive function. A static snapshot could become stale after Wi-Fi, VPN or adapter changes and would create a new regression. Any future cache optimization must have explicit OS network-change invalidation and a network-switch regression test. There is no current evidence that this per-packet active-traffic cost causes meaningful idle energy use.

### 1.2 Dependency failure and legitimate no-path state are currently conflated

- `lan_p2p_network_paths.py:63-79`: missing `psutil` and exceptions from `net_if_stats/net_if_addrs` return an empty tuple.
- `tests/test_lan_p2p_network_paths.py:73-74` treats missing `psutil` returning an empty tuple as the expected fail-closed behavior.
- `requirements-lan-p2p.txt` already declares `psutil>=5.9,<8`.
- `tools/package_python_component.py:44-109` packages the Python source closure but does not bundle third-party packages; its generated README does not provide an install command for `psutil`.
- `docs/PYTHON_SERVICE_BUILD_IDENTITY.md:79,102` describes `psutil` as optional/soft and says deployment may install it separately.

**Decision:** Keep fail-closed Path authorization, but expose distinct diagnostic states for dependency missing, interface query error, and a legitimate empty usable-interface set. Include the existing requirements file and install instruction in generated deployment packages. Do not vendor psutil and do not add it to `requirements-rescue2-admin.txt`; that file remains the optional cryptography/DPAPI admin dependency.

### 1.3 Windows UDP listener ownership risk

- `rescue2.py:1392-1400` sets `SO_REUSEADDR` before binding wildcard UDP port 8889.
- The field logs do not prove that two PC processes were bound simultaneously.
- The current socket option nevertheless does not establish deterministic single-process ownership on Windows.

**Decision:** On Windows, use `SO_EXCLUSIVEADDRUSE` before bind and do not use `SO_REUSEADDR` as the listener-sharing policy. If exclusive ownership cannot be established, fail with a clear diagnostic; do not silently fall back to a shared port. Preserve the appropriate existing non-Windows behavior. This is a code-risk closure, not a claim that concurrent binding was the proven field root cause.

### 1.4 PC database path documentation does not match implementation

- `rescue2.py:208` currently assigns `_CHAT_DEDUP_DB` directly to `chat_dedup.sqlite3` beside the script.
- `docs/PYTHON_SERVICE_BUILD_IDENTITY.md:64` says `DF_RESCUE_DB_PATH` can override the path.
- The checked `rescue2.py` does not read `DF_RESCUE_DB_PATH`.

**Decision:** Implement the already-documented environment override while preserving the current script-directory default when the variable is absent. Never auto-merge databases from different portable directories. A database move must preserve the entire SQLite file (peer identity, peers, dedup state, Outbox and ACK state), be performed with the service stopped, and have a backup/verification procedure.

### 1.5 Android identity mechanism and signing continuity

- `app/build.gradle:41-47` has a Release build type but no explicit stable Debug signing configuration.
- `.github/workflows/build.yml` runs `gradle assembleDebug` and uploads the diagnostic APK; no stable Debug keystore setup was found in the workflow.
- `TrackingService.java:2860-2870` reads `saved_device_id` from `device_finder_prefs`; if absent, it derives the ID from model plus the last four characters of `Settings.Secure.ANDROID_ID` and persists it.
- A signing change can prevent update-install; uninstall/reinstall clears app preferences. Because Android ID is signing/package scoped on modern Android, a signing-key change can then produce a different derived ID. This is a plausible mechanism consistent with the field evidence, not proven by the field logs; no APK certificate fingerprints were recorded in the supplied logs.

**Decision:** Stabilize only the diagnostic Debug signing identity used for trusted Integration field APKs. Keep Release/Production signing entirely separate. Do not change the Peer ID format or relax authentication as part of WP2A.

## 2. WP1 — PC Path/ACK and UDP listener ownership

### Files and intended boundaries

| File | Change boundary | Explicitly do not do |
|---|---|---|
| `rescue2.py` | Windows exclusive bind before port 8889; startup diagnostics separating bound socket, Packet Info availability, Path enumeration state and beacon result; preserve strict ACK sends | No `sendto()` fallback for authenticated ACKs; no chat protocol rewrite |
| `lan_p2p_network_paths.py` | Non-breaking diagnostic reason reporting for missing psutil, query exception, no usable interface, missing/truncated Packet Info, unresolved ifIndex/destination and Path send validation | Do not guess a subnet; do not authorize a Path from source IP alone |
| `tools/package_python_component.py` | Include `requirements-lan-p2p.txt` and generated `pip install -r requirements-lan-p2p.txt` instruction; record external dependency in manifest | Do not vendor third-party wheels or SQLite data |
| `docs/PYTHON_SERVICE_BUILD_IDENTITY.md` | Clarify psutil is required for full multi-interface Path/discovery capability, though the service may start degraded | Do not call it optional for full LAN capability |
| `requirements-lan-p2p.txt` | Existing `psutil>=5.9,<8` remains source of truth; likely no content change | Do not duplicate/version-drift the dependency |
| `requirements-rescue2-admin.txt` | No change | Do not mix the optional cryptography/DPAPI dependency with LAN Path requirements |
| `tests/test_lan_p2p_network_paths.py` | Add dependency diagnostics, exception, ifIndex=0, Packet Info truncation/missing, destination mismatch and fresh-after-network-change cases | Do not weaken fail-closed tests |
| `tests/test_rescue2_udp_listener_integration.py` | Verify HELLO ACK, chat ACK and fragment ACK use the exact ingress Path; add Windows exclusive-bind second-process case | Do not mock away the production bind/receive/send path in the acceptance test |
| `tests/test_python_component_package.py` | Verify package contains the requirements contract, manifest declares psutil, generated README gives install steps, and no DB is packaged | Do not include user databases or secrets |
| `.github/workflows/build.yml` | Extend existing `validate-windows-socket-binding` job to execute the Windows listener ownership/integration tests | No new workflow fan-out beyond the focused Windows gate |

### WP1 red/green matrix

| Case | Red proof against current code | Green acceptance |
|---|---|---|
| Missing psutil | Current API silently returns `()`; no distinct dependency diagnostic | Startup reports dependency missing separately from a valid empty interface set; no Path is authorized |
| Interface query failure | Inject exception; current result indistinguishable from no interface | Stable `interface_query_failed` reason; listener remains safely degraded |
| No usable LAN Path | Empty interface list | Explicit `no_usable_lan_path`; listener state is not mislabeled as dead |
| Windows Packet Info missing / CTRUNC | Inject no metadata or truncated control data | Packet may be recorded as unbound ingress, but cannot send an authenticated ACK |
| ifIndex/destination mismatch | Unknown index or destination | Deterministic rejection reason; no guessed interface |
| Interface changes | Startup Path differs from Path on next datagram | Receive-time enumeration resolves the current interface; no stale startup snapshot |
| Second Rescue2 process | Current Windows `SO_REUSEADDR` setup | First listener owns port; second process fails fast with actionable message |
| Authenticated HELLO / chat / fragment ACK | Current Path None produces ACK failure | All ACK classes use the same exact validated ingress Path; no fallback send |
| Deployment package | Current generated package omits psutil install instructions | Package contains pinned-range requirements file and clear install command; database remains external |

**Verification layers**
1. Unit tests for pure Path resolution and diagnostic reason mapping.
2. Windows CI for Winsock Packet Info, exclusive bind and real local UDP socket behavior.
3. Existing Python protocol/fragment tests for HELLO, chat and ACK behavior.
4. A future real Windows multi-interface LAN test is still required for full field acceptance. A Windows-hosted CI loopback test is not a substitute.
5. Android dual-AVD tests may verify peer challenge and chat protocol integration, but cannot prove Windows interface selection.

**Estimated cost:** 3 Python runtime/packaging files, 1 deployment contract document, 3 focused test files and a small extension to the existing Windows CI job. Planning estimate: ~100–180 runtime/packaging LOC plus ~120–220 test LOC. No periodic work is introduced; interface enumeration remains tied to packet arrival and startup/network activity.

## 3. WP2A — Stable identity across supported upgrades

WP2A is deliberately separated from identity migration/re-pair UX. It should be completed first.

### Files and intended boundaries

| File | Change boundary | Explicitly do not do |
|---|---|---|
| `app/build.gradle` | Add a dedicated diagnostic Debug signing config loaded from CI-provided keystore properties; use it only for Debug diagnostic APKs | Never reuse the diagnostic key for Release/Production |
| `.github/workflows/build.yml` | On trusted Integration branch builds, provision the dedicated keystore from protected CI secrets, sign diagnostic APK, print/verify certificate SHA-256 and publish it with artifact metadata | Never expose signing secrets to untrusted code; no secret in logs/artifacts |
| `rescue2.py` | Resolve `DF_RESCUE_DB_PATH` when set; otherwise preserve existing script-directory default; validate/create parent directory safely | No automatic merge of two existing databases |
| `docs/PYTHON_SERVICE_BUILD_IDENTITY.md` | Document actual default, environment override, single-instance/data-directory semantics, backup and stopped-service migration procedure | Do not imply directory changes preserve identity automatically |
| `tests/test_lan_p2p_core.py` | Retain and extend same-DB identity persistence; prove distinct DBs have distinct identities and copied DB preserves the original identity | Do not infer identity from IP, MAC or host name |
| New `tests/test_rescue2_db_path.py` | Test default path, env override, canonical path, parent failure and data preservation on explicit file move | No silent database copy/merge |
| New Android instrumentation test for `TrackingService.getUniqueDeviceId` | Verify persisted ID survives service/process restart and in-place diagnostic APK update on API30/API35 | Do not change the ID format in this batch |
| CI APK verification step | Assert the produced diagnostic APK certificate matches the expected configured fingerprint | Do not treat a successful build alone as proof of stable signing |

**CI prerequisites:** configure a dedicated diagnostic Debug keystore and protected secrets for keystore bytes/password/alias; store the public certificate SHA-256 as a non-secret expected value. If secrets are unavailable, a build may still run with a disposable local debug key for tests, but that artifact must be marked **not field-upgrade compatible** and must not be distributed as the field APK.

### WP2A red/green matrix

| Case | Red proof against current code | Green acceptance |
|---|---|---|
| Debug signing | No explicit stable Debug signing config in current Gradle file/workflow | Consecutive trusted Integration artifacts have identical expected certificate fingerprint |
| Update install | Install APK A then APK B with `adb install -r` on API30/API35 | Update succeeds without uninstall/data clear; saved Peer ID remains identical |
| Process restart | Restart service/process | `saved_device_id` remains identical |
| PC default DB | No env override in current `rescue2.py` despite documentation claim | With env absent, old script-directory DB path is unchanged |
| PC configured DB | `DF_RESCUE_DB_PATH` currently ignored | Two supported upgrades using same configured DB retain the same Peer ID and Outbox |
| Explicit DB move | Copy the full existing DB to the configured location with service stopped | Peer ID, peer table, dedup and pending Outbox/ACK state remain intact |
| Separate portable directories | Different default DB locations | They remain separate identities; no automatic merge or IP-based substitution |

**Estimated cost:** 2 build/config files, 1 Python runtime file, 1 deployment contract document, 2–3 test files and CI signing verification. Planning estimate: ~70–140 runtime/build/config LOC plus ~100–180 test LOC. No background scanning, polling or new wake source.

## 4. WP2B — Trusted re-pair and old Outbox recipient continuity (separate approval gate)

This is **not part of WP2A implementation**. It requires a separate security/product design review before code changes.

Current Android `LanChatStore.enqueueWithRecipientSnapshot()` freezes recipient Peer IDs. A new Peer ID at the same IP does not become the old recipient, by design. This security property must remain.

If continuity of old queued messages after a trusted reinstall is required, WP2B must define:
- explicit local user confirmation of old identity → new identity replacement;
- authenticated proof that the new endpoint controls the intended device/relationship, not merely the same IP;
- clear handling of old Peer ID revocation/alias and replay resistance;
- atomic recipient-binding migration that preserves message bodies, fragment ACK bitmap, final ACK history and TTL;
- rollback and audit behavior if either side rejects or the migration is interrupted.

**Forbidden:** automatic migration based on IP, port, device model, MAC address or display name; accepting a new Peer ID in response to an old directed challenge; silently rewriting frozen recipient snapshots.

Only after a separate WP2B design is approved should `TrackingService.java`, `LanChatStore.java` and related pairing UI/schema be added to the implementation scope.

## 5. Recommended delivery order and gates

1. **WP1 first:** it directly blocks PC route verification and group chat. Build red tests, implement the narrow Path/dependency/socket ownership fixes, then run Python Linux+Windows tests and the existing complete CI gates.
2. **WP2A second:** stabilize the identity substrate and deployment DB path. Verify signing certificate and Android update-install on API30/API35, and PC DB persistence.
3. **WP2B only if still needed:** separately design and approve trusted re-pair/Outbox continuity. No automatic identity migration.
4. Do not combine WP1 and WP2A into one large commit if that obscures failure attribution. They can share one scheduled verification round only if the implementation is explicitly authorized and all jobs are allowed to finish.

## 6. Scope and current authorization

- This document is a read-only plan only.
- No code, tests, workflow, build configuration, APK or database has been modified.
- No CI/AVD was triggered and no branch/PR was created.
- Production runtime remains frozen.
- No PC operation or field reproduction is requested from the user.
- Note 8 location investigation remains excluded.
- U01–U39 audit closure remains a separate workstream.
