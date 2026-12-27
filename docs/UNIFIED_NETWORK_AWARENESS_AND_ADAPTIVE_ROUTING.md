# 统一网络感知与自适应路由架构

状态：**项目级 P0 架构原则；分阶段实施。**

> 治理门槛（2026-12-08）：当前 Stage 0 为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。Stage 0 退出前生产运行时代码、测试、协议、数据库结构和依赖保持只读；退出后先完成 Framework Design Freeze，再进入 Implementation。本文件定义架构原则，不单独授权实施。
适用范围：Android、Python 端及未来 Rescue2 / Server2 控制面。当前 LAN P2P v2 的 IPv4 STA/AP 基础工作不因本文件而中断。macOS 不在当前范围。

## 1. 架构目标

设备不应依赖固定网络假设或单一传输通道，而应感知当前网络环境、目标设备和经过验证的通信路径，按通信需求选择合适路径，并在路径失效/恢复时有界切换。

统一原则：

- **先感知，再决策，再传输**；发现到接口、地址或网段不等于端到端可达。
- **候选路径与可信路径分离**；只有在具体路径上完成身份认证及双向可达验证后，才可作为可信路由。
- **路径级隔离**；认证、端点、socket、listener generation、租约和失败状态均绑定具体路径，不能跨路径借用授权。
- **按目标和通信类型决策**；同一设备的聊天、文件、实时指令等可有不同传输策略，但共享底层感知事实。
- **简单网络快路径优先**；单一普通路由器下两台或多台 Android/Python 设备只使用必要 listener 和已验证 route，不因未来多路径能力增加周期扫描、无效探测、每包枚举或冗余发送。
- **有界故障恢复**；首选路径失败、超时或被明确失效后，才尝试有限备用路径；禁止无界 fan-out。
- **状态可解释、可诊断**；记录稳定错误码、路径变更和决策原因，不记录密钥、聊天正文或文件内容。

## 2. 分层职责

### 2.1 Network Awareness（网络感知）

收集并维护：
- 本地网络/接口生命周期：IPv4 地址、接口、Android Network 绑定信息、STA/SoftAP 等适配器身份。
- 目标设备候选信息：设备身份、发现来源、端点、最后观察时间。
- 路径事实：本地路径 fingerprint、远端 endpoint、socket/listener generation、路径状态。
- 验证事实：认证 peer exchange、双向 reachability 结果、验证时间和有效期。
- 质量事实：实际消息 RTT、ACK 成功/超时、丢包/重试和近期失败；只有有足够观测时才形成质量判断。
- 生命周期事件：出现、变更、失效、恢复、过期。

感知必须事件驱动优先；必要的验证/刷新应有节流、退避和租约，不能对每个 peer 高频轮询。

#### 2.1.1 多端路径协同：网络感知的增强能力

多端路径协同属于 Network Awareness 的跨设备增强，不是独立于网络感知之外的第二套网络系统，也不要求建立中央网络协调服务。其基本结构是“端内独立感知，端间协同增强”：

- **端内独立**：Android 与 Python/Linux 分别通过本平台适配器观察本机网络、接口、地址、可用传输、路径生命周期和本机资源状态；分别维护本机 Observation Snapshot、Path Identity/Generation、Socket/Listener、Resource Owner 与本地验证状态。任何远端设备或 Server2/Rescue2 的不可用，都不能停止本端感知、Listener 生命周期管理或仍有效的 LAN 直连。
- **端间协同**：设备在已认证会话上按需交换能力、路径候选、真实端点观察、Peer×Path 双向验证证据、路径生命周期事件及有限质量事实。远端事实用于补充本地候选、触发有界的定向验证和帮助两端对齐连接状态；每一端仍独立判断本机路径与资源是否有效。
- **共享事实，不共享所有权**：不复制远端完整 Snapshot，不跨设备复用 Path Generation、Socket/Listener 引用、Lease 或 Resource Owner token。跨平台 Path ID 应由双方显式绑定，不要求 Android 与 Linux 的接口名、Network handle、地址或本地 fingerprint 相等。
- **验证后才能成为路由**：地址、CIDR、SSID、接口存在、同网段、HTTP 在线或单向 UDP 收包只能形成候选/诊断事实。可用直连 route 必须完成设备身份认证和双向挑战/回包，并绑定确切 Peer×Path、endpoint、双方本地路径代际及有效 Lease。
- **协同服务可选**：Server2/Rescue2 可以作为会合点、缓存或受控中继，但不是普通 LAN 快路径的必经节点，也不是路径可达性的权威判定者。若双方已有可验证直连，应允许直接协商和通信。
- **业务只消费感知结果**：Chat、Transfer、Rescue2 Command 可以消费同一组路径验证事实，但各自保留协议、队列、资源 Owner、授权和幂等边界；一个业务的 route verified 不自动授予另一个业务的传输权限。
- **不增加单路径常态成本**：事实按状态变化或必要租约刷新增量交换；普通单路径快路径不得因此新增常驻线程、周期接口扫描、每包 HTTP、广播风暴或无界探测 fan-out。

