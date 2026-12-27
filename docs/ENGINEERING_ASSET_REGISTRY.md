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

## 15. LAN fallback 测试夹具生命周期隔离经验（2026-12-24）

- **资产 ID：** `EXP-ANDROID-TEST-LIFECYCLE-001`。
- **主记录：** `docs/WORKSTREAM_REGISTER.md` §21（`BATCH-LAN-FALLBACK-FIXTURE-2026-12-24-01`）。
- **类别：** 项目实施资产 / Android Robolectric 集成测试方法 / CI 实践证据。
- **来源提交：** 测试修正 `897e064fa2981bd395494c821c923a3812d61b3e`；本次文档登记提交见集成分支历史。
- **适用问题模式：** 测试创建真实 Android Service 后，立即安装合成网络 Path、Listener 或 Route 夹具；Service 启动线程、NetworkCallback、主 Looper 回调和真实 Listener reconciliation 仍可能异步运行，导致测试夹具被真实生命周期清理/覆盖。
- **复用方法：** 在安装合成夹具前，建立明确的 startup completion barrier；注销测试 Service 的真实 NetworkCallbacks；drain 主 Looper；停止并 join 真实 Listener workers；清理测试不覆盖的 startup retry callbacks；断言真实 Listener Runtime 已 quiescent。然后再安装合成 Path/Route，并保持真实发送入口与故障注入链不变。
- **安全不变量：** 该方法只隔离测试夹具，不允许放宽生产 Listener Lease、Generation、RouteBinding 或实际发送最终门禁；不得通过直接调用 fallback helper 替代真实发送入口。
- **适用边界：** 仅适用于经源码确认存在相同异步 Service startup/真实 Listener 夹具竞争的测试；不能机械复制到所有 Robolectric 测试。宽范围 Handler 清理仅在明确不测试 startup callbacks 且夹具安装前使用时可接受；优先按 callback token/runnable 精确清理。
- **验证状态：** Device Finder 集成分支两轮 Android unit-test CI（602/602；目标测试类 11/11）及 E4 双 AVD UDP gate 已通过；实体设备/OEM/真实无线网络尚未验证。
- **跨项目状态：** `CANDIDATE_REUSABLE_PATTERN / NOT_INDEPENDENTLY_VALIDATED`。其他项目采用前须映射其 Service lifecycle、callback 注册、worker 归属和测试 runner 语义，并独立验证；本项目的反射字段名和具体清理顺序不可直接视为跨项目标准。
- **维护要求：** 后续若 Service startup 或 Listener Runtime 结构变化，复核本方法的线程/回调清理完整性；新增同类测试时先搜索并复用已验证 helper，避免复制出多个互不一致的 quiescence 实现。



## 16. Android Service测试启动隔离与E4多进程保活隔离

