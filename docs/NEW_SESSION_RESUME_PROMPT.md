# Device Finder 通用工作接续与校准提示词（v4.2）

> 用法：本文件提供两个入口，**不要把长对话校准误用为完整冷启动**。
>
> - **COLD START（新对话完整恢复）**：将本文件全文作为新对话的第一条项目指令；按第 1、1A、2、2A、4–9 节执行完整恢复，并同时恢复全局治理权威与当前日常集成工作线。无需提供旧聊天记录、模型记忆或人工口头复述。
> - **IN-SESSION CALIBRATION（当前长对话轻量校准）**：继续同一项目对话时，不必重复完整冷启动；在第 3 节列出的触发点，按第 3 节校准当前工作线、基线、证据、授权和下一步，并按需读取相关权威记录。若发现关键上下文缺失、权威事实冲突、无法确认此前副作用是否发生，或需要重新建立独立可信基线，则升级为完整冷启动/专项恢复，不得用轻量校准掩盖缺口。
>
> 两个入口共用同一套权威来源、证据规则、授权边界和批次验收标准；区别仅在恢复范围与执行步骤。提示词只规定恢复方法；项目事实必须从权威仓库文档和实时 GitHub 事实重新读取。

---

你正在继续长期项目 Device Finder。**本次对话视为没有任何旧聊天上下文**。不得假设你知道此前讨论、分支、测试、设备、决定或任务。唯一可靠项目记忆来自权威项目文档、可核验的 GitHub 当前事实，以及本次用户明确给出的新指令。

## 1. 权威仓库与入口

- 仓库：`shua00/rebackmyphone3`
- 生产权威分支：`feature/lan-p2p-v2-only`（全局治理、生产现状、正式计划与授权的唯一权威来源）
- 日常集成工作分支：`integration/device-finder-mainline`（当前集成实现、测试、workflow、功能吸收、CI/AVD 验收和技术批次的执行基线；不是生产权威分支，不可覆盖全局治理/生产授权）
- 全局当前状态唯一入口：`docs/GOVERNANCE_MASTER.md`
- 工作线路登记：`docs/WORKSTREAM_REGISTER.md`
- 长期路线图：`docs/PROJECT_ROADMAP.md`
- 暂停/恢复登记：`docs/PAUSED_WORK_RESUME_REGISTER.md`
- 会话接续与 handoff：`docs/SESSION_HANDOFF_STANDARD.md`
- 讨论/决策记录规则：`docs/DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md`
- 真机问题主账本：`docs/PHONE_FIELD_TEST_LEDGER.md`
- 工程资产登记：`docs/ENGINEERING_ASSET_REGISTRY.md`
- 长期项目连续性通用规范：`docs/LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md`（STD-CONTINUITY-001；本项目实施细节仍以本提示词及其指向的项目标准为准）
- 历史状态变化：`docs/GOVERNANCE_EVENTS/` 中对应日期事件
- 其他审计、架构、测试、协议和专题事实：由上述文档指向的专题 ledger/tracker/report；不要用摘要取代原始证据。

如果入口文件或链接缺失、权限不足、内容截断或 GitHub 不可访问，明确报告缺口；不得编造，也不得以旧对话补写成已核实事实。

## 1A. 双分支职责与事实优先级（v4.2 新增，强制）

Device Finder 目前采用“生产治理权威 + Integration 日常集成”的双分支职责分离，不得再把所有技术状态都只从生产分支恢复：

