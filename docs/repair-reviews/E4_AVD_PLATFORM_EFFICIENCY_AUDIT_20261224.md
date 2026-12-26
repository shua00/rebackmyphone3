# E4 AVD Platform Efficiency Audit — 2026-12-24

## Status

P0 read-only workflow audit, initial baseline. No runtime, test, or workflow changes are included in this batch. This report is committed only to `integration/device-finder-mainline`; the authoritative production branch is untouched.

The audit uses GitHub Actions run/job/step timestamps and the current workflow definitions. Durations below are elapsed wall-clock times rounded to the nearest second. They are not runner CPU time and may include hosted-runner scheduling or external download time.

## Evidence set

| Purpose | Run | Result / tested SHA |
|---|---:|---|
| Gate0 dual-AVD direct UDP topology | #4509 / 51500629791, attempt 3 | success; `a24d56be6d7ba0e6b84a1c41a928e8ae66a98f4b` |
| Main build baseline | #4518 / 51511896414 | success; `bbd2388e7461faa559a05b59abe7145b4764cbf8` |
| Main build baseline | #4519 / 51512513404 | success; `1cca734879a509ce52f1b8593d098f4bb267b25b` |
| Gate1 actual production delivery | #10 / 51511850752 | still in progress at audit; `527e3dda11a715a991dbe6c4832d6dcf8316df56` |
| Gate1 packet-counter diagnostics | #13 / 51514377744 | still in progress at audit; `66f4451f928b99981708f2032b8d8233ce77a94c` |

Gate1 #10 and #13 are kept distinct. Their step 10 production-delivery stages were still running; no end-to-end test duration or final result is inferred.

## Measured timing

### Gate0 dual-AVD topology smoke — Run #4509, attempt 3

The Android dual-AVD job ran from 03:28:22Z to 03:31:39Z (3m17s).

| Step | Elapsed |
|---|---:|
| Gradle setup | 3s |
| Install headless Emulator host libraries | 18s |
| Install Emulator + API 30 image | 43s |
| Build Debug app + instrumentation APKs | 49s |
| Create two AVD definitions | 2s |
| Boot both guests + direct UDP echo test + instrumentation | 1m16s |
| Post-job cleanup | ~3s |

The measured environment/toolchain installation and APK build total 1m50s, about 56% of the 3m17s job. The combined guest boot, readiness, install, and UDP test step is 1m16s; the current workflow does not separately time those subphases.

### Main Build workflow — Runs #4518 and #4519

- Run #4518 total workflow elapsed: 3m39s; Android build job: 2m12s.
- Run #4519 total workflow elapsed: 3m18s; Android build job: 1m55s.
- In #4519, the Gradle Build APK step took 1m40s; setup Gradle took 3s; unit-test report upload took 2s; APK upload took 2s.

These runs show the ordinary build lane is already around 3–4 minutes end-to-end. It should not be coupled to a full dual-AVD lifecycle for every code change.

### Gate1 — Run #13 timing snapshot

At the audit snapshot, the Gate1 job had started at 05:04:13Z. The following completed phases were measured:

| Step | Elapsed |
|---|---:|
| Install headless Emulator host libraries | 22s |
| Install Emulator + API 30 image | 48s |
| Build Debug app + instrumentation APKs | 59s |
| Create two AVD definitions | 3s |
| Run production UDP delivery | still in progress |

Run #10 showed similar setup/build times: host libraries 17s, Emulator/image install 46s, APK build 1m09s, AVD definition creation 2s. Its production-delivery step was also still in progress at the snapshot.

## Findings

