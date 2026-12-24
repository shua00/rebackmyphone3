# PR #19 Outbox Eligibility 与 Peer Discovery Backoff 互补方案评估（2026-12-25）

## 1. 评估目的与边界

本报告核对 PR #19 来源中的消息级 Outbox eligibility 与 peer-scoped discovery backoff，并与当前长期集成主线的 Outbox scheduler / per-peer probe reservation 比较。目标是决定哪些语义可互补、哪些职责必须保留单一所有权，避免机械二选一或重复叠加机制。

**本轮只读审计与文档记录。** 未修改 runtime、tests、workflow、schema、build/deployment；未合并、cherry-pick、改变 PR 状态、创建/删除分支、安装 APK、部署或执行设备测试。本文中的推荐不是吸收完成声明，也不是运行时代码授权。

## 2. 精确基线与来源

### 2.1 GitHub 当前事实

- 生产权威分支：`feature/lan-p2p-v2-only`，本次文档变更前 HEAD `15220f0849e8c235424a29e7a1df49739ff4dd92`。
- 长期集成分支：`integration/device-finder-mainline`，实时 HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`。
- PR #19：Open / Draft；head `test/stage0-cross-platform-faults-20261218` @ `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；base 为 `integration/device-finder-mainline`。PR 当前显示 1,407 commits / 173 changed files，不构成整包合并依据。
- PR #19 创建时 base SHA `31ef81a9896ed72b6485607c31e7df300be8baa2`；当前主线已在其后。GitHub compare：`31ef81a...` → `cacc0a4...` 为 194 commits ahead / 0 behind；`4be58cf...` → `cacc0a4...` 为 3 commits ahead / 0 behind，后 3 commits 仅新增 `NetworkSnapshotProvider.java` 与 `NetworkSnapshotProviderTest.java`。因此旧文档中的 4be58cf / 31ef81a 是历史快照，不是当前 HEAD。
- 当前主线已包含 NetworkSnapshotProvider 类与测试，但当前 `TrackingService.java` 尚未调用该 Provider；这只证明文件存在，不代表 Service 接入完成。

### 2.2 关键源码 SHA

| 位置 | 文件 | SHA |
|---|---|---|
| 当前主线 | `TrackingService.java` | `b3002c4393d20a32ab828d479111643140444d2c` |
| 当前主线 | `LanChatStore.java` | `5b93b0f160b7e6ef2b5b82beae87f27c738c6c41` |
| 当前主线 | `LanChatOutboxWakePlanner.java` | `d5b3ae5a543239787f220808e630c263c1d20c8e` |
| 当前主线 | `LanChatOutboxWakePlannerTest.java` | `8beaa7a52789aef5e82451601356b5177e5edb72` |
| PR #19 来源 | `TrackingService.java` | `8aeaad3e948101b33b96a433397d3ed4d30f9d61` |
| PR #19 来源 | `LanChatStore.java` | `ab27b72feb19eb1219dd2b907f9380a5ddede8fc` |
| PR #19 来源 | `LanChatOutboxEligibilityPolicy.java` | `183d7d8fe73edf0507c1b627481faa60644de737` |
| PR #19 来源 | `LanChatOutboxEligibilityPolicyTest.java` | `82a0f77cc836c3ef0398e15812d2e92a685f1eb9` |
| PR #19 来源 | `LanPeerDiscoveryBackoff.java` | `cba7683d3390c1d791898d7f8d9c0faa0252d8ca` |
| PR #19 来源 | `LanPeerDiscoveryBackoffTest.java` | `e388347b0f38a69028204d4453a4e78332858467` |

## 3. Outbox eligibility：来源与主线的实际差异

### 3.1 当前主线

- `LanChatRetryPolicy.MAX_PENDING_MESSAGES = 200`。
- 当前 `LanChatStore.loadPending(limit)` 将 limit 夹在配置上限内，最多返回 200 条；SQL 先按未 ACK target 的最小 attempt count、再按 `created_at_ms` 排序（`ORDER BY 6,o.created_at_ms`）。
- `retryPendingLanChatMessages()` 先读取这批候选，再按每次 3 条、最多 3 批处理，即每次 wake 最多 9 条。
- 当前主线有 target-level build admission / pre-build eligibility；它在逐目标 packet build 前保护 ACK、route、retry budget 等状态。但没有 PR #19 来源那种“消息级 eligibility 先筛选、再填满 9 条 wake batch”的独立阶段。因此前 200 条里大量暂不可达消息仍可能占据本次候选窗口，后面的可达消息不会被本次 wake 看到。
- 当前 SQL 排序没有显式 `message_id` 最终 tie-breaker；若引入分页/keyset scan，必须先定义确定性排序键，不能依赖同 attempt/time 行的隐式顺序。

