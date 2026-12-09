# 双仓库专题文档状态与引用审计登记册

> 审计批次：P4-01（首轮只读盘点与冲突登记）
> 盘点快照：生产仓库 `shua00/rebackmyphone3` / `feature/lan-p2p-v2-only`，文档整理前基线 `0c4de89afa20662c7231c425ff1851a43cd9b94d`；测试仓库 `shua00/rebackmyphone3test` / `test/ts-net-01-p0-ingress-lease-20261205`，文档整理前基线 `c3c9f546c7cddf1d66b3e5f763190c9cd676f0b9`。
> 当前审计登记提交前生产文档 HEAD 为 `fc413bbb806ae0f828ceeaee9adfb42029346559`，测试文档 HEAD 为 `0886fb85fd0429e03cfea428e179cde291d2e873`。这些是本批快照，不是永久实时值。
> **范围边界：** 本登记册记录文档治理问题，不是生产代码审计结论。生产运行时代码、生产测试、协议、数据库结构、依赖和 workflow 均保持只读。

## 1. 审计范围与完成度

| 项目 | 生产仓库 | 测试仓库 |
|---|---:|---:|
| `docs/` 根目录 Markdown 文件（当前快照） | 53 | 51 |
| `docs/engineering-assets/` 模板 | 2 | 2 |
| 本轮确认的 Markdown 文档资源总数（含模板） | 56 | 53 |
| README 内部 Markdown 引用 | 64 | 62 |

两份 README 中指向 `engineering-assets/` 的两个模板均实际存在，不属于失效链接。首轮已检查两个索引、治理总控、TS-NET-01 计划与隔离报告、测试证据登记册、TrackingService 风险/进度文档、LAN P2P 进度/TODO、多 Listener 历史审计、统一网络架构和分支登记册。

**尚未完成：** 以上数量是文件清单盘点，不代表 107 份资源均已逐段审查。参考研究、历史归档、RDS 专题、产品需求档案、仿真报告和其余专题文档仍需分批审阅。当前不删除、不重命名、不批量重写历史文档。

## 2. 已登记问题

| ID | 严重度 | 文档/位置 | 发现 | 处理建议 | 状态 |
|---|---|---|---|---|---|
| DOC-001 | 高 | 测试仓库 `docs/LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 第 3、9–10 行 | 原文曾称自己是“跨对话恢复工作的权威进度索引”，并把仓库/分支标成生产仓库和生产权威分支；与测试仓库 README 的隔离证据定位冲突 | 已将文档身份明确为测试仓库隔离分支的专题技术记录，生产全局状态指向生产 `GOVERNANCE_MASTER.md` | CLOSED（测试文档提交 `9aa934b`） |
| DOC-002 | 高 | 测试仓库 `docs/LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 第 7–18 行及后续旧交接段 | 原文把 2026-11-29 旧 HEAD/CI 描述为“当前实时交接” | 已改为“历史生产代码基线快照”，旧 SHA/Run 保留为历史证据；当前测试分支 HEAD 以 GitHub 实时事实为准 | CLOSED（测试文档提交 `9aa934b`） |
| DOC-003 | 中 | 生产与测试仓库 `docs/TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md` | 原台账把 `684d65c...` 标成“当前复核 HEAD”；经直接读取 `684d65c...` 与当前生产分支的 `TrackingService.java`，两者 Blob 均为 `8be30a...`，确认单文件内容未变；同时核对了 LanChatStore、ChatActivity 及 Python Outbox 相关入口文件 Blob。测试分支当前 TrackingService/LanChatStore/Python 入口文件 Blob 则已不同 | 已将 HEAD 标为历史审计快照，补充当前生产 Blob 一致性复核；生产台账正文也明确各子审计 HEAD 均是各自时点快照。测试仓库副本已标为历史快照，并注明测试分支源文件已不同；生产台账仍不证明调用方、测试或运行时行为 | CLOSED（生产复核 + 双仓库文档标注）|
| DOC-004 | 中 | 测试仓库 `docs/TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md`、`docs/TS_DB_07_RETENTION_POLICY_DESIGN.md` 与索引 | 测试副本保留 12-01/12-02 的旧阶段状态；曾把 TS-DB-07 整体写成只读设计，未区分 Python Outbox 子候选已通过隔离 CI | 已将测试进度文档标为历史记录，更新 TS-DB-07 子候选/整体策略状态，并修正测试 README 对两份文件的描述。生产进度文档保留其生产专题记录，当前总状态仍以治理总控为准 | CLOSED（测试文档提交 `f48f2cd`、`ce71b62`、`7c18db6`、`df4218a`、`9d57f77`、`5b89a43`）|
| DOC-005 | 中 | 生产与测试仓库 `docs/LAN_P2P_TODO.md` | 原文 2026-12-01 更新日期及 backlog 项可能被误读为当前执行顺序/授权；各项勾选尚未逐条与 12-08 总控核对 | 已更新治理边界说明：明确其为长期 backlog，Stage 0 未退出前生产只读，退出后先 Framework Design Freeze；两仓库 README 同步澄清。并将 2026-11-27 的“剩余 4 批”估算、2026-11-27 优先级和 2026-11-26 批次状态明确标为历史快照。574 个 checkbox 尚未逐项按当前 SHA/CI/真机证据复核 | IN_PROGRESS（边界已澄清，条目审计未完成） |
| DOC-006 | 低 | 生产/测试 README 对 `LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT.md` 的索引描述 | 报告本身已标明 2026-11-27 历史快照，但索引描述未突出其时间边界 | 已在生产与测试 README 中标注为 2026-11-27 历史审计快照，并说明后续状态应看较新的专题记录/生产总控；保留原报告 | CLOSED |
| DOC-007 | 低 | 生产 `docs/LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` | 顶部 2026-11-29 基线和“当前实时交接”措辞容易被误读为当前 HEAD | 已将首部标为历史生产代码基线快照，并说明文末专题记录更新至 2026-12-08；旧 CI/SHA 保留为历史证据，当前全局状态仍以治理总控为准 | CLOSED（生产进度文档提交 `fd713e6`） |
| DOC-008 | 已核实 | 两仓库 `docs/README.md` 与 `docs/engineering-assets/` | README 的两个模板链接均有对应文件；首轮链接扫描出现的两个“缺失”只是因为模板位于子目录 | 无需修复；递归核对已确认资源存在 | CLOSED |\n| DOC-009 | 低 | 生产仓库根目录 `RESCUE2_RDS1_REFERENCE_MODEL.md` 与规范入口 `docs/RESCUE2_RDS1_REFERENCE_MODEL.md` | 两份 297 行副本仅第 3 行不同：根目录副本包含 RDS 缺陷台账链接，`docs/` 规范入口遗漏该链接 | 已将 `docs/` 规范入口第 3 行对齐根目录副本；两者 Blob SHA 均为 `ee2a8d0f9b83b198f52628671a0f74a72763236b`。同时核对两仓库 7 份 RDS 核心文档内容/Blob 一致 | CLOSED（提交 `e277776`） |

## 3. 已确认一致的关键治理事实

1. 生产 `GOVERNANCE_MASTER.md` 明确是全项目当前状态唯一权威入口；生产 README 和测试 README 对生产/测试文档职责的边界基本一致。
2. 生产总控、TS-NET-01 专项计划、测试仓库 Python Listener 审计报告和测试证据登记册均明确：Stage 0 为 `IN_PROGRESS / NOT PASSED / NOT EXIT`，TS-NET-01 Python Harness 子批完成不等于 TS-NET-01 整体完成或 Stage 0 Exit。
3. Python Harness 代码 SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6` 对应 Run `47982911095`：7 Jobs success，Android Build skipped（路径过滤）。不得将 skipped 描述为 Android Build passed。
4. 测试仓库的 Harness 报告已区分 Harness 代码 SHA、报告/分支文档 HEAD 和固定生产 Baseline；该 SHA 语义应继续保持。
5. 分支登记册明确是 2026-12-08 盘点快照，不是实时分支状态；没有发现本批需要删除或合并分支的理由。

## 4. 审计处理规则

- 先登记冲突，再按文档层级、适用仓库、快照日期、基线 SHA/Blob、CI Run 和真实代码证据决定修正方式。
- 历史审计报告不因过期而删除；应明确快照边界并链接后续证据。
- 测试仓库文件不得自称生产或全项目权威；测试通过不得写成生产验收。
- 不以更新时间新旧单独裁决冲突；必须核对适用范围与证据。
- 每次修正文档前重新读取目标分支 HEAD 和文件 Blob SHA；同一批只做必要的 Markdown 文档修改，并同步更新索引/治理事件。
- 本登记册完成不代表 Stage 0 退出，也不授权生产代码修改或隔离代码同步。

## 5. P4-02：RDS 文档交叉核对（2026-12-08）\n\n已核对生产与测试仓库以下 7 份 RDS 文档：`RESCUE2_RDS0_OPEN_DECISIONS.md`、`RESCUE2_RDS_C02_SQLITE_INTAKE_DESIGN.md`、`RESCUE2_RDS_ENABLEMENT_CHECKLIST.md`、`RESCUE2_RDS_DEFECT_LEDGER.md`、`RESCUE2_RDS_SIMULATION_PILOT_SUMMARY.md`、`RESCUE2_RDS1_REFERENCE_MODEL.md`、`RESCUE2_DIAGNOSTICS_ARCHIVE.md`。两仓库同名文件的 Blob SHA 均一致。其共同状态边界一致：C02 代码级缺陷与自动化验收已完成；远程 Transport 仍封存；跨进程/OS 强杀/断电/真实设备升级/真机及真实 Transport 未验证；检查清单不是启用授权。RDS-1 生产根目录/`docs/` 两份副本原有一行差异已修正并对齐。\n\n## 6. P4-03：仿真与生产追踪文档快照核对（2026-12-08）\n\n已核对项目级仿真规范、工程实践复盘、T1—T16 生产追踪矩阵、R-03/R-06/R-08 风险图谱、T1—T16 缺陷台账、三节点模型、阶段复盘、CI 资源历史样本和跨平台运行指南。生产/测试仓库对应的 9 份专题文档在本轮修改前 Blob SHA 均一致；本批对其中工程实践、追踪矩阵、风险图谱、缺陷台账、三节点模型的历史边界标注已同步到两仓库，复核后这 5 份 Blob SHA 仍一致。\n\n- 2026-11-30/12-01 的 T1—T16/T1—T5 记录均保留为历史试点证据，不覆盖当前 Stage 0 六条审计线。\n- 风险图谱原先“当前风险图谱/当前源码抽查”措辞容易被误读为当前全局状态，现改为 T1—T16/R-03/R-06/R-08 历史快照。\n- 生产追踪矩阵、三节点模型和缺陷台账均明确其 T1—T16 证据范围，不得外推为当前 TS-NET-01 全量验收或 Stage 0 Exit。\n- 项目级仿真规范和跨平台运行指南未发现权威边界冲突，保持原文。\n\n## 7. P4-04：网络架构、设计与验收文档交叉核对（2026-12-08）\n\n已核对文件传输策略、验收矩阵、AP 双 Listener 设计、架构决策、事件驱动恢复测试基线、真机验收计划、可靠投递设计、连续性审计、性能/适配器政策、统一网络感知架构和产品需求池。除统一网络感知架构外，所查 10 份文档在生产/测试仓库的原始 Blob SHA 一致。\n\n- **DOC-010（中）：** 生产 `UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md` 已增加“端内独立感知、端间协同增强”设计段（14 行），测试仓库镜像缺少该段。已将生产版本作为设计权威同步到测试仓库，并补充 Stage 0 只读与 Framework Design Freeze 门槛；测试 README 明确镜像身份。\n- 事件驱动恢复文档已明确其“尚未执行”仅是批次 A 建立时的历史基线，不代表后续测试均未执行。\n- AP 双 Listener 设计已明确只讨论 AP/local-interface 的 BROADCAST_INGRESS 与 UNICAST 边界，不等同于当前 Secondary Unicast Listener 状态或实施授权。\n- 验收矩阵、可靠投递设计、性能政策和产品需求池保持各自原始规范/契约/需求池性质；未将其误标为实施完成或当前执行授权。\n\n## 8. P4-05：项目级工程方法与需求/经验档案核对（2026-12-08）\n\n已核对产品构想池、项目级工程方法讨论档案、低资源/事件驱动原则、最小复杂度方法档案、软件体积/复杂度优化规范、跨轮对话经验档案和非 P2P 运行日志 TODO。\n\n- **DOC-011（中）：** 生产 `PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md` 已包含第 41 节“先隔离验证、后同步生产”的强制交付原则，测试仓库副本缺少该节（40 行）。已将生产档案同步到测试仓库，并将 2026-12-02 WifiLock 案例中的“当前等待 CI”措辞改为历史时点描述；测试 README 已注明生产版本为方法权威。\n- 项目级低资源/事件驱动原则已补充 Stage 0 只读与 Framework Design Freeze 门槛；不将架构原则视为当前实现授权。\n- 产品构想池明确为原始需求候选库、非已批准计划；跨轮经验档案区分原话/整理/待核验外部事实；非 P2P 日志 TODO 明确基于 2026-11-26 至 11-28 旧构建，不外推当前缺陷。未发现需修改其内容的权威冲突。\n\n## 9. P4-06：IPMSG 参考研究与 MainActivity 流程文档初核（2026-12-08）\n\n已核对生产/测试仓库 4 份同名文档的标题、研究对象/证据边界、首尾结论和 Blob SHA：\n\n- `IPMSG_ANDROID_APK_REVERSE_ENGINEERING.md`：明确核心结构/调用关系静态分析已完成、完整 DEX 控制流未完成。\n- `IPMSG_ANDROID_REFERENCE_ANALYSIS_ZH.md`：明确用户提供 APK 的 SHA-256/MD5 和借鉴范围，不替换 V2 协议。\n- `IPMSG_CLONE_1.1.11_REFERENCE_ANALYSIS.md`：明确静态提取不等于运行时抓包，未验证的广播/重试/加密行为保持待验证。\n- `main-activity-flow.md`：MainActivity 引导流程图，作为代码阅读辅助，不作为产品验收或运行时行为证据。\n\n四份文档在生产/测试仓库 Blob SHA 均一致。此次仅作首尾/边界初核，不代表已逐段复核全部内容；未发现需要纠正的权威状态冲突。\n\n## 10. P4-07：TS-NET-01 Python P0 Harness 交叉引用初核（2026-12-08）\n\n已对照生产 `GOVERNANCE_MASTER.md`、生产 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.1/§0.40.34、测试 `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` §1/§14、测试 `TEST_EVIDENCE_REGISTER.md`、治理事件 GOV-2026-12-08-005。\n\n- Harness 代码 SHA 一致：`07aadce80e2657de1951daeb0d9ff54adaff57b6`。\n- Run 一致：`47982911095`；7 Jobs success，Android Build skipped（路径过滤）；Python 652 tests / 1 skipped。不得把 Android Build skipped 写成通过。\n- 固定生产 Baseline 一致：`1570d632f6be86a7895ad95b401b49706b90c13e`；隔离分支盘点起点 HEAD `c3c9f546...` 与 Run 实际代码 SHA 分开记录。测试证据登记册已明确 HEAD 是 2026-12-08 盘点快照，后续文档提交不改变被测代码 SHA。\n- 证据边界一致：固定生产源码快照的真实子进程/UDP/SQLite/loopback 证据；不等于当前生产 HEAD 全量回归、物理 LAN、多网卡、Android OEM、Armbian systemd 或真机验收；生产运行时代码未同步。\n- 生产计划 §0.40.34 原有 Stage 0 `DRAFT` 与治理总控 `NOT PASSED` 不一致，已修正为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。\n\n**范围限制：** 本次仅核对 Python P0 Harness 子批及其关键引用，不代表 3049 行 TS-NET-01 计划、357 行 Python 报告或六条 Stage 0 审计线已完成逐段审查。\n\n## 11. P4-08：实时文档结构与专题状态抽查（2026-12-08）

- 重新读取生产分支 HEAD `b9e3a784792972a03828c7cbd3d254faaeb67c7b`、测试分支 HEAD `4ebeec03fef7b31d05b7aaff6e8d442bdb32c7fd`。当前 `docs/` 下 Markdown 资源分别为 56、53 份（含 engineering-assets 模板）；这是实时树快照，后续新增文档会改变数量。
- 抽查生产 TS-NET-01 计划、LAN P2P TODO/进度、TrackingService 进度；测试 Python shutdown 报告、LAN P2P TODO/进度、TrackingService 历史进度。
- **DOC-013（低，已修复）：** 生产 README 快速入口表格在 P0.5/P0.6 插入时把字面量 `\\n` 写进单元格，并将 Markdown 分隔行移到数据行之后，造成表格结构损坏。已修复为标准表头/分隔行/数据行顺序，提交 `69e50bc`。待回读确认。
- **DOC-014（中，继续开放）：** 两仓库 `LAN_P2P_TODO.md` 仍保留大量历史批次勾选与多个旧“下一步”文本。顶部已声明其为长期 backlog 且非当前执行授权，但 574 项 checkbox 尚未逐条与当前源码、精确 CI SHA、真机证据及当前治理优先级核对。不得根据旧勾选或旧下一步启动工作。
- **DOC-015（低，待进一步核对）：** `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` 主体约 247 KB，当前头部已明确 Stage 0 `AUDITING / IN_PROGRESS / NOT PASSED / NOT EXIT`，并区分 2026-12-04 历史快照和 2026-12-08 文档治理工作；但计划内仍有较早的子阶段“当前下一步”描述。后续需逐节确认是否均已标为历史快照，不能一次性替换所有“当前”字样。
- `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` 将 process-shutdown 隔离接入证据与 P0-1～P0-5 Harness 证据分开，记录生产 Baseline、Candidate SHA 和 Android Build skipped 边界；本次抽查未发现其 Stage 0 Exit 误报。
- 两份 `TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md` 均已明确历史记录身份；旧 HEAD/Blob/PR/CI 作为各自日期证据保留，不作为当前状态入口。
- 本轮未修改生产运行时代码、测试代码、协议、数据库结构、依赖或 workflow。

## 12. 下一批审计顺序

1. 优先处理 DOC-014：将 LAN P2P TODO 的 checkbox 按专题/历史批次分组，先建立“未逐项核实”索引，不批量改勾选；再逐批关联当前证据。
2. 继续 DOC-015：审查 TS-NET-01 计划中仍带“当前下一步”的章节，核实是否历史阶段文本，并按日期/基线加边界说明。
3. 检查生产与测试 README 的全部 Markdown 表格、相对链接和同名镜像差异；已知链接扫描无失效，不代表表格结构都已检查。
4. 最后对其余专题历史文档执行逐节状态核对；不删除历史记录，不把文档审计扩大成代码实施。



## 13. P4-09：LAN P2P TODO checkbox 结构盘点（2026-12-08）

已重新读取生产与测试仓库两份 `LAN_P2P_TODO.md`，确认 checkbox 数量相同，但文件内容/Blob 不同：

| 统计项 | 生产 TODO | 测试 TODO |
|---|---:|---:|
| Checkbox 总数 | 574 | 574 |
| 已勾选 `[x]` | 335 | 335 |
| 未勾选 `[ ]` | 239 | 239 |

- 生产 Blob：`1834f615bb248a57feb0d860e1030289cfddc1cd`；测试 Blob：`efc51ab881db0e13da1b3982ea23e8db1ca12428`。两份文件文本不完全相同，不能仅凭 checkbox 统计相同就认定镜像一致。
- 335 个已勾选项不等于当前生产代码已验证或真机/端到端验收通过；239 个未勾选项不等于当前都应执行。
- 本批未修改任何 TODO checkbox；P4-09 统计任务结束，逐项证据核验继续由 DOC-014 跟踪。

## 14. P4-10：TODO 主分组初步分类与审计映射（2026-12-08）

- 新增 `docs/LAN_P2P_TODO_AUDIT_MAP.md`，以生产 TODO 为权威审计对象，记录 65 个二级主分组、20 个下级标题节点、574/335/239 checkbox 统计及各主分组的初步 A-E 分类。
- **计数口径纠正：**此前 P4-09 阶段性记录中的“74 个标题分组/65 个含未勾选分组”不准确。本次解析为 65 个二级主分组、20 个下级标题节点（共 85 个标题节点），其中 56 个二级主分组含未勾选项。checkbox 统计不变。
- A-E 分类仅基于标题/文本语义初判：架构/验收门槛、历史实施/验证、历史缺陷/修复、未决设计/待验证、未来功能/backlog。单个分组可能混合不同性质条目，不能将分组标签直接套用到全部 checkbox。
- 全部分组仍为 `TEXT_ONLY / SOURCE_CI_DEVICE_EVIDENCE_PENDING`；尚未逐条绑定生产源码 Blob、隔离 Candidate SHA/CI Run、真机/端到端证据和 Stage 0 Exit 约束。
- 测试仓库同名 TODO 是测试侧副本/工作记录，不作为生产状态权威；两份 Blob 不同，需另行做差异审计。
- 不修改 TODO checkbox，不据此授权 backlog 执行。DOC-014 继续 `IN_PROGRESS`；下一批转为逐组证据映射，优先审查 A/D 类及 P0/Stage 0 相关条目。
- 本批仅 Markdown 文档变更；Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`，Stage 0 Exit 后仍必须先完成 Framework Design Freeze。


