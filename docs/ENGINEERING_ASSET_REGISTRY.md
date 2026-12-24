# 工程长期资产登记规范

## 1. 目标
确保代码、知识、验证和审计成果跨分支、跨会话、跨版本持续可用。聊天记录、临时目录和个人记忆不是权威资产库。

## 2. 资产分类
| 类别 | 资产 | 维护要求 |
|---|---|---|
| 代码 | 生产源码、协议实现、构建/部署脚本 | 权威仓库、分支、commit、独立版本标识 |
| 知识 | 架构图、状态机、协议、威胁模型、决策记录 | 适用版本、依据、过期条件 |
| 验证 | 测试、仿真 harness、故障注入、golden vectors | 可执行命令、预期结果、维护责任、CI 证据 |
| 审计 | 送审 manifest、原始报告、发现/覆盖矩阵 | 原始/派生区分、SHA、固定基线 |
| 运行证据 | 真机日志、服务日志、构建产物、trace | 时间、设备/环境、commit、artifact hash、脱敏 |
| 治理 | 标准、handoff、暂停登记、事件记录 | 唯一权威位置、状态和交叉引用 |

## 3. 最小元数据
每项资产登记 Stable ID/路径、类型、用途、权威来源、创建/更新日期、适用版本、source commit 或输入证据、SHA-256（适用时）、维护责任、状态（ACTIVE/DEPRECATED/SUPERSEDED/ARCHIVED/BLOCKED）、依赖关系和复现/使用说明。

## 4. 权威性与防漂移
生产权威分支治理文档定义当前规则；测试/审计分支提供证据，不自动成为生产状态。相同事实只设一个主记录，其他文档引用。决策记录背景、选项、理由、证据、风险和重新评估条件。原始日志和第三方报告只追加归档；派生摘要注明来源。工作批次结束、工作线切换和会话结束前更新 handoff。过期资产标记替代关系，不静默删除。

## 5. 本项目优先登记
PHONE_FIELD_TEST_LEDGER.md（真机轮次/问题主账本）；PAUSED_WORK_RESUME_REGISTER.md（暂停与恢复）；GOVERNANCE_MASTER.md（治理总控）；第三方审计 tracker 和 audit-reviews；U-01..U-38、专项 run、PAUSE-007、U-38 Stage-0；CI workflow、known-bad fixtures、packet/ACK replay、multi-process harness、Android lifecycle/network simulation；关键源码版本头与变更历史。

## 6. 资产验收
长期资产必须验证位置、权限、内容完整性、hash（适用时）、使用说明和至少一次可复现/可读取验证。仅在聊天中提及或保存在临时路径不算完成登记。



## 7. 跨会话可靠记忆资产
以下文件组成项目状态恢复入口链：
- GOVERNANCE_MASTER.md：唯一全局当前状态入口。
- WORKSTREAM_REGISTER.md：长期工作线路当前状态与下一步。
- PROJECT_ROADMAP.md：目标、阶段计划和退出门槛。
- PAUSED_WORK_RESUME_REGISTER.md：暂停、阻塞和恢复条件。
- SESSION_HANDOFF_STANDARD.md：会话生命周期与交接格式。
- NEW_SESSION_RESUME_PROMPT.md：Device Finder 项目专用恢复入口指令（按通用标准适配，不是可直接复制到其他项目的通用模板）。
- 各专题 ledger/tracker：技术事实、原始证据和问题生命周期。

这些资产需互相链接但不得重复维护同一事实。全局当前状态只在总控维护；工作线状态只在工作线登记册维护；技术细节只在专题账本维护；历史状态变化追加到治理事件。每次会话结束/切换前检查文档链是否完整，并以一次无旧聊天上下文的恢复演练验证可用性。

## 8. 讨论与决策知识资产

新增 `DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` 作为重要讨论的分类、记录、ID、状态和同步规则。聊天仅是讨论发生的界面，不是长期资产。每次产生持久价值的讨论，应在对应唯一主记录中保留背景、决策/结论、理由、证据、影响、授权、未决项和来源；总控/登记册/事件只做必要摘要与交叉引用。

## 9. 冷启动接续批次 handoff
- 当前批次：`BATCH-CONTINUITY-2026-12-19-01`。
- Handoff：`docs/HANDOFFS/HANDOFF-20261219-CONTINUITY-01.md`。
- 原始独立冷启动演练已通过；v4 的九条工作线完整性复测见 §12；v4.1 第二次独立新对话报告及本轮核对见 §14。

