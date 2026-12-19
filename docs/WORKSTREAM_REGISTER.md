# 项目工作线路总登记册（当前状态索引）

> 本文件登记所有持续性工作线路的当前状态、优先级、依赖和续接入口。全局当前状态仍以 GOVERNANCE_MASTER.md 为唯一权威入口；本文件是其工作线路索引，不与专题技术账本竞争。恢复时必须刷新 GitHub 事实。

## 1. 管理规则
1. 每条长期工作线使用稳定 WS-* ID；不得因换对话、换分支或暂停而重编号。
2. 每条工作线只指定一个当前阶段和一个下一步主任务；其他事项列为后续队列。
3. 状态、验证状态、授权状态分别记录。文档完成、代码完成、CI 通过、现场验证和生产同步不得混为一谈。
4. 工作线切换前必须完成当前批次 closeout，并记录未完成项、依赖和恢复点。
5. 状态变化同步更新本登记册、总控摘要；重大变化追加治理事件。
6. 若本登记册与 GitHub 事实冲突，标记 NEEDS_RECONCILIATION，先核实后更新。
7. 未获明确授权，不修改 runtime、合并、安装、部署、重启服务或启动真机测试。

状态：PLANNED、READY_TO_RESUME、IN_PROGRESS、PAUSED、BLOCKED、CLOSED_WITH_EVIDENCE。优先级：P0、P1、P2、P3。证据成熟度独立标记。

## 2. 当前工作线路快照（2026-12-19）

| ID | 工作线路 | 优先级 | 状态 | 当前主任务 | 权威明细 |
|---|---|---:|---|---|---|
| WS-FIELD | #4029 手机现场问题调查 | P0 | BLOCKED / INVESTIGATING | 收集手机及对端/服务端原始日志，关联单条 message_id | PHONE_FIELD_TEST_LEDGER.md |
| WS-AUDIT | 第三方审计成果复核与 PAUSE-007 收尾 | P1 | PAUSED | 保留 U-01..U-38 成果；核实材料完整性并逐项映射当前生产代码 | PAUSED_WORK_RESUME_REGISTER.md §6/§8 |
| WS-STAGE0 | 三服务异构独立进程 E2E | P1 | PLANNED / NOT PASSED | 建立 server2.py、rescue2.py、chat.py 独立 OS process harness | PAUSED_WORK_RESUME_REGISTER.md §6/§8 |
| WS-VALIDATION | 仿真、故障注入与测试逃逸改进 | P1 | PLANNED | 设计网络、ACK/fragment、进程编排、Android lifecycle harness | ENGINEERING_VALIDATION_STANDARD.md |
| WS-SOURCE-AUDIT | 全源码及跨模块审计方法 | P2 | PLANNED | 固定源码 manifest，建立文件/行为双维覆盖与跨模块复核 | SOURCE_AUDIT_COVERAGE_STANDARD.md |
| WS-THIRD-PARTY | 第三方审计制度与供应方能力矩阵 | P2 | IN_PROGRESS（制度文档阶段性完成） | 建立审计者筛选、小范围试审和成本收益评估 | THIRD_PARTY_AUDIT_STANDARD.md |
| WS-SELF-AUDIT | 助手/开发者自我审计与独立复核 | P1 | PLANNED | 将开工前、执行中、交付前自检变成每批验收清单 | ENGINEERING_VALIDATION_STANDARD.md |
| WS-ASSETS | 长期工程资产与文档可靠记忆 | P1 | IN_PROGRESS | 执行无旧聊天上下文冷启动演练，修复缺口并复测 | ENGINEERING_ASSET_REGISTRY.md §8/§9；HANDOFFS/HANDOFF-20261219-CONTINUITY-01.md |
| WS-ARCH | LAN P2P 架构与阶段性开发 | P2 | PAUSED / 按门禁恢复 | 遵守 Stage-0 → Design Freeze → Implementation 门禁 | GOVERNANCE_MASTER.md |

以上是 2026-12-19 治理快照，不代表所有远端分支、PR、Run 或设备现状已重新核验。恢复任何工作线时必须刷新证据。WS-FIELD 的 BLOCKED 表示等待现场原始证据，不表示工作取消。

