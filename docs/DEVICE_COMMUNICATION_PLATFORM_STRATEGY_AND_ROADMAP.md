# Device Finder 设备通信平台：架构方向与分阶段路线图

- 日期：2026-12-15
- 文档性质：长期产品/架构方向、阶段路线图与设计约束
- 权威位置：shua00/rebackmyphone3 / feature/lan-p2p-v2-only
- 状态：**STRATEGY RECORDED / CURRENT IMPLEMENTATION NOT AUTHORIZED BY THIS DOCUMENT**
- 关联文档：UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md、LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md、LAN_P2P_THREE_DEVICE_BASELINE_AND_MECHANISM_VALUE_LEDGER.md、PROJECT_WIDE_EVENT_DRIVEN_LOW_RESOURCE_DESIGN_PRINCIPLES.md

> 本文区分长期愿景与当前工程任务。不替代专项进度文档，不改变 Stage 0 → Framework Design Freeze → Implementation 门槛，不授权生产运行时代码、测试、协议、数据库、依赖、部署或设备安装变更。当前有效任务、候选 SHA、CI、真机证据和授权始终以 GOVERNANCE_MASTER.md 及专项证据为准。

## 1. 战略判断

Device Finder 的长期价值不应局限于一个能在局域网聊天的 Android 应用。更有延展性的方向是：

**建设以设备身份为中心、以真实可达路径为依据、以可靠业务协议为保障的去中心化设备通信平台。**

聊天是第一个验证业务，不是底层平台的全部定义。未来可以在同一通信底座上承载文件互传、设备状态同步、受控远程指令、诊断数据交换，以及在安全和资源条件满足后扩展其他实时业务。

这不意味着现在就建设通用 WAN 覆盖网络。正确顺序是：
1. 先把当前 IPv4 LAN P2P 的发现、身份、路径生命周期、逐 Peer 可靠投递和自动恢复做成可重复验证的产品能力。
2. 再从已验证实现中提取稳定的共享通信契约，让 Chat 与 Transfer 等业务复用身份、路径和会话能力。
3. 最后按真实需求和网络证据逐步扩展跨子网、主动出站会合、NAT 穿透及受控 Relay。

## 2. 为什么去中心化通信工程难

中心化 IM 通常把目录、在线状态、离线消息存储、推送、成员管理、滥用控制和运维监控集中在服务端。去中心化系统不能假设这些能力天然存在，必须明确由端点、可选协同服务或业务存储承担。

难点不只是路由，而是多个分布式系统问题的叠加：
- **可达性**：设备可能位于 NAT、CGNAT、防火墙、客户端隔离、不同子网或移动网络之后；发现到设备不代表能建立双向路径。
- **离线与持久化**：对端离线时，消息和文件任务必须有明确的本地保留、重试、过期和可选存储转发策略；没有可达端点或受信任存储节点时，不能承诺即时送达。
- **身份与信任**：IP、SSID、接口和网络位置都不是设备身份；路径变化不能改变 Peer 身份，也不能把一条路径的认证扩散到另一条路径。
- **并发与一致性**：多个 Peer、多个路径、异步 ACK、网络变化和进程生命周期可能交错；状态必须按目标和路径隔离，并具备幂等和可恢复语义。
- **移动平台约束**：Android 后台执行、进程回收、网络回调、OEM 省电策略和系统推送限制，都会影响“始终可达”的承诺。
- **资源与滥用**：无界扫描、广播、重试、转发或缓存会消耗电量、带宽和存储，并引入 DoS、隐私与成本风险。

去中心化不等于完全没有服务器。可选会合服务、推送通道或受控中继可以提升可达性，但必须明确其职责、信任边界、可用性依赖和退出行为。LAN 直连快路径不得依赖这些服务才能工作。

## 3. 产品目标与承诺边界