## 10. 对话内持续校准制度
- `DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` §10：在当前对话的批次开始/切换、工作线恢复、进度核对、上下文漂移和证据冲突时执行轻量校准。
- `SESSION_HANDOFF_STANDARD.md` §10：对话内工作接续和 handoff 校准。
- `NEW_SESSION_RESUME_PROMPT.md` v4.1：同时覆盖新对话冷启动与当前对话持续校准，并要求九条工作线逐项恢复。
- 决策来源：GOV-20261219-11；总控见 `GOVERNANCE_MASTER.md` §3.56。

## 11. 可复用的长期项目连续性规范

- **资产：** `docs/LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md`
- **Standard ID / Version：** `STD-CONTINUITY-001` / 1.1
- **类别：** 治理方法、项目知识管理、跨会话上下文连续性、持续校准。
- **用途：** 为长期开发/研究/运维项目提供不依赖聊天历史或模型记忆的权威记忆、冷启动恢复、对话内校准、决策入库、证据分层、授权控制和独立验收方法。
- **适用范围：** 可供其他项目映射采用；Device Finder 文件路径和技术门禁仅是参考实施，不要求其他项目照搬。
- **状态：** ACTIVE（本项目内采纳）；跨项目推广效果尚未经过独立项目验证。
- **验收边界：** 通用规范 v1.1 已建立并纳入本项目资产索引；Device Finder 的 v4 独立冷启动复测已通过（见 §12），v4.1 独立新对话报告按 §14 记为 `COLD_START_REHEARSAL_V4.1_REPORTED_PASS`。这些结果只证明 Device Finder 范围内的相应演练，不构成跨项目验收。
- **项目专用资产边界：** `NEW_SESSION_RESUME_PROMPT.md` 是 Device Finder 的专用恢复入口，引用本通用标准并映射本项目的文档路径、九条工作线及授权门禁；其他项目应基于本标准建立自己的恢复入口，不应直接复用该提示词中的项目状态或路径。
- **跨项目验收门槛：** 至少选择一个独立项目；识别其权威状态入口并映射第 3 节逻辑角色；建立项目专用恢复指令、handoff 和决策记录规则；在不使用旧聊天/模型记忆的独立新对话中恢复状态；核对工作线/阶段、阻塞、证据边界、授权和唯一下一步；记录该项目的基线、结果、遗漏及修订复测。完成前状态保持“尚无跨项目实施/验收证据”。


## 12. v4 独立冷启动复测验收（2026-12-19）

- **Batch:** `BATCH-CONTINUITY-COLDSTART-V4-2026-12-19-01`
- **结果：** `COLD_START_REHEARSAL_PASSED`。独立新对话仅依生产权威文档与刷新后的 GitHub 事实恢复状态。
- **完整性：** 九条工作线全部恢复，ID、优先级、状态和职责正确；WS-AUDIT、WS-SOURCE-AUDIT、WS-THIRD-PARTY 分别保留。
- **入口：** `docs/NEW_SESSION_RESUME_PROMPT.md` v4；主结果见 `WORKSTREAM_REGISTER.md` §12、`GOVERNANCE_MASTER.md` §3.59、`GOVERNANCE_EVENTS/2026-12-19.md` 的 GOV-20261219-14。
- **Handoff：** `docs/HANDOFFS/HANDOFF-20261219-V4-COLDSTART-01.md`。
- **后续维护：** 日常工作按 `DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` §10 执行对话内轻量校准；跨项目推广仍需目标项目单独映射与验收。


## 13. 恢复阶段只读保护规范资产

- **规则 ID：** `RECOVERY-READONLY-001`。
- **主规范：** `LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md` §13（STD-CONTINUITY-001 v1.1）。
- **Device Finder 实施：** `NEW_SESSION_RESUME_PROMPT.md` §2B、`SESSION_HANDOFF_STANDARD.md` §13、`DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` §12、`GOVERNANCE_MASTER.md` §3.60。
- **要求：** 冷启动和对话内校准默认只读；先核对和报告，未经用户明确确认不写入项目文件。具体授权、范围和中断后的副作用核验按主规范执行。
- **状态：** ACTIVE（用户于 2026-12-19 明确接受）；本规则降低错误写回和重复副作用风险，不保证平台故障/卡死完全消失。


## 14. v4.1 独立冷启动复测与文档同步（2026-12-19）