1. **The largest immediately measurable avoidable cost is repeated toolchain/image setup.** Each Gate0/Gate1 run installs host libraries and invokes sdkmanager for Emulator, platform-tools, API 30 and the system image. In the measured Gate0 run this costs 61s before APK build; Gate1 #13 costs 70s.
2. **APK compilation is a material fixed cost.** Gate0's APK build took 49s; Gate1 #13 took 59s. This is justified when the tested source changes, but should not be repeated for workflow-only or diagnostics-only changes unless those changes affect build inputs.
3. **AVD definition creation is not the bottleneck.** It took 2–3s. The expensive portion is booting, configuring, installing packages and executing instrumentation, currently grouped into one shell step.
4. **Current workflow separation is partly good already.** Gate0/Gate1 are separate workflows from the main build, and ordinary build validation runs without dual AVDs. Preserve this separation.
5. **The same repository currently has two Android AVD lanes in the main build workflow (single-AVD process/SQLite isolation and dual-AVD topology smoke), plus the dedicated Gate1 dual-AVD lane.** These lanes serve different acceptance purposes, but each independently sets up Android tooling and emulator environments. A future consolidation should reuse common setup logic, not collapse distinct assertions.
6. **The present instrumentation step is an observability blind spot.** Boot, Wi-Fi readiness, network isolation, APK installation, Receiver readiness, Sender execution, ACK wait, and cleanup are not individually timed. Therefore current data cannot yet tell whether slow runs are caused by guest boot, service startup, network readiness, or protocol timeout.
7. **The Gate1 workflow has a 35-minute job timeout.** Since #10/#13 were still in their production-delivery step at the snapshot, their actual end-to-end durations and terminal outcomes must be collected before drawing conclusions about protocol-stage cost.

## Recommended optimization order (no implementation in this audit)

1. **Instrumentation-only timing first:** add timestamps/phase durations around AVD boot, guest boot-complete, Wi-Fi/IP readiness, firewall setup, APK install, Receiver ROLE_READY, Sender test, Receiver completion, and artifact upload. Preserve the current assertions.
2. **Avoid duplicate Android work on irrelevant changes:** inspect path filters and trigger relationships so docs-only or diagnostics-only changes do not trigger unnecessary APK builds or emulator suites. Do not suppress required validation for app/runtime/test changes.
3. **Measure SDK/image cache value before changing behavior:** GitHub-hosted runners are fresh machines; Gradle cache does not automatically cache Android SDK/system-image packages. Compare cache restore/save time, hit rate, and integrity before adopting an SDK cache.
4. **Separate build artifact production from device execution:** when the exact tested commit and APK digest are bound together, downstream AVD jobs may consume the same artifact rather than compile independently. Do not reuse artifacts across different SHAs or unverified builds.
5. **Reuse a pair of guests for a suite, not across unrelated workflow runs by default:** execute multiple compatible test cases in one controlled AVD session. Reinitialize app data and service state between cases, and retain clean-boot tests for lifecycle-sensitive acceptance.
6. **Keep acceptance tiers:** unit tests first; single-AVD process/database tests when needed; dual-AVD network/protocol tests only for cross-device behavior; physical devices for OEM/hardware/network cases AVD cannot represent.

## Not yet measured / next P0 evidence

- Gate1 #10 and #13 terminal status, logs, artifacts, and total duration.
- Exact durations within the combined emulator/instrumentation shell step.
- AVD guest boot versus APK installation versus app/service readiness.
- Artifact sizes and upload time distribution.
- Cache hit/miss and actual downloaded bytes.
- Median and spread across repeated clean runs; one run per workflow is not a stable performance baseline.

## Batch boundary

This is a read-only audit report. No production code, tests, workflow YAML, build configuration, AVD settings, branch topology, or device state was changed. No workflow was cancelled or rerun. P0 remains IN_PROGRESS until the Gate1 runs are terminal and missing phase timings are instrumented or otherwise evidenced.


---

## 2026-12-26 Addendum — F49 Gate Completion and AVD Tool Follow-up

### New terminal evidence

| Lane | Run | Exact head SHA | Terminal result |
|---|---:|---|---|
| Build APK #4636 | `51893082582` | `58eb95bc33d2544e2a2a564d9e9f8f3c5a7d305b` | success; 10/10 Jobs |
| E4 Gate 1 #135 | `51893082578` | `58eb95bc33d2544e2a2a564d9e9f8f3c5a7d305b` | success; 1/1 Job |

Build artifact `17890521736` contains 100 JUnit XML suites: 656 tests, 0 failures, 0 errors, 0 skipped. F49's `TrackingServiceReportFailureIsolationTest` is 1/1 passing.

Gate1 artifact `17889749134` confirms both sender and receiver roles passed `productionLongMessageDeliveryAcrossIndependentAvds`; sender instrumentation elapsed 20.301s, receiver 17.515s. The suite also passed AVD-N1 Wi-Fi loss/recovery (4.471s) and AVD-N2 callback-burst stability (28.072s). Each of the two sequential 2700-byte messages is asserted as nine fragments, with durable ACK bitmap `111111111`, authenticated final ACK, exact receiver Inbox body, and zero partial fragments. Gate0 topology smoke sender/receiver instrumentation elapsed 0.052s / 1.831s. Process/SQLite isolation Job also succeeded.