### 3.2 PR #19 来源

- 来源 `LanChatStore.loadPending(limit)` 将查询上限夹到 50，而不是当前主线的 200。
- 来源 `TrackingService` 先加载最多 50 条，再收集每条消息的未 ACK targets：有任一 peer route fresh，或该 peer discovery backoff 已 due，消息才进入 eligible 集合；无固定 target 的 discovery-pending 消息则检查 global scope。
- `LanChatOutboxEligibilityPolicy.selectEligibleMessageIds()` 保留原 pending 顺序，只选择 eligible message IDs，最后限制到 `batchSize * maxBatchesPerWake`（9 条）。逐目标 build admission 仍应是后续独立门禁。
- 该 helper 的测试目前只有 1 项，证明前置 offline rows 不占用后续 eligible batch slots；它没有证明能扫描 50 条之外的候选，也没有验证数据库分页、跨 wake 公平性或 Service 级真实调度闭环。

### 3.3 结论与建议

**结论：来源 eligibility 语义有价值，但当前实现不应原样吸收并宣称解决候选饥饿。** 它只在来源版 50 条快照内过滤；当前主线 200 条快照内也存在同类前置候选窗口问题。

建议采用互补设计：

1. 保留当前主线每次 wake 最多 9 条的发送成本边界、target-level build admission、持久化 attempt 记账和 per-target ACK/route gate。
2. 引入消息级 eligibility：消息至少有一个未 ACK target 可进行当前发送或到期探测，才占用本次 9 条处理名额；一个消息有多个 targets 时不能把一个 peer 的恢复错误扩散到其他 peer。
3. 不把 eligibility 限定在单次固定 50/200 条快照。设计有界分页/继续扫描：每个 wake 有明确最大扫描行数/页数；未填满 eligible batch 且仍有后续候选时，通过受控 continuation 推进，而不是无界全表扫描或每次从头扫描。
4. 分页必须有稳定、确定性的 keyset；要评估 attempt count 动态变化、ACK 并发更新、数据库快照一致性、Service 重启后的游标恢复/轮转公平性。候选排序若保留 attempt 优先级，cursor 必须包含所有排序字段和唯一 tie-breaker；也可比较稳定创建时间顺序方案，但不得无测试改变现有公平性。
5. eligibility 只决定消息是否进入本次候选，不得修改 ACK、attempt、retry budget 或持久化状态；选中后仍由现有逐目标 build admission 与事务性 `markAttempt()` 做最终裁决。

## 4. Peer discovery：递增 backoff 与现有 scheduler 的互补边界

### 4.1 当前主线

- 当前主线用 `lanChatRouteProbeLastAtMs` 按 peer 保存上次 probe 时间，`LanChatOutboxWakePlanner.shouldProbePeerNow()` 实施固定 60 秒节流；`earliestRouteProbeAtMs()` 将 route probe deadline 纳入现有单一 Outbox wake timer。
- peer-specific authenticated recovery 只移除该 peer 的 probe timestamp；全局 path/listener recovery 清空该 map。fresh route 会清理对应 peer timestamp；候选 peer 消失时通过 `retainAll` 清理过期 map 项。
- directed challenge 在进入 probe executor 时预留 timestamp；executor admission 被拒绝时按 token/timestamp 精确恢复之前值，避免误删更新后的 reservation。异步 worker 因 socket/path 过期、route 已 fresh、endpoint 无效或 target 不再 pending 而提前退出时，当前代码没有统一的 reservation rollback 语义；需要明确哪些情况应消费 cooldown、哪些情况应释放。
- 当前策略对持续离线 peer 仍是约每 60 秒一次探测；它响应较快，但长时间离线时探测次数高于递增 backoff。

### 4.2 PR #19 来源

- `LanPeerDiscoveryBackoff` 是纯内存状态策略，不拥有 timer、worker 或 executor。
- 同一 peer 连续 miss 的 delay 为 60 秒、5 分钟、15 分钟封顶；不同 peer 独立。
- `recordMissIfDue()` 同步原子化，避免 broadcast challenge 与 directed challenge 并发完成时对同一 peer 重复增加 miss。
- 认证 route 成功通过 `recordVerified(peerId)` 清除对应 peer 状态；真正 path trust invalidation 调用 `clear()` 清空所有 peer 状态。
- 固定目标的 miss 来自 challenge window 关闭时仍无认证 Peer×Path route、directed challenge dispatch failure 或 timeout；路径/dispatch context 已失效时不应计为 peer miss。
- 空 recipient 使用独立 global scope。来源在 discovery-pending 且没有固定 pending target 时调用 global `recordMiss()`；该路径不是 `recordMissIfDue()`，重复 global window 是否会过快累积 miss，需要专项验证。
- 来源 `LanPeerDiscoveryBackoffTest` 有 10 项，覆盖 60/300/900 秒递增、peer 隔离、认证成功清除、path invalidation、global scope、deadline、overflow、同一窗口重复 miss 去重及 8-thread 原子竞态。它是策略单测，不等于 Android Service/多路径端到端验收。

