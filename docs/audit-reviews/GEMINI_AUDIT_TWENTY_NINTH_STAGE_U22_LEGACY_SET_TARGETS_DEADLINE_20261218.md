# U-22 legacy setTargets pending/deadline 字段不一致与调度可达性验证

- 日期：2026-12-18
- 统一发现编号：U-22
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 结论：旧 `setTargets()` 确实可留下 `state='pending'` 且 `delivery_deadline_ms>0` 的字段组合；但当前所有 discovery deadline 调度/结算入口均按 `state='discovery_pending'` 限定。该陈旧 deadline 不会启动 discovery timer、不会关闭 pending 消息、不会阻止正常 target retry/ACK，也不会扩大收件人。评级 Low，属于状态字段卫生/可维护性问题，未证实运行时交付故障。

## 1. 固定基线根因与调用点

`LanChatStore.setTargets()`：
1. 读取当前 `state` 与 `delivery_deadline_ms`。
2. 仅接受 `discovery_pending` 状态的新 recipient snapshot。
3. 当 deadline 为 0 时，先写入 `now + FIRST_DISCOVERY_WINDOW_MS`。
4. 插入固定 targets 后，根据调用前是否已有 target rows 设置状态：`hadTargets ? discovery_pending : pending`。
5. 当这是首次/直接固定 recipient snapshot（`hadTargets=false`）时，最终状态为 `pending`，但此前写入的 deadline 没有清零。

真实调用边界：`TrackingService.initializeLanChatRecipientSnapshot()` 在 legacy SharedPreferences 队列迁移时调用 `setTargets()`。当前 `enqueueWithRecipientSnapshot()` 正常 recipient-snapshot 路径则直接写入 `state='pending'`、`delivery_deadline_ms=0`。因此该状态组合主要来自 legacy migration 兼容路径。

## 2. 调度器和消费者核对

- `getNextDiscoveryDeadlineMs()` 只查询 `state='discovery_pending' AND delivery_deadline_ms>0`。
- `finalizeExpiredDiscoveryWindowIds()` / `finalizeExpiredDiscoveryWindows()` 只选择 `state='discovery_pending'` 且 deadline 已到期的行。
- `beginOrReadDiscoveryWindow()` 对任何非 `discovery_pending` 状态返回 `DISCOVERY_WINDOW_CLOSED`，不消费 stale deadline。
- `isDiscoveryPending()` 只按状态判断。
- `allTargetsAcked()` 只有在状态为 `discovery_pending` 时才把 deadline 当作 discovery-open 条件；`pending` 状态下按固定 targets 正常完成 ACK settlement。
- `loadPending()` 会返回具有未 ACK target 且 retry budget 未耗尽的 `pending` 消息，不按陈旧 discovery deadline 排除。
- TrackingService discovery finalizer 只根据 `getNextDiscoveryDeadlineMs()` 安排定时任务；Outbox retry planner 继续按固定 target 状态调度。

因此 stale deadline 是未被当前状态机消费的残留字段，不会把 pending 消息重新变成 discovery_pending，也不会让已冻结 recipient set 再次扩张。

## 3. 直接 SQLite 执行测试

测试：`app/src/test/java/com/example/devicefinder/LanChatLegacySetTargetsDeadlineAuditTest.java`

专用 workflow：`.github/workflows/u22-legacy-set-targets-deadline-audit.yml`

marker：`.audit/U22_LEGACY_TARGETS_DEADLINE_RUN`

3 个 JUnit 测试方法，Robolectric API30/34：
1. 真实 SQLite 中先 enqueue，再首次 legacy `setTargets()`；确认状态为 pending 且 deadline 非零；deadline scheduler 返回无任务、finalizer 不结算、begin/read 返回 CLOSED、isDiscoveryPending false；Outbox 仍可 loadPending、markAttempt、ACK 并转 delivered。
2. 已冻结的 pending snapshot 再次调用 `setTargets()` 不会加入 late peer，目标列表保持不变。
3. 当前 `enqueueWithRecipientSnapshot()` 正向对照：pending 状态的 deadline 保持 0，target 正常持久化。

## 4. CI 证据

- Run：[50187655069](https://github.com/shua00/rebackmyphone3/actions/runs/50187655069)
- Head：`d4048c1cce483900a691cb83d1bb7a629c774a55`
- 状态：`completed / success`
- 唯一 job：`Verify stale discovery deadline is state-gated`，测试、artifact 上传与清理步骤全部终态 success。
- Gradle：JDK17、Gradle8.4；`BUILD SUCCESSFUL in 1m 12s`。
- Artifact：[u22-legacy-targets-deadline-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50187655069/artifacts/17177622461)，ID `17177622461`，SHA-256 `50fbe293b4dd99f2a68e1a023eee06e7a5ca8f78c3999067fab2436f72eb9a91`，保留至 2026-12-31。

## 5. 评级与限制

- **机制：运行确认。** Legacy `setTargets()` 能产生 pending + nonzero deadline。
- **影响：未发现调度/发送语义故障。** 所有已核对 discovery deadline 消费者均以 discovery_pending 状态作为准入条件；正常 fixed-target retry/ACK 通过真实 SQLite 测试。
- **评级：Low / stale metadata consistency。** 可以在后续集中修复中考虑把状态切换到 pending 时清零 deadline，或把 deadline 从 pending rows 的语义中显式定义为历史字段；本轮不改 runtime。
- **边界：** 本轮未做升级旧版本真实 SharedPreferences 文件的整机 migration，也未做 TrackingService 完整线程/UDP 发送链；测试直接运行生产 Store SQLite API，并对 TrackingService 调用点及调度消费者做源码核对。

## 6. 生产隔离

仅新增审计测试、workflow、marker 和报告；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。

## 7. 下一步

继续 U-23：核实 `persist_outgoing_message` 独立调用不创建 `lan_peers` 表的初始化前置条件，在所有实际 service startup/worker 调用路径中是否始终先执行 schema ensure。U-22 不单独修复，留待全量审计后的统一根因归并与集中修复设计。
