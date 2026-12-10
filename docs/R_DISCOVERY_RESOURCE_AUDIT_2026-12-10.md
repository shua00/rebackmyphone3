# R-DISCOVERY / R-RESOURCE 只读审计与 Characterization 计划

日期：2026-12-10  
审计基线：生产分支 `feature/lan-p2p-v2-only`，生产代码基线 `8cfccd7c8afe91426888f027b60c6727ca1fe6c9`  
隔离工作分支：`test/r-discovery-resource-characterization-20261210`  
本文件状态：静态审计已完成第一轮；动态 Characterization 尚未实施。  
运行时代码：未修改。

## 1. 本轮边界

- R-ACK / R-RETRY 已合并生产，生产 CI Run #2994 对应生产 SHA，8/8 Jobs success。
- 本轮只审计 R-DISCOVERY / R-RESOURCE，不改生产代码、协议、SQLite schema、重试常量、退避参数或 R-08 WINDOW 收件人准入规则。
- 所有风险先通过可重复测试或设备资源观测确认；不根据单段日志直接调整冷却/超时参数。

## 2. R-DISCOVERY 静态观察

生产源码：`app/src/main/java/com/example/devicefinder/TrackingService.java`，Blob `b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03`。

### 2.1 发现节流与刷新周期存在口径差异

- TrackingService 声明 `PEER_DISCOVERY_REFRESH_MS = 30_000L`，全文件未找到使用点。
- 实际消息发现入口调用 `LanChatRetryPolicy.shouldRunPeerDiscovery()`，其门槛为 `PEER_DISCOVERY_COOLDOWN_MS = 1_500L`。
- `peerDiscoveryInFlight` 在广播数据报发送任务的 finally 中立即清除；对应 nonce / challenge timeout 仍可存活至 `LAN_PEER_CHALLENGE_TIMEOUT_MS`（当前 2,500ms）。
- 这意味着 1.5 秒冷却只约束广播发送起点，不代表上一轮 challenge 已经得到响应或超时。需要动态验证是否存在多个未完成 challenge 同时存活，以及是否造成重复广播/ACK/Peer Executor 工作。

### 2.2 固定目标重试会触发辅助发现

- `transmitLocalUdpMessage()` 中，任一未 ACK 固定 target 若 `attemptCount > 0`，即令 `discoveryNeeded = true`；即使当前 Peer route 仍 fresh，也会进入发现节流判断。
- 设计意图是捕获 Peer 静默换 IP，但当前触发条件没有按 route age / path generation / 上次 challenge 结果细分。
- 固定目标的 UDP payload 仍受 per-target retry/ACK gate 保护；本观察只涉及额外发现控制流，不代表已确认正文重发越权。

### 2.3 每轮广播成本

- 消息发现对一个 broadcast address 向 8888、8887、8889、8890 四个端口发送 peer.hello。
- Secondary path 启动时也向四个端口发送一次 peer.hello。
- 入站 peer.hello 在同一路径应答 peer.ack 后，如果 RouteBinding 不匹配，会发起定向 challenge；定向 challenge 有 peer 级排队去重，但 broadcast nonce 仍需按各自生命周期管理。
- 多路径时必须分别观察各 Path Generation 的广播数，不能把多个接口的流量合并后误判为单路径重复。

### 2.4 当前测试覆盖边界

- `LanChatRetryPolicyTest` 覆盖 1.5 秒纯策略冷却、Outbox wake delay、真实恢复事件 bypass 与 ACK-timeout route-refresh 不 bypass。
- `LanChatTargetDatagramDispatcherTest` / `LanChatRetryProbeAdmissionTest` 覆盖 ACK 与目标级 Challenge/UDP 的 per-target 门禁。
- `TrackingServiceLifecycleTest` 覆盖 Secondary Listener 普通 chat.ack 生产入口与 WINDOW 正/负准入。
- 尚未发现覆盖多消息并发触发时的 Service 级发现合并、challenge nonce 在途上限、跨 Path Generation 隔离和发现报文计数的动态测试。

## 3. R-RESOURCE 静态观察

同一 TrackingService 源码中存在以下专用执行器（均为固定核心线程配置、有限队列、AbortPolicy；未见对这些 ThreadPoolExecutor 开启 core thread timeout）：