- **Batch:** `BATCH-CONTINUITY-COLDSTART-V4.1-2026-12-19-01`。
- **当前提示词：** `docs/NEW_SESSION_RESUME_PROMPT.md` v4.1；Blob SHA `7513f6991d74c021c3b1b28817789d445034b6f8`（本轮写入前读取的生产分支 Blob）。
- **复测状态：** 用户提供另一独立新对话的 v4.1 COLD START 报告，报告声明只读并恢复九条工作线、九项暂停事项。当前对话完成有限实时交叉核验。登记为 `COLD_START_REHEARSAL_V4.1_REPORTED_PASS`，与本对话执行独立演练区分。
- **同步：** `WORKSTREAM_REGISTER.md` §14；`GOVERNANCE_MASTER.md` §3.61；`GOVERNANCE_EVENTS/2026-12-19.md` 的 GOV-20261219-16；本文件 §9/§10。
- **PR 核对：** PR #9 Open / 非 Draft / Unmerged；PR #12 Merged 至隔离测试分支 `test/lan-p2p-recovery-init04-integration-20261217`，merge commit `339951bd1a35fe2a09a335d4d9ba0e95869e338f`，不是生产分支合并。
- **资产边界：** v4 历史演练仍由 §12 记录；v4.1 报告不改写 v4 历史结论。跨项目采用仍无独立实施证据。
- **技术优先级与授权：** WS-FIELD #4029 仍 P0，现场根因 UNKNOWN；本批仅 Markdown 文档更新，无 runtime/tests/workflow/schema/build/deployment 修改，无 PR merge、APK 安装、Armbian 操作或真机测试。docs-only 不代表 runtime CI 通过。

## 15. 2026-12-23 新增治理与质量标准资产登记

本节补齐 2026-12-23 建立的标准资产登记。以下文件均属于 **Device Finder 仓库中的正式治理资产**；其中部分方法可供其他项目适配采用，但“本项目已采纳”不等于“已在其他项目验证”。

| Stable ID | 资产路径 | 类别 | 版本/状态 | 主要用途与权威关系 |
|---|---|---|---|---|
| STD-REPAIR-ACCEPT-001 | `docs/ISSUE_REPAIR_ACCEPTANCE_STANDARD.md` | 通用工程方法；Device Finder 治理实施 | v1.0 / ACTIVE | 缺陷从登记、基线冻结、根因、方案、测试、CI、成本、独立复核到关闭的统一验收流程；修复评价卡的权威定义。 |
| STD-TEST-EVIDENCE-001 | `docs/TEST_EVIDENCE_LEVELS.md` | 通用验证方法；Device Finder 证据治理 | v1.0 / ACTIVE | E0–E6 测试证据等级、最低证明范围、禁止外推边界及证据组合规则；测试层级的唯一主标准。 |
| STD-BRANCH-LIFECYCLE-001 | `docs/BRANCH_LIFECYCLE_STANDARD.md` | 通用工程治理方法；Device Finder 分支实施 | v1.0 / ACTIVE | 分支复用、创建、状态、保留、替代、关闭与合并门禁；分支生命周期的唯一主标准。 |
| STD-EXPERIENCE-PREVENT-001 | `docs/EXPERIENCE_LEARNING_PREVENTION_STANDARD.md` | 通用工程学习与预防方法；Device Finder 实施 | v1.0 / ACTIVE | 将缺陷复盘转化为设计规则、审计规则、测试模式、回归案例和前移门禁；经验资产质量与生命周期的主标准。 |
| STD-SOURCE-AUDIT-001 | `docs/SOURCE_AUDIT_COVERAGE_STANDARD.md` | 通用审计方法；Device Finder 源码审计实施 | 当前版本以文件头/正文为准 / ACTIVE | 源码审计范围、调用链覆盖、资源/生命周期审计及新增审计要求；审计覆盖的唯一主标准。 |
| STD-CONTINUITY-001 | `docs/LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md` | 通用长期项目方法；Device Finder 实施 | v1.1 / ACTIVE | 长期项目权威记忆、冷启动、持续校准、决策入库、handoff、证据和授权边界；跨项目采用需映射适配。 |
| STD-DECISION-CAPTURE-001 | `docs/DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` | 通用治理方法；Device Finder 决策记录实施 | 当前版本以文件头/正文为准 / ACTIVE | 持久价值讨论、决定、理由、授权、状态及唯一主记录的捕获规则。 |

**登记规则：**
1. 上表的 Stable ID 是资产登记标识；若标准正文另有 Standard ID，以标准正文中的 ID 为规范标识，并在本登记册保持映射，不得擅自把两者视为同一命名空间。
2. “ACTIVE”表示当前在 Device Finder 项目内有效；不表示已经在其他项目采用或独立验证。
3. 标准版本、状态、适用范围和验收边界以各标准正文为准；本表只提供目录和关系，不复制其详细条款。
4. 修改标准时，应同步核对本登记册中的路径、版本、状态和依赖关系；不因每次小修订重复复制正文。

## 16. 通用工程资产与项目专属资产边界

资产按“可迁移的方法”与“依赖本项目事实的实施”区分。文件所在仓库并不能单独决定其是否通用；应依据其内容、适用范围和可移植性判断。

### 16.1 通用工程资产

可在其他项目中采用，但必须结合目标项目重新映射和验证：

