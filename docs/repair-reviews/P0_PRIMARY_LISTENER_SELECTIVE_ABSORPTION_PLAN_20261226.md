# P0 Primary Listener F48-F51 选择性收敛切分（2026-12-26）

> 状态：源码差异复核与依赖拆分完成；READ-ONLY；无 runtime/test 修改；不构成吸收授权。
> Integration code baseline：`69a035faad62d96dd06499d46d29d7de0b2d80d0`。
> Current Integration docs HEAD at review: `ebe9f4f9c75605df3bae4a3f7571e2f7b9323b1c`（仅 docs 追加）。
> Source refs:
> - Integration `TrackingService.java` SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`
> - P0 `fix/p0-ts-net-01-primary-ingress-lease-20261203` TrackingService SHA `42b94d5f778d8e567b11dfa28399823b935f502e`
> - Cross-Platform `test/stage0-cross-platform-faults-20261218` TrackingService SHA `8aeaad3e948101b33b96a433397d3ed4d30f9d61`

## 1. 为什么不是吸收整个 P0 分支

P0 是与 Cross-Platform 平行分叉的候选，不是 Cross-Platform 的祖先；146 branch-only commits / 17 net changed paths 是历史差异规模，不是 146 个可吸收功能。Cross-Platform 已包含部分相同的 F46/F47 行为，但 P0 仍有 F48-F51 的独有或更正语义。应按 feature slice 提取，禁止 cherry-pick 146 commits、覆盖 TrackingService 整文件或将 P0 标记为已被 Cross-Platform 完整覆盖。

## 2. 四项增量与当前差异

| Feature | 当前 Integration 事实 | P0 增量 | Cross-Platform 对照 | 初步处置 |
|---|---|---|---|---|
| F49 HTTP/report 与 LAN Listener 解耦 | `sendReport()` 连续失败路径仍调用 `triggerRescueListener()` | 删除 HTTP failure 对本地 UDP Primary 的无因果唤醒；保留 remote-config/report retry | 仍有同类 trigger | 独立小改动候选 |
| F50 MulticastLock 时序 | Primary 启动较早 acquire，位于 DispatchContext/Ingress Lease capture 之前 | 在 exact ingress Lease/DispatchContext capture 且 currentness 验证后、Thread.start 前 acquire | 仍在 capture 前 acquire | 独立资源时序候选 |
| F51 failure accounting / stop intent | cleanup/revoke 调用 `requestStop()` 后才读取 `isStopRequested()`，普通真实失败也被误判为 intentional stop，failureCount 不增长 | cleanup 前快照 external stop intent，再做 exact Owner/Lease/Generation 复核和 failure accounting | 也有相同顺序 bug；MAX_FAILURES/NO_RETRY 因而不可靠 | 高风险逻辑候选，需先完善竞态测试 |
| F48 absent Primary event wake | 完整 PathPlan refresh、Wi-Fi fingerprint unchanged、Hotspot event 均不保证唤醒缺失 Primary | 仅在完整 PathPlan 已发布、存在合法 Primary 且 Listener 缺失时，由 Network/稳定 Hotspot event 触发一次 admission | 有更完整 coalesced Path Reconcile/稳定 AP 状态过滤，可作设计参考；不直接复制 P0 receiver | 依赖 PathPlan/Admission 前置条件，后置处理 |

## 3. 相关但不属于 P0 独有增量的前置项

- **F46 Thread.start failure recovery**：当前 Integration start catch 清理后直接 rethrow；P0 与 Cross-Platform 都有恢复方向。需可注入 Thread factory/start seam 和单一有界 retry。
- **F47 pre-start Path Generation handoff**：当前 attachThread=false/startAllowed=false 清理后 return；P0 与 Cross-Platform 都有 generation-checked re-trigger。Cross-Platform 有 deterministic runtime handoff test，当前 Integration 缺失。
- **F07 single replaceable retry scheduler**：当前 Primary retry 仍有匿名 Handler Runnable；需统一 pending identity/cancel/execute-time identity，不能新增第二套周期 scheduler。
- **F02 complete PathPlan/Primary Admission**：F48 不得在 pathless/incomplete plan 上启动 Listener。当前主线仍有 Admission/PathPlan 缺口，必须先确认合法 Primary 的唯一来源和完整计划 gate。
- **F51 与 F46/F07 依赖**：若 failure accounting 不能正确识别 genuine failure，F46 的 retry budget 和 NO_RETRY 行为没有可信语义。

## 4. 推荐的小到大适配顺序

### Slice 1 — F49（最小、低耦合）

只移除 `sendReport()` failure branch 对 `triggerRescueListener()` 的调用；保留 report retry、remote config fetch、HTTP 状态和现有异常处理。

必需测试：
1. Primary Listener 缺失时注入 HTTP/report failure，不触发 Primary admission。
2. remote config/report retry 仍按原逻辑执行。
3. Network/Hotspot/Path 事件仍能正常触发 Listener lifecycle，不受本改动影响。

### Slice 2 — F50（独立资源时序）

只调整 MulticastLock acquire 时点：DispatchContext/Ingress Lease capture 成功且 current 后、Thread.start 前；不在 Path Write Gate 内 acquire，不改变 Listener identity 或 socket bind 顺序。

必需测试：
1. Admission reject、Socket bind failure、Lease capture failure 不 acquire。
2. 正常路径只 acquire 一次且发生在 Thread.start 前。
3. destroy/retire 释放 exactly once。
4. Path A→B handoff 不误释放新 Instance 的锁。

### Slice 3 — F51（失败计数与 owner/generation 原子语义）

不能只复制 P0 的 `stopRequestedBeforeCleanup` 一行。需要 cleanup 前快照 external stop intent，并在适当同步边界复核 captured Generation、Service、active Primary slot、Owner/Lease identity，防止旧 Listener 的迟到 finally 污染 replacement retry budget。

必需测试：
1. genuine recv/bind/Lease failure：cleanup 前 stop=false，cleanup 后只记一次 failure。
2. destroy/intentional handoff：不记 failure。
3. old Listener delayed finally 在 replacement READY 后执行：不增加 replacement failureCount。
4. 连续真实失败达到 NO_RETRY 后不再安排 retry，等待 Path Event。
5. 新 Path Generation / 成功 ingress 按既定语义 reset budget。
6. 已出队旧 Runnable 在新 admission/destroy 后 identity check no-op。
7. 任意时刻只有一个 replaceable retry，无周期轮询。

### Slice 4 — F46/F47/F07（Listener 启动恢复闭环）

在 F51 failure semantics 可用后，增加 Thread.start failure recovery 和 pre-start handoff re-trigger。使用窄测试 seam，不把大段 TrackingService 复制过来。

必需测试：
- Thread.start 抛错后 Owner/Lease/Socket/MulticastLock 全部清理；
- same generation genuine failure 只消耗一次 retry；
- generation 已变化则完成一次 handoff admission，不给旧 generation 记失败；
- attachThread=false / startAllowed=false 时，generation changed 才重新 admission；
- Service destroy 后不重启；
- stale retry 不得抢占 replacement listener。

### Slice 5 — F48（事件唤醒缺失 Primary）

在 F02 complete PathPlan/Admission 和 coalesced reconcile 语义具备后再做。优先使用 Cross-Platform coordinator 设计，不复制 P0 整个 receiver 方法。

必需测试：
- unchanged Wi-Fi fingerprint + complete plan + Primary missing → exactly one admission；
- stable Hotspot event + new AP Path + Primary missing → exactly one admission；
- stable existing Primary + duplicate callbacks → no socket/lease churn；
- ENABLING/DISABLING/UNKNOWN → no admission；
- incomplete/no usable LAN plan → no pathless listener；
- maintenance executor rejection → bounded coalescing，不引入 periodic scan。

## 5. 设计不变量与禁止事项

- Path Generation、Listener Lease、Peer Route 仍是独立概念。
- Primary Listener 只能由完整、当前、可验证的 PathPlan/Admission 决定；不能以 HTTP failure、任意外部错误或旧 snapshot 启动。
- 旧 Listener 的迟到 failure tail 不得撤销或污染新 Owner/Lease/Generation/backoff。
- 不引入 1 秒轮询、永久 watchdog、重复 timer 或无界 Handler Runnable。
- 不扩大 TrackingService 的职责；优先提取 retry coordinator / admission decision 等内聚职责和窄接口。
- 不覆盖整个 TrackingService，不整分支合并，不改变生产权威分支。

## 6. 当前建议

最小下一批从 **F49** 开始，因为它独立、变更面小、可明确证明不再把 HTTP reachability 与 LAN Listener 生命周期耦合。F50 可作为相邻小批次；F51/F46/F47 必须作为带竞态测试的生命周期闭环；F48 最后等待完整 PathPlan/Admission 依赖。

本文件是审查/实现切分建议。真正开始任何 runtime 修改前，需用户明确批准相应 slice；每个实现批次完成后集中提交，并将全部 CI Jobs 跟踪到终态。


## 7. F50 completed; next P0 slice is F51 dependency review (2026-12-26)

### F50 closeout
F50 now has CI_VERIFIED / AVD_VERIFIED evidence:
- Build Run 51901351299 on runtime baseline 43938e777c6c56c414f623357f9ff163e307243c: success, 10/10 Jobs.
- E4 Gate 1 Run 51905571090 on diagnostic-only HEAD 9c36de33b75b7caafd31d68b324ea22406a79f4c: success; Job 160478760357 all steps passed.
- Artifact 17895267391, SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f.
- Receiver lock owner assertion true at ROLE_READY; Sender role held=false is expected. Production delivery, receiver restart recovery, lease-revoke ACK persistence, N1 and N2 passed.
- Physical device/OEM/Doze evidence remains outstanding; no production synchronization.

### Next P0 review
Proceed with F51 failure accounting and its dependency-connected F46/F47/F07 lifecycle contract. Start read-only: compare current Integration source to P0 candidate, identify exact ownership/generation/lease semantics, and specify race tests for genuine failure vs intentional stop, stale Listener finally vs replacement, retry-budget accounting, and queued retry identity. Do not implement until the exact slice is separately authorized.

F48 remains downstream of complete PathPlan/Primary Admission. F49 and F50 are not pending implementation slices. F60/F61 are separate test-only candidates and are not prerequisites for this P0 review.


## 8. Currentization update: F50 complete, F51/F46/F47/F07 require adaptation (2026-12-26)

F50 is CI_VERIFIED / AVD_VERIFIED; see Section 7 and the cumulative ledger. The P0 branch remains a parallel feature source, not an integration base.

Latest comparison at review start:
- Integration HEAD 0e6ef033aebc4ecd0221542e947ae516830336de; TrackingService Blob fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104.
- P0 HEAD 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648; TrackingService Blob 42b94d5f778d8e567b11dfa28399823b935f502e.
- Merge-base 74cce04635644a6e783254684bf1a93cfd835304; P0 ahead 146 / behind 1382.

Current Integration defects/deltas:
- F51: stopRequested checked after revoke has set it, suppressing genuine failure accounting.
- F07: anonymous delayed Handler callback; no replaceable callback identity.
- F46: Thread.start failure cleanup then rethrow, without bounded recovery.
- F47: pre-start attach/startAllowed failure can return without generation-changed handoff.

P0 has static source-contract checks (12 cases) but no inspected deterministic Java race tests for these behaviors. Backoff arithmetic test is identical on both branches. Adaptation must preserve Integration F50 owner-aware MulticastLock release. Status REVIEWED / ADAPTATION_REQUIRED; no runtime changes until exact slice authorization.


## 9. F02 closed; F48 dependency gate refreshed (2026-12-26)

F02 is now CLOSED on Integration HEAD `7714233479a1bffafa74f63fbaf60b3b2e076f89`. `lanChatPathPlanReady` is published only after a successful complete Path Lifecycle snapshot (including empty); trigger and direct start both reject modern pathless/incomplete admission. A pure policy retains the verified API21–22 legacy Wi-Fi exception and valid AP-only primary. Build #4658: 10/10 jobs success, 689 Android tests and 639 Python tests pass; dual-AVD direct UDP and API30 process/SQLite isolation pass. Details: currentization review §13.

### Next slice order

1. Adapt the small `LanTransferPathSet.select()` delta first: ambiguous optional unrepresented AP candidates must not discard already validated Android Network/STA paths; if no verified Android path exists, remain fail-closed. Add deterministic tests for both cases and ensure cellular/VPN-only inputs still produce no LAN path.
2. Then implement F48 absent-primary event wake after a complete non-empty PathPlan is published. Cover Wi-Fi fingerprint unchanged, Wi-Fi path appearing, hotspot/tethering callbacks, and no-primary startup. Do not add polling, timers, interface scans or recurring retry.
3. Preserve F50 exact-owner lock release and F51/F07 lifecycle ownership/retry state. No whole-file or whole-branch merge.

No production runtime promotion is authorized by this closeout.


## 10. Optional AP ambiguity preservation closed; F48 is next (2026-12-26)

The narrow P0 `LanTransferPathSet` delta is now absorbed on Integration SHA `096304116174fda58b6045943db47a84204f9926`: ambiguous optional unrepresented AP candidates no longer discard validated Android Network/STA paths; if no verified Android path exists, the selector still fails closed. Cellular/VPN-only inputs produce an empty path set. Two files, +31/-4; `LanTransferPathSetTest` 12 tests pass.

Build #4659 (`51931712460`) 10/10 jobs success; 691 Android unit tests and 639 Python tests pass. Final-SHA dual-AVD direct UDP, API30 process/SQLite isolation and E4 Gate 1 #152 (`51931712342`) pass. See currentization review §14.

### F48 scope

Implement only event-driven absent-primary wake:
- When a complete non-empty PathPlan is published and no primary Listener exists, admit one start.
- Wi-Fi path refresh must wake even when the Wi-Fi fingerprint is unchanged but the complete PathPlan changed from empty to non-empty.
- Hotspot/tethering callbacks must wake an AP-only primary after the complete plan is published.
- Already-listening state must remain a no-op; generation/lease handoff and F07 retry identity stay with existing lifecycle code.
- No polling, periodic timer, interface scan, recurring retry or second scheduler. Add deterministic event/production-entry tests before changing runtime.

No production runtime promotion is authorized.


## 11. F48 closed; F49 is the remaining smallest P0 delta (2026-12-26)

F48 is CLOSED on Integration SHA `9ae0754b390a6b61a4a3ffb1cbba482048b58d4c`. It now wakes an absent Primary on complete non-empty PathPlan after unchanged-fingerprint Wi-Fi refresh, hotspot/tethering and explicit user refresh. The helper is F02-gated and does not bypass a pending F07 retry. Build #4661 passed 10/10 jobs; 694 Android and 642 Python tests pass; dual-AVD, process/SQLite and Gate 1 #153 pass. Details: currentization review §15.

### Next Slice — F49 HTTP/report decoupling

- Remove only the HTTP/report failure path's unrelated call to `triggerRescueListener()`.
- Preserve HTTP report retry, remote-config refresh and existing diagnostics behavior.
- Add a focused test proving HTTP/report failure does not start/restart the LAN UDP Primary.
- Do not change F48 Network/hotspot event wake, F02 complete-plan admission, F07 replaceable retry identity, F50 exact-owner MulticastLock release, or F51 owner/failure accounting.
- No new worker, timer, polling, scan, scheduler or network probe.

No production runtime promotion is authorized.


## 12. F49 already satisfied; P0 Listener slice complete (2026-12-26)

F49 is already present in Integration: the current sendReport() method has no triggerRescueListener() call in any branch. The failure path retains fetchRemoteConfig() and the method retains scheduleNextReport(). P0 candidate behavior is the same; no runtime patch is required. One 11-line Python source contract was added and passed in Build #4662 (Python 643 tests; 9 jobs success, Android Build skipped by change detection). Android runtime Blob is identical to Build #4661 (694 Android tests) and Gate 1 #153.

**The P0 Primary Listener selective-absorption plan is now complete** for F49/F50/F51/F46/F47/F07/F48 plus F02 admission and the optional AP ambiguity prerequisite. Do not continue copying P0 TrackingService.java; return to the 44-branch convergence map and choose the next independent feature slice.

### Next candidate: F60 only

Audit test/zl03-batch-a Store race test-only increment. Check current Integration coverage first; if missing, adapt only the deterministic test. Do not bring Batch A runtime. F61/PR #21 stays blocked until G-M26 and separate explicit approval.