| 执行器 | 核心线程 | 队列容量 |
|---|---:|---:|
| LanChat-Persist | 1 | 100 |
| LanChat-Immediate | 1 | 100 |
| LanChat Send | 1 | 100 |
| LanChat-Control | 1 | 128 |
| LanChat-Ack | 1 | 256 |
| LanChat-Fragment-Send | 2 | 64 |
| LanChat-Peer | 1 | 128 |
| LanChat-Probe | 1 | 64 |
| LanChat-IO | 2 | 128 |
| TrackingService-Maintenance | 1 | 8 |
| reportExecutor | 5 | 20 |
| LanChat-Scheduler | 1 | 默认 ScheduledThreadPoolExecutor 延迟队列 |

- 上表固定核心线程数合计最多 17；这是各池都曾被激活时的配置上限，不代表启动时立即创建 17 个线程，也不代表实测常驻线程数。
- 有界普通 Executor 队列容量合计 1,096（不含 Scheduler）；队列任务实际内存取决于闭包捕获内容，不能把容量直接等同于内存占用。
- `Executors.newSingleThreadScheduledExecutor` 使用默认延迟任务队列；`scheduleLanChatTask()` 不保留返回的 ScheduledFuture，也没有按 taskName 通用取消/替换机制。Challenge timeout 等短期任务完成后可能保留到截止时间再执行 no-op；其峰值需要通过压力测试测量。
- Service teardown 会 shutdown 各通信 Executor 与 Scheduler，并在队列终止后关闭 SQLite；此生命周期行为不等同于低负载空闲时线程自动回收。

以上均为静态配置事实/风险候选，不是已确认资源泄漏或 OOM 缺陷。

## 4. 动态 Characterization 计划

### R-DISCOVERY-01：同一消息/目标重复发送

- 同一固定 target 在 route fresh、未 ACK、attemptCount 递增情况下执行多轮重试。
- 记录每轮 peer.hello broadcast、定向 challenge、peer.ack、nonce 在途数、队列长度和路径代数。
- 验证是否按预期节流；对照 30 秒 refresh 注释与 1.5 秒实际策略，不先改常量。

### R-DISCOVERY-02：多消息并发与 ACK grace 交错

- 多条消息同时完成 ACK grace；同一 Peer、不同 Peer、一个已 ACK/一个 pending。
- 验证 route refresh 是否合并、已 ACK Peer 是否继续被 challenge、是否发生重复全网广播。
- 固定目标收件人快照和 R-08 WINDOW deadline 不得被扩张或延长。

### R-DISCOVERY-03：路径隔离与失效恢复

- 同时模拟 Primary/Secondary 两个 Path Generation。
- 只失效 Path A 时，确认 Path B 的 nonce、route 和发现节流状态不被错误清空。
- Path A 重建后只允许新 Generation 发包；旧 Context 零发送。
- 网络变化、接口地址变化和热点/STA 切换分别记录触发的发现广播数。

### R-RESOURCE-01：执行器静置基线

- 无待发消息、无待确认 Peer、无网络变化，观察线程数、CPU、Wakeup、Scheduler pending task、Executor queue、Socket 数。
- 分别记录 Service 刚启动、执行一次聊天后静置、连续 10 分钟静置三个阶段。
- 区分 Android 平台/OEM 自身线程，避免将系统线程误计入本服务。

### R-RESOURCE-02：可控突发与背压

- 模拟多 Peer 同时 peer.hello、消息重试、分片 ACK、route refresh 与慢 SQLite。
- 记录每个 Executor active/pool/queue/rejected、Scheduler 队列峰值、pending challenge 数和任务等待时间。
- 验证队列满时保留持久化 Outbox、ACK 不被低优先级发现工作饿死，且不会创建无界补偿任务。

### R-RESOURCE-03：停止与资源回收

- 在空闲、队列非空、challenge timeout 在途三种状态销毁 Service。
- 验证新任务被拒绝、旧 Path Context 不再发送、Executor/Scheduler 最终终止、SQLite 最后关闭。
- 设备级 Doze/OEM 进程回收需单独标注；CI 不能替代真机观测。

## 5. 验收原则与停止条件

- 先建立可复现的当前行为与资源数据，再决定是否需要最小生产改动。
- 任何修复必须证明：无伙伴静置不增加持续轮询；多消息发现合并；不同 Peer/Path 故障域隔离；ACK 已完成目标不再被探测；固定收件人集合不扩张。
- 不改变 R-08 WINDOW 单策略、目标级重试常量、现有退避参数，除非另立决策并取得明确证据。
- 本计划完成前不宣称 R-DISCOVERY / R-RESOURCE 已关闭，不把静态检查或 CI 单测升级为真实设备资源验收。
