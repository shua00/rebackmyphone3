# 双仓库文档总目录与权威性登记（P4-18）

> 本目录统一说明生产仓库与测试仓库文档的名称、用途和权威边界。它是跨仓库导航，不替代生产 GOVERNANCE_MASTER 当前状态，也不授予任何实施、合并或同步权限。
>
> 盘点基准：生产 shua00/rebackmyphone3 / feature/lan-p2p-v2-only / 4e1ea639c86b3c20b24c4a6fc365ed1381c97f6b；测试 shua00/rebackmyphone3test / test/ts-net-01-p0-ingress-lease-20261205 / b249b99b2ebd41f4360117477e6614497500f333。文件树完整性：两边 Git Tree 均 truncated=false。恢复时重新核验 HEAD；此处 SHA 是目录生成时的快照。
>
> 目录规则：生产治理文档是全项目状态与生产事实权威；测试仓库保存隔离候选、测试过程和验证证据。相同路径不同 Blob 时按用途和声明分别保留，不以“同名”推定应覆盖。

## 1. 双仓库文档统计

| 项目 | 生产仓库 | 测试仓库 |
|---|---:|---:|
| Markdown（目录生成前基准） | 60 | 54 |
| TXT | 5 | 5 |
| 文档路径总数（含依赖 TXT） | 65 | 59 |
| docs/ 下 Markdown/TXT 路径（目录生成前基准） | 59 | 53 |

- 同名文档路径 56：当前同 Blob 41、不同 Blob 15；仅生产 10、仅测试 3。P4-17 基准时 20 份差异文档中，P4-18 已通过有限免责声明/章节修正使其中 5 份内容 Blob 对齐。
- 全仓库同路径比较：302 个共同文件路径，其中同 Blob 266、不同 Blob 36。代码/测试/构建配置差异不属于文档同步范围。
- 上述统计是目录生成前的文件树基准；本目录本身新增到生产仓库后，生产当前比基准多 1 份 Markdown（当前 61 Markdown + 5 TXT，docs/ 路径 60 项），测试仍为 54 Markdown + 5 TXT（docs/ 路径 53 项）。本目录不把自身列为目录条目。
- 生产与测试分别维护 README；生产 README 是生产仓库目录入口，测试 README 是隔离仓库目录入口。P4-17 时两边分别有 68/62 个相对链接；P4-18 接入目录后当前分别为 70/62 个相对链接，目标均存在。包含外部跨仓库链接时，当前 README 链接总数分别为 73/65。

## 2. 阅读与权威规则

1. **全项目当前状态、阶段、优先级、授权和接续：** 先读生产仓库 GOVERNANCE_MASTER.md。
2. **生产分支关系、PR、历史候选：** 读生产仓库 REPOSITORY_BRANCH_REGISTER.md；该文件是快照，操作前重新查询 GitHub。
3. **生产专题架构、风险和实施证据：** 读生产仓库对应专题文档。
4. **隔离候选的实际代码 SHA、CI Run 和测试报告：** 读测试仓库 TEST_EVIDENCE_REGISTER.md 及对应专题报告。
5. **历史审计/仿真报告：** 只证明文档标注的基线和范围，不自动代表当前源码、真机行为或产品状态。
6. **TODO/backlog：** 不等于执行授权；不因目录整理改变任何 checkbox。

## 3. docs/ Markdown 文件目录（按相对路径排序）

