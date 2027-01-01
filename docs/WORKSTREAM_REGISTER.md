# 项目工作线路总登记册（当前状态索引）

> 本文件登记所有持续性工作线路的当前状态、优先级、依赖和续接入口。全局当前状态仍以 GOVERNANCE_MASTER.md 为唯一权威入口；本文件是其工作线路索引，不与专题技术账本竞争。恢复时必须刷新 GitHub 事实。

## 1. 管理规则
1. 每条长期工作线使用稳定 WS-* ID；不得因换对话、换分支或暂停而重编号。
2. 每条工作线只指定一个当前阶段和一个下一步主任务；其他事项列为后续队列。
3. 状态、验证状态、授权状态分别记录。文档完成、代码完成、CI 通过、现场验证和生产同步不得混为一谈。
4. 工作线切换前必须完成当前批次 closeout，并记录未完成项、依赖和恢复点。
5. 状态变化同步更新本登记册、总控摘要；重大变化追加治理事件。
6. 若本登记册与 GitHub 事实冲突，标记 NEEDS_RECONCILIATION，先核实后更新。
7. 每个重要批次结束必须登记工作线 ID、PR/分支、base/HEAD SHA、Run ID 与实际 tested SHA、Jobs 终态、测试覆盖、未覆盖项、合并/生产同步/部署/安装/真机状态和下一步；不得只留在对话或专题文件。
8. 若 Run tested SHA 与当前 HEAD 不同，必须 compare 差异；明确标记 CI 对当前 HEAD 的适用性。旧状态保留时标注历史日期及替代记录位置。
9. 跨总控、工作线登记、专题 ledger、治理事件做状态一致性检查；候选测试证据不得自动升级为生产或现场验证。
10. 每个批次开始及设计/实现/吸收/集成/验收前，必须登记“架构不变量检查”和“跨工作线影响”：确认即时可靠通信、项目感知、事件驱动、近零空闲能耗同时成立；识别共享状态 owner、scheduler/timer、Peer/Path/Listener/Lease/Generation、ACK/Outbox 和存储边界；列明相关工作线及兼容/冲突结论。
11. 不得在多条工作线并行维护相互竞争的同一状态 owner、调度器、timer、Listener 生命周期或协议语义。确需并行探索时，必须指定唯一集成承载线、明确隔离边界和裁决记录；其他线路仅提供候选/证据，不得各自宣布主线完成。
12. 发现架构偏差、跨线冲突或权威状态不一致时，先暂停受影响批次的实现/合并，标记 `NEEDS_RECONCILIATION`，回查 GOVERNANCE_MASTER 对应规则和专题主记录；记录偏差类型、影响范围、最小修正、回归覆盖及恢复条件。未经纠偏验收不得把该批次标为完成。
13. 未获明确授权，不修改 runtime、合并、安装、部署、重启服务或启动真机测试。

状态：PLANNED、READY_TO_RESUME、IN_PROGRESS、PAUSED、BLOCKED、CLOSED_WITH_EVIDENCE。优先级：P0、P1、P2、P3。证据成熟度独立标记。

## 2. 当前工作线路快照（2026-12-22；实时 GitHub 核验）

| ID | 工作线路 | 优先级 | 状态 | 当前主任务 | 权威明细 |
|---|---|---:|---|---|---|
| WS-FIELD | #4029 手机现场问题调查 | P0 | IN_PROGRESS / CANDIDATE_IMPLEMENTATION | ZL-01–04完成；ZL-05A已补齐候选目标重试快照和advisory策略，但尚未接入发送构建循环；ZL-05B待完成统一路由准入及短/长消息构建计数测试 | PHONE_FIELD_TEST_LEDGER.md；[ZTE_LOG_AUDIT_ISSUE_REGISTER_20261222.md](ZTE_LOG_AUDIT_ISSUE_REGISTER_20261222.md) §7–§10；本文件 §20–§22 |
| WS-AUDIT | 第三方审计成果复核与 PAUSE-007 收尾 | P1 | PAUSED | 保留 U-01..U-38 成果；核实材料完整性并逐项映射当前生产代码 | PAUSED_WORK_RESUME_REGISTER.md §6/§8 |
| WS-STAGE0 | 三服务异构独立进程 E2E | P1 | IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT | 已有三服务独立 OS process harness；不再从零搭建。因WS-FIELD P0日志增长专项优先，Stage-0 M1暂缓 | GOVERNANCE_MASTER.md §3.64–§3.66；本文件 §17–§19；PR #14/#15/#16 |
| WS-VALIDATION | 仿真、故障注入与测试逃逸改进 | P1 | IN_PROGRESS / AVD-01 | 先完成现有 Unit/Service/E4/设备覆盖矩阵与 Harness 有效性审计；首项核实 Gate 1 单 Listener/Socket owner 硬断言及单 AVD isolation 测试执行结果 | AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md；ENGINEERING_VALIDATION_STANDARD.md |
| WS-SOURCE-AUDIT | 全源码及跨模块审计方法 | P2 | PLANNED | 固定源码 manifest，建立文件/行为双维覆盖与跨模块复核 | SOURCE_AUDIT_COVERAGE_STANDARD.md |
| WS-THIRD-PARTY | 第三方审计制度与供应方能力矩阵 | P2 | IN_PROGRESS（制度文档阶段性完成） | 建立审计者筛选、小范围试审和成本收益评估 | THIRD_PARTY_AUDIT_STANDARD.md |
| WS-SELF-AUDIT | 助手/开发者自我审计与独立复核 | P1 | PLANNED | 将开工前、执行中、交付前自检变成每批验收清单 | ENGINEERING_VALIDATION_STANDARD.md |
| WS-ASSETS | 长期工程资产治理、经验学习与跨项目验证 | P1 | IN_PROGRESS / A1-A2-COMPLETE / A3-COMPLETE | 维护项目专属与通用资产；将缺陷经验转成可执行规则/测试/门禁；跟踪成熟度、复用、跨项目采用与独立验证；执行复审、去重、替代/退役及效果评估 | ENGINEERING_ASSET_REGISTRY.md §15–§21；EXPERIENCE_LEARNING_PREVENTION_STANDARD.md；docs/knowledge/；本文件 §22 |
| WS-ARCH | LAN P2P 架构与阶段性开发 | P2 | PAUSED / bounded G0-G1 static review complete; full gate retained | 遵守 Stage-0 → Design Freeze → Implementation 门禁；G0/G1 结果见本文件 §1313 | GOVERNANCE_MASTER.md；ARCH-G0G1-20261227-01 |
| WS-PR19 | PR #19 INIT-04/Stage-0 选择性吸收与语义复核 | P1 | IN_PROGRESS / SELECTIVE_IMPLEMENTATION | NetworkCallback filter 已吸收；NSP-01 已完成；先完成 AVD-01，再执行已授权的 NSP-02；Outbox eligibility 与 peer backoff 沿用既有决定，分批实现并同步专项测试 | GOVERNANCE_MASTER.md §3.105、§3.110；REPOSITORY_BRANCH_REGISTER_2026-12-24.md §8–§9；AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md |

本表中 WS-STAGE0 已按 2026-12-22 实时 GitHub 证据更新；其余工作线状态仍沿用最近登记快照，不能据此推断其在 2026-12-22 均已重新核验。恢复任何工作线时必须刷新证据。WS-FIELD 的 BLOCKED 表示等待现场原始证据，不表示工作取消。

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
- 架构不变量检查 / 跨工作线影响 / 冲突裁决：
- 共享状态 owner / scheduler / timer / 生命周期边界：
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
- **本批状态：** 制度与提示词升级已写入；独立新对话冷启动演练已完成并通过功能性验收（见 GOV-20261219-13）。演练者未使用旧聊天补充项目事实，并正确恢复 P0/P1 优先级、#4029 证据边界、暂停项、授权限制和唯一下一步。验收复核发现两条 P2 工作线未出现在演练回复中，已在本批修正提示词和恢复清单；该遗漏不改变 P0/P1 排序。工作线保持 `IN_PROGRESS`，下一步为使用修订后的提示词进行一次独立复测。
- **新增主标准：** `docs/DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md`。
- **升级提示词：** `docs/NEW_SESSION_RESUME_PROMPT.md` v4（已加入九条工作线逐项核对）。
- **同步制度：** `SESSION_HANDOFF_STANDARD.md` §8-9、§12；本登记册 §7、§11；`ENGINEERING_ASSET_REGISTRY.md` §8；`GOVERNANCE_MASTER.md` §3.54、§3.58；事件 `GOV-20261219-10`、`GOV-20261219-13`。
- **下一项唯一主任务：** 使用修订后的 v4 提示词，在独立新对话中复测九条工作线恢复完整性；此后将同一套权威状态校准机制用于每个新批次、工作线切换/恢复、进度核对和证据冲突处理。
- **通过标准：** 独立读取者可正确恢复优先级/工作线/阻塞/授权/证据等级；不混淆历史快照与实时事实；不漏掉暂停事项；能定位专题主记录；未确认事项明确标 UNKNOWN；所有重要讨论均有唯一主记录。
- **授权边界：** 本批仅文档治理；无 runtime/tests/workflow/schema/build/deployment 修改，无合并、安装、部署、服务重启或真机测试授权。
- **当前 Handoff：** `docs/HANDOFFS/HANDOFF-20261219-COLDSTART-ACCEPTANCE-01.md`；此前 handoff 保留为历史记录。

## 9. 对话内持续校准规则

- 已由用户明确接受：权威文档机制同时用于新对话冷启动和正在进行的对话中的工作接续核对/校准。
- 触发点、读取范围、实时核验、冲突处理和轻量豁免见 `DECISION_AND_DISCUSSION_CAPTURE_STANDARD.md` §10；本批交接见 `HANDOFFS/HANDOFF-20261219-CALIBRATION-02.md`。
- 下一项验收是使用 v4 提示词进行独立冷启动复测，重点确认九条工作线完整恢复；日常批次执行按 §10 进行轻量校准。

## 10. 可复用连续性规范资产

- **资产主标准：** `docs/LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md`（STD-CONTINUITY-001 v1.1）。
- **定位：** 将本项目形成的权威项目记忆、冷启动恢复、对话内持续校准、重要讨论入库、证据与授权分离、批次 handoff 和独立验收方法，提炼为其他长期开发项目可映射采用的通用规范。
- **本项目状态：** 通用标准 v1.1 已建立并登记；Device Finder 的 v4 独立冷启动演练已通过，v4.1 独立新对话报告按 §14 记录为 `COLD_START_REHEARSAL_V4.1_REPORTED_PASS`。两项证据各自按对应批次和范围解释，不互相替代。
- **项目专用资产边界：** `NEW_SESSION_RESUME_PROMPT.md` 是 Device Finder 专用恢复入口，不是通用模板；其他项目须映射自身权威系统、状态模型、工作流和授权门禁。
- **跨项目状态：** 可复用设计已形成；尚无其他项目实施/验收证据。完成独立项目的角色映射、专用恢复入口和无旧聊天上下文的独立冷启动验收，并记录基线、结果、遗漏及复测后，方可更新为跨项目验证通过。
- **本批 handoff：** `HANDOFFS/HANDOFF-20261219-REUSABLE-CONTINUITY-STANDARD-03.md`。


## 11. 独立冷启动验收结果与恢复完整性改进（2026-12-19）

- **Batch:** BATCH-CONTINUITY-COLDSTART-ACCEPTANCE-01
- **演练结论：** COLD_START_REHEARSAL_PASSED（功能性验收通过）。独立新对话仅凭生产权威文档与实时 GitHub 事实，正确恢复了当前 P0/P1 工作优先级、#4029 现场问题的 UNKNOWN/证据边界、关键暂停项、Stage-0 未 Exit、PR/CI 历史证据限制、禁止操作和唯一下一步。
- **验收复核发现：** 演练回复列出 7 条工作线，但权威登记册有 9 条；遗漏 WS-SOURCE-AUDIT 与 WS-THIRD-PARTY。该遗漏属于恢复完整性缺口，不影响最高优先级任务与授权判断。
- **概念边界：** WS-AUDIT 是第三方审计成果复核/材料收尾与生产映射；WS-SOURCE-AUDIT 是内部全源码与跨模块审计覆盖方法；WS-THIRD-PARTY 是第三方审计制度、审计者筛选及供应方能力评价。三者不得合并或相互替代。
- **改进措施：** 将九条工作线完整清单和职责区别加入 v4 冷启动提示词；要求恢复输出逐项对照 WORKSTREAM_REGISTER.md，不得只列优先级靠前的工作线。
- **状态边界：** 独立演练功能性验收通过；本次持久化更新是本批治理动作。修订提示词的第二次独立复测尚未完成，跨项目采用也尚无实施证据。
- **下一步唯一任务：** 在独立新对话中使用 v4 提示词复测，确认九条工作线均被识别且职责未混淆。
- **授权：** 仅文档治理；不修改 runtime/tests/workflow/schema/build/deployment，不合并 PR，不安装 APK，不部署/重启 Armbian，不启动真机测试。


## 12. v4 独立冷启动复测结果（2026-12-19）

- **Batch:** `BATCH-CONTINUITY-COLDSTART-V4-2026-12-19-01`
- **结果：** `COLD_START_REHEARSAL_PASSED`。本次在独立新对话中以 v4 提示词作为首条项目指令，事实仅从生产权威分支文档和本轮 GitHub 查询恢复；没有使用旧聊天摘要补充项目状态。
- **完整性：** 九条工作线全部逐项恢复，稳定 ID、优先级、状态和职责均与本登记册一致；特别区分 WS-AUDIT、WS-SOURCE-AUDIT、WS-THIRD-PARTY。
- **实时基线：** 生产分支 HEAD `d877e4ba84414615ec38d8428d66d85c691d0354`（由 PR #1 head 核验）；HEAD 提交只修改 `docs/NEW_SESSION_RESUME_PROMPT.md`，当前 HEAD 未发现匹配 Push Actions Run。v4 提示词 Blob SHA：`d93d38129d6d9b7df1ac87793ebdf00d9db1ccd6`。
- **P0 现场证据：** #4029 Run `49858388723` 精确 tested SHA `6bd346eb9cbd642e920212b5c62a048d19ce18f4`；10/10 Jobs completed/success。APK artifact ID `17029367039`，936,802 bytes，ZIP digest `a119738d6445f7eb1c054b4da9fdd763af1ac71c1c638a474bbe10428b82da8c`。该证据不证明设备安装 APK 字节身份或真机问题已解决。
- **现场未知项：** `PHONE-ISSUE-0001` 仍 OBSERVED/INVESTIGATING；手机安装 APK SHA、精确复现步骤、受影响 message_id、手机/对端/服务端原始日志均未在账本中取得；根因 UNKNOWN。唯一下一项技术任务仍是只读收集这些日志并建立单条消息端到端时间线。
- **候选边界（2026-12-19 历史快照）：** 当时 PR #10/#11/#13/#14/#15 均 Open 且未合并；PR #13 base SHA `a0bfe2146504be6a5561535166476c4a9eb6b7b2` 相对生产 HEAD 落后 88 commits（生产 HEAD 是其后代），不得把该 PR 当作已基于当前生产 HEAD 的候选。PR #15 的历史 Run `50282226214` 验证旧 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe`，不是当前 PR head `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`。
- **授权：** 本批仅文档治理和只读 GitHub 核验；未修改 runtime/tests/workflow/schema/build/deployment，未合并 PR、安装 APK、部署/重启 Armbian 或启动真机测试。
- **Handoff：** `docs/HANDOFFS/HANDOFF-20261219-V4-COLDSTART-01.md`。
- **后续：** v4 冷启动完整性复测已通过；WS-ASSETS 继续维护持续校准和文档链。项目最高优先级仍是 WS-FIELD #4029，等待现场原始日志，不因本次验收切换技术优先级。


## 13. 恢复/校准只读门禁（RECOVERY-READONLY-001）

- `COLD START` 和 `IN-SESSION CALIBRATION` 均先执行只读恢复：核对总控、工作线、专题主记录、handoff 和相关 GitHub 实时事实。
- 恢复/校准报告提交前，不创建、修改、删除或提交项目文件。发现缺口/冲突先报告，不自动补写治理事件、handoff、登记册或提示词。
- 报告后等待用户批准具体写入范围；只执行获批范围，写入前刷新 HEAD/Blob SHA，写入后回读验证。
- 口令约定及完整规则见 `NEW_SESSION_RESUME_PROMPT.md` §2B、`SESSION_HANDOFF_STANDARD.md` §13 和 `GOVERNANCE_MASTER.md` §3.60。
- 该门禁只约束恢复/校准阶段，不取消正常工作阶段的记录责任，也不改变各工作线优先级或技术状态。


## 14. v4.1 独立冷启动复测与实时 PR 覆盖核对（2026-12-19）

- **Batch:** `BATCH-CONTINUITY-COLDSTART-V4.1-2026-12-19-01`。
- **提示词基线：** `NEW_SESSION_RESUME_PROMPT.md` v4.1，Blob SHA `7513f6991d74c021c3b1b28817789d445034b6f8`；本轮生产分支核验起点 HEAD `20d78d93fe86d81373b8287c9f988bd086e6b3ac`。
- **复测来源与结论：** 用户提供了另一独立新对话的 COLD START 报告；报告按 RECOVERY-READONLY-001 声明只读，并恢复九条工作线及九项暂停事项。当前对话核验了提示词版本/Blob、工作线和暂停登记覆盖、PR #9/#12 实时状态及本登记册/资产索引中的旧描述。记录为 `COLD_START_REHEARSAL_V4.1_REPORTED_PASS`；不把用户提供的演练报告误称为本对话重新执行的独立冷启动。
- **PR 覆盖补充：** PR #9 当前 Open、非 Draft、Unmerged；base `test/primary-snapshot-base-20261210`，head `fix/primary-snapshot-dispatch-20261210`。PR #12 当前 Merged，合并目标 `test/lan-p2p-recovery-init04-integration-20261217`，merge commit `339951bd1a35fe2a09a335d4d9ba0e95869e338f`；该合并不代表同步到生产分支。此前报告的 PR #9 遗漏已识别。
- **#4029 表述：** 沿用用户确认的准确表述“Run #4029，Run ID：`49858388723`”；其 CI 成功不证明现场问题已解决或设备安装 APK 字节身份。
- **文档一致性：** 历史 §8–§12 保留为当时的 v4 时间线，不覆盖其历史事实；本节作为当前 v4.1 状态补充。WS-ASSETS 不再以“等待 v4 复测”为下一项任务。
- **当前技术优先级：** WS-FIELD / #4029 仍 P0 / BLOCKED / INVESTIGATING；现场根因 UNKNOWN，唯一技术主任务仍是只读收集手机、对端和服务端原始日志并关联 message_id。
- **授权/副作用：** 本批仅更新 Markdown 治理文档；不修改 runtime/tests/workflow/schema/build/deployment，不合并 PR，不安装 APK，不部署/重启 Armbian，不启动真机测试。docs-only 不代表 runtime CI 通过。
- **Handoff：** `HANDOFFS/HANDOFF-20261219-V4-COLDSTART-01.md` 的 v4.1 follow-up。


## 15. ZTE 12/18–22 日志审计总台账（2026-12-22）