### 3.1 核心产品承诺
- 设备身份稳定，不因 IP、接口、SSID、网络或路径变化而改变。
- 在已验证可达的 LAN 路径上，设备可以不依赖互联网进行发现和通信。
- 网络变化可以造成短暂延迟，但路径恢复后系统应自动重新验证并恢复原有业务；不得把用户重新发送消息作为正常恢复机制。
- 消息按每个目标独立确认、持久化和重试；一个 Peer 成功不得替另一个 Peer 结算。
- 空闲时近零额外活动；感知能力常备，扫描/探测按事件和问题按需激活。
- 对不可达、离线、等待重试和已送达状态诚实呈现，不用“已发现”或“已发送”冒充“已送达”。

### 3.2 不作不现实承诺
- 不承诺任何 NAT、CGNAT、企业防火墙或运营商网络下都能纯 P2P 直连。
- 不承诺没有任何在线端点、存储节点或 Relay 时仍可向离线设备即时送达。
- 不把 Apple/Google 推送、目录、会合服务或 Relay 隐藏成“完全无中心依赖”；如使用，明确它们是可选辅助还是业务必需。
- 不以模拟器、loopback、CI 成功代替真实 Android、多 OEM、真实 Wi-Fi/热点/VPN 的现场证据。
- 不为追求通用框架而提前引入 Mesh 泛洪、复杂评分、在线学习或大量常驻模块。

## 4. 目标架构：共享通信底座，业务传输语义分离

目标结构采用分层与可插拔边界；它是概念架构，不要求立即按图拆出一组新模块。

### 4.1 业务层（独立语义）
- **Chat**：小消息、低延迟、逐 Peer ACK、Inbox/Outbox、去重、消息过期和有限重试。
- **File Transfer**：Offer/接受或拒绝、分块、哈希校验、断点续传、背压、并发/带宽限制、文件任务恢复。
- **Device Command / Rescue**：稳定 commandId/operationId、授权、TTL、幂等执行账本、接收确认与执行结果分离。
- **State / Diagnostics Sync**：版本化状态快照、增量同步、隐私过滤和有界缓存。
- 未来语音/实时媒体如确有需求，应独立评估时延、抖动、带宽和会话控制，不直接复用 Chat 的可靠消息队列。

### 4.2 共享通信底座
1. **Peer Identity & Trust**：稳定设备身份、密钥/认证状态、配对和撤销。
2. **Discovery Providers**：LAN 广播/组播、NSD、用户邀请、已认证会话中的端点交换、未来目录/会合服务。Provider 产生候选，不直接授予路由权限。
3. **Network Awareness**：本机网络事实、接口/Network 事件、Observation Snapshot、事实来源与有效期。
4. **Path & Route Registry**：Peer×Path、Endpoint、Generation、Lease、Listener/Socket/Owner 精确关联。
5. **Session / Security**：已认证会话、密钥更新、会话过期、重放保护和权限范围。
6. **Route Selection & Recovery**：先过滤无效/未认证路径，再依据真实成功、RTT、失败、资源和业务偏好做确定性选择；备用路径有界。
7. **Transport Providers**：UDP/TCP 等 LAN 传输、未来跨网络出站会话或 Relay 适配器。
8. **Observability & Resource Governance**：稳定错误分类、恢复时间、包量、Listener/Socket churn、CPU/唤醒、流量/存储预算；敏感内容默认不记录。

共享底座提供身份、路径、会话和传输能力，不替业务决定消息是否完成、文件是否完整或命令是否执行成功。

### 4.3 必须分离的语义

| 能力 | Chat | File Transfer | Command |
|---|---|---|---|
| 可靠性单位 | 单条消息 × 目标 Peer | 文件任务 × 数据块 | 单个操作/命令 |
| 成功定义 | 接收端 Inbox 持久化并 ACK | 全部块校验且文件提交完成 | 接收、执行、结果分别确认 |
| 重试 | 消息级、目标级 | 块级/任务级 | 同一 operationId 幂等重试 |
| 顺序 | 按业务定义的消息顺序 | 块可并行，提交时校验 | 依赖/过期/执行顺序规则 |
| 存储 | Inbox / Outbox | 文件元数据、块状态、临时文件 | 命令账本和结果 |
| 流控 | 小包、低延迟、有界队列 | 背压、并发、带宽/磁盘预算 | 优先级、deadline、权限限制 |