## 15. P4-11：P0 主分组首轮证据绑定（2026-12-08）

- 对分组 1、7、12 进行条目语义人工复核，修正标题关键词误分类：三者均属于 A 类架构/验收门槛候选。主分组 A/B/C/D/E 当前为 12/44/3/3/3。
- 对 TS-NET-01 Python 三服务 Listener P0 Harness 重新核对精确证据身份：Baseline `1570d632f6be86a7895ad95b401b49706b90c13e`；Candidate `07aadce80e2657de1951daeb0d9ff54adaff57b6`；Run `47982911095` 的 head_sha 与 Candidate 一致，7 Jobs success、Android Build skipped，Python 652 tests / 1 skipped。
- 逐项核对五个 Python 文件的 fixture/Baseline/current-production Blob，全部匹配。当前生产源码仍与被测固定快照一致；Candidate 修复尚未同步生产。
- P0-1/1b/1c/2/3/4/5 复现结论和边界已写入 `LAN_P2P_TODO_AUDIT_MAP.md`。P0-4 未证明 ACK 送达；P0-5 未证明启动异常后的整个 backoff 区间 Socket 仍发布。
- 该 Harness 不覆盖 #1035 Android 双机物理 LAN、STA/AP 热点、Android OEM 或 Armbian systemd。
- 分组 2 的 Android P0-A 组件与自动化测试已补充 Blob 映射；当前代码有显式发送异常 fallback，但尚无 ACK timeout 调用该 fallback 的证据，故该条仍保持未完成。
- 当前 TrackingService/路由组件树可绑定 Run 47125149014（head 660d8ee554072b61138f6bc9e2bbd3a9a85a2488，8/8 Jobs success，Android build success）；其后到当前生产 HEAD 仅 docs 变化。
- DOC-014 继续 `IN_PROGRESS`；没有修改 TODO checkbox、生产代码、测试代码、协议、schema、依赖或 workflow。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


### P4-11 补充：#1035 普通 LAN 回归基线（分组 1）

- 核实 #1035 源码快照 ad911d29651165c991f759fb4fd5e31a9ed2e7a6 与 Push Run 45754370135，Run success 且三项 job（Python、Android 变更检测、build）成功；该 Run 不是物理设备现场证据。
- 核实 #1035 与当前 V2 的确定代码差异：旧版允许固定目标使用持久化 endpoint payload fallback；V2 多 Listener 要求 path-scoped RouteBinding。后续已实现受限单 Listener fallback，要求有效 durable verified lease、当前 Service/Path/Listener generation、唯一 Listener 和同一 LAN subnet。
- 当前相关代码及单测 Blob 已记录到 LAN_P2P_TODO_AUDIT_MAP.md；后续完整 CI Run 47125149014（8/8 success，Android build success）覆盖当前代码树，且其后至当前 HEAD 仅 docs 变化。
- 双 Android #1035 行为仍须按中兴 A2023BH + Redmi Note 8 的真实 LAN 拓扑复测；分组 1 六项仍 0/6，不能把历史基线、静态差异、CI 成功合并为当前真机验收。


## DOC-016：P4-12 分组 7/12 验收证据分层（2026-12-08）

- 分组 7：配对 Host/Initiator/Handshake 组件测试和 loopback 控制通道有自动化证据；不等于两台 Android 经真实 Wi-Fi 完成发现、双端 SAS、凭据提交、拒绝/取消及切网恢复。真机验收计划仍标记待执行；未找到与当前生产 HEAD/APK 绑定的完整双机报告。
- 分组 12：Python 三目标 ACK 账本测试、三节点确定性仿真、Android-Python golden vectors/socketpair 均有代码/自动化证据；分别不等于真实三机、真实 Android-Python LAN 互通或进程崩溃恢复。
- 本轮未修改 TODO checkbox；没有把模型测试、loopback 或 CI 计作真机证据。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
- 后续需补充同一 runId 关联的双端/多端日志、commit/APK、设备/API、拓扑和每方向结果；缺少现场证据时明确记为 NOT VERIFIED，而不是推定通过。

## DOC-017：P4-12 分组 2 P0-B/P0-C 当前源码边界（2026-12-08）

- P0-B：Python IPv4 interface 枚举、peer-wide active/suspect endpoint 与 nonce challenge 已存在；但 lan_peers 以 receiver_scope+peer_id 为主键，未形成 Peer×Path Identity/Generation Lease。Android path-scoped RouteBinding 与 Python peer-wide endpoint 的粒度尚未统一。
- P0-C：Rescue2/Server2 已有 v2 LAN chat discovery/ACK、HTTP pending command queue/TTL/feedback 等局部能力；旧管理命令 UDP 入口、HTTP command queue 与 LAN chat 的账本/身份边界不同。当前没有证据证明普通管理命令已实现同一 commandId 跨 UDP/HTTP/session 回退，也没有完整热点 NAT/跨网会话和 Android↔Rescue2 双向文件真机验收。
- 本条是静态源码与自动化测试边界核验，不是运行时缺陷复现或生产修复验收。未修改 TODO checkbox、runtime、tests、protocol、schema、dependencies 或 workflow。


## DOC-018：P4-13 测试仓库隔离候选与生产差异（2026-12-08）

- 测试分支 HEAD：`4ebeec03fef7b31d05b7aaff6e8d442bdb32c7fd`；生产 HEAD：`e1b673ad2fd06324654e0b1ff8c204bfef162835`。
- Python 隔离候选为 ProcessShutdownCoordinator + chat.py/rescue2.py/server2.py 进程级关闭治理及真实子进程/Socket/线程释放测试。相关 Run 47778110625、47783287014、47783852835、47801533284 分别成功；属于分项增量验证，不能称为一个统一同 SHA 全矩阵测试。生产 Python 对应 Blob 仍不同，尚未同步。
- Android 隔离候选新增非 Wi-Fi Network transport 排除策略与 TransportMatrixTest。较早提交 Run 47762430048 build success；最终精炼提交 f03b81e85ca4d2392c45331fda5814a52ec7fe48 的 Run 47764827332 Build APK failure，当前候选未发现后续绿灯。
- P0-B 仍缺跨 Android/Python 的 Path Identity/Generation/Lease/Failure Reason/Route Decision 公共契约；P0-C 仍缺普通管理命令同一 operation identity 跨 UDP/HTTP/session 回退与双向文件/热点跨网真机闭环。
- 本轮只进行隔离候选比较与治理文档记录；未修改生产 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-019：P4-14 Python 三服务 shutdown 隔离候选完整性审查（2026-12-08）

- 已复核测试分支 `ProcessShutdownCoordinator`、`BoundedPacketDispatcher`、chat.py、rescue2.py、server2.py 及四个真实子进程测试文件；并复核生产对应 Python 源码 Blob，确认生产与测试候选仍不同，生产未同步。
- 识别并登记的关键残余风险：Rescue2 双 SIGTERM 可打断 shutdown；chat/Rescue2 活动 HTTP handler 未做 SIGTERM drain 验收；chat SIGINT/SIGTERM 与 Rescue2 SIGTERM 测试 stub Recovery Worker；Server2 仅覆盖主端口 bind 失败，未覆盖 health/UDP bind 失败及 SQLite 长锁；Dispatcher drain 超时后不能强停 handler，STOPPED 不等于全部 Worker 已退出；Listener rebind/排队任务所有权交接缺少专项测试。
- CI 证据按 SHA 分层：`2757688ad3d52df55fa912f688c0a8756cbab69d` 对应 Run `47801533284` attempt 2 success；后续 `07aadce80e2657de1951daeb0d9ff54adaff57b6` 对应 Run `47982911095` success，且比较确认 shutdown 源码与四个专项测试文件未变。后者 Android Build skipped，不是 APK 构建成功。
- 本项完成的是隔离候选静态/测试有效性审查，不是候选无缺陷验收、A级独立审查、生产修复或现场部署验证。测试分支保持隔离；本批只修改生产治理 Markdown。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-020：P4-15 Python 三服务服务级 shutdown 故障注入与隔离修正（2026-12-08）

- 测试分支最终 HEAD `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`；生产分支 P4-15 前基准 HEAD `4824334e8a80edef7f869ffce1c1dcd62c64a417`。测试分支相对 P4-14 基准只变更 chat.py/rescue2.py/server2.py 和三份服务级测试文件；生产对应 runtime Blob 不同，未同步。
- 已在隔离分支修正并通过最终 CI：Rescue2 one-shot SIGTERM；Rescue2 HTTP server 等待活动请求线程；chat/Rescue2 shutdown report 反映 join 后仍存活 Worker；Server2 shutdown report 反映仍存活线程/连接/Future/executor worker。
- 服务级覆盖包括：双 SIGTERM during drain；chat 活动 HTTP handler + 真实 Recovery Worker；Rescue2 活动 HTTP handler + 真实 Recovery Worker；Server2 health/UDP bind 冲突；Server2 SQLite EXCLUSIVE writer lock；Dispatcher drain timeout 后真实 UDP Socket 仍关闭。
- Run `48027387023` 精确匹配候选 HEAD，整体 success；Python 659 tests / 1 skipped，Windows Socket Binding、Linux/Windows simulator/reference model jobs success，Android Build skipped。
- 未完成边界：Listener rebind 与已排队旧 Socket task 的 generation/所有权交接；Armbian systemd StopTimeout；永不结束的 HTTP/SQLite handler 是否满足固定总退出预算。不能把本批子项通过等同 TS-NET-01 或 Stage 0 Exit。
- DOC-020 状态：本批服务级验证记录完成；候选仍隔离，生产未同步。Stage 0 继续 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-021：P4-16 双仓库全量文档文件树盘点（2026-12-08）

- 新增 `docs/DOCUMENT_INVENTORY_2026-12-08.md`，以生产分支 `b68b4ab9e2e1123b770cb770c9f83af07992206b` 和测试分支 `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1` 为精确快照，记录 Markdown 文件路径、Blob SHA、字节数及同名/独有差异。
- 生产 58 份 Markdown（docs/57 + 根目录1）；测试 54 份（docs/53 + 根目录1）。51 个同名路径中 42 个 Blob 相同、9 个 Blob 不同；生产独有7份、测试独有3份。另有3份根目录文档型 TXT，两边同 Blob。
- 文件树未截断。清单是身份盘点，不是用途/权威性/状态审计；同 Blob 不自动代表内容正确，同名不同 Blob 不自动代表冲突。根目录与 docs/ 下的 RDS1 Reference Model 同 Blob 重复入口候选未删除。
- DOC-021：文件树清单完成；逐份内容审计转 P4-17，统一目录转 P4-18，双仓库最终验收转 P4-19。未修改测试仓库文档、生产 runtime/tests/protocol/schema/dependencies/workflow 或 TODO checkbox。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-022：P4-17 双仓库实时文档差异复核（2026-12-08）