因此，跨端协同的职责是增强本端对“有哪些候选路径、哪些路径经过双方验证、路径何时变化”的认知，而不是替代本端 OS 观察、资源管理或业务传输控制。阶段执行与审计门槛由 TS-NET-01 专项计划管理。

### 2.2 Route Registry（路径与端点登记）

维护 peer × path 维度的路由绑定。至少包含：
- peer identity；
- path fingerprint；
- remote endpoint；
- 精确 listener/socket 引用及 generation；
- authenticated verification time、expiry/lease；
- 最近成功/失败与有限质量统计。

候选端点不能直接升级为可信 route。一个路径上的认证不得扩散到另一条路径。旧版不含 path 身份的持久化 endpoint 只允许在明确的单路径兼容条件下使用，不得在多路径时作为跨路径凭据。

### 2.3 Adaptive Route Selector（自适应路径选择）

当前代码已引入 `LanAdaptiveRouteSelector`：单 Listener 使用 peer+preferredPath 的 O(1) 查询；多 Listener 才创建候选列表；显式首选路径优先，否则按最近认证时间选择。备用候选 API 仅在调用方主动请求时构造，最多返回 2 条。**这只是路由选择第一阶段，不代表质量评分或发送失败后的自动回退闭环已经完成。**

输入：目标 peer、通信类型/时效性、当前 fresh authenticated route bindings、路径健康事实及发送预算。

输出：一个首选 route binding 和有界备用候选（仅在需要时构造）。

决策约束：
- 稳定单路径时 O(1) 直接使用已验证 binding，不创建多路径重试计划。
- 多路径时优先考虑端到端验证有效性，其次结合近期 RTT、成功率、失败/超时和资源成本；不能仅按网段、接口优先级或 socket bind 成功推断可达性。
- 普通消息一次只走一条首选路径；只有失败/超时/显式失效后才有限回退。
- 选择结果必须携带 path/socket/generation 快照；异步任务发送前复核 binding 仍 current。
- 不允许因路径质量评分而绕过认证、消息收件人快照、ACK 来源校验或安全策略。

### 2.4 Transport Adapters（传输适配器）

适配器负责网络特定的发现、绑定、路径事件、可达性验证支持和错误分类；共享核心负责身份、路由租约、选择、可靠投递、去重和诊断。

当前实施范围：
- IPv4 普通路由器 LAN：两台或多台 Android/Python 设备，Android↔Android、Android↔Python、Python↔Android。
- IPv4 Android STA/SoftAP 及复杂拓扑：包括 STA+AP 同时存在的多设备环境，三台设备任意两台均需双向可达验收。

未来兼容边界（不代表当前实施）：
- P1：USB、有线、便携路由器、Mesh、VPN、多网卡、Guest/客户端隔离、多子网。
- P2：IPv6、Wi-Fi Direct 等可选适配器；不得成为 IPv4 核心依赖。

## 3. 统一路由策略与 Rescue2 / Server2

未来 Rescue2 / Server2 指令发送应复用同一网络感知事实和路由决策边界，但保留独立传输实现：

- 目标设备存在 fresh、authenticated、双向可达的 LAN UDP route 时，优先使用 LAN UDP 即时下发。
- 没有可用 LAN UDP route、目标在 LAN 外或 LAN 路径暂时不可达时，按指令策略使用 Server2 HTTP 通道。
- LAN UDP 与 HTTP 是两条独立可选通道，不以 IP 网段相同作为 LAN 可达证明。
- 切换通道必须保留同一 commandId/operationId；接收端执行账本必须幂等，重复命令返回已有状态，不重复执行有副作用操作。
- 明确区分 queued、sent、received/accepted、executing、succeeded、failed、expired；HTTP accepted 不能被误报为命令已执行。
- 具备 deadline/TTL 的即时指令过期后不得因网络恢复而盲目补执行；允许离线排队的命令必须由各命令类型显式声明。
- 通道回退和恢复均须有界、可观测；避免 UDP 与 HTTP 同时无控制地重复执行。

