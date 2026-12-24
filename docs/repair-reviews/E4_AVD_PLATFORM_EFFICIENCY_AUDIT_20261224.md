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