- **资产 ID：** `EXP-ANDROID-TEST-LIFECYCLE-002`。
- **主记录：** `docs/WORKSTREAM_REGISTER.md` §22（`BATCH-ANDROID-STARTUP-ISOLATION-2026-12-24-02`）。
- **类别：** Android Robolectric测试方法、Debug多进程测试夹具、CI故障诊断与修复证据。
- **来源提交：** `cc2e04c1b77323cd46a99f15a7caccd2ccb51883`、`fbe4674c87a39fdf9b041d8cdf4e8990df9e9d69`、`0e567537e4589f1617a088c3d87b9563e1d84d93`、`f75972db5e152c2e1691755fbeef9d6008c02568`。
- **适用问题模式 A — Robolectric Service startup竞争：** 测试创建真实 Service 后立即安装合成 Path/Lease/Route，可能与异步 startup worker、NetworkCallbacks、主 Looper 回调和真实 Listener reconciliation 竞争。
- **复用方法 A：** 安装合成夹具前，等待 startup worker 到终态；按测试目标注销/清理真实 callbacks；drain主Looper；停止并join真实Listener owner；断言真实Runtime已quiescent。若测试目的是验证 callback handler 本身，不能将 `serviceDestroyed=true` 作为简单的startup关闭手段，因为这可能让真实callback handler提前返回。应仅停止startup worker，并保持Service active；若测试仅验证直接注册/撤销而不覆盖handler执行，才可按对应测试语义决定是否禁用startup。
- **适用问题模式 B — 多进程测试继承生产Service副作用：** Debug测试服务若继承真实TrackingService并运行在独立进程，生产Service startup注册的AlarmManager/JobScheduler任务可能启动默认进程的另一个TrackingService。多个进程的Listener会竞争相同UDP端口，导致分片被不同进程消费、ACK位图不完整或Inbox无法提交。
- **复用方法 B：** 对只用于多进程协议/数据库隔离的Debug测试服务，明确禁止不属于该测试角色的包级保活任务/闹钟；优先在Debug测试适配层隔离，不修改生产Listener、ACK或Lease逻辑。测试诊断应记录端口socket owner、进程名/PID、Recv-Q、JobScheduler启动动作和每进程Listener线程状态。
- **本项目已验证修正：** `E4ProcessProbeService` 在Debug source set中屏蔽AlarmManager与JobScheduler；未改变生产TrackingService默认保活行为。修正前Gate1失败快照发现默认进程与`:e4_remote`同时绑定UDP 8888，且默认进程由`ACTION_JOB_WAKE_UP`启动；修正后Gate1双AVD成功，两条2700字符消息均9/9 fragment ACK并提交Inbox。
- **安全不变量：** 不得放宽Listener Lease、Path Generation、RouteBinding或ACK最终接收门禁；不以直接调用fallback helper替代真实入口；不将测试夹具缺陷误判为生产运行时缺陷，也不将测试环境修复宣称为真实设备/OEM验证。
- **验证状态：** Device Finder项目内已验证：最终Build Run #4531（602/602，93 suites，0 failures/errors/skipped）与E4 Gate1 Run #45（双AVD生产UDP交付成功）。实体设备及真实无线环境未验证。
- **跨项目状态：** `CANDIDATE_REUSABLE_PATTERN / NOT_INDEPENDENTLY_VALIDATED`。其他项目采用前必须映射其Application/Service进程、系统Job/Alarm作用域、socket共享语义和测试runner进程模型，并在目标项目独立验证；本项目具体类名、反射字段和Android进程配置不可直接照搬。
- **维护要求：** 每次修改TrackingService启动、副作用调度、E4多进程服务或UDP Listener注册时，复核本资产的隔离条件与诊断断言；若测试服务未来需要覆盖保活行为，应单独建立明确的测试场景，不得让所有E4角色默认继承生产保活任务。

## 17. Primary Listener UDP Loop测试的startup quiescence与销毁屏障（2026-12-24）

- **资产 ID：** `EXP-ANDROID-TEST-LIFECYCLE-003`。
- **主记录：** `docs/WORKSTREAM_REGISTER.md` §23（`BATCH-ANDROID-STARTUP-ISOLATION-2026-12-24-03`）。
- **类别：** Android Robolectric集成测试方法、Service/Listener生命周期验收、CI回归证据。
- **来源提交：** `ae4f919bcdf99696b5d2f5e72356af53566606e5`、`54a4f15776cd7c70b80461f16b04c51616dcd919`、`3fde8c01d0a5442df39aeaa5ade1374f73d8234e`。
- **适用问题模式：** 测试通过观察 Socket 非空或 running flag 变化，推断 Service startup 已完成；但 startup thread、NetworkCallback、Looper callback 和 Listener reconciliation 仍可能并行执行。测试销毁时若只调用 ServiceController.destroy()，没有检查 worker、Socket 和 Runtime instance 的最终状态，也不能证明资源已真正退出。
- **复用方法：** 在合成 Path/Lease 安装前，明确等待 startup thread 终止并断言不存活；按测试语义注销真实 NetworkCallbacks；drain主Looper；清除会重建Listener的Plan；关闭真实 ingress Socket并join所有归属worker；清理startup Handler callbacks后断言Runtime quiescent。测试再通过生产入口建立被测Listener。teardown应在destroy前捕获资源引用，并在destroy后分别验证worker终止、Socket关闭和Runtime instance清空。
- **安全不变量：** 不以 Listener“出现”替代 startup“终止”；不以 Socket close 替代 worker join；不以 Service destroy 返回替代资源终态检查。真实 UDP receive loop、ACK入口、Lease/Generation 校验应继续作为被测路径，不通过测试专用入口绕过。
- **回调测试特别约束：** 如果测试目标是验证 callback handler，不得用 `serviceDestroyed=true` 简化startup隔离，因为它可能使真实handler提前返回。应停止startup worker但保持Service active，并验证callback handler仍执行。
- **本项目验证状态：** 最终 Build Run #4534（10/10 Jobs success；93 suites、602 tests、0 failures/errors/skipped；目标类2/2）和 E4 Gate 1 Run #48（双AVD生产UDP交付成功）通过。中间Build #4532/#4533 的变量重名编译失败及 E4 #46 最终ACK未结算均在主记录保留；#47/#48 后续E4成功不覆盖首次失败。
- **跨项目状态：** `CANDIDATE_REUSABLE_PATTERN / NOT_INDEPENDENTLY_VALIDATED`。其他项目采用前必须映射 Service startup语义、callback所有权、Listener worker资源归属、Looper任务和 teardown生命周期；本项目具体字段名、反射方式和清理方法不可直接照搬。
- **维护要求：** Service启动顺序、NetworkCallback注册方式、Listener Runtime所有权或销毁顺序变化时，重新验证 startup barrier 与 teardown assertions。新建同类测试前先搜索并复用经验证的helper，避免复制多个不一致的清理流程。



