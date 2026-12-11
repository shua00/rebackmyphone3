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


## 6. 第二轮源码证据与 Characterization 细化（2026-12-10）

本节基于隔离分支当前 TrackingService.java（Blob b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03，11,429 行）逐段复核；仍然只记录行为，不修改运行时代码。

### 6.1 发现门闩的真实作用域

- peerDiscoveryInFlight 声明于 526–527 行；消息发现准入在 7617–7620 行先通过 1,500ms 冷却，再执行 compareAndSet(false, true)。
- challenge nonce / latch 在 7634–7637 行创建，超时任务在 7642–7647 行注册，时长为 2,500ms。
- 广播任务在 7654 行进入 Probe Executor；其 finally 在 7706–7709 行立即释放 peerDiscoveryInFlight，并不等待 nonce 完成或超时。
- 因此门闩的准确语义是“限制同时进行的广播发送任务”，不是“限制同时存在的未完成 discovery challenge”。在上一轮 challenge 仍有效的 2.5 秒内，冷却窗口到期后，后续消息重试仍可能准入另一 nonce。**这是源码可证明的并发窗口，不等同于已证明实际广播风暴或用户可见故障。**
- 具体触发链：7605–7613 行遍历未 ACK 固定目标；只要 route 不 fresh，或 attemptCount > 0，即设置 discoveryNeeded。故即使 route 当前 fresh，已有发送尝试的未 ACK 目标也会请求辅助发现；随后是否广播仍受 1,500ms 冷却与发送门闩控制。
- 每个广播目标地址依次向 8888、8887、8889、8890 发包（7675–7688 行）。实际成本计数必须按 Path Generation、nonce、端口拆分。

### 6.2 可以直接落地的确定性测试矩阵

在不触碰生产常量的前提下，动态测试至少应分别记录以下时间点，而不能只断言 shouldRunPeerDiscovery：

1. t=0：消息 A 准入，创建 nonce-A；广播发送任务完成，释放 in-flight。
2. t=1,499ms：消息 B 请求发现，必须被冷却挡住。
3. t=1,500ms：消息 B 再请求；若 A 尚未收到 ACK 且未到 2,500ms 超时，当前源码允许 B 创建 nonce-B。测试应记录 pending nonce 数是否达到 2。
4. t=2,500ms：nonce-A 超时清理；验证不会清除 nonce-B。
5. 同一时间多消息并发：记录 Probe Executor 实际广播任务数、每个 nonce 的 hello 数据报数、调度器队列长度和目标 ACK 状态。
6. 已 ACK 目标：重新执行辅助发现准入前，确认遍历逻辑跳过该目标；同时保留一个 pending 目标，确保测试不会错误地把整条消息视为已完成。

测试应使用可控时钟/调度器和可注入的 UDP 发送记录器。若现有测试结构无法注入这些依赖，不应为了测试而先重构整个 TrackingService；先寻找最小纯 Java seam，或将此项标为需 Robolectric/仪器测试验证。

### 6.3 R-RESOURCE 生命周期的进一步核对

- 所有专用 ThreadPoolExecutor 在字段初始化处采用 core=max、有限 LinkedBlockingQueue、AbortPolicy；未见 allowCoreThreadTimeOut(true)。这只说明线程一旦创建后不会因空闲超时自行回收，不代表它们在未使用前就全部启动。
- lanChatScheduler 为单线程 ScheduledExecutorService（817–822 行）。scheduleLanChatTask 在 830–840 行调用 schedule，未保存 ScheduledFuture；正常到期后由任务自身检查并清理 nonce。当前路径没有通用的 taskName 替换/取消句柄。
- Service teardown 在 11136–11147 行对普通通信池调用 shutdown、对 Scheduler 调用 shutdownNow；随后 closeLanChatStoreAfterExecutors 依次等待相关 Executor 终止，再于 11037–11045 行关闭 SQLite。
- 等待逻辑在 11052–11062 行循环调用 5 秒 awaitTermination，直到 isTerminated；没有总超时。若某个已接收任务永久阻塞，关闭 SQLite 的 daemon closer 也会一直等待。**这是 teardown 的待验证边界，不是已确认发生的挂起。**
- 后续资源测试必须把“队列排空”和“执行器终止”分别计时；同时注入一个可控阻塞任务验证关闭等待行为，不能仅凭 shutdown 被调用就判定资源已回收。

### 6.4 本轮结论

目前有两个值得优先 Characterize 的边界：
- Discovery：广播发送门闩在发送结束即释放，短于 challenge 生命周期的冷却允许多个 nonce 生命周期重叠。
- Teardown：SQLite closer 等待所有执行器无限期终止，单个阻塞任务可能延长存储关闭时间。

尚未证明它们已导致生产故障；本轮不改动代码、冷却/超时常量、退避参数或 R-08 WINDOW。下一步先在隔离分支补充可控时钟/调度器测试 seam 的可行性审查，并对 teardown 等待逻辑设计不依赖真机的可控阻塞测试；设备静置 CPU、唤醒与 Socket 数仍须后续真机观测。


## 7. 现有 Robolectric 测试复用性审查

已检查现有测试，不重复建设已有覆盖：

- app/src/test/java/com/example/devicefinder/TrackingServiceLifecycleTest.java 已使用 Robolectric ServiceController 和反射访问 Service 私有字段/方法；可建立合成 Path Generation、启动真实 secondary listener、通过 UDP 注入认证数据包。
- 该文件的 destroyDrainsAcceptedAuthenticatedMessageBeforeClosingStoreAndSuppressesAck（约 408–544 行）已通过 CountDownLatch 阻塞真实 IO executor 中的持久化任务，调用 Service Destroy，再释放任务并断言 Inbox 持久化完成、Executor 终止、SQLite Store 最后关闭。故 teardown 的“已接收任务必须排空后关闭 Store”已有生产路径测试，不应重复写一份同义测试。
- 同文件也覆盖分片 ACK 持久化、销毁时拒绝迟到认证包、Secondary Listener worker 和 Path Owner 撤销。后续 R-RESOURCE 应聚焦尚缺的“阻塞任务导致 Store closer 无期限等待”边界，以及各 Executor/Scheduler 的 queue/active/pool 观测，而不是重测已覆盖的正常 drain。
- R-DISCOVERY 当前没有相应的 Service 级时间控制测试。现有 LanChatRetryPolicyTest 只验证 1,500ms 纯函数冷却；LanChatRetryProbeAdmissionTest 验证目标级 ACK/Probe 门禁，不能证明多 nonce 是否重叠。
- TrackingServiceLifecycleTest 具备反射和 Robolectric 基础，但 discovery 生产路径依赖真实 ScheduledExecutorService、Probe Executor、Socket Dispatch Context 和网络广播地址。用 Thread.sleep 直接等待 1.5/2.5 秒会让测试变慢且脆弱；单测策略函数也无法覆盖生产竞态。最小可靠方案是先引入可替换的时钟/调度器与 UDP 发送记录 seam，或为 DiscoveryAdmission 单独提取纯 Java 状态协调器并保持现有调用顺序/常量不变。此类 seam 属于运行时代码变化，必须先在隔离分支做差异审查和行为等价验证，不能直接改生产分支。

### 本轮测试建设决策

当前先不添加会模拟而非执行生产路径的“伪 Characterization”测试。已有 teardown drain 测试复用结论已明确；Discovery 需要最小可控依赖 seam 才能验证 nonce overlap、同一 Peer 定向去重和 Path Generation 隔离。下一步先审查现有 Path Lifecycle/Dispatch Context API 是否能提供 seam，而不改变实际运行行为；确定 seam 后再新增测试并跑 Android 单测，最后再安排单次候选完整 CI。


## 8. Path Generation 与 Directed Challenge 去重的既有覆盖/边界（2026-12-10）

### 8.1 Path Generation 隔离已有纯 Java 覆盖

复核 LanPathLifecycleTest 后，原审计中的“缺少跨 Path Generation 隔离动态测试”需要收窄：已有 independentPathsRetainIndependentGenerations 测试明确验证移除 Wi-Fi Path 不会使 AP Path 的 Generation 失效；removedPathIsRetiredOnceAndReappearanceGetsHigherGeneration 验证路径重现时 generation 递增；LanChatDispatchContextTest 进一步验证 context 绑定精确 Lease、Owner 和 Path Version，Owner 撤销后旧 context 不得 dispatch。

因此，逻辑层 Path Generation 隔离已有单元测试证据。尚未覆盖的是 TrackingService 多 Listener 同时运行时，某一 Path 失效/重建对另一 Path 的真实 UDP ingress、challenge nonce 和 route binding 的端到端影响。后续只补这层集成覆盖，不再重复写 Lifecycle 纯逻辑测试。

### 8.2 Directed Challenge 去重的真实作用域

- pendingPeerChallengeDispatches 是 peerId -> token 的并发映射，覆盖从定向 challenge 进入 Probe Executor 队列到 sendDirectedPeerChallenge 返回的时间段（7547–7551、7555–7586 行）；不同消息对同一 peer 的排队任务因此会合并。
- sendDirectedPeerChallenge 另以 pendingPeerChallengeExpectedIds.containsValue(expectedPeerId) 检查仍在途 challenge（8317–8325 行）；该检查本身不是原子 check-and-insert，但常规消息重试入口已有前述 peerId token 去重。
- 另有 sendPeerHello 的直接调用路径（例如 8640 行附近），不一定经过 pendingPeerChallengeDispatches。故不能只凭 ConcurrentHashMap 的存在就断言所有来源都被原子去重；需分别测试“消息重试队列入口”和“入站 peer.hello 触发入口”在并发时是否对同一 peer 创建重复 challenge。
- pendingPeerChallengeDispatches.clear() 在 Service teardown 时执行（586 行）；nonce 的最终清理由 ACK/timeout/发送失败路径按 nonce 删除。测试必须断言旧 nonce 清理不会误删同 Peer 的新 nonce，也不能误清除另一 Path Generation 的 ingress context。

### 8.3 收敛后的 Characterization 范围

不再把已覆盖的逻辑列为缺口。实际缺口收敛为：
1. 消息发现：1.5s cooldown 与 2.5s nonce timeout 交错时，生产 Service 是否创建重叠 broadcast nonce；
2. 两个独立入口并发对同一 peer 触发定向 challenge 时，是否会重复创建 nonce；
3. Path A 重建/撤销期间，Path B 的 listener、nonce ingress context 和 route binding 是否保持可用；
4. teardown 中人为阻塞已接收任务时，Store closer 的等待状态和最终关闭行为。

现有 Path Lifecycle 与 Dispatch Context 单测已覆盖纯逻辑隔离，现有 Service 生命周期测试覆盖正常排空；下一步只针对以上四个集成/边界场景补测。仍不改变任何协议常量、重试策略或 WINDOW 语义。


## 9. 第三轮：生产入口原子性与测试注入点审查（2026-12-10）

本轮继续只读审查隔离分支的生产代码与 Robolectric 测试基础；未修改运行时代码。

### 9.1 Directed Challenge 两入口并发边界已进一步确认

- 消息重试入口先对 `pendingPeerChallengeDispatches[peerId]` 执行 `putIfAbsent`，令同一 Peer 的多个排队消息合并；该 token 在 Probe Executor 任务 finally 中移除。
- 入站普通 `peer.hello` 入口在完成认证、持久化和 `peer.ack` 回复后，直接调用 `sendDirectedPeerChallenge(replyContext, ...)`，不经过上述排队 token。
- `sendDirectedPeerChallenge` 只执行 `pendingPeerChallengeExpectedIds.containsValue(expectedPeerId)`，随后调用 `sendPeerHello`。containsValue 与后续 nonce 注册不是一个原子操作；两个不同线程可同时观察到“不存在”，再分别创建 nonce。
- `sendPeerHello` 在创建 nonce 后依次写入 latch、Path ingress context、expected peer / endpoint，然后发送 UDP；成功发送后才注册 2.5 秒 timeout。因而“同 Peer 去重”目前不是所有入口共享的原子准入协议。
- `clearPendingPeerChallenge(nonce)` 按 nonce 清理 latch、ingress、expected peer / endpoint；当前没有 nonce→Peer admission token 的反向索引，也没有跨路径的统一 Peer admission owner。
- 这构成一个可证明的并发窗口，但尚无动态测试或现场日志证明它已经造成重复挑战。不得把源码竞态直接表述为已发生的线上风暴。

### 9.2 最小测试 seam 评估

- `LanChatDispatchContext` 和 `LanChatListenerRuntime` 的 API 已足以构造、注册、撤销精确 Path/Lease/Owner，并验证旧 Context 失效；无需修改这两个类。
- `TrackingServiceLifecycleTest` 已可通过 Robolectric 启动 Service、反射取得内部对象、启动真实 Secondary Listener，并向 loopback UDP socket 注入认证数据包。因此 Path B listener 的存活/收包可沿用现有测试结构。
- 但 Service 级 Discovery 目前直接调用 `SystemClock.elapsedRealtime()`、真实 `ScheduledExecutorService`、Probe Executor 和 `sendLanUdpPacket`；没有可替换时钟、可控 scheduler 或数据报记录器。直接等待 1.5/2.5 秒会增加测试耗时与调度抖动；只测试 `LanChatRetryPolicy` 仍然无法证明 Service 级 nonce 生命周期。
- 若要对生产发现路径做确定性 Characterization，最小可行 seam 应限定为：注入 monotonic clock、timeout scheduler 和 UDP dispatch observer/adapter；默认构造仍使用现有系统实现。测试必须实际经过 Service 的发现准入与 nonce 注册/清理代码，不能只在测试中复制状态机。
- 该 seam 会触及运行时代码。应先单独提交、审查默认实现与调用顺序完全等价，再增加 Service 级测试；不得趁机调整冷却、超时、端口、重试或 R-08 WINDOW。

### 9.3 建议的测试落地顺序

1. **D-01 nonce 生命周期**：使用可控时钟推进 0、1,499、1,500、2,500ms，记录每个 nonce 的创建、发送、ACK/timeout 清理；明确验证当前设计允许的在途重叠数量及旧 nonce 清理不会误删新 nonce。
2. **D-02 directed admission race**：用 CountDownLatch 同时释放“消息重试入口”和“入站 peer.hello 入口”，断言同一 Peer / Path Generation 最多创建一个 directed nonce；不同 Peer 与不同 Path Generation 不互相阻塞。
3. **D-03 Path A/B integration**：启动两个真实 Secondary Listener；只撤销/重建 A，向 B 注入认证 peer.hello / peer.ack，验证 B 的 Listener、Lease、Path Version 与 route binding 保持有效，A 旧 Context 不得发送。
4. **R-01 teardown boundary**：复用已有 accepted-message drain 测试的 CountDownLatch 模式，单独记录一个被阻塞任务期间 Store closer 尚未关闭，以及释放任务后最终关闭；不再重复正常 drain 断言。
5. 完成后一次性运行 Android 单测和候选完整 CI；设备 CPU、线程、Wakeup、Socket 静置观测另列真机验收，不把 CI 结果当设备资源结果。

