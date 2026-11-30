# LAN P2P 模拟器与生产路径风险图谱（初版）

> 建立日期：2026-12-01  
> 分支：feature/lan-p2p-v2-only  
> 文档性质：风险登记与证据导航，不是测试报告，也不是产品验收结论。  
> 模型/测试基线：T1—T16 代码测试基线 0bd146ef0f676effe059c1874840952ef06d462d。  
> 当前文档整理 HEAD：de9218b992157bbcd9d05eaa93e577f2265ff1eb（本次文档批次提交前）。  
> 当前源码抽查：TrackingService.java Blob 51a731754c57e2af81af8400b17fa549ebed1ea3；LanChatStore.java Blob 1e042d78c55cda2ddd0a73a0bc86ac73c5dc7218。  
> 重要边界：本图谱把已有测试证据、源码审计、现场日志线索和未知项分开登记；风险被登记不代表已经复现、修复或验证。

## 1. 用途与判定规则

本图谱是项目级工程方法在 LAN P2P 首个模块上的第一轮实际应用。目的不是继续堆叠测试数量，而是把“风险—触发条件—后果—防护—测试—证据—剩余缺口”连接起来，帮助决定下一项工作应先验证什么。

- 风险优先级采用定性判断，不虚构发生概率或精确分数。
- 静态源码审计、模型测试、生产类测试、主机 Socket 测试和真机证据必须分开。
- 一项机制“有测试”不代表风险链全部闭合；必须核对测试是否覆盖该风险的触发条件和后果。
- INCONCLUSIVE 表示证据不足，不得强行升级为生产缺陷或关闭。
- 本图谱不授权启动真机验收；真机工作仍需用户明确授权。

## 2. 证据层级速查

| 层级 | 证据含义 | 当前项目中可用的代表性证据 |
|---|---|---|
| L1 | 纯逻辑/场景模型 | T1—T16 三节点模型，Linux 57/57、Windows 57/57 |
| L2 | 真实生产代码自动化测试 | Android Java、Robolectric、SQLite、Store/策略/生命周期测试 |
| L3 | 主机平台 Socket 集成 | Windows Socket Binding 等主机级测试；只证明对应主机测试范围 |
| L4 | Android 平台真实运行测试 | 当前没有足以覆盖本图关键网络风险的完整 Android 平台网络证据 |
| L5 | 多型号/OEM 真机验证 | 当前真机验收暂停；未形成新的 L5 证据 |

CI 的 606 项 Python 测试包含多个独立集合，不是 606 项 LAN P2P 测试；LAN P2P 三节点专项是 57 项。Android 选定测试文件的 130 个测试方法也只是抽查集合，不是整个 Android 测试总数。

## 3. 风险总览