这部分是**正式 P0 架构目标**。其目标优先级已提升，但实施仍按依赖分阶段推进：先确保 LAN P2P v2 基础路径可靠，再接入 Rescue2/Server2，避免在基础链路未稳定时叠加故障面。不得因此改造或扩建已封存的 Rescue2 新诊断模块，也不得改变旧版批量日志拉取能力。

### 3.1 Rescue2 P0：热点发现、跨网络指令与双向文件互传

以下三项现正式列为项目级 **P0 目标**，不是可有可无的远期设想：

1. **热点设备发现与管理**：Rescue2 能发现连接手机热点的 Android 设备。Rescue2 主机与手机处于同一可达热点网段时，使用该路径的定向发现和认证单播；若主机位于另一子网、热点 NAT 或客户端隔离阻断直连，不得把广播失败误判为设备不存在，必须进入主动出站会话/中继路径。
2. **跨网络指令下发**：设备主动向 Rescue2/Server2 可达入口建立认证会话；LAN UDP 可用时优先低延迟下发，LAN 不可达时使用 HTTP/持久在线会话或中继。跨通道保持稳定 commandId/operationId、幂等执行账本、TTL、接收确认与执行结果回传。必须区分“已发送、已接收、执行中、执行成功/失败”，不得把 HTTP 接受或 UDP 发出等同于命令执行成功。
3. **双向文件互传**：Android 与 Rescue2 均可发起文件传输，支持发现/选择目标、发送文件 offer、接收端明确接受或拒绝、传输进度、完成校验、失败重试与断点续传。用户交互可采用类似蓝牙文件分享的熟悉流程（选设备、发起、对端确认、查看进度与结果），但底层必须使用独立、经过认证的文件传输数据面；不能把聊天 UDP、命令通道或配对凭据直接当作文件传输通道/授权。

**网络边界**：同一热点网段且双向可达时可直接传输；跨子网/NAT 时不能依赖 UDP 广播穿透。应优先采用设备主动出站连接建立会话，必要时使用受控中继/隧道。若不存在任何可达入口或中继，则必须明确报告不可达，不能声称已实现 NAT 穿透。

**实施约束**：共享 Network Awareness、peer 身份和已验证路径事实；聊天、文件、Rescue2 命令继续使用独立业务协议、队列、存储和幂等边界。保留 Rescue2 现有完整管理能力、旧版 `pull_logs_multi()`、Shell/ADB/Root 能力。

### 3.2 Rescue2 对网络感知能力的实际应用契约

网络感知必须成为 Rescue2 的真实决策输入，而不只是诊断信息或设备列表的附属字段。Rescue2 对每个设备维护统一的连接状态视图，但连接状态必须由证据驱动，至少区分：

- **discovered**：收到候选设备信息；只代表发现，不代表可连接。
- **locally-reachable**：某条明确 LAN path 上完成双向认证/探测；允许该路径上的直连 UDP。
- **outbound-session**：设备主动建立到 Rescue2/Server2 可达入口的认证会话；可跨热点 NAT、不同子网和多数入站受限网络维持控制通道。
- **relay-required**：没有可用直连路径，但双方均能到达受控中继；通过中继承载控制或文件会话。
- **offline/unreachable**：没有任何已验证直连、主动会话或中继路径；必须显示不可达原因，不得用“已发现”伪装在线。

Rescue2 每次通信按用途选择通道，而不是给设备永久贴一个“局域网/外网”标签：

1. 实时指令：有 fresh authenticated LAN route 时优先 UDP；否则使用已认证 outbound session/HTTP；只有会话不可达且中继可用时才走 relay。每个 commandId/operationId 贯穿回退链。
2. 设备状态与管理：优先复用现存会话和已验证路径；网络变化只刷新受影响设备/路径，避免全量扫描。
3. 文件互传：先协商 Offer/接受状态，再选择直连或会话/中继数据通道；传输会话独立认证、独立限流、分块校验和断点恢复，不把控制通道当作文件数据面。
4. 热点发现：同一可达热点网段使用定向发现；跨 NAT 不尝试“广播穿透”，由 Android 主动出站注册/保活，使 Rescue2 能通过设备身份找到其当前会话。

感知到应用之间必须有明确闭环：网络事件 → 候选路径刷新 → 身份认证与双向可达验证 → route/session lease → 按业务策略选择 → 成功/失败/RTT/ACK 结果回写感知层 → 有界重选或恢复。单向收包、接口存在、同网段、Socket bind 成功均不能单独提升为在线/可达。

