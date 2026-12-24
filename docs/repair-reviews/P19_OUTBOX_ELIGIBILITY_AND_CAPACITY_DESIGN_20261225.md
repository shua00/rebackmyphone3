# P19 Outbox Eligibility 与容量公平性设计审查（2026-12-25）

## 1. 目的与边界

本报告纠正上一轮关于 Outbox 候选分页的一个关键前提，并冻结 P19 Outbox 设计建议的第一版。审查覆盖消息候选筛选、待处理容量、入队失败行为、peer-scoped recovery、ACK fragment ingress 查找和调度器候选范围。

**本轮仍为只读审计与文档更新。** 未修改 runtime、tests、workflow、schema、build/deployment；未合并或 cherry-pick PR #19；未改变分支状态；未执行 CI、AVD、实机或 Armbian 测试。

## 2. 实时基线与证据

- 生产权威分支本轮文档提交前 HEAD：`cd14b2412e6a2b989b99f1a5c95e3d226848d959`。
- 长期集成分支 HEAD：`cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`。
- PR #19 来源 SHA：`4331df0185300fc3ccc3e00cb03c8de0e6f03a29`，Open/Draft；来源仍只逐项评估，不整包合并。
- 当前集成 `LanChatStore.java` blob：`5b93b0f160b7e6ef2b5b82beae87f27c738c6c41`。
- 当前集成 `TrackingService.java` blob：`b3002c4393d20a32ab828d479111643140444d2c`。
- 当前集成 `LanChatRetryPolicy.java` blob：`a910099952ff8faa0ac1057fc44d01776a55ca97`。
- PR #19 来源 `LanChatOutboxEligibilityPolicy.java` blob：`183d7d8fe73edf0507c1b627481faa60644de737`；其单测 blob：`82a0f77cc836c3ef0398e15812d2e92a685f1eb9`。

## 3. 纠正：200 是容量上限，不只是读取上限

### 3.1 当前主线的硬边界

`LanChatRetryPolicy.MAX_PENDING_MESSAGES = 200` 同时用于：
1. `LanChatStore.hasOutboxCapacity()` 的真实入队容量限制；
2. `loadPending()` 的最大读取行数；
3. `TrackingService.LAN_CHAT_QUEUE_MAX` 的 ACK fragment 查找上限。

`hasOutboxCapacity()` 在入队事务内统计 `lan_outbox` 中所有 `state NOT IN ('delivered','expired')` 的行数和正文 UTF-8 字节数。限制为最多 200 行、正文合计 8 MiB。它明确把 `waiting_peers` 和 `retry_paused` 也计入容量。

因此，当前正常约束下不存在第 201 条未终态消息等待分页扫描的情况。此前“扫描前 200 条后继续扫描第 201 条”的测试建议不适用于当前容量模型，已由本报告修正。**本阶段不需要为突破 200 行读取上限而引入 keyset cursor。**

### 3.2 保留期限与状态语义

- 未终态 Outbox 消息具有 7 天 TTL；入队容量检查会先把已过期行标记为 `expired`，调度器也会执行到期处理。终态历史不会自动在标记过期时删除；`clearTerminalOutboxRecords()` 才清理终态账本行。
- `waiting_peers` 是空收件人首次发现窗口结束后的冻结结果。当前发送路径明确停止自动重试，不向窗口结束后才出现的设备扩大收件人范围；但它仍占用 200 行与 8 MiB 容量，直到过期/清理。
- `retry_paused` 是达到有限 attempt budget 后暂停的记录，可由真实全局恢复事件或对应 peer 的认证恢复事件重新开启；它也占用容量。
- 因此，离线目标积压、`retry_paused` 和 `waiting_peers` 可以共同消耗全部 200 个槽位。新消息入队失败时，`sendLocalUdpMessage()` 会阻止发送并通过 Toast 明确告知“未进入可靠发送队列”，不会伪装成已接受，也不会静默丢弃。