| 风险 ID | 风险主题 | 触发条件/薄弱边界 | 潜在影响 | 当前优先级 | 当前判断 |
|---|---|---|---|---|---|
| R-01 | Primary Listener Lease 捕获失败后退避计数失效 | Socket 发布后、Ingress Context 捕获前 Lease 变 stale | 反复按首档间隔重建 Listener，资源与日志开销增加 | 高 | 源码控制流已确认，待修复 |
| R-02 | Peer 持久化记录不能表达同一 Peer 的多路径并存 | 同一 peer_id 从不同路径更新 endpoint | 后写路径覆盖前一路径事实，重启后多路径状态可能丢失 | 高 | 运行时多路径已有机制，SQLite 持久层仍是单 Peer 行 |
| R-03 | 发现方向成功不等于双向认证路由成立 | 收到 HELLO 并发出 ACK，但没有收到匹配挑战的 ACK 或未完成 Registry admission | 候选被误当作可用路由，消息仍不可双向发送 | 高 | 现场日志有线索；不能仅凭 HELLO RX/ACK TX 宣称认证成功 |
| R-04 | Outbox 恢复事件/探测频率可能在异常环境中放大 | 多个网络回调、ACK timeout、Peer 恢复和 Listener 重建交叠 | 重复调度、无效探测、CPU/日志/Socket 开销上升 | 中 | 单飞、合并、目标级预算等防护已存在；真实事件风暴与设备成本未测 |
| R-05 | Fragment 接收链路尚缺生产端到端集成证据 | DatagramSocket ingress、分片持久化、重组、Inbox commit、最终 ACK 交接 | 单个组件通过但真实协调链仍可能存在接线/生命周期缺陷 | 高 | 模型与生产原语/Store 分段有证据，完整 TrackingService 网络链未覆盖 |
| R-06 | Secondary Listener Worker 异步退出边界未完全证明 | Socket close/interrupt 与 Worker finally、Service Destroy、资源重绑交错 | 旧 Worker 可能延迟退出或与新资源交错 | 中 | INCONCLUSIVE；现有测试未证明实际故障，也未证明 OEM 线程退出行为 |
| R-07 | STA/AP、双路由、VPN 和客户端隔离真实行为与模型存在差距 | Android Network、VPN 分流、AP 驱动、路由器隔离/转发变化 | 路径发现不对称、错误接口发送或真实链路不可达 | 高 | L1/L2 规则覆盖部分条件；真实环境证据缺失 |
| R-08 | 群聊/多目标语义与真实多 Android 群聊仍有距离 | 成员加入/退出/离线与消息发送并发，多个目标独立 ACK | 迟到成员收到旧消息、一个 ACK 错误清除其他目标、部分失败被误报 | 中 | per-target 与固定目标快照已有模型/SQLite 证据；多 Android 群聊真机未验收 |
| R-09 | 设备资源预算缺少真实基线 | 多路径、群聊规模、重试和长期后台运行叠加 | 空闲唤醒、Socket/线程、网络流量或电量超预算 | 中 | CI/模型计数不能替代 Android CPU、RSS、电量和真实流量测量 |

## 4. 风险详情与证据链

### R-01 — Primary Listener Lease 捕获失败后退避计数失效

- 触发链：Socket/Path 发布成功 → 第 9766 行将 udpBindFailCount 清零 → 第 9773—9777 行捕获 Ingress Context 失败并抛出 SocketException → 通用异常分支不递增计数 → 第 10102—10103 行继续按计数计算退避。
- 直接源码证据：TrackingService.java Blob 51a731754c57e2af81af8400b17fa549ebed1ea3，行 9763—9777、10031—10035、10102—10103。
- 现有防护：Listener Instance/Owner/Lease、Path Gate、Socket publication 检查、最终资源撤销及指数退避框架。
- 缺口：失败计数重置点早于 Ingress Context 验证；Lease 捕获失败不进入统一失败计数。尚无专门生产回归。
- 状态：PRODUCTION_DEFECT / CONFIRMED_PENDING_FIX。详见 LAN_P2P_SIMULATION_DEFECT_LEDGER.md 的 LAN-POSTT16-PROD-003。
- 下一步：先添加直接生产代码回归，再修复重置时机和统一失败归因；不增加周期扫描、不改变正常网络代际交接语义。

### R-02 — Peer 持久化多路径状态不完整

- 触发链：同一稳定 Peer ID 通过不同 Path Identity/endpoint 被发现或验证 → lan_peers 仍以 peer_id 为主键 → upsertPeer() 使用 CONFLICT_REPLACE。
- 直接源码证据：LanChatStore.java Blob 1e042d78c55cda2ddd0a73a0bc86ac73c5dc7218，建表第 164 行附近；upsertPeer() 第 2269 行起，insertWithOnConflict(... CONFLICT_REPLACE) 在第 2299 行附近。
- 已有防护：运行时 LanChatPathRegistry 可按 Peer×Path 管理路由；LanPathIdentity/Generation 区分逻辑路径；路线选择和认证准入已拆分。
- 缺口：运行时多路径注册能力与 SQLite 持久化模型不是同一粒度；单条 Peer 行不能同时保留多条 Path-scoped endpoint/lease/认证状态。此处是持久化能力边界，不据此推断所有多路径现场必然失败。
- 状态：PARTIALLY_MITIGATED，需要先明确产品是否要求跨 Service 重建保留多路径，再决定数据模型迁移；不得直接扩大表结构而不做兼容/迁移审查。
- 下一步：定义 Peer identity 与 Peer×Path route 的持久化职责；用 SQLite 测试证明两条路径同时存在、单路径失效不覆盖另一条、Store 重建后状态符合契约。