- 重新读取 Git Tree（两边均 `truncated=false`）：生产基准 `aee7aa54add8a479ef62e94dd340d4ade2df7357`，测试基准 `b249b99b2ebd41f4360117477e6614497500f333`。生产 59 Markdown + 5 TXT；测试 54 Markdown + 5 TXT；同名路径 56（同 Blob 36、不同 Blob 20），仅生产 8、仅测试 3。精确清单见 `DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md`。
- 已抽样核验 README 权威边界、LAN P2P progress、架构决策、RDS-0 开放决策及 Python shutdown 专题。生产/测试 README 对权威边界的表述一致；测试 README 尚未列出 `TEST_EVIDENCE_REGISTER.md` 与 `TS_DB_06_STORAGE_PRESSURE_VALIDATION.md` 的明确入口，留给 P4-18。
- 生产与测试 `LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 分别记录生产 Stage 0 / TS-NET-02 复核与测试 P4-15 shutdown 候选；不得整文件覆盖或把隔离证据写成生产事实。
- `LAN_P2P_ARCHITECTURE_DECISIONS.md` 的生产版已有历史快照适用边界声明，测试版缺少该声明；建议同步的是历史状态边界说明，不是当前状态或实施事实。
- `RESCUE2_RDS0_OPEN_DECISIONS.md` 两版均保留 OPEN_DECISION 推荐方案，局部 C02 已实现不等于 D1-D7 全部冻结。不得将建议文本改写为已批准契约。
- 本项为 P4-17 中间进度，不是 59 份 Markdown + 5 份 TXT 全量逐份审计完成。20 份差异文档和 11 份独有文档仍需逐份分类，历史文件内部交叉引用仍待复核。P4-18/P4-19 未开始。
- 本轮未修改测试仓库、生产运行时代码/测试/协议/schema/依赖/workflow/TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


### P4-17 第二轮：专题差异文档内容/权威性核验（2026-12-08）

- `LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT.md`：生产版新增 2026-11-27 历史快照边界声明，测试版未带该说明；两边主体仍是同一历史审计，不应把“批次 B/C 正在进行”当作当前状态。可将历史状态免责声明补到测试副本。
- `LAN_P2P_ACCEPTANCE_MATRIX.md`：两版主体验收标准和旧状态条目基本一致，差异主要是小范围文本/历史维护；矩阵本身是验收标准基线，不是实时进度入口。其旧“当前状态/下一步”应保持日期化，实时状态引用总控与 TODO Audit Map。
- `LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE.md`：测试版仍有重复的“下一步”章节编号（两个 §12，后续 §13）；生产版已修正为 §12 初版建议（后续复核）、§13 完整 Workflow、§14 环境/资源、§15 RSS。建议只把编号/标题修正同步测试版，不复制生产实时状态。
- `LAN_P2P_V2_CONTINUITY_AUDIT.md`：两版都已标为 2026-11-26 历史审计快照，但其中“下一步”仍是当时的 Rescue2 诊断协议与广播长消息任务，不能当作当前工作指令；保留历史内容，目录注明当前任务以总控为准。
- `PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md`：两边都包含第41节“先隔离验证后同步生产”；生产与测试为近似镜像，测试版多一处历史段落文本差异。生产版是工程方法权威，测试版只能作参考副本；本轮不整文件复制。
- `LAN_P2P_TODO.md`：两版 Blob 不同但行数/章节结构一致，历史“下一步”多处仍保留 11-27/11-28 的实施建议；这些是 backlog/历史线索，不覆盖当前 Stage 0 工作顺序。不得为文档整理改变任何 checkbox。
- `TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md`：生产版 689 行，含 12-08 WINDOW deadline、Fragment final-send gate、ACK Receipt 与 TS-NET-02 复核；测试版 106 行，是 TS-DB-07 专题风险摘要，不是同名镜像。生产版为当前风险台账权威，禁止用测试版覆盖。
- `TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md`：生产版是完整 T0-A/T0-B 审计过程和证据；测试版是 TS-DB-06/07 设计与隔离验证摘要。两者文档职责不同，不应镜像覆盖。
- `TRACKING_SERVICE_STABILITY_GOVERNANCE.md`：生产版包含 12-03 TS-NET-01 历史缺陷快照及最新治理引用；测试版明确是历史参考副本。只保留测试版的历史免责声明，不把生产权威状态复制过去。
- `TS_DB_07_RETENTION_POLICY_DESIGN.md`：生产版包含 Python Outbox 候选实施及接收端风险边界的后续补充；测试版保留早期跨端只读审计/候选摘要。生产版状态仍是跨端保留策略 IN_PROGRESS，Outbox 子候选待独立审查；测试版不能把 200条/8MiB/7天候选描述成生产行为。
- 以上 10 份文档完成内容差异的职责分类与历史状态判读；不代表已完成全部 20 份差异文档及 11 份独有文档审计。P4-17 继续处理剩余差异与独有文档、内部链接。
- 本轮未修改测试仓库、生产运行时代码/测试/协议/schema/依赖/workflow/TODO checkbox；Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-023：P4-17 剩余差异文档与独有文档职责核验（2026-12-08）

- 本轮复核剩余 6 组差异文件：RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md、UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md、main-activity-flow.md，以及根目录 ADB_Debug_Cheatsheet.txt、CHANGELOG.txt、Guide.txt。结合 DOC-022 第二轮记录，20 个同名不同 Blob 的文档/文本文件均已完成职责和历史边界分类；不意味着每份历史内容均需同步。
- RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md：生产版有 2026-11-30 历史快照说明，明确 §7 的 RDS-0“下一步”已由后续 RDS 专题文档承接，不是当前开发指令；测试版缺该说明。建议只补历史适用边界，不复制正文或把封存诊断模块解封。
- UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md：测试版已正确标注“生产版本为设计权威、测试副本不授予实施授权”，生产版为架构正文权威且带 Stage 0 / Framework Design Freeze 门槛。保留测试版镜像免责声明，不反向复制测试身份声明到生产权威文件。
- main-activity-flow.md：生产版明确该图是未绑定源码 commit/日期的流程快照，修改 MainActivity 前须重新核对源码/测试；测试版缺少该警告。建议同步免责声明，不把流程图视为当前实现证明。
- ADB_Debug_Cheatsheet.txt：生产版标注历史调试速查表，提示命令/权限/组件名可能变化，并警告清空数据、修改系统静音等会改变设备状态；测试版缺失。建议同步安全与版本边界说明。
- CHANGELOG.txt：生产版注明当前日志仅收录至 v8.66（2026-11-25），属于历史版本记录，不代表当前分支/APK；测试版缺少该档案说明。建议同步该说明，保留原始版本条目。
- Guide.txt：生产版明确是历史源码/部署快照，执行前核对实时源码与部署文档，并要求 AUTH_TOKEN / RESCUE_SECRET 仅为占位符、不得写入真实密钥；测试版缺少。建议同步安全/历史说明，禁止把示例部署指令视为当前生产操作手册。
- 仅生产存在的 9 份文档均属治理或生产权威入口：DOCUMENT_AUDIT_REGISTER、两份 inventory、GOVERNANCE_MASTER、治理事件、LAN_P2P_TODO_AUDIT_MAP、REPOSITORY_BRANCH_REGISTER、TS-LC 历史候选报告及 TS-NET-01 专项计划；不应复制到测试仓库作为生产状态来源。
- 仅测试存在的 3 份文档均有独立用途：TEST_EVIDENCE_REGISTER.md 是隔离候选 SHA/Run 证据索引；TS_DB_06_STORAGE_PRESSURE_VALIDATION.md 是独立历史验证报告；TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md 是 P4-15 隔离服务级报告。生产 README 可跨仓库引用后者；这些文件不应被生产副本覆盖。
- P4-17 当前完成：20 份差异文档/文本职责分类；9 份生产独有和 3 份测试独有文档用途分类。待完成：全量 Markdown 内部链接/相对路径扫描、索引入口逐项验证，以及 P4-18 的有限免责声明/目录同步。未修改任何 TODO checkbox、生产/测试运行时代码、测试代码、协议、schema、依赖或 workflow。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。

## DOC-024：P4-17 双仓库全部分支与 PR/CI 快照复核（2026-12-08）

- 实时分支 API：生产仓库 7 个分支，测试仓库 20 个分支，共 27 个分支；现有 REPOSITORY_BRANCH_REGISTER.md 记录的分支数量 7/20 仍正确，需更新的是 HEAD、compare 与 CI 快照。27 个分支 Git Tree 均 truncated=false，本轮没有删除、重置或合并任何分支。
- 两个指定权威工作分支最新文件树：生产 feature/lan-p2p-v2-only HEAD 7f429fa3cd3fb8f6cc1a4823854528fe5657fc86，60 Markdown + 5 TXT；测试 test/ts-net-01-p0-ingress-lease-20261205 HEAD b249b99b2ebd41f4360117477e6614497500f333，54 Markdown + 5 TXT。
- 指定工作分支全路径比较：302 个共同文件路径，其中 261 个 Blob 相同、41 个不同；其中 20 个文档/文本文件不同 Blob。文档子集为 56 个共同路径：36 个同 Blob、20 个不同 Blob；仅生产 9 份、仅测试 3 份。差异明细见 DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md 的最新复核节。
- 生产分支相对权威 HEAD 的 compare：feature/lan-p2p-v2-only2、archive、VPN fix 均为祖先（分别 behind 2007/1949/1302）；lifecycle fix 分支 diverged 4 ahead / 356 behind（2 个差异文件，PR #2 已合并）；P0 ingress Lease 分支 diverged 146 ahead / 354 behind（17 个差异文件，Push Run 47493794802 failure）；main diverged 3 ahead / 3190 behind（38 文件骨架，PR #1 Open）。
- 测试分支相对 TS-NET-01 权威隔离 HEAD 的 compare 已逐分支复核。独立分叉包括 TS-DATA-02（53 ahead / 270 behind，13 文件）、TS-DB-07（14 / 270，8 文件）、TS-LC registrationLock（19 / 270，12 文件）、TS-LC 当前旧分支（11 / 1868，5 文件）、TS-LC ServiceRegistrationGate（59 / 270，13 文件）、TS-LISTENER production-baseline（19 / 270，11 文件）、WifiLock Solution A（4 / 325，4 文件）；其余旧分支大多为当前隔离分支祖先。精确关系、HEAD 与树统计见 REPOSITORY_BRANCH_REGISTER.md §7。
- 精确分支 HEAD 的 Push workflow 查询：生产权威 HEAD 7f429fa... 与测试权威 HEAD b249b99... 均无匹配 Push Run；这是文档提交/路径过滤的“无精确 SHA Push Run”，不是 CI 通过或失败。其余分支的 Run 仅作为对应旧 HEAD 的历史结果；未找到精确 HEAD Run 的分支不得推断成功或失败。
- 当前 PR 快照：生产 #1 Open、#2 Closed/Merged；测试 #1/#2/#4 Draft/Open，#3/#5 Closed/未合并。测试 PR #5 的 head SHA 0fc9250... 不等于当前 TS-NET-01 分支 HEAD b249b99...，不能用旧 PR 状态替代当前分支状态。
- Branch API 的所有 branch protected 字段均为 false；该字段不等于已完整核实仓库 Rulesets/传统 Branch Protection。传统保护规则读取权限仍需单独确认。
- 本次只更新生产治理 Markdown；没有同步测试仓库、修改运行时代码/测试/协议/schema/依赖/workflow/TODO checkbox，也未执行分支清理。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-025：双仓库 README 索引链接与旧结论纠正（2026-12-08）

- 生产分支 docs/README.md：检查 68 个相对链接，目标文件路径全部存在（0 个缺失）。
- 测试分支 docs/README.md：检查 62 个相对链接，目标文件路径全部存在（0 个缺失）。
- 测试 README 当前已经明确列出 TEST_EVIDENCE_REGISTER.md、TS_DB_06_STORAGE_PRESSURE_VALIDATION.md 和 TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md。DOC-022 中“测试 README 尚未列出 TEST_EVIDENCE_REGISTER 与 TS_DB_06”是过时结论，现以本次实时读取的 README Blob e2c184102ead2b637a494bca6c2c16d7e3218c37 为准，予以纠正。
- 生产 README 已列出 P4-16 inventory、审计登记册、治理总控与分支登记册，但尚未列出 P4-17 实时 inventory；P4-18 应新增入口。生产 README 也不覆盖仓库根目录的 ADB_Debug_Cheatsheet.txt、CHANGELOG.txt、Guide.txt 和根目录重复 RDS1 入口；P4-18 的跨仓库目录应明确这些文件位于 docs/ 之外。
- 两份 README 的相对链接目标路径均有效；本次没有验证所有链接的锚点是否存在，也没有扫描每一份专题文档内部的相对链接或外部 URL。P4-19 仍需执行全量内部引用验收。
- 本条只修正审计结论与记录链接检查结果，不修改测试仓库或任何运行时代码/测试/协议/schema/依赖/workflow/TODO checkbox。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-026：P4-18 双仓库统一目录与历史边界同步（2026-12-08）

- 新建生产仓库 DOCUMENT_CATALOG_P4-18.md，建立跨仓库文档总目录，列出 docs/ 文档名称、用途、仓库范围和权威边界，并补充根目录历史文档与 requirements 依赖清单的区别。
- 生产 docs/README.md 已新增 P4-18 总目录和 P4-17 实时文件清单入口；测试 docs/README.md 已新增指向生产统一目录和 P4-17 文件清单的跨仓库入口。测试 README 原有 TEST_EVIDENCE_REGISTER、TS_DB_06 和 Python shutdown 报告入口均保留。
- 测试仓库只同步了有限历史/安全免责声明和章节编号修正：ADB_Debug_Cheatsheet、CHANGELOG、Guide、main-activity-flow、LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT、LAN_P2P_ARCHITECTURE_DECISIONS、RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY；LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE 只修正重复章节编号/标题。未整文件覆盖生产/测试同名差异文档。
- 测试版 UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING、PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE、TRACKING_SERVICE_STABILITY_GOVERNANCE 等原有镜像/历史免责声明保留，不反向把测试仓库身份写入生产权威文件。
- P4-18 链接复核：统一目录 67 个链接目标均存在；生产 README 73 个链接目标、测试 README 65 个链接目标均无缺失。该扫描验证仓库内相对路径及指向两个 GitHub 仓库的已知链接目标；未验证所有外部网站可用性，也未验证所有 Markdown 锚点。
- 本轮修改仅为 Markdown/TXT 文档；测试仓库无运行时代码/测试/协议/schema/依赖/workflow 变化，生产仓库亦无此类变化；未修改任何 TODO checkbox。所有 docs-only 提交的精确 SHA Push workflow 查询均无匹配 Run，不能称为 CI 通过。
- P4-18 目录与有限免责声明整理已完成；P4-19 双仓库最终验收仍未完成，重点是全量专题文档内部链接/锚点、目录覆盖、文档状态日期、跨仓库引用和接续入口复核。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-027：P4-19 第一轮全量文档相对路径扫描与根目录 RDS1 修复（2026-12-08）

- 已按当前两个指定工作分支的文档文件树，逐份扫描 Markdown/TXT 文档中的相对 Markdown 链接目标；生产侧覆盖全部 61 份 Markdown 与 3 份文档型 TXT，测试侧覆盖全部 54 份 Markdown 与 3 份文档型 TXT。requirements 文件属于依赖清单，不作为文档扫描对象。
- 除根目录 RESCUE2_RDS1_REFERENCE_MODEL.md 外，未发现缺失的相对路径目标。根目录副本原有 3 个链接按 docs/ 目录解析，实际位于仓库根目录时失效；docs/ 下规范版本的 37 个链接均有效。
- 已在生产与测试仓库的根目录 RDS1 兼容副本中，将三个目标分别修正为 docs/RESCUE2_RDS_DEFECT_LEDGER.md、docs/RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT.md、docs/RESCUE2_RDS0_OPEN_DECISIONS.md，并增加“根目录兼容入口、规范入口在 docs/”说明。修复后生产/测试根目录副本彼此 Blob 相同，37 个链接均无缺失；根目录副本因此不再与 docs/ 规范版本同 Blob。
- DOC-009 记录的“根目录与 docs/ 下 RDS1 同 Blob”是当时的历史事实，现由本条更新；不得继续把两个不同用途/相对路径的副本描述为同 Blob。
- P4-19 本轮相对路径扫描未验证 Markdown 锚点片段、所有外部网站 URL 或非 Markdown 引用语法；这些仍需单独审计。README 与统一目录的路径目标已在 DOC-025/DOC-026 记录。
- 本轮只修改生产/测试根目录 RDS1 文档副本和生产治理登记；没有修改 runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-028：P4-19 全文档相对路径与本地锚点扫描进度（2026-12-08）

- 已对生产 61 份 Markdown、测试 54 份 Markdown，以及两边各 3 份文档型 TXT 执行相对 Markdown 链接路径扫描；两边 requirements 文件是依赖清单，不属于文档扫描范围。
- 初扫唯一缺失路径为生产/测试根目录 RESCUE2_RDS1_REFERENCE_MODEL.md 中的 3 个 docs/ 目标；DOC-027 所述修复已应用到两个根目录副本，复查两边根目录副本各 37 个链接均为 0 缺失。其余专题文档路径扫描未发现缺失目标。
- 本地锚点扫描发现生产 docs/README.md 有一处指向 PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md 第 41 节的锚点缺少标题日期后缀；已修正为包含 2026-12-02 的 GitHub heading slug。其余本地 Markdown 锚点引用扫描未发现其他引用。
- P4-18 后文档路径统计：共同文档路径 56，其中同 Blob 41、不同 Blob 15；仅生产 10、仅测试 3。全仓库共同文件路径 302，其中同 Blob 266、不同 Blob 36。
- 本轮链接扫描仅覆盖 Markdown 相对路径和本地锚点；尚未逐条验证所有外部网站 URL、所有 GitHub Action/PR/commit 外链是否仍可访问，也未审查文档中非 Markdown 格式的手工路径/命令。P4-19 最终验收仍 OPEN。
- 本轮只修改生产/测试文档链接和生产审计登记；未修改 runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-029：P4-19 外部 GitHub 引用抽样核验（2026-12-08）

- 在生产 README、统一目录、治理总控、治理事件、分支登记册、TS-NET-01 计划、TrackingService 风险台账、LAN P2P 验收矩阵和进度入口等 10 份高引用文档中，提取到 145 个指向 shua00 两仓库的 GitHub URL；其中大部分为历史 Actions Run 链接。
- 测试仓库分支文件引用抽样：test/ts-db-06-storage-pressure 的 TS_DB_06 报告、test/ts-net-01-p0-ingress-lease-20261205 的 Python shutdown 报告、test/ts-data-02-log-upload-snapshot 的 TS-DATA-02 报告均在对应分支树中存在。
- Actions Run 抽样核验：48027387023、47982911095、47770271060 均可读取且为 completed/success；47493794802 可读取且为 completed/failure；47125149014 可读取且为 completed/success，但其 head SHA 为旧提交 660d8ee...，不得解释为当前分支 CI。
- 已知 PR #1–#5 的 API 状态已在 DOC-024/分支登记册复核；旧 PR 状态不替代当前分支 HEAD 状态。
- 145 个 GitHub URL 中的所有历史 Actions Run 尚未逐条读取；非 GitHub 外部站点也未逐条检查。P4-19 因此仍 OPEN，不得把抽样通过描述为全部外链通过。
- 本条只记录外链抽样和剩余验收边界，不修改 runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-030：P4-19 文档状态边界与测试副本免责声明复核（2026-12-08）

- LAN_P2P_TODO.md 生产/测试两版均已明确：这是长期 backlog，不等于当前执行顺序或生产修改授权；[x] 不自动代表真机/端到端验收通过，[ ] 不自动构成获准执行任务。未修改任何 checkbox。
- LAN_P2P_V2_CONTINUITY_AUDIT.md 生产版已有 2026-11-26 历史快照说明；测试版缺失。本轮只在测试副本增加同范围历史免责声明，明确“下一步”是当时建议，不是当前 backlog/授权。
- LAN_P2P_ACCEPTANCE_MATRIX.md 生产版已有“状态条目是记录日期历史快照”的说明；测试版缺失。本轮只在测试副本补同一状态解释，未删减或降级任何验收条目。
- RESCUE2_RDS0_OPEN_DECISIONS.md 两版均已明确 D1-D7 属架构建议，不是当前生产行为或实施授权；已实施项与未解决事项按文档第 8 节及后续证据区分。本轮不修改其决策内容。
- LAN_P2P_V2_IMPLEMENTATION_PROGRESS、TrackingService 审计/进度、TS-DB-07 测试副本均已声明测试仓库的隔离证据职责与生产权威边界，保留其独立状态，不镜像覆盖。
- P4-19 仍待完成外部 GitHub/非 GitHub URL 全量可访问性、文档内手工路径/命令、日期与状态一致性、最终接续入口验收；当前不能宣布全部文档治理完成。
- 本轮只修改两份测试 Markdown 的免责声明；无 runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox 变更。docs-only commits 未触发匹配 Push Run，不表述为 CI 通过。


## DOC-031：P4-19 双仓库最终差异与无代码越界复核（2026-12-08）

- 生产 P4-17 审计基准 7f429fa3cd3fb8f6cc1a4823854528fe5657fc86 → 当前提交前 HEAD 4771d53f025885e368b7b76d618bf2c51f6d28e3：compare ahead 38 / behind 0，8 个变化文件，全部为 Markdown/TXT。
- 测试 P4-17 审计基准 b249b99b2ebd41f4360117477e6614497500f333 → 当前提交前 HEAD 0e652d5f43604fde1fdc48867a7bcc0c0d1b073c：compare ahead 12 / behind 0，12 个变化文件，全部为 Markdown/TXT。
- 当前分支数量复核：生产 7、测试 20；两个权威工作分支精确 HEAD 的 Push workflow 查询均无匹配 Run。文档提交未触发 CI，不是 CI 通过。
- Compare 文件清单确认本批没有任何 Java/Kotlin/Python 源码、测试代码、协议、schema、依赖或 workflow 文件变化；没有改动 TODO checkbox。
- P4-19 的相对路径扫描与本地锚点修正已完成；外部 GitHub/非 GitHub URL 尚未全量逐条检查，正文手工路径/命令与日期/状态一致性和最终接续入口验收仍待完成。不得宣布文档治理整体完成。


## DOC-032：P4-19 恢复核验与实时分支 HEAD 校准（2026-12-08）

- 恢复核验时生产权威分支 `feature/lan-p2p-v2-only` HEAD 为 `7fb3d872681c16d110b055239b636edd8f37e987`；测试权威分支 `test/ts-net-01-p0-ingress-lease-20261205` HEAD 为 `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c`。分支 API 当前仍为生产 7、测试 20，共 27 个；本轮再次读取的两个权威分支 Git Tree 均 `truncated=false`。
- 重新读取生产/测试根目录 `RESCUE2_RDS1_REFERENCE_MODEL.md`：三个相对链接当前均以 `docs/` 为前缀，目标文件在两个分支均存在；`docs/` 规范版本使用同目录文件名链接。DOC-027/DOC-028 已记录根目录副本路径修正与复查；本轮不需重复修改。先前对话中“仍然失效”的说法是使用了修正前状态，现以当前 HEAD 内容为准。
- 当前文档入口计数：生产 `docs/README.md` 73 个链接、统一目录 67 个链接；测试 `docs/README.md` 65 个链接。P4-18 已记录这些入口路径目标通过；本轮重读确认入口仍存在。测试 README 指向的 TS-DB-06、TEST_EVIDENCE_REGISTER 与 Python shutdown 报告均在目标测试分支树中。
- 当前 compare：生产 P4-17 基准 `7f429fa3...` → `7fb3d872681c16d110b055239b636edd8f37e987` 为 ahead 41 / behind 0、8 个变化文件；测试基准 `b249b99b...` → `0e652d5f...` 为 ahead 12 / behind 0、12 个变化文件。两边变化文件均为 Markdown/TXT；没有 runtime、tests、protocol、schema、dependencies 或 workflow 变化。
- 两个当前权威 HEAD 的 Push workflow 查询均无匹配 Run，Check Runs 均为 0。docs-only 变更未触发 CI，不记录为 CI 通过。
- P4-19 仍 OPEN：外部 GitHub/非 GitHub URL 尚未全量逐条访问；正文手工路径/命令、日期/状态一致性及最终接续入口仍待完成。本条不把索引链接抽样或相对路径扫描扩大为全部外链验收。
- 未修改测试仓库、运行时代码、测试代码、协议、schema、依赖、workflow 或 TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`；Stage 0 Exit 后先完成 Framework Design Freeze。


## DOC-033：P4-19 GitHub 外部引用全量抽取与可访问性核验（2026-12-08）

- 本轮从 10 份高引用文档重新抽取 GitHub URL：生产 README、统一目录、治理总控、2026-12 治理事件、分支登记册、TS-NET-01 计划、TrackingService 风险台账、LAN P2P 验收矩阵、LAN P2P 专题进度、TrackingService 专题进度。得到 148 个唯一 GitHub URL：134 个 Actions Run、7 个 PR、5 个跨仓库分支文件链接、2 个仓库根链接。
- 134 个 Actions Run 全部通过 GitHub API 单独记录或仓库运行列表找到，均为 completed；其中生产 64 个（60 success、4 failure），测试 70 个（58 success、12 failure）。失败 Run 保留为历史失败证据，不等于链接失效，也不等于当前分支失败；每个 Run 只绑定其返回的 head_sha，不能迁移为当前 HEAD 证据。
- 7 个 PR 全部可读取：生产 #1 Open/非 Draft，head SHA 与当前生产权威 HEAD `aa1d2e317ab2e8fc91890e1551cdce461b0956e2` 精确一致；生产 #2 Closed/Merged；测试 #1/#2/#4 Draft/Open；测试 #3/#5 Closed/未合并，其中测试 #5 PR head SHA `0fc9250...` 不等于测试权威分支当前 HEAD `0e652d5...`。
- 5 个跨仓库分支文件 URL 均已按指定分支/路径读取成功：测试仓库 TS-DB-06、TS-NET-01 shutdown 报告、TEST_EVIDENCE_REGISTER、TS-DB-06 在当前 TS-NET-01 分支的副本、TS-DATA-02 报告。两个仓库根 URL 可访问。
- GitHub 外部引用在上述 10 份文档范围内完成抽取与可访问性核验。尚未完成所有文档的非 GitHub 外链逐条核验，以及正文中的手工文件路径/命令、日期/状态一致性和最终接续入口验收；P4-19 仍 OPEN。
- 本轮只更新生产治理 Markdown；未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。当前生产/测试权威 HEAD 的 docs-only CI 状态见 DOC-032；没有匹配 Push Run/Check Runs 时不表述为 CI 通过。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-034：P4-19 非 GitHub 外链抽样与 PR head 实时复核（2026-12-08）