- 长期项目连续性、讨论与决策捕获方法；
- 缺陷修复验收、证据分级、分支生命周期方法；
- 经验学习与缺陷预防方法；
- 源码审计覆盖、测试设计、真实 I/O 与证据边界方法；
- 可复用的缺陷模式、设计规则、测试模式和失败方案（后续由 `docs/knowledge/` 索引）。

通用资产迁移时，必须重新确定目标项目的权威状态入口、风险等级、权限/审批模型、技术边界、测试环境和验收门槛。不得直接复制 Device Finder 的分支名、文件路径、Android/UDP/ACK 约束或现场测试要求。

### 16.2 Device Finder 项目专属资产

只对本项目事实、实现或运行环境具有直接权威性：

- `GOVERNANCE_MASTER.md`、`WORKSTREAM_REGISTER.md`、`PROJECT_ROADMAP.md`、`NEW_SESSION_RESUME_PROMPT.md`；
- Device Finder 的架构、协议、状态机、源码、测试夹具、CI workflow 和构建脚本；
- 问题台账、源码审计报告、设备/OEM/网络兼容记录；
- 真机日志、服务日志、APK、CI Artifact、部署/运行 trace；
- 本项目分支、commit、PR、CI Run 和设备测试事实。

这些资产可以成为提炼通用经验的证据来源，但其项目事实不能直接移植到其他项目。

### 16.3 历史归档与正式知识条目

`CROSS_CONVERSATION_ENGINEERING_EXPERIENCE_ARCHIVE.md` 是跨对话历史经验归档，用于保留问题背景、讨论脉络和经验线索；它不是经过统一根因核验的正式知识库，也不自动拥有当前规则的权威性。

正式知识条目应进入相应的结构化知识索引或专题资产，满足 `EXPERIENCE_LEARNING_PREVENTION_STANDARD.md` §5–§6 的稳定 ID、证据、适用范围、可执行规则、回归关联、状态和复审要求。历史归档可链接正式条目，不应复制维护同一规则。

## 17. 项目经验提炼为通用资产的状态与验收

为避免把单项目成功经验误写成普遍规律，经验资产必须记录其迁移成熟度。推荐状态按证据逐级推进：

| 状态 | 含义 | 最低要求 |
|---|---|---|
| `PROJECT_VALIDATED` | 已在来源项目验证 | 有明确项目基线、复现/测试证据、适用边界和复核记录。 |
| `GENERALIZED` | 已提炼为候选通用规则 | 已抽象出不依赖来源项目具体路径/技术栈的机制，列明适用前提、反例和限制；仍未证明跨项目有效。 |
| `ADOPTED_OTHER_PROJECT` | 已被另一个项目采用 | 记录目标项目、采用日期、适配映射、目标项目基线和实施位置；采用本身不等于验证通过。 |
| `INDEPENDENTLY_VALIDATED` | 已在独立项目验证 | 目标项目有独立证据证明规则适用；记录测试/演练、结果、失败或修订、证据链接及复核人/日期。 |
| `DEPRECATED` / `SUPERSEDED` | 已过时或被替代 | 记录原因、替代资产及历史引用处理方式。 |

执行要求：

1. 每条经验记录同时注明来源项目验证状态和跨项目验证状态；不能用一个笼统的“ACTIVE/CONFIRMED”掩盖两者差异。
2. 通用规则应描述机制、前提、适用范围、禁止外推范围和可执行检查，不应只把项目专属做法改写成抽象口号。
3. 独立验证必须发生在另一个项目的真实工作上下文中；仅在 Device Finder 内换分支、换测试环境或重新表述，不构成跨项目验证。
4. 目标项目可拒绝采用。拒绝理由、适用性冲突和失败经验也应登记，避免强行推广。
5. 未完成独立验证的资产必须明确写“跨项目验证尚无证据”，不得标记为已通用验证。

## 18. 资产索引、知识库与标准之间的关系

本项目采用以下分层，避免总登记册、规范正文、历史归档和知识条目相互重复：

- **总登记入口：** 本文件 `ENGINEERING_ASSET_REGISTRY.md`。维护 Stable ID、路径、类别、用途、状态、来源/验证成熟度和关系索引。
- **规范正文：** 各 `*_STANDARD.md`。维护可执行流程、约束、模板字段和验收门槛；同一规则只在一个主标准中维护。
- **结构化经验知识索引：** 规划位置为 `docs/knowledge/FAILURE_PATTERNS.md`、`DESIGN_RULES.md`、`TEST_PATTERNS.md`、`FIELD_COMPATIBILITY.md`、`REJECTED_APPROACHES.md`。每个索引只维护稳定 ID、简短摘要、证据链接、适用范围和状态；较大专题另设专题文档。
- **项目专属事实账本：** 问题台账、审计覆盖记录、设备测试记录和技术专题文档。保存项目事实与原始证据索引。
- **历史经验归档：** `CROSS_CONVERSATION_ENGINEERING_EXPERIENCE_ARCHIVE.md`。保存历史讨论脉络和待提炼线索，不替代正式知识条目。
- **原始验证证据：** Git commit、测试、CI Run/Job、Artifact、日志和设备记录。知识条目引用精确证据，不复制或改写成无来源的结论。