**统一路由不等于统一传输协议、统一队列、统一数据库或统一 ACK。**

## 5. 现有机制与目标架构映射

现有机制应先证明价值、稳定契约，再考虑抽象；不得仅因未来平台愿景而机械拆分。

| 当前机制/边界 | 目标平台职责 | 决策 |
|---|---|---|
| Peer Identity / authenticated peer | 统一设备身份与信任 | 保留；不以 IP 代替身份 |
| Network Snapshot / callbacks | Network Awareness | 保留平台适配边界；验证事件准确性和空闲成本 |
| Path Identity / Generation | Path Lifecycle | 保留；区分逻辑路径代际与资源实例 |
| Listener Lease / Resource Owner | Transport resource lifecycle | 保留精确所有权；不跨端共享 Owner |
| Peer×Path Registry / RouteBinding | Route Registry | 保留为路由事实边界 |
| LanDispatchGate / Path Write Gate | 路径变更与发送授权协调 | 保留；策略层不得绕过 |
| LanAdaptiveRouteSelector | Route Selection | 先完成真实反馈闭环；不新建平行 Selector |
| AckIngressReceipt | Chat ACK ingress proof | 保留为 Chat 可靠性机制，不泛化成所有业务通用 ACK |
| Inbox / Outbox / fragment ACK | Chat reliable delivery | 继续由 Chat 业务拥有 |
| Transfer task / chunk state | File Transfer reliability | 独立演进，不复用 Chat 消息账本 |
| TrackingService | Android 组合根/平台生命周期入口 | 渐进式结构拆分；不新增第二个全局总控 Service |

特别注意：lanSocketGeneration、Path Generation、Service Epoch、Resource Owner 和业务消息/会话 ID 属于不同生命周期/身份域，不得为“统一”而合并。

## 6. 分阶段路线图

阶段按退出条件推进，不以日历日期或代码模块数量作为完成标准。

### Phase 0 — LAN 可靠性收敛（当前唯一近期主线）
目标：证明现有 LAN P2P v2 在真实 Android 网络环境中可靠，建立可重复 Baseline。

范围：
- 普通 Wi-Fi LAN、无 Internet LAN、Android↔Android、Android↔Python。
- 三设备发现、六个有向收发方向、逐 Peer ACK、群发目标隔离。
- 普通短消息和长消息/分片的完整接收、持久化、ACK、重复/迟到分片处理。
- 网络断开/恢复、IP/接口变化、热点/STA+AP、VPN 影响和 Listener 生命周期。
- 无接收者、部分 Peer 离线、Peer 回归、原始 Outbox 自动送达和最终停止发现。
- 空闲 30 分钟、长期运行和资源/Discovery 负载测量。

退出条件：
- 三台真实设备按固定 APK SHA/commit/网络拓扑完成 Baseline；每个场景有 PASS/FAIL/NOT RUN/INSUFFICIENT 结论。
- 关键消息不丢失、不重复入箱；每个目标 ACK 独立；部分目标失败不污染已成功目标。
- 路径变化只影响相关 Peer×Path；旧 Generation/Listener 事件不能污染新路径。
- 网络恢复后原消息自动恢复投递，不要求用户重发或手动刷新。
- 空闲状态无扫描风暴、无无界 HELLO/Challenge、无持续 Listener/Socket churn；资源数据有实测基线。
- 自动化测试与真实 L2/OEM/真机证据分别标注；CI 成功不等于 Phase 0 退出。

当前注意：本文不重述候选分支实时状态。#3830 的静态审查/CI 证据不等于真机验收；Primary/Secondary discovery 节流一致性和完整长尾服务级场景仍按专项结论验证。三设备 Baseline 文档是本阶段测试执行入口。