| 文档 | 用途 | 仓库/权威边界 |
|---|---|---|
| [AUTOMATED_SIMULATION_ENGINEERING_PRACTICE.md](AUTOMATED_SIMULATION_ENGINEERING_PRACTICE.md) | 2026-11-30 LAN P2P T1—T5 仿真试点复盘与长期工程实践规范；不代表当前项目阶段或生产授权。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [AUTOMATED_SIMULATION_TESTING_GUIDE.md](AUTOMATED_SIMULATION_TESTING_GUIDE.md) | 仿真测试定位、模型质量、生产代码测试映射、三层验证、CI 纪律和推广原则。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [CROSS_CONVERSATION_ENGINEERING_EXPERIENCE_ARCHIVE.md](CROSS_CONVERSATION_ENGINEERING_EXPERIENCE_ARCHIVE.md) | 跨轮对话工程经验与专业建议归档：沉淀主动工程辅助、诊断/自动化测试、版本管理、开源项目参考、厂商查找设备思路及 TR-069/1069 讨论；严格区分原对话观点、外部事实、推断和待核验事项。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [DOCUMENT_AUDIT_REGISTER.md](DOCUMENT_AUDIT_REGISTER.md) | 双仓库专题文档状态与引用审计登记册；记录冲突、旧基线、权威边界和后续逐批审计状态；首轮并未逐段审查全部文档 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [DOCUMENT_INVENTORY_2026-12-08.md](DOCUMENT_INVENTORY_2026-12-08.md) | P4-16 生产/测试仓库 Markdown 文件树、Blob SHA、同名差异和独有文档快照；只证明文件身份，不代表内容审计完成 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md](DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md) | P4-17 最新文件树与 Blob 差异快照；记录生产/测试工作分支文档数量、同名差异和独有文档。它证明文件身份，不替代内容审计。 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [README.md](README.md) | `docs/` 文档索引与推荐阅读顺序；生产/测试分别维护，生产 README 指向生产治理总控，测试 README 仅作隔离文档导航。 | 两仓库均存在、同名不同 Blob；按仓库范围阅读，不整文件覆盖。 |
| [FILE_TRANSFER_MODES_AND_REMOTE_POLICY.md](FILE_TRANSFER_MODES_AND_REMOTE_POLICY.md) | 文件传输双模式、远程策略、授权和恢复边界的项目级产品/架构契约；覆盖 Android、Rescue2、Server2。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [GENERAL_RUNTIME_LOG_REVIEW_TODO.md](GENERAL_RUNTIME_LOG_REVIEW_TODO.md) | 非 P2P 运行日志观察、分析和后续 TODO；登记问题不代表已经实施或验证修复，日志对应旧构建时不得直接推断当前版本。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [2026-12.md](GOVERNANCE_EVENTS/2026-12.md) | 按日期记录治理决策、授权、证据和范围边界；属于事件历史，不替代 GOVERNANCE_MASTER 当前状态 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [GOVERNANCE_MASTER.md](GOVERNANCE_MASTER.md) | 全项目唯一权威当前状态、专题总表、当前任务、授权/验证/交付状态和恢复步骤 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [IPMSG_ANDROID_APK_REVERSE_ENGINEERING.md](IPMSG_ANDROID_APK_REVERSE_ENGINEERING.md) | IPMsg 双 APK 静态逆向、样本证据等级、公开协议/Android 实现交叉参考、V2 适配结论及历史状态边界；不替代动态抓包或当前实现验收。 | 生产版已合并原参考研究文档；测试仓库对应副本在本批同步收敛。 |
| [IPMSG_CLONE_1.1.11_REFERENCE_ANALYSIS.md](IPMSG_CLONE_1.1.11_REFERENCE_ANALYSIS.md) | IPMessenger Clone 1.1.11 APK 静态参考分析；不是运行时抓包或真机行为验证报告。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT.md](LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT.md) | 2026-11-27 多 Listener 运行时历史审计快照；后续状态以 LAN P2P 最新专题记录和生产治理总控为准，不将当时“尚未接入”描述外推为当前状态。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_ACCEPTANCE_MATRIX.md](LAN_P2P_ACCEPTANCE_MATRIX.md) | 项目完整验收矩阵，定义必须保留的验收项目和证据门槛。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_AP_DUAL_LISTENER_DESIGN.md](LAN_P2P_AP_DUAL_LISTENER_DESIGN.md) | AP/local-interface 候选路径的 BROADCAST_INGRESS 与 UNICAST 设计边界；不等同于当前 Secondary Unicast Listener 状态或实施授权。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_ARCHITECTURE_DECISIONS.md](LAN_P2P_ARCHITECTURE_DECISIONS.md) | 记录 LAN P2P 技术方案对比、选择理由和边界，便于理解架构决策。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_CI_RESOURCE_BASELINE_2026-11-30.md](LAN_P2P_CI_RESOURCE_BASELINE_2026-11-30.md) | T1—T16 LAN P2P 仿真 CI 耗时、跨平台测试数、Artifact 大小与资源指标可得性记录；明确设备级 CPU/内存/电量和真实流量仍不可得。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_EVENT_DRIVEN_RECOVERY_TEST_BASELINE.md](LAN_P2P_EVENT_DRIVEN_RECOVERY_TEST_BASELINE.md) | 事件驱动恢复的测试基线与观测设计；阅读时注意文档内标注的审计快照和未执行事项。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_REAL_DEVICE_ACCEPTANCE_PLAN.md](LAN_P2P_REAL_DEVICE_ACCEPTANCE_PLAN.md) | 真机验收计划，描述设备、网络拓扑、步骤、观测与记录要求；当前计划文档不代表真机测试已经执行。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_RELIABLE_DELIVERY_DESIGN.md](LAN_P2P_RELIABLE_DELIVERY_DESIGN.md) | LAN P2P V2 可靠消息投递设计基线，描述目标、非目标、协议与可靠性机制。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_SIMULATION_DEFECT_LEDGER.md](LAN_P2P_SIMULATION_DEFECT_LEDGER.md) | T1—T16 历史缺陷与证据台账；区分生产、模型、测试、环境问题，不替代当前 Stage 0 六条审计线风险登记。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE.md](LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE.md) | 三节点仿真器在 Windows、Linux/macOS 与 Docker 的统一运行命令、依赖边界和已验证/未验证环境矩阵；运行指南不等于所有平台均已实测。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_SIMULATOR_PHASE_REVIEW_2026-11-30.md](LAN_P2P_SIMULATOR_PHASE_REVIEW_2026-11-30.md) | T1—T16 阶段复盘：覆盖成果、缺陷修复证据、未决风险、CI 结果、资源边界与下一阶段建议。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_SIMULATOR_PRODUCTION_TRACEABILITY.md](LAN_P2P_SIMULATOR_PRODUCTION_TRACEABILITY.md) | 2026-12-01 T1—T16 仿真/生产/Android 自动化/真机证据追踪快照；不覆盖后续全部 Stage 0 审计线。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_SIMULATOR_RISK_GRAPH.md](LAN_P2P_SIMULATOR_RISK_GRAPH.md) | T1—T16 / R-03 / R-06 / R-08 历史风险图谱快照；当前全局风险和 Stage 0 状态以生产治理总控及当前专题风险台账为准。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_THREE_NODE_SIMULATION.md](LAN_P2P_THREE_NODE_SIMULATION.md) | T1—T16 三节点确定性模型与历史场景记录；不等于当前 TS-NET-01 全量验收或 Stage 0 Exit。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_TODO.md](LAN_P2P_TODO.md) | 未完成事项、后续优先级与验收门槛；任务状态应随实施更新。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_TODO_AUDIT_MAP.md](LAN_P2P_TODO_AUDIT_MAP.md) | 574 项 LAN P2P TODO 的 65 个主分组映射、证据层级和逐项审计状态；不改变 checkbox，也不授权 backlog 实施 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [LAN_P2P_V2_CONTINUITY_AUDIT.md](LAN_P2P_V2_CONTINUITY_AUDIT.md) | 特定提交范围内的 V2 接续一致性审计报告；属于有明确快照边界的历史审计证据，不等同于当前 HEAD 全量审计。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md) | LAN P2P 专题阶段结果、问题记录、提交/CI 证据；包含候选 PR #9 的双服务真实 UDP/独立 SQLite/ACK 丢失重发与旧 Path ACK 隔离证据；不是全项目跨对话接续入口。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md](R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md) | R-Discovery 网络发现资源审计快照；记录 Path Snapshot/Listener/Dispatch/Outbox 恢复证据、服务级 UDP/SQLite 集成门禁和仍未达到真机准入的缺口。 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [LAN_P2P_V2_PERFORMANCE_AND_ADAPTER_POLICY.md](LAN_P2P_V2_PERFORMANCE_AND_ADAPTER_POLICY.md) | 多网络路径、STA/AP 适配和性能成本约束；强调复杂拓扑能力不能损害普通单路径场景。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [PRODUCT_IDEAS_AND_REQUIREMENTS_BACKLOG.md](PRODUCT_IDEAS_AND_REQUIREMENTS_BACKLOG.md) | 长期产品构想与需求候选池：保存零散想法、使用场景、远程任务、自动升级、网络感知、通信、多媒体、定位、设备兼容性等方向；每条记录标注状态，未核实实现情况不视为已完成，也不自动构成开发授权。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md](PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md) | 项目级长期工程方法体系与讨论档案：保存工程原则、设计红线、风险图谱、模型校准、证据分级、缺陷闭环及跨对话讨论；新增 R-08 多目标收件人语义、目标级 ACK/dispatch 锁范围、R-06 Secondary Listener 生命周期，以及第 41 节“先隔离验证、后同步生产”的项目级强制交付原则。适用于整个项目，不限于 LAN P2P。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [PROJECT_WIDE_EVENT_DRIVEN_LOW_RESOURCE_DESIGN_PRINCIPLES.md](PROJECT_WIDE_EVENT_DRIVEN_LOW_RESOURCE_DESIGN_PRINCIPLES.md) | 项目级低资源、事件驱动、可靠通信设计原则；适用于 Android、Python 服务、LAN P2P、Rescue2/Server2 及后续模块。属于架构原则，不是实现完成声明。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [PROJECT_WIDE_MINIMUM_COMPLEXITY_MODULARITY_AND_CODE_EFFICIENCY_ARCHIVE.md](PROJECT_WIDE_MINIMUM_COMPLEXITY_MODULARITY_AND_CODE_EFFICIENCY_ARCHIVE.md) | 跨项目最小必要复杂度、模块化、复用/抽象决策、状态与资源所有权、重构安全、任务前中后审查及工程资产持续改进方法；V1.0 方法基线，需经真实任务渐进验证。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [PROJECT_WIDE_SOFTWARE_FOOTPRINT_AND_COMPLEXITY_OPTIMIZATION.md](PROJECT_WIDE_SOFTWARE_FOOTPRINT_AND_COMPLEXITY_OPTIMIZATION.md) | 跨项目可迁移的软件体积、代码规模、结构复杂度、运行资源、构建成本与维护成本持续优化规范；定义质量红线、基线/预算、每批审计、专项审计和验证闭环。属于长期方法规范，不代表优化已实施。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [REPOSITORY_BRANCH_REGISTER.md](REPOSITORY_BRANCH_REGISTER.md) | 生产/测试两个仓库全部 27 个分支的 HEAD、共同祖先/独有提交、CI、PR、保留/历史/待修复分类；只作盘点快照，不执行分支清理 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [RESCUE2_DIAGNOSTICS_ARCHIVE.md](RESCUE2_DIAGNOSTICS_ARCHIVE.md) | Rescue2 诊断阶段成果封存记录，保留历史结论、快照和后续 TODO；封存不代表功能完成或代码已从主线移除。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT.md](RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT.md) | Rescue2 RDS 仿真契约：记录任务/同意/Probe/报告批次语义、JSONL 事件轨迹、故障场景和不变量；历史实现状态已在后续章节更新，不能将其视为远程诊断产品规格。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md](RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md) | Rescue2 诊断任务生命周期与批次回传的只读仿真可行性审查；明确适合建模的状态、未接通的远程 Transport、风险线索及分阶段试点边界，不代表恢复远程诊断开发。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_RDS0_OPEN_DECISIONS.md](RESCUE2_RDS0_OPEN_DECISIONS.md) | Rescue2 RDS-0 架构决策与实施状态记录：保留原始建议，并逐项记录已实施方案、CI 证据和未解决的跨进程/恢复边界；不是远程诊断启用授权。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_RDS1_REFERENCE_MODEL.md](RESCUE2_RDS1_REFERENCE_MODEL.md) | Rescue2 RDS-1 仿真试点实施与收尾记录：汇总 C01—C13 场景、Python 参考模型、JSONL fixtures、Robolectric/SQLite 适配器测试、CI 证据和未验证边界；本轮停止扩展，进入缺陷集中修复与回归总结。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_RDS_C02_SQLITE_INTAKE_DESIGN.md](RESCUE2_RDS_C02_SQLITE_INTAKE_DESIGN.md) | C02 Replay + Consent 单库事务、旧 SharedPreferences 迁移、信任撤销边界与故障注入验收矩阵；代码级缺陷修复与自动化验收已完成，真实设备/跨进程/Transport 边界仍未验证。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_RDS_DEFECT_LEDGER.md](RESCUE2_RDS_DEFECT_LEDGER.md) | RDS C01—C13 生产缺陷、测试问题、环境失败与预期边界的逐项归因台账，含根因、修复提交、回归证据和未关闭风险。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_RDS_ENABLEMENT_CHECKLIST.md](RESCUE2_RDS_ENABLEMENT_CHECKLIST.md) | 远程诊断未来启用前的自动化证据、真机/真实网络验证、安全审查、配置/权限/回滚门槛；清单不是启用授权，远程 Transport 当前继续封存。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [RESCUE2_RDS_SIMULATION_PILOT_SUMMARY.md](RESCUE2_RDS_SIMULATION_PILOT_SUMMARY.md) | RDS 仿真试点范围、C01—C13 覆盖与生产缺陷归因、集中修复成果、CI 证据、未验证风险和停止条件的总总结；严格区分模型、Android 自动化与真机证据。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [TEST_EVIDENCE_REGISTER.md](https://github.com/shua00/rebackmyphone3test/blob/test/ts-net-01-p0-ingress-lease-20261205/docs/TEST_EVIDENCE_REGISTER.md) | 跨专题隔离候选、实际被测代码 SHA、当前分支 HEAD、精确 Actions Run 和后续文档变更对照；用于查验证据，不覆盖生产总控或生产授权。 | 仅测试仓库；隔离证据/测试专题报告，不代表生产实现或生产验收。 |
| [TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md) | TrackingService 单文件审计风险台账：记录生命周期、资源及 TS-DB-01～07 数据库风险/审计/验证状态，区分静态结论、隔离 CI 与设备证据。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md) | 早期实施进度摘要与历史提交锚点；当前状态/接续入口以治理总控为准，逐批动态证据以风险台账为准。 | 两仓库均存在；生产版为压缩后的历史索引，测试版保留独立隔离摘要，不整文件覆盖。 |
| [TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md](TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md) | TrackingService 及其内部组件的状态、线程、执行器、回调、Socket、锁、计时任务和持久化资源所有权契约；为未来功能模块提供安全接入边界。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [TRACKING_SERVICE_STABILITY_GOVERNANCE.md](TRACKING_SERVICE_STABILITY_GOVERNANCE.md) | TrackingService 长期核心基座稳定性原则与阶段路线；其中 P0 状态、阶段表和 HEAD 为历史快照，当前状态/授权以 GOVERNANCE_MASTER 为准。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [TS_DB_06_STORAGE_PRESSURE_VALIDATION.md](https://github.com/shua00/rebackmyphone3test/blob/test/ts-net-01-p0-ingress-lease-20261205/docs/TS_DB_06_STORAGE_PRESSURE_VALIDATION.md) | TS-DB-06 Android LanChatStore 隔离压力验证报告；属于测试仓库证据，不覆盖 Python DB，不是生产仓库文件，也不代表真机验收。 | 仅测试仓库；隔离证据/测试专题报告，不代表生产实现或生产验收。 |
| [TS_DB_07_RETENTION_POLICY_DESIGN.md](TS_DB_07_RETENTION_POLICY_DESIGN.md) | TS-DB-07 Python Outbox 容量/TTL 专题：200 条/8 MiB/7 天 TTL 隔离候选与 CI 证据（Run 46855931048，8/8 Jobs）；当前等待 Draft PR #2 独立审查。Inbox 去重、Peer 身份、终态历史、SQLite 空间维护只登记风险，不属于本专题；生产代码未修改。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [TS_LC_01_02_REGISTRATION_DESTROY_RACE.md](TS_LC_01_02_REGISTRATION_DESTROY_RACE.md) | TS-LC-01/02 系统回调、常规定位与单次定位监听注册/销毁竞态的测试仓库隔离候选、自动化测试、CI 证据及生产同步边界；不代表生产代码已同步或真机验收完成。 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md](https://github.com/shua00/rebackmyphone3test/blob/test/ts-net-01-p0-ingress-lease-20261205/docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md) | 测试仓库专用证据：P0-1～P0-5 Listener Harness 仍绑定 SHA 07aadce / Run 47982911095；P4-15 shutdown 服务级候选绑定 SHA 0cc3a89 / Run 48027387023（7 Jobs success、Android Build skipped、Python 659 tests / 1 skipped），覆盖双 SIGTERM、活动 HTTP、Recovery Worker、Server2 bind/SQLite lock 与 Dispatcher Socket 关闭。Listener rebind 与 Armbian systemd 仍未验收；不代表生产修复、真机或 Stage 0 已通过。 | 仅测试仓库；隔离证据/测试专题报告，不代表生产实现或生产验收。 |
| [TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md) | TS-NET-01 P0 专项权威计划：统一网络控制面审计、Android/Python 路径协同、阶段门槛与证据；阶段0仍为只读审计，不代表实现完成。 | 仅生产仓库；治理/生产权威或生产专题记录，不复制到测试仓库作为状态权威。 |
| [UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md](UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md) | 统一网络感知、自适应路由、路径验证与失效恢复的项目级架构目标；按阶段实施。 | 生产版为架构权威；测试版保留镜像/授权免责声明。 |
| [DEFECT_LEDGER_TEMPLATE.md](engineering-assets/DEFECT_LEDGER_TEMPLATE.md) | 缺陷分类、根因、修复、生产回归、CI/真机证据及关闭审查的统一台账模板。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [SIMULATION_RESOURCE_METRICS_TEMPLATE.md](engineering-assets/SIMULATION_RESOURCE_METRICS_TEMPLATE.md) | 仿真分阶段耗时、CI 排队、CPU/内存、测试吞吐和跨环境成本的统一采集模板。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |
| [main-activity-flow.md](main-activity-flow.md) | MainActivity 首装引导流程、状态字段和防死循环机制说明，帮助理解对应 Android 页面流程。 | 两仓库均存在；同名不同 Blob 时按文档职责区分，不整文件覆盖。 |

## 4. 仓库根目录历史文档入口（位于 docs/ 之外）

| 文档 | 用途 |
|---|---|
| [ADB_Debug_Cheatsheet.txt](../ADB_Debug_Cheatsheet.txt) | 历史 ADB 调试命令速查表；包名/TrackingService 入口与当前 applicationId/Manifest 匹配，但 Manifest 声明 `TrackingService exported=false`，ADB shell 是否能启动该服务尚未真机验证；该表包含会改服务器/配置 URL、上传/清理日志、发送真实紧急短信、清空消息历史、播放警报、触发定位/报告、修改运行时配置、重启 UDP Listener 的 Service action；还包含 `pm clear` 清应用数据、切换 Wi-Fi/移动数据、改变勿扰模式和组件状态的 ADB 命令。它不是只读命令清单，执行前必须逐项核对参数/目标并取得明确授权。 |
| [CHANGELOG.txt](../CHANGELOG.txt) | 历史版本变更日志，当前收录至 v8.66（2026-11-25）；不代表当前分支或 APK 版本。 |
| [Guide.txt](../Guide.txt) | 历史源码/部署快照；含旧测试 IP 与历史 server endpoint，执行前必须核对实时源码/部署配置；密钥字段只能保留占位符，不得写入真实密钥。 |
| [RESCUE2_RDS1_REFERENCE_MODEL.md](../RESCUE2_RDS1_REFERENCE_MODEL.md) | 仓库根目录兼容入口；为根目录解析已将 3 个相对链接改为 docs/ 前缀，因此不再与 docs/ 规范版本同 Blob。生产/测试根目录副本彼此同 Blob；规范阅读入口仍优先使用 docs/ 下文件。 |

## 5. 非文档依赖清单

| 文件 | 用途 |
|---|---|
| [requirements-lan-p2p.txt](../requirements-lan-p2p.txt) | LAN P2P Python 依赖清单；不是项目说明文档。 |
| [requirements-rescue2-admin.txt](../requirements-rescue2-admin.txt) | Rescue2 管理端 Python 依赖清单；不是项目说明文档。 |

## 6. 维护约束

- 新增、重命名、移动或废弃文档时，同一批次更新生产 README、测试 README（若适用）和本目录。
- 文档内容状态变化时更新用途/权威性说明；不要只更新文件数量。
- 不复制整份生产专题文档覆盖测试同名差异；仅同步经过核验的免责声明、历史快照边界或明确的结构修正。
- 任何分支删除、PR 合并、生产同步、协议/schema/运行时代码修改均须另行审查和授权。
- P4-19 仍需完成专题文档内部相对链接、锚点和外部引用的全量检查；README 链接路径通过不等于所有文档引用已通过。

 
- 2026-12-11：第三阶段统一验收记录已追加至实施进度、治理主文档和 R-DISCOVERY 专题审计。Run #3066（8/8 Jobs）通过；当前服务级证据与未完成的真机/连续端到端门禁以这三份文档的 2026-12-11 记录为准。PR #9 仍为隔离候选，未经授权不得合并。