## 18. 双实例 UDP 会话测试的资源所有权与异步关闭屏障

- **资产 ID：** `EXP-ANDROID-TEST-LIFECYCLE-004`。
- **主记录：** `docs/WORKSTREAM_REGISTER.md` §24（`BATCH-ANDROID-STARTUP-ISOLATION-2026-12-24-04`）。
- **类别：** Android Robolectric多Service集成测试、UDP/ACK资源所有权、异步Store关闭与CI验收证据。
- **来源提交：** `d43f10dd6d7603cc6fe1ee50a107912dbb309046`、`cc56f8d01b87e2b01cec25c54c17a82e453af1e4`、`dc761d842e189fc78c7870832ae7741229571eda`。
- **适用问题模式：** 多个真实 Service fixture异步启动时，只观察 Socket/running flag不足以证明 startup thread 已终止；Service destroy若异步关闭 Store，测试又直接关闭同一 Store/删除数据库，会造成关闭竞争。测试合成 Lease/Instance若没有生产 receive worker，也不能假设 worker-finally会替它撤销 Runtime注册。
- **复用方法：** 每个 Service独立等待 startup thread终止；按目标注销真实 callbacks、drain Looper、停止并join真实 Listener workers、清理startup callbacks，再安装测试夹具。teardown先让生产 Service destroy看到原始资源关系，等待异步 Store close完成，再处理没有生产worker负责回收的测试自有资源；Lease/Instance撤销必须与fixture持有对象精确匹配，并分别断言Runtime snapshot、Lease、Socket和数据库终态。
- **拓扑审计要求：** 不因测试名含“two instance”就声称两个完整独立生产 Listener。必须逐一记录真实生产 Listener、测试自有ACK Socket、合成primary、端口和资源owner。本项目 B-02 中 Receiver为真实生产UDP/8888 Listener；Sender ACK由测试自有UDP/8887 Socket接收；长消息路径把测试Socket合成安装为Service primary。
- **安全不变量：** 不提前撤销仍应由生产destroy路径处理的Lease；不宽泛删除其他owner资源；不以直接调用Store.close与生产异步关闭线程竞争；不放宽Lease/Generation/ACK断言，不绕过生产认证入口。
- **本项目验证状态：** Build Run #4537 10/10 Jobs success、93 suites/602 tests全通过、目标类2/2；E4 Gate1 Run #51 Attempt 2双AVD生产UDP交付成功（两条2700字符消息完整9/9 ACK并提交Receiver Inbox）。E4 Attempt 1失败、#4535/#4536中间失败和Maven Central HTTP 429均保留于主记录。真机/OEM/真实无线网络未验证。
- **跨项目状态：** `CANDIDATE_REUSABLE_PATTERN / NOT_INDEPENDENTLY_VALIDATED`。其他项目采用前必须映射其Service destroy/Store关闭模型、Socket/Lease/Instance owner、测试runner线程和真实生产入口；本项目反射字段与具体端口/类名不可直接照搬。
- **维护要求：** Store close实现、Listener Runtime owner模型、测试拓扑或Service teardown顺序变化时，重新验证等待屏障与精确资源撤销条件；新增多实例fixture前先复核已有资产，避免重复实现互不一致的关闭流程。