## 3. 工作线状态卡模板
### WS-XXX — 名称
- 目标/成功结果：
- 范围内 / 范围外：
- 优先级/状态：
- 当前阶段/阶段退出条件：
- 权威仓库/分支：
- 固定基线 commit（注明核验时间）：
- 当前候选 commit：
- 已完成工作及证据：
- 未解决问题 / 风险：
- 依赖工作线：
- 当前阻塞 / 等待输入：
- 下一项唯一主任务：
- 完成验收标准：
- 授权状态 / 明确禁止：
- 专题文档 / 原始证据：
- 最近核验时间 / 下次恢复检查：

## 4. 批次计划与执行记录
每条工作线按 Batch ID 记录目标、输入基线、步骤、预期输出、测试/审查方法、通过标准、失败处理、授权边界、结果、commit、Run 和残余风险。未通过验收的批次不得标为完成。

## 5. 依赖与优先级变更
优先级变化必须记录原优先级、新优先级、用户指令或风险依据、受影响工作线、暂停/恢复动作、事件 ID。不得通过悄悄改表格覆盖历史决策。

## 6. 会话接续
新对话按 NEW_SESSION_RESUME_PROMPT.md 执行；handoff 格式与生命周期规则见 SESSION_HANDOFF_STANDARD.md。真实技术状态以对应专题账本和 GitHub 当前事实为准。

## 7. 讨论成果的记录责任

讨论不是权威存储。凡形成可影响后续工作的决定、约束、方案取舍、风险、发现、证据边界、验收标准或未决问题，必须按 `DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` 在本批及时入库。每条工作线状态变化同时更新本登记册；不在此复制技术细节，只引用专题主记录和事件 ID。建议、待确认事项不得写成已批准决策。

## 8. WS-ASSETS / 冷启动接续专项状态（2026-12-19）

- **Batch:** `BATCH-CONTINUITY-2026-12-19-01`
- **目标：** 任意新对话不依赖旧聊天/模型记忆，仅凭权威文档和实时 GitHub 事实恢复工作。
- **本批状态：** 制度与提示词升级已写入；已进行同一会话内的文档限定预演，发现并修复 WS-ASSETS 下一步描述不够具体、总控最新状态快照缺失的问题。由于预演者仍处于原会话上下文，不能算独立冷启动验收；工作线仍为 `IN_PROGRESS`。
- **新增主标准：** `docs/DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md`。
- **升级提示词：** `docs/NEW_SESSION_RESUME_PROMPT.md` v2。
- **同步制度：** `SESSION_HANDOFF_STANDARD.md` §8-9；本登记册 §7；`ENGINEERING_ASSET_REGISTRY.md` §8；`GOVERNANCE_MASTER.md` §3.54；事件 `GOV-20261219-10`。
- **下一项唯一主任务：** 执行独立冷启动演练；此后将同一套权威状态校准机制用于每个新批次、工作线切换/恢复、进度核对和证据冲突处理。
- **通过标准：** 独立读取者可正确恢复优先级/工作线/阻塞/授权/证据等级；不混淆历史快照与实时事实；不漏掉暂停事项；能定位专题主记录；未确认事项明确标 UNKNOWN；所有重要讨论均有唯一主记录。
- **授权边界：** 本批仅文档治理；无 runtime/tests/workflow/schema/build/deployment 修改，无合并、安装、部署、服务重启或真机测试授权。
- **Handoff：** `docs/HANDOFFS/HANDOFF-20261219-CONTINUITY-01.md`。

## 9. 对话内持续校准规则

- 已由用户明确接受：权威文档机制同时用于新对话冷启动和正在进行的对话中的工作接续核对/校准。
- 触发点、读取范围、实时核验、冲突处理和轻量豁免见 `DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` §10；本批交接见 `HANDOFFS/HANDOFF-20261219-CALIBRATION-02.md`。
- 下一项验收仍是独立冷启动演练；日常批次执行按 §10 进行轻量校准。

## 10. 可复用连续性规范资产

- **资产主标准：** `docs/LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md`（STD-CONTINUITY-001 v1.0）。
- **定位：** 将本项目形成的权威项目记忆、冷启动恢复、对话内持续校准、重要讨论入库、证据与授权分离、批次 handoff 和独立验收方法，提炼为其他长期开发项目可映射采用的通用规范。
- **本项目状态：** 已建立标准并登记资产；Device Finder 自身独立冷启动验收仍按 WS-ASSETS §8 所列状态执行，不能因规范文件建立而自动标记通过。
- **跨项目状态：** 可复用设计已形成；尚无其他项目实施/验收证据。
- **本批 handoff：** `HANDOFFS/HANDOFF-20261219-REUSABLE-CONTINUITY-STANDARD-03.md`。