知识索引文件尚未建立时，登记册应将其标为“规划中/未建立”，不能把规划路径写成现有资产。创建后再登记其 Stable ID、状态、首批条目和来源证据。

## 19. 本轮资产登记补全记录（2026-12-23，A1）

- **范围：** 仅补全本登记册中的治理标准目录、通用/项目专属资产边界、经验迁移成熟度和知识库分层关系。
- **纳入资产：** 修复验收、测试证据分级、分支生命周期、经验学习预防、源码审计、长期项目连续性、讨论与决策捕获等标准。
- **未纳入为已存在资产：** `docs/knowledge/` 下五个规划中的知识索引；它们仍待后续批次创建与内容验收。
- **状态边界：** 本项目内已采纳的标准可标记 ACTIVE；没有其他项目的独立实施证据，因此不宣称任何新增规则已达到 `ADOPTED_OTHER_PROJECT` 或 `INDEPENDENTLY_VALIDATED`。
- **授权/副作用：** 本批只修改本登记册；不修改 runtime、tests、workflow、schema、build、deployment，不创建分支、不合并候选、不安装 APK、不执行真机或 Armbian 操作。
- **后续关系：** A2 建立结构化知识索引并收录经证实案例；A3 再更新 WS-ASSETS 工作线目标与跨项目验证跟踪。两批均需单独核对范围和证据。

## 20. 结构化经验知识索引建立记录（2026-12-23，A2）

本批将原规划中的五类知识索引正式建立于 `docs/knowledge/`：

| Stable ID | 资产路径 | 当前内容/状态 |
|---|---|---|
| KNOW-FAILURE-001 | `docs/knowledge/FAILURE_PATTERNS.md` | 已收录 FP-DF-001：UDP Listener 空闲固定超时周期唤醒，来源项目内 CONFIRMED。 |
| KNOW-DESIGN-001 | `docs/knowledge/DESIGN_RULES.md` | 已收录 DR-DF-001（事件唤醒/阻塞等待）和 DR-DF-002（测试独立性与证据边界）。 |
| KNOW-TEST-001 | `docs/knowledge/TEST_PATTERNS.md` | 已收录 TP-DF-001（E2 Listener 空闲阻塞/关闭唤醒）和 TP-DF-002（E3 双 Service 双向真实 UDP/持久 ACK）。 |
| KNOW-FIELD-001 | `docs/knowledge/FIELD_COMPATIBILITY.md` | 索引结构已建立；当前没有由本批证据支持的新现场/OEM 兼容条目。 |
| KNOW-REJECTED-001 | `docs/knowledge/REJECTED_APPROACHES.md` | 已收录 RA-DF-001：固定短 SO_TIMEOUT 轮询空闲 Listener。 |

