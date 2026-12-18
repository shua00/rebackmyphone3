# TS-NET-01：LAN P2P 统一网络控制面专项实施计划

> 文档类型：专项实施计划 / 执行基线。  
> 专题等级：P0。  
> 当前状态：**AUDITING / IN_PROGRESS / NOT PASSED / NOT EXIT（阶段 0 完整只读架构审计进行中；尚未达到退出门槛）。**  
> 权威状态入口：`docs/GOVERNANCE_MASTER.md`。  
> 项目级架构原则：`docs/UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md`。  
> 本文负责固定本专题的架构决策、阶段顺序、交付门槛和中断接续规则；不另建全局状态中心。

## 0. 专题目标与问题定义

本专题不是 `TrackingService.java` 单文件修补，也不是简单把现有方法拆成多个 Manager。目标是为 LAN P2P 建立一套统一、低资源、事件驱动、可扩展的网络控制面，使 Android 当前网络形态和未来适配器遵循同一套路径语义、状态生命周期和资源协调规则。

需要解决的核心问题：

1. 网络事实分散在多个 Callback、Receiver、接口枚举和刷新方法中，事件来源与资源操作之间缺少统一状态边界。
2. 网络变化、路径变化、Peer 可达性变化和 Socket/Listener 资源变化容易被混为一谈，导致无关资源被重启或旧任务污染新资源。
3. 多个调用入口可直接触发 Listener/Socket 的创建、撤销和重试，控制权分散，容易出现竞态与补丁叠加。
4. 退避有时承担了本应由网络事件和状态协调解决的恢复职责。
5. Android STA、SoftAP、VPN、蜂窝、Python/Linux 网卡等平台差异尚未完全通过统一契约隔离。
6. 未来 USB、Ethernet、便携路由器、Guest、多子网、IPv6、Wi-Fi Direct 等接入不能继续依赖向核心添加网络类型特判。

最终应实现：

**平台适配器报告网络事实 → 统一状态模型维护路径事实 → 单一协调器计算期望路径 → Reconciler 使实际资源收敛 → Peer × Path 路由登记认证可达性 → Chat/Transfer 等数据面按各自策略使用路径。**

本文件是生产分支唯一权威的 TS-NET-01 专项计划；阶段审计结论、架构决策和状态以本文件及生产 GOVERNANCE_MASTER/治理事件日志为准。代码审计与隔离验证可在隔离分支执行；任何生产运行时代码同步均须另行授权。


## 0.1 当前审计状态与证据索引（2026-12-08）

### 分支与证据身份（2026-12-08 盘点快照）

- **生产权威分支：** `shua00/rebackmyphone3` / `feature/lan-p2p-v2-only`，本轮文档整理前盘点起点 HEAD `0c4de89afa20662c7231c425ff1851a43cd9b94d`；后续仅有文档治理提交，恢复时必须重新查询实时 HEAD。
- **生产仓库 P0 候选分支：** `fix/p0-ts-net-01-primary-ingress-lease-20261203`，当前盘点 HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`。它属于生产仓库，不是测试仓库隔离分支；当前 Push Run `47493794802` 为 failure，失败日志涉及测试时间替身缺少 `strftime`。该分支未通过本轮验收，不得据此同步或宣称修复完成。
- **测试仓库隔离分支：** `shua00/rebackmyphone3test` / `test/ts-net-01-p0-ingress-lease-20261205`，本轮文档整理前盘点起点 HEAD `c3c9f546c7cddf1d66b3e5f763190c9cd676f0b9`；后续仅有文档治理提交。
- **Python P0 Harness 代码提交：** `07aadce80e2657de1951daeb0d9ff54adaff57b6`；Run [47982911095](https://github.com/shua00/rebackmyphone3test/actions/runs/47982911095)，7 Jobs success，Android Build skipped（路径过滤）。盘点快照时分支 HEAD 为 `c3c9f546c7cddf1d66b3e5f763190c9cd676f0b9`，此后又有文档治理提交；该 SHA 不是 Harness 代码 CI 的 head，也不是当前实时分支 HEAD，恢复时必须重新查询。
- **固定生产 Baseline：** `1570d632f6be86a7895ad95b401b49706b90c13e`，只用于本 Harness 的精确源码对照，不是当前生产权威 HEAD。快照固定 chat.py、rescue2.py、server2.py 及其传递依赖 `lan_p2p_core.py`、`lan_p2p_network_paths.py` 的 Git Blob SHA。
- **本批动态证据：** 同一组真实子进程、UDP Socket、SQLite 临时库和 loopback receiver 场景分别运行固定 Baseline 与 Candidate，覆盖 P0-1/1b/1c、P0-2、P0-3、P0-4、P0-5。P0-4 只证明旧任务尝试使用旧 Socket 发送 ACK，不证明 ACK 成功送达；P0-5 只证明 Worker 启动调用完成前 Socket 已发布且可发送，不外推为启动异常后整个 backoff 都保持发布。
- **证据边界：** 这是隔离 CI 中固定生产源码快照的服务级 loopback/SQLite 证据；不等于当前生产 HEAD 全量回归、物理 LAN、多网卡、Android OEM、Armbian systemd 或真机验收。生产运行时代码未同步。
- **当前工作顺序（2026-12-08 文档治理快照）：** P0–P3 双仓库权威边界、隔离证据登记和分支关系盘点已完成；P4 专题文档状态/引用审计正在分批进行，已登记 DOC-001 至 DOC-012，并按证据修正历史快照与镜像差异；DOC-005 的 574 项 checkbox 仍待逐条核验。TS-NET-01 Python P0 Harness 的 §0.1/§0.40.34、Python 报告 §1/§14、测试证据登记册和 GOV-2026-12-08-005 已完成初步交叉核对；下一步继续审阅本计划剩余章节、Python 报告剩余风险，再逐条核实六条 Stage 0 审计线的证据和缺口。当前生产/测试分支 HEAD 以 GitHub 实时查询为准；本节仅记录 2026-12-08 盘点起点。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；退出后必须先做 Framework Design Freeze。

### 历史快照（2026-12-04；以下内容保留当时审计事实，不代表当前分支 HEAD）

### 首轮已确认事实（阶段 0 尚未完成）

**Android 网络感知基础：**

- 已有 default NetworkCallback、独立 all-Wi-Fi NetworkCallback、热点/Tethering 广播 Receiver、Service startup 初始快照、发送路径校验触发刷新、用户手动刷新及 Listener 失败/恢复事件。
- Android 7.0+ 使用 `registerDefaultNetworkCallback`；API 21–23 使用带 `NET_CAPABILITY_INTERNET` 的 NetworkRequest 作为默认网络观察兼容路径。另一个 Wi-Fi NetworkRequest 不要求 INTERNET capability，因此 Wi-Fi 无互联网仍有独立 Wi-Fi 观察入口。
- `maintenanceExecutor` 是单线程、有界队列（8）的维护执行器；目前只有 `peer-route-refresh`、`wifi-lan-refresh`、`network-refresh` 三类任务按类别合并。它不是唯一 Network State Coordinator：其他任务仍可直接排队调用刷新/资源方法，启动路径也有直接调用。

**Android 已有路径与资源生命周期能力：**

- 已有不可变 `LanNetworkPath`、`LanPathIdentity`、`LanPathVersion`、`LanPathLifecycle`、`LanPathGenerationRegistry`、`LanPathResourceOwner`、`LanDispatchGate`、`LanChatListenerRuntime`、`LanChatPathRegistry` 和 `LanAdaptiveRouteSelector`。
- 已具备 Service Epoch、Path Identity/Generation、具体 Resource Owner、Lease/Gate、Peer × Path RouteBinding 等局部生命周期和授权隔离基础；这些成果必须保留。
- 这些组件尚未组成覆盖所有网络事件和 Chat/Transfer 资源的唯一状态协调/Desired-Actual Reconciliation 闭环。

**重复观察与分散资源控制：**

- `refreshWifiLanTransport()` 依次触发 Chat Path Plan、Transfer TCP/Pairing/Discovery 刷新和 Wi-Fi fingerprint 更新。
- `refreshLanChatListenerPathPlan()` 获取 `currentLanTransferPathSet()`，并另行调用 `selectWifiLanNetwork()`。
- `refreshLanTransferTcpListener()` 又分别调用 Pairing Host、Discovery，并自行获取路径集；Pairing Host、Discovery 各自也会获取路径集。
- `currentLanTransferPathSet()` 遍历 `getAllNetworks()`、Capabilities、LinkProperties，再调用 `enumerateUnrepresentedLanCandidates()`；后者再次枚举 Network/Capabilities/LinkProperties 和本地 NetworkInterface。一次网络事件可导致多轮完整观察，尚待对各调用路径做精确计数。
- Chat Primary、Secondary Listener 与 Transfer TCP、Pairing Host、Discovery 已有独立资源对象和 Owner/Lease 管理，但刷新入口和 Desired 集合仍分散在 TrackingService 多个方法中。

**AP 身份与接收：**

- `WIFI_AP_STATE_CHANGED` / `TETHER_STATE_CHANGED` Receiver 当前只触发刷新，不解析或发布 AP interface identity/state evidence。
- `LOCAL_INTERFACE_CANDIDATE` 由活动、非 loopback 的 site-local IPv4 接口枚举得到；再排除已由 ConnectivityManager 表示的 Cellular/VPN 接口。它仍是候选接口，不是 Wi-Fi AP / tethering role 的证明。
- `BROADCAST_INGRESS` Policy/Role 和 wildcard Socket Binder 已存在，但 TrackingService 尚未将其接入 Listener Reconciliation；当前候选路径的接收仍使用精确本地地址绑定，真实 AP 广播投递尚未证明。

**Python / Rescue2 / Server2：**

- `lan_p2p_network_paths.py` 提供可选 psutil 的 IPv4 活动接口快照（接口名、地址、前缀、显式广播地址）；`lan_p2p_socket_binding.py` 提供 Linux SO_BINDTODEVICE / Windows IP_UNICAST_IF 与源地址绑定。它们是局部采集/绑定工具，不是事件驱动状态管理器。
- `chat.py`、`rescue2.py`、`server2.py` 的 UDP Listener 均采用 wildcard bind，并在 bind/receive 错误后固定 sleep 再重建；尚未发现接口变化订阅、Path Generation、资源 Owner 或 Desired/Actual Reconciliation。
- Python Outbox 恢复 Worker 的定时等待/到期扫描属于消息可靠投递机制，不等同网络状态感知；Rescue2 手动 LAN 扫描/周期探测属于用户触发工具；Server2 每 5 分钟 offline detector 属于设备上报失联业务检测，不得误计为网络接口感知。
- Python 当前缺少与 Android 一致的路径身份、网络能力、Peer × Path Route 生命周期和平台事件适配契约。

### 阶段 0 尚未完成的审计项

1. 完整列出 TrackingService 所有网络状态写入点、资源创建/撤销副作用和直接调用来源，形成可核对的调用图。
2. 补齐 Transfer TCP、Pairing Host、Discovery 的线程/Socket/Owner/Lease 创建、启动、失败、关闭顺序与并发边界。
3. 完成 Peer Route 注册、刷新、过期、失效、认证上下文与路径 generation 的状态流审计。
4. 对 Android Listener Retry、Secondary Retry、Outbox/ACK、Pairing COMMIT、HTTP report retry、Service self-heal 分别归类，核实取消/替换/代际保护。
5. 完成 API 21–22、API 23+、无互联网 Wi-Fi、VPN/蜂窝并存和 Android 12+ AP 事件可见性边界审计。
6. 补齐 Python 三个进程的线程、Socket、接口快照、恢复重试和用户扫描生命周期；区分后台轮询与业务维护定时器。
7. 形成事实/推断/未知清单、风险等级、证据位置、生产与隔离差异，以及最小侵入迁移映射。

**当前结论仅为首轮审计结论：项目已有相当数量的网络感知、路径代际和资源生命周期基础；主要缺口是观察事实重复采集、控制入口分散、跨模块缺少唯一状态协调，以及 Python 侧缺少对应生命周期模型。阶段 0 未通过前不得修改运行时代码。**


## 0.2 资源生命周期、Peer Route、重试与兼容边界首轮审计（2026-12-04）

### Transfer 资源所有权与生命周期

- 文件传输功能由 `LanTransferFeature` 独立开关控制，默认关闭；未启用时不应常驻创建 Transfer Listener/Discovery。
- 启用后每条有效 Path 可拥有独立的 TCP Listener、Pairing Control Host 和 Discovery Runtime；三者共享同一逻辑 `LanPathVersion` 语义，但各自持有独立 `LanPathResourceOwner`，不共享 Chat Lease 或业务账本。
- `LanTransferTcpListener`：精确本地地址绑定 ServerSocket；一个 Accept Thread；最多 2 个 TCP Worker（SynchronousQueue，无排队堆积）；Owner 撤销后拒绝新会话，close 关闭 ServerSocket/活动 Socket/Worker，支持等待 Worker 终止。
- `LanTransferPairingControlHost`：精确本地地址绑定独立 ServerSocket；独立 Accept Thread；控制 Worker 最多 2 个、队列 8；Host 关闭时先撤销 Owner，再关闭 transport、活动 Socket 和待处理配对会话。
- `LanTransferDiscovery`：每条路径一个 wildcard UDP receive Socket 和一个阻塞接收 Thread；接收候选必须匹配当前路径子网；出站 Beacon 绑定选定路径并通过 Path Owner/Dispatch Gate；路径快照可原位更新。启用 Transfer 时每 15 秒发送一次小型 Beacon 刷新候选租约，这不是接口扫描；默认关闭时不应运行。
- Service teardown 的现有顺序是先关闭 Service Gate 并撤销 Path Owners，再摘除资源映射，Gate/映射锁外关闭 Listener/Host/Discovery；TCP 活动 Worker 未结束时延后关闭共享 Transfer Store。该分层是可保留成果，但资源创建/更新/撤销仍由 TrackingService 多个刷新方法分别编排。

### Peer Route 与认证事实

- Peer Route 不只是一份 peerId→IP 缓存。主要可信路径由 `LanChatPathRegistry` 按 peer × path fingerprint 保存，并绑定具体 UNICAST Listener、Socket、Listener Generation/PathVersion；插入要求当前 ingress Socket 和 Generation 精确匹配。
- 收到 `peer.ack` 后，控制执行器先检查原 ingress Context，持久化 Peer/Endpoint/Path Generation/Service Instance，再次检查 Context，写入 Path Registry，执行 DB Registry-admitted CAS，最后再更新 peer-wide compatibility cache 并唤醒对应 peer 的待投递工作。旧 ingress 在队列等待或 SQLite 写入期间失效时，不应升级为当前可信 Route。
- Path Registry 的 Route Lease 为 120 秒，使用 elapsed realtime；持久化 Peer Directory/SQLite 路由记录另存 Path Fingerprint、Path Generation、Service Instance 和过期时间。peer-wide `verifiedChatPeers` / `verifiedChatPeerSeen` 是兼容/快速提示缓存，不是多路径发送授权本身。
- 发送侧优先使用 `LanAdaptiveRouteSelector`：单 UNICAST Listener 走 O(1) peer+path 查询；多 Listener 才枚举 Fresh RouteBindings；发送边界再次检查 binding 是否仍 current。持久化旧 Endpoint 只能在严格单路径、当前 Path Generation、同子网条件下作为兼容回退，不能作为多路径授权。
- Path 变化会清理对应 Route/挑战上下文；默认网络代际变化与真实 Wi-Fi LAN Fingerprint 变化分开处理，避免仅因蜂窝默认路由切换就无差别撤销仍可达的 Wi-Fi LAN Peer。
- 尚需继续核对：所有 Route 写入/删除/过期入口是否都与 Path Generation 一致；旧兼容缓存是否存在绕过 Path Registry 的发送调用；Route Registry 与 SQLite 双层状态的恢复/清理是否完全幂等。

### 重试、定时任务与网络观察的边界

| 机制 | 当前代码事实 | 归属与审计结论 |
|---|---|---|
| Primary Chat Listener Retry | 单一可替换 Handler Runnable；新 Listener 启动时取消旧任务，安排时检查没有活动 Listener，回调按对象身份复核；失败退避基数 5 秒，失败后序列为 15/45/135/300 秒，上限 5 分钟 | 底层 Socket/Listener 真实失败恢复；不是网络扫描。网络代际交接立即 handoff，不进入失败退避 |
| Secondary Listener Retry | 按路径 fingerprint 记录失败次数，5/15/45/135/300 秒退避；回调前检查 PathVersion、当前计划和实例不存在 | 路径级资源失败恢复；任务由单线程 ScheduledExecutor 执行，当前先确认代际失效会阻止旧任务副作用；任务级取消/同路径去重和延迟队列增长仍需进一步审计 |
| Pairing Confirmation Retry | Handler 约 1 秒后重试会话状态/确认 | 配对协议状态机重试，不归网络感知控制面 |
| Pairing COMMIT Retry | 每个 commitId 有在途去重；约 5 秒重试，直至成功或持久化 PendingCommit 过期；每次重试重新获取完整 Transfer PathSet 并查 Peer Directory | 配对协议恢复；但每轮重试重复采集网络路径，是待评估的跨层重复观察点，应改为消费统一快照并在路径变化事件时更新 |
| Chat Outbox Retry | `LanChatRetryPolicy` 管理发现窗口、目标级尝试预算和退避；Peer 验证成功、网络恢复、ACK/存储事件触发相应工作 | 消息级可靠投递；不得并入网络重试或因网络状态重建而重置目标预算 |
| Transfer Discovery Beacon | 功能开启时每条 Discovery Path 每 15 秒发送小 Beacon；功能默认关闭 | 候选租约刷新，不是接口扫描；必须纳入启用状态下资源/流量预算 |
| Python Outbox Recovery Worker | chat.py、rescue2.py、server2.py 均使用 `Event.wait(1.0)`，随后查询 `list_due_outgoing_peers`；无待处理目标时也会每秒醒来检查 | 协议级到期扫描，不是网络接口感知；但属于明确的周期唤醒/数据库轮询，可能与项目“无 Outbox 自轮询”原则冲突，列为独立低资源审计项，不应交给 Network Coordinator 代管 |
| Python UDP Listener Retry | 三端 wildcard bind/recv 错误后固定 sleep（端口冲突通常 10 秒，其他错误 5 秒）再重绑 | 资源失败恢复；缺少平台接口事件订阅和 Path Generation，因此无法在网络路径变化时按路径精确重建 |
| Rescue2 / Server2 周期工作 | Rescue2 全网段/ARP 扫描和 periodic_probe 是用户显式菜单操作；Server2 offline_detector 每 300 秒检查设备上报时间 | 业务扫描/设备失联告警，不是 LAN 接口感知；不得把它们计入统一网络事件驱动能力 |

### Network Snapshot 与 API 兼容边界

- `buildNetworkSnapshot()` 是轻量“当前默认网络”业务快照，记录默认 Network 的 transport、IP、prefix、interface、gateway、Internet/Validated 和 network_generation；它不是完整多网络 LAN Path Snapshot，也不应作为 Chat/Transfer 全路径事实来源。
- `currentLanTransferPathSet()` 是更完整的 LAN Path 采集入口，但当前 Chat、Transfer 子系统会分别调用它或 `selectWifiLanNetwork()`，没有共享一次观察结果。
- `buildNetworkSnapshot()` 在 `NetworkCapabilities` 同时出现 Wi-Fi/VPN transport 时先检查 Wi-Fi，存在将 VPN-underlying capability 组合显示为 WIFI 的潜在分类歧义；LAN Path Selector 则明确拒绝 VPN transport。需用 Android 实际 capabilities 和 VPN 真机矩阵确认，不能仅凭静态分支宣布已发生现场误判。
- API 21–22 不支持本项目采用的 Network-bound Socket 路径；现代 `LanTransferPathSet` / Transfer listener 仅 API 23+ 可用。Chat 保留 legacy path-less Primary Listener fallback：可在旧系统维持兼容收发，但该 Listener 不持有完整 PathVersion/ResourceOwner/Lease，不能获得现代版本化 Dispatch Context 的同等保护。
- API 21–23 的 default-route 观察使用带 `NET_CAPABILITY_INTERNET` 的 NetworkRequest；另一个 all-Wi-Fi NetworkRequest 不要求 INTERNET capability，因此无互联网 Wi-Fi 仍有独立 Wi-Fi 事件入口。API 24+ 使用 default NetworkCallback。真实 API 21/22 设备与无互联网 Wi-Fi行为仍需测试。

### 本轮审计结论

1. Android 的局部事件驱动、路径代际、资源 Owner、Peer × Path RouteBinding 已达到较完整的基础设施阶段；不能称为“没有网络感知”或“完全轮询式”。
2. 但完整控制闭环仍缺：一次事件只采集一次完整不可变快照；唯一串行状态写入者；Chat/Transfer 统一 Desired Path Set 与 Actual Resource Set；所有资源副作用都由统一 reconciliation 驱动。
3. Transfer 已有独立 Owner 和有界 worker；Pairing/Discovery 的生命周期不能与 Chat 合并，但它们应消费同一 Path Snapshot/Version。
4. Python 目前有本地接口快照/绑定原语和业务级 Peer HELLO/Outbox，却没有平台网络事件适配、统一路径生命周期和 Listener 资源 reconciliation；三个进程的 1 秒 Outbox 到期轮询是另一个低资源问题。
5. 阶段 0 仍未完成；当前只是首轮资源/路由/重试盘点，尚未完成所有写入点与副作用的全调用图、测试证据核对和最终风险排序。


## 0.3 网络事件合并、队列背压与重复观察审计（2026-12-04）

### 维护执行器不是统一协调器

- `maintenanceExecutor` 为单线程、有界队列（容量 8，AbortPolicy），可以串行执行被提交的维护任务；它本身不拥有唯一 Network State，也不统一计算 Desired/Actual Resource Set。
- 当前只有 `peer-route-refresh`、`wifi-lan-refresh`、`network-refresh` 三个 taskName 进入 `executeCoalescedMaintenance()`。同一类任务运行期间到达的多次事件最多合并为一次额外快照重算，避免无限堆积。
- Hotspot/Tether Receiver 使用 `hotspot-path-refresh`，不在上述三类合并名单中；启动、用户刷新、部分 transfer/maintenance 入口也使用独立 taskName。因此网络事件合并并不统一。
- 队列满时采用 AbortPolicy。普通 `executeMaintenance()` 记录拒绝日志后返回；`executeCoalescedMaintenance()` 将状态复位后也返回，没有独立持久化 pending marker 或 guaranteed replay。它依赖后续系统回调/用户动作再次触发，队列饱和时存在事件最终未被处理的风险，需要确定性队列饱和测试。
- `registerNetworkCallback()` 成对注册 default 与 all-Wi-Fi observer，但当前生产代码未在注册完成后与 Service Destroy 使用同一注册锁做最终状态复查/补偿注销。既有风险台账 TS-LC-01 已记录该 NetworkCallback 注册与 onDestroy 交错风险；本专项必须把它纳入统一适配器生命周期审计，而不能只修 Listener。

### 一次 Wi-Fi 事件的重复采集路径

在 Transfer 功能启用时，当前典型链路为：

1. `refreshWifiLanTransport()` 调用 Chat Path Plan。
2. `refreshLanChatListenerPathPlan()` 调用 `currentLanTransferPathSet()`，随后另行调用 `selectWifiLanNetwork()` 选主 Wi-Fi。
3. 同一个 `refreshWifiLanTransport()` 再调用 `refreshLanTransferTcpListener()`。
4. Transfer TCP refresh 依次刷新 Pairing Host、Discovery、TCP Listener；这三个资源刷新各自可重新获取 `currentLanTransferPathSet()`。
5. 最后 `buildWifiLanFingerprint()` 再调用 `selectWifiLanNetwork()`。
6. Transfer TCP refresh 还会先无条件执行 `logLocalLanInterfaceCandidates()`，即使 Transfer 功能关闭也会枚举一次本地 NetworkInterface 并输出候选诊断。

因此一次 Wi-Fi 回调不只是“刷新一次路径”：Transfer 开启时存在多次 ConnectivityManager 全量枚举、LinkProperties 读取和本地 NetworkInterface 枚举；Transfer 关闭时仍保留 Chat PathSet/主 Wi-Fi/fingerprint 多次读取，以及一次无条件接口候选诊断枚举。精确调用次数会受路径数、方法早退和 API 版本影响，阶段0需以可注入计数器/静态调用图给出分场景上界。

### 与项目级低资源/事件驱动原则的对照

- 设计文档要求单路径快路径不增加周期扫描、无效探测或每包枚举；当前普通单路径没有额外 Chat Secondary Listener，但网络变化事件仍存在重复完整观察，属于控制面刷新成本，不应误报为后台周期扫描。
- Transfer Discovery 的 15 秒 Beacon 仅在用户开启默认关闭的文件传输功能时运行，属于候选租约刷新；必须在资源预算中单独测量，不能算作通用网络感知轮询。
- Python 三端 Outbox Worker 每秒到期查询不是网络接口扫描，却与“Outbox 是可靠投递账本，不是网络探测器；无伙伴时等待事件”的项目原则存在张力。应作为 Python 协议调度的独立治理项，不能为统一网络控制面而把消息级重试吞并。

### 当前风险判断

- **高优先级架构缺口：** 事件入口已存在但没有单一、可恢复的网络状态协调；不同 taskName 仍各自拥有刷新/资源副作用。
- **性能/一致性风险：** 同一事件多次读取可能在网络快速切换期间得到不同快照，造成同一批 Chat/Transfer 资源不是基于同一网络事实决策；重复枚举也增加事件风暴时 CPU/系统 IPC。
- **可靠性风险：** 有界维护队列拒绝后没有保证重放；热点广播任务未按事件类别合并；NetworkCallback 注册/销毁交错尚未闭合。
- **资源风险：** Transfer 关闭时仍执行候选接口诊断枚举；Python Outbox worker 每秒唤醒属于独立的后台轮询成本。
- 这些均是静态审计发现/风险判断，不等同于已在真机上复现的故障；必须通过计数测试、队列饱和注入和 Android 生命周期测试补齐证据。


## 0.4 生产分支与隔离候选代码差异（2026-12-04）

### 已共享、已存在于生产的基础能力

以下核心文件在生产 HEAD `fd7161b8c3f1d1deebbf1c7b686a45d915db005b` 与隔离审计基线 `3f94cfb810fa0247d84251bba218ea45ee7a3d86` 内容完全一致：

- `LanPathLifecycle.java`
- `LanPathIdentity.java`
- `LanPathResourceOwner.java`
- `LanChatPathRegistry.java`
- `LanChatListenerRuntime.java`
- `LanNetworkPath.java`
- `LanTransferDiscovery.java`
- `LanTransferTcpListener.java`
- `LanTransferPairingControlHost.java`

因此生产分支已经具备 Path Identity/Generation、Owner、Chat Route Registry/Runtime、Transfer 独立资源生命周期等重要基础；不能将这些能力误称为“只在隔离分支存在”。

### 隔离候选相对生产的关键代码差异

GitHub 比较 `fd7161b8...` → `3f94cfb8...`：隔离候选领先 39 个提交，生产独有 1 个提交；生产独有提交只修改治理文档。代码差异集中在：

- 新增 `LanChatListenerPathAdmissionPolicy.java` 及单元测试：要求 Path Plan Ready；现代路径必须有明确有效的 Primary/Fingerprint；只有经独立验证的 API 21–22 Legacy Wi-Fi 才允许 path-less fallback。
- `TrackingService.java`：增加唯一可替换 Primary Listener Retry Runnable、启动时取消旧 retry、Service Destroy 取消 retry；增加 Path Plan/Legacy Wi-Fi admission 检查；路径退休时先发布 Listener handoff generation，再撤销旧 Owner/Lease，避免 receive-loop finally 将计划内路径退休误判为普通失败；并完善 path-less Listener 在完整 Path Plan 恢复后的升级处理。
- `LanTransferPathSet.java`：当已有有效 Android Wi-Fi Network Path 时，额外 unrepresented local candidates 多于一个只拒绝歧义候选，不再让候选歧义把已验证 STA Path 一并丢弃；若没有任何已验证 Network Path，多个候选仍 fail-closed。
- `TrackingService.java` 仍保留与生产相同的 `registerNetworkCallback()`、`currentLanTransferPathSet()`、`refreshLanTransferTcpListener()`、`refreshPeerRoutesForNetworkChange()` 主体；因此候选 P0 Listener 修复没有解决本专项发现的统一观察/重复快照/单一协调缺口。

### 对生产现状的正确表述

- **生产已有：** Android 网络回调与热点 Receiver、路径快照/Path Lifecycle、Generation/Owner/Gate、Peer × Path Route Registry、独立 Chat/Transfer Listener 资源、单路径 O(1) Route Selector、部分事件合并和资源 teardown。
- **生产仍缺：** 候选分支新增的 Primary Listener admission/retry/handoff P0 修复；完整 Network Observation Snapshot；统一单一状态协调者；跨 Chat/Transfer Desired/Actual Resource Reconciliation；AP 真实身份证据与 wildcard ingress 安全接线；Python 对应事件与生命周期模型。
- **隔离候选状态：** 上述 Primary Listener/PathSet 改善已在候选代码中，但不能写成生产已完成；本次专项只读审计的代码基线为 `3f94cfb8`，其后隔离提交只更新文档。
- 后续方案写入生产分支时，必须先明确将“生产已有能力”“隔离候选已实现能力”“本专项未来待实施能力”分开列出，避免重复实现、错误宣称或把候选修复当作生产基线。


## 0.5 状态写入权属、Callback 生命周期与测试证据审计（2026-12-04）

### 现有状态并非完全没有唯一写入者：必须按状态域精确区分

| 状态域 | 当前主要写入者/入口 | 现状判断 |
|---|---|---|
| 完整 LAN Path Snapshot + Path Generation | `refreshLanChatListenerPathPlan()` 在 `lanPathReconcileLock` 与 Path Write Gate 内调用 `LanPathLifecycle.reconcileCompletePlan()`；其余模块通过 `versionFor()/isCurrent()` 读取 | 这是一个已经相对集中的逻辑路径状态写入点，应保留为统一模型迁移基础；它目前只拥有 Path Plan，不拥有完整平台观察状态或全部资源期望集 |
| Path Generation tombstone | `LanPathGenerationRegistry` 由 `LanPathLifecycle` 持有；移除身份时 advance/retire，重现时取已推进的 generation | 有明确单一所有权；每 Service Epoch 最多保留 1024 个身份（含 tombstone），超过后新身份 fail-closed。该硬上限有界防泄漏，但长期高频切换/大量 Network Identity 可能耗尽，需在长期 soak 测试中验证实际增长速率与恢复策略 |
| 首选 Wi-Fi Network / fingerprint | `registerNetworkCallback()` 初始化；`refreshWifiLanTransport()` 比较和更新 fingerprint，并与主 Listener 交接 | 与 Path Snapshot 分开维护，且有多次系统读取；应在统一 Observation Snapshot 中形成同一 revision 的投影，避免交叉时间点 |
| 默认网络代际 | `registerNetworkCallback()` 初始化 `lastPeerRouteGeneration`；`refreshPeerRoutesForNetworkChange()` 更新 | 仅代表默认网络变化，不等同 LAN Path Generation；API 23+ 默认网络切换不应自动撤销仍有效的 Wi-Fi LAN Peer |
| Chat Listener Lease/Instance | `LanChatListenerRuntime` / `LanChatPathRegistry` 有独立同步索引；Primary 与 Secondary 的启动、撤销、finally 和 Service teardown 分别发布/移除 | 底层注册具备 compare-and-remove 和对象身份保护，但生命周期动作仍分散在 TrackingService 多个入口 |
| Transfer TCP / Pairing / Discovery | `lanTransferTcpListeners`、`lanTransferPairingControlHosts`、`lanTransferDiscoveries` 各自 Map 与刷新/停止方法；Owner 受 Path Gate 保护 | 资源对象有独立所有权；Desired/Actual 资源集没有统一表达，Chat 与 Transfer 的资源差异由多个方法各自计算 |
| Peer × Path Route | `peer.ack` 的已认证处理流程写入 `LanChatPathRegistry`；Listener replacement/retirement、查询过期会删除 | 认证 Route 的写入权属相对明确；过期清理有惰性语义（查询时清理），需要确认长期不活跃 Peer 的 Map 内存上界与主动清理策略 |
| Peer-wide compatibility cache | `peer.ack` 成功提交后更新；网络路径变化全量失效；发送准备时按 120 秒 seen 时间清理 | 这是兼容提示缓存，不是多路径 Route 授权；目前和 Path Registry/SQLite Route Directory 并存，需防止后续发送入口绕过 Path Registry |

### NetworkCallback 生命周期竞态（生产与候选共同存在）

- 已核对生产 HEAD `fd7161b8...` 与隔离候选代码基线 `3f94cfb8...` 的 `registerNetworkCallback()` 方法完全一致；本轮候选的 Primary Listener 修复并未改变此处。
- 注册入口至少有两个并发来源：Service startup worker（`onCreate` 启动流程）与 `selfHeal()`。后者由维护执行器运行；startup worker 并不使用同一串行器。方法本身没有注册锁，两个调用可能交错读取/写入两个 callback 字段，重复注册、覆盖引用或半成对状态需要通过并发注入验证。
- 成对注册失败有回滚；但注册与 `onDestroy()` 取消没有共同锁/注册状态机。存在销毁先读取字段并注销，注册随后才成功的竞态；此外回调字段不是 volatile，跨线程发布/读取也没有显式 happens-before。
- Callback 对象在注册前已赋给字段；若第二个注册失败，会尝试注销两者并清空字段，但不等待任何已进入的回调任务退出。Callback 本身只应提交带 Service Epoch 的观察事件；事件执行前还必须验证 Epoch/Coordinator 仍有效。
- 修复方向不应是给方法简单加 `synchronized` 后继续扩大副作用：应把注册、成对提交、失败回滚、销毁、重注册纳入一个明确 Observer Registration Owner/状态机；注册操作与外部 ConnectivityManager IPC 的锁边界需避免长时间持锁，并在注册完成后进行 generation/state recheck 和补偿注销。

### 测试证据覆盖与缺口

- 已有较丰富 JVM 单元测试覆盖 Path Generation/Lifecycle、Listener Runtime、Route Registry、Dispatch Gate、Route Selector、Transfer PathSet、Listener Retry Policy 等纯逻辑组件。
- 当前可见的 LAN/Network 相关测试均位于 `app/src/test/java`；未发现对应的 `app/src/androidTest` 网络观察/真实设备集成测试目录。
- 已有测试覆盖 Path Snapshot-only change 保持 Generation、移除重现推进 Generation、tombstone 1024 上限、旧 Lease 不能移除替代 Lease、旧 Worker 不能清理新 Owner、双路径互不干扰、精确 Peer Route 认证绑定等。
- 当前未见覆盖：NetworkCallback 注册与 onDestroy 并发；startup 与 selfHeal 同时注册；第二个 Callback 注册失败时第一回滚的时序；maintenance 队列容量耗尽后网络事件最终收敛；同一事件多模块网络快照采集次数上界；VPN+Wi-Fi capabilities 组合分类；AP event/interface evidence 绑定；API 21/22 真机 default-route 行为；STA/AP 同端口广播数据报投递。
- 因而既有 CI 全绿只证明已写入的单元测试通过，不等于网络控制面生命周期、Android 系统回调和真实 LAN 拓扑已验收。

### 本轮审计判断

1. 必须避免笼统宣称“项目没有单一写入者”：Path Snapshot/Generation 已有一个相对集中的写入点；缺的是完整 Network Observation State、跨域状态一致性，以及统一 Desired/Actual Resource Reconciliation。
2. Path Generation、Resource Owner、Route Registry 的底层实现有大量值得保留的测试和不变量；下一步应围绕它们建立控制面，不应重写这些基础组件。
3. NetworkCallback 生命周期风险同时影响生产和隔离候选，是网络适配器生命周期 P0 入口；但阶段0仍只记录与设计测试，不做运行时代码修改。
4. 1024 Path Identity tombstone 是显式资源上限，不能简单删除；需要长期运行/路径 churn 测试验证是否会触达上限，并设计可证明安全的 Service Epoch 回收边界。


## 0.6 Python 网络适配器与独立 Transfer Host 生命周期审计（2026-12-04）

### Python 通用接口快照原语

- `lan_p2p_network_paths.py` 使用可选 `psutil` 枚举 up 状态接口的 IPv4 地址、prefix、broadcast，生成不可变 `IPv4InterfacePath`；缺少 psutil 或枚举失败返回空集合。它不主动探测公网、不猜 /24，也不区分 Wi-Fi、Ethernet、USB、VPN、热点角色；没有接口事件订阅、revision、Path Identity/Generation 或变化回调。
- `lan_p2p_socket_binding.py` 提供 fail-closed 显式接口绑定：Linux `SO_BINDTODEVICE`、Windows `IP_UNICAST_IF`，再按需要绑定源地址；不支持的平台、权限失败或接口 index 缺失均报错，不退回仅 source-address/default route。
- 当前 `chat.py`、`rescue2.py`、`server2.py` 主 UDP Listener 均 wildcard bind（0.0.0.0）；三者只在启动/广播发送时枚举 directed broadcast。三个主进程没有调用 `bind_socket_to_path()`，因此该显式绑定原语尚未整合到 Chat/Rescue2/Server2 的主 UDP Listener/发送数据面。
- `chat.py` 与 `rescue2.py` 的广播发送会把多个接口 broadcast address 交给未绑定接口的 UDP Socket；这并不等于每个广播包已绑定到对应接口，实际出接口由 OS 路由选择。需在 Linux/Windows 多网卡实测，不能从地址列表推断接口级投递保证。
- 三个主 UDP Listener 在 socket bind/recv 错误后固定 sleep 重绑：chat.py 区分端口冲突10秒、其他5秒；rescue2.py 当前异常路径10秒；server2.py 端口冲突10秒、其他5秒。它们没有按接口事件/Path Generation 做精确资源重建。

### Python 独立文件传输路径 Runtime（重要例外）

- `lan_p2p_transfer_runtime.py` 已实现独立 `TransferListenerRuntime`：持有 `RLock`、path provider、server factory、当前 path/server 和 closed 状态；只接受唯一匹配的接口/地址，多个候选必须显式选择；相同 path key 保留原 Listener；路径变化先关闭旧 Server 再创建新 Server；无可用路径时 fail-closed 停止；关闭后禁止重启。
- `lan_p2p_transfer_network.py` 的客户端与服务端都可使用 `bind_socket_to_path()` 精确绑定接口；Transfer TCP Server 有独立 Accept Thread、固定最大连接数和有界 Worker。
- 该 Runtime 没有平台网络事件订阅。独立 `lan_p2p_transfer_host.py` 显式启动后默认每3秒调用 `service.refresh()`，重新枚举接口并对比 Path Key；启动失败也按相同间隔重试。此为 opt-in 文件传输主机的周期轮询，不是主 Chat/Rescue2/Server2 的网络感知，也不是系统事件驱动。
- 该 Runtime 的资源生命周期值得保留；但它使用自己的接口路径键与定时刷新，没有与 Android `LanPathVersion/Service Epoch/Owner/Reconciliation` 等价的跨模块共享控制面。

### Python 测试证据

- `tests/test_lan_p2p_network_paths.py` 覆盖多网段接口枚举、过滤无效地址/down interface、无 psutil fail-closed。
- `tests/test_lan_p2p_socket_binding.py` 覆盖 Linux/Windows 绑定选项、权限失败 fail-closed、接口 index、真实 loopback socket 行为。
- `tests/test_lan_p2p_transfer_runtime.py` 覆盖唯一路径选择、相同路径保留、路径变化重绑、无路径停止、失败恢复、close 后禁止重启。
- `tests/test_lan_p2p_transfer_host.py` 明确测试周期 refresh 和启动重试，当前3秒轮询是已实现行为，不是推断。
- 未发现 Python OS netlink/Windows interface notification 的网络事件 Adapter 测试；也未发现 Chat/Rescue2/Server2 主 UDP Listener 按路径绑定和 generation handoff 的集成测试。

### Python 侧结论与迁移边界

1. Python 已有“接口快照 + 显式绑定 + 独立 Transfer Listener Runtime”的局部能力，尤其 Transfer Runtime 有明确 fail-closed 路径资源生命周期；不能称 Python 完全没有路径管理。
2. 这些能力尚未覆盖 Chat/Rescue2/Server2 的主 UDP 数据面，且 Transfer Host 用3秒周期扫描维持路径变化；Python 总体仍未达到统一、事件驱动、低空闲开销的控制面。
3. 后续应抽象共同的 Path Observation/Identity/Version/Resource Owner/Reconcile 契约，再由 Android ConnectivityManager、Linux netlink/路由事件、Windows 网络变化通知等 Adapter 实现；不要把 Android API 或 psutil 直接泄漏到共享核心。
4. P0 先完成事件 Adapter 和统一资源状态语义；Python Transfer Host 的3秒轮询是否保留为低频 fallback，必须通过平台能力与资源测量决定，不能未经测量直接全局替换。


## 0.7 AP 事件证据与 Broadcast Ingress 接线审计（2026-12-04）

### Hotspot/Tether Observer 生命周期

- `registerLanHotspotStateReceiver()` 监听 `WIFI_AP_STATE_CHANGED` 和 `TETHER_STATE_CHANGED`，但 Receiver 不解析 AP state extra、interface name 或 tether active interface；事件只触发一次新的完整 PathSet 枚举。
- 与 NetworkCallback 不同，Receiver 注册完成后先发布 `lanHotspotStateReceiver` 字段，再检查 volatile `serviceDestroyed`；若销毁已经发生则立即 unregister。这关闭了“onDestroy 先看到 null、随后 Receiver 才完成注册”的窄窗口；onDestroy 在字段发布后则可直接看到并注销。该模式可作为 Observer Owner 的参考，但并发重复 Receiver 注册仍需检查。
- AP 事件本身只表示“可能有热点/共享网络变化”，不是 AP 身份证明。启动时热点已开启、OEM 不发广播、接口列表与 AP 状态不同步时，当前代码不能仅凭此 Receiver 建立 AP 身份。

### AP Broadcast Ingress 当前成熟度

- 已有 `LanChatBroadcastIngressPolicy`：只允许 `LOCAL_INTERFACE_CANDIDATE`、有效 IPv4、prefix/broadcast 一致、候选出现在同一完整快照、与其他路径子网不重叠；接收源必须在候选子网内；协议类型只允许 `peer.hello`。
- 已有 `LanSocketBinding.bindDatagramApBroadcastIngressSocket()`，在通过上述策略后才绑定 wildcard UDP Socket；Android Network 路径另有 Network-bound wildcard receive helper。
- 但 policy 仍只证明“一个不重叠的本地接口候选”，不证明该接口是 Wi-Fi SoftAP。没有 AP state/interface identity evidence，也没有把 evidence 绑定到 snapshot fingerprint、Service Epoch、AP event generation 的证据对象。
- 当前 `TrackingService` 未调用 `bindDatagramApBroadcastIngressSocket()`；`BROADCAST_INGRESS` Role/Lease/Runtime 和 `acceptsSource()` helper 已存在，但实际 receive loop 尚未按该 policy 对每个数据报执行源过滤并只允许 peer.hello。因此 wildcard ingress 不能视为已上线功能。
- 已有 Robolectric/JVM 测试验证策略拒绝子网重叠、source subnet、frame type 和 wildcard bind 前置条件；这些测试不验证真实 Android 同端口 unicast + wildcard Socket 共存，也不验证 STA/AP 真实广播数据报投递。

### 本轮判断

1. AP 方案已有安全边界原语和角色化 Lease 基础，但缺“真实 AP 身份证据”和生产 receive-loop 接线两道门槛。
2. 不得通过把所有 `LOCAL_INTERFACE_CANDIDATE` 视为 AP 来启用 wildcard；USB/Ethernet/OEM 私有接口也可能成为候选。
3. 后续应由 SoftAP Adapter 产生可失效的 AP evidence，并与同一不可变 Network Snapshot 绑定；只有 evidence 完整、唯一、未过期且当前 generation 匹配时才允许创建独立 receive-only AP ingress。入站数据报必须在 decode/dispatch 前做 subnet/source 过滤，出站回复必须解析到同 Path Generation 的 UNICAST Lease。
4. 真机验证必须包含相同 UDP 端口下的 AP exact-address unicast Listener 与 wildcard receive-only ingress 共存，以及 STA/AP 同时活动、子网重叠、AP 关闭/地址变化/Service Destroy 等场景。


## 0.8 Peer Route 全写入/读取/发送边界审计（2026-12-04）

### 认证 Route 写入链

- `peer.ack` 必须匹配待处理 challenge、expected peer/endpoint（若为 directed challenge）、精确 ingress path、socket、listener generation、resource lease ID 和当前 ingress Context。
- ACK 先进入 `lanChatControlExecutor`；执行前校验 ingress Context，写 SQLite Peer Row（包含 Path Fingerprint、Listener Generation、Service Instance），写入后再次校验 Context；随后用精确 socket/generation 原子写入 `LanChatPathRegistry`，再次校验 Context；执行 SQLite Registry-admitted CAS，再次校验 Context；最后才更新 peer-wide compatibility/member cache 并释放等待者/唤醒对应 Peer Outbox。
- Registry Route Lease 使用 elapsed realtime，默认 120 秒；SQLite Peer Row 保存 path/generation/service epoch 与 wall-clock expiresAt，供持久化恢复/单路径兼容回退检查。两个时钟用途不同，不能直接混用。
- Registry 的精确写入 API要求 active UNICAST Listener 和 expected Socket/Generation；另有旧式不带 Socket/Generation 的 overload，但当前 TrackingService 唯一生产写入调用使用精确 overload。后续可评估收紧 legacy API，避免新增调用绕过 exact-ingress admission。

### Route 清理/失效

- Listener 替换、移除或 Path retirement 通过 Runtime/Registry compare-and-remove 清理对应 path Route；旧 Lease 不能删除新 Listener/Route。
- Route 到期目前主要在查询时惰性清理：fresh binding 查询会删除已过期/Listener不匹配的 Route；若 Peer 长期不再被查询，Route Map 条目可能留存到 Path invalidation 或后续查询。应核对 Peer 数量/路径数上界与主动过期清理策略，不能只看 120 秒 TTL 就认为 Map 自动回收。
- Peer-wide `verifiedChatPeers`、Seen 和 route-version cache 由 peer.ack admission 后集中写入；Path/默认路由策略失效时清空，发送准备时按 120 秒 Seen 清理。该 cache 同时被用于创建消息时固定收件人快照/成员视图和 directed challenge，不应被误认为 Route Registry 的替代。

### 所有发送路径的权限边界

- 主发送路径通过 `LanAdaptiveRouteSelector.selectPrimaryBinding()` 获取 Path-scoped RouteBinding，并在 Dispatch 前调用 `isCurrentBinding()`；多路径 fallback 最多选择有界数量的其他独立认证 RouteBinding，且再次验证 binding/context 和目标端点。
- 发送边界明确拒绝仅有 peer-wide 或 SQLite endpoint、没有当前 Path Registry Binding 的普通 payload。唯一持久化 Endpoint 兼容例外要求：单一当前 UNICAST Listener、精确当前 Socket/Lease、当前 Path Fingerprint/Generation、SQLite Registry-admitted 记录与同子网校验；该例外只用于严格单路径兼容。
- `verifiedChatPeers.get()` 在当前代码只用于 peer.hello challenge 的 legacy single-listener same-route 判断；不会单独授权多路径 Chat Payload。消息收件人快照读取该 cache 是固定收件人语义，不是网络发送授权。
- 当前检索到的 TrackingService 路由发送入口没有发现绕过 Path Registry 的多路径 payload 发送；但仍需将此结论通过静态测试/调用图锁定，避免未来新发送入口直接读取 peer-wide cache 或 SQLite endpoint。

### Peer Route 审计结论

1. Peer Route 的认证和发送权限边界相对成熟，是项目已有成果；统一网络控制面应消费并维护这些 Path-scoped capability，而不是重新定义认证协议。
2. Path Registry、SQLite durable Peer Directory、peer-wide compatibility cache 是三种不同职责的状态，不可合并成单一 endpoint map。
3. 后续仍需确认惰性过期 Route 的长期内存边界、legacy Registry API 的使用边界，以及 API 21–22 path-less fallback 与现代 Path Version 模型的明确隔离。


## 0.9 Android API 21–34 能力分层与兼容测试缺口（2026-12-04）

### 工程平台范围

- 当前 Android 工程 `minSdk=21`、`compileSdk=34`、`targetSdk=34`；因此 API 21–22 是正式支持范围，不可简单删除 legacy path-less Listener 兼容。
- API 21–22：没有本项目所依赖的 `Network.bindSocket()` per-Network Socket 绑定能力；当前 Chat 只能保持单一 default-route/path-less Primary Listener，不运行现代 Network-bound secondary listener；Transfer PathSet 明确 API 23 以下 fail-closed。
- API 23–23：可使用 `Network.bindSocket()` 和现代 Path Identity/Generation/Owner 机制；default Network 观察仍使用 INTERNET capability NetworkRequest；独立 Wi-Fi NetworkRequest 不要求 INTERNET，因此无互联网 Wi-Fi 仍可单独触发 LAN Path refresh。
- API 24+：使用 `registerDefaultNetworkCallback()` 观察默认网络；all-Wi-Fi callback 仍单独观察 Wi-Fi Network，即使默认路由是 Cellular。
- API 33+ Hotspot Receiver 使用 `Context.RECEIVER_NOT_EXPORTED`；旧版本使用传统 registerReceiver overload。

### 发现的分类一致性风险

- `LanNetworkPath.isWifiLanNetwork()` 明确采用 `WIFI && !VPN`，拒绝 VPN transport。
- 轻量业务 `buildNetworkSnapshot()` 的 transport 分类先检查 WIFI，再检查 CELLULAR/VPN；若系统/OEM 返回 capabilities 同时带 WIFI 与 VPN transport，业务快照可能显示 WIFI，而 LAN Path Selector 会拒绝该 Network。此为静态逻辑不一致风险，是否出现取决于真实平台返回值；不能宣称已经现场误判。
- 统一 Observation Model 必须使用一个明确的 transport classifier，区分 VPN 本身、VPN underlying networks 与真实 Wi-Fi LAN path；默认 Internet route 和本地 LAN path 必须分别建模。

### API 测试矩阵缺口

- 当前路径/路由单元测试主要使用 JVM/Robolectric，热点/广播 ingress 测试使用 Robolectric SDK 34；未见覆盖 API 21、22、23、24、33/34 的系统 NetworkCallback 集成测试。
- 阶段后续必须分别验证 API 21/22 单路径 legacy 收发；API23 Network.bindSocket 与无互联网 Wi-Fi；API24+ default route 与 all-Wi-Fi callback 分离；VPN+Wi-Fi、Cellular 默认路由下仍保留 Wi-Fi LAN；API33+ Receiver flags 与热点事件可用性。
- 真机/模拟器矩阵必须区分系统版本、厂商实现和网络拓扑，不能用一个 Robolectric SDK 34 通过结果代替全部版本。

## 0.10 队列背压、延迟重试、Route 清理与长期资源边界审计（2026-12-04）

### Maintenance 队列饱和与最终状态丢失风险

- `maintenanceExecutor` 是单线程、容量 8 的 `LinkedBlockingQueue`，拒绝策略为 `AbortPolicy`。
- `executeMaintenance()` 对非合并任务在 `RejectedExecutionException` 时只记录“合并本次任务”日志并返回；没有持久 pending marker、重放队列或失败回调。
- `executeCoalescedMaintenance()` 在提交被拒绝时将 task state 复位为 0 并返回；代码注释称“保留后续回调重试”，但实现本身没有保证重放。只有未来再次到达的系统回调/用户事件才可能重新提交。
- 只有 `peer-route-refresh`、`wifi-lan-refresh`、`network-refresh` 三类任务按 taskName 合并。`hotspot-path-refresh`、startup/feature-toggle/部分 transfer 和 self-heal 任务仍占用独立队列槽位；热点事件在队列满时可被直接丢弃。
- 这属于静态确认的背压语义缺口，不代表已经在真机上复现丢事件。当前测试树未发现针对容量 8 队列饱和、事件拒绝后最终状态必达的确定性测试。
- 后续协调器必须保证“事件可以合并，但最终状态不可丢”：队列饱和时保留一个有界、可观察的 dirty/pending revision；工作线程恢复后必须重新读取完整快照并完成 reconciliation，而不是依赖下一次系统广播碰巧到来。

### 延迟重试调度器与旧任务残留

- `lanChatScheduler` 由 `Executors.newSingleThreadScheduledExecutor()` 创建，使用单线程 ScheduledThreadPoolExecutor 默认延迟队列；该队列没有显式容量上限。
- `scheduleLanChatTask()` 只返回 boolean，不保存 `ScheduledFuture`；调用方不能按 taskName/path fingerprint 取消或替换已排队任务。Service Destroy 时统一 `shutdownNow()`，但运行期间缺少任务级生命周期管理。
- Secondary Listener Retry 按 fingerprint 累加尝试次数并检查 Service Destroy、PathVersion、当前计划和 Runtime 实例是否为空；这些检查能阻止大多数旧代际任务产生副作用，但同一 Path Generation 下没有显式 retry operation token，也没有唯一待执行任务句柄。重复失败/路径抖动时可能留下多个延迟任务；旧任务在同一代际仍有效时可能提前触发后续启动，属于静态竞态/资源积压风险，尚无确定性复现测试。
- 必须区分：Primary Listener 已有唯一可替换 retry Runnable 的治理成果；不能把该保证泛化到 Secondary Listener 或通用 `lanChatScheduler` 的所有任务。
- 后续需要按资源类别定义 replace/cancel/retain 语义，延迟任务携带 Service Epoch、Path Generation、operation token；旧任务只能完成自身清理，不得触发新一轮资源创建或覆盖新退避预算。

### Peer Route TTL 与惰性回收

- `LanChatPathRegistry` 的 Route 默认租约为 120 秒，但 `getFreshPeerRouteBindings()`、`getFreshPeerRouteBinding()`、`findCurrentPeerRouteBinding()` 在查询时才检查并删除过期条目。
- 未发现按 TTL 主动扫描/清理 Route Map 的调度任务。若某 Peer 的 Route 到期后长期不再查询，且对应 Path/Listener 长期保持活动，条目可能一直保留到该 Path 被撤销或后续查询触发清理。
- Listener 替换/移除和 Path retirement 会按 path 清理 Route，因此这不是已确认的跨 Service 永久泄漏；问题是活跃 Path 下长期不再访问的过期 Peer Route 缺少主动回收与明确数量上界。
- 现有测试覆盖查询时过期/Listener 不可用的清理行为；未发现长期不查询、Peer 数量增长和 Path 长期存活组合下的内存/清理压力测试。
- 后续需先确定实际 Peer 上界和活跃 Path 上界，再决定采用按需清理、受限容量淘汰或低频批量 sweep；不得直接增加高频常驻清理线程。

### Path Generation tombstone 硬上限

- `LanPathGenerationRegistry` 每 Service Epoch 最多保留 1024 个不同 `LanPathIdentity`；tombstone 不淘汰是为避免旧 Generation 复活。超过上限后新 Identity 明确 fail-closed，且当前 Service Epoch 内不会自行恢复容量。
- `LanPathIdentity` 以 Android Network + interfaceName 或 local-interface interfaceName 作为身份，不以 DHCP 地址变化直接创建新 Identity；因此风险来自一个 Service Epoch 内出现大量不同 Network/interface 身份或 OEM 接口身份抖动，而不是普通同接口换 IP。
- 现有 `LanPathGenerationRegistryTest` 证明 1024 边界和 overflow fail-closed；未发现高 churn 长期运行、接近上限时路径替换/恢复和可观测告警的 soak 测试。
- 该上限是有意的安全资源边界，不应简单删除或淘汰 tombstone。需要基于真实网络 churn 测量、身份稳定性和接近上限的诊断信号决定是否调整上限或 Service Epoch 生命周期。

### 本轮风险分级与测试缺口

| 风险 | 当前证据 | 初步级别 | 阶段 0 后续要求 |
|---|---|---|---|
| Maintenance 队列拒绝导致网络事件无保证重放 | 代码路径静态确认；无队列饱和复现 | P0 控制面正确性风险 | 确定性队列饱和/dirty revision 最终收敛测试 |
| Secondary 延迟重试无任务级替换/取消 | 代码静态确认；PathVersion 只能阻止旧代际副作用 | P1 并发与资源风险 | 同 Path 多次失败、计划变更、Listener 替换的时序测试 |
| Route 过期项惰性清理 | 代码与现有查询清理测试确认 | P1 长期内存风险 | Peer/Path 上界测量与长时间 idle Route soak |
| 1024 Identity tombstone 上限 | 代码与边界单测确认 | P1 可用性/容量风险 | 网络 churn soak、上限告警与恢复策略验证 |

以上为静态审计分级，不表示已观察到现场故障。阶段 0 仍未通过；不因新增审计结论提前进入阶段 1，也不修改运行时代码。

## 0.11 NetworkCallback / Hotspot Receiver 注册与 Service Destroy 时序审计（2026-12-04）

### NetworkCallback 注册入口与并发关系

- Service Startup Thread 在初始化阶段直接调用 `registerNetworkCallback()`；Self-heal 在 `maintenanceExecutor` 上执行，也会在发现任一 callback 字段为空时调用同一方法。Startup 不在 maintenanceExecutor 内执行，因此两条调用路径可以并发。
- `registerNetworkCallback()` 没有 Observer Registration Owner、注册锁或原子状态机。方法开头只在两个 callback 字段都非空时返回；若任一为空，就尝试注销当前字段并置空，然后重新构造并注册一对 callback。
- 默认网络 callback 对象先赋给字段，再调用 ConnectivityManager 注册；注册成功后才继续创建 Wi-Fi callback 对象并注册。两个系统注册调用之间存在可被 Service Destroy 或另一注册调用交错的窗口。
- 成对注册失败时 catch 分支会注销两个字段并置空，这覆盖“第二个 callback 注册失败”的回滚；但成功路径没有在两个注册调用结束后再次检查 serviceDestroyed，也没有在发现销毁后补偿注销。
- `onDestroy()` 先通过 Dispatch Gate 设置 serviceDestroyed 并撤销 Path Owners，随后停止线程/关闭执行器，最后才读取 callback 字段并调用 unregister。注册与最终注销没有共同状态机或锁序。

### 静态竞态时序

1. Startup Thread 进入 ConnectivityManager 的 default callback 注册调用；此时 callback 字段已经发布，但系统注册调用尚未返回。
2. 同时 onDestroy 设置 serviceDestroyed，最终读取字段并尝试 unregister；如果 unregister 先于注册调用实际完成，之后注册调用仍可能完成并留下已注册 callback。
3. Startup Thread 不会在成功返回后复查 serviceDestroyed，仍可能继续注册 all-Wi-Fi callback；此时 onDestroy 的最后一次注销已经结束。
4. 另一种交错是 Self-heal 在 Startup 的 pair registration 尚未完成时看到一个字段为空，进入同一无锁方法并注销/替换部分字段。字段状态与系统真实注册状态可能短暂不一致。

上述是由调用顺序和缺少共同状态机确认的静态竞态窗口；尚未通过 Android 真机或确定性假 ConnectivityManager 测试复现。Callback 收到销毁后的事件时，executeMaintenance 会因 serviceDestroyed 提前返回，因此主要风险是系统 Observer 可能在 Service Destroy 后残留、重复注册或失去可追踪的注销所有权，而不是已证明会继续执行正常网络刷新。

### Hotspot Receiver 对照与销毁边界

- `registerLanHotspotStateReceiver()` 当前只由 Startup Thread 调用；本轮没有发现 Self-heal 并发注册该 Receiver 的第二入口。
- Receiver 注册后先发布 `lanHotspotStateReceiver` 字段，再检查 serviceDestroyed；若 Destroy 已先发生，则注册线程自己立即 unregister。这能补偿 Destroy 先看到 null、随后 Receiver 注册完成的窗口。
- Destroy 若在字段发布后执行，则可读到字段并注销；注册线程随后二次 unregister 会被异常保护吞掉。就当前单一注册入口而言，这比 NetworkCallback 注册流程完整。
- Receiver 的 post-register 补偿不能直接替代 NetworkCallback pair owner：后者有两个系统注册动作、Startup/Self-heal 两个入口和中间部分注册状态。

### 测试证据与必需故障注入

- 当前 `TrackingServiceLifecycleTest` 覆盖多个 Executor/ACK/Store teardown 时序；测试树未发现专门覆盖 default + all-Wi-Fi NetworkCallback 注册/注销交错的 Android 系统集成测试。
- 必须建立可控的 Observer Adapter/ConnectivityManager 测试屏障，分别在 default register 前/调用中/返回后、Wi-Fi register 前/调用中/返回后暂停；与 onDestroy、Self-heal 并发交错。
- 断言必须覆盖：每个成功注册的 callback 最终恰好注销一次；Destroy 完成后系统中无活动 callback；两个 callback pair 的字段/真实注册状态一致；已关闭 Service Epoch 的 callback 事件不能提交状态更新；注册失败后可安全重试。
- Hotspot Receiver 同时验证 Destroy-before-register-return、Destroy-after-field-publication 和重复注册保护。随后再在 API 21/22/23/24/33/34 与 OEM 真机矩阵验证平台行为。

本轮结论：NetworkCallback 注册/销毁竞态属于 P0 Observer 生命周期风险；Hotspot Receiver 当前有单入口的注册后销毁补偿，但仍需纳入统一 Observer Owner。阶段 0 仍未通过，不得据此直接修改运行时代码。

## 0.12 Android / Python 网络状态写入权属与资源副作用调用图（2026-12-04）

### Android 事件到资源副作用调用图（当前真实链路）

| 入口事件 | 当前调用链 | 主要状态/资源副作用 | 当前问题 |
|---|---|---|---|
| Service Startup | Startup Thread → registerNetworkCallback → registerLanHotspotStateReceiver → refreshLanChatListenerPathPlan → triggerRescueListener；另提交 Transfer startup refresh | 初始化 Callback、Receiver、Chat Path Plan、Primary UDP Listener、Transfer TCP/Pairing/Discovery | Startup 直接执行与 maintenanceExecutor 并行；初始 Chat PathSet 与 Transfer PathSet 分别读取 |
| Default NetworkCallback | onAvailable/onLost/onCapabilitiesChanged/onLinkPropertiesChanged → peer-route-refresh + Handler debounce networkRefreshRunnable | buildNetworkSnapshot、默认网络代际、Peer Route 刷新、报告队列触发 | 多个 callback 都提交独立 coalesced key；回调载荷不作为持久事实，任务应重新读取 |
| All-Wi-Fi NetworkCallback | Wi-Fi callback → wifi-lan-refresh → refreshWifiLanTransport → refreshLanChatListenerPathPlan → refreshLanTransferTcpListener → buildWifiLanFingerprint → Primary Listener handoff / Peer invalidation | Path Plan、Path Generation、Chat/Transfer资源、wifi fingerprint、Primary Socket generation、Peer Route cache | 同一事件多轮 PathSet/Network/Interface 枚举；Chat 与 Transfer 并非消费同一个不可变快照 |
| Hotspot/Tether Receiver | onReceive → hotspot-path-refresh → refreshLanChatListenerPathPlan → optional triggerRescueListener → refreshLanTransferTcpListener | Chat Path Plan、Primary Listener、Transfer resources | 与 Wi-Fi refresh 使用不同任务 key；Receiver 只提供“可能变化”信号，不提供 AP identity |
| Self-heal | scheduleSelfHeal → maintenanceExecutor → selfHeal；若 Callback 字段为空则 registerNetworkCallback | Callback pair、UDP Listener、定位/报告资源 | 与 Startup 的 Callback 注册可并发；自愈不是统一网络状态重算入口 |
| User refresh / feature action | refreshLanTransferDiscoveryNow / Transfer feature startup / Pairing COMMIT retry | 再次获取 PathSet，更新或创建 Transfer TCP、Pairing Host、Discovery | 操作入口分散；部分动作可绕开一次完整 Observation 共享 |
| Listener failure / retry | receive-loop finally / Secondary retry scheduler → scheduleLanChatTask → Listener start/reconcile | Socket、Thread、Lease、retry counter | Secondary retry 没有每 Path 唯一 ScheduledFuture/operation token |

### 状态写入权属矩阵（区分“单一写入”与“分散状态”）

| 状态/对象 | 当前写入权属 | 已有保护 | 审计判断 |
|---|---|---|---|
| 完整 Path Snapshot / Path Generation | LanPathLifecycle.reconcileCompletePlan；由 refreshLanChatListenerPathPlan 在 lanPathReconcileLock 与 Path Write Gate 下发布 | synchronized lifecycle、完整计划校验、Service Epoch、Generation tombstone | 已有单一逻辑写入权；应保留 |
| Chat Listener Path Plan | refreshLanChatListenerPathPlan 的 Path Write transaction | 与 Path Lifecycle 一起发布；不完整快照保留旧计划 | 接近单一发布点，但调用入口仍分散、输入快照未共享 |
| wifiLanFingerprint | registerNetworkCallback 初始化、refreshWifiLanTransport 比较/更新、retireActivePrimaryListenerForRestart 更新 | rescueLock 对部分读写保护 | 多个写入点；应由 Coordinator 从同一 Snapshot 派生 |
| lastPeerRouteGeneration | registerNetworkCallback 初始化、refreshPeerRoutesForNetworkChange 更新 | volatile；与 buildNetworkSnapshot 的 generation 对齐 | Peer Route 代际兼容状态，不是完整 Network State |
| Default Network / capabilities / LinkProperties | 每次 buildNetworkSnapshot、selectWifiLanNetwork、currentLanTransferPathSet 等按需重新向 ConnectivityManager 读取 | 各方法局部错误处理 | 没有统一不可变 Observation Snapshot；同一事件可能读取不同时间点的数据 |
| Chat Listener Socket / Thread / Lease | Primary 与 Secondary Listener Runtime/TrackingService 启停路径分别创建、发布、撤销 | LanPathResourceOwner、LanDispatchGate、Listener Registry、PathVersion、Socket generation | 资源所有权已有较强隔离；创建/回收入口仍由多个方法驱动 |
| Transfer TCP / Pairing / Discovery | TrackingService 各自 map + lanTransferListenerLock / 各自 Owner；各 runtime 由不同 refresh 分支创建和关闭 | Path Owner、PathVersion、锁、fail-closed | 资源角色独立是正确的；缺一个统一 Desired/Actual Resource Set 对账层 |
| Python 主 UDP Chat/Rescue2/Server2 | 各进程自己的 udp_listener 循环创建 wildcard Socket、bind、recv、finally close，再固定 sleep 重试 | 每进程独立 Socket/dispatcher/Outbox | 无网络事件 Adapter、Path Generation、Owner/Lease、统一 Reconciliation；接口枚举仅提供广播地址候选 |
| Python Transfer Listener | TransferListenerRuntime 在自身 RLock 内选择唯一接口、保留或 stop-then-rebind | fail-closed、明确接口选择、close 后不可重启 | 具备独立资源生命周期；不等于系统级网络观察 |
| Python Transfer Host | 显式启动后每 refresh_interval（默认 3 秒）调用 service.refresh() | 单个 Host 生命周期，错误时重试 | 轮询接口枚举，不是 OS 网络事件；是否保留需资源测量 |
| Python Outbox due-peer Worker | chat.py/rescue2.py/server2.py 的协议恢复 Worker 定期检查 due peers（约 1 秒唤醒） | SQLite 持久化、消息/ACK/退避状态 | 属于协议投递调度，不是接口扫描；不能与网络感知轮询混为一谈 |

### 资源副作用边界

- Observation 阶段只能读取系统事实、生成不可变快照和事件证据；不得创建 Socket、启动 Listener、发 Beacon、创建线程或安排重试。
- Coordinator 是唯一网络控制状态写入者；只更新期望状态、代际和待协调 revision，不执行阻塞 Socket bind/close、Thread join 或外部系统 IPC。
- Reconciler 将 Desired Resource Set 与 Actual Resource Set 对账；创建/关闭资源在协调器外执行，完成结果携带 Service Epoch、Path Generation、operation token 回投。
- Chat Primary、Chat Secondary、Transfer TCP、Pairing Control、Transfer Discovery 保持不同 Resource Owner；它们共享 Path Snapshot/Version，但不能共享 Socket/Lease 所有权。
- Python 主 Chat UDP、Rescue2、Server2 应先纳入统一 Path Adapter 契约；在网络事件适配器和路径代际完成前，不得把 directed broadcast 地址列表误当成 interface-bound send 保证。
- 协议 Outbox、ACK、Pairing COMMIT 重试仍属于各自协议状态机；统一网络控制面只负责在路径变化时触发必要的 transport reconciliation，不接管协议重试语义。

### 当前证据与边界

- Android 核心代码已具备 Path Lifecycle、Path Generation、Resource Owner、Dispatch Gate、Chat Listener Registry；不应推倒重做。
- Android 完整 Network Observation Snapshot、revision/fingerprint/证据来源、Coordinator dirty revision 和统一 Desired/Actual Resource Set 尚未形成。
- Python Transfer Runtime 是目前最明确的独立 Path Resource Runtime；Python 主 Chat UDP/Rescue2/Server2 尚未使用显式接口绑定。
- 当前调用图来自静态源码追踪；没有把每条链路解释为已现场复现。阶段 0 仍未通过，不得提前进入运行时代码实施。

### 阶段 0 必需交付

1. 以每个状态字段和每类资源为粒度完成最终 Writer/Owner 表，列出所有写入方法、调用入口、锁/原子保护和 teardown 责任。
2. 为 Android 网络事件建立单次 Observation Snapshot 采集计数测试：一次 callback burst 最终只使用一个一致快照版本驱动 Chat/Transfer/Peer Route。
3. 为 Coordinator 建立队列饱和/事件合并故障注入：任意 callback 被合并或拒绝后，最终 dirty revision 必须被处理，系统状态必须收敛。
4. 为资源 Reconciler 建立“创建中网络再次变化、旧 bind 晚完成、Destroy 与 close 并发、同代际重复 retry”的确定性时序测试。
5. Python 分别验证 OS 网络变化事件、无事件环境 fallback、wildcard 主 Listener 的迁移策略和 Transfer 3 秒轮询资源成本；协议 Outbox 1 秒唤醒单独计入 CPU/唤醒预算。
6. 形成完整资源预算：线程、Socket、Callback/Receiver、Handler 延迟任务、ScheduledFuture、接口枚举次数、UDP Beacon、CPU 唤醒频率及峰值/空闲值。

阶段 0 状态：AUDITING / IN_PROGRESS。上述交付完成并经审查前，不修改运行时代码、不启用 AP wildcard、不写生产分支、不做生产同步。

## 1. 设计决策与不可变边界

### 1.1 采用“统一控制面 + 平台适配器 + 独立数据面”

控制面统一管理网络观察、路径状态、期望资源和资源生命周期；适配器封装 Android/Python 的网络 API 差异；Chat、Transfer、Rescue 命令等继续保留独立协议、账本、凭据和数据面。

不采用：
- 继续把网络判断、路径规划、Listener 生命周期和重试堆叠在 `TrackingService`。
- 新增一个与 `TrackingService` 争夺 Service 生命周期或全局控制权的并列 Android Service。
- 为每种网络复制一套完整 Listener、状态机或重试机制。
- 为“可扩展”提前建设没有实际调用者的通用插件平台、复杂依赖注入框架或第三方运行时。
- 以一次性重写替代可验证的渐进迁移。

### 1.2 必须区分的五类对象

| 对象 | 含义 | 生命周期边界 |
|---|---|---|
| Network Observation | 平台观察到的网络、接口、地址、路由和能力事实 | 由适配器观察和刷新 |
| Path Identity | 本机一条逻辑通信路径的稳定身份 | 只有逻辑路径确实消失/重建时才退休 |
| Path Snapshot | 该路径当前的地址、前缀、接口、路由和证据 | 配置变化时更新，不自动改变 Identity |
| Peer × Path Route | 某个 Peer 在某条路径上完成身份认证和双向可达验证的路由 | 独立验证、租约、失效与恢复 |
| Resource Instance | 具体 Socket、Listener、Worker、Lease 等运行资源 | 由唯一 Owner 管理，可独立替换 |

接口存在、地址属于私有网段、子网相同、Socket bind 成功或单向收包，都不能直接证明 Peer Route 已可信。

### 1.3 继续保留的生命周期不变量

- `Service Epoch` 标识一次 Android Service 实例。
- `Path Generation` 标识一个逻辑 Path Identity 的生命周期；仅完整 Path Plan 证明 Identity 消失/重建时才推进。
- `LanPathResourceOwner` 标识具体资源实例；同一 Path Generation 下替换 Socket/Listener 也必须更换具体 Owner。
- Snapshot-only 更新不得机械地退休 Path Generation；仅替换确实受影响的资源。
- 旧 Generation、旧 Owner、旧异步任务不能撤销、覆盖或发布到新资源。
- Chat 与 Transfer 共用路径身份和代际语义，但保留独立 Listener、Owner、Lease、凭据、账本和重试。
- 任何 Gate 临界区不得执行 Socket close、bind、线程 join、阻塞等待、数据库或文件操作；资源 I/O 在 Gate 外执行，结果以带版本的完成事件回送协调器。
- 保留现有 Lease stale、Generation-before-revoke、Owner 身份校验、Gate 锁序和延迟重试竞态修复；新架构应吸收这些成果，不得回退。

### 1.4 网络可用性必须拆分

至少分别表达：
- 网络/接口是否存在；
- 本地链路是否具备所需能力；
- 是否具有互联网能力；
- 指定 Peer 是否已在指定路径上完成双向认证验证；
- 某个具体传输资源是否正在运行且健康。

Wi-Fi 无互联网时 LAN 仍可工作；蜂窝有互联网不代表存在 LAN 路径；VPN 虚拟接口不能仅因私有地址就被当成 LAN；Guest/客户端隔离必须由真实 Peer 验证暴露，不得靠网段推断。

## 2. 目标组件与职责边界

以下是职责边界，不要求机械地一类对应一个文件；阶段 0 审计后可以调整命名和粒度，但不得改变单一状态所有权原则。

| 组件/领域 | 唯一职责 | 禁止越界 |
|---|---|---|
| Platform Network Adapter | 订阅平台事件、刷新平台快照、提供接口绑定和错误分类 | 不直接启停业务 Listener，不决定 Peer 路由 |
| Network Observation Store | 保存当前观察事实、来源、时间和快照版本 | 不把观察事实升级为认证路由 |
| Network State Coordinator | 串行归并事件、更新状态版本、调用规划与协调 | 不执行阻塞 Socket 操作 |
| Path Planner | 根据快照、策略和能力生成 Desired Path Set | 不直接创建资源 |
| Path Reconciler | 对比 Desired/Actual Resource Set，安排幂等创建、替换、撤销 | 不拥有业务协议和持久化账本 |
| Path Lifecycle / Gate / Owner | 保护 Path Generation、Service Epoch、发送授权和资源所有权 | 不感知 Android OEM API |
| Peer Route Registry / Selector | 维护 Peer × Path 认证路由、租约和有界路径选择 | 不把候选路径当作可信路径 |
| Chat / Transfer Data Plane | 各自处理协议、消息/文件账本、ACK 和可靠性 | 不自行扫描或猜测平台网络 |

`TrackingService` 继续是唯一 Android 核心 Service 入口和组合根：负责装配组件、注册/注销系统回调、创建 Service Epoch、转发事件和统一销毁。它不再直接承担完整网络状态机、路径规划和全部资源决策。组件不得反向依赖 `TrackingService`。

## 3. 适配器契约与网络模型

### 3.1 适配器必须提供的统一事实

适配器按需提供：
- adapter kind / platform network handle；
- 可追踪的逻辑接口身份及其可信程度；
- interface name/index、地址、前缀、广播/组播能力、路由信息；
- 网络 transport 与 INTERNET 等能力（能力维度必须分开）；
- 可用于指定路径的绑定能力；
- 观察事件及完整快照刷新能力；
- AP 等特殊网络角色的显式证据；
- 绑定失败、接口消失、路由不可用等结构化故障分类。

动态 IP、Prefix、Broadcast、Default Route 变化属于 Snapshot；是否仍为同一 Path Identity 必须按适配器规则判定，不能用 IP 字符串直接充当稳定身份。若平台无法证明 Identity 连续，应保守退休旧路径并建立新路径，不得猜测继承。

### 3.2 当前与未来适配器范围

| 适配器 | 本次 P0 要求 |
|---|---|
| Android STA / Wi-Fi Network | 必须完整接入观察、快照、路径规划和切换 |
| Android SoftAP | 必须建立明确 AP 身份证据；不能把普通 local-interface candidate 当 AP 证明 |
| Android VPN / Cellular | 必须正确识别和隔离，不得误判为 LAN |
| Python/Linux 当前网卡 | 必须定义与 Android 兼容的路径事实和 Peer Route 语义，完成 Android↔Python 验收 |
| USB / Ethernet / 便携路由器 | 定义可接入契约；实际适配器可后续 P1 实施 |
| Guest / 客户端隔离 / 多子网 | 通过能力和真实 Peer 验证表达；不得假设同网段可达 |
| IPv6 / Wi-Fi Direct / Mesh | 保留适配边界；不纳入本轮 IPv4 P0 的实现范围 |

不得为了抽象而把所有接口都视为可广播路径。广播/组播、单播、入站、出站、接口绑定、互联网能力必须分别建模。

### 3.3 Android AP 身份证据

AP 身份必须是有来源、有代际、可失效的证据，而不是候选接口猜测：
- AP 状态事件和可获得的 AP interface identity 与完整本地接口快照关联；
- Tethering active interface 信息只能作为辅助证据，不能单独证明 Wi-Fi AP（也可能包含 USB/Ethernet tethering）；
- 证据需绑定 interface identity、地址/前缀、snapshot fingerprint、Service Epoch 和事件/观察版本；
- AP 关闭、状态未知、接口缺失/不匹配、地址快照变化或代际变化时按规则失效；
- OEM/Android 版本不能提供足够证据时必须 fail-closed，不得把任意私有 IPv4 接口开放为 wildcard ingress。

AP 广播接收必须是独立 receive-only 资源角色：按 AP 子网过滤来源，只接受允许的发现帧；响应必须通过同一路径上有效的 UNICAST Lease。Wildcard ingress 与其他路径子网重叠时拒绝准入。Socket bind 成功不等于真实广播投递成功，必须做真实 UDP 广播测试。

## 4. 事件驱动协调与状态收敛

### 4.1 唯一状态写入者

建立一个有界、串行的 Network State Coordinator（可使用单一 Handler/Executor actor，不要求额外常驻线程框架）。所有平台事件、用户触发、Peer 验证结果、资源操作完成和资源故障都提交为事件；只有协调器能发布权威网络状态与 Desired Path Set。

回调不得直接调用 Listener start/stop、Socket bind/close、Path Generation retirement 或 Owner revoke。

### 4.2 事件处理规则

1. 平台回调优先提交“某类事实可能变化”的信号；协调器重新获取完整快照，避免将延迟或乱序的 callback payload 当作最新事实。
2. 事件带 Service Epoch、来源、作用域和单调序号/版本；旧 Service、旧快照、旧资源完成事件不得覆盖新状态。
3. 可以合并重复的刷新信号，但不能丢失 Service destroy、明确路径撤销和资源所有权撤销等终止语义。
4. 状态更新和资源协调串行决策；阻塞资源操作在 Gate 外异步执行，完成后提交带 Operation ID、Path Generation、Owner Token 和 Snapshot Revision 的结果事件。
5. 协调器处理结果前重新验证版本；过期结果只能清理自己持有的资源，不能发布到当前状态。
6. 多事件最终态应可确定：相同最终平台快照在不同重复/乱序事件输入下，应收敛到相同 Desired/Actual 状态。

### 4.3 不采用周期轮询补救事件订阅

- 网络变化优先依赖平台订阅事件；用户发送、Peer HELLO/ACK、明确验证请求、资源失败等事件按需触发局部刷新。
- 不为普通单路径常态增加周期接口扫描、周期广播、每 Peer 探测或固定间隔 Reconcile。
- 如果某个 OEM/平台缺少可靠事件源，先记录证据与平台限制，评估低频、受限、仅在活动会话/明确需求期间启用的兜底；不得默认用高频轮询掩盖感知架构缺陷。
- 退避只用于没有更可靠恢复事件的具体底层资源失败，且按 Resource/Path 隔离；新的网络事实事件应取消或 supersede 旧重试。

## 5. Desired/Actual Reconciliation 与资源生命周期

Reconciler 维护两个明确集合：
- **Desired Path/Resource Set**：由最新有效网络状态、能力、策略和通信需求计算。
- **Actual Resource Set**：当前真实创建且由 Owner 登记的 Socket、Listener、Worker、Lease 等。

每次有效状态变化只计算差异：
- Desired 新增：创建对应资源；
- Desired 保留且配置未变：不触碰资源；
- Snapshot 变化：只替换确实绑定旧地址/接口/路由的资源；
- Desired 移除：先在正确 Gate/Path Write 内发布新代际/撤销旧 Owner，再在锁外关闭旧资源；
- 资源本身失败：重建该资源，不把 Path Identity 误判为消失；
- 其他路径不受影响：不得因 STA 失败关闭 AP，或因 AP 失败关闭 STA。

所有操作必须幂等，并具备 operation token、generation/owner 校验、取消和完成状态。不得出现两个长期有效的控制者同时管理同一资源族。迁移时采用“单一写入者切换”：每个资源族明确旧控制入口停止写入的提交点；不允许新旧协调器长期双写或并行重试。

## 6. 与 Chat、Transfer、Python、Rescue2 的边界

### 6.1 Chat

- 消息 ID、收件人快照、R-08 WINDOW 准入、Outbox、逐目标 ACK、去重、分片恢复和发送预算继续由 Chat 专题定义。
- 网络控制面只提供路径和 Peer Route 事实，不改变消息创建后收件人冻结语义。
- 一个消息目标只使用被授权的目标 Peer Route；网络增加一个晚到 Peer 不得加入已创建消息。
- ACK 只可由符合当前路径/端点/认证上下文的接收方完成。

### 6.2 Transfer

- Transfer 消费共享 Path Identity/Generation/Network Snapshot，但保留自己的 Socket、Listener、Owner、凭据、传输状态、确认和恢复。
- 网络路径可用不等于文件接收授权；网络重构不得改变 quick/secure 模式、远程策略和文件授权语义。
- Chat 与 Transfer 不得共享同一个业务 Listener/账本来简化代码。

### 6.3 Python / Rescue2 / Server2

- Python/Linux 使用相同的路径身份、快照、能力、Peer × Path 认证和故障分类语义；平台采集 API 可以不同。
- LAN 内优先 UDP，跨 LAN 或无可用 LAN Route 时按既定产品策略使用 HTTP/长连接；不能让 Android 专属类进入 Python 核心。
- commandId/operationId 幂等账本、消息 Outbox/ACK、文件传输各自独立。
- 本轮先统一契约并验证现有 Android↔Python 路径，不提前实现中继、Mesh 或新的跨网协议。

## 7. 分阶段实施计划与退出门槛

阶段必须按顺序推进。允许在阶段内拆分小批次，但不得跳过退出门槛；发现新证据可调整后续阶段，必须先更新本文并记录理由。每阶段只保留一个活动批次。

| 阶段 | 名称 | 目标与主要工作 | 退出门槛 |
|---|---|---|---|
| 0 | 完整只读架构审计 | 固定当前隔离/生产 SHA；盘点全部事件源、快照生成、状态写入者、Path Plan、Listener/Socket/Lease 启停、Retry/Backoff、Chat/Transfer/Python 依赖；绘制真实调用图和资源所有权图；识别旧双写入口 | 每个网络事件和资源副作用均可追溯到调用点；形成事实/推断/未知清单、风险排序和迁移映射；未完成前不改运行时代码 |
| 1 | 领域模型与契约冻结 | 定义 Observation、Path Identity、Snapshot、Capabilities、Peer Route、Desired/Actual Resource、Operation Token、版本/代际语义；定义 Android/Python Adapter 契约与状态转换表 | 纯模型可测试；覆盖 Wi-Fi无互联网、蜂窝、VPN、STA+AP、AP证据不足、Guest隔离、IP变化、Service销毁；与既有 Path Generation/Owner/Gate 无冲突；设计评审记录通过 |
| 2 | 事件协调器与快照管线 | 建立有界串行事件入口、重复事件合并、完整快照刷新、状态版本、过期事件拒绝、Service Epoch 销毁门禁；先接入观察和纯规划，不改变资源控制权 | 确定性测试证明乱序/重复/并发事件最终状态一致；无周期扫描；事件队列有界；旧版本不能覆盖新状态；Coordinator 不执行阻塞资源操作 |
| 3 | 路径规划与 Chat 资源 Reconciliation | 将现有 STA/已验证 LAN 路径及 Chat Listener/Socket/Lease 的创建、替换、撤销迁移到唯一 Reconciler；保留已通过的 Lease/Generation/Owner/Gate 修复；明确旧入口切断点 | 任何 Chat 资源只有一个控制者；Desired/Actual 差异测试通过；STA 地址变化、断开/恢复、Service destroy、启动竞态、旧任务迟到、资源 bind/start 失败均有确定性回归；普通单路径行为与成本不退化 |
| 4 | SoftAP 证据与独立广播入口 | 建立 AP evidence classifier；把 AP 路径纳入统一规划；接入 receive-only BROADCAST_INGRESS、来源子网过滤、HELLO-only、同路径 UNICAST 回复 Lease；处理 STA+AP 并存和子网重叠 | 无 AP 证据时不开放 wildcard；AP 证据失效能定向撤销；STA 与 AP Owner/Generation 独立；真实 Android UDP 广播投递和设备/OEM事件有证据，不能只凭 bind 单测退出 |
| 5 | Transfer 资源迁移 | Transfer 使用同一 Path State/Planner/Reconciler 契约，但保留独立资源和数据面；移除重复网络猜测和分散启停入口 | Chat/Transfer 不双重拥有路径状态；Transfer 资源替换、会话继续/终止、认证和恢复回归通过；Chat 资源不被 Transfer 事件误撤销 |
| 6 | Python/Linux 适配与跨端一致性 | 定义并验证 Python 网络快照、接口事件、路径身份和 Peer Route 语义；对齐 Android 端到端认证/可达性事实；复核 Rescue2 LAN UDP / 跨 LAN HTTP 边界 | Android↔Python 双向发现、认证、消息和 ACK 在普通 LAN、无互联网 LAN、路径切换下通过；Python 不依赖 Android 概念；不改变既有账本语义 |
| 7 | 故障收敛、旧入口清理与资源优化 | 反向审查所有旧 refresh/retry/polling/直接资源操作；删除已被唯一控制面替代的重复入口；对退避按故障域分类；测量空闲和复杂拓扑成本 | 不存在未登记的第二状态写入者；无无意义周期唤醒/扫描；退避仅用于具体资源失败；资源所有权、取消、关闭和重建全部可追溯；复杂度/资源预算有数据支持 |
| 8 | 全量验收与关闭评审 | 运行模型、单元、生产路径集成、跨平台模拟、完整 CI 和真机矩阵；审查协议/安全/兼容性/资源指标；冻结候选 SHA | 所有 P0 场景通过或有用户明确接受的残余风险；精确 SHA CI 全通过；设备矩阵完成；审查等级、资源指标、回滚方案和生产同步授权分别记录；未授权不得同步生产 |

### 阶段切换纪律

- 阶段 0、1 不修改运行时代码。
- 阶段 2 可以增加纯模型/测试和观察管线，但在明确单一写入者切换方案前，不让新旧控制器同时管理 Listener。
- 阶段 3 起按资源族逐个切换控制权；每批一个明确旧入口退役点，不能长期双轨。
- 阶段 4 的 AP wildcard 接入必须建立在阶段 2/3 的统一状态与资源所有权之上，不得先单独绕过 Reconciler 接线。
- 阶段 5/6 复用共享契约，不复制 Android 的实现细节。
- 任一阶段发现架构模型不成立、现有协议语义受损、普通路径成本增加或无法确定资源唯一所有者，立即停止该批，回到设计审查。

## 8. 验证矩阵与证据层级

### 8.1 必须覆盖的网络场景

| 场景 | 期望结果 |
|---|---|
| Wi-Fi 有互联网 | LAN 发现、认证和双向通信正常 |
| Wi-Fi 无互联网 | LAN P2P 仍可工作，不依赖 INTERNET capability |
| 只有蜂窝 | 不误建 LAN Listener，不把蜂窝当 LAN |
| Wi-Fi + VPN / VPN 分流 | 不把 VPN 虚拟接口误判为 LAN；底层 Wi-Fi 可用性独立判断 |
| AP-only | 只有 AP 身份证据足够时启用相应路径/广播入口 |
| STA + AP | 两条路径独立；一条失败不撤销另一条 |
| DHCP/IP/Prefix 变化 | 更新 Snapshot；仅替换受影响资源，不误推进逻辑 Path Generation |
| Guest/客户端隔离 | 接口存在不等于 Peer 可达；真实验证失败后保持候选/不可用 |
| 多子网/多个接口 | 路径身份与子网分别建模，不因候选歧义误伤已验证路径 |
| 网络快速切换/回切 | 旧事件、旧回调、旧资源完成任务不能污染新状态 |
| Service 启动/销毁竞态 | 销毁后不注册、不发布、不复活任务 |
| Listener/Socket 故障 | 只恢复具体资源；不把资源失败误判为网络消失 |
| Android ↔ Python | 双向发现、认证、消息/ACK 和路径切换正确 |

### 8.2 证据分层

- 模型测试：状态机、事件乱序、Desired/Actual 差异、能力矩阵。
- 单元测试：Android/Python 适配器映射、Generation、Owner、Gate、Policy。
- 生产路径集成测试：真实代码路径的 Socket、Listener、Lease、消息/ACK。
- 跨平台模拟：拓扑、丢包、断连、重复/乱序事件、资源失败与恢复。
- 真机/OEM：AP 事件、广播投递、STA+AP、VPN、蜂窝、无互联网和设备差异。
- CI：精确提交 SHA 对应的完整工作流。
- 资源验收：空闲与复杂拓扑分别测量线程/执行器、定时任务、CPU、内存、唤醒、网络包、重试、RTT 和恢复时间。

任何一个证据层级不得冒充另一个层级；尤其不能用“Socket bind 成功”“模拟器通过”替代真实 AP 广播或 OEM 网络事件验证。

## 9. 资源与复杂度预算

- 普通单路由器、单路径、无异常时：O(1) 路径使用；不因适配器扩展增加周期扫描、探测线程、常驻多 Listener 或每包接口枚举。
- Coordinator 使用有界事件队列；合并无意义重复刷新，终止/撤销事件不可丢。
- 不为每个网络、每个 Peer 建立常驻线程或定时器。
- Reconcile 只处理差异；无状态变化、无资源故障、无业务需求时保持静默。
- 所有新状态字段、线程、队列、锁、定时器和接口必须说明所有者、上限、失败策略和测试；无当前使用者的抽象不进入代码。
- 每阶段记录代码增删、依赖、APK 体积、线程/队列、空闲 CPU/唤醒和网络流量；无法测量必须明确标记未测量，不得凭主观宣称无开销。

## 10. 每批实施与回滚规则

每个实现批次开始前必须记录：
1. 当前分支、HEAD SHA、目标文件 Blob SHA；
2. 所属阶段、唯一批次编号、目标和非目标；
3. 真实调用链、旧入口、资源 Owner 和影响范围；
4. 变更文件、预期复杂度/资源增量；
5. 定向测试、历史回归、模拟器、完整 CI 和真机证据计划；
6. 回滚方式及是否影响持久化、协议、凭据或跨端兼容。

每批只处理一个紧密相关的控制面问题组。先加入测试，再切换唯一写入者，最后删除旧入口；不能先删旧路径再补测试。提交按有意义的完整批次聚合，避免每个微小改动触发一次昂贵 CI；但关键候选批次必须有精确 SHA 的完整 CI。

发生失败：
- 先分类为生产代码缺陷、模型缺陷、测试缺陷、环境/基础设施失败或预期限制；
- 不以盲目 rerun 掩盖失败；
- 修复后记录原失败、根因、修复提交和新 CI；
- CI 未通过不得标记批次完成。

## 11. 中断恢复与唯一接续协议

任何新对话、上下文丢失或长时间中断，必须严格按以下顺序恢复：

1. 先读 `docs/GOVERNANCE_MASTER.md`，确认当前唯一活动专题、授权边界和下一步。
2. 再读本文，定位当前阶段、批次编号、退出门槛和未完成事项。
3. 实时查询隔离分支与生产分支 HEAD；核实代码提交、文档提交、CI Run、PR 和工作区副作用。
4. 读取本文记录的最后一次阶段交接；若提交/CI/设备事实与文档不一致，先标记 `NEEDS_RECONCILIATION`，不得继续实施。
5. 检查事件日志是否已有同一操作 ID，防止重复写入或重复触发。
6. 只执行本文“当前唯一下一步”列出的任务；不能根据聊天片段自行跳阶段或扩大范围。

每次阶段交接必须更新本文“当前执行状态”表，并在同一逻辑交付中更新治理总控与事件日志。


### 阶段 0 首轮审计检查点（2026-12-04）

**状态：** IN_PROGRESS；以下均为当前审计基线上的静态代码事实，不代表完整阶段审计结束。

已核实：
1. `TrackingService.java` 当前为 11,336 行、Blob `42b94d5f778d8e567b11dfa28399823b935f502e`。网络事件入口至少包括 default NetworkCallback、all-Wi-Fi NetworkCallback、`WIFI_AP_STATE_CHANGED` / `TETHER_STATE_CHANGED` Receiver；Service startup 另有初始快照/路径计划接线。
2. 三类网络刷新任务通过 `executeCoalescedMaintenance()` 合并，底层 `maintenanceExecutor` 是单线程、队列上限 8；这是可复用的串行执行基础，但它仍是通用维护执行器，不是统一 Network State Coordinator。不同刷新类别分开合并，且 startup 等调用点存在直接调用，需继续核对完整写入者和顺序。
3. Chat 路径计划由 `refreshLanChatListenerPathPlan()` 更新；主 Listener 仍由 `triggerRescueListener()/startRescueListener()` 管理，次 Listener 由 `reconcileLanChatSecondaryListeners()` 管理。Transfer TCP、Pairing Control Host、Discovery 分别有自己的资源映射与刷新/撤销逻辑。
4. `refreshWifiLanTransport()` 一次网络变化会串联 Chat Path Plan、Transfer 资源刷新和 Wi-Fi fingerprint 刷新。当前代码路径会重复调用 `currentLanTransferPathSet()`、`selectWifiLanNetwork()` 和本地接口枚举；Transfer 刷新自身又分别刷新 Pairing Host、Discovery 和 TCP。单次事件可能重复获取完整 ConnectivityManager/NetworkInterface 快照，属于已确认的低资源/状态一致性审计重点；精确调用次数与所有触发入口仍需在阶段 0 完成后统一量化。
5. AP/Tethering Receiver 只读取 action 并触发刷新，不解析 AP 状态、接口身份或 active tether interface；`LOCAL_INTERFACE_CANDIDATE` 仍只是候选，不构成 AP 证明。wildcard `BROADCAST_INGRESS` binder/role/policy 已存在，但尚未接入 TrackingService 的资源协调和接收循环。
6. 已有 `LanPathIdentity`、`LanPathLifecycle`、`LanPathResourceOwner`、`LanDispatchGate`、Chat Runtime/Registry 等底层机制，分别覆盖路径代际、资源所有权、发送/路径写门禁和 Peer × Path 路由；应保留并在新控制面中复用。
7. Python `lan_p2p_network_paths.py` 提供本地 IPv4 接口快照枚举，`lan_p2p_socket_binding.py` 提供 Linux/Windows 显式接口绑定；Rescue2/Server2 各自运行 UDP wildcard listener，并在启动/发现等路径枚举广播地址。尚未发现与 Android 共享的事件协调/Path Identity 生命周期模型。

**尚未完成：** 完整枚举 TrackingService 所有直接状态写入与资源副作用；核对每个 Callback/Receiver/用户动作/Peer 事件/资源失败的调用链；审计所有 Retry/Backoff/定时任务；完成 Transfer 和 Python/Rescue2/Server2 的完整资源所有权图；复核 Chat/Transfer 共用 Path Lifecycle 的调用顺序、Peer Route 过期/验证入口、API 21–22 兼容路径；形成事实/推断/未知与风险排序。阶段 0 退出门槛尚未满足，禁止运行时代码修改。

### 当前执行状态（阶段 0 进行中）

| 字段 | 当前值 |
|---|---|
| 当前阶段 | 阶段 0：完整只读架构审计 |
| 当前批次 | TS-NET-01-P0-AUDIT-01 |
| 状态 | AUDITING / IN_PROGRESS（只读审计进行中，未修改运行时代码） |
| 隔离分支 | `fix/p0-ts-net-01-primary-ingress-lease-20261203` |
| 专项计划提交前基线 HEAD | `fef55576bc90c3365c2df9319ed11d2dba6c562a` |
| 当前审计基线 HEAD | `67caa3865248302f7417482986062170a0a6db35`（当前隔离分支 HEAD；相对 `3f94cfb` 的后续提交仅为文档变更，运行时代码未变化） |
| TrackingService 源文件 Blob | `42b94d5f778d8e567b11dfa28399823b935f502e` |
| 运行时代码/测试候选 | `3f94cfb810fa0247d84251bba218ea45ee7a3d86` |
| 对应 CI | Run `47164581815`，8/8 Jobs 成功；只证明该代码/测试 SHA 的自动化结果 |
| 当前下一步 | 已完成跨端 Path Observation 字段读写边界、Android Transfer/Pairing/Discovery worker 退出边界、Python 三服务 shutdown 首轮静态审计；下一步更新阶段0正式报告 0.2 和剩余未知项清单，形成终稿供用户审阅 |
| 当前禁止 | 修改运行时代码；AP wildcard 接线；生产分支同步；新增轮询/退避补丁 |

注意：本文提交后隔离分支 HEAD 会前移到新的文档提交。恢复时必须重新读取 HEAD；上表中的写入基线仅用于追溯，不是后续代码修改的默认父提交。

## 12. 生产与分支边界

- 本计划及项目级治理状态以生产权威分支 `feature/lan-p2p-v2-only` 为准；隔离分支只承担代码审计、试验和修复工作区职责。
- 隔离分支中的新发现必须经过证据核实后回写生产本计划、治理总控和事件日志；隔离分支不能独立形成项目最终状态。
- 当前隔离候选与生产分支已分叉，不能把整个隔离分支直接合并进生产。
- 每批结束核对变更文件，确保没有未批准的生产同步、PR 合并或 workflow 修改。
- 生产同步必须在最终候选 SHA、完整 CI、专项审查、设备证据和残余风险明确后，由用户对具体 SHA 与范围另行授权。
- 未来适配器的设计兼容性不等于本轮实现承诺；本轮优先完成当前 Android IPv4 STA/AP、Android↔Python LAN 路径的正确性和低资源基础。

## 13. 计划变更控制

本计划是实施约束，不是僵化教条。只有在新代码事实、平台证据、测试结果或项目级架构原则证明原计划不可行/次优时，才可调整。调整必须：
- 说明原决策、反证和新方案；
- 评估协议、资源、兼容性、安全和迁移影响；
- 更新本文及治理事件记录；
- 保持阶段顺序与退出门槛可追溯；
- 不得通过修改计划降低既定验收要求来“让阶段通过”。


### 阶段 0 审计补充 0.13：字段级 Writer / Resource Owner 初步清单（2026-12-04）

本节是当前控制面核心字段与资源族的源码级初步清单；不是全仓库所有业务状态字段的最终穷尽清单。对未完成全局搜索/反向引用的项目明确标记待补齐，不得据此宣布阶段0通过。

#### Android 控制状态字段

| 状态/字段 | 当前写入者/写入点 | 当前同步与所有者 | 审计结论 |
|---|---|---|---|
| LanPathLifecycle.currentSnapshot / Path Generation | LanPathLifecycle.reconcileCompletePlan()；TrackingService 的 refreshLanChatListenerPathPlan() 在 lanPathReconcileLock 下调用，并经 lanDispatchGate.withPathWrites() 发布 | Lifecycle + GenerationRegistry；受 Path Write Gate 保护 | 已确认完整路径计划的单一逻辑写入点，必须保留 |
| lanChatListenerPathPlan / lanChatPathPlanReady | refreshLanChatListenerPathPlan() 的同一 Path Write publication | TrackingService；lanPathReconcileLock + Path Write Gate | 与 Path Snapshot 同事务发布；不得拆成两个独立提交 |
| wifiLanFingerprint | 至少 5 个写入位置：初始化/Callback 注册、retireActivePrimaryListenerForRestart()、refreshWifiLanTransport()、Listener start 快照/初始化相关路径 | rescueLock 只覆盖部分写入；字段没有独立唯一 Writer | 分散写入；需要迁移为 Observation Snapshot 派生字段或 Coordinator-owned state |
| lastPeerRouteGeneration | registerNetworkCallback() 初始化赋值；refreshPeerRoutesForNetworkChange() 更新 | volatile 字段；TrackingService | 两个写入入口，且依赖 buildNetworkSnapshot() 即时读取；应并入带 revision 的观察/路由状态 |
| 默认 Network / Capabilities / LinkProperties / Interface candidates | Callback 与多处刷新方法分别即时读取 ConnectivityManager、NetworkInterface | 无统一 Snapshot Owner | 同一事件可多次采集、跨时刻不一致；阶段1应定义不可变 Observation Snapshot |
| Transfer credentials fingerprint / Listener Map | refreshLanTransferTcpListener() 更新 fingerprint，并通过 lanTransferListenerLock 修改 TCP Listener Map | TrackingService + 独立 Path Resource Owner | 资源所有权独立且有 Gate；仍缺统一 Desired/Actual Reconciliation 入口 |
| Peer Route / verified peer maps | Peer challenge/response、网络变化失效流程、Peer Route refresh | ConcurrentHashMap + generation/version 字段；TrackingService | 协议认证状态必须继续与网络观察状态分离；具体字段全量 Writer 清单待补齐 |

#### Android 资源族 Owner 与副作用

| 资源族 | 创建/发布入口 | 撤销/关闭入口 | 当前边界 |
|---|---|---|---|
| Chat Primary UDP | startRescueListener()：先发布 Listener Instance/Owner，再由 worker 创建、绑定并发布 Socket/Lease | retireActivePrimaryListenerForRestart()、closeLanChatIngressSocket()、Service Destroy | Listener Instance + PathVersion/Owner/Lease；物理 Socket 操作在 Gate 外 |
| Chat Secondary UDP | startSecondaryLanChatListener()：Instance reservation → worker 创建 Socket → bind → Lease 注册 | stopSecondaryLanChatListener()、cleanupRetiredLanPathResources()、Service Destroy | 每条路径独立 Instance/Owner/Generation；每路径 worker；重试任务需单独审计 |
| Transfer TCP | refreshLanTransferTcpListener() 创建 Owner/Listener，先发布 Map reservation，再 start() | stopLanTransferTcpListener()、cleanupRetiredLanPathResources()、closeLanTransferResources() | 每 Path Identity 独立 Owner；start/bind 失败回滚；与 Chat 资源隔离 |
| Pairing Control Host | refreshLanTransferPairingControlHost() | 对应 stop/retire 与 closeLanTransferResources() | 独立 Host Map/Owner；完整字段/线程入口表仍需反向核对 |
| Transfer Discovery | refreshLanTransferDiscovery() | 对应 stop/retire 与 closeLanTransferResources() | 独立 Discovery Map/Owner；announce 属协议/发现副作用，不等于 Listener 生命周期 |
| NetworkCallback pair | registerNetworkCallback() | onDestroy() unregister | 当前注册/注销缺共同 Observer Owner 与 pair 状态机；静态竞态已记 GOV-013 |
| Hotspot Receiver | registerLanHotspotStateReceiver() | onDestroy() unregister；注册后检查 Destroy 并补偿 | 单一 Startup 注册入口，当前保护较完整 |

#### Python 网络与资源 Owner

| 模块 | 网络事实/路径来源 | 资源生命周期 | 定时/轮询边界 |
|---|---|---|---|
| chat.py UDP | get_subnet_broadcasts() → enumerate_ipv4_paths() 仅用于发送目标；接收端不绑定具体路径 | udp_listener() wildcard 0.0.0.0 bind，异常后固定 sleep 重试；socket 在 finally 关闭 | 未发现 OS 网络事件订阅或 Path Generation |
| rescue2.py UDP | enumerate_ipv4_paths() 主要用于广播目标；本机 IP/接口辅助函数另有系统命令/文件 fallback | udp_listener() wildcard bind；异常后 sleep 重试；finally 关闭 | 未发现 Listener 路径事件协调；ARP/全网段扫描是显式设备发现业务，不应误算成接口轮询 |
| server2.py UDP | 广播目标使用 get_subnet_broadcast()；UDP 接收端 wildcard bind | udp_listener() wildcard bind；异常后 5/10 秒 sleep 重绑；finally 关闭 | 无路径 Owner/Generation/OS 网络事件协调 |
| Python Transfer Host/Runtime | enumerate_ipv4_paths() → select_transfer_path() | TransferListenerRuntime 的 RLock 管理单个 TCP Server；同路径保留、变化 stop-then-rebind、无路径 fail-closed | Host 默认每 3 秒 service.refresh()；仅显式 opt-in 运行 |
| Python Outbox Worker | 消息账本 due-peer 查询 | 协议 Worker 管理消息重试，不拥有 Network Interface/Listener | 约 1 秒唤醒是协议恢复成本，不是接口枚举扫描 |

#### 本轮确认的架构边界

1. Android Path Lifecycle 已有单一逻辑写入权；新 Coordinator 应复用它，不创建第二套 Path Generation。
2. wifiLanFingerprint、lastPeerRouteGeneration 和多处即时系统读取是下一阶段应收敛的网络观察状态。
3. Chat/Transfer 资源必须保留独立 Owner；统一的是 Desired/Actual 对账和资源操作调度，不是资源本身。
4. Python Chat/Rescue2/Server2 当前 wildcard UDP listener 与 Transfer path-bound TCP runtime 是两种不同生命周期；不能把 Transfer 的安全边界误认为主 UDP 已有路径隔离。
5. Android 每条 Chat Secondary 路径创建独立 worker；资源预算必须以实际准入路径数、失败重试任务数和 Transfer Listener 数计算，不能只按“一个 Service”估算。
6. Python Transfer Host 3 秒轮询仅在 opt-in host 启动时存在；Outbox 约 1 秒唤醒单独归入协议层，两者必须分别测量。

#### 阶段 0 尚缺的最终证据

- 对整个 TrackingService 与 Android LAN 相关类执行字段写入/读取反向审计，补齐 Pairing、Discovery、Peer Route、retry token、observer 字段全部 Writer。
- 对所有 Executor、Handler Runnable、ScheduledFuture、Timer、Thread、Socket、ServerSocket、BroadcastReceiver、NetworkCallback 做创建/发布/取消/关闭配对表。
- 为 Chat Secondary retry、Transfer Listener start/bind 晚完成、Service Destroy、同代 Path Generation 重复 refresh 设计可控屏障测试。
- 从 Python chat.py、rescue2.py、server2.py 及 Transfer Host 分别统计空闲线程、socket、定时唤醒、接口枚举次数；Outbox、ARP 扫描和业务 Beacon 独立记账。
- 在普通单 STA、STA+AP、多接口、无 LAN、快速 churn 五种基线下形成实际资源测量；当前没有可引用的完整实测数据，禁止填写推测数字。
- 将源码事实、静态风险、待验证推断、未知项分栏，形成阶段0正式报告与独立审查清单。

状态：阶段0仍 IN_PROGRESS。本节不授权阶段1，也不授权运行时代码修改。


### 阶段 0 审计补充 0.14：Secondary Retry 调度器队列与任务身份（2026-12-04）

#### 已确认的源码事实

- Android 只有一个 Service 级单线程 ScheduledExecutorService：lanChatScheduler，线程名 LanChat-Scheduler。
- 调度入口 scheduleLanChatTask() 每次直接调用 schedule()，没有保存返回的 ScheduledFuture，也没有按 taskName/path identity 建立 pending-task registry。
- Secondary Listener 在 receive loop finally 中，如果路径仍 current 且 Instance 仍为当前实例，会调用 scheduleSecondaryLanChatListenerRetry()。
- scheduleSecondaryLanChatListenerRetry() 以 fingerprint 维护 failure attempt，并按 5s × 3^n、最大 300s 计算延迟；调度 Runnable 捕获 PathVersion，执行时检查 Service Destroy、PathVersion、计划仍包含路径、且当前没有 Instance。
- 新 Listener 由网络事件提前启动时，没有显式取消同一路径此前排入 scheduler 的旧 retry。旧任务执行时通常因当前 Instance 存在而 no-op；但如果新 Listener 在旧任务到期前又失败并移除 Instance，旧任务可能在新失败的退避窗口之前启动 Listener。
- Primary Listener 的 retry 与 Secondary 不同：Primary 使用 Handler + pendingLanChatListenerRetry 单一 Runnable 身份，具备取消、替换和对象身份校验；不能把 Primary 的保护视为 Secondary 已具备同等语义。
- lanChatScheduler 的 Executors.newSingleThreadScheduledExecutor 底层使用无界延迟任务队列；当前没有可见的队列容量上限、按路径去重或任务合并机制。

#### 风险定性

这是已确认的静态调度设计缺口，不是已复现故障。PathVersion 校验能阻止旧路径代际任务污染新代际，但不能阻止同一 PathVersion 内旧 retry 任务提前触发新一轮尝试。该问题与此前 Primary retry 竞态修复不同，也与 Service Destroy 后 scheduler.shutdownNow() 的总体清理不同。

影响边界：主要是 Secondary Listener 故障恢复节奏与调度队列积压；当前没有证据表明它会撤销其他路径 Owner 或直接破坏 Chat/Transfer 协议状态。

#### 必需的确定性故障注入

1. 同一 PathVersion 的 Secondary Listener 第一次失败，排入长延迟 retry R1。
2. 网络事件在 R1 到期前启动 Listener B。
3. Listener B 在 R1 到期前再次失败，排入更长延迟 retry R2。
4. 推进虚拟时钟至 R1 到期、R2 尚未到期，断言不得启动第三个 Listener。
5. 同一 Identity 退役并重新加入（新 PathGeneration）时，旧任务必须无副作用。
6. Service Destroy 与任务已出队/正在执行交错，断言不创建新线程/Socket。
7. 大量路径 churn 下测量 scheduler 队列最大深度、任务数、线程数和唤醒次数；验证每个 Path Identity/Generation 最多只有一个有效 retry。

#### 架构要求

统一 Reconciler 不应复制现有“每次失败就 schedule 一条 Runnable”的方式。应由每个资源 Owner 保存一个可替换/可取消的 retry operation token 或 deadline；新 Listener 成功接管、路径 Generation 变化、资源关闭时撤销旧 token。调度器只负责唤醒到期操作，不能拥有资源状态。普通单路径无故障快路径不得创建 retry task。

状态：阶段0仍 IN_PROGRESS；需要把 Secondary Retry 与 Primary Retry 的语义差异纳入最终 Writer/Owner/Timer 清单和资源预算。

### 阶段 0 审计补充 0.15：异步任务与资源创建/撤销配对（2026-12-04）

本节是隔离分支当前源码的静态审计记录；不代表故障已在设备上复现。

#### Android：已确认的资源配对

| 资源/任务 | 创建与发布 | 撤销/关闭 | 审计结论 |
|---|---|---|---|
| Primary Chat UDP | Primary Listener Instance/Owner 先发布；worker 创建 DatagramSocket、绑定后发布 Socket/Lease | Primary handoff 撤销 Owner/Lease；Service Destroy 先关 Gate、撤销全部 Owner，再关闭 Socket、interrupt/join worker | 复用现有 Instance + Owner + Lease + Generation；不要另建 Listener 生命周期 |
| Secondary Chat UDP | 每 PathVersion 先 install Instance reservation；worker 创建 Socket，Owner 校验后 attach，bind 后在 Path Write Gate 下注册 Lease，再启动 receive loop | finally/路径退役/Destroy 撤销 Owner/Lease，关闭 Socket，按对象身份移除 Instance | 创建、发布、回滚、关闭配对较完整；每准入路径有一个 worker。已知缺口仍是同代际旧 retry deadline 未取消 |
| Transfer TCP | TrackingService 创建 Owner/Listener，先放入 path-keyed Map reservation，再在 Gate 外 start/bind；Listener 内部再次检查 Owner 在 bind 前后仍 active | 路径退役先从 Map 摘除并 revoke Owner，随后 close；Service Destroy 统一 revoke 后 close；Listener close 关闭 ServerSocket、活动 Socket、Executor 并 join accept worker | 晚完成保护已在 Owner 与 Listener 内双层存在；复用当前资源 Owner，不需要第二个 token 层，但仍需屏障测试证明并发时序 |
| Pairing Control Host | 每路径独立 Owner/Host；start 创建 transport server，bind 后再次检查 closed/Owner | close 撤销 Owner、关闭 transport、取消并清理待配对会话 | 独立 Owner/Host 边界合理；其 transport 内部线程/Socket 配对仍需纳入下一轮底层实现反向核对 |
| Transfer Discovery | 每路径独立 Owner；start 创建 UDP Socket、bind、检查 Owner 后发布 receiver/thread 并 start | close 先标 closed/revoke Owner，再关 Socket、join worker；runLoop finally 也关闭 receiver | 有明确晚完成检查和幂等 close；周期 Beacon 属发现业务，不应误算成接口轮询 |
| NetworkCallback pair | registerNetworkCallback() 分别创建并注册 default 与 all-Wi-Fi callback | onDestroy() 后段分别 unregister；注册失败尝试回滚两者 | 仍缺共同 Observer Registration Owner/状态机；与 GOV-013 的并发注册/Destroy 静态风险一致，不因本轮资源配对审计而降级 |
| Hotspot Receiver | 单一 Startup 入口注册，发布字段后复查 serviceDestroyed | onDestroy unregister；若 Destroy 先发生，注册线程自行补偿 unregister | 当前比 Callback pair 完整；仍要保留 Destroy-before-return 故障注入 |
| LanChat Scheduler / Maintenance Executor | Service 字段初始化时创建；Scheduler 为单线程 ScheduledExecutorService，Maintenance 为有界单线程 Executor | onDestroy 分别 shutdownNow；待执行的 Store closer 等待 Executor 终止 | Scheduler 的生命周期有总关闭，但其任务没有统一可撤销句柄；Secondary retry 风险见 0.14 |
| Chat 持久化/发送/ACK/探测/IO Executors | Service 创建多个有界 Executor；各自承接明确工作车道 | onDestroy shutdown/shutdownNow；Store 在独立 closer 中等待所有相关 Executor 终止后关闭 | 队列和线程池边界存在；不能把不同协议车道合并成网络 Reconciler 资源 |
| Startup / Listener / Store closer Threads | Startup Thread、Primary/Secondary Listener worker、Store closer、Transfer Store closer 在各自生命周期入口创建 | Startup interrupt；Listener close socket + interrupt/join；Store closer 等待 Executor/Listener drain | 这些是按需线程而非统一常驻线程池；需要测量 teardown 等待上界及异常退出路径 |

#### Android：本轮重要确认与边界

1. Secondary Listener 的创建顺序是 reservation → Socket attach → bind → Lease publication → ingress context capture → receive loop；每个阶段均检查 Service Destroy、PathVersion、Instance 身份或 Owner。失败 finally 会撤销 Lease/Owner、关闭 Socket、按对象身份移除 Instance。当前已知的确定性缺口仍是 retry task 身份，不是 Listener 本体没有 Owner。
2. Transfer TCP 采用先发布 reservation、后 start/bind 的顺序，目的是让 Service/Path retirement 能找到并撤销 Owner。LanTransferTcpListener.start() 在 bind 后再次检查 Owner；如果 Destroy/retire 在 bind 期间发生，start 会失败并关闭候选 ServerSocket。Pairing Host 与 Discovery 也有 bind 后 Owner/closed 检查。
3. onDestroy() 先关闭 Dispatch Gate 并撤销 Path Owners，然后关闭 Transfer/Chat ingress，再 shutdown Executors，延后关闭 SQLite Store，最后注销 Receiver/NetworkCallback。该顺序有意让 Store 晚于已接受任务关闭；本轮未发现证据足以将其判定为已发生的资源泄漏。
4. NetworkCallback pair 仍是本轮明确保留的 Observer 生命周期风险：注册和注销没有共同状态机，Startup 与 Self-heal 可并发调用注册方法；必须单独做屏障测试，不能用 Hotspot Receiver 的较完整补偿流程代替。
5. 不应把 Service Destroy 时的总撤销能力误认为每个异步任务都有可替换 operation token。当前 scheduleLanChatTask() 不保留 ScheduledFuture；任务队列中的同代际旧 Secondary retry 仍可能提前触发。

#### Python：进程级资源边界

| 模块/资源 | 创建与发布 | 关闭/停止 | 当前结论 |
|---|---|---|---|
| chat.py UDP Listener | udp_listener() 循环创建 UDP Socket，wildcard bind 0.0.0.0 后发布全局 UDP_LISTENER_SOCKET | 异常路径 finally 清空同一 Socket 的全局引用并 close，固定 sleep 后重建 | 进程级无限重试循环；没有显式 stop Event、外部 close/join 或 OS 网络事件路径协调 |
| rescue2.py UDP Listener | 同样循环创建 wildcard UDP Socket，发布全局引用并启动恢复 Worker | finally 清空引用、close 并记录诊断，异常后固定 10 秒重试 | 与 chat.py 同类；接口枚举用于广播目标，不是 Listener 生命周期 |
| server2.py UDP Listener | 循环创建 wildcard UDP Socket，发布全局引用并启动恢复 Worker | finally 清理全局引用并 close；异常后 5/10 秒重试 | 与前两者同类；当前属于进程级 daemon/service 生命周期 |
| Python Outbox Recovery Worker | _start_v2_recovery_retry_worker() 用进程内 singleton flag 启动 daemon Thread；Worker 周期等待并处理 due-peer | 异常返回会清 singleton flag；正常路径预期无限运行，没有显式 stop/join API | 协议 Worker，不是网络接口观察器；约 1 秒唤醒独立计入协议资源预算 |
| Python Transfer TCP | Host 显式 opt-in；Service 创建 TransferListenerRuntime；Runtime 创建 Server；Server 创建 accept Thread 与有界 Executor/活动连接 | Host finally service.close()；Runtime stop-then-rebind；Server close Listener/活动连接、join accept Thread、shutdown Executor | 资源配对最完整；3 秒 refresh 只属于显式启动 Host，不能据此推导 Chat/Rescue2/Server2 具备相同路径管理 |

#### 本轮静态风险、未知项与禁止推断

- **已确认源码事实**：Android Transfer Listener/Pairing/Discovery 的 Owner 在 bind 后仍有有效性检查；Secondary Chat Listener 有 Instance reservation 和多阶段身份校验；Python 三个主 UDP Listener 以进程级循环方式重绑。
- **静态风险**：NetworkCallback pair 的注册/注销所有权未原子化；Secondary retry 没有 ScheduledFuture/按路径去重；Python 主 UDP Listener 与 Outbox Worker 缺少显式进程内停止接口。
- **尚未复现**：Transfer bind 与 Destroy/Path retirement 交错导致残留资源；Secondary retry R1/B/R2 提前恢复；Callback pair 重复注册/残留。
- **未知**：Python 主进程真实启动线程拓扑、进程管理器是否提供外部强制停止、Dispatcher 内部线程/队列关闭语义、Android 各路径 churn 下的实际线程/Socket 峰值、各 OEM 回调注册行为。
- 不得将 daemon=True 视为完整关闭协议；它只改变进程退出时的线程行为，不等于资源有序撤销。
- 不得把 Python 进程级重绑循环直接迁移到 Android；也不得把 Android 每 PathVersion 的 Owner 模型未经适配地复制到 Python 进程模型。

#### 复用决策（本轮）

- 保留 LanPathLifecycle 的唯一 Path Generation 写入权。
- 保留 LanPathResourceOwner、Chat Listener Instance/Runtime/Lease、Transfer 各资源独立 Owner/Map，以及现有 Dispatch Gate。
- 新控制面只补 Observation Snapshot/revision、统一 Desired/Actual 对账与异步操作结果回投；不接管各资源内部 Socket/Thread 生命周期。
- retry token 应由对应资源 Owner 持有并可撤销；Scheduler 只负责 deadline 唤醒。
- Python 先定义进程级 Network Observation/Listener Supervisor 契约；三个主 UDP 服务是否共用实现，需先厘清它们不同的进程托管/停止语义，不能为“统一”而强行合并。

#### 阶段 0 后续必需验证

1. Callback pair：Startup/Self-heal/Destroy 三方屏障交错，验证每个成功注册的 callback 恰好 unregister。
2. Secondary retry：同 PathVersion R1 → 网络事件启动 B → B 失败排 R2 → R1 到期时不得启动第三个 Listener；再覆盖 PathGeneration 退役重加和 Destroy。
3. Transfer TCP/Pairing/Discovery：在 bind 前、bind 中、bind 后、worker start 前后分别插入屏障，与 Owner revoke/Service Destroy 交错；断言无残留 Socket/Thread/Map reservation。
4. Python 主 UDP：注入 bind/recv 异常、socket 外部关闭、进程停止；验证全局 Socket 引用、重试等待、恢复 Worker 与 Dispatcher 的退出/恢复语义。
5. 资源预算必须分开记录 Android Service 常驻资源、每 PathVersion 资源、故障 retry 资源、Python 进程级 Listener、Transfer opt-in 资源、Outbox 协议 Worker、ARP 扫描与 Beacon 业务成本。

状态：阶段0仍 IN_PROGRESS。本节不授权阶段1，不授权运行时代码修改、AP wildcard接入或生产同步。

### 阶段 0 审计补充 0.16：Python Dispatcher 与 Pairing Transport 关闭语义（2026-12-04）

#### Python BoundedPacketDispatcher

- lan_p2p_core.py 的 BoundedPacketDispatcher 是惰性启动：第一次 submit 时才创建 ACK、Peer、Message 三条 daemon worker；三条队列均有界，容量默认分别为 64、64、128。
- 类提供 close(timeout_seconds=1.0)：设置 closed Event 并逐个 join worker；worker 在 closed 且队列排空后退出。
- chat.py、rescue2.py、server2.py 各自创建模块级 Dispatcher，但本轮在三个入口文件与共享类中均未找到 _V2_PACKET_DISPATCHER.close() 调用点。
- 因此当前可确认的是“有关闭 API，但进程入口没有显式调用”；不能据此断言进程退出后仍有存活线程，因为这些 worker 是 daemon，进程退出会结束它们。准确风险是正常停服/模块化重启时缺少可验证的队列 drain 与 worker join 生命周期。
- 队列容量有界，饱和时 submit 返回 False，由协议发送方重试；这是有界拒绝，不应为了网络控制面而改为无界队列。

#### Python 各入口的启动/停止边界补充

- chat.py 独立模式将 udp_listener 放入 daemon Thread，HTTPServer 在主线程 serve_forever；KeyboardInterrupt 路径只打印退出信息，没有显式 server.shutdown/server_close，也没有停止并 join UDP Listener 或关闭 Dispatcher。
- rescue2.py 将日志接收与 UDP Listener 分别放入 daemon Thread，然后主线程进入交互式 main；KeyboardInterrupt 调用 sys.exit，未发现显式停止/Join 这些网络 worker 或 Dispatcher 的统一关闭路径。
- server2.py 的完整进程托管仍需结合 start_server()、部署 service unit 和信号处理进一步核实；当前只确认 UDP Listener 自身是无限重试循环。
- 以上属于进程级停止语义缺口，不等同于 Android Path Owner 问题。后续 Python Supervisor 应先提供 stop Event、当前 Socket close 唤醒 recv、Dispatcher drain/join、HTTP server shutdown/close（适用时）及 worker join，再考虑统一抽象。

#### Android Pairing Control Transport 关闭语义补充

- LanTransferPairingControlTransport.Server 使用独立 ServerSocket、Accept Thread、最多 2 个工作线程及容量 8 的有界队列；close() 设置 closed、关闭 ServerSocket 与活动 Socket、shutdownNow worker pool，并 join Accept Thread 最多 1.5 秒。
- 与 LanTransferTcpListener 不同，Pairing Server.close() 没有 awaitTermination worker pool；活动 Socket 被关闭后，工作线程应退出，但本轮没有证明 close 返回时所有 worker 已终止。
- 上层 PairingControlHost 会关闭 transport 并撤销 Owner；其资源逻辑所有权仍然正确。这里是关闭完成语义/可观测性差异，不应误判为 Owner 失效或已发生泄漏。
- 需要在故障注入中分别断言“Socket 已关闭”“Accept Thread 已退出”“Worker Pool 已终止”，不可只用 close() 返回作为全部资源已排空的证据。

#### 复用与实施边界

- Python 直接复用 BoundedPacketDispatcher 的三车道有界队列，不重写消息分发器；只补进程 Supervisor 的生命周期调用契约。
- Android 继续复用 PairingControlHost/Transport 的独立资源边界；若未来需要可观测 drain，应在 transport 本身暴露终止状态/等待接口，不由网络 Coordinator 越权管理其内部线程。
- 阶段 0 必须先确定 server2.py 的 systemd/进程管理器停止契约，以及各 Python 模块是否需要支持进程内 stop/restart；不能把 daemon 线程当作正常的可重启生命周期。

状态：阶段0仍 IN_PROGRESS；尚未进入运行时代码修改。


### 阶段 0 审计补充 0.17：Android ↔ Python 多端路径信息协同（2026-12-04）

本项将多端路径协同明确为项目级 Network Awareness（网络感知）的跨设备增强能力，并纳入 TS-NET-01 阶段0审计；它不是独立于网络感知之外的第二套系统或独立控制面。基本原则是“端内独立感知，端间协同增强”：Android 与 Python 各自完整观察和管理本端网络及资源，同时通过认证会话交换最小路径事实、协同完成定向验证并共享验证证据。

#### 一、双层架构：端内独立，端间协同

**端内独立能力（任何协调端不可用时仍成立）**
- Android 独立观察 Android Network/Capabilities/LinkProperties、Wi-Fi STA/SoftAP、接口和本地 Socket/Listener 生命周期；独立维护 Android Path Generation、Resource Owner、Chat/Transfer 资源。
- Python/Linux 独立观察自身接口、地址、路由、Socket 和进程生命周期；独立维护自己的 Listener、Transfer Runtime、Dispatcher 与本地路径状态。
- 任一端离线、重启、HTTP 控制服务不可达时，另一端不得因此停止本地网络感知、Listener 或已验证 LAN P2P。
- 各端保留平台适配器，不把 Android API、Python/Linux 接口枚举或服务端轮询模型泄漏到跨平台核心。

**端间协同能力（共享事实，不共享资源所有权）**
- 通过认证的设备会话/控制通道交换网络能力、路径候选、端点观察、路径验证结果、路径失效/恢复事件和有限质量事实。
- 对端信息用于补充本地候选与定向验证；不能直接覆盖本地 OS 观察，也不能直接创建本地 Socket/Listener。
- 每端独立判断自己是否仍持有相应 Path/Socket/Lease；一端撤销资源不能替另一端撤销其本地资源。
- Server2/Rescue2 可作为离线缓存、设备会合点和路径信息中继，但不是 LAN 路径真实性的权威判定者，也不是正常 LAN 快路径的必经节点。

#### 二、路径协同数据模型（设计候选，阶段0先核实现有字段）

跨端交换应区分以下对象，禁止把它们压成一个 online 状态或一个 IP 字段：
1. **Device Capability**：稳定设备身份、协议版本、支持的传输/适配器类型、可接受的会话方式；不包含凭据明文。
2. **Local Path Observation**：由某一端本地 OS 观察产生，包含本地 path fingerprint（仅本机稳定语义）、接口/传输类型、地址/CIDR、Network/接口状态、观测时间、revision。原始本地 fingerprint 不直接要求另一平台生成相同值。
3. **Advertised Endpoint Candidate**：某设备在某路径上愿意接受验证的端点候选，包含地址/端口/传输、适用范围、产生端、观测时间和 TTL。它只是候选，不是可达证明。
4. **Remote Endpoint Observation**：接收端真实收到 UDP/TCP 会话时观察到的对端地址/端口，记录观察者、传输类型、方向、时间与关联会话。HTTP 代理来源地址不得冒充 UDP endpoint。
5. **Peer × Path Verification**：绑定双方设备身份、双方各自的本地路径标识、实际 endpoint、Listener/Socket generation、双向认证挑战结果、验证时间和 Lease 到期时间。验证只对这对设备、这条路径和该 generation 有效。
6. **Path Quality Evidence**：业务自然流量产生的 RTT、ACK 成功/超时、重试、失败原因与样本窗口；样本不足时不产生质量评分。
7. **Path Lifecycle Event**：candidate added/changed/expired、verified、degraded、unreachable、recovered 等带 revision/时间的事件，重复与乱序可幂等处理。

每条跨端事实至少需要：schema_version、device_id、source_instance_id、revision、observed_at、expires_at/ttl、source、confidence/evidence_type。路径绑定还需双方身份、传输方向、path generation/lease；具体字段命名应在阶段1协议契约评审后冻结，本节不直接授权修改协议。

#### 三、必须保留的信任与可达边界

- local_ip、CIDR、接口名、Wi-Fi SSID/BSSID、网络类型、同网段判断，只能作为候选/诊断证据；不得直接升级为可发送 route。
- source_ip 若来自 Cloudflare、HTTP 代理或反向代理，只能记录为控制通道来源诊断；不得作为 UDP 路由目标或设备实际 LAN 地址。
- udp_source_ip 仅能来自真实 UDP 接收路径上的 Socket 对端观察，并必须绑定接收端、端口、传输和时间；NAT/代理下它也只代表该次观察到的外部映射，不自动证明反向可达。
- 单向收到 hello、单向广播可见、Socket bind 成功、HTTP 在线、服务端保存了路径报告，均不能单独建立 Peer × Path verified。
- 提升为可用直连 route 必须完成设备身份认证与双向挑战/回包，并绑定确切 path identity/generation/endpoint；Lease 过期、generation 变化或路径撤销后必须重新验证。
- 对端上报不能要求本地盲目连接未经验证的地址；跨端路径报告必须走认证会话，按字段最小化并限制 TTL，避免将局域网地址长期暴露或复用到错误设备。

#### 四、Android 与 Python 的协同闭环

建议闭环为：

本端 OS 事件 → 本端完整 Observation Snapshot → 本端 Path/Generation 更新 → 向认证会话发布增量事实 → 对端合并为远端候选 → 对端定向验证 → 双方交换验证结果 → 各自更新 Peer × Path Route Lease → Chat/Transfer/Command 按用途选择路径 → 实际 ACK/失败/RTT 反馈各自感知层

其中：
- 每端的 Snapshot/Path Generation 仍由本端唯一写入者维护；跨端同步只传递事实和验证证据，不直接写入对端本地 generation。
- 同一物理网络在 Android 与 Linux 上可能表现为不同接口名、Network handle、地址或 fingerprint；跨端应建立显式 peer-path binding，而不是假定双方 fingerprint 字符串相等。
- 一端发现新路径，可以通知对端“有候选变化”；对端需按自身接口与策略决定是否探测，不得让一次远端事件触发全接口扫描。
- 路径变化只使相关 Peer × Path binding 失效或待验证，不应清空所有 peer 路由；路径恢复只重验受影响的 binding。
- Chat、Transfer、Rescue2 Command 可消费同一验证事实，但保持各自协议、队列、资源 Owner、授权与幂等语义；文件传输不能因为 Chat route verified 就跳过独立文件授权/会话协商。

#### 五、Server2/Rescue2 在多端协同中的定位

- Server2 可接收并保存经认证的设备网络报告、设备能力、最后观察到的 endpoint、revision/TTL 和 command feedback；必须区分“设备报告的本地候选”与“Server2 实际观察到的 UDP source endpoint”。
- Rescue2 可将已知设备的路径摘要用于管理界面、选择目标和触发定向验证；不能仅凭设备上报 CIDR 判定同 LAN。
- 若 Android 与 Python 当前有可达认证 LAN 路径，双方应可直接协商并传输，不要求先经过 Server2；Server2 不可用不能破坏本地 LAN 快路径。
- 跨 NAT/子网时，双方可通过主动出站认证会话或受控中继交换路径信息；广播不承担 NAT 穿透职责。没有任何可达会话/中继时必须如实标记 unreachable。
- 服务端保存的路径信息是有 TTL 的协同缓存，不是永久路由表；设备重启、source instance 变化、revision 回退或 TTL 过期都需要重新确认。

#### 六、阶段0新增审计任务与验收问题

1. 盘点 Android 现有网络报告字段、上报时机、服务端数据库字段、Server2 UDP source 记录、Rescue2 读取/展示/使用路径，区分报告值、服务端观察值和双向验证值。
2. 盘点 Python 端是否有独立本地 Path Snapshot、接口变更事件、Peer × Path 状态，以及与 Android 当前 LanNetworkPath / RouteBinding 语义的映射缺口。
3. 追踪 Android↔Python 直连 hello/ack、ACK endpoint 校验、Transfer/Pairing/Discovery 是否共享或误用路径身份；确认当前互通是否依赖 Server2、固定端口或固定网段假设。
4. 盘点 Server2 作为路径会合/缓存时的设备身份、revision、TTL、重启清理、旧报告覆盖和代理 source_ip 误用风险。
5. 设计 Android↔Python 双向拓扑矩阵：普通 Router、无互联网 Wi-Fi、Android 热点、STA+AP、双网卡、多子网、VPN/代理、单向可见、客户端隔离、路径切换/恢复；逐项区分本地独立可用性和跨端协同结果。
6. 故障注入：过期/乱序/重复路径报告、设备重启 instance 变化、对端只单向可达、NAT endpoint 改变、服务端不可用、认证会话中断、路径 generation 变化时旧验证回包晚到。
7. 资源验收：协同信息只在事件变化或必要租约刷新时增量同步；普通单路径 LAN 快路径不增加常驻线程、周期接口扫描、广播风暴、每包 HTTP 或多路径 fan-out。

#### 七、明确不允许的架构退化

- 不建立“中央网络服务”作为 Android/Python 本地 LAN 通信的硬依赖。
- 不让 Android 只负责采集、Python 只负责决策，或反过来；两端都必须具备完整的本地独立能力。
- 不把远端 Path Snapshot 直接复制为本地 Path Snapshot，也不跨设备复用 Path Generation、Socket Lease 或 Owner token。
- 不用 CIDR、相同 SSID、IP 可 ping、服务端 HTTP source_ip 或单向 UDP 收包替代双向认证。
- 不因路径协同而将 Chat、Transfer、Rescue2 Command 合并为一个数据面。
- 不在本阶段修改生产协议、运行时代码或生产分支；先完成字段盘点和现状差距报告。

状态：阶段0仍 IN_PROGRESS。此补充扩大审计范围，不代表跨端协同协议已冻结，不授权阶段1、运行时代码修改、AP wildcard接入或生产同步。

### 阶段 0 审计补充 0.18：Android 网络报告、Server2 存储与 Python 本地路径能力字段追踪（2026-12-04）

本节只记录当前隔离分支代码的静态事实；字段存在不代表已经形成跨端路径协同协议。

#### 一、Android 上报侧

- TrackingService.buildNetworkSnapshot() 生成的报告网络对象包含 transport/network_type、local_ip、subnet_prefix、interface_name、可选 gateway_ip、has_internet、validated、network_subtype、changed_at、network_generation 等字段。
- buildNetworkSnapshot() 的主要输入是当前 default Network 的 capabilities/link properties；它是默认网络报告快照，不等同于 Chat/Transfer 当前完整多路径 PathSet，也不代表所有 STA/AP/多 Wi-Fi 路径都已上报。
- sendReport() 将 buildNetworkSnapshot() 放入 report 的 network 对象，再补充 wifi_ssid、wifi_bssid、wifi_rssi；报告可能附带 nearby_wifi 扫描结果，但附近 AP 扫描不是本机可用路径或 Peer 可达证明。
- 当前报告字段没有看到跨平台统一的 source_instance_id、path_revision、endpoint_candidate 列表、Peer×Path 双向验证 Lease 或 path lifecycle event；network_generation 是 Android 本机快照代数，不应直接跨端复用。
- 因此 Android 已有网络诊断报告和本机 PathSet 两套事实来源，但报告侧尚不能代表完整的跨端路径协同状态。

#### 二、Server2 HTTP 报告落库与 UDP 观察

- server2.py REPORTS_COLUMNS 已有 local_ip、source_ip、network_type、network_subtype、network_subnet_prefix、network_interface、network_transport、network_validated、network_changed_at、has_internet 等列；save_report() 对 network.subnet_prefix 做 IPv4 CIDR 规范化，接口名/transport 等字段做类型与长度限制。
- HTTP report handler 将 client_addr[0] 作为 source_ip 传给 save_report() 并写入报告数据；代码注释明确指出 HTTP client_addr 可能是 Cloudflare Tunnel/反向代理地址，不应作为设备 last_valid_ip。
- Server2 的 UDP Listener 在真实 UDP 接收时从 recvfrom 的 addr[0] 记录 udp_source_ip 到 ALL_DEVICES_STATUS；这是实际 UDP 接收端观察到的来源地址，和 HTTP source_ip 语义不同。
- 本轮检查的 REPORTS_COLUMNS 中有 source_ip，但没有独立 udp_source_ip 列；udp_source_ip 目前作为运行时设备状态字段维护，不能把 reports 表中的 source_ip 当作它的持久化替代。
- Server2 更新 last_valid_ip 时优先取设备报告的 local_ip，其次才使用此前 UDP 实测来源地址，再其次保留旧 last_valid_ip；这是一种展示/控制兼容字段，不是经双向验证的 Peer×Path RouteBinding。
- 部分管理/目标匹配逻辑把 source_ip、udp_source_ip、network.local_ip 作为设备候选地址集合。后续必须按用途拆分：HTTP 诊断来源、设备自报地址、UDP 接收观察地址、经过双向验证的可用 route；不能将候选地址集合整体提升为可发送路由。

#### 三、Python 本地路径能力

- lan_p2p_network_paths.py 提供 IPv4InterfacePath（interface_name、address、prefix_length、broadcast_address）和 enumerate_ipv4_paths()；通过 psutil 读取本地接口 up 状态与 IPv4 地址，结果确定性排序；psutil 不可用或枚举失败时返回空结果，不猜测 /24。
- 该模块是本地接口候选快照/广播目标工具，不包含 OS 网络事件订阅、Path Generation、接口变更 revision、Peer×Path 验证 Lease 或资源 Owner。
- lan_p2p_core.py 的 v2 packet schema 支持 peer.hello、peer.ack、chat.message、chat.ack、fragment 等；peer.hello 可带 listen_port 和 capabilities，peer.ack 可带 listen_port。当前 schema 没有跨平台 Path Snapshot、双方 path identity、source_instance_id/revision、endpoint observation provenance 或 Peer×Path lease 字段。
- Python 的 peer hello/ack 与真实 UDP recvfrom 地址可为未来协同提供认证握手基础，但仅有设备级 hello/ack 和 listen_port 并不足以描述多接口/多路径上的双向验证关系；必须核对处理器如何把 addr、sender identity、接口候选与持久化 Peer 记录绑定。

#### 四、当前字段映射初判

| 语义 | Android 当前来源 | Server2 当前存储/观察 | Python 当前能力 | 缺口/限制 |
|---|---|---|---|---|
| 本机网络类型/地址/CIDR | default Network Snapshot | reports 表 network_* / local_ip | IPv4InterfacePath 本地接口枚举 | Android 报告不是完整多路径 PathSet；Python 没有对应事件代数 |
| 接口标识 | interface_name | network_interface | interface_name | 跨 OS 名称不可直接比较，不能当共享 Path ID |
| 设备自报地址 | network.local_ip | local_ip | 本地 IPv4InterfacePath.address | 只能作候选，必须带来源/时间/TTL |
| HTTP 对端来源 | Android 不直接决定 | reports.source_ip = HTTP client_addr[0] | 不适用 | 可能是代理地址，不能作为 UDP route |
| UDP 对端观察 | Android Listener 收包路径内有实际 Socket 来源 | ALL_DEVICES_STATUS.udp_source_ip（实时状态） | recvfrom addr 可观察 | Server2 当前 reports 表无独立 udp_source_ip 列；需区分实时与持久化 |
| 本机路径代数 | network_generation（默认网络报告）及内部 PathGeneration | 未见等价持久化列 | 未见 | 只能本机使用，不能跨端共用 |
| Peer×Path 验证 | Android RouteBinding/Lease | 未见等价服务端持久化模型 | v2 hello/ack + Peer 记录 | 需核实/补足路径级绑定，不得用 peer-wide online 替代 |

#### 五、阶段0接续审计

1. 继续追踪 Android v2 hello/ack 实际报文中的 sender identity、listen_port、Ingress Context、接收 Socket/PathVersion、ACK 返回路径及 RouteBinding 写入，确认是否已有 Android↔Python 的真实 Peer×Path 验证闭环，而不是只根据 schema 推断。
2. 追踪 Python server2/chat/rescue2 的 hello/ack 处理器如何持久化 Peer、使用 recvfrom addr、选择出站接口和发送 ACK；确认 peer record 是否仍为 peer-wide，还是已有可验证的 path-scoped binding。
3. 追踪 Server2 report schema/状态快照/UI/命令目标解析对 local_ip、source_ip、udp_source_ip、last_valid_ip 的全部用途，形成用途分离清单；不得直接删除旧兼容字段。
4. 明确 Android 报告 default Network 与本机完整 PathSet 的差异，设计是否需要事件驱动的增量 path report；不得为上报而额外扫描所有接口或周期 HTTP 轮询。
5. 只有上述调用链确认后，才能冻结 Android↔Python 的最小互通字段和兼容版本策略。

状态：阶段0仍 IN_PROGRESS。以上为字段级静态追踪初步结果；尚未证明完整 Android↔Python Peer×Path 协同闭环，也未授权协议或运行时代码修改。


### 阶段 0 审计补充 0.19：Android v2 Peer HELLO/ACK 端到端调用链（2026-12-04）

本节基于隔离分支运行时代码审计基线 3f94cfb810fa0247d84251bba218ea45ee7a3d86（TrackingService.java Blob 42b94d5f778d8e567b11dfa28399823b935f502e），并对照生产分支 TrackingService.java Blob 8be30a62c67033284ff141fd04ce508866f11101。本次追踪的 HELLO/ACK 关键区段一致；LanChatDispatchContext、LanChatPathRegistry、LanChatStore 相关文件 Blob 在两分支相同。

#### 一、发起 HELLO 与本端路径上下文

- sendPeerHello() 生成随机 nonce，并将该 nonce 绑定到 PendingPeerChallengeIngress：本地 path fingerprint、具体 DatagramSocket 对象、Listener Generation、Resource Lease ID。发送前要求 LanChatDispatchContext.isCurrent()，实际 UDP 出站还经过 sendLanUdpPacket() 的 Dispatch Context/Gate 校验。
- HELLO 报文携带 sender_peer_id、sender_peer_type、service_id、nonce、listen_port=8888、challenge_only、network_scope、capabilities=["chat.text","chat.ack"]。主 Listener 与 Secondary Listener 的 network_scope 构造入口不同；该字段不是 source_instance_id、path revision 或跨端 Path ID。
- 普通发现向当前路径的子网广播地址发送到 8888/8887/8889/8890；定向挑战将 nonce 额外绑定 expected peer ID 和精确 endpoint（IP+port）。listen_port 是报文能力提示，实际回包目标以接收 UDP datagram 的真实 source address/port 为准。
- 接收循环在 Listener 建立后捕获一次 LanChatDispatchContext，包含 Service Epoch、Path Fingerprint、Listener Role、Listener Generation、Socket、Runtime Lease、PathVersion 和 Resource Owner；后续异步处理携带该不可变上下文，不在回调时猜测当前路径。

#### 二、收到 HELLO：只记录观察，不立即授予可信路由

- UDP 帧先经 LanP2pProtocol.decode() 的 v2/HMAC 校验。处理器拒绝空 sender、自己发来的 sender、空 nonce 和不支持的 source port。
- peer.hello 收到时使用 packet.getAddress()/getPort() 作为真实 UDP 观察端点，先调用 LanChatStore.observePeer()。该方法把 HELLO 作为 suspect/观察事实；若 endpoint 或 network_scope 变化，会清除旧 verified 标记，不会因为单向 HELLO 自动续租。
- 异步任务在写入前后复核原 Ingress Context。若接收角色是 BROADCAST_INGRESS，它是 receive-only；只有同一 PathVersion 下存在当前 UNICAST Lease，才可捕获独立的回复上下文。随后 peer.ack 通过同路径 UNICAST Context 回发到实际观察到的 source IP/port。
- 普通 HELLO（challenge_only=false）在回 ACK 后，还会向该来源发起一次反向定向挑战；challenge_only HELLO 只回复 ACK，不继续挑战，避免 ping-pong。

#### 三、收到 ACK：严格 nonce、路径和 endpoint 绑定后才提升路由

- BROADCAST_INGRESS 只允许 peer.hello；peer.ack 必须从当前 UNICAST ingress 到达。
- LanPeerChallengeAckPolicy 校验挑战仍在 pending、原挑战 Ingress 记录存在、ACK 当前接收上下文与原 nonce 的 path/socket/generation/resourceLeaseId 完全匹配、Ingress Context 仍 current、sender 非空且非本机、source port 合法。
- 定向挑战还要求 sender peer ID 与 expected ID 相同，并且 ACK 的真实 source IP/port 与 expected endpoint 完全一致。广播发现 nonce 则允许多个通过共享密钥认证且持有该 nonce 的 Peer 在短窗口内分别应答；这属于多 Peer 发现语义，不是定向挑战。
- ACK 进入控制执行器后再次检查 Ingress Context，LanChatStore.upsertPeer() 先持久化 endpoint、path fingerprint、listener generation、service instance 和 120 秒租约，但先将 verified_route_admitted=0。
- 随后 LanChatPathRegistry.recordVerifiedPeer() 在同一 Registry 锁内检查当前 UNICAST Listener、真实 site-local IPv4 endpoint、精确 Socket 和 Generation，再写入内存 Peer×Path Route；之后 markPeerRouteRegistryAdmitted() 通过数据库条件更新将持久化提示提升为可复用状态。最后再次检查 Context，才更新 peer-wide compatibility cache、释放挑战等待者并恢复该 Peer 的 Outbox。
- 因此 Android 端已有真实的“认证 HELLO 观察 → 反向 nonce 挑战 → 匹配 ACK → 持久化 → 精确 Listener/Path Registry 准入 → RouteBinding 可用”链路；单向 HELLO、Socket bind 成功或数据库单独写入均不足以成为可信路由。

#### 四、已确认的多路径持久化差距

- LanChatPathRegistry 的内存结构是 peerId → pathFingerprint → PeerRoute，可同时保留同一 Peer 的多条本机路径；每条 Route 绑定 UNICAST Listener Generation，Route Lease 120 秒，发送前可通过 RouteBinding 再验证。
- 但 LanChatStore 的 lan_peers SQLite 表主键仍是单一 peer_id；upsertPeer() 使用 CONFLICT_REPLACE，每个 Peer 只能持久化一个 endpoint/path fingerprint/generation/service instance。不同路径的后续验证会覆盖先前持久化路径；observePeer() 也只按 peer-wide endpoint/network_scope 更新单行。
- 这不否定内存中多 Path RouteBinding 的正确性，但意味着 Android 当前“内存多路径、持久化单路径”语义不对称：进程重启后无法从该表恢复同一 Peer 的全部已验证路径；旧路径是否仍可用需重新发现/验证。此项是源码结构事实，尚未证明造成现场消息失败。

#### 五、跨端协同字段缺口与当前结论

- Android HELLO/ACK 目前没有交换 source_instance_id、path revision、对端本地 Path ID、双方 Path Generation 或跨端 Peer×Path Lease ID；本地 Path Fingerprint/Generation 通过 ingress context 保留在 Android 本机，不会作为可直接复用的远端资源身份。
- 当前报文有 network_scope 与 capabilities，但它们不足以描述双端各自的路径身份、真实端点观察来源、双向验证关联和路径生命周期 revision。
- Android 的单端路径验证基础较完整；但跨端统一数据模型和双端对等的 Path Binding 尚未形成。尤其不能把 Android 本地 Path Fingerprint 直接要求 Python 端生成相同值。

状态：Android HELLO/ACK 首轮静态调用链已完成；SQLite 多路径持久化差距已确认。未执行专门双端故障注入或真机矩阵；未修改运行时代码、测试或协议；阶段0仍 IN_PROGRESS。



### 阶段 0 审计补充 0.20：Python chat.py / Rescue2 / Server2 Peer HELLO/ACK 调用链（2026-12-04）

本节基于隔离分支代码：chat.py Blob a52f3fec6ee8e3d13955513bd99b5cc168c4c87c、rescue2.py Blob 80817b4dfb5b5e39d197c0d627440f62950abaab、server2.py Blob 72b4709d5a78583af022e0e034a161dc44978d91、lan_p2p_core.py Blob 4a88d97316b09e64662001592de1b902d457549c。本轮只读，未修改 chat.py（继续遵守只读约束）。

#### 一、三端共用的协议与处理流程

- 三个 Python 进程均调用 lan_p2p_core.py 的 encode_packet()/decode_packet()，v2 envelope 通过共享 RESCUE_SECRET 的 HMAC-SHA256 认证；schema 检查 sender/target peer ID、nonce、listen_port 和 capabilities 的类型/范围。
- chat.py、rescue2.py、server2.py 的 _handle_authenticated_v2_packet() 采用相同握手模式：收到 peer.hello 后从 recvfrom() 的 addr[0]/addr[1] 取真实 UDP source endpoint，调用 record_peer(..., status="suspect")；持久化成功后才向原 addr 回 peer.ack。普通 HELLO 再触发一个绑定 expected peer ID + IP + port 的反向 challenge_only=True HELLO，避免挑战循环。
- 收到 peer.ack 后调用 complete_peer_challenge()；只有挑战 nonce 存在、未过期且匹配其保存的 expected peer/endpoint（若该挑战为定向挑战）时，SQLite 事务才将 Peer 状态设为 active，并消费定向 nonce。成功后唤醒该 Peer 的 Outbox 恢复工作。
- remember_peer_challenge() 默认 TTL 5 秒（函数允许范围 1–30 秒）；定向挑战保存 expected peer ID/IP/port，启动广播挑战只保存 nonce。广播 nonce 在短 TTL 内允许多个 Peer 分别响应；定向 nonce 会被消费，阻止重放。

#### 二、Python 路径事实与持久化范围

- 三个进程的 UDP Listener 都是 wildcard bind（0.0.0.0）；收到的数据报能获得真实 UDP 对端 addr，但处理器没有把该包关联到接收网卡身份、接口 Path ID、Socket Generation 或 Resource Owner。
- lan_peers 表的主键为 (receiver_scope, peer_id)；每个服务作用域内每个 Peer 只有一条 endpoint_ip/endpoint_port/lease/status 记录。record_peer() 和 complete_peer_challenge() 都更新这一条 peer-wide 行，没有 path-scoped 子表或本机 Path Generation 字段。
- 报文携带的 network_scope、capabilities 在 schema 中允许，但 record_peer() 当前没有将它们作为可查询的路径验证维度持久化；也没有 source_instance_id、revision、endpoint observation provenance 或 Peer×Path Lease 字段。
- send_startup_peer_beacon() 在 Listener bind 后一次性发 HELLO；chat.py/Rescue2 可枚举本机 IPv4 接口的广播地址，Server2 当前启动广播使用 limited broadcast。出站仍通过 wildcard socket 的 sendto()，没有按具体接口执行 SO_BINDTODEVICE/IP_UNICAST_IF 路径绑定。
- 定向挑战及 ACK 回包均使用同一个 wildcard socket：ACK 回到本次 recvfrom addr；反向挑战发往观察到的 addr。这证明 Python 使用真实 UDP 收包来源，而不是 HTTP source_ip；但不能证明操作系统实际选择的出站接口与收包接口相同，也没有保存可复核的双向本机 Path Binding。

#### 三、当前可确认的边界

- Python 端已经具备共享密钥认证、随机 nonce、定向 peer/endpoint challenge、真实 UDP source endpoint 观察、持久化激活和 120 秒 Peer Lease；不是“没有握手”或“完全信任广播”。
- 但 Python 的认证结果是服务作用域内 peer-wide endpoint 记录，不是 Peer×Path route。多网卡环境中同一 Peer 的新 endpoint 会覆盖旧 endpoint；当前模型不能持久化同一 Peer 的多条独立路径，也无法按本地 Path Generation 撤销单一路径。
- wildcard socket 的出站路由由 OS 路由选择；当前代码没有把 challenge/ACK 与具体接口绑定。该点是静态结构限制/待动态验证风险，不代表已复现错误接口出站。
- chat.py、rescue2.py、server2.py 的握手代码高度相似，公共核心在 lan_p2p_core.py；后续应优先复用该核心，而不是为三个入口分别再建一套握手状态机。

#### 四、Android↔Python 当前协同结论

- Android：内存层有 Peer×Path RouteBinding、精确 Ingress Socket/Generation/Lease 校验；SQLite Peer Directory 仍是 peer-wide 单行。
- Python：Peer Directory 与 nonce challenge 均为 service-scope + peer ID 维度，没有本地 Path Identity/Generation、Socket Lease 或 Peer×Path 子表。
- 两端目前能通过共享 v2 HMAC/nonce 机制发现对方并做双向挑战；Android 一侧可将结果绑定到本机具体 Path，Python 一侧只能记录 peer-wide endpoint。因此现状属于“设备级互通 + Android 局部路径级验证”，尚不是双方对等、可恢复的跨平台 Peer×Path 协同闭环。
- 当前报文缺少跨端协同所需的 instance/revision/双方路径身份/endpoint observation provenance/双方 Lease 关联；不应直接在现有 network_scope 字段上堆叠这些语义。

状态：Python 三个入口及公共核心的 HELLO/ACK 静态调用链首轮完成；未执行多网卡双向抓包或故障注入；未修改运行时代码、测试、依赖或协议；阶段0仍 IN_PROGRESS。下一步继续追踪 Server2 的 source_ip、udp_source_ip、local_ip、last_valid_ip 全部引用和用途。



### 阶段 0 审计补充 0.21：Server2 地址字段全用途追踪（2026-12-04）

本节基于隔离分支 server2.py Blob 72b4709d5a78583af022e0e034a161dc44978d91 的全部 68 处字段命中及相关调用链。结论按“存储/诊断、设备匹配、目标选择、实际 UDP 发送、UI 展示”区分；字段同名不代表语义相同。

#### 一、字段来源、持久化与生命周期

| 字段 | 当前来源/写入 | 持久化 | 当前语义与限制 |
|---|---|---|---|
| local_ip | 设备 HTTP report 的 network.local_ip；save_report() 规范化前仅做字符串读取，写入 reports.local_ip；运行时状态同时保留 | reports 表有 local_ip | 设备自报的本机地址候选，不是 Server2 实测可达端点；可能是设备另一网卡/旧网络的地址 |
| source_ip | HTTP handler 将 client_addr[0] 传入 save_report() 并写入 reports.source_ip / ALL_DEVICES_STATUS.source_ip | reports 表有 source_ip | HTTP 连接对端地址；Cloudflare Tunnel/反向代理场景可能是代理地址，不能当作设备 UDP endpoint |
| udp_source_ip | UDP listener / authenticated packet handler 从真实 recvfrom addr[0] 写入 ALL_DEVICES_STATUS | 当前 reports schema 无独立 udp_source_ip 列；主要是运行时状态 | 本次 UDP 入站观察到的来源地址；不是本机路径身份，不证明反向可达，不保证 NAT 映射长期有效 |
| last_valid_ip | HTTP report 状态合并时依次选择设备 local_ip、此前 udp_source_ip、此前 last_valid_ip；不从 source_ip 取值 | 当前主要在 ALL_DEVICES_STATUS；不是 reports 独立列 | 兼容展示/管理 IP 提示；混合了设备自报与历史 UDP 观察，未绑定来源类型、path、generation 或独立 TTL |

- save_report() 对 local_ip 写入 reports.local_ip，对传入 source_ip 写入 reports.source_ip；reports 表的 network_* 字段另存 transport、interface、subnet prefix、validated 等报告信息。
- HTTP 报告 handler 在保存成功后更新 ALL_DEVICES_STATUS：source_ip=client_addr[0]；local_ip=network.local_ip；last_valid_ip 优先采用当前 local_ip，其次此前 udp_source_ip，再其次旧 last_valid_ip。HTTP source_ip 被显式排除在 last_valid_ip 计算之外，这是正确的来源隔离。
- UDP listener 在真实 UDP 收包处理时更新 udp_source_ip=addr[0]；HTTP report 合并时保留此前 udp_source_ip。当前未看到按 path、generation、观察时间或 TTL 清除该字段的完整机制。
- get_local_ip() 是 Server2 自己的出口/本机地址检测，300 秒进程内缓存；它不是 Android 设备的 local_ip，也不能拿来替代设备端 Path Snapshot。

#### 二、所有用途分类

**1. 设备身份匹配与目标解析**
- resolve_target_devices(target_ip) 对设备逐一构造候选集合：source_ip、udp_source_ip、network.local_ip；用户传入 IP 与任一字段相等即可匹配 device_id。
- 该函数被 /api/control 的 HTTP_SUPPORTED_ACTIONS 目标解析调用。source_ip 若是多个设备共享的代理出口地址，单 IP 可能匹配多个 device_id；这属于静态匹配歧义风险，不代表已现场误选。
- /api/chat_history 构造 devices_by_id 时优先使用 source_ip，其次 udp_source_ip，再其次 network.local_ip；随后把 {device_id, ip} 返回前端。buildSelectorHtml() 将 dev.ip 作为复选框 value；sendChat() 把所选 IP 列表作为 /api/control 的 target_ip；因此 HTTP source_ip 会进入聊天 UI 的目标标识/设备匹配链。活动 Android Peer 快照可覆盖部分 IP，但不保证所有设备始终有 active peer 记录。
- 结论：source_ip 可用于 HTTP 诊断和历史来源展示，但不应与设备自报 local_ip、UDP 实测 udp_source_ip 共用一个无类型“设备地址候选集合”作为身份匹配键。

**2. UDP 目标选择与实际发送**
- resolve_device_udp_route(info, server_ip) 当前只读取 udp_source_ip；仅做 IPv4 地址类别过滤（拒绝 loopback/link-local/multicast/unspecified），返回 observed_udp_target。它不读取 source_ip/local_ip，也不检查 Peer HELLO/ACK 状态、challenge nonce、路径绑定、观察时间或 TTL。
- /api/control 的 smart_send(target_ip=all) 对设备快照调用 resolve_device_udp_route()，把返回的 observed_udp_target 加入 remote_ips，再通过 send_udp_broadcast(cmd_prefix, ip) 对该 IP 的 UDP 8888 端口发送控制报文。代码注释说明这是跨网段尝试，但该分支只依赖“曾经真实收到 UDP 包”的地址观察。
- 因此 udp_source_ip 虽然来源比 HTTP source_ip 可靠，但当前被提升为实际单播候选时缺少双向挑战验证与新鲜度约束；这是源码事实与结构性风险，尚未证明已经误发或造成命令失败。
- 当 /api/control 收到显式单 IP 或 IP 列表时，smart_send() 直接把 target_ip 交给 send_udp_broadcast()；该发送入口本身不核验地址来源。它不是自动读取 source_ip，但调用方若传入代理地址，代码不会在发送边界识别其来源。
- Chat v2 的实际消息发送走 send_server2_v2_chat_from_outbox() 与 Peer Directory/Outbox，不等同于上述通用原始 UDP 控制命令路径；不得把两条数据面混为一谈。

**3. UI、状态与诊断展示**
- /api/cmd_status 的 ip 字段按 last_valid_ip、local_ip、network.local_ip、source_ip、udp_source_ip 顺序取第一个非明显无效地址，作为状态 JSON 的展示字段；该字段不是发送授权。
- 管理台设备表将 network.local_ip 作为主要展示值；source_ip 作为 PC 视角提示，遇到 127.0.0.1、0.0.0.0、172.16.x、172.17.x 等已知代理/容器地址时优先显示设备 local_ip。该代理过滤不是完整的代理地址识别器。
- 设备表的 btn_ip 取 local_ip 变量；local_ip 无效时该变量会回退到 last_valid_ip 或字面值“未知”，因此不能仅凭 btn_ip 的表达式断言它一定回退为 source_ip。实际聊天选择器使用 /api/chat_history 的 devices.ip，那里 source_ip 优先级更高。
- /api/chat_history 的设备 IP 用于 UI 目标复选框；当前活跃 Android Peer 快照会用已认证 Peer endpoint 覆盖对应 device_id 的展示 IP，但该路径仍是展示/选择输入，不应代替后端 Peer×Path 验证。

#### 三、当前已存在的正确隔离与未闭合边界

- 正确隔离：source_ip 没有被写入 last_valid_ip；resolve_device_udp_route() 明确不使用 HTTP source_ip；HTTP source_ip 在代码注释中被识别为可能的 Cloudflare/反向代理来源。
- 未闭合边界：resolve_target_devices() 和 /api/chat_history 仍把 source_ip 与设备自报/UDP观察地址合并为身份匹配/选择候选；可能造成代理 IP 冲突或错误设备选择。
- 未闭合边界：udp_source_ip 被 smart_send(all) 当作跨网段 UDP 单播候选，但未要求同一 peer 的新鲜 nonce 双向挑战、路径身份、观察时间/TTL 或失败后撤销；真实 recvfrom 只证明入站观察。
- 未闭合边界：last_valid_ip 是兼容展示字段，来源混合且无独立 provenance/TTL；不能升级为 Peer×Path route。
- 资源/协议边界：本轮不删除旧字段、不改变 Server2 旧管理能力、不修改 UDP/HTTP 协议。后续设计应新增明确的 typed endpoint/observation/verified-route 语义，并让实际发送只消费经验证且未过期的 route；旧字段继续保留兼容展示用途，直至迁移完成。

状态：Server2 四个地址字段的主要读取/写入/使用链已完成首轮静态分类；尚未完成对全部管理接口/第三方调用者的动态验证，也未做代理、多网卡、NAT endpoint 变化故障注入。阶段0仍 IN_PROGRESS。



### 阶段 0 审计补充 0.22：Server2 路径报告乱序、Peer 租约与地址缓存生命周期（2026-12-04）

本节继续追踪 0.21 中确认的地址字段生命周期。依据 server2.py 同一审计 Blob 72b4709d5a78583af022e0e034a161dc44978d91、lan_p2p_core.py Blob 4a88d97316b09e64662001592de1b902d457549c，以及 Android report.network 当前字段结构。以下是静态源码事实与结构风险，不代表已经复现设备现场故障。

#### 一、HTTP 报告乱序与运行时状态覆盖

- 单条和批量 report handler 都在服务端接收时重写 received_at 为当前 server time，再调用 save_report()；客户端原始 timestamp 仍可写入 reports 历史记录，但没有用它与当前 ALL_DEVICES_STATUS 的 network_generation/revision 做单调比较。
- 数据库保存成功后，handler 从 ALL_DEVICES_STATUS 取 prev_info，保留部分 cloud_logs/udp_source_ip/last_chat，再直接以本次 item/data 覆盖 ALL_DEVICES_STATUS[dev_id]；未检查本次客户端 timestamp、Android network_generation 或 source_instance 是否比当前快照更新。
- save_report() 的 queue_id 幂等命中分支会返回 True；HTTP handler 随后仍继续用本次请求数据更新 ALL_DEVICES_STATUS。若旧离线队列中的网络报告晚于新报告到达，旧 network.local_ip、subnet_prefix、interface_name、network_generation 等可能覆盖当前运行时状态。该覆盖链是静态可确认的，现场是否发生待动态验证。
- 当前 reports 表有历史 timestamp/received_at 与 raw_json，但未见 source_instance_id/path_revision 的独立列，也未见按设备/实例/revision 拒绝旧快照的条件写入。

#### 二、UDP 来源地址与 Peer Lease 生命周期脱节

- udp_source_ip 在真实 UDP 接收处理时更新为 addr[0]，并在后续 HTTP report 合并时保留；当前它只在 ALL_DEVICES_STATUS 内存状态维护，没有 reports 独立列，也未发现显式清除或独立过期逻辑。
- Python lan_peers Peer Lease 为 120 秒，list_known_peers()/list_known_peer_snapshot() 会按 lease_expires_at 过滤 active Peer；但 resolve_device_udp_route() 不查询 lan_peers，也不检查 Peer status/lease，只读取 ALL_DEVICES_STATUS.udp_source_ip 并做 IP 类别过滤。
- 因此 Peer Directory Lease 过期、设备重启、NAT 映射改变或 Server2 长时间未收到新 UDP 包时，旧 udp_source_ip 仍可能被 smart_send(all) 当作跨网段单播候选。该行为不受 120 秒 Peer Lease 约束。
- udp_source_ip 也不是 path-scoped：没有接收接口、Path ID、Socket Generation、观察时间或 challenge_id。它只能表达“最近一次运行时状态所保留的 UDP 来源地址”，不能作为长期可信 route。

#### 三、last_valid_ip / source_ip 的重启与保留语义

- last_valid_ip 只在 report handler 的内存合并逻辑中生成：当前设备自报 local_ip 优先，其次之前的 udp_source_ip，再其次之前 last_valid_ip；HTTP source_ip 不参与。未发现该字段的 TTL、generation 或显式撤销逻辑。
- source_ip 作为 reports 表字段持久化 HTTP client_addr[0]，但 udp_source_ip 和 last_valid_ip 没有独立 reports 列；本轮未发现 Server2 启动时从 reports 表重建 ALL_DEVICES_STATUS 的逻辑。Server2 进程重启后，运行时地址状态需等待新的 HTTP/UDP 输入重新建立；历史 reports.source_ip 不能替代 UDP 观察。
- 当前 Android report 的 network_generation 作为 network JSON 的一部分进入 raw_json，但 Server2 未提取并执行 generation 单调校验；没有 source_instance_id，因此无法区分同一 device_id 的不同 Android Service/进程实例。
- Python complete_peer_challenge() 的 nonce TTL 与 Peer 120 秒 Lease 只保护 Python Peer Directory 激活；它们不会自动给 Server2 ALL_DEVICES_STATUS.udp_source_ip 添加相同的租约或 Path 生命周期。

#### 四、阶段0生命周期结论与故障注入要求

**已确认的静态事实**
1. Server2 当前有两类状态：SQLite reports 历史记录/HTTP source provenance，以及内存 ALL_DEVICES_STATUS 地址提示；两者不是统一的路径状态仓库。
2. Peer Directory 的 120 秒 Lease 与 udp_source_ip/last_valid_ip 的有效期独立。
3. report 写入运行时快照按请求到达顺序覆盖，不按客户端 network_generation 或 timestamp 防止旧报告回退。
4. Server2 重启不会从 reports 表自动恢复完整的 udp_source_ip/last_valid_ip 观察状态（本轮未发现重建逻辑）。

**必须加入的确定性故障注入**
- 先发送 generation=N 的新网络报告，再延迟发送 generation=N-1 的旧离线队列报告；确认旧报告不得覆盖当前路径事实。
- 对同一 queue_id 重放旧报告；确认幂等 DB 命中不能把旧网络快照重新写成当前状态。
- Peer 120 秒 Lease 到期但 ALL_DEVICES_STATUS.udp_source_ip 仍存在；确认它不能继续被当作已验证跨网段 route。
- 设备重启但 device_id 不变，source_instance_id 变化；旧实例晚到报告与旧 UDP endpoint 不得覆盖新实例状态。
- UDP source 从 endpoint A 切换到 B，之后延迟到达来自 A 的旧消息；确认 endpoint provenance/时间/挑战关联能阻止路径状态回退。
- Server2 重启后只恢复可持久化的设备报告事实；不得把历史 source_ip/last_valid_ip 当作新鲜 UDP route。
- HTTP source_ip 为 Cloudflare/反向代理共享地址时，目标匹配不能将多个设备合并为一个 Peer；管理台展示与发送端点必须分离。

状态：Server2 地址字段的主要生命周期与乱序覆盖风险已完成首轮静态追踪；以上动态故障注入尚未执行。阶段0仍 IN_PROGRESS。



### 阶段 0 审计补充 0.23：跨平台故障注入矩阵与资源预算门槛（2026-12-04）

本节冻结阶段0应覆盖的拓扑/故障场景和资源红线。它是测试设计与验收门槛，不表示本轮已执行动态故障注入，也不授权修改测试或运行时代码。

#### 一、跨平台拓扑与故障注入矩阵

| 场景 | 必须覆盖的动作/方向 | 预期路径状态与行为 | 关键证据/禁止行为 |
|---|---|---|---|
| 普通 Router Wi-Fi，有互联网 | Android↔Android、Android↔Python、Python↔Android 双向发送/ACK | 首次发现后完成双方认证与定向验证；双方只在各自本机路径上登记 route | 记录双方 path/generation/endpoint/Lease；不得依赖 Server2 中转或额外周期扫描 |
| Wi-Fi 已连接但无互联网 | 断开 WAN，保持同一 LAN，重复双向发现/聊天/ACK | LAN P2P 继续工作；互联网验证失败不得清除仍有效的 LAN route | 不得把 has_internet=false 等同 LAN 不可达；不得要求 HTTP/Cloudflare 在线 |
| Android 热点 AP | 热点主机、一个或多个客户端；分别验证 AP→STA 与 STA→AP | 发现入口可 receive-only；回复/挑战必须解析同 PathVersion 的 UNICAST 能力；双向验证通过才升级 | 记录 AP ingress 与 unicast reply lease；不得把单向收到广播当成双向 route |
| Android STA+AP 并存 | 同时保留 STA 与 SoftAP，分别建立/撤销其中一条路径 | 同一 Peer 可有独立 Peer×Path binding；STA 变化不得误清 AP binding，反之亦然 | 验证 generation/Lease 隔离；禁止跨路径借用 Socket/Owner |
| Python/Linux 双网卡 | 两接口同时 up，交换两个子网的 HELLO/ACK，改变默认路由 | 必须能识别每次收包/出站实际使用的本机路径；不同接口不得合并成一个 peer-wide route | 抓包/Socket 绑定证据；不得只凭 wildcard recvfrom addr 推断出站接口相同 |
| 多子网/路由器互联 | Android 与 Python 分处不同子网，分别测试可路由与不可路由 | CIDR 仅生成候选；只有特定 endpoint 双向挑战成功才能直连 | 不得按同网段、网关或 CIDR 自动提升 route；无路由时明确不可达/使用可选中继 |
| VPN/代理/Cloudflare | 开关 VPN、HTTP Tunnel/反向代理；制造 source_ip 与 UDP endpoint 不同 | HTTP source_ip 只用于 HTTP 来源诊断；UDP route 只能来自经认证的真实 UDP endpoint 与双向验证 | 不得将 source_ip 用作 UDP 目标；不得让代理出口 IP 匹配多个设备身份 |
| 客户端隔离 | AP/router 开启 client isolation，测试广播可见、单向 UDP、双向失败 | 单向可见保持 SUSPECT/CANDIDATE；不得建立可发送 route；允许走独立会合/中继路径 | 必须记录 challenge timeout/reject；不得把“发现设备”报告为“可互通” |
| 非对称可达 | A→B 可达、B→A 不可达；再交换方向 | 只允许成功完成双向挑战的 Peer×Path 变为 VERIFIED；失败方向不能继承另一方向授权 | ACK 必须匹配 nonce、Peer ID、endpoint 和本机 ingress path/generation |
| endpoint/NAT 变化 | 同一 Peer 从 endpoint A 切换到 B；旧地址仍可被发包但已失效 | B 重新挑战成功后建立新 binding；A 过期/撤销，不得继续复用旧 Lease | 记录观察时间、endpoint provenance、Lease 到期；禁止只保留 last-seen IP |
| 网络切换/路径撤销 | STA→AP、AP→STA、Wi-Fi→蜂窝、接口 down/up、默认路由变化 | 只撤销受影响 Path 的 RouteBinding/Listener；无关路径和 Peer 保持有效 | 旧异步 retry、旧 ACK、旧 generation 必须 fail-closed；不得全局清空无关路径 |
| Android Service/Python 进程重启 | 保持 device_id，改变 source_instance/service epoch；重放旧 nonce/旧 ACK | 旧实例 Lease/nonce 不可复用；重启后重新验证本机路径和对端 endpoint | 必须区分 device identity 与 source_instance；不得复用旧 generation/Owner |
| Server2/Rescue2 不可用 | 停止 Server2、断开 Cloudflare、关闭 HTTP 会合点；LAN 保持 | 已验证 LAN 快路径继续收发；新发现可走本地 LAN；跨网中继不可用时明确降级 | 不得将中央服务变成 LAN P2P 硬依赖；不得每包请求 HTTP |
| 报告乱序/重复 | 新 generation=N 先到，旧 N-1/重复 queue_id 后到；重复设备重启前报告 | 旧报告不能覆盖当前 Path Snapshot；重复报告不得刷新旧路径 Lease | 以 source_instance + revision/monotonic generation 做条件写入；不得只按 HTTP 到达时间覆盖 |
| UDP 来源租约过期 | Peer Lease 到期但旧 udp_source_ip 仍留在状态缓存；之后尝试群发 | 过期 endpoint 不得作为可信 route；需要重新挑战或退回广播/HTTP策略 | udp_source_ip 必须有 provenance/observed_at/TTL，并与 Peer×Path Lease 联动 |
| Server2 重启 | 重启后恢复 reports 与 Peer DB；不恢复旧内存 udp_source_ip | 历史 HTTP source_ip/local_ip 只作报告事实；不得自动恢复为已验证 UDP route | 重启后重新观察/验证；禁止将 last_valid_ip 直接提升为 route |

#### 二、所有场景共同的验证不变量

1. 路径状态至少区分 CANDIDATE / CHALLENGE_PENDING / VERIFIED / STALE / REVOKED；单向 HELLO、SSID、CIDR、接口 up、Socket bind 成功、HTTP 在线均不能直接进入 VERIFIED。
2. VERIFIED 必须绑定稳定设备身份、双方本机 Path Identity/Generation、真实 UDP endpoint、challenge/ACK 关联和有效 Lease；两端各自保存自己的 Generation/Socket/Owner。
3. 新路径验证失败不得破坏仍有效的旧路径；路径撤销只影响对应 Peer×Path binding。
4. Chat、Transfer、Rescue2 Command 可以复用路径验证事实，但不得共享业务授权、消息收件人集合、队列或幂等账本。
5. Server2/Rescue2 仅为可选会合点/缓存/中继；服务离线不得破坏普通 LAN 快路径。
6. 所有负向测试都必须确认“不错误升级 route”，不能只看是否发现 Peer 或是否发出 UDP。

#### 三、资源预算与普通单路径快路径红线

| 资源项 | 普通单路径 LAN 快路径要求 | 多路径/复杂拓扑要求 |
|---|---|---|
| 常驻线程 | 不新增常驻线程；优先复用现有 Handler/Executor/BoundedPacketDispatcher | 若确需新增，必须证明不能复用现有执行器，并给出上限、退出与 join 语义 |
| 接口扫描 | 不增加周期接口扫描；网络事件驱动，必要快照只在事件/显式操作时采集 | 扫描必须按需、节流、可取消；不得在每个 Peer/每包路径中枚举接口 |
| UDP 广播 | 不增加常态广播频率或重复 fan-out；沿用一次性发现与有限恢复 | 首次候选发现后优先定向挑战；候选数、重试数和总包预算必须有硬上限 |
| HTTP | 不增加每包 HTTP 或 LAN 快路径对 Server2 的依赖 | 只在会合、缓存、跨网中继或报告时使用；离线时明确降级 |
| 挑战/重试 | 单路径只对真实候选发起必要挑战；失败使用有界退避/Lease | 按 Peer×Path 维护独立状态；不得跨路径复用 nonce、endpoint 或退避状态 |
| 队列/内存 | 所有任务和待验证候选有界；过期项可清理；无无界增长 | 按 path/peer 分区且总容量受控；候选上限待测量确定 |
| 数据库写入 | 不逐包写 Path Snapshot；仅状态变化、挑战完成和必要租约更新写入 | 增量更新、幂等和条件写入；不得用全表重写/每秒刷新代替事件模型 |
| 日志 | 记录状态变化、失败阶段和关联 ID；不逐包刷屏、不记录密钥/消息正文 | 多路径日志必须带 peer/path/generation/endpoint provenance，且限频 |
| 电量/CPU/流量 | 稳态普通 LAN 不得因协同增加可测的周期唤醒/扫描/广播 | 复杂拓扑成本必须可测量、可解释、可配置，并能在无需求时停止 |

#### 四、资源测量方法与预算冻结规则

- 先建立现有普通单路径基线：进程/线程数、稳态 CPU、唤醒/定时任务、UDP 包数、接口枚举次数、HTTP 请求数、内存、日志增长量。
- 再在相同设备、相同拓扑、相同运行时长下比较候选；至少区分启动发现窗口、稳态空闲、消息发送、路径切换/恢复四个阶段。
- 普通单路径新增常驻线程、周期接口扫描、每包 HTTP、无界广播、无界队列均为硬性拒绝项，不以平均 CPU 低为理由豁免。
- 多路径候选上限、挑战窗口、TTL、退避参数和资源数值预算必须由基线与测量数据确定；本阶段不虚构固定数值。
- 所有资源测量必须区分 Android 与 Python/Linux，不能用一端数据代替另一端，也不能把模拟器资源结果当成真机/OEM功耗结论。

#### 五、阶段0退出门槛（尚未满足）

阶段0正式报告提交前必须完成：
1. Android 网络事件、Path Snapshot/Generation、Chat/Transfer/Pairing/Discovery Resource Owner、Retry/Backoff 全部关键调用链的事实/风险/未知清单。
2. Python chat.py/Rescue2/Server2 UDP listener、接口枚举/绑定、Peer challenge、Transfer Host、线程/Socket/数据库资源生命周期清单。
3. Android↔Python HELLO/ACK、ACK endpoint、Peer Directory、RouteBinding 的双端差异和最小共享事实边界。
4. Server2 source_ip/udp_source_ip/local_ip/last_valid_ip 的用途、报告乱序、重复、设备实例重启和 TTL 处理结论。
5. 上述拓扑/故障注入矩阵及可观测证据要求；明确哪些已有自动化测试可复用、哪些必须后续新建。
6. 普通单路径与多路径的资源预算测量方案、硬性拒绝项和未定参数列表。
7. 正式报告必须区分源码事实、静态风险、待验证推断、未知项；不能用“计划已写”替代“测试已跑”。

阶段0退出后，才可在生产权威计划中冻结阶段1领域模型与 Adapter 契约；阶段1冻结前不得改运行时代码、测试、依赖、协议或接入 AP wildcard。阶段0当前仍 IN_PROGRESS，本矩阵未执行。



### 阶段 0 审计补充 0.24：Android 网络事件/资源对账与 Python 运行资源生命周期（2026-12-04）

本轮优先核对生产权威分支当前代码。Android 生产 TrackingService.java Blob 为 8be30a62c67033284ff141fd04ce508866f11101；Python lan_p2p_core.py / chat.py / rescue2.py / server2.py Blob 分别为 4a88d97316b09e64662001592de1b902d457549c、a52f3fec6ee8e3d13955513bd99b5cc168c4c87c、80817b4dfb5b5e39d197c0d627440f62950abaab、72b4709d5a78583af022e0e034a161dc44978d91。Python 文件与隔离只读基线 Blob 相同；Android 本节只采用生产 Blob 的已复核事实。以下未运行动态故障注入。

#### 一、Android 网络事件注册与合并

1. registerNetworkCallback() 注册一对观察器：默认网络观察器（Android N+ 使用 registerDefaultNetworkCallback；旧版本使用带 NET_CAPABILITY_INTERNET 的 NetworkRequest），以及仅要求 TRANSPORT_WIFI、不要求 INTERNET capability 的 all-Wi-Fi NetworkRequest。因此 Wi-Fi 无互联网仍有独立 Wi-Fi 观察入口。
2. 默认网络 onAvailable/onLost/onCapabilitiesChanged/onLinkPropertiesChanged 触发 peer-route-refresh，并通过 Handler 以约 0.8–1.5 秒延迟合并网络上报刷新；all-Wi-Fi 对应回调触发 wifi-lan-refresh。
3. executeCoalescedMaintenance() 对 peer-route-refresh、wifi-lan-refresh、network-refresh 分别按 taskName 合并：同一类别最多一个在途 worker，执行期间的新事件最多标记一次补跑。不同类别是不同 key，允许各自排队/执行；路径资源操作再由 lanPathReconcileLock 串行化。
4. buildNetworkSnapshot() 是默认 Network 快照，不是完整 LAN PathSet。network_generation 签名包含 active Network、transport、local_ip、subnet_prefix、interface、gateway、has_internet 和 validated；因此 INTERNET/VALIDATED 状态改变也可能推进默认网络代数，即使 Wi-Fi LAN 端点未改变。
5. API 23+ 的 refreshPeerRoutesForNetworkChange() 在默认网络代数变化时不会直接清空已验证 LAN peers，而交由 Wi-Fi LAN fingerprint/PathSet 判断；API 21–22 缺少 Network-bound DatagramSocket 能力，默认网络代数变化会撤销旧 peer 并重建单一 LAN listener。该旧系统差异必须单独纳入无互联网和默认路由切换测试。
6. 注册状态目前由两个 nullable callback 字段表达，注册方法没有显式 registration lock/state enum；入口至少包括启动流程与 self-heal。未证明并发重复注册已发生，但应通过启动与自愈并发故障注入检查注册/注销交错、丢失引用、重复观察器风险。serviceDestroyed 能阻止维护任务继续执行；这不等同于已验证所有注册/注销竞态。

#### 二、Android Path Snapshot 与资源 Owner 对账

- currentLanTransferPathSet() 读取 ConnectivityManager.getAllNetworks() 中所有 Wi-Fi Network 的 LinkProperties/IPv4，再枚举未被 Network 表示的本机 LAN 接口候选；不完整快照会抛错，调用方保留最后一份完整计划，不用部分快照撤销旧路径。
- refreshLanChatListenerPathPlan() 在 lanPathReconcileLock 下构造完整 PathSet；对旧/新 Path Identity 的并集取得 lanDispatchGate.withPathWrites()，在同一写事务内调用 LanPathLifecycle.reconcileCompletePlan()、撤销退休路径的 Owner/Lease，并发布对应 lanChatListenerPathPlan。Gate 释放后才做 Socket/worker 物理清理。这是已存在的原子逻辑发布边界，应复用，不再新增第二套 Path Generation 写入点。
- Chat 主监听器仍由 Primary Listener 生命周期管理；仅计划中的非主路径创建 Secondary Listener。每个 Listener 绑定自己的 LanPathVersion、LanPathResourceOwner、Socket/Runtime Lease；STA/AP 路径资源不能跨代际借用。
- Transfer TCP、Pairing Control Host、Discovery 分别创建独立 Resource Owner，但共享同一 LanPathVersion/Lifecycle；路径退休时先在 Path Write Gate 内撤销 Owner、从 map 脱离，之后在 Gate/map lock 外 close/停止 worker。共享逻辑 Path Generation 不意味着合并各业务资源所有权。
- 资源读取存在重复：refreshLanTransferTcpListener() 先枚举并记录本机接口候选，再调用 Pairing Host 与 Discovery 刷新，随后 TCP 自己再次调用 currentLanTransferPathSet()；Pairing/Discovery helper 也各自重新取 PathSet。refreshWifiLanTransport() 会先刷新 Chat PathPlan，再触发 Transfer 刷新。因此一次 Wi-Fi 事件可能触发多次相互独立的系统 Network/接口快照读取。它是事件驱动而非周期扫描；是否造成可测成本或跨读取不一致尚未验证。
- Chat 路由缓存仍有 peer-wide 兼容层：`verifiedChatPeers`、`verifiedChatPeerSeen`、`verifiedChatPeerRouteVersions` 均以 sender Peer ID 为唯一 key，保存单个 endpoint/version；它不是多路径集合。底层 `LanChatPathRegistry` 已能保存 Peer×Path binding，但 `refreshWifiLanTransport()` 在 Wi-Fi fingerprint 改变时调用 `invalidateVerifiedChatPeers()`，一次清空全部 peer-wide 快速路由。因而即使另一个 PathVersion 未退休，其 Chat 快速缓存也不会被保留，需核实是否导致无关路径重新发现/短暂中断；这是静态结构差异，尚未动态复现。
- Transfer 功能关闭时，refreshLanTransferTcpListener() 在检查开关前仍先调用 logLocalLanInterfaceCandidates()，存在不必要的事件触发接口枚举候选；这是资源优化候选，不是功能故障。

#### 三、Android Retry/Backoff 与 Service teardown

1. Primary Listener retry 有专用 lock、唯一 pending Runnable；新 retry 替换旧 Runnable，取消时 removeCallbacks，回调执行前检查对象身份；Listener 成功启动时取消旧 retry。它具备显式替换/取消语义。
2. Secondary Listener retry 使用单线程 ScheduledExecutorService，按 Path fingerprint 记录指数退避次数，并在执行时再次验证 PathVersion、路径仍在计划中、Runtime 中没有现存 Listener；但 scheduleLanChatTask() 不保留 ScheduledFuture，也不按 taskName 去重/取消。因此同一路径的旧延迟 retry 仍可能在后续失败 retry deadline 前触发；路径代际检查只能阻止已退休 PathVersion 的任务，不能消除同一 PathVersion 上的旧定时任务竞态。该风险是静态调度结构事实，尚未复现。
3. onDestroy() 先关闭 Service Dispatch Gate 并撤销所有 Chat/Transfer Owners，再停止 Transfer 资源、关闭 UDP ingress、对 Primary worker 做有界 join、清理 Handler callbacks、关闭各 Executor/Scheduler，最后注销 NetworkCallbacks/Receiver。LAN SQLite Store 由 daemon closer 等待通信/维护 Executor 终止后再关闭。需动态验证 Secondary Listener 与 Transfer 内部 worker 的完整 join/退出时限；本轮不把调用 close 直接等同于所有线程均已终止。

#### 四、Python/Linux 网络与资源生命周期

1. chat.py、rescue2.py、server2.py 的 UDP listener 均采用 wildcard IPv4 bind（0.0.0.0），收到数据时保留 recvfrom() source endpoint，并把认证/持久化处理交给 BoundedPacketDispatcher。Socket 没有绑定到某个 NetworkInterface/本地 Path Identity；发送仍由 OS 路由选择，无法仅凭 recvfrom addr 推断回包必走同一接口。
2. BoundedPacketDispatcher 首次 submit 时惰性启动 3 个 daemon worker（ACK、Peer、Message）；队列容量分别为 64、64、128，满队列拒绝并依赖发送方重试。公共 close() 会设置 closed 并对 worker 执行有界 join，但本轮在 chat.py/rescue2.py/server2.py 中未找到对 _V2_PACKET_DISPATCHER.close() 的调用。未见显式 graceful shutdown hook；这属于资源退出路径缺口待验证，不足以断言已经发生线程泄漏。
3. 三个 Python 服务的 _retry_deferred_v2_peer_recoveries() 都使用 _V2_RECOVERY_WAKE_EVENT.wait(1.0)，每轮检查到期 Outbox Peer；这是每进程单个协议恢复 worker 的 1 秒定时唤醒/到期扫描，不是网卡扫描或网络可达性探测。不得把它误分类为 Network Awareness 的接口轮询，也不得因此忽略其空闲 SQLite 查询成本。
4. rescue2.py UDP listener 启动时调用 enumerate_ipv4_paths() 生成各接口广播候选；server2.py listener 使用 limited broadcast；chat.py 独立模式启动时计算本机子网广播。以上枚举/广播发生在 listener 启动/发现阶段，当前未发现 OS 网络事件订阅或 Path Generation 状态机。
5. UDP listener 使用 while True 重建 wildcard Socket，失败时 sleep 后重试，finally 关闭当前 Socket；本轮未发现显式 stop Event/线程 join 的服务级关闭协议。chat.py 独立模式、rescue2/server2 UDP listener 均需验证进程正常退出、端口占用、Socket close、dispatcher worker 和 recovery worker 的退出语义。
6. Python complete_peer_challenge() 通过 nonce、Peer ID、endpoint 和 120 秒 Lease 激活 peer-wide 记录；其 Lease 不关联本机接收接口、Path Generation 或 Resource Owner。该缺口已在 0.17/0.18 及 0.22 记录，本节不重复升级为新发现。

#### 五、本轮分类与下一步验证

源码事实：Android 回调按类别合并；完整 PathPlan 经 Path Write Gate 发布；Chat/Transfer 各自 Owner 独立；Primary retry 可取消替换而 Secondary retry 无 Future/keyed cancellation；Python wildcard UDP listener、三车道有界 Dispatcher、1 秒协议恢复 worker、Dispatcher close 无调用点。

静态风险：Android callback 注册并发状态未显式串行化；Chat/Transfer 重复读取 PathSet；同一 Secondary PathVersion 上旧 retry 任务可能提前触发；Python daemon worker 缺显式 shutdown/join 编排。

待验证推断：多次 PathSet 枚举是否增加可测 CPU/唤醒/接口查询成本；callback 注册/注销是否可竞态产生重复注册或丢失引用；Secondary retry 是否能稳定复现提前触发；Python 进程退出/重启时是否存在端口占用或 worker 尾留。

未知项：Android Secondary/Transfer worker 的最坏退出时限；各 Python 入口在 SIGTERM、KeyboardInterrupt、服务管理器 stop 下的关闭顺序；Linux 双网卡下 wildcard socket 的实际出站接口选择及回包对称性。

确定性验证必须覆盖：Android 启动与 self-heal 并发注册、两类 NetworkCallback 同时到达、STA+AP 快速切换、Secondary Listener A retry 排队后同 PathVersion 再失败、Transfer enabled/disabled 的 PathSet 枚举计数；Python 三个入口分别执行正常退出/SIGTERM/UDP Socket close/队列积压时 close 与 join；记录线程数、Socket FD、接口枚举次数、SQLite 查询次数和稳态 CPU。

状态：本轮完成 Android 网络事件/资源 Owner/Retry 与 Python UDP/Dispatcher/Recovery worker 的首轮静态调用链；上述竞态和资源成本均未动态验证。阶段0仍 IN_PROGRESS。



### 阶段 0 审计补充 0.25：现有测试覆盖映射与阶段0测试缺口（2026-12-04）

本节只盘点生产分支现有测试，不运行、不修改测试。重点区分“纯模型/组件测试”“源码结构断言”“真实并发/进程故障注入”；测试名称或源码字符串断言不能替代动态竞态验证。

#### 一、已有可复用测试

| 测试 | 已覆盖 | 不能据此宣称已覆盖 |
|---|---|---|
| LanPathLifecycleTest.java | 快照-only 更新保留 Path Generation、Snapshot revision 前进；路径移除/重现代数递增；空计划、独立路径、重复 identity、无效计划 | Android ConnectivityManager 回调注册、PathSet 实际采集一致性、Gate 并发发布 |
| LanPathResourceOwnerTest.java | 同一 PathVersion 下 TCP/Discovery Owner 独立撤销；Lifecycle 退休令 Owner 失效 | 真实 TCP/Discovery worker close 与 join 时限、Service Destroy 同时撤销竞态 |
| LanChatListenerRuntimeTest.java | Listener Lease/Instance 身份、角色隔离、STA/AP 独立路径、旧 worker finally 不得删除替代者、Owner revoke 后拒绝晚到 attach、Service Destroy 与 handoff 竞争 | ScheduledExecutor 旧 retry deadline 提前触发、真实 NetworkCallback 注册/注销竞态 |
| LanChatListenerRetryBackoffTest.java | Primary backoff 数学序列、上限、Listener ready 后重置 | Primary Handler Runnable 取消/替换时序；Secondary retry Future 去重/取消；同 PathVersion 多次失败的 deadline 竞态 |
| TrackingServiceLifecycleTest.java | Service destroy 关闭 ingress、停止/中断 Primary/Secondary worker、拒绝晚到认证包、Drain 已接受消息/Fragment 后再关 Store、Service recreation 使用新 instance identity | ConnectivityManager callback 并发注册/注销；Transfer 内部所有 worker 最坏 join；Python 进程退出 |
| tests/test_lan_p2p_core.py 的 BoundedPacketDispatcher 测试 | 真实启动三车道 worker；ACK lane 不被 Peer/Message 阻塞；有界队列溢出拒绝；测试 finally 中调用 dispatcher.close() | chat.py/rescue2.py/server2.py 是否在自身 shutdown 路径调用 close；SIGTERM/KeyboardInterrupt 退出 |
| tests/test_lan_p2p_core.py 的 Python listener 测试 | 通过源码结构断言三个 UDP listener 有 while loop、bind、finally close、异常后重绑；恢复 worker 由单例标志启动 | 真实 Socket close/rebind、线程退出、端口释放和进程重启 |
| tests/test_lan_p2p_core.py 的 NetworkCallback 测试 | 检查默认与 Wi-Fi callback 成对注册、失败回滚、self-heal 入口、onDestroy 注销条件 | 测试名虽为 atomic/idempotent，但实现是源码文本断言；未启动两个并发注册调用，也未验证 callback 注册/注销线性化 |
| tests/test_lan_p2p_core.py 的 recovery worker 测试 | 检查三服务使用 1 秒 Event wait、due-peer 查询、单例启动和异常监督 | 真实空闲 CPU/SQLite 查询成本；并发 stop 时 worker 是否退出 |

#### 二、现有测试覆盖边界

1. 目前 Android 组件测试较强：Path Lifecycle、Resource Owner、Listener Runtime、Gate 和 Service Destroy 的状态/身份不变量有较多纯 JVM 测试；可复用作阶段1后续回归底座。
2. NetworkCallback 测试集中在 tests/test_lan_p2p_core.py 的源码结构断言，没有 ConnectivityManager fake、barrier-controlled concurrent registration 或 registration lifecycle harness。测试方法名中的“atomic”不能理解为并发原子性已被实测证明。
3. Secondary retry 的现有 LanChatListenerRetryBackoffTest 只验证退避数值；未覆盖 scheduleLanChatTask 的 ScheduledFuture 取消、按 fingerprint 去重或旧 deadline 不得提前触发。LanChatListenerRuntimeTest 的旧 Instance finally/handoff 测试不能替代 Scheduler 时序测试。
4. Python Dispatcher 有真实并发与队列容量测试，且测试本身会 close()；服务代码调用点未发现 close()，故还缺服务级 shutdown 生命周期测试。
5. Python UDP listener 目前的异常释放/重绑测试主要检查源码文本，不是 subprocess/socket integration；未覆盖 SIGTERM、KeyboardInterrupt、队列积压期间 shutdown、端口立即重启占用。
6. 当前测试未测量每次 Wi-Fi callback 触发的 currentLanTransferPathSet() / enumerateLocalInterfaceCandidates() 次数，也没有普通单路径与 STA+AP 的系统调用、CPU、线程、FD 基线。
7. 三节点 simulator 可用于协议/消息拓扑验证，但不能替代 Android ConnectivityManager/OEM callback、Linux wildcard socket 实际接口选择、真机功耗与系统级线程退出测试。

#### 三、建议复用与缺失测试清单（阶段0仅定义，不实现）

**优先复用：**
- LanPathLifecycleTest + LanPathResourceOwnerTest：路径代际、独立 Owner、局部撤销。
- LanChatListenerRuntimeTest + TrackingServiceLifecycleTest：旧 Listener/Worker 与 Service Destroy 的身份和资源竞态。
- tests/test_lan_p2p_core.py 的 Dispatcher 测试：ACK 优先级、有界队列和 close 行为。
- 现有 Python listener 源码契约测试：异常后 close/rebind 的静态回归。

**阶段0后必须补充的测试设计：**
1. NetworkCallbackRegistrationRaceTest：用 barrier 并发触发 startup/selfHeal 注册；验证最多一对有效 callback、失败回滚不丢引用、onDestroy 与 register 交错后零存活 callback。
2. SecondaryRetryDeadlineRaceTest：同一 PathVersion 的 Listener A 失败排入 retry；B 成功运行；B 再失败建立新 deadline；推进虚拟时钟到旧 deadline，必须不得提前启动 C；PathVersion 退休后所有旧 retry 必须 no-op。
3. PathSnapshotReadBudgetTest：分别统计普通单 Wi-Fi（Transfer off/on）、STA+AP、双 Wi-Fi 下每个事件的 getAllNetworks、getLinkProperties、NetworkInterface enumeration 次数；验证是否存在可合并的重复快照读取。
4. PythonDispatcherShutdownIntegrationTest：分别启动 chat.py/rescue2.py/server2.py，注入消息队列积压与正在执行的 handler，发送 SIGTERM/KeyboardInterrupt，验证 socket FD、3 个 dispatcher workers、recovery worker 全退出并能立即重启绑定端口。
5. PythonDualNicSocketRouteTest：双网卡接收并响应 HELLO/ACK，抓取真实出站接口与 source address；验证 wildcard socket 不会把 ingress 接口误当作 egress path binding。
6. ResourceBudgetBaselineTest：同设备/同拓扑/同运行时长采集线程、FD、CPU、wakeups、接口枚举次数、UDP/HTTP 包数、SQLite due-peer 查询和日志增长；普通单路径与 STA+AP 分开比较。

这些新增测试必须在阶段0退出、阶段1契约冻结并获得实现授权后再创建；当前不修改任何测试文件。

状态：已有组件与静态结构测试可复用；NetworkCallback 并发、Secondary Scheduler 时序、Python 服务级关闭和重复 PathSet 资源测量尚无充分测试。阶段0仍 IN_PROGRESS。



### 阶段 0 审计补充 0.26：跨端 Path Observation 字段写入/消费边界（2026-12-04）

本节核对 Android 当前生产 TrackingService.java Blob 8be30a62c67033284ff141fd04ce508866f11101 与 Python lan_p2p_core.py Blob 4a88d97316b09e64662001592de1b902d457549c、rescue2.py Blob 80817b4dfb5b5e39d197c0d627440f62950abaab、chat.py Blob a52f3fec6ee8e3d13955513bd99b5cc168c4c87c、server2.py Blob 72b4709d5a78583af022e0e034a161dc44978d91。结论聚焦字段是否真实进入对端持久化/路由决策，不把“协议允许字段”误当作“已实现协商”。

#### 一、Android 发出的 Path 相关字段

- Android peer.hello 包含 nonce、listen_port、challenge_only、network_scope、capabilities。
- network_scope 是对本机 fingerprint 做 SHA-256 得到的 sha256:... 摘要；完整 LinkProperties/Route 字符串不出现在包中。注释明确它只是 compact diagnostic/scope hint，不是 peer identity、认证或可达证明。
- Primary hello 的 network_scope 取当前 Wi-Fi LAN fingerprint；Secondary hello 使用该 Secondary path 的 diagnostic fingerprint 生成摘要。包内没有 Android Path ID、Path Generation、Service Epoch、source_instance_id 或可供对端持久化的 endpoint observation provenance。
- Android 收到 peer.hello 时读取 envelope.network_scope，连同真实 recvfrom IP/port、精确本机 ingress Path Fingerprint/Listener Generation 写入 LanChatStore 的 suspect observation；收到匹配 nonce 的 peer.ack 后，再以实际 ACK ingress 的本机 path fingerprint/generation/serviceInstanceId 写入 verified route。远端的 network_scope 仍只是字符串提示，不替代本机 PathVersion。
- Android peer.hello 还发送 capabilities=["chat.text","chat.ack"]；本轮在 Android 接收处理路径中未发现对 peer capabilities 的读取/持久化/协商。peer.ack 也不回传 capabilities。

#### 二、Python 发出与接收的字段

- lan_p2p_core.send_startup_peer_beacon() 与 send_directed_peer_challenge() 都发送 capabilities=["chat.text","chat.ack"]，但 network_scope 固定为空字符串。
- Python decode_packet() 对 capabilities 的类型做 schema 校验；rescue2.py/chat.py/server2.py 的 HELLO 处理器没有把 capabilities 传入 Peer Directory 或执行能力协商。
- Python HELLO handler 从真实 recvfrom addr 获取 endpoint，调用 record_peer(..., status="suspect")，再发送 peer.ack。ACK 只含 sender identity、reply_nonce、listen_port；不含 network_scope、capabilities、Path ID 或 Generation。
- Python complete_peer_challenge() 以 receiver_scope + nonce 验证预期 Peer ID/endpoint IP/port，再把 peer-wide endpoint 更新为 active 并设置 120 秒 Lease；它不接收本地 ingress interface、Path Identity/Generation、source_instance 或对端 Path identity。
- Python lan_peers 表结构虽然定义 capabilities 与 network_scope 列，但 record_peer() 和 complete_peer_challenge() 的 INSERT/UPDATE 未写入这两列；当前由 schema default 留空。它们不能作为已持久化的对端能力或网络范围事实。
- Python 对 Android HELLO 中 network_scope 的处理：协议解码允许该字段，但三个服务处理器未读取它，也未传给 record_peer()；因此 Android 发来的 scope 摘要在 Python 端被忽略。

#### 三、当前跨端实际交换的内容

| 信息 | Android → Python | Python → Android | 当前语义 |
|---|---|---|---|
| Device/Peer identity | 有 | 有 | 设备身份字段，需结合 HMAC/nonce 验证 |
| HELLO nonce / ACK reply_nonce | 有 | 有 | 单次挑战关联 |
| listen_port / recvfrom endpoint | 有 | 有 | 对端端口声明 + 本次真实来源观察；实际路由以验证后的 endpoint 为准 |
| capabilities | HELLO 有 | HELLO 有 | 仅 schema/发送字段；两侧未形成持久化能力协商 |
| network_scope | Android 发 SHA-256 hint | Python 固定空字符串 | Python 不消费、不持久化；Android 收到 Python ACK 时通常也只会得到空值 |
| 本机 Path ID / Generation / Service Epoch | 未发送 | 未发送 | 仅本机资源授权与代际事实 |
| Peer×Path 双方绑定、双向证据、Lease | 未作为统一字段交换 | 未作为统一字段交换 | Android 本机有更细的 path-scoped 内存/持久化上下文；Python 仍 peer-wide |

#### 四、架构结论与边界

1. 当前协议已有 HMAC 身份认证、nonce challenge/ACK、真实 endpoint 观察；但 network_scope 并不是双端对等的 Path Observation 协议字段，capabilities 也不是已协商能力集合。
2. Android 的本机 Path Identity/Generation 与 Python 的本机接口身份不应要求相同，也不得把远端代数复制成本机 Generation。未来若定义跨端 Path Observation，应交换“来源设备实例 + 对端可识别的 path alias/候选 + endpoint provenance + observation revision/time + 对应挑战证据”，双方各自映射到自己的本地 Path Identity。
3. 当前不能把 network_scope digest、SSID/CIDR、接口名或单向 recvfrom endpoint 作为 RouteBinding；它们最多是诊断/候选信息。
4. Python schema 中 capabilities/network_scope 列目前是未使用字段，不应因字段已存在就认为实现已具备能力协商或网络范围持久化。若未来启用，必须有版本兼容、来源校验、更新/过期规则和测试。
5. 本节为阶段0静态字段追踪；没有修改协议，也没有要求现在新增字段。阶段1领域模型仍未冻结。

状态：Android→Python 的 network_scope 单向 hint 被忽略、Python→Android ACK 不回传 scope/capabilities、Python peer 表相关列未被写入，均为源码可确认事实；动态双端抓包与旧版本兼容性尚未验证。阶段0仍 IN_PROGRESS。



### 阶段 0 正式审计报告初稿 0.1（2026-12-04；DRAFT / NOT EXIT）

> 本节是阶段0首轮静态审计的汇总草稿，不是阶段0通过声明，不授权阶段1冻结或运行时代码修改。所有结论必须按源码事实、静态风险、待验证推断、未知项分层；测试设计已存在不等于测试已执行。

#### 一、审计范围与证据基线

- 权威状态：生产分支 feature/lan-p2p-v2-only；本报告和状态变更以生产 GOVERNANCE_MASTER、专项计划和事件日志为准。
- Android 生产代码：TrackingService.java Blob 8be30a62c67033284ff141fd04ce508866f11101。
- Python 生产代码：lan_p2p_core.py Blob 4a88d97316b09e64662001592de1b902d457549c；chat.py Blob a52f3fec6ee8e3d13955513bd99b5cc168c4c87c；rescue2.py Blob 80817b4dfb5b5e39d197c0d627440f62950abaab；server2.py Blob 72b4709d5a78583af022e0e034a161dc44978d91。
- 审计方式：只读源码、既有测试清单/测试源码和文档交叉核对；未修改运行时代码、测试、依赖、协议、CI workflow；未执行设备/模拟器动态故障注入、Linux 双网卡抓包或资源测量。

#### 二、已确认源码事实

**A. Android 网络观察与 Path Lifecycle**
1. TrackingService 同时注册默认 NetworkCallback 与 all-Wi-Fi NetworkCallback；Wi-Fi 观察不要求 INTERNET capability。另有热点/Tethering 广播 Receiver。
2. 网络回调按 peer-route-refresh、wifi-lan-refresh、network-refresh 三类分别合并；每类最多一个在途 worker，并允许一次补跑。不同类别不是同一个状态协调事务。
3. buildNetworkSnapshot() 是默认 Network Snapshot，不是完整 LAN PathSet；network_generation 的签名包含 INTERNET/VALIDATED 状态，可能在 Wi-Fi LAN endpoint 不变时推进默认网络代数。
4. currentLanTransferPathSet() 枚举系统中全部 Wi-Fi Network 与未被 Network 表示的本地接口候选；不完整快照 fail-closed，调用方保留最后完整计划。
5. refreshLanChatListenerPathPlan() 在 lanPathReconcileLock 下对旧/新 Path Identity 并集取得 Path Write Gate，在同一写事务内 reconcileCompletePlan、撤销退休 Owner、发布新计划；物理 close/worker 清理在 Gate 外完成。该处是现有完整 Path Snapshot/Generation 的逻辑发布边界，应保留为唯一写入口。
6. Chat Primary/Secondary Listener、Transfer TCP、Pairing Control Host、Discovery 各自持有独立 Resource Owner；可共享同一逻辑 PathVersion，但不共享 Socket/Owner 所有权。
7. Android HELLO/ACK 使用 HMAC、nonce、真实 endpoint、精确 ingress Context；ACK 持久化时绑定本机接收 Path Fingerprint、Listener Generation 和 Service Instance。内存 Path Registry 可区分 Peer×Path；SQLite Peer Directory 仍按 peer_id 单行，无法完整持久化同一 Peer 的多条路径。
8. Primary Listener retry 有唯一可替换/取消 Runnable 与对象身份校验；Secondary retry 使用单线程 ScheduledExecutorService，但未保留 ScheduledFuture、未按 taskName 去重/取消。
9. Chat/Transfer 的路径计划/资源刷新会重复读取 currentLanTransferPathSet()；一次 Wi-Fi 事件可能导致多次系统 Network/接口枚举。它是事件驱动，不是周期扫描；成本未测量。
10. Service Destroy 先关闭 Dispatch Gate/撤销 Owners，再停止资源、关闭 ingress、关闭 Executor/Scheduler、等待 SQLite Store 的异步 drain，最后注销 NetworkCallbacks/Receiver；Secondary/Transfer 内部 worker 的最坏退出时间未测量。

**B. Python/Linux 网络与资源**
1. chat.py、rescue2.py、server2.py UDP Listener 使用 wildcard IPv4 bind 0.0.0.0；接收时记录真实 recvfrom endpoint，但 Socket 未绑定本地 NetworkInterface/Path Identity。
2. Python 没有 OS 网络事件订阅、本地 Path Generation 或 Socket Resource Owner；rescue2 启动时枚举 IPv4 接口以生成广播地址，server2 使用 limited broadcast，chat.py 独立模式启动时计算子网广播。
3. HELLO/ACK 使用 HMAC、nonce、Peer ID 和真实 endpoint challenge；Python Peer Directory 是 receiver_scope + peer_id 单行，challenge 完成后建立 120 秒 peer-wide Lease，不关联本地接口/Path Generation。
4. BoundedPacketDispatcher 首次 submit 惰性启动 ACK/Peer/Message 三个 daemon workers，队列容量 64/64/128；close() 存在，但三个服务未发现调用点或显式 graceful shutdown hook。
5. 每个 Python 服务有单一 recovery worker，使用 Event.wait(1.0) 检查到期 Outbox Peer。这是协议层恢复唤醒，不是接口扫描；空闲 SQLite 查询成本未测量。
6. Python UDP listener 异常后 finally 关闭 Socket 并 sleep 重绑；没有发现服务级 stop Event/线程 join 的完整关闭协议。

**C. Server2 地址与报告生命周期**
1. source_ip 是 HTTP client_addr[0]，可能是代理地址；local_ip 是设备自报；udp_source_ip 是真实 UDP recvfrom 来源；last_valid_ip 是兼容字段，混合 local_ip 与历史 UDP 观察。
2. source_ip 未进入 last_valid_ip，也未被 resolve_device_udp_route() 作为单播 endpoint；但 resolve_target_devices() 与 /api/chat_history 设备选择仍把 source_ip 与其他地址来源合并为候选。
3. smart_send(all) 可把 udp_source_ip 作为跨网段 UDP 单播候选，但未要求新鲜双向 challenge、Peer×Path 绑定或独立 TTL。
4. HTTP report handler 在服务端接收时重写 received_at，并按到达顺序更新 ALL_DEVICES_STATUS；未按 Android network_generation/client timestamp/source_instance 做单调保护。queue_id 幂等命中后 handler 仍继续更新运行时状态。
5. udp_source_ip/last_valid_ip 缺独立 TTL/Path Generation；Peer Directory 的 120 秒 Lease 不约束 Server2 这两个地址缓存。

**D. 跨端字段实际交换**
1. Android HELLO 发送 network_scope SHA-256 hint 与 capabilities；network_scope 不是 Path ID/Generation 或可达证明。
2. Python HELLO 固定发送空 network_scope；Python handler 不读取 Android 发来的 network_scope/capabilities；peer.ack 不回传两字段。
3. Python lan_peers schema 虽有 network_scope/capabilities 列，但 record_peer()/complete_peer_challenge() 未写入，实际仍为空。
4. 当前有设备级身份认证与双向 nonce challenge，但未形成对等、可恢复的 Path Observation/Peer×Path 字段协议；双方本地 Path Generation 不得互相复制。

#### 三、静态风险（尚未动态复现）

1. Android Secondary retry 旧 ScheduledTask 在同一 PathVersion 上可能早于后续失败的新 deadline 触发。
2. Android NetworkCallback 注册状态由 nullable fields 表达，注册方法没有显式 registration lock/state enum；启动与 self-heal 都能调用注册入口，存在待验证的并发注册/注销交错风险。
3. Chat/Transfer 多个刷新子系统独立重新采集 PathSet，可能造成重复系统调用和跨读取快照不一致；实际成本未知。
4. Python Dispatcher worker 与 recovery worker 缺服务级 shutdown/join 编排；不能断言线程泄漏已发生，但退出/端口重启语义未闭合。
5. Server2 旧 udp_source_ip 在 Peer Lease 过期后仍可能作为单播候选；旧 HTTP 报告可能覆盖当前网络快照。
6. Python peer-wide Peer Directory 与 Android Peer×Path 内存上下文不对称，且 Android SQLite 同样不能持久化同一 Peer 的完整多路径集合。
7. 单向 HELLO/ACK endpoint 观察不能推导相同本地 ingress/egress Path；Python wildcard Socket 尤其无法证明回包仍走原接收接口。

#### 四、现有测试覆盖与缺口

- 可复用：LanPathLifecycleTest、LanPathResourceOwnerTest、LanChatListenerRuntimeTest、TrackingServiceLifecycleTest、LanChatListenerRetryBackoffTest、BoundedPacketDispatcher 的真实并发/队列测试，以及既有三节点 simulator。
- 局限：NetworkCallback “atomic/idempotent”测试是源码文本断言；Primary/Secondary retry 只有 backoff 数学测试；Python listener rebind 测试主要是源码结构断言；Dispatcher.close() 测试直接在测试 finally 调用，不代表服务 shutdown 会调用。
- 缺失：NetworkCallback 并发注册竞态、Secondary retry deadline 时序、Python 三服务 SIGTERM/KeyboardInterrupt/端口重启、双网卡实际出站接口抓包、PathSet 枚举成本和线程/FD/CPU/wakeup 基线。
- 既有测试不能替代 Android OEM/ConnectivityManager 行为、Linux 实际路由选择和真机功耗测量。

#### 五、阶段0尚未满足的退出条件

1. 继续完成 Android 注册/注销、热点 Receiver、Transfer/Pairing/Discovery 内部 worker 的完整生命周期与最坏退出时间核对。
2. 完成 Python listener/dispatcher/recovery worker、Server2/Rescue2 其他服务线程与数据库资源的退出/重启边界清单。
3. 完成 Android↔Python HELLO/ACK 与 Peer Directory 的双端字段、持久化、ACK endpoint 和路径证据矩阵。
4. 完成 Server2 report stale/duplicate/instance/revision 与 udp_source_ip TTL 的动态测试设计及证据要求。
5. 将故障注入矩阵拆分为现有测试可复用项、必须新增的模拟器/单元测试、必须真机/双网卡验证项。
6. 冻结资源测量方案，记录普通单路径与 STA+AP 分层基线；不能虚构资源数值。
7. 将全部结论分类为源码事实、静态风险、待验证推断、未知项；用户审阅并明确批准后，才能宣布阶段0通过并进入阶段1模型/Adapter契约冻结。

**阶段状态：IN_PROGRESS / NOT PASSED。** 本报告是静态审计初稿，不是最终验收。未执行故障注入/资源测量；未修改代码、测试、依赖、协议或 CI；未接入 AP wildcard；未生产同步运行时代码。



#### 阶段0正式报告增补 0.2：Transfer/Pairing 与 Python 服务退出生命周期

**Android Transfer**
- TCP Listener 关闭 ServerSocket/活动 Socket、shutdownNow worker pool、accept join 最多 2 秒、worker awaitTermination 最多 2 秒；TrackingService 的 daemon Store closer 会等待 TCP worker pool 终止后再关闭 Store。
- Discovery 撤销 Owner、关闭 DatagramSocket，worker join 最多 1.5 秒。
- Pairing Control Server 关闭 ServerSocket/活动 Socket、shutdownNow worker pool、accept join 最多 1.5 秒，但没有 awaitTermination/逐 worker join；正在执行且忽略 interrupt 的 handler 可能在 close() 返回后仍存活。尚无动态复现。
- Pairing Initiator 的进行中同步 exchange 依赖 connect/read timeout，不由 close() join 调用线程。

**Python 服务**
- chat.py 主线程运行 HTTPServer.serve_forever；KeyboardInterrupt 未显式 server_close。独立模式另有 UDP daemon listener。
- rescue2.py 在 daemon thread 运行 ThreadingHTTPServer.serve_forever；退出菜单/KeyboardInterrupt 未显式 shutdown/server_close。
- server2.py 启动 health_server、UDP listener、offline_detector、cmd_cleaner daemon threads；主线程 TCP accept loop 使用 ThreadPoolExecutor(max_workers=15) 和 BoundedSemaphore(50)。KeyboardInterrupt 只退出 accept loop，没有显式关闭 TCP Server Socket、executor、8081 health Socket 或后台 daemon workers。
- 三服务的 UDP listener 在异常路径 finally close 当前 Socket，但没有 stop Event/join；Recovery Worker 是无限 daemon loop；BoundedPacketDispatcher.close() 存在但服务入口没有调用。close() 对每个 lane worker 默认 join 1 秒，worker 会 drain 队列，阻塞 handler 可能超时后仍存活。
- server2 offline_detector 每 300 秒、cmd_cleaner 每 3600 秒是业务维护定时器，不是网卡扫描。仓库未找到 server2 systemd unit；此前设备状态/Journal 记录确认 Armbian devicefinder.service 作为独立 root 进程运行 /usr/bin/python3 -u /root/server2.py，且一次 systemd stop/deactivate/stop/start 序列成功。该记录证明进程级重启成功，不证明应用层 graceful drain；unit 文件内容及 KillSignal/TimeoutStopSec/ExecStop/Restart 指令仍未取得。

**风险定性**
- 没有证据证明生产进程退出后发生线程泄漏、FD 泄漏、SQLite 损坏或消息丢失；进程整体终止时 OS 会回收进程资源。
- 当前缺口是应用层 graceful stop/drain/worker join 契约未闭合，特别是 Pairing Control worker、Python Dispatcher/Recovery worker 和 Server2 HTTP executor/health socket。
- SIGTERM/SIGINT/KeyboardInterrupt、队列积压、阻塞 handler、端口立即重启、真实 systemd stop timeout 均未动态验证。阶段0仍 IN_PROGRESS / NOT PASSED。


### 阶段 0 审计补充 0.28：Android Transfer/Pairing/Discovery worker 退出边界（2026-12-04）

本节补齐正式报告初稿中标记的 Android Transfer 内部 worker 最坏退出时间。依据生产分支代码：LanTransferTcpListener.java Blob c2bf77feb26fdfe763eeffa69dc1d00e2224e6a1；LanTransferPairingControlHost.java Blob 182ae718866abad8975630c7ee38db51c299a8fd；LanTransferPairingControlTransport.java Blob deb75d98574284ad45f32968d7f2aae76ebb6f9c；LanTransferDiscovery.java Blob 00beb01009225c00db0c19e7b3e6eaa55ff4b788；TrackingService.java Blob 8be30a62c67033284ff141fd04ce508866f11101。

#### 一、已确认的关闭顺序

- TrackingService.closeLanTransferResources() 在 lanPathReconcileLock 与 lanTransferListenerLock 内仅摘除资源 map、清空共享引用；离开两把锁后才调用各 Listener/Host/Discovery 的 close()。符合“Gate/map lock 内撤销所有权，锁外执行阻塞物理清理”的原则。
- Service Destroy 的 Service Write 已先撤销全部 Transfer Owner；各组件 close() 还会幂等 revoke 自己的 Owner。
- LanTransferTcpListener.close()：设置 closed、revoke Owner、关闭 ServerSocket、关闭 active sockets、workers.shutdownNow()、accept thread join 最多 2 秒、worker pool awaitTermination 最多 2 秒。TrackingService 随后若 Store 仍需等待 TCP session worker，会启动 daemon closer 调用 listener.awaitTermination()，直到 worker pool 终止后再关闭 Transfer Store。
- LanTransferDiscovery.close()：closed CAS、revoke Owner、关闭接收 DatagramSocket、worker join 最多 1.5 秒。
- LanTransferPairingControlHost.close()：标记 closed、revoke Owner、清空 boundAddress、调用 LanTransferPairingControlTransport.Server.close()，取消/清理 pending pairing session 与临时 proof。
- PairingControlTransport.Server.close()：closed CAS、关闭 ServerSocket、关闭活动 Socket、workers.shutdownNow()、accept thread join 最多 1.5 秒；**未调用 workers.awaitTermination()，也没有逐个 join control worker**。worker pool 有界且 daemon，但正在执行的 handler 若忽略 interrupt，close() 返回时仍可能尚未退出。
- LanTransferPairingInitiator.close() 取消本地 session 并标记 closed；正在进行的同步 exchange 依赖底层 connect/read timeout，不由 close() 主动 join 调用线程。

#### 二、静态风险与未知项

1. Pairing Control Server 与 TCP Listener 的关闭强度不同：TCP Listener 有 worker pool 有界 awaitTermination；Pairing Control Server 仅 shutdownNow + accept join，没有 worker pool drain 证明。
2. Pairing worker 可能已经进入 handler，而 socket close/interrupt 不保证应用 handler 立即终止。当前未发现已发生的泄漏或关闭后副作用；需注入一个阻塞 handler 验证 close() 返回后的 worker 存活时间及是否仍触发状态写入。
3. Discovery 的 1.5 秒 join 与 TCP Listener 的 2 秒 join 都是有界等待；超时后 close() 返回不等于 worker 已终止。TCP Store daemon closer 另行等待 worker pool；Discovery 无对应共享数据库 Store drain 需求，但需确认广播/状态回调不在关闭后继续执行。
4. Pairing Initiator 的网络 exchange 关闭语义依赖有限超时；需核对所有调用方是否在路径撤销后拒绝提交/继续旧 PathVersion 工作。

#### 三、现有测试与缺失测试

- LanTransferTcpListenerTest 覆盖具体地址 bind 与 accept loop close，但未覆盖 active session handler 阻塞时 worker pool 的退出/Store drain。
- LanTransferDiscoveryTest 覆盖 Beacon 解析、节流、并发 claim 与 loopback UDP，但未覆盖 close() join 超时或关闭后回调。
- LanTransferPairingControlTransportTest 覆盖 bounded envelope、身份/序号校验与 source-bound exchange；未覆盖 close() 与正在执行 handler 的并发退出。
- LanTransferPairingControlHostTest 覆盖多路径 Host/session 隔离和 pairing 状态，但未覆盖 Control Worker Pool shutdown/drain。
- 后续测试设计：阻塞 Pairing handler，调用 Host.close()，验证活动 Socket 关闭、accept 线程退出、worker 最终终止、无关闭后回调/状态提交；同时测试 Transfer TCP 活动 session 与 Store closer 的 drain 顺序、Discovery close 超时和 Path Owner revoke 后无继续发送。

状态：Transfer TCP Listener/Discovery 有明确的有界 close/join；Pairing Control Server 缺 worker pool termination wait 是源码事实，实际尾留时长和关闭后副作用待动态注入。阶段0仍 IN_PROGRESS。



### 阶段 0 审计补充 0.29：Python 服务级 shutdown 与 daemon worker 生命周期（2026-12-04）

本节继续核对 Python 端服务启动/退出，不把 Python 解释器终止时 daemon thread 被进程整体回收误认为应用完成了有序资源关闭。依据生产 Blob：chat.py a52f3fec6ee8e3d13955513bd99b5cc168c4c87c；rescue2.py 80817b4dfb5b5e39d197c0d627440f62950abaab；server2.py 72b4709d5a78583af022e0e034a161dc44978d91；lan_p2p_core.py 4a88d97316b09e64662001592de1b902d457549c。

#### 一、服务线程启动事实

- chat.py 独立模式将 udp_listener() 作为 daemon thread 启动；PROXY_MODE 分支不启动本地 UDP listener。
- rescue2.py 启动 log receiver 与 UDP listener daemon threads；UDP listener 内启动单例 recovery worker daemon thread。
- server2.py 启动 health_server、udp_listener、offline_detector、cmd_cleaner daemon threads；UDP listener 内启动单例 recovery worker daemon thread。
- 三个服务的 recovery worker 由 _V2_RECOVERY_WORKER_STARTED 标记防止重复启动；supervisor 捕获普通 Exception 并在意外返回后 sleep(1.0) 重启内部循环。
- 本轮在三个服务入口未发现 signal.signal(SIGTERM/SIGINT, ...) 注册、atexit 清理钩子或统一 stop Event；server2.py 的 faulthandler SIGUSR1 注册仅用于线程栈诊断，不是 shutdown handler。

#### 二、BoundedPacketDispatcher.close() 语义

- close() 设置 closed Event，然后逐个 join 已启动的三个 lane worker；默认 timeout_seconds=1.0 是每个 worker 的 join 上限，不是整个 dispatcher 的总超时。
- lane worker 在 closed 后仍会 drain 自己队列中已排队任务；若 handler 长时间阻塞或忽略退出条件，单次 join 超时后 close() 可以返回而 worker 仍存活。
- 服务代码没有调用 _V2_PACKET_DISPATCHER.close()，因此服务进程正常 stop 时没有显式安排 dispatcher drain/close。
- UDP listener finally 关闭当前 Socket；但 recovery worker 可能仍持有旧 UDP_LISTENER_SOCKET 引用并每秒醒来检查。没有 stop Event 时它不会因 listener loop 退出而主动终止。

#### 三、HTTP Server、主线程与 Server2 业务线程池

- chat.py：HTTPServer 在主线程调用 serve_forever()；KeyboardInterrupt 只打印退出信息，没有显式 shutdown()/server_close()。独立模式的 UDP listener/recovery/dispatcher workers 为 daemon threads。
- rescue2.py：start_log_receiver() 在 daemon thread 中创建 ThreadingHTTPServer 并 serve_forever()；主菜单退出/KeyboardInterrupt 没有保留 server handle 执行 shutdown()/server_close()。UDP listener 与 recovery/dispatcher workers 同样没有服务级 stop/join。
- server2.py：主 HTTP 服务由主线程 TCP accept loop 提供，ThreadPoolExecutor(max_workers=15) 处理请求，BoundedSemaphore(50) 限制排队/并发；KeyboardInterrupt 只 break accept loop，没有显式关闭主 TCP Socket 或 executor.shutdown()/await termination。
- server2 health_server() 自建 8081 Socket 并无限 accept；没有 stop Event、close handle 或 join。offline_detector 每 300 秒、cmd_cleaner 每 3600 秒唤醒，是业务维护任务，不是网卡扫描；同样没有停止信号。
- 仓库中未找到 server2 对应 systemd unit；实际部署的 KillSignal、TimeoutStopSec、ExecStop 与 Restart 策略未知。不能由源码推断 systemd stop 是否等待应用层 drain。
- 补充部署运行时证据（来自此前设备状态/Journal 记录）：Armbian 上的 devicefinder.service 位于 /etc/systemd/system/devicefinder.service，已 loaded/enabled，作为独立进程运行 /usr/bin/python3 -u /root/server2.py（root）；此前观察到 systemd 的 Stopping → Deactivated successfully → Stopped → Started 序列并成功重启。该证据确认服务由 systemd 独立进程管理，进程级 stop/start 曾成功；但没有取得 unit 文件内容，KillSignal、TimeoutStopSec、ExecStop、Restart 等显式指令仍未知，也不能据此证明应用层 Dispatcher/HTTP worker graceful drain。

#### 三、服务级关闭风险与未知项

1. SIGTERM/KeyboardInterrupt 下主线程退出后，daemon listener/recovery/dispatcher workers 不会阻止解释器结束；这避免进程永久挂住，但不构成 SQLite 事务、队列、Socket 与日志资源的有序 drain 保证。
2. listener 的 finally close() 只覆盖 listener Socket；未覆盖 dispatcher workers、recovery worker、Rescue2 log receiver、Server2 health/offline/cleanup daemon threads 的显式停止与 join。
3. 端口占用/重启测试若只检查进程退出后端口释放，可能掩盖关闭前的队列丢弃或后台 handler 中断；需要分别观测 graceful stop 与 forced termination。
4. 需要确定：主服务退出时是否应先禁止新 UDP submit、再 drain Dispatcher、关闭 Socket、通知 recovery worker、等待线程退出、最后关闭 SQLite；Server2 其他 daemon workers 是否有独立关闭顺序。
5. 目前没有证据证明生产环境发生 SQLite 损坏、线程泄漏或命令丢失；这些是 shutdown contract 未闭合的风险，不应写成已发生故障。

#### 四、后续确定性测试要求

- 分别以 SIGTERM、SIGINT/KeyboardInterrupt、正常服务 stop 启动/停止 chat.py 独立模式、rescue2.py、server2.py。
- 在停止前人为阻塞一个 ACK handler、一个 Peer handler 和一个 Message handler；验证拒绝新 submit、排空/丢弃策略、close() 返回时间、worker 存活时间、SQLite 最后一次写入和 UDP Socket FD。
- 阻塞 recovery worker 的 SQLite 查询并停止 UDP listener；确认它收到 stop 信号后不再每秒重试、不持有已关闭 Socket、不继续修改数据库。
- server2 还需验证 health_server/offline_detector/cmd_cleaner 的退出；rescue2 需验证 log receiver 退出；chat proxy 模式应确认不会错误启动本地 UDP listener。
- 停止后立即重启服务，确认 UDP 8888 与其他端口无残留占用、没有旧实例继续发包/写库，记录进程内线程数与 FD。

状态：Python 服务 daemon 线程启动方式、Dispatcher close 语义、未发现服务级 stop hook/close 调用点为源码事实；正常退出时的线程尾留、队列丢弃和端口重启影响尚未动态验证。阶段0仍 IN_PROGRESS。


### 0.30 Python Dispatcher 关闭竞态与服务入口停服链补充（2026-12-04，只读）

**生产源码基线**：`feature/lan-p2p-v2-only`，本轮审计时 HEAD 为 `4892c65b099703d20eeaf9612e99cee154cbf139`。

**源码 Blob 证据**：
- `chat.py`：`a52f3fec6ee8e3d13955513bd99b5cc168c4c87c`
- `rescue2.py`：`80817b4dfb5b5e39d197c0d627440f62950abaab`
- `server2.py`：`72b4709d5a78583af022e0e034a161dc44978d91`
- `lan_p2p_core.py`：`4a88d97316b09e64662001592de1b902d457549c`
- Android `TrackingService.java`：`8be30a62c67033284ff141fd04ce508866f11101`

**新增源码事实**：

1. `BoundedPacketDispatcher.close()` 先设置 closed Event，再逐个对 worker 执行有界 join；lane worker 是 daemon 线程，退出条件为 closed 且队列为空。三个 Python 服务入口均未调用 `_V2_PACKET_DISPATCHER.close()`，服务入口也没有统一 Stop Event / SIGTERM、SIGINT graceful shutdown 编排。
2. Dispatcher 的 `submit()` 对 closed 状态的检查、worker 启动与 `put_nowait()` 不是一个原子临界区。静态上存在 close 与 submit 交错的待验证窗口：submit 通过前置检查/worker 启动后，close 可能令 worker 在队列暂时为空时退出，而 submit 随后才入队。该项目前是**静态竞态候选**，不是已动态复现缺陷；必须增加 close-vs-submit 并发故障注入，验证是否可能留下无人消费的队列项。
3. `chat.py` 与 `rescue2.py` 的主入口在 KeyboardInterrupt 后只打印退出信息；UDP Listener / Recovery worker / Dispatcher 没有统一 join、close 和队列 drain 编排。Rescue2 的后台接收线程以 daemon 启动。
4. `server2.py` 主 accept loop 在 KeyboardInterrupt 后退出循环，但未显式执行 HTTP `ThreadPoolExecutor.shutdown()`；health server、UDP listener、offline detector、cmd cleaner 均为 daemon 线程，health Socket 没有与主入口统一关闭。当前不能据此断言实际发生泄漏或数据丢失。
5. Android `TrackingService.onDestroy()` 已有明显更完整的关闭次序：先关闭路径准入并撤销 Owner，关闭 Transfer/Pairing/UDP ingress，移除 Handler 回调，shutdown 多个 Executor，再由独立 closer 等待队列终止后关闭 SQLite，并注销 NetworkCallback。仍需动态验证 closer 为 daemon、executor drain、超时/中断及 destroy 并发下的最终收敛；静态代码不能代替设备生命周期测试。

**风险分级**：
- P0 当前 Lease 故障与本节 Dispatcher 关闭候选不是同一根因，不得混为一项。
- Python 三服务缺少应用层统一停服编排：阶段0已确认的架构缺口，建议阶段1纳入统一 Lifecycle/Stop Contract。
- Dispatcher close-vs-submit：静态竞态候选，需故障注入后才能定级。
- Android graceful teardown：已有实现基础，动态覆盖不足；不能简单归类为“没有关闭机制”。

**故障注入要求**：
- 并发 submit 与 close，覆盖 worker 正在启动、队列空/满、handler 阻塞、close 超时。
- 停服时持续 UDP ingress，验证停止接收新包、已接收任务 drain、ACK/重试语义不被破坏。
- server2 HTTP handler 阻塞时触发停服，验证 executor、accept socket、health socket 和后台线程的退出上界。
- SIGTERM 与 KeyboardInterrupt 分别验证；systemd 的 KillSignal/TimeoutStopSec 必须以真实 unit 和有效属性为准。
- Android Service destroy 与网络回调、Transfer worker、SQLite persistence 同时发生，验证没有 stale publication、DB 提前关闭或未归属线程残留。

**阶段0边界**：本节仅增加生产源码静态审计证据与待验证项；未修改运行时代码、测试、依赖、协议或 workflow；未执行动态故障注入；未接入 AP wildcard；阶段0仍 IN_PROGRESS / NOT PASSED。


### 0.31 阶段0测试覆盖强度与 Android Store closer 等待语义补充（2026-12-04，只读）

**审计基线**：生产分支 `feature/lan-p2p-v2-only`，HEAD `41ed3e48248ca34b36002d85758a4cf26a241fbc`。本节基于当前生产源码与测试文件复核；不代表执行了这些测试。

**新增源码事实**

1. Python `tests/test_lan_p2p_core.py` 中现有 Dispatcher 测试覆盖 ACK lane 在 Peer/Message handler 阻塞时仍能独立处理 ACK，以及有界 Message 队列满时拒绝新任务。两项都在 finally 中释放阻塞 handler 后调用 `dispatcher.close()`；没有 close-vs-submit 并发测试，也没有断言 close 返回后所有 worker 已终止、队列已清空或拒绝新任务。
2. Python Recovery worker 现有生命周期测试通过 AST 抽取函数并使用 FakeThread/FakeLock 验证 singleton start、启动失败后重试、循环异常后的 supervisor 行为；不是实际服务 SIGTERM/KeyboardInterrupt 停服测试，也没有验证 stop signal、join、队列 drain 或 Socket/SQLite 收尾。
3. 仓库另有真实 Python UDP listener 子进程测试，验证服务 listener 与 Dispatcher 能处理 fragment 并返回持久化 ACK；这些测试验证运行时收发路径，不等同于停止时的并发 drain/worker termination。
4. Android `TrackingService.onDestroy()` 的现有测试主要抽取源码方法并断言关闭顺序：Service Gate 关闭、Owner 撤销、Ingress Socket 关闭、listener interrupt/join、Executor shutdown、延后 Store close。它们没有在 Android Runtime 中并发注入 NetworkCallback、阻塞任务与 Service destroy。
5. Android `closeLanChatStoreAfterExecutors()` 创建 daemon closer，按顺序等待多个 Executor；`awaitLanExecutorTermination()` 在 `!isTerminated()` 时循环调用 5 秒 awaitTermination，捕获 InterruptedException 后继续等待，直到 Executor 真正 terminated 才返回。该等待没有总超时。故 onDestroy 不同步等待 SQLite 关闭；若某个已接受任务长期阻塞或忽略 interrupt，daemon closer 可能长期存活，Store 也会继续保持打开。这是源码可确认的等待语义，不是已复现的泄漏或数据库故障。
6. Android 的延后 Store close 有明确的安全意图：避免已接受的持久化/通信任务使用已关闭的 SQLite。不能为追求固定关闭时间而简单改成超时后强制 close；需要先确定任务取消、DB访问屏障和进程退出的统一契约。

**测试强度分层**

| 范围 | 已有覆盖 | 尚缺 |
|---|---|---|
| Python Dispatcher | ACK lane 隔离、队列上限拒绝 | close-vs-submit、close 时 worker 启动、阻塞 handler 超时、close 后队列/worker 最终状态 |
| Python Recovery | singleton 启动、启动失败恢复、supervisor 异常重启 | Stop Event、SIGTERM/SIGINT、worker join、停止后不再写库/发包 |
| Python UDP 服务 | 真实 listener 子进程收发与持久化 ACK | 持续 ingress 下停服、ACK/retry 边界、端口立即重启、FD/线程收敛 |
| Android Service destroy | 源码顺序断言、部分组件 close/join 测试 | 真正 Runtime 并发 destroy、Executor 阻塞/忽略 interrupt、closer 长期等待、DB close 安全屏障 |

**新增故障注入要求**

- Dispatcher：用可控 Barrier/Event 暂停 submit 在 closed 检查之后、入队之前；并发调用 close；覆盖 worker 尚未启动、刚启动、空队列退出、队列满、handler 阻塞与 close 超时。断言每个被接受任务要么被处理，要么按明确拒绝/取消策略可观测，不允许静默遗留。
- Python 服务：分别向 chat.py、rescue2.py、server2.py 注入 SIGTERM 与 KeyboardInterrupt；在 ACK/Peer/Message handler、Recovery SQLite 操作、Server2 HTTP handler、health accept 和 Rescue2 log receiver 上设置阻塞点；记录停止时间、线程、FD、队列、最后一次 DB 写入和立即重启结果。
- Android：在 Service destroy 同时触发 NetworkCallback、Transfer/Pairing handler 与 LAN 持久化任务；额外注入忽略 interrupt 的有限/无限阻塞任务，验证 closer 行为、SQLite 最后关闭时刻、Service 返回与进程退出的边界。任何超时策略必须保持“没有活跃 DB 使用者时才能关闭”的安全约束。

**状态与边界**

- 新确认的是测试覆盖范围和 Android closer 的静态等待语义；Dispatcher close-vs-submit 仍是静态竞态候选，未动态复现。
- 没有证据证明 Android daemon closer 已在现场长期滞留、SQLite 被提前关闭、Python 消息丢失或生产服务线程/FD 泄漏。
- 本轮未执行测试或设备命令；未修改运行时代码、测试、依赖、协议或 workflow；未触发 CI；未接入 AP wildcard。
- 阶段0仍 `IN_PROGRESS / NOT PASSED`。必须取得真实 systemd unit/有效属性，并完成上述故障注入与资源收敛证据后，才可形成阶段0终审结论。


### 0.32 Python 三服务 Ingress / Listener Generation / Socket 生命周期动态故障注入（2026-12-05，只读审计）

**生产权威基线**：feature/lan-p2p-v2-only，HEAD 426d5c89fd7e1f0c3b7599c290978bb8fe16c647。本轮核实 Python 运行时代码 Blob 与生产基线一致：
- lan_p2p_core.py：4a88d97316b09e64662001592de1b902d457549c
- chat.py：a52f3fec6ee8e3d13955513bd99b5cc168c4c87c
- rescue2.py：80817b4dfb5b5e39d197c0d627440f62950abaab
- server2.py：72b4709d5a78583af022e0e034a161dc44978d91

**隔离动态验证证据**：
- 测试仓库：shua00/rebackmyphone3test
- 分支：test/ts-net-01-p0-ingress-lease-20261205
- 测试提交：34bb10e7e04480b1ee4064d8d437170c0034a46b，仅修改 tests/test_lan_p2p_core.py
- Actions：Build APK Run 47509156653，精确检出上述测试提交，8/8 Jobs 成功；全量 Python 615 项通过、1 项跳过；三节点模拟器 Linux/Windows 各 57 项通过；Rescue2 参考模型 Linux/Windows 各 15 项通过；Windows Socket Binding 14 项、1 项跳过；Android APK 构建成功。
- 测试提交修正了 P0-1 屏障文件名不一致，以及 Rescue2 测试时间命名空间缺少 strftime/localtime 的 harness 缺陷。此次结果不代表生产代码已修复，也不代表生产分支 CI 或真机验收通过。


- **P0-1b 已动态复现（2026-12-05，补充 Run 47512072715）**：测试仓库提交 `cfee3353d4660c8a43043dc63714bca644e25a59` 的 `test_p0_1b_stale_message_downgrades_nonce_verified_endpoint_all_services` 在 chat.py、rescue2.py、server2.py 三服务全部通过。测试先让 endpoint B 的 nonce challenge 完成并确认 DB 状态为 `active`，再释放旧 Message lane A；旧消息任务随后将 endpoint 覆盖回 A（127.0.0.1:8887），并把 Peer 状态从 `active` 降为 `suspect`。unittest 的 `ok` 表示“缺陷复现断言成功”，不是行为正确。故 P0-1 不再只是 endpoint freshness 问题，而是**旧 ingress 可破坏 nonce-verified active route 的地址和可信等级**。这项动态结论仅覆盖测试所构造的本机 UDP/SQLite 服务时序，不等于真实多网卡现场已复现。

#### 一、动态结果与证据边界

| 项目 | 动态验证范围 | 结果与准确结论 |
|---|---|---|
| P0-1 / P0-1b endpoint 与可信等级回退 | chat.py、rescue2.py、server2.py；真实 UDP、跨 Peer/Message lane、SQLite；P0-1b 包含 nonce challenge | **已复现**：旧 Message lane 在 claim 后暂停；新 endpoint B 的 HELLO 写入后，旧任务覆盖 B；更严格的 P0-1b 又确认 B 已通过 nonce challenge 成为 active，旧任务仍将其覆盖回 A 并降级为 suspect。三服务均复现。 |
| P0-2 Server2 health 假就绪 | server2.py；真实 UDP Listener recvfrom 故障、真实 HTTP health 查询 | **已复现**：recvfrom 故障进入退避等待期间，health 仍返回 HTTP 200、ready=true、udp_status=listening；Listener 重新 bind 后再次 ready。仅对 Server2 health 入口成立，不扩展为 chat.py/rescue2.py 均有同类 health 接口。 |
| P0-3 退避期间旧 Socket 发送 | chat.py、rescue2.py、server2.py v2；server2.py legacy | **已复现**：退避窗口内发送入口仍取得全局发布的旧 Socket，sendto 成功，真实 loopback receiver 收到数据；v2 包解码为 chat.message。Rescue2 虽先将 UDP_OK=false，发送入口仍只检查 Socket 引用/fd，未以该标志拒绝发送。 |
| P0-4 旧 Dispatcher 任务跨 Listener 重建 | chat.py、rescue2.py、server2.py；真实 UDP、真实 Listener 重绑、真实 SQLite | **已复现**：旧 Listener 已提交的 Message lane 任务在新 Listener bind 后继续执行并完成两条消息的 durable claim；测试同时观察到旧任务尝试经已关闭的旧 Socket 发送 ACK。**未证明 ACK 成功送达**。 |

#### 二、跨服务统一因果链

三个 Python 服务共用 BoundedPacketDispatcher。当前队列项只有 (envelope, sock, addr)；Dispatcher 按 ACK、Peer、Message 分 lane，每 lane 独立 worker，submit 时不捕获 Listener Generation / Socket Lease / ingress 顺序。Listener 重建不会自动替换或关闭模块级 Dispatcher。

1. UDP receive loop 在单个 Listener Socket 上接收并解码数据报，将裸 Socket 与远端 endpoint 放入 Dispatcher。
2. Peer HELLO 与 chat.message 进入不同 lane，二者没有跨 lane FIFO 保证。
3. HELLO handler 与消息 handler 都调用共享 record_peer()。其 SQLite UPSERT 对 endpoint IP/port 直接采用当前执行 handler 的输入；没有 ingress revision、Listener Generation 或 endpoint observation CAS。
4. 因此旧消息 handler 即使在新 HELLO 之后才执行，也能把 endpoint 写回旧值。数据库的 last_seen_at 使用处理时的 time.time()，不能还原网络接收顺序。
5. Listener 收包失败后，三个服务都在 finally 中清理全局 Socket 引用并 close；但异常处理中的 backoff sleep 发生在 finally 之前。退避期间旧 Socket 仍可能保持发布。Server2 的 UDP_LISTENING=false 也在 finally 才执行；Rescue2 在 except 中先设 UDP_OK=false，旧 Socket 引用仍保留到 finally；chat.py 没有同等 Listener readiness 标志。
6. 发送入口主要只检查全局 Socket 非空及 fd 有效，不检查该 Socket 是否仍属于当前 Listener 生命周期，因此退避窗口内仍可能发送。
7. 旧 Dispatcher worker 不知道自己处理的是哪一代 Listener 的 ingress；因此它可以在 Listener 重绑后继续完成持久化，并继续尝试使用捕获的旧 Socket 回 ACK。

**根因不是四个互不相关的单点 bug**，而是 Python ingress/dispatch/data-plane 缺少统一、不可变的资源世代上下文；接收状态、发送授权、任务执行资格和 Peer endpoint 写入顺序没有共享明确的生命周期边界。

#### 三、服务差异（不得抹平）

- chat.py：异常后先 backoff sleep，再进入 finally 清除当前全局 Socket 并关闭；没有单独的 UDP ready 布尔状态。
- rescue2.py：异常处理先将 UDP_OK=false，再 sleep；但 UDP_LISTENER_SOCKET 直到 finally 才清空，发送函数未依赖 UDP_OK 作授权。
- server2.py：UDP_LISTENING=false 位于 finally；health 的 ready 仅由 SQLite SELECT 1 与该布尔值组合，故退避窗口内可错误 ready。
- 三者共用 Dispatcher 和 record_peer()，但只有 Server2 有本轮被动态验证的独立 HTTP health 行为。

#### 四、统一修复约束（当前仅冻结约束，不是实现授权）

1. **身份分层**：Service Epoch、Listener Generation、具体 Socket Resource Owner/Lease、逻辑 Path Generation 必须区分。Listener/Socket 重建不自动代表逻辑 Path 消失，不得机械推进 Path Generation。
2. **Ingress Context**：数据报入队前捕获不可变上下文，至少包括 Service Epoch、Listener Generation、精确 Socket/Owner 身份、远端 endpoint、接收时单调递增的 ingress sequence/时间。若未来要做本地 Peer×Path，必须补足真实本地 ingress Path 证据；不能从 wildcard Socket + 远端 addr 猜本地接口。
3. **任务分权**：已被当前服务接纳的完整消息可以按 Message ID 幂等完成 durable claim；但旧 Listener 任务不得因继续持有旧 Socket 就获得当前 Peer route 写权限或 ACK 发送权限。消息持久化、Peer/Path 状态更新、ACK 发送是三个独立授权点。
4. **endpoint 单调性**：Peer route 更新必须比较接收顺序/世代与证据等级。旧 ingress 的 suspect 观察不能覆盖更新的 endpoint，也不能将更新的 nonce-verified active route 降级。不能只用 handler 执行时间或 wall-clock last_seen_at 代替 ingress 顺序。
5. **Challenge 绑定**：nonce challenge 除 Peer ID 和 endpoint 外，还应绑定发起方当时的 ingress/Listener 资源上下文；challenge 完成后必须复核该上下文仍有效，不能让旧挑战更新新 Listener/Path 的路由状态。
6. **Socket 退役与发送授权**：进入 backoff 时先原子撤销旧 Socket 的当前发布/发送资格，再进行物理 close 和等待；发送必须 O(1) 复核精确当前 Lease，并使“检查当前性 + 单次 sendto”与撤销互斥。不得把 DB、分片窗口、重试 sleep 或长操作放入锁内。
7. **Readiness 契约**：Server2 必须在 Listener 接收能力失效时立即转为 degraded/not-ready，不能等 finally；区分进程 alive、DB ready、UDP bound、receive loop active。health 查询不应以一个滞后布尔值代表整个服务状态，也不应引入每次 health 请求的网络探测副作用。
8. **Dispatcher 资源边界**：Dispatcher 生命周期与单次 Listener Socket 生命周期分离；Listener 重绑时不能简单关闭 Dispatcher 并丢弃已接纳消息。任务继续 drain 时必须保留原始 Context，并对每一种副作用分别校验。普通单路径快路径保持 O(1)，不新增常驻扫描/线程。
9. **ACK 失败恢复**：若旧 Context 已失效，不得使用已关闭 Socket 发 ACK；优先让发送方按原 Message ID 重试，由当前有效 ingress 通过幂等 claim 返回 ACK。只有证明新 Listener 与旧 ingress 属于同一逻辑路径且发送授权有效时，才可另行论证使用当前 Socket 回 ACK。
10. **跨端一致而不共享本地代数**：Python 应复用 Android LanChatDispatchContext 的精确绑定思想，但 Python 的 Listener Generation/Socket Owner 必须本地生成、本地校验；不得复制 Android Service Epoch、Path Generation 或 Resource Owner token，也不能让一端的状态代替另一端。

#### 五、尚未动态验证的邻接风险与阶段状态

- **P0-1b 已从待验证转为动态确认**：新 endpoint B 完成 nonce challenge 并成为 active 后，旧 Message lane A 仍可将其 endpoint 覆盖回旧地址，并把状态降级为 suspect；chat.py、rescue2.py、server2.py 三服务均复现。
- 本轮没有证明旧 Socket ACK 成功送达；没有覆盖多片段任务跨 Listener 世代的部分持久化/最终 claim 语义。
- 本轮未动态验证 Android TrackingService 的同类收包/发送/Peer 状态路径；Android 已有精确 LanChatDispatchContext、Listener Generation、Resource Owner 和 Path Gate 设计，仍需对照确认所有异步副作用均传播上下文。
- 本轮没有执行 SIGTERM/KeyboardInterrupt、Dispatcher close-vs-submit、服务级 drain、systemd 有效属性、真实双网卡出站接口、真机/OEM 和资源预算测试。
- **阶段0仍为 IN_PROGRESS / NOT PASSED**。本轮仅完成 Python 三服务 P0-1～P0-4 的隔离动态故障注入与生产源码静态交叉审计；不能冻结阶段1、不能修改生产运行时代码或协议。

#### 六、下一步

1. 在隔离测试分支补充分片跨 Listener 世代故障注入：分别覆盖 fragment ACK、分片持久化/组装、完整消息 claim 和最终 Chat ACK；区分可继续 drain 的 durable work 与必须撤销的旧 Socket/route 副作用。
2. 验证旧 `peer.ack` challenge 跨 Listener 世代完成时，是否仍能激活/覆盖当前 route；挑战应绑定发起时的 ingress/Listener 资源上下文。
3. 将 Android 生产 Ingress Context / Gate 与 Python 当前缺口逐项映射，特别核查 ACK/Fragment handler 是否把 Context 传递到每个异步副作用，识别共同契约与平台本地生命周期差异。
4. 继续阶段0剩余的服务停服、真实 systemd unit、网络路径/接口证据与资源预算审计。以上完成并经用户审阅前，阶段0不退出。


### 阶段 0 审计补充 0.33：旧 Peer Challenge 跨 Listener 世代动态验证与 Android/Python 对照（2026-12-05）

#### 一、P0-1c：旧 Listener 发出的 nonce challenge 可在新 Listener 激活路由

- 测试仓库提交：`shua00/rebackmyphone3test`，分支 `test/ts-net-01-p0-ingress-lease-20261205`，提交 `7e17bba49f6244e597dc7cc9bd7f6b0e6dd550ec`；仅修改 `tests/test_lan_p2p_core.py`。
- Actions Run [47513465639](https://github.com/shua00/rebackmyphone3test/actions/runs/47513465639)：workflow_dispatch，精确检出上述提交，8/8 Jobs 成功。Python 全量 617 项通过、1 项跳过；三节点模拟器 Linux/Windows 各 57 项通过；Rescue2 参考模型 Linux/Windows 各 15 项通过；Windows Socket Binding 14 项、1 项跳过；Android APK 构建成功。
- 新测试 `test_p0_1c_old_listener_challenge_can_activate_route_after_rebind_all_services` 在 chat.py、rescue2.py、server2.py 三服务全部通过缺陷复现断言：第一代 Listener 的 nonce challenge 仍处于有效 TTL；第一代 Listener 故障并退役，第二代 Listener 完成重新 bind；随后把旧 challenge 对应的 `peer.ack` 发给第二代 Listener，数据库中该 Peer 仍被更新为 endpoint 127.0.0.1:8888、状态 `active`。
- unittest 的 `ok` 表示“旧 challenge 跨世代仍可激活路由”的缺陷复现断言成功，不是行为正确。该测试使用真实本机 UDP Listener/SQLite 和受控文件屏障；不代表真实多网卡或设备现场已复现。
- 该结果把 P0-1c 从静态缺失约束升级为三服务动态确认：Python challenge 仅绑定 Peer ID、endpoint、nonce 与 TTL，没有绑定发起挑战时的 Listener Generation / Socket Owner；新 Listener 接收旧 nonce 后可完成 challenge 并激活 route。

#### 二、Android/Python Ingress Context 对照（静态源码审计）

| 维度 | Android 生产基线 | Python 三服务生产基线 |
|---|---|---|
| 异步 ingress 上下文 | `LanChatDispatchContext` 绑定精确 Socket、Listener Generation、Path Version、Resource Owner | Dispatcher 项为 `(envelope, sock, addr)`，没有 Listener Generation / Socket Lease |
| 旧 Socket ACK 发送 | Path Gate / Lease 复核后才允许发送 | 已动态确认旧任务可尝试经旧 Socket 发送 ACK |
| Fragment 路径 | Fragment Receive Coordinator 传播 Context；分片持久化后、ACK 前复核当前 Lease | 分片处理链没有 Listener 世代授权复核；跨世代动态矩阵仍待补齐 |
| Peer challenge | Pending challenge 保存 Socket、Listener Generation、Path Fingerprint、Resource Lease；控制队列执行前后多处复核 | challenge 记录没有 Listener Generation / Socket Owner；P0-1c 已动态确认旧 nonce 可在新 Listener 激活 route |
| Peer route 写入 | Peer 控制操作经单线程 `lanChatControlExecutor` 串行；仍需验证 Listener revoke 与 DB commit 的并发边界 | Peer lane 与 Message lane 分离；`record_peer()` 缺少 ingress revision / generation / evidence-level 单调门禁 |

**Android 结论边界**：源码中存在精确上下文和多阶段复核，且 Peer 控制队列为单线程 FIFO；这降低了旧 challenge 跨世代提交的风险，但尚不能据静态代码宣称不存在“检查后 Listener 被撤销、随后 DB commit”的竞态。Android 同类动态故障注入尚未完成。

#### 三、当前 P0 证据状态更新

- P0-1 / P0-1b：chat.py、rescue2.py、server2.py 的旧 Message ingress 可覆盖新 endpoint，且可将 nonce-verified active endpoint 降级为 suspect；动态确认。
- P0-1c：三服务旧 Listener challenge 可在新 Listener bind 后被接受并激活 route；动态确认。
- P0-2：Server2 health 在 Listener recvfrom 故障退避窗口错误报告 ready；动态确认。
- P0-3：退避期间旧 Socket 仍可被发送入口使用；动态确认。
- P0-4：旧 Dispatcher 任务跨 Listener 重建继续 durable claim，并尝试通过旧 Socket 发送 ACK；动态确认。ACK 成功送达未证明。
- Fragment 分片持久化/重组/最终 claim 的跨世代细分矩阵、Android 同类动态对照、challenge 撤销与 DB commit 竞态仍未验证。

#### 四、下一步

1. 在隔离测试分支实现 Fragment 跨 Listener 世代故障注入，分别记录 fragment ACK、分片持久化、重组、完整消息 claim、最终 Chat ACK 和 Peer route 更新；不能把可安全 drain 的 durable work 一概取消。
2. 对 Android 做 challenge revoke-vs-DB commit 并发故障注入，并补齐 Fragment/ACK 全链路 Context 传播验证。
3. 汇总 Service Epoch、Listener Generation、Socket Lease、Path Generation、Ingress Sequence、Endpoint Evidence Level、ACK route eligibility 的平台本地契约，识别共同不变量与平台差异；不得直接复制两端本机代数。
4. 继续 Python 服务级 shutdown、systemd 有效属性、真实接口路径、真机/OEM 和资源预算审计。

阶段 0 仍为 IN_PROGRESS / NOT PASSED。此次仅更新审计证据和测试仓库，不构成修复授权；生产运行时代码、生产测试、依赖和协议均未修改。


### 0.34 Android Outbox target 状态门禁：attempt reservation 被误判为 final ACK（2026-12-06）

#### 一、生产源码基线与状态语义

- 生产权威分支：`shua00/rebackmyphone3:feature/lan-p2p-v2-only`。
- 当前生产 HEAD（本次文档修正前）：`8a5eaf0906e6a2bf7f21c05f4121164d7eb02b93`；运行时代码基线仍为 `ed388ef825cc6001ee6cc6933ade2be92acf2dfb`。
- 只读审计基线：`426d5c89fd7e1f0c3b7599c290978bb8fe16c647`。
- 当前生产 `LanChatStore.java` Blob 为 `976899b9ad71e3a817455814eb155b6748e64308`，与上述审计基线 Blob 完全一致；隔离测试针对的 Android Store 逻辑与生产源码字节一致。
- `LanChatDeliveryState` 定义：`TARGET_PENDING="pending"`、`TARGET_ATTEMPT_RESERVED="sent"`、`TARGET_ACKED="acked"`。`sent` 表示 `markAttempt()` 已持久化预留发送预算，不代表最终 ACK。
- 生产基线 `markAttempt()` 将目标状态改为 `sent`；原 `isTargetAcked()` 仅将 `pending` 视为未 ACK，导致 `sent` 被当成最终 ACK；原 `isTargetFragmentAcked()` 也仅接受 `pending`，使 `sent` 下所有分片都被视为已 ACK。
- 发送流程先执行 `markAttempt()`，再进入 `dispatchIfPending()` 并查询 ACK 门禁。因此目标刚预留预算，就可能在真正 UDP send 前被误判为完成。

#### 二、动态证据：生产代码等价副本复现

- 隔离测试仓库：`shua00/rebackmyphone3test`；分支：`test/ts-net-01-p0-ingress-lease-20261205`。
- 首轮真实发送入口探针：Run `47574318132`，测试提交 `0418b488043b87721d9c90a3b815cdbd883c742b`。
- Android 日志观察到 `sendCalls=0`、`socketCurrent=true`、`targetCount=1`，目标状态为 `sent`。Socket 仍是当前资源且预算已预留，但 UDP 发送函数没有被调用。
- 动态测试使用与生产 Blob 相同的 Store 代码、真实 SQLite 和真实 Outbox sender 入口；后续修复验证的数据报经 loopback relay 转发并由接收端解码。它验证生产发送逻辑与协议数据，不是两台手机之间的真实 LAN 现场验收。

#### 三、隔离修复与回归

- 隔离修复提交：`0e62357acaf9822d6cdb1ba62aa1cb53cb978033`，修改测试仓库生产代码副本 `LanChatStore.java` 并新增状态门禁测试。
- 修复后 `isTargetAcked()` 仅对 `TARGET_ACKED` 返回 true；`TARGET_PENDING` 与 `TARGET_ATTEMPT_RESERVED` 返回 false；缺失、未知状态和存储异常继续 fail-closed。
- 修复后 `isTargetFragmentAcked()` 对 `TARGET_ACKED` 返回 true；对 `TARGET_PENDING` 与 `TARGET_ATTEMPT_RESERVED` 查询持久化 bitmap；未知状态、缺失行、非法 bitmap 和存储异常继续 fail-closed。
- `acknowledgeTargetFragment()` 原本允许在目标 final ACK 前更新分片位图；该语义保留。已 ACK 分片仍被抑制，未 ACK 分片可继续发送。
- 新增 `attemptReservationIsNotFinalAckAndFragmentBitmapRemainsAuthoritative`：使用真实 SQLite recipient snapshot；先 ACK 分片 0，再执行 `markAttempt()`；验证目标未 final ACK、分片 0 仍被抑制、分片 1 仍可发送；最终 ACK 后目标和后续分片发送均被关闭。
- 首轮修复 CI Run `47579791919` 的 Android Job 失败，是因为旧发送探针仍断言 `sendCalls=0`，即旧测试仍要求缺陷行为；随后更新真实发送测试为修复后预期。
- 修正后的回归提交：`f11148a72c9ad3bfa1ea51c992eb74f1bcfaf1e8`；测试重命名提交：`aa4723fe361c915c8406eee5cba8ecc360aec4e5`。
- 最终 CI Run [47580571988](https://github.com/shua00/rebackmyphone3test/actions/runs/47580571988)：精确检出测试分支 HEAD `aa4723fe361c915c8406eee5cba8ecc360aec4e5`，`completed/success`，8/8 Jobs 成功；Android 单元测试、Debug APK、Slim Release APK 及其余 Python/模拟器/参考模型/Socket Binding Jobs 均成功。
- Artifact `app-diagnostic-and-slim-apks`：817,961 bytes；SHA256 `0fc6cb01f4a5df477d9d8c83445d74ea6d1273dc905bf09de4a2f3cab1cd673b`。

#### 四、结论与权限边界

- **生产基线存在 P0 Outbox 状态门禁缺陷，已由静态源码与代码等价副本动态证据共同确认。** attempt reservation 与最终 ACK 是不同状态；将 `sent` 视为 ACK 会阻断正文发送，也会错误屏蔽未 ACK 分片。
- 隔离修复与自动化回归通过，只证明候选修复在隔离代码副本中的验证结果；不能表述为生产仓库已修复。
- 生产仓库未修改运行时代码、生产测试、依赖或协议；未将测试分支合并或同步到生产分支。运行时代码 HEAD 仍为 `ed388ef825cc6001ee6cc6933ade2be92acf2dfb`。
- 生产修复仍需单独审议：完整核对目标状态所有写入点、重试/恢复/最终 ACK 的事务语义及旧数据库状态兼容，再确定生产提交、CI、双机验证和回滚方案。
- 阶段0仍为 `IN_PROGRESS / NOT PASSED`；本项属于已确认的生产缺陷及隔离候选修复，不代表阶段0退出。


### 0.35 Android Fragment / ACK Ingress Context 传播与队列撤销边界（2026-12-06，只读静态审计）

#### 一、生产源码基线

生产分支当前运行时代码 HEAD 仍为 `ed388ef825cc6001ee6cc6933ade2be92acf2dfb`。本节核对文件 Blob 与只读基线 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647` 一致：

- `TrackingService.java`：`8be30a62c67033284ff141fd04ce508866f11101`
- `LanChatFragmentReceiveCoordinator.java`：`b5c7ba71304aa8eaf3c7838b70f0b5085a84f5c7`
- `LanChatDispatchContext.java`：`4ab22200e67a15a889d9e231933b9afc363998a3`
- `LanChatPathDatagramSender.java`：`8ad34ea00bd2816c2b483f417d0aed2d3b88c125`
- `LanChatFragmentReceiveCoordinatorTest.java`：`03cd45db614af010e27a05b40e9e4853452dd7e1`

本节只读源码和测试；未修改运行时代码、测试、依赖、协议或 workflow。

#### 二、Fragment 接收链：静态职责与授权点

1. Primary / Secondary Listener 在 Socket 注册后捕获固定 `LanChatDispatchContext`；每个数据报通过对应 Context 进入 `handleLanRealtimePacket()` / `handleSecondaryLanRealtimePacket()`。Secondary 在 receive 后再次确认 Instance、Socket 和 Lease 当前；Primary 在 receive 后也检查 Listener、Socket 与 Path 生命周期。
2. `handleAuthenticatedLanPacket()` 只接受由当前 Listener Context 进入的 path-scoped Fragment；存在路径指纹但无法捕获 Context 时拒绝入队。AP `BROADCAST_INGRESS` 是 receive-only，本轮仅允许 `peer.hello`，不会作为普通 Fragment/ACK ingress。
3. `processAuthenticatedLanChatFragment()` 将同一 Context 传给 `LanChatFragmentReceiveCoordinator`。Coordinator 在持久化前检查 Context；分片写入 `LanChatStore.storeIncomingFragment()` 后再次检查；发送 Fragment ACK 前检查；ACK 发送通过 `sendLanUdpPacket(context,...)` → `LanChatPathDatagramSender` → `LanDispatchGate`，最终在 Gate 内复核精确 Lease/Owner。
4. 完整分片组装后，在 Inbox commit 前复核 Context；Inbox durable commit 成功后清理分片会话，再复核 Context；只有 Context 仍有效时才发送最终 `chat.ack`。若 Inbox 已提交而 Context 随后失效，返回 `INBOX_COMMITTED_STALE`，保留 Inbox 并抑制旧 Listener ACK。该 durable-work drain 与旧 Socket 发送授权分离，方向符合既定契约。
5. `sendAuthenticatedChatAck()` 自身检查 Context 与 Socket 身份，并通过 Path Gate 发送。`sendAuthenticatedChatFragmentAck()` 没有同样的前置身份判断，但它调用的 `sendLanUdpPacket()` 拒绝 null Context，Path Datagram Sender 也只使用捕获 Context 的 Socket 并在 Gate 内复核。因此正常调用链的实际发送仍受 Gate 保护；两者前置检查不对称属于可维护性差异，不单独定为缺陷。

#### 三、入站 Fragment ACK / 最终 Chat ACK 的异步处理

- `chat.fragment.ack` 与 `chat.ack` 在 `handleAuthenticatedLanPacket()` 中捕获 source endpoint、Store 和 ingress Context 后，分别提交到 `lanChatAckExecutor`。
- `processAuthenticatedLanChatFragmentAck()` 与 `processAuthenticatedLanChatAck()` 都在 worker 开始时要求 `ingressContext != null && ingressContext.isCurrent()`；随后才执行 `findCurrentPeerRouteBinding()`、成功发送端点/尝试端点校验，并在持久化 ACK 前再次检查 Context。
- Fragment ACK 的目标位图写入由 `runLanChatTargetAckMutation()` 串行化；写入后再排队 `scheduleLanChatFragmentWindowAdvance()`。窗口推进再次检查原 ingress Context，且每个后续 Fragment 仍经 Target Dispatch Coordinator 与 Path Gate。
- Final Chat ACK 只有经过当前 RouteBinding、已成功发送端点或受限的 discovery window 验证，才会写入 `store.acknowledge()`；`last_attempt_endpoint` 仅作为一次短暂等待成功发送证据的线索，不直接构成 ACK 来源证明。

#### 四、发现的静态竞态候选：已接收 ACK 可能因 Listener 撤销而被丢弃

**静态行为链：**

1. Listener receive loop 收到数据报时，先确认该 Socket/Listener/Path 仍有效，再把 `chat.fragment.ack` 或 `chat.ack` 排入 `lanChatAckExecutor`。
2. 入队项传递了 Context 和远端 endpoint，但没有在入队前固化 ACK 所需的 RouteBinding / endpoint provenance snapshot。
3. 若 Listener Lease 在 worker 执行前被撤销，worker 的首个 `ingressContext.isCurrent()` 检查会失败并直接 return。
4. 即使移除该首个检查，后续 `findCurrentPeerRouteBinding()` 也会在已撤销的 Registry 上重新查询；单 Listener 兼容 endpoint fallback 还要求当前 `unicastListenerCount()==1`，Listener 撤销后可能不再成立。
5. 因而：**数据报在有效 Listener 上已接收并入队，但 worker 执行前发生 Listener revoke 时，当前实现可能丢弃这份已接收的消息级 ACK 证据。**

**风险边界：**

- 这是从生产源码控制流可直接推导的静态竞态候选；本轮没有通过真实 `TrackingService` ACK Handler、真实 ACK Executor 屏障和 Listener revoke 并发注入动态复现。
- 影响是 Fragment ACK 位图或最终 Outbox ACK 可能未及时落账，导致分片/消息重传、completion probe 和投递状态延迟；目前没有证据证明它会造成已持久化 Inbox 消息丢失。
- 项目契约允许已认证的 Fragment ACK / Chat ACK 作为消息级持久化证据 drain，不应仅因本地 Listener 重建而机械丢弃；但旧 Listener 不得继续获得 Peer route 更新或旧 Socket 发送权限。
- 候选设计方向：在接收线程确认 Context 当前时，生成不可变的 ingress receipt，固化必要的 endpoint / route provenance / ingress path 身份；ACK worker 可以凭该已接纳证据完成 message-scoped ACK durable mutation，但任何后续 UDP 发送仍必须重新取得当前有效的发送 Lease。不得把旧 Context 转换成新 Socket 的发送授权，也不得仅凭裸 source endpoint 重新信任 Peer。

#### 五、现有测试覆盖与缺口

| 测试 | 已覆盖 | 未覆盖 |
|---|---|---|
| `LanChatFragmentReceiveCoordinatorTest` | 乱序分片、Inbox commit 前置于最终 ACK、Inbox 失败保留分片、stale ingress 阻止 ACK、分片 ACK 失败后重试、Store reopen、重复完成探测 | 未启动真实 TrackingService Handler；AckSender 与 IngressGuard 是测试替身 |
| `LanChatDispatchContextTest` | 精确 Socket/Path/Owner Context；Owner 撤销后旧 Context 无法通过 Gate dispatch；广播 ingress 无法借用旧/不匹配 Unicast Lease | 未验证 ACK 已入队后 Listener revoke 时的 durable ACK drain |
| `LanChatStoreFragmentSessionTest` / `LanChatStoreDeliveredFragmentTest` | SQLite 分片持久化、重启恢复、重复/冲突分片、TTL/容量、Inbox 与缓存清理关系 | 不覆盖 TrackingService ACK 队列与 Listener 世代并发 |
| `LanChatTargetDatagramDispatcherTest` | 真实 loopback 数据报、目标级发送与 ACK 互斥、旧 Context 不得借用替代 Lease | 不覆盖真实 Fragment ACK / Chat ACK Handler |

生产基线测试目录中没有真实 `TrackingService` Fragment receive / Fragment ACK / final Chat ACK Handler 的端到端 Robolectric 并发测试。与 Peer Challenge 相比，这条链尚缺真实 Handler 注入。

#### 六、阶段0后续验证要求

1. 在隔离测试分支通过真实 receive loop/真实 `handleAuthenticatedLanPacket()` 将 ACK 入队，在 ACK worker 执行前用 Barrier 撤销旧 Owner/Lease 并重建同 Path Generation 的新 Listener；释放 worker，分别验证 Fragment ACK 位图与 final Chat ACK 是否按已接收证据完成 durable mutation。
2. 同一测试必须证明旧 Socket 不会发送任何 ACK、Fragment 或后续窗口数据报；若需要继续发送，只能显式使用当前有效 Lease。
3. 增加无效 endpoint、错误 Peer、未认证包、未成功发送 endpoint、已关闭 discovery window 等负向对照，防止“允许旧 ACK drain”扩大为任意 source endpoint 可写账本。
4. 独立验证 Inbox commit 与 Listener revoke 竞争：Inbox commit 成功可 drain，旧 Socket final ACK 必须被 Gate 拒绝；新 Listener 收到 completion probe 后可以基于 durable Inbox 重复最终 ACK。
5. 在上述动态证据完成前，将本项标记为 `STATIC_RACE_CANDIDATE / DYNAMIC_NOT_VERIFIED`，不升级为已动态确认缺陷，不修改生产运行时代码。

阶段0继续 `IN_PROGRESS / NOT PASSED`。


### 0.36 Outbox target status 写入/读取完整性复核（2026-12-06，只读）

#### 一、状态定义与写入点

生产基线 `LanChatDeliveryState` 的目标状态仅有三种：

| 状态 | 字面值 | 含义 |
|---|---|---|
| `TARGET_PENDING` | `pending` | 收件目标已冻结，尚未预留本次发送预算 |
| `TARGET_ATTEMPT_RESERVED` | `sent` | `markAttempt()` 已持久化预留发送预算；不表示最终 ACK |
| `TARGET_ACKED` | `acked` | 收到并持久化经过认证的最终消息 ACK |

静态枚举 `LanChatStore.java` 目标状态写入点：

- 收件目标快照创建：写 `pending`。
- 首次发现窗口内经过准入的 message-scoped ACK：写 `acked`。
- `markAttempt()`：在 SQLite 事务中将非 `acked` 目标写为 `sent`，同时递增 `attempt_count` 并保存 `last_attempt_endpoint/last_attempt_at`。
- `recordTargetSendError()`：只更新 `last_error`，不回退目标状态。
- `recordSuccessfulSendEndpoint()`：只写入 `last_endpoint/last_sent_endpoint` 和清除错误，不改变目标状态；即使 ACK 已先落账，也保留真实成功发送端点证据。
- `initializeTargetFragmentProgress()` / `acknowledgeTargetFragment()`：只更新分片数量/ACK bitmap，不把分片 ACK 提升为最终目标 ACK；`acknowledgeTargetFragment()` 对任何非最终 `acked` 状态均可更新位图。
- `acknowledge()`：将目标状态写为 `acked`，并在事务内按已 ACK 目标数更新消息级 `delivered/pending/retry_paused` 状态。

#### 二、读取与重试语义交叉核对

- `allTargetsAcked()`、消息投递汇总、发现窗口结束结算均以 `status='acked'` 计数；`sent` 不会被统计为最终送达。
- Retry / Recovery / attempt-budget 查询普遍使用 `status!='acked'` 判断未最终 ACK 的目标；因此 `sent` 仍保留重试资格和预算核算。
- `TrackingService` 直接读取 `Target.status` 的调用点均以 `"acked".equals(status)` 区分已完成目标；`sent` 被保留为尚未完成目标。
- `LanChatTargetDispatchCoordinator.dispatchIfPending()` 是实际发送前的状态门禁：先调用 `isTargetAcked()`，分片发送再调用 `isTargetFragmentAcked()`，随后才执行数据报发送。
- 因此状态语义冲突的实际影响面收敛为这两个 ACK 查询方法及其 Coordinator 调用：原实现只承认 `pending` 为未 ACK，错误地将合法的预算预留状态 `sent` 当成 final ACK；其他目标计数和 retry 查询没有同样的错误判定。

#### 三、隔离候选修复的范围评估

- 候选修复只需调整 `isTargetAcked()` 和 `isTargetFragmentAcked()` 对已知状态的判定：`acked` 为 true；`pending/sent` 为 false 或继续读取 bitmap；未知/缺失/存储异常保持 fail-closed。
- 目标状态字面值和数据库 schema 不变，不需要新增列或迁移；历史数据库中的 `sent` 记录本来就是既有 `markAttempt()` 写入的预算预留状态，修复后应重新具备按预算重试的资格。
- `recordSuccessfulSendEndpoint()` 与 final ACK 可能并发：当前实现允许成功发送端点证据在 ACK 后补写，且不覆盖 `acked` 状态；该语义应保留。
- 分片 ACK 仍只修改 bitmap；只有 `acknowledge()` 才将目标推进到 final `acked`。必须保留这个边界。
- 本次隔离候选的真实 SQLite 测试已覆盖 `pending → sent` 后整体目标仍未 ACK、已 ACK 分片仍被抑制、未 ACK 分片可继续发送，以及最终 `acked` 后阻断后续发送；真实 Outbox sender loopback 测试另行覆盖实际数据报调用和解码。

#### 四、结论与尚未完成事项

- 状态写入/读取静态交叉审计没有发现第三个将 `sent` 当作最终 ACK 的同类读取点；已发现错误集中在两个门禁方法。
- 这使隔离修复的代码改动范围较小，但不等于无需生产回归。生产修复前仍需审查真实 ACK 入队/Listener revoke 竞态（见 §0.35）、SQLite 事务并发、进程在预算预留后崩溃的恢复行为及最终 ACK 重复提交。
- 本节是生产基线只读调用图结论；未修改生产运行时代码或生产测试，也未将隔离修复合并。


### 0.37 Android 已入队 Fragment ACK / Final Chat ACK 跨 Listener revoke 动态复现（2026-12-06）

#### 一、测试目标与基线

目标：验证一个已在有效 Listener 上接收、通过 v2 HMAC 解码并进入 ACK Executor 的 Fragment ACK / Final Chat ACK，在 worker 执行前 Listener 被撤销、同 Path Generation Listener 重建后，是否仍可作为已接收的消息级证据完成 SQLite durable ACK mutation。

生产代码审计基线：`426d5c89fd7e1f0c3b7599c290978bb8fe16c647`；生产运行时代码 HEAD：`ed388ef825cc6001ee6cc6933ade2be92acf2dfb`。

隔离测试仓库：`shua00/rebackmyphone3test`；分支：`test/ts-net-01-p0-ingress-lease-20261205`。
- 测试提交 SHA：`92174aa1c0c125ff44bcd9003aafcfea63fbe953`。
- 测试文件：`app/src/test/java/com/example/devicefinder/TrackingServicePeerChallengeHandlerTest.java`，Blob `0bcc12adb06fc6a599fc2b67d3e9c9127faaf666`。
- 真实生产 Handler 文件 `TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`，与生产审计基线一致。
- 测试方法：`authenticatedAcksQueuedOnCurrentListenerAreDroppedAfterSamePathRebind`。

#### 二、动态注入时序

1. Robolectric 启动真实 `TrackingService`，使用真实 `LanChatStore` SQLite、`LanChatListenerRuntime`、`LanChatPathRegistry`、`LanPathLifecycle`、`LanPathResourceOwner` 和 `LanChatDispatchContext`。
2. 建立一个当前有效的 Unicast Listener Context，并在 Registry 中登记 Peer 的精确 endpoint + Path + Socket + Listener Generation RouteBinding。
3. 在 SQLite 创建两个真实 Outbox target：一个初始化为两片 Fragment bitmap `00`；另一个用于最终 `chat.ack`。
4. 阻塞真实单线程 `lanChatAckExecutor`，通过真实 `handleSecondaryLanRealtimePacket()` 接收两份使用共享密钥正确 HMAC 编码的 ACK。
5. 检查 ACK Executor 队列中确实已有两个任务，且在 worker 被阻塞时 SQLite bitmap 仍为 `00)、final target 仍未 ACK。
6. 通过 `LanDispatchGate.withPathWrite()` 撤销旧 Resource Owner 并移除旧 Listener Lease。
7. 不改变 Path Generation，注册新 Socket / Owner / Lease，捕获新的有效 Context，并在 Registry 重新登记同一 Peer endpoint。
8. 确认新 Listener Context 当前有效、同 Path Generation、Peer RouteBinding 已恢复后，释放旧 ACK worker并等待 Executor barrier。

#### 三、动态观察结果

- 旧 ACK worker 首先执行 `ingressContext.isCurrent()`；由于原 Listener Lease 已撤销，Context stale，两个处理函数都提前 return。
- Fragment ACK bitmap 保持 `00`，没有写入 fragment 0 的 ACK 证据。
- Final Chat ACK target 仍为非 `acked` 状态，未完成 `store.acknowledge()`。
- 与此同时，新 Listener Context 仍 current，Registry 中同一 Peer 的新 RouteBinding 已存在。
- 因而本次丢弃并非没有可用新路径，也不是未认证包或无路由来源；是 worker 对原 Listener Context 的当前性要求覆盖了已接收 ACK 的 message-scoped durable mutation。

#### 四、CI 证据

- Run [47595546360](https://github.com/shua00/rebackmyphone3test/actions/runs/47595546360)：`completed / success`，精确 `head_sha=92174aa1c0c125ff44bcd9003aafcfea63fbe953`，分支为隔离测试分支，事件为 push。
- Python 服务测试、三节点模拟器 Linux/Windows、Rescue2参考模型、Windows Socket Binding 均通过；Android `testDebugUnitTest`、Debug APK、Slim Release APK 构建成功。
- Artifact `app-diagnostic-and-slim-apks`：817,965 bytes；SHA256 `ad45307e8b2ac08201c1fd380c968ba1a9b009fd432647b9b8eca2d7691cd9f3`。
- Android Job 日志确认 `testDebugUnitTest` 执行并成功，后续 `assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false` 均成功。

#### 五、结论与边界

- **原 §0.35 静态竞态候选已升级为真实 TrackingService Handler 的动态确认缺陷。** 已认证并进入真实 ACK 队列的 Fragment ACK 与 final Chat ACK，可能因 worker 执行前 Listener revoke 而未能持久化。
- 已证明 durable ACK mutation 丢失；尚未直接验证 Outbox 后续真实重传次数、端到端投递延迟或用户可见影响。
- 当前探针只覆盖有效 Peer RouteBinding + 正确 HMAC 的正向场景；未覆盖错误 Peer、错误 endpoint、错误 HMAC、已关闭 discovery window 等负向对照。修复不得将裸 source endpoint 或旧 Context 转换为无条件 ACK 写入权。
- 候选修复方向：在 Listener 当前且 ACK 入队时固化不可变的 ingress receipt（至少包括经过认证的 Peer、精确 endpoint、path / listener provenance、消息 ID 和 ACK 类型/分片索引，并证明当时存在有效 RouteBinding 或符合受限 discovery-window admission）；worker 可凭该 receipt 完成 message-scoped SQLite ACK mutation。任何后续 UDP 发送、Peer route 更新或新 endpoint 信任必须重新检查当前 Lease，旧 Socket 不得复活。
- 下一步在隔离分支增加负向对照和修复后正向回归；在其证据充分前不修改生产运行时代码。阶段0仍 `IN_PROGRESS / NOT PASSED`。


#### 0.37.1 ACK revoke 探针正向控制与认证负向控制（2026-12-06）

为排除“ACK Handler 本身不能正常写账”或“测试只覆盖了无效输入”的解释，在原动态探针基础上增加同一真实 Handler 的控制组：

- 正向控制：使用同一个新 Listener Context、同一个 Peer endpoint 和正确 HMAC，发送新的 Fragment ACK 与 Final Chat ACK；不撤销 Listener，等待真实 ACK Executor barrier。结果 Fragment bitmap 从 `00` 变为 `10`，final target 变为 ACKed。
- 认证负向控制：对一个存在的 Outbox target 构造字段合法但使用错误共享密钥编码的 `chat.ack`。真实入口拒绝 HMAC；ACK Executor 队列长度不增加，SQLite target 保持未 ACK。
- 因而动态矩阵现有：
  1. 有效 HMAC + 有效 Peer RouteBinding + 旧 Listener revoke/rebind：已入队 ACK 丢失（缺陷复现）。
  2. 有效 HMAC + 新 Listener 始终 current：Fragment / Final ACK 均正常落账（正向控制）。
  3. 错误 HMAC：不进入 ACK durable worker，不写 final ACK（认证负向控制）。
- 本轮仍未增加“正确 HMAC 但错误 endpoint / 错误 Peer ID”的负向控制；后续 ingress receipt 设计必须补齐，防止仅凭 HMAC 或裸 endpoint 扩大 ACK 授权。
- 加强测试提交：`3a503967abbad9f54de9e74aaaa9a027b8e6f579`，仅修改 `TrackingServicePeerChallengeHandlerTest.java`。
- 最终 CI Run [47596058937](https://github.com/shua00/rebackmyphone3test/actions/runs/47596058937)：精确对应最终 SHA，`completed/success`；8 个 Jobs 全部 completed/success，包含 Python、Linux/Windows 模拟器、Rescue2 参考模型、Windows Socket Binding、Android `testDebugUnitTest`、Debug APK 和 Slim Release APK。
- Artifact `app-diagnostic-and-slim-apks`：817,659 bytes；SHA256 `d83cb2dcdbffb2025ffd77e7b2b6c5a82f6e9f3a013431b1bc44e5d14b9f85f7`。
- 此加强探针仍只验证 ACK durable mutation；没有验证实际 Outbox 重传次数、用户可见延迟或真实双机 LAN ACK 闭环。生产运行时代码仍未修改。


#### 0.37.2 Endpoint provenance 负向控制与最终探针状态（2026-12-06）

在 §0.37.1 的正向/认证负向控制基础上，再增加正确 HMAC 但错误 endpoint 的负向对照：

- 创建固定目标，其 SQLite 期望 endpoint 和当前 Registry RouteBinding 均为 `192.168.52.30:8888`。
- 使用正确共享密钥对同一 Peer ID 的 Fragment ACK 与 Final Chat ACK 编码，但将数据报 source endpoint 改为 `192.168.52.31:8888`。
- 通过真实当前 Listener Handler 入队并等待真实 ACK Executor barrier。
- 结果：Fragment bitmap 保持 `00`；Final Chat ACK target 仍未 ACK。即正确 HMAC + 正确 Peer ID 本身不足以绕过精确 endpoint provenance。

至此当前真实 Handler 动态矩阵为：

| 场景 | Fragment ACK | Final Chat ACK |
|---|---|---|
| 有效 HMAC + 正确 endpoint + Listener revoke/rebind 后 worker 执行 | 丢失，未持久化 | 丢失，未持久化 |
| 有效 HMAC + 正确 endpoint + 当前 Listener 持续有效 | bitmap 成功写入 `10` | 成功写入 final ACK |
| 错误 HMAC | 不进入 ACK worker | 不进入 ACK worker |
| 正确 HMAC + 错误 endpoint | bitmap 不变 `00` | 不写 final ACK |

- 最终探针提交：`08722327b1cb9d290b055d77e741d85b24242cb6`，文件仅为 `TrackingServicePeerChallengeHandlerTest.java`。
- 最终 CI Run [47596445684](https://github.com/shua00/rebackmyphone3test/actions/runs/47596445684)：精确对应最终 SHA，`completed/success`，8/8 Jobs completed/success；Python、Linux/Windows 三节点模拟器、Rescue2 参考模型、Windows Socket Binding、Android `testDebugUnitTest`、Debug APK 和 Slim Release APK 全部通过。
- Artifact `app-diagnostic-and-slim-apks`：817,637 bytes；SHA256 `f4b9f9e1a362629078ef24d307ae8734fe89a09ba83aa5bda78cf97a060061ef`。
- 该矩阵动态证明旧 Context 门禁丢失的是一份在接收时已经通过 HMAC、Peer ID、endpoint 和当前 RouteBinding 校验的 ACK 证据；同时证明正常 current-context 路径可落账，错误 HMAC / endpoint 不能落账。
- 尚未验证错误 Peer ID（与正确 endpoint 组合）、discovery window 关闭边界、实际 Outbox 重传次数和真实双机 LAN 端到端影响。生产运行时代码未修改。


#### 0.38 ACK ingress receipt 隔离修复与回归（2026-12-06）

**结论：隔离分支修复已通过完整 CI；生产运行时代码仍未修改。**

##### 修复边界

测试分支在 TrackingService 中增加私有不可变 AckIngressReceipt，仅为已接收的消息级 ACK 保存一次性 provenance：

- messageId、peerId、ACK 类型及 Fragment index。
- ingress pathFingerprint、精确 DatagramSocket、Listener/Path generation、resourceLeaseId。
- 接收端点与当时匹配的不可变 LanChatPathRegistry.RouteBinding。

Receipt 仅在已认证包进入 handleAuthenticatedLanPacket() 后捕获。捕获通过 LanChatDispatchContext.dispatch(lanDispatchGate, lanPathLifecycle, ...) 在 Path Gate read-side 内完成，与 Owner/Listener revoke 的 Path Write 串行化；只做短时内存检查，不在 Gate 内执行 SQLite 或网络 I/O。RouteBinding 必须匹配当前 Peer、endpoint、Socket、generation、PathVersion 和同一个 Resource Owner。

ACK worker 的规则：
- Receipt 与当前任务的 message/Peer/endpoint/ACK type/index/Context identity 全部匹配时，即使旧 Context 已撤销，也允许执行对应的 store.acknowledgeTargetFragment() 或 store.acknowledge()。
- 无 Receipt 时，继续要求 Context current，并沿用原有当前 RouteBinding、单 Listener legacy endpoint、discovery grace 等路径；Receipt 不放宽这些 fallback。
- Receipt 不写 Peer Directory、不更新 Registry、不更新兼容 Peer cache、不释放 Peer challenge、不授予任何发送权限。
- Fragment ACK 持久化后，窗口推进仍携带原 Context；旧 Context 已 stale 时，后续 UDP dispatch 继续由 Path Gate 拒绝。不能把 Receipt 转换成新 Listener 或旧 Socket 的发送 Lease。

##### 动态回归矩阵

真实 Robolectric TrackingService Handler、真实 SQLite、Registry、Runtime、Owner、Context、Path Gate、ACK Executor 和 Barrier：

| 场景 | 结果 |
|---|---|
| 正确 HMAC / Peer / endpoint ACK 在旧 Listener 入队；worker 前 revoke 旧 Lease、同 Path Generation 重建新 Listener；随后释放 worker | Fragment bitmap 00→10；Final Chat target 成为 ACKed |
| 新 Listener 始终 current 的正向对照 | Fragment / Final ACK 正常落账 |
| 错误 HMAC | 不进入 ACK worker，不写账 |
| 正确 HMAC + 正确 Peer ID + 错误 endpoint | Fragment bitmap 保持 00；Final ACK 不落账 |
| 正确 HMAC + 正确 endpoint + 错误 Peer ID，固定收件人消息的 discovery window 已关闭 | 不创建错误收件人 ACK，不改变固定目标位图/Final ACK |

该测试同时检查同 Path Generation replacement 保持一个 Unicast Listener。旧 Listener 的 Receipt 只用于消息级 durable ACK；未发现通过该 Receipt 借用 replacement Socket 的发送路径。

##### 提交与 CI

- 最终隔离测试 SHA：1e49bf0f3420abee468d1f7aa3e40f8d6dfd2c40。
- 最终 CI Run：[47612142323](https://github.com/shua00/rebackmyphone3test/actions/runs/47612142323)，精确对应上述 SHA，completed/success，8/8 Jobs 成功。
- Python：619 tests，1 skipped；Linux/Windows 三节点模拟器、Rescue2 参考模型、Windows Socket Binding 均通过。
- Android：testDebugUnitTest、Debug APK、Slim Release APK 均成功。
- Artifact app-diagnostic-and-slim-apks：820,964 bytes；SHA256 826f5e963f34c49d751350d9217a26b4d8ebe528d76c0752a104401db3c41653。

##### 未验证边界 / 后续要求

- 尚未量化 ACK 丢失前后真实 Outbox 重传次数、重传流量和用户可见延迟。
- 尚未做真实双机 LAN Listener revoke/rebind + ACK 闭环；Robolectric 证明的是生产 Handler/SQLite/Registry/Path Gate 控制流，不等同真实设备网络验收。
- 尚未覆盖 Path Generation 变化而非同 Path Generation Socket replacement 时 Receipt 的持久化行为；设计上 Receipt 仅绑定旧 PathVersion，且不授权发送。
- 需进一步增加明确断言，证明 Fragment ACK Receipt 在 stale Context 下不会触发任何 UDP send；现有代码路径仍受原 Context/Path Gate 限制，但本轮未用独立 Datagram send counter 对该零发送边界作端到端量化。
- 修复仅存在于隔离测试分支。生产 TrackingService.java、LanChatStore.java、协议、生产测试和依赖均未改动。生产移植前仍需独立审议、差异核对和授权。
- 阶段 0其余工作包（Python 停服、systemd、真实多接口、Android OEM/API、资源预算等）仍未完成；本问题关闭不代表 TS-NET-01 阶段 0退出。


#### 0.38.1 Receipt 覆盖范围的明确限制

本轮 Receipt 只在 ingress 时存在精确 current RouteBinding 的情况下生成。若 ACK 只能依赖以下现有 worker 侧 fallback，而 ingress 时没有 RouteBinding，则不会生成 Receipt：

- 单 Listener 模式下的 SQLite expected/attempted endpoint fallback；
- 首次发现消息的 discovery window grace；
- Fragment ACK 的 broadcast target admission grace。

这些 fallback 仍要求 ACK worker 执行时原 ingress Context current。因此，**fallback-only ACK 若在 worker 执行前 Listener revoke，仍可能被丢弃**。本轮没有证明、也没有声称修复这一子场景。

这是有意保持的最小边界：不在 receive thread / Path Gate 内做 SQLite 读取，也不把裸 endpoint 或开放发现窗口转换成跨 Listener 世代的通用授权。后续若要扩展，需设计可验证的 message-scoped discovery receipt（固定 message ID、绝对窗口截止时间、Peer ID、endpoint、ACK 类型及入站认证证据），并用独立 Barrier 测试证明窗口关闭前后边界。当前状态应表述为：

- 已修复候选：ingress 时已匹配精确 current RouteBinding 的 Fragment ACK / Final Chat ACK。
- 未修复/未验证：仅由 legacy endpoint / attempted endpoint / discovery grace 接纳的 ACK 跨 Listener revoke。
- 发送授权：所有 Receipt 类型均不得继承旧 Socket 发送权；任何后续发送仍需当前 Lease。


#### 0.39 阶段 0完成后的集中修复策略（2026-12-06）

用户确认：先做好记录，继续阶段 0审计。阶段 0完成后，不按发现问题的时间顺序逐个零散修生产，而是基于统一生命周期/投递授权契约组织集中修复批次；但不能把一次总 CI 当作所有修复的充分验证。

**建议的集中修复批次与依赖：**

| 批次 | 范围 | 主要工作 |
|---|---|---|
| A 生命周期与资源所有权 | Service Epoch、Listener Generation、Path Generation、Resource Owner、Socket Lease、Dispatcher | 统一资源发布、撤销、重建、任务准入和 drain |
| B Ingress 与身份可信度 | ACK Receipt、Peer Challenge、endpoint revision、证据等级 | 防止旧任务跨世代污染路由与认证状态 |
| C 消息持久化与投递状态 | Outbox、Fragment、Inbox、ACK bitmap、重试预算、恢复 | 区分 durable evidence、attempt reservation 与最终 ACK |
| D 网络监听与 Readiness | UDP Listener、退避、Socket 发送资格、Health、接口切换 | 健康状态真实反映接收能力，失效 Socket 不再发送 |
| E 跨端集成与资源治理 | Android/chat.py/rescue2.py/server2.py、CPU/线程/唤醒/扫描/流量 | 契约一致并保持简单 LAN 快路径低资源 |

批次 A 是基础；B/C/D 应在 A 的契约明确后协调实施；E 做跨端和资源收敛。允许同一修复批次覆盖多个已审计问题，但每个问题必须保留独立证据和回归断言。

**执行规则：**
1. 阶段 0完成前继续只读审计和隔离验证，不把隔离分支代码自动视为生产修复。
2. 完整审计建档只做一次。修复阶段复用原 SHA、Blob、调用链、时序和测试证据，只做差异核对、针对性验证与必要集成回归。
3. 每项修复记录：审计证据、生产基线 SHA/Blob、涉及模块、依赖、隔离修复 SHA、定点测试、完整 CI、未验证边界、生产移植授权状态。
4. 每批先做针对性测试，再做相关跨模块回归；批次集成后做全量 CI 和资源/设备验证。全量 CI 不能替代真实网络和 OEM 设备验收。
5. 只有新证据推翻旧结论、代码调用链实质变化、测试发现新跨模块行为或生产基线变化，才重新打开已关闭审计项。
6. 不为追求“统一”制造万能 Context、全局锁或无边界状态机；资源所有权、消息证据、Peer 可信度和发送授权保持职责分离。

**当前准备度判断：** 已有 Outbox 状态门禁和精确 RouteBinding ACK Receipt 两项隔离修复通过 CI；Peer Challenge TOCTOU、Python Peer endpoint 回退、Listener/Dispatcher 跨世代、Server2 Health 假就绪、退避期间旧 Socket 发送等已有动态证据。它们构成集中修复输入，但阶段 0尚未完成，且部分 ACK fallback Receipt、真实双机网络、停服/systemd、多接口、OEM/API 与资源预算仍有缺口。故当前是“具备集中修复基础”，不是“已具备生产集中修改条件”。

**阶段 0下一工作包：** Python 三服务停服与资源收敛，优先审计 SIGTERM/SIGINT 生命周期、Listener stop/restart、Dispatcher close-vs-submit、排队任务 drain/拒绝、线程/Socket/DB 收敛；随后核对 systemd 实际 unit 与部署行为。保持生产运行时代码只读。


#### 0.40 Python 三服务停服与资源收敛：第一轮静态审计 + Dispatcher 动态验证（2026-12-06）

**生产只读基线：** chat.py Blob a52f3fec6ee8e3d13955513bd99b5cc168c4c87c；rescue2.py Blob 80817b4dfb5b5e39d197c0d627440f62950abaab；server2.py Blob 72b4709d5a78583af022e0e034a161dc44978d91；lan_p2p_core.py Blob 4a88d97316b09e64662001592de1b902d457549c。当前生产分支只更新文档，运行时代码未改。

##### 静态证据

1. 三服务 UDP Listener 均为无限重试循环，无统一 stop event、stop API 或受控 join：
   - chat.py udp_listener()：while True，异常后 sleep 5/10 秒再重建 Socket；模块启动时 daemon=True。
   - rescue2.py udp_listener()：while True，异常后 sleep 10 秒再重建 Socket；模块启动时 daemon=True。
   - server2.py udp_listener()：while True，异常后 sleep 5/10 秒再重建 Socket；start_server() 中 daemon=True。
2. 三服务都有 BoundedPacketDispatcher 模块级单例，但生产代码没有调用 _V2_PACKET_DISPATCHER.close()。三服务的 recovery retry worker 均为 daemon=True，并由 while True supervisor + while True worker loop 持续运行；没有 stop event 或受控 join。
3. chat.py 主 HTTPServer 使用 serve_forever()；KeyboardInterrupt 分支只打印退出，没有显式 shutdown/server_close、Listener stop 或 Dispatcher close。
4. rescue2.py 的 start_log_receiver() 创建 ThreadingHTTPServer 并 serve_forever()，没有暴露 server handle 或 stop API；main 的 KeyboardInterrupt 直接 sys.exit(0)。日志接收线程、UDP Listener、Recovery worker 均 daemon。
5. server2.py 启动 health_server、udp_listener、offline_detector、cmd_cleaner 四个 daemon threads；health_server 的 accept loop、offline_detector 的 300 秒 sleep loop、cmd_cleaner 的 3600 秒 sleep loop均无退出条件。主 TCP accept loop 捕获 KeyboardInterrupt 后 break，但未显式 server.close()、executor.shutdown()、worker stop/join 或 UDP/health Socket close。ThreadPoolExecutor(max_workers=15) 也没有显式 shutdown。
6. server2.py import signal，但源码中没有 signal.signal()；SIGUSR1 只注册 faulthandler 线程栈转储，不是 SIGTERM/SIGINT 有序停服处理。chat.py/rescue2.py 同样没有 signal handler 或 atexit cleanup。
7. 仓库递归树未发现 systemd .service unit 或 systemd 配置文件；因此当前只审计了 Python 进程代码，尚未审计 Armbian 主机实际 devicefinder unit、KillSignal、TimeoutStopSec、Restart、ExecStart/WorkingDirectory/EnvironmentFile 等部署语义。

##### BoundedPacketDispatcher 动态证据

隔离测试分支新增测试文件 tests/test_ts_net_01_python_shutdown_audit.py，仅测试、不改生产代码：

- test_close_can_finish_workers_before_an_inflight_submit_enqueues：在 submit 已通过 closed 检查和 worker 启动后、put_nowait 前注入 Barrier；close 设置 closed 并等待 worker 退出；随后释放 submit。实际 submit 返回 True，但队列残留 1 项、handler 未执行且所有 worker 已退出。证明 close-vs-submit 存在“成功接纳但无人消费”竞态。
- test_close_timeout_can_return_while_handler_and_queued_work_remain：阻塞一个真实 dispatcher handler，再排入第二项；close(timeout_seconds=0.05)返回时 worker 仍存活、队列仍有 1 项。释放 handler 后 worker 才完成 drain。证明 close 的 timeout 是 join 等待上限，不是 drain 完成保证。

测试提交 SHA：9df42d0f88a67466da8cca49ca50d15e173af91d。CI Run [47615839201](https://github.com/shua00/rebackmyphone3test/actions/runs/47615839201)，精确 SHA 匹配，completed/success；validate-python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型和 detect-android-changes 均成功；Android build 按 Python-only paths 规则 skipped。Python 621 tests，1 skipped，两个新增动态探针均执行通过。测试 ok 表示成功复现竞态/超时行为，不表示关闭语义正确。

##### 风险定性与未验证边界

- **DYNAMICALLY_CONFIRMED：** BoundedPacketDispatcher close-vs-submit 可出现 submit=True 但无人消费；close 可在 worker/queued work 尚未完成时返回。
- **STATICALLY_CONFIRMED：** 三服务没有完整有序停服协议；生产没有调用 Dispatcher.close；多个 daemon worker/listener/maintenance loops 无退出条件；server2 主 TCP accept loop 没有显式资源收敛。
- **NOT_YET_DYNAMICALLY_VERIFIED：** 真实 chat.py/rescue2.py/server2.py 子进程接收 SIGTERM/SIGINT 时各 Socket、线程、HTTP server、ThreadPoolExecutor 的实际退出时序；进程被 systemd kill 前队列任务是否 drain；SQLite WAL/checkpoint/close 行为；重启后未ACK消息恢复是否完整。
- Dispatcher 当前 close 实现的队列语义：closed 后 worker 会继续处理已入队项目直至队列空，但 submit/close 并发缺少 admission serialization；join timeout 逐 worker等待，可能返回时仍有执行中/排队任务。模块级 dispatcher close 后不可重新 start，需在架构设计中考虑服务生命周期实例化。
- 不能把“线程 daemon=True”当作可靠清理；它只允许解释器退出时不等待这些线程，不保证任务完成或资源有序回收。进程退出时 OS 会回收 Socket fd，但不等于应用层 ACK/持久化/HTTP graceful shutdown 已完成。

##### 下一步

1. 在隔离分支为三个服务构造可控 subprocess harness，分别验证 SIGTERM 与 KeyboardInterrupt/SIGINT 下 Listener、Recovery worker、health/log HTTP、主 HTTP/TCP、ThreadPoolExecutor 的退出和任务 drain。
2. 核对 server2 主 TCP handler 中所有 socket/connection finally、executor 生命周期和启动部分失败路径。
3. 取得并审计实际 Armbian devicefinder.service；仓库没有该 unit 文件，不能用推测替代。
4. 形成跨服务停服契约：停止新 ingress → 关闭 Listener admission → 对已接纳任务作 drain/持久化边界判定 → 禁止旧 Socket 发送 → 关闭 dispatcher/workers/HTTP servers/executors → 关闭资源。具体顺序需结合消息级 durable ACK 证据，不机械取消所有任务。


##### 已知 Armbian 部署信息补充（历史观测，不替代 unit 文件）

- 2026-11-21 历史记录显示 Armbian 上的 systemd unit 路径为 /etc/systemd/system/devicefinder.service，服务 enabled/active；当时 Main PID 2063708，以 root 运行 /usr/bin/python3 -u /root/server2.py。
- 当时服务运行端口记录：主 HTTP 192.168.1.3:8080、health 0.0.0.0:8081、UDP 0.0.0.0:8888。
- 历史 journal 记录过 systemd “Stopping / Deactivated successfully / Stopped / Started” 的重启序列，启动日志恢复了 2 条待执行 HTTP commands，并重新启动 health 与 UDP Listener。
- 这只能证明 systemd 曾完成一次表面正常的 stop/start 序列；没有 unit 文件内容和进程退出码/信号/耗时/强制杀进程信息，不能据此证明 Python 应用执行了有序 drain 或 dispatcher/线程/Socket 清理。
- 尚缺 /etc/systemd/system/devicefinder.service 实际内容，尤其 ExecStart、WorkingDirectory、User、EnvironmentFile、Restart、KillSignal、TimeoutStopSec、SendSIGKILL、ExecStop/ExecStopPost。需要从部署主机读取后核对。


##### server2 主 TCP / health 资源补充审计

- start_server() 在创建 15-worker ThreadPoolExecutor 前先启动 health、UDP、offline detector、cmd cleaner 四个 daemon threads。若主 TCP bind 失败，start_server() 直接 return，没有显式停止已启动的四个后台线程；进程退出时它们作为 daemon 线程终止。
- 主 TCP accept loop 捕获 KeyboardInterrupt 后 break，但没有显式关闭 listening socket，也没有调用 executor.shutdown(wait=...)。
- TCP admission 使用 BoundedSemaphore(50) 限制 active + queued accepted connections，ThreadPoolExecutor(max_workers=15)；超出 50 直接 503 并关闭连接。这个上限避免无界提交，但不等同于 shutdown drain。
- handle_client() 对初始 recv 设置 3 秒超时，后续 header/body recv 设置 10 秒超时；finally 会关闭 client_conn。该约束降低单连接永久阻塞概率，但不能证明 handler 中所有业务操作都有总时限。
- health_server() 使用独立原生 TCP Socket，accept loop 无退出条件，连接处理完会关闭单个 client conn，但没有关闭监听 hs 的停服路径。
- 当前结论：TCP 单连接有超时和 finally close 的局部保护；主服务 Socket、health Socket、ThreadPoolExecutor 和后台 worker 的整体关闭顺序未建立。尚未动态验证 executor 在有排队/执行请求时的退出时长。


#### 0.40.1 三服务入口与停服路径逐点核对（2026-12-06）

本节补充可定位的入口/退出路径；不修改运行时代码。

**chat.py**
- __main__ 约 893 行先执行 is_server2_running()；独立模式启动 daemon UDP Listener（约 908 行），随后创建 HTTPServer 并 serve_forever（约 912–914 行）。
- KeyboardInterrupt（约 915–916 行）仅打印退出；未调用 shutdown/server_close，未显式停止 UDP Listener 或模块级 Dispatcher。代理模式虽不启动 UDP Listener，HTTPServer 同样没有显式关闭路径。

**rescue2.py**
- __main__（约 2373 行）执行诊断初始化和历史恢复，先启动 daemon LogReceiver（约 2408 行），再启动 daemon UDP Listener（约 2410 行），随后进入阻塞菜单 main()。
- KeyboardInterrupt（约 2414–2416 行）调用 sys.exit(0)；没有显式停止 LogReceiver、UDP Listener 或 Dispatcher。LogReceiver 在 start_log_receiver() 内持有局部 server 变量（约 581–596 行），没有向 main 暴露关闭句柄。

**server2.py**
- start_server()（约 5578 行）先启动 health、UDP、offline detector、cmd cleaner 四个 daemon 线程（约 5579–5582 行），之后才创建并 bind 主 TCP Socket（约 5584–5589 行）。
- 主 TCP bind 失败时直接 return；此前启动的四个后台线程没有 stop/join 回收路径。
- 主 accept loop（约 5634 行）在 KeyboardInterrupt 时仅 break（约 5654–5655 行）；没有显式 server.close()、executor.shutdown()、Dispatcher close 或 worker join。
- KeyboardInterrupt 只结束主函数控制流；后台线程是 daemon，进程最终退出时由解释器/OS 终止和回收资源，不代表应用层 drain 或持久化完成。

**信号语义**
- server2.py 注册的 SIGUSR1 用于 faulthandler 线程栈转储，不是 SIGTERM/SIGINT graceful shutdown handler。
- 三服务当前均无统一 stop event、服务级 stop API 或统一 cleanup coordinator。
- 以上为源码路径审计；真实 SIGTERM/SIGINT 子进程退出时序、已接纳请求是否完成、数据库关闭/恢复和端口释放仍须 subprocess 动态验证。

**下一轮 subprocess harness 约束**
1. 运行隔离测试仓库中的实际服务源码副本；监听端口、数据库、日志目录和上传目录必须位于测试专用临时环境。
2. 对 chat/rescue2/server2 分别覆盖 SIGINT 与 SIGTERM；记录进程退出码、退出耗时、线程/Socket/HTTP server/Executor 可观测状态及日志。
3. 对 server2 覆盖主 TCP bind 失败、有活动 TCP handler 和排队请求时停止、UDP listener 活动时停止。
4. 对 rescue2 覆盖菜单输入中断与 LogReceiver/UDP Listener 同时运行时停止；对 chat 覆盖独立模式和代理模式。
5. 将 OS 进程退出后端口可重新绑定，与应用执行 graceful cleanup 分开断言；前者不能作为后者证据。
6. 固定端口/硬编码目录若阻碍安全隔离，先构造临时副本的受控配置注入层并记录差异；不得连接真实 LAN 设备、触发真实命令或触碰生产数据库。
7. 通过代表成功复现/确认现状，不代表产品行为合格；不得为让测试通过而先改生产代码。


#### 0.40.2 Python Outbox / HTTP fallback feedback reconciliation 与进程重启恢复（2026-12-06）

本节为当前生产基线的增量审计记录。生产运行时代码保持只读；隔离测试仓库的修复不自动进入生产。

**生产基线与静态发现**
- 生产分支：`feature/lan-p2p-v2-only`；审计时 HEAD `571822ce0fe89fa82f0fb1e793e4838c89815db6`。
- 生产 `server2.py` Blob：`72b4709d5a78583af022e0e034a161dc44978d91`；与隔离测试分支修复前 Blob 一致。
- `process_command_feedback()` 先 upsert 持久化 `command_feedback`，再读取最终保存状态；仅保存状态为 `accepted/succeeded` 时才把 chat fallback 纳入可确认候选。
- 原实现虽计算 `persisted_chat_acks`，但实际 ACK 循环却遍历未经状态回读筛选的 `chat_fallback_candidates`。当既有 chat feedback 为 `failed`，迟到的 `succeeded` 被终态保护逻辑拒绝覆盖时，仍可能继续确认对应 Outbox 并移除 HTTP fallback，造成 feedback 记录与 Outbox/队列状态不一致。
- 此项是源码控制流确认的风险；本节不把隔离回归测试冒充生产运行时动态复现。

**隔离修复与验证**
- 隔离分支：`test/ts-net-01-p0-ingress-lease-20261205`。
- 修复提交：`e60e6029ea66f2da6e82e1537298224984eb7763`；只允许从 SQLite 回读为 `accepted/succeeded` 的反馈执行 Outbox ACK，并保留对应 command_id。
- 回归测试提交：`ecd777e68361cce47ffb102cf2298bc2c599c830`。
- CI Run [47668543276](https://github.com/shua00/rebackmyphone3test/actions/runs/47668543276)：Python 637 passed / 1 skipped；三节点模拟器 Linux/Windows、Rescue2 参考模型 Linux/Windows、Windows Socket Binding 均通过；Android Build 按变更检测跳过。
- 测试覆盖：旧 failed 终态不被迟到 succeeded 覆盖时，不确认 Outbox、不删除 HTTP fallback；accepted feedback 已落库但 Outbox 暂不可确认时，fallback 保留，后续重复反馈可完成 ACK 协调并回收队列。

**跨进程持久化覆盖**
- 隔离测试使用真实生产存储函数/模块副本、独立解释器、临时目录和 SQLite；发送 Outbox、Android/Python接收历史 claim、server2 HTTP command queue 均验证了 abrupt process exit 后的恢复。
- 三服务接收端 chat claim 均验证相同 message_id + body 重复时不重复插入，message_id + 不同 body 冲突时拒绝 claim。
- 发送端验证了固定收件人快照、attempt/backoff 状态、ACK 幂等及最终 delivered 状态。
- 这些测试没有覆盖真实 Android↔Python 网络 E2E、手机端真实副作用、Exactly-once 或业务动作补偿。

**当前裁定**
- 生产代码仍未修改；隔离修复不得直接合并或回灌。
- Python 三服务存储/队列的基础重启恢复证据已明显补齐；第1批仍需把 Android 命令消费的进程中断窗口与资源治理边界收口后，才能关闭。


#### 0.40.3 Android HTTP command interruption / restart recovery（2026-12-06）

**隔离动态验证**
- 测试文件：`app/src/test/java/com/example/devicefinder/TrackingServiceCommandRecoveryTest.java`。
- 隔离提交：`0657eef0a98c512dc7288d6d612bcb1b984f0ea0`；第二轮重启持久性增强提交：`8a6c65218612aa59fbe8f523969bac183e36f13d`。
- CI Run [47669833785](https://github.com/shua00/rebackmyphone3test/actions/runs/47669833785) success：Python 637 passed / 1 skipped；Linux/Windows 三节点模拟器、Rescue2 参考模型、Windows Socket Binding 通过；Android `testDebugUnitTest` + `assembleDebug` 成功。
- Robolectric 使用两个以上 TrackingService 实例共享 SharedPreferences，模拟服务进程重建后的状态恢复。

**已验证行为**
- 非 chat 命令：持久化状态为 `executing` 时重建服务，`parseResponse()` 将其转为 `uncertain`，不再次执行 `set_cloud_log` 副作用，并持久化 executed command ID；再重建一次仍不重放。
- chat_msg：持久化状态为 `executing` 时重建服务，稳定 message ID 的 HTTP fallback 会重新进入 Inbox dispatch seam；处理入口返回接受后写入 `accepted`。再次重建服务后，已持久化的 accepted 状态阻止再次进入 Inbox dispatch seam。
- chat_msg 测试通过 package-private Inbox override seam 计数 dispatch 次数；本测试本身不把 seam 计数当作真实 SQLite Inbox 插入证据。真实 Inbox 存储/去重由独立 LanChatStore 测试覆盖。

**仍未验证 / 风险**
- `recordCommandFeedback()` 使用 SharedPreferences `commit()`，当返回 false 时仅记录日志，没有阻止后续命令 dispatch。若 `executing` 状态写入失败，随后设备在副作用执行期间崩溃，而 `accepted` 状态和末尾 executedIds 尚未持久化，重启后可能无法识别该命令已进入执行阶段。当前是源码可证的故障窗口，尚未通过故障注入动态确认。
- 未动态杀进程于每一个指令副作用内部位置；未证明任意非 chat 副作用 exactly-once。非 chat 的 `uncertain` 是避免重复执行的安全选择，但意味着最终业务结果可能无法自动判定/补偿。
- 真实 Android↔Python HTTP/UDP 端到端交互、OEM 杀进程行为、设备存储故障和断电恢复仍未覆盖。

**阶段裁定**
- Python 三服务持久化恢复与 Android 命令状态重建已有隔离动态证据，但执行中反馈写入失败窗口仍开放；第1批暂不关闭。
- 生产运行时代码未修改；隔离测试/修复不自动回灌生产。


#### 0.40.4 Android executing-feedback commit failure 故障注入与隔离 fail-closed 修复（2026-12-06）

**动态复现**
- 隔离测试提交 `afa16228b452404817a51eb7de1e4fa81bfd3888`；Run [47670663032](https://github.com/shua00/rebackmyphone3test/actions/runs/47670663032) 第2次运行成功。
- Robolectric 故障注入让 `command_feedback_v1` 的 SharedPreferences `commit()` 返回 false，并在命令副作用已发生、`executed_cmd_ids` 持久化前抛出模拟进程中断。
- 新 Service 实例收到同一非 chat 命令后，副作用计数由 1 增至 2；动态确认旧逻辑在 executing marker 未落盘时可能重复执行非 chat side effect。
- 该测试不是自然设备断电实验；它是受控故障注入，证明控制流窗口。

**隔离修复**
- 隔离提交 `0c57bf5a79e4e5f498718f559b763dfb3093fb3f`：`recordCommandFeedback()` 返回持久化成功状态；非 chat 命令只有在 `executing` marker commit 成功后才允许 dispatch。失败时撤销本地 in-flight admission、记录日志并保留服务端队列等待后续重试。
- 稳定 message_id 的 `chat_msg` 是唯一允许在 executing feedback commit 失败时继续 dispatch 的例外，因为其 Inbox claim 具备稳定身份与幂等存储语义。
- 回归测试提交 `776451d842ed13c1f4b1181ed31e3e314a1a70d4`：断言 executing marker commit 失败时非 chat side effect 不启动；存储恢复后重试只执行一次。
- CI Run [47671484636](https://github.com/shua00/rebackmyphone3test/actions/runs/47671484636) 对应精确 SHA `776451d842ed13c1f4b1181ed31e3e314a1a70d4`：首次尝试的 Windows Rescue2 Job 状态异常（步骤仍显示 in_progress、日志下载返回 BlobNotFound，Run 最终 failure）；对该失败 Job 定向重跑后，第2次尝试 Run 以 `success` 结束，全部 8 个 Job 成功。Python 637 passed / 1 skipped；Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型、Windows Socket Binding 均通过；Android `testDebugUnitTest`、`assembleDebug`、Slim Release 构建、APK 标记及上传全部成功。
- 前一提交 `0c57bf5...` 的 Android 测试失败是回归测试仍断言旧的重复副作用行为，与 fail-closed 修复相反；已在后续提交 `776451d...` 更新测试预期。不得把该失败描述成新修复本身失败。

**边界与裁定**
- 该 fail-closed 修复仅在隔离测试仓库；生产 `TrackingService.java` 未修改。
- 若 SharedPreferences 无法提交 executing marker，非 chat 命令现在应拒绝开始并等待重试；这牺牲即时执行，换取不在无持久化恢复标记时启动不可安全重放的副作用。
- Chat 例外仍需真实 Inbox durability、双通道到达和 Android↔Python 网络 E2E 证明；本次命令恢复测试中的 Inbox override seam 仅计数 dispatch。
- 第1批仍开放，待当前精确 SHA CI 完整通过，并继续完成 Android API/OEM 与资源预算验证。


**CI 收口补记（2026-12-07）**
- Run [47671484636](https://github.com/shua00/rebackmyphone3test/actions/runs/47671484636) 第2次尝试成功，精确 SHA `776451d842ed13c1f4b1181ed31e3e314a1a70d4`，8/8 Jobs success；Android unit tests、Debug APK、Slim Release APK 构建与上传均成功。
- Artifact `app-diagnostic-and-slim-apks`，821,238 bytes（ZIP），GitHub artifact SHA-256 `d6678291295185d9d7ca5dffb4ac49c1c599ba7f21c7cbcdcd3036d3860dea83`；该摘要对应上传的 artifact ZIP，不是单个 APK 文件的 SHA-256。
- Windows Rescue2 首次尝试失败后仅重跑该 Job；重跑成功。首次任务日志无法从 GitHub 下载（BlobNotFound），因此将其记为未能判明原因的 CI 执行异常，不推断为代码缺陷或确定的 runner 故障。
- 本次为隔离分支代码/测试验证，不代表生产构建或设备现场验收；生产 `TrackingService.java` 未修改，隔离修复未回灌。第1批其余 Python 跨进程持久化恢复缺口、API/OEM 矩阵和资源预算仍未完成，阶段0不关闭。


## 0.40 历史验证记录的时间与“下一步”解释

> 本节以下各个 0.40.x 子节均为带日期的阶段证据快照。子节内部出现的“当前状态”“下一步”“下一批”等文字，仅表示该子节记录日期时的局部工作顺序，不代表当前全局任务或当前授权。当前任务、阶段门槛和授权以生产 `GOVERNANCE_MASTER.md` 为准；本专项最新证据与后续事项以本节最后一个编号子节为准。恢复时必须重新读取实时分支 HEAD、候选 SHA 和 CI Run。

## 0.40.5 Python HTTP command feedback / Outbox 跨进程恢复补充（2026-12-07）

**测试范围与动态证据**
- 隔离测试文件 `tests/test_ts_net_01_outbox_process_restart_recovery.py` 增加两个真实子进程测试：`test_server2_chat_feedback_reconciliation_survives_process_restart` 与 `test_server2_terminal_failed_feedback_cannot_ack_outbox_after_restart`。
- 第一项：进程 A 将 chat_msg `accepted` feedback 持久化后，在匹配 Outbox row 创建前以 `os._exit()` 突然退出；进程 B 重新导入隔离 `server2.py`、恢复 SQLite HTTP command queue，创建对应 Outbox row，再处理相同 feedback；验证 target 变为 `acked`、aggregate 变为 `delivered`、HTTP fallback command 从队列移除。
- 第二项：进程 A 持久化 terminal `failed` feedback 并收到迟到 `succeeded`，随后突然退出；进程 B 重启后再次收到同一迟到成功反馈，验证 feedback 仍为 `failed`、Outbox target/aggregate 仍为 `pending`、HTTP command 仍保留。
- 最终测试提交 `553d244bbd5c6577ae4e0f3e2bad5e39d9ee5c54`；Run [47710217105](https://github.com/shua00/rebackmyphone3test/actions/runs/47710217105) 精确 SHA 匹配，整体 `success`，Python 639 tests / 1 skipped；两项新增测试均在日志中明确显示 `... ok`。Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型、Windows Socket Binding 均通过；Android Build 因本次仅 Python 测试变更而按路径规则跳过，不能称为 Android Build 通过或失败。
- 测试修正记录：初次提交的新增方法曾放在 `unittest.main()` 之后，未被测试发现；修正注册位置后，首次有效运行暴露测试对队列 payload 类型的错误假设（生产队列存储编码字符串），随后改为调用生产 `decode_chat_http_fallback_payload()`，最终 Run 47710217105 通过。中间 Run [47710130785](https://github.com/shua00/rebackmyphone3test/actions/runs/47710130785) 的失败是测试夹具断言错误，不是生产代码失败。

**结论与边界**
- 已验证 SQLite 已提交的 Outbox/target attempt/ACK ledger、chat.py/server2.py/rescue2.py Inbox claim/history、server2 HTTP command queue，以及 server2 chat feedback 与 Outbox ACK 的跨进程恢复/重对账路径。
- 该测试证明受控本机临时 SQLite 文件上的进程退出/重启恢复，不证明真实设备断电、文件系统/磁盘故障、网络端到端送达或 exactly-once 副作用。
- 本轮仅修改隔离测试；生产 `server2.py`、`chat.py`、`rescue2.py` 与 Android 运行时代码未修改。阶段0第1批仍开放，继续进行 Android API/OEM 矩阵与资源预算；尚未达到阶段0退出门槛。


## 0.40.6 Android API 21/22 LAN 网络路径兼容门禁（2026-12-07）

**隔离测试与 CI 证据**
- 隔离分支提交 `f3e5d5e8ac08563203ad056e22332253db52b9c5` 新增 `TrackingServicePreMNetworkCompatibilityTest.java`，分别在 Robolectric API 21、API 22 执行旧 API 兼容门禁。
- 测试覆盖：`bindSocketToWifi(DatagramSocket,int)` 在 API 21/22 返回 null、不调用 Network-bound DatagramSocket 绑定；`currentLanNetworkPath()` 与 `currentLanTransferPathSet(ConnectivityManager)` 在 API 21/22 明确拒绝 API 23+ 网络路径枚举。
- CI Run [47710592177](https://github.com/shua00/rebackmyphone3test/actions/runs/47710592177) 精确 SHA 匹配，Run success；Android `testDebugUnitTest` 日志明确出现 `api21UsesDefaultRouteFallbackAndRejectsNetworkBoundPaths` 与 `api22UsesDefaultRouteFallbackAndRejectsNetworkBoundPaths` 两条用例，随后 `assembleDebug` 成功，APK 变体标记及上传成功。Python 639 tests / 1 skipped；Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型、Windows Socket Binding 均成功。
- Artifact `app-diagnostic-and-slim-apks`，820,875 bytes（ZIP），GitHub digest `sha256:b9464376e19b76d6c0ed785150b5c5044c1e28adf00444c8195e7c101fe08c6e`；这是 artifact ZIP 摘要，不是单个 APK 摘要。

**结论与边界**
- API 21/22 的 Robolectric 分支门禁测试通过：旧 API 不尝试 Network-bound Socket/多路径枚举，按默认路由兼容路径降级。
- 该测试不等于 API 21/22 真机网络栈验证；不证明 OEM Wi-Fi/VPN/蜂窝/AP 广播行为、无互联网 Wi-Fi 实际可达性或真实网络切换回调正确。
- 生产运行时代码未修改；本次测试只在隔离仓库。生产权威文档记录此验证证据，不将隔离测试代码或 APK 回灌生产。
- 阶段0第2批仍开放：继续核验 API 23+、无互联网 Wi-Fi、VPN/蜂窝并存、NetworkCallback、STA/AP/热点切换与 OEM 事件投递；第1批未关闭，资源预算批次及最终回归未完成，阶段0不关闭。
 

## 0.40.7 API 23+ 与 NetworkCallback 覆盖差距（2026-12-07，静态审计）

**当前实现结构**
- `TrackingService.registerNetworkCallback()` 成对注册两类观察器：默认网络观察器；以及不附加 `NET_CAPABILITY_INTERNET` 条件的 `TRANSPORT_WIFI` 观察器。后者设计上允许观察无互联网 Wi-Fi，即使默认网络仍为蜂窝。
- API 24+ 使用 `registerDefaultNetworkCallback`；API 21–23 使用带 `NET_CAPABILITY_INTERNET` 的 NetworkRequest 作为默认网络候选观察器。Wi-Fi 观察器单独请求 `TRANSPORT_WIFI`。
- 两类观察器均处理 `onAvailable/onLost/onCapabilitiesChanged/onLinkPropertiesChanged`，将刷新任务交给 maintenance executor，并通过 Handler debounce 延迟刷新。注册任一观察器失败时尝试注销另一观察器并将两个字段置空。
- `LanNetworkPath.isWifiLanNetwork()` 通过 transport 判断 Wi-Fi 且排除 VPN transport；不能仅因 VPN 底层网络为 Wi-Fi 就把 VPN 本身选作 LAN Network。

**测试覆盖现状**
- 生产现有 `LanNetworkPathTest`、`LanTransferPathSelectorTest` 固定 Robolectric SDK 34；覆盖 VPN transport 排除、地址筛选、热点本地接口候选和路径选择逻辑，但不覆盖 API 23 边界。
- `TrackingServiceLifecycleTest` 也固定 SDK 34；当前检索到的测试目录没有独立的 TrackingService NetworkCallback 注册/事件序列测试类。
- 新增隔离 `TrackingServicePreMNetworkCompatibilityTest` 覆盖 API 21/22 门禁；尚无 API 23/24/25 逐版本执行证据，也无 API 23+ 的回调顺序、并发事件、注册部分失败回滚、蜂窝默认路由与无互联网 Wi-Fi 并存事件测试。

**风险/下一步**
- “Wi-Fi request 不要求 INTERNET”是源码配置事实，不是设备已连接无互联网 AP 时回调必达或数据路径可用的动态证明。
- API 23+ 的多路径枚举、VPN/蜂窝并存、Wi-Fi 切换与热点 STA/AP 并行仍需 Robolectric/可控 ConnectivityManager 测试和真实设备矩阵分层验证。
- 下一步优先补 API 23、24、25 的边界测试，以及可控 NetworkCallback 事件序列测试；之后再安排 ZTE Android 11、Note8 Android 15、Redmi 4X API25 现场验证。未获得设备测试结果前，不作 OEM 行为结论。


## 0.40.8 API 23/24/25 边界门禁测试（2026-12-07）

**隔离测试与 CI 证据**
- 隔离测试提交 `491201b8ce8d0e7365548a1a6cc99ef7bf06bb49` 新增 `TrackingServiceApi23PlusNetworkCompatibilityTest.java`，分别以 Robolectric SDK 23、24、25 执行 API 边界测试，检查 `currentLanNetworkPath()` 与 `currentLanTransferPathSet(ConnectivityManager)` 在 API 23+ 不再走 API 23 以下拒绝门禁，并在无可用网络时 fail-closed。
- 首次 Run [47714111337](https://github.com/shua00/rebackmyphone3test/actions/runs/47714111337) 失败，唯一 Gradle 测试失败是既有 `TrackingServicePeerChallengeHandlerTest.realOutboxSenderSendsAfterAttemptReservationAndRejectsNewPathGeneration`：测试在 UDP 发送后立即读取异步写入的 `last_sent_endpoint`，时序假设不成立。隔离测试修订提交 `ba2f36e99a7648d5e8a11649f4843586cd14ad80` 增加有上限轮询等待；未修改生产运行时代码。
- 修订后 Run [47715936027](https://github.com/shua00/rebackmyphone3test/actions/runs/47715936027) 精确 SHA 匹配，整体 success；Android `testDebugUnitTest`、`assembleDebug` 成功，API 23/24/25 测试类编译进入测试任务。Gradle 任务整体通过，但本次日志未逐项打印这三个无标准输出用例名称，故不记录为日志逐项点名证据。7 个前置 Python、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型及 Windows Socket Binding job 全部成功。
- Artifact `app-diagnostic-and-slim-apks`，821,291 bytes ZIP；该值为 artifact 压缩包大小，不是 APK 文件大小或摘要。

**结论与边界**
- API 23/24/25 Robolectric 测试类已纳入成功的 Android unit-test 任务；与 API 21/22 已有证据合并，API 21–25 的版本门槛分支已有自动化覆盖证据。
- 这不证明 API 23/24/25 真机系统行为、无互联网 Wi-Fi 与蜂窝并存时回调必达、VPN/蜂窝切换、热点 STA/AP 事件投递或 OEM 网络栈行为。
- CI 中另观察到 API21/22 测试启动后台线程 `NoSuchFieldError: SECURITY_PATCH` 与 DiagnosticTaskConsentStore SQLite `CloseGuard` 未关闭警告；不影响本次 Gradle 成功结论，但应在兼容性/资源预算批次单独调查。
- 生产运行时代码未修改；仅同步验证证据。下一步在隔离分支补 NetworkCallback 注册/注销与事件入口测试，之后仍需三台现有设备的分层现场矩阵。阶段0第2批、第1批、资源预算和最终收口继续开放。


## 0.40.9 NetworkCallback 注册、事件入口与销毁注销测试（2026-12-07）

**隔离测试范围**
- 隔离提交 `b73b76471ab33b001cb4e3e20805989bd21c73dc` 新增/修订 `TrackingServiceNetworkCallbackLifecycleTest.java`，分别在 Robolectric SDK 23、24、25 覆盖两个观察器的注册持有、四类应用回调入口（`onAvailable/onCapabilitiesChanged/onLinkPropertiesChanged/onLost`）直接调用，以及 Service 销毁时两个观察器从 ConnectivityManager 注册集合中注销。
- 测试直接调用私有 `registerNetworkCallback()` 注册入口，避免把启动工作线程中先执行定位初始化的调度时序混入注册测试。销毁后断言两个 callback 均已从 Shadow 注册集合移除；当前生产代码保留 callback 字段引用，测试按实际行为断言引用仍指向原对象，不要求字段清空。
- 回调入口测试传入 null Network 与非 null 的 NetworkCapabilities/LinkProperties；生产 callback 实现未解引用 Network 参数。直接调用仅验证应用回调入口，不模拟 Android framework 的 NetworkRequest 匹配或系统事件投递。

**CI 证据**
- 前三次隔离 Run [47724976328](https://github.com/shua00/rebackmyphone3test/actions/runs/47724976328)、[47725216793](https://github.com/shua00/rebackmyphone3test/actions/runs/47725216793)、[47725615517](https://github.com/shua00/rebackmyphone3test/actions/runs/47725615517) 失败均由测试夹具/断言问题导致：前两次为 Network 测试对象构造与测试启动异步时序；第三次错误要求销毁后 callback 字段置空，而生产 onDestroy 只注销、不清空字段。未据此判定生产运行时代码存在故障。
- 最终隔离提交 `b73b76471ab33b001cb4e3e20805989bd21c73dc` 的 Run [47725934192](https://github.com/shua00/rebackmyphone3test/actions/runs/47725934192) 精确 SHA 匹配，整体 success。7 个前置 job（Python、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型、Windows Socket Binding、Android 输入变更检测）全部成功；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 成功，511 tests completed 且无失败，APK artifact `app-diagnostic-and-slim-apks` 上传成功，ZIP 大小 821,360 bytes。
- 测试任务日志没有逐项打印这三个新用例名称，因此记录为测试类纳入成功的 Android unit-test 任务/任务级通过，不声称日志逐项点名确认。Artifact 大小是 ZIP 压缩包，不是 APK 单体大小或摘要。

**结论与未覆盖边界**
- API 23/24/25 Robolectric 已有默认网络与独立 Wi-Fi observer 的注册持有、应用回调入口直接调用、Service destroy 注销覆盖；结合 API 21/22 与 API 23/24/25 路径门禁证据，补齐了应用层 API 23–25 callback lifecycle 的自动化测试覆盖。
- 仍未验证真实 Android framework 的 NetworkRequest 匹配/事件投递、无互联网 Wi-Fi 与蜂窝默认网络并存时的回调行为、VPN/蜂窝切换、STA/AP 热点事件、部分注册失败回滚、回调乱序/并发，以及 OEM 真机行为。当前不把直接 callback 调用等同于系统网络事件模拟。
- 生产运行时代码未修改；本批次仅隔离测试与测试夹具。阶段0第2批继续开放，阶段0整体不关闭。



## 0.40.10 NetworkCallback 成对注册失败回滚测试（2026-12-07）

**隔离测试范围**
- 隔离测试文件 `TrackingServiceNetworkCallbackRegistrationRollbackTest.java`，使用自定义 Robolectric Shadow 在 ConnectivityManager 实际注册 API 入口注入 `SecurityException`，不修改生产代码。
- Robolectric SDK 23 覆盖旧式 INTERNET NetworkRequest 默认观察器注册失败，以及默认观察器成功后 Wi-Fi observer 注册失败；SDK 24 覆盖 `registerDefaultNetworkCallback` 默认观察器失败，以及 Wi-Fi observer 注册失败。
- 每种失败路径均断言 `networkCallback` 与 `wifiLanNetworkCallback` 字段被清空，测试 Shadow 记录的注册集合无残留；第二观察器失败场景同时验证第一观察器被回滚注销。
- 自定义 Shadow 不调用 SDK 23/24 上不可用的 NetworkRequest transport/capability 查询方法，而按 API level 与注册调用顺序确定注入点。该方式验证应用注册/回滚控制流，不模拟 Android framework 或 OEM 的真实注册失败。

**CI 证据**
- 早期隔离 Run [47730198556](https://github.com/shua00/rebackmyphone3test/actions/runs/47730198556) 在测试编译阶段失败，原因为 Robolectric 4.12.2 的 `@Implements` 注解不支持测试最初使用的 `inheritImplementationMethods` 属性。
- Run [47730547556](https://github.com/shua00/rebackmyphone3test/actions/runs/47730547556) 与 [47730955391](https://github.com/shua00/rebackmyphone3test/actions/runs/47730955391) 进入测试任务后出现 `NoSuchMethodError`，根因是测试 Shadow 调用了旧 API 环境不支持的 NetworkRequest 查询方法；属于测试夹具兼容性问题，不是生产注册/回滚缺陷。
- 最终隔离提交 `5906d6354f18f679f7c40e177c34f0ceef239789` 的 Run [47731347729](https://github.com/shua00/rebackmyphone3test/actions/runs/47731347729) 精确 SHA 匹配，整体 success。7 个前置 job 全部成功；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 成功，artifact `app-diagnostic-and-slim-apks` 上传成功，ZIP 大小 821,382 bytes。
- CI 日志确认 Android unit-test 任务与构建任务成功，但未逐项打印本测试类的四个用例名称，因此按测试类纳入成功任务/任务级通过记录，不升级为逐项日志点名证据。

**结论与未覆盖边界**
- 默认观察器先失败、Wi-Fi observer 后失败两类回滚控制流，在 API 23 与 API 24 的 Robolectric 应用层测试均通过；与 §0.40.9 的 API23/24/25 正常注册/回调入口/销毁注销测试形成互补。
- 未覆盖 API25 单独的注册失败场景、注销本身抛异常、非 SecurityException 的其他故障类型、真实 Android framework 注册失败及 OEM 行为；无互联网 Wi-Fi/蜂窝并存、VPN/热点事件与真机网络切换仍未验证。
- 生产运行时代码未修改；本批次仅隔离测试与测试夹具。阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.11 API25 注册失败补测与回滚注销失败边界（2026-12-07）

**隔离测试扩展**
- 扩展 `TrackingServiceNetworkCallbackRegistrationRollbackTest.java`，增加 Robolectric SDK 25 的默认网络 observer 注册失败、Wi-Fi observer 注册失败两条场景；与 SDK 23/24 的覆盖合并后，默认注册失败和第二 observer 注册失败均覆盖 API 23/24/25。
- 新增 SDK 25 组合故障注入：默认 observer 已注册、Wi-Fi observer 注册抛出 `SecurityException`，随后回滚调用 `unregisterNetworkCallback` 也抛出 `SecurityException`。
- 该组合场景断言：生产方法仍将 `networkCallback` 与 `wifiLanNetworkCallback` 字段置空，但 system-side Shadow callback 集合仍残留 1 个 callback。此测试是对现有行为的缺陷暴露证据，不是期望行为或验收目标。

**生产代码静态缺陷**
- `registerNetworkCallback()` 的 catch 分支对两个 `unregisterNetworkCallback()` 都采用 `catch (Exception ignored) {}`，之后无条件将两个字段置空。
- 因此若回滚注销失败，服务丢失了可再次注销的 callback 引用；后续 `onDestroy()` 只能看到空字段，无法再尝试注销这个残留观察器。当前测试模型证明的是该控制流及残留状态，不证明真实 Android framework 在何种故障下必然留下注册，也不量化其系统资源影响。
- 这是一个明确的静态风险 + Robolectric 故障注入证据；生产运行时代码尚未修复，且本阶段未授权直接修改生产运行时代码。

**CI 证据**
- 最终隔离提交 `d627b6d28d8306f91a522ea5305805112fed9f2a`；Run [47734868610](https://github.com/shua00/rebackmyphone3test/actions/runs/47734868610) 的 head SHA 精确匹配，最终 `completed / success`。
- 7 个前置 job 与 Android build 共 8 个 job 全部成功；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 成功，artifact `app-diagnostic-and-slim-apks` 上传成功，ZIP 821,310 bytes。
- CI 日志确认 unit-test 任务级通过，未逐项打印本测试类各用例名称；按任务级证据记录，不声称逐项日志点名。

**结论与后续**
- API 23/24/25 注册失败回滚的应用层控制流已覆盖；SDK 25 注销失败时的 callback 引用丢失/注册残留风险已动态暴露。
- 下一步应在隔离分支设计最小修复与反向回归：注销失败时保留待清理 callback 引用/状态，避免字段清空造成不可恢复的资源孤儿；还需定义后续重试和服务销毁时的处理。未完成修复前不把该风险标为关闭。
- 真实 Android framework/OEM 注册与注销失败行为、真机资源残留仍未验证。阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.12 NetworkCallback 注销失败句柄保留与重试修复（2026-12-07）

**隔离分支最小修复**
- 隔离运行时代码提交 `aa4f42f41a4b188db060b4a548a293acb6a75958`，仅修改隔离仓库 `TrackingService.java`，生产仓库运行时代码未修改。
- 新增 `networkCallbacksRegistered` 成对注册状态，只有默认网络 observer 与 Wi-Fi observer 均注册成功后才置为 true；不再仅凭两个字段非空就认定注册对完整。
- 新增安全注销与成对清理 helper：注销成功或框架明确返回 `IllegalArgumentException`（callback 已不在注册集合）才清空对应字段；其他异常视为注销结果不确定，保留 callback 句柄。
- 再次注册前先清理所有遗留句柄；任何一个句柄清理失败就阻止新一轮注册，避免重复 observer。注册失败回滚也复用同一 helper，不再无条件清空字段。
- `onDestroy()` 复用相同清理逻辑。若注销持续失败，会保留句柄并输出明确日志；但 Service 销毁后没有 Service-owned 的后续重试点，因此不能保证系统侧注册最终被清除。这是本批明确保留的生命周期边界，不宣称完全解决。

**反向回归与 CI**
- 扩展 `TrackingServiceNetworkCallbackRegistrationRollbackTest.java`：SDK25 覆盖注销失败时保留两个不确定句柄、清理失败阻止重复注册、首次注销失败后下一次注册前清理成功并重新建立且仅保留一对 observer，以及 Service destroy 时持续注销失败的残留边界。
- 更新 `TrackingServiceNetworkCallbackLifecycleTest.java`：API23/24/25 正常销毁且注销成功后，断言两个 callback 字段清空、成对注册状态复位。
- 更新 Python 静态源码断言，使其检查新的注册状态与安全清理 helper，而不是旧的字段非空短路语句。
- 中间 Run [47736417589](https://github.com/shua00/rebackmyphone3test/actions/runs/47736417589) 与 [47736462804](https://github.com/shua00/rebackmyphone3test/actions/runs/47736462804) 暴露旧 Python 源码断言未随实现更新；Run [47736870890](https://github.com/shua00/rebackmyphone3test/actions/runs/47736870890) 修复该断言后 Python 任务通过，但 Android build 因该次提交未包含 app 路径变更而按路径策略跳过；Run [47737273301](https://github.com/shua00/rebackmyphone3test/actions/runs/47737273301) 执行 Android unit test 后暴露 4 项测试预期不匹配，随后修正测试。
- 最终隔离提交 `e4f0328db40c53975e8f466f91f13325da18fb38` 的 Run [47737670315](https://github.com/shua00/rebackmyphone3test/actions/runs/47737670315) head SHA 精确匹配，8 个 job 全部 success；Python、Linux/Windows 模拟器、Linux/Windows Rescue2 参考模型、Windows Socket Binding、Android 变更检测及 Android build 全部成功。Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 成功，artifact `app-diagnostic-and-slim-apks` 上传成功，ZIP 821,975 bytes。
- CI 日志确认 Android unit-test 任务级通过，未逐项打印本批新增用例名称；因此只记任务级通过，不声称逐项日志点名。

**结论与未覆盖边界**
- 隔离实现已消除“注销异常后无条件丢弃 callback 句柄”的应用层控制流；下一次注册可先重试清理，清理失败时 fail-closed 阻止重复注册。
- Robolectric 故障注入证明应用层句柄保留/重试/阻止重复注册控制流，不证明真实 Android framework/OEM 的注销异常一定具有相同行为。
- 若 Service destroy 时注销持续失败，当前没有 Service 生命周期之外的重试管理器；系统侧残留是否持续及资源影响未知，仍需单独设计进程级清理 owner 或由真机证据决定是否需要更强机制。
- 生产运行时代码未修改；隔离修复不回灌生产。阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.13 Service 销毁后的进程级 NetworkCallback 接管（2026-12-07）

**架构审计结论**
- TrackingService 在 Manifest 中未声明独立 android:process，组件默认运行于应用进程；模块 minSdk=21。
- 原匿名 ConnectivityManager.NetworkCallback 是非静态内部类，会隐式强引用外层 TrackingService。若直接把它放入 static owner，会将已销毁 Service 连带保活，形成更严重的内存泄漏风险。
- 因此采用静态 callback 实现，并通过 WeakReference<TrackingService> 回调仍存活的 Service；进程 owner 只持有 ConnectivityManager 与 callback 句柄，不强持有 Service。
- 不增加线程、Executor、第三方库或周期轮询。owner 复用主 Looper Handler，属于进程内短期、有界重试控制。

**隔离实现**
- 隔离分支最终 SHA：0b9867e5705ca4c515554f6da06a62abefdd4564。
- DefaultNetworkCallback / WifiLanNetworkCallback 改为 static nested callback class，均只持有 WeakReference<TrackingService>；Service 销毁或已回收后，回调直接 no-op。
- 新增进程级 NetworkCallbackCleanupOwner：onDestroy() 先执行正常注销；失败句柄转交 owner，Service 自身字段随后清空。owner 使用应用级 ConnectivityManager 及静态 callback 引用，避免保留旧 Service。
- 退避时间为 1s、5s、30s、120s、600s，共有限重试；达到重试预算后句柄仍保留在进程级队列，不再创建后台线程。后续 Service 注册时先同步尝试清理；仍失败则阻止新 observer 注册。进程退出后，进程内 callback 注册随进程生命周期终止。
- 如果应用进程持续存活、没有新 Service 创建且五次重试均失败，owner 会保留句柄但不再定时重试；这是明确的终止边界，不声称能对永久性 framework/OEM 故障无限修复。

**回归与 CI**
- Robolectric 新增/扩展验证：destroy 失败句柄转交进程 owner；新 Service 注册前先清理旧句柄；静态 callback 只弱引用 Service；owner 使用主 Looper Handler 与固定五档重试延迟；直接注册测试隔离异步 startup 竞态。
- 最终隔离 SHA 0b9867e5705ca4c515554f6da06a62abefdd4564，Run [47746988524](https://github.com/shua00/rebackmyphone3test/actions/runs/47746988524) head SHA 精确匹配，8/8 jobs success。Python、Linux/Windows 三节点模拟器、Linux/Windows Rescue2参考模型、Windows Socket Binding、Android变更检测及Android build全部成功。
- Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false 成功；artifact app-diagnostic-and-slim-apks 上传成功，ZIP 823,789 bytes。
- CI只提供 Android unit-test 任务级成功证据，未逐项打印本批新增用例名称；按任务级通过记录。

**结论与限制**
- 隔离实现补上 Service 销毁后失败句柄的进程内接管与有限重试，不引入常驻线程；新 Service 不会在旧句柄清理失败时叠加新 observer。
- Robolectric 仅证明应用层移交、弱引用、重试与阻止重复注册控制流；不证明真实 Android framework/OEM 的 unregister 异常、Handler调度或进程清理行为。
- 尚未完成 API23/24/25 真机重复销毁/重建、注销持续失败注入的设备验证、资源残留量化。
- 生产运行时代码未修改；隔离修复未回灌。阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.14 Android Wi-Fi / VPN transport分类矩阵（2026-12-07）

**静态源码核对**
- currentLanTransferPathSet() 遍历全部 Android Networks，仅把 LanNetworkPath.isWifiLanNetwork(capabilities) 通过的 Network 纳入 Wi-Fi LAN PathSet；该 predicate 只检查 Wi-Fi transport 且排除 VPN transport，不要求 NET_CAPABILITY_INTERNET。因此无互联网 Wi-Fi 在应用策略上仍可作为 LAN 候选，不应因无公网能力被过滤。
- Cellular-only、VPN-only、Ethernet-only 不满足 Wi-Fi LAN predicate；同时带 Wi-Fi 与 VPN transport 的 capabilities 也被排除。
- buildNetworkSnapshot() 原先按 Wi-Fi → Cellular → Ethernet 分类，未优先检查 VPN。若 active capabilities 同时报告 VPN 与底层 Wi-Fi transport，诊断字段可能误标为 WIFI；这属于快照展示分类歧义，不代表 currentLanTransferPathSet() 已把 VPN 当作 LAN。

**隔离最小修正与回归**
- 隔离分支把 active transport label 抽为 classifyNetworkTransport(vpn,wifi,cellular,ethernet)，VPN 优先级高于底层 transport；仅修正诊断标签，不改变 LAN Path Selector、Socket binding、Path Generation 或 Peer Route。
- 新增 LanNetworkPathTransportMatrixTest.java，Robolectric SDK 23/24/25 覆盖 Wi-Fi（含无 INTERNET 的策略输入）、cellular、VPN、VPN+Wi-Fi、Ethernet 和未知组合；并验证 VPN+Wi-Fi 的诊断标签为 VPN。
- 测试通过布尔 transport 输入调用应用层 predicate/helper，不构造真实 Android framework NetworkCapabilities，不模拟系统默认网络选择或 callback 事件投递。
- 最终隔离 SHA d0530f52a95744f5b52fda3b1fb28025be0e8b12，Run [47752175749](https://github.com/shua00/rebackmyphone3test/actions/runs/47752175749) head SHA 精确匹配，8/8 jobs success；Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false 成功，artifact app-diagnostic-and-slim-apks 上传成功，ZIP 824,027 bytes。CI只提供 unit-test 任务级通过证据，日志未逐项打印本测试方法名。
- 中间 Run [47750553542](https://github.com/shua00/rebackmyphone3test/actions/runs/47750553542) 与 [47750942073](https://github.com/shua00/rebackmyphone3test/actions/runs/47750942073) 因测试夹具误用 Android API 编译失败；已改为纯应用层 transport predicate/helper 测试，最终 Run 通过。

**尚未覆盖与治理边界**
- 未验证 Android 实际是否会向应用暴露 VPN+Wi-Fi 混合 transport capabilities；未验证 VPN underlay、分流/排除应用、蜂窝默认网络与 Wi-Fi LAN 并存时的真实系统路由和 UDP 收发。
- 未验证无互联网 Wi-Fi 真机发现、STA/AP 同时存在、热点启停广播投递、OEM 私有 AP 接口及本地接口枚举的可靠性。
- WIFI_AP_STATE_CHANGED / TETHER_STATE_CHANGED 当前是 best-effort event-only refresh；Robolectric 本批没有验证系统是否投递这些广播，也没有验证热点切换后真实接口快照是否及时收敛。
- 生产运行时代码未修改；隔离诊断分类修正未回灌。阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.15 STA/AP 热点事件与 PathSet 收敛矩阵（2026-12-07）

**源码审计**
- TrackingService 在启动线程中先注册 NetworkCallback，再注册 best-effort 动态热点 Receiver，随后以完整快照初始化 Chat Listener PathPlan、Path Lifecycle 和独立 Transfer TCP Listener。
- Receiver 监听字符串 action `android.net.wifi.WIFI_AP_STATE_CHANGED` 与 `android.net.conn.TETHER_STATE_CHANGED`；API 33+ 使用 RECEIVER_NOT_EXPORTED，较低版本使用旧 registerReceiver 重载。注册失败不阻断 Service 启动，也不启用轮询兜底。
- 广播触发 `refreshLanChatListenerPathPlan()` 与 `refreshLanTransferTcpListener()`，两者重新读取当前系统/接口快照；不依赖广播 extras 或硬编码 AP 接口名。
- `currentLanTransferPathSet()` 将 ConnectivityManager 表示的 Wi-Fi Networks 与未被表示的本地 LAN 接口候选合并；任何 Wi-Fi 快照不完整时拒绝发布部分 PathSet，保留上次完整 PathPlan/Listener。完整快照中 AP 候选消失时才允许撤销 AP 路径。
- **发现的缺陷：** `hotspot-path-refresh` 使用 executeMaintenance，但原 coalesced task allowlist 只包含 peer-route-refresh、wifi-lan-refresh、network-refresh，热点广播突发会重复入队刷新。
  
**隔离修正**
- 隔离运行时代码提交 `2737118fdcaf1e7b0b8687bf6ad4cec0fd7c9185`：将 `hotspot-path-refresh` 纳入现有 executeCoalescedMaintenance 合并通道。首个事件排队一次刷新；执行期间更多事件合并为最多一次基于新快照的 rerun；不新增线程、定时器或轮询。
- 新增 `TrackingServiceHotspotEventMatrixTest.java`：Robolectric SDK 23、25、33；在维护线程确定性阻塞时直接调用 Receiver.onReceive，验证 WIFI_AP_STATE_CHANGED 与 TETHER_STATE_CHANGED 混合突发合并为一个排队 worker + 最多一次 rerun，Service destroy 后直接到达的事件不再入队；覆盖 API 33 非导出注册代码路径。
- 扩展 `LanTransferPathSetTest.java`：验证 STA+AP 共存、AP 消失后保留 STA、厂商自定义 AP 接口名重新出现、STA 网络切换同时保留 AP，以及 PathSet identity/fingerprint 的预期变化。
- 最终隔离 SHA `2b0c78996de6cf1bf492bcf1b2b7fafefe4e8083`，Run [47755582691](https://github.com/shua00/rebackmyphone3test/actions/runs/47755582691) head SHA 精确匹配，8/8 jobs success；Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false 成功；Python、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型、Windows Socket Binding 全部成功。Artifact `app-diagnostic-and-slim-apks`，824,117 bytes。
- 同一批运行时代码提交 Run [47755533981](https://github.com/shua00/rebackmyphone3test/actions/runs/47755533981) 成功；新增 Receiver 测试提交 Run [47755564058](https://github.com/shua00/rebackmyphone3test/actions/runs/47755564058) 成功；最终整合 PathSet 转换测试的 Run 47755582691 再次完整通过。

**证据边界**
- Receiver 测试直接调用应用持有的 BroadcastReceiver.onReceive；不证明 Android framework 或 OEM 实际发出、投递这两个广播，也不证明不同厂商对隐藏 action 的可见性。
- PathSet 测试输入是已构造的 LanNetworkPath，不调用 ConnectivityManager.getAllNetworks()、NetworkInterface.getNetworkInterfaces() 或真实热点接口枚举；证明 PathSet 选择/快照逻辑，不证明系统接口快照实际完整。
- Robolectric 不证明 STA/AP 并发时真实 UDP 广播、Socket source binding、Listener bind/unbind、真实路由可达或切换延迟。
- 真机仍需覆盖 ZTE Android 11、Redmi Note 8 Android 15、Redmi 4X API25：热点开启/关闭/重启、STA/AP 同时运行、客户端加入/离开、默认网络变化、VPN 开关与分流、广播缺失/重复、接口延迟出现/消失；记录 action 是否收到、ifname/IP/prefix、完整 PathSet fingerprint、Listener generation、UDP 收发与资源数。
- **生产运行时代码未修改；隔离修复未回灌。** 本批隔离 CI 通过，不等于 OEM/真机矩阵通过；阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.16 本地网卡枚举完整性与 AP 候选误判审计（2026-12-07）

**生产/隔离源码对照**
- 生产分支 `feature/lan-p2p-v2-only` 与隔离分支当前均使用相同的 `LanNetworkPath.java`（blob SHA `c7706047a2838375d8a7800a7afcca3873b386bb`）及 `LanTransferPathSet.java`（blob SHA `a4791169baf96292f8339a714f9e7cc9ef9d79c5`）。生产 `TrackingService.java` blob SHA 为 `8be30a62c67033284ff141fd04ce508866f11101`；隔离分支为 `cf72331dedff27c4d9b90d8bd3eeb777062e75b1`。本次只读核对，未修改任何运行时代码。
- `currentLanTransferPathSet()` 先读取所有 Android Networks 中符合 Wi-Fi 且非 VPN 的 Network/LinkProperties，再合并 `NetworkInterface.getNetworkInterfaces()` 产生的本地私网 IPv4 候选；`enumerateUnrepresentedLanCandidates()` 只按 ConnectivityManager 中明确标记为 CELLULAR/VPN 的 interfaceName 排除候选。

**审计发现与风险**
- `LanNetworkPath.enumerateLocalInterfaceCandidates()` 在 `NetworkInterface.isUp()` 抛出 `SocketException` 时直接跳过该接口，没有把枚举标记为 incomplete。若该接口恰为正在切换的 AP/STA 接口，调用方可能把“无法检查”误当成“接口不存在”，随后发布不完整但看似成功的 PathSet，存在过早撤销旧 AP Listener/Path 的风险。该风险是静态控制流推断，尚未通过真实设备复现。
- 本地接口候选按“活动、非 loopback、site-local IPv4”筛选，并未通过路由表/Network LinkProperties 完整关联来证明它是热点 AP；除 Cellular/VPN 接口外，其他未被 Wi-Fi Network 表示的私网接口（例如 Ethernet、桥接或厂商虚拟接口）也可能成为候选。若出现多个候选，PathSet 会 fail-closed 拒绝整个集合；这可避免任意选路，但可能造成 STA/AP/其他适配器并存时可用性下降。
- 当前测试覆盖构造好的 PathSet 与 Receiver 事件合并，不直接驱动 `ConnectivityManager.getAllNetworks()`、`NetworkInterface.getNetworkInterfaces()` 或其失败/竞态；因此“Wi-Fi + 蜂窝默认网络”“VPN + Wi-Fi”“STA + AP”仍只有应用层策略/集合逻辑证据，没有真实快照枚举证据。

**后续隔离验证要求**
- 为系统接口枚举建立可注入的快照边界，分别覆盖：正常 AP 候选、接口 down、isUp 检查异常、地址列表为空、枚举返回空、枚举整体抛错、STA 已由 Android Network 表示、Cellular/VPN 接口排除、Ethernet/虚拟接口并存、多个候选歧义。
- 任何无法检查的接口状态必须与“明确不存在/明确 down”区分；若不能证明枚举完整，应保留最后一个完整 PathSet，而不是把不完整快照当作 AP 消失。
- 先在隔离分支完成可重复测试与 CI，再决定最小修复；不得把候选地址当作可达性或认证证明。真实 OEM 接口名、路由、Socket binding 与热点启停仍需 ZTE Android 11、Note 8 Android 15、Redmi 4X API25 真机验证。

**结论**
- 本批为只读静态审计与测试覆盖差距登记，没有运行时代码修复，也没有声称真机矩阵通过。生产运行时代码保持只读；阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.17 本地网卡枚举异常 fail-closed 隔离修复（2026-12-07）

**R1 修复范围**
- 前一节 §0.40.16 登记的 R1 已在隔离分支完成最小修复：系统接口枚举遇到单个 NetworkInterface 的 `isUp()` / `isLoopback()` 检查抛出 SocketException 时，不再静默跳过并返回看似完整的候选集合，而是将异常向上抛出，使调用方无法把“状态未知”解释为“接口已消失”。
- 隔离实现新增 package-private `InterfaceSnapshotSource` 注入边界、`InterfaceAddressSnapshot` 与 `InterfaceSnapshot` 快照记录；先采集接口状态和地址，再执行候选筛选。source 返回 null、接口身份缺失或状态检查失败均视为不完整并失败关闭；明确空快照仍可表示“完整枚举但没有候选”。返回候选列表不可变。
- 隔离实现提交：`cfee6f27a5a54594e5e5844a271927cb4b9709bd`；最终测试提交 SHA：`e1ba927f6f7995404720be7322caf5189c00aa74`。新增 `LanNetworkInterfaceEnumerationTest.java`，覆盖正常私网 IPv4、down、loopback、空地址、link-local、非法 prefix、source整体异常、null snapshot、明确空快照、缺失接口身份和结果不可变。

**CI 与产物**
- 最终 Run [47762450842](https://github.com/shua00/rebackmyphone3test/actions/runs/47762450842) 的 head SHA 精确匹配 `e1ba927f6f7995404720be7322caf5189c00aa74`，8/8 Jobs success；Android Build APK、APK variant labeling、Upload APK 均成功，Python、Windows Socket Binding、Linux/Windows 三节点模拟器及 Rescue2 参考模型任务成功。
- Android build job 的 Build APK 步骤成功，包含 `testDebugUnitTest`、`assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false`；artifact `app-diagnostic-and-slim-apks` 上传成功，ZIP 825,726 bytes（artifact SHA-256：`e8923d7cbd38f74b8c0ac93a6b05aedfe3de85f3540edbd0c28b554f25349f6b`）。

**证据边界与未关闭风险**
- 这是可注入快照边界的 Robolectric/CI 应用层验证；没有直接在测试中令真实 java.net.NetworkInterface.isUp() 对单个接口抛异常，而是验证 source整体失败向上冒泡与 null/不完整快照 fail-closed。系统 source 对逐接口 isUp/isLoopback 的异常采用同一向上抛路径。
- R1 的隔离实现与测试已通过 CI；生产 `LanNetworkPath.java` 仍为 blob `c7706047a2838375d8a7800a7afcca3873b386bb`，生产 `TrackingService.java` 仍为 blob `8be30a62c67033284ff141fd04ce508866f11101`，本批没有修改生产运行时代码，也未回灌隔离修复。
- R2 仍开放：候选身份仍可能混入 Ethernet、bridge、虚拟或 OEM 私有接口；本批没有定义或猜测接口名，也没有解决多个候选的身份/优先级。ConnectivityManager 与真实 NetworkInterface 联合快照、真实热点接口识别、UDP/Listener 收敛仍需真机验证。
- 下一批建议针对 R2 候选身份精确性设计证据与隔离测试；ZTE Android 11、Redmi Note 8 Android 15、Redmi 4X API25 真机矩阵仍未完成。阶段0第2批继续开放，阶段0整体不关闭。


## 0.40.18 AP 候选身份精确性与 Android 可用接口证据审计（2026-12-07）

**生产调用链复核（只读）**
- 生产 `TrackingService.currentLanTransferPathSet()` 先收集所有 Android Wi-Fi Network 路径，再调用 `enumerateUnrepresentedLanCandidates()` 合并本地接口候选。
- `enumerateUnrepresentedLanCandidates()` 遍历 `ConnectivityManager.getAllNetworks()`，只把明确标记为 CELLULAR/VPN 的 interfaceName 放入排除集合；没有排除 Ethernet，也没有把其他 NetworkCapabilities 的 transport 与本地候选一一关联。
- `LanNetworkPath.enumerateLocalInterfaceCandidates()` 仅按接口 up、非 loopback、site-local IPv4 等条件构造 `LOCAL_INTERFACE_CANDIDATE`，候选对象不携带接口类型、tethering来源或“已确认是 Wi-Fi AP”的证据。
- `LanTransferPathSet.select()` 对唯一候选只做 kind/network/排除名/已表示接口和地址/子网及广播地址检查；若它是唯一未排除候选就会加入 PathSet。因此单个 Ethernet/bridge/虚拟接口可能被误当作 AP 候选。多个未排除候选则抛 IOException；由于调用方先构建整体 PathSet，STA Wi-Fi 路径也可能无法作为本次完整快照发布，调用方转而保留上一次完整计划。
- 现有 `LanTransferPathSetTest.rejectsMultipleUnrepresentedCandidates()` 只证明多个候选会被拒绝；没有证明唯一 Ethernet/bridge 候选会被拒绝。静态按当前逻辑可推导，唯一 `eth0` 私网 IPv4 候选会通过同一准入分支。

**Android API 可用性核对**
- 应用 `minSdk=21`、`targetSdk=34`、`compileSdk=34`；Manifest 有 ACCESS_NETWORK_STATE/ACCESS_WIFI_STATE，但没有 `MANAGE_WIFI_INTERFACES` 或 `TETHER_PRIVILEGED`。
- Android 公共 `TetheringManager.TetheringEventCallback.onTetheredInterfacesChanged(Set<TetheringInterface>)` 与 `TetheringInterface` 在当前官方 API 文档中标注为 API 36；不能覆盖本项目现有的 API21+ 兼容面，也不能用于当前 API25/30/35 真机矩阵。[TetheringManager callback](https://developer.android.com/reference/android/net/TetheringManager.TetheringEventCallback)；[TetheringInterface](https://developer.android.com/reference/android/net/TetheringInterface)
- Android 13/API33 提供 `WIFI_INTERFACE_TYPE_AP` 等类型常量；但公开的 `WifiManager.reportCreateInterfaceImpact()` 是查询“若创建某类型接口会不会影响现有接口”的预测接口，要求 `MANAGE_WIFI_INTERFACES` 与 ACCESS_WIFI_STATE，并不返回当前 AP 接口名。本应用没有该权限，且该 API 语义本身也不是活动接口枚举。[WifiManager API](https://developer.android.com/reference/android/net/wifi/WifiManager#reportCreateInterfaceImpact(int,boolean,java.util.concurrent.Executor,java.util.function.BiConsumer))
- AOSP 的 `TETHER_STATE_CHANGED` 文档确实描述了 active tether/available tether 的接口名 extras，但 action 与这些 extras 均标注 `@hide`；当前生产 Receiver 明确只用广播触发快照刷新，不读取 extras。不能把隐藏 extras 当成跨 OEM/跨版本稳定的公共 API。[AOSP ConnectivityManager.java](https://android.googlesource.com/platform/frameworks/base/+/20b699db64798141e981031de3a23c666cccfe5a/core/java/android/net/ConnectivityManager.java#312)

**结论与修复约束**
- 当前没有证据支持一个可在 API21-35、普通应用权限及多 OEM 设备上通用、可靠地识别热点 AP interfaceName 的公共 API。接口名白名单、私网网段猜测、仅凭“热点开关已开启 + 唯一候选”都不足以构成接口角色证明。
- 本批不修改生产或隔离运行时代码，不把唯一候选的误准入用测试掩盖，也不引入接口名猜测。R2 保持开放。
- 后续实现方向：为候选增加显式来源/角色证据（例如经验证的平台 tethering interface source 或经过设备实测的 OEM adapter）；未经确认的候选只能作为诊断信息，不可直接提升为 AP Listener/广播路径。还需把“已验证的 Android Wi-Fi Path”与“AP 候选不完整/歧义”分开处理，避免一个额外 Ethernet/bridge 候选阻断整个 STA PathSet；对于 AP 旧路径的撤销，仍须遵守完整快照/最后已知良好路径保留规则。
- 真机取证重点：ZTE Android11/API30、Redmi Note8 Android15/API35、Redmi4X/API25，分别在热点关闭、开启、STA+AP并存、连接外部 Ethernet/USB/bridge（若设备支持）、热点切换期间采集 interface name、IPv4/prefix/broadcast、ConnectivityManager Network/Capabilities/LinkProperties、广播投递和 Socket 实际源地址。记录 OEM/Build 指纹，不推断通用接口名。
- 阶段0第2批继续开放；R1 仍仅隔离修复，未移植生产；R2 未修复；真机矩阵未完成；阶段0整体不关闭。


## 0.40.19 R2a：排除 ConnectivityManager 已表示的非 Wi-Fi 接口候选（2026-12-07）

**隔离修正范围**
- 在隔离分支 `LanNetworkPath` 增加 `isExcludedLocalCandidateNetwork()` / `isExcludedLocalCandidateTransport()`；`TrackingService.enumerateUnrepresentedLanCandidates()` 对 ConnectivityManager 中非纯 Wi-Fi Network 取得 LinkProperties.interfaceName 并加入候选排除集合。
- 现在 CELLULAR、VPN、ETHERNET、BLUETOOTH、未知/非 Wi-Fi transport，以及混合 Wi-Fi+非 Wi-Fi transport 的接口，不会再被重新分类为未表示的 AP 候选；纯 Wi-Fi Network 仍由 Android Network Path 代表，并继续由 PathSet 的 represented interface/address 去重。
- 如果非 Wi-Fi Network 的 LinkProperties/interfaceName 不完整，则快照失败关闭，不猜测其接口身份。
- 新增 transport matrix 断言覆盖纯 Wi-Fi保留、Ethernet、Bluetooth、Cellular、VPN、混合 Wi-Fi/Ethernet 与 unknown transport 排除；SDK23/24/25 测试任务沿用既有 matrix。

**CI 与测试隔离修正**
- 实现提交 SHA：`f03b81e85ca4d2392c45331fda5814a52ec7fe48`；首轮 Run [47764827332](https://github.com/shua00/rebackmyphone3test/actions/runs/47764827332) 的 7 个非 Android Job 通过，但 Android unit test 有 1 项失败：既有 `TrackingServiceNetworkCallbackRegistrationRollbackTest.api23DefaultRequestRegistrationFailureLeavesNoObserver` 的启动线程竞争，startup worker 可能先消耗注入失败，导致直接测试调用不再失败。不是新候选过滤断言失败。
- 隔离测试修正提交 SHA：`c6c53cc13010e27e335033066efacaad1701b057`：测试先让 startup worker 在无故障注入下运行，设置 serviceDestroyed、interrupt 并 join，清理可能已创建的 observer，再重置计数并注入失败；避免异步 startup 与直接调用竞争。
- 最终 Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856) 的 head SHA 精确匹配 `c6c53cc13010e27e335033066efacaad1701b057`，8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、`assembleRelease -PincludeDiagnostics=false`、变体标记与 artifact 上传成功；Python、Windows Socket Binding、Linux/Windows 三节点模拟器、Rescue2 参考模型均成功。Artifact `app-diagnostic-and-slim-apks` 为 826,201 bytes，SHA-256 `e93dfe12b9b3fdcad6b3327718cf48f7140ae29082cdac600d7a999cbbdbe5ae`。

**剩余 R2 风险与边界**
- 这是“ConnectivityManager 已明确表示为非纯 Wi-Fi Network”的接口排除修正，不是 AP interface 角色识别。若 Ethernet/bridge/虚拟/OEM 私有接口没有出现在 `ConnectivityManager.getAllNetworks()` 中，它仍可能作为唯一未表示私网 IPv4 候选被加入 PathSet；多个 orphan candidates 仍会导致整体 PathSet fail-closed，可能阻止 STA 本轮更新发布。
- API21-35 普通应用跨 OEM 活动 AP interfaceName 的通用公共来源仍未证实；不得把本次 transport 排除当成完整 R2 解决。真实热点接口、bridge/虚拟接口、路由和 Socket 源地址仍需设备矩阵验证。
- 隔离最终 SHA `c6c53cc13010e27e335033066efacaad1701b057`；生产 `TrackingService.java` blob 仍为 `8be30a62c67033284ff141fd04ce508866f11101`，生产 `LanNetworkPath.java` blob 仍为 `c7706047a2838375d8a7800a7afcca3873b386bb`。生产运行时代码未修改、隔离修复未回灌。
- R2 部分缓解，仍开放；R1 仍仅隔离修复未移植；真机矩阵未完成；阶段0整体不关闭。


## 0.40.20 Python Fragment 跨 Listener 世代首批故障注入结果（2026-12-07）

**隔离测试内容**
- 测试文件：`tests/test_lan_p2p_core.py`，首批测试提交 `cd61b30f59577fd5ea0e7a4b5f7a4501dc6dcc11`；最终执行基线为隔离分支 `test/ts-net-01-p0-ingress-lease-20261205` 的 SHA `c6c53cc13010e27e335033066efacaad1701b057`。
- `test_p0_fragment_durable_store_survives_listener_rebind_but_old_fragment_ack_is_rejected` 在 chat.py/rescue2.py/server2.py 三服务中：旧 Listener generation 接收首片段并完成 SQLite fragment store 后暂停；触发 Socket 退役与 Listener rebind；释放旧 worker，观察旧 Fragment ACK 尝试 retired Socket；随后新 Listener 收到尾片段、重组完整消息、durably claim exactly once 并发送当前 ACK。测试检查两片段持久化仍在、claim 行数为 1，旧任务未把 Peer endpoint 从新 Listener 的 8888 覆盖回旧值。
- `test_p0_fragment_completed_claim_can_drain_but_final_ack_uses_retired_socket` 在三服务中暂停完整消息 claim 后触发 Listener rebind；claim 已提交后释放旧任务，确认旧任务仍会尝试经 retired Socket 发送最终 Chat ACK。该用例验证 durable side effect 与旧 Socket send authorization 分离；不把旧任务继续执行描述为安全授权。

**CI 证据**
- 最终 Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856)，head SHA 精确匹配 `c6c53cc13010e27e335033066efacaad1701b057`，8/8 Jobs success；Python job 日志实际打印上述两个用例均 `ok`，共 639 tests / 1 skipped。Android unit-test、Debug APK、Slim Release APK及artifact上传亦成功。
- 此 Run 同时包含本轮 R2a transport exclusion 与 NetworkCallback 测试隔离修正；不能把整轮 CI 通过误写成生产修复。

**边界与后续**
- 这是 Python 三服务的真实 UDP/SQLite subprocess 故障注入，不是 Android 对应行为验证；不证明系统真实设备网络栈、Server2部署环境或跨端 E2E。
- 已验证的 durable fragment/claim 可以跨 Listener 生命周期继续，但旧 Fragment ACK / 最终 Chat ACK 仍绑定旧 Socket 并在 retired Socket 上尝试发送。后续需要检查是否存在可在新 generation 安全恢复的 ACK 路径，以及旧任务的 Peer Route mutation 是否仍受到 generation/verification 门禁。
- 下一批优先 Android challenge revoke-vs-SQLite commit 竞态与 Android Fragment/ACK Context/Lease/Generation 传播；随后统一跨端生命周期契约。Python shutdown/systemd、真机/OEM、真实接口路径和资源预算仍开放。
- 生产 chat.py/rescue2.py/server2.py 与 Android TrackingService 运行时代码均未修改、未回灌；阶段0仍 DRAFT / NOT EXIT。


## 0.40.21 Android peer.ack challenge 撤销-vs-SQLite upsert 竞态动态验证（2026-12-07）

**隔离测试与时间窗口**
- 新增测试位于 `TrackingServicePeerChallengeHandlerTest.peerAckRevokedDuringSqliteUpsertCommitsOnlyUnadmittedRouteHint()`，提交 SHA `8f5293e8bc3c6333e50c8943e692de231a63cebb`。
- 测试在真实 `LanChatStore` SQLite 数据库上使用第二个连接持有 writer transaction；生产 `LanChat-Control` 线程先通过 `LanChatDispatchContext.isCurrent()` 的 pre-store gate，随后进入 `LanChatStore.upsertPeer()` 并被数据库写锁阻塞。测试此时撤销精确 `LanPathResourceOwner`、移除精确 Runtime Lease，再释放 SQLite 锁。
- 观察结果：`upsertPeer()` 可以完成并留下 `lan_peers` 行，但 `verified_route_admitted=0`；handler 的 post-store Context 检查发现已撤销并返回，不创建 Registry PeerRoute、不更新 `verifiedChatPeers` / routeVersion、不释放 challenge latch；`hasFreshVerifiedPeerRoute()` 因 marker=0 返回 false。该行是非授权持久化提示，不等于可发送的 route binding。
- 与已有测试合并看：
  1. `queuedPeerAckIsRejectedBeforeStoreWhenListenerLeaseWasRevoked()`：撤销发生在控制 worker 开始前，数据库不产生 Peer 行；
  2. 本次 `peerAckRevokedDuringSqliteUpsertCommitsOnlyUnadmittedRouteHint()`：撤销发生在 `upsertPeer` 写事务期间，允许 non-authorizing row commit，但不允许 Registry/marker/cache admission；
  3. `realPeerAckHandlerCanPromoteCompatibilityRouteAfterLeaseRevocation()`：撤销发生在 Registry 与 durable admission marker 已提交、兼容缓存更新之前；Registry route 已不可用，`hasFreshLanChatPeerRoute()` 返回 false，但兼容提示缓存仍可能被更新。

**CI**
- 最终隔离 SHA `8f5293e8bc3c6333e50c8943e692de231a63cebb` 的 Run [47766858427](https://github.com/shua00/rebackmyphone3test/actions/runs/47766858427) head SHA 精确匹配，8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、`assembleRelease -PincludeDiagnostics=false`、变体标记和 artifact 上传成功；Python 639 tests / 1 skipped，Windows Socket Binding、Linux/Windows 三节点模拟器与 Rescue2 参考模型通过。Artifact `app-diagnostic-and-slim-apks` 为 826,198 bytes，SHA-256 `2f90424d44aa0e90244e6093899d1e003503cce10ecc2e5cdbd9840e93d73234`。

**未关闭边界**
- 本次只动态阻塞 `upsertPeer()` 事务；没有动态阻塞第二个 `markPeerRouteRegistryAdmitted()` 事务并在其提交期间撤销。现有 post-marker 测试是 marker 已提交后撤销，不等同于 marker commit-vs-revoke 同时发生。
- 兼容缓存在最后一次 Context 检查后、缓存写入前撤销时仍可能被更新。当前 Registry route gate 会拒绝已撤销 Listener，但 `verifiedChatPeers` 还参与 discovery-pending recipient snapshot；需单独核对其是否严格遵守消息创建时固定的 WINDOW recipient deadline，不能只因它不是 Socket send authorization 就跳过审计。
- 生产 `TrackingService.java` blob 仍为 `8be30a62c67033284ff141fd04ce508866f11101`；本批仅隔离测试，无生产运行时代码/测试/协议修改，无修复回灌。Android Fragment/ACK Context 全链路、marker commit 竞态、recipient snapshot 语义及跨端生命周期契约仍开放；阶段0 DRAFT / NOT EXIT。


## 0.40.22 Android Fragment 接收端 Inbox commit-vs-Listener revoke 边界（2026-12-07）

**新增 coordinator 测试**
- 测试文件：`LanChatFragmentReceiveCoordinatorTest.java`；最终隔离 SHA `f4962358877dfc4f8b43fb4600df35fd6cd3260c`。
- `ingressRevokedDuringInboxCommitKeepsInboxAndCompletionProbeRecoversFinalAck()`：先持久化首片段；尾片段使 coordinator 进入组装和 Inbox commit；InboxCommitter 在真实 `LanChatStore.storeIncoming()` 返回后立即令 IngressGuard 失效。结果为 `INBOX_COMMITTED_STALE`，Inbox 行保持 durable、fragment session 清理完成，但不发送 final Chat ACK。随后以 replacement Listener 的 current guard 重放 completion probe，结果 `ALREADY_DELIVERED`，final ACK 成功，Inbox commit 计数仍为 1，未重建 partial session。
- `alreadyDeliveredProbeRevokedAfterFragmentAckWithholdsFinalAck()`：预置已提交 Inbox；completion probe 进入 delivered 分支，Fragment ACK 发送后立即撤销 Guard，coordinator 返回 `INBOX_COMMITTED_STALE`，不发送 final ACK，也不重复提交 Inbox。
- 与已有 `staleIngressAfterFragmentCommitWithholdsAckButKeepsDurableFragment()` 合并，覆盖：片段 store 后撤销（保留 fragment、不 ACK）、Inbox commit 中撤销（保留 Inbox、不 final ACK）、delivered probe 的两段 ACK 之间撤销（只允许已发出的 fragment ACK，不发送 final ACK）。

**CI**
- 最终 SHA `f4962358877dfc4f8b43fb4600df35fd6cd3260c` 的 Run [47767702869](https://github.com/shua00/rebackmyphone3test/actions/runs/47767702869) head SHA 精确匹配，8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、`assembleRelease -PincludeDiagnostics=false`、artifact 上传成功；Python 639 tests / 1 skipped、Windows Socket Binding、Linux/Windows 三节点模拟器和 Rescue2 参考模型通过。Artifact `app-diagnostic-and-slim-apks` 为 826,184 bytes，SHA-256 `1b0feaaa56dbcf4eadd35934a9c393899f8c7d99f60384302b75dda6f6e473d4`。

**证据边界与下一步**
- 这是生产 `LanChatFragmentReceiveCoordinator` + 真实 `LanChatStore` 的 Robolectric coordinator 级测试；Guard/AckSender 使用确定性测试替身。它不等于 TrackingService 实际 DatagramSocket/Listener 的端到端真机验证。
- 仍需核验 `AckIngressReceipt` 在实际 TrackingService 中完成 ACK 持久化后，旧 Context 驱动的 Fragment window advance / 其他 continuation 不会对 retired Socket 发生 send attempt；现有代码有多处 `isCurrent()` 门禁，但还需以实际 Socket 计数器故障注入证明。
- 仍需动态验证 `markPeerRouteRegistryAdmitted()` 第二个 SQLite transaction 与 revoke 并发，以及兼容缓存 revoke 后更新是否会影响消息创建时固定的 WINDOW recipient snapshot。
- 生产 `TrackingService.java` 与 `LanChatFragmentReceiveCoordinator.java` 未修改；本批仅隔离测试，无生产运行时代码/协议修改或回灌。阶段0继续 DRAFT / NOT EXIT。


## 0.40.23 TrackingService ACK Receipt 后续 retired Socket 发送计数器验证（2026-12-07）

**隔离集成测试增强**
- 测试：`TrackingServicePeerChallengeHandlerTest.authenticatedAcksQueuedBeforeSamePathRebindPersistWithoutOldSocketAuthority()`，最终隔离 SHA `0eceff2eced48d152b2763466215b9603941806f`。
- 将旧 Listener Socket 替换为 `CountingDatagramSocket`；在 ACK Executor barrier 之后，再对 `lanChatFragmentSendExecutor` 排入并等待第二个 barrier，确保 ACK Receipt 触发的 Fragment window continuation 已经 drain，然后断言 `oldSocket.sendCalls == 0`。
- 测试同时保留两个正向持久化断言：旧 Listener 收到时已精确验证并捕获 Receipt 的 Fragment ACK 位图与最终 Chat ACK，即使同 Path Generation Listener rebind 后，两个 ACK 仍可完成 message-scoped durable mutation；但后续 Fragment window continuation 必须因旧 Context/Lease 失效而不向 retired Socket 发送。
- 这是 TrackingService 真实 handler + 真实 DatagramSocket 子类计数器的 Robolectric 集成测试，不再只依赖 coordinator 的 Guard 替身或静态检查。它证明旧 Socket send 调用次数为 0，不等于真实 Android OEM Socket/系统网络栈真机验证。

**CI**
- 最终 Run [47768514544](https://github.com/shua00/rebackmyphone3test/actions/runs/47768514544)，head SHA 精确匹配 `0eceff2eced48d152b2763466215b9603941806f`，8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、`assembleRelease -PincludeDiagnostics=false`、artifact 上传成功；Python 639 tests / 1 skipped、Windows Socket Binding、Linux/Windows 三节点模拟器与 Rescue2 参考模型通过。Artifact `app-diagnostic-and-slim-apks` 为 826,167 bytes，SHA-256 `822207abb910b9532a2b035f98dad0889e022a71e7c231348933e39aa6159b0d`。

**未关闭边界**
- `markPeerRouteRegistryAdmitted()` 第二个 SQLite transaction 内 revoke 竞态仍未单独动态阻塞；revoke 后兼容缓存更新与消息创建时固定 WINDOW recipient snapshot 的关系仍需审计。
- 生产 `TrackingService.java` 未修改；本批仅测试代码，无生产运行时代码/协议修改或回灌。R2 orphan interface、真机/OEM矩阵、Python shutdown/systemd、资源预算仍开放；阶段0 DRAFT / NOT EXIT。


## 0.40.24 Late Registry-admission marker 与 WINDOW recipient snapshot 静态安全边界（2026-12-07）

**Late marker 结果**
- 新隔离测试：`TrackingServicePeerChallengeHandlerTest.lateRegistryAdmissionMarkerAfterRevokeCannotAuthorizeRetiredListener()`，最终执行 SHA `5c3b13d6f74644dcfc789ded82f6ddfc5653c328`。
- 测试先完成真实 `LanChatStore.upsertPeer()` 和精确当前 Listener 的 Registry admission，再撤销 Owner/移除 Lease；随后模拟延迟的 `markPeerRouteRegistryAdmitted()` SQLite CAS 在 revoke 后完成。DB 中 `verified_route_admitted=1` 可存在，但 Registry 已无当前 binding，旧 Socket 的 `isCurrentLanChatTargetBinding()` 返回 false，`hasFreshLanChatPeerRoute()` 也返回 false。说明 marker 本身不能重建已撤销 Listener 的 route/send authority。
- 这是“marker commit 在 revoke 后完成”的确定性状态测试，不是通过 SQLite 锁真正并发阻塞 `markPeerRouteRegistryAdmitted()` 方法内部；它验证 commit 结果的下游授权门禁。相同 Path Generation 的新 Listener 可按既有 same-path replacement 规则复用此前已验证路由；Path Generation 变化则由已有测试拒绝旧 marker。

**Compatibility cache 与固定 WINDOW 收件人窗口**
- `verifiedChatPeers` 不只是显示缓存：`initializeLanChatRecipientSnapshot()` 会把其中 Peer 身份作为 message discovery-window 的候选收件人。
- 但窗口门禁有双重检查：`LanChatStore.isDiscoveryPending()` 查询同时要求 `state='discovery_pending'` 且 `delivery_deadline_ms` 未到期；`setTargets()` 在 SQLite transaction 内重新读取 state/deadline，过期或已冻结消息执行幂等 no-op，不插入新 target。消息创建时 `enqueueWithRecipientSnapshot()` 已有 target rows 时也不会重写冻结集合。
- 因此在 revoke 后兼容 cache 更新可能影响仍开放的 discovery window，但只是在原绝对截止时间前将一个此前已通过 nonce/Registry 验证的 Peer 身份加入消息级收件人集合；不延长窗口、不修改已冻结消息。端点仍不是 ACK 证据或 payload send 授权，实际发送需要当前 Registry binding，或严格 single-listener + current Lease + exact durable marker fallback。
- 该结论为生产代码静态调用链审计；本批没有修改 recipient window/protocol。

**CI**
- 最终隔离 SHA `5c3b13d6f74644dcfc789ded82f6ddfc5653c328` 的 Run [47769354472](https://github.com/shua00/rebackmyphone3test/actions/runs/47769354472) head SHA 精确匹配，8/8 Jobs success；Android `testDebugUnitTest`、Debug/Slim Release APK及artifact上传成功；Python 639 tests / 1 skipped。Artifact 826,208 bytes。

**边界**
- 本批只增加隔离测试并完成静态审计；生产运行时代码未修改。R2 orphan interface、真机/OEM矩阵、Python shutdown/systemd、资源预算和正式阶段0报告仍开放；阶段0 DRAFT / NOT EXIT。


## 0.40.25 Python Dispatcher close-vs-submit/drain 与进程退出静态审计（2026-12-07）

**BoundedPacketDispatcher 证据**
- `lan_p2p_core.BoundedPacketDispatcher.submit()` 的 `_closed.is_set()` 检查、`_start_workers()` 与 queue `put_nowait()` 不在同一 admission lock 内。可发生：submit 已通过 closed 检查并启动 Worker，随后在 put 前暂停；close 设置 closed 并 join，Worker 看到空队列退出；submit 随后 put 并返回 True，留下永远无人消费的队列项。
- `close(timeout_seconds)` 逐 Worker 做有时限 join，但不返回 drain 完成状态，也不保证 timeout 后 Worker 已退出。正在运行的 handler 可以在 close 返回后继续执行；Worker 为 daemon。Worker loop 会在 closed 后继续处理非空队列，因此如果调用者在 close 返回时关闭旧 Socket，剩余任务仍可能继续使用旧 Socket。
- 三个服务 `chat.py`、`rescue2.py`、`server2.py` 均创建模块级 `_V2_PACKET_DISPATCHER`，Listener receive loop 调用 submit；静态检索没有发现任何服务代码调用 `_V2_PACKET_DISPATCHER.close()`。

**隔离测试与 CI**
- 新增 `test_bounded_dispatcher_submit_can_enqueue_after_close_workers_exit`：通过暂停 queue put，确定性复现 close 先让 Worker 退出、submit 后返回成功并留下 stranded item。
- 新增 `test_bounded_dispatcher_close_timeout_returns_while_handler_is_still_running`：阻塞 Handler，证明 close 超时返回时 Worker 仍存活，只有释放 Handler 后才结束。
- 最终隔离 SHA `4ca0ceff37334ffb4fca49ca3cde6db88b2400de` 的 Run [47770271060](https://github.com/shua00/rebackmyphone3test/actions/runs/47770271060)：7/7 实际执行 Jobs success；`validate-python` 日志两项测试均 `ok`，共 641 tests / 1 skipped；Windows Socket Binding、Linux/Windows 三节点模拟器、Rescue2参考模型成功。Android build job 按 path filter skipped（本提交只改 Python tests），不计作 Android APK 构建成功。

**三个服务退出路径静态证据**
- `chat.py`：UDP Listener 为 daemon thread、`while True`；finally 只清理当前 socket pointer 并 close UDP Socket，不停 Dispatcher。主线程 KeyboardInterrupt 只打印退出信息；未调用 HTTPServer.shutdown/server_close、Listener join 或 Dispatcher.close。无 SIGTERM handler / atexit 协调器。
- `rescue2.py`：UDP Listener 与 log receiver 为 daemon thread；KeyboardInterrupt 分支打印并 `sys.exit(0)`，没有统一 stop event、线程 join 或 Dispatcher.close；Listener finally 只关闭当前 UDP Socket。
- `server2.py`：health/UDP/offline detector/cmd cleaner 为 daemon thread；KeyboardInterrupt 只跳出 HTTP accept loop；本地 `ThreadPoolExecutor` 没有显式 `shutdown()`，HTTP TCP server socket 没有显式 close；UDP Listener finally 只关闭当前 UDP Socket，不关闭 Dispatcher。三个服务均未安装 `signal.signal(SIGTERM,...)` 或 `atexit.register`。
- **systemd 属性证据校正：** 旧文档曾记载一组 `devicefinder.service` 有效属性（Restart=always、RestartSec=3s、KillSignal=SIGTERM、TimeoutStopUSec=10s、SendSIGKILL=yes），并归于旧版 Server2 v2.5.13-r1；但本轮可追溯证据未包含原始 `systemctl show` 输出或 unit 文件内容，且 2026-12-06 治理事件明确记录这些属性未知。因此该组数值降级为 `HISTORICAL_CLAIM / NOT VERIFIED`，不得作为设备事实或当前 10 秒停止预算。已确认的仅是 unit 路径 `/etc/systemd/system/devicefinder.service`、此前 loaded/enabled 状态、进程命令 `/usr/bin/python3 -u /root/server2.py`（root）及曾观察到 stop/deactivate/start 序列。

**风险与后续约束**
- 当前没有进程级有序关闭协议：SIGTERM 默认终止进程，不会先通知 Python worker drain；KeyboardInterrupt 只被 main thread 局部捕获；Listener 重绑只 close Socket，不处理旧 Dispatcher 任务；Dispatcher.close 自身还存在 submit-close admission race 和 drain timeout 不可判定问题。
- 下一步先定义并隔离验证关闭状态机：停止 Listener admission → 原子关闭 Dispatcher submit admission → 明确 drain/cancel 与超时结果 → 使旧 Socket send authorization 失效 → 等待/回收 worker → close sockets/HTTP server/ThreadPoolExecutor；再验证 SIGTERM、KeyboardInterrupt 和从真实 unit 有效属性读取后确定的 systemd stop budget。不得先改生产运行时代码。
- 本批只增加隔离测试并更新文档；生产 chat.py/rescue2.py/server2.py 与 Android 运行时代码未修改、未回灌。阶段0 DRAFT / NOT EXIT。


## 0.40.26 Python process shutdown 状态机设计提案（design-only，待批准；2026-12-07）

**所有权拆分**
- Dispatcher 是进程级 owner；UDP Listener socket/receive loop 是 Listener-generation 级 owner。Listener rebind 不应关闭全局 Dispatcher；进程 shutdown 才关闭 Dispatcher admission。
- 每个已接收 packet 的内部 ingress envelope 应绑定 immutable Listener Context（socket identity、listener/path generation、peer/endpoint、认证结果/ACK receipt provenance）。durable persistence 可以按明确策略完成，但任何 ACK/后续 UDP send 都必须重新通过当前 socket lease/generation gate；旧任务不能仅凭保存的旧 socket 引用继续发送。

**建议状态机**
1. `RUNNING`：Listener 正常接收；Dispatcher 接受有界任务。
2. `QUIESCING`：统一 shutdown coordinator 收到 SIGTERM 或 KeyboardInterrupt；只设置 shutdown Event，不在 signal handler 中做阻塞清理。Listener 停止接收新 datagram，不再提交新 packet；当前 socket 暂不立即关闭，以便已接受任务在 drain deadline 前完成合法 ACK。
3. `ADMISSION_CLOSED`：Dispatcher 在同一 admission lock 内原子关闭 submit、停止 worker 创建并拒绝后续 submit。closed check、worker startup、queue insertion 必须处于同一临界区，submit 在 close 获胜后必须返回 false，不能留下 stranded queue item。
4. `DRAINING`：等待已接受队列项和 in-flight handler，使用 monotonic deadline；任务处理中的 durable commit 可完成。当前 Listener/Socket send lease 在 deadline 前仍有效，只有当前 generation/context 可 ACK。
5. `SEND_REVOKED`：达到 deadline 或收到升级退出请求时，撤销全部 Listener Socket send authority。剩余任务可以按明确策略完成安全的本地 durable side effect，但不能发送 ACK/UDP；超时项必须计数，不得静默宣称 drain 完成。
6. `RESOURCES_CLOSED`：回收 Dispatcher workers；关闭 UDP sockets；chat 的 HTTPServer 执行 shutdown + server_close；server2 关闭 accept socket 并有界停止 request executor；rescue2 停止 log receiver；停止并 join health/offline/cleanup 等后台线程；最后关闭 DB handles。
7. `STOPPED`：输出 shutdown report（accepted/completed/cancelled/in-flight/queue depth/workers alive/timed out/socket sends suppressed），状态转换幂等。

**Dispatcher API 语义建议**
- 分离 `close_admission()` 与 `drain(deadline)`；`close()` 不再是一个无法判断完成度的 void join。
- 返回结构化 ShutdownReport，至少包括 accepted、completed、rejected_after_close、cancelled、in_flight、queue_depth、workers_alive、timed_out。
- Worker 必须在 finally 中 `task_done()` 并更新 in-flight 计数；close/admission 竞争由单一 lock 或 condition 保证线性化。
- close/drain 不能依赖 daemon thread 自然退出；超时后必须撤销 socket send lease，并明确报告仍存活的 worker。ThreadPoolExecutor 也不能只调用 `shutdown(wait=False)`：运行中的 non-daemon worker 仍可能阻止解释器退出；`wait=True` 又可能越过 systemd stop budget，因此 handler 必须有界/可协作取消。

**信号与 systemd 预算**
- SIGTERM handler 与 KeyboardInterrupt converge 到同一个 coordinator；handler 只 set Event/唤醒主循环，不直接 join、close DB 或做网络 IO。
- 历史记录曾声称 `TimeoutStopUSec=10s`，但该有效属性未由可追溯原始输出核实。候选内部 shutdown deadline 只能在重新读取实际 TimeoutStopUSec 后计算；此前 7.5s/2.5s 仅是基于未核实 10s 的历史草案，不是已批准预算。不得在 shutdown 路径执行重试退避或等待无限网络 IO。
- 第二次 SIGTERM 的升级策略需明确：建议只缩短 drain deadline 并立即撤销 send authority，不跳过 durable state accounting。

**隔离测试矩阵（下一阶段，不是已实现）**
- submit 在 closed check 后、queue put 前暂停：close 获胜后 submit 必须拒绝；queue 不留 stranded item。
- submit 获胜后 close：任务必须被 drain 或在 ShutdownReport 中明确 cancelled/timed_out。
- handler 阻塞跨过 deadline：close 报告 in-flight/worker alive；旧 Socket send counter 必须为 0；释放 handler 后 worker 能退出。
- Listener rebind 与 process shutdown 分别测试：rebind 不关闭 process-level Dispatcher，但旧 generation 任务不能用旧 Socket ACK；process shutdown 关闭 admission 并 drain。
- SIGTERM、KeyboardInterrupt、第二次 SIGTERM、HTTP request in-flight、从实际 unit 读取的 systemd stop budget；三服务 chat/rescue2/server2 分别覆盖。

**批准边界**
- 本节是基于 §0.40.25 静态审计与隔离复现的设计提案，不是实现决定；没有修改任何 runtime code、协议、依赖或生产部署配置。开始实现前需用户批准状态机/超时/任务 drain 策略。阶段0仍 DRAFT / NOT EXIT。


## 0.40.27 Python 三服务 process shutdown 隔离接入与 CI 验证（2026-12-07）

**隔离实现与范围**
- 隔离仓库：`shua00/rebackmyphone3test`；分支：`test/ts-net-01-p0-ingress-lease-20261205`。
- 最新代码提交：Server2 接入始于 `38c5e839a5d7f301dcd6a874f7c7cee7ea611311`，后续修正与测试收口至代码 HEAD `2757688ad3d52df55fa912f688c0a8756cbab69d`；随后提交隔离文档 `9040b9cba723806345817cb485f9d1c2b2906c01`。
- 通用基础：`BoundedPacketDispatcher` 已有原子 admission/close、共享 deadline drain 和结构化 report；`ProcessShutdownCoordinator` 汇总 SIGTERM/KeyboardInterrupt 退出、单飞清理和 callback 超预算报告。
- chat.py：统一 `_run_service()`；HTTP 采用 timeout + `handle_request()`；UDP Listener 与 Recovery Worker 响应 shutdown Event；Dispatcher drain 后撤销发送权限并关闭资源。
- rescue2.py：统一 `_run_service()`；菜单 SIGTERM 通过 KeyboardInterrupt 中断阻塞 `input()`；日志 HTTP、UDP Listener、Recovery Worker 进入统一退出；覆盖正常菜单返回、SIGTERM、SIGINT。
- server2.py：先 bind 主 TCP，再启动 health/UDP/offline detector/cmd cleaner；HTTP accept、health accept、UDP recv 使用可中断 timeout；周期任务改用 Event.wait；保留 UDP Socket 到 Dispatcher drain 后关闭；关闭活动 HTTP sockets、取消未启动 Future、等待 Executor 最多 2 秒并报告残留 worker。
- 三服务的 Outbox 恢复发送/分片窗口推进与服务主动 UDP 发送均纳入 process send gate；Dispatcher 中已准入的 handler 允许在 drain 阶段完成合法响应。

**真实子进程测试**
- chat.py：SIGTERM 与 SIGINT/KeyboardInterrupt 的真实 HTTP/UDP Listener 退出与端口释放。
- rescue2.py：正常菜单返回、SIGTERM、SIGINT；覆盖真实 log receiver、UDP Listener，至少一条路径实际启动 Recovery Worker 并验证退出。
- server2.py：SIGTERM 时让真实 HTTP Executor handler 阻塞在活动 client Socket；shutdown 关闭该连接后 handler finally 执行；检查主 TCP、health TCP、UDP 端口释放，Executor Future/worker、后台线程和活动连接状态。另测主 TCP bind 失败时不启动后台线程。
- 这批是隔离分支 subprocess/loopback 证据；不是生产同步，也不是 Armbian/systemd、Android OEM 或物理 LAN 证据。

**CI**
- Run [47801533284](https://github.com/shua00/rebackmyphone3test/actions/runs/47801533284)，head code SHA `2757688ad3d52df55fa912f688c0a8756cbab69d`。
- attempt 1 的 Python job 有 1 项 chat.py subprocess 测试因临时 HTTP 端口冲突（Errno 98）失败；Server2 子进程测试通过。仅重跑失败 job 后 attempt 2 成功。
- attempt 2：Python 650 tests，650 中 1 skipped；validate-python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型和 Android change detection 成功；Android Build 按路径过滤 skipped，不计作 APK 构建通过。

**未关闭边界**
- chat.py 使用同步 `HTTPServer`；若当前 HTTP handler 阻塞，主线程可能尚未回到 request loop 检查 shutdown Event。当前测试证明空闲 Listener 的 SIGTERM/SIGINT 退出，不证明慢上传/阻塞 handler 的事务级 drain。
- rescue2.py 的 `ThreadingHTTPServer` daemon request handler 尚未证明活动上传事务在退出前全部完成。
- Server2 Executor 在 2 秒等待后若仍有 pending Future/worker，会报告而不会强制终止；Python 无法安全强杀任意阻塞线程，non-daemon worker 仍可能延迟解释器退出。
- Recovery Worker 的 schema 初始化在 UDP Listener 启动路径上同步执行；SQLite 长时间 writer lock 下的 stop latency 未注入。
- 第二次 SIGTERM 的加速/强制升级策略未实现；Armbian systemd 的有效 TimeoutStopUSec 与真实停止预算均未核实/测量，历史 10s 记录不得视为已确认。
- 生产分支 `feature/lan-p2p-v2-only` 的 Python/Android runtime、协议、SQLite schema、依赖与 systemd 配置均未修改；生产同步未授权。
- Python 三服务进程退出子项标记为 `ISOLATED_VERIFIED`，不等于 TS-NET-01 整条线完成，更不等于 Stage 0 Exit。阶段0仍 `IN_PROGRESS / DRAFT / NOT EXIT`。
- Android marker transaction revoke-vs-SQLite commit 已由 §0.40.28 的真实 SQLite writer-lock 测试补证；下一批聚焦 compatibility cache 更新与固定 WINDOW recipient snapshot 的动态交互边界，并继续 ACK receipt/Fragment ingress 及真实网络/OEM证据。



## 0.40.28 Registry-admission marker 第二 SQLite transaction 与 Listener revoke 真实锁竞争验证（2026-12-07）

**测试设计修正**
- 首版尝试在 LanChatPathRegistry monitor 上建立屏障失败：LanChatDispatchContext.isCurrent() 内部会经 LanChatListenerRuntime.isCurrent() 查询 Registry Listener；持有 Registry monitor 会先挡住 Context 前置校验，而不是只挡住 recordVerifiedPeer()。
- 第二版尝试在 upsert 后持有 Registry monitor也失败：同一个 Context current 检查仍需进入 Registry monitor，worker 未到达目标调用。两次失败均为测试屏障设计错误，不构成产品代码失败证据；对应 commits 0b10a61、145a470 保留在隔离分支历史。
- 最终采用真实 Store 事务隔离：先显式完成 upsertPeer() 和当前 Listener 的 recordVerifiedPeer()；第二个 SQLite connection 持有 writer transaction；独立 worker 调用真实 LanChatStore.markPeerRouteRegistryAdmitted() 并在 SQLite 写锁处等待。

**真实并发序列与结果**
1. 当前 Owner/Listener Lease 有效，peer endpoint/path/generation/service instance 已写入，Registry Route 已准入。
2. 第二连接持有 SQLite writer lock；markPeerRouteRegistryAdmitted() 在独立 worker 内进入真实方法并受阻。
3. 测试在 marker transaction 提交前撤销精确 LanPathResourceOwner 并移除精确 LanChatListenerRuntime.Lease。
4. 释放 SQLite writer lock；marker CAS 在 revoke 后成功提交，DB verified_route_admitted=1。
5. 断言旧 Registry binding 仍为空、旧 LanChatDispatchContext stale、旧 Socket 的 isCurrentLanChatTargetBinding() 返回 false。durable admission marker 不会重建已撤销 Listener 的运行时发送权限。

**测试与 CI**
- 测试：TrackingServicePeerChallengeHandlerTest.durableRegistryMarkerTransactionMayCommitAfterListenerRevokeWithoutRestoringOldRoute()。
- 最终代码 SHA：22f70e09b3b04a73a2670016bc0b9ce6f1c6917b；后续仅文档提交至隔离分支 HEAD 33401fbc38cd54c4de81e053441de2103f25fbde。
- Run [47834069267](https://github.com/shua00/rebackmyphone3test/actions/runs/47834069267)：全部适用 jobs success；Android testDebugUnitTest、Debug APK、Release APK success；Python 650 tests / 1 skipped；Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 参考模型 success；Android Build 本次实际执行，没有被 path filter 跳过。
- 测试直接验证真实 LanChatStore 第二事务的锁等待/提交顺序；不是完整 peer.ack handler 在第二事务内部的端到端注入。已有 handler 测试继续覆盖 marker 后 Context stale 与 compatibility cache 更新；same-path replacement / changed-generation 语义继续由原测试覆盖。

**结论与边界**
- markPeerRouteRegistryAdmitted() 第二 SQLite transaction 的 commit-vs-revoke 竞态现已从“只模拟提交后状态”提升为“真实 SQLite writer-lock + revoke + 释放锁”的动态证据。
- 该测试证明 marker 可作为此前已完成 Registry admission 的 durable fact 在 revoke 后落盘；它不能使旧 Listener/Socket 重新 current，也不能单独授予 send authority。
- revoke 后 compatibility cache 更新仍只在此前已认证的 peer 身份范围内影响未关闭的 discovery window；既有静态调用链认为绝对 deadline / setTargets() transaction gate 阻止窗口关闭后新增 target。该语义仍应补一项动态 Store/window 联合测试，避免仅凭静态推导结束。
- 隔离测试提交：0b10a61、145a470 两次屏障设计失败；最终通过提交 22f70e0。失败均为测试未到达预期同步点，不是生产运行时代码缺陷。
- 生产 TrackingService.java、LanChatStore.java 未修改；无协议、DB schema、依赖或生产回灌。
- Stage 0 仍 IN_PROGRESS / DRAFT / NOT EXIT；TS-NET-01 整体仍 OPEN。



## 0.40.29 WINDOW recipient deadline 与 Store transaction gate 动态验证（2026-12-08）

- **目的：** 补齐 compatibility cache 更新可能晚于 Listener revoke 时，最终 Store 是否仍严格遵守消息创建时固定的 WINDOW 绝对截止时间的动态证据。
- **隔离测试：** `LanChatStorePersistenceTest.lateCompatibilityCandidateCannotExpandExpiredDiscoveryWindow`。通过真实 SQLite/LanChatStore 状态构造开放 discovery_pending 消息和已有目标；deadline 前 `setTargets()` 可增加候选且不延长 deadline；deadline 过期后再次提交候选为幂等 no-op，目标集合不扩张、deadline 不变。
- **CI：** 隔离 SHA `72f4c66e7e14496a5b66cedfb9fec1dcf25bd4a1`，Run [47916893507](https://github.com/shua00/rebackmyphone3test/actions/runs/47916893507) 精确匹配、8/8 Jobs success；Android testDebugUnitTest、Debug/Release APK、Python 650 tests / 1 skipped、双平台模拟器、Rescue2 参考模型、Windows Socket Binding 通过。
- **证据限制：** 测试直接验证 Store transaction gate，并非 compatibility cache → authenticated UDP handler → Store 的单一端到端竞态注入。既有 handler 测试证明 revoke 后 compatibility cache 更新不会恢复旧 Registry send authority；本节补足过期 deadline 的 Store 终态准入边界。
- **生产边界：** 本节只记录隔离测试证据；生产 TrackingService/LanChatStore runtime、协议、SQLite schema、依赖及配置均未修改。
- **状态：** Store deadline 子项 `ISOLATED_VERIFIED`；TS-NET-01 整体 OPEN，Stage 0 `IN_PROGRESS / DRAFT / NOT EXIT`。Stage 0 Exit 前不得开始 Framework Design Freeze；完整顺序为 `Stage 0 Exit → Framework Design Freeze → Implementation`。


## 0.40.30 Fragment continuation 撤销后旧 Socket 发送竞态证据边界（2026-12-08）

本节仅同步隔离分支审计结论，不表示生产运行时代码已修改或该风险已关闭。

- 已有测试证明：已接受的 Fragment 持久化可以在 Destroy 后完成；最终 Chat ACK 在 Service Epoch / ingress Lease 撤销后被抑制；ACK bitmap 持久化后，尚未提交到 Fragment Send executor 的迟到 continuation 会被拒绝。
- 尚无 TrackingService continuation 集成层动态测试证明：任务已通过初始 context 检查、在 Store 读取期间 Listener 被撤销后，旧 Socket 的实际 UDP send 计数仍为零。
- 源码最终发送链由 `LanChatPathDatagramSender` / `LanDispatchGate` 重新授权；此源码证据不能替代并发注入与 loopback UDP 接收计数。
- 隔离测试仓库发现现有 seam 不足以在 continuation 的 `loadPending()` 边界可靠插入 latch（sender 字段 final，`LanChatStore` final）。本轮不为测试而改生产运行时代码，也不接受仅检查 stale context 的弱测试。
- 后续必须分别验证：同路径 Socket 替换、跨 Generation 替换、旧任务的 Fragment ACK 与最终 Chat ACK 发送权限隔离；不得由 Service Destroy 测试外推覆盖。
- 证据记录：隔离仓库 `docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` §10。TS-NET-01 与 Stage 0 均未 Exit；Stage 0 Exit 后仍须先完成 Framework Design Freeze。


## 0.40.31 Resource Owner revoke 与最终 UDP sender gate 动态证据（2026-12-08）

仅同步隔离测试仓库证据；生产运行时代码未修改。

- 隔离测试新增 `TrackingServiceLifecycleTest.pathOwnerRevocationWhileFinalSenderWaitsOnPathGateSuppressesUdpSend`：真实 Service secondary Listener/Socket/Lease/DispatchContext；发送线程等待 Path read gate 时撤销精确 Resource Owner，释放 gate 后生产 sender 拒绝发送，loopback UDP receiver 实收 0 个数据报。
- 隔离代码 SHA：`cfa3723ff27ede1e51ff08c4c555bc5bef5ae89a`；CI Run [47924159684](https://github.com/shua00/rebackmyphone3test/actions/runs/47924159684) 8/8 Jobs success，Android unit tests 与 Debug/Release APK success，Python 650 tests / 1 skipped。
- 该证据关闭“最终 sender gate 在 Resource Owner 已撤销时仍可能实际发出 UDP 包”的窄项。
- 不代表 Fragment continuation 的 Store 读取中途撤销已完成端到端动态验证；同路径 Socket 替换、跨 Generation 替换，以及 Fragment ACK / 最终 Chat ACK 权限分离仍未关闭。详细证据边界见隔离仓库 `docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` §10–11。
- TS-NET-01 和 Stage 0 仍 OPEN / NOT EXIT。Stage 0 Exit 后必须先完成 Framework Design Freeze，再进入 Implementation。


## 0.40.32 Fragment continuation 撤销后旧 Socket 零发送集成验证（2026-12-08）

仅同步隔离测试证据；生产运行时代码保持只读。

- 隔离测试：TrackingServiceLifecycleTest.fragmentContinuationBlockedAtFinalDispatchGateCannotSendAfterLeaseRevocation。真实 Service secondary Listener/Socket/Lease/Owner/DispatchContext/LanChatStore；生产 authenticated Fragment ACK processor 持久化 ACK bitmap 并调度 continuation。
- 通过 Path Write gate 建立确定性屏障，确认 continuation 已通过初始 context 检查、完成 Store/target/bitmap 读取，并阻塞在 LanChatPathDatagramSender.send() / LanDispatchGate.dispatch()。撤销精确 Owner、移除旧 Lease、释放 gate 后，旧 Socket 保持打开但 loopback receiver 收到 0 个 Fragment 数据报。
- 测试直接调用生产 processAuthenticatedLanChatFragmentAck()，外层 HMAC packet decode 由既有 authenticated ingress 测试覆盖；因此证据针对已认证 ACK processor 后的 continuation TOCTOU，不夸大为单测试完整 HMAC ingress 全链路。
- 最终隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2；Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174) 8/8 Jobs success，Android unit tests、Debug/Release APK、Python、Windows Socket Binding、Linux/Windows simulator、Rescue2 reference model success。
- 同路径 Socket 替换及跨 Generation 替换的旧 Context 零发送、新 Context 可发送测试：SHA 61caa3cbee3a18ad3cdfced67e8f5ee9440a9e85，Run [47948420955](https://github.com/shua00/rebackmyphone3test/actions/runs/47948420955) 8/8 Jobs success。
- 本批没有生产运行时代码、协议、schema、依赖或 workflow 修改。上述均为隔离动态证据，不代替物理 LAN/OEM 网络矩阵。
- Fragment continuation 旧 Socket send-after-revoke 子项标记 ISOLATED_VERIFIED；TS-NET-01 仍 OPEN，Stage 0 仍 IN_PROGRESS / DRAFT / NOT EXIT。不得进入 Framework Design Freeze；顺序保持 Stage 0 Exit → Framework Design Freeze → Implementation。


## 0.40.33 ACK Receipt 的消息级持久化与旧 Listener 发送权限分离（2026-12-08）

仅同步隔离测试证据；生产运行时代码保持只读。

- AckIngressReceipt.matches() 绑定 messageId、peerId、ackType、fragmentIndex、Socket、Path Fingerprint、Listener Generation、Resource Lease ID、endpoint 与 RouteBinding。Receipt 只授权已接受 ACK 的消息级持久化，不授权旧 Listener route 或 UDP send。
- 既有 TrackingServicePeerChallengeHandlerTest.authenticatedAcksQueuedBeforeSamePathRebindPersistWithoutOldSocketAuthority 通过真实生产 packet handler 收到 HMAC Fragment ACK 与 chat.ack；两类 ACK 入队后撤销旧 Owner/Lease、注册同 Path Generation 的替代 Listener，再释放 ACK executor。Fragment bitmap 和 final target ACK 均持久化，replacement Context current，旧 CountingDatagramSocket.sendCalls=0；新 Context 正向控制成功。
- TrackingServiceLifecycleTest.destroyDrainsAcceptedAuthenticatedFragmentBeforeClosingStoreAndSuppressesFinalAck 另行证明 Destroy drain 可完成已接受 Fragment 持久化，但 Service Epoch/ingress Lease 撤销后 final chat.ack 被抑制。
- 上述测试包含在隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2 的 Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174)；8/8 Jobs success，Android unit tests、Debug/Release APK 通过。
- 结论：ACK Receipt 允许已接受 ACK 的消息级持久化，不恢复旧 Listener 发送权；与 §0.40.32 的 Fragment continuation final sender gate 零发送证据共同关闭本轮 ACK receipt / Fragment ingress 发送权限分离子项。生产 runtime 未修改；TS-NET-01 仍 OPEN，Stage 0 仍 IN_PROGRESS / DRAFT / NOT EXIT。


## 阶段 0 审计补充 0.40.34：Python 三服务生产 Baseline / Candidate 真实 Listener P0 Harness（2026-12-08）

### 一、源码身份与 Harness 结构

本批只处理 Python `chat.py`、`rescue2.py`、`server2.py` 的服务级 Listener 复现，不扩展 Android 或 TS-NET-02。

- 生产 Baseline：`shua00/rebackmyphone3` / `feature/lan-p2p-v2-only`，精确 HEAD `1570d632f6be86a7895ad95b401b49706b90c13e`。
- 隔离 Candidate：`shua00/rebackmyphone3test` / `test/ts-net-01-p0-ingress-lease-20261205`，Harness 代码 SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6`。
- Baseline fixture：测试仓库 `tests/fixtures/ts_net_01_python_baseline.json`，固定三个服务入口及其本地 Python 传递依赖 `lan_p2p_core.py`、`lan_p2p_network_paths.py`，每个文件均保留并验证 Git Blob SHA。
- 必须同时固定 `lan_p2p_core.py`：生产 Blob `4a88d97316b09e64662001592de1b902d457549c` 与 Candidate Blob `1428a74472e6c152539a2e1c3f3d0e6cf322f373` 不同。只固定三个服务脚本会让 Baseline 从 Candidate 导入不同 Dispatcher/生命周期实现。
- 同一 `PythonRealServiceP0IngressLeaseAuditTests` 分别对 Baseline 和 Candidate 运行；真实子进程、UDP Socket、SQLite 临时库、loopback receiver。Baseline 解包前校验源码 Blob SHA。没有 mock bind 成功，没有从可变 branch 运行 Baseline。

### 二、服务级结果

| 项目 | Baseline / Candidate 结果 | 结论 |
|---|---|---|
| P0-1 / 1b | 三服务真实 UDP/SQLite 复现旧 Message lane endpoint 覆盖；P0-1b 进一步复现旧任务将 nonce-verified active endpoint 覆盖回旧地址并降级 suspect | 已在固定生产源码快照和 Candidate 上复现 |
| P0-1c | 三服务旧 Listener challenge nonce 可在新 Listener bind 后被接受并激活 route | 已复现；challenge 缺少 Listener Generation / Socket Owner 绑定 |
| P0-2 | Server2 recvfrom 故障退避期间 health 仍返回 HTTP 200、ready=true、udp_status=listening | 已复现；只针对 Server2，不外推到 chat/Rescue2 |
| P0-3 | chat/Rescue2/Server2 v2 与 Server2 legacy 在退避期间仍可使用全局旧 Socket；loopback receiver 收到消息 | 已复现；说明 Socket 发布引用仍可用，不自动证明 sendto 应被禁止 |
| P0-4 | 旧 Dispatcher 任务在 Listener 重建后继续完成 durable claim，并尝试通过已关闭旧 Socket 发送 ACK | 已复现；ACK 成功送达未证明 |
| P0-5 | 在三服务真实 bind 后、Recovery Worker 启动调用内部设置屏障；Socket 已发布，Rescue2 UDP_OK=false、Server2 UDP_LISTENING=false，发送入口仍可用该 Socket 向真实 loopback receiver 发送 chat.message | 已复现；Socket published 与 Listener ready 是不同状态 |

P0-5 是状态语义证据，不应直接定性为产品缺陷：Socket 已经成功 bind，因此 outbound send 可能独立于 inbound receive readiness。当前发送入口主要依赖全局 Socket 引用，而不依赖 Rescue2/Server2 readiness 标志。后续框架设计必须明确是否区分 `tx_usable` 与 `rx_ready`，不能简单地把 `UDP_OK/UDP_LISTENING` 作为所有发送操作的总闸门。

P0-5 屏障位于 Recovery Worker 启动调用内部、异常抛出之前；没有证明该启动异常发生后整个 backoff 期间旧 Socket 仍保持发布。P0-3 单独覆盖正常 Listener 启动后 recvfrom 失败的 backoff 窗口。

### 三、CI 与证据边界

- 隔离代码 SHA：`07aadce80e2657de1951daeb0d9ff54adaff57b6`。
- Run [47982911095](https://github.com/shua00/rebackmyphone3test/actions/runs/47982911095)：8 Jobs 中 7 success，Android Build 按路径过滤 skipped；Python 652 tests / 1 skipped。Baseline wrapper、P0-2、P0-3、P0-5 均通过。最终代码提交还修正了 P0-4 用例的 `TS_NET_SOURCE_ROOT` 选择；P0-4 现在也由同一套用例真正运行固定生产 Baseline，最终 Run 中 P0-4 与 Baseline wrapper 均通过。最终代码同时将 P0-5 用例名调整为 `test_p0_5_published_socket_is_sendable_before_listener_readiness`，明确该测试只覆盖 Worker 启动完成前的发布窗口，不声称覆盖异常后的完整 backoff。
- 隔离审计报告：`docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` §14；生产治理事件：GOV-2026-12-08-005。
- 证据是固定生产源码快照在隔离 CI 的真实 loopback/SQLite 服务级验证，不是物理 LAN、多网卡、Armbian systemd、Android OEM 或真机现场验收。
- 本批只改隔离测试仓库 fixture/测试代码及生产治理文档；生产运行时代码、生产测试、协议、SQLite schema、依赖和 CI workflow 未修改。

### 四、下一步最小修复边界讨论（尚未授权实现）

1. **Peer endpoint / challenge：** Dispatcher 任务必须携带不可变 ingress context（Listener Generation、Socket Owner/Lease、endpoint/path identity）。旧任务可按既有准入规则完成已接受消息的幂等 durable claim，但不得在 generation 失效后更新 Peer endpoint/trust state，也不得激活旧 challenge。不能用“关闭整个 Dispatcher”替代该隔离，否则会丢失已准入任务的持久化进度。
2. **ACK 发送：** durable commit 与 ACK send authority 分离。旧任务是否可以完成消息存储，与它是否仍有权使用捕获的旧 Socket 是两个独立判定；最终 send 必须对精确当前 Socket Lease/Generation 做 O(1) 校验，并使校验与单次 sendto 的授权边界可线性化。
3. **Server2 health：** 将 process liveness、DB readiness、UDP RX readiness、UDP TX capability 分开报告。recvfrom 失败应在进入退避时立即反映 RX degraded；health 不应仅依赖在 finally 才更新的布尔值。动态健康端口测试已移除固定 8081 冲突导致的环境 skip。
4. **Socket 发布语义：** 明确 bind 成功后的 TX 可用性是否允许先于 RX Listener 完整 ready。若允许，应暴露独立 TX/RX 状态并保证 socket lease 仍 current；若不允许，必须有明确发送门禁，而不是依赖未被发送入口读取的 readiness bool。
5. **资源成本：** 优先复用现有 Dispatcher、generation、Socket owner/lease；每个任务附加一个小型不可变 context 与 O(1) generation check，不新增常驻线程或周期扫描。任何 gate 不得包住 SQLite、分片窗口、重试 sleep 或长耗时操作。

### 五、反方观点与验收标准

- 反方观点：recvfrom 失败不必然意味着 UDP Socket 的 TX 方向也失效；禁止所有发送可能降低可用性。验收必须证明“旧 Listener 退役后的 Socket 不再具备旧 ACK/路由更新权限”，不能简单把“任何 RX 错误后 sendto=0”作为唯一正确答案。
- 反方观点：generation 检查如果放在整个 Dispatcher admission 之前，可能丢弃已合法准入且应持久化的消息；应分别定义 durable side-effect、Peer route mutation 和 network ACK 三种权限。
- 最小验收：P0-1b/P0-1c 的旧 ingress/旧 challenge 不再覆盖或激活当前 Peer route；P0-4 允许已准入 durable claim 按策略完成，但旧 Socket ACK 发送计数必须为 0；P0-2 health 在 RX failure/backoff 明确 degraded，恢复后才 ready；P0-5 的 TX/RX 状态语义有正反向测试；所有测试在固定 Baseline 与 Candidate 上可重复，且不引入常驻轮询、额外线程或不受控资源增长。
- **当前决策：** 以上为修复边界讨论与验收候选，不是生产实现授权。本批不修改生产运行时代码。TS-NET-01 整体仍 OPEN，Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；Stage 0 通过后必须先进行 Framework Design Freeze，再讨论阶段 1。

## 0.40.35 Python 三服务 shutdown P4-15 服务级故障注入与隔离修正（2026-12-08）

**精确候选身份与 CI**
- 测试仓库隔离分支：`shua00/rebackmyphone3test` / `test/ts-net-01-p0-ingress-lease-20261205`。
- P4-15 最终代码/测试 SHA：`0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`。
- Run [48027387023](https://github.com/shua00/rebackmyphone3test/actions/runs/48027387023) 的 head_sha 精确匹配；workflow success，7 Jobs success，Android Build skipped（路径过滤），Python 659 tests / 1 skipped。
- 测试候选 Blob：chat.py `5ff1b05f1acebae64d0af3a2f44704e31560e8d2`；rescue2.py `1c9826f1f20eb7769cdc2897cf6a7402c7a3e217`；server2.py `c4ce7193c4b972feb6512cc56dfa371fcfa817a6`。生产对应 Blob 不同，未同步。

**服务级动态结果**
1. Rescue2 双 SIGTERM：第一次 SIGTERM 已进入 Dispatcher drain 后再发第二次；旧 handler 二次抛出 KeyboardInterrupt，子进程退出码 -2；one-shot interrupt 修正后通过。
2. chat 活动 HTTP handler + 真实 Recovery Worker：SIGTERM 期间等待主线程中的活动 handler 正常返回；Recovery Worker join 后退出。
3. Rescue2 活动 HTTP handler + 真实 Recovery Worker：确认 daemon request thread 会在 server_close 后被遗弃；修正为非 daemon request thread + block_on_close，活动 handler 完成后再退出；Recovery Worker join 后退出。
4. Server2 health/UDP bind 冲突：health TCP 和 UDP 端口被外部占用时，主 TCP 服务仍运行；SIGTERM 后 health/UDP Worker 退出。
5. Server2 SQLite EXCLUSIVE writer lock：schema 初始化阻塞 UDP startup Worker；有界 join 后 Worker 仍存活，shutdown report 修正为如实标记 timed_out。
6. Dispatcher drain timeout + 真实 UDP Socket：in-flight handler 阻塞导致 drain 超时后，仍撤销发送并关闭真实 Socket；报告保留 timed_out=true。

**结论与剩余边界**
- P4-15 证明三服务基础 shutdown、活动 HTTP handler drain、Recovery Worker 退出、secondary bind failure 关闭和资源存活报告的隔离自动化子项通过，状态为 `ISOLATED_VERIFIED_WITH_FOLLOWUP_OPEN`。
- SQLite lock 用例只证明 report 能识别仍存活 Worker，不代表可强制终止阻塞 SQLite 调用；Rescue2 block_on_close 和 chat 同步 HTTP handler 在请求永不结束时的硬停止上界仍未证明。
- Listener rebind 时旧 Socket 与已排队 Dispatcher 任务的 generation/所有权交接仍未验证；不得把进程 shutdown drain 测试外推为 rebind 正确。
- Armbian systemd 的真实 SIGTERM、KillSignal、TimeoutStopSec/StopTimeout、日志与实际退出时间仍待设备部署验证。
- 本批只修改测试仓库隔离 runtime/tests；生产 runtime/tests/protocol/schema/dependencies/workflow 未修改。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

**下一步（当前待办）**
1. 先为 Listener rebind / old Socket / queued Dispatcher task 建立服务级故障注入，区分 durable claim、Peer route mutation 和 ACK send authority；不得以关闭整个进程级 Dispatcher 代替路径代际隔离。
2. 在隔离测试环境验证 Armbian systemd StopTimeout；如果暂时无法访问设备，明确标记 NOT VERIFIED，不用 Linux 子进程 CI 代替。
3. 继续遵循 Stage 0 只读与退出门槛；本节通过不构成 TS-NET-01 Exit，不授权生产同步。Stage 0 Exit 后先 Framework Design Freeze。

## 阶段 0 审计补充 0.40.36：Python 三服务真实 Listener Harness shutdown / hard-stop 证据收敛（2026-12-09）

### 一、精确隔离候选与 CI

- 生产权威分支：shua00/rebackmyphone3 / feature/lan-p2p-v2-only；本批开始核验时 HEAD 为 f49c7e4367acc836439ae85d94f6bd7291798bc4。本节记录提交 271ec7d523605ed12dd1ab7161868c2d00501079 及后续仅校准 SHA 口径的文档提交均为 docs-only；不改变被测运行时代码与测试身份。本批未修改生产运行时代码、生产测试、协议、schema、依赖或 workflow。
- 隔离测试分支：shua00/rebackmyphone3test / test/ts-net-01-p0-ingress-lease-20261205；本批最终测试代码 SHA：5bd73065267753ecbdc867d88ee4063d109eaa59。
- Run [48219618284](https://github.com/shua00/rebackmyphone3test/actions/runs/48219618284)（#307）：chat.py / rescue2.py hard-stop Candidate 与固定生产 Baseline wrapper 通过；Python 661 passed / 1 skipped。
- Run [48220294568](https://github.com/shua00/rebackmyphone3test/actions/runs/48220294568)（#308）：Server2 永久 SQLite schema lock Worker 探针通过；Python 662 passed / 1 skipped。
- Run [48220504264](https://github.com/shua00/rebackmyphone3test/actions/runs/48220504264)（#309）：Server2 永久 HTTP Executor Worker 外部强制终止探针通过；Python 663 passed / 1 skipped。
- 三轮 CI 的其余非 Android jobs 均成功；Android Build 按路径过滤 skipped。每个 Run 均对应各自精确提交，不能把 Run #309 的结果回填为此前提交的 CI。

### 二、三服务 shutdown / hard-stop 证据

1. **chat.py / rescue2.py：** 对真实 HTTP Listener 注入永久阻塞 Handler。Candidate SIGTERM 后仍存活，父进程模拟 supervisor 强制终止并验证进程与 TCP/UDP 端口释放；固定生产 Baseline wrapper 按其历史真实入口启动，验证 OS 默认 SIGTERM，不假设 Baseline 存在当前 _run_service()。
2. **server2.py SQLite：** 父进程持有 SQLite BEGIN EXCLUSIVE，真实 UDP startup Listener 在 schema migration 中等待锁。SIGTERM 后 shutdown report 保留 timed_out=true 和存活 UDP Worker，main TCP / health TCP / UDP Socket 均关闭，daemon Worker 不阻止进程按有界路径退出。
3. **server2.py Executor：** 真实 TCP accept loop 将永久阻塞 Handler 提交到 ThreadPoolExecutor；SIGTERM 后报告未完成 Executor 工作且进程仍存活；父进程执行模拟 supervisor SIGKILL，确认进程退出和 TCP/UDP 端口释放。
4. **Listener rebind 组合：** 既有隔离提交 e67ff1bf42ba331b642103291cbe8b7565037416 / Run #300 已在 chat.py、rescue2.py、server2.py 三服务上，把旧 Message ingress、Listener rebind、新 endpoint nonce 验证和旧任务释放放在同一确定性场景中，复现旧任务将 active endpoint 覆盖回旧地址并降级 suspect。

### 三、证据等级与未关闭边界

- 本批是隔离 Linux CI 中真实 Python 子进程、TCP/UDP Socket、SQLite 临时库和 loopback 的服务级证据；不是物理 LAN、多网卡、Android OEM、Armbian systemd 或部署主机验收。
- chat.py / rescue2.py hard-stop 探针同时运行固定生产 Baseline 与 Candidate；本批 Server2 SQLite lock / Executor hard-stop 新探针运行在 Candidate，不能外推为 Server2 固定 Baseline 的 shutdown 对照结论。
- 父进程 proc.kill() 仅模拟外部 supervisor 的进程级强制终止能力；Armbian systemd 的 KillSignal、TimeoutStopSec、SendSIGKILL、实际 stop 时间、日志和进程树仍为 NOT VERIFIED，本批未连接主机。
- 该结果关闭的是 Python 三服务真实 Listener Harness 的本批隔离 shutdown/hard-stop 子项，不等于 TS-NET-01 整体完成。Stage 0 的 TrackingService 全调用图、统一 Snapshot/Desired-Actual 缺口、Transfer/Peer Route/Retry 及 API/OEM/真实 AP 广播等审计线仍需按 §7 退出门槛核实。
- 当前状态保持：TS-NET-01 OPEN；Stage 0 IN_PROGRESS / NOT PASSED / NOT EXIT。不得进入 Stage 1 或修改生产运行时代码。Stage 0 Exit 后先完成 Framework Design Freeze，再讨论下一阶段；任何生产同步均须另行明确授权。
- 隔离仓库 shutdown 详细证据见 docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md §16；P0 ingress/rebind 组合证据见隔离 Harness 记录及 Run #300。

## 阶段 0 审计补充 0.40.37：TrackingService 网络观察器注册/销毁调用链静态核对（2026-12-09）

### 一、源码身份与入口

- 当前生产分支：feature/lan-p2p-v2-only；本节读取的 TrackingService.java Blob 为 8be30a62c67033284ff141fd04ce508866f11101，与既有审计快照一致。
- 网络观察器注册入口有两个调用点：启动线程 startupThread（约 L882、L946）调用 registerNetworkCallback()；maintenanceExecutor 中的 selfHeal()（约 L1552、L1582-L1585）在任一 callback 字段为空时再次调用。
- selfHealInFlight 只合并 selfHeal() 之间的并发，不与 startupThread 的初始注册建立共同互斥。registerNetworkCallback() 本身没有 registration lock/state enum。
- registerLanHotspotStateReceiver() 当前仅由 startupThread 调用；函数内先检查 serviceDestroyed/字段为空，注册后发布字段，再检查 serviceDestroyed 并在销毁竞态时主动 unregister。它与 network callback 注册的并发保护并不对称。

### 二、已确认的观察器语义

1. 默认网络观察器：API 24+ 使用 registerDefaultNetworkCallback；API 21–23 使用带 NET_CAPABILITY_INTERNET 的 NetworkRequest。onAvailable/onLost/onCapabilitiesChanged/onLinkPropertiesChanged 触发 peer-route-refresh，并以 Handler 800–1500ms debounce 触发 network-refresh。
2. 独立 Wi-Fi 观察器：NetworkRequest 只要求 TRANSPORT_WIFI、不要求 INTERNET capability；相同四类事件触发 wifi-lan-refresh，因此 Wi-Fi 无互联网仍有独立观察入口。
3. 注册按一对观察器处理：如果任一半缺失，先注销现有非空半边，再重新注册；任一注册异常时 catch 中分别尝试 unregister 两边并清空字段。
4. 热点 Receiver 监听 WIFI_AP_STATE_CHANGED 与 TETHER_STATE_CHANGED；只触发完整 PathSet 刷新，不直接解析 AP interface identity，也不依赖 OEM 私有 extras。API 33+ 使用 RECEIVER_NOT_EXPORTED。
5. onDestroy 先关闭 Service Gate、设置 serviceDestroyed 并撤销 Path Owners；随后关闭 Transfer/Chat 资源、关闭 Executor、移除 Handler 回调，最后 unregister 两个 NetworkCallback。服务销毁后维护任务入口会检查 serviceDestroyed。

### 三、静态风险与未知项（未宣称已动态复现）

- **R-REG-1：启动与自愈注册并发。** startupThread 与 selfHeal maintenance worker 可并发进入 registerNetworkCallback()；函数会分别改写两个 callback 字段、注销/注册系统观察器，但没有共同锁。交错执行可能留下未被字段引用的旧 callback 注册，或使字段所指的一对与系统实际注册集合不一致。当前是由调用图和缺少互斥推导的竞态候选，尚无动态复现。
- **R-REG-2：Service Destroy 与注册竞态。** registerNetworkCallback() 没有入口 serviceDestroyed 检查，也没有注册完成后的 serviceDestroyed 复核/unregister；onDestroy 则在 teardown 末尾读取字段并注销。若注册与销毁交错，存在注册晚于 teardown 注销的候选窗口。与热点 Receiver 的“发布后复核 serviceDestroyed”形成实现差异。尚无动态复现。
- **R-REG-3：销毁时双 callback 注销异常短路。** onDestroy 将两个 unregister 调用放在同一个 try 块；若第一个调用抛异常，第二个不会执行。该路径需要结合 callback 实际注册状态和平台异常验证，不能直接断言发生泄漏。
- **观察器注册失败的回滚路径已有局部保护**，但不能替代注册并发与 Service Destroy 交错验证；不建议仅凭静态代码就新增 lock 或改生命周期，因为需要先确定 startup/self-heal 调用线程、回调重入和系统注册语义。

### 四、网络路径刷新调用图补充

- refreshLanChatListenerPathPlan() 的直接调用来源：startupThread 初始 seed、refreshWifiLanTransport()、用户触发 refreshLanTransferDiscoveryNow()、hotspot/tethering Receiver。
- refreshWifiLanTransport() 的调用来源：Wi-Fi NetworkCallback 四类事件，以及 send-path-validation 在发现 Wi-Fi fingerprint 不一致时排队触发。它会依次执行 Chat PathPlan reconcile、Transfer TCP/Pairing/Discovery refresh、再计算 Wi-Fi fingerprint；这不是纯读取函数，而是可能引起多业务资源副作用的协调入口。
- refreshLanTransferTcpListener() 的调用来源：startup seed、Transfer feature toggle、credentials update、refreshWifiLanTransport()、用户刷新、hotspot/tethering Receiver。函数内部先刷新 Pairing Host 与 Discovery，再刷新 TCP Listener；它自己重新获取 currentLanTransferPathSet()。
- 因此，普通数据发送路径的 fingerprint 校验可间接触发 Chat 与 Transfer 全路径刷新；一次 Wi-Fi 事件还可能由独立 peer-route-refresh 与 wifi-lan-refresh 两个合并 key 分别读取状态。该结构已在历史审计中标记为重复快照/多入口副作用风险；本节补齐了调用来源，不把它误称为周期扫描，也未证明现场发生性能退化。

### 五、阶段状态与下一步

- 本节只做生产源码静态核对，没有修改 TrackingService、Android tests、生产 runtime、协议、schema、依赖或 CI。
- 下一步应在隔离环境为 R-REG-1/R-REG-2 建立可控注册器/Service Destroy 交错测试，验证实际注册集合和回调撤销；在证据出现前将其保持为 STATIC_RISK / NOT DYNAMICALLY VERIFIED。
- Stage 0 正式退出仍需完成 §7 / §0.40.36 列出的完整 Android Path/Transfer/Peer Route/Retry 调用链、Android↔Python 字段差异、Server2 stale report/instance/TTL 以及资源预算测量方案；本节不改变 TS-NET-01 OPEN、Stage 0 IN_PROGRESS / NOT PASSED / NOT EXIT 的状态。不得进入 Stage 1 或修改生产运行时代码。

## 阶段 0 审计补充 0.40.38：Server2 设备 IP 来源、报告乱序与 UDP 候选 TTL 静态核对（2026-12-09）

### 一、字段来源与用途

本节依据生产 server2.py Blob 72b4709d5a78583af022e0e034a161dc44978d91 静态核对；没有执行 HTTP/UDP 请求或修改运行时代码。

| 字段 | 当前来源/写入 | 当前用途与边界 |
|---|---|---|
| source_ip | HTTP handler 的 client_addr[0]；写入 reports.source_ip 和 ALL_DEVICES_STATUS | 代表 Server2 看到的 HTTP TCP 对端。经 Cloudflare/反向代理时可能是代理地址，不是设备 LAN 地址。resolve_device_udp_route() 不使用它，但 resolve_target_devices() 和 /api/cmd_status 的候选/展示仍包含它 |
| udp_source_ip | UDP listener 收到并处理 chat.message，或 fragment 重组完成时取 addr[0]；HTTP report 更新时保留旧值 | 是实际 UDP 数据报来源观察值；resolve_device_udp_route() 只从此字段返回远端单播候选。该字段不等同于 Peer Directory 的 active RouteBinding，也不保证是当前地址 |
| local_ip | Android report 的 network.local_ip 自报字段；save_report() 写入 reports.local_ip，HTTP 状态更新另存同名字段 | 用于设备网络信息展示和 last_valid_ip 候选；resolve_device_udp_route() 当前不直接使用它作为 UDP 单播目标 |
| last_valid_ip | HTTP report 更新时按 local_ip、之前 udp_source_ip、之前 last_valid_ip 的顺序选取第一个非 loopback/link-local/unspecified 地址 | 是合并后的 last-known 展示字段；不是已认证 Peer 路由，且当前未见 per-device TTL 或实例代际检查 |
| get_local_ip() cache | Server2 自己的 _detect_local_ip() 结果，进程级 TTL=300 秒 | 是 Server2 本机出口/绑定辅助地址缓存，不是设备 udp_source_ip / last_valid_ip 的 TTL |

### 二、报告写入顺序与状态覆盖

- Batch 与 single HTTP report handler 都在服务端接收时覆盖 data.received_at = now_ms；随后先执行 save_report()，再在 state_lock 内读取 prev_info、保留 prev_udp_ip、合并部分旧字段，最后整体替换 ALL_DEVICES_STATUS[dev_id]。
- save_report() 的 queue_id 查重用于同一报告幂等，不构成同一设备报告的单调序列/版本门禁。数据库 reports.timestamp 使用设备 timestamp（经范围校验），但当前内存状态替换前没有按设备 timestamp、uptime_ms、boot/instance ID 或 report revision 拒绝旧报告。
- Server2 主 HTTP 服务使用 ThreadPoolExecutor(max_workers=15)，同一设备的两个 HTTP 请求可以并发处理。若较新的报告先完成 save_report 与状态发布，较旧报告随后完成并整体替换状态，旧 network/local_ip/battery 等字段可能覆盖新状态；其 received_at 又被设置为较晚的服务端接收时间。当前属于源码可推导的乱序覆盖风险，尚未通过真实并发故障注入复现。
- 设备 uptime_ms 会进入报告持久化数据，但当前未用于 ALL_DEVICES_STATUS 的新旧判断；本节未发现用于报告状态合并的显式 device_instance_id / boot_id / monotonic report sequence 字段。

### 三、UDP 地址新鲜度与跨网发送边界

- resolve_device_udp_route(info, server_ip) 只校验 udp_source_ip 是有效 IPv4（非 loopback/link-local/multicast/unspecified），不读取 received_at、offline_alerted、Peer Lease TTL 或网络代际；返回值是 observed UDP target，不是同子网 LAN target。
- /api/control 的 smart_send() 将 observed_udp_target 放入 remote_ips，在包预算允许时对该地址执行单播；因此旧 udp_source_ip 即使长期未更新，仍可能成为跨网发送候选。
- offline_detector 每 300 秒读取 received_at，超过业务失联阈值后设置 offline_alerted 并排队 force_report/restart_udp；当前该分支不清除 udp_source_ip，也不为该字段设置过期时间。业务离线告警与 UDP endpoint lease 是两个不同概念。
- HTTP report 的 source_ip 明确不能替代 UDP 来源地址；但 resolve_target_devices() 与 /api/cmd_status 仍把 source_ip 放入候选/展示集合，可能把代理地址用于管理台 IP 匹配或呈现。是否产生错误设备选择需独立动态验证，不能直接等同 UDP 路由污染。
- 目前可确认的 TTL=300 秒只作用于 Server2 自身 get_local_ip() 缓存，不能作为设备 udp_source_ip 已实现 TTL 的证据。

### 四、待隔离验证的最小矩阵

1. **HTTP 代理来源隔离：** 以 HTTP client_addr=proxy IP、network.local_ip=device LAN IP、既有 udp_source_ip=旧地址发报告；分别检查 reports DB、ALL_DEVICES_STATUS、resolve_target_devices()、cmd_status 展示和 resolve_device_udp_route()，确认每个字段用途没有串用。
2. **报告乱序：** 对同一 device_id 并发提交两份不同 network/local_ip/uptime_ms 的报告，用 barrier 控制 save_report 与状态发布顺序；记录数据库写入顺序、内存状态最终值、received_at 和 queue_id 幂等结果。
3. **设备重启/实例代际：** 先提交较高 uptime_ms，再提交 uptime_ms 重置的新实例报告；反向再释放旧实例延迟报告，观察当前是否会被旧实例覆盖。当前没有显式 instance ID/monotonic revision 门禁的静态证据需由服务级测试确认。
4. **UDP 来源过期：** 从 UDP 地址 A 发真实认证 chat.message，推进服务端 received_at 超过 offline threshold，触发 offline_detector；在不再收到 UDP 的情况下检查 resolve_device_udp_route() 与 smart_send() 是否仍将 A 当作候选。再从新地址 B 发 UDP 消息，验证候选更新。
5. **字段来源混合：** 分别改变 source_ip、local_ip、udp_source_ip，确认 HTTP 代理地址不会变成 UDP 单播目标，设备自报 local_ip 不会未经握手升级为可信 Peer Route。

这些用例应先作为固定生产 Baseline characterization，再在隔离 Candidate 重跑；本轮不预设修复策略、不修改生产测试/运行时代码/协议/schema。任何后续修复都需先明确：展示 IP、设备选择 IP、UDP observed endpoint、已验证 Peer Route 的不同语义与各自 TTL。

### 五、阶段状态

- 本节关闭的是字段静态来源盘点的一部分，不是乱序/实例/TTL 动态验收。
- Stage 0 Exit 条件 §7 / §0.40.36 第 4 项仍未满足；待隔离故障注入与双端 Peer/ACK 字段矩阵完成后，再将结论归类为源码事实、动态复现、待验证推断或未知。
- TS-NET-01 保持 OPEN；Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。不得进入 Stage 1 或修改生产运行时代码。

## 阶段 0 审计补充 0.40.39：Server2 IP provenance helper Baseline / Candidate characterization（2026-12-09）

### 一、精确测试身份与 CI

- 隔离仓库：shua00/rebackmyphone3test / test/ts-net-01-p0-ingress-lease-20261205。
- 新增测试文件提交：300d71c176f0bd61df3451d0b920ea0ed36f973f；Baseline wrapper 纳入提交：30bbcbd45d3bdd8def8a31836f27298982a87f36。
- Run [48221424613](https://github.com/shua00/rebackmyphone3test/actions/runs/48221424613)（#310）对应测试文件首提交，workflow success。
- 最终 Run [48221442636](https://github.com/shua00/rebackmyphone3test/actions/runs/48221442636)（#311）head_sha 精确匹配 30bbcbd45d3bdd8def8a31836f27298982a87f36；workflow success，Python 667 passed / 1 skipped，其他非 Android jobs success，Android Build skipped。
- PythonProductionBaselineHarnessTests 已把 Server2IpProvenanceTests 加入固定生产 Baseline 子进程命令；该 wrapper 与 Candidate 全量套件均通过。因此以下 helper characterization 在固定生产 Baseline 和 Candidate 上均通过。

### 二、已验证的当前行为

1. 只有 HTTP source_ip、设备自报 local_ip、last_valid_ip 时，resolve_device_udp_route() 不把这些字段当作 UDP observed endpoint。
2. 即使 udp_source_ip 对应的 received_at 极旧且 offline_alerted=true，resolve_device_udp_route() 仍返回该地址作为 observed UDP candidate；当前 helper 不执行 per-device TTL/freshness 检查。
3. loopback、link-local、multicast、unspecified UDP source 地址被拒绝。
4. 有效 udp_source_ip 即使与 Server2 本地子网不同，也作为 remote observed candidate 返回；helper 本身不做子网归属或 Peer Route lease 校验。

### 三、证据边界与后续缺口

- 这是 helper 级 Baseline/Candidate characterization，不是完整 HTTP report / UDP listener / /api/control 端到端动态验证。
- 尚未验证：同一设备并发 HTTP 报告乱序后 ALL_DEVICES_STATUS 的最终覆盖；设备重启/uptime_ms reset/实例代际；offline_detector 触发后 smart_send 是否仍实际向过期 udp_source_ip 发包；resolve_target_devices() 对代理 source_ip 的误匹配；Peer Directory active/suspect/expired 状态与该管理 UDP 发送路径的关系。
- 以上仍按 §0.40.38 的五项矩阵分批验证；不把 helper 返回值直接等同于最终网络可达性或已认证 Peer Route。
- 本批只修改隔离测试仓库测试文件与 Baseline wrapper、生产权威计划文档；没有修改生产 server2.py、Android/Python runtime、生产测试、协议、schema、依赖或 CI workflow。
- Stage 0 Exit 条件 §7 / §0.40.36 第 4 项仍未满足；TS-NET-01 保持 OPEN，Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。不得进入 Stage 1 或修改生产运行时代码。


## §0.40.40 Server2 IP provenance / report-ordering Candidate 集中修复批次（2026-12-09）

### 执行边界与源码身份

本批按“先隔离测试仓库实现、固定生产 Baseline 对照、Candidate 验收，再讨论生产移植”的顺序执行。生产运行时代码仍冻结。

- 生产仓库：`shua00/rebackmyphone3`
- 生产分支当前 HEAD：`221a8b1e74d43282f7ad3aaa683f0ac46800d534`
- 固定生产 Baseline：`1570d632f6be86a7895ad95b401b49706b90c13e`
- 生产当前 `server2.py` Blob：`72b4709d5a78583af022e0e034a161dc44978d91`（仍与固定 Baseline 一致）
- 隔离 Candidate 仓库：`shua00/rebackmyphone3test`
- Candidate 分支：`candidate/ts-net-01-server2-ip-provenance-20261209`
- Candidate HEAD：`ce41c7088d8732b33082c81885d3c868654effac`
- Candidate `server2.py` Blob：`78e2fd8d7dd0dfebe0086584367359b6832090f8`
- Candidate 的直接修复基点：`30bbcbd45d3bdd8def8a31836f27298982a87f36`

注意：Candidate 基点已包含此前独立的 Python shutdown/lifecycle Candidate 改动。后续若获准移植，只能以 `30bbcbd...da2e5cf` 的差异为本批输入，不能把 Candidate 整个 `server2.py` 覆盖到生产仓库。

### Candidate 已实现的集中修复

1. HTTP `source_ip` 仅保留为 HTTP TCP 对端来源记录，不再进入设备 IP 匹配、UDP 路由候选或设备 IP 展示候选。
2. UDP 实测来源增加独立的 `udp_source_received_at`；暂定 10 分钟有效期。缺少观测时间、未来时间、过期或已标记离线时，拒绝作为 UDP 单播候选。
3. 单条与批量 HTTP 报告共用原子状态发布函数。旧报告仍可完成持久化，但不能在较晚完成时回退在线状态。
4. 报告排序只采用有效设备毫秒时间戳；`uptime_ms` 仅作同时间戳的次级判定。UDP-only 状态的通用 `received_at` 不再冒充设备报告时间。
5. 秒级时间戳、无效时间戳和超过服务端接收时间 24 小时的未来时间戳不作为排序键。当前协议没有稳定 boot/instance ID；设备重启后若设备时钟回拨，旧时间戳将保守拒绝，不能据此自动确认新实例。
6. 不修改协议、数据库 Schema、依赖、Android 运行时代码。

### Candidate 验收证据

- GitHub Actions Run `#323` / `48224693501`：成功。
- Python：**677 passed / 1 skipped**。
- 其他非 Android 检查成功；Android Build 按路径过滤 skipped。
- 固定生产 Baseline 差分测试已纳入 Python 主测试。
- 真实 HTTP Listener 并发乱序测试：旧请求在数据库提交后被 barrier 暂停，新请求先发布；Baseline 复现旧状态覆盖，Candidate 保留新状态。
- 真实 `POST /api/control` Listener 测试：使用新鲜 UDP 观测时保留远端单播候选；过期且 offline 的观测在 Candidate 中不再进入远端单播，仍保留广播回退。
- 辅助测试覆盖 HTTP source_ip / local_ip / udp_source_ip 字段隔离、UDP TTL、设备时间戳有效性、uptime 同时间戳 tie-break 和 reboot 后新时间戳。

### 证据边界与尚未完成事项

- /api/control 动态测试通过真实 HTTP Listener 验证 send-target 选择；另有真实 UDP Listener ingress 测试发送 authenticated chat.message，并检查 Candidate 写入 udp_source_ip 与 udp_source_received_at。UDP ingress 测试使用 loopback，验证 Listener/解码/分发/状态写入链，不等同于真实 LAN 非 loopback 拓扑或真机广播投递验证。
- HTTP 反向代理 source_ip 目前有字段/候选隔离测试，尚未在真实代理拓扑中动态复现。
- 报告乱序的真实 HTTP 动态测试覆盖单条报告；批量报告复用同一发布 helper，当前以代码路径断言和 helper 测试覆盖，尚未单独做 batch 并发 barrier 测试。
- reboot/uptime reset 覆盖比较规则，不代表真实 Android 重启现场验证；缺少 boot/instance ID 的限制仍存在。
- 10 分钟 UDP 来源 TTL 是 Candidate 暂定值，仍需 Framework Design Freeze 审核，不视为最终协议/产品定案。
- 没有 Armbian、ADB、真机或 systemd 现场证据；不得把本次 Harness 结果写成生产部署验证。

### 阶段判定

- Server2 IP provenance Candidate：本批 A～E 的隔离实现与当前 CI 验收通过。
- TS-NET-01：仍为 `OPEN`。
- Stage 0：仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 生产运行时代码：未修改；生产 `server2.py` Blob 仍为固定 Baseline。
- 禁止进入 Stage 1，禁止把 Candidate 整体 cherry-pick/覆盖到生产分支。后续须先补齐 Stage 0 Exit 证据、完成 Framework Design Freeze，并等待用户明确授权，才可形成生产移植批次。


## §0.40.41 Candidate 真实 UDP Listener ingress 证据补充（2026-12-09）

### 最新 Candidate 身份与 CI

- 隔离 Candidate 分支：`candidate/ts-net-01-server2-ip-provenance-20261209`
- Candidate HEAD：`ce41c7088d8732b33082c81885d3c868654effac`
- Candidate `server2.py` Blob：`78e2fd8d7dd0dfebe0086584367359b6832090f8`（本次仅扩充测试，运行时代码 Blob 未变）
- Candidate 直接修复基点：`30bbcbd45d3bdd8def8a31836f27298982a87f36`
- GitHub Actions Run `#326` / `48225869522`：成功；Python **678 passed / 1 skipped**；其他非 Android 检查成功；Android Build 按路径过滤 skipped。

### 新增真实 UDP Listener ingress 测试

测试通过真实 UDP Socket 向隔离 Server2 Listener 发送 authenticated `chat.message`，由实际 packet dispatcher 执行消息处理，再读取隔离进程中的状态快照：

- 固定生产 Baseline：记录 `udp_source_ip`，没有独立 `udp_source_received_at`。
- Candidate：记录 `udp_source_ip`，同时写入正值 `udp_source_received_at`。
- 真实 `POST /api/control` 路由选择仍由另一组 HTTP Listener 测试验证：新鲜观测可进入远端候选；11 分钟且 offline 的旧观测不再进入 Candidate 远端单播，广播回退保留。

该 UDP Listener 测试使用 loopback，目标是验证真实 Listener 收包、解码、分发和状态写入链。它不证明非 loopback LAN、热点、跨路由或真机 UDP 投递成功；这些仍属于后续现场/拓扑验证范围。

### 当前阶段结论

Server2 IP provenance A～E Candidate 修复与隔离 CI 已通过，具备进入下一步集中差异复核的条件；这不代表生产应用授权，也不代表 TS-NET-01 Stage 0 Exit。生产运行时代码仍未修改，生产 `server2.py` Blob 仍为 `72b4709d5a78583af022e0e034a161dc44978d91`。Stage 0 继续保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`；必须先完成 Stage 0 Exit 与 Framework Design Freeze，再等待用户明确授权生产移植。


## §0.40.42 Server2 IP provenance 批量报告与代理来源动态验收、移植边界（2026-12-09）

### 最新隔离 Candidate 与 CI

- 隔离仓库：`shua00/rebackmyphone3test`
- Candidate 分支：`candidate/ts-net-01-server2-ip-provenance-20261209`
- Candidate HEAD：`168ea29bcc25d8de3f64a0b0a31c198e36fba91d`
- Candidate `server2.py` Blob：`78e2fd8d7dd0dfebe0086584367359b6832090f8`
- Candidate 直接修复基点：`30bbcbd45d3bdd8def8a31836f27298982a87f36`
- Run #327：Python **679 tests / 1 skipped**，成功；其他非 Android 检查成功；Android Build 按路径过滤 skipped。
- Run #328：Python **680 tests / 1 skipped**，成功；其他非 Android 检查成功；Android Build 按路径过滤 skipped。

### 本轮新增动态证据

1. **真实 HTTP report_batch 乱序**：旧批量请求在 `save_report` 成功后由 barrier 暂停；新单条 `POST /api/report` 先发布；释放旧批量请求后读取 `GET /api/cmd_status`。固定生产 Baseline 复现旧批量报告覆盖新状态；Candidate 保留新状态。测试名：`test_delayed_old_http_batch_report_cannot_overwrite_newer_live_snapshot`。
2. **反向代理 TCP peer 来源隔离**：通过真实 loopback TCP forwarding proxy 访问 Server2 HTTP Listener，服务端观察到的 HTTP TCP peer 为 `127.0.0.1`，报告设备自报 `local_ip=192.168.1.55`。随后调用目标 IP 匹配 helper：Baseline 将代理 peer 地址匹配为设备；Candidate 不匹配。测试名：`test_http_proxy_tcp_peer_is_not_a_device_ip_match_candidate`。
3. 两项测试均纳入固定生产 Baseline wrapper 与 Candidate 主测试；Run #328 已通过。

该代理测试是隔离的 loopback TCP forwarding proxy，不等同于 Cloudflare Tunnel / 真实公网反向代理部署拓扑；它证明 HTTP TCP peer 与设备自报地址在目标匹配上不应混为一谈。

### 集中差异复核与生产移植白名单

Candidate 相对直接修复基点的运行时代码改动集中在 `server2.py`，涉及：

- UDP observed endpoint 独立时间戳和 10 分钟 TTL helper；UDP chat ingress 在实际收包处理时写入 `udp_source_received_at`。
- `resolve_device_udp_route()` 只接受新鲜、有效、未 offline 的 UDP observed endpoint；HTTP `source_ip` 与设备自报 `local_ip` 不得成为 UDP observed route。
- `resolve_target_devices()` 排除 HTTP `source_ip`，只按显式设备地址字段/新鲜 UDP 观测匹配。
- 单条和批量报告统一调用原子、单调的 `_publish_report_state()`。
- `_normalized_report_timestamp_ms()` 只接受有效毫秒级设备报告时间戳，不把 UDP 更新的通用 `received_at` 当成报告时间；`uptime_ms` 只用于同时间戳 tie-break。
- `/api/cmd_status` 和控制发送路径不再将 HTTP `source_ip` 作为地址候选；控制 UDP 单播通过 `resolve_device_udp_route()`，不会用陈旧 `last_valid_ip` 绕过 UDP TTL。陈旧 `last_valid_ip` 仍可能作为 UI/历史显示提示，不能被解释为可用 Peer Route lease。

**生产移植时只允许按上述白名单逐段移植和重新审查 `server2.py` 的运行时代码 hunks。** 不得整体覆盖 Candidate `server2.py`，不得顺带移植 Candidate 中的 `.github/workflows/build.yml`、`tests/test_lan_p2p_core.py`、`tests/test_server2_active_peer_discovery_ui.py` 或测试 Harness 文件。测试 Harness 的基线加载/路径适配仅留在隔离仓库。

### 仍需 Framework Design Freeze 的参数/语义

- UDP source route TTL = 10 分钟目前是 Candidate 暂定值，须结合 Peer Route lease、UDP heartbeat 频率和移动网络切换策略统一定稿。
- 当前协议没有稳定 boot/instance ID；设备墙钟回拨不能可靠区分 reboot 与旧报告，Candidate 对较旧时间戳采取 fail-closed，需明确产品接受度。
- `local_ip` 仍是设备自报字段，可用于显式设备匹配/展示；它不是 UDP 观察证明，不可作为 UDP 单播可信端点。
- HTTP 代理动态验证仅覆盖 loopback forwarding proxy；真实 Cloudflare/Armbian 部署路径尚未验证。

### 当前阶段与生产状态

- Server2 IP provenance A～E：Candidate 实现与 Run #328 验收通过。
- TS-NET-01：`OPEN`。
- Stage 0：`IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 生产分支当前 HEAD（本次文档提交前）：`eb2bb9808395b045734d5d66f9d8d5e7dd917eb7`。
- 生产 `server2.py` Blob：`72b4709d5a78583af022e0e034a161dc44978d91`，仍与固定生产 Baseline 一致；生产运行时代码未修改。
- 本批尚未移植到生产分支；不得进入 Stage 1。须先满足 Stage 0 Exit、完成 Framework Design Freeze，并取得用户明确授权。


## §0.40.43 显式目标 UDP 路由绕过 TTL 的发现与 Candidate 修复（2026-12-09）

### 发现

对 Candidate 全部 `source_ip` / `udp_source_ip` / `last_valid_ip` 消费点进行逐项审计时，发现前一轮只覆盖 `target_ip=all` 的 UDP 路由验证还不充分：

- `/api/control` 的 `smart_send()` 对显式字符串 IP 和 IP 列表原先直接调用 UDP send function，没有通过 `resolve_device_udp_route()`。
- 管理台单设备按钮在缺少有效报告 `local_ip` 时，会退回 `source_ip` 显示变量；该变量优先使用历史 `last_valid_ip`。
- 因此，陈旧 `last_valid_ip` 或设备自报 `local_ip` 可作为显式按钮目标绕过 UDP observed endpoint TTL。此前全局目标 `all` 的 TTL 测试不能覆盖该入口。

### Candidate 修复

隔离 Candidate 当前代码提交：`0fde76b108d156bb21d08b78140b6f14adea2674`；当前 Candidate HEAD（包含随后测试断言修正）：`3a8671523f5841ab45438fbaa6d94d00d3b0df97`。

1. 新增 `resolve_explicit_udp_targets()`：先按显式 IP 选择已知设备，再把设备映射为新鲜的 UDP observed endpoint；只向该观测地址单播，不向原始 selector IP 发送。
2. `smart_send()` 的显式字符串和 IP 列表分支均改用上述解析；`all` 分支继续使用既有 observed-route 选择。
3. 管理台按钮拆分“用于显示的历史地址”和“可用于定向操作的目标”：按钮仅使用设备报告的 `local_ip` 作为设备选择器，或新鲜 UDP observed endpoint；没有任一可用值时禁用直接操作按钮。即使报告 `local_ip` 用于选择/HTTP 队列，UDP 发送仍只会走新鲜 observed endpoint。
4. `last_valid_ip` 仍可作为历史/展示提示，不再作为直接 UDP 目标来源。

### 新增差分验证与 CI

- Helper 测试：陈旧 `last_valid_ip`、过期 UDP observation、设备自报 `local_ip` 均不能直接产生 UDP target；新鲜 observation 可按设备自报 IP 选择器映射到真实 observed endpoint。
- 真实 `POST /api/control` 测试：显式目标为陈旧 UDP 地址且 `last_valid_ip` 同值时，Baseline 仍向该地址发送；Candidate 不产生 UDP 单播目标。
- 管理台静态测试：单设备按钮不再回退到历史 `last_valid_ip`，缺少可用选择器时禁用。
- Run #329：**683 tests / 1 skipped**，成功；该轮的显式目标用例尚未正确把测试参数传入 HTTP 请求，不能作为显式目标端到端证据。
- Run #330：失败，原因是测试 Harness 对 Candidate 的预期安全行为（不发送任何 UDP 包）仍断言必须存在 UDP 发送记录文件；这是测试断言问题，不是运行时代码失败。
- Run #331：修正 Harness，允许显式目标安全拒绝时没有 UDP 发送记录；**683 tests / 1 skipped**，全部成功；其他非 Android 检查成功，Android Build 按路径过滤 skipped。

### 生产移植白名单更新

显式目标路由修复属于 `server2.py` 运行时代码白名单的一部分。生产移植时必须同时移植并复核：

- `resolve_explicit_udp_targets()`；
- `smart_send()` 显式字符串 / 列表目标分支；
- 管理台 `reported_local_ip`、`btn_ip` 和禁用状态逻辑；
- 相应回归测试（生产测试需按生产仓库测试结构重新编写，不复制 Candidate baseline wrapper）。

只移植先前 A～E 修复而漏掉本节显式目标分支，会留下 UDP TTL 绕过路径，**不得验收为完整 Server2 IP provenance 修复**。

### 当前阶段与生产状态

- Server2 IP provenance Candidate：显式目标路由修复与 Run #331 验收通过。
- TS-NET-01：`OPEN`。
- Stage 0：`IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 生产分支当前 HEAD（本次文档提交前）：`8b1cb8b99abf663c0f8733e4c6f8132fe87c290c`。
- 生产 `server2.py` Blob：`72b4709d5a78583af022e0e034a161dc44978d91`，仍与固定生产 Baseline 一致；生产运行时代码未修改。
- 不进入 Stage 1；仍须先满足 Stage 0 Exit、Framework Design Freeze，并取得用户明确授权。


## §0.40.44 TrackingService NetworkCallback 注册/销毁竞态复核补充（2026-12-09）

### 当前生产源码身份

- 生产分支文档基点：`28dea62cebf5fd63fd458ff8b504391d54e1b64a`
- `TrackingService.java` Blob：`8be30a62c67033284ff141fd04ce508866f11101`
- 本节只读核对；未修改 Android 运行时代码。

### 新确认的静态事实

1. `networkCallback` 与 `wifiLanNetworkCallback` 字段是普通引用字段，没有 `volatile`、专用注册锁或注册状态枚举。
2. `registerNetworkCallback()` 可由启动线程调用，也可由 `maintenanceExecutor` 中的 `selfHeal()` 调用；`selfHealInFlight` 只合并 selfHeal 本身，不与 startupThread 注册建立互斥。
3. 注册方法先检查两个字段是否均非 null；随后可能注销/清空部分旧引用，再创建并发布新 callback 字段，最后分别调用系统注册 API。方法入口没有 `serviceDestroyed` 检查，也没有注册成功后统一复核服务是否已销毁。
4. startupThread 在调用前后有 `serviceDestroyed` / interrupt 检查，但检查与系统注册 IPC 之间仍存在交错窗口。
5. `selfHeal()` 的 callback 缺失分支没有独立的 `serviceDestroyed` 条件；如果自愈任务已开始执行，可能与 Service teardown 交错。
6. `onDestroy()` 通过 `lanDispatchGate.closeService` 先设置 `serviceDestroyed=true`，但 ConnectivityManager callback 的 unregister 位于销毁流程后段；两个 unregister 放在同一个 try 块，第一项抛异常时第二项可能被跳过，且没有将两个字段置 null。
7. `onTaskRemoved()` 也把两个 unregister 放在同一个 try 块，且不清空字段。如果 Service 仍继续运行，字段非 null 与系统实际注册状态可能失配；是否形成可观察功能故障仍需验证。
8. 与 NetworkCallback 不同，热点 Receiver 注册后会发布字段并检查 `serviceDestroyed`，发现 teardown 已开始时立即 unregister；它已有显式的注册后复核。

### 风险分级（静态候选，未动态复现）

- **R-REG-1 并发双注册**：startupThread 与 selfHeal 并发通过“字段非 null”检查，可能重复注册同类 callback，或互相注销对方刚发布的 callback。
- **R-REG-2 Destroy 与注册交错**：Service teardown 已设置 destroyed，但已进入的注册调用仍可能在后续完成系统注册；由于没有注册后复核，可能遗留系统 callback。
- **R-REG-3 unregister 异常短路**：第一项 unregister 抛异常时第二项不再执行；当前只能确认控制流结构，不能断言 Android 平台上必然泄漏。
- **R-REG-4 TaskRemoved 字段/注册状态失配**：系统 callback 被注销但字段仍非 null，后续 selfHeal 可能认为观察器仍在；需确认 Service 在该生命周期路径是否继续存活以及系统行为。

### 下一步隔离验证要求

- 先设计可控注册器测试：控制 default callback 与 Wi-Fi callback 的 register/unregister 阻塞点，制造 startupThread × selfHeal、register × onDestroy、unregister 异常等交错。
- 测试必须区分“字段引用集合”与“系统模拟注册集合”，断言最终注册集合为空或恰好为一对；只断言字段非 null 不足以证明注册成功。
- 若要通过注入 seam 验证生产调用链，只能先在隔离 Candidate 分支实施；不能在 Stage 0 未通过前修改生产运行时代码。
- 如当前 Android 工程测试框架无法运行真实 `TrackingService`，必须把模型/提取方法测试标记为 model-level/source-level，不得冒充 Android framework integration。

### 阶段状态

本节仅增加静态事实与待验证矩阵，不关闭 R-REG-1～R-REG-4。TS-NET-01 仍为 `OPEN`，Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`；生产运行时代码保持未修改。


## §0.40.45 R-REG 竞态证据纠正与隔离验证设计（2026-12-09）

### 当前源码身份复核

- 生产分支：`feature/lan-p2p-v2-only`
- 生产 HEAD：`ca486e3425ac8baf4e01534effcd458264431c32`
- `TrackingService.java` Blob：`8be30a62c67033284ff141fd04ce508866f11101`
- 当前源码不存在 `registrationLock`；`registerNetworkCallback()` 可由启动流程及 `selfHeal()` 调用，二者没有共同注册互斥。
- 当前 `onDestroy()` 对 default callback 与 Wi-Fi callback 的 unregister 位于同一个外层 try；第一项抛异常时第二项可能被跳过。
- 当前 `onTaskRemoved()` 本身没有 unregister NetworkCallback；先前 §0.40.44 将 TaskRemoved 描述成“注销但不清空字段”不符合本次固定 HEAD 的方法边界，撤销该具体判断。

### R-REG 风险状态纠正

| ID | 修订后问题 | 证据状态 |
|---|---|---|
| R-REG-1 | startup 注册与 selfHeal 注册并发进入，可能重复注册/互相覆盖引用 | 静态候选，待动态验证 |
| R-REG-2 | register IPC 与 onDestroy 交错，可能在 teardown 后遗留系统注册 | 静态候选，待动态验证 |
| R-REG-3 | onDestroy 中第一项 unregister 抛异常，可能短路第二项注销 | 控制流事实已确认；平台效果待动态验证 |
| R-REG-4 | TaskRemoved 后 Service/NetworkCallback 的真实存活及系统重建行为 | 原“注销后字段失配”缺陷判断撤销；改为生命周期行为观察项，不计入已确认缺陷数 |

### 隔离 Candidate 动态验证设计

测试目标必须区分 Java 字段引用与 ConnectivityManager 的实际注册集合。不得只断言 callback 字段非 null/null。

1. **R-REG-1 并发双注册**：用可控 registrar 对 default 与 Wi-Fi callback 的 register 入口分别设置 CountDownLatch；并发触发 startup 注册与 selfHeal 注册。断言最终系统注册集合恰为一对、无重复 callback、字段引用与注册集合一一对应。
2. **R-REG-2 Destroy × register**：在 registrar 的 register 调用内部设置 barrier，先让注册进入，再启动 onDestroy；释放 barrier 后检查 onDestroy 返回时两个 callback 均未注册，且字段均已清空。另测 destroy 先发生、register 后进入时不得新增注册。
3. **R-REG-3 unregister 独立失败**：分别注入 default unregister 抛异常、Wi-Fi unregister 抛异常；验证另一项注销仍被尝试，字段状态与真实注册集合按明确失败策略收敛，并保留可诊断错误。
4. **R-REG-4 TaskRemoved 观察**：调用 onTaskRemoved 后检查 serviceDestroyed、两个字段、registrar 集合及重建任务。不得预设 TaskRemoved 会注销 NetworkCallback；以实际当前源码和 Robolectric 行为为准。

### 测试实现约束

- 优先在隔离 Candidate 为 NetworkCallback 注册/注销增加最小可注入 seam（例如 package-private registrar interface）；生产默认实现仍委托 Android ConnectivityManager。
- 并发测试使用 CountDownLatch/CyclicBarrier，不使用 sleep 作为竞态同步手段；所有等待设定超时并在 finally 中释放 latch、销毁 Service。
- 同一测试类分别运行固定生产 Baseline 与 Candidate；Baseline 必须复现预期竞态，Candidate 必须证明修复，不允许只跑 Candidate。
- Robolectric 测试属于 Android framework 模拟集成证据；仍不等同于真机系统服务压力测试。
- 历史 test/ts-lc 分支存在，但其 TrackingService Blob 与当前生产 Blob 不同；不得将历史分支的 CI/测试结果直接视为当前 HEAD 的验收证据。先同步精确生产源码基线，再建立本轮 Candidate。

### 当前判定

R-REG-1～R-REG-3 尚未动态复现或修复；R-REG-4 已纠正为观察项。当前仅完成测试设计和源码身份校准，不修改 Android 运行时代码，不创建生产移植批次。TS-NET-01 仍为 `OPEN`，Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## §0.40.46 R-REG-1 双注册 Baseline/Candidate 动态验证结果（2026-12-09）

### 精确生产源码基线已建立

- 生产分支固定文档基点：`c016d7d86c9368e07130c2deaff8f0d1fabf0bb8`
- 生产 `TrackingService.java` Blob：`8be30a62c67033284ff141fd04ce508866f11101`
- 测试仓库原 `feature/lan-p2p-v2-only` 的 TrackingService Blob 为 `3cd9def09d8f63c1e46cc0df13dba9814e1c67ea`，与生产不一致。
- 对生产/测试仓库 Git tree 进行逐项比较后，Android 相关差异为 4 个文件：`TrackingService.java`、`app/build.gradle`、`TrackingServiceLifecycleTest.java`、`diagnostics/DiagnosticExecutorTest.java`；Manifest 与其他 Android 主源码依赖一致。
- 已在测试仓库建立 `test/android-r-reg-prod-baseline-20261209`，把上述 4 个文件按生产当前 HEAD 精确同步。
- 对齐提交：`19c401b2e49378221213e5860663cb27ffb8a3cc`；CI Run #332，HEAD `12e434c02fcf96adfa0488145aae4847e2999bde`，成功。日志确认 `testDebugUnitTest`、`assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false` 均成功。
- 该分支只用于测试仓库 Baseline，不修改生产运行时代码。

### R-REG-1 测试接缝与复现方法

- 在隔离测试分支加入 package-private `NetworkCallbackRegistrar` 接口；默认实现直接委托 Android `ConnectivityManager`，测试实现记录系统侧 callback 集合。
- 用 `CountDownLatch` 阻塞 startupThread 的第一笔 default callback 注册；再从独立线程进入真实 `selfHeal()` 方法，确认第二条生产调用路径也已进入 `registerNetworkCallback()` 后才释放第一笔注册。
- 测试同时断言注册器集合、默认 callback 注册次数、Wi-Fi callback 注册次数和 Service 字段引用；不以字段非 null 代替系统注册集合。
- 注册器的 attempt/finished 钩子仅用于测试同步；它们不改变默认 Android 注册行为。旧 Python 源码契约测试最初仍按直接 `cm.register...` 字面结构解析，已调整为同时验证业务方法调用 registrar 与默认 registrar 委托 ConnectivityManager；后续 Python 验证通过。

### Baseline 复现结果

- 分支：`test/android-r-reg-01-baseline`
- HEAD：`e59685da71af4ec753f17677bcb38e51a6ae3c55`
- 当前 Baseline TrackingService Blob：`b3feb370a30244a9550302782483d4d8a1d610f8`（生产源码加无行为改变的测试接缝，没有注册互斥锁）。
- CI Run #337：失败是本轮预期的缺陷复现；Python、Windows socket binding、三节点模拟器与 Rescue2 模拟器检查均通过。
- Android 单元测试执行 476 项，其中仅新增的 `startupAndSelfHealConcurrentRegistrationMustPublishExactlyOnePair` 失败；失败点为 default-route callback 注册次数不等于 1。第一笔注册被屏障阻塞时，startup 与 selfHeal 两条路径均已进入注册方法，故这不是旧式“手动持有 registrationLock”的假测试。
- 该结果确认当前生产逻辑在该并发交错下会尝试重复 default callback 注册。Baseline 红灯作为缺陷证据保留，不标记为修复通过。

### Candidate 修复与验收

- 分支：`test/android-r-reg-01-candidate`
- HEAD：`fe639dd870ef716516a67f7ce3bf0811c5609e34`
- Candidate TrackingService Blob：`8abacfaf60af955341c3016c3e1c99c6a68a0ad7`
- 修复：新增单一 `networkCallbackRegistrationLock`；完整注册检查、清理、成对注册过程在锁内执行；`serviceDestroyed` 检查也在锁内。销毁入口在 `lanDispatchGate.closeService` 中通过同一把锁发布 destroyed 状态，确保销毁等待已进入的注册结束，销毁状态发布后不再允许新注册。
- Baseline/Candidate 使用相同测试类与相同注册器屏障。
- CI Run #338：HEAD 与 Candidate 分支最新提交一致，成功；`testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 全部通过；Python、Windows socket binding、三节点模拟器与 Rescue2 模拟器检查全部通过。

### Run #217 历史治理成果保留边界

- 已重新确认 Run #217：run ID `47765609856`，验收提交 `c6c53cc13010e27e335033066efacaad1701b057`，TrackingService Blob `c2a77b1e991d16fe794e7424f643f922c7956adb`，CI 成功。
- 该 Blob 包含独立注销处理、注销失败句柄保留、进程级有界 Handler 清理重试、静态 callback + WeakReference，以及 API 23/24/25 注册失败回滚测试；测试文件 Blob 为 `a2f13ab1ebdabb67cb8c84bcb326a6391d59663b`。
- 这些实现与本轮生产 Blob 不同，不能假定已存在于当前生产源码。本轮 R-REG-1 Candidate 尚未回移这批治理代码；下一批须在隔离 Candidate 中逐项移植并用原有测试回归，尤其补足 R-REG-3 的独立注销失败验证。不得因 Run #217 历史通过而提前关闭当前分支的 R-REG-3。

### 当前风险状态与边界

| ID | 当前状态 |
|---|---|
| R-REG-1 | **隔离 Candidate 修复并通过 Baseline/Candidate 对照**；生产源码未修改 |
| R-REG-2 | 待用真实注册 IPC barrier 验证 Destroy × register；尚未关闭 |
| R-REG-3 | 当前生产控制流风险仍开放；Run #217 历史治理待回移并针对当前基线回归 |
| R-REG-4 | 仅作为 TaskRemoved 生命周期观察项；不计为已确认缺陷 |

- 生产仓库 Android 运行时代码仍冻结；本节仅更新权威计划文档。
- 不把 R-REG-1 Candidate 的成功等同于生产修复，不创建生产移植批次。
- TS-NET-01 仍为 `OPEN`；Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`；尚未达到 Stage 1 门槛。

## §0.40.47 即时 P0 修复生产同步与构建验收（2026-12-09，GOV-2026-12-09-042）

### 用户目标与范围

用户明确要求优先集中应用已有治理成果，修复长期影响 LAN 聊天与正常使用的问题；测试成功后更新生产分支基线。本批只处理已确认且有现成隔离回归证据的两项 P0，不扩大到其他生命周期或协议问题：

1. Outbox 将 `sent`（attempt reservation）误判为 final ACK，导致真实 UDP dispatch 被门禁阻断，未确认 Fragment 也可能被错误屏蔽。
2. 无有效 LAN Path 时 Primary ingress 仍尝试捕获不存在的 Lease，并在失败前获取 MulticastLock、进入固定重试循环。

### 生产实现与源码身份

- 生产 PR [#3](https://github.com/shua00/rebackmyphone3/pull/3) 已 squash merge。
- 新生产基线：`8b38832d68888fe81877a063ff8ea98e09d9e5fe`。
- `TrackingService.java` Blob：`846487d29c5161f1bd9706cd031c8d64e6929f40`。
- `LanChatStore.java` Blob：`64db7139718ae98e089d7b5ad41f4a6c0ca0535e`。
- `LanChatListenerPathFingerprintPolicy.java` Blob：`d0c177f11f6518ddd3e6289303f3078000870d5b`。
- Outbox gate 语义：只有 `TARGET_ACKED` 才是目标级完成；`pending` 和 `sent` 都允许读取 fragment bitmap 并发送未确认分片；未知状态/缺失行/存储异常继续 fail-closed。
- Listener gate 语义：只有有效 path fingerprint 才进入 Primary ingress Lease capture；无有效 LAN path 时不创建依赖 Primary Lease 的 Listener、不获取 MulticastLock、不进行固定重试。

### 自动化验证

- 隔离候选提交：`490da0825dd59d85e8a902634f93ab44e99d81cf`；候选 CI Run [48317588774](https://github.com/shua00/rebackmyphone3/actions/runs/48317588774) completed/success，8/8 Jobs success。
- 生产分支提交：`8b38832d68888fe81877a063ff8ea98e09d9e5fe`；生产 CI Run [48318266939](https://github.com/shua00/rebackmyphone3/actions/runs/48318266939) attempt 2 completed/success，8/8 Jobs success。
- 生产 Run attempt 1 的唯一失败为 Maven Central 对 `jsr305:3.0.2` 返回 HTTP 429；没有修改依赖、源码或 workflow，定向重跑失败 Build Job 后成功。
- Artifact：`app-diagnostic-and-slim-apks`，818,564 bytes，Artifact ID `16293167416`。

### 设备证据与剩余验收

- 2026-12-09 Note8/ZTE 旧 APK 日志的本机 messageId 在对端日志中均未找到；两端 durable Inbox 相关日志计数均为 0。日志缺少完整网卡入口/早期拒绝埋点，不能断言数据报未抵达网卡。
- 本次生产 APK 尚未进行双机现场验证。必须验证 A→B、B→A：实际 UDP Socket send、对端消息/Fragment 接收、Inbox durable commit、最终 chat.ack、发送端 Outbox 状态 `acked`。不能只凭 peer.hello/route verified 判定通过。

### 下一批既有治理成果

- ACK ingress Receipt：隔离 Run `47612142323` 8/8 已通过，需以当前生产 HEAD 重新建立共同基线，复核 Receipt 与当前 RouteBinding/Lease/Generation 代码后移植。
- TS-LC-01/02：当前权威候选应使用 `ServiceRegistrationGate` 设计，不得把旧 PR #4 的 `registrationLock` 代码与该候选混用。现有候选历史基线早于本次生产提交，必须先把当前生产 `TrackingService.java` 精确同步到隔离 Baseline，再运行同一测试组。
- TS-LISTENER-01：候选提交 `73e2cea0f99722588984a440197f0cd5c1cbe7a4` 的变更仅 3 行新增/10 行删除，Run `46883571471` attempt 2 8/8 success；须检查其与当前 Listener path gate 的交互，再同步当前生产基线并补齐触发/不触发回归。
- 不把上述隔离 CI 视为当前生产验证；本轮先建立生产当前 HEAD 对齐的统一候选，集中做 Baseline/Candidate 回归和完整 CI。

### 阶段边界

本批为用户明确授权的窄范围 P0 生产同步；不改变 Stage 0 六条审计线 Exit 标准，不宣称 Framework Design Freeze 已通过。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；生产 APK 现场闭环仍待完成。
 
## §0.40.48 TS-LC、Listener、ACK Receipt 与 R-REG-3 生产同步结果（2026-12-09，GOV-2026-12-09-043）

### 生产提交与变更范围

- PR #4：`4207f33b1abbc41592264fd920b0e3f4724d8ff2`，生产基线为 `83fb3cf865b4b21216c08a8988676c88e9e7eaa1`。
  - 生命周期注册/销毁统一采用 `ServiceRegistrationGate`；不再使用旧 `registrationLock` 方案。
  - 单次定位请求字段与回调清理由独立 `singleLocationRequestLock` 保护。
  - Listener 已存活时直接返回，不再安排无效 8 秒 retry。
  - ACK ingress Receipt 绑定 message、peer、path fingerprint、socket、listener generation、resource lease、endpoint、ACK type、fragment index 与精确 RouteBinding。
- PR #5：`0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`。
  - 默认网络与 Wi-Fi NetworkCallback 独立注销；一项失败不短路另一项。
  - 注销结果不确定时保留唯一句柄；`IllegalArgumentException` 按已注销处理。
  - 失败句柄转交进程级 cleanup owner，使用有限 Handler 退避；新 Service 注册前先尝试清理。
  - callback 改为静态类并弱引用 Service，避免进程级 owner 强引用已销毁 Service。

### 自动化验证

- PR #4 候选 Run `48333494814`、生产 Run `48334777133` 均 8/8 Jobs success。
- PR #5 候选 Run `48338443831` 8/8 Jobs success，Android 单测、Debug APK、Release APK 均成功。
- PR #5 生产 Run `48339240670` attempt 1 因 Maven Central HTTP 429 失败；仅重跑失败 Build Job 后 attempt 2 8/8 Jobs success。
- PR #5 生产 Artifact：`app-diagnostic-and-slim-apks`，826,423 bytes，ID `16301918494`。
- 本批运行时代码合并提交：`0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`；当前 `TrackingService.java` Blob：`e66e940afc656766a2bd97d7d33f972412cba28f`。后续治理文档提交不改变该 Blob。

### R-REG 状态与严格边界

| ID | 生产同步/自动化证据 | 尚未验证 |
|---|---|---|
| R-REG-1 | ServiceRegistrationGate 串行化注册；Gate in-flight/close 并发契约测试通过 | 当前生产套件尚未移植真实 startup/selfHeal 双入口 + ConnectivityManager 注册集合注入测试 |
| R-REG-2 | teardown 前 close Gate；close 等待 in-flight 注册；销毁后注册入口拒绝测试通过 | 真实 Android Binder/ConnectivityManager IPC barrier 与 OEM 行为 |
| R-REG-3 | API 23/24/25 Robolectric failure injection；显式断言 default unregister 抛异常时 Wi-Fi unregister 仍被调用；失败句柄保留、进程级退避和新 Service 重试通过 | 真机 Framework/OEM 的全部 unregister 异常行为 |
| R-REG-4 | 保留为 TaskRemoved 观察项，不计为已确认缺陷 | 继续观察真实 Service/系统行为 |

### ACK Receipt 与设备验收边界

- ACK Receipt 的身份/路径/Lease/Generation/RouteBinding 源码契约已纳入当前生产 CI。
- “旧 Listener 接收合法 ACK，异步 Worker 执行前 Listener 已失效”的 stale-context 精确交错尚未在当前生产候选做独立端到端动态注入测试；不得把源码契约通过描述为该动态竞态已复现。
- 当前两批生产 APK 均未完成 ZTE ↔ Note8 双向消息闭环。下一次现场验收仅做一次 A→B、B→A 闭环，核对 messageId、Fragment、Inbox durable commit、最终 chat.ack 与 Outbox acked。
- 本节不关闭 TS-NET-01，不改变 Stage 0 Exit 条件；TS-NET-01 仍 OPEN，Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

 
## §0.40.49 Stage-0 跨平台三服务进程恢复与 Windows UDP Fault Gate（2026-12-18）

### 候选范围与 CI 证据

- PR #15：`test/stage0-cross-platform-faults-20261218` → `test/stage0-three-service-e2e-20261218`，保持 Draft/Open/未合并；本轮候选 HEAD `822b34f0d66ab6a989f1c0ed58aedc8c2bcba1f8`。
- Windows UDP 接收端在 ICMP Port Unreachable 后可能收到 WSAECONNRESET。Python `socket.ioctl()` 不支持该控制码；候选改为在 Windows 调用 Winsock `WSAIoctl(SIO_UDP_CONNRESET)` 关闭 UDP ICMP reset 投递，非 Windows 路径保持不变。server2.py、chat.py、rescue2.py 的 UDP listener 在 bind 前应用该配置。
- CI Run [#4096](https://github.com/shua00/rebackmyphone3/actions/runs/50278799271)，Run ID `50278799271`，HEAD 与上述 SHA 一致，全部 Job 已到终态：10 success、1 skipped、0 failure。Python 全量套件 767 tests / 2 skipped；Stage-0 listener/process 套件 6 tests / 1 skipped。
- Windows 三服务真实子进程 E2E 通过：临时目录、临时 SQLite、隔离 TCP/UDP 端口；三服务启动/健康/UDP bind/认证 Peer×Service 路由；chat.py→server2/rescue2 双目标消息及 ACK；chat.py 重启后的 Outbox 自动恢复；rescue2 离线/重启后的固定目标补投；server2 独立重启后的路由重建；server2→chat.py/rescue2 反向群发与 ACK；并检查仓库原有数据库未被污染。
- Windows server2 独立生命周期、Windows/Linux 三节点模拟器、Windows socket binding、Rescue2 Windows/Ubuntu 诊断参考模型均通过。
- Armbian minimal package 构建与包校验通过。Artifact ID `17217269140`，123,735 bytes；包 SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`。
- Android APK build Job skipped：本次变更未触发 Android build input；本 Run 没有新 APK 产物。不得把 skipped 记为 Android build pass。

### 故障修复过程与质量说明

- Run #4093 暴露 Python `socket.ioctl()` 对控制码 `0x9800000C` 抛 `ValueError`；Run #4095 捕获 WSAIoctl 初版语法错误；均已修复并由 Run #4096 重新验证。
- Windows mock 测试检查 WSAIoctl socket fd、control code 与 DWORD disabled value；当前测试末尾的输入缓冲区长度检查仍是无断言的比较表达式，后续应修成真正的 `assertEqual`，不可把该单项参数长度断言算作已覆盖。
- Windows 三服务 E2E 的进程终止/重启路径和 Outbox 结果已在本轮真实 Windows 子进程环境运行；POSIX-only business HTTP port-conflict 测试在 Windows 专项套件中按平台条件 skipped，Linux Python 全量套件需另核该测试是否执行。

### 阶段边界与下一步

- PR #15 仍为 Draft/Open/未合并；生产权威分支、Android runtime/DB、部署与安装均未改动。
- CI package build 不是 Armbian 主机部署/运行证据。历史现场 `devicefinder.service` 指向 `/root/server2.py`，该进程版本身份未知；现场 `wlan0` 地址 `192.168.1.3` 仅作为历史只读证据，不得停止、重启或覆盖现有生产服务。
- 下一批先完成候选文档证据归档和测试断言质量修正；随后在隔离目录验证 systemd unit/启动参数/路径/权限/端口冲突与子进程 SIGTERM/SIGINT 收敛。任何真实主机部署或现有服务停启均需另行授权。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

 
### §0.40.49 补充：WSAIoctl 参数断言修正与 Run #4097（2026-12-18）

- 已将 `tests/test_stage0_listener_isolation.py` 中 WSAIoctl input-buffer length 的无效比较表达式修正为真正的 `self.assertEqual(sizeof(c_ulong), actual_size)`，提交 `ebf0cfbc29d068331fea62b350dc1a2f8b208956`。
- 新提交 CI Run [#4097](https://github.com/shua00/rebackmyphone3/actions/runs/50281098491) completed/success：10 Jobs success、1 Job skipped、0 failure。Python 767 tests / 2 skipped；Windows Stage-0 专项 6 tests / 1 skipped，三服务 E2E 与 WSAIoctl 参数断言均通过。Linux 全量套件执行了 POSIX HTTP port-conflict test 并通过。
- Windows 三服务 E2E Job 通过；Armbian package Job 通过。新 Artifact ID `17220481415`，123,735 bytes；Build Version `20261212-ports-r7`；SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`。Android build Job 仍 skipped（没有 Android build inputs），无新 APK。
- 当前 PR #15 HEAD 更新为 `ebf0cfbc29d068331fea62b350dc1a2f8b208956`，仍 Draft/Open/未合并。此前 §0.40.49 对“输入长度断言尚未修正”的描述仅适用于 Run #4096 之前；本补充 supersede 该遗留状态。
- 下一批继续只在 Candidate 隔离环境审计 systemd/进程生命周期：POSIX SIGTERM/SIGINT 停服、监听端口释放、Dispatcher/任务收敛、SQLite 重启完整性；不触碰历史生产服务。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

 
### §0.40.50 POSIX SIGTERM/SIGINT 真实子进程关闭验证（2026-12-18）

- 新增 Candidate 测试 `tests/test_server2_posix_shutdown_lifecycle.py`：在独立临时 code/data 目录、动态隔离 TCP/UDP 端口和临时 SQLite 上启动真实 `server2.py` 子进程，分别发送 SIGTERM 与 SIGINT。
- 每个信号用例验证 Ready（DB/UDP/Dispatcher）、信号对应的退出码（SIGTERM=143、SIGINT=130）、server2 实际拥有的 HTTP/health TCP 监听端口及 UDP listener 端口释放，并对已创建的 `chat_dedup.sqlite3` / `track_history.db` 执行 SQLite `PRAGMA integrity_check`。
- Run #4098 首次失败：两个信号用例均已达到预期进程退出码，失败发生在端口 bind probe；探测没有区分健康 HTTP 主动关闭连接产生的 TCP TIME_WAIT 与仍在监听。未据此认定服务停服失败。
- 修正：TCP 释放探测设置 `SO_REUSEADDR`，只检查 server2 自己绑定的 UDP listener 端口（不把仅用于 sendto 的 `DF_DEVICE_UDP_PORT` 当作监听资源），并增加 TCP/UDP 端口类型诊断。Run #4099 与最终 Run #4100 均通过。
- 最终 Run [#4100](https://github.com/shua00/rebackmyphone3/actions/runs/50282226214)，HEAD `da36a6bf371ea9db638de4d018b9bed48cb891fe`，completed/success：10 Jobs success、1 Job skipped、0 failure。Python 769 tests / 2 skipped；SIGTERM/SIGINT 两测试均通过；Windows 三服务 E2E 6 tests / 1 skipped；Windows server2 lifecycle、Windows/Linux 三节点模拟、Windows socket binding、Rescue2 双平台及 Armbian package 均通过。
- Armbian Artifact ID `17220227459`，123,735 bytes，Build Version `20261212-ports-r7`，SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`。Android APK build skipped（无 Android build inputs），没有新 APK。
- **证据边界：** 仅证明 Linux CI 隔离子进程关闭与 SQLite 可读完整性；未验证 systemd unit 的实际 KillSignal/TimeoutStopSec/Restart/WorkingDirectory/User，也未在真实 Armbian 主机启动候选。历史 `devicefinder.service` 仍只读，禁止 stop/restart。下一批先做 unit 静态审查；需用户提供 `systemctl cat/show` 只读输出后才能核对现场 unit。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