### 3.3 PR #19 来源并未改变容量策略

PR #19 来源同样保留 200 行 / 8 MiB 入队容量及 7 天 TTL；其 `loadPending()` 额外把单次读取上限夹到 50。来源 Service 在读取这 50 条之后，才执行 message-level eligibility，再选择最多 9 条。

所以来源方案解决的是“已读取候选中，离线消息不要占用后续 9 条处理名额”，没有解决：
- 来源固定 50 条窗口中，第 51–200 条可能存在可达消息但没有机会进入 eligibility 评估；
- `waiting_peers` / `retry_paused` 占用总容量；
- 200 行容量耗尽后新消息入队失败。

## 4. 当前主线与来源实现的实际差异

### 4.1 当前主线

- `retryPendingLanChatMessages()` 调用 `loadPending(200)`，再按 3 条一批、最多 3 批处理，即最多 9 条。
- 当前没有来源版的独立 message-level eligibility 阶段；peer-scoped recovery 也在 200 条快照之后做过滤。
- 因为待处理容量最多 200，当前查询能覆盖全部符合 `loadPending` SQL 状态条件的候选行，不存在 200 之外的候选页。
- SQL 顺序为未 ACK target 的最小 attempt count、再按 `created_at_ms`；没有 `message_id` 最终 tie-breaker，同优先级/同时间记录的顺序未完全确定。
- `scheduleLanChatRetryFromOutbox()` 同样读取最多 200 条并逐消息加载 targets；在当前容量上限下，它可覆盖全部 `loadPending` 返回的候选，但有 N+1 读取成本。

### 4.2 PR #19 来源

- 来源 Service 先加载最多 50 条，peer-scoped recovery 再筛选；之后逐条 `loadTargets()`，逐 target 检查 ACK，并以“fresh route 或 peer backoff due”判定消息是否 eligible，最后在 9 条 cap 前筛选。
- 来源的 eligibility 不等同于完整 target build admission：它没有在消息筛选阶段使用当前 endpoint 对应的 `LanChatRetryPolicy.isTargetBuildEligible()` 判断 target retry deadline。因而 fresh route 存在但该 target 的 persisted retry cooldown 尚未到期时，消息仍可能占用 9 条名额，随后在 target build gate 被跳过。
- 来源 Service 的逐消息 `loadTargets`、`allTargetsAcked`、逐 target `isTargetAcked` 会产生额外 SQLite 查询。最多 50 条虽有界，但可避免的 N+1 查询仍需评估；若把上限恢复为 200，必须优先做批量 target snapshot，不能机械扩大循环而不测成本。
- 来源单测证明 offline rows 不占后续 eligible batch slots，但只有纯策略选择测试，尚未证明 Service/Store 集成、真实 target retry cooldown、peer recovery、容量拒绝或 DB 查询成本。

## 5. P19 Outbox 候选处理建议

### 5.1 第一阶段建议：保留完整 200 行快照，先筛选再应用 9 条上限

在当前硬容量 200 不变的前提下，推荐先采用来源的 message-level eligibility 语义，但不照搬来源 50 行读取和 N+1 查询：

1. 一次读取完整的最多 200 条候选，确保所有当前可调度的未终态候选都进入同一批评估。
2. 对该快照关联的 targets 做批量读取，建立 message→targets 快照；避免每条消息单独 `loadTargets()` 和每个 target 单独查询 ACK。
3. 消息至少有一个未 ACK target 满足以下之一才进入 eligible：
   - peer 有当前有效的认证 route，且该 target 对该 endpoint 的 retry deadline 已到（复用同一 `LanChatRetryPolicy` 语义）；
   - peer 的 probe/backoff 已 due，且存在可用的 directed challenge 候选 endpoint；
   - 无固定 target 的 discovery-only 消息仅在 global discovery scope due 时 eligible。