### 4.3 结论与建议

**结论：采用来源的递增 miss 状态，但不移植第二套调度器。**

- 保留主线 `LanChatOutboxWakePlanner`、generation-owned single timer、事件驱动恢复和 peer-scoped recovery。
- 将递增 backoff 作为“已确认失败后的 peer 状态”，而非替代 scheduler。probe reservation 与 failure backoff 是两种不同状态：reservation 防并发/重复入队；backoff 只在真实 dispatch failure、challenge timeout 或有效 discovery window miss 后更新。
- scheduler 计算下一次 probe 时间时，统一考虑 reservation deadline 与 peer backoff deadline；不得出现两个独立 timer、两套 retry loop 或相互覆盖的时间戳 owner。
- 认证 Peer×Path route 成功只清除对应 peer miss；一个 peer 恢复不能清除其他 peer；真实 path trust invalidation 才清除全部 peer backoff。peer-specific recovery event 只允许该 peer 绕过自己的 cooldown。
- 保留当前 reservation token/时间戳 compare-and-restore 机制；为 executor queue rejection、worker stale-path exit、route 已恢复、invalid endpoint、target ACK race 等不同退出原因明确消费或回滚规则。
- 对 empty-recipient global scope 使用独立状态；评估重复 discovery window 的原子 miss 去重，避免一个 peer 的成功/失败污染固定 peer 的状态。

### 4.4 60 秒与 60/300/900 秒的权衡

| 情况 | 当前固定 60 秒 | 来源递增 60/300/900 秒 | 必须保留的恢复通道 |
|---|---|---|---|
| 首次短暂离线 | 最多约 60 秒进入下一次探测 | 首次同为 60 秒 | 认证 beacon/peer route event 可立即恢复 |
| 连续长离线 | 持续每分钟探测，成本较高 | 探测逐步降至每 5/15 分钟 | 避免空闲探测持续耗费资源 |
| peer 在同一路径静默恢复、没有主动 beacon | 最迟约 60 秒再探测 | 可能等待至 15 分钟 | 需评估被动发现、应用启动、用户发送和 route event 是否能唤醒 |
| 全局网络/path 变化 | 清空当前 probe timestamp，立即重新探测 | 清空所有 peer miss，立即重新探测 | 只允许真实路径失效/恢复事件触发 |
| peer A 恢复、peer B 仍离线 | A 的 event 只清除 A timestamp | A 的认证只清除 A miss | B 的退避不能被 A 的成功重置 |

当前没有设备实测证明哪种策略的恢复延迟/功耗更优。推荐递增 backoff 的前提是：认证 route event、真实 path recovery、用户主动发送和受控低频兜底均能让静默恢复的 peer 不被 15 分钟长尾困住。

## 5. 当前测试证据与缺口

| 资产 | 已有覆盖 | 尚不能证明 |
|---|---|---|
| 当前主线 `LanChatOutboxWakePlannerTest` | 8 项；per-target deadline、60 秒 probe、无 endpoint、overdue continuation、healthy peer deadline 不被 offline fallback 延迟 | 消息级 eligibility + 多页扫描 + 9-slot fill 的 Service 级闭环 |
| PR #19 `LanChatOutboxEligibilityPolicyTest` | 1 项；offline rows 不占用后续 eligible batch slots | 50 条候选窗口外的可达消息、DB pagination/fairness、混合多 target、Service timer 与 attempt 不变 |
| PR #19 `LanPeerDiscoveryBackoffTest` | 10 项；递增 backoff、peer isolation、path/global reset、并发 miss dedupe | Android callback、真实 listener lease/path revoke、广播/定向 challenge 同时超时的 Service 端到端交错 |
| 当前主线 Outbox timer | 有独立 timer/wake planner 策略测试 | reservation 到真实 challenge result 的完整取消/回滚/消费状态机 |

## 6. 下一批计划（设计先行，不自动授权代码）

### Batch P19-OUTBOX-DESIGN

