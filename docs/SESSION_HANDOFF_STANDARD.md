# 会话接续与工作交接标准

## 1. 目的与权威性
本标准保证长周期项目在对话超长、中断、切换模型或新开对话时可从仓库状态可靠恢复。权威文档和 GitHub 事实是项目记忆；聊天历史和模型记忆只作辅助线索。GOVERNANCE_MASTER.md 是唯一全局当前状态入口；工作线状态见 WORKSTREAM_REGISTER.md；长期目标见 PROJECT_ROADMAP.md；技术事实见专题账本。

## 2. 会话开始（Resume）
1. 读取 GOVERNANCE_MASTER.md，确认最高优先级、授权边界和总控更新时间。
2. 读取 WORKSTREAM_REGISTER.md，选定用户当前指定或优先级最高的开放工作线。
3. 读取 PROJECT_ROADMAP.md，确认该工作线所属阶段及退出条件。
4. 读取 PAUSED_WORK_RESUME_REGISTER.md、对应专题账本和最近相关治理事件。
5. 重新查询 GitHub 当前生产分支 HEAD、目标分支 HEAD、PR base/head、精确被测 SHA、Actions Run 和全部 Jobs；对关键文件核验 Blob SHA。
6. 对照文档快照与实时事实。冲突标为 NEEDS_RECONCILIATION，核实前不执行有副作用操作。
7. 向用户简短报告恢复结果：工作线、状态、证据确认项、冲突/缺口、准备执行的唯一下一步。

## 3. 执行中（Batch）
每批开始先写明 Batch ID、目标、范围、排除项、基线、依赖、授权、步骤和验收条件。一次只推进一个可验收批次；发现更高优先级事项时先暂停并交接，不暗中扩大范围。

执行中记录真实副作用和结果：变更文件、commit、测试命令、测试输出、CI run、job conclusion、artifact hash、分支/PR变化。失败、超时、取消、skipped 单独记录。

## 4. 工作线切换
切换前必须结束当前批次或明确未完成状态；写入证据、下一步、阻塞和禁止事项；更新工作线登记册和专题账本；如优先级或计划改变，更新总控、路线图和治理事件。不得将切换描述成原工作已完成。

## 5. 会话结束 / 超长预警 / 意外中断
当上下文接近上限、主题开始漂移、工具操作可能中断或用户要求结束时，先写 handoff，不以继续堆积聊天上下文代替记录。

handoff 至少包括日期/时区、工作线和 Batch ID、当前阶段、权威分支与 commit、已完成事项及证据、未完成/未知项、CI tested SHA 和所有 jobs、产物/日志位置与 hash、阻塞/依赖、下一步唯一主任务、授权与禁止事项、修改文件及 Blob SHA、是否需要新对话。

意外中断后不得声称此前工具操作成功。新会话先查 GitHub 提交与文件内容，判断哪些步骤实际完成，防止重复提交或重复副作用。

## 6. Handoff 记录模板
HANDOFF ID:
Date/time/timezone:
Workstream ID:
Batch ID:
Current phase/status:
Authoritative repo/branch:
Production HEAD (verified at):
Candidate branch/HEAD:
Relevant file Blob SHAs:
Completed (with evidence):
Not completed / unknown:
CI runs (tested SHA + all jobs):
Artifacts/logs and hashes:
Blockers/dependencies:
Next single action:
Authorization:
Architecture invariants checked (GOVERNANCE_MASTER §1 / §3.67):
Cross-workstream impact / shared owner-scheduler-lifecycle conflicts:
Deviation or NEEDS_RECONCILIATION / correction status:
Explicitly prohibited:
Documents updated:
Need new conversation: YES/NO
Resume prompt version:

## 7. 质量门禁
- 没有精确 SHA 的“CI 通过”不合格。
- 未验证的安装/部署身份必须明确 unavailable。
- 没有原始证据的根因只能标为 hypothesis/unknown。
- 文档快照不能覆盖实时 GitHub 状态。
- 会话总结不能替代仓库 handoff。
- 每次 handoff 后应做独立读取检查，确认新会话仅凭文档能找到下一步。

## 8. 重要讨论与决策的即时入库（强制）

重要讨论不以“用户明确说记下来”为触发条件。只要讨论产生持久项目价值，就必须在该批次内记录；不必逐字保存闲聊或临时措辞。