### 9.4 本轮结论与准入状态

- 已完成本计划要求的入口调用链、nonce 清理路径、Path/Lease API、Robolectric 注入能力审查。
- 确认 Directed Challenge 存在跨入口非原子去重窗口；优先级高于增加更多广播发现测试，因为它有明确的生产代码竞态位置。
- 当前没有可直接复用的可控时钟 / scheduler / UDP observer seam。继续写不经过真实 Service 入口的模拟测试会制造虚假覆盖，因此本轮不添加这类测试。
- **下一步运行时代码改动仅限隔离分支**：先增加可选依赖 seam 与 directed admission 原子准入，再落地 D-01/D-02；Path A/B 和 teardown 边界随后补齐。生产分支、生产常量与 R-08 WINDOW 均保持不变。


## 10. 第四轮：最小修复边界与可测性准入（2026-12-10）

本轮继续核对真实生产调用顺序，重点确认若修复 Directed Challenge 竞态，不能破坏 ACK/timeout 清理、Path Generation 隔离和消息重试入口已有的 per-target gate。

### 10.1 生产路径的 nonce 所有权

- `sendDirectedPeerChallenge(...)` 当前先调用 `pendingPeerChallengeExpectedIds.containsValue(expectedPeerId)`，随后才进入 `sendPeerHello(...)`。
- `sendPeerHello(...)` 创建 UUID nonce 后，依次注册 latch、`PendingPeerChallengeIngress`、expected peer / endpoint，再发送数据报；成功发送后才安排 timeout。
- Directed `peer.ack` 成功时走专门的单次清理分支，直接按 nonce 删除 latch、ingress、expected peer / endpoint 和 rejection marker；timeout、发送失败等路径则调用 `clearPendingPeerChallenge(nonce)`。
- 因此，若增加 Peer admission token，不能只在 `sendDirectedPeerChallenge` 方法退出时释放：挑战仍在途时必须保留准入，且 ACK、timeout、发送失败、Service teardown 都必须释放同一 token。释放必须使用 `remove(key, token)` 条件删除，避免旧 nonce 的迟到清理误删新 nonce 的准入。
- 目前 `pendingPeerChallengeDispatches` 仅代表 Probe Executor 排队阶段，不能直接改作 nonce 生命周期所有权；它在任务 finally 中释放，生命周期短于 challenge。

### 10.2 建议的最小原子准入模型

建议把“等待 Probe 队列的去重”与“在途 nonce 的去重”明确分成两层：

1. 排队层继续保留现有 `pendingPeerChallengeDispatches`，维持消息重试入口的现有队列合并与 per-target ACK gate。
2. 新增一个小型、纯 Java 的 directed admission registry。准入 key 至少包含 `peerId + pathFingerprint + listenerGeneration + resourceLeaseId`；不同 Path Generation 不互相阻塞。
3. 在真正创建 directed nonce 前以 `putIfAbsent(key, nonceToken)` 原子准入。失败则不创建 latch、不写 ingress、不发 UDP。
4. 将 key/token 与 nonce 一同绑定；ACK、timeout、发送失败和 teardown 统一按 key/token 条件释放。
5. Broadcast discovery 不进入 directed registry，继续沿用当前 broadcast nonce 的多 Peer 收集语义。
6. 不改变发现冷却、挑战超时、UDP 端口、消息目标快照、R-08 WINDOW 或重试退避。

需要注意：key 中必须包含 Path Generation/Lease，而不能只按 peerId 全局去重，否则同一 Peer 在 STA/AP 两条路径上的合法独立挑战会互相压制；也不能只按 pathFingerprint，因为同一路径上同一 Peer 的两个入口仍会竞态。

### 10.3 测试 seam 的最小范围

已确认 Path/Lease 本身可由现有 API 构造，不需要改造 `LanChatDispatchContext` 或 `LanChatListenerRuntime`。Service 级 discovery 的可控时钟、scheduler 和 UDP 发送记录器目前不存在。建议先只为 discovery 增加可选依赖接口，默认实现继续委托现有系统时钟、`lanChatScheduler` 和 `sendLanUdpPacket`，测试实现可手动推进时间并记录数据报。不得把测试专用状态机复制一份代替生产入口。

测试按风险分层：
- **D-01**：可控时钟推进 0/1499/1500/2500ms，断言 broadcast nonce 创建/清理与旧 nonce 条件删除；明确记录重叠 nonce 是否属于现有预期。
- **D-02**：两个独立入口用 CountDownLatch 同时进入 registry，断言同一 Peer + 同一 Path Generation 只有一个 nonce；不同 Peer、不同 Path Generation 各自可准入。
- **D-03**：复用当前 Robolectric 真实 Secondary Listener 和 loopback UDP 模式，启动 A/B 两个 Listener，只撤销并重建 A，验证 B 收包、ACK ingress context 和 route binding 不受影响；A 旧 context 不得发包。
- **R-01**：已有测试已证明 accepted task drain 后关闭 Store；新增边界只测阻塞任务仍在运行时 Store 不提前关闭，释放后最终关闭，不重复完整正常 drain 场景。

### 10.4 本轮准入结论

- 已从生产代码确认 Directed Challenge 的完整创建、ACK 清理、timeout 清理和发送失败清理路径。
- 已确定不能在队列任务 finally 释放在途 admission；必须把 token 绑定到 nonce 并条件释放。
- 已明确按 peerId 全局去重会损害多路径独立性，准入 key 必须带 Path Generation/Lease。
- 本轮仍未修改运行时代码，也未新增伪 Characterization 测试；原因是当前 GitHub 文件接口只能整文件替换，无法在不重新提交完整 11k 行 TrackingService 的情况下安全做窄补丁。继续运行时代码工作前，应通过可进行精确补丁的本地工作树/代码执行环境，或先取得完整文件并校验哈希后再提交；不得用不完整内容覆盖生产类。
- 隔离分支继续作为审计与测试设计分支；生产分支完全未改动。本轮没有声称 D-01/D-02/D-03 或 R-01 已通过。


## 11. 第五轮：Directed Challenge 原子准入首个隔离实现（2026-12-10）

隔离分支已新增 `DirectedChallengeAdmissionRegistry`，并接入 TrackingService 的 directed challenge 路径。

实现约束：
- Registry key 包含 Peer ID、Path Fingerprint、Listener Generation、PathVersion、具体 Listener Lease 和 Resource Owner 身份；PathVersion 使用值相等语义，Lease/Owner 使用对象身份语义。
- `tryAcquire` 使用 ConcurrentHashMap.putIfAbsent 原子准入。同 Peer、同 Path Generation/同 Lease 的第二入口不能创建第二个 directed nonce；不同 Peer、不同 Path Generation、不同 Path/Lease 可独立准入。
- Admission 在 `sendPeerHello` 创建 nonce 后绑定 nonce；创建失败、发送失败、timeout、ACK 成功通过 `clearPendingPeerChallenge` 或 ACK 单次消费路径释放。
- Path invalidation 和 Service teardown 会按 Admission token 条件释放并清空映射；旧 nonce 的迟到清理不会释放新 token。
- 原有 `pendingPeerChallengeDispatches` 仍只负责 Probe Executor 排队合并；未改发现冷却、challenge timeout、R-08 WINDOW 或重试退避。

新增测试 `DirectedChallengeAdmissionRegistryTest` 覆盖同 Lease 单一准入、Peer/Path Generation 隔离、并发双入口单赢家、旧 token 不误删 replacement。注意：这些是 Registry 层单元测试，不等同于真实 Service UDP 入口 D-02；D-01 时钟/nonce Characterization、D-03 双 Listener、R-01 teardown 阻塞测试仍未完成。

本实现尚待 Android 单测/完整候选 CI 验证；在 CI 结果出来前不创建生产 PR、不合并生产。

## 12. 第六轮：真实 Service 双入口并发测试与 CI 结果（2026-12-10）

- 新增 `DirectedChallengeAdmissionServiceTest`：通过 Robolectric 启动真实 `TrackingService`，构造 loopback Path/Listener Lease/DispatchContext，并用 CountDownLatch 并发进入无 context 与显式 context 两个 `sendDirectedPeerChallenge` 入口，针对同一 Peer 断言最终仅保留一个 pending challenge 和一个 admission token。
- GitHub Actions Run #3000（ID `48483474837`，验证提交 `d3ba52cbe6e2cc4ccf96e27095c68af0c117dc39`）8/8 Jobs success。Android `testDebugUnitTest`、Debug APK、Slim Release APK 均成功；Python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 模型均成功。
- APK Artifact ID `16371353514`，大小 830,714 bytes；Artifact SHA-256 `3b64611ee0d29a34465590841d3221fd64381aeea206a90596e083bac7beb69c`。
- 为触发隔离分支 CI 临时增加的 workflow branch filter 已恢复：移除 `test/r-discovery-resource-characterization-20261210`，恢复提交 `df921e5e25440b1263bc4534104090ed11e354cd`。此为 CI 配置恢复，不影响运行时代码。
- 本轮通过说明 Registry 与新增 Service 并发测试已通过当前 Android 单测/完整 CI；不代表 D-01 可控时钟/nonce 生命周期、D-03 Path A/B、R-01 teardown 阻塞边界完成，也不代表真机静置资源验收完成。继续保持隔离分支，不合并生产。


## 13. R-01 teardown 阻塞边界复核：已有测试覆盖（2026-12-10）

复核 `TrackingServiceLifecycleTest.destroyDrainsAcceptedAuthenticatedMessageBeforeClosingStoreAndSuppressesAck` 后，确认此前将 R-01 标记为待新增测试并不准确。该测试已完整执行所需边界：

- 使用 CountDownLatch 将真实 Secondary Listener 接收的认证消息阻塞在生产 IO Executor、SQLite Inbox commit 之前。
- 调用 Service Destroy 后，断言 Service epoch 已关闭，但 Store 引用仍保持、IO Executor 尚未终止。
- 释放阻塞后，断言消息成功持久化；随后等待并断言 Store 引用清空且 IO Executor 已终止。
- 同时断言 Destroy 后不会再发送 ACK。

因此 R-01 的“已接收任务阻塞期间 Store 不提前关闭，释放后最终关闭”已有真实 Service/Robolectric 测试覆盖，不再新增同义测试。该测试已包含在 Run #3000 的 Android `testDebugUnitTest` 成功范围内。R-01 可从待办移除；不代表所有 teardown 阻塞/永久卡死边界均已穷尽。


## 14. 第七轮：D-01 策略边界与旧 nonce 清理测试通过（2026-12-10）

- `LanChatRetryPolicyTest.discoveryCooldownMayExpireBeforeChallengeNonceTimeout` 明确固定 1,500ms discovery cooldown 小于 2,500ms challenge timeout，并验证冷却到期时策略允许再次发现；该测试是策略层 Characterization，不宣称它已模拟 Service scheduler 的真实时间推进。
- `DirectedChallengeAdmissionServiceTest.clearingOlderNonceDoesNotRemoveNewerPendingChallenge` 通过真实 Robolectric TrackingService 调用生产 `clearPendingPeerChallenge(oldNonce)`，断言旧 nonce 只清理自身 key，新 nonce 的 pending latch 和 Peer expectation 保持。
- Run #3003（ID `48484570589`，提交 `f15dbf19e0a0ac1f25990b2ba61adbb06caa21fa`）8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、Slim Release APK 及所有 Python/模拟器/Windows 校验通过。
- Artifact ID `16372905353`，830,723 bytes；SHA-256 `f339275baeac1f83b463e072d61db67f8dd39d7d01baa55827f54366a23e6273`。
- 临时 workflow branch filter 已恢复，不再包含隔离分支。
- D-01 仍未完全关闭：缺少 Service 级可控时钟/timeout scheduler/UDP observer，尚未在不使用真实 sleep 的条件下验证 0/1499/1500/2500ms 全部 nonce 创建、超时和异步广播完成顺序。不得将策略层测试夸大为完整 Service Characterization。生产分支未改运行时代码。


## 15. 第八轮：Path A/B Context/Lease 隔离测试通过（2026-12-10）

- 新增 `LanChatDispatchContextTest.retiringAndRebuildingPathADoesNotInvalidatePathBContext`：在同一 Service Epoch 内创建 A/B 两个 Path Generation 与独立 Listener Lease；撤销并移除 A 后，断言 A 旧 Context 失效、B Context/Lease 仍有效且可 dispatch；重新加入 A 后，断言 A Generation 递增、旧 A Context 不复活、B Generation 与 Context 保持。
- 现有 `LanPathLifecycleTest.independentPathsRetainIndependentGenerations` 已覆盖 Generation 独立；现有 `LanChatPathRegistryTest.advancingStaGenerationPreservesIndependentApRoute`、`removingApPathPreservesStaRoute` 已覆盖另一条路径更新/移除时路由保留，因此本轮不重复构造路由测试。
- Run #3004（ID `48485080487`，提交 `fef98d94526fad9a21820a96b51b34f85c15e3d4`）8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、Slim Release APK 以及 Python、Windows Socket Binding、Linux/Windows 模拟器和 Rescue2 模型均通过。
- Artifact ID `16372901331`，830,504 bytes；SHA-256 `9d30c6bf6a63c7ef139bda5d286e1701417f31af4c759fa7c7f396b3617b5ccb`。
- 临时 workflow branch filter 已恢复，不再包含隔离分支。
- D-03 仍部分 OPEN：新增测试覆盖 Path Lifecycle/Lease/DispatchContext 的 A/B 隔离，不等同于两个真实 Service Secondary Listener 同时运行时的 UDP receive、nonce ingress context 和 route binding 全链路 Characterization。下一步只补真实 Listener 集成缺口，不重复已有 Path/Registry 测试。

## 16. 三机热点/路由器切换现场日志复核（2026-12-10）

### 日志与构建基线

- 新日志目录：https://github.com/shua00/tempfs/tree/main/rz/c1
- 设备日志：Redmi 4X Redmi_4X_17cc_20261210_132907_350975.log；Note8 Redmi_Note_8_e1ee_20261210_132907_585369.log；ZTE ZTE_A2023BH_afba_20261210_132907_397995.log。
- 三台设备实际安装版本均为 20261209-2343-V2520。目录 base.txt 指向生产 Run #48339240670，其 head SHA 为 0bc9c7fc5ecb0a5bd6c522799a80896f882670f8。该 SHA 相对 PR #7 生产合并 SHA 8cfccd7c8afe91426888f027b60c6727ca1fe6c9 落后 7 个提交。因此这组现场日志是 R-ACK/R-RETRY 合并前的历史基线，不能用于证明 PR #7 运行时代码已在手机上验证；它可用于比较修复前后的热点切换和旧地址残留。