- **专题明细：** `ZTE_LOG_AUDIT_ISSUE_REGISTER_20261222.md`，覆盖 LT-01～LT-24、长消息重复构建、Rescue2 解码失败、EBADF、日志体积和后续关闭标准。
- **审计基线：** `test/zte-init04-ready-gate-20261216`，commit `6bd346eb9cbd642e920212b5c62a048d19ce18f4`，Run #4029 / ID `49858388723`，10/10 Jobs success。
- **当前状态：** 9 批源码审计完成；本审计没有 runtime/Python/tests 修改，没有修复后 CI，没有真机回归。标记 `AUDIT_COMPLETE / FIX_NOT_STARTED / DEVICE_NOT_VERIFIED`。
- **关键未闭合：** Note8 持续无法取得新定位的系统原因、EBADF 具体触发、Rescue2 899/660-byte ValueError 根因、Rescue2 durable assembly/final ACK、27.60MB/天日志的模块字节分布。目标消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61` 已确认 Redmi 4X 与 Note8 final ACK 持久化；Rescue2 未完成最终确认。详见 `ZTE_LONG_MESSAGE_E2E_EVIDENCE_20261222.md`。
- **Rescue2 独立候选：** PR #16 / Run #4137（8 Jobs completed：7 success、1 skipped build；Python 625 tests、1 skipped）仅是诊断增强证据，不是 Android ZTE 修复或端到端消息交付证明；PR 仍 Draft/Open/Unmerged。
- **下一项唯一主任务：** 只读审计 Rescue2 解码/分片存储/组装/final ACK 的失败分支，利用诊断 reason_code 定位 899/660-byte ValueError；不合并 PR、不修改生产 runtime。
- **授权边界：** 本次仅新增/更新 Markdown 治理文档；不修改 runtime/tests/workflow/schema/build/deployment，不合并 PR、不安装 APK、不部署服务、不执行真机测试。docs-only 不代表 runtime CI 通过。


## 16. 单条长消息端到端证据关联（2026-12-22）

- **证据索引：** `ZTE_LONG_MESSAGE_E2E_EVIDENCE_20261222.md`，目标 message_id `a9047ddc-3468-4c33-8dbe-8255c5e7ec61`。
- **4X：** 378/378 唯一 fragment ACK；18:50:54 ZTE 持久化最终 `chat.ack`。
- **Note8：** 378/378 唯一 fragment ACK；18:51:31 ZTE 持久化最终 `chat.ack`。
- **Rescue2：** 39 条 fragment ACK 记录、31 个唯一索引（0–31 缺 27）；无该 message_id 的 final `chat.ack persisted`；目标持续 `2/3` pending。
- **Rescue2 日志相关性：** 同一发送源 IP 与时间窗口内 39 条 `chat.fragment` receive 和 7 条 899-byte ValueError reject；旧日志缺 message_id/index/reason_code，故为强相关而非逐包确定映射。
- **下一步：** 只读定位 Rescue2 ValueError 的确切解码/校验/重组分支；本轮没有修复、CI、部署或真机复测。


## 17. WS-STAGE0 进度纠偏与候选证据矩阵（2026-12-22）

| 候选 | 分支 / 当前 HEAD | CI 实际 tested SHA | CI 终态 | 已验证内容 | 当前边界 |
|---|---|---|---|---|---|
| PR #14 | `test/stage0-three-service-e2e-20261218` / `4ac2c6e5b750335f7d2c6c67927da5df53e23819` | 同 HEAD | Run #4078 / `50225795258`，10/10 success | 三服务独立 OS process harness；server2 独立重启；路由恢复；server2→chat/rescue 反向投递与 per-target durable ACK | Draft/Open/Unmerged；POSIX 进程测试；base 是隔离候选分支，不是生产 |
| PR #15 | `test/stage0-cross-platform-faults-20261218` / `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` | `da36a6bf371ea9db638de4d018b9bed48cb891fe` | Run #4100 / `50282226214`，10 success、1 build skipped | Windows 三服务进程 E2E job；候选 Windows UDP reset 配置；POSIX server2 shutdown/port release 测试 | 当前 HEAD 比 tested SHA 多 8 个 docs-only commits；标记 CI_STALE_FOR_HEAD_DOCS_ONLY；build skipped；Draft/Open/Unmerged |
| PR #16 | `test/rescue2-fragment-diagnostics-20261222` / `a9f2658d8d97df2260a9ef65907be15e0d91f212` | 同 HEAD | Run #4137 / `51054382293`，7 success、1 build skipped；Python 625 tests / 1 skipped | Rescue2 诊断；真实 UDP 378-fragment 重传/final ACK loss；独立 OS receiver restart 后续收、durable assembly/final ACK | Draft/Open/Unmerged；无 Android build；未证明现场设备运行该候选 |

- **当前状态：** 三服务独立进程测试基础不再 PLANNED；Stage-0 整体仍 NOT PASSED / NOT EXIT。
- **禁止重复：** 不再重新建立三服务 process harness，不重复实现 PR #14 已有的独立 server2 restart/反向投递/持久化 ACK 测试，也不重复 PR #15 已有的 Windows 进程 E2E 和 PR #16 已有的 378-fragment loopback/接收进程重启测试。先逐项比对既有测试覆盖，再为真实缺口设计增量验证。
- **下一步：** 对照 GOVERNANCE_MASTER.md §3.64 的 Stage-0 完整门槛建立“已覆盖/部分覆盖/未覆盖/现场待证”矩阵；只对确实未覆盖的门槛提出最小增量测试。现场 Rescue2 故障单独追踪，不从候选 CI 推断设备已修复。
- **生产/设备边界：** 三个 PR 均 Draft/Open/Unmerged；PR #14/#15 base 为隔离候选分支链，PR #16 base 为历史生产 SHA。没有生产同步、APK 安装、Armbian 部署或新真机验证。
- **授权：** 本节仅登记既有证据，不授权合并、代码修改、部署或真机测试。
## 18. WS-STAGE0 剩余验收矩阵（BATCH-STAGE0-MATRIX-2026-12-22-01）

> 范围：本矩阵核对 Stage-0 Python 三服务进程/接收链验收切片，重点映射 PR #14/#15/#16 与历史 Listener Harness；不是 Stage-0 六条审计线的替代，也不代表 Stage-0 Exit。

| 门槛 | 现有证据 | 当前判断 | 仍缺少的证据 / 边界 |
|---|---|---|---|
| 三服务独立 OS process 与双向投递 | PR #14 Run #4078（10/10 Jobs success，tested SHA = HEAD 4ac2c6e5b750335f7d2c6c67927da5df53e23819）：真实独立进程 harness；server2 重启后路由恢复；server2→chat.py/rescue2.py 反向投递；逐目标 durable ACK / Outbox delivered。PR 描述确认使用隔离端口与 SQLite 文件。 | CANDIDATE_VERIFIED | 仅隔离候选/loopback/SQLite；PR 未合并。不能据此推断生产代码已具备相同语义。 |
| DB topology / scope / durability | PR #14 harness 使用独立 SQLite 文件；历史 Run #3163 对三服务独立 UDP Listener 做独立进程启动与 ACK 流程。 | PARTIAL | 尚无完整 DB topology/scope 断言表：各服务 DB 文件归属、跨服务是否误共享、并发 writer/锁、进程崩溃后各表状态与恢复边界，未逐项绑定测试方法和精确 SHA。隔离 SQLite 文件存在，不等于 DB scope 门槛通过。 |
| Peer challenge / endpoint admission / ACK | 历史 Run #3163：三服务真实 UDP Listener Ready，发送 authenticated peer.hello，验证 peer.ack、反向 challenge_only HELLO、nonce-bound ACK，并验证精确 endpoint admission。PR #14 Run #4078 又覆盖路由恢复、反向投递和 durable ACK。 | PARTIAL | 尚未证明三服务在完整重启/并发/过期 endpoint/错误 nonce/旧 endpoint 覆盖等负向边界上语义一致；现有摘要不足以证明完整 challenge admission 与 ACK rejection 矩阵。 |
| 短消息 / 长消息 | PR #14 双向投递与 durable ACK 提供一般消息投递证据，但摘要未明确标识短消息边界用例。PR #16 Run #4137 在受控 UDP/loopback 下验证 378-fragment 长消息、重传、final ACK 丢失恢复及 durable assembly/final ACK。 | PARTIAL | 长消息仅覆盖候选 Rescue2 接收端受控场景；短消息显式测试、消息尺寸边界、多个并发长消息及真实 Android→Rescue2 路径仍未由这些 PR 证明。 |
| Fragment ACK / retry / final ACK / receiver recovery | PR #16 Run #4137：7 success、1 build skipped；Python 625 tests、1 skipped；真实 UDP 378-fragment 重传、final ACK 丢失恢复、独立 OS receiver process 重启后续收并完成 durable assembly/final ACK。 | SUBCASE_VERIFIED / PARTIAL | 覆盖候选 Rescue2 接收端受控场景，不覆盖现场 ZTE 消息；旧现场日志没有 message_id/index/reason_code。重复/乱序/损坏片、并发组装冲突、sender Outbox 与 receiver DB 跨进程故障窗口，尚未逐项证明。 |
| 三服务 shutdown / port release | 历史 Run #3163 覆盖三服务 POSIX 子进程 SIGTERM、退出码与 UDP port rebind；PR #15 Run #4100 有 POSIX server2 shutdown/port-release 测试，并有三服务独立终止/重启场景。 | PARTIAL | PR #15 没有证明 chat.py/rescue2.py/server2.py 各自所有 TCP/UDP/HTTP/maintenance worker 在所有退出路径均释放；显式 port-release 测试在现有登记中只绑定 server2。Windows 三服务 E2E 不等于 Windows 下每个服务的完整 shutdown/port-release 矩阵通过。 |
| Linux / Windows process coverage | PR #14 Run #4078 10/10 Jobs success；PR #15 Run #4100 Windows 三服务 process E2E Job success；PR #16 Run #4137 Linux/Windows Python 验证 Jobs success。 | PARTIAL | PR #15 tested SHA da36a6bf371ea9db638de4d018b9bed48cb891fe 与 HEAD 4331df0185300fc3ccc3e00cb03c8de0e6f03a29 不同；两者之间 8 commits 为 docs-only，因此代码/测试可作为历史有效证据，但仍标记 CI_STALE_FOR_HEAD_DOCS_ONLY。PR #15/#16 Android build skipped；PR #14 Build APK Job success 只证明构建 Job 成功，不自动证明 Android 单测或设备行为。 |
| 当前候选 SHA 完整 CI | PR #14 与 PR #16 记录中 Run tested SHA 与对应 HEAD 精确一致；PR #15 为 docs-only SHA 差异。 | PARTIAL | 三个 PR 均 Draft/Open/Unmerged；候选分支间有继承关系，PR #16 base 为历史生产 SHA。需要在候选收敛后，对一个明确当前候选 SHA 跑完整适用 CI；不能把不同 PR 的成功 Jobs 拼成统一候选全绿。 |
| Armbian host / systemd / installed-version | 历史 CI 曾构建最小 Armbian 候选包并做包内容/预检测试（例如 Run #3200）；PR #14 Run #4078 也有 Armbian package build/preflight Job success。 | NOT_DEVICE_VERIFIED | 没有本轮证据证明候选包已部署到目标 Armbian、systemd 实际 ExecStart/WorkingDirectory/StopTimeout、运行文件 SHA、PID→文件映射、真实 SIGTERM drain 或端口释放。CI 打包/预检不是部署或主机验收。 |
| Android sender / real LAN / OEM | PR #14 有 Build APK Job success；PR #15/#16 Android build skipped。ZTE 现场消息证据另见 WS-FIELD 和长消息索引。 | NOT_VERIFIED_BY_THESE_PRS | PR #14 APK build 不等于 Android testDebugUnitTest 全套通过，更不等于安装身份/现场测试。PR #14/#15/#16 均未提供目标 ZTE→Rescue2 消息完整 final ACK 证据；4X/Note8 成功不能替代 Rescue2。 |

### 本轮矩阵结论

1. 三服务独立进程基础设施、双向投递/持久化 ACK、server2 重启恢复、Windows 三服务进程 E2E、Rescue2 378 分片接收端重启恢复均已有候选级正向证据；禁止重做相同基础测试。
2. DB topology/scope、challenge 负向边界、短消息显式边界、fragment 故障组合、三服务逐一完整 shutdown/port release、单一当前候选完整 CI、Armbian systemd 现场验收仍有缺口或证据未充分绑定。
3. PR #14/#15/#16 均 Draft/Open/Unmerged。候选测试证据不能升级为生产同步、设备安装、现场交付或 Stage-0 Exit。
4. 本矩阵只覆盖 Python 三服务 process/receive slice。Stage-0 其余 Android Path/Listener、跨平台状态语义、真实网络/OEM 与六条审计线退出条件仍须按原总控逐项验收。

### 最小增量顺序（不启动新分支）

- M1 — 证据定点复核：只读检查 PR #14/#15/#16 完整测试文件与历史 Run #3163/#4078/#4100/#4137 对应测试名；将 DB、challenge、短消息、shutdown 四类未充分绑定项落实到具体测试方法/断言，不重复全量重跑。
- M2 — 单一候选收敛决策：比较 PR #14→#15 继承差异与 PR #16 的独立 base/范围，提出唯一可继续验证的候选及精确基线；只报告，不自动合并/改写分支。
- M3 — 仅对真实缺口增量验证：优先补 DB topology/scope 与三服务逐一 shutdown/port release；challenge 负向和短消息边界如已有测试则只登记引用。是否创建/复用测试分支及代码改动，另行取得明确授权。
- M4 — 主机门禁：Armbian systemd/installed-version 只能在目标主机实际只读核验/获准烟测后关闭；CI package build 不替代该门禁。

- 批次状态：AUDIT_COMPLETE / MATRIX_PARTIAL / NO_RUNTIME_CHANGE。
- 唯一下一步：M1，针对既有测试源码与测试方法做定点证据复核，先确认哪些缺口是真缺口、哪些只是登记未绑定；不新建测试、不改 runtime。


## 19. ZTE日志增长与耗电线索（BATCH-ZL-01-02-2026-12-23）

- 工作线：WS-FIELD，P0；当前阶段从广泛现场调查收敛到ZL-03最小候选修复设计。
- ZL-01日志字节归因：12/21按日志行时间戳筛选共133,535行、29,043,099 bytes（27.70 MiB）；CHAT 28,940,991 bytes（27.60 MiB，99.65%）。43,997条分片构建日志贡献10,183,270 bytes（35.06%）。
- ZL-02源码关联：单条长消息add4ca81-bd79-4aeb-b558-afcbaf2075e8（113,186字符、378片）12/21产生43,997条分片构建日志和8,791次发送入口；99.43%的发送入口快照显示5个未ACK目标中只有1个可用端点、4个无端点。发送路径先为所有未ACK目标构建完整JSON/HMAC分片，再做路由与发送预算检查；生产HEAD仍有相同结构。生产Outbox首轮重试和Peer discovery cooldown均为1,500ms。
- FileLogger I/O：生产实现每条INFO/WARN/ERROR文件日志单独open/write/flush/close并扫描旧日志目录；当日有132,422条CHAT记录，构成显著的I/O放大风险。
- 耗电边界：系统安全服务告警尚无时间戳/BatteryStats/bugreport关联，不能认定由Device Finder引起。重复构建、频繁调度和逐条文件I/O是合理的应用资源开销机制，但系统告警因果关系仍未证实。
- 源码身份：生产HEAD为07d473bec2afd698d6225eade4e60688dfdd93b1；候选诊断源码分支HEAD为4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa。现场日志中的逐目标构建诊断字段与候选包装器一致，但未取得安装APK SHA，不能断言设备安装包精确来源。
- 测试缺口：现有测试有分片正确性、重试延迟、每目标预算/恢复和日志格式测试；缺少混合目标状态下调度节奏、不可发送目标不预构建、重试间分片包复用和高频日志写入负载测试。
- 批次状态：ZL-01_COMPLETE / ZL-02_COMPLETE / NO_RUNTIME_CHANGE；无新分支、PR、CI、APK、部署或真机测试。
- 唯一下一步：ZL-03，基于生产HEAD提出最小候选修复与回归门禁；不直接修改生产runtime，不降日志级别、不删日志。系统告警关联另需采集告警时间与Android电池统计。

## 20. ZL-03修复基线与未来代码审计强制门禁（2026-12-23）

### 20.1 最小修复顺序

1. **逐目标准入前移：** 在构建单播/分片包前，逐目标检查ACK、固定目标发送预算、重试到期时间、当前Path/Route/Endpoint可用性。已ACK、预算耗尽、未到期、无可用路由/端点的目标本轮不构建。资格预检查使用一致快照；不确定状态按不发送处理并等待事件/有界探测。
2. **保留最终门禁：** 实际发送时仍须在正确同步边界重新验证ACK、事务性markAttempt、RouteBinding、Socket/Listener Lease及generation。前置准入只是资源优化，不是发送授权。Path A真实发送失败必须走dispatchLanChatTargetPacket()→handleLanChatPrimaryDispatchFailure()→既有Path B验证链。
3. **逐目标调度：** 不让一个无路由目标通过消息级minimumAttempts/hasUnattemptedRouteTargets反复拉起整条消息的昂贵预构建。按目标状态计算最早有效动作；无路由目标依靠网络/Peer/Path事件恢复，辅以低频有界探测；有路由目标按既有ACK/重试策略推进。不能无界轮询，也不能丢失恢复响应。
4. **短长消息统一：** 立即发送和Outbox重试共用入口，准入必须覆盖两者。短消息验证单包构建；长消息验证N片构建、认证、ACK窗口和最终chat.ack。
5. **首轮不做缓存：** 先让无资格目标不构建，再测量剩余重复构建成本；只有数据证明仍有显著开销时，才另行评估缓存key、内存上限、ACK位图交互、失效条件、并发与生命周期。
6. **FileLogger独立：** 首轮不改日志级别或删除诊断；批量落盘/目录清理节流另立小批次，保留flush、轮转、容量与崩溃前日志语义。

### 20.2 必须保持的不变量

- 无路由/无端点、未到重试时间、已ACK或预算耗尽目标：本轮不编码、不认证、不构建聊天数据包，不消耗发送尝试预算。
- 当前具备发送资格的目标不被其他无资格目标阻塞；目标恢复后可及时重新评估并续投。
- 目标身份、固定目标集合、逐目标ACK、持久化Outbox和每目标预算语义不变。
- 预检查与实际发送之间发生状态变化时，最终事务门禁拒绝过期发送；不得用旧Route/Socket/Listener Lease发包。
- Path A真实失败仍走真实失败处理链与Path B验证。
- 昂贵工作主要随真正具备发送资格的目标数增长，而非所有未ACK目标数增长。
- 空闲时无高频扫描/无效重试；网络/Peer/Path事件驱动恢复，补偿探测有明确上限。

### 20.3 最低回归矩阵

| 场景 | 必须断言 |
|---|---|
| 短消息：1个可达+多个无路由目标 | 仅可达目标构建/发送；无路由目标构建数为0 |
| 长消息：1个可达+多个无路由目标 | 仅为可达目标构建必要分片；无路由目标不触发N片JSON/HMAC |
| 已ACK/预算耗尽/未到期 | 构建数为0，发送预算不变化 |
| 无路由目标长时间离线 | 无高频整条Outbox唤醒/全量预构建；探测次数受上限约束 |
| 目标从离线恢复 | 网络/Peer/Path事件及时重新准入并完成投递 |
| ACK迟到、重复、乱序 | 不重复构建/发送已确认工作；ACK和Outbox状态一致 |
| 预检查后Route/Socket/Lease失效 | 最终门禁拒绝旧绑定，不向过期端点发送 |
| Path A真实发送失败 | 走dispatchLanChatTargetPacket()和handleLanChatPrimaryDispatchFailure()真实链并验证Path B |
| 多目标并发/网络切换 | 单目标失败不阻塞健康目标；无重复预算消耗/旧generation发送 |
| 高频日志压力 | 独立测量FileLogger吞吐、flush、目录扫描和容量；不以删日志优化 |

### 20.4 未来所有代码审计的通用资源效率清单

每次审计必须逐项标记“通过/缺陷/证据不足”：
1. 感知：是否真实事件/状态驱动；有无重复扫描、轮询、无效唤醒。
2. 准入：昂贵工作之前是否过滤已完成、未到期、预算耗尽、不可达或状态过期对象。
3. 工作放大：是否重复序列化、编码、加密/认证、分片、数据库读写、日志写入；开销是否随真正需要处理的对象增长。
4. 调度：是否按对象状态/最早有效事件调度；退避有界；一个失败对象是否拖累其他对象。
5. 竞态与安全：预检查后状态变化如何处理；最终发送/提交门禁是否保留并处于正确锁/事务边界。
6. 恢复：网络、路径、进程或资源恢复后能否及时重试；不能为降低资源而丢失恢复机会。
7. 生命周期：Socket、Listener、WakeLock、Executor、文件句柄、缓存等是否有上限、关闭、撤销和代际隔离。
8. 规模：单/多目标、短/长消息、低/高频、在线/离线/切换/恢复时资源量如何变化。
9. 可观测性：指标是否低开销且可测；区分CPU时间、墙钟时间、唤醒次数、I/O字节与日志字节。
10. 测试质量：不只验证最终成功，还验证无效工作没有发生/次数有界，并包含反例、故障注入、并发和状态恢复。

### 20.5 当前状态与边界

- ZL-03：DESIGN_BASELINED / IMPLEMENTATION_NOT_STARTED / CI_NOT_RUN / DEVICE_NOT_VERIFIED。
- 当前仅完成设计和治理标准；未修改runtime/tests/workflow，未创建分支/PR，未构建APK或执行设备/Armbian测试。
- 下一步先核对可复用分支和现有测试，再基于当前生产HEAD建立唯一隔离候选；先做目标级准入修复，调度、缓存、FileLogger分开处理。


## 21. ZL-04分支与测试覆盖复核（2026-12-23）

### 21.1 基线与分支选择

- 生产HEAD：`6d48010604b84ab0e2e235f703e82c1efdaed69c`。
- 已读取现存分支列表，并比较LAN P2P/Outbox/ACK/分片诊断相关候选。现有候选均不适合直接复用：fragment-build-observability ahead 1324/behind 264；zte-init04-ready-gate 1312/264；log3776-recovery 1290/264；recovery-init04-integration 1366/264；r-discovery-resource 210/264；r-ack-retry-gate-cleanup虽仅ahead 7但behind 268且基线更旧；feature/lan-p2p-v2-only2落后2406提交。前述多个候选merge-base为3f48995…，与当前生产HEAD隔着大量后续生产变更。
- 已建立唯一隔离候选：`test/zl04-target-admission-20261223`，其初始HEAD经分支清单复核，精确等于生产HEAD `6d48010604b84ab0e2e235f703e82c1efdaed69c`。
- 候选分支目前未改代码、未创建PR、未触发CI；它只是本轮后续实施工作区。

### 21.2 现有测试与覆盖缺口

| 现有测试 | 已覆盖 | 尚未覆盖 |
|---|---|---|
| LanChatRetryProbeAdmissionTest | ACK后抑制定向探测；恢复事件按Peer筛选未ACK消息 | 发送数据包构建前的目标准入 |
| LanChatRetryPolicyTest | 重试退避、Outbox唤醒间隔、未尝试路由5秒探测上限 | 混合目标真实调度与昂贵构建次数 |
| LanChatStorePersistenceTest | 固定收件人、持久化ACK、每目标8次预算 | 预算/到期/路由状态对构建阶段的零构建门禁 |
| LanChatTargetDispatchCoordinatorTest | ACK与发送协调、并发与fragment ACK行为 | 准入前构建抑制 |
| LanChatTargetDatagramDispatcherTest | loopback UDP、Peer隔离、ACK竞态、过期Path Lease拒绝 | 无资格目标在构建阶段被过滤 |
| LanP2pFragmentsTest | 分片/组装、边界、损坏片拒绝 | 多目标下分片构建次数与资源放大 |
| FragmentBuildTimingTest（旧诊断分支） | elapsed/uptime/thread CPU计算、WakeLock guard生命周期 | 目标准入；且所在分支高度分叉，不直接复用 |

### 21.3 生产调用链锚点与实施注意

- `sendLocalUdpMessage()`调用`transmitLocalUdpMessage()`；Outbox retry同样回到该入口。
- `transmitLocalUdpMessage()`先读固定目标和聚合attempt进度，再构建`preparedPeerPackets`/`preparedPeerFragmentPackets`；随后才进入`transmitLocalUdpMessageInternal()`处理目标路由和最终发送门禁。
- 生产TrackingService Blob：`b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03`；LanChatRetryPolicy Blob：`9b54f461d10ec26678ba4a9c3d1da4b06d501f85`；LanChatStore Blob：`fcb366a55374fc49aa1c0e22c6ea209f84da3c68`。
- 资格检查不能只判断Peer对象是否存在；必须核实可用Route/Endpoint、目标预算和retry due，并确保与后续dispatch最终校验之间有明确的过期处理。
- 保留事务性markAttempt、ACK/RouteBinding/Socket/Listener Lease/generation和Path A→Path B真实处理链。第一轮不改调度策略、分片缓存和FileLogger。

### 21.4 状态

- ZL-04：BRANCH_AND_TEST_AUDIT_COMPLETE / CANDIDATE_CREATED。
- 候选：`test/zl04-target-admission-20261223`，基线`6d48010604b84ab0e2e235f703e82c1efdaed69c`。
- IMPLEMENTATION_NOT_STARTED / CI_NOT_RUN / DEVICE_NOT_VERIFIED。
- 下一步：在候选分支实施目标级准入，并添加短/长消息混合目标的构建计数测试；不得在生产分支直接改runtime。


## 22. ZL-05A候选实现进度（2026-12-23）

### 22.1 候选与改动

- 候选分支`test/zl04-target-admission-20261223`，基线`6d48010604b84ab0e2e235f703e82c1efdaed69c`，当前HEAD`e010408bc593648c1540f58d123cb456a955cd1e`。
- 仅改动`LanChatRetryPolicy.java`、`LanChatStore.java`、`LanChatRetryPolicyTest.java`、`LanChatStorePersistenceTest.java`。
- Target快照补充SQLite已有的`last_attempt_endpoint`和`last_attempt_at`；新增纯advisory准入策略复用既有重试延迟。未修改数据库schema/版本。
- 新增纯策略测试与Robolectric持久化快照测试；源码已回读确认新增字段、查询和断言存在，但未执行测试。

### 22.2 当前边界

- `isTargetBuildEligible()`目前尚未被TrackingService调用；因此本次提交只是构建准入所需的元数据/策略基础，不是有效运行时性能修复。
- 仍需在ZL-05B统一解析RouteBinding和单监听器缓存回退路径；不可仅凭Peer存在或SQLite endpoint推断可发送。
- ACK观察集合、实际可发送集合和packet map必须一致；不得因未到重试时间而错误等待ACK或改变发现/challenge行为。
- 最终事务性`markAttempt()`、Socket/Listener Lease/generation检查、ACK持久化、真实Path A失败→Path B链均保持权威。

### 22.3 状态

- ZL-05A_CODE_ADDED / NOT_INTEGRATED / TESTS_NOT_RUN / CI_NOT_RUN / DEVICE_NOT_VERIFIED。
- 当前候选4 commits、4文件变更；无PR、未合并。生产runtime未修改。
- Build APK workflow的push过滤不包含该候选分支；Actions查询没有该分支run。workflow_dispatch未执行，故不得声称CI或新增测试通过。
- 下一步ZL-05B：统一路由准入快照、接入短/长消息预构建过滤、增加混合可达性构建计数和恢复测试；保持最终发送门禁和Path A→Path B真实链。


## 23. ZL-05B：路由准入与 ACK 集合审计（2026-12-23）

- 候选：`test/zl04-target-admission-20261223`；ZL-05A 仍仅为元数据/策略基础，不代表实际构建已被抑制。
- 发现：固定目标数据包/分片在真实路由解析前构建；实际路由规则包括 AdaptiveRouteSelector + 当前 RouteBinding 校验，以及严格单监听器条件下的 CachedRoutePolicy + 持久化已验证路由校验。
- 修复约束：先按相同路由规则生成只读候选路由快照，再按当前端点、ACK 状态、尝试预算和 retry backoff 做预编码准入；内部真实发送阶段必须重解析/重验证。ACK 等待集合只包含实际具备预编码数据且将进入发送的目标，不能把无包目标加入 latch。
- 继续保留固定目标 directed challenge；空目标初始 discovery broadcast 不受固定目标过滤影响；路由恢复事件必须能触发后续重新准入。
- 新发现：`LanP2pProtocol.encode()` 的超限与其他 `IllegalArgumentException` 尚无专用类型区分；当前捕获任意 `Exception` 后回退分片不安全。需专用 DatagramTooLarge 异常，只有超限才允许分片回退。
- 状态：`ZL-05B_AUDIT_COMPLETE / IMPLEMENTATION_PENDING`。本批无候选代码改动、无测试/CI/设备验证；生产运行时代码未改。


## 24. ZL-05B-1：专用超限异常与分片回退收窄

候选 `test/zl04-target-admission-20261223` HEAD `674b440ead1cac4929d23a901d891a34a9ecedd0`：
- `LanP2pProtocol.encode()` 仅在有效编码字节超过 1200 bytes 时抛出 `DatagramTooLargeException`。
- `TrackingService` 广播与定向预编码仅对该异常回退分片；其他校验/协议异常不再触发分片构建。
- 新增 `LanP2pProtocolDatagramLimitTest`：有效超限与无效协议类型两项测试。
- 当前仅为候选代码；测试未运行、CI 未运行、APK/设备未验证；生产运行时代码未改。
- 后续仍需完成与真实路由规则一致的只读路由快照、预编码目标过滤和 ACK 等待集合校准。状态：`ZL-05B_IN_PROGRESS`。


## 25. ZL-05B-2：固定目标路由资格解析抽取

候选分支 `test/zl04-target-admission-20261223` HEAD `b4c8693b670550f1d9741f5746975a8b64f6ebc2`：
- 将原 `transmitLocalUdpMessageInternal()` 内联路由资格解析抽取为 `resolveLanChatTargetRoutes()`。
- 返回 `LanChatTargetRouteSnapshot`，对端点/绑定/verified-route 集合做防修改包装。
- 原样保留 live RouteBinding 选择和 `isCurrentBinding()`；缓存 SQLite endpoint 仍严格要求单 unicast listener、当前 Lease/socket/generation、路径一致、持久化验证路由新鲜及同子网策略。
- 真实发送边界的 RouteBinding/Lease/generation 最终校验不变。
- 限制：快照调用点仍晚于预编码；本批不代表昂贵构建已按路由过滤，不代表 ACK 集合已调整。底层现有测试覆盖选择器/缓存策略/注册表生命周期，但无新服务级集成测试。未运行测试/CI/设备验证。
- 状态：`ZL-05B-2_ROUTE_RESOLUTION_EXTRACTED / NOT_YET_PREBUILD_ADMISSION`。


## 26. ZL-05B-3：构建前目标准入接入

候选 `test/zl04-target-admission-20261223` HEAD `75b0490fdfe7eb7f11b09633945a3183442f24b9`：
- 路由快照解析前移到短消息包/长消息分片预构建之前。
- 固定目标逐一执行当前 ACK 复核、真实路由候选复核、重试预算/endpoint/backoff 准入；未通过者不构建数据包/分片。
- 仅把实际准入并已构建的目标放入传递给发送阶段的 RouteSnapshot；ACK 等待集合仍从最终可发送 endpoint 集合生成。
- 空目标首次发现广播与固定目标 directed challenge/discovery 保持原路径；发送事务 `markAttempt()` 和发送边界 RouteBinding/Lease/generation 校验保持。
- ACK 快照后竞态：构建前再查一次 ACK，发送事务仍最终裁决。
- 新增混合目标策略测试，模拟 1 个路由有效且重试到期目标 + 无路由/退避/ACK/预算耗尽 4 类排除项，期望 build admission count=1。
- 测试未执行；Actions push 查询 0 runs，build.yml push 分支白名单不含该候选分支；无 APK/设备验证。
- 状态：`ZL-05B-3_PREBUILD_ADMISSION_IMPLEMENTED / TESTS_AND_CI_PENDING`。生产运行时代码未改。


## 27. ZL-05B-3：最终候选 CI 验证

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`d2f0c7924493f1306ca6313643a417cacd714385`。Actions Run `51209718083` 终态 `success`，8/8 jobs 成功：
- Python `validate-python`：613 tests，1 skipped，其余通过。
- Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 均通过。
- Android `testDebugUnitTest assembleDebug` 成功。
- Android slim release `assembleRelease -PincludeDiagnostics=false` 成功。
- Artifact `app-diagnostic-and-slim-apks` ID `17612231150`，ZIP 831,096 bytes。

中间测试失败已处理：更新 Python 静态契约测试以匹配抽取后的 route snapshot helper；给 `LanP2pProtocolDatagramLimitTest` 加 `RobolectricTestRunner`，避免 Android `org.json` stub 导致测试假失败。最终 CI 通过。候选分支单独增加 push branch filter；生产 workflow 未改。未安装 APK/未做设备验证。生产运行时代码未改、未合并。

状态：`CI_GREEN / DEVICE_VALIDATION_PENDING`。


## 28. ZL-05B-4：构建准入诊断语义与阶段计时

候选分支 `test/zl04-target-admission-20261223` HEAD `42f225b0d2ab364dd2054bb9edeb8951bb4c4188`：
- 增加预锁路由准入计时 `preLockRouteAdmissionMs`。
- 诊断计数拆分为路由候选、构建准入/ACK 等待、已验证路径路由；将 `reachablePeerCount` 统一改名为 `buildAdmittedPeerCount`，包括 ACK grace completion 逻辑，避免把退避拦截目标标成不可达。
- 日志差额明确为“未纳入本轮ACK等待”，诊断字段不影响准入和最终发送门禁。
- 更新 Python 静态契约测试，旧断言不再要求历史误导性命名。
- Actions Run `51212108282`：非 Android 作业全部成功；Android build 首次尝试因 Maven Central HTTP 429 依赖限流失败，已重跑失败 job，仍在运行。尚无最终 Android build/artifact 证据。
- 本批未新增服务级混合目标/短长消息构建计数测试；Path A→Path B 保留真实异常调用备用路径函数，但实际备用 UDP 端到端证据仍不足。无设备验证。
- 生产运行时代码未改、未合并。
- 状态：`DIAGNOSTICS_UPDATED / NON_ANDROID_CI_GREEN / ANDROID_BUILD_RETRY_PENDING / DEVICE_VALIDATION_PENDING`。


## 29. ZL-05B-4：最终候选 CI 验证

候选 HEAD `42f225b0d2ab364dd2054bb9edeb8951bb4c4188`。Actions Run `51212108282` 终态 `success`，8/8 jobs 成功：
- Python：613 tests，1 skipped，其余通过。
- Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 均成功。
- Android `testDebugUnitTest assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false` 成功；artifact `app-diagnostic-and-slim-apks`，ID `17612087315`，ZIP 831,532 bytes，SHA-256 `bbdd423ad15ee160b89a76a7d00e809aa9946c902f70a0ceb56c9eccc36b0842`。
- 首轮 Android build 遇 Maven Central HTTP 429，单独重跑失败 job 后成功；未改依赖/构建配置来绕过限流。
- 无 APK 安装/设备验证；服务级混合目标、短长消息实际构建计数和 Path A→Path B 备用 UDP 端到端测试仍待补齐。
- 生产运行时代码未改、未合并。
- 状态：`CI_GREEN / DEVICE_VALIDATION_PENDING`。


## 30. ZL-05B-5：可执行目标准入 seam 与真实 UDP fallback 组件测试

候选分支 `test/zl04-target-admission-20261223` HEAD `98fb6d595758fe5945945db430aa287cdf2ee47c`。
- 新增 `LanChatTargetBuildAdmission`，真实服务调用此 seam；cheap route/ACK/retry gates 全通过后才执行 per-target packet/fragment builder。builder 成功后才进入 admitted peer set。
- 服务以 admitted IDs 构建过滤 RouteSnapshot；ACK latch 仅从过滤后的 dispatch endpoints 建立；最终 `markAttempt()`、RouteBinding、Lease/socket generation 门禁不变。
- 新增 `LanChatTargetBuildAdmissionTest`：混合目标、短消息 builder 次数、113,186 字节长消息实际 fragment split、route restoration、builder failure 不进入 ACK set。
- 新增 Path A socket 关闭→Path B verified route selection→versioned lease/context→真实 loopback UDP datagram 测试；Python static contract 检查 TrackingService primary catch→`tryLanChatFallbackDispatch()`→target dispatcher 发送链。
- 证据边界：Path A→B 已做组件级真实 UDP/Lease 测试，但未直接实例化 TrackingService 私有 fallback orchestration；此处仍非完整服务级注入。设备/混合网络未测。
- Actions Run `51215783726`：8/8 成功；Python 616 tests / 1 skipped；Windows socket binding、双平台 simulator、双平台 Rescue2 reference model、Android unit tests/Debug/Release 均成功。
- Artifact `17614145993`，834,069 bytes，SHA-256 `f96c5fe9107d541770831ad2680aa468b96cbcf4b4abc87ce0276b0dd774068a`。
- 中间失败：Python 静态断言修正；Java test class brace/import 修正；Robolectric runner 修正。最终 Run 覆盖最后提交并全绿。
- 生产运行时代码未修改、未合并、APK 未安装。
- 状态：`CI_GREEN / COMPONENT_FALLBACK_UDP_VERIFIED / TRACKINGSERVICE_ORCHESTRATOR_E2E_PENDING / DEVICE_VALIDATION_PENDING`。


## 31. ZL-05B-6：TrackingService Path A→Path B 服务级故障注入

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD `a7996a11c6a2f8e2f78a3da86cad4e68f5eeb348`。
- Robolectric 创建真实 `TrackingService` 对象，使用 Service-owned store/registry/runtime/lifecycle 注册 Path A、Path B 两组独立 Generation/Owner/Socket/Listener Lease 和 authenticated Peer Route。
- 在关闭 Path A 前捕获真实 DispatchContext + RouteBinding；关闭后通过生产 `dispatchLanChatTargetPacket()` 触发真实 socket send failure，再进入生产 `handleLanChatPrimaryDispatchFailure()` → `tryLanChatFallbackDispatch()`。
- Path B 必须通过当前 RouteBinding、Listener Lease、Resource Owner、DispatchContext 最终门禁；SQLite attemptCount 从 1 到 2，lastAttemptEndpoint 为 `192.168.51.12:8887`；生产 path sender 实际发送 UDP，receiver 收到 payload。
- 断言 Path A 仍 closed、Path B lease 仍 current、传输发送未被误判为最终 authenticated `chat.ack`。
- 测试夹具修正：不重复调用 `registry.registerListener()`（Runtime.register 已原子发布 Registry Listener）；primary binding 在 Path A 关闭前捕获。最终诊断 runtime/registry listener 数均为 2，Path B lease/socket/owner/routeBinding 均有效，fallbackCount=1。
- Actions Run `51227833459` / #4191：终态 success，8/8 jobs 成功。Python 616 tests / 1 skipped；Windows socket binding、双平台 simulator、双平台 Rescue2 reference model、Android unit tests/Debug/Release 全通过。
- Artifact `17617349662`，833,842 bytes，SHA-256 `40f3c6404e89bdca74827ea6b7ec7f98618b45082702c5cc5dde12e095a0cc53`。
- 边界：服务级 failure handler/helper 与真实 Path B UDP 已验证；测试显式调用 failure handler，不等于从完整 `transmitLocalUdpMessage()` 入口驱动全部消息生命周期。实机/混合网络验证未做。
- 生产运行时代码未改、未合并、APK 未安装。
- 状态：`SERVICE_LEVEL_PATH_A_TO_B_UDP_VERIFIED / CI_GREEN / FULL_PIPELINE_AND_DEVICE_VALIDATION_PENDING`。


## 32. ZL-05B-7：持久化消息发送入口自动 Path A→Path B 回退集成验证

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD `0d309b4ad1a3f8d9605e8097336f4c9c5d0a5312`。
- 测试先通过 TrackingService 自有 Store 持久化固定收件人 Outbox 记录；不预先调用 `markAttempt()`，再进入双参数 `sendLocalUdpMessage(message,messageId)` / `transmitLocalUdpMessage()` 生产发送链。
- Path A socket 保持 bound/open、lease/generation/owner 有效，仅真实 `send()` 抛出 SocketException；不直接调用 primary dispatch、failure handler 或 fallback helper。
- 生产发送 catch 自动进入 `handleLanChatPrimaryDispatchFailure()` → `tryLanChatFallbackDispatch()`；Path B 经当前 RouteBinding/Lease/Owner 门禁并实际发 UDP，receiver 收到 `chat.message` 与 message_id。
- SQLite attemptCount=2；lastAttemptEndpoint=`192.168.51.12:8887`；Path A 仍 bound/open；Path B lease current；UDP send 不等于最终 authenticated `chat.ack`。
- 边界：覆盖已持久化 Outbox 消息的双参数服务发送 overload 到 Path B UDP；不覆盖单参数 UI 入口的异步持久化 executor/message_id 生成，也不模拟 authenticated ACK 或真实设备网络。不能称为 UI→ACK 全链路 E2E。
- Run `51230977364` / #4195：终态 success，8/8 jobs 成功。Python 616/1 skipped；Windows socket binding 14/1 skipped；Windows/Ubuntu simulator 各 57；Windows/Ubuntu Rescue2 model 各 15；Android unit tests、Debug、slim Release 均成功。
- Artifact `17619329245`，834,008 bytes，ZIP SHA-256 `63177c778b6ad0218e5a8a337b707312464a3796ff5bfac6b55111d83b0002ca`。
- 中间 build 的两次失败均由测试误用非公开 Network 构造器造成；最终改用 Robolectric 反射构造 synthetic Network，最终 Run 覆盖修复。没有放宽生产门禁/跳过测试。
- 生产运行时代码未修改、未合并、APK 未安装；设备/混合网络/真实 ACK 验证待做。
- 状态：`PERSISTED_SEND_PATH_A_TO_B_AUTOMATIC_FALLBACK_VERIFIED / CI_GREEN / DEVICE_AND_ACK_VALIDATION_PENDING`。


## 33. ZL-05B-8：单参数 UI 入口与低成本消息准入验证

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD `75f22563663ec94242a896d028484f9cf8caa68f`。
- 修复点：原单参数 `sendLocalUdpMessage(String)` 在 Outbox 前调用完整 `buildAuthenticatedLanChatFragmentPackets()`，短/长消息均提前 split、SHA-256、Base64、Fragment 和认证 JSON/HMAC；结果丢弃后真实发送再次构建。
- 新增 `LanP2pFragments.validateMessageBody()`，不分配 byte[]/Fragment/Base64/摘要/packet，只按 Unicode scalar 规则计数 UTF-8 字节并验证非空、256 KiB 与分片数量边界；`split()` 复用 validator。协议分片格式不变，peer ID 128-byte 预算仍由协议层校验。
- 单参数 UI 入口 Robolectric 集成测试：调用真实 overload，自动生成 message_id，先经持久化 executor 和 `enqueueWithRecipientSnapshot()` 原子入 Outbox，再进 immediate executor/真实发送链；Path A 在真实 send() 点失败，生产逻辑自动切到 Path B，loopback 收到 `chat.message`；attemptCount=2、lastAttemptEndpoint=`192.168.51.12:8887`，Path A bound/open，消息仍未 ACK。
- 超过 256 KiB 的输入在 Outbox admission 前拒绝，不增加 Outbox 行。
- 单元测试覆盖 UTF-8 1/2/3/4-byte、300-byte、256 KiB、超限、空/null、孤立 surrogate；新增最大合法 peer ID + 400-byte Base64 fragment 的 UDP 1200-byte 上限测试；Python source contract 约束 UI 入队前不得调用 packet/fragment builder，并保留 peer ID 预算契约。
- 资源结论限于源码行为：删除了入队前被丢弃的完整分片物化；没有 CPU/电量/墙钟基准，不声称量化资源节省。
- Run `51235295678` / #4207：终态 success，8/8 jobs 成功。Python 616/1 skipped；Windows socket binding 14/1 skipped；Windows/Ubuntu simulator 各 57；Windows/Ubuntu Rescue2 model 各 15；Android unit tests、Debug APK、slim Release APK 全成功。
- Artifact `17622730114`，833,975 bytes，ZIP SHA-256 `e31e072b9d6e32f1b07536fcaddb79fc168a45fb1269c911a60e0e0499e3fe2e`。
- Run #4205 的 Android build 被 path filter 跳过（该次 push 仅改 Python test）；因此不计为 Android build evidence。最终 #4207 包含 app 测试文件变更，Android detector=true，实际构建通过。
- 仍待：authenticated `chat.ack` 真正回包/持久化闭环、迟到/重复 ACK 与路径撤销竞态、APK 安装及 ZTE/Note8/Redmi 4X/STA+AP/VPN/漫游设备验证。
- 生产分支运行时代码未改、候选未合并、APK 未安装。
- 状态：`UI_SINGLE_ARGUMENT_DURABLE_SEND_PATH_A_TO_B_VERIFIED / CI_GREEN / AUTHENTICATED_ACK_AND_DEVICE_VALIDATION_PENDING`。


## 34. ZL-05B-9：真实 UDP authenticated ACK 入站闭环

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD `bcc27f1cf4ac391b7620035ebc41b0573dde097d`。
- 本批相对 ZL-05B-8 仅新增 `app/src/test/java/com/example/devicefinder/TrackingServiceAuthenticatedAckUdpIntegrationTest.java`（232 行）；候选生产 runtime 未改。
- 真实 UDP DatagramSocket 发出带 HMAC 的 v2 `chat.ack`，接收端真实 socket receive 后进入生产 `handleSecondaryLanRealtimePacket()` / authenticated decode / ACK ingress receipt / ACK worker / `LanChatStore.acknowledge()`，最终 SQLite target acked 且 Outbox all-targets-acked/delivered。
- 覆盖有效 ACK、重复 ACK 异步处理后状态不回退、认证但未准入的 peer ID、同 peer 从未验证来源端口 8889、Lease 撤销后才到达的 ACK。既有 receipt tests 覆盖 ACK 已在有效 Lease 下捕获后才撤销：只允许精确 message-scoped durable mutation，不恢复 route/dispatch 权限；path-write gate 先撤销则捕获失败。
- 测试边界：socket receive 是真实 UDP；随后调用生产 package-private realtime packet seam，不是生产 listener thread 的完整 receive-loop E2E。ACK 由测试端同一协议编码器生成，不等于双设备或 Rescue2 实机互操作，也未与 Path A→B 发送测试组成一次端到端会话。
- Run `51237602222` / #4211：终态 success，8/8 jobs 全部成功。Python 616/1 skipped；Windows socket binding 14/1 skipped；双平台 simulator 各 57；双平台 Rescue2 model 各 15；Android unit tests、Debug、slim Release 全通过。
- Artifact `17622502309`，834,088 bytes，ZIP SHA-256 `b3296790c3594a8e39d1fde85ced62bb0e9f7589a58ab5bddfa840f778c8467e`。
- 过程：Run #4209 的 wrong-source-endpoint 夹具断言误固定 8887，实际数据报源端口为 8889，失败发生在生产 handler 前；修正端口断言后 #4210 全绿；重复 ACK 异步状态断言加强后的最终 #4211 全绿。未放宽生产门禁/跳过测试。
- 未安装 APK；未完成 ZTE/Note8/Redmi 4X、Android↔Android/Rescue2、STA+AP/VPN/漫游实机验证；未合并候选。
- 状态：`AUTHENTICATED_UDP_ACK_TO_DURABLE_OUTBOX_VERIFIED / CI_GREEN / TWO_DEVICE_AND_DEVICE_VALIDATION_PENDING`。



## 35. ZL-05B-10/11：真实 UDP 消息—ACK 回环与生产主 Listener receive-loop / Lease 撤销验证（2026-12-23）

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



## 36. ZL-05B-12：空闲 Listener 阻塞接收与双 TrackingService 双向持久化会话（2026-12-23）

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


## 37. 修复验收、测试证据分级与分支生命周期标准（2026-12-23）

已按用户批准建立三份 v1.0 治理标准：
1. `docs/ISSUE_REPAIR_ACCEPTANCE_STANDARD.md`：所有问题修复按统一流程记录根因、原则符合性、测试设计/结果、最终 CI、回归、代码/资源成本、残余风险和文档复核。
2. `docs/TEST_EVIDENCE_LEVELS.md`：统一 E0–E6 测试证据等级，严格区分同进程真实 I/O、独立进程和实体设备。
3. `docs/BRANCH_LIFECYCLE_STANDARD.md`：默认复用候选分支，不采用一问题一分支；按工作流管理候选，保留批次独立 commit 和证据，明确替代/关闭/合并规则。

**当前应用：**`test/zl04-target-admission-20261223` 继续作为当前 ZL-04/ZL-05B 候选工作流；已有批次不拆分。生产分支仅 docs-only 更新，候选未合并，APK 未安装。新建独立候选前必须先盘点现有分支并记录隔离理由。


## 38. 经验资产与缺陷预防持续改进标准（2026-12-23）

新增 `docs/EXPERIENCE_LEARNING_PREVENTION_STANDARD.md` v1.0。后续 P0/P1、真机逃逸和每批修复必须开展学习复盘：沉淀缺陷模式、设计不变量、审计规则、测试模式、回归夹具、现场兼容知识和失败方案；分析为何此前未发现，并把可靠检查前移到设计、编码、提交、CI/模拟器和真机前置门禁。真机发现必须回流到自动化回归或设备/网络矩阵。定期复核资产有效性和门禁成本，防止知识重复、过时和流程膨胀。

本标准与 §37 的修复验收、证据分级、分支治理标准配套执行。目标是持续降低缺陷逃逸阶段和同类复发率，不以增加文档数量作为改进成果。


## 22. WS-ASSETS 长期工程资产治理工作线（A1–A3，2026-12-23）

### 22.1 目标与范围

WS-ASSETS 从原来的冷启动/对话校准资产链维护，扩展为覆盖整个工程生命周期的资产治理工作线。目标是让重要工程经验有来源、有责任人、有适用边界、有验证证据、有维护周期，并能转化为后续项目/批次的前置预防能力。

**范围内：**
1. 项目专属资产与通用工程资产的分类、登记、关系维护和权限边界。
2. 缺陷/险情/审计漏检/测试失败/真机逃逸的学习复盘与知识提炼。
3. 设计规则、审计规则、测试模式、回归夹具、现场兼容知识、失败方案和工程门禁维护。
4. 项目内复用、跨项目映射采用、独立验证、拒绝采用及其证据追踪。
5. 资产质量复审、重复合并、过期检查、替代/退役和历史引用处理。
6. 资产产出、缺陷预防效果、复发率、门禁成本和维护负担的趋势评价。
7. 与冷启动、持续校准、handoff、决策记录和权威文档一致性机制联动。

**范围外：**本工作线本身不授权修改生产 runtime、测试/CI、协议/schema/build/deployment，不授权合并候选、安装 APK、部署/重启服务或执行真机测试。相关技术工作须遵守对应工作线及独立授权。

### 22.2 A1–A3 批次状态

| 批次 | 交付 | 状态与边界 |
|---|---|---|
| A1 | 完善资产登记册：治理标准目录、通用/项目专属边界、经验迁移成熟度、历史归档/正式知识/标准/证据分层 | COMPLETE；commit `b9f91cc78dd3db7d14b105f8fddbcac7b2f8938f`；仅登记册文档 |
| A2 | 建立五类结构化知识索引并收录有证据案例 | COMPLETE；登记册 §20；五个索引已建立；不把 E2/E3 证据冒充现场/跨项目验证 |
| A3 | 将 WS-ASSETS 扩展为完整长期资产治理工作线；建立资产生命周期、责任、复审、跨项目跟踪和效果评价机制 | COMPLETE（治理设计与权威登记完成）；实际运行效果仍待后续批次数据验证 |

### 22.3 资产生命周期与状态控制

资产状态应按类别采用适当状态机，不强制所有资产共用同一状态字段：

- **知识/经验条目：** PROPOSED → PROJECT_VALIDATED / CONFIRMED → GENERALIZED（候选通用规则）→ ADOPTED_OTHER_PROJECT → INDEPENDENTLY_VALIDATED；失效时转 DEPRECATED 或 SUPERSEDED。
- **规范/标准：** DRAFT → REVIEWED → ACTIVE → UNDER_REVIEW → SUPERSEDED / RETIRED。
- **工具/夹具/门禁：** PROPOSED → PILOT → ACTIVE → NEEDS_MAINTENANCE → REPLACED / RETIRED。
- **项目事实与原始证据：** 保持不可被新结论覆盖的历史记录；如被更高质量证据修正，追加新记录并标注 supersedes/contradicts 关系，不静默改写历史。

每项资产至少维护：Stable ID、名称/类别、主路径、owner（可为工作线/角色，不要求个人姓名）、状态、来源项目/版本、适用范围、排除范围、证据锚点、关联规则/测试/门禁、创建日期、最后复核日期、下次复核日期或触发器、替代项/重复项关系、跨项目成熟度和未决风险。

资产状态与验证成熟度分开维护。ACTIVE 只表示在本项目当前可用；不自动表示内容已被独立验证。CONFIRMED 只代表来源项目范围内证据充分；不等于 GENERALIZED 或 INDEPENDENTLY_VALIDATED。

### 22.4 责任、复审节奏与触发器

- **资产 owner：** 每条资产必须指定责任工作线或维护角色；专题 owner 对内容正确性负责，WS-ASSETS 负责目录、生命周期和跨资产一致性。
- **新增触发：** P0/P1 问题、真机逃逸、重要审计漏检、关键 CI 失败、修复完成批次、架构/协议/状态机重大变更。
- **常规复审：** P0/P1 资产在每个相关修复批次结束时复核；其他 ACTIVE 资产至少每季度或对应里程碑复核一次。高变动资产按更短周期或事件触发。
- **即时复审：** 来源代码/测试/标准变更、证据失效、同类缺陷复发、适用环境变化、目标项目拒绝采用、发现更强反例时，不等待周期复审。
- **责任缺失：** 未指定 owner、无来源证据或无适用边界的条目不得升级为 CONFIRMED/ACTIVE 的正式知识结论；应标为待补全。

### 22.5 去重、替代、退役与可追溯性

1. 新条目创建前先按 Stable ID、根因机制、触发条件和适用范围检索现有知识，优先扩展已有条目，不按每次复现重复建条目。
2. 同一根因的不同实例保留为同一模式下的 occurrence/evidence；只有根因、机制或适用边界实质不同才拆分。
3. 合并重复条目时保留旧 ID 的 redirect/merged-into 记录、原始来源和历史引用；不得删除已被引用的 ID。
4. 规则被新版本取代时标记 SUPERSEDED，写明替代资产、变更原因、生效边界和迁移要求；已不适用且无替代项时标记 DEPRECATED/RETIRED 并说明原因。
5. 证据被撤回、测试失效或来源实现变化时，降级为 NEEDS_REVIEW/PROPOSED，不能继续沿用旧 CONFIRMED 标签。
6. 登记册只做目录和关系索引；规则正文、专题证据和原始日志各自保持唯一主记录，避免多处复制同一事实。

### 22.6 跨项目采用与独立验证闭环

每个候选通用资产按以下步骤处理：
1. 抽象机制，剥离来源项目专属路径、技术栈、分支名和运行事实。
2. 记录适用前提、反例、限制、风险和目标项目需要重新映射的角色。
3. 选择明确的目标项目，识别其权威状态入口、权限/审批、测试环境、质量门禁和责任 owner。
4. 记录目标项目是否采用、部分采用、修改后采用或拒绝采用；拒绝同样是有效反馈。
5. 采用后先标记 ADOPTED_OTHER_PROJECT；只有目标项目中有独立测试/演练/运行证据，并记录失败与修订后，才可标记 INDEPENDENTLY_VALIDATED。
6. 目标项目验证失败时回到 GENERALIZED/UNDER_REVIEW，修订适用边界；不得为维持“通用成功”而隐藏失败。

截至本批，没有新增其他项目的采用或独立验证证据；相关知识仍按登记册 §17 标注，不宣称跨项目效果已证实。

### 22.7 效果评价与指标口径

采用分层指标，不合成一个掩盖风险的总分。建立记录口径，初始基线均为 **NOT_MEASURED**，不得凭文档数量或主观判断宣称质量已改善。

| 指标 | 口径 | 解释限制 |
|---|---|---|
| 同类缺陷复发率 | 已有 CONFIRMED 模式中再次出现同机制问题的数量 / 同期确认缺陷数；同时报告绝对数量和观察窗口 | 需按模块/风险/版本分层；样本不足标记 N/A |
| 缺陷发现阶段分布 | 设计、编码、提交、CI、仿真、真机、发布各阶段首次可靠发现数量 | 不把无法模拟的 RF/OEM 问题当成自动化漏检 |
| 回归保护覆盖 | 有可重复回归测试/门禁的已确认缺陷数 / 适用的已确认缺陷数 | 记录旧缺陷版本红灯证据；仅有测试名称不算覆盖 |
| 前移发现比例 | 在真机前被可靠发现的问题数 / 可前移问题数 | 需明确“可前移”分类和分母，不用该指标压制真机专属验证 |
| 跨项目采用/独立验证 | 分别统计 ADOPTED_OTHER_PROJECT 与 INDEPENDENTLY_VALIDATED 的资产数及项目证据 | 采用不等于独立验证；同项目多分支不算跨项目 |
| 资产健康度 | 到期未复审、证据失效、重复条目、无 owner 条目数量 | 需给出资产总量和风险等级，避免只报百分比 |
| 门禁成本 | 运行耗时、维护工时、误报率、CI资源消耗和新增后台资源 | 必须与发现收益一起看；不能用高成本低价值检查堆积流程 |
| 修复闭环完整度 | 满足修复验收、学习复盘、文档回写和最终证据要求的适用批次数 / 适用批次数 | 不以文档齐全替代技术正确性 |

每季度或重要里程碑复核趋势；没有可靠分母、样本不足或测量成本过高时明确标记 NOT_MEASURED/N/A，并提出最小可行采集方案。

### 22.8 本工作线当前状态与下一步

- **当前状态：** A1、A2、A3 的治理设计和目录建设已完成；五类知识索引已存在；本项目经验条目有来源项目证据和边界说明。
- **尚未证明：** 跨项目采用/独立验证、指标基线与趋势、资产复审制度长期运行效果、缺陷复发率下降或真机前发现率提升。
- **下一项唯一主任务：** 在后续每个适用 P0/P1 修复批次中实际执行“修复验收 + 学习复盘 + 知识条目更新 + 门禁回归”，并在下一次里程碑复审时首次汇总可核验的资产健康度和效果指标；不为填指标而虚构数据或启动无价值测量。
- **关闭条件：** WS-ASSETS 作为持续性治理工作线不以一次文档批次关闭；A1–A3 建设批次可关闭，但工作线保持 ACTIVE，按触发器和季度节奏持续维护。
- **授权边界：** 本次仅更新治理文档；没有 runtime/tests/workflow/schema/build/deployment 变更，没有创建分支、合并候选、APK 安装、Armbian 操作或真机测试。docs-only 不代表运行时 CI 通过。


## 39. ZL-05B-12 修复验收与经验复盘（2026-12-23）

评价卡：`docs/repair-reviews/ZL-05B-12_ACCEPTANCE_REVIEW.md`；候选分支 `test/zl04-target-admission-20261223`；tested SHA `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；CI #4228（`51243691554`），8/8 success。

