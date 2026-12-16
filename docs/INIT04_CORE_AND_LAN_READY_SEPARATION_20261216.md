# INIT-04 Core Service / LAN Listener READY 闭环（2026-12-16）

## 变更边界

本批仅处理 TrackingService 初始化完成状态与 LAN UDP Listener 的真实就绪状态分离。不改变 LAN P2P 握手、Peer Route、ACK、重试、端口、发现频率或发送策略；不改变 Job/Alarm 频率；不宣称能够绕过 Android/ZTE 的 Package stopped 状态；不修改生产分支。

## 原有缺口

启动 worker 在 `LAN_PATH_AND_LISTENER` 阶段刷新完整 Path Plan 并调用 `triggerRescueListener()`。Listener 的 Socket bind、Path Lease 注册、receive thread 运行和 `markIngressReady()` 都在独立线程异步完成。旧 READY 门禁仅验证前台服务和 NetworkCallback 注册，可能在 Listener 尚未具备真实接收能力时发布一个含糊的 READY。

## 本批实现

### 双状态模型

- `startupReady` / startup outcome：表示 TrackingService 核心初始化完成。
- `lanListenerState` / `lanListenerReady`：单独表示 LAN primary ingress 能力。
- LAN 状态持久化到 `device_finder_prefs`：
  - `lan_listener_state_v1`
  - `lan_listener_detail_v1`
  - `lan_listener_updated_at_v1`

状态定义：

| 状态 | 含义 |
|---|---|
| `UNKNOWN` | 尚未发布完整 Path Plan |
| `UNAVAILABLE_NO_PATH` | 已发布完整空 Path Plan，没有 LAN primary path；不阻塞 Core READY |
| `STARTING` | 有可用 primary path，Listener 尚未完成真实 ingress Lease |
| `READY` | Listener 已完成 Socket 发布、receive thread owner、当前 Path Lease/Generation 校验，并成功 `markIngressReady()` |
| `FAILED` | Listener bind/worker 启动失败，等待现有有限重试/新 Path 事件 |
| `DESTROYED` | Service 生命周期结束（不再接受状态写入） |

### 事件驱动更新

- 完整 Path Plan 发布后，根据 primary path 和实际 Listener 健康状态更新状态；空计划明确标记 `UNAVAILABLE_NO_PATH`。
- Listener owner admission 后标记 `STARTING`。
- 只有 receive loop 完成 Socket/Lease/Generation 校验并通过 `markIngressReady()` 后才发布 `READY`。
- Listener bind/worker 启动失败标记 `FAILED`；旧 Path/旧 Listener 的迟到事件不得覆盖新 Path 状态。
- Listener 正常退休或 Path 变化后，按当前完整 Path Plan 回到 `STARTING` 或 `UNAVAILABLE_NO_PATH`。
- 没有新增 timer、周期轮询、常驻线程或额外网络探测。

### Core READY 语义

Core READY 不再暗示 LAN Listener READY。没有可用 LAN Path 时，核心服务仍可完成初始化，LAN 状态独立显示不可用；有 LAN Path 时，LAN READY 只能由 Listener 的真实成功事件发布。现有 Listener 自检继续验证 Socket、线程、Runtime Lease 与 Path Generation，不信任 `isListeningForRescue` 单一布尔值。

## 回归测试

新增 `coreAndLanListenerReadinessAreIndependentCapabilities`，覆盖 UNKNOWN、无 Path、Path 存在但 Listener 未就绪、真实 READY、DESTROYED 状态决策。

扩展 `primaryPathPlanReadinessRequiresCompletePublicationAndResetsWithService`：
- 完整 AP Path Plan 发布后，只有 running flag 而没有 Socket/线程/Lease 时状态必须是 `STARTING`，不能为 READY。
- 完整空 Path Plan 必须变成 `UNAVAILABLE_NO_PATH`，且 `lanListenerReady=false`。
- 不完整快照仍保留上一个完整 Path Plan，不得误报无 Path。

## 验收边界

- 必须运行完整 Android 单测和所有 GitHub Actions Jobs；所有 Jobs 结束且通过才算本批 CI 完成。
- CI 通过不等于 ZTE 真机验收。真机仍需记录 Core READY 与 LAN Listener 状态、实际 UDP 8888 Socket/Lease、Service/PID/Process Session，以及系统冻结和 `am_uid_stopped` 上下文。
- Package stopped 不能由应用内部 Job/Alarm/Watchdog 可靠解除；该问题仍需独立系统级现场归因。