## 19. Android Lifecycle测试的线程终态断言与最小化修正（EXP-ANDROID-TEST-LIFECYCLE-005）

- **资产 ID：** `EXP-ANDROID-TEST-LIFECYCLE-005`。
- **主记录：** `docs/WORKSTREAM_REGISTER.md` §25（B-03）。
- **类别：** Android Robolectric Service生命周期测试、线程终态断言、CI验收证据。
- **来源提交：** `31006b1cae7e12c5fe3cfdd9808324a223c3d8b8`。
- **适用问题模式：** 测试调用 `interrupt()` 和有限时长 `join()` 后，没有断言线程已不存活；后续测试步骤可能在 startup worker仍运行时安装合成Path/Listener。类似地，Service destroy后仅观察worker的中断状态，或join注册线程但不检查 `isAlive()`，不能证明异步生命周期动作真正结束。
- **复用方法：** 对测试拥有的startup thread执行interrupt + 有界join + `assertFalse(isAlive())`；对destroy后应退出的Listener worker及临界区registration/release线程分别执行有界join和终态断言。helper只封装已经确认的线程所有权与终止语义，不替代callback注销、Looper drain、Socket关闭或Runtime snapshot断言。
- **设计原则：** 中断请求不等于线程终止；join返回也必须结合明确的终态断言。测试不能将瞬时flag、Socket状态或线程中断标志替代worker完成屏障。
- **适用边界：** 本项目B-03只修正 `TrackingServiceLifecycleTest` 已识别的startup与teardown断言缺口。该helper不是所有Android测试的通用清理模板；其他测试须先确认线程字段、资源owner、startup行为和测试拓扑。
- **安全不变量：** 不放宽生产Listener Lease、Path Generation、RouteBinding或ACK接收门禁；不修改生产运行时代码来满足测试；不通过跳过测试、缩短断言或直接调用内部helper掩盖生命周期问题。
- **本项目验证状态：** Build Run #4538 10/10 Jobs success；93 suites、602 tests、0 failures/errors/skipped；目标类14/14。E4 Gate1 #52 双AVD生产UDP交付通过，两条2700字符消息均9/9 fragment ACK并提交Receiver Inbox，`partialFragments=0`；AVD清理后无应用/Service/8887/8888 Socket残留。无重试、无本批CI失败。
- **跨项目状态：** `CANDIDATE_REUSABLE_PATTERN / NOT_INDEPENDENTLY_VALIDATED`。其他项目采用前必须映射其线程取消语义、join边界、Service teardown和资源所有权；本项目反射字段、类名与helper不可直接照搬。
- **维护要求：** 若Service startup/teardown线程模型变化，重新验证join超时和终态断言；新建测试前搜索既有helper，但只在生命周期语义一致时复用。


## 20. AVD 可选择验收平台资产（AVD-PLATFORM-001）