### 网络变化（从设备日志可直接观察）

- Redmi 4X：先在 ZTE 热点 SSID“中兴天机A41 5G”、地址 192.168.9.246；13:25:15 Wi-Fi lost，13:25:16 转到“JRDPTSYXM”，地址 192.168.1.230。
- Note8：先在“JRDPTSYXM-5G”、地址 192.168.1.159；13:27:39 报告离线，13:27:52 恢复 Wi-Fi，地址变为 192.168.1.32。
- ZTE：主 Wi-Fi 地址 192.168.1.133，同时日志枚举热点接口 wlan2 192.168.9.213/24；13:27:36 收到 WIFI_AP_STATE_CHANGED / TETHER_STATE_CHANGED，随后候选列表移除 wlan2。
- 4X 在地址 192.168.9.246 时，REPORT 的网络状态有“离线”，但 LAN_TRANSFER 仍记录 wlan0 地址和广播地址候选。这说明“无 Internet/REPORT 标记离线”不能直接等同于 LAN 不可用；LAN P2P 判定必须继续以本地链路和路由为准。

### 消息闭环证据

- ZTE -> 4X/Note8：消息 6d6fc2ee-2d5c-4b6f-953a-66090c3c4614，两接收端均有 P2P RX durable persisted=true，ZTE 记录固定目标 2/2 持久化 ACK。
- 4X -> Note8/ZTE：消息 02b269f5-3e21-4412-9308-72b824600c4b，ZTE 与 Note8 均有持久化接收证据；4X 记录 Note8 的最终 ACK。
- Note8 -> ZTE/4X：消息 531c8225-59a0-43b1-80be-9f15e8e5f0fc 与 9ae401b2-ad8f-48e4-9db4-4846c34df503，ZTE、4X 均有持久化接收记录，Note8 最终记录两个消息均 2/2 ACK。
- 这证明该历史构建在这些切换场景下最终能完成多设备持久化送达；不能据此推断切换期间无丢包/无延迟，也不能验证后续 PR #7 的修复。

### 新缺陷证据：旧热点 Endpoint 持续挑战

- 4X 已迁至 192.168.1.230 后，仍有对 Note8 旧地址 192.168.9.160:8888 的 Directed Challenge timeout。
- Note8 已从原热点地址 192.168.9.160 转至主网地址后，仍有对 4X 旧地址 192.168.9.246:8888 的 Directed Challenge timeout。
- 三份日志在全日志范围分别命中旧热点地址挑战超时：4X 22 条、Note8 50 条、ZTE 71 条（按 expectedEndpoint=192.168.9.* 匹配；属于日志行计数，不等于独立故障数）。13:25-13:28 的短窗口内，4X/Note8/ZTE 分别出现约 33/128/38 条 challenge timeout；同时有大量 Outbox batch 与 UDP send 记录。
- 结论限定为“旧 Endpoint 仍被用于定向挑战并超时”；当前证据尚不能定位具体哪个 Peer endpoint cache/route candidate 未按地址变化失效。后续需要对 Peer 的 endpoint 来源、最后观察 Path Generation、更新时间和 challenge 目标地址做关联审计。

### 后续 Characterization 需求

1. Peer endpoint 地址从热点网段迁移到 STA 网段后，旧 endpoint 是否被清理或降权；同一 Peer 新旧地址并存时如何选择。
2. NetworkCallback lost/available/capabilities changed 与热点 AP/TETHER 状态事件交错时，是否重复触发 discovery、Outbox resume 和 directed challenge。
3. 单设备无 Internet 但仍有可用 Wi-Fi LAN 时，验证发现/消息/ACK 仍正常，且 UI/内部状态不把“Internet 离线”当作“LAN 不可用”。
4. ZTE 同时存在 wlan0 STA、wlan2 AP、tun0 VPN 时，验证 LAN path candidate 不把 tunnel 当作普通 LAN 广播路径，STA/AP 两条 Path Generation 与 Listener 独立。
5. 使用本次 c1 历史日志作为 before 样本；后续必须用包含 PR #7 的新构建重复同一网络切换矩阵，才可作 before/after 结论。

本节只记录现场证据和后续测试需求；没有修改生产运行时代码，也没有改变发现冷却、challenge timeout、重试策略或 R-08 WINDOW。


## 17. ZTE 多接口网络适应与旧 Endpoint 来源审计（2026-12-10）

### P0 验收目标

ZTE 的网络适应性作为独立 P0，不以“消息最终可能送达”代替验收。网络变化期间允许 Outbox 暂时等待；一旦恢复到可用 LAN，设备必须及时识别当前有效路径、撤销失效资源和 Endpoint、在当前路径重新发现 Peer，并恢复原消息的投递。收件人快照、R-08 WINDOW、ACK 和目标级重试语义保持不变。

覆盖 STA、AP、STA+AP、VPN 叠加、Wi-Fi 地址/前缀变化、默认网络变化、热点启停，以及无 Internet 但 LAN 可用。LAN 可用性不得依赖 Internet capability。

### 本轮源码证据

1. **路径身份与动态地址分离已具备基础。** `LanNetworkPath.identity()` 以路径类型、Android Network/接口名标识逻辑路径；动态 IP、Prefix、Broadcast 属于 Snapshot。地址变化不应无故推进 Path Generation。
2. **路径快照枚举存在明确边界。** `currentLanTransferPathSet()` 收集全部 ConnectivityManager Wi-Fi Network 路径，再加入未被 Network 表示的本地接口候选；VPN/蜂窝 Network 对应接口会被排除。多个未表示候选会 fail closed，不能任意选一个。需以 ZTE 的 wlan0、wlan2、tun0 实际枚举矩阵验证候选筛选是否符合 OEM 行为。
3. **事件入口分成三类。**
   - `WifiLanNetworkCallback` 的 available/lost/capabilities/link-properties 事件触发 `refreshWifiLanTransport()`。
   - 默认网络回调主要刷新默认网络快照；API 23+ 不直接把默认 Internet 网络变化等同于 LAN 路径变化。
   - `WIFI_AP_STATE_CHANGED` / `TETHER_STATE_CHANGED` 接收器触发 `refreshLanChatListenerPathPlan()` 和 Transfer Listener 刷新。
4. **常规网络回调有合并重跑保护。** `peer-route-refresh`、`wifi-lan-refresh`、`network-refresh` 使用 `executeCoalescedMaintenance()`；执行中再有事件会安排一次最新快照重跑。热点事件当前使用普通 `executeMaintenance("hotspot-path-refresh", ...)`，事件突发可能排入多次完整路径枚举/协调；需测量是否引起重复资源替换或发现。
5. **STA 与 AP 的资源协调路径不同。** 完整 Path Plan 发布后，次级 Listener 按动态 Snapshot Fingerprint 对账；地址变化会使旧 Listener 退出并重新绑定。Path Identity 未消失时，Path Generation 保持不变。AP-only 主 Listener 另有地址变化重绑判定。
6. **Peer 路由的全局兼容缓存与路径级 Registry 并存。** `refreshWifiLanTransport()` 仅在选定 Wi-Fi LAN Fingerprint 确认变化时调用 `invalidateVerifiedChatPeers()`；热点广播入口本身只刷新 Path Plan。路径级 Registry 可随 Listener/Owner 撤销对应路径路由，但必须验证全局兼容缓存和 Outbox 目标地址不会绕过路径级准入。
7. **旧 Endpoint 探测缺少来源代际约束（重点缺口）。**
   - `LanChatStore.Target` 只暴露 Peer ID、状态、尝试次数、Endpoint IP/Port。
   - `lan_peers` 表虽保存 `verified_path_fingerprint`、`verified_listener_generation`，读取目标快照时没有把这些来源字段带入 `Target`。
   - 发送恢复逻辑对未 ACK 目标读取持久化的 `target.endpointIp/endpointPort`；只要当前没有新鲜路径级 Peer Route，就可能对这个旧 Endpoint 发 Directed Challenge。
   - 因此旧 Outbox Endpoint 可能跨 Path Snapshot/Listener Generation 继续获得挑战资格。此处不改变固定收件人集合；需要把“Peer 身份准入”与“Endpoint 当前路径有效性”分离，不能把 Outbox 保存的历史 IP 当成当前可达证明。
8. **当前证据边界。** 上述代码说明旧 Endpoint 能进入挑战路径，并解释了 c1 现场现象的可能因果链；尚未通过可控测试证明所有旧地址超时均由该缺口导致。不得先修改重试常量或用缩短退避掩盖问题。

### 下一轮确定性 Characterization

- **ZTE-STA-01：** STA DHCP 地址/前缀变化，验证旧 Path Snapshot、Listener、RouteBinding 和 Outbox Endpoint 的处置；新地址恢复发现后旧地址不再被探测。
- **ZTE-AP-02：** STA 保持不变，AP 启停与 wlan2 地址变化；验证热点事件能及时发布最新 Path Plan、旧 AP Listener/Route 退出、STA Listener/Route 不受影响。
- **ZTE-DUAL-03：** STA+AP 同时存在，分别在两条路径发现 Peer；仅变更/撤销其中一条路径时，另一条路径持续可用。
- **ZTE-VPN-04：** tun0 出现/消失、VPN 与 STA/AP 事件交错；VPN 不得被当成普通 LAN 候选，不能因默认路由切换误清空仍可用的 Wi-Fi LAN Route。
- **ZTE-OFFLINE-05：** 无 Internet capability 但本地 LAN 可用；发现、Chat、ACK 必须继续工作。
- **ZTE-RECOVERY-06：** 对端从热点网段迁移到路由器网段；固定 Peer ID 不变，旧 Endpoint 只允许作为历史诊断，不得持续占用 Probe；当前路径重新发现后恢复 Outbox。
- **ZTE-EVENT-07：** NetworkCallback 与 AP/Tether 广播按不同顺序交错、突发重复；记录路径快照次数、Listener 创建/撤销次数、Discovery nonce、Directed Challenge、Outbox resume 次数和恢复时延。

每个场景至少断言：当前路径集正确、失效 Endpoint 不再被发送、有效 Path B 不受 Path A 变化影响、无 Internet 不阻断 LAN、消息收件人集合不变、恢复后 ACK 闭环、空闲时无持续轮询。

### 当前决定

本轮只完成源码审计与验收定义；未修改运行时代码、测试、重试参数、R-08 WINDOW 或生产分支。下一步先给 `LanChatStore.Target` / Outbox endpoint 加上可验证的路径来源 Characterization（优先通过测试 seam，不先做数据库迁移），再决定最小运行时修复。

## 18. 全设备网络快速适应性：统一 P0 验收原则（2026-12-10）

### 适用范围与核心原则

本目标适用于所有 Android LAN P2P 节点，不限于 ZTE。ZTE 是多接口/热点/VPN 组合的高复杂度压力测试设备；Note8、Redmi 4X 及未来设备同样必须满足网络变化后的快速适应要求。

网络变化期间允许消息暂时等待；当设备重新处于可通信 LAN 时，必须主动识别当前有效路径、停止使用失效路径/Endpoint、重新发现 Peer，并恢复原固定收件人的消息投递。不得依赖用户再次发送、手动切换网络或等待旧地址挑战超时。

“恢复到可通信 LAN”不要求 Internet 可用。Internet capability 与本地链路可达性是不同维度。

### 所有设备必须覆盖的变化类别

1. Wi-Fi 断开/重连、SSID/BSSID 改变、DHCP 地址/前缀/广播地址变化。
2. 默认 Network 改变、NetworkCallback available/lost/capabilities/link-properties 事件乱序或重复。
3. 热点/AP 启停、STA+AP 并存、AP 地址变化（设备支持时）。
4. VPN/TUN 出现、消失、改变默认路由或底层 Network；不得把 VPN tunnel 误当普通 LAN 广播路径。
5. 无 Internet 但本地 Wi-Fi/LAN 可用；LAN 聊天不得因 Internet 不可用被判 offline。
6. 对端从一个子网迁移到另一个子网；Peer ID 与消息固定收件人不变，Endpoint 必须重新验证。
7. 一条 Path 变化/撤销时，其他仍可用 Path 的 Listener、Lease、Route 与收发能力保持。

### 架构审查结论（当前隔离分支源码）

- LanNetworkPath.identity() 将逻辑路径身份与动态地址快照分离；IP、Prefix、Broadcast 变化体现在 Snapshot Fingerprint。
- LanNetworkPath.isWifiLanNetwork() 明确排除 VPN transport；接口枚举结果是 candidate，不等于可绑定或可达证明。
- LanChatPathRegistry 按 Path Fingerprint 保存 PeerRoute，并把 Route 与精确 Listener/PathVersion 绑定；路径级撤销具备隔离基础。
- LanChatStore.Target 当前只提供 Peer ID、状态、尝试次数和历史 Endpoint IP/Port；没有把 Endpoint 的 Path Fingerprint、Listener Generation/Instance、验证时间/租约一起暴露给恢复调用方。该模型是所有设备共同的 Endpoint provenance 风险，不是 ZTE 专属问题。
- 必须把 Peer 身份/固定收件人资格与 Endpoint 当前可达资格分开：Outbox 的历史 endpoint 不能单独作为当前 Directed Challenge 的可用路由证明。
- NetworkCallback、AP/Tether 广播、默认网络事件最终需要汇入统一的路径快照协调；事件去重/合并必须保留“最新快照再跑一次”的语义。
- 当前确认的是架构能力和缺口，不等于已经证明每一种设备/OEM 都存在相同故障。旧 Endpoint 跨路径挑战在 c1 现场日志有证据；其余类别须通过确定性测试建立证据。

### 验收指标

对每次网络变化记录 monotonic timestamp 与关联 ID，至少测量：
- T_detect：观察到网络/接口变化。
- T_path：当前有效 Path Snapshot/Generation 发布完成。
- T_invalidate：旧 Listener/Route/Endpoint 失去发送/探测资格。
- T_discover：新有效路径首次发起有效 Peer Discovery。
- T_route：新 Endpoint 通过认证并写入对应 Path Route。
- T_recover：恢复首个成功 LAN 消息/ACK。

报告各阶段耗时。自动化测试使用 fake clock/observer，不用 sleep 作为竞态同步。阈值须按链路类别实测确定，不凭空设定统一毫秒门槛。

### 通用准入矩阵