## CI 验证结果（2026-12-16）

- 首轮 Run #4020（commit `999c14e5f776a0481f68192efd48f27b6232282c`）在 Java 编译阶段失败：新增 API 21–22 fallback 判断误引用 `LanChatPathFingerprintPolicy`，正确类名为 `LanChatListenerPathFingerprintPolicy`。
- 已在候选分支仅修正该符号引用，修复提交：`1d471b1aaad437d6acc1f0fcee96b0c2f05cc26e`。
- 完整 CI Run #4021（ID `49818170809`）结果：`completed / success`；10/10 jobs 成功。
- Android build job 成功，包含 Debug 单元测试、Debug APK、Slim Release APK 构建。
- Python 全量测试、Windows Socket Binding、Windows server2 生命周期、Windows/Linux 三节点模拟器、Windows/Linux Rescue2 诊断模拟器、Armbian 最小部署包校验均成功。
- 产物：`app-diagnostic-and-slim-apks`、`server2-armbian-minimal-candidate`。
- Run URL：<https://github.com/shua00/rebackmyphone3/actions/runs/49818170809>

CI 通过仅代表候选代码通过自动化验证，不代表 ZTE 真机验收，也不代表 PR 已合并或生产分支已变更。下一阶段仍需按验收边界完成真机状态观测。


## 后续真机测试问题台账入口

