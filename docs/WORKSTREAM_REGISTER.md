# 项目工作线路总登记册（当前状态索引）

> **分支职责校准（2026-12-26）：** 本登记册只记录 `integration/device-finder-mainline` 的集成实现、候选吸收、测试、CI/AVD 验收和剩余技术差异。全局治理、正式路线图、生产门禁与当前项目优先级唯一以 `feature/lan-p2p-v2-only` 分支的 `docs/GOVERNANCE_MASTER.md`、`docs/WORKSTREAM_REGISTER.md`、`docs/PROJECT_ROADMAP.md` 为准。不要把本登记册中的历史集成状态提升为生产状态。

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
10. 未获明确授权，不修改 runtime、合并、安装、部署、重启服务或启动真机测试。

状态：PLANNED、READY_TO_RESUME、IN_PROGRESS、PAUSED、BLOCKED、CLOSED_WITH_EVIDENCE。优先级：P0、P1、P2、P3。证据成熟度独立标记。

## 2. 当前工作线路快照（2026-12-22；实时 GitHub 核验）

| ID | 工作线路 | 优先级 | 状态 | 当前主任务 | 权威明细 |
|---|---|---:|---|---|---|
| WS-FIELD | #4029 手机现场问题调查 | P0 | IN_PROGRESS / DESIGN_BASELINED | ZL-01/02完成；ZL-03修复原则与回归门禁已定稿，下一步复核可复用分支和既有测试后建立最小隔离候选；系统安全服务耗电告警因果关系仍未证实 | PHONE_FIELD_TEST_LEDGER.md；[ZTE_LOG_AUDIT_ISSUE_REGISTER_20261222.md](ZTE_LOG_AUDIT_ISSUE_REGISTER_20261222.md) §7–§8；本文件 §20 |
| WS-AUDIT | 第三方审计成果复核与 PAUSE-007 收尾 | P1 | PAUSED | 保留 U-01..U-38 成果；核实材料完整性并逐项映射当前生产代码 | PAUSED_WORK_RESUME_REGISTER.md §6/§8 |
| WS-STAGE0 | 三服务异构独立进程 E2E | P1 | IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT | 已有三服务独立 OS process harness；不再从零搭建。因WS-FIELD P0日志增长专项优先，Stage-0 M1暂缓 | GOVERNANCE_MASTER.md §3.64–§3.66；本文件 §17–§19；PR #14/#15/#16 |
| WS-VALIDATION | 仿真、故障注入与测试逃逸改进 | P1 | PLANNED | 设计网络、ACK/fragment、进程编排、Android lifecycle harness | ENGINEERING_VALIDATION_STANDARD.md |
| WS-AVD | AVD 验收平台资产化与演进 | P1 | IN_PROGRESS / PHASE_C_CI_VERIFIED / PHASE_E_E1_COMPLETE / E2_TAP_HOST_INFRA_VERIFIED / E2_API30_SYSTEM_INJECTION_STOPPED / AAOS_PREBUILT_ETHERNET_NOT_PROVEN / THREE_ROLE_STAGE_C_VERIFIED / STAGE_D_PROTOCOL_AUDIT_COMPLETE / D1A_OBSERVER_PROCESS_SQLITE_VERIFIED / D1B_MULTI_PEER_HARNESS_PENDING / THREE_PEER_E2E_NOT_IMPLEMENTED | API32/API35 Automotive 预置镜像静态审计边界保持不变；三角色 Guest 生命周期及 Debug Observer 进程/SQLite 隔离已在 Integration CI 验证；多 Peer E4 harness 与三 Peer 生产协议 E2E 尚未实现。Stage D 必须按 Active default Network ID 匹配并显式绑定 wlan0 Wi-Fi Network。 | repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md §15.24；repair-reviews/DEVICE_FINDER_AVD_THREE_ROLE_ORCHESTRATION_DESIGN_20261229.md §12–§13.6 |
| WS-SOURCE-AUDIT | 全源码及跨模块审计方法 | P2 | PLANNED | 固定源码 manifest，建立文件/行为双维覆盖与跨模块复核 | SOURCE_AUDIT_COVERAGE_STANDARD.md |
| WS-THIRD-PARTY | 第三方审计制度与供应方能力矩阵 | P2 | IN_PROGRESS（制度文档阶段性完成） | 建立审计者筛选、小范围试审和成本收益评估 | THIRD_PARTY_AUDIT_STANDARD.md |
| WS-SELF-AUDIT | 助手/开发者自我审计与独立复核 | P1 | PLANNED | 将开工前、执行中、交付前自检变成每批验收清单 | ENGINEERING_VALIDATION_STANDARD.md |
| WS-ASSETS | 长期工程资产与文档可靠记忆 | P1 | IN_PROGRESS | 维护 v4.1 冷启动/对话校准资产链；按需持续校准并保持记录一致 | ENGINEERING_ASSET_REGISTRY.md §9/§14；HANDOFFS/HANDOFF-20261219-V4-COLDSTART-01.md §v4.1 follow-up |
| WS-ARCH | LAN P2P 架构与阶段性开发 | P2 | PAUSED / 按门禁恢复 | 遵守 Stage-0 → Design Freeze → Implementation 门禁 | GOVERNANCE_MASTER.md |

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

## 21. Path A → Path B fallback 测试夹具生命周期隔离（BATCH-LAN-FALLBACK-FIXTURE-2026-12-24-01）

### 21.1 问题与证据分级

- **问题表现：** Build APK Run #4526（被测 commit `3da6de2cf83d6c5c5427417a67a2ceaa06655f8d`）的 602 项 Android 单元测试中，唯一失败为 `TrackingServiceLanFallbackIntegrationTest.realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB`（原失败断言位于测试文件约第 909 行）。失败时 Path A socket 曾 bound，但已 closed，Listener Lease 已失效，`closeCalls=1`。
- **关闭调用链：** `FailingDatagramSocket.close()` → `TrackingService.stopSecondaryLanChatListener()` → `reconcileLanChatSecondaryListeners()` → rescue listener thread。该链说明关闭来自 Listener 协调/清理路径；不能据此断言是 Path A 发送失败处理器直接关闭。
- **根因判断（受限）：** `TrackingService.onCreate()` 会启动异步 `TrackingService-Startup`；原测试在 `controller.create()` 后立即安装合成 Path A/B，未等待 startup、NetworkCallback 和真实 Listener reconciliation 收敛。最符合证据的解释是测试夹具与真实 Service 启动/网络/Listener 生命周期发生竞争。当前证据没有识别导致关闭的某一次具体 Plan 更新，也没有证明生产 Listener 生命周期存在缺陷；因此记录为 **TEST_FIXTURE_LIFECYCLE_RACE / PRODUCTION_ROOT_CAUSE_NOT_ESTABLISHED**。
- **原始重跑信息：** Run #4526 的失败 Job 单独重跑成功，只证明原测试具有非确定性，不能作为修复证据。
- **证据等级：** 本批属于候选集成分支的测试与 CI 证据（E2/E3 范围）；不是 Android 实体设备证据，不升级为 DEVICE_VERIFIED。

### 21.2 修正内容与边界

- **修正提交：** `897e064fa2981bd395494c821c923a3812d61b3e`，message：`test(lan): isolate startup listeners before fallback fixtures`。
- **分支：** `integration/device-finder-mainline`。
- **变更文件：** 仅 `app/src/test/java/com/example/devicefinder/TrackingServiceLanFallbackIntegrationTest.java`。
- **生产影响：** 未修改 TrackingService 或其他生产 runtime；未修改 Listener Lease 校验、Path Generation、回退实现、workflow、协议或数据库；未合并生产权威分支。此修正只建立测试夹具安装前的确定性隔离，不是生产运行时修复。
- **setUp 隔离顺序：**
  1. 创建真实 Robolectric Service 后等待反射取得的 `startupThread` 结束（最多 15 秒）。
  2. 注销该 Service 的 ConnectivityManager NetworkCallbacks，并断言清理成功。
  3. idle 主 Looper，交付已排队的网络回调。
  4. 将 `lanChatListenerPathPlan` 置空，避免真实 Listener 退出时按旧 Plan 重新创建 secondary listener。
  5. 获取 Runtime instance snapshot 与 rescue listener thread，关闭真实 ingress socket，并等待 worker 线程退出。
  6. 清除 startup 阶段遗留的 Handler callbacks/messages，再次 idle 主 Looper。
  7. 断言 active listener、rescue listener 状态及 Runtime instance snapshot 均为空；此后才注入合成 Path A/B。
- **范围审查：** `removeCallbacksAndMessages(null)` 是较宽的清理操作；本测试类当前在 setUp 中、合成夹具安装前使用，测试所需的发送/回退任务随后重新建立，未发现该类现有测试依赖被清理的 startup callback。若未来在该类引入必须跨 setUp 保留的 startup Handler 任务，应改为按 token/runnable 精确清理并补充断言。

### 21.3 验收证据（精确绑定）

| 证据 | 精确标识 | 结果 |
|---|---|---|
| 修正提交 | `897e064fa2981bd395494c821c923a3812d61b3e` | 测试文件单文件提交 |
| Build APK workflow | Run ID `51569590161` | 第一轮全部 10/10 Jobs completed/success |
| Build APK 稳定性复跑 | Job ID `159389879468` | build Job completed/success；日志显示 Gradle build success |
| 第一轮 unit-test artifact | `17761795918` | 602 tests，93 suites，0 failures/errors/skipped |
| 第二轮 unit-test artifact | `17762795250` | 602 tests，93 suites，0 failures/errors/skipped |
| 目标测试类 | `TrackingServiceLanFallbackIntegrationTest` | 两轮均 11/11，0 failures/errors/skipped |
| 原失败测试 | `realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB` | 两轮均明确通过 |
| E4 Gate 1 | Run ID `51569590078`；Job ID `159384699048` | Android E4 Gate 1 production UDP delivery across two AVDs completed/success |

- **Build workflow 其他门禁：** Windows Socket Binding、Android E4 dual-AVD direct UDP topology smoke、Rescue2 diagnostic reference model（Ubuntu/Windows）、three-node simulator（Ubuntu/Windows）、Python validation、Android E4 Debug process/SQLite isolation、change detection 均为 success；该 Run 的 10 个 Job 均已到终态。
- **稳定性解释：** 两轮完整 602/602 且目标类连续 11/11，降低了“偶然单次通过”的解释空间；Build job 单独复跑也成功。但这不证明所有设备/OEM/网络组合均无生命周期竞争。
- **双 AVD 边界：** E4 Gate 1 证明本轮候选对应的双 AVD production UDP delivery gate 通过；它不是 ZTE/Note8/Redmi 真机、真实 RF、多接口或 OEM 生命周期验证。

### 21.4 修复评价与后续门禁

- **根因层级：** 已定位到测试夹具创建时序缺少 Service startup/Listener quiescence barrier；具体关闭触发的 Plan 更新尚未证明。生产根因保持 UNKNOWN / NOT ESTABLISHED。
- **为何原测试漏检：** setUp 原先把 Service create 与合成 Path 注入视为同步步骤，没有显式等待异步 startup、注销真实 NetworkCallbacks、清空真实 Listener Runtime；单次重跑通过也未形成稳定性门禁。
- **最早发现阶段：** Android unit-test CI（Run #4526）；原始失败 Job 的单独重跑通过，说明需要稳定性复验，不能据一次重跑关闭。
- **本次回归门禁：** 同一精确修正 commit 两轮全量 602 tests；目标类两轮 11/11；原目标用例两轮通过；E4 Gate 1 双 AVD UDP delivery 通过。
- **同类代码审查提示：** 其他直接创建 TrackingService 并立即注入 Path/Listener/Network 状态的 Robolectric 集成测试，应检查是否存在同样的异步 startup 与 fixture 安装竞态；先盘点后增量补充，不在本批泛化改动其他测试。
- **残余风险：** 未证明真实 Android OS 的 callback/Listener 时序；未覆盖 ZTE OEM、省电策略、STA+AP、VPN、多接口切换、真实无线丢包；未对生产 runtime 做修复或现场回归。
- **状态：** `TEST_FIXTURE_ISOLATION_FIXED / TWO_ROUND_CI_PASSED / E4_DUAL_AVD_GATE_PASSED / DEVICE_NOT_VERIFIED / PRODUCTION_NOT_CHANGED`。
- **唯一下一步：** 在集成分支后续 Android lifecycle 测试审计中，按上述触发模式只读盘点同类 Service fixture；若发现真实缺口，再单独提出最小测试批次。不得把本次测试夹具修正扩写成生产 Listener 逻辑变更。

> **权威性说明：** 本节是 `integration/device-finder-mainline` 的集成测试经验与证据记录。它不修改 `feature/lan-p2p-v2-only` 的生产权威状态，也不替代生产分支的 `GOVERNANCE_MASTER.md` 或 Stage-0/现场验收门槛。



## 22. TrackingService Robolectric startup隔离与E4多进程保活副作用修正（BATCH-ANDROID-STARTUP-ISOLATION-2026-12-24-02）

### 22.1 Batch A：Robolectric测试夹具生命周期隔离

- **工作范围：** 针对 `TrackingServiceAuthenticatedAckUdpIntegrationTest` 与 `TrackingServiceNetworkCallbackLifecycleTest` 两个直接创建真实 `TrackingService`、随后注入合成状态/直接注册回调的测试类，补充最小测试隔离。
- **提交：**
  - `cc2e04c1b77323cd46a99f15a7caccd2ccb51883` — `test(lan): quiesce service startup before ACK ingress fixtures`。
  - `fbe4674c87a39fdf9b041d8cdf4e8990df9e9d69` — `test(network): isolate direct callback registration from startup`。
  - `0e567537e4589f1617a088c3d87b9563e1d84d93` — `test(network): keep callback handlers active in lifecycle test`。
- **变更文件：**
  1. `app/src/test/java/com/example/devicefinder/TrackingServiceAuthenticatedAckUdpIntegrationTest.java`：在合成 Path/Lease 安装前等待 startup thread 完成；注销真实 NetworkCallbacks；drain 主 Looper；清空 Listener Path Plan；关闭真实 ingress socket 并 join Listener workers；移除 startup-only Handler callbacks；断言真实 Listener Runtime 已退出。其后仍使用真实 UDP ingress、生产 ACK 处理入口和 Lease/Generation 校验。
  2. `app/src/test/java/com/example/devicefinder/TrackingServiceNetworkCallbackLifecycleTest.java`：直接注册测试先 interrupt/join startup thread，清理启动阶段可能注册的 callback pair，再调用直接注册入口；保持 Service 未销毁，保证回调对象执行真实应用处理器。
- **重要自我复核：** 最初的 `fbe4674c` helper 曾将 `serviceDestroyed=true`，这会使生产 callback handler 提前返回，虽调用回调方法却没有执行真实应用处理逻辑。复核后由 `0e567537` 修正为只 interrupt/join startup，并断言 `serviceDestroyed=false`。今后 callback lifecycle 测试不能为了消除启动竞争而把被测 callback handler 一并禁用。
- **未修改：** 生产 `TrackingService`、Listener Lease、Path Generation、RouteBinding、ACK 协议、实际发送/回退链、数据库 schema、workflow 逻辑均未修改。

### 22.2 E4 Gate 1失败根因与Debug测试夹具修正

- **失败证据：** E4 Gate 1 Run #44（Run ID `51575779603`，Job ID `159405313578`）失败。发送端报告 `targetStatus=sent`、`attempts=6`、`targetFragmentCount=9`、`durableAckBitmap=000000000`；接收端没有完成 Inbox 提交。
- **直接诊断证据：** receiver network snapshot 在同一 AVD 上发现两个进程同时绑定 UDP `8888`：默认进程 PID 5290 的 socket Recv-Q 为 0，`:e4_remote` 进程 PID 5313 的 socket Recv-Q 为 1280；两个 PID 均出现 `DF_CHAT` primary UDP receive 日志。系统服务快照同时显示默认进程的 `TrackingService` 由 `ACTION_JOB_WAKE_UP` 启动。
- **根因链：** E4 的 `E4ProcessProbeService` 是运行于独立进程的真实 `TrackingService` 子类。真实 Service startup 会注册应用级 `KeepAliveJobService`；JobScheduler 的 job/component 是包级而非 E4 子进程私有，执行时启动默认进程的 `TrackingService`。于是 E4 remote role 与默认进程同时持有 UDP Listener，两个 socket 争用同一端口，UDP 分片可能分流到不同进程，破坏单一 Inbox/ACK 状态完整性。此问题由 E4 多进程测试夹具继承真实 Service 的保活副作用引入；现有证据不支持将其归因于正常单进程生产部署中的 Listener 实现。
- **Debug-only修正：** 提交 `f75972db5e152c2e1691755fbeef9d6008c02568`，message `test(e4): isolate debug roles from app-wide keepalive jobs`。仅修改 `app/src/debug/java/com/example/devicefinder/E4ProcessProbeService.java`：E4 debug role 的 `getSystemService(String)` 对 `ALARM_SERVICE` 与 `JOB_SCHEDULER_SERVICE` 返回 null，阻止专用测试进程注册包级保活 Alarm/Job；其他系统服务照常委托。该改动不进入生产 source set，不修改生产 runtime 默认保活行为。
- **修正后E4证据：** Run #45（Run ID `51577377701`，Job ID `159410638910`）成功。日志显示两条 2700 字符消息分别达到 `bitmap=111111111`、`targetStatus=acked`；接收端分别记录 `RECEIVER_INBOX_COMMITTED`，`partialFragments=0`；两端角色均正常结束。最终日志未出现 `ACTION_JOB_WAKE_UP` 启动默认进程的信号。

### 22.3 CI完整记录与非确定性失败保留

| 轮次 | Build APK | E4 Gate 1 | 结论 |
|---|---|---|---|
| #4528 / commit `cc2e04c1` | Run `51573049150`：10/10 Jobs success | Run `51573049209` 首次失败；失败 Job 单独复跑（Job `159404630618`）success | 首次失败为最终 chat.ack 未结算；复跑通过，未修改协议代码 |
| #4529 / commit `fbe4674c` | Run `51573054768` 首次出现 1 项测试失败；Build Job 复跑后 success，602/602 | Run `51573054783` success | 单次失败为长消息测试期待 `chat.fragment.ack`、实际收到 `chat.ack`；复跑及后续轮次未复现，根因未进一步证实 |
| #4530 / commit `0e567537` | Run `51575779649`：10/10 Jobs success，602/602 | Run `51575779603` failed | 发现 E4 debug 子进程注册 app-wide KeepAlive Job，造成默认进程重复 Listener |
| #4531 / commit `f75972db` | Run `51577377708`：10/10 Jobs success，602/602 | Run `51577377701` success | Debug-only保活隔离后双 AVD production UDP delivery 成功 |

- **最终 Build artifact：** `17765510083`。XML核对：93 suites、602 tests、0 failures、0 errors、0 skipped；`TrackingServiceAuthenticatedAckUdpIntegrationTest` 8/8，`TrackingServiceNetworkCallbackLifecycleTest` 3/3。
- **其他Build门禁：** Python、Windows socket binding、Rescue2 reference model（Ubuntu/Windows）、three-node simulator（Ubuntu/Windows）、Android E4 dual-AVD direct UDP topology smoke、Android E4 Debug process/SQLite isolation、change detection 均成功；最终 Build Run #4531 的 10 个 Job 全部到达 success 终态。
- **E4最终门禁：** Run #45 的唯一 Job completed/success；两条长消息的分片ACK bitmap完整、发送端target acked、接收端Inbox提交且无残留partial fragments。
- **失败证据不得删除：** #4528首次Gate失败、#4529单测一次性ACK类型不匹配、#4530 E4重复Listener失败均保留在本节。复跑/后续成功不能改写为从未失败；其中 #4530 已有明确测试夹具根因与Debug-only修正，#4529单测单次ACK类型不匹配的更细根因仍未证实。

### 22.4 影响、边界与状态

- **生产边界：** 本批所有修正均为 Robolectric test source 或 Debug-only E4 harness；未修改生产 source set/runtime，也未修改生产权威分支 `feature/lan-p2p-v2-only`。
- **验证边界：** 已验证 Robolectric 602项全量单测、双AVD direct UDP topology smoke、Debug process/SQLite isolation 和 E4双AVD生产UDP交付；尚未在 ZTE/Note8/Redmi 等实体设备、OEM省电策略、真实无线丢包、多接口/STA+AP/VPN环境验证。
- **状态：** `BATCH_A_COMPLETE / FINAL_BUILD_10_OF_10_PASSED / UNIT_TESTS_602_OF_602_PASSED / E4_GATE1_PASSED_AFTER_DEBUG_HARNESS_FIX / DEVICE_NOT_VERIFIED / PRODUCTION_RUNTIME_UNCHANGED`。
- **下一批建议：** Batch B 只读复核 `TrackingServicePrimaryListenerUdpLoopIntegrationTest`、`TrackingServiceTwoInstanceUdpSessionIntegrationTest` 与 `TrackingServiceLifecycleTest`，重点区分 Listener 已出现与 startup thread/Listener owner 已稳定退出；先审计，不机械复制 helper，不自动修改生产逻辑。

> **权威性说明：** 本节是 `integration/device-finder-mainline` 的测试隔离、E4 harness 与CI证据记录；不改变生产权威分支的当前状态或现场验收门槛。

## 23. PrimaryListener UDP Loop测试startup隔离与销毁终态断言（BATCH-ANDROID-STARTUP-ISOLATION-2026-12-24-03）

### 23.1 审计发现与修正范围

- **审计对象：** `TrackingServicePrimaryListenerUdpLoopIntegrationTest`（Batch B-01）。
- **原问题：** 原 `awaitStartupListenerSettled()` 只观察 `rescueSocketRef` 或 `isListeningForRescue`，既不等待 `TrackingService-Startup` 线程终止，也不在 5 秒超时后失败；因此“看到 Listener/Socket 状态”被误当成“startup 已完成”。原测试还先发布合成 Path/Plan，再观察真实 startup Listener，可能与 startup 的 NetworkCallback、Path Plan refresh 和 Listener reconciliation 竞争。
- **清理缺口：** 原 `@After` 仅调用 `controller.destroy()`，没有验证主 Listener worker、UDP Socket 和 Runtime Instance 的最终状态。
- **根因边界：** 这是测试夹具时序和销毁验收不充分的风险；没有证据证明生产 Listener 生命周期存在缺陷。本批不修改生产代码，也不改变 ACK、Lease、Generation 或真实 UDP 接收路径。

### 23.2 修正内容

- **提交：**
  - `ae4f919bcdf99696b5d2f5e72356af53566606e5` — `test(lan): isolate primary listener startup fixture`。
  - `54a4f15776cd7c70b80461f16b04c51616dcd919` — `test(lan): initialize runtime before startup quiescence`。
  - `3fde8c01d0a5442df39aeaa5ade1374f73d8234e` — `test(lan): fix listener teardown local naming`。
- **分支：** `integration/device-finder-mainline`；最终验证 HEAD 为 `3fde8c01d0a5442df39aeaa5ade1374f73d8234e`。
- **变更文件：** 仅 `app/src/test/java/com/example/devicefinder/TrackingServicePrimaryListenerUdpLoopIntegrationTest.java`。
- **隔离顺序：**
  1. 创建真实 Robolectric Service，先取得真实 `LanChatListenerRuntime`。
  2. 等待 startup thread 最多 15 秒，并断言 `!startup.isAlive()`。
  3. 注销该 Service 的 NetworkCallbacks 并断言成功；drain 主 Looper。
  4. 清空 Listener Path Plan，收集 primary/Runtime 中真实 Listener workers。
  5. 通过生产 `closeLanChatIngressSocket()` 关闭真实 ingress，并逐个 join worker、断言退出。
  6. 清除 startup Handler callbacks/messages，drain 主 Looper；断言 active primary Listener 为空、running flag 为 false、Runtime instance snapshot 为空。
  7. 隔离完成后才发布合成 Path，并通过生产 `triggerRescueListener()` 启动被测 Listener。测试仍由真实 UDP/8888 receive loop 收包，并通过生产 ACK/Lease 逻辑处理。
- **销毁终态：** `@After` 在 Service destroy 前捕获主 Socket 和 Listener workers；destroy 后等待 worker 最多 5 秒并断言线程已退出、主 Socket 已关闭、Runtime instance snapshot 为空。
- **重要修正：** 首轮代码的 `tearDown()` 出现局部变量 `worker` 重名，Build #4532/#4533 的 Java 编译均失败。最终提交将 primary worker 临时变量改名；未通过跳过测试或放宽断言规避错误。

### 23.3 完整CI证据（保留失败与复验）

| 轮次 | Build APK | E4 Gate 1 | 结论 |
|---|---|---|---|
| #4532 / commit `ae4f919b` | Run ID `51580009836`，Build Job `159420040987` failed：`tearDown()` 局部变量 `worker` 重名 | Run #46 / Run ID `51580009855`，Job `159419460564` failed：`final authenticated chat.ack must settle the target` | 编译错误和一次 E4 最终 ACK 未结算均保留；不能据此认定是生产协议根因 |
| #4533 / commit `54a4f157` | Run ID `51580030961`，Build Job `159420170430` failed：同一局部变量重名 | Run #47 / Run ID `51580030925`，Job `159419528875` success | E4 Gate 1成功，但Build仍被编译错误阻断 |
| #4534 / commit `3fde8c01` | Run ID `51580456249`，Build Job `159421623325` success，10/10 Jobs success | Run #48 / Run ID `51580456211`，Job `159420965948` success | 最终提交全量Build与E4 Gate 1均通过 |

- **最终 Android 单元测试：** Artifact `17766242442` 解包后核对 93 suites、602 tests、0 failures、0 errors、0 skipped；`TrackingServicePrimaryListenerUdpLoopIntegrationTest` 为 2/2，0 failures/errors/skipped。
- **APK artifact：** `17765579549`（diagnostic 与 slim APK）；Build 日志确认 `testDebugUnitTest assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false` 均 BUILD SUCCESSFUL。
- **其他 Build Jobs：** Python、Windows Socket Binding、Rescue2 reference model（Ubuntu/Windows）、three-node simulator（Ubuntu/Windows）、Android E4 dual-AVD direct UDP topology smoke、Android E4 Debug process/SQLite isolation、change detection 均成功；最终 Run #4534 的 10 个 Jobs 全部到达 success 终态。
- **双 AVD topology smoke：** Run #4534 Job `159420966545` success；日志中 sender/receiver instrumentation 均输出 `OK (1 test)`。
- **Debug 多进程隔离：** Run #4534 Job `159420966153` success。
- **最终 E4 Gate 1：** Run #48 Job `159420965948` success。日志显示两条 2700 字符消息各自 `bitmap=111111111`、`targetStatus=acked`；接收端两条消息均 `RECEIVER_INBOX_COMMITTED`，`partialFragments=0`。
- **失败保留原则：** #4532/#4533 的 Build 编译失败由最终变量重命名修正；#46 的 E4 最终 ACK 未结算在 #47/#48 后续成功中未复现。没有证据支持把 #46 归因为此次测试夹具改动，也不应把后续成功写成从未发生失败。

### 23.4 评价、边界与状态

- **测试质量提升：** startup thread 终止、NetworkCallback 注销、真实 Listener worker 退出、Socket 关闭、Runtime Instance 清空现在分别有独立屏障/断言；不再以某个瞬时 Socket/boolean 状态替代 startup 完成状态。
- **被测行为保留：** 真实 primary UDP receive loop、生产 ACK ingress、Lease/Generation 有效性和迟到 ACK拒绝路径均保留；没有将生产入口替换为测试专用 dispatch seam。
- **生产影响：** 仅测试 source 变更；`TrackingService.java`、生产 source set、Listener Lease、Path Generation、ACK协议、数据库 schema、workflow 逻辑均未修改。
- **验证边界：** Robolectric 602/602、目标类 2/2、双 AVD topology smoke、Debug 多进程隔离、E4 Gate 1均通过；尚未进行 ZTE/Note8/Redmi 真机、OEM电源管理、真实 RF、多接口/STA+AP/VPN现场验证。
- **状态：** `BATCH_B01_COMPLETE / BUILD_10_OF_10_PASSED / UNIT_TESTS_602_OF_602_PASSED / E4_GATE1_PASSED_ON_FINAL_COMMIT / DEVICE_NOT_VERIFIED / PRODUCTION_RUNTIME_UNCHANGED`。
- **下一步：** 继续 Batch B-02，单独处理 `TrackingServiceTwoInstanceUdpSessionIntegrationTest` 的 startup/teardown隔离和 Store 关闭完成屏障；不要把 B-01 的 helper 机械复制到该类，先核实它的两个 Service 实例和资源所有权。

> **权威性说明：** 本节记录集成分支测试修正和验证证据，不修改 `feature/lan-p2p-v2-only` 的生产权威状态，不构成实体设备或现场网络验收。



## 24. 双实例 UDP 会话测试startup/teardown隔离与资源所有权验收（BATCH-ANDROID-STARTUP-ISOLATION-2026-12-24-04）

### 24.1 审计发现与拓扑边界

- **审计对象：** `TrackingServiceTwoInstanceUdpSessionIntegrationTest.java`。
- **基线：** 测试文件初始 SHA `1dbe5bc92e5b1e20cf58fcfa6db6083cb618a95a`；集成分支生产 `TrackingService.java` SHA `ef394797d05536afa08516b129fb68a2e88fb6c6`。
- **Startup问题：** Sender/Receiver 原先只观察 Socket 或 listening flag，没有证明各自 `TrackingService-Startup` thread 已终止；Receiver等待超时也没有形成明确失败屏障。只关闭初始 Socket/等待 worker，不能证明 startup 后续不会再次触发 Listener reconciliation。
- **Teardown问题：** Service `onDestroy()` 会异步启动 `LanChat-Store-Close` 完成 Store 关闭。原测试在销毁两个 Service 后又直接调用 `senderStore.close()` / `receiverStore.close()` 并删除数据库，可能与生产异步关闭线程竞争；同时没有完整断言 Lease、ResourceOwner、Runtime Instance、Socket 的终态。
- **必须保留的拓扑描述：** 本测试不是“两台 Service 各自运行完全独立生产 Listener”的严格拓扑。Receiver 使用真实生产 UDP/8888 Listener；Sender 使用测试拥有的 UDP/8887 Socket 接收 ACK 并进入生产认证处理器；长消息路径还通过测试反射将测试 Socket 安装为 Service primary。报告和后续引用不得将它夸大为两个完全独立的生产 Listener。
- **根因边界：** 发现的是测试夹具对异步 Service startup、资源所有权和 Store close 完成屏障描述不足；没有证据证明生产 UDP/ACK 协议或生产 Listener Runtime 存在缺陷。

### 24.2 修正提交与资源生命周期

- **提交：**
  - `d43f10dd6d7603cc6fe1ee50a107912dbb309046` — `test(lan): isolate both service startup and teardown lifecycles`。
  - `cc56f8d01b87e2b01cec25c54c17a82e453af1e4` — `test(lan): retire synthetic sender instance after service teardown`。
  - `dc761d842e189fc78c7870832ae7741229571eda` — `test(lan): retire sender lease in both session fixtures`。
- **变更文件：** 三个提交均只修改 `app/src/test/java/com/example/devicefinder/TrackingServiceTwoInstanceUdpSessionIntegrationTest.java`。
- **Startup隔离：** Sender 与 Receiver 分别等待 startup thread 最多 15 秒并断言线程退出；分别注销 NetworkCallbacks、drain 主 Looper、清空 Listener Path Plan、关闭真实 ingress、join workers、清理 Handler callbacks。保持 `serviceDestroyed=false`，避免让真实 callback handler 提前 return。Receiver隔离完成后才通过生产 `triggerRescueListener()` 启动被测真实 UDP/8888 Listener。
- **Teardown与所有权：** 先捕获两个实例的 worker/socket；Service destroy 先于测试资源的最终清理，使生产 `onDestroy()` 能看到原始 Lease/Instance 关系并执行正常撤销。join Sender/Receiver workers；若测试合成 Sender Instance 残留，先断言其没有 production receive worker，再停止并按精确引用清理。两种消息拓扑均检查 Sender Lease，只有与 fixture 持有的 Lease 对象精确匹配时才撤销；保留 Runtime instance snapshot、Lease 和 Socket 终态断言。
- **Store关闭：** 不再与生产异步关闭线程竞争地直接调用两个 Store 的 `close()`；等待 SQLite database 关闭以及 `LanChat-Store-Close` 线程结束后才清理数据库。
- **未修改：** 生产 `TrackingService`、`LanChatListenerRuntime`、Lease/Generation实现、ACK协议、数据库 schema、生产 workflow 均未修改；未放宽生产断言或绕过认证 ACK ingress。

### 24.3 完整CI记录（所有失败保留）

| 轮次 | Build APK | E4 Gate 1 | 结论 |
|---|---|---|---|
| #4535 / commit `d43f10dd` | Run `51582625487`：9/10 Jobs success；Build测试失败，目标类短消息通过、长消息 teardown 留有 Sender Runtime Instance | Run #49 / `51582625451` success | 定位为测试合成 Instance 没有 production receive worker，不能依赖其 worker-finally 自动移除 Runtime Instance |
| #4536 / commit `cc56f8d0` | Run `51583643724` Attempt 1：9/10 Jobs success；Build Job因 Maven Central HTTP 429 在依赖下载阶段失败，未进入编译/测试。仅重跑失败 Build Job后，Attempt 2 实际执行 602 项测试，目标双实例长消息 teardown仍失败 | Run #50 / `51583643741` success | 外部仓库限流与测试断言失败分别记录；修正 teardown 顺序后仍发现短消息路径 Sender Lease 未清理 |
| #4537 / commit `dc761d84` | Run `51586063327`：10/10 Jobs success；Artifact `17767663461`，93 suites、602 tests、0 failures/errors/skipped；目标类 2/2 | Run #51 / `51586063326` Attempt 1 failed；只重跑失败 E4 Job，Attempt 2 success | 最终代码Build全绿；E4 首次失败保留，Attempt 2 的真实双 AVD UDP交付证据通过 |

- **#4537 Build范围：** 10个Job全部completed/success；包括 Python、Windows Socket Binding、Rescue2 reference model（Ubuntu/Windows）、three-node simulator（Ubuntu/Windows）、Android E4 dual-AVD direct UDP topology smoke、Android E4 Debug process/SQLite isolation、change detection 和 Build APK。Unit-test XML为93 suites、602 tests、0 failures、0 errors、0 skipped；目标类2/2。Debug与slim Release APK构建成功。
- **#4536外部失败：** Maven Central HTTP 429（protobuf、dagger等依赖）发生于Gradle编译/测试之前；单独复跑 Build Job 后进入测试阶段，暴露真实 teardown失败。两种失败均保留，不将429误报为代码失败，也不将后续成功改写为首次即通过。
- **E4 #51 Attempt 1：** Run `51586063326` 首次失败；当时诊断Artifact仅包含两台 Emulator log，缺少预期 instrumentation/network诊断文件，故首次失败根因未确证。没有据此归因为生产协议故障或简单归因为模拟器环境。
- **E4 #51 Attempt 2：** 同一 Run 的 Attempt 2、Job `159443793465` completed/success。两台独立冷启动 AVD 启动成功；topology smoke 与 Sender/Receiver production delivery instrumentation 均 `OK (1 test))。两条 2700 字符消息分别记录 `bitmap=111111111`、`targetStatus=acked`；Receiver分别记录 `RECEIVER_INBOX_COMMITTED`，`partialFragments=0`。清理前后诊断均未见应用进程、运行中 Service 或 UDP 8887/8888 Socket残留。
- **重试规则：** E4 #51 Attempt 1失败历史保留；Attempt 2成功只表示复验通过，不抹去首次失败，也不反向证明首次失败根因。

### 24.4 评价、边界与状态

- **测试质量提升：** 两个 Service 的 startup completion、callback注销、真实 Listener worker退出、Runtime/Lease清理、Store异步关闭完成和数据库清理时序现在有显式屏障；不再用 Socket/flag瞬时状态替代 startup终态。
- **资源所有权原则：** 测试仅能撤销自己精确持有的 Lease/Instance/Socket；先让生产 destroy路径处理仍有效的资源关系，再清理没有生产 worker负责回收的测试合成对象。不得用宽泛 remove 或提前撤销 Lease掩盖资源泄漏。
- **生产影响：** 仅测试 source 修改；生产 TrackingService、Listener Runtime、ACK协议和生产权威分支均未修改。
- **验证边界：** Build 10/10、602/602、目标类2/2、E4 Gate1 Attempt 2 双 AVD真实 UDP交付通过；仍未进行 ZTE/Note8/Redmi 真机、OEM电源管理、真实 RF、多接口/STA+AP/VPN现场验证。Sender 8887测试 Socket及长消息合成 primary的拓扑限制必须随该测试结论一起引用。
- **状态：** `BATCH_B02_COMPLETE / BUILD_10_OF_10_PASSED / UNIT_TESTS_602_OF_602_PASSED / E4_GATE1_PASSED_ON_RETRY_WITH_INITIAL_FAILURE_RETAINED / DEVICE_NOT_VERIFIED / PRODUCTION_RUNTIME_UNCHANGED`。
- **后续：** 继续按批次审计剩余 Android lifecycle测试；先确认真实 Service startup、callback handler目标、Listener worker/Lease/Store资源归属，再决定是否需要夹具修正。不得将本批测试专属清理方法机械复制到无相同拓扑的测试。

> **权威性说明：** 本节是 `integration/device-finder-mainline` 的集成测试证据和经验记录；不修改 `feature/lan-p2p-v2-only` 的生产权威状态，不构成实体设备或现场网络验收。


## 25. TrackingServiceLifecycleTest启动线程与销毁Worker终态断言（2026-12-24）

### 25.1 审计发现与范围

- **Batch：** `BATCH-ANDROID-STARTUP-ISOLATION-2026-12-24-05`（B-03）。
- **审计对象：** `app/src/test/java/com/example/devicefinder/TrackingServiceLifecycleTest.java`。
- **基线：** 目标测试文件初始 SHA `0d45b1ed33ff2624b8ab4bb7b01f6770c2fdf9a3`；集成分支生产 `TrackingService.java` SHA `ef394797d05536afa08516b129fb68a2e88fb6c6`。
- **Startup缺口：** 五处测试在 interrupt + join(1000ms) 后没有断言 startup thread 已终止，可能在 startup worker仍存活时继续安装合成Path或启动二级Listener。
- **Teardown缺口：** 销毁测试只验证 Listener worker 被中断或已经结束，没有强制证明 worker退出；注册临界区测试 join registration/release线程后也缺少 `!isAlive()` 终态断言。
- **审计边界：** 该轮未发现可证实的生产运行时缺陷。已有测试已覆盖认证消息/分片持久化排空、Executor关闭、二级Listener Lease/Instance/Path Owner/Socket/Worker以及迟到认证包不再发送ACK；本轮不重写这些行为。

### 25.2 最小修正

- **提交：** `31006b1cae7e12c5fe3cfdd9808324a223c3d8b8` — `test(lifecycle): assert startup and teardown worker termination`。
- **变更文件：** 仅 `TrackingServiceLifecycleTest.java`。
- **Startup屏障：** 新增 `stopStartupAndAssertTerminated(TrackingService)`，对非空 startup thread 执行 interrupt、join(2000ms)，并断言 `!isAlive()`；五处原有不完整等待统一改用该helper。
- **销毁屏障：** Service destroy后等待 startup thread 和 Listener worker，分别断言线程终止；注册临界区测试对 registration/release 两个线程 join后分别断言终止。
- **未改变：** 未修改生产 `TrackingService`、Listener Runtime、Lease/Generation、UDP/ACK协议、数据库schema或workflow；未放宽生产断言，未绕过真实入口。
- **范围说明：** 本批只补充已批准的 startup终止屏障与销毁Worker终态断言；没有无证据扩展为通用callback/Looper/Listener Plan重构。

### 25.3 CI与制品证据

| 验收项 | Run / Artifact | 结果 |
|---|---|---|
| Build APK #4538 | Run `51590317522` | 10/10 Jobs completed/success；无失败Job、无重试 |
| Android unit-test reports | Artifact `17768364873` | 93 suites、602 tests、0 failures、0 errors、0 skipped |
| 目标测试类 | 同上 | `TrackingServiceLifecycleTest` 14/14，0 failures/errors/skipped |
| APK | Artifact `17768269982` | diagnostic Debug APK 与 slim unsigned Release APK 均生成并上传；Debug/Release构建成功 |
| E4 Gate 1 #52 | Run `51590317479`，Job `159453763237` | 独立双AVD生产UDP交付成功 |
| E4 diagnostics | Artifact `17770980263` | sender/receiver instrumentation均 `OK (1 test)`；双向Guest UDP topology smoke均 `OK (1 test)` |

- **生产长消息证据：** 两条 2700 字符消息分别记录 `bitmap=111111111`、`targetStatus=acked`；Receiver分别记录 `RECEIVER_INBOX_COMMITTED`，且 `partialFragments=0`。
- **清理证据：** 两台AVD清理后均无应用/Instrumentation进程、运行中Service或UDP 8887/8888 Socket残留。
- **CI完整性：** Build Run #4538 的10个Jobs与E4 Gate1 #52的1个Job均已到终态并成功；本批未发生失败Job或重跑，不存在以重试成功覆盖失败的情况。

### 25.4 评价、边界与状态

- **质量提升：** 测试不再把 interrupt/join调用本身当作线程终止证明；Startup worker、销毁Listener worker和注册临界区线程均有明确的终态断言。
- **生产影响：** 仅测试 source 修改；生产运行时保持不变。
- **验证边界：** Build 10/10、602/602、目标类14/14、双AVD Gate1及UDP topology smoke通过；未进行ZTE/Note8/Redmi真机、OEM电源管理、真实RF、多接口/STA+AP/VPN现场验证。
- **状态：** `BATCH_B03_COMPLETE / BUILD_10_OF_10_PASSED / UNIT_TESTS_602_OF_602_PASSED / TARGET_CLASS_14_OF_14_PASSED / E4_GATE1_PASSED / NO_RETRIES / DEVICE_NOT_VERIFIED / PRODUCTION_RUNTIME_UNCHANGED`。
- **下一步：** 按批次继续审计下一项Android lifecycle测试；先核实该测试自身的Service、callback、Listener和资源所有权，再决定是否需要修正，避免机械复制本类helper。

> **权威性说明：** 本节是 `integration/device-finder-mainline` 的集成测试证据；生产权威分支 `feature/lan-p2p-v2-only` HEAD仍为 `dff559b8f63446e6ab8a90b5058cf5771dd0d120`，未合并本批提交；本节不构成实体设备或现场网络验收。


## 26. AVD验收范围校准：从固定双Wi-Fi基线转向LAN P2P风险驱动覆盖（2026-12-25）

### 26.1 本轮证据与结论

- **分支：** `integration/device-finder-mainline`；本节只记录集成验证策略与证据，不授权合并生产权威分支。
- **Build #4563：** Run `51698675460`，提交 `7c5684a21f9dc6c00aa45021a05af23e7e80a5f5`，10/10 Jobs success。双AVD基础拓扑 smoke通过；Sender记录 `SENDER_ECHO_OK`，`attempts=1`，Receiver记录 `RECEIVED_AND_ECHOED`。测试是真实独立Guest之间UDP echo，不是host port-forward。
- **Build #4564：** Run `51700001906`，提交 `2e23487dabccfd67d42e5ab7e407110fc22e1720`；双AVD topology smoke与Debug process/SQLite isolation均成功，但Build Job因 `TrackingServiceAuthenticatedAckUdpIntegrationTest.longFragmentMessageArrivesThroughRealUdpIngressAndCommitsInboxBeforeFinalAck` 单项失败而未通过（634 tests，1 failure）。失败断言期待 `chat.fragment.ack`，实际收到 `chat.ack`；当前没有足够证据证明这是产品协议回归还是测试期望/时序问题。Build #4565 同类目标测试所在的全量单测为635/635通过，只能说明后续未复现，不能改写 #4564 的首次失败。
- **Build #4565：** Run `51700013533`，提交 `709b052ac5b32092ea3a22aa03a507ad06d4b13a`，9/10 Jobs success；唯一失败为 `Android E4 dual-AVD direct UDP topology smoke`（Job `159818895959`）。失败发生在 `E4DualAvdUdpTopologySmokeTest.directGuestToGuestUdpEcho()` 的 `DatagramSocket.send()`，立即返回 `ENETUNREACH`。两台AVD已启动，均有Wi-Fi Network 100、各自wlan0地址及同一 `10.0.2.0/24` 路由；Netsim统计 `device_count=2`、`peak_concurrent_devices=2`，两端Wi-Fi pcap均已生成。现有证据尚不能区分Android per-app network binding/routing问题与Netsim guest dataplane问题，不得直接归因为生产LAN P2P缺陷或简单归因为随机模拟器故障。诊断Artifact：`17815036057`。
- **E4 Gate 1 #75：** Run `51700013539`，同一提交 `709b052a`，1/1 Job success。独立双AVD的真实 `TrackingService` 生产UDP路径交付两条2700字符消息；每条 `bitmap=111111111`、`targetStatus=acked`，接收端均 `RECEIVER_INBOX_COMMITTED`、`partialFragments=0`；Sender/Receiver使用独立Debug进程和SQLite文件。
- **证据解读：** #4565的基础UDP拓扑smoke失败，与同提交E4 Gate 1生产消息交付成功必须并列保留。Gate 1成功不能抹掉基础网络探针失败；基础探针失败也不能推翻生产消息交付证据。两者测试层次和Socket/Network绑定路径不同。
- **本轮NSP-02：** 提交 `2e23487d` 提取report network object组装入口；提交 `709b052a` 增加VPN快照经过report对象组装及JSON序列化后仍保持空 `local_ip` 的测试。Build #4565 Build Job成功；下载Artifact `17814693579` 并解析XML，确认635 tests、0 failures、0 errors、0 skipped，`TrackingServiceNetworkSnapshotIntegrationTest` 4/4。Android Debug process/SQLite isolation及其他非AVD Jobs成功；Build总体仍因上述AVD topology smoke失败，故不得记为全绿。

### 26.2 当前AVD验收覆盖的真实边界

现有双AVD验收并非只有旧的空壳测试：Gate 1已覆盖真实Service生产UDP、长消息分片、持久ACK bitmap、Inbox提交、进程/SQLite隔离；基础拓扑探针也已增强独立冷启动、Wi-Fi Network绑定、双向UDP echo和Netsim/路由诊断。

但从**风险场景覆盖**看，最近的功能验收仍集中在固定API 30、双AVD、单Wi-Fi网络、稳定路由。最近增加的大部分是诊断可观测性，而不是新的网络生命周期/多路径/竞态行为场景。不得把“多次重复通过同一双Wi-Fi长消息用例”计为覆盖面持续扩大。

### 26.3 后续AVD/CI验收按风险场景递进

| 优先级 | 新增验收场景 | 必须证明的行为 | 适合的验收层 |
|---|---|---|---|
| AVD-N1 | 实际Network切换与快照更新 | Wi-Fi断开/恢复或默认Network变化后，NetworkCallback、LinkProperties、Generation及上报网络对象一致；旧/不完整快照不覆盖新状态 | 双AVD instrumentation + Provider/Service测试 |
| AVD-N2 | Callback storm与Listener稳定性 | 连续Capabilities/LinkProperties变化只发布完整计划；无重复Listener、无过期Lease、无无效扫描/资源泄漏 | CI确定性竞态测试 + AVD真实Service观测 |
| AVD-N3 | Path A失效后的真实dispatch回退 | 必须经 `dispatchLanChatTargetPacket()` → `handleLanChatPrimaryDispatchFailure()` → 已验证Path B；验证目标去重、ACK状态和Lease/Generation，不允许直接调用fallback helper代替生产链 | CI故障注入先红绿；AVD若能构造真实双路径则升级；否则明确保留真机门槛 |
| AVD-N4 | ACK ingress与Listener Lease撤销竞态 | ACK捕获后撤销Listener/Lease，旧RouteBinding不得被新Generation接受；ACK不重复提交、不误确认 | CI屏障/竞态测试 + 双进程AVD真实UDP |
| AVD-N5 | 无预置Peer的自然发现与首次交付 | 冷启动后自然challenge/ACK/endpoint交换；只有认证 `chat.ack` 可按既定窗口扩展首轮广播收件人；不靠预置数据库或人工点击补全 | 双AVD生产Service E2E |
| AVD-N6 | 分片中断、进程重启与恢复 | 中断后Inbox/Outbox/fragment ACK持久化；重启后幂等续传/补ACK，无重复消息或残留partial session | 双AVD生产Service E2E + CI故障注入 |
| DEVICE-N1 | VPN、热点、STA+AP、厂商多接口 | 验证OEM网络栈、真实多接口与无线硬件差异；不能由固定双Wi-Fi AVD替代 | ZTE/Note8/Redmi等实体设备阶段性验收 |

### 26.4 执行规则与停止条件

- 现有双AVD固定Wi-Fi拓扑保留为**基础环境/生产交付基线**，不再把它当作LAN P2P覆盖面的总代表。
- 每次新增验收必须对应一个明确风险、一个可观察的生产调用链/状态转换、一个坏版本应失败的断言，以及证据产物；仅增加日志、重复跑旧测试或增加无行为断言的Instrumentation，不算覆盖提升。
- 优先先在CI构造确定性故障/屏障，证明坏路径会红灯，再把可真实模拟的部分提升到双AVD。不能构造真实第二网络路径的场景，必须标记为CI仿真或设备专属，不能伪称AVD已覆盖。
- 不通过host port-forward替代Guest-to-Guest UDP；不因基础拓扑探针失败而跳过它，也不允许E4 Gate 1成功覆盖其失败。
- Build #4565未达到全绿；下一步先定位基础UDP探针 `ENETUNREACH` 的网络绑定/路由/Netsim证据，再推进AVD-N1/N2。Path A→B和ACK撤销竞态列为后续核心验收，不因当前固定双Wi-Fi Gate 1通过而降级。
- 生产运行时未授权变更；PR #19保持未合并；本节不改变生产权威分支文档或门禁。

**状态：** `AVD_BASELINE_RETAINED / RISK_COVERAGE_GAPS_EXPLICIT / BUILD_4565_FAILED_ONE_JOB / E4_GATE1_75_PASSED / NEXT_AVD_N1_N2_AFTER_TOPOLOGY_DIAGNOSIS / NO_PRODUCTION_MERGE`


### 26.5 ENETUNREACH复核与AVD就绪门槛修正（2026-12-25）

- **原始抓包对比：** Build #4563成功的Netsim抓包中可解出完整Guest-to-Guest UDP请求、Echo和结束包；#4565失败抓包没有测试UDP包，且Wi-Fi数据流量显著更低。#4565发送端在`DatagramSocket.send()`立即得到`ENETUNREACH`。这提示基础探针可能在无线数据面完全就绪前过早启动，但当时尚不能定论。
- **第一次门槛增强：** 提交`5c26eabd`增加`WifiManager`关联状态判断；提交`434edc8f`增加双端`dumpsys wifi`、`dumpsys connectivity`、地址、策略路由、路由表、邻居表的前/后状态Artifact。Build #4566（Run `51704177112`）及Build #4567（Run `51704181499`）未通过；E4 Gate 1 #76（Run `51704177168`）也失败。
- **失败归因已查实：** Build #4567 Artifact `17816049811`显示系统侧Wi-Fi已连接，`Supplicant state: COMPLETED`，Network 100具备本机地址及对端路由；但Instrumentation UID读取的`WifiInfo.getNetworkId()`为`-1`，BSSID也被脱敏（`02:00:00:00:00:00`）。系统`dumpsys wifi`同时显示Net ID 0、Supplicant COMPLETED。故`networkId >= 0`不是可靠的关联条件，是本轮新增的测试门槛错误；Gate1 #76失败于Topology预检，没有进入生产消息交付阶段。不得把这次失败归因于生产LAN P2P。
- **修正：** 提交`28116095a7aab6394d2ef019cf9eddc9a0f2d67a`移除`networkId >= 0`门槛，保留networkId/BSSID作诊断字段；Wi-Fi关联判断只要求Wi-Fi启用、WifiInfo可读且`SupplicantState.COMPLETED`。不要求`NET_CAPABILITY_VALIDATED`或Internet可达，避免把上网能力误作LAN前提。
- **Build #4568：** Run `51704962803`，提交`28116095`，10/10 Jobs success。双AVD基础Guest-to-Guest UDP topology smoke中Sender和Receiver各自`OK (1 test)`；新增Artifact `17816527167`保留前置及成功后的网络状态。该结果证明修正后的关联门槛没有再因隐私脱敏误拒绝，并且真实Guest UDP Echo成功。
- **E4 Gate 1 #77：** Run `51704962875`，同一提交，1/1 Job success。Artifact `17816962703`中Topology Sender/Receiver和生产`E4DualAvdProductionDeliveryTest` Sender/Receiver四份Instrumentation日志均为`OK (1 test)`；生产Service独立双进程UDP长消息交付路径通过。
- **结论与边界：** 本轮证据支持将#4565的`ENETUNREACH`优先按AVD网络就绪时序/观测不足方向处理，而不是生产LAN P2P缺陷；但不能据此声称已覆盖Network切换、多路径回退、Callback storm或ACK/Lease撤销竞态。基础Wi-Fi拓扑基线恢复通过，AVD-N1/N2仍是后续独立风险场景批次。
- **变更范围：** 仅修改`E4DualAvdUdpTopologySmokeTest.java`及`.github/workflows/build.yml`；没有生产运行时逻辑修改。仍只在`integration/device-finder-mainline`，PR #19未合并，生产权威分支未修改。

**状态：** `AVD_WIFI_ASSOCIATION_GATE_CORRECTED / BUILD_4568_10_OF_10_PASSED / E4_GATE1_77_PASSED / NETWORK_DIAGNOSTICS_ARTIFACT_RETAINED / NO_PRODUCTION_RUNTIME_CHANGE / NEXT_AVD_N1_N2`


### 26.6 AVD-N1真实Wi-Fi断开/恢复与内核路由就绪验收（2026-12-25）

- **N1实现范围：** 新增Debug-only `NETWORK_STATUS`只读探针，读取当前`NetworkSnapshotProvider`快照、Service已发布的`networkGeneration/lastNetworkChangedAt`、`wifiLanFingerprint`、`LanPathLifecycle` revision/path set，以及活动Listener的Socket、PathVersion、ResourceOwner/Lease状态。探针通过E4独立Service进程读取，不调用`buildNetworkSnapshot()`推进Generation。
- **真实切换测试：** 新增`E4NetworkSwitchIntegrationTest.wifiLossAndRecoveryAdvanceProductionNetworkAndPathLifecycle()`。在双AVD Gate1工作流中启动真实`E4RemoteProcessService`，确认8888主Listener绑定Wi-Fi地址，然后通过Instrumentation UiAutomation执行`svc wifi disable/enable`。
- **N1实测证据（Gate1 #84，Run `51709809340`，提交`4cfc8bb6`）：** Instrumentation `OK (1 test)`。断开后：`transport=OFFLINE`、`wifiLanFingerprint=NO_WIFI`、`networkGeneration=2`、`pathRevision=2`，旧Listener的PathVersion不再current。恢复后：`transport=WIFI`、`networkGeneration=3`、`pathRevision=3`，新Network 102、`wlan0` Listener Socket重新打开，PathVersion current、ResourceOwner active、Lease ID 2。完整状态保存在Artifact `17818905432`的`e4-gate1-network-switch-*.txt`和logcat中。
- **与端到端交付合并验收：** 同一次Gate1 #84中，Gate0双AVD direct UDP sender/receiver、生产`E4DualAvdProductionDeliveryTest` sender/receiver、N1切换测试五份Instrumentation结果均为`OK (1 test)`；Gate1 1/1 Job success。Build #4576（Run `51709809296`）10/10 Jobs success。
- **测试入口隔离：** `E4NetworkSwitchIntegrationTest`是双AVD专用测试，必须提供`e4PeerIp`。通用`connectedDebugAndroidTest`没有该参数时通过JUnit Assume跳过；Gate1工作流显式提供参数执行。避免把专用拓扑测试误报为普通单AVD测试失败。
- **AVD双端Wi-Fi基线问题的进一步定位：** Build #4575（Run `51708924591`）和Gate1 #80（Run `51706853841`）失败时，发送端`LinkProperties`报告`10.0.2.0/24`，但`ip route show table wlan0`缺少对应IPv4路由；接收端有该路由。绑定Network的Socket按Android fwmark选择`wlan0`策略路由表，因此发送端`sendto()`得到`ENETUNREACH`。成功的Build #4573和Gate1 #81/#83/#84中，两端的`wlan0`表均包含peer subnet IPv4 route。
- **就绪门槛修正：** 不以`NET_CAPABILITY_VALIDATED`作为LAN前提。Build/Gate1只等待Wi-Fi成为active default Network，并检查实际内核`wlan0`策略路由表存在peer subnet route；随后仍必须通过真实双向UDP Gate0。Gate1还修正了Instrumentation结果判断：不能只看`am instrument`的shell退出码，必须同时检查`OK (1 test)`且不存在`FAILURES!!!`。
- **中间失败保留：** Build #4569的Maven Central HTTP 429是依赖下载限流；Build #4570/#4571通用测试失败是专用测试缺少`e4PeerIp`参数，已由Assume入口隔离修正；Build #4571/#4575的UDP失败保留为网络证据，不覆盖成功结果。Gate1 #82的`VALIDATED`等待过严且在90秒内未满足，已撤销，避免把Internet验证错误地当成LAN条件。
- **边界：** N1已在AVD实现并通过，证明真实Android NetworkCallback后的Network Generation、Path Lifecycle、Listener lease撤销和重建。它尚不覆盖多路径Path A→B、10k真实Callback storm、ACK/Lease并发竞态；这些仍属于后续N2/N3/N4批次。
- **变更范围：** 只修改Debug E4 Harness、androidTest和CI workflow；无生产运行时逻辑改动。所有工作仍在`integration/device-finder-mainline`，生产权威分支未由本轮修改，PR #19未合并。

**状态：** `AVD_N1_IMPLEMENTED_AND_PASSED / NETWORK_GENERATION_2_TO_3 / PATH_REVISION_2_TO_3 / LISTENER_LEASE_REVOKE_AND_REBIND_VERIFIED / WIFI_KERNEL_PEER_ROUTE_GATE / BUILD_4576_10_OF_10 / GATE1_84_PASSED / NO_PRODUCTION_RUNTIME_CHANGE / NEXT_AVD_N2`


### 26.7 AVD-N2真实NetworkCallback切换风暴与Listener稳定性验收（2026-12-25）

- **测试实现：** `E4NetworkSwitchIntegrationTest.wifiCallbackBurstsKeepListenerStateBounded()`在双AVD Gate1内运行，使用真实`svc wifi disable/enable`触发Android Connectivity/Wi-Fi框架回调；连续三轮替换Wi-Fi Network，每轮等待NetworkSnapshot、Path Lifecycle、Listener重建完成，再等待5秒让重复回调及维护任务排空后读取Service状态。
- **观测面：** Debug-only `NETWORK_STATUS`探针额外报告`LanNetworkEventFilter.trackedNetworkCount`。每轮断开要求Snapshot为OFFLINE、`wifiLanFingerprint=NO_WIFI`、Network Generation与Path Revision前进、旧Listener PathVersion失效；恢复要求WIFI/`wlan0`、内核`wlan0`表含peer IPv4 route、新Listener Socket打开、PathVersion current、ResourceOwner active。
- **稳定性断言：** 每轮恢复后，稳定窗口内Network Generation和Path Revision不得继续变化；Listener plan/instance/lease数量分别保持1；tracked Network数量不超过8；Resource Lease ID在每次真实Network替换后递增；Listener Path fingerprint在稳定窗口不变。
- **实测证据（Gate1 #86，Run `51710776181`，提交`f7c73735`）：** N2 Instrumentation `OK (1 test)`，耗时27.883秒。三轮均通过：
  - Cycle 1：Network Generation 3 / Path Revision 3 / Listener instances 1 / leases 1 / tracked Networks 1 / Lease ID 2。
  - Cycle 2：Network Generation 5 / Path Revision 5 / Listener instances 1 / leases 1 / tracked Networks 1 / Lease ID 3。
  - Cycle 3：Network Generation 7 / Path Revision 7 / Listener instances 1 / leases 1 / tracked Networks 1 / Lease ID 4。
  - 三轮每次Wi-Fi恢复均观察到内核路由`10.0.2.0/24 dev wlan0`。N1单轮断开恢复测试、N2三轮压力测试、Gate0双向UDP topology、生产`E4DualAvdProductionDeliveryTest` sender/receiver均为`OK (1 test)`；Gate1 1/1 Job success。Artifact `17819111945`保存Instrumentation、Logcat、Network/Route状态和进程诊断。
- **Build #4578（Run `51710776272`）分类：** 10个Job中9个成功。双AVD direct UDP sender/receiver本身均输出`OK (1 test)`，日志有`SENDER_ECHO_OK`和`RECEIVED_AND_ECHOED`；该Job最终失败发生在最后的`actions/upload-artifact@v4`创建诊断ZIP阶段（`An error has occurred while creating the zip file for upload`），不是UDP topology测试失败。Gate1 #86在独立工作流完整通过。此项属于CI诊断工件打包失败，仍需单独修复/复测，不能将Build #4578记作完整Build通过。
- **结论与限制：** N2已证明三轮真实Wi-Fi Network替换期间，生产Service的Generation/Path/Listener/Lease生命周期能够收敛，且没有Listener实例、Lease或Network tracking累积。它不是10k回调数量级压力测试，也没有直接注入重复Capabilities/LinkProperties事件；后续如有必要，应先增强可控回调风暴注入与精确回调计数，再考虑是否值得放入AVD。不要把三轮Wi-Fi电源切换夸大成10k callback storm覆盖。
- **变更边界：** 本批次只涉及Debug状态探针、androidTest和CI workflow，无生产运行时行为修改；工作仍在`integration/device-finder-mainline`，生产权威分支未改，PR #19未合并。

**状态：** `AVD_N2_REAL_WIFI_TRANSITION_STRESS_PASSED_3_CYCLES / NETWORK_GENERATION_3_TO_7 / PATH_REVISION_3_TO_7 / LISTENER_LEASE_BOUNDED / TRACKED_NETWORKS_1 / GATE1_86_PASSED / BUILD_4578_ARTIFACT_PACKAGING_FAILURE_ONLY / NO_PRODUCTION_RUNTIME_CHANGE / NEXT_AVD_N3`


### 26.8 AVD-N3 Path A→B生产发送失败回退：现有CI证据与AVD边界（2026-12-25）

- **先审计既有覆盖，避免重复造测试：** `TrackingServiceLanFallbackIntegrationTest`当前11/11通过（Build #4578的Android单元测试报告：635 tests / 0 failures / 0 errors / 0 skipped）。其中已有`singleArgumentUiEntryPersistsAndAutomaticallyFallsBackFromPathAToPathB`、`realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB`、`realServiceScheduledWakeRunsRetryAndUsesPathBFallback`、`mixedTargetsKeepAckedAndBackoffPeersIsolatedWhileLivePeerUsesPathBFallback`、长消息窗口与ACK continuation回退等覆盖。
- **生产调用链：** Service Outbox/UI入口进入真实发送循环；Path A的`sendLanUdpPacket()`实际抛出注入的SocketException；发送循环调用`handleLanChatPrimaryDispatchFailure()`；该方法进入`tryLanChatFallbackDispatch()`，经`LanAdaptiveRouteSelector.selectFallbackBindings()`选取另一条当前RouteBinding/Listener Lease，再经`dispatchLanChatTargetPacket()`和目标ACK Gate完成Path B UDP发送。测试还检查Path A Listener仍current、Path B Lease仍current、attempt计数和最后尝试Endpoint，以及UDP send不等于最终认证`chat.ack`。
- **测试真实性边界：** 这是TrackingService级生产编排与真实UDP接收的确定性故障注入；Path A使用“socket仍绑定但send失败”的受控DatagramSocket，Path B使用另一个受控Socket转发到真实本机UDP接收端。它证明生产决策链和持久状态语义，不等同于两个真实Android LAN Network/物理接口。
- **AVD适配判断：** 当前双AVD日常拓扑是每台AVD一个有效Wi-Fi LAN Network。反复Wi-Fi断开/恢复（N1/N2）只形成先后两个Network Epoch，不会同时提供两个可用LAN Path；模拟第二个Path fingerprint或把同一Wi-Fi上的第二个Socket冒充Path B会产生虚假覆盖。因此本批次不新增“假双路径”AVD测试，也不把Gate1的Wi-Fi单路径交付称为Path A→B验收。
- **后续执行门槛：** 保留现有11项CI生产链路测试；下一步优先审计/增强Path B失效、Path B Lease在选择后被撤销、ACK Gate/目标状态变化与回退并发、重复Endpoint不重复计费等确定性负向用例。只有当AVD能构造两个同时有效、独立且可区分的LAN Network/Listener Lease时，才将真实Path A→B升格为AVD；否则仅将CI作为日常回归、把STA+AP/热点并发等不可模拟路径保留给阶段性真机验收。
- **本轮状态：** N3生产调用链已有强CI覆盖，暂不重复实现。当前双AVD仍通过N1/N2降低网络回调、Listener生命周期和单Wi-Fi交付的真机需求；多路径切换本身尚未被AVD证明。无生产运行时改动。

**状态：** `N3_EXISTING_CI_11_OF_11_PASSED / PRODUCTION_PATH_A_FAILURE_TO_PATH_B_DISPATCH_VERIFIED / ACK_NOT_INFERRED_FROM_UDP_SEND / REAL_DUAL_LAN_PATH_AVD_NOT_AVAILABLE_IN_CURRENT_TOPOLOGY / NO_FAKE_PATH_B_TEST / NEXT_N3_NEGATIVE_RACE_AUDIT_AND_N4_ACK_LEASE_REVOKE`


### 26.9 AVD-N4真实UDP ACK已入站、Listener Lease先撤销、异步ACK后落账竞态（2026-12-25）

- **实现方式：** 在Debug-only `E4CrossProcessSessionHarness`中加入ACK执行队列阻塞/释放命令和入站计数。测试先将发送端真实`TrackingService.lanChatAckExecutor`队列阻塞，再通过两台独立AVD的真实UDP发送一条短消息；接收端生产Service完成Inbox提交并回发真实`chat.ack`。发送端生产ACK Listener收到数据报后，调用`handleSecondaryLanRealtimePacket()`捕获当前Listener Lease/RouteBinding对应的不可变`AckIngressReceipt`，随后把持久化任务排在阻塞队列之后。
- **竞态窗口：** 测试等待发送端确认已捕获ACK入站数据报（不是仅等待对端发送），随后执行真实`svc wifi disable`；等待发送端NetworkCallback发布`OFFLINE`、Network Generation和Path Revision均前进，确认旧Listener Lease已撤销，再释放ACK持久化队列。
- **核心断言：** 已捕获的精确ACK Receipt允许其唯一对应的消息目标在Lease撤销后完成持久化；与此同时，旧Socket不再current、旧DispatchContext不再current、旧PathVersion不再current、ResourceOwner保持revoked。ACK提交不能恢复或复活旧Listener。随后重新启用Wi-Fi，验证新Network Generation恢复。
- **实测证据（Gate1 #88，Run `51714882151`，提交`3449f036`）：** 1/1 Job success。Job日志明确记录：发送端两条常规长消息均完成`bitmap=111111111 / targetStatus=acked`；N4消息接收端`RECEIVER_INBOX_COMMITTED`，bodyLength=61；发送端在Wi-Fi关闭并完成路径撤销后记录`N4_ACK_COMMITTED_AFTER_LEASE_REVOKE`，`ackPackets=1`、`networkGeneration=3`、`pathRevision=3`、`oldSocketCurrent=false`、`oldPathCurrent=false`。测试同时断言`targetAcked=true`、旧DispatchContext失效、旧ResourceOwner inactive，随后Wi-Fi恢复。Build #4580（Run `51714882142`）10/10 Jobs success；其前一提交Build #4579（Run `51714876861`）亦10/10 Jobs success。
- **与已有CI测试的关系：** 现有`TrackingServiceAuthenticatedAckUdpIntegrationTest`和`LanChatAckIngressReceiptTest`已覆盖确定性Receipt身份匹配、捕获后撤销、仅允许精确持久化、禁止用过期Lease授权后续Continuation。N4新增的价值是把同一竞态放到真实Android NetworkCallback、真实双AVD UDP、独立Service进程和生产ACK执行队列中验证，而不是再复制一套纯模拟测试。
- **边界：** 本测试验证“ACK先入站捕获、Lease后撤销、异步持久化再执行”的单消息最终ACK路径；它不等同于ACK分片窗口Continuation在撤销后恢复，也不覆盖多LAN Path A→B。后者继续按N3边界由CI确定性用例和真实STA+AP/热点设备验收承担。
- **变更范围：** 新增的队列阻塞、ACK入站计数和竞态命令均在Debug E4 Harness；androidTest只操作测试AVD Wi-Fi。无生产Release运行时逻辑改动。工作仍在`integration/device-finder-mainline`，生产权威分支未改，PR #19未合并。




- **测试稳定性迭代与失败归因：**
  - Gate1 #89 首次尝试在Gate0前置阶段未等到发送端`wlan0`内核peer route；重跑后进入N4，暴露“全局ACK入站包计数”会把旧消息/非目标数据报误计入竞态窗口，并且同一消息可能因Outbox有界重试收到重复最终ACK。测试改为只计数`type=chat.ack`且`message_id`精确匹配本次race消息；重复ACK允许出现，但最终目标状态必须保持幂等。
  - Gate1 #90（Build #4582对应提交）确认上述全局计数会导致过早撤销Wi-Fi，随后ACK未能落账；Build #4582自身的Build Job另有Maven Central HTTP 429依赖限流，属于外部基础设施失败。
  - Gate1 #91暴露测试命令契约遗漏：Debug Harness要求`BLOCK_ACK_WORKER`携带本次`messageId`，Instrumentation调用未传入；已补齐。
  - Gate1 #92（Run `51717401981`，提交`36441f78`）1/1 Job success；精确消息ACK计数后，日志确认`ackPackets=1`、Wi-Fi撤销后目标ACK成功落账、旧Socket/PathVersion仍失效。
  - Gate1 #93（Run `51718203974`，提交`bcdb5fbf`）再次1/1 Job success；同时增强ACK worker阻塞器，使其在Executor线程带有预存interrupt状态时仍保持竞态窗口，直到显式释放或90秒安全超时。Build #4583、#4584、#4585均10/10 Jobs success；#4582仅因Maven Central 429未通过。
- **当前N4结论：** 以Gate1 #92和#93两轮独立成功作为验收证据；#89/#90/#91保留为测试探针迭代失败，不覆盖后续通过，也不归因于生产ACK/Lease逻辑缺陷。

**状态：** `AVD_N4_REAL_UDP_ACK_CAPTURE_BEFORE_WIFI_LEASE_REVOKE_PASSED / EXACT_MESSAGE_ACK_RECEIPT_PERSISTED_AFTER_REVOKE / DUPLICATE_ACK_IDEMPOTENT / OLD_SOCKET_CONTEXT_PATHVERSION_OWNER_STAY_STALE / WIFI_RECOVERED / GATE1_92_AND_93_PASSED / BUILD_4584_AND_4585_10_OF_10 / NO_RELEASE_RUNTIME_CHANGE / NEXT_AVD_MATRIX_REVIEW`


### 26.10 AVD-N5无预置Peer的真实广播发现与ACK收件人准入（2026-12-25）

- **目标：** 验证冷启动双AVD不预置`lan_peers`、不预置RouteBinding时，首次空目标消息仍可经真实LAN广播发现接收端；同时证明普通`peer.hello/peer.ack`握手只能建立Peer/Route信息，不能扩张消息收件人，只有本消息窗口内的认证`chat.ack`才可建立消息级ACK目标。
- **测试拓扑：** 两台独立API30 AVD，分别运行独立`E4LocalProcessService`/`E4RemoteProcessService`进程和独立SQLite。Debug Harness在配置阶段清理测试Peer表及缓存，并跳过显式`recordVerifiedPeer`；测试启动时两端`lan_peers`均为0，发送端当前Peer RouteBinding不存在。
- **真实生产路径：** 发送端以空收件人快照写入Outbox，再把真实`sendLocalUdpMessage(message,messageId)`提交到Service即时发送Executor。生产发送链打开first-discovery窗口，通过真实Wi-Fi子网广播发送`peer.hello`与`chat.message`；接收端生产Listener收到广播、完成Inbox持久化并返回认证`chat.ack`。发送端ACK入站线程只统计匹配本次`message_id`的`chat.ack`。
- **关键竞态设计：** 在发送前阻塞真实`lanChatAckExecutor`，让`chat.ack`已被真实UDP Listener捕获但尚未执行持久化；独立`lanChatControlExecutor`仍可处理`peer.ack`并建立RouteBinding。此时查询发送端必须满足：peer row/verified route已存在、`routeBindingCurrent=true`，但该消息`targetCount=0`且discovery window仍打开。释放ACK worker后，只有本消息的认证`chat.ack`可以创建一个目标，并直接进入`acked`。
- **实测证据（Gate1 #95，Run `51719500019`，提交`157813ed`）：** 1/1 Job success。日志：`N5_NATURAL_DISCOVERY ... initialTargets=0 peerRowsBeforeAck=1 routeBeforeAckCommit=true targetsAfterChatAck=1 targetStatus=acked ackPackets=1`。接收端同时记录`RECEIVER_INBOX_COMMITTED`，bodyLength=46、partialFragments=0。说明Peer/Route已建立而消息目标仍为0；释放ACK worker后，真实`chat.ack`才创建唯一ACKed目标。
- **复合验收：** 同一次Gate1 #95还完成两条2700字符长消息的9/9分片ACK、N4 ACK/Lease撤销竞态、N1 Wi-Fi切换、N2三轮Wi-Fi回调稳定性；Gate1 #96（Run `51719554872`，提交`86638bbb`）再次1/1成功。Build #4586（Run `51719495518`）与Build #4588（Run `51719554878`）均10/10 Jobs success。
- **结论：** N5是本轮新增的真实AVD功能覆盖，不是重复旧长消息验收。它直接覆盖“无预置Peer→广播→Peer/Route发现→ACK才准入收件人”的协议闭环；普通Peer握手不扩张Outbox目标，消息级认证ACK才允许扩张。它能减少需要真机验证的常规发现/准入回归；厂商多网卡、STA+AP、热点共存仍不由当前双Wi-Fi AVD替代。

**状态：** `AVD_N5_NATURAL_BROADCAST_DISCOVERY_WITHOUT_PRESEEDED_PEER_PASSED / PEER_ACK_ROUTE_ONLY_TARGET_COUNT_ZERO / AUTHENTICATED_CHAT_ACK_ADDS_ONE_ACKED_TARGET / INBOX_COMMITTED / GATE1_95_AND_96_PASSED / BUILD_4586_AND_4588_10_OF_10 / NO_RELEASE_RUNTIME_CHANGE / NEXT_AVD_MATRIX_REVIEW`

### 26.11 双AVD Netsim诊断工件稳定快照（2026-12-25）

- **故障证据：** Build #4587（Run `51719500070`）的双AVD UDP topology sender/receiver测试本身均通过；Job只在`actions/upload-artifact@v4`打包阶段失败。日志明确为`ENOENT`：Netsim在artifact ZIP创建期间移除了临时`netsim-*-WIFI.pcap`文件，上传动作仍对活动`android-tmp/**`树做路径枚举，导致文件消失竞态。
- **修复：** `.github/workflows/build.yml`新增`Snapshot stable Netsim diagnostics`步骤：只枚举当时仍存在的regular files，复制到`e4-netsim-snapshot`稳定目录；上传动作不再直接遍历活动`android-tmp`树。瞬时pcap若在复制前已被Netsim清理则允许缺失，不再让诊断文件生命周期导致Build失败。
- **复测：** Build #4589（Run `51720317750`，提交`ce51fdc0`）10/10 Jobs success，artifact `e4-dual-avd-network-diagnostics`成功生成（103,883 bytes），包含稳定快照中的Netsim artifacts zip、session stats、stderr及Emulator/Instrumentation/Network日志。
- **边界：** 该修复只改变CI诊断工件采集方式，不改变AVD UDP拓扑测试判定，也不修改应用运行时。

**状态：** `NETSIM_ARTIFACT_ENOENT_RACE_FIXED_BY_STABLE_SNAPSHOT / BUILD_4589_10_OF_10 / DIAGNOSTIC_ARTIFACT_CREATED / CI_ONLY_CHANGE`


### 26.12 AVD-N6真实分片传输中断与接收Service进程重启恢复（2026-12-25）

- **目标：** 验证接收端在分片传输中途发生真实Android Service进程死亡后，SQLite中已持久化的部分分片能够由新Service Epoch恢复；发送端保留的选择性ACK位图继续驱动剩余分片，最终只提交一次完整Inbox。
- **测试过程：**
  1. 发送端先阻塞真实`lanChatAckExecutor`，再通过生产发送入口发送2700字节消息（9片，首窗口8片）。
  2. 接收端生产Listener将首窗口8片写入`LanChatStore`，并发出8个真实`chat.fragment.ack`；测试确认接收端SQLite已有连续索引`0..7`，发送端真实ACK入站线程已捕获8个对应消息ACK。
  3. Debug Harness仅杀死独立`com.example.devicefinder:e4_remote` Service进程；Instrumentation测试进程和发送端进程保持存活。随后重新绑定`E4RemoteProcessService`，新进程重新配置Listener。
  4. 新Service必须使用相同SQLite数据库路径、不同PID和Service Epoch；重启后立即查询仍能恢复8个部分分片及索引`0..7`。此时Inbox尚未提交。
  5. 发送端释放ACK执行队列，已捕获的8个分片ACK落入Outbox位图并触发最后一片发送；重启后的接收端重建完整消息、提交Inbox并清空部分分片缓存，最终`chat.ack`使发送端目标完成。
- **实测证据（Gate1 #100，Run `51722255052`，提交`1062ebde`）：** 1/1 Job success。日志：`N6_RECEIVER_RESTART_RESTORED oldPid=5231 newPid=5628 ... partialFragments=8`，SQLite路径保持`e4_remote_lan_p2p_delivery.db`；随后`N6_RECEIVER_INBOX_COMMITTED` bodyLength=2700、partialFragments=0；发送端`N6_FRAGMENT_RESTART_RECOVERY`记录`ingressFragmentAcks=8`、`finalBitmap=111111111`、`targetStatus=acked`。同一次Gate1还再次通过N5自然广播发现和N4 ACK/Lease撤销竞态。
- **失败迭代与归因：** Gate1 #99已真实完成接收Service进程重启，并确认8片在同一SQLite中幸存；失败只因`ACK_RACE_STATUS`没有把已维护的`fragmentAckIngressPacketsObserved`计数暴露给Instrumentation，测试误读为0，导致未释放ACK worker。补充只读状态字段后Gate1 #100通过。Build #4591/Gate #98的Instrumentation编译错误来自测试源文件多余括号，已在后续提交修正；Build #4592另有Maven Central HTTP 429及一次双AVD topology基线失败；最终Build #4593（Run `51722255048`）10/10 Jobs success。
- **验收价值与边界：** N6把“部分分片持久化—Service进程死亡—新Service恢复—剩余分片继续—Inbox最终提交”纳入日常双AVD回归，可减少为验证通用进程重启/分片恢复而频繁使用真机。厂商系统的真实后台杀进程策略、Doze/省电限制、OEM数据库/服务重启时序仍需阶段性真机验证。
- **变更范围：** 仅Debug Harness与androidTest新增进程重启控制/状态探针；无Release运行时逻辑变更。生产权威分支未改，PR #19未合并。

**状态：** `AVD_N6_PARTIAL_FRAGMENT_SQLITE_SURVIVES_REAL_SERVICE_PROCESS_DEATH / NEW_PID_AND_SERVICE_EPOCH_SAME_DATABASE / LAST_FRAGMENT_REASSEMBLES_INBOX / SENDER_BITMAP_111111111_TARGET_ACKED / GATE1_100_PASSED / BUILD_4593_10_OF_10 / NO_RELEASE_RUNTIME_CHANGE`


### 26.13 AVD/CI/真机验收分工总表与功能吸收门槛（2026-12-25）

| 风险/能力 | 日常主验收 | 当前证据/边界 | 真机保留条件 |
|---|---|---|---|
| Wi-Fi Network变化、Generation、Path Revision、Listener Lease撤销/重建 | 双AVD | N1 Gate1 #84；N2三轮真实Wi-Fi替换，Gate1 #100复验 | OEM NetworkCallback异常、厂商网络栈特有行为 |
| Callback重复/风暴、Listener/Lease有界稳定 | CI + 双AVD真实切换 | N2；稳定后Generation/Path Revision不继续抖动，Listener/Lease/plan均保持1，tracked Network有界 | 真实厂商回调风暴或无线驱动行为与AVD不同 |
| Path A→B真实失败回退 | CI生产调用链 | N3现有11项TrackingService集成测试11/11；当前双AVD没有两条同时有效、独立LAN Network，不能伪造 | STA+AP、热点并发、两个真实LAN接口/路径 |
| 真实UDP ACK与Listener Lease撤销竞态 | 双AVD + CI | N4 Gate1 #92/#93/#100；精确Receipt在撤销后允许唯一持久化，旧Socket/Context/PathVersion/Owner不复活 | 厂商特有socket close/回调顺序 |
| 无预置Peer的广播发现、Peer/Route与消息收件人准入分离 | 双AVD | N5 Gate1 #95/#96/#100；peer.ack只建Peer/Route，认证chat.ack才创建消息目标 | 不同AP/路由器对广播隔离、企业Wi-Fi策略 |
| 分片中断、接收Service进程死亡、SQLite部分片恢复、最终Inbox提交 | 双AVD | N6 Gate1 #100；8片跨PID/Service Epoch恢复，最后一片完成2700字节消息 | OEM后台杀进程、Doze、省电策略、真实长时间挂起 |
| 固定双AVD Guest-to-Guest UDP基础拓扑 | CI + 双AVD | 保留真实Guest直连UDP Gate0；不能用host port-forward替代 | 只在真实无线环境才出现的拓扑差异 |
| VPN、mobile-only、热点/STA+AP、漫游、多接口策略路由 | CI模拟边界 + 阶段性真机 | 当前固定Wi-Fi双AVD不构成这些网络场景的证据 | 必须由支持对应无线/蜂窝硬件和OEM系统的设备验收 |

**功能吸收的强制同步决策：**
- 每次吸收/修改功能时，设计评审必须同步回答：新增或改变了哪些风险、哪些可由CI确定性注入、哪些可由双AVD真实执行、哪些必须保留真机；不能等功能完成后再补一轮泛化验收。
- 新增AVD项必须连接真实生产调用链或可观察的生产状态，定义能区分好坏版本的断言，并保留可复核Artifact；重复旧测试、增加日志、或仅证明系统开关动作不算覆盖增强。
- 先尝试CI确定性屏障/故障注入，再把可真实构造的部分升格双AVD。若AVD缺少同时有效的独立Network、真实热点/STA+AP、OEM无线行为等条件，明确标记CI-only或hardware-only，不以模拟Path/伪造接口冒充AVD通过。
- 目标不是取消真机，而是把真机从高频通用回归中释放出来，集中用于AVD无法替代的硬件、OEM、射频/多网络和发布关键风险。

**当前矩阵状态：** `AVD_N1_N2_N4_N5_N6_PASSED / N3_CI_11_OF_11 / DUAL_AVD_DAILY_INTEGRATION_GATE / HARDWARE_ONLY_BOUNDARIES_EXPLICIT / FEATURE_ABSORPTION_MUST_UPDATE_ACCEPTANCE_MATRIX`


### 26.14 PR #19 / Stage-0 选择性吸收审计（2026-12-25）

- 集成分支基线核对及 PR #19 文件级分类完成；integration 与 production 历史为 diverged（compare: ahead 469 / behind 272），不能将 ahead 计数视为待合入功能量。
- PR #19 仍 Draft/Open/Unmerged；本批未合并 PR、未改 production、未改运行时代码。
- Stage-0 的 TrackingService、LanChatStore、LanPathLifecycle、LanChatPathRegistry、Python 服务文件及 build workflow 与 integration 当前版本存在差异；不得整文件覆盖或整分支合并。
- 独立候选：POSIX server2 shutdown/port release/SQLite integrity 测试、Windows server2 CTRL_BREAK/peer handshake/UDP release 测试、Stage-0 listener isolation/Windows UDP reset 测试。均待下一批按当前服务契约逐项适配并独立运行，本批未吸收。
- Stage-0 Governance_Master 仅作历史证据；源分支不存在 WORKSTREAM_REGISTER；生产权威文档仍由 production 分支维护。
- 详细清单：`docs/repair-reviews/PR19_STAGE0_SELECTIVE_ABSORPTION_AUDIT_20261225.md`。

**状态：** `BATCH_1_BASELINE_VERIFIED / PR19_FILE_LEVEL_TRIAGE_DONE / NO_RUNTIME_ABSORPTION / CANDIDATE_TESTS_DEFERRED_TO_NEXT_BATCH / PRODUCTION_UNTOUCHED`
 

## 27. 双分支当前基线与集成工作队列校准（2026-12-26）

- **文档校准前 integration 代码 HEAD：** `b614d59faebb1f164233c53231313b9e6b38033d`。本批仅更新文档，恢复时刷新当前 ref。
- **文档校准前 production 代码 HEAD：** `c26ed6e99c8f7abab081ec2dd7af5529dd094881`。
- **Git relation：** merge base `6d48010604b84ab0e2e235f703e82c1efdaed69c`；production...integration compare 为 integration ahead 603 / production ahead 283。此为提交图关系，不是待吸收功能数。
- **当前登记性质：** 本登记册仅作为 integration 的技术实施与验收台账；production 的 GOVERNANCE_MASTER/WORKSTREAM_REGISTER/PROJECT_ROADMAP 才是全局当前状态、正式计划与治理授权来源。integration 分支的 GOVERNANCE_MASTER 与 PROJECT_ROADMAP（2026-12-19）已标记为历史副本。
- **已关闭/不得重复的集成批次：** ZL-03 A/B/D（选择性吸收）；ZL-03 C 完整 per-peer packet cache 不吸收；ZL-04 B1–B4/B3.1-C 为集成起始基线；PR #16 Rescue2 有效诊断/测试选择性吸收；PR #19 LanNetworkEventFilter 首批；NSP-01/02；P19 Peer Backoff；P19 Hotspot Listener Fence；P19 Outbox Eligibility Acceptance；BATCH-AVD-01；173-file PR #19 disposition ledger。PR #19 整体仍 Draft/Open/Unmerged、仅部分吸收。
- **AVD 当前证据边界：** N1/N2/N4/N5/N6 已通过；N3 CI 11/11；双 AVD 固定 Wi-Fi/API30 证据不能外推 VPN/mobile/Hotspot/STA+AP/多网络/OEM/RF。既有通过测试不重做；只补证据矩阵中的真实缺口。
- **当前项目执行顺序（服从生产权威计划）：** #4029 Test Escape Review 为 P0 且未关闭；随后 Rescue2 ValueError 原始 datagram/traceback/fragment metadata 复现；再做 CI/双多 AVD 综合矩阵核对；满足门槛后才做真机；PR #19 剩余 POSIX server2 → Windows server2 → Windows UDP Listener 候选按既定顺序逐项审查。WS-ARCH Python Listener 保持 PAUSED，不因静态审计入库而实施。
- **本登记册不授权：** production runtime 修改、production promotion、PR merge、CI trigger、APK install、部署或真机操作。每批仍须精确记录代码 SHA、tested SHA、所有 Jobs 终态、artifact、测试覆盖和残余风险。

**状态：** `INTEGRATION_BASELINE_REFRESHED / PRIOR_ABSORPTION_DEDUPED / P0_4029_NEXT / NO_PRODUCTION_PROMOTION`.

## 28. F46/F47 Listener startup failure recovery — integration acceptance closed (2026-12-26)

- **范围：** 关闭 F46 Thread.start failure recovery 与 F47 pre-start generation handoff 的 integration 批次验收；F51 failure accounting 与 F07 replaceable retry 仍独立开放，不随本批关闭。
- **运行时代码基线：** F46/F47 实现仍为 fb6acc2d50afbce0b860393ab6e9883979b67b49；本轮没有继续修改 TrackingService.java 或任何 Release runtime。
- **本轮变更：**
  - a803639910632a67408c5c7d1c12898afec32992：只修改 .github/workflows/build.yml，+37/-4。为 E4 dual-AVD preflight 增加严格条件式 wlan0 policy-route repair；必须同时确认 active default 是 Wi-Fi、该 Network 的 LinkProperties 声明 peer subnet route、预期本机 IPv4 已属于 wlan0，并验证 fwmark 0x10064 / 0x64 均选择 wlan0。
  - 2150756b1e2194ef1e894e081e8c0f17047be5ea：只修改 TrackingServiceListenerLifecycleSeamTest.java，+2/-1。先 join worker 再断言 !isAlive()，修复 latch 唤醒与线程终止之间的测试时序竞争。
  - 总计 2 files，+39/-5；无新增依赖、模块、生产线程、定时器、轮询或扫描。
- **CI 失败与修复闭环：** Run #4649 / 51922515158 的 Build 因 defaultThreadSeamStartsTheSuppliedThread 一项测试失败；失败断言发生在 worker 已 countDown 但线程尚未退出的窗口，归类为 test assertion race，不是 runtime regression。该 Run 的 dual-AVD UDP 与 process/SQLite jobs 已通过。修正后 Run #4650 / 51922925860 对 commit 2150756b1e2194ef1e894e081e8c0f17047be5ea 完整验证，**10/10 Jobs completed/success**。
- **Android 单元测试：** artifact 17902162300，解析全部 XML 报告：672 tests / 0 failures / 0 errors / 0 skipped。四个实际 startRescueListener() 生产入口场景全部通过：同 generation Thread.start failure cleanup + exactly-one bounded backoff；generation changed during start failure immediate handoff/no backoff；attach failure + changed generation re-admission；attach failure + unchanged generation no restart。Debug APK、assembleDebug、assembleRelease -PincludeDiagnostics=false 均成功。
- **双 AVD 路由与 UDP：** Run #4650 dual-AVD job 160534238840 实际复现 receiver emulator-5556 的缺失 wlan0 policy route；active Wi-Fi Network 100 的 LinkProperties 仍声明 10.0.2.0/24 -> wlan0。harness 条件式补路由后，fwmark 0x10064 与 0x64 的 ip route get 均返回 dev wlan0 table wlan0；随后 sender SENDER_ECHO_OK、receiver RECEIVED_AND_ECHOED，两端 instrumentation 均 OK (1 test)。该次运行真正执行了 repair 分支，不只是自然路由已存在时的 UDP 正向测试。
- **独立进程验收：** Run #4650 process/SQLite job 160534238741 success；servicesRunInDifferentProcessesWithIndependentSqliteLedgers 与 completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch 均由真实 API30 instrumentation 执行并通过。
- **诊断工件：** Run #4650 e4-dual-avd-network-diagnostics artifact 17902631599；android-e4-process-isolation-reports 17902506396；android-unit-test-reports 17902162300；app-diagnostic-and-slim-apks 17902092540。详细审计与命令日志见 docs/repair-reviews/DEVICE_FINDER_F51_F46_F47_F07_CURRENTIZATION_20261226.md §11。
- **资源/能耗评价：** 本批仅 CI harness 和一个测试断言调整。没有增加生产 listener/socket/multicast-lock 生命周期、CPU/wakeup/网络活动、常驻线程、定时器、周期轮询或扫描。route repair 是 Android Emulator 内的一次性条件操作；现有 bounded topology wait 仍仅在 CI。未进行真实设备 idle power 测量，不宣称实测近零能耗。
- **状态：** F46_F47_IMPLEMENTATION_AND_PRODUCTION_ENTRY_FAILURE_TESTS_PASSED / BUILD_4650_10_OF_10 / ANDROID_UNIT_672_TESTS_0_FAILURES / DUAL_AVD_POLICY_ROUTE_REPAIR_AND_BOUND_UDP_PASSED / PROCESS_SQLITE_ISOLATION_PASSED / NO_PRODUCTION_RUNTIME_CHANGE / NO_PRODUCTION_PROMOTION。
- **边界：** F46/F47 integration 批次关闭；不等同于生产同步、APK 安装、OEM 真机验收，也不关闭 F51/F07。生产权威分支、PR 状态、部署及真实设备均未触碰。


## 29. F51/F07 Primary Listener lifecycle closeout — 2026-12-26

**Closed on Integration only; not promoted to production.** Final tested code HEAD: `2ac6c09c207bef39ed3cccc89eebaa41d57e8455`.

- F51: pre-cleanup stop-intent snapshot; exact Listener owner check; failure-budget update serialized under `rescueLock`; same-generation failure counted once; intentional stop excluded; stale finalizer cannot mutate replacement state.
- F07: one replaceable callback on the existing Handler; identity guard for dequeued stale callbacks; cancel on new admission, after successful publication, and service destroy; failed post clears pending state.
- F50 exact-owner MulticastLock release preserved.
- Evidence: Build Run #4656 (`51926678975`) 10/10 jobs success; 682 Android unit tests and 636 Python contract tests pass; dual-AVD direct UDP, API 30 process/SQLite isolation, and E4 Gate 1 Run #150 (`51926679044`) pass. Gate 1 N1 Wi-Fi loss/recovery and N2 three-cycle callback burst retained one Listener/Lease/Network per settled cycle.
- Production runtime remains untouched. No production merge, deploy, install, or real-device validation.
- Sensing/energy: no polling, periodic timer, scan, new worker, or new idle traffic; one failure-triggered Handler callback is replaceable/cancelable. No idle-power measurement was made.

**Next queue:** selective branch feature convergence. Refresh branch ancestry and compare only incremental differences; absorb one dependency-closed feature slice at a time. Whole-branch merges and inherited-code re-audits remain prohibited. #4029/Rescue2 and F60/F61 remain separate/later tracks per the production priority record.

## 30. F02 complete PathPlan / Primary Admission — Integration closeout (2026-12-26)

**Closed on Integration only.** Final tested HEAD: `7714233479a1bffafa74f63fbaf60b3b2e076f89`.

- Complete PathPlan readiness is published only after a successful complete Path Lifecycle snapshot, including a complete empty snapshot.
- `triggerRescueListener()` and direct `startRescueListener()` both enforce admission. Modern Android requires a concrete planned primary with a usable fingerprint; API 21–22 retains only the verified legacy Wi-Fi fallback. Empty/pathless modern plans do not start a Listener.
- Added pure admission policy, 7 Java tests and 3 Python source-contract tests. Updated three existing integration fixtures to publish readiness only after their test PathPlan.
- Evidence: Build Run #4658 (`51930618638`) 10/10 jobs success; Android 689/0/0/0; Python 639 tests pass; dual-AVD direct UDP, API 30 process/SQLite isolation, and E4 Gate 1 #151 pass. Gate 1 ran on preceding SHA `4e30c0ac`; the only subsequent change was a test-fixture ready flag and the production TrackingService Blob is identical.
- Cost: 7 files, +192/-8; runtime TrackingService +37/-3 and one pure policy class +28. No new dependency, module, worker, scheduler, timer, polling or scan.
- Energy: event-driven readiness only; no new idle activity. No direct idle-power measurement.
- Production runtime untouched. No production merge/deploy/install/real-device validation.

**Next:** selective absorption of the narrow optional-AP ambiguity behavior in `LanTransferPathSet` (retain validated STA when optional AP candidates are ambiguous; fail closed if no verified STA exists), then F48 event-driven wake for an absent Primary Listener.


## 31. Optional AP ambiguity preservation — Integration closeout (2026-12-26)

**Closed on Integration only.** Final tested SHA: `096304116174fda58b6045943db47a84204f9926`.

- Multiple ambiguous optional unrepresented interfaces now cause only those candidates to be discarded when validated Android Network/STA paths already exist. If no verified Android path exists, ambiguity still fails closed. Cellular/VPN-only inputs cannot create a LAN path.
- Two files, +31/-4. `LanTransferPathSetTest` has 12 passing tests.
- Build #4659 (`51931712460`) 10/10 jobs success; Android 691/0/0/0; Python 639 tests pass. Dual-AVD direct UDP, API30 process/SQLite isolation and E4 Gate 1 #152 (`51931712342`) pass.
- Gate 1 confirms long-message delivery/durable ACK, N1 Wi-Fi loss/recovery, and N2 three-cycle callback bursts with one Listener/Lease/Network after each settled cycle.
- No new listener/socket/worker/timer/polling/scan/network traffic. No idle-power measurement.

**Next:** F48 absent-primary event wake, retaining F02 complete-plan admission and F50/F51/F07 ownership semantics. No production promotion.


## 32. F48 absent-primary event wake — Integration closeout (2026-12-26)

**Closed on Integration only.** Final tested tree SHA: `9ae0754b390a6b61a4a3ffb1cbba482048b58d4c`.

- After complete PathPlan refresh, unchanged Wi-Fi fingerprint, hotspot/tethering and explicit user-refresh events can wake an absent Primary when F02 readiness and a concrete planned primary exist.
- The helper uses the existing trigger path; already-listening state remains a no-op. A pending F07 retry callback blocks event wake and retains its identity/deadline.
- Three Java tests and three Python contracts added. Build #4661 (`51933431803`) 10/10 jobs success; Android 694/0/0/0; Python 642 tests pass. Dual-AVD direct UDP, API30 process/SQLite isolation and E4 Gate 1 #153 (`51932946073`) pass.
- Gate 1 confirms production long-message durable Inbox/ACK, N1 Wi-Fi loss/recovery and N2 three-cycle bounded Listener/Lease/Network state.
- Cost: 3 files +163/-15; runtime +31/-4. No timer, polling, scan, new worker/scheduler, socket or MulticastLock. No idle-power measurement.

**Next:** F49 HTTP/report failure must not wake the independent LAN UDP Primary Listener. Remove only that unrelated trigger and preserve report/config retry; audit and validate as a separate small batch.


## 33. F49 HTTP/report and LAN Listener decoupling — already satisfied (2026-12-26)

**Closed as existing Integration behavior; no runtime patch.** Final tested tree SHA 2df36a3a973fa0131649585c31edc9ae13105136; TrackingService Blob unchanged from F48.

- sendReport() failure path has no triggerRescueListener(); report retry and fetchRemoteConfig() remain.
- Added one Python source contract, +11 lines.
- Build #4662 (51934535554): 9 jobs success, Build job skipped by Android change detection; Python 643 tests pass; dual-AVD direct UDP and API30 process/SQLite isolation pass.
- Android unit suite was not rerun because no Android file changed; Build #4661 on the identical runtime Blob passed 694/0/0/0, and Gate 1 #153 passed.
- No runtime, energy or listener lifecycle change.

**Next:** audit F60 ZL03 Batch A Store race test-only delta. F61 PR #21 remains gated by G-M26 and separate approval.



## 34. F60 ZL03 Batch A Store race coverage — Integration closeout (2026-12-26)

**Closed as a test-only selective absorption on Integration.** Final tested SHA: `31d638f28cf1848dab9d59297be9d14d8657c959`.

- Added deterministic Store/coordinator race coverage in `LanChatStorePersistenceTest`: ACK committed between build admission and attempt reservation must reject a new dispatch; ACK committed after attempt reservation may coexist with the already-reserved datagram, while subsequent attempts are blocked and persisted target state remains ACKed.
- The focused race tests are part of the full `testDebugUnitTest` run on final SHA. Android unit-test task and Debug/Release builds completed successfully; do not infer a fresh test count from the prior 695-test run where the artifact summary has not been parsed.
- Build #4665 / Run `51938729455`: 10/10 jobs completed successfully. Python validation, three-node Linux/Windows simulator, Rescue2 reference model, Windows socket binding, API30 independent-process/SQLite isolation, Android build and dual-AVD direct UDP all passed.
- Dual AVD: cold-boot devices explicitly associated with the Netsim `AndroidWifi`; addresses `10.0.2.16` (Network 100) and `10.0.2.17` (Network 101) acquired on `wlan0`. Dynamic fwmark checks routed both marks through the correct wlan0 table. Bidirectional ping and actual UDP echo passed (`SENDER_ECHO_OK`, `RECEIVED_AND_ECHOED`; both instrumentation sides `OK (1 test)`).
- CI harness follow-up: fixed stale Network ID assumption by deriving marks from active Wi-Fi netId, then made cold-boot Wi-Fi association explicit and captured connectivity diagnostics on IPv4 acquisition failure. These are workflow-only changes; no application runtime behavior was altered to manufacture the topology.
- Code/test cost for the Store race delta: 1 test file, +39 lines, no production Java changes. CI harness delta in the subsequent workflow commits is isolated to `.github/workflows/build.yml`; it adds a bounded one-shot Wi-Fi association request and failure diagnostics, not product polling or recurring activity.
- Energy/architecture: no production listener/socket/MulticastLock lifetime, worker, scheduler, timer, polling, scan or network traffic changed. The explicit Wi-Fi connect is a one-shot CI emulator setup action only. No idle-power measurement was performed.
- Production runtime untouched; no merge, deploy, APK installation or real-device acceptance.

**Next:** refresh F60 candidate ancestry and current Store coverage before considering any further F60 delta. Keep F61/PR #21 isolated behind G-M26 and its separate approval gate.


### F60 final-SHA verification addendum — 2026-12-26

The earlier #4665 closeout is superseded by this final verification. The final Integration tree is `1a05bd5acab04a2133bc43f5a2c20a8e1a883a37`; Build #4666 / Run `51939473037` completed with **10/10 jobs success** on this exact SHA.

- Android unit report artifact `17909270369` was downloaded and parsed: **695 tests, 0 failures, 0 errors, 0 skipped**. Debug and Release APK builds passed.
- Python validation: **643 tests**, successful (one explicitly skipped).
- API30 process/SQLite isolation passed both required cases: independent service processes with independent SQLite ledgers; completed Inbox survives receiver-process death and uses a fresh service epoch.
- Dual-AVD direct UDP passed: sender `10.0.2.17`, receiver `10.0.2.16`; instrumentation passed on both endpoints (`OK (1 test)` each); logs show `SENDER_ECHO_OK` and `RECEIVED_AND_ECHOED`. Both devices associated with the Netsim AndroidWifi; active Wi-Fi Network IDs were distinct (100/101), with dynamic fwmark routing validated.
- Final precision improvement in `LanChatStorePersistenceTest.java`: capture `beforeAttempt` immediately before reservation and assert persisted `lastAttemptAtMs >= beforeAttempt`, so the test proves the timestamp belongs to this reservation rather than merely being positive. This is test-only; no Store production code changed.
- F60 remains a **narrow test-only selective absorption**, not a branch-wide merge of ZL03 Batch A. The ancestry audit found the candidate branch contains additional separately scoped work, which remains outside this closeout.
- Energy/architecture: no product runtime thread, scheduler, timer, polling, scan, socket/listener/MulticastLock lifecycle or idle network activity changed. CI's one-shot emulator Wi-Fi association is harness setup only. No idle-power measurement was performed; no measured near-zero-energy claim is made.
- Production branch/runtime remains untouched: no merge, deployment, APK installation or real-device acceptance.

**Next:** refresh candidate ancestry and continue with the next independently registered, dependency-closed small batch; keep F61/PR #21 gated by G-M26 and separate approval.


### F61 / PR #21 gate audit refresh — 2026-12-26

PR #21 (`test: cover 899-byte Rescue2 fragment receive path`) remains OPEN and unmerged. Its head branch `integration/rescue2-fragment-899-regression-20261225` is one commit ahead and 172 commits behind current Integration; merge base is `69a035faad62d96dd06499d46d29d7de0b2d80d0`. The net PR delta is limited to `tests/test_rescue2_udp_listener_integration.py` (+35/-4) and `.github/workflows/build.yml` (+1), but branch-wide merge remains prohibited.

The PR's 899-byte authenticated fragment and bad-HMAC continuation coverage is useful, but it does **not** satisfy G-M26: the invalid packet is derived from the valid packet and retains the same `message_id`; the test waits for the rejection event and verifies a subsequent valid fragment succeeds, but does not prove bounded absence of any ACK or absence of an Inbox row for a distinct invalid message ID. Current Integration's existing 899-byte message test has the same gap. Therefore F61 remains gated, not absorbed or approved for absorption.

**Required G-M26 proof before any PR #21 absorption:** use a unique message_id for the invalid packet; explicitly assert no fragment/message ACK is emitted; assert no Inbox/received-message row is created for that invalid ID; then send a subsequent valid packet and prove its ACK/storage succeeds. Keep this as a separate isolated gate. A further, separate explicit approval is required before absorbing PR #21. No runtime/protocol change, Production change, or deployment is authorized by this audit.


### F61 / G-M26 isolated negative-ingress gate — CLOSED (2026-12-26)

- Isolated branch: `test/f61-gm26-no-ack-inbox-20261226`, based on Integration SHA `4bc57809c5a70a5b542a48e687e3607982b72d10`; final tested SHA `51cc84666e392b1f69bf3fdddff6941dfff93196`. No merge or cherry-pick to Integration was performed.
- Final test-only delta against the isolated branch base: `tests/test_rescue2_udp_listener_integration.py` +42/-4; `.github/workflows/build.yml` +1 branch-filter line. No production Python/Android source changed.
- Run #4668 / [51941245697](https://github.com/shua00/rebackmyphone3/actions/runs/51941245697) completed with **9 jobs success, 1 Android build job skipped by path-based change detection; all jobs terminal**. Python: **643 tests, 0 failures, 1 skipped**. The real UDP listener 899-byte test passed.
- G-M26 proof: bad-HMAC packet carries unique `listener-invalid-899`; sender observes no UDP response during the bounded 250 ms rejection window; SQLite `received_chat_messages` has zero rows for that ID; next valid fragment receives both `chat.fragment.ack` and `chat.ack`, persists, and reassembles. The received-event count was corrected to count only authenticated packets; the first run's sole failure was that test expectation, not product behavior.
- API30 E4 process/SQLite job passed. Its report contains 7 cases: 2 required independent-process/ledger cases passed; 5 unrelated network/dual-AVD cases were skipped by that job's filters. Separate dual-AVD job passed `OK (1 test)`: sender `10.0.2.16`, receiver `10.0.2.17`, Wi-Fi Network 100, wlan0 routes present, `SENDER_ECHO_OK` and `RECEIVED_AND_ECHOED` confirmed. The Android build job was skipped because this delta did not touch Android build inputs; the E4 jobs did build the Debug app/instrumentation APKs.
- **Gate interpretation:** G-M26's negative-ingress proof is now satisfied on the isolated test branch. PR #21 remains OPEN/unmerged and is **not** absorbed: its own branch still lacks these explicit distinct-ID/no-response/no-Inbox assertions. A separate explicit approval is still required before any PR #21 absorption. Do not branch-wide merge.
- Code/energy cost: +42/-4 test lines and one CI branch-filter line only. No production listener, socket, worker, scheduler, timer, polling, scan, multicast-lock lifetime, idle network activity or protocol behavior changed. The 250 ms timeout is test-only; explicit Wi-Fi association is emulator harness setup. No idle-power measurement, so no measured near-zero-energy claim.
- Production remains runtime-untouched: no merge, deployment, APK installation or real-device acceptance.


## 35. F62 Peer×Path route admission survives peer-wide compatibility-marker CAS race — Integration closeout (2026-12-26)

**Candidate ancestry and scope.** The selected source was the later multipath descendant `test/lan-multipath-unified-repair-20261213` (HEAD `81404edc6b0be905a943d72bed38e48c9823b9c0`; merge base with Integration `3f48995e857212dd42b94063f9e2e398511f8161`; 1038 commits ahead / 954 behind). Its lineage is B `test/lan-multipath-acceptance-b-20261213` → C `test/lan-multipath-runtime-c-20261213` → D unified repair; the selected peer-route admission behavior was extracted from this lineage. **No branch-wide merge or cherry-pick was performed.**

**Defect and correction.** `lan_peers.peer_id` is the SQLite primary key, and `upsertPeer()` uses conflict replacement. Concurrent authenticated `peer.hello` traffic for one Peer over STA and AP can therefore replace the single peer-wide compatibility row between path-specific Registry admission and `markPeerRouteRegistryAdmitted()`. Previously a failed marker CAS returned early, withholding challenge-waiter completion even when the exact authenticated Peer×Path binding remained current. Integration now rechecks ingress and the exact current Registry binding: a current path releases its waiter even when the peer-wide marker lost the CAS; only compatibility-cache promotion is withheld. Stale ingress or retired path still blocks release/cache promotion. The existing discovery-backoff reset is retained after current path admission. Message-scoped Outbox recipient snapshots and authenticated message ACK semantics are unchanged.

**Implementation delta (one functional batch).** Final tested Integration SHA `e45bb4f71e8c75fd9eae148de718e7f8ce100f1f`; three commits from batch base `3bb56b3563b7bf5a0fd4e5405f52b3a0f33dd705`. Four files, net **+212/-19**: `TrackingService.java` +42/-19; new pure `LanPeerRouteAdmissionPolicy.java` +18; new `LanPeerRouteAdmissionPolicyTest.java` +112; new `tests/test_android_peer_route_admission_contract.py` +40. No unrelated multipath/Rescue2 feature was absorbed.

**CI evidence.** Final Build #4671 / Run `51943406705` completed **10/10 jobs success** on final SHA. Python: **644 tests, 0 failures, 1 skipped**. Android unit report: **697 tests, 0 failures, 0 errors, 0 skipped**; both new Java policy/SQLite+Registry tests passed. Debug and Release APK builds succeeded. API30 E4 process/SQLite report: 7 cases, 2 required independent-process/ledger cases passed, 5 filtered skips. Dual-AVD direct UDP passed: sender `10.0.2.17` (Wi-Fi Network 101) → receiver `10.0.2.16` (Network 100), `wlan0` routes present, `SENDER_ECHO_OK`, `RECEIVED_AND_ECHOED`, and instrumentation `OK (1 test)`.

E4 Gate 1 #155 on the same runtime code initially failed during sender ACK Listener-instance publication. The failed job was rerun without changing assertions or code; attempt 2 completed successfully. Logs confirmed two 2700-character messages were ACKed and committed to Inbox, fragment-restart recovery restored eight acknowledged fragments and committed the final message, and an ACK after lease revocation was committed while the old Socket/Path were no longer current.

**Cost, energy and boundaries.** Runtime delta is confined to the existing peer-challenge completion path plus a pure boolean policy. No new production thread, executor, scheduler, timer, polling loop, scan, listener, socket, multicast lock, idle network activity or periodic wakeup. The added sockets/SQLite operations in the regression are Robolectric test fixtures only. CI emulator Wi-Fi association/route repair is harness setup. No idle-power measurement was made; do not claim measured near-zero energy. Production branch runtime, deployed APK and real devices remain untouched.



## 36. F63 Exact Peer×Path outbound suppression preserves authenticated ACK ingress — Integration closeout (2026-12-26)

**Candidate ancestry and selection.** F63 was sourced from the later B→C→D multipath lineage, candidate `test/lan-multipath-unified-repair-20261213` (HEAD `81404edc6b0be905a943d72bed38e48c9823b9c0`; merge base `3f48995e857212dd42b94063f9e2e398511f8161`; 1038 ahead / 954 behind Integration). Only the narrow exact-path dispatch-failure behavior was extracted. The candidate's original route-removal semantics were **not** copied as-is; no branch-wide merge/cherry-pick occurred.

**Final behavior.** A real UDP `IOException` before any datagram is successfully dispatched marks only the exact current `PeerRoute` as `dispatchSuppressed`. The route and Listener lease remain current for authenticated reverse ACK ingress, but `LanAdaptiveRouteSelector` excludes it from both primary and fallback outbound selection. The send-boundary guard also blocks the single-listener SQLite cached-endpoint fallback from bypassing this suppression. The marker is idempotent and bound to the exact current route object: a stale failure cannot suppress a replacement route, another peer, or another path. A fresh authenticated `peer.ack` creates a new route and clears suppression. If any fragment has already been dispatched, the route is preserved so ACKs for those fragments can still be accepted.

If another authenticated outbound path remains, it becomes eligible without reopening discovery. If no alternate outbound route remains, the existing peer-discovery cooldown is reset; discovery is deferred to the next existing Outbox wake/event. No immediate scan or new timer is created.

**Code and test cost.** Final tested Integration SHA `8c46d8948f0136ad42dd985261966050745efae3`. Relative to F62 runtime SHA `e45bb4f71e8c75fd9eae148de718e7f8ce100f1f`, F63 spans 11 files, **+386/-13**: four runtime files `TrackingService.java` (+56/-4), `LanChatPathRegistry.java` (+30), `LanAdaptiveRouteSelector.java` (+7/-5), `LanChatRetryPolicy.java` (+9); seven test/contract files (+284/-4), including six focused Java unit cases and real send-entry fallback assertions. No unrelated candidate functionality was absorbed.

**CI evidence.** Build #4682 / Run `51948334386` completed **10/10 jobs success** on the final SHA. Android unit tests: **703, 0 failures, 0 errors, 0 skipped**. Python: **646, 0 failures, 1 existing skip**. Debug and Release APK builds passed. API30 E4 process/SQLite report: 7 cases, 2 required independent-process/ledger cases passed, 5 filtered skips. Dual cold-boot AVD topology smoke passed: `10.0.2.16` ↔ `10.0.2.17` on `wlan0`, bidirectional ping and UDP echo, sender/receiver instrumentation `OK (1 test)`.

E4 Gate 1 #161 / Run `51948334398` passed. Evidence includes natural discovery with zero initial recipients and one message-scoped recipient admitted only after authenticated `chat.ack`; two 2700-character messages were committed to receiver Inbox; receiver restart recovered eight fragment ACKs and completed bitmap `111111111`; and an ACK was committed after the old Listener lease was revoked while the old Socket/Path were no longer current. Sender/receiver instrumentation completed `OK (1 test)`. Gate #160's first attempt exposed a test snapshot timing race (cache promotion completed after the earlier break condition); same-SHA attempt 2 passed, and #161 tightened the wait condition to include the cache state it asserts.

**Energy and lifecycle review.** Runtime change is one in-memory suppression boolean per current PeerRoute plus eligibility checks at existing selection/send gates. No new production thread, executor, scheduler, timer, polling loop, scan, listener, socket, multicast lock, periodic wakeup, or idle network traffic. Listener/Socket lifetime is unchanged; the failed path remains available for authenticated inbound ACKs. The only discovery effect is resetting the existing cooldown when no alternate outbound route remains; work waits for an existing Outbox wake/event. No idle-power measurement was made, so no measured near-zero-energy claim is made.

**Production boundary.** Production runtime branch remains unchanged: no runtime merge, deployment, APK installation, or real-device operation. F61 G-M26/PR #21 remains isolated and unmerged pending its separate approval gate.



## 1305. Integration F64 fragment rejection diagnostics and non-mutation tests — 2026-12-26

This is a test-only Integration closeout; it does not change production runtime behavior.

- Current Integration HEAD: `60ea90160c6838d503030789e3a0491b0c48a79e`. F64 is the single test-only commit after F63 SHA `6ee1609e80f6442f99662c5cbf9f6e86df29ac71`; changed file: `tests/test_lan_p2p_core.py`, +62/-0.
- Added `test_fragment_rejection_reason_classifies_metadata_encoding_and_length` for valid metadata, invalid metadata, invalid Base64 and invalid decoded length.
- Added `test_fragment_storage_rejection_reasons_are_specific_and_non_mutating` for session metadata conflict, fragment content conflict, session-capacity rejection and cache-capacity rejection. It verifies retained data remains unchanged and rejected sessions leave no stored rows.
- Build #4684 / Run `51950390158` tested the exact HEAD: 9 jobs success, 1 path-gated Android build job skipped; all jobs terminal. Python 648 pass / 1 existing skip. API30 independent-process/SQLite and dual-AVD direct UDP jobs passed.
- Code/runtime cost: 1 test file, +62/-0; no Java/Python service runtime, Android app runtime, workflow, schema, dependency, listener, socket, thread, timer, polling, scan or network behavior changed. No idle-power measurement was needed or claimed.
- F61 G-M26 remains an isolated passing evidence gate on SHA `51cc84666e392b1f69bf3fdddff6941dfff93196`, Build #4668 / Run `51941245697`; PR #21 remains OPEN/unmerged and separately approval-gated.
- Branch inventory refresh returned 45 branches. INIT-04 readiness-state separation was subsequently handled by F65; see §1306 and `DEVICE_FINDER_F65_LAN_LISTENER_READINESS_20261226.md`. Fragment-build WakeLock instrumentation remains held; no whole-branch merge or Production runtime promotion is authorized.



## 1306. Integration F65 — INIT-04 LAN Listener ingress readiness selective absorption — 2026-12-26

- **状态：** `CLOSED_WITH_EVIDENCE`（Integration only）。不表示完整 INIT-04 branch absorption，也不表示 Production promotion 或 DEVICE_VERIFIED。
- **基线 / 最终 SHA：** F64 baseline `60ea90160c6838d503030789e3a0491b0c48a79e`；F65 final Integration HEAD `b7edfa6a009db60182589364add7c4ff00b05dfb`。最后一笔运行时代码 SHA `c053fa7dd434ec3d75ff34ebe16e531e031db916`；其后仅测试夹具修正。
- **候选来源：** `test/lan-p2p-recovery-init04-integration-20261217` HEAD `e2e72ea1e1b509f35fbc48379a6ec61fa4576908`，继承基线 `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131`。仅选择性吸收 LAN ingress readiness；候选中的 Core startup worker / startup READY 改造未吸收。
- **实现：** 引入 `UNKNOWN`、`UNAVAILABLE_NO_PATH`、`STARTING`、`READY`、`FAILED`、`DESTROYED`。READY 以精确 Listener owner、bound Socket、live worker、当前 Lease / PathVersion 和 required exact-owner MulticastLock 为条件。状态转换在现有事件/锁序下持久化至 `device_finder_prefs`；旧 Listener generation/finalizer 不能覆盖新 Listener 状态。
- **代码/测试成本：** Runtime 2 files +145/-0；tests 3 files +85/-2。无协议、SQLite schema、Python 服务、CI workflow、依赖或模块变化；无新增 timer、polling、worker、scan、socket、listener、WakeLock 或 MulticastLock。
- **最终 CI：** Build #4698 / Run `51955451274`，精确 tested SHA `b7edfa6a009db60182589364add7c4ff00b05dfb`，10/10 Jobs success。Android 705 tests / 0 failures / 0 errors / 0 skipped；Debug unit/build 与 slim Release build 成功；API30 process/SQLite isolation 和 dual-AVD direct UDP smoke 成功。双 AVD Sender `SENDER_ECHO_OK`，Receiver `RECEIVED_AND_ECHOED`，双方 instrumentation `OK (1 test)`。
- **独立 E4 Gate：** Gate 1 #167 / Run `51954664032`，tested runtime SHA `c053fa7dd434ec3d75ff34ebe16e531e031db916`，1/1 success。最终 SHA 后续只有测试变化。
- **中间失败已修复并由最终 SHA 复测：** retry test startup race（awaitStartup 后注入故障）；反射 `Method` 类型未限定；awaitStartup checked exception 未声明；一次中间双 AVD UDP smoke 无 echo。最终 #4698 对精确最终 SHA 完整复测通过，705 项单测全绿且双 AVD echo 成功。详细 Run/Job 和失败原因见 F65 review。
- **能耗复核：** 事件驱动、仅状态变化异步写 SharedPreferences；无新增周期性唤醒、轮询、扫描、网络流量或资源生命周期。未做真机 idle-power 测量，不声称实测近零能耗。
- **专项证据：** `docs/repair-reviews/DEVICE_FINDER_F65_LAN_LISTENER_READINESS_20261226.md`；专题进度 `docs/LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md` §3.51。
- **Production 边界：** Production authority HEAD `441f4edb8390b8ad83a3cf32fb1a35ec123c9e69` 未修改。无 PR merge、无部署、无 APK 安装、无服务重启、无真机/OEM 验收。
- **下一项唯一主任务：** ancestry-first selective convergence；窄审计 INIT-04 候选中尚未吸收的 Core startup readiness 状态增量。当前 Integration 已有 one-shot `startupThread`，先确认能否复用现有 worker 发布状态，不得引入第二 worker/scheduler。F02、optional-AP ambiguity、F48、F49、F51/F07 等已关闭项不得重复吸收。



## 1307. INIT-04 Core startup readiness selective audit — 2026-12-26

- **Status:** `READ_ONLY_REVIEWED / ADAPTATION_REQUIRED`; no runtime/test/workflow changes.
- **Baseline:** Integration review HEAD `7b129f8ca311e28e46a8953ffdc0e227c866d0fe`; F65 remains closed on tested code/test SHA `b7edfa6a009db60182589364add7c4ff00b05dfb`, Build #4698 / Run `51955451274`, 10/10 Jobs success, Android 705 tests / 0 failures / 0 errors / 0 skipped.
- **Candidate:** `test/lan-p2p-recovery-init04-integration-20261217` HEAD `e2e72ea1e1b509f35fbc48379a6ec61fa4576908`; historical Build #4029 / Run `49858388723` tested `6bd346eb9cbd642e920212b5c62a048d19ce18f4`, 10/10 success. Candidate is 58 commits ahead of that tested SHA; targeted startup method bodies/tests are unchanged, but the current candidate branch as a whole has no corresponding current full-CI claim.
- **Increment:** Core startup stage/outcome/failure persistence, Service-instance writer ownership, startupReady, one-shot worker lifecycle gate, selfHeal coalescing and event-triggered full-startup retry. F65 already provides the separate LAN ingress state; Core READY must not depend on LAN READY.
- **Adaptation blockers:** (1) candidate reads/writes startup SharedPreferences before foreground promotion; (2) startup retries have no startup-specific attempt cap/backoff; (3) tests named “persisted” do not read persisted startup keys; (4) stale-writer owner check and commit are not serialized across Service instances; (5) no full worker success test proves Core READY with LAN UNAVAILABLE_NO_PATH; (6) selfHeal helper tests need a production-entry concurrency regression.
- **Resource review:** one existing one-shot worker, no new scheduler/timer/polling/scan/Listener/Socket/lock lifetime. Stage persistence adds startup-time disk commits; repeated event-triggered full retries can repeat initialization. No idle-power measurement.
- **Decision:** do not absorb as-is or copy the candidate TrackingService. A minimal Integration adaptation may reuse the existing startupThread, but it introduces a new persistent Core readiness model and retry semantics; obtain explicit approval before implementation.
- Detailed evidence: `docs/repair-reviews/DEVICE_FINDER_INIT04_CORE_STARTUP_READINESS_AUDIT_20261226.md`.


## 1308. Integration F66 — Core startup readiness selective absorption closeout — 2026-12-26

- **状态：** `CLOSED_WITH_EVIDENCE`（Integration only）；不表示 Production promotion、部署或设备验收。
- **基线 / 最终代码测试 SHA：** 基线 `50209af457d1a067091b8b0de60d6cded8f9d71e`；最终 F66 代码/测试树 `cda257f706b5eeb2dae74fda826bb78a14cf77cf`，7 commits ahead / 0 behind。
- **实现范围：** Core startup readiness 与 F65 LAN Listener ingress readiness 分离；复用既有 one-shot `startupThread`；前台提升后访问 startup SharedPreferences；持久化 stage/outcome/failure/Service owner/attempt；每 Service instance 最多两次尝试；已有 selfHeal event 驱动恢复并 coalesce；通过 process-wide lock 串行化 owner handoff、worker admission 与持久化写入。
- **代码成本：** 3 files，合计 +561/-7。Runtime `TrackingService.java` +203/-3；新增 `TrackingServiceCoreStartupReadinessTest.java` +351；Python source contract `tests/test_lan_p2p_core.py` +7/-4。无协议、SQLite schema、依赖、Python 服务 runtime 或 workflow 改动。
- **Build #4705：** Run `51962711255`，精确 SHA `cda257f706b5eeb2dae74fda826bb78a14cf77cf`，10/10 Jobs success；Android 712 tests / 0 failures / 0 errors / 0 skipped；F66 专项 7 tests 全通过。Debug/Release build、API30 process/SQLite isolation、dual-AVD direct UDP smoke、Python、Windows socket binding、three-node simulation、Rescue2 Windows/Linux validation 均通过。
- **E4 Gate 1 #170：** Run `51962680859`，runtime SHA `383b88c762b8b91a2ed70c58d961b2cf6bd3e60c`，Attempt 2 终态成功。两个独立冷启动 AVD 的生产 UDP delivery 通过。Attempt 1 同 SHA 曾触发 Wi-Fi-loss Path Revision assertion；未改断言，同 SHA Attempt 2 通过，保留其时序敏感/偶发风险，不宣称竞态绝不可能。E4 runtime `TrackingService.java` blob 与 Build #4705 最终树一致，后续差异仅测试/静态 contract。
- **收益：** 明确且持久化 Core readiness；无 LAN path 时 Core 仍可 READY；启动失败和重试状态可诊断；重试有界；避免重复 selfHeal wake；旧 Service instance 无法越权发布状态或 admission worker。
- **能耗/资源：** 事件驱动 one-shot；无第二 worker、scheduler、periodic timer、polling、scan；无新增 Listener/Socket/WakeLock/MulticastLock 生命周期；持久化仅在 startup transition。未测 idle CPU/wakeups/network traffic/battery，不声称实测近零能耗。VPN/mobile/hotspot/OEM 组合路径未由本批 E4 专项覆盖。
- **详细 review：** `docs/repair-reviews/DEVICE_FINDER_F66_CORE_STARTUP_READINESS_20261226.md`。
- **Production 边界：** Production runtime untouched；无 merge/promotion/deploy/install/service restart/real-device test。PR #22 closed/unmerged；临时远程 source branch 尚未删除（当前工具不支持删除），不再作为工作线。
- **下一项：** 重新按 Git ancestry 刷新候选队列，选择一个依赖闭合的下一批；继续仅在 Integration 工作，不新建分支。


## 1309. Integration F61 — G-M26 rejected UDP no-ACK/no-Inbox proof — 2026-12-26

- **状态：** `CLOSED_WITH_EVIDENCE`（Integration only）。
- **来源：** `test/f61-gm26-no-ack-inbox-20261226`，source HEAD `51cc84666e392b1f69bf3fdddff6941dfff93196`。三个 source-only commits 经文件内容对比后分类：authenticated-only receive-event counting 已存在；F61-only workflow trigger 不需要进入长期 Integration；真正缺少的是拒绝包无 UDP response / 无 Inbox row 的直接证明。
- **吸收提交 / 测试 SHA：** `f8097ab3dd502ba83a2bff8a86a9756faa0d12a8`。
- **代码成本：** 仅 `tests/test_rescue2_udp_listener_integration.py` 一个测试文件；运行时代码 0 行改动；协议/Schema/依赖/workflow 0 改动。
- **测试补强：** 独立 invalid message ID `listener-invalid-899`；保持合法 schema 与 899-byte 长度，仅破坏 HMAC；等待 authentication_failed；断言无任何 UDP response；直接查 `received_chat_messages` 确认无 Inbox row；随后恢复 sender timeout 继续 valid-after-reject 回归。
- **Build #4706：** Run `51966528787`，精确 SHA `f8097ab3dd502ba83a2bff8a86a9756faa0d12a8`，终态 success。9 个实际执行 Jobs 全部成功，条件 APK build job skipped。Python communication services、Rescue2 Linux/Windows、Windows socket binding、three-node Linux/Windows、Android E4 dual-AVD direct UDP smoke、Android E4 process/SQLite isolation 全部通过。
- **历史来源证据：** F61 Build #4668 / Run `51941245697`，source SHA `51cc84666e392b1f69bf3fdddff6941dfff93196`，9 个执行 Jobs 成功；仅作来源佐证，最终吸收以 Build #4706 为准。
- **收益：** 直接证明认证拒绝包不会产生 ACK/任何 UDP response，也不会写入 Inbox；唯一 message ID 避免把先前合法包 ACK 误判为拒绝包 ACK。
- **能耗/资源：** 纯测试变更，不影响产品 runtime、idle CPU、wakeups、network traffic、polling/timer/scan、Listener/Socket/WakeLock/MulticastLock 生命周期；无功耗测量，也不作近零能耗测量声明。
- **详细 review：** `docs/repair-reviews/DEVICE_FINDER_F61_GM26_NO_ACK_INBOX_20261226.md`。
- **Production 边界：** Production runtime untouched；无 PR merge、deploy、APK install、service restart 或真机/OEM test。
- **分支清理：** F61 剩余唯一未吸收差异为隔离分支专属 workflow 触发配置，已确认不是 Integration 需要的产品或测试增量。相关行为及验收证据已保存，F61 远程分支可删除（删除前仍需确认没有开放 PR 或其他外部依赖）。


## 1310. 44-branch second-pass lineage-first audit checkpoint — 2026-12-27

- **Status:** `PASS_A_COMPLETE / PASS_B_FEATURE_CURRENTIZATION_PENDING`; this is not a declaration that all 42 source branches' feature semantics are closed.
- **Exact pre-audit baseline:** Integration `9f4b45b9b0e3ba9aeecde84f0e4ff130a4516d0c`; Production `1327b49f9768554cbab9b6e9927e8c630acea86b`; remote inventory 44 total / 42 source branches.
- **Completed in Pass A:** recomputed current Integration compare metadata for all 42 source branches; directly verified INIT-04/Stage-0, Snapshot/Multipath, B01/Startup, and Source Identity/RS-CH ancestry; verified ZL03 A/B/C ancestry and D/PR17 divergence; identified stale B01 direction and stale PR17 row-19 disposition.
- **Important open nodes:** Cross-Platform/PR #19 (173 changed paths; Draft/Open/Unmerged); P0 Primary parallel candidate (146 ahead / 17 changed paths, with completed F48–F51/F46/F47/F07 slices excluded); RS/CH final (910 ahead / 100 changed paths); PR #17 ZL03 aggregate (199 ahead / 45 changed paths; Open/Unmerged); PR #21 899-byte chat.fragment positive-path test (Open/Unmerged); Fragment Build Observability (16 commits / 4 paths unique relative to Cross-Platform; WakeLock deferred).
- **Already closed work excluded from re-absorption:** F02, optional-AP ambiguity, F07, F46/F47, F48–F51, F60–F63, F65 and F66 unless concrete new regression evidence appears. F61 G-M26 does not close PR #21's separate chat.fragment positive-path gap.
- **Next:** Pass B feature-level currentization using the later endpoint of each verified lineage; do not repeat fully inherited predecessor reviews. Preserve the 173-path PR #19 inventory and existing PR17/ZL03 A-D feature dispositions. No whole-branch merge, no new branch, and no Production runtime change.
- **Detailed record:** `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md`; lineage map and cumulative-ledger corrections are appended to their existing Integration documents.
- **Resource boundary:** this checkpoint is documentation-only; no runtime resources or idle-energy behavior changed. No idle-power measurement or near-zero-energy claim.


## 1311. 44-branch convergence completion plan — 2026-12-27

- **Programme:** `DF-44-CONVERGENCE-2026-12-27`; status `PLANNED / READY_TO_RESUME`.
- **Canonical plan:** [DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md](repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md).
- **Audit input:** [DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md](repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md). Pass A is complete; Pass B feature-level currentization and final disposition remain. Do not treat the 42 source branches as 42 independent absorption jobs.
- **Batch order:** BC-01 RS/CH F54/F56 security and F57 rejection/F55 evidence; BC-02 PR #21 fragment positive-path assertion reconciliation; BC-03 P0 12 static-contract mapping; BC-04 Fragment Timing/WakeLock disposition; BC-05 PR #17 residual-path reconciliation; BC-06 Cross-Platform U28 atomic Recovery Snapshot; BC-07A U39 provenance then BC-07B Python Recovery Worker lifecycle; BC-08A three-service E2E then BC-08B graceful shutdown; BC-09 final 44-branch disposition and cold-start rehearsal.
- **Important ID collision correction:** Integration already uses F62 for Peer×Path route admission and F63 for Peer×Path outbound suppression, both closed with evidence. Do not reuse F62/F63 to name Cross-Platform three-service E2E or Python Recovery Worker work. Use descriptive feature names until a unique ID is reconciled in the authoritative ledger.
- **Important evidence reconciliation:** F61 G-M26 no-response/no-Inbox proof is already absorbed; it is not PR #21's separate schema-valid 899-byte `chat.fragment` positive-path assertion. A continuation snapshot said the relevant PR #21 test functions were byte-identical, while the second-pass audit recorded differing source/current test Blobs. BC-02 must compare live test bodies/assertions and resolve this discrepancy before disposition. Do not merge/close PR #21.
- **Ordering:** Cross-Platform remains last among source-lineage integration work. U28 precedes U39 and Python Recovery Worker adoption; three-service E2E/shutdown follow stable runtime seams.
- **Closeout rule:** branch-level disposition and feature-level disposition remain separate. `BRANCH_CONVERGENCE_COMPLETE` requires every live branch and meaningful unique feature delta to have an explicit final disposition, required Integration CI terminal, no unexplained residual, and synchronized audit/convergence/workstream records. It does not mean all branches are merged or all candidates absorbed.
- **Recovery:** On resume read Production GOVERNANCE_MASTER + WORKSTREAM_REGISTER, then this Integration register, the canonical plan, second-pass audit, and relevant closeout evidence; refresh live Production/Integration HEAD, source refs, Blobs, PRs and CI before acting. First resume action: BC-01 live F54/F56/F57/F55 currentization. No implementation without specific authorization.
- **Boundaries:** Integration only; no new/temporary branch, whole-branch merge, PR closure, Production runtime promotion, deployment, install, service restart or device operation. Every batch records benefit/cost, exact tested SHA and all CI jobs, compatibility, event-driven/idle-energy/resource assessment and unverified measurements.


## 1312. Current programme handoff pointer — 2026-12-27

- **Current continuation:** [DEVICE_FINDER_CONTINUATION_20261227.md](repair-reviews/DEVICE_FINDER_CONTINUATION_20261227.md).
- This handoff is the short recovery card for programme `DF-44-CONVERGENCE-2026-12-27`; the canonical detailed batch sequence and exit criteria remain in [DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md](repair-reviews/DEVICE_FINDER_44_BRANCH_CONVERGENCE_COMPLETION_PLAN_20261227.md).
- For a new conversation, first follow Production `NEW_SESSION_RESUME_PROMPT.md` and Production governance; then read this Integration register, this continuation, the canonical plan and second-pass audit.
- First resume action remains BC-01 live RS/CH F54/F56/F57/F55 currentization. This is not an implementation authorization.


## 1313. Mandatory post-absorption third-party audit and field issue recheck — 2026-12-27

- **Programme:** `DF-44-CONVERGENCE-2026-12-27`; downstream phase `BC-10`.
- **Canonical procedure:** canonical convergence plan §8; short recovery card: `docs/repair-reviews/DEVICE_FINDER_CONTINUATION_20261227.md`.
- **Ordering:** relevant audit/field findings must be cross-mapped and may be closed with evidence during BC-01–BC-09 when the absorbed/fixed slice proves resolution. BC-10 starts after BC-09 as the comprehensive residual sweep of all issues not already closed; it does not defer in-batch issue closure. A physical-device verification layer remains open until separately authorized device evidence exists.
- **BC-10A / WS-AUDIT:** issue-by-issue second pass over U-01–U-38 and AUDIT-001–004 against post-absorption Integration. PAUSE-007 original-material integrity/provenance gate remains binding. Preserve source IDs; do not presume all findings are defects or open.
- **BC-10B / WS-FIELD:** issue-by-issue second pass over PHONE-ISSUE-0001/#4029, LT-01–LT-24, ZTE long-message evidence, Rescue2 899/660-byte ValueError, E4/E5 and recorded ZTE/Note8/Redmi feedback. Reconcile the latest evidence inventory before stating logs are missing. Root cause UNKNOWN remains UNKNOWN until supported by message-level evidence.
- **No CI/device conflation:** CI/AVD/process evidence cannot close an OEM/physical-device-only issue. Physical-device testing needs explicit user authorization and exact installed APK SHA, build, device/API/OEM, network topology, reproduction and raw logs.
- **Mandatory issue fields:** original source IDs/evidence/hash; expected/actual/reproduction; severity and affected topology; root-cause confidence; current Integration commit/Blob; fix and regression tests; exact tested SHA/Run/all job conclusions; AVD/process/device evidence tier; residual risk and energy/resource assessment; final disposition or deferral gate.
- **Status separation:** BC-09 may report `BRANCH_CONVERGENCE_COMPLETE` while BC-10 remains open. Do not claim `AUDIT_RECHECK_COMPLETE`, `FIELD_ISSUE_CLOSURE_COMPLETE` or `DEVICE_VERIFICATION_COMPLETE` until their separate criteria pass.
- **Important:** absorption/supersession of a source branch never automatically closes a third-party audit finding or field issue. Re-evaluate every original finding against the resulting current Integration baseline; do not repeat completed work without new evidence.


## 1314. BC-01 RS/CH live security and acceptance-tool currentization — 2026-12-27

- **Programme / batch:** `DF-44-CONVERGENCE-2026-12-27` / `BC-01`.
- **Status:** `COMPLETE / F54_AND_F56_FIXED_AND_VERIFIED / F57_REJECTED / F55_PARTIAL`.
- **Live refs rechecked:** Production `feature/lan-p2p-v2-only` HEAD `22ca1da4d741045a8cc9ce944edd8d7fc655ecda`; Integration final `integration/device-finder-mainline` HEAD `46ffb38679ab5dad762ec5ba37b1c5382bc56385` (BC-01 code/workflow closeout); RS/CH final `fix/rs-ch-minimal-packages-20261213` HEAD `6e5284898c7672e29bb70506da78d030725d33b6`; Source Identity predecessor `fix/source-identity-header-safety-20261213` HEAD `6a927db839ac344a77f39b84e5241a68294ed364`.
- **Lineage correction:** RS/CH final is 45 commits ahead / 0 behind its Source Identity predecessor, with 7 unique paths. `unify_headers.py` and `tests/test_unify_headers_safety.py` are inherited unchanged from that predecessor (source Blob `1a197616f142c5f473086f6aa534a17b95cd207c` and `5535fb6d05863b9d6a9394c164785a02fc372920` respectively); F56 is therefore an inherited security slice, not one of the 45 unique commits. It remains in BC-01 because it affects the current Integration tool and must be currentized, not because it is a new RS/CH commit. Do not re-audit the predecessor's unrelated inherited history.
- **Current compare:** RS/CH final versus Integration is 910 ahead / 1018 behind, merge-base `3f48995e857212dd42b94063f9e2e398511f8161`; these are history counts, not feature counts. Integration HEAD is `ee39ebf...`, not the older second-pass audit baseline `9f4b45b...`.

### F54 — Python package dependency identity closure
- Implemented on Integration: new tools/package_python_component.py, tools/generate_build_identity.py, and root build_identity.py; RS/CH startup now calls the fail-closed verifier. The generated identity records the exact shared runtime closure (build_identity.py, lan_p2p_core.py, lan_p2p_network_paths.py); runtime verification rejects an incomplete/extra dependency set, missing dependency, hash mismatch, component source mismatch, malformed manifest and symlinked manifest/source/dependency. Package generation rejects symlinked source dependencies and output-path traversal/symlink escape, writes identity atomically, and checks source bytes against the manifest before archive creation.
- Acceptance: 7 focused package/identity tests; actual RS and CH archives built and checksum-verified on both Ubuntu and Windows in Actions Run #4711. Each archive contains the expected 8 files and exact runtime dependency closure.
- Disposition: FIXED_AND_VERIFIED for the package identity/dependency-closure slice. No third-party U/AUDIT or field PHONE/LT issue is closed by this batch without an exact source-ID mapping; residual issue review remains required.

### F56 — Header Tool backup and transactional write safety
- Implemented on Integration: .header_backup must be a real in-repository directory; repository-relative restore paths and every existing parent/target are checked for symlinks; the whole batch is preflighted before any write; all backups are created before source replacement; each source write is atomic; a later write failure restores all already-written files from pre-transaction bytes and reports rollback failures. Existing backup collisions block the batch. Default CLI mode is read-only audit, --dry-run previews, and mutually exclusive --apply is required for write/restore operations.
- Acceptance: 5 focused tests cover default read-only behavior, backup-root symlink, nested symlink parent, existing backup collision and injected mid-batch write failure with rollback. Full Python suite passed on final HEAD.
- Disposition: FIXED_AND_VERIFIED for static symlink/path escape and transactional write-failure cases. Residual boundary: the tool does not use directory-FD/openat locking against an actively concurrent hostile filesystem path swap; it is intended for a trusted local repository workspace. This limitation is explicit rather than claiming race-proof filesystem confinement.
- Lineage note: F56 remains inherited from Source Identity predecessor, not a unique RS/CH 45-commit delta; its current Integration security slice has now been safely adapted.

### F57 — ADB batch downloader
- Candidate `rescue2.py` Blob `3ba7bdf8510e3ecc8f7c202eae66aff71d7a1ad8`; test Blob `766cbca85bb3c2b8f01a1665cb7b9325fd1fc8f7` (26 test methods).
- The downloader asks for a Token whenever the URL contains the substring `github`, sends it as Bearer Authorization without a strict HTTPS host allowlist, does not establish redirect credential stripping, copies response bytes without a total-download cap, and extracts ZIP contents without aggregate expanded-byte/file-count limits. Existing tests cover user/device selection, bounded ADB workers, temporary-file cleanup and ZIP path traversal, but not these credential/resource boundaries.
- **Disposition:** `REJECT CURRENT IMPLEMENTATION / NO ABSORPTION`. Do not port the current downloader or use its tests as evidence of safe download behavior. A future redesign is a separate security-reviewed scope.

### F55 — isolated RS/CH startup evidence
- Candidate harness Blob `30554c10a2b526d38607807f4858d11752f3b5db` starts RS and CH independently in temporary directories, checks readiness, isolated DB/log creation and build-identity status, then sends SIGTERM and checks port release. Its readiness loop polls every 200 ms for at most 20 seconds; this is bounded test-only polling, not a production idle loop.
- This does not prove RS+CH+SV end-to-end message exchange, DB integrity under traffic, simultaneous independent startup/restart combinations, or Windows RS/CH lifecycle. Existing Windows lifecycle evidence found in this candidate is server2-focused and cannot substitute for those cases.
- **Disposition:** `PARTIAL / REUSE WITH LIMITATIONS`. Extend the existing harness only if the adopted package slice requires it; do not claim three-service or cross-platform acceptance from this test.

### BC-01 implementation, issue mapping and final acceptance

- Integration commits: a43d67a7705364566b3796374819dda6259d7150 (initial F54/F56 implementation); 62dbeed9cfe7352600046d805e8dab536af25a81 (complete shared dependency closure and output-path containment); 785363ecb3d1445c4dcf516dd1c58ca13127e3bf (read-only-by-default Header Tool and fail-closed missing dependency); 0673592c0a9d8e46b130127ee6565aaffda429d9 (invalid-manifest classification and test correction); 46ffb38679ab5dad762ec5ba37b1c5382bc56385 (cross-platform real-package CI acceptance).
- Final CI: Actions Run #4711 / ID 51981507877, exact HEAD 46ffb38679ab5dad762ec5ba37b1c5382bc56385, conclusion success. All 12 jobs reached terminal state and passed: 660 Python tests (1 skipped); RS/CH actual package build and checksum verification on Ubuntu and Windows; Windows socket binding; Windows/Ubuntu three-node simulator; Windows/Ubuntu Rescue2 diagnostic reference model; Android E4 independent-process/SQLite isolation; Android E4 dual-AVD direct bidirectional UDP; Android APK build. No job was left pending or skipped in this final run.
- Earlier failed attempts are retained as history, not counted as acceptance: Run #4707 exposed missing imports and a test that never reached the write transaction; Run #4709 exposed invalid-manifest classification and a CLI test expectation, plus one dual-AVD run where both AVDs received the same IPv4 address. Those issues were corrected or classified as environment instability; final Run #4711 passed the complete matrix.
- Audit/field cross-map: F54/F56 are package-provenance and local header-tool security slices. This batch has not proven an exact one-to-one mapping that would close any U-01–U-38 / AUDIT-001–004 or PHONE-ISSUE-0001 / LT-01–LT-24 field finding. Therefore no audit/field issue is auto-closed here; preserve those source IDs for their feature-specific batches and BC-10 residual review. AVD E4 is not physical OEM/device evidence.
- Near-zero-energy assessment: RS/CH each hash the service source plus three shared runtime files once during process startup and emit startup identity diagnostics. This adds bounded startup CPU/I/O only; no polling, periodic timer, background scan, discovery traffic, listener/socket lifetime, multicast lock, wake lock or recurring worker was added. Actual energy impact was not measured. Package generation is an offline/CI operation. Header Tool is manual and now read-only unless --apply is explicitly supplied.
- Production boundary: Production HEAD remains 22ca1da4d741045a8cc9ce944edd8d7fc655ecda; no Production file, PR, branch, device installation, service restart or physical device was changed/operated. Android Build success is CI artifact evidence only, not promotion or deployment.
- Next batch: BC-02 — live refresh and assertion-level reconciliation of PR #21's valid 899-byte chat.fragment positive path. F57 remains rejected; F55 remains partial evidence and is not promoted to three-service E2E acceptance.


## BC-02 — PR #21 899-byte chat.fragment test-slice reconciliation — CLOSED_WITH_EVIDENCE

- **Batch:** `BC-02` / `DF-44-CONVERGENCE-2026-12-27`. Scope was test-only. No protocol/runtime/schema, workflow, Production, PR state, branch inventory, APK, service or physical-device change.
- **Live PR refresh:** PR #21 remains OPEN / UNMERGED, head `bed89f22bcc81a6adc2afbd64d3766f8c92dd866`, base ref `integration/device-finder-mainline`. It has two changed paths: `.github/workflows/build.yml` and `tests/test_rescue2_udp_listener_integration.py`. Against final Integration HEAD `be40d30611add0697a74987c16cafb52c6bd3cb1`, PR head is 1 commit ahead / 259 behind, merge-base `69a035faad62d96dd06499d46d29d7de0b2d80d0`. Its branch-only workflow filter entry is unnecessary because Integration is already included in the existing push filter.
- **Assertion-level finding:** pre-BC-02 Integration test Blob `57736883970104259c579bfb251887af535e9ef5` covered 899-byte authenticated `chat.message` and bad-HMAC rejection, plus a separate 378-fragment flow, but did not cover a schema-valid 899-byte `chat.fragment` positive path. PR source test Blob `1032a7cf8f144bedab4429d8818a6e046d3f6160` adds a one-fragment 300-byte payload, fragment ACK and final `chat.ack`; however, its final ACK assertions omit status/target and it replaces the existing message bad-HMAC case with a fragment bad-HMAC case, losing the distinct message rejection/no-response/Inbox-absence coverage. It also does not assert the fragment message's durable Inbox content before the final ACK.
- **Selective Integration absorption:** retained the original 899-byte `chat.message` positive and bad-HMAC negative assertions and existing 378-fragment flow. Added an authenticated 899-byte `chat.fragment` with full 300-byte raw payload; asserts exact datagram length, fragment ACK message/index/status/target, final `chat.ack` message/status=`stored`/target, persisted fragment reassembly, and durable Inbox content. Added a distinct same-byte-length message ID for the bad-HMAC 899-byte fragment, preserving exact wire size; asserts authentication rejection, no UDP response, no fragment cache and no Inbox row. Existing post-rejection valid-fragment continuity remains.
- **Integration commits / Blobs:** initial test slice `f7efd052ec846ab34bee15bb4eff223d382e6de1`; deterministic same-length invalid-ID correction `be40d30611add0697a74987c16cafb52c6bd3cb1`; final test Blob `1bce50214426050813161b8f02cdc3e31060e047`. Final Integration HEAD is exactly `be40d30611add0697a74987c16cafb52c6bd3cb1`.
- **CI history:** Run #4712 / ID `51982939826` on `f7efd052ec846ab34bee15bb4eff223d382e6de1` completed with failure in `validate-python`: the longer invalid fragment message ID made the display-name padding loop unable to reach 899 bytes. All other jobs reached terminal state; this failure was not hidden or counted as acceptance. The test was corrected by using a distinct same-length ID and re-encoding with the calibrated display name.
- **Final acceptance:** Run #4713 / ID `51983154208`, exact tested SHA `be40d30611add0697a74987c16cafb52c6bd3cb1`, completed SUCCESS with no pending jobs. 660 Python tests ran, 1 skipped, all others OK. All 11 non-build jobs passed: validate-windows-socket-binding; three-node simulator Ubuntu and Windows; validate-python; RS/CH minimal packages Ubuntu and Windows; Rescue2 diagnostic reference model Ubuntu and Windows; detect-android-changes; Android E4 dual-AVD direct bidirectional UDP; Android E4 independent-process/SQLite isolation. Android `build` was SKIPPED by the workflow's change detector because no Android build inputs changed; it is explicitly recorded as skipped, not counted as a passed build job.
- **Disposition:** the unique PR #21 899-byte `chat.fragment` test feature slice is selectively absorbed and verified on Integration. PR #21 itself remains OPEN / UNMERGED; no PR merge/close or branch deletion occurred. The branch-specific workflow filter change was not absorbed. This is not whole-branch absorption.
- **Audit/field cross-map:** no U-01–U-38 / AUDIT-001–004 or PHONE-ISSUE-0001 / LT-01–LT-24 finding is closed by this synthetic single-fragment test. U-10 fragment-window boundary/redundant-after-ACK behavior is not covered. The historical Rescue2 899/660-byte ValueError's original datagram and failure stage were not reproduced; PHONE-ISSUE-0001/#4029 root cause remains UNKNOWN. CI/AVD evidence is not OEM physical-device evidence.
- **Near-zero-energy/resource:** test-only change; no production runtime code or app scheduling behavior changed. No polling, timer, scan, discovery traffic, long-lived listener/socket, multicast lock, wake lock or background worker was added to the app. The integration test temporarily starts the existing listener/dispatcher and closes them in teardown; bounded waits/timeouts are test harness behavior. Energy was not measured; no measured near-zero-energy claim is made.
- **Production boundary:** Production HEAD remains `22ca1da4d741045a8cc9ce944edd8d7fc655ecda`. No Production file/runtime, PR state, deployment, APK installation, service restart or physical device was changed/operated.
- **Next batch:** BC-03 — map P0's 12 static contract assertions one by one to current Integration code and tests; do not absorb the superseded P0 TrackingService runtime.


## BC-03 — P0 Primary Listener 12-assertion reconciliation — CLOSED_WITH_EVIDENCE

- Scope/disposition: P0 source branch fix/p0-ts-net-01-primary-ingress-lease-20261203 HEAD 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648, source test Blob a2eb86dd14a804d4c10d04a8084828d1810f3b4d. Current Integration did not contain that source test file; equivalent evidence was distributed across current Python static and newer Java policy/lifecycle/runtime tests. All 12 assertions have explicit dispositions. No old P0 TrackingService runtime was copied.
- Assertion-by-assertion mapping:
  1. Startup readiness after complete path snapshot — EQUIVALENT IMPLEMENTATION + TEST: current test_readiness_is_published_only_after_complete_path_snapshot; LanPathLifecycleTest.invalidOrIncompletePlanCannotReplaceLastCompleteSnapshot; TrackingServiceListenerLifecycleSeamTest.lanListenerReadinessStatesSeparatePathAvailabilityFromIngressHealth.
  2. No path returns before start; live listener does not poll — EQUIVALENT IMPLEMENTATION + TEST: current test_trigger_defers_before_readiness_and_without_a_verified_path; TrackingServicePrimaryListenerUdpLoopIntegrationTest.idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart; LanChatListenerRuntimeTest.onePathRegistersOneLeaseWithoutBackgroundRuntime.
  3. Path-plan retirement generation precedes primary owner revoke — ARCHITECTURE-ADAPTED / TEST GAP CLOSED: current single snapshot/generation writer is LanPathLifecycle.reconcileCompletePlan() under lanDispatchGate.withPathWrites; added test_path_generation_snapshot_precedes_retired_owner_revocation_under_path_write_gate, asserting reconcile → retired owner-token revoke → plan publication. This intentionally replaces old P0 socket-generation counter ordering.
  4. Handoff generation before owner/lease revoke — EQUIVALENT IMPLEMENTATION + DYNAMIC TEST: LanChatListenerRuntimeTest.generationHandoffOnOnePathDoesNotDisturbHealthyOtherPath, primaryToSecondaryHandoffReleasesSamePathOwnerBeforeReplacement, secondaryToPrimaryHandoffRejectsDelayedSecondaryFinally, and TrackingServiceListenerLifecycleSeamTest.changedGenerationWinsOverRevocationStopAndSelectsHandoff / preStartAdmissionLossOnlyHandsOffWhenGenerationChanged.
  5. Sentinel rejected before primary owner/socket start — EQUIVALENT IMPLEMENTATION + TEST: LanChatListenerPathAdmissionPolicyTest.sentinelsNeverBecomePrimaryPathIdentities, completeEmptyPlanDoesNotStartModernPrimaryListener, startupCannotAdmitBeforeCompletePathPlan; current static test_direct_start_cannot_bypass_primary_admission_policy.
  6. MulticastLock only after current ingress lease capture — IMPLEMENTATION PRESENT; STATIC ORDERING TEST ADDED: current startup captures LanChatDispatchContext and calls acquireLanMulticastLockForCurrentListener; helper revalidates exact socket, thread, resource owner, path version and ingress context before multicastLock.acquire(). Added test_multicast_lock_waits_for_current_published_ingress_lease.
  7. Failure backoff snapshots stop intent before own cleanup revokes instance — EQUIVALENT IMPLEMENTATION + DYNAMIC TEST: TrackingServicePrimaryListenerUdpLoopIntegrationTest.intentionalStopVisibleBeforeFailureSnapshotDoesNotCountOrRetry, stopAfterFailureSnapshotCannotRetroactivelySuppressObservedFailure, stalePrimaryFinalizerCannotMutateReplacementOwnerOrFailureBudget; seam tests distinguish same-generation intentional stop from actual failure.
  8. Retry is single/replaceable and cancelled by new admission — EQUIVALENT IMPLEMENTATION + TEST: TrackingServiceListenerLifecycleSeamTest.onlyOneRetryRemainsAuthoritativeAndDequeuedStaleCallbackIsInert, newListenerAdmissionCancelsOldRetryBeforeSchedulingItsOwnFailureRetry, serviceDestroyCancelsPendingRetryAndMakesDequeuedCallbackInert; LanChatListenerRetryBackoffTest verifies bounded delay/reset.
  9. Thread.start failure recovers without receive-loop finally — EQUIVALENT IMPLEMENTATION + DYNAMIC TEST: threadStartFailureCanBeInjectedWithoutChangingDefaultBehavior, sameGenerationThreadStartFailureSelectsBoundedBackoff, generationChangeDuringStartFailureHandsOffWithoutBackoff, sameGenerationStartFailureCleansOwnerAndSchedulesExactlyOneBackoff.
  10. Pre-start handoff cannot lose only restart trigger — EQUIVALENT IMPLEMENTATION + DYNAMIC TEST: preStartAdmissionLossOnlyHandsOffWhenGenerationChanged, failedAttachReAdmitsOnlyWhenGenerationChanged, sameGenerationFailedAttachDoesNotScheduleRestart, successfulAdmissionCancelsRetryPostedBetweenInitialCancelAndPublication.
  11. HTTP report failure does not restart UDP listener — EQUIVALENT IMPLEMENTATION + TEST: TrackingServiceReportFailureIsolationTest.httpReportFailureFetchesRemoteConfigWithoutStartingPrimaryListener; current static test_http_report_failure_does_not_wake_primary_listener.
  12. Hotspot/network path events wake absent primary — EQUIVALENT IMPLEMENTATION + TEST: TrackingServiceListenerLifecycleSeamTest.pathEventWakesAbsentPrimaryOnceAfterCompletePlanPublication, pathEventDoesNotWakeBeforeReadinessOrForACompleteEmptyPlan, pathEventDoesNotBypassPendingFailureBackoff; current static test_wifi_fingerprint_unchanged_path_event_can_wake_absent_primary and test_hotspot_and_user_refresh_events_wake_absent_primary.
- Minimal additional test slice: only two new static assertions were required, in tests/test_primary_listener_path_admission_contract.py; final Blob e4aaca52e7c4f7195b0b6ddd76fb9bc92bdd0915. Code commit aa1d2b99b02490f1f501d25dee9039e0f1a466ac (46 additions, 0 deletions, one test file only). No Java runtime/test source changed in BC-03.
- Exact-SHA CI: Actions Run #4714 / ID 52020021456, exact head aa1d2b99b02490f1f501d25dee9039e0f1a466ac, completed SUCCESS; all 11 non-build jobs passed, Android build was SKIPPED by change detection because no Android build inputs changed. validate-python: 662 tests, 1 skipped, 0 failures. Android E4 independent-process/SQLite job explicitly reported servicesRunInDifferentProcessesWithIndependentSqliteLedgers and completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch as PASSED; report artifact ID 17940061684. Dual-AVD API 30 direct guest UDP echo passed with distinct wlan0 addresses 10.0.2.16 and 10.0.2.17, network ID 100, one instrumentation test, receiver RECEIVED_AND_ECHOED and sender SENDER_ECHO_OK; diagnostics artifact ID 17940307584. No jobs remained pending. Run: https://github.com/shua00/rebackmyphone3/actions/runs/52020021456
- Resource/near-zero-energy: No Android runtime code changed. Existing listener remains event-driven and blocking while idle; test evidence explicitly checks no polling. No new timer, periodic scan, discovery traffic, listener/socket, MulticastLock, WakeLock or background worker was added. Existing bounded retry remains failure-triggered. AVD CI is correctness/topology evidence, not device energy measurement; actual energy remains unmeasured.
- Issue cross-map: This test-only contract reconciliation does not establish closure of any U-01–U-38 / AUDIT-001–004 or PHONE-ISSUE-0001 / LT-01–LT-24 finding. No field issue is auto-closed. BC-10 residual audit/field recheck remains required.
- Production boundary: Production remains unchanged at 22ca1da4d741045a8cc9ce944edd8d7fc655ecda; no runtime, PR, branch deletion, deployment, APK installation, service restart or physical-device operation occurred.
- Disposition: 12/12 ASSERTIONS MAPPED; 10 equivalent/current architecture mappings plus 2 additional deterministic static ordering tests; NO RUNTIME ABSORPTION; CLOSED_WITH_EVIDENCE.
- Next batch: BC-04 — Fragment Build Timing diagnostics adaptation only. Candidate 60-second partial CPU WakeLock remains deferred pending API21/30/35 screen-off/Doze latency and incremental energy evidence.


## BC-04 — Fragment Build Observability — CLOSED_WITH_EVIDENCE / NO ABSORPTION

- Source branch: test/fragment-build-observability-20261222. Compared with Cross-Platform baseline 4331df0185300fc3ccc3e00cb03c8de0e6f03a29: 16 unique commits, 4 changed paths, merge base 6bd346eb9cbd642e920212b5c62a048d19ce18f4. The four paths are .github/workflows/build.yml, TrackingService.java, LanChatBuildWakeLockGuard.java and FragmentBuildTimingTest.java.
- Exact source evidence: TrackingService Blob cdcee2df51375d62013422e9a3e00c5538b250b0; WakeLock guard Blob 3e4aa30caa7c72f50ac5a0e904a046ee402509e8; timing test Blob c7b853247e51b73dad2b8380f7c5ee83df1f28b8; workflow Blob 4f5acae72b6214f3d481179374aa90785783b6dd.
- Current Integration comparison: TrackingService Blob c4a0044f0e49c2fdb0b45575f871f92dc7747a5f. The candidate's whole-message build helper is absent. Current path is materially different: LanChatFragmentPayloadCache prepares immutable message-scoped payload once; LanChatTargetBuildAdmission gates expensive per-target work after route/ACK/retry eligibility; LanChatFragmentWindowBuilder encodes only the current aligned ACK window (at most 8 datagrams), skipping already ACKed indexes, or one completion probe. It does not retain target-specific authenticated packets between calls.
- Timing diagnostic disposition: DO NOT ABSORB YET / DEFERRED_WITH_GATE. Current Integration already records aggregate authenticated packet prebuild duration when >=50 ms, plus queue/lock/dispatch timing at existing send seams. That aggregate is not identical to per-window JSON/HMAC time, but there is no current measured slow-window evidence showing the extra thread CPU/sleep/power-state breakdown is needed. Candidate metrics are emitted per build invocation, include message/peer/thread and power-state metadata, and would need careful remapping to the new bounded-window seam and log-volume review. Do not copy the old wrapper or its whole-message timing attribution. Reconsider a no-WakeLock, >=50 ms thresholded window-only metric if field/CI traces show repeatable slow fragment-window construction that the existing aggregate cannot localize.
- WakeLock disposition: REJECT / DEFER. Candidate LanChatBuildWakeLockGuard applies a 60,000 ms partial CPU WakeLock around every call to the old helper. That helper is invoked for enqueue-validation, broadcast prebuild, target prebuild and ACK-window continuation; this is broader than a proven screen-off delivery need. The guard test proves acquire/release/failure isolation in a fake lock, not real Doze latency or incremental energy benefit. No WakeLock code or 60-second timeout was absorbed. Revisit only with API21/30/35 screen-off/Doze latency and incremental energy measurements, with a bounded actual-send-only owner/lease-scoped design and proof that no duplicate/overlapping lock extends the hold.
- Workflow disposition: branch-specific workflow trigger/filter additions are not absorbed; Integration already receives the canonical workflow and does not need the candidate branch-only filter.
- Test disposition: FragmentBuildTimingTest's pure arithmetic/format tests are useful evidence for the candidate diagnostic contract, but they test a helper attached to an obsolete TrackingService builder and do not prove applicability to the current ACK-window builder. No orphan test-only helper was imported without its production seam.
- Energy/resource: no app code changed. No new timers, polling, scans, discovery traffic, listener/socket, MulticastLock, WakeLock or background workers. Existing bounded payload cache expiry is lazy and demand-driven; no timer wakes idle service. Current listener remains blocking/event-driven. Energy was not measured.
- Cross-map: no U/AUDIT/PHONE/LT finding is closed by this no-absorption review. BC-10 remains mandatory.
- Production boundary: Production remains unchanged at 22ca1da4d741045a8cc9ce944edd8d7fc655ecda. No PR, deployment, APK installation, service restart or physical-device operation occurred.
- Disposition: timing diagnostics DEFERRED_WITH_GATE; WakeLock REJECTED/DEFERRED; workflow filter NO ABSORPTION; no runtime/test changes. BC-04 review closed without speculative instrumentation.
- Next batch: BC-05 — refresh PR #17 and reconcile the ZL03 aggregate residual tests/docs path by path. Do not re-open the already disposed A-D runtime slices; do not merge or close PR #17.


## BC-05 — PR #17 ZL03 aggregate residual reconciliation — CLOSED_WITH_EVIDENCE / TEST-ONLY ABSORPTION

- Live PR #17 refresh (2026-12-27): Open, Draft, Unmerged; base integration/device-finder-mainline; PR base snapshot SHA 9ba7d19f52e2fa43b497c018e5a9842ed198a073; head integration/zl03-a-d-20261223 SHA 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1. PR files API still reports 45 changed paths. Current Integration at audit start was 9f66f174650eb57e506023c0c6a3233c833f66c6; compare current Integration→PR head: diverged, 199 ahead / 775 behind, merge base 6d48010604b84ab0e2e235f703e82c1efdaed69c. PR is not an Integration ancestor and base snapshot is stale. No merge/close action.
- Runtime paths retain existing A-D dispositions; no runtime code is absorbed in BC-05. Current LanChatOutboxWakePlanner is a more evolved implementation (monotonic backoff + wall-clock boundary conversion + endpoint eligibility) than the PR's earlier planner. Current fragment design uses message-scoped LanChatFragmentPayloadCache + bounded LanChatFragmentWindowBuilder, not the old message×peer full-packet cache. Current FileLogger runtime already implements bounded batching, FIFO, overflow marker, 5MiB rotation and 24h retention cleanup cadence.
- Test-path reconciliation:
  - FileLoggerTest: all 11 test names exist in current Integration; the one-open/one-flush/FIFO, 24h cleanup, rollover, 5MiB rotation, bounded count/memory queue, overflow marker and archive-failure assertions match current behavior. Current FileLogger has same implementation semantics; no absorption.
  - LanChatFragmentPacketCacheTest: source-only old full authenticated packet cache; superseded by current LanChatFragmentPayloadCacheTest plus LanChatFragmentWindowBuilderTest (message-scoped immutable payload, lazy TTL/LRU bounds, per-recipient packet encoding/HMAC, ACK-window-only encoding). Do not revive old per-message×peer packet cache.
  - LanChatOutboxWakePlannerTest: source's 5 cases are superseded by current 10-case planner suite, including unattempted route continuation, one probe per 60 seconds, no-route endpoint gating, monotonic backoff and healthy-peer deadline isolation.
  - LanChatStorePersistenceTest: source-only target snapshot test is covered by renamed targetSnapshotIncludesPersistedRetryEndpointAndTimestamp; current suite adds final-ACK/fragment bitmap race, incoming fragment cache bounds, bulk snapshots and stable ordering.
  - LanChatTargetBuildAdmissionTest: changed verified endpoint bypass is covered by current LanChatRetryPolicyTest.targetBuildAdmissionMirrorsTransactionalRetryRules and Python test_changed_verified_endpoint_bypasses_only_same_endpoint_retry_backoff. No duplicate absorption.
  - LanP2pFragmentsTest: source low-cost admission assertion is superseded by current cheapAdmissionValidationCountsUtf8AndRejectsInvalidOrOversizedBodies and protocol preflight boundary tests. LanP2pProtocolAdmissionTest current suite adds maximum sender/target identity boundary cases.
  - TrackingServiceLanFallbackIntegrationTest: source's packet-cache/Path-A→B cases are superseded by current stronger integration coverage for real send-entry fallback, bounded fragment windows, continuation fallback, final ACK and durable state. Current architecture has no old full-packet cache.
  - TrackingServiceNetworkCallbackRegistrationRollbackTest: source difference is comment-only; no behavioral/assertion delta.
  - DiagnosticExecutorTest: one genuine test-stability gap was found. DiagnosticExecutor.java is byte-identical on source/current (Blob d08c9ee25a84a8b98b390458e4cc7dc6c820cff0), and current test lacked a wait for the static PROBE_WORKER_SLOT to be released after the prior intentionally timed-out probe. Adopted the source's bounded 10-second semaphore-availability barrier before asserting IO_FAILURE/SECURITY_REJECTED. Current test Blob now equals source Blob 415dc84234676aaf6b7b7f8655da82bef44081a4. Commit 734e431d81cea548d6f1afd37de29e111f319d9b; one test file only, +12/-1. No production code changed.
  - Python UI contract now uses bounded UTF-8 admission rather than the source's obsolete fragment-builder preflight; ingress ownership test methods are unchanged and current content is newer; current Python core contracts are a strict superset/replacement for the source-only multicast, no-route, pending-capacity, per-target build admission and shared peer-budget checks.
- Documentation reconciliation:
  - Historical ZL-03 A-D acceptance cards and ZL-03 resource audit are already summarized in current DEVICE_FINDER_BRANCH_CONVERGENCE_MAP_20261226.md and DEVICE_FINDER_CUMULATIVE_AUDIT_LEDGER_20261225.md. Their candidate SHA/Run records are historical and should not be copied as current Integration acceptance.
  - PR governance files (GOVERNANCE_MASTER, WORKSTREAM_REGISTER, GOVERNANCE_EVENTS, PROJECT_ROADMAP, ENGINEERING_ASSET_REGISTRY, ZTE issue register) are older snapshots; current Integration versions are later and authoritative.
  - New standards/knowledge indexes (BRANCH_LIFECYCLE_STANDARD, EXPERIENCE_LEARNING_PREVENTION_STANDARD, ISSUE_REPAIR_ACCEPTANCE_STANDARD, TEST_EVIDENCE_LEVELS, knowledge/*) contain useful concepts but also candidate-specific ZL03 status/evidence and cross-project GENERALIZED labels without independent adoption. Do not bulk-import them in this functional residual batch; their possible standalone governance adoption is deferred for a separate review. The source SOURCE_AUDIT_COVERAGE_STANDARD §§9.5–9.11 duplicates current workstream/canonical-plan/ledger requirements and references the non-imported standards, so do not transplant these sections with dangling links.
  - ZL-05B-12 acceptance card is a historical E3 candidate evidence record; current Integration has later E4 process/SQLite and dual-AVD evidence and should remain the current authority.
- Workflow path change only adds the aggregate candidate branch to branch filters; Integration already runs its canonical workflow, so no workflow absorption.
- Energy/resource: adopted change is test-only. The semaphore barrier is bounded to 10 seconds in the test and does not alter app runtime, locks, timers, workers, listener/socket or idle behavior. No device energy claim.
- Exact-SHA Actions Run #4715 / ID 52021432677, head SHA 734e431d81cea548d6f1afd37de29e111f319d9b, completed SUCCESS on attempt 2; all 12/12 Jobs reached terminal SUCCESS, none pending. Attempt 1 failed only the dual-AVD smoke during transient emulator Wi-Fi association loss (instrumentation observed no Wi-Fi Network; the prior system snapshot showed association/routes, and Netsim recorded Deauth). No application/test source was changed between attempts. Attempt 2 rebuilt and cold-booted both API 30 AVDs; receiver 10.0.2.16 and sender 10.0.2.17 bound Wi-Fi Network 100, receiver logged RECEIVED_AND_ECHOED, sender logged SENDER_ECHO_OK on the first attempt. This is CI emulator topology evidence, not OEM physical-device evidence.
- validate-python: 662 tests, 1 skipped, 0 failures. Android E4 process/SQLite isolation passed both required cases: servicesRunInDifferentProcessesWithIndependentSqliteLedgers and completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch. Android Debug/unit + APK build completed successfully (BUILD SUCCESSFUL); artifact IDs: app-diagnostic-and-slim-apks 17941295325 (ZIP SHA256 e0488df8bcf3f193cb54ab324933afc424a80177c95a7989084dc0ada0a1f8d6) and android-unit-test-reports 17941240455 (ZIP SHA256 427db844e691094cf828e3d62cfa0bde836c8243c0900092eebb13cfe1e0c052). Dual-AVD diagnostics artifact ID 17940592582 (ZIP SHA256 d10226f8e656ace6c8401c11f5d309b1b0b5d0fcc3b95c34836fa7008a284c01d); first failed-attempt diagnostics retained as artifact 17939779263.
- Other successful jobs: Windows/Ubuntu three-node simulators; Windows/Ubuntu RS/CH minimal package validation; Windows/Ubuntu Rescue2 diagnostic reference models; Windows Socket Binding; Android change detection. All 12 latest-attempt jobs are terminal SUCCESS. Run: https://github.com/shua00/rebackmyphone3/actions/runs/52021432677
- Resource/near-zero-energy: only DiagnosticExecutorTest changed (+12/-1); no app runtime code changed. Its bounded 10-second semaphore wait is test-only. No new runtime timer, polling, scan, discovery traffic, listener/socket, MulticastLock, WakeLock or background worker. Idle-energy impact was not physically measured.
- Audit/field mapping: this test-stability fix does not prove closure of any U-01–U-38 / AUDIT-001–004 or PHONE-ISSUE-0001 / LT-01–LT-24 finding. BC-10 remains mandatory.
- Production remains unchanged at 22ca1da4d741045a8cc9ce944edd8d7fc655ecda. PR #17 remains Open/Draft/Unmerged. No merge/close action, deployment, APK installation, service restart or physical-device operation.
- Disposition: residual tests reconciled; one genuine DiagnosticExecutor test-stability gap selectively absorbed; no runtime absorption; CLOSED_WITH_EVIDENCE.
- Next batch: BC-06 — Cross-Platform U28 atomic Recovery Snapshot. Do not begin BC-06 until this closeout is committed and verified.


## BC-06 — U28 Peer×Path Recovery Authorization — COMPLETE ON INTEGRATION

- **User decision (2026-12-27):** Approved careful design and implementation under project principles, maintainability and maximum benefit. Old internal recovery/database compatibility and downgrade support are not requirements. Keep LAN P2P v2 wire semantics unchanged unless evidence proves a protocol change necessary.
- **Architecture authority:** `docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md`.
- **BC-06A design baseline:** CLOSED. Identity-only `lan_peers`; sole Peer×Path route authority `lan_peer_routes`; monotonic route_version; immutable target×route RecoverySnapshot; snapshot is candidate only; final write-serialized route/target authorization and path-bound send; endpoint strings are provenance only.
- **BC-06B Path metadata:** CLOSED. Implemented Linux IP_PKTINFO recvmsg/sendmsg and Windows IP_PKTINFO WSARecvMsg/WSASendMsg behind `lan_p2p_network_paths.py`; server2/rescue2/chat listeners propagate ingress metadata through the existing bounded dispatcher using a non-wire internal attribute. Exact SHA `e31c0a6423422168d6803ca9d4433a7a388f0852`, Actions Run #4731 / ID `52028335664`, all applicable jobs terminal SUCCESS. Ubuntu Python 669 pass/1 skipped; Windows Path suite 10/10 with real WSA loopback; E4 process/SQLite and dual-AVD UDP pass; Android build skipped by change detection.
- **BC-06C:** COMPLETE on Integration; see §1316. Versioned migration, identity-only Peer table, Peer×Path route lifecycle, tombstones and route_version invariants are implemented and exact-SHA CI verified.
- **BC-06D:** COMPLETE on Integration; see §1317. Immutable RecoverySnapshot, final Route/target CAS, bounded max-eight Path-bound flight and atomic ingress-Path ACK persistence are implemented and cross-platform contention-tested.
- **BC-06E:** COMPLETE on Integration; see §1319. Exact target RouteBinding is validated inside Path Read Gate; route mutation uses Path Write Gate; real Path-A→fresh Path-B fallback is covered.
- **BC-06F:** COMPLETE on Integration; see §1320. Exact-SHA cross-platform race, shared protocol vectors, full CI and audit/field cross-map are recorded.
- **Resource/energy:** BC-06B added no sockets/threads/timers/polling/scans/locks; ancillary metadata uses existing sockets. Path resolution currently enumerates local interfaces on ingress events (active traffic only); measure fragment-burst CPU before considering a demand-driven cache. No battery or near-zero-energy claim.
- **Scope exclusions:** BC-07A U39, BC-07B worker lifecycle, U08 ACK Peer-type handling and BC-08 E2E/shutdown remain separate. No U/AUDIT/PHONE/LT finding auto-closes.
- **Authorization:** Integration only. Production remains unchanged; PR #17/#19 remain Open/Draft/Unmerged. No merge/close, deployment, install, service restart or physical-device action.
- **Current stage:** BC-06A through BC-06F COMPLETE on Integration. U28 is CLOSED on Integration at the code/CI authorization layer. U01 remains PARTIALLY_FIXED / ART_VALIDATION_OPEN; ZTE→Rescue2 field evidence remains separately UNVERIFIED.


## BC-06C — Peer×Path schema integrity implementation (2026-12-27)

- Added exact schema validation for identity-only `lan_peers`, `lan_peer_routes`, and Path-bound challenge storage. Validation checks complete column sets, ordered composite primary keys, route status/version CHECK constraints, and required index column order.
- Version-0 migration now rebuilds an identity-only `lan_peers` table when its columns look correct but its composite primary-key order is wrong. Existing peer identity rows are preserved.
- Malformed short-lived challenge tables are recreated during version-0 migration. For version-1 databases, malformed Peer×Path route/challenge layouts fail closed; route rows are not dropped or silently rebuilt.
- Required route indexes are restored if absent and validated before schema version use. Existing index names with incorrect definitions fail closed.
- Added focused regression tests for wrong identity PK, wrong route PK, missing route-version constraint, and wrong challenge PK.
- Scope is migration/schema only: no wire protocol, dispatch, worker, socket, timer, polling, scan, listener or lock behavior changed. No device-energy claim.
- **Superseded by §1316:** BC-06C is COMPLETE on Integration; exact-SHA Run #4756 and the route/schema lifecycle regression matrix passed. This earlier pending line is retained only as the state before that closeout.


## 1313. BC-06 G0/G1 architecture alignment — 2026-12-27

- **Decision/Audit:** DEC-20261227-001 / ARCH-G0G1-20261227-01; Production governance event GOV-2026-12-27-01.
- **Canonical audit record:** Production branch feature/lan-p2p-v2-only, docs/repair-reviews/DEVICE_FINDER_LAN_P2P_G0_G1_ARCHITECTURE_AUDIT_20261227.md.
- **Audited Integration baseline:** 2489db78f2279d075d5f8b7f24f8a0b2198b774c; Production authority baseline at audit time: 22ca1da4d741045a8cc9ce944edd8d7fc655ecda.
- **G0/G1:** static architecture map and TrackingService future refactor boundary are complete. Existing UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING and TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE remain the design authorities; the G0/G1 report is a current implementation supplement, not a replacement.
- **BC-06 constraints:** preserve current Path/Listener/Peer×Path/Outbox/ACK separation and v2 wire semantics; Android route publish/suppression/revoke and final exact RouteBinding validation must share Path Write Gate; Python fixed-target send must consume the route token and OS Path metadata; ACK ingress cannot overwrite successful-send provenance.
- **Transaction decision still open:** BC-06A permits one datagram or one bounded maximum-8-fragment flight under a write transaction. Do not silently replace this with per-datagram semantics; resolve lock duration, ACK blocking, route-update latency and partial-send behavior before BC-06D implementation.
- **Resource boundaries:** Python per-packet interface enumeration is active-burst cost; 1-second recovery worker waits remain BC-07B. No new runtime resources or energy claim.
- **BC-06C:** schema implementation slice at current HEAD remains OPEN; do not call it complete. The G0/G1 audit did not run tests/CI and does not change the Run #4749 failure evidence. Resume only after the BC-06 contract reconciliation is recorded.
- **No side effects:** no runtime/test/workflow/schema changes, CI trigger, PR action, Production promotion, APK installation, service restart or physical-device operation in this audit.

## 1314. BC-06 cross-module contract calibration（2026-12-27）

- Decision/Audit: DEC-20261227-001 / ARCH-G0G1-20261227-01; Production governance event GOV-2026-12-27-02.
- Code baseline: 2489db78f2279d075d5f8b7f24f8a0b2198b774c; current Integration HEAD 1fb163366553e043191bcc1a0158127de7f1f7c1 is documentation-only after that code baseline.
- Detailed contract: docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md §13.
- Android exact RouteBinding, including expiry, must be checked inside existing Path Gate; route publication and dispatch suppression must use the same Path Write Gate; ordinary Registry reads must not mutate.
- Python all fixed-target initial/recovery/continuation sends across server2/rescue2/chat must consume current route token and use path-bound send. Existing four target Path-token columns are reused; endpoint-only helper and fallback_addr are not authorization. Explicit discovery broadcasts also use local Path-bound egress but remain outside fixed-target Route auth.
- ACK ingress facts must not overwrite successful-send provenance; first-discovery ACK admission remains bounded to the open initial window/first eight fragments.
- Keep the BC-06A bounded max-eight-fragment BEGIN IMMEDIATE transaction baseline; measure lock/ACK latency. Do not silently switch to per-datagram transactions.
- BC-06C validator/tests need NOT NULL, index uniqueness/partial flags, target token schema, migration rollback/cache and business-row preservation coverage. No migration framework or inferred retirement polling.
- Run #4749 failure evidence unchanged; no tests/CI/AVD/device run in this calibration. BC-06C remains OPEN.


## 1315. Run #4749 failure baseline triage（2026-12-27）

- Decision/Audit: DEC-20261227-001 / ARCH-G0G1-20261227-01; Production governance event GOV-2026-12-27-03.
- Run #4749 / 52035518822; code SHA 2489db78f2279d075d5f8b7f24f8a0b2198b774c; Python job 160891892121.
- 12 jobs terminal: 10 success, Python failure, APK build skipped. Python 673 tests: 23 failures, 15 errors, 1 skipped.
- Full failure classification and proposed repair batch are in BC-06 design §14. Do not bulk-label the run test-only.
- Key fixture repairs: old schema assertions → lan_peer_routes; create active routes via ingress Path + persisted challenge + complete_peer_challenge; invert suspect/no-lease send expectations; inject send_datagram_on_path in AST namespace; use test-only loopback Path for UDP ACK tests; fix subprocess helper imports and stale sendto anchors.
- Real retry provenance defect: due-query compares last_endpoint, but ACK processing overwrites it. Use last_attempt_endpoint; keep ACK ingress separate from local successful-send evidence.
- BC-06C remains OPEN; no runtime changes or CI run in this triage.


## 1316. BC-06C Integration closeout — 2026-12-27

- Status: COMPLETE on Integration only; no Production runtime promotion.
- Tested code SHA 605b678505c031409d24fd06636c66c278ad7f26; implementation/test commits 270d8f30, 7e7d7659, 01070388, 605b6785.
- Exact-SHA Actions Run #4756 / ID 52054207601: 12/12 jobs terminal; 11 SUCCESS, Android APK build SKIPPED by change detection. Python 680 tests / 1 skipped / all passed. Windows socket binding, both OS simulators, both Rescue2 reference models, both RS/CH minimal-package jobs, Android E4 process/SQLite isolation, and dual-AVD direct bidirectional UDP smoke passed.
- Runtime fixes: accept IPv4InterfacePath.address as well as IngressPath.local_address for Path/challenge metadata; filter active fixed-target loads by retry budget and dispatchable outbox state. Existing last_attempt_endpoint due-query correction was regression-tested.
- Tests: strict schema/index/challenge contracts, future-version refusal, atomic migration rollback and preservation of identity/outbox/target/inbox rows, route-version A→B→A monotonicity, same-binding non-renewal, test-only loopback ingress injection, and Path-bound sendmsg listener coverage.
- Energy review: no new threads/timers/polling/scans/sockets/multicast locks; SQL eligibility work occurs only on existing dispatch calls. Query cost not benchmarked; no battery claim. Production loopback enumeration remains unchanged.
- Production code baseline remains efc1d93ea0cb409276efcf5757c15ccf315dd304; PR #17/#19 remain Draft/Open/Unmerged. No deployment or OEM/Armbian field test in this batch.
- Next: BC-06D RecoverySnapshot/CAS/final path-bound dispatch, subject to separate authorization. Historical Run #4749/#4753–#4755 failure entries remain as evidence; this section supersedes their BC-06C OPEN next-action status.


## 1317. BC-06D design audit and implementation-readiness — 2026-12-27

- Status: **COMPLETE on Integration; exact-SHA CI verified.** Runtime code is present on tested head `ee304613713c42d6e55be67a2cb1104f21b3dde9`; Run #4765 / ID `52060577896` completed success. Production runtime is not promoted.
- Audited runtime SHA 605b678505c031409d24fd06636c66c278ad7f26; Integration docs head e51b108a7b442f9d33dcdd732f36ec23a3910dec.
- **Pre-implementation audit baseline findings:** mutable/incoherent loaders; Path token dropped by service wrappers; fallback_addr remained; no final Route/target CAS; send_outgoing_packet() used sendto(); Path-token columns had no runtime readers/writers; fragments lacked one max-eight BEGIN IMMEDIATE flight; ACK prevalidation/persistence were split and not ingress-Path-bound; explicit-interface discovery egress used sendto(). These findings were addressed by the implementation summarized below.
- Provenance correction: record_outgoing_fragment_ack() writes last_ack_at/last_endpoint, not last_sent_endpoint. record_successful_send_endpoint() writes endpoint-only last_sent_endpoint.
- Recommended frozen one-target RecoverySnapshot from a side-effect-free coherent read; final BEGIN IMMEDIATE exact Route/Path/lease/Outbox/target/backoff/latest-bitmap revalidation; one retry charge per max-eight flight; Path-bound send_datagram_on_path() for unicast and explicit-interface broadcast; no endpoint/sendto fallback.
- **User decision: APPROVED latest-successful-egress single-slot policy.** No historical egress ledger/table. Known-target ACK requires authenticated ACK + remote endpoint + OS-derived ingress Path fingerprint matching the latest successful-egress slot. If a later successful Path B send overwrites Path A, a late A ACK is rejected and remaining fragments may be benignly retransmitted over a fresh current route. A failed datagram does not overwrite the slot; any earlier successful B datagrams in a partially failed flight remain the latest slot. ACK ingress, attempt and successful-egress provenance remain separate. Full contract and implementation evidence: architecture §§13.3, 16.5–16.6.
- At the time of the readiness audit, no code/schema/wire/Production/device change had been made; the subsequent Integration-only implementation and CI closeout are recorded below and in architecture §16.6.

- Implementation: frozen RecoverySnapshot; final exact Route/Path/Lease/Outbox/target/retry/bitmap CAS; existing socket send lock before BEGIN IMMEDIATE; max-eight flight / one retry charge; all fixed-target egress Path-bound; ACK ingress validation and persistence atomic; discovery broadcast Path-bound.
- Schema: additive ACK-ingress columns on existing target table only; no history ledger/table and no wire change.
- Verification: Run #4765 / 52060577896 success; Python 686 passed / 1 skipped; Ubuntu + Windows SQLite lock test passed. Measured writer-hold proxy / ACK wait / Route wait ms: Linux 163.49 / 344.65 / 254.67; Windows 176.30 / 252.81 / 292.56. Android E4 process isolation and dual-AVD smoke passed; APK build skipped by change detection.
- Energy: no new idle work primitives; idle/battery energy not measured, so no near-zero-energy claim.
- Non-actions: no Production runtime promotion, PR merge, deployment, APK installation, physical-device or Armbian operation. Next: BC-06E Android RouteBinding audit/authorization; BC-06F remains open.

## 1318. BC-06E Android final RouteBinding Gate — source audit — 2026-12-27

- **Status:** source audit complete; runtime implementation NOT STARTED. Audited Integration HEAD `3f9ca7dc75e7fdcb297ae166c846c77eaf22207b`; canonical contract/evidence: Peer×Path recovery architecture §16.7 and pre-existing design §13.1.
- **Confirmed blockers:** final `LanChatPathDatagramSender` checks only Path/Listener context, not target RouteBinding; `isCurrentLanChatTargetBinding()` runs outside the Path Gate and its non-null branch does not compare intended peer/endpoint or outbound suppression; current-binding helpers omit Lease expiry.
- Authenticated `recordVerifiedPeer()` publication and `recordDispatchFailure()` suppression are not under Path Write Gate. Registry candidate reads also prune stale/expired routes and mutate the map outside that gate.
- A cached endpoint candidate can reach the fixed-target dispatch path without carrying the exact captured RouteBinding. It must become challenge-only when no current binding exists.
- Preserve existing target ACK serialization and ACK-ingress receipt semantics. Exact RouteBinding guard belongs inside existing Path Read Gate immediately before `socket.send()`; route publication/suppression belongs under corresponding Path Write Gate. Lock order: target ACK gate → Path Gate → Registry monitor; route mutation: Path Gate → Registry monitor, never the reverse.
- **Additional observed trade-off:** Android `markAttempt()` currently precedes final Path-Gate admission. If a route update wins after reservation, the send is rejected but the attempt can remain charged. Do not perform SQLite inside Path Gate; retain/document this conservative reservation unless a separate rollback design is approved.
- **Required tests:** same-listener Route A→B replacement race; dispatch-wins/update-wins barriers; exact peer/endpoint/socket/generation/PathVersion/Owner mismatch; expired/suppressed route; side-effect-free lookup; no-binding endpoint no-send; real Path-A→Path-B; short/fragment/continuation/completion-probe send; ACK receipt after retirement cannot continue sending.
- **Resource boundary:** reuse current gates/registry/sender; no new worker/timer/polling/scan/socket/listener/multicast or wake lock. No idle-energy measurement or near-zero-energy claim.
- **Authorization:** audit only. No Android/Python runtime, schema, wire, Production runtime, PR, APK, deployment or device change. BC-06E implementation requires separate explicit user authorization; BC-06F and U28 remain open.


## 1319. BC-06E Android final RouteBinding Gate — Integration implementation closeout — 2026-12-27

- **Status:** COMPLETE on Integration only; BC-06F/U28 remain OPEN. This supersedes §1318's implementation-not-started status, which was accurate at its earlier audit baseline.
- **Tested Integration HEAD:** `b3657f7985cd400f86cf42558e3f63f43cc8514f`. Runtime implementation: `dcd94265d522ead4e0608642b01ade1c4a1895e5`; final race-test-only commit: `b3657f7985cd400f86cf42558e3f63f43cc8514f`.
- **Runtime:** exact captured RouteBinding + peer + endpoint are revalidated immediately before fixed-target `socket.send()` inside existing Path Read Gate; peer route publication and send-failure suppression use Path Write Gate; ordinary Registry reads are side-effect-free; persisted endpoint without binding is challenge-only. Existing ACK gate/receipt semantics are preserved.
- **Race tests:** exact peer/endpoint/Listener/socket/generation/PathVersion/Owner/fingerprint mismatch, expired/suppressed route, Route A→B replacement, both Path Read/Write Gate race orderings, and zero-send stale-binding assertions pass. Real TrackingService Path-A→fresh Path-B fallback, fragment continuation and completion-probe integration tests pass.
- **Exact-head CI:** Run #52079858428, 14/14 jobs success; Android 104 suites / 718 tests / 0 failures / 0 errors / 0 skips; Python 686 passed / 1 skipped; Debug/Release APK builds, Windows socket binding, Windows/Linux three-node + Rescue2 + RS/CH, BC-06D contention, Android E4 process/SQLite isolation and dual-AVD direct UDP topology all pass.
- **Gate 1:** Run #52066769081 success on parent SHA `2fb65ff9ca12694bc24237a64ea8b87485c1a8fd`; final SHA differs only in the test-only RouteBinding barrier file, excluded by Gate 1's workflow path filter. Production Android source is identical; this is runtime-source-equivalent evidence, not exact full-commit Gate 1.
- **Energy/resource:** no new production worker/thread/timer/polling/scan/socket/Listener/multicast or wake lock; no idle/battery measurement or near-zero-energy claim. Pre-gate attempt reservation may remain charged after a stale-route rejection; SQLite remains outside Path Gate.
- **Non-actions:** Production runtime untouched/unpromoted; PR #17/#19 remain Draft/Open/Unmerged; no merge, deployment, APK installation, physical-device or Armbian operation. OEM field evidence remains outstanding.
- **Next:** BC-06F cross-platform race/closeout and audit/field cross-map; U28 stays OPEN until BC-06F closeout.


## 1320. BC-06F cross-platform race, protocol-vector and audit/field closeout — 2026-12-27

- **Status:** BC-06F COMPLETE on Integration only. U28 recovery-authorization finding is CLOSED on Integration at the code/CI layer. U01 remains PARTIALLY_FIXED / ART_VALIDATION_OPEN; U30's six-type test asset is adopted.
- **Exact tested Integration HEAD:** `0eb79f960a584c5a3b7b9048c848d745f92f14e0`; Build Run [#52087552403](https://github.com/shua00/rebackmyphone3/actions/runs/52087552403) completed **14/14 jobs SUCCESS**.
- **Android:** 105 suites / 720 tests / 0 failures / 0 errors / 0 skips (artifact `17967701335`). Includes two shared Python/Android protocol vector tests. They run under Robolectric, not actual ART API30/API35.
- **Python:** 688 passed / 1 skipped on Ubuntu. Windows/Linux selected cross-platform evidence: three-node simulator 57/57 each; BC-06D concurrency 2/2 each; Rescue2 reference model, RS/CH minimal packages and Windows socket binding passed. Full 688-test Python suite was not run on Windows.
- **E4:** exact-HEAD dual-AVD direct UDP smoke passed with sender echo success on attempt 1 and receiver echo/DONE; diagnostics artifact `17967900268`. Separate Gate 1 Run #52085010794 passed on parent SHA `cd9650f19ec10646e75cd982db4a12c8bea0022d`; only later delta is the ADB-timeout workflow wrapper, so record Gate 1 as runtime/test-source-equivalent, not exact full-HEAD evidence. Gate 1 confirms two 2700-character production deliveries, complete ACK bitmaps, receiver restart recovery, durable Inbox commits, Wi-Fi loss/recovery and callback-burst stability.
- **Build:** Debug and slim Release APK builds succeeded; APK artifact `17967695986`. Android E4 process/SQLite artifact `17967422266`.
- **Cross-platform races:** same immutable RecoverySnapshot concurrent retry admission allows only one send/attempt; an eight-datagram flight serializes ACK and Route updates until commit. Synthetic writer-hold/ACK-wait/Route-wait metrics (ms): Linux 152.17/230.40/192.14; Windows 176.96/204.31/303.81. These are test contention proxies, not production latency or energy.
- **Protocol vectors:** six v2 packet types now share one fixture and exact wire/HMAC bytes; slash and BMP/non-BMP key sorting defects corrected in Java. v1-tagged chat and legacy plaintext are rejected by the v2-only decoder. U01 still requires actual ART API30/API35 vector runs and remaining quote/backslash/control/UTF-8/duplicate-key edge coverage; do not close U01.
- **Audit/field map:** U28's stale due-Peer/known-Peer TOCTOU no longer authorizes sends because each target is re-read as an immutable RecoverySnapshot and final Route/Lease/target CAS is required. BC-07B worker lifecycle, U39 ingress observation ordering and U08 peer-type semantics remain separate. ZTE→Rescue2 final-ACK field issue remains unverified and separate; no device/server post-change evidence.
- **Energy:** no new runtime idle-work primitive; no battery measurement or near-zero-energy claim. OEM STA/AP/VPN/roaming/power-management behavior remains outside AVD proof.
- **Non-actions:** Production runtime untouched; PR #17/#19 remain Draft/Open/Unmerged; no merge, deployment, APK installation, Armbian or physical-device operation.
- **Next:** treat U01 ART/API30/API35 protocol validation and the unresolved field trace as separate follow-ups; do not reopen completed BC-06C/D/E/F implementation without new evidence.
## 1321. BC-06 全局架构契约与后续 Service 重构边界（2026-12-27）

- **专题契约：** docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md；统一网络感知主文档保持总体架构权威。
- **架构不变量：** Peer identity 不等于 IP/endpoint；Peer×Path route 是唯一可信路由授权事实；OS ingress Path metadata 不进 wire；RecoverySnapshot 只是候选快照，最终发送重新验证 exact Route/Path/Lease/target/outbox/bitmap；ACK ingress、attempt 与 successful-egress provenance 分离。
- **Android：** Route publication/suppression/revoke 与 final sender check 使用既有 Path Write/Read Gate；Registry 读取无副作用；不在 Path Gate 内访问 SQLite。
- **Python：** fixed-target initial/retry/recovery/continuation 统一消费 Route token 并 path-bound send；保留单 datagram 或最多 8-fragment bounded flight 事务边界；禁止 endpoint-only/sendto fallback。
- **Path fallback：** 由真实 Path A 发送失败链触发，再验证 Path B；测试不得直接调用 fallback helper 代替真实链。
- **TrackingService：** 只承担服务生命周期与编排，不复制 Peer×Path Registry、Lease 或 final authorization；后续按 seam 渐进提取，不整体拆分类、不新建平行 Manager。
- **状态：** BC-06A–F COMPLETE on Integration（SHA 0eb79f960a584c5a3b7b9048c848d745f92f14e0 / Run #52087552403 14/14 SUCCESS）；Production runtime 未同步。U01 ART Run #52090413360 FAILED，仍 OPEN；OEM/现场/功耗验证未完成。
- **能耗审计：** BC-06 未新增常驻 worker/thread/timer/polling/scan/socket/listener/multicast/wake lock；ingress 时接口枚举属于 active-burst 成本，尚无 idle/battery/CPU 实测。
- 本次仅文档同步，无 runtime/test/workflow/schema/build 变更、无 PR merge、无部署/安装/真机操作。


## 1322. AVD 验收平台资产化与演进规划（2026-12-27）

- **工作线/资产：** WS-AVD / `AVD-PLATFORM-001`；主记录 `docs/repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md`。
- **状态：** `DESIGN_BASELINED / IMPLEMENTATION_NOT_STARTED`。本次完成既有资产盘点和架构/路线图沉淀；尚未改动 AVD 测试代码或 workflow。
- **既有资产：** E4 双 AVD G0 UDP 拓扑、G1 TrackingService 生产投递、AVD-N1/N2 Wi-Fi loss/recovery 与 callback burst、独立 PID/SQLite 隔离、U01 ART 协议向量、Debug E4 process harness、共享 Python/Android golden vectors。
- **重要边界：** G1 测试配置含 `skipRouteBinding`，不能据此宣称 Peer discovery/authentication/Peer×Path route authorization 已由 AVD 完整证明；U01 ART Run #52090413360 FAILED/OPEN；OEM/真实无线/功耗仍需独立证据。
- **平台原则：** 轻量 Scenario Modules + 统一 Host Orchestrator/Topology Profile/Shared Harness/Evidence；不做动态插件框架或第二套 runner。新增场景复用 ADB timeout、snapshot、diagnostics、timing、cleanup。
- **计划：** Phase A 资产基线（本批完成）；Phase B 复用边界审计；Phase C 可选择场景；Phase D 抽取经证明重复的共享 harness；Phase E G1/G2完整链路与故障恢复；Phase F ART/API矩阵与回归策略。
- **授权/非动作：** 仅 Integration 文档；无 runtime/test/workflow/build/schema 修改，无 CI 运行，无 Production 同步，无 PR merge、部署、安装、服务重启、Armbian或真机操作。


## 1323. AVD Phase B 复用边界审计完成（2026-12-27）

- **资产：** `AVD-PLATFORM-001` / WS-AVD；主记录 §12。
- **审计基线：** Integration HEAD `ab695ced00c733f77111f28a60ef95b3564bc402`；E4 workflow 814 lines；U01 workflow 102 lines；Instrumentation、Debug process harness/services、Gradle source-set 已逐项回读。
- **结论：** 场景层已模块化（G0/G1/N1/N2/U01/process isolation）；Host 编排层尚未模块化。E4 workflow 把双 AVD、网络隔离、场景顺序、诊断、清理集中在单 job，dispatch 无 profile。U01 是独立 API30/35 单 AVD matrix，不应合并拓扑。
- **复用判断：** E4 bounded ADB/diagnostics/timing/cleanup 是平台候选，但目前只有一个双 AVD Host 消费者；先做 profile/Scenario ID，不急于抽通用 action。E4 harness 强依赖 TrackingService 私有状态和 Debug process，不整体泛化。Messenger request/reply 样板有小范围重复，bind/reconnect lifecycle 不宜强行统一。
- **触发风险：** E4 对宽泛 `app/**` 触发，U01 对整个 `app/src/androidTest/**` 触发，部分 instrumentation-only 修改会双重触发昂贵工作流。
- **下一步：** Phase C 受控 Scenario ID/Profile、依赖展开、手动选择、path-trigger 映射；Push/PR 默认完整 required gate 不变。Phase D 仅在真实复用出现后抽取共享 Host helper。
- **边界：** `skipRouteBinding=true` 仅清空 Harness 预置状态；G1 内部自然发现会通过真实 `peer.ack` 和 Path Gate 提交单 Wi-Fi Peer×Path RouteBinding。process isolation 不是双 Guest 网络证据；U01 API30/API35 已于 Phase C 通过。此处为 Phase C 历史记录，后续 E1 结论见 §1325。


## 1324. AVD Phase C 受控场景与 CI 验收完成（2026-12-27）

- **工作线/资产：** WS-AVD / `AVD-PLATFORM-001`；主记录 §13–§14.5。
- **Integration tested SHA：** `48de1240eec81edbe5c52e71f1bc73d5b7d696ca`。
- **U01：** Run #52106613462 API30/API35 两 job SUCCESS；两份 XML 均为 3 tests / 0 failures / 0 errors / 0 skipped。为 U01 codec-only build 使用 BootReceiver test placeholder=false 与 AGP legacy test platform；默认 app build 仍启用 BootReceiver。
- **E4：** Run #52106613365 full profile SUCCESS；G0/G1/N1/N2 全部 passed。G1 的 `skipRouteBinding` 证据边界不变。
- **Build/regression：** Run #52106613405 SUCCESS；720 unit tests 0 failures/errors/skips；E4 dual-AVD topology、Debug process/SQLite isolation 及 Python/Windows/Ubuntu 回归任务全部通过。先前单项 Robolectric ACK 测试失败在无源码变更重跑中通过，保留为 flake/watch 项。
- **实现收益/代码成本：** E4 支持受控 smoke/delivery/network/full profile 和依赖展开；U01 支持 api30/api35/both；Push/PR 仍执行完整 required coverage；收窄 workflow path filters，减少无关双 AVD 启动。没有新增共享 runner/harness 或插件框架；少量 Gradle/Manifest test-build wiring 支持 U01 隔离。
- **能耗/运行时：** 无生产 runtime 变化；U01 的 BootReceiver 禁用仅限 codec-only 测试 APK，普通 APK 默认保持 enabled。未声称手机近零能耗，OEM/真实无线/idle 功耗仍需独立证据。
- **非动作：** 仅 Integration；无 Production 同步、PR merge、部署、安装、服务重启、Armbian 或真机操作。


## 1325. AVD Phase E E1 双 Network 可行性诊断完成（2026-12-27）

- **工作线/资产：** WS-AVD / `AVD-PLATFORM-001`；主记录 §15。
- **Integration tested SHA：** `beaf43c7b7db87b05891f254106b78239eb165ea`。
- **Workflow：** E4 Run #52108676040 SUCCESS，1/1 Job 全部步骤终态 SUCCESS；G0/G1/N1/N2 全部通过。诊断 artifact #17976680275。
- **E1 结果：** 两个 API30 Guest 都报告 WIFI 与 CELLULAR 两个独立 Android Network 对象；但两者均落入 `10.0.2.0/24`，同用 `10.0.2.2` gateway，两个 Guest 的 Cellular `eth0` 均为 `10.0.2.15`，不满足独立路径/可区分路由条件。当前双 AVD 不适合真实双 Network Path A→B。
- **下一步：** E2 BLOCKED_CURRENT_AVD。只评估具有不同子网和独立路由域的虚拟路由/网络仿真方案；不移除现有 eth0 隔离，不把重复 Network handles/Socket 当作多路径。
- **实现收益/成本：** 增加只读、每 Guest 一次、有界 ADB 网络快照；只改 E4 Host workflow 与文档，没有 Android runtime、Instrumentation source、APK、协议、数据库或 Service 代码变化。
- **能耗/资源：** 快照不创建常驻任务、定时器、轮询、网络扫描或手机端 Socket/Listener；CI Host 诊断开销不代表手机功耗，未作近零能耗实测声明。
- **非动作：** 仅 Integration；无 Production 同步、PR merge、部署、APK 安装、服务重启、Armbian 或真机操作。

## 1326. AVD Phase E QEMU2 TAP/namespace 可行性静态审计（2026-12-27）

- **工作线/资产：** WS-AVD / AVD-PLATFORM-001；主记录 §15.5。
- **审计基线：** Integration HEAD 28099888f2d8d8b290f78b0737ca3f2c10d08d07；E4 workflow 当前使用 Emulator 36.5+、ubuntu-22.04 标准 hosted runner；现有启动参数未启用 TAP。
- **关键发现：** 当前 QEMU2 源码将 -net-tap 作为默认 NIC 的 TAP backend；Wi-Fi virtio 设备在独立网络初始化分支。可形成保留 Wi-Fi/Netsim、只将默认 NIC 接入独立 TAP subnet 的具体 PoC 候选。相反，-shared-net-id 的 QEMU2 inter-emulator NIC 配置仍为 TODO/#if 0，classic engine deprecated，不作为当前方案。
- **未验证项：** 当前 hosted runner 的 /dev/net/tun、CAP_NET_ADMIN、namespace/TAP 创建权限、Emulator 用户访问 TAP 的权限；本项目下载的 Emulator 36.5 二进制是否与上游源码行为一致；Guest 实际 Transport/NetworkCapabilities/LinkProperties/Socket 绑定；双 AVD TAP UDP 与广播。没有启动任何 PoC 或 Actions。
- **决策/下一步：** E2 状态由 BLOCKED_CURRENT_AVD 更新为 POC_CANDIDATE_PENDING_RUNNER_AND_GUEST_PROBE。如获准执行，先 Host preflight，再单 Guest 双 Network，再双 Guest L2/UDP/broadcast，最后 Network.bindSocket 与应用层 E2E；失败即清理，不改现有 E4。
- **收益/代码成本：** 静态定位出一条可能复用现有双 AVD 的独立网络接入方式；本轮只有文档与源码审计，代码成本 0。未来 Host bridge/netns/DHCP 编排有额外维护成本，PoC 必须独立可选并有有界 cleanup。
- **能耗/资源：** 不改 Android runtime/生产 APK；未来虚拟网络只在 CI Host 活跃测试期间运行，不增加手机端 idle wakeup、polling、scan、socket/listener。无手机能耗实测，不作近零能耗声明。
- **非动作：** 仅 Integration 文档；无 workflow/runtime/Instrumentation 改动、无 Production 同步、PR merge、部署、APK 安装、服务重启、Armbian 或真机操作。

## 1327. AVD Phase E E2 双 TAP NIC PoC 定位 Android 11 Emulator Ethernet Service 限制（2026-12-27）

- **工作线/资产：** WS-AVD / AVD-PLATFORM-001；主记录 §15.6。
- **测试 SHA / CI：** PoC Run #52117792364 FAILED（Job #161155346332，artifact #17979900752），tested SHA `99b4ab20516577e3bf4e84b7a5f72572b23184bb`。Host TAP/namespace、双 AVD 启动、第二块 QEMU virtio NIC 编译/启动均通过；Guest 已出现 `eth1`，但没有 IPv4，DHCP 未见 Guest Discover/Request。
- **根因定位：** Guest `dumpsys ethernet` 返回 `Can't find service: ethernet`；AOSP Android 11 SystemServer 在 Emulator 环境明确跳过 Ethernet Service 启动，因其会干扰 QEMU SLIRP 的 eth0。故 eth1 未被 EthernetTracker 管理；并非 QEMU PCI 未枚举，也没有证据表明应用 Network.bindSocket 本身失败。
- **证据边界：** 当前只有 Guest Kernel NIC 存在；无 Android ETHERNET Network、无应用 Network.bindSocket、无双向 UDP/broadcast 证据。不能把本轮标记为第二 Network 通过。
- **决策：** 停止在当前 API30 Emulator 上反复调整 MAC/DHCP/接口名或手工拉起 eth1。下一步只读评估具备 FEATURE_ETHERNET 且启动 EthernetService 的 API30 Automotive/AOSP 镜像；必须另行验证 Wi-Fi/Netsim 同时可用。若没有可维护方案，E2 继续阻塞，保留 E1 + E4 + Robolectric真实 Service dispatch + 硬件多网络证据组合。
- **实现收益/成本：** 查明 QEMU 第二 NIC 到 Guest Kernel 的链路已通，定位到 Emulator 系统服务边界；增加 PoC Guest 诊断和文档。没有生产 Android runtime 改动；workflow 诊断增强需下一次 CI 才能验证。
- **能耗/资源：** TAP/bridge/netns/DHCP 仅在 CI Host；不增加 APK 手机端常驻任务、轮询、扫描、Socket 或 Listener。无手机能耗测量，不声称近零能耗已测。
- **非动作：** 无 E4 修改、无 Production 同步、PR merge、部署、APK安装、服务重启、Armbian或真机操作。


## 1328. AVD Phase E E2 API 30 Automotive / AOSP 镜像可行性审计（2026-12-27）

- **工作线/资产：** WS-AVD / AVD-PLATFORM-001；主记录 §15.7。
- **审计结论：** AOSP Android 11.0.0_r5 SystemServer 以 `ro.kernel.qemu` 判断 Emulator，并在 Emulator 分支跳过 EthernetService，原因是避免干扰 QEMU SLIRP eth0。EthernetServiceImpl.start() 才会启动 EthernetTracker；当前 Guest 的 `dumpsys ethernet: Can't find service: ethernet` 与该源码行为一致。
- **Automotive 镜像边界：** 官方文档确认存在 API30 Automotive x86_64 镜像，但没有证明其修改 emulator guard、启动 EthernetService，或支持 Wi-Fi/Netsim 与 Ethernet Network 并存。不能因 Automotive 名称/FEATURE_ETHERNET 推断 E2 可用。
- **决策：** 不为原版 Automotive image 新建专门 CI 下载/双 Guest 试验；若未来已有镜像可用，只做一次只读 preflight（ro.kernel.qemu、dumpsys ethernet、features、connectivity），Ethernet Binder service 不存在即停止。自建 AOSP 镜像需改 SystemServer 启动条件并将 Ethernet iface regex 限定第二接口，理论可行但引入完整平台构建、framework patch、版本维护及非 stock 语义，成本暂不接受。真实 API30 硬件测试需另行授权，本轮未执行。
- **证据状态：** E2 继续为 `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_EMULATOR_ETHERNET_SERVICE_ABSENT / NETWORK_BINDING_NOT_TESTED`；未触达 Network.bindSocket、双 Guest UDP 或 broadcast。Host relay、手工 IP、手动接口配置不算 LAN E2E。
- **CI：** 诊断增强 SHA `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94` 无可核验 Actions run；本轮未触发 CI，不能标记通过。
- **成本/能耗：** 本轮只读审计，代码成本 0；无 AVD/手机常驻任务、polling、scan、timer、socket/listener 或能耗测量。未改 Production/E4/runtime，未下载镜像、构建 AOSP、安装 APK、部署、重启服务或操作真机/Armbian。
- **依据：** AOSP Android 11 SystemServer https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-11.0.0_r5/services/java/com/android/server/SystemServer.java ; Android Automotive API30 image matrix https://developer.android.com/training/cars/testing/emulator


## 1329. AVD E2 API30 Ethernet 根因源码分支校准（2026-12-27）

- **主记录：** AVD 平台文档 §15.8；本节更正 §1328 中将 API30 问题直接归因于 `ro.kernel.qemu` emulator guard 的表述。
- **源码纠错：** 精确 AOSP tag `android-11.0.0_r5` 的 SystemServer 按 `FEATURE_ETHERNET || FEATURE_USB_HOST` 启动 EthernetService，没有该 tag 下的 `!isEmulator` 跳过分支。另一 AOSP 快照确实有 emulator guard，但未证明它对应当前 Google APIs API30 image。当前缺服务的原因仍可能是 feature 未声明、产品源码分支/guard 差异或 tracker regex 配置，不能提前定性。
- **AAOS 线索：** 一个 2021-07-30 的 `device/generic/car` overlay 把 `config_ethernet_iface_regex` 设为 `do_not_match`，防止 EthernetTracker 抢占 Wi-Fi 默认网络；尚未证明官方 API30 Automotive image 使用该 overlay。故 Automotive 镜像只保留“已缓存时一次只读 preflight”选项，不认定可用或不可用。
- **Preflight 必须项：** PackageManager features（ETHERNET/USB_HOST）、`dumpsys ethernet` service、Tracker regex 对 eth1 的匹配、Connectivity 中 eth1 ETHERNET Network 与 Wi-Fi/Netsim 并存。任何一项不满足即停止完整 PoC。
- **Run 9：** #52119190746 对应 SHA `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94`；记录时仍为 in_progress。其现有诊断不显式输出 `pm list features` 或 regex；最终 artifact 需要按实际覆盖范围解释，不可从 no service 直接推断 feature 根因。
- **状态：** `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_ETHERNET_SERVICE_OR_TRACKER_NOT_ADOPTING_ETH1 / NETWORK_BINDING_NOT_TESTED`。无 bindSocket/UDP/broadcast 证据。
- **成本/能耗/非动作：** 本轮只读源码纠错，代码成本 0；未下载镜像、构建 AOSP、改 workflow/runtime/Production；无手机常驻任务/轮询/扫描/能耗测量；无 APK 安装、部署、服务重启、真机或 Armbian 操作。


## 1330. AVD E2 Run 9 终态与 API30 feature/overlay 诊断补强（2026-12-27）

- **主记录：** AVD 平台文档 §15.9。
- **Run 9：** #52119190746 / SHA `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94` 最终 FAILED；Job #161159870866 failure；artifact #17979304272（18,792 bytes，SHA256 `b0b3eba6ca85fade12eb6cecae0319ea7381879a190323662927bb5346881055`）。Host TAP、Emulator/API30、APK build、双 AVD 创建通过；Guest eth1 kernel NIC 存在但 counters 0、无 IPv4；只有 WIFI wlan0 + CELLULAR eth0；`dumpsys ethernet` 无服务；DHCP 无 Discover/Request/ACK，pcap 24 bytes。无 Network.bindSocket/UDP/broadcast 测试。
- **缺失证据：** Run9 artifact 未包含 Guest PackageManager features、Guest qemu properties、有效 Ethernet iface regex，不能区分 feature gate、产品分支 guard 或 Tracker regex。
- **诊断补强：** E2 workflow 增加 `pm list features`、qemu/boot/hardware properties、`cmd overlay lookup ... config_ethernet_iface_regex` 与 overlay list；提交 `404960da9222df354fdae8987f53cb71f4feb419`。Run10 #52120060472 queued，等待终态及 artifact。
- **状态：** `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_ETHERNET_SERVICE_OR_TRACKER_NOT_ADOPTING_ETH1 / NETWORK_BINDING_NOT_TESTED`。当前失败定位于 Android Network 暴露前置条件，非应用 LAN 协议或 Socket 绑定结论。
- **能耗/范围：** 仅 CI failure diagnostics；无 Guest/Production 常驻轮询/扫描/监听或能耗实测。未改 APK/runtime/E4/Production，无部署、安装、服务重启、真机/Armbian 操作。


## 1331. AVD E2 Run 10 根因收敛与 disposable feature/overlay PoC（2026-12-27）

- **主记录：** AVD 平台文档 §15.10。
- **Run10：** #52120060472 / SHA `404960da9222df354fdae8987f53cb71f4feb419` 最终 FAILED；Job #161162603622 failure；artifact #17979939112（20,124 bytes，SHA256 `7435f50084a2d1825af7fbcf59c8f1c89fd5894ea76a9c33c62e6c4fb3533961`）。Host TAP/API30/Build/双 AVD 均通过；Guest 网络验收失败，diagnostics/cleanup/upload 成功。
- **根因证据：** Guest `pm list features` 无 `android.hardware.ethernet` 和 `android.hardware.usb.host`；`ro.kernel.qemu=1`、hardware=ranchu；有效 `config_ethernet_iface_regex=eth\\d`，仅默认 android overlay；无 Ethernet Binder service。Android11.0.0_r5 SystemServer 按 ETHERNET 或 USB_HOST feature 启动 EthernetService。因此当前 Google APIs API30 镜像缺少两项 feature 是最直接的服务未启动原因。
- **附加风险：** 默认 `eth\\d` 同时匹配 eth0（QEMU SLIRP/Cellular）与 eth1，不能只增加 feature 后就继续；必须先将测试资源覆盖为 eth1-only，避免接管 eth0。
- **下一步：** 仅在 disposable AVD 内尝试 `adb root/remount`、注入标准 Ethernet feature XML、用 Android 11 `cmd overlay fabricate` 覆盖 regex=eth1，重启后验证服务、eth1 ETHERNET Network、wlan0/eth0 保持；任何权限/overlay 失败即停止。成功也只代表 modified API30 Emulator test evidence，不代表 stock AAOS/OEM。无完整 AOSP build。
- **状态：** `E2_KERNEL_ETH1_PRESENT / API30_ETHERNET_AND_USB_HOST_FEATURES_ABSENT / DEFAULT_REGEX_ETH_DIGIT_MATCHES_ETH0_AND_ETH1 / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED`。Run9/Run10 均未触达 bindSocket/UDP/broadcast。
- **成本/能耗/范围：** Run10 只增加 CI diagnostics；下一步为一次性 Guest system shim，不改 APK/runtime/Production；无常驻手机任务/能耗测量。无 PR merge、部署、真机或 Armbian 操作。


## 1332. AVD E2 disposable API30 Ethernet feature + eth1-only overlay PoC（2026-12-27）

- **主记录：** AVD 平台文档 §15.11。
- **提交：** 3399412a235f83fdda2180a7848d3224f2886a41，仅修改 E2 专用 workflow。
- **Guest 内 test shim：** adb root/uid0 → cmd overlay fabricate 把 config_ethernet_iface_regex 覆盖为 eth1 → adb remount → 注入标准 android.hardware.ethernet feature XML → reboot → 验证 feature、有效 regex 和 Ethernet Binder service → 再继续 DHCP/Network/bindSocket/UDP。
- **Run11：** #52121090811 queued，等待终态和 artifact。任何 root/remount/fabricate 前置失败均停止，不跳过检查。
- **边界：** 仅 disposable Guest 的 test shim；即使通过也只代表 modified API30 Emulator，不代表 stock Android/AAOS/OEM；不构建完整 AOSP、不改 app/Instrumentation/Production/E4。
- **能耗/范围：** 仅 CI 启动期执行，不引入 APK 常驻任务，无能耗实测；无真机/Armbian/部署/服务重启。


## 1333. AVD E2 Run 11：root 可用但 API30 不支持 overlay fabricate（2026-12-27）

- **主记录：** AVD 平台文档 §15.12。
- **Run11：** #52121090811 / SHA 3399412a235f83fdda2180a7848d3224f2886a41 最终 FAILED；Job #161165898154 failure；artifact #17980743894（22,079 bytes，SHA256 36cb5b4e45461d904ae52261e3ca37b74542f13b65554e7467f6ad4fd6769a9a）。
- **证据：** adb root 成功，Guest uid=0；cmd overlay fabricate 返回 Unknown command，脚本按预期停止；未执行 remount/feature XML injection/reboot/ethernet service test。
- **下一方案：** disposable Guest 内构建 static RRO APK（framework resource regex=eth1），预置到 /product/overlay；Ethernet feature XML 预置到 /product/etc/permissions；先试 adb remount。若 remount/RRO build/load/eth0 isolation 任一失败则停止，不做完整 AOSP build。RRO target android 若无 overlayable resource 必须预装系统镜像/分区，不能普通 data install。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_ETHERNET_AND_USB_HOST_FEATURES_ABSENT / CMD_OVERLAY_FABRICATE_UNAVAILABLE / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** 只改 E2 workflow；Guest root 测试在 disposable AVD；无 app/runtime/Production/E4 改动、无手机常驻任务或能耗测量，无真机/Armbian/部署。


## 1334. AVD E2 Run12/13：static RRO 已构建，remount 受 writable-system 限制（2026-12-27）

- **主记录：** AVD 平台文档 §15.13。
- **Run12：** #52121908993 / SHA 02ac628e3f4eb6ee3aca14e9af275e40675bf8f3，FAILED；artifact #17980423825。
- **Run13：** #52121935120 / SHA d223dad0213ec2ce440bc6a9a561019dd3f7d358，FAILED；artifact #17981690647（19,295 bytes）。AAPT2 framework-res pull、RRO compile/link、keytool/apksigner 均成功，产出 signed RRO 8,526 bytes / unsigned 1,331 bytes。
- **失败点：** adb root 成功，但未带 -writable-system 启动的 Emulator 无法 adb remount；scratch/OverlayFS logical partition metadata 写入 Operation not permitted，system/product 只读。没有 push feature XML/RRO、没有 reboot、没有 Ethernet service/Network 验证。
- **下一步：** commit 34382e9b2a0da2413c41047121fed081edb192ff 给两个 AVD 加 -writable-system，RRO/feature XML 改写入 /system/overlay 和 /system/etc/permissions。Run14 #52122484791 in_progress，等待终态。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / AVD_WRITABLE_SYSTEM_NOT_YET_ENABLED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable AVD/CI only；无 app/runtime/Production/E4 改动，无设备常驻任务或能耗测量，无真机/Armbian/部署。


## 1335. AVD E2 Run14：remount 已成功配置，需先 reboot 后写入（2026-12-27）

- **主记录：** AVD 平台文档 §15.14。
- **Run14：** #52122484791 / SHA 34382e9b2a0da2413c41047121fed081edb192ff FAILED；artifact #17981680741。
- **证据：** -writable-system 后 adb remount succeeded，OverlayFS 已为 system/vendor/product/system_ext 配置，但 adb 提示先 reboot 才生效。脚本未 reboot 就 mkdir /system/overlay，返回 Read-only file system；无 RRO/feature 文件 push、无 Ethernet service/Network 测试。
- **下一步：** remount → reboot → adb root/wait_boot → push RRO + feature XML → reboot → 验证 feature/regex/service/eth1 Network；失败即停止。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / ADB_REMOUNT_CONFIGURED_REBOOT_REQUIRED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable CI Guest only；无 app/runtime/Production/E4 改动、无设备常驻任务或能耗测量，无真机/Armbian/部署。


## 1336. AVD E2 Run15：remount 后先 reboot 再写 system files（2026-12-27）

- **主记录：** AVD 平台文档 §15.15。
- **提交：** 3f19b5da16ac527bac726885613e0eace67b5e55。
- **调整：** adb remount → reboot/wait → adb root/wait_boot → 写入 static RRO 与 Ethernet feature XML → reboot/wait → 验证 feature/overlay/service/eth1。
- **Run15：** #52123008187 queued，等待终态与 artifact。
- **边界：** disposable API30 Guest only；失败即停止；成功也仅 modified emulator evidence。无 app/runtime/Production/E4/真机/Armbian/部署动作。
- **能耗：** CI 启动期一次性操作，无 APK 常驻轮询/扫描/监听，无能耗实测。


## 1337. AVD E2 Run15：remount reboot 后 ADB 未恢复，改用标准 disable-verity 顺序（2026-12-27）

- **主记录：** AVD 平台文档 §15.16。
- **Run15：** #52123008187 / SHA 3f19b5da16ac527bac726885613e0eace67b5e55 FAILED；artifact #17982211318。
- **证据：** -writable-system + adb root 成功；adb remount 自动 disable verity 并成功配置 OverlayFS；随后 reboot 后 emulator-5554 300s 内未重新连上，exit 124。没有 push 文件或执行第二阶段验证。
- **下一步：** 改用 AOSP 标准顺序 adb root → adb disable-verity → reboot/wait → adb root/wait_boot → adb remount → 写 RRO/feature XML → reboot/wait。若失败则停止。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / WRITABLE_SYSTEM_ENABLED / DISABLE_VERITY_REBOOT_ADB_RECONNECT_UNVERIFIED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable AVD only；无 app/runtime/Production/E4 改动，无设备常驻任务/能耗测量，无真机/Armbian/部署。


## 1338. AVD E2 Run16：采用 AOSP disable-verity/reboot/remount 顺序（2026-12-27）

- **主记录：** AVD 平台文档 §15.17。
- **提交：** 2011bb5f6776efff16298bb4fd006c90077a54d3。
- **顺序：** adb root → adb disable-verity → reboot/wait → adb root/wait_boot → adb remount → push RRO/feature XML → reboot/wait → 验证 overlay/feature/service/eth1 Network。
- **Run16：** #52124231836 queued，等待终态/artifact。
- **边界：** disposable Guest only；失败停止；无 app/runtime/Production/E4/真机/Armbian/部署动作。


## 1339. AVD E2 Run16：disable-verity 成功但 Guest reboot 后 ADB 不恢复（2026-12-27）

- **主记录：** AVD 平台文档 §15.18。
- **Run16：** #52124231836 / SHA 2011bb5f6776efff16298bb4fd006c90077a54d3 FAILED；artifact #17982565749。
- **证据：** adb root 成功；adb disable-verity 成功并启用 OverlayFS；reboot 后 emulator-5554 300s 内未恢复，exit 124；host emulator log 只有初始 boot completed，之后 adb error: closed/device not found/offline。未执行第二阶段 remount/文件写入/feature/RRO/service 测试。
- **最后低成本尝试：** adb remount -R 代替显式 disable-verity + reboot；若仍无法恢复 ADB，则停止当前 Google APIs API30 AVD 系统注入路线，不做完整 AOSP build。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / DISABLE_VERITY_SUCCEEDED / GUEST_REBOOT_ADB_RECONNECT_FAILED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable AVD only；无 Guest 文件写入、无 app/runtime/Production/E4/真机/Armbian/部署改动，无能耗实测。


## 1340. AVD E2 Run17：remount -R 配置 OverlayFS 并触发 reboot，ADB 255 被误判（2026-12-27）

- **主记录：** AVD 平台文档 §15.18。
- **Run17：** #52125388692 / SHA ddf36ffc0bbf94779148301d2d8e34f4c7ed416a FAILED；artifact #17982795838。
- **证据：** remount -R 输出 Successfully setup overlayfs、rebooting device，随后 adb exit 255，set -e 提前退出；尚未 wait-for-device / wait_boot，也没有写入文件或验证服务。
- **修正：** commit 40dcb7f2d9291570ef51c6e40b15656912e317a3 捕获输出；仅在明确打印 rebooting device 时容忍非零返回，仍要求重连与 wait_boot 成功，否则失败关闭。
- **Run18：** #52127650712 queued。
- **状态：** E2_KERNEL_ETH1_PRESENT / STATIC_RRO_BUILD_VERIFIED / REMOUNT_R_CONFIGURED_OVERLAYFS / REBOOT_RECONNECT_NOT_YET_VERIFIED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable AVD only；无 app/runtime/Production/E4/真机/Armbian/部署操作；无 APK 常驻任务或能耗测量。


## 1341. AVD E2 Run18：remount -R 已触发 reboot，但 Guest ADB 300 秒未恢复（2026-12-27）

- **主记录：** AVD 平台文档 §15.21。
- **Run18：** #52127650712 / SHA 40dcb7f2d9291570ef51c6e40b15656912e317a3 FAILED；Job #161186831725；artifact #17983696906（19,413 bytes，SHA256 287da839c8e1602768af3df55cd3e2be2fca7f985de6d2958a1d524442d7f0e5）。
- **证据：** remount -R 已配置 system/vendor/product/system_ext OverlayFS 并输出 rebooting device；容错逻辑正确忽略断连 exit 255，随后 wait-for-device 300 秒仍 exit 124。Host Emulator log 仅确认初始 boot completed，存在 device not found/offline；不能确认 Guest reboot 后 boot 状态。PCAP 为空，0 packets；UDP 阶段未执行。
- **未触达：** RRO/feature XML push、第二阶段 reboot、overlay/feature/EthernetService/eth1 Network、Network.bindSocket、unicast/broadcast。
- **最后一次低成本诊断：** commit 6748fc3355ff2d4d194c0e475fa68c94ee254cdb 增加 adb reconnect device、一次 host ADB server restart 与进程/transport诊断；Run19 #52129050637 in_progress。若仍无法恢复，停止当前 Google APIs API30 AVD system-injection 路线，不做完整 AOSP build。
- **状态：** E2_KERNEL_ETH1_PRESENT / STATIC_RRO_BUILD_VERIFIED / REMOUNT_R_CONFIGURED_OVERLAYFS / GUEST_REBOOT_ADB_RECONNECT_FAILED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable CI only；无 app/runtime/Production/E4、真机、Armbian、部署操作；无 APK 常驻任务或能耗测量。


## 1342. AVD E2 Run19：最后一次 ADB 恢复诊断失败，停止 API30 system-injection 路线（2026-12-27）

- **主记录：** AVD 平台文档 §15.22。
- **Run19：** #52129050637 / SHA 6748fc3355ff2d4d194c0e475fa68c94ee254cdb FAILED；Job #161191326327；artifact #17983919598（19,521 bytes，ZIP SHA256 6314bb46f05f1f8f5165b84fd9c3abac8d305399e07d89e215528c5571a1eb3a）。
- **阶段通过：** Host TAP/namespace、API30 image、APK build、isolated TAP bridge/DHCP、dual AVD create、static RRO build/sign。
- **失败证据：** Sender adb remount -R 成功配置 system/vendor/product/system_ext OverlayFS 并触发 reboot；容忍 exit 255 后等待 Guest，adb reconnect device 无效；一次 host ADB server restart 后 emulator-5554 和 emulator-5556 均 offline；180 秒 wait-for-device exit 124。cleanup 记录 tapdfe21 NO-CARRIER/state DOWN；tcpdump 0 packets，PCAP 空。
- **未执行：** reboot 后 boot 验证、RRO/feature XML 注入、EthernetService/eth1 Network、Network.bindSocket、UDP unicast/broadcast。
- **停止决策：** 已用完约定的最后一次低成本诊断，停止当前 Google APIs API30 writable-system/remount/system-injection 路线；不再试其他 reboot/remount 变体，不进行完整 AOSP build。失败归类为 Guest/ADB lifecycle 与测试平台阻塞，不是 LAN UDP 数据路径失败。
- **后续候选：** 仅先评估无需 Guest reboot/system injection 的预置 Ethernet-capable image/平台；须先确认 EthernetService + eth1 Android Network，才进入 UDP 数据面。Host relay 不得充当 LAN E2E 证据。
- **状态：** E2_HOST_TAP_NAMESPACE_PREFLIGHT_PASS / E2_DUAL_AVD_CREATED / E2_TAP_SECOND_GUEST_NO_CARRIER / API30_SYSTEM_INJECTION_STOPPED / GUEST_ADB_RECONNECT_FAILED / ETHERNET_SERVICE_NOT_VERIFIED / NETWORK_BINDING_NOT_TESTED / UDP_NOT_TESTED。
- **范围/能耗：** disposable CI only；无 app/runtime/Production/E4/真机/Armbian/部署改动，无常驻任务或能耗测量。


## 1343. AVD E2 后续候选：预置 AAOS image 需要先证明 EthernetService 启动条件（2026-12-27）

- **主记录：** AVD 平台文档 §15.23。
- 官方 Android Automotive Emulator 文档列有 API30 x86_64 Automotive image，也列有 API32/API35 image；但未承诺 EthernetService/TRANSPORT_ETHERNET。
- AOSP Android 11 SystemServer 一个正式版本在 emulator 情况下无条件跳过 EthernetService（避免 QEMU SLIRP eth0 冲突）；另一 Android 11 mainline-extservices 分支按 FEATURE_ETHERNET 或 FEATURE_USB_HOST 启动服务。不同源码分支不能混为一谈。
- 下一步只审计预置镜像包元数据、对应 SystemServer 条件与 eth interface regex；必须证明 EthernetService + eth1 Network 后，才建议一次 boot-only CI probe。禁止 system injection/remount 与 UDP 测试提前启动。
- **状态：** API30_GOOGLE_APIS_SYSTEM_INJECTION_STOPPED / AAOS_PREBUILT_IMAGE_STATIC_AUDIT_CANDIDATE / ETHERNET_SERVICE_NOT_YET_PROVEN / UDP_NOT_TESTED。


## 1344. AVD E2 API32/API35 Automotive 预置镜像静态审计：当前不进入 boot-only CI（2026-12-27）

- **主记录：** AVD 平台文档 §15.24。
- **发现：** AOSP Android 12/较新 SystemServer 依据 FEATURE_ETHERNET 或 FEATURE_USB_HOST 启动 EthernetService；但没有具体 Google Automotive image revision 的 feature 声明证据。
- **关键反证：** AOSP device/generic/car common overlay 曾将 config_ethernet_iface_regex 设置为 do_not_match，明确为避免 EthernetTracker 接管 Wi-Fi 默认网络。该历史配置不能证明 API32/API35 包必然沿用，但足以否定“Automotive 镜像自然具备 eth1 Ethernet Network”的推断。
- **接口条件：** 必须读取目标镜像最终合并的有效 regex，证明 eth1 匹配且 eth0 不被错误接管；通用 AOSP 默认值不能代替具体 image resource。
- **结论：** API32/API35 Automotive = UNVERIFIED / NO-GO FOR BOOT-ONLY CI。当前没有同时证明 EthernetService 启动、feature gate 满足、eth1 被跟踪且 eth0 被隔离的具体包级证据；不启动新 CI，不做 Guest system injection/remount，不恢复完整 AOSP build。
- **恢复门槛：** 取得具体镜像 revision 对应的 feature XML/PackageManager feature、最终资源 regex 和对应 SystemServer 启动分支证据后，再评估一次只读 boot-only probe。
- **边界/能耗：** 只读静态研究，无设备运行、无 runtime/workflow/Production/真机/Armbian/部署改动，无手机常驻任务或能耗测量。


## 1345. AVD 专题阶段性收口：暂缓 3 AVD，保存自动化 ROI 与重启门槛（2026-12-27）

- **主记录：** AVD 平台文档 §15.25。
- **决策：** AVD 专题暂时收口，不立即启动 3 AVD。Phase E 不标记整体完成：E1 完成；E2 仅完成 Host TAP/namespace 与双 AVD 创建等基础设施验证，Guest 独立 Ethernet Network 和 Guest-to-Guest UDP 仍未证明。
- **原因：** 双 AVD 尚未解决 Android Guest 对第二 TAP 接口的管理问题；增加第三台 Guest 不会补足 EthernetService/eth1 Network 前置条件，只会扩大 ADB、拓扑、DHCP、路由和 CI 成本。API30 system-injection 路线停止，API32/API35 Automotive 仍 NO-GO FOR BOOT-ONLY CI。
- **已保存 ROI 建议：** 失败按 PRODUCT/TEST/HARNESS/ENVIRONMENT/UNKNOWN 分类；记录是否进入目标测试、是否触达生产路径、是否复现；快速测试优先，单 AVD 用于 ART/Framework，双 AVD 仅用于必要的双节点端到端；前置环境失败立即停止；不提前建设通用框架；统计真实生产缺陷捕获/根因/修复/回归数量并与工具及 CI 成本比较。
- **3 AVD 重新立项条件：** 必须有双 AVD 无法覆盖的明确生产场景及独有证据价值，例如三节点发现/广播、一个发送者双接收者扇出、多发送者并发与重复 ingress/ACK 去重。启动前先证明双 Guest 独立 Android Network、Network.bindSocket、双向 UDP，再证明三 Guest 网络、地址/MAC、ADB 与逐节点诊断稳定；限时 disposable PoC，前置失败即停。
- **范围/能耗：** 文档更新决策，无 runtime/workflow/Production/真机/Armbian/部署改动，无 CI 触发，无能耗测量。自动化不替代 OEM 无线电、STA/AP/VPN/热点、漫游/RF、后台保活与真实功耗测试。
- **状态：** AVD_TOPIC_PAUSED / E1_COMPLETE / E2_HOST_INFRA_PARTIAL / GUEST_ETHERNET_AND_UDP_UNPROVEN / THREE_AVD_DEFERRED。



## 1346. 双 Android TV Guest TAP Ethernet 与双向 UDP 验收通过并已吸收到集成分支（2026-12-28）

- **主记录：** `docs/repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md` §15.26。
- **实验验证：** 分支 `experiment/avd-tv-single-guest-20261228`，SHA `c0c96408496a28aa8e58e3c32997ebbd26540b2b`；Run [#52188141823](https://github.com/shua00/rebackmyphone3/actions/runs/52188141823) completed/success；Artifact #18008060475，71,368 bytes，SHA-256 `1cd045f8b6d28933388441aed652b22f0d5d2278cbec87c9e689dde753358a4f`。
- **选择性吸收：** PR [#23](https://github.com/shua00/rebackmyphone3/pull/23) 已 squash merged；集成分支代码合并 SHA `061400695ee9d9a58b36532c1deb2aad30d1abf4`。仅吸收 3 个文件：`.github/workflows/avd-tv-dual-guest-udp.yml`、`AndroidTvDualGuestUdpTest.java`、`app/src/debug/AndroidManifest.xml`。29 个实验分支提交未整体合并；没有修改主/Release Manifest、生产 runtime、依赖或协议。
- **合并后精确 CI：** Run [#52193892794](https://github.com/shua00/rebackmyphone3/actions/runs/52193892794)，被测 SHA `061400695ee9d9a58b36532c1deb2aad30d1abf4`，completed/success，唯一 Job 全部步骤成功。Artifact #18008579377，69,861 bytes，SHA-256 `2fe76ad4157b7262e138443a43ec6cf5cc3455d79fe036d12b1f5b44728bcfa9`。Artifact 再次确认 DHCP `.111/.112`、两端 instrumentation `OK (1 test)`、624-byte SLL2 PCAP、8 packets captured / 0 dropped、四个 UDP payload，packet list 记录 `tapdftv0` / `tapdftv1` 接口标签，`TV_DUAL_GUEST_UDP_GATE=PASS`。
- **单 Guest 独立 gate：** 未吸收 `avd-tv-single-guest-probe.yml` 与 `AndroidTvEthernetProbeTest.java`。PR 阶段两次单 Guest Job 均未进入 instrumentation：ADB transport 未就绪、TAP NO-CARRIER、DHCP bind 失败；首次 Artifact 明确记录 QEMU 打开 `/dev/net/tun` 返回 `Operation not permitted`。分类为 `ENVIRONMENT / HARNESS-PREFLIGHT`，不是 Android 测试断言失败。双 Guest 测试已在两个 Guest 分别验证 Ethernet Network 与 `Network.bindSocket()`，故本批不重复吸收单 Guest gate；其独立模块保留在实验分支，待平台问题有明确修复证据后再单独评估。
- **结论：** `INTEGRATION_ABSORBED / INTEGRATION_CI_PASSED`；AVD E2 双 Guest Ethernet 与 IPv4 UDP 单播在 Android TV API36 disposable AVD 环境得到验证。该证据不等同 Device Finder 生产发现/广播/组播/ACK/分片/重试、OEM 真机或真实能耗验收。
- **资源/能耗：** 双 Guest instrumentation 使用 NetworkCallback/CountDownLatch 保持 Network；CI 中一次性启动/终止 tcpdump、dnsmasq 与两个 disposable AVD。没有新增手机常驻扫描、轮询、listener/multicast lock；没有 idle CPU/wakeup/traffic/电池测量，不宣称 near-zero energy。无 Production runtime、真机、Armbian、部署或服务重启操作。
- **SHA 绑定说明：** Run #52193892794 绑定代码合并 SHA `0614006...`。本条和平台文档 §15.26 是后续 docs-only 提交；未改变上述三个代码文件。不能把该 Run 改写为测试了后续文档提交 SHA。


## 1347. BC-07B Python Recovery Worker lifecycle 完成（2026-12-28）

- **Integration code SHA：** `d4dbaa02ea4887763650e30dbc04146fb5c01305`；[Actions Run #4855](https://github.com/shua00/rebackmyphone3/actions/runs/52220156640)，18/18 Jobs 全部终态 SUCCESS。
- **实现范围：** `chat.py`、`rescue2.py`、`server2.py` 各保留一个既有进程级 Recovery Worker；没有新建并行调度器、每 Peer 线程或第二份恢复状态。
- **等待模型：** 新增共享核心 `next_outgoing_retry_at_ms()`，从持久化 Outbox/target 与当前 active、verified、未过期 Peer×Path route 计算最近重试 deadline。Worker 使用 `Event.wait(timeout)`；无 Listener 或没有到期任务时无限期等待，不再每秒空闲轮询。
- **唤醒闭环：** 持久化新 Outbox、认证 Challenge/Route 激活、Fragment ACK、已接受的 message ACK、Listener bind/rebind 均唤醒既有 Worker。最终发送仍通过原有 Route token、Path、Lease、Outbox/bitmap 校验；未改变 wire protocol、端口或数据库 schema。
- **停止生命周期：** 三服务均提供 `stop_v2_recovery_retry_worker(timeout=2.0)`，设置 Stop Event + Wake Event 并 Join；Supervisor 在退出时清理 singleton/thread 引用。完整服务 SIGTERM、HTTP drain、DB close 和端口释放仍归 BC-08B，不在本批提前宣称完成。
- **退避与异常：** 保留既有 Outbox retry backoff；Schema/持久化读取错误使用可被事件打断的 4 秒等待；Supervisor 意外异常使用可被 Stop Event 打断的 1 秒退避；仍到期但暂不可派发的行采用有界 1 秒重试。这些只在错误/积压状态触发，不构成空闲周期轮询。
- **测试：** Python 全量 704 tests / 1 skipped / 0 failures；新增真实 Thread 的空闲等待→Stop→Join 测试覆盖三个服务。Windows + Ubuntu 专项矩阵均通过 chat/Rescue2 进程重启恢复、三服务 Listener/ACK/端口隔离、Listener 重启和持久化分片恢复。
- **其余验收：** Android E4 process/SQLite isolation、双 AVD direct UDP topology smoke、Windows socket binding、三节点模拟器、U39 receive-order、BC-06D concurrency、RS/CH packages、Rescue2 diagnostic reference model、APK build 均通过。Artifacts：Android unit reports #18020795677；APK bundle #18019921886；E4 process isolation #18019767447；dual-AVD diagnostics #18019089950。
- **资源/能耗：** 无新增网络扫描、轮询 timer、socket、Listener、MulticastLock/WakeLock 或 per-peer worker。无待办时 Worker 阻塞等待；deadline 到期/事件时才执行 DB 查询与调度。没有 CPU/wakeup/电池实测，不宣称 near-zero energy。
- **非动作：** 仅 Integration；Production runtime 未改，PR 未合并，无部署、APK 安装、服务重启、Armbian 或真机操作。
- **下一步：** BC-08A 三服务独立进程 E2E；BC-08B 再单独验收完整 graceful shutdown/port release。U01 ART 与 OEM/现场/能耗证据仍是独立开放项。


## 1348. BC-08A 三服务独立进程 E2E — Integration 完成（2026-12-28）

- **精确证据：** Integration `integration/device-finder-mainline` SHA `c99073386871df699a4719b9c3d0ebe5dc0a5c46`；Actions Run [#4882](https://github.com/shua00/rebackmyphone3/actions/runs/52235702555)，ID `52235702555`，tested SHA 与 HEAD 相同。20 Jobs 中 19 个适用/required Jobs success，Android Build Job 因无 Android 源码变化跳过；Workflow 最终 success。
- **Windows BC-08A：** 主流程 2 tests / 144.542s 通过，覆盖 chat 启动顺序、proxy/standalone、Rescue2 生产 `send_chat_v2()`、固定接收者、离线目标、378/517 分片真实 UDP、发送端重启、接收端重启和 durable ACK/assembly。另一个交叉服务身份测试 1 test / 3.116s 通过，覆盖 Rescue2→chat.py、chat.py→server2、server2→Rescue2；错误 Service ID ACK 被拒绝，不推进 ACK bitmap。
- **DB 作用域：** 测试确认 server2/Rescue2 使用共享 DB，chat.py 使用独立 DB。该测试结果不等于完整并发 writer、锁竞争、进程崩溃 DB topology 矩阵全部关闭。
- **平台证据：** Ubuntu BC-08A success；Python 707 tests / 2 skipped；Windows socket binding/wildcard UDP Path、双 AVD UDP topology、Android process/SQLite isolation 与其余适用 CI Jobs success。
- **根因：** Windows UDP socket 对离线端点发送后，异步 ICMP Port Unreachable 以 `WSAECONNRESET 10054` 返回并打断 `WSARecvMsg`。Integration 修复在 Windows Adapter 初始化时通过 Winsock `WSAIoctl(SIO_UDP_CONNRESET, FALSE)` 禁用异步 reset 通知；并修正 ctypes `use_last_error` 与 `WSAGetLastError` 的交互，使错误码真实可见。Rescue2 listener failure 日志新增 error/errno/winerror。
- **测试 harness 修复：** Rescue2 使用独立测试端口 8888（server2 8887、chat 8890）；path-bound sender socket 在 dispatch 前显式 `enable_packet_info()` 并保持 blocking，ACK 等待使用 select deadline。未修改设备默认端口。
- **资源审计：** 新增的是 socket 初始化时一次性 Winsock 配置与异常诊断字段；没有新增 idle polling/timer/scan/thread/socket/Listener/MulticastLock/WakeLock。无功耗实测，不宣称 near-zero energy。
- **未关闭项：** Stage-0/R2 仍未 Exit；完整 challenge/endpoint 负向矩阵、短消息边界、DB 并发/崩溃矩阵、BC-08B graceful shutdown/HTTP drain/DB close/逐服务 port release、Armbian systemd、现场 OEM/真实 LAN 与功耗测量仍开放。
- **授权边界：** 仅 Integration；Production 未同步，无 PR merge、部署、APK 安装、服务重启、Armbian 或真机动作。下一批 BC-08B 单独推进。
## 1349. Windows Socket Binding / Network Paths 测试等待保护补强（2026-12-28）

- **精确代码 SHA：** 540d671211432b67d3ec3173c01549a92721bd40；Actions Run #4883，ID 52242830133，20/20 Jobs 全部 completed / success（Android Build 本轮实际执行并成功）。
- **变更：** .github/workflows/build.yml 为 validate-windows-socket-binding 设置 10 分钟 Job timeout；tests/test_lan_p2p_network_paths.py 使用 select.select() 为平台专用 UDP 接收增加显式 deadline，并增加无数据报负向测试；真实 UDP loopback 和 Windows wildcard UDP Path 测试共用有界接收 helper。
- **专项结果：** Windows test_lan_p2p_socket_binding.py 14 tests / 1 platform skip；test_lan_p2p_network_paths.py 12 tests / 0 skip。新增无数据报测试在 50ms deadline 内按预期失败并被测试捕获；真实 UDP Path 与 wildcard PacketInfo 用例通过。Job success。
- **历史 CI 处理：** #4875 / #4876 / #4877（Run IDs 52231453338 / 52232400487 / 52232576717）由用户手动取消，状态保持 cancelled，不得计作成功；原失败证据保留。BC-08A 修复后验证为 #4882；本测试保护补强以 #4883 为精确验证。
- **资源审计：** 仅测试/CI 层变更，不修改生产网络运行时；不新增生产 idle polling、timer、scan、thread、socket、Listener 或 MulticastLock/WakeLock。无能耗实测，不宣称 near-zero energy。
- **边界：** 仅 Integration；Production 未同步，无部署、APK 安装、服务重启、Armbian 或真机动作。BC-08B graceful shutdown/HTTP drain/DB close/port release 仍独立开放；Stage-0/R2 未 Exit。


## 1350. BC-08B 三服务 graceful shutdown Integration 验收（2026-12-28）
- **精确 tested HEAD：** ce90801ec6375e4ae984edf3ad9964fae411fc0a；Run [#4900](https://github.com/shua00/rebackmyphone3/actions/runs/52253959356)，ID 52253959356，completed/success，22 Jobs 中 21 success、1 build skipped（无 Android 源码变更）。
- **BC-08B Windows/Ubuntu：** 两平台各 3 tests 全部通过；Windows 3.953s，Ubuntu 1.559s。覆盖 dispatcher drain 与 submit/close race、三服务独立进程、认证 UDP 消息 durable commit、关闭后 SQLite integrity_check 和 TCP/UDP port release。
- **Windows accept 唤醒：** 使用主线程非阻塞 socketpair + signal.set_wakeup_fd + select；SIGBREAK handler 设置 Stop Event，wakeup fd 唤醒 select，避免依赖阻塞 Winsock accept 被信号直接中断；无固定间隔 idle polling。
- **全量 CI：** Python 711 tests / 2 skipped；Windows BC-08A 2 tests / 175.038s 与跨服务 ACK 身份测试通过；Android E4 process/SQLite isolation、双 AVD UDP topology、U39、BC-06D、Recovery Worker、三节点模拟器、socket binding、RS/CH packages、Rescue2 diagnostics 等适用 Jobs success。
- **边界：** 正常负载下 graceful shutdown/worker drain/端口释放已验证；测试未刻意制造 active HTTP slow-client/straggler。server2 executor.shutdown(wait=True) 不提供硬超时，处理线程卡在非 socket 工作中的故障注入仍开放。不得扩大为“所有 pathological handler 都有硬退出上界”。
- **能耗：** UDP recvfrom、TCP accept、signal select 均阻塞等待；停止时一次性 wake。Recovery Worker event/deadline-driven；既有 offline detector/command cleaner 使用 300s/3600s Stop Event wait；50ms wait 仅用于 active HTTP shutdown drain（最多 30s）。未做 CPU/wakeup/battery 测量，不宣称 near-zero energy。
- **成本：** BC-08B 17 commits、7 files、+796/-169（净 +627 行）。本批 Windows 定位期间提交过碎；不重写共享历史，后续批次集中提交。
- **授权：** Integration only；Production 未同步，无 PR merge、部署、APK 安装、服务重启、Armbian 或真机动作；Stage-0/R2 未 Exit。

## 1351. BC-08B squash 后最终证据链校准（2026-12-28）

- **状态：** BC-08B COMPLETE / INTEGRATION_VERIFIED。本节更正 §1350 的最终提交与验收绑定；§1350 保留为 squash 前实现验证的历史记录，不删除、不改写历史 Run。
- **最终代码提交：** 1428a856fbd61aeb020cb2d9e28a531867050a34（feat: complete BC-08B graceful shutdown lifecycle），父提交 f250babccf2559aaae3917b92909c7f3974a6167，tree c5c46c55b8d4ad3693a452ecb00598e6c95eed96。该 tree 与 Run #4900 被测代码 tree ce90801ec6375e4ae984edf3ad9964fae411fc0a 一致；因此 #4900 是相同内容的 pre-squash 代码验证，不是最终 squash commit SHA 的验收记录。
- **最终文档提交：** 9b286cb34e9e65df253b777a6faf57a1d8f9aa7c，父提交为最终代码提交；当前校准前 Integration HEAD 即该 docs commit。
- **Squash 后精确 SHA CI：** Actions Run #4901（https://github.com/shua00/rebackmyphone3/actions/runs/52259983732），ID 52259983732，对应最终代码提交 1428a856fbd61aeb020cb2d9e28a531867050a34；completed / success，22/22 Jobs success，0 failure、0 skipped、0 active。这才是 squash 后最终代码 SHA 的直接 CI 证据。
- **代码成本：** 从 BC-08B 基线 f250babccf2559aaae3917b92909c7f3974a6167 到最终代码 tree，7 files、+796/-169，净 +627 行；17 个实现过程提交已压为一个逻辑代码提交。§1350 的“17 commits”是 squash 前过程数量，不是最终历史提交数。
- **验证范围：** dispatcher admission-close/drain 与 submit-close race；chat.py、rescue2.py、server2.py 独立进程启动、认证 UDP durable commit、正常负载关闭、SQLite integrity、TCP/UDP port release；Windows 与 Ubuntu 专项均通过。#4900 的专项细节和完整回归记录继续作为补充证据。
- **明确限制：** 未注入 active HTTP slow-client/straggler 或 handler 卡在非 socket 工作中的故障。executor.shutdown(wait=True) 不提供硬超时；关闭剩余客户端 socket 后，非 socket 阻塞处理线程仍可能延迟进程退出。不得宣称 pathological handler 全部具有硬退出上界。DB 并发 writer/锁竞争/崩溃拓扑、完整 challenge/endpoint 负向矩阵、短消息边界、Armbian systemd、真实 LAN/OEM/现场及功耗测量仍未由 BC-08 关闭。
- **能耗/资源：** UDP/TCP listener 与 Windows signal wait 为阻塞等待，停止时一次性 wake；Recovery Worker event/deadline-driven；既有 300s/3600s 等待可被 Stop Event 中断；50ms wait 仅用于最长 30s 的 active HTTP shutdown drain。无 idle listener polling；无新增扫描/广播/常驻线程或 WakeLock。未测 CPU/wakeup/battery，不声称已实测近零能耗。
- **边界：** 仅 Integration；Production 未同步，无 PR merge、部署、APK 安装、服务重启、Armbian 或真机操作。Stage-0/R2 仍 IN_PROGRESS / NOT EXIT。

## 1352. BC-09 Pass B — Cross-Platform / PR #19 当前化检查点（2026-12-28）

- **状态：** `BC-09 / PASS_B_IN_PROGRESS`。本节为只读代码/测试/分支证据核对，不是 PR 合并，也不代表 PR #19 已全量吸收。
- **实时 refs：** Integration `5111d6126bba59d6c632ad57b06bdc622474cbf8`（tree `fe1ec3b2a7691c2c4a3475dbb52c5fd0fa565363`）；Production authority `feature/lan-p2p-v2-only` 当前 SHA `8985c98eee153055bafe3ce443b06057f4d862c6`。本批没有修改 Production。
- **实时分支盘点：** GitHub 当前 46 refs。第二轮审计表中的 42 个 source/candidate refs 均仍存在；新增 2 个候选 refs：`experiment/avd-tv-single-guest-20261228` 与 `integration/avd-tv-ethernet-gates-20261228`；另 2 个控制 refs 为当前 Production 与 Integration。故当前为 44 个待最终处置候选 refs + 2 个控制 refs；不得继续把历史 44 total / 42 source 当作当前总数。
- **PR #19：** 仍 Draft / Open / Unmerged，head `test/stage0-cross-platform-faults-20261218` SHA `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；PR base SHA 仍为 `9b286cb34e9e65df253b777a6faf57a1d8f9aa7c`，比当前 Integration 落后一个 docs commit。当前 Integration↔PR head compare 为 1407 commits ahead / 1293 behind / 173 changed paths（compare status diverged）。173-path inventory继续复用，不重做。
- **U28 / atomic Recovery Snapshot：** `BC-06A–F COMPLETE`，历史精确验收 Integration code SHA `0eb79f960a584c5a3b7b9048c848d745f92f14e0`，Run #52087552403，14/14 success。当前 Blob：`NetworkSnapshotProvider.java` `cab86e13894346c4b101a06e2a18f7e0fe75b094`；`NetworkSnapshotProviderTest.java` `8106050430935669d9a3d6b050e071ee544ada3e`；`TrackingServiceNetworkSnapshotIntegrationTest.java` `2814057fc4ae9f6fcd5ceee6fcf511d38a5e3817`。当前测试明确覆盖 active Network/LinkProperties、VPN 不跨接口回填 IPv4、不完整快照不推进 generation/changedAt、较旧的 in-flight capture 不覆盖较新的完整 capture。Feature slice `ABSORBED_COMPLETE`，不再从 PR #19 重吸收。
- **U39 / observation provenance：** `BC-07A COMPLETE`；Integration code SHA `eeb63094012e0bf4e8fb95f27afee8e174bef574`，Run #4847 / ID `52212573867`，16/16 jobs success。当前测试 Blob `tests/test_u39_observation_order.py` `7b5b05d4da8920d115f996392680b70dc8b1367e`；195 lines，覆盖旧 observation 不覆盖新 endpoint、queued newer observation 使 challenge completion 失效、listener socket 绑定、boot identity fallback、LRU eviction 后 watermark 等。Feature slice `ABSORBED_COMPLETE`。
- **Python Recovery Worker lifecycle：** `BC-07B COMPLETE`；code SHA `d4dbaa02ea4887763650e30dbc04146fb5c01305`，Run #4855 / ID `52220156640`，18/18 jobs success。当前服务 Blob：`chat.py` `f6a24413f02fbd92f2745816e55d1c0c8df19061`、`rescue2.py` `4fef2af166cd7520b9efc3793aa3f17a18bf9568`、`server2.py` `9fddae896390833eb5613a45f63532fa029c731f`；三者均保留 start/stop worker 生命周期入口。Feature slice `ABSORBED_COMPLETE`。
- **Stage-0 three-service E2E / shutdown：** BC-08A tested SHA `c99073386871df699a4719b9c3d0ebe5dc0a5c46`，Run #4882 / ID `52235702555`；BC-08B 最终 squash code SHA `1428a856fbd61aeb020cb2d9e28a531867050a34`，Run #4901 / ID `52259983732`，22/22 jobs success。当前测试 Blob：`tests/test_bc08a_three_service_e2e.py` `83015ecbf46bb565aeba00d4acd8a7ec985ff247`；`tests/test_bc08b_service_shutdown.py` `072f75d312450b8d3753bb367edc96c698276ff5`。Feature slices `ABSORBED_COMPLETE`，但 HTTP straggler/non-socket stuck-handler 硬退出边界仍按 §1351 保留。
- **Android Path / ACK / Fragment / Listener 当前覆盖：** 当前 Integration 已有 `LanNetworkEventFilterTest` `04a80dae46d84757a4b7d5cde7c903a0ac9ea27c`（10,000 次稳定 callback burst 去重、VPN membership、STA replacement/late loss）；`LanPathGenerationRegistryTest` `a1dd12ac9760fd23ba9dcc27c3162aa59542b3ee`；`LanChatDispatchContextTest` `65d214e997add7141003013dcfb8deb956661151`；`LanChatAckIngressReceiptTest` `cc9973f06325a0ef8333b857a25ed2a238a131a3`；`LanChatFragmentReceiveCoordinatorTest` `03cd45db614af010e27a05b40e9e4853452dd7e1`；`LanChatListenerRuntimeTest` `011cd31ff5e5d8ca3b23a54eda67982e3ca967ee`；`LanChatTargetDatagramDispatcherTest` `2607178040b6691ef43ce18b571492befd755e6f`；`TrackingServiceLifecycleTest` `b581e0f9be6dacae2e66c30adf4e0c8c5ff95232`；`TrackingServicePrimaryListenerUdpLoopIntegrationTest` `01f15d77386a17557414dac9771ac3c3a363349b`；`TrackingServiceAuthenticatedAckUdpIntegrationTest` `aaa218f134cca250dd5073fbc641dbdf1930f2da`。这些现有测试覆盖真实 UDP fallback、route/lease/endpoint identity、ACK receipt、fragment stale-ingress、listener lease/generation、idle blocking 与 stop/retry seam。
- **PR #19 source test reconciliation — not fully closed:** source Blob `TrackingServiceCrossCallbackReconciliationTest.java` `c0a19db39b7b9537037df2c245476b340f5e032f`（760 lines / 16 test methods）在当前 Integration tree 中不存在。其部分行为已由 `LanNetworkEventFilterTest` 与 `TrackingServiceNetworkSnapshotIntegrationTest` 以新实现覆盖；不能把整份 source test 直接标为等价吸收。特别是 executor rejection recovery、rejected submission 期间事件合并、重复 rejection 的 bounded recovery/new event wake、service destroy cancel pending retry/debounce 等旧 coordinator assertions，目前没有找到同名/直接等价的当前测试。
- **潜在事件丢失风险（待定性，不宣称已证实 bug）：** 当前 `TrackingService.java` Blob `f7f91e0ec54fce8544209195f8c725f0d6608d89` 的 `executeCoalescedMaintenance()` 在 `maintenanceExecutor` 拒绝提交时把 state 置回 0，并仅记录“保留后续回调重试”；当前 `LanNetworkEventFilter.java` Blob `f132f0df2dea768a0aa42f71d107a78d5dd9319a` 会先更新 Network membership / LinkProperties snapshot，再决定是否触发 refresh。若首次 refresh 任务被拒绝，随后完全相同的回调可能被 filter 判为重复而不再提交任务。当前没有一条测试证明此交错必然恢复，也没有足够证据认定必然丢事件。列为 `PARTIAL / TARGETED_REGRESSION_REQUIRED`，后续只在 Integration 增加窄范围 fault-injection 测试并按真实 callback→filter→maintenanceExecutor seam 验证，不调用私有 helper 代替生产路径。
- **其余 source assertions：** source test 中“path change 保留 endpoint hints 但不授权当前 route”及“manual refresh 不消耗 primary listener retry budget”等断言仍需逐项映射到当前 `LanChatPathRegistryTest` / `TrackingServiceListenerLifecycleSeamTest` 的实际 assertions；当前暂列 `UNREVIEWED_ASSERTION_MAPPING`，不把文件缺失直接判为功能缺失或已吸收。
- **PR #19 当前分支处置：** `SELECTIVE_FEATURES_REMAIN`。U28、U39、Python Worker、BC-08 E2E/shutdown 不重吸收；剩余 Android callback/rejection 与 source-only test assertion 先完成精确映射。PR #19 保持 Draft/Open/Unmerged，不合并整个分支。
- **能耗/资源：** 本 checkpoint 只读，无代码成本、无 runtime 改动。当前回调驱动；`LanNetworkEventFilter` 的 tracked Network map 有 32 条上限；maintenance executor 单线程、队列上限 8；callback debounce 使用已有 Handler 延迟；无新 idle polling/scan/socket/listener/MulticastLock/WakeLock。未做 CPU/wakeup/battery 实测，不作近零能耗实测声明。
- **下一步单一动作：** 完成 `TrackingServiceCrossCallbackReconciliationTest` 16 个 source assertions 到当前 Integration tests 的逐项等价矩阵，优先复现/排除“filter 已记账但 maintenance submit 被拒绝”的 callback recovery 交错；只形成测试/证据差距，不在本次 BC-09 文档检查点内改 runtime。
- **边界：** 仅 Integration 文档；Production 未改，无 runtime/test/workflow 变更，无 PR merge/close、部署、APK 安装、服务重启、Armbian 或真机操作。Stage-0 仍 `IN_PROGRESS / NOT EXIT`。

## 1353. PR #19 Cross-Callback 16-test assertion mapping（2026-12-28）

- **Source test Blob:** `c0a19db39b7b9537037df2c245476b340f5e032f`，760 lines / 16 test methods。当前 Integration 不含该文件；按行为/断言映射，不按文件名判定吸收。

| # | Source test | Current Integration mapping | Disposition |
|---:|---|---|---|
| 1 | `snapshotImplementationMethodsRemainPrivateBehindPackageTestSeams` | Old coordinator seams were removed/replaced; current `refreshLanChatListenerPathPlan` and event-filter design use different boundaries. No direct method-visibility equivalent. | `SUPERSEDED / REMAP_REQUIRED` |
| 2 | `ipv6OnlyLinkPropertiesChangesDoNotChangeIpv4SocketFingerprint` | `LanNetworkEventFilterTest.ipv6OnlyLinkPropertiesChangesAreFilteredForIpv4LanPathReconciliation`. | `COVERED` |
| 3 | `defaultNetworkGenerationAndWifiMembershipShareOnePathSetCapture` | Default-route and Wi-Fi callback domains now enter one coordinator; rejection-recovery test proves both dirty flags/reasons merge into one dispatch. The test seam observes merged flags, but does not yet prove Chat and Transfer consumed one identical immutable Path Set generation. | `PARTIAL` |
| 4 | `vpnDefaultGenerationChangeWithoutWifiMembershipStillReconcilesOnce` | VPN snapshot isolation plus `vpnLinkPropertyChangesAreIgnoredUntilWifiLanMembershipReturns`; no exactly-once Path Set reconciliation assertion. | `PARTIAL` |
| 5 | `staApMembershipBurstIsDebouncedIntoOneLatestTopologyRead` | 10,000-event stable burst and STA replacement/late-loss are tested; actual latest topology enumeration count across STA+AP callbacks is not asserted. | `PARTIAL` |
| 6 | `eventsDuringReconcileRequestAtMostOneFollowupCapture` | callbacksDuringRefreshRequestOnlyOneFollowupCapture blocks the active refresh, injects STA/AP/LinkProperties/default-route events, and asserts exactly one coalesced follow-up capture. | `COVERED` |
| 7 | `unchangedDefaultGenerationDoesNotRequestPathSetReconciliation` | defaultRouteGenerationRequiresACompleteChangedSnapshotBeforePathRefresh proves unchanged generation returns false and incomplete snapshot does not advance the generation cursor; the production coordinator refreshes the Path Set only when this check requests it. | `COVERED` |
| 8 | `serviceDestroyCancelsPendingDebouncedPathReconcile` | cancelLanPathReconcile() cancels both debounce/retry futures; the direct destroy test covers cancellation of a pending rejection retry and dirty-state clearing. A separate pre-dispatch debounce-only cancellation assertion remains absent. | `PARTIAL` |
| 9 | `nonEmptyPathSetIsPublishedToChatAndTransferDiscoveryAsOneVersion` | Chat PathLifecycle + immutable listener plan publish under `LanDispatchGate`; Transfer refresh is sequenced under the same reconcile lock, but no current assertion proves Chat/TCP/discovery all consumed the same captured generation and retained all three on incomplete snapshot. | `PARTIAL` |
| 10 | `oneMaintenanceRejectionRetriesOnceAndThenCompletes` | duplicateWifiCallbackCannotLoseARejectedRefreshAfterFilterAdmission drives the real Wi-Fi callback/filter boundary: the duplicate is filtered, the initial submit is rejected, and one bounded retry still completes the Path Set refresh. | `COVERED` |
| 11 | `callbacksDuringRejectedSubmissionAreMergedIntoSingleRecoveryPass` | callbacksDuringRejectedSubmissionMergeIntoOneRecoveryCapture blocks submission, injects Wi-Fi and default-route events, rejects the initial submit, then verifies one recovery pass retains all reasons and both dirty flags. | `COVERED` |
| 12 | `repeatedMaintenanceRejectionStopsAtBudgetAndNewEventWakesDirtyState` | rejectionBudgetExhaustionPreservesDirtyStateUntilANewPlatformEvent verifies initial submit plus two retries, no self-retry after exhaustion, dirty-state retention, and wake-up through a new default Network callback. | `COVERED` |
| 13 | `serviceDestroyCancelsPendingMaintenanceRejectionRetry` | serviceDestroyCancelsPendingRejectionRetryAndClearsDirtyReasons verifies the scheduled retry is cancelled and pending reasons/retry state are cleared during Service destroy. | `COVERED` |
| 14 | `pathChangeRetainsPeerEndpointHintsButDoesNotAuthorizeCurrentPathRoute` | `LanChatPathRegistryTest` proves exact Path/Lease/generation authorization and no cross-path route borrowing; it does not prove retention of a separate peer endpoint hint across path change. | `PARTIAL / HINT_SEMANTICS_UNRESOLVED` |
| 15 | `manualRefreshOnUnchangedWifiPathPreservesPrimaryListenerRetryBudget` | Unchanged fingerprint returns without listener restart; listener seam tests cover same-generation/backoff preservation, but no explicit manual-refresh assertion. | `PARTIAL` |
| 16 | `incompleteSnapshotKeepsLastCompletePathGenerationAndRevision` | `LanPathLifecycleTest.invalidOrIncompletePlanCannotReplaceLastCompleteSnapshot` plus `TrackingServiceNetworkSnapshotIntegrationTest.incompleteCaptureDoesNotAdvanceGenerationOrChangedAt`. | `COVERED` |

- **映射结论（本批次后）：** 16 项中，8 项 `COVERED`、7 项 `PARTIAL`、1 项 `SUPERSEDED / REMAP_REQUIRED`。拒绝恢复、拒绝期间事件合并、有限重试/新事件唤醒、执行中单次 follow-up、Service destroy 取消均有当前 Integration 直接测试；剩余 partial 仍是独立未决断言，不是功能完成率。
- **已关闭风险：** Path Set 网络回调现经独立 LanPathReconcile coordinator；拒绝时恢复 dirty reasons/flags、最多两次一次性重试、耗尽后等待新平台事件、Service destroy 取消 future。该 callback/filter/rejection 交错已由真实 Service 测试覆盖。通用 executeCoalescedMaintenance 仍服务其他维护类别，本批次不声称为所有任务类型增加通用重试。
- **当前下一步：** 继续处理剩余 PARTIAL 行：default Network + Wi-Fi membership 是否发布同一 immutable Path Set generation、VPN/STA/AP 回调的 exactly-once/latest-topology 读、销毁时 pre-dispatch debounce cancellation、Chat/Transfer 同代消费、Peer endpoint hint retention、manual refresh 保留 Listener retry budget。不要重做已关闭的拒绝恢复测试，也不要整条合并 PR #19。
- **资源边界：** coordinator 复用现有 lanChatScheduler 与 maintenanceExecutor，采用100ms一次性 debounce、拒绝后最多两次250ms一次性重试；无新线程、周期轮询、扫描、Socket、Listener、MulticastLock或WakeLock。调度只由网络事件触发，空闲时不运行；未做CPU/wakeup/电量实测。

## 1354. P0 Primary parallel branch — feature-slice currentization（2026-12-28）

- **Branch:** `fix/p0-ts-net-01-primary-ingress-lease-20261203` HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`。相对当前 Integration `d753fa318f0a99da2cd9c3704063ca5d6347cb1e`：146 ahead / 1785 behind / 17 changed paths。GitHub 对该 exact branch HEAD 的 commit workflow-runs 查询为空；不得宣称 branch HEAD 已通过 CI。
- **既有关闭项不重开：** BC-03 的 P0 12 项静态 admission/lifecycle assertions 已 `CLOSED_WITH_EVIDENCE`（tested code SHA `aa1d2b99b02490f1f501d25dee9039e0f1a466ac`，Run #4714 / ID `52020021456`，11 个非 Build jobs success，Android Build 按路径跳过）。这只关闭 12 项静态契约，不代表 P0 分支所有独有运行时/多进程测试已吸收。
- **完全一致的当前文件：** `LanChatListenerPathAdmissionPolicy.java` Blob `9d2e65a9817f6c28c26ce770f9a5649935f40120`；`LanChatListenerPathAdmissionPolicyTest.java` Blob `5cab9221b3ce5485f062449a60c3a61b00feb4e2`；`LanTransferPathSet.java` Blob `b88d3cda5ec5e56e764070e887b395ad98879f15`；`LanTransferPathSetTest.java` Blob `a8b86388ca5fe6b1be71323eec56cc4ec009a331`。这些 feature slices `ABSORBED_COMPLETE`，不再复制。
- **旧 runtime 不吸收：** P0 source `TrackingService.java` Blob `42b94d5f778d8e567b11dfa28399823b935f502e`；当前 Integration Blob `f7f91e0ec54fce8544209195f8c725f0d6608d89`。当前实现已包含后续 Path Lifecycle、Dispatch Gate、Listener Lease 与 worker/lifecycle 改造；不 cherry-pick 旧整文件。`LanNetworkPathTest` 当前 Blob `eb922aa3a365c7f51ca4227a7d9d05c13f14e720` 也已取代源 Blob `7b65fb0be244ee2a24e9f0c9f400e6064448793c`。
- **Python 测试文件差异：** P0 source `tests/test_lan_p2p_core.py` Blob `ae7e6b32e6a2c74771200b59c9d4de0d1f522640`，317 test methods；当前 Integration Blob `47ad2c366a91fd84727fab0590f58e2474bd6147`，335 methods；307 同名、10 个 source-only、28 个 current-only。不能用文件行数/方法总数推断覆盖等价。

| Source-only test in P0 branch | Current Integration evidence | Disposition |
|---|---|---|
| `test_android_listener_multicast_lock_admission_and_release_are_lifecycle_serialized` | Current Python contract test `test_android_listener_multicast_lock_is_lease_gated_before_ready_and_owner_released`; Java lifecycle tests also enforce exact lease ownership/release. | `REPLACED_BY_STRONGER_LEASE_GATE` |
| `test_suspect_peer_endpoint_can_be_attempted_and_ack_is_endpoint_bound` | Current policy is intentionally stricter: `test_suspect_peer_endpoint_cannot_be_attempted_or_ack_bound`; suspect endpoints are not send-authorized. | `SUPERSEDED_BY_POLICY_CHANGE` |
| `test_fixed_target_payload_requires_a_current_path_scoped_verified_route` | Current `test_fixed_target_payload_requires_exact_route_binding_inside_path_gate`, plus Path/Lease registry and final sender tests. | `COVERED_BY_STRONGER_ROUTE_GATE` |
| `test_android_and_python_share_worst_case_recipient_preflight` | Current `test_android_and_python_share_peer_budget_while_ui_uses_cheap_body_admission`; shared protocol peer budget remains, UI admission is intentionally cheaper. | `REPLACED_BY_UPDATED_BUDGET_CONTRACT` |
| `test_already_running_primary_listener_does_not_schedule_recurring_wakeup` | Current `TrackingServiceListenerLifecycleSeamTest.retryIsNotScheduledWhilePrimaryListenerIsAlreadyActive` and listener runtime no-background-work assertions. | `COVERED` |
| `test_real_listener_retains_old_socket_until_backoff_finishes_then_rebinds` | `chat.py`, `rescue2.py`, and `server2.py` keep `UDP_LISTENER_SOCKET` published and open while the interruptible retry wait runs; it is cleared/closed in `finally` after the wait. Current behavior matches the old-socket-retention contract. | `CODE_PATH_MATCH / TEST_GAP` |
| `test_p0_1_real_dispatcher_endpoint_overwrite_race_all_services` | U39 observation-order tests cover stale observation/challenge invalidation; Android ACK/route tests and three-service E2E cover adjacent seams, but no direct all-service real-listener overwrite race equivalent was identified. | `PARTIAL / CROSS_SERVICE_RACE_GAP` |
| `test_p0_2_server2_health_reports_ready_during_real_listener_backoff` | Current `health_server()` reports ready while `UDP_LISTENING` remains true; `udp_listener()` clears that flag only in `finally` after the retry wait. The expected 200/ready during backoff is present in code, but lacks a direct current test. | `CODE_PATH_MATCH / TEST_GAP` |
| `test_p0_3_real_send_entries_use_old_socket_during_backoff` | Current chat/rescue2/server2 send paths read `UDP_LISTENER_SOCKET`; that pointer and socket remain live during the retry wait and are cleared/closed only afterward. Old-socket send during backoff remains current code behavior, but lacks direct current test. | `CODE_PATH_MATCH / TEST_GAP` |
| `test_p0_4_old_dispatcher_tasks_finish_persistence_after_listener_rebind` | Current `BoundedPacketDispatcher` validates the captured socket before handler entry; each service handler checks the listener guard once at entry. A task already inside the handler can continue durable persistence after rebind; its final ACK may fail through the closed old socket. This path is present but lacks a direct Python all-service rebind test. | `CODE_PATH_MATCH / TEST_GAP` |

- **12 项静态测试文件：** source `tests/test_ts_net_01_primary_listener_admission_contract.py` Blob `a2eb86dd14a804d4c10d04a8084828d1810f3b4d` 当前不存在；BC-03 已通过 `tests/test_primary_listener_path_admission_contract.py` Blob `e4aaca52e7c4f7195b0b6ddd76fb9bc92bdd0915` 和当前 Java tests 完成 12 项断言映射。该文件不再单独吸收。
- **P0 branch-level disposition：** `SELECTIVE_FEATURES_REMAIN`。12 项静态契约、Listener Admission Policy、Transfer Path Set 已关闭；P0-1/P0-2/P0-3/P0-4 的跨服务竞态/health/send/backoff 断言仍需逐项映射或明确标为被新架构取代。禁止 whole-branch merge。
- **后续最小审计：** 优先对 P0-1 endpoint overwrite race、P0-2 server2 health during UDP listener backoff、P0-3 send entry during backoff、P0-4 old dispatcher persistence after listener rebind 做当前实现与现有 tests 的行为矩阵。只有明确仍有缺口的项才拆独立测试批次；先不恢复旧 socket/backoff 语义。
- **能耗/资源：** 本节只读审计，无代码成本/运行时影响。当前 Python Recovery Worker 是事件/截止时间驱动，idle 无周期唤醒；Listener 使用阻塞接收；没有新增轮询、扫描、socket、listener、lock 或 WakeLock。未测 CPU/wakeup/battery。
- **边界：** 仅 Integration 文档；无 runtime/test/workflow 变更、无 PR merge、无 Production 修改、部署、安装、服务重启、Armbian 或真机操作。Stage-0 仍 `IN_PROGRESS / NOT EXIT`。

## 1355. P0-1..P0-4 real listener/backoff race semantics — current code inspection（2026-12-28）

- **P0-1 — endpoint overwrite race:** source test `test_p0_1_real_dispatcher_endpoint_overwrite_race_all_services` is a bug reproducer: it deliberately releases an older Message-lane task after a newer HELLO and asserts the older endpoint overwrites the newer endpoint. Current `BoundedPacketDispatcher.submit()` assigns monotonic receive-order sequences; `record_peer()` rejects stale `observation_sequence`; `complete_peer_challenge()` checks the newest candidate watermark. U39 tests directly prove stale sequence rejection (`test_late_old_observation_cannot_replace_newer_endpoint`, `test_queued_newer_observation_invalidates_before_database_commit`). **Runtime fix is already present; do not port the source test assertion verbatim.** Missing evidence is a real all-service dispatcher regression with the expected assertion inverted: newer HELLO endpoint remains authoritative after the old Message task resumes.
- **P0-2 — health during listener backoff:** current `server2.py` `health_server()` returns HTTP 200/`ready=true` when DB is healthy and `UDP_LISTENING` is true. `udp_listener()` retains `UDP_LISTENING=true` until its `finally`, which runs only after the interruptible 5s/10s retry wait. Therefore the source test's ready-during-backoff expectation matches current code. No current test holds the real UDP listener in backoff while querying `http://127.0.0.1:8081/health`.
- **P0-3 — send through old socket during backoff:** current `chat.py`, `rescue2.py`, and `server2.py` publish `UDP_LISTENER_SOCKET` before entering receive; after a receive failure they wait before the `finally` clears the global and closes the socket. Sender/recovery paths read that global and validate its file descriptor. Therefore the old socket remains usable during the retry wait. The source test's v2 and server2 legacy send-entry cases remain applicable; no current direct test verifies them.
- **P0-4 — accepted old dispatcher work after rebind:** current `DispatchedPacket` captures listener socket identity/fd; `BoundedPacketDispatcher` checks it before handler entry. Each service handler also checks the listener guard at entry. Once a handler has passed that guard and entered durable persistence, listener rebind does not cancel the in-flight persistence; ACK transmission through the old, now-closed socket may fail afterward. The source test's intended distinction (durable claim survives, stale ACK socket does not) matches current control flow, but no current Python all-service regression proves it.
- **P0 test status:** P0-1 runtime invariant is fixed by U39 but needs an inverted real-dispatcher regression; P0-2/P0-3/P0-4 current code paths match their expected contract but lack direct current tests. P0 branch remains `SELECTIVE_FEATURES_REMAIN` for test-only residuals, not for old runtime code.
- **Proposed next test-only batch (not started):** one isolated test file with four real-process cases: (1) P0-1 newer HELLO wins over delayed old Message task across chat/rescue2/server2; (2) server2 health stays ready during UDP retry wait; (3) v2 send entries use the still-open listener socket during backoff (plus server2 legacy entry); (4) already-admitted old dispatcher tasks finish durable persistence after rebind while ACK on the retired socket is not treated as delivered. Reuse the existing process harness where possible; do not copy old TrackingService or old expected P0-1 failure. Exact SHA CI must include Windows and Ubuntu and the complete Python suite.
- **Authorization/status:** this is design/evidence only. No tests/runtime/workflow changes have been made. The proposed test-only batch needs its own explicit scope authorization before implementation.
- **Energy/resource:** current error backoff uses interruptible `SERVICE_STOP_EVENT.wait(5/10)` only after listener failure; not idle polling. The old socket remains open only during this bounded error wait, then is closed. No new timer/socket/thread; no power measurements.

### §1355 BC-09 Pass B — P0-1..P0-4 targeted real-process regression

- **Disposition of the tested slice:** `CLOSED / INTEGRATION VERIFIED` for P0-1, P0-2, P0-3 and P0-4 behavior. Branch-level P0 disposition remains `SELECTIVE_FEATURES_REMAIN`; this is not whole-branch absorption.
- **Exact code SHA:** `72950235bda22dd49230ad65a57f70a90c1b2104`; test file `tests/test_p0_primary_ingress_e2e.py`; test-only, no runtime source change.
- **CI:** Run #4919 / ID `52272724102`, exact SHA, terminal success. 24 jobs: 23 success, 1 Android Build skipped by source-path filter, 0 failure. `validate-python` passed. Four tests passed on Windows (34.613s) and four on Ubuntu (32.187s).
- **P0-1:** newer HELLO remains authoritative over delayed old Message work across chat.py, rescue2.py and server2.py; the old source reproducer's expected overwrite was inverted.
- **P0-2:** server2 health remains ready during the bounded UDP listener retry wait.
- **P0-3:** v2 send paths and server2 legacy send entry retain access to the still-open listener socket during backoff.
- **P0-4:** work already admitted into the old dispatcher can complete durable persistence after listener rebind; an ACK attempted through the retired socket is not counted as delivered.
- **Remaining branch audit:** do not copy old `TrackingService.java`; do not merge the P0 branch wholesale. Continue mapping the other source-only test assertions and their replacements before changing branch-level disposition.
- **Resource/energy:** test-only. Runtime idle behavior, listener lifetime, timer/scan count and wake-lock behavior are unchanged by this batch. No power or wakeup measurements; no energy claim.
- **Authorization:** Integration test-only scope. Production, deployment, APK, service, Armbian and real-device state untouched. Stage-0 remains NOT EXIT.


### §1356 BC-09 Pass B — PR #19 Cross-Callback maintenance rejection recovery（2026-12-28）

- Disposition: maintenance rejection recovery, event merge during rejection, bounded retry/new-event wake-up, one follow-up while active, and Service destroy cancellation are CLOSED / INTEGRATION VERIFIED. PR #19 remains SELECTIVE_FEATURES_REMAIN; this is not whole-branch absorption.
- Implementation commits: ec6d913c76cc256f22ffa9a9094c79472bb1ca1c (runtime coordinator + service tests); e0747dc656aab6b80551bcf066997adc854d90c1 (one consolidated correction: restored the coalescing state still used by other maintenance categories, updated three source-contract tests and corrected Android test assertions). Exact tested SHA: e0747dc656aab6b80551bcf066997adc854d90c1.
- Changed paths / cost: 5 files, +582/-42. TrackingService.java +200/-25; new TrackingServiceCrossCallbackReconciliationTest.java +345; three Python source-contract tests +37/-17. Two code commits total; no per-file or per-failure commits.
- Coordinator: default Network and Wi-Fi callbacks share one Path Set coordinator. Dirty reasons/flags survive executor rejection; one 100ms debounce; initial submission plus at most two 250ms rejection retries; exhaustion preserves dirty state and stops self-retry until a new platform event; in-flight events request at most one follow-up; destroy cancels scheduled debounce/retry and clears state. Incomplete default snapshot does not advance lastPeerRouteGeneration.
- Direct Android tests: 7 tests cover real Wi-Fi callback/filter duplicate suppression plus retry; events merged during rejected submission; retry-budget exhaustion and real default callback wake-up; Service destroy cancellation; one follow-up during active refresh; default callback coordinator entry; complete/changed generation gating.
- CI: Build APK Run #4921 / ID 52276423715, exact SHA above, 24/24 Jobs success, 0 failed, 0 skipped. validate-python: 715 tests, 3 skipped, 0 failures. testDebugUnitTest, assembleDebug, and assembleRelease -PincludeDiagnostics=false all succeeded. P0 real-process matrix Windows/Ubuntu both passed; BC-08A, BC-06D, BC-08B, U39, Recovery Worker, three-node simulator and Android E4 process isolation passed. Dual-AVD direct UDP topology smoke passed.
- E4 Gate 1: Run #213 / ID 52276423700, 1/1 Job success. Production sender/receiver were independent Android processes and SQLite DBs. Natural discovery began with zero initial targets; authenticated chat.ack expanded target list and delivery was acked. Two 2700-character messages reached durable Inbox with bitmap=111111111, partialFragments=0. N6 receiver restart restored 8 fragment ACKs and completed the 2700-character message. N4 ACK after Listener Lease revoke was recorded while old socket/path were no longer current. AVD-N1 Wi-Fi loss/recovery and AVD-N2 NetworkCallback burst/listener boundedness both passed. Gate1 diagnostics artifact 18042313409; main-run dual-AVD diagnostics 18040898779; Android unit-test report 18041188766; APK artifact 18043086387.
- Energy/sensing: existing scheduler/executor reused; 100ms/250ms timers are one-shot and only triggered by real callback/queue-rejection events. No idle polling, recurring scan, additional listener/socket, multicast lock, or wake lock. Bounded retry wakeups only during queue rejection; no power/CPU/wakeup measurements, so no near-zero-energy claim.
- Remaining PR #19 gaps: exact same-generation Path Set consumption by Chat/Transfer, VPN generation + Wi-Fi membership exactly-once capture, STA/AP latest topology enumeration, pre-dispatch debounce-only destroy test, endpoint-hint retention, manual-refresh preservation of primary Listener retry budget.
- Current refs: Integration e0747dc656aab6b80551bcf066997adc854d90c1; PR #19 remains Draft/Open/Unmerged, source 4331df0185300fc3ccc3e00cb03c8de0e6f03a29, stale base 9b286cb34e9e65df253b777a6faf57a1d8f9aa7c, current compare 1407 ahead / 1320 behind / 173 paths, merge base 3f48995e857212dd42b94063f9e2e398511f8161.
- Authorization: Integration only. No Production runtime/docs change, PR merge, deployment, APK install, service restart, Armbian or physical-device operation. Stage-0/R2 remains IN_PROGRESS / NOT EXIT.


### §1357 Shared transport-neutral LAN Path Snapshot — Chat / File Transfer decoupling（2026-12-28）

- **Disposition:** CLOSED_WITH_EVIDENCE / INTEGRATION VERIFIED for the shared snapshot refactor. This is not Production promotion and does not close Stage-0.
- **Exact tested Integration HEAD:** `1cb0711927da647474861a0ae82a9ceb9067146f`, parent `fafa1be2f7f7125fb0e2d4c8e6a8479001e80d13`; one logical code commit, 20 changed paths.
- **Architecture:** one complete `LanPathReconcileSnapshot` capture and neutral `LanPathSet`; common `LanPathLifecycle` publication; independent Chat and Transfer projections. Chat no longer depends on `LanTransferPathSet`; Transfer's legacy path-set type delegates to the neutral set. Multi-Wi-Fi ambiguity preserves the complete Transfer set and never makes Chat guess a primary.
- **Feature switch:** OFF stops Transfer Pairing Control Host, initiators, Discovery and TCP listener resources before any Transfer-only capture. Shared topology sensing remains for Chat. ON consumes the same captured Path Set.
- **Validation:** Build APK Run #4927 / ID 52293637594, exact SHA above, 24/24 jobs success; Python 720 tests / 3 skipped / 0 failures; Android unit tests 739 / 0 skipped / 0 failures; E4 process/SQLite isolation 3 tests / 1 skipped / 0 failures. E4 Gate 1 Run #219 / ID 52293637535, 1/1 success.
- **Artifacts:** unit tests 18050715259; E4 process isolation 18050075551; APKs 18049472271; dual-AVD network diagnostics 18047774232; E4 Gate 1 diagnostics 18049826274.
- **E4 evidence:** independent AVD direct UDP echo; production long-message delivery + durable ACK; receiver process/SQLite isolation and restart recovery; AVD-N1 Wi-Fi loss/recovery; AVD-N2 callback-burst/listener boundedness. Phase timings: receiver startup 1.212 s; delivery + durable ACK 20.994 s; Wi-Fi recovery 5.509 s; callback-burst case 29.387 s.
- **Regression boundary:** existing Transfer Discovery/Pairing/TCP/listener/session component tests all pass. No new dual-AVD full File Transfer payload flow was run; a dedicated Discovery → Pairing → TCP → fragment/ACK/restart E4 case remains follow-up.
- **Energy/sensing:** one shared topology capture per reconciliation; no new polling, recurring timer, scan, thread, socket, listener, multicast lock or wake lock. Transfer OFF releases Transfer-owned resources without extra Transfer-only capture. No idle CPU/wakeup/battery measurements; no near-zero-energy claim.
- **Authorization:** Integration only. No Production code/docs, PR merge, deployment, APK installation, service restart, Armbian or physical-device operation. Stage-0 remains IN_PROGRESS / NOT EXIT.

### §1358 Dual-AVD File Transfer E2E Gate 2 + Chat/Transfer independence（2026-12-28）

- **Disposition:** CLOSED_WITH_EVIDENCE / INTEGRATION VERIFIED for the tested dual-AVD File Transfer payload/restart gate. This does not close Stage-0 or authorize Production promotion.
- **Exact tested Integration SHA:** `e9e795d134568829be139c51507e6a580f44068b`.
- **Code chain:** Gate 2 harness `bb5bc256733a7cb38093562c24ffb7b276e378a5`; worker diagnostic `c6c31c4768739698de2c0c33038736cbdfada027`; shared Path Lifecycle publication before Chat projection and Worker failure diagnostic `e751a2c5e11c4a0ae4dd401ad5df61679466ac01`; Gate 2 role context correction `5f74b6229e6d4b6d766e5d16685a92fa586571f2`; transient retry-state assertion correction `e9e795d134568829be139c51507e6a580f44068b`. These are corrective commits within one logical Gate 2 batch, not per-file commits.
- **Architecture:** `reconcileLanPathSnapshot()` publishes complete neutral `LanPathLifecycle` before Chat projection. Chat projection is best-effort and cannot veto Transfer refresh. Both consumers project independently from the shared immutable Path Set. Neither E4 role configures a Chat session before File Transfer completes.
- **Gate 2 result:** 4 MiB payload, 256 × 16 KiB chunks, SHA-256 `59f41f46fe52079f24edc303087a25634c91bee7491b53d99695c39c4d934696`. Receiver persisted 8 chunks, process PID 6516 was killed, new PID 6662 restored durable partial state and completed all 256 chunks; hash verified. Production `LanTransferSenderWorker.run()` exercised. Gate 2 duration 31.001 s.
- **Feature OFF:** before counts TCP=1, Pairing=1, Discovery=1. After OFF the test asserted feature=false, all Transfer resource maps (TCP/Pairing/Discovery/initiators) empty, listeners stopped/terminated and Path Owner tokens inactive. Chat was configured after OFF and message delivery succeeded.
- **CI:** Build APK Run #4933 / ID 52309899825, 24/24 jobs success; Python 722 tests / 3 skipped; Android unit tests 739 / 0 skipped. E4 Gate 1 + Gate 2 Run #224 / ID 52309899928, 1/1 success; sender/receiver Gate 2 instrumentation each 1/1 pass. A separate Android E4 process/SQLite CI job had 2 pass / 1 skipped due emulator-startup gate; recorded as a caveat, not a Gate 2 failure.
- **Artifacts:** Gate 1 + Gate 2 diagnostics 18056861711; Android unit report 18054479639; E4 process isolation report 18056411375; Debug + Slim Release APKs 18057135686; Build dual-AVD network diagnostics 18057535693.
- **Boundary:** E4 drives production Worker `run()`, TCP payload, fragments, durable partial recovery and resource shutdown; it does not claim full UI/foreground `LanTransferSenderService` enqueue/queue orchestration. No OEM/physical STA+AP, multi-Wi-Fi, VPN, hotspot or radio evidence.
- **Sensing/energy:** no new production polling, recurring timer, scan, thread, socket, listener, multicast lock or wake lock. Worker diagnostic is passive; test status polling is instrumentation-only. No CPU/wakeup/battery measurements; no near-zero-energy claim.
- **Next:** perform the agreed lightweight code-cost review of `LanPathReconcileSnapshot`, `LanPathSet`, `LanPathValidator`, `LanTransferPathSet` compatibility adapter, `TrackingService` forwarding/state and test fixture reuse. No further runtime refactor before that review.
- **Authorization:** Integration only; no Production runtime/docs, PR merge, deployment, APK install, service restart, Armbian or physical-device operation. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.

### §1359 Shared Path Snapshot code-cost review（2026-12-28）

- **Disposition:** READ-ONLY REVIEW COMPLETE / NO CODE CHANGE. Reviewed exact tested code SHA `e9e795d134568829be139c51507e6a580f44068b`.
- **LOC:** shared snapshot batch +954/-358 (net +596); Gate 2 follow-up +1164/-42 (net +1122); combined +2118/-400 (net +1718). Production source net +298; test/harness/workflow net +1420. Sharing did not reduce source LOC.
- **Class roles:** Snapshot = one raw topology observation; PathSet = deterministic immutable path collection; Validator = path-object invariants. No reason to merge/delete these classes now. Broadcast calculation is duplicated in Snapshot, Validator, TrackingService and `LanTransferIpv4Subnet`.
- **Adapter:** `LanTransferPathSet` remains used by `LanTransferSenderService.currentLanNetworkPaths()`; do not remove yet. `LanTransferPathSelector` serves single-source socket binding, not full PathSet construction.
- **Remaining gap:** SenderService still enumerates Networks/LinkProperties/local candidates itself and its Worker NetworkProvider can call that enumeration multiple times in one attempt. Its private `selectWifiNetwork()` has no call site within the file; check test/reflection references before deleting. Snapshot capture requires API 23+, so minSdk 21/22 compatibility must remain.
- **Decision:** no immediate runtime cleanup. Next possible separately authorized batch: migrate SenderService to one neutral snapshot per worker network-attempt boundary, preserve API 21/22 fallback, then reassess adapter removal and centralize broadcast calculation if semantics match. Detailed review: `repair-reviews/DEVICE_FINDER_SHARED_PATH_SNAPSHOT_COST_REVIEW_20261228.md`.
- **Energy:** no runtime change. SenderService repeated captures are per transfer attempt, not idle polling; no CPU/wakeup/battery measurements. No near-zero-energy claim. Stage-0 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.

### §1360 SenderService shared Network Snapshot reuse（2026-12-28）

- **Status:** IMPLEMENTATION + ALL APPLICABLE CI/E4 GATES COMPLETE / INTEGRATION ONLY. Final tested SHA a2d37e0e7f96250ea624b26b5e3a5e4ebc793693.
- **Implementation:** common Android snapshot adapter now supports API21+. API21/22 does not call getActiveNetwork(); only a unique Wi-Fi Network is selected, multiple Wi-Fi remains ambiguous. SenderService removed its own ConnectivityManager and local-interface enumeration and obtains one neutral snapshot. Worker uses one immutable NetworkSnapshot per Offer/TCP-session attempt; path and socket Network binding derive from the same observation.
- **Gate2 contract:** E4 Worker provider throws if old currentLanNetworkPaths/currentLanNetworkPath/currentWifiNetwork accessors are used. Gate2 passed, including authenticated discovery/pairing, TCP 256-chunk transfer, durable partial restart, SHA-256 completion, Transfer OFF resource release and Chat-after-OFF.
- **CI:** Build APK Run #52319211280 24/24 success; Python 722 tests / 3 skipped; Android 747 / 0 skipped; E4 direct dual-AVD UDP and independent process/SQLite jobs passed. Gate2 Run #52316268721 1/1 success.
- **Cost:** 10 files +281/-109 (net +172); production source +82/-94 (net -12); tests/Harness/contracts net +184. Runtime implementation is one commit; four test-only follow-ups were driven by CI findings.
- **Adapter:** SenderService's LanTransferPathSet.select() call is gone. Keep LanTransferPathSet and its 12-test compatibility suite until a full production-reference audit and test migration to neutral LanPathSet are complete. LanTransferPathSelector remains for TrackingService single-source socket binding.
- **AVD/3AVD:** Keep E4 and Gate2 reusable. The multi-path snapshot contract is protected. No 3-AVD execution is claimed; current host workflow still launches two fixed serials. Future Observer role and serial-role orchestration are separately scoped, consistent with the AVD platform plan.
- **Energy/boundaries:** no new recurring work/resources; no CPU/wakeup/battery measurement. Gate2 does not cover full foreground SenderService queue/retry orchestration. Stage-0 remains IN_PROGRESS / NOT EXIT; WS-ARCH paused.


### §1361 Dual-AVD Gate 2 foreground SenderService queue E2E（2026-12-29）

- **Disposition:** GATE 1 + GATE 2 CLOSED / INTEGRATION VERIFIED at exact code SHA `21bdb8000a408b23d07fe4e1f9547377efcf2585`. The earlier §1358/§1360 boundary that Gate 2 only drove Worker.run() is superseded by this follow-on; those entries remain historical records of the earlier test level.
- **CI:** Build APK Run #4943 / ID `52372796170`: 24/24 Jobs success; Python 722 tests / 3 skipped; Android unit tests 747 / 0 skipped; Debug + Slim Release APKs built. Gate 1+2 Run #230 / ID `52372796484`: 1/1 Job success. E4 process/SQLite job 2 passed / 1 skipped; direct dual-AVD UDP topology smoke passed.
- **Production path now exercised:** independent discovery and authenticated pairing; production TCP listener; production `LanTransferSenderService` foreground enqueue; persisted one-item queue; duplicate simultaneous job rejected; foreground state while active; 64 MiB payload using 256 × 256 KiB production chunks; terminal sender ledger; queue clear and foreground Service stop.
- **Receiver durability:** 8 chunks committed before process death; receiver PID `6416` → `6557`; new process/service epoch reopened the durable transfer and completed 256 chunks. Source SHA-256 `601fc533f64b11042a9ae821c272064871306a99496652afb5758c8979d8834d`; receiver final published-file hash comparison passed.
- **Feature OFF / independence:** sender and receiver each released Transfer-owned TCP/Pairing/Discovery/initiator resources. Chat was configured after OFF and completed final ACK/inbox commit, proving Chat does not require File Transfer to remain enabled.
- **Gate 1 retained:** direct UDP topology; production Chat durable delivery; receiver restart/fragment recovery; Wi-Fi loss/recovery; callback-burst/listener boundedness all passed. Gate 2 phase 45.677 s; sender instrumentation 43.843 s; receiver instrumentation 44.853 s.
- **Artifacts:** Gate diagnostics `18081234434`; Android unit report `18082573214`; E4 process report `18082716643`; APKs `18083960028`; topology diagnostics `18083106543`.
- **Code cost:** from `a2d37e0e7f96250ea624b26b5e3a5e4ebc793693` to tested SHA: 5 test/harness/workflow files, +207/-134 (net +73); production source delta 0. No production runtime behavior changed.
- **Harness corrections:** role-local credential refresh prevents default-process Service contention; fixture uses production 256 KiB default rather than the Worker-only 16 KiB test size; stale 4 MiB receiver assertion corrected to 64 MiB. Earlier failed runs are retained as diagnostic evidence; final Run #230 is the authoritative terminal pass.
- **AVD/3-AVD:** keep the enhanced E4 workflow, role-specific instrumentation, diagnostics and cleanup. Current host orchestration still targets two fixed AVD serials. Observer/third-role and role-to-serial mapping are future work; 3-AVD is not run or claimed ready. Preserve the modular, reusable AVD acceptance platform.
- **Energy / limits:** no production recurring work/resources added; no CPU/wakeup/battery measurements. Full foreground enqueue/queue lifecycle is now covered, but UI file-picker interaction and injected production retry/failure scheduling are not claimed. OEM/radio behavior remains unverified. Stage-0 remains IN_PROGRESS / NOT EXIT; WS-ARCH paused. Integration only; no Production/deployment/device side effects.
- **Detailed report:** `docs/repair-reviews/DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md`.


### §1362 AVD 三角色编排 Stage A–C 验证与 Stage D 协议审计（2026-12-29）

- **Disposition:** Stage A/B/C 已在 Integration 验证；Stage D 只读协议审计完成，三 Peer 生产协议 E2E 尚未实现。不得将三 Guest lifecycle pass 写成三 Peer isolation pass。
- **Current tested Integration SHA:** `053519a0d4f2fe47d01cc2835e3ca4e8f6b9dd79`。本批没有 Production runtime 变更。
- **Stage A:** 角色计划/校验器代码 `48e13d05f2a6a310caf714341161393f057b5524`；Build APK Run #52378180699，24/24 Jobs success。
- **Stage B:** 现有双 AVD workflow 的 Sender/Receiver AVD、serial、port、诊断和 cleanup 通过角色映射解析；默认两角色分配保持不变。最终 Build APK Run #52411027322，24/24 Jobs success；E4 Gate 1+2 Run #52411027319，1/1 success。
- **Stage C:** lifecycle code chain `433b4117ed2d09c23fda42f7fd25784c8b653d77` → `08c39ad76938f54178a6e296a164c66110fa6789` → `96c3c6282d8d1f022b1e172c0d70b37ef1d7dc12`。E4 three-role lifecycle Run #52408056737，1/1 success；artifact `18095854525`。角色配置场景名为 `three_role_lifecycle`；`three_peer_isolation` 保持未开放。
- **Stage C observed identities:** Observer `e44124abdc4f34b6 / 10.0.2.16`; Receiver `4e7acc230f3cbd1b / 10.0.2.17`; Sender `1c296b49c357724b / 10.0.2.18`. 三个 Android ID 和 wlan0 IPv4 均唯一；所有 Guest 均 boot-ready，诊断已上传，cleanup 均 stopped。报告明确 `protocol_assertions=NOT_RUN`。
- **Network caveat for Stage D:** Sender/Receiver active default network 为 Wi-Fi；Observer 的 active default Network 101 对应 Wi-Fi/wlan0；同时 Cellular Network 100 对应 eth0，且在 connectivity 列表中先于 Wi-Fi 出现。Stage D 必须按 Active default Network ID 匹配 NetworkAgentInfo，并显式绑定 Wi-Fi Network，验证 wlan0 源地址。三台 Guest 的 eth0 都显示 `10.0.2.15`，不可作为 peer 地址。ip-link 诊断因 emulator Permission denied 不完整；interface/route/connectivity/Wi-Fi 信息仍已保留。
- **Dual-AVD final E4:** Run #52411027319 在 SHA `053519a0...` 成功。Gate 0 direct Guest UDP topology 3.547 s；Gate 1 production Chat delivery + durable ACK 21.055 s；N1 Wi-Fi loss/recovery 5.664 s；N2 callback burst 29.426 s；Gate 2 production foreground SenderService queue + 64 MiB TCP / 256 × 256 KiB chunks / receiver restart after 8 durable chunks / final SHA-256 34.966 s；cleanup 3.017 s。Sender/Receiver instrumentation 均 1/1 pass。
- **Build CI:** Run #52411027322，24/24 Jobs success；Python 738 tests / 3 skipped；Android E4 process/SQLite 2 passed / 1 skipped（其中 long-message instrumentation case 因其独立启动门禁跳过）；Debug 与 Slim Release APK build 成功；直接双 AVD UDP topology smoke 1/1 pass。
- **Non-reproduced failure retained:** Earlier E4 Run #52408055818 at SHA `96c3c628...` failed at Gate 2: SenderService no longer running at timeout and Receiver did not observe Offer. Gate 0/1 had passed. Subsequent diagnostics added E4/Application Context parity and log-tail capture; a read-only correction ensures diagnostics never generate a device ID or open the transfer DB. Final read-only run #52411027319 passed. The parity values matched (device ID, feature flag, credentials, candidates and DB path). Root cause of the one failed run remains UNKNOWN / NOT ESTABLISHED; do not erase it or claim a proven code fix.
- **Stage D protocol audit:** production `LanChatPathRegistry` is Peer×Path; `LanChatStore` Outbox target identity is `(message_id, peer_id)`; ACK receipt identity includes peer/endpoint/socket/listener generation/lease; existing tests cover multi-peer route update and per-target fragment ACK isolation. The E4 harness remains single-peer (`sessionPeerAddress`, `e4PeerId`, `Collections.singletonMap`, targetCount=1), and no distinct Observer Debug service exists. Next D1 is Debug-only Observer process identity + multi-peer harness; D2 three-Guest runner + explicit Wi-Fi topology; D3 production ACK/route isolation assertions.
- **Cost/energy:** AVD role-plan/lifecycle platform about +794/-11 lines (net +783) in host tools/config/tests/workflow; Gate2 diagnostics +140/-13 lines in Debug/test harness only (net +127). No production runtime source changes. Three AVDs use 1 vCPU/1 GiB each; boot/readiness was sequential, peak host CPU/RAM not measured. No app idle polling/scans/timers/listeners/sockets/locks added; no near-zero-energy claim.
- **Authorization:** Integration only. No Production branch change, merge/promotion, deployment, APK installation, real-device operation, service restart, Armbian or physical-device action. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused. Detailed design/evidence: `repair-reviews/DEVICE_FINDER_AVD_THREE_ROLE_ORCHESTRATION_DESIGN_20261229.md` §12–§13.


### §1363 D1a Observer Debug 进程与 SQLite 隔离（2026-12-29）

- **Disposition:** D1a VERIFIED / D1b NOT STARTED. Observer 是第三个 Debug-only TrackingService 角色；尚无三 Peer 生产 UDP/ACK E2E 结论。
- **Code:** `8430fd9be5a354c0e9621dfbfe9bba2e40a112d1` adds `E4ObserverProcessService`, Manifest process `:e4_observer`, role identity `e4_observer`, peer identity `e4_sender`, and database prefix `e4_observer_`. Probe replies include role/device/peer/sender metadata.
- **Isolation assertions:** `E4IndependentProcessIsolationTest.servicesRunInDifferentProcessesWithIndependentSqliteLedgers` now binds Sender, Receiver and Observer; asserts three distinct PIDs, device IDs, peer IDs, SQLite file paths and Service Epochs; writes one marker per role and proves the other two ledgers cannot read it.
- **Initial failure retained:** Build APK Run #52412826530 had 23/24 Jobs success. The three-role process/SQLite test passed. The unrelated direct UDP smoke receiver timed out waiting for the one-shot `E4-AVD-UDP-DONE` control datagram after Sender had completed the Echo assertion. Sender/Receiver wlan0 addressing and the primary Echo response were correct; this was the receiver test's teardown condition.
- **Correction:** `af59c995a727ad5dc27eac9cc250faee7170e03f` removes the extra DONE control packet. Receiver exits after sending Echo; Sender verifies payload, source IP and source listener port. No production source changed.
- **Final CI:** Build APK Run #52413999352 at SHA `af59c995...`, 24/24 Jobs success, no failures/skips; direct UDP smoke Sender 1/1 and Receiver 1/1. E4 Gate 1+2 Run #52413999298, 1/1 success. Android TV dual-Guest UDP Gate Run #52412826492, 1/1 success.
- **Artifacts:** direct dual-AVD network diagnostics `18100760125`; three-role process/SQLite report `18098864626`.
- **Cost:** Observer/process-isolation change +87/-21; UDP smoke correction +3/-7; combined +90/-28 (net +62), all Debug/test only. No production runtime polling, scan, timer, listener, socket or lock was added. The Observer process is only started by the explicit test binding.
- **Next:** D1b generalizes `E4CrossProcessSessionHarness` from one `e4PeerId/sessionPeerAddress` to a peer map with per-target route/ACK/fragment status. Do not start D2/D3 until D1b code and applicable CI are terminal green.
- **Authorization:** Integration only. No Production change/promotion/deployment, APK install, physical-device operation, service restart or Armbian action. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused. Detailed evidence: `repair-reviews/DEVICE_FINDER_AVD_THREE_ROLE_ORCHESTRATION_DESIGN_20261229.md` §13.6.



### §1364 U02/U37、U09 与 U27 Integration 修复批次归档（2027-01-01）

- **当前 Integration 基线：** `integration/device-finder-mainline`；本次 U27 最终 CI 验证 HEAD `ad612b650c5a3c8782a05e3d1c9f3f31173246c2`。本节记录 Integration 代码与 CI 证据，不代表 Production 同步或现场验收。
- **R1-PY（U02 + U37）：** commit `cf7ffe7eb63417552ce7af8d3ad0c3d2b268fc8b`。U02 修复显式目标 IP 无 Peer 映射时错误扩大为 LAN broadcast；U37 将初次发送 display_name 持久化进 Outbox，短消息/长消息重试沿用原名称，并兼容旧 DB。U39 经复核不需生产代码修复：`DispatchedPacket` 是带 `observation_sequence` 属性的 dict 子类，Dispatcher 入队前赋值，`record_peer()` 会比较序号。Python 760 passed / 3 skipped；Run #5003 / ID `53067445386`：21 jobs success，1 skipped，0 failures。R1-PY 已在 Integration 代码/CI 层关闭。
- **U09 bounded log upload：** commit `5f1067bddb9e8253b61a97a4eda793ce88970e2f`。现有 HTTP request body 上限为 32 MiB；新增上传日志解压输出上限 32 MiB，gzip 过量返回 413，损坏/截断 gzip 返回 400，不再静默回退写入压缩原文；新增 6 项 decoder/helper 测试。最终 Run #5005 / ID `53068523455`：24 jobs complete，23 success、1 workflow-condition skipped、0 failures；Python 766 passed / 3 skipped；双 AVD API30 UDP、Android process/SQLite、Windows/Ubuntu 相关门禁通过。标准 APK build job 因 workflow 条件跳过；E4 job 自行构建 Debug APK 并验证。新测试是 decoder/helper 行为测试，不等同完整 HTTP endpoint 集成测试。
- **U27 pairing replay-slot exhaustion：** 核心 commit `e8dc05aef6d201884fbd96013a0eff49b50ba7c7`；CI 测试修正 commits `d8154ff9fffd29bcdb78995844647d7d43ffb72e`、`75f3a20f7e5289fc599eec99f5c6a733dbd3d329`、`ad612b650c5a3c8782a05e3d1c9f3f31173246c2`。新 pairing REQUEST 和已存在 pending session 的 control message 保持 ReplayGuard；未知 session 的恢复控制消息不再占用 256 个 replay slots，随后仍由既有 durable credential/receipt HMAC 验证恢复 COMMIT。回归测试注入 300 个不同无效 unknown-session COMMIT 后，合法新握手仍可准入；既有测试继续验证合法 recovery COMMIT 与认证重试的幂等行为。
- **U27 最终 CI：** Build APK Run ID `53073059173`（[GitHub Actions](https://github.com/shua00/rebackmyphone3/actions/runs/53073059173)）24/24 jobs complete，0 failures；Android unit tests 766 tests / 0 failures / 0 errors / 0 skipped；Debug APK 与 Slim Release APK 成功；双 AVD API30 direct UDP topology smoke、Android process/SQLite isolation、Windows BC-08A three-service process E2E 通过。
- **U27 代码成本：** 相对 U27 起始父提交 `5f1067bd`，合并实现及测试修正约 4 个文件变更，+88/-12（net +76）；其中生产源码 +41/-5，测试 +47/-7。没有新增后台轮询、周期定时器、扫描或常驻网络资源。
- **剩余边界：** U27 只关闭未知 session 消息预占 ReplayGuard 容量这一 DoS 风险；active-session 消息仍先过 ReplayGuard，不能宣称所有 pairing control-plane 认证顺序问题均已解决。此前独立 E4 Gate 2 file-transfer run 的失败仍是独立未结项；双 AVD direct UDP topology smoke 不等于 E4 生产文件传输 Gate 2 关闭。无 CPU/wakeup/battery 实测，不作 near-zero-energy 声明；无 OEM/真机验收结论。
- **Production 隔离：** 本批 U02/U37、U09、U27 runtime/test 变更仅在 Integration；Production 分支 runtime、tests、workflow、build/schema 未同步或修改，未合并 PR、未部署、未安装 APK、未重启服务或操作设备。
- **后续：** 保留 E4 Gate 2 独立问题边界；后续回到真实设备问题台账/审计问题复核时，逐项绑定当前 Integration SHA 与对应证据，不以 CI/AVD 代替现场验收。



### §1365 E4 Peer 观察序号竞争修复与 Gate 1+2 关闭（2027-01-01）

- **Integration 基线与提交：** `integration/device-finder-mainline`；实现提交 `2731ab7a8148a6210105d1ac0035b17131417557`。本节仅登记 Integration 实施与验证，不代表 Production 同步或发布。
- **缺陷机制：** `LanChatStore.upsertPeer()` 原先只要数据库的 `previousObservationSequence > challengeBaselineSequence` 就拒绝 ACK 写入，没有区分观察是否仍指向相同 Peer/IP/port/network_scope。挑战发出后，同一 Peer 的正常 HELLO 可先推进观察序号；随后到达、且自身序号更新的 nonce-bound ACK 因该条件被误拒绝，产生 `peer_store/write_failed`，阻止有效路由完成持久化/Registry admission。
- **最小修复：** upsert 查询当前 endpoint_ip、endpoint_port、network_scope；只有同 Peer 的当前观察仍指向完全相同端点和网络范围时，允许较新的有效 ACK 越过挑战基线竞争；仍要求 ACK observation sequence 严格大于数据库当前值。若 IP、port 或 network_scope 已变化，旧挑战 ACK 仍被拒绝。未放宽身份、nonce、Ingress Path/Generation 或 Registry Admission 校验。
- **确定性回归测试：** `LanChatStoreCachedRouteTest` 新增 2 项：① challenge baseline=100 后，同一路由 HELLO seq=101、ACK seq=102 可成功持久化并完成 Registry admission；②观察已迁移到另一 IP 后，旧 IP 的 ACK 被拒绝且不能成为可用路由。两项均在最终 Robolectric 单元测试报告中通过。
- **实现成本：** 相对父提交 `77ea2c3b`，2 个文件：`LanChatStore.java` +13/-2；`LanChatStoreCachedRouteTest.java` +48/-0；合计 +61/-2（净 +59）。没有新增后台轮询、周期定时器、扫描、Listener、Socket 或常驻网络资源。
- **Build APK CI：** Run #5010 / ID `53075956915`（[GitHub Actions](https://github.com/shua00/rebackmyphone3/actions/runs/53075956915)）24/24 jobs success、0 failures；Android unit tests 768 tests、0 failures、0 errors、0 skipped；Debug APK 与 Slim Release APK 构建、标签和上传均成功。新加的两个 `LanChatStoreCachedRouteTest` 用例均通过。
- **E4 Gate 1+2：** Run #270 / ID `53075956896`（[GitHub Actions](https://github.com/shua00/rebackmyphone3/actions/runs/53075956896)）1/1 job success。G0 direct UDP、G1 production long-message delivery/durable ACK、N1 Wi-Fi loss/recovery、N2 NetworkCallback burst、G2 production file transfer 全部 passed。
- **Gate 2 证据：** 两台独立 API30 AVD；独立发现与认证配对；64 MiB / 256 chunks；接收端在收到部分 chunks 后重启，恢复并完成全部传输；最终 SHA-256 verified；Sender 队列清空、服务停止和资源释放；Transfer OFF 后 Chat 再次成功收发。G2 E2E phase 约 39.166 秒。诊断 artifact `18375708771`（`e4-dual-avd-production-transport-diagnostics`）。
- **关闭边界：** E4 Gate 2 现在在当前 Integration SHA 上达到双 AVD API30 自动化验收关闭；不等于 OEM/真实设备、热点/STA+AP/VPN/漫游或 Release 现场验收。此前失败日志包含 peer_store write_failed；本批精确覆盖同路由观察序号竞争，但不声称排除了所有可能的测试进程身份/环境因素。无 CPU/wakeup/battery 实测，不作 near-zero-energy 声明。
- **Production 隔离：** Production branch 仍为 `fd4947c0aa58127ff1e4ce8cd8bd55b33cd6438b`；runtime/tests/workflow/build/schema 未同步或修改；无 PR merge、部署、APK 安装、服务重启或真机操作。
- **后续：** 归档后可回到 U01–U39/真实设备问题台账，优先核查剩余真实设备和网络切换场景；不要把本次 AVD 通过扩大解释为 OEM 全场景通过。



### §1366 R4：U13 严格 JSON、U14 深度上限与 U01 ART 协议验证（2027-01-01）

- **Integration 基线：** `integration/device-finder-mainline`；R4 实现提交 `4b6563e18d40f10ff5202ba1e7f2934225e940f7`；测试运行器兼容性修正提交 `d54d81ce1613fea65887b31d5efc94e0bf0f3716`。本节登记 Integration 实施和验证，不表示 Production 已同步。
- **U13 Python：** JSON 解码启用重复对象键拒绝（`object_pairs_hook`）及 NaN/Infinity 常量拒绝（`parse_constant`）；标准库解析拒绝宽松语法和尾随内容。
- **U13 Android：** 在构造 `JSONObject` 前执行严格 JSON preflight，检查 JSON 语法、重复键、字符串转义、合法空白及尾随内容；拒绝单引号、未加引号键、注释、重复键、NaN/Infinity 等非标准输入。
- **U14：** Python 与 Android 均在对象构造/递归处理前执行深度约束；根对象深度计为 1，最大允许深度 16，超过上限拒绝。
- **U01 ART：** 扩展既有 Android ART 协议向量测试，覆盖重复键（含转义后同名键）、宽松 JSON、尾随垃圾、NaN、深度边界，以及拒绝非法输入后继续处理有效数据。API 30 与 API 35 ART vectors 对应 workflow run `53078407365` 均通过；既有正常向量和 HMAC wire bytes 保持回归覆盖。
- **Python 验证：** R4 首次 Build APK Run #5015 / `53078407253` 中，Python job 因环境未安装 pytest 而失败；测试随后改用 Python 标准库 `unittest`，提交 `d54d81ce`。Build APK Run #5016 / `53079607137` 的 attempt 2 全部完成，23 jobs success、1 conditional skip、0 failures；`validate-python` 通过。
- **首次 CI 偶发失败记录：** Run #5016 attempt 1 的 Windows P0 primary-ingress P0-3 子测试读取到空诊断 JSON 文件并 JSONDecodeError；只重跑失败 job 后通过。Run #5016 attempt 2（job set 最新 attempt）Windows P0 primary-ingress job success，整个 workflow conclusion success。记录为既有 P0 测试诊断文件时序/稳定性观察，不归因于 R4 strict-JSON 生产实现，也不抹去首次失败。
- **Android 自动化：** Run #5016 attempt 2 中 Android E4 dual-AVD direct UDP topology smoke、Debug process/SQLite isolation 均 success；独立 ART API30/API35 workflow success。R4 实现提交对应的 E4 Gate 1+2 双 AVD API30 Run #272 / `53078407377` success。注意 Run #5016 的 build job 因无 Android 源码变化而 skipped；不能将该次 skipped 误报为新 APK 构建。
- **代码成本：** R4 实现提交涉及 4 个文件：`lan_p2p_core.py`、`LanP2pProtocol.java`、`U01ArtProtocolVectorTest.java`、`test_u13_u14_strict_json.py`；此前执行记录约 +332/-1（以实现提交为统计边界）。随后 `d54d81ce` 仅调整 Python 测试文件为标准库 unittest，额外 +38/-34。两部分不可混为同一净增量。
- **能耗/架构边界：** 未增加轮询、周期定时器、后台线程、全局扫描、Listener、Socket 或常驻网络资源。该项是代码结构审查结论，不是 CPU/wakeup/battery 实测；不据此声称已实测 near-zero energy。
- **关闭边界：** U13/U14 代码实现、Python 验证及 API30/API35 ART 协议向量验证通过；Integration R4 可按本批约定关闭。自动化结果不等于 OEM/真实设备、热点/STA+AP、VPN、漫游或功耗验收。Run #5016 首次 P0-3 失败与重跑通过均保留。
- **Production 隔离：** Production 分支 runtime、tests、workflow、build/schema 未修改或同步；未合并 PR、部署、安装 APK、重启服务或操作设备。
- **后续：** 回到 U01–U39 审计/真实设备问题台账，明确区分已修复、仅自动化验证、仍需真机验证的项目；P0 Windows 诊断 JSON 偶发空文件作为独立测试稳定性观察保留，不在 R4 范围内扩大修复。


### §1367 R5：U07 关闭等待边界、U16 存储错误语义、U35 SQLite 热路径初始化（2027-01-01）

- **状态：** R5 已在 Integration 完成约定范围实现与 CI 验证；R1–R5 完成，R6（U18、U31）仍待执行。本节是 Integration 实施证据，不代表 Production 吸收或现场验收。
- **基线与最终 SHA：** R5 起始基线为 `ce826535c7ad56394eac2cfa0875ca848d745390`；最终 Integration HEAD 为 `757a6c64d44c5cbb7309648c601c50350f9b2b55`。同一分支连续 3 个提交：实现 `5b772bc6929d5fe4ea2b89dd99ec4122b211c782`、测试断言兼容修正 `8997b6072149daf3fa4045aa6227388ff19b4eac`、正则转义修正 `757a6c64d44c5cbb7309648c601c50350f9b2b55`。
- **U07：** Chat 与 Rescue2 shutdown 的 worker stop、dispatcher close 和 listener join 使用共享 monotonic deadline，并向各阶段传递剩余时间，避免各阶段分别消耗完整 timeout。未改造 server2 生命周期。HTTP server shutdown/close 原有阻塞语义未纳入严格总时限保证，因此不能宣称整个进程关闭绝对受该 deadline 限制。
- **U16：** `record_peer()` 将输入/业务拒绝与存储故障分开；正常无效/过期观察仍返回 `False`，数据库异常改为抛出 `LanP2PStorageError`，不再伪装成普通 peer rejection。既有调用方错误处理及测试同步调整。
- **U35：** `ensure_outbox_retry_schema()` 增加线程安全 schema 初始化缓存，以绝对路径和文件身份（device/inode）识别数据库；初始化失败不缓存，文件替换会失效并重做初始化；`:memory:` 与 URI 数据库不缓存。复用 peer-route schema readiness 的路径状态时，数据库文件替换会使对应路径缓存失效。
- **测试覆盖：** 新增 `tests/test_r5_u07_u16_u35.py` 覆盖 schema cache hit、文件替换失效、失败后重试、memory DB 不缓存、shutdown deadline 递减/归零和非法 timeout 默认值；同步更新 `record_peer()` 存储异常断言。最终 Python job 执行 776 tests，全部通过。
- **最终 CI：** Build APK workflow Run ID `53083827963`（[GitHub Actions](https://github.com/shua00/rebackmyphone3/actions/runs/53083827963)）24/24 jobs 完成，23 success、1 conditional skipped、0 failures；skipped 为无 Android 源码变化时的 build job。Python 776 tests 通过；Windows/Ubuntu lifecycle 与 process checks、双 AVD direct UDP topology smoke、Android Debug process/SQLite isolation 均通过。该次 build job skipped，不宣称本次重新生成 APK。
- **失败透明记录：** Run #5017 的 Python job 首次因旧静态断言要求单独导入行而失败；Run #5018 的修正断言又因 raw regex 转义多一层而失败。最终在 `757a6c64` 修正为正常的 `[^\n]*\b...` 正则后，Run `53083827963` 全部通过。两次失败均为测试断言表达问题，不是 R5 生产逻辑测试失败；失败记录保留，不以最终通过覆盖历史。
- **代码成本：** 相对 R5 起始基线 `ce826535` 到最终 SHA `757a6c64`，5 个文件：`chat.py` +8/-8；`lan_p2p_core.py` +57/-6；`rescue2.py` +9/-9；`tests/test_lan_p2p_core.py` +5/-5；`tests/test_r5_u07_u16_u35.py` +80/-0。合计 +159/-28，净增 +131；生产源码 +74/-23（净 +51），测试 +85/-5（净 +80）。
- **能耗/复杂度边界：** 未新增后台轮询、周期定时器、全局扫描、网络 Listener/Socket 或常驻 worker；schema cache 仅在初始化调用时同步命中，不构成后台活动。无 CPU/wakeup/battery 实测，不作 near-zero-energy 实测声明。
- **验收边界：** R5 的代码与 CI/双 AVD 自动化范围关闭；不等于 OEM 真机、热点/STA+AP、VPN、漫游或功耗验收。U07 的严格总时限不覆盖 HTTP server 原生 shutdown/close 阻塞段。
- **Production 隔离：** Production 分支 runtime、tests、workflow、build/schema 未修改或同步；无 PR merge、部署、APK 安装、服务重启或设备操作。
- **下一步：** 按原计划进入 R6（U18 + U31），先核对两项问题的原始审计定义和当前代码证据，再决定一次合并实现范围；不得跳过 U18/U31 或另起临时批次。


### §1368 R6：U18 message_id 控制字符校验、U31 日志多出口净化（2027-01-01）

- **状态：** R6 已在 Integration 完成约定范围实现与自动化验证；原定 R1–R6 六批全部完成。本节记录代码与自动化证据，不代表 Production 吸收或真实设备验收。
- **基线与最终 SHA：** R6 基线为 `fe2c2d873395cb20b6888e556dca8643451ef4d3`；最终 Integration HEAD `55bdebf2f782966d41df78bb6694c67f40465b4b`。主要实现提交 `136f7dbd8b71803086cc2d814788cdd236255f40`；补充 Python 全量 C0/C1 测试提交 `dee0a4ab3411dab93ed69698525e9f60e585ffe3`；修正日志行尾测试断言提交 `55bdebf2f782966d41df78bb6694c67f40465b4b`。中间空树提交不含文件变更，不计入代码成本。
- **U18：** Android `LanP2pProtocol` 与 Python `lan_p2p_core.py` 增加统一 message_id 校验，拒绝空值、非法 Unicode scalar/UTF-8 及 C0、DEL、C1 控制字符；覆盖 `chat.message`、`chat.ack`、`chat.fragment`、`chat.fragment.ack`。保留原有 fragment 128-byte 上限，不额外引入全局 message_id 长度限制；合法 Unicode 仍接受。
- **U31：** `FileLogger` 新增控制字符净化，CR/LF 保持既有可读转义，其余 ISO control 转为可见 `\\uXXXX`。INFO/WARN/ERROR 在进入内存快照、持久化队列和 Logcat 前净化 tag/message；DEBUG Logcat 入口同步净化；文件编码层保留防御性净化。避免仅文件 sink 安全而内存/Logcat 仍可被控制字符污染。
- **测试覆盖：** Android 协议 admission tests 覆盖四类消息包的 C0/C1 拒绝与合法 Unicode；FileLogger tests 覆盖控制字符转义、内存快照及文件输出；Python `tests/test_r6_u18_u31.py` 覆盖全部 65 个 C0/C1 控制码对四类消息包的拒绝及合法 Unicode。最终 Python 验证 Run `53086493571` 中 779 tests 全部通过。
- **最终 CI / Android：** Integration push Run `53086493571` 24/24 jobs success、0 failures；包含 Python 779 tests、Windows/Ubuntu service/process/lifecycle checks、U39 receive-order checks、Android E4 dual-AVD direct UDP smoke、Android Debug process/SQLite isolation。Build job 在该次运行实际执行：`testDebugUnitTest`、`assembleDebug`、Slim Release `assembleRelease` 均成功，Debug 与 Slim Release APK artifact 已上传。E4 Gate 1+2 双 AVD Run `53084879407` success；ART API30/API35 Run `53084879427` success。E4/ART workflow 在主要实现 SHA `136f7dbd` 上运行；随后仅有 Python 测试补充及 FileLogger 测试断言修正，生产源码未再变化。
- **失败透明记录：** 初次 R6 Build Run `53084879409` 的 Android unit tests 有两项 FileLoggerTest 失败：一项为 `encodeLineRecord` 行尾换行断言写错，已在 `55bdebf2` 修正；另一项为 pending queue 内存上限测试在首次运行失败，但最终完整 `testDebugUnitTest` 与 Debug/Release 构建在 Run `53086493571` 全部成功，未再复现。该次单独失败未定位出确定根因，保留为测试稳定性观察，不宣称已证明其根因。首次运行的 Gradle cache restore 400 为缓存告警，非构建失败根因。
- **代码成本：** 从 R6 基线 `fe2c2d873395cb20b6888e556dca8643451ef4d3` 到最终 SHA，6 个文件合计 +202/-7，净增 +195；生产源码（Java/Python）+60/-7，净增 +53；测试 +142/-0。没有新增线程、定时器、轮询、全局扫描、Listener 或 Socket。
- **能耗/复杂度边界：** 本批仅输入校验与日志字符串净化，不引入后台活动；这是静态代码结构结论，不是 CPU/wakeup/battery 实测，不作 near-zero-energy 实测声明。
- **验收边界：** R6 的代码与 CI/ART/双 AVD 自动化范围关闭；不代表 OEM 真机、热点/STA+AP、VPN、漫游、后台功耗或 Production release 验收。
- **Production 隔离：** Production runtime、tests、workflow、build/schema 未修改或同步；无 PR merge、部署、APK 安装、服务重启或设备操作。
- **下一步：** R1–R6 修复批次关闭。后续回到 U01–U39 审计/实测问题台账，区分代码已修复、自动化已验证及仍需真实设备验证；不自动开启 R7。


### §1369 真实设备 PC Rescue2 群聊接收回归调查（2027-01-01）

- **状态：** READ-ONLY INVESTIGATION COMPLETE / FIELD ISSUE OPEN / NO FIX AUTHORIZED OR STARTED。此项是现场问题调查，不属于 U01–U39，不改变原审计闭合台账。
- **Issue links：** Production 权威台账 `PHONE-ISSUE-0002` / `REAL-001`；测试逃逸审查 `TEST-ESCAPE-PHONE-ISSUE-0002`。
- **双端基线：** Android V2520 `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`（标签时间 2026-12-29 08:42 UTC+8，与 Build APK #4953 Job 时间吻合，尚非 APK 字节级 SHA 证明）；PC 最后启动源码按现场事实及时间映射到 `9ac4fc65f6a7f54d3684d85f7c7c97e58aaaa3fd`；调查时最新 Integration HEAD `22a4d80e35a045e675930876329c2305911e2b37`。PC 启动后与本问题相关的 `rescue2.py`、`lan_p2p_network_paths.py`、LAN-P2P requirements Blob 未变化。
- **现场事实：** 历史 12/12、12/15、12/16、12/25 PC 日志在真实 LAN IP `192.168.1.178` 上均有 chat.message/chat.fragment 接收与持久化；1/1 最新 Integration PC 日志收到 27 个 `peer.hello`，出现 54 个 `peer_hello_ack_send_failed`，无 chat.fragment/chat.message 处理事件；两次启动均 `subnet_broadcasts=` 空、`beacon_sent=0`。
- **Integration 运行时回归：** 12/26–27 的 ingress Path 元数据及 Path-bound ACK 改造后，PC 收到 HELLO 但 ACK 因 `ingress_path=None` 在发送前抛 `PathMetadataUnavailable`。这是高置信回归关联；psutil 缺失、接口枚举、ifIndex、IP_PKTINFO 哪一项导致 Path None 尚未证实。LAN-P2P requirements 含 psutil，但 Rescue2 admin requirements 不含，组件 ZIP 不打包第三方依赖，部署契约缺口已确认。
- **跨端因果：** Android V2520 对固定收件人只允许当前有效 Peer×Path RouteBinding 进入 payload dispatch；数据库 endpoint 仅是 challenge 候选。PC ACK 无法完成 Route admission 可解释 Android 未发送 chat.fragment，但缺同一 challenge nonce 的逐事件关联，整体标记 LIKELY。不得放宽身份或 Path 安全校验来换取无条件发送。
- **第二问题：** PC Peer ID 与目录下 `chat_dedup.sqlite3`绑定；现场出现旧/新 Peer ID 和 8 次 `DIRECTED_PEER_MISMATCH`。身份 mismatch 已确认；不同目录未沿用同一 DB 是合理解释，仍需现场 DB 文件证据。
- **测试逃逸：** 现有 Windows Packet Info/Path 测试主要覆盖 loopback/构造 Path，未覆盖真实 LAN + 多虚拟接口 + wildcard listener + 完整 HELLO/ACK/群聊链。列为独立测试覆盖缺口，需 known-bad red proof 和修复 green proof。
- **Production 对照：** 当前 Production HEAD `aebdf74b02385f5a4c425c6039a76658a61dfccc` 的 PC 旧路径仍使用普通 `recvfrom/sendto` 并保留有限广播兜底；本次 Path-bound 运行时回归不应误报为 Production 分支已有同一代码缺陷。Production runtime 保持冻结，历史成功日志只作为对照证据，不等于当前 Production 新一轮现场验收。
- **报告：** `docs/repair-reviews/REAL_DEVICE_PC_RESCUE2_GROUP_CHAT_REGRESSION_20270101.md`（Integration 专题报告，包含证据分层、代码链、成本、四项验收与红/绿门禁）。
- **后续基线规则：** 任何修复必须从实施时最新 `integration/device-finder-mainline` HEAD 开始；先刷新 HEAD 和源文件差异，不从 V2520 SHA、PC 旧现场 SHA 或 Production 分支分叉。当前仅完成文档归档，不改代码、不触发 CI、不创建分支。


## 1370. 2027-01-01 真机全量日志分析（只读阶段 A）

- **状态：** IN PROGRESS — FULL FIELD-LOG INVENTORY / READ-ONLY。
- **主报告：** `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`。
- **范围：** PC Rescue2、ZTE A2023BH、Redmi Note 8、Redmi 4X 全部本轮日志；不再局限于群聊。日志 Blob SHA、构建版本、源码基线、事件计数、问题候选和未决事项均在主报告。
- **分析源码基线：** Integration 分析开始时 HEAD `251e35b8ea7615bffa2ea5e3fbfbfa6d4db7a72a`；首次文档归档提交 `1b77cf633d77ff1e82688e10d4126eed2ea84cde` 仅改文档、未改运行时代码。每次续接前重读当前最新 HEAD；PC 用户确认运行当前 Integration 最新版但日志无 Git SHA；Android ZTE/Note8 V2520 为 `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`；Redmi 4X 是较旧 `20261217-0125-V2520` / API25；Production HEAD `815e646ed6a6fa73601e24daaa037cc265a458ca`，运行时代码保持冻结。
- **首轮独立候选：** PC ingress Path/HELLO ACK；PC 与 ZTE Peer ID 漂移及固定收件人 Outbox；Redmi Note 8 持续无定位；PC 首次日志上传地址误选；HTTP 200 返回 HTML；周期唤醒成本；自愈/Route admission 诊断语义。置信度与限制以主报告为准。
- **重要纠正：** PC 实际 HELLO ACK 发送失败为 27 次，不是此前 54 次（27 条 traceback 标题被重复计数）。Android 端另有 14 次对 PC 新身份的 Route verified，跨端 nonce/runtime 关联仍未解决。
- **禁止事项：** 当前只读分析和文档记录；不修改代码、不触发 CI/AVD、不创建分支/PR、不要求用户 PC 现场操作；不把现场问题转为 U 编号；不放宽身份或 Path 安全边界。
- **下一步：** 继续完成跨端 nonce/runtime 关联、身份漂移与 Outbox 影响、Note8 定位根因、上报/上传响应、资源唤醒成本和 4X 对照分析；全量分析完成后再冻结最终台账并提出修复批次。


## 1371. 2027-01-01 真机全量日志分析补充：历史身份时间线与跨进程线索

- **新增证据：** Redmi 4X 的 8 份历史日志显示多个 ZTE Peer ID（`_1dce`、`_929b`、`_a631`），历史 Note 8 ID `_3225)，PC/Rescue2 ID `e863...` 与 `4cd4...`；当前 1/1 设备日志另见 ZTE `_a631`、Note 8 `_9bbf`、PC `843e...`。同型号不等于同一物理设备，必须结合 endpoint 和时间线判断。
- **跨进程线索：** Note 8 在 13:33/13:34/13:37 从 `192.168.1.178:8889` 验证 PC 新 ID，但所提供 PC runtime log 在 13:09–13:40 无对应入站 HELLO，第二个有记录的 PC 进程 13:38:39 才启动。高度提示另有未记录的 Rescue2 listener/process 或日志覆盖不全；尚不能识别响应进程。
- **资源补充：** Redmi 4X 旧构建日志约 157 小时内记录 590 次 15m keepalive Alarm、328 次 JobScheduler fallback wake、250 次 report-related Alarm；这些不是去重后的 CPU wake-lock 次数。4X 未见 FATAL/ANR/OOM/SecurityException/SQLiteException 标记。
- **分析主报告已追加 Addendum B。** 下一步优先完成 Peer ID 物理映射不确定性、PC runtime/process 相关性、旧 Outbox target 影响和资源触发去重；仍处于只读分析阶段。


## 1372. Android Peer ID 漂移的 CI Debug 签名根因证据

- **新证据：** 下载并检查了 Build APK #4552（commit `a5dda417`）和 #4953（V2520，commit `547cf256`）的实际 diagnostic Debug APK 证书。SHA-256 指纹不同：#4552 为 `F8:C8:47:FE:...`，#4953 为 `24:26:8F:08:...`。
- **源码证据：** 当前 `.github/workflows/build.yml` 使用 `assembleDebug`；`app/build.gradle` 没有显式 signingConfig，workflow 也没有固定 Debug keystore。Release artifact 是 unsigned。
- **机制证据：** Android 官方文档说明 API26+ 的 ANDROID_ID 按 app-signing key/user/device 作用域；签名密钥变化可使 ANDROID_ID 变化。应用 Peer ID 使用 Android ID 后四位，并存入 SharedPreferences。
- **当前判断：** CI Debug 签名密钥跨构建变化，是 ZTE API30 / Note8 API35 Peer ID 漂移的高置信度解释；但每个历史 ID 与具体 APK run 的一一映射仍待证。Redmi 4X API25 身份稳定与 Android pre-26 ID 语义相容。
- **影响：** 新签名 APK 通常不能原地覆盖旧签名 APK；卸载重装后偏好文件丢失，新 ANDROID_ID 生成新 Peer ID；旧 Peer/Outbox target 不自动迁移。
- **禁止事项：** 仅登记根因证据，不修改签名配置、keystore、build workflow、Android 代码或 Outbox 身份校验；待全量分析完成并获明确授权后再讨论修复。


### 1372 补充：签名证书可复核哈希

- Build #4552 diagnostic APK SHA-256：`13265a7ef5292c1a5f31c2c915e28e78bee9deee07c9daf9cf1948ce8b76a5ed`；证书 SHA-256：`F8:C8:47:FE:...`。
- Build #4953 diagnostic APK SHA-256：`b0ad723300d5b93550218cbdea2512fa86b0880c696a5315daa331e74821975c`；证书 SHA-256：`24:26:8F:08:...`。
- 签名配置源码 Blob：`.github/workflows/build.yml` = `91f466df4c5ee6f779cf342584222379ef200309`；`app/build.gradle` = `9647a6812c03707626669cc463cea15ab35eae0f`。


## 1373. 真机网络场景覆盖与 Note 8 定位 Provider 分析补充

- ZTE 日志有 22 次 Path Generation advance，明确出现 Wi-Fi `192.168.1.223` → Mobile `10.8.172.26` → Wi-Fi `192.168.1.137`；Note 8 有 17 次 Generation advance 和 Wi-Fi→OFFLINE→Wi-Fi；Redmi 4X 有 25 次 Generation advance、多个 Wi-Fi 子网及 OFFLINE 窗口。
- 三台 Android 日志均无明确 hotspot/SoftAP、STA+AP 或 VPN 状态标记；不同 Wi-Fi 子网不能仅凭 IP 推断为热点或路由器。PC v2rayN 是 PC 侧背景，不代表 Android VPN 场景已测。
- Note 8 定位：API35、coarse、GPS enabled、FUSED provider present、NETWORK provider disabled；当前 fresh-location 等待约 3 秒。3 秒超时 + Provider/ROM/后台节流是待验证根因，不能仅凭 provider present 宣称可取得 fix。
- 本轮网络覆盖范围和定位结论已写入主报告 Addendum D；全量分析继续保持只读。


## 1374. PC Path 失败计数与跨端关联可观测性缺口

- PC 日志汇总计数 `udp_packet_info_unavailable=0`、`udp_path_metadata_unavailable=0`，但同一日志有 27 次实际 `PathMetadataUnavailable` HELLO ACK 发送异常。不能把两个零计数当作 Path 元数据正常；最终 Path 解析/发送门的异常没有被当前计数覆盖，或异常分支未更新计数。
- PC 接收/ACK 失败日志未记录 challenge nonce；Android 日志未记录响应 PC 的 `runtime_instance_id`、PID、可执行文件路径。无法把 Route verified 事件逐条归属到某个 PC 进程。
- 后续可观测性要求（未实施）：双端记录 packet type、challenge nonce、源/目的 endpoint、本地 Path fingerprint、ifIndex、runtime_instance_id、PID、Peer ID；分别标记 Packet Info 缺失、Path 枚举空、ifIndex 未映射、destination mismatch、send syscall failure。
- 仍处于只读分析阶段，不修改日志代码。


## 1375. 当前轮功耗/温度日志复核

- 1/1 ZTE 与 Note 8 日志没有出现“高耗电 / 系统安全服务高功耗”、thermal warning、CPU、Doze 或 WakeLock 诊断事件。
- 稀疏温度样本：ZTE 充电时 36.0°C、拔电后 33.2°C；Note 8 起始 32.0°C、后续 27.2°C。每台仅两个样本，不是连续温度监测。
- 旧 ZTE #4029 的 “system security service high power use” 本轮没有复现；保留为历史轮次现象，不记作本轮已复现问题。
- 电量/温度样本不能归因 App 耗电；周期唤醒成本仍需受控测量。


### 1372 补充：历史构建源码交叉验证

- Build #4552 commit `a5dda417` 是 Build #4953 commit `547cf256` 的祖先（compare ahead_by=686）。
- #4552 时的 `.github/workflows/build.yml` Blob `a10a5ec345236dca39f13d004e305897f9906738` 使用 `assembleDebug`；`app/build.gradle` Blob `aa609d080b1fc09fc025d0f7c38af4a57369258b` 无显式 signing config。
- #4953 时的 `.github/workflows/build.yml` Blob `91f466df4c5ee6f779cf342584222379ef200309` 使用 `assembleDebug`；`app/build.gradle` Blob `24f4bb19e4ad49683ee55569d3a579f316862843` 无显式 signing config。
- 两次同一 Integration lineage 的构建均依赖默认 Debug signing，但实际 APK 证书不同；进一步支持 CI Debug keystore 不稳定，而非源码中主动切换 signing config。


### 1372 补充：包名一致性

- Build #4552 与 #4953 的 `app/build.gradle` 均为 `applicationId=com.example.devicefinder`、`versionCode=1`、`versionName=1.0`，没有 diagnostic 专用 applicationIdSuffix。它们是同一 Android package 的不同 Debug 签名 APK；签名不同时不能原地升级，通常需要卸载旧包，SharedPreferences 中的 `saved_device_id` 随之清除。


## 1376. Windows UDP 多进程共享端口风险（继承行为）

- Integration `rescue2.py` 在 bind `0.0.0.0:8889` 前设置 `SO_REUSEADDR=1`，没有设置 `SO_EXCLUSIVEADDRUSE`；Production 旧版 `rescue2.py` 也有相同设置，属于继承行为，不是 Integration 新引入的回归。
- Microsoft 文档说明 Windows 的 `SO_REUSEADDR` 允许另一 socket 绑定已使用端口，多个 socket 成功绑定后收包行为不确定；`SO_EXCLUSIVEADDRUSE` 可阻止其他 socket 强占同一地址端口。
- 用户确认 PC 试过多个目录/版本；旧 Production `recvfrom/sendto` 进程若与 Integration 共用 8889，可能收到部分 HELLO 并成功 ACK，而 Integration 进程对收到的其他包因 Path None 失败。这与 Android 端在 PC 日志空档仍验证 .178:8889 的现象吻合。
- 当前只能确认源码风险与现场时间线相容，不能证明现场确有两个同时运行的进程或具体分包方式。无 PC 可用，不要求现场复现；只读调查继续。
- 参考：Microsoft Learn `Using SO_REUSEADDR and SO_EXCLUSIVEADDRUSE`、`SO_EXCLUSIVEADDRUSE socket option`。


## 1377. 真机全量分析继续：Note 8 定位排除、PC 上传 URL 源码链、HTTP 响应与唤醒机制

- **用户范围决定：** Redmi Note 8 定位问题长期存在且与系统有关，本轮暂不分析；F-LOC-01 保留原始证据但从本轮修复候选/待办移除。Note 8 的其他问题仍在范围内。
- **PC 上传 URL：** `rescue2.py:get_local_ip()` 通过 UDP connect 公网目标取得默认路由出口地址；`main()` 启动时只计算一次并传给菜单，`pull_logs_multi()` 将其写入 Android 临时上传 URL。源码链确认算法未按 Android 所在 LAN Path 选址。现场 172.18.0.1 上传超时已确认；第二次启动改为 192.168.1.178 后没有后续成功上传证据。
- **HTTP 200/HTML：** Note 8 12/29 11:33:54 与 11:50:02 两次返回以 `<!DOCTYPE` 开头的 HTML。当前 sendReport 在 HTTP 200 后先标记 success，再解析 JSON；解析失败不重排 report。服务器/代理来源及 body 是否入库未知。离线补发反馈不可读则单独保留 command_feedback，不应与 HTML 响应混为一谈。
- **PC 接收端观测缺口：** LogReceiver 收到上传后只更新内存计数并打印；标准 HTTP access log 被关闭，runtime log 不记录逐请求结果，无法据现有 PC log 证明或否定上传请求到达。
- **周期唤醒执行关系：** 15m AlarmManager、15m JobScheduler、report Alarm 与进程内 Runnable 并存；reportInFlight/2秒防撞和 selfHeal in-flight 合并部分工作，但各调度源仍可能产生独立系统唤醒。report worker 最多持有 60 秒 PARTIAL_WAKE_LOCK，WifiLock 依配置获取并在 finally 释放。现场触发次数不是精确耗电数据。
- **基线：** 本轮补充分析读取 Integration HEAD `f62fba56bd56ae883371b133beda10ae3f1e0b22`；源码读取文件 Blob：`TrackingService.java cb17b026`、`KeepAliveJobService.java 8564efea`、`rescue2.py 1842091d`。本次仅追加分析文档，未改代码/测试/workflow。


## 1378. Redmi 4X 八份日志深扫、Socket closed 归因与 JobScheduler 计数纠正

- 4X ZIP 的 8 份 runtime logs 共 14,640 行，采集完整（未截断、flush complete、8/8 文件纳入）；diagnostic history 为 0。
- 4X 进程在 12/29 20:35 更换 PID/processSession，随后 20:36:27 出现 BOOT_COMPLETED；符合设备重启边界，不是 crash 证据。8 份 runtime log 未捕获 FATAL EXCEPTION、ANR、OOM、SecurityException 或 SQLiteException。
- 25 条 `UDP 监听异常: Socket closed` 全部与 `UNAVAILABLE_NO_PATH`、`all-lan-paths-retired`、Wi-Fi lost 和 Listener generation retire 相邻；是网络路径退休时的预期 socket close，不是 25 次监听崩溃。旧 2026-12-17 build 将其记为 ERROR；当前 Integration 的 SocketException 分支已识别 intentional stop，只把意外关闭记作 failure。
- 4X 资源计数重新按原始日志 triplet 复核：15 分钟 keep-alive Alarm 590；JobScheduler periodic wake **245**（此前 328 计数作废）；report Alarm 250。仍不可直接视为唯一 CPU wake 数。
- 4X 有 278 次成功上报、35 次 REPORT timeout、1 次 Connection reset；超时与 offline/path loss 并存。
- 4X 八份日志中没有 LAN_TRANSFER/文件传输事件，不能作为文件传输验收样本。
- 4X 观察到 PC IDs `rescue2-e863...`（.178:8889）和 `rescue2-4cd4...`（.13/.14:8889），及多个 ZTE Peer ID suffix；身份与物理设备映射仍未知。
- 4X 仍是 API25、2026-12-17 旧构建，只作历史对照。全量日志分析仍只读。


## 1379. 跨设备 Peer ID 时间线与 PC responder 关联补充

- Note 8 最早在 2026-12-29 09:39:48 看到 ZTE 旧 ID `ZTE_A2023BH_929b`；到 2027-01-01 13:37:40 仍有对旧 endpoint `192.168.1.223:8888` 的 challenge timeout。Note 8 在 12/31 07:07:12 已看到新 ID `ZTE_A2023BH_a631`，并持续到 1/1 13:36:54 在 `.137` endpoint 成功接收/验证。
- ZTE 自身 12/30 日志从启动起就报告 `device_id=ZTE_A2023BH_a631`、build `20261229-0842-V2520`、IP `.223`；16:03:31 验证 PC 旧 ID `rescue2-e863...`。因此旧 ZTE ID 在其他设备的 Peer/收件人状态中继续残留，造成固定旧目标与新 ID 并存。
- PC 端 ZTE 在 12/30 验证 `rescue2-e863...` 于 `.178:8889`；1/1 从同一 endpoint 收到新 ID `rescue2-843e...`，对旧 expectedPeer 的 ACK 因 `DIRECTED_PEER_MISMATCH` 被拒。PC 日志 13:05:33 与 13:38:39 有两个 runtime_instance_id 不同的启动记录，但 13:09–13:40 无入站 HELLO；Android 在 13:11–13:37 已看到新 PC ID。无法把响应进程归属到某个 runtime。
- 结论：PC 与 ZTE 的身份漂移均有现场证据；签名证书变化/不同 SQLite 目录是高置信度机制解释，但具体安装事件、数据库路径及进程归属仍未知。不能将 Windows SO_REUSEADDR 风险直接写成“现场已证实多进程同时 bind”。
- 4X 历史日志也观察到 `rescue2-e863...` 在 `.178:8889` 和 `rescue2-4cd4...` 在 `.13/.14:8889`；仅证明多个身份/endpoint 曾出现，不证明同一物理 PC 或并发进程。
- 后续必须保留 Peer ID/Path 严格验证；任何旧收件人迁移都要区分同设备换签名、真实新设备和另一个 Rescue2 数据目录，并有明确可信重新配对/身份迁移策略。


## 1380. Listener 自愈误报与 Peer admission 拒绝原因精度

- 当前 Integration `TrackingService.selfHeal()` 只看 `isListeningForRescue`；false 时记录“UDP 监听已死”并调用 `triggerRescueListener()`。但在 `UNAVAILABLE_NO_PATH` 下 false 是预期状态，trigger 会 defer。ZTE/Note8 现场共 39/91 条“监听已死”日志，同期无 Path 状态存在且 Listener bind/start failure 为 0；该文案是已确认误报，不能当作真实 Listener crash。
- 当前 `LanChatStore.upsertPeer()` 对 freshness fence 等非数据库错误也会返回 false，异常时同样返回 false；TrackingService 把所有 false 都记录成 `peer_store reason=write_failed`。现场一条 write_failed 不能证明 SQLite 写失败；没有 SQLiteException/database locked/corruption 证据。
- 当前 `LanChatPathRegistry.recordVerifiedPeerLocked()` 会因 listener missing、listener epoch changed、observation advanced 等保护条件抛 IllegalStateException；TrackingService 只记录异常类名。Note8 12/31 20:47:49 与 Generation 11→12 同秒，倾向于 Path 代际过期保护，但没有异常消息无法确证。
- 这些属于诊断分类/可观测性缺口；未来测试应覆盖 no-path 与真正 Listener death 的区别、store freshness rejection 与 SQLite error 的区别、registry 三类保护性拒绝。仍未授权修复。


## 1381. 周期唤醒计数的时间戳去重补充

- 重新按原始事件时间戳去重后：
  - ZTE（约45.7h）：KeepAlive Alarm 140、JobScheduler 34、Report Alarm 46、内存 Report Timer 7；事件记录 227，唯一秒级时间戳 212，其中 14 个时间戳有两个以上来源重叠。
  - Note 8（约76h）：184、101、63、2；事件记录 350，唯一秒级时间戳 262，其中 64 个时间戳多来源重叠。
  - Redmi 4X（约157h）：590、245、250、0；事件记录 1,085，唯一秒级时间戳 859，其中 175 个时间戳多来源重叠。
- 同秒重叠说明 App 的 `reportInFlight` / self-heal 合并机制会合并部分工作，但独立 AlarmManager/JobScheduler 仍可能分别唤醒系统；唯一秒级时间戳只是下界，不是实际 CPU wake-lock 次数，也不是耗电测量。
- 此次纠正 ZTE 上报触发数为 46 个 Report Alarm + 7 个内存 timer（53）；Note 8 为 63 + 2（65）。不再使用先前的 48/63 合并口径。


## 1382. Phase A 全量现场日志分析可冻结快照

- **范围：** PC Rescue2、ZTE、Redmi Note 8、Redmi 4X；Note 8 定位按用户决定排除，其余问题仍在范围。
- **已完成：** PC Path/ACK 与 UDP 多进程风险、PC 临时日志 URL 源码链、Android/PC Peer ID 时间线、HTTP 200/HTML 响应、周期唤醒源码与时间戳去重、4X 八份日志深扫、Listener/Peer admission 诊断误报。
- **未决但已定界：** PC responder/runtime/nonce 无法归属；签名变更和 SQLite 目录对应的具体现场安装动作未知；PC 上传地址修正后没有成功样本；HTTP HTML 的服务端来源未知；没有受控耗电测量；文件传输未端到端验收；hotspot/STA+AP/Android VPN 场景未覆盖。
- **分析报告 §8 已将上述内容标为缺少外部证据，不再要求重扫日志。Phase A 对当前可用证据达到可冻结状态。**
- **基线复核：** Integration 代码基线 `251e35b8` → 当前 HEAD `ceb2ed9a`，16 commits、仅 3 份文档变化；Production 代码冻结基线 `815e646e` → 当前 HEAD `ede11334`，4 commits、仅 3 份权威文档变化。没有 runtime/tests/workflow 变化。
- **下一阶段：** 冻结分析台账后生成统一修复优先级和批次建议；未经用户明确授权不实施修复、不触发 CI/AVD、不要求现场操作。


## 1383. 真机全量分析冻结后的修复批次建议（仅方案，不是实施授权）

- 方案文件：`docs/repair-reviews/REAL_DEVICE_REPAIR_BATCH_PROPOSAL_20270101.md`。
- 当前分析/方案基线：Integration HEAD `8511457cb3f2acdabfce525229880b3c0af3e039`；运行时代码分析基线 `251e35b8`；Production 运行时代码冻结基线 `815e646e`。
- 建议顺序：WP1 PC Path/ACK + Windows UDP 单实例；WP2 稳定身份 + 显式可信重新配对/Outbox 连续性；WP3 PC 日志上传 URL；WP4 HTTP 200/HTML 响应契约；WP5 Listener/Peer admission 诊断精度；WP6 先测量再减少 idle wake sources。
- 方案包含逐文件范围、收益/成本估计、红绿测试、能源约束和验收条件。Note 8 定位明确排除。
- **状态：** 仅文档方案；无代码改动、无测试/CI/AVD、无分支/PR、无 APK 构建/安装。必须由用户另行授权后才实施。


## 1384. WP1/WP2 文件级范围与红绿测试计划

- **当前复核基线：** Integration `5c45c22ba3ce2c23a0a5d2d784e4924148007f99`；Production runtime 继续冻结。
- **新增细化文档：** `docs/repair-reviews/REAL_DEVICE_WP1_WP2_FILE_TEST_PLAN_20270101.md`。
- **关键纠正 1：** PC 当前不是把启动时静态 Path 用于每个入站包；`recv_datagram_with_path(..., paths=None)` 会在每个实际入站 datagram 到达时重新枚举接口。该行为是事件触发、无 idle polling；WP1 保留它，不引入可能过期的静态快照。
- **关键纠正 2：** requirements 文件已有 psutil，但包生成器不把 requirements/安装指引放进包；缺少 psutil 与合法无 Path 被折叠成同一个空集合。WP1 要补诊断和部署契约，不 vendoring。
- **关键纠正 3：** Windows UDP 8889 当前使用 SO_REUSEADDR；现场并发 bind 未证明，WP1 以 Windows exclusive bind 和双进程测试关闭风险。
- **关键发现 4：** 文档声称 `DF_RESCUE_DB_PATH` 可覆盖 PC DB 路径，当前 `rescue2.py` 未实现。WP2A 实现已文档化的覆盖，同时保留旧默认位置；数据库迁移需完整保留 Peer/Outbox/ACK 数据，禁止自动合并。
- **WP2A：** 固定可信 Integration diagnostic Debug 签名；检查 APK cert fingerprint；PC DB path 稳定。Android `saved_device_id` 的 ANDROID_ID 来源与签名关系属于高置信度机制解释，尚无 APK cert 指纹证据证明现场就是该原因。
- **WP2B：** 旧 Outbox 收件人可信迁移另设安全/产品设计审批，不属于 WP2A；严禁按 IP 自动迁移。
- **状态：** 仅只读源码核验和文档计划；没有代码/测试/workflow 改动、CI/AVD、APK、PR 或现场操作。


## 1385. WP2A 非签名部分推进：PC DB 路径与 Android Peer ID 进程重启验证（2027-01-01）

- **实现基线：** Integration `18e918834d17246b05919deb1ca240cebc97a3e4`；该提交 CI Run `53155256710` 已 24/24 Job success。
- **PC DB 路径：** `DF_RESCUE_DB_PATH` 实现及 `tests/test_rescue2_db_path.py` 已随 `18e9188` 提交；身份初始化与持久化共用单一 DB 路径，默认位置不变，无效覆盖 fail closed。
- **本次新增：** Debug E4 进程探针不再在每次 Service 重建时覆盖既有 `saved_device_id`；测试可写入一个非默认 Peer ID，杀死独立 Service Linux 进程后重建，并通过生产 `TrackingService.getUniqueDeviceId()` 解析器验证同一 Peer ID 保留。仅 Debug E4 进程/测试变化，不修改生产身份算法。
- **CI 门禁：** 复用现有 `android-e4-process-isolation` API 30 instrumentation job；要求测试用例被执行且通过。完整 CI 未结束前不得宣布本批通过。
- **签名边界：** 固定 Debug 签名、Secrets、证书指纹和跨 APK update-install 测试按用户指示暂缓；不改 `app/build.gradle` 或签名 workflow，不宣称 APK 跨构建可覆盖升级。
- **WP2B：** 可信重新配对和旧 Outbox 收件人迁移仍未授权。
- **现场边界：** 不迁移 PC 现场数据库、不安装 APK、不安排真机验证；无轮询/扫描/新唤醒源。
- **专题记录：** `docs/repair-reviews/WP2A-NON-SIGNING-CLOSEOUT-20270101.md`。


## 1386. WP2A 非签名范围验证关闭（2027-01-01）

- **实现提交：** Integration `c9a9d25712e56a8f8ddcdc84283f826131620c23`；父提交 `18e918834d17246b05919deb1ca240cebc97a3e4`。
- **CI 完成：** Build APK 主工作流 Run `53156436110`，24/24 Job success；E4 Three-Guest Authenticated Discovery Run `53156436035` success；E4 Three-Role Observer Lifecycle Run `53156436095` success。三者 head SHA 均为 `c9a9d25712e56a8f8ddcdc84283f826131620c23`。
- **Android 验证：** API 30 Debug E4 independent-process instrumentation 通过；测试在独立进程内写入非默认 `saved_device_id`，终止并重建服务进程后，生产 `TrackingService.getUniqueDeviceId()` 仍解析出相同 Peer ID。
- **PC 验证：** `DF_RESCUE_DB_PATH` 路径统一实现及测试随 `18e9188` 提交，完整 CI Run `53155256710` 24/24 success；默认路径保持兼容，无效覆盖 fail closed。
- **本轮边界：** WP2A 非签名范围已完成。Debug 固定签名、CI Secrets、证书指纹、API30/API35 APK 覆盖安装测试仍按用户明确指示暂缓；未改 Gradle signingConfig / 签名 workflow。没有现场数据库迁移、APK 安装或真机验收。
- **WP2B：** 可信重新配对和旧 Outbox 收件人迁移仍未获单独审批，不实施。
- **后续授权边界：** 本批已关闭 WP2A 当前批准的非签名范围；不自动把 WP3 日志上传 URL、WP4 HTTP 响应契约、WP5 Listener/Peer 诊断精度或 WP6 idle wake source 优化视为已获实施授权。需要另行确认后再进入这些修复批次。
- **专题记录：** `docs/repair-reviews/WP2A-NON-SIGNING-CLOSEOUT-20270101.md`。


## 1387. WP2B B1+B2a 实施与自动化验证关闭（2027-01-02）

- **实施基线：** Integration 96567c9b2d69704d08402163c0fe49f8dbaa6940；四个小提交组成同一实施批次，未创建新分支、未创建 PR。
- **B1 Android 身份：** 新增 LanPeerIdentity。干净新安装首次初始化 android-UUID 并用同步提交持久化；已有合法 saved_device_id 原样保留。身份缺失但检测到旧业务偏好、旧聊天数据库或已持久化配对凭据时 fail closed；错误类型、格式损坏或初始化标记与 ID 不一致也 fail closed。服务启动先写入的已知生命周期元数据不会误判成旧业务数据。
- **热路径成本：** 已有身份只读取 saved_device_id，不复制整份 SharedPreferences Map；不新增线程、定时器、轮询、扫描或唤醒源。
- **PC 身份：** PC load_stable_peer_id() 已在 SQLite lan_service_identity 表中以事务持久化 service_name-UUID；本批不重复修改 PC 身份实现。
- **B2a 人工重新配对：** 复用现有 Peer ID + 六位 SAS 双方确认配对流程。凭据仍按 Peer ID 独立存储；新增回归测试确认新 Peer ID 不继承旧 Peer 的共享秘密，旧信任记录保留为独立条目。没有增加自动别名、名称/IP/MAC 推断或身份合并。
- **B3/B2b 边界：** 没有实现设备长期身份私钥/密码学连续性，也没有迁移任何旧 Outbox recipient target；B2b、B3 继续暂缓。
- **测试：** 新增 LanPeerIdentityTest 9 项，覆盖 UUID 初始化/持久化、Service 启动元数据、旧 ID 兼容、非字符串/格式错误、旧偏好/数据库/初始化标记缺失保护、独立初始化身份不同；LanTransferCredentialsTest 增加新 Peer ID 独立信任回归。复用现有 API 30 独立进程重启身份 instrumentation。
- **CI：** 最新代码 SHA 96567c9b 的 Build APK Run 53237439912：24/24 Job success，含 Android 单元测试、Debug/Slim Release APK 构建、API 30 独立进程测试及双 AVD UDP topology smoke。E4 Dual-AVD Gate 1+2 Run 53237439908 第 2 次尝试 success；G1 长消息/ACK lease revoke、N1 Wi-Fi loss/recovery、N2 callback burst、G2 双 AVD 文件传输均通过。第 1 次尝试曾出现一次 Path Revision must advance before ACK worker release 断言失败；同一 SHA 仅重跑失败 Job 后通过，N4 成功日志确认 pathRevision=3、oldSocketCurrent=false、oldPathCurrent=false。本批未修改 Path Lifecycle 代码，保留该次间歇性记录。
- **实际代码成本：** 相对 WP2A 基线共 4 个文件：生产代码新增 84 行、删除 10 行；测试新增 117 行。B2a 复用现有配对生产流程，没有新增配对协议或密钥基础设施。
- **限制：** 整体 app data/DB 被完整复制仍会复制 UUID，UUID 不提供克隆防护；若旧 ID 丢失但旧数据仍存在，当前行为是安全阻断而非自动重置；没有增加原地身份重置 UI。此类状态需单独设计人工恢复，不得绕过 fail-closed。
- **现场/生产边界：** 未做真机或 PC 现场数据库迁移；未安装现场 APK；未修改 Production 分支、签名配置或 CI workflow。Production head 保持 f1eb2901af1da0578d419a28490094a52ad69f03。
- **专题记录：** docs/repair-reviews/WP2B-B1-B2A-CLOSEOUT-20270102.md。


## 1388. WP2B 身份丢失后的人工恢复入口设计（2027-01-02）

- **设计基线：** Integration `751ba5ba213b38775d251dec7feb9e43783aeaa2`；只读核查，不改 Production。
- **确认缺口：** MainActivity 在 `startForegroundService()` 请求成功后即隐藏 launcher alias；TrackingService 也在 READY 前调用图标隐藏。身份自检异常会被记录，但没有稳定的身份状态门禁或用户恢复页面。ChatActivity 不是 launcher 入口；当前没有 MY_PACKAGE_REPLACED 恢复隐藏 alias 的接收器。
- **方案：** 为 LanPeerIdentity 增加只读状态检查；身份无效时阻断身份相关 LAN 操作并保持/恢复 launcher 可见；复用 MainActivity 展示恢复说明；仅在用户明确确认后将本机身份轮换为新 UUID，保留旧数据/旧信任记录，不自动迁移 Outbox；成功后仍使用现有双方 SAS 重新配对。
- **关键约束：** 不推断旧 ID、不自动转移共享秘密、不删聊天/文件/任务、不迁移旧 Outbox；B2b、B3 继续暂缓。应用更新时需处理此前已被禁用的 launcher alias；远程 `hide_icon` 不得绕过恢复门禁。
- **成本/能源：** 预计低到中等，复用现有 Activity、alias 与身份类；只在启动/应用更新/用户点击时执行，无轮询、扫描、常驻线程、定时器或额外 wake lock。
- **状态：** 仅设计，不是实现授权；无代码、测试、CI/AVD、APK 或现场改动。
- **专题文档：** `docs/repair-reviews/WP2B-IDENTITY-RECOVERY-DESIGN-20270102.md`。

## 1389. WP2B 身份恢复实现暂缓与工作切换（2027-01-02）

- **用户决定：** 暂不实施 §1388 / `WP2B-IDENTITY-RECOVERY-DESIGN-20270102.md` 中的身份丢失恢复入口方案。该方案保留为只读设计记录，不视为代码实施授权，也不纳入当前批次。
- **保留约束：** WP2B B1 的 fail-closed 身份保护保持不变；不自动生成替代 ID、不绕过身份异常、不删除或迁移旧业务数据、不改 Outbox recipient、不改配对秘密。原有 launcher alias 隐藏行为本轮不调整。
- **当前工作切换：** WP2B B1+B2a 已按 §1387 关闭；身份恢复实现暂缓。用户明确指定下一主任务进入 WP3，不进入 U01–U39 审计复核，也不继续 WP2 修复批次。
- **下一项唯一主任务：** WP3「PC 日志上传 URL 与接收回执证据」。先按 §1390 完成当前 Integration 源码、Android 命令契约、测试覆盖和批次边界的只读核对；不得把方案文档中的建议自动视为实施授权。
- **严格边界：** U01–U39 审计闭合、Integration 修复验证、真实设备现场问题调查继续严格分线；本次 WP3 只读核对不新建 U 编号，不把现场分析并入 U 系列。Production runtime 继续冻结。
- **设计记录：** `docs/repair-reviews/WP2B-IDENTITY-RECOVERY-DESIGN-20270102.md`（保留，不删除）。
- **记录性质：** 本节纠正此前误写的 U03/U04/U10/U11/U12 下一步安排；这些 U 项没有因本次切换而获得复核或闭合状态。


## 1390. WP3 PC 日志上传 URL 与接收回执：Integration 现状只读核对（2027-01-02）

- **任务定义：** WP3 来源于 `docs/repair-reviews/REAL_DEVICE_REPAIR_BATCH_PROPOSAL_20270101.md` §3「WP3 — PC log upload URL and receipt evidence」。目标是为每个 Android 目标生成可达的 PC LAN 上传地址，并让 PC 接收端留下可关联的最小回执。
- **当前源码基线：** Integration HEAD `133dc0adeb20491880d9a007478ac92740ff6afb`；`rescue2.py` Blob `c56d34df444589143058e12e3c8e7585605f6ceb`。本次仅只读读取，无代码改动。
- **已确认问题 1 — 地址选择：** `get_local_ip()` 通过 UDP connect 公网目标（8.8.8.8 / 114.114.114.114）选取默认路由源地址；这是 PC 默认出口地址，不保证是 Android 目标所在 LAN 的可达地址。该值还被启动菜单和多个临时 URL 构造点复用。
- **已确认问题 2 — 目标地址未参与 URL 生成：** `pull_logs_multi(target_ips, temp_url, clear_after)` 接收一个共享 `temp_url`，向所有目标发送同一条 `FIND_ME_UPLOAD_LOG` 命令。菜单 3 也用一次性 `get_local_ip()` 生成共享 URL。当前没有按每个 Android target IP 解析 PC 本地源地址的逻辑。
- **已确认问题 3 — 回执不足：** `LogReceiver._handle_upload_log()` 验证 token、解压并写入文件、更新内存计数及设备来源 IP，然后返回 JSON success；日志输出包含文件名/字节数/路径，但没有稳定 request ID，也没有结构化记录 device ID、client IP、接收 endpoint、bytes 和最终处理状态的关联 receipt。`pull_logs_multi()`仅通过内存 `last_log` 时间和 source IP 推断上传完成，无法提供请求级证据。
- **已有测试基础：** 当前有 `tests/test_rescue2_legacy_log_pull_diagnostics.py`（约束旧拉取入口和协议）、`tests/test_u09_bounded_log_upload.py`（测试 server2.py 解码上限，不是 Rescue2 接收回执测试）、`tests/test_rescue2_udp_listener_integration.py` 等；尚未发现覆盖多网卡按目标选址、每目标独立 URL、上传请求与回执关联的专用测试。
- **建议实施边界（待审批）：** 仅修改 PC Rescue2 地址解析/临时 URL 构造、LogReceiver 上传回执及相应 Python 测试/文档；先确认 Android 对 `FIND_ME_UPLOAD_LOG` URL 的解析和上传请求字段契约，尽量保持既有命令协议兼容。按目标 IP 建立 UDP route probe 获取本地源地址，不发送探测数据；失败时 fail closed，不回退到公网默认出口或猜测网卡地址。回执不记录 token、日志正文、隐私 payload；请求 ID 应贯穿命令 URL 与 HTTP 上传请求。
- **验收方向：** (1) 默认路由指向虚拟网卡、Android 目标在 `192.168.1.0/24` 时，目标专属 URL 使用对应 LAN 地址（例如现场已知的 `192.168.1.178`，测试中以模拟路由结果为准）；(2) 多目标跨子网时 URL 按目标分别生成；(3) 每个成功/失败上传均有可关联 receipt，字段满足最小化要求；(4) 目标路由不可解析时明确失败，不发错误 URL；(5) 现有 v2 上传命令与 clear-after 行为保持兼容。
- **能源/安全约束：** 仅在用户主动发起上传命令时执行每目标 UDP route lookup；不新增后台扫描、轮询、定时器、常驻线程或 wake source。保留 token 校验、路径/身份安全边界，不记录日志内容或认证秘密。
- **授权状态：** 当前仅完成只读核对和批次建议；未改 runtime/tests/workflows，未提交 WP3 实现，未启动 CI/AVD，未构建/安装 APK，未做现场操作。WP3 代码实施仍需用户明确批准。


## 1391. WP3 请求级回执的 Android 契约补充（2027-01-02）

- **Android 命令入口：** `TrackingService` 收到 `FIND_ME_UPLOAD_LOG` 后解析共享临时 URL 与可选 `:clear`，调用 `uploadLog(tempUrl, clearAfter)`。上传端从该 URL 提取 scheme/host/port，再由 `buildApiUrl(baseUrl, "upload_log")` 构造 `/api/upload_log`；当前 `buildApiUrl()` 不保留 base URL 的 query/path。
- **当前 HTTP 字段：** Android 上传请求仅附带 `token` 和 `device_id` query 参数；没有 request ID。PC `LogReceiver` 因而不能把某一条 UDP 拉取命令与后续 HTTP POST 做可靠的一对一关联。
- **范围修正：** 如果 WP3 要求“请求 ID 从命令贯穿到 HTTP 上传并进入 receipt”，实现不能只改 PC `rescue2.py`。最小闭环还需在 Android `TrackingService` 的命令解析、URL 构造/上传 query 参数路径增加 request ID 透传，并补 Android 单元测试；不需要改身份、配对、LAN P2P 传输或后台调度。
- **建议兼容方案：** 每个目标生成独立 request ID，将其作为临时 URL 的 query 参数；Android 在构造 `/api/upload_log` 时显式保留并转发该参数；PC 按 request ID 写入结构化 receipt。需覆盖旧命令（无 request ID）仍可上传的兼容路径，旧路径 receipt 标记为 uncorrelated，而不能伪造关联。
- **更新后的最小文件范围估计：** PC `rescue2.py` + PC 目标路由/receipt 测试；Android `TrackingService.java` + 对应命令解析/URL 透传测试；必要的 WP3 专题设计/验收文档。实际改动量以实施前精确 diff 为准。
- **安全边界：** request ID 为随机、不含设备身份或秘密的关联标识；不得替代 token、Peer ID 或任何认证。Receipt 不存 token、日志正文或敏感 payload。
- **状态：** 仅补充只读契约核查；不改变 §1390 的未授权状态，不实施代码、不运行 CI/AVD、不部署 APK。


## 1392. WP3/WP4 通道边界与 WP4 全通用指令覆盖范围确认（2027-01-02）

- **专题记录：** `docs/repair-reviews/WP3-WP4-CHANNEL-SCOPE-AND-READONLY-REVIEW-20270102.md`。
- **WP3 边界：** Rescue2 通过 UDP `FIND_ME_UPLOAD_LOG` 请求 Android 上传日志到 PC LogReceiver；它不是 server2 的 `pending_commands` HTTP 下行队列。WP3 请求级 receipt、日志上传成功确认和 clear-after 与 WP4 command feedback 分开管理。
- **WP4 范围（用户明确确认）：** 必须覆盖 server2 当前全部通用 HTTP `pending_commands` 下发 action/type 及其反馈闭环，陪护功能明确纳入。不能只抽测查找设备或单一 action。
- **清单先行：** 当前尚未完成所有 action 的全量清点。WP4-0 必须从 server2 入队产生点、Android dispatch/业务 handler 双向建立 action inventory，并逐项映射陪护子功能、异步完成回调、重放安全性和反馈状态。若某陪护子功能走独立 endpoint/UDP/其他通道，必须单独标明，不能假定已由通用队列覆盖。
- **已确认底层机制：** server2 有持久化 `pending_commands` 与唯一约束 `(command_id, device_id)` 的 `command_feedback`；report/report_batch 处理反馈并返回 `feedback_accepted` 和 `pending_commands`。Android 已有持久化反馈状态机和 `ackCommandFeedbackIfConfirmed()`，应在现有机制上补强，不重写。
- **已确认可靠性风险：** Android report 路径先以 HTTP 200 标记 report 成功，再解析 JSON；空响应、HTML 或坏 JSON 不能被视为服务端已明确接受。需分别验证 report 记录接受、command feedback 接受和 pending command 下发，不能用一个 HTTP 200 代替。
- **批次建议：** WP3-A（每目标路由/URL，小）、WP3-B（request ID 端到端/PC receipt，中）、WP3-C（有效 JSON receipt 后才 clear，小）；WP4-0（全量 action 清点，小至中）、WP4-A（严格响应契约，小至中）、WP4-B（生命周期与异常恢复测试，中）、WP4-C（仅 inventory 发现业务反馈缺口时按 action 估算）。
- **验收要求：** 陪护 action 必须逐项列入清单并证明其路径、执行入口和反馈语义；异步业务要区分 accepted 与最终 succeeded/failed。覆盖断网、重启、重复投递/反馈、服务端提交后响应丢失、HTTP 200 空体/HTML/坏 JSON、DB 写入失败。
- **成本/能源：** 不新增周期轮询、后台扫描、常驻线程或 wake source；沿用现有按需 report/next_poll 和有界重试。WP3 成本初估小/中/小；WP4-A 小至中、WP4-B 中，WP4-C 待 action 清点后估算。
- **授权状态：** 本次只确认 WP4 覆盖范围并写入只读分析文档，不构成 WP3 或 WP4 runtime 实施授权。无 runtime/tests/workflow 修改，无 CI/AVD、APK、部署或现场测试；Production runtime 继续冻结。
- **下一项唯一主任务：** WP4-0：只读盘点 server2 当前全部通用 HTTP 下发 action，逐项追踪 Android dispatch 和业务 handler，重点把陪护功能所有相关入口映射清楚；完成后再给出准确文件范围、收益、代码成本和测试批次，等待实施授权。


## 1393. WP4-0 通用 HTTP action 清单首轮对照与陪护反馈缺口（2027-01-02）

- **源码基线：** Integration 当前分支 `integration/device-finder-mainline`；本轮按最新专题文档提交前的代码内容只读读取 `server2.py`、`TrackingService.java`、`CompanionModule.java` 和测试树。专题文档见 §1392 链接。
- **action 对照：** `server2.py:388–402` 当前 `HTTP_SUPPORTED_ACTIONS` 共 24 项；`TrackingService.java:12312–12459` 的 `dispatchHttpCommand()` 正好 24 个 switch case，与白名单 24/24 对应，无缺失/额外分支。
- **完整 action 清单：** `force_report`、`play_alarm`、`custom_msg`、`chat_msg`、`change_server`、`change_config`、`clear_history`、`clear_chat`、`lock_chat`、`unlock_chat`、`set_sms_num`、`set_cloud_log`、`upload_log`、`locate_once`、`scan_wifi`、`restart_udp`、`test_low_battery`、`elder_mode`、`companion_on`、`companion_off`、`push_photo`、`push_video`、`push_audio`、`push_web`。
- **陪护确认：** 六个陪护 action（companion_on/off、push_photo/video/audio/web）均在 server2 白名单及 Android dispatch 中，明确属于 WP4。server2 先入 HTTP durable fallback 队列，再尝试 UDP fast-path；Android 两条入口最终复用 CompanionModule。
- **通道模型纠正：** 当前是 UDP fast-path + HTTP pending_commands 持久化 fallback + HTTP report feedback 的混合链路，不是纯 HTTP 单通道。WP4 必须覆盖 UDP 先到/HTTP 后到、HTTP 先到/UDP 重复到达的时序；`chat_msg` 有单独共享 message ID / durable Outbox 协调，不与普通 action 混用。
- **重要去重风险：** `buildDedupKey()` 对 `custom_msg/chat_msg` 使用内容共享 key；其他 action 的 HTTP cmdId 与 UDP key 分属不同命名空间，不能假定通用跨通道 exactly-once。需要逐 action 判断幂等性及重复副作用，避免盲目统一去重。
- **陪护反馈缺口：** CompanionModule.handleUdp() 返回 void，展示 Activity 启动/渲染结果不回传；六个 HTTP dispatch case 调用后立即返回 true，push payload 为空也会返回 true。因此当前 accepted 只能证明入口调用，不能证明插件最终启用或媒体内容真正显示。
- **全局反馈语义缺口：** server2 明确区分 accepted（处理入口接受）与 succeeded/failed（最终结果）；但当前 TrackingService 的 command feedback 写入点只发现 received/executing/retry_wait/uncertain/accepted，未发现写入 succeeded/failed 的实际调用点。现有 `TrackingServiceReportFailureIsolationTest` 不是命令反馈生命周期测试；当前测试树未发现覆盖 24 action/陪护最终结果的专用 E2E 生命周期测试。
- **范围边界：** server2 的 set_offline_threshold、clean_device、clean_offline、clear_cmd_queue、cancel_cmd 属于服务端管理控制面，不在 HTTP_SUPPORTED_ACTIONS，不进入 Android pending_commands/command_feedback；WP4 设备命令反馈验收不将其混入。server2 `upload_log` 是 WP4 action，默认向当前 server URL 上传；WP3 Rescue2 临时 URL UDP 拉日志仍独立。
- **当前进度：** WP4-0 静态 action 白名单与 Android dispatch 对照已完成首轮；尚需逐项核实管理 UI/API 产生入口、payload、UDP/HTTP 双通道执行副作用、幂等矩阵、异步业务回调和故障注入测试。
- **下一项唯一主任务：** 继续 WP4-0：建立 24 action 的逐项执行/副作用/反馈矩阵，优先把陪护六 action 与异步 action（upload_log、locate_once、scan_wifi、force_report、test_low_battery）追踪到业务完成边界；再确定最小 WP4-A/B 实施文件范围。
- **授权/能源：** 本节只读源码与测试树盘点及 Markdown 文档更新；未修改 runtime/tests/workflow，未启动 CI/AVD、APK、部署或真机测试。不得新增周期轮询、常驻线程或 wake source；Production runtime 继续冻结。


## 1394. WP4-0 双通道重复执行风险矩阵（2027-01-02）

- **专题补充：** `docs/repair-reviews/WP3-WP4-CHANNEL-SCOPE-AND-READONLY-REVIEW-20270102.md` §12。
- **机制确认：** server2 的 24 个 action 是“UDP fast-path + HTTP pending_commands durable fallback”；Android 之后通过 HTTP report/report_batch 反馈。WP4 需覆盖 UDP 先执行、HTTP fallback 后取到的完整时序。
- **去重边界：** `TrackingService.buildDedupKey()` 对 `custom_msg/chat_msg` 使用共享内容 key，`force_report_temp` 按临时 URL 共享；其余 HTTP 使用 `type|HTTP|cmdId`，UDP 使用 `type|UDP`。因此不能假设普通 action 跨 UDP/HTTP 已 exactly-once。
- **高优先级重复副作用审查：** play_alarm、test_low_battery、upload_log、locate_once、scan_wifi、force_report、restart_udp；陪护媒体推送另有同 URL 8 秒去重窗，但没有 command_id 最终回执。配置/状态类大多可幂等，但 change_server/config 仍可能重复触发网络动作。
- **反馈事实：** server2 代码注释明确 accepted 仅表示处理入口接受，不等于异步业务最终完成；服务端预留 succeeded/failed 回调，但当前 TrackingService 未发现实际写入这两种通用状态的调用点。陪护 handler 返回 void，Activity 启动/渲染结果不反馈到 command_feedback。
- **方案约束：** 先逐项区分幂等状态操作与非幂等副作用，再决定共享关联 ID/短期缓存或由 HTTP fallback 作为唯一执行权威；不做全局轮询/常驻去重线程。该方向尚未批准实施。
- **当前进度：** WP4-0 已完成 24 action 白名单/dispatch 对照、陪护六 action 路径确认、主要反馈语义和双通道去重风险首轮分类；尚需完成 UI/API 产生入口、各 UDP handler 详细副作用、异步结果可观测性及测试映射。
- **下一项唯一主任务：** 完成剩余 WP4-0：逐项核对管理 UI/API action 入口与 payload 校验、UDP handler 实际行为、现有队列/feedback 测试；随后形成最小 WP4-A/B 文件范围与收益/代码成本估算。
- **授权/能源：** 仅只读源码、测试树审查及 Markdown 更新；未修改 runtime/tests/workflow，未运行 CI/AVD、APK、部署或真机测试。Production runtime 继续冻结。


## 1395. WP4-0 第二轮：产生入口、payload、陪护协议契约与去重规则校正（2027-01-02）

- **专题记录：** `docs/repair-reviews/WP3-WP4-CHANNEL-SCOPE-AND-READONLY-REVIEW-20270102.md` §13–§15。
- **action 产生入口：** 当前 server2.py 的 enqueue_command() 调用仅三类：通用 POST /api/control；chat_msg 专用 fallback；离线检测自动为设备入队 force_report + restart_udp。自动离线兜底必须进入 WP4 测试，不可只测控制台点击。
- **当前管理台可见 action：** force_report、play_alarm、custom_msg、chat_msg、lock/unlock_chat、clear_history/clear_chat、set_cloud_log、set_sms_num、upload_log、locate_once、scan_wifi、restart_udp、test_low_battery、companion_on/off、push_photo/video/audio/web。change_server/change_config/elder_mode 仍在 server2 白名单和 Android dispatch 中，但当前页面未发现可见按钮；仍属于 API action。
- **队列行为：** 同设备相同 action+payload 入队会保留 command ID 并刷新 ts，不产生新 ID；但每次 /api/control 仍会再次尝试 UDP。普通 TTL 86400 秒；陪护六 action TTL 7200 秒。cmd_ttl_for 的 docstring 仍写 600 秒，与运行常量不符，属于陈旧注释。
- **payload/接受边界：** /api/control 没有统一 action payload schema；Android 对空 custom_msg、chat_msg、set_sms_num、push_* 可能 no-op 仍返回 true；upload_log/locate_once/scan_wifi/force_report/test_low_battery 等异步入口也会立即 accepted。WP4 必须把 accepted 定义为入口接受，不能等同业务最终成功。
- **陪护协议不一致：** 管理台识别 rtmp/rtsp/srt/ws/hls 等协议为远程 URL，但 CompanionModule.isValidUrl() 仅接受 http/https；某些 UI 可接受输入会在手机端被拒绝，而通用反馈仍可能 accepted。需要产品意图确认后再修正，不擅自扩协议或改变显示行为。
- **陪护开关行为：** CompanionModule.AUTO_ARM_ON_PUSH=true，push 到达时即使此前 companion_off 也会自动启用；handleUdp() void，launchDisplay() 无实际渲染/播放回执。8 秒同 URL 去重是短窗口，不是 command_id 级持久化结果。
- **去重校正：** buildDedupKey() 的 HTTP/UDP key 规则不代表每个 UDP handler 都统一调用 isRecentlyExecuted()。部分 UDP action 只写 recentExecutions，未统一门禁；LanUdpCommandDeduplicator 入口级额外覆盖明确只有 alarm / test_low_battery。普通 HTTP cmdId key 多数不能命中不同命名空间的 UDP key。详见专题 §14，覆盖之前的概括性描述。
- **测试现状：** 已读 TrackingServiceReportFailureIsolationTest：仅验证 report 失败不启动 LAN Primary Listener；test_u09_bounded_log_upload.py 只验证 gzip 日志解码边界；test_server2_active_peer_discovery_ui.py 是发现 UI/选择器合同；均不验证 24 action 的 command feedback 生命周期、陪护最终结果或跨 UDP/HTTP exactly-once。当前测试树未发现专门覆盖这些内容的端到端用例。
- **建议最小拆分：** WP4-A 通用 HTTP JSON/ACK 契约（小至中）；WP4-B 24 action payload/同步异步语义与自动化测试（中，测试为主）；WP4-C 仅针对确认有副作用的跨通道重复风险按 action 最小补强（成本待定）。不新增轮询/常驻线程。
- **当前进度：** WP4-0 已完成 24/24 action 对照、管理台可见/API-only 分类、队列/TTL/自动离线入队核查、陪护协议和 AUTO_ARM 行为核查、UDP 去重实现校正。仍需补完 report/report_batch 响应字段和 report 队列清理协议的逐字段测试映射，以及对 24 action 进行最终 payload/side-effect/feedback 表收敛。
- **下一项唯一主任务：** WP4-0 最后收口：逐字段核对 report/report_batch JSON 响应、pending_commands 下发和 feedback_accepted / executed_ids 的优先关系，形成 WP4-A 最小文件与测试清单；然后交付 WP4 总收益/代码成本/能耗评估，等待 runtime 实施授权。
- **授权/能源：** 本轮只读审计和文档更新；未修改 runtime/tests/workflow，未运行 CI/AVD、APK、部署或真机测试。Production runtime 继续冻结；不新增周期轮询、后台扫描、常驻线程或 wake source。


## 1396. WP4-0 收口：report/report_batch 响应与反馈/队列 ACK 契约（2027-01-02）

- **专题记录：** `docs/repair-reviews/WP3-WP4-CHANNEL-SCOPE-AND-READONLY-REVIEW-20270102.md` §16–§17。
- **server2 当前契约：** 单条 report 返回 status、feedback_accepted、config、pending_commands、next_poll_seconds；batch 另返回 accepted 与 accepted_is_prefix=true，并累计 accepted prefix 中 feedback_accepted。服务端先保存 report，再持久化 feedback，最后返回 pending queue。
- **Android 已有分层：** command_feedback 与 last_executed_cmd_ids 并存。server 先 process_command_feedback 再 process_executed_commands；普通旧版 executed ID 可单独删除 pending command，chat_msg 另要求共享 Outbox ACK。WP4 必须同时覆盖两套兼容确认路径。
- **P0/P1 候选风险：** 主 sendReport() 在 HTTP 200 后立即 success=true，JSON 解析失败也仍清理本次 executed IDs、更新时间并视为 report 成功；postReportDirectly() 同样在 body 空/HTML/坏 JSON 时返回 true，调用方可能删除离线 report queue 行。batch 路径则要求有效 JSON 且 accepted_is_prefix=true 才会删除前缀记录。三条路径契约不一致，存在 HTTP 200 假成功和 report 数据丢失风险。
- **feedback 回收：** command_feedback 未收到足够 feedback_accepted 时会保留；server feedback_accepted 是有效反馈数量，不是 command ID 列表。batch 数量只累计 accepted prefix，当前依赖服务端严格按 prefix 顺序处理。不要把 report accepted、feedback accepted 和 pending command dispatch 合并为一个 HTTP 200 状态。
- **WP4-A 最小实现候选：** 优先只修改 TrackingService.java 统一主 report 与 postReportDirectly 的有效 JSON/字段校验；HTTP 200 无效 body 不清 report、不回收 executed IDs；feedback 仍单独按 feedback_accepted 回收。新增 Android Robolectric 覆盖 200 JSON、空体/HTML/坏 JSON、反馈数量不足、batch prefix 与单条补发。server2.py 先用 Python 契约测试锁定事务/字段合同，除非测试发现 server 侧缺陷再修改。
- **成本/能源：** WP4-A 代码成本小至中（单文件 + 测试为主），收益高（防止 report/执行回执因代理错误页或坏响应丢失）；不新增网络请求、轮询、线程或 wake source，能源成本近零。
- **WP4-0 状态：** 24 action 来源/dispatch、UI/API-only 分类、离线自动入队、队列 TTL/去重、陪护协议与结果语义、report/report_batch 字段和清理顺序已完成静态核查。WP4-0 可视为审计清点完成；不代表 action 业务端到端测试完成。
- **下一步建议：** WP4-A 作为首个 runtime 批次；实施前仍需用户明确批准。随后 WP4-B 以 24 action 语义矩阵和自动化/模拟测试为主，WP4-C 仅处理确证的跨通道非幂等风险。
- **授权/能源边界：** 本轮只读源码/测试检查与 Markdown 文档更新；没有 runtime/tests/workflow 变更，没有 CI/AVD、APK、部署或现场测试。Production runtime 继续冻结；不新增周期轮询、后台扫描、常驻线程或 wake source。

## 1397. WP3-A/B/C 第二轮源码核对与最小闭环方案（2027-01-02）

- **源码基线：** Integration `integration/device-finder-mainline`；只读读取 `rescue2.py`、`TrackingService.java`、`server2.py`、现有 Python/Android 测试树。专题记录见 `docs/repair-reviews/WP3-WP4-CHANNEL-SCOPE-AND-READONLY-REVIEW-20270102.md` §18。
- **WP3-A 已确认缺口：** `rescue2.py:get_local_ip()` 通过 UDP connect 公网探测地址取得单一出口 IP，主菜单启动时计算一次并给所有目标复用；`pull_logs_multi()` 对多目标发送同一个 temp URL。该方式不保证目标 Android 可通过同一网卡访问 PC，尤其在多网卡/代理虚拟网卡环境下。
- **WP3-A 最小方案：** 每个目标按其 IPv4 UDP 路由解析 PC 源地址（UDP socket connect 到目标后读取 getsockname，不发送应用数据）；仅替换本机 LogReceiver URL 的 host，自定义外部 URL 保持不变；解析失败时 fail closed，不回退到公网出口 IP。
- **WP3-B 已确认缺口：** 当前 PC LogReceiver 保存日志文件但仅返回 `{"status":"ok"}`，没有请求级 ID/持久化 receipt；`pull_logs_multi()` 通过设备 source IP + `last_log >= send_time` 判断成功，可能把迟到/并发上传误认成本轮成功。Android UDP parser 只解析 URL/`:clear`；`buildApiUrl()` 会丢弃 URL query；上传请求只附加 token/device_id。
- **WP3-B 最小方案：** PC 每目标生成随机 request ID 并放入本机接收 URL query；Android 从 temp URL 读取并透传到 `/api/upload_log`；PC 将 request ID、device ID、文件名、大小、SHA-256、时间写入持久化 receipt。相同 ID/设备/内容重放返回原 receipt，不重复保存；ID 冲突拒绝。旧无 ID 命令继续上传，但明确 uncorrelated。
- **WP3-C 已确认缺口：** Android 当前仅以 HTTP 200 判断上传成功；任意 200 响应体（空体、HTML、坏 JSON）仍可能触发 `clearAfter` 删除日志。必须解析有效 JSON `status=ok`；有 request ID 时还核对 request ID/device ID；无 ID 的旧命令/外部接收端仅标记 uncorrelated，不伪造关联。
- **接收端边界：** Rescue2 PC LogReceiver 当前返回 `{"status":"ok"}`；server2 `/api/upload_log` 返回 `status=ok`、filename、size，但不回显未知 request ID。新 request ID 相关性只对 PC LogReceiver 路径启用；外部/自定义接收 URL 保留兼容路径，不强迫 server2 支持 WP3 request receipt。server2 gzip 解码测试 `test_u09_bounded_log_upload.py` 与 WP3 receipt 无关。
- **现有测试缺口：** `tests/test_rescue2_legacy_log_pull_diagnostics.py` 只验证旧 pull entrypoint；Android 当前无 uploadLog/receipt 专项 Robolectric 测试。`TrackingServiceReportFailureIsolationTest` 不覆盖日志上传回执。
- **推荐实施批次：** WP3-A/B/C 一次成批完成；运行时代码集中于 `rescue2.py` + `TrackingService.java`，测试为 PC Python 路由/receipt/重放/冲突测试和 Android Robolectric HTTP receipt/clear-after 测试。必要时抽取纯 helper 再评估，避免先行扩展架构。
- **收益/成本：** A 小、B 中、C 小；总运行时代码小至中，测试工作中等。修复目标是每目标正确寻址、请求级关联和防止假 HTTP 200 删除日志。
- **能源/兼容：** 只在用户主动拉日志时做每目标一次路由选择；复用现有上传线程与 PC 30 秒有界等待；不新增 Android 轮询/后台线程/wake lock/常驻任务。旧无 ID UDP 命令与自定义外部接收 URL 保留 uncorrelated 上传兼容。Production runtime 不动。
- **当前状态：** WP3-A/B/C 源码核对完成，方案与测试计划已归档；未修改 runtime/tests/workflows，未运行 CI/AVD、构建 APK、部署或现场测试。**下一步需用户明确批准仅在 Integration 实施 WP3-A/B/C。**
 
## 1398. WP3-A/B/C Integration 实施与验证处置（2027-01-02）

- Integration 最终代码/测试 HEAD：`15098571ca43e2da08559d07d57bf6579bced8b1`。专题证据见 `docs/repair-reviews/WP3-WP4-CHANNEL-SCOPE-AND-READONLY-REVIEW-20270102.md` §19。
- 已实施每目标路由、request ID、PC SQLite receipt、幂等重放/冲突、损坏 gzip 拒绝、旧 Android 未关联提示；Android 保留 request ID query 并验证 JSON receipt 后才 clear-after。新增 `LogUploadReceipt.java` 与 PC/Android 自动化测试。
- 最终 Build workflow `53257046082`：24/24 jobs success；PC Python 809 passed、4 skipped；双 AVD UDP smoke、Android E4 Debug process/SQLite、Windows BC-08A 通过。E4 Gate 1+2 `53255564929`、Three-Guest `53255564954`、Observer `53255564988` 均 success。
- Android `testDebugUnitTest` 的 791 项中仅 1 项失败：未修改的 `FileLoggerTest.pendingQueueAlsoEnforcesEstimatedRetainedMemoryLimit`（`FileLoggerTest.java:246`）；其余 790 项无失败。单 job 重跑因 Maven Central HTTP 429 未进入测试；Debug app/instrumentation APK 已由 E4 workflow 成功构建。
- 实现成本中等；收益为每目标选路、请求级关联、幂等回执及防止假 HTTP 200 误删日志。无新增 Android 后台轮询/常驻线程/wake lock；复用现有主动拉取与上传执行。
- **状态：WP3 runtime 已实施，PC 与 E4 验收通过；Android 全量单测保留上述独立失败/重跑受阻事项。** Production runtime 冻结；WP4 仍需单独授权。

## 1399. WP4-A 回执校验实施与 FileLogger 单测调查（2027-01-02）

- Integration 基线：1c48744cedebca21809165585a8bc30ea4845ffe；本批次只改 Integration runtime/tests/repair-review/workstream 文档，不动 Production、workflow/CI 配置或部署。
- WP4-A：单条 report、离线逐条补发、批量补发均以 server2 的 status=success 业务回执为准；批量还必须校验 accepted_is_prefix=true 和范围有效的整数 accepted。无效 HTTP 200 不回收队列；批量回执不明时本轮不立刻逐条重发，避免潜在重复写入。command_feedback 的 feedback_accepted 独立严格校验。
- 新增 ReportResponseContract.java 与 ReportResponseContractTest.java，覆盖成功/空体/HTML/坏 JSON/错误 status、batch prefix 及 feedback accepted 的类型与范围。
- FileLogger 失败日志定位到 FileLoggerTest.java:246 的全局队列 drain 后空断言；静态队列允许异步 producer 在 drain 时继续入队，当前更像测试并发隔离问题，尚无稳定复现证据。未改 FileLogger runtime/test。
- 成本/能耗：WP4-A 代码成本小至中、测试成本中等；无新增 Android polling/timer/thread/wake lock/socket；复用现有 report 调度。Production 冻结。
- 状态：WP4-A 已实施并通过 Build 24/24、Android 单测 795/795、E4 Dual-AVD、Three-Guest attempt 2 与 Observer Lifecycle；FileLogger 单项测试本轮复测通过，未改 runtime/test。

## 1400. WP4-A 最终 CI/AVD 验收闭合（2027-01-02）

- Integration HEAD：e6b2b6a72615eb3d5a2faac4e4e45e1bc5da304f（随后仅 docs-only 归档提交）。
- Build #53260935965：24/24 jobs success；Android testDebugUnitTest 795 passed、0 failed、0 errors、0 skipped；Debug 与 Slim Release APK 均构建成功。ReportResponseContractTest 4/4、FileLoggerTest 13/13。
- E4 Dual-AVD Gate 1+2 #53260935830 success；E4 Three-Role Observer #53260935863 success；E4 Three-Guest #53260935900 attempt 1 的 ACK Listener publish race 仅重跑该 job，attempt 2 success，五项协议断言全部 passed。
- FileLogger 的先前单次失败在本轮全量 Android 单测中复测通过。保留为曾发生的测试并发敏感性观察，不改 FileLogger runtime/tests。
- WP4-A 业务回执门槛、单条/批量队列保护及 command_feedback 独立确认已通过上述验证。无新增后台轮询、timer、thread、wake lock 或 socket；Production 与 workflow/CI 配置不变。
- **状态：WP4-A 完成并验收闭合；FileLogger 只读调查完成，暂不修复。**


## 1401. WP4-B 第一轮只读生命周期审查（2027-01-02）

- 基线：Integration HEAD `64ca6ad965dede8e3af07b6d1d62957f774cae58`；WP4-A runtime commit `e6b2b6a72615eb3d5a2faac4e4e45e1bc5da304f`。
- 第一轮只读核对 `TrackingService.java`、`server2.py`、`CompanionModule.java`、Android unit/instrumentation 测试目录及 WP4 action inventory；无 runtime/test/workflow/Production 修改，无 CI/AVD/真机执行。
- 当前没有专门的通用 command-feedback 生命周期测试；E4 UDP/拓扑测试不能替代 WP4 feedback lifecycle 验收。
- 关键边界：Android 同时发送 command_feedback 与 legacy executed IDs；server2 先持久化 feedback，再独立处理 executed IDs。普通 action 可由 executed ID 单独移除 pending command，chat_msg 还需 shared-ID Outbox ACK。WP4-B 必须测试双路径及事务/队列持久化失败、提交后响应丢失。
- 状态机：received/executing/retry_wait 为非终态；accepted/uncertain/succeeded/failed 可结束普通命令重投。Android 目前未发现通用 succeeded/failed 写入点；accepted 只代表处理入口接受。executing 进程中断后转 uncertain，防重复副作用但可能不自动恢复未实际执行的命令。
- 陪护六 action 走 pending queue + UDP fast-path；CompanionModule 返回 void，HTTP dispatch 立即 accepted；空 push payload 仍可能 accepted no-op；管理端 URL 识别协议范围大于 Android http/https 接受范围；AUTO_ARM_ON_PUSH 与 8 秒 URL 窗口均不是 command_id 级业务回执。
- 当前测试目录无专门 action/feedback lifecycle 覆盖。建议优先 P0：feedback/queue 双路径、DB/queue commit failure、response lost after commit、process restart；P1：UDP/HTTP 顺序重放与 payload 合同；P2：陪护展示可观测性与最终态回调边界。
- 收益：先用自动化/模拟测试暴露确证缺陷，避免盲目重写 24 action；代码成本当前为 0，后续测试成本预计中等。无新增 Android polling/timer/thread/wake lock/socket。Production runtime 继续冻结。
- **状态：WP4-B 第一轮只读审查完成；动态测试与是否实施仍待下一阶段，未获 runtime 修改授权。**


## 1402. WP4-B P0 Python 故障注入测试与 Android 恢复测试首批（2027-01-02）

- Integration 基线：`ba93f145db80fbd649b6f9bb1451e5a52df1cabd`；Build #5081 对应该提交，完整 workflow 23 jobs success（APK build 按路径规则 skipped）。
- Python P0-A/B：新增 8 项 lifecycle/queue 故障注入测试；Build #5080 全量 Python 817 passed、4 skipped。P0-C：新增服务端提交后响应丢失、相同 `_queue_id` 重试测试；Build #5081 全量 Python 818 passed、4 skipped。新增 9 项均通过。
- P0-C 使用可控 socket 替身调用真实 `server2.handle_client()`，覆盖响应发送失败后的幂等重试；不等同真实 TCP 断线或 exactly-once 保证。
- Android P0-D 首批新增 `TrackingServiceCommandFeedbackRecoveryTest.java` 四项 Robolectric 测试：executing 重启转 uncertain、accepted 重启恢复 executed ID、retry_wait 可重试、旧 ACK 不删除较新状态；待下一轮 CI。
- Build #5081 双 AVD E4 双向 UDP、Android E4 Debug process/SQLite isolation、Windows/Linux 恢复与三节点模拟均 success；APK build skipped（测试/文档改动路径策略）。
- **成本/边界：** 本批 Python 与后续 Android 均仅测试；runtime 0 行，workflow 0 行，Production 0 行；无新增 polling/timer/常驻线程/wake lock/socket。Production runtime 继续冻结。
- **状态：** Python P0-A/B/C 已通过；Android P0-D 首批测试代码已新增，待 CI 验证。


## 1403. WP4-B P0 Android 恢复测试首批通过 Build #5082（2027-01-02）

- Integration tested SHA：`d64914b8e3b57019495c82541ce3926faf1b484b`；Build #5082 / workflow run `53270533259` 全部 jobs success。
- Android `testDebugUnitTest` success，包含 `TrackingServiceCommandFeedbackRecoveryTest` 首批四项；Debug APK 与 slim Release APK 均构建成功，单测报告 artifact（243 files）和 APK artifact 均上传。CI console 未显示全量 Android 单测数，故不填未经核验的计数。
- Python 全量 818 passed、4 skipped；Android E4 Debug process/SQLite isolation、双 AVD UDP topology smoke、Windows/Linux 恢复和其他既有验证 jobs success。
- 首批覆盖 executing→uncertain、accepted restart no redispatch/executed-ID repair、retry_wait retryability、stale receipt protection。仅验证状态恢复，不构成 exactly-once 证明；P0-D 剩余崩溃窗口与 P1 action replay matrix 未关闭。
- **成本/边界：** runtime 0 行、workflow 0 行、Production 0 行；无新增 polling/timer/常驻线程/wake lock/socket。Production runtime 继续冻结。
- **状态：** WP4-B P0-A/B/C Python 与 P0-D Android 首批四项均通过 CI；下一步继续剩余 P0-D 高价值窗口的测试设计/实施，仍以 test-only 为先。


## 1404. WP4-B Android D7 通过；Build #5083 双 AVD 拓扑预检阻塞（2027-01-02）

- Integration tested SHA：`52d2d9aabd4b1898e1a4cc9ef129fbae4b507fe3`；Build #5083 / run `53273550717`。
- 新增 Android D7 `feedbackSurvivesRestartAndOnlyExplicitServerReceiptClearsIt`：feedback 跨服务重启保留；未确认 receipt 不清理；明确 `feedback_accepted=1` 才回收对应 snapshot。完整 Android XML 报告核验 117 suites、800 tests、0 skipped、0 failures、0 errors；`TrackingServiceCommandFeedbackRecoveryTest` 5/5。Debug 与 slim Release APK 均成功。
- Python 818 passed、4 skipped；Android E4 Debug process/SQLite isolation 与其余 Windows/Linux 验证 jobs success。
- Workflow 24 jobs：23 success、1 failure。唯一失败为 Android E4 双 AVD direct UDP topology smoke：两个独立 API30 AVD 均取得 `wlan0=10.0.2.16`，在拓扑预检阶段失败，未进入应用 UDP echo。Netsim 记录两个 WIFI emulator 设备已注册并存在无线帧交换；当前证据偏向 AVD 地址分配/拓扑初始化，不构成应用 UDP 缺陷证明。诊断 artifact `e4-dual-avd-network-diagnostics`。
- 不修改 workflow/CI 规避该失败；后续单独调查拓扑并重跑。Android 单测与 APK job 均成功。
- 成本/边界：新增测试约 42 行；runtime 0 行、workflow 0 行、Production 0 行；无新增 polling/timer/常驻线程/wake lock/socket。Production runtime 继续冻结。
- 状态：Android P0-D 已通过 D2/D4/D6/D7/D8 五项；D1/D3/D5 仍待测试。WP4-B 整体未闭合。


## 1405. WP4-B Android D1/D3/D5 覆盖复核（2027-01-02）

- Integration 测试提交：`603f1ce740b85bbfd0a6f292377bd7201d0e65c2`；新增 D1、D5 两项 Robolectric 测试，等待 CI。
- D1：`received` 跨 Service 重启后仍可进入 dispatch attempt；用无副作用 unsupported action 验证门控，结果为 retry_wait，不误标 executed。
- D3：dispatch 前先持久化 executing、dispatch 后才写 accepted；副作用触发后/accepted 前崩溃的持久状态与 D2 相同，现有 executing→uncertain/no-replay 用例覆盖状态保护；不声称无副作用夹具证明了副作用确已发生。
- D5：新增 accepted feedback + executed ID 均已持久化时，重启重收相同命令仍不重复分发；补足原 D4 的 accepted 已保存但 executed ID 缺失场景。
- Android P0-D 当前直接覆盖 D1/D2/D4/D5/D6/D7/D8；D3 的恢复状态保护并入 D2，实际副作用发生无法由当前安全夹具验证。新增两项待 CI。
- 成本/边界：新增测试约 50 行；runtime 0 行、workflow 0 行、Production 0 行；无新增 polling/timer/常驻线程/wake lock/socket。双 AVD 拓扑问题继续独立调查；WP4-B 未闭合。


## 1406. WP4-B D1/D5 与 Build #5084 验证闭合（2027-01-02）

- Integration 测试提交：`603f1ce740b85bbfd0a6f292377bd7201d0e65c2`；Build #5084 / run `53274677606` 最终所有 jobs success。
- Android 首次单测 802 项中仅既有 FileLogger 内存估算队列用例在第 246 行失败；D1/D5 未失败。仅重跑失败的 Android build job `164985353699`，重跑后 `:app:testDebugUnitTest`、Debug APK、slim Release APK 均 success。未改源码、workflow 或 CI 配置。首次 FileLogger 失败未复现，根因未确定，不视为代码修复。
- D1 received 重启后仍允许 dispatch attempt、D5 accepted + executed ID 已持久化后重启/重收不重复 dispatch 均通过；Android 单测报告 artifact `18456203258`、APK artifact `18457290068` 已上传。
- 双 AVD direct UDP topology smoke 本轮 success，前次 wlan0 同 IP 的拓扑预检失败未复现；Android E4 Debug process/SQLite isolation、Python、Windows/Linux 验证 jobs 均 success。
- 成本/边界：测试与文档更新；runtime 0 行、workflow 0 行、Production 0 行；无新增 polling/timer/常驻线程/wake lock/socket。没有触碰密钥启用。
- **状态：**D1/D5 通过，P0-D 当前自动化覆盖通过 Build #5084；WP4-B 整体仍未闭合。D3 的真实副作用发生事实、24 action 跨通道重放语义及 WP4 P1 双通道/陪护反馈仍需按原范围继续。


## 1407. WP4-B P1-A 最小测试接缝与双向重放测试（隔离测试分支，2027-01-02）

- 新建测试分支 `test/wp4b-cross-channel-replay-20270102`，精确从 Integration `97f51e3de62b359820e9bfa1ecab7ab3182071b7` 创建；当前不合并回 Integration。
- 新增 per-Service `CrossChannelCommandExecutor` 测试接缝，仅覆盖 `play_alarm`、`test_low_battery`、`upload_log`、`locate_once`、`scan_wifi`。UDP 仍使用 `type|UDP` key；HTTP 仍由 `parseResponse()` 使用 `type|HTTP|cmdId` key；未修复或统一跨通道去重。
- 新增 `TrackingServiceCrossChannelReplayTest.java` 两项测试，分别覆盖 UDP→HTTP、HTTP→UDP，五类动作均由 fake executor 计数，不触发真实警报、短信、上传、定位或 Wi-Fi 扫描。HTTP 走实际 pending command/feedback 处理路径；UDP 测试调用接收分支实际使用的提取分发入口，但不模拟 UDP socket 收包/认证。
- 代码成本：`TrackingService.java` 约 +80/-45 行；新测试约 143 行；无新增第三方依赖。属于局部 runtime 测试接缝，不是最终行为修复。
- 验证阻塞：当前 `build.yml` push 分支 allowlist 不包含此新分支；本轮未修改 workflow。可用 GitHub Actions 接口没有 workflow_dispatch 调用能力；本地 clone 因执行环境无法解析 github.com 失败。故尚无构建/测试结果，不能宣布 P1-A 通过。
- 无新增 polling/timer/常驻线程/wake lock/socket；Production 和 Integration 分支均未修改；secrets 仍禁用。
- **状态：**P1-A 最小接缝与测试已提交至隔离测试分支，等待可用的 CI 验证路径；P1-A 未闭合，P1-B/C/D 未开始。


## 1408. WP4-B P1-A 双向重放测试通过 Build #5085（2027-01-02）

- 测试分支：`test/wp4b-cross-channel-replay-20270102`；经用户明确同意，在该分支现有 `build.yml` push allowlist 中仅增加本分支一行，提交 `552e856eedbd696826f3e4bc3356057a0dec0d67`。未修改其他 workflow 或工作流逻辑。
- Build #5085 / run `53278607355`：24/24 jobs success。包括 Android E4 双 AVD direct UDP topology smoke、Android E4 Debug process/SQLite isolation、Python、Windows/Linux 进程与恢复测试，以及 Android build。
- Android XML 报告 artifact `18457797786` 已下载并解析：804 tests、0 failures、0 errors、0 skipped。新增 `TrackingServiceCrossChannelReplayTest` 为 2/2 通过，分别覆盖 UDP→HTTP 与 HTTP→UDP，五类 P1-A 动作均纳入计数。Debug APK 与 slim Release APK 均构建成功，APK artifact `18457797788`。
- 结果证明当前五类动作在两种跨通道顺序下会分别进入 UDP/HTTP 执行入口，反映现有独立去重命名空间；这是行为表征测试，不是修复。未模拟 UDP socket 收包/认证，未证明真实副作用完成，不构成 exactly-once 证明。
- 成本/边界：只在隔离测试分支增加一行 push allowlist；无其他 workflow 逻辑变化、无新依赖、无新增 polling/timer/worker/wake lock/socket。Integration 与 Production 未修改；secrets 继续禁用。
- **状态：**P1-A 测试接缝与双向行为表征通过完整 CI；P1-A 跨通道重复执行风险仍未修复，后续需要单独设计最小行为修复并审批。P1-B/C/D 未开始，WP4-B 整体未闭合。


## 1409. WP4-B P1-B 陪护/媒体跨通道只读审计（2027-01-02）

- UDP 与 HTTP 最终均调用 CompanionModule.handleUdp()。媒体推送存在进程内 8 秒同 URL 去重：不区分通道、不区分 HTTP command ID；不同 URL 可立即进入；同 URL 超过 8 秒可再次进入。它不是持久化或命令级幂等。
- companion_on/off 没有同类去重；off 会提交关闭状态并触发 cleanup 广播。由于 AUTO_ARM_ON_PUSH=true，关闭后收到 push 又会自动开启。这是当前显式行为，不能未经产品审批擅自改变。
- HTTP 对陪护命令调用 void handler 后直接返回 true；空 payload 会跳过 handler 但仍返回 true；非法/非 HTTP(S) URL 在 CompanionModule 内拒绝，但 HTTP 层仍报告入口处理成功。因此 accepted/feedback 不等于媒体成功渲染。
- 管理端 UI 识别 RTMP/RTSP/SRT/WS/HLS 等协议，但 Android CompanionModule 只接受 HTTP/HTTPS，存在协议兼容性差异；本轮不扩展协议。
- Activity 启动请求、Activity 实际可见、媒体渲染完成是三个不同阶段。自动化应使用 fake launcher/clock/state seam，不启动真实 Activity、WebView、VideoView、MediaPlayer、网络或媒体流。
- 现有 CompanionModule 为 static/void、静态 URL 窗口、内置 Handler，没有注入式 launcher/clock 接缝，也没有 Companion 专项测试类。当前只完成只读审计与测试矩阵设计，未改 P1-B runtime/test。
- 成本/边界：只读源码 + 文档；runtime 0 行、测试 0 行、workflow 0 行、Production 0 行；无新增资源成本。
- 状态：P1-B 关键语义与兼容风险已明确；下一步需先审批一个最小测试接缝，再实现安全的双向测试。P1-B 尚未实施或闭合。


## 1410. WP4-B P1-B 陪护/媒体测试接缝与自动化表征（测试分支，2027-01-02）

- 分支：`test/wp4b-cross-channel-replay-20270102`。新增 `CompanionModule.DisplayTestHooks`，仅注入时钟与展示启动请求；生产默认仍调用系统时钟和原 Activity 启动实现。没有更改去重策略、消息格式、插件开关或媒体协议。
- 新增 `CompanionModuleReplayTest.java`，覆盖 UDP→HTTP、HTTP→UDP 的 8 秒同 URL 抑制；8 秒边界重新放行；窗口内不同 URL 放行；不同 HTTP command ID 不绕过 URL 去重；companion_on/off 与 off→push 自动上膛；空 payload/RTSP unsupported URL 的 HTTP accepted/no-op；photo/video/audio/web 类型映射。
- HTTP 用例经真实 `TrackingService.parseResponse()` pending-command 路径；UDP 用例直接进入 `CompanionModule.handleUdp()`，不覆盖 socket 收包/认证。Fake launcher 只记录启动请求，不启动 Activity/WebView/VideoView/MediaPlayer，不访问网络或媒体流；不证明 Activity 可见或媒体渲染完成。
- 明确保留 8 秒进程内 URL-only 去重及 `AUTO_ARM_ON_PUSH=true`；管理端支持而 Android 不支持的 RTSP 等协议仍不扩展。HTTP accepted 仍只表示入口处理，不代表展示成功。
- 成本：runtime 测试接缝约 20 行；新增 Robolectric 测试约 230 行；无新依赖。无新增 timer/polling/worker/wake lock/socket/常驻资源。此批不修改 workflow；复用此前已授权的测试分支 CI allowlist。Integration 与 Production 未修改。
- **状态：**P1-B 测试接缝与行为表征已提交，等待完整 CI；不代表跨通道行为修复，也不代表真实渲染闭环。P1-B/P1 整体尚未闭合。


## 1411. WP4-B P1-B 自动化测试与完整 CI 验收通过（2027-01-02）

- 测试分支：`test/wp4b-cross-channel-replay-20270102`；测试提交 `b4303f2e8492b40c6406e3065524100e71489be8`；Build #5087 / run `53282621203`，**24/24 jobs 全部成功**。
- Android 单测报告 artifact `18460156482`：119 suites、811 tests、0 failed、0 errors、0 skipped；新增 `CompanionModuleReplayTest` 7/7 全部通过。Debug 与 Slim Release APK 均构建成功，artifact `18459109050`。
- E4 Dual-AVD direct UDP topology smoke、E4 Debug process/SQLite isolation、Python 全量、Windows/Linux 恢复与进程验证 jobs 均成功。
- 较早 seam-only Build #5086（run `53282557237`）有 1 项既有 `TrackingServiceAuthenticatedAckUdpIntegrationTest.longFragmentMessageArrivesThroughRealUdpIngressAndCommitsInboxBeforeFinalAck` 在第 213 行失败；最终含 P1-B 新测试的 #5087 全量 Android 单测 811 项零失败。未修改该独立用例或相关 runtime。
- **结论：**P1-B 测试接缝及 7 项行为表征已通过完整 CI。验证范围不包括 UDP socket 收包/认证、Activity 可见性、真实媒体渲染、持久化命令级幂等或 exactly-once。8 秒 URL-only 去重及 AUTO_ARM_ON_PUSH 行为保持原样。
- 成本：新增局部 runtime seam 约 20 行、Robolectric 测试约 230 行；无依赖增加，无 polling/timer/worker/wake lock/socket/常驻资源。无额外 workflow 修改；此前授权的 test-branch allowlist 保持不变。Integration 与 Production 未修改。
- **状态：P1-B 测试接缝与自动化验证闭合；P1-B 行为修复/真实渲染可观测性仍未闭合，WP4-B/P1 整体未闭合。**


## 1412. WP4-B P1-C force_report / restart_udp 只读审查（2027-01-02）

- 范围：测试分支 `test/wp4b-cross-channel-replay-20270102`；只读检查 Android `TrackingService.java` 与服务端 `server2.py`。本轮 runtime 0 行、test 0 行、workflow 0 行、依赖 0、常驻资源 0。
- 服务端 `enqueue_command()` 对同一设备、action、payload 的待执行行复用 command ID 并刷新时间；管理端 `/api/control` 先入 HTTP 队列，再走 UDP 快速下发。离线检测器则在一次离线告警转换时分别入队 force_report 与 restart_udp。
- **force_report：**UDP 使用 `force_report|UDP` + 60 秒去重；HTTP 使用 `force_report|HTTP|<commandId>`，不共享 key。HTTP dispatch 直接调用 `sendReport(true,true)`。同一次管理操作可能由 UDP 和 HTTP fallback 分别进入上报路径；同 command ID 的 HTTP 重试另有 executed-ID/feedback 保护，不同 command ID 则是不同 key。
- **restart_udp：**UDP 仅写 `recentExecutions["restart_udp"]` 后 break 退出当前 listener receive loop；完整源码未找到该 marker 的读取点，因此不是有效去重。其 finally 路径退役当前 listener 并通常进入 retry/backoff。HTTP 则调用 `requestRescueListenerRestart()`，经 `lanPathReconcileLock`、主 listener 退役、`lanSocketGeneration` 递增、secondary reconcile、旧 socket close/必要时 trigger startup，旧 listener 检测代际变化后立即 handoff。两条路径语义不同。
- 单次管理操作可能造成 UDP loop exit/retry，随后 HTTP fallback 又请求显式 generation restart；是否两者都发生取决于报告与命令拉取时序，不能宣称每次必然双重重启。
- 安全测试建议：报告入口 fake counter、listener 生命周期 fake/纯决策 helper；覆盖双通道顺序、重复 UDP、同/不同 HTTP ID。禁止真实报告网络请求、真实 socket bind/close、真实 listener worker；accepted 只证明入口接受，不证明 server 已收到后续报告或新 listener READY/收包。
- **状态：**P1-C 只读审查与文档已记录；测试接缝和表征测试待单独批准，行为修复及真实报告/监听器结果闭环未完成。无 Integration/Production 变更。

## 1413. WP4-B P1-C 自动化表征测试与完整 CI 验收（2027-01-02）

- **分支/范围：** `test/wp4b-cross-channel-replay-20270102`；用户已明确批准 P1-C 最小测试接缝和自动化测试。未改 Integration、Production；未修改 workflow。
- **force_report：** fake-backed 测试覆盖 UDP/HTTP 两种顺序、相同 HTTP command ID 重试及新 command ID。测试只观察 report-entry 调用，不发真实网络报告。
- **restart_udp：** fake-backed 测试覆盖 UDP marker/receive-loop 退出意图、HTTP generation restart 请求及重复/跨通道情形；不 bind/close 真实 socket，不启动 listener worker。
- **测试结果：** 本轮新增 `TrackingServiceP1CReplayTest` 5/5；同一轮全量测试也通过既有 `TrackingServiceCrossChannelReplayTest` 2/2、`TrackingServiceListenerLifecycleSeamTest` 23/23。完整 Android XML 120 suites / 816 tests、0 failures、0 errors、0 skipped。
- **CI：** Actions #5090 / Run ID `53284450876`，24/24 jobs success；`testDebugUnitTest`、Debug APK、Slim Release APK 成功；Python 全量、Windows/Linux、E4 双 AVD direct UDP topology smoke、Android E4 process/SQLite isolation 均成功。
- **接缝兼容校正：** 首轮发现 Python 静态契约检查要求保留 HTTP `requestRescueListenerRestart("restart_udp")` 直接调用形式。最终默认生产路径保留该直接调用，仅在显式注入 fake 时走测试替身；未放宽或删除静态检查。
- **代码成本/能耗：** 仅窄范围测试接缝与 fake-backed tests；新增依赖 0、定时器/轮询/线程/wakelock/socket/网络副作用 0、常驻资源 0、workflow 改动 0。默认运行路径不改变。
- **边界与状态：** P1-C 自动化表征测试 CLOSED（仅测试分支）。双通道重复风险的行为修复、实际 report server receipt、restart 后 listener READY/收包仍 OPEN；不能据此宣称 exactly-once。P1 overall 与 WP4-B overall 仍 OPEN。



## 1414. WP4-B P1-D 状态设置与 payload 兼容性只读审查（2027-01-02）

- **范围：**仅在隔离测试分支只读检查 Android `TrackingService.java` 与 server2 `/api/control`、`enqueue_command()`；本轮 runtime 0 行、test 0 行、workflow 0 行、依赖 0、常驻资源 0。
- **下发顺序：**server2 对受支持 action 先入 HTTP 队列，再尝试 UDP 快速下发；payload 未做 action-specific 类型校验。队列仅将 Python `None` 规范为空字符串，其他类型保留；UDP 信令通过 Python 字符串插值生成，因此 JSON null/非字符串可能与 HTTP payload 表示不同。
- **change_server：**UDP 的 `saveNewServerUrl()` 内部拒绝非法 URL 后，调用方仍会重置失败计数、触发 report 并退出当前 listener receive loop；HTTP 先校验 URL，非法时直接返回 false。UDP 去重 key 为 action-only 的 `change_server|UDP`，60 秒内不同 URL 也可能互相抑制；HTTP 按 command ID 去重。
- **change_config：**UDP 直接进入 `handleUpdateConfigUrl()`；即使保存 helper 拒绝非法 URL，helper 后续仍会重置 fetch 时间并调用 `fetchRemoteConfig()`。HTTP 先校验并拒绝非法/空 URL。UDP 未发现对应 dedup gate。
- **payload 差异：**UDP 对 `set_sms_num`、`set_cloud_log`、`elder_mode`、`custom_msg` 做 trim；HTTP 的 `set_sms_num` 原样保存且空值不更新，`set_cloud_log` 与 `elder_mode` 不 trim。空值/空白/带空格输入可能出现跨通道状态或内容差异。常规 server2 elder_mode 空 payload 会带第三段分隔符并设为 false；只有不带第三段的裸 UDP 帧才走 legacy toggle。
- **custom_msg：**UDP trim 后按内容去重，HTTP 按原始 payload 去重且空内容 accepted no-op；UDP 空内容仍可能进入 `showFloatingMessage()`。该方法还写历史并调用 server sync，重复入口不只是重复显示。
- **固定状态操作：**`clear_history` 与 `clear_chat` 清理不同存储（`msg_history` 与 `chat_history`）；`lock_chat`/`unlock_chat` 是绝对 bool 设置。UDP 写入的 recent-execution marker 未发现对应读取 gate；重复同动作最终状态幂等但可能重复通知，lock/unlock 相反动作仍按最后实际执行顺序决定状态。UDP 另有 Toast，HTTP 没有。
- **测试可行性：**HTTP 可沿用 Robolectric 调用私有 `parseResponse(JSONObject)`；纯 SharedPreferences helper 可反射验证。当前没有覆盖这些 P1-D action 的通用 UDP dispatcher seam，也未发现 report/config fetch/display fake；UDP 解析内嵌 listener receive loop。现有 UDP integration harness 使用 DatagramSocket，不符合本轮不新增 socket/worker 副作用的边界。若要验证完整 UDP 分发，需另行批准窄范围 dispatcher/fake seam。
- **建议测试矩阵：**双通道顺序、同/新 HTTP command ID、合法/非法 URL、60 秒内相同/不同 server URL、空/空白/null/非字符串 payload、elder_mode 显式空字段与裸帧、custom_msg 空白归一化、两类历史存储隔离、lock/unlock 顺序。chat_msg 继续保持 LAN v2 专用路径；先表征旧行为，不顺带改兼容语义。
- **状态：**P1-D 只读审查与测试可行性已记录；尚未实施测试接缝或测试，等待用户明确批准。WP4-B/P1 整体仍未闭合。