### Phase 1 — 共享通信契约冻结（Phase 0 之后）
目标：先冻结契约，再做最小抽象，不做大规模重写。

需要定义：
- Peer Identity、Trust、Endpoint Candidate、Path Identity、Path Generation、Lease、Session 的词汇与生命周期。
- Discovery Provider 输出契约（候选、来源、时间、有效期、能力声明），以及候选到认证路由的晋升条件。
- RouteBinding/Transport Session 的业务消费接口、失效通知、发送预算和错误分类。
- Chat 与 Transfer/Command 的业务隔离、权限隔离、资源隔离和可靠性边界。
- Android 与 Python/Linux 的字段语义对齐；平台特有字段保留在 Adapter，不伪造跨平台相等。
- 向后兼容、版本协商、撤销、过期和诊断隐私规则。

退出条件：
- 现有代码映射完成，重复状态/所有权冲突有明确处理方案。
- 以 ADR 记录每个不可逆架构决定、备选方案、证据、风险和回滚策略。
- 单路径快路径与已有 LAN 可靠性测试作为架构冻结回归门槛。
- 没有因抽象而增加无需求的线程、定时器、数据库或第三方依赖。
- Framework Design Freeze 经治理流程明确通过。

### Phase 2 — File Transfer 复用 LAN 通信底座
目标：在 LAN 可靠性基础上实现 Android↔Android / Android↔Rescue2 文件互传。

范围：
- 设备选择、文件 Offer、接收端接受/拒绝、进度、取消和结果。
- 文件会话独立授权与认证；不把“Peer 可聊天”视为“自动允许接收文件”。
- 分块传输、块哈希/全文件 SHA-256、断点续传、重复块幂等、磁盘空间检查、临时文件原子提交。
- 背压、并发数、带宽上限、电量/后台限制和存储清理策略。
- 网络切换时复用 Peer/Path 能力，文件任务按块恢复；不重建聊天队列。
- 小文件与大文件、接收中断、进程重启、磁盘不足、文件篡改和拒绝接收测试。

退出条件：
- 任务状态、文件完整性、权限、失败/取消语义明确。
- 断点续传不重复提交、不接受损坏文件。
- 文件传输负载不会饿死 Chat/设备控制；资源预算和优先级经过实测。
- LAN 直连不可用时明确报告，不伪称已有 WAN/Relay 能力。

### Phase 3 — 跨子网与 WAN 可达性研究/试验
推荐次序：
1. 普通路由可达的跨子网直连（验证路由、防火墙和监听前置条件）。
2. 设备主动出站连接到可达的会合入口，解决身份发现和控制会话保持。
3. 评估 ICE/STUN 类候选收集与 UDP hole punching，在家庭路由器、企业网络、移动运营商、CGNAT 和 VPN 矩阵中测量成功边界。
4. 仅在直连失败且双方可达 Relay 时，引入受控中继；明确端到端加密、配额、费用、保留时间、滥用防护和单点依赖。
5. 依据真实 RTT、成功率、恢复时间、流量成本和能耗决定路径偏好。

退出条件：
- 每一种连接方式都有成功条件、失败条件、支持矩阵和回退路径。
- 会合/目录/Relay 服务的可用性依赖透明可见；LAN 无互联网时仍可独立工作。
- 无法连接时返回准确不可达原因，不无限打洞或扫描。
- NAT 穿透仅报告实测范围，不承诺普遍成功。

### Phase 4 — 多业务平台化与规模治理（远景）
- 按业务类型进行优先级、路径偏好和资源配额管理。
- 可选目录/会合/Relay 高可用、密钥与设备撤销、版本兼容和升级策略。
- 群组成员变更、端到端加密密钥管理、冲突与因果顺序策略。
- 可选端点协同转发，必须独立授权、防环路、限流、TTL、审计和退出。
- Android、Windows/Linux 等平台按需求推进；不为平台数量提前抽象。
- 策略规则可版本化、签名、灰度、回滚；只有样本充足才评估质量评分或学习机制。