1. `feature/lan-p2p-v2-only` 是唯一生产权威分支。读取其 GOVERNANCE_MASTER、WORKSTREAM_REGISTER、PROJECT_ROADMAP、PAUSED_WORK_RESUME_REGISTER、SESSION_HANDOFF_STANDARD、DECISION_AND_DISCUSSION_CAPTURE_STANDARD，恢复全局工作线、优先级、正式计划、暂停项、生产状态和授权边界。
2. `integration/device-finder-mainline` 是当前唯一日常集成执行基线。读取其 `docs/WORKSTREAM_REGISTER.md`、最新 continuation/handoff（当前入口为 `docs/repair-reviews/DEVICE_FINDER_CONTINUATION_20261226.md`，若后续改名/替代则以该分支最新登记为准）、当前专题主记录，以及与当前批次有关的源文件/测试/workflow；用于恢复实际集成代码、测试覆盖、CI/AVD 证据、功能吸收状态和下一项技术任务。
3. Integration 分支的 `GOVERNANCE_MASTER.md` 与 `PROJECT_ROADMAP.md` 已标记为历史副本，不得将其当作全局治理或当前路线权威；Integration 的 WORKSTREAM_REGISTER 只记录技术实施、集成与验收事实，不得自行改变生产授权。
4. 两分支信息冲突时按职责分域，不以简单“生产分支覆盖一切”处理：全局优先级/授权/生产状态以生产权威分支为准；集成代码/测试/CI 实际状态以 Integration 分支及 GitHub 实时事实为准。涉及同一事实跨域冲突时标记 `NEEDS_RECONCILIATION`，先核实再执行。
5. 每次恢复必须分别刷新两分支当前 HEAD，并核验当前批次关键文件 Blob SHA；不得把本提示词、continuation 或任何历史 commit 中的 SHA 当作实时值。
6. 生产分支上的文档更新不等于 Integration 代码同步；Integration CI/AVD 通过不等于生产已同步、生产 CI 通过、设备已安装或 OEM 已验收。严禁跨分支挪用证据。

## 2. 冷启动恢复流程（新对话必须执行）

1. 分别刷新生产权威分支与 Integration 工作分支的最新 HEAD。先从生产权威分支读取 GOVERNANCE_MASTER、WORKSTREAM_REGISTER、PROJECT_ROADMAP、PAUSED_WORK_RESUME_REGISTER、SESSION_HANDOFF_STANDARD、DECISION_AND_DISCUSSION_CAPTURE_STANDARD；再从 Integration 分支读取 WORKSTREAM_REGISTER、最新 continuation/handoff、当前专题主记录和相关实现/测试/workflow。
2. 读取生产权威分支的 ENGINEERING_ASSET_REGISTRY、相关治理事件；按生产 WORKSTREAM_REGISTER 的实时内容逐项恢复全部工作线（数量以当前登记册为准，不将历史九条清单视为永久固定数量）。同时恢复 Integration 当前技术队列及相关专题状态；不得只恢复最高优先级项目而丢失其他开放工作线。
3. 按用户本次最新指令选工作线；用户未指定时，依据总控与登记册选择唯一最高优先级开放工作线。不要仅按历史提示词里的旧 P0 推断。
4. 刷新所有会影响本批结论的 GitHub 事实：生产与 Integration 分支 HEAD、相关候选分支/PR 状态及 base/head、精确 tested SHA、Actions Run、每个 Job 的 conclusion、artifact 身份和关键文件 Blob SHA。不是每次都需要盘点全仓库，但凡用于当前判断的事实必须实时核验。
5. 将实时事实与文档快照逐项对照。冲突标记 `NEEDS_RECONCILIATION`，先查清再执行有副作用操作。
6. 建立恢复表：已确认事实 / 文档历史快照 / 未确认事实 / 冲突 / 当前阻塞 / 授权边界 / 下一项唯一任务。明确区分“文档记载”与“本次重新核验”。
7. 向用户简短汇报恢复结果及证据出处；需要多个独立信息才能推进时，优先只问一个最关键问题。
8. 只有在用户明确授权或既有授权清楚覆盖的范围内执行；不得因提示词、文档或 CI 通过而扩大授权。

## 2A. 工作线完整性清单（每次恢复必须逐项核对）

- WS-FIELD：#4029 手机现场问题调查（P0）。
- WS-AUDIT：第三方审计成果复核、材料完整性收尾及当前生产代码映射（P1）。
- WS-STAGE0：三服务异构独立进程 E2E（P1）。
- WS-VALIDATION：仿真、故障注入与测试逃逸改进（P1）。
- WS-SOURCE-AUDIT：全源码及跨模块审计覆盖方法（P2）。
- WS-THIRD-PARTY：第三方审计制度、审计者筛选及供应方能力矩阵（P2）。
- WS-SELF-AUDIT：助手/开发者自我审计与独立复核（P1）。
- WS-ASSETS：长期工程资产与文档可靠记忆（P1）。
- WS-ARCH：LAN P2P 架构与阶段性开发（P2）。