### Tool applicability and gap

F49's unique HTTP 503 control-flow isolation is directly and deterministically covered by the Robolectric local-HTTP fixture; duplicating that fixture in AVD would add setup cost without adding hardware/network coverage. The same-SHA Gate1 run remains broad production UDP/network regression evidence, not an HTTP 503-specific AVD test.

The current E4 harness is functionally substantial and already captures network/process/log diagnostics. The remaining measurable gap is **phase-level observability**: parts of boot, network readiness, APK install, receiver readiness, production delivery and cleanup are bundled into long workflow shell steps. Instrumentation test durations alone do not identify which setup phase causes run-to-run variance.

### Next tooling batch: AVD-TOOL-01

Implement instrumentation-only phase timing in the existing Gate1 workflow:
1. AVD boot and guest boot-complete;
2. Wi-Fi/IP/network readiness;
3. APK install on both guests;
4. receiver role configuration and `ROLE_READY`;
5. sender production delivery and durable completion;
6. receiver Inbox/finalization;
7. N1 Wi-Fi loss/recovery;
8. N2 callback burst;
9. teardown/cleanup;
10. artifact upload/job total where available from Actions metadata.

Emit a machine-readable timing artifact and concise Job Summary. Preserve the existing test assertions, production code path, timeouts, diagnostic-on-failure behavior, cold-boot isolation and guest cleanup. Do not add another harness, reuse guests across independent runs, or optimize SDK caching before measurements justify it. Run the complete Build APK and Gate1 workflows to terminal state after the tooling patch. No production runtime change is part of this tooling batch.


---

## 2026-12-26 Addendum — AVD-TOOL-01 Terminal Verification

### Workflow changes and terminal runs

The existing E4 Gate1 workflow now writes `e4-gate1-phase-timings.tsv`, publishes a Job Summary, and uploads the timing file with its existing diagnostics. It records boot/readiness, network/route readiness, APK install, Gate0 topology preflight, production receiver readiness, sender durable delivery, receiver full lifecycle, receiver completion join, N1, N2, and best-effort cleanup. No app runtime or test assertion was changed.

| Run | Commit | Result | Evidence |
|---|---|---|---|
| #136 / `51895265053` | `27c54e6b1647a86b9997f18a8399fcc98a6e96d6` | success, 1/1 Job | first timing artifact `17890499699` |
| #137 / `51895876630` | `d2743a98acaa408f0a0a13fd699052fcb89340c3` | failure before production tests | AVD sender Wi-Fi peer route was not installed; strict topology check correctly stopped the run |
| #138 / `51896429838` | `d548b96d9c629dcd15b39c17b577121686469925` | success, 1/1 Job | final diagnostics + timing artifact `17892116083` |

The #137 route-readiness failure did not recur on #138 with no production-code or route-assertion change. It is recorded as an AVD environment readiness transient, not as evidence to weaken the topology gate. The workflow's artifact glob was expanded so future peer-route failure snapshots are retained.

### Final phase timing baseline (Run #138)

| Phase | Duration (ms) |
|---|---:|
| AVD boot + guest ready | 32,140 |
| Guest network + peer route ready | 13,053 |
| APK install on both guests | 1,981 |
| Gate0 direct guest UDP preflight | 4,609 |
| Production receiver startup + ROLE_READY | 1,140 |
| Production sender delivery + durable ACK | 20,864 |
| Production receiver role total | 22,257 |
| Receiver completion join after sender | 11 |
| AVD-N1 Wi-Fi loss/recovery | 5,533 |
| AVD-N2 NetworkCallback burst | 29,064 |
| Cleanup (best effort) | 3,009 |

Instrumentation durations: sender 20.188s; receiver 17.345s; N1 4.443s; N2 27.829s. The receiver full-role metric is separate from the post-sender join time, avoiding a misleading near-zero receiver duration.

**AVD-TOOL-01 is CLOSED.** Keep collecting phase timings on future Gate1 runs. Do not adopt SDK caching, cross-run guest reuse, or additional optimization until repeated clean-run data demonstrates a bottleneck. No production runtime change was included.