退出条件：
- 每个业务有独立威胁模型、数据生命周期、幂等与资源预算。
- 通信底座升级不破坏旧业务协议；每个 Adapter 有兼容性与现场验收矩阵。
- 服务端辅助能力失效时，仍保留承诺范围内的 LAN 直连与本地可靠性。
- 有可运营的诊断、升级、密钥撤销、滥用控制和成本治理方案。

## 7. 框架与工程治理

### 7.1 设计决策框架
所有新增架构/模块先回答：
1. 它解决哪个已观察或明确的用户问题？
2. 属于身份、发现、路径、会话、传输、业务可靠性还是运维治理？
3. 是否已有组件负责？能否扩展现有契约而非新增平行状态？
4. 失败时谁拥有状态、资源、重试和最终清理权？
5. 如何证明有效？有哪些反例、故障注入和真机证据？
6. 对单路径 CPU、唤醒、广播、线程、Socket、内存、磁盘和流量的成本是多少？
7. 如何关闭、降级、回滚并保持旧 LAN 快路径？

答不清楚时先做只读审计/实验，不新增运行时代码。

### 7.2 机制价值治理
使用现有机制台账分类：
- KEEP：已有问题和证据支持，保留。
- KEEP / SIMPLIFY：机制必要，但压缩重复状态和协调面。
- VALIDATE：设计合理但收益/因果未证明，先验证。
- DEFER：远期能力，当前不投入。
- REJECT：有证据证明不必要或语义错误，才移除。

模块数量、抽象层数和代码行数都不是目标。优先减少重复状态、重复调度器、重复所有权和重复协议。

### 7.3 测试证据分级
- 静态审计：代码结构和调用链，不证明运行时可达。
- 单元/契约测试：局部规则，不证明完整服务协作。
- Service/loopback 集成：真实进程/Socket/SQLite 的限定环境，不证明物理 L2。
- CI：指定 SHA 的自动化任务结果，不证明设备现场。
- 真机 LAN：真实设备/网络/系统行为。
- 跨网络现场：真实路由器、运营商、NAT、VPN 和 Relay 行为。

不能把低层证据升级描述为高层结论。关键结论保留原始日志、精确 SHA、APK hash、拓扑、时间和人为操作记录。

### 7.4 复杂度与资源预算
- 单路径常态优先 O(1) 或等价常数成本。
- 事件驱动优先；重复事件合并；探测按 Peer×Path 定向、冷却、退避、并发上限和 TTL。
- 不新增无明确任务的常驻线程、周期定时器、全接口扫描或无界广播。
- Chat、File、Command 各自有队列/存储/重试预算；大文件不能阻塞小消息和控制流。
- 诊断数据有界、可脱敏、可关闭/剥离；默认不记录消息正文、文件内容、密钥和不必要的网络隐私数据。

## 8. 当前短期实施计划（只推进一条主线）

### S0 — 收敛当前 #3830 LAN 候选的验证缺口
- 对照最新生产权威文档和当前候选 SHA，重新核实候选与生产基线关系；不以历史审查结论代替实时 HEAD。
- 验证 Primary / Secondary discovery backoff 一致性：一个在线 Peer 的 ACK 不得清除另一个离线 Peer 的退避状态；Secondary path 不得绕过目标 Peer 节流策略。
- 补齐或复用服务级场景：一个 Peer 在线、一个长期离线；固定 Outbox 目标；Secondary path 同时存在；离线 Peer 回归后原消息自动送达；全部 ACK 后发现停止。
- 若测试证明 runtime 缺陷，再对候选做最小修复；若只证明测试缺口，则只补测试。
- 完成后跑候选完整 CI，记录精确 SHA/Run/Artifact；不安装 APK、不合并生产，除非另获授权。