- 在 DOC-033 的同一组 10 份高引用文档中，提取到 4 个非 GitHub 外部文档 URL，均可访问：Android Developers 的 `TetheringManager.TetheringEventCallback`、`TetheringInterface`、`WifiManager` API reference，以及 Android Open Source Project 指定 commit 的 `ConnectivityManager.java`。其中 WifiManager 的 `reportCreateInterfaceImpact` 方法在页面中可定位；URL 的括号参数片段在 Markdown 自动链接抽取时被截断，但类页面与目标方法存在。
- 另有一处 `http://192.168.1.21:8765` 是正文内网测试地址示例，不是外部文档链接，不作为公网可访问性目标。
- 生产 PR #1 在生产权威分支 HEAD `28561e9d8ff46c7eb33aa94072bbfa9149aca551` 时为 Open / 非 Draft，PR head SHA 精确等于该 HEAD；生产 PR #2 Closed/Merged。此前 DOC-033 中 `aa1d2e...` 是上一轮实时快照，随后治理文档提交推进分支后，PR head 自动跟随更新。
- 本轮非 GitHub URL 核验仅覆盖 DOC-033 所列 10 份高引用文档，不代表 115 份 Markdown/TXT 文档中的所有非 GitHub 外链均已扫描。仍需扩大到全量文档，并完成手工路径/命令、日期/状态一致性和最终接续入口验收；P4-19 保持 OPEN。
- 本轮仅记录审计结果；不修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-035：P4-19 全文档非 GitHub URL 抽取与历史命令风险标记（2026-12-08）

- 已扫描生产权威分支 61 份 Markdown、测试权威分支 54 份 Markdown（测试与生产同 Blob 的文件复用相同内容结果；20 份差异文档和 3 份测试独有文档均检查测试版本），以及两仓库各 3 份根目录 TXT 历史文档。
- 非 GitHub 文档参考链接共发现 4 个，均可访问：Android Developers `TetheringManager.TetheringEventCallback`、`TetheringInterface`、`WifiManager` API reference，以及 AOSP 指定 commit 的 `ConnectivityManager.java`。WifiManager 方法锚点 `reportCreateInterfaceImpact` 可在页面中定位。
- 根目录 ADB_Debug_Cheatsheet.txt / CHANGELOG.txt / Guide.txt 中另有历史命令或示例 URL：`192.168.1.123`、`127.0.0.1`、`example.com`、Android XML namespace、占位电脑 IP 均为示例/本机/局域网/命名空间，不是文档外链。
- `http://dingwei.bai001.de5.net/api/report` 出现在历史 ADB curl 命令和旧 CHANGELOG 的 defaultServerUrl 记录中。网页访问工具无法读取该 endpoint；这不足以证明域名已失效。将其归类为 **LEGACY_ENDPOINT / NOT_VERIFIED**：不执行、不作为当前部署配置，不宣称可用或已废弃；如需复用，必须由部署侧确认当前 DNS、TLS/HTTP、服务路由和认证配置。
- 生产 `DOCUMENT_CATALOG_P4-18.md` 已补充 Guide.txt 的旧 IP/endpoint 执行前核验警示。以上历史文件保留，不擅自替换 endpoint 或改写历史记录。
- 本轮完成两仓库文档范围内的非 GitHub URL 抽取；正文手工路径/命令与日期/状态一致性、敏感值/命令安全复核、最终接续入口验收仍待完成，P4-19 仍 OPEN。
- 未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-036：P4-19 全局状态摘要与历史快照冲突修正（2026-12-08）

- 复核发现 GOVERNANCE_MASTER.md §3.1 的“当前工作范围”仍沿用 P4-17 进行中时的旧摘要，错误保留了“测试 README 缺少 TEST_EVIDENCE_REGISTER/TS_DB_06 入口”“P4-18/P4-19 尚待执行”等已过期文字，与文件后部 P4-18/P4-19 记录冲突。
- 已将该段改为当前口径：P4-17 内容/职责审计完成，P4-18 目录与有限免责声明完成，P4-19 最终验收仍进行中；测试 README 已含 TEST_EVIDENCE_REGISTER、TS_DB_06 与 Python shutdown 报告入口。剩余工作为正文手工路径/命令、敏感值/命令安全、日期/状态一致性和最终接续入口验收。
- 更新前实时生产 HEAD `88f3966061a87fe0cd74331cc32c1cfe6ad27066`，对 P4-17 基准 ahead 45 / behind 0、8 个变化文件（均 Markdown）；测试 HEAD `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c`，ahead 12 / behind 0、12 个变化文件（均 Markdown/TXT）。生产 PR #1 Open，head SHA 与更新前生产 HEAD 精确一致。生产 Push Run=0、Check Runs=0；文档变更未触发 CI。
- 本次只修正生产治理/登记 Markdown；没有修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`；Stage 0 Exit 后先完成 Framework Design Freeze。


## DOC-037：P4-19 Stage 0 隔离分支当前 HEAD 字段校正（2026-12-08）

- 复核 GOVERNANCE_MASTER.md §3.1 时发现，TS-NET-01 测试隔离分支字段仍写旧 HEAD `c3c9f546c7cddf1d66b3e5f763190c9cd676f0b9`，但测试仓库权威分支当前 HEAD 已为 `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c`。
- 已改为明确区分：当前分支文档 HEAD `0e652d5...`；P4-15 被测代码/测试候选 SHA `0cc3a895...`（Run 48027387023，7 Jobs success，Android Build skipped）；P0 服务 Harness 代码 SHA `07aadce...`（Run 47982911095）。不同 SHA 对应不同证据，不得互相替代。
- 该字段更新仅修正文档快照，不修改测试仓库或候选代码；Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`，不构成 TS-NET-01 Exit。


## DOC-038：P4-19 关闭后的唯一接续顺序校准（2026-12-08）

- 用户明确的恢复顺序为：P4-19 双仓库文档治理先完成；之后恢复 Stage 0 内的 Python `chat.py` / `rescue2.py` / `server2.py` 真实 Listener 服务级 Harness 后续验证。在该服务级复现和边界报告完成前，不并行扩大其他局部审计，不先跳到修复/设计，也不修改生产 runtime/tests/protocol/schema/dependencies。
- 已有证据：P0-1～P0-5 Baseline/Candidate Harness Run `47982911095`（7 Jobs success，Android Build skipped）；P4-15 shutdown 服务级候选 Run `48027387023`（7 Jobs success，Android Build skipped）。这些不是同一候选 SHA，也不代表所有 Listener 生命周期场景完成。
- 明确未闭合的服务级边界：Listener rebind 时旧 Socket 与已排队 Dispatcher 任务的 generation/ownership 交接；Armbian systemd 实际 SIGTERM/StopTimeout 与部署日志；不可结束 HTTP handler/SQLite 调用的硬停止预算。后续只围绕这些缺口完成可控复现、Baseline/Candidate 对照和边界记录，再讨论修复范围。
- TS-NET-02 多路径首发/Primary-loss 审计不与该 Harness 后续并行；Stage 0 总体仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。Stage 0 Exit 后先 Framework Design Freeze，再进入 Implementation。


## DOC-039：P4-19 关键手工路径与历史命令安全抽查（2026-12-08）

- 关键路径存在性抽查通过：生产 `chat.py` / `rescue2.py` / `server2.py`；测试分支同名三服务源码、`tools/run_unittest_report.py`、`tools/rescue2_diagnostic_simulator.py`、`tests/test_rescue2_diagnostic_simulator.py`、`.github/workflows/build.yml`；生产根目录 `requirements-lan-p2p.txt`、`requirements-rescue2-admin.txt`。这些只证明路径存在，不证明旧命令/代码语义仍适用。
- 根目录 ADB_Debug_Cheatsheet.txt、CHANGELOG.txt、Guide.txt 的两仓库副本已检查 URL/认证相关文本。AUTH_TOKEN / RESCUE_SECRET 均为空值或占位符；ADB curl 示例 token 为 `your_private_secret_key` 占位符。没有发现明显硬编码真实凭据，但这是关键词/赋值模式抽查，不是完整 secret scanning。
- 历史命令中 `dingwei.bai001.de5.net` 仍标记 LEGACY_ENDPOINT / NOT_VERIFIED；旧局域网 IP、localhost、example.com 和 XML namespace 属历史示例/占位符。未执行任何 ADB 命令、curl POST、设备设置修改或远程 endpoint 请求。
- 对 8 份高风险治理/诊断文档进行凭据赋值模式抽查，未发现匹配的字面凭据赋值。仍不能据此宣称全仓库没有敏感值。
- 关键路径抽查与有限凭据检查完成；所有文档正文中的命令参数、包名/组件名、部署端口、手工路径和日期/状态仍未逐项完成语义核验。P4-19 继续 OPEN；后续只处理文档治理剩余项，不执行命令、不改生产运行时代码。
- Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`；P4-19 后接续顺序见 DOC-038。


## DOC-040：P4-19 ADB 调试命令语义与副作用核验（2026-12-08）

- 生产当前 `app/build.gradle` 的 `applicationId` 为 `com.example.devicefinder`；Manifest 声明 `.TrackingService`。因此 ADB Cheat Sheet 中的 `com.example.devicefinder/.TrackingService` 组件路径与当前生产包名/服务组件匹配。
- 只读检查当前 `TrackingService.java`：`ACTION_UPDATE_SERVER` 读取 `server_url` 并调用 `saveNewServerUrl()` 后触发 `sendReport()`；`ACTION_UPDATE_CONFIG_URL` 读取 `config_url` 并调用 `handleUpdateConfigUrl()`；`ACTION_UPLOAD_LOG` 读取 `temp_url` 与 `clear_after` 并调用 `uploadLog()`。这些不是无副作用诊断命令，分别会修改服务端地址、更新配置 URL、上传日志（并可能按参数清理）。
- ADB Cheat Sheet 中 `your_private_secret_key` 是占位符；历史 `dingwei.bai001.de5.net` endpoint 仍 NOT_VERIFIED。没有执行命令、没有上传日志、没有修改设备或服务配置。
- 已在生产文档目录中增加明确执行风险提示。该核验只覆盖上述三类 ADB action；其余 ADB/部署命令仍需逐条核对参数、权限、破坏性和目标设备，P4-19 保持 OPEN。
- 未修改任何运行时代码、测试代码、协议、schema、依赖、workflow、测试仓库或 TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-041：P4-19 ADB Cheat Sheet 高副作用命令风险核验（2026-12-08）

- 只读核对当前 `TrackingService.java` 的 ADB action：`ACTION_TEST_LOW_BATTERY` 会调用 `sendLowBatterySms(15)`；该方法从 `device_finder_prefs.emergency_sms_number` 读取号码并调用 `SmsManager.sendTextMessage()`，属于真实短信副作用。`ACTION_CLEAR_HISTORY` 清空 `msg_history`；`ACTION_PLAY_ALARM` 在需要时会将 RingerMode 切到 NORMAL；`ACTION_LOCATE_ONCE` 触发单次定位和报告；`ACTION_FORCE_REPORT` 触发主动报告。
- 其他命令的明确副作用：`ACTION_UPDATE_RUNTIME_CONFIG` 修改上报间隔/精度/传感器/Wi-Fi Lock 配置；`ACTION_RESTART_UDP` 请求重启 Rescue Listener；`ACTION_UPLOAD_LOG` 上传日志且 `clear_after=true` 会请求清理；`ACTION_UPDATE_SERVER` / `ACTION_UPDATE_CONFIG_URL` 修改远程 URL；ADB `pm clear` 会清除应用数据；`svc wifi/data` 改变网络开关；`cmd notification set_dnd` 改变勿扰模式；`pm disable/enable` 改变 Launcher alias 状态。
- 这些命令不能作为普通只读诊断步骤。已在生产目录将风险说明补充到 ADB Cheat Sheet 的目录说明；不修改历史命令正文，不执行命令，不发短信、不上传日志、不切换设备网络、不清除设备数据。
- 本轮完成 ADB Cheat Sheet 主要高副作用 action 的源码语义核验；其余 ADB/部署命令仍需按设备/ROM/权限/参数逐条复核。P4-19 仍 OPEN。
- 未修改运行时代码、测试代码、协议、schema、依赖、workflow、测试仓库或 TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-042：P4-19 Simulator Run Guide 命令与路径核验（2026-12-08）

- 生产与测试两版 `LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE.md` 的 9 条命令一致：Python 版本查询、`run_unittest_report.py` 指定测试、requirements 安装、unittest discover、`--profile-memory`。
- 两仓库均存在 `tools/run_unittest_report.py`（同 Blob `1991218...`）；脚本参数解析明确支持 `--start-dir`、`--pattern`、`--profile-memory`。两仓库均存在 `requirements-rescue2-admin.txt` 与 `requirements-lan-p2p.txt`，且同 Blob。`tests/test_lan_p2p_three_node_simulator.py` 两边均存在且同 Blob `056dcb4...`。
- 只做静态路径/参数核验，未安装依赖、未执行 Python 测试命令；实际运行结果仍以对应 CI/环境为准。此命令组无发现需要修正项。
- 其他文档中的命令/路径仍待分批语义核验；P4-19 保持 OPEN。未修改测试仓库或任何运行时代码/测试/依赖/workflow/TODO checkbox。


## DOC-043：P4-19 统一目录覆盖完整性修正（2026-12-08）

- 对生产 `feature/lan-p2p-v2-only` 与测试 `test/ts-net-01-p0-ingress-lease-20261205` 最新 Git Tree 做并集，生产 61 Markdown + 5 TXT，测试 54 Markdown + 5 TXT，两个 Tree 均 `truncated=false`。双仓库唯一文档路径并集 69 项，其中包含生产目录自身的 `DOCUMENT_CATALOG_P4-18.md`。
- 将统一目录 67 个条目逐项映射到 Git Tree 后，发现只有 `docs/README.md` 未列入；三个测试仓库独有报告已通过跨仓库链接列入，未发现其他缺项或多余目标。
- 已补充 `README.md` 目录条目，目录现在 68 项，覆盖全部文档路径（目录自身不列为自身条目）；README/目录相对路径此前验证无缺失。
- P4-19 仍待其他文档正文命令语义、日期/状态一致性和最终接续入口验收；本修正只涉及生产 Markdown，不改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。


## DOC-044：P4-19 后 Stage 0 接续顺序冲突修正（2026-12-08）

- 复核 `LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 文末 2026-12-08 TS-NET-02 只读审计记录，发现其“下一步先明确多路径首发/Primary-loss 语义”与用户随后明确的恢复约束不一致：P4-19 关闭后必须先完成 Python 三服务真实 Listener 服务级 Harness 后续复现；在复现和边界报告完成前，不并行扩大其他局部审计。
- 已在专题进度文档追加更晚的接续顺序校准，保留原 TS-NET-02 审计作为历史记录，但明确将其下一步延期；GOVERNANCE_MASTER §4/§6 与 TS-NET-01 计划 §0.40.35 统一指向 Listener rebind / old Socket / queued Dispatcher generation-owner handoff、Armbian systemd StopTimeout、HTTP/SQLite 硬停止预算。
- 现有 P0-1～P0-5 Run 47982911095 和 P4-15 shutdown Run 48027387023 不覆盖 Listener rebind 与 systemd 现场停止；不能将其当作后续缺口已关闭。
- 仅更新生产文档，未修改测试仓库或 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-045：P4-19 ADB Shell 启动权限边界补充（2026-12-08）

- 进一步核对生产 `AndroidManifest.xml`：`.TrackingService` 明确为 `android:exported="false"`；`applicationId` 为 `com.example.devicefinder`。因此 ADB Cheat Sheet 的包名/组件路径与当前源码一致、action 名称也存在，但不能仅凭代码分支存在就保证 `adb shell am startservice -n .../.TrackingService` 在所有 Android API/OEM 上可由 shell UID 启动。
- 当前没有在真机/模拟器上执行这些命令；shell UID 对 non-exported Service 的实际启动权限、后台启动限制、Foreground Service 类型/权限要求均标记 `NOT DEVICE VERIFIED`。不能把静态源码核对说成命令已可运行。
- Manifest 中 `.DialerReceiver` 是 exported=true，列出的 `android_secret_code` host 包含 8866/7788/5566/9900，ADB Cheat Sheet 的四个 SECRET_CODE 值与 Manifest 一致；但系统/ROM 对受保护广播的 shell 注入行为仍未现场验证。
- 已在目录警示中补充 `TrackingService exported=false` 的限制；不修改 Manifest、不改变 Service 导出策略、不执行 ADB 命令。P4-19 保持 OPEN。


## DOC-046：P4-19 测试 README 跨仓库入口复核（2026-12-08）

- 重新读取测试仓库 `test/ts-net-01-p0-ingress-lease-20261205` 的 `docs/README.md`，发现 3 个跨仓库链接，均明确指向生产 `feature/lan-p2p-v2-only`：`REPOSITORY_BRANCH_REGISTER.md`、`DOCUMENT_CATALOG_P4-18.md`、`DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md`。
- 三个目标文件均在生产权威分支存在；链接使用包含斜杠的完整 branch path，解析正确。测试 README 仍只作隔离文档导航，不覆盖生产权威状态。
- 这是在 DOC-033 生产高引用文档 148 个 GitHub URL 核验之外，对测试 README 跨仓库入口的补充；不将其混入 DOC-033 的原统计范围。
- 未修改测试仓库或任何运行时代码/测试/协议/schema/依赖/workflow/TODO checkbox。P4-19 仍 OPEN。


## DOC-047：P4-19 全文档 GitHub URL 审计范围重新界定（2026-12-08）

- DOC-033 的 148 个唯一 GitHub URL 只来自 10 份高引用文档，不代表 61 份生产 Markdown、54 份测试 Markdown及根目录历史 TXT 的全部 GitHub 外链已完成核验。
- 本轮对其余专题文档分批提取时，额外发现 upstream IPMSG/Feiq/LanChat 项目链接，以及多个更早的生产/测试 Actions Run、PR 链接。各批提取结果存在重复，尚未形成全仓库去重总表，也尚未逐条读取这些新增 Run/PR/upstream URL。
- 因此当前可确认：DOC-033 的 134 Actions Run、7 PR、5 跨仓库文件链接、2 仓库根链接在其限定范围内已核验；DOC-046 的测试 README 三条跨仓库链接已核验。**全仓库 GitHub URL 审计仍 OPEN**，不得将 148 个计数描述成全量文档总数。
- 下一批需对剩余专题文档 URL 做全量去重，分别分类 Actions Run / PR / blob / upstream repository，再按类别验证；历史失败 Run 需保留为失败事实，不能只检查 URL 存在性。
- 本轮仅修正审计范围和待办，不修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-048：P4-19 测试仓库独有证据文档 Actions Run 复核（2026-12-08）

