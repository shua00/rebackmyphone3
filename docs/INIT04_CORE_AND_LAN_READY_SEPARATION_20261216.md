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