4. Peer-scoped recovery 只允许恢复事件中的 peer target 使消息 eligible；不能因 peer A 恢复而把 peer B 的离线目标一起拉入本次批次。
5. 先得到 eligible messages，再按现有排序选择最多 9 条；每次仍按 3 条一批处理。
6. 选择过程只读，不改变 ACK、attempt、retry budget 或 recipient snapshot。packet build 前继续执行 `LanChatTargetBuildAdmission`；每次实际发送前仍由 `markAttempt()` 事务和 live RouteBinding/Lease gate 最终裁决。
7. 对排序补充唯一 `message_id` tie-breaker，保持 attempt priority 与 created_at 主排序，不引入 keyset cursor，也不在本阶段改变全局优先级。

**理由：** 200 是当前真实最大未终态行数，完整快照已经有界。此时 keyset paging 会增加 cursor、重启恢复和排序漂移复杂度，却没有超过 200 的候选页可扫描。只有未来明确提高/拆分容量上限时，才重新评估分页。

### 5.2 Store 查询优化：先定义契约，再决定 SQL 下推

首个增量可以在 Service 层基于批量 target snapshot 实现 eligibility，便于复用现有纯 Java 策略并做确定性测试。之后若实测 200×多 target 的读取成本过高，再评估把 eligibility 下推 SQL：

- Service 提供不可变的 runtime peer snapshot：fresh route endpoint、probe-due peer IDs、peer-scoped recovery IDs、global discovery due。
- Store 只把持久化 target 状态与该 snapshot 组合筛选；不能让 Store 自己读取 Android Network/route registry，也不能拥有 peer backoff 状态。
- 评估 SQLite bind-variable 上限、临时 peer table/CTE、`peer_id` 索引代价与 API 21+ SQLite query plan。
- SQL 下推必须与 Java policy 使用同一 retry-delay 表达式，不能产生两套时序定义。

### 5.3 ACK fragment ingress 的独立查找风险

当前 ACK fragment ingress 在验证 route/endpoint 后，使用 `store.loadPending(200)` 遍历整个待处理快照来按 `messageId` 找正文。该查询会排除 `waiting_peers`、`retry_paused` 及耗尽 retry budget 的记录；即使目标消息行仍存在，特定状态下也可能无法被找到并继续处理 ACK。

建议后续增加按 messageId 的精确 Store lookup，并由 ACK/target 状态门禁决定是否可继续；不要用“遍历全局 retry queue”查找特定消息。此项应作为独立测试点，避免与候选 eligibility 变更混在一起。

## 6. 容量公平性：必须独立于 9 条批次筛选设计

### 6.1 现状问题

当前单一 200 行容量把三类状态混为一个 admission count：
- 可立即发送/探测的活动消息；
- `retry_paused`：仍可在真实恢复事件后重新开启的可恢复积压；
- `waiting_peers`：首次发现窗口已结束、明确冻结且不再自动重试的保留结果。

这使已冻结的 `waiting_peers` 和长期离线的 `retry_paused` 可能挤占新消息入队空间。 eligibility 过滤不能释放这些容量，因为它们并非发送批次里的可选项，而是仍保留在 Outbox 的非终态行。

### 6.2 方案比较

| 方案 | 优点 | 风险/成本 | 当前判断 |
|---|---|---|---|
| A. 保持严格 200 总行数，绝不淘汰 | 最简单；不丢未 ACK 记录；边界清楚 | 离线/冻结积压可阻塞新消息；只能等 TTL/清理 | 作为安全基线保留，但用户体验不足 |
| B. 将活动发送容量与保留/暂停容量分池，另设硬总行数和 8 MiB 总正文上限 | 新消息不必与冻结结果竞争同一活动槽；仍可保持有限总存储 | 需要状态分类、迁移兼容、每池上限和总上限；不能误把可恢复消息当终态 | **推荐进入下一轮容量设计** |
| C. 自动淘汰最老的 offline/retry_paused/waiting_peers 行 | 可快速释放空间 | 可能静默丢失用户未 ACK 消息；与可靠发送目标冲突 | 不推荐，除非用户明确授权且有可见确认/恢复机制 |
| D. 单纯提高 200 行上限 | 改动小、缓解短期饱和 | 只把饱和点后移；8 MiB 之外还需控制行/索引开销 | 可作为测量后的调参，不作为根本方案 |