- 本轮读取测试权威分支 `test/ts-net-01-p0-ingress-lease-20261205` 的三份测试仓库独有证据文档：`docs/TEST_EVIDENCE_REGISTER.md`、`docs/TS_DB_06_STORAGE_PRESSURE_VALIDATION.md`、`docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md`。共提取并去重 30 个 GitHub Actions Run URL，逐条读取 GitHub Run API 状态。
- 结果：30/30 均为 `completed`；20 个 `success`、10 个 `failure`；0 个 `in_progress`、0 个无法读取。失败 ID：46765399546、46806955520、46818936707、46819761023、47779520445、47780169416、47780612728、47781928090、47782666559、47923735430。成功 ID：46817694652、46820903943、46825787742、46833148923、46855931048、46881280116、46883571471、47008816846、47047132814、47778110625、47780798949、47781137806、47783287014、47783852835、47801533284、47916893507、47924159684、47955769174、47982911095、48027387023。
- 失败记录均保留为历史失败事实；后续成功 Run 不覆盖早期失败。Run `47982911095` 和 `48027387023` 为成功，但仅分别证明对应 Harness/P4-15 shutdown 工作流通过，不证明 Listener rebind 代际交接或 Armbian systemd 实际 StopTimeout 已验收。
- 本统计只覆盖上述三份测试独有文档的 30 个 URL；可能与 DOC-033 的 10 份高引用文档范围存在重复，不与 DOC-033 统计直接相加。其余专题文档 URL 尚未完成全量去重及逐条读取，P4-19 仍 OPEN。
- 未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox；仅追加生产审计记录。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-049：P4-19 上游参考仓库入口可达性（2026-12-08）

- 对专题文档引用的 6 个上游 GitHub 仓库入口执行 GitHub Repository API 读取：`shirouzu/ipmsg`、`zyqg/feiq-android`、`thtbee/nectarlink`、`getknit/knit`、`zyqg/LanChat`、`blurpy/kouchat`，6/6 均可读取，仓库名称与 URL 对应，无 404/权限错误。
- 这是仓库根入口可达性核验，不等于仓库内容/协议正确性审计，也不代表文档引用的具体 branch/tag/commit/blob 内容已逐项复核。引用源码行/协议字段仍需在相关技术专题审计中验证。
- 本轮未修改测试仓库或任何 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox；仅追加生产审计记录。P4-19 仍 OPEN。


## DOC-050：P4-19 测试分支差异文档引用的生产历史 Run 抽样复核（2026-12-08）

- 最新双仓库 Tree 比对发现同名文档 Blob 不同的路径为 15 份（此前历史快照中的 20 份已随分支更新变化，不能继续沿用旧数量）。对测试分支这 15 份差异文档抽取外链得到 95 个唯一 URL，主要为生产仓库 Actions Run 历史链接；该 95 项尚未全量核验。
- 本轮对其中 20 个代表性 Actions Run 逐条读取 API：`45980782340`、`45981692678`、`45984239869`、`45984421449`、`45984525071`、`45986410871`、`45986436210`、`45986488456`、`45988859572`、`45989057403`、`45989092125`、`46030626544`、`46030618890`、`46031571050`、`46034311338`、`44984288925`、`44983112090`、`44986264043`、`44985996764`、`44985771503`。20/20 均为 `completed / success`；其中 4 个为 `pull_request` 事件，其余为 `push` 事件。
- 上述结果仅表示这些历史工作流 Run 可读取且结论成功，不代表其所关联的当前生产 HEAD 或当前代码状态。该 15 份差异文档中共有 91 个唯一 Actions Run ID；20 个样本之外剩余 71 个 Run ID，已在 DOC-051 中完成逐条状态读取。另有 1 个 PR URL 与 3 个跨仓库 blob URL，分类核验见 DOC-051。
- 本轮未修改测试仓库或 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox；仅追加生产审计记录。P4-19 仍 OPEN，Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

## DOC-051：P4-19 测试分支差异文档 GitHub URL 全量去重与核验（2026-12-08）

- 在测试权威分支 test/ts-net-01-p0-ingress-lease-20261205 的 15 份同名不同 Blob 文档中重新提取 URL：共 116 次出现、95 个唯一 URL。分类为 91 个 Actions Run、1 个生产 PR、3 个生产跨仓库 blob 文件链接；URL 出现次数与唯一 URL 数量分开统计。
- 91 个 Actions Run 均逐条读取所属仓库的 GitHub Run API：91/91 为 completed，0 个 in_progress，0 个无法读取；总体 89 个 success、2 个 failure。DOC-050 已核验的 20 个样本均成功；其余 71 个 Run ID 已完成核验。历史失败 Run 为 46545875291、46515256125，均为生产仓库 Build APK 工作流，失败 job 均为 validate-python / Validate Python communication services；其他相关模拟器/Rescue2 验证 job 成功，Android build job skipped。失败记录保留，不以其他历史成功 Run 覆盖。
- 其余 4 个唯一 URL 分类核验：生产 PR #1 可读取，当前状态 Open、未合并，head SHA 与生产权威分支当前 HEAD 一致；3 个 blob URL 分别指向生产分支的 docs/REPOSITORY_BRANCH_REGISTER.md、docs/DOCUMENT_CATALOG_P4-18.md、docs/DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md，均可读取。
- 该结果只关闭上述 15 份差异文档中的 GitHub URL 去重与链接目标可达性核验；不代表链接所指历史代码、协议或测试语义已重新审计，也不代表历史 Run 成功等于当前 HEAD CI 通过。DOC-049 的 6 个上游仓库根入口可达性结论仍是独立范围，不扩大为具体源码版本审计。
- 本轮未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox；仅追加生产审计 Markdown。P4-19 仍 OPEN，待命令/路径/日期状态一致性终审及最终接续入口验收。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
## DOC-052：P4-19 ADB action 映射与三节点仿真命令入口核验（2026-12-08）

- ADB_Debug_Cheatsheet.txt 共提取 18 个唯一 TrackingService action 名称；18/18 均在当前生产 TrackingService.java 的 onStartCommand 分支中找到对应处理。当前 applicationId 为 com.example.devicefinder，与速查表组件路径一致。
- 静态核验确认这些 action 并非全部只读：包含修改 server/config URL、触发上报/定位/心跳维护、更新运行时参数、清空消息历史、上传日志（clear_after 可触发清理）、重启 UDP Listener、播放警报，以及 ACTION_TEST_LOW_BATTERY 调用 sendLowBatterySms(15) 发送真实短信。执行前必须明确授权并核对设备/参数；本轮未执行任何 ADB 命令。
- AndroidManifest.xml 声明 TrackingService exported=false。ADB 速查表的显式组件命令虽与 applicationId/组件名一致，但 shell UID 在目标 Android API/OEM 上能否启动该服务仍为 NOT DEVICE VERIFIED；不得把 action 存在误写成命令可运行。SECRET_CODE host 值与 Manifest 一致，shell 注入行为仍未现场验证。
- 发现 docs/LAN_P2P_THREE_NODE_SIMULATION.md 的直接模块命令使用 tests.test_lan_p2p_three_node_simulator，但仓库 tests/ 下不存在 __init__.py。为避免依赖环境中是否存在同名第三方 tests 包，已将生产与测试仓库该段命令同步为当前 build.yml 实际使用的 runner：python tools/run_unittest_report.py --start-dir tests --pattern test_lan_p2p_three_node_simulator.py。脚本、测试文件和两个参数均存在；这是与 CI 一致的入口，未在本轮本地执行。
- CHANGELOG.txt 在目录中明确标为截至 v8.66（2026-11-25）的历史版本日志；Guide.txt 明确标为历史源码/部署快照，含 192.168.1.123 旧测试地址/endpoint。两者不作为当前运行配置，不擅自替换历史值。Simulator Cross-Platform Run Guide 的参数/路径核验见 DOC-042。
- 本轮只修改生产/测试文档，不修改 runtime、tests、protocol、schema、dependencies 或 workflow；未执行 ADB、短信、上传、网络切换或设备清理操作。其他专题文档正文命令/路径及日期/状态语义仍需终审，P4-19 继续 OPEN。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
## DOC-053：P4-19 双仓库分支名与权威 HEAD 实时刷新（2026-12-08）

- 重新读取生产与测试仓库 Branch API，生产 7 个、测试 20 个，共 27 个分支；数量未变化。此前 P4-17 对 27 个分支 Git Tree 的完整性核验为 truncated=false；本轮只刷新分支名/HEAD，不将此前 Tree 核验描述为本轮重新执行。
- 两个权威分支在本次登记提交前的 HEAD：生产 feature/lan-p2p-v2-only 为 804f795e737be34440b76c22919a9de4229388af；测试 test/ts-net-01-p0-ingress-lease-20261205 为 9e0352f99b7a5d746bb2425e4376eccda85b406c。测试分支 HEAD 仅为文档命令修正，不改变 P4-15/P0 Harness 的历史被测 SHA。
- 生产 PR #1 Open、未合并，head SHA 与本次登记提交前生产权威 HEAD 一致。两个权威 HEAD 均无精确 Push Run、Check Runs=0；docs-only 未触发 CI。
- 本轮没有重审其他 25 个分支的 compare/PR/Tree 内容，不改变既有保留/隔离/禁止合并结论。P4-19 仍待剩余命令/路径/日期状态终审；Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
## DOC-054：P4-19 R-08 WINDOW 策略决策与实现差距一致性核验（2026-12-08）

- 文档冲突：生产/测试的 LAN_P2P_TODO.md 末尾仍将 WINDOW 与 FIRST_FLIGHT 作为待选产品契约；LAN_P2P_SIMULATOR_RISK_GRAPH.md 仍把缺少 flight identity 视为未决风险；LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md 的 2026-12-01 记录也保留该旧待决表述。LAN_P2P_RELIABLE_DELIVERY_DESIGN.md 与验收矩阵的旧章节仍把固定 10 秒和首次实际发送开窗写成规范口径。
- 已按当前决策统一校准两仓库可用文档：R-08 采用 WINDOW 单策略，不实现 FIRST_FLIGHT，不新增 flight ID/nonce；窗口时长可配置，在消息创建时快照并持久化绝对 deadline，配置变更只影响新消息；窗口关闭只禁止新增 Peer，不停止已准入目标的 ACK、重试和恢复。默认时长候选 2/5/10 秒尚未定稿。历史条目保留为历史快照，不删除旧证据。
- 当前生产代码静态核验发现明确实现差距：Android LanChatRetryPolicy.FIRST_DISCOVERY_WINDOW_MS=10,000；LanChatStore 在 beginOrReadDiscoveryWindow 首次启动发现窗口时写入 deadline，而不是消息创建时；Python lan_p2p_core.FIRST_DISCOVERY_WINDOW_MS=10,000，begin_outgoing_discovery_window 在首次实际 UDP dispatch 时使用默认值。两端当前均未在消息创建时读取可配置时长并固定持久化绝对 deadline，因此当前代码不等于已满足新决策。
- Android finalizeDiscoveryMessage() 按 target 总数、ACK 数和剩余 retry budget 计算 settle 状态，具备区分空目标与已有目标的结构；但“窗口关闭后已准入目标的 ACK/重试/恢复继续”仍应作为显式跨端验收断言，不能仅凭该静态结构宣布动态闭环完成。
- 已更新生产与测试仓库的架构决策、可靠投递设计、验收矩阵、TODO、风险图谱和专题进度；生产另更新 TODO 审计映射行标题，checkbox 总数/勾选数/未勾选数不变（该分组仍 5 项、1 已勾选、4 未勾选）。
- 本轮只修改 Markdown，不改 Android/Python runtime、tests、protocol、schema、dependencies 或 workflow；未改变当前执行顺序。P4-19 关闭后仍先完成 Python Listener 服务级 Harness 后续复现与边界报告；R-08 实施另行排期。P4-19 仍 OPEN，Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
## DOC-055：P4-19 总控旧快照纠偏与最新分支状态核对（2026-12-08）

- 重新读取 Branch API：生产 7 个、测试 20 个，共 27 个。生产权威分支本次总控提交前 HEAD 为 043aaa4cbbf191ee10eb86252f61fd329634aa5f；测试权威分支 HEAD 为 d7462d73185231b90ac50ae5017c3a6f98df5501。
- 生产 PR #1 Open / 未合并，head 与本次总控提交前生产 HEAD 一致。生产当前 HEAD 对应 docs-only，Push Run=0、Check Runs=0；测试当前 HEAD 对应 docs-only，Push Run=0、Check Runs=0。
- 纠正治理总控中仍残留的 DOC-050 旧口径：测试差异文档 95 个唯一 URL 已由 DOC-051 全量分类核验，91 Run 为 89 success/2 failure、1 PR、3 blob。DOC-052 与 DOC-054 分别补充命令入口/ADB副作用和 R-08 WINDOW 决策一致性。
- 更新 TS-NET-01 表中的测试文档 HEAD，标注 DOC-032 的旧恢复 HEAD 为历史快照，并将 P4-19 剩余工作准确限定为其余专题正文命令/路径、安全副作用、日期/状态一致性和最终接续入口验收。
- 本轮只修改 Markdown，不改 runtime/tests/protocol/schema/dependencies/workflow。P4-19 仍 OPEN；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。
## DOC-056：P4-19 Armbian systemd 手工路径与有效属性证据边界校正（2026-12-08）

- 可确认的设备证据：Armbian unit 路径为 /etc/systemd/system/devicefinder.service；此前 status 显示 loaded/enabled/active；进程列表观察到 root 运行 /usr/bin/python3 -u /root/server2.py；UDP 8888 曾由该进程绑定；曾观察到 systemd Stopping → Deactivated successfully → Stopped → Started 序列。这只证明 systemd 管理和一次进程级 stop/start。
- 不可确认的配置：unit 文件内容未取得；ExecStart 的 systemd 属性、WorkingDirectory、User、EnvironmentFile、Restart、RestartSec、KillSignal、TimeoutStopSec/TimeoutStopUSec、SendSIGKILL、ExecStop/ExecStopPost 均没有可追溯原始 unit/systemctl show 输出。进程命令行不等于 unit 文件 ExecStart 证据。
- TS_NET_01 专项计划和治理总控旧段落曾记载 Restart=always、RestartSec=3s、KillSignal=SIGTERM、TimeoutStopUSec=10s、SendSIGKILL=yes；但治理事件 2026-12-06 明确记载当时尚未取得 unit 内容或 systemctl show 有效属性。该数值组已统一降级为 HISTORICAL_CLAIM / NOT VERIFIED，不得把 10s 当作已确认停止预算；此前 7.5s 内部 deadline 仅为未核实 10s 基础上的历史草案。
- 已修正生产 TS_NET_01 计划、TrackingService 风险台账和治理总控中的上述过度确定表述；保留原始历史记录，但明确其证据等级。下一阶段需在 Armbian 主机重新读取 systemctl cat/show devicefinder，保存原始输出，再基于实际有效 TimeoutStopUSec 设计停止预算；不能以 Linux 子进程 CI 代替。
- 本轮只修改 Markdown，不改 runtime/tests/protocol/schema/dependencies/workflow，也未连接或操作 Armbian 设备。P4-19 仍 OPEN；Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
## DOC-057：P4-19 66 份 Markdown/TXT 凭据模式扫描（2026-12-08）

- 按生产权威分支当前 66 份 Markdown/TXT 文件清单，执行模式扫描：password/passwd/secret/token/API key/access key/authorization 的带引号赋值、PEM private-key 标记、常见 GitHub PAT 与 AWS access-key 格式；并检查 URL/文本中的认证占位符。
- 未发现非占位的字面凭据赋值、PEM private key 标记、GitHub PAT 或 AWS access-key 格式。Guide.txt 中 AUTH_TOKEN/RESCUE_SECRET 为空值或占位符；另两处匹配是变量引用（receivedPassword = parts[1]、TOKEN = AUTH_TOKEN），不是硬编码凭据。ADB Cheat Sheet 中 your_private_secret_key 为占位符，见 DOC-039。
- 范围边界：这是 66 份文档文本的关键词/格式模式扫描，不是完整 secret scanner；不覆盖任意高熵字符串、全部源代码、Git 历史、Actions artifacts 或外部部署主机。不能据此宣称整个仓库绝无秘密。
- 与 DOC-056 联合结论：systemd unit 路径和进程运行信息有历史设备证据；TimeoutStopSec/TimeoutStopUSec 等有效属性没有可追溯原始输出，旧 10s 数值降级为 HISTORICAL_CLAIM / NOT VERIFIED。
- 本轮只读扫描，没有执行任何命令、上传、短信、网络切换或设备清理；未修改 runtime/tests/protocol/schema/dependencies/workflow。P4-19 仍 OPEN，待剩余命令/手工路径语义、日期/状态一致性和最终接续入口验收。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
## DOC-058：P4-19 全部 66 份文档的仓库路径引用核验（2026-12-08）

- 对生产权威分支全部 66 份 Markdown/TXT 文档提取仓库内文件路径引用，并与当前生产 Git Tree 对照；生产仓库内引用均可解析。部分文档明确引用测试仓库/历史隔离分支文件，不能因其不在生产 Tree 就判为断链。
- 已逐项核实所有跨仓库/测试专用路径：当前测试权威分支包含 docs/TEST_EVIDENCE_REGISTER.md、docs/TS_DB_06_STORAGE_PRESSURE_VALIDATION.md、docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md、tests/fixtures/ts_net_01_python_baseline.json、tests/test_ts_net_01_outbox_process_restart_recovery.py、tests/test_ts_net_01_chat_rescue2_listener_shutdown.py、tests/test_ts_net_01_server2_bind_failure_threads.py、tests/test_ts_net_01_server2_sigterm_shutdown.py、tests/test_ts_net_01_server2_subprocess_shutdown.py、tests/test_ts_net_01_python_shutdown_audit.py，以及两份 app/src/test/... 测试文件；历史 TS-DB-02 文档 docs/TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md 存在于测试分支 test/ts-data-02-log-upload-snapshot。以上路径均读取成功。
- 文档引用的 Armbian 绝对路径 `/etc/systemd/system/devicefinder.service`、`/usr/bin/python3`、`/root/server2.py` 均有历史设备证据；unit 文件内容和 systemd 有效属性仍未取得。该边界见 DOC-056。
- 本轮路径扫描没有发现未解析的仓库文件引用；README 交叉仓库链接目标存在。此前相对 Markdown 链接/锚点扫描与目录覆盖结果见 DOC-043。此项关闭的是文件路径存在性核验，不等于对每条历史路径背后的命令行为、设备权限或运行效果完成验证。
- 本轮只读核验，未修改测试仓库、runtime、tests、protocol、schema、dependencies 或 workflow。P4-19 仍 OPEN，待剩余命令语义/安全副作用、日期/状态一致性和最终接续入口验收。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。

## DOC-059：P4-19 其余专题文档外链核验批次记录（2026-12-08）