### S1 — 完成三设备真实 Baseline
- 按 LAN_P2P_THREE_DEVICE_BASELINE_AND_MECHANISM_VALUE_LEDGER.md 固定设备、APK hash、网络拓扑和测试窗口。
- 先跑普通 LAN / 无 Internet / 三节点消息 / 长消息 / 逐目标 ACK / 空闲负载。
- 再跑热点、网络切换、VPN、离线回归和长时间稳定性；不可执行场景明确 NOT RUN。
- 对每个失败样本保留原始日志，不通过清库、重装或手动重发修饰测试结果。

### S2 — 对实测问题做最小修复和回归
- 只修复可复现、可定位且影响明确的问题。
- 每批聚焦一个根因/一个状态边界；先测试仓库隔离候选，再 Baseline/Candidate 对照。
- 不把架构愿景当成新增模块的理由；优先简化重复调度/状态和修正跨层契约。
- 任何运行时代码批次都必须完成全量 CI 和相应真机回归计划。

## 9. 明确不做（当前阶段）
- 不立即抽出完整通用 P2P SDK，不新增平行 NetworkManager/RouteManager/DiscoveryManager。
- 不把 TrackingService 一次性重写成多个新 Service；按职责和状态所有权渐进拆分。
- 不在 LAN 基线稳定前实现 NAT 穿透、DHT、Mesh 泛洪、Relay 数据面或复杂 WAN 自动选路。
- 不把 Chat、File、Command 合并为一个协议、数据库、队列或 ACK 语义。
- 不引入无证据的复杂加权评分、在线机器学习或远程自动策略代码执行。
- 不以“完全去中心化”口号掩盖推送、会合、目录和 Relay 的真实依赖。
- 不牺牲普通 LAN 无互联网可用性来换取 WAN 功能。

## 10. 架构决策摘要

**已确定的方向**
- 产品方向是设备通信平台，Chat 是首个业务验证。
- 共享 Peer Identity、Trust、Network Awareness、Peer×Path、Session、Route Selection/Recovery 和 Transport Provider 能力。
- Chat、File、Command、State Sync 保留独立业务协议、可靠性、授权、持久化和资源预算。
- 路径可信度来自指定 Peer×Path 上的身份认证和双向验证；网络模型只提供候选。
- 事件驱动、低资源、可解释、有界恢复和可回滚是硬约束。
- 现有 LAN 快路径优先，任何 WAN/Relay 能力必须可选且不破坏无互联网 LAN。

**尚待设计冻结/验证**
- 通用 Peer/Session/Transport API 的精确契约。
- Android/Python/Linux 跨平台字段映射和版本协商。
- 文件传输的数据面、权限和资源策略。
- WAN 会合、NAT 穿透、Relay 的安全、可用性、成本和隐私边界。
- 群组一致性、密钥更新、离线存储转发和推送策略。

**当前状态**
- 本文记录长期方向和路线，不代表任何阶段已完成。
- 当前唯一近期主线仍是 LAN P2P 稳定性、候选验证和三设备真机 Baseline。
- Stage 0、Framework Design Freeze 和用户授权门槛保持原样。


## 11. QR / BLE / NFC 快速连接与文件传输扩展

详细流程、安全边界、入口职责、文件数据面和验收矩阵见 [QUICK_CONNECT_QR_BLE_NFC_AND_FILE_TRANSFER_ROADMAP.md](QUICK_CONNECT_QR_BLE_NFC_AND_FILE_TRANSFER_ROADMAP.md)。

方向已记录但未实施：先完成 LAN 可靠性，再实现 LAN 文件传输；之后优先 QR 短期邀请配对，再按需求增加 BLE 附近发现、NFC 轻触引导，最后才评估 Wi-Fi Direct/Wi-Fi Aware 与 WAN。QR/NFC/BLE 只产生邀请/候选，不直接授予可信 Route；BLE 默认不承担大文件数据面，文件传输保持独立 transfer_id、授权、分块校验和续传语义。
