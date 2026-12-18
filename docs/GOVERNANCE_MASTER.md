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

## 3. 当前全局状态（2026-12-09更新）

### 3.1 当前权威快照（2026-12-09）

- **生产权威分支：** `feature/lan-p2p-v2-only`；2026-12-09 已合并两项即时 P0 LAN P2P 修复，当前生产 HEAD `8b38832d68888fe81877a063ff8ea98e09d9e5fe`，`TrackingService.java` Blob `846487d29c5161f1bd9706cd031c8d64e6929f40`，`LanChatStore.java` Blob `64db7139718ae98e089d7b5ad41f4a6c0ca0535e`，`LanChatListenerPathFingerprintPolicy.java` Blob `d0c177f11f6518ddd3e6289303f3078000870d5b`。生产 CI Run [48318266939](https://github.com/shua00/rebackmyphone3/actions/runs/48318266939) attempt 2 completed/success，8/8 Jobs 成功；APK artifact `app-diagnostic-and-slim-apks` 818,564 bytes / ID `16293167416`。
- **生产仓库 P0 候选分支：** `fix/p0-ts-net-01-primary-ingress-lease-20261203`，当前盘点 HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`。该分支属于生产仓库，包含运行时代码/测试/workflow 差异；Push Run `47493794802` 为 failure，失败涉及测试时间替身缺少 `strftime`，不能将其当作已验收修复，也不能与测试仓库隔离 Candidate 混称。
- **TS-NET-01 隔离验证分支：** 测试仓库 `test/ts-net-01-p0-ingress-lease-20261205`，当前实时 HEAD `b760394db83ca419047be05466fb829c3083eb38`（本轮已刷新；之前 `d7462d7...` 为父提交/历史快照）。P4-15 被测代码/测试候选 SHA `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`，Run [48027387023](https://github.com/shua00/rebackmyphone3test/actions/runs/48027387023) 的 7 个 Jobs success、Android Build 按路径过滤 skipped；P0 服务 Harness 代码 SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6`，Run [47982911095](https://github.com/shua00/rebackmyphone3test/actions/runs/47982911095)。这些 SHA 对应不同被测内容，不能把文档 HEAD 当作代码候选 SHA，也不得把 skipped 写成 build passed。
- **TS-NET-01 Python Harness 结论：** 固定生产源码快照与 Candidate 使用同一服务级场景，覆盖 chat.py、rescue2.py、server2.py 的 Listener/Ingress/Lease 相关 P0-1～P0-5。它是 loopback/SQLite/真实子进程证据，不是当前生产 HEAD 的完整回归，也不是物理 LAN、Android OEM 或 Armbian systemd 验收。
- **阶段状态：** Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`；六条审计线尚未全部满足退出标准。硬门槛保持 `Stage 0 Exit → Framework Design Freeze → Implementation`。
- **当前工作范围（2026-12-09 优先级调整）：** P4-19 文档终审仍为 OPEN，未宣称关闭；用户明确要求先解决已确认且影响日常 LAN 聊天的生产缺陷，因此当前执行顺序调整为“生产 P0 修复批次 → 生产 CI → 双机闭环 → 集中移植既有生命周期/ACK/Listener 治理成果”。本轮仅按用户明确授权同步两项 P0：Outbox `sent` 状态不再误判为 final ACK；无有效 LAN Path 时 Primary Listener 不再捕获不存在的 Lease/获取 MulticastLock/固定重试。P4-19 后续文档终审与 Python Listener 服务级 Harness 暂停排队，不视为取消。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；本次两项窄范围修复不代表 Stage 0 Exit，也不等于 Framework Design Freeze 通过。
- **仓库分支目录：** [REPOSITORY_BRANCH_REGISTER.md](REPOSITORY_BRANCH_REGISTER.md) 记录双仓库 27 个分支的 HEAD 快照、关系、PR、CI 和归档分类；只作盘点，不执行清理。
- **隔离测试证据目录：** [测试仓库 TEST_EVIDENCE_REGISTER.md](https://github.com/shua00/rebackmyphone3test/blob/test/ts-net-01-p0-ingress-lease-20261205/docs/TEST_EVIDENCE_REGISTER.md) 记录各专题实际被测 SHA 与 Run，不覆盖生产状态或授权。
- **专题文档审计登记册：** [DOCUMENT_AUDIT_REGISTER.md](DOCUMENT_AUDIT_REGISTER.md) 记录双仓库文档冲突、链接、状态语义与 P4-19 证据；当前最新审计批次见 DOC-083（DOC-071～082 为连续补充快照）。
- **恢复规则：** 本节是 2026-12-08 当前快照；下方 2026-12-07 段落保留为历史记录。恢复工作时仍须重新查询远端 HEAD、Blob SHA、CI、PR 和授权，不得把本节 SHA 当成永久实时值。

- 治理阶段：TrackingService核心生命周期/网络路径/存储可靠性并行治理；LAN P2P V2仍持续推进。
- **历史快照（2026-12-07；已由本节 2026-12-08 当前快照 supersede）：** 当时首要工作为 P0 TS-NET-01 Primary ingress Lease 发布失败及 UDP 监听反复重启。现场日志 2026-12-03 19:05:29–19:05:54 每 5 秒重复 `Primary ingress Lease became stale after publication`，每次先获取 MulticastLock；当前生产 HEAD `74cce04635644a6e783254684bf1a93cfd835304` 的 TrackingService 调用链已确认 sentinel 非空但未注册 Lease，随后仍执行 capture 并失败。隔离修复分支 `fix/p0-ts-net-01-primary-ingress-lease-20261203` 已从该精确 HEAD 建立；生产代码尚未修改。其他已完成/待审查工作保持原记录。TS-DATA-02隔离候选最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a` 对应最终Run `47047132814` 8/8 Jobs通过。测试分支最新文档提交（本轮现场记录与索引）`a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e`。ZTE A2023BH Android 11已完成单设备局域网HTTP 503保留、HTTP 200真实gzip落盘、clearAfter=false保留、clearAfter=true清理快照且活动日志保留的现场验证；Rescue2 0/1统计口径与HTTP上传结果不一致，已登记为独立治理项。Redmi Note 8 Android 15、Redmi 4X API 25、热点/移动数据/VPN切换、真实中途断连、长期日志增长及A级独立审查仍待完成；生产代码未修改，B级不自动放行生产同步。
- 生产代码状态：本次总控建设没有修改生产代码。此前已完成的生产同步仅按下方专题记录。
- 已关闭治理批次（2026-12-03，GOV-2026-12-03-012）：GMT+8提交后间歇性Android单元测试失败，已按测试同步/生命周期清理竞态修正并合并PR #2。生产合并提交 `660d8ee554072b61138f6bc9e2bbd3a9a85a2488`；合并后生产分支Actions Run [47125149014](https://github.com/shua00/rebackmyphone3/actions/runs/47125149014) 对应精确SHA，8/8 Jobs成功，Android `testDebugUnitTest`、Debug APK和Release APK均成功。仅修改两个测试文件，无生产运行时代码变化。详见事件记录。

- 当前生产同步授权：GOV-2026-12-09-042 记录用户对 TS-NET-01 两项即时 P0 修复的明确、窄范围生产同步授权，已用于 PR #3（Outbox target-state gate + no-usable-LAN Primary ingress gate），不扩展至其他候选。TS-LC-01/02、TS-LISTENER-01、TS-DATA-02、TS-NET-02 等仍须按专题、候选 SHA 和范围单独授权；本次授权不覆盖这些工作。
- 审查机制：采用A级独立人员审查、B级多视角替代审查、C级作者自检/CI三级分级。当前没有可用独立审查账号；不得将作者自审或助手复核标记为A级。B级必须明确记录审查主体、范围、反向审查结果、证据边界和残余风险；高风险变更不得仅凭B级自动放行。


- **历史状态记录（2026-12-07，GOV-2026-12-07-021）：** Python chat.py、rescue2.py、server2.py 进程退出子项已在测试仓库隔离分支通过真实子进程/loopback CI；代码 HEAD `2757688ad3d52df55fa912f688c0a8756cbab69d`，Run [47801533284](https://github.com/shua00/rebackmyphone3test/actions/runs/47801533284) attempt 2 success，Python 650 tests / 1 skipped；Android Build 按路径过滤 skipped。该结果仅为 `ISOLATED_VERIFIED`，生产运行时代码未修改、未回灌。chat/rescue2 活动 HTTP handler drain、Server2 长阻塞 Executor worker、第二次 SIGTERM、SQLite 长锁与 Armbian systemd 10 秒停止预算仍未验证。Stage 0 继续 `IN_PROGRESS / DRAFT / NOT EXIT`。
- **当前硬门槛：** `Stage 0 Exit → Framework Design Freeze → Implementation`。Stage 0 六条审计线满足各自 Exit 条件后，才进入 Framework Design Freeze；框架设计冻结通过后才进入 Implementation。不得把 Python 三服务退出子项通过等同 Stage 0 Exit。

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
| TS-NET-01 | AUDITING / IN_PROGRESS（P0；Stage 0 未退出） | **生产已同步两项即时 P0 修复**：Outbox `sent`/fragment ACK gate 与无有效 LAN Path 的 Primary ingress Lease/MulticastLock 准入；生产 CI Run `48318266939` attempt 2 8/8 success。ACK Receipt、Fragment final sender gate、Python P0 Harness 等仍有隔离证据；Listener rebind 代际交接、双机闭环与其他网络矩阵仍未完成 | 两项修复 `PRODUCTION_SYNCED / CI_PASSED`；尚未 `DEVICE_VERIFIED`；Stage 0 仍 OPEN | 生产合并提交 `8b38832d68888fe81877a063ff8ea98e09d9e5fe`；PR [#3](https://github.com/shua00/rebackmyphone3/pull/3)；候选 CI Run `48317588774` 8/8；生产分支 CI Run [48318266939](https://github.com/shua00/rebackmyphone3/actions/runs/48318266939) attempt 2 8/8；APK artifact 818,564 bytes / ID `16293167416` | 下一步：按当前生产 HEAD 建立统一隔离候选，集中纳入已验证的 ACK Receipt、ServiceRegistrationGate/注册销毁保护、Listener 无效 8 秒重调度清理；逐项核对共同基线与测试证据，不混用旧 `registrationLock` 候选。之后完整 CI，再做一次 ZTE↔Note8 双向消息/InBox/ACK/Outbox 闭环。Stage 0 不因本批而退出 |
| TS-NET-02 | AUDITING / STATIC_REVIEW_REFRESHED | 当前生产 Blob 已复核：Secondary Listener 只发本路径 peer.hello；空目标首发 payload 仅发 primary；Primary bind/publish 失败时 Secondary 健康不能打开 Outbox send path；固定 target 已有 secondary RouteBinding 时可单播/有界 fallback | 只读 E2 审计；未授权生产实现 | TrackingService Blob `8be30a62c67033284ff141fd04ce508866f11101`；LanChatListenerPathPlan `a4c927f2a7a6c3e7d1269075a67e62e6c8396454`；LanAdaptiveRouteSelector `b87b4e3d60a53968ab2f5d71753f8f35a47abff7`；事件 GOV-2026-12-08-004 | 先定义多路径首发与 Primary-loss 语义，再做隔离 characterization/positive-control 矩阵；保持 WINDOW absolute deadline 与 late-recipient 禁止规则，不实施生产修复 |

## 5. 测试仓库开放PR快照

以下是建立总控时核实的快照；恢复工作时必须重新查询，不可把它视为永久实时状态。

| PR | 状态 | 专题/分支 | 备注 |
|---|---|---|---|
| [#1](https://github.com/shua00/rebackmyphone3test/pull/1) | Draft / Open / 未合并 | WifiLock历史隔离验证 | 对应生产候选已同步并通过生产CI；需后续确认PR作为历史验证记录还是仍需独立验收，不将其当作待同步代码 |
| [#2](https://github.com/shua00/rebackmyphone3test/pull/2) | Draft / Open / 未合并 | TS-DB-07 | 8/8 CI通过，独立审查阻塞；不合并、不生产同步 |
| [#4](https://github.com/shua00/rebackmyphone3test/pull/4) | Draft / Open / 未合并 | TS-LC-01/02旧候选 | 与当前隔离分支候选设计不同；不混用证据 |
| #3 | Closed | 旧TS-LC基线候选 | 已关闭且未合并；其CI不作为当前候选证据 |

## 6. 当前执行顺序

1. **P4-19 关闭后，先完成 TS-NET-01 Python 真实 Listener 服务级 Harness 后续复现：** 重点是 Listener rebind 时旧 Socket 与已排队 Dispatcher 任务的 generation/ownership 交接，以及 Armbian systemd 实际 SIGTERM/StopTimeout、不可结束 HTTP handler/SQLite 调用的硬停止预算。复用固定生产 Baseline 与隔离 Candidate，先形成可重复服务级证据和边界报告；在此之前不并行扩大其他局部审计，不先跳到修复/设计，不修改生产 runtime/tests/protocol/schema/dependencies。P0-1～P0-5 和 P4-15 已有的 CI 证据不能替代这些未覆盖场景。
2. TS-LC-01/02：隔离并发注册-destroy回归已通过Run `47008816846`（#74）；保留独立审查、真机/OEM验证阻塞，不同步生产。
3. TS-LISTENER-01：Run `46883571471`第二次尝试8/8成功；记录首次失败为Robolectric Maven依赖下载连接重置，不修改业务代码；保留独立审查、真机/OEM验证阻塞。
4. TS-DATA-02隔离候选CI与rename失败/回滚恢复注入完成；最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a`，Run `47047132814` 8/8 Jobs通过。ZTE A2023BH Android 11已完成单设备局域网日志上传/清理现场验证，详细证据见测试仓库专题报告和事件 `GOV-2026-12-03-011`；其他设备、网络类型、真实中途断连、长期增长及A级独立审查仍待完成。生产代码未修改，不合并、不生产同步。
5. TS-NET-02 的多路径首发/Primary-loss 审计暂缓；仅在上述 Python Listener Harness 服务级复现和边界报告完成后，按 Stage 0 总控重新排序，不与 Harness 后续并行。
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

- **最新动态证据（2026-12-05）**：测试仓库隔离分支 test/ts-net-01-p0-ingress-lease-20261205 提交 34bb10e7e04480b1ee4064d8d437170c0034a46b，Actions Run [47509156653](https://github.com/shua00/rebackmyphone3test/actions/runs/47509156653) 8/8 Jobs 成功。P0-1 endpoint 回退在 chat.py/rescue2.py/server2.py 动态复现；P0-2 Server2 health 假就绪动态复现；P0-3 三服务 v2 与 Server2 legacy 退避期间旧 Socket 发送动态复现；P0-4 三服务旧 Dispatcher 任务跨 Listener 重绑后继续持久化并尝试经旧 Socket ACK。Python 全量 615 项通过、1 项跳过。以上是隔离测试对生产源码 Blob 的动态复现，不代表生产代码已修复或生产分支 CI/真机验收通过。
- **统一根因方向**：Python 缺少贯穿 ingress、Dispatcher、Socket 退役、Peer endpoint 写入和 ACK 的不可变 Listener/Socket 世代上下文；durable message claim、route mutation、ACK send 必须分开授权。详见专项计划 §0.32。
- **新增待验证项**：nonce challenge 将新 endpoint 激活后，旧 Message lane 的 suspect 写入是否覆盖/降级 active route；Fragment 跨世代语义、ACK 真实送达和 Android 对照尚未完成。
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
- **已完成的跨端动态证据更新（2026-12-07）**：P0-1b（新 endpoint B 已 nonce-verified active 后，旧 Message lane A 覆盖并降级 route）与 P0-1c（旧 Listener challenge nonce 在重绑后被新 Listener 接受）此前已在 chat.py/rescue2.py/server2.py 隔离 subprocess 测试中动态复现；不是修复通过。Fragment 首批跨 Listener 世代测试现已进入最终隔离 CI：Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856)，最终 head SHA `c6c53cc13010e27e335033066efacaad1701b057` 精确匹配，Python 639 tests / 1 skipped；其中 `test_p0_fragment_durable_store_survives_listener_rebind_but_old_fragment_ack_is_rejected` 与 `test_p0_fragment_completed_claim_can_drain_but_final_ack_uses_retired_socket` 均实际执行通过，覆盖 chat/rescue2/server2。前者验证首片段持久化跨 Listener rebind、当前 Listener 接收尾片段并完成 durable claim、旧 Fragment ACK 仍尝试旧已关闭 Socket；后者验证 complete-message claim 后旧任务 drain 时最终 ACK 仍走 retired Socket。该结果是隔离测试对现有生产源码行为的动态证据，不代表生产已修复。
- **最新 Android challenge 竞态证据（2026-12-07）**：`peerAckRevokedDuringSqliteUpsertCommitsOnlyUnadmittedRouteHint()` 已在隔离分支用第二 SQLite writer connection 动态注入 revoke-vs-upsert：撤销发生于 `upsertPeer()` 写事务期间，Peer row 可提交但 `verified_route_admitted=0`，post-store Context gate 阻止 Registry/cache/latch promotion。最终 Run [47766858427](https://github.com/shua00/rebackmyphone3test/actions/runs/47766858427) 精确 SHA 匹配且 8/8 Jobs success，Python 639 tests / 1 skipped。详见专项计划 §0.40.21。
- **最新 Android Fragment Context 证据（2026-12-07）**：`LanChatFragmentReceiveCoordinatorTest` 已增加 Inbox commit-vs-revoke 与 delivered completion probe 两段 ACK 间 revoke 的故障注入；最终隔离 SHA `f4962358877dfc4f8b43fb4600df35fd6cd3260c` 的 Run [47767702869](https://github.com/shua00/rebackmyphone3test/actions/runs/47767702869) 精确匹配且 8/8 Jobs success。结果：Inbox durable commit 可保留，但旧 Context 不发送 final ACK；replacement completion probe 可完成 final ACK且不重复 Inbox commit。详见专项计划 §0.40.22。
- **最新 ACK Receipt Socket 证据（2026-12-07）**：`authenticatedAcksQueuedBeforeSamePathRebindPersistWithoutOldSocketAuthority()` 已使用 CountingDatagramSocket，并等待 ACK Executor 与 Fragment continuation Executor 两个 barrier drain 后断言旧 Listener Socket sendCalls=0；已验证 Receipt 允许已准入 ACK 完成 durable mutation，但旧 Context 后续发送不被授权。最终隔离 SHA `0eceff2eced48d152b2763466215b9603941806f` 的 Run [47768514544](https://github.com/shua00/rebackmyphone3test/actions/runs/47768514544) 精确匹配且 8/8 Jobs success。详见专项计划 §0.40.23。
- **Late marker / WINDOW 审计更新（2026-12-07）**：隔离测试模拟 `markPeerRouteRegistryAdmitted()` 在 Owner/Lease revoke 后才完成，证明 DB marker 即使为 1，也不能让 retired Socket 通过 current Listener/Registry send gate；same-path replacement 仍可按既有 Path Generation 规则复用此前已验证 route。静态核验 `isDiscoveryPending()` 与事务内 `setTargets()` 双重检查绝对 deadline，compatibility cache 只能在未关闭的 discovery window 内影响 message-level recipient candidate，不延长窗口、不重写冻结目标，也不直接授权 UDP send。详见专项计划 §0.40.24。
- **历史下一步记录（截至 2026-12-07；已被后续工作推进，不代表当前任务）：** 当时仍待 marker transaction、Fragment/ACK 剩余调用链、Python shutdown、systemd、真机矩阵和 Stage 0 报告。其后 Python 三服务 shutdown 已在隔离分支接入统一退出流程并通过子进程验收，详见测试仓库 `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` 与 `TEST_EVIDENCE_REGISTER.md`；其余未决项仍须按当前治理总控核验，不能从此历史列表推断全部完成。
- **执行边界**：P0-1～P0-4、Fragment 及网络矩阵动态测试只在测试仓库隔离分支执行；生产仓库仅更新权威文档。阶段0退出前不改生产运行时代码、生产测试、依赖或协议，不接入 AP wildcard，不进行生产代码同步。


- **Python 生命周期历史证据（2026-12-07；后续已实施推进）：** `BoundedPacketDispatcher.submit()` 与 `close()` 的 admission 竞态及 close timeout 边界曾由 SHA `4ca0ceff37334ffb4fca49ca3cde6db88b2400de` / Run `47770271060` 动态复现。该记录是缺陷复现，不是当前未修复状态；其后统一 shutdown 状态机已在测试仓库隔离分支接入 chat.py/rescue2.py/server2.py，并由 Run `47801533284` attempt 2 验证成功。具体残余边界以测试仓库 Python shutdown 审计报告为准，生产运行时代码仍未同步。
- **systemd 现场边界校正**：旧文档曾声称 devicefinder.service 为 KillSignal=SIGTERM、TimeoutStop=10s、SendSIGKILL、Restart=always/3s，运行的是旧版 Server2 v2.5.13-r1；但未保留 unit 文件内容或原始 systemctl show 输出，且治理事件记录这些属性未知。该数值组降级为 HISTORICAL_CLAIM / NOT VERIFIED，不作为已确认属性或当前 10 秒预算。已确认的只有 unit 路径、root 下运行 /usr/bin/python3 -u /root/server2.py 与一次 systemd stop/start 观察；应用层 graceful drain 仍未证明。
- **阶段0历史任务状态（2026-12-07）**：当时的下一步是隔离实现有序 Python shutdown 状态机。该子任务随后已完成隔离接入与子进程 CI 验收；当前不再以“定义 shutdown 状态机”为下一步。真实部署 systemd unit 内容/有效属性、实际 stop budget、设备/OEM 网络矩阵及六条 Stage 0 审计线整体退出仍须单独核验。
- **本轮验证边界**：Run 47770271060 是测试仓库 Python-only CI；Android build skipped 不可描述为 APK 构建通过。所有隔离测试成功均不等于生产运行时代码修复、生产CI或真机验收。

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
- TrackingService 早期实施进度与历史证据索引：[TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md)；当前风险详情见 [审计与风险台账](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md)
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


## 6.5 TS-NET-01：Python 服务停服与 Dispatcher 生命周期补充（GOV-2026-12-04-035）

- **历史快照（2026-12-04，GOV-035 建档时）：** Python `chat.py`、`rescue2.py`、`server2.py` 没有统一 Stop Event / SIGTERM、SIGINT graceful shutdown 编排；server2 HTTP executor 与 health/UDP/后台 worker 未由统一流程收敛。该描述已由 GOV-2026-12-07-021 更新，不再代表当前隔离分支状态。
- **Dispatcher 证据更新：** close-vs-submit stranded queue 与 close timeout worker alive 已由确定性并发故障注入动态复现；修复候选已在隔离分支通过 CI，生产分支未修改。
- Android `TrackingService.onDestroy()` 的资源撤销、Ingress 停止、Executor drain、SQLite 延后关闭和 NetworkCallback 注销链仍需并发销毁测试及真实 Framework/OEM 验证。
- **Python 三服务最新状态：** chat.py、rescue2.py、server2.py 已在隔离分支接入统一 Coordinator，并通过真实子进程 CI；见 GOV-2026-12-07-021 与专项计划 §0.40.27。该结果不覆盖活动 HTTP handler 的全部 drain、第二次 SIGTERM、SQLite 长锁或 systemd 10 秒现场预算。
- **Android marker 最新状态：** markPeerRouteRegistryAdmitted() 第二 SQLite transaction 的真实 writer-lock / revoke 并发已在隔离分支通过，见 GOV-2026-12-07-022 与专项计划 §0.40.28；compatibility cache/WINDOW deadline 动态联合验证仍开放。
- **Android Store closer 边界：** daemon closer 按序等待 Executor；awaitTermination 没有总超时，被中断后继续等待。长期阻塞任务可能使 closer/Store 长期保留；不能以超时强制关闭 SQLite，须先建立 DB 使用者退出屏障。
- Stage 0 仍 `IN_PROGRESS / DRAFT / NOT EXIT`；Python 三服务子项通过不等于 Android destroy 并发验证通过，也不等于 Stage 0 Exit。
- 后续状态更新见 GOV-2026-12-07-021 / GOV-2026-12-07-022：Python 三服务停服与 Android marker commit-vs-revoke 子项已在隔离分支通过 CI；均不代表 Android destroy 并发、真实 systemd 10 秒预算或 Stage 0 整体完成。
- **2026-12-08 Python Baseline Harness 更新（GOV-2026-12-08-005）：** 三服务 P0-1～P0-5 现由同一真实 UDP/SQLite 测试矩阵分别运行精确生产源码快照与隔离 Candidate；生产 Baseline HEAD `1570d632f6be86a7895ad95b401b49706b90c13e`，隔离代码 SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6`，Run [47982911095](https://github.com/shua00/rebackmyphone3test/actions/runs/47982911095)。最终提交已修正 P0-4 用例的生产 Baseline 源码根目录，并精确命名 P0-5 发布窗口测试；详见事件 GOV-005、专项计划 §0.40.34 和隔离仓库 `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` §14。结果仅为固定源码快照 loopback 验证，不是物理 LAN/设备验收。
- 最新事件：[GOV-2026-12-07-022](GOVERNANCE_EVENTS/2026-12.md)；Python shutdown 见 [TS-NET-01 §0.40.27](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md)，Android marker commit-vs-revoke 见 §0.40.28。

- TS-NET-01 Android Outbox target 状态门禁缺陷与隔离回归：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-001`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.34。

- TS-NET-01 Android Fragment / ACK Context 传播静态审计：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-002`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.35。

- TS-NET-01 Outbox target 状态写入/读取完整性复核：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-003`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.36。

- TS-NET-01 Android 已入队 Fragment / Final Chat ACK 跨 Listener revoke 动态确认：[2026-12-06 专题审计记录](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-06-004`；详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.37。

- TS-NET-01 ACK ingress 动态复现的正向/认证负向对照：见 [2026-12-06 事件 GOV-2026-12-06-004](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.37.1。

- TS-NET-01 ACK ingress 动态矩阵（revoke/rebind、current-context 正向、错误 HMAC、错误 endpoint）：见 [2026-12-06 事件 GOV-2026-12-06-004](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.37–§0.37.2。

- TS-NET-01 ACK ingress revoke/rebind 缺陷及隔离 Receipt 修复：[2026-12-06 事件 GOV-2026-12-06-005](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.37–§0.38；最终隔离 CI Run [47612142323](https://github.com/shua00/rebackmyphone3test/actions/runs/47612142323) 8/8 Jobs success。**生产代码未修改。**

- TS-NET-01集中修复采用五批次 A生命周期/资源所有权、B Ingress/身份可信度、C消息持久化/投递状态、D Listener/Readiness、E跨端集成/资源治理；阶段0审计只完整建档一次，修复阶段按差异和定点证据推进。详见专项计划 §0.39、事件 GOV-2026-12-06-006。当前阶段0继续进行，生产运行时代码只读。

- TS-NET-01 Python 停服与 Dispatcher 审计：专项计划 §0.40，治理事件 GOV-2026-12-06-007。已动态确认 Dispatcher close-vs-submit 与 close timeout 边界；三服务真实信号退出和 systemd unit 仍待验证。

- TS-NET-01 Python 三服务入口/退出路径增量审计（2026-12-06 历史快照）：当时记录 chat/rescue2/server2 的退出清理缺口，并计划建立 subprocess SIGINT/SIGTERM harness。后续隔离分支已完成 shutdown 接入与子进程验收；当前状态以测试仓库 Python shutdown 审计报告及证据登记册为准，不能继续引用本条作为未实施结论。


- TS-NET-01 Python command feedback / Outbox reconciliation 风险及隔离回归：事件 [GOV-2026-12-06-008](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.2。生产 `server2.py` 存在候选反馈未按持久化回读状态筛选的静态风险；隔离分支已修正并通过 Run [47668543276](https://github.com/shua00/rebackmyphone3test/actions/runs/47668543276)。**生产运行时代码未修改，隔离修复尚未回灌。** Python 三服务存储恢复有增量证据，Android 命令中断窗口、资源预算和跨端 E2E 仍待完成。


- TS-NET-01 Android HTTP command interruption/restart：补充见 [GOV-2026-12-06-008](GOVERNANCE_EVENTS/2026-12.md) 与专项计划 §0.40.3。隔离 Robolectric 验证非 chat executing→uncertain 禁止重放、chat_msg stable-ID fallback 可安全重新进入 Inbox dispatch；Run [47669833785](https://github.com/shua00/rebackmyphone3test/actions/runs/47669833785) Android unit tests/APK build 成功。**开放风险：** command_feedback 的 SharedPreferences commit 失败不会阻止 dispatch，副作用执行中崩溃窗口尚未故障注入验证；阶段0第1批仍开放。


- TS-NET-01 Android executing feedback commit failure 故障注入与隔离 fail-closed 修复：见 [GOV-2026-12-06-008](GOVERNANCE_EVENTS/2026-12.md) 和专项计划 §0.40.4。旧逻辑重复副作用窗口已动态复现；隔离修复要求 executing marker 持久化成功后才启动非 chat dispatch。回归 SHA `776451d842ed13c1f4b1181ed31e3e314a1a70d4` 的 CI Run [47671484636](https://github.com/shua00/rebackmyphone3test/actions/runs/47671484636) 第2次尝试 8/8 Jobs success，Android unit tests/Debug APK/Slim Release 构建成功。首次 Windows Rescue2 Job 异常后定向重跑成功，首次失败原因未能判明。**仅隔离验证，生产运行时代码未修改、修复未回灌；阶段0第1批仍开放。**


- TS-NET-01 Python HTTP command feedback / Outbox 跨进程重启恢复补充：事件 [GOV-2026-12-07-001](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.5。隔离测试覆盖 accepted feedback 先于 Outbox row 落盘后重启重对账，以及 terminal failed 跨重启阻止迟到 succeeded 错误 ACK；Run [47710217105](https://github.com/shua00/rebackmyphone3test/actions/runs/47710217105) success，Python 639 tests / 1 skipped。**仅隔离测试，生产运行时代码未修改；阶段0第1批仍开放。**


- TS-NET-01 Android API 21/22 LAN 路径兼容门禁：事件 [GOV-2026-12-07-002](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.6。隔离提交 `f3e5d5e8ac08563203ad056e22332253db52b9c5` 的 Robolectric API 21/22 两条用例在 Run [47710592177](https://github.com/shua00/rebackmyphone3test/actions/runs/47710592177) 中实际执行并通过，Android unit tests/Debug APK 构建及 artifact 上传成功。**仅验证旧 API 分支门禁，不等于真机网络栈/OEM验证；生产运行时代码未修改。** 阶段0第2批仍开放，阶段0不关闭。


- TS-NET-01 API 23+ NetworkCallback/无互联网 Wi-Fi 覆盖差距：补充见 [GOV-2026-12-07-002](GOVERNANCE_EVENTS/2026-12.md) 与专项计划 §0.40.7。源码配置具备独立 Wi-Fi transport observer（不要求 INTERNET）和默认网络 observer；当前测试主要固定 SDK 34，API 23/24/25 及回调事件序列未覆盖。属于验证缺口，不是已复现生产故障；真机无互联网 Wi-Fi、VPN/蜂窝并存与热点事件仍待验证。


- TS-NET-01 Android API 23/24/25 LAN 路径门槛测试：补充见 [GOV-2026-12-07-002](GOVERNANCE_EVENTS/2026-12.md) 与专项计划 §0.40.8。隔离测试类纳入成功的 Android `testDebugUnitTest` 任务，Run [47715936027](https://github.com/shua00/rebackmyphone3test/actions/runs/47715936027) success，Debug APK artifact 上传成功；日志未逐项打印用例名称，按任务级证据记录。**仅 Robolectric API 门槛测试，不等于真机/OEM 网络行为验证；生产运行时代码未修改。** NetworkCallback 注册/注销及事件入口测试仍待补齐，阶段0继续开放。


- TS-NET-01 Android API 23/24/25 NetworkCallback 生命周期测试收口：事件 [GOV-2026-12-07-003](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.9。隔离测试在 Robolectric SDK 23/24/25 覆盖默认网络与 Wi-Fi observer 注册持有、应用 callback 四类入口直接调用、Service destroy 注销；最终 Run [47725934192](https://github.com/shua00/rebackmyphone3test/actions/runs/47725934192) 精确 SHA 匹配且整体 success，Android 511 tests、Debug APK、Slim Release APK 构建及 artifact 上传成功。**仅应用层/Robolectric 任务级证据，非真实 Android framework 事件投递或 OEM 真机验证；生产运行时代码未修改。** 无互联网 Wi-Fi/蜂窝并存、VPN/热点事件、注册失败回滚、回调并发及真机矩阵仍待验证；阶段0继续开放。



- TS-NET-01 Android NetworkCallback 成对注册失败回滚验证：事件 [GOV-2026-12-07-004](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.10。隔离 Robolectric SDK 23/24 通过默认 observer 失败与 Wi-Fi observer 失败回滚测试；Run [47731347729](https://github.com/shua00/rebackmyphone3test/actions/runs/47731347729) 精确 SHA 匹配且整体 success，Android unit test、Debug APK、Slim Release APK 构建及 artifact 上传成功。**仅应用层自定义 Shadow 故障注入，不等于真实 Android framework/OEM 注册失败验证；生产运行时代码未修改。** API25 单独失败注入、真机网络矩阵仍待完成，阶段0继续开放。


- TS-NET-01 API25 NetworkCallback 注销失败回滚残留风险：事件 [GOV-2026-12-07-005](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.11。隔离 Robolectric SDK23/24/25 注册失败回滚任务通过；SDK25 组合故障测试暴露注销异常后服务字段被清空、system-side Shadow 仍残留 callback 的句柄遗失风险。Run [47734868610](https://github.com/shua00/rebackmyphone3test/actions/runs/47734868610) 精确 SHA 匹配且整体 success。**生产运行时代码未修复；这是开放风险，真实 Android/OEM 注销失败行为未验证。**


- TS-NET-01 Android NetworkCallback 注销失败句柄保留与隔离重试修复：事件 [GOV-2026-12-07-006](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.12。隔离分支新增成对注册状态、安全注销与重试前清理；注销失败保留句柄、清理失败阻止重复注册。最终 SHA `e4f0328db40c53975e8f466f91f13325da18fb38` 的 Run [47737670315](https://github.com/shua00/rebackmyphone3test/actions/runs/47737670315) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及Python/模拟器任务通过。**生产运行时代码未修改、隔离修复未回灌。** Service destroy 时持续注销失败仍无 Service-owned 后续重试，真实 framework/OEM 行为及真机影响未验证；阶段0继续开放。


- TS-NET-01 Service 销毁后的进程级 NetworkCallback 接管：事件 [GOV-2026-12-07-007](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.13。隔离分支将两个 callback 改为 static/WeakReference，onDestroy() 失败句柄转交进程 owner，复用主 Looper Handler 做 1s/5s/30s/120s/600s 有界重试；新 Service 注册前先清理，失败则阻止叠加 observer。最终 SHA 0b9867e5705ca4c515554f6da06a62abefdd4564 的 Run [47746988524](https://github.com/shua00/rebackmyphone3test/actions/runs/47746988524) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及Python/模拟器任务通过。**生产运行时代码未修改、隔离修复未回灌。** 永久注销失败、真机 framework/OEM 行为及资源影响未验证；阶段0继续开放。


- TS-NET-01 Android Wi-Fi / VPN transport admission 与默认网络诊断分类：事件 [GOV-2026-12-07-008](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.14。源码确认无 INTERNET capability 的 Wi-Fi 仍可进入 LAN PathSet，VPN transport（包括 VPN+Wi-Fi 组合）被 LAN predicate 排除；发现默认网络快照原先可能将 VPN+Wi-Fi 混合能力标成 WIFI，隔离分支改为 VPN 优先。最终 SHA d0530f52a95744f5b52fda3b1fb28025be0e8b12 的 Run [47752175749](https://github.com/shua00/rebackmyphone3test/actions/runs/47752175749) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及artifact上传成功。**测试为 Robolectric 应用层布尔 transport predicate/helper，不等于真实 NetworkCapabilities 或 Android 网络事件验证；生产运行时代码未修改、隔离修正未回灌。** VPN underlay、split tunnel、无互联网 Wi-Fi、STA/AP热点广播及OEM接口仍待真机验证；阶段0继续开放。


- TS-NET-01 STA/AP 热点事件与 PathSet 收敛：事件 [GOV-2026-12-07-009](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.15。隔离分支修复 hotspot-path-refresh 未进入 coalesced maintenance allowlist 的问题，突发事件最多形成一次排队刷新及一次新快照 rerun；新增 SDK23/25/33 Receiver 应用层测试和 STA/AP PathSet 出现、消失、STA 切换测试。最终 SHA 2b0c78996de6cf1bf492bcf1b2b7fafefe4e8083 的 Run [47755582691](https://github.com/shua00/rebackmyphone3test/actions/runs/47755582691) 8/8 jobs success，Android unit-test、Debug APK、Slim Release APK及跨平台 Python/模拟器任务通过。**Receiver 测试直接调用 onReceive，不等于 OEM 广播实际投递；PathSet 测试不等于真实接口枚举；生产运行时代码未修改、隔离修复未回灌。** 真机 STA/AP、热点广播、UDP/Listener 收敛仍待验证。


- TS-NET-01 本地网卡枚举完整性与 AP 候选误判审计：事件 [GOV-2026-12-07-010](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.16。只读对照生产/隔离源码发现：单接口 `NetworkInterface.isUp()` 异常会被静默跳过，可能把不完整枚举当成 AP 消失；本地私网接口候选未充分区分 Ethernet/bridge/虚拟/OEM 接口，多候选时 PathSet fail-closed。现有测试未直接覆盖系统 ConnectivityManager 与 NetworkInterface 枚举。**本批无运行时代码修改、无新 CI；仅记录静态风险，尚未真机复现。** 下一批在隔离分支抽取可注入枚举边界并补齐异常/混合接口测试；生产代码保持只读，阶段0继续开放。

- TS-NET-01 本地网卡枚举不完整快照 fail-closed 隔离修复：事件 [GOV-2026-12-07-011](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.17。隔离分支通过可注入 InterfaceSnapshotSource 将逐接口状态检查异常、null/身份缺失快照视为不完整并向上失败；新增 LanNetworkInterfaceEnumerationTest。最终 SHA `e1ba927f6f7995404720be7322caf5189c00aa74` 的 Run [47762450842](https://github.com/shua00/rebackmyphone3test/actions/runs/47762450842) 精确匹配且 8/8 Jobs success，Android unit-test、Debug APK、Slim Release APK及artifact上传成功。**生产运行时代码未修改、隔离修复未回灌；R1 生产风险未关闭，R2（Ethernet/bridge/虚拟/OEM候选身份过宽）仍开放，真机矩阵未完成；阶段0继续进行。**

- TS-NET-01 AP 候选身份精确性审计：事件 [GOV-2026-12-07-012](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.18。静态审计确认唯一 Ethernet/bridge/虚拟私网接口可能通过现有 local-interface candidate 准入；多个候选还可能阻止整个 PathSet（包括 STA）发布。项目 API21+ 兼容范围内尚无已证实的普通应用跨 OEM 通用 AP interfaceName 公共来源；不采用接口名猜测或隐藏 API extras。**本批只读审计，未修改运行时代码；R2 仍开放，R1 未移植生产，真机矩阵未完成，阶段0继续。**

- TS-NET-01 R2a：排除 ConnectivityManager 已表示的非 Wi-Fi 接口候选：事件 [GOV-2026-12-07-013](GOVERNANCE_EVENTS/2026-12.md)，专项计划 §0.40.19。隔离分支最终 SHA `c6c53cc13010e27e335033066efacaad1701b057` 的 Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856) 精确匹配且 8/8 Jobs success；Android unit-test、Debug/Slim Release APK、artifact上传成功。该修正仅排除 ConnectivityManager 已表示的非纯 Wi-Fi 网络接口；未表示的 bridge/虚拟/OEM接口仍可能误准入，R2 仍开放。生产运行时代码未修改，真机矩阵未完成，阶段0继续。


- **GOV-2026-12-08-001：** WINDOW recipient deadline / Store transaction gate 动态验证。隔离 SHA `72f4c66e7e14496a5b66cedfb9fec1dcf25bd4a1` 的 Run [47916893507](https://github.com/shua00/rebackmyphone3test/actions/runs/47916893507) 8/8 Jobs success；Android testDebugUnitTest、Debug/Release APK、Python 650 tests / 1 skipped、双平台模拟器和 Rescue2 参考模型通过。只证明真实 Store transaction 在 deadline 过期后不新增 recipient、不延长 deadline；不等于完整 compatibility cache/UDP handler 端到端竞态。生产 runtime 未修改；Stage 0 继续 IN_PROGRESS / DRAFT / NOT EXIT。

- GOV-2026-12-08-002：Fragment continuation 在 Store 读取完成、最终 Path read gate 等待期间撤销 Owner/Lease 的动态验证。隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2，Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174) 8/8 Jobs success；Android unit tests、Debug/Release APK、Python、双平台模拟器/Rescue2参考模型、Windows Socket Binding 通过。测试真实旧 Socket 在 revoke 后仍打开，但 UDP receiver 收到 0 个 Fragment 数据报；外层 HMAC packet decode 由既有 ingress 测试覆盖。生产运行时代码未修改；该子项 ISOLATED_VERIFIED，TS-NET-01 与 Stage 0 仍 OPEN / NOT EXIT。


- **GOV-2026-12-08-003：** ACK Receipt 的消息级持久化与旧 Listener 发送权分离。真实生产 packet handler 收到 HMAC Fragment ACK 与 chat.ack，旧 Owner/Lease revoke 后 ACK worker 仍可完成两类消息级持久化，但旧 CountingDatagramSocket.sendCalls=0；同路径替代 Listener 正向控制成功。证据包含在隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2 的 Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174) 8/8 Jobs success。生产 runtime 未修改；Stage 0 仍 OPEN / NOT EXIT。


## P4-10 文档审计状态：LAN P2P TODO 分组映射（2026-12-08）

- 已新增 `docs/LAN_P2P_TODO_AUDIT_MAP.md`，以生产 `LAN_P2P_TODO.md` 为权威审计对象，建立二级主分组/下级标题层级、checkbox 计数及 A-E 文本初判分类。
- 当前结构口径为 65 个二级主分组、20 个下级标题节点（共 85 个标题节点）；574 项 checkbox 中 335 已勾选、239 未勾选。P4-09 曾记录的 74/65 标题分组数已在 P4-10 更正，checkbox 数量不变。
- A-E 分类只是标题/文本初判，不是逐项源码审计结论。全部分组仍缺少逐项生产源码 Blob、隔离 Candidate SHA/CI、真机/端到端证据绑定；不得据此更改 checkbox 或授权 backlog 实施。
- P4-10 仅修改 Markdown；生产运行时代码、测试代码、协议、数据库结构、依赖和 workflow 未修改。
- Stage 0 状态保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。Stage 0 Exit 后必须先完成 Framework Design Freeze。


## P4-11：P0 TODO 分组与 Python Listener 服务级证据（2026-12-08）

- 对 `LAN_P2P_TODO_AUDIT_MAP.md` 的 P0 主分组做条目语义人工复核，纠正分组 1、7、12 的标题关键词误分类；当前 A/B/C/D/E 主分组数为 12/44/3/3/3。
- Python Listener P0 Harness 的隔离 Candidate 为 `07aadce80e2657de1951daeb0d9ff54adaff57b6`，Run `47982911095` 的 head_sha 与 Candidate 精确一致（7 Jobs success、Android Build skipped；Python 652 tests / 1 skipped）。
- 固定生产 Baseline `1570d632f6be86a7895ad95b401b49706b90c13e` 中五个 Python 文件的 fixture/Baseline/当前生产 Blob 全部一致；因此 P0-1/1b/1c/2/3/4/5 复现对当前生产 Python 源码具有直接关联，但没有证明修复已实施。
- P0 Harness 只覆盖真实子进程、UDP loopback、SQLite 等服务级场景；不覆盖 #1035 双 Android 物理 LAN、STA/AP 热点、Android OEM 或 Armbian systemd。
- 本轮只更新 Markdown。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；生产运行时代码、测试代码、协议、schema、依赖和 workflow 保持未修改。


### P4-11 补充：Android P0-A 组件代码与自动化证据

- 分组 2 已补充 TrackingService、LanAdaptiveRouteSelector、LanChatPathRegistry、LanChatListenerRuntime、LanPathLifecycle、LanPathGenerationRegistry、LanPathResourceOwner、LanDispatchGate 的当前 Blob 身份及相关单测文件。
- 当前代码可证明单 Listener 快路径和多 Listener bounded fallback selector；TrackingService fallback 由主发送异常 catch 触发。尚未找到 ACK timeout 直接调用该 fallback 的证据，不能把该 TODO 项整体视为完成。
- Run 47125149014 head 660d8ee554072b61138f6bc9e2bbd3a9a85a2488，8/8 Jobs success，Android build success；此 SHA 到当前生产 HEAD 的 compare 仅 docs 变化。
- 真实普通路由器多设备 Android/Python 快路径、跨平台统一状态语义、Rescue2/Server2 P0-C 仍未验收。


### P4-11 补充：#1035 普通 LAN 回归基线

- #1035 的 Push Run 45754370135 为成功的 CI/build 证据，不是现场双手机测试。历史双 Android 对讲成功只作为旧版行为基线。
- 当前 V2 与 #1035 的 endpoint fallback 差异已在 TODO 审计映射中记录；受限单 Listener fallback 要求有效认证租约、Service/Listener/Path Generation、唯一 Listener 和当前 subnet 全部匹配。
- 当前相关代码/测试由 Run 47125149014（8/8 success，Android build success）覆盖；此后至当前生产 HEAD 仅 docs 变化。
- 真实双 Android 普通 LAN 双向发现、消息/ACK 闭环仍未重新验收；分组 1 继续 0/6。


## P4-12：分组 7/12 产品验收证据边界（2026-12-08）

- 分组 7 当前 9/10 的代码/组件勾选不能代表产品闭环完成。配对握手、Host/Initiator 与 loopback 控制通道有 Java 自动化覆盖，但当前版本双 Android 真实 LAN 配对、双端 SAS、凭据提交/拒绝/取消、消息/文件及网络恢复闭环尚无可绑定的完整真机报告。
- 分组 12 当前 1/8。Python 三目标固定收件人账本测试、三节点确定性仿真、Android-Python golden vectors/socketpair 分别提供账本、模型和协议字节层证据；均不能替代三台真实 Android 或 Android APK↔Python 服务的真实 LAN 双向联测。
- LAN_P2P_REAL_DEVICE_ACCEPTANCE_PLAN.md 仍为待执行；仿真文档明确不模拟 Android 网络栈、OEM STA/AP 和真实路由器行为。
- 本轮只进行证据审计和文档记录，不修改生产运行时代码、测试代码、协议、schema、依赖、workflow 或 TODO checkbox。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。

## P4-12 补充：P0-B/P0-C Python 与 Rescue2/Server2 实现边界

- Python IPv4 interface enumeration、peer-wide endpoint/active lease 与 nonce challenge 已存在，但尚未形成 Android path-scoped RouteBinding/Path Generation 的跨平台等价契约；network_scope 当前写入也未提供独立 Path Identity/Generation。
- Rescue2/Server2 的 v2 LAN chat discovery/ACK、Server2 HTTP pending command queue/TTL/feedback 是既有局部能力。它们不证明普通管理命令的同 commandId UDP/HTTP/session 回退、统一状态账本、热点 NAT 主动出站会话或双向文件互传闭环。
- Rescue2 旧管理命令 UDP send 与 v2 chat 的 socket/协议/账本不同；Server2 chat_msg fallback 的共享 message_id 也不能外推为一般 command routing。
- 当前判断：P0-B 设计原则已有、跨平台实现语义未对齐；P0-C 局部能力已有、统一业务路由与真机闭环未验证。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。

## P4-13：测试仓库隔离候选差异与复用边界（2026-12-08）

- 测试仓库已存在 Python ProcessShutdownCoordinator、chat.py/rescue2.py/server2.py 进程级 shutdown 接入，以及真实子进程/Socket/Worker 释放测试；相关隔离提交分别通过增量 CI。生产分支对应源文件 Blob 不同，尚未同步。
- Android 隔离分支存在额外的 non-Wi-Fi transport candidate 排除策略和 matrix tests；较早版本 APK 构建成功，但最终排除策略精炼提交的 Build APK 失败，不能直接复用或合并。
- 上述候选属于进程生命周期治理和 Android transport 分类，不等于 P0-B 跨平台 path state/lease/decision 契约，也不等于 P0-C UDP/HTTP/session 统一命令路由与热点/文件真机闭环。
- 当前测试分支的 Python peer 表仍以 receiver_scope+peer_id 为主键，network_paths 模块 Blob 与生产相同；未发现 Peer×Path Identity/Generation schema/状态机候选。
- 生产 runtime、tests、protocol、schema、dependencies 保持只读；不改 TODO checkbox。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


## P4-14：Python 三服务 shutdown 隔离候选完整性审查（2026-12-08）

- 测试候选代码身份与 CI：shutdown 接入 SHA `2757688ad3d52df55fa912f688c0a8756cbab69d` / Run `47801533284` attempt 2 success；后续 Python Harness SHA `07aadce80e2657de1951daeb0d9ff54adaff57b6` / Run `47982911095` success。后续 Run 的 Android Build skipped；不表述为 APK 构建通过。
- 复核发现 Rescue2 SIGTERM handler 覆盖 Event-only handler 并抛出 KeyboardInterrupt，第二次 SIGTERM 可中断清理；chat/Rescue2 活动 HTTP handler、Recovery Worker 的 SIGTERM 并发、Server2 health/UDP bind 失败/SQLite 长锁、Listener rebind 与排队任务所有权交接仍缺测试。
- Dispatcher drain 超时只报告、不强杀 handler；STOPPED 不代表所有 Worker 已退出。Server2 活动 Socket 关闭测试只覆盖 socket recv 阻塞，不代表任意业务 I/O 可在 7.5 秒预算内完成。
- 本轮只更新生产治理 Markdown。生产 runtime/tests/protocol/schema/dependencies/workflow 与隔离候选均未修改；候选未获生产同步授权。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## P4-15：Python 三服务服务级 shutdown 故障注入与隔离修正（2026-12-08）

- 测试仓库隔离分支 `test/ts-net-01-p0-ingress-lease-20261205` 最终 HEAD：`0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`；生产分支基准 HEAD：`4824334e8a80edef7f869ffce1c1dcd62c64a417`。测试分支相对 P4-14 基准仅修改 3 个 Python runtime 文件和 3 个测试文件；生产对应源码 Blob 仍不同，未同步。
- 关键候选修正：
  - Rescue2 SIGTERM 菜单中断改为 one-shot：第一次 SIGTERM 可中断阻塞 input；后续 SIGTERM 只保留关闭请求，不再二次抛出 KeyboardInterrupt。
  - Rescue2 ThreadingHTTPServer 关闭时等待活动请求线程完成（daemon_threads=false / block_on_close=true），避免日志上传/报告 handler 作为 daemon 线程被静默遗弃。
  - chat.py、rescue2.py、server2.py 将 join 后仍存活的 Worker/连接反映到 shutdown report 的 timed_out/errors；Server2 对线程、HTTP executor、活动连接和剩余 Future 做统一检查。
- 新增服务级回归覆盖：Rescue2 双 SIGTERM 在 Dispatcher drain 中发生；chat 活动 HTTP handler + 真实 Recovery Worker 的 SIGTERM；Rescue2 活动 HTTP handler + 真实 Recovery Worker 的 SIGTERM；Server2 health/UDP bind 冲突下关闭；Server2 SQLite schema writer lock 下仍存活的 UDP startup worker 必须被报告为 timed_out；Dispatcher drain timeout 后仍撤销发送并关闭真实 UDP Socket，报告保留 timeout 结果。
- 最终 CI：Run [`48027387023`](https://github.com/shua00/rebackmyphone3test/actions/runs/48027387023)，head SHA 精确匹配 `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`，整体 success；Python 659 tests / 1 skipped，Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 reference model 均成功；Android Build 按路径过滤 skipped（不是 APK 构建成功）。
- 故障注入红绿证据：双 SIGTERM 在旧 handler 下复现子进程退出码 -2，one-shot handler 修正后通过；Rescue2 active HTTP handler 在 daemon 线程配置下于 server_close 后仍被遗弃，改为非 daemon + block_on_close 后通过；SQLite writer lock 场景曾显示 UDP Worker 存活但 report timed_out=false，加入资源存活聚合后通过。上述缺陷均只在隔离分支修正。
- 当前仍未验收：Listener rebind 时旧 Socket 与已排队 Dispatcher 任务的代际/所有权交接；Armbian systemd 实际 SIGTERM/StopTimeout 与部署日志；长时间不结束的 chat/Rescue2 HTTP handler 是否有可接受的硬上界。Rescue2 block_on_close 会等待活动请求结束，但本批没有证明任意客户端永不结束时仍满足固定总停止预算。SQLite lock 测试证明 report 能诚实标记 timed_out，不代表被阻塞 Worker 可被强制终止。
- 生产 chat.py/rescue2.py/server2.py Blob 仍分别为 `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c`、`80817b4dfb5b5e39d197c0d627440f62950abaab`、`72b4709d5a78583af022e0e034a161dc44978d91`；测试候选 Blob 与之不同。候选仅为 `ISOLATED_VERIFIED`，未获生产同步授权。
- 本批没有修改生产 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox；Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`，不构成 TS-NET-01 Exit 或 Framework Design Freeze。


## P4-16：生产与测试仓库全量文档文件树盘点（2026-12-08）

- 新增 [DOCUMENT_INVENTORY_2026-12-08.md](DOCUMENT_INVENTORY_2026-12-08.md)，保存两仓库实时文档路径、Blob SHA、字节数、同名差异和独有文件。
- 快照 HEAD：生产 `b68b4ab9e2e1123b770cb770c9f83af07992206b`；测试 `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`。
- Markdown 计数：生产 58（`docs/` 57 + 根目录 1）；测试 54（`docs/` 53 + 根目录 1）。同名路径 51，其中同 Blob 42、Blob 不同 9；仅生产 7、仅测试 3。另有 3 份根目录 TXT 文档型文件两边同 Blob；requirements TXT 不计入文档数。
- 生产根目录 `RESCUE2_RDS1_REFERENCE_MODEL.md` 与 `docs/RESCUE2_RDS1_REFERENCE_MODEL.md` 同 Blob，列为重复入口候选；未删除。
- 文件树完整（Git tree `truncated=false`）。本批仅做文件身份盘点；不推断文档用途、不自动覆盖同名差异、不修改测试仓库或 TODO checkbox。
- 下一批 P4-17 对 112 份 Markdown 及 3 份文档型 TXT 逐份核验用途、权威性、状态日期、适用仓库、引用和历史快照；P4-18 才据此整理统一目录。Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## P4-17：双仓库专题文档内容审计与全分支盘点（2026-12-08）

- P4-17 文档/分支审计比较基准：生产 feature/lan-p2p-v2-only SHA 7f429fa3cd3fb8f6cc1a4823854528fe5657fc86；测试隔离分支 test/ts-net-01-p0-ingress-lease-20261205 SHA b249b99b2ebd41f4360117477e6614497500f333。随后生产分支仅追加本批治理 Markdown 记录；这些 SHA 是审计基准，不是本条记录提交后的当前 HEAD。恢复时必须重新查询实时 HEAD。
- P4-17 已完成 20 份同名不同 Blob 文档/文本文件的职责与历史边界分类，并分类 9 份生产独有、3 份测试独有文档；不采用整文件镜像覆盖策略。
- 两分支文档树：生产 60 Markdown + 5 TXT；测试 54 Markdown + 5 TXT；共同文档路径 56（同 Blob 36、不同 Blob 20），仅生产 9、仅测试 3。最新明细见 DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md。
- 已核验双仓库全部分支：生产 7、测试 20，共 27 个；27 个 Git Tree 均未截断。分支登记册记录的分支数量 7/20 仍正确；HEAD、compare、PR/Push CI 快照已更新到 REPOSITORY_BRANCH_REGISTER.md §7。
- P4-17 仍未完成：两份 README 的 68/62 个相对链接目标均已核实存在，测试 README 已含 TEST_EVIDENCE_REGISTER、TS_DB_06 与 Python shutdown 报告入口；但所有专题文档内部相对链接/锚点扫描、目录入口覆盖检查及 P4-18 有限免责声明/目录同步仍待完成。P4-18、P4-19 尚未完成，不能宣布文档治理结束。
- 本批只更新生产治理 Markdown；未修改测试仓库、运行时代码、测试代码、协议、数据库 schema、依赖、workflow 或任何 TODO checkbox。文档提交没有匹配的 Push Run 时必须记录为“未触发/未找到”，不得称 CI 通过。
- Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT；Stage 0 Exit 后先完成 Framework Design Freeze。


## P4-18：双仓库统一文档目录与有限免责声明同步（2026-12-08）

- 已新增 DOCUMENT_CATALOG_P4-18.md，按文档名称、用途、仓库范围和权威边界整理双仓库文档，并列出根目录历史文档与依赖清单的区别。
- 生产 README 已链接统一目录和 P4-17 实时文档清单；测试 README 已链接生产统一目录和 P4-17 清单，原有测试专属证据入口保持。
- 测试仓库已按 P4-17 审计结论补充有限历史/安全免责声明，并修正 Simulator Cross-Platform Run Guide 重复章节编号；没有整文件镜像覆盖。
- 目录链接验证：统一目录 68 个链接、生产 README 73 个链接、测试 README 65 个链接均无缺失目标。外部网站可用性和全部专题文档内部锚点仍待 P4-19。
- P4-18 目录与有限免责声明整理完成；P4-19 双仓库最终验收尚未完成，不宣布文档治理整体结束。所有变更仅为 Markdown/TXT；未修改 runtime、tests、protocol、schema、dependencies、workflow 或 TODO checkbox。docs-only commits 没有匹配 Push Run，不表述为 CI 通过。
- Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT；Stage 0 Exit 后先完成 Framework Design Freeze。


## P4-19：双仓库最终验收（进行中，2026-12-08）

- 已扫描生产 61 份 Markdown、测试 54 份 Markdown，以及两边各 3 份文档型 TXT 的相对 Markdown 链接路径；唯一发现的 3 个根目录 RDS1 副本路径问题已在生产/测试两边修复，复查各 37 个链接无缺失。
- 本地锚点扫描发现并修正生产 README 指向工程方法归档第 41 节的日期后缀缺失；其余本地锚点扫描未发现其他引用。
- P4-18 后文档路径比较：共同路径 56（同 Blob 41、不同 Blob 15），仅生产 10、仅测试 3；全仓库共同路径 302（同 Blob 266、不同 Blob 36）。
- 外部 GitHub 引用核验：生产高引用文档 148 个唯一 GitHub URL 见 DOC-033；测试分支 15 份差异文档的 95 个唯一 URL 已在 DOC-051 全量分类核验（91 个 Actions Run：89 success/2 failure，均 completed；1 个 PR；3 个 blob）。DOC-048 的 30 个测试独有证据 Run、DOC-049 的 6 个上游仓库根入口和 DOC-050 的 20 个样本均保留各自范围，不重复相加。非 GitHub URL 抽取已覆盖生产 61 份 Markdown、测试 54 份 Markdown及两边各 3 份根目录 TXT；4 个 Android/AOSP 文档链接可访问，历史 endpoint dingwei.bai001.de5.net 仍标记 LEGACY_ENDPOINT / NOT_VERIFIED。
- 文档范围校准（DOC-064）：IPMsg 研究文件已合并并删除重复入口，生产/测试当前权威树分别为 65/58 份 Markdown/TXT；此前 DOC-062 的 66 份 URL 分组数据仍保留为历史批次，不得直接当作当前全集。必须重新按 65 份生产文档提取、跨组去重并核对 Actions Run 差集，再继续剩余命令/路径/日期状态终审。
- 命令/路径/安全/日期状态复核进度：DOC-052 已核验 ADB Cheat Sheet 的 18 个 TrackingService action 名称与源码映射，并将三节点仿真命令改为 build.yml 实际 runner；TrackingService exported=false 导致 ADB shell 启动兼容性仍 NOT DEVICE VERIFIED。DOC-054 校准 R-08 WINDOW 单策略并记录创建时 deadline 与当前实现的差距。DOC-056 将缺少原始 systemctl show/unit 内容的 10s stop timeout 记录降级为 NOT VERIFIED；DOC-057 已对 66 份 Markdown/TXT 做凭据模式扫描，未发现非占位字面凭据候选，但不等于完整 secret scanning。其余专题文档正文命令参数、手工路径、日期/状态一致性和最终接续入口仍待终审；P4-19 仍 OPEN。
- 最终 compare 边界复核（更新前实时快照）：生产基准 7f429fa → HEAD 88f3966061a87fe0cd74331cc32c1cfe6ad27066 为 ahead 45 / behind 0、8 个文档文件变化；测试基准 b249b99 → HEAD 0e652d5 为 ahead 12 / behind 0、12 个文档文件变化，全部为 Markdown/TXT。生产 PR #1 Open 且 head SHA 与更新前生产 HEAD 一致。生产 Push Run=0、Check Runs=0；docs-only 未触发 CI，不表述为 CI 通过。本次治理记录提交会推进生产 HEAD，恢复时重新查询。详细见 DOCUMENT_AUDIT_REGISTER.md DOC-032 至 DOC-036。
- Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT；Stage 0 Exit 后先完成 Framework Design Freeze。


- 历史恢复核验快照（2026-12-08，已由 DOC-055 更新）：此前生产 HEAD `7fb3d872681c16d110b055239b636edd8f37e987`、测试 HEAD `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c`；根目录 RDS1 副本三个 docs/ 相对链接在两个分支均已修复。最新分支名/HEAD、PR 和 CI 快照见 REPOSITORY_BRANCH_REGISTER.md §7.12。


- PR 实时快照补充：生产 PR #1 在 2026-12-08 核验时 head SHA `28561e9d8ff46c7eb33aa94072bbfa9149aca551` 与当时生产权威分支 HEAD 精确一致；该记录为审计快照，后续 docs-only 提交会同步推进分支和 PR head。详见 DOC-034。


- **P4-19 后的接续门禁（2026-12-08）：** 仅恢复 Python `chat.py` / `rescue2.py` / `server2.py` 真实 Listener 服务级 Harness 后续复现；不并行其他局部审计，不提前修复/设计，不修改生产运行时代码或测试。具体缺口与证据见 DOCUMENT_AUDIT_REGISTER.md DOC-038。

### P4-19 URL 核验补充（2026-12-08，DOC-051）

- 测试权威分支 15 份同名差异文档的 95 个唯一 GitHub URL 已完成分类核验：91 个 Actions Run（89 success / 2 failure，均 completed），1 个生产 PR #1（Open，head 与当前生产 HEAD 一致），3 个生产 blob 文件链接（均可读取）。DOC-050 的“其余 75 个 URL”按类型拆分校正为“其余 71 个 Actions Run”；95 个唯一 URL 中另有 4 个非 Run URL。
- 两个历史失败 Run 46545875291、46515256125 的失败均位于 Python communication services validation job；其余对应矩阵 job 成功、Android Build skipped。不得把历史 Run 统计等同于当前生产 HEAD CI。
- 这关闭的是该 15 份差异文档的 GitHub URL 目标核验，不代表全部专题正文命令、手工路径、日期/状态语义已终审。P4-19 仍 OPEN；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。
### P4-19 命令核验补充（2026-12-08，DOC-052）

- ADB Cheat Sheet 的 18 个 TrackingService action 名称均与当前源码处理分支匹配，但 TrackingService exported=false，ADB shell 启动能力未做设备验证；该表包含真实短信、历史清理、日志上传/清理、远程 URL 和运行时配置副作用，不能当作只读命令表。
- 三节点仿真文档命令已与 build.yml 统一为 run_unittest_report.py + unittest discovery 入口；CHANGELOG/Guide 继续作为有明确历史边界的文档，不作为当前部署配置。
- 其余命令/手工路径/日期状态一致性仍在终审，P4-19 不关闭；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。
### P4-19 分支快照补充（2026-12-08，DOC-053）

- Branch API 最新刷新仍为生产 7、测试 20，共 27 个分支；两个权威分支登记提交前 HEAD 分别为生产 804f795e737be34440b76c22919a9de4229388af、测试 9e0352f99b7a5d746bb2425e4376eccda85b406c。PR #1 Open，head 与生产登记前 HEAD 一致。
- 本轮只刷新分支名/HEAD；不把此前 Tree 完整性核验冒充为本轮重跑。两个权威 HEAD docs-only 均无 Push Run/Check Runs，不能称为 CI 通过。
### R-08 WINDOW 单策略决策校准（2026-12-08，DOC-054）

- 产品策略已确定为 WINDOW 单策略，不实现 FIRST_FLIGHT；窗口时长可配置，在消息创建时固定并持久化绝对 deadline；配置变化只影响新消息；窗口关闭只禁止新增 Peer，不停止已准入目标的 ACK、重试和恢复。默认时长候选 2/5/10 秒尚未定稿。
- 当前生产 Android/Python 仍固定 10 秒，并在首次实际发现发送时写入 deadline，尚未实现消息创建时的配置快照与绝对 deadline。该项是已记录的实现差距，不是已修复状态；当前优先级仍服从 P4-19 后的 Python Listener Harness 接续门禁。
### P4-19 当前快照与剩余验收边界（2026-12-08，DOC-055）

- Branch API 当前分支数仍为生产 7、测试 20，共 27。总控本次提交前生产权威 HEAD 为 043aaa4cbbf191ee10eb86252f61fd329634aa5f，测试权威 HEAD 为 d7462d73185231b90ac50ae5017c3a6f98df5501；生产 PR #1 Open，head 与提交前生产 HEAD 一致。
- 95 个测试差异文档 GitHub URL 已在 DOC-051 完成全量分类核验；ADB action/三节点命令入口已在 DOC-052 定点核验；R-08 WINDOW 决策与代码实现差距已在 DOC-054 记录。其余专题正文手工路径/命令、安全副作用、日期/状态一致性及最终接续入口仍待验收，P4-19 保持 OPEN。
- 两个权威 HEAD 的 docs-only 提交均无 Push Run、Check Runs=0；不能称为 CI 通过。Stage 0 保持 IN_PROGRESS / NOT PASSED / NOT EXIT。
### P4-19 安全与部署路径扫描补充（2026-12-08，DOC-056 / DOC-057）

- DOC-064 收缩前的 66 份 Markdown/TXT 文档凭据模式扫描未发现非占位字面凭据、PEM 私钥标记或常见 GitHub/AWS token 格式；这是当时文档文本模式扫描，不是当前 65 份范围的重跑，也不是完整 secret scanning。
- Armbian `/etc/systemd/system/devicefinder.service` 路径、root 下 `/usr/bin/python3 -u /root/server2.py` 进程和一次 stop/start 有历史设备证据；unit 文件内容及有效 TimeoutStopSec/KillSignal 等属性没有可追溯原始输出，历史 10 秒值为 NOT VERIFIED。
### P4-19 文档路径引用核验补充（2026-12-08，DOC-058）

- DOC-064 收缩前的生产分支 66 份 Markdown/TXT 仓库路径引用曾与 Git Tree/测试仓库目标逐项核对；这是收缩前历史结果，不代表当前 65 份文档范围已重新扫描。所有当时识别的生产内路径及明确标注的测试仓库/历史分支路径均存在。
- 这只关闭路径存在性，不代表所有命令的参数、权限、副作用或设备执行结果已验证；P4-19 仍 OPEN。

### P4-19 外链核验批次补充（DOC-059，2026-12-08）

- DOC-064 收缩前的生产权威分支 66 份 Markdown/TXT 曾分组读取并提取 URL；该批次是历史快照，不能代表当前 65 份文档范围。分组唯一 URL 数不能相加作为全仓库唯一数，组间全局去重仍未完成。
- 已新增核验一批历史 Actions Run 与 Android API / IPMSG 文件 / PR / 测试文档链接。历史失败 Run 保留并按失败 job 分类；具体 ID、数量、未验证 Googlesource 链接及内网/示例 URL 边界见 DOC-059。
- 本次审计前生产权威 HEAD 为 0bc1461570ef3ee9e3dd61dbb55cc772361a069d；本轮仅追加 Markdown。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


### P4-19 外链与 PR 状态复核补充（DOC-061，2026-12-08）

- DOC-064 收缩前生产 66 份 Markdown/TXT 的 URL 提取曾重新核对中文句读符号边界；当前 65 份范围仍需重提取。跨文档全局去重和可复算明细未完成，不报告未经计算的全局唯一数。
- 当前 PR 快照：生产 #1 Open、#2 Merged；测试 #1/#2/#4 Open、#3/#5 Closed 且未合并。四个跨仓库测试文档目标、六个上游参考仓库入口和四个 Android API/AOSP 文档链接本轮均已验证可访问。Google source 固定 commit 链接从此前 DOC-059 的 TOOL_UNAVAILABLE 更正为 VERIFIED_ACCESSIBLE；可访问性不代表平台 API/设备兼容性验证。
- 详见 DOCUMENT_AUDIT_REGISTER.md DOC-061。P4-19 仍 OPEN；剩余全局 URL 去重、Actions Run 完整核验、命令/路径/日期状态终审及接续入口验收未完成。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


### P4-19 当前 65 份文档 URL 全局归并与 Actions Run 核验（DOC-069，2026-12-08）

- 当前生产权威分支 `feature/lan-p2p-v2-only` HEAD `92f5a6d29b5e0e6f4d30c4c93142d4b40d6176da` 的未截断 Git Tree 中，65 份 Markdown/TXT 已 65/65 读取。
- 修正提取器后得到 509 次 URL 出现、460 个文档内唯一数之和、244 个跨文档归并候选全局唯一 URL（211 个 Actions Run URL、33 个其他 URL）。旧 DOC-068 的 537/394 为旧提取器口径，已被本快照替代。
- 211 个 Actions Run URL 全部在生产/测试仓库的 Actions Runs API 中找到。LAN P2P 进度文档中的 199 个唯一 11 位数字标识，正确分类为 181 个 Run ID（生产 175、测试 6）和 18 个 Artifact ID；181 个 Run ID 均存在。存在性不代表成功或与当前 HEAD 对应。
- 非 Actions URL 的逐项可访问性、锚点、内网/示例/模板地址用途、命令参数/权限副作用、日期/状态一致性和最终接续入口仍待终审；P4-19 保持 OPEN。
- Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；通过后先完成 Framework Design Freeze。测试仓库隔离分支清理继续后置。


### P4-19 非 Actions URL 分类与 PR 状态复核（DOC-070，2026-12-08）

- 33 个非 Actions URL 分类为 8 个环境/示例/模板/namespace 地址、4 个测试专题文档目标、8 个上游 GitHub URL（6 个上游仓库）、4 个 Android/AOSP 官方参考、2 个仓库根链接及 7 个 PR 链接。4 个测试文档目标、8 个上游 GitHub URL、2 个仓库根链接本轮重新访问成功；4 个 Android/AOSP 链接沿用 DOC-061 已核验结果。
- 内网/loopback、example.com、模板占位符和 XML namespace 不按公网网页判断失效；部署 API `dingwei.bai001.de5.net/api/report` 未主动请求，需按部署环境核验。
- 当前 PR：生产 #1 Open 且 head 对齐当前生产 HEAD，#2 Merged；测试 #1/#2/#4 Open，#3/#5 Closed 未合并。隔离 PR 关闭/未合并不构成生产验收。
- P4-19 仍 OPEN；命令参数/权限副作用、仓库内路径与锚点、日期/状态一致性和最终接续入口尚待终审。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## 3.2 P4-19 最新终审状态校准（2026-12-08）

- 当前生产权威 HEAD：42ee618623390fb1c16ea1f1f341d8eedfd13980；当前测试权威隔离 HEAD：b760394db83ca419047be05466fb829c3083eb38。生产/测试分支数分别 7/20。PR 状态及精确 head 见 DOCUMENT_AUDIT_REGISTER.md DOC-077 与 REPOSITORY_BRANCH_REGISTER.md §7.16。
- 当前生产文档树为 65 份 Markdown/TXT（60 Markdown + 5 TXT）。行内相对路径链接 259 个目标均存在（DOC-073）；URL 统计沿用 DOC-069 的 244 个全局唯一候选/211 个 Actions Run URL，DOC-074 已确认后续 3 份治理文档 URL 集合未变化。
- 全仓库 60 份 Markdown 的标题/fragment/reference-definition/HTML id 静态扫描见 DOC-076；未发现内部相对 fragment 引用或显式 HTML id。此项不等于完成所有 HTML href、reference-style 使用位置、手工路径与 GitHub 实际渲染 slug 验收。
- ADB Cheat Sheet 79 行命令的风险类别见 DOC-075；仍未完成全部命令对当前源码/Manifest/权限及恢复步骤的逐项映射。部署 endpoint 仍 LEGACY_ENDPOINT / NOT_VERIFIED。
- R-08 WINDOW 策略已定，但默认时长未定稿，创建时配置快照与绝对 deadline 尚未实现；不得将当前固定 10 秒实现表述为满足产品契约。
- P4-19 继续 OPEN；Stage 0 继续 IN_PROGRESS / NOT PASSED / NOT EXIT。Stage 0 Exit 后先做 Framework Design Freeze；隔离成果回灌和分支清理均后置。

## 3.3 重点文档手工路径核验补充（2026-12-08）

- DOC-078 对 12 份重点治理文档完成 reference-style、HTML href/src 与手工路径候选静态检查；48 个唯一手工路径候选中的 7 个未命中生产 Tree 项均已归类为测试仓库/历史分支引用、.jsonl 扩展名误报或服务名称并列写法，没有确认的真实断链。
- 验收矩阵中服务名并列写法已统一明确为 rescue2.py、chat.py、server2.py 等实际脚本名；不改变验收标准。
- 其余文档的手工路径、命令参数及命令源映射仍待完成；P4-19 不关闭，Stage 0 未 Exit。

## 3.4 ADB 命令与 Manifest 可达性核验补充（2026-12-08）

- DOC-079 已核对 ADB_Debug_Cheatsheet 与当前 Manifest、TrackingService、DialerReceiver、PowerConnectedReceiver、SmsReceiver。TrackingService exported=false 是 ADB 命令可达性的关键边界；内部 action 存在不等于 adb shell 可调用。
- Cheat Sheet 已增加当前版本风险说明并补齐 5678/4321 两个拨号暗号。ACTION_TEST_LOW_BATTERY 有真实短信副作用；其它清历史、上传后清日志、更新服务配置、全局网络/DND和 pm clear 命令均须视为有状态变更操作。
- P4-19 仍 OPEN，设备版本可执行性和完整恢复步骤尚未实测/终审；Stage 0 未 Exit。


### 3.5 server2.py 运维命令与控制面副作用核验（DOC-080，2026-12-08）

- DOC-080 已静态核对 server2.py：模块文档中的 heavy_% SQL 示例会删除 reports 行并 VACUUM；自动保留策略则仅将 30/90 天超期 JSON 列置 NULL。二者不能混为一谈。
- 控制面默认鉴权开启，但 DF_CONTROL_AUTH=0 会跳过鉴权；控制动作包含设备清理、命令队列清空/撤回。clear_cmd_queue 会丢弃待下发命令；clean_device 保留历史且待确认队列非空时拒绝删除。
- 上传日志路由从 URL query 读取设备 token；history/messages/chat_history GET 路由片段未见 token 校验，列为待复核部署边界，不作为已确认公网漏洞结论。未执行 API/数据库操作。
- P4-19 继续 OPEN，Stage 0 未 Exit；命令副作用与路由边界仍须完成剩余范围核验。


### 3.6 rescue2.py 设备管理与 ADB 工具行为核验（DOC-081，2026-12-08）

- DOC-081 发现 ADB E-8 调试菜单对 TrackingService exported=false 组件发起显式 startservice，却忽略 subprocess returncode/stderr 并无条件提示“指令已发送”；与 DOC-079 的 Manifest 可达性结论冲突，列为工具缺陷候选，未改代码。
- rescue2.py 还提供权限/appops/Doze 修改、APK 下载安装/卸载/冻结、Root Shell 任意命令、网络开关、清数据、录屏和日志拉取；均需按有副作用管理工具对待。APK 安装前未见哈希/签名白名单验证。
- clear_after 会向设备协议命令附加 :clear 标记，需进一步核验设备端清理条件。未执行任何设备操作。
- P4-19 仍 OPEN，Stage 0 未 Exit。


### 3.7 server2.py HTTP 鉴权与 Rescue2 下载链安全边界（DOC-082，2026-12-08）

- 管理台页面未见身份校验，并将 `CONTROL_TOKEN` 注入 HTML；能读取页面的客户端可取得控制 token。多个设备状态/位置/日志/聊天 GET 路由与媒体上传 POST 路由未见路由级鉴权；实际公网暴露仍取决于部署网络、代理和防火墙，不能仅凭源码认定公网可访问。
- Rescue2 `install_any_apk()` URL 下载分支关闭 TLS 证书与主机名校验后安装下载 APK；需优先评估来源认证风险。相关细节、已认证路由对照及未覆盖边界见 DOC-082。
- 仅为静态源码审计，未执行 HTTP/ADB/设备/数据库操作或下载 APK；未修改 runtime/tests/protocol/schema/dependencies/workflow。P4-19 继续 OPEN，Stage 0 继续 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


### 3.8 剩余专题文档与分支快照复核（DOC-083，2026-12-08）

- 双仓库 Branch API 最新刷新为生产 7 分支、测试 20 分支；生产权威 HEAD `3caa90ad835ce1957d93173f89a904c0766cf006`，测试隔离权威 HEAD `b760394db83ca419047be05466fb829c3083eb38`。生产 PR #1 Open/head 对齐、#2 Merged；测试 PR #1/#2/#4 Draft/Open、#3/#5 Closed/未合并。五个测试 PR head 均不等于当前测试权威分支 HEAD。
- 已复核 TS-NET-01 计划最新 §0.40.35、LAN P2P TODO/审计映射、TS-DB-07、TS-LC-01/02、TrackingService 专题和文档目录。历史快照均保留其适用边界；TS-DB-07 与旧 registrationLock 候选不得误当作当前生产实现或当前 ServiceRegistrationGate 候选。
- 修复 LAN_P2P_TODO.md 一处 checkbox 换行格式问题，不改变 574 项状态。P4-19 仍需完成当前文档树 URL/Actions Run 全量差集、命令参数/权限/恢复步骤、部署边界和最终接续入口验收；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


## 3.9 文档整理收尾与证据封存（2026-12-09，DOC-084）

- **本轮整理范围封口：** 以生产权威分支 feature/lan-p2p-v2-only 在本次写入前的 HEAD 024fe1b6f3cfab48393391d929b15c5a531abda9 为审计快照。该快照的生产文档范围为 65 份 Markdown/TXT（60 Markdown + 5 TXT）；本轮已完成这 65 份文档的分批读取与既有审计结果汇总，不再扩展本次文档整理范围。
- **DOC-069 历史 URL/Run 统计：** 保留历史审计基准的 509 次 URL 出现、460 个文档内唯一数之和、244 个跨文档唯一 URL（211 个 Actions Run URL + 33 个其他 URL）作为历史结果。对话中另有 212 个 Run 的工作统计，但未取得可逐项复算的 212 项原始集合，也未恢复 DOC-069 的 211 项原始集合；两者差集标记为 UNRESOLVED / RAW BASELINE SET MISSING。不得推断差异数量或把 212 标记为当前仓库已独立验证的完整全集。
- **提取器口径：** 本轮分批简单 URL 正则合计 531 次命中，仅作为工作量交叉检查；它与 DOC-069 四类 Markdown/URL 提取规则不同，不能替代 509，也不能用于改写 244/211。
- **DOC-075 ADB 统计：** 保留历史快照“按命令行语法提取 79 行实际命令”的原始记载；当前固定快照速查表为 300 行、76 行以 adb 开头、75 个空白规范化去重文本模板。历史逐项清单与提取规则未保存，故标记为 PARTIALLY RECONCILED / HISTORICAL EXTRACTION RULE MISSING；76、75 与 79 不互相替代。既有静态副作用和 Manifest 可达性结论继续有效，但不构成设备可执行性认证。
- **部署边界：** Armbian 源码监听面已确认；实际公网可达性仍为 UNKNOWN / NOT VERIFIED。本轮未连接主机、未访问 endpoint。
- **CI 与提交边界：** 本次写入前精确分支 HEAD 为上述快照；该 SHA 的 Push/PR workflow runs 与 Commit Status 均无匹配记录（0）。不得称其 CI 通过。本文档提交属于 docs-only，提交后仍需以新 SHA 独立核实 Actions；不得从旧提交继承 CI 结论。
- **最终状态：** 本次“两轮文档整理”范围关闭，表示本批文档整理与证据分级已封存；不表示 P4-19 验收通过。P4-19 仍 OPEN；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。未完成事项仅保留为：①如恢复原始集合，再处理 211/212 Run 差集；②如恢复历史规则/清单，再处理 79 条 ADB 同口径复算；③取得 Armbian 现场证据后再核验公网边界。以上均不再阻塞本次文档整理收尾。
- 本次只修改治理文档与索引；不修改 runtime/tests/protocol/schema/dependencies/workflow/TODO checkbox，不修改测试仓库、PR或分支策略，不执行设备、ADB、服务、数据库或部署主机操作。

### 3.10 生产 P0 LAN P2P 修复批次（2026-12-09，GOV-2026-12-09-042）

- 用户明确授权优先集中应用既有治理成果，并在测试成功后更新生产权威分支。本批严格限定为两个已确认 P0：Outbox `sent` attempt reservation 被误判为 final ACK；无有效 LAN Path 时 Primary ingress 仍捕获不存在的 Lease 并获取 MulticastLock/重试。
- 生产 PR [#3](https://github.com/shua00/rebackmyphone3/pull/3) 已 squash 合并，生产提交 `8b38832d68888fe81877a063ff8ea98e09d9e5fe`。变更：仅 `acked` 是目标级最终完成；`pending` 与 `sent` 都允许检查 fragment bitmap 并发送未确认分片；无有效 path fingerprint 时不创建需要 Lease 的 Primary Listener、不获取 MulticastLock、不进入固定重试链。
- 候选 CI Run `48317588774`：8/8 Jobs success。生产分支 CI Run `48318266939` 首次因 Maven Central 对 `jsr305:3.0.2` 返回 HTTP 429 失败；仅重跑失败 Job 后 attempt 2 成功，8/8 Jobs success。Artifact `app-diagnostic-and-slim-apks` 818,564 bytes / ID `16293167416`。
- 生产源码复核：`TrackingService.java` Blob `846487d29c5161f1bd9706cd031c8d64e6929f40`；`LanChatStore.java` Blob `64db7139718ae98e089d7b5ad41f4a6c0ca0535e`；`LanChatListenerPathFingerprintPolicy.java` Blob `d0c177f11f6518ddd3e6289303f3078000870d5b`。回归测试加入生产仓库 `LanChatTargetDatagramDispatcherTest`。
- **验证边界：** 自动化 CI 与 APK 构建通过；尚未安装该生产基线 APK，尚无 ZTE↔Note8 双向消息、对端 Inbox durable commit、最终 chat.ack 和 Outbox 清账的设备闭环证据。不得宣称聊天已恢复。
- 本批不包含 ACK ingress Receipt、TS-LC-01/02 注册销毁竞态、TS-LISTENER-01 无效重调度清理或 TS-NET-02 多路径首发；这些列为下一批候选，需在当前生产 HEAD 上重新对齐和回归。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
 
## 3.11 TrackingService 生命周期、ACK Receipt 与 NetworkCallback 注销治理生产同步（2026-12-09，GOV-2026-12-09-043）

- **本批运行时代码合并提交：** `0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`。其后的治理文档记录为 docs-only 提交，不改变该运行时代码基线。
- **PR #4：** squash merge `4207f33b1abbc41592264fd920b0e3f4724d8ff2`，基于生产 HEAD `83fb3cf865b4b21216c08a8988676c88e9e7eaa1`。同步 `ServiceRegistrationGate`、单次定位请求独立状态锁与清理、Listener 已运行时停止无效 8 秒重排、path/lease/generation/route-bound ACK ingress Receipt。
- **PR #5：** squash merge `0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`，基于 PR #4 生产提交。同步独立 NetworkCallback 注销、失败句柄保留、进程级有限退避重试、静态 callback + `WeakReference<TrackingService>`，并在新 Service 注册前先尝试回收进程级遗留句柄。
- **候选与生产 CI：**
  - PR #4 候选 Run `48333494814`（#2961）8/8 Jobs success；Artifact `16299757457`，823,173 bytes。
  - PR #4 生产 Run `48334777133`（#2962）8/8 Jobs success；Artifact `16300684861`，823,219 bytes。
  - PR #5 候选 Run `48338443831`（#2969）8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、Release APK 均成功；Artifact `16302279199`，826,511 bytes。
  - PR #5 生产 Run `48339240670`（#2970）attempt 1 因 Maven Central 多个依赖返回 HTTP 429 失败；仅重跑失败 Android Build Job 后 attempt 2 completed/success，8/8 Jobs success；Artifact `16301918494`，826,423 bytes。
- 当前生产 `TrackingService.java` Blob：`e66e940afc656766a2bd97d7d33f972412cba28f`。

### 当前风险状态（应用层与平台层分开判定）

| ID | 当前状态 | 未关闭边界 |
|---|---|---|
| R-REG-1 | 生产已使用 `ServiceRegistrationGate` 串行化注册入口；Gate 的 in-flight/close 并发契约有单测 | 当前生产套件未移植真实 startup/selfHeal 双入口的 ConnectivityManager 注册集合注入测试；Android Framework/OEM 行为未在真机复现 |
| R-REG-2 | Gate 在 Service teardown 前关闭；关闭等待已进入的注册动作；销毁后实际注册入口拒绝测试通过 | 仍未执行真实 Android Binder/ConnectivityManager IPC barrier 的平台级复现；不宣称 OEM 级完全验证 |
| R-REG-3 | API 23/24/25 Robolectric failure-injection 通过；分别尝试两项 unregister；失败保留句柄、进程级有限退避与新 Service 前重试通过 | 这是应用层模拟与故障注入，不代表已覆盖全部 Android Framework/OEM 异常 |
| R-REG-4 | TaskRemoved 生命周期观察项，不计为已确认缺陷 | 保持观察，不扩大为注销缺陷 |

### 其他已同步项与证据边界

- **Listener：** Listener 已存活时不再周期性安排无实际恢复动作的 8 秒重试；恢复依赖明确的 owner/network/path 事件。
- **ACK ingress Receipt：** Receipt 绑定 messageId、peerId、path fingerprint、socket、listener generation、resource lease、endpoint、ACK 类型、fragment index 与精确 RouteBinding。它只允许已认证且已准入 ACK 的消息级持久化处理，不据此放宽旧 Listener 的 UDP 发送权限。
- **ACK Receipt 动态边界：** 当前 CI 包含源码契约检查与 Android 构建；“旧 Listener 收到 ACK 后、异步 Worker 执行前 Listener 失效”的精确 stale-context 竞态尚未在当前生产候选中单独做端到端动态注入测试，不能宣称该竞态已被真机复现。
- **设备边界：** 两批生产 APK 均未完成 ZTE ↔ Note8 双向消息闭环。下一次现场验收只做一次必要的双向闭环，核对 messageId、Fragment、Inbox durable commit、最终 chat.ack 与 Outbox acked；CI 通过不等于聊天已恢复。
- **阶段边界：** TS-NET-01 仍 OPEN；Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；本节只记录指定治理代码同步与 CI，不表示 Stage 0 Exit 或 Framework Design Freeze 通过。


## 3.12 R-ACK / R-RETRY 候选验证结果（2026-12-10）

- 隔离候选分支 `test/r-ack-receipt-race-20261210` 的运行时代码/测试快照为 `d739b5dbf22d37ec01c28c4c952d2a71cdc1e0c3`；随后仅追加文档记录与快照校正提交，未再修改运行时代码或测试。代码差异相对生产 `feature/lan-p2p-v2-only` HEAD `599b8588607cba837488679cc6e7cd25a2cc84d3` 为 7 个提交、behind 0；当前分支头以 PR #7 实时状态为准。生产分支未修改。
- R-ACK Receipt 与 R-RETRY per-message/per-peer ACK/UDP 门禁已完成候选自动化验证。新增 gate 异常退出清理与同目标重新进入测试已随 PR [#6](https://github.com/shua00/rebackmyphone3/pull/6) squash 合并到隔离候选分支；PR #6 已合并，不是生产 PR。
- 候选 CI Run [48463492687](https://github.com/shua00/rebackmyphone3/actions/runs/48463492687)（#2992）8/8 Jobs success；补充测试 CI Run [48471942727](https://github.com/shua00/rebackmyphone3/actions/runs/48471942727)（#2993）8/8 Jobs success。#2993 包含 Android `:app:testDebugUnitTest`、Debug APK、`includeDiagnostics=false` Slim Release APK、Python、Windows Socket Binding、Linux/Windows 三节点模拟器及 Linux/Windows Rescue2 模型验证；Artifact ID `16366157068`，828,150 bytes。
- #2993 为使隔离测试分支触发既有 push-only CI，曾临时加入精确分支过滤项；验证后已恢复原工作流配置，候选工作流 Blob 为 `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`。临时触发配置不保留在最终候选差异中。
- **状态边界：** 这是隔离候选与 CI 完成，不等于生产同步、生产分支 CI 或真机验收。下一步创建/审查面向生产分支的 PR；在取得明确生产合并批准前不合并。R-08 WINDOW 语义、重试常量和退避策略未改变；R-ACK/R-RETRY 以外的 R-DISCOVERY/R-RESOURCE 尚未纳入本批。


## 3.13 R-ACK / R-RETRY 生产基线同步与 R-DISCOVERY 接续（2026-12-10）

- PR [#7](https://github.com/shua00/rebackmyphone3/pull/7) 已 squash 合并到生产分支 `feature/lan-p2p-v2-only`，生产合并提交/基线为 `8cfccd7c8afe91426888f027b60c6727ca1fe6c9`。
- 生产 Push CI Run [#2994](https://github.com/shua00/rebackmyphone3/actions/runs/48475962975) 对应 SHA 精确匹配，8/8 Jobs success；Android 单元测试、Debug APK、Slim Release APK、Python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 模型及 Artifact 上传全部成功。Artifact ID `16367797173`，828,230 bytes，SHA-256 `73bae350efd39e31fbe77c1c4edc9ced011b6af25ab88737a06a4eeb3339f25f`。
- R-ACK Receipt 与 R-RETRY per-message/per-peer ACK/UDP dispatch gate 已进入生产基线；不改变 R-08 WINDOW 语义、现有目标重试常量或退避策略。该 CI 证据不替代真实 LAN/OEM 现场验收。
- 接续优先级按当前执行决策调整为 **R-DISCOVERY → R-RESOURCE**。先做只读源码与测试缺口审计，再设计隔离 characterization；不得直接调低/提高发现冷却、挑战超时、Outbox retry 或资源常量。
- R-DISCOVERY 初步静态观察：TrackingService 声明 `PEER_DISCOVERY_REFRESH_MS=30000`，当前调用链未见使用；实际消息发现准入使用 `LanChatRetryPolicy.PEER_DISCOVERY_COOLDOWN_MS=1500`。固定目标中任一未 ACK target 的 `attemptCount>0` 会使 `discoveryNeeded=true`；`peerDiscoveryInFlight` 在广播数据报发送结束后即清除，而 challenge nonce 仍可存活至超时。现有 `LanChatRetryPolicyTest` 覆盖纯策略冷却函数，但未覆盖多消息/多路径下的 Service 级发现合并与资源计数。这些是待验证的风险点，不是已确认生产缺陷。
- R-RESOURCE 后续核验范围：Probe/Peer/Send/IO Executor 队列与线程上限、调度任务合并/撤销、pending challenge 与 endpoint candidate 生命周期、每路径广播数据报数量、无伙伴静置期间 CPU/唤醒/网络流量。先读取当前实现和已有基线，不增加常驻线程或轮询。
- 生产 CI 后的 docs-only 状态更新不改变运行时代码；本节不表示 R-DISCOVERY/R-RESOURCE 已完成，也不关闭 Stage 0 或其他未关闭审计线。



## 3.14 R-DISCOVERY 第三轮审计：跨入口 Directed Challenge 竞态（2026-12-10）

- 隔离分支审计文档：[R-DISCOVERY / R-RESOURCE Characterization 审计](R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md)，最新审计提交 `b985b430d3ee74bc3671f6cdfa7a73ec7792c503`。
- 已确认消息重试入口通过 `pendingPeerChallengeDispatches.putIfAbsent(peerId, token)` 合并排队任务；但入站普通 `peer.hello` 入口直接调用 `sendDirectedPeerChallenge`，绕过该 token。后者的 `containsValue(expectedPeerId)` 与 `sendPeerHello` nonce 创建之间不是原子操作，两个入口并发时源码允许同一 Peer 创建多个 directed nonce。
- 这是已确认的源码竞态窗口，尚无动态测试/现场日志证明其造成线上重复挑战；不得据此宣称根因已实证。
- Path/Lease/Owner API 与现有 Robolectric Secondary Listener 测试可复用；Discovery 生产路径缺少可控 monotonic clock、timeout scheduler 和 UDP dispatch observer。下一步只在隔离分支增加最小可选 seam，先覆盖 nonce 生命周期与跨入口 admission，再覆盖 Path A/B 和 teardown 边界。
- 本轮未修改运行时代码、生产分支、冷却/超时常量、重试退避或 R-08 WINDOW。静态审计不等于动态 Characterization；R-DISCOVERY/R-RESOURCE 仍 OPEN。


## 3.15 R-DISCOVERY 第四轮：nonce 所有权与原子准入边界（2026-12-10）

- 最新隔离分支审计提交：`dd9b0a34172e8132e7eb7797f1362dbde9dc6e9e`；审计文档已增加 Directed Challenge 创建/ACK/timeout/失败清理的完整生命周期与最小原子准入模型。
- 已确认不能在 Probe 队列任务 finally 释放在途 admission；排队去重 token 与 nonce 生命周期 token 必须分离。新 token 应绑定 nonce，并在 ACK、timeout、发送失败、Service teardown 时按 key/token 条件释放。
- 准入 key 必须包含 Peer ID 与 Path Generation/Lease 标识，避免按 Peer ID 全局去重导致 STA/AP 独立路径互相压制；Broadcast nonce 不进入 Directed admission registry。
- 当前 GitHub 文件写入接口需要整文件替换，无法安全地对 11k 行 TrackingService 做窄补丁。本轮因此只更新审计文档，未修改运行时代码或测试；不声称 D-01/D-02/D-03/R-01 已通过。
- 隔离分支相对生产运行时代码基线 `8cfccd7c8afe91426888f027b60c6727ca1fe6c9` 为 ahead 13 / behind 0，差异仅四份文档；生产分支没有改动。下一步需要精确补丁工作树，再实现最小 seam 与原子 registry，之后执行 Android 单测和候选 CI。


## 3.16 R-DISCOVERY：Directed Challenge 原子准入隔离实现（2026-12-10）

- 隔离分支已新增 `DirectedChallengeAdmissionRegistry` 并接入 `TrackingService.sendDirectedPeerChallenge` 与 nonce 清理路径。
- Admission key 绑定 Peer、Path Fingerprint、Listener Generation、PathVersion、具体 Lease 和 Resource Owner；`putIfAbsent` 原子准入，token 绑定 nonce。
- ACK、timeout、发送失败、路径撤销及 Service teardown 均释放 token；条件删除防止旧 nonce 清理新 Admission。
- 新增 Registry 并发与 Path/Peer 隔离单测。此为第一层 Registry 单测，不代表真实 Service 入口并发 Characterization 已完成。
- 代码目前仅在隔离分支；CI 尚未得到结果。不得创建生产 PR 或合并；冷却/超时/退避及 R-08 WINDOW 未改变。

## 3.17 R-DISCOVERY 第五轮：Service 双入口并发验证通过（2026-12-10）

- 隔离分支新增 `DirectedChallengeAdmissionServiceTest`，以 Robolectric 启动真实 TrackingService，并发触发两个 directed challenge 入口，断言同一 Peer/同一 Listener Lease 最终只有一个 pending nonce 和一个 Admission token。
- GitHub Actions Run #3000（ID `48483474837`）8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、Slim Release APK，以及 Python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 模型均通过。
- Artifact ID `16371353514`，830,714 bytes，SHA-256：`3b64611ee0d29a34465590841d3221fd64381aeea206a90596e083bac7beb69c`。
- 临时 workflow branch filter 已恢复，恢复提交 `df921e5e25440b1263bc4534104090ed11e354cd`；隔离分支未进入生产分支。
- 当前只关闭“同 Peer/同 Lease 跨入口并发创建重复 directed nonce”这一层测试缺口。D-01 可控时钟/nonce 生命周期、D-03 Path A/B、R-01 teardown 阻塞边界及真机静置资源测量仍 OPEN；R-DISCOVERY/R-RESOURCE 总审计不关闭。


## 3.18 R-RESOURCE / R-01 teardown 阻塞边界复核（2026-12-10）

- 复核既有 `TrackingServiceLifecycleTest.destroyDrainsAcceptedAuthenticatedMessageBeforeClosingStoreAndSuppressesAck`，确认其已使用 CountDownLatch 将生产 Secondary Listener 接收的认证消息阻塞在 SQLite Inbox commit 前，并在 Service Destroy 后断言 Store 仍可用、IO Executor 未终止；释放后断言持久化完成、Executor 终止、Store 引用清空且不发送迟到 ACK。
- 该测试已覆盖 R-01 当前定义的“accepted task 阻塞期间 Store 不提前关闭，释放后最终关闭”边界，且已在 Run #3000 Android 单测中通过。因此不新增重复测试，R-01 此项关闭。
- 此结论不代表永久阻塞/Executor 永不退出时的全局 teardown 有界性已解决；永久阻塞仍是独立风险，不能据此声称整个 R-RESOURCE 审计完成。


## 3.19 R-DISCOVERY D-01 部分 Characterization 通过（2026-12-10）

- 新增策略层测试，固定并验证 discovery cooldown 1,500ms 小于 challenge timeout 2,500ms，确认策略允许冷却到期后在前一 nonce 超时前再次准入发现。
- 新增真实 TrackingService/Robolectric 测试，调用生产 `clearPendingPeerChallenge` 清理旧 nonce，验证新 nonce 的 pending latch 和 Peer expectation 不受影响。
- Run #3003（ID `48484570589`）8/8 Jobs success；Android 单测、Debug APK、Slim Release APK 及所有 Python/模拟器/Windows 校验通过。Artifact ID `16372905353`（830,723 bytes），SHA-256：`f339275baeac1f83b463e072d61db67f8dd39d7d01baa55827f54366a23e6273`。
- 以上只关闭策略边界与按 nonce key 清理两项；Service 级可控时钟/timeout scheduler/UDP observer 及完整 0/1499/1500/2500ms 生命周期仍 OPEN。临时 workflow branch filter 已恢复；生产分支未改运行时代码。


## 3.20 R-DISCOVERY D-03 Path A/B Context 隔离测试通过（2026-12-10）

- 新增 Path A 撤销/重建时 Path B Lease 与 DispatchContext 保持的测试：A 旧 Context 失效且不能复活，B Context 可继续 dispatch，B Generation 不变。
- Path Generation 独立性已有 `LanPathLifecycleTest` 覆盖；STA/AP 路由独立性已有 `LanChatPathRegistryTest` 覆盖，本轮不重复。
- Run #3004（ID `48485080487`）8/8 Jobs success；Android 单测、Debug APK、Slim Release APK 与所有 Python/模拟器/Windows 校验通过。Artifact ID `16372901331`（830,504 bytes），SHA-256：`9d30c6bf6a63c7ef139bda5d286e1701417f31af4c759fa7c7f396b3617b5ccb`。
- D-03 仍需真实双 Secondary Listener UDP 收包、nonce ingress context 与 route binding 的 Service 级组合验证；当前新增测试只关闭 Context/Lease 隔离这一层。workflow 临时 branch filter 已恢复，生产分支未改运行时代码。



## 3.21 R-DISCOVERY N-07 Endpoint provenance 门禁与 CI（2026-12-10）

- 隔离分支：`test/r-discovery-resource-characterization-20261210`；生产分支 `feature/lan-p2p-v2-only` 未修改。
- 候选代码提交包括：Endpoint provenance 门禁 `687507f3ee9e73e52bb57b4a765da8649faf2775`；Snapshot Fingerprint Lifecycle map `1f34ca427e8c39f553f7ec15ccb446ab7a5653ca`；ResourceOwner 资格 `f7ab14c5f2f20958b25f4c3309773a731589caa5`；Context 两阶段校验 `302fa405d5dfe32ace7fbcaaed1a16e10dd0ee27`；Snapshot-only 回归 `d522e89a4d4fd8bcbf062d93892c4f30f1111be1`；versioned lease fail-closed `90bddb7f7e073f9143c016c442c13ea88a24d6ec`；真实 Snapshot 测试夹具 `80ec2fa88903ea1969a8e467c4287043fd2465ea`、`7c37471ba03f3ca224c0871b3cbba375c67806eb`。
- 修复边界：Outbox saved endpoint 只有在 `lan_peers` 中同一 endpoint、Path Snapshot Fingerprint、Listener Generation、Service Instance、有效 Lease 和 Registry Admission 全部匹配时，才可进入 Directed Challenge 排队；同路径有效离线 Peer 挑战仍保留。未增加 Schema、未改变重试/退避或 R-08 WINDOW。
- 最新 CI Run #3012 / ID `48505070831`，HEAD `7c37471ba03f3ca224c0871b3cbba375c67806eb`，8/8 Jobs success（含 Android Debug Unit Tests、Debug APK、Slim Release APK、Python、Windows Socket Binding、Linux/Windows Rescue2 模型及三节点模拟器）；Artifact ID `16382377377`，831,346 bytes，SHA-256 `40e941d91f575634f7ac4b5075ad3b66253e5bc86e071b5729938d7b9d2a20c1`。早期 Run #3008 是 Endpoint provenance 第一阶段的 CI 证据。
- 临时 workflow branch filter 已按生产分支原始内容恢复，最新恢复提交 `765dcf3fbed5b202142dc68286bf99dfb4c808f9`，workflow Blob SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`；已复核隔离分支与生产分支 workflow 内容完全一致。
- Path Fingerprint 的实际语义已确认：Chat Listener 使用 `LanNetworkPath.diagnosticFingerprint()`，其为动态 `snapshotFingerprint()` 的兼容别名；`LanPathVersion` 另绑定稳定逻辑 `identity()`。不可把两者混写。
- Snapshot-only 竞态代码级门禁已修复：Lifecycle Snapshot 按 Path Identity 保存动态 Fingerprint；Context 在进入 Gate 前和 Gate 内真实 send action 前复核；无 ResourceOwner 的 versioned lease fail closed。完整 Path Plan 发布与 UDP 发送共用 `LanDispatchGate` 的同 Path write/read lock，确保 Snapshot 发布和实际 send 排序。新增单元测试证明 Snapshot A 变化后旧 A Context 立即失效且 Path B 仍可 dispatch。残余验证：仍需 Primary Wi-Fi、Secondary/AP 的 TrackingService Probe Executor 队列屏障集成测试与真机网络迁移验证。
- 状态：`CI_PASSED / ISOLATED_CANDIDATE / REVIEW_PENDING / NOT_AUTHORIZED_FOR_PRODUCTION`。Endpoint provenance 与 Snapshot-only 旧 Context 发送资格两个代码级入口已有隔离实现和 8/8 CI；尚不代表 TrackingService 级队列屏障、全设备网络快速适应、N-07 全矩阵、N-01～N-10、真机恢复时延或 idle resource 验收完成。
- 详见专题审计：[R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md](R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md) 第 20 节。

- 新增真实 UDP 队列屏障测试 `queuedUdpProbeIsRejectedAfterSnapshotPublishWithoutAffectingOtherPath`（提交 `f73234a3eacc2c89abb435f708758130dc7cc5f2`）：分别暂停 STA/AP 路径 Probe、发布新 Snapshot 后释放任务，断言旧路径不发包、另一条未变化路径保持可用。CI Run #3013 / ID `48505891872`，8/8 Jobs success；Artifact ID `16384325350`，831,350 bytes，SHA-256 `fcdce211f8aa127eb223f660f0d27cbc69605a0d352c00089cbb4d3ab7ddcec3`。详见专题审计第 20.6.1 节。
- 队列屏障测试后临时 workflow filter 已恢复，提交 `8e3e5aa12916655271082821619b94bfe9ce258d`；workflow 与生产分支完全一致。

- N-08 AP/Tether 广播突发已纳入 coalescing：`hotspot-path-refresh` 复用既有 `executeCoalescedMaintenance`，多事件只排入一个任务并最多补跑一次最新快照。新增 `hotspotPathRefreshBurstCoalescesToOneFreshSnapshotRerun` 回归测试；CI Run #3015 / ID `48506864071` 8/8 success，Artifact ID `16384441365`，831,544 bytes，SHA-256 `75699b2dc1f4b5414b38538e59caa39a1df729eb7e90b7840fc7620135fab652`。未增加线程/定时器/轮询。详见专题审计第 20.7 节。

- N-09 静态调用链基线已记录：未发现固定周期 LAN Path 扫描；接口枚举仅位于完整 Path Set 构建和 Transfer 刷新诊断路径，默认网络事件采用 debounce，Snapshot 内容未变化时 Lifecycle 不增加 revision。此项仅为静态审计，真实设备 idle 的 callback/wakeup/packet/thread/CPU 计量仍 OPEN，详见专题审计第 20.8 节。

- 新增网络维护队列拒绝恢复：当有界 `maintenanceExecutor` 满导致 coalesced network refresh 被拒绝时，state 保留 pending 并复用现有 `lanChatScheduler` 做 one-shot 250ms 重投，直到有队列容量；等待期间同类事件仍合并，不增加线程或周期扫描。新增队列饱和恢复测试。CI Run #3016 / ID `48507755366` 的非 Android 7 Jobs success，Android build pending；详见专题审计第 20.9 节。

- CI 迭代：Run #3016 仅 hotspot coalescing 测试的 idle-state 断言存在观察时序竞争；已在提交 `df44632a7da5e1eed158c59598212763315d6e3a` 增加有界等待。Run #3017 / ID `48508264420` 正在复验，非 Android Jobs 已通过，Android Build APK pending。

- Outbox saved Endpoint Probe 的 executor 发送闭包已增加二次校验：`LanChatDispatchContext.isCurrent()` + `LanChatStore.hasFreshVerifiedPeerRoute()`，防止 Endpoint 在异步排队期间 Path Snapshot/Listener/Service/Lease 失效后仍被挑战。CI Run #3018 / ID `48509210966` 8/8 success，Artifact `16385094812`，832,563 bytes，SHA-256 `9b9ef7de7ea00facdbbf664b247ebd2c5da6c8bc2589a7affcddfcb0ca20c6a7`。
- 2026-12-10 三机日志显示 Wi-Fi capabilities changed 的候选枚举记录：R4X 10、Note8 23、ZTE 85；ZTE 当前每次 Transfer refresh 至少存在 4 次本地接口枚举/Path Set 构建，且 Wifi refresh 之前 Chat Path Plan 还会另构建一次。下批优先做一次事件一个共享不可变 Path Set 的重构，减少重复扫描，详见专题审计 20.11。该日志计数不是 callback/CPU 计量。

- 网络事件共享 Path Set 已实现：Wi-Fi、AP/Tether、用户刷新每个事件只构建一次不可变 `LanTransferPathSet`，共享给 Chat Listener、Pairing Host、Discovery、TCP Listener；删除每次 refresh 单独接口枚举的诊断调用。CI Run #3021 / ID `48510826766` 8/8 success，Python 616 tests、Android Unit Tests/APKs、Linux/Windows 模拟器和模型均通过；Artifact `16387585892`，832,923 bytes，SHA-256 `faf272f1292415cc1174a5eb3e75cab069578862bb0fcc19cfce5612d9b091d5`。详见专题审计第 20.12 节。现场 before/after 计数尚未完成。

- 新增 `LanNetworkEventFilter`：重复 Wi-Fi capabilities 和无关 LinkProperties 回调不再触发完整 Path Set refresh；只对 Wi-Fi/VPN 成员资格、接口名、可用 IPv4/Prefix 变化响应。缓存有界 32 Network，无线程/定时器/轮询。Default Network generation 变化时复用 `wifi-lan-refresh` coalescing 重新计算 Cellular/VPN 接口排除，但 Wi-Fi LAN fingerprint 不变时保留 Peer 和 UDP Listener。CI Run #3024 / ID `48512686061` 8/8 success，620 Python tests、Android tests/APKs、Linux/Windows 模拟器和模型均通过；Artifact `16387097349`，835,790 bytes，SHA-256 `30b74ad70d497c10214b583ba920ae129991d2f114ac38df4bde15c63e314b30`。详见专题审计 20.13。


- **2026-12-10 / N-07 Path Migration 自动恢复模型准入：** 新增双端 STA→热点 AP/client 路径迁移后原 Outbox 消息自动恢复，以及固定收件人集合不扩张两项模拟器测试。Run #3025 / `48514803717` 8/8 Jobs success；Python 622 tests（skipped=1）、Android Unit Tests、Debug/Slim Release APK、Linux/Windows simulator、Rescue2 和 Windows Socket Binding 全通过。Artifact `16388097485`（835,867 bytes），SHA-256 `aa54a1a7c3ae8d7e9ceb28f65cfb130f919db745e17f6f7cb6fdbf4b73e6079c`。隔离分支验证，生产分支未改；真机恢复时延和 OEM 网络行为仍 OPEN。详见 `R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md` 第 20.14 节。

- 2026-12-10 / N-08 多路径单 Path 撤销隔离：新增双 Path Route 并存与单 Path 撤销测试；撤销一条路径后另一条 Route 保持有效，消息无额外广播发现地完成持久化和 ACK。Run #3026 / 48516989966 8/8 Jobs success；Python 623 tests（skipped=1）、Linux/Windows simulator、Rescue2、Windows Socket Binding、Android tests/APK 全通过。Artifact 16389162579（835,821 bytes），SHA-256 ec517f429d3e94eb7066b84d5883537f045d4188e8c487a20934febead41fa3d。隔离分支证据，生产未改；真机和本地发送端路径撤销仍 OPEN。详见专题审计 20.15。


- 2026-12-10 / N-08 发送端本地单 Path 撤销隔离：新增 `test_retiring_one_local_path_preserves_another_live_route`。sender/peer 各自拥有两条不同广播域 Path，撤销 sender 本地其中一条后，仅对应 Route 撤销，另一条 Route 保留；原消息通过幸存 Route 完成持久化和 ACK，广播探测与候选路径枚举不增加。CI Run #3027 / 48518370667，8/8 Jobs success；Python 624 tests（skipped=1）、Linux/Windows 三节点模拟器 61 tests（新增测试普通及内存分析运行均通过）、Linux/Windows Rescue2、Windows Socket Binding、Android Unit Tests 与 APK 构建全部通过。Artifact 16391277621（836,081 bytes），SHA-256 ceb02cfe1e26300e16e5f04a0cd166731d757312663928f354be7d0b4073d6b2。候选分支 workflow 已恢复并与生产配置一致；生产分支未修改。详见专题审计 20.16。验证边界仍为模型级，不代表真机 STA/AP 路由、OEM 回调时序、恢复时延或静置资源验收完成。


- 2026-12-10 / N-09 ACK 在途时撤销旧 Path 后 Outbox 恢复：新增 `test_outbox_recovers_when_path_retirement_drops_inflight_ack`，分别覆盖发送端本地旧 Path 与接收端旧 Path 撤销。消息先持久化，ACK 延迟在途；建立另一条 Route 后撤销旧 Path，旧 ACK 必须被丢弃，Outbox 复用幸存 Route 重投，接收端幂等去重并最终 ACK 清除 Outbox，且不增加广播探测/候选路径枚举。CI Run #3028 / 48522773989，8/8 Jobs success；Python 625 tests（skipped=1）、Linux/Windows 三节点模拟器各 62 tests（新增测试普通及内存分析运行均通过）、Linux/Windows Rescue2、Windows Socket Binding、Android Unit Tests、Debug APK 与 Slim Release APK 全部通过。Artifact 16392272749（ZIP 836,079 bytes）；Diagnostic APK 502,156 bytes SHA-256 8e101263884a46f552c4b736d4ca0ef24b942e2a5c8ddbc60e1c448d9cd14fe3；Slim Release APK 341,147 bytes（unsigned）SHA-256 227155cf6007a7bc7030687f49048c114dadae8cfa9f1f1f9b1e5dbafd94e901。候选分支恢复 HEAD 55f5c51f63751e7b76d46ba41bc5c479c0832839，生产分支 HEAD 3f48995e857212dd42b94063f9e2e398511f8161，生产分支未修改。详见专题审计 20.17。验证仍为模型级，不代表真机 ACK ingress、UDP 路由、OEM 时序、恢复时延或静置资源已验收。


- 2026-12-10 / N-10 三机旧版现场基线与 ACK 观测增强：`tempfs/rz/c1` 三份设备日志均为旧构建 `20261209-2343-V2520`。R4X/Note8/ZTE 接口候选枚举分别 40/64/293 次，capabilities 变化触发分别 20/46/258 次；R4X 对 ZTE 旧 Endpoint `192.168.1.133:8888` 有 71 次定向挑战超时。三机仍有 8/9/13 条固定目标全部持久化 ACK 完成记录和 26/25/22 条 durable RX 记录，说明旧版有成功路径但路径变化后仍有旧地址探测/枚举成本；日志没有逐包 chat.ack RX/TX 记录，不能据此推断 ACK 未发生。候选分支已有 Path/Listener/Service 精确证明门禁和单次 PathSet 共享；本轮增加文件级 `P2P chat.ack TX/RX/persisted` 日志，记录 message_id、Endpoint、Path、Listener Generation、Resource Lease 和 ACK 准入依据，不改变协议或重试策略。CI Run #3029 / 48525043608，8/8 Jobs success；Python 626 tests（skipped=1）、Linux/Windows 模拟器各 62 tests、Linux/Windows Rescue2、Windows Socket Binding、Android Unit Tests 与 APK 构建全部通过。Artifact 16395915058（ZIP 837,138 bytes，SHA-256 ef2b77a0626a24123cc9de5b297602889e6936a5d575ef9108b0151d488d5889）；Diagnostic APK 502,968 bytes SHA-256 3ebd162a7f8920fb85ee939912ca963d023b58fcb19e7803221c816817c919c0；Slim Release APK 341,659 bytes（unsigned）SHA-256 a14a71083231515ead7478718b91c37e0671e329165706102e73f2fd11d9283f。候选 workflow 已恢复，生产分支未修改。下一步用新 diagnostic APK 做三机同矩阵复测；模型/CI不代表真机验收。


- 2026-12-10 / N-11 首次 Path Plan 前主 UDP Listener 启动竞态：现场旧版 Note8/ZTE 日志出现 `path fingerprint is required`；源码确认 self-heal 早于首个完整 Path Plan 时可能以 null fingerprint 构造 Listener，且 Path Plan 首次发布后缺少主 Listener 自动补启动。候选修复为 fingerprint 未就绪时 defer；完整非空 Path Plan 发布并完成 secondary reconciliation 后，若主 Listener 未运行且 active primary 为空，则复用现有 `triggerRescueListener()` 补启动，不新增轮询/线程/定时器。新增静态契约测试。CI Run #3030 / 48526072073，8/8 Jobs success；Python 627 tests（skipped=1）、Linux/Windows 模拟器各 62 tests、Linux/Windows Rescue2、Windows Socket Binding、Android Unit Tests 与 APK 构建全部通过。Artifact 16395976078（ZIP 837,312 bytes，SHA-256 27aba345a005fdfd3e4d856556e6413d4a72f050e68c835707785cab56868432）；Diagnostic APK 503,165 bytes SHA-256 ec5beded4cc68b357298dec1b13f6515e9fc2925d097a9341e5c3f75dc124edf；Slim Release APK 341,755 bytes（unsigned）SHA-256 6bf4cdf039b07447303334fe2a811987e9e76062d6a6760408efca028b386312。候选 workflow 已恢复，生产分支未修改。需真机确认启动异常消失、Path Plan ready 后 Listener Lease/UDP bound 与消息/ACK恢复；CI 不替代真机验收。

## 2026-12-10 网络适应性回归门禁补充

- #3030 暴露主 Listener Path 授权指纹与 Lifecycle Snapshot 指纹不一致：网络变化检测签名不得作为 Lease/Dispatch 授权指纹。
- 主 Listener 首次绑定、Snapshot-only 更新、稳定快照零 churn、Secondary 隔离、Listener bind 失败交错、Service destroy 并发和 Outbox 恢复必须组成一个生产协调闭环测试集。
- 仿真模型必须使用/驱动生产 Path Lifecycle、Listener Runtime、Owner、Lease、Dispatch Context 与 Outbox 语义；仅有独立抽象模型的通过结果只能标记 MODEL_ONLY。
- 当前修复在隔离分支；生产分支不变。候选 CI 成功不代表 Android Runtime 或三机真机验收完成。真机复测暂停，待候选代码修复和完整 CI 通过后再恢复。

## 2026-12-10 候选 PR #9 生命周期测试与 CI 准入

- 候选 head `fix/primary-snapshot-dispatch-20261210` 与后续候选工作分支 `test/r-discovery-resource-characterization-20261210` 必须分别记录 SHA、CI 和测试证据，不得交叉归因。
- 新增生产类生命周期集成测试，覆盖 Snapshot-only rebind、稳定路径零资源 churn、Path A/B 隔离、延迟旧 Lease compare-and-remove。测试等级为 PRODUCTION_CLASS_INTEGRATION，不等同于 Robolectric Service 集成、Android Runtime 或真机验收。
- Build APK workflow 仅为隔离 PR head 分支增加 push 白名单入口，Run #3031（48540660559）已触发；以最终 job 结果为准。不得将 queued/in_progress 记录为通过。
- 不允许因该测试通过就合并生产；必须继续补 TrackingService 实际协调/Outbox 自动恢复验证，并保持 WINDOW、固定收件人集合和重试常量不变。

## 2026-12-10 主 Listener 接收循环交接测试扩展

- 增加可控 UDP Socket 构造 seam，生产默认仍创建真实未绑定 DatagramSocket；不替换 Listener 生命周期、绑定策略、Runtime Lease 发布或接收循环。
- 新增 Robolectric Service 测试驱动实际主 Listener receive loop：验证 Snapshot-only 更新后旧 Socket 关闭、旧线程 finally 清理、自动启动替代 Listener、新 Snapshot Lease 发布且 Path Generation 不变。
- 此测试仍不等价于设备 Network.bindSocket 行为；Outbox 自动恢复/原固定收件人发送结果需要下一层单独证明。真机验收继续暂停，候选分支不得合入生产。

## 2026-12-10 Outbox 恢复事件服务级验证

- 新增固定收件人 Outbox 服务级测试：在 SQLite 中预置已耗尽重试预算的消息，启动/迁移主 Listener，等待新 Lease ready 触发恢复事件，确认消息重新进入 pending 并保持原收件人集合不变。
- 验收等级：ROBOLECTRIC_SERVICE_INTEGRATION + SQLite durable-state recovery；不等价于真实对端收到 UDP 或 ACK。
- waiting_peers 继续遵守 WINDOW 冻结规则，不允许通过恢复事件补加迟到收件人；若产品要求无收件人消息在窗口关闭后仍可送达，必须先单独修订准入策略，不能在本修复中暗中放宽。


## 2026-12-10：消息投递与 ACK 双服务集成证据（候选 PR #9）

- 候选分支：`fix/primary-snapshot-dispatch-20261210`；本批未修改生产分支 `feature/lan-p2p-v2-only`，PR #9 未合并。
- Run #3046（48612591053）8/8 Jobs 成功：覆盖接收端 SQLite 持久化、Service 重建后相同 message_id 幂等、重复消息再次 ACK。
- Run #3050（48615234206）8/8 Jobs 成功：新增两个独立 TrackingService/独立 SQLite 的真实 loopback UDP 消息与 ACK 往返、ACK 丢失重发，以及旧 Path 迟到 ACK 拒绝；Android Unit Tests、Debug APK、Slim Release APK 均成功。Artifact 16439765102，SHA-256 `9d3679a86ed483d16640a8fa30941bbd73757dd82a319c0bc99df6440732498c`。
- #3047/#3048 的失败来自测试代码编译问题，#3049 的唯一失败来自测试对 `attempt_reserved` 状态的错误预期；均已在 #3050 的候选提交中修正。不得把中间失败归因于生产运行时缺陷，也不得隐去测试修正过程。
- 测试证据等级：`ROBOLECTRIC_SERVICE_INTEGRATION + REAL_LOOPBACK_UDP + TWO_INDEPENDENT_SQLITE_STORES`。这证明生产 packet builder/handler、接收端持久化、ACK 发出/接收和固定目标确认的服务级闭环；不证明 Android OS Network binding、真实 Wi-Fi/热点/VPN、多接口切换或真机及时性。
- 当前仍未完全覆盖生产 `retryPendingLanChatMessages` 发送调度器与 Path refresh/Listener-ready recovery 在同一端到端用例中的联动；必须继续补齐，不能仅凭当前双服务 UDP 测试恢复真机验收。
- WINDOW 固定收件人集合、窗口关闭不新增 Peer、`waiting_peers` 冻结语义和重试常量均未修改。生产同步/PR 合并仍需单独授权。

 
## 2026-12-11：连续 Path/Listener/Outbox/UDP/ACK 门禁

- Run #3082 / 48695019768，候选 HEAD c9c19d19777fe5cab8be964272dcac112cae9759，8/8 Jobs success；Android Unit Tests、Debug APK、Slim Release APK、Python、Windows Socket Binding、Linux/Windows Rescue2 与三节点模拟器全部通过。
- pathRefreshListenerReadyAutomaticallyResumesProductionOutboxToRealAck 在同一个 Robolectric TrackingService 场景连续驱动：固定目标消息耗尽预算 → 主 Path Snapshot 更新（Path Generation 不变）→ 旧 Listener Socket/Lease 退出 → 新 Listener Socket/Lease ready → Listener-ready callback 自动恢复原 Outbox → 生产 UDP 发包 → 对端 SQLite Inbox 持久化 → 对端生产 ACK → 发送端主 Listener ingress → ACK handler 持久化原目标 acked。没有手工调用 retry 入口或伪造 UDP 消息/ACK。
- 测试 harness 仅在 ACK 数据报已抵达发送端真实 Socket 后暂缓 handler，避免 Robolectric 两个 Service 共享 SharedPreferences 导致测试设备 ID 互相覆盖；随后恢复发送端身份并释放原生产接收循环。该同步不改变生产逻辑。
- Artifact 16477144397，ZIP 838,197 bytes SHA-256 7e9e469408890ed0bba4721a4c597b35e570eb3cfcfecfaff7a587dbcb179464；Diagnostic APK 503,479 bytes SHA-256 70fcd5d8b96dbc8cf2acc97a32d45eae47b6646a463189defdcb283eb05c9c46；Slim unsigned APK 342,047 bytes SHA-256 4893f0a70439a8d7372f3d4e888738bacf8e3ff90fb05e6de297aa7f98ceba04。
- 证据等级提升为 ROBOLECTRIC_SERVICE_INTEGRATION + REAL_UDP_SOCKET + SQLITE_OUTBOX_INBOX + ACK_INGRESS。仍未覆盖 Android OS Network binding、实际 Wi-Fi/热点/VPN/STA+AP/OEM callback、设备恢复时延和 idle resource。
- PR #9 open、未合并；PR 当前 mergeable=true 不构成合并授权。生产分支 HEAD 3f48995e857212dd42b94063f9e2e398511f8161 不变。真机验收仍暂停，需在完整 PR diff 审查后单独安排。


## 2026-12-11 Android NetworkCallback 事件过滤门禁

- 候选 PR #9 新增 VPN membership 已排除后的 LinkProperties 变化抑制：已知非 Wi-Fi LAN Network 的 LinkProperties 更新不得触发 LAN Path Set 枚举；membership 恢复时仍通过 Capabilities 变化触发重协调。
- 回归测试 vpnLinkPropertyChangesAreIgnoredUntilWifiLanMembershipReturns 与 Run #3083（48699936785）8/8 Jobs success，候选提交 344cb907cd012e51c2a6c031f44eb4a67f79e816；Artifact 16481790534，838,254 bytes。
- 该门禁只证明事件过滤规则和现有 Android Unit Test/构建通过，不等于真实 ConnectivityManager 回调顺序、OEM 多接口行为或 Network.bindSocket 真机验证。不得据此宣称 ZTE STA/AP/VPN 适应性已验收。
- 生产分支仍冻结，PR #9 不得在未获明确授权时合并。


- **2026-12-11 / Android NetworkCallback 顺序 Characterization：** 隔离候选增加 `callbackOrderKeepsNewLanPathAndSuppressesUnchangedEvents`，覆盖 `onAvailable` 后早期 LinkProperties、VPN capabilities 排除、VPN LinkProperties burst 抑制、新 STA 到达与旧 STA 丢失交错，以及重复不变快照抑制。STA/AP Path Set 并存及多 STA 顺序稳定性复用既有 `LanTransferPathSetTest`。本批未修改生产 runtime；该测试是过滤器状态机的确定性 Characterization，不等价于真实 Android OS/OEM 回调或 `Network.bindSocket` 验证。真机验收仍暂停，生产分支保持冻结，Stage 0 不因本批测试通过而 Exit。

- CI Run #3084 / 48701701646（候选提交 `29d1d26ac2742156b7bc18a6cc072af95ac5a899`）：8/8 Jobs 全部成功，包含 Android `testDebugUnitTest`、Debug APK、Slim Release APK、Python、Windows Socket Binding、Linux/Windows 三节点模拟器与 Rescue2 验证。Artifact `16481953770`（`app-diagnostic-and-slim-apks`，838,202 bytes），上传 ZIP SHA-256 `bec784ae23ba2fe4d1abb74f2ef5fbd53ff880f54804eb5c442469dcbfa68f77`。

- 追加真实业务回调类集成用例 `TrackingServiceLifecycleTest.wifiLanNetworkCallbackWiresOrderedEventsIntoPathFilter`：通过实际 `WifiLanNetworkCallback` 回调入口注入 onAvailable、早期 LinkProperties、Capabilities 排除、新 Network available、旧 Network lost，断言 filter 的 membership/link snapshot 状态由回调本身更新。VPN 排除和 VPN LinkProperties burst 的具体分类仍由 `LanNetworkEventFilterTest` 单测覆盖；本集成测试用空 Capabilities 表示非 Wi-Fi membership，避免依赖 SDK 隐藏构造器。
- Run #3087 / 48702812328（提交 `95c0327c5d44d463e74e4622e7110a584be3c631`）8/8 Jobs success；Android `testDebugUnitTest`、Debug APK、Slim Release APK 及所有跨平台 Jobs 通过。Artifact `16482675853`，`app-diagnostic-and-slim-apks`，838,166 bytes。
- Run #3085/#3086 是测试 harness API 编译失败，已定位并修正；不能将其作为生产代码缺陷，也不能从中继承通过结论。


## 2026-12-11 Path Snapshot / Listener 不完整输入保留门禁

- 新增 TrackingService 服务级测试 incompletePathSnapshotRetainsListenerUntilCompleteReplacementArrives：验证生产协调器在不完整 Path Set 时保留旧 Socket/Lease/Generation，不创建额外 Listener；收到完整 Snapshot 后，旧 receive-loop 退出、新 Listener 自动接管，旧 Lease 被移除，新 Lease 与当前 Snapshot 对齐，Path Generation 不变。
- Run #3088（48704339519）因测试反射参数错误失败，并有一次 DiagnosticExecutorTest 稳定码断言失败；修复调用后 Run #3089（48704356427）8/8 Jobs success，Android 555 tests / 0 failures，Artifact 16481484920（838,115 bytes）。候选提交 9f4dc4419c7ed39180727fd6a6bab1abb85d9d95。
- 证据等级：ROBOLECTRIC_TRACKING_SERVICE_LIFECYCLE + CONTROLLED_REAL_DATAGRAM_SOCKET + PRODUCTION_PATH_COORDINATOR。仍不等价于物理设备 Android ConnectivityManager 回调、OEM STA/AP/VPN、Network.bindSocket 绑定、真实网络恢复时延和资源消耗测量。
- 生产分支保持冻结，PR #9 不得在未经明确授权时合并；真机验收继续暂停。


## 2026-12-11 Android Network.bindSocket 调用契约门禁（候选验证中）

- 候选提交 `1e5223755c008284f2c8ae9c5537ea10d939cbb4`：为 Android Network UDP 广播 Listener binding 增加包内测试 seam；生产默认实现仍直接执行 `plannedPath.network.bindSocket(socket)`，并在其成功后才 bind wildcard UDP port。
- 新增确定性测试覆盖 Network 对象身份、bindSocket-before-bind 顺序、单次绑定调用，以及 Network bind 失败后不执行 wildcard/default-route fallback。该测试不是 Android kernel routing 仿真；不能作为真实 Network 流量归属证明。
- TrackingService 主路径在 bind 前复核 Network capabilities（非 VPN Wi-Fi）、LinkProperties interface 和精确本地 IPv4 地址；Secondary Listener 也使用同一绑定 helper。失败路径不应发布 Listener Lease，Socket 由 Listener worker finally 清理。后续自动恢复仍需以新完整网络事件或既有 retry 生命周期验证。
- Run #3090 / 48705581043：Attempt 1 有 1 项既有异步 ACK 时序测试失败（7/8 Jobs success）；仅重跑失败 Jobs 后 Attempt 2 8/8 Jobs success，Android `testDebugUnitTest`、Debug APK 与 Slim Release APK 构建全部成功。Artifact `16483952355`，`app-diagnostic-and-slim-apks`，838,878 bytes。Attempt 2 通过表示该时序失败未重现，不等于 ACK executor 2 秒等待问题已根因修复；应独立审计，不得把无关 ACK 测试改动混入本批。
- 证据边界：本门禁只能提升到应用层绑定调用契约 + fail-closed 单元测试；真实 Android Network.bindSocket、OEM STA/AP/VPN 路由、多路径收发和真机恢复时延仍未验证。生产分支冻结，PR #9 不得未经明确授权合并，真机验收继续暂停。


## 2026-12-11 Overlapping STA callback / stale onLost handoff gate

- Candidate code commit: `0672218675ec0396d9ee240a71a1956db79853ec`. The TrackingService callback event-sequence test now models old STA available, replacement STA available before old STA loss, and then delayed old STA onLost. It exercises the two Android Network identities through the Path Lifecycle overlap and retirement sequence.
- Assertions: old STA loss retires only the old path; replacement Network membership remains cached in `LanNetworkEventFilter`; replacement `LanPathVersion`/Generation remains current; the replacement is not revoked by the stale old callback. The prior test only proved that replacement LinkProperties remained observable; this closes the lifecycle-retirement assertion gap.
- No production runtime code changed in this batch: current callback path already scopes filter state by Network identity, and `LanPathLifecycle.reconcileCompletePlan` retires only identities absent from the complete current plan. This batch strengthens regression evidence rather than adding a callback filter patch.
- CI Run #3093 / 48707581363: completed success, 8/8 Jobs. Android `testDebugUnitTest`, Debug APK and Release APK build succeeded; Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all succeeded. Artifact `16485315063`, `app-diagnostic-and-slim-apks`, 838,874 bytes.
- Evidence boundary: direct callback invocation + Robolectric Path Lifecycle integration does not emulate Android framework callback scheduling, real concurrent STA/AP/VPN routing, or ZTE OEM behavior. Listener bind-failure recovery timing and idle resource behavior remain device-level evidence gaps.
- Production branch remains frozen and unchanged; PR #9 remains unmerged; field acceptance remains paused.


## Primary Listener bind-failure event recovery gate (2026-12-11)

- Candidate code commit: `217db052ae07040c1fb6e7b54f29ab37dc02cdd4`.
- Added a TrackingService service-level recovery test with a deterministic first primary-socket bind failure. It verifies the failed listener leaves no running state and publishes no Listener Lease, closes the failed socket, then a subsequent valid Path Plan event (same topology) promptly starts a replacement socket and publishes exactly one Lease.
- This confirms the current coordinator can use a subsequent valid network/path event to wake recovery without waiting for the exponential retry timer. No production runtime code changed in this batch; the new evidence is a regression test of the existing recovery path.
- Run #3094 / 48708415453 completed success, 8/8 Jobs. Android `testDebugUnitTest` and `assembleDebug` completed successfully; Slim Release `assembleRelease -PincludeDiagnostics=false` completed successfully. Python (627 tests, 1 skipped), Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 jobs all passed.
- Artifact `16483668901`, `app-diagnostic-and-slim-apks`, 838,886 bytes; ZIP SHA-256 `09ead5211e893784fa432703af159809ac1005188a57bbcb1b0c3bffa9aec6a4`.
- Evidence boundary: this is Robolectric/service-level recovery using a deterministic socket seam. It does not prove real Android OS Network.bindSocket routing, actual STA/AP/VPN/OEM callback delivery, device recovery latency, or idle resource stability. The separate delayed-old-Listener-finally versus replacement-Lease race still needs a dedicated test.
- Production branch remains frozen and unchanged; PR #9 remains open and unmerged; real-device acceptance remains paused.


## 2026-12-11 Primary Listener cleanup-tail race / event recovery gate

- Candidate tested head: `d09a13b0abe687a4be1f771553478d49a8c4e0b3`. A no-op-by-default TrackingService test seam runs after the concrete Listener Lease/Socket/owner cleanup and before retry/handoff scheduling. The delayed-finally test pauses there, publishes a replacement after a fresh Path event, then resumes the old finally and verifies it cannot revoke the replacement Lease, close its Socket, or invalidate its PathVersion.
- The deterministic bind-failure test now pauses after cleanup but before retry scheduling; a same-topology valid Path event starts the replacement Listener before timer retry. This avoids polling for a transient false running flag and makes event-vs-retry ordering explicit.
- Earlier attempts #3097–#3100 exposed test compilation and test-ordering/synchronization assumptions. They are not production runtime failure evidence. Final Run #3102 / 48713436321 completed success, 8/8 Jobs; Android tests, Debug APK, Slim Release APK, Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed. Artifact `16487062724`, 838,899 bytes, SHA-256 `58db0a7c37c27e3c72c876b747767f00cd64d2e1e0dd7bfc7501374331a30e0f`.
- Evidence grade: Robolectric TrackingService lifecycle + deterministic DatagramSocket seam. It does not establish Android OS/OEM callback ordering, real kernel Network.bindSocket routing, ZTE STA/AP/VPN behavior, device recovery latency, or idle resource consumption. Stage 0 is not passed by this batch; real-device acceptance remains paused.
- Production branch `feature/lan-p2p-v2-only` remains frozen and unchanged; PR #9 remains open, isolated and unmerged. No merge authorization is implied.


### 2026-12-11 — Stable LAN callback and Listener resource pressure gate

- Candidate test commits: callback filter stress `2205589274f6ab9bb8f1c5e78ceada43a0790060`; 1,000 repeated complete-plan reconciliations `026f16cb71d66ffdbf3efa4192a2339266c57017`.
- Tests cover a 10,000-iteration stable callback burst, old/new STA overlap with delayed old `onLost`, and 1,000 identical calls through the production Path Plan coordinator. The stable coordinator replay preserves Listener Lease identity, resource owner, socket, dispatch context and socket generation.
- Run #3103 / 48715488816 had 7/8 Jobs success; one existing delayed-old-finally lifecycle test failed at replacement refresh. The same test passed in the full follow-up Run #3104 / 48715693010. Record as a non-reproduced test timing failure, not as a proven runtime defect or a code fix.
- Run #3104 completed 8/8 Jobs success. Artifact `16488621386`, 838,846 bytes, SHA-256 `32878aedcea38c605dea0d31a908aee6e4cb92bc9c805ba98322de96ef630c85`.
- Evidence grade: Robolectric callback/filter and service-coordinator simulation. It does not measure real device CPU/energy/wakeups, Android framework callback scheduling, actual OEM STA/AP/VPN routing, or ZTE recovery latency.
- No production runtime changes. Production branch remains frozen; PR #9 remains open/unmerged. Stage 0 and field acceptance remain not passed/paused.


## 2026-12-11 多网络切换与资源生命周期压力门禁（PR #9 / Run #3109）

- 候选最终测试 SHA：`0f383d3d1db8d9a41f829da868d69ec00435b0aa`。仅候选分支修改，生产分支保持冻结。
- 修复回调幂等：`LanNetworkEventFilter.onAvailable` 现在仅在新 Network 或重新加入时返回 true 并清空旧 LinkProperties 基线；重复 onAvailable 返回 false。TrackingService 仅在 true 时安排 Wi-Fi LAN Path Set 刷新，避免重复可用通知导致重复刷新和清除缓存。
- 新增 `LanMultiNetworkLifecycleStressTest`，组合生产 Filter、Path Lifecycle、Path Registry、Resource Owner 与实际绑定 DatagramSocket；覆盖 STA/AP 并存、VPN 排除、250 次 VPN LinkProperties 变化、新旧 STA 重叠与迟到 onLost、10,000 组稳定回调、快照排序不变性及完整 teardown。Harness 计数：3 次显式 Path Set 发布、3 个 Socket/Lease 创建、完整生命周期后 3 个关闭/撤销；稳定回调期只有 1 次初始有效 LinkProperties 刷新决策。计数属于测试 Harness，不是运行时真实接口枚举遥测。
- Run #3105 曾有 1 项旧 Listener bind-failure 恢复测试即时状态断言失败（563 tests, 1 failed）；不得标记为通过。后续 #3106、#3107、#3108、#3109 均 8/8 success，失败未再复现。最终 Run #3109 精确匹配上述 SHA，Android 单测/Debug/Slim Release、Python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 全部通过。Artifact ID `16488830349`，838,912 bytes，Artifact ZIP digest `sha256:ac0aaa0da4354c4593626042193e690a2892bc38c8f2fc093de8347f724623f3`。
- **证据边界：** 不等于 Android OS/OEM 回调、真实 Network.bindSocket 路由、ZTE STA/AP/VPN 现场恢复、CPU/唤醒/耗电和接口枚举实际成本验收。Stage 0 未通过，真机验收仍暂停。PR #9 Open、未合并；生产 HEAD `3f48995e857212dd42b94063f9e2e398511f8161` 未变化。


## 2026-12-11：Wi-Fi Callback → Production Coalescer 集成门禁

- 新增 `wifiLanCallbackBurstUsesOneQueuedProductionRefreshWorker`：通过反射实例化实际 `TrackingService.WifiLanNetworkCallback`，在维护线程确定性阻塞期间注入 `onAvailable` 与重复 `onLinkPropertiesChanged`，断言实际 `wifi-lan-refresh` 生产任务只占一个队列槽，并且状态最多标记一次 fresh-snapshot rerun。
- 该用例补足了此前热点 coalescer 测试与 Wi-Fi callback 过滤测试之间的证据断层：现在直接覆盖 Wi-Fi 回调到生产 coalescer 的接线；不声称完成真实 ConnectivityManager 接口枚举或 Android OS 网络切换验收。
- 源码审计另确认 `refreshWifiLanTransport()` 在 `currentLanTransferPathSet()` 后仍调用 `buildWifiLanFingerprint(cm)`，会再次读取选定 Wi-Fi Network 的能力/LinkProperties。该重复读取目前保留，因为现有路径集未携带选定主路径的完整 RouteInfo 指纹；直接改用 Path Set fingerprint 会丢失 route-only 变化语义。后续应将选定主路径指纹并入同一不可变快照后再消除重复查询，不能以删掉路由检测换取表面上的单次枚举。
- 本批不修改生产运行时代码；生产分支保持冻结，真机验收继续暂停。

## Wi-Fi callback → production coalescer integration gate (Run #3110, 2026-12-11)

- Tested code commit: `97dc288cf0916c4d8218c21d96c0f16efb1be744`.
- Added `wifiLanCallbackBurstUsesOneQueuedProductionRefreshWorker`: instantiate the actual `TrackingService.WifiLanNetworkCallback`; hold the maintenance worker behind a deterministic latch; inject `onAvailable` plus repeated identical `onLinkPropertiesChanged`; assert the Wi-Fi callback path occupies one queued `wifi-lan-refresh` worker and records at most one fresh-snapshot rerun.
- This closes the integration evidence gap between the callback-class filter test and the generic coalescer test: the real Wi-Fi callback class now demonstrably enters the production `wifi-lan-refresh` coalescer. It does not claim real OS callback delivery, actual ConnectivityManager enumeration counts, kernel routing, or ZTE recovery latency.
- Run #3110 / `48719787886` Attempt 1: 7/8 Jobs success; Android build failed in the pre-existing `validNetworkEventWakesPrimaryListenerAfterBindFailureWithoutPublishingFailedLease` assertion at `TrackingServiceLifecycleTest.java:582`. The new callback-burst test was not in the failure list. This same listener-state assertion had failed in Run #3105; do not label Attempt 1 successful or claim the root cause fixed.
- Re-ran failed jobs only. Attempt 2 completed Run #3110 with 8/8 Jobs success. Android `testDebugUnitTest` + `assembleDebug` succeeded (`BUILD SUCCESSFUL in 1m 39s`), Slim Release `assembleRelease` succeeded (`BUILD SUCCESSFUL in 15s`); Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 jobs all succeeded.
- Artifact `16489669825`, `app-diagnostic-and-slim-apks`, 839,025 bytes; Artifact ZIP digest `sha256:c315b03ea4ae7dd46d2c4546d387545ab100495464f046f4f7a4048ee8c7d5f8` (not an individual APK digest).
- Source audit retained one unresolved optimization: `refreshWifiLanTransport()` still re-reads the selected Wi-Fi Network for its route-sensitive fingerprint after building the full Path Set. Removing that read by substituting the current Path Set fingerprint would lose route-only change detection; safely eliminating the duplicate read requires carrying the selected primary's complete RouteInfo fingerprint inside the same immutable snapshot. No unsafe shortcut was applied in this batch.
- No production runtime code changed in this batch. Production branch remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`; PR #9 remains open/unmerged. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.


## Primary Wi-Fi RouteInfo captured in the shared Path Snapshot (Run #3113, 2026-12-11)

- Runtime/test implementation commit: `ba140498ec726c11bcc3d6ad163475e582333827`; Python contract correction: `e2520df5ec9c003b9209c1a9dcd366b4fe61057f`; primary-selection characterization tests: `66b89411e3d9a55cba8a18f82b6c606fcda43b37`.
- `currentLanTransferPathSet()` now performs one `getAllNetworks()` enumeration. During that pass it reads each Network's capabilities once, reads each Wi-Fi or cellular/VPN LinkProperties once, caches Wi-Fi LinkProperties, and collects cellular/VPN interface exclusions. The local-interface candidate pass reuses those exclusions rather than enumerating ConnectivityManager again.
- Primary selection semantics are preserved and extracted into `selectPrimaryWifiNetwork()`: active Wi-Fi wins; when active is not Wi-Fi, exactly one Wi-Fi candidate is accepted; multiple non-default Wi-Fi candidates remain ambiguous and fail closed; no Wi-Fi returns no primary Network.
- The selected primary Network and its full canonical fingerprint (Network, interface, sorted LinkAddress entries and sorted RouteInfo entries) are now immutable `LanTransferPathSet` metadata. This route fingerprint is deliberately separate from `snapshotFingerprint()`: a route-only change updates the primary route fingerprint but does not change Path Set fingerprint or Path Identity/Generation.
- `refreshLanChatListenerPathPlan()` consumes the selected Network from the shared snapshot; `refreshWifiLanTransport()` consumes `paths.primaryWifiRouteFingerprint()`. Neither path performs a second Wi-Fi Network selection/LinkProperties/RouteInfo read for this refresh.
- Added tests for route-only change isolation, active-Wi-Fi preference, unique-candidate fallback, ambiguous multi-Wi-Fi fail-closed behavior, and ambiguous route metadata. Updated the Python source contract to assert one `getAllNetworks()` call in the Path Set builder and snapshot reuse by the refresh/Listener wrappers.
- CI history: Run #3111 / `48724965661` failed the old Python source-contract assertion that expected a second `selectWifiLanNetwork(cm)` call; this was a stale test expectation after the intended refactor. Run #3112 / `48725093110` passed its seven validation jobs, but Android build was skipped because that follow-up changed only the Python contract test. Run #3113 / `48725270988` then ran the full pipeline and completed with 8/8 Jobs success. Android `testDebugUnitTest` + `assembleDebug` succeeded (`BUILD SUCCESSFUL in 1m 42s`); Slim Release `assembleRelease` succeeded (`BUILD SUCCESSFUL in 18s`); Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 jobs all succeeded.
- Artifact `16492421464`, `app-diagnostic-and-slim-apks`, 840,864 bytes; Artifact ZIP digest `sha256:729a0dd818b8d52e0fb314cf5edf7684a158fcceef8e890e6fa2171851dd84cd` (not an individual APK digest).
- Evidence boundary: this establishes the application-level snapshot/enumeration contract and unit/build validation. It does not prove real Android OS/OEM callback delivery, actual Network.bindSocket kernel routing, ZTE STA/AP/VPN packet behavior, field recovery latency, or idle CPU/wakeup/power measurements.
- Production `feature/lan-p2p-v2-only` remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open and unmerged, base `test/primary-snapshot-base-20261210`. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.


## Counted ConnectivityManager snapshot reads and fail-closed fixtures (Run #3119, 2026-12-11)

- Production/test seam commit: `1a4bd2e37b0b8aee6087b4bac9acfc26e28c1c7a`; counted snapshot fixtures: `8e008aac029ca0550b554d129687f422388e5f31`; SDK-stub compile corrections: `54506ec22c7c02462a93d1a16f88bf328365dc16` and `7e8c27ef63eb5538f1597a1e166a1ae5533798ef`; final tested head: `a18f4f26110b9f7dc318067aa7703572e4ca39f8`.
- Extracted the production snapshot algorithm into package-visible `buildLanTransferPathSet(LanNetworkSnapshotReader, localCandidates)`. The production wrapper still uses the real `ConnectivityManager`; the narrow reader seam lets deterministic tests count each Android read without relying on Robolectric's implicit service state.
- Added `LanNetworkSnapshotBuilderTest` with a counting fake reader. It asserts one `getAllNetworks()` call; one `getNetworkCapabilities()` call per returned Network; one `getLinkProperties()` call for each Wi-Fi or cellular/VPN Network and zero for unrelated Ethernet; one active-Network read for a complete snapshot; and no active-Network read once an incomplete snapshot is detected.
- Scenario coverage: concurrent STA + unrepresented AP candidate; cellular/VPN interface exclusion; active Wi-Fi selection among multiple Wi-Fi Networks; unique Wi-Fi fallback while cellular is active; ambiguous non-default Wi-Fi rejection; null capabilities; missing Wi-Fi LinkProperties; missing VPN LinkProperties; Wi-Fi with no usable LAN IPv4; and no Android Networks with a single unrepresented AP candidate. Every incomplete case throws and returns no partial Path Set.
- CI failures were analyzed and corrected rather than waived: Runs #3114 (48727079887) and #3115 (48727148856) failed the old Python source contract after the builder was extracted; #3116 (48727187087) passed after the contract was updated. Run #3117 (48727322805) exposed test-fixture use of hidden Android APIs at compile time; #3118 (48727622532) exposed one remaining hidden LinkProperties API call. The fixture was corrected to use Robolectric's supported shadow/reflection path. Final Run #3119 / [48727851266](https://github.com/shua00/rebackmyphone3/actions/runs/48727851266) completed **8/8 Jobs success**.
- Run #3119 Android `testDebugUnitTest` + `assembleDebug` succeeded (`BUILD SUCCESSFUL in 1m 24s`); Slim Release `assembleRelease` succeeded (`BUILD SUCCESSFUL in 14s`). Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 jobs all succeeded.
- Artifact `16492936925`, `app-diagnostic-and-slim-apks`, 842,085 bytes; Artifact ZIP digest `sha256:f71b04c9d5d6f0e666dbe77ed2c137d5a4459b94a80769a894757e1e65d6b578` (not an individual APK digest).
- Evidence boundary: the counting fake validates the exact production snapshot algorithm and call contract, while Robolectric validates application-level behavior. It does not instrument the Android OS Binder/ConnectivityService itself, prove OEM callback timing, kernel `Network.bindSocket` routing, ZTE STA/AP/VPN packet behavior, field recovery latency, or idle CPU/wakeup/power usage.
- Production `feature/lan-p2p-v2-only` remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open and unmerged, base `test/primary-snapshot-base-20261210`. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.


## Startup snapshot capture/publication race closure (2026-12-11)

- Source audit found one bypass of the shared reconciliation transaction: the service-startup overload refreshLanChatListenerPathPlan(cm, reason) captured currentLanTransferPathSet(cm) before entering lanPathReconcileLock, while NetworkCallback and user refresh paths already held that lock across capture and publication.
- Race: startup could capture an older complete snapshot, pause; a newer callback could capture and publish the current topology; then startup could acquire the lock and publish its stale captured Path Set. LanPathLifecycle synchronized publication alone cannot detect freshness of an already-built input snapshot.
- Fixed the startup overload so snapshot capture and delegated publication both occur under the same lanPathReconcileLock. Java monitor reentrancy preserves the existing downstream method structure; no new lock, epoch counter, Path Generation rule, or publication point was added.
- Added a Python source-contract regression that requires the lock to precede both currentLanTransferPathSet(cm) and publication in this exact production startup entry. This verifies the structural serialization invariant; it is not an OS/OEM timing test or a claim of field callback validation.
- This is a narrow runtime correction, so the full Android test/build workflow is required. Production branch remains frozen; PR #9 remains isolated and unmerged. Stage 0 is not passed; real-device acceptance remains paused.

- CI first attempt: Run #3120 / 48728813228 had 7/8 non-build validation jobs finish, but Python failed because the new source-contract assertion incorrectly compared the nested call's textual occurrence order (the outer method invocation begins before its snapshot argument). The production change was not implicated; corrected the contract to assert that the complete capture-and-delegate expression occurs inside the lock-protected method. Android build was skipped because the prerequisite validation failed; this attempt is not counted as a pass.

- Run #3121 / 48728939832 completed success for all 7 validation jobs: Python 628 tests (1 skipped), Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed. The Android build job was skipped by the workflow's push-diff optimization because this follow-up commit only changed the Python contract/docs relative to the preceding runtime commit; therefore #3121 is not the final Android build gate.
- Added a service-closed fast guard before startup snapshot enumeration, avoiding unnecessary ConnectivityManager reads after teardown; the source contract asserts the guard precedes lock acquisition. This app-source change deliberately causes the next workflow push to include the Android build gate, so the tested runtime correction and Debug/Release compilation are verified together.


## Startup snapshot transaction closure — final CI (Run #3122, 2026-12-11)

- Final candidate code HEAD: 626fc7335e0daf34329ab157ef872c878240244b. Startup path refresh now returns before work if the service/dispatch gate is closed, then holds lanPathReconcileLock continuously across currentLanTransferPathSet(cm) and complete Path Plan publication. The nested synchronized publication is reentrant on the same monitor. No extra epoch, generation, lock, or parallel publication point was introduced.
- Root cause was a real lock-boundary inconsistency: NetworkCallback refresh already captured and published under lanPathReconcileLock; the startup overload captured outside it and only locked during downstream publication. A stale startup Path Set could therefore overwrite a newer callback Path Set. The fix serializes both paths at the single existing transaction boundary.
- Regression contract: test_startup_snapshot_capture_and_publication_share_reconcile_lock asserts the startup entry's service-closed guard and that the capture-and-delegate expression is inside the lock-protected method. This is a source-level structural invariant check, not a deterministic Android OS callback race simulation; no real OEM callback scheduling claim is made.
- CI failure history: Run #3120 / 48728813228 failed one new Python assertion because the test compared nested call text positions incorrectly; Android build was skipped after that prerequisite failure. The assertion was corrected. Run #3121 / 48728939832 completed 7/7 validation jobs successfully (Python 628 tests, 1 skipped), but Android build was skipped because the push-diff optimization saw only Python/docs changes. A subsequent app-source lifecycle guard commit forced the required Android build gate.
- Final Run #3122 / [48729102804](https://github.com/shua00/rebackmyphone3/actions/runs/48729102804) completed success, **8/8 Jobs**. Python 628 tests / 1 skipped; Windows Socket Binding; Linux/Windows three-node simulator; Linux/Windows Rescue2; Android `testDebugUnitTest`, `assembleDebug` (`BUILD SUCCESSFUL in 1m 29s`) and Slim `assembleRelease` (`BUILD SUCCESSFUL in 14s`) all passed.
- Artifact `16493233186`, `app-diagnostic-and-slim-apks`, 841,889 bytes; Artifact ZIP SHA-256 `57017e507720dbbfac5bde0478e35c757fba1f2484b0e77ca90f962d03617b08` (ZIP digest, not individual APK SHA-256).
- Evidence boundary: application-level startup/callback reconciliation lock ordering and Android unit/build validation are established. Real Android OS/OEM callback delivery, actual Network.bindSocket kernel routing, ZTE STA/AP/VPN packet behavior, field recovery latency, and idle CPU/wakeup/power remain unverified. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.
- Production branch remains unchanged at 3f48995e857212dd42b94063f9e2e398511f8161. PR #9 remains Open, unmerged, mergeable=true, base test/primary-snapshot-base-20261210. No merge authorization is implied.


## Follow-up audit boundary: remaining Path Set capture wrappers

- Post-Run-#3122 call-site audit found additional independent snapshot-capture wrappers that also capture currentLanTransferPathSet(cm) before entering their downstream synchronized publication methods: refreshLanTransferTcpListener(reason), refreshLanTransferPairingControlHost(reason), refreshLanTransferDiscovery(reason), and the hotspot/tethering maintenance callback. The Wi-Fi callback and user-triggered shared refresh paths already hold lanPathReconcileLock around capture; the startup Chat path was fixed in this batch.
- These wrappers are not silently treated as fixed by the startup change. The next batch must classify each callsite as read-only endpoint validation versus resource publication, then move every publication-producing capture into the same existing lock transaction (or route through one shared snapshot transaction) and add a single contract over the complete call graph. Avoid nested independent enumeration when a caller already owns the complete Path Set.
- This finding narrows the claim for Run #3122: the startup Chat publication race is closed and fully built/tested; global serialization of every Transfer/Pairing/Discovery/Hotspot snapshot publication is still pending. Production remains frozen; PR #9 remains unmerged; Stage 0 is not passed and device acceptance remains paused.


## Unified Path Snapshot publication transaction — implementation batch (2026-12-11)

- Closed the remaining resource-publication capture gaps identified in the call-site audit. The no-argument wrappers for TCP Listener, Pairing Control Host, and Discovery now hold the existing lanPathReconcileLock from the service/feature guard through currentLanTransferPathSet(cm) and their resource reconciliation call. Teardown/disabled-feature cleanup also runs inside the same transaction, with a dispatch-gate closed check before enumeration.
- Hotspot/tethering maintenance now acquires the same lock before snapshot capture and keeps it through both Chat Listener Plan and Transfer resource reconciliation. It captures exactly one immutable LanTransferPathSet and shares it with both subsystems.
- Existing callers that already supply a Path Set continue using that immutable snapshot; nested synchronized calls are reentrant on the same monitor. No new lock, generation counter, or independent publication path was added.
- Read-only endpoint-selection snapshots used by pairing initiation/commit remain outside this resource-publication transaction by design: they choose a one-shot destination and do not create/update/revoke Listener/Discovery/Pairing resources.
- Added source-contract tests covering all three Transfer capture wrappers and hotspot single-capture / Chat+Transfer publication lock ordering. These assert structural transaction boundaries, not Android framework callback scheduling or kernel socket behavior.

- Run #3123 / 48730217060 exposed two errors in the new Python test harness, not product code: the added tests called `read()`/`method()` helpers that do not exist on `LanTransferEventDrivenContractTests`. The test class provides `_method()` and its source is already cached in `self.source`; corrected the tests to use that existing helper and exact method boundaries. The validation run stopped at Python (631 tests, 2 errors, 1 skipped), so Android build did not execute. This attempt is not a pass; rerun required.

- Run #3124 / 48730348020 completed failure: all six non-Python validation jobs passed, but one source-contract test used a method-boundary signature that did not match the production method's wrapped declaration line (`refreshLanTransferTcpListener` places `LanTransferPathSet paths` on the following line). The production code was not implicated. Corrected the test boundary to use the stable first-line signature prefix. Python ran 631 tests with 1 error / 1 skipped; Android build was skipped. Rerun required.

- Run #3125 / 48730494033 completed success for all 7 non-build jobs. Python: 631 tests passed, 1 skipped; Linux/Windows three-node simulator, Linux/Windows Rescue2, Windows Socket Binding and Android-change detection all passed. Android build was skipped because this push changed only tests/docs relative to the preceding runtime push. Added an explicit production-method contract comment at the shared Transfer reconciliation boundary, then triggered a final app-source push to force the Android Debug/Release build gate.


## Startup shared-snapshot completion (2026-12-11)

- Final call-graph review found that startup still had two individually locked but independently captured snapshots: Chat startup used `refreshLanChatListenerPathPlan(cm, reason)` and the queued Transfer startup wrapper enumerated again. Although each publication was serialized, the initial Chat and Transfer resources could begin from different topology epochs.
- Replaced the two startup captures with one transaction under lanPathReconcileLock: capture one `startupPaths`, reconcile Chat from it, seed the primary Rescue Listener after Path Lifecycle publication, then reconcile TCP/Pairing/Discovery Transfer resources from the exact same immutable Path Set. A failed/incomplete capture retains last-known-good plans/resources but still starts the primary Rescue Listener.
- Removed the second queued startup refresh; later Network/hotspot events remain the source of subsequent topology reconciliation. This avoids duplicate startup enumeration and stale startup work queued behind a newer event.
- Added a source contract asserting one capture and the lock/capture/Chat/Rescue/Transfer ordering. This is structural application-code evidence; Android OS/OEM callback delivery, actual socket routing and device behavior remain outside this test.
- Run #3126 / 48730653952 completed success, 8/8 Jobs. Python 631 tests / 1 skipped; Android `testDebugUnitTest`, Debug `assembleDebug` (BUILD SUCCESSFUL in 1m 32s), Slim Release `assembleRelease` (BUILD SUCCESSFUL in 15s), Linux/Windows simulators, Rescue2 and Windows Socket Binding all passed. Artifact 16493524104, 842,404 bytes, ZIP SHA-256 `2e792bdcc5956f60bbb004c1bb2a1ca6a20252bbb6513d72a680bdb76108d3a4` (ZIP digest, not APK digest).

- Run #3127 / 48731170319 exposed two stale source-contract expectations after startup was intentionally consolidated: the secondary-listener test and hotspot/startup test still expected the old independent Chat-only startup overload. The implementation now uses one `startupPaths` for Chat, primary Listener sequencing, and Transfer. Updated both assertions to the new shared-snapshot order. Python reported 631 tests with 1 failure, 1 error, 1 skipped; six other jobs passed; Android build was skipped by the validation dependency. This is a test expectation update, not a production-code failure; rerun required.

- Run #3128 / 48731334997 completed success: all 7 non-build validation jobs passed, including Python 631 tests / 1 skipped and Linux/Windows simulator, Rescue2 and Windows Socket Binding. Android build was skipped because this push only corrected test expectations/docs after the preceding Android-source change; added a method-level production contract comment on the snapshot capture API and triggered the final Debug/Release build gate.


## Unified snapshot publication batch — final result (Run #3129, 2026-12-11)

- Tested runtime/code HEAD: `c1248a38eaae9cdaa93532dbe166249dd582d7b4`. Final Run #3129 / `48731490286` completed `success`, **8/8 Jobs**.
- Python validation: 631 tests passed, 1 skipped. Linux/Windows three-node simulator, Linux/Windows Rescue2 reference model, Windows Socket Binding and Android-change detection all passed.
- Android `testDebugUnitTest` passed. Debug `assembleDebug`: `BUILD SUCCESSFUL in 2m 12s`; Slim Release `assembleRelease`: `BUILD SUCCESSFUL in 19s`.
- Artifact `16494841547`, `app-diagnostic-and-slim-apks`, 842,161 bytes; Artifact ZIP SHA-256 `558703b6b4d31a6f1732f981a69e0346b5d216a0908920b288895e5c42bbcca2` (ZIP digest, not individual APK SHA-256).
- Final production callsite classification: resource-publishing capture paths are serialized by the one existing `lanPathReconcileLock`: service startup (one shared `startupPaths` for Chat, primary Rescue Listener ordering and Transfer), startup Chat wrapper, Wi-Fi callback refresh, user refresh, TCP Listener wrapper, Pairing Control Host wrapper, Discovery wrapper, and hotspot/tethering event. Hotspot captures once and shares the same Path Set across Chat/Transfer. Existing nested synchronized calls are reentrant; no extra lock or generation state was added.
- Remaining `currentLanTransferPathSet(cm)` calls in pairing initiation/commit are one-shot endpoint-selection reads only; they do not publish or mutate Listener/Discovery/Pairing resources and are intentionally not serialized as resource transactions.
- Added structural source contracts for all Transfer wrappers, hotspot single-capture sharing, and startup single-snapshot ordering. These prove source-level lock boundaries, not runtime scheduling guarantees from Android ConnectivityService/OEMs.
- Evidence boundary: application-level publication serialization and Debug/Release build are validated. Android OS/OEM callback delivery, actual `Network.bindSocket` kernel routing, ZTE STA/AP/VPN packet reachability, recovery latency and idle CPU/wakeup/power are still unverified. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.
- Production branch remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open, unmerged, base `test/primary-snapshot-base-20261210`; no merge authorization is implied.


## Deterministic concurrency acceptance — Batch 2 (2026-12-11)

- Scope: isolated candidate PR #9 only. Production branch was not changed; PR remains open/unmerged.
- Added `TrackingServiceMaintenanceCoalescingTest`, exercising the production `executeCoalescedMaintenance` implementation through the service. A CountDownLatch holds the first in-flight Wi-Fi refresh while 1,000 duplicate callback arrivals are injected; the test proves exactly one necessary fresh-state rerun, then uses a FIFO executor barrier to assert the coalescer state returns to idle. No Thread.sleep or timing guess is used.
- Added a second CountDownLatch barrier test against the actual per-Service `lanPathReconcileLock`: an older captured snapshot is held through its publication boundary while a newer refresh attempts the same monitor; after release, the newer complete snapshot is the final published topology. Same local-interface Path Identity retains Generation 1 while snapshot revision advances to 2. This pairs with the existing source-contract assertion that production startup captures and delegates the Path Set inside this same monitor.
- Existing focused regression coverage was re-audited and retained: delayed old STA `onLost` removes only its own Network-keyed filter state; old Listener Lease compare-and-remove cannot delete a replacement Lease; Path Write Gate retirement waits for in-flight dispatch and invalidates the old owner; stale snapshot dispatch is rejected while replacement dispatch reaches a real loopback UDP receiver; Snapshot-only/Route metadata updates retain Path Generation; independent secondary path remains current when primary snapshot changes.
- CI closure: Run #3130 / [48733351454](https://github.com/shua00/rebackmyphone3/actions/runs/48733351454) 8/8 success (initial coalescer test). The snapshot barrier test was then added and its latch ordering tightened in a follow-up commit; both intermediate runs #3131 / [48733851994](https://github.com/shua00/rebackmyphone3/actions/runs/48733851994) and final Run #3132 / [48733872204](https://github.com/shua00/rebackmyphone3/actions/runs/48733872204) completed **8/8 Jobs success**. Final #3132: Python 631 passed / 1 skipped; Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed; Android `testDebugUnitTest`, Debug APK (`BUILD SUCCESSFUL in 1m 26s`) and Slim Release APK (`BUILD SUCCESSFUL in 14s`) passed.
- Final tested code HEAD: `ef72e4883dfea8da3ba48958f0eddc9795fbe50c`. Final Artifact ID `16494699685`, size 842,265 bytes; ZIP SHA-256 `4c158198d90bf05f544f8e0b4e8b6ad440ce04e14b6adf3e9b6c30177d81a660` (artifact ZIP digest, not individual APK digest).
- This batch changes test coverage only; no production runtime code, protocol, schema, dependencies, or workflow changed. It establishes deterministic app-level monitor/coalescer/gate behavior and existing lifecycle invariants. It does not prove OEM callback delivery order, actual ZTE STA/AP/VPN packet routing, field recovery latency, or idle CPU/wakeup/power.
- Production HEAD remains `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open / unmerged; no merge or production synchronization authorization is implied. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.


## Batch 3 — Service teardown / Path resource publication lifecycle gate (final deterministic barrier, 2026-12-11)

- Final tested candidate code: `16ad6e3a3c79b59c391736a46ed7d6660a474fd1`; progress-doc follow-up: `3b02d36b5625d1c76ffac8a269e08b881df7d6ee`.
- Added `TrackingServiceLifecycleTest.destroyWaitsForInFlightPathPublicationAndRejectsLatePathWork`. It holds the actual Service `LanDispatchGate.withPathWrite()` transaction, runs Robolectric `ServiceController.destroy()` on the test/main thread, observes the real Service `ReentrantReadWriteLock.hasQueuedThread(destroyThread)` state, and only then releases the Path Write barrier. It verifies teardown waited, service-destroyed state was published, the gate closed, and later Path writes / Dispatch were rejected. No sleep or timer-based release is used.
- Test-only scope; no production runtime code, protocol, schema, dependencies, workflow or production branch changes.
- CI: #3133/#3134 were corrected test-harness defects (void API asserted as boolean; Robolectric destroy must run on main thread). #3135 Attempt 1/2 exposed different unrelated pre-existing lifecycle/diagnostic test failures; Attempt 3 passed 8/8 for the first main-thread version. The barrier was then strengthened to observe the queued Service writer. Final Run #3136 / `48737288101` completed **8/8 Jobs success**. Android `testDebugUnitTest`, Debug APK (`BUILD SUCCESSFUL in 1m 43s`), Slim Release APK (`BUILD SUCCESSFUL in 18s`), Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed.
- Artifact `16496593745`, 842,095 bytes, ZIP SHA-256 `e67090ed156433266ceeb5aae8da53ce0ff40de0d22899064ffec0b6b9fd4be1`.
- Evidence is application-level Service/Dispatch Gate lifecycle coverage, not Android OS/OEM callback or real-device socket routing proof. Production HEAD remains `3f48995e857212dd42b94063f9e2e398511f8161`; PR #9 remains Open/unmerged; Stage 0 is IN_PROGRESS / NOT PASSED; field acceptance remains paused.


## Transfer resource rollback and independent Owner lifecycle gate — Batch 4 (2026-12-11)

- Final tested candidate code HEAD: `5fcb83c2f1bfcd8787eed88bf335a5c9c3ba8cf7`. Scope is test-only; no production runtime code, protocol, schema, dependencies, workflow or production branch changes.
- Added deterministic lifecycle tests for the three Transfer resource families:
  - `LanTransferPairingControlHostTest.failedPairingHostBindRollsBackSocketAndAllowsRetryWithSameOwner`: occupy a TCP port, force the production control-host bind to fail, assert no running server/bound port/address is published and the path Owner remains active, release the occupied port, then retry the same Host instance successfully and verify close revokes its Owner.
  - `LanTransferPairingControlHostTest.closingOnePathOwnedPairingHostCannotRevokeAnotherOwnerOnSameGeneration`: two independently owned control hosts share one PathVersion but bind distinct ports; closing one revokes only its own Owner and leaves the sibling host running.
  - `LanTransferTcpListenerTest.closingOneTcpListenerCannotRevokeAnotherOwnerOnSamePathGeneration`: two production TCP Listener instances share one PathVersion with independent Owner tokens; closing one cannot revoke/stop the sibling listener.
  - `LanTransferDiscoveryTest.closingOneUnstartedDiscoveryCannotRevokeAnotherOwnerOnSameGeneration`: closing one Discovery instance revokes only its Owner; a sibling instance can still update its own path snapshot.
- CI caught an environment assumption in the first TCP test draft: the runner's first non-loopback interface address was IPv6, but the test cast it to IPv4. Runs #3138 / `48738139245` and #3139 / `48738143944` both failed only this new test with `ClassCastException` at `LanTransferTcpListenerTest.java:113`; the helper was corrected to select only `Inet4Address`. These runs are not counted as passing.
- Run #3137 / `48738133795` (Pairing Host-only intermediate) completed 8/8 Jobs success. Final cumulative Run #3140 / [48738501212](https://github.com/shua00/rebackmyphone3/actions/runs/48738501212) completed **8/8 Jobs success** after the IPv4 test fix: Android `testDebugUnitTest` passed; Debug `assembleDebug` (`BUILD SUCCESSFUL in 1m 47s`); Slim Release `assembleRelease` (`BUILD SUCCESSFUL in 18s`); Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed.
- Final Artifact `16498575274`, `app-diagnostic-and-slim-apks`, 842,272 bytes; Artifact ZIP digest `sha256:3f92620e7d7591b660fe5e1f83e0c09b4c82393a37a93854672f59920fa06efd` (ZIP digest, not individual APK SHA-256).
- Evidence boundary: this batch validates component-level TCP bind rollback/retry and independent Owner lifetimes using real local TCP sockets plus Discovery Owner/snapshot state. It does not yet prove Service-level map handoff under simultaneous Chat/Transfer/Discovery events, Android OS/OEM callback delivery, kernel `Network.bindSocket` routing, ZTE STA/AP/VPN packet reachability, or real-device resource leak/power behavior.
- Production `feature/lan-p2p-v2-only` remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open / unmerged, base `test/primary-snapshot-base-20261210`, head `5fcb83c2f1bfcd8787eed88bf335a5c9c3ba8cf7`, mergeable=true. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.


## Service resource-map handoff and teardown gate — Batch 5 (2026-12-11)

- Tested candidate code commit: `1715011524b2f8e6bdf0a9f485e49312893be96c`; test-only change in `TrackingServiceLifecycleTest.serviceTransferMapsRetainReplacementOwnersAndTeardownAllPathResources`. No production runtime code, protocol, schema, dependencies, workflow or production branch changes.
- The test creates a real TrackingService and its production Path Lifecycle, then removes/re-adds the same logical Path Identity to obtain an old and replacement Path Generation. It creates production TCP Listener, Pairing Control Host and Discovery instances with separate Owners for the replacement generation and inserts them into the Service's actual resource maps.
- It invokes the production `cleanupRetiredLanPathResources(oldVersion)` with the delayed old generation and asserts all three replacement map entries and Owners survive. It then invokes the production Service-wide Owner revocation and `closeLanTransferResources()`, asserting all three Owners are revoked, all three maps are empty, and the TCP/Pairing resources are closed.
- Run #3141 / [48739525097](https://github.com/shua00/rebackmyphone3/actions/runs/48739525097) completed **8/8 Jobs success**. Android `testDebugUnitTest`, Debug `assembleDebug` (`BUILD SUCCESSFUL in 1m 44s`), Slim Release `assembleRelease` (`BUILD SUCCESSFUL in 17s`), Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed.
- Artifact `16498970163`, `app-diagnostic-and-slim-apks`, 842,249 bytes; Artifact ZIP digest `sha256:a651ff433a4516c85d0271d2d379eab075afbefde2827341afaf5b6d67e2785f` (ZIP digest, not individual APK SHA-256).
- Evidence boundary: this is a Service-level Transfer resource-map stale-generation and teardown test, using real production resource objects but not proving simultaneous OS callback races or kernel routing. Chat primary Listener bind-failure rollback, lease replacement and delayed-finally protections remain covered by their existing dedicated TrackingService lifecycle tests; this new test does not claim to insert Chat into the Transfer maps or prove one cross-family atomic transaction. Android OS/OEM callback delivery, ZTE STA/AP/VPN packet reachability, real-device resource leak/power behavior and Stage 0 remain unverified.
- Production `feature/lan-p2p-v2-only` remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open / unmerged, base `test/primary-snapshot-base-20261210`, candidate code head `1715011524b2f8e6bdf0a9f485e49312893be96c`, mergeable=true. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.


## Chat Lease publication rollback + Batch 5 cumulative verification (2026-12-11)

- Added `TrackingServiceLifecycleTest.primarySocketClosesAndOwnerRevokesWhenLeasePublicationFailsAfterBind`. The test forces the production `LanChatListenerRuntime` Lease ID allocator to its exhaustion boundary, but first holds the actual primary socket-construction seam so it can capture the exact installed receive-loop instance and Owner before the worker continues. The production worker then successfully binds the socket, fails at Lease publication, and must run its real cleanup path.
- Assertions: the bound socket is physically closed; the exact Chat Owner is revoked; no Runtime Lease or receive-loop reservation remains; no failed socket is published through `rescueSocketRef`; and the Service running flag is cleared. This complements the existing bind-failure/retry test: socket construction/bind success followed by Lease publication failure is now a distinct deterministic case.
- Test-harness iterations: Run #3142 / `48740162257` first exposed a lookup assumption (diagnostic fingerprint did not equal the primary Listener's composite fingerprint). Run #3143 / `48740626199` then exposed a race: the failing worker could remove its reservation before the test thread inspected it. The test now blocks socket construction after reservation installation, captures the exact Owner, and only then releases the worker to bind and fail publication. These two failing runs are not counted as passing.
- Final cumulative Run #3144 / [48740975456](https://github.com/shua00/rebackmyphone3/actions/runs/48740975456) completed **8/8 Jobs success**. Android `testDebugUnitTest`, Debug `assembleDebug` (`BUILD SUCCESSFUL in 1m 48s`), Slim Release `assembleRelease` (`BUILD SUCCESSFUL in 18s`), Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed.
- Final tested candidate code HEAD: `38b56624864d14308dd830c163d39476b8b622b8`. Artifact `16498448299`, `app-diagnostic-and-slim-apks`, 842,261 bytes; Artifact ZIP digest `sha256:42b69819fe270458947fd46907b3b1be56fed68f0eb78caffd6fa4fad1b840a2` (ZIP digest, not individual APK SHA-256).
- Batch 5 evidence now consists of (a) Chat primary socket bind-success / Lease-publication-failure rollback and the prior Chat bind-failure, delayed-finally and Lease replacement tests; and (b) Service-level Transfer TCP/Pairing/Discovery map stale-generation protection and whole-Service Owner revocation/map teardown. This is not a single atomic cross-family Chat/Transfer transaction under simultaneous framework callbacks. Android OS/OEM callback delivery, kernel `Network.bindSocket` routing, ZTE STA/AP/VPN packet reachability, real-device resource leak/power behavior and Stage 0 remain unverified.
- Production `feature/lan-p2p-v2-only` remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open / unmerged, base `test/primary-snapshot-base-20261210`, final tested code head `38b56624864d14308dd830c163d39476b8b622b8`, mergeable=true. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.


## Cross-family stale cleanup / Service teardown race gate — Batch 6 (2026-12-11)

- Tested candidate code commit: `a358a7d203fba401a526c815edc904de86fa65c7`; test-only addition `TrackingServiceLifecycleTest.concurrentRetiredPathCleanupAndServiceDestroyRevokeAllResourceFamilies`. No production runtime code, protocol, schema, dependencies, workflow or production branch changes.
- The test creates a real TrackingService and Path Lifecycle, retires/re-adds one logical Path Identity to create old/current Path Generations, then installs a real Chat Listener Runtime Lease + receive-loop Instance and real TCP Listener, Pairing Control Host and Discovery objects, each with a separate current-generation Owner.
- It holds the actual Service Transfer map monitor, starts old-generation cleanup and proves that worker is blocked at that monitor. Service destruction is then driven while the map monitor remains held; a helper observes the destroy thread blocked at the teardown map boundary and releases the monitor. This deterministically races old-generation cleanup against Service-wide revocation and map teardown without using sleep to infer ordering.
- Assertions after both operations finish: all four Owners are revoked; Chat Runtime Lease and Instance are removed; Chat UDP socket is closed; TCP/Pairing/Discovery maps are empty; TCP and Pairing resources are closed; `serviceDestroyed` and the closed Service Dispatch Gate reject subsequent publication.
- CI Run #3147 / [48743023875](https://github.com/shua00/rebackmyphone3/actions/runs/48743023875) completed **8/8 Jobs success**. Android `testDebugUnitTest`, Debug `assembleDebug` (`BUILD SUCCESSFUL in 1m 41s`), Slim Release `assembleRelease` (`BUILD SUCCESSFUL in 18s`), Python, Windows Socket Binding, Linux/Windows three-node simulator and Linux/Windows Rescue2 all passed.
- Artifact `16500410268`, `app-diagnostic-and-slim-apks`, 842,261 bytes; Artifact ZIP digest `sha256:51c26f0edd455e00c9a9d353c7e15e93d80a0ba7f44dfb085a774edfaf23fd03` (ZIP digest, not individual APK SHA-256).
- Earlier Run #3145 and #3146 failures were test compilation issues (unqualified `AtomicReference` construction); fixed in the final tested commit. They are not counted as passes. Final Run #3147 is the complete green validation.
- Evidence boundary: this is a deterministic Robolectric/service-level monitor race using production resource objects and real local UDP socket binding. It does not prove Android OS/OEM callback interleavings, kernel `Network.bindSocket` routing, ZTE STA/AP/VPN packet reachability, field recovery latency or idle power. Stage 0 remains IN_PROGRESS / NOT PASSED; real-device acceptance remains paused.
- Production `feature/lan-p2p-v2-only` remains unchanged at `3f48995e857212dd42b94063f9e2e398511f8161`. PR #9 remains Open / unmerged, base `test/primary-snapshot-base-20261210`, tested code SHA `a358a7d203fba401a526c815edc904de86fa65c7`, merge base unchanged. No merge authorization is implied.


## 2026-12-11 — LAN P2P v2 最终验收矩阵

- 新增 `docs/LAN_P2P_V2_FINAL_ACCEPTANCE_MATRIX.md` 作为六批应用层生命周期/并发验证的统一验收矩阵，记录每类测试的证据等级、尚未证明的系统/设备边界及 Stage 0 进入门禁。
- 第六批最终 Run #3147 / 48743023875 为 8/8 Jobs success；这不代表 Stage 0 或真机验收通过。
- 生产分支保持冻结（HEAD `3f48995e857212dd42b94063f9e2e398511f8161`）；PR #9 仍 Open / unmerged；Stage 0 IN_PROGRESS / NOT PASSED；未经明确授权不得合并或启动真机验收。
- 下一优先事项为 Python `chat.py` / `rescue2.py` / `server2.py` 真实 Listener Harness 门禁，范围按验收矩阵第 4 节执行。


## 2026-12-11 — Stage 0 Python Listener dispatcher readiness gate

- 隔离候选 PR #9 新增 `BoundedPacketDispatcher.start()/is_ready` readiness barrier；`chat.py`、`rescue2.py`、`server2.py` 均在发布 UDP socket/ready 状态前等待三条 dispatch lane 就绪。对应测试覆盖 worker ready/close 和三个 Listener 的发布顺序。
- Commits：`e6c0d286a492f2925ea53d84a0803a48cd47fdcb`、`4f20611957b4f5b35f590586c3c0831c31b76306`、`ffb0df20dd54c1844ddf1a9ffc1ba7f0311aa75f`、`396e842a13e09c201708e9e6e37d107176487a43`、`19afef966b59e2ed112e5cf240ba3e6704c1bdce`。
- Run #3152 / `48746577556`：8/8 Jobs completed；7 success，Android build skipped by path gate；Python 633 tests passed / 1 skipped；Windows Socket Binding、Linux/Windows three-node simulator、Linux/Windows Rescue2 diagnostic simulator passed。
- 该结果只关闭进程内 Listener→dispatcher readiness 发布窗口，不代表 Stage 0 完成。Stop Event/SIGTERM、健康/就绪统一验收、目标机 `/root/server2.py` 实际版本及真实部署 Listener 验收仍未完成；Stage 0 `IN_PROGRESS / NOT PASSED`。
- 生产 `feature/lan-p2p-v2-only` 保持冻结；PR #9 未合并；不据此恢复 Android 真机验收或部署。


## 2026-12-11 — Stage 0 Python Listener Stop Event / SIGTERM gate

- `chat.py`、`rescue2.py`、`server2.py` 新增 `_V2_STOP_EVENT`、可退出 UDP receive loop、500ms socket timeout、SIGTERM/SIGINT handler、`atexit` dispatcher cleanup；KeyboardInterrupt 路径也触发停止并关闭分发器。
- Run #3156 / `48747144372` 暴露两条旧 source-contract 测试仍要求 `while True`；已将断言更新为 Stop Event 循环。最终 Run #3157 / `48747286272`：8/8 Jobs completed，7 success，Android build skipped by path gate；Python 634 passed / 1 skipped，其余 Windows Socket Binding、Linux/Windows simulator 和 Rescue2 jobs 均 success。
- Tested fix commit `8623356a2ec4e753e820d27ad5c4152dd8516ea2`；运行时代码 commits：`8f2873f5ac475fcb3bb10cb93a8574af7b614814`、`d5119ac2bc06f3cfd5629307a73e2874542679b2`、`b08f745c802a8c3d3e8a8c9382a77b81e80bf79e`。
- 这仍是代码级/CI 契约证据；真实子进程 SIGTERM、HTTP/maintenance worker 全量退出、统一 health/readiness 和目标机部署版本尚未验收。Stage 0 `IN_PROGRESS / NOT PASSED`；生产分支冻结，PR #9 不合并，不启动真机验收。


## 2026-12-11 — Stage 0 Listener Harness: health/readiness + real Peer handshake

- 三个 Python 服务已提供可区分 liveness/readiness：chat `/health` + `/ready`；rescue2 Receiver `/health` + `/ready`；server2 8080 `/health` liveness、`/ready` readiness，独立 8081 `/health` readiness 并检查 dispatcher。
- POSIX subprocess Harness 启动三个真实 UDP Listener，等待 Ready，完成认证 `peer.hello`、服务端 `peer.ack`、reverse nonce challenge、客户端 nonce-bound ACK，验证 Peer endpoint 变为 active；SIGTERM 后要求进程 exit 143，并验证 UDP port 可重新绑定。
- Run #3163 / `48748210912`：8/8 Jobs completed；7 success，Android build skipped by path gate；Python 636 passed / 1 skipped；Linux/Windows simulator、Rescue2 simulator、Windows Socket Binding 全部 success。
- 当前生产仓库 `server2.py` 的 `BUILD_VERSION` 是 `20261122-1200-r3`，顶部变更记录最新可见 `v2.5.13-r1`；不能沿用此前“仓库 r4”说法。目标机 `/root/server2.py`、systemd ExecStart 与运行 PID 实际文件尚未核验，需现场 SHA-256/版本常量证据。
- Stage 0 代码级 Listener Harness 子门禁已通过；Stage 0 总状态仍 `IN_PROGRESS / NOT PASSED`，等待目标机部署版本/服务入口一致性核验。生产分支冻结；PR #9 不合并；不部署、不恢复真机验收。


## 2026-12-11 — Stage 0 Armbian target version gate blocked

User-provided read-only output: `devicefinder.service` executes `/usr/bin/python3 -u /root/server2.py`; running file SHA-256 `fd47ee962ceaab1749b1727d645f5dcefb496c6d3943987bc0703b65e98537f5`, build `20261121-0930`, `v2.5.13-r1`. Repository production and isolated candidate server2.py identify build `20261122-1200-r3`; candidate contains the Stage 0 dispatcher readiness and shutdown changes. Target is therefore stale and not running the tested candidate. Stage 0 remains NOT PASSED / BLOCKED pending explicitly approved deployment and revalidation. No host operation or production branch change was made. PR #9 remains Open/unmerged.


## 2026-12-11 — Windows 原生 server2.py 生命周期门禁已加入候选 CI

- 用户批准先在 Windows 运行候选最新版 `server2.py` 并带齐运行模块，再考虑 Armbian 最小部署包。本批仅修改隔离候选，不改生产分支，不操作 Armbian。
- `server2.py` 为 Windows `SIGBREAK`（由 `CTRL_BREAK_EVENT` 触发）注册进程停止处理器；新增 Windows 原生 subprocess 集成测试，临时目录包含入口 `server2.py` 与项目模块 `lan_p2p_core.py`、`lan_p2p_network_paths.py`。
- 验收覆盖：独立健康端口 Ready、DB/UDP/dispatcher ready、认证 UDP peer.hello/peer.ack、反向 nonce challenge、nonce-bound ACK、SQLite Endpoint active、CTRL_BREAK_EVENT 退出、UDP 8887 端口释放。
- 新增 `validate-windows-server2-lifecycle` Job，并列入 APK/build 汇总 Job 的 needs；Linux 全量 Python、Windows Socket Binding、Linux/Windows simulator jobs 保留。
- Commits：`815f5a787b217bae61da838b66649d7aa8756082`（SIGBREAK）、`75b62d7ed6258675ce77174296f6d57e63032a62`（集成测试）、`b2183e731f893871cbc432c0f7a3e384cd99f71e`（workflow）。CI 结果尚未最终确认，不能提前记为 PASS。
- 生产 `feature/lan-p2p-v2-only` 仍冻结；PR #9 仍 Open/unmerged；Armbian `/root/server2.py` 仍为 `v2.5.13-r1`，目标机部署版本门禁 BLOCKED。Windows 通过也只代表 Windows 运行门禁，不代表 Linux/Armbian 已部署验收或 Stage 0 总门禁通过。


## 2026-12-11 — Windows server2.py lifecycle gate final result (Run #3169)

- Run #3166 发现 Windows 默认 `cp1252` 日志编码问题；候选 server2 增加 Windows UTF-8 stdout/stderr 安全配置。Run #3167 发现主 HTTP `accept()` 无限阻塞导致 CTRL_BREAK 延迟；改为 500ms accept timeout + Stop Event。Run #3168 发现测试端 SQLite 连接未显式关闭造成 Windows 临时目录文件锁；测试补显式 close。三个失败均作为已诊断失败记录，不算通过。
- 最终 Run #3169 / [48767700192](https://github.com/shua00/rebackmyphone3/actions/runs/48767700192)，HEAD `8da0abbd222af6eef8ff47862860014e19cc382a`：8 个验证 Job 全部 success；Android build 按路径门禁 skipped；Python 全量 637 tests OK（2 skipped）。Windows 原生 server2 生命周期、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 模拟器全部 success。
- Windows 实测闭环：干净临时目录启动候选 `server2.py` 和两个本地模块；Ready；真实 UDP peer HELLO/ACK、reverse nonce challenge、nonce-bound ACK；SQLite Peer active；CTRL_BREAK_EVENT 优雅退出；UDP 8887 端口重新绑定成功。当前已证明 Windows 运行，不代表 Armbian 部署或 Linux systemd/SIGTERM 目标机门禁。
- Armbian 仍运行旧 `v2.5.13-r1`，仓库候选 `20261122-1200-r3`，目标机版本门禁仍 BLOCKED；Stage 0 总状态 `IN_PROGRESS / NOT PASSED`。生产分支冻结；PR #9 Open/unmerged；未授权部署或合并；真机验收暂停。


## 2026-12-11 — Armbian 最小部署包仅构建候选，不执行部署

- 用户同意先整理最小部署包并审查，不直接部署。候选分支新增打包脚本、README、包内容/hash/可复现性测试；包仅含 `server2.py`、`lan_p2p_core.py`、`lan_p2p_network_paths.py`、`requirements-lan-p2p.txt` 和审计元数据，不含任何数据库、上传文件、密钥、日志或 systemd unit。
- 依赖要求 Python >=3.10；`psutil` 由现有 requirements 文件安装，代码对其缺失仍 fail-closed。重要路径边界：`chat_dedup.sqlite3` 位于入口脚本目录；`track_history.db`、`uploads/` 使用进程 WorkingDirectory 相对路径，目标机部署前必须读取现有 unit 确认真实位置。
- 包含 manifest（build version、载荷大小及 SHA256）、SHA256SUMS、ZIP 外部 SHA256、固定时间戳可复现构建；README 规定 SQLite 一致性备份、候选隔离、维护窗口切换与回滚。当前端口尚无候选隔离机制，禁止在 Armbian 正式实例旁并行启动候选进程。
- 新增 `package-server2-armbian` CI Job，等待全部相关验证后生成并上传 `server2-armbian-minimal-candidate` Artifact。Run #3171 / 48769583836 仍在执行，尚未记录 PASS。
- 不部署、不覆盖 `/root/server2.py`、不改 systemd unit、不停/重启服务。Armbian 仍运行 `v2.5.13-r1`；Stage 0 目标机版本门禁 BLOCKED；生产分支冻结；PR #9 Open/unmerged；真机验收暂停。任何实际部署、端口隔离配置或 systemd 变更都需单独审查和明确授权。


## 2026-12-11 — r4 Armbian 最小包最终构建通过；尚未部署

- Run #3171 首次打包 Job 通过，但 Android 单测暴露 Service teardown 后主 Chat Listener Instance 未从 Runtime 移除；候选 `TrackingService.closeLanChatIngressSocket()` 增加按身份 compare-and-remove。Run #3172 初次修复的 Java 局部变量作用域编译失败，已修正；Run #3173 全部验证与 Android Debug/Release 构建通过。
- 为避免包名仍使用历史 r3，`server2.py` 当前候选版本提升为 `20261211-1915-r4`。Run #3175 / [48771332841](https://github.com/shua00/rebackmyphone3/actions/runs/48771332841)，HEAD `0112a596e51015d0e66019339dcc2a9e25ec7587`：全部验证 Jobs success，打包 Job success，Android build 按路径门禁 skipped；Python 639 tests OK（2 skipped）。Android 完整构建/单测已在 Run #3173 成功。
- Artifact：`server2-armbian-minimal-candidate`，ID `16516812169`，大小 `113497` bytes；下载：[r4 最小部署包](https://github.com/shua00/rebackmyphone3/actions/runs/48771332841/artifacts/16516812169)。包文件 `server2-20261211-1915-r4-armbian-minimal.zip` SHA-256 `8637daadeeeba58cb1cdda2e8b8c06806a858057ddbf79d62d2b8ab9cda733fa`。包内四个运行载荷：server2.py、lan_p2p_core.py、lan_p2p_network_paths.py、requirements-lan-p2p.txt；另含 README、manifest 和 SHA256SUMS。数据库、uploads、日志、密钥、systemd unit 不打包。
- 当前只完成候选包生成与审计，不代表部署授权。Armbian 仍运行旧 `v2.5.13-r1`；不覆盖文件、不停止/重启服务、不改 unit。需先核对 WorkingDirectory/服务用户/环境变量和数据库位置；默认端口冲突未隔离，禁止并行启动候选服务。Stage 0 目标机门禁仍 BLOCKED；生产分支冻结；PR #9 Open/unmerged；真机验收暂停。

## 2026-12-11 — Armbian 候选端口与数据隔离审计

- 目标机只读证据：devicefinder.service 使用 root、WorkingDirectory=/root、ExecStart=/usr/bin/python3 -u /root/server2.py；Python 3.12.3；生产 TCP 8080/8081、UDP 8888 正在监听；/root/track_history.db 约 27MB，/root/uploads/logs 与 media 存在；chat_dedup.sqlite3 未找到；psutil 缺失。
- 候选 r4 UDP 默认端口 8887 与生产 8888 不冲突，但 HTTP 8080 和 health 8081 冲突。候选代码新增 DF_HTTP_PORT / DF_HEALTH_PORT / DF_UDP_LISTEN_PORT 配置，默认值不变；候选代码目录与 WorkingDirectory 必须分别隔离，避免 chat_dedup.sqlite3、track_history.db、uploads 与生产数据混用。
- 允许范围：候选分支代码、文档、自动化测试和 CI。禁止范围：生产分支、Armbian 安装/依赖/文件/数据库、systemd unit、服务启停、正式端口和数据迁移。Stage 0 目标机门禁继续 BLOCKED，直到用户另行授权并完成隔离验证及部署前备份审查。

## 2026-12-11 — Armbian 候选启动前预检门禁

- 候选包新增 `armbian_candidate_preflight.py`：只读检查候选 code/data 目录隔离、/root 生产目录保护、运行载荷完整性、Python >=3.10、候选 venv 中 psutil 可用及 TCP/UDP 端口可绑定。只短暂 bind/release 测试端口；不创建文件/目录/数据库、不安装依赖、不启动服务。
- 包内 README 明确候选专用 venv、独立 code/data 路径、预检命令和下一步启动授权边界。预检通过不代表服务启动成功，也不代表 Stage 0 通过。
- 目标机实际创建目录、建立 venv、安装依赖或启动候选服务均不属于本批授权范围；在用户明确授权前，禁止执行。生产服务、数据库、uploads、systemd 和生产分支保持冻结。

## 2026-12-11 — Armbian 候选只读预检最终 CI 证据

- Run #3200 / [48777216825](https://github.com/shua00/rebackmyphone3/actions/runs/48777216825) 最终所有 10 Jobs success；Python 646 tests OK（2 skipped）；Armbian 预检 7 tests、包内容/可复现性 2 tests、Windows server2 lifecycle、Socket Binding、Linux/Windows 模拟器、Android build/单测/Debug/Release APK 全部通过。
- 候选 ZIP SHA-256：`064252231911b7a86e05b4efe168eb4cb66d94b286ffcbfd5603b5a312a81865`；Artifact ID `16519832053`，大小 116638 bytes，包含只读预检工具及内部 SHA256SUMS。Artifact 外层 digest 为 `9ab8ed7c6b13ac6926aedbde8580ecafd1c9dc4d6fc44167063bf2d88768949c`。
- 预检通过只证明隔离路径、依赖和端口门禁逻辑有效；未在 Armbian 创建目录/venv、安装依赖、运行预检或启动候选服务。实际目标机操作必须由用户另行明确授权。生产分支、正式服务、数据库、uploads 和 systemd 保持不变；Stage 0 仍 BLOCKED / NOT PASSED。


## 2026-12-12 — Recovery worker event wake / persisted retry deadline race

- Run #3406 / `48961143041` exposed a real Rescue2 process-restart recovery failure: a long Outbox message remained `sent` rather than reaching `acked`. The same run also exposed stale source-contract assertions and a worker lifecycle test harness missing `_V2_STOP_EVENT`.
- Root-cause code review found that Rescue2 and server2 entered a nested wait while a persisted retry deadline existed. If a new ACK, fragment ACK, or peer-challenge event woke that wait, the worker cleared the event but continued waiting against the old deadline. Thus newly available work could be delayed by a stale timer instead of triggering immediate reconciliation. This violates the event-driven contract even though the event itself was not lost from the durable ledger.
- Candidate fixes: Rescue2 commit `b8238a016fc915dcb4084bbd093584904be3a3d6`; server2 commit `60e7b2ddb3cff9eb0be7b9dabf068faf234d5c51`. A wake caused by new work now invalidates the old local deadline and proceeds directly to a fresh durable scan. The persisted retry deadline remains the fallback when no new event arrives; idle still waits indefinitely.
- Test-contract update commit `35df044b6146451d152470b7491136436a29d911`: assertions now verify the shared `scan_recovery_peer_snapshot()` / deadline contract instead of requiring inline legacy queries; the extracted worker test namespace supplies the real Stop Event dependency.
- The production-process restart integration test remains the decisive gate: it must prove fragment ACKs advance the remaining windows and the durable target reaches ACKed after process restart. Do not mark this batch PASS until the new CI completes successfully.
- Scope remains candidate-only. Production branch/runtime, protocol, schema, dependencies, and deployment remain unchanged. Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`; Android is not validated by this Python recovery batch.


- Follow-up review caught a second-order control-flow defect in the first wake fix: after consuming an event, setting the local deadline to `None` and falling through to `Event.wait(None)` would re-enter an indefinite wait. The final candidate correction explicitly skips the second wait when the deadline wait was interrupted by new work.
- Final worker control-flow commits: Rescue2 `4c2b623695ec3a2c199ff7445cf1246ba1a33c6c`; server2 `c89cf7d2bdc6f0b81c9136dff5ca9275951b1b65`. These supersede the earlier first-pass wake commits recorded above. CI for the final candidate HEAD is pending; only that run can close this batch.


- Run #3411 / `48962522485` verified the production-process restart scenario and the persisted Outbox end-to-end recovery test, but the full Python job still failed on test-harness scope: the server2 worker AST harness omitted `_V2_STOP_EVENT`; source-contract tests incorrectly applied the migrated shared-scan contract to legacy `chat.py`; the real-worker barrier test consequently never reached its first scan. These are test harness/contract issues, not evidence that the process-restart recovery fix failed.
- Corrective test commit `03325beb31a3a62a70ef1d24db1a10f3ca702d92`: inject Stop Event into server2 worker harnesses and scope the shared event-driven scan assertions to the two migrated workers (Rescue2/server2), while explicitly retaining chat.py's current legacy contract. This does not claim chat.py has been migrated; its 1-second worker remains a separately tracked resource-governance gap.
- Next gate is the full CI for the updated candidate HEAD. The batch is not PASS until that run completes green.

## 2026-12-12 — Recovery worker event/deadline batch final CI result (Run #48963684165)

- Final tested candidate HEAD: `d78bb863dcadc0518824026dd471e6a7a3c0d6a3`; [Run #48963684165](https://github.com/shua00/rebackmyphone3/actions/runs/48963684165) completed with overall conclusion `success`. All 8 validation jobs passed: Python full suite, Windows Socket Binding, server2 Windows lifecycle, Rescue2 diagnostic reference model on Windows/Ubuntu, and three-node simulator on Windows/Ubuntu; Android build was skipped by the existing path gate.
- Python full suite: 697 tests, `OK (skipped=2)`.
- The first final-gate attempt (#3412) correctly exposed that the shared source-contract test still required Rescue2's pre-migration 1-second polling. Follow-up Run #48963484474 exposed a second stale assertion that expected Rescue2 to call `list_due_outgoing_peers()` inline. The test contract is now aligned with the implementation boundary: Rescue2/server2 use `scan_recovery_peer_snapshot()` and the shared due/known loaders; `chat.py` remains explicitly on its legacy worker contract and is not claimed as migrated.
- The production-process restart and durable Outbox recovery integration tests had already passed in Run #3411; this final run confirms the complete Python suite and cross-platform validation after correcting the stale source contracts.
- Scope is still candidate-only. No production runtime, production branch, protocol, schema, dependencies, deployment, or Android source was changed in this batch. No Android build or physical-device test is claimed by this run.
- `chat.py`'s 1-second wake remains a separately tracked resource-governance gap. Do not expand this completed batch to include it without its own code review and regression scope. Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`; this CI result is not Stage 0 exit evidence and does not authorize production merge/deployment.

## 2026-12-12 — chat.py recovery worker event-driven migration completed (Run #48965755987)

- Closed the previously tracked `chat.py` 1-second idle wake gap. Its recovery worker now uses the same shared `scan_recovery_peer_snapshot()` and persisted `next_outgoing_retry_due_at_ms()` model as Rescue2/server2. With no queued work and no durable retry deadline, it waits indefinitely; it no longer wakes every second to poll SQLite.
- ACK, fragment ACK, peer-challenge, and listener-publication events wake reconciliation. A new event interrupts a pending local deadline and triggers a fresh snapshot; absent new work, retry timing remains bounded by the persisted Outbox deadline. Scan/storage failures use classified bounded backoff; fragment and peer batches retain deferred work on handler failure.
- Startup explicitly wakes one initial recovery scan so durable work left by a previous process is not stranded. UDP listener publication wakes a worker waiting for a listener; SIGTERM/SIGINT and KeyboardInterrupt set both Stop Event and recovery wake Event so an indefinitely idle worker can exit promptly. Supervisor restart delay is stop-aware.
- Scope/independence preserved: `CHAT_DB`, `receiver_scope="chat.py"`, chat.py's UDP port, identity, peer validation, and standalone/proxy mode boundaries are unchanged. No shared runtime object, database, listener, or process dependency was introduced between chat.py, server2, and Rescue2. No protocol/schema/dependency change.
- Candidate implementation commit: `9490800e061132ac6279e50082c0d8adf574ba0e`; source-contract and lifecycle tests were updated in follow-up commits, final tested HEAD `658f8cd0882c15e4dc68cdb56494275f5f32f830`.
- Earlier candidate CI attempts #48965367139 and #48965513404 failed only on stale test harness expectations (supervisor contract and fake Stop Event interface); these were corrected without relaxing runtime behavior. Final [Run #48965755987](https://github.com/shua00/rebackmyphone3/actions/runs/48965755987) completed successfully: all 8 validation jobs passed, plus the Armbian package validation job; Android build was skipped by the existing path gate. Python full suite: 698 tests, `OK (skipped=2)`.
- Candidate-only scope. Production branch `feature/lan-p2p-v2-only` remains at `a16a473c39485874e2ed3d4dc9026cf82307ea64`; no production runtime change, merge, deployment, or Android source/build/device validation was performed. Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`. CI green is not Stage 0 exit evidence.

## 2026-12-12 — Cross-service first-discovery chat ACK admission aligned (Run #48969869037)

- Source audit found a concrete protocol-semantic mismatch: server2 admitted a correctly authenticated `chat.ack` from an otherwise unknown peer only while that message's first-discovery window was pending; chat.py and Rescue2 required an already active Peer route or a previously recorded unicast send endpoint. Therefore, a new device that received a groupcast and returned a valid stored ACK could be rejected by chat.py/Rescue2, while the same ACK was admitted by server2. This prevented the first groupcast from populating that message's recipient ledger consistently and weakened delivery confirmation/recovery for newly discovered peers.
- Aligned all three Python service handlers: `chat.ack` is admitted only when the packet's service identity matches, target is the local service, status is `stored`, source UDP port is one of the configured supported LAN chat ports, and at least one of (active verified route, exact previously-sent endpoint for this message, this message's first-discovery window) is valid. The shared `acknowledge_outgoing_message()` remains the final transactional gate: an unknown peer is inserted only while the durable first-discovery deadline is actually open; a queued-but-not-yet-dispatched or expired message cannot gain recipients.
- No route is promoted merely because of a groupcast ACK. Active route verification remains nonce/endpoint bound; an unknown discovery ACK records only this message's recipient delivery evidence. Ordinary HELLO/Peer Challenge cannot add recipients to an existing message. Fixed recipient snapshots remain immutable after the discovery window closes.
- Updated source-contract coverage and added an AST-isolated handler test across chat.py, Rescue2, and server2: a new peer's ACK is admitted during an open discovery window, but a disallowed source port or closed discovery window is rejected. This supplements the existing transactional Outbox tests for multi-peer first-discovery ACK collection and deadline closure.
- Candidate code/test commit: `5745450d71294fc8e3b719c509b38a6d56f2c0d5`. Final [Run #48969869037](https://github.com/shua00/rebackmyphone3/actions/runs/48969869037) completed successfully: Python full suite 699 tests, `OK (skipped=2)`; Windows Socket Binding, server2 Windows lifecycle, Rescue2 Windows/Ubuntu, three-node simulator Windows/Ubuntu, and Armbian package validation all passed. Android build was skipped by the existing path gate because no Android source changed.
- Candidate-only. No Android runtime, wire format, database schema, dependency, production branch, merge, or deployment was changed. Production branch remains frozen at its separately verified head. This fixes the ACK admission mismatch, not the previously observed radio/broadcast delivery failure: a successful ACK ledger does not prove that every first-discovery broadcast reached every device. Physical ZTE/Note8/R4X validation and per-interface packet-receipt evidence remain necessary.
- Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`. CI green is not Stage 0 exit evidence.

## 2026-12-12 — 首次投递广播/接收链路源码核查（未确认漏收根因）

本轮在候选分支对 `server2.py`、`rescue2.py`、`chat.py`、`lan_p2p_core.py` 和 Android `TrackingService` / `LanSocketBinding` / `LanChatPathDatagramSender` 做了交叉核查。结论是源码中存在多接口广播设计，不能把 R4X 首轮未收消息直接归因为“只向主网卡发送”。

### 已核实的代码事实

- Python 公共接口枚举模块 `lan_p2p_network_paths.py` 获取活动 IPv4 接口快照，过滤 loopback、link-local 和 point-to-point；`directed_broadcast_addresses()` 只返回接口明确提供的 broadcast 地址，不猜测 /24。
- `server2.py` 的首次发现目标来自全部接口 directed broadcast；没有可用地址时回退到全局广播。群发目的端口由 `build_chat_discovery_destinations()` 展开为其他 LAN P2P 服务端口。
- `rescue2.py` 的 v2 `broadcast_all` 路径同样使用全部接口广播地址；兼容函数 `get_subnet_broadcast()` 只返回首个地址，但不应把这个兼容函数误认为 v2 群发主路径。
- `chat.py` 的 v2 群发使用 `get_subnet_broadcasts()` 产生接口定向广播，并额外附加 `255.255.255.255`；再通过公共目的地址构造函数展开服务端口。
- Python `server2` / `Rescue2` UDP listener 绑定 `0.0.0.0`。现有接收代码使用 `recvfrom()`，没有取得入站本地接口索引/地址；接口快照只能说明候选接口，不能说明某个数据报实际由哪条本地路径接收。
- Android 主路径 HELLO 使用与当前主 listener 对应的广播地址和 socket；次路径 listener 使用自己的 path、socket、generation 和 lease 发送 HELLO。发送经过 `LanChatPathDatagramSender` 的 Path/Lease dispatch gate。
- Android 主/次路径均有按源 IPv4 是否落在对应 path 子网内的入站过滤；这属于路径隔离规则，不能仅凭源码认定为缺陷，需结合实际源地址和命中日志判断。

### 本轮结论与限制

- 未发现足以证明“首次群发漏收”的单一确定性源码 bug，因此本轮不做猜测性广播改写，也不改 Android runtime 或生产分支。
- Python `sendto()` 成功计数不等于目标设备收到；服务端 `recvfrom()` 记录到远端地址也不能确定本地入站网卡。
- 用户提供的现场现象仍只支持：R4X 首次群发未收到、主动发消息后被 server2 识别、后续群发可收到。它不能单独证明是广播目标、AP 隔离、监听器、认证还是回程 ACK 问题。
- 下一步必须把同一 message_id 的阶段证据串起来：发送端每个目标的 sendto 成功/异常 → 接收端 listener 收包 → 解码/认证结果 → chat.message 持久化结果 → chat.ack 发出/返回。Python 入站接口元数据应先评估 Windows、Ubuntu、Armbian 兼容性，再决定采用 ancillary data 还是 per-interface socket；不能先强制迁移到单一实现。

### 状态

- 本轮为源码核查与证据边界固定，不构成首次投递问题修复。
- 候选分支继续作为唯一实验实施面；生产 runtime 未修改、未合并、未部署。
- Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

## 2026-12-12 — server2 首次入站阶段诊断补齐（候选）

在上一节广播/接收链路核查后，确认 `server2.udp_listener()` 与 Rescue2 的入站可观测性不一致：Rescue2 已记录 v2 数据报接收、认证/解码拒绝、认证通过和分发队列满；server2 原先对解码失败静默丢弃，对成功解码和队列满也缺少结构化事件。该缺口会使“数据报是否抵达 server2”无法从 server2 诊断事件中直接判断。

### 本次最小改动

- `server2.py` 收到 JSON v2 候选数据报后记录 `udp_v2_datagram_received`，字段仅包含来源 IP/端口、字节数和监听端口。
- 解码/认证失败记录 `udp_v2_packet_rejected` 与异常类型，不记录原始数据或密钥。
- 解码/认证成功记录 `udp_v2_packet_authenticated` 与 packet type。
- 有界分发队列拒绝时记录 `udp_v2_dispatch_queue_full`。
- 既有 decode → dispatcher → handler 处理顺序、协议、端口、重试、recipient ledger 和 socket 行为均不改变。
- 新增源码回归检查，防止这些入站阶段事件被意外移除。

### 证据解释

- `udp_v2_datagram_received` 证明数据报已到达 server2 的 UDP socket。
- `udp_v2_packet_authenticated` 证明数据报通过当前协议解码/认证；不等于业务处理成功或消息已持久化。
- `udp_v2_dispatch_queue_full` 证明包抵达并通过认证，但未能进入分发队列。
- 本次仍无法从 `recvfrom()` 得到本地入站接口索引；不能据此宣称已解决多网卡 ingress-path 识别或 R4X 首轮漏收。

### 状态

- 代码仅在候选分支；生产 runtime 未修改、未合并、未部署。
- 等待本提交 CI；CI 通过只证明源码/测试契约，不替代多设备真机复测。
- Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

## 2026-12-12 — chat.py 首次消息投递阶段诊断对齐（候选）

本轮继续补齐 Python 三服务首次投递证据链，发现 `chat.py` 虽然有持久化收件与 ACK 逻辑，但没有与 Rescue2/server2 等价的结构化文件诊断；其 UDP listener 对 JSON v2 数据报的解码失败、认证成功和队列满也缺少可关联事件。这使 chat.py 独立运行时无法仅凭自身日志判断数据报是否抵达、是否认证、是否持久化或 ACK 是否发出。

### 本轮最小改动

- `chat.py` 新增独立 `chat_runtime.log`，使用 RotatingFileHandler，4 MiB × 4 份轮转；支持 `DF_CHAT_DIAG_LOG_PATH` 覆盖路径。
- 日志字段采用 allowlist，仅保留 peer/message ID、源/目的 endpoint、包类型、字节数、阶段状态和错误类型；不记录 body/content、原始数据、认证字段或密钥。
- Listener 新增 `udp_v2_packet_received`、`udp_v2_packet_rejected`、`udp_v2_packet_authenticated`、`udp_v2_dispatch_queue_full`。
- 收件链新增 `chat_message_persist_rejected` / `chat_message_persisted`、`chat_ack_sent` / `chat_ack_send_failed`、`chat_duplicate_message_suppressed`。
- ACK 回程新增 `chat_ack_received` 和 `chat_ack_persisted`，明确记录 route/discovery-window 准入依据。
- server2 普通消息 ACK TX 记录实际 `sendto()` 返回字节数，与 Rescue2 对齐。
- 新增源码契约测试覆盖诊断轮转、隐私 allowlist、收发阶段事件和 ACK 实际发送字节数。

### 解释边界

- `udp_v2_packet_received` 证明本地 socket 收到数据报；`udp_v2_packet_authenticated` 证明 HMAC/协议解码通过；`chat_message_persisted` 证明 durable claim 已提交；`chat_ack_sent` 只证明本地 socket 的 `sendto()` 返回字节数，不证明对端收到 ACK。
- 诊断不改变消息协议、Peer 身份、收件人快照、持久化语义、重试预算或网络发送路径。
- 这批不修改 Android runtime；不证明 R4X 首发广播漏收或 Android↔Android 消息问题已解决。

### 状态

- 候选代码/测试 SHA `544f884e874dce7ca2524293f91e995a088f45de` 的 Run [#48974778135](https://github.com/shua00/rebackmyphone3/actions/runs/48974778135) 最终成功：Python 702 tests / 2 skipped；Rescue2 Windows/Ubuntu、三节点模拟 Windows/Ubuntu、Windows Socket Binding、server2 Windows lifecycle、Armbian package validation 全部通过；Android build 按路径规则跳过（本批无 Android 源码改动）。随后仅文档提交更新为当前候选 HEAD `ad0af2e968f8d6cb6be80f07bbe15a29c19840a8`。生产 runtime 未修改、未合并、未部署。
- Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

## 2026-12-12 — Android authenticated chat receive ingress audit

- Audited the Android v2 receive chain in `TrackingService.handleAuthenticatedLanPacket()`: HMAC/protocol decode precedes dispatch; self/target/message identity checks precede receive ownership; concurrent duplicates coalesce by sender+message; the owner persists to SQLite Inbox before sending `chat.ack(status=stored)`; ACK targets from duplicate ingress paths are retained while persistence is in flight; executor rejection releases the in-flight claim so the sender's retransmission can retry. Inbox-to-history projection is separately idempotent and marks displayed only after history commit.
- Audited fragment receive separately: fragment cache admission/fragment ACK is not final delivery; only complete body assembly and durable Inbox commit may produce final `chat.ack`. Existing Robolectric coordinator/store tests cover out-of-order fragments, duplicate completion probes, conflicting body/time rejection, and lost final-ACK recovery. Existing source-contract tests cover normal-message persist-before-ACK and duplicate in-flight coalescing.
- Found one concrete ingress-validation asymmetry: the Android `chat.message` branch accepted any UDP source port, while `chat.fragment`, `chat.ack`, and peer handshake paths restrict source ports to the supported LAN service set (8888, 8887, 8889, 8890). An authenticated frame from an unrelated UDP service could therefore enter the Inbox receive path and cause an ACK to be reflected to that arbitrary source port. Added the same supported-port gate to normal `chat.message` ingress, before receive ownership or disk work; no protocol, routing, retry, or broadcast behavior changed.
- Added a source-contract regression test for the supported-port allowlist. CI #48977577353 first caught an escaping error in the new test delimiter; after correction, CI #48977811607 exposed an existing lifecycle test that injected an authenticated chat frame from an ephemeral UDP port. The fixture was corrected to use supported service port 8887. The same run also exposed an overly narrow restart-test expectation (only fragment 0 could be ACKed); the assertion now permits the bounded contiguous initial fragment window (maximum 8), matching selective-repeat behavior. Final code/test HEAD is `db12feecde79e071f75092bdb05db420d018fc1b`.
- Candidate-only change. No production runtime modification, merge, deployment, or physical-device verification. Android source/build and Robolectric execution status must be read from the final workflow result; Python/static contract success alone is not Android runtime proof. Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`.
- Remaining field proof is still packet-by-packet: sender send success on each path → receiver socket arrival/path role → authenticated decode → Inbox commit → ACK send success → sender ACK ingress/ledger commit. Current code and CI cannot prove the R4X/ZTE/Note8 first-delivery field symptom is resolved.


### Final acceptance — Run #48978891792

- Final candidate HEAD: `db12feecde79e071f75092bdb05db420d018fc1b`; full workflow [#48978891792](https://github.com/shua00/rebackmyphone3/actions/runs/48978891792) completed successfully.
- Python full suite: 703 tests, `OK (skipped=2)`.
- Android build job executed: `testDebugUnitTest` and APK build passed; the earlier #48978393235 failure was the expected lifecycle fixture mismatch caused by the newly enforced source-port allowlist, corrected in the fixture (no runtime rollback).
- Windows Socket Binding, server2 Windows lifecycle, Rescue2 Windows/Ubuntu, three-node simulator Windows/Ubuntu, and Armbian package validation all passed.
- Production branch remains `a16a473c39485874e2ed3d4dc9026cf82307ea64`; no production merge/deploy. No ZTE/Note8/R4X physical-device run occurred. Stage 0 remains `IN_PROGRESS / NOT PASSED / NOT EXIT`.


## 2026-12-12 — Android 多路径发送/接收与路由恢复审计（候选）

### 本轮审计范围

沿上一轮接收入口审计继续追踪 Android 固定收件人与首次群发路径：TrackingService Outbox → Peer×Path 路由选择 → 目标 ACK gate → LanChatDispatchContext → LanChatPathDatagramSender → UDP socket；同时核对 Listener Runtime、Path Lifecycle、广播入口角色及现有多路径测试。未把 Python 的 sendto() 成功或 Android 本地 socket 发送成功解释为对端已收到。

### 已核实的实现事实

- 固定收件人的主路由由 LanAdaptiveRouteSelector.selectPrimaryBinding() 选择。单 UNICAST listener 保持 O(1) 路径查询；多 listener 时只从仍有效的认证 Peer×Path RouteBinding 中选择。显式 preferred path 有效时优先，否则按最近验证时间排序。
- 路由绑定同时携带精确 Listener、socket、listener generation 和 Path Version。发包前还要通过 LanChatDispatchContext、LanDispatchGate、LanPathLifecycle 与共享 LanPathResourceOwner 复核；过期上下文不能通过重新按路径名查找而借用新 socket。
- 目标级 LanChatTargetDatagramDispatcher 将持久化 ACK 状态检查与单次数据报发送串行化，避免 ACK 已提交后排队中的同目标重发继续发出；不同 Peer 使用独立目标 gate，不互相阻塞。
- 多路径 fallback 不是每条消息常态广播：仅在已有主路径失败恢复分支中，最多选择两个其他有效认证路径；再次检查绑定和 endpoint，并按不同 endpoint 记账。当前选择器没有路径质量评分模型，只有 preferred-path 与最近认证时间策略，不应描述为已具备 RTT/丢包率驱动的智能择优。
- BROADCAST_INGRESS 是接收专用角色。其 dispatch context 明确拒绝直接发送；需要回复时必须取得同 Path Generation、同 Service Epoch 的 UNICAST Lease。不能把广播接收 socket 当作聊天 payload 的发送授权。
- LanChatPathRegistry 的 RouteBinding 绑定具体 Listener 对象与 Route 对象；Listener 替换、Lease 撤销或 Path Generation 失效后，旧 binding 不会自动指向新资源。
- 首次群发的空收件人广播与固定收件人单播是不同路径。固定收件人即使执行辅助发现，也不能把普通发现成功当成收件人确认；收件人 ledger 仍须遵守受限发现窗口及 ACK 语义。

### 现有测试覆盖与缺口

- LanAdaptiveRouteSelectorTest 已覆盖单路径 O(1) 快路径、多路径 preferred-path 优先、无 preferred 时最近认证路由优先、最多两个 fallback，以及 ingress-only listener 不计入 UNICAST 数量。
- LanChatTargetDatagramDispatcherTest 已使用真实 loopback UDP 验证目标 ACK gate 与数据报发送的串行化、不同 Peer 的独立性、ACK 后阻止重发、Lease 撤销后拒绝旧 dispatch，以及 socket 关闭时不虚报发送成功。
- LanChatListenerRuntimeTest 已覆盖路径独立撤销、同路径资源替换、旧 Lease 不得移除新 Lease、一个路径恢复不影响另一健康路径，以及多角色 Lease 隔离。
- 这些测试是确定性 JVM/Robolectric/loopback 证据，不模拟 Android 多个真实 Network 的内核路由、AP 隔离、不同网卡实际广播可达性，也不能证明 ZTE/Note8/R4X 现场的某个数据报确实到达。
- 当前仍缺少一条完整的多路径现场/模拟证据链：同一 message_id 在路径 A 发送、路径 A 无 ACK/失败、路径 B fallback 发送、接收端持久化、ACK 从有效 ingress 返回、发送端 ledger 收敛；并且要覆盖路径 A 在 fallback 排队期间被替换的竞态。

### 本轮结论与处置

- 本轮没有发现足以证明 Android 主/次路径选择或旧 Lease 复用存在确定性 runtime bug 的证据。现有代码的路径授权和目标 ACK gate 边界是明确的；不做猜测性全网卡广播、放宽 ingress 过滤或无条件跨路径发送。
- 当前 fallback 是主路径发送失败后的有限恢复，并非对本地 send 成功但目标未收到的实时确认。若主路径 UDP send 成功但数据报在链路中丢失，仍需依赖 ACK/重试时序；不能把 send 成功当成接收成功。
- 未发现能从源码单独解释 R4X 首轮群发漏收、Android↔Android 偶发延迟或 server2 列表迟显的单一根因。仍需同一 message_id 的发送路径、接收路径、持久化和 ACK 回程关联日志。
- 本轮为审计与证据归档，无 Android/Python runtime、协议、数据库、依赖或生产分支修改；不触发 Android 重建。候选分支保持实验边界，生产 HEAD 不变。

### 下一步验收重点

下一批优先补齐确定性多路径集成测试：两个独立 Path/Listener/Lease、同一 Peer 在两条路径各有认证 RouteBinding；验证主路径失败后仅一次切换到备用路径、旧路径 generation/lease 在队列等待期间撤销时不得发送、ACK 只能收敛对应 message/peer、重复数据报仍只持久化一次。若现有测试 seam 无法覆盖真实 fallback 编排，再评估最小抽取；不先引入新 Manager、线程或扫描器。

Stage 0 仍为 IN_PROGRESS / NOT PASSED / NOT EXIT。本轮 CI/源码审计不替代 Android 多设备实测。


## 2026-12-12 — 双路径主失败→备用路径 UDP 集成回归测试（候选）

### 实施内容

在 app/src/test/java/com/example/devicefinder/LanChatTargetDatagramDispatcherTest.java 新增 failedPrimaryPathFallsBackToSecondAuthenticatedPathExactlyOnce。测试建立两个独立 LanNetworkPath、Path Version、ResourceOwner、UN​​ICAST Listener Lease 和同一 Peer 的两条认证 RouteBinding；先选定 STA 主路径，再关闭其精确 socket 模拟主路径发送失败，之后调用受限 fallback selector，使用备用路径的原始 DispatchContext 发出真实 loopback UDP 数据报。收到唯一备用数据报后持久化该 Peer ACK，并验证 ACK 后目标 gate 阻止再次发送。

### 验证结果

最终候选代码提交：965c6d61d04579415ba727d2eea8015f9bdaeb0b。GitHub Actions Run 48981704745 全部成功（build、Python、Windows socket binding、Windows/Ubuntu Rescue2、Windows/Ubuntu three-node simulator、Armbian package）。Run 链接：https://github.com/shua00/rebackmyphone3/actions/runs/48981704745。

测试实现过程中先后修正了测试自身问题：缺少 JUnit assertNotNull/fail 静态导入；随后发现 LanChatPathRegistry.recordVerifiedPeer 按契约拒绝 loopback 路由地址，改为合法 site-local LAN endpoint，loopback 只用于真实 UDP receiver。最终完整 CI 通过。此前失败 Run 48980826272 与 48981184440 是新增测试代码/fixture 的失败，不是运行时回归；不得把它们记作通过。

### 证据边界

本测试证明：在两个有效认证路径已存在、主路径 socket 在发送前失效的确定性条件下，fallback selector 能选出另一条路径，精确备用 Lease 能发出 UDP 数据报，ACK 持久化后目标 gate 不再重复发送。它组合验证 selector、Lease/DispatchContext、path-authorized sender、target ACK gate 与 SQLite recipient state。

本测试没有直接调用 TrackingService 私有 tryLanChatFallbackDispatch 编排方法，也没有覆盖 Android 内核对两个真实 Network 的 socket 路由绑定、实际 AP 广播可达性、ACK 从另一接口回程或三台真机的网络丢包。因而不能据此宣称现场 R4X 漏收已经修复，也不能替代真实设备测试。下一批应继续验证 fallback 编排中 attempt reservation、endpoint 去重、fragment bitmap 与路径撤销竞态，并补齐消息接收端重复数据报只持久化一次的组合测试。

本批只新增测试，无生产运行代码、协议、数据库 schema、依赖或生产分支修改。生产分支 HEAD 仍保持 a16a473c39485874e2ed3d4dc9026cf82307ea64。Stage 0 仍为 IN_PROGRESS / NOT PASSED / NOT EXIT。

## 2026-12-12 候选批次：跨路径重复完成探测的入箱幂等性

- 候选分支：`test/trackingservice-network-snapshot-extraction-20261212`
- 测试提交：`b73fd934e50e097b79109c4ff675403348d3ff18`
- 生产分支仍冻结；本批没有修改生产分支，也没有修改 Android/Python 运行时代码、协议字段、数据库 Schema 或依赖。
- 在 `LanChatFragmentReceiveCoordinatorTest` 增加 `sameMessageArrivingOnSecondPathReusesInboxAndReturnsFinalAck`：
  1. 路径 A 完整接收同一分片消息，确认只提交一次 Inbox 并发出最终 ACK；
  2. 模拟路径 B 的独立有效 ingress 收到同一消息的最后分片/完成探测；
  3. 验证路径 B 得到 `ALREADY_DELIVERED`，可重新发送最终 ACK；
  4. 验证 Inbox commit 仍为一次，且不会重建已清理的分片会话。
- 该测试锁定现有数据库主键及摘要校验带来的幂等语义，防止未来路径隔离改造误把 Path 当成消息身份。
- 证据边界：这是接收协调器与 SQLite 持久化的 Robolectric 回归测试；两个 ingress 由测试守卫模拟，不代表两台真实 Android 设备经 STA/AP/VPN 双网完成端到端送达。最终仍需设备日志关联验证 ACK 返回与路径实际可达性。
- 本批 CI 结果待精确提交 SHA 对应的 Actions 完成后补录；不得引用前一批 CI 代替本批验证。

- 最终 CI：Actions Run `48986273162`（Run #3441），对应代码提交 `b73fd934e50e097b79109c4ff675403348d3ff18`，结论 `success`；全部 10 个 jobs 成功，包括 Android build、Python、Windows socket binding、Rescue2 Windows/Ubuntu、server2 Windows lifecycle、三节点模拟器 Windows/Ubuntu、Armbian package。
- CI 地址：https://github.com/shua00/rebackmyphone3/actions/runs/48986273162


## GOV-2026-12-12-RECEIVE-IDENTITY-01 — 普通消息跨路径重复接收的内容身份校验

- 候选基线：`test/trackingservice-network-snapshot-extraction-20261212` @ `71a488bc76c5b5d79407962d5e61e7c794e85df7`；本批核验生产权威分支 `feature/lan-p2p-v2-only` HEAD 为 `a16a473c39485874e2ed3d4dc9026cf82307ea64`，生产分支未修改。
- 审计发现：普通 `chat.message` 接收按 `senderId + messageId` 合并并发/多路径接收，但原 `PendingLanChatReceive` 只记录 ACK ingress，不保存/比较首个消息正文。首个 worker 持久化期间，若相同 sender/message ID 的第二条路径送来不同正文，该 ingress 会被加入 ACK fan-out；只要首条正文成功提交，冲突正文也可能收到 `chat.ack`。这违反消息身份不可变和 ACK 必须对应已持久化相同内容的原则。
- 修复范围：候选 `TrackingService.PendingLanChatReceive` 固定首次接收正文；只有正文完全一致的重复副本才可加入 ACK ingress 列表。相同身份、不同正文被拒绝且不进入 ACK fan-out；不改变协议字段、Message ID、数据库 schema、重试预算、线程数或运行时依赖。
- 回归测试：新增 `LanChatPendingReceiveTest`，覆盖冲突正文不能加入 ACK fan-out，以及相同正文跨两条当前路径可共享一次持久化并分别 ACK。测试直接覆盖生产接收去重状态对象；未模拟真实 Android 网络路径/Socket 路由，也不替代真机端到端验收。
- 审查状态：B级多视角复核进行中；生产同步未授权，候选隔离验证。
- 本批 CI：待候选提交对应 Actions 完成后补录；Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`，不得升级状态。

## 2026-12-13 候选批次：普通消息 Inbox 跨路径/重启幂等性回归

- 候选分支：`test/trackingservice-network-snapshot-extraction-20261212`；本批代码/测试提交 `5eeaee56daf1bb86cd9c7210706feea151826109`。
- 生产权威分支 `feature/lan-p2p-v2-only` HEAD 复核为 `a16a473c39485874e2ed3d4dc9026cf82307ea64`，本批未修改生产分支。
- 在 `LanChatStorePersistenceTest` 新增两项回归：
  1. 普通消息 Inbox 提交后关闭并重新打开 Store；相同 receiver scope + sender peer + message ID + body 的第二路径重复包仍幂等成功，冲突正文拒绝，Inbox 不重复；不同 sender 或 receiver scope 不互相覆盖。
  2. 两个并发 ingress 同时提交相同普通消息，均可得到幂等成功结果，但持久化 Inbox 仅一条。
- 该批只增加测试，不修改 Android/Python runtime、协议、数据库 Schema、依赖或 workflow。现有普通消息路径仍以 SQLite Inbox 成功提交作为 ACK 准入边界；此前 GOV-2026-12-12-RECEIVE-IDENTITY-01 已修复内存 pending receive 对不同正文的 ACK fan-out 问题。
- CI：Actions Run [#3446](https://github.com/shua00/rebackmyphone3/actions/runs/49038210981)，Run ID `49038210981`，对应代码 SHA `5eeaee56daf1bb86cd9c7210706feea151826109`，completed/success，10/10 Jobs 成功。Android `testDebugUnitTest`、Debug APK、Slim Release APK 构建成功；Python、Windows Socket Binding、server2 Windows lifecycle、Rescue2 Windows/Ubuntu、三节点模拟器 Windows/Ubuntu、Armbian package 均成功。Artifact：APK `app-diagnostic-and-slim-apks` 858,025 bytes / ID `16644505485`；Armbian `server2-armbian-minimal-candidate` 123,259 bytes / ID `16643787891`。
- 证据边界：CI 证明上述 JVM/Robolectric/SQLite 持久化回归及构建通过，不证明两台真实 Android 设备的多网卡数据报可达、ACK 回程或 UI 现场时序；无真机测试。本批不升级 Stage 0，仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

## 2026-12-13 候选批次：分片 Inbox 提交后路径撤销与备用路径最终 ACK 恢复

- 候选代码 SHA：`6d22883b07470377942947efb41ee942fc0a4408`；分支 `test/trackingservice-network-snapshot-extraction-20261212`。
- 生产权威分支 `feature/lan-p2p-v2-only` 本批复核 HEAD 为 `a16a473c39485874e2ed3d4dc9026cf82307ea64`，未修改生产代码。
- 新增 `LanChatFragmentReceiveCoordinatorTest.pathRetiredImmediatelyAfterInboxCommitUsesSecondPathCompletionProbe`，确定性模拟如下竞态：
  1. Path A 已接收分片并完成完整 Inbox 持久化；
  2. Inbox commit 成功、分片会话清理完成后，Path A 的 ingress guard 失效；
  3. 协调器返回 `INBOX_COMMITTED_STALE`，不允许已撤销路径发送最终 `chat.ack`；
  4. Path B 收到同一消息的完成探测，基于持久化 delivered 状态返回 `ALREADY_DELIVERED` 并发送最终 ACK；
  5. Inbox commit 总数仍为 1，分片会话不重建，Path A 不发送最终 ACK。
- 该测试锁定的是“持久化提交成功但 ACK 前路径撤销”的恢复语义。实现没有放宽旧 Listener Lease，也没有让 ACK receipt 获得网络回复权限；恢复依靠另一条当前 ingress 的正常完成探测。
- 本批仅增加 Robolectric 测试，无 Android/Python runtime、协议、数据库 Schema、依赖或 workflow 修改。
- CI：Actions Run [#3448](https://github.com/shua00/rebackmyphone3/actions/runs/49042587014)，Run ID `49042587014`，精确对应代码 SHA `6d22883b07470377942947efb41ee942fc0a4408`，completed/success，10/10 Jobs success。Android `testDebugUnitTest`、Debug/Slim Release APK、Python、Windows Socket Binding、server2 Windows lifecycle、Rescue2 Windows/Ubuntu、三节点模拟器 Windows/Ubuntu、Armbian package 全部通过。
- Artifacts：APK `app-diagnostic-and-slim-apks` 858,029 bytes / ID `16645244191`；Armbian `server2-armbian-minimal-candidate` 123,259 bytes / ID `16646096727`。
- CI 过程审计：中间代码提交 `55b2b3674020ac4dc2c0db6556c4f3f16e2524f6` 的 Run #3447 曾因测试误用了不存在的 Store 查询方法而编译失败；已在最终候选提交 `6d22883b` 改为现有的 `loadUndisplayedIncoming` 查询，并由 Run #3448 全量验证通过。该失败不涉及生产代码或运行时行为。
- 证据边界：此为真实生产协调器 + Robolectric/SQLite 的确定性时序回归，不是两台实体 Android 设备的无线网络测试；未证明 STA/AP/VPN 的物理可达性或 ACK 空口回程。Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`，不授权生产同步。


## 2026-12-13 普通消息 ACK 恢复审计（GOV-2026-12-13-RECEIVE-ORDINARY-03）

- 候选分支：`test/trackingservice-network-snapshot-extraction-20261212`；候选代码 SHA `6d22883b07470377942947efb41ee942fc0a4408`；TrackingService Blob `b5c7ba71304aa8eaf3c7838b70f0b5085a84f5c7`。
- 普通消息 ACK 恢复静态审计完成：对象锁协调 ACK target 登记与完成状态快照；Inbox 持久化后 ACK 失败可由对端重传经幂等持久化重新 ACK；发送前校验精确 ingress context；不同正文冲突拒绝；ACK target 有 8 项上限。
- 未发现确定 runtime 缺陷，本轮不改 runtime、不增加组件/线程。动态并发屏障测试仍待实施；本轮不是 CI 或真机证据。
- 生产权威分支未修改；生产同步未授权。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- 事件详情：`GOV-2026-12-13-RECEIVE-ORDINARY-03`。




## 2026-12-13 普通消息 ACK target 原子准入与并发恢复回归（GOV-2026-12-13-RECEIVE-ORDINARY-04）

- 候选分支：`test/trackingservice-network-snapshot-extraction-20261212`；最终候选代码 HEAD：`1f3e30c870e2818e52aebf759b0d1339d291bdb3`。
- Runtime 实施提交：`d787d2433f3d37e663efcf514ca85915839538cc`；测试/契约迭代：`bed250ef7634efa8072b21ff7fcd53af190aa367`、`e8b056aabe2c9d1fbd25db9dac03f19bb250e1d3`、`f226721da49a2c1abeaef38aa8ccb4e85f9a513d`、`1c5306da4e67d716eb58d6ef0d0860abf40b280c`、`f5fd0740ec7dca83d8fd1858f671c59f66322cb4`、`a3b8211880b9bc9d4fc44366540e4bc0c9d0c0d5`、`86ae1ffe0b28e226c296b1cbfd2eb915deddd6f8`、`1f3e30c870e2818e52aebf759b0d1339d291bdb3`。
- 设计收敛：`PendingLanChatReceive.registerAckTarget()` 在 receive 对象 monitor 下原子返回 `QUEUED / ACK_NOW / REJECTED`；`completeAndSnapshot()` 在同一 monitor 下发布 Inbox durable result 并冻结 ACK target 快照。待提交重复 ingress 纳入同一快照；持久化完成后新 ingress 走当前路径即时 ACK；持久化失败、正文冲突或 target 上限超限均不授权 ACK。最大 target 数仍为 8。
- 不新增 Manager、线程、持久化字段、协议字段或依赖；不扩大旧 Listener Lease 权限。发送仍经原有 `sendLanChatReceiveAck()` 的精确 ingress context 当前性校验。
- Android 测试：新增 `TrackingServicePendingLanChatReceiveTest` 7 项测试，覆盖快照前重复 ingress、提交后即时 ACK、完成与重复登记并发屏障、8 target 上限、正文冲突、持久化失败、同一路径重复 target 合并；并将既有 `LanChatPendingReceiveTest` 迁移到新 API。并发测试使用 CountDownLatch + AtomicReference，确保工作线程异常传回 JUnit，不留静默线程失败。
- Python 源码契约测试同步调整到新 API：`tests/test_lan_p2p_core.py` 与 `tests/test_lan_chat_ingress_ownership_contract.py`，不再绑定旧实现细节。
- CI 过程透明记录：
  - Run #3450 / `49045006474`：首次 `create_file` 工具误将候选测试文件写到默认 `main`，该 Run 仅执行 `assembleDebug`，不是候选分支验收。随后用提交 `c45d6fe974734c814bcd9f7922c7d183889cef9e` 删除误写文件；main 上未改 runtime。候选测试文件随后经 Git tree/commit API 正确加入候选分支。
  - Run #3452 / `49045361049`：2 个旧 Python 源码契约断言仍依赖 `samePayload/addAckTarget` 字面实现而失败；已调整为检查新原子 API 的状态顺序。
  - Run #3454 / `49045564361`：修复后剩 1 个 Python 契约测试将 ACK 搜索位置错误放在 worker 持久化之前；改为从 `persistIncomingLanChat` 之后检查 ACK。
  - Run #3456 / `49045737157`：Python 703 项通过，但本次 push 只变更 Python tests，路径门控跳过 Android build；不作为 Android 验收。
  - Run #3457 / `49045886942`：Android unit-test compile 发现既有 `LanChatPendingReceiveTest` 仍调用旧 `addAckTarget` 6 处；已迁移测试到 `registerAckTarget/completeAndSnapshot`。
  - Run #3458 / `49046117648`：完整 10/10 Jobs 成功，Android unit tests 和 APK 两变体通过。之后又强化并发测试的线程异常传播，并再次执行最终完整 CI。
- 最终 CI Run [#3459](https://github.com/shua00/rebackmyphone3/actions/runs/49046568025)，Run ID `49046568025`，head SHA `1f3e30c870e2818e52aebf759b0d1339d291bdb3`，completed/success，10/10 Jobs success：Python 703 tests / 2 skipped；Windows socket binding；server2 Windows lifecycle；Rescue2 Windows/Ubuntu；three-node simulator Windows/Ubuntu；Armbian package；Android `testDebugUnitTest`、Debug APK 与 Slim Release APK 全部通过。
- Artifacts：`app-diagnostic-and-slim-apks` ID `16646744908`，ZIP 859,303 bytes，SHA256 `8f93ce7c7e86fdf0b14451d983c39c135fda4f73b61d5431b9e24c4f6674d0ce`；`server2-armbian-minimal-candidate` ID `16647107822`，123,259 bytes，SHA256 `5d8783092c65166b0a14afad3b41fe68e5d86ffaf3bdda465dedfd39f234265b`。
- 证据边界：这是候选分支单元测试/源代码契约/跨语言 CI 通过，不是 ZTE、Note8、R4X 真机多路径 ACK/空口回程测试；不能据此宣称 Android 实际设备消息已闭环。
- 生产权威分支复核：`feature/lan-p2p-v2-only` 的 TrackingService Blob 仍为 `b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03`，Governance Master Blob 仍为 `279b5585542a99dd1cfaeaec4c518ddc94f73c02`；生产分支未修改，生产同步未授权。
- Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## GOV-2026-12-16 — 三阶段演进路线与独立能力优先

- 用户确认采用“三阶段演进”：阶段 A 端点独立能力完成与验证；阶段 B 定义协同接口、证据模型和隔离边界；阶段 C 实现可插拔、可开关的端点协同。
- 当前只推进阶段 A。阶段 B 的架构约束先行记录，但不提前引入完整协同运行时；阶段 C 必须等阶段 A 准入条件全部满足、阶段 B 边界审查通过后再启动。
- 核心约定：协同 OFF 是完整、正常、可独立运行的基础模式，不是降级模式。协同 ON 只能增加观察视角、候选提示、交叉验证和恢复加速，不能拥有本地 Path Generation、Listener Lease、Socket/Resource Owner，也不能直接授权 payload TX/ACK。
- 协同信息必须带来源、时间、作用域、有效期和撤销语义；远端事实不能覆盖本端观察。本端仍须在自己的当前 Peer×Path 上完成身份认证、双向可达验证和发送授权。
- 阶段 A 准入条件包括：单端点独立发现/认证/双向验证/消息与 ACK；多路径库存和 Listener 所有权正确；默认 MOBILE/VPN 不误撤 LAN Path；主路径角色交接与新旧代际竞态正确；endpoint hint 不授权发送且失败可退回独立发现；其他端点全部离线时仍可独立恢复；关键行为具备自动化与代表性真机证据；空闲资源符合事件驱动原则。
- 本事件只更新 Candidate 架构/治理文档，不修改运行时代码、协议、数据库、依赖或生产分支。当前 Candidate 基线为 `79326523411337b941d23aa3ed712fc38a3117e2`；本次文档提交与后续 CI 证据应另行记录。Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


## GOV-2026-12-16 — Listener 重试改为有限失败预算

- 审计发现：Primary Listener 与 Secondary/AP Broadcast Ingress 原先只有最大退避间隔，没有最大累计失败次数；即使间隔封顶，仍会永久定时重试，不符合事件驱动、低资源和禁止无限重试的架构约束。
- Candidate 修复：统一有限失败预算为每个 Listener 最多 5 次连续失败；Secondary/AP Ingress 使用 5s、15s、45s、135s 的有限重试窗口，第 5 次失败后停止自动定时重试；Primary 使用现有指数退避，但第 5 次连续失败后不再安排下一次任务。
- 预算仅在精确当前 Listener Lease 成功建立/验证后清零；完整 Path Plan 发生实际变化、主路径明确重绑或 Wi-Fi 路径 fingerprint 变化时，重新激活 Primary 预算。Secondary 重试状态只保留在当前计划的次路径/Ingress 角色中，路径撤销或角色转为 Primary 时清理。
- 预算耗尽后的恢复依赖新的本地网络/路径事件或明确用户动作，不依赖远端协同、不启动周期扫描或无限轮询。
- 本批修改范围：Candidate Android retry policy、TrackingService Listener retry scheduling、对应 JVM 与 Python source-contract tests，以及架构文档。有限重试初版及默认路由变化重置已在前序提交实现；后续审计发现 Secondary UNICAST 计数原先要等到首个数据包才清零，且 AP ingress 的清零未使用 compare-and-remove 保护替代 Listener。已修正为在精确当前 ingress Context/Lease READY 后清零，并只移除本 Worker 捕获的计数对象，避免 stale Worker 清除替代 Listener 的重试状态。


### Listener 有限重试预算 CI 收口（2026-12-16）

- 最终 Candidate HEAD：`844f2d26746844246e0d9068f6b6c37fda7048fd`，分支 `test/lan-p2p-log3776-recovery-20261215`。
- 最终 CI Run [#3901](https://github.com/shua00/rebackmyphone3/actions/runs/49600126192)，Run ID `49600126192`，completed/success，10/10 Jobs success；Python 731 tests / 2 skipped，Windows Socket Binding、server2 lifecycle、Rescue2 Windows/Ubuntu、三节点模拟器 Windows/Ubuntu、Armbian minimal package、Android `testDebugUnitTest`、Debug APK、Slim Release APK 均通过。
- CI 过程：Run #3899（`49599764748`）和 #3900（`49599959200`）发现旧 `test_lan_secondary_listener_contract.py` 仍断言“首个 datagram 后清零”；已将其更新为 READY 后、当前 Lease 校验后的 compare-and-remove 契约。最终 Run #3901 通过，未放宽重试预算或跳过测试。
- 本批仅修改 Candidate runtime/tests/docs；生产权威分支 `feature/lan-p2p-v2-only` HEAD `1ad6ee53dcfa8bc8fa0b8ceba214e21cd2a84431` 相对既有生产基线只有文档变更，生产 runtime 未修改；PR #10 仍 Open、未合并、未部署。
- 自动化结论仅覆盖代码与模拟环境。OEM 真机 NetworkCallback 顺序、STA/AP/VPN 实际绑定/收发、网络恢复时延和其他端点离线时的独立恢复仍待设备验证；Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

 
### 2026-12-18 — Stage-0 跨平台三服务进程恢复与 Windows UDP ICMP reset

- 候选 PR #15：`test/stage0-cross-platform-faults-20261218` → `test/stage0-three-service-e2e-20261218`，HEAD `822b34f0d66ab6a989f1c0ed58aedc8c2bcba1f8`，Draft/Open/未合并。
- Windows UDP listener 使用 Winsock `WSAIoctl(SIO_UDP_CONNRESET)` 关闭 ICMP reset 投递；三个 Python 服务均在 bind 前配置。修复过程中的 #4093 socket.ioctl 控制码失败和 #4095 语法错误均已由最终 #4096 重新验证。
- CI Run [#4096](https://github.com/shua00/rebackmyphone3/actions/runs/50278799271)：10 success、1 skipped、0 failure；Python 767 tests / 2 skipped；Stage-0 专项 6 tests / 1 skipped。Windows 三服务完整子进程 E2E、Windows server2 lifecycle、Windows/Linux 三节点模拟、Windows socket binding、Rescue2 Windows/Ubuntu 模型通过。
- 三服务 E2E 包括双向消息/ACK、chat.py 重启后的 Outbox 恢复、rescue2 离线后恢复补投、server2 重启后的路由重建、临时端口/数据库隔离及原数据库未污染。
- Armbian minimal package Artifact `17217269140`（123,735 bytes，SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`）构建与校验成功；不等于已在 Armbian 主机部署或启动。
- Android APK build Job skipped（没有 Android build inputs），没有新 APK。WSAIoctl 单测 input-buffer length 断言尚需修正；POSIX-only HTTP bind-conflict 在 Windows 跳过。
- 生产分支和生产服务均未修改；PR 不合并、不部署、不安装。历史 Armbian `devicefinder.service` 指向未知版本 `/root/server2.py`，只读现场 `wlan0=192.168.1.3`；禁止以候选覆盖或 stop/restart 该服务。后续只在隔离环境验证 systemd/SIGTERM/SIGINT；真实主机 smoke 需独立授权。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

 
### 2026-12-18 — Run #4097 WSAIoctl 测试断言复核

- Candidate 测试提交 `ebf0cfbc29d068331fea62b350dc1a2f8b208956` 将 WSAIoctl 输入缓冲区长度检查改为显式断言。
- CI Run [#4097](https://github.com/shua00/rebackmyphone3/actions/runs/50281098491) completed/success：10 Jobs success、1 skipped、0 failure；Python 767 tests / 2 skipped；Windows Stage-0 专项 6 tests / 1 skipped。Windows 三服务 E2E、server2 lifecycle、Windows/Linux 三节点模拟、socket binding、Rescue2 双平台及 Armbian package 均通过。
- Armbian Artifact `17220481415`（123,735 bytes，Build Version `20261212-ports-r7`，SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`）。Android build skipped（无 Android build inputs），无新 APK。
- PR #15 最新 HEAD `ebf0cfbc29d068331fea62b350dc1a2f8b208956`，仍 Draft/Open/未合并；生产权威分支/服务未变。后续仅在隔离候选做 POSIX SIGTERM/SIGINT、端口释放、Dispatcher/SQLite 收敛和 systemd 静态审计；生产服务不得 stop/restart。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。

 
### 2026-12-18 — POSIX SIGTERM/SIGINT 真实子进程关闭验收

- Candidate 新增真实子进程信号测试：分别 SIGTERM、SIGINT 启动隔离 server2，验证 Ready、退出码、server2 自有 HTTP/health/UDP listener 端口释放、SQLite integrity_check。
- Run #4098 端口 probe 因 TCP TIME_WAIT 出现假阴性；未修改运行时代码。Run #4099 增加 TCP SO_REUSEADDR 后通过；Run #4100 进一步只检查 server2 自己绑定的 UDP listener，不检查 sendto 目标端口，并加入端口级诊断。
- 最终 CI [#4100](https://github.com/shua00/rebackmyphone3/actions/runs/50282226214)：completed/success，10 Jobs success、1 skipped、0 failure；Python 769 tests / 2 skipped；SIGTERM/SIGINT 均通过；Windows 三服务 E2E、Windows server2 lifecycle、Windows/Linux 模拟、Rescue2 双平台、Armbian package 均通过。
- Armbian Artifact `17220227459`（123,735 bytes，Build Version `20261212-ports-r7`，SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`）。Android build skipped（无 Android inputs），无新 APK。
- PR #15 最新 HEAD `da36a6bf371ea9db638de4d018b9bed48cb891fe`，Draft/Open/未合并；生产分支和生产服务未改。
- 下一批只读审计实际 systemd unit 的 User/WorkingDirectory/ExecStart/Restart/KillSignal/TimeoutStopSec/EnvironmentFile；不得停止/重启现有生产 `devicefinder.service`。真实 Armbian smoke 仍未完成，Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。


### 2026-12-18 — Stage-0 第 4 轮集中审计与修复设计

- 审计报告：`docs/STAGE0_ROUND4_CONSOLIDATED_AUDIT.md`；仅只读源码/测试/工作流/包边界审计，无运行时代码修改。
- PR #15 代码/测试 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe` 由 Run #4100 精确验证；PR 当前 HEAD `a8bdd232e18ec8820958ebefc4af65a5a816bd84` 是后续 docs-only commit，PR 仍 Draft/Open/未合并。
- 新发现 R4-WIN-01：`chat.py` 与 `server2.py` 在 try/finally 之外调用 Windows `configure_udp_listener_socket()`；若 WSAIoctl 失败，socket 未由 finally 关闭，且 listener 可能退出原重试路径。建议先在 Candidate 统一初始化异常清理并补故障注入；本轮未实施。
- 新发现 R4-WIN-02：当前 WSAIoctl mock 参数断言 + Windows 三服务启动 E2E，不等于真实 ICMP Port Unreachable 后 recv loop 存活的 Winsock 行为测试；建议增加 loopback 行为级测试。
- 仓库没有 systemd unit 文件；最小包明确不携带 unit/数据库/uploads。Run #4100 POSIX 子进程 SIGTERM/SIGINT 不代表现场 systemd 或 Armbian 主机验收。
- Armbian `chat.py` sender restart 实机验证仍按用户决定 DEFERRED；不要求当前操作。Android secondary-only 首发/primary Listener loss 风险仍是独立开放项，不混入 Python 三服务修复。
- Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`；生产分支/服务未修改，不合并、不部署、不安装 APK。
