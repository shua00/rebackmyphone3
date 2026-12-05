# 项目治理总控（唯一权威当前状态）

> 本文件是项目全局治理的唯一权威当前状态入口。治理工作源于生产仓库 `shua00/rebackmyphone3` 的 `feature/lan-p2p-v2-only`，本文件随该分支演进。
> 本文件只维护全局快照、专题状态、当前任务、授权边界和证据指针；专题技术细节仍由专题文档承载。GitHub 分支/提交、Actions、PR 和用户明确授权是各自事实领域的原始证据。
> **恢复规则：** 新对话或中断恢复时，先读取本文件，再按专题指针读取证据，最后重新核实远端 HEAD、Blob SHA、CI、PR 和授权；不得仅凭聊天历史推断实时状态。

- 建立日期：2026-12-03
- 权威仓库：`shua00/rebackmyphone3`
- 权威分支：`feature/lan-p2p-v2-only`
- 建立时生产分支基线：`7a5516856c1ac5af3d1844686b078ef26d7c705a`
- 建立时TrackingService源文件基线 Blob：`8be30a62c67033284ff141fd04ce508866f11101`
- 本次治理变更：仅文档；不修改生产代码、测试代码、CI workflow、PR或隔离分支。
- 分支保护：仓库级 Rulesets 查询为空；传统 Branch Protection 查询当前返回403，故保护详情未能核实。不得将其描述为已充分保护。
- CI路径过滤：当前生产 workflow 的 push 路径过滤未包含 `docs/**`；本次文档提交预期不触发APK构建，提交后仍需核实Actions事实。

## 1. 权威规则与职责边界

1. 本文件是唯一全项目当前状态入口。任何专题文档、README、聊天记录均不得与本文件竞争全局权威地位。
2. 专题进度文档保留技术过程、设计、测试、根因和专项证据；本文件只保留专题状态摘要、当前有效候选、精确SHA、CI/PR、授权和下一步。
3. 生产仓库记录生产实际状态、生产风险、正式同步和生产验证；测试仓库隔离分支记录候选实现与验证。测试CI通过不等于生产代码已修复或已验证。
4. 先隔离验证，后审查，获得明确生产同步授权后才可同步；同步后必须核对生产提交/Blob SHA并执行生产CI及所需验收。
5. 不因分支或PR仍存在就推断它是当前有效候选。每个专题只指定一个当前有效候选；其他候选必须标为历史、替代、废弃或待核实。
6. CI结论必须绑定精确HEAD SHA和Run ID。提交SHA变化后不得沿用旧SHA的CI通过结论。
7. 工作状态、验证状态、交付/授权状态分开记录，不得用单一“完成”掩盖证据或授权缺口。
8. 对话中断后不声称后台仍在执行；恢复时先查询远端真实状态，核实已发生的副作用，再决定是否继续。
9. 总控更新串行化。每次写入前重新读取分支HEAD和目标文件Blob SHA；同一批文件尽量原子提交。发生HEAD变化或写入冲突时停止并重新核对，不覆盖、不强推。
10. 每次重要状态变化在同一逻辑交付中更新本文件和事件日志。事件采用唯一编号；中断后先检查事件编号和GitHub提交，避免重复执行。
11. 不删除历史专题报告、隔离分支或PR来“整理状态”；清理必须单独盘点、说明依赖并取得授权。
12. 本文件与GitHub真实事实不一致时标记 `NEEDS_RECONCILIATION`，以对应GitHub事实源为准，核实后再修正总控。

## 2. 状态模型
### 2.3 审查等级与替代机制

- **A级 — 独立人员审查（首选）**：审查人不是该候选代码的主要作者，具备足够上下文与审查权限；审查范围、意见、处理结果可追溯。PR作者自审不属于A级。
- **B级 — 受控替代审查**：没有可用A级审查人时，由助手执行结构化多视角复核，包括并发/生命周期、异常与资源释放、数据一致性/持久化、兼容性/安全边界、测试有效性及反向审查；同时复核精确代码差异、测试实现和CI证据。必须记录审查主体、候选SHA、审查范围、发现项、未覆盖项、证据边界及残余风险。B级不得标记为独立审查或A级通过。
- **C级 — 作者自检与自动化验证**：作者检查、静态分析、单元测试和CI可作为基础证据，但不能单独替代代码审查。
- **放行边界**：B级允许专题继续进行审计、隔离测试、Review包整理和低风险可逆工作；不自动授予生产同步权限。涉及数据丢失/损坏、持久化格式或迁移、认证授权/隐私、远程控制、安全边界、不可逆操作，或缺少关键故障场景证据的高风险变更，不能仅凭B级放行生产。应等待A级审查、补足专项验证，或由用户在充分披露残余风险后作出明确的例外决策；助手不得自行豁免。
- **生产同步仍独立授权**：任何审查等级、CI通过、PR状态均不能代替用户对具体专题、具体候选SHA和具体生产变更范围的明确授权。
- **状态标记**：使用 `REVIEW_A_PENDING`、`REVIEW_B_IN_PROGRESS`、`REVIEW_B_PASSED_WITH_LIMITATIONS`、`REVIEW_BLOCKED` 等明确状态；不得把“替代审查通过”简写成“独立审查通过”。

### 2.1 工作状态
`NOT_STARTED`、`AUDITING`、`IMPLEMENTING`、`TESTING`、`BLOCKED`、`CLOSED`。

