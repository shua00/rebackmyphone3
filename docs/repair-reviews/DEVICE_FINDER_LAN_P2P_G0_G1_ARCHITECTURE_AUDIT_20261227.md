# Device Finder LAN-P2P G0/G1 有限范围整体架构审计

- **稳定记录 ID：** ARCH-G0G1-20261227-01
- **关联决策：** DEC-20261227-001
- **日期：** 2026-12-27（GMT+8）
- **状态：** STATIC_REVIEW_COMPLETE / DYNAMIC_VALIDATION_PENDING
- **审计主线：** G0 LAN-P2P 架构地图；G1 TrackingService 未来重构边界
- **代码基线：** Integration integration/device-finder-mainline HEAD 2489db78f2279d075d5f8b7f24f8a0b2198b774c
- **生产权威基线：** Production feature/lan-p2p-v2-only HEAD 22ca1da4d741045a8cc9ce944edd8d7fc655ecda
- **审计性质：** 只读源码、调用链、状态所有权、文档与既有证据交叉核对；没有修改运行时代码、执行测试/CI、AVD、真机或资源测量。

## 1. 本次决定与结论

用户明确同意：不再只盯着 BC-06 局部实现，而是先做有限范围的 LAN-P2P 整体架构审计，并把 G0/G1 的讨论与审计成果记录到项目权威文档，避免以后重复工作。

本审计确认：

1. 项目已经存在较完整的系统级网络感知、Path/Listener/Peer/Route、可靠投递、资源所有权和 TrackingService 组合根设计资料；不应另建一套竞争性的架构总纲。
2. 当前 Android 与 Python 已有可复用的职责组件，LAN-P2P 不是完全未分层的单体；后续应先补齐授权边界和状态 owner，再决定是否提取协调器。
3. 当前存在真实的最终发送授权缺口：Android 的 Path Gate 没有在同一临界区核验精确 Peer×Path RouteBinding，且路由授权状态变更尚未全部进入同一 Path Write Gate；Python 固定目标发送仍存在 endpoint-only 发送路径。
4. TrackingService 的职责集中值得未来渐进重构，但现在整体重写或一次性拆类会扩大风险。应先完成 BC-06 的数据/发送授权契约，再在稳定接口上逐个提取职责。
5. 发现两项需要进入资源账本的 Python 成本：每个入站数据报路径解析都会重新枚举本机接口；三个服务的恢复 worker 有 1 秒 Event wait 循环。前者是活动流量成本，后者是空闲唤醒成本；两者已有明确后续工作边界，不应混入 BC-06 形成大批次。

**没有证据要求改变 LAN-P2P v2 wire protocol，也没有理由复制一套新的 Android Path/Listener/Route 框架。**

## 2. 现有权威资料与本报告的关系

本报告是“当前实现校准 + 跨模块架构补充审计”，不是新建第二套架构规范。

| 既有文档 | 已有内容 | 本次处理 |
|---|---|---|
| Production GOVERNANCE_MASTER.md | 跨工作线架构不变量、即时可靠通信、事件驱动、近零空闲能耗、状态 owner 与资源审查门禁 | 保持全局权威；只追加本次决策和状态指针 |
| UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md | Network Awareness、Route Registry、Selector、Transport Adapter、身份/拓扑/端点/可达性分离、按需感知 | 作为网络与路由原则主文档，不复制 |
| TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md | TrackingService 组合根、组件状态 owner、启动/停止、资源释放和渐进提取准则 | 作为 G1 重构原则主文档；本报告只校准当前 LAN-P2P 实现 |
| LAN_P2P_RELIABLE_DELIVERY_DESIGN.md | Outbox/Inbox、逐目标 ACK、重试、分片、跨端语义及历史实现补充 | 保留历史；涉及旧 endpoint 发送授权的段落由 BC-06 新契约逐步取代，不覆盖历史证据 |
| LAN_P2P_ARCHITECTURE_DECISIONS.md | 严格协议、发送尝试/成功/ACK 事实分离、逐目标投递、协议边界、WINDOW 等决策 | 继续作为协议/业务决策索引 |
| LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md 与 LAN_P2P_TODO_AUDIT_MAP.md | 历史批次、测试、现场、TODO 和调用链证据 | 后续按稳定 ID 增量更新，不重复重审继承代码 |
| Integration DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md | BC-06A Peer×Path Recovery Authorization 设计基线及 BC-06B/C 实施记录 | 继续作为 BC-06 技术主记录；本报告为其整体架构边界补充，不替代 BC-06A |

关键关系：G0/G1 不改变 Stage-0 → Design Freeze → Implementation 总门禁；只为当前 BC-06 提供必要的整体架构约束。WS-ARCH 不因本次静态审计而整体恢复为实施状态。

## 3. G0：LAN-P2P 当前架构地图

### 3.1 Android 网络事实与 Path 生命周期

当前主要链路：

1. ConnectivityManager NetworkCallback、独立 Wi-Fi NetworkCallback，以及热点/共享状态 BroadcastReceiver 提供网络变化事件。
2. NetworkSnapshotProvider 负责形成系统网络快照；LanNetworkEventFilter 过滤无意义或重复的网络事件。
3. TrackingService 将有效事件汇入现有 maintenance/reconcile 入口，并调用 refreshWifiLanTransport()。
4. currentLanTransferPathSet() / LanChatListenerPathPlan 形成完整路径计划；不完整快照保留 last-known-good 计划，不把临时枚举失败误判为路径消失。
5. LanPathLifecycle.reconcileCompletePlan() 在 LanDispatchGate.withPathWrites() 保护下发布完整 Path Lifecycle snapshot；只有完整计划中的 Path Identity 删除才退休代际，单纯地址/广播快照变化不自动推进 Generation。
6. LanPathIdentity、LanNetworkPath.snapshotFingerprint()、LanPathVersion 和 LanPathGenerationRegistry 分别表达逻辑 Path Identity、动态快照、Service Epoch/Path Generation；不能合并成一个字符串或一个“当前 IP”。

当前已存在的职责组件：
- NetworkSnapshotProvider / LanNetworkEventFilter：系统网络事实与事件过滤。
- LanPathIdentity / LanNetworkPath：逻辑路径身份与不可变快照。
- LanPathLifecycle / LanPathGenerationRegistry：完整计划发布、Path Generation 和旧代际退休。
- LanDispatchGate：Service Gate + Path Gate，统一 dispatch 与 Path 写入的序列化边界。
- LanPathResourceOwner：具体 Path 资源实例的可撤销所有权。