**回归优先级门槛**：#1035（run 45754370135，对应当时提交 ad911d2）记录了 Python 验证与 Android APK 构建成功；用户在相同 LAN 环境下实测双 Android 对讲畅通。它作为普通 LAN 功能行为基线。V2 后续改造必须先恢复双 Android 普通 LAN 双向发现、peer.hello/peer.ack、route verified、消息与 ACK 闭环，再把 STA/AP 多路径和 Rescue2 跨网能力叠加上去。该历史 CI 记录不等于当前代码已通过，也不替代当前真机回归。

## 4. 共享与隔离边界

共享：网络感知事件、path fingerprint 语义、认证可达性事实、route registry/lease、路径选择接口、错误分类、限量诊断字段。

隔离：聊天消息协议与 Inbox/Outbox、文件传输协议与 Worker/存储、Rescue2 命令执行账本、Server2 HTTP API、语音媒体数据面。共享路由能力不意味着共享业务队列、数据库或副作用执行器。

## 5. P0 分阶段实施与验收

### P0-A：架构契约与当前 IPv4 基础（现在）
- [x] 建立统一网络感知与自适应路由架构原则。
- [x] LAN 聊天发送端已使用 path-scoped RouteBinding；单 Listener 快路径和 binding 复核已接入。
- [x] 新增 `LanChatListenerRuntime` path-keyed lease owner，并将当前单 Wi-Fi Listener 的注册/注销接入；该步骤只统一现有单 Listener 的 lease 生命周期。
- [x] Android STA primary + validated secondary/AP candidate 的 per-path socket/worker/lease/generation 代码已接入；路径变化与 teardown 按实例身份清理，普通单路径不额外创建 Listener（代码/CI 层完成）。
- [x] 多 Listener ingress、peer.hello/peer.ack、ACK/fragment ACK、Peer×Path 认证与 generation/Lease 竞争闭环：BC-06A–F 已在 Integration 完成并通过对应 CI/AVD。\n- [ ] STA/AP 双路径 OEM 真机双向验证、VPN/漫游/多网络切换及三设备任意两台互通仍未通过真实设备验收。
- [ ] 普通路由器多 peer 快路径回归，不引入常驻扫描/探测或冗余 fan-out。

### P0-B：共享感知/决策接口
- [ ] 定义跨 Android/Python 可对齐的 path state、route lease、failure reason 和 route decision 语义。
- [ ] 将网络变化事件、路径认证、可达性和 route lifecycle 从业务发送逻辑中明确分层。
- [x] selector 单路径 O(1) 快路径、多路径已认证候选选择及异步 binding 复核基础已接入并有组件测试。
- [x] Path A→Path B 有界 RouteBinding fallback 已在 Integration 的真实发送失败调用链中覆盖。\n- [ ] ACK 超时策略、真实 RTT/成功率/失败质量事实闭环仍待完成。
- [ ] 统一诊断字段与导出语义，保持 bounded、redacted、可关闭/剥离。

### P0-C：Rescue2 / Server2 热点发现、跨网指令与文件互传（正式 P0；分阶段实施）
- [ ] Rescue2/Server2 共享目标设备网络感知结果，避免各自用网段/IP 猜测 LAN 状态。
- [ ] Rescue2 热点发现：同热点网段定向发现与认证单播；跨子网/NAT 时通过设备主动出站会话或受控中继发现/保持在线，不依赖广播穿透。
- [ ] Android ↔ Rescue2 双向文件互传：设备选择、Offer、接收端接受/拒绝、分块传输、进度、SHA-256 完整性校验、ACK、有限重试、断点续传与重启恢复；采用类似蓝牙分享的交互流程，但保持独立安全数据面。
- [ ] LAN 内优先 UDP 即时指令，LAN 外或 LAN route 不可用时使用 HTTP。
- [ ] commandId/operationId 跨通道稳定，设备端持久化幂等执行账本。
- [ ] 指令 TTL、允许离线补发的类型、接收/执行状态和结果回传。
- [ ] UDP ACK 丢失后 HTTP 回退不得重复执行；路径恢复后平滑回归 UDP。
- [ ] 跨网络会话的连接保持、断线恢复、设备身份校验、会话过期与中继资源上限。
- [ ] 保留 Rescue2 旧版 pull_logs_multi() 和现有 Shell/ADB/Root 能力边界。

### P0 验收矩阵