**本批案例的证据锚点：**
- 来源候选 SHA：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`。
- E2 测试：`TrackingServicePrimaryListenerUdpLoopIntegrationTest.idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`。
- E3 测试：`TrackingServiceTwoInstanceUdpSessionIntegrationTest.twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession`。
- CI：Run #4228 / ID `51243691554`，tested SHA 与上述候选一致，8/8 jobs success。
- E3 边界：两个独立 Service 对象、身份和 SQLite 文件；真实双向 UDP 数据报；一个 ingress 使用测试持有的 UDP/8887 socket 并调用生产 authenticated handler。不是 E4 独立 OS 进程，也不是 E5 实体设备。
- Listener 证据只证明 E2 组件动态行为；未进行 CPU/能耗实测，不宣称零 CPU 或电量收益。

**知识质量与维护约束：**
1. 来源项目内 CONFIRMED 不等于跨项目 INDEPENDENTLY_VALIDATED；DR-DF-001/002 作为 GENERALIZED 候选规则，尚无其他项目采用或独立验证证据。
2. 双 Service 测试是测试模式和证据边界案例，不将其错误登记为缺陷模式；FAILURE_PATTERNS 仅登记有根因与修复证据的 FP-DF-001。
3. FIELD_COMPATIBILITY 保持“本批无新增已确认现场条目”，不得用 E2/E3 软件测试替代 E5/E6 设备证据。
4. 每条知识条目必须保持稳定 ID、根因/机制、适用范围、限制、精确测试与 CI 证据、关联条目和验证成熟度；更改来源实现后重新核对证据。
5. 本批只新增/修订 Markdown 知识索引及本登记册；不修改 runtime、tests、workflow、schema、build 或 deployment，不创建分支、不合并候选、不安装 APK、不执行真机/Armbian 操作。


## 21. WS-ASSETS A3：长期工程资产治理工作线登记（2026-12-23）

**工作线：** WS-ASSETS；P1；ACTIVE（持续性工作线）。A1–A3 初始建设批次完成，不代表资产治理工作线关闭。

### 21.1 范围扩展

WS-ASSETS 当前覆盖：
- 项目专属资产与可迁移通用工程资产的识别、分类和目录维护；
- 缺陷/审计漏检/测试失败/真机逃逸的学习复盘；
- 缺陷模式、设计规则、审计规则、测试模式、回归夹具、现场知识、失败方案和工程门禁；
- 项目内复用、跨项目映射采用、独立验证和拒绝采用记录；
- 生命周期复审、去重、合并、替代、退役和历史引用保护；
- 资产健康度、缺陷预防效果与门禁维护成本评价；
- 冷启动、对话校准、handoff、决策捕获和权威状态一致性。

### 21.2 生命周期与维护责任

资产类型使用适合自身的状态机。知识条目、规范、工具/门禁、原始证据不得被强行压成一个状态模型。至少区分：
- 内容状态（PROPOSED/CONFIRMED/ACTIVE/UNDER_REVIEW/DEPRECATED/SUPERSEDED 等）；
- 来源项目验证状态；
- 通用化成熟度；
- 跨项目采用状态；
- 独立验证状态。

每条正式资产必须能追溯 Stable ID、主路径、类别、owner（工作线/维护角色）、来源项目与版本、适用/排除范围、证据、关联测试/门禁、创建与最后复核日期、下次复核日期/触发器、替代/重复关系。未指定 owner 或无证据的内容不得升级为正式确认知识。

复审节奏：
- P0/P1 与真机逃逸：每个相关修复批次复核；
- 其他 ACTIVE 资产：至少每季度或里程碑复核；
- 来源代码/协议/测试/环境变化、证据失效、同类缺陷复发、目标项目拒绝或出现反例：即时复审。

### 21.3 去重、替代和历史保护

- 同根因复现优先追加 occurrence/evidence，不重复创建知识条目。
- 合并重复资产保留旧 Stable ID 的 redirect/merged-into 关系和历史引用。
- 替代资产必须标注 supersedes、原因、适用边界和迁移要求。
- 过时条目标记 DEPRECATED/RETIRED，不静默删除。
- 证据失效或来源实现变化时降级为待复核状态，不能沿用旧 CONFIRMED。
- 本登记册维护目录/关系；标准正文、知识条目、专题事实和原始证据分别保持唯一主记录。

### 21.4 跨项目迁移成熟度

沿用 §17 的成熟度阶梯，必须分别记录来源项目验证、通用化、目标项目采用和独立验证。独立验证要求另一个真实项目上下文中的独立证据；同一项目换分支/换环境不构成跨项目验证。目标项目拒绝、部分采用或验证失败均需保留理由和反馈。

**当前事实：**截至 A3，本项目已建立可迁移候选规则，但没有新增其他项目采用或独立验证证据；不得把 GENERALIZED 候选升级为 INDEPENDENTLY_VALIDATED。

### 21.5 效果评价指标

指标口径见 `WORKSTREAM_REGISTER.md` §22.7。当前初始基线统一为 NOT_MEASURED，不从文档条目数量推断质量改善。后续至少按适用性报告：
- 同类缺陷复发率和绝对复发数；
- 缺陷首次发现阶段分布及可前移问题比例；
- 已确认缺陷回归保护覆盖；
- 跨项目采用数与独立验证数（分开）；
- 到期未复审、证据失效、重复/无 owner 资产数量；
- 门禁耗时、维护成本、误报率及 CI 资源消耗；
- 修复验收与学习复盘闭环完整度。

### 21.6 A3 交付状态

- A1：本登记册结构与资产边界补全，见 §19。
- A2：五类结构化知识索引及首批证据条目，见 §20。
- A3：WS-ASSETS 目标、生命周期、责任、复审、迁移验证、退役去重和指标机制已写入 `WORKSTREAM_REGISTER.md` §22、`GOVERNANCE_MASTER.md` §3.83 和事件 `GOV-2026-12-23-21`。
- **工作线状态：** ACTIVE；建设批次完成，持续运行效果仍待后续 P0/P1 修复批次和里程碑数据验证。


## 22. ZL-03 资源准入与重复消息构建知识资产（2026-12-23）

本批新增以下稳定知识条目，来源审计与适用边界见 docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md：

| Stable ID | 类别 | 路径 | 状态/成熟度 | 来源证据 |
|---|---|---|---|---|
| FP-DF-002 | Failure Pattern | docs/knowledge/FAILURE_PATTERNS.md | Device Finder 内 CONFIRMED；生产修复 pending；通用化候选 | 生产 TrackingService 源码 + 12/21 长消息构建日志 |
| DR-DF-003 | Design Rule | docs/knowledge/DESIGN_RULES.md | 来源项目确认；GENERALIZED 候选，尚无跨项目验证 | ZL-03 资源准入审计 |
| TP-DF-003 | Test Pattern | docs/knowledge/TEST_PATTERNS.md | PROPOSED；测试方案已冻结，未实施 | ZL-03 服务级构建计数/旧版红灯方案 |
| RA-DF-002 | Rejected Approach | docs/knowledge/REJECTED_APPROACHES.md | CONFIRMED 为不采用的设计；生产代码仍待修复 | 完整 fragment builder 被用作入队校验的源码与现场成本证据 |

**边界：**本批没有新增设备/OEM兼容条目；没有其他项目采用或独立验证证据。FP-DF-002 证明的是重复工作机制，不证明 CPU/电量或系统安全服务告警因果。TP-DF-003 仍是待执行测试模式，不能登记为已通过测试。


## 23. ZL-03 Batch A 经验资产验证状态（2026-12-23）


**状态更新说明（2026-12-23）：** 本节 §23 的当前状态优先于 §22 的初始登记快照；§22 保留知识条目建立时的历史状态，不再代表当前验证进度。

| Stable ID | 本批状态 | 验证证据 | 未证明事项 |
|---|---|---|---|
| FP-DF-002 | 候选修复已验证；生产修复 pending | 旧版红灯 #4267；候选最终 CI #4273 | CPU/能耗、生产合并、真机 |
| DR-DF-003 | PROJECT_VALIDATED；GENERALIZED 候选 | 低成本 body/envelope admission + 逐目标构建计数 | 跨项目采用/独立验证 |
| DR-DF-004 | PROJECT_VALIDATED；GENERALIZED 候选 | route/build/attempt/ACK 状态分离；新 endpoint 不重置预算 | 跨项目采用/独立验证 |
| TP-DF-003 | PROJECT_VALIDATED，E3 | 短/长混合目标、旧版真实红灯、新版绿灯、Path A→B UDP | 独立进程、实体设备 |
| TP-DF-004 | PROJECT_VALIDATED，E2 | ACK prebuild/reservation 两种时序 | 真实网络跨设备竞态 |
| RA-DF-002 | 候选替代实现已验证 | 不再以完整 fragment builder 做 UI 入队校验 | 生产合并/部署 |

候选 HEAD：`bd45f12aa40428142f24af1d430aad684cda1dbb`；最终 CI #4273。旧版红灯 #4267。无其他项目采用或独立验证证据；无新增 FIELD_COMPATIBILITY 条目。详见 `docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。