### 6.3 推荐原则（数值待测，不在本轮拍板）

1. 不自动删除任何未 ACK、仍可恢复的固定目标消息。
2. 把 `waiting_peers` 视为冻结的保留结果，不再占用活动发送/重试池；它仍受独立 retained-row/byte/TTL 硬上限约束。
3. `retry_paused` 仍然可恢复，不能与 `waiting_peers` 等同；考虑单独 deferred/recovery pool，真实 peer/global recovery 仍可重开对应目标。
4. 活动池应保留新消息 admission headroom，避免旧离线积压把所有新消息拒之门外。
5. 全局仍保留硬总行数、8 MiB 正文总量和 7 天 TTL（是否调整 retention 需另行评审）；达到硬总容量时继续明确拒绝，不伪装已入队。
6. 不在没有设备/CI 负载数据前臆定新的 pool 数值。先以模拟数据测量 row/index overhead、批量 target 查询耗时、持久化耗时和队列满载行为，再定 active/deferred/retained 各池上限。

## 7. 专项测试矩阵

### 7.1 Eligibility 与发送批次

- 200 条快照中前 50 条全部 offline，后续候选中存在 fresh-route peer：后续可达消息必须能进入 eligible 并占据 9 条名额。
- 前 200 条全部 offline：eligible 为空，不构建 payload、不增加 attempt、不触发无意义发送；调度器按 peer backoff deadline 继续等待。
- fresh route 存在但 target retry cooldown 未到：该消息不占用 9 条名额；cooldown 到期后进入 eligible。
- 多 target 消息中只有 peer A 可达：只因 A 使消息 eligible；发送端仍按每 target gate 处理，不能把 B 的失败预算或状态重置。
- peer A recovery event 不能使只含 peer B 的消息 eligible；多 peer recovery 只覆盖事件集合。
- 9 条 eligible cap 与 3×3 batching 保持；选择阶段不修改 ACK/attempt，实际 dispatch 仍由 `markAttempt()` 原子裁决。
- 同 attempt、同 created_at 的候选排序稳定，`message_id` 是唯一 tie-breaker。
- 空 targets 的 discovery_pending 仅在 global scope due 时 eligible；`waiting_peers` 永不因普通 peer beacon 被重新广播。

### 7.2 容量与入队

- 200 行容量边界、8 MiB 正文边界、精确 TTL 边界和过期行先回收的事务语义。
- 200 行由 waiting_peers 填满、由 retry_paused 填满、由混合状态填满三种场景。
- 当前策略下入队失败必须保持无发送，并显示明确 rejection；任何新容量策略不得静默淘汰未 ACK 消息。
- 同 messageId 幂等重入不重复占槽；并发 enqueue 不得突破任一 pool/total cap。
- 容量分池后，验证新消息保留槽位、deferred/retained pool 满载、总行数/正文 bytes 满载、TTL 释放容量及旧数据库升级。
- 等待/暂停记录在真实 peer/global recovery 后能恢复相应目标，不重置无关 peer 的状态。

### 7.3 Store 查询与 ACK

- 200×最多 64 target 的合成压力数据：批量读取查询数、耗时、分配内存和 payload build 次数有明确上限。
- SQL 下推候选方案需在 API 21+ 可用 SQLite 上验证 bind 数、索引和 EXPLAIN QUERY PLAN；不能只在桌面 SQLite 通过。
- ACK fragment 对一个仍存在但不在 retry candidate 集合中的 messageId 仍能精确查到；重复 ACK 幂等；acked/terminal/invalid target 仍 fail closed。
- 通过 `markAttempt()` / ACK 并发交错，证明候选 snapshot 不替代最终事务门禁。