- **主记录：** `docs/repair-reviews/DEVICE_FINDER_AVD_VALIDATION_PLATFORM_20261227.md`。
- **类别：** Android AVD / Instrumentation / 双设备网络 / 生产调用链 / 网络切换 / 协议 ART / CI orchestration。
- **状态：** `DESIGN_BASELINED / PHASE_B_AUDIT_COMPLETE / PHASE_C_CI_VERIFIED / PHASE_E_E1_COMPLETE / E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_EMULATOR_ETHERNET_SERVICE_ABSENT / NETWORK_BINDING_NOT_TESTED`（Phase C：Integration SHA `48de1240eec81edbe5c52e71f1bc73d5b7d696ca`；Phase E E1：tested SHA `beaf43c7b7db87b05891f254106b78239eb165ea`，E4 Run #52108676040 SUCCESS，artifact #17976680275）。
- **现有代码资产：** `e4-gate1-dual-avd.yml`、`E4DualAvdUdpTopologySmokeTest`、`E4DualAvdProductionDeliveryTest`、`E4NetworkSwitchIntegrationTest`、`E4IndependentProcessIsolationTest`、`U01ArtProtocolVectorTest`、`E4CrossProcessSessionHarness` 与 E4 Debug process services。
- **复用原则：** 场景模块可选组合；Host AVD lifecycle、bounded ADB、Guest snapshot、diagnostic/artifact、phase timing 和 cleanup 只维护一份；先证明重复再抽取共享 helper；不做重量级动态插件系统。
- **证据边界：** U01 API30/API35 已通过；E4 G0/G1/N1/N2 full profile 已通过。G1 的 `skipRouteBinding` 仅清空 Harness 预置状态，场景内部会自然发现并提交单 Wi-Fi Peer×Path RouteBinding；Sender ACK ingress 仍由 Harness Socket 承担。E1 证明当前 AVD 的 Wi-Fi/Cellular Network 虽不同但共享重叠子网且 Cellular eth0 地址跨 Guest 重复，因此 E2 双 Network Path A→B 在当前拓扑阻塞；OEM/真实无线/功耗未覆盖，详见主记录 §15。
- **维护触发：** workflow/AVD image/API/runner变化、场景新增/废弃、U01状态变化、测试逃逸或cleanup策略变化时复核。


### Phase C CI evidence (2026-12-27)

- E4 full: Run #52106613365 SUCCESS (G0/G1/N1/N2).
- U01 ART: Run #52106613462 SUCCESS (API30 + API35, three cases each).
- Build/regression: Run #52106613405 SUCCESS (720 unit tests, 0 failures/errors/skips; dual-AVD topology and process/SQLite isolation pass).
- Phase D only when a second real Host workflow consumer justifies shared helper extraction. Phase E E1 is complete; QEMU2 -net-tap + isolated Host bridge/netns is a static PoC candidate; E2 remains pending Host TUN/CAP_NET_ADMIN and Guest dual-Network runtime proof. Phase F broader ART/API policy remains separate.

- **Phase E E2 update (2026-12-27):** Dual TAP PoC Run #52117792364 FAILED. Guest kernel enumerated second `virtio-net-pci` as `eth1`, but Android 11 Emulator has no registered Ethernet service (`dumpsys ethernet: Can't find service: ethernet`); AOSP SystemServer intentionally skips Ethernet Service on Emulator. No second ETHERNET Network, app Network.bindSocket, UDP unicast, or broadcast evidence. Main record §15.6; Workstream Register §1327. Next candidate is read-only feasibility audit of an API30 Automotive/AOSP image that starts EthernetService while retaining Wi-Fi/Netsim; do not repeat MAC/DHCP tweaks on current image.


#### Phase E E2 API30 image feasibility audit (2026-12-27)

- AOSP Android 11 SystemServer skips EthernetService when `ro.kernel.qemu=1`; EthernetServiceImpl.start() is required to start EthernetTracker. API30 Automotive image availability does not prove the emulator guard is bypassed or that Wi-Fi/Netsim coexists with Ethernet Network.
- Decision: no dedicated Automotive image download/dual-Guest CI and no AOSP system-image build. If an API30 Automotive image is already available later, permit only a read-only preflight; stop if `dumpsys ethernet` has no service. A custom patched image is technically possible but its full platform/framework maintenance cost is not justified now. Hardware testing requires separate authorization.
- E2 remains `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_EMULATOR_ETHERNET_SERVICE_ABSENT / NETWORK_BINDING_NOT_TESTED`. The diagnostic workflow commit `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94` has no verified Actions run; no CI pass is claimed. Main evidence: AVD platform review §15.7; Workstream Register §1328.


#### Phase E E2 API30 Ethernet source-analysis correction (2026-12-27)