### 3.2 Listener、Socket 与资源租约

Android Listener 不是 Peer Route，也不是 Path Identity：

- LanChatListenerRuntime.Lease 绑定具体 ListenerKey、Socket、Generation、PathVersion 和 ResourceOwner。
- LanChatListenerInstance 代表具体运行实例及接收线程。
- LanChatPathRegistry 同时保存 Listener 登记和 Peer×Path RouteBinding；Listener 替换/移除会按 Path 清理其绑定。
- LanChatPathDatagramSender 不拥有 Socket 或 Lease，只接受捕获的 DispatchContext，并在发送时通过既有 Path Gate。
- Path Gate 内只做短时内存检查和单次 UDP send；物理 close、thread join、Store drain 不在 Gate 临界区内。

Path Plan 发布、Listener 安装/移除和资源 Owner 撤销已有统一 Gate 方向。ServiceRegistrationGate 解决系统回调注册/注销生命周期；LanDispatchGate 解决 Path/Socket/Service dispatch 生命周期，两者职责不同，不应合并。

### 3.3 Peer、Route 与持久化事实

Android 当前分成两类状态：

- LanChatPathRegistry：当前 Service Epoch 内的内存 Peer×Path RouteBinding，绑定具体 Listener Generation 和 endpoint；它是多 Listener 场景的路由选择与发送候选权威。
- LanChatStore：持久化 Outbox/Inbox、目标 ACK/重试等业务事实，并保存一行/Peer 的兼容性 admission marker；该 peer-wide marker 不是多路径 Route Registry 的替代物。

Peer 身份、Path、Listener Lease、RouteBinding 和 Outbox Target 不能相互替代。普通 HELLO、IP 变化或未认证 ACK 不能直接激活 Route；Peer×Path 必须经过认证挑战和当前 Listener/Path 绑定。

### 3.4 Android 消息、ACK、恢复与传输

当前主要职责：

- LanChatStore：消息、目标快照、Inbox/Outbox、ACK 和持久化重试事实。
- LanPeerDiscoveryBackoff / LanChatOutboxWakeTimer / LanChatScheduler：Peer 退避、Outbox deadline 和有界调度。
- LanAdaptiveRouteSelector：从当前 Peer×Path RouteBinding 中选择路径。
- LanChatTargetDispatchCoordinator / LanChatTargetDatagramDispatcher：按 messageId + peerId 串行化目标状态和 ACK 检查。
- LanChatPathDatagramSender + LanDispatchGate：Path/Listener/Owner 约束下执行 UDP 发送。
- LanChatFragmentWindowBuilder / LanChatFragmentPayloadCache：分片构建与有界窗口。

Target Dispatch Gate 与 Path Gate 解决不同问题：前者保护目标 ACK/分片状态，后者保护 Path/Listener/Socket 代际。它们必须按明确锁顺序协作，不能互相替代。

### 3.5 LAN File Transfer 的边界

File Transfer 是 LAN-P2P 的相邻子系统，但不是 Chat 的放大版本：

- LanTransferStore / LanTransferFilesystem 保存独立传输任务与文件状态。
- LanTransferTcpListener、LanTransferPairingControlHost、LanTransferDiscovery 分别承担 TCP 数据监听、配对控制和发现。
- 它们复用共享 Path Lifecycle/PathVersion，但有独立 Listener/ResourceOwner、配对会话和 Store。
- TrackingService 目前协调 Chat 与 Transfer 的 Path 刷新和 Service 销毁；两者不能共用 Chat Outbox、chat.ack 或 fragment bitmap。
- 本次只审计二者的 Path/Lifecycle 接口边界，不等同于完成 File Transfer 数据面、安全或断点续传的全面审计。

### 3.6 Python 三服务架构

Python 当前分为：

- lan_p2p_network_paths.py：Linux IP_PKTINFO recvmsg/sendmsg、Windows WSARecvMsg/WSASendMsg、IngressPath/IPv4InterfacePath 和 path-bound UDP I/O；OS 结构集中在适配器，不泄漏到业务服务。
- lan_p2p_core.py：共享 v2 envelope/HMAC、Peer/Peer×Path schema、nonce challenge、Outbox/Inbox、分片/ACK、持久化和有界 Dispatcher。
- server2.py、rescue2.py、chat.py：各自的 UDP Listener、服务身份/DB scope、协议处理、恢复 worker 和业务适配；通过共享 core 保持共同协议语义，但不是同一进程或同一个数据库状态 owner。

入站数据路径：
UDP Listener → recv_datagram_with_path() → BoundedPacketDispatcher → authenticated packet handler → record_peer()（仅记录 suspect 观察）→ nonce/path/endpoint 匹配的 complete_peer_challenge() → lan_peer_routes 激活对应 Peer×Path Route。

回复、ACK 和 challenge response 已使用 send_datagram_on_path()；固定目标 Chat/Recovery data egress 尚未全部使用同一条 Path-bound authorization path，这是 BC-06D 的重点。

### 3.7 跨平台统一概念，不统一内部实现

Android 与 Python 必须遵守相同的概念约束：Peer Identity ≠ Path ≠ Listener/Socket ≠ Route ≠ Outbox Target；发送必须绑定当前已验证的 Peer×Path；旧 endpoint 只能是历史/诊断证据，不能成为新的发送授权。

但两端 Path token 不能直接复制：
- Android Path Identity 包含本机 Network/Interface 语义，PathVersion 受 Service Epoch 限定；动态地址/Prefix/Broadcast 属于 snapshot。
- Python path_fingerprint 由本机 interface name + local IPv4 + prefix 规范化得到；interface index 是当前运行时绑定。
- Python fingerprint 不是远端网卡 ID，也不是 Android Network 对象身份；任何 wire protocol 都不应暴露或依赖这些本地 token。

## 4. 状态所有权矩阵（当前实现校准）

