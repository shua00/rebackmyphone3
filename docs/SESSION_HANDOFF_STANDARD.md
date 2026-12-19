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