| 场景 | 必须证明 |
|---|---|
| 普通路由器，多台 Android | 每个 peer 双向消息、ACK、重试与并发；单路径开销不随 peer 数量引入无关扫描 |
| 普通路由器，Android + Python | Android→Python、Python→Android 双向认证与消息送达 |
| STA/AP + Router 三设备 | 三组设备组合任意两台双向可达；断开/恢复任一链路后只清理对应路径 |
| 多路径 peer | 正常发送只选一条最佳已验证路径；首选失效后有限回退；ACK 只能由合法路径/端点完成 |
| 网络切换/恢复 | 路径变化触发定向失效和重验证；旧 generation 的异步任务不能污染新路径 |
| UDP→HTTP 命令回退（后续） | 同一 commandId 幂等；ACK 丢失不重复执行；过期命令不补执行 |
| 性能 | 记录 listener/worker 数、idle CPU/wakeup、内存、包数、RTT、重试、恢复时间；阈值以代表性真机测量确定 |

自动化、CI、APK 构建、模拟集成与真机验收必须分栏记录；任何前者通过均不能替代真机结果。

## 6. 当前明确不做

- 不暂停或重排当前 LAN P2P v2 IPv4 STA/AP 基础工作。
- 不在当前批次实现 Rescue2/Server2 UDP/HTTP 智能切换。
- 不因“统一”而把聊天、文件、命令和语音塞进同一个业务协议、队列或数据库。
- 不对每个接口/peer 周期扫描或广播全部消息。
- 不将子网相同、UDP socket bind 成功或单向收包视为双向可达。
- 当前不考虑 macOS；P1/P2 仅保留适配器边界。

## 7. 感知能力常备，感知活动按需激活（硬约束）

统一网络感知模块是常驻的基础能力/状态模型，但不意味着后台持续扫描。必须区分“具备感知能力”和“正在执行感知工作”：

- 常态仅维护已有 Network/interface 生命周期事件、已认证 route lease 和真实业务流量自然产生的 RTT/ACK/失败事实；不为单路径设备启动独立感知线程或周期探测器。
- 单 Listener、route lease fresh 且近期成功时，发送决策走 O(1) 快路径，不枚举接口、不创建候选集合、不执行探测。
- 只有出现网络/接口变化、route lease 即将过期、首次建立候选路径、连续发送失败、ACK 超时或用户明确触发诊断时，才按目标 peer/path 定向刷新或验证。
- 刷新必须合并重复请求、设置冷却/退避和并发上限；失败状态按 path 隔离，恢复事件只重验受影响路径。
- 任何探测都必须回答一个明确问题（例如某个 peer 在某条新路径上是否双向可达）；没有目标、没有状态变化、没有待解决失败时不得探测。
- 选择器只使用已认证路径和实际观测到的质量数据；样本不足时使用确定性保守策略，不虚构质量分数。

验收时分别测量“能力模块已装载但空闲”与“多路径/异常感知被激活”两种状态，证明单路径设备没有额外线程、定时器、扫描、探测包和周期唤醒。


## 8. 文件传输模式与远程策略

文件传输的产品模式、接收策略、Rescue2/Server2 远程策略、管理端冲突、离线策略和验收契约，统一见 [FILE_TRANSFER_MODES_AND_REMOTE_POLICY.md](FILE_TRANSFER_MODES_AND_REMOTE_POLICY.md)。

文件传输模块必须消费本架构定义的网络感知与路径事实，但不得将网络可达性等同于文件接收授权；TransferPolicy 与文件数据面保持独立。默认 quick、secure 强认证、用户自主切换、Rescue2/Server2 可远程切换或强制限制，以及自动接收边界均以该专项契约为准。


## 9. 端点网络知识、拓扑认知与模型适应（后续架构方向）

本节记录 2026-12-13 关于跨路由通信、端点网络知识库、协同路径和新网络环境适应的设计讨论。它是现有统一网络感知架构的深化，不建立平行网络子系统，不改变当前 P0 LAN P2P 实施顺序，也不构成运行时代码、协议、数据库或依赖变更授权。

### 9.1 设计定位与术语

可暂称 **Endpoint Network Cognition（端点网络认知）**：每个端点基于本机可观察事实，理解自身网络连接、对端能力和已验证路径，按需与其他端点交换有限信息，并为现有路由执行层提供候选通信策略。

“认知”在此是可解释的规则与证据处理，不预设必须使用机器学习或 AI。第一阶段优先采用确定性规则、有限状态、实际探测结果和有界历史统计。只有积累了足够且可复现的数据，才评估更复杂的评分或学习算法。

### 9.2 网络环境用事实描述，不用单一标签分类

网络模型不应被设计成互斥的固定类别。Wi-Fi、移动网络、VPN、热点、多个子网和 NAT 可以同时存在；“同网段/跨子网”也不能独立决定可达性。

