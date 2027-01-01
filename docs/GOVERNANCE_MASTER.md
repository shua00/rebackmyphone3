# 项目治理总控（唯一权威当前状态）

> 本文件是项目全局治理的唯一权威当前状态入口。治理工作源于生产仓库 `shua00/rebackmyphone3` 的 `feature/lan-p2p-v2-only`，本文件随该分支演进。
> 本文件只维护全局快照、专题状态、当前任务、授权边界和证据指针；专题技术细节仍由专题文档承载。GitHub 分支/提交、Actions、PR 和用户明确授权是各自事实领域的原始证据。
> **恢复规则：** 新对话或中断恢复时，先读取本文件，再按专题指针读取证据，最后重新核实远端 HEAD、Blob SHA、CI、PR 和授权；不得仅凭聊天历史推断实时状态。

- 建立日期：2026-12-03
- 权威仓库：`shua00/rebackmyphone3`
- 权威分支：`feature/lan-p2p-v2-only`
- 建立时生产分支基线：`7a5516856c1ac5af3d1844686b078ef26d7c705a`
- 建立时TrackingService源文件基线 Blob：`8be30a62c67033284ff141fd04ce508866f11101`
- 本次治理变更：仅文档；不修改生产代码、测试代码、CI workflow、PR或隔离分支。
- 分支保护：仓库级 Rulesets 查询为空；传统 Branch Protection 查询当前返回403，故保护详情未能核实。不得将其描述为已充分保护。
- CI路径过滤：当前生产 workflow 的 push 路径过滤未包含 `docs/**`；本次文档提交预期不触发APK构建，提交后仍需核实Actions事实。

## 1. 权威规则与职责边界

1. 本文件是唯一全项目当前状态入口。任何专题文档、README、聊天记录均不得与本文件竞争全局权威地位。
2. 专题进度文档保留技术过程、设计、测试、根因和专项证据；本文件只保留专题状态摘要、当前有效候选、精确SHA、CI/PR、授权和下一步。
3. 生产仓库记录生产实际状态、生产风险、正式同步和生产验证；测试仓库隔离分支记录候选实现与验证。测试CI通过不等于生产代码已修复或已验证。
4. 先隔离验证，后审查，获得明确生产同步授权后才可同步；同步后必须核对生产提交/Blob SHA并执行生产CI及所需验收。
5. 不因分支或PR仍存在就推断它是当前有效候选。每个专题只指定一个当前有效候选；其他候选必须标为历史、替代、废弃或待核实。
6. CI结论必须绑定精确HEAD SHA和Run ID。提交SHA变化后不得沿用旧SHA的CI通过结论。
7. 工作状态、验证状态、交付/授权状态分开记录，不得用单一“完成”掩盖证据或授权缺口。
8. 对话中断后不声称后台仍在执行；恢复时先查询远端真实状态，核实已发生的副作用，再决定是否继续。
9. 总控更新串行化。每次写入前重新读取分支HEAD和目标文件Blob SHA；同一批文件尽量原子提交。发生HEAD变化或写入冲突时停止并重新核对，不覆盖、不强推。
10. 每次重要状态变化在同一逻辑交付中更新本文件和事件日志。事件采用唯一编号；中断后先检查事件编号和GitHub提交，避免重复执行。
11. 不删除历史专题报告、隔离分支或PR来“整理状态”；清理必须单独盘点、说明依赖并取得授权。
12. 本文件与GitHub真实事实不一致时标记 `NEEDS_RECONCILIATION`，以对应GitHub事实源为准，核实后再修正总控。

13. **跨工作线架构不变量（强制）：** 所有工作线、模块、候选分支和 PR 的设计/实现/测试/集成都必须同时满足“即时可靠通信、项目感知、事件驱动、近零空闲能耗”。不得用高频轮询换取即时性，不得用长退避牺牲已恢复 Peer 的及时通信；无事件时不持续扫描/空转/重复唤醒，真实状态变化应及时触发重新评估；补偿探测必须低频、有界且按 Peer 隔离，单个离线 Peer 不得拖慢其他在线 Peer。优先复用现有状态 owner、scheduler、Listener/Lease/Generation 和 Path 生命周期门禁，不得为局部功能另建重复 timer/worker 或旁路状态机。详细资源效率审计仍以本文件 §3.67 为技术主记录，本条是跨工作线治理约束，不另建平行技术规范。
14. **跨工作线一致性门禁：** 每个新批次开始、设计变更、分支吸收、PR 集成和验收前，识别受影响工作线及共享状态 owner、scheduler、网络/Peer/Path/Listener 生命周期、协议/存储/ACK 语义；检查是否与其他工作线存在重复实现、相反调度策略、不同状态真相或测试覆盖空洞。不得因各分支各自 CI 通过就推断组合架构正确。
15. **偏差纠偏闭环：** 发现方案/代码/测试/计划偏离上述不变量或已接受架构决定时，立即暂停受影响范围的新增实现与合并动作，标记 `NEEDS_RECONCILIATION`；回到本总控及其指向的专题主记录，核对用户最新决定、权威文档有效规则、实时 GitHub/代码/测试事实和当前临时计划；区分“实现缺陷、文档过期、工作线冲突、经明确批准的例外”。形成最小纠偏方案、影响范围、回归矩阵和授权需求，经确认后执行；完成后同步唯一主记录/工作线索引/handoff，并验证偏差未传播到其他工作线。不得以聊天中的临时方案覆盖权威规则。

## 2. 状态模型
### 2.3 审查等级与替代机制

- **A级 — 独立人员审查（首选）**：审查人不是该候选代码的主要作者，具备足够上下文与审查权限；审查范围、意见、处理结果可追溯。PR作者自审不属于A级。
- **B级 — 受控替代审查**：没有可用A级审查人时，由助手执行结构化多视角复核，包括并发/生命周期、异常与资源释放、数据一致性/持久化、兼容性/安全边界、测试有效性及反向审查；同时复核精确代码差异、测试实现和CI证据。必须记录审查主体、候选SHA、审查范围、发现项、未覆盖项、证据边界及残余风险。B级不得标记为独立审查或A级通过。
- **C级 — 作者自检与自动化验证**：作者检查、静态分析、单元测试和CI可作为基础证据，但不能单独替代代码审查。
- **放行边界**：B级允许专题继续进行审计、隔离测试、Review包整理和低风险可逆工作；不自动授予生产同步权限。涉及数据丢失/损坏、持久化格式或迁移、认证授权/隐私、远程控制、安全边界、不可逆操作，或缺少关键故障场景证据的高风险变更，不能仅凭B级放行生产。应等待A级审查、补足专项验证，或由用户在充分披露残余风险后作出明确的例外决策；助手不得自行豁免。
- **生产同步仍独立授权**：任何审查等级、CI通过、PR状态均不能代替用户对具体专题、具体候选SHA和具体生产变更范围的明确授权。
- **状态标记**：使用 `REVIEW_A_PENDING`、`REVIEW_B_IN_PROGRESS`、`REVIEW_B_PASSED_WITH_LIMITATIONS`、`REVIEW_BLOCKED` 等明确状态；不得把“替代审查通过”简写成“独立审查通过”。

### 2.1 工作状态
`NOT_STARTED`、`AUDITING`、`IMPLEMENTING`、`TESTING`、`BLOCKED`、`CLOSED`。

### 2.2 验证状态
`NOT_VERIFIED`、`STATIC_AUDIT`、`UNIT_TESTED`、`CI_PASSED`、`INTEGRATION_VERIFIED`、`DEVICE_VERIFIED`。这些是证据层级/状态，不表示自动线性升级；必须写明证据边界。

### 2.3 交付与授权状态
`NOT_AUTHORIZED`、`TEST_AUTHORIZED`、`ISOLATED_VERIFIED`、`REVIEW_PENDING`、`PRODUCTION_AUTHORIZED`、`PRODUCTION_SYNCED`、`PRODUCTION_VERIFIED`。授权只在用户明确表达的范围内有效。

## 3. 当前全局状态（2026-12-17更新）

### 3.1 当前权威快照（2026-12-17）

- **生产权威分支：** `feature/lan-p2p-v2-only`。本次核对时 HEAD 为 `1349e4475a366b4fd487590bf8f1fa371848560b`；该提交为真机测试台账位置纠正的文档提交，不含生产运行时代码变更。此次总控同步仍只修改文档，不修改 runtime、测试、workflow、PR 或隔离候选。
- **Stage 0 / Phase 0 门禁：** Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。Phase 0 Step 1 仍为 `IN_PROGRESS / NOT PASSED`：候选 #3848 的 Python CI 通过，但 Android `testDebugUnitTest` 尚缺对精确候选 SHA 的执行证据。不得把其他分支/提交的 Android CI 结果移作 Step 1 证据。
- **当前审计批次：** 按用户指定顺序追溯真机测试节点 `#3910 → #3944 → #3973 → #4021`。四个节点的 CI 代码提交与 Run 均已绑定；四个 Run 均为 10/10 Jobs success。已下载并计算各 Run 的 CI APK 文件 SHA256，但现场安装 APK 的 SHA256 尚未从原始设备记录中确认，因此 CI APK hash 不等于已证实的现场安装版本，设备回归归因仍受此限制。
  - `#3910`：代码 `de68b7db9d550bf72e67a086873b76f32ac64b0b`；Run `49686501900`；artifact `16949855906`；diagnostic APK SHA256 `596a5b6452de8fc49a5ac6b146aeb4e28a60bcfd10e2276a6e929d2b33f81fdb`。
  - `#3944`：代码 `6c95bb79d8b3a8a21dfe264fa0a177d0f5efb360`；Run `49726768984`；artifact `16965753538`；diagnostic APK SHA256 `5da91a6ec4e34090b0c46cd65c58552f71be5d08bd2fac17a75719e6b2b39cbc`。
  - `#3973`：代码 `aa27dda478e87dea3a20f225e3cbf0d42a74d659`；Run `49761058180`；artifact `16981875320`；diagnostic APK SHA256 `05f3d86ec9e40f985d72a83f52734e4af6bfc885d1638402f374b6ae7cf469fb`。
  - `#4021`：CI 被测代码 `1d471b1aaad437d6acc1f0fcee96b0c2f05cc26e`；Run `49818170809`；artifact `17009954726`；diagnostic APK SHA256 `da69c3f35d5e5656963ab01e1ae59a11a3f3f4af6fb10db2ce3c989e80a190ad`。PR #11 后续有 19 个提交，包含 INIT-04 readiness 状态发布与旧 Listener 迟到失败/backoff 竞态修复；最终运行时代码/测试 SHA `6bd346eb9cbd642e920212b5c62a048d19ce18f4` 对应 Run #4029（ID `49858388723`），completed/success，10/10 Jobs success。当前 PR head `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` 比 #4029 被测代码 SHA 多 4 个文档提交；已核对 `TrackingService.java` 与 `TrackingServiceLifecycleTest.java` Blob SHA 完全一致，因此 #4029 覆盖当前 PR 的运行时代码和测试内容，但不覆盖后续文档提交。不得把 PR head 写成 Run #4021 或 #4029 的被测 SHA。
- **#3910 → #3944 差异审计：** 两个精确代码 SHA 相隔 42 commits，`TrackingService.java` +465/-58。没有发现该范围修改 AP Candidate 的枚举、接口排除或 Path Plan 选择方法；已核对 `refreshPeerRoutesForNetworkChange()`、`refreshWifiLanTransport()`、`reconcileLanChatSecondaryListeners()`、`hasFreshLanChatPeerRoute()` 方法体未变化。真正新增的是发现调度时序：#3910 Primary Listener READY 后单次 300ms beacon，#3944 改为 PathVersion/SocketGeneration 约束的 0/2/5 秒有限恢复 burst；Secondary Listener READY 后先发一次 path-scoped HELLO，再增加 2s/5s 两次探测。Secondary burst 使用共享 `lastPeerDiscoveryAt` 作为 discovery-window token，并在发送前复核 Lease、PathVersion、Generation 和当前计划。`LanPeerDiscoveryBackoff` 的 60s / 5m / 15m 常量未变化；消息 discovery challenge window 结束、定向挑战零发送失败、定向挑战超时是三类 `recordMiss()` 入口；Listener READY 的无固定目标恢复广播本身不直接推进 per-peer Backoff。定向挑战与消息级广播可在同一 Outbox 处理中同时排队、分别超时，理论上可能对同一 Peer 重复记 miss；该调用结构在 #3910 已存在，不是 #3944 新引入，尚需用两类 trace 和 route verified 事件确认。Path trust invalidation 会清空 backoff 并重置 discovery timestamp / recovery epoch。现场 backoff/延迟根因仍为 `UNKNOWN`；需按 Peer、Path、Listener Lease、trace 与 miss 触发源逐项关联。
- **#3944 → #3973：** 相隔 36 commits，差异集中于 Android 分片接收协调、重试分发、窗口策略、Outbox eligibility、Store 和对应测试；`TrackingService.java` +67/-20。Android 接收端改为先用标量完整性查询判断是否收齐，完整后才一次性物化分片集合；517 片 characterization 的 session materialization 从 517 次降为 1 次。此段没有修改 `server2.py`、`rescue2.py` 或 `lan_p2p_core.py`。#3973 的 Python `decode_packet()` 总数据报上限为 1200 bytes，`server2.py` 使用 `recvfrom(4096)`；896 bytes 不触发这两个长度上限。协议另有 `fragment_data` 最大 400 字符限制；但 Android `LanP2pFragments.RAW_FRAGMENT_BYTES=300` 与 Python `CHAT_FRAGMENT_RAW_BYTES=300` 对齐，标准分片 Base64 长度正好不超过 400 字符，该限制本身不能解释 895/896 总数据报边界。ValueError 仍可能来自 JSON/schema/auth/fragment assembly 的其他校验；缺少原始 datagram 与完整异常文本/堆栈，根因仍为 `UNKNOWN`。Android 分片接收正向证据不能等同 Python 服务端端到端通过。
- **#3973 → #4021：** 相隔 70 commits，差异包含 `TrackingService.java` +340/-43、诊断导出器/日志、INIT-04 Core READY 与 LAN Listener READY 分离，以及 Rescue2 诊断工作；虽有 `rescue2.py` 诊断功能变化，但未修改 `server2.py` 或 `lan_p2p_core.py`，因此没有修复 896-byte Python 分片解析问题。#4021 是 INIT-04 初始实现的候选 CI 检查点，不是 #3973 长消息问题的修复验收。INIT-04 后续并发状态发布修复代码 SHA `6bd346eb9cbd642e920212b5c62a048d19ce18f4` 对应 Run #4029（`49858388723`），10/10 Jobs success；当前 PR #11 head `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` 与 #4029 的 `TrackingService.java`、`TrackingServiceLifecycleTest.java` Blob 完全一致，后续仅 4 个文档提交。#4021/#4029 均不代表 ZTE 真机验收或 Stage 0 Exit。
- **隔离候选 PR：** PR #10 当前 Open / Draft / Unmerged，base `test/lan-multipath-unified-repair-20261213`，head `bbb11a3fa0b8e165fbae304f0d55a930cc0d0947`；PR #11 Open / Unmerged，base `test/lan-p2p-log3776-recovery-20261215`，head `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa`。PR #11 当前运行时代码/测试与 Run #4029 SHA `6bd346eb9cbd642e920212b5c62a048d19ce18f4` 的 Blob 一致，后续 4 个提交仅修改 INIT-04 文档。两者均不属于生产同步授权；不合并、不部署、不安装候选 APK。
- **当前执行边界：** 继续只读完成 #3910→#3944 的 Path Plan / Listener Lease / Peer Route / Secondary HELLO / Outbox 调用链审计，再完成 #3973 长消息差异与 #4021 INIT-04 差异边界。没有根因证据前不改 runtime；`server2.py` 修改仍须单独授权。真机测试台账从下一轮新测试开始登记，不追补旧目录。
- **真机台账：** [REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md](REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md) 是真机测试与问题闭环明细；本总控仍是唯一全项目当前状态入口。
- **生产/候选边界：** 生产运行时代码未因本批审计而修改。PR #10/#11 及各历史 CI artifact 仅为隔离证据，不构成生产同步授权或现场安装身份的证明。

### 3.2 历史快照（2026-12-09；以下内容保留为历史，不覆盖当前状态）


### 3.2.1 历史权威快照（2026-12-09）

- **生产权威分支：** `feature/lan-p2p-v2-only`；2026-12-09 已合并两项即时 P0 LAN P2P 修复，当前生产 HEAD `8b38832d68888fe81877a063ff8ea98e09d9e5fe`，`TrackingService.java` Blob `846487d29c5161f1bd9706cd031c8d64e6929f40`，`LanChatStore.java` Blob `64db7139718ae98e089d7b5ad41f4a6c0ca0535e`，`LanChatListenerPathFingerprintPolicy.java` Blob `d0c177f11f6518ddd3e6289303f3078000870d5b`。生产 CI Run [48318266939](https://github.com/shua00/rebackmyphone3/actions/runs/48318266939) attempt 2 completed/success，8/8 Jobs 成功；APK artifact `app-diagnostic-and-slim-apks` 818,564 bytes / ID `16293167416`。
- **生产仓库 P0 候选分支：** `fix/p0-ts-net-01-primary-ingress-lease-20261203`，当前盘点 HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`。该分支属于生产仓库，包含运行时代码/测试/workflow 差异；Push Run `47493794802` 为 failure，失败涉及测试时间替身缺少 `strftime`，不能将其当作已验收修复，也不能与测试仓库隔离 Candidate 混称。
- **TS-NET-01 隔离验证分支：** 测试仓库 `test/ts-net-01-p0-ingress-lease-20261205`，当前实时 HEAD `b760394db83ca419047be05466fb829c3083eb38`（本轮已刷新；之前 `d7462d7...` 为父提交/历史快照）。P4-15 被测代码/测试候选 SHA `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`，Run [48027387023](https://github.com/shua00/rebackmyphone3test/actions/runs/48027387023) 的 7 个 Jobs success、Android Build 按路径过滤 skipped；P0 服务 Harness 代码 SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6`，Run [47982911095](https://github.com/shua00/rebackmyphone3test/actions/runs/47982911095)。这些 SHA 对应不同被测内容，不能把文档 HEAD 当作代码候选 SHA，也不得把 skipped 写成 build passed。
- **TS-NET-01 Python Harness 结论：** 固定生产源码快照与 Candidate 使用同一服务级场景，覆盖 chat.py、rescue2.py、server2.py 的 Listener/Ingress/Lease 相关 P0-1～P0-5。它是 loopback/SQLite/真实子进程证据，不是当前生产 HEAD 的完整回归，也不是物理 LAN、Android OEM 或 Armbian systemd 验收。
- **阶段状态：** Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`；六条审计线尚未全部满足退出标准。硬门槛保持 `Stage 0 Exit → Framework Design Freeze → Implementation`。
- **当前工作范围（2026-12-09 优先级调整）：** P4-19 文档终审仍为 OPEN，未宣称关闭；用户明确要求先解决已确认且影响日常 LAN 聊天的生产缺陷，因此当前执行顺序调整为“生产 P0 修复批次 → 生产 CI → 双机闭环 → 集中移植既有生命周期/ACK/Listener 治理成果”。本轮仅按用户明确授权同步两项 P0：Outbox `sent` 状态不再误判为 final ACK；无有效 LAN Path 时 Primary Listener 不再捕获不存在的 Lease/获取 MulticastLock/固定重试。P4-19 后续文档终审与 Python Listener 服务级 Harness 暂停排队，不视为取消。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；本次两项窄范围修复不代表 Stage 0 Exit，也不等于 Framework Design Freeze 通过。
- **仓库分支目录：** [REPOSITORY_BRANCH_REGISTER.md](REPOSITORY_BRANCH_REGISTER.md) 记录双仓库 27 个分支的 HEAD 快照、关系、PR、CI 和归档分类；只作盘点，不执行清理。
- **隔离测试证据目录：** [测试仓库 TEST_EVIDENCE_REGISTER.md](https://github.com/shua00/rebackmyphone3test/blob/test/ts-net-01-p0-ingress-lease-20261205/docs/TEST_EVIDENCE_REGISTER.md) 记录各专题实际被测 SHA 与 Run，不覆盖生产状态或授权。
- **专题文档审计登记册：** [DOCUMENT_AUDIT_REGISTER.md](DOCUMENT_AUDIT_REGISTER.md) 记录双仓库文档冲突、链接、状态语义与 P4-19 证据；当前最新审计批次见 DOC-083（DOC-071～082 为连续补充快照）。
- **真机测试与问题闭环台账：** [REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md](REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md) 按测试应用 #编号绑定 APK SHA256、Git commit、CI 和基线代码差异，并逐项追踪现场问题、修复提交、完整 CI 与真机复验；从台账建立后的下一轮新真机测试开始登记，不追补重审既有 rz/1212、rz/1213、rz/1216/3973。
- **恢复规则：** 本节是 2026-12-08 当前快照；下方 2026-12-07 段落保留为历史记录。恢复工作时仍须重新查询远端 HEAD、Blob SHA、CI、PR 和授权，不得把本节 SHA 当成永久实时值。

- 治理阶段：TrackingService核心生命周期/网络路径/存储可靠性并行治理；LAN P2P V2仍持续推进。
- **历史快照（2026-12-07；已由本节 2026-12-08 当前快照 supersede）：** 当时首要工作为 P0 TS-NET-01 Primary ingress Lease 发布失败及 UDP 监听反复重启。现场日志 2026-12-03 19:05:29–19:05:54 每 5 秒重复 `Primary ingress Lease became stale after publication`，每次先获取 MulticastLock；当前生产 HEAD `74cce04635644a6e783254684bf1a93cfd835304` 的 TrackingService 调用链已确认 sentinel 非空但未注册 Lease，随后仍执行 capture 并失败。隔离修复分支 `fix/p0-ts-net-01-primary-ingress-lease-20261203` 已从该精确 HEAD 建立；生产代码尚未修改。其他已完成/待审查工作保持原记录。TS-DATA-02隔离候选最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a` 对应最终Run `47047132814` 8/8 Jobs通过。测试分支最新文档提交（本轮现场记录与索引）`a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e`。ZTE A2023BH Android 11已完成单设备局域网HTTP 503保留、HTTP 200真实gzip落盘、clearAfter=false保留、clearAfter=true清理快照且活动日志保留的现场验证；Rescue2 0/1统计口径与HTTP上传结果不一致，已登记为独立治理项。Redmi Note 8 Android 15、Redmi 4X API 25、热点/移动数据/VPN切换、真实中途断连、长期日志增长及A级独立审查仍待完成；生产代码未修改，B级不自动放行生产同步。
- 生产代码状态：本次总控建设没有修改生产代码。此前已完成的生产同步仅按下方专题记录。
- 已关闭治理批次（2026-12-03，GOV-2026-12-03-012）：GMT+8提交后间歇性Android单元测试失败，已按测试同步/生命周期清理竞态修正并合并PR #2。生产合并提交 `660d8ee554072b61138f6bc9e2bbd3a9a85a2488`；合并后生产分支Actions Run [47125149014](https://github.com/shua00/rebackmyphone3/actions/runs/47125149014) 对应精确SHA，8/8 Jobs成功，Android `testDebugUnitTest`、Debug APK和Release APK均成功。仅修改两个测试文件，无生产运行时代码变化。详见事件记录。

- 当前生产同步授权：GOV-2026-12-09-042 记录用户对 TS-NET-01 两项即时 P0 修复的明确、窄范围生产同步授权，已用于 PR #3（Outbox target-state gate + no-usable-LAN Primary ingress gate），不扩展至其他候选。TS-LC-01/02、TS-LISTENER-01、TS-DATA-02、TS-NET-02 等仍须按专题、候选 SHA 和范围单独授权；本次授权不覆盖这些工作。
- 审查机制：采用A级独立人员审查、B级多视角替代审查、C级作者自检/CI三级分级。当前没有可用独立审查账号；不得将作者自审或助手复核标记为A级。B级必须明确记录审查主体、范围、反向审查结果、证据边界和残余风险；高风险变更不得仅凭B级自动放行。


- **历史状态记录（2026-12-07，GOV-2026-12-07-021）：** Python chat.py、rescue2.py、server2.py 进程退出子项已在测试仓库隔离分支通过真实子进程/loopback CI；代码 HEAD `2757688ad3d52df55fa912f688c0a8756cbab69d`，Run [47801533284](https://github.com/shua00/rebackmyphone3test/actions/runs/47801533284) attempt 2 success，Python 650 tests / 1 skipped；Android Build 按路径过滤 skipped。该结果仅为 `ISOLATED_VERIFIED`，生产运行时代码未修改、未回灌。chat/rescue2 活动 HTTP handler drain、Server2 长阻塞 Executor worker、第二次 SIGTERM、SQLite 长锁与 Armbian systemd 10 秒停止预算仍未验证。Stage 0 继续 `IN_PROGRESS / DRAFT / NOT EXIT`。
- **当前硬门槛：** `Stage 0 Exit → Framework Design Freeze → Implementation`。Stage 0 六条审计线满足各自 Exit 条件后，才进入 Framework Design Freeze；框架设计冻结通过后才进入 Implementation。不得把 Python 三服务退出子项通过等同 Stage 0 Exit。

## 4. 专题总表

| 专题 | 工作状态 | 验证状态 | 交付/授权状态 | 当前有效候选/证据 | 当前阻塞与下一步 |
|---|---|---|---|---|---|
| LAN P2P V2总体 | AUDITING（#3910→#3944→#3973→#4021 证据链；INIT-04 后续复核至 #4029） | 四个节点 Run `49686501900` / `49726768984` / `49761058180` / `49818170809` 均 10/10 success；INIT-04 后续代码 SHA `6bd346eb…` 的 Run `49858388723` 亦 10/10 success；CI APK SHA 已记录，现场安装 APK SHA 未绑定 | 仅隔离候选；PR #10 Draft/Open、PR #11 Open，均未合并/未同步；生产 runtime 冻结 | #3910 `de68b7db…`；#3944 `6c95bb79…`；#3973 `aa27dda4…`；#4021 `1d471b1a…`；INIT-04 后续代码 `6bd346eb…`，当前 PR #11 head `4d0e0a51…` 仅多 4 个文档提交 | #3910→#3944 重点审计 Path/Listener/Peer Backoff/Secondary HELLO；#3973 长消息 Android 分片与 Python 端边界分开；#4021/#4029 为 INIT-04 初始实现及并发修复的独立候选证据。根因未确认，继续只读审计，不改 runtime |
| TS-RES-01 WifiLock | CLOSED（代码批次） | 生产CI Run `46810868823`通过；隔离验证Run `46817694652` 8/8通过 | 已生产同步；真机/OEM/资源证据未完成 | 生产候选提交 `2120cefd171fde9a1e047b810c46d4a7de1d510f` | 现场/OEM和资源验证仍未执行；不要把代码批次完成等同整项生命周期验收完成 |
| TS-RES-02 WakeLock | CLOSED（代码批次） | 生产CI Run `46822790859` 8/8通过 | 已生产同步 | 生产提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`，仅TrackingService.java | 真机/OEM后台限制及资源测量未完成 |
| TS-TEST-01 | CLOSED（隔离测试修复） | 测试仓库Run `46825787742` 8/8通过；Android Job复跑成功 | 测试仓库已验证；生产测试文件未同步 | 测试提交 `da66d7c17f61f1e0c11ba0542bb67625d591489e` | 是否同步生产测试文件需单独授权；不影响已完成的生产代码事实 |
| TS-DB-01～05 | AUDITING（静态审计阶段完成） | STATIC_AUDIT；断电、强杀、磁盘故障等动态证据未完成 | 生产代码未因该审计修改 | TrackingService生产源Blob `8be30a62c67033284ff141fd04ce508866f11101`；风险台账见[专题进度](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md) | Inbox去重/Peer历史/终态历史与SQLite空间增长等风险保留；按证据和优先级分批处理 |
| TS-DB-06 | CLOSED（隔离压力测试批次） | 测试仓库Run `46833148923` 8/8通过；Robolectric/Linux数据不代表真机性能 | 隔离验证完成；生产清理逻辑未同步 | 测试分支 `test/ts-db-06-storage-pressure`；报告位于测试仓库 | 真机/长期运行数据缺失；不据此增加VACUUM或常驻清理任务 |
| TS-DB-07 | BLOCKED（独立审查） | 隔离CI Run `46855931048` 8/8通过；Python 619 tests（1 skipped），Android Debug单测/Debug APK/Slim Release APK通过 | 测试授权范围内已隔离验证；未获生产同步授权 | 测试分支 `test/ts-db-07-python-outbox-bounds` HEAD `85b9472b8f121d8dd5d18b2df485c1998cf35add`；核心候选提交 `7a8bf2e15e7bcd91daaad92d7c8755f2a30cd780`；[Draft PR #2](https://github.com/shua00/rebackmyphone3test/pull/2) | PR #2仍Draft/Open；没有独立审查人。保持不合并、不同步生产 |
| T0-A / TS-LC-01/02 | BLOCKED（独立审查/设备验证） | CI_PASSED：隔离候选Run `47008816846`（#74）8/8 Jobs通过；Robolectric实际Service注册-destroy确定性并发屏障测试通过；注册失败回滚/重试和定位回调顺序测试已通过 | ISOLATED_VERIFIED / REVIEW_PENDING；生产代码未同步，未获生产同步授权 | 隔离分支 `test/ts-lc-01-02-registration-race` HEAD `cb69f75d64d3c46008871e3fd59366669c9559c5`；CI代码提交 `7d8b510c579d9e07ef627ca74c0619e922eef764`；TrackingService候选Blob `9f7bda19893962bc939ce41d22768ba260a70d33`；报告/风险台账已更新 | 独立审查账号仍缺；真机/OEM系统服务阻塞和现场网络验证未完成。旧PR #4采用另一套registrationLock候选，不得混用本候选证据 |
| TS-LC-01/02旧候选PR | BLOCKED（独立审查） | PR候选Run `46881280116` 8/8通过 | 未审查、未合并、未同步生产 | [Draft PR #4](https://github.com/shua00/rebackmyphone3test/pull/4)，head SHA `3e62802247ff7f51f76bd5fe9d91efc51139746b`；采用 `registrationLock` | 与当前 `ServiceRegistrationGate` 候选不是同一实现；不能合并两套CI证据。PR #4保持Draft |
| TS-LISTENER-01 | BLOCKED（独立审查/设备验证） | CI_PASSED：Run `46883571471`第二次尝试（run_attempt=2）8/8 Jobs成功；Android单测、Debug APK、Slim Release APK成功；首次失败为Robolectric Maven依赖下载 `SocketException: Connection reset`，无业务代码变更后重跑成功 | ISOLATED_VERIFIED / REVIEW_PENDING；生产代码未同步，未获生产同步授权 | 隔离分支 `test/ts-listener-01-noop-reschedule-prod-baseline` HEAD `150d52398c34f1073310a4a1749429cbc64e52d9`；CI验证提交 `5812c70fa09e52124ce9e7ecfcf95280339b071d`；候选代码提交 `73e2cea0f99722588984a440197f0cd5c1cbe7a4`；Artifact 817,056 bytes / ID `15673318203` | 独立审查和真机/OEM Listener运行/失败恢复验证待完成；不把自动化CI通过视为生产同步或现场验收 |
| TS-DATA-02 | TESTING（隔离候选冻结；ZTE单设备现场验证完成，其他设备/网络待验证） | DEVICE_VERIFIED（范围限定：ZTE A2023BH Android 11、当前局域网；另有CI Run `47047132814` 8/8 Jobs） | TEST_AUTHORIZED / ISOLATED_VERIFIED / REVIEW_B_PASSED_WITH_LIMITATIONS / FIELD_PARTIAL / REVIEW_A_PENDING；生产未授权同步、未修改 | 测试分支 `test/ts-data-02-log-upload-snapshot` 最新文档提交 `a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e`；代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a`；[隔离验证报告与现场记录](https://github.com/shua00/rebackmyphone3test/blob/test/ts-data-02-log-upload-snapshot/docs/TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md) | ZTE单设备已验证HTTP 503保留、真实gzip落盘、clearAfter=false保留、clearAfter=true清理已封存快照并保留新活动日志；Rescue2 0/1时间戳统计不能代表HTTP结果，需单独治理。Redmi Note 8/Redmi 4X、热点/移动数据/VPN切换、真实网络断连、长期增长及A级独立审查仍待完成；高风险日志保留/删除变更不得仅凭B级放行，生产同步需A级审查或用户明确例外决策并另行授权 |
| TS-NET-01 | AUDITING / IN_PROGRESS（P0；Stage 0 未退出） | **生产已同步两项即时 P0 修复**：Outbox `sent`/fragment ACK gate 与无有效 LAN Path 的 Primary ingress Lease/MulticastLock 准入；生产 CI Run `48318266939` attempt 2 8/8 success。ACK Receipt、Fragment final sender gate、Python P0 Harness 等仍有隔离证据；Listener rebind 代际交接、双机闭环与其他网络矩阵仍未完成 | 两项修复 `PRODUCTION_SYNCED / CI_PASSED`；尚未 `DEVICE_VERIFIED`；Stage 0 仍 OPEN | 生产合并提交 `8b38832d68888fe81877a063ff8ea98e09d9e5fe`；PR [#3](https://github.com/shua00/rebackmyphone3/pull/3)；候选 CI Run `48317588774` 8/8；生产分支 CI Run [48318266939](https://github.com/shua00/rebackmyphone3/actions/runs/48318266939) attempt 2 8/8；APK artifact 818,564 bytes / ID `16293167416` | 下一步：按当前生产 HEAD 建立统一隔离候选，集中纳入已验证的 ACK Receipt、ServiceRegistrationGate/注册销毁保护、Listener 无效 8 秒重调度清理；逐项核对共同基线与测试证据，不混用旧 `registrationLock` 候选。之后完整 CI，再做一次 ZTE↔Note8 双向消息/InBox/ACK/Outbox 闭环。Stage 0 不因本批而退出 |
| TS-NET-02 | AUDITING / STATIC_REVIEW_REFRESHED | 当前生产 Blob 已复核：Secondary Listener 只发本路径 peer.hello；空目标首发 payload 仅发 primary；Primary bind/publish 失败时 Secondary 健康不能打开 Outbox send path；固定 target 已有 secondary RouteBinding 时可单播/有界 fallback | 只读 E2 审计；未授权生产实现 | TrackingService Blob `8be30a62c67033284ff141fd04ce508866f11101`；LanChatListenerPathPlan `a4c927f2a7a6c3e7d1269075a67e62e6c8396454`；LanAdaptiveRouteSelector `b87b4e3d60a53968ab2f5d71753f8f35a47abff7`；事件 GOV-2026-12-08-004 | 先定义多路径首发与 Primary-loss 语义，再做隔离 characterization/positive-control 矩阵；保持 WINDOW absolute deadline 与 late-recipient 禁止规则，不实施生产修复 |

## 5. 测试仓库开放PR快照

以下是建立总控时核实的快照；恢复工作时必须重新查询，不可把它视为永久实时状态。

| PR | 状态 | 专题/分支 | 备注 |
|---|---|---|---|
| [#1](https://github.com/shua00/rebackmyphone3test/pull/1) | Draft / Open / 未合并 | WifiLock历史隔离验证 | 对应生产候选已同步并通过生产CI；需后续确认PR作为历史验证记录还是仍需独立验收，不将其当作待同步代码 |
| [#2](https://github.com/shua00/rebackmyphone3test/pull/2) | Draft / Open / 未合并 | TS-DB-07 | 8/8 CI通过，独立审查阻塞；不合并、不生产同步 |
| [#4](https://github.com/shua00/rebackmyphone3test/pull/4) | Draft / Open / 未合并 | TS-LC-01/02旧候选 | 与当前隔离分支候选设计不同；不混用证据 |
| #3 | Closed | 旧TS-LC基线候选 | 已关闭且未合并；其CI不作为当前候选证据 |

## 6. 当前执行顺序

1. **P4-19 关闭后，先完成 TS-NET-01 Python 真实 Listener 服务级 Harness 后续复现：** 重点是 Listener rebind 时旧 Socket 与已排队 Dispatcher 任务的 generation/ownership 交接，以及 Armbian systemd 实际 SIGTERM/StopTimeout、不可结束 HTTP handler/SQLite 调用的硬停止预算。复用固定生产 Baseline 与隔离 Candidate，先形成可重复服务级证据和边界报告；在此之前不并行扩大其他局部审计，不先跳到修复/设计，不修改生产 runtime/tests/protocol/schema/dependencies。P0-1～P0-5 和 P4-15 已有的 CI 证据不能替代这些未覆盖场景。
2. TS-LC-01/02：隔离并发注册-destroy回归已通过Run `47008816846`（#74）；保留独立审查、真机/OEM验证阻塞，不同步生产。
3. TS-LISTENER-01：Run `46883571471`第二次尝试8/8成功；记录首次失败为Robolectric Maven依赖下载连接重置，不修改业务代码；保留独立审查、真机/OEM验证阻塞。
4. TS-DATA-02隔离候选CI与rename失败/回滚恢复注入完成；最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a`，Run `47047132814` 8/8 Jobs通过。ZTE A2023BH Android 11已完成单设备局域网日志上传/清理现场验证，详细证据见测试仓库专题报告和事件 `GOV-2026-12-03-011`；其他设备、网络类型、真实中途断连、长期增长及A级独立审查仍待完成。生产代码未修改，不合并、不生产同步。
5. TS-NET-02 的多路径首发/Primary-loss 审计暂缓；仅在上述 Python Listener Harness 服务级复现和边界报告完成后，按 Stage 0 总控重新排序，不与 Harness 后续并行。
6. 按专题分别记录独立审查阻塞；不得自行合并PR或生产同步。


## 6.1 已关闭治理批次：Android 单元测试同步竞态（GOV-2026-12-03-012）

- 工作状态：CLOSED（本批测试稳定性修正）；验证状态：CI_PASSED；交付状态：PRODUCTION_SYNCED / PRODUCTION_VERIFIED（仅指测试代码合并及对应生产分支CI，不代表新增设备运行时验收）。
- 原始基线：GMT+8时区格式提交 `0f83ec63ec0ff9e6fd13680e8f4bf5f66733dbd6`；此前成功CI基线Run `46822790859`（提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`）。GMT+8提交后的原始CI Run `47117098527` 首轮出现两项间歇性失败：`TrackingServiceLifecycleTest.destroyRejectsFragmentWindowContinuationAfterPersistingAuthenticatedAckBitmap` 与 `DiagnosticExecutorTest.ioAndSecurityFailuresHaveDifferentStableCodes`；原Run重跑后通过。现有证据不支持将失败归因于时区格式修改，也没有确认生产运行时缺陷。
- 隔离修正分支：`fix/ci-test-lifecycle-races-20261203`。提交 `cca55ae758b29622e6c5ddebb6720618ed5cb2bf` 修正ACK bitmap测试销毁后的Store句柄读取竞态：保留销毁前持久化验证、continuation拒绝和active/pending key清理断言，移除异步Store关闭期间通过旧句柄读取的断言。提交 `4887cf9a511219eea92e926daa9e530e639ebfd3` 为DiagnosticExecutor测试增加Probe sentinel屏障，确保全局Probe worker slot实际释放后再结束测试清理。
- 隔离CI：Run [47122434183](https://github.com/shua00/rebackmyphone3/actions/runs/47122434183)，对应隔离候选及临时CI触发配置，8/8 Jobs成功；Android `testDebugUnitTest`、Debug APK和Slim Release APK成功。临时workflow分支触发项在PR最终diff前已撤销，没有进入生产合并差异。
- PR审查与交付：[PR #2](https://github.com/shua00/rebackmyphone3/pull/2) 经最终差异审查后由用户明确同意Squash合并。合并提交 `660d8ee554072b61138f6bc9e2bbd3a9a85a2488`，标题 `test: fix flaky Android lifecycle unit tests`；与原生产基线 `0f83ec63ec0ff9e6fd13680e8f4bf5f66733dbd6` 比较，最终仅两个测试文件变化：`TrackingServiceLifecycleTest.java`（3 additions / 2 deletions）和 `DiagnosticExecutorTest.java`（27 additions），无生产Java、Gradle、协议或workflow变更。
- 合并后生产验证：Actions Run [47125149014](https://github.com/shua00/rebackmyphone3/actions/runs/47125149014)，Run #2918，事件 `push`，分支 `feature/lan-p2p-v2-only`，head SHA 精确匹配 `660d8ee554072b61138f6bc9e2bbd3a9a85a2488`，`completed / success`，8/8 Jobs成功。Android Build Job日志明确包含 `> Task :app:testDebugUnitTest`、`> Task :app:assembleDebug`、`> Task :app:assembleRelease`，并分别以 `BUILD SUCCESSFUL` 结束；其余Python、Windows Socket Binding、Linux/Windows三节点模拟器和Rescue2 reference model Jobs均成功。
- 归因结论：两项问题分别是测试对异步Store teardown完成条件缺少屏障，以及测试worker退出信号早于外层Probe包装器释放全局slot；修正只增强测试同步条件，不改变生产运行时行为。原始失败Run重跑通过与隔离/生产分支CI通过共同支持“间歇性测试竞态”判断，但不据此声称对所有环境已证明绝无其他问题。
- 生产状态：测试修正已合并到生产权威分支并通过精确SHA的生产CI；没有修改生产运行时代码，没有新增真机验收结论。本批可关闭，不再为这两项失败追加代码修改。
- 后续：如未来同一测试再次失败，必须基于新的失败Run与日志重新归因，不得直接复用本事件结论。



## 6.3 项目级架构决策：多端路径协同属于网络感知增强（GOV-2026-12-04-022）

- **权威原则位置**：生产分支 `feature/lan-p2p-v2-only` 的 [统一网络感知与自适应路由架构](UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md) §2.1.1。
- **决策**：多端路径协同不是独立于 Network Awareness 的第二套网络系统，而是网络感知的跨设备增强；遵循“端内独立感知，端间协同增强”。
- **端内职责**：Android、Python/Linux 各自维护本机网络观察、Path Identity/Generation、Socket/Listener、Resource Owner 和本地 Lease。
- **端间职责**：在认证会话上增量交换候选、真实端点观察、双向验证证据、生命周期事件和有限质量事实；共享事实，不共享远端资源所有权。
- **信任门槛**：CIDR、SSID、local_ip、HTTP 在线或单向 UDP 收包都不能单独形成可信直连 route；必须有设备身份认证、双向挑战/回包和确切 Peer×Path 绑定。
- **Server2/Rescue2**：允许作为会合点、缓存或受控中继，不得成为普通 LAN 快路径硬依赖。
- **业务边界**：Chat、Transfer、Command 消费共享路径事实，但保留各自协议、队列、资源 Owner、授权和幂等边界。
- **资源边界**：普通单路径不得增加常驻线程、周期接口扫描、每包 HTTP、广播风暴或无界 fan-out。
- **执行状态**：本决策已进入生产权威文档；TS-NET-01 阶段0实现审计仍在隔离分支进行，阶段0未通过。隔离分支报告不能自行改变生产总控状态；每次审计结论应回写生产总控/事件日志，经复核后成为项目权威记录。
- **当前生产代码状态**：本事件只更新文档，不修改生产运行时代码、测试、依赖、协议或 CI workflow；未触发 CI。不得将本次文档决策表述为已实现或已验收。



## 6.4 当前P0：TS-NET-01 网络感知控制面只读审计（GOV-2026-12-04-033）

- **权威专题计划**：[TS-NET-01 统一网络控制面专项计划](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md)。生产分支文档是唯一权威；隔离分支只作为审计/实现工作区。
- **当前阶段**：阶段0完整只读审计，IN_PROGRESS。不能因为已有部分路径生命周期组件或 HELLO/ACK 握手就宣告阶段0通过。
- **Android 首轮结论**：已有精确 Ingress Context、nonce→Socket/Path/Generation/Resource Lease 绑定、Peer×Path 内存 RouteBinding 和持久化准入 CAS；SQLite Peer Directory 仍为 peer_id 单行，不能持久化同一 Peer 的多条路径。
- **Python 首轮结论**：chat.py/Rescue2/Server2 共用 HMAC v2/nonce challenge，使用真实 UDP recvfrom endpoint；但 Peer Directory 仍是 service-scope + peer ID 单行，wildcard socket 未绑定具体接口，无本地 Path Generation/Socket Lease/Peer×Path 持久化。

- **最新动态证据（2026-12-05）**：测试仓库隔离分支 test/ts-net-01-p0-ingress-lease-20261205 提交 34bb10e7e04480b1ee4064d8d437170c0034a46b，Actions Run [47509156653](https://github.com/shua00/rebackmyphone3test/actions/runs/47509156653) 8/8 Jobs 成功。P0-1 endpoint 回退在 chat.py/rescue2.py/server2.py 动态复现；P0-2 Server2 health 假就绪动态复现；P0-3 三服务 v2 与 Server2 legacy 退避期间旧 Socket 发送动态复现；P0-4 三服务旧 Dispatcher 任务跨 Listener 重绑后继续持久化并尝试经旧 Socket ACK。Python 全量 615 项通过、1 项跳过。以上是隔离测试对生产源码 Blob 的动态复现，不代表生产代码已修复或生产分支 CI/真机验收通过。
- **统一根因方向**：Python 缺少贯穿 ingress、Dispatcher、Socket 退役、Peer endpoint 写入和 ACK 的不可变 Listener/Socket 世代上下文；durable message claim、route mutation、ACK send 必须分开授权。详见专项计划 §0.32。
- **新增待验证项**：nonce challenge 将新 endpoint 激活后，旧 Message lane 的 suspect 写入是否覆盖/降级 active route；Fragment 跨世代语义、ACK 真实送达和 Android 对照尚未完成。
- **跨端结论**：当前可实现设备级互通和双向 challenge，但尚未实现双方对等、可恢复的 Peer×Path 协同；这属于源码结构差距，不代表已复现现场多网卡故障。
- **已完成的阶段0首轮工作**：Android/Python HELLO-ACK、Server2 地址字段与报告生命周期、Android NetworkCallback/PathPlan/Resource Owner/Retry、Python wildcard UDP/Dispatcher/Recovery worker、现有测试覆盖和跨端 Path Observation 字段读写边界静态追踪；跨平台故障注入矩阵、资源红线与缺失测试设计已写入专项计划，尚未执行。
- **Android 资源结论**：NetworkCallback 按类别合并，完整 PathPlan 经 Path Write Gate 发布；Chat/Transfer/Pairing/Discovery Owner 分离。Primary retry 可替换取消，Secondary retry 未保留 ScheduledFuture，存在同一 PathVersion 旧任务提前触发的静态风险，尚未复现。Transfer 多个子系统重复读取 PathSet，成本未测量。
- **Python 资源结论**：三车道 BoundedPacketDispatcher 有界并惰性启动，close() 存在但三个服务未见 shutdown 调用点；Recovery worker 每秒唤醒检查 Outbox due Peer，不是接口扫描；UDP wildcard Socket 无本地 Path Generation/Owner。服务级退出语义待验证。
- **Chat 多路径边界澄清**：`verifiedChatPeers` 是兼容/成员提示缓存，不是多 Listener 场景的路由授权源；`invalidateVerifiedChatPeers()` 不会直接清除仍有效的 Registry Peer×Path bindings。真正的持久化缺口是 LanChatStore 每 Peer 单行，多 Listener 发送仍要求当前 Registry binding。
- **现有测试覆盖**：PathLifecycle、ResourceOwner、ListenerRuntime、Service Destroy 和 BoundedPacketDispatcher 组件测试可复用；NetworkCallback 并发注册、Secondary retry deadline、Python 服务级 shutdown/SIGTERM、重复 PathSet 枚举预算尚无充分动态测试。专项计划 0.25 已列出后续测试设计；阶段0只读期间不修改测试。
- **跨端 Path Observation 结论**：Android HELLO 发送 network_scope SHA-256 hint 与 capabilities；Python 发送空 network_scope、虽发 capabilities 但不消费；Python Peer 表虽有对应列，record_peer/complete_peer_challenge 未写入。当前有 nonce/endpoint 双向挑战，但没有对等 Path Observation/Peer×Path 字段协商。
- **新增 Transfer 退出结论**：TCP Listener 有有界 worker awaitTermination，Discovery 有 1.5 秒 worker join；Pairing Control Server 仅 shutdownNow + accept join 1.5 秒，没有 worker pool termination wait。阻塞 handler 下是否尾留待动态验证。
- **新增 Python 退出结论**：chat.py/rescue2.py/server2.py 的 UDP listener、Dispatcher/recovery worker（以及 Server2/Rescue2 其他后台线程）均以 daemon thread 运行；未发现 SIGTERM/SIGINT/atexit/统一 stop Event 或服务调用 Dispatcher.close()。Dispatcher.close() 每 worker 默认 join 1 秒，阻塞 handler 超时后仍可能存活。实际尾留/丢队列/端口重启影响待动态验证。
- **部署边界补充**：此前设备状态/Journal 记录确认 Armbian 的 devicefinder.service 作为独立 root 进程运行 /usr/bin/python3 -u /root/server2.py，systemd 曾成功完成 stop/deactivate/start；这只证明进程级重启，不证明应用层 graceful drain。unit 文件指令尚未取得。
- **已完成的跨端动态证据更新（2026-12-07）**：P0-1b（新 endpoint B 已 nonce-verified active 后，旧 Message lane A 覆盖并降级 route）与 P0-1c（旧 Listener challenge nonce 在重绑后被新 Listener 接受）此前已在 chat.py/rescue2.py/server2.py 隔离 subprocess 测试中动态复现；不是修复通过。Fragment 首批跨 Listener 世代测试现已进入最终隔离 CI：Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856)，最终 head SHA `c6c53cc13010e27e335033066efacaad1701b057` 精确匹配，Python 639 tests / 1 skipped；其中 `test_p0_fragment_durable_store_survives_listener_rebind_but_old_fragment_ack_is_rejected` 与 `test_p0_fragment_completed_claim_can_drain_but_final_ack_uses_retired_socket` 均实际执行通过，覆盖 chat/rescue2/server2。前者验证首片段持久化跨 Listener rebind、当前 Listener 接收尾片段并完成 durable claim、旧 Fragment ACK 仍尝试旧已关闭 Socket；后者验证 complete-message claim 后旧任务 drain 时最终 ACK 仍走 retired Socket。该结果是隔离测试对现有生产源码行为的动态证据，不代表生产已修复。
- **最新 Android challenge 竞态证据（2026-12-07）**：`peerAckRevokedDuringSqliteUpsertCommitsOnlyUnadmittedRouteHint()` 已在隔离分支用第二 SQLite writer connection 动态注入 revoke-vs-upsert：撤销发生于 `upsertPeer()` 写事务期间，Peer row 可提交但 `verified_route_admitted=0`，post-store Context gate 阻止 Registry/cache/latch promotion。最终 Run [47766858427](https://github.com/shua00/rebackmyphone3test/actions/runs/47766858427) 精确 SHA 匹配且 8/8 Jobs success，Python 639 tests / 1 skipped。详见专项计划 §0.40.21。
- **最新 Android Fragment Context 证据（2026-12-07）**：`LanChatFragmentReceiveCoordinatorTest` 已增加 Inbox commit-vs-revoke 与 delivered completion probe 两段 ACK 间 revoke 的故障注入；最终隔离 SHA `f4962358877dfc4f8b43fb4600df35fd6cd3260c` 的 Run [47767702869](https://github.com/shua00/rebackmyphone3test/actions/runs/47767702869) 精确匹配且 8/8 Jobs success。结果：Inbox durable commit 可保留，但旧 Context 不发送 final ACK；replacement completion probe 可完成 final ACK且不重复 Inbox commit。详见专项计划 §0.40.22。
- **最新 ACK Receipt Socket 证据（2026-12-07）**：`authenticatedAcksQueuedBeforeSamePathRebindPersistWithoutOldSocketAuthority()` 已使用 CountingDatagramSocket，并等待 ACK Executor 与 Fragment continuation Executor 两个 barrier drain 后断言旧 Listener Socket sendCalls=0；已验证 Receipt 允许已准入 ACK 完成 durable mutation，但旧 Context 后续发送不被授权。最终隔离 SHA `0eceff2eced48d152b2763466215b9603941806f` 的 Run [47768514544](https://github.com/shua00/rebackmyphone3test/actions/runs/47768514544) 精确匹配且 8/8 Jobs success。详见专项计划 §0.40.23。
- **Late marker / WINDOW 审计更新（2026-12-07）**：隔离测试模拟 `markPeerRouteRegistryAdmitted()` 在 Owner/Lease revoke 后才完成，证明 DB marker 即使为 1，也不能让 retired Socket 通过 current Listener/Registry send gate；same-path replacement 仍可按既有 Path Generation 规则复用此前已验证 route。静态核验 `isDiscoveryPending()` 与事务内 `setTargets()` 双重检查绝对 deadline，compatibility cache 只能在未关闭的 discovery window 内影响 message-level recipient candidate，不延长窗口、不重写冻结目标，也不直接授权 UDP send。详见专项计划 §0.40.24。
- **历史下一步记录（截至 2026-12-07；已被后续工作推进，不代表当前任务）：** 当时仍待 marker transaction、Fragment/ACK 剩余调用链、Python shutdown、systemd、真机矩阵和 Stage 0 报告。其后 Python 三服务 shutdown 已在隔离分支接入统一退出流程并通过子进程验收，详见测试仓库 `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` 与 `TEST_EVIDENCE_REGISTER.md`；其余未决项仍须按当前治理总控核验，不能从此历史列表推断全部完成。
- **执行边界**：P0-1～P0-4、Fragment 及网络矩阵动态测试只在测试仓库隔离分支执行；生产仓库仅更新权威文档。阶段0退出前不改生产运行时代码、生产测试、依赖或协议，不接入 AP wildcard，不进行生产代码同步。


- **Python 生命周期历史证据（2026-12-07；后续已实施推进）：** `BoundedPacketDispatcher.submit()` 与 `close()` 的 admission 竞态及 close timeout 边界曾由 SHA `4ca0ceff37334ffb4fca49ca3cde6db88b2400de` / Run `47770271060` 动态复现。该记录是缺陷复现，不是当前未修复状态；其后统一 shutdown 状态机已在测试仓库隔离分支接入 chat.py/rescue2.py/server2.py，并由 Run `47801533284` attempt 2 验证成功。具体残余边界以测试仓库 Python shutdown 审计报告为准，生产运行时代码仍未同步。
- **systemd 现场边界校正**：旧文档曾声称 devicefinder.service 为 KillSignal=SIGTERM、TimeoutStop=10s、SendSIGKILL、Restart=always/3s，运行的是旧版 Server2 v2.5.13-r1；但未保留 unit 文件内容或原始 systemctl show 输出，且治理事件记录这些属性未知。该数值组降级为 HISTORICAL_CLAIM / NOT VERIFIED，不作为已确认属性或当前 10 秒预算。已确认的只有 unit 路径、root 下运行 /usr/bin/python3 -u /root/server2.py 与一次 systemd stop/start 观察；应用层 graceful drain 仍未证明。
- **阶段0历史任务状态（2026-12-07）**：当时的下一步是隔离实现有序 Python shutdown 状态机。该子任务随后已完成隔离接入与子进程 CI 验收；当前不再以“定义 shutdown 状态机”为下一步。真实部署 systemd unit 内容/有效属性、实际 stop budget、设备/OEM 网络矩阵及六条 Stage 0 审计线整体退出仍须单独核验。
- **本轮验证边界**：Run 47770271060 是测试仓库 Python-only CI；Android build skipped 不可描述为 APK 构建通过。所有隔离测试成功均不等于生产运行时代码修复、生产CI或真机验收。

## 7. 总控更新事务与中断恢复

每次总控变更按以下流程执行：

1. **PREPARED**：记录操作ID、目标文件、预期变更、当前分支HEAD和文件Blob SHA。
2. **IN_PROGRESS**：重新读取最新HEAD；串行准备文件内容；同一批主控与事件日志尽量放入同一提交。
3. **COMMITTED**：GitHub返回提交SHA；记录提交和变更文件。
4. **VERIFIED**：重新读取分支HEAD、文件内容和Blob SHA；检查事件ID、专题状态和授权边界一致。
5. 若中断：先查询分支HEAD、提交历史、目标文件和事件ID；已提交则补做验证，未提交才继续。HEAD变化或并发冲突时停止并重新核对，不盲目重试。

### 恢复时最小步骤

1. 读取本文件最新版本。
2. 读取本文件“当前执行顺序”对应专题报告。
3. 实时查询生产权威分支HEAD和相关测试分支HEAD。
4. 查询精确候选SHA对应的Actions运行与PR状态。
5. 核对用户授权是否覆盖下一步操作；没有授权就只审计/提出方案。
6. 将已发现的状态差异先标记 `NEEDS_RECONCILIATION`，核实后更新总控与事件记录。

## 8. 证据入口

- 项目级网络感知与多端协同架构：[UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md](UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md)
- TS-NET-01 P0 专项权威计划：[TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md)
- LAN P2P专题技术进度：[LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md)
- TrackingService 早期实施进度与历史证据索引：[TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md)；当前风险详情见 [审计与风险台账](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md)
- TrackingService风险台账：[TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md)
- 项目文档目录：[README.md](README.md)
- 测试仓库隔离验证与PR链接见第4、5节。详细测试报告留在测试仓库，不复制到生产仓库。

## 9. 事件记录

- 初始建立事件：[2026-12-03 总控建立与职责迁移](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-001`。
- 多端路径协同定位为网络感知增强能力：[2026-12-04 生产架构决策](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-022`。
- TS-NET-01 Android/Python HELLO-ACK 首轮只读调用链审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-023`。
- TS-NET-01 Server2 地址字段来源与发送用途首轮审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-024`。
- TS-NET-01 Server2 路径报告乱序与地址缓存生命周期审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-025`。
- TS-NET-01 跨平台故障注入矩阵与资源预算门槛：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-026`。
- TS-NET-01 Android 网络事件/资源 Owner/Retry 与 Python 运行资源生命周期首轮审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-027`。
- TS-NET-01 现有测试覆盖映射与缺失测试设计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-028`。
- TS-NET-01 Android/Python 跨端 Path Observation 字段写入/消费边界：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-029`。
- TS-NET-01 阶段0正式审计报告初稿 0.1：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-030`。
- TS-NET-01 Android Transfer/Pairing/Discovery worker 退出边界：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-031`。
- TS-NET-01 Python 服务级 shutdown 与 daemon worker 生命周期：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-032`。
- TS-NET-01 阶段0正式审计报告增补 0.2：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-033`。
- TS-DATA-02 B级多视角反向审查与重试文件名缺陷修复：[2026-12-03 TS-DATA-02 B级审查](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-007`。
- TS-DATA-02 rename失败/回滚故障注入：[2026-12-03 TS-DATA-02 rename rollback tests](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-009`。
- TS-DATA-02 Android真机/OEM现场验证准备：[2026-12-03 TS-DATA-02现场验证计划](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-010`。
- TS-DATA-02 ZTE A2023BH单设备现场验证：[2026-12-03 TS-DATA-02 ZTE现场验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-011`。
- TS-DATA-02真实 FileLogger 写入路径回归补充：[2026-12-03 TS-DATA-02写入路径回归](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-008`。
- 审查机制调整：[2026-12-03 三级审查机制与替代审查边界](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-006`。
- TS-DATA-02隔离候选与CI结果：[2026-12-03 TS-DATA-02隔离验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-004`。
- TS-DATA-02第二轮HTTP故障注入：[2026-12-03 TS-DATA-02 HTTP验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-005`。


## 6.2 当前P0：TS-NET-01 Primary ingress Lease 发布失败（GOV-2026-12-03-013）

- 工作状态：IMPLEMENTING；验证状态：DEVICE_LOG_CONFIRMED + STATIC_CALLCHAIN_CONFIRMED（尚未修复验证）；交付状态：TEST_AUTHORIZED / ISOLATED_FIX_IN_PROGRESS。用户已明确要求立即按P0治理。
- 生产基线：`feature/lan-p2p-v2-only` HEAD `74cce04635644a6e783254684bf1a93cfd835304`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`。隔离分支已建立：`fix/p0-ts-net-01-primary-ingress-lease-20261203`。
- 已确认根因链：当 `lanChatListenerPathPlan` 尚无 Primary 且 `wifiLanFingerprint` 为 `NO_WIFI`/`UNAVAILABLE`/`ERROR` 时，`listenerPathFingerprint` 仍是非空 sentinel；`listenerPathVersion == null` 走 legacy publication；Socket 发布阶段因 fingerprint 无效而跳过 Runtime Lease register，但随后仅以 `listenerPathFingerprint != null` 判断仍调用 `LanChatDispatchContext.capture()`，捕获不到 Lease，抛出 `Primary ingress Lease became stale after publication`。MulticastLock 在 bind/publication/capture 成功前已获取。
- 现场证据：2026-12-03 19:05:29、19:05:34、19:05:39、19:05:44、19:05:49、19:05:54，重复出现“MulticastLock 已获取 → Primary ingress Lease became stale after publication → 5秒后重连”。这是运行时缺陷确认，不再沿用旧 `NO CONFIRMED DEFECT` 结论。
- 同步审查项：日志每轮都显示“第1次重连”，但当前代码 `recordFailure()` 后再读取 backoff count；必须继续检查计数对象生命周期/调度路径，不能仅凭日志推断指数退避没有实现。
- 修复边界：无有效 LAN path 时不发布 Primary、不获取 MulticastLock、不进行定时空转；等待 Network/热点/路径计划事件；有效 `LOCAL_INTERFACE_CANDIDATE` AP 路径必须仍可准入；startup readiness 与 selfHeal 不得在路径计划未就绪时抢跑；真实 bind/receive 失败保留有界退避；HTTP失败不得耦合 UDP恢复。
- 必须测试：sentinel 无 Lease/Socket/MulticastLock；合法 STA 路径成功；合法 AP/local-interface candidate 在无 STA 时成功；startup/selfHeal早于初始 plan 时安全 defer；路径从无效变有效时只启动一次；path撤销与generation handoff；stale Lease不可dispatch；无路径无5秒/8秒轮询；HTTP故障不触发UDP恢复。
- 当前状态：只完成文档升级和隔离分支创建；修复代码、测试、CI和真机复测均未完成。不得标记为已修复。


## 6.5 TS-NET-01：Python 服务停服与 Dispatcher 生命周期补充（GOV-2026-12-04-035）

- **历史快照（2026-12-04，GOV-035 建档时）：** Python `chat.py`、`rescue2.py`、`server2.py` 没有统一 Stop Event / SIGTERM、SIGINT graceful shutdown 编排；server2 HTTP executor 与 health/UDP/后台 worker 未由统一流程收敛。该描述已由 GOV-2026-12-07-021 更新，不再代表当前隔离分支状态。
- **Dispatcher 证据更新：** close-vs-submit stranded queue 与 close timeout worker alive 已由确定性并发故障注入动态复现；修复候选已在隔离分支通过 CI，生产分支未修改。
- Android `TrackingService.onDestroy()` 的资源撤销、Ingress 停止、Executor drain、SQLite 延后关闭和 NetworkCallback 注销链仍需并发销毁测试及真实 Framework/OEM 验证。
- **Python 三服务最新状态：** chat.py、rescue2.py、server2.py 已在隔离分支接入统一 Coordinator，并通过真实子进程 CI；见 GOV-2026-12-07-021 与专项计划 §0.40.27。该结果不覆盖活动 HTTP handler 的全部 drain、第二次 SIGTERM、SQLite 长锁或 systemd 10 秒现场预算。
- **Android marker 最新状态：** markPeerRouteRegistryAdmitted() 第二 SQLite transaction 的真实 writer-lock / revoke 并发已在隔离分支通过，见 GOV-2026-12-07-022 与专项计划 §0.40.28；compatibility cache/WINDOW deadline 动态联合验证仍开放。
- **Android Store closer 边界：** daemon closer 按序等待 Executor；awaitTermination 没有总超时，被中断后继续等待。长期阻塞任务可能使 closer/Store 长期保留；不能以超时强制关闭 SQLite，须先建立 DB 使用者退出屏障。
- Stage 0 仍 `IN_PROGRESS / DRAFT / NOT EXIT`；Python 三服务子项通过不等于 Android destroy 并发验证通过，也不等于 Stage 0 Exit。
- 后续状态更新见 GOV-2026-12-07-021 / GOV-2026-12-07-022：Python 三服务停服与 Android marker commit-vs-revoke 子项已在隔离分支通过 CI；均不代表 Android destroy 并发、真实 systemd 10 秒预算或 Stage 0 整体完成。
- **2026-12-08 Python Baseline Harness 更新（GOV-2026-12-08-005）：** 三服务 P0-1～P0-5 现由同一真实 UDP/SQLite 测试矩阵分别运行精确生产源码快照与隔离 Candidate；生产 Baseline HEAD `1570d632f6be86a7895ad95b401b49706b90c13e`，隔离代码 SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6`，Run [47982911095](https://github.com/shua00/rebackmyphone3test/actions/runs/47982911095)。最终提交已修正 P0-4 用例的生产 Baseline 源码根目录，并精确命名 P0-5 发布窗口测试；详见事件 GOV-005、专项计划 §0.40.34 和隔离仓库 `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` §14。结果仅为固定源码快照 loopback 验证，不是物理 LAN/设备验收。
- 最新事件：[GOV-2026-12-07-022](GOVERNANCE_EVENTS/2026-12.md)；Python shutdown 见 [TS-NET-01 §0.40.27](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md)，Android marker commit-vs-revoke 见 §0.40.28。

- TS-NET-01 Android Outbox target 状态门禁缺陷与隔离回归：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-001`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.34。

- TS-NET-01 Android Fragment / ACK Context 传播静态审计：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-002`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.35。

- TS-NET-01 Outbox target 状态写入/读取完整性复核：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-003`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.36。

- TS-NET-01 Android 已入队 Fragment / Final Chat ACK 跨 Listener revoke 动态确认：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-004`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.37。

- TS-NET-01 ACK ingress 动态复现的正向/认证负向对照：见 [2026-12-06 事件 GOV-2026-12-06-004](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.37.1。

- TS-NET-01 ACK ingress 动态矩阵（revoke/rebind、current-context 正向、错误 HMAC、错误 endpoint）：见 [2026-12-06 事件 GOV-2026-12-06-004](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.37–§0.37.2。

- TS-NET-01 ACK ingress revoke/rebind 缺陷及隔离 Receipt 修复：[2026-12-06 事件 GOV-2026-12-06-005](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.37–§0.38；最终隔离 CI Run [47612142323](https://github.com/shua00/rebackmyphone3test/actions/runs/47612142323) 8/8 Jobs success。**生产代码未修改。**

- TS-NET-01集中修复采用五批次 A生命周期/资源所有权、B Ingress/身份可信度、C消息持久化/投递状态、D Listener/Readiness、E跨端集成/资源治理；阶段0审计只完整建档一次，修复阶段按差异和定点证据推进。详见专项计划 §0.39、事件 GOV-2026-12-06-006。当前阶段0继续进行，生产运行时代码只读。

- TS-NET-01 Python 停服与 Dispatcher 审计：专项计划 §0.40，治理事件 GOV-2026-12-06-007。已动态确认 Dispatcher close-vs-submit 与 close timeout 边界；三服务真实信号退出和 systemd unit 仍待验证。

- TS-NET-01 Python 三服务入口/退出路径增量审计（2026-12-06 历史快照）：当时记录 chat/rescue2/server2 的退出清理缺口，并计划建立 subprocess SIGINT/SIGTERM harness。后续隔离分支已完成 shutdown 接入与子进程验收；当前状态以测试仓库 Python shutdown 审计报告及证据登记册为准，不能继续引用本条作为未实施结论。


- TS-NET-01 Python command feedback / Outbox reconciliation 风险及隔离回归：事件 [GOV-2026-12-06-008](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.2。生产 `server2.py` 存在候选反馈未按持久化回读状态筛选的静态风险；隔离分支已修正并通过 Run [47668543276](https://github.com/shua00/rebackmyphone3test/actions/runs/47668543276)。**生产运行时代码未修改，隔离修复尚未回灌。** Python 三服务存储恢复有增量证据，Android 命令中断窗口、资源预算和跨端 E2E 仍待完成。


- TS-NET-01 Android HTTP command interruption/restart：补充见 [GOV-2026-12-06-008](GOVERNANCE_EVENTS/2026-12.md) 与专项计划 §0.40.3。隔离 Robolectric 验证非 chat executing→uncertain 禁止重放、chat_msg stable-ID fallback 可安全重新进入 Inbox dispatch；Run [47669833785](https://github.com/shua00/rebackmyphone3test/actions/runs/47669833785) Android unit tests/APK build 成功。**开放风险：** command_feedback 的 SharedPreferences commit 失败不会阻止 dispatch，副作用执行中崩溃窗口尚未故障注入验证；阶段0第1批仍开放。


- TS-NET-01 Android executing feedback commit failure 故障注入与隔离 fail-closed 修复：见 [GOV-2026-12-06-008](GOVERNANCE_EVENTS/2026-12.md) 和专项计划 §0.40.4。旧逻辑重复副作用窗口已动态复现；隔离修复要求 executing marker 持久化成功后才启动非 chat dispatch。回归 SHA `776451d842ed13c1f4b1181ed31e3e314a1a70d4` 的 CI Run [47671484636](https://github.com/shua00/rebackmyphone3test/actions/runs/47671484636) 第2次尝试 8/8 Jobs success，Android unit tests/Debug APK/Slim Release 构建成功。首次 Windows Rescue2 Job 异常后定向重跑成功，首次失败原因未能判明。**仅隔离验证，生产运行时代码未修改、修复未回灌；阶段0第1批仍开放。**


- TS-NET-01 Python HTTP command feedback / Outbox 跨进程重启恢复补充：事件 [GOV-2026-12-07-001](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.5。隔离测试覆盖 accepted feedback 先于 Outbox row 落盘后重启重对账，以及 terminal failed 跨重启阻止迟到 succeeded 错误 ACK；Run [47710217105](https://github.com/shua00/rebackmyphone3test/actions/runs/47710217105) success，Python 639 tests / 1 skipped。**仅隔离测试，生产运行时代码未修改；阶段0第1批仍开放。**


- TS-NET-01 Android API 21/22 LAN 路径兼容门禁：事件 [GOV-2026-12-07-002](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.6。隔离提交 `f3e5d5e8ac08563203ad056e22332253db52b9c5` 的 Robolectric API 21/22 两条用例在 Run [47710592177](https://github.com/shua00/rebackmyphone3test/actions/runs/47710592177) 中实际执行并通过，Android unit tests/Debug APK 构建及 artifact 上传成功。**仅验证旧 API 分支门禁，不等于真机网络栈/OEM验证；生产运行时代码未修改。** 阶段0第2批仍开放，阶段0不关闭。


- TS-NET-01 API 23+ NetworkCallback/无互联网 Wi-Fi 覆盖差距：补充见 [GOV-2026-12-07-002](GOVERNANCE_EVENTS/2026-12.md) 与专项计划 §0.40.7。源码配置具备独立 Wi-Fi transport observer（不要求 INTERNET）和默认网络 observer；当前测试主要固定 SDK 34，API 23/24/25 及回调事件序列未覆盖。属于验证缺口，不是已复现生产故障；真机无互联网 Wi-Fi、VPN/蜂窝并存与热点事件仍待验证。


- TS-NET-01 Android API 23/24/25 LAN 路径门槛测试：补充见 [GOV-2026-12-07-002](GOVERNANCE_EVENTS/2026-12.md) 与专项计划 §0.40.8。隔离测试类纳入成功的 Android `testDebugUnitTest` 任务，Run [47715936027](https://github.com/shua00/rebackmyphone3test/actions/runs/47715936027) success，Debug APK artifact 上传成功；日志未逐项打印用例名称，按任务级证据记录。**仅 Robolectric API 门槛测试，不等于真机/OEM 网络行为验证；生产运行时代码未修改。** NetworkCallback 注册/注销及事件入口测试仍待补齐，阶段0继续开放。


- TS-NET-01 Android API 23/24/25 NetworkCallback 生命周期测试收口：事件 [GOV-2026-12-07-003](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.9。隔离测试在 Robolectric SDK 23/24/25 覆盖默认网络与 Wi-Fi observer 注册持有、应用 callback 四类入口直接调用、Service destroy 注销；最终 Run [47725934192](https://github.com/shua00/rebackmyphone3test/actions/runs/47725934192) 精确 SHA 匹配且整体 success，Android 511 tests、Debug APK、Slim Release APK 构建及 artifact 上传成功。**仅应用层/Robolectric 任务级证据，非真实 Android framework 事件投递或 OEM 真机验证；生产运行时代码未修改。** 无互联网 Wi-Fi/蜂窝并存、VPN/热点事件、注册失败回滚、回调并发及真机矩阵仍待验证；阶段0继续开放。



- TS-NET-01 Android NetworkCallback 成对注册失败回滚验证：事件 [GOV-2026-12-07-004](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.10。隔离 Robolectric SDK 23/24 通过默认 observer 失败与 Wi-Fi observer 失败回滚测试；Run [47731347729](https://github.com/shua00/rebackmyphone3test/actions/runs/47731347729) 精确 SHA 匹配且整体 success，Android unit test、Debug APK、Slim Release APK 构建及 artifact 上传成功。**仅应用层自定义 Shadow 故障注入，不等于真实 Android framework/OEM 注册失败验证；生产运行时代码未修改。** API25 单独失败注入、真机网络矩阵仍待完成，阶段0继续开放。


- TS-NET-01 API25 NetworkCallback 注销失败回滚残留风险：事件 [GOV-2026-12-07-005](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.11。隔离 Robolectric SDK23/24/25 注册失败回滚任务通过；SDK25 组合故障测试暴露注销异常后服务字段被清空、system-side Shadow 仍残留 callback 的句柄遗失风险。Run [47734868610](https://github.com/shua00/rebackmyphone3test/actions/runs/47734868610) 精确 SHA 匹配且整体 success。**生产运行时代码未修复；这是开放风险，真实 Android/OEM 注销失败行为未验证。**


- TS-NET-01 Android NetworkCallback 注销失败句柄保留与隔离重试修复：事件 [GOV-2026-12-07-006](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.12。隔离分支新增成对注册状态、安全注销与重试前清理；注销失败保留句柄、清理失败阻止重复注册。最终 SHA `e4f0328db40c53975e8f466f91f13325da18fb38` 的 Run [47737670315](https://github.com/shua00/rebackmyphone3test/actions/runs/47737670315) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及Python/模拟器任务通过。**生产运行时代码未修改、隔离修复未回灌。** Service destroy 时持续注销失败仍无 Service-owned 后续重试，真实 framework/OEM 行为及真机影响未验证；阶段0继续开放。


- TS-NET-01 Service 销毁后的进程级 NetworkCallback 接管：事件 [GOV-2026-12-07-007](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.13。隔离分支将两个 callback 改为 static/WeakReference，onDestroy() 失败句柄转交进程 owner，复用主 Looper Handler 做 1s/5s/30s/120s/600s 有界重试；新 Service 注册前先清理，失败则阻止叠加 observer。最终 SHA 0b9867e5705ca4c515554f6da06a62abefdd4564 的 Run [47746988524](https://github.com/shua00/rebackmyphone3test/actions/runs/47746988524) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及Python/模拟器任务通过。**生产运行时代码未修改、隔离修复未回灌。** 永久注销失败、真机 framework/OEM 行为及资源影响未验证；阶段0继续开放。


- TS-NET-01 Android Wi-Fi / VPN transport admission 与默认网络诊断分类：事件 [GOV-2026-12-07-008](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.14。源码确认无 INTERNET capability 的 Wi-Fi 仍可进入 LAN PathSet，VPN transport（包括 VPN+Wi-Fi 组合）被 LAN predicate 排除；发现默认网络快照原先可能将 VPN+Wi-Fi 混合能力标成 WIFI，隔离分支改为 VPN 优先。最终 SHA d0530f52a95744f5b52fda3b1fb28025be0e8b12 的 Run [47752175749](https://github.com/shua00/rebackmyphone3test/actions/runs/47752175749) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及artifact上传成功。**测试为 Robolectric 应用层布尔 transport predicate/helper，不等于真实 NetworkCapabilities 或 Android 网络事件验证；生产运行时代码未修改、隔离修正未回灌。** VPN underlay、split tunnel、无互联网 Wi-Fi、STA/AP热点广播及OEM接口仍待真机验证；阶段0继续开放。


- TS-NET-01 STA/AP 热点事件与 PathSet 收敛：事件 [GOV-2026-12-07-009](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.15。隔离分支修复 hotspot-path-refresh 未进入 coalesced maintenance allowlist 的问题，突发事件最多形成一次排队刷新及一次新快照 rerun；新增 SDK23/25/33 Receiver 应用层测试和 STA/AP PathSet 出现、消失、STA 切换测试。最终 SHA 2b0c78996de6cf1bf492bcf1b2b7fafefe4e8083 的 Run [47755582691](https://github.com/shua00/rebackmyphone3test/actions/runs/47755582691) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及跨平台 Python/模拟器任务通过。**Receiver 测试直接调用 onReceive，不等于 OEM 广播实际投递；PathSet 测试不等于真实接口枚举；生产运行时代码未修改、隔离修复未回灌。** 真机 STA/AP、热点广播、UDP/Listener 收敛仍待验证。


- TS-NET-01 本地网卡枚举完整性与 AP 候选误判审计：事件 [GOV-2026-12-07-010](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.16。只读对照生产/隔离源码发现：单接口 `NetworkInterface.isUp()` 异常会被静默跳过，可能把不完整枚举当成 AP 消失；本地私网接口候选未充分区分 Ethernet/bridge/虚拟/OEM 接口，多候选时 PathSet fail-closed。现有测试未直接覆盖系统 ConnectivityManager 与 NetworkInterface 枚举。**本批无运行时代码修改、无新 CI；仅记录静态风险，尚未真机复现。** 下一批在隔离分支抽取可注入枚举边界并补齐异常/混合接口测试；生产代码保持只读，阶段0继续开放。

- TS-NET-01 本地网卡枚举不完整快照 fail-closed 隔离修复：事件 [GOV-2026-12-07-011](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.17。隔离分支通过可注入 InterfaceSnapshotSource 将逐接口状态检查异常、null/身份缺失快照视为不完整并向上失败；新增 LanNetworkInterfaceEnumerationTest。最终 SHA `e1ba927f6f7995404720be7322caf5189c00aa74` 的 Run [47762450842](https://github.com/shua00/rebackmyphone3test/actions/runs/47762450842) 精确匹配且 8/8 Jobs success，Android unit-test、Debug APK、Slim Release APK及artifact上传成功。**生产运行时代码未修改、隔离修复未回灌；R1 生产风险未关闭，R2（Ethernet/bridge/虚拟/OEM候选身份过宽）仍开放，真机矩阵未完成；阶段0继续进行。**

- TS-NET-01 AP 候选身份精确性审计：事件 [GOV-2026-12-07-012](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.18。静态审计确认唯一 Ethernet/bridge/虚拟私网接口可能通过现有 local-interface candidate 准入；多个候选还可能阻止整个 PathSet（包括 STA）发布。项目 API21+ 兼容范围内尚无已证实的普通应用跨 OEM 通用 AP interfaceName 公共来源；不采用接口名猜测或隐藏 API extras。**本批只读审计，未修改运行时代码；R2 仍开放，R1 未移植生产，真机矩阵未完成，阶段0继续。**

- TS-NET-01 R2a：排除 ConnectivityManager 已表示的非 Wi-Fi 接口候选：事件 [GOV-2026-12-07-013](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.19。隔离分支最终 SHA `c6c53cc13010e27e335033066efacaad1701b057` 的 Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856) 精确匹配且 8/8 Jobs success；Android unit-test、Debug/Slim Release APK、artifact上传成功。该修正仅排除 ConnectivityManager 已表示的非纯 Wi-Fi 网络接口；未表示的 bridge/虚拟/OEM接口仍可能误准入，R2 仍开放。生产运行时代码未修改，真机矩阵未完成，阶段0继续。


- **GOV-2026-12-08-001：** WINDOW recipient deadline / Store transaction gate 动态验证。隔离 SHA `72f4c66e7e14496a5b66cedfb9fec1dcf25bd4a1` 的 Run [47916893507](https://github.com/shua00/rebackmyphone3test/actions/runs/47916893507) 8/8 Jobs success；Android testDebugUnitTest、Debug/Release APK、Python 650 tests / 1 skipped、双平台模拟器和 Rescue2 参考模型通过。只证明真实 Store transaction 在 deadline 过期后不新增 recipient、不延长 deadline；不等于完整 compatibility cache/UDP handler 端到端竞态。生产 runtime 未修改；Stage 0 继续 IN_PROGRESS / DRAFT / NOT EXIT。

- GOV-2026-12-08-002：Fragment continuation 在 Store 读取完成、最终 Path read gate 等待期间撤销 Owner/Lease 的动态验证。隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2，Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174) 8/8 Jobs success；Android unit tests、Debug/Release APK、Python、双平台模拟器/Rescue2参考模型、Windows Socket Binding 通过。测试真实旧 Socket 在 revoke 后仍打开，但 UDP receiver 收到 0 个 Fragment 数据报；外层 HMAC packet decode 由既有 ingress 测试覆盖。生产运行时代码未修改；该子项 ISOLATED_VERIFIED，TS-NET-01 与 Stage 0 仍 OPEN / NOT EXIT。


- **GOV-2026-12-08-003：** ACK Receipt 的消息级持久化与旧 Listener 发送权分离。真实生产 packet handler 收到 HMAC Fragment ACK 与 chat.ack，旧 Owner/Lease revoke 后 ACK worker 仍可完成两类消息级持久化，但旧 CountingDatagramSocket.sendCalls=0；同路径替代 Listener 正向控制成功。证据包含在隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2 的 Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174) 8/8 Jobs success。生产 runtime 未修改；Stage 0 仍 OPEN / NOT EXIT。


## P4-10 文档审计状态：LAN P2P TODO 分组映射（2026-12-08）

- 已新增 `docs/LAN_P2P_TODO_AUDIT_MAP.md`，以生产 `LAN_P2P_TODO.md` 为权威审计对象，建立二级主分组/下级标题层级、checkbox 计数及 A-E 文本初判分类。
- 当前结构口径为 65 个二级主分组、20 个下级标题节点（共 85 个标题节点）；574 项 checkbox 中 335 已勾选、239 未勾选。P4-09 曾记录的 74/65 标题分组数已在 P4-10 更正，checkbox 数量不变。
- A-E 分类只是标题/文本初判，不是逐项源码审计结论。全部分组仍缺少逐项生产源码 Blob、隔离 Candidate SHA/CI、真机/端到端证据绑定；不得据此更改 checkbox 或授权 backlog 实施。
- P4-10 仅修改 Markdown；生产运行时代码、测试代码、协议、数据库结构、依赖和 workflow 未修改。
- Stage 0 状态保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。Stage 0 Exit 后必须先完成 Framework Design Freeze。


## P4-11：P0 TODO 分组与 Python Listener 服务级证据（2026-12-08）

- 对 `LAN_P2P_TODO_AUDIT_MAP.md` 的 P0 主分组做条目语义人工复核，纠正分组 1、7、12 的标题关键词误分类；当前 A/B/C/D/E 主分组数为 12/44/3/3/3。
- Python Listener P0 Harness 的隔离 Candidate 为 `07aadce80e2657de1951daeb0d9ff54adaff57b6`，Run `47982911095` 的 head_sha 与 Candidate 精确一致（7 Jobs success、Android Build skipped；Python 652 tests / 1 skipped）。
- 固定生产 Baseline `1570d632f6be86a7895ad95b401b49706b90c13e` 中五个 Python 文件的 fixture/Baseline/当前生产 Blob 全部一致；因此 P0-1/1b/1c/2/3/4/5 复现对当前生产 Python 源码具有直接关联，但没有证明修复已实施。
- P0 Harness 只覆盖真实子进程、UDP loopback、SQLite 等服务级场景；不覆盖 #1035 双 Android 物理 LAN、STA/AP 热点、Android OEM 或 Armbian systemd。
- 本轮只更新 Markdown。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；生产运行时代码、测试代码、协议、schema、依赖和 workflow 保持未修改。


### P4-11 补充：Android P0-A 组件代码与自动化证据

- 分组 2 已补充 TrackingService、LanAdaptiveRouteSelector、LanChatPathRegistry、LanChatListenerRuntime、LanPathLifecycle、LanPathGenerationRegistry、LanPathResourceOwner、LanDispatchGate 的当前 Blob 身份及相关单测文件。
- 当前代码可证明单 Listener 快路径和多 Listener bounded fallback selector；TrackingService fallback 由主发送异常 catch 触发。尚未找到 ACK timeout 直接调用该 fallback 的证据，不能把该 TODO 项整体视为完成。
- Run 47125149014 head 660d8ee554072b61138f6bc9e2bbd3a9a85a2488，8/8 Jobs success，Android build success；此 SHA 到当前生产 HEAD 的 compare 仅 docs 变化。
- 真实普通路由器多设备 Android/Python 快路径、跨平台统一状态语义、Rescue2/Server2 P0-C 仍未验收。


### P4-11 补充：#1035 普通 LAN 回归基线

- #1035 的 Push Run 45754370135 为成功的 CI/build 证据，不是现场双手机测试。历史双 Android 对讲成功只作为旧版行为基线。
- 当前 V2 与 #1035 的 endpoint fallback 差异已在 TODO 审计映射中记录；受限单 Listener fallback 要求有效认证租约、Service/Listener/Path Generation、唯一 Listener 和当前 subnet 全部匹配。
- 当前相关代码/测试由 Run 47125149014（8/8 success，Android build success）覆盖；此后至当前生产 HEAD 仅 docs 变化。
- 真实双 Android 普通 LAN 双向发现、消息/ACK 闭环仍未重新验收；分组 1 继续 0/6。


## P4-12：分组 7/12 产品验收证据边界（2026-12-08）

- 分组 7 当前 9/10 的代码/组件勾选不能代表产品闭环完成。配对握手、Host/Initiator 与 loopback 控制通道有 Java 自动化覆盖，但当前版本双 Android 真实 LAN 配对、双端 SAS、凭据提交/拒绝/取消、消息/文件及网络恢复闭环尚无可绑定的完整真机报告。
- 分组 12 当前 1/8。Python 三目标固定收件人账本测试、三节点确定性仿真、Android-Python golden vectors/socketpair 分别提供账本、模型和协议字节层证据；均不能替代三台真实 Android 或 Android APK↔Python 服务的真实 LAN 双向联测。
- LAN_P2P_REAL_DEVICE_ACCEPTANCE_PLAN.md 仍为待执行；仿真文档明确不模拟 Android 网络栈、OEM STA/AP 和真实路由器行为。
- 本轮只进行证据审计和文档记录，不修改生产运行时代码、测试代码、协议、schema、依赖、workflow 或 TODO checkbox。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。

## P4-12 补充：P0-B/P0-C Python 与 Rescue2/Server2 实现边界

- Python IPv4 interface enumeration、peer-wide endpoint/active lease 与 nonce challenge 已存在，但尚未形成 Android path-scoped RouteBinding/Path Generation 的跨平台等价契约；network_scope 当前写入也未提供独立 Path Identity/Generation。
- Rescue2/Server2 的 v2 LAN chat discovery/ACK、Server2 HTTP pending command queue/TTL/feedback 是既有局部能力。它们不证明普通管理命令的同 commandId UDP/HTTP/session 回退、统一状态账本、热点 NAT 主动出站会话或双向文件互传闭环。
- Rescue2 旧管理命令 UDP send 与 v2 chat 的 socket/协议/账本不同；Server2 chat_msg fallback 的共享 message_id 也不能外推为一般 command routing。
- 当前判断：P0-B 设计原则已有、跨平台实现语义未对齐；P0-C 局部能力已有、统一业务路由与真机闭环未验证。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。

## P4-13：测试仓库隔离候选差异与复用边界（2026-12-08）

- 测试仓库已存在 Python ProcessShutdownCoordinator、chat.py/rescue2.py/server2.py 进程级 shutdown 接入，以及真实子进程/Socket/Worker 释放测试；相关隔离提交分别通过增量 CI。生产分支对应源文件 Blob 不同，尚未同步。
- Android 隔离分支存在额外的 non-Wi-Fi transport candidate 排除策略和 matrix tests；较早版本 APK 构建成功，但最终排除策略精炼提交的 Build APK 失败，不能直接复用或合并。
- 上述候选属于进程生命周期治理和 Android transport 分类，不等于 P0-B 跨平台 path state/lease/decision 契约，也不等于 P0-C UDP/HTTP/session 统一命令路由与热点/文件真机闭环。
- 当前测试分支的 Python peer 表仍以 receiver_scope+peer_id 为主键，network_paths 模块 Blob 与生产相同；未发现 Peer×Path Identity/Generation schema/状态机候选。
- 生产 runtime、tests、protocol、schema、dependencies 保持只读；不改 TODO checkbox。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


## P4-14：Python 三服务 shutdown 隔离候选完整性审查（2026-12-08）

- 测试候选代码身份与 CI：shutdown 接入 SHA `2757688ad3d52df55fa912f688c0a8756cbab69d` / Run `47801533284` attempt 2 success；后续 Python Harness SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6` / Run `47982911095` success。后续 Run 的 Android Build skipped；不表述为 APK 构建通过。
- 复核发现 Rescue2 SIGTERM handler 覆盖 Event-only handler 并抛出 KeyboardInterrupt，第二次 SIGTERM 可中断清理；chat/Rescue2 活动 HTTP handler、Recovery Worker 的 SIGTERM 并发、Server2 health/UDP bind 失败/SQLite 长锁、Listener rebind 与排队任务所有权交接仍缺测试。
- Dispatcher drain 超时只报告、不强杀 handler；STOPPED 不代表所有 Worker 已退出。Server2 活动 Socket 关闭测试只覆盖 socket recv 阻塞，不代表任意业务 I/O 可在 7.5 秒预算内完成。
- 本轮只更新生产治理 Markdown。生产 runtime/tests/protocol/schema/dependencies/workflow 与隔离候选均未修改；候选未获生产同步授权。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## P4-15：Python 三服务服务级 shutdown 故障注入与隔离修正（2026-12-08）

- 测试仓库隔离分支 `test/ts-net-01-p0-ingress-lease-20261205` 最终 HEAD：`0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`；生产分支基准 HEAD：`4824334e8a80edef7f869ffce1c1dcd62c64a417`。测试分支相对 P4-14 基准仅修改 3 个 Python runtime 文件和 3 个测试文件；生产对应源码 Blob 仍不同，未同步。
- 关键候选修正：
  - Rescue2 SIGTERM 菜单中断改为 one-shot：第一次 SIGTERM 可中断阻塞 input；后续 SIGTERM 只保留关闭请求，不再二次抛出 KeyboardInterrupt。
  - Rescue2 ThreadingHTTPServer 关闭时等待活动请求线程完成（daemon_threads=false / block_on_close=true），避免日志上传/报告 handler 作为 daemon 线程被静默遗弃。
  - chat.py、rescue2.py、server2.py 将 join 后仍存活的 Worker/连接反映到 shutdown report 的 timed_out/errors；Server2 对线程、HTTP executor、活动连接和剩余 Future 做统一检查。
- 新增服务级回归覆盖：Rescue2 双 SIGTERM 在 Dispatcher drain 中发生；chat 活动 HTTP handler + 真实 Recovery Worker 的 SIGTERM；Rescue2 活动 HTTP handler + 真实 Recovery Worker 的 SIGTERM；Server2 health/UDP bind 冲突下关闭；Server2 SQLite schema writer lock 下仍存活的 UDP startup worker 必须被报告为 timed_out；Dispatcher drain timeout 后仍撤销发送并关闭真实 UDP Socket，报告保留 timeout 结果。
- 最终 CI：Run [`48027387023`](https://github.com/shua00/rebackmyphone3test/actions/runs/48027387023)，head SHA 精确匹配 `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`，整体 success；Python 659 tests / 1 skipped，Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 reference model 均成功；Android Build 按路径过滤 skipped（不是 APK 构建成功）。
- 故障注入红绿证据：双 SIGTERM 在旧 handler 下复现子进程退出码 -2，one-shot handler 修正后通过；Rescue2 active HTTP handler 在 daemon 线程配置下于 server_close 后仍被遗弃，改为非 daemon + block_on_close 后通过；SQLite writer lock 场景曾显示 UDP Worker 存活但 report timed_out=false，加入资源存活聚合后通过。上述缺陷均只在隔离分支修正。
- 当前仍未验收：Listener rebind 时旧 Socket 与已排队 Dispatcher 任务的代际/所有权交接；Armbian systemd 实际 SIGTERM/StopTimeout 与部署日志；长时间不结束的 chat/Rescue2 HTTP handler 是否有可接受的硬上界。Rescue2 block_on_close 会等待活动请求结束，但本批没有证明任意客户端永不结束时仍满足固定总停止预算。SQLite lock 测试证明 report 能诚实标记 timed_out，不代表被阻塞 Worker 可被强制终止。
- 生产 chat.py/rescue2.py/server2.py Blob 仍分别为 `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c`、`80817b4dfb5b5e39d197c0d627440f62950abaab`、`72b4709d5a78583af022e0e034a161dc44978d91`；测试候选 Blob 与之不同。候选仅为 `ISOLATED_VERIFIED`，未获生产同步授权。
- 本批没有修改生产 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox；Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`，不构成 TS-NET-01 Exit 或 Framework Design Freeze。


## P4-16：生产与测试仓库全量文档文件树盘点（2026-12-08）

- 新增 [DOCUMENT_INVENTORY_2026-12-08.md](DOCUMENT_INVENTORY_2026-12-08.md)，保存两仓库实时文档路径、Blob SHA、字节数、同名差异和独有文件。
- 快照 HEAD：生产 `b68b4ab9e2e1123b770cb770c9f83af07992206b`；测试 `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`。
- Markdown 计数：生产 58（`docs/` 57 + 根目录 1）；测试 54（`docs/` 53 + 根目录 1）。同名路径 51，其中同 Blob 42、Blob 不同 9；仅生产 7、仅测试 3。另有 3 份根目录 TXT 文档型文件两边同 Blob；requirements TXT 不计入文档数。
- 生产根目录 `RESCUE2_RDS1_REFERENCE_MODEL.md` 与 `docs/RESCUE2_RDS1_REFERENCE_MODEL.md` 同 Blob，列为重复入口候选；未删除。
- 文件树完整（Git tree `truncated=false`）。本批仅做文件身份盘点；不推断文档用途、不自动覆盖同名差异、不修改测试仓库或 TODO checkbox。
- 下一批 P4-17 对 112 份 Markdown 及 3 份文档型 TXT 逐份核验用途、权威性、状态日期、适用仓库、引用和历史快照；P4-18 才据此整理统一目录。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## P4-17：双仓库专题文档内容审计与全分支盘点（2026-12-08）

- P4-17 文档/分支审计比较基准：生产 feature/lan-p2p-v2-only SHA 7f429fa3cd3fb8f6cc1a4823854528fe5657fc86；测试隔离分支 test/ts-net-01-p0-ingress-lease-20261205 SHA b249b99b2ebd41f4360117477e6614497500f333。随后生产分支仅追加本批治理 Markdown 记录；这些 SHA 是审计基准，不是本条记录提交后的当前 HEAD。恢复时必须重新查询实时 HEAD。
- P4-17 已完成 20 份同名不同 Blob 文档/文本文件的职责与历史边界分类，并分类 9 份生产独有、3 份测试独有文档；不采用整文件镜像覆盖策略。
- 两分支文档树：生产 60 Markdown + 5 TXT；测试 54 Markdown + 5 TXT；共同文档路径 56（同 Blob 36、不同 Blob 20），仅生产 9、仅测试 3。最新明细见 DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md。
- 已核验双仓库全部分支：生产 7、测试 20，共 27 个；27 个 Git Tree 均未截断。分支登记册记录的分支数量 7/20 仍正确；HEAD、compare、PR/Push CI 快照已更新到 REPOSITORY_BRANCH_REGISTER.md §7。
- P4-17 仍未完成：两份 README 的 68/62 个相对链接目标均已核实存在，测试 README 已含 TEST_EVIDENCE_REGISTER、TS_DB_06 与 Python shutdown 报告入口；但所有专题文档内部相对链接/锚点扫描、目录入口覆盖检查及 P4-18 有限免责声明/目录同步仍待完成。P4-18、P4-19 尚未完成，不能宣布文档治理结束。
- 本批只更新生产治理 Markdown；未修改测试仓库、运行时代码、测试代码、协议、数据库 schema、依赖、workflow 或任何 TODO checkbox。文档提交没有匹配的 Push Run 时必须记录为“未触发/未找到”，不得称 CI 通过。
- Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT；Stage 0 Exit 后先完成 Framework Design Freeze。


## P4-18：双仓库统一文档目录与有限免责声明同步（2026-12-08）

- 已新增 DOCUMENT_CATALOG_P4-18.md，按文档名称、用途、仓库范围和权威边界整理双仓库文档，并列出根目录历史文档与依赖清单的区别。
- 生产 README 已链接统一目录和 P4-17 实时文档清单；测试 README 已链接生产统一目录和 P4-17 清单，原有测试专属证据入口保持。
- 测试仓库已按 P4-17 审计结论补充有限历史/安全免责声明，并修正 Simulator Cross-Platform Run Guide 重复章节编号；没有整文件镜像覆盖。
- 目录链接验证：统一目录 68 个链接、生产 README 73 个链接、测试 README 65 个链接均无缺失目标。外部网站可用性和全部专题文档内部锚点仍待 P4-19。
- P4-18 目录与有限免责声明整理完成；P4-19 双仓库最终验收尚未完成，不宣布文档治理整体结束。所有变更仅为 Markdown/TXT；未修改 runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。docs-only commits 没有匹配 Push Run，不表述为 CI 通过。
- Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT；Stage 0 Exit 后先完成 Framework Design Freeze。


## P4-19：双仓库最终验收（进行中，2026-12-08）

- 已扫描生产 61 份 Markdown、测试 54 份 Markdown，以及两边各 3 份文档型 TXT 的相对 Markdown 链接路径；唯一发现的 3 个根目录 RDS1 副本路径问题已在生产/测试两边修复，复查各 37 个链接无缺失。
- 本地锚点扫描发现并修正生产 README 指向工程方法归档第 41 节的日期后缀缺失；其余本地锚点扫描未发现其他引用。
- P4-18 后文档路径比较：共同路径 56（同 Blob 41、不同 Blob 15），仅生产 10、仅测试 3；全仓库共同路径 302（同 Blob 266、不同 Blob 36）。
- 外部 GitHub 引用核验：生产高引用文档 148 个唯一 GitHub URL 见 DOC-033；测试分支 15 份差异文档的 95 个唯一 URL 已在 DOC-051 全量分类核验（91 个 Actions Run：89 success/2 failure，均 completed；1 个 PR；3 个 blob）。DOC-048 的 30 个测试独有证据 Run、DOC-049 的 6 个上游仓库根入口和 DOC-050 的 20 个样本均保留各自范围，不重复相加。非 GitHub URL 抽取已覆盖生产 61 份 Markdown、测试 54 份 Markdown及两边各 3 份根目录 TXT；4 个 Android/AOSP 文档链接可访问，历史 endpoint dingwei.bai001.de5.net 仍标记 LEGACY_ENDPOINT / NOT_VERIFIED。
- 文档范围校准（DOC-064）：IPMsg 研究文件已合并并删除重复入口，生产/测试当前权威树分别为 65/58 份 Markdown/TXT；此前 DOC-062 的 66 份 URL 分组数据仍保留为历史批次，不得直接当作当前全集。必须重新按 65 份生产文档提取、跨组去重并核对 Actions Run 差集，再继续剩余命令/路径/日期状态终审。
- 命令/路径/安全/日期状态复核进度：DOC-052 已核验 ADB Cheat Sheet 的 18 个 TrackingService action 名称与源码映射，并将三节点仿真命令改为 build.yml 实际 runner；TrackingService exported=false 导致 ADB shell 启动兼容性仍 NOT DEVICE VERIFIED。DOC-054 校准 R-08 WINDOW 单策略并记录创建时 deadline 与当前实现的差距。DOC-056 将缺少原始 systemctl show/unit 内容的 10s stop timeout 记录降级为 NOT VERIFIED；DOC-057 已对 66 份 Markdown/TXT 做凭据模式扫描，未发现非占位字面凭据候选，但不等于完整 secret scanning。其余专题文档正文命令参数、手工路径、日期/状态一致性和最终接续入口仍待终审；P4-19 仍 OPEN。
- 最终 compare 边界复核（更新前实时快照）：生产基准 7f429fa → HEAD 88f3966061a87fe0cd74331cc32c1cfe6ad27066 为 ahead 45 / behind 0、8 个文档文件变化；测试基准 b249b99 → HEAD 0e652d5 为 ahead 12 / behind 0、12 个文档文件变化，全部为 Markdown/TXT。生产 PR #1 Open 且 head SHA 与更新前生产 HEAD 一致。生产 Push Run=0、Check Runs=0；docs-only 未触发 CI，不表述为 CI 通过。本次治理记录提交会推进生产 HEAD，恢复时重新查询。详细见 DOCUMENT_AUDIT_REGISTER.md DOC-032 至 DOC-036。
- Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT；Stage 0 Exit 后先完成 Framework Design Freeze。


- 历史恢复核验快照（2026-12-08，已由 DOC-055 更新）：此前生产 HEAD `7fb3d872681c16d110b055239b636edd8f37e987`、测试 HEAD `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c`；根目录 RDS1 副本三个 docs/ 相对链接在两个分支均已修复。最新分支名/HEAD、PR 和 CI 快照见 REPOSITORY_BRANCH_REGISTER.md §7.12。


- PR 实时快照补充：生产 PR #1 在 2026-12-08 核验时 head SHA `28561e9d8ff46c7eb33aa94072bbfa9149aca551` 与当时生产权威分支 HEAD 精确一致；该记录为审计快照，后续 docs-only 提交会同步推进分支和 PR head。详见 DOC-034。


- **P4-19 后的接续门禁（2026-12-08）：** 仅恢复 Python `chat.py` / `rescue2.py` / `server2.py` 真实 Listener 服务级 Harness 后续复现；不并行其他局部审计，不提前修复/设计，不修改生产运行时代码或测试。具体缺口与证据见 DOCUMENT_AUDIT_REGISTER.md DOC-038。

### P4-19 URL 核验补充（2026-12-08，DOC-051）

- 测试权威分支 15 份同名差异文档的 95 个唯一 GitHub URL 已完成分类核验：91 个 Actions Run（89 success / 2 failure，均 completed），1 个生产 PR #1（Open，head 与当前生产 HEAD 一致），3 个生产 blob 文件链接（均可读取）。DOC-050 的“其余 75 个 URL”按类型拆分校正为“其余 71 个 Actions Run”；95 个唯一 URL 中另有 4 个非 Run URL。
- 两个历史失败 Run 46545875291、46515256125 的失败均位于 Python communication services validation job；其余对应矩阵 job 成功、Android Build skipped。不得把历史 Run 统计等同于当前生产 HEAD CI。
- 这关闭的是该 15 份差异文档的 GitHub URL 目标核验，不代表全部专题正文命令、手工路径、日期/状态语义已终审。P4-19 仍 OPEN；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。
### P4-19 命令核验补充（2026-12-08，DOC-052）

- ADB Cheat Sheet 的 18 个 TrackingService action 名称均与当前源码处理分支匹配，但 TrackingService exported=false，ADB shell 启动能力未做设备验证；该表包含真实短信、历史清理、日志上传/清理、远程 URL 和运行时配置副作用，不能当作只读命令表。
- 三节点仿真文档命令已与 build.yml 统一为 run_unittest_report.py + unittest discovery 入口；CHANGELOG/Guide 继续作为有明确历史边界的文档，不作为当前部署配置。
- 其余命令/手工路径/日期状态一致性仍在终审，P4-19 不关闭；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。
### P4-19 分支快照补充（2026-12-08，DOC-053）

- Branch API 最新刷新仍为生产 7、测试 20，共 27 个分支；两个权威分支登记提交前 HEAD 分别为生产 804f795e737be34440b76c22919a9de4229388af、测试 9e0352f99b7a5d746bb2425e4376eccda85b406c。PR #1 Open，head 与生产登记前 HEAD 一致。
- 本轮只刷新分支名/HEAD；不把此前 Tree 完整性核验冒充为本轮重跑。两个权威 HEAD docs-only 均无 Push Run/Check Runs，不能称为 CI 通过。
### R-08 WINDOW 单策略决策校准（2026-12-08，DOC-054）

- 产品策略已确定为 WINDOW 单策略，不实现 FIRST_FLIGHT；窗口时长可配置，在消息创建时固定并持久化绝对 deadline；配置变化只影响新消息；窗口关闭只禁止新增 Peer，不停止已准入目标的 ACK、重试和恢复。默认时长候选 2/5/10 秒尚未定稿。
- 当前生产 Android/Python 仍固定 10 秒，并在首次实际发现发送时写入 deadline，尚未实现消息创建时的配置快照与绝对 deadline。该项是已记录的实现差距，不是已修复状态；当前优先级仍服从 P4-19 后的 Python Listener Harness 接续门禁。
### P4-19 当前快照与剩余验收边界（2026-12-08，DOC-055）

- Branch API 当前分支数仍为生产 7、测试 20，共 27。总控本次提交前生产权威 HEAD 为 043aaa4cbbf191ee10eb86252f61fd329634aa5f，测试权威 HEAD 为 d7462d73185231b90ac50ae5017c3a6f98df5501；生产 PR #1 Open，head 与提交前生产 HEAD 一致。
- 95 个测试差异文档 GitHub URL 已在 DOC-051 完成全量分类核验；ADB action/三节点命令入口已在 DOC-052 定点核验；R-08 WINDOW 决策与代码实现差距已在 DOC-054 记录。其余专题正文手工路径/命令、安全副作用、日期/状态一致性及最终接续入口仍待验收，P4-19 保持 OPEN。
- 两个权威 HEAD 的 docs-only 提交均无 Push Run、Check Runs=0；不能称为 CI 通过。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
### P4-19 安全与部署路径扫描补充（2026-12-08，DOC-056 / DOC-057）

- DOC-064 收缩前的 66 份 Markdown/TXT 文档凭据模式扫描未发现非占位字面凭据、PEM 私钥标记或常见 GitHub/AWS token 格式；这是当时文档文本模式扫描，不是当前 65 份范围的重跑，也不是完整 secret scanning。
- Armbian `/etc/systemd/system/devicefinder.service` 路径、root 下 `/usr/bin/python3 -u /root/server2.py` 进程和一次 stop/start 有历史设备证据；unit 文件内容及有效 TimeoutStopSec/KillSignal 等属性没有可追溯原始输出，历史 10 秒值为 NOT VERIFIED。
### P4-19 文档路径引用核验补充（2026-12-08，DOC-058）

- DOC-064 收缩前的生产分支 66 份 Markdown/TXT 仓库路径引用曾与 Git Tree/测试仓库目标逐项核对；这是收缩前历史结果，不代表当前 65 份文档范围已重新扫描。所有当时识别的生产内路径及明确标注的测试仓库/历史分支路径均存在。
- 这只关闭路径存在性，不代表所有命令的参数、权限、副作用或设备执行结果已验证；P4-19 仍 OPEN。

### P4-19 外链核验批次补充（DOC-059，2026-12-08）

- DOC-064 收缩前的生产权威分支 66 份 Markdown/TXT 曾分组读取并提取 URL；该批次是历史快照，不能代表当前 65 份文档范围。分组唯一 URL 数不能相加作为全仓库唯一数，组间全局去重仍未完成。
- 已新增核验一批历史 Actions Run 与 Android API / IPMSG 文件 / PR / 测试文档链接。历史失败 Run 保留并按失败 job 分类；具体 ID、数量、未验证 Googlesource 链接及内网/示例 URL 边界见 DOC-059。
- 本次审计前生产权威 HEAD 为 0bc1461570ef3ee9e3dd61dbb55cc772361a069d；本轮仅追加 Markdown。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


### P4-19 外链与 PR 状态复核补充（DOC-061，2026-12-08）

- DOC-064 收缩前生产 66 份 Markdown/TXT 的 URL 提取曾重新核对中文句读符号边界；当前 65 份范围仍需重提取。跨文档全局去重和可复算明细未完成，不报告未经计算的全局唯一数。
- 当前 PR 快照：生产 #1 Open、#2 Merged；测试 #1/#2/#4 Open、#3/#5 Closed 且未合并。四个跨仓库测试文档目标、六个上游参考仓库入口和四个 Android API/AOSP 文档链接本轮均已验证可访问。Google source 固定 commit 链接从此前 DOC-059 的 TOOL_UNAVAILABLE 更正为 VERIFIED_ACCESSIBLE；可访问性不代表平台 API/设备兼容性验证。
- 详见 DOCUMENT_AUDIT_REGISTER.md DOC-061。P4-19 仍 OPEN；剩余全局 URL 去重、Actions Run 完整核验、命令/路径/日期状态终审及接续入口验收未完成。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


### P4-19 当前 65 份文档 URL 全局归并与 Actions Run 核验（DOC-069，2026-12-08）

- 当前生产权威分支 `feature/lan-p2p-v2-only` HEAD `92f5a6d29b5e0e6f4d30c4c93142d4b40d6176da` 的未截断 Git Tree 中，65 份 Markdown/TXT 已 65/65 读取。
- 修正提取器后得到 509 次 URL 出现、460 个文档内唯一数之和、244 个跨文档归并候选全局唯一 URL（211 个 Actions Run URL、33 个其他 URL）。旧 DOC-068 的 537/394 为旧提取器口径，已被本快照替代。
- 211 个 Actions Run URL 全部在生产/测试仓库的 Actions Runs API 中找到。LAN P2P 进度文档中的 199 个唯一 11 位数字标识，正确分类为 181 个 Run ID（生产 175、测试 6）和 18 个 Artifact ID；181 个 Run ID 均存在。存在性不代表成功或与当前 HEAD 对应。
- 非 Actions URL 的逐项可访问性、锚点、内网/示例/模板地址用途、命令参数/权限副作用、日期/状态一致性和最终接续入口仍待终审；P4-19 保持 OPEN。
- Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；通过后先完成 Framework Design Freeze。测试仓库隔离分支清理继续后置。


### P4-19 非 Actions URL 分类与 PR 状态复核（DOC-070，2026-12-08）

- 33 个非 Actions URL 分类为 8 个环境/示例/模板/namespace 地址、4 个测试专题文档目标、8 个上游 GitHub URL（6 个上游仓库）、4 个 Android/AOSP 官方参考、2 个仓库根链接及 7 个 PR 链接。4 个测试文档目标、8 个上游 GitHub URL、2 个仓库根链接本轮重新访问成功；4 个 Android/AOSP 链接沿用 DOC-061 已核验结果。
- 内网/loopback、example.com、模板占位符和 XML namespace 不按公网网页判断失效；部署 API `dingwei.bai001.de5.net/api/report` 未主动请求，需按部署环境核验。
- 当前 PR：生产 #1 Open 且 head 对齐当前生产 HEAD，#2 Merged；测试 #1/#2/#4 Open，#3/#5 Closed 未合并。隔离 PR 关闭/未合并不构成生产验收。
- P4-19 仍 OPEN；命令参数/权限副作用、仓库内路径与锚点、日期/状态一致性和最终接续入口尚待终审。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## 3.2 P4-19 最新终审状态校准（2026-12-08）

- 当前生产权威 HEAD：42ee618623390fb1c16ea1f1f341d8eedfd13980；当前测试权威隔离 HEAD：b760394db83ca419047be05466fb829c3083eb38。生产/测试分支数分别 7/20。PR 状态及精确 head 见 DOCUMENT_AUDIT_REGISTER.md DOC-077 与 REPOSITORY_BRANCH_REGISTER.md §7.16。
- 当前生产文档树为 65 份 Markdown/TXT（60 Markdown + 5 TXT）。行内相对路径链接 259 个目标均存在（DOC-073）；URL 统计沿用 DOC-069 的 244 个全局唯一候选/211 个 Actions Run URL，DOC-074 已确认后续 3 份治理文档 URL 集合未变化。
- 全仓库 60 份 Markdown 的标题/fragment/reference-definition/HTML id 静态扫描见 DOC-076；未发现内部相对 fragment 引用或显式 HTML id。此项不等于完成所有 HTML href、reference-style 使用位置、手工路径与 GitHub 实际渲染 slug 验收。
- ADB Cheat Sheet 79 行命令的风险类别见 DOC-075；仍未完成全部命令对当前源码/Manifest/权限及恢复步骤的逐项映射。部署 endpoint 仍 LEGACY_ENDPOINT / NOT_VERIFIED。
- R-08 WINDOW 策略已定，但默认时长未定稿，创建时配置快照与绝对 deadline 尚未实现；不得将当前固定 10 秒实现表述为满足产品契约。
- P4-19 继续 OPEN；Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT。Stage 0 Exit 后先做 Framework Design Freeze；隔离成果回灌和分支清理均后置。

## 3.3 重点文档手工路径核验补充（2026-12-08）

- DOC-078 对 12 份重点治理文档完成 reference-style、HTML href/src 与手工路径候选静态检查；48 个唯一手工路径候选中的 7 个未命中生产 Tree 项均已归类为测试仓库/历史分支引用、.jsonl 扩展名误报或服务名称并列写法，没有确认的真实断链。
- 验收矩阵中服务名并列写法已统一明确为 rescue2.py、chat.py、server2.py 等实际脚本名；不改变验收标准。
- 其余文档的手工路径、命令参数及命令源映射仍待完成；P4-19 不关闭，Stage 0 未 Exit。

## 3.4 ADB 命令与 Manifest 可达性核验补充（2026-12-08）

- DOC-079 已核对 ADB_Debug_Cheatsheet 与当前 Manifest、TrackingService、DialerReceiver、PowerConnectedReceiver、SmsReceiver。TrackingService exported=false 是 ADB 命令可达性的关键边界；内部 action 存在不等于 adb shell 可调用。
- Cheat Sheet 已增加当前版本风险说明并补齐 5678/4321 两个拨号暗号。ACTION_TEST_LOW_BATTERY 有真实短信副作用；其它清历史、上传后清日志、更新服务配置、全局网络/DND和 pm clear 命令均须视为有状态变更操作。
- P4-19 仍 OPEN，设备版本可执行性和完整恢复步骤尚未实测/终审；Stage 0 未 Exit。


### 3.5 server2.py 运维命令与控制面副作用核验（DOC-080，2026-12-08）

- DOC-080 已静态核对 server2.py：模块文档中的 heavy_% SQL 示例会删除 reports 行并 VACUUM；自动保留策略则仅将 30/90 天超期 JSON 列置 NULL。二者不能混为一谈。
- 控制面默认鉴权开启，但 DF_CONTROL_AUTH=0 会跳过鉴权；控制动作包含设备清理、命令队列清空/撤回。clear_cmd_queue 会丢弃待下发命令；clean_device 保留历史且待确认队列非空时拒绝删除。
- 上传日志路由从 URL query 读取设备 token；history/messages/chat_history GET 路由片段未见 token 校验，列为待复核部署边界，不作为已确认公网漏洞结论。未执行 API/数据库操作。
- P4-19 继续 OPEN，Stage 0 未 Exit；命令副作用与路由边界仍须完成剩余范围核验。


### 3.6 rescue2.py 设备管理与 ADB 工具行为核验（DOC-081，2026-12-08）

- DOC-081 发现 ADB E-8 调试菜单对 TrackingService exported=false 组件发起显式 startservice，却忽略 subprocess returncode/stderr 并无条件提示“指令已发送”；与 DOC-079 的 Manifest 可达性结论冲突，列为工具缺陷候选，未改代码。
- rescue2.py 还提供权限/appops/Doze 修改、APK 下载安装/卸载/冻结、Root Shell 任意命令、网络开关、清数据、录屏和日志拉取；均需按有副作用管理工具对待。APK 安装前未见哈希/签名白名单验证。
- clear_after 会向设备协议命令附加 :clear 标记，需进一步核验设备端清理条件。未执行任何设备操作。
- P4-19 仍 OPEN，Stage 0 未 Exit。


### 3.7 server2.py HTTP 鉴权与 Rescue2 下载链安全边界（DOC-082，2026-12-08）

- 管理台页面未见身份校验，并将 `CONTROL_TOKEN` 注入 HTML；能读取页面的客户端可取得控制 token。多个设备状态/位置/日志/聊天 GET 路由与媒体上传 POST 路由未见路由级鉴权；实际公网暴露仍取决于部署网络、代理和防火墙，不能仅凭源码认定公网可访问。
- Rescue2 `install_any_apk()` URL 下载分支关闭 TLS 证书与主机名校验后安装下载 APK；需优先评估来源认证风险。相关细节、已认证路由对照及未覆盖边界见 DOC-082。
- 仅为静态源码审计，未执行 HTTP/ADB/设备/数据库操作或下载 APK；未修改 runtime/tests/protocol/schema/dependencies/workflow。P4-19 继续 OPEN，Stage 0 继续 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


### 3.8 剩余专题文档与分支快照复核（DOC-083，2026-12-08）

- 双仓库 Branch API 最新刷新为生产 7 分支、测试 20 分支；生产权威 HEAD `3caa90ad835ce1957d93173f89a904c0766cf006`，测试隔离权威 HEAD `b760394db83ca419047be05466fb829c3083eb38`。生产 PR #1 Open/head 对齐、#2 Merged；测试 PR #1/#2/#4 Draft/Open、#3/#5 Closed/未合并。五个测试 PR head 均不等于当前测试权威分支 HEAD。
- 已复核 TS-NET-01 计划最新 §0.40.35、LAN P2P TODO/审计映射、TS-DB-07、TS-LC-01/02、TrackingService 专题和文档目录。历史快照均保留其适用边界；TS-DB-07 与旧 registrationLock 候选不得误当作当前生产实现或当前 ServiceRegistrationGate 候选。
- 修复 LAN_P2P_TODO.md 一处 checkbox 换行格式问题，不改变 574 项状态。P4-19 仍需完成当前文档树 URL/Actions Run 全量差集、命令参数/权限/恢复步骤、部署边界和最终接续入口验收；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


## 3.9 文档整理收尾与证据封存（2026-12-09，DOC-084）

- **本轮整理范围封口：** 以生产权威分支 feature/lan-p2p-v2-only 在本次写入前的 HEAD 024fe1b6f3cfab48393391d929b15c5a531abda9 为审计快照。该快照的生产文档范围为 65 份 Markdown/TXT（60 Markdown + 5 TXT）；本轮已完成这 65 份文档的分批读取与既有审计结果汇总，不再扩展本次文档整理范围。
- **DOC-069 历史 URL/Run 统计：** 保留历史审计基准的 509 次 URL 出现、460 个文档内唯一数之和、244 个跨文档唯一 URL（211 个 Actions Run URL + 33 个其他 URL）作为历史结果。对话中另有 212 个 Run 的工作统计，但未取得可逐项复算的 212 项原始集合，也未恢复 DOC-069 的 211 项原始集合；两者差集标记为 UNRESOLVED / RAW BASELINE SET MISSING。不得推断差异数量或把 212 标记为当前仓库已独立验证的完整全集。
- **提取器口径：** 本轮分批简单 URL 正则合计 531 次命中，仅作为工作量交叉检查；它与 DOC-069 四类 Markdown/URL 提取规则不同，不能替代 509，也不能用于改写 244/211。
- **DOC-075 ADB 统计：** 保留历史快照“按命令行语法提取 79 行实际命令”的原始记载；当前固定快照速查表为 300 行、76 行以 adb 开头、75 个空白规范化去重文本模板。历史逐项清单与提取规则未保存，故标记为 PARTIALLY RECONCILED / HISTORICAL EXTRACTION RULE MISSING；76、75 与 79 不互相替代。既有静态副作用和 Manifest 可达性结论继续有效，但不构成设备可执行性认证。
- **部署边界：** Armbian 源码监听面已确认；实际公网可达性仍为 UNKNOWN / NOT VERIFIED。本轮未连接主机、未访问 endpoint。
- **CI 与提交边界：** 本次写入前精确分支 HEAD 为上述快照；该 SHA 的 Push/PR workflow runs 与 Commit Status 均无匹配记录（0）。不得称其 CI 通过。本文档提交属于 docs-only，提交后仍需以新 SHA 独立核实 Actions；不得从旧提交继承 CI 结论。
- **最终状态：** 本次“两轮文档整理”范围关闭，表示本批文档整理与证据分级已封存；不表示 P4-19 验收通过。P4-19 仍 OPEN；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。未完成事项仅保留为：①如恢复原始集合，再处理 211/212 Run 差集；②如恢复历史规则/清单，再处理 79 条 ADB 同口径复算；③取得 Armbian 现场证据后再核验公网边界。以上均不再阻塞本次文档整理收尾。
- 本次只修改治理文档与索引；不修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox，不修改测试仓库、PR或分支策略，不执行设备、ADB、服务、数据库或部署主机操作。

### 3.10 生产 P0 LAN P2P 修复批次（2026-12-09，GOV-2026-12-09-042）

- 用户明确授权优先集中应用既有治理成果，并在测试成功后更新生产权威分支。本批严格限定为两个已确认 P0：Outbox `sent` attempt reservation 被误判为 final ACK；无有效 LAN Path 时 Primary ingress 仍捕获不存在的 Lease 并获取 MulticastLock/重试。
- 生产 PR [#3](https://github.com/shua00/rebackmyphone3/pull/3) 已 squash 合并，生产提交 `8b38832d68888fe81877a063ff8ea98e09d9e5fe`。变更：仅 `acked` 是目标级最终完成；`pending` 与 `sent` 都允许检查 fragment bitmap 并发送未确认分片；无有效 path fingerprint 时不创建需要 Lease 的 Primary Listener、不获取 MulticastLock、不进入固定重试链。
- 候选 CI Run `48317588774`：8/8 Jobs success。生产分支 CI Run `48318266939` 首次因 Maven Central 对 `jsr305:3.0.2` 返回 HTTP 429 失败；仅重跑失败 Job 后 attempt 2 成功，8/8 Jobs success。Artifact `app-diagnostic-and-slim-apks` 818,564 bytes / ID `16293167416`。
- 生产源码复核：`TrackingService.java` Blob `846487d29c5161f1bd9706cd031c8d64e6929f40`；`LanChatStore.java` Blob `64db7139718ae98e089d7b5ad41f4a6c0ca0535e`；`LanChatListenerPathFingerprintPolicy.java` Blob `d0c177f11f6518ddd3e6289303f3078000870d5b`。回归测试加入生产仓库 `LanChatTargetDatagramDispatcherTest`。
- **验证边界：** 自动化 CI 与 APK 构建通过；尚未安装该生产基线 APK，尚无 ZTE↔Note8 双向消息、对端 Inbox durable commit、最终 chat.ack 和 Outbox 清账的设备闭环证据。不得宣称聊天已恢复。
- 本批不包含 ACK ingress Receipt、TS-LC-01/02 注册销毁竞态、TS-LISTENER-01 无效重调度清理或 TS-NET-02 多路径首发；这些列为下一批候选，需在当前生产 HEAD 上重新对齐和回归。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
 
## 3.11 TrackingService 生命周期、ACK Receipt 与 NetworkCallback 注销治理生产同步（2026-12-09，GOV-2026-12-09-043）

- **本批运行时代码合并提交：** `0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`。其后的治理文档记录为 docs-only 提交，不改变该运行时代码基线。
- **PR #4：** squash merge `4207f33b1abbc41592264fd920b0e3f4724d8ff2`，基于生产 HEAD `83fb3cf865b4b21216c08a8988676c88e9e7eaa1`。同步 `ServiceRegistrationGate`、单次定位请求独立状态锁与清理、Listener 已运行时停止无效 8 秒重排、path/lease/generation/route-bound ACK ingress Receipt。
- **PR #5：** squash merge `0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`，基于 PR #4 生产提交。同步独立 NetworkCallback 注销、失败句柄保留、进程级有限退避重试、静态 callback + `WeakReference<TrackingService>`，并在新 Service 注册前先尝试回收进程级遗留句柄。
- **候选与生产 CI：**
  - PR #4 候选 Run `48333494814`（#2961）8/8 Jobs success；Artifact `16299757457`，823,173 bytes。
  - PR #4 生产 Run `48334777133`（#2962）8/8 Jobs success；Artifact `16300684861`，823,219 bytes。
  - PR #5 候选 Run `48338443831`（#2969）8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、Release APK 均成功；Artifact `16302279199`，826,511 bytes。
  - PR #5 生产 Run `48339240670`（#2970）attempt 1 因 Maven Central 多个依赖返回 HTTP 429 失败；仅重跑失败 Android Build Job 后 attempt 2 completed/success，8/8 Jobs success；Artifact `16301918494`，826,423 bytes。
- 当前生产 `TrackingService.java` Blob：`e66e940afc656766a2bd97d7d33f972412cba28f`。

### 当前风险状态（应用层与平台层分开判定）

| ID | 当前状态 | 未关闭边界 |
|---|---|---|
| R-REG-1 | 生产已使用 `ServiceRegistrationGate` 串行化注册入口；Gate 的 in-flight/close 并发契约有单测 | 当前生产套件未移植真实 startup/selfHeal 双入口的 ConnectivityManager 注册集合注入测试；Android Framework/OEM 行为未在真机复现 |
| R-REG-2 | Gate 在 Service teardown 前关闭；关闭等待已进入的注册动作；销毁后实际注册入口拒绝测试通过 | 仍未执行真实 Android Binder/ConnectivityManager IPC barrier 的平台级复现；不宣称 OEM 级完全验证 |
| R-REG-3 | API 23/24/25 Robolectric failure-injection 通过；分别尝试两项 unregister；失败保留句柄、进程级有限退避与新 Service 前重试通过 | 这是应用层模拟与故障注入，不代表已覆盖全部 Android Framework/OEM 异常 |
| R-REG-4 | TaskRemoved 生命周期观察项，不计为已确认缺陷 | 保持观察，不扩大为注销缺陷 |

### 其他已同步项与证据边界

- **Listener：** Listener 已存活时不再周期性安排无实际恢复动作的 8 秒重试；恢复依赖明确的 owner/network/path 事件。
- **ACK ingress Receipt：** Receipt 绑定 messageId、peerId、path fingerprint、socket、listener generation、resource lease、endpoint、ACK 类型、fragment index 与精确 RouteBinding。它只允许已认证且已准入 ACK 的消息级持久化处理，不据此放宽旧 Listener 的 UDP 发送权限。
- **ACK Receipt 动态边界：** 当前 CI 包含源码契约检查与 Android 构建；“旧 Listener 收到 ACK 后、异步 Worker 执行前 Listener 失效”的精确 stale-context 竞态尚未在当前生产候选中单独做端到端动态注入测试，不能宣称该竞态已被真机复现。
- **设备边界：** 两批生产 APK 均未完成 ZTE ↔ Note8 双向消息闭环。下一次现场验收只做一次必要的双向闭环，核对 messageId、Fragment、Inbox durable commit、最终 chat.ack 与 Outbox acked；CI 通过不等于聊天已恢复。
- **阶段边界：** TS-NET-01 仍 OPEN；Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；本节只记录指定治理代码同步与 CI，不表示 Stage 0 Exit 或 Framework Design Freeze 通过。


## 3.12 R-ACK / R-RETRY 候选验证结果（2026-12-10）

- 隔离候选分支 `test/r-ack-receipt-race-20261210` 的运行时代码/测试快照为 `d739b5dbf22d37ec01c28c4c952d2a71cdc1e0c3`；随后仅追加文档记录与快照校正提交，未再修改运行时代码或测试。代码差异相对生产 `feature/lan-p2p-v2-only` HEAD `599b8588607cba837488679cc6e7cd25a2cc84d3` 为 7 个提交、behind 0；当前分支头以 PR #7 实时状态为准。生产分支未修改。
- R-ACK Receipt 与 R-RETRY per-message/per-peer ACK/UDP 门禁已完成候选自动化验证。新增 gate 异常退出清理与同目标重新进入测试已随 PR [#6](https://github.com/shua00/rebackmyphone3/pull/6) squash 合并到隔离候选分支；PR #6 已合并，不是生产 PR。
- 候选 CI Run [48463492687](https://github.com/shua00/rebackmyphone3/actions/runs/48463492687)（#2992）8/8 Jobs success；补充测试 CI Run [48471942727](https://github.com/shua00/rebackmyphone3/actions/runs/48471942727)（#2993）8/8 Jobs success。#2993 包含 Android `:app:testDebugUnitTest`、Debug APK、`includeDiagnostics=false` Slim Release APK、Python、Windows Socket Binding、Linux/Windows 三节点模拟器及 Linux/Windows Rescue2 模型验证；Artifact ID `16366157068`，828,150 bytes。
- #2993 为使隔离测试分支触发既有 push-only CI，曾临时加入精确分支过滤项；验证后已恢复原工作流配置，候选工作流 Blob 为 `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`。临时触发配置不保留在最终候选差异中。
- **状态边界：** 这是隔离候选与 CI 完成，不等于生产同步、生产分支 CI 或真机验收。下一步创建/审查面向生产分支的 PR；在取得明确生产合并批准前不合并。R-08 WINDOW 语义、重试常量和退避策略未改变；R-ACK/R-RETRY 以外的 R-DISCOVERY/R-RESOURCE 尚未纳入本批。


## 3.13 R-ACK / R-RETRY 生产基线同步与 R-DISCOVERY 接续（2026-12-10）

- PR [#7](https://github.com/shua00/rebackmyphone3/pull/7) 已 squash 合并到生产分支 `feature/lan-p2p-v2-only`，生产合并提交/基线为 `8cfccd7c8afe91426888f027b60c6727ca1fe6c9`。
- 生产 Push CI Run [#2994](https://github.com/shua00/rebackmyphone3/actions/runs/48475962975) 对应 SHA 精确匹配，8/8 Jobs success；Android 单元测试、Debug APK、Slim Release APK、Python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 模型及 Artifact 上传全部成功。Artifact ID `16367797173`，828,230 bytes，SHA-256 `73bae350efd39e31fbe77c1c4edc9ced011b6af25ab88737a06a4eeb3339f25f`。
- R-ACK Receipt 与 R-RETRY per-message/per-peer ACK/UDP dispatch gate 已进入生产基线；不改变 R-08 WINDOW 语义、现有目标重试常量或退避策略。该 CI 证据不替代真实 LAN/OEM 现场验收。
- 接续优先级按当前执行决策调整为 **R-DISCOVERY → R-RESOURCE**。先做只读源码与测试缺口审计，再设计隔离 characterization；不得直接调低/提高发现冷却、挑战超时、Outbox retry 或资源常量。
- R-DISCOVERY 初步静态观察：TrackingService 声明 `PEER_DISCOVERY_REFRESH_MS=30000`，当前调用链未见使用；实际消息发现准入使用 `LanChatRetryPolicy.PEER_DISCOVERY_COOLDOWN_MS=1500`。固定目标中任一未 ACK target 的 `attemptCount>0` 会使 `discoveryNeeded=true`；`peerDiscoveryInFlight` 在广播数据报发送结束后即清除，而 challenge nonce 仍可存活至超时。现有 `LanChatRetryPolicyTest` 覆盖纯策略冷却函数，但未覆盖多消息/多路径下的 Service 级发现合并与资源计数。这些是待验证的风险点，不是已确认生产缺陷。
- R-RESOURCE 后续核验范围：Probe/Peer/Send/IO Executor 队列与线程上限、调度任务合并/撤销、pending challenge 与 endpoint candidate 生命周期、每路径广播数据报数量、无伙伴静置期间 CPU/唤醒/网络流量。先读取当前实现和已有基线，不增加常驻线程或轮询。
- 生产 CI 后的 docs-only 状态更新不改变运行时代码；本节不表示 R-DISCOVERY/R-RESOURCE 已完成，也不关闭 Stage 0 或其他未关闭审计线。



## 3.14 Android / Python 独立自治、协议协同与主动/被动发现原则（2026-12-12）

本节为 Android、Python、server2/rescue2 与 LAN P2P 跨端治理的共同架构约束；适用于后续设计、实现、测试和审查。它约束协议语义与依赖边界，不要求两端采用相同内部实现。

1. **双端独立自治（Independent Operation）**：Android 与 Python 各自必须具备独立的节点发现、Peer/Path 状态维护、消息发送/接收、逐目标 ACK、持久化和故障恢复能力。任一端离线、重启、升级或暂时不可达，不得使另一端的端内通信能力失效。
2. **协议协同、实现解耦（Protocol Interoperability without Runtime Dependency）**：跨端只通过公开、稳定、版本化的协议语义协作；不得要求 Android 读取 Python 内部数据库/类/线程/服务状态，也不得要求 Python 依赖 Android Service、内部状态或生命周期。不得以“统一实现”为由引入跨语言运行时依赖或单点服务依赖。
3. **主动发现 + 被动发现互补（Active + Passive Discovery）**：
   - 主动发现用于启动、明确网络/Path 变化、Listener 恢复、路由缺失和低频补盲；必须有界、可合并、按 Peer×Path 控制，不允许每条消息独立制造广播或扫描。
   - 被动发现从经过协议校验的 HELLO/ACK、认证挑战、消息与 ACK 等真实入站流量学习 Peer/Path 事实；必须校验身份、nonce/挑战、来源路径及当前代际，不能把任意 UDP 来源或单纯 IP 变化当成可信 Peer。
   - 两类发现更新同一端内的 Peer/Path 权威状态，不能产生两套互相覆盖的身份/路由账本。被动发现不能保证静默节点可见，因此保留低频、有限主动补盲。
4. **发现与投递分离（Discovery != Delivery）**：发现成功不代表消息送达；ACK 只证明对应消息/目标在协议定义范围内完成确认，不证明 Peer 永久在线。固定收件人快照、有限 Discovery Window、新 Peer 准入、逐目标 ACK、Outbox 持久化/恢复必须各自有明确状态和时序边界。
5. **路径与身份分离（Identity != Endpoint）**：设备身份不由 IP、SSID、网关或接口地址定义；Peer 可有多个 Path。Path Generation、Listener Lease、Route Binding 和 Peer Identity 不得混为一个状态。旧代际、过期 Lease 或未经验证 endpoint 不得覆盖/授权当前路径。
6. **事件驱动与低资源（Event-driven / Bounded Resource）**：网络/Listener/认证/ACK 等真实事件优先触发状态更新和恢复；无伙伴静置时不得持续高频扫描、轮询或广播。消息重试调度、发现探测预算、认证挑战生命周期分别计量，调度唤醒不等于发送尝试，发送尝试不等于发现探测。
7. **跨端验收与证据边界**：分别验证 Android-only、Python-only、Android↔Android、Android↔Python/server2；覆盖双向消息、三节点群发、混合已知/未知 Peer、发现窗口内外准入、部分/迟到/重复 ACK、Outbox 恢复、路径切换与旧 endpoint 淘汰、服务重启及一端离线。CI/模拟器通过不得替代真实 LAN/OEM/部署验收。

**本轮应用范围**：12/12 三机日志中的部分 ACK、重复 message-discovery、Android↔Android 互发可靠性；server2 群发首次遗漏未登记在线设备；Android↔server2 Peer 认证/列表更新/ACK；多网卡/VPN/热点路径判定；Android 与 server2 关键文件日志。先沿调用链核实已有机制和真实根因，再按根因成组做隔离候选修复；不得重复实现已有 mixed-recipient discovery/window，也不得只修 Python 或只修 Android。

**状态边界**：本节为架构原则与验收约束记录，不代表本轮问题已修复或 Stage 0 已通过。本次仅更新生产权威治理文档；生产 runtime、测试代码、协议、数据库 schema、依赖、workflow、PR/合并和部署均未因此改变。Stage 0 仍按既有门禁执行。


## 3.15 2026-12-12 跨端发现与投递审计结果（候选未合并）

本节记录已核实的源码与 12/12 三机现场证据；是审计结论，不代表已修复。

### 已确认的 Android 问题

1. **消息重试会重复触发全局发现**：`TrackingService.transmitLocalUdpMessage()` 将未 ACK 目标的 `attemptCount > 0` 直接视为 `discoveryNeeded`，即使该 Peer 已有 Fresh Route。当前 `PEER_DISCOVERY_COOLDOWN_MS=1.5s`、挑战超时 2.5s、无路由 Outbox 唤醒上限 5s；`PEER_DISCOVERY_REFRESH_MS=30s` 已声明但未使用。12/12 日志中 ZTE/Note8/R4X 分别记录到 37/20/14 次 `mode=message-discovery` HELLO，且同一消息在部分 ACK 期间反复刷新路由。应将消息投递重试与 Peer×Path 探测预算分离；网络/Listener/Peer 真实事件快速触发，静默等待只做低频有界补盲。
2. **主动 HELLO 已按 Path READY 发送，需保留并补足验证**：primary listener READY 后通过 `listener-peer-beacon` 调用 `broadcastLanPeerHello()`；secondary listener 在 `startSecondaryLanChatListener()` 完成精确 Path/Lease 注册并 READY 后调用 `sendSecondaryPathPeerHello()`，使用该 Path 自己的 socket、广播地址和 `network_scope`。因此“secondary Path 缺少主动发现”不是当前代码缺陷，不应重复实现。12/12 三机日志主要只证明单 Path；后续测试需显式覆盖 STA+AP/多 Network 的每条 Path READY 后各发送一次 HELLO、旧 Lease 不发送、Path 替换后只由新 Lease 发送。
3. **Android 群聊与 Python 群发语义不同**：Android `enqueueWithRecipientSnapshot()` 有已知目标时将消息固定为 `pending`，聊天正文只对固定目标单播；只有收件人为空才在首次发现窗口广播正文。Python server2 的 `allow_discovery=True` 则保留固定目标并同时允许有限窗口内的新 Peer 加入。Android 的固定目标保护仍须保留；若 Android ChatActivity 的“全体对讲”要与 Python all-groupcast 对齐，应显式区分 groupcast/discovery-enabled 与 direct/fixed 模式，不能只把状态改回 `discovery_pending` 而不处理正文广播、ACK 准入和窗口结算。
4. **ACK 诊断仍有文件日志缺口**：Android `FileLogger.logD()` 只写 Logcat；部分 fragment ACK 持久化/拒绝、发现窗口 ACK 准入和 ACK grace 复核仍走 DEBUG。保留现有高频 DEBUG 降噪策略，只将关键状态转移和拒绝原因补入文件日志，不把每个 UDP 包写入文件。

### 已确认的 Python/server2 状态与未决现场原因

1. server2 的混合收件人能力已存在：`allow_discovery=True`、首次真实 UDP dispatch 开窗、窗口内未知 Peer 的认证 `chat.ack` 准入、窗口外迟到 ACK 拒绝均有实现和测试；不得重复造同一机制。
2. 候选已包含活动 IPv4 接口广播地址枚举（`enumerate_ipv4_paths()` / `directed_broadcast_addresses()`）和 server2 chat discovery 使用这些地址的提交。若 psutil/接口信息不可用，路径模块明确返回空集合，调用方才使用 limited-broadcast fallback；现场需记录每个接口的 up/IP/prefix/broadcast、最终 destinations、每个 sendto 结果和 ACK 回执。
3. 12/12 Android 日志中 ZTE/Note8 收到 server2 来源 `192.168.1.178:8887` 的 HELLO，R4X 文件中未见 server2 HELLO/ACK；这与 R4X 首次群发未收到、主动发消息后才成为已知 Peer 的现象相符，但尚不能单凭终端日志区分广播未到达、监听未接收或 ACK 未回程。rescue2 曾观察到 `172.20.112.1` 来源，不足以证明它是错误网卡；不能未经接口/路由证据修改默认路由选择。
4. 用户运行版本标签 `20261211-ports-r6` 与候选源码标签一致，但没有现场 server2 文件哈希/commit 身份，不能据此证明运行文件包含候选的活动接口广播修正。
5. **server2 当前无持久化文件日志初始化**（无 FileHandler/RotatingFileHandler）；控制台输出不能替代可追溯的消息、收件人快照、广播 destinations、认证和逐目标 ACK 记录。rescue2 已有独立文件日志，不应再要求用户提供不存在的 `server2_runtime.log`；应在 server2 候选中新增有界轮转日志并保留控制台输出。

### Wi-Fi 扫描证据分类

12/12 的 `WIFI | 扫描` 记录与 `REPORT` 触发时间吻合；源码调用来自 `DeviceInfoUtils.scanNearbyWifi()`，用于上报 nearby Wi-Fi、显式手动扫描或远程 `scan_wifi` 指令，不是 LAN P2P HELLO/Peer 发现。Note8 的部分 `startScan` 失败后读取系统缓存。不得把这类报告采集扫描误判成 P2P 发现风暴；是否增加缓存/冷却需单独评估上报数据新鲜度。

### 候选与 CI 证据边界

- 候选分支：`test/trackingservice-network-snapshot-extraction-20261212`，审计时 HEAD 为 `d3417f687cb8f0cc9a4a963409e191248536c237`；生产分支当时 HEAD 为 `35456653652ed1393296a50a1b9165606bef7717`。候选仅作审计/修复验证，不具生产权威性。
- Android 源码最后变更基线 `6221b8474220b467a5c3b60e5a87e804a80f7527` 的 Run #3354 成功，Android build 与其余 9 个 jobs 均成功；Artifact `16600666016`（APK ZIP，SHA-256 `50e2052dd6e8fbd1fb5c9c6340b4165f9936b4e5b3ea0fdb1a7c6ed237aab71a`）。
- 候选 Python 后续提交 HEAD `d3417f6` 的 Run #3360 成功，Python 684 tests / 2 skipped，Windows server2 lifecycle、Windows socket binding、三节点 simulator、Rescue2 和 Armbian package jobs 成功；Android build 因本轮提交不含 Android 路径而按 workflow 规则跳过。此前 Run #3358 的 2 个失败是旧静态测试仍要求 ACK 仅限 active/sent endpoint；后续提交更新了测试契约，允许处于有效 discovery window 的认证 ACK。
- 以上 CI 不等于 12/12 问题已修复，不等于真实多接口/OEM 验收，也不代表 Stage 0 通过。

**下一批修复方向**：Android Peer×Path 探测预算与事件重试、primary/secondary Path 主动发现、显式 groupcast 混合收件人语义、Android 关键 ACK 文件日志；Python/server2 有界文件日志与多接口目的地址/ACK 诊断。先补齐针对性测试，再集中跑完整 CI；生产 runtime 继续冻结。


## 3.16 Peer Lease、身份目录与可发送路由边界审计（2026-12-12）

本节为候选源码只读审计结果与后续验收契约；不表示运行时代码已修复。

### 已核实的核心语义

1. **身份记录不等于在线路由**：`list_known_peer_snapshot()` 返回 scope 内历史 Peer，包含 Lease 过期记录；`list_known_peers()` 才限制为 status=active 且 lease_expires_at>now。历史快照可用于身份目录、离线展示和固定收件人身份，不可直接授权新消息发送。
2. **普通 HELLO 不得续期**：`record_peer(... status="suspect")` 对已认证同 endpoint 不应延长 Lease；只有匹配 receiver_scope、nonce、peer_id、IP、port 且未过期的 `complete_peer_challenge()` 才能把对应 Route 激活并将 Lease 续至当前窗口。此认证边界及现有测试必须保留。
3. **消息级固定 endpoint 是受限例外，不是 Peer 在线证明**：已发送消息的 endpoint/ACK 证据可在该消息有限投递窗口内用于分片补发；新消息、普通固定目标初发和新的 Outbox 目标必须使用当前有效路由。新 Path 验证成功后，应优先切换到新 endpoint；旧 endpoint 不得因历史快照而重新成为当前 Route。不得用一刀切禁用所有分片补发的方式破坏现有 ACK 窗口语义。
4. **服务 scope 独立**：server2 与 rescue2 即使共享 SQLite，也必须分别维护挑战、Peer Lease、Outbox 和恢复调度状态；不得取消 receiver_scope 隔离，也不得要求一方进程存活才能续期另一方的 Peer。

### 本次候选源码发现的待修复项

1. **Rescue2 恢复线程空闲唤醒过密**：候选 `rescue2.py::_retry_deferred_v2_peer_recoveries()` 使用 `Event.wait(1.0)`，空闲时仍约每秒醒来并继续下一轮；这与 server2 已采用的“事件唤醒 + 持久化 retry deadline + 无任务无限等待”模式不一致。应独立实现同等调度契约，不共享 server2 运行时线程或状态。
2. **历史快照被用于发送路径**：候选 `send_outbox_to_active_peers()` / `load_pending_fixed_targets()` 的当前实现允许从历史 Peer 记录取 endpoint，即使 Peer Lease suspect/expired；Rescue2 的恢复 worker 也以历史快照构造 endpoint。需把“新消息当前路由资格”与“已有消息有界、消息级 endpoint 证据”拆开，并增加过期、新 Path 替换、ACK 证据和投递截止时间测试。
3. **长消息与普通消息需统一门禁**：server2 的长消息 dispatch、Rescue2 的固定目标发送和 fragment recovery 都要遵循同一协议语义；不得只修短消息 helper 或 UI。
4. **Rescue2 启动广播仍有全局广播追加**：当前候选 `rescue2.py::udp_listener()` 在接口广播列表生成后，只要 `DF_LAN_DISCOVERY_BROADCAST_ADDRESSES` 未设置就追加 `255.255.255.255`，即使已有有效接口定向广播。这与“存在接口定向广播时不额外全局泛洪、无有效接口广播时才回退”的原则不一致；此前候选测试主要覆盖 server2，未充分覆盖 Rescue2 启动 beacon 和聊天发现目的地址，必须补齐。
5. **实时列表与离线身份目录分离**：server2 `GET /api/chat_history` 目前只把 active 且 Lease 未过期的 LAN Android Peer 加入 devices；因此纯 LAN 发现的设备 Lease 过期后会从实时列表消失。后续可保留离线身份/状态供 UI 展示，但 offline 设备不得携带可直接 dispatch 的旧 IP；选择离线收件人后的发送语义必须明确，不能静默回退到旧地址。
6. **群发选择需按在线资格而非历史地址推断**：Rescue2 `send_chat_v2()` 当前从历史 Peer snapshot 生成群发 target_ids；应核对 UI 选择、已知在线收件人、未知 Peer discovery window 与离线身份展示的边界。身份保留不能扩大新消息的收件人准入或使用旧 endpoint。

### 下一批实施与验收约束

- server2、Rescue2 分别独立实现低频 nonce-bound 定向 Lease renew；优先复用各自现有单例恢复 worker，以最近验证时间/下一次到期时间计算 one-shot deadline。无活跃 Peer 时不扫描、不广播、不创建额外常驻线程。
- renew 仅针对当前已验证且仍有效的 Peer×Path；endpoint/Path 改变后重新 challenge；challenge 超时不得续期；普通 HELLO、消息到达和未认证 ACK 不得延长 Peer Lease。
- 为身份目录增加清晰的 online/offline/stale 展示语义时，发送层必须再次校验当前有效 Route；UI 的离线身份不得将 stale IP 传给发送器。
- 新消息只对有效 Lease Route 直接发送；已有消息的 pinned endpoint 只在有限投递窗口及已有消息级证据范围内允许补发。新 Route 验证成功后替换旧 pinned endpoint；旧 Path/endpoint 不可无限期复活。
- 测试覆盖 Android↔Android、Android↔server2、Android↔Rescue2、server2↔Rescue2 的独立运行与互通；覆盖 Lease renew、nonce replay/错 IP/错端口/超时、同 endpoint HELLO 不续期、Path 改变重新验证、过期 Peer 不用于新消息、消息级分片补发窗口、空闲 worker 无轮询、scope 隔离、接口定向广播和 limited-broadcast fallback。
- CI 通过只证明自动化契约；仍需真机/真实 LAN 复核群发、双向消息、列表保留与网络切换。Stage 0 继续为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

### 分支与证据边界

- 当前生产分支 `feature/lan-p2p-v2-only` HEAD：`5389795f148796c77397fa2d1acabae75fa0c313`。
- 当前隔离候选 `test/trackingservice-network-snapshot-extraction-20261212` HEAD：`e0e4a1f7b46e09bb47a313fa5ff2534f518637f8`。相对生产分支 ahead 636 / behind 3；核对落后的 3 个提交（`3545665`、`b2fa1fb`、`5389795`）均只修改本治理文档，没有发现候选缺失的生产 runtime 提交。候选仍不是生产权威状态，后续修复须基于明确的候选/生产基线管理。
- 本节为 docs-only 权威记录；不修改生产 runtime、协议、数据库 schema、依赖、workflow、PR、合并或部署。

## 3.17 多端 Presence 主动通告与快速协同原则（2026-12-12）

本节确立 Android TrackingService、server2、Rescue2 及其他兼容节点之间的在线/离线状态协同方向。Presence 是协议层状态传播能力；各端内部仍独立自治，不建立中心化在线状态服务。

### 目标与基本模型

- 每个节点独立感知本地 Listener、Path、Peer Challenge、消息 ACK 和服务生命周期事件；将本节点自身状态及其观察到的 Peer 状态及时提供给已知节点。
- 状态传播采用“本地感知 → 主动定向通告 → 接收端验证并更新 → 必要的增量转发 → 断连恢复后补同步”。
- 已知且当前可达的 Peer 优先通过已验证 Route 单播；未知节点才使用现有有界发现机制。不得为每次状态变化触发全网扫描或无差别广播。
- Android、server2、Rescue2 分别维护自己的 Presence、Peer/Path、发送队列和恢复调度；只共享版本化协议语义，不共享数据库内部状态、线程或运行时依赖。

### 状态必须区分“主体自述”与“观察者观察”

1. **Self Presence（主体自述）**：设备报告自身 online、going_offline 或 graceful_offline；状态必须绑定稳定 peer_id、进程/服务 incarnation（启动世代）和单调递增 sequence。新 incarnation 开始后旧 incarnation 的迟到状态不得覆盖新状态。
2. **Observed Presence（观察者观察）**：节点报告自己在何时、通过何种已验证证据观察到某 Peer online、unreachable 或 lease_expired。必须携带 observer_peer_id、subject_peer_id、observed_at、证据类型和有效期。第三方观察仅是状态证据，不等于主体自述，也不授权接收方使用该观察者提供的旧 endpoint。
3. **Graceful Offline 与 Unreachable 不同**：正常退出可发送明确离线通告；断电、崩溃、断网等不能保证发送离线消息。Lease 过期或探测失败只能形成 unreachable/stale 观察，不能伪装成主体明确离线。
4. **聚合状态保留来源与置信度**：接收端按主体 incarnation/sequence 去重，并分别保存主体自述和不同 observer 的观察。较旧 sequence、较旧 incarnation 或过期观察不得覆盖更新证据。UI 可呈现在线、离线（明确退出）、不可达/状态过期、未知等状态，避免把不同证据压成一个布尔值。

### 传播、确认与恢复

- Presence 变化应在本地状态完成必要验证后尽快触发；对当前有效且已知的 Peer×Path 定向发送。不得因 Presence 收发直接激活 Peer Route 或续期 Peer Lease。
- Presence 采用轻量、可版本化、可批量合并的控制消息；需要明确消息 ID、subject incarnation、sequence、observer、产生时间、有效期、传播来源/跳数预算和协议版本。
- 接收端确认的是 Presence 消息已接收/持久化，不代表 subject 当前可达，也不代表聊天消息已送达。Presence ACK 与 chat.ack、peer challenge ACK 的语义必须分开。
- 转发只传播尚未见过且仍有效的增量；记录来源、sequence 与有限 hop/TTL，避免环路和重复泛洪。优先传播状态摘要/差异，不反复发送完整设备目录。
- 对当前不可达的已知 Peer，将状态增量放入有界、可合并的持久化控制队列；恢复后按最新状态补发，过期或被新 sequence 覆盖的中间状态可合并丢弃。
- 启动、网络/Path 变化、Listener READY、Peer Route 重新验证、服务恢复等事件触发快速增量同步；长时间断连后进行一次有界摘要对账。静置时不得持续轮询或高频广播。

### 路由与安全边界

- Presence 描述“谁在何时观察到谁的什么状态”；Peer Identity、Peer Lease、Path Generation、Listener Lease、Route Binding 仍分别管理。
- 收到主体 online 通告或第三方 online 观察，不得直接把报文中的 IP/port 写成已验证 Route。新 endpoint 必须通过现有 nonce-bound challenge 和当前 Listener/Path 世代校验。
- Presence 消息不能续期 Peer Lease；普通 HELLO、Presence ACK、第三方观察和聊天内容均不得替代认证挑战。
- 旧 incarnation、重复 sequence、乱序消息、重放、伪造主体、过期观察和跨 scope 消息必须有拒绝/隔离测试。
- Presence 控制流与聊天 Outbox/Fragment/ACK 分离，不能占用或改变消息级投递窗口，也不能因聊天重试触发 Presence 风暴。

### 最小实施与验收顺序

1. 先定义跨端 Presence 消息契约与状态聚合规则，确认 Android、server2、Rescue2 均可独立产生、接收、持久化和恢复；不先增加高频心跳。
2. 实现主体自身状态通告：Listener/Path READY 后 online；正常停止前 graceful_offline；网络变化时发布 Path/可达性变化，但不把单一路径断开误报为整台设备离线。
3. 实现观察者状态增量：认证挑战成功、Lease 过期、路径失效等事件形成带证据的观察记录；区分 unreachable 与 explicit offline。
4. 实现定向传播、ACK、合并队列和恢复摘要对账；先单跳，再验证有限多跳转发与环路抑制。
5. 连接 UI 设备列表：展示主体状态、观察者、更新时间和可信度；离线身份保留，但不可作为发送 Route。
6. 测试 Android-only、Python-only、Android↔Android、Android↔server2、Android↔Rescue2、server2↔Rescue2；覆盖启动/退出、突然断网、进程崩溃、网络切换、乱序/重复/迟到、节点暂时离线后恢复、三节点以上传播、队列合并、无伙伴静置资源占用。
7. 分别验证 Presence ACK、Peer Challenge ACK、chat.ack；不得混用。CI 不替代真实 LAN/OEM 和 Stage 0 验收。

**状态边界**：本节为协议方向和架构原则记录，不代表 Presence 消息、数据库 schema、UI 或运行时代码已实现；生产 runtime 继续冻结，Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## 3.18 设备 Presence 与网络环境双维事件驱动协同原则（2026-12-12）

本节在 3.14 的独立自治、3.16 的 Peer/Route 边界和 3.17 的 Presence 原则上，补充“设备状态 + 网络环境”双维协同模型。目标不是增加常驻扫描，而是让各节点在必要事件发生时，及时感知协同设备状态及其网络可达环境，并向已知节点提供可验证、可合并的增量。

### 双维状态模型

1. **设备维度（Device/Service Presence）**：描述稳定 Peer 身份、服务 incarnation、单调 sequence、主体 online/going_offline/graceful_offline，以及观察者记录的 unreachable/stale。Listener 是否 READY、服务是否存活、Peer 是否完成认证分别保留证据，不压成单一 online 布尔值。
2. **网络维度（Network/Path Environment）**：描述本节点当前观察到的网络与 Path 集合，包括 Path 新增/可用/降级/丢失、网络能力变化、接口/地址前缀变化、网络 scope 变化、Path Generation，以及观测时间。多网络、多接口、VPN、热点/AP、STA+AP 和默认网络切换必须允许并存。
3. **两维关联但不混同**：设备在线不代表任一特定 Path 可用；某条 Path 丢失不代表整台设备离线。只有在所有可用 Path 均失效且达到相应证据/有效期条件时，才形成设备不可达观察。Graceful Offline 是主体明确退出，不得由网络断开推断。
4. **主体事实与观察事实分离**：Self Device/Path State 由主体自身事件产生；Observed Device/Path Reachability 由 observer 基于实际收发、挑战、Lease 和 Path 证据产生。第三方观察必须保留 observer、证据类型、observed_at 和 expires_at，不得覆盖主体自述或直接授权 endpoint。

### 事件驱动与快照差异

- 事件源优先包括 Android ConnectivityManager 的 onAvailable/onLost/onCapabilitiesChanged/onLinkPropertiesChanged、Listener READY/REVOKED、Path 快照发布/撤销、Peer Challenge 成功/失败、服务启动/正常停止；Python 端包括接口快照差异、监听器启动/停止、socket 收发/绑定失败、Peer Challenge/Lease 状态变化及可用的操作系统网络事件。
- 每个端先在本地形成完整、不可变或一致读取的 Network/Path Snapshot，再与上一有效快照比较；只传播有意义的差异（新增、恢复、能力/地址/Scope 改变、丢失），不直接转发每个底层回调。
- 同一网络变化可能同时触发默认网络与 Wi-Fi/接口回调；必须通过快照 generation、内容指纹和短时事件合并实现幂等。重复回调、无实质差异的 capabilities 更新不得重复重建 Listener、清空仍有效 Peer Route 或重复群发状态。
- Android 已有默认网络回调、独立 Wi-Fi 回调、Network Snapshot、Wi-Fi LAN Fingerprint 和 Path Generation；后续应复用并核实它们的完整差异传播，不另造第二套网络监听器。Python 的接口枚举是快照能力，不等于已有 OS 网络事件订阅；若平台确需补充事件适配，必须按平台独立、按需启用，不得以每秒轮询替代。
- 只有在事件缺失、快照不完整或状态长期不确定时，才执行有界定向核验/摘要对账；无活跃 Peer、无变化且无待办时不得持续扫描、轮询或广播。

### 网络环境协同与路由安全

- 网络增量至少表达 subject Peer、incarnation、sequence、snapshot generation、Path identity/fingerprint、Path 状态、能力/Scope 摘要、observed_at、有效期和来源；消息必须有版本与大小上限，允许合并覆盖过时中间状态。
- 优先向当前有效且已验证的 Peer×Path 定向单播；未知节点才使用现有有界发现机制。不可达节点进入有界、可合并的待发送控制队列，恢复后发送最新快照摘要/差异。
- 网络接口地址、广播地址、SSID、网关或第三方报告的 IP 只能作为有范围、有限期的环境观察/候选线索；不得因为 Presence/Network Notice 到达就写成已验证 Route。新 endpoint 仍须经过本地 nonce-bound Peer Challenge、当前 Listener Lease 与 Path Generation 校验。
- 对外传播遵循最小必要信息：不无差别广播完整接口清单、SSID、网关或设备本地网络隐私；仅向确有协同需要的已知节点提供必要的 Path/Scope 摘要。具体地址只在协议确有必要、目标和有效期明确时传递，并始终不等于路由授权。
- 一台设备存在多条 Path 时，按 Peer×Path 记录可达性；Wi-Fi 丢失而热点/AP 仍可用，应通告 Wi-Fi Path lost 与剩余 Path 状态，不得通告整机 offline。默认 Internet 网络切换但 LAN Path 指纹未变时，不应无故撤销有效 LAN Peer Route。
- Presence ACK、Network Notice ACK、Peer Challenge ACK、chat.ack 语义独立；环境消息接收确认不证明 Path 可用，只有本地实际挑战/收发证据可更新相应 Route 状态。

### 最小实施顺序与验收

1. 先完成跨端消息契约：区分 Self Presence、Observed Presence、Self Path Snapshot/Delta、Observed Path Reachability；定义 incarnation/sequence/generation、有效期、去重、合并、兼容和大小限制。不得把所有字段塞进一个含糊的 online 消息。
2. 复用 Android 已有 NetworkCallback 与 Path Snapshot；核对 Python server2/Rescue2 的接口快照、Listener、挑战和错误事件。server2、Rescue2、Android 各自独立维护快照、队列和调度，不共享进程内状态。
3. 先实现单跳定向传播与接收端状态聚合，再实现离线队列恢复；多跳只传播有限 hop/TTL 的增量，后续单独验收。
4. 测试设备事件与网络事件交错：设备在线但单 Path 丢失、默认网络切换但 LAN Path 不变、Wi-Fi/VPN/Cellular 并存、STA+AP、热点切换、同网关漫游、接口地址变化、Listener 重建、网络抖动、重复/乱序/迟到/过期快照、进程崩溃及恢复。
5. 资源验收必须证明：无变化静置时无高频扫描/广播/轮询；同一变化只产生一次有效快照发布和有界增量；多 Path 不产生重复 Peer 身份；单 Path 失效不导致整机离线；Presence/Network Notice 不续 Lease、不激活旧 Route；恢复后无需用户手动重发即可同步最新状态。

### 当前源码核查记录（只读）

- 候选 test/trackingservice-network-snapshot-extraction-20261212 HEAD e0e4a1f7b46e09bb47a313fa5ff2534f518637f8 已有 Android 默认网络与 Wi-Fi 独立回调、Network Snapshot、Wi-Fi LAN Fingerprint、Path Generation 和 Path×Peer 管理基础；当前回调分别触发路由刷新与 Wi-Fi LAN 刷新，后续需核实同一变化的快照幂等、差异合并及跨端增量传播。
- 候选 Python lan_p2p_network_paths.py 可枚举 active/up IPv4 接口的 address/prefix/broadcast/interface flags；server2 与 Rescue2 均引用该模块。该能力只提供本地快照，不代表 Python 已有操作系统网络事件订阅。
- 候选 lan_p2p_core.py 的 v2 编解码器当前只允许 peer.hello、peer.ack 和 chat.* 类型；尚无 Presence/Network Notice 类型与持久化队列契约。新增消息必须同步审查编码白名单、字段 schema、接收分派、数据库/恢复和 Android 对应解析，不能只扩展发送端。
- 当前 Rescue2 恢复 worker 仍有 Event.wait(1.0) 空闲唤醒问题；网络/Presence 协同不得复用该轮询行为或再增加常驻轮询线程。Rescue2 启动广播目的地址的全局广播回退问题仍按 3.16 记录处理。
- 本次只读核查未证明现场网络变化与某一条具体消息失败存在直接因果；接口/Path 的真实可达性仍需挑战、收发及设备日志证据，不按 IP 段、接口名或单条日志臆断。

**状态边界**：本节只记录架构原则与源码核查结果，不表示双维 Presence/Network 协议或运行时代码已实现；生产 runtime、协议、schema、依赖、workflow、PR/合并和部署均未改变。生产分支只接受本治理文档更新；候选继续用于后续测试契约与实现。Stage 0 仍为 IN_PROGRESS / NOT PASSED / NOT EXIT。


## 3.19 事件驱动端点互通与智能选路、按需发现原则（2026-12-12）

本节将 3.16–3.18 的身份、Lease、Presence 与双维网络感知原则落实为路由目标：充分利用网络变化和运行时事件，在协同节点之间互通必要的端点/Path 候选信息，基于本地实时证据智能选择路径，以减少无效主动扫描、广播和资源消耗。发现不是路由的常态驱动器；有效的端点目录、路径状态和事件增量应承担主要工作。

### 目标闭环

事件感知 → 本地网络/Path 快照 → 端点与 Path 增量互通 → 候选路径评估 → 选择当前最佳路径 → 必要时定向挑战/验证 → 失败切换与恢复 → 最新状态同步。

### 端点信息模型与互通边界

1. 端点不等于设备身份。稳定 Peer ID 归属设备；Endpoint 属于某个 Peer 的某条 Path，并绑定 Path identity/fingerprint、地址族、地址/端口、接口或网络 scope、来源、观测时间、有效期及 Path Generation。
2. 端点信息分级：主体自报候选、第三方观察候选、本地实际收发/挑战验证端点。必须保留来源和证据级别；第三方提供的地址只能帮助生成候选，不得直接成为已认证路由。
3. 同一 Peer 可同时拥有多个 endpoint/Path；同一 endpoint 也可能因 DHCP、漫游、VPN 或接口变化而失效/重建。不得用“每 Peer 一个 IP”覆盖多 Path，也不得因一个 endpoint 失效就删除 Peer 身份或宣告设备离线。
4. 只向已知且有协同需要的节点传播最小必要端点信息。按需携带可达 scope、Path 能力和有限期 endpoint 候选；SSID、完整接口清单、网关及其他隐私字段默认不传播。接收端按来源、有效期、scope、generation 和自身网络快照筛选。
5. Endpoint 候选可经 Presence/Network 增量传播，但 route authorization 必须本地完成：当前 Listener/Socket/Path 可用、nonce-bound challenge 与 Peer 身份匹配、generation/lease 未撤销。通告 ACK 不是路径验证。

### 智能选路原则

- 先过滤硬约束：Peer 身份与消息 scope 匹配；候选未过期；本地存在兼容的活动 Path；地址族/接口 scope 可用；不使用 loopback、link-local、无效或已撤销端点；不使用过期 Lease 或旧 Listener generation 授权的新消息。
- 再按证据和代价排序：当前 generation 的近期双向收发/挑战成功优先，其次是当前有效 Lease 下已验证 Peer×Path；再次是近期成功但需复核的候选；最后才是主体或第三方通告的未验证候选。综合近期成功率、RTT/ACK 延迟、失败次数、Path 稳定性、切换成本和验证成本，选择当前最佳路径。
- 不以默认 Internet 网络、单一接口优先级或 IP 数值大小作为 LAN 路由的唯一依据。默认网络变化若未改变 LAN Path 可达性，不应强制切换 LAN 路由。
- 对多条已验证路径保留有限备用顺序；主路径失败时优先切换到仍有效的已验证备用路径。仅当无可用验证路径时，才对最有希望的候选做有界定向挑战；不要同时挑战所有候选或重新全网扫描。
- 路径评分采用有界、可解释的轻量策略，避免复杂黑盒/高频探测。只有真实消息 ACK、挑战结果和必要的低频抽样才能更新质量；Presence/Network Notice ACK 不作为 RTT 或端到端可达质量证据。
- 对消息级 pinned endpoint、分片重传与 Outbox 保持既有有限窗口语义：新消息按当前有效路由选择；已开始消息仅在其消息级证据和投递窗口内遵循既有补发规则；新 Path 验证成功后按明确迁移规则切换，不用历史地址作为普通新消息回退。

### 事件触发与减少扫描

- 触发快照差异和路由重评估的事件包括：NetworkCallback/接口快照变化、Path 新增/丢失/恢复、Listener READY/REVOKED、Peer Challenge 成败、消息 ACK/超时、服务启动/正常退出、已知 Peer 状态变化。
- 同一底层变化由 generation、fingerprint 和事件合并器去重；仅当快照语义变化或路由证据变化时才重算受影响 Peer/Path，不全量刷新无关 Peer。
- 优先定向复用当前已验证路径；未知设备发现仅在没有有效目录/候选、网络 scope 新增或必要核验时触发，使用已有有界发现机制。
- 无变化、无活跃 Peer、无待办队列时不进行周期扫描/广播；不为每个 Peer 创建线程。待办重试采用单例事件调度、持久化 deadline 和退避；空闲时真正休眠。
- 网络变化后先快速保留仍有效的路径，再增量添加/验证新路径；避免先清空全部路由再扫描重建。仅撤销被证据确认失效或 generation 已失效的路径。
- 路径切换应对消息发送透明；在有效备用路径存在时不得要求用户重发。没有任何可用路径时，消息进入既有有界队列，恢复后自动按最新路由恢复发送。

### 独立自治与验收

Android、server2、Rescue2 各自维护端点候选、Path 证据、评分、待办队列和调度器；共享版本化协议语义，不共享数据库内部状态、线程、运行时对象或启动依赖。任一端独立运行时仍能发现、验证并维护本地路由；协同通告仅加速状态与候选互通，不能成为服务运行前提。

验收至少覆盖：同 Peer 多 Path 并存；Wi-Fi 丢失而热点仍通；默认网络切换但 LAN 未变；VPN/Cellular 与 LAN 并存；同网关漫游和 DHCP 地址变化；端点候选过期/乱序/第三方来源；主路径失败后备用路径无用户干预切换；候选验证失败不污染有效路由；网络稳定静置时零高频扫描/广播；单个事件只重评估受影响路径；无可用路径时队列恢复；Android↔Android、Android↔server2、Android↔Rescue2 独立及协同运行。

**实施边界**：本节为治理目标与验收契约，不表示智能选路已实现。实施前须审计 Android Peer×Path Registry 与 Python 单 Peer 持久化 endpoint 的差异，避免把 Python 的单 endpoint 存储直接当成最终多 Path 模型；先定义跨端协议/测试，再按最小兼容步骤实现。生产 runtime 继续冻结，候选分支实施，Stage 0 仍为 IN_PROGRESS / NOT PASSED / NOT EXIT。



## 3.20 多端点增益与有界决策复杂度原则（2026-12-12）

本节补充 3.19 的核心目标：**端点越多，应带来越高的可达性、可靠性和自动恢复能力，而不是更高的选择复杂度、探测开销或用户操作成本。** 端点增长是系统获得更多机会，不是要求系统逐个尝试或要求用户参与选路。

### 设计约束

1. **候选可以丰富，验证和活动路由必须有界。** 候选端点目录可保存多个来源、多个 Path 的有限期线索；验证调度按收益/成本选择少量最有希望的候选；当前活动路径和备用路径保持小而有序。不得因候选数量增加而同时挑战全部端点、为每端点创建线程或扩大周期扫描。
2. **选择由系统完成，用户不选 IP。** 正常发送只面向当前有效路由；主路径失败时优先切换已验证备用路径；没有可用路径时进入既有有界队列并按事件恢复。除诊断界面外，不把接口、IP 或 Path 决策暴露为用户操作。
3. **端点增量不得扰动已有成功路径。** 新候选到达只增量登记和必要验证；不因候选数量、到达顺序或默认网络变化而清空有效路由、重置 Peer 身份或引发无依据的主路径切换。
4. **采用简单、可解释、有滞回的选择策略。** 先执行身份、Scope、有效期、Path/Listener/Generation 等硬约束，再按少量真实证据分级：近期双向成功、有效挑战/Lease、ACK 延迟与成功率、连续失败、路径稳定性及切换/验证成本。避免初期引入黑盒权重模型；只有新路径的预期收益足以覆盖验证和切换成本时才迁移，防止路由抖动。
5. **质量证据必须来自真实通信。** Presence/Network Notice 的送达或 ACK 只证明控制消息处理，不证明聊天端到端质量；不得据此提升路径等级。真实 Peer Challenge、聊天 ACK、socket/Listener 错误及当前 Path 证据分别记录。
6. **资源消耗不得随候选数量线性增长。** 使用单例事件调度、事件合并、局部重评估、持久化 deadline、退避和有限备用集；静置无事件、无待办时真正休眠。不得按 Peer/Endpoint 建线程、定时器或高频轮询。
7. **端点多样性必须改善容错。** 一条 Path 失效只降级该 Path；主路径失效优先切换已验证备用；网络恢复先保留仍有效路径，再验证新路径。不得把单端点失败等同设备离线，也不得把历史 endpoint 作为新消息的隐式回退。
8. **各端自治、协议语义一致。** Android、server2、Rescue2 独立维护候选、质量证据、活动/备用路径和调度器；不共享数据库、线程或运行时依赖。端点更多不应导致跨端必须同时在线才能完成本地发现和发送。

### 核心验收指标

- 增加候选端点但当前有效路径不变：不触发无关路由切换，不中断正在工作的通信。
- 候选数量增长：挑战数量、并发度和待办队列始终受明确上限约束；不出现全量并发探测。
- 主路径失效且备用路径有效：无需用户操作即可切换，消息不要求手动重发。
- 新路径质量略有波动：不发生主备频繁来回切换；达到明确收益/失效阈值才迁移。
- 网络静置：没有按端点数量增长的扫描、广播、线程或定时唤醒。
- 多端独立运行：即使其他进程不存在，本端仍能发现、验证并使用本地有效路径。

**实施判断**：优先做候选池与活动路由分层、验证预算/退避、主备切换和滞回；不以新增复杂评分框架或全量多路径探测作为完成标准。所有改造必须证明比现有方案更少的无效探测、更高的通信成功率和不低于原有的稳定性。生产 runtime、协议、schema、依赖、workflow、PR/合并和部署不因本节改变；候选实施，Stage 0 仍为 IN_PROGRESS / NOT PASSED / NOT EXIT。


## 3.21 LAN P2P / TrackingService 联合治理实施批次（2026-12-12）

### 当前事实快照

- 生产权威分支 `feature/lan-p2p-v2-only` 写入前 HEAD：`2d8a24c8b90a6e7dc9aca28d9b806e840cc3acd2`；本批生产 runtime 保持冻结。
- 当前隔离候选：`test/trackingservice-network-snapshot-extraction-20261212`，HEAD `e0e4a1f7b46e09bb47a313fa5ff2534f518637f8`。
- 候选 Actions Run [48953826655](https://github.com/shua00/rebackmyphone3/actions/runs/48953826655) completed/success：Python、Windows Socket Binding、server2 Windows lifecycle、Rescue2 Windows/Ubuntu、三节点模拟 Windows/Ubuntu、Armbian minimal package 等 9 个 Jobs success；Android build Job 为 skipped。该 Run 不是 Android 本轮构建证据，也不是现场验收。
- 候选相对生产分支 compare 状态为 diverged，merge-base `3f48995e857212dd42b94063f9e2e398511f8161`，ahead 636 / behind 8；差异涉及大量既有 runtime/test/docs/workflow 文件，并包含 DialerReceiver 等非 LAN 变更。不得直接合并或把该候选整体视为本批最小差异；后续只按明确文件/提交范围审查和验证，保留其现有 CI 证据的精确 SHA 边界。

### 本批目标

在不降低既有定位、keep-alive、聊天持久化、ACK、悬浮留言隔离和服务自治能力的前提下，集中解决现场已反馈的 Android 互发/重复发现、三设备发现与 server2 群发漏收、Python 目标资格和恢复调度问题。Android、server2、Rescue2 必须各自独立可运行；协同只提升发现速度和路径信息，不构成启动或通信依赖。

### 已固定的对象与资格边界

1. Peer Directory：稳定设备/服务身份及其状态，不直接授权网络发送。
2. Endpoint Candidate Pool：来源、Path、scope、generation、观测时间和有效期明确的候选线索，不直接授权新消息。
3. Verified/Active Routes：必须绑定当前本地 Path、Listener/Socket、Generation、Peer Challenge/Lease 与真实收发证据；活动/备用集合有界。
4. Message Recipient Snapshot：消息创建时冻结目标身份；DIRECT 不扩张；GROUPCAST 仅在明确、持久化且有界的发现准入窗口内接纳新成员。网络变化不得静默改变已创建消息的收件人。
5. 新消息只使用当前有效路由；已有消息仅按该消息自身的尝试端点证据、目标状态和有限恢复窗口补发。历史 endpoint 不能因存在于 Peer 快照而自动成为新消息的发送授权。

### 实施顺序与验收门禁

- **批次 A — 资格与收件人契约（优先）**：先补 Android/Python 测试，覆盖新消息 vs 已有消息、active Lease vs suspect/expired Lease、DIRECT vs GROUPCAST、窗口到期、ACK 与目标快照不可变；确认 Python `send_outbox_to_active_peers` / `load_pending_fixed_targets` 的所有调用点，确保旧消息恢复语义保留而新消息不借历史 endpoint 获得资格。
- **批次 B — Android 发现与消息重试解耦**：围绕现有 `LanChatRetryPolicy`、Peer×Path Registry、Challenge 单飞和 30 秒 refresh/cooldown，增加 Service 级测试，验证有效 Route 上的 ACK 超时不会触发重复广播；只在 Route 缺失、Path/Listener 真变化或有界 refresh 到期时挑战。不得仅凭源码日志数量推断根因已修复。
- **批次 C — Python 多接口发现与群发可观测性**：核实 server2/Rescue2 每个有效接口广播地址、目的端口、send 结果和接收/认证/准入/ACK 阶段；明确 limited broadcast 仅在接口广播集合为空时 fallback。为 R4X 首轮漏收构造可区分 TX、网络到达、Listener RX、认证、收件人准入、ACK 回程的测试/诊断。
- **批次 D — 恢复资源与 Path 归属**：修复 Rescue2 空闲 worker 每秒唤醒；核实 Python 多接口入站 Path 归属的可移植方案，不以源 IP 猜本地接口；复用现有 Android NetworkCallback/Snapshot/Path Generation，不另建轮询或评分框架。
- **批次 E — 联合回归**：统一跑 Android 单测/Debug+Slim Release 构建、Python 全套测试、Windows Socket Binding、server2/Rescue2 生命周期、三节点模拟、Armbian package；再安排 ZTE/Note8/R4X 双向互发、群发、网络切换和静置资源现场矩阵。

### 复杂度与回归护栏

- 不新增第三方依赖；不增加每 Peer/Endpoint 线程、定时器或周期扫描；事件合并、单飞 Challenge、持久化 deadline、退避和有限备用路由优先。
- 不先引入 Presence/Network Notice 新协议或黑盒评分；现有 HELLO/Challenge/ACK/Outbox 语义稳定后再单独评估。
- 不因单 Path 失效清空 Peer 身份或仍有效的其他 Path；新候选不扰动成功路径。
- 保留消息去重、逐目标 ACK、消息级 pinned endpoint 有限补发、悬浮留言独立通道及现有 UI/定位/keep-alive。
- 任何候选 CI 通过都不能替代真机证据；Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

### 当前工作状态

- 工作：`AUDITING → IMPLEMENTING`（候选隔离范围）；本条是实施路线与门禁，不宣称代码修复完成。
- 验证：已有候选 Run #3371 仅为 Python/模拟/服务检查通过；Android build skipped；现场设备验证未完成。
- 授权：仅允许在既有隔离候选范围开展源码、测试和候选修改；不构成生产 runtime 同步授权。
- 恢复入口：先核实本文件最新 SHA、生产/候选 HEAD、当前 Actions Run，再从批次 A 的调用点审计和测试契约继续；禁止重复已完成审计或扩大到无关 INIT/Dialer 工作。


## 3.22 候选实施进展：新消息路由资格与 GROUPCAST 首发顺序（2026-12-12）

### 当前精确基线

- 本次写入前生产权威分支 HEAD：`23ff713e8b7312e81650935e9d5040d5d0a0c9a3`；本次仍只更新生产治理文档，不同步 runtime。
- 当前隔离候选分支 `test/trackingservice-network-snapshot-extraction-20261212` HEAD：`9dd2a3ca722819f0bd00943fc5ada35935d7cbad`。
- 候选 Actions Run [48959802700](https://github.com/shua00/rebackmyphone3/actions/runs/48959802700) completed/success：Python **696 tests passed / 2 skipped**；Windows Socket Binding、server2 Windows lifecycle、Rescue2 Windows/Ubuntu、三节点模拟 Windows/Ubuntu、Armbian minimal package 均 success。Android change detection success，但 Android build skipped（本批未修改 Android 源码）。

### 已实施的候选改动

1. **新消息发送资格收紧**：Python `send_outbox_to_active_peers` 首发路径改用 `load_active_pending_targets`，只向当前 active 且 Lease 未过期的 Peer 路由发送；历史 Peer 快照继续用于保留身份/固定收件人，不再直接授权新消息单播。
2. **长消息同等约束**：server2、Rescue2、独立 chat.py 的长消息分片首发均先取得当前有效目标路由，再进行单播分片；不再绕过短消息资格检查直接使用历史快照 endpoint。
3. **GROUPCAST 语义补齐**：Rescue2 的全体群发与独立 chat.py 的 all-known-peers 发送均保留创建时的固定收件人快照，同时允许本消息在明确的发现窗口内接纳新 Peer；DIRECT 的已知目标不因历史 endpoint 自动回退。
4. **修复 ACK/发现窗口竞态**：server2、Rescue2、chat.py 均先启动并发送本消息的有界 GROUPCAST 发现流，再向已知有效路由单播。避免已知 Peer 的快速 ACK 在发现窗口打开前改变 Outbox 状态，使未知 Peer 错过首轮群发。消息 ID、逐 Peer ACK、去重与固定收件人语义保持不变。
5. **窗口状态语义**：GROUPCAST 即使已知 Peer 全部 ACK，也可在有界发现窗口关闭前保持 `discovery_pending`；窗口到期后才统一结算为 delivered/pending/waiting_peers。测试按这一持久化窗口语义验证，不把“已知目标 ACK”误当成发现窗口已结束。

### 验证边界

- Run #3402 的 Python 全套测试为 696 passed、2 skipped；Stage 0 listener isolation 的自动化集成测试包含在其中并通过。
- 这不是 Android 构建证据，不是 ZTE/Note8/R4X 真机互发/群发证据，也不是现场网络切换和静置资源验收。
- Stage 0 仍保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`；生产 runtime 仍冻结。不得将候选 CI 通过表述为现场问题全部解决。

### 尚未完成的工作

- **Android 批次 B**：对照已有 `LanChatRetryPolicy`、Peer×Path Registry 与 TrackingService 真实调用链，验证 ACK pending 是否仍导致多余 `message-discovery` HELLO；增加 Service 级时序测试。当前候选没有 Android runtime 改动。
- **Python 批次 C/D**：继续核实每接口广播目的地址、发送/接收/认证/准入/ACK 分阶段诊断；解决入站 UDP 数据包本地 Path 归属的可移植方案；处理 Rescue2 空闲 worker 每秒唤醒与广播 fallback 边界。
- **现场验收**：ZTE、Note8、R4X 双向互发、首轮群发与 ACK、Rescue2/server2 独立运行及并存、Wi-Fi/VPN/热点/切网恢复、静置资源。
- 候选分支仍是隔离验证载体，差异范围大且含其他既有变更；不得整体合并。只审查本批目标文件和精确提交范围。

### 恢复入口

从候选 HEAD `9dd2a3ca722819f0bd00943fc5ada35935d7cbad` 与 Run #3402 继续；先完成 Android 批次 B 的测试契约，再处理 Python 多接口/恢复调度，不重复已通过的 Python 新消息资格与 GROUPCAST 顺序审计。生产 runtime 不动，Stage 0 状态不变。


## 3.23 Android 发现决策候选验证与诊断原因记录（2026-12-12）

### 精确验证基线

- 本次写入前生产权威分支 HEAD：`0e1793af88e15a8ebe4c6f1eba9a45fe990bba97`；生产 runtime 仍冻结。
- 当前隔离候选分支 `test/trackingservice-network-snapshot-extraction-20261212` HEAD：`16b5d593dc71b4e847730d8b65b0334a5c781e69`。
- 候选 Actions Run [48960227879](https://github.com/shua00/rebackmyphone3/actions/runs/48960227879) completed/success，所有 Jobs success：Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 成功；Python 696 tests passed / 2 skipped；Windows Socket Binding、server2 Windows lifecycle、Rescue2 Windows/Ubuntu、三节点模拟 Windows/Ubuntu、Armbian minimal package 均成功。
- Android Build 首次尝试遇 Maven Central HTTP 429；只重跑失败的 Android Build Job 后通过。没有更改依赖、仓库或构建配置。上传 Artifact ZIP digest：`d682efe91032c115a2067f4336075298cef7a5b3a961bbfbccadf807cb072354`（这是 ZIP digest，不是 APK 文件 SHA256）。

### Android 发现治理核实结果

- 生产当前 `TrackingService.java` 仍存在旧判断：未 ACK 的目标只要 `attemptCount > 0` 就可能请求 Peer discovery，即使已有新鲜 Peer Route。
- 隔离候选已使用 `LanChatRetryPolicy.shouldProbePeerRoute(routeFresh, verifiedAt, attemptCount, now)`：无当前有效 Route 时可立即探测；已有 Route 时，不因单纯 ACK pending/消息重试次数增加而重复广播；只有 Route 验证年龄达到 30 秒 refresh 门槛时才进行有界 refresh。Path/Listener/Generation 真正失效仍可立即恢复。
- 本轮增加最大自动消息重试次数下仍保护新鲜 Route 的边界测试；Android 单测与 Debug/Release 构建通过。
- 候选 TrackingService 的 `mode=message-discovery` 日志增加 `reason`、`routeAgeMs`、`retryAttempts`，原因分类为 `empty-recipient`、`route-missing`、`route-refresh-aged`。目的是用下一轮现场日志区分正常发现、Route 老化刷新与异常重复探测，不把 HELLO 数量直接当成根因。

### 验证范围与限制

- 当前只证明候选源码可编译、Android 单测通过及跨端自动化回归通过；没有安装到 ZTE/Note8/R4X，没有新的现场 HELLO/ACK 日志，也没有证明 12/12 现场的重复 HELLO 和 Android 互发问题已解决。
- 生产代码仍是旧版本；候选不整体合并。候选 Android 修改仍需在真机验证日志中的 reason 分布、实际 ACK 延迟和网络变化行为。
- Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

### 下一步

- 使用候选 APK 对 ZTE、Note8、R4X 做双向互发与 ACK 验证；按日志 `reason` 统计发现来源，确认新鲜 Route 上的 ACK pending 不再导致 HELLO 重复。
- 若仍有大量 `route-refresh-aged`，再评估 30 秒门槛和质量证据；若是 `route-missing`，沿 Path/Listener/Generation 失效链定位；若是 `empty-recipient`，核对群发收件人快照与发现窗口。不要先提高 cooldown 或删除发现能力。
- 后续 Python 多接口 Path 归属、Rescue2 空闲 worker 和三手机现场矩阵继续按 3.21/3.22 顺序推进。


## 3.24 LAN 多路径单监听回退修复候选与真实日志重新归因（2026-12-13）

### 精确候选与验证

- 本次写入前生产权威分支 HEAD：`a16a473c39485874e2ed3d4dc9026cf82307ea64`；本次仅更新治理文档，不修改生产 runtime。
- 隔离候选分支：`test/trackingservice-network-snapshot-extraction-20261212`；本批代码/测试 SHA：`201cebd251a00f7ec92199ca298c7a3bb6cde0ba`。
- 候选 Run [49072490064](https://github.com/shua00/rebackmyphone3/actions/runs/49072490064)（#3493）completed/success，10/10 Jobs success：Android `testDebugUnitTest`、Debug APK、Slim Release APK；Python **703 tests / 2 skipped**；Windows Socket Binding、server2 Windows lifecycle、Rescue2 reference model Windows/Ubuntu、三节点模拟 Windows/Ubuntu、Armbian minimal package 均通过。
- Artifact：APK ZIP `app-diagnostic-and-slim-apks`，ID `16659150464`，859,164 bytes；Armbian package ID `16658249637`，123,259 bytes。ZIP digest 不等于 APK 文件 SHA256；本轮未提取 APK 单文件 SHA。
- 本批仅改候选 3 个文件：`LanChatPathRegistry.java`、`LanAdaptiveRouteSelector.java`、`LanAdaptiveRouteSelectorTest.java`；相对本批起点仅 3 个提交、无其他文件差异。

### 已确认的路径选择缺口与候选修复

- 路由注册表本身按 Path Fingerprint 保存 Peer×Path；Listener 移除也只清除对应 Path 的路由。日志中的 Peer 路由失效提示来自兼容性 Peer 缓存清理，不能单独证明所有 STA/AP Path 被全局删除。
- 发现实际选择缺口：当 Unicast Listener 数量降为 1 时，旧单路径快路径只按 `preferredPath` 查找。若主路径刚撤销、`rescueSocketPathFingerprint` 暂时为空/仍指向旧主路径，而唯一存活 Listener 是 Secondary STA/AP 路径，选择器会返回 null，即使注册表仍持有该 Peer 在唯一存活 Path 上的新鲜 Route。
- 候选增加无路由列表分配的 sole-live-path 查询：优先路径不存在时，按唯一当前 Unicast Listener 的确切 Path 查找并返回绑定；仍校验 Listener 可用性、Route Lease 与 Generation。新增“主路径撤销、Secondary 唯一存活”回归测试，并更新单 Listener 错误首选路径测试。
- 该候选已通过 Run #3493 完整 CI；目前仅为自动化/构建验证，尚未安装到 ZTE、Note8、R4X，也未证明现场切网恢复问题已完全解决。

### Rescue2 扫描日志归因校正

- 源码调用链确认：`_probe_ips()` 只有 `scan_lan_devices()` 两处调用；`scan_lan_devices()` 仅由交互菜单的显式扫描入口调用。ARP 无命中时才枚举当前网段约 254 个地址并发探测，随后等待手机响应。
- 因此 Rescue2 日志中的约 253 个 candidate probe 属于旧式交互式设备控制/报告扫描的全网段 fallback，不是后台 P2P recovery worker，也不能据此推断服务在持续执行周期性 P2P 扫描。
- v2 recovery worker 的扫描是对持久化 Outbox/到期重试记录做数据库快照；正常空闲时等待事件或持久化 deadline。此前把 253 candidates 直接归因成后台发现风暴的判断需要更正。当前不调整扫描间隔，不删除现有手动工具。

### 尚未关闭的独立风险

- `lan_peers` 目前每 Peer 一行；`peer.ack` 路由提交与另一个 Executor 上的 `peer.hello`/`observePeer()` 可写同一行。`observePeer()` 遇到不同 endpoint 会重置 verified path/Generation/registry marker；若发生在 `upsertPeer()` 与 `markPeerRouteRegistryAdmitted()` 之间，后者会 CAS 失败。
- 当前 `registry_marker / cas_failed` 分支在 Path Registry 已接纳精确 Route 后仍直接 return，因而不执行 latch release 与 Outbox retry wake。该竞争窗口已由静态调用链确认，尚需确定性并发测试复现；不能把每次 CAS failure 都等同于 Path Registry 路由无效。
- 下一批单独处理：构造 peer.hello 与 peer.ack 交错写入测试，明确 Path Registry Route、单行兼容缓存与 challenge waiter 的提交边界；不与本批 selector 修复混合。

### 阶段与授权边界

- 生产权威分支 runtime 未改；本次只更新治理文档。候选不整体合并，不授予生产同步授权。
- 无新真机证据；Stage 0 继续 `IN_PROGRESS / NOT PASSED / NOT EXIT`。CI 成功不等于设备验证或 Stage 0 Exit。


## 3.25 Peer Route Registry Admission 与单行兼容标记竞争修复候选（2026-12-13）

### 精确候选与 CI

- 本次写入前生产权威分支 HEAD：`ec95f9eca7b92c911dcd25892ac7ad41e8e17d28`；本次只更新治理文档，不修改生产 runtime。
- 隔离候选最终代码/测试 SHA：`909f454d02095236f4b276ae276db234464d4dbd`，分支 `test/trackingservice-network-snapshot-extraction-20261212`。
- 候选 Run [49073326862](https://github.com/shua00/rebackmyphone3/actions/runs/49073326862)（#3496）completed/success，10/10 Jobs success：Android `testDebugUnitTest`、Debug APK、Slim Release APK；Python **703 tests / 2 skipped**；Windows Socket Binding、server2 Windows lifecycle、Rescue2 reference model Windows/Ubuntu、三节点模拟 Windows/Ubuntu、Armbian minimal package 均通过。
- Artifact：APK ZIP ID `16659032329`，860,435 bytes；Armbian package ID `16658339263`，123,259 bytes。ZIP digest 不等于 APK 文件 SHA256；本轮未提取 APK 单文件 SHA。
- 中间 Run #3494 曾被旧 Python 源码契约测试拦截：它仍要求 `registry_marker` 必须作为挑战 admission failure。该断言与新语义不符，已更新契约测试；最终 Run #3496 在含运行时代码与修正后测试的精确 SHA 上全量通过。不是 Python 服务运行时失败。

### 竞争根因与候选修复

- `peer.ack` 由单线程 `lanChatControlExecutor` 提交；`peer.hello` 由独立单线程 `lanChatPeerExecutor` 调用 `observePeer()`。两者会并发更新 SQLite `lan_peers` 的同一个 Peer 行。
- `upsertPeer()` 写入已验证 endpoint/Path/Generation 后，如果另一条路径的 `peer.hello` 在 `markPeerRouteRegistryAdmitted()` 前观察到不同 endpoint/networkScope，`observePeer()` 会将单行记录重置为 suspect 并清空已验证路径字段，导致随后 marker CAS 返回 false。
- 这只说明 peer-wide SQLite 兼容提示没有提交；不等于已经通过 nonce challenge、并已写入 `LanChatPathRegistry` 的精确 Peer×Path Route 失效。旧代码却在 CAS false 时直接 return，既不释放 challenge latch，也不安排 Outbox retry wake。
- 候选将提交结果拆分：只有 marker CAS 成功才更新 peer-wide compatibility cache；若 marker 未提交，但原始 ingress context 仍 current 且 `findCurrentPeerRouteBinding()` 仍确认同一 Peer/Path/Socket/Generation/Endpoint，则保留该内存 Route、释放 challenge waiter 并唤醒该 Peer 的 Outbox。若 ingress 或 Path Route 已撤销，仍然 fail closed。
- 新增 `LanPeerRouteAdmissionPolicy`，明确 waiter completion 与 compatibility-cache promotion 两个不同准入条件；新增确定性交错测试覆盖 `upsertPeer → observePeer(不同 endpoint) → marker CAS failure`，同时确认原 Path Registry Route 仍 current。另有策略测试确保 marker 未提交不会阻断当前 Route 完成，但 stale ingress 或 retired Route 仍不能完成挑战。
- `lan_peers` 一 Peer 一行的 schema 保持不变；没有引入数据库迁移、额外线程、定时器或第三方依赖。该修复不把不同路径端点强行写入单一 peer-wide cache。

### 验证边界与下一步

- Run #3496 证明候选源码、Android 单测/Debug/Slim Release 构建及跨端自动化回归通过；不证明该 CAS 竞争已在 ZTE/Note8/R4X 真机复现或现场问题全部消失。
- 当前生产 runtime 未修改，候选不整体合并；Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 下一步以最终候选 APK 做真实 STA/AP/多网卡切换与 Peer 路由恢复验证；同时补齐 PC `server2` runtime log，与 Android/Rescue2 按 messageId、source endpoint、ACK 发送/接收时间线对齐，区分发送重试、ACK 丢失与 Path 变化。


## 3.26 源码头部与构建身份规范（2026-12-13）

- 新增专题规范：`docs/SOURCE_HEADER_AND_BUILD_IDENTITY_STANDARD.md`（ENG-SOURCE-IDENTITY-01）。明确 Source / Component-Version / Build / Runtime / Test Evidence 五类身份边界。
- 保留 `unify_headers.py` 双层头部、`extra_meta`、有限历史、备份恢复；保留 `BuildInfo.java` 的协议版本/人工标签职责及 Gradle GMT+8 构建时间生成；保留 RS/SV 独立版本与组件日志前缀。
- 登记组件简称：TS、BI、RS、SV、CH；架构职责简称：LH、RG、DG、AR。简称仅用于工程索引和日志，不替代正式类名、路径或协议字段。
- 已识别待改进项：头部配置从 basename 迁移为仓库相对路径；静态全局时间不得冒充文件真实修改时间；工具需具备只读审计、显式写入、dry-run、幂等、路径精确备份/恢复和 fail-closed；Android/RS/SV/CH 逐步统一构建身份字段。
- 实施顺序固定为：只读路径清单与工具审计 → 头部工具最小改造 → Gradle/Android 与 Python 构建身份 → CI/证据绑定 → 独立运行及真机验证。
- 本规范记录不等于源码工具改造授权；本次未修改 runtime、tests、protocol、schema、dependencies、workflow 或部署。生产 runtime 继续冻结；后续实施在隔离候选范围，逐批测试并完成 CI。


## 3.27 源码头部与构建身份候选实施状态（2026-12-13）

- 隔离候选分支：fix/source-identity-header-safety-20261213；候选 HEAD：e9420117c5cfce9af27e608e56b28cff7d2b770c。生产权威分支未合入候选运行时代码。
- Batch 1–3：24 个头部配置目标全部存在；配置键已采用仓库相对路径；工具默认只读 audit；显式 dry-run/apply 使用逐文件 manifest；路径、备份、恢复、符号链接和原子写入安全测试通过。未创建逐文件变更 manifest，未刷新 24 个文件头。
- Batch 4：Android Gradle/BuildInfo/TrackingService 已接入 git_commit、build_dirty、build_time_gmt8、config_fingerprint 与 runtime_instance_id；RS/SV/CH 各自输出相同字段，构建元数据通过 DF_BUILD_* 环境变量注入，缺失时输出 unavailable。
- 候选 Run #3525（Commit f67483046157f530888e25925860d130a6fd349b）完整成功；Android Artifact 16661328506。Debug APK SHA-256：c80d15d7030437769489eda28324a66bed4b46150d7c4082f7da4f98a3de9763；Slim Release APK SHA-256：1195e6da824b3d9bb31ef89c6515767bf7e8f31fa3908a88f84fcd57978937b。哈希来自 APK 单文件并与 artifact 内身份清单核对一致。
- 候选 Run #3530（HEAD e9420117c5cfce9af27e608e56b28cff7d2b770c）完整成功：Python 721 tests / 2 skipped；跨平台 Socket、server2、Rescue2、三节点与 Armbian 任务成功。Android Build 因该提交未触及 Android 输入而按路径门禁跳过；Android 构建证据见 Run #3525。
- Batch 5 仍待完成：Windows/Termux/Armbian 服务实际启动身份日志核对、Android 真机运行身份日志、独立部署和旧版本兼容验证。没有 DF_BUILD_* 环境注入的 Python 进程会明确显示 unavailable。
- 不得将候选 CI 通过视为真机验收或生产合入。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT；生产 runtime 继续冻结。


## 3.28 源码身份候选最终 CI 更新（2026-12-13）

- 候选分支最新已验证提交：5b8925250353e11003a61cdd8f68030deee667d0（fix/source-identity-header-safety-20261213）。
- Run #3531 曾由实际启动日志测试发现 chat.py 缺少 re 导入；候选已修复，测试覆盖 RS/SV/CH 模块加载及身份日志输出。
- Run #3532（ID 49081154444）完整成功：Python 722 tests / 2 skipped；头部工具只读审计、Windows Socket Binding、server2 生命周期、Rescue2 Windows/Ubuntu、三节点 Windows/Ubuntu、Armbian 最小包均成功。Android Build 按路径门禁 skipped，原因是本提交未改动 Android 构建输入。
- 源码文件头未批量刷新，未部署候选服务，未生成新 APK。生产权威分支仅更新治理文档；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT，生产 runtime 继续冻结。



## 3.29 Python 构建身份清单与独立组件版本（2026-12-13）

- 生产权威分支本次仅更新治理文档；写入前 HEAD 为 c6d96785fbe2bfdc22588d9e7d87f7ea8b1aa23d。候选实现位于隔离分支 fix/source-identity-header-safety-20261213，HEAD fa7d90ce87bcaccc674827302475bbf78a8db4ca。
- 保留 RS、SV、CH 各自独立 BUILD_VERSION、协议版本与发布节奏；共享的是同一源码构建的 Git commit、GMT+8 build time、dirty 状态，不是组件版本号。
- 候选新增 build_identity.py 与 build_identity.json：逐组件登记版本、源码文件名和 SHA-256；运行时核对清单、组件版本及实际源码哈希，并输出 build_identity_status=verified/unavailable/invalid。
- Armbian SV 候选包包含共享读取模块与身份清单；SHA256SUMS 覆盖两者。没有修改数据库、协议、第三方依赖或生产服务配置。
- 候选 Run #3547（49084142740）完整 success：Python 723 tests / 2 skipped；Windows server2 生命周期、Stage 0 三服务隔离监听、Socket Binding、Rescue2 Windows/Ubuntu、三节点 Windows/Ubuntu、Armbian package、Android Debug/Slim 构建全部成功。Armbian Artifact 16663288238；Android Artifact 16663602718。详细 SHA256 和身份字段见 SOURCE_HEADER_AND_BUILD_IDENTITY_STANDARD.md §9.6。
- Batch 5A 仅完成候选自动化闭环；Windows/Termux 清单生成与部署入口、RS/CH 独立交付包、Armbian/Windows/Termux 现场启动核对仍未完成。没有部署或重启 PC 服务，没有候选服务现场运行证据。
- 候选未合入、未部署；生产 runtime 继续冻结。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。下一步为 Batch 5B：补齐 Windows/Termux 的构建身份生成与独立组件启动/交付流程，再进行隔离现场验证。



## 3.30 Windows / Termux Python 构建身份生成器候选状态（2026-12-13）

- 生产权威分支本次仅更新治理文档；候选实现位于隔离分支 fix/source-identity-header-safety-20261213，HEAD 6a927db839ac344a77f39b84e5241a68294ed364。
- 新增 tools/generate_build_identity.py，统一从 Git HEAD、工作树状态和 GMT+8 时间生成 build_identity.json；逐组件登记 RS/SV/CH 的独立 BUILD_VERSION、源码路径和 SHA-256。生成器拒绝非 Git 工作区、Commit 与 GITHUB_SHA 不一致及无效构建时间；原子写入并排除自身输出文件对 dirty 检测的干扰。
- Armbian package builder 已复用同一生成器；Windows workflow 增加 generator 专项测试。候选 Run #3554（49085054851）完整 success：Python 726 tests / 2 skipped；Windows identity generator 3/3；Windows server2 lifecycle、Socket Binding、Rescue2 Windows/Ubuntu、三节点 Windows/Ubuntu、Armbian package、Android Debug/Slim 均通过。
- Armbian Artifact 16663808515；包内 ZIP SHA-256 f63df9cfdbbd7b2c6ff6737893027e0b05f5a97ad6334738b18f909f8e1a9746。Android Artifact 16663927188；Debug APK SHA-256 11fc22a95735f9f24dcd5e548502c098a0dff527d326ee3dcca6a67113c99dee；Slim Release APK SHA-256 e24fa940fe7b2f28c2b84c65aba85e00c70d90c03fccd2c1c66ecf7402aa05f2。详细构建时间与 Commit 见 SOURCE_HEADER_AND_BUILD_IDENTITY_STANDARD.md §9.7。
- 新增 docs/PYTHON_SERVICE_BUILD_IDENTITY.md，记录 Windows/Termux 生成命令、独立组件升级规则、日志状态含义及部署安全边界。
- Windows Git/Python 自动化已验证；Termux 仍未在真实 Android/Termux 设备上运行，Armbian/Windows/Termux 现场部署也未执行；未启动、重启或更新现有 PC 服务。
- Batch 5B 候选自动化完成，不代表现场部署验收。候选未合入、未部署；生产 runtime 继续冻结，Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。下一步是 Termux 真实环境只读核对及独立候选目录验证，再验证 RS/CH 的独立交付方式。


## 3.31 RS / CH / SV 依赖闭包与独立打包边界（Batch 5C，2026-12-13）

- 本次只登记静态审计结果；候选分支 fix/source-identity-header-safety-20261213 HEAD 6a927db839ac344a77f39b84e5241a68294ed364。生产 runtime、workflow、依赖、端口、数据库 schema 和服务进程均未修改。
- 三服务的最小源码闭包：目标服务脚本 + build_identity.py + 配套 build_identity.json + lan_p2p_core.py + lan_p2p_network_paths.py。LAN 核心模块为标准库实现；源码 Python 基线为 3.10+。
- psutil 为网卡/广播枚举软依赖，缺失时服务仍可启动但多接口广播能力降级。RS 的 ADB/ip/arp/aapt 是可选运维工具；管理员身份模块依赖 cryptography 和 Windows DPAPI，不进入 Termux 基础包。
- CH 独立部署须显式 DF_CHAT_MODE=standalone；默认 auto 会在启动时探测 SV，proxy 模式依赖 SV HTTP/health。端口、DB、日志、数据目录矩阵和独立打包约束见 docs/PYTHON_SERVICE_BUILD_IDENTITY.md §5–6。
- 已识别数据拆分风险：RS 与 SV 同目录时默认共用 chat_dedup.sqlite3；分目录包会改变共享关系。SV 的 track_history.db 与 uploads/* 依赖当前工作目录，P2P DB 固定脚本目录，尚无统一数据根目录配置。安装器实施前必须定义保留/迁移策略。
- 本批没有创建 RS/CH 安装包或安装器，没有执行部署/服务重启；没有完成 Termux/Windows/Armbian 现场验证。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT，生产 runtime 继续冻结。


## 3.32 RS / CH 最小独立包自动化完成（Batch 5D，2026-12-13）

- 候选分支 fix/rs-ch-minimal-packages-20261213，CI HEAD 68fbbff1767b6690e71161d025cc48ac96414ced。新增 RS/CH 通用包生成器、包完整性/可重复性测试和独立 CI job。
- 两个包分别只包含自身服务脚本、build_identity.py、lan_p2p_core.py、lan_p2p_network_paths.py、匹配的 build_identity.json、DEPLOYMENT_README.md、manifest.json、SHA256SUMS；不包含另一服务、数据库、日志、上传数据、密钥或外部工具。CH 说明明确要求 DF_CHAT_MODE=standalone。
- Run #3556 / 49086702054：10 jobs success，Android APK job 按路径门禁 skipped；Python 729 passed / 2 skipped；RS/CH 包精确文件集、hash 校验、可重复构建与 artifact 上传通过。RS ZIP SHA256 7ead35297dc41cd9f75a44efb00c8d3ff4a45ed1bfd7a791f73bde633d5ca7e7（Artifact 16664214047）；CH ZIP SHA256 6fd5ab8214b6e871c8bc8a33a506b1945b5c28622f2ad466b021d44e47ebb69b（Artifact 16664986141）。
- 本批未安装/部署/切换服务，未迁移任何数据库，未修改服务运行逻辑或端口。候选包不合入生产；现场 Termux/Windows 验收未做。RS/SV 历史 dedup 数据共享迁移及 SV 数据根目录另行处理。Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT，生产 runtime 冻结。


## 3.33 Batch 5D 最终候选复验（2026-12-13）

- 最终 RS/CH 包候选 HEAD 18cd10fd36e9cdbd7841e4c64be01c010e0cd7dd；Run #3558 / 49087003186：10 jobs success，APK job 按路径门禁 skipped；Python 729 passed / 2 skipped。
- 最终 RS ZIP SHA256 a7ca4b2a969ae5e09d9b8e52bd4ba940adb99806678a711e32cb81c16b05db1f（Artifact 16664083730）；CH ZIP SHA256 6c44c51fc357b7878e1eea23f6c4ee2be8551b1ae4fee03070d3e48388f99aaf（Artifact 16664851611）。
- 复验明确 RS 最小包不包含 Windows DPAPI 管理员身份 helper / cryptography，因此此可选功能在该包中不可用。现场部署未做，候选不合入生产；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT，runtime 冻结。


## 3.34 RS / CH 临时目录启动验收（Batch 5E，2026-12-13）

- 候选分支 fix/rs-ch-minimal-packages-20261213，HEAD d6da312fadd9bab9fa4c7d2179cf32de69b2ad22。RS 与 CH 最小包分别在全新临时目录中启动，使用独立 DB、日志和端口。
- RS HTTP /ready 通过；CH 强制 standalone 并将 SV endpoint 指向不可用端口，/ready 仍通过且 proxy_mode=false；两个服务均记录 build_identity_status=verified。
- SIGTERM 后进程退出，TCP listener 不再接受连接，UDP socket 可重新绑定。Run #3561 / 49088120286：10 jobs success，Android APK job skipped；Python 729 passed / 2 skipped；RS/CH startup/ready/identity/shutdown 和 Armbian SV package job 均成功。
- RS/CH ZIP 与 Artifact SHA256、构建时间及下载入口见 docs/PYTHON_SERVICE_BUILD_IDENTITY.md §8。Run #3560 首次失败是 TCP TIME_WAIT 检查误判，修正探测后 Run #3561 通过。
- 本批只验证 Ubuntu CI 临时目录；Windows PC、Termux、Armbian 现场部署仍待验证。未部署、迁移数据库或重启服务；候选未合入生产，runtime 继续冻结，Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


## 3.35 端点网络认知与跨路由通信演进方向（2026-12-13）

- 已将跨路由通信、端点网络知识、拓扑认知、可组合通信方法和网络模型补丁的讨论收敛并纳入 [统一网络感知与自适应路由架构 §9](UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md#9-端点网络知识拓扑认知与模型适应后续架构方向)；该专题文档是设计细节的唯一承载处，不另建平行架构文档。
- 保留的原则：网络环境采用多来源、带时效的事实描述；Peer Identity、Network Position、Endpoint Capability、Path Reachability 分离；通信方法按条件组合；路径可达性必须由指定 Peer×Path 上的认证双向验证证明；已验证 LAN 快路径优先；知识/策略层不得绕过现有 Registry、Lifecycle、Generation、Lease、Dispatch Gate 与业务可靠性边界。
- 对“常见网络模型”的修正：不建立互斥的固定模型枚举。网络模型库仅作为可重叠拓扑模式和识别规则，不能由 SSID、IP、CIDR、接口名或单次探测结果推断可达。
- 对“智能选择”的修正：初期采用确定性、可解释的规则与真实观测；样本不足时不做复杂加权评分，不引入在线机器学习。
- 对“快速学习”的修正：Network Model Patch 仅是受控、版本化、可验证、可回滚的知识/策略增量；不下载执行任意代码，不改变身份认证、Listener 生命周期、ACK/Outbox 或路径授权。
- 跨子网直连、主动出站会合、UDP NAT 穿透、协同桥接和服务器中继均列为后续研究能力；必须分别验证网络前置条件、安全授权、隐私、资源/费用和失败边界，不承诺 NAT 打洞普遍成功。
- 当前优先级不变：当前 LAN P2P v2 普通 LAN、STA/AP、多路径生命周期和真机稳定性收敛优先；新方向不阻塞现有 P0，不授权生产运行时代码、协议、数据库、依赖或部署变更。
- 本次仅更新架构原则和治理索引；无代码修改、无 CI、无真机测试。后续如进入设计冻结或实施，须遵守 Stage 0 → Framework Design Freeze → Implementation 门槛，并另行明确阶段授权。


## 3.36 LAN P2P 三设备统一基准测试与机制价值台账（2026-12-13）

- 新增 [LAN_P2P_THREE_DEVICE_BASELINE_AND_MECHANISM_VALUE_LEDGER.md](LAN_P2P_THREE_DEVICE_BASELINE_AND_MECHANISM_VALUE_LEDGER.md)，作为研发价值审计后的执行方案和机制价值台账唯一承载文档；不另建平行总控。
- 统一 A/B/C 三设备（ZTE A2023BH / Redmi Note 8 / Redmi 4X）Baseline/Candidate 测试流程，覆盖三节点发现、六个有向消息方向、普通/8700-byte 长消息、逐目标群发、无 Internet Wi-Fi、热点、网络断开恢复、AP/地址变化、VPN、空闲资源与 24 小时稳定性。
- 明确 Baseline/Candidate 必须固定 commit、APK SHA-256、设备和网络条件；每场景最低重复次数、指标定义、硬性失败、相对退化判定和证据包格式。禁止清库、清队列、重装掩盖问题；PC 服务若参与必须使用隔离进程/目录/端口/数据库。
- 机制台账按 KEEP、KEEP / SIMPLIFY、VALIDATE、DEFER、REJECT 分类；当前保留 Peer Identity、Peer×Path、Generation、Lease/Owner、Dispatch Gate、ACK/Inbox/Outbox 核心机制；NetworkCallback/Snapshot、Listener churn、Discovery 负载、Secondary-only egress、Python 旧版兼容性列为需要验证；跨子网/NAT/Relay/在线学习暂缓。
- 当前状态：PLAN READY / FIELD BASELINE NOT RUN / NO CODE CHANGE AUTHORIZED。文档建立不代表三设备测试已执行，也不代表任何候选安装、生产合并或部署授权。


## 3.37 Unified Android 候选分支筛查与整体回归准入审计（2026-12-14）

- 本节覆盖旧 Android 分支移植线的后续执行顺序：分支价值筛查已完成，停止向 unified 候选重复搬运旧实现；当前唯一 Android 候选为测试分支 `test/lan-multipath-unified-repair-20261213`，HEAD `14384774665ea2c2c122d82b6fde7b9c01d245e6`，Run #3708 / `49257463442` 10/10 jobs success。
- 已完成的准入审计批次：
  1. Path Plan readiness 与 Path Lifecycle Snapshot 在同一 Path Write Gate 事务中发布；不完整快照保留上一完整计划；完整空计划与 not-ready 分离。
  2. Path Identity / Path Generation / Snapshot Fingerprint / Resource Lease ID 分离；路径移除后再出现获得新 Generation；Snapshot-only 更新保留 Generation，但要求替换具体 Listener 资源。
  3. Listener Runtime 的 Lease 和 receive-loop Instance 使用精确对象身份 compare-and-remove；旧 finally 不得移除替代者。Primary pre-attach generation handoff 有 Service 级确定性测试。
  4. Listener retry 采用单个 identity-tracked Runnable；取消后已出队旧 Runnable 无法恢复身份；Listener 已运行时抑制旧 Retry；Service destroy 清除 pending retry。
  5. 普通消息 Inbox 幂等、ACK 丢失重发、接收端重启去重；分片消息的元数据/摘要校验、部分缓存重启恢复、Inbox commit 前禁止 final ACK、commit 后清理缓存、Path B completion probe 重 ACK，均有测试映射。
- 关键测试索引：`TrackingServiceLifecycleTest` 的 `primaryPathPlanReadinessRequiresCompletePublicationAndResetsWithService`、`pathGenerationChangeBeforeWorkerAttachCompletesPrimaryHandoff`、`cancelledDequeuedPrimaryRetryCannotActOrRestoreItsIdentity`、`serviceDestroyCancelsPendingPrimaryListenerRetry`、`twoServiceEndpointsCompleteChatMessageAckOverRealUdpAndIndependentSqlite`；`LanChatFragmentReceiveCoordinatorTest` 的 `pathRetiredImmediatelyAfterInboxCommitUsesSecondPathCompletionProbe`、`sameMessageArrivingOnSecondPathReusesInboxAndReturnsFinalAck`；`LanChatStorePersistenceTest` 的 `concurrentOrdinaryCrossPathCopiesCommitOneDurableInboxRow`；`LanChatAckIngressReceiptTest` 的普通/分片 Receipt retirement 测试。
- **未发现明确 runtime defect；发现一项 Android 集成覆盖缺口：** 尚无三独立 Android Service 的完整真实发现、三节点 fanout、各自 Inbox commit、ACK 汇总测试。Python 三节点模拟器和 Android 双 Service UDP 测试不能替代这一证据。
- 下一批只设计并实现这一项确定性 Android 三 Service 集成测试，尽量复用现有 `TrackingServiceLifecycleTest` endpoint fixture / Service test helpers，避免新增重复 Harness。测试应覆盖每个接收方独立 ACK、一个 ACK 丢失后的目标级恢复、固定 recipient snapshot 不扩张、重复消息不重复入箱；若不能通过真实 discovery ingress 建立 Peer×Path route，必须明确标注该边界，不将手工注入 Route 伪称完整发现。
- 本次审计只读，无源码/测试/协议/schema/依赖/workflow 修改；没有创建 PR、合并生产、安装 APK 或执行真机测试。完整专题证据与后续结果追加在 `LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 文末；分支筛查明细见 `REPOSITORY_BRANCH_REGISTER.md` §7.18。




## 3.38 Android 三 Service 发现窗口、群发与 Secondary Path 准入测试（2026-12-14）

- 当前唯一 Android unified 候选仍为测试分支 `test/lan-multipath-unified-repair-20261213`，最新 HEAD `250692818e6b4a14540401f483d94e634b693565`。相对上一审计基线 `14384774665ea2c2c122d82b6fde7b9c01d245e6` 增加 6 个 test-only commits；只修改 `TrackingServiceLifecycleTest.java`，+439/-0，无 Android runtime、协议、数据库 schema、依赖或 workflow 变更。
- Run #3714 / `49271511176` 精确匹配该 HEAD，10/10 jobs success。Android `testDebugUnitTest`、Debug APK、Slim Release APK，以及 Python、Windows Socket、Linux/Windows 三节点模拟器、Rescue2、Armbian 最小包全部通过。Android Artifact `16743166590`（881,920 bytes）；Armbian Artifact `16743476169`（123,259 bytes）。
- Android Service 级新增覆盖：
  1. A/B/C 三个独立 `TrackingService`：A 将同一个 broadcast-style discovery nonce 分发给 B/C；两个 Peer ACK 必须在同一 pending challenge window 内分别完成 Peer×Path route admission；B/C 各自完成 directed challenge reciprocal ACK。
  2. A 固定收件人快照向 B/C 群发；分别验证目标身份、独立 Inbox durable row、独立 ACK 和逐目标 Outbox 收敛；两个目标均 ACK 后才允许消息完成。
  3. A 没有 Primary Listener Lease 时，已规划的 Secondary Listener 仍以自己的 UDP Socket/Lease 发出 HELLO，并在 Secondary fingerprint 上完成双向挑战和 route admission。
  4. `scheduleSecondaryPathPeerHellos()` 在当前 Plan/Instance/Lease 上实际发出新 nonce；对端 ACK 回到该 Secondary Listener 后释放 challenge waiter；已验证的 Peer×Path route 抑制冗余 directed challenge。
- **证据边界：** 同一 discovery nonce 通过两个独立 UDP 目标端口分发，验证多 Peer ACK 收集语义，但不是物理 L2 broadcast；Secondary Path 测试用本机接口地址的单播目标验证 Socket/Lease/协议链，不证明 Wi-Fi STA/AP 二层广播、Android Network 绑定、VPN 切换或 OEM 行为。没有真机测试。
- Harness 纠正：Robolectric 多 Service 默认共享应用 Preferences，异步 Listener 线程会把对端 ID 误读成本机 ID。Secondary Listener 测试使用 `IsolatedIdentityTrackingService` 为每个 Service 隔离 Preferences namespace；这是测试夹具隔离，不是生产身份逻辑修改。Run #3711 的该问题已由 Run #3712 验证修正。
- CI 环境记录：Run #3713 attempt 1 曾因 Maven Central 对 Robolectric Android artifact 返回 HTTP 429 而失败；未改依赖或测试范围，rerun attempt 2 成功。最终 Run #3714 在同一候选 HEAD 上 10/10 success。
- 当前结论：上述三个 Android 服务级覆盖缺口已由自动化 UDP/SQLite 测试补齐；本批未发现新的、可复现 runtime defect。候选仍处于隔离审计状态；无 PR、无生产合并、无 APK 安装、无真机测试。
- 下一步：继续审计实际 L2 broadcast 与多接口 STA/AP/VPN 路径变化、receiver selection 和无接收者恢复；物理网络与 OEM 验收仍需独立证据。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT，生产 runtime 继续冻结。


## 3.39 Device Finder 设备通信平台长期方向与分阶段路线图（2026-12-15）

- 新增唯一产品/架构路线图：[DEVICE_COMMUNICATION_PLATFORM_STRATEGY_AND_ROADMAP.md](DEVICE_COMMUNICATION_PLATFORM_STRATEGY_AND_ROADMAP.md)。本文承载长期产品方向、Chat/File/Command 业务分层、共享通信底座目标、Phase 0–4 远近程路线、短期执行批次、设计决策框架、机制价值治理和证据分级。
- 长期方向：Device Finder 逐步演进为以设备身份为中心、以真实可达路径为依据、以可靠业务协议为保障的去中心化设备通信平台；Chat 是首个验证业务，未来可共享通信底座承载 File Transfer、Device Command、State/Diagnostics Sync。
- 核心边界：共享 Peer Identity/Trust、Discovery Provider、Network Awareness、Peer×Path Route、Session、Route Selection/Recovery 和 Transport Provider；Chat、File、Command 分别保留业务协议、授权、持久化账本、ACK/幂等、重试和资源预算。统一路由不等于统一业务协议或 ACK。
- 当前短期主线仍为 LAN P2P 可靠性收敛：完成 #3830 候选发现退避一致性与长尾服务级验证，再按三设备基准方案建立真实设备 Baseline，并针对可复现问题做最小修复。候选 CI、Service/loopback 测试不能替代真实 L2/OEM/Android 真机验收。
- Phase 1 共享通信契约冻结、Phase 2 文件传输底座复用、Phase 3 跨子网/WAN/NAT/Relay 试验、Phase 4 多业务平台化均为阶段性远景，必须满足前一阶段退出条件后再启动；不按日历日期自动推进。
- 明确暂缓：通用 P2P SDK 大规模抽取、平行 NetworkManager/RouteManager/DiscoveryManager、NAT 穿透/DHT/Mesh/Relay 数据面、复杂评分/在线学习和一次性拆分 TrackingService。
- 治理边界：本次仅更新架构/路线文档和治理索引；不修改运行时代码、测试、协议、数据库 schema、依赖、workflow、部署或设备状态；未运行 CI、未安装 APK、未执行真机测试。Stage 0 → Framework Design Freeze → Implementation 门槛保持不变；本文不授予任何实施或生产同步授权。


## 3.40 QR / BLE / NFC 快速连接与文件传输扩展规划（2026-12-15）

- 新增 [QUICK_CONNECT_QR_BLE_NFC_AND_FILE_TRANSFER_ROADMAP.md](QUICK_CONNECT_QR_BLE_NFC_AND_FILE_TRANSFER_ROADMAP.md)，记录二维码、BLE、NFC 作为连接引导 Provider 的职责、安全边界、统一连接状态机、LAN 文件传输复用方式、复杂度比较及阶段验收。
- 规划顺序：LAN 可靠性收敛 → LAN 文件传输 → QR 短期邀请配对 → BLE 用户主动附近发现 → NFC 轻触引导 → 按需求评估 Wi-Fi Direct/Wi-Fi Aware/WAN。
- QR/NFC/BLE 只产生邀请或候选，不直接成为可信路由；设备身份认证、用户确认和 Peer×Path 双向验证不可省略。BLE 默认用于发现/控制，不默认承担大文件传输。
- 当前状态为 FUTURE DESIGN / NOT IMPLEMENTED AS A COMPLETE FEATURE。没有新增运行时代码、测试、协议、数据库 schema、依赖、权限或 UI；没有运行 CI、安装 APK 或进行真机测试。
- 当前唯一近期主线仍为 LAN P2P 可靠性、候选缺口验证和三设备真实 Baseline；Stage 0 → Framework Design Freeze → Implementation 门槛不变。

## 3.41 #3830 Secondary Path discovery backoff characterization（2026-12-15）

- 本批在隔离候选分支 `test/lan-p2p-log3776-recovery-20261215` 新增一项 Android Service/UDP characterization 测试；候选提交 `c01c018c87f461cc7fc6e2b36054279d161bf82a`，仅修改 `TrackingServiceLifecycleTest.java`，无 runtime 变更。
- 静态调用链显示：任一固定目标因无路由或 route refresh 到期而触发 discovery window 后，当前 Plan 的全部 Secondary Path 都会排入 HELLO；Secondary sender 不按每个 Peer 的 backoff 过滤。因此其他 Peer 的发现/刷新可能使仍处于 backoff 的离线 Peer 收到额外路径级广播。该不对称已记录，但完整 Outbox 长尾场景尚未复现，不能直接判定为已确认 runtime defect。
- Run [49497557686](https://github.com/shua00/rebackmyphone3/actions/runs/49497557686)：9/10 jobs success；Android build 在 Maven Central 下载 `jsr305-3.0.2.pom` 时收到 HTTP 429，Android 单测未执行、无 APK Artifact。未手动 rerun；本候选 Android 验证状态为 `NOT_VERIFIED`，不能写成 CI passed。
- 本批未创建 PR、未合并/同步生产 runtime、未安装 APK、未执行真机测试。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 本次生产权威分支写入前 HEAD 为 `822959b920bb63b5a77f844c174db3a290108391`；仅追加专题/治理文档，不改变生产运行时代码。
- 下一步：在真实 Outbox 调用链中验证 A 固定收件人 {B,C}、B 在线、C 离线/backoff、Primary+Secondary 并存的长尾时序；验证 B ACK 不清除 C backoff，C 恢复后原消息正确完成。未完成该测试前不改 runtime、不宣称缺陷已完全复现。


## 4.1 LAN P2P Phase 0 当前接续指针（2026-12-15）

- **唯一执行顺序及中断恢复协议：** 详见 [LAN P2P 实施进度 §2026-12-15 Phase 0 接续执行协议](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md#2026-12-15-phase-0-接续执行协议中断恢复权威记录)。新对话必须先读本总控，再读该专题协议，并重新核实 GitHub HEAD/Blob/CI/PR。
- **当前步骤：** Step 1 — #3830 Primary / Secondary Discovery backoff consistency validation，状态 `IN_PROGRESS`。现有候选 characterization 仅直接触发 Secondary path HELLO，不是完整 Outbox service-level 验证；候选 SHA `c01c018c87f461cc7fc6e2b36054279d161bf82a` 的 Run `49497557686` 为 9/10，Android build 因 Maven Central HTTP 429 失败，Android 单测未执行。
- **下一动作：** 从真实 TrackingService Outbox planner/retry/send 调用链建立服务级正负控制，区分合法 path 初始发现与离线 Peer backoff 期间被反复 Outbox retry 触发的 path-wide HELLO；Step 1 未完成前不进入 Step 2。
- **固定五步：** 1) #3830 backoff consistency；2) Online+Offline Peer long-tail service validation；3) ZTE A2023BH / Redmi Note 8 / Redmi 4X 三机 Baseline；4) 仅修复可复现问题并做候选全 CI + 前后对照；5) Phase 0 Exit Review。Step 5 未通过不得进入 Framework Design Freeze / Implementation。
- **生产门禁：** 生产 runtime 冻结；候选测试、CI、文档均不构成生产同步授权。不得提前实施 QR/BLE/NFC、文件传输、WAN/Relay 或平台抽象。
- **交付规则：** 每步结束必须报告结论、SHA、CI/测试证据、边界、未执行的生产/设备操作，并明确提示下一步唯一任务。


- **Step 1 复核更新（2026-12-15）：** 已确认真实 Outbox 调用链为 `retryPendingLanChatMessages → transmitLocalUdpMessage → transmitLocalUdpMessageInternal`。固定 Peer 缺路由受 peer backoff 控制；已有路由按 30s route age refresh；任一目标触发 discovery 后当前 Plan 的全部 Secondary Paths 发 path-scoped HELLO，且共享 discovery cooldown 为 30s。现有 UDP characterization 证实 C backoff 期间可发 path beacon，但没有从 Outbox planner 入口触发，故 Step 1 仅为 `CHARACTERIZATION_PARTIAL / SERVICE_LEVEL_VALIDATION_PENDING`，不判定 runtime defect、不修改代码、不进入 Step 2。唯一下一动作：补真实 Outbox planner 服务级测试并完成 Android 单测/精确 CI 证据。详见专题进度文档最新补记。


- **Step 1 最新接续（2026-12-15）：** 生产 HEAD 仍 `2c8ac97f`；隔离候选已前进至 `ea1bf32f89f6fd89c91db328dd8205d3d9152438`（较 `9300d97c` 领先 13 commits，全部仅修改 LifecycleTest，无 TrackingService runtime 修改）。真实 Outbox 服务级测试已写入，但最新 Run `49517374137` #3847 因 Python 三节点真实 UDP 长消息 ACK 位图/队列满失败，Android build 被依赖门禁跳过，`testDebugUnitTest` 未执行。Step 1 仍 `IN_PROGRESS`，不可宣布通过。下一动作：精确复核 Python 单测失败是否稳定，再独立取得候选 Android 单测结果；详见专题进度最新记录。


- **Step 1 复核补记（2026-12-15，Run #3847）：** 候选 Outbox 服务级测试源码已覆盖 Secondary Listener 独立 8888 Socket、真实 Outbox retry 入口、B chat.message、30s path cooldown、C peer backoff 与固定 B/C 收件人；但 Android 单测仍未执行。Python 失败已定位到 `BoundedPacketDispatcher`：`chat.ack` / `chat.fragment.ack` 共用默认容量 64 的单 worker ACK lane，满队列时 `put_nowait` 直接拒绝。真实三节点测试中 B/C 已收到完整长消息，发送端一目标 ACK bitmap 缺末位，日志有多条 ACK queue-full。当前为强相关根因线索，尚非唯一根因证明。现有 workflow 支持 workflow_dispatch，但当前 GitHub connector 无 dispatch 写入工具；不能把 rerun Python job 视为 Android 验证。Step 1 仍未通过；下一动作是隔离 ACK lane 容量/消费阻塞复现 + 通过可用 dispatch 权限触发候选 Android 单测。生产 runtime 冻结。


- **Step 1 追加（2026-12-15，候选 #3848）：** 三节点长消息失败原因为测试断言语义不正确：接收端完成分片持久化后以最终 `chat.ack(status=stored)` 确认送达；历史 fragment ACK bitmap 不保证在最终 ACK 前全部写入。接收端 tombstone 对重复尾片仍可重新发最终 ACK，提供最终 ACK 丢失后的恢复。仅修正隔离候选端到端测试断言，未改 runtime。Run `49532602775`：Python 727 tests OK（2 skipped），真实三节点长消息测试通过；Windows socket/lifecycle、三节点/Rescue2 模拟器、Armbian package jobs 均通过。Android build skipped（Python-only path）。Android `testDebugUnitTest` 仍需通过现有 workflow_dispatch 入口在候选 SHA `28956ee8` 上执行；当前 connector 无 dispatch 写入工具。Step 1 继续未通过/未退出，生产 runtime 冻结。


## 3.42 #3944 Route-refresh 广播的 Peer Backoff 结算缺口（2026-12-17）

- #3944 的 `TrackingService.java` 中，任一 pending 目标因 fresh route age 到期即可触发 message-discovery 广播；challenge window 结束后，miss finalizer 对该消息全部未 ACK 且无 fresh route 的固定目标调用 `recordMiss()`，没有检查每个目标 Peer 的 Backoff 是否仍未到期。
- 现场证据：ZTE 设备日志中同一 Outbox message `0d4591b4-17b3-4d12-a869-24726569a39a` 的 `route-refresh-aged` 窗口，在 15:01:41 再次将离线 Redmi_4X miss 从 7 推到 8、Redmi_Note_8 从 3 推到 4。代码与日志一致，确认存在“某 Peer 路由刷新触发广播，连带推进其他离线 Peer Backoff”的缺口。
- 证据不支持将所有 Backoff 阶梯异常归结为同一根因；也未证明同一 trace 对同一 Peer 重复调用两次 miss。Service 实例重建会重置实例字段 `lanPeerDiscoveryBackoff`，因此跨 Service start 的 directed_timeout / route_missing 不能误判为同一状态的双重记账。
- 仅只读审计及文档更新，无 runtime/test/workflow 变更，无 CI、安装、合并或部署。Phase 0 Step 1 仍 IN_PROGRESS / NOT PASSED / NOT EXIT；生产 runtime 继续冻结。
- 下一步：隔离候选增加 Outbox 服务级正负控制，验证 B 的 route refresh 不得推进处于 backoff 的 C；在测试与 CI 证据闭环前不改 runtime。


## 3.43 #4030→#4031 Peer Backoff 结算隔离修复与完整 CI 验证（2026-12-17）

- 在隔离候选 `test/lan-p2p-log3776-recovery-20261215` 中，新增 Outbox 服务级回归断言：当 B 的 route refresh 触发消息级 discovery window 时，处于 Backoff 且无 fresh route 的 C 不得被该窗口推进 miss。候选测试先在 Run #4030（ID `49924120856`）按预期失败，精确失败在新增断言，说明 #3944 的 miss 结算缺口已被测试复现。
- 最小候选 runtime 修复提交 `2257650b4175938f022fce70e0a88f8d5f086ca3` 仅修改 `TrackingService.java`：在 `recordPeerDiscoveryMissesAfterChallengeWindow()` 对每个 pending 且无 fresh route 的 Peer 先检查 `lanPeerDiscoveryBackoff.isDue(peerId, now)`；未到期则跳过 `recordMiss()` 并记录 `PEER_BACKOFF_MISS_SUPPRESSED` 诊断事件（含剩余延迟）；到期仍沿用原 miss 记账。未改变 60s/5m/15m 退避参数、广播频率、分片协议、Python 文件或数据库结构。
- 完整 CI Run [#4031](https://github.com/shua00/rebackmyphone3/actions/runs/49926050483)，ID `49926050483`，被测 HEAD 精确为 `2257650b4175938f022fce70e0a88f8d5f086ca3`，completed/success，10/10 jobs success。Android job 实际执行 `testDebugUnitTest` `assembleDebug` 及 `assembleRelease -PincludeDiagnostics=false`，均成功；Windows server2 lifecycle、Python、Windows Socket Binding、Windows/Linux 三节点模拟器、Rescue2 模拟器和 Armbian 最小包验证均成功。
- Artifact `app-diagnostic-and-slim-apks` ID `17058454548`，包含 diagnostic Debug APK 与 slim unsigned Release APK。Artifact ZIP SHA256=`cd201a8cee55971a0f5d098f9e3db2751fb8614d38d7708d1554701f9c6d7a54`；这是 ZIP digest，不是 APK 文件 SHA256。当前尚未提取并核验 APK 文件哈希，故不得据此安排/声称设备已安装该构建。
- PR #10 仍 Open / Draft / Unmerged；候选分支仍与生产权威分支隔离。此次 CI 证明该候选 SHA 的自动化测试与构建通过，不证明真机行为，也不代表 Phase 0 / Stage 0 Exit。生产 runtime 未同步、未合并、未部署、未安装，未进行新的真机测试；`server2.py` 未修改。
- 后续：保留候选修复及完整 CI 证据；下一步先做候选差异/回归范围复核，并在用户明确安排后，提取 APK、核对 APK SHA 与 commit/Run 绑定，再决定是否进行受控真机验证。生产同步仍需单独授权。


### PR #10 差异边界复核（2026-12-17 追加）

- 按 PR 实际 base `test/lan-multipath-unified-repair-20261213`（SHA `81404edc6b0be905a943d72bed38e48c9823b9c0`）→ head `2257650b4175938f022fce70e0a88f8d5f086ca3` 精确 compare：246 commits、72 files。该 PR diff 包含多项 Android runtime/test、`rescue2.py`（+262/-66）及 `lan_p2p_core.py`（+3/-2），但不包含 `server2.py` 变更。最新 Backoff 修复提交自身仅修改 `TrackingService.java`。
- 另将候选 head 与生产权威分支直接比较会得到 1284 ahead / 100 behind、diverged，且生产与测试分支存在大范围历史差异；该结果不能作为可安全合并依据。PR base 本身是测试分支，不是生产分支。故 PR #10 继续保持 Open/Draft/Unmerged；本轮不合并、不 cherry-pick、不向生产同步。生产分支仅有本次三份治理文档追加。


### 3.44 测试分支持续迭代与生产分支权威文档原则（2026-12-17）

- 用户明确确认：未经用户明确授权，任何候选改动均不得并入生产权威分支；当前及后续工作继续在测试分支/隔离候选分支迭代、验证和修复。
- 生产分支 `feature/lan-p2p-v2-only` 继续作为项目权威文档与治理状态中心。工作进展、证据、风险、CI 结果、分支关系、待办及决策记录应同步写入生产分支的治理文档；此类文档同步不代表候选 runtime/test/workflow 代码获准进入生产。
- 测试分支的 runtime、tests、workflow、Python 服务等改动均留在测试/隔离分支。不得因 CI 通过、PR 存在或文档已同步而推定生产合并授权。PR merge、cherry-pick、生产代码同步、部署及真机安装仍需分别遵守用户明确授权与既定验证门槛。
- 本原则覆盖此前任何“下一步以生产 HEAD 建候选并准备生产化”的建议；除非用户之后明确改变授权，本项目后续默认只在测试分支继续迭代，生产分支只维护权威文档。


### 3.45 #4032–#4037 Backoff 全入口门控与完整 CI / APK 证据（2026-12-17）

- 在隔离候选分支 `test/lan-p2p-log3776-recovery-20261215` / PR #10 中，继 #4031 的窗口 miss-finalizer 门禁后，进一步审计全部 Peer Backoff miss 写入点，发现定向挑战零发送失败与超时路径也直接记 miss，入站 HELLO 还可能在 backoff 期间重新触发定向挑战。
- 候选增加同步原子 API `LanPeerDiscoveryBackoff.recordMissIfDue(peerId, now)`，将“检查是否到期 + 记录 miss”合并为单一锁内操作；三个 miss 入口统一使用该 API。入站 HELLO 触发 directed challenge 前增加 Peer backoff admission 检查，并记录 `PEER_BACKOFF_CHALLENGE_SUPPRESSED`；未到期 miss 抑制记录 `PEER_BACKOFF_MISS_SUPPRESSED`。新增跨机制与 8 线程并发去重测试，以及 active backoff 下 inbound HELLO 不发送 challenge 的生命周期测试。
- 迭代 CI：#4032（ID `49929363647`）与 #4033（ID `49929382392`）success；#4034（ID `49929420449`）与 #4035（ID `49929448851`）暴露两项 Python 源码契约仍绑定旧 `recordMiss` 方法名；同步更新契约后，#4036（ID `49930333640`）又暴露 LifecycleTest 使用未导入的 `fail(String)` 编译错误。候选分别修复，最终提交 SHA `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131`。
- 最终 Run [#4037](https://github.com/shua00/rebackmyphone3/actions/runs/49931240276)，ID `49931240276`，精确被测 SHA `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131`，completed/success，10/10 jobs success。Android job 实际执行 `testDebugUnitTest assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false`；日志显示 Debug 构建成功、Release 构建成功并完成 APK 上传。Python、Windows Socket Binding、server2 Windows lifecycle、Ubuntu/Windows 三节点模拟器、Ubuntu/Windows Rescue2 diagnostics simulator、Armbian minimal package 全部成功。
- Artifact `app-diagnostic-and-slim-apks` ID `17061380882`，ZIP 934,274 bytes，SHA256 `796880a2d22fc82e7e3f99d159e7fa2710f1615eee6eb41876a39b42c2d2b8d2`。已实际提取并分别计算 APK SHA256：diagnostic Debug APK 563,331 bytes，`6b5d5d97f7162db1e6ad3495db05e0c04d19b6971f4b3de281fe9dd531f7ab3a`；slim unsigned Release APK 379,151 bytes，`a599275be67072cda5c4e30748ed4e81a8eceeb707644e406589af71bfb9e305`。ZIP digest 与两个 APK 文件哈希分别记录，不混用。
- 结论：该隔离候选 SHA 的自动化 CI 和 APK 构建通过；不等于真机验证，不代表 Stage 0 / Phase 0 Step 1 Exit。PR #10 继续 Open / Draft / Unmerged；未安装、未部署、未合并；生产 runtime 未修改。依用户明确边界，后续继续在测试分支迭代，生产分支仅更新权威文档。



### 3.45 追加审计边界：Peer miss 与 Global discovery scope（2026-12-17）

- 对最终候选 SHA 08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131 的 TrackingService.java 全文检索，确认三个 Peer-scoped miss 入口均使用 recordMissIfDue：消息级 challenge window finalizer、directed challenge 零发送失败、directed challenge 超时。另有一处 GLOBAL_SCOPE miss 仍直接调用 recordMiss，这是“没有固定收件人且 discovery pending”的全局发现状态，不属于任何 Peer 的 backoff，不应误改成 Peer-scoped admission。
- inboundHelloCannotTriggerDirectedChallengeDuringPeerBackoff 测试通过反射直接调用 sendDirectedPeerChallenge()，验证 backoff admission 后不 reserve admission、不发送 UDP challenge、不增加 miss；它没有从原始 UDP HELLO 数据报开始覆盖完整 decode/auth/ingress 链。该测试是 challenge admission 单元/服务边界证据，不应描述为完整端到端 HELLO ingress 验证。
- recordMissIfDue 使用 LanPeerDiscoveryBackoff 实例 monitor 同步执行 due 检查和 recordMiss；Java synchronized 可重入，内部调用保持同一 monitor，8 线程测试验证并发只允许一个 miss。尚未覆盖跨 Service 实例的 backoff 持久化；该状态仍是实例内存状态，Service 重建后重置的既有行为未改变。



## 3.46 Recovery + INIT-04 有价值吸收整合与 Run #4038 完整验收（2026-12-17）

- 用户同意在隔离测试分支进行有价值吸收整合。整合分支：`test/lan-p2p-recovery-init04-integration-20261217`。以 Backoff Recovery 最新候选 SHA `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131` 为基线，评估并吸收 INIT-04 分支 `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` 的 Listener readiness/lifecycle 修复。
- PR #12 的 base 为 Recovery 候选，head 为 INIT-04；PR #12 已合并到上述隔离整合分支，merge commit 为 `339951bd1a35fe2a09a335d4d9ba0e95869e338f`。随后仅增加 workflow 分支触发配置的提交 `ccfdcbe7de570d6c971f7198fd9bf76453445810`，Run #4038 精确绑定此 HEAD（其 parent 为 merge commit 339951b）。**Run #4038 测试的是 ccfdcbe，不应误写成只测试 339951b。**
- 吸收内容：Core Service startup READY 与 LAN Listener READY 分离；Listener 状态 UNKNOWN / UNAVAILABLE_NO_PATH / STARTING / READY / FAILED / DESTROYED；READY 只有在 receive loop 的具体 Socket、Thread owner、当前 Path/Lease 均验证后发布；旧 Listener 的 FAILED/READY 事件不得覆盖 replacement；DESTROYED 为终态；保留 INIT-04 对应确定性生命周期/竞态测试。
- Recovery 内容保留：`recordMissIfDue(peerId, now)` 原子 Peer Backoff miss 门控；三个 Peer-scoped miss 入口统一门控；inbound HELLO challenge admission backoff 抑制；跨机制与 8 线程并发去重测试；Backoff 相关 Python source contract 更新。唯一直接 `recordMiss(GLOBAL_SCOPE, now)` 仍用于无固定目标的全局 discovery pending，不属于 Peer Backoff，刻意保留。
- 源码复核：整合后 `TrackingService.java` 三个 Peer-scoped miss 入口仍调用 `recordMissIfDue`；入站 challenge gate 仍在 `sendDirectedPeerChallenge` 入口；主 Listener READY 发布前仍执行 `markIngressReady()` 和 concrete health tuple 复核；Listener 状态发布由 `rescueLock` 线性化，并校验 Service owner、listener generation、active instance 与 PathVersion。对 TrackingService 嵌套锁顺序复核，涉及的 Path reconciliation → rescue publication 顺序保持一致；`onDestroy` 对两个锁是先后获取而非反向嵌套。未发现本次合并引入的反向嵌套锁序。
- 测试边界：Backoff inbound HELLO 测试通过反射直接进入 `sendDirectedPeerChallenge`，覆盖 challenge admission，不是原始 UDP HELLO decode/auth/ingress 全链路 E2E；Backoff 仍为 Service 实例内存状态，未增加跨 Service restart 持久化。CI 通过不替代 ZTE/Android 真机验收。
- 完整 CI Run [#4038](https://github.com/shua00/rebackmyphone3/actions/runs/49934699597)，ID `49934699597`，HEAD `ccfdcbe7de570d6c971f7198fd9bf76453445810`，completed/success，10/10 jobs success。Android Build job 实际执行 `gradle testDebugUnitTest assembleDebug` 与 `gradle assembleRelease -PincludeDiagnostics=false`；日志确认 `testDebugUnitTest`、`assembleDebug`、`assembleRelease` 均成功。Python、Windows Socket Binding、server2 Windows lifecycle、Ubuntu/Windows 三节点模拟器、Ubuntu/Windows Rescue2 diagnostics、Armbian minimal package 全部成功。
- APK Artifact `app-diagnostic-and-slim-apks` ID `17062432502`，ZIP 937,465 bytes，SHA256 `6f82e0c1648efdf180616260790632202d37382f0939677ac5def6bff101a88c`。已下载并提取核验：diagnostic Debug APK 564,844 bytes，SHA256 `d04590d68b6f15cd734473cb4a7932ac630e08f901287d2140115e17f52388bc`；slim unsigned Release APK 380,503 bytes，SHA256 `2c2a6ffd1929d47b2a22e496c69130d606981b8b2f1450f69adb9bb2d586835c`。Release APK 未签名。ZIP digest 与 APK 文件哈希分别记录。
- 分支治理：Recovery、INIT-04 原始分支均未修改；PR #10、PR #11 未合并到生产；PR #12 仅合并到隔离整合分支。生产 runtime/test/workflow/Python 未改，仅追加本治理文档。未安装 APK、未部署、未进行真机测试。Run #4038 只证明该整合 SHA 的 CI 与 APK 构建通过，不代表 Stage 0 / Phase 0 Step 1 Exit，也不代表设备端恢复已验收。
- 下一步：保持整合分支作为唯一候选继续做组合回归与证据复核；如后续需要真机验证，须先由用户明确安排并记录设备、安装 APK SHA、commit、Run ID 和测试日志。不得因本次 CI 通过自动合并或部署。


### 2026-12-17 Recovery + INIT-04 组合测试补强与 Run #4040 验收

- 隔离整合分支：`test/lan-p2p-recovery-init04-integration-20261217`。测试补强提交 `06c25742626cedbdf93e8694ee6bc8ffbe8235fd` 在既有 Listener FAILED→replacement READY 测试中增加 unrelated Peer Backoff 保持断言，并在既有真实 UDP Outbox recovery/peer.ack 测试中增加“收到 ACK 数据包但尚未认证 ingress 时 Backoff 仍 active；认证 ACK 恢复路由后才清除”的断言。
- 首次 Run #4039（ID `49939152944`）的 Android 生命周期测试失败。日志/测试流程复核发现新增 Backoff 前置条件放置过早：它在 Outbox 生产恢复 HELLO 发出前就启用，可能抑制被测 challenge，导致 UDP HELLO 接收超时。这是测试编排干扰，不能据此判定生产逻辑回归。
- 最小修正提交 `a97edf68cb249b7f670722b998dabad5c9662003`：仅修改 `TrackingServiceLifecycleTest.java`，将 Peer B Backoff 初始化移至真实恢复 HELLO 已发出、尚未处理 peer.ack ingress 的位置；没有修改生产代码、协议、Backoff 策略或 CI workflow。
- 最终 Run [#4040](https://github.com/shua00/rebackmyphone3/actions/runs/49941390446)，ID `49941390446`，精确 HEAD `a97edf68cb249b7f670722b998dabad5c9662003`，completed/success，9/9 jobs success。Android 日志确认 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:assembleRelease` 均执行成功；Debug 与 Release Gradle build 均显示 BUILD SUCCESSFUL。Windows Socket Binding、Python、server2 lifecycle、Ubuntu/Windows 三节点模拟器、Ubuntu/Windows Rescue2 diagnostics、Armbian minimal package 全部成功。
- APK Artifact `app-diagnostic-and-slim-apks` ID `17064678740`，ZIP 937,447 bytes，SHA256 `3f7604fcdaae9f1256faead68fea4069f93c86dcec74abefa950ecc271c7eb97`。已下载提取并核验：Diagnostic Debug APK 564,847 bytes，SHA256 `331b6c700c1d845ab220d6c547c923503fc7276a679811488276b0b84cef9f2c`；Slim unsigned Release APK 380,503 bytes，SHA256 `b9def6edb3a6051e07b0e68f652b8151102ecca802ba4a78771c9f10428fc7a8`。Release APK 未签名。
- 本轮仅在隔离分支修改测试文件；Recovery 与 INIT-04 原始分支未改。生产分支本次仅更新治理文档；生产 runtime、tests、workflow、Python 服务未修改。未安装 APK、未部署、未真机测试、未合并任何候选到生产。
- 证据状态为该精确隔离 SHA 的 CI_PASSED 与 APK 已核验；不代表 ZTE/Android 真机通过，不代表 Stage 0 / Phase 0 Step 1 Exit，也不自动授权生产同步。下一步保持单一隔离候选，继续审计组合测试的覆盖边界与潜在遗漏；真机安装仍需用户明确安排。


## 2026-12-17 当前候选状态：Recovery + INIT-04 / Run #4041

- 唯一隔离候选：`test/lan-p2p-recovery-init04-integration-20261217`，HEAD `815784943e0f87a5f194411448b5c9e308068033`。本次仅增加 Peer C Backoff 保持断言，提交 `815784943e0f87a5f194411448b5c9e308068033` 仅修改 `TrackingServiceLifecycleTest.java`；生产运行时代码未改。
- Run [#4041](https://github.com/shua00/rebackmyphone3/actions/runs/49942694172)，ID `49942694172`，精确绑定上述 SHA，completed/success，10/10 jobs success。Android 日志确认 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:assembleRelease` 均执行成功；Python、Windows Socket Binding、server2 Windows lifecycle、Ubuntu/Windows 三节点模拟器、Ubuntu/Windows Rescue2 diagnostics、Armbian minimal package 全部成功。
- APK Artifact ID `17065122748`，ZIP 937,465 bytes，SHA256 `ed947db58a3dcc8561055d89332b0ab8d2dabc4d4390a03302727936fc69eb33`。Diagnostic Debug APK 564,849 bytes / SHA256 `cde1fcbb0d47bc0d4c2723f3b350f463018ad73a34bd6e0fb5a2ecf9632382d8`；Slim unsigned Release APK 380,507 bytes / SHA256 `a5a9e75b18708e034fff95451192b146c4ae7ab353d477a376a18e3db481c14d`。Release 未签名。
- Armbian minimal artifact ID `17064984291`，ZIP 123,281 bytes，SHA256 `5f573b7e019badd2e2c5d83dbcd78666c35f22fa31b04c321f9e6a27baf1122f`；包内部署候选 ZIP 122,911 bytes，SHA256 `48640c6ce7a6989df2f98e2ce3207bef2db4e6c5e95f348dc1aa264c513fcdbe`。仅构建与校验，未部署。
- 生产分支本次仍仅更新治理文档；runtime、tests、workflow、Python 服务未修改。未安装 APK、未部署、未真机测试、未合并任何候选到生产。CI_PASSED 不等于 DEVICE_VERIFIED，也不代表 Stage 0 / Phase 0 Step 1 Exit；PR/候选状态与生产同步授权独立。
- 下一步：保持单一隔离候选，继续对整合后的 Listener lifecycle 与 Backoff 交互进行反向审计；真机安装/测试须由用户明确安排。


### 2026-12-17 Recovery + INIT-04 Path Fingerprint / Backoff 交互修复与 Run #4046 验收

- 隔离整合分支：`test/lan-p2p-recovery-init04-integration-20261217`，最终 CI HEAD `890b16b5d14e805882d5183286bf835bd2346779`。本轮源码修复提交 `fbf94b926b1c4709090df3f888ef0afc8ea59b07`，测试覆盖提交 `42fb71692333baab9b21973bd30fa5ccb7ae1680`，Python 源码契约修正提交 `b5c3bd5069a8da0507c377bb883088d6281ba379` 与语法修正提交 `38bb3aaaed3320857360a984395a58be98e85185`，CI Android gate 提交 `890b16b5d14e805882d5183286bf835bd2346779`。
- 根因：`refreshLanChatListenerPathPlan()` 可能在 `refreshWifiLanTransport()` 完成 fingerprint 比较前触发 Listener restart 并更新 `wifiLanFingerprint`，使后续比较读到已更新值，掩盖旧→新 Wi-Fi LAN fingerprint 变化。旧 Listener/Path 已撤销时，Peer route trust 与 discovery 状态可能因此残留。
- 修复：在 Path Plan reconciliation 前保存 fingerprint 快照；只有完整且真实变化的 fingerprint 才触发 trust invalidation；`ERROR` / `UNAVAILABLE` 与首次 observation 不构成变化。若 Path Plan 已推进 Listener generation，则不重复 restart，但仍执行一次 `invalidatePeerRouteTrust()` 并重置 `lastPeerDiscoveryAt`；若 generation 未推进，则保持原 fingerprint-driven restart 路径。未改变 Backoff 阶梯/时间、协议、扫描策略或 Path Plan。
- 测试：覆盖首次 observation、不变 fingerprint、不可用 fingerprint、真实变化且 generation 已推进；并保留此前 Listener replacement / Peer Backoff 隔离与真实 UDP ACK ingress 认证边界测试。
- CI 过程透明记录：#4043（ID `49944488617`）因 Python 源码契约仍绑定旧表达式失败；#4044（ID `49944787069`）因新增 Python 契约断言的引号转义错误导致 SyntaxError；修正后 #4045（ID `49945294956`）10 个 jobs 全部成功，但 Android build 被该分支的原有路径门控跳过。随后将该隔离整合分支加入 workflow 的 Android build allowlist，确保候选本身也执行 Android 测试与 APK 构建。
- 最终 Run [#4046](https://github.com/shua00/rebackmyphone3/actions/runs/49945508707)，ID `49945508707`，精确绑定 HEAD `890b16b5d14e805882d5183286bf835bd2346779`，completed/success，10/10 jobs success。Android 日志确认 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:assembleRelease` 实际执行成功；Debug build 成功（2m32s），Release build 成功（19s）。Python 761 tests passed（2 skipped）；Windows Socket Binding、server2 Windows lifecycle、Ubuntu/Windows 三节点模拟器、Ubuntu/Windows Rescue2 diagnostics、Armbian minimal package 全部成功。
- APK Artifact `app-diagnostic-and-slim-apks` ID `17067052716`，ZIP 938,124 bytes，SHA256 `84978608847abb1b4ea58734fe8c24971f232d529823630a0cba2e5df79b15d5`。Diagnostic Debug APK 565,110 bytes，SHA256 `ec14344d721f49a43e07efaf39c73029005a7c03c2c05e986e6d8fbfdeca5173`；Slim unsigned Release APK 380,679 bytes，SHA256 `03a482fe7bc4fa6b874a6e999ef653603bada17da23c52896508e1ce8599653d`。已下载解压并独立计算哈希；Release 未签名。
- Armbian artifact `server2-armbian-minimal-candidate` ID `17065264238`，外层 ZIP 123,281 bytes，SHA256 `2bad7a1fac1c61ab11de9865b5a6a91cf1ed428ede004ea378f655a8b1ef5ea0`；内部最小部署候选 ZIP 122,911 bytes，SHA256 `48640c6ce7a6989df2f98e2ce3207bef2db4e6c5e95f348dc1aa264c513fcdbe`，内部 SHA 文件与该哈希一致。仅构建与校验，未部署。
- 生产分支本次仍仅追加治理文档；runtime、tests、workflow、Python 服务均未修改。隔离分支 workflow 仅扩大该候选的 Android build gate。PR #10、PR #11 仍 Open/Unmerged；本隔离整合候选未合并生产。未安装 APK、未部署、未真机测试。CI_PASSED 不等于 DEVICE_VERIFIED，也不代表 Stage 0 / Phase 0 Step 1 Exit。
- 下一步：保持唯一隔离候选；如要真机测试，先明确设备、安装包 SHA、commit、Run ID 和测试边界。不得因本次 CI 通过自动安装、部署或合并。


### 2026-12-17 主动 LAN Discovery Refresh 统一 Fingerprint / Trust 边界与 Run #4055

- 隔离整合分支：`test/lan-p2p-recovery-init04-integration-20261217`，最终 HEAD `b5abe6988ca08d89506c92f94bb3277b0cedd31d`。本轮源码提交：`69d9a1d9816257def73233269283b5306f9e4d07`（用户主动刷新改走统一协调器）、`322f0cc9ec3a7d6a1c138b5a328d63636675721b`（协调器返回刷新结果，保留失败边界）；新增契约测试 `3772b4048c66ce95d0e3c652c365ee23dd0a68a3`、`d10240165e67cd71158e374080df2f3835fcab18`；对齐既有 Python 源码契约的提交：`363520958b20803d9a74255147919ca2e6c62d34`、`ade6c607dcdecf4afb7c3657a655dcb03f031ec8`、`3a0bcfb077fe029a2a33233a58405d6d1fc18623`、`a06504a553e768bf88b5ade8c44516a13e8a17ae`、最终 `b5abe6988ca08d89506c92f94bb3277b0cedd31d`。
- 反向审计发现此前尚有一个主动刷新旁路：`refreshLanTransferDiscoveryNow()` 直接调用 `refreshLanChatListenerPathPlan()`，Path Plan 可能先重启 primary Listener 并更新 `wifiLanFingerprint`，绕过统一的旧 fingerprint snapshot / Peer trust invalidation 判断。已将该入口改为调用 `refreshWifiLanTransport("user requested device refresh")`，所有活动 Path Plan refresh 统一经过同一 fingerprint 边界。
- 为保持失败语义，`refreshWifiLanTransport()` 现在返回 boolean：Path Set capture / reconciliation 异常返回 false，用户刷新入口不再继续 announce 或广播 peers-updated；完整刷新（包括 fingerprint 为 ERROR/UNAVAILABLE 但 Path Set 已完成）返回 true。原有 listener retry backoff reset 保留。没有改 Backoff 阶梯/时间、协议、扫描策略或 Path Plan 机制。
- 新增 `tests/test_android_wifi_fingerprint_refresh_contract.py`，验证主动刷新入口不再直接调用 Path Plan、统一协调器先 snapshot 再 reconcile 再判断 invalidation、不可用/首次 fingerprint fail closed。已有 5 个 Python 源码契约文件同步改为匹配返回值签名；首轮 #4050 因旧测试仍绑定 void 方法签名而失败，修正后最终候选完整通过。
- 最终 Run [#4055](https://github.com/shua00/rebackmyphone3/actions/runs/49947324032)，ID `49947324032`，精确 SHA `b5abe6988ca08d89506c92f94bb3277b0cedd31d`，completed/success，10/10 jobs success。Python 764 tests passed（2 skipped）；Android `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:assembleRelease -PincludeDiagnostics=false` 均实际成功；Windows Socket Binding、server2 Windows lifecycle、Ubuntu/Windows 三节点模拟器、Ubuntu/Windows Rescue2 diagnostics、Armbian minimal package 全部成功。
- APK Artifact `app-diagnostic-and-slim-apks` ID `17066798961`，ZIP 938,145 bytes，SHA256 `24ee5c44594ba8cee974abd304ef3339a7a1aebd27c664d2465a991601fa1e1e`。Diagnostic Debug APK 565,060 bytes，SHA256 `c95edd45266dd4452897ce357ebf48c772213df1c981b603e4665bc6c70afca0`；Slim unsigned Release APK 380,671 bytes，SHA256 `fe9c11bd50ee314f889fa0b5c3bd961b1f214cc634b462299275392c4cb0fe7f`。已下载、解压并独立计算 SHA；Release 未签名。
- Armbian artifact `server2-armbian-minimal-candidate` ID `17068017444`，外层 ZIP 123,281 bytes，SHA256 `87744ddc0106c5f65f9a65d1e5466b4314ed1b2465858654451e98457270d76a`；内部部署候选 ZIP 122,911 bytes，SHA256 `48640c6ce7a6989df2f98e2ce3207bef2db4e6c5e95f348dc1aa264c513fcdbe`，内部 SHA 清单与实际文件一致，ZIP 完整性检查通过。仅构建与校验，未部署。
- 生产分支本轮仍仅追加治理文档；runtime/tests/workflow/Python 服务均未修改。隔离分支 PR #10、#11 仍 Open/Unmerged；未安装 APK、未部署、未真机测试、未合并生产。CI_PASSED 不等于 DEVICE_VERIFIED，也不代表 Stage 0 / Phase 0 Step 1 Exit。

### 2026-12-17：用户主动刷新误清 Listener retry budget 的修复
- 本轮针对 NetworkCallback / Hotspot / 用户主动刷新边界完成定点审计。确认 `refreshLanTransferDiscoveryNow()` 原先无条件调用 `lanChatListenerRetryBackoff.resetForPathChange()`；用户重复刷新即使 Wi-Fi LAN fingerprint 与 Path Plan 均未变化，也会清零主 Listener 连续失败预算，允许绕过有限退避。
- 最小修复：移除该入口的无条件 reset；真实 Path Plan 变化、真实 Wi-Fi fingerprint 变化及显式 Listener restart 的既有 reset 入口不变。新增服务级回归测试：耗尽 retry budget 后，在 `NO_WIFI` fingerprint 不变时执行用户刷新，断言失败计数仍保持耗尽。两个旧 Python 源码契约断言同步改为要求用户刷新不直接 reset。
- 首轮 Run #4056（ID `49955789954`）因两个旧契约仍要求用户刷新必须 reset 而失败；修正契约后，最终 Run [#4057](https://github.com/shua00/rebackmyphone3/actions/runs/49956014085)，ID `49956014085`，精确 SHA `085e9e7b229ad25b57e524b287e3dec65565700b`，completed/success，10/10 jobs success。Python 764 passed / 2 skipped；Android unit tests、Debug APK、Slim unsigned Release APK 构建成功；Windows/Ubuntu 三节点、Windows Socket Binding、server2 lifecycle、Rescue2 双平台、Armbian minimal package 全成功。
- Run #4057 artifacts：`app-diagnostic-and-slim-apks` ID `17072660983`（937,871 bytes）；`server2-armbian-minimal-candidate` ID `17072002470`（123,281 bytes）。本条记录工件 ID/大小，未宣称本轮已下载并独立复算工件 SHA。
- 隔离候选分支 `test/lan-p2p-recovery-init04-integration-20261217` HEAD `085e9e7b229ad25b57e524b287e3dec65565700b`；PR #13 Open/Draft/Unmerged。生产分支本轮只更新治理文档；runtime/tests/workflow/Python 服务未改。未安装 APK、未部署 Armbian、未真机测试、未合并生产。CI_PASSED 不等于 DEVICE_VERIFIED。
- **更正前序记录**：此前记录“用户主动刷新保留 listener retry backoff reset”已被本轮结论取代。现在只有真实路径变化或显式 Listener restart 才重置该预算；用户刷新本身不构成路径变化。

- CI 上传工件 ZIP SHA256（GitHub Actions 上传摘要）：APK artifact `c481cb5180778af6d3f10542001d76e646c9d477dd180a791bef4b96d905ceb3`；Armbian artifact `2742c1b2047e6db2adda311b3047bafa078a8606ffac45d8499a506e20900c05`。这是外层 artifact ZIP 摘要，不是内部 APK / Armbian candidate ZIP 的独立 SHA。


## 3.47 2026-12-19 治理快照校准与暂停工作续接入口

> 本节为本文件最新全局状态快照，优先于 §3.1 的 2026-12-17 快照及其后续历史叙述。旧章节保留追溯，不再代表当前 HEAD、当前 PR/分支数量或当前任务排序。下一次状态变化必须追加新快照，不静默改写历史。

### 当前权威事实

- 生产仓库：`shua00/rebackmyphone3`；权威分支：`feature/lan-p2p-v2-only`。
- 本节写入前核验的生产 HEAD：`3985a3dfa1eff3a0dab436f8dc363dd2d1b07721`。该 SHA 对应本轮治理文档提交；不代表运行时代码更新。
- 生产分支保护 API 当前返回 `protected=false`；本次不更改保护设置。应将分支保护缺失作为治理风险，后续单独评估权限、必需检查和恢复策略。
- 2026-12-19 审计快照：生产仓库 34 branches、测试仓库 23 branches。数量随时可能变化，恢复时重新查询。
- PR #13 审计快照为 169 changed files（Android runtime 44、Android/Python tests 89、Python runtime 5、docs 25、workflow 1、build/deployment 5），属于 bulk candidate integration；禁止整体合并，必须拆成独立审查包。
- PR #14 的 Run `50225795258` 验证其当时精确 Head `4ac2c6e5b750335f7d2c6c67927da5df53e23819`。PR #15 的 Run `50282226214` 验证的是旧 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe`，不是当时当前 Head `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；后续差异虽为 docs-only，当前 Head 仍不可写成已被该 Run 验证。
- Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。Armbian 主机部署、systemd 重启与发送端恢复门禁按用户此前决定暂停；minimal package CI 不等于主机验收。
- 当前没有任何新的真机验收结论。INIT-04 / Recovery 候选 CI 不等于 ZTE 真机通过，也不构成 APK 安装授权。
- 本轮 docs-only commits 没有匹配 Push workflow run；不标记 CI success。文档提交不改变运行时状态。

### 暂停 / 未完成工作统一入口

- **唯一续接明细：** [PAUSED_WORK_RESUME_REGISTER.md](PAUSED_WORK_RESUME_REGISTER.md)。该登记册当前包含 PAUSE-001 至 PAUSE-009；恢复工作前先读对应条目并刷新所有远端事实。
- **本轮分支/PR 快照：** [REPOSITORY_BRANCH_REGISTER_2026-12-19.md](REPOSITORY_BRANCH_REGISTER_2026-12-19.md)。只作 2026-12-19 历史审计快照，不替代实时查询。
- **治理事件：** [GOVERNANCE_EVENTS/2026-12-19.md](GOVERNANCE_EVENTS/2026-12-19.md)。
- 特别续接项：#3496 长消息根因追踪为 `READY_TO_RESUME`（仅只读核对）；Armbian 主机门禁 `PAUSED`；PR #13 拆包 `PAUSED`；INIT-04 真机验收 `BLOCKED`。其余 Windows UDP ICMP、Secondary Listener promotion、第三方审计交付完整性、Outbox wake gap、896-byte 解析边界均保留独立条目。
- 续接时必须先对照登记的基线 SHA、当前 HEAD、相关 Blob、PR base/head、CI tested SHA 和日志来源；未发生变化的代码/测试范围不重复全量审计，只做定点复核。状态已变化时只扩大到受影响差异。
- 暂停不等于取消，也不等于已经完成。没有关闭证据的条目不得静默删除或改为 CLOSED。

### 当前治理任务与授权边界

1. 本轮治理文档收尾已完成：总控入口、分支快照、续接登记和事件日志形成互相链接的入口链。旧分支登记册已标明历史属性，具体见本节与其顶部提示。
2. 下一项技术恢复优先按用户明确选择的单一续接 ID 执行；当前可从 PAUSE-004（#3496）只读证据恢复开始，但本节不自动启动该任务。
3. 生产运行时代码、测试、workflow、build/deployment、协议和 schema 未获本轮授权；PR #13 不得整体合并；不得安装 APK、部署/重启 Armbian 或宣称真机通过。
4. 生产同步、候选合并、分支清理、保护规则调整均须单独明确授权。


## 3.48 2026-12-19 工作线优先级：#4029 真机实际问题先行

- **第一优先：手机实际运行问题。** 用户明确确认当前手机运行 #4029。先收集与该版本对应的最新真机原始日志，按单条 message_id 建立 Outbox → fragments/ACK → receiver cache → Inbox durable commit → final chat.ack → ACK ingress/path/listener → sender Outbox terminal state 的端到端证据链。
- **第二优先：第三方审计问题汇总与独立复核。** PAUSE-007 保持 PAUSED，不关闭、不丢弃；在第一优先完成现场问题分类后，再核验第三方审计分支 manifest、原始报告完整性、重建文件 SHA，并逐项标注仍存在/已修复/未复现/证据不足。
- 排序仅代表执行先后，不代表第三方审计风险较低或其发现已被否定。若现场或审计中出现有充分证据的高危安全问题，单独升级报告。
- #4029 对应历史 Run 49858388723、commit 6bd346eb9cbd642e920212b5c62a048d19ce18f4，当时 10/10 jobs success；但当前设备尚无 APK 字节级 SHA-256，版本身份仍以用户报告的 build label 为依据。CI 成功不等于真机行为通过。
- #4029 源码已有 sender timestamp 持久化、ALREADY_DELIVERED 重复完成探测和 final ACK 重发覆盖；不得因此假定现场问题已解决。
- #3490/#3496 与 rz/1213 历史日志不作为当前 #4029 现场证据。根因确认前只读，不修改 runtime/tests/workflow，不合并、不安装 APK、不操作 Armbian。
- 本决策明细见 docs/PAUSED_WORK_RESUME_REGISTER.md §5；第三方审计材料完整性仍见 PAUSE-007。


## 3.49 2026-12-19 第三方审计完成度与交付收尾状态校准

> 本节补充 §3.48 的工作线优先级，不改变“#4029 现场问题第一、第三方审计第二”的排序。此处明确区分审计成果、交付完整性、集成验证和生产修复四种状态。

### 审计阶段成果

- 第三方审计分支：`audit/lan-p2p-third-party-package-20261217`；最近核对的历史 HEAD `068261cc057d0b38012531e5df53e87a7f907a23`，恢复时必须刷新。
- 固定审计代码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；初始审计包 135 files，ZIP SHA-256 `78d96152e155ee77d6700a96e653f4a09b062bfd097b46c9b34707bc987ab9b4`。
- 审计 tracker 已记录 U-01 至 U-38，专项验证推进至第 45 阶段。U 编号是审计追踪项，不代表漏洞数量或修复数量。
- U-38 Run `50221945230` Linux/Windows jobs success，20 tests / OK；覆盖范围包括 server2 独立进程节点测试、同进程三服务 worker、TCP transfer、跨语言 socketpair/golden frames 和 Windows server2 lifecycle。其覆盖范围不等于三种异构服务均以独立 OS processes 完整联调。
- U-28 Run `50089711341` 6/6 passed，但 endpoint provenance 风险仍列 Medium、未修复；U-32 至 U-38 的专项结果与边界见续接登记册 §6 和审计分支 tracker。
- 证据文档入口：审计分支 `docs/THIRD_PARTY_LAN_P2P_AUDIT_TRACKER_20261217.md`、`docs/audit-reviews/GEMINI_FINAL_COMPREHENSIVE_TECHNICAL_ASSESSMENT_20261218.md`、`docs/audit-reviews/UNIFIED_PRELIMINARY_FINDINGS_MATRIX_20261217.md`。

### 未完成事项（不得与已完成审计混为一谈）

1. **PAUSE-007 审计交付完整性**：01A 原始报告缺失后另有独立补审（不是恢复原件）；01C 缺首节；05 摘要与正文发现数量不一致；05B1/05B2 的 19 个文件尚未全部完成封装正文逐字符重建校验；04A-07 标题/摘要/内容分类不一致。需要补原件或封存不可恢复状态，并校验重建产物 SHA/长度。
2. **Stage-0 三服务异构独立进程 E2E（历史状态，已更新）**：本段撰写时尚缺独立进程 harness；该基础设施及若干进程级测试已由 PR #14/#15 推进，当前覆盖和剩余门槛见 §3.64。不得继续按“从零建立 harness”安排重复工作。
3. **生产集中修复**：未因审计报告自动开始；每项必须对当前生产 HEAD/Blob 和调用链做定点复核，分成仍存在、已修复、未复现、条件性、证据不足或测试治理缺口，再独立修复并验证。不得把历史第三方评级直接当作当前漏洞事实。

### 当前状态和执行边界

- 第三方第一轮审计及多轮专项复核：**已形成大规模阶段性成果，保留并继续利用，不从头重做**。
- 第三方材料交付完整性：**未完成，PAUSE-007 保持 PAUSED**。
- Stage-0 三服务异构独立进程 E2E：**本处为历史状态**；基础设施与部分测试已在隔离候选中通过，整体 Stage-0 仍未 Exit，当前状态见 §3.64。
- 生产 runtime 集中修复：**尚未开始，逐项复核后另行授权**。
- 当前优先级不变：先调查 #4029 现场问题；随后恢复第三方审计材料收尾与独立复核。若出现有充分证据的高危安全问题，单独升级报告。
- 本节只记录治理状态和证据指针，不授权代码修改、合并、安装、部署或真机测试。


## 3.50 手机真机测试与现场问题的长期独立账本（2026-12-19）

手机真机测试必须有独立、可跨会话恢复的长期问题记录，不得仅散落在对话、修复 PR、审计报告或一般进度摘要中。

- 主账本：`docs/PHONE_FIELD_TEST_LEDGER.md`。每轮测试、每个独立现场症状、复发、根因判断、修复提交、完整 CI 结论、构建产物、设备安装身份、真机复测和关闭决定都必须在此持续登记。
- Round ID 与 Issue ID 稳定且不可复用。一个测试轮次可关联多个 issue；同一症状复发应追加到原 issue；不同症状必须分开管理。
- 现场观察、推测根因、审计关联、代码修复、CI 验证、设备安装和真机验证必须分开标注。不得把“代码已改”或“CI 通过”写成“手机问题已解决”。
- 每次切换工作线/结束会话前写入 handoff；后续开始手机工作时先读账本，核对当前手机实际安装版本，再从记录的下一证据门槛继续。
- 每轮测试结束前必须完成 round closeout：记录结果、原始证据位置、关联 issue、仍未解决事项和下一步。不得一边修复一边无记录地开始下一轮手机测试。
- 首个当前登记轮次为 #4029，Round ID `PHONE-ROUND-2026-12-19-4029`；首个待调查问题为 `PHONE-ISSUE-0001`。其精确症状、现场日志与设备 APK 字节哈希尚待补齐，当前不得声称根因已确认。
- 本规则是治理/记录要求，不授权任何 runtime 修改、分支合并、APK 安装、部署或真机测试。具体状态与后续步骤以账本为准。


## 3.51 真机缺陷的前置验证逃逸复盘与持续改进（2026-12-19）

真机测试是最终验证层，不得成为主要缺陷发现层。每个现场问题都必须同时回答“如何修复现场问题”和“为什么更早的仿真/自动化验证没有发现，以及怎样防止再次逃逸”。

- 每个 PHONE-ISSUE 必须关联 TEST-ESCAPE 复盘，明确预期发现阶段、现有测试漏检原因、缺失场景保真度、确定性复现、CI 门禁和实体设备残余边界。
- 优先在静态/源码契约、单元/组件测试、Android lifecycle/network simulation、并发竞态、packet fault injection、fragment/ACK、跨进程三服务集成、Linux/Windows CI 中前置发现。选择与故障机理相匹配的测试层，不为追求测试数量而堆砌无效测试。
- 新增测试须证明 known-bad 红灯和 corrected green；优先走生产真实调用链、进程边界和网络拓扑，不以孤立 helper 测试冒充端到端证据。
- 下一轮真机测试的候选构建前，必须完成适用的模拟与自动化回归门禁，所有必需 CI jobs 到达终态；无法模拟的设备专属风险须记录原因、代理验证和剩余风险。
- 现场修复与验证体系改进是两个独立验收项。缺少逃逸复盘/预防门禁时，不得宣称该类问题已完成工程闭环；现场问题仍按账本状态管理。
- 详细模板和 release gate 以 `docs/PHONE_FIELD_TEST_LEDGER.md` §10 为准。本治理规则不自动授权 runtime 修改、安装或真机测试。


## 3.52 第三方审计、内部自审与长期工程资产治理（2026-12-19）

新增长期规范文件：
- `docs/THIRD_PARTY_AUDIT_STANDARD.md`：第三方选择、触发频率、送审包、任务书、发现验收、材料质量门禁和成本收益评价。
- `docs/SOURCE_AUDIT_COVERAGE_STANDARD.md`：全源码固定基线、文件/行为双维覆盖、分层审计、跨模块复核。
- `docs/ENGINEERING_VALIDATION_STANDARD.md`：每批自我审计、独立复核、仿真/故障注入、known-bad 红灯/修复绿灯和 CI 门禁。
- `docs/ENGINEERING_ASSET_REGISTRY.md`：代码、知识、验证、审计、运行证据和治理资产的长期登记规则。
- `docs/audit-reviews/THIRD_PARTY_AUDIT_RETROSPECTIVE_20261219.md`：本轮第三方审计与内部验证能力阶段性复盘。

强制原则：
- 内部自审、内部独立复核、第三方审计是三种不同证据层，不得互相冒充。
- 全源码审计必须固定 manifest，并分别报告文件覆盖率与行为/调用链覆盖率；分段审计后必须跨模块复核。
- 审计材料必须经非作者完整性复核；原始报告与补审/派生报告严格区分。
- 审计发现应进入问题追踪、确定性测试、CI gate 和长期资产登记；新增预防测试须证明坏版本红灯和修复版本绿灯。
- 第三方审计按重大架构变化触发专项、阶段候选触发完整审计、重大逃逸触发独立复审；不机械按日历或发现数量评价。
- 本次复盘是阶段性记录，不代表重新验证全部历史送审文件或关闭 PAUSE-007；U-38 Stage-0 三服务异构独立进程 E2E 仍开放。
- 本治理制度不自动授权 runtime 修改、合并、发布、部署、安装或真机测试。当前执行优先级仍以 #4029 现场调查优先、第三方审计恢复随后为准。



## 3.53 权威文档作为项目可靠记忆与跨会话接续体系（2026-12-19）

项目连续性不得依赖超长对话、模型记忆或个人回忆。仓库权威文档承担长期可靠记忆；聊天仅作为交互与临时工作界面。任何新对话应能够仅凭权威文档和实时 GitHub 事实恢复项目状态、工作线路、规划、实施方案、证据、授权和下一步。

新增接续体系：
- `docs/WORKSTREAM_REGISTER.md`：所有长期工作线路的稳定 ID、优先级、状态、依赖、阻塞和下一项主任务。
- `docs/PROJECT_ROADMAP.md`：长期目标、阶段路线、交付物、进入/退出门槛和阶段依赖。
- `docs/SESSION_HANDOFF_STANDARD.md`：新会话恢复、批次执行、工作线切换、超长预警和中断交接规范。
- `docs/NEW_SESSION_RESUME_PROMPT.md`：可复制到任何新对话的通用接续提示词。
- `docs/ENGINEERING_ASSET_REGISTRY.md`：长期代码、知识、验证、审计、运行和治理资产的登记规范。

强制规则：
1. GOVERNANCE_MASTER 是唯一全局当前状态入口；工作线路登记册和路线图分别管理工作线状态与长期规划；专题账本保存技术事实；治理事件保存重要状态变化历史。
2. 每条长期工作线必须有稳定 WS-ID、当前状态、优先级、基线、已完成证据、未解决事项、依赖、阻塞、下一项唯一主任务、验收条件和明确禁止事项。
3. 每个工作批次必须有 Batch ID、目标、范围、输入基线、授权、步骤、验收标准、结果和证据；未达到验收条件不得标记完成。
4. 新对话必须先读总控、工作线登记、路线图、暂停登记和对应专题文档，再刷新远端 HEAD、PR、Run、tested SHA、全部 Jobs 和关键 Blob SHA。文档快照不替代实时核验。
5. 对话接近上下文上限、主题漂移、工作线切换或中断前必须写入 handoff；意外中断后先核对 GitHub 实际提交和副作用，禁止假设上轮已完成。
6. 每批开始前、执行中、交付前执行助手/开发者自我审计；发现分支、SHA、状态或证据冲突，标记 NEEDS_RECONCILIATION 并先核实。
7. “新对话可完整接续”是治理验收指标，必须通过无旧聊天上下文的接续演练验证，不能只因提示词和文档已创建就宣称验证通过。

当前工作线路快照与阶段规划以 WORKSTREAM_REGISTER 和 PROJECT_ROADMAP 为准；截至本次文档建立，#4029 现场调查仍为 P0，第三方审计复核为后续优先工作线。此制度只建立文档和治理流程，不授权 runtime 修改、合并、安装、部署或真机测试。

### 3.54 无旧对话上下文接续与讨论成果入库（2026-12-19）

- 项目跨会话连续性必须由生产权威分支文档和可刷新 GitHub 事实承担，不依赖聊天历史或模型记忆。任意新对话均应视为冷启动，先读取总控、工作线登记、路线图、handoff 标准、讨论决策记录标准及对应专题账本，再刷新当前 GitHub 事实。
- 新增 `docs/DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md`；升级 `docs/NEW_SESSION_RESUME_PROMPT.md` 为 v2，明确冷启动步骤、权威来源、证据/授权边界、重要讨论即时入库和冷启动验收。
- 重要讨论触发入库：用户决策/授权/优先级、方案取舍及理由、架构/协议/测试规则、发现/风险/证据边界、验收门槛、计划/依赖/阻塞、既有结论修订。记录须区分 ACCEPTED、PROPOSED、REJECTED、SUPERSEDED、OPEN；助手建议不得冒充用户批准。
- 唯一主记录原则：全局决策与优先级在总控/治理事件；工作线状态在登记册；技术事实在专题 ledger/tracker；长期规范在标准；handoff 记录阶段交接。其他文档只做摘要和引用。
- 本节规定机制和验收要求，不宣称冷启动演练已通过。演练须在不使用旧聊天/摘要/模型记忆的前提下，仅依靠权威文档和实时 GitHub 事实，恢复当前优先级、暂停项、证据边界、授权和唯一下一步；缺口需登记、修复后复测。
- 本次仅为文档治理变更；不修改 runtime/tests/workflow/schema/build/deployment，不合并、不安装 APK、不部署/重启 Armbian、不启动真机测试。

### 3.55 当前恢复快照（2026-12-19；优先于旧日期快照）

- **生产权威分支核验记录：** 冷启动制度批次的初始 handoff commit 为 `c9b5e0d286031d8ac196dcc9055c2ffbc8a60d36`；随后追加了预演结果与登记修订，最新已核验文档提交为 `3f8ed77b769aff95b32c57af6cd454f7cb0b019b`。本节自身更新也会推进 HEAD，因此任何新会话必须重新查询 Branch API，不得把此处历史 SHA 当作当前 HEAD。本批仅修改 Markdown 治理文档。
- **第一优先工作线 WS-FIELD：** #4029 手机现场问题调查，P0 / BLOCKED-INVESTIGATING。用户报告设备当前运行 #4029；对应 workflow Run `49858388723` 的被测 SHA 为 `6bd346eb9cbd642e920212b5c62a048d19ce18f4`。本次实时查询确认 Run completed/success，10/10 Jobs completed/success，所有列明 Jobs 的 head_sha 均为该精确 SHA。此证据只确认该 CI Run；不证明设备安装 APK 字节身份、现场问题解决或真机回归通过。
- **现场问题边界：** `PHONE-ROUND-2026-12-19-4029` / `PHONE-ISSUE-0001` 仍开放。设备 APK SHA、精确复现步骤、受影响 message_id、手机/对端/服务端原始日志仍未在权威账本中登记为已取得；根因 UNKNOWN。下一步仍是只读收集日志并按 Outbox → fragments/ACK/retry → receiver cache → durable Inbox → final chat.ack → ACK ingress/path/listener generation → sender terminal state 追踪。
- **第二优先 WS-AUDIT：** PAUSED；保留 U-01..U-38 与 PAUSE-007 材料收尾缺口。第三方审计阶段成果不从头重做；材料完整性、当前生产映射和独立复核未完成。
- **WS-STAGE0（历史快照，2026-12-19；已由 §3.64 更新）：** 当时仍 PLANNED；其后 PR #14/#15/#16 已建立并验证部分三服务独立进程与 Rescue2 接收测试。当前为 IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT；剩余矩阵与生产/设备边界见 §3.64。
- **隔离 PR 实时状态：** PR #10 Open / Draft / Unmerged，base `test/lan-multipath-unified-repair-20261213`，head `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131`；PR #11 Open / Unmerged，base `test/lan-p2p-log3776-recovery-20261215`，head `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa`。两者均不构成生产同步授权。
- **当前文档连续性批次：** `BATCH-CONTINUITY-2026-12-19-01`；制度/提示词已更新，冷启动演练未通过/未完成。下一项唯一任务见 `WORKSTREAM_REGISTER.md` §8 与 `HANDOFFS/HANDOFF-20261219-CONTINUITY-01.md`。
- **授权边界：** 未获针对具体范围的新授权，不修改 runtime/tests/workflow/schema/build/deployment，不合并 PR，不安装 APK，不部署/重启 Armbian，不启动新真机测试或改变设备测试版本。文档提交不等于 runtime CI。
- **历史信息处理：** 本文件 §3.1（2026-12-17）及更早快照保留为历史，不作为当前 HEAD/PR/Run 状态。实时 GitHub API 查询优先；任何后续会话必须再次刷新。

### 3.56 对话内持续工作接续核对与校准（2026-12-19）

- 用户明确补充：权威文档机制不只用于新对话无缝接续，也必须用于正在进行的对话中的工作接续、进度核对和基线校准。
- 规则：每个新批次、批次切换、工作线切换/暂停恢复、用户要求继续或核对进度、上下文漂移、工具中断/结果不明、证据冲突或基线不确定时，读取总控/工作线登记/专题主记录/最近 handoff，并刷新相关 GitHub 事实。
- 校准需对照四个维度：用户最新指令、权威文档当前有效决定、GitHub 实时事实、当前聊天临时计划。聊天内容不得覆盖已更新的权威事实；文档历史快照不得覆盖实时 GitHub。
- 冲突标记 `NEEDS_RECONCILIATION`；查明前暂停依赖该事实的操作。校准后汇报基线、已完成证据、未知/阻塞、授权边界和唯一下一步。
- 轻量原则：不要求每条消息全量读取仓库；对不改变项目状态的简单问答/文字润色可免全量校准。校准不构成额外操作授权。
- 本规则已同步 `DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` §10、`SESSION_HANDOFF_STANDARD.md` §10 和 `NEW_SESSION_RESUME_PROMPT.md` v3。
- 本决策状态：`ACCEPTED`（用户明确提出并确认适用范围）；本批仅为文档治理变更。

### 3.57 长期项目上下文连续性与持续校准作为可复用工程资产（2026-12-19）

- 用户提出：将本项目的权威文档接续与对话内持续校准机制明确整理为标准/规范和长期资产，使其可供其他长期开发项目复用，并作为解决长对话上下文、记忆限制和会话中断问题的一种工程方法。
- 新增通用主标准：`docs/LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md`，ID `STD-CONTINUITY-001`，版本 1.0。覆盖权威项目记忆架构、新对话冷启动、当前对话持续校准、讨论决策入库、批次 handoff、证据分层、授权边界、独立验收及跨项目采用指南。
- Device Finder 现有文档继续作为本项目的实施映射：`ENGINEERING_ASSET_REGISTRY.md` 登记资产；`DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` 与 `SESSION_HANDOFF_STANDARD.md` 负责具体操作；`NEW_SESSION_RESUME_PROMPT.md` 负责恢复指令；总控/工作线登记和专题账本继续保存本项目状态。
- 通用规范与项目实施必须分层：其他项目应映射自身的权威系统、状态模型、证据源和授权规则，不应照搬 Device Finder 专有路径、工作线 ID 或技术门禁。
- **状态边界：** 本项目通用规范文件已建立并入库；跨项目推广尚无独立实施证据；Device Finder 冷启动独立演练仍未通过/待执行。不得将“规范已建立”描述为“接续能力已验收”。
- 本次仅新增/更新 Markdown 治理文档；不改变项目技术优先级，不授权 runtime/tests/workflow/schema/build/deployment 修改、PR 合并、APK 安装、Armbian 操作或真机测试。


### 3.58 独立冷启动演练功能性验收与恢复完整性修订（2026-12-19）

- **验收状态：** COLD_START_REHEARSAL_PASSED（独立演练功能性验收通过）。独立新对话仅凭权威文档与实时 GitHub 事实，正确恢复了 #4029 P0、后续审计工作线、关键暂停事项、Stage-0 未 Exit、证据限制、授权边界及唯一下一步。验收依据与复核过程见治理事件 GOV-20261219-13。
- **事实核验范围：** 演练回复中的关键 HEAD、历史 Run #48475962975 / #49858388723 / #50225795258 / #50282226214、PR #13 / #15 及 #11 关键 Blob 对照，已在本批复核中与 GitHub 当前可读取记录交叉核对。历史 Run 的成功只适用于其精确 tested SHA，不代表当前 HEAD 的 CI 或真机通过。
- **发现并修复的遗漏：** 演练回复只列出 7 条工作线，而 WORKSTREAM_REGISTER 实际有 9 条。缺失 WS-SOURCE-AUDIT（全源码/跨模块审计覆盖方法）与 WS-THIRD-PARTY（第三方审计制度及供应方能力矩阵）。已明确区分 WS-AUDIT、WS-SOURCE-AUDIT、WS-THIRD-PARTY 三条不同工作线，并将九条工作线完整清单加入 v4 冷启动提示词。
- **状态区分：** 本次独立演练本身通过；本治理批次负责把验收结果与改进项持久化。v4 提示词尚待第二次独立复测，故不宣称修订后的恢复完整性已再次验收。
- **当前最高优先级与边界不变：** WS-FIELD #4029 仍为 P0 / BLOCKED-INVESTIGATING，原始现场日志和 message_id 证据链仍是唯一下一步；根因 UNKNOWN。未获新授权不修改 runtime/tests/workflow/schema/build/deployment，不合并、不安装、不部署、不重启服务、不启动真机测试。
- **本批范围：** 仅 Markdown 治理文档；docs-only 不代表 runtime CI。没有执行 PR merge、APK 安装、Armbian 操作或真机测试。


### 3.59 v4 独立冷启动复测通过（2026-12-19）

- **Batch:** `BATCH-CONTINUITY-COLDSTART-V4-2026-12-19-01`；详见工作线登记册 §12 与 `HANDOFFS/HANDOFF-20261219-V4-COLDSTART-01.md`。
- **验收：** v4 提示词在独立新对话中作为首条项目指令执行；仅依生产权威分支文档与本轮 GitHub 事实恢复项目状态。九条工作线全部识别，稳定 ID、优先级、状态和职责边界正确，WS-AUDIT / WS-SOURCE-AUDIT / WS-THIRD-PARTY 未混淆。标记 `COLD_START_REHEARSAL_PASSED`。
- **实时生产基线：** 本次演练开始时 HEAD `d877e4ba84414615ec38d8428d66d85c691d0354`，经 PR #1 head 核验；该 HEAD 只修改 v4 提示词文档，无匹配 Push Run。后续治理记录提交另行推进分支 HEAD；不得把演练开始 SHA 写成记录提交后的最新 HEAD。
- **P0 证据边界：** #4029 Run `49858388723` 精确测试 SHA `6bd346eb9cbd642e920212b5c62a048d19ce18f4`，10/10 Jobs completed/success；artifact ID `17029367039`，936,802 bytes，ZIP SHA-256 `a119738d6445f7eb1c054b4da9fdd763af1ac71c1c638a474bbe10428b82da8c`。不证明现场安装 APK 字节身份、真机问题已解决或设备复测通过。
- **当前最高优先级：** WS-FIELD / #4029 / `PHONE-ISSUE-0001` 仍 `OBSERVED / INVESTIGATING`，根因 `UNKNOWN`。设备 APK SHA、精确复现、message_id 和手机/对端/服务端原始日志仍缺；唯一下一项技术任务是只读取得这些日志并建立单条消息端到端时间线。
- **候选边界：** PR #10/#11/#13/#14/#15 仍 Open/Unmerged。PR #13 base `a0bfe2146504be6a5561535166476c4a9eb6b7b2` 相对生产 HEAD `d877e4ba84414615ec38d8428d66d85c691d0354` 落后 88 commits；PR #15 Run `50282226214` 测试旧 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe`，不是 PR head `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`。
- **授权：** 本批仅文档治理与只读 GitHub 核验；未修改 runtime/tests/workflow/schema/build/deployment，未合并、安装、部署、重启服务或启动真机测试。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


### 3.60 冷启动与对话校准的只读保护（RECOVERY-READONLY-001，2026-12-19）

- **用户决定：** 用户明确同意冷启动和当前对话校准采用“先只读恢复、报告、再经确认写入”的规则。
- **适用入口：** `COLD START`（新对话完整恢复）与 `IN-SESSION CALIBRATION`（当前对话轻量校准）。两者均默认只读。
- **只读阶段：** 可读取权威文档、核验 GitHub HEAD/PR/Run/Jobs/Blob SHA、比较证据并识别缺口；在恢复/校准报告提交前，不创建、修改、删除或提交任何项目文件。发现遗漏、过期或冲突只报告，不自动修补。
- **授权阶段：** 报告当前基线、事实、未知/冲突、授权边界和建议下一步后，等待用户批准具体写入范围。明确授权仅覆盖批准范围；不得扩大为跨文件同步或 runtime/测试/部署操作。
- **中断保护：** 恢复过程若中断，重新核对 HEAD、目标文件内容和 Blob SHA，确认是否存在部分副作用，避免重复写入。
- **口令：** `冷启动` = 完整只读恢复；`校准` = 轻量只读核对；`冷启动并修复` = 先报告再按明确范围修复；`校准后继续` = 先只读校准再继续已有明确授权工作，不自动写恢复文档。
- **与即时入库关系：** 本门禁仅在恢复/校准阶段暂缓通常的即时入库；用户确认后再处理待记录项。正常工作阶段的记录责任不变。
- **边界：** 该规则降低错误写回、重复副作用和状态漂移风险，不保证平台不会卡死或中断；不改变项目技术优先级，不授权 runtime/tests/workflow/schema/build/deployment 修改、PR 合并、APK 安装、Armbian 操作或真机测试。

**记录状态：** `ACCEPTED`（用户明确同意）。


### 3.61 v4.1 冷启动报告核对与 PR 状态补全（2026-12-19）

- **批次：** `BATCH-CONTINUITY-COLDSTART-V4.1-2026-12-19-01`；提示词 `NEW_SESSION_RESUME_PROMPT.md` v4.1，Blob SHA `7513f6991d74c021c3b1b28817789d445034b6f8`。本轮核验起点 HEAD `20d78d93fe86d81373b8287c9f988bd086e6b3ac`。
- **复测记录：** 用户提供了另一独立新对话的 v4.1 COLD START 报告；该报告声明只读并恢复九条工作线与九项暂停事项。本对话核对提示词 Blob、工作线清单、暂停登记，以及指定 PR 状态。状态记为 `COLD_START_REHEARSAL_V4.1_REPORTED_PASS`，不声称本对话重新完成独立冷启动。
- **PR #9：** 当前 Open、非 Draft、Unmerged；base `test/primary-snapshot-base-20261210`，head `fix/primary-snapshot-dispatch-20261210`。纳入恢复报告 PR 覆盖清单。
- **PR #12：** 当前 Merged；base/目标分支 `test/lan-p2p-recovery-init04-integration-20261217`；merge commit `339951bd1a35fe2a09a335d4d9ba0e95869e338f`。该合并发生在隔离测试分支，不是生产分支同步。
- **#4029 编号约定：** 采用用户确认的表述“Run #4029，Run ID：`49858388723`”。
- **一致性修订：** `WORKSTREAM_REGISTER.md` §14 和 `ENGINEERING_ASSET_REGISTRY.md` §14 补充 v4.1 记录；历史 v4 记录保留为历史，不回写为 v4.1。
- **技术状态：** WS-FIELD / #4029 仍 P0 / BLOCKED / INVESTIGATING，根因 UNKNOWN；仍需只读收集现场原始日志并建立 message_id 时间线。Stage-0 状态与既有门禁不变。
- **授权/副作用：** 仅 Markdown 治理文档；未修改 runtime/tests/workflow/schema/build/deployment，未合并 PR、安装 APK、部署/重启 Armbian 或执行真机测试。docs-only 不代表 runtime CI 通过。


### 3.62 ZTE 12/18–22 日志审计总台账（2026-12-22）

- **专题权威明细：** `docs/ZTE_LOG_AUDIT_ISSUE_REGISTER_20261222.md`。该文件统一 LT-01～LT-24 逐项问题、源码锚点、现场日志证据边界、长消息分片/ACK、Rescue2 ValueError、网络切换/EBADF、日志体积与后续关闭标准。
- **审计基线：** `shua00/rebackmyphone3` 的 `test/zte-init04-ready-gate-20261216`，commit `6bd346eb9cbd642e920212b5c62a048d19ce18f4`；Run #4029 / ID `49858388723`，10/10 Jobs success。生产权威分支在本批文档工作开始时核对为 `9d2a27c068e888d2a39b80596b9c784640a17e1e`；不得把审计候选 SHA/CI 误写成生产运行时代码验证。
- **结论状态：** 9 批只读源码审计完成，覆盖 LT-01～LT-24；标记 `AUDIT_COMPLETE / FIX_NOT_STARTED / DEVICE_NOT_VERIFIED`。本批没有修改 Android runtime、Python 服务、测试或 workflow；没有修复后 CI 或真机回归。
- **长消息证据更新：** 专题索引 `docs/ZTE_LONG_MESSAGE_E2E_EVIDENCE_20261222.md` 关联 message_id `a9047ddc-3468-4c33-8dbe-8255c5e7ec61`：Redmi 4X 378/378 fragment ACK 且 18:50:54 final `chat.ack persisted`；Note8 378/378 且 18:51:31 final `chat.ack persisted`。Rescue2 仅 31 个唯一 fragment ACK，无该消息 final ACK，目标持续 2/3 pending。Rescue2 同时段 39 条 fragment receive 与 7 条 899-byte ValueError reject 强相关，但缺 message_id/index，尚不能逐包映射。
- **仍未闭合：** Note8 持续无法取得新定位的系统原因；EBADF 具体触发时序；Rescue2 899/660-byte ValueError 的具体解码条件、该消息完整组装/durable commit/final ACK；27.60MB/天日志的模块级字节分布。
- **独立诊断边界：** PR #16 / Run #4137（8 Jobs completed：7 success、1 skipped build；Python 625 tests、1 skipped）是 Rescue2 诊断/接收端测试证据，不是 Android ZTE 修复，不证明 final ACK 或 4X 交付；PR 仍 Draft/Open/Unmerged。
- **下一步：** 只读审计 Rescue2 decode/fragment store/assembly/final ACK 的失败分支，使用诊断 reason_code 定位 899/660-byte ValueError；不合并 PR #16，不修改生产 runtime。不得因 LT 编号存在而批量修改，也不得将源码审计完成写成问题已修复。
- **授权与副作用：** 本次仅 Markdown 治理文档；未修改 runtime/tests/workflow/schema/build/deployment，未合并 PR、安装 APK、部署/重启服务或执行真机测试。docs-only 不代表 runtime CI 通过。


### 3.63 单条长消息端到端证据关联（2026-12-22）

- **专题索引：** `docs/ZTE_LONG_MESSAGE_E2E_EVIDENCE_20261222.md`；固定目标 message_id `a9047ddc-3468-4c33-8dbe-8255c5e7ec61`。
- **4X：** ZTE ADB 日志记录 378/378 唯一分片索引 ACK；18:50:54 收到并持久化最终 `chat.ack`。按固定 Android 接收源码，最终 chat.ack 仅在完整消息 Inbox commit 后发送。
- **Note8：** 378/378 唯一分片索引 ACK；18:51:31 收到并持久化最终 `chat.ack`。
- **Rescue2：** ZTE 仅持久化 39 条 fragment ACK 记录、31 个唯一索引（0–31 中缺 27）；没有该 message_id 的 final `chat.ack persisted`，Outbox 目标持续 2/3 pending。
- **Rescue2 运行时相关性：** Rescue2 日志在同一时间/IP窗口收到 39 条 `chat.fragment`，并记录 7 条 899-byte ValueError reject；因旧日志无 message_id/index/reason_code，只能定为强相关，不能逐包映射。Rescue2 的完整组装/durable commit/final ACK 仍未证实。
- **结论：** 本样本中 Android 4X/Note8 接收成功；未闭合目标是 Rescue2。优先查 Rescue2 decode/schema/fragment store/assembly/final ACK，不先把失败归因于 Android 分片缓存。
- **本批副作用：** 仅新增/更新 Markdown 证据文档；未修改 runtime/tests/workflow、未合并 PR、未部署服务、未安装 APK、未执行真机复测。


### 3.64 Stage-0 三服务进程 E2E 进度纠偏与登记闭环（2026-12-22）

- **纠偏原因：** 实时核对发现，当前登记册仍将 WS-STAGE0 标记为 `PLANNED / NOT PASSED`，并要求从零建立三服务独立进程 harness；但 PR #14/#15 已完成该基础设施和若干进程级验证。旧状态属于进度登记遗漏，不是工作未执行。历史 §3.1、§3.2 及 §3.55/§3.59/§3.61 中“尚缺/PLANNED”的描述，除其当时历史语境外，已由本节更新当前状态。
- **PR #14：** `test/stage0-three-service-e2e-20261218`，当前 HEAD `4ac2c6e5b750335f7d2c6c67927da5df53e23819`，base 为隔离分支 `test/lan-p2p-recovery-init04-integration-20261217`。Run [#4078](https://github.com/shua00/rebackmyphone3/actions/runs/50225795258)，ID `50225795258`，精确测试该 HEAD，10/10 Jobs completed/success。复用 `tests/test_stage0_listener_isolation.py` 的真实独立 OS process harness，补充 server2 独立重启、chat.py/rescue2.py 重新建立路由、server2→两服务反向投递，以及逐目标 durable ACK/outbox delivered 断言。PR 当前 Draft/Open/Unmerged。
- **PR #15：** `test/stage0-cross-platform-faults-20261218`，当前 HEAD `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`，以 PR #14 候选分支为 base。Run [#4100](https://github.com/shua00/rebackmyphone3/actions/runs/50282226214)，ID `50282226214`，实际测试 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe`；11 Jobs 中 10 success、1 build skipped，Windows Stage-0 三服务进程 E2E job success。测试 SHA 与当前 PR HEAD 不同；比较确认两者之间 8 commits 仅修改 5 份 Markdown 文档，代码、测试和 workflow 未变。因此可将 Run 作为当前代码/测试内容的有效历史验证，但状态必须标为 `CI_STALE_FOR_HEAD_DOCS_ONLY`，不能称当前 PR HEAD 被该 Run 精确验证，也不能把 skipped build 写成 Android build 通过。PR #15 不仅增加 Windows 运行覆盖：候选还在 `lan_p2p_core.py`、`chat.py`、`rescue2.py`、`server2.py` 中接入 Windows UDP ICMP connection-reset 配置，并增加 POSIX server2 shutdown/port-release 测试；这些均为隔离候选内容，不是生产同步。PR 当前 Draft/Open/Unmerged。
- **PR #16：** `test/rescue2-fragment-diagnostics-20261222`，HEAD `a9f2658d8d97df2260a9ef65907be15e0d91f212`，base 为生产权威分支在建 PR 时的 SHA `9d2a27c068e888d2a39b80596b9c784640a17e1e`。Run [#4137](https://github.com/shua00/rebackmyphone3/actions/runs/51054382293)，ID `51054382293`，精确测试该 HEAD，8 Jobs completed：7 success、1 build skipped；Python `unittest` 625 tests，1 skipped。新增真实 UDP 378-fragment 重传/final ACK 丢失恢复测试、独立 OS receiver process 重启后续收并完成 durable assembly/final ACK 测试，以及 Rescue2 生命周期诊断字段。PR 当前 Draft/Open/Unmerged。该测试证明候选代码在受控 loopback/独立进程环境下的测试行为，不证明现场 ZTE→Rescue2 样本已交付，也不证明当前设备已安装该候选。
- **当前 WS-STAGE0 状态：** `IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT`。三服务独立进程 harness 不再是 PLANNED，不得重新从零建立。已验证子项包括：独立进程基础、双向投递/持久化 ACK、server2 独立重启后路由恢复、Windows 进程级运行覆盖、候选 Rescue2 真实 UDP 378 分片重传及接收进程重启恢复。PR #14/#15/#16 均未合并生产；#14/#15 还在隔离分支链上；候选 CI 不构成生产或设备验证。
- **剩余 Stage-0 门槛：** 仍须按总控原矩阵逐项核对真实 DB topology/scope、challenge/ACK 边界、短/长消息、fragment ACK/retry/recovery 的失败与竞态、三服务各自 shutdown/port release、Windows/Linux 精确代码覆盖、当前候选 SHA 的完整 CI，以及暂停的 Armbian 主机/systemd 与发送端恢复门禁。不得从 PR 描述或单个通过测试推断矩阵全部完成；Stage 0 保持 `NOT PASSED / NOT EXIT`。
- **现场问题隔离：** ZTE 目标消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61` 的 4X/Note8 final ACK 已确认，Rescue2 仍未见 final ACK、持续 2/3 pending。PR #16 的新诊断能力尚未证明已部署到现场运行实例；旧日志仍缺 message_id/index/reason_code。不得把候选 E2E 通过等同于该现场故障关闭。
- **登记闭环规则（新增）：** 每个重要工作批次结束时，必须在同批次或紧随其后的权威文档更新中登记：工作线 ID、PR/分支、base 与 HEAD SHA、Run ID/Run number、Run 实际测试 SHA、Job 终态、测试数量/关键测试覆盖、覆盖边界、未覆盖项、PR 是否合并、是否生产同步/部署/安装/真机验证、下一步。若 HEAD 与 tested SHA 不同，必须做 compare 并明确代码/测试/workflow 是否变化；不能只写“CI通过”。
- **跨文档一致性规则：** `GOVERNANCE_MASTER.md`、`WORKSTREAM_REGISTER.md`、专题 ledger 与治理事件中的当前状态必须一致。旧段落若保留，明确标注为历史快照/已被何处更新；不得让“当前 PLANNED”与“已有通过的候选测试”并存。测试候选成果只能更新对应子项成熟度，不能自动升级为生产、部署或设备状态。
- **授权/副作用：** 本批只做 Markdown 治理修订；不修改 runtime/tests/workflow/schema/dependencies/build，不创建分支、不合并 PR、不安装 APK、不部署/重启服务、不执行真机测试。文档提交无匹配 runtime CI 时不得标记 CI success。

### 3.65 Stage-0 剩余验收矩阵审计（2026-12-22）

- 批次：BATCH-STAGE0-MATRIX-2026-12-22-01；明细见 WORKSTREAM_REGISTER.md §18。
- 范围：只核对 Python 三服务独立进程/接收链门槛与 PR #14/#15/#16、历史 Listener Harness 的现有证据；不替代 Stage-0 六条审计线的完整 Exit 审查。
- 候选正向证据：PR #14 Run #4078 / ID 50225795258，tested SHA 4ac2c6e5b750335f7d2c6c67927da5df53e23819，10/10 Jobs success，包含三服务独立进程、server2 重启、反向投递与 per-target durable ACK；PR #15 Run #4100 / ID 50282226214 的 Windows 三服务 process E2E Job success，但 tested SHA da36a6bf371ea9db638de4d018b9bed48cb891fe 与 HEAD 4331df0185300fc3ccc3e00cb03c8de0e6f03a29 不同，8 commits docs-only，保留 CI_STALE_FOR_HEAD_DOCS_ONLY；PR #16 Run #4137 / ID 51054382293，7 success、1 build skipped，Python 625 tests / 1 skipped，覆盖受控 UDP 378-fragment 重传/final ACK loss/restart recovery。
- 历史补充：Run #3163 已有三服务真实 UDP Listener 子进程 Ready、peer.hello/peer.ack、nonce-bound challenge ACK、SIGTERM 与 UDP port rebind 证据；历史 SHA/CI 不可直接代替当前候选 SHA 完整 CI。
- 矩阵结论：已有候选级正向证据的测试基础不得重做。DB topology/scope、challenge 负向边界、短消息显式边界、fragment 故障组合、三服务逐一 shutdown/port release、统一候选 SHA 完整 CI、Armbian systemd/installed-version 仍部分或未验证。逐项状态见工作线登记册 §18。
- PR/生产/设备边界：PR #14/#15/#16 均 Draft/Open/Unmerged；未生产同步、未部署、未安装 APK、未执行真机或 Armbian 主机验收。PR #14 Build APK Job success 不等于 Android unit tests/设备验证；PR #15/#16 build Job skipped。
- WS-STAGE0 状态不变：IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT。本轮仅完成矩阵审计与文档登记，不修改 runtime/tests/workflow，不创建分支，不合并 PR。
- 唯一下一步：M1 定点复核既有测试文件/方法/断言，确认矩阵中的真实缺口与登记缺口；仅对证实的缺口提出最小增量测试。


### 3.66 ZTE日志增长与发送链高频预构建归因（2026-12-23）

- 优先级：WS-FIELD P0；本轮将ZTE日志增长专项置于Stage-0一般性补缺之前。Stage-0状态不变，M1暂缓。
- ZL-01结果：按日志行时间戳筛选12/21，133,535行、29,043,099 bytes（27.70 MiB）；CHAT 28,940,991 bytes（27.60 MiB，99.65%）。43,997条分片构建日志为最大单一事件类型，占当日全部日志35.06%。
- ZL-02结果：单条长消息add4ca81-bd79-4aeb-b558-afcbaf2075e8（113,186字符、378片）在12/21产生43,997条分片构建日志和8,791次发送入口记录。8,741次（99.43%）的目标快照为7个固定目标、2个已ACK、5个待ACK，但仅1个有可用端点、4个无端点。源码先对所有未ACK目标构建完整JSON/HMAC分片，再做路由/发送预算检查，造成无路由目标重复预构建。
- 生产源码交叉核对：当前生产HEAD 07d473bec2afd698d6225eade4e60688dfdd93b1的TrackingService.java Blob b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03仍有同类全量预构建结构；生产LanChatRetryPolicy.java Blob 9b54f461d10ec26678ba4a9c3d1da4b06d501f85的Peer discovery cooldown和Outbox首轮重试均为1,500ms。生产FileLogger.java Blob 7cb7dab4206e237b7c1fb2010641b267747cd4bb每条日志单独open/write/flush/close并扫描旧日志目录；12/21有132,422条CHAT日志记录。
- 候选与安装身份：分片构建诊断包装器来自只读审计候选分支test/zte-init04-ready-gate-20261216 HEAD 4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa；现场日志有相同诊断字段，但没有安装APK SHA/BuildConfig commit身份，不能据此断言设备安装包精确来源。生产分支确认的是底层重复预构建结构，不是该诊断字段。
- 测试缺口：现有测试覆盖分片拆组、重试策略、每目标发送预算/恢复和日志格式；未覆盖混合目标可达性下的唤醒节奏、无路由/未到期目标的预构建抑制、跨重试包复用、高频日志I/O负载。
- 系统告警边界：用户报告间歇出现“系统安全服务耗电过快”；本轮没有告警时刻、BatteryStats或bugreport，不能证明系统告警由Device Finder引起。重复JSON/HMAC构建、Outbox调度和逐条文件I/O是可能的资源开销机制，系统告警因果关系仍为UNVERIFIED。
- 状态：ZL-01_COMPLETE / ZL-02_COMPLETE / NO_RUNTIME_CHANGE；未修改runtime/tests/workflow，未创建分支、合并PR、构建/安装APK、部署或真机测试。
- 唯一下一步：ZL-03：基于生产HEAD设计最小候选修复和回归门禁，先抑制无路由/预算未到期/已耗尽目标的无效全量预构建，再安全复用稳定消息/目标的已认证分片包，修正混合目标下Outbox唤醒节奏，并验证FileLogger负载；不降日志级别、不删日志、不直接改生产runtime。Android系统告警因果调查需另采集告警时间与电池统计。

### 3.67 ZL-03修复原则与跨模块资源审计要求（2026-12-23）

- **修复原则：** 事件驱动感知、近零空闲资源、及时且可靠投递必须同时成立。发送/重试/发现/恢复先判断是否存在真实执行机会，再消耗编码、认证、网络、存储和唤醒资源；不可达目标不得拖慢可达目标。
- **最小修复顺序：** (1) 逐目标发送资格预检查前移，过滤已ACK、预算耗尽、尚未到期及无可用路由/端点目标；仅为当前具备发送资格的目标构建数据包。(2) 保留真实发送阶段事务性markAttempt、RouteBinding、Socket/Listener Lease/generation复核和Path A真实失败→Path B既有处理链。(3) 将重试/唤醒调度按目标状态与最早有效事件校准；无路由目标采用网络事件驱动恢复及低频、有界探测。(4) 先测量，再决定是否需要跨重试复用认证分片包；首轮不引入缓存。(5) FileLogger吞吐/批量I/O作为独立后续优化，不与发送准入首轮混做。
- **短长消息统一要求：** 短消息和长消息共用发送入口与Outbox重试路径，均须经过逐目标准入；短消息验证单数据报构建抑制，长消息验证多分片编码/认证、ACK窗口和最终chat.ack语义。不能只修长消息。
- **资源与可靠性不变量：** 不可发送目标不消耗发送尝试预算；可发送目标不被不可达目标阻塞；ACK与持久化语义不变；目标恢复后及时续投；消息/Peer身份不变；最终发送绑定有效Route/Socket/Listener Lease；Path A真实失败仍走Path B；目标数增长时计算量主要随真正需要发送的目标增长。
- **未来代码审计强制检查项：** 每次审计追踪“事件/状态感知→资格判定→资源构建→调度/唤醒→实际I/O→确认/持久化→失败恢复”完整链路；检查无事件时是否空转、不可达/过期/已ACK/预算耗尽对象是否触发昂贵工作、重复编码/认证/序列化/DB/文件I/O、调度是否有界、单个坏目标是否拖累健康目标、状态变化能否唤醒恢复、预检查与最终门禁之间的竞态、资源上限/释放、短长消息与单多目标覆盖。
- **审计证据要求：** 提供源码调用链/精确方法锚点、状态矩阵、资源工作量随目标/消息规模变化分析、正反向测试和故障注入；测试断言无效构建/唤醒为零或受明确上限约束，而不只检查最终送达。CPU时间、墙钟时间、唤醒次数、I/O字节、日志字节必须区分。
- **关闭门槛：** 至少覆盖1个可达目标+多个无路由目标、短/长消息、目标离线后恢复、ACK迟到/重复、预算耗尽、网络切换、Path A真实发送失败后Path B。候选SHA须有完整适用CI终态；设备结论绑定实际安装APK SHA和现场日志。不得以降低日志级别、删除必要诊断、放宽ACK/重试可靠性或取消安全门禁换取性能改善。
- **状态：** ZL-01_COMPLETE / ZL-02_COMPLETE / ZL-03_DESIGN_BASELINED / IMPLEMENTATION_NOT_STARTED / DEVICE_NOT_VERIFIED。此设计不等于修复完成，不授权生产runtime同步、安装或部署；系统安全服务耗电告警因果关系仍为UNVERIFIED。


### 3.68 ZL-04分支与测试覆盖复核结果（2026-12-23）

- 复核基线：生产权威分支feature/lan-p2p-v2-only，HEAD `6d48010604b84ab0e2e235f703e82c1efdaed69c`。已读取仓库现存分支清单，并对与LAN聊天发送、重试、路径准入及分片诊断最相关的候选分支做比较。
- 复用判断：未发现适合直接作为本轮工作基线的现存候选。test/fragment-build-observability-20261222（ahead 1324 / behind 264，merge-base 3f48995…）、test/zte-init04-ready-gate-20261216（1312/264）、test/lan-p2p-log3776-recovery-20261215（1290/264）、test/lan-p2p-recovery-init04-integration-20261217（1366/264）均与当前生产HEAD明显分叉；test/r-discovery-resource-characterization-20261210（210/264）也分叉；test/r-ack-retry-gate-cleanup-20261210虽仅ahead 7，但behind 268且merge-base更旧；feature/lan-p2p-v2-only2相对当前HEAD落后2406提交。不得直接在这些旧分支上叠加本轮修复。
- 候选建立：已创建唯一隔离分支`test/zl04-target-admission-20261223`，起点SHA精确等于生产HEAD `6d48010604b84ab0e2e235f703e82c1efdaed69c`。当前候选尚无代码改动、无PR、无CI Run。
- 当前生产测试已覆盖：LanChatRetryProbeAdmissionTest中的ACK后排除定向探测与按Peer筛选恢复消息；LanChatRetryPolicyTest中的重试/唤醒间隔与未尝试路由5秒探测上限；LanChatStorePersistenceTest中的固定收件人、持久化ACK和每目标8次预算；LanChatTargetDispatchCoordinatorTest/LanChatTargetDatagramDispatcherTest中的最终发送ACK门禁、并发隔离、真实loopback UDP与过期Path Lease拒绝；LanP2pFragmentsTest中的分片/组装和坏片拒绝。
- 关键测试缺口：上述测试没有证明“无路由/未到期/预算耗尽目标在昂贵构建前被过滤”，没有短消息/长消息混合可达性构建计数断言，也没有把一可达多不可达目标的Outbox唤醒与构建次数端到端关联。现有重试策略测试只验证策略函数，不代表混合目标真实调度链正确。
- 旧分片观测分支中的FragmentBuildTimingTest主要验证elapsed/uptime/thread CPU诊断计算与WakeLock guard生命周期，不是发送目标准入测试；该分支与当前HEAD高度分叉，不直接复用。
- 当前生产调用链锚点：`sendLocalUdpMessage()`→`transmitLocalUdpMessage()`（TrackingService.java，生产Blob b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03）→读取固定目标及聚合预算→构建preparedPeerPackets/preparedPeerFragmentPackets（约行7009–7181）→`transmitLocalUdpMessageInternal()`（约行7437起）→路由绑定和最终markAttempt/dispatch。Outbox重试复用同一发送入口。首轮应聚焦构建前逐目标准入与可观测构建计数，不改最终dispatch门禁。
- 范围边界：本轮只完成复核并建立候选分支；生产分支只回写治理文档。没有修改任何runtime/tests/workflow、没有合并PR、构建/安装APK、部署或真机测试；未运行CI。系统安全服务耗电告警因果仍为UNVERIFIED。
- 下一步唯一主任务：在`test/zl04-target-admission-20261223`上实施首轮逐目标准入修复及最小测试；先验证资格判定所需的目标预算、重试到期和当前Route/Endpoint状态能否在一致快照中取得，避免把“有Peer对象”误判为“当前可发送”。

### 3.69 ZL-05A目标重试快照与准入策略基础（2026-12-23）

- 候选分支：`test/zl04-target-admission-20261223`；基线`6d48010604b84ab0e2e235f703e82c1efdaed69c`；本批候选HEAD `e010408bc593648c1540f58d123cb456a955cd1e`。
- ZL-05A已在候选中补齐目标重试快照：`LanChatStore.Target`新增`lastAttemptEndpoint`与`lastAttemptAtMs`；`loadTargets()`从现有SQLite列`last_attempt_endpoint`/`last_attempt_at`读取。数据库schema本身已有这些列，无schema版本变更。
- `LanChatRetryPolicy.isTargetBuildEligible()`新增为只读、advisory策略：排除ACK目标、达到每目标预算上限的目标、无候选endpoint的目标；首次尝试或endpoint变化可立即准入；同endpoint重试按现有`retryDelayAfterAttemptMs()`判断是否到期。最终事务性`markAttempt()`仍是权威门禁，不能由该方法替代。
- 新增`LanChatRetryPolicyTest`覆盖ACK/预算/空endpoint/同endpoint未到期与到期/endpoint变化；`LanChatStorePersistenceTest`覆盖重试endpoint和时间戳进入目标快照。
- **重要边界：** 以上只完成元数据暴露和纯策略基础，尚未接入`TrackingService.transmitLocalUdpMessage()`预构建循环，故当前候选运行行为尚未减少任何实际packet/fragment build。统一RouteBinding与单监听器缓存回退的只读路由快照、构建循环接入及短/长消息混合目标构建计数仍待ZL-05B。
- 候选相对基线目前4 commits、4个文件变更；无PR、未合并。没有修改生产runtime/tests/workflow；生产分支本批仅回写Markdown。
- CI证据：候选分支当前Actions runs查询为0。现有Build APK workflow的push分支过滤不包含该候选分支；workflow_dispatch尚未执行。因此新增测试**未运行**，不能标记通过。当前环境也未能clone仓库执行本地Gradle测试。
- 状态：ZL-05A_CODE_ADDED / NOT_INTEGRATED / TESTS_NOT_RUN / CI_NOT_RUN / DEVICE_NOT_VERIFIED。ZL-05总修复仍未完成；不生成/安装APK、不部署、不做设备验证。
- 下一步：ZL-05B抽取与复用当前真实RouteBinding/单监听器缓存回退选择，取得一致的目标发送资格快照，再只为准入目标构建；同时处理ACK观察集合与实际已构建目标集合的一致性，保留发现/challenge行为、最终门禁及Path A→Path B真实失败链。


## 3.70 ZL-05B：目标预编码准入审计补充（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 的 ZL-05B 源码复核确认：当前 `transmitLocalUdpMessage()` 在进入 `transmitLocalUdpMessageInternal()` 路由解析前，已对所有未 ACK 固定目标执行单包编码/分片构建；实际主路由选择（`LanAdaptiveRouteSelector.selectPrimaryBinding()`、当前绑定校验及单监听器缓存路由约束）发生在后续阶段。仅把 ZL-05A 的 `isTargetBuildEligible()` 接入预编码循环仍不充分，必须先用与真实发送一致的路由规则生成只读路由快照，并以实际准备发送的目标集合建立 ACK 等待集合。预检仅用于避免无效构建，发送前仍须重新验证 RouteBinding、Socket/Listener Lease、generation，并由 `markAttempt()` 做事务性最终准入。

另确认 `LanP2pProtocol.encode()` 以通用 `IllegalArgumentException` 表示超出 `MAX_DATAGRAM_BYTES`，而 `TrackingService` 当前捕获任意 `Exception` 就回退分片。协议校验/JSON/HMAC 等非超限异常不应被误判为超长消息。后续实现应引入明确的“数据报超限”异常类型，只有该异常允许单包转分片；其他异常必须保留为真实构建失败。

本批仅完成源码链路审计与修复约束细化；没有新增候选代码、没有运行测试/CI、没有 APK 或设备验证。生产运行时代码未修改。状态：`ZL-05B_AUDIT_COMPLETE / IMPLEMENTATION_PENDING`。


## 3.71 ZL-05B-1：数据报超限异常分类（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 已新增 `LanP2pProtocol.DatagramTooLargeException`，仅在编码完成且 UTF-8 数据报字节数超过 `MAX_DATAGRAM_BYTES` 时抛出。`TrackingService` 的广播与定向消息预编码路径现在仅捕获该专用异常并回退到 `chat.fragment`；协议类型/字段/Unicode/认证等其他异常不再触发分片回退。新增 `LanP2pProtocolDatagramLimitTest` 覆盖有效超限消息与无效协议类型两类边界。

候选 HEAD：`674b440ead1cac4929d23a901d891a34a9ecedd0`（相对 ZL-04 基线 7 commits ahead，7 files changed）。源码回读确认两处回退均使用专用异常，未发现残留 `catch (Exception oversizedSinglePacket)`。测试已添加但尚未执行；CI、APK、设备均未验证。生产运行时代码未修改。状态：`ZL-05B-1_CODE_ADDED / TESTS_NOT_RUN / CI_NOT_RUN / DEVICE_NOT_VERIFIED`。


## 3.72 ZL-05B-2：实际路由资格解析抽取（2026-12-23）

候选 `test/zl04-target-admission-20261223` 已把 `TrackingService` 原发送路径中的固定目标路由解析抽取为 `resolveLanChatTargetRoutes()`，返回防修改包装的 `LanChatTargetRouteSnapshot`（端点、RouteBinding、真实路径验证目标集合）。抽取保留原规则：`LanAdaptiveRouteSelector.selectPrimaryBinding()` + `lanChatPathRegistry.isCurrentBinding()`；只有严格单 unicast listener、当前 socket/generation/lease、同路径/子网且 `store.hasFreshVerifiedPeerRoute()` 成立时，才允许 `LanChatCachedRoutePolicy.isEligible()` 缓存端点作为聊天候选。快照只供准入参考，真实发送仍需原有边界二次校验。

重要限制：当前调用点仍在 `transmitLocalUdpMessageInternal()` 的原路由解析位置，晚于 `transmitLocalUdpMessage()` 的单包/分片预构建。因此本步骤只是抽取和集中路由资格规则，尚未提前到昂贵构建之前，尚未抑制任何无路由目标的预编码，也未校准 ACK 等待集合。现有 `LanAdaptiveRouteSelectorTest`、`LanChatCachedRoutePolicyTest`、`LanChatPathRegistryTest` 覆盖其底层选择器/缓存策略/绑定生命周期，但本次未新增服务级快照集成测试；测试/CI/APK/设备均未执行。候选 HEAD：`b4c8693b670550f1d9741f5746975a8b64f6ebc2`。生产运行时代码未改。状态：`ZL-05B-2_ROUTE_RESOLUTION_EXTRACTED / NOT_YET_PREBUILD_ADMISSION`。


## 3.73 ZL-05B-3：构建前路由/重试目标准入已接入（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 已将 `resolveLanChatTargetRoutes()` 移到每目标短包/分片构建之前。对固定目标，先取得真实 path-scoped RouteBinding/严格单监听器缓存路由快照；逐目标再次查询 ACK；再用 `LanChatRetryPolicy.isTargetBuildEligible()` 对状态、attempt_count、last_attempt_endpoint、last_attempt_at 和候选 `IP:port` 做只读准入。只有通过路由、ACK、重试时间/预算准入的目标才执行 `buildAuthenticatedLanChatPacket()` 或 `buildAuthenticatedLanChatFragmentPackets()`。构建后创建仅包含成功准入目标的只读 RouteSnapshot，并传给串行发送路径；`pendingChatAckPeers` 继续由实际 dispatch endpoint 集合生成，因此不把未构建目标放入 ACK latch。

空目标首次发现广播仍独立构建广播包/分片；固定目标的 directed challenge、peer discovery 仍由原发送编排执行。发送边界的 `markAttempt()` 事务、RouteBinding/Lease/socket generation 最终校验及 Path B 失败处理未删除；ACK 在快照后到达时，构建循环还会再次查询 ACK，发送事务仍会再次裁决。新测试 `mixedTargetsOnlyBuildWhenRouteAndRetryAdmissionBothPass` 覆盖一可达/到期目标与无路由、退避未到、已 ACK、预算耗尽四类排除情形的纯策略计数。

验证限制：本次仅完成源码静态回读/结构核对；未执行 Gradle/JUnit，GitHub Actions 对候选 commit push 查询为 0 runs。`build.yml` 的 push 分支白名单不包含候选分支，当前工具也没有 workflow_dispatch 写动作；不能声称 CI/构建通过。无 APK/设备验证。候选 HEAD `75b0490fdfe7eb7f11b09633945a3183442f24b9`。生产运行时代码未改。状态：`ZL-05B-3_PREBUILD_ADMISSION_IMPLEMENTED / TESTS_AND_CI_PENDING`。


## 3.74 ZL-05B-3：候选 CI 全绿（2026-12-23）

更新 §3.73 的验证状态。候选分支 `test/zl04-target-admission-20261223` 最终 HEAD `d2f0c7924493f1306ca6313643a417cacd714385`。GitHub Actions Run `51209718083`：`success`，所有 8 个 jobs 成功。Python `validate-python`：613 tests，1 skipped，其余通过；Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 均通过。Android `build` job 成功：`gradle testDebugUnitTest assembleDebug` 通过；`gradle assembleRelease -PincludeDiagnostics=false` 通过；diagnostic/slim APK label 与 artifact upload 成功。Artifact `app-diagnostic-and-slim-apks`，ID `17612231150`，ZIP 831,096 bytes。

本轮中间失败已修正并由最终 run 覆盖：Python source-contract 测试从旧的“路由解析位于 internal sender”约束更新为“路由快照 helper 在预编码前调用”；协议测试加入 `RobolectricTestRunner`，修复 Android `org.json` stub 引起的两项测试失败。最终 Run `51209718083` 为本候选当前源码与测试的终态证据。候选分支 workflow push filter 仅在候选分支加入自身分支名以启用本次 CI；生产分支 workflow 未改。没有 APK 安装或真实设备验证。生产运行时代码仍未改，尚未合并。

状态：`ZL-05B-3_PREBUILD_ADMISSION_IMPLEMENTED / CI_GREEN / DEVICE_VALIDATION_PENDING`。


## 3.75 ZL-05B-4：构建准入诊断语义与耗时可观测性（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 已修正 ZL-05B-3 之后暴露的诊断命名/计时缺口：在 `resolveLanChatTargetRoutes()` 外围单独计量 `preLockRouteAdmissionMs`，不再让预锁路由查询成本从阶段耗时统计中消失；日志分别输出路由候选数 `routeCandidatePeerCount`、实际构建准入/ACK 等待数 `buildAdmittedPeerCount` 和已验证路径路由数。原 `reachablePeerCount` 及 ACK grace completion 对应计数均改为 `buildAdmittedPeerCount`，避免把“有路由但因退避未构建”的目标误称为不可达。日志对差额使用“未纳入本轮ACK等待”，并明确计数不改变重试、RouteBinding、Lease 或最终发送门禁。

候选最终提交：`42f225b0d2ab364dd2054bb9edeb8951bb4c4188`。Actions Run `51212108282`：Python 全量测试、Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 均已成功。Android build 首次尝试因 Maven Central 对多个依赖返回 HTTP 429 而失败（依赖下载限流，尚未进入源码编译）；已对失败 build job 发起单 job 重跑，当前仍在运行，故 Android 单元测试/Debug/Release 构建和 artifact 尚未有终态证据。此前旧静态断言对变量改名失配，已更新；Run `51211958447` 的验证作业全绿但 Android build 被路径过滤跳过，不能作为构建证据。

本批只调整诊断命名、阶段计时和对应静态测试，不改变目标准入策略、ACK 集合、重试时序或最终发送门禁。Path A→Path B 仍保留真实发送异常后调用 `tryLanChatFallbackDispatch()` 的源码链；本批没有新增服务级混合目标/短长消息构建计数集成测试，真实路径恢复、备用路径实际 UDP 和设备混合网络仍为证据缺口。生产运行时代码未修改、候选未合并、APK 未安装。状态：`ZL-05B-4_DIAGNOSTICS_UPDATED / NON_ANDROID_CI_GREEN / ANDROID_BUILD_RETRY_PENDING / DEVICE_VALIDATION_PENDING`。


## 3.76 ZL-05B-4：最终候选 CI 全绿（2026-12-23）

更新 §3.75 的 CI 终态。候选分支 `test/zl04-target-admission-20261223` HEAD `42f225b0d2ab364dd2054bb9edeb8951bb4c4188`。Actions Run `51212108282` 最终 `success`，8/8 jobs 全部成功。Python：613 tests，1 skipped，其余通过；Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 全部通过。Android build 重跑后成功：`gradle testDebugUnitTest assembleDebug` 与 `gradle assembleRelease -PincludeDiagnostics=false` 均通过，APK labeling 与 artifact upload 成功。Artifact `app-diagnostic-and-slim-apks`，ID `17612087315`，ZIP 831,532 bytes，SHA-256 `bbdd423ad15ee160b89a76a7d00e809aa9946c902f70a0ceb56c9eccc36b0842`。

首轮 Android build 失败原因为 Maven Central HTTP 429 依赖下载限流；只重跑失败的 build job 后成功，未修改依赖版本、构建配置或产品代码来规避限流。最终 run 覆盖候选 HEAD。无 APK 安装/真实设备验证；无生产运行时代码变更、无合并。服务级混合目标/短长消息构建计数集成测试及 Path A→Path B 实际备用 UDP 测试仍是后续证据缺口。

状态：`ZL-05B-4_DIAGNOSTICS_UPDATED / CI_GREEN / DEVICE_VALIDATION_PENDING`。


## 3.77 ZL-05B-5：可执行目标准入 seam、混合目标与备用 UDP 测试（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`98fb6d595758fe5945945db430aa287cdf2ee47c`。本批新增生产类 `LanChatTargetBuildAdmission`，将逐目标 route/ACK/retry 准入和昂贵 packet builder 调用组合为同一个可执行 seam；`TrackingService.transmitLocalUdpMessage()` 现在使用该 seam，不再单独维护一份未被真实服务调用的测试模型。对每个目标依次检查目标身份/状态、候选 endpoint 可解析、SQLite ACK 复核、`LanChatRetryPolicy.isTargetBuildEligible()`（重试预算、endpoint 变化、退避到期），全部通过后才调用 short packet 或 long fragment builder。builder 成功后才把 peer ID 放入返回准入集合；builder 异常向外传播，不能发布到 ACK 集合。服务再用该集合构造过滤后的 RouteSnapshot；内部 ACK latch 仍从该快照的 dispatch endpoint 集合生成。最终事务性 `markAttempt()`、RouteBinding、Socket/Listener Lease、generation 检查不变。

新增 Android 单元测试：
- `LanChatTargetBuildAdmissionTest`：混合目标仅一目标执行 builder；验证 no-route、ACK、backoff、budget-exhausted 目标零 builder 调用；短消息 builder 回调计数；113,186 字节长消息在准入后实际调用 `LanP2pFragments.split()`；路由恢复后无需重置既有 attempt count 即可重新准入；builder 失败不会返回 ACK 等待集合。分片测试启用 Robolectric，避免 Android `Base64` stub 环境异常。
- `LanChatTargetDatagramDispatcherTest.failedPrimaryLeaseSelectsVerifiedFallbackAndSendsRealUdpDatagram`：建立两个 path-generation/owner/lease，关闭 Path A socket 模拟主路径失败，选择仍有效的 Path B 认证路由，通过 `LanChatPathDatagramSender` + `LanChatTargetDatagramDispatcher` 向 loopback receiver 实际发送 UDP 数据报。另有 Python 源码契约检查服务主发送异常 catch 调用 `tryLanChatFallbackDispatch()`，fallback helper 调用真实 target dispatcher/path sender。

边界：备用路径的组件级真实 UDP、lease 和 generation 测试已通过；Robolectric 测试没有直接实例化私有的 `TrackingService.tryLanChatFallbackDispatch()` 完成完整服务对象端到端注入，服务 catch→fallback 调用关系目前由源码契约检查覆盖。因此仍不能把这项结果表述为完整 TrackingService 服务级 Path A 故障注入。ZTE/Note8/Redmi 4X 和多网络实机验证仍未执行。

最终 Actions Run `51215783726`：终态 `success`，8/8 jobs 成功。Python：616 tests，1 skipped；Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 全部成功。Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 成功。Artifact `app-diagnostic-and-slim-apks` ID `17614145993`，ZIP 834,069 bytes，SHA-256 `f96c5fe9107d541770831ad2680aa468b96cbcf4b4abc87ce0276b0dd774068a`。

过程中的失败均已修复并由最终 Run 覆盖：早期 Python 静态断言与 ACK 集合代码的真实写法不一致；Android 单元测试先后暴露测试方法落在类外、缺少 `assertNotNull` import、长分片测试未启用 Robolectric 三项测试 harness 问题。没有通过放宽生产门禁或跳过测试来处理。最终候选 CI 全绿。无 APK 安装/实机验证；生产运行时代码未修改、候选未合并。

状态：`ZL-05B-5_ADMISSION_SEAM_AND_COMPONENT_FALLBACK_TESTS_COMPLETE / CI_GREEN / SERVICE_ORCHESTRATOR_E2E_AND_DEVICE_VALIDATION_PENDING`。


## 3.78 ZL-05B-6：TrackingService 主路径失败后的 Path B 服务级接管验证（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`a7996a11c6a2f8e2f78a3da86cad4e68f5eeb348`。本批把此前组件级 fallback 测试提升为真实 `TrackingService` 对象上的服务级故障注入：由服务拥有的 `LanChatPathRegistry`、`LanChatListenerRuntime`、`LanPathLifecycle`、`LanChatStore` 管理两条独立 Path Generation、Resource Owner、Socket/Listener Lease 和认证 Peer Route。测试先捕获 Path A 的真实 DispatchContext 与 RouteBinding，再关闭 Path A socket，通过生产 `dispatchLanChatTargetPacket()` 发送边界确认主路径失败，随后调用生产 `handleLanChatPrimaryDispatchFailure()`，由其进入私有 `tryLanChatFallbackDispatch()`。

Path B 通过真实 RouteBinding、当前 Listener Lease、Resource Owner 与 DispatchContext 门禁；SQLite `markAttempt()` 将第二次尝试绑定到 `192.168.51.12:8887`；生产 `LanChatPathDatagramSender` 通过 Path B socket 实际发送 UDP 数据报，测试 receiver 收到预期 payload。测试同时断言 Path A 仍关闭、Path B lease 仍 current、发送成功不等于最终 authenticated `chat.ack`。Python 静态契约继续检查主路径异常 catch 到服务 handler 的调用关系。

本批修复了两处测试夹具缺陷：一是 `LanChatListenerRuntime.register()` 已经原子注册并持有 Registry Listener，测试不能再次手工注册替换对象，否则会破坏 Runtime Lease 的 identity-based currentness；二是主路径 RouteBinding 必须在关闭 Path A socket 前捕获，失败后 Registry 正确停止把已关闭路径作为 fresh route 返回。最终诊断日志确认 runtimeListeners=2、registryListeners=2、Path B lease/socket/owner/routeBinding 全部有效、fallbackCount=1。

Actions Run `51227833459`（run #4191）终态 `success`，8/8 jobs 全部成功。Python：616 tests，1 skipped；Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 全部通过。Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 全部成功。Artifact `app-diagnostic-and-slim-apks` ID `17617349662`，ZIP 833,842 bytes，SHA-256 `40f3c6404e89bdca74827ea6b7ec7f98618b45082702c5cc5dde12e095a0cc53`。

边界：这是真实 TrackingService 对象 + 生产 primary send boundary + 生产 fallback handler/helper + Path B 真实 UDP 的服务级故障注入；测试通过反射调用生产发送边界，并在捕获异常后显式调用服务 failure handler，不是从完整 `transmitLocalUdpMessage()` 的全部消息构建/调度入口端到端驱动。故不夸大为整条消息生命周期 E2E。APK 未安装，ZTE/Note8/Redmi 4X 与 STA/AP/VPN/漫游混合网络实机验证仍待执行。生产分支运行时代码未修改、候选未合并。

状态：`ZL-05B-6_TRACKINGSERVICE_PATH_A_TO_B_FAILURE_HANDLER_AND_REAL_UDP_VERIFIED / CI_GREEN / FULL_MESSAGE_PIPELINE_AND_DEVICE_VALIDATION_PENDING`。


## 3.79 ZL-05B-7：持久化消息发送入口触发 Path A→Path B 自动接管（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`0d309b4ad1a3f8d9605e8097336f4c9c5d0a5312`。本批在前一批 ZL-05B-6 的服务级故障处理器测试之上，继续推进到真实 `TrackingService.sendLocalUdpMessage(String,String)` / `transmitLocalUdpMessage()` 发送入口：测试先通过服务自有 `LanChatStore` 写入固定收件人 Outbox 记录，不预先调用 `markAttempt()`；再调用服务的双参数发送入口，消息经生产路由准入、packet build、发送串行锁、`transmitLocalUdpMessageInternal()` 和真实 target dispatcher。

Path A 使用保持 bound/open、Lease/Generation/Owner 均有效的 DatagramSocket 子类，仅在真实 `DatagramSocket.send()` 时抛出 `SocketException`。测试不直接调用 `dispatchLanChatTargetPacket()`、`handleLanChatPrimaryDispatchFailure()` 或 fallback helper。生产发送循环捕获主路径异常后自动进入 `handleLanChatPrimaryDispatchFailure()` → `tryLanChatFallbackDispatch()`；Path B 经过当前 RouteBinding、Listener Lease、Resource Owner 与发送门禁，并由真实 UDP socket 发出数据报，loopback receiver 收到 `chat.message` 和固定 message_id。断言持久化 attemptCount 为 2（主路径与 Path B 各一次），lastAttemptEndpoint 为 `192.168.51.12:8887`，Path A 仍保持 bound/open（证明失败来自 send 操作而非入口前失效），Path B Lease 仍 current，且 UDP 发送成功没有被误判为 authenticated `chat.ack`。

测试范围边界必须保留：它从已经持久化的 Outbox 消息进入服务双参数发送 overload，覆盖完整发送/故障回退路径；没有覆盖 UI 使用的单参数 `sendLocalUdpMessage(String)` 外层异步持久化 executor 与 message_id 生成阶段，也没有模拟对端返回真实 authenticated `chat.ack`。因此结论是“持久化消息发送链的 Path A→Path B 自动回退集成验证通过”，不是 UI 到 ACK 的全链路 E2E，也不是设备/多网络实测。

最终 Actions Run `51230977364`（#4195）终态 `success`，8/8 jobs 成功。Python：616 tests，1 skipped；Windows socket binding：14 tests，1 skipped；Windows/Ubuntu three-node simulator 各 57 tests 全通过；Windows/Ubuntu Rescue2 diagnostic reference model 各 15 tests 全通过；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。Artifact `app-diagnostic-and-slim-apks` ID `17619329245`，ZIP 834,008 bytes，artifact ZIP SHA-256 `63177c778b6ad0218e5a8a337b707312464a3796ff5bfac6b55111d83b0002ca`。

本轮两次中间 Android build 失败均为测试夹具误用 Android SDK 非公开 `Network` 构造器（先尝试隐藏的 int 构造器，后尝试非 public 无参构造器）；最终通过 Robolectric 测试环境反射构造 synthetic Network，最终 Run 覆盖该修复并全绿。没有放宽生产门禁、跳过测试或改动产品逻辑。候选只改测试文件；生产运行时代码未修改、未合并、APK 未安装。ZTE/Note8/Redmi 4X、STA+AP/VPN/漫游与真实 ACK 设备验证仍待执行。

状态：`ZL-05B-7_PERSISTED_MESSAGE_SEND_PATH_A_TO_B_AUTOMATIC_FALLBACK_VERIFIED / CI_GREEN / DEVICE_AND_AUTHENTICATED_ACK_VALIDATION_PENDING`。


## 3.80 ZL-05B-8：单参数 UI 入口、低成本消息准入与自动 Path A→Path B 集成验证（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`75f22563663ec94242a896d028484f9cf8caa68f`。本批承接 ZL-05B-7 留下的单参数 UI 外层入口缺口，并修复其入队前重复昂贵工作的资源效率问题。

**源码审计发现与实现：**原 `TrackingService.sendLocalUdpMessage(String)` 在异步持久化前调用 `buildAuthenticatedLanChatFragmentPackets()`，即使是短消息也先执行完整 `LanP2pFragments.split()`、SHA-256、逐片 Base64、Fragment 对象及认证 JSON/HMAC 构建；该结果随后丢弃，真实发送阶段又按实际目标再次构建。现在改为 `LanP2pFragments.validateMessageBody(String)`：只遍历 UTF-16 字符，验证 Unicode scalar/surrogate 配对并精确计数 UTF-8 字节，检查非空、最大 256 KiB 与分片数量上限；不分配 UTF-8 byte[]、Fragment、Base64、摘要或 packet。昂贵 packet/fragment 编码仍只在消息持久化后、真实发送准入阶段执行。既有 `LanP2pFragments.split()` 复用同一 validator 后再物化数据，分片协议格式/边界不变。最大 peer ID 预算仍由 Android/Python 协议层校验；本批没有取消 target_peer_id 的 128-byte 限制。

**UI 外层真实链验证：**新增 Robolectric 测试从真实单参数 `sendLocalUdpMessage(String)` 进入；服务生成 message_id，先进入有界 `lanChatPersistExecutor`，由 `persistPendingLanChat()` 通过 `LanChatStore.enqueueWithRecipientSnapshot()` 原子写 Outbox 与固定收件人快照，持久化成功后才进入有界 `lanChatImmediateExecutor` 和双参数发送链。测试用仍 bound/open 的 Path A socket 在真实 send() 点抛出异常；生产异常链自动选取 Path B，loopback receiver 收到 `chat.message`。持久化目标 attemptCount=2、lastAttemptEndpoint=`192.168.51.12:8887`，Path A 仍 bound/open；发送后目标仍未 ACK。另验证超过 256 KiB 的消息在 Outbox admission 前拒绝，不新增记录。单参数 UI 测试与 ZL-05B-7 双参数入口测试互补；不是 authenticated ACK E2E。

**单元/契约覆盖：**UTF-8 1/2/3/4-byte 字符、300-byte 边界、256 KiB 最大值、超限、空/null、孤立 high/low surrogate；新增 `LanP2pProtocolDatagramLimitTest.worstCasePeerIdStillFitsMaximumAuthenticatedFragmentDatagram`，以最大合法 peer ID 和 400-byte Base64 fragment 验证认证分片包仍在 UDP 1200-byte 上限内；Python source-contract 检查 UI 入口只调用 cheap validator，不再提前调用 packet/fragment builder，并保留 Android/Python peer ID budget 一致性约束。无 CPU、电量或 wall-clock 基准测试；这里只能确认代码路径移除了入队前被丢弃的完整分片物化，不能声称实测耗电/CPU下降比例。

最终 Actions Run `51235295678`（#4207）终态 `success`，8/8 jobs 全部成功。Python 616 tests / 1 skipped；Windows Socket Binding 14 tests / 1 skipped；Windows/Ubuntu three-node simulator 各 57 tests；Windows/Ubuntu Rescue2 diagnostic reference model 各 15 tests；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。Artifact `app-diagnostic-and-slim-apks` ID `17622730114`，ZIP 833,975 bytes，GitHub artifact ZIP SHA-256 `e31e072b9d6e32f1b07536fcaddb79fc168a45fb1269c911a60e0e0499e3fe2e`。

过程说明：早期 Python source-contract 仍引用旧的 preflight builder/旧拒绝文案，已按新边界更新；Run #4205 虽成功，但其最后一次变更只涉及 Python 测试，Android build 被路径过滤正确跳过，因此不作为 Android 构建证据。最终 Run #4207 的 Android 输入检测为 true，实际执行并通过 Android unit tests、Debug 与 slim Release 构建及 artifact upload。最终证据覆盖候选最终 HEAD。

边界：没有构造/回传真实 authenticated `chat.ack`，没有验证 ACK 迟到/重复/路径撤销竞态；没有 APK 安装或 ZTE/Note8/Redmi 4X、STA+AP/VPN/漫游实机验证。候选分支包含本批 Android runtime 优化，但生产权威分支运行时代码未修改、未合并；APK 未安装。

状态：`ZL-05B-8_UI_SINGLE_ARGUMENT_DURABLE_SEND_AND_PATH_A_TO_B_VERIFIED / CI_GREEN / AUTHENTICATED_ACK_AND_DEVICE_VALIDATION_PENDING`。


## 3.81 ZL-05B-9：真实 UDP authenticated chat.ack 入站与 Outbox 持久化闭环（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`bcc27f1cf4ac391b7620035ebc41b0573dde097d`。相对 ZL-05B-8，本批仅新增 Android 测试文件 `TrackingServiceAuthenticatedAckUdpIntegrationTest.java`（232 行）；没有修改候选生产运行时代码，也没有修改生产运行时代码/合并候选。

**真实入站及持久化路径：**测试使用实际绑定的 UDP DatagramSocket，发送端以协议 v2 `LanP2pProtocol.encode()` 生成带 HMAC 的 `chat.ack` 数据报，接收端实际 `DatagramSocket.receive()` 收包后进入生产 `TrackingService.handleSecondaryLanRealtimePacket()` → `handleLanRealtimePacket()` → authenticated decode/dispatch → `captureLanChatAckIngressReceipt()` → `processAuthenticatedLanChatAck()` → `LanChatStore.acknowledge()`。接收端建立当前 Path Version、Resource Owner、Listener Lease 和 Registry Peer Route；有效 ACK 必须匹配 message_id、sender peer ID、目标本机 ID、来源 IP/端口、socket、listener generation、lease 与路径版本。最终断言 SQLite recipient target 被标记 acked，Outbox 达到 all-targets-acked/delivered 状态。

**拒绝与竞态覆盖：**覆盖有效 ACK、重复 ACK 异步处理后状态不回退、认证有效但不属于 recipient snapshot 的 peer ID、同一 peer ID 从未验证来源端口 8889 发来的 ACK，以及 Listener Lease 已撤销后才实际收到的 ACK。既有 `LanChatAckIngressReceiptTest` 另覆盖相反竞态：ACK 在 listener/route 仍有效时已捕获 receipt，随后 listener 撤销，receipt 仅允许该精确 message/peer/endpoint/lease 的 durable ACK mutation 完成，不恢复路由或 dispatch 权限；path-write gate 抢先撤销时 receipt capture 失败。两种时序分别验证，不能将“已捕获后撤销”误判为“撤销后新到 ACK 仍被接受”。

**验证边界：**这是“真实 UDP socket 收包 + 生产 authenticated realtime packet handler + 真实 SQLite Outbox ACK mutation”的服务集成测试；测试在实际 socket receive 后调用生产 package-private packet seam，不是由生产 listener thread 自主执行 receive loop。ACK 数据报由测试端使用同一协议编码器和测试密钥生成，不等于 Android↔Android/Android↔Rescue2 实机互操作，也没有把此前 Path A→Path B 发送测试与本批 ACK 组成同一条双设备端到端会话。未安装 APK，未进行 ZTE/Note8/Redmi 4X、STA+AP/VPN/漫游实机测试。

最终 Actions Run `51237602222`（#4211）终态 `success`，8/8 jobs 全部成功；Python 616 tests / 1 skipped；Windows Socket Binding 14 tests / 1 skipped；Windows/Ubuntu three-node simulator 各 57 tests；Windows/Ubuntu Rescue2 diagnostic reference model 各 15 tests；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 全部成功。Artifact `app-diagnostic-and-slim-apks` ID `17622502309`，834,088 bytes，GitHub artifact ZIP SHA-256 `b3296790c3594a8e39d1fde85ced62bb0e9f7589a58ab5bddfa840f778c8467e`。最终证据对应候选最终 HEAD。

过程记录：Run #4209 因 wrong-source-endpoint 测试夹具接收断言仍固定期待 8887，而该测试实际从 8889 发包，测试在进入生产处理器前失败；随后按实际预期端口参数化接收断言，Run #4210 已全绿。再将重复 ACK 测试改为等待异步处理后检查状态不回退，最终 Run #4211 覆盖此版本并 8/8 全绿。没有放宽生产认证/路径门禁或跳过 Android 测试。

状态：`ZL-05B-9_AUTHENTICATED_UDP_ACK_INGRESS_AND_DURABLE_OUTBOX_ACK_VERIFIED / CI_GREEN / TWO_DEVICE_AND_DEVICE_NETWORK_VALIDATION_PENDING`。



## 3.82 ZL-05B-10/11：真实 UDP 消息—ACK 回环与生产主 Listener receive-loop / Lease 撤销验证（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`2c69e78c01cb677c6e31a8750e1d5b9f4161647e`。相对 ZL-05B-9 的差异仅为两个 Android 测试文件（一个修改 37 行、一个新增 243 行）；候选及生产分支均未修改生产 runtime。生产分支本次只更新治理/台账文档。

**ZL-05B-10 — 生产 Path-Gated UDP sender 与远端 peer socket 的消息/ACK 回环：**
- 使用生产 `LanChatPathDatagramSender`、当前 `LanChatDispatchContext` 和真实绑定的 UDP sender socket 发出协议 v2 HMAC 认证的 `chat.message`。
- 独立 peer `DatagramSocket` 在真实 UDP 收包后验证源端口，使用生产 `LanP2pProtocol.decode()` 验证 HMAC/协议并检查 message_id/body。
- peer socket 再通过反向 UDP 方向发回 authenticated `chat.ack`；sender socket 实际 receive 后进入生产 `TrackingService.handleSecondaryLanRealtimePacket()`，经 authenticated decode、ACK ingress receipt、ACK worker 和 `LanChatStore.acknowledge()`，断言 recipient target acked 且 Outbox all-targets-acked/delivered。
- 这证明生产 path-gated sender 与远端 UDP endpoint 的消息/ACK 双向传输闭环；**远端是独立 socket peer，不是第二个独立 TrackingService 实例**。测试 ACK 入站后使用生产 package-private realtime packet seam；因此不宣称已完成两个独立服务实例或 Android↔Android/Android↔Rescue2 实机端到端互操作。

**ZL-05B-11 — 生产主 Listener 接收循环与 Lease 撤销隔离：**
- 通过真实 `TrackingService.triggerRescueListener()` 启动主 Listener；测试构造当前 Path Plan/PathVersion，等待 Listener 在 UDP/8888 发布对应 Runtime/Registry Lease，数据报由生产 Listener worker 自己的 `DatagramSocket.receive()` 循环接收，不调用测试侧 packet handler seam。
- peer socket 向 UDP/8888 发送 authenticated `chat.ack`；生产主 Listener 解析、捕获 ACK ingress receipt 并持久化，Outbox recipient target 成为 acked/delivered。
- 随后撤销 Listener **实际持有的** `Lease.resourceOwner` 并从 Runtime 移除该 Lease，再发送新的迟到 ACK；测试确认 target 未被确认、Outbox 不会错误转为 delivered。该用例覆盖“Lease 撤销后才到达”的真实 Listener receive-loop 时序。
- 测试处理 service startup 可能先建立兼容 Listener 的竞态：若已有启动 Listener，则经生产 `requestRescueListenerRestart()` 退役旧资源并让新 Listener 绑定测试 PathVersion；不直接伪造 Runtime Lease 或直接调用接收处理器。

**CI 最终证据：**Actions Run `51240506419`（#4220）第 2 次 attempt 终态 `success`，8/8 jobs 全部成功。Python 616 tests / 1 skipped；Windows Socket Binding 14 tests / 1 skipped；Windows/Ubuntu three-node simulator 各 57 tests；Windows/Ubuntu Rescue2 diagnostic reference model 各 15 tests；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。Artifact `app-diagnostic-and-slim-apks` ID `17624910273`，834,050 bytes，GitHub artifact ZIP SHA-256 `82e638a6c0475aaf0e59c655b83c8ea5c690c7a3299bbd4bfd15291f13f28ff5`。最终证据对应候选最终 HEAD。

**失败与修复记录：**
- #4212/#4213 的早期编译失败来自测试引用了错误 sender 类名，以及新增 Listener 测试遗漏 Robolectric runner import；均修正，没有跳过测试。
- #4217 的 Android 单测发现测试夹具使用了不存在的 `chat.msg` 类型及写死 `/24` 前缀；按协议 v2 `chat.message` 和实际网卡 prefix/broadcast 修正。#4218 的 sender/ACK 回环测试通过，Listener 夹具仍暴露路径前缀问题；#4219 修正后 8/8 全绿。
- #4220 第一次 attempt 在 Gradle 配置阶段因外部依赖 `org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.8.20-RC2` 解析失败，未进入测试；仅重跑失败的 build job 后，第 2 次 attempt 8/8 全绿。没有放宽认证、路径、Lease 或 ACK 门禁，没有跳过 Android 测试。

**仍未关闭的边界/后续项：**
1. 当前 ZL-05B-10 是“生产 sender + 独立远端 UDP socket + 真实 ACK 回流”，不是两个独立 `TrackingService` 实例的完整会话；独立服务实例及真实 Android↔Android/Android↔Rescue2 互操作仍需设备验证。
2. ZL-05B-11 源码检查发现主 Listener 仍设置 `SO_TIMEOUT=3000`，`SocketTimeoutException` 后直接 `continue`；空闲时接收线程约每 3 秒醒来一次。它没有执行网络扫描，但不满足严格的零周期唤醒目标。本批仅增加测试，未擅自修改生产接收循环；必须作为后续低功耗/事件驱动专项审计项，评估 blocking receive + socket close/revoke 的确定性退出方案，并以真实停止/重建/路径代际测试证明不会损失恢复能力。
3. 未安装 APK；ZTE A2023BH、Note8、Redmi 4X、STA+AP/VPN/漫游及多设备发现/双向 ACK 真机测试仍待进行。

生产权威分支运行时代码未改，候选未合并，APK 未安装。
状态：`ZL-05B-10_UDP_PATH_SENDER_AND_ACK_RETURN_VERIFIED / ZL-05B-11_PRIMARY_LISTENER_RECEIVE_LOOP_AND_LEASE_REVOCATION_VERIFIED / CI_GREEN / TWO_SERVICE_INSTANCE_AND_DEVICE_INTEROP_PENDING / IDLE_WAKEUP_AUDIT_OPEN`。



## ZL-05B-12：空闲 Listener 阻塞接收与双 TrackingService 双向持久化会话（2026-12-23）

本节更新并**取代**§3.82/§35/§23/GOV-2026-12-23-17 中“主 Listener 仍每 3 秒醒来”及“两个 Service 实例尚未验证”的旧状态。旧结论对应 ZL-05B-10/11 的旧候选 HEAD `2c69e78c01cb677c6e31a8750e1d5b9f4161647e`，不得继续作为当前状态引用。

**最终候选基线**
- Repo：`shua00/rebackmyphone3`
- Branch：`test/zl04-target-admission-20261223`
- Final HEAD：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`
- 相对 ZL-05B-9/ZL-05B-10/11 基线只改 3 个文件：生产 `TrackingService.java`（18 additions / 14 deletions）、`TrackingServicePrimaryListenerUdpLoopIntegrationTest.java`（+40）、新增 `TrackingServiceTwoInstanceUdpSessionIntegrationTest.java`（458 lines）。没有修改协议认证、Path/Lease/ACK gate、Outbox/Inbox schema 或 Python 服务。
- 生产权威分支本次仍仅更新文档；候选未合并，APK 未安装。

### A. 关闭空闲 Listener 周期唤醒

生产候选 `TrackingService` 主 UDP Listener：
- 删除 `rescueSocket.setSoTimeout(3000)` 和 `SocketTimeoutException` 后立即 `continue` 的轮询分支；空闲 receive worker 现在停在阻塞式 `DatagramSocket.receive()`，不按固定间隔醒来检查。
- 真实资源退役顺序仍是先通过 Path Write Gate 撤销精确 Listener Lease/Owner，再关闭它拥有的 socket；socket close 唤醒阻塞 receive，进入原有 catch/finally 清理。
- 新增 `SocketException` 分支：若 Service 已销毁或 Listener 已请求停止，按正常生命周期唤醒处理，不计入失败退避；若 socket 在有效 Listener 生命周期内意外关闭，仍记录失败并进入既有恢复预算。
- Path 代际/主路径变更仍经 `refreshLanChatListenerPathPlan()` → `requestRescueListenerRestart()` 退役旧 socket；Service 销毁经 `closeLanChatIngressSocket()` 关闭 socket，并对 owned receive worker 做有界 join。没有引入新 timer、poller 或扫描。

动态测试 `idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`：
- 对生产 Listener socket 断言 `getSoTimeout()==0`；空闲等待 350ms 后同一 worker 仍存活且 socket 未关闭。
- 调用生产 `requestRescueListenerRestart()` 后，旧阻塞 worker 必须在 3 秒内退出；新 socket、新 worker、新 Lease 必须发布且 Lease current；新 socket 同样 `SO_TIMEOUT=0`。
- 本测试直接动态证明 idle blocking + restart wakeup；path-change 与 Service-destroy 的关闭调用链另经源码复核，尚未以真机/OEM 组合替代现场验证。

### B. 两个独立 TrackingService 的双向 UDP / Inbox / Outbox 闭环

新增 `TrackingServiceTwoInstanceUdpSessionIntegrationTest.twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession`：
- 两个独立 `TrackingService` 实例，各自独立 peer identity preferences 和独立 SQLite database file；测试断言两份 DB path 不同。
- A→B：A 使用生产 `LanChatPathDatagramSender` + Path-Gated `LanChatDispatchContext` 发出 authenticated v2 `chat.message`；B 的真实主 Listener UDP/8888 receive loop 接收、认证并提交自己的 Inbox；只有持久化成功后才发 `chat.ack`。A 的独立 UDP/8887 ingress socket 实际收到 ACK，进入 A 的生产 authenticated packet handler / ACK receipt / ACK worker / `LanChatStore.acknowledge()`，确认 A Outbox recipient acked、all-targets-acked/delivered。
- B→A：反向使用 B 的生产 Path-Gated sender 发消息；A 的独立 UDP/8887 socket 实际收包并进入 A 的生产 authenticated packet handler，提交 A 自己的 Inbox 后发 ACK；B 的真实 UDP/8888 主 Listener receive loop 接收 ACK 并持久化确认 B Outbox delivered。
- 两个方向均断言接收方 Inbox 记录存在、发送方 recipient target acked、Outbox delivered；ACK 不会先于 Inbox durable commit。

**必须保留的测试边界：**这是两个独立 Service 对象、两份身份/SQLite 状态和双向真实 UDP socket 数据报的完整会话验证；其中一个 Service 使用生产主 Listener receive loop，另一个 Service 的 ingress 是测试持有的 UDP/8887 socket，再调用该 Service 的生产 authenticated packet handler。由于单 JVM 中两个主 Listener 不能独占同一个 UDP/8888，本测试不声称两个生产主 Listener worker 同时运行，也不等同于两个独立 Android 进程、两台物理手机或 Android↔Rescue2 实机互操作。它比单 Service + 裸 peer socket 更强，但物理设备验证仍不可省略。

### CI 最终证据
- Actions Run #4228，ID `51243691554`，最终 commit 与候选 HEAD 一致，状态 `success`，8/8 jobs 全部终态成功。
- Python：616 tests（1 skipped）；Windows Socket Binding：14 tests（1 skipped，为 Windows 环境下的 Linux SO_BINDTODEVICE smoke test 按预期跳过）；Windows / Ubuntu three-node simulator：各 57 tests；Windows / Ubuntu Rescue2 diagnostic reference model：各 15 tests。
- Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功；Build job 终态 success，测试任务不是 UP-TO-DATE。
- Artifact `app-diagnostic-and-slim-apks` ID `17626345098`，834,627 bytes；GitHub artifact ZIP SHA-256：`271700830bc5c509d10ad3b3620eea2ae8b8b93e7220a644d66b513c957b8143`。
- [最终 Actions Run](https://github.com/shua00/rebackmyphone3/actions/runs/51243691554)

**失败与修复历史（保留，不隐藏）：**
- #4221–#4225 暴露阻塞 receive 修改时内部 try/catch 结构未完整调整，导致 Java 编译失败；修复为让 `receive()` 的 SocketException 直接进入 Listener 外层生命周期 catch，未通过跳过测试绕过。
- #4226 生产 Java 编译通过，但 Android test compile 发现双 Service 测试缺少无参反射 helper；已补齐。
- #4228 是包含最终候选 HEAD 的完整绿色验收轮，8/8 全绿。早期失败 run 是中间提交证据，不改变最终 run 的成功结论。

**仍待真机/跨进程验证：**
1. ZTE A2023BH、Note8、Redmi 4X 上的 Android↔Android 双向收发/ACK、STA/AP/VPN/热点/STA+AP/漫游和断网恢复。
2. 两个独立 Android 进程或两台物理设备同时运行各自生产 Listener 的现场互操作。
3. Android↔Rescue2 实机互操作、长消息/分片在物理网络中的完整闭环。
4. 本批没有安装 APK，也没有把 CI socket 环境结果描述为电量/CPU 实测。

状态：`ZL-05B-12_BLOCKING_IDLE_RECEIVE_AND_SOCKET_CLOSE_WAKEUP_VERIFIED / TWO_TRACKINGSERVICE_BIDIRECTIONAL_DURABLE_UDP_SESSION_VERIFIED_WITH_ONE_PRODUCTION_PRIMARY_LISTENER / CI_GREEN / PHYSICAL_DEVICE_AND_CROSS_PROCESS_INTEROP_PENDING`。


## GOV-2026-12-23-19：问题修复评价、测试证据分级与分支收敛制度（2026-12-23）

用户批准将 ZL-05B-12 多轮修复经验固化为长期治理标准。新增：
- `docs/ISSUE_REPAIR_ACCEPTANCE_STANDARD.md`：问题分级、基线冻结、根因确认、修复方案审查、测试先行、完整 CI、回归/成本评价、独立复核、文档和分阶段关闭。
- `docs/TEST_EVIDENCE_LEVELS.md`：E0 静态审查至 E6 现场/长稳矩阵的证据层级及禁止外推规则；ZL-05B-12 被明确标注为 E2 Listener 动态验证和 E3 双 Service 同进程真实 UDP 集成，不是 E4/E5。
- `docs/BRANCH_LIFECYCLE_STANDARD.md`：先复用、后新建；不采用一问题一分支；分支以工作流/候选为单位，提交和 CI/Artifact/评价卡保存批次证据；规定 ACTIVE、DEVICE_PENDING、SUPERSEDED 等状态及收敛门槛。
- `docs/SOURCE_AUDIT_COVERAGE_STANDARD.md` §9.6：将上述标准纳入后续审计强制检查。

**执行约束：**生产权威分支本次只提交治理文档，无 runtime、测试代码、workflow、schema 或 build/deployment 修改；不创建新测试分支，不合并候选、不安装 APK、不部署设备。当前 `test/zl04-target-admission-20261223` 可继续作为 ZL-04/ZL-05B 当前候选，不因问题编号拆分。每项问题仍保留独立 commit 和独立验收记录。

**本次变更范围：**新增三份标准文档，并更新总控、工作线登记、源码审计覆盖标准及本月治理事件。所有新增标准以 v1.0 生效；后续如需调整，必须通过治理事件记录版本变更。


## GOV-2026-12-23-20：经验资产积累与缺陷预防持续改进（2026-12-23）

用户明确要求治理体系不能停留在问题修复流程标准化，还必须持续积累经验资产、迭代改进开发过程，并尽可能从源头减少缺陷、在真机验收前发现并解决可模拟问题。新增 `docs/EXPERIENCE_LEARNING_PREVENTION_STANDARD.md` v1.0，覆盖缺陷模式、设计规则、审计规则、测试模式、回归样例、现场兼容知识、工程门禁和失败方案资产；规定 P0/P1/真机逃逸专项复盘、设计到真机的预防门禁、真机前置验收、现场反馈回流、资产生命周期和持续改进指标。

该制度与问题修复评价、测试证据分级、分支生命周期标准联动。每批修复不只关闭问题，还需判断是否产生可复用知识、回归测试或预防门禁。目标是降低同类缺陷复发和真机阶段可提前发现的问题，而不是单纯增加文档/检查数量。门禁必须衡量误报、运行时间和维护成本；硬件/OEM/RF 专属行为仍需真实设备验证，不得以模拟证据替代。


## 3.83 WS-ASSETS 长期工程资产治理工作线扩展（2026-12-23）

WS-ASSETS 已从冷启动/对话校准资产维护扩展为完整的长期工程资产治理工作线，详细执行状态和唯一下一步见 `WORKSTREAM_REGISTER.md` §22。

**A1–A3 建设批次：**
- A1 完成：资产登记册补齐治理标准目录、通用/项目专属资产边界、经验迁移成熟度及知识分层。
- A2 完成：建立 `docs/knowledge/` 五类结构化索引，首批条目保留精确来源证据和 E2/E3 等级边界。
- A3 完成：扩展 WS-ASSETS 工作线，明确资产生命周期、责任 owner、复审节奏/触发器、去重与替代/退役、跨项目采用/独立验证步骤及效果指标口径。

**持续治理要求：**
1. 资产状态与证据成熟度分开；项目内 ACTIVE/CONFIRMED 不得推断为跨项目验证。
2. 每条正式资产必须有 Stable ID、来源证据、适用/排除边界、owner、状态、复核时间/触发器及关联规则/测试/门禁。
3. 同根因复现优先追加 occurrence/evidence；重复条目合并须保留旧 ID 重定向和历史引用；过时资产标记 SUPERSEDED/DEPRECATED，不静默删除。
4. P0/P1、真机逃逸、重要审计漏检和每个修复批次执行学习复盘；把经验转成可执行的设计/审计/测试/回归/CI门禁。
5. 跨项目采用与独立验证分开登记；独立验证必须在另一个真实项目上下文中有独立证据。当前没有新增跨项目采用/独立验证证据。
6. 指标按定义分层采集，初始基线为 NOT_MEASURED；不得凭文档数量或主观印象声称复发率下降、质量提升或真机前发现率改善。
7. 每季度/里程碑复审资产健康度与门禁成本；代码/协议/环境变化、证据失效、同类复发等触发即时复核。

**当前状态与边界：**
- A1、A2、A3 文档建设完成；WS-ASSETS 本身保持 ACTIVE，不因建设批次完成而关闭。
- 下一项主任务是在后续适用 P0/P1 修复批次中真实执行学习复盘和知识/门禁回流，积累可核验指标基线。
- 本次仅治理文档更新；无 runtime/tests/workflow/schema/build/deployment 变更，无合并、安装、部署或真机测试。docs-only 不构成 runtime CI 证据。


## 3.84 ZL-05B-12 修复验收与学习复盘（2026-12-23）

ZL-05B-12 已按修复验收标准完成正式评价，评价卡见 `docs/repair-reviews/ZL-05B-12_ACCEPTANCE_REVIEW.md`。

- 根因、候选代码、E2 Listener 动态测试、E3 双 Service 同进程真实 UDP 会话及最终 CI #4228（8/8）通过。
- 对旧 3000ms timeout 实现的回归失败能力由 `SO_TIMEOUT == 0` 直接断言及基线源码对照确认；未实际在旧 SHA 上执行测试。
- 双 Service 测试不是独立 OS 进程/实体设备验证；跨进程、Android↔Android、Android↔Rescue2 实机及网络矩阵继续 pending。
- 此前审计漏检原因是未将空闲周期唤醒作为独立资源审计维度。后续审计必须检查 socket timeout/timeout-continuation/timer/扫描，并追踪生命周期事件与 socket close 唤醒路径。
- 代码成本为生产 +18/-14 行、测试 +498 行；未新增生产线程、定时器、轮询、扫描、依赖、协议或数据库字段。CPU/调度/能耗未测。

阶段状态：代码与 CI 通过；跨进程/现场证据不足。候选未合并、APK 未安装。本次仅文档更新，不代表新的运行时代码 CI。


## 3.85 ZL-03 资源准入与消息构建成本审计冻结（2026-12-23）

正式记录：`docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md`。

生产权威分支本次审计基线为 `feature/lan-p2p-v2-only` HEAD `bf6181227002d7939b2ec3bc038a0cec92a5489c`。确认生产源码仍有入队前完整分片构建、未 ACK 目标先预构建再做路由/预算门禁、ACK-window continuation 完整重建，以及 FileLogger 每条记录独立文件写入/目录扫描；消息级 Outbox wake 仍可能被一个无路由目标拉动。现场 12/21 日志显示 43,997 次分片构建，其中 43,970 次为 target-prebuild；该数据证明重复工作，不是 CPU/电量测量。

既有候选 `test/zl04-target-admission-20261223` 有低成本 validator 和逐目标准入原型，候选 CI #4228 通过；但候选与当前生产分支 merge-base `6d480106...`，ahead 96 / behind 114，且 helper 测试未证明真实 TrackingService 混合目标路径的构建/HMAC次数、Outbox 唤醒和实际 UDP。因此只作为参考，不视为生产修复验收，不直接合并。

冻结实施顺序：A 低成本入队校验+逐目标准入；B 逐目标 Outbox 调度；C ACK-window 重复构建/安全缓存；D FileLogger 独立 I/O。每批独立验证。Batch A 不引入缓存、不修改 FileLogger、不改变协议/schema、不降低/删除日志。测试必须覆盖旧实现红灯、新实现绿灯、短/长混合目标、无资格目标零构建、ACK/Path/Lease 竞态、恢复事件和 Path A→B 真实 UDP；最终发送事务门禁不得削弱。

资源指标先用确定性操作计数；CPU/墙钟/能耗分开。没有设备/系统统计证据时均标记 NOT_MEASURED；系统安全服务耗电告警与本应用的因果关系仍 UNVERIFIED。

本批仅只读审计和文档更新；生产 runtime/tests/workflow/schema/build 未改，无新 CI、无 APK/设备动作。状态：`ZL-03_SOURCE_AUDIT_COMPLETE / TEST_PLAN_FROZEN / PRODUCTION_FIX_PENDING`。


### ZL-03 经验资产登记补充

本次只读审计回流四项知识资产：FP-DF-002（来源项目内 CONFIRMED、生产修复 pending）、DR-DF-003（GENERALIZED 候选）、TP-DF-003（PROPOSED，测试未执行）、RA-DF-002（拒绝完整认证分片 builder 作为入队校验）。索引见 docs/knowledge/，资产登记见 docs/ENGINEERING_ASSET_REGISTRY.md §22。无新增现场/OEM兼容条目；无其他项目采用或独立验证证据。知识条目不代表生产修复已完成。


## 3.86 ZL-03 Batch A 候选修复验收（2026-12-23）

Batch A 已在独立候选分支完成并通过最终 CI #4273（8/8）。最终 HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`。旧版 TrackingService 负向对照 #4267 在 524 个 Android 测试中命中 3 个预期失败。修复覆盖低成本 UI 入队校验、worst-case UDP envelope 上界和逐目标准入；事务性 `markAttempt()` 与 Route/Lease/generation 最终门禁保留。

本批证据为 E3 同进程真实 UDP + E2 SQLite ACK/reservation race；不代表独立进程、实体设备、CPU/能耗或生产部署验证。生产 runtime 未合并。Batch B Outbox wake、Batch C ACK-window rebuild/cache、Batch D FileLogger I/O 仍待完成。正式评价见 `docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。

## 3.87 ZL-03 Batch B 候选修复验收（2026-12-23）

Batch B 已在独立候选分支完成自动化验证：test/zl03-batch-b-20261223，最终 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220，基于 Batch A 候选 bd45f12aa40428142f24af1d430aad684cda1dbb。最终 CI #4284（Run ID 51275824332）8/8 jobs success；Python 615 tests（1 skipped）、Windows Socket Binding 14（1 skipped）、Windows/Ubuntu 三节点模拟器各57、Rescue2 参考模型各15；Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false 均成功。Artifact 17638971267，838,129 bytes。

Batch B 将 Outbox 唤醒改为逐目标 attempt deadline；无路由目标以网络/Peer/Path 事件为主，并保留每 peer 60 秒低频 fallback，以覆盖首次 peer.ack 丢失。定时任务使用既有 scheduler，支持更早 deadline 替换、即时事件取消旧 timer、generation 防止旧回调清理新 timer；route lookup 按 peer 去重；pending 查询上限与策略上限统一为200。

证据边界：虚拟时间测试验证 planner deadline/60秒 fallback 策略，Python 测试验证源码调度契约；尚无 Android Service 真实 wall-clock timer 的可控调度集成测试。E4/E5、真机、CPU/能耗均未测。候选未合并，未安装 APK，生产 runtime 未改。Batch C ACK-window rebuild/cache 与 Batch D FileLogger I/O 仍待完成；ZL-03 不关闭。正式评价见 docs/repair-reviews/ZL-03_BATCH_B_ACCEPTANCE_REVIEW_20261223.md。

## 3.88 ZL-03 Batch C 候选修复验收（2026-12-23）

Batch C 已在隔离候选分支完成：test/zl03-batch-c-20261223，最终 HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434，基于 Batch B 候选 bacdec84dbf61071a044c6dcdbada4ec2dd6d220。最终 CI #4288（Run ID 51280081514）8/8 jobs success；Python 615 tests（1 skipped）、Windows Socket Binding 14（1 skipped）、三节点模拟器 Windows/Ubuntu 各57、Rescue2参考模型 Windows/Ubuntu各15；Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false 均成功。Artifact 17638734583，842,497 bytes。

Batch C 为 ACK-window continuation 引入进程内有界、按 messageId×peerId 隔离的认证分片包缓存。每次命中重新核对 sender、recipient、messageId、body、createdAtMs；不同 peer 永不共享 target-specific HMAC packet bytes。缓存上限8项/4MiB，30分钟TTL，LRU淘汰；Service销毁清空；进程重启、过期或淘汰后安全重建。复用既有 ACK-window builder入口，不增加线程、定时器、DB schema、wire field或依赖。

证据边界：缓存策略单测、真实 TrackingService packet builder + HMAC decode集成测试、源码契约与完整CI；没有真实 ACK ingress→continuation→UDP发送的完整E3重复ACK流程测试，没有E4/E5、真机、CPU/能耗实测。基于既有378片/143次 continuation现场记录，缓存命中时理论上避免143次完整重建（约54,054片重新生成）；这是机制推导，不是本轮实机测量。候选未合并、未安装APK。Batch D FileLogger I/O仍待完成；ZL-03不关闭。正式验收见 docs/repair-reviews/ZL-03_BATCH_C_ACCEPTANCE_REVIEW_20261223.md。

## 3.89 ZL-03 Batch D FileLogger I/O 候选修复验收（2026-12-23）

Batch D 候选分支 `test/zl03-batch-d-20261223` 最终 HEAD `41af6b6f623171ed8ae487c341f566802aff999b`。最终 Actions Run  #4298 / `51289131055` 为8/8 jobs success：Python613（1 skipped）、Windows Socket Binding14（1 skipped）、三节点模拟器Win/Ubuntu各57、Rescue2模型Win/Ubuntu各15；Android testDebugUnitTest、assembleDebug、assembleRelease slim均成功。Artifact `17643604350`，833,346 bytes，未安装。

FileLogger由逐记录提交Executor任务、逐行open/append/flush/close和逐行目录清理，改为现有单线程上的100ms一次性合并调度、有界FIFO队列、每批最多64条/约64KiB估算保留内存、批量UTF-8编码/append/flush/close；保留5MiB轮转、跨天归档、7天保留和Logcat/内存快照即时路径。历史清理首次成功写入时执行，之后每进程最多每24小时一次，无后台清理timer。

队列上限2048条/1MiB估算保留内存；过载时显式计数并在后续文件写入中写overflow marker，Logcat和内存快照仍接收每条调用。100ms缓冲意味着进程异常终止时尚未落盘的队列可能丢失；文件写入失败不重试，以免部分append后重试造成重复。

证据：文件系统E2测试覆盖批量单open/单flush/FIFO、异步队列顺序、记录数/估算内存队列上限与overflow marker、archive rename失败保留源文件、大小轮转、跨天归档、保留清理节流；完整CI #4298。没有真机磁盘I/O计数、CPU/电量、队列过载频率或E4/E5。未合并、未安装APK。正式验收见 `docs/repair-reviews/ZL-03_BATCH_D_ACCEPTANCE_REVIEW_20261223.md`。ZL-03转入跨批次集成评审，不因Batch D单独关闭。


## §3.87 ZL-03 A–D 集成候选（2026-12-23）

A–D 已建立单一集成候选 `integration/zl03-a-d-20261223`，最终 HEAD `5cadabf...`，CI #4299 8/8通过。A/B/C采用累计C候选，D独立引入FileLogger三文件；候选从生产HEAD `14daf4e...` 建立，23 files，+2,340/-250。此状态只表示集成候选自动化验收，不授权生产运行时代码合并、APK安装或部署。真机E4/E5及实际I/O/CPU/能耗仍未测。详见A–D集成验收卡。


## 3.90 仓库分支与工作线收敛快照（2026-12-23）

最新远端只读盘点见 `docs/REPOSITORY_BRANCH_REGISTER_2026-12-23.md`。查询时生产权威分支 HEAD 为 `320607b58ea22c2a6ceddfae7b9c7317718eb92b`，生产仓库共有41个远端分支、17个PR（state=all）。

关键关系：Recovery/INIT-04 已形成隔离整合分支，PR #12 合入该隔离分支而非生产；PR #13 仍 Open/Draft 且范围较大。Stage-0 E2E/cross-platform 为测试资产链，CI通过不等于Stage-0 Exit。Fragment observability 与 Rescue2 diagnostics 是不同诊断工作线。ZL-03 A–D 内部集成候选为 `integration/zl03-a-d-20261223` / `5cadabf...`，PR #17 Open/Draft；ZL-04/ZL-05 当前候选为 `test/zl04-target-admission-20261223` / `14f3dd9...`。两条工作线有共同祖先和文件级重叠，但核心 TrackingService/target admission 实现不同，尚未跨线集成验收。

本快照区分 branch HEAD、tested SHA、Actions Run、PR head/base/merge target；不把旧 Run 自动外推到当前 HEAD。41个分支完整清单、17个PR状态、历史CI边界和分类建议见登记册。当前不删除或归档任何分支，不合并 PR #13/#17，不授权设备操作。下一项唯一技术审计为 ZL-03 ↔ ZL-04/ZL-05 跨工作线语义对照。


## 3.91 ZL-03 ↔ ZL-04/ZL-05 跨工作线语义审计（2026-12-23）

正式审计报告：docs/repair-reviews/ZL-03_ZL-04_CROSS_WORKSTREAM_AUDIT_20261223.md。

当前候选：ZL-03 A–D 集成 integration/zl03-a-d-20261223 / 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1；ZL-04/ZL-05 test/zl04-target-admission-20261223 / 14f3dd92d99b4b6301adcab68182b6971db0b6a9。两分支 compare merge-base 为 6d48010604b84ab0e2e235f703e82c1efdaed69c，状态 diverged（ZL-03 ahead 199 / behind 96）；ZL-03 不是 ZL-04 的派生分支。当前 compare 45 files，+5,892/-256。

两边各自精确 HEAD 的 CI 均为 8/8 jobs success：ZL-03 Run #4299 / 51297326082；ZL-04/ZL-05 Run #4228 / 51243691554。该证据不代表跨线组合、真实设备、E4/E5、现场 ACK、磁盘 I/O、CPU 或能耗已验证。

主要语义结论：
1. 两边都有低成本 body validator 和逐目标 build admission；ZL-03 另有 worst-case fragment envelope preflight、BuildObserver 及服务级混合目标 builder 计数测试。
2. ACK wait set 的基本语义相同；route refresh 条件不同。ZL-03 以 routeCandidatePeerCount 判定无 route，ZL-04 以 buildAdmittedPeerCount 判定，后者可能把“存在 route 但目标处于 backoff”误作需刷新路由。
3. Outbox scheduler 是核心冲突：ZL-04 为消息级 minimumAttempts + boolean wake + 5秒 unattempted probe；ZL-03 为 per-target deadline + 单一 ScheduledFuture/deadline/generation + 每 peer 60秒低频 lost peer.ack fallback。ZL-03 更符合事件驱动和减少空闲扫描原则。LanChatStore.loadPending SQL hard cap 在 ZL-04 为50、ZL-03 为200，必须与 MAX_PENDING_MESSAGES 一起统一。
4. ZL-03 有 bounded per-message/per-peer fragment packet cache；ZL-04 无。缓存尚无完整 ACK ingress→continuation→UDP E3 闭环。
5. 两边均保留 Path/Lease/generation 最终门禁和 Path A→B fallback；ZL-04 的 handleLanChatPrimaryDispatchFailure() 测试 seam 应保留，带入 ZL-03 混合目标/真实 UDP loopback service tests，禁止双重 fallback。
6. ZL-03 FileLogger Batch D 与 TrackingService 调用面兼容、依赖相对独立；但 100ms pending buffer、队列 overflow drop、写入失败不重试是明确 trade-off，设备 I/O/CPU/能耗未测。

#4029 现场问题是 ZL-03 的问题来源/量化证据之一，不是代码祖先；现场 113,186 字节/378 片长消息及 ACK-window 重建推动 A–D 工作，但 PHONE-ISSUE-0001 最终 ACK/Outbox 终态仍 UNKNOWN/PENDING。不能以 CI #4299 或 #4228 宣称现场问题已闭环。

当前决策：PR #17 保持 Draft，不整体合并或 cherry-pick；无生产 runtime 修改、无生产同步授权。若批准进入实现，优先复用现有 ZL-04/ZL-05 候选作为承载，逐批移植 ZL-03 的逐目标调度、缓存、协议预检和 FileLogger，并保留 ZL-04 后续 Listener/ACK 生命周期修复。详细差异、证据和测试计划见专项审计报告。


## 3.92 ZL-04/ZL-05 B1 Outbox scheduler 实施完成（2026-12-23）

B1 已按用户批准在现有候选分支 `test/zl04-target-admission-20261223` 完成；详细报告：docs/repair-reviews/ZL04_B1_OUTBOX_SCHEDULER_IMPLEMENTATION_20261223.md。

- 候选起点：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`；最终 HEAD：`402375538350ebd643d01e9cee5b1c829a902f3c`；ahead 9 / behind 0；9 files，+386/-44。
- 最终 CI：Run #4308 / `51309884662`，tested SHA 精确绑定最终 HEAD，8/8 jobs completed/success。Python 616 tests / 1 skipped；Android `testDebugUnitTest`、Debug APK build、Release APK build 成功。
- 核心结果：per-target retry deadline；single generation-owned timer；60s per-peer no-route fallback 且在真实 directed challenge 排队入口限频；global recovery 与 peer-scoped recovery 保持不同权限；fresh-route unattempted target 1.5s bounded continuation；SQLite pending query 上限由50统一至200。
- 保留 ZL-04 primary-failure handler seam 与 ZL-05B Listener/ACK/双 Service lifecycle；不改变 ACK grace route-refresh 判定，不移植 cache/protocol preflight/FileLogger。
- Run #4308 首次 build 曾出现一次双 Service UDP session receive timeout；只重跑失败 build job，同一 SHA 后续成功。该间歇性测试现象登记为观察项。
- Artifact：ID `17653101960`，841,278 bytes，zip SHA256 `295971660abbedac5833435843271a27597a5e5f410bc2c8ef84536e045721d6`；仅生成未安装。
- 候选-only：未建 PR、未合并、未 cherry-pick、生产 runtime 0 修改；未进行真机/Armbian/E4/E5 验收。#4029 最终 ACK/Outbox terminal state 不因 B1 CI 而宣告闭环。
- 下一批：B2 ACK grace route-refresh 判定，区分 routeCandidates、buildAdmitted、actual UDP attempts、ACKed；B2 完成前不进入 B3。


## 3.93 ZL-04/ZL-05 B2 ACK grace route-refresh 判定完成（2026-12-23）

B2 已在既有候选分支 `test/zl04-target-admission-20261223` 完成；详见 `docs/repair-reviews/ZL04_B2_ACK_GRACE_ROUTE_REFRESH_20261223.md`。

- B2 起点：`402375538350ebd643d01e9cee5b1c829a902f3c`；最终 HEAD：`db111737b6f1aa24dac2eb1502bea6c2aa33bfb3`；ahead 9 / behind 0；5 files，+116/-21。
- 最终 CI：Run #4317 / `51312704341`，精确 tested SHA，8/8 jobs completed/success。Python 616/1 skipped；Windows/Ubuntu 模拟器和 Rescue2 模型通过；Android unit、Debug、Release slim build 通过。
- ACK grace 将 routeCandidates、buildAdmitted、actual UDP attempts、durable ACK 分离。route candidate 存在但 build admission=0（例如 retry backoff）不触发 subnet discovery；无 route candidate 或真实 UDP attempt 后缺 ACK 才允许受限 refresh；all-ACK 与空目标路径保持各自语义。
- 首轮 Run #4312 的 3 failures / 2 errors 来自旧静态契约对旧表达式/日志措辞的依赖；已更新契约并补充 policy 单测。Run #4312 的 Android build 因连续 push 的 before/after 检测范围而跳过；Run #4317 对最终 SHA 完整执行 Android build 并成功。
- Artifact ID `17654032176`，843,181 bytes，SHA256 `417173e0a0a8958940f2e9c56d06434b7b24c513dbc066f7b3bff1494ab4047a`；仅生成未安装。
- 候选-only：未建 PR、未合并/ cherry-pick、生产 runtime 0 修改；未部署或设备验收。#4029 最终 ACK/Outbox terminal state 仍未闭环。B1 双 Service UDP timeout 仍保留为间歇性 CI 观察项。
- 下一批建议 B3：fragment cache / protocol preflight；不得据 B2 CI 推断 E4/E5 已完成。


## 3.94 ZL-04/ZL-05 B3 fragment payload cache / protocol preflight 完成（2026-12-23）

B3 已在既有候选分支完成；详见 docs/repair-reviews/ZL04_B3_FRAGMENT_CACHE_PREFLIGHT_20261223.md。

- 候选：test/zl04-target-admission-20261223；B3 base db111737b6f1aa24dac2eb1502bea6c2aa33bfb3；最终 HEAD e02b90751a1e1c5ae9196bbed38303411ae51c51；ahead 21 / behind 0；8 files，+383/-18。
- 发送端增加无分配 UTF-8 protocol preflight、不可变消息级 PreparedMessage 与有界惰性 fragment payload cache：4 entries / 768 KiB Base64 chars / 2min TTL / LRU；多个目标及 ACK window continuation 复用消息级分片数据，目标认证 JSON/HMAC 报文仍独立生成。无后台 timer/worker；Service teardown close。
- 接收端原持久缓存边界经审计并补测：32 sessions / 2 MiB / 30min TTL；惰性清理、session cascade、duplicate idempotency 与 conflicting index reject；Inbox commit 前不发 final chat.ack。
- 最终 CI Run #4338 / 51315686128，精确 SHA，8/8 success；Python 617 / 1 skipped；Windows/Ubuntu simulator、Rescue2 model、socket binding、Android unit/debug/release 均通过。Artifact 17656255228，846,106 bytes，SHA256 c526f96eb123102be9afc1f2f9df25f2655206752a1746184c645e7911b6ca45，未安装。
- 失败记录：Run #4329 2 个旧静态契约失败；Run #4336 1 个旧调用层级断言失败；调整测试边界后 Run #4338 全绿。前两轮 Python job 失败，依赖的 Android build 未运行；最终轮完整执行 Android。
- 分支操作纠错：一次测试文件创建遗漏 branch 参数，短暂落在默认分支 main；随即删除，当前 main 树已验证该文件不存在。详情见 B3 报告。没有生产 authoritative branch runtime 变化。
- 候选-only：无 PR/merge/cherry-pick/安装/部署。#4029 最终 ACK/Outbox terminal state 与 E4/E5 仍 pending；B1 UDP timeout 仍是 CI 观察项。
- 下一批建议 B4：mixed-target / Path-A→Path-B 真正集成发送链回归。


## 3.95 ZL-04/ZL-05 B4 mixed-target / Path-A→Path-B 集成回归完成（2026-12-23）

B4 已在现有候选分支完成，正式报告：`docs/repair-reviews/ZL04_B4_MIXED_TARGET_PATH_A_TO_B_INTEGRATION_20261223.md`。

- 候选 `test/zl04-target-admission-20261223`；B4 base `e02b90751a1e1c5ae9196bbed38303411ae51c51`；final/tested SHA `c43d193b634794f2388739be128c7a3ff96a2cec`；ahead 1 / behind 0；1 test file，+67/-0；生产 runtime 0 files。
- 新增 TrackingService 真实两参数发送入口 mixed-target integration：预先 ACK 的 peer 不再发送；具备有效 Path A/Path B route 的 peer 在 Path A socket send 异常后由生产 failure handler 转入 Path B 真实 loopback UDP；无 route/backoff peer attempt count 不增加。
- 断言 Path A + Path B distinct endpoint attempts=2；ACKed target attempts=0；offline/backoff target attempts 保持1；UDP send success 不视为 final chat.ack；Outbox 仍有未 ACK target 时不 terminal；Path B Listener Lease current。
- 同一候选已有 dispatcher 级 real UDP fallback、旧 DispatchContext 不能借用 replacement Lease、Path Generation 递增、ACK-before-dispatch 与不同 peer 并发门禁测试继续执行。
- 最终 CI Run #4339 / `51317986843`，tested SHA 精确等于候选 final，8/8 jobs success；Python 617 tests / 1 skipped；Windows/Ubuntu simulator、Rescue2 reference model、socket binding、Android testDebugUnitTest / Debug / Release slim 均通过。Artifact `17654444647`，845,883 bytes，仅生成未安装。
- 本批没有 CI failure 或 rerun；没有生产 Java 变化、依赖/线程/timer/polling/扫描/DB schema/wire protocol 变化。
- 证据为 Robolectric 合成 path identity + 真实 UDP loopback Service integration，不是物理 LAN / OEM / 真机验收。E4/E5、现场 CPU/能耗、#4029 final ACK/Outbox terminal state 仍 pending；B1 双 Service UDP timeout 观察项仍保留。
- 候选-only：无 PR、merge、cherry-pick、生产 runtime 同步、APK 安装或部署。生产分支本次仅文档更新。

状态：`B4_IMPLEMENTED / FINAL_CI_GREEN / SERVICE_MIXED_TARGET_INTEGRATION_TESTED / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING`。下一步先做 B1–B4 组合候选复核，不因 B4 单项 CI 绿灯而关闭 ZL-04/ZL-05 或 #4029 现场问题。


## 3.96 ZL-04/ZL-05 B1–B4 累计组合审计：长消息 packet rebuild 仍未关闭（2026-12-23）

专项报告：`docs/repair-reviews/ZL04_B1_B4_COMBINED_AUDIT_20261223.md`。

- 候选 `test/zl04-target-admission-20261223` final `c43d193b634794f2388739be128c7a3ff96a2cec`；从 B1 初始基线 `14f3dd92d99b4b6301adcab68182b6971db0b6a9` 累计 ahead 40 / behind 0；18 files，+952/-83。
- B1 per-target deadline / generation-owned timer、B2 ACK grace route candidate 语义、B3 message-scoped payload cache、B4 mixed-target Path A→B 的主要门禁没有发现已证实的跨批次语义冲突；候选仍非生产。
- **P1：** B3 缓存只复用 UTF-8/SHA/chunk/Base64 payload；`scheduleLanChatFragmentWindowAdvance()` 每次 continuation 仍调用 `buildAuthenticatedLanChatFragmentPackets()`，遍历所有 fragments，重建全部 target-specific JSON/HMAC bytes，然后才选择最多 8 片发送。故每个 ACK window 仍是 O(total fragments) packet envelope build；#4029 类重复构建成本仍在。
- **P1：** 没有完整 Service-level long-message ACK bitmap continuation → final authenticated chat.ack → Outbox terminal 闭环证据。B4 Service-level mixed-target test 为短消息；long-fragment build admission 目前 helper-level 覆盖。
- **P2：** B1 缺少覆盖 TrackingService scheduler/recovery/queue saturation/Service teardown 的可控 Service-level timer integration；pending SQL 只验证 75 条越过旧 50 上限，未测 200/201 边界。
- **P3：** `scheduleLanChatRetryFromOutbox()` 的 `activePeers` 集合只分配/填充而未消费。
- 最终累计 CI 仍为 Run #4339 / 51317986843，精确 SHA，8/8 success；自动化/模拟器/loopback 通过不代表物理 LAN、OEM、实机长消息或 #4029 现场 ACK 已验收。
- 本轮只读审计，没有候选代码或生产 runtime 修改。未创建 PR/merge/cherry-pick/install/deploy。

决策：B1–B4 组合审计完成，但整合验收不关闭；**暂停 B5 FileLogger**，下一批先做 B3.1：比较有界 per-peer authenticated packet cache 与按需 8-fragment window builder，选最小内存且避免全量重建方案；同步补 Service-level long-message mixed-target/ACK/final ACK/Outbox terminal 测试、B1 scheduler integration 和 SQL 200/201 边界。#4029、E4/E5 继续 pending。


## 3.97 ZL-04 B3.1 方案评估：推荐按需构建 Fragment Window（2026-12-23）

专项报告：`docs/repair-reviews/ZL04_B3_1_WINDOW_BUILDER_DESIGN_EVALUATION_20261223.md`。

- 当前 ZL-04 B1–B4 候选：`test/zl04-target-admission-20261223` HEAD `c43d193b634794f2388739be128c7a3ff96a2cec`；生产权威 HEAD（评估时）`6cccae50a3b09b30cc3d1d36166d87286becba52`。
- 发现 ZL-03 Batch C 已实现方案 A：`LanChatFragmentPacketCache`，identity messageId×peerId，sender/target/body/createdAt 二次校验，8 entries / 4 MiB estimated retained / 30m TTL / LRU / lazy expiry / Service clear；Batch C Run #4288 / 51280081514 8/8 success。
- 该实现进入 `integration/zl03-a-d-20261223` HEAD `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`，Run #4299 / 51297326082 8/8 success；PR #17 仍 Draft/open/not merged。没有进入生产。
- 方案 A 改造小且有证据，但首次 miss 仍全量构建 N 片；4 MiB cap 在完整 builder 返回后才统计，限制 retained bytes 而非临时峰值；多 peer 仍分别全量构建；同 key 并发 miss 可能重复 builder。
- 方案 B 复用 B3 `PreparedMessage`，只为当前 ACK bitmap 缺失窗口（最多 8 片）生成 target-specific JSON/HMAC；all-acked 只构建最后一片 completion probe；初始 wildcard broadcast 只生成首 8 片；短消息路径不变。
- **建议 B3.1 选择方案 B**：峰值 encoded bytes O(8)，不预构建未到达窗口的数据报，避免完整 packet list 缓存与第二套大对象缓存；方案 A 保留为已验证回退。
- 方案 B 需要同步改造初始单播/广播、ACK continuation、Path A→B fallback 数据契约。窗口必须在对应 endpoint `markAttempt()` 前构建；fallback 尽可能复用同一 FragmentWindow bytes；所有最终发送仍通过既有 RouteBinding / Listener Lease / generation / target dispatch gate。
- 本轮只完成设计评估和 Markdown 归档，没有候选 runtime/test/workflow/schema 变化，没有新分支/PR/merge/APK/device 操作。
- 实施建议拆 B3.1-A builder+计数测试、B3.1-B 接入初始发送/广播/continuation、B3.1-C fallback + long-message final ACK/Outbox terminal E2E；每批完整 CI。
- #4029 final ACK / Outbox terminal、E4/E5 仍 pending；B5 FileLogger 暂缓。

状态：`B3_1_DESIGN_EVALUATED / OPTION_B_RECOMMENDED / OPTION_A_REFERENCE_RETAINED / IMPLEMENTATION_NOT_STARTED`。本评估不构成运行时代码修改授权。


## 3.98 ZL-04 B3.1-A 独立 Fragment Window Builder 完成（2026-12-23）

- 报告：`docs/repair-reviews/ZL04_B3_1_A_WINDOW_BUILDER_20261223.md`。
- 复用候选 `test/zl04-target-admission-20261223`，基线 `c43d193b634794f2388739be128c7a3ff96a2cec`，最终 HEAD `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`。
- 新增独立 `LanChatFragmentWindowBuilder` 与 8 个单测：初始最多 8 片、ACK bitmap 跳过已确认分片、窗口推进、all-acked 最后一片 completion probe、peer HMAC isolation、wildcard 首窗、bitmap/窗口边界、MTU 和 defensive-copy。
- 相对基线 4 commits ahead / 0 behind；2 files，+428/-0（builder +203、tests +225）。
- 最终 Run #4343 / 51328019313，精确 SHA `576f84e6...`，8/8 jobs success；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。Artifact 17660417394 / 849,872 bytes，仅生成未安装。
- 失败记录：#4341 Java 测试方法标识符非法；#4342 测试未启用 Robolectric，Android Base64 在 JVM 测试环境失败；两者均修正，最终 #4343 完整 CI 成功。#4340 只测 builder 源码，不作为最终验收。
- 本批仅新增 builder/test，未接入 TrackingService；没有修改发送调度、ACK 持久化、Path fallback、schema、DB 或生产运行时代码。无新分支/PR/merge/install/deploy。
- B3.1-A 已完成；B3.1-B 才接入初始单播、wildcard 首窗广播和 ACK continuation。Path A→B / final ACK / Outbox terminal 属 B3.1-C。#4029 与 E4/E5 仍 pending。

状态：`B3_1_A_BUILDER_IMPLEMENTED / CI_4343_8_OF_8 / CANDIDATE_ONLY / NOT_SERVICE_INTEGRATED`。


## 3.99 ZL-04 B3.1-B Service Fragment Window 接入完成（2026-12-23）

- 专项报告：`docs/repair-reviews/ZL04_B3_1_B_SERVICE_WINDOW_INTEGRATION_20261223.md`。
- 复用候选 `test/zl04-target-admission-20261223`；B3.1-A 基线 `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`；最终候选 / CI tested SHA `a3eaf687fe320969a0d95cdeb0203fb876f97acf`。
- B3.1-B 改动 4 files，+197/-139：builder +8/-4，TrackingService +123/-123，Java tests +19，Python contracts +47/-12。10 个顺序提交，非 10 个独立功能批次。
- Service 已接入 fixed-target unicast、wildcard broadcast first window、ACK continuation；fallback payload 类型改为不可变 Window 并复用已编码窗口。构建最多 8 片 / completion probe 1 片；durable bitmap 是全消息计数依据。窗口构建和 fragment progress load 在 FIFO lock / markAttempt 前；原 RouteBinding / Lease / generation / dispatch gate 保留。
- 修正 partial ACK 边界：firstMissing 可位于 8 片窗口内部，windowStart 向下对齐；已 ACK 项不创建 JSON/HMAC。新增第 9 个 builder 单测覆盖 index 0–2 ACK、3–7 missing。
- Run #4353 / 51332574683 对精确最终 SHA 8/8 success；Python 618 tests / 1 skipped；Android testDebugUnitTest、assembleDebug、slim assembleRelease success。Artifact 17663335149 / 850,204 bytes，仅生成未安装。
- #4346–#4351 迁移期 Python source-contract 失败均保留记录；#4352 Python success 但 Android build 因 path filter skip；#4353 才是完整验收。
- 本批仍为候选分支；无 PR/merge/install/deploy。Path A→B fault-injection、mixed-target E2E、final chat.ack / Outbox terminal E2E、E4/E5 未完成；#4029 未关闭。

状态：`B3_1_B_SERVICE_INTEGRATED / CI_4353_8_OF_8 / CANDIDATE_ONLY / NOT_MERGED / E4_E5_PENDING`。


## 3.100 ZL-04 B3.1-C Path A→Path B 与长消息最终 ACK / Outbox 闭环完成（2026-12-24）

- 专项报告：docs/repair-reviews/ZL04_B3_1_C_PATH_FALLBACK_LONG_MESSAGE_E2E_20261224.md。
- 候选分支 test/zl04-target-admission-20261223；B3.1-B 基线 a3eaf687fe320969a0d95cdeb0203fb876f97acf；最终候选 / CI tested SHA dfd5f6a4bde551a13501f26799266277e4870f7a。
- Path A 初始窗口真实 send failure → Path B bounded window；ACK continuation 的 Path A failure → Path B，并断言两路径 continuation datagram byte-for-byte 相同；mixed-target 保持 ACKed/backoff/offline/active 目标隔离。
- 长消息 2700 bytes / 9 fragments 经真实 Service Outbox send、UDP receive、durable fragment ACK、bitmap advancement、completion probe、重组/SHA-256、Inbox commit、最终 chat.ack 与 sender Outbox terminal。测试明确丢弃第一次 final ACK，验证 completion probe 能从 durable Inbox 恢复最终 ACK。
- RouteBinding / source endpoint / Listener Lease generation / ACK receipt / Path Write Gate / target dispatch gate 的身份、撤销与竞态测试通过；包括 path retirement 赢得 gate race 后拒绝 capture。
- 向后兼容修复：已提交旧 Inbox 可能保存本地接收时间；已存在 Inbox 的重放识别改为 authenticated sender + message ID + UTF-8 body length/SHA-256，允许时间戳不同的相同消息恢复 final ACK；不放宽未完成 fragment session 的 created_at_ms 严格匹配。新增旧 Inbox 兼容、正文冲突拒绝、未完成 session timestamp mismatch 拒绝测试。
- 相对 B3.1-B 基线 7 files +1001/-44；runtime +120/-15（TrackingService +96/-12，LanChatStore +24/-3），tests/contracts +881/-29。
- 最终 Run #4412 / 51405532882，精确 SHA，8/8 jobs success；Python 618 tests / 1 skipped；Android testDebugUnitTest、Debug、Slim Release 均成功。Artifact 17693916372 / 852,536 bytes，仅生成未安装。
- 失败历史 #4401–#4410 与中间成功 #4408/#4411 均在专项报告中分类保留；#4411 是旧 Inbox timestamp compatibility 前的中间全绿，#4412 才是最终验收。
- 候选未合并、未创建 PR、未安装/部署。#4029 整体关闭、E4/E5 真机验收、B1 intermittent dual-Service UDP receive timeout 仍 pending。

状态：B3_1_C_CANDIDATE_COMPLETE / CI_4412_8_OF_8 / LEGACY_INBOX_REPLAY_COMPATIBLE / NOT_MERGED / E4_E5_PENDING。


## 3.101 ZL-04 B3.1-C 晋级前独立审计：候选 CI 通过但生产晋级阻断（2026-12-24）

- 专项报告：docs/repair-reviews/ZL04_B3_1_C_PROMOTION_GATE_AUDIT_20261224.md。
- B3.1-C 候选 `test/zl04-target-admission-20261223` / `dfd5f6a4bde551a13501f26799266277e4870f7a`，最终 CI #4412 / 51405532882，8/8 success；该批次验收事实保持有效。
- 当前生产 HEAD `7a7dc7828de5d30e0a62f29dbfa079054480bd17` 与候选共同 merge-base `6d48010604b84ab0e2e235f703e82c1efdaed69c`。生产自 merge-base 以来 34 files 全为 docs；候选 32 files 为 runtime/tests/workflow，双方 changed-path 无重叠。候选 vs 当前生产 diverged：ahead 209 / behind 250；晋级范围是累计候选，不是单独 B3.1-C 7-file patch。
- 与 ZL-03 A–D 集成候选 `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` 同 merge-base、16 个 changed-path 重叠；PR #17 仍 Draft。不能整体 merge PR #17 或直接覆盖同名文件。
- 保留 B3.1-C 按需 8-fragment window，不叠加 ZL-03 full per-peer packet cache；保留当前 B1 per-target/generation timer、B2 route-candidate semantics、failure handler seam 与 legacy Inbox replay compatibility。
- 晋级前补测/整合缺口：worst-case authenticated fragment envelope cheap preflight；Service-level long mixed-target builder observer；TrackingService controlled scheduler integration；双 Service/独立 SQLite 长消息 E3 闭环。当前长消息测试为单 Service + test ingress seam，属于 E3，不是 E4。
- E4 independent process、E5 real devices/E6 matrix 均 pending；B1 intermittent dual-Service UDP timeout 仍为 open observation。#4029 未关闭。
- 当前状态：`DEVICE_PENDING / INTEGRATION_AUDIT_BLOCKED / NOT_MERGED`。本轮只读审计，无 runtime/tests/workflow/schema/build 修改；不合并、不安装、不部署。


## 3.102 Device Finder 双主线与分支收敛治理（2026-12-24）

- 用户确定长期模型：`feature/lan-p2p-v2-only` 是唯一权威生产分支，不日常吸收其他分支；`integration/device-finder-mainline` 是唯一长期日常集成测试分支，持续领先生产 runtime/tests/workflows，并负责吸收零散专项测试分支。
- 集成分支当前 HEAD：`31ef81a9896ed72b6485607c31e7df300be8baa2`；起点为 ZL-04 候选 `dfd5f6a4bde551a13501f26799266277e4870f7a`。R1 Rescue2 fragment diagnostics 已选择性吸收，最终 Run #4414 / 51417168227 精确 SHA 7 success、1 Android build skipped；Python 630 tests / 1 skipped。
- 首批来源 `test/rescue2-fragment-diagnostics-20261222` @ `a9f2658d8d97df2260a9ef65907be15e0d91f212`，PR #16 已 closed/not merged；有效代码和测试已进入主线。Run #4413 首轮 1 mock interface error 已修复，历史保留。
- INIT-04/Stage-0 来源通过内部 PR #19 选择性审查；ZL-03 A–D 通过内部 PR #17 选择性审查。两者未合并；禁止整分支覆盖或直接并入生产。
- 当前分支目录快照：42 branches、8 open PRs；完整 HEAD/PR 映射见 `docs/REPOSITORY_BRANCH_REGISTER_2026-12-24.md`。
- 权威文档只在生产权威分支维护；集成分支只领先代码和测试。任何生产阶段性晋级都需独立评审及用户明确授权。
- 当前没有生产 runtime merge、APK install、device deploy 或 E4/E5 完成声明。

## 3.103 分支吸收台账纠偏：排除已处理的 ZL-03 / ZL-04，建立防重复核对闭环（2026-12-24）

权威明细：docs/REPOSITORY_BRANCH_REGISTER_2026-12-24.md §7。该台账优先于本文件中较早的分支快照；旧快照保留为历史，不再作为当前待吸收队列。

- **长期集成主线当前 HEAD：** integration/device-finder-mainline @ 543ed92c9ed1e4428b1520fd4417cacd4c27f365。B-01/B-02/B-03 TrackingService lifecycle test batches 已完成；B-03 Build #4538 / Run 51590317522 为 10/10 Jobs，93 suites / 602 tests，0 failures/errors/skipped；E4 Gate 1 Run 51590317479 双 AVD UDP 长消息验收通过。该进展不改变生产分支。
- **ZL-03 A：** target-level build admission / pre-build eligibility 已选择性进入主线，属部分吸收；不重新启动 A 批次。
- **ZL-03 B：** Outbox wake/retry scheduling 已进入主线；保留 per-target deadline、generation-owned single timer 与 peer-scoped / bounded fallback；不重复吸收。
- **ZL-03 C：** 不吸收完整 LanChatFragmentPacketCache per-message×peer authenticated packet cache；保留 ZL-04 B3.1 按需 ACK fragment window，单次最多构建 8 个缺失分片。不能把“C 有内容未吸收”误写成“C 整批待吸收”。
- **ZL-03 D：** 仅 FileLogger.java 与 FileLoggerTest.java 已选择性吸收，主线提交 37a84008b8d75f8acef21c29d57f6a236342e9a8；workflow filtering、DiagnosticExecutorTest 旁支变化和整包 docs 不吸收。
- **ZL-04/ZL-05：** 候选 SHA dfd5f6a4bde551a13501f26799266277e4870f7a 已是长期集成主线起始代码基线/祖先。PR #18 closed/unmerged 不等于候选代码缺失；B1–B4/B3.1-C 不重新列入待吸收。
- **PR #17：** Open/Draft、未合并；仅为 ZL-03 选择性来源审查记录。A/B/D 已按上述范围处理，C 的完整 packet cache 明确拒绝，不整包合并。
- **PR #19：** Open/Draft，Stage-0 / INIT-04 来源；GitHub 当前显示 1,407 commits / 173 changed files。只列为逐项待核验，不宣称整包未吸收或已吸收。必须与当前主线 HEAD 对照后逐功能/文件分类。
- **本次纠偏原因：** 既有分支登记册主要记录了来源分支和 PR 状态，却没有持续维护“已吸收 / 部分吸收 / 明确拒绝 / 被替代 / 待核验”的逐项台账；随后恢复工作又把 Open PR 和历史差异误当作待吸收证据，造成重复工作风险。此后必须先查 §7 台账，再检查 ancestry、unique commits、changed paths 和文件语义；unknown 不得自动升级为 pending。
- **边界：** 本次只更新生产权威 Markdown；生产 runtime/tests/workflows/schema/build 未修改；未合并/cherry-pick、未改变 PR 状态、未创建/删除/归档分支、未安装 APK、未部署或操作设备。文档提交不代表 runtime CI 通过。

## 3.104 PR #19 首批网络事件过滤切片进入长期集成主线（2026-12-24）

权威吸收明细：docs/REPOSITORY_BRANCH_REGISTER_2026-12-24.md §7.5。本批仅选择性吸收 PR #19 的 Network callback semantic filter，不合并 PR #19 整体。

- 集成主线：integration/device-finder-mainline HEAD 4be58cfd9d21664922e1e45403bc350f9ea50192。
- 接收 3 个文件：LanNetworkEventFilter.java（源 SHA f132f0df2dea768a0aa42f71d107a78d5dd9319a）；LanNetworkEventFilterTest.java（源 SHA 04a80dae46d84757a4b7d5cde7c903a0ac9ea27c）；TrackingService.java 的 WifiLanNetworkCallback 接入。
- 过滤器在 callback 入队前抑制无语义变化的 capabilities / IPv4 LinkProperties 事件；保留真实 membership、IPv4 address/route、VPN transition、new Network identity 事件。复用当前主线的 executeMaintenance 和 coalesced maintenance，不引入 PR19 旧的 requestLanPathReconcile 接口。
- Build #4539 / #4540 / #4541 最终结果均成功；#4541 Attempt 1/2 的 direct UDP topology smoke 因 Sender AVD 无 wlan0 IPv4 失败，Attempt 3 通过。E4 Gate1 #53/#54/#55 全部成功。
- Build #4541 Attempt 3 为 10/10 Jobs；testDebugUnitTest 与 assembleDebug 成功。E4 Gate1 #55 两条 2700-character 消息各 9/9 fragments ACK，Inbox committed，partialFragments=0。
- 本批只更新 integration/device-finder-mainline；生产 runtime 未变。PR #19 仍是逐项待核验来源；NetworkSnapshotProvider、hotspot state、peer recovery/admission、broadcast ingress、fragment retry、listener admission、Outbox eligibility、transmit ordering 等尚未完成语义核对。
- CI 运行治理：三次逐文件 push 触发三组 Build/E4 workflow，造成不必要的并发和重复验收；后续多文件吸收先建单一 tree/commit 再 push。

**状态：** PR19_NETWORK_EVENT_FILTER_SLICE_ABSORBED / BUILD_4541_ATTEMPT3_10_OF_10_PASSED / E4_GATE1_55_PASSED / PR19_REMAINDER_UNCLASSIFIED / PRODUCTION_RUNTIME_UNCHANGED。

## 3.105 PR #19 Outbox eligibility 与 Peer Discovery backoff 互补评估（2026-12-25）

专项报告：`docs/repair-reviews/PR19_OUTBOX_PEER_DISCOVERY_COMPLEMENT_REVIEW_20261225.md`。

- 实时 GitHub 核验：长期集成主线 `integration/device-finder-mainline` HEAD 为 `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`，比旧记录 4be58cfd 前进 3 commits；这 3 commits 只新增 NetworkSnapshotProvider.java 与测试。当前 TrackingService 尚未接入 Provider。PR #19 来源 SHA `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`，Open/Draft，未整包合并。
- Outbox：当前主线 MAX_PENDING_MESSAGES=200，先 loadPending(200)，再进入最多 3×3=9 条发送批次；没有独立 message-level eligibility 过滤。PR #19 来源先 loadPending（Store 内部 cap=50），再 eligibility 过滤后最多选 9 条。来源语义值得采用，但固定 50 条快照仍可能遮挡更后面的可达消息。下一步先设计有界 keyset paging/scan continuation，不原样吸收 helper。
- Peer discovery：当前主线已有 per-peer 60 秒 probe timestamp、单一 Outbox wake timer、peer/global recovery reset、reservation token 和 executor rejection rollback。来源新增 60/300/900 秒 peer miss backoff、原子 miss dedupe、peer success reset、path invalidation clear。建议采用递增 miss 状态，保留主线单一 scheduler；reservation 与 confirmed miss 分离，不叠加第二 timer。
- 状态分类：Outbox `SOURCE_SEMANTICS_ACCEPTED_FOR_DESIGN / NOT_INTEGRATED`；Peer backoff `COMPLEMENT_RECOMMENDED / NOT_INTEGRATED`。均非已吸收、非 CI/AVD 通过。
- 下一步：P19-OUTBOX-DESIGN 与 P19-PEER-BACKOFF-DESIGN，先冻结 bounded scan、state owner、deadline composition、rollback semantics 和测试矩阵，再另行授权 runtime/test 实施。
- 本轮只更新生产权威 Markdown；未改 runtime/tests/workflows/schema/build；未合并、安装、部署或进行设备验证。


## 3.106 P19 Outbox 候选与容量公平性设计纠偏（2026-12-25）

权威设计报告：`docs/repair-reviews/P19_OUTBOX_ELIGIBILITY_AND_CAPACITY_DESIGN_20261225.md`。

- 纠正前轮 keyset paging 假设：`MAX_PENDING_MESSAGES=200` 同时是入队硬容量和读取上限；`hasOutboxCapacity` 对所有非终态行（含 `waiting_peers`、`retry_paused`）计数，并限制正文 8 MiB。因此当前没有第 201 条未终态消息，keyset paging 不是当前阶段必需项。
- 当前主线读取最多 200 条后直接按 3×3 处理；PR #19 来源读取最多 50 条后才做 message eligibility。建议采用来源 eligibility 语义，但必须基于完整 200 条有界快照，先做 per-message/per-target eligibility，再取最多 9 条；使用批量 target snapshot，不能照搬来源 N+1 查询。
- 来源 eligibility 目前只检查 fresh route 或 peer backoff due，没有在消息筛选阶段检查 endpoint-specific target retry cooldown；下一版契约应至少有一个 target 真正可发送或可探测才占用批次。
- 新发现容量问题：`waiting_peers` 冻结且不自动重试、`retry_paused` 可恢复，但两者均占用 200 行/8 MiB；可能导致新消息入队被拒绝。Service 明确 Toast 拒绝并阻止发送，不静默丢失。
- 推荐继续设计活动池/恢复池/保留结果池与硬总容量的分离；不自动淘汰未 ACK 消息，数值待负载数据，当前不调整 200/8 MiB/7 天。
- ACK fragment ingress 以 `loadPending(200)` 全局候选扫描查找 messageId；被候选查询排除但仍存在的记录可能无法命中。应设计按 messageId 精确读取，作为独立修复/测试切片。
- 状态：`ELIGIBILITY_DESIGN_RECOMMENDED / CAPACITY_POOL_POLICY_OPEN / ACK_DIRECT_LOOKUP_RISK_IDENTIFIED / NOT_IMPLEMENTED`。本轮只读与文档更新，无 CI/AVD/真机通过声明。


## §20 P19 Outbox 容量分池原则获用户确认（2026-12-25）

专项补充：`docs/repair-reviews/P19_CAPACITY_POOL_POLICY_ADDENDUM_20261225.md`。

- 用户同意 `waiting_peers` 从活动发送/重试池额度分离，作为冻结保留结果继续保存；仍受独立保留池与全局存储硬限制约束。
- `retry_paused` 独立作为可恢复积压；活动池为新消息保留 admission headroom；不自动淘汰仍未 ACK、仍可恢复的固定目标消息。
- **容量数值暂定且未来必须可调**：当前 200 行、8 MiB、7 天仅是现状基线，不是永久架构常量。各池配额与活动预留空间集中配置、范围校验，并始终服从全局硬上限。
- 不臆定新数值；待负载测量和专项压力测试后再提出默认值。数据模型、迁移兼容、并发 admission、配置来源及池满行为仍待设计。
- 状态：`POOL_SEPARATION_PRINCIPLE_USER_APPROVED / TUNABLE_CAPACITY_REQUIRED / NO_RUNTIME_CHANGE / NOT_CI_VERIFIED`。


## 3.107 P19 Outbox 容量分池数据模型设计草案（2026-12-25）

专项设计：`docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md`。

- 将逻辑池优先定义为由现有 Outbox state 派生的分类，不新增重复 `pool_class` 状态列；实现前必须审计全部 state 写入/读取/迁移，未知 state fail closed。
- 消息行是 row quota 单位，正文 UTF-8 bytes 是 body-byte quota 单位；target 行、索引/SQLite page、日志另行测量，不混入 body-byte 计量。
- 推荐 per-pool ceiling + global hard cap；各池 ceiling 不可透支，全局行数/正文 bytes 仍为最终边界。各池上限之和是否受限取决于“预留分区”还是“独立 ceiling”语义，本稿推荐独立 ceiling + global cap。
- ACTIVE 新消息 headroom 的计量字段/释放时机尚未冻结；RECOVERY→ACTIVE 在活动池满载时必须保留恢复资格并有界公平，不能突破配额或丢失事件。
- 集中不可变配置快照；调低上限不删除现存记录，按 over-limit 状态阻止新增/晋升；调高后后续 admission 生效。
- 入队、状态迁移和恢复提升的容量核算与写入必须同事务；终态历史清理与非终态池分离。
- 当前没有新数值，没有 runtime/schema/test/workflow 修改，没有 CI/AVD/设备验证。状态：`CAPACITY_POOL_DATA_MODEL_DESIGN_DRAFT / NOT_IMPLEMENTED / NOT_CI_VERIFIED`。


## 3.108 P19 Outbox 容量模型与集成源码核查（2026-12-25）

专项设计：`docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md` §11。

- 在集成主线 HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f` 核实 `LanChatDeliveryState` 六种状态：`discovery_pending/pending` 属 ACTIVE，`retry_paused` 属 RECOVERY，`waiting_peers` 属 RETAINED，`delivered/expired` 属 TERMINAL。state-derived pool 映射有源码依据，不必新增重复 `pool_class` 列。
- 两条 enqueue 入口均在 SQLite transaction 内做当前 global row/body-byte 检查；TTL 先转 expired；终态清理只删 delivered/expired。
- global/peer recovery 会在事务内把 retry_paused 改为 pending，但当前没有 per-pool capacity gate；未来加入 ACTIVE ceiling 时必须原子检查，ACTIVE 满载不能消费恢复资格。
- headroom 可能从 attempt/recovery 持久字段派生，但尚未覆盖所有旧迁移和状态路径，仍为待验证。
- 本轮只读源码与文档，无 runtime/test/schema/workflow 修改，无 CI/AVD/设备验证。


## 3.109 P19 Outbox 容量分池专项测试缺口核查（2026-12-25）

报告：`docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md` §12。

- 现有 Store 测试覆盖统一 200 行、waiting_peers 计入、delivered 释放、UTF-8 aggregate bytes，以及 peer/global recovery cooldown。
- 尚无 retry_paused 独立池、三池混合/global cap、ACTIVE 满载 recovery promotion 保资格、headroom、并发 enqueue pool caps、动态调参/迁移/unknown-state 专项验收。
- 现有测试只作为回归基线，不代表容量分池已验收；未来必须新增与新状态模型匹配的专项测试。
- 本轮只读测试资产核查，无测试/代码/workflow 修改，无 CI/AVD/设备验证。


## §23 P19 Outbox TTL、历史清理、Headroom 与 Recovery promotion 补充审计（2026-12-25）

专项报告：`docs/repair-reviews/P19_OUTBOX_ELIGIBILITY_AND_CAPACITY_DESIGN_20261225.md` §13–§14。

- 用户要求 7 天 TTL 可调、自动历史清理和手动清理都具备。当前 TTL 是编译期常量并在入队时固化为 `expires_at_ms`；普通改常量不会重算既有消息 deadline。
- `expireOutboxMessages()` 只标记 expired，不删除历史。**自动终态 Outbox 历史清理目前缺失**；终态记录可能持续增长。
- **手动清理已经存在**：ChatActivity 投递状态管理入口中的“清理已结束记录”二次确认调用 `clearTerminalOutboxRecords()`，仅清理 delivered/expired Outbox 与 targets，不清聊天 transcript、peer 或非终态消息。后续复用并补验收，不重复造入口。
- TTL、终态历史自动保留期、手动清理是三个独立策略；建议新增终态时间戳，自动清理复用现有 maintenance scheduler，不新增常驻 worker/第二套 Outbox timer。
- Headroom 可从现有 attempt/recovery 时间戳推导的候选已识别；首次 dispatch reservation 成功提交即释放新消息 headroom，不以 UDP 成功/ACK 为准，仍需迁移与并发测试。
- Recovery promotion 必须先持久授予资格、容量可用时再事务性晋升；当前方法会立即将 retry_paused 改 pending 且无 ACTIVE cap。ACK/TTL 释放 ACTIVE 槽后的 re-plan wake seam 也需补齐。
- 只读源码审计与文档更新；无 runtime/schema/test/workflow 变更，无 CI/AVD/真机/Armbian 通过声明。


## 3.110 用户确认的推进顺序与 AVD 验收优先批次（2026-12-25）

权威计划：`docs/AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md`；治理事件：`GOV-2026-12-25-01`；决策 ID：`DEC-20261225-001`。

- **用户确认的执行顺序：** 先恢复权威状态；随后优先推进 AVD/验收能力建设；再按既有决定推进 P19 未完成功能，并让专项测试与实现同步；最后逐批完成 CI、AVD、风险和证据收敛。
- **实时基线（本次文档提交前）：** 生产 HEAD `4421afe55f409160504298d37adbad1e1921a890`；长期集成 HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`。本次仅生产权威 Markdown 更新，不改 runtime/tests/workflows/schema/build。
- **NSP-01：** 已完成；Provider 专项测试 6/6、Android 单测 619 项通过；Build Run `51616719900` 10/10 Jobs success；E4 Gate 1 Run `51616720024` success，均绑定集成 SHA `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`。
- **NSP-02：** 用户已授权仅在长期集成分支选择性接入 Provider；当前尚未接入 TrackingService。禁止整文件替换 TrackingService，不改生产分支，不吸收 PR #19 其他功能。
- **E4 Gate 1 #58：** 两条 2700 字符长消息均 9/9 fragment ACK，Outbox target acked、Receiver Inbox committed、partialFragments=0。它证明固定 Wi-Fi 双 AVD 生产链路，不证明 VPN/热点/STA+AP/Path A→B/自然发现/ACK 撤销竞态/OEM。
- **Harness 缺口：** 当前 Gate 1 已采集 PID、Listener count、Socket 和网络诊断，但 Listener count 尚未形成唯一 owner 的明确硬断言；单 AVD isolation job 的日志存在 skipped 测试，必须确认每个进程/SQLite/进程死亡用例的实际执行与结果，不能仅以 Job success 结案。
- **当前唯一下一步：** BATCH-AVD-01 覆盖矩阵与 Harness 有效性审计；完成后执行已授权的 P19-NSP-02。
- **授权边界：** 当前文档记录不授权生产同步、PR #19 整包合并、APK 安装、部署或真实设备操作。


## 3.111 BATCH-AVD-01 覆盖矩阵与 Harness 有效性审计进展（2026-12-25）

专题矩阵：`docs/AVD_COVERAGE_MATRIX_20261225.md`；执行计划：`docs/AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md`。

- 已完成 Unit、Service Integration、单 AVD 多进程、E4 Gate 0/1 双 AVD和历史真实设备资产的初始覆盖盘点；各场景边界见矩阵。
- E4 Gate 1 #58（Run `51616720024`）在 integration SHA `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f` 通过：两条 2700 字符消息各 9/9 ACK，Inbox committed，partialFragments=0。
- 发现旧 Gate 1 Listener runtime/registry count 仅诊断采集，缺少恰好一个 Listener 的硬断言；单 AVD isolation job 缺少逐项测试结果留档。
- integration SHA `6eacf4d21f1a83b4ce73d6e24fe415033a63fc64` 已增加 PID/进程/SQLite 路径、Listener/Registry 数量与 Socket 状态硬断言，以及 JUnit XML 核验和 Artifact 上传。
- Build #4545 Run `51644091229`、E4 Gate 1 #59 Run `51644091238` 记录时仍在执行；本批未完成。
- 当前唯一下一步：收束 #4545/#59，修复失败或确认通过；随后执行已授权 P19-NSP-02。生产 runtime 未修改。


### 3.112 PR #19 全量文件台账与 AVD 批次结案（2026-12-25）

- `P19-LEDGER-COMPLETE` 已完成：PR #19 源 SHA `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` 的 173 个 changed files 已逐项登记 disposition、当前 integration blob 和后续动作；详见 [`PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md`](repair-reviews/PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md)。
- 账本完成不等于 PR 全量吸收：PR 仍 Draft/未合并；2 exact、85 divergent、86 missing 是路径/blob 比较，语义吸收按台账逐项判定。
- BATCH-AVD-01 在 integration SHA `a5dda4174f0ca779728ca1deaf7e092f70313d0a` 结案：Build #4552 `51685111361` 10/10 Jobs success；E4 Gate 1 #65 `51685111266` success；39 项 LanChatStorePersistenceTest 失败 0；两项进程/SQLite 隔离测试真实执行并通过；双 AVD UDP topology smoke 通过。
- 不扩大结论：固定 Wi-Fi/API30 双 AVD 不代表 VPN、Hotspot/STA+AP、网络切换、生产 Path-A→B、自然发现或 ACK revoke race 已验收。
- 旧 `§3.105` 的 keyset paging 建议由 `§3.106` 与 P19 Outbox 设计决策替代；权威规则为完整 200 条有界快照，不做 keyset paging。Outbox 容量分池/公平调度仍 DEFERRED。
- 下一批按已授权顺序执行 `P19-NSP-02`；其后仅按已定方案推进 Outbox eligibility、Peer Discovery/Recovery、Hotspot registration fence 和 Stage-0 跨平台测试，不重开已完成比选。


**Actions 编号勘误（2026-12-25）：** 原 §3.112 所称 Build #4553 应为 **Build #4552**（Run ID `51685111361`）；GitHub 实际记录为 10/10 Jobs success。E4 Gate 1 #65（Run ID `51685111266`）success。原编号属于文档误记，不是另一轮运行。


### 3.113 P19-NSP-02 Service 接入与真实 Android adapter 验收完成（2026-12-25）

- 集成分支最终 tested SHA：`bdb9549ca8eeaf8ae31ef5758bc5518e352d28ba`。`TrackingService.buildNetworkSnapshot()` 已接入 `NetworkSnapshotProvider`；capture sequence 分配与 Generation 发布共用 `NETWORK_STATE_LOCK`，仅 latest complete capture 可更新 signature/Generation；不完整快照不触发网络切换副作用；report 不再使用全局 `DeviceInfoUtils.getLocalIpAddress()` 回填当前 Network 的空地址。
- Service 集成测试 3/3：VPN 地址不跨接口回填、不完整快照不推进 Generation、旧并发采集不能覆盖新采集。Build #4556/#4557 的 Android 单测报告均为 96 suites、623 tests、0 failures、0 errors。
- Build #4556 Run `51690112082` 10/10 Jobs success；E4 Gate 1 #68 Run `51690112028` success。Build #4557 Run `51690329842` 10/10 Jobs success；E4 Gate 1 #69 Run `51690329886` success。
- Gate 1 #69 在两台 API30 AVD 上真实执行 Android adapter：sender `WIFI/wlan0/10.0.2.16`，receiver `WIFI/wlan0/10.0.2.17`，gateway `10.0.2.2`；与各自 wlan0 地址一致。两条 2700 字符消息各 9 fragments、ACK bitmap `111111111`、Outbox acked、Inbox committed；独立进程和 SQLite 验收通过。
- 失败处理记录：#4553/#4554 旧 Python 契约失败后更新测试归属并在后续 CI 通过；#4555 首次 topology smoke 失败，attempt 2 成功；#4556/#4557 topology smoke 成功。保留所有失败证据。
- 证据边界：当前 AVD 真实 adapter 验收覆盖 API30 Wi-Fi；不代表 VPN、移动网络、Hotspot/STA+AP 或 OEM 真实无线验收完成。后续按专项推进。
- 本批仅修改长期集成分支 runtime/test；生产分支只记录决策与证据，没有生产 runtime 变更，也未合并 PR #19。
- 下一批按既有授权推进 `P19-OUTBOX-ELIGIBILITY`，不重开已完成的 Outbox 方案比选。


### 3.114 P19 Peer Discovery/backoff 审计与推进顺序校准（2026-12-25）

专项报告：`docs/repair-reviews/P19_PEER_DISCOVERY_BACKOFF_AUDIT_DESIGN_20261225.md`。

- 用户确认的新顺序：`P19-PEER-BACKOFF` → `P19-HOTSPOT-LISTENER-FENCE` → `P19-OUTBOX-ELIGIBILITY-ACCEPTANCE`。旧 §3.113 中“下一批 Outbox eligibility”作为当时计划保留历史，不再作为当前执行顺序。
- 集成主线当前已有固定 60 秒 per-peer probe timestamp、单一 Outbox wake timer、peer/global recovery reset 和 directed challenge queue reservation；但没有 60/300/900 秒 confirmed-miss 状态。worker 在 executor 接纳后因 stale path/route/ACK 等提前退出时没有统一 reservation rollback；当前 timestamp 使用 wall clock。
- PR #19 的 60/300/900 helper、原子 peer miss 去重、单 peer success reset 可作为语义参考；来源 TrackingService 不整文件吸收。来源 challenge-window miss 结算缺少实际 dispatch/expected-peer snapshot 约束，global miss 也未使用原子去重，必须修正后才能实现。
- 本轮确认 Outbox eligibility 已在 integration branch 有独立策略类、测试和 TrackingService 调用点，基于完整 200-row snapshot、bulk target snapshot、eligibility 后最多 9 条；纠正旧状态“未集成”。本次未重新核验其完整 CI，因此后续只列为验收复核与缺口收尾，不预设重新实现。
- Peer 实施契约已明确：单一状态 owner；reservation 与 confirmed miss 分离；elapsedRealtime；60/300/900 秒封顶；仅对当前 Path/Listener 上实际 dispatch 且 challenge window 有效结束的 expected peer 记 miss；同 peer broadcast/directed 原子去重；认证 route 只 reset 单 peer；真实 path trust invalidation 才清空全体；保留唯一 Outbox wake timer。
- Peer 测试矩阵包括纯策略、真实 TrackingService challenge lifecycle、双 AVD 自然发现/恢复和 CI 确定性故障注入；OEM/Hotspot/STA+AP/VPN/多 Network 仍需真机专项。
- 本轮只读审计和文档记录；没有 runtime/test/workflow/schema/build 修改，没有 CI/AVD/真机验收声明，没有生产 runtime 修改，也未合并 PR #19。

**状态：** `PEER_AUDIT_COMPLETE / IMPLEMENTATION_CONTRACT_READY / PEER_RUNTIME_NOT_IMPLEMENTED / OUTBOX_POLICY_PRESENT_CI_RECHECK_PENDING / PRODUCTION_RUNTIME_UNCHANGED`。


### 3.115 跨工作线架构不变量与偏差纠偏门禁（2026-12-25）

- 将“即时可靠通信、项目感知、事件驱动、近零空闲能耗”确立为所有工作线共同遵守的架构不变量；不得以高频轮询换即时性，也不得以退避降低已恢复 Peer 的及时通信。
- 既有技术主记录仍为本文件 §3.67；本节不复制其完整资源效率清单，只把原则提升为跨工作线设计、实现、测试、集成和验收的强制门禁。
- 新批次/设计/吸收/集成/验收必须检查共享状态 owner、scheduler/timer、Peer/Path/Listener/Lease/Generation、ACK/Outbox 语义及跨工作线冲突。发现偏差先暂停受影响范围，标记 `NEEDS_RECONCILIATION`，以权威规则和实时事实完成最小纠偏，再恢复执行。
- 本批仅完善治理文档与接续模板；未修改 runtime、tests、workflow、schema、build/deployment，未改变工作线优先级或生产同步授权。

### 3.116 P19 实施与验收闭环（2026-12-25）

本节更新 §3.114 的历史状态；P19 顺序仍为 Peer Backoff → Hotspot Listener Fence → Outbox Eligibility Acceptance。专项证据见 `repair-reviews/P19_IMPLEMENTATION_AND_ACCEPTANCE_20261225.md`。

- `P19-PEER-BACKOFF`：已在 integration 主线实现并通过策略、真实 Service challenge lifecycle、双 AVD 与 CI 验收。confirmed miss 与 reservation 分离；60/300/900 秒封顶；elapsedRealtime；miss 只在当前 Path/Listener Lease 上真实 dispatch 且 challenge window 有效结束后结算；Peer/global 原子去重与恢复 reset 按既定边界执行；继续复用唯一 Outbox wake timer。Build APK #4626（run `51740000314`）与 E4 Gate 1 #132（run `51738828779`）成功。
- `P19-HOTSPOT-LISTENER-FENCE`：已在 integration 主线实现并通过完整验收。只接受 Android 当前报告为 active tether 的接口；完整 Path 快照与子网不重叠策略准入 wildcard ingress；`BROADCAST_INGRESS` 独立 Lease 仅接收来源受限的 `peer.hello`，回复必须使用同 Path/Generation 的 UNICAST Lease；角色独立撤销/重试，不增加 scheduler 或周期轮询。E4 Gate 1 #133（run `51742315143`）与 Build APK #4630（run `51744126132`，10/10 Jobs）成功。
- `P19-OUTBOX-ELIGIBILITY-ACCEPTANCE`：完成只读验收复核，无需重做 runtime。现有独立 policy 在完整 200-row Pending snapshot 与 bulk target snapshot 上先筛 eligibility，再应用每次最多 9 条的发送上限；空 recipient 仅在 global discovery scope eligible；ACKed/exhausted/terminal/frozen rows 不占用发送名额；目标 retry/probe deadline 仍由唯一 Service-owned Outbox wake timer 合并。TTL expiry 在 retry batch 前处理，既有终态手动清理入口保留。
- 本轮只在 integration branch 实施/验收 runtime；production runtime 未修改，PR #19 仍为 Draft/Open/Unmerged，未进行 merge 或部署。
- CI/AVD 证据不替代真实设备专项。ZTE/OEM、Hotspot/STA+AP、VPN、多网络与射频环境仍须在相应硬件验收阶段验证后，才可考虑生产 promotion。

**当前状态：** `P19_PEER_BACKOFF_ACCEPTED / P19_HOTSPOT_LISTENER_FENCE_ACCEPTED / P19_OUTBOX_ELIGIBILITY_ACCEPTED / PRODUCTION_RUNTIME_UNCHANGED / NO_PROMOTION`。


## 3.117 阶段一跨批次语义复核与六阶段验收顺序（2026-12-25）

专项报告：`docs/repair-reviews/STAGE1_CROSS_BATCH_AND_ACCEPTANCE_REVIEW_20261225.md`。

- **阶段一复核：** 四项跨批次语义审查针对 integration SHA `6866d54bf82490a9494e544d69c2b49ee6408b52`。A（目标准入/最终发送门/Path A→B）`REVIEW_B_PASSED_WITH_LIMITATIONS`；B（事件驱动 wake/retry/backoff）`REVIEW_B_PASSED_WITH_LIMITATIONS`；C（分片窗口/ACK continuation/final ACK）`REVIEW_PASSED`；D（FileLogger 单 writer/batch）`REVIEW_B_PASSED_WITH_LIMITATIONS`。总体 `REVIEW_B_PASSED_WITH_LIMITATIONS`，不代表生产同步或真机验收。
- **CI 证据：** Build #4630 / Run `51744126132`，integration SHA 精确匹配，10/10 Jobs success；包含双 AVD direct UDP topology smoke、Android E4 process/SQLite isolation 和长消息 Service integration test 执行证据。报告 ZIP 未完成 XML 解析，不宣称完整测试方法清单已核验。
- **#4029：** Test Escape Review 尚未关闭。原始日志、稳定复现、安装 APK SHA 和完整消息链仍缺；P0 证据门禁保持，不得以 CI 绿灯解除。
- **Rescue2：** ValueError 根因仍 UNKNOWN；真实原始 datagram/traceback/fragment index 关联及 known-bad red / corrected green 复现未完成，不修改 runtime。
- **CI/AVD 综合复核：** integration 固定 Wi-Fi/API30 与既有 Service/loopback 证据有效；VPN/mobile/Hotspot/STA+AP/活动网络切换/OEM/RF 不在本轮已证范围。
- **真机：** 尚未启动；等待 #4029、Rescue2 和综合验收门槛。
- **PR #19 下一批：** POSIX server2 shutdown/port release/SQLite integrity → Windows server2 native shutdown/Peer handshake/UDP socket release → Windows UDP Listener/ICMP reset/port isolation。POSIX 候选文件曾 404，须先确认真实 repo/ref/path。
- 本次生产权威更新仅涉及 Markdown；不修改 runtime/tests/workflows/schema/build，不合并 PR、不触发 CI、不安装/部署、不进行设备操作。

**当前顺序：** ①阶段一复核（完成）→ ②#4029 Test Escape Review（未关闭，P0 门禁）→ ③Rescue2 ValueError/真实分片复现（待完成）→ ④CI/双多 AVD 综合验收复核（进行中/矩阵未关闭）→ ⑤真机验收（未启动）→ ⑥PR #19 三项跨平台生命周期任务（待逐项审查）。


### 3.118 Python LAN P2P v2 Listener 生命周期与发送可靠性审计收口（2026-12-26）

专项主记录：[`PYTHON_LAN_P2P_LISTENER_RELIABILITY_AUDIT_20261226.md`](repair-reviews/PYTHON_LAN_P2P_LISTENER_RELIABILITY_AUDIT_20261226.md)；治理事件：[`GOV-2026-12-26-01`](GOVERNANCE_EVENTS/2026-12-26.md)。

- Python 三服务 Listener/Dispatcher/Recovery/Outbox/Challenge 源码审计和跨 Android Listener Instance/Generation/Lease 的设计收敛已完成；结论是 Python 只需窄的 Listener Publication/Send Context，不复制 Android Path/Peer 状态机。
- 关键静态风险：旧 Listener Socket 可能被 Recovery Worker/Dispatcher 任务继续持有；Challenge 丢失后的有限恢复触发不足；Context 在发送前明确拒绝与 Outbox attempt 预留之间缺少可证明的安全撤销语义；exhausted target cooldown 自动重开 epoch 的控制流需故障注入确认；Dispatcher 部分启动/意外退出/submit-close/关闭预算需专测。
- 报告包含 LS/CH/OB/DP 故障注入矩阵和建议 A–E 实施依赖。所有风险均按源码审计/待验证疑点记录；没有声称运行时复现或测试通过。
- **审计快照边界：** 技术审计针对候选 `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` 与历史 integration 基线 `69a035faad62d96dd06499d46d29d7de0b2d80d0`。文档写入前实时核对 production HEAD `0dd263c78d0b7436c7d27406816c230399da300b`、integration HEAD `b614d59faebb1f164233c53231313b9e6b38033d`；两分支 diverged。实施前必须重新比较当前代码，确认较新 integration 是否已实现/替代其中部分机制。
- **Stage-0 / WS-ARCH 门禁不变：** Stage-0 仍 `IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT`；WS-ARCH 仍 `PAUSED / 按门禁恢复`。本审计收口不等于 Stage-0 Exit、Framework Design Freeze 或 runtime implementation authorization。
- 本轮仅新增/更新 Markdown；未修改 runtime、tests、workflow、schema、build/deployment；未触发 CI/AVD/真机；未创建 PR、合并、安装 APK 或部署。

**状态：** `STATIC_AUDIT_DOCUMENTED / FAULT_INJECTION_NOT_RUN / CURRENT_HEAD_REAUDIT_REQUIRED / WS_ARCH_PAUSED / NO_IMPLEMENTATION_AUTHORIZATION`。
 

## 3.119 双分支文档职责、实时分叉与执行计划校准（2026-12-26）

权威分支快照：`docs/REPOSITORY_BRANCH_REGISTER_2026-12-26.md`。本节用于校准旧工作台账和跨分支文档归属。

- **文档职责：** `feature/lan-p2p-v2-only` 是全局治理、正式决策、权威路线图和生产晋级门禁的唯一来源；`integration/device-finder-mainline` 是 runtime/tests/workflows 的长期集成与验收证据主线。集成分支可以保留技术工作台账，但不能维护竞争性的全局治理总控/正式路线图。
- **文档校准前的代码基线：** production `c26ed6e99c8f7abab081ec2dd7af5529dd094881`；integration `b614d59faebb1f164233c53231313b9e6b38033d`。本次仅提交 Markdown，runtime/code baseline 未改变；恢复工作时仍须查询最新 refs。以 production 为 compare base、integration 为 head：merge base `6d48010604b84ab0e2e235f703e82c1efdaed69c`，integration ahead 603，production ahead 283，状态 diverged。该数字仅是 commit graph 关系，不是功能待吸收数量。
- **文档过期处理：** production 的 2026-12-24 分支登记快照显示 42 branches，现已由 2026-12-26 实时清点的 44 branches 替代；旧文件保留为历史。integration 的 `GOVERNANCE_MASTER.md` 与 `PROJECT_ROADMAP.md` 停留在 2026-12-19，已标记为历史副本，不再作为当前计划入口；integration `WORKSTREAM_REGISTER.md` 保留集成事实并增加最新校准段。
- **已完成成果防重复：** ZL-03 A/B/D 已按既有台账选择性处理，C 明确不吸收；ZL-04 B1–B4/B3.1-C 是集成起始基线；NSP-01/02、P19 Peer Backoff、Hotspot Listener Fence、Outbox Eligibility Acceptance、BATCH-AVD-01 和已有 AVD N1/N2/N4/N5/N6、N3 CI 11/11 证据不得重新立项。PR #19 的 173/173 文件 disposition 已完成，但整体吸收仍为 PARTIAL；只按 ledger 处理剩余差异。
- **当前执行顺序：** 阶段一四项跨批次审查已完成；下一优先级仍是 #4029 Test Escape Review（P0，证据未齐，不关闭门禁），随后 Rescue2 ValueError/真实分片原始 datagram 复现，再做 CI/双多 AVD 综合矩阵复核；满足前置条件后才启动真机验收；PR #19 POSIX/Windows 跨平台生命周期候选按既定顺序逐项审查。WS-ARCH Python Listener 保持 PAUSED。
- **工作线分离：** 分支谱系/吸收 ledger 负责“来源与语义去重”；integration WORKSTREAM_REGISTER 负责“集成实现与验收证据”；production WORKSTREAM_REGISTER/GOVERNANCE_MASTER/PROJECT_ROADMAP 负责“全局状态与决策”。不得把一个层面的状态自动提升到另一层。
- **授权边界：** 本次仅做文档治理校准，不修改 runtime/tests/workflows/schema/build，不合并 PR、不触发 CI、不安装 APK、不部署、不启动真机测试，也不删除/归档分支。

**状态：** `DOCUMENT_GOVERNANCE_CALIBRATED / BRANCH_INVENTORY_44 / TWO_MAINLINES_DIVERGED / P0_4029_NEXT / NO_RUNTIME_CHANGE`.


## 3.120 12/25–12/26 对话恢复与工作成果校准（2026-12-26）

本节以 `docs/PROJECT_RECONCILIATION_2026-12-26.md` 为本轮恢复后的综合状态入口；技术细节与精确证据仍以 integration 累计审计台账和专题报告为准。

- **已完成且不重复：** P19 Peer Backoff、Hotspot Listener Fence、Outbox Eligibility Acceptance；NSP-01/02；ZL-03 A/B/D 选择性处理、C 不吸收；ZL-04 B1–B4/B3.1-C；BATCH-AVD-01；PR #20 Rescue2 receive-continuity test-only merge（Run #4632 10/10）。
- **分支审计完成度：** 44/44 分支清点与谱系/初步处置登记完成；六组独有增量专题审计完成，另 PR #21 测试增量已审；不能声称所有分支独有增量均已审完。PR #19 173 路径 inventory 完成，但最新 integration 基线逐行 currentization 未完成。
- **#4029 P0：** 原始 ZTE 日志已经提供并多轮分析，不得再说日志缺失或要求重新上传。Android 发送侧重复预构建逃逸已确认；Rescue2 899-byte 拒绝中 8 次 authentication_failed、5 次未分类 ValueError；现场规模 red/green、安装 APK SHA、逐包认证关联仍未闭环，P0 保持开放。
- **Rescue2 PR：** PR #20 已合并；PR #21 仍 Open/Unmerged，10/10 checks 仅证明测试候选自身通过，不证明现场根因修复；未获明确批准不得合并。
- **Stage-0：** Cross-Platform 三服务组合 E2E 仍缺 proxy/shared DB/长分片/Rescue2 反向发送/三服务优雅关闭等场景；U28/U39 endpoint authority 是启用新 Recovery Worker 前置条件。WS-ARCH Listener 静态审计已入库但保持 PAUSED；Stage-0 未 Exit。
- **执行顺序：** #4029 Test Escape Review → Rescue2 同包认证对照/真实分片复现 → CI/双 AVD 矩阵补缺 → 阶段性真机 → PR #19 跨平台候选逐项收敛。不得跳过前置门槛。
- **过程纪律：** 一批完整修改、一次集中提交、必要 CI 跟踪到全部 Jobs 终态；不再用多次小提交触发工作流；不增加 TrackingService 复杂度，保持事件驱动/近零空闲能耗。

状态：`CONVERSATION_RECONCILED / P0_4029_OPEN / PR20_MERGED / PR21_TEST_ONLY_OPEN / BRANCH_AUDIT_PARTIAL / STAGE0_NOT_EXIT / WS_ARCH_PAUSED`。


## 3.121 分支谱系优先审计与小到大收敛（2026-12-26）

- 长期规则：分支审计先看 Git ancestry、merge-base、继承完整性和相邻谱系节点的独有增量；不默认对每个分支从零重复审查。
- 收敛顺序：默认从小型、独立、低耦合、可单独验证的增量开始，逐步推进到更完整、更大型、高集成度分支；依赖和风险优先于机械规模排序。
- 吸收原则：继承关系仅用于减少重复审计，不是质量证明或合并批准；逐项选择性吸收并记录 ABSORB/PARTIAL/SUPERSEDED/REJECT/DEFER/NO_DELTA/UNREVIEWED。
- 重要耗时分析、决策、否决理由、提交 SHA、测试/CI 终态和唯一接续点必须写入项目文档，不能只留在聊天记录。
- 专题规则：`docs/BRANCH_LINEAGE_FIRST_CONVERGENCE.md`；综合状态与接续点：`docs/PROJECT_RECONCILIATION_2026-12-26.md` §9；技术证据仍以 integration 累计审计台账为准。
- 下一步：复用已登记的 44 分支谱系，整理继承关系图、独有增量规模、依赖关系和小到大吸收顺序。此整理尚未完成；不重扫全部分支、不重做已完成专题。


## 3.122 当前执行计划与F50验收状态校准（2026-12-26）

本节覆盖此前总控中仍将 #4029 Test Escape Review 排在第一位的旧执行顺序。用户最新决定是：优先有序推进已审计分支的功能收敛与选择性吸收；#4029 不再作为当前首要工作，不得继续沿用旧队列阻塞主线收敛。

### F50 最新验收结论
- Integration 运行时代码基线：43938e777c6c56c414f623357f9ff163e307243c；Build Run 51901351299 completed/success，10/10 Jobs 成功。
- 双 AVD E4 Gate 1：Run 51905571090 completed/success，唯一 Job 160478760357 全部步骤成功；被测 Integration HEAD 9c36de33b75b7caafd31d68b324ea22406a79f4c。该提交为 netd route readiness 诊断增强，不改变 Android runtime 行为。
- Artifact 17895267391（e4-gate1-dual-avd-diagnostics，236845 bytes），SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f。
- 日志确认 Receiver ROLE_READY 时 held=true exactOwner=true；Sender held=false exactOwner=false 是非 Primary Listener 发送角色的预期状态。自然发现、2700 字符消息、接收进程重启后 8 个未完成分片恢复、Inbox 提交、Lease revoke 后 ACK 持久化均成功；N1 Wi-Fi loss/recovery 与 N2 callback burst 均成功。
- F50 状态：CI_VERIFIED / AVD_VERIFIED。不代表真机/OEM/Doze 验证，不代表生产同步或发布；仍需按阶段性设备验收计划补齐硬件环境证据。

### 当前短期执行顺序
1. **已完成：F50 文档关闭与证据索引**。Build 51901351299、E4 Gate 1 51905571090 和 artifact 17895267391 已写入总控、工作流登记、路线图及 Integration 专题台账；不重复执行已通过的 F50 测试。
2. 以当前 Integration HEAD 为基线，继续审查 P0 Primary Listener 的 F51、F46/F47/F07 依赖闭环；先完成差异 currentization、竞态矩阵与最小功能切片设计。未经对应切片明确授权，不修改 runtime。
3. 按 Git ancestry 和已完成专题审计结果，继续推进分支独有功能增量的选择性吸收；先处理依赖已满足、低耦合、可独立验收的切片，依赖和风险优先于机械的小到大排序。
4. F48 继续等待完整 PathPlan/Primary Admission 前置条件；不得以不完整计划或 pathless 状态启动 Listener。
5. F60/F61 保持独立 test-only 候选；F61 先补 G-M26，不与 Primary Listener runtime 批次捆绑。PR #21 未获独立批准不得吸收或合并。

### 长期执行方向
- 持续把 44 分支清单从“初步 disposition”推进到“独有增量审计完成、依赖已核实、逐项吸收/拒绝/延期有证据”；不重复审计已被后继分支完整继承的历史代码。
- 以 integration/device-finder-mainline 作为唯一日常集成主线，按 feature slice 吸收；不整分支合并，不 cherry-pick 大段历史，不覆盖整个 TrackingService。
- 继续完善双 AVD Gate 1/网络切换/回调突发/重启恢复能力；真实设备只用于 OEM、硬件、Doze、屏幕关闭、复杂无线和发布关键风险验收。
- Stage-0 继续保持 IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT；先补 U28/U39 endpoint authority 和三服务组合 E2E 缺口，再讨论架构解冻。WS-ARCH 保持 PAUSED。
- #4029、Rescue2 认证/ValueError 保留为独立问题线，按最新证据推进；不得弱化认证、改变分片尺寸或把旧优先级覆盖用户最新决策。

### 持续更新规则
每个批次开始、实现完成、CI/AVD/设备验收终态、阻塞变化和交接时，更新本总控、工作流登记、路线图及对应专题主记录/续接文档。每条记录必须绑定日期、分支、HEAD/代码 SHA、Run ID、结论、证据边界、剩余风险和唯一下一步。任何 HEAD 改变后重新核实 CI 绑定，不继承旧 SHA 的通过结论。


## 3.123 P0 Primary Listener F51/F46/F47/F07 currentization（2026-12-26）

本轮为只读差异 currentization，不修改 runtime/test/workflow，不构成实现或生产同步授权。

- 当前 Integration HEAD（本轮审查起点）：0e6ef033aebc4ecd0221542e947ae516830336de；TrackingService Blob：fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104。
- P0 候选分支 HEAD：6fec8eb5b8198e57c8f9e1939436fe4f9cd16648；TrackingService Blob：42b94d5f778d8e567b11dfa28399823b935f502e。
- 两分支 compare：merge-base 74cce04635644a6e783254684bf1a93cfd835304；P0 ahead 146 / behind 1382；比较范围 17 个路径。该谱系差异不能作为整分支吸收理由。
- F51：Integration finally 在 revokeLanChatListenerResource() 之后才读取 listenerInstance.isStopRequested()；revoke 会调用 requestStop()，因此真实 bind/receive failure 的 failureCount 可能被全部抑制。P0 在自身 cleanup 前快照 stopRequestedBeforeCleanup，再依据快照统计失败。
- F07：Integration 使用匿名 handler.postDelayed callback，没有可替换 Runnable identity；P0 增加 pendingLanChatListenerRetry、专用锁、旧回调 identity check、新 admission cancel 和 onDestroy cancel。
- F46/F47：Integration Thread.start() 失败清理后 rethrow；attachThread/startAllowed 失败时部分路径直接 return。P0 对代际已变化情况执行 event-driven handoff，对同代真实 Thread.start failure 记账并安排有界 retry。
- P0 静态契约测试 tests/test_ts_net_01_primary_listener_admission_contract.py（Blob a2eb86dd14a804d4c10d04a8084828d1810f3b4d）含 12 项检查，覆盖 F51 snapshot ordering、F07 callback identity、F46 Thread.start failure 和 F47 pre-start handoff。
- 当前/候选 LanChatListenerRetryBackoffTest Blob 相同（297960d6384461e740ea02f61456ca947aa1b1f6），仅覆盖 backoff 算法；尚未发现对 F51 failure wiring、stale Listener finally、F07 已出队 callback、F46/F47 注入故障的确定性 Java 运行时测试。
- F51 snapshot 仍需审查 stop intent 与 snapshot 之间的并发窗口；必须证明迟到旧 Listener 不污染 replacement failure budget。F07 需测试已出队旧 Runnable 在 cancel/replacement/destroy 后 no-op。F46/F47 需可控 Thread start/attach seam。
- P0 候选 MulticastLock release 仍是旧式无 owner 参数；Integration 已有 F50 exact owner release。适配时必须保留 Integration 当前 F50 锁 owner 语义，禁止复制旧 release 流程。
- 当前处置：REVIEWED / ADAPTATION_REQUIRED；先补动态测试和最小适配方案，runtime 实现仍需对应切片明确授权。详见 integration 专题文档 DEVICE_FINDER_F51_F46_F47_F07_CURRENTIZATION_20261226.md。

## Current milestone update — 2026-12-26: Primary Listener test-seam scaffold

The integration-only test-seam scaffold is CI and dual-AVD regression verified. Build Run `51908033563` passed 10/10 jobs on integration commit `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`; Android unit reports show 101 suites, 663 tests, 0 failures/errors/skips, including four passing `TrackingServiceListenerLifecycleSeamTest` cases. E4 Gate 1 Run `51907829261` passed on app source `d51e3c593473bb905b3ef4ccca82202ae269bbff`, with production receiver ROLE_READY, sender delivery/durable ACK, N1 Wi-Fi loss/recovery and N2 callback-burst phases passing. Independent dual-AVD UDP/long-message smoke and E4 process/SQLite isolation also passed.

This closes only the package-private exact-delegation seam scaffold. It does **not** close F51/F46/F47/F07: current tests do not exercise failure accounting, stale finalizer ownership, dequeued retry callback identity/cancellation, start-failure recovery, or pre-start generation handoff. Those remain open for behavior-level deterministic coverage and separately authorized runtime adaptation. Production branch remains unchanged; evidence is recorded in integration branch continuation/currentization documents.


## 4.2 Integration lifecycle closeout and next execution gate — 2026-12-26

The active technical execution line is `integration/device-finder-mainline`; this production branch remains the authoritative production baseline. The current Integration implementation has now closed F46/F47 and the coupled F51/F07 Primary Listener lifecycle batch. Final tested Integration code HEAD: `2ac6c09c207bef39ed3cccc89eebaa41d57e8455`.

Verification on that final code SHA:

- Build workflow Run #4656 (`51926678975`): 10/10 jobs success; 682 Android unit tests and 636 Python contract tests passed.
- Dual-AVD direct UDP echo passed on both independent API 30 guests.
- API 30 process/SQLite isolation tests passed.
- Standalone E4 Gate 1 Run #150 (`51926679044`) passed: production long-message delivery/durable ACK, N1 Wi-Fi loss/recovery, and N2 three-cycle Wi-Fi callback burst. Settled N2 cycles retained one Listener, one Lease, and one tracked Network while Network Generation/Path Revision advanced.
- F51 stop-snapshot and exact-owner failure accounting are covered by production-listener finalizer tests. F07 uses one replaceable callback on the existing Handler and cancels stale work on admission/publication/destroy.

This is Integration evidence only. No production runtime source was changed, no PR/merge or deployment occurred, and no APK was installed on a real device. The cold-start prompt is now v4.2 and distinguishes production authority from the Integration execution line.

**Next execution gate:** selective branch feature convergence. Refresh branch genealogy and Git ancestry first, audit only incremental differences, and absorb one dependency-closed feature slice at a time. Whole-branch merges and repeated inherited-code audits remain out of scope. The prior user priority correction remains in force: #4029/Rescue2 are later independent tracks; F60/F61 remain separate.


## 4.3 Integration F02 Primary Admission closeout and next convergence slice — 2026-12-26

The Integration execution line has closed F02 complete PathPlan / Primary Admission at tested HEAD `7714233479a1bffafa74f63fbaf60b3b2e076f89`. It adds a readiness state published only after a complete Path Lifecycle snapshot, including a complete empty set, and a pure admission policy enforced by both the trigger and direct Primary Listener start entry. Modern Android now requires a concrete validated planned primary and usable fingerprint; the pre-M compatibility exception remains limited to verified legacy Wi-Fi.

Verification: Build Run #4658 (`51930618638`) 10/10 jobs success; 689 Android unit tests and 639 Python tests pass; final-SHA dual-AVD direct UDP and API30 process/SQLite isolation pass. E4 Gate 1 #151 (`51930163000`) passed on the immediately preceding tree, with an identical production TrackingService Blob; it confirms production long-message delivery/durable ACK, N1 Wi-Fi loss/recovery and N2 three-cycle callback-burst stability. No production runtime source was changed, merged, deployed or installed.

The next bounded Integration slice is the optional AP ambiguity behavior in `LanTransferPathSet`: retain validated Android Network/STA paths when multiple optional unrepresented AP candidates are ambiguous, while still failing closed when no verified Android path exists. F48 absent-primary event wake follows only after that slice. Whole P0 branch merge remains prohibited.


## 4.4 Optional AP ambiguity preservation closed on Integration — 2026-12-26

The Integration line has also closed the narrow optional AP ambiguity slice at tested code SHA `096304116174fda58b6045943db47a84204f9926`. `LanTransferPathSet.select()` now discards multiple ambiguous unrepresented interface candidates when a validated Android Network/STA path already exists, preserving that known-good path. If no verified Android path exists, ambiguity remains fail-closed. Cellular/VPN-only inputs cannot create a LAN path.

Verification: Build #4659 (`51931712460`) 10/10 jobs success; 691 Android tests and 639 Python tests pass; final-SHA dual-AVD direct UDP, API30 process/SQLite isolation and E4 Gate 1 #152 (`51931712342`) pass. Gate 1 confirms production long-message delivery/durable ACK, N1 Wi-Fi loss/recovery and N2 three-cycle callback-burst stability with one Listener/Lease/Network after each settled cycle.

This is Integration-only work. No production runtime source, merge, deployment or installation occurred. The next Integration batch is F48 event-driven absent-primary wake, guarded by F02 complete-plan readiness and preserving F50/F51/F07 ownership.


## 4.5 F48 absent-primary event wake closed on Integration — 2026-12-26

The Integration line has closed F48 at tested tree SHA `9ae0754b390a6b61a4a3ffb1cbba482048b58d4c`. After complete PathPlan refresh, an unchanged STA Wi-Fi fingerprint, hotspot/tethering broadcast, or explicit user refresh can wake an absent Primary Listener when F02 readiness and a concrete planned primary exist. The helper reuses the existing trigger path; an already-listening primary remains a no-op.

F07 compatibility is preserved: a pending replaceable retry callback blocks event-triggered admission and retains its identity/deadline. The callback itself clears its identity before requesting the original handoff.

Verification: Build #4661 (`51933431803`) 10/10 jobs success; 694 Android unit tests and 642 Python tests pass; final-SHA dual-AVD direct UDP and API30 process/SQLite isolation pass. E4 Gate 1 #153 (`51932946073`) passed on the preceding tree with an identical production TrackingService Blob; it confirms durable long-message delivery/ACK, N1 Wi-Fi loss/recovery and N2 three-cycle callback-burst stability. No production runtime source was changed, merged, deployed or installed.

The next Integration slice is F49: remove only the unrelated HTTP/report failure path's `triggerRescueListener()` call while preserving report and remote-config retry. Do not change F48/F02/F07 behavior or merge the P0 branch wholesale.


## 4.6 F49 HTTP/report and LAN Listener decoupling — already satisfied on Integration (2026-12-26)

The Integration line already contains the intended F49 behavior: the sendReport() method contains no triggerRescueListener() call. HTTP/report failure accounting, fetchRemoteConfig(), scheduleNextReport() and the existing report retry remain. The P0 candidate has the same behavior, so no runtime change was required.

One 11-line Python source contract now protects the invariant. Build #4662 (51934535554) completed with 9 successful jobs and the Android Build job skipped by change detection because no Android source changed; Python 643 tests passed; dual-AVD direct UDP and API30 process/SQLite isolation passed. The identical Android runtime Blob passed Build #4661 (694 Android tests) and E4 Gate 1 #153.

The P0 Primary Listener selective-absorption set F49/F50/F51/F46/F47/F07/F48 has no remaining identified runtime delta. Next Integration candidate is F60 ZL03 Batch A Store race test-only; F61 PR #21 remains gated by G-M26 and separate approval. No production runtime merge, deployment or installation occurred.


## 4.7 Integration F60/F61/F62 convergence closeout — 2026-12-26

This is a governance/status update only. **Production runtime remains unchanged**; no Integration runtime code has been merged into `feature/lan-p2p-v2-only`, deployed, or installed on a real device.

- **F60 Store race coverage:** closed on Integration final tested SHA `1a05bd5acab04a2133bc43f5a2c20a8e1a883a37`, Build #4666 / Run `51939473037` success. The timestamp persistence assertion now checks that the stored attempt timestamp belongs to the current reservation. This was test-only; no Store runtime change.
- **F61 G-M26 negative-ingress evidence:** isolated gate passed on `test/f61-gm26-no-ack-inbox-20261226`, SHA `51cc84666e392b1f69bf3fdddff6941dfff93196`, Build #4668 / Run `51941245697`: 9 jobs success, one Android build job skipped by path-based detection. Python 643 tests, zero failures, one skip. A distinct invalid message ID produced no UDP response and no Inbox row; a subsequent valid fragment received fragment/final ACKs and was persisted/reassembled. **PR #21 remains OPEN/unmerged**; its own branch still lacks these explicit no-response/no-Inbox assertions, and separate explicit approval is required before any absorption.
- **F62 Peer×Path route admission / peer-wide marker CAS race:** selectively implemented on Integration final tested runtime SHA `e45bb4f71e8c75fd9eae148de718e7f8ce100f1f`; Build #4671 / Run `51943406705` completed 10/10 jobs success. Android 697 tests pass, Python 644 pass/1 skip, Debug/Release builds pass, API30 process/SQLite checks and dual-AVD direct UDP pass. E4 Gate 1 #155 attempt 2 also passed after an initial sender ACK Listener-instance publication failure; the rerun confirmed 2700-character message delivery, fragment-restart recovery, and ACK commit after lease revocation.
- F62 extracts only the narrow admission behavior from the B→C→D multipath lineage; the candidate branch was not merged. SQLite's one-row-per-peer compatibility marker now controls only peer-wide cache promotion. A still-current authenticated Peer×Path Registry binding can complete its challenge waiter after marker CAS loss; stale ingress or a retired path still blocks. Existing Outbox recipient snapshots and message ACK authority remain unchanged.

**Cost/energy boundary:** F62 Integration delta is four files, +212/-19 (TrackingService +42/-19, pure policy +18, Java tests +112, Python source contract +40). No new production thread, scheduler, timer, polling, scan, listener/socket, multicast-lock lifetime, or idle network activity. Test-only sockets/SQLite and CI emulator networking do not represent production idle energy. No idle-power measurement was made.

**Next gate:** continue ancestry-first candidate queue refresh and bounded selective absorption on Integration. Keep PR #21 isolated pending separate approval. Any Production runtime promotion remains a distinct, explicit gate with its own full evidence and approval.


## 4.8 Integration F63 Peer×Path outbound suppression closeout — 2026-12-26

Governance/status record only. **Production runtime remains unchanged**; no Integration runtime code was merged into `feature/lan-p2p-v2-only`, deployed, or installed on a real device.

- F63 final tested Integration SHA: `6ee1609e80f6442f99662c5cbf9f6e86df29ac71`. Build #4683 / Run `51949133173`: 10/10 jobs success; Android 703/703, Python 646 pass / 1 existing skip, Debug/Release build, API30 process/SQLite, and dual-AVD direct UDP smoke all passed. E4 Gate 1 #162 / Run `51949133215` also passed.
- The final F63 semantics suppress only the exact failed Peer×Path endpoint for outbound selection. Its authenticated Registry binding and Listener lease remain current for reverse ACK ingress. Primary/fallback selectors and the single-listener cached-endpoint send guard honor suppression; partial fragment sends retain route authority; a fresh authenticated peer.ack creates a new eligible route. Stale failure cannot suppress a replacement route.
- E4 Gate 1 evidence: natural discovery began with zero message recipients; one message-scoped recipient was admitted only after authenticated chat.ack and reached ACKed state. Two 2700-character messages committed to receiver Inbox; receiver restart recovered eight fragment ACKs and completed bitmap `111111111`; ACK after lease revoke committed while old Socket/Path were no longer current.
- F63 was selectively extracted from the B→C→D multipath candidate lineage; no branch-wide merge. Cost: 11 Integration files, +386/-13 (runtime +102/-9; tests/contracts +284/-4). No new product thread, scheduler, timer, polling, scan, listener/socket, multicast-lock lifetime or periodic network activity. No idle-power measurement was made.
- E4 Gate #160's first attempt was a test status-snapshot race; same-SHA attempt 2 passed. The final E4 wait condition now waits for the cache state it asserts. This is a test determinism improvement, not a relaxation of the assertion.

**Next gate:** continue ancestry-first, dependency-closed selective convergence on Integration. F61 G-M26/PR #21 remains isolated and unmerged pending separate explicit approval. Any Production runtime promotion remains a distinct decision with its own acceptance evidence and approval.


## 4.9 Integration F65 closeout and INIT-04 Core readiness audit — 2026-12-26

This is a Production authority status record only. It does not merge or promote Integration runtime.

- **Production authority HEAD:** `441f4edb8390b8ad83a3cf32fb1a35ec123c9e69`, unchanged.
- **Integration F65:** closed with evidence on exact tested code/test SHA `b7edfa6a009db60182589364add7c4ff00b05dfb`; Build #4698 / Run `51955451274`, 10/10 Jobs completed/success. Android 705 tests / 0 failures / 0 errors / 0 skipped; Debug and slim Release builds, API30 process/SQLite isolation and dual-AVD direct UDP smoke passed. E4 Gate 1 #167 / Run `51954664032` passed on final runtime SHA `c053fa7dd434ec3d75ff34ebe16e531e031db916`.
- **F65 semantics:** Core Service readiness and LAN Listener ingress readiness are separate. F65 adds persisted LAN Listener states and generation/owner-fenced READY/FAILED/DESTROYED publication. Cost: runtime 2 files +145/-0; tests 3 files +85/-2. No new timer, polling, scan, worker, socket, listener, WakeLock or MulticastLock lifetime. No idle-power measurement; no near-zero-energy measurement claim.
- **Integration currentization:** review baseline before the documentation closeout was `7b129f8ca311e28e46a8953ffdc0e227c866d0fe`; documentation-only audit closeout commit `50209af457d1a067091b8b0de60d6cded8f9d71e`. The eight commits after F65 tested SHA were documentation-only; no runtime/test/workflow change.
- **Production boundary:** no runtime/test/workflow code from F65 was merged into Production; no PR merge, deployment, APK installation, service restart or real-device/OEM test.
- **F66 authorization and status (2026-12-26):** user has explicitly approved the narrow INIT-04 Core startup readiness adaptation. Implementation is underway only on Integration-derived branch `fix/f66-core-startup-readiness-20261226`; PR #22 targets `integration/device-finder-mainline`, open/unmerged. Code/test checkpoint SHA `b65e0823d06025a1ca866a0769cd9f75849dce3d` is 10 commits ahead / 0 behind Integration base `50209af457d1a067091b8b0de60d6cded8f9d71e`. Delta is TrackingService +198/-3 and a new regression test +263; no protocol/schema/dependency/build/workflow changes.
- **F66 boundary:** Core READY remains separate from F65 LAN Listener READY; existing one-shot startup worker is reused; foreground promotion precedes preference access; process-wide lock serializes owner handoff and persisted writes; startup is limited to two attempts per Service instance, with the one retry triggered only by an existing selfHeal wake; concurrent selfHeal wakes coalesce. No second worker/scheduler/timer/polling/scan.
- **F66 validation:** not closed. Exact-head Build APK CI and E4 Gate 1 dual-AVD runs have not yet been observed. The current workflows require a whitelisted branch push or manual workflow_dispatch; available GitHub connection does not expose workflow_dispatch. See Integration PR #22 and the detailed F66 audit update. Do not claim CI/AVD verification or merge into Production.
- **Production boundary:** F66 remains isolated on its Integration-derived branch; Production runtime remains unchanged. No PR merge, deployment, APK installation, service restart or real-device/OEM test.

The Integration workstream and technical progress ledgers carry the detailed batch evidence; this Production entry records the authoritative cross-branch status and boundary.


## 4.10 44-branch convergence programme — planned, not yet executed (2026-12-27)

The user requested a persistent, interruption-safe completion plan for the 44-branch convergence work.

- **Programme ID:** `DF-44-CONVERGENCE-2026-12-27`.
- **Status:** `PLANNED / READY_TO_RESUME`; Pass A lineage refresh is documented as complete, while Pass B feature-level currentization and subsequent selective Integration batches remain open.
- **Canonical technical plan:** repository `shua00/rebackmyphone3`, branch `integration/device-finder-mainline`, file `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md`.
- **Integration progress pointer:** `integration/device-finder-mainline:docs/WORKSTREAM_REGISTER.md` §1311.
- **Production workstream pointer:** this branch's `docs/WORKSTREAM_REGISTER.md` §1311.
- **Execution order:** BC-01 RS/CH security; BC-02 PR #21 fragment positive-path test reconciliation; BC-03 P0 static contract mapping; BC-04 Fragment Build Observability; BC-05 PR #17 residual reconciliation; BC-06 U28 atomic Recovery Snapshot; BC-07 U39 and Python Recovery Worker lifecycle; BC-08 three-service E2E and graceful shutdown; BC-09 final 44-branch disposition and independent cold-start rehearsal. Cross-Platform work remains last among source-lineage integration work.
- **Identifier correction:** do not reuse F62/F63 for the Cross-Platform E2E or Python Recovery Worker: Integration's F62 and F63 are already closed Peer×Path feature slices. Use descriptive names pending unique ledger IDs.
- **Resume next step:** refresh live Production/Integration HEADs and relevant RS/CH source/current Blobs, then currentize F54/F56/F57/F55. No implementation is authorized by this plan alone.
- **Completion definition:** all live branches and meaningful unique feature deltas receive explicit branch-level and feature-level dispositions; approved Integration slices have terminal CI evidence; no unexplained unique delta remains. This does not mean all branches are merged or all candidate features absorbed.
- **Authorization:** Integration remains the only absorption line. This plan does not authorize runtime/test/workflow/schema/build changes, PR merge/closure, Production promotion, branch deletion, deployment, APK installation, service restart or device operation. Production promotion remains separately authorized.
- **Evidence discipline:** historical SHA/PR/CI snapshots are not current facts. Every resume refreshes live refs, Blob SHAs, PR base/head and all relevant CI job conclusions before action. No near-zero-energy claim without measurement or defensible proxies.

This is a documentation/status entry only. Production runtime remains unchanged.


## 4.11 Post-absorption audit and field issue recheck (BC-10) — 2026-12-27

Branch convergence and issue remediation are separate acceptance dimensions.

- **Concurrent closure during BC-01–BC-09:** every batch must cross-map its changed/absorbed feature slices to relevant U-01–U-38 / AUDIT-001–004 and PHONE-ISSUE-0001/#4029 / LT-01–LT-24 / field findings. If exact current Integration code, tests, exact-SHA CI and the required evidence tier prove an issue resolved, record and close that issue in the same batch; do not wait for BC-10. Keep any OEM/physical-device verification layer open until separately authorized device evidence exists.
- **Residual BC-10 after BC-09:** perform a comprehensive issue-by-issue reconciliation of all third-party audit and field/real-device findings not already closed with evidence, confirming that no source IDs or original evidence were lost during convergence. This includes U-01–U-38 / AUDIT-001–004 and PHONE-ISSUE-0001/#4029, LT-01–LT-24, ZTE long-message/Rescue2 ValueError, E4/E5 and relevant ZTE/Note8/Redmi feedback.
- Canonical details: Integration `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md` §8. The Integration continuation and register contain resume pointers.
- Preserve original audit/field evidence and IDs. PAUSE-007 material integrity/provenance remains binding. Do not assume all U items are confirmed defects or all are open; do not lose findings when a source branch is absorbed/superseded.
- Every issue must be re-evaluated against the resulting current Integration commit/Blobs, with tests/CI and physical-device evidence distinguished. CI/AVD does not prove OEM/physical-device closure. Physical device tests require explicit authorization.
- Absorption, supersession, CI green or inability to reproduce does not automatically mean fixed. Unknown root cause remains UNKNOWN; unverified device issue remains NOT_DEVICE_VERIFIED or deferred with a gate.
- Milestones are distinct: `BRANCH_CONVERGENCE_COMPLETE`, `AUDIT_RECHECK_COMPLETE`, `FIELD_ISSUE_CLOSURE_COMPLETE`, and `DEVICE_VERIFICATION_COMPLETE`. Do not report the latter milestones as complete merely because BC-09 is closed.
- BC-10 follows BC-09 under the current branch-convergence-first priority, unless the user explicitly reprioritizes a P0 safety/reliability issue. Existing WS-AUDIT and WS-FIELD obligations remain visible while queued.
- This governance entry and the canonical plan do not authorize implementation, Production promotion, deployment or real-device operations.


## 4.12 LAN-P2P G0/G1 有限范围整体架构审计（2026-12-27）

- **Decision:** DEC-20261227-001；**Audit:** ARCH-G0G1-20261227-01；**Governance event:** GOV-2026-12-27-01。
- **Status:** G0/G1 static review complete; dynamic validation pending. This is a bounded LAN-P2P architecture review, not a full application audit and not Stage-0 Exit or Framework Design Freeze.
- **Canonical technical record:** docs/repair-reviews/DEVICE_FINDER_LAN_P2P_G0_G1_ARCHITECTURE_AUDIT_20261227.md.
- **Existing architecture sources remain authoritative:** UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md; TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md; LAN_P2P_RELIABLE_DELIVERY_DESIGN.md; LAN_P2P_ARCHITECTURE_DECISIONS.md; Integration BC-06 design baseline.
- **Decision:** retain current Path/Listener/Peer×Path Route/Outbox/ACK/Transfer boundaries and LAN-P2P v2 wire semantics. No parallel global manager/EventBus and no whole TrackingService rewrite.
- **Blocking architecture gaps:** Android exact RouteBinding must be checked inside the existing Path Gate and all route authorization mutations must share that gate; Python fixed-target unicast must consume a current route token and path-bound send, and ACK ingress must not overwrite local successful-send provenance.
- **Resource observations:** Python path metadata currently re-enumerates local interfaces on each received datagram (active-burst cost); server2/rescue2/chat recovery workers use Event.wait(1.0) (idle wakeup cost, tracked separately by BC-07B). No battery/CPU measurement; no near-zero-energy claim.
- **TrackingService direction:** retain Service lifecycle and composition-root duties; after BC-06F, extract only stable Path/Listener, Peer control and Chat delivery coordination seams. File Transfer remains separate.
- **BC-06 note:** the schema slice remains open. Reconcile Gate/route-token contracts and the bounded 8-fragment transaction/ACK-blocking tradeoff before continuing BC-06C/D implementation.
- **No execution side effects:** this review changed no runtime code, tests, workflow, schema, PR status, Production promotion, deployment, APK, service or device state. No tests or CI were run as part of the audit.
- **Authorization boundary:** this documentation record does not authorize Production runtime promotion, PR merge/closure, deployment, APK installation, service restart or physical-device operation.

## 4.13 BC-06 cross-module contract calibration（2026-12-27）

- Decision: DEC-20261227-001；Governance event: GOV-2026-12-27-02；Audit: ARCH-G0G1-20261227-01。
- Android exact Peer×Path RouteBinding validation and route authorization mutations must share the existing Path Gate; Registry reads become side-effect-free.
- Python fixed-target sends in all three services must consume the existing route token and local Path metadata; no endpoint-only or fallback_addr authorization. Existing target token columns are reused.
- ACK ingress provenance is distinct from successful local send provenance. Initial broadcast ACK admission remains bounded and cannot authorize unicast.
- Keep the approved bounded maximum-eight-fragment SQLite authorization flight; measure lock/ACK latency before any transaction-boundary revision.
- BC-06C schema tests still need NOT NULL/index/migration rollback/cache/business-data preservation coverage. BC-06C remains OPEN; Run #4749 failure evidence unchanged.
- No runtime implementation, CI, device action or Production promotion is authorized by this documentation event.


## 4.14 Run #4749 failure baseline triage（2026-12-27）

- Governance event GOV-2026-12-27-03; canonical details in the G0/G1 audit §12 and BC-06 design §14.
- Run #4749 all jobs terminal but overall failed: 10 SUCCESS, Python FAILURE, APK build SKIPPED; Python 673 tests / 23 failures / 15 errors / 1 skipped.
- Triage distinguishes stale tests/fixtures from a real retry-provenance defect: due-query must use last_attempt_endpoint, not ACK-overwritten last_endpoint. Loopback ACK tests must inject a test-only Path; production loopback remains excluded.
- Next action is one consolidated Integration-only schema/test-fixture repair and exact-SHA rerun. No Production runtime or device action.


## 4.15 BC-06C Integration closeout and promotion boundary（2026-12-27）

- Governance event: GOV-2026-12-27-04; canonical technical evidence is in the G0/G1 audit §13 and Integration Peer×Path recovery architecture §15.
- Integration code SHA 605b678505c031409d24fd06636c66c278ad7f26; Actions Run #4756 / ID 52054207601 completed successfully with all 12 jobs terminal (11 SUCCESS, APK build SKIPPED by change detection). Python 680 tests / 1 skipped / passed; Windows/Ubuntu simulators, Windows socket binding, Rescue2 reference models, RS/CH packages, Android E4 process/SQLite isolation, and dual-AVD direct UDP smoke passed.
- BC-06C closes on Integration only. Runtime corrections cover interface-snapshot Path metadata and active outbox dispatch eligibility; schema rollback and route-version lifecycle have regression evidence.
- Energy/resource review: no new thread, timer, poll, scan, socket, multicast lock or background worker; extra SQLite eligibility work is limited to dispatch calls and was not benchmarked. No near-zero-energy measurement claim.
- Production runtime remains at efc1d93ea0cb409276efcf5757c15ccf315dd304; PR #17/#19 remain Draft/Open/Unmerged. No merge, deployment, device operation, or Production runtime change is authorized by this event.
- Next dependent work is BC-06D RecoverySnapshot/CAS/final path-bound dispatch and requires separate explicit authorization.


## 4.17 BC-06D design audit and approved ACK evidence policy（2026-12-27）

- Governance event GOV-2026-12-27-05 (updated by user decision); canonical contract and race matrix: Integration Peer×Path recovery architecture §§13.3, 16.
- At the pre-implementation Integration baseline audited for this report, the confirmed gaps were: no immutable coherent RecoverySnapshot; service wrappers discarded Path tokens and could use fallback_addr; no final Route/target CAS; fixed-target send used sendto(); Path token columns were unused; fragment flight lacked one max-eight BEGIN IMMEDIATE authorization transaction; ACK validation/persistence were split and lacked ingress-Path-bound evidence; discovery broadcast was endpoint-only.
- Corrected provenance: fragment ACK processing writes last_ack_at/last_endpoint, not last_sent_endpoint; successful-send persistence writes endpoint-only last_sent_endpoint.
- **User decision: APPROVED latest-successful-egress single-slot binding.** Do not add an egress history ledger/table. Known-target ACK must match authenticated sender endpoint and OS-derived ingress Path fingerprint to the latest successful-egress slot. If a later successful send on Path B overwrites Path A, a late A ACK is rejected; outstanding fragments may be benignly retransmitted over a fresh current route. Failed sends do not overwrite the prior successful slot. ACK-ingress, attempt and successful-egress provenance remain separate.
- Frozen implementation contract: side-effect-free coherent immutable target snapshot; final BEGIN IMMEDIATE exact Route/Path/lease/Outbox/target/backoff/latest-bitmap CAS; existing socket send lock acquired before DB writer transaction; one retry charge per maximum-eight flight; all fixed-target egress through send_datagram_on_path() with no sendto/endpoint fallback; ACK validation and persistence in one ingress-Path-bound transaction; explicit-interface discovery broadcast also Path-bound but separate from Peer Route authorization.
- Resource boundary: no new worker/timer/polling/interface scan/socket/listener/multicast lock/background cleanup. Measure SQLite writer hold, ACK wait and Route-update wait on Windows/Linux; no near-zero-energy claim without measurement.
- Status: **BC-06D runtime implemented and CI-verified on Integration only** (tested head `ee304613713c42d6e55be67a2cb1104f21b3dde9`, Run #4765 / ID `52060577896`, overall success). Production runtime remains unchanged and unpromoted; no PR merge, deployment, APK installation or device operation occurred.
- Python 686 passed / 1 skipped; Windows + Ubuntu BC-06D SQLite contention tests passed. Android E4 process/SQLite isolation and dual-AVD direct UDP smoke passed; APK build skipped by change detection.
- Lock-test measurements (writer-hold proxy / ACK wait / Route-update wait, ms): Linux 163.49 / 344.65 / 254.67; Windows 176.30 / 252.81 / 292.56. Synthetic bounded-flight contention only; no idle/battery energy measurement or near-zero-energy claim.
- Next dependent slice: BC-06E Android final RouteBinding Gate, requiring separate audit/authorization; BC-06F remains open.


## 4.18 BC-06E Android final RouteBinding Gate source audit（2026-12-27）

- Canonical audit: Integration Peer×Path recovery architecture §16.7; baseline Integration HEAD `3f9ca7dc75e7fdcb297ae166c846c77eaf22207b`.
- Confirmed: Android final sender currently checks Path/Listener Lease but does not carry/validate the exact target RouteBinding inside Path Gate. The pre-send target check is outside that gate and does not compare intended peer/endpoint or suppression; final binding validation omits lease expiry.
- Route publication (`recordVerifiedPeer`) and dispatch suppression (`recordDispatchFailure`) are outside Path Write Gate. Registry read lookups also prune stale routes during reads. A cached endpoint-only candidate can reach fixed-target send without the exact captured binding.
- Required correction: exact binding + peer + packet destination + listener/socket/generation/PathVersion/Owner + outbound eligibility + unexpired Lease immediately before send under existing Path Read Gate; publish/suppress under corresponding Path Write Gate; ordinary reads side-effect-free; no-binding endpoint challenge-only.
- Preserve target ACK gate and ACK ingress receipt. Lock order: target ACK gate → Path Gate → Registry monitor; route mutation: Path Gate → Registry monitor. No SQLite/network/encoding/logging-heavy work inside Path Gate.
- Attempt reservation note: current Android `markAttempt()` occurs before final Path-Gate admission. A route update can win after reservation and leave an attempt charged without a datagram. Do not put SQLite under Path Gate; any compensation is a separate design decision.
- Resource boundary: reuse existing gates and Registry; no new worker, timer, polling, scan, socket, listener, multicast/wake lock. No idle-energy measurement or near-zero-energy claim.
- **Status:** audit only; BC-06E runtime implementation requires separate explicit authorization. Production runtime remains unchanged; PR #17/#19 remain Draft/Open/Unmerged; BC-06F remains open.


## 4.19 BC-06E Android final RouteBinding Gate — Integration runtime closeout（2026-12-27）

- Canonical technical closeout: Integration `docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md` §16.8 and Integration `docs/WORKSTREAM_REGISTER.md` §1319. Governance event: GOV-2026-12-27-09.
- **Status:** BC-06E implemented and verified on `integration/device-finder-mainline` only. Tested code/test SHA `b3657f7985cd400f86cf42558e3f63f43cc8514f`; Integration documentation closeout commit `ee80083a39da29939f4651f59cb5d85e2eb4cfbd`.
- **Exact-head CI:** Run #52079858428 completed success, all 14 jobs successful. Android 104 suites / 718 tests / 0 failures / 0 errors / 0 skips; Python 686 passed / 1 skipped; Debug and slim Release builds, Windows socket binding, Windows/Linux three-node simulators, Rescue2 reference models, RS/CH minimal packages, BC-06D concurrency, Android E4 process/SQLite isolation and dual-AVD direct UDP topology passed.
- **Independent E4 Gate 1:** Run #52066769081 / Job `160992079869` success on parent SHA `2fb65ff9ca12694bc24237a64ea8b87485c1a8fd`. Final tested SHA differs only by the test-only RouteBinding barrier file, excluded by the Gate 1 workflow path filter; production Android source blobs are identical. The Gate 1 logs confirm authenticated discovery admission, two 2700-character deliveries with full ACK bitmap, fragment-restart recovery, Inbox commits, Wi-Fi loss/recovery and callback-burst phases. This is runtime-source-equivalent evidence, not exact full-commit Gate 1.
- **Implementation:** fixed-target sends now carry the exact captured RouteBinding/peer/endpoint into final sender validation inside existing Path Read Gate. Validation includes current route identity, endpoint, Listener/socket/generation/PathVersion/Owner, outbound suppression and unexpired Lease. Route publication/suppression is serialized under Path Write Gate; Registry candidate reads are side-effect-free; endpoint-only persisted candidates are challenge-only. Existing target ACK gate and ACK ingress receipt remain separate.
- **Race evidence:** same-Listener Route A→B replacement, update-wins and dispatch-wins barriers, exact binding metadata mismatch, expiry/suppression, no-send stale binding, real TrackingService Path-A→fresh Path-B, fragment continuation/completion probe, and ACK receipt after Listener retirement all have regression coverage.
- **Conservative attempt accounting:** `markAttempt()` remains before final Path-Gate admission; a stale route rejection may leave an attempt charged without sending. SQLite remains outside Path Gate; no compensating rollback was introduced.
- **Resource/energy:** no new production worker/thread/timer/polling/scan/socket/Listener/multicast or wake lock. No idle/battery energy measurement or near-zero-energy claim.
- **Production boundary:** Production runtime remains unchanged. Production blobs remain `TrackingService.java` `b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03`, `LanChatPathDatagramSender.java` `8ad34ea00bd2816c2b483f417d0aed2d3b88c125`, and `LanChatPathRegistry.java` `8b39a146f8e716daf65d0489be332a3a5fa27b99`; Integration blobs are different. PR #17/#19 remain Draft/Open/Unmerged. No merge/closure, deployment, APK installation, physical-device operation or Armbian smoke occurred.
- **Next dependency:** BC-06F cross-platform race/closeout and audit/field cross-map. U28 remains OPEN until BC-06F plus required closeout evidence.


## 4.20 BC-06F cross-platform race/protocol evidence and U28 closeout boundary（2026-12-27）

- Governance event: GOV-2026-12-27-10. Canonical Integration technical closeout: `docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md` §16.9; Integration Workstream Register §1320.
- **Exact tested Integration HEAD:** `0eb79f960a584c5a3b7b9048c848d745f92f14e0`; Build Run #52087552403 completed **14/14 jobs SUCCESS**.
- Android: 105 suites / 720 tests / 0 failures / 0 errors / 0 skips; Python: 688 passed / 1 skipped on Ubuntu. Windows/Linux selected simulator (57 tests each) and BC-06D contention suite (2 tests each), Rescue2 reference model, RS/CH packages and Windows socket binding passed. Debug/slim Release builds succeeded.
- Exact-HEAD dual-AVD direct UDP topology smoke passed; sender echo was received on attempt 1, receiver echoed and consumed DONE, both instrumentation roles returned OK. Diagnostics artifact 17967900268. Separate E4 Gate 1 Run #52085010794 passed on parent SHA cd9650f1; only later delta is the ADB-timeout-only build workflow wrapper, so Gate 1 is source-equivalent rather than exact full-HEAD evidence.
- CI hang correction: commit 0eb79f96 changes only `.github/workflows/build.yml`; all ADB commands in the dual-AVD smoke have bounded timeouts. No Android/Python production runtime change in this correction.
- Cross-language vectors: shared six-type v2 fixture and Python/Robolectric Android tests pass exact wire/HMAC comparisons; v1-tagged chat and legacy plaintext fail closed in the v2-only decoder. Java code-point key ordering and slash escaping corrections are in Integration. Android vector execution is Robolectric, not ART API30/API35.
- **U28:** closed on Integration at the code/CI authorization layer: stale due-peer candidates cannot authorize sends; immutable per-target RecoverySnapshot and final Route/Path/Lease/Outbox/target CAS are required. BC-07B worker lifecycle, U39 ingress observation ordering and U08 Peer-type semantics remain separate.
- **U01:** partially fixed, not closed. Actual ART API30/API35↔Python vectors and quote/backslash/control/malformed-UTF8/duplicate-key edge coverage remain open. **U30:** six packet-type candidate vectors are now adopted as a shared fixture, with ART validation still under U01.
- Field cross-map: prior ZTE→Rescue2 final-ACK gap remains unverified; this Integration CI/AVD run does not prove a post-change field delivery. OEM STA/AP/VPN/roaming/power-management and battery/idle-energy evidence remain outstanding.
- **Promotion boundary:** Production branch HEAD at documentation update is `361df698859c005b4927bed0c9fc01792c090ef0`; no Production runtime blob changed. PR #17/#19 remain Draft/Open/Unmerged. No merge/closure, deployment, APK installation, server restart, Armbian or physical-device operation.
- **Disposition:** BC-06F COMPLETE on Integration; U28 CLOSED on Integration code/CI layer; U01 remains PARTIALLY_FIXED / ART_VALIDATION_OPEN; field issues remain separate and unresolved. No near-zero-energy claim.
### 3.68 BC-06 Peer×Path 架构契约全局同步（2026-12-27）

- BC-06A–F 将 Peer Identity、Path Identity、Endpoint、Listener/Socket、RouteBinding、RecoverySnapshot、final authorization 与 ACK provenance 的边界具体化；不推翻统一网络感知总体架构，不建立第二套路由管理体系。
- 唯一专题契约：docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md；统一网络感知主文档负责总体分层，TrackingService ownership 专题负责 Service 职责，专题契约负责 Peer×Path 与恢复授权细节。
- BC-06A–F COMPLETE on Integration（BC-06F SHA 0eb79f960a584c5a3b7b9048c848d745f92f14e0，Run #52087552403 14/14 SUCCESS）；Production runtime 未同步；PR #17/#19 仍 Draft/Open/Unmerged。CI/AVD 不等于 OEM 真机、现场安装或交付验收。
- U01 ART API30/API35 Run #52090413360 FAILURE，继续 OPEN；STA/AP/VPN/漫游/OEM 与三设备互通待真机验证；ZTE→Rescue2 final ACK UNVERIFIED；idle CPU/wakeup/battery 和 ingress burst CPU 未测量。
- TrackingService 是生命周期/编排入口，不得成为第二套 Peer×Path route authority；未来只按已审计 seam 渐进提取，不一次性全类拆分。
- 本批仅权威 Markdown；不修改 runtime/tests/workflow/schema/build，不合并 PR、不部署、不安装 APK、不操作服务或真机。


### 3.69 Integration AVD 验收平台资产与路线图索引（2026-12-27）

- **Integration 主记录：** [DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md](https://github.com/shua00/rebackmyphone3/blob/integration/device-finder-mainline/docs/repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md)；资产 ID `AVD-PLATFORM-001`。
- **状态：** Integration 已完成既有 E4/U01 AVD 资产盘点和平台化设计；实现仍为 `IMPLEMENTATION_NOT_STARTED`。本 Production 文档只作治理索引，不代表 Production 已同步 AVD 测试/workflow。
- **资产范围：** 双 AVD G0 UDP 拓扑、G1 TrackingService 投递、N1/N2 网络变化、进程/SQLite隔离、U01 ART向量、Debug harness 与 bounded ADB/诊断经验。
- **关键证据边界：** G1 当前配置含 `skipRouteBinding`，不能证明完整 Peer discovery/authentication/Peer×Path route authorization；U01 ART Run #52090413360 FAILED/OPEN；OEM/真实无线/功耗仍未验证。
- **演进：** Phase A 资产基线已完成；Phase B 复用边界审计 → Phase C 可选择场景 → Phase D 共享 harness 抽取 → Phase E G1/G2链路/恢复覆盖 → Phase F ART/API矩阵。
- **授权边界：** 仅 Integration/Production 文档同步；未改 Production runtime、测试代码、workflow、build/schema；无CI运行、PR merge、部署、APK安装、服务重启或真机操作。


### 3.70 Integration AVD Phase B 复用边界审计索引（2026-12-27）

- **Integration 主记录：** [DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md §12](https://github.com/shua00/rebackmyphone3/blob/integration/device-finder-mainline/docs/repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md#12-phase-b-%E7%8E%B0%E6%9C%89%E8%B5%84%E4%BA%A7%E5%A4%8D%E7%94%A8%E8%BE%B9%E7%95%8C%E5%AE%A1%E8%AE%A1-2026-12-27)。
- **状态：** Integration 已完成 E4/U01 workflow、Instrumentation、Debug harness/services 的静态复用边界审计；Phase C 可选择场景实现尚未开始。Production 未同步测试代码或 workflow。
- **关键判断：** 场景入口已有 G0/G1/N1/N2/U01/process isolation；Host orchestration 尚未模块化。E4 单 job 无 profile；U01 独立 API30/35 单 AVD matrix，不应合并拓扑。E4/U01 path filters 存在 androidTest 重叠触发风险。
- **演进：** Phase C 先做受控 Scenario ID/Profile、依赖展开、手动选择和 path-trigger 映射；Push/PR 默认完整 required gate 不变。只有出现第二个真实双 AVD workflow 消费者后才抽通用 action。
- **授权边界：** 仅文档审计和治理索引；无 runtime/test/workflow/build/schema 修改、无CI运行、无PR merge、无部署/安装/服务重启/真机操作。

### 3.71 Integration AVD Phase C 场景选择实现索引（2026-12-27）

- **Integration 主记录：** [DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md §13](https://github.com/shua00/rebackmyphone3/blob/integration/device-finder-mainline/docs/repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md#13-phase-c-%E5%8F%97%E6%8E%A7%E5%9C%BA%E6%99%AF%E9%80%89%E6%8B%A9%E4%B8%8E%E8%A7%A6%E5%8F%91%E6%98%A0%E5%B0%84%E5%AE%9E%E6%96%BD-2026-12-27)；资产 AVD-PLATFORM-001。
- **状态：** Integration 已实施 E4 手动 profile（smoke/delivery/network/full）、U01 手动 API 选择（api30/api35/both）、Push/PR full 门禁和 path-trigger 收敛；当前 CI_PENDING，尚不登记 Phase C 验收完成。
- **关键边界：** E4 G1 仍含 skipRouteBinding；network profile 不证明 OEM 多接口/STA+AP/VPN/漫游或真实无线；process isolation 仍是独立单 Guest 证据。
- **Production 隔离：** 本次只索引 Integration workflow 与治理文档；Production runtime、测试代码、workflow、build/schema 均未同步或修改。
- **授权边界：** 不含 PR merge、部署、APK 安装、服务重启、Armbian 或真机操作。

## 3.72 L3-B01 独立架构审计报告归档与后续边界（2026-12-30）

- **治理事件：** GOV-2026-12-30-01。L3-B01 审查阶段标记为 `REVIEW_PHASE_CLOSED_WITH_LIMITATIONS`；此状态只表示本轮有界审查、证据分级和报告归档完成，不表示已知问题修复、全仓形式化审计或设备验收完成。
- **审计基线：** Integration 源码快照 `760615d1740aa4e4aa2b47c68bb42bc2ed28789b`。所有结论均受最终报告中记录的源码范围和证据边界约束；不得自动外推到后续 Integration HEAD 或生产运行时代码。
- **唯一详细报告：** 独立审计仓库 `shua00/device-finder-audit-evidence` 的 `main`： [L3-B01-FINAL-CLOSEOUT-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/L3-B01-FINAL-CLOSEOUT-20261230.md)。其 Manifest、报告台账和 README 已同步。生产总控仅保留本摘要和证据指针。
- **架构状态：** 主要 Chat Listener 与 Transfer 资源刷新路径共享 `LanPathSet/Lifecycle`；旧 `LanTransferPathSelector` → `currentLanNetworkPath()` 链在审查的 app Java/Kotlin 生产源码范围内未发现活跃调用，`LanTransferPathSet` 未发现活跃生产消费者；`selectWifiLanNetwork()` 仍有 Fingerprint/兼容用途。该结论不是跨语言、反射或全仓绝对无引用证明。
- **已证实问题 R1：** ACK Receipt 声明的权限为消息级 ACK 持久化，但迟到且已准入的 ACK 还可能清理 Peer 级 probe/backoff/reservation 状态。未证明旧 Lease/RouteBinding 被复活，也未证明发生错误路径投递。R1 OPEN，需独立修复/测试批次。
- **未证实竞态 R2：** Fingerprint Guard 与 Snapshot/Path Plan 发布存在不同观察入口；直接交错测试缺失。竞态风险保留，但不定性为已发生错误发送/接收；R2 OPEN。
- **资源效率 R3：** Transfer Discovery 活动期间每 15 秒 Beacon，接收 Socket 使用 1 秒 timeout，存在周期网络活动和接收线程唤醒。未测 CPU/wakeup/battery/idle power，不得宣称 near-zero energy；R3 OPEN。
- **设备验收 R4：** STA/AP、VPN、漫游、AP-only、多接口与真实 Path A→B 的 OEM/物理网络闭环未完成；R4 OPEN。结构测试、loopback 或 AVD 证据不得替代真机证据。
- **九场景矩阵：** 详见最终报告 §4；各场景分别标记结构测试、集成/loopback 证据和真实设备缺口，不合并成一个笼统“通过”。
- **执行与授权边界：** 本批仅只读审计及 Markdown 文档归档。生产 runtime、测试、workflow、schema、build 均未改；未触发 CI、未合并 PR、未部署、未安装 APK、未重启服务或操作设备。生产运行时代码冻结状态不变。
- **后续顺序：** L3-B01 报告已归档；按此前约定下一工作线为 Code-Cost closeout。它仍是独立审计任务，不因本条而授权删除代码、修改 runtime 或推进生产同步。


## 3.73 Code-Cost closeout — LAN Path 与 Transfer 兼容层（2026-12-30）

- **治理事件：** GOV-2026-12-30-02。**状态：** `BOUNDED_REVIEW_CLOSED_NO_CODE_CHANGE`。本轮是只读成本审计，不是代码清理批次。
- **审计基线：** Integration HEAD `760615d1740aa4e4aa2b47c68bb42bc2ed28789b`；与 L3-B01 同一源码快照。结论不自动代表后续 Integration HEAD 或生产 runtime。
- **详细报告：** 独立审计仓库 `main`：[CODE-COST-01-CLOSEOUT-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/CODE-COST-01-CLOSEOUT-20261230.md)。审计 README、Manifest、报告台账已同步。
- **保留核心边界：** `LanPathReconcileSnapshot`、`LanPathSet`、`LanPathValidator`、`LanPathIdentity`、`LanPathVersion`、`LanPathGenerationRegistry`、`LanPathLifecycle`、`LanPathResourceOwner` 职责不同，不因类数较多而合并。Snapshot 是观测边界；PathSet 是候选归一化；Lifecycle/Generation 是路径代际权威；Owner 是资源级撤销。
- **清理候选 A：** 旧 `currentLanNetworkPath()` → `selectLanTransferPath()` → `LanTransferPathSelector` 链在审查的 app Java/Kotlin 生产范围内没有活跃入口。其私有辅助 `computeLanBroadcastAddress()`、`enumerateUnrepresentedLanCandidates()` 随旧链评估删除；但需最终全 source/test/build/reflection caller inventory。不得误删仍活跃的 `selectWifiLanNetwork()`、`isConfirmedLocalLanPathUnavailable()`、`captureLanPathReconcileSnapshot()` 或 `currentLanPathSet()`。
- **清理候选 B：** `LanTransferPathSet` 只是 `LanPathSet` 的薄包装，审查范围内无活跃生产消费者。先把包装测试迁移为直接 PathSet 测试并检查全调用方，再决定删除；不能丢测试覆盖。
- **算法合并：** Snapshot、Validator、旧 TrackingService selector 与 IPv4 utility 有重复广播地址公式；PathSet 另有子网重叠计算，IPv4 utility 已有 overlaps。建议统一 CIDR/broadcast 基础算法，但必须保留 Android /31-/32 Path 可合法存在且无 directed broadcast、local-interface candidate 必须有有效 broadcast 的差异契约。先补 /1、/10、/20、/24、/30、/31、/32、无效前缀、equal/nested/disjoint CIDR 测试，再实现。
- **兼容构造器：** Discovery 的旧 Network/address/broadcast 构造器、TCP Listener 的固定 secret 构造器仍需全调用方/API 盘点；TrackingService 当前生产构造路径使用完整 Path/Owner 与 per-peer secret provider。暂不删除。
- **资源/能耗：** 每条活动 Transfer Path 可分别拥有 Discovery receive thread、TCP accept thread、Pairing accept thread；TCP/Pairing 各自最多两个按需创建的核心 worker，使用后可保留至 Owner 资源关闭。Discovery 有 1 秒 receive timeout 和 15 秒 Beacon。未测 CPU、线程唤醒、电量或 idle power；不宣称 near-zero energy。多 Path 可能放大资源数量，需先做代理测量。
- **处置：** 核心架构 KEEP；旧 selector 链与 Transfer wrapper 为有门槛清理候选；IPv4 逻辑统一为有测试前置条件的低风险重构候选；兼容构造器保留待盘点；线程超时/Beacon 周期优化延后测量。
- **下一步门禁：** 先完成全调用方/反射/构建入口盘点和 IPv4 契约测试设计，再形成单独候选变更计划；任何 runtime/test/workflow/build 删除或重构均需另行明确授权及 exact-SHA CI。不得从本审计结论直接删代码。
- **执行边界：** 本批仅源代码/测试只读审查与 Markdown 归档；未改 runtime、tests、workflow、schema、build；未触发 CI、合并 PR、部署、安装 APK、重启服务或操作设备。生产 runtime 继续冻结。


## 3.74 Code-Cost-02 调用方盘点与测试迁移设计（2026-12-30）

- **治理事件：** GOV-2026-12-30-03。状态：`BOUNDED_READ_ONLY_INVENTORY_COMPLETE`。本轮只完成调用方盘点与变更顺序设计，不是删除/重构批次。
- **审计基线：** Integration `integration/device-finder-mainline` HEAD `760615d1740aa4e4aa2b47c68bb42bc2ed28789b`，Tree `8adb341a7e8c5ef86ff037e01cf13409f797a1a9`；盘点 248 个 Java/Kotlin 文件及 18 个 build/workflow/Manifest 配置文件。结论绑定该快照和扫描范围。
- **详细报告：** 独立审计仓库 [CODE-COST-02-CALLER-INVENTORY-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/CODE-COST-02-CALLER-INVENTORY-20261230.md)；审计 README 与 Manifest 已更新。
- **旧 Selector 链：** `TrackingService.currentLanNetworkPath()` → `selectLanTransferPath()` → `LanTransferPathSelector` 仍被 `TrackingServiceApi23PlusNetworkCompatibilityTest` 反射引用。须先迁移该兼容性测试并重做全 source/test/build/reflection inventory，之后才可提议删除。不得误删 `LanTransferSenderWorker.NetworkProvider.currentLanNetworkPath()` 独立接口默认方法，也不得把单路径 Selector 机械替换为多路径 PathSet。
- **Transfer PathSet wrapper：** `LanTransferPathSet` 仅委托 `LanPathSet`；审查范围内未发现生产消费者，但 `LanTransferPathSetTest` 有 12 个测试方法，`LanPathReconcileSnapshotTest` 还有共享快照转换断言。先迁移测试并保留覆盖，再重查引用，才可提议删除。
- **兼容构造器：** Discovery 无 Owner/旧 tuple、TCP 固定 String secret、Pairing Host 无 Owner 构造方式分别处置；有测试用途者暂留，完整 Path/Owner 与 per-peer secret provider 生产构造路径必须保留。仓库内无生产调用不等于无外部消费者。
- **IPv4 合同测试：** 统一算法前补 /1、/10、/20、/24、/30 广播，/31、/32 无广播，/0、/33 非法，CIDR 相同/嵌套/不相交，非八位对齐和无符号 octet 边界。保留 Android Path 可合法使用 /31-/32、local-interface candidate 必须有 directed broadcast 的不同准入语义。
- **成本/能耗：** 测试迁移和确定性 IPv4 算法统一不应引入新扫描、定时器、网络活动、Listener、Socket 或 Worker。无 CPU/wakeup/battery/idle-power 实测，不作 near-zero energy 声明；不顺带调整 Discovery Beacon/timeout、TCP/Pairing worker 或 ResourceOwner 生命周期。
- **建议执行顺序（非授权）：** ① PathSet wrapper 测试迁移与独立删除批次；② 兼容性测试迁移、完整重查后再提旧 Selector 删除；③ IPv4 contract tests 后单独统一算法；④ 构造器清理另行决策。每批需明确授权及 exact-SHA CI。
- **边界：** 本轮仅只读审计与 Markdown 归档；无 runtime/test/build/workflow/schema 修改，无 CI、PR/merge、部署、APK 安装、服务或设备操作。生产 runtime 继续冻结。



## 3.75 Integration U02/U37、U09 与 U27 修复批次状态索引（2027-01-01）

- **权威状态：** 本条只登记 Integration 分支的修复和验证结果；Production runtime 仍保持冻结，未同步 Integration 代码。
- **Integration 最终记录：** `docs/WORKSTREAM_REGISTER.md §1364`（Integration 分支）。当前记录的 U27 最终验证 HEAD 为 `ad612b650c5a3c8782a05e3d1c9f3f31173246c2`。
- **R1-PY：** U02 显式目标 IP 不再错误扩大为 LAN broadcast；U37 初次发送 display_name 写入 Outbox，重试保持一致；U39 复核为现有序号链路已处理，不需要生产代码修复。commit `cf7ffe7e`；Run #5003 / `53067445386`，21 jobs success、1 skipped、0 failures。
- **U09：** 上传日志 gzip 解压输出限制 32 MiB；超限 413、损坏/截断 gzip 400；Run #5005 / `53068523455`，24 jobs complete、23 success、1 条件跳过、0 failures；Python 766 passed / 3 skipped。完整 HTTP endpoint 集成覆盖仍有边界，见 Integration 详细记录。
- **U27：** 未知 session recovery control message 不再消耗 ReplayGuard 256-slot 容量；合法 recovery COMMIT 仍经既有 durable credential/receipt HMAC 验证。最终 Integration HEAD `ad612b650c5a3c8782a05e3d1c9f3f31173246c2`；Build APK Run ID `53073059173`，24/24 jobs complete、0 failures；Android unit 766 tests、0 failures/errors/skips；Debug 与 Slim Release APK build、双 AVD API30 UDP topology、process/SQLite isolation、Windows BC-08A process E2E 均通过。
- **U27 成本：** 相对起始父提交 `5f1067bd`，约 +88/-12；生产源码 +41/-5，测试 +47/-7。未新增后台轮询/周期定时器/扫描/常驻网络资源。
- **未关闭事项：** active-session pairing control message 仍先过 ReplayGuard，U27 不代表所有认证顺序问题消失；独立 E4 Gate 2 file-transfer 失败仍需单独处理。AVD/CI 不等于 OEM/真机验收；无电量/CPU/wakeup 实测，不作 near-zero-energy 声明。
- **Production 保护：** Production runtime、tests、workflow、build/schema 均未变；无 PR merge、部署、APK 安装、服务重启或设备操作。本条是状态索引，不构成 Production promotion 决策。



## 3.76 Integration Peer 观察序号竞争修复与 E4 Gate 1+2 状态（2027-01-01）

- **权威状态：** Peer 路由验证观察序号竞争已在 Integration 修复并通过自动化验证；E4 Gate 1+2（含生产文件传输）在双 AVD API30 场景关闭。此状态不构成 Production 代码吸收、Release promotion 或 OEM/真机验收。
- **Integration commit：** `2731ab7a8148a6210105d1ac0035b17131417557`。`LanChatStore.upsertPeer()` 现在区分挑战后的同端点观察与端点/网络范围变化：同路由较新 HELLO 不再阻断较新的有效 ACK；端点或 scope 已变化时仍拒绝旧 ACK；ACK 序号仍须严格递增。
- **回归覆盖：** 新增同路由 HELLO→ACK 成功、端点迁移后旧 ACK 拒绝两项确定性测试。
- **Build APK Run #5010 / ID `53075956915`：** 24/24 jobs success、0 failures；Android unit 768 tests / 0 failures / 0 errors / 0 skipped；Debug 与 Slim Release APK 构建及上传成功。
- **E4 Run #270 / ID `53075956896`：** 1/1 job success；G0 UDP、G1 生产 Chat、N1 Wi-Fi recovery、N2 NetworkCallback burst、G2 生产文件传输均通过。G2 在两台独立 API30 AVD 上完成 64 MiB / 256 chunks，接收端中途进程重启后恢复，SHA-256 校验成功，Transfer OFF 后 Chat 继续工作。
- **代码成本：** 两个文件 +61/-2（生产源码 +13/-2，测试 +48/-0）；没有新增后台轮询、周期定时器、扫描、Listener、Socket 或常驻网络资源。
- **验收边界：** E4 Gate 2 的 Integration 双 AVD 自动化门禁关闭；OEM、真实设备、STA+AP、VPN、热点、漫游及电量/CPU/wakeup 测量仍未由此证明。无 near-zero-energy 声明。
- **Production 保护：** Production branch 保持 `fd4947c0aa58127ff1e4ce8cd8bd55b33cd6438b`；runtime/tests/workflow/build/schema 未修改、未同步；未 merge、部署、安装 APK、重启服务或操作设备。本条仅为 Production 权威状态索引。
- **详细证据：** Integration `docs/WORKSTREAM_REGISTER.md §1365`；E4 diagnostics artifact ID `18375708771`。



## 3.77 Integration R4：U13/U14 严格 JSON 与 U01 ART 验证状态索引（2027-01-01）

- **权威状态：** R4 已在 Integration 完成约定范围的实现及自动化验证；本条只记录 Integration 状态，不代表 Production 已吸收、发布或通过 OEM/真机验收。
- **Integration commits：** 实现 `4b6563e18d40f10ff5202ba1e7f2934225e940f7`；Python 测试改用标准库 unittest `d54d81ce1613fea65887b31d5efc94e0bf0f3716`。
- **范围：** U13 Python/Android 严格 JSON（重复键、宽松语法、尾随内容、NaN/Infinity 拒绝）；U14 最大嵌套深度 16（根对象深度为 1）；U01 Android ART API30/API35 协议向量验证。
- **验证：** ART API30/API35 Run `53078407365` 均通过；R4 双 AVD E4 Gate 1+2 Run #272 / `53078407377` 通过；Build APK Run #5016 / `53079607137` attempt 2 conclusion success，23 jobs success、1 conditional skip、0 failures，Python、双 AVD UDP topology、Debug process/SQLite isolation 通过。该次 Build job 因无 Android 源码变化而 skipped，不宣称重新构建 APK。
- **失败透明记录：** Run #5016 attempt 1 的 Windows P0-3 子测试因空诊断 JSON 失败；只重跑该 job 后通过，attempt 2 整体 success。该现象归为既有 P0 测试稳定性观察，不作为 R4 生产代码缺陷证据。
- **成本：** R4 实现提交 4 个文件，执行记录约 +332/-1；后续 unittest 兼容性提交单独 +38/-34（仅 Python 测试文件）。无新增轮询、定时器、后台线程或网络扫描；无 CPU/wakeup/battery 实测，不作 near-zero-energy 声明。
- **Production 保护：** Production runtime/tests/workflow/build/schema 未修改、未同步；无 merge、部署、APK 安装、服务重启或设备操作。
- **详细证据：** Integration `docs/WORKSTREAM_REGISTER.md §1366`；实现 commit `4b6563e1`、测试兼容性 commit `d54d81ce`、Build APK Run `53079607137`、ART Run `53078407365`、E4 Run `53078407377`。


## 3.78 Integration R5（U07/U16/U35）修复批次状态（2027-01-01）

- **治理结论：** Integration R5 已完成代码实现及约定 CI 验证；R1–R5 完成，R6（U18、U31）待执行。该条只更新 Production 权威状态，不代表 Integration 已合并至 Production，也不构成 release/promotion 决策。
- **Integration 证据基线：** 起始 SHA `ce826535c7ad56394eac2cfa0875ca848d745390`；最终 SHA `757a6c64d44c5cbb7309648c601c50350f9b2b55`。详细事实见 Integration `docs/WORKSTREAM_REGISTER.md §1367`，状态索引见 Production `docs/WORKSTREAM_REGISTER.md §1327`。
- **范围：** U07 为 Chat/Rescue2 多阶段关闭共享 monotonic deadline（不覆盖 HTTP server 原生 shutdown/close 阻塞语义）；U16 为 `record_peer()` 的 DB 异常明确抛出 `LanP2PStorageError`、业务拒绝仍返回 False；U35 为 Outbox retry schema 按 DB 文件身份缓存，失败不缓存、文件替换失效、memory/URI 不缓存。
- **最终 CI：** Run `53083827963`：24 jobs complete，23 success、1 conditional skipped、0 failures；Python 776 tests 通过；双 AVD UDP smoke、Android Debug process/SQLite isolation 与 Windows/Ubuntu lifecycle/process checks 通过。Build job 因无 Android 源码变化跳过，不宣称该次重新构建 APK。
- **测试失败透明度：** Run #5017 和 #5018 分别因静态导入断言与 regex 过度转义失败；两者均为测试断言表达问题，修正后最终 Run `53083827963` 通过。保留失败历史。
- **代码成本：** R5 基线至最终 SHA：5 files，+159/-28（净 +131）；生产源码 +74/-23，测试 +85/-5。没有新增轮询、周期定时器、全局扫描、Listener/Socket 或常驻 worker；无 CPU/wakeup/battery 实测，不作 near-zero-energy 声明。
- **限制：** 不代表 OEM/真实设备、热点/STA+AP、VPN、漫游、现场功耗或 Production release 验收；U07 不承诺 HTTP server 原生关闭阶段绝对受统一 deadline 限制。
- **Production 冻结：** Production runtime/tests/workflow/build/schema 未修改或同步；无 PR merge、部署、APK 安装、服务重启或设备操作。R6 仍按原计划为 U18 + U31，完成后再决定后续工作线。


## 3.79 Integration R6（U18/U31）修复批次状态（2027-01-01）

- **治理结论：** 原定 R1–R6 六批已在 Integration 完成约定范围实现与自动化验证。此条是 Production 治理状态索引，不代表 Production 吸收代码、release/promotion 或现场验收决定。
- **Integration 证据：** 最终 SHA `55bdebf2f782966d41df78bb6694c67f40465b4b`；R6 详细事实见 Integration `docs/WORKSTREAM_REGISTER.md §1368`，Production 状态索引见 `docs/WORKSTREAM_REGISTER.md §1328`。
- **范围：** U18 在 Android/Python 对 message_id 拒绝空值、非法 Unicode 与 C0/DEL/C1 控制字符，覆盖四类 chat message/ack/fragment 包；U31 在日志进入内存、文件队列、Logcat 前净化 tag/message，文件编码层继续防御性净化。
- **验证：** Run `53086493571` 24/24 jobs success、0 failures；Python 779 tests 通过；Android `testDebugUnitTest`、Debug APK、Slim Release APK 构建成功；双 AVD direct UDP smoke、Debug process/SQLite isolation 通过。E4 Gate 1+2 Run `53084879407` success；ART API30/API35 Run `53084879427` success。
- **失败透明度：** 初次 Build Run `53084879409` 的两项 FileLoggerTest 失败均保留记录：换行断言已修正；pending queue 内存上限测试在最终完整构建中通过，但首次失败原因未能独立定位，列为测试稳定性观察。
- **成本与能耗：** R6 6 files +202/-7（净 +195）；生产源码 +60/-7，测试 +142。无新增线程、定时器、轮询、全局扫描、Listener/Socket；无 CPU/wakeup/battery 实测，不作 near-zero-energy 实测声明。
- **验收限制：** 自动化验证不代表 OEM 真机、热点/STA+AP、VPN、漫游或现场功耗验收。
- **Production 冻结：** Production runtime/tests/workflow/build/schema 未修改或同步；无 PR merge、部署、APK 安装、服务重启或设备操作。R1–R6 关闭不构成 Production promotion 授权；后续回到 U01–U39 审计/实测问题台账，不自动创建 R7。


## 3.80 2027-01-01 Integration PC Rescue2 群聊接收现场回归与测试逃逸记录

- **权威结论：** 新增现场问题 `PHONE-ISSUE-0002` / `REAL-001`，状态 `OBSERVED / INVESTIGATING`；新增测试逃逸审查 `TEST-ESCAPE-PHONE-ISSUE-0002`，状态 OPEN。该现场问题独立于 U01–U39，不得自动分配 U 编号或混入原审计闭合统计。
- **双端基线：** Android V2520 标签 `20261229-0842-V2520`（0842 为 UTC+8），强关联 Integration Build APK #4953 / SHA `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`；PC 最后运行 Integration 最新版，按 1/1 13:38:39 启动时间映射到 `9ac4fc65f6a7f54d3684d85f7c7c97e58aaaa3fd`；调查时最新 Integration HEAD `22a4d80e35a045e675930876329c2305911e2b37`。Android APK commit 关联和 PC 现场 SHA 均非 APK/日志内嵌 SHA 级证明，详见专题报告。
- **现场现象：** 历史 PC 日志 12/12、12/15、12/16、12/25 在真实 LAN IP `192.168.1.178` 上曾接收/持久化 Android 对讲消息；1/1 Integration PC 收到 27 个 HELLO、54 个 HELLO ACK Path 失败，无 chat.fragment/chat.message 处理事件，Listener 广播列表为空、Beacon 为 0。
- **Integration 回归关联：** 12/26–27 引入 UDP ingress Path 元数据和 Path-bound ACK 后，现场 ACK 因 `ingress_path=None` 抛 `PathMetadataUnavailable`。这是高置信回归关联；具体 Path None 子原因（psutil、接口枚举、ifIndex、IP_PKTINFO）尚未确认。Android 固定目标 payload 需要当前有效 Peer×Path Route，ACK/Route 无法建立可解释没有群聊 payload，但缺同 nonce 的完整跨端因果日志，标记 LIKELY。
- **第二独立症状：** ZTE 日志出现旧/新 PC Peer ID 与 8 次 `DIRECTED_PEER_MISMATCH`。身份不匹配已确认；不同目录运行未沿用同一 `chat_dedup.sqlite3`是合理解释，尚无现场 DB 文件证据。
- **Production 代码边界：** Production 运行时代码基线（本轮文档更新前）为 `aebdf74b02385f5a4c425c6039a76658a61dfccc`；其 PC 接收仍使用普通 `recvfrom/sendto`并保留有限广播兜底，没有 Integration 的 Path-bound ACK 改造。本轮后续提交仅更新权威文档，Production 运行时代码 Blob 未变。本条是 Production 权威文档对 Integration 现场问题的登记与风险决策，不表示 Production 代码已实测复现同一运行时回归。Production runtime/tests/workflow/build/schema 保持冻结、未同步、未部署。
- **测试逃逸：** 现有 Windows Path/Packet Info 测试主要覆盖 loopback/构造 Path，未覆盖真实 LAN + 多虚拟接口 + wildcard listener + HELLO/ACK/Route/群聊完整链；将以 known-bad red proof / corrected green proof 补齐门禁。
- **修复原则：** 不重做群聊架构；不放宽 Peer 身份、Nonce、Path fingerprint、Listener Generation 和 Route admission；恢复合法 Windows LAN Path 的可靠识别与回包能力，明确 psutil 部署依赖，复用 Listener Path 快照并事件驱动更新，修复 DB 身份迁移契约，并验证 Android Outbox 在 Route 恢复后及时投递。
- **后续唯一实施基线：** 所有后续修复必须在实施开始时刷新并基于当时最新 `integration/device-finder-mainline` HEAD；不得从 V2520 SHA、PC 现场旧 SHA、Production branch 或旧测试分支分叉。Production 分支仅保留权威状态与决策，未经另行明确授权不得改运行时代码。
- **文档证据：** Integration 专题报告 `docs/repair-reviews/REAL_DEVICE_PC_RESCUE2_GROUP_CHAT_REGRESSION_20270101.md`；Production 现场台账 `docs/REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md` 的 REAL-001；Production 现场测试台账 `docs/PHONE_FIELD_TEST_LEDGER.md` 的 PHONE-ROUND-2027-01-01-CHAT-REGRESSION 与 TEST-ESCAPE-PHONE-ISSUE-0002。
- **本轮副作用：** 仅更新文档；未修改 runtime、tests、workflow、build/schema；未触发 CI、创建分支、合并 PR、部署、安装 APK、重启服务或操作设备。问题保持 OPEN，不宣称已修复。


## 3.81 2027-01-01 真机全量日志分析阶段 A（只读；修复前置）

- **治理决定：** 按“先全量分析、冻结分析台账、再统一排序修复”的顺序推进；不边分析边修复。当前处于 Phase A 全量日志只读分析，不代表任何修复已授权。
- **分析主报告：** Integration `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`；Integration 工作流索引 `docs/WORKSTREAM_REGISTER.md §1370–§1373`。报告包含四台设备日志 Blob SHA、源码/构建基线、事件统计、问题证据、根因置信度、未决项与续接点。
- **分析范围：** PC Rescue2、ZTE A2023BH Android 11/API30、Redmi Note 8 Android 15/API35、Redmi 4X Android API25。此轮日志分析覆盖群聊之外的定位、日志上传、HTTP 下行响应、网络切换、后台周期唤醒、Listener 状态和文件传输覆盖情况。
- **分析代码基线：** Integration 分析开始时运行时代码 HEAD `251e35b8ea7615bffa2ea5e3fbfbfa6d4db7a72a`；截至本次 Production 状态更新，Integration 文档 HEAD `f62fba56bd56ae883371b133beda10ae3f1e0b22`，从代码基线之后的提交均为文档归档，运行时代码未变。后续继续前仍须重新读取最新 HEAD。PC 现场 SHA 由用户确认映射为 `9ac4fc65f6a7f54d3684d85f7c7c97e58aaaa3fd`，但 PC 日志没有 Git SHA。Android ZTE/Note8 V2520 为 `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`。Production 代码基线为本次文档提交前 `815e646ed6a6fa73601e24daaa037cc265a458ca`，运行时代码继续冻结。
- **已发现的候选问题：**
  1. PC Windows ingress Path/HELLO ACK 失败；正确计数为 27 次实际 ACK 失败（原 54 为重复计入 traceback），当前 Integration 仍存在同一 Path 代码链。
  2. Android Peer ID 漂移与固定收件人 Outbox 不自动迁移。Build APK #4552 与 #4953 的 diagnostic Debug APK 实际签名证书指纹不同；CI 使用 `assembleDebug`，没有固定 Debug keystore。Android API26+ ANDROID_ID 与 app-signing key/user/device 相关；这是 ZTE/Note8 身份漂移的高置信度解释，但具体 ID 到 APK run 的逐台映射仍待证。PC Peer ID 另受 `chat_dedup.sqlite3` 目录边界影响。
  3. Note 8 77 次成功上报均无定位，164 次主动定位刷新超时；3 秒等待、coarse、Network Provider disabled 和 ROM/Fused Provider 行为是调查重点。
  4. PC 首次日志上传广告地址为 172.18.0.1，第二次启动改为真实 LAN IP 192.168.1.178；没有捕获地址纠正后的上传成功。
  5. Note 8 两次 HTTP 200 返回 HTML 导致下行 JSON 解析失败；上报 body 已被客户端标记成功。
  6. 15 分钟 Alarm、JobScheduler 与周期上报存在多重唤醒触发；没有受控电量归因。
  7. “UDP 监听已死”日志在无 LAN Path 时误导；未见对应 Listener failure。
  8. 当前日志覆盖 Wi-Fi 变更、offline 窗口及 ZTE 一次 Wi-Fi/mobile 转换；没有证据表明 hotspot/SoftAP、STA+AP 或 Android VPN 场景已测试。
- **跨端进程不确定性：** Android 在 13:33/13:34/13:37 从 192.168.1.178:8889 验证 PC 新 ID，但提供的 PC log 在 13:09–13:40 无对应 HELLO 事件；第二个有记录的 PC 进程 13:38:39 才启动。高度提示另有未记录的 Rescue2 listener/process 或日志覆盖缺口，不能把所有 Android Route verified 都归因于这份 PC 日志。
- **编号边界：** 以上 F-* 仅为 Integration 分析候选编号；不新增 U 编号，不在 Phase A 结束前分配新的 Production issue ID。既有 `PHONE-ISSUE-0002` / `REAL-001` 和 `TEST-ESCAPE-PHONE-ISSUE-0002` 继续 OPEN / INVESTIGATING。
- **Production 冻结：** Production runtime/tests/workflow/build/schema 不修改、不同步、不部署；本次 Production 更新仅为权威状态文档。Integration 也只增加分析文档，未修改代码或测试。
- **下一步：** 完成跨端 nonce/runtime 与多进程关联、Peer ID 历史映射、Note 8 定位根因、日志上传/HTML 响应来源、资源唤醒去重及 4X 对照；冻结最终分析台账后再提交修复批次建议。未经明确授权不实施修复、不触发 CI/AVD、不要求用户 PC 现场操作。


## 3.82 Windows UDP 8889 多进程共享端口风险（现场关联待证）

- **源码事实：** Integration 与 Production 的 `rescue2.py` 都在绑定 UDP `0.0.0.0:8889` 前设置 `SO_REUSEADDR=1`，没有设置 `SO_EXCLUSIVEADDRUSE`。这是继承行为，不是 Integration 新引入的差异。
- **平台语义：** Microsoft 文档说明 Windows `SO_REUSEADDR` 允许另一个 socket 绑定已占用端口；第二次 bind 成功后，同端口 sockets 的数据分发行为不确定。独占绑定由 `SO_EXCLUSIVEADDRUSE` 提供。
- **现场关联：** 用户确认 PC 试过多个版本/目录；Android 在 13:33/13:34/13:37 从 `192.168.1.178:8889` 验证 PC 新 ID，但所提供 PC Integration 日志 13:09–13:40 无对应入站 HELLO。旧 Production `recvfrom/sendto` Listener 若同时占用 8889，可能接收部分 HELLO 并成功 ACK，而 Integration Listener 对收到的包因 Path None 失败。
- **证据边界：** 当前只能确认源码风险与现场时间线相容；不能证明当时确有多个进程同时运行，也不能识别具体响应进程。没有 PC 可用，不要求用户现场操作。
- **治理决定：** 登记为高优先级现场关联候选；Production 运行时代码继续冻结。未来如获授权，只在 Integration 评估单实例/独占端口策略与 Windows 多进程测试；不在此阶段修改。
- **参考：** Microsoft Learn: https://learn.microsoft.com/windows/win32/winsock/using-so-reuseaddr-and-so-exclusiveaddruse ; https://learn.microsoft.com/windows/win32/winsock/so-exclusiveaddruse


## 3.83 2027-01-01 真机全量日志分析 Phase A 冻结（只读）

- **分析状态：** Integration 已完成对 PC Rescue2、ZTE A2023BH、Redmi Note 8、Redmi 4X 现有日志与可用源码的全量离线分析；Phase A 对当前证据范围达到可冻结状态。剩余未知项均明确标为缺少外部证据，不再反复重扫日志。
- **Integration 报告：** `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`；续接索引 `docs/WORKSTREAM_REGISTER.md §1370–§1382`。当前 Integration HEAD `8511457cb3f2acdabfce525229880b3c0af3e039`（docs-only）。分析运行时代码基线 `251e35b8ea7615bffa2ea5e3fbfbfa6d4db7a72a`。
- **Production 运行时代码基线：** `815e646ed6a6fa73601e24daaa037cc265a458ca`；本次 Production 分支只更新本权威状态文档，运行时代码/测试/workflow/build/schema 继续冻结。
- **关键结论：**
  1. PC Path ingress/HELLO ACK 失败 27 次实际事件；当前 Integration 代码仍保留相同 Path 发送门风险。
  2. PC 与 ZTE Peer ID 漂移在相同 endpoint 有现场证据；Android Debug signing key 变化与 PC 不同 SQLite 目录是高置信度机制解释，但具体安装/DB 操作未知。
  3. Windows UDP 8889 `SO_REUSEADDR` 是多进程共享端口风险；现场并发 bind 未证实，不能写成确定根因。
  4. PC 日志上传 URL 选择算法会取公网默认路由出口，首次广告 172.18.0.1 导致超时；第二次广告 192.168.1.178 后没有成功上传样本。
  5. Note 8 两次 HTTP 200 + HTML 下行响应解析失败；服务端/代理来源与 report body 是否入库未知。
  6. 15m Alarm、JobScheduler、Report Alarm 与内存 timer 并存；同秒重叠已计数，但无受控功耗数据。
  7. ZTE/Note8 Listener “已死”文案会在 no-LAN-Path 时误报；Peer store/registry 拒绝日志原因不够精确。
  8. Redmi 4X 八份旧构建日志无 FATAL/ANR/OOM/SQLiteException；25 次 Socket closed 均与 Path retirement 同步；无 LAN_TRANSFER 文件传输事件。
  9. 本轮证明 Wi-Fi 切换、offline 及 ZTE 一次 Wi-Fi/mobile 转换；没有 hotspot/SoftAP、STA+AP 或 Android VPN 测试证据。
- **用户范围决定：** Redmi Note 8 定位问题长期存在且与系统有关，本轮明确排除；保留 F-LOC-01 历史证据，不再分析、不列入修复候选。Note 8 其他问题仍在范围。
- **未决项：** PC responder/runtime/nonce 无法归属；APK安装历史和 SQLite/SharedPreferences 实际路径未知；PC 地址修正后上传结果缺失；HTML 服务端来源未知；真实功耗无测量；文件传输未端到端验收。
- **编号边界：** 不新增 U 编号；不新增 REAL/PHONE issue ID。既有 `REAL-001`、`PHONE-ISSUE-0002`、`TEST-ESCAPE-PHONE-ISSUE-0002` 继续 OPEN；分析冻结不等于修复完成或问题关闭。
- **下一阶段：** 基于冻结台账提出统一修复优先级和批次/测试方案；不得边分析边修复。未经用户明确授权不改代码、不触发 CI/AVD、不创建 PR、不要求 PC 现场操作。


## 3.84 WP1/WP2 文件级方案复核补充（只读）

- Integration 最新只读源码复核发现：`rescue2.py` 的 `recv_datagram_with_path(..., paths=None)` 会在实际 datagram 到达时重新枚举接口；该行为不是 idle polling。WP1 明确保留 per-datagram 新鲜 Path 解析，不把启动广播用的静态 Path 快照用于收包，以免网络切换后过期。
- psutil 已在 `requirements-lan-p2p.txt` 声明，但 Python 包生成器没有把该 requirements/install 指引带入部署包；缺失依赖与合法空 Path 状态当前混淆。计划补诊断和安装契约，不 vendoring。
- Windows UDP 8889 当前使用 SO_REUSEADDR；现场多进程并发 bind 未证实。计划用 Windows exclusive bind 和双进程测试关闭风险。
- `PYTHON_SERVICE_BUILD_IDENTITY.md` 声称支持 `DF_RESCUE_DB_PATH`，当前 Integration `rescue2.py` 未实现。计划实现已文档化的环境变量覆盖，默认仍保持脚本目录数据库；数据库迁移必须完整保留 peer/Outbox/ACK，不自动合并。
- Android Debug APK 当前没有显式固定 Debug signing config；`saved_device_id` 在 SharedPreferences 缺失时由 model + ANDROID_ID 派生。签名变化后卸载重装可能导致 Peer ID 变化是高置信度机制解释，但现场无 APK 证书指纹，不能认定为已证实根因。
- 详细方案归档于 Integration `docs/repair-reviews/REAL_DEVICE_WP1_WP2_FILE_TEST_PLAN_20270101.md`。WP2A（稳定签名和PC DB路径）与 WP2B（可信重新配对/旧Outbox迁移）分离；WP2B须另行安全审批。
- **状态：** 仅更新项目权威状态/计划文档。Production runtime/tests/workflows/build/schema 继续冻结；没有实施修复、CI/AVD或现场测试。
