# ZL-03 Batch A Acceptance Review — 2026-12-23

## 1. Acceptance scope

Batch A scope: **low-cost enqueue validation + per-target packet-build admission**. This review accepts only Batch A. Outbox wake scheduling, ACK-window rebuild/cache and FileLogger I/O remain separate batches.

- Production baseline: `feature/lan-p2p-v2-only` at `99b4010e7b07d2082f4c24118481275a160a815b`.
- Candidate branch: `test/zl03-batch-a-20261223`.
- Final candidate HEAD: `bd45f12aa40428142f24af1d430aad684cda1dbb`.
- Final CI: Run **#4273**, ID `51261595705`, 8/8 jobs success.
- Production runtime: unchanged; candidate not merged; no PR/installation/device action.

## 2. Code change

1. UI enqueue validation now performs UTF-8 scalar/byte/fragment-boundary checks without constructing fragment packets.
2. A bounded worst-case authenticated-fragment envelope estimator preserves the 1200-byte UDP limit and maximum-recipient-ID budget. It does not split, hash, Base64-encode, build JSON packets or calculate HMAC.
3. The send path snapshots route candidates first, then performs short/fragment packet construction only for targets that pass ACK, attempt-budget and same-endpoint retry-cooldown admission.
4. A changed verified endpoint can bypass the same-endpoint cooldown without resetting the durable attempt budget.
5. The final transactional `markAttempt()`, Path/RouteBinding, Socket/Listener Lease and generation gates remain authoritative. Pre-build admission is a resource filter, not send authorization.
6. ACK wait membership is limited to successfully built targets. Route refresh decisions use route-candidate state, not merely the count of build-admitted targets.

## 3. Code cost and scope

Compared with the production baseline:

- 16 files changed: **+1,254 / -137 lines**.
- Production Java: 6 files, **+405 / -114**, net +291.
- Tests: 9 files, **+848 / -23**, net +825.
- CI workflow: 1 line added to include `test/**` branches.

Largest production changes:
- `TrackingService.java`: +188 / -90.
- New `LanChatTargetBuildAdmission.java`: 79 lines.
- `LanP2pProtocol.java`: 71 lines for the bounded envelope estimator.
- `LanP2pFragments.java`: +38 / -21.
- `LanChatStore.java`: +13 / -3.
- `LanChatRetryPolicy.java`: +16.

No database schema, protocol wire fields, new dependency, thread, timer, poller, scanner or FileLogger change. No Outbox wake-policy or ACK-window cache change.

## 4. Deterministic behavior evidence

- **Short mixed targets:** a real `TrackingService` send admits/builds only the routable, due, non-ACKed target. No-route, ACKed, same-endpoint cooldown and exhausted-budget targets do not enter packet construction or consume attempt budget.
- **Long mixed targets:** only the eligible target reaches the fragment builder; its seven fragments are observed as actual UDP datagrams on the Path B loopback receiver. The long test waits for fragment admission and uses a bounded 8-second receive timeout.
- **Changed endpoint:** a different verified endpoint is immediately eligible while the old endpoint's cooldown remains in force; attempt count is not reset.
- **Enqueue:** valid short-message entry no longer runs a fragment preflight builder; oversized/invalid input is rejected before Outbox admission and before packet/HMAC construction.
- **ACK race:** `ackBetweenBuildAdmissionAndAttemptReservationRejectsNewDispatch` proves that the builder callback ran, then an ACK committed before `markAttempt()`, so the final transaction gate prevents dispatch and leaves attempt_count unchanged. This E2 test uses synthetic builder/dispatch counters, not a real packet or UDP send; actual packet construction and UDP are covered separately by the E3 service tests. The opposite ordering remains covered by `ackCommittedAfterAttemptReservationMayStillAllowAlreadyReservedDatagram`.
- **Path fallback:** Path A is made to fail through the production dispatch path; Path B forwards real UDP datagrams to a loopback receiver. This is same-process, test-controlled socket I/O, not independent-process or physical-device verification.

The legacy algorithm reference fixture quantifies the test scenario: four non-ACK targets produce four short builder calls for a short message; for a long message, four short attempts plus four fragment builds (28 fragment packets). The new service path produces one short build for the short case, and one short attempt plus one fragment build (7 fragments) for the long case. These are deterministic fixture counts, not CPU or energy measurements.