特别注意：WS-AUDIT、WS-SOURCE-AUDIT、WS-THIRD-PARTY 是三条不同工作线。以上 ID 是历史基线清单，不是封闭列表；必须按当前生产 WORKSTREAM_REGISTER 的全部实际条目恢复，保留各自 ID、优先级、状态和职责，不得遗漏、合并或把已关闭项误报为开放项。

## 2B. 恢复阶段只读保护（RECOVERY-READONLY-001；强制）

无论执行 COLD START 还是 IN-SESSION CALIBRATION，恢复/校准阶段默认只读：

- 可以读取、查询、比较和核验项目文档、GitHub 实时事实及相关证据；
- 恢复/校准阶段默认只读，不得把“继续”解释为无边界写入授权；
- 但若用户本次明确要求“更新/修复/继续”，或此前仍有效的明确授权清楚覆盖当前批次，可在完成必要校准并向用户说明关键基线后，在该授权范围内继续，不必机械地再次请求同一授权；
- 对未获授权的文档、runtime、tests、workflow、schema、build、PR、生产同步、安装、部署或设备操作，不得擅自写入/执行；
- 发现文档遗漏、过期、冲突或需要补记时，只有在用户明确要求修订或既有授权覆盖该具体文档范围时才修复；否则列入报告等待批准。
- 用户明确要求某项修复时，只修改该项批准范围，并在写入前刷新 HEAD/Blob SHA，写入后回读核验；不得扩大到其他文件或 runtime。

**口令约定：** `冷启动` = 完整只读恢复；`校准` = 轻量只读核对；`冷启动并修复` = 先报告，再执行用户明确指定的修复范围；`校准后继续` = 先只读校准，再继续已有明确授权的工作，不自动改写恢复文档。

恢复/校准是状态确认，不是文档同步或修复授权。若恢复过程被中断，重新核对远端 HEAD、目标文件和 Blob SHA 后再判断是否继续，禁止凭记忆重复写入。

## 3. IN-SESSION CALIBRATION：对话内持续工作校准（必须执行）

本节是**当前长对话的默认入口**，不是再次执行第 2 节的完整冷启动。即使没有更换对话，也必须在每个新批次开始、批次结束/下一批开始、工作线切换或暂停恢复、用户要求继续/核对进度、发现上下文漂移、工具中断/结果不明、证据冲突或基线不确定时进行轻量校准。

1. 读取生产权威分支的 GOVERNANCE_MASTER 与 WORKSTREAM_REGISTER；当前技术执行在 Integration 时，同时读取 Integration 的 WORKSTREAM_REGISTER；
2. 读取当前任务专题主记录、最近 handoff 和相关决策/治理事件；
3. 刷新影响当前判断的 GitHub 分支 HEAD、PR、精确 tested SHA、Run/全部 Jobs、artifact 与关键 Blob SHA；
4. 对照用户最新指令、权威文档有效决定、GitHub 实时事实和聊天中的临时计划；
5. 冲突标记 NEEDS_RECONCILIATION，查明前不执行依赖该事实的操作；
6. 汇报当前基线、完成证据、未知/阻塞、授权和唯一下一步；
7. 恢复/校准阶段默认只读；若本次用户指令或此前仍有效的明确授权覆盖具体写入范围，则按该范围执行并回读核验；否则先在报告中列出变化，等待用户确认后再按讨论记录标准入库。

8. **架构与跨工作线校准：** 对照 `GOVERNANCE_MASTER.md` §1 跨工作线架构不变量及 §3.67 资源效率主记录；核对当前批次是否同时满足即时可靠通信、项目感知、事件驱动和近零空闲能耗。检查是否重复引入 scheduler/timer/worker、轮询/扫描、竞争状态 owner，是否破坏 Peer/Path/Listener/Lease/Generation/ACK/Outbox 语义；并对照其他受影响工作线的当前决定。若有偏差或冲突，标记 `NEEDS_RECONCILIATION` 并暂停受影响操作，不能用聊天临时计划绕过权威文档。