| 状态/资源 | 当前权威 owner | 生命周期/边界 | 审计判断 |
|---|---|---|---|
| Android Service Epoch | TrackingService | onCreate → onDestroy | 保留在组合根 |
| 系统 NetworkCallback / Hotspot Receiver | TrackingService 注册；NetworkSnapshotProvider / EventFilter 协助处理 | 注册门禁、事件过滤、失败注销交接 | 可继续渐进提取，不另建全局网络管理器 |
| Android Path Identity / Generation | LanPathLifecycle + LanPathGenerationRegistry | 完整 Path Plan、Service Epoch、Generation | 边界清晰 |
| Android Listener Lease / Socket / Resource Owner | LanChatListenerRuntime / ListenerInstance / LanPathResourceOwner | Path 安装、替换、退休、Service 销毁 | 边界清晰，Gate 必须保持统一 |
| Android Peer×Path Route | LanChatPathRegistry | 认证挑战后发布；当前 Service Epoch 内有效 | 状态 owner 明确，但写入 Gate 尚未统一 |
| Android durable Chat business state | LanChatStore | Outbox/Inbox/ACK/目标重试 | 边界清晰 |
| Android Target dispatch/ACK serialization | LanChatTargetDispatchCoordinator / Gate | messageId + peerId | 与 Path Gate 分层保留 |
| Android final Path send | LanChatPathDatagramSender + LanDispatchGate | 当前 PathVersion/Lease/Owner | 缺 exact RouteBinding final check |
| Android Chat orchestration | TrackingService | 当前仍持有大量 challenge、retry、ACK、fallback 和调度状态 | 未来重构对象，不应现在整类搬迁 |
| Android File Transfer state/resources | LanTransferStore / Filesystem / per-path runtime components | 独立于 Chat，复用 Path Lifecycle | 保持独立 |
| Python Peer identity | lan_peers | receiver_scope + peer_id | 仅身份/元数据 |
| Python Peer×Path Route | lan_peer_routes | receiver_scope + peer_id + path_fingerprint + route_version + lease | 设计方向正确，发送消费尚未闭合 |
| Python Outbox/Inbox/fragment state | lan_p2p_core.py SQLite APIs | 每服务 scope | 共享 core 是有价值的公共语义层 |
| Python OS Path I/O | lan_p2p_network_paths.py | 现有 UDP Socket；按数据报捕获 metadata | 正确隔离 OS 差异，需评估 active-burst 成本 |
| Python Recovery worker | 各服务当前 wrapper | 每服务一个 worker/event queue | 1 秒等待需由 BC-07B 单独处理 |

## 5. G0 确认的架构缺口与风险

### ARCH-G0-01 — Android RouteBinding 没有进入最终发送 Gate

- 证据：TrackingService.java 中 recordVerifiedPeer() 的路由发布调用约在 9435 行；recordLanChatDispatchFailure() 约在 8679–8690 行调用 recordDispatchFailure()；二者未处于 lanDispatchGate.withPathWrite(s) 临界区。
- LanChatPathDatagramSender.send() 只接受 LanChatDispatchContext；LanChatDispatchContext 保存 Listener Lease / PathVersion / ResourceOwner，不携带 exact Peer×Path RouteBinding。
- LanDispatchGate.dispatch() 检查 Service Epoch、PathVersion、ResourceOwner、Path Lifecycle，并执行 socket.send()，但没有检查精确 Peer ID、endpoint、RouteBinding 当前对象和 outbound eligibility。
- LanChatPathRegistry 的 synchronized monitor 不能替代 LanDispatchGate Path Write Gate；它不与 Path Gate 的 read/write 锁建立共同序列化。
- **处置：BC-06E 阻断项。** Route publish、dispatch suppression、route revoke/invalidation 必须在同一 Path Write Gate；最终 Sender 在 Gate 内检查精确 RouteBinding 与目标 endpoint。不能只在发送前 Gate 外做一次 isCurrentBinding()。

### ARCH-G0-02 — Android Registry 的普通 Fresh Route 读取带清理副作用

- getFreshPeerRouteBindings() / getFreshPeerRouteBinding() 在读取时删除 expired 或 listener 已失效的 route。
- 这使普通查询同时承担状态变更；若未来 Route mutations 统一到 Path Write Gate，这些隐式删除也必须迁移到 Gate-protected lifecycle operation。
- 普通读取应纯读；expired route 在查询时直接视为不可用，清理/退休由明确的受保护生命周期动作完成。
- **处置：纳入 BC-06E，不另造清理线程或定时器。**

### ARCH-G0-03 — Python 固定目标 unicast 仍有 endpoint-only 授权路径

- load_outgoing_fragment_targets_for_peer() 已返回 path_fingerprint、route_version、interface_name、interface_index、local_address、prefix_length。
- server2.py / rescue2.py / chat.py 的 _advance_v2_fragment_windows() 仍主要提取 endpoint，并将 Route Token 丢弃后传给 send_outgoing_fragment_window()。
- send_outgoing_fragment_window() 逐片调用 send_outgoing_packet()；send_outgoing_packet() 最终使用普通 sock.sendto()，不消费已保存的 Path metadata。
- mark_outgoing_attempt() 在网络发送前单独提交；查询、attempt、真实 send 之间没有共同 Route Version/Path/Lease 授权边界。
- 服务层 fallback_addr 不能作为固定目标 unicast 的可信授权来源。
- send_outbox_to_active_peers() helper 自身也保留 endpoint-only 发送语义；必须审计其所有真实调用点，不能因函数名或当前是否常用而遗漏。
- **处置：BC-06D 阻断项。** 单一 RecoverySnapshot 只作为候选；最终发送必须重新验证 exact route token、Lease、target/ACK/backoff，并使用 path-bound send；禁止失败后退回 sendto()。

### ARCH-G0-04 — Python ACK 来源被写入成功发送证据

- record_outgoing_fragment_ack() 当前更新 fragment bitmap / last_ack_at 的同时，也更新 last_endpoint 和 last_sent_endpoint。
- last_sent_endpoint 只能由本机 UDP send 成功后写入；入站 ACK 来源是独立 ingress 事实，不能覆盖发送证据。
- outgoing_ack_endpoint_matches() 当前主要依赖 last_sent_endpoint endpoint 字符串；BC-06D 应把 ACK ingress Path 与已成功发送的 Route token 一起纳入验证。
- **处置：BC-06D 必须修复；不改变 wire ACK 字段即可实现本机路径 provenance。**