端点应维护有来源、有时间戳、有有效期的 Observation Facts，按需包括：
- 本地接口与 OS Network 身份、接口类型/角色、地址与前缀；
- 可观察的路由、默认出口、目标网段路由及网络绑定信息；
- 本机入站监听能力、出站连接能力、接口/网络限制（仅记录可验证或明确未知的部分）；
- 本地路径身份、Listener/Socket/Generation/Lease 等执行层引用（仅本机持有）；
- 对端经认证声明的能力摘要、候选端点及其来源；
- 对特定 Peer×Path 的双向认证结果、验证时间、到期时间；
- 真实业务流量产生的 RTT、ACK、成功/失败、重试及有限资源观测。

每条事实至少应能表达 value、source、observed_at、expires_at、confidence/evidence_level；不能观测的字段应为 unknown，而不是推测填充。SSID、IP、CIDR、接口名、设备地理位置均不能单独作为身份或可达性证明。网络拓扑位置指网络连接关系，不等同 GPS/物理位置。

“网络模型库”应保存常见拓扑模式及其识别条件，例如：同一广播域、经路由器连接的不同子网、客户端隔离热点、STA+AP 双接口、VPN/Overlay、多出口、多层 NAT/CGNAT、双端入站受限、存在双宿主协同节点等。它们是可重叠的模式/特征组合，不是一个端点只能选择其一的 enum，也不是可达性结论。

### 9.3 身份、拓扑位置、端点能力与路径可达性分离

必须分别回答四个问题：
1. **Peer Identity：** 对端是谁，由现有设备身份与认证机制回答。
2. **Network Position：** 本机和对端分别连接到哪些网络、接口与路由域，由带来源和时效的拓扑事实描述。
3. **Endpoint Capability：** 某端点在当前条件下可监听、可主动出站、可接受协同转发或可使用何种传输；能力声明需认证、限时且允许撤销。
4. **Path Reachability：** 指定 Peer×Path、endpoint 和业务协议是否真正双向可用，必须由该路径上的认证握手/挑战回包及当前 Lease 证明。

端点交换的是有限、可验证、可过期的事实摘要，不是远端完整本地 Snapshot。不得跨端复制或复用 Path Generation、Socket/Listener 引用、Lease、Resource Owner token 或本地 Network handle。远端声明只能产生候选或触发定向验证，不能直接授予本地路由权限。

### 9.4 可组合通信方法与适用条件

通信方法是候选能力，不应硬编码为“六种模型之一”对应唯一传输方式。第一版规则矩阵至少研究：

| 方法 | 必要条件与边界 |
|---|---|
| 同 LAN 直接通信 | 指定路径上完成认证双向验证；同网段或同 SSID 本身不够 |
| 跨子网路由直连 | 网络路由、ACL/防火墙及端点监听均允许；不同子网不代表不可达 |
| 端点主动出站会话/会合 | 双方可到达认证会合入口；可解决多数入站受限场景的发现与控制会话，但入口本身不是数据直连证明 |
| UDP NAT 穿透/打洞 | 依赖两端 NAT 类型、映射行为、过滤策略及网络条件；必须实测验证，不能保证所有 CGNAT/对称 NAT 场景成功 |
| 可信协同节点桥接 | 节点确实分别可达两端、获得明确转发授权、具备资源预算和安全隔离；不允许把普通多网卡端点自动视为 Router |
| 受控服务器中继 | 双方均可建立认证会话；需明确端到端加密、流量/费用上限、可用性、隐私和滥用防护 |

若没有可验证的直连、可建立的出站会话、可用的协同节点或受控中继，系统必须明确报告不可达。网络模型认知不能绕过 NAT、防火墙、运营商网络限制或用户授权。

协同转发是后续独立能力，不等同于 Android 自动启用 IP forwarding。需要单独设计转发协议、授权、端到端身份、加密、TTL/防环路、限流、流量成本和节点退出行为。

### 9.5 路径选择：先满足正确性，再比较质量

路径选择首先过滤掉未认证、已过期、当前代际不匹配、业务不允许或资源不可用的候选；只有剩余的已验证路径才能比较质量。

质量因素可包括成功率、RTT/抖动、丢包/重试、稳定时间、跳数、耗电、移动流量成本、中继费用、隐私与恢复能力。不同业务可有不同偏好，但不能用一个未经校准的综合分数统治所有业务。