- N-01 Wi-Fi roam/reconnect：断开、重连、SSID 改变和 DHCP 地址变化后，旧 Endpoint 不再被探测，新地址自动恢复。
- N-02 Path snapshot change：同一逻辑接口地址/Prefix/Broadcast 改变；验证 Snapshot 更新、Generation/Listener 协调，旧 Route 不跨代复用。
- N-03 AP lifecycle：具备热点能力的设备执行 AP 开/关/地址变化；不具备者标记 N/A。
- N-04 Dual path isolation：STA+AP 同时存在时撤销/重建 A，B 的 Listener、Lease、Route、UDP receive 和 ACK 持续有效。
- N-05 VPN overlay：VPN 启停与默认路由切换；TUN 不作为普通 LAN Path，仍有效的 Wi-Fi LAN Path 不被误清理。
- N-06 LAN without Internet：移除 Internet capability 但保持本地链路；发现、消息和 ACK 正常。
- N-07 Peer subnet migration：Peer ID 不变、地址从热点子网迁移到路由器子网；历史 Endpoint 不触发重复挑战，新 Route 认证后恢复 Outbox。
- N-08 Event permutation/burst：NetworkCallback 与 AP/Tether 事件乱序、重复、合并；最终状态收敛到真实 Path Snapshot。
- N-09 Idle stability：无消息、无网络变化时测量 UDP、Challenge、Outbox wake、线程/Executor 活动，不允许持续空转。
- N-10 Delivery continuity：网络变化期间不扩张/重算已冻结收件人集合；恢复后原消息到所有原目标持久化并 ACK。

所有 N-01 至 N-10 均应进入通用模拟器；物理设备按能力执行适用子集，至少覆盖 ZTE、Note8、Redmi 4X 的不同 OEM/API 行为。最终验收同时满足恢复时延、旧 Endpoint 停止使用、路径隔离、消息闭环和静置资源五类指标。

### 当前决定

本节把网络快速适应提升为全设备共同 P0，不再标注为 ZTE 专项。当前仍为架构审查与准入测试设计；未修改运行时代码、数据库 Schema、重试常量、R-08 WINDOW 或生产分支。下一步先实现 Endpoint provenance 的确定性测试 seam，再以 N-01/N-02/N-07 为首批准入测试，随后扩展事件交错与多路径 Listener 组合测试。

### TrackingService 调用链复核补充（2026-12-10）

- WifiLanNetworkCallback 的 available/lost/capabilities/link-properties 均进入 wifi-lan-refresh；executeMaintenance 对该类别使用 executeCoalescedMaintenance，执行中新增事件最多安排一次最新快照重跑。
- AP/Tether receiver 使用 hotspot-path-refresh；该类别不在 executeMaintenance 的合并白名单内，事件突发会逐项排队。refreshLanChatListenerPathPlan 有 lanPathReconcileLock 和完整快照发布保护，但仍应 Characterize 队列积压、重复快照枚举与 Listener reconcile 次数。不能直接推断每个广播都会创建新 Listener。
- API 23+ 默认 Network generation 变化不会直接清空 LAN Peer；代码明确等待 Wi-Fi LAN fingerprint 判定。这避免 cellular/Internet 默认路由切换误伤仍可用的 Wi-Fi LAN，但必须由 N-05/N-06 验证。
- Outbox 恢复循环对每个未 ACK Target，在当前没有 fresh route 时读取 target.endpointIp/endpointPort 并排入 Directed Challenge。异步执行前重新检查 socket、fresh route 和 durable ACK，并使用 LanChatTargetDatagramDispatcher 对 ACK/Challenge 做 Peer 级排序；但这不等于验证历史 endpoint 的 Path provenance。当前 Target 未携带 path fingerprint/listener epoch，故 ACK 门禁解决不了“地址已过期但 Peer 未 ACK”的问题。
- 发送聊天正文的兼容 fallback 比 Directed Challenge 更严格：要求单 Listener、当前 Path/Generation、当前 service instance 的 durable route 和同子网约束；多 Listener 仍要求 Path-scoped RouteBinding。因此本轮根因候选准确限定为“旧 Outbox endpoint 可继续进入定向探测”，不能扩大成“旧地址可直接发送正文”。
- 以上是 TrackingService.java 当前隔离分支静态调用链核对；未修改代码。优先测试 N-07：先创建 Outbox target endpoint，改变 Path Snapshot/Generation，保持目标 pending，执行延迟 Probe，断言旧地址没有任何 UDP challenge；随后在新路径认证同一 Peer，断言 Probe/Chat/ACK 恢复。


## 19. 修正：网络恢复不能简单禁用历史 Endpoint 探测

2026-12-10 的第一版止血候选曾尝试完全移除基于 Outbox `last_endpoint` 的 Directed Challenge。随后现有回归测试 `test_android_known_offline_targets_are_rechallenged_at_saved_endpoint` 明确失败：同一网络路径内，已知离线 Peer 仍需要定向唤醒/挑战能力。因此，“历史地址一律禁止探测”过于粗糙，会损害同路径离线恢复，已在隔离分支回退，不进入生产。

正确修复方向不是简单删除 Endpoint，而是让 Endpoint 具备路径归属和有效性语义：
- Endpoint 必须绑定产生它的 Path Identity/Fingerprint、Path Snapshot/Generation、Listener Generation/Instance、验证时间/租约与来源（认证发现、成功投递或旧数据）。
- 同一路径、同一代际且租约有效时，允许按现有受控策略定向挑战离线 Peer。
- 路径 Snapshot/Generation 变化、Listener 撤销、地址/子网变化或租约过期时，旧 Endpoint 立即降级为历史提示，不可直接用于当前 Path 的挑战或正文发送；必须先在当前路径重新发现/认证。
- 多路径设备必须按 Path 分别保存与撤销 RouteBinding；Path A 失效不得清除或污染 Path B 的有效路由。
- 不可把设备数（双机/三机）当成网络模型。测试模型应覆盖节点、接口、路径、拓扑、网络事件序列、地址变化、Listener/Lease 生命周期和 Outbox 状态；三节点只是其中一个场景。

本次回退提交：`4a9260a`，恢复审计基线中同路径离线 Peer 的既有挑战逻辑。此处“先完成 Endpoint provenance 数据模型”的早期建议已由第 20 节更新：复核后确认现有 `lan_peers` 字段足够，本批已在隔离分支落地运行时资格门禁且无需 Schema 迁移；后续工作转为验证异步 Snapshot 更新竞态与完整 N-07 动态矩阵。



## 20. N-07 Endpoint provenance 门禁：隔离实现与证据边界（2026-12-10）

### 20.1 现有持久化字段已足够，不需要新增 Schema

复核隔离分支当前 `LanChatStore`：

- `lan_peers` 已有 `endpoint_ip/endpoint_port`、`last_verified_at`、`lease_expires_at`、`verified_path_fingerprint`、`verified_listener_generation`、`verified_listener_instance_id`、`verified_route_admitted`。
- `hasFreshVerifiedPeerRoute(peerId, ip, port, now, pathFingerprint, listenerGeneration, listenerInstanceId)` 同时检查 endpoint 精确匹配、active 状态、验证时间、租约未过期、Path Fingerprint、Listener Generation、Service Instance 和 Registry Admission。
- 因此本批没有增加数据库列或迁移。Outbox Target 的 `last_endpoint` 仍只是消息投递候选；资格证明来自对应 Peer 的认证路由记录，而不是 Outbox 字段本身。

### 20.2 Path Fingerprint 的准确语义

- `LanNetworkPath.identity()` 是当前 Service 生命周期内的逻辑 Path Identity，包含 Path kind、Android Network（如有）和 interface name；刻意排除动态地址、Prefix、Broadcast。
- `LanNetworkPath.snapshotFingerprint()` 包含 kind、Network、interface name、local IPv4、Prefix 和 Broadcast。
- `diagnosticFingerprint()` 是 `snapshotFingerprint()` 的兼容别名。
- Chat Listener 创建时以 `path.diagnosticFingerprint()` 作为 Listener `pathFingerprint`；`LanChatDispatchContext.pathFingerprint` 取自对应 Listener Lease。因此当前 `verified_path_fingerprint` 实际绑定的是动态 Path Snapshot Fingerprint，而不是稳定逻辑 Identity。PathVersion/Path Generation 则关联逻辑 Path Identity。两种标识不可混称。
- Endpoint 资格目前由 Snapshot Fingerprint + Listener Generation + Service Instance + Lease + Registry Admission 联合限定。

### 20.3 已实施的最小运行时门禁

隔离提交 `687507f3ee9e73e52bb57b4a765da8649faf2775` 在 `TrackingService.transmitLocalUdpMessageInternal()` 的 Outbox saved-target Directed Challenge 准入处调用上述 helper，并且门禁位于 `pendingPeerChallengeDispatches.putIfAbsent()` 与 Probe Executor 入队之前。

结果语义：
- 同一 Snapshot、同一 Listener Generation/Instance、认证租约有效且 Registry 已 Admission：仍允许现有受控定向挑战，保留同路径离线 Peer 恢复。
- Endpoint IP/Port 不匹配、租约过期、Path Snapshot 不同、Listener Generation 不同、Service Instance 不同或 Registry 未 Admission：不能仅凭 Outbox `last_endpoint` 发起挑战。
- 不改变 Outbox 固定收件人、R-08 WINDOW、重试/退避常量、线程池配置或数据库 Schema。

配套测试：
- `f62a502bd0287280514cd0fe9e6058059af91236` 增加跨 Path 缓存路由不能授权当前 Path 的 Store 测试。
- `35108464b2f9651bcc0cf5c4e0235e20217d0c77` 新增 Python 源码契约测试，检查资格门禁先于排队，并核对 Path/Listener/Service/Lease/Admission 条件。该测试是源码契约，不是 Android 运行时竞态测试。

### 20.4 当前 CI 与清理状态

- 候选代码/测试/临时 workflow HEAD：`5ad06dd2f0e47e8634a051847447df915b5521a1`。
- Actions Run #3008 / ID `48502710320`：8/8 Jobs success；Android Build APK、Python、Windows Socket Binding、Rescue2 模型 Linux/Windows、三节点模拟器 Linux/Windows 均通过。
- Artifact：`app-diagnostic-and-slim-apks`，ID `16381496438`，830,820 bytes，SHA-256 `5559287b4511d7da3c7864baea93c160bd693100f10961ef5d33b105b9e48021`。
- 临时 workflow branch filter 已恢复为生产分支当时的原始内容，Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`；恢复提交 `3149abf1999f55c5f5065d2076d73d7354d47267`。恢复提交发生在 Run #3008 完成之后，因此该 Run 验证的是候选代码及临时触发配置，不是恢复提交后的最终 HEAD。
- 生产分支未修改；候选未合并、未获生产同步授权。

### 20.5 Snapshot-only 更新竞态：隔离候选已增加发送边界失效保护

上一版审计确认：Snapshot-only 更新保留逻辑 Path Generation；Listener Context 原先只检查 PathVersion/Lease/Owner/Generation/Service Epoch，未比较动态 Snapshot Fingerprint。因此在 Path Plan 发布后、旧 Listener 物理撤销前，旧 Context 存在短暂仍有效的可能。

本轮采用的不是重复查询旧 Lease 数据库记录，而是把动态 Snapshot 纳入现有发送权限模型：

- `LanPathLifecycle.Snapshot` 新增按 `LanPathIdentity` 索引的 `pathSnapshotFingerprints`，由完整路径计划一次性生成并随 Snapshot 原子发布；查单一路径 fingerprint 是 Map 查询，不做接口枚举或周期扫描。
- `LanPathLifecycle.isCurrentSnapshot(version, fingerprint)` 同时要求 PathVersion 仍 current，且该逻辑 Path 当前发布的动态 Snapshot Fingerprint 与 Listener 捕获值完全相等。
- `LanPathResourceOwner.matchesCurrentSnapshot()` 提供轻量资格检查。
- `LanChatDispatchContext.isCurrent()` 对 versioned lease 要求存在 ResourceOwner 且 Snapshot 匹配；没有 owner 的 versioned lease fail closed。legacy unversioned ingress 保持原兼容行为。
- `LanChatDispatchContext.dispatch()` 在进入 Gate 前和 Gate 内实际执行 action 前均重新核验 Context。生产 UDP 由 `LanChatPathDatagramSender.send()` 通过同一个 `LanDispatchGate` 执行；完整 Path Plan 发布也在该 Gate 对受影响 Path 的 write locks 内完成。因此 Snapshot 发布与真正 UDP send 按同一 Path Gate 排序：旧 Snapshot 先失效，或者已在 Gate 内完成的发送先于新 Snapshot 发布，不再存在“新 Snapshot 已发布但旧 Context 仍可越过 Gate 发包”的窗口。
- Path A Snapshot 更新不会修改 Path B 的 fingerprint、PathVersion 或 Listener Owner；B 仍可 dispatch。

### 20.6 测试、CI 与当前边界（2026-12-10）

新增/调整：
- `1f34ca427e8c39f553f7ec15ccb446ab7a5653ca`：Snapshot fingerprint 纳入 Lifecycle Snapshot。
- `f7ab14c5f2f20958b25f4c3309773a731589caa5`：ResourceOwner Snapshot qualification。
- `302fa405d5dfe32ace7fbcaaed1a16e10dd0ee27`：Context current/dispatch 两阶段 Snapshot 校验。
- `d522e89a4d4fd8bcbf062d93892c4f30f1111be1`：新增 Snapshot-only 更新后旧 Context 立即失效、Path B 仍能 dispatch 的回归。
- `90bddb7f7e073f9143c016c442c13ea88a24d6ec`：versioned lease 缺少 ResourceOwner 时 fail closed。
- ACK Receipt 与 Datagram Dispatcher 测试夹具修正为真实 `snapshotFingerprint()`：`80ec2fa88903ea1969a8e467c4287043fd2465ea`、`7c37471ba03f3ca224c0871b3cbba375c67806eb`。此前夹具使用稳定 Identity 或任意字符串作为动态 Path Fingerprint，导致新门禁按预期拒绝；没有放宽生产校验。

最终候选 CI：
- Run #3012 / ID `48505070831`，HEAD `7c37471ba03f3ca224c0871b3cbba375c67806eb`，**8/8 Jobs success**。
- Android `testDebugUnitTest`、Debug APK、Slim Release APK 成功；Python、Windows Socket Binding、Rescue2 模型 Linux/Windows、三节点模拟器 Linux/Windows 成功。
- Artifact `app-diagnostic-and-slim-apks`，ID `16382377377`，831,346 bytes，SHA-256 `40e941d91f575634f7ac4b5075ad3b66253e5bc86e071b5729938d7b9d2a20c1`。
- 临时 workflow branch filter 已再次恢复为生产分支原始内容，workflow Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`；恢复提交 `765dcf3fbed5b202142dc68286bf99dfb4c808f9`。恢复后已复核隔离分支与生产分支 workflow 内容完全一致。
- 生产分支未修改；候选未合并、未获生产同步授权。