## 8. 执行顺序与状态

1. 先冻结 eligibility contract 与 bulk target snapshot 设计。
2. 单独评审容量分池方案；数值由负载数据确定，不先改 200/8 MiB/7 天。
3. 将 ACK fragment direct lookup 作为相邻但独立的缺陷/测试切片，不与 eligibility 混成一个大改动。
4. 获准后只在 `integration/device-finder-mainline` 分批实施；每批精确 SHA 完整 CI，所有 jobs 到终态。
5. AVD 专项验收覆盖：200 条满载、多 peer 混合可达、retry cooldown、peer-scoped recovery、queue saturation 与新消息 admission；真实设备只验证 AVD 无法代表的 OEM/无线差异。

当前状态：
- `MESSAGE_ELIGIBILITY_DESIGN_RECOMMENDED / NOT_IMPLEMENTED`。
- `KEYSET_PAGING_NOT_REQUIRED_UNDER_CURRENT_200_ROW_HARD_CAP`。
- `CAPACITY_POOL_POLICY_OPEN / NO_NUMERIC_TUNING_APPROVED`。
- `ACK_DIRECT_LOOKUP_RISK_IDENTIFIED / NOT_FIXED`。
- `READ_ONLY_AUDIT_COMPLETE / NO_RUNTIME_CHANGE / NO_CI_OR_DEVICE_CLAIM`。


## 13. TTL、终态历史保留与手动清理专项核查（2026-12-25）