### R-03 — HELLO/ACK 方向性不能替代挑战认证

- 触发链：一端收到 peer.hello 并发出 peer.ack，但 ACK 未沿原挑战身份返回、nonce 不匹配或未通过 Registry admission。
- 现场线索：2026-11-29 双端日志审查中，出现 HELLO RX/ACK TX，但未观察到对应的 ACK RX/route verified 完整闭环；该日志仅说明当次现场缺少成功证据，不能单独证明协议实现缺陷。
- 已有防护：Peer Route 与 Path Identity/Socket/Lease/Generation 绑定；挑战 ACK 必须匹配 nonce/challenge 并经 Registry admission；未经准入的持久化 Peer 仅可作为挑战候选。
- 缺口：需在统一日志/测试报告中关联 challenge ID、nonce 摘要、发送 Path Identity、接收 ACK Path Identity、Lease/Generation、admission 结果和拒绝原因。
- 状态：OBSERVABILITY_GAP / FIELD_EVIDENCE_INCOMPLETE，不计作已确认生产缺陷。
- 下一步：优先补充可审计的事件关联与定向回归；不把单向 HELLO/ACK 成功写成双向路由通过。

### R-04 — Outbox 恢复调度与资源开销

- 已有防护：单飞重试、重复计划合并、目标级持久化 attempt/next_retry 时间、恢复事件冷却、每批和总自动重试预算、ACK 与路由刷新分离。
- 已有证据：Android Store/RetryPolicy 测试和 T2/T4 模型场景覆盖目标级状态、冷却、预算和恢复；参见缺陷台账与生产追踪矩阵。
- 缺口：现场日志曾出现扫描/探测较频繁的线索，但没有把每次唤醒原因、目标 attempt、next_retry、ACK 状态和 route refresh 全部关联；不能仅凭日志行密度判断退避无效。
- 状态：PROTECTED_BUT_NOT_FIELD_CALIBRATED。
- 下一步：未来出现真实问题时先增加结构化计数/事件关联，再决定是否调整调度策略；避免现在就套用固定 2/5/15/30 秒建议。

### R-05 — Fragment 端到端接收链缺少生产集成验证

- 已有证据：Python 模型覆盖缺片、重复、乱序和 ACK 故障；Android 分片编码/重组原语和 SQLite fragment session/inbox 分别有直接测试。
- 明确缺口：尚未用真实生产 DatagramSocket/Network/Executor 完整执行 fragment ingress → partial SQLite cache → reassembly → Inbox commit → final ACK。
- 状态：INTEGRATION_GAP，不代表已发现生产缺陷。
- 下一步：评估最小可测试的接收协调边界；不为测试而全量重构 TrackingService，优先使用可控依赖测试真实生产协调逻辑。

### R-06 — Secondary Listener Worker 收尾

- 已有证据：同进程 Listener Runtime/Owner/Gate 生命周期测试覆盖若干替换、撤销和迟到清理顺序。
- 缺口：尚未证明真实 Android/OEM 下阻塞 receive 的退出时延、正在处理数据报时 finally 收尾、Socket 端口重绑与 Service Destroy 交错。
- 状态：INCONCLUSIVE。不得仅因缺少显式 bounded join 就擅自加入 join；也不得将其当成已关闭风险。
- 下一步：保留观察；只有出现可复现线程未退出、旧 Worker 污染新资源或资源关闭竞态证据，才考虑生产修改。