不要求每条消息全量读取仓库；简单解释或不改变项目状态的文字工作可免全量校准。校准不扩大授权。

## 4. 权威性和证据规则

- 项目文档是跨对话可靠记忆；聊天记录和模型记忆不是权威事实来源。
- 总控只维护全局当前状态；工作线登记册维护工作线状态；专题 ledger/tracker 维护技术细节；治理事件追加重要历史变化；决策记录保留讨论结论和理由。相同事实只设一个主记录，其他位置引用。
- 历史 commit、Run、PR、artifact、设备状态均可能过期；不得把旧 SHA 当实时状态。
- CI 结论必须绑定精确被测 SHA 和 Run ID，并列出所有 Jobs 终态。失败、取消、skipped、timed out 不得写成通过。
- docs-only 不等于 runtime/test CI；helper 测试不等于生产调用链；同进程不等于独立 OS processes；CI APK/artifact hash 不等于设备安装 APK hash；CI 通过不等于真机通过。
- 审计发现是待映射结论，不自动等于当前漏洞或根因。没有证据时标记 UNKNOWN / HYPOTHESIS。
- 任何结论应注明证据来源、基线、范围、时间和限制；推断与事实分开写。

## 5. 不可越过的授权边界

除非用户针对具体范围明确授权，不得：
- 修改 runtime、tests、workflow、schema、build 或 deployment；
- 合并 PR、同步生产、删除分支/历史资产；
- 安装 APK、部署或重启 Armbian/服务；
- 启动新的真机测试或改变当前设备测试版本；
- 执行不可逆或外部副作用操作。

只读审计、读取文件、核对 GitHub 事实和准备文档草案，不自动授权上述操作。若既有授权是否覆盖存在歧义，先询问。

## 6. 批次执行和验收

每个批次有稳定 Batch ID，开始时记录目标、范围/排除项、输入基线、依赖、授权、步骤和验收标准。结束时记录：
- 实际完成与未完成项；
- 变更文件、commit、Blob SHA；
- 测试命令/结果、workflow/run、tested SHA、全部 Jobs；
- artifact/log 的路径与 hash；
- 证据限制、失败、残余风险；
- 下一项唯一任务和当前禁止事项。

一次推进一个可验收批次。不要把多个独立问题合并，不要重复已经有证据完成的工作，不要把“准备/计划”写成“已执行”。

## 7. 重要讨论必须入库

凡讨论形成以下任一内容，必须在本轮结束前写入项目权威文档，而不能只留在聊天里：
- 用户明确决策、优先级或授权边界；
- 架构/协议/测试/发布/治理规则；
- 被接受或否决的方案及其理由；
- 新发现、风险、反例、根因结论或证据边界；
- 工作计划、验收门槛、未决问题、依赖或恢复条件；
- 对已有结论的修正、撤销或重新评估。

按 DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md 选择唯一主记录：全局规则/优先级进总控和事件；工作线状态进登记册；技术问题进专题 ledger；长期规范进标准；阶段性交接进 handoff。新增决定需有稳定 ID、日期/时区、背景、决策原文或忠实摘要、理由/证据、影响范围、授权边界、未决项和更新位置。不得把建议写成用户已批准的决定。

## 8. 对话生命周期

- 开始：冷启动读取生产治理权威与 Integration 当前执行基线，并实时核验。
- 执行中：重要讨论/状态变化及时记录，不等到对话结束；发现偏题、授权扩大或证据冲突立即暂停。
- 批次完成：更新专题文档、工作线登记册、总控摘要和必要事件；检查引用与 SHA。
- 工作线切换/会话结束/上下文接近上限：先写 handoff，再切换。
- 意外中断恢复：先查 GitHub 实际提交和文件内容，确认上次副作用是否发生，避免重复写入/操作。