**验收状态：**
- `ROOT_CAUSE_CONFIRMED`：PASS。
- `CODE_FIX_VERIFIED`：PASS。
- `CI_GREEN`：PASS。
- `DOCUMENTED_AND_REVIEWED`：PASS。
- 独立 OS 进程/实体设备阶段：`INSUFFICIENT_EVIDENCE`，继续 pending。

**回归测试复核：**`idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart` 的 `SO_TIMEOUT == 0` 断言能使旧 3000ms timeout 代码失败；这是源码对照结论，不是旧 SHA 实际执行测试。350ms 空闲观察本身不足以等待旧 timeout 到期。双 Service 会话维持 E3，只有一端使用生产主 Listener，另一端使用测试 ingress socket 接生产认证处理链。

**经验回流：**此前审计缺少“空闲周期唤醒”独立审计项。后续审计必须检查 `setSoTimeout`、`SocketTimeoutException`、timeout/continue、timer/扫描，并追踪是否存在可替代的生命周期事件唤醒。复用 `DR-DF-001`、`FP-DF-001`、`TP-DF-001`，不重复创建同义资产。

**未关闭项：**Android↔Android 多设备真实网络矩阵、两个独立 OS 进程/设备同时运行生产 Listener、Android↔Rescue2 实机、长消息/分片物理网络闭环，以及 CPU/调度/能耗实测。候选不合并，APK 未安装。

