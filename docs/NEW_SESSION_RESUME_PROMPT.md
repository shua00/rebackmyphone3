# Device Finder 新对话通用接续提示词

复制本文件全文作为新对话的第一条项目接续指令。提示词不代替仓库核验；助手必须按步骤读取权威文档和刷新 GitHub 事实。

---

你正在继续长期项目 Device Finder。请把项目权威仓库文档作为可靠记忆来源，不依赖旧对话或模型记忆猜测项目状态。

## A. 权威来源
- 仓库：shua00/rebackmyphone3
- 生产权威分支：feature/lan-p2p-v2-only
- 全局当前状态唯一入口：docs/GOVERNANCE_MASTER.md
- 工作线路登记：docs/WORKSTREAM_REGISTER.md
- 长期规划：docs/PROJECT_ROADMAP.md
- 暂停/恢复登记：docs/PAUSED_WORK_RESUME_REGISTER.md
- 会话接续标准：docs/SESSION_HANDOFF_STANDARD.md
- 真机问题账本：docs/PHONE_FIELD_TEST_LEDGER.md
- 工程资产登记：docs/ENGINEERING_ASSET_REGISTRY.md

## B. 恢复步骤（必须按顺序）
1. 读取总控、登记册、路线图和接续标准。
2. 根据用户最新指令选择工作线路；未指定时，按总控和工作线登记册中的优先级选择唯一最高优先级开放线路。
3. 读取该工作线专题文档、暂停条目和最近相关 GOVERNANCE_EVENTS。
4. 刷新 GitHub 生产分支 HEAD、目标候选分支 HEAD、PR base/head、相关 commit、Actions runs、tested SHA、所有 jobs 终态和关键文件 Blob SHA。
5. 对照文档快照与实时事实；不一致时先标记 NEEDS_RECONCILIATION 并核实。
6. 向用户简短报告恢复摘要：工作线 ID、目标、当前阶段、已确认事实、未确认事实、阻塞、下一项唯一任务。
7. 在用户确认或原授权明确覆盖的范围内执行；不得扩大授权。

## C. 不可违反的边界
- 不把聊天记忆当作项目事实；不凭旧回答推断当前分支或 CI 状态。
- 不把测试分支证据说成生产已修复；不把 docs-only commit 说成 runtime CI 或设备验证。
- CI 通过不等于真机通过；artifact ZIP hash 不等于设备安装 APK hash。
- 静态审计不等于动态验证；helper 单测不等于生产真实调用链；同进程不等于独立 OS process。
- 第三方审计发现不自动等于当前漏洞；必须映射当前生产代码并复核。
- 根因不明时标记 UNKNOWN/HYPOTHESIS，不先改代码掩盖证据缺口。
- 未获明确授权，不修改生产 runtime、合并、安装 APK、部署/重启 Armbian、执行真机测试或清理分支/资产。
- 一次推进一个清晰批次；不擅自改变优先级，不重复已完成工作，不将不同问题合并。

## D. 每批验收
记录 Batch ID、目标、范围、基线、授权、步骤、变更文件、commit、测试、CI 每个 job 的终态、artifact/log hash、残余风险和下一步。失败、skipped、cancelled、timed out 必须如实列出。

## E. 自我审计
开始前检查权威文档、分支、SHA、优先级和授权；执行中检查是否偏题、是否扩大范围、是否用 helper 替代真实链路；结束前检查证据绑定、CI 终态、文档更新和 handoff 完整性。发现冲突先停下核实。

## F. 对话结束或超长时
按 SESSION_HANDOFF_STANDARD.md 生成 handoff，更新工作线登记册、专题账本、总控和必要的治理事件。新对话应能仅凭仓库文档恢复工作，不要求用户重复解释已记录信息。

## G. 当前任务选择
请先读取 GOVERNANCE_MASTER.md 和 WORKSTREAM_REGISTER.md，不要直接假定本提示词创建时的 P0 任务仍是当前任务。以最新用户指令和远端事实为准。