### 2.2 验证状态
`NOT_VERIFIED`、`STATIC_AUDIT`、`UNIT_TESTED`、`CI_PASSED`、`INTEGRATION_VERIFIED`、`DEVICE_VERIFIED`。这些是证据层级/状态，不表示自动线性升级；必须写明证据边界。

### 2.3 交付与授权状态
`NOT_AUTHORIZED`、`TEST_AUTHORIZED`、`ISOLATED_VERIFIED`、`REVIEW_PENDING`、`PRODUCTION_AUTHORIZED`、`PRODUCTION_SYNCED`、`PRODUCTION_VERIFIED`。授权只在用户明确表达的范围内有效。

## 3. 当前全局状态（2026-12-03快照）

- 治理阶段：TrackingService核心生命周期/网络路径/存储可靠性并行治理；LAN P2P V2仍持续推进。
- 当前首要工作：**P0 TS-NET-01 Primary ingress Lease 发布失败及 UDP 监听反复重启**。现场日志 2026-12-03 19:05:29–19:05:54 每 5 秒重复 `Primary ingress Lease became stale after publication`，每次先获取 MulticastLock；当前生产 HEAD `74cce04635644a6e783254684bf1a93cfd835304` 的 TrackingService 调用链已确认 sentinel 非空但未注册 Lease，随后仍执行 capture 并失败。隔离修复分支 `fix/p0-ts-net-01-primary-ingress-lease-20261203` 已从该精确 HEAD 建立；生产代码尚未修改。其他已完成/待审查工作保持原记录。TS-DATA-02隔离候选最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a` 对应最终Run `47047132814` 8/8 Jobs通过。测试分支最新文档提交（本轮现场记录与索引）`a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e`。ZTE A2023BH Android 11已完成单设备局域网HTTP 503保留、HTTP 200真实gzip落盘、clearAfter=false保留、clearAfter=true清理快照且活动日志保留的现场验证；Rescue2 0/1统计口径与HTTP上传结果不一致，已登记为独立治理项。Redmi Note 8 Android 15、Redmi 4X API 25、热点/移动数据/VPN切换、真实中途断连、长期日志增长及A级独立审查仍待完成；生产代码未修改，B级不自动放行生产同步。
- 生产代码状态：本次总控建设没有修改生产代码。此前已完成的生产同步仅按下方专题记录。
- 已关闭治理批次（2026-12-03，GOV-2026-12-03-012）：GMT+8提交后间歇性Android单元测试失败，已按测试同步/生命周期清理竞态修正并合并PR #2。生产合并提交 `660d8ee554072b61138f6bc9e2bbd3a9a85a2488`；合并后生产分支Actions Run [47125149014](https://github.com/shua00/rebackmyphone3/actions/runs/47125149014) 对应精确SHA，8/8 Jobs成功，Android `testDebugUnitTest`、Debug APK和Release APK均成功。仅修改两个测试文件，无生产运行时代码变化。详见事件记录。

- 当前生产同步授权：TS-LC-01/02、TS-LISTENER-01、TS-DATA-02、TS-NET-02的候选代码均不得据此总控建设自动获得生产同步授权；须按专题单独取得明确授权。
- 审查机制：采用A级独立人员审查、B级多视角替代审查、C级作者自检/CI三级分级。当前没有可用独立审查账号；不得将作者自审或助手复核标记为A级。B级必须明确记录审查主体、范围、反向审查结果、证据边界和残余风险；高风险变更不得仅凭B级自动放行。

## 4. 专题总表

| 专题 | 工作状态 | 验证状态 | 交付/授权状态 | 当前有效候选/证据 | 当前阻塞与下一步 |
|---|---|---|---|---|---|
| LAN P2P V2总体 | AUDITING / IMPLEMENTING（阶段性） | 多阶段自动化CI已通过；双Android真机验收仍有未完成项 | 持续治理；具体生产代码批次按既定隔离流程授权 | [LAN P2P专题进度](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md)；本表不替代其中详细阶段证据 | 每批恢复时核对当前生产HEAD、专题阶段、未完成真机矩阵和CI |
| TS-RES-01 WifiLock | CLOSED（代码批次） | 生产CI Run `46810868823`通过；隔离验证Run `46817694652` 8/8通过 | 已生产同步；真机/OEM/资源证据未完成 | 生产候选提交 `2120cefd171fde9a1e047b810c46d4a7de1d510f` | 现场/OEM和资源验证仍未执行；不要把代码批次完成等同整项生命周期验收完成 |
| TS-RES-02 WakeLock | CLOSED（代码批次） | 生产CI Run `46822790859` 8/8通过 | 已生产同步 | 生产提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`，仅TrackingService.java | 真机/OEM后台限制及资源测量未完成 |
| TS-TEST-01 | CLOSED（隔离测试修复） | 测试仓库Run `46825787742` 8/8通过；Android Job复跑成功 | 测试仓库已验证；生产测试文件未同步 | 测试提交 `da66d7c17f61f1e0c11ba0542bb67625d591489e` | 是否同步生产测试文件需单独授权；不影响已完成的生产代码事实 |
| TS-DB-01～05 | AUDITING（静态审计阶段完成） | STATIC_AUDIT；断电、强杀、磁盘故障等动态证据未完成 | 生产代码未因该审计修改 | TrackingService生产源Blob `8be30a62c67033284ff141fd04ce508866f11101`；风险台账见[专题进度](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md) | Inbox去重/Peer历史/终态历史与SQLite空间增长等风险保留；按证据和优先级分批处理 |
| TS-DB-06 | CLOSED（隔离压力测试批次） | 测试仓库Run `46833148923` 8/8通过；Robolectric/Linux数据不代表真机性能 | 隔离验证完成；生产清理逻辑未同步 | 测试分支 `test/ts-db-06-storage-pressure`；报告位于测试仓库 | 真机/长期运行数据缺失；不据此增加VACUUM或常驻清理任务 |
| TS-DB-07 | BLOCKED（独立审查） | 隔离CI Run `46855931048` 8/8通过；Python 619 tests（1 skipped），Android Debug单测/Debug APK/Slim Release APK通过 | 测试授权范围内已隔离验证；未获生产同步授权 | 测试分支 `test/ts-db-07-python-outbox-bounds` HEAD `85b9472b8f121d8dd5d18b2df485c1998cf35add`；核心候选提交 `7a8bf2e15e7bcd91daaad92d7c8755f2a30cd780`；[Draft PR #2](https://github.com/shua00/rebackmyphone3test/pull/2) | PR #2仍Draft/Open；没有独立审查人。保持不合并、不同步生产 |
| T0-A / TS-LC-01/02 | BLOCKED（独立审查/设备验证） | CI_PASSED：隔离候选Run `47008816846`（#74）8/8 Jobs通过；Robolectric实际Service注册-destroy确定性并发屏障测试通过；注册失败回滚/重试和定位回调顺序测试已通过 | ISOLATED_VERIFIED / REVIEW_PENDING；生产代码未同步，未获生产同步授权 | 隔离分支 `test/ts-lc-01-02-registration-race` HEAD `cb69f75d64d3c46008871e3fd59366669c9559c5`；CI代码提交 `7d8b510c579d9e07ef627ca74c0619e922eef764`；TrackingService候选Blob `9f7bda19893962bc939ce41d22768ba260a70d33`；报告/风险台账已更新 | 独立审查账号仍缺；真机/OEM系统服务阻塞和现场网络验证未完成。旧PR #4采用另一套registrationLock候选，不得混用本候选证据 |
| TS-LC-01/02旧候选PR | BLOCKED（独立审查） | PR候选Run `46881280116` 8/8通过 | 未审查、未合并、未同步生产 | [Draft PR #4](https://github.com/shua00/rebackmyphone3test/pull/4)，head SHA `3e62802247ff7f51f76bd5fe9d91efc51139746b`；采用 `registrationLock` | 与当前 `ServiceRegistrationGate` 候选不是同一实现；不能合并两套CI证据。PR #4保持Draft |
| TS-LISTENER-01 | BLOCKED（独立审查/设备验证） | CI_PASSED：Run `46883571471`第二次尝试（run_attempt=2）8/8 Jobs成功；Android单测、Debug APK、Slim Release APK成功；首次失败为Robolectric Maven依赖下载 `SocketException: Connection reset`，无业务代码变更后重跑成功 | ISOLATED_VERIFIED / REVIEW_PENDING；生产代码未同步，未获生产同步授权 | 隔离分支 `test/ts-listener-01-noop-reschedule-prod-baseline` HEAD `150d52398c34f1073310a4a1749429cbc64e52d9`；CI验证提交 `5812c70fa09e52124ce9e7ecfcf95280339b071d`；候选代码提交 `73e2cea0f99722588984a440197f0cd5c1cbe7a4`；Artifact 817,056 bytes / ID `15673318203` | 独立审查和真机/OEM Listener运行/失败恢复验证待完成；不把自动化CI通过视为生产同步或现场验收 |
| TS-DATA-02 | TESTING（隔离候选冻结；ZTE单设备现场验证完成，其他设备/网络待验证） | DEVICE_VERIFIED（范围限定：ZTE A2023BH Android 11、当前局域网；另有CI Run `47047132814` 8/8 Jobs） | TEST_AUTHORIZED / ISOLATED_VERIFIED / REVIEW_B_PASSED_WITH_LIMITATIONS / FIELD_PARTIAL / REVIEW_A_PENDING；生产未授权同步、未修改 | 测试分支 `test/ts-data-02-log-upload-snapshot` 最新文档提交 `a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e`；代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a`；[隔离验证报告与现场记录](https://github.com/shua00/rebackmyphone3test/blob/test/ts-data-02-log-upload-snapshot/docs/TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md) | ZTE单设备已验证HTTP 503保留、真实gzip落盘、clearAfter=false保留、clearAfter=true清理已封存快照并保留新活动日志；Rescue2 0/1时间戳统计不能代表HTTP结果，需单独治理。Redmi Note 8/Redmi 4X、热点/移动数据/VPN切换、真实网络断连、长期增长及A级独立审查仍待完成；高风险日志保留/删除变更不得仅凭B级放行，生产同步需A级审查或用户明确例外决策并另行授权 |
| TS-NET-01 | AUDITING / IN_PROGRESS（P0；阶段0完整只读审计） | Android/Python HELLO-ACK、网络事件/Owner/Retry、跨端Observation、Listener/服务shutdown、旧任务与Peer endpoint覆盖首轮静态审计完成；Python旧Challenge、旧消息回写和Dispatcher close后队列继续执行已用生产函数体提取 harness 确定性复现；Android Registry admission marker边界已静态核实 | AUDIT_ONLY / ISOLATED；阶段0退出前禁止生产运行时代码、仓库测试、依赖、协议修改；生产同步未授权 | 生产基线 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647`；隔离分支 `fix/p0-ts-net-01-primary-ingress-lease-20261203`；专项计划 0.30；事件 `GOV-2026-12-05-035` | Android历史endpoint/Outbox恢复发送旁路仍待穷尽；Server2 ACK检查—落账—续租竞态和真实服务Listener重建集成链未动态复现；双端抓包、资源测量及真机验证未执行；阶段0仍 NOT PASSED |
| TS-NET-02 | AUDITING | STATIC_AUDIT：Secondary Listener可验证Peer，但空收件人首发只走主路径；主Listener绑定失败时次路径不提升为发送入口 | 仅静态发现；未授权生产实现 | [LAN P2P专题进度](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md)及TrackingService风险台账 | 先明确多路径收件人准入/发送降级语义，再建立隔离回归 |

## 5. 测试仓库开放PR快照

以下是建立总控时核实的快照；恢复工作时必须重新查询，不可把它视为永久实时状态。

| PR | 状态 | 专题/分支 | 备注 |
|---|---|---|---|
| [#1](https://github.com/shua00/rebackmyphone3test/pull/1) | Draft / Open / 未合并 | WifiLock历史隔离验证 | 对应生产候选已同步并通过生产CI；需后续确认PR作为历史验证记录还是仍需独立验收，不将其当作待同步代码 |
| [#2](https://github.com/shua00/rebackmyphone3test/pull/2) | Draft / Open / 未合并 | TS-DB-07 | 8/8 CI通过，独立审查阻塞；不合并、不生产同步 |
| [#4](https://github.com/shua00/rebackmyphone3test/pull/4) | Draft / Open / 未合并 | TS-LC-01/02旧候选 | 与当前隔离分支候选设计不同；不混用证据 |
| #3 | Closed | 旧TS-LC基线候选 | 已关闭且未合并；其CI不作为当前候选证据 |

## 6. 当前执行顺序

1. **P0 TS-NET-01：** 当前按阶段0完整只读审计顺序推进，不进入阶段1、不修改生产运行时代码。最新生产基线 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647`；隔离分支 `fix/p0-ts-net-01-primary-ingress-lease-20261203` HEAD以远端实时查询为准。已完成Python陈旧Challenge/旧消息/Dispatcher队列行为的生产函数体提取验证；Android Chat历史endpoint/Outbox发送授权旁路已静态闭合；Python旧Challenge、旧消息、Dispatcher和Server2 ACK三段调用序列已有生产函数体提取级确定性复现。已完成三服务Listener真实函数与启动入口静态审计：异常退避期间旧Socket仍在全局发送指针，旧Dispatcher任务可跨新Socket代次执行，无可见graceful shutdown闭环；Server2 health可能在recvfrom已失败的退避窗口继续报告ready/listening。下一步构建可控Socket/recvfrom异常的服务级Listener harness，再设计最小endpoint CAS/观察版本/Ingress上下文门禁。详见专项计划0.30–0.34、事件 `GOV-2026-12-05-035/039`。
2. TS-LC-01/02：隔离并发注册-destroy回归已通过Run `47008816846`（#74）；保留独立审查、真机/OEM验证阻塞，不同步生产。
3. TS-LISTENER-01：Run `46883571471`第二次尝试8/8成功；记录首次失败为Robolectric Maven依赖下载连接重置，不修改业务代码；保留独立审查、真机/OEM验证阻塞。
4. TS-DATA-02隔离候选CI与rename失败/回滚恢复注入完成；最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a`，Run `47047132814` 8/8 Jobs通过。ZTE A2023BH Android 11已完成单设备局域网日志上传/清理现场验证，详细证据见测试仓库专题报告和事件 `GOV-2026-12-03-011`；其他设备、网络类型、真实中途断连、长期增长及A级独立审查仍待完成。生产代码未修改，不合并、不生产同步。
5. 随后复核TS-NET-02的主/次Listener发现、消息准入与发送降级契约；不得把静态风险直接变成未经验证的修复。
6. 按专题分别记录独立审查阻塞；不得自行合并PR或生产同步。


## 6.1 已关闭治理批次：Android 单元测试同步竞态（GOV-2026-12-03-012）

- 工作状态：CLOSED（本批测试稳定性修正）；验证状态：CI_PASSED；交付状态：PRODUCTION_SYNCED / PRODUCTION_VERIFIED（仅指测试代码合并及对应生产分支CI，不代表新增设备运行时验收）。
- 原始基线：GMT+8时区格式提交 `0f83ec63ec0ff9e6fd13680e8f4bf5f66733dbd6`；此前成功CI基线Run `46822790859`（提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`）。GMT+8提交后的原始CI Run `47117098527` 首轮出现两项间歇性失败：`TrackingServiceLifecycleTest.destroyRejectsFragmentWindowContinuationAfterPersistingAuthenticatedAckBitmap` 与 `DiagnosticExecutorTest.ioAndSecurityFailuresHaveDifferentStableCodes`；原Run重跑后通过。现有证据不支持将失败归因于时区格式修改，也没有确认生产运行时缺陷。
- 隔离修正分支：`fix/ci-test-lifecycle-races-20261203`。提交 `cca55ae758b29622e6c5ddebb6720618ed5cb2bf` 修正ACK bitmap测试销毁后的Store句柄读取竞态：保留销毁前持久化验证、continuation拒绝和active/pending key清理断言，移除异步Store关闭期间通过旧句柄读取的断言。提交 `4887cf9a511219eea92e926daa9e530e639ebfd3` 为DiagnosticExecutor测试增加Probe sentinel屏障，确保全局Probe worker slot实际释放后再结束测试清理。
- 隔离CI：Run [47122434183](https://github.com/shua00/rebackmyphone3/actions/runs/47122434183)，对应隔离候选及临时CI触发配置，8/8 Jobs成功；Android `testDebugUnitTest`、Debug APK和Slim Release APK成功。临时workflow分支触发项在PR最终diff前已撤销，没有进入生产合并差异。
- PR审查与交付：[PR #2](https://github.com/shua00/rebackmyphone3/pull/2) 经最终差异审查后由用户明确同意Squash合并。合并提交 `660d8ee554072b61138f6bc9e2bbd3a9a85a2488`，标题 `test: fix flaky Android lifecycle unit tests`；与原生产基线 `0f83ec63ec0ff9e6fd13680e8f4bf5f66733dbd6` 比较，最终仅两个测试文件变化：`TrackingServiceLifecycleTest.java`（3 additions / 2 deletions）和 `DiagnosticExecutorTest.java`（27 additions），无生产Java、Gradle、协议或workflow变更。
- 合并后生产验证：Actions Run [47125149014](https://github.com/shua00/rebackmyphone3/actions/runs/47125149014)，Run #2918，事件 `push`，分支 `feature/lan-p2p-v2-only`，head SHA 精确匹配 `660d8ee554072b61138f6bc9e2bbd3a9a85a2488`，`completed / success`，8/8 Jobs成功。Android Build Job日志明确包含 `> Task :app:testDebugUnitTest`、`> Task :app:assembleDebug`、`> Task :app:assembleRelease`，并分别以 `BUILD SUCCESSFUL` 结束；其余Python、Windows Socket Binding、Linux/Windows三节点模拟器和Rescue2 reference model Jobs均成功。
- 归因结论：两项问题分别是测试对异步Store teardown完成条件缺少屏障，以及测试worker退出信号早于外层Probe包装器释放全局slot；修正只增强测试同步条件，不改变生产运行时行为。原始失败Run重跑通过与隔离/生产分支CI通过共同支持“间歇性测试竞态”判断，但不据此声称对所有环境已证明绝无其他问题。
- 生产状态：测试修正已合并到生产权威分支并通过精确SHA的生产CI；没有修改生产运行时代码，没有新增真机验收结论。本批可关闭，不再为这两项失败追加代码修改。
- 后续：如未来同一测试再次失败，必须基于新的失败Run与日志重新归因，不得直接复用本事件结论。



## 6.3 项目级架构决策：多端路径协同属于网络感知增强（GOV-2026-12-04-022）

- **权威原则位置**：生产分支 `feature/lan-p2p-v2-only` 的 [统一网络感知与自适应路由架构](UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md) §2.1.1。
- **决策**：多端路径协同不是独立于 Network Awareness 的第二套网络系统，而是网络感知的跨设备增强；遵循“端内独立感知，端间协同增强”。
- **端内职责**：Android、Python/Linux 各自维护本机网络观察、Path Identity/Generation、Socket/Listener、Resource Owner 和本地 Lease。
- **端间职责**：在认证会话上增量交换候选、真实端点观察、双向验证证据、生命周期事件和有限质量事实；共享事实，不共享远端资源所有权。
- **信任门槛**：CIDR、SSID、local_ip、HTTP 在线或单向 UDP 收包都不能单独形成可信直连 route；必须有设备身份认证、双向挑战/回包和确切 Peer×Path 绑定。
- **Server2/Rescue2**：允许作为会合点、缓存或受控中继，不得成为普通 LAN 快路径硬依赖。
- **业务边界**：Chat、Transfer、Command 消费共享路径事实，但保留各自协议、队列、资源 Owner、授权和幂等边界。
- **资源边界**：普通单路径不得增加常驻线程、周期接口扫描、每包 HTTP、广播风暴或无界 fan-out。
- **执行状态**：本决策已进入生产权威文档；TS-NET-01 阶段0实现审计仍在隔离分支进行，阶段0未通过。隔离分支报告不能自行改变生产总控状态；每次审计结论应回写生产总控/事件日志，经复核后成为项目权威记录。
- **当前生产代码状态**：本事件只更新文档，不修改生产运行时代码、测试、依赖、协议或 CI workflow；未触发 CI。不得将本次文档决策表述为已实现或已验收。



## 6.4 当前P0：TS-NET-01 网络感知控制面只读审计（GOV-2026-12-04-033）

- **权威专题计划**：[TS-NET-01 统一网络控制面专项计划](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md)。生产分支文档是唯一权威；隔离分支只作为审计/实现工作区。
- **当前阶段**：阶段0完整只读审计，IN_PROGRESS。不能因为已有部分路径生命周期组件或 HELLO/ACK 握手就宣告阶段0通过。
- **Android 首轮结论**：已有精确 Ingress Context、nonce→Socket/Path/Generation/Resource Lease 绑定、Peer×Path 内存 RouteBinding 和持久化准入 CAS；SQLite Peer Directory 仍为 peer_id 单行，不能持久化同一 Peer 的多条路径。
- **Python 首轮结论**：chat.py/Rescue2/Server2 共用 HMAC v2/nonce challenge，使用真实 UDP recvfrom endpoint；但 Peer Directory 仍是 service-scope + peer ID 单行，wildcard socket 未绑定具体接口，无本地 Path Generation/Socket Lease/Peer×Path 持久化。
- **跨端结论**：当前可实现设备级互通和双向 challenge，但尚未实现双方对等、可恢复的 Peer×Path 协同；这属于源码结构差距，不代表已复现现场多网卡故障。
- **已完成的阶段0首轮工作**：Android/Python HELLO-ACK、Server2 地址字段与报告生命周期、Android NetworkCallback/PathPlan/Resource Owner/Retry、Python wildcard UDP/Dispatcher/Recovery worker、现有测试覆盖和跨端 Path Observation 字段读写边界静态追踪；跨平台故障注入矩阵、资源红线与缺失测试设计已写入专项计划，尚未执行。
- **Android 资源结论**：NetworkCallback 按类别合并，完整 PathPlan 经 Path Write Gate 发布；Chat/Transfer/Pairing/Discovery Owner 分离。Primary retry 可替换取消，Secondary retry 未保留 ScheduledFuture，存在同一 PathVersion 旧任务提前触发的静态风险，尚未复现。Transfer 多个子系统重复读取 PathSet，成本未测量。
- **Python 资源结论**：三车道 BoundedPacketDispatcher 有界并惰性启动，close() 存在但三个服务未见 shutdown 调用点；Recovery worker 每秒唤醒检查 Outbox due Peer，不是接口扫描；UDP wildcard Socket 无本地 Path Generation/Owner。服务级退出语义待验证。
- **Chat 多路径边界澄清**：`verifiedChatPeers` 是兼容/成员提示缓存，不是多 Listener 场景的路由授权源；`invalidateVerifiedChatPeers()` 不会直接清除仍有效的 Registry Peer×Path bindings。真正的持久化缺口是 LanChatStore 每 Peer 单行，多 Listener 发送仍要求当前 Registry binding。
- **现有测试覆盖**：PathLifecycle、ResourceOwner、ListenerRuntime、Service Destroy 和 BoundedPacketDispatcher 组件测试可复用；NetworkCallback 并发注册、Secondary retry deadline、Python 服务级 shutdown/SIGTERM、重复 PathSet 枚举预算尚无充分动态测试。专项计划 0.25 已列出后续测试设计；阶段0只读期间不修改测试。
- **跨端 Path Observation 结论**：Android HELLO 发送 network_scope SHA-256 hint 与 capabilities；Python 发送空 network_scope、虽发 capabilities 但不消费；Python Peer 表虽有对应列，record_peer/complete_peer_challenge 未写入。当前有 nonce/endpoint 双向挑战，但没有对等 Path Observation/Peer×Path 字段协商。
- **新增 Transfer 退出结论**：TCP Listener 有有界 worker awaitTermination，Discovery 有 1.5 秒 worker join；Pairing Control Server 仅 shutdownNow + accept join 1.5 秒，没有 worker pool termination wait。阻塞 handler 下是否尾留待动态验证。
- **新增 Python 退出结论**：chat.py/rescue2.py/server2.py 的 UDP listener、Dispatcher/recovery worker（以及 Server2/Rescue2 其他后台线程）均以 daemon thread 运行；未发现 SIGTERM/SIGINT/atexit/统一 stop Event 或服务调用 Dispatcher.close()。Dispatcher.close() 每 worker 默认 join 1 秒，阻塞 handler 超时后仍可能存活。实际尾留/丢队列/端口重启影响待动态验证。
- **部署边界补充**：此前设备状态/Journal 记录确认 Armbian 的 devicefinder.service 作为独立 root 进程运行 /usr/bin/python3 -u /root/server2.py，systemd 曾成功完成 stop/deactivate/start；这只证明进程级重启，不证明应用层 graceful drain。unit 文件指令尚未取得。
- **下一步**：阶段0正式审计报告仍为 DRAFT / NOT EXIT。取得 devicefinder.service 的实际 unit 内容/有效属性，完成剩余未知项与风险排序，形成阶段0终稿供用户审阅。故障注入、双端抓包、真机/OEM验证和资源测量尚未执行，不能冻结阶段1。
- **执行边界**：本轮只更新文档；阶段0退出前不改运行时代码、测试、依赖、协议，不接入 AP wildcard，不进行生产代码同步。

## 7. 总控更新事务与中断恢复

每次总控变更按以下流程执行：

1. **PREPARED**：记录操作ID、目标文件、预期变更、当前分支HEAD和文件Blob SHA。
2. **IN_PROGRESS**：重新读取最新HEAD；串行准备文件内容；同一批主控与事件日志尽量放入同一提交。
3. **COMMITTED**：GitHub返回提交SHA；记录提交和变更文件。
4. **VERIFIED**：重新读取分支HEAD、文件内容和Blob SHA；检查事件ID、专题状态和授权边界一致。
5. 若中断：先查询分支HEAD、提交历史、目标文件和事件ID；已提交则补做验证，未提交才继续。HEAD变化或并发冲突时停止并重新核对，不盲目重试。

### 恢复时最小步骤

1. 读取本文件最新版本。
2. 读取本文件“当前执行顺序”对应专题报告。
3. 实时查询生产权威分支HEAD和相关测试分支HEAD。
4. 查询精确候选SHA对应的Actions运行与PR状态。
5. 核对用户授权是否覆盖下一步操作；没有授权就只审计/提出方案。
6. 将已发现的状态差异先标记 `NEEDS_RECONCILIATION`，核实后更新总控与事件记录。

## 8. 证据入口

- 项目级网络感知与多端协同架构：[UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md](UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md)
- TS-NET-01 P0 专项权威计划：[TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md)
- LAN P2P专题技术进度：[LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md)
- TrackingService专题技术进度：[TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md)
- TrackingService风险台账：[TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md)
- 项目文档目录：[README.md](README.md)
- 测试仓库隔离验证与PR链接见第4、5节。详细测试报告留在测试仓库，不复制到生产仓库。

## 9. 事件记录

- 初始建立事件：[2026-12-03 总控建立与职责迁移](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-001`。
- 多端路径协同定位为网络感知增强能力：[2026-12-04 生产架构决策](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-022`。
- TS-NET-01 Android/Python HELLO-ACK 首轮只读调用链审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-023`。
- TS-NET-01 Server2 地址字段来源与发送用途首轮审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-024`。
- TS-NET-01 Server2 路径报告乱序与地址缓存生命周期审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-025`。
- TS-NET-01 跨平台故障注入矩阵与资源预算门槛：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-026`。
- TS-NET-01 Android 网络事件/资源 Owner/Retry 与 Python 运行资源生命周期首轮审计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-027`。
- TS-NET-01 现有测试覆盖映射与缺失测试设计：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-028`。
- TS-NET-01 Android/Python 跨端 Path Observation 字段写入/消费边界：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-029`。
- TS-NET-01 阶段0正式审计报告初稿 0.1：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-030`。
- TS-NET-01 Android Transfer/Pairing/Discovery worker 退出边界：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-031`。
- TS-NET-01 Python 服务级 shutdown 与 daemon worker 生命周期：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-032`。
- TS-NET-01 阶段0正式审计报告增补 0.2：[2026-12-04 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-033`。
- TS-NET-01 Python陈旧任务/Peer endpoint覆盖复现与Android admission marker审计：[2026-12-05 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-05-035`。
- TS-NET-01 Android Chat历史 endpoint/Outbox恢复发送授权旁路复核：[2026-12-05 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-05-036`。
- TS-NET-01 Python三服务跨Dispatcher lane Peer状态乱序与Server2 ACK竞态复现：[2026-12-05 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-05-037`。
- TS-NET-01 Python三服务Listener重建与Socket发布窗口静态审计：[2026-12-05 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-05-038`。
- TS-NET-01 Server2 UDP readiness与Listener接收状态脱节：[2026-12-05 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-05-039`。
- TS-DATA-02 B级多视角反向审查与重试文件名缺陷修复：[2026-12-03 TS-DATA-02 B级审查](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-007`。
- TS-DATA-02 rename失败/回滚故障注入：[2026-12-03 TS-DATA-02 rename rollback tests](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-009`。
- TS-DATA-02 Android真机/OEM现场验证准备：[2026-12-03 TS-DATA-02现场验证计划](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-010`。
- TS-DATA-02 ZTE A2023BH单设备现场验证：[2026-12-03 TS-DATA-02 ZTE现场验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-011`。
- TS-DATA-02真实 FileLogger 写入路径回归补充：[2026-12-03 TS-DATA-02写入路径回归](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-008`。
- 审查机制调整：[2026-12-03 三级审查机制与替代审查边界](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-006`。
- TS-DATA-02隔离候选与CI结果：[2026-12-03 TS-DATA-02隔离验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-004`。
- TS-DATA-02第二轮HTTP故障注入：[2026-12-03 TS-DATA-02 HTTP验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-005`。


## 6.2 当前P0：TS-NET-01 Primary ingress Lease 发布失败（GOV-2026-12-03-013）

- 工作状态：IMPLEMENTING；验证状态：DEVICE_LOG_CONFIRMED + STATIC_CALLCHAIN_CONFIRMED（尚未修复验证）；交付状态：TEST_AUTHORIZED / ISOLATED_FIX_IN_PROGRESS。用户已明确要求立即按P0治理。
- 生产基线：`feature/lan-p2p-v2-only` HEAD `74cce04635644a6e783254684bf1a93cfd835304`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`。隔离分支已建立：`fix/p0-ts-net-01-primary-ingress-lease-20261203`。
- 已确认根因链：当 `lanChatListenerPathPlan` 尚无 Primary 且 `wifiLanFingerprint` 为 `NO_WIFI`/`UNAVAILABLE`/`ERROR` 时，`listenerPathFingerprint` 仍是非空 sentinel；`listenerPathVersion == null` 走 legacy publication；Socket 发布阶段因 fingerprint 无效而跳过 Runtime Lease register，但随后仅以 `listenerPathFingerprint != null` 判断仍调用 `LanChatDispatchContext.capture()`，捕获不到 Lease，抛出 `Primary ingress Lease became stale after publication`。MulticastLock 在 bind/publication/capture 成功前已获取。
- 现场证据：2026-12-03 19:05:29、19:05:34、19:05:39、19:05:44、19:05:49、19:05:54，重复出现“MulticastLock 已获取 → Primary ingress Lease became stale after publication → 5秒后重连”。这是运行时缺陷确认，不再沿用旧 `NO CONFIRMED DEFECT` 结论。
- 同步审查项：日志每轮都显示“第1次重连”，但当前代码 `recordFailure()` 后再读取 backoff count；必须继续检查计数对象生命周期/调度路径，不能仅凭日志推断指数退避没有实现。
- 修复边界：无有效 LAN path 时不发布 Primary、不获取 MulticastLock、不进行定时空转；等待 Network/热点/路径计划事件；有效 `LOCAL_INTERFACE_CANDIDATE` AP 路径必须仍可准入；startup readiness 与 selfHeal 不得在路径计划未就绪时抢跑；真实 bind/receive 失败保留有界退避；HTTP失败不得耦合 UDP恢复。
- 必须测试：sentinel 无 Lease/Socket/MulticastLock；合法 STA 路径成功；合法 AP/local-interface candidate 在无 STA 时成功；startup/selfHeal早于初始 plan 时安全 defer；路径从无效变有效时只启动一次；path撤销与generation handoff；stale Lease不可dispatch；无路径无5秒/8秒轮询；HTTP故障不触发UDP恢复。
- 当前状态：只完成文档升级和隔离分支创建；修复代码、测试、CI和真机复测均未完成。不得标记为已修复。


## 7.1 TS-NET-01 阶段 0 接续与收敛指引（2026-12-05 最新补充）

- TS-NET-01 会话接续摘要：[`docs/TS_NET_01_SESSION_HANDOFF.md`](TS_NET_01_SESSION_HANDOFF.md)。新对话先重新核验生产分支和隔离分支 HEAD，再读取本总控、接续摘要、专项实施计划及当月治理事件；摘要中的 SHA 不是永久实时状态。
- TS-NET-01 生产只读审计基线记录为 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647`；隔离分支为 `fix/p0-ts-net-01-primary-ingress-lease-20261203`。本次接续文档建立时隔离 HEAD 为 `34a852d978c4f2915ebf2199216c2fc1c6e78e37`；后续文档提交会继续推进 HEAD，恢复时必须实时查询。
- 阶段 0：`IN_PROGRESS / NOT PASSED`。仍禁止生产运行时代码/测试、协议、数据库结构、依赖修改；不进入阶段 1，不把隔离验证当作生产验收。
- 审计已由广泛局部排查转入收敛：允许讨论修复方向、最小边界、优缺点和验收标准，但不实施正式生产修复。阶段 0 不要求审完所有文件；当新增审计不再改变模块职责、状态权威、证据契约、修复边界或验收标准时，停止扩张审计并转入决策/终稿。
- **TS-NET-01 当前唯一优先任务**：建立 Python 三服务真实 Listener 服务级可控 harness，验证 recvfrom 异常、退避期间并发发送、旧 Socket 撤销、新 Socket 发布、旧 Dispatcher 任务继续执行、Peer endpoint 状态和 Server2 health/readiness。完成前不并行深挖 endpoint CAS、跨端证据契约、质量数据和拓扑来源；这些保留为后续决策输入。
- 详细范围、复现边界、禁止事项和阶段 0 退出条件以接续摘要及专项计划最新补充为准。本补充覆盖总控中较早 TS-NET-01 快照里的下一步安排；历史事件和旧快照保留作为历史记录，不再作为当前执行顺序。


### 7.1.1 TS-NET-01 Python Listener harness 已有基础（2026-12-05 补充）

- 当前唯一优先任务由“从零建立 harness”细化为“扩展隔离分支已有真实服务子进程 harness”。隔离分支 `tests/test_lan_p2p_core.py` 已有真实 chat.py/rescue2.py/server2.py Listener、Dispatcher、业务 Handler、UDP loopback、分片持久化 ACK 和进程重启测试。
- 历史 CI run `47164581815`（head `3f94cfb810fa0247d84251bba218ea45ee7a3d86`）的 Python job 通过，624 项测试通过；现有 recv-error 测试仅为源码结构断言，不是动态故障注入。
- 尚未覆盖的唯一优先缺口：recvfrom 注入异常与 backoff 屏障、并发调用生产发送入口、旧 Dispatcher 在 Listener 重建后继续执行、Peer endpoint 新旧覆盖、Server2 backoff 期间真实 health readiness。详细证据和推荐扩展方案见 `docs/TS_NET_01_SESSION_HANDOFF.md` 4.1 与专项计划 0.35。
- 生产分支运行时代码 Blob 与隔离分支的 chat.py/rescue2.py/server2.py/lan_p2p_core.py 一致；隔离分支测试文件与生产基线不同，测试结论必须标明隔离分支归属。本轮没有修改测试或生产代码，没有运行 CI。

### 7.1.2 TS-NET-01 三服务 recvfrom/backoff 动态测试已通过（2026-12-05）

- 隔离分支提交 0396c5b0e48eac506d16b228b38461e82fe4c692 只新增 tests/test_lan_p2p_core.py 中一个服务子进程级动态测试；真实 chat.py/rescue2.py/server2.py Listener 使用委托 OS UDP Socket，首个 recvfrom 注入一次 OSError，并以受控 sleep 暂停真实 backoff。
- CI run 47468136002 全部 jobs 成功；validate-python 为 625 tests、OK (skipped=1)，新增测试明确通过。
- 动态确认：三服务 backoff 期间旧 Socket 仍在全局槽位且 fd 有效；释放后 finally 关闭旧 Socket，新 Socket 重新 bind 并发布。rescue2 的 UDP_OK 在退避时为 False；server2 的 UDP_LISTENING 在退避时仍为 True；chat.py 无独立 readiness 标志。
- 该测试没有验证生产发送入口在 backoff 期间使用旧 Socket，也没有验证 Dispatcher 旧任务、Peer endpoint A/B 覆盖或 Server2 HTTP health。health 误报仍是静态风险，不得写成动态复现。
- 当前唯一优先任务收窄为补齐上述四项动态证据；优先复用既有真实服务子进程 harness，避免重写生产 Listener/Dispatcher/Handler。
- 阶段 0 仍 IN_PROGRESS / NOT PASSED；生产分支和生产运行时代码保持只读。