本批只完成验收与学习复盘，不替代下一项 ZL-03 资源准入/消息构建优化工作；后续按问题台账 §7/§8 的顺序开展，不重做 ZL-05B-12 已覆盖部分。


## 40. ZL-03 资源准入与消息构建成本审计冻结（2026-12-23）

正式审计记录：`docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md`。

- 本次生产权威基线：`feature/lan-p2p-v2-only` HEAD `bf6181227002d7939b2ec3bc038a0cec92a5489c`。旧 §7.4/历史工作线记录的 `07d473...` 和 `6d480...` 仅作为历史基线保留。
- 生产源码已证实：UI 入队前完整 fragment prebuild；固定目标对全部未 ACK peer 先构建后做 route/attempt 最终门禁；ACK-window continuation 每次完整重建全部分片；消息级 Outbox wake 受单个 unattempted target 影响；FileLogger 每条记录单独 open/flush/close 并扫描目录。
- 既有候选 `test/zl04-target-admission-20261223` 已有低成本 validator / 逐目标准入原型，但当前与生产分支 diverged（merge-base `6d480106...`，ahead 96 / behind 114），不作为直接移植或合并对象。其 helper 测试不足以证明真实 TrackingService 的混合目标构建、ACK/预算门禁和调度行为。
- ZL-03 本批状态：`SOURCE_AUDIT_COMPLETE / CANDIDATE_PROTOTYPE_PRESENT_NOT_ACCEPTED / TEST_PLAN_FROZEN`。
- 实现按四批冻结：A 低成本入队校验+逐目标准入；B 逐目标 Outbox 调度；C ACK-window 重复构建/缓存；D FileLogger 独立 I/O。Batch A 不实现缓存、不改 FileLogger、不改协议/schema、不降低或删除日志。
- Batch A 的硬门禁：真实 TrackingService 短/长混合目标反例；无路由、未到期、已 ACK、预算耗尽目标零构建；ACK 与 Path/Lease 竞态由最终事务/RouteBinding/Lease/generation 门禁拦截；网络/Peer/Path 恢复重新准入；Path A 真实失败走生产 Path B UDP；旧实现红灯、新实现绿灯。
- 资源指标以确定性操作计数为主：validator/split/fragment/HMAC/build/markAttempt/UDP、Outbox wake/scan/route lookup、FileLogger open/flush/scan/queue depth。CPU、墙钟、电量分别记录；没有设备证据时标记 NOT_MEASURED。
- 本批只读及文档冻结，无 runtime/tests/workflow/schema/build 变更、无新分支、无新 CI、无 APK/设备动作。

本节取代 §20.5 中“ZL-03 实现尚未开始、尚未进行后续源码审计”的阶段性描述；历史计划与批次记录保留，不删除。


### ZL-03 经验资产回流补充

本批审计经验已登记到结构化知识索引并登记在册：
- FP-DF-002：目标准入前重复构建认证消息包（来源项目内 CONFIRMED，生产修复 pending）。
- DR-DF-003：昂贵工作必须位于资格准入之后，最终门禁仍不可省略（通用化候选）。
- TP-DF-003：真实服务路径的昂贵工作准入计数与旧实现红灯（PROPOSED，尚未执行）。
- RA-DF-002：拒绝用完整认证分片包构建器做入队前输入校验。
- 资产登记：ENGINEERING_ASSET_REGISTRY.md §22。
- 本批没有新增 FIELD_COMPATIBILITY 条目，也没有其他项目采用/独立验证证据。


## 41. ZL-03 Batch A 候选修复完成（2026-12-23）

- 候选分支：`test/zl03-batch-a-20261223`；最终 HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`。
- Batch A 内容：低成本 UI 入队校验 + 最大目标 ID UDP envelope 上界检查 + 逐目标准入；最终 `markAttempt` / RouteBinding / Lease / generation 门禁保留。
- 旧版红灯 #4267：524 Android tests 中 3 个目标服务级测试失败；最终候选 CI #4273：8/8 jobs success。
- E3：同进程真实 UDP Path A→Path B；E2：ACK 在 prebuild 与 attempt reservation 之间到达时最终事务门禁拒绝 dispatch。无独立进程/实体设备证据。
- 本批只在候选分支验证，生产 runtime 未合并/未修改。没有 APK 安装或真机/能耗测试。
- 代码成本：16 files，+1,254/-137。无 DB schema、wire protocol、依赖或新增 idle worker/timer。
- Batch B/C/D 仍 ACTIVE：逐目标 Outbox wake、ACK-window rebuild/cache、FileLogger I/O。WS-ZL-03 不关闭。
- 正式验收：`docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。

## 42. ZL-03 Batch B 候选验证完成（2026-12-23）

- 候选分支：test/zl03-batch-b-20261223；最终 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220；基于 Batch A 候选 bd45f12aa40428142f24af1d430aad684cda1dbb。
- 范围：逐目标 retry deadline、无路由 peer 60 秒低频 fallback、timer cancel/replace/generation ownership、route lookup per-peer coalescing、完整有界 pending 集合。
- 最终 CI #4284 / 51275824332：8/8 jobs success；Python 615（1 skipped）、Windows Socket Binding 14（1 skipped）、三节点模拟器 Windows/Ubuntu 各57、Rescue2 模型 Windows/Ubuntu 各15；Android unit/debug/release build success。
- Artifact：17638971267，838,129 bytes。未安装、未部署。
- 证据：E2 deterministic planner/virtual-time policy + Python source contract + full CI；无 Android Service 真实 timer 可控时钟集成测试、E4/E5、真机、CPU/能耗证据。
- 生产分支未合并 runtime，当前仅追加治理文档。Batch C ACK-window rebuild/cache、Batch D FileLogger I/O 仍 ACTIVE；WS-ZL-03 不关闭。
- 正式验收：docs/repair-reviews/ZL-03_BATCH_B_ACCEPTANCE_REVIEW_20261223.md。

## 43. ZL-03 Batch C ACK-window fragment packet reuse 候选验证完成（2026-12-23）

- 候选：test/zl03-batch-c-20261223；HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434；基于 Batch B 候选 bacdec84dbf61071a044c6dcdbada4ec2dd6d220。
- 修复：ACK-window continuation 复用已有的 target-specific authenticated fragment packet set；cache key messageId×peerId，并校验 sender/recipient/message/body/createdAtMs。
- 有界策略：8 entries、4MiB retained estimate、30min TTL、LRU；无后台清理线程；Service destroy清空；eviction/expiry/restart安全重建。
- 最终 CI #4288 / 51280081514：8/8 success；Python615（1 skipped）、Windows Socket Binding14（1 skipped）、三节点模拟器Win/Ubuntu各57、Rescue2模型Win/Ubuntu各15；Android unit/debug/release build success。
- Artifact 17638734583，842,497 bytes；未安装。
- 代码成本相对 Batch B：5 files，+292/-4；生产Java +143/-2；测试/契约 +149/-2。
- 证据：缓存策略单测、真实TrackingService builder/HMAC decode集成、源码契约、完整CI；无真实ACK ingress到UDP continuation的E3端到端复测、E4/E5、真机、CPU/能耗测量。
- 生产分支仅同步文档，不合并runtime。Batch D FileLogger I/O仍ACTIVE；WS-ZL-03不关闭。
- 正式验收：docs/repair-reviews/ZL-03_BATCH_C_ACCEPTANCE_REVIEW_20261223.md。

## 44. ZL-03 Batch D FileLogger 批量I/O与清理节流候选验证完成（2026-12-23）

- 候选：`test/zl03-batch-d-20261223`；最终HEAD `41af6b6f623171ed8ae487c341f566802aff999b`；生产基线 `bd3ff1653e36e8661e55796d92b4b9e4df7754b5`。
- 修复：单线程writer上的100ms一次性合并调度；FIFO bounded queue；最多64 records/约64KiB estimated retained memory per batch；writer线程UTF-8编码；正常batch一次open/append/flush/close；retention cleanup每进程首次成功batch执行，后续每24h至多一次。
- Queue cap：2048 records或1MiB估算保留内存；过载drop oldest并累计marker；Logcat与50条memory snapshot即时路径不变。
- 保留：5MiB active file、unique archive、day rollover、7-day retention、archive失败保留源文件。
- 最终CI  #4298 / `51289131055`：8/8 success；Python613（1 skipped）、Windows Socket Binding14（1 skipped）、三节点Win/Ubuntu各57、Rescue2 Win/Ubuntu各15、Android unit/debug/slim release success。
- Artifact `17643604350`，833,346 bytes；未安装。
- 成本：4 files，+504/-63；FileLogger +289/-60；FileLogger tests +202/-2；DiagnosticExecutor test stabilization +12/-1；workflow +1。
- 证据：文件系统E2 batch/open/flush/FIFO、队列异步顺序、轮转、retention cadence、完整CI；无设备I/O、CPU/能耗、queue overflow field frequency或E4/E5。
- 生产分支仅同步文档；不合并runtime。ZL-03转入跨批次集成评审。
- 正式验收：`docs/repair-reviews/ZL-03_BATCH_D_ACCEPTANCE_REVIEW_20261223.md`。


## §42 ZL-03 A–D 集成候选状态（2026-12-23）

A–D 已组合为单一集成候选 `integration/zl03-a-d-20261223`，HEAD `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`；从生产 HEAD `14daf4e...` 建立，23 files，+2,340/-250。CI #4299 8/8 jobs success，Android unit/debug/slim release build通过。状态：INTEGRATED_CANDIDATE_CI_ACCEPTED；Draft PR #17 已创建，未合并；非生产部署验收。E4/E5、真实设备I/O、CPU/能耗未测。详见 `docs/repair-reviews/ZL-03_A-D_INTEGRATION_ACCEPTANCE_20261223.md`。


## 45. 2026-12-23 仓库分支收敛与跨工作线依赖登记

全局快照：`docs/REPOSITORY_BRANCH_REGISTER_2026-12-23.md`。查询时生产仓库41个分支、17个PR；本节不替代实时GitHub状态。

### 45.1 工作线关系
- Recovery + INIT-04：隔离整合分支 `test/lan-p2p-recovery-init04-integration-20261217`；PR #12 合入该隔离分支；PR #13 仍 Open/Draft，禁止按整体候选直接合入生产。
- Stage-0：three-service E2E → cross-platform faults；PR #14/#15 Open/Draft。CI与Armbian/systemd Stage-0 Exit分开。
- 诊断：Fragment build observability 与 Rescue2 fragment diagnostics 独立；PR #16 为Rescue2诊断候选，存在build skipped证据边界。
- ZL-03：A→B→C累计，D独立；A–D集成候选 `integration/zl03-a-d-20261223`，PR #17 Open/Draft。
- ZL-04/ZL-05：`test/zl04-target-admission-20261223` 继续承载同一工作线，不因子问题拆分新分支。

### 45.2 必须解决的跨线风险
ZL-03 A–D 集成只证明该工作线内部组合，不证明与 ZL-04/ZL-05 集成。两者有共同祖先和部分相同文件 Blob，但 TrackingService、target admission helper、协议构建等关键实现存在差异。下一项技术工作必须以当前生产 HEAD 为参照，逐项比较：
1. UI 入队校验与昂贵构建准入；
2. route candidate snapshot 与目标资格/重试 deadline；
3. ACK wait set、ACK race 与最终 attempt reservation；
4. fragment packet cache 身份/失效/目标隔离；
5. Path/Lease/generation 最终门禁及真实 Path A→B dispatch；
6. FileLogger 是否与上述运行时改动无依赖冲突。

输出必须包含基线/merge-base、独有提交、文件级差异、关键方法语义矩阵、重复/冲突/缺失项、旧版负向测试和候选集成测试建议。未完成前 PR #17 保持 Draft，PR #13 不整体合并。

### 45.3 分支生命周期
本轮只建立完整快照，不删除、不归档、不重置分支。候选、历史父分支、测试资产、诊断资产、第三方审计分支分别保留；任何归档提议必须先核对唯一提交、PR/CI/Artifact、文档引用和可恢复性。CI 状态必须绑定 tested SHA，不得把 branch HEAD 自动视为已测试 SHA。


## 46. ZL-03 ↔ ZL-04/ZL-05 跨工作线语义审计（2026-12-23）

**审计报告：** docs/repair-reviews/ZL-03_ZL-04_CROSS_WORKSTREAM_AUDIT_20261223.md。

- ZL-03 集成：integration/zl03-a-d-20261223 / 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1；Run #4299 / 51297326082，8/8 jobs success。
- ZL-04/ZL-05：test/zl04-target-admission-20261223 / 14f3dd92d99b4b6301adcab68182b6971db0b6a9；Run #4228 / 51243691554，8/8 jobs success。
- compare merge-base 6d48010604b84ab0e2e235f703e82c1efdaed69c，diverged，ZL-03 ahead 199 / behind 96；两者是并行分叉，不是父子工作线。
- 已完成 TrackingService、target admission、retry deadline、ACK wait set、fragment cache、Path/Lease/generation、FileLogger 和测试差异审计。
- 主要冲突：ZL-04 消息级 scheduler/5秒未尝试路由探测/boolean wake 与 ZL-03 per-target deadline/60秒 per-peer fallback/deadline-generation timer 不可双轨并存；Store pending query cap 50 vs 200；ACK grace route-refresh 条件不同。
- 组合原则：保留 ZL-03 per-target scheduler、deadline ownership、worst-case envelope preflight、fragment cache、FileLogger 批量 I/O；保留 ZL-04 primary failure handler seam 与 ZL-05B Listener/ACK/双 Service lifecycle 变化；带入 ZL-03 service-level mixed-target 和 Path A→B tests。
- 证据限制：CI 各自 8/8 不代表跨线组合或现场验收；缓存没有完整 ACK ingress→continuation→UDP E3；设备 E4/E5、实际 I/O、CPU/能耗未测；#4029 最终 ACK/Outbox 终态仍 pending。
- 状态：CROSS_WORKSTREAM_SOURCE_AUDIT_COMPLETE / INTEGRATION_NOT_ACCEPTED / TEST_PLAN_FROZEN。PR #17 保持 Draft，不整体合并；未修改 runtime、未新建分支、未执行设备操作。
- 若进入实现，优先复用 test/zl04-target-admission-20261223 作为承载，按 B1 scheduler → B2 ACK refresh → B3 cache/protocol preflight → B4 Service mixed-target/Path A→B → B5 FileLogger 分批完成，每批完整 CI。


## 47. ZL-04/ZL-05 B1 Outbox scheduler（2026-12-23）