约束：
- 稳定且已验证的 LAN 快路径优先；探索新路径不得中断当前可用路径。
- 样本不足时采用确定性保守规则，不虚构质量分数；观测需有时间衰减和最小样本门槛。
- 探测按 Peer×Path 定向、节流、退避并设并发/包量上限；业务流量自然产生的 ACK/RTT 优先作为观测。
- 只有路径明确失败、Lease 过期、网络事实变化或业务策略要求时才触发有界重选。
- 路径切换不改变 Peer Identity、messageId、commandId 或业务幂等语义。
- 选择器只提出候选和决策理由；最终执行仍由现有 Registry、Path Lifecycle、Generation、Lease、Dispatch Gate 和业务授权完成。

### 9.6 网络模型补丁与受控适应

Network Model Patch 是对知识/规则的版本化增量，不是下载或执行任意代码，也不是自动修改底层网络栈。允许扩展的范围限于：
- 新的网络事实识别/组合规则；
- 通信方法的适用条件与探测参数；
- 已验证拓扑模式及兼容性说明；
- 路径失败分类、节流/退避和策略参数。

补丁必须具备 schema/version、来源与签名/信任链、适用平台/版本、前置条件、证据等级、有效期、变更说明、回滚版本和资源上限。未知来源、签名不可信、字段越界、与本机能力不兼容或验证失败的补丁必须拒绝或隔离。

学习流程应为：观察新事实 → 标记现有模式无法解释 → 形成临时候选规则 → 在受限探测/测试中验证 → 比较基线与新规则 → 经策略批准后启用 → 监测并可回滚。单次失败不能证明网络模型，单次成功也不能证明规则普遍成立。远端端点提供的观察只能作为证据输入，不能直接改写本机可信规则。

初期不引入在线机器学习、自动代码生成或端点间无审核规则传播；先用规则库、版本化配置、证据记录和回归样本验证是否足够。

### 9.7 与现有架构的职责边界

本方向不新建一套与现有组件重叠的 Registry、Lifecycle、Selector 或 Listener Runtime。概念职责映射如下：

- 网络事实采集与规范化：扩展现有 Network Awareness / 平台适配器边界。
- 拓扑模式解释与通信方法候选：未来策略层能力，先以纯规则/数据模型验证。
- Peer×Path 认证、Generation、Lease、Socket/Listener 所有权：继续由现有路径执行层负责。
- 选择与回退：演进现有 LanAdaptiveRouteSelector 及调用方契约，不另建平行 Selector。
- 实际发送与 ACK/Inbox/Outbox：仍由各业务传输和可靠投递层负责。
- 协同桥接/服务器中继：未来独立数据面能力，需单独安全审查和资源治理。

策略层不得直接操作 Listener 生命周期、修改身份认证结果、写入业务 ACK/Outbox 状态、绕过 Dispatch Gate，或将一个业务的授权扩散到其他业务。

### 9.8 分阶段研究与实施门槛

本节不改变现有 Stage 0 → Framework Design Freeze → Implementation 的治理顺序。当前 LAN P2P v2 的普通 LAN、STA/AP、多端路径与真机稳定性验收优先；跨路由智能化不得成为当前稳定性收敛的阻塞项。

建议后续按以下顺序评估：
1. **知识事实契约：** 定义 Observation Fact、来源、时效、unknown、证据等级和跨平台字段语义；先用现有日志/代码验证哪些事实已存在，避免重复采集。
2. **拓扑模式与规则矩阵：** 建立可重叠的拓扑模式样例，明确每种通信方法的必要条件、不可行边界和验证方式。
3. **端点能力交换：** 只在已认证会话上交换最小能力摘要，定义隐私最小化、过期、撤销和版本兼容。
4. **跨子网直连与会合：** 先验证普通路由可达的跨子网场景，再研究设备主动出站会话；两者不要求先实现 NAT 打洞。
5. **NAT 穿透与协同/中继：** 用真实 NAT/运营商网络矩阵验证成功边界；协同桥接和服务器中继分别进行安全、资源与成本设计。
6. **路径质量决策：** 收集足够的真实成功率、RTT、丢包、恢复时间和能耗数据后，再制定按业务分类的决策算法。
7. **模型补丁机制：** 最后定义签名、版本、灰度验证、兼容性、回滚和知识库迁移；不把在线学习作为早期依赖。

每阶段必须有明确的正向场景、反例、失败边界、资源预算、隐私/安全检查和回退验收。自动化/模拟/CI 证据与真实设备、真实跨路由网络证据分开记录。

### 9.9 当前决策状态

