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
- 当前首要工作：TS-LC-01/02和TS-LISTENER-01隔离自动化CI已通过；TS-DATA-02隔离候选最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a` 对应最终Run `47047132814` 8/8 Jobs通过。测试分支最新文档提交（本轮现场记录与索引）`a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e`。ZTE A2023BH Android 11已完成单设备局域网HTTP 503保留、HTTP 200真实gzip落盘、clearAfter=false保留、clearAfter=true清理快照且活动日志保留的现场验证；Rescue2 0/1统计口径与HTTP上传结果不一致，已登记为独立治理项。Redmi Note 8 Android 15、Redmi 4X API 25、热点/移动数据/VPN切换、真实中途断连、长期日志增长及A级独立审查仍待完成；生产代码未修改，B级不自动放行生产同步。
- **TS-NET-01（P0）最新状态，2026-12-04：** 工作状态 AUDITING / IN_PROGRESS，阶段0完整只读架构审计未通过。隔离分支 `fix/p0-ts-net-01-primary-ingress-lease-20261203`；运行时代码/测试审计基线 `3f94cfb810fa0247d84251bba218ea45ee7a3d86`；专项计划、治理总控与事件日志已在隔离分支完成本轮文档同步；既有候选完整CI Run [47164581815](https://github.com/shua00/rebackmyphone3/actions/runs/47164581815) 8/8 Jobs通过，但仅覆盖该候选既有自动化测试。生产权威分支 `feature/lan-p2p-v2-only` HEAD `fd7161b8c3f1d1deebbf1c7b686a45d915db005b`，生产 TrackingService Blob `8be30a62c67033284ff141fd04ce508866f11101`；与隔离候选存在分叉，生产独有提交仅涉及治理文档，隔离候选代码不得描述为生产已具备。首轮审计确认：Android 已有多类 NetworkCallback/Receiver、单线程有界维护执行器、Path Identity/Generation、Service Epoch、Owner/Gate/Chat Route Registry 等基础；但没有唯一网络状态写入者，Chat/Transfer 多入口重复获取网络快照，一次 Wi-Fi 事件可能导致多轮 Network/Interface 枚举；AP local-interface candidate 不是 AP 身份证明，wildcard BROADCAST_INGRESS 尚未接入。Python 已有 IPv4 接口快照和 Linux/Windows 显式 Socket 绑定工具，但 chat.py/rescue2.py/server2.py 尚无对应接口事件订阅、Path Generation、Owner/Lease 和资源 Reconciliation；Listener 固定 sleep 重绑，Outbox/ACK 定时恢复属于协议可靠性而非网络感知。现有成果应保留整合，不推倒重做。第二轮审计又确认：Transfer功能默认关闭；启用后TCP/Pairing/Discovery各自有界资源Owner，Discovery每15秒Beacon仅在功能开启时运行；Peer Route已具备peer×path/精确Socket+Generation/120秒租约及发送边界复核；Pairing COMMIT重试仍每轮重新采集PathSet。Python三端Outbox Worker每1秒醒来查询due peers（协议轮询，不是网络接口扫描），需作为独立低资源风险审计；Python Listener仍固定sleep重绑。API21–22保留path-less Chat兼容，Transfer现代路径仅API23+；VPN/Wi-Fi默认快照分类潜在歧义待平台证据确认。第三轮审计确认maintenanceExecutor单线程队列容量8，仅三类taskName合并；hotspot-path-refresh不合并，AbortPolicy拒绝后无pending marker/保证重放。Secondary retry共用无显式容量上限的ScheduledExecutor队列，未保存ScheduledFuture，缺少任务级取消/替换；PathVersion只能阻止旧代际副作用。第四轮精确划分状态写入权属：Path Snapshot/Generation已有LanPathLifecycle单一写入点，但完整Observation State和Desired/Actual资源集未统一。生产与候选registerNetworkCallback方法相同，Startup Thread与Self-heal可并发注册，且注册与onDestroy注销没有共同状态机/注册后补偿，存在Destroy先注销、注册后完成的静态竞态；Hotspot Receiver只有Startup单入口并具备注册后销毁补偿。未发现Android NetworkCallback系统集成测试。Path Identity/tombstone每Service Epoch上限1024，超过后该Service Epoch内新Identity持续fail-closed；现有边界单测通过，但缺高churn soak。一次Wi-Fi事件触发Chat/Transfer多次PathSet与NetworkInterface读取；Transfer关闭仍执行一次候选接口诊断枚举。双分支复核确认：生产与候选共享 LanPathLifecycle/Identity/Owner/Chat Registry/Runtime、LanNetworkPath、Transfer TCP/Pairing/Discovery 等核心类；隔离候选另有 Primary admission/retry/handoff 修复及 LanTransferPathSet 歧义候选修正，生产尚未包含这些候选修复。候选仍未解决统一观察/Coordinator/Reconciliation。Python侧补充审计：psutil IPv4接口快照和Linux/Windows显式Socket绑定原语已存在，但Chat/Rescue2/Server2主UDP仍wildcard bind且未调用显式绑定；独立Transfer Runtime已有唯一接口选择和stop-then-rebind，但opt-in Transfer Host默认每3秒轮询刷新。Python对应测试覆盖这些原语，尚无OS网络事件Adapter测试。AP复核确认：Hotspot Receiver监听AP/Tether事件但不解析真实AP身份；其注册后复核销毁状态，比NetworkCallback注册流程更完整。Broadcast ingress已有子网/source/frame策略与wildcard binder，但缺SoftAP身份evidence且TrackingService未接线，不能视为已上线。Peer Route全入口审计确认：peer.ack写入经过多次精确Ingress Context复核、SQLite durable Peer Row、Path Registry exact Socket/Generation admission和DB CAS；普通多路径payload由Path Registry RouteBinding授权，peer-wide cache只用于成员/挑战兼容，SQLite endpoint仅严格单路径回退。Route过期主要惰性清理，活跃Path下长期不查询的过期Peer Route可能保留至Path撤销或后续查询；尚无Peer/Path上界与idle清理压力测试。API矩阵确认工程minSdk21/target34；API21–22必须保留path-less单Listener兼容，Transfer现代路径仅API23+；API24+才用default NetworkCallback，API33+ Receiver使用NOT_EXPORTED。buildNetworkSnapshot与LAN Path Selector对VPN+Wi-Fi capabilities存在潜在分类不一致，需平台数据确认。当前测试未覆盖API21/22/23/24/33/34系统网络回调集成。详见专项计划与事件 `GOV-2026-12-04-003` 至 `GOV-2026-12-04-016`。本轮新增确认：Android完整Path Snapshot/Generation有单一写入点，但wifiLanFingerprint和Peer Route代际仍多处更新，默认网络/LinkProperties/Interface候选由多个方法重复即时读取；Python主UDP仍wildcard bind且无路径代际，Transfer Runtime是独立例外；Python Outbox约1秒唤醒属于协议恢复，不是网络接口扫描。maintenance队列拒绝不保证最终重放；Secondary retry任务没有任务级取消/替换句柄；Route TTL按查询惰性清理；1024 tombstone上限在高churn下可能耗尽。以上是静态风险，尚无对应现场复现。审计基线文档HEAD `a2f24cb79ec5c1d494d0b60f846da4375bcfdd2f` 无Actions运行/状态；本轮后续提交仅修改三份治理文档，未修改workflow/运行时代码；既有候选CI Run `47164581815` 仍只对应旧代码候选 `3f94cfb810fa0247d84251bba218ea45ee7a3d86`，不得视为本轮文档审计或后续代码候选的验证。唯一下一步：继续阶段0，完成字段级最终Writer/Owner清单、资源创建/销毁入口、Observer注册销毁故障注入、队列饱和与Secondary retry竞态测试设计、Route/tombstone及线程/Socket/定时任务/接口扫描资源预算，形成正式审计报告；不改运行时代码、不接AP wildcard、不写生产分支、不生产同步。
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
| TS-NET-01（P0） | AUDITING（阶段0完整只读审计进行中；多端路径协同明确为网络感知增强能力） | 既有隔离候选 CI_PASSED（Run 47164581815，8/8；精确对应旧代码候选3f94cfb）；本轮仅治理文档提交，未触发CI；端内生命周期审计、跨端字段级调用链、故障注入设计和资源预算未完成，真机矩阵未验收 | TEST_AUTHORIZED / ISOLATED；生产同步未授权 | 隔离分支 fix/p0-ts-net-01-primary-ingress-lease-20261203；最新治理文档提交待本轮提交后复核；生产HEAD fd7161b8c3f1d1deebbf1c7b686a45d915db005b；事件 GOV-2026-12-04-021 | 继续追踪Android/Python hello-ack、ACK endpoint、RouteBinding/Peer持久化调用链；盘点Server2对source_ip/udp_source_ip/local_ip/last_valid_ip的全部用途；完成拓扑、故障注入与资源测量方案；阶段0退出前不改运行时代码 |
| TS-DATA-02 | TESTING（隔离候选冻结；ZTE单设备现场验证完成，其他设备/网络待验证） | DEVICE_VERIFIED（范围限定：ZTE A2023BH Android 11、当前局域网；另有CI Run `47047132814` 8/8 Jobs） | TEST_AUTHORIZED / ISOLATED_VERIFIED / REVIEW_B_PASSED_WITH_LIMITATIONS / FIELD_PARTIAL / REVIEW_A_PENDING；生产未授权同步、未修改 | 测试分支 `test/ts-data-02-log-upload-snapshot` 最新文档提交 `a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e`；代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a`；[隔离验证报告与现场记录](https://github.com/shua00/rebackmyphone3test/blob/test/ts-data-02-log-upload-snapshot/docs/TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md) | ZTE单设备已验证HTTP 503保留、真实gzip落盘、clearAfter=false保留、clearAfter=true清理已封存快照并保留新活动日志；Rescue2 0/1时间戳统计不能代表HTTP结果，需单独治理。Redmi Note 8/Redmi 4X、热点/移动数据/VPN切换、真实网络断连、长期增长及A级独立审查仍待完成；高风险日志保留/删除变更不得仅凭B级放行，生产同步需A级审查或用户明确例外决策并另行授权 |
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

1. TS-LC-01/02：隔离并发注册-destroy回归已通过Run `47008816846`（#74）；保留独立审查、真机/OEM验证阻塞，不同步生产。
2. TS-LISTENER-01：Run `46883571471`第二次尝试8/8成功；记录首次失败为Robolectric Maven依赖下载连接重置，不修改业务代码；保留独立审查、真机/OEM验证阻塞。
3. TS-DATA-02隔离候选CI与rename失败/回滚恢复注入完成；最终代码/测试提交 `27d242a5b2c0f29f651f38fbdf6c3b080c730b8a`，Run `47047132814` 8/8 Jobs通过。ZTE A2023BH Android 11已完成单设备局域网日志上传/清理现场验证，详细证据见测试仓库专题报告和事件 `GOV-2026-12-03-011`；其他设备、网络类型、真实中途断连、长期增长及A级独立审查仍待完成。生产代码未修改，不合并、不生产同步。
4. 随后复核TS-NET-02的主/次Listener发现、消息准入与发送降级契约；不得把静态风险直接变成未经验证的修复。
5. 按专题分别记录独立审查阻塞；不得自行合并PR或生产同步。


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

- TS-NET-01统一网络控制面专项计划：[TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md)
- LAN P2P专题技术进度：[LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md)
- TrackingService专题技术进度：[TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md)
- TrackingService风险台账：[TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md)
- 项目文档目录：[README.md](README.md)
- 测试仓库隔离验证与PR链接见第4、5节。详细测试报告留在测试仓库，不复制到生产仓库。

## 9. 事件记录

- TS-NET-01 多端路径协同定位为网络感知增强能力：2026-12-04 事件 `GOV-2026-12-04-021`，见 [治理事件日志](GOVERNANCE_EVENTS/2026-12.md)。

- TS-NET-01 Android报告/Server2字段/Python路径初步追踪：[2026-12-04 TS-NET-01字段级审计](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-020`。
- TS-NET-01 Android↔Python 多端路径信息协同：[2026-12-04 TS-NET-01跨端路径协同审计](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-019`。
- TS-NET-01 Python Dispatcher 与 Pairing Transport 关闭语义：[2026-12-04 TS-NET-01关闭语义审计](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-018`。
- TS-NET-01 异步任务与资源创建/撤销配对审计：[2026-12-04 TS-NET-01资源生命周期审计](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-04-017`。
- 初始建立事件：[2026-12-03 总控建立与职责迁移](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-001`。
- TS-DATA-02 B级多视角反向审查与重试文件名缺陷修复：[2026-12-03 TS-DATA-02 B级审查](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-007`。
- TS-DATA-02 rename失败/回滚故障注入：[2026-12-03 TS-DATA-02 rename rollback tests](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-009`。
- TS-DATA-02 Android真机/OEM现场验证准备：[2026-12-03 TS-DATA-02现场验证计划](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-010`。
- TS-DATA-02 ZTE A2023BH单设备现场验证：[2026-12-03 TS-DATA-02 ZTE现场验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-011`。
- TS-DATA-02真实 FileLogger 写入路径回归补充：[2026-12-03 TS-DATA-02写入路径回归](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-008`。
- 审查机制调整：[2026-12-03 三级审查机制与替代审查边界](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-006`。
- TS-DATA-02隔离候选与CI结果：[2026-12-03 TS-DATA-02隔离验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-004`。
- TS-DATA-02第二轮HTTP故障注入：[2026-12-03 TS-DATA-02 HTTP验证](GOVERNANCE_EVENTS/2026-12.md)，事件ID `GOV-2026-12-03-005`。