## 24. ZL-03 Batch B 经验资产验证状态（2026-12-23）

| Stable ID | 本批状态 | 验证证据 | 未证明事项 |
|---|---|---|---|
| FP-DF-003 | PROJECT_CONFIRMED；候选修复通过 CI | 消息级5秒 wake 源码；候选逐目标 deadline/低频 fallback/timer owner；#4284 | 真机资源、CPU/能耗、Service timer E3 |
| DR-DF-005 | PROJECT_VALIDATED；GENERALIZED 候选 | per-target deadline、event-first、timer replace/cancel/generation | 跨项目采用/独立验证 |
| TP-DF-005 | PROJECT_VALIDATED，E2 + CI | 虚拟时间 planner、route recovery、source-contract、#4284 | 真实 Android wall-clock timer、DB扫描实测 |
| RA-DF-003 | 候选替代方案已验证 | 5秒全局 polling 被逐目标 deadline + 60秒 lost-ACK fallback 替代 | 真机/能耗 |

候选 HEAD：bacdec84dbf61071a044c6dcdbada4ec2dd6d220；CI #4284。无其他项目采用/独立验证证据；无新增 FIELD_COMPATIBILITY 条目。Batch B 不代表生产 runtime 已合并。

## 25. ZL-03 Batch C 经验资产验证状态（2026-12-23）