### ARCH-G0-05 — Python 每个入站数据报都会重新枚举本机接口

- 三个服务的 recv_datagram_with_path() 调用没有传入 paths 快照；resolve_linux_ingress_path() / resolve_windows_ingress_path() 在 paths=None 时调用 enumerate_ipv4_paths()。
- enumerate_ipv4_paths() 会查询 psutil.net_if_stats() 与 psutil.net_if_addrs()。
- 这是入站数据报触发的本机接口枚举，不是主动网络扫描，也不是空闲轮询；但在长消息分片/ACK 突发时可能放大 CPU/系统调用成本。
- **处置：先建立 fragment/ACK burst CPU 与耗时基线。** 不为优化而增加周期接口轮询；只有测量证明成本显著，且有可靠失效策略时才评估 demand-driven snapshot reuse。缓存不能授权已失效接口。

### ARCH-G0-06 — Python Recovery worker 存在 1 秒等待循环

- server2.py、rescue2.py、chat.py 的 _retry_deferred_v2_peer_recoveries() 均使用 Event.wait(1.0)；监督循环还存在异常返回后的 time.sleep(1.0)。
- 该等待使 worker 即使没有 recovery event 也会周期性醒来检查；属于空闲唤醒成本，不应写成 near-zero idle energy 已经达成。
- **处置：由 BC-07B 单独评估 Event wake + deadline wait + Stop Event + interruptible backoff。** 不与 BC-06 的 Route/dispatch 改造合并。

### ARCH-G0-07 — Python Route retirement 不能靠臆造网络事件

- record_peer() 对新/变更 endpoint 创建或恢复 suspect Route；相同 binding 的普通观察只更新 last_seen，不续 Lease；complete_peer_challenge() 在匹配 nonce + endpoint + ingress Path 后激活并递增 route_version。
- schema 已有 retired 状态，但当前未发现一个可靠的持续接口事件源负责把本机接口消失转换成 Route retirement。
- 不能把远端 Peer 离线、source IP 改变或新接口出现，直接等同于本机旧 Path 失效；也不应增加周期扫描。
- **处置：BC-06C/D 以 Lease、monotonic route_version、Path-bound OS send 和 final authorization 为主；只有发现可靠事件源后才定义显式 retire 动作。** 不为形式完整增加 tombstone 清理框架。

### ARCH-G0-08 — Android Path/Listener 基础生命周期整体方向正确

- refreshLanChatListenerPathPlan() 使用完整 Path Plan，并在 Path Write Gate 下发布 Path Lifecycle 与计划；不完整快照保留 last-known-good。
- Listener 注册/移除和资源 Owner 撤销有 Path Gate；物理 Socket close / worker join 在 Gate 释放后执行。
- triggerRescueListener() 在 Listener 已运行时直接返回，不建立旧审计中所述的 8 秒自重排循环；失败重试走现有有界 ListenerRetryBackoff。
- onDestroy() 先关闭 Service/Path dispatch gate、撤销 Path Owner，再关闭 Transfer/Chat ingress、停止 Listener、shutdown executors，Store 在已接受的工作排空后关闭。
- **处置：保留既有设计，不因局部 RouteBinding 缺口而重写 Path/Listener 生命周期。** 仍需后续 race tests 与 OEM 现场验证。

### ARCH-G0-09 — Chat 与 File Transfer 应继续分域

- 二者共享 Path Lifecycle/PathVersion，但分别使用 Chat UDP Listener/Outbox/ACK 与 Transfer TCP Listener/Pairing/Transfer Store。
- **处置：保持共享 Path 基础、独立业务状态和传输生命周期；不要把文件传输并入 Chat 消息/ACK/Outbox。**

### ARCH-G0-10 — Path Token 跨平台概念统一，具体表示不强行统一

- Android 的 Service Epoch/Path Identity/Path Generation 与 Python 的 interface fingerprint/index 含义不同。
- **处置：共享 Route Authorization 的抽象契约，不复制 Android Network 对象或把 Python fingerprint 当成远端网卡身份；wire protocol 保持不变。**

## 6. G1：TrackingService 当前职责与未来重构边界

### 6.1 当前规模和职责分布

Integration 基线 TrackingService.java 为 12,698 行、约 733 KB；静态方法声明匹配约 196 项。按 LAN/Network/Peer/Listener/Transfer 相关字段名筛选约 97 个状态声明，其中约 10 个是 LAN Chat 专用 Executor/Scheduler 字段。这个计数是源码复杂度线索，不是运行时线程数或能耗测量。

LAN-P2P 相关代码横跨：
- 网络快照、NetworkCallback、Hotspot Receiver 和 Path Plan；
- Chat Primary/Secondary Listener、Socket、Lease、Owner 与 Path reconcile；
- File Transfer TCP Listener、Pairing Host、Discovery、Store；
- Peer HELLO/challenge/ACK、route admission、discovery backoff；
- Outbox persistence、retry planner、target selection、Path A→B fallback；
- short/fragment send、ACK ingress receipt、fragment continuation、Inbox projection；
- Service shutdown、Executor drain、Store close 和 callback unregister。

因此 TrackingService 的主要问题不是“缺少任何模块”，而是组合根仍直接承载了大量 LAN Chat/Transfer 业务协调状态与长调用链。现有组件已经覆盖部分底层 owner；重构重点应放在协调职责和状态归属，不应把已有类再包装一层。

### 6.2 必须留在 TrackingService 的职责

- Android Service 生命周期入口、Service Epoch 和终态销毁。
- 与 Android Framework 的生命周期接入：Foreground Service、系统回调注册/注销和启动/销毁交接。
- 创建并组合功能组件、注入依赖、按依赖顺序 start/stop。
- 把系统网络/热点/权限等事实转成有作用域的事件并交给对应组件。
- 必要的跨组件协调和生命周期诊断。
- 不持有所有业务状态，不实现全部协议/分片/路由算法，不让组件反向静态依赖 Service。

### 6.3 已有组件应继续拥有的职责