仍未完成：
- 当前新增的是 Lifecycle/Context/真实 UDP sender 边界的运行时单元覆盖，不是完整 TrackingService Probe Executor 队列屏障测试；仍需分别对 Primary Wi-Fi 与 Secondary/AP 做“Probe 已入队、Snapshot 更新、任务释放”的集成级竞态验证。
- 尚未完成 N-07 全部动态场景、N-01～N-10 全矩阵、真实 ZTE/Note8/Redmi 4X 网络迁移恢复时延及 N-09 idle resource 计数。
- 该修复不改变扫描频率、重试/退避、Outbox 收件人集合、R-08 WINDOW、数据库 Schema、线程池配置；它只使已发布的新 Snapshot 立即撤销旧 Snapshot 的发送资格。

本批已关闭“Outbox 历史 Endpoint 未绑定 Path/Listener/Service provenance 即可进入 Directed Challenge”与“Snapshot-only 更新后旧 Context 在发送边界仍有效”这两个代码级入口问题；仍不能据此宣称全设备网络快速适应或近零资源验收完成。


#### 20.6.1 STA/AP 真实 UDP 队列屏障测试（CI Run #3013 pending）

- 新增 `LanChatTargetDatagramDispatcherTest.queuedUdpProbeIsRejectedAfterSnapshotPublishWithoutAffectingOtherPath`，提交 `f73234a3eacc2c89abb435f708758130dc7cc5f2`。
- 使用真实 loopback UDP socket 与受控 Executor 队列屏障：STA（`wlan0`）Probe 入队后暂停，发布新 STA Snapshot，再释放任务，断言旧 Context 被拒绝且接收端没有数据报；同时验证未变化的 AP（`ap0`）仍可发包。
- 随后对 AP Snapshot 做同样的排队后变更，断言 AP 旧 Context 也不能发包。覆盖 Path A 更新不误伤 Path B，以及 STA/AP 两条独立路径各自的失效。
- 该测试调用生产 `LanChatPathDatagramSender` 与 `LanDispatchGate`，属于真实 UDP 发送边界的集成式单元测试；它模拟 Probe Executor 的排队/释放时序，但不是完整 TrackingService 私有 `lanChatProbeExecutor` 与现场 Android NetworkCallback 的端到端测试。
- CI Run #3013 / ID `48505891872`（HEAD `715db2137bbd2ef4ae08e3a521d5b76ca07ded46`）**8/8 Jobs success**，包括新增队列屏障测试所在的 Android `testDebugUnitTest`、Debug APK、Slim Release APK，以及全部 Python/Linux/Windows 验证。Artifact `app-diagnostic-and-slim-apks`，ID `16384325350`，831,350 bytes，SHA-256 `fcdce211f8aa127eb223f660f0d27cbc69605a0d352c00089cbb4d3ab7ddcec3`。临时 workflow branch filter 已恢复，恢复提交 `8e3e5aa12916655271082821619b94bfe9ce258d`，workflow Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`，并已复核与生产分支完全一致。


### 20.7 N-08 AP/Tether 事件突发合并（2026-12-10）

- 生产事件入口 `WIFI_AP_STATE_CHANGED` / `TETHER_STATE_CHANGED` 触发的 `hotspot-path-refresh` 此前走普通 `executeMaintenance()`，每个广播都独立排队；与 Wi-Fi Network callback 的 coalescing 行为不一致。
- 现已将 `hotspot-path-refresh` 加入 `executeCoalescedMaintenance` 白名单。此任务只读取当前 ConnectivityManager/本地接口快照并 reconcile 当前 Chat/Transfer Listener 资源；多次广播不要求逐个重放历史状态，保留一次最新状态 rerun 即可。
- 没有新增线程、定时器、轮询或资源常驻；复用既有 `maintenanceExecutor` 与 `coalescedMaintenanceStates`。首次事件入队后，突发事件最多标记一次 rerun；后续事件继续折叠。
- 新增 `TrackingServiceLifecycleTest.hotspotPathRefreshBurstCoalescesToOneFreshSnapshotRerun`：先用屏障占住 maintenance worker，再连续投递三次 hotspot refresh；断言队列中只有一个 coalesced worker，释放后恰好执行两次（当前快照处理 + 一次合并 rerun），最终 coalescing state 回到 idle。
- CI Run #3015 / ID `48506864071`，HEAD `73002d6ba84c40c3f06478eb3e6a286d40a042e9`，8/8 Jobs success，含 Android Debug Unit Tests/Debug APK/Slim Release APK 与全部 Python/Linux/Windows 验证。Artifact `app-diagnostic-and-slim-apks`，ID `16384441365`，831,544 bytes，SHA-256 `75699b2dc1f4b5414b38538e59caa39a1df729eb7e90b7840fc7620135fab652`。
- 临时 workflow filter 已恢复，workflow Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`，已复核与生产分支完全一致。生产分支未修改。

该项关闭了“AP/Tether 广播突发导致每个事件单独排队维护”的已知代码缺口；尚未证明所有 OEM 广播行为都一致，也未完成 N-08 全事件乱序/重复/延迟矩阵和 N-09 idle resource 计数。


### 20.8 N-09 idle resource：静态调用链基线（尚未完成设备计量）

静态审计当前 `TrackingService`：

- 未发现 `scheduleAtFixedRate` 或 `scheduleWithFixedDelay` 用于 LAN Path/Peer discovery；LAN Path 刷新由 service startup、Wi-Fi NetworkCallback、AP/Tether 广播、用户主动刷新，以及发送路径检测到 fingerprint 变化时触发。
- `LanNetworkPath.enumerateLocalInterfaceCandidates()` 的直接调用点仅有 `currentLanTransferPathSet()` 与 `logLocalLanInterfaceCandidates()`。后者由 `refreshLanTransferTcpListener()` 调用；该刷新当前由 startup、Wi-Fi/AP 事件、文件传输配置变化和用户操作触发，不是固定周期扫描。
- Default Network callback 的 `networkRefreshRunnable` 使用 `removeCallbacks + postDelayed` 对网络事件做短延迟 debounce；其 `buildNetworkSnapshot()` 读取当前 active Network 的 capabilities/link properties，不枚举所有本地接口。API 23+ 默认路由变化不直接清空仍可用的 Wi-Fi LAN Peer。
- Wi-Fi、Peer Route、Network、Hotspot Path 四类可合并维护任务共用有界 `maintenanceExecutor` 与每类一个 coalescing state；AP/Tether 现已加入。
- `TrackingService` 中存在 10 分钟 watchdog，但该循环用于报告/上报保活，不调用 LAN Path 枚举或 Listener reconcile；不可把它算作 LAN 周期扫描。
- `LanPathLifecycle.reconcileCompletePlan()` 在整体 Snapshot Fingerprint 未变化时直接返回原 Snapshot，不增加 revision、不重新分配 Path Generation。

**静态证据的边界：** 以上只能说明源码中未发现固定周期 LAN interface scan，不能证明真实设备 idle 时完全没有 NetworkCallback、系统 wakeup、UDP/TCP 流量、OEM 广播或线程唤醒。当前 CI 也不测量设备无线驱动、Android 系统回调或 Doze 行为。

N-09 后续计量必须在真实设备/可控长时测试中至少记录：
1. NetworkCallback 与 AP/Tether receiver 事件次数；
2. coalesced maintenance enqueue/run/rerun 次数；
3. `currentLanTransferPathSet` 与 `enumerateLocalInterfaceCandidates` 实际调用次数；
4. Path Snapshot revision 变化次数；
5. Listener create/revoke/close 次数；
6. UDP/TCP 包数与字节数；
7. 进程线程数、CPU/wakeup 及系统唤醒次数。

验收窗口需覆盖无网络变化的 idle、普通 STA 稳定连接、STA+AP 同时启用三种场景；无事件时上述 Path 枚举、Snapshot revision、Listener churn 和 LAN UDP/TCP discovery traffic 应保持为零。当前状态仍为 `STATIC_REVIEW_PASS / DEVICE_MEASUREMENT_OPEN`。


### 20.9 网络维护队列拒绝时不能丢失已观察事件（CI Run #3016 pending）

进一步检查发现，`executeCoalescedMaintenance()` 原先在 `maintenanceExecutor.execute(worker)` 因有界队列满而抛出 `RejectedExecutionException` 时，会把 state 直接清零并只记录“保留后续回调重试”；代码实际上没有安排任何重试。如果之后没有新的 Network/AP 回调，已观察到的网络变化可能永远不被 reconcile。

隔离候选已改为：
- state 使用 `3` 表示该 task key 正等待一次重试；等待期间同类新事件仍折叠到同一 key，不再重复入队或创建多个 timer。
- 复用既有 `lanChatScheduler` 安排单次 250ms 后重投；重投时 task 重新读取当前系统 Snapshot，而不是重放旧事件 payload。
- 队列仍满时保留同一个 pending state 并安排下一次单次重试；Service teardown 时清理 state，不再调度。
- 不新增线程、周期扫描或常驻任务；只有已观察的网络维护事件遭遇有界队列拒绝时才会启动 one-shot retry。

新增 `TrackingServiceLifecycleTest.coalescedNetworkRefreshRetriesAfterMaintenanceQueueRejection`：占用唯一 maintenance worker 并填满 8 项队列，确认网络 refresh 被拒绝后 state 保留为 pending；释放 worker/队列容量后，断言 refresh 最终执行且只执行一次。

CI Run #3016 / ID `48507755366` 最终失败：Android 单元测试 525 项中仅 hotspot coalescing 测试的 idle-state 断言存在时序竞争；修正后 Run #3017 / ID `48508264420` **8/8 Jobs success**，Android Debug Unit Tests/Debug APK/Slim Release APK 均通过。Artifact `16384682885`，832,254 bytes，SHA-256 `3b1ae1b6496aa818e4ae7b8d47875b0a8ae7eb8076ddaa364cfd202da21dfda8`。临时 workflow filter 已恢复，Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`，与生产分支一致。


#### 20.9.1 CI 迭代记录

- Run #3016 / ID `48507755366` 编译成功，525 tests 中仅 `hotspotPathRefreshBurstCoalescesToOneFreshSnapshotRerun` 失败；失败点是测试在第二次 task 的 latch countDown 后立即读取 state，早于 worker 执行完最后的 `state.getAndSet(0)`，属于测试观察时序竞争，不是 coalescer 逻辑失败。
- 已在 `df44632a7da5e1eed158c59598212763315d6e3a` 中增加有界等待，等 state 真正回到 idle 后再断言。
- 修正后 Run #3017 / ID `48508264420` 最终 8/8 Jobs success；Android Build APK 成功并上传 Artifact `16384682885`。


### 20.10 Outbox 定向 Challenge 的异步排队后再次验证（2026-12-10）

审计确认，首次入队前已通过 `hasFreshVerifiedPeerRoute()` 检查 Endpoint 的 Path Snapshot Fingerprint、Listener Generation、Service Instance、Endpoint IP/Port、Lease expiry 和 Registry Admission。但 Probe 进入 `lanChatProbeExecutor` 后可能等待；原异步 worker 只复查 socket generation、是否已有 fresh in-memory route 和 durable ACK，没有在真正发送边界再次核验 durable route lease。

隔离候选在 per-target `dispatchIfPending()` 的发送闭包内增加二次门禁：
- `socketDispatchContext.isCurrent()`：验证原始 Socket/Listener Lease/ResourceOwner 仍有效，且 Path Snapshot 仍是当前 Snapshot；
- `store.hasFreshVerifiedPeerRoute()`：再次核验同一 Peer、同一 Endpoint IP/Port、同一 Path Snapshot Fingerprint、Listener Generation、Service Instance 和未过期租约；
- 只有两项均成立才调用 `sendDirectedPeerChallenge()`。ACK 与 queued challenge 仍由原有 per-target dispatcher 排序。

这不改变 Outbox、R-08 WINDOW、重试/退避、数据库 Schema、线程或扫描策略。新增 Python contract test 检查二次门禁位于 queued executor 发送调用之前；Store Java 测试已有精确 endpoint/path/listener/service/lease/admission 断言。

CI Run #3018 / ID `48509210966`，HEAD `02903dd740e1da56298f5895699c4515c5024040`，**8/8 Jobs success**；Python 615 tests、Linux/Windows simulator、Rescue2 model、Windows socket binding、Android Debug Unit Tests、Debug APK、Slim Release APK 全部通过。Artifact `16385094812`，832,563 bytes，SHA-256 `9b9ef7de7ea00facdbbf664b247ebd2c5da6c8bc2589a7affcddfcb0ca20c6a7`。临时 workflow filter 已恢复，workflow 与生产分支一致。生产分支未修改。

### 20.11 2026-12-10 三设备现场日志：事件和枚举负载

读取 `tempfs/rz` 三份同日设备日志（R4X 07:07–08:57、Note8 06:54–08:57、ZTE 00:12–08:58）后，统计到：

| 设备 | `Wi-Fi capabilities changed` 的接口候选日志 | `Local IPv4 LAN interface candidates` 总记录 |
|---|---:|---:|
| Redmi 4X | 10 | 16 |
| Redmi Note 8 | 23 | 33 |
| ZTE A2023BH | 85 | 112 |

注意：这两列是日志记录数，不是 Android callback 原始计数，也不是 CPU/唤醒次数；不能直接等同于真实扫描次数。但代码调用链已确认 `refreshLanTransferTcpListener()` 每次会：
1. 调用 `logLocalLanInterfaceCandidates()`，枚举一次本地接口；
2. 调用 `refreshLanTransferPairingControlHost()`，内部重新构建一次 `currentLanTransferPathSet()`；
3. 调用 `refreshLanTransferDiscovery()`，内部再次构建一次 Path Set；
4. 自身再构建一次 `currentLanTransferPathSet()` 用于 TCP listener reconcile。

而 `refreshWifiLanTransport()` 在其前面还独立调用 `refreshLanChatListenerPathPlan()`，后者也重新构建 Path Set。因此一次 Wi-Fi refresh 存在至少 5 次本地接口枚举/Path Set 构建的结构性重复（不含其他并发调用）。即使最终 Snapshot fingerprint 未变化，前面的枚举成本已经发生。这是比单纯 callback 频率更明确的可优化点。

ZTE 的候选接口日志同时出现 `wlan0 192.168.1.133/24`、`rmnet_data4 10.17.66.131/29`、`tun0 10.10.14.1/30`；后两者不能被误认成 Wi-Fi LAN Path。08:23–08:29 和 08:53–08:55 存在连续多次 capabilities-changed 事件，其中部分间隔仅 2–3 秒。现有 coalescing 只能合并重叠中的维护任务，不能合并每次都在前一任务结束后才到达的连续事件。