1. 设计有界候选扫描 API：page size、每 wake 最大 scan budget、keyset、唯一 tie-breaker、continuation 和 restart/fairness 规则。
2. 定义 message-level eligibility：任一未 ACK target 有 fresh route 或 probe due；空 recipient/global discovery 单独处理；peer-scoped recovery 只筛选涉及该 peer 的消息。
3. 定义与现有 target-level build admission / transactional attempt gate 的顺序与职责，保证扫描不记 attempt、不改 ACK。
4. 测试反例：前 200 条均暂不可达、其后存在可达消息；混合多 peer target；单 peer 恢复不拉起其他离线 peer；达到 9 个 eligible 后停止扫描；达到 scan budget 后可继续推进且不重复/漏行。

### Batch P19-PEER-BACKOFF-DESIGN

1. 以一个 peer-scoped backoff state owner 管理 miss count/deadline；不新增第二个 timer。
2. 保留当前 Outbox wake timer 与 per-peer reservation；定义有效 deadline 组合、token ownership 和每种 worker exit 的 rollback/consume 规则。
3. 只有确认 miss 才递增；同 peer 并发 miss 原子去重；认证 route 成功清除单 peer；真实 path invalidation 清空全体。
4. 测试 60/300/900 秒、短暂离线、长离线、同路径静默恢复、全局路径变化、多 peer 并发、global empty-recipient、ACK/timeout race、stale lease/path 和 executor rejection。

### 实施门禁

- 先完成上述设计和测试矩阵评审；未经明确授权不改 runtime/tests/workflow。
- 获准后只在 `integration/device-finder-mainline` 分批实施，不改生产 runtime。
- 每批需跑精确 SHA 的完整 CI，所有 Jobs 到终态；失败保留并修复后重跑。
- Service/E3 集成证据通过后，再决定是否增加双 AVD E4 专项；固定 Wi-Fi Gate1 不能替代 peer recovery、多路径或 OEM 真机验收。
- 不合并 PR #19 整体；不以本报告将任何来源文件标记为已吸收。

## 7. 当前决策状态

- Outbox eligibility：`SOURCE_SEMANTICS_ACCEPTED_FOR_DESIGN / CURRENT_MAINLINE_NOT_INTEGRATED / BOUNDED_SCAN_DESIGN_REQUIRED`。
- Peer discovery backoff：`PROGRESSIVE_BACKOFF_RECOMMENDED / PRESERVE_SINGLE_MAINLINE_SCHEDULER / RESERVATION_AND_MISS_STATE_MUST_BE_SEPARATED`。
- PR #19：仍 Open/Draft；本报告只分类两个功能切片，不改变 PR 状态。
- 本轮：`READ_ONLY_AUDIT_COMPLETE / DOCUMENTED / NO_RUNTIME_CHANGE / NO_CI_CLAIM / NO_DEVICE_VALIDATION`。


## 追加纠正：P19 Outbox 容量与候选扫描前提（2026-12-25）

本节优先于本文 §3.3、§5、§6 中此前关于“扫描 200 条之外候选”的建议。

- 实时源码确认 `MAX_PENDING_MESSAGES=200` 同时是入队容量上限和 `loadPending` 最大读取上限；`hasOutboxCapacity` 在同一事务中统计所有非终态行（包括 `waiting_peers` 与 `retry_paused`），并同时限制正文总量 8 MiB。故当前模型下没有第 201 条未终态 Outbox 行；keyset paging 不是本阶段必需方案。
- PR #19 来源仍将 `loadPending` 夹到 50，后续 eligibility 只能看到前 50 条；来源的 eligibility 语义值得吸收，但应在完整 200 条快照上工作，并优化批量 target snapshot，不能照搬 50 行与 N+1 查询。
- `waiting_peers` 是冻结结果、停止自动重试，却仍占 200 行容量；`retry_paused` 是可由真实恢复事件重开的消息，也占容量。两者可能使新消息入队失败。当前 Service 会明确 Toast 拒绝且不发送，未静默丢失。
- 下一步不再以 keyset paging 为主，而是：先在完整有界快照中做 per-message/per-target eligibility，再应用 9 条 cap；另立容量分池设计，保持总行数/字节数/TTL 硬界和不自动淘汰未 ACK 记录。
- 新发现：ACK fragment ingress 通过遍历 `loadPending(200)` 按 messageId 找正文；对 `retry_paused` 等被候选查询排除但仍存在的行可能无法找到。应设计精确 messageId lookup，独立修复/测试。
- 本节覆盖先前 P19-OUTBOX-DESIGN 中“前 200 条离线、之后还有候选”的测试提案；改为验证来源 50 行 cap 的不足、完整 200 行 eligibility、公平入队和容量满载。