- 承载分支：`test/zl04-target-admission-20261223`；起点 `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；最终 HEAD `402375538350ebd643d01e9cee5b1c829a902f3c`；ahead 9 / behind 0。
- 变化：9 files，+386/-44；仅候选分支 runtime/test 变化，生产 runtime 未改。
- Run #4308 / `51309884662`：精确最终 SHA，8/8 jobs completed/success；Python 616/1 skipped；Android unit test、Debug、Release build 成功。
- 实施：per-target deadline、single generation timer、60s per-peer route fallback、实际 directed challenge cooldown、global/peer recovery permission 分离、1.5s bounded continuation、pending SQL cap 200。
- 保留 ZL-04 primary dispatch failure handler 与 ZL-05B Listener/ACK/双 Service 生命周期；B2 ACK route-refresh、B3 cache/protocol preflight、B4 mixed-target/Path A→B、B5 FileLogger 仍未做。
- 一次 UDP dual-Service test receive timeout 在同一 SHA 重跑 build job 后通过，列为间歇性 CI 观察项。
- 状态：`B1_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED`；无 PR、无生产同步、无 APK 安装/设备验收。
- 详见 `docs/repair-reviews/ZL04_B1_OUTBOX_SCHEDULER_IMPLEMENTATION_20261223.md`。下一批 B2。


## 48. ZL-04/ZL-05 B2 ACK grace route-refresh（2026-12-23）

- 承载分支：`test/zl04-target-admission-20261223`；B2 起点 `402375538350ebd643d01e9cee5b1c829a902f3c`；最终 HEAD `db111737b6f1aa24dac2eb1502bea6c2aa33bfb3`；ahead 9 / behind 0。
- 变化：5 files，+116/-21；候选 runtime/test 变化，生产 runtime 未改。
- Run #4317 / `51312704341`：精确最终 SHA，8/8 jobs success；Python 616/1 skipped；Windows/Ubuntu 模拟器和 Rescue2 参考模型通过；Android unit、Debug、Release build 成功。
- 决策：route candidate 有但 build admission 为0（backoff）不触发 discovery；无 route candidate、或真实 UDP attempt 后缺 ACK 才触发受限 refresh；durable all-ACK 不刷新；空目标发现仍独立。
- Run #4312 首轮旧契约 3 failures / 2 errors，均为静态测试旧表达式/日志断言失效；已更新测试。其 Android build 被连续 push 的路径检测漏过；Run #4317 已补做最终 SHA 完整 build。
- 状态：`B2_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED`；未创建 PR、未生产同步、未安装 APK/设备验收。
- #4029 最终 ACK/Outbox 终态仍 pending；B1 UDP receive timeout 仍作为 CI 观察项。详见 `docs/repair-reviews/ZL04_B2_ACK_GRACE_ROUTE_REFRESH_20261223.md`。下一批 B3。


## 49. ZL-04/ZL-05 B3 fragment payload cache / protocol preflight（2026-12-23）

- 分支：test/zl04-target-admission-20261223；B3 base db111737b6f1aa24dac2eb1502bea6c2aa33bfb3；final e02b90751a1e1c5ae9196bbed38303411ae51c51；ahead 21 / behind 0。
- 变化：8 files，+383/-18；没有第三方依赖、后台 worker、timer、polling 或扫描。
- 实现：LanP2pFragments.preflightMessageBody 只做 UTF-8 scalar/byte/fragment count 预检；PreparedMessage 生成一次消息级 SHA/Base64 fragments；LanChatFragmentPayloadCache 以 messageId+body 复用，4 entries / 768 KiB / 2min LRU lazy TTL，Service close 时释放；target-specific authenticated JSON/HMAC packet 不缓存。
- 接收端缓存：32 sessions / 2 MiB / 30min TTL；expiry index、惰性清理、级联删除、duplicate/conflict 测试；fragment ACK 与 Inbox-backed final ACK 边界不变。
- Run #4338 / 51315686128：精确最终 SHA，8/8 jobs success；Python 617/1 skipped；Windows/Ubuntu simulator、Rescue2 model、socket binding、Android unit/debug/release 成功。Artifact 17656255228，846,106 bytes，SHA256 c526f96eb123102be9afc1f2f9df25f2655206752a1746184c645e7911b6ca45，未安装。
- 失败记录：Run #4329 2 failures，Run #4336 1 failure，均为旧静态契约对方法边界/调用层级的断言；更新后 Run #4338 全绿。失败轮次 Android build 因依赖失败未执行，最终轮已执行。
- main 分支曾因创建文件参数遗漏短暂存在一个测试文件，已立即删除并确认当前树无该文件；详情见专项报告。没有生产 authoritative branch runtime 改动。
- 状态：B3_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED。#4029 ACK/Outbox terminal state、E4/E5 pending；B1 UDP timeout 观察项保留。下一批 B4 mixed-target / Path-A→Path-B integration。


## 50. ZL-04/ZL-05 B4 mixed-target / Path-A→Path-B Service integration（2026-12-23）

- 候选分支：`test/zl04-target-admission-20261223`；B4 base `e02b90751a1e1c5ae9196bbed38303411ae51c51`；final/tested SHA `c43d193b634794f2388739be128c7a3ff96a2cec`；ahead 1 / behind 0。
- 变更成本：1 test file，+67/-0；无生产 runtime 文件修改。
- 新增真实 TrackingService 两参数发送入口 mixed-target test：ACKed target attempt=0；live target Path A send failure → production handler → Path B real UDP loopback，attempts=2；no-route/backoff target attempt 保持1。
- 保留并执行已有 RouteBinding/Listener Lease/generation、ACK-before-dispatch、不同 peer 并发和真实 UDP fallback dispatcher tests。
- 最终 CI #4339 / 51317986843：8/8 jobs success；Python 617/1 skipped；Android unit/debug/release slim、Windows/Ubuntu simulator、Rescue2 reference model、Windows socket binding 全部成功。Artifact 17654444647 / 845,883 bytes，未安装。
- 没有 CI failure/rerun；没有生产 runtime、DB、wire、依赖、后台线程或 timer 变化。
- 证据边界：Robolectric synthetic paths + real loopback UDP，不是 physical LAN/OEM/device evidence；E4/E5 与 #4029 final ACK/Outbox terminal state 仍 pending。
- 未建 PR、未合并/cherry-pick、未安装/部署。正式报告：`docs/repair-reviews/ZL04_B4_MIXED_TARGET_PATH_A_TO_B_INTEGRATION_20261223.md`。
- B1–B4 候选批次自动化工作已完成；WS-ZL-04/ZL-05 不因单批 CI 通过而整体关闭，下一步为 B1–B4 组合差异/原则复核和剩余现场验收边界评估。


## 51. ZL-04/ZL-05 B1–B4 累计组合审计（2026-12-23）

- 报告：`docs/repair-reviews/ZL04_B1_B4_COMBINED_AUDIT_20261223.md`。
- 候选 HEAD `c43d193b634794f2388739be128c7a3ff96a2cec`；相对 B1 baseline `14f3dd92d99b4b6301adcab68182b6971db0b6a9` ahead 40 / behind 0；18 files，+952/-83。
- B1 scheduler / B2 route refresh / B3 payload preflight-cache / B4 mixed-target Path A→B 的主要门禁未发现已证实的组合语义冲突。
- **P1 未关闭：** ACK-window continuation 每次仍遍历全部 fragments 重建 target-specific JSON/HMAC packet list，随后才选 8 片发送。B3 仅复用 message-scoped UTF-8/SHA/chunk/Base64，不消除全量 envelope 重建。
- **P1 未关闭：** Service-level long-message fragment ACK continuation → final chat.ack → Outbox terminal E2E 缺失；B4 mixed-target Service test 是 short message。
- **P2：** 缺 B1 scheduler/recovery/teardown 的 Service-level controlled integration；SQL 200/201 边界未测（当前 75 rows > 50）。
- **P3：** Outbox planner 内 `activePeers` 无用集合。
- Run #4339 / 51317986843 精确 SHA 8/8 success；仅自动化证据，不等同设备验收。
- 本批只读审计，无代码修改。B5 FileLogger 暂缓；下一批 B3.1 优先比较 packet cache 与按需 window builder，并补 Service-level long-message/final ACK 测试。
- #4029 final ACK/Outbox terminal、E4/E5 仍 pending；未 PR/merge/cherry-pick/install/deploy。


## 52. ZL-04 B3.1 按需 Fragment Window Builder 方案评估（2026-12-23）

- 评估报告：`docs/repair-reviews/ZL04_B3_1_WINDOW_BUILDER_DESIGN_EVALUATION_20261223.md`。
- 方案 A 已在 ZL-03 Batch C 实现并通过 Run #4288；进入 A–D 集成候选 `integration/zl03-a-d-20261223`，HEAD `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`，Run #4299 8/8 success；PR #17 仍 Draft/not merged。
- 方案 A 的全量 packet cache identity 和 peer HMAC isolation 有测试；但首次 miss 仍构建完整 N 片，cache 4 MiB cap 在 build 后才计算，不能限制临时全量分配峰值。
- 推荐 B：复用 B3 PreparedMessage，只编码当前 ACK bitmap 缺失窗口最多 8 片；all-acked 只编码最后一片 completion probe；wildcard broadcast 只编码首 8 片；短消息路径不变。
- 必须改造初始单播、首次广播、ACK continuation 和 Path A→B fallback；window build 发生在对应 endpoint markAttempt 前，fallback 复用同一窗口 bytes 或按最新 bitmap 只重建当前窗口。RouteBinding/Lease/generation/dispatch gate 不变。
- 只读设计评估，0 runtime/test changes；未创建分支/PR、未合并/安装/部署。
- 后续如获实施授权，分 B3.1-A builder/count tests、B3.1-B initial/broadcast/continuation integration、B3.1-C Path fallback + long-message final ACK/Outbox terminal E2E。
- #4029/E4/E5 pending；B5 FileLogger 暂缓。


## 53. ZL-04 B3.1-A Window Builder 实现完成（2026-12-23）

- 专项报告：`docs/repair-reviews/ZL04_B3_1_A_WINDOW_BUILDER_20261223.md`。
- 候选分支 `test/zl04-target-admission-20261223`，基线 `c43d193b634794f2388739be128c7a3ff96a2cec`，最终 HEAD `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`。
- 新增 2 文件 +428/-0：独立 `LanChatFragmentWindowBuilder` +203，8 场景测试 +225。
- Run #4343 / 51328019313，最终 SHA 精确匹配，8/8 jobs success；Android unit tests / debug APK / slim release APK 均通过。Artifact 17660417394 仅生成未安装。
- #4341 方法名 Java 语法错误、#4342 缺 Robolectric runner 两次失败均已修复；完整记录见报告。
- 本批不改 TrackingService / dispatch / markAttempt / ACK store / Path fallback；builder 尚未进入生产调用链。无 PR/merge/install/deploy。
- 下一批 B3.1-B：接入 initial unicast、wildcard broadcast 首窗、ACK continuation；验证 builder 在 markAttempt 前，且最终 target dispatch gate 不变。
- B3.1-C 再处理 Path A→B、ACK race、final chat.ack、Outbox terminal E2E。#4029/E4/E5 pending。


## 54. ZL-04 B3.1-B Service Window 接入完成（2026-12-23）

- 专项报告：`docs/repair-reviews/ZL04_B3_1_B_SERVICE_WINDOW_INTEGRATION_20261223.md`。
- 候选 `test/zl04-target-admission-20261223`：B3.1-A 基线 `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`；最终 SHA `a3eaf687fe320969a0d95cdeb0203fb876f97acf`。
- 4 files +197/-139；TrackingService +123/-123，以 Window 替代全量 authenticated fragment packet lists。fixed target unicast、wildcard 首 8 片、ACK continuation 已接入 builder；fallback 复用 target-specific Window 并按最新 bitmap 跳过已 ACK 项。
- 窗口内 partial ACK 边界已修正；firstMissing 向下对齐到当前 8 片窗口，ACKed entries 不做 JSON/HMAC。新增 1 个 builder 单测，总计 9 个。
- 最终 Run #4353 / 51332574683，8/8 success；Python 618/1 skipped；Android unit test、debug、slim release 全通过。Artifact 17663335149 / 850,204 bytes，未安装。
- #4346–#4351 旧静态契约在迁移中失败；#4352 Android build path-filter skip；#4353 是唯一最终完整验收。详细见专项报告。
- 尚未完成 Path A→B fault-injection、mixed-target ACK/backoff/no-route E2E、final ACK / Outbox terminal E2E；E4/E5 pending，#4029 未关闭。
- 下一批 B3.1-C，复用当前候选分支，不新建分支。


## 55. ZL-04 B3.1-C Path fallback 与长消息最终 ACK / Outbox 闭环候选完成（2026-12-24）

- 专项报告：docs/repair-reviews/ZL04_B3_1_C_PATH_FALLBACK_LONG_MESSAGE_E2E_20261224.md。
- 候选 test/zl04-target-admission-20261223，基线 B3.1-B a3eaf687fe320969a0d95cdeb0203fb876f97acf，最终 SHA dfd5f6a4bde551a13501f26799266277e4870f7a。
- Path A 初始 window 与 ACK continuation 真实 send failure → Path B；continuation bytes 完全相同；mixed-target ACK/backoff/offline/live target 隔离。
- 长消息 9-fragment loopback E2E 覆盖 durable fragment ACK、bitmap、completion probe、Inbox commit、first final ACK loss/replay、最终 authenticated ACK 进入 sender Service 并完成 Outbox target terminal。
- 旧 Inbox timestamp compatibility 已补：已交付消息用 sender/message ID/body length+SHA-256 识别；未完成 session 仍严格要求 created_at_ms 相同。
- ACK receipt identity、wrong endpoint/peer/message/Lease、Lease revoke、Path Write Gate race 与 dispatch gate 测试已复核。
- 7 files +1001/-44；runtime +120/-15；tests/contracts +881/-29。
- 最终 Run #4412 / 51405532882，8/8 success；Python 618 / 1 skipped；Android unit test、Debug、Slim Release 成功；Artifact 17693916372 / 852,536 bytes，仅生成未安装。
- #4401–#4410 的失败与修正、#4411 中间全绿均保留；#4412 为最终精确 SHA 验收。
- 候选未合并/未 PR/未安装/未部署。#4029、E4/E5 现场验收及 B1 intermittent dual-Service UDP receive timeout 仍未关闭。

状态：B3_1_C_CANDIDATE_COMPLETE / CI_4412_8_OF_8 / NOT_MERGED / E4_E5_PENDING。


## 56. ZL-04 B3.1-C 晋级前独立审计（2026-12-24）

- 专项报告：docs/repair-reviews/ZL04_B3_1_C_PROMOTION_GATE_AUDIT_20261224.md。
- B3.1-C 候选 SHA `dfd5f6a4bde551a13501f26799266277e4870f7a` / Run #4412 `51405532882` 8/8 success；批次 CI 验收成立。
- 当前生产 HEAD `7a7dc7828de5d30e0a62f29dbfa079054480bd17`；merge-base `6d48010604b84ab0e2e235f703e82c1efdaed69c`。生产 delta docs-only 34 files；候选 delta 32 files，累计 ahead 209 / behind 250；双方 changed-path 无重叠，但候选不是单独 B3.1-C patch。
- ZL-03 A–D candidate `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` 与 ZL-04 candidate 同 merge-base，16 changed-path overlap。保持 B3.1 按需 window，不叠加 full packet cache；保留当前 B1/B2 语义，逐项整合 ZL-03 的 worst-case envelope preflight 和 Service mixed-target builder tests。
- 未关闭缺口：Service long mixed-target builder observer、TrackingService controlled scheduler integration、独立 Service/SQLite long-message E3；E4/E5/E6 pending。
- 长消息 final ACK 测试使用单 Service + test ingress seam；属于 E3，不是 independent Service E3 / E4。双 Service 测试目前只证明短消息双向。
- 状态：`DEVICE_PENDING / INTEGRATION_AUDIT_BLOCKED / NOT_MERGED`。无 runtime 修改、PR、merge、install 或 deploy。


## 57. 长期集成主线与首批分支吸收（2026-12-24）

- 长期集成分支：`integration/device-finder-mainline`；当前 HEAD `31ef81a9896ed72b6485607c31e7df300be8baa2`。唯一生产权威仍是 `feature/lan-p2p-v2-only`；生产分支不日常吸收测试分支。
- 主线起点：ZL-04 B1–B4/B3.1-C 最终候选 `dfd5f6a4bde551a13501f26799266277e4870f7a`。不是将 B3.1-C 单独合并生产；该 SHA 是当前长期集成工作基线。
- 首批吸收来源 `test/rescue2-fragment-diagnostics-20261222` @ `a9f2658d8d97df2260a9ef65907be15e0d91f212`。吸收 12 files，+1,442/-18：shared fragment diagnostic reason/callback、Rescue2 event diagnostics、6 个长消息/UDP/queue/process restart tests、Python mock seam、CI trigger。最终 Run #4414 / 51417168227 精确 SHA 7 success / 1 Android build skipped；Python 630 / 1 skipped。Run #4413 的 mock signature error 已修复并保留。
- PR #16 closed/not merged，标记为已被主线吸收；来源分支保留。PR #13 closed/not merged，INIT-04 上游改由 PR #19 统一审查。
- PR #19：Stage-0/INIT-04 内部来源；PR #17：ZL-03 A–D 内部来源；均 base 到 integration mainline，不以生产为目标。当前两者均 draft/open/not merged。
- 当前目录 42 branches / 8 open PRs；全量 SHA 见 `docs/REPOSITORY_BRANCH_REGISTER_2026-12-24.md`。
- 下一批先审查 INIT-04/Stage-0 和 ZL-03 的重叠语义，保留 ZL-04 按需 8-fragment window，拒绝叠加 full packet cache；Fragment observability 单独做资源审计。
- 不删除或归档来源分支；不合并生产、不安装/部署、不声明 E4/E5 完成。

## 58. 分支吸收台账纠偏与防重复工作闭环（2026-12-24）

权威明细与逐项证据：docs/REPOSITORY_BRANCH_REGISTER_2026-12-24.md §7；本节更新 §57 的历史主线快照。

### 58.1 当前主线状态

- integration/device-finder-mainline HEAD：543ed92c9ed1e4428b1520fd4417cacd4c27f365。
- B-01/B-02/B-03 TrackingService lifecycle test batches 已完成。B-03 Build #4538 / Run 51590317522：10/10 Jobs；93 suites、602 tests、0 failures/errors/skipped；目标类 14/14。
- E4 Gate 1 Run 51590317479：双 AVD UDP 长消息投递通过；两条 2700-character 消息均 9/9 fragments ACK，Receiver Inbox committed，cleanup 无 app/Instrumentation process、Service、UDP 8887/8888 残留。
- 生产权威分支 feature/lan-p2p-v2-only 未因这些集成工作改变 runtime。

### 58.2 已处理的吸收项

| 来源 | 状态 | 处置 |
|---|---|---|
| ZL-03 A | PARTIAL / ABSORBED | target-level build admission / pre-build eligibility 已选择性进入主线；不重复执行 A。 |
| ZL-03 B | ABSORBED | Outbox wake/retry scheduling 已进入主线；保留 per-target deadline、generation-owned single timer、bounded peer fallback；不重复吸收。 |
| ZL-03 C | REJECTED / SUPERSEDED | 不引入完整 per-peer authenticated packet cache；保留 ZL-04 B3.1 按需最多 8-fragment ACK window。 |
| ZL-03 D | PARTIAL / ABSORBED | 仅 FileLogger.java 与 FileLoggerTest.java，主线提交 37a84008b8d75f8acef21c29d57f6a236342e9a8；其余旁支不导入。 |
| ZL-04 B1–B4/B3.1-C | BASELINE_ALREADY_PRESENT | dfd5f6a4bde551a13501f26799266277e4870f7a 是当前长期集成主线起始代码基线；PR #18 closed/unmerged 不表示缺失。 |
| Rescue2 R1 diagnostics | ABSORBED | 12 files，+1,442/-18；主线提交 31ef81a9896ed72b6485607c31e7df300be8baa2；Run #4414 7 success / 1 Android build skipped。 |

PR #17 与 PR #18 均不得因未合并/已关闭而重新列为待吸收。PR #17 不整包合并；ZL-03 C full packet cache 明确拒绝。

### 58.3 当前待核验项

- PR #19 / test/stage0-cross-platform-faults-20261218 @ 4331df0185300fc3ccc3e00cb03c8de0e6f03a29：Open/Draft，1,407 commits / 173 changed files，base branch 为 integration/device-finder-mainline。
- 对 PR #19 逐项审查 INIT-04 READY gate、Listener path admission/plan、network snapshot/reconcile、three-service process harness、cross-platform fault tests。每项必须分类为 ABSORBED / PARTIAL / REJECTED / SUPERSEDED / PENDING / UNKNOWN。
- UNKNOWN 不得默认转成 PENDING；PR 状态、ahead/behind、文件数和大 diff 均不能单独证明内容缺失。
- Fragment build observability 保持独立资源/诊断审计，不并入 PR #19 的默认吸收范围。

### 58.4 执行门禁

每次继续吸收前先读取最新吸收台账；确认当前主线 HEAD；检查 source SHA ancestry；再核对 unique commits、changed paths、文件语义和既有吸收提交；记录精确接受/拒绝范围、主线 commit、CI tested SHA、所有 Jobs 终态及失败重试。不得整包 merge 或直接覆盖 TrackingService.java。

**状态：** ZL03_A_B_D_RECONCILED / ZL03_C_REJECTED / ZL04_BASELINE_PRESENT / PR19_ITEMIZED_REVIEW_PENDING / PRODUCTION_RUNTIME_UNCHANGED。

## 59. PR #19 首批 Wi-Fi NetworkCallback 语义过滤吸收（2026-12-24）

### 59.1 目标与范围

- 在 Wi-Fi NetworkCallback 入队前过滤语义无变化的通知，减少稳定网络下重复执行完整 LAN Path Set / Transfer refresh。
- 仅吸收 3 个文件：新增 LanNetworkEventFilter.java、新增 LanNetworkEventFilterTest.java、修改 TrackingService.java 的 WifiLanNetworkCallback。
- 不移植 PR19 的 requestLanPathReconcile 接口；复用当前主线 executeMaintenance("wifi-lan-refresh") / executeCoalescedMaintenance。
- 不改 Path Lifecycle、Path Generation、Listener Lease、socket ownership 或 Path Write Gate。

### 59.2 过滤语义与测试

- membership：onAvailable/onLost 和 Wi-Fi/VPN capabilities membership 变化才触发；重复事件去重。
- LinkProperties：按 interface + IPv4 LinkAddress + IPv4 Route 构造稳定 key；route-only/gateway 变化保留；IPv6-only/DNS/validation 等无关变化不触发 IPv4 LAN path enumeration。
- Network identity：STA 替换即使 interface/IP tuple 相同也开启新 epoch；旧 STA late loss 不清除新 STA 状态。
- 内存边界：membership/link snapshot 每类最多 32 个 Network。
- Robolectric 测试包括 10,000 次稳定事件 burst、VPN transitions、IPv6-only、gateway changes、STA overlap/late loss、same-tuple replacement。

### 59.3 CI 与 AVD 证据

| Commit / Run | 结果 |
|---|---|
| d3ffb621550094308eb8edc43facea2a9dd78c92 / Build #4539 Run 51606784692 | Build 全部 Jobs success；E4 Gate1 #53 Run 51606784657 success。 |
| ec79edb0f6ddddfe83efdca5ad7074f5266263f2 / Build #4540 Run 51606790962 | Build 全部 Jobs success；E4 Gate1 #54 Run 51606790807 success。 |
| 4be58cfd9d21664922e1e45403bc350f9ea50192 / Build #4541 Run 51606804912 | Attempt 1/2 的 direct UDP topology smoke 因 Sender AVD 无 wlan0 IPv4 失败；Attempt 3 全部 10/10 Jobs success。E4 Gate1 #55 Run 51606804940 success。 |

E4 Gate1 #55：Sender/Receiver instrumentation 各 OK (1 test)；两条 2700-character 消息各 9/9 fragments ACK，targetStatus=acked，Receiver Inbox committed，partialFragments=0。Artifact IDs：APK 17776303382、unit-test reports 17776103819、E4 diagnostics 17776504672。

### 59.4 过程复盘与边界

- 本次按文件分别 push 三次，触发三组 Build + 三组 E4 Gate1；虽然均已跟踪至终态，但产生不必要的并发验收。后续多文件改动必须原子化为单次 commit 后 push。
- AVD topology smoke 的两次失败均为 Sender AVD 未出现 wlan0 IPv4 的环境前置条件；第三次 retry 通过，独立 E4 Gate1 #55 也通过。失败与重试均保留，不将第一次失败覆盖。
- 只进入长期集成分支；生产 runtime、生产分支、PR 状态均未改变；无真机或 Armbian 验证。

**状态：** BATCH_PR19_NET_EVENT_FILTER_COMPLETE / BUILD_4541_ATTEMPT3_10_OF_10 / E4_GATE1_55_PASSED / NO_PRODUCTION_RUNTIME_CHANGE。

## 60. PR #19 Outbox eligibility 与 Peer discovery 互补评估（2026-12-25）

权威报告：`docs/repair-reviews/PR19_OUTBOX_PEER_DISCOVERY_COMPLEMENT_REVIEW_20261225.md`。

### 60.1 实时基线纠偏

- 当前长期集成主线 HEAD：`cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`；生产权威分支本次文档提交前 HEAD：`15220f0849e8c235424a29e7a1df49739ff4dd92`。
- 旧 §58/§59 与分支登记册中的 31ef81a / 4be58cf 均保留为历史快照；当前 HEAD 已前进。PR #19 创建时 base SHA 31ef81a，不可代替当前目标分支 HEAD。
- 当前主线已新增 NetworkSnapshotProvider 类与测试，但 TrackingService 尚未接入；不得因类/测试存在而宣称 provider integration 完成。

### 60.2 本轮分类

| 功能 | 当前主线 | PR #19 来源 | 分类/决定 |
|---|---|---|---|
| Message-level Outbox eligibility | loadPending 最多 200 条后直接处理最多 9 条；已有 target-level build admission | loadPending 最多 50 条后按 peer route/backoff 过滤，最多选 9 条 | 来源语义接受进入设计；helper 不原样吸收，先设计 bounded paging / continuation |
| Peer discovery backoff | per-peer 60s timestamp + OutboxWakePlanner + single timer + reservation/rollback | 60s/5min/15min miss backoff + atomic miss dedupe + peer/path reset | 互补推荐：保留主线 scheduler/reservation，吸收 progressive miss state 语义；不增加第二 timer |
| Provider service integration | Provider 类与测试已存在 | 来源 Service 调用 Provider | 当前 Service 接入仍待核验/设计，不因文件存在判定已完成 |

### 60.3 下一步

1. P19-OUTBOX-DESIGN：确定分页 API、稳定 keyset、scan budget、continuation、跨 wake/restart fairness；测试前 200 条离线而后续有可达消息的反例。
2. P19-PEER-BACKOFF-DESIGN：确定唯一 peer backoff owner、与 single Outbox timer 的 deadline composition、reservation token rollback/consume 规则；覆盖 60/300/900 秒、peer isolation、path invalidation、global scope 和并发 miss。
3. 设计评审完成后再请求 runtime/tests 实施授权；只在 integration/device-finder-mainline 分批实施，完整 CI 所有 Jobs 到终态。
4. 本轮为只读源码评估和生产文档更新；无 runtime/test/workflow/schema/build 变化，无 CI/AVD/真机通过声明。


## 61. P19 Outbox eligibility 与容量公平性设计（2026-12-25）

权威报告：`docs/repair-reviews/P19_OUTBOX_ELIGIBILITY_AND_CAPACITY_DESIGN_20261225.md`。

- 纠正前轮分页前提：200 是入队硬容量和读取上限，非终态行含 waiting_peers/retry_paused 均占槽；当前无第 201 条待处理记录。
- 下一步将来源 eligibility 语义用于完整 200 条快照，先筛选真正可发送/可探测的消息，再取最多 9 条；批量加载 targets，检查 endpoint-specific retry cooldown；不照搬来源 50 行上限或 N+1 查询。
- 容量公平性独立设计：waiting_peers 冻结保留、retry_paused 可恢复，二者目前均占容量；推荐分池+硬总容量，不自动淘汰未 ACK；数值待负载证据。
- ACK fragment ingress 的精确 messageId lookup 风险另立切片。
- 本轮只读；无代码、测试、workflow、schema、CI、AVD 或实机变更。


## §63 P19 Outbox 容量分池数据模型设计草案（2026-12-25）

设计报告：`docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md`。

- 逻辑池优先由现有 state 派生，不新增重复 pool 状态列；实施前必须枚举全部 state 并对未知状态 fail closed。
- 推荐各池独立 ceiling + 全局非终态 row/body-byte 硬上限；容量数值仍不确定。row 按 Outbox message 计，正文按 UTF-8 bytes 计，SQLite/索引开销另测。
- 配置集中为不可变快照；调低额度不删除现存消息，超限池暂停新 admission/晋升；调高后后续事务生效。
- 新消息 headroom 的可靠计量与首次 dispatch 释放时机、RECOVERY→ACTIVE 满载公平性仍待源码审计和设计；不得丢失恢复资格。
- 所有 admission/state transition/recovery promotion 容量核算与写入同事务。终态历史清理独立。
- 状态：`CAPACITY_POOL_DATA_MODEL_DESIGN_DRAFT / NO_NUMERIC_DEFAULTS / NOT_IMPLEMENTED / NOT_CI_VERIFIED`。


## §64 P19 容量分池设计的集成源码核查（2026-12-25）

报告：`docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md` §11。

- 集成主线 HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`；已核实六种 message state 及逻辑池映射：discovery_pending/pending→ACTIVE，retry_paused→RECOVERY，waiting_peers→RETAINED，delivered/expired→TERMINAL。
- Store 两条 enqueue 入口在同一 SQLite transaction 中做 global row/body-byte admission；TTL 到期转 expired；terminal cleanup 只删除 delivered/expired。
- recovery promotion 在事务内将 retry_paused 改为 pending，但当前没有 per-pool cap 检查。未来 ACTIVE 满载时不得先消费恢复事件或重置计数；必须保留资格并有界重试。
- 新消息 headroom 可从现有 attempt/recovery 标记推导的可能性待验证，不先新增 schema 字段。
- 只读审计，无代码/test/schema/workflow/CI/AVD/设备变化。


## §65 P19 容量分池专项测试资产缺口（2026-12-25）

报告：`docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md` §12。

- 已有测试覆盖统一 200 行、waiting_peers 占用、delivered 释放、UTF-8 bytes、peer/global recovery cooldown。
- 缺少 retry_paused 独立池、三池/global cap 交互、ACTIVE 满载 recovery promotion、headroom、并发 enqueue、动态调参、迁移/unknown state 等专项测试。
- 不得把旧统一容量测试描述为新分池验收；后续要新增目标明确的专项测试。
- 只读盘点，无代码/test/workflow 修改，无 CI/AVD/设备验收。


## §66 P19 Outbox retention、headroom 与 recovery fairness 补充审计（2026-12-25）

专项报告：`docs/repair-reviews/P19_OUTBOX_ELIGIBILITY_AND_CAPACITY_DESIGN_20261225.md` §13–§14。

- 当前 7 天 TTL 是编译期常量；每条消息入队时固化 `expires_at_ms`。未来 TTL 配置变化是否追溯影响既有消息必须明确，建议默认只影响新消息。
- expiry 只标记 `expired`；自动终态 Outbox 历史清理缺失。手动“清理已结束记录”入口已存在，确认后只删 delivered/expired ledger + targets；保留聊天 transcript、peer 和所有非终态消息。
- 三种策略分离：未终态 TTL、终态历史自动保留期、用户手动终态清理。自动清理需要可靠 terminal timestamp，复用现有 maintenance scheduler。
- Headroom 可从 target attempt/recovery 与 discovery attempt 时间戳推导；首次 dispatch reservation 成功提交即视为已尝试，仍需跨迁移/部分 ACK/reset 测试。
- Recovery 事件授权与 ACTIVE promotion 分离；满载时资格持久保留，容量释放后经现有单一 Outbox wake planner 公平晋升。当前 ACK/TTL 释放容量后缺少直接 re-plan seam。
- 状态：`RETENTION_AUDIT_COMPLETE / MANUAL_CLEANUP_EXISTS / AUTO_CLEANUP_MISSING / HEADROOM_CANDIDATE / RECOVERY_FAIRNESS_OPEN / READ_ONLY`。无 runtime/schema/test/workflow/CI/AVD 变化。