08:28:21 的 ZTE Outbox 消息日志显示，目标 Redmi 4X 的旧 endpoint 仍是 `192.168.1.42:8888`，而同日 R4X 当前 Wi-Fi 地址为 `192.168.1.230/24`；期间出现 directed challenge 超时和 Outbox 补发，最终约 08:29:14 三台设备日志出现消息持久化/全部 ACK 证据。此现场现象支持 Endpoint provenance 门禁的必要性，但日志来自此前构建，不能证明本轮候选 APK 已经修复真机问题。

下一项明确的优化候选：一次事件只构建一个不可变 `LanTransferPathSet`，将同一 Snapshot 传给 Chat Listener、Pairing Control Host、Transfer Discovery、TCP Listener reconcile 和诊断记录，避免当前一次 refresh 内重复枚举。必须保留 Snapshot 完整性校验、最新快照语义和并发变更保护；不能把过期 Path Set 跨事件复用。先添加调用次数/快照一致性测试，再实施并做 Linux/Windows/Android CI，之后用相同设备日志指标 before/after 验证。当前结论：`IDLE_COST_REVIEW_REQUIRED / SHARED_SNAPSHOT_REFACTOR_NEXT`。


### 20.12 每次网络事件共享一个不可变 Path Set（2026-12-10）

已将一次事件内的路径快照构建统一化：
- `refreshWifiLanTransport()` 只构建一次 `LanTransferPathSet`，同一对象传给 `refreshLanChatListenerPathPlan` 与 `refreshLanTransferTcpListener`。
- Transfer TCP Listener reconcile 将同一对象继续传给 Pairing Control Host 与 Transfer Discovery；这些子流程不再各自调用 `currentLanTransferPathSet()`。
- 用户主动刷新、AP/Tether 广播也在事件入口构建一次并共享给 Chat/Transfer。
- startup/配置更新等单独 Transfer 入口仍由 wrapper 构建一次，再共享给三个 Transfer 子系统。
- 删除每次 TCP Listener refresh 中单独调用 `logLocalLanInterfaceCandidates()` 的诊断枚举；该日志原本额外执行一次 `enumerateLocalInterfaceCandidates()`，现在不再为每次事件重复扫描。
- `LanTransferPathSet` 本身为不可变快照，子系统不缓存跨事件的旧 Path Set；下一事件仍重新采集当前 ConnectivityManager/本地接口状态。Path Lifecycle 的完整性校验、Write Gate 和 Owner 生命周期不变。

结构上，普通 Wi-Fi refresh 从“Chat 1 次 + Transfer 内至少 4 次 Path Set/接口枚举”收敛为“事件入口 1 次 Path Set/接口枚举 + 其他子系统复用”，可减少至少 80% 的该事件内重复本地接口枚举（按原 5 次与现在 1 次的结构调用数计算；不是实测 CPU 百分比）。

新增 `test_one_event_path_set_is_shared_across_chat_and_transfer_reconciliation`，约束 Wi-Fi refresh 只调用一次 `currentLanTransferPathSet(cm)`，且同一 `paths` 对象传入 Chat、Pairing、Discovery、TCP；旧的重复诊断枚举调用已移除。同步更新既有 Transfer lifecycle/event-driven contracts，检查新的 overload 实现而非旧方法包装器。

CI 迭代：
- Run #3019 / ID `48510349801`：616 项 Python 测试通过，但 Android Unit Test 中 hotspot coalescing 测试因绝对队列长度断言偶发失败（与本次共享 Path Set 代码无关）。
- Run #3020 / ID `48510826766`：Python 616 项、Linux/Windows simulator、Rescue2 model、Windows socket binding 均通过；Android Unit Test 再次命中同一队列长度测试的时序竞争。
- 测试已改为比较事件投递前后的队列长度增量，避免把 Service 启动期间其他合法维护任务计入断言。
- Run #3021 / ID `48510826766`，HEAD `43a064953cab95e001ad98f548c7b9a3ac79fa59`，**8/8 Jobs success**，Android Debug Unit Tests/Debug APK/Slim Release APK 全部通过；Python 616 tests、Linux/Windows simulator、Rescue2 model、Windows socket binding 全部通过。
- Artifact `app-diagnostic-and-slim-apks`，ID `16387585892`，832,923 bytes，SHA-256 `faf272f1292415cc1174a5eb3e75cab069578862bb0fcc19cfce5612d9b091d5`。
- 临时 workflow filter 已恢复，复核与生产分支完全一致。生产分支未修改。

**验证边界：** 这是源码调用次数和自动化测试的结构性优化；尚未在 ZTE/Note8/4X 上用同一场景重新采集 before/after 日志。下一步应在真实设备对重复 capabilities callback 做语义过滤，再比较 Path Set 构建数、Listener churn 和恢复延迟，不能把结构性 80% 估算写成现场实测结果。


### 20.13 Wi-Fi Network 语义事件过滤与 Default Network 环境补充（2026-12-10）

新增 `LanNetworkEventFilter` 并接入 `WifiLanNetworkCallback`：
- `onAvailable/onLost` 仍触发刷新，并同步建立/清除 Network 状态；
- `onCapabilitiesChanged` 仅当 Wi-Fi LAN 成员资格改变时触发 Path Set refresh。成员资格定义复用 `LanNetworkPath.isWifiLanNetwork()`，VPN transport 不会被误认成 Wi-Fi LAN；
- `onLinkPropertiesChanged` 只比较当前 Path Set 实际消费的字段：interfaceName、可用 IPv4 地址和 prefix。DNS、与路径无关的能力变化不再触发完整接口枚举；
- 过滤器按 Network 缓存，最大 32 项；只用同步内存 Map，不创建线程、定时器或轮询；
- AP/Tether 事件不经过该过滤器，仍由独立 receiver/coalescing 处理。

进一步补齐 VPN/Cellular 接口排除的环境刷新入口：当 Default Network 的 `network_generation` 确认变化（API 23+）时，`refreshPeerRoutesForNetworkChange()` 将一次 `wifi-lan-refresh` 投递到同一个 coalesced maintenance key。这样 VPN/Cellular 默认网络切换后，完整 `LanTransferPathSet` 会重新读取所有 Network 的 transport/interface exclusions；若真实 Wi-Fi LAN fingerprint 未变化，现有已认证 Peer routes 和 UDP listener 保留，不会因单纯 Internet default route 变化被撤销。该事件与 Wi-Fi callback 同时到达时会合并成同一次刷新。

新增测试：
- `LanNetworkEventFilterTest` 覆盖 Wi-Fi/VPN 成员资格切换、相同能力事件过滤、LinkProperties 地址/前缀/接口变化、Network lost 清理和 32 项缓存上限；
- `test_lan_network_event_filter_contract.py` 覆盖回调接线、只比较路径相关字段、不使用轮询/线程；
- 默认网络 generation 变化触发完整环境刷新，但现代 API 分支不直接清除 Wi-Fi Peer 的静态契约。

CI Run #3023 / ID `48512097339`：8/8 Jobs success，619 Python tests、Android Debug Unit Tests/APKs、Linux/Windows simulator、Rescue2 model、Windows socket binding 全部通过。Artifact `16386358657`，835,681 bytes，SHA-256 `b327fbd86364b2cba94ead83ff9d2cbf5ef066e8f4a84932d42acf3f17711edd`。

CI Run #3024 / ID `48512686061`：8/8 Jobs success，620 Python tests、Android Debug Unit Tests/APKs、Linux/Windows simulator、Rescue2 model、Windows socket binding 全部通过。Artifact `16387097349`，835,790 bytes，SHA-256 `30b74ad70d497c10214b583ba920ae129991d2f114ac38df4bde15c63e314b30`。

临时 workflow filter 已恢复并复核与生产分支一致。以上全部仅在隔离分支，生产分支未修改。

**验证边界：** 事件过滤规则通过自动化测试，但真实 OEM 是否重复发送相同 capabilities/link-properties 事件，以及过滤后 ZTE/Note8/4X 的 Path Set 构建次数下降比例，仍需新 APK 真机日志验证。非默认 VPN Network 的生命周期也仍需 N-05 真机矩阵覆盖。


### 20.14 Path Migration 后 Outbox 自动恢复模型准入（CI Run #3025 passed）

在既有确定性三节点参考模拟器中新增双端路径迁移场景：固定收件人消息在旧 LAN 暂不可达时进入 Outbox；sender 与 peer 分别撤销旧 Path Identity，再切换到新 STA/AP Path 和新地址。恢复新 LAN 可达后，Outbox recovery 必须通过新路径重新发现、建立 Route、完成数据发送、接收端持久化及发送端 ACK。模型约束恢复成本不超过一次 discovery cost，只允许一次广播探测和一次数据分发；另验证恢复期间固定收件人集合不扩张。

新增测试：`test_outbox_recovers_after_both_peers_migrate_to_new_lan_path`、`test_stable_path_recovery_does_not_expand_fixed_recipient_set`，位于 `tests/test_lan_p2p_three_node_simulator.py`。

CI Run #3025 / ID `48514803717` 已完成，8/8 Jobs success；Python 622 tests（skipped=1）、Android Debug Unit Tests、Debug APK、Slim Release APK、Linux/Windows 三节点模拟器、Rescue2 模型和 Windows Socket Binding 全部通过。Artifact `16388097485`，835,867 bytes，SHA-256 `aa54a1a7c3ae8d7e9ceb28f65cfb130f919db745e17f6f7cb6fdbf4b73e6079c`。临时 workflow path filter 已恢复为生产原始内容，Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`；候选与生产 workflow 文件 Blob SHA 相同。生产分支没有修改。

验证边界：这是模型级路径迁移/消息恢复准入，不是 Android 真机恢复时延证明；模型不模拟 OEM callback latency、DHCP、VPN routing 或真实 UDP 丢包。固定收件人集合保护只验证模型约束，不代表所有 Android Service 调度入口已完成端到端验收。


### 20.15 多路径并存时单路径撤销隔离（CI Run #3026 passed）

新增多路径并存回归：sender 与 peer 各自同时持有两条不同广播域的 LAN Path，分别建立两条独立 Route；撤销 peer 的其中一条 Path 后，只能撤销与该 Path Identity 对应的 Route，另一条 Path 的 Route 必须保留。随后发送新消息必须直接复用幸存 Route 完成接收端持久化和发送端 ACK，不得增加广播探测、路径候选枚举或新的发现成本。

新增测试：test_retiring_one_peer_path_preserves_another_live_path_without_rediscovery，位于 tests/test_lan_p2p_three_node_simulator.py。该测试验证模型中的 Route/Path Identity 隔离和消息链路闭环；当前只覆盖目标端单 Path 撤销，发送端本地 Path 撤销、AP/STA 真实并存及 OEM callback 时序仍需后续矩阵覆盖。

CI Run #3026 / ID 48516989966，提交 0093d7f1801682a4716da93a5d9a10f728e5d0aa：8/8 Jobs success；Python 623 tests（skipped=1），Linux/Windows 三节点模拟器、Linux/Windows Rescue2 模型、Windows Socket Binding、Android Debug Unit Tests 与 APK 构建全部通过。Artifact 16389162579，835,821 bytes，SHA-256 ec517f429d3e94eb7066b84d5883537f045d4188e8c487a20934febead41fa3d。workflow 文件已恢复并复核与生产分支 Blob SHA 一致（d5f839ee7c92e52f444fde875a4c0f3e61a0bd63）；生产分支未修改。

验证边界：该测试是确定性模型证据，不证明 Android 真实路径发现/撤销时延、并发回调竞态、底层 UDP 接口绑定或真机低功耗。不能据此认定完整多路径网络适应性已验收。


### 20.16 发送端本地单 Path 撤销与幸存 Route（CI Run #3027 passed）

新增三节点模拟器测试 `test_retiring_one_local_path_preserves_another_live_route`：sender 与 peer 各自同时持有两条不同广播域 LAN Path，并已建立两条独立 Route；撤销 sender 本地 `a-lan1` 后，要求对应 Route 被撤销、`a-lan2` 对应 Route 保留。随后原消息通过幸存 Route 完成发送、接收端持久化和发送端 ACK。测试同时约束广播探测数和候选路径枚举数不增加，`route_reuse_hits` 增加 1。

CI Run #3027 / ID `48518370667`，测试 HEAD `34e0fa3bc960e9b70a866a2392393b7b8e4ac28c`：8/8 Jobs success。Python 624 tests（skipped=1）；Linux/Windows 三节点模拟器 61 tests 均通过，新增测试在普通运行和内存分析运行均通过；Linux/Windows Rescue2 模型、Windows Socket Binding、Android Debug Unit Tests、Debug APK 与 Slim Release APK 全部通过。Artifact `16391277621`，836,081 bytes，SHA-256 `ceb02cfe1e26300e16e5f04a0cd166731d757312663928f354be7d0b4073d6b2`。

workflow 临时 branch filter 已恢复；候选分支当前 HEAD 为恢复提交 `8b8f34ba5f3952645f6b97d9d4c48da6f25dd333`，workflow Blob SHA 与生产配置一致（`d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`）。生产分支未修改。

验证边界：这是确定性模型中的发送端本地 Path 撤销隔离，不证明 Android 实际 STA/AP 并存时的 Socket 路由、OEM 回调交错、真机恢复时延或 idle 资源。至此模型分别覆盖目标端单 Path 撤销和发送端本地单 Path 撤销；仍需真实双端路径迁移/撤销矩阵及设备观测，不能据此关闭 R-DISCOVERY / R-RESOURCE 或宣称全设备网络适应性验收完成。


### 20.17 ACK 在途时 Path 撤销与 Outbox 恢复（CI Run #3028 passed）

新增 `test_outbox_recovers_when_path_retirement_drops_inflight_ack`，分别覆盖撤销发送端本地旧 Path 与撤销接收端旧 Path 两种交错。测试先在旧 Path 上发送消息并让接收端完成持久化，但延迟 ACK；随后建立第二条独立 LAN Path/Route，再撤销承载在途 ACK 的旧 Path。旧 ACK 必须因路径代际失效而被丢弃；Outbox 恢复必须复用幸存 Route，不新增广播探测或候选路径枚举，重新投递后接收端保持幂等去重，最终 ACK 清除发送端 Outbox。

CI Run #3028 / ID `48522773989`，测试 HEAD `f9f6e50940e11122af74776f7553033e7c301be3`：8/8 Jobs success。Python 625 tests（skipped=1）；Linux/Windows 三节点模拟器各 62 tests，新增测试普通运行与内存分析运行均通过；Linux/Windows Rescue2、Windows Socket Binding、Android Debug Unit Tests、Debug APK 与 Slim Release APK 全部通过。