- 触发范围：用户决策/偏好/授权、优先级调整、架构或协议约束、接受/拒绝的方案及理由、问题发现/反例/风险、根因与证据边界、验收门槛、计划/依赖/阻塞、对既有结论的修订。
- 主记录位置：全局决策和优先级 → GOVERNANCE_MASTER + 日期治理事件；工作线进度 → WORKSTREAM_REGISTER；技术事实/问题生命周期 → 对应专题 ledger/tracker；长期流程 → 对应标准；本批交接 → handoff。
- 每条记录至少包含稳定 ID、日期/时区、状态（PROPOSED/ACCEPTED/REJECTED/SUPERSEDED/OPEN）、背景、决策/结论、理由与证据、影响范围、授权边界、未决项、主记录路径。
- 必须区分用户已决定、助手建议、待用户确认；不得把建议写成已批准，不得把推测写成事实。
- 先读取目标文件和当前 Blob SHA，再串行写入；完成后核验提交、文件内容和 Blob SHA。多个文档同步时记录同一 Batch/Event ID。
- 只在一个地方保存完整事实；其他文件写摘要和链接，避免重复副本漂移。
- 重要讨论结束前，向用户说明已记录的位置与仍未记录/未确认的部分。若本轮无法写入，明确标记 DOCUMENTATION_PENDING，不得声称已沉淀。

## 9. 无旧对话上下文冷启动演练

演练者应将聊天历史视为不存在，仅从权威仓库入口开始。记录所读取的文件/HEAD、实时 GitHub 查询、恢复出的工作线/状态/证据边界/授权/下一步，以及未能恢复的信息。演练中发现的缺口应先登记为治理问题并修正文档，再进行第二次演练。演练通过标准：关键任务与优先级正确；暂停事项没有丢失；实时状态与历史快照分离；证据等级无夸大；授权边界正确；下一步唯一且可执行；所有重要结论均能追溯到权威文件或 GitHub 原始事实。

## 10. 对话内工作接续与持续校准

本标准适用于新对话恢复，也适用于当前对话连续工作。每个新批次、批次切换、工作线切换/恢复、用户要求核对进度、上下文漂移、工具中断或证据冲突时，执行轻量校准：读取总控与工作线登记，检查专题主记录/最近 handoff，刷新本批相关 GitHub 事实，对照用户最新指令、文档有效决定、实时事实和聊天临时计划。发现冲突先标记 `NEEDS_RECONCILIATION` 并暂停依赖该事实的操作。校准后向用户汇报基线、证据、缺口、授权和唯一下一步；如产生持久变化，及时入库。简单不改变项目状态的问答无需全量复核。

## 11. 通用规范映射

长期项目的跨会话连续性、对话内持续校准、决策入库、证据分层和独立冷启动验收的通用原则，见 `LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md`（STD-CONTINUITY-001）。本文件是 Device Finder 的具体交接操作标准；其他项目应映射采用，不应将本项目专有路径和授权规则视为通用默认值。


## 12. 冷启动恢复完整性检查

每次独立冷启动验收或新会话恢复时，必须将恢复结果与 WORKSTREAM_REGISTER.md 当前全部工作线逐项核对。不得仅恢复最高优先级工作线而省略其余开放工作线；允许对低优先级工作线简述，但必须保留稳定 ID、优先级、状态和职责。尤其不得将 WS-AUDIT、WS-SOURCE-AUDIT、WS-THIRD-PARTY 混为一谈。工作线数量变化时，以最新登记册为准，并在 handoff 中记录变化。验收时将“最高优先级和下一步正确”与“全部工作线恢复完整”作为两个独立检查项。


## 13. 恢复/校准阶段只读门禁（RECOVERY-READONLY-001）

- 新对话冷启动与当前对话轻量校准均先进入只读阶段：读取权威文档、核对 GitHub 实时事实、识别冲突/缺口并向用户报告。
- 报告提交前不得创建、修改、删除或提交项目文件；包括但不限于总控、工作线登记、治理事件、handoff、恢复提示词、资产登记和代码。
- 发现应修正的内容只登记在本次报告中，不自动补写。用户批准具体修复范围后，才可按批准范围写入；先刷新 HEAD/Blob SHA，写后回读核验。
- `冷启动`、`校准` 均默认为只读；`冷启动并修复`、`校准后继续` 也必须先完成报告，之后只执行用户明确指定或既有授权明确覆盖的范围。
- 此门禁优先于“重要讨论即时入库”的通常时点要求：恢复/校准期间暂缓写入，待用户确认后处理。它不改变正常工作阶段的记录责任，也不授予 runtime 或外部操作权限。