### R-07 — 真实网络拓扑与平台差异

- 已有证据：三节点模型明确区分广播域、单播 ACL 和方向性；Android 路径选择/Socket binding 等生产策略有单测。
- 缺口：真实 Android Wi-Fi 驱动、STA/AP 同时工作、AP 客户端隔离、双路由转发、V2RayNG/VPN 分流、系统 Network 绑定和端口占用并未由 L1/L2 证据覆盖。
- 状态：REAL_ENVIRONMENT_GAP。
- 下一步：先用已保存的 ZTE/Note8/R4X 日志校准模型假设；真机矩阵仍需用户明确授权后执行。

### R-08 — 群聊与多目标隔离

- 已有证据：T11—T16 覆盖逐目标 ACK、目标快照、未知/迟到 Peer 准入、恢复和 Store 事务；Android SQLite/Robolectric 对应测试已建立。
- 缺口：没有新的多 Android 群聊真机证据；成员变更、离线恢复和部分送达 UI 的端到端体验仍需独立验收。
- 状态：LOGICALLY_COVERED / DEVICE_UNVERIFIED。
- 下一步：未来进入群聊功能批次时，以发送时目标快照、每目标独立 ACK/重试/去重和局部故障隔离作为验收不变量。

### R-09 — 真实设备资源基线

- 已有证据：CI 有测试耗时、Artifact 大小和部分 Python 进程指标；模型可统计逻辑操作次数。
- 缺口：Android 设备 CPU/RSS/电量/空闲唤醒/真实 UDP 字节与包数尚未采集。
- 状态：BASELINE_MISSING。
- 下一步：在明确设备验收批次中先测基线，再讨论预算；不凭模型或 CI Runner 数据设定设备阈值。

## 5. 第一轮实施顺序（不扩大测试数量）

1. 先处理 R-01：增加直接生产回归，修复 Listener 启动失败计数语义，再按既有相关测试和完整 CI 验证。
2. 再澄清 R-02：先决定跨 Service 重建是否必须保留 Peer×Path 多路径状态；若需要，再设计 SQLite 迁移与兼容测试。
3. 随后评估 R-05：找出最小生产接收协调边界，避免为了测试而重写整个 Service。
4. R-03 优先改善事件关联和拒绝原因可观测性；不改变认证不变量。
5. R-04 先建立事件/资源基线，再决定是否调整重试频率。
6. R-06 保留 INCONCLUSIVE，等待可复现证据。
7. R-07、R-09 等待明确授权的真实环境验证；真机验收当前暂停。
8. R-08 在群聊产品功能进入实施批次时使用，不为提前覆盖而构造大量无业务价值的组合。

## 6. 与其他文档的关系

- LAN_P2P_SIMULATION_DEFECT_LEDGER.md：缺陷事实、根因、修复和回归证据的权威台账。
- LAN_P2P_SIMULATOR_PRODUCTION_TRACEABILITY.md：仿真模型、Android 生产类测试与真机边界映射。
- LAN_P2P_SIMULATOR_PHASE_REVIEW_2026-11-30.md：T1—T16 阶段复盘，不因本图谱建立而改变历史结论。
- PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md：项目级方法原则、原文讨论与渐进应用路线。
- README.md：项目文档总索引。

## 7. 更新规则

- 新增风险必须说明触发条件、后果、已有防护、证据层级、未覆盖范围和下一步。
- 风险关闭必须有修复前失败、修复后通过、相关旧场景回归和适用证据等级；静态审计不能单独关闭行为风险。
- 风险状态变化时同步更新本图谱与缺陷台账；只属于未知环境差异的风险不强行登记为生产缺陷。
- 每轮只选择最高收益且证据足够的一项推进；若没有新证据，不为保持活跃而增加测试。