## 5. Old-implementation red control

A temporary negative-control checkout ran the old `TrackingService` send implementation with only three test-counter instrumentation calls added. Its `TrackingService.java` blob was `7d11633...`; the production baseline blob was `b344abf...`. The diff between them was three added instrumentation lines and no deleted lines; the old preflight and unfiltered target-build logic remained intact.

- Negative-control commit: `ecd191660b04891f8c0d9fcc54d4b4880be75fd9`.
- Run **#4267**, ID `51258547532`.
- Android unit suite: 524 tests, 3 expected failures:
  - `mixedTargetsBuildOnlyEligiblePeerAndUseRealPathAToPathBDispatch`
  - `singleArgumentUiEntryPersistsAndAutomaticallyFallsBackFromPathAToPathB`
  - `singleArgumentUiEntryRejectsOversizedBodyBeforeOutboxAdmission`

The three failures are the intended red signal: old code prebuilds ineligible targets and performs the full fragment-builder preflight. The candidate branch was then restored to the final fixed HEAD.

## 6. Final green CI

Run **#4273**: `https://github.com/shua00/rebackmyphone3/actions/runs/51261595705`

- 8/8 jobs completed successfully.
- Python: 614 tests, 1 skipped.
- Windows Socket Binding: 14 tests, 1 expected platform skip.
- Three-node simulator: Windows 57, Ubuntu 57.
- Rescue2 diagnostic reference model: Windows 15, Ubuntu 15.
- Android `testDebugUnitTest`, `assembleDebug` and `assembleRelease -PincludeDiagnostics=false`: success.
- Artifact `app-diagnostic-and-slim-apks`: ID `17632892745`, 835,315 bytes.
- Artifact URL: `https://github.com/shua00/rebackmyphone3/actions/runs/51261595705/artifacts/17632892745`.

Intermediate failures were not hidden: #4268 exposed an insufficient receive timeout in the long-fragment integration test; the test now waits for fragment admission and uses an 8-second bounded receive timeout. #4269 exposed an existing API25 callback rollback test racing automatic startup registration; the test now disables startup registration before explicit fault injection. Both were followed by the final green #4273.

## 7. Acceptance matrix and limits

| Acceptance item | Result |
|---|---|
| Root cause confirmed | PASS |
| Candidate code path verified | PASS |
| Old implementation red control | PASS |
| Final candidate CI | PASS |
| Same-process real UDP / Path A→B | E3 PASS |
| ACK-before-attempt transactional gate | E2 PASS |
| Independent OS process / physical device | INSUFFICIENT EVIDENCE |
| CPU time / battery / energy | NOT MEASURED |
| Production merge / deployment | NOT AUTHORIZED / NOT DONE |

Batch A is **candidate-verified**, not production-merged. No APK was installed and no physical-device, Armbian or energy test was run.

Remaining ZL-03 work:
- Batch B: per-target Outbox nextEligibleAt/wake scheduling.
- Batch C: ACK-window full-fragment rebuild and safe bounded reuse.
- Batch D: FileLogger file-I/O batching/cleanup cadence, preserving logs and retention semantics.


## 8. 权威文档同步的树基线纠正记录

文档同步过程中曾误用临时负向对照提交的 tree 作为生产分支文档提交基树，产生一个短暂中间提交 `accb636f8449505f34a4765310d4b01a714dc1ab`，其树包含非生产 runtime/test/workflow 文件。回读 compare 发现后，立即以生产基线 `99b4010e7b07d2082f4c24118481275a160a815b` 重新构建 docs-only tree，并将 clean commit `439c9e064eb6232f91a0f195961d4b426fc67f79` 的 parent 直接设为该生产基线；后续仅追加 docs-only commits。错误中间提交不在当前生产分支 ancestry 中。

- 临时树 run #4271 失败；恢复生产代码树后的 #4272 为 8/8 success。
- 当前生产 HEAD `bf8afdab8c7dfff5c57e8030c37497da720cc794` 相对生产基线只变更 13 个 `docs/` 文件，非 docs 文件数为 0。
- 未合并候选 runtime、未部署、未安装 APK、未进行设备操作。

该纠正已通过当前分支文件清单和基线 compare 复核；本节保留该过程记录，不把临时中间提交描述为最终状态。