- Supersedes the earlier claim that the exact Android 11.0.0_r5 SystemServer skips EthernetService due to `ro.kernel.qemu`. The exact tag starts EthernetService only when `FEATURE_ETHERNET || FEATURE_USB_HOST`; the emulator guard exists in a different AOSP snapshot not yet tied to the current Google APIs API30 image.
- A 2021 generic-car product overlay sets `config_ethernet_iface_regex=do_not_match` to prevent EthernetTracker from taking over Wi-Fi, but its inclusion in the official API30 Automotive image is unverified.
- Root cause remains unresolved among missing feature declaration, platform branch guard, and tracker regex. A cached Automotive image may receive one read-only preflight only: features, Ethernet service, regex/eth1 tracking, and coexistence with Wi-Fi/Netsim. Main record §15.8; Workstream §1329.
- Run #52119190746 / SHA `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94` was in progress when recorded; current workflow diagnostics do not explicitly include PackageManager features or regex. E2 remains `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_ETHERNET_SERVICE_OR_TRACKER_NOT_ADOPTING_ETH1 / NETWORK_BINDING_NOT_TESTED`.


#### Phase E E2 Run 9 terminal evidence and API30 diagnostic expansion (2026-12-27)

- Run #52119190746 FAILED (Job #161159870866); artifact #17979304272, 18,792 bytes, SHA256 `b0b3eba6ca85fade12eb6cecae0319ea7381879a190323662927bb5346881055`. eth1 exists in Guest kernel but counters 0/no IPv4; only WIFI wlan0 + CELLULAR eth0; no Ethernet service; no DHCP packets; pcap empty. No Network.bindSocket/UDP/broadcast reached.
- Cause not isolated because artifact lacks PackageManager feature list and effective Ethernet tracker regex. Workflow diagnostics expanded in commit `404960da9222df354fdae8987f53cb71f4feb419`; Run10 #52120060472 queued. See main record §15.9 / Workstream §1330.


#### Phase E E2 Run 10 root-cause narrowing (2026-12-27)

- Run #52120060472 FAILED; artifact #17979939112. Guest feature list lacks both `android.hardware.ethernet` and `android.hardware.usb.host`; `ro.kernel.qemu=1`; effective regex is default `eth\\d`; no overlays; Ethernet service absent. API30 SystemServer feature gate explains the missing service. Default regex matches eth0 and eth1, so test shim must narrow to eth1 before adding feature.
- Next: disposable AVD only, probe adb root/remount + standard Ethernet feature XML + fabricated eth1-only resource overlay, reboot and verify service/Network coexistence. Stop if any prerequisite fails. No complete AOSP build or Production changes. See main record §15.10 / Workstream §1331.
- Current E2: `E2_KERNEL_ETH1_PRESENT / API30_ETHERNET_AND_USB_HOST_FEATURES_ABSENT / DEFAULT_REGEX_ETH_DIGIT_MATCHES_ETH0_AND_ETH1 / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED`.


#### Phase E E2 disposable API30 feature/overlay shim attempt (2026-12-27)

- E2 workflow commit 3399412a235f83fdda2180a7848d3224f2886a41 adds disposable Guest-only adb root/remount, fabricated config_ethernet_iface_regex=eth1, standard Ethernet feature XML injection, reboot and preflight. Run11 #52121090811 queued; no result yet. See main record §15.11 / Workstream §1332.
- No app/runtime/Production/E4 changes; no full AOSP build, real-device, Armbian or deployment action.


#### Phase E E2 Run 11 overlay fabrication limitation (2026-12-27)

- Run #52121090811 FAILED; artifact #17980743894. adb root succeeds (uid=0), but API30 guest reports Unknown command: fabricate; no remount, feature injection or reboot was attempted.
- Next disposable-Guest-only route: prebuilt static RRO under /product/overlay plus standard Ethernet feature XML under /product/etc/permissions, subject to adb remount and overlay-load proof. Stop on failure; no full AOSP build. Main record §15.12 / Workstream §1333.


#### Phase E E2 Run12/13 static RRO and remount evidence (2026-12-27)

- Run12 #52121908993 and Run13 #52121935120 FAILED at adb remount. Static RRO build itself succeeded in Run13 (signed APK 8,526 bytes; unsigned 1,331 bytes), but AVD was not started with -writable-system, so scratch/OverlayFS remount failed. No system files were pushed.
- Run14 #52122484791 adds -writable-system and targets /system/overlay + /system/etc/permissions; pending. Main record §15.13 / Workstream §1334.