- 本轮以生产权威分支当前 66 份 Markdown/TXT 文件为范围，按路径分成五组读取全部文档正文并提取 URL。各组文档数为 12/12/12/12/18；组内唯一 URL 数分别为 42/127/55/46/98。该数值是各组内部去重结果，组间重复尚未合并为全仓库唯一 URL 总数，不能相加宣称全局唯一链接数。
- 在前述提取结果中，本轮逐条读取了若干尚未在 DOC-048/DOC-051 明确覆盖的历史 Actions Run。第一组 29 个 Run 全部 completed/success。第二组 55 个 Run 全部 completed，其中 48 success、7 failure；失败 ID：46339125458、46347382698、46347416645、46515256125、46543013184、46543397752、46545875291。失败 job 分布：5 个 Build APK job 的 Build APK step 失败；2 个 validate-python job 的 Validate Python communication services step 失败；相关模拟器/Rescue2/Windows Socket job 均成功，部分 Android build 按路径过滤 skipped。
- 第三组中跨前两组未见过的 6 个 Run 已读取：生产 47116748517、45780217731 success；生产 45883687354、46119562906 的 Build APK step failure；生产 47493794802 的 Python communication services step failure；测试 46849601971 success。第四组中新增读取 15 个 Run：9 success、6 failure；失败为测试仓库 47736417589、47736462804（Python communication services）、47737273301、47750553542、47750942073、47764827332（Build APK）。所有上述 Run 均为 completed；失败均保留为历史失败事实，不以同 SHA 或后续成功 Run 覆盖。
- 对失败 Run 的 Jobs API 进一步读取，确认失败 job/step 如上；这仅解释历史失败发生在哪个 job，不表示相应代码缺陷当前仍存在或已被当前 HEAD 验收。
- 非 Run 外链分类：Android Developers 的 TetheringManager.TetheringEventCallback、TetheringInterface、WifiManager#reportCreateInterfaceImpact 三个 API 页面均可打开；IPMSG prot-eng.txt、protocol.txt 两个 master 文件可读取；六个上游参考仓库根入口可达性见 DOC-049。测试仓库 PR #1/#2/#4 当前 Open，PR #3/#5 Closed 且未合并；生产 PR #2 Closed/Merged；PR #1 当前 Open 且 head 与生产权威分支一致。测试仓库三份跨仓库文档链接目标均可读取。
- Android Googlesource ConnectivityManager.java 固定 commit 链接本轮无法由当前读取工具打开，标记为 TOOL_UNAVAILABLE / NOT VERIFIED，不把它当作有效或失效。内网 IP、localhost、示例域名/占位 URL 属于环境或示例引用，不可用公网可达性验证替代设备/配置验证。
- 本轮完成的是分组提取和一批 Run/非 Run 目标可达性核验；组间 URL 全局去重、剩余 Actions Run 状态读取、专题文档命令/日期状态终审仍未完成。P4-19 保持 OPEN，Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox；仅追加生产治理审计文档。


## DOC-060：P4-19 追加历史 Actions Run 失败记录复核（2026-12-08）

- 在继续读取生产权威分支 66 份 Markdown/TXT 文档引用的历史 Actions Run 时，发现 DOC-059 尚未登记的测试仓库历史失败记录。逐条读取 Run API，并对失败项读取 Jobs API，确认以下 Run 均为 completed/failure：
  - `47710130785`：`validate-python` job 的 `Validate Python communication services` step 失败；三节点模拟器、Rescue2、Windows Socket 等相关 job 成功，Android build job skipped。
  - `47714111337`、`47724976328`、`47725216793`、`47725615517`、`47730198556`、`47730547556`、`47730955391`：均为 `build` job 的 `Build APK` step 失败；对应 Python、三节点模拟器、Rescue2、Windows Socket 验证 job 成功。
- 以上 8 个 Run 均来自测试仓库 `shua00/rebackmyphone3test` 的历史分支 `test/ts-net-01-p0-ingress-lease-20261205`。失败项均保留为历史失败事实；不能据此推断当前 HEAD 仍有相同问题，也不能以同分支后续成功 Run 覆盖。
- 本轮同时抽取并读取了若干其他历史 Run，确认其中有生产仓库历史 push/PR Run、测试仓库 workflow_dispatch/push Run，以及其他专题分支 Run；不同分支、事件、SHA 的历史结果不得替代当前权威 HEAD 验收。本条不宣称已完成跨 66 份文档的 URL 全局去重，也不将分组唯一数相加为全局数。
- P4-19 剩余工作仍包括：形成可复算的全仓库 URL 全局去重表；确保所有唯一 Actions Run / PR / blob / upstream / API 文档链接均按仓库与目标分类完成逐项核验；完成剩余命令/路径/日期状态终审及最终接续入口验收。P4-19 继续 OPEN，Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 本轮只追加生产审计 Markdown；未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。docs-only 提交无匹配 CI 时不标记为 CI 通过。


## DOC-061：P4-19 非 Run 外链与 PR 状态复核补充（2026-12-08）

- 本轮重新从生产权威分支当前 66 份 Markdown/TXT 文档读取 URL 引用，采用将中文句读符号纳入 URL 终止边界的提取方式。确认文档正文中的 URL 与相邻中文说明有直接粘连的情况（例如内网基础 URL 后紧接中文分号说明、Actions URL 后紧接“；HEAD”），这属于抽取器边界问题，不应把相邻说明文本误判为 URL 路径的一部分。全仓库跨组唯一 URL 集合仍需统一归并并生成可复算明细，本条不宣称全局唯一链接总数已完成。
- 重新核验 PR API：生产 PR #1 Open、未合并，head 为当前生产权威分支；生产 PR #2 Closed/Merged。测试 PR #1、#2、#4 Open；测试 PR #3、#5 Closed 且未合并。状态均为本轮实时 API 快照，不覆盖历史文档中不同日期的状态。
- 生产文档引用的四个测试仓库文档目标均已成功读取：
  - `test/ts-db-06-storage-pressure:docs/TS_DB_06_STORAGE_PRESSURE_VALIDATION.md`
  - `test/ts-net-01-p0-ingress-lease-20261205:docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md`
  - `test/ts-net-01-p0-ingress-lease-20261205:docs/TEST_EVIDENCE_REGISTER.md`
  - `test/ts-data-02-log-upload-snapshot:docs/TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md`
- 六个上游参考仓库 API 均返回可访问且未归档：`thtbee/nectarlink`、`getknit/knit`、`zyqg/feiq-android`、`zyqg/LanChat`、`blurpy/kouchat`、`shirouzu/ipmsg`。这是仓库入口存在性/元数据核验，不代表对其当前代码、协议兼容性或引用内容完成技术审查。
- Android 官方 API 页面 `TetheringManager.TetheringEventCallback`、`TetheringInterface`、`WifiManager#reportCreateInterfaceImpact` 均可打开，且 WifiManager 页面中可定位到该方法说明。Android Googlesource 固定 commit 的 `ConnectivityManager.java` 本轮也成功打开并读取到源码正文；因此 DOC-059 中该链接的 `TOOL_UNAVAILABLE / NOT VERIFIED` 是旧工具快照，本轮状态更新为 `VERIFIED_ACCESSIBLE`。可访问性不替代 API level、权限和设备 OEM 支持验证。
- P4-19 仍未完成：跨 66 份文档的全局 URL 去重与明细表、剩余 Actions Run 的完整状态/Job 核验、全部专题命令/手工路径/副作用/日期状态终审、最终接续入口验收仍未关闭。P4-19 保持 OPEN，Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 本轮仅追加生产 Markdown 审计记录；未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。docs-only 提交无匹配 CI 时不标记为 CI 通过。


## DOC-062：P4-19 全量文档重读与 URL 分组提取复核（2026-12-08）

- 本轮重新从生产权威分支 HEAD `46d16c62756d5b071a3b513536922ee3a3ff1f09` 读取 Git Tree，结果 `truncated=false`，Markdown/TXT 共 66 份；随后 66/66 份均成功读取正文。
- 按 17/17/17/15 份分四组提取 URL。各组提取到的 URL 出现次数为 149/164/117/117，组内唯一数为 97/110/96/71。四组总出现次数 547，组内唯一数合计 374；**374 不是全仓库全局唯一数**，因为尚未跨组归并。此前 DOC-059/061 的旧分组结果不能与本轮结果混算。
- 本轮提取边界排除了空白、Markdown/HTML常见分隔符和中文句读符号，并去掉末尾句读符号；仍发现需要单独处理的边界类型：URL 内部括号/签名（如 Android API 方法锚点）、模板占位符和 Markdown 包裹语法。故本轮结果是全量重读后的分组候选集合，不作为最终全局 URL 数或逐链接核验完成声明。
- 已识别分类方向包括 Actions Run、PR、GitHub 文件/仓库、Android Developers、Android Googlesource、内网/localhost/示例占位 URL及普通外部 URL。大量 Actions Run 仍须跨组归并后逐项对照历史核验台账，不能把文档中存在链接视为该 Run 已验证。
- P4-19 仍 OPEN。剩余硬缺口：修正括号/占位符边界并形成跨组全局唯一 URL 清单；将每个 Actions Run 与既有历史核验记录做差集，逐个核验未覆盖项；完成命令/手工路径/权限副作用/日期状态终审；完成最终接续入口验收。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 本轮只读读取生产文档，未修改测试仓库、runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。此前两权威分支实时 HEAD：生产 `46d16c62756d5b071a3b513536922ee3a3ff1f09`；测试 `d7462d73185231b90ac50ae5017c3a6f98df5501`。


## DOC-063：文档索引第一轮收缩（2026-12-08）

- 将生产 `docs/README.md` 从逐项长说明改为按主题导航，保留唯一权威入口、生产/测试权威边界、专题主文档、历史快照和维护规则。
- 索引正文由 13,447 字符缩短至 8,440 字符（减少 5,007 字符，约 37.2%）。70 个本地链接经正确处理 `../` 根目录相对路径后全部解析到当前生产 Git Tree 中的文件；Git Tree `truncated=false`。
- 历史目录与文件树快照仍保留为历史证据，不再列入日常阅读路径。本批未删除文件，未修改测试仓库、代码、测试、协议、schema、依赖、workflow、分支、PR 或 TODO checkbox。
- 下一批收缩对象优先核对专题文档重复与历史进度内容，特别是 IPMsg 参考研究与 TrackingService 文档群；先迁移独有证据并扫描入链，再决定是否删除旧入口。文档收缩不改变 Stage 0 / P4-19 验收状态。

## DOC-064：IPMsg 研究文档三份收敛为两份（2026-12-08）

- 将 `IPMSG_ANDROID_REFERENCE_ANALYSIS_ZH.md` 中独有且仍有参考价值的内容迁入 `IPMSG_ANDROID_APK_REVERSE_ENGINEERING.md`：Clone APK SHA-256/MD5 与签名证据边界、公开协议/官方实现来源、BR_ENTRY/ANSENTRY 与 RECVMSG/READMSG 语义、Feiq Android 职责划分，以及旧版 V2 实施数字和审计清单的历史状态限定。
- 保留 `IPMSG_CLONE_1.1.11_REFERENCE_ANALYSIS.md` 作为 DEX 深度证据；保留 `IPMSG_ANDROID_APK_REVERSE_ENGINEERING.md` 作为综合研究入口。生产目录由 3 份收敛为 2 份；合并后综合文档 6650 字符，原两份合计 10816 字符，减少约 38.5%（按字符数）。
- 已扫描生产权威分支全部 66 份 Markdown/TXT 文档，66/66 读取成功；旧文件路径命中 README、P4-18 目录、历史文件清单、审计登记册及治理事件。已更新当前 README、P4-18 目录和可靠投递设计的入口；历史审计/治理事件与文件树清单保留为当时快照，不改写历史。
- 本批仅修改 Markdown 并删除已迁移的重复研究文件；不修改运行时代码、测试、协议、schema、依赖、workflow、TODO checkbox、分支策略或 PR 状态。docs-only 提交无匹配 CI 时不标记为 CI 通过。
- 测试仓库对应文档同步收敛，确保两个权威工作分支不保留内容重复的旧入口。收缩后实时 Git Tree 为生产 65 份、测试 58 份 Markdown/TXT；DOC-062 的 66 份生产文档 URL 分组提取是收缩前快照，必须按新的 65 份生产文档范围重新提取并做跨组全局去重/Actions Run 差集，不能沿用旧数作为当前全集。Stage 0、P4-19 状态不因本次文档收缩改变。

## DOC-065：TrackingService 实施进度文档收缩与证据保留（2026-12-08）

- 将生产 `TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md` 从 26,254 字符压缩为 4048 字符，减少约 84.6%。职责收敛为早期专题批次摘要、历史提交锚点和证据导航；不再重复风险台账的逐批细节，也不再将 2026-12-02 的 T0-A/T0-B 计划表述为当前下一步。
- 与生产风险台账对照：原进度文档 21 个唯一 Actions Run ID 均已出现在风险台账；有 8 个提交 SHA 未在风险台账重复出现，已在压缩版第 3 节逐项保留并标注用途。关键 TS-RES-01/02、TS-TEST-01、TS-DB-01～07、T0-A/T0-B 历史状态及隔离/生产验证边界均保留摘要。
- 更新生产 README 与 P4-18 目录，明确进度文档是历史索引；风险台账承载详细证据，治理总控承载当前状态。测试仓库同名进度文档职责不同，本批不镜像覆盖。
- 本批只修改 Markdown；不修改运行时代码、测试、协议、schema、依赖、workflow、分支、PR 或 TODO checkbox。docs-only 提交无匹配 CI 时不标记为 CI 通过。
- 本次压缩是生产历史索引收敛，不改变 Stage 0、P4-19、TS-NET-01 或任何隔离候选的验收/授权状态。

## DOC-066：TrackingService 稳定性治理总纲去重（2026-12-08）

- 将 `TRACKING_SERVICE_STABILITY_GOVERNANCE.md` 中重复的 TS-DB-01～07 状态表/旧 CI 数字收敛为风险台账与 TS-DB-07 专题设计的单一引用；保留长期不变量、T0–T6 历史阶段框架和 2026-12-03 P0 ingress Lease 失效机制及修复原则。
- 将 2026-12-01 建档时的旧 HEAD/下一步计划明确降为历史，不再与治理总控争夺当前执行入口；并将原先误置于关联文档之后的 §6.2 P0 历史快照移回 §6 阶段路线内，恢复章节顺序。
- 文档由 10288 字符缩短至 8799 字符，减少约 14.5%。仅修改 Markdown；不修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox 或分支/PR。docs-only 无匹配 CI 时不称为 CI 通过。

## DOC-067：LAN P2P 进度文档交叉映射与历史证据保留（2026-12-08）

- 当前生产 `LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 为 173,840 字符，包含 149 个唯一 40 位提交 SHA、199 个唯一 11 位 Actions Run ID；最新专题记录延伸至 2026-12-08。其前部还包含 A1–A5、A4-3/A4-4、T1–T16、R-06/R-08 等分批历史审计和自动化证据。
- 已与治理总控/事件、TODO、验收矩阵、可靠投递设计、连续性审计、仿真缺陷台账/风险图谱、TrackingService 风险台账及其他专题文档做交叉检索。确认存在大量重复引用，也存在仅在部分已检查文档中未命中的 SHA/Run；本轮尚未形成覆盖全部 65 份文档的可复算全局差集，因此不把“未命中”误判为“全仓库独有”，也不删除或压缩历史批次。
- 保留该文档作为 LAN P2P 专题时间线和原始证据入口；当前状态、阶段优先级、授权与唯一接续顺序仍以 GOVERNANCE_MASTER 为准，设计契约以 ARCHITECTURE_DECISIONS / RELIABLE_DELIVERY_DESIGN / ACCEPTANCE_MATRIX 为准，仿真缺陷以 SIMULATION_DEFECT_LEDGER / SIMULATOR_RISK_GRAPH 为准。
- 修正文档内重复的章节编号：旧“下一阶段只读审查范围”降为历史附录；A5 三节编号调整为 21–23，避免与前文 17–19 重复。仅为标题锚点整理，不移动或删除证据正文。
- 本轮未完成全量 URL 复提取、SHA/Run 逐项核验、正文重复段落审计；P4-19 仍 OPEN。未修改运行时代码、测试代码、协议、schema、依赖、workflow、TODO checkbox、分支或 PR。

## DOC-068：P4-19 当前 65 份文档 URL 首轮重新提取（2026-12-08）

- 基于生产权威分支当前 Git Tree（`truncated=false`）的 65 份 Markdown/TXT 文件，已按 8 组重新读取，65/65 成功。
- 首轮候选提取共 537 次 URL 出现；各组内部去重数分别为 111、86、35、38、58、66、0，合计 394。**394 只是组内唯一数之和，不是跨组全局唯一 URL 数**，不能作为最终全集。
- 当前提取规则已处理常见 Markdown 链接、尖括号 URL 和 ASCII URL 字符；仍需专门修正中文/全角标点粘连、括号与方法锚点、模板占位符、非 HTTP URL 以及可能被 Markdown 包裹语法截断的边界。该首轮数字只用于校准工作量，不作为 P4-19 完成证据。
- 尚未完成跨组全局去重、Actions Run 与 DOC-033/DOC-051 等既有核验记录的差集、未覆盖 Run 逐项核验、普通外链逐项验证，以及命令/路径/权限副作用/日期状态终审。
- P4-19 仍 OPEN；Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。本轮只读读取文档，不修改代码、测试、协议、schema、依赖、workflow、TODO checkbox、分支或 PR。


## DOC-069：P4-19 当前 65 份文档 URL 全局提取与 Actions Run 存在性核验（2026-12-08）

- 以生产权威分支 `feature/lan-p2p-v2-only`、HEAD `92f5a6d29b5e0e6f4d30c4c93142d4b40d6176da` 的未截断 Git Tree 为基准，65 份 Markdown/TXT 文档 65/65 读取完成。
- 修正提取器后，当前范围提取到 509 次 URL 出现；各文档内部去重数合计 460；跨文档归并得到 244 个当前候选全局唯一 URL：其中 211 个为唯一 Actions Run URL，另有 33 个仓库/PR/外部参考/本地地址/模板示例 URL。重复量为 49 次文档内重复及 216 次跨文档重复。
- 与 DOC-068 的首轮 537 次候选相比，本轮减少 28 个由 Markdown 结束符、中文标点、括号和方法锚点边界导致的误提取；提取规则分别处理 Markdown inline destination（括号平衡）、reference definition、autolink 和裸 HTTP(S) URL。示例/占位符和内网地址保留为候选并分类，不作为有效公网外链。
- 211 个唯一 Actions Run URL 已按所属仓库与 GitHub Actions Runs API 对照，全部解析到现存 Run（生产/测试两仓库）；这只证明 Run 记录存在，不代表每个 Run 成功，也不代表对应提交与当前 HEAD 一致。
- 对 `LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 重新分类：199 个唯一 11 位数字中，18 个是 APK/CI Artifact ID，不是 Actions Run ID；其余 181 个为 Run ID，其中生产仓库 175 个、测试仓库 6 个，均可在对应仓库 Actions Runs 列表中找到。故此前“199 个唯一 Actions Run ID”的表述应更正为“199 个唯一 11 位数字标识（181 Run ID + 18 Artifact ID）”。
- 当前 33 个非 Actions URL 已分类，但本条不宣称它们全部完成逐项可访问性、锚点语义或部署有效性核验。内网地址、示例地址、模板占位符、上游项目、Android/AOSP 文档和仓库/PR 链接仍需按类别完成剩余外链终审。
- P4-19 仍 OPEN；尚需完成普通外链逐项核验、URL 锚点/路径目标检查、命令参数与权限副作用终审、日期/状态一致性及最终接续入口验收。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 本批只更新审计记录；未修改运行时代码、测试代码、协议、schema、依赖、workflow、TODO checkbox、分支或 PR。docs-only 提交无匹配 CI 时不称为 CI 通过。


## DOC-070：P4-19 非 Actions URL 分类、链接目标与 PR 状态复核（2026-12-08）

- 244 个当前候选全局唯一 URL 中，211 个 Actions Run URL 已由 DOC-069 完成存在性核验；剩余 33 个按类别整理为：8 个环境/示例/模板/namespace 地址，4 个测试仓库专题文档目标，8 个上游 GitHub URL（对应 6 个上游仓库），4 个 Android/AOSP 官方参考链接，2 个仓库根链接及 7 个 PR 链接。
- 本轮重新读取并验证 4 个测试仓库文档链接、8 个上游 GitHub URL 和 2 个仓库根链接，均可访问。4 个 Android/AOSP 链接沿用 DOC-061 已完成的可访问性核验；可访问不代表 API/设备兼容性已验证。
- 8 个环境/示例/模板/namespace 地址不按公网网页链接判定失效：包含 RFC1918/loopback 地址、模板占位符、example.com 示例及 Android XML namespace；其中 `dingwei.bai001.de5.net/api/report` 是部署端点，未主动请求，需按部署环境单独验证。
- 当前 PR API 快照：生产 #1 Open（head 与本次生产 HEAD 一致）、生产 #2 Merged；测试 #1/#2/#4 Open，测试 #3/#5 Closed 且未合并。PR 状态只记录 API 当前值，不代表 PR 中隔离代码已获生产验收。
- P4-19 仍 OPEN：还需完成命令参数/权限副作用、仓库内路径与锚点语义、日期/状态一致性、剩余部署端点验证及最终接续入口验收。Stage 0 不变。
- 本批只更新 Markdown 审计记录；未修改运行时代码、测试代码、协议、schema、依赖、workflow、TODO checkbox、分支或 PR。docs-only 提交无匹配 CI 时不称为 CI 通过。