## 67. AVD 验收能力优先建设（DEC-20261225-001）

- **用户确认顺序：** 权威状态恢复 → AVD 验收能力建设 → P19 功能实现与专项测试同步 → 批次收敛。
- **当前批次：** `BATCH-AVD-01`，`IN_PROGRESS`。
- **基线：** integration/device-finder-mainline @ `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`；Build #4544 / Run `51616719900` 10/10 success；E4 Gate 1 #58 / Run `51616720024` success。
- **已确认边界：** Gate 1 两条 2700 字符消息各 9/9 ACK、Inbox committed；只证明固定 Wi-Fi 双 AVD 生产链路。Listener count 当前是诊断数据，尚未看到唯一 Listener/Socket owner 的硬断言。单 AVD isolation job 有 skipped 测试，必须核实实际执行结果。
- **本批交付：** Unit/Service/E4/设备覆盖矩阵；每项场景的测试有效性与证据等级；进程 PID、SQLite path、Socket owner、Listener count、Service Epoch 的强断言与可观测性缺口清单。
- **通过条件：** 关键进程/DB/Socket 不匹配必须使测试失败；passed/skipped/ignored 数量和测试名可审计；精确 SHA 与 artifacts 对应；未覆盖风险清楚。
- **完成后唯一下一项：** P19-NSP-02，按已授权范围将 Provider 选择性接入 TrackingService；不得整文件替换。
- **授权：** 测试/验收基础设施与集成分支范围内的必要测试改动；不修改生产 runtime，不生产同步，不合并 PR #19，不安装 APK、不部署、不启动真机测试。
- **专题主记录：** `AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md`。

## 68. P19 已授权与待实施批次恢复

- **NSP-01：** CLOSED_WITH_EVIDENCE；Provider 独立 capture/assembly 测试 6/6，Android 单测 619 项；Build Run `51616719900`、E4 Gate 1 Run `51616720024` 均绑定 integration SHA `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`。
- **NSP-02：** AUTHORIZED / NOT_IMPLEMENTED；仅 integration/device-finder-mainline；保留现有锁、Generation 单一写入点、完整快照门槛和消费者；不整文件替换 TrackingService，不改生产分支或 PR #19 状态。
- **Outbox eligibility：** DESIGN_ACCEPTED / NOT_INTEGRATED；在完整最多 200 条快照做 message-level/per-target eligibility，再选最多 9 条；检查 endpoint retry cooldown；不引入当前阶段不必要的 keyset paging。
- **Peer backoff：** DESIGN_ACCEPTED / NOT_INTEGRATED；递增 miss state 与现有唯一 Outbox scheduler/reservation 组合，不增加第二 timer；不重新方案比选。
- **容量模型：** 暂缓扩展；仅保留已确认的 TTL 可配置、expiry 只标记 expired、自动终态历史清理复用维护调度、复用现有手动清理入口、不删除仍可恢复未 ACK 消息等最低要求。
- **顺序：** BATCH-AVD-01 → P19-NSP-02 → Outbox eligibility → Peer backoff → P19 剩余明确待核验项逐批处理。每批代码与专项测试同步，CI 所有必需 Jobs 到终态，再进入下一批。


## 69. BATCH-AVD-01 初始覆盖矩阵与 Harness 修复验证

- **矩阵主记录：** `AVD_COVERAGE_MATRIX_20261225.md`。
- **集成候选：** `6eacf4d21f1a83b4ce73d6e24fe415033a63fc64`；新增 role PID/process/SQLite path、Listener/Registry count=1、socket bound/open、receiver listener thread active 断言；新增 isolation JUnit XML 核验和 Artifact 上传。
- **CI：** Build #4545 Run `51644091229`、E4 Gate 1 #59 Run `51644091238` 记录时 in_progress；待全部 Jobs 终态及测试报告核查。
- **状态：** `IN_PROGRESS / HARNESS_ASSERTIONS_ADDED / CI_PENDING`。
- **下一步唯一任务：** 核实 #4545/#59 实际 passed/skipped 和新断言；失败则保留、修复、重跑。之后进入已授权 P19-NSP-02。


### 70. P19-LEDGER-COMPLETE 与 BATCH-AVD-01 结案

**状态：台账完成 / PR 吸收仍为部分完成 / 未合并。** PR #19 固定源 SHA `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`，173/173 文件已有逐项 disposition；详见 [`PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md`](repair-reviews/PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md)。

BATCH-AVD-01 最终集成 SHA `a5dda4174f0ca779728ca1deaf7e092f70313d0a`：Build #4552 `51685111361` 10/10 Jobs success；E4 Gate 1 #65 `51685111266` success。双 AVD direct UDP、真实长消息 Inbox/ACK、进程/SQLite 隔离和最终 ACK race 单测均有证据。无生产 runtime 修改。

下一批：`P19-NSP-02`（已授权）；随后按台账既有决策推进 Outbox eligibility、Peer Discovery/Recovery、Hotspot registration fence、Stage-0 跨平台测试。未决的路径快照/Listener readiness/广播端口/TransmitOrder 等按小批次核验；诊断包和 Armbian 打包保持 deferred。


**编号勘误：** 本节原写 Build #4553，正确编号为 Build **#4552**（Run ID `51685111361`）；10/10 Jobs success。E4 Gate 1 #65 编号正确。


### 71. P19-NSP-02 Service 接入完成

**状态：DONE / integration only / no production runtime change.** 最终 tested SHA `bdb9549ca8eeaf8ae31ef5758bc5518e352d28ba`。TrackingService 现经 NetworkSnapshotProvider 生成网络快照；最新采集序列分配与 Generation 发布在同一 `NETWORK_STATE_LOCK` 下，只有最新完整快照可推进 Generation；不完整快照不会触发网络切换副作用，report 不再用全局 IP 扫描补当前网络地址。

Build #4556 `51690112082` 和 #4557 `51690329842` 均 10/10 Jobs success；E4 Gate 1 #68 `51690112028` 与 #69 `51690329886` 均 success。最终 SHA 单测报告 96 suites / 623 tests / 0 failures / 0 errors，新增 Service 集成测试 3/3。Gate 1 #69 在两台 API30 AVD 上真实验证 `AndroidNetworkReader`：sender `10.0.2.16/wlan0`、receiver `10.0.2.17/wlan0`，并完成双向长消息 9-fragment ACK 和 Inbox 持久化。

#4553/#4554 的旧 Python contract 失败已由更新后的 Provider 归属契约修复并在后续 CI 通过；#4555 topology smoke 首次失败，attempt 2 成功，后续 #4556/#4557 也成功。失败历史保留。覆盖边界仍不包含 VPN、移动网络、Hotspot/STA+AP/OEM。

下一批：`P19-OUTBOX-ELIGIBILITY`，严格按已接受的最小方案实施，不扩展容量分池、公平调度或 keyset paging。


### 72. P19 Peer Discovery/backoff 与执行顺序校准（2026-12-25）

专项报告：`repair-reviews/P19_PEER_DISCOVERY_BACKOFF_AUDIT_DESIGN_20261225.md`；生产权威明细见 `GOVERNANCE_MASTER.md` §3.114。

- 用户确认顺序：Peer backoff → Hotspot listener fence → Outbox eligibility acceptance。
- 集成主线当前为固定 60 秒 peer probe timestamp + 单一 Outbox wake timer；递增 confirmed-miss state 尚未集成。reservation 与 confirmed miss 必须分离，worker stale/ACK/route/endpoint/queue rejection 等退出路径必须 compare-token rollback。
- PR #19 来源 60/300/900 语义可参考，但来源 challenge-window 结算与 global miss 去重存在缺口，不整文件吸收 TrackingService。
- Outbox eligibility 已见于 integration branch 的独立 policy/test/Service 调用点，采用完整 200-row snapshot 与最多 9 条；完整 CI 适用性待复核，不重复实现。
- 本批只读审计/文档；无 runtime/test/workflow 修改，无 CI/AVD/设备验收。下一步仅在 integration branch 实施 Peer 状态机与对应测试，生产 runtime 不动。

**状态：** `PEER_AUDIT_COMPLETE / CONTRACT_READY / NOT_IMPLEMENTED / NO_CI_CLAIM`。


### 73. P19 三项实施与验收闭环（2026-12-25）

专项报告：`repair-reviews/P19_IMPLEMENTATION_AND_ACCEPTANCE_20261225.md`；生产权威状态见 `GOVERNANCE_MASTER.md` §3.116。

- `P19-PEER-BACKOFF`：integration runtime、策略/Service/双 AVD/CI 验收完成；Build APK #4626、E4 Gate 1 #132 成功。
- `P19-HOTSPOT-LISTENER-FENCE`：active tether interface fence、独立 receive-only `BROADCAST_INGRESS` Lease、同 Path UNICAST reply 和角色级撤销/重试完成；E4 Gate 1 #133、Build APK #4630（10/10 Jobs）成功。
- `P19-OUTBOX-ELIGIBILITY-ACCEPTANCE`：只读复核通过；200-row snapshot + bulk target snapshot，eligibility 后最多 9 条，单一 Service-owned wake timer，TTL 自动过期与手动终态清理保持现状；未重做 runtime。
- integration HEAD：`6866d54bf82490a9494e544d69c2b49ee6408b52`。production runtime 未改，PR #19 未合并。
- OEM/Hotspot/STA+AP/VPN/多网络真机验收仍是 promotion 前独立证据，不由 CI/AVD 替代。

**状态：** `P19_COMPLETE / INTEGRATION_ACCEPTED / PRODUCTION_RUNTIME_FROZEN / NO_PROMOTION`。


## 74. 阶段一复核与后续六阶段执行门禁（2026-12-25）

专项报告：`repair-reviews/STAGE1_CROSS_BATCH_AND_ACCEPTANCE_REVIEW_20261225.md`；生产权威摘要见 `GOVERNANCE_MASTER.md` §3.117。

- **阶段一：** 四项 A–D 跨批次语义审查完成；总体 `REVIEW_B_PASSED_WITH_LIMITATIONS`。审查针对 integration SHA `6866d54bf82490a9494e544d69c2b49ee6408b52`，不是生产 runtime 验收。
- **#4029 Test Escape Review：** `NOT_CLOSED`；原始现场日志、稳定复现、安装 APK SHA、完整消息链仍缺。P0 证据门禁保持。
- **Rescue2 ValueError：** `ROOT_CAUSE_UNKNOWN / RAW_DATAGRAM_REPRODUCTION_PENDING`；必须取得原始 datagram、完整 traceback、fragment index/reason code，并完成 known-bad red / corrected green。
- **CI/AVD：** integration Build #4630 / Run `51744126132` 在精确 SHA 上 10/10 Jobs success；双 AVD direct UDP、E4 process/SQLite isolation 和长消息 Service test 有执行证据。报告 ZIP 未完成 XML 解析；VPN/mobile/Hotspot/STA+AP/活动网络切换/OEM/RF 未被该轮证明。
- **真机：** 未启动；必须等 #4029、Rescue2 和综合验收门槛达到条件。
- **PR #19：** 按顺序审查 POSIX server2 shutdown/port release/SQLite integrity；Windows server2 native shutdown/Peer handshake/UDP socket release；Windows UDP Listener/ICMP reset/port isolation。POSIX 候选文件先前 404，须先确认准确 repo/ref/path。
- 本次只更新权威 Markdown，不修改 runtime/tests/workflow/schema/build，不合并 PR、不触发 CI、不安装 APK、不部署、不进行真机测试。

**下一步唯一工作：** 开展 #4029 原始问题 Test Escape Review 的证据映射；不解除 P0，不把未获得的现场证据写成已完成。


## 75. WS-ARCH Python Listener 生命周期与发送可靠性审计（2026-12-26）