#### Phase E E2 Run14 writable-system remount sequencing

- Run14 #52122484791 FAILED because script wrote before reboot after adb remount. Important: remount itself succeeded and OverlayFS was configured for system/vendor/product/system_ext; output explicitly requested reboot. No files were pushed. Next sequence: remount → reboot → adb root/wait → push RRO+feature XML → reboot. Main record §15.14 / Workstream §1335.


#### Phase E E2 Run15 remount reboot sequencing fix

- Commit 3f19b5da16ac527bac726885613e0eace67b5e55 reboots after successful adb remount, then re-roots and writes RRO/feature XML, then reboots to load them. Run15 #52123008187 queued. Main record §15.15 / Workstream §1336.


#### Phase E E2 Run15 ADB reconnect failure after remount

- Run15 #52123008187 timed out waiting for emulator-5554 after reboot (300s); adb remount itself had successfully configured OverlayFS. No system files were pushed.
- Next use AOSP sequence: adb root → adb disable-verity → reboot/wait → adb root → adb remount → push files. Main record §15.16 / Workstream §1337.


#### Phase E E2 Run16 standard remount sequence

- Commit 2011bb5f6776efff16298bb4fd006c90077a54d3 changes to adb root → adb disable-verity → reboot/wait → adb root → adb remount → write RRO/feature XML. Run16 #52124231836 queued. Main record §15.17 / Workstream §1338.


#### Phase E E2 Run16 Guest reboot/ADB reconnect failure

- Run16 #52124231836 FAILED; adb disable-verity succeeded, but after reboot emulator-5554 did not return within 300s; no second remount or file injection. Last bounded attempt is adb remount -R; stop current API30 AVD injection route if ADB still fails. Main record §15.18 / Workstream §1339.


#### Phase E E2 Run17 remount -R reboot disconnect handling

- Run17 #52125388692 FAILED after adb remount -R successfully configured OverlayFS and printed rebooting device, then returned 255; script exited before wait-for-device. No files pushed.
- Commit 40dcb7f2d9291570ef51c6e40b15656912e317a3 tolerates nonzero only when rebooting device is explicitly logged, then requires reconnection and wait_boot. Run18 #52127650712 queued. Main record §15.18 / Workstream §1339.


#### Phase E E2 Run18：remount reboot 后 Guest ADB 仍未恢复（2026-12-27）

- Run18 #52127650712 / SHA 40dcb7f2d9291570ef51c6e40b15656912e317a3 FAILED；artifact #17983696906（19,413 bytes，SHA256 287da839c8e1602768af3df55cd3e2be2fca7f985de6d2958a1d524442d7f0e5）。
- adb remount -R 已配置 OverlayFS 并输出 rebooting device；脚本正确容忍 exit 255，但 wait-for-device 300 秒超时（exit 124）。Guest reboot 后状态未被证明；无文件 push、无 EthernetService/Network/bindSocket/UDP 测试；PCAP 0 packets。
- 最后一次低成本诊断 commit 6748fc3355ff2d4d194c0e475fa68c94ee254cdb 增加 adb reconnect 与一次 host ADB server restart。Run19 #52129050637 正在运行；若仍失败，停止当前 API30 AVD system injection 路线。主记录 §15.21 / Workstream §1341。
- Disposable CI only；无 app/runtime/Production/E4/真机/Armbian/部署改动，无常驻任务或能耗测量。


#### Phase E E2 Run19：ADB 恢复诊断终止 API30 system-injection 路线（2026-12-27）

