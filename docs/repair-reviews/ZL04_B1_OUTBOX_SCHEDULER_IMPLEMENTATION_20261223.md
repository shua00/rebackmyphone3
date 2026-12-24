# ZL-04/ZL-05 B1：Outbox per-target deadline 与单 timer 实施报告（2026-12-23）

> 状态：B1_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING
>
> 实施经用户明确批准，承载分支复用现有候选 `test/zl04-target-admission-20261223`。没有创建新分支、没有 PR、没有合并到生产、没有安装 APK、没有设备/Armbian 操作。

## 1. 固定基线与最终证据

| 项目 | 值 |
|---|---|
| 候选承载分支 | `test/zl04-target-admission-20261223` |
| B1 起点 HEAD | `14f3dd92d99b4b6301adcab68182b6971db0b6a9` |
| B1 最终 HEAD | `402375538350ebd643d01e9cee5b1c829a902f3c` |
| compare | ahead 9 / behind 0 |
| 文件差异 | 9 files，+386 / -44 |
| 最终 Actions Run | #4308 / `51309884662` |
| tested SHA | `402375538350ebd643d01e9cee5b1c829a902f3c` |
| 最终状态 | 8/8 jobs completed / success |

[GitHub Actions Run #4308](https://github.com/shua00/rebackmyphone3/actions/runs/51309884662)

最终 job 清单：
- validate-python：success，616 tests，1 skipped，0 failures；
- validate-windows-socket-binding：success；
- Windows / Ubuntu three-node simulator：均 success；
- Windows / Ubuntu Rescue2 diagnostic reference model：均 success；
- detect-android-changes：success；
- Android build：success。

Android build 执行 `testDebugUnitTest`、Debug APK build 和 Release APK build。最终两项构建均报告 `BUILD SUCCESSFUL`（Debug 1m47s；Release 18s）。

Artifact：
- ID：`17653101960`
- name：`app-diagnostic-and-slim-apks`
- zip size：841,278 bytes
- zip SHA256：`295971660abbedac5833435843271a27597a5e5f410bc2c8ef84536e045721d6`
- 包含 diagnostic Debug APK 与 slim unsigned Release APK；仅生成 artifact，没有安装或部署。

### 1.1 CI 失败与重试记录

- #4305/#4306 的 Python job 曾失败，原因是静态契约测试仍断言旧的 message-level/5s/boolean wake 代码和旧 recovery-event 单行语法；已将测试更新为检查新 per-target planner、generation timer 和 recovery probe permission，不是删除或跳过测试。
- #4303 暴露一处 planner test fixture 把无路由 peer 错放进 fresh-route 集合；修正测试数据。
- #4308 首次 Android build 曾在 `TrackingServiceTwoInstanceUdpSessionIntegrationTest.twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession` 的 UDP receive helper（测试行252）出现一次 `SocketTimeoutException`。仅重跑该失败 build job（job ID `158508048393`），同一 tested SHA 后续完整 build 成功。没有通过修改/删除该集成测试消除失败。该间歇性 UDP 测试现象保留为观察项，后续 CI 继续跟踪。
- 最终 Run #4308 的所有 jobs 均已终态；build 的重跑也已 completed/success。不能把早期失败记录抹掉，也不能把它们误写成最终 Run 失败。

## 2. B1 实际实现

### 2.1 per-target retry deadline

新增 `LanChatOutboxWakePlanner`：
- 对有 fresh route 的 fixed target，按该 target 的 `lastAttemptAtMs + retryDelayAfterAttemptMs(attemptCount)` 计算 deadline；不再由一个消息级 minimumAttempts 代表所有 peer。
- 对 `attemptCount=0`、但已有 fresh route 的 durable target，安排 1.5 秒 bounded first-dispatch continuation。此项修复进程重启或每次 3×3 bounded batch 后，尚未尝试的可路由消息被遗留的问题。
- ACKed、retry budget exhausted 和无 fresh route 的目标不参与普通 target retry deadline。

### 2.2 no-route peer：事件优先 + 60 秒低频兜底

- Network / Path / Listener 恢复仍由既有 recovery event 驱动；authenticated peer recovery 仍保持 peer-scoped，不重置其他 peer 的 retry budget。
- 低频 fallback 只对存在可用历史 endpoint/允许端口的目标建立 timer；没有可用 challenge endpoint 的目标不产生无意义的周期 wake。
- fallback interval 为每 Peer 60 秒，不再用 ZL-04 的 5 秒 message-level unattempted-route probe 作为 fixed-target 主调度。
- **真实 directed challenge 排队入口也有 per-peer cooldown 门禁**，不只是在 planner 中计算 60 秒。健康 Peer 的短 deadline 唤醒不能反复顺带 challenge 离线 Peer。
- 全局 Path/Listener recovery event 清除全局 probe cooldown；verified peer-specific recovery 只清除对应 peer 的 cooldown。
- challenge executor admission 被拒绝时回滚本次 probe reservation；已有 in-flight token 仍阻止同一 peer 并发重复排队。
- overdue probe 若位于当前 3×3 bounded work slice 之后，下一 continuation 至少等待 1.5 秒，避免 overdue timer 以 1ms 频率空转。

### 2.3 单一 deadline timer 所有权

新增 `LanChatOutboxWakeTimer`：
- 复用现有 `lanChatScheduler`，没有新增常驻线程、周期 polling worker 或 per-message timer。
- 保存单一 ScheduledFuture、具体 deadline 和 generation。
- 新 deadline 更早时替换旧 timer；更晚时保留已有更早 timer。
- cancel/replacement 后即使旧 callback 已出队，也由 generation 检查拒绝 stale callback。
- 即时 retry/recovery event 会取消普通 Outbox timer；Service destroy 也取消 timer 并清理 peer probe bookkeeping。

### 2.4 pending snapshot 上限修复

`LanChatStore.loadPending()` 的 SQL limit 从硬编码 50 改为 `MAX_PENDING_MESSAGES` 策略上限（200），同时继续尊重调用者更小的 limit。

这修复了 policy 允许读取 200 条、但 SQL 实际只返回前 50 条的隐藏截断。回归测试插入 75 条 pending rows，验证读取 75 条、调用者 limit=25 返回25条、请求500仍受策略上限约束。

## 3. 新增与更新测试

- `LanChatOutboxWakePlannerTest`：
  - per-target 最早 deadline；
  - ACKed/exhausted/no-route target 排除；
  - fresh-route unattempted target 1.5s continuation；
  - per-peer 60s fallback；
  - 实际 challenge cooldown 跨消息限频；
  - 没有历史 challenge endpoint 时不安排 fallback；
  - offline peer 的 fallback deadline 不拖慢 healthy peer；
  - overdue probe 在 bounded batch 后使用1.5s continuation而非1ms loop。
- `LanChatOutboxWakeTimerTest`：
  - 更早 deadline 替换较晚 timer；
  - 更晚 deadline 不替换已有 timer；
  - 单一 live timer；
  - stale callback generation rejection；
  - cancel 后 callback 不唤醒。
- `LanChatStorePersistenceTest`：75条 pending row 超过旧50条上限的回归。
- `tests/test_lan_p2p_core.py`：静态契约更新为检查 per-target planner、timer ownership、generation、真实 directed challenge cooldown 和 recovery event 例外；未删除原测试。
- 全量 Python 验证：616 tests，1 skipped，0 failures。
- Android `testDebugUnitTest` 与 Debug/Release 构建在最终同一 tested SHA 上成功。

## 4. 保留的 ZL-04/ZL-05 语义与未包含内容

B1 仅统一 Outbox scheduler，不替代 ZL-04/ZL-05 其他修复：
- 保留 ZL-04 `handleLanChatPrimaryDispatchFailure()` 显式 handler seam。
- 保留 ZL-05B Listener / ACK / blocking idle receive / 双 TrackingService durable UDP session 变化。
- 不削弱 Path / Lease / generation 最终发送门禁、RouteBinding 或事务性 `markAttempt()`。
- 不改变 retry budget 的 global-vs-peer recovery 权限模型。
- 不改变 ACK grace route-refresh 判定；该差异留给 B2 单独审计和测试。
- 未移植 fragment packet cache / worst-case envelope preflight（B3）。
- 未移植 ZL-03 Service-level mixed-target / Path A→B tests（B4）。
- 未移植 FileLogger Batch D（B5）。

## 5. 证据边界与风险

- CI 证明候选代码在当前自动化套件、Windows/Ubuntu 模拟器和 Android Robolectric/unit test/build 中通过；不证明物理 LAN、真实设备网络切换、Armbian/systemd reboot 或现场 E4/E5。
- #4029 现场最终 ACK / 发送端 Outbox terminal state 仍未因此闭环。
- per-peer 60秒 fallback、1.5秒 bounded continuation 是策略参数，不是设备实测的最优值；尚无真机 CPU/唤醒/能耗测量。
- Android 双 Service UDP session 测试有一次 receive timeout，重跑同一 SHA 成功；作为间歇性测试风险保留，不作现场故障证据，也不忽略。
- Artifact 已生成但未安装；生产 authoritative branch runtime 未改变。

## 6. 决策与下一批

**B1 状态：** `B1_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED`。

候选分支继续停留在 `test/zl04-target-admission-20261223`，当前 HEAD `402375538350ebd643d01e9cee5b1c829a902f3c`。未创建 PR、未合并、未 cherry-pick 到生产。

后续 B2 已在同一候选分支完成，见 `docs/repair-reviews/ZL04_B2_ACK_GRACE_ROUTE_REFRESH_20261223.md`。B2 将 routeCandidates、buildAdmitted、actual UDP attempts、ACKed 分离，并验证“有 route candidate 但目标处于 backoff 时不触发无效 route discovery”。B2 最终 CI #4317 8/8 success；下一批可评估 B3 fragment cache / protocol preflight。

最终状态：`B1_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING`。