- NetworkSnapshotProvider / LanNetworkEventFilter：网络事实与事件过滤。
- LanPathLifecycle / LanPathGenerationRegistry：Path Identity/Generation/完整计划。
- LanDispatchGate / LanPathResourceOwner：最终 Path dispatch 与资源撤销边界。
- LanChatListenerRuntime / LanChatPathRegistry：Listener Lease 与 Peer×Path RouteBinding。
- LanChatStore：Chat durable business state。
- LanAdaptiveRouteSelector：Route candidate 选择。
- LanChatTargetDispatchCoordinator：message/peer 级目标状态序列化。
- LanChatPathDatagramSender：按已授权 Path 发送。
- LanTransferStore / LanTransferFilesystem / per-path Transfer runtime：独立文件传输状态与资源。

### 6.4 建议的渐进提取顺序（职责 seam，不是立即新建类清单）

1. **Path/Listener orchestration seam：** 在 BC-06E 统一 Route mutations 与 Path Write Gate 后，评估把 Path Plan → Lifecycle → Listener reconcile 的协调代码提取为一个窄组件。系统 NetworkCallback 仍可由 TrackingService 接收；新组件不得创建第二套 Network Manager、Listener fleet 或 scheduler。
2. **Peer discovery/control seam：** 在 RouteBinding admission、challenge、Peer backoff 和 ingress Path 语义稳定后，评估将 HELLO/challenge/ACK/Peer admission 的协调职责集中到一个 owner；不得另建 Peer/Route 数据副本。
3. **Chat delivery seam：** 在 BC-06D/E/F 完成后，评估将 Outbox planner、retry deadline、fragment continuation、ACK completion 和 Path-bound dispatch 的用例协调提取。LanChatStore、Registry、Selector、Sender 保持各自职责，不把所有实现塞进一个新的 LanChatManager。
4. **File Transfer seam：** 维持独立子系统；只有在真实调用图证明 TrackingService 的 Transfer orchestration 仍造成明显认知负担时，才提取其组合器。不得与 Chat 合并。
5. **Ingress processing seam：** 只有当认证 decode、命令/Chat dispatch、ACK receipt 和 Inbox persistence 的输入输出稳定且测试 seam 明确时才提取；不能为了缩短 TrackingService 文件而把每个方法拆成薄包装。

### 6.5 明确不做

- 不整体重写 TrackingService.java。
- 不立即创建 LanP2PManager、万能 EventBus、ServiceLocator 或全局 Network Manager。
- 不把 Path Identity、Path Generation、Listener Lease、Peer Route 和 Outbox Target 合并成单一 Connection 对象。
- 不将 Chat 和 File Transfer 合并。
- 不把所有 Executor 合并成一个线程池；线程隔离必须由队列延迟、拒绝策略、线程实际活跃和资源证据决定。
- 不以减少类数/文件行数作为提取成功标准；提取必须减少状态重复、依赖方向和修改影响范围。
- 不为未来 WAN/Relay/mesh 增加普通 LAN 单路径常驻扫描、轮询、线程或探测。

## 7. BC-06 与整体架构的对齐要求

BC-06 的目标和现有 BC-06A 设计基线保持不变：Peer 身份与 Peer×Path Route 分离、immutable RecoverySnapshot 只作为候选、final send 必须重新授权、Python Path metadata 使用本机 OS 事实、Android 在现有 Path Gate 内核验 exact RouteBinding、v2 wire envelope 不变。

实施约束：

- BC-06C：完成 schema version/migration、identity-only Peer、Peer×Path Route lifecycle、route_version 单调性、challenge 激活和保留规则；迁移不得把旧 endpoint 直接升级为 active route。
- BC-06D：所有固定目标短消息、分片、ACK continuation、completion probe 和 legacy helper 都必须通过同一个 route-token authorization contract；历史 endpoint/fallback_addr 不能授权 unicast。
- BC-06E：Route publish、dispatch suppression、retire/invalidation 与最终 Sender 检查使用同一个 Path Write Gate；普通 Registry 读取必须无副作用。
- BC-06F：测试必须进入真实 Service send/failure/fallback 链，Path A 真实发送失败后只允许使用新捕获且独立验证的 Path B；不能直接调用 fallback helper 代替生产调用链。
- 所有批次继续保持单路径快路径、有限窗口、无新增 idle polling/scan/worker/socket/lock；没有设备测量不得宣称近零能耗。

### 7.1 8-fragment flight 的事务边界待在 BC-06D 前明确

现有 BC-06A §5.2 明确允许 final authorization 事务覆盖一个数据报或一个最多 8 个数据报的 bounded fragment flight，并要求测量锁持有时间；它不是覆盖整条长消息、等待、sleep 或整个 retry 生命周期的无限事务。

此前讨论过 per-datagram transaction 的更严格方案。当前不把它写成已批准替代设计。BC-06D 实施前必须基于以下指标作最终选择：
- SQLite writer lock 的最大/分位持有时间；
- ACK bitmap 写入被阻塞的时间与 continuation 延迟；
- Path/Route 更新等待时间；
- 8 个 UDP send 的实际耗时与部分发送失败行为；
- 单次 attempt 预算、每片成功发送证据和 commit 失败后的 at-least-once 恢复语义。

无论选择每个数据报还是一个 bounded 8-fragment flight，事务都不得包含编码、接口枚举、等待、sleep、退避或非有界循环；发送失败不能抹掉已消耗的 attempt，也不能写入成功发送证据。

## 8. 感知、资源与近零空闲能耗检查

| 维度 | 当前证据 | 结论/待验证 |
|---|---|---|
| Android Network sensing | NetworkCallback、Wi-Fi callback、热点/tethering receiver；LanNetworkEventFilter | 设计为事件驱动；本次未测系统回调实际频率 |
| Android Path reconcile | 完整快照、Gate-protected reconcile；不完整快照保留 last-known-good | 不需要新增周期扫描 |
| Android Listener | Primary/Secondary 按 Path Plan 安装；已运行时 trigger 是 no-op；失败重试有界 | 结构上避免健康 Listener 自重排；OEM 后台行为未测 |
| Android timers | Outbox deadline、ACK grace、retry backoff、Listener failure retry | 应为有界任务，不等于固定轮询；本次未做运行时 wakeup trace |
| Android Socket/MulticastLock | Listener Instance/Lease/Owner；销毁时先 revoke，再关闭 Socket/worker；MulticastLock 由 Listener 生命周期释放 | 生命周期边界存在；真机/Doze/OEM 仍需验证 |
| Python Path mapping | 每个入站数据报解析 OS metadata，并可能重新查询接口 | 活动流量 CPU 成本待测；不属于 idle polling |
| Python recovery worker | 三服务 Event.wait(1.0)，监督异常路径 sleep(1.0) | 存在一秒级空闲唤醒；BC-07B 单独处理 |
| Python Listener/Socket | 复用每服务既有 UDP Socket 与 bounded dispatcher | BC-06B 未新增 per-interface socket/thread |
| Battery/CPU | 本次没有设备测量、功耗轨迹或长时间 idle profile | 不作 near-zero-energy 已实现的声明 |