## DOC-071：P4-19 当前 HEAD 校准与最终入口路径复核（2026-12-08）

- 实时刷新生产权威分支：`feature/lan-p2p-v2-only` HEAD `9054386dddbf19ff88619de93a953e6cefd78668`；生产 PR #1 Open，head 与该 SHA 精确一致。精确 SHA 的 Actions Runs=0、Commit Status total_count=0（state=pending），docs-only 变更无匹配 CI，不宣称通过。
- 实时刷新测试权威分支：`test/ts-net-01-p0-ingress-lease-20261205` HEAD `b760394db83ca419047be05466fb829c3083eb38`；此前 `d7462d7...` 是其父提交/旧快照。测试 PR #1/#2/#4 Open，#3/#5 Closed 且未合并；PR head 各自指向其他分支，不能将其状态等同于当前隔离工作分支 HEAD。
- 生产 Git Tree `truncated=false`，当前 Markdown/TXT 仍为 65 份。当前 `docs/README.md` 的 69 个本地 Markdown 链接、`docs/DOCUMENT_CATALOG_P4-18.md` 的 64 个本地 Markdown 链接均解析到当前 Git Tree 中的现存路径，无缺失目标。该检查未覆盖 65 份文档正文的全部内部链接/锚点，不替代全量复扫。
- DOC-069/070 的 244 个 URL / 211 个 Actions Run 统计基准是 `92f5a6d...`；当前生产 HEAD `9054386...` 相比该基准新增了后续文档治理提交。需先确认这些提交是否改变 URL 引用内容，再决定是否沿用统计或重跑提取。DOC-069 的 211 个 Run 存在性核验仍是历史 API 证据；Run 存在不等于成功或提交匹配。
- P4-19 继续 OPEN。剩余项：当前 HEAD 全量正文路径/锚点差异检查；命令参数、权限及破坏性副作用终审；日期/状态一致性；部署 endpoint `dingwei.bai001.de5.net/api/report` 仍 NOT VERIFIED；最终接续入口验收。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`，Exit 后先 Framework Design Freeze。
- 本轮未修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox，未执行命令、设备操作或 endpoint 请求，未合并/删除分支；仅校准治理文档与审计登记。


## DOC-072：根目录历史 ADB/命令文档候选清点（2026-12-08）

- 在当前生产 HEAD `f4b8204dd0370fd2a3578fe63a1b161cc15bc1a2` 对根目录三份历史文档执行命令特征清点：`ADB_Debug_Cheatsheet.txt` 285 行、9710 字符，命中 80 行命令/ADB/action 候选；`Guide.txt` 694 行、28421 字符，未命中本轮命令特征规则；`CHANGELOG.txt` 4739 行、235582 字符，命中 237 行包含 adb/python/CI 等词的历史叙述候选。
- 80 行 ADB 候选包含只读诊断、启动/停止组件、修改运行时配置、上传/清理日志、短信触发、清空应用数据、切换 Wi-Fi/移动数据、修改 DND/Launcher alias、模拟系统广播和历史远程 curl 示例。此前 DOC-040/041/045/052 已分别核对主要高副作用 action、ADB shell 权限边界和 18 个 action 源码映射；本次特征清点不等于剩余所有参数、权限/OEM 可执行性及恢复步骤逐条审查完成。
- `CHANGELOG.txt` 命中主要是历史 CI/代码叙述，不应把关键词命中数当作可执行命令数；本次未执行任何 ADB、curl、系统设置、短信、上传、清理或设备操作。`dingwei.bai001.de5.net/api/report` 继续为 `LEGACY_ENDPOINT / NOT_VERIFIED`。
- P4-19 仍 OPEN；剩余正文命令语义/权限副作用、全量正文路径锚点当前 HEAD 复核、日期/状态一致性及最终接续入口验收。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。本次只做静态文档清点，不修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox 或分支策略。


## DOC-073：当前生产 HEAD 全量 Markdown 相对路径复核（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `1c6c13648eebc282d84de460e17108b4e60114b1`；Git Tree `truncated=false`，共 65 份 Markdown/TXT，65/65 文件读取成功。
- 按 Markdown inline link / image link 语法分 8 批检查 65 份文档中的相对路径目标；共发现 259 个本地相对路径引用，全部解析到当前 Git Tree 中现存文件，缺失路径 0。该计数不含纯文本手工路径、reference-style Markdown links、HTML href、shell 命令参数路径，也不等同于锚点有效性。
- 本轮未完成跨文档/同文档 fragment anchor 的完整 slug 规则校验；标题重复编号、中文标题、HTML id、代码块中的伪链接和 GitHub heading slug 仍需专门校验。不能将本轮“路径目标存在”扩大为“所有链接和锚点全部有效”。
- 比较 `92f5a6d...` 至当前 HEAD 的 GitHub compare 结果为 ahead 4、仅 3 个文件发生变化：`DOCUMENT_AUDIT_REGISTER.md`、`GOVERNANCE_EVENTS/2026-12.md`、`GOVERNANCE_MASTER.md`。因此 DOC-069/070 的 244 个 URL / 211 个 Run 统计基准需要对这 3 个变更文件的新增引用重新提取；本轮没有重新计算全仓库 URL 总数，旧统计暂不作为当前 HEAD 完整全集。
- P4-19 继续 OPEN。剩余：当前 HEAD URL 全量重提取与跨文档去重/Run 差集；完整锚点与 reference-style/HTML/manual path 复核；命令参数、权限、副作用终审；日期/状态一致性；部署 endpoint `dingwei.bai001.de5.net/api/report` 仍 NOT VERIFIED；最终入口验收。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 本轮仅静态读取生产文档，未执行命令、ADB、设备或 endpoint 操作；未修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox，也未操作 PR/分支。


## DOC-074：P4-19 URL 增量与锚点扫描第一批（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `c9dc0f4d309a0b20c1efa33ac3b2bea5a445e972`；Git Tree `truncated=false`，Markdown/TXT 共 65 份。生产/测试分支数分别为 7/19；测试权威隔离分支 HEAD 为 `b760394db83ca419047be05466fb829c3083eb38`。
- GitHub compare `92f5a6d29b5e0e6f4d30c4c93142d4b40d6176da..c9dc0f4d309a0b20c1efa33ac3b2bea5a445e972` 为 ahead 5、behind 0，仅 3 份文件变化：本登记册、`GOVERNANCE_EVENTS/2026-12.md`、`GOVERNANCE_MASTER.md`。逐份比较这 3 份文件在基准与当前 HEAD 的 URL 抽取结果：URL 出现次数与各文件唯一 URL 集合均无变化。因此 DOC-069 的 244 个跨文档全局唯一 URL（其中 211 个 Actions Run URL）未受这 5 个提交的 URL 内容变化影响；不据此声称重新逐项验证所有 Run 状态。
- 锚点扫描第一批覆盖 8 份关键文档：`DOCUMENT_AUDIT_REGISTER.md`、`GOVERNANCE_EVENTS/2026-12.md`、`GOVERNANCE_MASTER.md`、`LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md`、`LAN_P2P_TODO.md`、`LAN_P2P_ACCEPTANCE_MATRIX.md`、`LAN_P2P_SIMULATION_DEFECT_LEDGER.md`、`TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md`。未发现仓库内相对链接 fragment；进度文档发现 7 组重复标题，GitHub 自动 slug 需按重复序号生成；Tracking Service 风险账本发现 2 个外部 fragment（Android API 与 AOSP 源码），尚未完成外部锚点有效性核验。
- 该扫描为首批静态检查，尚未覆盖其余 57 份文档、reference-style links、HTML href、手工路径、代码块外特殊链接语法及完整 GitHub slug 规则。不能宣称全仓库锚点验收通过。
- 状态核对：R-08 已确定 WINDOW 单策略；默认窗口时长候选 2/5/10 秒仍未定稿。当前 Android/Python 实现仍在首次实际发送时开窗且固定 10 秒，创建时配置快照与绝对 deadline 尚未实现。此差距保持 OPEN。
- P4-19 继续 OPEN；Stage 0 继续 `IN_PROGRESS / NOT PASSED / NOT EXIT`。未执行命令、ADB、设备或 endpoint 操作；未修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox，未合并或删除分支。


## DOC-075：历史 ADB 速查表高副作用命令静态终审（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `910d8b07f92a4d23a15014f5c9d4a893608b6fa7`；只读检查根目录 `ADB_Debug_Cheatsheet.txt`（285 行、9,710 字符）。按命令行语法提取 79 行实际命令；此前 DOC-072 的 80 行是命令/ADB/action 候选行口径，二者统计口径不同。
- **只读诊断类：** `adb devices`、`ps`、`dumpsys`、`logcat`、端口查询等主要读取设备状态；但 `dumpsys notification --noredact`、读取应用 shared_prefs XML 可能暴露通知正文、服务器地址或本地敏感配置，输出不应公开粘贴或上传。
- **服务/应用状态变更类：** `am force-stop` 会使 App 进入 stopped 状态；手动 startservice、ACTION_RESTART_UDP、ACTION_LOCK/UNLOCK_CHAT、ACTION_UPDATE_SERVER/CONFIG_URL、ACTION_UPDATE_RUNTIME_CONFIG 会改变运行状态或持久配置。服务启动受 Android 版本、前台服务限制、Manifest exported/permission 与当前源码 action 处理器约束；文档未证明这些历史组件名/action 在当前构建均可用。
- **数据破坏/不可逆风险：** ACTION_CLEAR_HISTORY 清除留言数据；ACTION_UPLOAD_LOG 配合 `clear_after true` 在上传成功后清空本地日志；`pm clear` 会重置应用数据、device_id 与配置。执行前必须有数据备份/恢复策略，不能当普通诊断命令。
- **网络/系统全局状态：** `svc wifi/data disable` 会同时断开两类网络，文档提供 enable 恢复命令，但远程 ADB 连接本身可能随网络切换中断；`pm disable/enable` 有成对恢复命令；DND priority/off 会修改系统勿扰状态；模拟 BOOT_COMPLETED、POWER、SMS_RECEIVED 广播可能因系统保护权限、签名权限或 ROM 行为被拒绝，不能保证有效。
- **上传与 endpoint：** 一键脚本 `debug_all.bat` 串行触发强制上报、定位、Wi-Fi 扫描和日志上传，具有定位/网络/数据外传副作用，不应视作无害的一键诊断。历史 curl 仍指向 `dingwei.bai001.de5.net/api/report`，token 文本为占位示例；endpoint 与凭据均未验证，禁止按示例直接执行。未发起网络请求。
- **恢复与权限边界：** 文档包含 Wi-Fi/移动数据、DND、Launcher alias 的部分恢复命令；没有为所有 action 提供可靠回滚，尤其应用数据清空和日志清理不能保证恢复。ADB shell 的能力取决于设备授权、Android/OEM 版本与应用组件导出/权限；Root、SELinux 和平台保护权限不可由文档假定绕过。
- 本轮未执行任何 ADB、curl、广播、服务 action、网络切换、清理、上传或设备操作；未逐项重新映射 79 条命令到当前 Manifest/源码处理器。故本项是高副作用分类终审，不是命令可执行性认证。
- P4-19 仍 OPEN：还需完成其余文档锚点/reference-style/HTML/manual path 复核、剩余命令源映射与恢复步骤、日期/状态一致性、外部 fragment 和 endpoint 环境核验、最终入口验收。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-076：全仓库 Markdown 标题与外部 fragment 核验（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `0150be5932d42ac5ca259c5df5b842cb3a30ae3c`；Git Tree `truncated=false`，60 份 Markdown 文件全部读取并执行标题/fragment/reference-definition/HTML id 静态扫描（60/60）。
- 未发现 Markdown 行内链接指向仓库内部相对 `#fragment` 的引用；未发现显式 HTML `<a id=...>`。扫描器识别到的 reference-style link 定义为 0；本项不等于验证所有 HTML href、纯文本路径或代码块外任意自定义链接。
- 重复标题出现在 3 份文档：`LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 7 组、`LAN_P2P_THREE_NODE_SIMULATION.md` 2 组、`RESCUE2_RDS0_OPEN_DECISIONS.md` 4 组。重复标题本身不是损坏链接；GitHub 自动 slug 会为重复项附加序号。扫描器的 slug 计算是静态近似，不宣称覆盖 GitHub Markdown 的所有标点/HTML/重复标题渲染边界。
- 两个唯一外部 fragment 均已核验：Android `WifiManager#reportCreateInterfaceImpact(...)` 在官方 API reference 中存在；该方法只查询接口创建影响，不实际创建接口，并要求 `MANAGE_WIFI_INTERFACES` 与 `ACCESS_WIFI_STATE`。AOSP 固定提交 `ConnectivityManager.java#312` 可访问，#312 对应 `ACTION_TETHER_STATE_CHANGED` 的注释区；其 interface-name extras 位于隐藏 API 边界。外链可访问不代表目标设备具备相应权限或 API 可用。
- 外部核验依据：Android Developers WifiManager API reference；Google Gitiles 固定 commit `20b699db64798141e981031de3a23c666cccfe5a` 的 ConnectivityManager.java。
- P4-19 仍 OPEN：reference-style 使用位置、HTML href、手工路径/命令参数路径、重复标题实际渲染 slug、剩余命令源码映射、日期/状态一致性、endpoint 部署核验与最终入口验收仍需闭环。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 本轮只读文档与公开官方参考页面；未执行设备/命令/endpoint 操作，未修改运行时代码、测试、协议、schema、依赖或 workflow。


## DOC-077：P4-19 日期/状态一致性与实时分支快照校准（2026-12-08）

- 审计基准：生产 feature/lan-p2p-v2-only HEAD 42ee618623390fb1c16ea1f1f341d8eedfd13980；测试权威隔离分支 test/ts-net-01-p0-ingress-lease-20261205 HEAD b760394db83ca419047be05466fb829c3083eb38。Branch API 分支数：生产 7、测试 20。
- PR 实时状态：生产 #1 Open、head 与生产权威 HEAD 精确一致、base=main；生产 #2 Merged。测试 #1/#2/#4 Open，#3/#5 Closed 且未合并；这些 PR 的 head SHA 均不等于当前测试权威隔离 HEAD，不能以 PR 状态代替隔离分支状态。
- 日期/状态交叉核对：LAN_P2P_TODO.md 与 LAN_P2P_ACCEPTANCE_MATRIX.md 对 R-08 WINDOW 单策略一致：策略已确定；默认窗口时长 2/5/10 秒候选仍未定稿；消息创建时配置快照与绝对 deadline 尚未实现；窗口关闭后已准入目标仍须继续 ACK/重试/恢复。当前生产实现固定 10 秒且首次实际发送时开窗，属于明确 OPEN 差距。治理总控与 Tracking Service 风险账本均保持 Stage 0 未 Exit；TS-NET-01 整体仍 OPEN，隔离子项已验证不等于整体验收。
- 发现并纠正的陈旧状态表达：GOV-2026-12-08-031 将测试仓库分支数记为 19，实时 Branch API 当前为 20；本次在治理事件中补正。治理总控旧 P4-19 概览仍引用 DOC-064 收缩前 66 份文件、DOC-069 旧基准 HEAD 92f5a6d，属于历史审计快照，不应覆盖当前范围。当前生产树为 65 份 Markdown/TXT（60 Markdown + 5 TXT）；URL增量比较已证明后续变更的 3 份治理文档 URL 集合未变化，但当前锚点与命令审计记录见 DOC-074～DOC-076。
- 分支登记文件 §7.1～§7.15 均是各自日期的历史快照；本轮新增 §7.16 作为当前权威 HEAD/PR/分支数校准。旧 HEAD 和旧分支数量不删除，以保留历史证据。
- 命令审计边界：ADB Cheat Sheet 79 行实际命令已完成副作用分类；此前 18 个 TrackingService action 名称的源码映射仍是历史定点核验，当前尚未逐项重新核验所有 79 行命令、Manifest 导出权限、OEM/Android 版本可执行性与完整恢复步骤。不得将文档命令视为可直接执行。
- P4-19 仍 OPEN：还需完成全仓库 reference-style link 使用/HTML href/手工路径的扩大扫描，完整命令源码及权限恢复映射、日期状态剩余专题复核、最终接续入口验收。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT；不启动清理、合并或生产回灌。
- 本轮仅静态读取生产/测试文档与 GitHub Branch/PR API；未执行 ADB、设备命令、curl、endpoint、服务 action 或数据清理；未修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox。

## DOC-078：重点治理文档手工路径候选与跨仓库引用分类（2026-12-08）

- 审计基准：生产 HEAD 8d62fa128c1d2178c82409600e50467237d50963；对 GOVERNANCE_MASTER、DOCUMENT_AUDIT_REGISTER、REPOSITORY_BRANCH_REGISTER、LAN_P2P_V2_IMPLEMENTATION_PROGRESS、LAN_P2P_TODO、LAN_P2P_ACCEPTANCE_MATRIX、LAN_P2P_SIMULATION_DEFECT_LEDGER、TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER、GENERAL_RUNTIME_LOG_REVIEW_TODO、RESCUE2_DIAGNOSTICS_ARCHIVE、RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT、RESCUE2_RDS_C02_SQLITE_INTAKE_DESIGN 共 12 份文档做代码块外 reference-style/HTML/manual-path 静态扫描。
- 12 份文档未发现 reference-style 定义/使用，也未发现 HTML href/src 标签；扫描出 48 个唯一手工路径候选，其中 41 个在当前生产 Git Tree 存在。其余 7 个逐项分类：3 份测试仓库独有文档（TEST_EVIDENCE_REGISTER、TS_DB_06_STORAGE_PRESSURE_VALIDATION、TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT）与 1 个测试仓库脚本（test_ts_net_01_outbox_process_restart_recovery.py）均在当前测试权威分支；TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md 属于历史测试分支 test/ts-data-02-log-upload-snapshot；tests/fixtures/rescue2_rds/rds1_initial.json 是提取器把真实 .jsonl 扩展名截断造成的误报；rescue2/chat.py 是服务名并列写法，不是实际路径，当前生产树实际文件为 rescue2.py 与 chat.py。
- 因此本批 7 个生产 Tree 未命中候选均已解释，没有确认的真实缺失路径。此结论只适用于上述 12 份重点文档，不代表全仓库所有纯文本路径/命令参数已完成扫描。DOC-058 的历史跨仓库路径核验仍作为补充证据，测试仓库当前分支与历史分支不可混为一谈。
- 为消除误读，已在 LAN_P2P_ACCEPTANCE_MATRIX.md 将 6 处 rescue2/chat.py、server2/rescue2/chat.py 等服务并列写法改成明确的脚本文件名列表；不改变验收语义或代码。
- P4-19 仍 OPEN：其余文档的手工路径/命令参数、完整命令源码映射、日期状态与最终入口仍待终审。Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT。

## DOC-079：ADB 命令与当前 Manifest/服务分发逐项核验（2026-12-08）