**已保留为架构原则：**
- 网络环境以多来源、带时效的事实描述，不采用单一互斥模型标签。
- Peer Identity、Network Position、Endpoint Capability、Path Reachability 四者分离。
- 通信方式可组合；模型只能产生候选，路径可达性必须实测认证。
- 现有 LAN 快路径与已验证路径优先，新路径探索不得破坏它们。
- 策略/知识层与现有路径生命周期、传输和业务可靠性执行层分离。
- 事件驱动、按需激活、低资源、可解释、有界探测是硬约束。

**保留为待研究方向，尚未批准实施：**
- 完整端点网络知识库存储结构与跨端能力交换协议；
- 跨子网会合、NAT 打洞策略及其实际成功范围；
- 多端点协同桥接和服务器中继数据面；
- 路径质量评分与按业务优化；
- 网络模型补丁的签名分发、灰度验证和自动回滚机制。

**明确暂不做：**
- 不建立六种互斥模型 enum 或单一“当前网络类型”决策器；
- 不增加与现有 Registry/Lifecycle/Selector 重叠的七套模块；
- 不引入没有数据支撑的复杂加权评分或在线机器学习；
- 不允许远端观察或模型补丁直接授予可达性、认证或转发权限；
- 不为未来跨路由能力增加普通 LAN 单路径的常驻扫描、线程、定时器或无效探测。


## 10. 设备通信平台长期方向索引（2026-12-15）

产品级长期方向、Chat / File Transfer / Command 业务边界、共享通信底座、Phase 0–4 路线图、短期任务和设计治理框架，统一见 [DEVICE_COMMUNICATION_PLATFORM_STRATEGY_AND_ROADMAP.md](DEVICE_COMMUNICATION_PLATFORM_STRATEGY_AND_ROADMAP.md)。

本节只建立架构专题之间的索引，不重复维护第二份路线图。本文第 1–9 节继续作为 Network Awareness、Peer×Path、路径选择、跨网络认知及其技术约束的详细设计；新路线图负责产品目标、业务分层和阶段退出条件。若两者出现冲突，以本文件既有路径安全/生命周期约束及 GOVERNANCE_MASTER.md 的治理门槛为准，路线图不得放宽它们。

新增方向的核心边界：共享身份、发现候选、网络事实、已验证路径、会话和传输能力；Chat、File、Command 各自保留协议、授权、可靠性账本、ACK/幂等和资源预算。当前仍优先完成 LAN P2P 真实设备可靠性验证；Phase 1 及以后均不得提前实施。
## BC-06 Peer×Path 与恢复授权契约当前化（2026-12-27）

本节是总体架构的实现状态补充，不改变网络感知总体分层，也不把 Integration 结果写成 Production 或真机完成。

- **专题契约：** [DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md](repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md)。
- **Integration 已完成：** BC-06A–F。Peer 身份与 Peer×Path route authority 分离；Linux/Windows OS ingress Path metadata 经既有 socket/dispatcher 传递；immutable RecoverySnapshot + final Route/target CAS；Android Path Read/Write Gate 与精确 RouteBinding 检查；跨平台协议 golden vectors、竞态与真实 Path A→B 调用链测试。BC-06F exact SHA 0eb79f960a584c5a3b7b9048c848d745f92f14e0，Run #52087552403 14/14 SUCCESS。
- **尚未完成：** Production runtime 未同步；STA/AP/VPN/漫游/OEM 路径与三设备互通仍需真机矩阵；ZTE→Rescue2 final ACK 仍 UNVERIFIED；U01 ART API30/API35 Run #52090413360 FAILED，继续 OPEN；idle CPU/wakeup/battery 与 fragment-burst CPU 未测量。
- **TrackingService：** 负责服务生命周期与编排，不得复制 Peer×Path route authority、Lease 或 final authorization。重构只能按 seam 渐进提取，不整体拆类或建立平行 Manager/Registry。
- **资源约束：** BC-06 未新增常驻 worker/thread/timer/polling/scan/socket/listener/multicast/wake lock；Python ingress 时接口枚举属于 active-burst 成本，仍需测量。不得宣称 near-zero-energy 已实测。


## 11. AVD 自动化验收平台索引（2026-12-27）

- AVD 既有资产、G0–G3 证据分层、轻量可选场景模块、复用边界与 Phase A–F 演进计划，统一见 [DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md](repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md)。
- 本文继续负责网络感知、Peer×Path、Path/Listener 生命周期与路由架构；AVD 专题只定义如何验证这些契约，不改变生产架构，也不授予任何 runtime 修改权限。
- AVD/CI 证据与 OEM 真机、真实无线、现场交付和功耗证据必须分开记录。G1 当前仍有 Peer discovery/authentication/Peer×Path route binding 覆盖缺口；U01 ART API30/API35 仍 OPEN。