**能源结论：** Android 网络感知与 Path reconcile 的设计方向符合事件驱动原则；Python worker 的一秒等待尚未达到严格的无事件不唤醒目标。Path metadata 的接口枚举成本是活动突发开销。当前证据只支持上述源码层判断，不支持真实电池功耗或“近零能耗已验证”的结论。

## 9. 审计边界与未验证项

本次不宣称完成：
- 全部 LAN-P2P 协议安全、重放、身份密钥轮换或混合版本威胁模型审计；
- File Transfer 全数据面、断点续传、文件系统原子提交和磁盘配额审计；
- TrackingService 全应用功能、定位/报告/权限/后台存活等完整重构审计；
- Python 三服务 Stop/Graceful shutdown 动态验证（BC-07B/BC-08）；
- Linux/Windows 当前 HEAD 全量测试、Android 单测、AVD、Armbian、OEM 或真实设备验收；
- CPU、wakeups、network traffic 或 battery 的实测。

当前 BC-06C 精确 SHA 2489db78f2279d075d5f8b7f24f8a0b2198b774c 对应 Run #4749 / ID 52035518822 已全部 Jobs 到终态；Python 全量测试 673 项中有 23 failures、15 errors、1 skipped，其余适用作业通过。该失败集合与前一基线 Run #4748 相同，不能写成 BC-06C 已通过，也不能将既有失败直接归因于本次 G0/G1 审计。详细失败分类仍按 BC-06C/CI 记录处理。

## 10. 唯一后续执行顺序

1. 将本报告与治理事件、工作线索引同步完成；这一步只改文档。
2. 对 BC-06A/BC-06C 设计做一次有限校准：明确 Android Route mutation Gate、Python final route token、ACK provenance，以及 8-fragment bounded transaction 的最终边界。
3. 恢复 BC-06C：补齐 schema 约束、atomic migration、route lifecycle/tombstone/route_version 测试；先解决或明确既有 Python CI failure baseline，再以精确 SHA 完成全部必要 Jobs。
4. 进入 BC-06D Python snapshot/final dispatch，再进入 BC-06E Android final RouteBinding Gate，最后 BC-06F cross-platform race/CI。
5. BC-06F 稳定后，才启动 TrackingService LAN-P2P 渐进提取；一次一个职责 seam，保持原有模块和生产调用链测试。
6. 任何 Production runtime promotion、PR merge、APK install、service restart、Armbian 或真实设备操作仍需独立授权。

**当前结论：** G0/G1 静态架构审计完成；BC-06 不需要推倒重来，但必须先补齐 Route/Path 最终授权一致性。TrackingService 重构应在 BC-06 契约稳定后渐进实施，不提前进行全类拆分。

## 11. BC-06A/C/D/E cross-module contract calibration — 2026-12-27

This section supplements G0/G1 with exact implementation contracts, based on Integration runtime code at 2489db78f2279d075d5f8b7f24f8a0b2198b774c (Integration docs-only HEAD at review time: 1fb163366553e043191bcc1a0158127de7f1f7c1).

- Android: LanChatPathDatagramSender currently validates PathVersion/Listener Lease/ResourceOwner but not the exact Peer×Path RouteBinding. RouteBinding.pathVersion.pathIdentity supplies the correct existing Path Gate key. Route publication (TrackingService around line 9435) and dispatch-failure suppression (around line 8682) are outside Path Write Gate; listener registration/removal and Path retirement already use it. Final send must check exact binding, peer/endpoint/socket/listener generation, outbound eligibility and unexpired Lease inside the existing Path Gate. Registry fresh-route reads must become pure.
- Python: existing lan_outbox_targets already has four Path-token provenance columns, and route-aware loaders already return route/interface metadata. The three service wrappers discard those tokens for initial short/long sends, recovery and fragment continuation. The shared send_outbox_to_active_peers() is called by all three services and still authorizes sends from persisted endpoints even if a route is suspect/expired. fallback_addr is also used by continuation. BC-06D must funnel every fixed-target send through one token-consuming final dispatcher and the existing send_datagram_on_path() adapter; no endpoint-only fallback.
- Discovery broadcast: remains distinct from fixed-target unicast, but current discovery short/fragment helpers use ordinary sendto() with destination tuples. Retain each explicit local interface Path and use path-bound broadcast egress; broadcast ACK admission remains bounded to the open initial window/first eight fragments and never grants unicast route trust.
- ACK provenance: record_outgoing_fragment_ack() currently writes ACK ingress endpoint into last_endpoint and last_sent_endpoint, including first unknown-recipient discovery admission. Separate ACK-ingress evidence from local successful-send evidence; last_sent_* is written only after successful local fixed-target egress. ACK matching must include local ingress Path metadata while preserving legitimate ACKs for already-sent datagrams after the current route changes.
- Transaction boundary: retain the BC-06A-approved one-datagram-or-one-bounded-flight choice. Current baseline remains one BEGIN IMMEDIATE transaction for at most eight fragments, one retry attempt per flight, fresh ACK bitmap and exact route revalidation, per-datagram success evidence. Measure lock hold/ACK wait/route update wait/partial failure before considering a separate per-datagram transaction revision.
- BC-06C schema: current four tests do not yet cover all NOT NULL attributes, index UNIQUE/partial flags, target Path-token columns, atomic rollback/cache consistency or full business-row preservation. The validator does not yet cover those properties. Use the existing migration gate; do not add a framework or speculative retirement polling.
- Energy: no new runtime resource is authorized. Per-datagram interface enumeration is active-burst cost; 1-second recovery Event waits remain BC-07B. No battery/CPU measurements.
- Status: contract calibration is recorded, not implementation. BC-06C remains OPEN. Run #4749 remains failed (673 Python tests: 23 failures, 15 errors, 1 skipped); this review ran no tests/CI.