- Run19 #52129050637 / SHA 6748fc3355ff2d4d194c0e475fa68c94ee254cdb FAILED；Job #161191326327；artifact #17983919598（19,521 bytes，ZIP SHA256 6314bb46f05f1f8f5165b84fd9c3abac8d305399e07d89e215528c5571a1eb3a）。
- Host TAP/namespace、API30 image、APK build、dual AVD create、static RRO build/sign 通过。Sender adb remount -R 配置 OverlayFS 并触发 reboot；adb reconnect device 未恢复；一次 host ADB server restart 后两台 Guest 均 offline；180s wait exit 124。
- cleanup 记录 tapdfe21 NO-CARRIER/state DOWN；tcpdump 0 packets，PCAP 空。无 Guest reboot 后验证、无 RRO/feature 注入、无 EthernetService/eth1 Network、无 Network.bindSocket 或 UDP 测试。
- **停止决策：** 最后一次低成本诊断已失败，停止当前 Google APIs API30 writable-system/remount/system-injection 路线；不继续 reboot/remount 变体，不进行完整 AOSP build。后续仅评估预置 Ethernet-capable image/platform，先验证 EthernetService + eth1 Network。主记录 §15.22 / Workstream §1342。
- Disposable CI only；无 app/runtime/Production/E4/真机/Armbian/部署改动，无手机常驻任务或能耗测量。


#### Phase E E2 后续候选：预置 Automotive images 的 EthernetService 静态审计（2026-12-27）

- Android 官方文档列出 API30/API32/API35 Automotive emulator images，但没有 EthernetService 或 TRANSPORT_ETHERNET 能力承诺。
- AOSP Android 11 源码存在 emulator 条件下跳过 EthernetService 的实现；另一个 mainline-extservices 分支按 FEATURE_ETHERNET/FEATURE_USB_HOST 启动。需按镜像对应源码分支核实，不得推断。
- 下一步仅静态检查预置镜像与 SystemServer/eth regex；若没有可验证的启动条件，不启动 CI。主记录 §15.23 / Workstream §1343。


#### Phase E E2 API32/API35 Automotive 预置镜像静态审计

- AOSP Android 12/较新 SystemServer 以 FEATURE_ETHERNET 或 FEATURE_USB_HOST 为 EthernetService 启动门槛，但尚无具体 Google Automotive image revision 的 feature 包级证据。
- AOSP device/generic/car common overlay 的历史配置把 config_ethernet_iface_regex 设为 do_not_match，注释明确为避免 EthernetTracker 接管 Wi-Fi 默认网络；不能据此断言 API32/API35 包必然沿用，但必须将其作为强负向先验。
- 当前缺少具体镜像的 feature XML/PackageManager feature、最终合并 regex（需 eth1 匹配且 eth0 隔离）和 SystemServer 对应分支证据。
- 结论：API32/API35 Automotive = UNVERIFIED / NO-GO FOR BOOT-ONLY CI；不启动 CI、不做 system injection/remount。主记录 §15.24 / Workstream §1344。
- 纯静态研究，无 runtime/workflow/Production/设备/Armbian/部署改动，无能耗测量。


#### AVD 专题阶段性收口与 3 AVD 立项门槛（2026-12-27）

- AVD 专题暂时暂停；不立即增加 3 AVD。E1 已完成，E2 仅 Host TAP/namespace 与双 AVD 创建等基础设施部分通过；Guest 独立 Ethernet Network 与 Guest-to-Guest UDP 未证明。
- 双 AVD 的 EthernetService/eth1 Network 前置条件尚未解决，第三台 AVD 不会修复该缺口。API30 system-injection 已停止；API32/API35 Automotive 未取得具体镜像正向证据，不启动 boot-only CI。
- 保存 ROI 原则：失败分类 PRODUCT/TEST/HARNESS/ENVIRONMENT/UNKNOWN；记录是否触达目标生产路径与可复现性；按快速测试→单 AVD→必要时双 AVD 分层；环境前置失败快速退出；不提前抽象通用框架；统计真实生产缺陷捕获到回归验证的产出并对照 CI/工具成本。
- 3 AVD 仅在明确三节点独有风险（如三节点发现/广播、单发双收扇出、多发送者并发/重复 ingress 去重）且说明双 AVD 不足时重新评估。前置门槛是双 Guest 独立 Network/bindSocket/双向 UDP 已证实，并具备三 Guest 稳定网络、ADB 和逐节点诊断；先做限时 disposable PoC，失败即停。
- 本次仅文档决策；无 runtime/workflow/Production/设备/Armbian/部署改动，无 CI 触发，无能耗测量。主记录 §15.25 / Workstream §1345。