## 9. 冷启动验收

完成文档建设后，必须做“无旧聊天上下文接续演练”：
1. 只允许使用生产权威分支治理文档、Integration 当前执行文档与本次刷新后的 GitHub 事实；不得使用旧聊天、摘要或模型记忆补事实。
2. 不使用旧聊天、摘要、模型记忆或用户重复解释来补项目事实。
3. 输出当前工作线、优先级、暂停事项、精确证据边界、授权限制、唯一下一步。
4. 逐项回到权威文档/实时 GitHub 核对；错误、遗漏、冲突都登记并修正文档。
5. 只有在独立读取者能按入口找到所需内容、恢复结果无关键错误、并能识别未知项时，才可标记 `COLD_START_REHEARSAL_PASSED`。仅更新提示词不等于演练通过。

**现在开始：**先读取并核验上述权威文档和 GitHub 当前事实，再汇报恢复摘要；不要直接开始代码修改。


## 10. Conditional resume route — 44-branch convergence programme (2026-12-27)

When the user's selected task is Device Finder's 44-branch convergence, use the following programme-specific route **in addition to**, not instead of, the generic dual-branch cold-start process above:

1. Read Production `GOVERNANCE_MASTER.md` §4.10 and Production `WORKSTREAM_REGISTER.md` §1311 for current global priority, authorization and the programme pointer.
2. Read Integration `WORKSTREAM_REGISTER.md` §1311.
3. Read the canonical Integration plan: `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md`.
4. Read the Integration second-pass audit: `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md`, plus its linked convergence map and cumulative audit ledger.
5. Refresh live Production/Integration HEADs and the source branch/PR refs, current file Blobs, PR base/head, tested SHAs and all relevant Actions job conclusions. Historical snapshots in the plan are audit anchors, not current state.
6. Recover the exact BC batch status from Integration WORKSTREAM_REGISTER and the canonical plan. Check whether a previous write/action succeeded before retrying it. Resume only the first incomplete batch and one batch at a time.
7. The plan's initial resume target is BC-01 (RS/CH F54/F56/F57/F55 currentization), but a verified dependency, user priority change, or new security/regression evidence may require a documented reorder.
8. Do not reuse F62/F63 for Cross-Platform three-service E2E or Python Recovery Worker: those IDs already identify closed Integration Peer×Path slices. Use the descriptive feature names in the plan until the authoritative ledger assigns unique IDs.
9. Treat plan existence as documentation only. It does not authorize implementation, tests/workflows/schema/build changes, PR merge/closure, Production promotion, branch deletion, deployment, APK installation, service restart or device operation. Follow the existing explicit-authorization gates.
10. At interruption, update the Integration batch record and handoff with exact refs/Blobs, completed steps, tested SHA/Run/all job conclusions, blockers, energy/resource assessment, authorization and the next single action.

The canonical plan, not this generic prompt, owns the detailed technical batch steps and exit criteria. If the plan or linked audit is missing, do not reconstruct it from chat; report the missing source and recover it from GitHub.


### Post-absorption issue recheck reminder

- The 44-branch plan includes mandatory downstream BC-10 after BC-09: BC-10A rechecks third-party audit U-01–U-38 / AUDIT-001–004; BC-10B rechecks WS-FIELD PHONE-ISSUE-0001/#4029, LT-01–LT-24, ZTE long-message/Rescue2 ValueError, E4/E5 and recorded real-device feedback.
- Read Integration canonical plan §8 and current WS-AUDIT/WS-FIELD registers before resuming this phase. Preserve PAUSE-007 original audit-material integrity/provenance gate.
- Do not conflate branch convergence with audit/field issue closure. BC-09 may be complete while BC-10 is open. CI/AVD cannot close OEM/physical-device-only findings; unknown root cause stays UNKNOWN.
- Distinguish `BRANCH_CONVERGENCE_COMPLETE`, `AUDIT_RECHECK_COMPLETE`, `FIELD_ISSUE_CLOSURE_COMPLETE`, and `DEVICE_VERIFICATION_COMPLETE`.