## 12. Run #4749 failure baseline triage — 2026-12-27

- Run #4749 / 52035518822, exact code SHA 2489db78f2279d075d5f8b7f24f8a0b2198b774c. All 12 jobs reached terminal state: 10 SUCCESS, Python FAILURE, Android APK build SKIPPED by change detection. Python job 160891892121: 673 tests, 23 failures, 15 errors, 1 skipped.
- Static log triage found old-schema tests still reading route columns from lan_peers; source-contract tests anchored to sock.sendto after Path-bound ingress reply migration; AST-executed test handlers missing send_datagram_on_path injection; restart scripts importing _record_peer but calling record_peer; active-route tests using record_peer(status='active') without ingress Path/challenge; suspect-route and no-lease fragment retry expectations contrary to the approved fail-closed model.
- Real UDP ACK timeouts used 127.0.0.1. The receiver logs show fragments durably stored but no ACK. Production Path enumeration intentionally excludes loopback, so the missing ingress Path is correctly rejected. Use a test-only loopback Path injection; do not weaken production.
- A real code-contract defect remains: retry query uses overloaded last_endpoint even though mark_outgoing_attempt writes last_attempt_endpoint and ACK processing also writes last_endpoint. BC-06D must use attempt provenance for cooldown and keep ACK ingress separate from last_sent provenance.
- These findings do not close the run. Re-run after one consolidated Integration-only fixture/schema batch and classify every residual failure from fresh logs. No Production runtime or device action.


## 13. BC-06C Integration implementation closeout (2026-12-27)

This section supersedes the earlier §12 triage's BC-06C remains open next-action status. Earlier failures remain historical evidence; final accepted code/test evidence is the exact-SHA Integration run below.

- Integration tested code SHA: 605b678505c031409d24fd06636c66c278ad7f26; implementation/test commits: 270d8f30, 7e7d7659, 01070388, 605b6785.
- Actions Run #4756 / ID 52054207601: completed success, 12 jobs terminal (11 success, APK build skipped by Android change detection). Python 680 tests / 1 skipped / all passed. Windows socket binding, cross-platform three-node simulation, Rescue2 reference models, RS/CH minimal packages, Android E4 process/SQLite isolation, and dual-AVD direct bidirectional UDP topology smoke passed.
- Runtime corrections on Integration: _route_path_fields() accepts the actual interface snapshot's address as well as ingress receipt local_address; load_active_pending_targets() filters exhausted attempts and outbox states that are not dispatchable. The pre-existing last_attempt_endpoint due-query correction is now covered by endpoint-change retry tests.
- Schema/lifecycle evidence: strict challenge/index checks, future schema-version refusal, atomic migration rollback and business-row/cache preservation, A→B→A route-version monotonicity, and no lease renewal from unauthenticated same-binding observation.
- UDP listener tests inject loopback Path metadata only at the test seam and forward sendmsg; production loopback enumeration remains fail-closed. No wire protocol or schema-version change.

### Resource and energy review

No new production thread, timer, polling loop, scan, socket, multicast lock, or background worker was added. Path conversion is pure validation. The additional outbox join/filters run only on existing dispatch queries and create no idle wakeups or network traffic; query cost was not benchmarked. No measured near-zero-energy claim is made.

### Production boundary

- Production runtime remains at code baseline efc1d93ea0cb409276efcf5757c15ccf315dd304; BC-06C code is not promoted or merged. PR #17/#19 remain Draft/Open/Unmerged.
- No deployment, server restart, APK installation, physical-device action, or Armbian smoke occurred. CI AVD evidence does not replace OEM field evidence.
- BC-06C is complete on Integration. BC-06D (immutable RecoverySnapshot, CAS/revalidation, final path-bound dispatch) is the next dependent slice and requires separate authorization.


## 14. BC-06D first implementation-readiness audit (2026-12-27)

Audited Integration runtime SHA 605b678505c031409d24fd06636c66c278ad7f26; Integration docs head e51b108a7b442f9d33dcdd732f36ec23a3910dec. Canonical findings and test matrix are in Integration Peer×Path recovery architecture §16.

Confirmed: loaders return mutable/incoherent candidate data; all three service wrappers discard Path tokens and fragment continuation can use fallback_addr; retry admission lacks final Route/target CAS; fixed-target send still uses sendto(); Path-token columns are schema-only; fragments do not share one bounded max-eight BEGIN IMMEDIATE authorization transaction; ACK prevalidation and persistence are split without ingress-Path-bound evidence; explicit-interface discovery broadcast remains endpoint-only.

Correction to older §13.3: record_outgoing_fragment_ack() writes last_ack_at/last_endpoint, not last_sent_endpoint. Successful-send persistence writes endpoint-only last_sent_endpoint; Path token columns are unused by runtime.

Recommended: frozen one-target RecoverySnapshot from a side-effect-free coherent read; final BEGIN IMMEDIATE exact Route/Path/lease/Outbox/target/backoff/bitmap CAS; one retry charge per max-eight flight; all fixed-target and explicit-interface discovery egress through send_datagram_on_path(); no endpoint or sendto fallback.

**Decision resolved by user approval (GOV-2026-12-27-06):** retain the latest-successful-egress single slot; do not add a historical egress-evidence ledger/table. For a known fixed target, ACK acceptance requires authenticated sender endpoint + OS-derived ingress Path fingerprint to match the latest successful-egress slot. If a later successful send on Path B overwrites Path A, a late A ACK is rejected and remaining fragments may be benignly retransmitted through a fresh current route. A failed datagram does not overwrite the slot; earlier successful datagrams in a partially failed flight remain the latest slot. ACK-ingress, attempt and successful-egress provenance remain separate. BC-06D runtime was subsequently implemented and verified on Integration tested head `ee304613713c42d6e55be67a2cb1104f21b3dde9`, Run #4765 / ID `52060577896`; see Integration architecture §16.6. Production runtime remains unmodified.


## 15. BC-06E Android final RouteBinding Gate source audit (2026-12-27)

Canonical source audit and test matrix: Integration `docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md` §16.7; Integration HEAD `3f9ca7dc75e7fdcb297ae166c846c77eaf22207b`.