Artifact `16392272749`，ZIP 836,079 bytes。归档内 diagnostic Debug APK 502,156 bytes，SHA-256 `8e101263884a46f552c4b736d4ca0ef24b942e2a5c8ddbc60e1c448d9cd14fe3`；Slim Release APK 341,147 bytes（unsigned），SHA-256 `227155cf6007a7bc7030687f49048c114dadae8cfa9f1f1f9b1e5dbafd94e901`。Artifact archive digest：`cfadb6be937abe71b11873ec932b8ff57476ac51fe91b6a91bd0129af68af374`。

workflow 临时 branch filter 已恢复；候选分支恢复提交为 `55f5c51f63751e7b76d46ba41bc5c479c0832839`，生产分支 HEAD `3f48995e857212dd42b94063f9e2e398511f8161`，生产分支未修改。候选与生产 workflow 文件需保持 Blob SHA 一致（已在本轮恢复操作中以生产原文覆盖候选）。

验证边界：该测试证明模型中“接收端持久化但 ACK 在途—任一端撤销旧 Path—幸存 Route 恢复 Outbox—幂等重投—最终 ACK”的闭环，不等同于 Android 真机 ACK UDP 包、Socket 路由切换、OEM callback 时序、恢复时延或静置资源验收。R-DISCOVERY / R-RESOURCE 仍不能关闭；下一阶段应以生产代码审计和真机事件/ACK日志验证实际路径代际与 ACK ingress 绑定，而不是只增加模型用例。


### 20.18 三机旧版现场基线与 ACK 收发可观测性（Run #3029 passed）

回看 `shua00/tempfs` 的 `rz/c1` 三份现场日志。三台设备均报告旧构建 `20261209-2343-V2520`，因此只作为候选修复前的现场基线，不得用于证明本轮候选代码已在真机生效。日志固定引用：R4X `Redmi_4X_17cc_20261210_132907_350975.log`（blob `2db165729105639235042cf08818f31ee0839da0`）；Note8 `Redmi_Note_8_e1ee_20261210_132907_585369.log`（blob `90e5eda739f901e1b7897b1342c7a1705e53a061`）；ZTE `ZTE_A2023BH_afba_20261210_132907_397995.log`（blob `b5b5585d4e952e30bfa1f32e575a65c818b1f548`）。对应 tempfs main 快照 `127a2bf1b77ec76c2e18efc07fc06a7d73219956`。

旧版日志的可复算基线：
- R4X：40 次接口候选枚举，其中 20 次由 Wi-Fi capabilities changed 触发；4 次 LinkProperties changed；19 次 Wi-Fi available/lost；9 次 Wi-Fi LAN socket generation advanced；93 次 directed challenge timeout，其中 71 次目标为 ZTE 旧地址 `192.168.1.133:8888`，22 次目标为 Note8 `192.168.9.160:8888`。
- Note8：64 次接口候选枚举，其中 46 次由 capabilities changed 触发；6 次 LinkProperties changed；22 次 Wi-Fi available/lost；11 次 socket generation advanced；58 次 directed challenge timeout，其中 50 次目标为 R4X `192.168.9.246:8888`。
- ZTE：293 次接口候选枚举，其中 258 次由 capabilities changed 触发；6 次 LinkProperties changed；35 次 Wi-Fi available/lost；13 次 socket generation advanced；123 次 directed challenge timeout，主要指向 Note8 `192.168.9.160:8888`（49 次）、R4X `192.168.1.230:8888`（33 次）、R4X `192.168.9.246:8888`（22 次）和 R4X `192.168.1.42:8888`（18 次）。

这些日志也有真实成功证据：R4X/Note8/ZTE 分别出现 8/9/13 条“固定目标全部持久化 ACK”完成记录；三台分别有 26/25/22 条 `P2P RX durable message` 记录。故不是“完全不通”，而是路径变化后旧 Endpoint 重试与多路径发现仍有明显额外成本。旧日志没有 `P2P chat.ack RX/TX` 逐包记录，不能由缺少该日志推断 ACK 未发生；它只能说明当时无法从文件日志还原 ACK 的 ingress Receipt、Lease 代际和 SQLite 落账顺序。

候选分支此前已具备两项针对性实现：一是同一 Wi-Fi/AP 网络事件只生成一次 `LanTransferPathSet`，交给 Chat 与 Transfer 各消费者；`test_android_endpoint_provenance_contract.py` 验证单次快照与消费者共享。二是 Outbox 历史 Endpoint 只有在精确 Path Fingerprint、Listener Generation、Service Instance 和未过期持久化证明仍匹配当前路径时，才可进入 directed challenge 队列；不允许仅凭历史 IP 发起探测。上述三机日志发生在这些候选改动之前，必须用本轮 APK 重新观测，才能判断是否消除旧地址挑战与无效枚举。

本轮新增文件级 ACK 证据日志，不改协议、ACK 准入、WINDOW 或重试策略：
1. `P2P chat.ack TX`：UDP send 成功返回后记录 message/peer/target/path/listenerGeneration/resourceLeaseId。
2. `P2P chat.ack RX`：接收线程完成 Receipt capture 后、排队异步 ACK Worker 前记录 source/path/listenerGeneration/resourceLeaseId/receiptCaptured。
3. `P2P chat.ack persisted`：SQLite ACK mutation 成功后记录 receiptAdmitted、routeMatch、persistedEndpointMatch、discoveryPending、path、listenerGeneration、resourceLeaseId、queueMs 和 persistMs。
这些均使用文件日志而非仅 Logcat 的 `logD`，方便导出后关联两端同一 message_id。

CI Run #3029 / ID `48525043608`，测试 HEAD `e4c002bf79d894a4766d7cb5f2a57a17c1fb30e3`：8/8 Jobs success。Python 626 tests（skipped=1）；Linux/Windows 三节点模拟器各 62 tests；Linux/Windows Rescue2、Windows Socket Binding、Android Debug Unit Tests、Debug APK 和 Slim Release APK 全部通过。Artifact `16395915058`，ZIP 837,138 bytes，SHA-256 `ef2b77a0626a24123cc9de5b297602889e6936a5d575ef9108b0151d488d5889`。Diagnostic Debug APK 502,968 bytes，SHA-256 `3ebd162a7f8920fb85ee939912ca963d023b58fcb19e7803221c816817c919c0`；Slim Release APK 341,659 bytes（unsigned），SHA-256 `a14a71083231515ead7478718b91c37e0671e329165706102e73f2fd11d9283f`。

workflow 临时 filter 已恢复；候选分支当前 HEAD 为恢复提交 `3ddd879d2447af98ec54cee51448e17948efe31d`，生产分支 HEAD 仍为 `3f48995e857212dd42b94063f9e2e398511f8161`，生产分支未修改。验证边界：本轮只增加 ACK 观测，不证明真实 ACK 丢包、真机网络恢复时延或事件过滤后的实际枚举降幅。下一轮真机验证应安装本轮 diagnostic APK，比较同样网络切换矩阵下的接口枚举/旧 Endpoint challenge，并关联两端 `chat.ack TX → chat.ack RX → chat.ack persisted`。


### 20.19 首次 Path Plan 发布前的主 UDP Listener 启动竞态（CI Run #3030 passed）

三机旧版日志中 Note8 与 ZTE 的启动自愈记录出现 `自愈心跳异常: path fingerprint is required`。源码链路已确认异常来源：启动自愈可能在首个完整 LAN Path Plan 发布前调用 `triggerRescueListener()`；此时 `lanChatListenerPathPlan` 与 `wifiLanFingerprint` 都可能尚未就绪，`startRescueListener()` 计算出 null `listenerPathFingerprint`，随后旧兼容构造函数创建 `LanChatListenerInstance`，其 `LanChatListenerKey` 构造立即拒绝空 fingerprint。此前 `refreshLanChatListenerPathPlan` 在发布非空计划后只处理已有主 Listener 的重启/升级，没有在“主 Listener 尚未创建”时补启动，因此首次启动可能依赖另一个网络刷新路径兜底。

本轮候选修复：
1. `startRescueListener()` 在 fingerprint 为 null/空白时明确记录 deferred 并返回，不再把正常启动时序竞态当作自愈异常。
2. 完整非空 Path Plan 已发布、Secondary Listener reconciliation 完成后，如果当前没有运行中的主 Listener 且 `activePrimary == null`，立即通过现有 `triggerRescueListener()` 启动主 Listener。此调用复用既有路径事件，不新增线程、轮询或定时器；若另一启动并发先完成，`triggerRescueListener()` 内部仍会检查运行状态。
3. 新增静态回归契约，约束 fingerprint guard 必须早于 Listener 实例构造，并约束 Path Plan 发布后具备缺失主 Listener 的恢复启动路径。

CI Run #3030 / ID `48526072073`，测试 HEAD `6389c6c4e5e5361a47f7b034e438ebd59d09aefa`：8/8 Jobs success。Python 627 tests（skipped=1）；Linux/Windows 三节点模拟器各 62 tests；Linux/Windows Rescue2、Windows Socket Binding、Android Debug Unit Tests、Debug APK 与 Slim Release APK 全部通过。Artifact `16395976078`，ZIP 837,312 bytes，SHA-256 `27aba345a005fdfd3e4d856556e6413d4a72f050e68c835707785cab56868432`。Diagnostic Debug APK 503,165 bytes，SHA-256 `ec5beded4cc68b357298dec1b13f6515e9fc2925d097a9341e5c3f75dc124edf`；Slim Release APK 341,755 bytes（unsigned），SHA-256 `6bf4cdf039b07447303334fe2a811987e9e76062d6a6760408efca028b386312`。

workflow 临时 filter 已恢复；候选分支恢复提交 `47393010aefa104631fcc8336ad332c0bbb6aeae`，生产分支 HEAD 仍为 `3f48995e857212dd42b94063f9e2e398511f8161`，两分支 workflow Blob SHA 均为 `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`，生产分支未修改。

验证边界：CI 证明源码构建和静态契约通过，不能替代 Note8/ZTE 在启动自愈先于 NetworkCallback 的真实时序验证。下一轮安装 diagnostic APK 后，重点检查该异常是否消失、`LAN Path Plan ready; starting primary listener` 是否出现、随后是否出现 Listener Lease ready/UDP bound，以及消息/ACK 是否恢复。

## 9. 真机 #3030 stale Dispatch 故障：代码根因与测试模型缺口（2026-12-10）

### 9.1 已定位的指纹契约错误

- 主 Listener 启动时，Android Network-backed Path 原先使用 wifiLanFingerprint 作为 Runtime Lease / Listener Instance 的 pathFingerprint。
- wifiLanFingerprint 是网络变化检测签名，包含 Network、接口、LinkProperties 地址和路由；LanPathLifecycle 保存的授权指纹则是 LanNetworkPath.snapshotFingerprint()，包含 Path Kind、Network、接口、IPv4/Prefix 和 Broadcast。两者语义不同、格式也不同。
- LanChatDispatchContext.isCurrent() 最终经 LanPathResourceOwner.matchesCurrentSnapshot() 精确比较 Lifecycle 当前 Snapshot。因此主 Listener 即使 Socket 成功绑定、Lease 可捕获，也无法取得有效发送授权；日志中的多端口 LAN UDP dispatch context is stale 与该路径吻合。
- 修复原则：网络变化检测签名不得用作 Path Snapshot 授权凭据。完整 plannedPrimaryPath 存在时，主 Listener 必须使用 plannedPrimaryPath.snapshotFingerprint()；只有尚无完整 Path Plan 的兼容启动才可使用旧签名。

### 9.2 Snapshot-only 更新的主 Listener 资源交接

- Path Identity 与 Path Generation 不变时，Lifecycle 会发布新的 Snapshot；旧 Resource Owner 必须立即失去 Snapshot 授权。
- 主 Listener 不能只检查 PathVersion 是否 current；还必须比较 active Listener 的 pathFingerprint 与当前 Lifecycle 中该 Identity 的 Snapshot Fingerprint。
- 不匹配时只撤销/重建该主 Listener 的 Owner、Lease、Socket 和接收循环；不推进 Path Generation，不触碰其他 Path。
- 新 Socket bind、Lease 发布和 Dispatch Context capture 必须使用同一新 Snapshot；稳定 Snapshot 不得重复重建。

### 9.3 过去模型的明确漏测项

此前模型分别覆盖了“Snapshot 变化使旧 Context 失效”和“路径迁移后 Outbox 可以恢复”，但没有覆盖两者之间的生产协调闭环。新增/补齐测试必须覆盖：

1. 首次启动：主 Listener Lease Fingerprint 必须严格等于 Lifecycle 当前 Snapshot Fingerprint；不得把 transport-change fingerprint 混入授权。
2. 稳定网络：重复相同 Path Plan 时不重建 Socket/Owner/Lease，不新增广播、不产生额外线程。
3. 同一 Path Identity 的 IP、Prefix、Broadcast 或 LinkProperties Snapshot 变化：Generation 保持不变，旧 Context 不能发包，主 Listener 必须重建并使用新 Fingerprint，新 Context 可以发包。
4. 只变化 Secondary Path：Primary Listener 不重建；未受影响 Path 的 Context 保持有效。
5. Path Identity 真正消失：旧 Generation/Owner/Context 失效；路径重新出现取得新 Generation。
6. Listener 绑定失败、端口占用、异步 bind 与 Snapshot 再次变化交错：旧 Listener 不能覆盖新 Lease，最终只允许最新完整 Snapshot 的资源存活。
7. Service Epoch 变化/Service destroy 与 Listener 启动、Lease 发布、Dispatch 并发：旧 Service 不能复活或发送。
8. PathSet 不完整、Network capabilities/link properties 暂不可用：保留最后完整 Plan，不误撤销当前资源；后续完整事件到来后必须收敛。
9. STA、AP-only、STA+AP、多个 Wi-Fi Network、VPN+Wi-Fi、Cellular default + Wi-Fi LAN：分别验证 Path 选择、Socket bind 和授权指纹一致。
10. Outbox：WINDOW 语义不变；路径恢复只恢复已固定/已准入目标，不扩张收件人；新 Context ready 后恢复旧消息，不依赖用户重复发送。

### 9.4 仿真模型升级原则

