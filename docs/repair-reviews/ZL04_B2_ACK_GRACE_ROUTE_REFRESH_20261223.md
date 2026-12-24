# ZL-04/ZL-05 B2：ACK grace route-refresh 判定统一（2026-12-23）

## 1. 目标与问题定义

B1 完成 per-target Outbox deadline 后，继续处理 ACK grace 收尾中的 route-refresh 决策。旧逻辑在固定目标未全部 ACK 时使用：

`hadUdpDispatchAttempt || buildAdmittedPeerCount == 0`

该条件把“本轮没有 build admission”错误地兼作“没有路由”。但 build admission 可能为 0，是因为存在 route candidate、而所有候选目标仍处于各自 retry backoff。此时触发 subnet discovery 不会增加当前可发送性，反而会制造无效发现流量。

B2 的目标是明确区分四个事实：
1. `routeCandidates`：路径/endpoint 选择器为固定目标提供的路由候选；
2. `buildAdmitted`：通过 ACK 状态和 per-target retry deadline 后，允许构建数据包并进入 ACK wait set 的目标；
3. `actual UDP attempts`：真实 UDP datagram dispatch 已进入发送边界；
4. `ACKed`：SQLite 中目标 ACK 的持久化状态。

这些指标不再互相代替。

## 2. 实施内容

候选分支：`test/zl04-target-admission-20261223`

- 新增 `LanChatAckGraceRouteRefreshPolicy`，将固定目标 ACK grace 收尾结果显式分类：
  - `NO_FIXED_TARGETS`：空目标消息，继续由原 discovery-window policy 管理；
  - `ALL_TARGETS_ACKED`：持久化目标全部 ACK，不请求 route refresh；
  - `UDP_ATTEMPTED_WITH_MISSING_ACK`：发生真实 UDP 尝试但仍缺 ACK，允许受限 refresh；
  - `NO_ROUTE_CANDIDATE`：没有可用 route candidate，允许受限 refresh；
  - `ROUTE_CANDIDATE_HELD_BEFORE_UDP`：存在 route candidate，但尚未发生 UDP 尝试；不触发 refresh。
- `buildAdmittedCount` 保留为诊断/状态观测输入，但不再决定 route 是否存在。route candidate 存在且目标被 backoff 阻挡时，不产生 subnet discovery。
- 将 route candidate count 从预锁路由快照传递至 ACK grace completion，保证决策使用同一消息本轮的候选快照。
- 增加不可能计数关系校验：build admission 不得大于 route candidates，route candidates 不得大于固定目标数。
- 继续保留 `lastPeerDiscoveryAt` 冷却；ACK grace 不清空冷却、不将普通 ACK timeout 伪装成网络恢复事件。
- 不改 SQLite durable attempt、per-target retry budget、RouteBinding、Listener Lease、socket/listener generation 或最终 UDP send gate。

## 3. 测试

新增 `LanChatAckGraceRouteRefreshPolicyTest`，覆盖：
- route candidate 存在、build admission 为 0（backoff）时不刷新；
- build admitted 但没有实际 UDP attempt 时不伪装成发送尝试；
- 没有 route candidate 时允许受限刷新；
- 真实 UDP attempt 且缺 ACK 时允许受限刷新；
- durable all-ACK 状态抑制刷新；
- 空目标消息仍交由原 discovery-window；
- 不可能的 admission 计数被拒绝。

更新 Python 源码契约测试，验证生产收尾方法调用独立 policy、传入 route candidate 状态、保留路由所有权，并移除绑定旧表达式的字符串断言。未删除测试或放宽最终发送门禁。

## 4. 代码成本与 CI 证据

- B2 起点：`402375538350ebd643d01e9cee5b1c829a902f3c`（B1 final）。
- B2 最终 HEAD：`db111737b6f1aa24dac2eb1502bea6c2aa33bfb3`。
- compare：ahead 9 / behind 0。
- 5 files，+116 / -21。
- 最终 Actions Run：[#4317](https://github.com/shua00/rebackmyphone3/actions/runs/51312704341)，Run ID `51312704341`，tested SHA 与最终 HEAD 一致，8/8 jobs completed/success。
- Python：616 tests，1 skipped，0 failures。
- Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 均成功。
- Android：`testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。
- Artifact：ID `17654032176`，843,181 bytes，zip SHA256 `417173e0a0a8958940f2e9c56d06434b7b24c513dbc066f7b3bff1494ab4047a`。仅生成，未安装。

### 首轮 CI 失败记录

- Run #4312 测试了中间 SHA `e6c42d34c9d0a29df11285927a6f53d088c705cd`；Python 616 tests 中出现 3 failures / 2 errors / 1 skipped。
- 失败均为旧静态契约仍寻找旧条件 `hadUdpDispatchAttempt || buildAdmittedPeerCount == 0` 或旧日志措辞；其中两处测试因旧条件字符串不存在而抛 ValueError，另有测试把注释中的说明误当成旧逻辑。没有证据指向 runtime regression。
- 同一中间 SHA 的 Android build 被路径检测跳过：多次连续 push 后，workflow 的 push-diff detector 只比较最后一次 push 的 before/after，未覆盖更早提交中的 Android 文件。随后补发 Android 文件注释变更触发完整 Android build；最终以精确最终 SHA 的 Run #4317 8/8 success 为验收结果。
- 上述首轮失败未隐藏、未删除测试；修复的是过期契约断言，并以新策略行为测试取代旧实现字符串依赖。

## 5. 证据边界与风险

- CI 证明候选代码通过当前 Python、Windows/Ubuntu 模拟器、Android unit/Robolectric 和 APK build；不证明物理 LAN、真实设备网络切换、Armbian/systemd reboot 或现场 E4/E5。
- #4029 的最终 ACK / 发送端 Outbox terminal state 仍未因此闭环。
- B1 Run #4308 的双 Service UDP receive timeout 仍登记为间歇性 CI 观察项；B2 Run #4317 未出现对应失败，但不能据此宣称已定位或消除其根因。
- 没有安装 APK、没有现场 CPU/能耗测量。

## 6. 状态与下一批

**B2 状态：** `B2_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED`。

候选继续停留在 `test/zl04-target-admission-20261223`，未创建 PR、未合并、未 cherry-pick 到生产。生产 runtime 0 修改。

下一批可进入 **B3：fragment cache / protocol preflight**，但应继续按批次审计、实现和完整 CI；B3 不得弱化 ACK、身份认证、Path/Lease 或发送门禁。

最终状态：`B2_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING`。


## 7. 后续 B3 实施结果

B3 已在同一候选分支完成，最终 HEAD e02b90751a1e1c5ae9196bbed38303411ae51c51，CI Run #4338 8/8 success。详见 docs/repair-reviews/ZL04_B3_FRAGMENT_CACHE_PREFLIGHT_20261223.md。B3 复用消息级 fragment payload，target JSON/HMAC 仍独立；接收 cache 32 sessions / 2 MiB / 30min bounds 保持。B1–B3 均 candidate-only，#4029/E4/E5 仍 pending。