- 审计基准：生产 HEAD b668751c94c96907b4c1442e75fdefaa88acfe40；静态读取 ADB_Debug_Cheatsheet.txt、AndroidManifest.xml、TrackingService.java、DialerReceiver.java、PowerConnectedReceiver.java、SmsReceiver.java。
- 当前 Manifest 将 TrackingService 声明为 exported=false。Cheat Sheet 中的显式 am startservice 调用因此不能作为跨 UID adb shell 已支持接口；需目标设备/Android 版本验证是否 Permission Denial。服务分发中存在 action 分支，只能证明 App 内部可处理，不能证明 ADB 外部可达。未改变服务导出安全边界。
- Cheat Sheet 中 20 个 ACTION 名称有 TrackingService 分发代码或相关组件映射；其中 ACTION_POWER_CONNECTED / DISCONNECTED 实际是 Manifest receiver 的系统广播 action，不是 TrackingService action。ACTION_TEST_LOW_BATTERY 会执行一次上报并调用 sendLowBatterySms(15)，是具有真实短信副作用的测试入口。ACTION_CLEAR_HISTORY 清理留言历史；ACTION_UPLOAD_LOG 的 clear_after=true 可能在上传成功后清理日志；UPDATE_SERVER/CONFIG_URL 改写服务器配置；UPDATE_RUNTIME_CONFIG 改变运行时参数。
- DialerReceiver/Manifest 登记 6 个暗号：8866→MainActivity，7788→ChatActivity，5566→显示留言历史，9900→强制上报，5678→切换老人模式，4321→自检通知。Cheat Sheet 原先只列前 4 个，已补入后 2 个。
- PowerConnectedReceiver 与 BootReceiver 是 exported=true 的系统接收器；但手工 am broadcast 不能保证绕过 protected broadcast 及 OS 后台限制，也不等同真实系统事件。SmsReceiver exported=true 但声明 android.permission.BROADCAST_SMS，不能假设普通 shell 调用成功。
- 其它高影响命令：svc wifi/data 改变设备全局网络；pm disable/enable 改变桌面入口组件状态；cmd notification set_dnd 改变勿扰模式；pm clear 删除应用私有数据和配置；/data/data 私有目录读取需要足够权限；远程 curl endpoint 仍 NOT VERIFIED。不得把命令在文档中存在当成已实测成功。
- 本轮未执行任何 ADB、设备、短信、网络切换、清数据、curl 或 endpoint 操作。Cheat Sheet 仅增加当前版本风险说明与缺失暗号，不改运行时代码。
- P4-19 仍 OPEN：其余命令的参数校验、逐条源码/权限映射、设备版本可执行性与完整恢复步骤仍待终审；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


## DOC-080：server2.py 管理命令、数据库清理与控制面副作用核验（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `500e726a1a92674d2d6f7779ad062d7b6070317d`；静态读取根目录 `server2.py`（5663 行），重点复核模块内运维说明、数据库保留/清理函数、HTTP 命令队列持久化及 `POST /api/control`、`POST /api/upload_log` 路由。未运行服务、未连接部署主机或数据库。
- 文件头运维说明第 147 行的 Python 一行命令会对 `track_history.db` 执行 `DELETE FROM reports WHERE device_id LIKE 'heavy_%'` 并提交，再执行 `VACUUM`；这是按设备 ID 模式永久删除报告记录的示例，不是普通压缩命令。该命令位于文档字符串，不会因服务启动自动执行；执行前必须备份数据库并核对当前工作目录/数据库路径。第 857 行注释中的周日 `VACUUM` 是外部维护建议，不是本进程自动任务。
- 自动保留清理 `cleanup_old_reports()` 只将超过 30 天的 `raw_json` 与超过 90 天的 `nearby_wifi_json` 更新为 NULL，不删除对应 reports 行；注释明确避免在写锁内执行 VACUUM。应与上述手工 DELETE 区分。
- `POST /api/control` 默认由 `DF_CONTROL_AUTH`（默认开启）控制鉴权；启用时检查可选 `DF_CONTROL_ALLOW_IPS` 前缀白名单及 `CONTROL_TOKEN`。若设置 `DF_CONTROL_AUTH=0`，该路由跳过这两项鉴权。未设置独立 `DF_CONTROL_TOKEN` 时，控制口令回退到设备 `AUTH_TOKEN`；源码还包含公开默认凭据常量，部署启动会输出默认口令/关闭鉴权告警。控制动作包含设备远程控制、`clean_device`、`clean_offline`、`clear_cmd_queue`、`cancel_cmd` 等，具有设备状态或待执行命令队列副作用。
- `clean_device` 仅在目标设备无待确认命令时从当前在线状态表删除设备记录，历史数据保留；`clean_offline` 按当前 2 小时阈值筛选，存在待确认命令的设备会跳过；`clear_cmd_queue` 可清空单设备或全部设备的持久化 HTTP 待执行队列，可能使离线设备永远收不到尚未执行的指令；`cancel_cmd` 撤回单条待发命令。
- `POST /api/upload_log` 从 query string 读取设备上报 token，校验后将上传内容写入 `UPLOAD_LOG_DIR`；token 放在 URL 查询参数中，存在被访问日志/代理日志记录的风险。当前路由片段未见独立上传文件大小/保留策略说明；HTTP 全局 body 上限为 32 MiB。此项需纳入后续安全/保留策略审查，不据此宣称已发生泄露。
- 初步观察：`GET /api/history`、`GET /api/messages`、`GET /api/chat_history` 路由片段未见 token 校验；需结合部署网络边界和完整路由审计确认其预期暴露范围。此为待复核安全项，不在本轮修改代码。
- 本轮仅静态审计并记录副作用；未执行 DELETE/VACUUM、未访问 endpoint、未调用控制 API、未清理队列/设备、未修改 runtime/tests/schema/workflow。
- P4-19 仍 OPEN：还需完成剩余文档命令映射、路由/部署边界复核、日期状态和最终入口验收。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-081：rescue2.py ADB/远程日志/安装管理操作核验（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `9f4849f66fb6d3198eb227d39ca363aa12f30743`；静态读取根目录 `rescue2.py`（2417 行），重点检查 ADB 管理菜单、APK 安装/卸载、Root Shell、日志拉取和远程拉日志函数。未连接任何 Android 设备，未执行菜单或命令。
- ADB 菜单项 E-8（源码约 2081–2084 行）通过 `adb shell am startservice -n <pkg>/.TrackingService -a ACTION_...` 发送调试 action；调用 `subprocess.run(..., capture_output=True)` 后未检查 returncode，也未输出 stderr，随后无条件打印“指令已发送”。结合 DOC-079 已核实的 Manifest `TrackingService exported=false`，该菜单不能被视为当前版本已验证可用；ADB shell 调用可能 Permission Denial，且当前实现会掩盖失败并给出成功式提示。此为明确的文档/工具行为缺陷候选，未改代码。
- ADB 菜单 E-1 与远程陪伴菜单权限注入项会批量修改 appops、授予权限并加入 Doze 白名单；部分命令可能因 Android 版本、权限保护级别或 OEM 策略失败。E-1 仅打印成功子命令的部分信息，最终“完成”不代表全部成功；未提供统一回滚流程。
- APK 安装菜单可从用户输入 URL 下载 APK/ZIP 后安装；部分路径使用 `adb install -r -g` 或 `-t -d`，失败分支可卸载旧包，甚至尝试 `pm disable-user --user 0` 冻结应用。工具未见安装前签名/哈希白名单验证；第三方 APK 安装和签名冲突处理均属高风险设备变更。远程下载地址与 GitHub Token 由操作者输入，必须只使用可信来源。
- Root Shell 菜单在设备已 Root 且授权后提供交互式任意 Shell 命令执行（单条最长等待 300 秒）；这不是受限诊断接口，具备设备级高权限，应视为完全控制能力。
- `pull_logs_multi(target_ips, temp_url, clear_after)` 会向指定设备发送 `FIND_ME_UPLOAD_LOG`，当 `clear_after=true` 时附加 `:clear` 标记；这会请求设备端按协议处理上传后清理，必须先核对接收端实现与上传成功条件，不应默认当作无损日志读取。本轮未执行该操作。
- 设备网络切换菜单会连续关闭/恢复 Wi-Fi 与移动数据；强杀 App、清除 App 数据、权限注入、安装/卸载/冻结、录屏和全量日志拉取均会改变设备状态或收集敏感数据。操作前必须确认唯一目标设备序列号并记录恢复步骤。
- E-8 的错误吞没与 exported=false 可达性冲突、菜单成功提示不检查 returncode，列入后续工具缺陷待处置；按治理门禁本轮不改 runtime。DOC-080 中 server2.py 的控制面、清队列与数据库清理风险继续有效。
- P4-19 仍 OPEN；尚需将剩余 ADB 菜单逐项对照当前 Manifest/Android 版本，并核验恢复步骤、路由部署边界和最终治理入口。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-082：server2.py HTTP 路由鉴权与 Rescue2 APK 下载信任边界复核（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `4eedb182d141036375566b0f8006587ba7bece23`；生产 Git Tree `truncated=false`，65 份 Markdown/TXT（60 Markdown + 5 TXT）。只读检查根目录 `server2.py`（5663 行）HTTP handler 全部业务路由片段，以及根目录 `rescue2.py`（2417 行）APK 下载、安装、ADB 管理与远程日志函数。未访问部署 endpoint、未连接设备、未运行服务或执行命令。
- **控制台凭据暴露链：** `GET /` / `GET /index.html` 分支未见身份校验；服务端把 `CONTROL_TOKEN` 直接替换进返回 HTML 的 `__ADMIN_TOKEN__`（约第 5490 行），前端随后以该值调用控制 API。因此，只要客户端能读取管理台页面，就能从 HTML/脚本中取得控制 token；`POST /api/control` 的 token 校验不能保护已经向同一访问者交付 token 的控制台。若配置 `DF_CONTROL_AUTH=0`，控制路由本身也跳过 token 与 IP 白名单校验。该结论是源码可达性，不等同于确认公网可访问；实际影响取决于监听端口、反向代理、Cloudflare Tunnel、防火墙与访问控制配置。
- **未见路由级鉴权的 GET 数据端点：** `/api/logs`（上传日志文件名/大小/时间）、`/api/download_log`（读取 .log 文件内容）、`/api/cloud_logs`（设备云端日志）、`/api/cmd_status`（设备 IP、位置、电量、Wi-Fi、待执行命令摘要与反馈）、`/api/companion_status`（最多 200 条报告状态，含经纬度、SSID、媒体 URL 等）、`/api/history`（设备最近 50 条轨迹）、`/api/messages`（最近 50 条云端留言）及 `/api/chat_history`（聊天内容与设备 ID/IP）。相关响应普遍设置 `Access-Control-Allow-Origin: *`。这是明确的源码鉴权缺口和敏感数据暴露面；是否可被外部网络访问仍须核对真实部署边界，不能仅凭源码宣称公网漏洞已证实。
- **无鉴权写入/静态读取面：** `POST /api/upload_media` 路由未见 token 校验，接收媒体体并写入 `UPLOAD_MEDIA_DIR`；全局 HTTP body 上限为 32 MiB，但本轮未发现该路由独立的配额/保留策略。配套 `GET /uploads/media/` 允许按文件名读取已存媒体，属于无鉴权静态访问路径。需评估是否应限制上传来源、单文件/总容量与保留期；不据此推断已发生滥用。
- **已认证路由与凭据边界：** `POST /api/report`、`/api/report_batch`、`/api/message` 使用设备 `AUTH_TOKEN`；`POST /api/upload_log` 也校验设备 token，但 token 从 query string 读取，仍有访问日志/代理日志留存风险。`POST /api/control` 与 `POST /api/discovery/refresh` 在 `CONTROL_AUTH_ENABLED` 时检查可选来源 IP 前缀白名单及 `CONTROL_TOKEN`；默认开启。健康检查 `GET /health` 返回最小状态 JSON，不提供业务数据。
- **Rescue2 下载信任边界补充：** `install_any_apk()` 的 URL 下载分支显式设置 `ssl.CERT_NONE` 且关闭 hostname 校验，再把下载结果作为 APK 安装目标；这使该分支无法验证 HTTPS 对端证书，存在下载链路被中间人替换的风险。该结论只针对 `install_any_apk` 分支；`download_and_install_apk()` 的下载代码没有此处显式关闭证书校验。两条路径均未见安装前 APK SHA-256/签名允许列表校验。不得把“HTTPS URL”误当成此分支已验证来源。
- **Rescue2 状态反馈边界：** `pull_logs_multi()` 在发送拉取指令后，按本机发现设备记录中的 `last_log >= send_time` 统计“已上传”，并未在该函数内验证服务端 HTTP 落盘响应或设备端 clear-after 的最终提交结果；该数字应理解为基于本地观察到的日志活动，不是端到端上传/清理事务确认。此前 DOC-081 关于 `:clear` 设备端语义待核验仍有效。
- 发现分级：控制台 token 可被可访问页面读取、上述 GET 业务数据路由无路由级鉴权、媒体上传无路由级鉴权、APK 下载分支关闭 TLS 证书校验，均列为**需优先评估的安全边界问题**；尚未做部署网络可达性、反向代理配置、真实上传配额或设备执行验证。不得在本轮自动修复，后续需按用户授权与风险优先级单独处理。
- 本轮仅静态源码审计；未执行 HTTP 请求、数据库写入/删除、ADB、设备命令或 APK 下载/安装，未修改 runtime/tests/protocol/schema/dependencies/workflow。P4-19 仍 OPEN；Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## DOC-083：P4-19 剩余专题文档状态/命令/路径扫描与分支登记刷新（2026-12-08）

- 审计基准：生产 `feature/lan-p2p-v2-only` HEAD `3caa90ad835ce1957d93173f89a904c0766cf006`；Git Tree `truncated=false`，311 个文件，其中 60 Markdown + 5 TXT（65 份文档型文件）。本批继续复核 `LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md`、`LAN_P2P_TODO.md`、`LAN_P2P_TODO_AUDIT_MAP.md`、`TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md`、`TS_DB_07_RETENTION_POLICY_DESIGN.md`、`TS_LC_01_02_REGISTRATION_DESTROY_RACE.md`、TrackingService 三份专题文档、文档目录/清单与分支登记册。
- **状态一致性：** TS-NET-01 专项计划当前状态仍为 AUDITING / IN_PROGRESS / NOT PASSED / NOT EXIT；其最新 §0.40.35 与治理总控一致，下一步仍是 Listener rebind/旧 Socket/排队 Dispatcher 任务 generation 交接的服务级故障注入，以及 Armbian systemd 现场 StopTimeout 核验。TS-DB-07 仍是隔离候选、Draft PR #2 待独立审查；TS-LC-01/02 文档明确属于旧 registrationLock 候选与 Draft PR #4，不得与当前 ServiceRegistrationGate 候选合并认定。TrackingService 早期实施进度和稳定性文档均有历史快照免责声明，不作为当前任务队列。
- **历史快照边界：** `LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` 的较早 SHA/Run 记录仍按历史证据保留；其最新 2026-12-08 记录区分隔离验证、生产只读审计和未验证的物理网络/设备边界。TS-NET-01 计划中的旧 systemd 属性数字已在 §0.40.35 及关联风险台账降级为未经原始 `systemctl show` 输出支持的历史声明，不作为已证实部署配置。
- **命令/路径筛查：** TS-NET-01 计划、TODO、TODO Audit Map 与 TrackingService 风险台账的非代码块命令候选主要是历史 CI 记录、测试运行入口或已明确的设备管理操作；本轮未发现可确认的缺失脚本路径。测试仓库专属的 `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` 与 `tests/fixtures/ts_net_01_python_baseline.json` 均按明确跨仓库引用保留，不误判为生产仓库断链。三节点仿真入口以当前 `tools/run_unittest_report.py` / unittest discovery 运行指南为准，历史模块式命令不提升为当前标准。
- **格式问题：** `LAN_P2P_TODO.md` 第 158 行原本把 Android 系统能力边界 checkbox 与 Android 核心包实现 checkbox 连写在同一行，已仅修复换行，不改变任何 checkbox 状态或技术内容。该文件共 574 项 checkbox，本轮未逐项改写或重新判定完成状态。
- **分支登记刷新：** 实时 Branch API 仍为生产 7、测试 20。生产权威 HEAD 为 `3caa90ad835ce1957d93173f89a904c0766cf006`；测试权威隔离 HEAD 为 `b760394db83ca419047be05466fb829c3083eb38`。生产 PR #1 Open 且 head 对齐，PR #2 Merged；测试 PR #1/#2/#4 Draft/Open、#3/#5 Closed/未合并，五个 PR head 均不等于测试权威分支 HEAD。其余分支仅刷新名称与 SHA，本轮未重做全部分支 compare/独有提交/外部依赖审计，不据此授权清理。
- P4-19 仍 OPEN：当前 65 份文件的 URL/Actions Run 全量重新提取与差集核验、完整命令参数/权限/恢复步骤终审、部署边界确认及最终入口验收尚未全部完成。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；通过后先 Framework Design Freeze。未修改 runtime/tests/protocol/schema/dependencies/workflow，未执行设备或服务操作。


## DOC-084：P4-19 文档整理收尾与未决证据封存（2026-12-09）

- **审计快照：** 生产权威分支 feature/lan-p2p-v2-only，本次写入前 HEAD 024fe1b6f3cfab48393391d929b15c5a531abda9；生产文档范围 65 份（60 Markdown + 5 TXT）。本条记录收尾快照，不声称该 SHA 是本条提交后的 HEAD。
- **范围结果：** 65 份文档已完成本轮分批读取；已完成的目录/路径/外链、命令副作用、Manifest 可达性、日期与状态交叉核对结果保留。此次文档整理范围封口，不继续扩展或重复全文扫描。
- **DOC-069 统计保留：** 历史四类解析规则结果为 509 次 URL 出现、460 个文档内唯一数之和、244 个跨文档唯一 URL，其中 211 个 Actions Run URL、33 个其他 URL。该结果属于历史审计记录。后续简单正则分批命中 531 次，不等价于 DOC-069 提取规则。
- **211/212 差异：** DOC-069 的 211 项原始 Run URL 清单未找到；对话中另有 212 项工作统计，但本轮未取得可独立复算的 212 项原始集合。状态为 UNRESOLVED / RAW BASELINE SET MISSING。不计算或猜测差集，不将 212 宣称为当前完整、独立验证的集合。若未来恢复两套原始清单，再按 Run URL/ID 逐项核对。
- **DOC-075 ADB 统计：** 历史快照记载 79 行按命令行语法提取的实际命令，但原始79项清单和提取规则未保存。当前固定快照速查表为 300 行、76 行 adb 前缀、75 个空白规范化去重模板。状态为 PARTIALLY RECONCILED / HISTORICAL EXTRACTION RULE MISSING；这些数字口径不同，不得相减推断增删。静态副作用审计不等于设备执行认证。
- **部署边界：** 源码监听面已确认，实际公网可达性 UNKNOWN / NOT VERIFIED；因本轮明确不操作 Armbian 主机或 endpoint，保持未验证。
- **验收边界：** 本轮文档整理收尾不关闭 P4-19。P4-19 仍 OPEN；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。本次写入前快照 SHA 的 Push/PR Runs 与 Commit Status 为 0 条匹配证据，不代表提交后的 CI 状态。
- **本轮未修改运行时代码、测试、协议、schema、依赖、workflow、TODO checkbox、测试仓库、PR 或分支策略；未执行 ADB、设备、服务、数据库、endpoint 或 Armbian 操作。**