本节依据长期集成主线 HEAD \`cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f\` 的只读源码核查。未修改 runtime/schema/tests/workflow；无 CI、AVD、真机或 Armbian 验收结论。

### 13.1 当前实现事实

- \`LanChatRetryPolicy.OUTBOX_MESSAGE_TTL_MS\` 当前是编译期常量 7 天，不是运行时可调配置。
- 入队时 \`LanChatStore.safeExpiry(createdAtMs)\` 将绝对 \`expires_at_ms\` 写入每条消息；后续 TTL 扫描使用该持久化 deadline。旧数据库 v12 迁移回填 deadline 时也读取当时编译常量。
- 因此只调整常量不会改变已入队记录的 \`expires_at_ms\`；现有实现天然是“入队时分配期限”，但未来配置变化是否追溯影响未过期消息仍需明确产品语义。
- \`expireOutboxMessages(now)\` 只将到期非终态消息改为 \`expired\`、设置 \`terminal_reason=ttl\`，不删除正文或 ACK ledger。
- \`clearTerminalOutboxRecords()\` 在单个 SQLite transaction 中删除 \`delivered/expired\` Outbox 行及其 target 行。
- **自动终态历史清理目前不存在。** 在集成主线源码中，\`clearTerminalOutboxRecords()\` 的实际调用入口是 \`ChatActivity.managePendingOutboxMessages()\` 的用户操作；TrackingService 的 TTL timer 只执行 expire 并重新安排下一次 expiry，没有自动调用 terminal cleanup。若用户长期不手动清理，终态记录可能持续占用数据库空间。
- **手动清理入口已经存在，不应重复开发。** 聊天页投递状态文案“发送状态（点此管理未完成消息）”进入管理对话框；“清理已结束记录”二次确认后执行 Store cleanup，并显示删除条数。
- 当前手动清理只清理本机已送达、已取消、已过期的 Outbox 投递账本及 targets；不会删除聊天 transcript、远端 peer 或仍未终态的 \`pending/discovery_pending/retry_paused/waiting_peers\`。其中 \`waiting_peers\` 只有在 TTL 到期转为 \`expired\` 后才会被此入口清理。
- 另有旧 SharedPreferences mirror 的异步回收，它不是 Outbox 历史清理；不能把 mirror cleanup 当作终态账本自动清理。

### 13.2 设计约束与建议

将以下三个生命周期分开配置和验收：

1. **未终态消息 TTL**：7 天只是当前默认值，未来必须集中配置、范围校验、可调；不与终态历史保留期共用一个参数。
2. **自动终态历史保留期**：消息进入 \`delivered/expired\` 后开始计时，超过独立保留期限才允许自动删除；不得按创建时间直接删除长期未完成后才送达的记录。
3. **手动终态清理**：保留现有用户入口和二次确认；清理范围默认仍限于终态 Outbox ledger，不扩大为聊天记录、peer、或未 ACK 消息清理。

推荐为 Outbox 增加明确的终态时间戳（例如 \`terminal_at_ms\`），在 delivered ACK、TTL expiry、用户取消等终态转换的同一事务内写入。当前 schema v15 没有统一终态时间戳；仅凭 \`created_at_ms\` 无法准确表达“进入终态后保留多久”。迁移旧终态行时需采取保守策略，避免升级后立即误删历史。具体列名与迁移方案留待实现设计。

TTL 配置变化语义建议默认采用“新入队消息使用新 TTL，既有消息保持已持久化的 expires_at_ms”；若未来需要追溯调整既有未过期消息，应提供显式、可审计的批量重算策略，不应因普通配置热更新而静默缩短或延长已承诺的期限。该语义仍需用户确认后冻结。

自动终态清理应复用现有 Outbox maintenance/scheduler 生命周期，不另建常驻 worker 或独立轮询 Timer；调度器同时考虑最近的未终态 TTL deadline 与终态历史清理 deadline。手动清理继续复用现有 Store transaction，并确保与 ACK/expiry 并发时不会误删非终态记录。

### 13.3 必须补充的测试

- TTL 默认值与配置范围验证；新消息采用新配置；配置变化后既有 \`expires_at_ms\` 按已批准语义保持或显式重算。
- TTL deadline 前、恰好到期、到期后边界；expiry 只改状态、不立即删除正文/targets。
- delivered、TTL expired、user-cancel 三种终态都准确写入 terminal timestamp；旧 v12/v15 迁移数据采取保守保留。
- 自动清理只删除终态且超过终态保留期的记录；保留期边界前后、进程重启、调度失败重试、并发 ACK/expiry 均覆盖。
- 手动清理回归：删除 delivered/expired/cancelled；不删除 pending/discovery_pending/retry_paused/waiting_peers；不删除聊天 transcript、peer；返回准确删除数；空列表时入口仍可访问。
- 大量终态记录下的 SQLite/WAL/page 增长、清理批量上限和事务耗时。

状态：\`TTL_CONFIGURABLE_DESIGN_REQUIRED / AUTO_TERMINAL_CLEANUP_MISSING / MANUAL_TERMINAL_CLEANUP_EXISTS / NOT_IMPLEMENTED / NOT_CI_VERIFIED\`。

## 14. Headroom 与 Recovery promotion 公平性的源码跟进（2026-12-25）

### 14.1 Headroom 的持久标记候选

源码核实显示，现有字段可以构造“消息是否已经进入过首次 dispatch attempt”的候选判定，暂不必立即新增 \`ever_attempted\` 列：

- 固定 target 消息：任一 target 的 \`attempt_count>0\` 表示已预留过 dispatch；target recovery 会将 \`attempt_count/last_attempt_at\` 归零，但保留 \`last_recovery_at_ms\`，因此 \`last_recovery_at_ms>0\` 仍能证明该 target 曾进入过 attempt/recovery epoch。
- discovery-only 消息：\`retry_attempt_count>0\` 或 \`last_retry_at_ms>0\` 可证明曾预留过 discovery dispatch；\`last_event_retry_at_ms\` 可作为 recovery epoch 的辅助证据。
- \`markAttempt()\` 和 \`recordOutboxAttempt()\` 都在实际 UDP send 前持久化 attempt reservation。因此 headroom 的释放点应定义为首次 dispatch reservation 成功提交，而不是 UDP send 成功或最终 ACK；socket send 后失败也属于已尝试，避免重复占用“新消息保留槽”。
- 多 target 消息以“至少一个固定 target 已 attempt/recovery”作为消息级首次尝试标记候选。尚需用所有迁移版本、部分 ACK、target reset、discovery-only、send failure 交错测试证明其完整性。

建议将 headroom 定义为 ACTIVE ceiling 内不可被 RECOVERY promotion 消耗的可用槽位；新入队消息可使用这些槽位，恢复晋升只能使用扣除 headroom 后的活动容量。headroom 数值仍由负载测量决定。该判定必须集中在 Store/容量策略层，不让 Service 自行猜测字段。

### 14.2 当前 recovery promotion 的阻塞点

- 当前全局与 peer-scoped recovery 方法在 SQLite transaction 中立即把 \`retry_paused\` 改为 \`pending\`，同时重置 attempt counter；尚无 ACTIVE pool ceiling 检查。
- 若未来 ACTIVE 已满，这种“先重开、后调度”的顺序会突破 ACTIVE ceiling；若改为先消费事件、后检查容量，又可能丢失恢复资格。
- peer-scoped recovery 必须保留 peer 维度：peer A 的认证恢复只能给 A 对应的未 ACK target 授权，不能顺便重开 peer B。
- 需要把“恢复事件已授予重试资格”和“已成功晋升进入 ACTIVE”分成两个事务阶段。ACTIVE 满载时，记录仍留在 RECOVERY，资格持久保留；只有在同一 SQLite transaction 中确认 ACTIVE 容量、重置对应 attempt epoch 并转入 ACTIVE，才算 promotion 成功。
- 现有 \`last_recovery_at_ms\` / \`last_attempt_at\` 与 discovery-only 的 \`last_event_retry_at_ms\` / \`last_retry_at_ms\` 有机会编码“恢复资格待晋升”与“资格已消费”的先后关系，但不能未经专项测试就改变字段语义。若无法无歧义表达，应新增最小持久标记，而不是依赖 Service 内存 Set 跨重启保存资格。

### 14.3 调度与公平性建议

- 不新增第二套 Outbox timer；复用现有 generation-owned \`LanChatOutboxWakeTimer\`，将 due recovery grants 纳入统一候选规划。
- ACTIVE 满载时不做短周期轮询；等待容量释放事件。ACK 使消息进入 delivered、TTL expiry、用户取消使消息进入 expired 时，都应触发一次合并后的 Outbox re-plan，使待晋升 recovery 能及时使用释放的 ACTIVE slot。
- 当前 ACK ingress 在完成持久化 ACK 后会异步清理 legacy mirror，但没有直接请求 Outbox re-plan；专用 TTL expiry timer 标记 expired 后也只 re-arm expiry，不直接触发 retry planner。未来 promotion 设计必须补这两个 capacity-release wake seam。
- 多个 recovery grants 同时等待时，按最早授予时间优先，并用稳定 messageId/peerId tie-break；每次 wake 限制 promotion quantum，跨 peer 轮转，避免单个 peer/大量旧记录长期垄断 ACTIVE。具体 quantum 与轮转粒度由压力测试决定。
- \`waiting_peers\` 永远不参与 recovery promotion；RECOVERY promotion 不能消耗新消息 headroom；所有 grant、capacity check、attempt reset、state transition 必须在事务内保持一致。
- 手动清理只删除终态行，不释放 ACTIVE/RECOVERY/RETAINED 的非终态池槽；若未来全局存储硬上限把终态历史也纳入，需单独定义它对新入队 admission 的影响。

状态：\`HEADROOM_MARKER_CANDIDATE_IDENTIFIED / RECOVERY_PROMOTION_FAIRNESS_DESIGN_REQUIRED / CAPACITY_RELEASE_WAKE_GAPS_IDENTIFIED / NOT_IMPLEMENTED\`。