项目级真机测试记录的权威位置是生产仓库 `feature/lan-p2p-v2-only` 的 [`docs/REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md`](https://github.com/shua00/rebackmyphone3/blob/feature/lan-p2p-v2-only/docs/REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md)。本候选分支只引用该台账，不在候选分支另设项目级台账。后续按测试应用 #编号登记 APK SHA256、Git commit、CI Run、相对基线代码差异和逐项问题闭环；从建立后的下一轮新测试开始，不追补重审既有 rz/1212、rz/1213、rz/1216/3973。
## INIT-04 并发状态发布修复（2026-12-17）

### 修复边界

本修复只收敛 Listener readiness 状态发布和失败预算的并发线性化点，不改变 Path 选择、Socket bind、Lease 获取/撤销、发现协议、UDP 端口、网络回调触发条件、重试时长/上限或 API 21–22 legacy Wi-Fi fallback。

- 所有 LAN readiness 状态写入在 rescueLock 下串行化；完整 Path Plan 的状态从当前完整快照和真实 Listener 健康状态计算。
- Listener STARTING / READY / FAILED 事件携带具体 LanChatListenerInstance。STARTING/READY 必须仍是 active owner；FAILED 只允许在该代仍有效且 active slot 为空时发布。
- 旧 Listener finally 的“active slot 为空”检查、退役状态发布和失败预算记账在同一个 rescueLock 临界区内完成。替换 Listener admission 与它只能有一个先后顺序：旧失败先记账时，新 Listener READY 会按原语义清零；新 Listener 先 admission 时，旧失败既不能覆盖状态，也不能污染新 Listener 的 retry budget。
- Thread.start 同步失败路径也在锁内确认当前代和空 owner 后才记失败预算；迟到失败不能给替换 Listener 增加失败计数。
- onDestroy() 在同一 rescueLock 临界区内设置 Service destroyed fence 并发布 DESTROYED；之后的迟到 Listener/Path 状态写入均被拒绝。
- 状态发布保护不短路 finally：旧实例仍执行其原有 Socket、Runtime Lease、Path resource owner、线程及 multicast lock 清理；Generation handoff 和 retry 流程仍由原有代码负责。

### 新增并发回归

新增两项真实生产 Listener 并发测试：\n\n- delayedFailedPrimaryCannotOverwriteReplacementReadyOrPoisonBackoff：使用真实生产 Listener receive loop 和受控 DatagramSocket：
1. 启动 A 并确认其真实 Path Lease；
2. 关闭 A 的 Socket，触发真实 receive-loop failure；
3. 在 A 已清理资源、进入 finally 延迟屏障后，触发同一完整 Path Plan 的 B；
4. 等待 B 获得真实 Lease 并发布 READY；
5. 放行 A 的迟到 finally tail；
6. 断言最终状态仍为 READY、失败预算为 0、B Socket 仍打开、Runtime 中只有 B 的 primary Lease。

该测试专门验证“旧实例失败已发生，但替换实例已接管并 READY”的交错，而不是只测试状态解析函数。

- retiredFailurePublicationSerializesBeforeReplacementAdmission：在 A 已清理并进入“空 owner 已检查、FAILED 尚未发布”的临界区时暂停 A；启动 B 的 admission 线程，确认它确实阻塞在同一 owner 锁上；放行 A 后，验证 A 先发布失败、B 随后接管并达到 READY，最终失败预算归零且只有 B 的 Lease 留存。
- startupReadyBelongsToItsServiceInstanceAndIsClearedOnDestroy 同时验证 DESTROYED 是终态：销毁后再触发 Path 状态发布，状态仍必须是 DESTROYED。

### 本轮证据状态

- 实现提交：826ec74218128f7eea6123c7e75c8811230c4fb6。
- 补充旧线程迟到失败的 backoff 保护：ee29e3802f5076dc654f26531bf9a567770f9194。
- 新增真实失败/替换回归：04f0f336ddf73bde1b1eca112b39d3de4c9288ae。\n- 新增临界区线性化屏障与回归：b57824614f1db5948cbfcdba2ebe55b8f8a4505d、d6f77915cb2f689c7d8978990f2c7cd5031174e7。\n- 新增 DESTROYED 终态断言：0aca598d6d7eeea72845f96e69b0f0c2cbdcb21d；并验证 destroyed 后 lanListenerReady=false：6bd346eb9cbd642e920212b5c62a048d19ce18f4。\n- 退役状态发布增加 active Service epoch 所有权约束：05c248707ba7e4668ae6263b2a3a2d5297f0d781。
- 完整 CI Run #4029（ID 49858388723）对应运行时代码/测试 commit 6bd346eb9cbd642e920212b5c62a048d19ce18f4：completed / success，10/10 jobs 全部 success。
- Android build job：testDebugUnitTest、assembleDebug、assembleRelease 均成功；build job 完成并成功上传两个 APK 变体。
- 其余验证：Python 全量单测、Windows Socket Binding、Windows server2 生命周期、Windows/Linux 三节点模拟器、Windows/Linux Rescue2 诊断模拟器、Armbian 最小包校验均成功。
- Run URL：https://github.com/shua00/rebackmyphone3/actions/runs/49858388723
- APK artifact：app-diagnostic-and-slim-apks，ID 17029367039，936802 bytes，SHA-256 a119738d6445f7eb1c054b4da9fdd763af1ac71c1c638a474bbe10428b82da8c，expires 2027-03-16。
- 已下载并核对 artifact ZIP 内实际文件名、大小及 SHA-256：
  - diagnostic/rebackmyphone3-diagnostic-debug.apk：564290 bytes，SHA-256 9fc775a258f13a621207a00d934dffbae83818620cb2307a82347882d99b6e7f。
  - slim/rebackmyphone3-slim-release-unsigned.apk：380155 bytes，SHA-256 bdb48734f0c4d8b9a199d737d3a29fc798759eaaafcdee7c34c07ca9e7d72774。
- 功能安装候选应使用 Slim Release；诊断复现才使用 Diagnostic Debug。当前仍不建议安装，需先完成候选代码审查及明确真机验收计划。
- Armbian artifact：server2-armbian-minimal-candidate，ID 17028471330，123281 bytes，SHA-256 aac9594cc90d84e09f8d788e045d33abb7cb9af17d500cd763beda7045078ecc。
- 中间 Run #4027 曾有一项既有测试 delayedAckFromRetiredPathCannotConfirmFixedOutboxTarget 在 2 秒 ACK worker idle barrier 处失败；同一测试集在 #4025、#4026、#4028、#4029 均通过，且最终 #4029 的完整 Android 单测和构建成功。该次失败按时序型偶发记录，不作为隐藏失败；最终验收以当前代码 commit 对应的 #4029 为准。
- CI 后再核对当前 PR head 与 Run #4029 测试 commit：TrackingService.java 和 TrackingServiceLifecycleTest.java 的 Git blob SHA 完全一致，分别为 446c589893ec31345507c51dce3107a966d82226、49b65efe418570116a794527c282646a5c817b68；后续仅文档更新。
- 静态锁顺序复核：Path Plan / trigger 入口采用既有 lanPathReconcileLock → rescueLock 顺序；rescueLock 临界区没有反向获取 lanPathReconcileLock、lanChatListenerRetryLock 或 LanDispatchGate；onDestroy 在释放 rescueLock 后才获取 lanPathReconcileLock。未发现本次新增反向锁序。
- PR 当前 head 在 CI 运行后仅追加候选文档记录；Android 源码与测试与 Run #4029 所验 commit 一致。未合并、未安装、未修改生产分支。