- 仿真必须驱动真实生产生命周期类/协调方法，不能只在模型里维护一套相似但独立的状态机。
- 每个模拟节点应持有 PathSet、Lifecycle Snapshot/Generation、Listener Instance、Socket/Lease、ResourceOwner、DispatchContext、Peer Route、Outbox Target 和 ACK 状态；每次事件记录这些对象的版本与归属。
- 将事件调度与数据平面分开：网络事件、接口快照变化、bind 完成/失败、UDP 送达/丢包、ACK 到达、Service destroy 均可确定性排序和注入；不得用 sleep 或理想化“立即成功”隐藏竞态。
- 引入不变量断言：Lease Fingerprint == 当前 Path Snapshot；Owner 仅授权当前 Snapshot；同一路径稳定时零资源 churn；旧 Context 零发送；单路径撤销不影响其他路径；收件人快照不可扩张；网络恢复后 Outbox 自动收敛。
- 测试结果按 MODEL_ONLY、PRODUCTION_CLASS_UNIT、ROBOLECTRIC_SERVICE_INTEGRATION、ANDROID_RUNTIME、PHYSICAL_DEVICE 分层标记。模型自测通过不得升级成生产代码验证。
- 每次真机失败必须先转成最小可重放事件序列，再加入回归套件；仿真报告必须列出未模拟的 Android/OEM 行为与证据缺口。

本节代码修复仅在隔离候选分支实施；生产分支保持不变。候选 CI 通过前不安排用户恢复真机测试。
### 9.5 对现有三节点仿真器的源码实查结论

已直接检查 lan_p2p_three_node_simulator.py（42,549 字符）与 tests/test_lan_p2p_three_node_simulator.py（87,878 字符）：

- 现有模型的 Path 只有 identity、ip、subnet、broadcast_domain、broadcast_enabled、path_kind；没有独立 snapshot fingerprint、Path Generation 或 Service Epoch。
- Node 保存 paths/routes/Outbox/ACK/fragment 状态；没有 Listener Instance、Socket、Runtime Lease、Resource Owner、Dispatch Context 或 Gate 授权状态。
- detach_path() 直接删除路径并清理关联 Route；模型没有表达“同一 Path Identity 保留 Generation、Snapshot 改变但旧 Listener Owner 失效”的生产语义。
- 现有测试主要证明网络可达性、消息持久化、固定收件人、分片 ACK、路径撤销和 Outbox 恢复；不能测试生产主 Listener 的授权指纹契约和资源重建协调。
- 因此现有 62 项三节点模拟测试的通过，只能证明该 Python 网络/消息参考模型内部一致，不能证明 Android Path/Listener/Dispatch 生命周期正确。

### 9.6 当前候选补丁的验证边界

- 已在隔离补丁分支将主 Listener 指纹选择和 Snapshot-stale 判定提取为 LanChatListenerPathPlan 的生产辅助方法，TrackingService 实际调用这两个方法。
- 新增测试覆盖：Android Network Path 使用 snapshotFingerprint 而不是 transport-change digest；错误 Lease 指纹被判 stale；正确指纹有效；同一 Generation 下 Primary Snapshot 变化会判 stale；仅 Secondary Snapshot 变化不会判 Primary stale。
- 这些测试直接覆盖生产使用的辅助方法，但尚未真正启动主 UDP Listener 并验证 TrackingService 协调器完成旧 Socket/Lease 撤销、新 Socket/Lease 发布和 Outbox 恢复。该生产服务级闭环仍是下一道必需门禁，不能因辅助方法测试通过就宣称修复验收完成。
- 当前 GitHub Actions workflow 的 push 分支白名单仅包含 main、master、feature/lan-p2p-v2-only 和既有 fix/p0-ts-net-01-no-wifi-lease-20261209；本次隔离补丁分支不在白名单。workflow_dispatch 已在 YAML 中定义，但当前连接没有触发 workflow_dispatch 的写入动作。因此 PR #9 当前没有 CI Run/Status；不得记为 CI 通过。
- 真机测试继续暂停。下一步优先补 TrackingService 主 Listener 的 Robolectric 服务级交接测试，并为隔离候选提供可运行的 CI 触发路径；在此之前不恢复三机复测。

### 9.7 新增生产类生命周期交接测试与 CI（2026-12-10）

- 在 PR head `fix/primary-snapshot-dispatch-20261210` 新增 `app/src/test/java/com/example/devicefinder/LanPrimaryListenerLifecycleIntegrationTest.java`。
- 测试使用真实生产 Path Lifecycle、Resource Owner、Listener Runtime、Dispatch Context 与 Dispatch Gate，不再只测一个布尔策略方法；覆盖：同一 Identity/Generation 的 Snapshot-only 变化、旧 Context 失效与新 Lease 重新授权、100 次稳定快照零 Lease churn、Secondary 路径隔离、延迟旧 Lease 清理不得移除替代 Lease。
- 该层仍不创建 Android Service，不模拟真实 NetworkCallback/Network.bindSocket/设备系统调度，也没有覆盖 SQLite Outbox；准确等级是 PRODUCTION_CLASS_INTEGRATION，而不是 ROBOLECTRIC_SERVICE_INTEGRATION。
- 已把 PR head 分支加入 workflow push 白名单。Run #3031 / ID `48540660559` 已启动；截至本记录时 Python、Linux/Windows 三节点模型、Rescue2 Linux 和 Windows Socket Binding 等任务陆续成功，Rescue2 Windows 仍在执行，Android build job 尚未给出最终结果。不可记为全绿。
- PR #9 的 base 为 `test/primary-snapshot-base-20261210`，head 为 `fix/primary-snapshot-dispatch-20261210`；后续分支 `test/r-discovery-resource-characterization-20261210` 是另一条 ref，需独立核对。
- 下一道门禁仍是 Robolectric TrackingService 协调器闭环：触发真实 refresh/reconcile、验证旧 Socket/Lease 撤销、新 Listener 发布、Dispatch 可发包及 Outbox 原收件人自动恢复；同时补事件乱序、bind 失败、Service destroy 竞态。真机复测暂停，生产分支保持不变。

### 9.8 CI 首轮失败、修正与复验（2026-12-10）

- Run #3031 / `48540660559` 在非 Android 检查中通过，但 Android 单元测试编译失败；编译器明确指出新增测试有两处调用遗漏 `LanDispatchGate` 参数。这是测试源码问题，不能归因于生产代码。
- 已修正两处调用，并将延迟旧 Owner 的撤销操作放入 Path Write Gate；修复提交 `783add6fbdec8e3d1de794e34396137a317fb95c`。
- Run #3032 / `48541063139` 已触发，非 Android job 均通过，Android `build` job 仍在执行；最终结果未取得，不能记为通过。
- 本次过程证明新增测试能被正式 Android 单元测试编译链执行，并在第一轮捕获了测试自身的编译错误。待 #3032 完成后仍需确认测试运行结果，不仅是编译结果。


### 9.9 TrackingService 主 Listener receive-loop 交接测试（候选批次）

- TrackingService.createPrimaryListenerSocket() 是窄范围构造 seam；默认实现保持真实 new DatagramSocket(null)。测试仅替换 Socket 对象，不替换 Path Plan 协调、Listener Instance admission、Path Write Gate、Owner/Runtime Lease 注册、Dispatch Context 捕获或 receive-loop finally。
- 新增 snapshotOnlyRefreshRunsRealPrimaryListenerHandoff：Robolectric 启动真实 TrackingService；初始 Snapshot 启动第一条主 Listener 并发布 Lease；更新同一 Path Identity 的地址 Snapshot 后，旧 Socket 被关闭，receive-loop finally 自动重启 Listener；新 Socket 与新 Snapshot Lease 发布，旧 Lease 消失，Path Generation 不变。
- 该测试比此前仅手工构造 Instance/Socket/Lease 的服务测试更接近生产执行链，准确标记为 ROBOLECTRIC_SERVICE_INTEGRATION。它仍未证明 Android OS Network binding、Outbox SQLite 固定收件人恢复或真机及时性。
- 下一道门禁：在此可控接收循环基础上，加入真实 SQLite Outbox 消息与发送执行器，验证 Listener ready 触发恢复后仍只投递创建时固定的收件人；再补 bind 失败与连续 Snapshot 事件交错。

### 9.10 Listener-ready → Outbox SQLite 恢复事件（候选批次）

- 生产 Listener 在精确 ingress Lease/Dispatch Context 建立后，通过 listener-outbox-recovery 一次性任务调用 retryPendingLanChatMessages(true)。该 recovery event 会在发送执行器中调用 resumeExhaustedRetriesForRecoveryEvent()，再从 SQLite loadPending() 获取固定目标消息。
- 新增 listenerReadyRecoveryReopensOnlyOriginalFixedOutboxRecipients：固定目标消息先达到每目标最大尝试数并进入暂停状态；真实 TrackingService Listener 启动并完成 Snapshot-only handoff 后，Listener-ready callback 使消息重新进入 pending；验证唯一原始目标保留且没有晚加入 Peer。
- 此测试证明服务事件到 SQLite 恢复资格的闭环，不证明实际网络送达/ACK。下一层需要在受控 UDP 接收端验证 chat.message TX、接收端持久化和 chat.ack TX/RX/SQLite ACK 落账。
- 风险边界：waiting_peers 不在 loadPending() 和全局恢复重开范围内；已过期且无固定目标的发现窗口保持终态。不要为了通过此测试放宽 WINDOW。若要满足“窗口结束后无目标消息仍可送达”，须另行评审新的准入语义与用户确认。


### 9.11 双服务消息/ACK/SQLite 与旧路径 ACK 隔离（Run #3046–#3050）

- `chatMessageLostAckSurvivesServiceRestartAndRemainsIdempotent`：Robolectric TrackingService 实际 UDP Listener 接收 authenticated `chat.message`；接收端 SQLite 先落 Inbox 后回 ACK。模拟 ACK 丢失并重建 Service，重发相同 `message_id`，SQLite 复合唯一键保证只有一条 Inbox 记录，接收端再次回 ACK。
- `twoServiceEndpointsCompleteChatMessageAckOverRealUdpAndIndependentSqlite`：两个独立 TrackingService、两个独立 SQLite 文件、两组 Path Lifecycle/Owner/Lease/Dispatch Context，使用真实 loopback UDP Socket。生产 packet builder 生成 A→B 消息；B 的生产接收 handler 持久化后回 `chat.ack`；A 的生产 handler 将 ACK 写回自己的固定 Outbox target。第一次 ACK 丢弃后，A 重发同一 ID，B 不重复插入但再次 ACK，A 最终将原目标标记 acked。
- `delayedAckFromRetiredPathCannotConfirmFixedOutboxTarget`：先由真实 UDP Socket 收到 ACK 数据报，再撤销旧 Owner/Lease 并使 Dispatch Context stale，延迟执行处理；stale Context 无法捕获 `LanChatAckIngressReceipt`，处理完成后 Outbox target 仍保持 `TARGET_ATTEMPT_RESERVED`，未被误确认。
- Run #3046（48612591053）8/8 成功；Run #3050（48615234206）8/8 成功。#3047/#3048 测试编译问题、#3049 状态预期错误均已在候选测试代码修正；#3050 的 Android Unit Tests、Debug APK、Slim Release APK 均通过。
- 证据等级为 `ROBOLECTRIC_SERVICE_INTEGRATION + REAL_LOOPBACK_UDP + TWO_INDEPENDENT_SQLITE_STORES`。该证据覆盖服务协议处理与 SQLite 闭环，不等同于 Android OS Network.bindSocket 或真机网络切换。当前双服务测试仍通过 Store 前置 attempt/endpoint evidence，尚未把生产 Outbox 发送调度器与 Path refresh/Listener-ready recovery 一起纳入同一端到端用例。
- 真机验收继续暂停。下一阶段必须补生产 Outbox 发送调度器实际发包、Path refresh 后自动恢复、旧 Endpoint 淘汰、新 Path 及时接管，以及三设备 STA/AP/VPN 网络矩阵；不得放宽 stale gate 或 WINDOW 语义。

 
### 9.12 第二阶段崩溃窗口与生产 Outbox retry executor（2026-12-11）

- Run #3066 / ID `48684502714`，HEAD `d332962855295a992956b77ac1aee3a11f917a30`，8/8 Jobs success；Android Unit Tests/APK、Python、Windows Socket Binding、Linux/Windows Rescue2 与三节点模拟器全部通过。
- `senderRestartAfterAckLedgerFailureReplaysAckWithoutDuplicateInbox` 以 SQLite Trigger 注入 ACK ledger update abort，验证发送端 Service 重建后重开同一持久库、重发同一 message_id，接收端不重复插入 Inbox 并重发 ACK，发送端最终才确认固定目标。
- `inboxProjectionCommitBeforeDisplayedMarkerSurvivesRestartIdempotently` 注入 displayed marker 更新失败，验证历史与稳定 ID 已先提交；Service 重建后重放投影不会重复显示，SQLite marker 最终提交。
- `productionOutboxRetryExecutorSendsToVerifiedPeerAndPersistsRealAck` 调用真实生产 `retryPendingLanChatMessages(true)`，覆盖 attempt、认证 packet、已验证 Route、Gate UDP dispatch、Endpoint 证据及 ACK grace；两个 Service/独立 SQLite/真实 loopback UDP 完成消息、Inbox 持久化、ACK 和固定 Outbox target 落账。Peer Route/Lease 在测试前置建立，故不等于 OS Network binding。
- ZIP Artifact `16473659384` 838,300 bytes，SHA-256 `bc1530b90d35bcb5ce2ac105cc89f0e1e3af1ae17a1c9c115c61b223149a6f1c`；Diagnostic APK 503,499 bytes SHA-256 `60ab1d49cd69695f3a2c49468bf0631a172f016aeb241b2c7d7f66bfaf51e246`；Slim unsigned APK 342,047 bytes SHA-256 `c2a47603e773357bd414e76f58b0d8ebb3da77c2d8f5d75e2f04c7c972a085dd`。
- **重要修订此前缺口状态：**生产 Outbox retry executor 的实际 UDP/ACK 闭环已补测；此前“未覆盖生产发送调度器”的记录由本节更新。但 Path refresh → Listener-ready → Outbox恢复 → retry executor → 对端 ACK 仍分散在不同测试中，尚未成为一个连续端到端测试。
- 不变约束：R-08 WINDOW、收件人快照、ACK 准入、旧 Path stale gate、重试常量均未放宽。真机 STA/AP/VPN/OEM callback、Android Network.bindSocket、T_recover 和 idle resource 仍 OPEN。
- PR #9：open、未合并、mergeable=false；base `test/primary-snapshot-base-20261210`，head `fix/primary-snapshot-dispatch-20261210`，53 commits ahead / 0 behind。生产分支 HEAD `3f48995e857212dd42b94063f9e2e398511f8161` 不变。候选 workflow Blob SHA `1d7fefefa077ee201bf28986fcace5c017e4627d`，生产 workflow Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`，差异仅按已核实的候选分支 CI 触发入口记录，不宣称两者完全一致。