- **Batch ID：** `BATCH-PY-LAN-LISTENER-AUDIT-2026-12-26`。
- **状态：** 静态审计和设计收敛已完成；运行时故障注入未执行；WS-ARCH 仍 `PAUSED / 按 Stage-0 门禁恢复`。
- **输入快照：** 候选 `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；历史 integration 对照 `69a035faad62d96dd06499d46d29d7de0b2d80d0`。本次写入前实时 refs：production `0dd263c78d0b7436c7d27406816c230399da300b`、integration `b614d59faebb1f164233c53231313b9e6b38033d`，分支已分叉；实现前必须刷新当前代码差异。
- **完成内容：** Python ListenerPublication/SendContext 边界；Dispatcher Ingress Context 与主动 Recovery 当前 Context 区分；send/revoke 线性化和锁顺序；Outbox attempt reservation 与崩溃安全语义；Challenge 有界恢复；Worker/Dispatcher 生命周期风险；LS/CH/OB/DP 故障注入矩阵；建议 A–E 实施依赖。
- **主要待验证风险：** 旧 Socket 被异步任务持有；Challenge ACK 丢失后缺少独立有限重试；Context 明确拒绝可能误耗 attempt；exhausted cooldown epoch 自动恢复疑点；Dispatcher 部分启动、READY 存活性和 submit/close 竞态。详见专项报告，不在本登记册重复技术细节。
- **验收证据：** 仅源码静态审计和设计复核；无故障注入、无 CI、无双 AVD/真机测试。本批未修改 runtime/tests/workflow/schema/build/deployment，未建 PR、未合并或部署。
- **下一步约束：** 不直接开始实现 A。先在获得下一阶段授权且 Stage-0/项目门禁允许后，刷新当前 production/integration HEAD 差异，核实已有实现并更新唯一技术主记录；只对真实缺口提出最小候选。实现建议顺序 A ListenerPublication/Context → B Dispatcher/Ingress → C Recovery/Challenge → D Outbox reservation → E 三服务集成与 CI；这是依赖建议，不是批准的实施计划。
- **架构不变量：** 维持即时可靠通信、项目感知、事件驱动、近零空闲能耗；不新增重复常驻 worker/timer，不以高频轮询换取即时性；不增加 TrackingService 复杂度。
- **授权状态：** `DOCUMENTATION_ACCEPTED / IMPLEMENTATION_NOT_AUTHORIZED / PRODUCTION_RUNTIME_UNCHANGED`。

**治理事件：** `GOV-2026-12-26-01`；**专项主记录：** `repair-reviews/PYTHON_LAN_P2P_LISTENER_RELIABILITY_AUDIT_20261226.md`。
 

## 76. 双分支工作台账校准与分支吸收去重（2026-12-26）

- **文档校准前代码基线：** production `feature/lan-p2p-v2-only` @ `c26ed6e99c8f7abab081ec2dd7af5529dd094881`；integration `integration/device-finder-mainline` @ `b614d59faebb1f164233c53231313b9e6b38033d`。本次仅更新 Markdown；恢复时刷新远端 HEAD。Compare（production...integration）：merge base `6d48010604b84ab0e2e235f703e82c1efdaed69c`，integration ahead 603 / production ahead 283；不可将提交数当作待吸收功能数。
- **文档分工：** 本权威登记册记录全局工作线状态；integration 的 WORKSTREAM_REGISTER 只记录集成 runtime/tests/workflows、候选吸收和验收证据。integration 的 GOVERNANCE_MASTER/PROJECT_ROADMAP 是 2026-12-19 历史副本，不再作为当前状态/执行顺序来源。
- **分支清点：** 旧 `REPOSITORY_BRANCH_REGISTER_2026-12-24.md` 为 42 branches 历史快照；当前 44 branches 的名称、HEAD、分类见 `REPOSITORY_BRANCH_REGISTER_2026-12-26.md`。
- **PR 状态：** #17 Open/Draft/Unmerged；#18 Closed/Unmerged（ZL-04 已作为集成起始基线）；#19 Open/Draft/Unmerged。PR #19 173/173 文件 disposition 已完成但整体仅部分吸收；禁止整包合并和重复全量盘点。
- **已完成吸收防重复：** ZL-03 A/B/D、ZL-04 起始基线、NSP-01/02、P19 Peer Backoff、P19 Hotspot Listener Fence、P19 Outbox Eligibility Acceptance、BATCH-AVD-01 不再列为待吸收/待开发。具体证据和边界按既有 §70–75 及专题 ledger。
- **剩余分支审计原则：** 对 INIT-04/Stage-0 与其他专项来源只按真实语义增量核对；继承关系用于优先级，不等于自动吸收；相同功能已有等价实现时标记 ABSORBED/SUPERSEDED，不重复实现。
- **执行顺序校准：** 当前第一优先级仍是 #4029 Test Escape Review 原始证据映射（P0）；之后 Rescue2 ValueError/真实分片复现；再做 CI/双多 AVD 综合矩阵复核；真机验收必须等待前置门槛；PR #19 POSIX→Windows server2→Windows UDP Listener 候选按既定次序逐项推进。WS-ARCH Listener 静态审计已入库但保持 PAUSED，未授权实施。
- **本次范围：** 仅文档校准；无 runtime/tests/workflows/schema/build 修改，无 PR merge/CI trigger/APK install/deployment/device test。

**状态：** `BRANCH_LEDGER_REFRESHED / ABSORPTION_DEDUPED / P0_4029_REMAINS_NEXT / WS_ARCH_PAUSED`.


## 77. 12/25–12/26 对话恢复后的工作成果与待办校准（2026-12-26）

综合状态入口：`docs/PROJECT_RECONCILIATION_2026-12-26.md`。

### 已完成，不再重复
- P19 Peer Backoff、Hotspot Listener Fence、Outbox Eligibility Acceptance；P19 Build APK #4630 10/10、E4 #133 通过。
- NSP-01/02、BATCH-AVD-01；N1/N2/N4/N5/N6 已有通过证据，N3 CI 11/11。
- ZL-03 A/B/D 选择性处理、C 明确不吸收；ZL-04 B1–B4/B3.1-C；PR #20 已合并，integration Run #4632 10/10。
- Rescue2 Fragment Diagnostics 分支的诊断运行时代码及五个测试文件已在 integration，不再搬运。

### 审计完成度边界
- 44/44 分支清点、谱系和初步 disposition 已登记；六组独有增量专题审计及 PR #21 测试审查完成。
- 全部 44 分支独有增量审计仍未完成；INIT-04/Stage-0 仍有组合 E2E 和 lifecycle 差异；PR #19 的 173 路径最新基线逐行 currentization 未完成。
- PR #20 是测试连续性/原因分类，不是现场 ValueError 根因修复。PR #21 仍 Open/Unmerged，只有 test-only delta，未经批准不合并。

### 当前唯一优先工作队列
1. #4029 Test Escape Review：复用既有原始日志；完成 APK SHA、完整消息时间线、现场规模 known-bad red / corrected green 与强制 CI gate。
2. Rescue2 认证一致性：关联 Android 发送端与 Rescue2 接收端同一 datagram、字段摘要和 HMAC 重算摘要；不得放宽认证或改分片尺寸。
3. CI/双 AVD 矩阵：只补缺，复用已有通过证据；明确 SHA、skipped、artifact/XML。
4. 前置门槛满足后做阶段性真机；最后按 POSIX → Windows server2 → Windows Listener 处理 PR #19 跨平台候选。

WS-ARCH Python Listener 保持 PAUSED；其 12/26 成果为静态审计，不授权实施。Stage-0 仍 IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT。

本节只更新状态与恢复入口，不授权 runtime/test/workflow 修改、PR merge、生产晋级、APK 安装、部署或设备操作。


## 当前工作队列校准（2026-12-26）

此前“当前唯一优先工作队列”中将 #4029 排第一的顺序已被用户最新决定取代。当前执行顺序如下：

1. **F50 已完成（CI_VERIFIED / AVD_VERIFIED）**：CI Run 51901351299（Integration runtime baseline 43938e777c6c56c414f623357f9ff163e307243c）与 E4 Gate 1 Run 51905571090（HEAD 9c36de33b75b7caafd31d68b324ea22406a79f4c）均成功；不等同 DEVICE_VERIFIED/生产发布，不重复跑已通过验收。
2. **P0 Primary Listener 后续切片**：继续 F51 failure accounting 与 F46/F47/F07 生命周期恢复依赖审查；先核对当前 Integration 基线、状态 owner、generation/lease 竞态和测试 seam，形成可独立验收的最小切片。F48 依赖完整 PathPlan/Admission，后置。
3. **分支功能收敛**：基于已登记的 44 分支谱系和六组专题审计，按独有功能增量推进；每个切片单独记录依赖、适配、测试、CI、AVD 和处置，不整分支吸收。
4. **独立测试候选**：F60/F61 不与 runtime 混批；F61 补 G-M26 后再评估，PR #21 需独立批准。
5. **Stage-0 / Cross-Platform**：PR #19 173 路径 currentization、U28/U39、Python recovery worker 和三服务 E2E 作为长期阶段性工作；WS-ARCH 继续 PAUSED，Stage-0 未 Exit。

#4029 与 Rescue2 认证问题仍需有序解决，但不再作为当前主线收敛的前置阻塞项。不得因本队列校准而放宽认证、改分片尺寸或跳过安全证据。所有 runtime/test/workflow 修改、PR merge、生产同步、APK 安装、部署和设备操作仍受各专题明确授权边界约束。


## P0 Primary Listener currentization update（2026-12-26）

- 最新只读对照：Integration HEAD 0e6ef033aebc4ecd0221542e947ae516830336de，TrackingService Blob fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104；P0 HEAD 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648，TrackingService Blob 42b94d5f778d8e567b11dfa28399823b935f502e；merge-base 74cce04635644a6e783254684bf1a93cfd835304，P0 ahead 146 / behind 1382。
- 当前 Integration 仍缺 F51 pre-cleanup stop-intent snapshot，且在 cleanup revoke 后才检查 stop flag；F07 仍使用匿名 Handler delayed callback；F46/F47 的 start failure / pre-start generation handoff 恢复路径不完整。
- P0 候选包含这些增量和 12 项 Python 静态契约检查，但没有找到覆盖上述 lifecycle races 的确定性 Java 运行时测试。Backoff Java 测试只验证延迟算法。
- 处置：REVIEWED / ADAPTATION_REQUIRED。下一步是建立 F51/F46/F47/F07 动态竞态测试矩阵并核对 F50 exact-owner MulticastLock 兼容性；不整分支吸收，不覆盖 TrackingService，不开始未授权 runtime 修改。

## 2026-12-26 currentization — Primary Listener test seam

- Test-seam scaffold: CI_VERIFIED / DUAL_AVD_REGRESSION_VERIFIED. Integration Build Run `51908033563` passed 10/10 jobs; unit report: 663 tests, 0 failures/errors/skips, including 4/4 new seam tests. E4 Gate 1 Run `51907829261` passed; production ROLE_READY/durable ACK, N1 Wi-Fi recovery, N2 callback storm, and independent AVD UDP/long-message smoke passed.
- This is test infrastructure evidence only, not F51/F46/F47/F07 runtime closure. The race behaviors remain open and must not be described as fixed.
- Integration evidence detail and artifact IDs are maintained in `docs/repair-reviews/DEVICE_FINDER_F51_F46_F47_F07_CURRENTIZATION_20261226.md` on `integration/device-finder-mainline`.
- No production runtime source, branch sync, merge, install or deployment was performed.


## 1298. Current queue refresh after F51/F07 closeout — 2026-12-26

**Current next priority: selective branch feature convergence.** This supersedes the previous queue entry's statement that F51/F07 lifecycle review remained open.

### Closed on Integration

- F50 exact-owner MulticastLock release semantics remain preserved.
- F46/F47 listener startup failure recovery and generation handoff: closed on Integration.
- F51 Primary Listener failure accounting, pre-cleanup stop snapshot, exact-owner stale-finalizer protection: closed on Integration.
- F07 single replaceable primary retry callback, callback identity, cancellation and admission/publication races: closed on Integration.

Final tested Integration code HEAD: `2ac6c09c207bef39ed3cccc89eebaa41d57e8455`.

Evidence: Build Run #4656 (`51926678975`) 10/10 jobs success; 682 Android unit tests and 636 Python contract tests pass; dual-AVD direct UDP and API 30 process/SQLite isolation pass; standalone E4 Gate 1 Run #150 (`51926679044`) passes production delivery/durable ACK, N1 Wi-Fi loss/recovery, and N2 three-cycle callback burst. See the Integration closeout in `docs/repair-reviews/DEVICE_FINDER_F51_F46_F47_F07_CURRENTIZATION_20261226.md` §12.

### Next batch rules

1. Refresh the 44-branch inventory and Git ancestry/merge-base relationships before opening source files.
2. Prefer later, more integrated descendants when they fully inherit earlier work; inspect only incremental differences and avoid re-auditing inherited code.
3. Select one independent, not-yet-absorbed, dependency-closed feature slice. Small/focused branches are a default ordering heuristic, not an absolute rule.
4. Adapt selectively into `integration/device-finder-mainline`; do not merge whole feature branches or create speculative branch sprawl.
5. For each absorbed slice, record dependencies, adaptation cost, tests, CI terminal status, dual-AVD evidence, and sensing/energy implications before closing the batch.

#4029/Rescue2 remain independent later tracks under the prior user priority correction. F60/F61 remain separate. Stage-0/Armbian is not the default high-frequency validation path; retain it for its documented final-smoke role. No production runtime promotion is authorized by this queue refresh.


## 1299. Integration F02 Primary Admission closeout — 2026-12-26

**Integration only; no production runtime promotion.** Final tested Integration HEAD `7714233479a1bffafa74f63fbaf60b3b2e076f89`.

- F02 complete PathPlan / Primary Admission is closed. Readiness is published only after a complete Path Lifecycle snapshot; modern Listener admission requires a concrete planned primary and usable fingerprint; verified API21–22 legacy Wi-Fi fallback remains.
- Build #4658 (`51930618638`) 10/10 jobs success; 689 Android tests / 0 failures / 0 errors / 0 skipped; Python 639 tests pass. Dual-AVD direct UDP and API30 process/SQLite isolation pass. E4 Gate 1 #151 (`51930163000`) passes on the same production TrackingService Blob.
- Cost: 7 code/test files +192/-8; runtime +37/-3 plus one pure policy class. No new dependency, worker, timer, polling or scan. No idle-power measurement.
- Production runtime untouched; no merge/PR/deploy/APK install/real-device validation.

**Next:** optional AP ambiguity preservation in `LanTransferPathSet`, then F48 event-driven wake for an absent Primary Listener. #4029/Rescue2, F60/F61 and Stage-0 remain separate/later tracks.


## 1300. Optional AP ambiguity preservation — Integration closeout (2026-12-26)

**Closed on Integration only.** Final tested SHA `096304116174fda58b6045943db47a84204f9926`.

- Ambiguous optional unrepresented AP candidates no longer discard validated Android Network/STA paths; without a verified Android path, ambiguity remains fail-closed. Cellular/VPN-only inputs cannot create LAN paths.
- Two files, +31/-4; 12 `LanTransferPathSetTest` cases pass.
- Build #4659 (`51931712460`) 10/10 jobs success; Android 691/0/0/0; Python 639 tests. Dual-AVD direct UDP, API30 process/SQLite isolation and E4 Gate 1 #152 (`51931712342`) pass.
- No TrackingService change, dependency, worker, timer, polling or scan. No idle-power measurement.
- Production runtime untouched; no merge/deploy/install/real-device validation.

**Next:** F48 event-driven absent-primary wake, preserving F02 readiness and F50/F51/F07 lifecycle ownership.


## 1301. F48 absent-primary event wake — Integration closeout (2026-12-26)

**Closed on Integration only.** Final tested tree SHA `9ae0754b390a6b61a4a3ffb1cbba482048b58d4c`.

- Unchanged-fingerprint Wi-Fi refresh, hotspot/tethering and explicit user-refresh events can wake an absent Primary after a complete non-empty PathPlan is published.
- F02 readiness and concrete-primary checks remain mandatory. Existing F07 pending retry callback identity/deadline cannot be bypassed by event wake; already-listening state is a no-op.
- Build #4661 (`51933431803`) 10/10 jobs success; Android 694/0/0/0; Python 642 tests pass. Dual-AVD direct UDP, API30 process/SQLite isolation and E4 Gate 1 #153 (`51932946073`) pass.
- Cost: 3 files +163/-15; runtime +31/-4. No new timer, polling, scan, worker, scheduler, socket or MulticastLock. No idle-power measurement.
- Production runtime untouched; no merge/deploy/install/real-device validation.

**Next:** F49 HTTP/report failure must not wake the independent LAN UDP Primary Listener. Remove only that unrelated trigger while preserving report/config retry.


## 1302. F49 HTTP/report and LAN Listener decoupling — already satisfied (2026-12-26)

**Closed as existing Integration behavior; no runtime patch.** Final tested tree SHA 2df36a3a973fa0131649585c31edc9ae13105136.

- sendReport() contains no triggerRescueListener(); report retry, fetchRemoteConfig() and scheduleNextReport() remain.
- One Python source-contract test added (+11 lines). Build #4662: 9 success, Android Build skipped by change detection; Python 643 tests pass; dual-AVD direct UDP and API30 process/SQLite isolation pass.
- Android unit tests and Gate 1 evidence remain valid from #4661/#153 on the identical runtime Blob.
- No runtime code cost, new listener/socket/worker/timer/polling/scan or energy change.

**Next:** audit F60 ZL03 Batch A Store race test-only candidate. F61 PR #21 requires G-M26 and separate approval.


## 1303. Integration F60/F61/F62 closeout and Production non-promotion status — 2026-12-26

This register records Integration evidence; it does **not** authorize or imply Production runtime absorption.

- **F60** closed test-only on Integration SHA `1a05bd5acab04a2133bc43f5a2c20a8e1a883a37`, Build #4666 / Run `51939473037` success. Store runtime Blob unchanged; the persisted attempt timestamp assertion was strengthened to correspond to the current reservation.
- **F61 / G-M26** isolated evidence gate passed on SHA `51cc84666e392b1f69bf3fdddff6941dfff93196`, Build #4668 / Run `51941245697` (9 success, one path-gated Android build skipped). Python 643 pass/1 skip. Distinct invalid ID: no UDP response, no Inbox row; following valid fragment: ACKs and persistence succeed. PR #21 remains OPEN/unmerged and requires separate explicit approval; its own branch still lacks these assertions.
- **F62** selectively fixes the Peer×Path route admission vs one-row-per-peer SQLite compatibility-marker CAS race on Integration SHA `e45bb4f71e8c75fd9eae148de718e7f8ce100f1f`. Build #4671 / Run `51943406705` 10/10 success; Android 697 pass, Python 644 pass/1 skip, Debug/Release builds, API30 E4 process/SQLite and dual-AVD direct UDP pass. E4 Gate 1 #155 rerun attempt 2 passed and confirmed long-message delivery, receiver restart recovery and ACK-after-lease-revoke behavior.
- F62 source lineage: `test/lan-multipath-unified-repair-20261213` B→C→D descendant; only the narrow route-admission behavior was extracted. No branch-wide merge. SQLite marker failure now withholds only peer-wide compatibility-cache promotion if the exact Peer×Path route and ingress remain current; stale ingress/path still blocks challenge-waiter release.
- Cost/energy: 4 files, +212/-19; no new production thread/scheduler/timer/polling/scan/listener/socket/multicast-lock/idle-network behavior. No idle-power measurement.

**Production boundary:** no runtime code merge, deployment, APK installation or real-device operation. Next work remains ancestry-first selective candidate convergence on Integration; Production promotion requires a separate explicit decision and acceptance gate.


## 1304. Integration F63 outbound suppression / reverse ACK ingress closeout — 2026-12-26

This register is a governance/status entry, not a runtime absorption authorization.

- F63 final tested Integration SHA `6ee1609e80f6442f99662c5cbf9f6e86df29ac71`; Build #4683 / Run `51949133173` completed 10/10 jobs success. Android 703 pass, Python 646 pass/1 skip, Debug/Release builds, API30 process/SQLite and dual-AVD UDP smoke passed. E4 Gate 1 #162 / Run `51949133215` passed.
- F63 exact Peer×Path send failure handling suppresses a route from outbound selection but retains it for authenticated reverse ACK ingress. The cached-endpoint single-listener fallback cannot bypass suppression. Partial sends preserve route authority; reauthentication restores outbound eligibility; stale failure cannot suppress a replacement route.
- Natural discovery, two 2700-character deliveries, fragment-restart recovery (8 ACKs; bitmap 111111111), and ACK-after-lease-revoke all passed E4 Gate 1. The old Socket/Path were confirmed non-current when the ACK committed.
- Cost/energy: 11 files, +386/-13; runtime +102/-9, tests/contracts +284/-4. No new periodic resource/activity; no idle-power measurement.

**Production boundary:** no runtime merge, deployment, APK installation or real-device operation. F61 PR #21 remains OPEN/unmerged pending separate approval. Production promotion requires its own explicit gate.


## 1305. Integration F65 LAN Listener readiness closeout and next Core audit — 2026-12-26

- **Status:** F65 `CLOSED_WITH_EVIDENCE` on Integration only; no Production promotion.
- **Exact evidence:** tested SHA `b7edfa6a009db60182589364add7c4ff00b05dfb`; Build #4698 / Run `51955451274`, 10/10 Jobs success; Android 705 tests / 0 failures / 0 errors / 0 skipped; Debug and slim Release build, API30 process/SQLite and dual-AVD UDP smoke passed. E4 Gate 1 #167 / Run `51954664032` passed on runtime SHA `c053fa7dd434ec3d75ff34ebe16e531e031db916`.
- **Implementation cost:** 2 runtime files +145/-0; 3 test files +85/-2. Separate LAN ingress state is persisted on state transitions and fenced by current Listener owner/generation. No protocol/schema/dependency/workflow changes or new periodic/runtime resource.
- **Energy boundary:** event-driven state writes only; no added polling, timer, scan, network traffic, worker, Listener, Socket, WakeLock or MulticastLock lifetime. No idle-power measurement.
- **Production boundary:** Production HEAD `441f4edb8390b8ad83a3cf32fb1a35ec123c9e69` unchanged; no runtime merge, PR, deploy, install or real-device validation.
- **F66:** explicitly authorized by user on 2026-12-26; implementation in progress on `fix/f66-core-startup-readiness-20261226`, PR #22 open/unmerged against Integration. Code/test checkpoint `b65e0823d06025a1ca866a0769cd9f75849dce3d`; Integration base `50209af457d1a067091b8b0de60d6cded8f9d71e`; +198/-3 TrackingService and +263 new test lines. Core readiness, foreground-first persistence, process-wide owner/write lock, two-attempt per-Service retry budget and selfHeal coalescing implemented. Exact-head Build APK and E4 Gate 1 are pending; do not close or promote until terminal CI and dual-AVD evidence is reviewed. Production runtime unchanged.


## 1311. 44-branch convergence programme — cross-branch plan pointer (2026-12-27)

- **Programme ID:** `DF-44-CONVERGENCE-2026-12-27`.
- **Status:** `PLANNED / READY_TO_RESUME`; this is a plan, not a claim that Pass B, absorption, or branch convergence is complete.
- **Execution authority:** Integration `integration/device-finder-mainline` is the sole day-to-day absorption line. Production `feature/lan-p2p-v2-only` remains the global governance and authorization authority.
- **Canonical execution plan:** `shua00/rebackmyphone3` → `integration/device-finder-mainline:docs/repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md`.
- **Audit basis:** Integration `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md` (Pass A complete; Pass B feature currentization pending), plus the existing convergence map and cumulative audit ledger. The 44-branch plan explicitly reuses prior completed reviews and the 173/173 PR #19 inventory.
- **Batch sequence:** BC-01 RS/CH security; BC-02 PR #21 fragment positive-path assertion reconciliation; BC-03 P0 static contract mapping; BC-04 Fragment Build Observability; BC-05 PR #17 residual reconciliation; BC-06 U28; BC-07 U39 then Python Recovery Worker; BC-08 three-service E2E then shutdown; BC-09 final 44-branch disposition and cold-start rehearsal.
- **No identifier reuse:** Integration F62/F63 are already closed Peer×Path feature slices. Cross-Platform E2E and Python Recovery Worker must not reuse those IDs; descriptive names remain until the authoritative ledger allocates unique identifiers.
- **Next single action:** resume with live BC-01 F54/F56/F57/F55 source/current Blob reconciliation. No implementation is authorized by this plan alone.
- **Completion semantics:** Branch Convergence Complete means all live branches and meaningful unique feature deltas have explicit dispositions, approved Integration slices have terminal CI evidence, and no unexplained residual remains. It does not mean every branch is merged or every feature is absorbed.
- **Production boundary:** no Production runtime modification, promotion, merge, deployment, APK installation, service restart, branch deletion or device test is authorized by this programme entry. Any Production promotion remains a separate explicit user decision.
- **Cold-start route:** `NEW_SESSION_RESUME_PROMPT.md` now points to this Integration plan when this programme is the selected task; follow the dual-branch recovery sequence and refresh live GitHub facts before resuming.


## 1312. Post-absorption audit and field issue second pass — 2026-12-27

- **Programme ID:** `DF-44-CONVERGENCE-2026-12-27`, downstream phase `BC-10`.
- **Canonical procedure:** Integration `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md` §8; Integration continuation `docs/repair-reviews/DEVICE_FINDER_CONTINUATION_20261227.md`.
- **Sequence:** BC-10 follows BC-09 branch convergence closeout unless the user explicitly reprioritizes a P0 safety/reliability issue. Existing WS-AUDIT/WS-FIELD work remains tracked and is not erased or downgraded while waiting.
- **BC-10A:** issue-by-issue current-baseline recheck of third-party U-01–U-38 and AUDIT-001–004; recover original materials and preserve PAUSE-007 provenance/integrity gate.
- **BC-10B:** issue-by-issue current-baseline recheck of PHONE-ISSUE-0001/#4029, LT-01–LT-24, ZTE long-message/Rescue2 ValueError evidence, E4/E5 and recorded ZTE/Note8/Redmi field feedback.
- **No automatic closure:** branch absorption, source supersession, CI green or AVD success never auto-closes a third-party finding or field issue. Unknown root cause stays UNKNOWN; physical-device-only findings require authorized physical-device evidence.
- **Separate milestones:** `BRANCH_CONVERGENCE_COMPLETE`, `AUDIT_RECHECK_COMPLETE`, `FIELD_ISSUE_CLOSURE_COMPLETE`, and `DEVICE_VERIFICATION_COMPLETE` are distinct statuses.
- **Details and required issue fields:** see canonical plan §8. Every finding must retain original IDs/evidence/hash and map to current Integration commit/Blob, exact tests/CI, device evidence tier, residual risk, energy/resource assessment and final disposition/deferral gate.


## 1313. WS-ARCH bounded G0/G1 architecture audit — 2026-12-27

- **Decision/Audit:** DEC-20261227-001 / ARCH-G0G1-20261227-01; governance event GOV-2026-12-27-01.
- **Status:** bounded G0/G1 static architecture review complete; dynamic validation pending. WS-ARCH remains PAUSED under the Stage-0 → Design Freeze → Implementation gate; this documentation/audit slice does not resume the full workstream.
- **Canonical technical record:** docs/repair-reviews/DEVICE_FINDER_LAN_P2P_G0_G1_ARCHITECTURE_AUDIT_20261227.md.
- **Code baselines:** Production 22ca1da4d741045a8cc9ce944edd8d7fc655ecda; Integration 2489db78f2279d075d5f8b7f24f8a0b2198b774c.
- **G0 result:** current Android Path/Listener/Peer×Path/Chat and adjacent File Transfer boundaries are mapped; Python shared core/network-path adapter and three service wrappers are mapped. Existing architecture docs remain primary; the new report records current implementation gaps and cross-module constraints.
- **G1 result:** TrackingService remains the Android Service composition root but still contains substantial LAN Chat/Transfer orchestration state. Do not rewrite it now. After BC-06F, consider one seam at a time: Path/Listener orchestration, Peer discovery/control, then Chat delivery. Keep File Transfer separate.
- **Blocking findings:** Android exact RouteBinding final check and route mutation must share Path Write Gate; Python fixed-target unicast must use current route token + path-bound send; ACK source must not write last-sent provenance.
- **Resource observations:** Python per-datagram interface enumeration is active traffic cost; 1-second worker Event waits are idle-wakeup cost tracked by BC-07B. No physical energy measurement.
- **Next:** reconcile BC-06C/D/E contracts against the report, then resume BC-06C. No Stage-0 exit, protocol change, Production runtime change, PR merge, deployment or device action is implied.

## 1314. BC-06 cross-module contract calibration（2026-12-27）

- Decision/Audit: DEC-20261227-001 / ARCH-G0G1-20261227-01; governance event GOV-2026-12-27-02.
- Canonical detailed contract: Integration docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md §13; Production G0/G1 audit §11.
- Android: exact RouteBinding + expiry check inside existing Path Gate; route publish/suppression under Path Write Gate; pure Registry reads.
- Python: reuse existing target Path-token columns; cover all initial/recovery/continuation fixed-target send paths in server2/rescue2/chat; remove endpoint-only and fallback_addr authorization; use path-bound UDP send. Broadcast egress also binds explicit local Path but remains separate from unicast Route authorization.
- ACK: split ACK ingress provenance from local successful-send evidence; preserve first-window broadcast ACK admission.
- Transaction: retain max-eight-fragment bounded BEGIN IMMEDIATE flight as current baseline; measure lock/ACK latency before a separate revision.
- BC-06C remains OPEN. Schema validator/test gaps and exact-SHA Run #4749 failures are documented; no tests/CI run in this calibration.
- WS-ARCH remains PAUSED under the full Stage-0 → Design Freeze → Implementation gate. No runtime code or Production promotion.


## 1315. Run #4749 failure baseline triage（2026-12-27）

- Decision/Audit: DEC-20261227-001 / ARCH-G0G1-20261227-01; governance event GOV-2026-12-27-03.
- Run #4749 / 52035518822: 12 jobs terminal; 10 success, Python failure, APK build skipped. Python job 160891892121: 673 tests, 23 failures, 15 errors, 1 skipped.
- Canonical failure taxonomy: Production G0/G1 audit §12; Integration BC-06 design §14.
- Main stale test categories: old lan_peers route-column assertions; sendto source anchors after path-bound ingress; missing send_datagram_on_path in AST test namespace; active-route fixtures that omit ingress Path/challenge; suspect/no-lease expectations; subprocess _record_peer/record_peer mismatch; loopback tests without test-only Path injection.
- Real defect to fix: retry endpoint-change query reads last_endpoint, which ACK processing overwrites; use last_attempt_endpoint and separate ACK ingress provenance.
- Next: one consolidated Integration-only BC-06C schema/test-fixture batch; exact-SHA Python and full Actions rerun. No Production runtime/device action.


## 1316. BC-06C Integration closeout and promotion boundary — 2026-12-27

- Integration code SHA 605b678505c031409d24fd06636c66c278ad7f26; Actions Run #4756 / ID 52054207601 completed success: 12 jobs terminal, 11 SUCCESS, APK build SKIPPED by change detection; Python 680 tests / 1 skipped / passed.
- Windows socket binding, Ubuntu/Windows three-node simulators, Rescue2 reference models, RS/CH minimal packages, Android E4 process/SQLite isolation, and dual-AVD direct UDP topology smoke passed.
- BC-06C status: complete on Integration only. Runtime fixes: interface snapshot address accepted by Path/challenge validation; active fixed-target loads exclude exhausted attempts and nondispatchable outbox states. Regression coverage includes schema rollback/business-row/cache preservation, future schema refusal, route-version A→B→A monotonicity, same-binding no-renewal and endpoint-change retry provenance.
- No new production threads/timers/polling/scans/sockets/multicast locks/workers. Dispatch query work is not idle work; query cost is unmeasured. No wire protocol/schema version change.
- Production runtime remains at efc1d93ea0cb409276efcf5757c15ccf315dd304; PR #17/#19 Draft/Open/Unmerged. No merge/deployment/device operation. OEM field and Armbian evidence remain outstanding.
- Next: BC-06D RecoverySnapshot/CAS/final path-bound dispatch, subject to separate authorization. This section supersedes the BC-06C OPEN next-action in §1315; prior CI failures remain historical evidence.


## 1317. BC-06D design audit and implementation boundary — 2026-12-27

- Status: BC-06D Integration runtime complete and CI verified; Production runtime remains untouched/unpromoted.
- Audited Integration runtime SHA 605b678505c031409d24fd06636c66c278ad7f26; docs head e51b108a7b442f9d33dcdd732f36ec23a3910dec.
- Pre-implementation audit baseline findings: mutable/incoherent loaders; Path token discarded; fallback_addr remained; no final Route/target CAS; sendto() fixed-target egress; Path-token columns unused; no single max-eight BEGIN IMMEDIATE flight; split ACK prevalidation/persistence without ingress Path evidence; endpoint-only discovery broadcast. These were addressed by the Integration implementation closeout below.
- Corrected fact: fragment ACK writes last_ack_at/last_endpoint, not last_sent_endpoint; successful send writes endpoint-only last_sent_endpoint.
- Recommended frozen one-target RecoverySnapshot + coherent read; final exact Route/Path/lease/Outbox/target/backoff/latest-bitmap CAS; one retry charge per max-eight flight; Path-bound send_datagram_on_path() for unicast and explicit-interface broadcast; no fallback.
- **User decision: APPROVED latest-successful-egress single-slot policy.** No historical egress ledger/table. Known-target ACK must match authenticated remote endpoint + OS-derived ingress Path fingerprint against the latest successful-egress slot. A later successful Path B send overwrites Path A; a late A ACK is rejected and may cause benign retransmission over a fresh current route. A failed datagram does not overwrite the slot; earlier successful datagrams in a partially failed flight remain the latest slot. ACK ingress, attempt and successful-egress facts remain separate. Details: Integration architecture §§13.3, 16.5–16.6.
- At the time of the audit, no code/schema/wire/Production/device change had been made and runtime implementation had not started; the subsequent Integration-only implementation and CI closeout are recorded below and in GOV-2026-12-27-07.

- **Integration implementation closeout (2026-12-27):** BC-06D runtime is complete on Integration tested head `ee304613713c42d6e55be67a2cb1104f21b3dde9`; Run #4765 / ID `52060577896` overall success. Production runtime remains untouched/unpromoted.
- Evidence: Python 686 passed / 1 skipped; Windows/Linux SQLite concurrency and socket binding tests passed; three-node, Rescue2 reference model and RS/CH minimal packages passed on Windows/Linux; Android E4 process isolation and dual-AVD UDP smoke passed; APK build skipped by change detection.
- Measured synthetic lock metrics (writer-hold proxy / ACK wait / Route-update wait, ms): Linux 163.49 / 344.65 / 254.67; Windows 176.30 / 252.81 / 292.56. Not production latency or idle-energy evidence.
- No Production runtime, PR merge, deployment, APK/device/Armbian operation. BC-06E requires separate audit and authorization; BC-06F remains open.

## 1318. BC-06E Android final RouteBinding Gate source audit — 2026-12-27

- Status: audit complete; runtime implementation NOT STARTED. Integration baseline HEAD `3f9ca7dc75e7fdcb297ae166c846c77eaf22207b`; canonical details in Integration architecture §16.7.
- Confirmed gaps: final sender has no RouteBinding input; target check is outside Path Gate; non-null helper ignores intended peer/endpoint and outbound suppression; expiry is not checked by current-binding helpers; authenticated route publication and dispatch suppression bypass Path Write Gate; Registry reads mutate by pruning; cached endpoint branch can dispatch without exact binding.
- Implementation contract: exact binding/peer/packet destination + exact Listener/socket/generation/PathVersion/Owner + not suppressed + unexpired inside existing Path Read Gate immediately before send; route publication/suppression under Path Write Gate; side-effect-free reads; no-binding endpoint challenge-only.
- Preserve target ACK gate and narrow ACK receipt semantics. No SQLite/network/encoding/waits/log-heavy work in Path Gate; no new runtime resources.
- Attempt accounting: a pre-send `markAttempt()` may remain charged if a later Path-Gate check rejects the send. Keep SQLite outside Path Gate; any rollback is separate scope.
- Required route-replacement barriers, wrong-target/endpoint, expiry/suppression, read purity, no-binding no-send, real Path-A→Path-B and fragment/ACK continuation tests are recorded in Integration architecture §16.7.
- Audit only; no Integration or Production runtime, schema, wire, PR, APK, deployment or device changes. BC-06E runtime requires separate explicit authorization; BC-06F remains open.


## 1319. BC-06E Android final RouteBinding Gate — Integration implementation cross-map — 2026-12-27

- **Status:** COMPLETE on Integration only; Production runtime remains untouched/unpromoted. Historical §1318 records the source-audit state at its earlier baseline and is superseded by this closeout.
- **Tested Integration code/test SHA:** `b3657f7985cd400f86cf42558e3f63f43cc8514f`; exact-head Build Run #52079858428 completed with 14/14 jobs success.
- **Evidence:** Android 718/718 tests, 104 suites, 0 failures/errors/skips; Python 686 passed / 1 skipped; Debug/slim Release APK builds; Windows socket binding; Windows/Linux three-node, Rescue2 and RS/CH jobs; Windows/Linux BC-06D contention; Android E4 process/SQLite isolation and dual-AVD direct UDP topology passed.
- **Gate 1:** Run #52066769081 success on parent SHA `2fb65ff9ca12694bc24237a64ea8b87485c1a8fd`. Final SHA adds only a test file under `app/src/test/**`, excluded from Gate 1 trigger; production Android sources are identical. Record as runtime-source-equivalent, not exact full-SHA Gate 1.
- **Runtime contract:** exact Peer×Path RouteBinding, peer and endpoint validated immediately before fixed-target send inside Path Read Gate; route publication/suppression under Path Write Gate; side-effect-free Registry reads; no-binding endpoint challenge-only. Existing ACK gate/receipt and real Path-A→Path-B production fallback preserved.
- **Resource boundary:** no new production idle-work primitive; no near-zero-energy claim. Attempt reservation can remain charged if final Path-Gate admission rejects a stale binding; SQLite stays outside the gate.
- **Production:** no runtime blob changed; PR #17/#19 remain Draft/Open/Unmerged; no merge, deployment, APK/device/Armbian operation. OEM field evidence remains outstanding.
- **Next:** BC-06F cross-platform race/closeout and audit/field cross-map; U28 remains OPEN.


## 1320. BC-06F Integration cross-platform closeout and U28 audit/field cross-map — 2026-12-27

- **Status:** BC-06F COMPLETE on Integration only. U28 recovery-authorization finding CLOSED on Integration at code/CI layer. U01 PARTIALLY_FIXED / ART_VALIDATION_OPEN. U30 six-type shared test asset adopted.
- **Exact tested Integration HEAD:** `0eb79f960a584c5a3b7b9048c848d745f92f14e0`; Run #52087552403, 14/14 jobs SUCCESS.
- **Evidence:** Android 105 suites/720 tests/0 failures/errors/skips; Python 688 passed/1 skipped (Ubuntu); Windows/Linux three-node simulator 57/57 each; BC-06D contention tests 2/2 each; Windows socket binding; Rescue2 reference models and RS/CH packages; Debug/slim Release APK builds; E4 process/SQLite isolation; exact-HEAD dual-AVD direct UDP smoke.
- **E4 Gate 1:** Run #52085010794 passed on parent SHA `cd9650f19ec10646e75cd982db4a12c8bea0022d`. Only later delta is ADB timeout wrapper in build workflow, so production/runtime/test sources are source-equivalent; do not call it exact full-HEAD Gate 1. Logs show two 2700-character production deliveries, full ACK bitmaps, receiver restart recovery, durable Inbox commit, Lease-revoke ACK, Wi-Fi loss/recovery and callback-burst success.
- **Protocol:** six v2 packet types share one fixture and exact wire/HMAC bytes; Java canonicalization now matches Python for slash and BMP/non-BMP key ordering. v1-tagged chat and legacy plaintext are rejected by the v2-only decoder. Android vector test is Robolectric, not ART API30/API35; U01 remains open for ART and edge-case tests.
- **U28 cross-map:** every fixed target is re-read as immutable RecoverySnapshot and final Route/Path/Lease/Outbox/target/retry/bitmap CAS is required before send. Stale outer due-peer/known-peer candidates cannot authorize egress. BC-07B worker lifecycle, U39 observation ordering and U08 peer-type behavior remain separate.
- **Field boundary:** the prior ZTE→Rescue2 final-ACK issue has no new field trace or installed-version identity in this batch and remains UNVERIFIED. No OEM/Armbian validation or device operation.
- **Resource/energy:** no new runtime worker/timer/poll/scan/socket/Listener/multicast/wake lock; no battery/idle measurement or near-zero-energy claim.
- **Non-actions:** Production runtime unchanged; PR #17/#19 remain Draft/Open/Unmerged; no merge, deployment, APK installation or physical-device operation.
## 76. BC-06 全局架构契约与后续 Service 重构边界（2026-12-27）

- **专题契约：** docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md；统一网络感知主文档保持总体架构权威。
- **架构不变量：** Peer identity 不等于 IP/endpoint；Peer×Path route 是唯一可信路由授权事实；OS ingress Path metadata 不进 wire；RecoverySnapshot 只是候选快照，最终发送重新验证 exact Route/Path/Lease/target/outbox/bitmap；ACK ingress、attempt 与 successful-egress provenance 分离。
- **Android：** Route publication/suppression/revoke 与 final sender check 使用既有 Path Write/Read Gate；Registry 读取无副作用；不在 Path Gate 内访问 SQLite。
- **Python：** fixed-target initial/retry/recovery/continuation 统一消费 Route token 并 path-bound send；保留单 datagram 或最多 8-fragment bounded flight 事务边界；禁止 endpoint-only/sendto fallback。
- **Path fallback：** 由真实 Path A 发送失败链触发，再验证 Path B；测试不得直接调用 fallback helper 代替真实链。
- **TrackingService：** 只承担服务生命周期与编排，不复制 Peer×Path Registry、Lease 或 final authorization；后续按 seam 渐进提取，不整体拆分类、不新建平行 Manager。
- **状态：** BC-06A–F COMPLETE on Integration（SHA 0eb79f960a584c5a3b7b9048c848d745f92f14e0 / Run #52087552403 14/14 SUCCESS）；Production runtime 未同步。U01 ART Run #52090413360 FAILED，仍 OPEN；OEM/现场/功耗验证未完成。
- **能耗审计：** BC-06 未新增常驻 worker/thread/timer/polling/scan/socket/listener/multicast/wake lock；ingress 时接口枚举属于 active-burst 成本，尚无 idle/battery/CPU 实测。
- 本次仅文档同步，无 runtime/test/workflow/schema/build 变更、无 PR merge、无部署/安装/真机操作。


## 77. Integration AVD 验收平台资产与演进索引（2026-12-27）

- **资产/主记录：** `AVD-PLATFORM-001`；Integration `docs/repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md`。
- **状态：** Integration 设计基线已建立；平台化实现尚未开始。Production 未同步测试代码或 workflow。
- **已有证据资产：** G0双AVD UDP拓扑、G1 TrackingService投递、N1/N2网络切换与callback burst、进程/SQLite隔离、U01 ART vectors及Debug E4 harness。
- **未关闭边界：** G1 `skipRouteBinding` 不能证明Peer×Path授权全链路；U01 ART #52090413360 FAILED/OPEN；OEM/真实无线/功耗未验证。
- **下一步：** Phase B 复用边界审计；其后按 Phase C–F 建设选择执行、共享harness、G1/G2故障恢复与API矩阵。Production runtime保持未同步。


## 78. Integration AVD Phase B 复用边界审计索引（2026-12-27）

- **主记录：** Integration `DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md §12`，资产 `AVD-PLATFORM-001`。
- **状态：** Phase B 静态审计完成；Phase C 选择执行实现待开始。Production 测试代码/workflow 未同步。
- **结论：** E4 场景入口已分离，但 Host workflow 仍是单 job、无 profile；U01 是独立 API30/35 单 AVD matrix；两个 workflow 的 androidTest path filters 有重叠触发。E4 Debug harness 保持领域专用，不泛化。
- **下一步：** Integration Phase C 受控 Scenario ID/Profile、依赖展开、dispatch选择和 path-trigger 映射；required Push/PR gate 不降低。
- **边界：** 仅治理文档索引；无 Production runtime/test/workflow/build/schema 修改或 CI/设备操作。

## 79. Integration AVD Phase C 场景选择实现索引（2026-12-27）

- **主记录：** Integration DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md §13；资产 AVD-PLATFORM-001。
- **状态：** Integration E4 profile smoke/delivery/network/full 与 U01 API target api30/api35/both 已实施；Push/PR 固定完整 gate；Actions 尚待终态，故不登记 Phase C 完成。
- **Production 隔离：** 仅治理索引更新；Production runtime/test/workflow/build/schema 未同步。
- **证据边界：** G1 skipRouteBinding、单 Guest process isolation、OEM/真实无线/能耗限制均保留。

## 1321. L3-B01 独立架构审计收尾与遗留项登记（2026-12-30）

- **治理事件：** GOV-2026-12-30-01。**审计状态：** REVIEW_PHASE_CLOSED_WITH_LIMITATIONS；不是工程缺陷全部关闭，也不是设备验收完成。
- **审计基线：** Integration 源码快照 `760615d1740aa4e4aa2b47c68bb42bc2ed28789b`。结论绑定该快照及报告所列证据范围，不自动代表后续 Integration HEAD 或生产运行时代码。
- **独立审计最终报告：** [L3-B01-FINAL-CLOSEOUT-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/L3-B01-FINAL-CLOSEOUT-20261230.md)。报告台账、Manifest 与审计仓库 README 已同步。
- **E1–E3：** 共享 `LanPathSet/Lifecycle` 已用于主要 Chat Listener 与 Transfer 资源刷新路径；旧 `LanTransferPathSelector` → `currentLanNetworkPath()` 链在审查的 app Java/Kotlin 生产源码范围内未发现活跃调用；`LanTransferPathSet` 未发现活跃生产消费者。`selectWifiLanNetwork()` 仍有指纹/兼容用途，不得一并视为死代码。以上不是跨语言、反射及整个仓库的绝对无引用证明。
- **E4：** Fingerprint Guard 与 Snapshot/Path Plan 有不同观察入口；五处调用点和缓存写/重置位置已核对。现有测试未直接覆盖所有 Guard/Snapshot/Listener 发布交错。竞态为合理风险模型，尚未证明实际错误发送或接收。
- **E5：** 固定目标发送、Path A 真实失败到 Path B、Listener/Lease 和 ACK Receipt 主链已核对。发现已证实的 Receipt 权限契约不一致：迟到但已准入的 ACK 在完成消息级持久化之外，仍可清理 Peer 级 probe/backoff/reservation 状态。没有证据表明它复活旧 Lease/RouteBinding 或造成错误路径投递。
- **九场景矩阵：** 单 Wi-Fi、Wi-Fi 切换、多非默认 Wi-Fi、STA+AP、Wi-Fi+VPN、local-only/AP-only、Path A→B、Generation/Lease revoke、Fingerprint/Snapshot 顺序均已登记证据等级；结构/loopback/AVD 证据不等于 OEM 真机验收。
- **能耗：** Transfer Discovery 活动期间每 15 秒 Beacon，接收 Socket 使用 1 秒 timeout；有周期网络活动和接收线程唤醒。未测 CPU/wakeup/battery/idle power，不得宣称 near-zero energy。
- **后续工程项（均 OPEN）：**
  1. R1 ACK Receipt 权限边界：分离消息 ACK 持久化与当前 Peer/Path discovery 状态更新；增加 Listener retired 后状态不变测试。
  2. R2 Fingerprint/Snapshot 并发：增加确定性 barrier 测试覆盖 stale Fingerprint、Snapshot publish、Listener bind/restart 与 send eligibility。
  3. R3 Discovery 资源成本：测量活动实例数、Beacon 数和 receive-timeout wakeup proxy；先测量再优化，不引入第二套 scheduler。
  4. R4 设备验收：STA/AP、VPN、漫游、AP-only、多接口及真实 Path A→B，绑定实际安装 APK SHA、拓扑和端到端日志。
- **范围与授权：** 本批仅只读审计和文档归档；未修改 runtime/test/workflow/schema/build，未触发 CI，未合并/部署/安装 APK，未操作服务或真机。生产运行时代码继续冻结。
- **下一工作线：** 按此前顺序，L3-B01 报告归档后进入 Code-Cost closeout；该工作仍需独立范围确认，不能据本条直接删除代码或实施 runtime 变更。


## 1322. Code-Cost-01 LAN Path 架构与兼容层成本审计（2026-12-30）

- **状态：** `BOUNDED_REVIEW_CLOSED_NO_CODE_CHANGE`。Integration 审计基线：`760615d1740aa4e4aa2b47c68bb42bc2ed28789b`（与 L3-B01 同一快照）。详细报告见独立审计仓库 [CODE-COST-01-CLOSEOUT-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/CODE-COST-01-CLOSEOUT-20261230.md)。
- **KEEP：** Snapshot、PathSet、Validator、Identity、Version、Generation Registry、Lifecycle、Resource Owner 分别承担观测、候选归一化、准入、逻辑身份、代际、发布与资源撤销职责，不建议为减少类数而合并。
- **候选 A：** 旧单路径 Selector 链在审查的 app Java/Kotlin 生产范围内无活跃入口；删除前须完成全 source/test/build/reflection 调用方盘点。明确保留仍活跃的 `selectWifiLanNetwork()`、`isConfirmedLocalLanPathUnavailable()`、Snapshot/Lifecycle 主链和 `currentLanPathSet()`。
- **候选 B：** `LanTransferPathSet` 为薄包装，审查范围内未见活跃生产消费者；先迁移其测试到公共 PathSet，再完成全调用方检查，才可删除。
- **IPv4 合并：** 多处广播计算与 PathSet overlap 有重复；统一基础算法前必须补齐 /31-/32、无效前缀、local candidate broadcast 和 CIDR overlap 边界测试，保留 Android Path 与 local candidate 不同准入契约。
- **兼容构造器：** Discovery 旧构造器、TCP Listener 固定 secret 构造器暂时保留，先盘点 API/test caller；当前 TrackingService 使用完整 Path/Owner 和 per-peer secret provider。
- **资源成本：** 每个活动 Path 可有 Discovery/TCP/Pairing 独立线程；TCP/Pairing worker pool 的核心线程在使用后可能保留到资源关闭；Discovery 每秒 timeout 检查、每 15 秒 Beacon。未做功耗实测，不宣称 near-zero energy；多路径资源计数和 wakeup proxy 待测。
- **后续：** caller inventory → IPv4 contract tests → exact-SHA CI。任何清理/重构均需独立明确授权。
- **本批边界：** 只读审计与文档；无 runtime/test/workflow/build/schema 修改、CI、合并、部署、APK 安装或设备操作；生产 runtime 不变。


## 1323. Code-Cost-02 全调用方盘点与测试迁移设计（2026-12-30）

- **状态：** `BOUNDED_READ_ONLY_INVENTORY_COMPLETE`；无代码变更。详细报告：[CODE-COST-02-CALLER-INVENTORY-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/CODE-COST-02-CALLER-INVENTORY-20261230.md)。
- **基线：** Integration HEAD `760615d1740aa4e4aa2b47c68bb42bc2ed28789b`，Tree `8adb341a7e8c5ef86ff037e01cf13409f797a1a9`；扫描 248 个 Java/Kotlin 文件及 18 个 build/workflow/Manifest 配置文件。结论受该范围约束。
- **Selector 链：** 旧 TrackingService helper 被 API23+ compatibility test 反射引用；迁移测试并完成最终全引用盘点前不得删除。SenderWorker.NetworkProvider 同名默认方法是独立接口，不随旧链删除。
- **PathSet wrapper：** 无观察到生产消费者；12 个 wrapper 测试及一个 snapshot sharing assertion 必须先迁移到 LanPathSet 直接语义并保留覆盖，再决定删除。
- **兼容构造器：** Discovery、TCP fixed-secret、Pairing 无 Owner 构造器分开处理；有测试用途者暂留，生产完整 Path/Owner/per-peer provider 构造器保留；外部 API 消费者仍是待核实项。
- **IPv4：** 补齐 /1,/10,/20,/24,/30,/31,/32、/0,/33、CIDR overlap、非八位对齐和 unsigned-octet 边界合同测试；保留 Android Path 与 local candidate 不同广播准入语义后再统一实现。
- **下一步建议（非授权）：** wrapper 测试迁移；旧 selector 兼容性测试迁移；IPv4 contract tests。每项独立小批次、明确授权、exact-SHA CI。
- **能耗：** 不引入额外 sensing/timer/scan/network/resource；无实测，不宣称 near-zero energy。
- **边界：** 只读审计/Markdown；未改 runtime/tests/build/workflow/schema，未触发 CI、未合并/部署/安装或操作设备；生产 runtime 冻结。



## 1324. Integration U02/U37、U09 与 U27 修复状态索引（2027-01-01）

- **当前结论：** 三项修复均已在 Integration 达到各自约定的代码/CI 关闭层级；本条不表示 Production 已吸收，也不表示真实设备验收完成。
- **U02/U37（R1-PY）：** commit `cf7ffe7e`；显式 IP 不再错误广播；Outbox 重试保留 display_name；U39 复核为不需生产代码修复。Run #5003 / `53067445386`：21 success、1 skipped、0 failures。
- **U09：** bounded log upload 解压输出 32 MiB；超限 413，损坏/截断 gzip 400。Run #5005 / `53068523455`：24 jobs complete、23 success、1 条件跳过、0 failures；Python 766 passed / 3 skipped。
- **U27：** 未知 session recovery control message 不再占用 ReplayGuard 容量；合法 recovery COMMIT 仍走持久凭据/receipt HMAC 验证。最终 Integration HEAD `ad612b650c5a3c8782a05e3d1c9f3f31173246c2`；Run `53073059173`：24/24 jobs complete、0 failures；Android unit 766 tests 全通过；Debug/Slim Release APK、双 AVD UDP topology、process/SQLite isolation、Windows BC-08A process E2E 通过。
- **U27 代码成本：** 相对起始父提交 `5f1067bd`，约 +88/-12（生产 +41/-5，测试 +47/-7）；无新增后台轮询/周期定时器/扫描/常驻网络资源。
- **边界：** active-session control message 的 ReplayGuard 顺序未被本修复全面重构；独立 E4 Gate 2 file-transfer 失败仍 OPEN。无 CPU/wakeup/battery 实测，无 near-zero-energy 或 OEM/真机通过声明。
- **Production 隔离：** Production runtime/tests/workflow/build/schema 未修改、未合并/部署/安装/重启/操作设备。详细证据以 Integration `docs/WORKSTREAM_REGISTER.md §1364` 为准。



## 1325. Integration Peer 观察序号竞争修复与 E4 Gate 1+2 状态（2027-01-01）

- **当前结论：** Peer route observation ordering fix 已在 Integration 实施并通过单元测试、完整 Build APK CI 与 E4 Gate 1+2 双 AVD API30 自动化验收；Production 未吸收。
- **Integration commit：** `2731ab7a8148a6210105d1ac0035b17131417557`。同 Peer/IP/port/network_scope 的较新 HELLO 不再阻断较新的有效 ACK；端点或 scope 变化仍拒绝旧挑战 ACK。
- **Build APK Run #5010 / `53075956915`：** 24/24 jobs success；768 Android unit tests、0 failures/errors/skips；Debug 与 Slim Release APK 构建和上传成功。
- **E4 Run #270 / `53075956896`：** 1/1 job success；G0/G1/N1/N2/G2 全部 passed。Gate 2 完成独立发现/配对、64 MiB/256 chunks TCP 传输、接收端进程重启恢复、SHA-256 验证和 Transfer OFF 后 Chat 收发。
- **代码成本：** 2 files，+61/-2；生产 +13/-2，测试 +48/-0；未新增后台 polling/timer/scan/listener/socket。
- **边界：** Integration API30 双 AVD 验收关闭不代表 OEM/真实设备全场景通过；无功耗测量，不作 near-zero-energy 声明。详细证据见 Integration `docs/WORKSTREAM_REGISTER.md §1365`。
- **Production 隔离：** Production branch `fd4947c0aa58127ff1e4ce8cd8bd55b33cd6438b` 的 runtime/tests/workflow/build/schema 未修改、未合并/部署/安装/重启/操作设备；此条仅记录状态，不构成 promotion 决策。



## 1326. Integration R4：U13/U14 严格 JSON 与 U01 ART 验证状态（2027-01-01）

- **当前结论：** R4 已在 Integration 完成约定范围实现与自动化验证；Production 未吸收、未发布。
- **Integration commits：** 实现 `4b6563e18d40f10ff5202ba1e7f2934225e940f7`；测试运行器兼容性修正 `d54d81ce1613fea65887b31d5efc94e0bf0f3716`。
- **修复范围：** U13 在 Python 与 Android 严格拒绝重复 JSON 键、非标准宽松语法、尾随内容及 NaN/Infinity；U14 最大 JSON 深度 16（根对象深度 1）；U01 ART API30/API35 协议向量验证。
- **CI 证据：** ART API30/API35 Run `53078407365` success；E4 双 AVD Gate 1+2 Run #272 / `53078407377` success；Build APK Run #5016 / `53079607137` attempt 2 conclusion success，23 jobs success、1 conditional skip、0 failures，Python 与 Android E4 smoke/process isolation jobs 通过。Build job 在该次运行中 skipped（无 Android 源码变化），不代表重新生成 APK。
- **失败透明度：** Run #5016 attempt 1 Windows P0-3 因诊断 JSON 文件为空而失败；单独重跑该 job 后通过，attempt 2 整体成功。此为既有测试稳定性观察，不归因于 R4 实现。
- **成本与能耗：** 实现提交 4 个文件，执行记录约 +332/-1；unittest 兼容性调整额外 +38/-34。未增加轮询/周期定时器/后台线程/网络扫描；无 CPU/wakeup/battery 实测，不作 near-zero-energy 声明。
- **验收边界：** R4 的代码/自动化验证层关闭，不代表 OEM/真实设备、热点/STA+AP、VPN、漫游、功耗或 Production release 验收。
- **Production 保护：** Production runtime/tests/workflow/build/schema 未修改或同步；无 PR merge、部署、APK 安装、服务重启或设备操作。详细记录见 Integration `docs/WORKSTREAM_REGISTER.md §1366`。


## 1327. Integration R5：U07/U16/U35 修复与验证状态（2027-01-01）

- **权威状态：** Integration R5 已完成约定范围实现与 CI 验证；R1–R5 完成，R6（U18、U31）待执行。本条仅为 Production 权威状态索引，不代表 Production 已吸收代码或作出发布决定。
- **Integration 最终 SHA：** `757a6c64d44c5cbb7309648c601c50350f9b2b55`；实现提交 `5b772bc6929d5fe4ea2b89dd99ec4122b211c782`，两次测试断言修正提交 `8997b6072149daf3fa4045aa6227388ff19b4eac`、`757a6c64d44c5cbb7309648c601c50350f9b2b55`。详细实施证据见 Integration `docs/WORKSTREAM_REGISTER.md §1367`。
- **U07：** Chat/Rescue2 worker stop、dispatcher close、listener join 共享 monotonic shutdown deadline，并按剩余时间推进；server2 生命周期未改。HTTP server 原生 shutdown/close 阻塞段不在严格总时限保证内。
- **U16：** `record_peer()` 区分业务拒绝与存储故障：正常输入/过期拒绝返回 `False`，DB 故障抛出 `LanP2PStorageError`。
- **U35：** Outbox retry schema 初始化增加线程安全缓存，按绝对路径与 device/inode 识别 DB；失败不缓存、文件替换失效；memory/URI DB 不缓存。
- **CI：** Build APK Run `53083827963` success：24 jobs complete，23 success、1 conditional skipped、0 failures；Python 776 tests 全通过，Windows/Ubuntu lifecycle/process checks、双 AVD UDP smoke、Android Debug process/SQLite isolation 通过。Build job 因无 Android 源码变化 conditional skipped，不代表新 APK build。
- **失败记录：** Run #5017、#5018 的 Python 失败均为测试静态导入断言/正则转义问题；最终修正后 Run `53083827963` 通过。失败历史保留，不能表述为首次即通过。
- **代码成本：** 相对 R5 基线 `ce826535` 至最终 SHA，5 files，+159/-28（净 +131）；生产源码 +74/-23，测试 +85/-5。
- **能耗/验收边界：** 未新增后台轮询、周期定时器、全局扫描、Listener/Socket 或常驻 worker；无 CPU/wakeup/battery 实测，不作 near-zero-energy 声明。CI/双 AVD 不代表 OEM/真实设备或现场功耗验收。
- **Production 保护：** Production runtime、tests、workflow、build/schema 未修改、未同步；未 merge、部署、安装 APK、重启服务或操作设备。此条不构成 Production promotion 授权。


## 1328. Integration R6：U18/U31 输入与日志出口加固状态（2027-01-01）

- **权威状态：** Integration R6 已完成约定范围实现与自动化验证；原定 R1–R6 六批完成。此条仅更新 Production 权威状态，不表示 Production 已吸收 Integration 代码、批准发布或完成现场验收。
- **Integration 最终 SHA：** `55bdebf2f782966d41df78bb6694c67f40465b4b`；主要实现 `136f7dbd8b71803086cc2d814788cdd236255f40`，补充 C0/C1 测试 `dee0a4ab3411dab93ed69698525e9f60e585ffe3`，测试断言修正 `55bdebf2f782966d41df78bb6694c67f40465b4b`。详细实施证据见 Integration `docs/WORKSTREAM_REGISTER.md §1368`。
- **U18：** Android/Python 的 message_id 统一拒绝空值、非法 Unicode scalar/UTF-8、C0、DEL、C1 控制字符；覆盖 chat.message、chat.ack、chat.fragment、chat.fragment.ack。保留 fragment 原有 128-byte 上限，不新增全局 message_id 长度限制。
- **U31：** 日志 tag/message 在进入内存快照、持久化队列及 Logcat 前净化；DEBUG Logcat 入口同步净化，文件编码层保留防御性净化。CR/LF 沿用短转义，其余 ISO control 转为可见 `\\uXXXX`。
- **CI/测试：** Run `53086493571` 24/24 jobs success、0 failures；Python 779 tests 全通过；Windows/Ubuntu process/lifecycle、U39 order、Android 双 AVD UDP smoke、Debug process/SQLite isolation 通过。该 Run 实际完成 `testDebugUnitTest`、Debug APK 与 Slim Release APK 构建并上传。E4 Gate 1+2 Run `53084879407` success；ART API30/API35 Run `53084879427` success。
- **失败透明记录：** 初次 Build Run `53084879409` 有两项 FileLoggerTest 失败：行尾换行断言已修正；pending queue 内存上限测试最终完整 Build Run 通过但未确定首次失败根因，保留测试稳定性观察。不得把初次失败抹去，也不应将其归因于已证实的生产逻辑缺陷。
- **代码成本：** R6 基线至最终 SHA：6 files，+202/-7，净增 +195；生产源码 +60/-7，测试 +142。未增加线程、定时器、轮询、全局扫描、Listener 或 Socket。
- **边界：** 未测 CPU/wakeup/battery；不作 near-zero-energy 实测声明。CI/ART/AVD 不等于 OEM 真机、热点/STA+AP、VPN、漫游或现场功耗验收。
- **Production 冻结：** Production runtime、tests、workflow、build/schema 未修改或同步；无 merge、部署、APK 安装、服务重启或设备操作。该记录不构成 Production promotion 授权。