- Current `LanChatPathDatagramSender` carries only `LanChatDispatchContext` + packet. Path/Listener checks are inside Path Gate, but exact Peer×Path RouteBinding is absent from the final send.
- `isCurrentLanChatTargetBinding()` is a pre-gate check; its non-null branch does not compare intended peer or endpoint and does not reject dispatch suppression. Route expiry is not checked by `isCurrentBinding()` / `isDispatchEligible()`.
- `recordVerifiedPeer()` route publication and `recordDispatchFailure()` suppression are outside Path Write Gate. Registry lookup methods prune stale/expired routes while reading. A cached endpoint path can reach unicast without carrying the exact captured RouteBinding.
- Required design reuses the existing Path Read/Write Gate and Registry monitor; no second gate or route registry. Exact binding, intended peer, packet endpoint, listener/socket/generation/PathVersion/Owner, suppression and lease deadline are validated immediately before send. Mutations use Path Write Gate; reads are side-effect-free; missing binding is challenge-only.
- Preserve target ACK gate and ACK ingress receipt semantics. Lock order: target ACK gate → Path Gate → Registry monitor; mutation: Path Gate → Registry monitor.
- Current `markAttempt()` is before final Path Gate; stale-route rejection after reservation may consume an attempt without a datagram. Keep SQLite outside Path Gate; compensation is a separate design decision.
- Existing tests cover listener replacement, route identity, ACK receipt retirement and real Path-A→Path-B fallback, but not same-listener Route A→B vs final-send barriers, exact peer/endpoint mismatch at the sender, expiry/suppression at the final gate, or read purity.
- No runtime/test/schema/wire/Production/PR/APK/device change in this audit. BC-06E implementation awaits separate explicit authorization; BC-06F/U28 remain open.


## 16. BC-06E Integration runtime implementation cross-map (2026-12-27)

The source audit in §15 was completed against an earlier Integration baseline. The subsequent user-approved implementation and verification are recorded canonically in Integration Peer×Path recovery architecture §16.8 and Integration Workstream Register §1319.

- Integration tested SHA: `b3657f7985cd400f86cf42558e3f63f43cc8514f`; exact-head Build Run #52079858428 completed 14/14 jobs success.
- Android report: 104 suites / 718 tests / 0 failures / 0 errors / 0 skipped. Python 686 passed / 1 skipped. Debug/slim Release builds, Windows socket binding, Windows/Linux three-node + Rescue2 + RS/CH, BC-06D contention, E4 process/SQLite isolation and dual-AVD direct UDP topology passed.
- E4 Gate 1 Run #52066769081 passed on parent SHA `2fb65ff9ca12694bc24237a64ea8b87485c1a8fd`; the only final-commit delta is a test-only file excluded by the Gate 1 trigger, so production Android sources are identical. This is runtime-source-equivalent evidence, not exact full-commit Gate 1.
- Implemented: exact captured RouteBinding/peer/endpoint final validation inside existing Path Read Gate; authenticated route publication and dispatch suppression under Path Write Gate; side-effect-free Registry candidate reads; endpoint-only cache is challenge-only; existing ACK gate/receipt semantics preserved. Tests cover both Path Gate race orderings, exact metadata mismatch, expiry/suppression, read purity, no-binding no-send, production Path-A→Path-B, fragment continuation/completion and ACK retirement.
- No new production thread/timer/polling/scan/socket/Listener/multicast/wake lock; no idle-energy measurement or near-zero-energy claim. Pre-gate attempt reservation may remain charged after stale-route rejection.
- Production runtime blobs remain unchanged and distinct from Integration. PR #17/#19 remain Draft/Open/Unmerged. No merge, deployment, APK installation, physical-device action or Armbian smoke. OEM RF/multi-interface/power-management evidence remains outstanding.
- **Disposition:** BC-06E is COMPLETE on Integration only. BC-06F remains OPEN; U28 remains OPEN pending cross-platform race/closeout and audit/field cross-map.


## 17. BC-06F cross-platform closeout and audit/field cross-map (2026-12-27)

Canonical technical detail: Integration Peer×Path recovery architecture §16.9; Integration Workstream Register §1320; Integration cumulative audit ledger §29.

- Exact tested Integration HEAD `0eb79f960a584c5a3b7b9048c848d745f92f14e0`; Build Run #52087552403 completed 14/14 jobs SUCCESS.
- Android 105 suites/720 tests; Python 688 passed/1 skipped on Ubuntu; Windows/Linux three-node simulator 57/57 each and BC-06D contention 2/2 each; Windows socket binding, Rescue2 reference model, RS/CH packages, E4 process/SQLite isolation and Debug/slim Release builds passed.
- Exact-HEAD dual-AVD direct UDP smoke passed; both instrumentation roles returned OK, sender received echo on first attempt, receiver echoed and consumed DONE. Separate Gate 1 Run #52085010794 passed on parent SHA cd9650f1 and is source-equivalent because only the ADB-timeout build workflow changed afterward.
- U28 original due-Peer/known-Peer endpoint TOCTOU is closed on Integration at the send-authorization layer: immutable per-target RecoverySnapshot + final exact Route/Path/Lease/Outbox/target/retry/bitmap CAS. BC-07B worker lifecycle, U39 observation ordering and U08 Peer-type handling remain separate.
- U01's slash and Unicode key-order defects are corrected in Integration Java and shared Python/Robolectric vectors pass. Actual ART API30/API35 vector tests and quote/backslash/control/malformed-UTF8/duplicate-key edge coverage remain open. U30's six packet-type candidate vectors are now adopted as a shared fixture.
- The previously documented ZTE→Rescue2 final-ACK gap has no post-change field trace or installed-version identity and remains UNVERIFIED. AVD evidence does not close OEM STA/AP/VPN/roaming/power-management or Armbian field validation.
- Production runtime remains unchanged; PR #17/#19 remain Draft/Open/Unmerged. No merge, deployment, APK installation or physical-device operation.
- No new runtime worker/timer/poll/scan/socket/Listener/multicast/wake lock; no battery/idle measurement or near-zero-energy claim.
- Disposition: BC-06F COMPLETE on Integration; U28 CLOSED on Integration code/CI layer; U01 remains PARTIALLY_FIXED / ART_VALIDATION_OPEN; field issues remain separately open.