| Stable ID | 本批状态 | 验证证据 | 未证明事项 |
|---|---|---|---|
| FP-DF-004 | PROJECT_CONFIRMED；候选修复通过CI | 生产continuation源码、378片/143次现场记录、#4288 | 真实ACK→UDP E3、CPU/能耗 |
| DR-DF-006 | PROJECT_VALIDATED；GENERALIZED候选 | message×peer隔离、身份复核、有界TTL/LRU、Service clear | 跨项目采用/独立验证 |
| TP-DF-006 | PROJECT_VALIDATED，E2 + CI | 缓存单测、真实builder/HMAC decode、source contract、#4288 | 真实ACK continuation端到端、真机 |
| RA-DF-004 | CONFIRMED | 跨peer认证包共享被协议target identity约束拒绝 | 跨项目独立验证 |

候选HEAD：115451c1ca5c79b323ce59121bd9ffd14a7ee434；CI #4288。无其他项目采用/独立验证证据；无新增FIELD_COMPATIBILITY条目。Batch C不代表生产runtime已合并。

## 26. ZL-03 Batch D FileLogger I/O经验资产验证状态（2026-12-23）

| Stable ID | 本批状态 | 验证证据 | 未证明事项 |
|---|---|---|---|
| FP-DF-005 | PROJECT_CONFIRMED；候选修复CI通过 | 生产逐行write/cleanup源码、12/21 132,422 CHAT行、 #4298 | 实际syscall、设备I/O、CPU/energy |
| DR-DF-007 | PROJECT_VALIDATED；GENERALIZED候选 | bounded FIFO batch、caller轻量入队、低频cleanup、overflow marker | 跨项目采用/独立验证 |
| TP-DF-007 | PROJECT_VALIDATED，E2 + CI | batch open/flush/FIFO、async queue、rotation、retention tests、 #4298 | 持续过载、E4/E5、设备I/O |
| RA-DF-005 | CONFIRMED | 逐条flush/cleanup与无界队列风险已识别；替代方案通过CI | 跨项目独立验证 |

候选HEAD：`41af6b6f623171ed8ae487c341f566802aff999b`；CI  #4298。无跨项目采用/独立验证证据；无新增FIELD_COMPATIBILITY条目。Batch D不代表生产runtime已合并。


## 27. ZL-03 A–D 跨批次集成验证资产（2026-12-23）

- `TP-DF-008`：多批次累计/独立候选基线审计与文件级组合；在本项目由A/B/C累计候选+C/D文件路径差异验证。
- 集成证据：`integration/zl03-a-d-20261223` HEAD `5cadabf...`，CI #4299 8/8；23 files，+2,340/-250。
- 状态：PROJECT_VALIDATED（CI集成）；跨项目GENERALIZED待其他项目独立采用验证。
- 限制：CI不证明真机E4/E5、真实磁盘syscall、CPU/能耗或现场可靠性。

## 28. Android NetworkCallback 语义去重与稳定事件风暴验证资产（2026-12-24）

- **资产 ID：** EXP-ANDROID-NETWORK-CALLBACK-DEDUP-001。
- **问题模式：** 系统重复发送 onAvailable/onCapabilitiesChanged/onLinkPropertiesChanged；即使底层 LAN Path Set 未变化，仍可能反复枚举 Network/LinkProperties、重算 Path Plan、刷新 Listener/Transfer 资源。
- **设计模式：** 在 callback 入队前维护 bounded per-Network membership 与 path-relevant LinkProperties signature；只对 membership、IPv4 address/route 或 Network identity 的真实变化触发昂贵 reconcile。队列级 coalescing 仍保留，作为第二层保护。
- **边界：** 当前 Device Finder 只用 IPv4 socket path；IPv6-only、DNS、validation、signal-strength 等无关变化不触发 IPv4 LAN path enumeration。VPN 从/到 Wi-Fi LAN membership 的切换必须触发；新 Network 即使同 interface/IP 也视为新 epoch；旧 Network late loss 不得清除新 Network 状态。
- **有界性：** 每类缓存最多 32 个 Network；无 timer、worker、socket 或持久状态。
- **回归模板：** 10,000 次稳定 capabilities/link callbacks 只能产生一次有效 refresh decision；另覆盖 gateway-only route change、IPv6-only change、VPN membership、STA overlap、same-tuple Network replacement、late loss、cache bound。
- **项目验证：** integration/device-finder-mainline @ 4be58cfd9d21664922e1e45403bc350f9ea50192；Build #4541 Attempt 3 10/10 Jobs；E4 Gate1 #55 通过。此前 Attempt 1/2 的 topology smoke 无 wlan0 IPv4 失败保留在事件记录中；Attempt 3 通过。跨项目 GENERALIZED 候选，尚无其他项目独立采用证据。
- **迁移限制：** 只有在目标项目确认 path-relevant fields、transport model、IPv4/IPv6 socket scope 和 callback lifecycle 后才可复用；不能机械复制本项目 IPv4-only signature。

**状态：** PROJECT_VALIDATED / GENERALIZED_CANDIDATE / CROSS_PROJECT_ADOPTION_UNVERIFIED。