# ZL-03 资源准入与消息构建成本审计（2026-12-23）

> 状态：`SOURCE_AUDIT_COMPLETE / CANDIDATE_PROTOTYPE_PRESENT_NOT_ACCEPTED / TEST_PLAN_FROZEN / PRODUCTION_RUNTIME_UNCHANGED`
>
> 本文是只读审计与测试方案冻结记录，不是代码修复验收卡。没有修改 runtime、tests、workflow、schema 或 build；没有新建分支、创建 PR、合并候选、构建/安装 APK、部署或执行真机测试。

## 1. 固定基线与审计范围

### 1.1 生产权威基线

- Repository：`shua00/rebackmyphone3`
- Branch：`feature/lan-p2p-v2-only`
- 审计时分支 HEAD：`bf6181227002d7939b2ec3bc038a0cec92a5489c`
- `TrackingService.java` Blob：`b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03`
- `LanP2pFragments.java` Blob：`1efd22269dc3bb019c96a884e528949080e5411b`
- `LanChatRetryPolicy.java` Blob：`9b54f461d10ec26678ba4a9c3d1da4b06d501f85`
- `FileLogger.java` Blob：`7cb7dab4206e237b7c1fb2010641b267747cd4bb`
- `FileLoggerTest.java` Blob：`c734fceddd106d74bc19c2df8a4f73a674eeb908`
- 问题总台账 Blob：`c613a6be57c1202677df658ba6dd4bb0d74cd495`

注意：台账 §7.4 中记录的生产 HEAD `07d473bec2afd698d6225eade4e60688dfdd93b1` 已不是本次读取到的当前分支 HEAD。今后以本次固定的 `bf618122...` 为本次审计基线；历史数据仍保留为历史快照，不覆盖。

### 1.2 现有候选仅作为审计证据

- Candidate branch：`test/zl04-target-admission-20261223`
- Candidate HEAD：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`
- Merge base with current production：`6d48010604b84ab0e2e235f703e82c1efdaed69c`
- Compare result：candidate ahead 96 / behind 114，状态 diverged。
- 候选包含 `LanChatTargetBuildAdmission` 原型及相关代码/测试；它不是当前生产分支的直接、低风险补丁。不得因候选 CI 通过就将其视为已进入生产，也不得未经独立基线重建/差异审查而直接合并。

候选相关证据：
- `LanChatTargetBuildAdmission.java` Blob：`48651104225e412f2f5184aff81c00b40c2a5a27`
- `LanChatTargetBuildAdmissionTest.java` Blob：`f499d54e2e4738aaacc1cb80863b49368eebb1d8`
- 候选 `TrackingService.java` Blob：`8cbdcacde88336ca9fa1795754a0195dcf163a38`
- 候选 `LanP2pFragments.java` Blob：`2d8c32a8943edc9a449964c0d6f3e78f6f652ccf`
- 候选 `LanChatRetryPolicy.java` Blob：`d9d23049e2a1c2c969f0911ce261915a48d222df`
- 候选既有 CI：Actions #4228 / Run ID `51243691554`，8/8 jobs success。该 Run 覆盖候选 HEAD 的完整 CI，不等同于本次审计新跑 CI，也不提升目标准入 helper 测试为真实混合目标 E2E。

## 2. 根因与调用链审计

### 2.1 入队前的重复预构建

生产单参数 UI 入口 `sendLocalUdpMessage(String)` 在持久化 Outbox 之前，无条件调用 `buildAuthenticatedLanChatFragmentPackets(...)` 进行准入校验。该调用对短消息也会执行：

1. UTF-8 byte[] 创建；
2. 分片列表/Fragment 对象创建（短消息也会产生一个 fragment）；
3. SHA-256；
4. Base64；
5. 每片 JSON 构建与 HMAC 认证编码。

该结果随后被丢弃。真实发送阶段再根据消息大小构建 `chat.message` 单包或目标专属 `chat.fragment` 包。因此短消息也承担无必要的 fragment/hash/Base64/认证构建；长消息承担完整分片构建的重复成本。该准入校验本应只做 Unicode scalar 校验和精确 UTF-8 字节/分片数边界计算。

候选分支已把该入口改为 `LanP2pFragments.validateMessageBody()`，按字符检查 UTF-8 字节数和 Unicode scalar，不构造 encoded bytes、fragment、Base64、digest 或认证 packet。该改动方向正确，但尚未进入生产权威分支。

### 2.2 固定目标发送阶段：昂贵构建先于最终目标准入

生产 `transmitLocalUdpMessage()` 读取固定收件人快照，并统计所有未 ACK 目标；随后对所有未 ACK 目标执行短包或完整分片包预构建。之后才进入路由选择/绑定、端点可用性、ACK 并发门禁和事务性 `markAttempt()`。

因此以下目标可能先付出完整构建成本，再被最终发送门禁拒绝：
- 没有当前可用 RouteBinding/Endpoint 的目标；
- 当前重试冷却尚未到期的目标；
- 已经被 ACK 但快照状态尚未刷新/发生竞态的目标；
- 自动发送预算已耗尽的目标；
- 路径/Listener Lease 在预构建与实际发送之间失效的目标。

其中前四类应尽可能在昂贵构建前过滤；最后一类属于不可消除的并发窗口，必须保留发送前最终门禁。**预构建准入绝不能替代 `markAttempt()`、RouteBinding、Socket/Listener Lease、generation 的最终复核。**

### 2.3 候选逐目标准入原型的评价

候选在构建前调用 `resolveLanChatTargetRoutes()`，再通过 `LanChatTargetBuildAdmission.buildEligibleTargets()` 按当前路由候选、ACK、attemptCount、lastAttemptEndpoint、lastAttemptAt 和 retry delay 过滤。候选同时保留发送阶段 `markAttempt()` 与 live binding 检查。这一方向符合“先感知/准入，后昂贵工作”的原则。

但当前候选证据仍不足以验收：
- `LanChatTargetBuildAdmissionTest` 主要测试纯 helper。它没有通过真实 `TrackingService.transmitLocalUdpMessage()` 验证混合目标的实际构建次数、实际编码数据报数、SQLite 预算写入和 UDP 发送结果。
- 长消息 helper 测试以回调计数和 `LanP2pFragments.split()` 片数验证；没有统计生产 `buildAuthenticatedLanChatFragmentPackets()` 的实际 JSON/HMAC 编码次数。
- 候选路由解析与 helper 准入对同一目标均可能调用 `store.isTargetAcked()`，形成重复 SQLite 读取；可在后续实现中审查是否能在保持 ACK 竞态安全的前提下合并只读查询。最终 `markAttempt()` 事务门禁必须保留。
- 候选 branch 与当前生产 branch diverged（ahead 96 / behind 114）；当前候选测试结果不可作为直接合并依据。

结论：候选原型是可参考的实现证据，不是生产修复验收。

### 2.4 ACK-window continuation 的完整重建

生产分片 ACK 窗口续发路径在每次收到有效 fragment ACK 后，再次调用 `buildAuthenticatedLanChatFragmentPackets()`，重新 split 全文、计算 SHA-256、Base64 编码并构建全部分片的认证 JSON/HMAC，然后读取 ACK bitmap，仅发送当前 8 片窗口或最后一片 completion probe。

现场证据：
- 目标消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61`：378 片、143 次 ACK-window continuation 完整重建，约 54,054 片重复构建记录。
- 该数据不代表 54,054 个数据报均成功发送；重建与发送必须分开统计。

这仍是候选逐目标准入没有解决的独立重复成本。首轮准入修复不应顺便引入复杂缓存；应先完成无资格目标零构建，再以实际剩余成本决定是否做分片/认证包缓存或按需编码当前窗口。

### 2.5 短包与长包的缓存边界

- 短消息生产 builder 当前把 `created_at_ms` 设置为构建时的 `System.currentTimeMillis()`；同一消息在重试时认证包内容/HMAC 会变化。不能直接缓存并复用旧短包，除非先明确并验证该字段改为稳定的 Outbox 创建时间不会破坏协议/接收端语义。
- 长消息分片 builder 使用 Outbox 稳定的 `createdAtMs`，但每个分片包含 `target_peer_id` 并独立 HMAC；不能把一个 peer 的完整认证 packet bytes 原样复用于另一个 peer。
- 同一 message_id + peer 的长消息分片包在 sender identity、target identity、createdAt、body digest、协议版本和认证密钥版本均稳定时，具备进一步复用的可能；缓存仍须有硬内存上限、TTL/LRU、并发单飞、ACK bitmap 独立性、失效和 Service 生命周期清理。不得把缓存视为默认正确。

## 3. 重试与 Outbox 唤醒审计

生产 `LanChatRetryPolicy` 有 1.5s/4s/指数退避/60s 上限、每目标有限发送预算和 5s 未尝试路由探测上限。Outbox planner 以消息级 `minimumAttempts` 与 `hasUnattemptedRouteTargets` 计算一个全局 wake delay，而不是直接计算每个 target 的最早有效动作。

风险与边界：
- 一个未尝试/无路由目标可能把整条 Outbox 的 wake cadence 拉到 5s 上限以内；
- 每次 wake 会重新扫描 pending messages，并可能重新进入多目标发送准备；候选目标准入可将昂贵构建限制到真正可发送目标，但并未证明无路由目标的周期唤醒成本已消除；
- 混合目标状态下，消息级最小 attempt 与一个布尔 unattempted 标记不能精确表达“Peer A 到期、Peer B 无路由、Peer C 已耗尽”的不同下一动作；
- 网络/Peer/Path 恢复事件必须及时触发对应目标重新评估；不能为减少唤醒而丢失恢复响应，也不能让一个无路由目标拖慢健康目标。

候选分支当前仍保留消息级 `minimumAttempts/hasUnattemptedRouteTargets` 调度模型。它没有完成逐目标最早到期时间与事件驱动唤醒的完整重构。

## 4. FileLogger I/O 放大

生产 `FileLogger.log()` 对每条 INFO/WARN/ERROR：
1. 更新内存快照；
2. 写 Logcat；
3. 向单线程文件执行器提交一个独立任务。

每个文件任务都打开 FileWriter、append、flush、close，并调用 `cleanOldLogs()` 扫描归档日志目录。12/21 CHAT 日志 132,422 行，按当前实现对应约 132,422 次独立文件写任务和目录清理检查（该估算来自实现结构，不是系统调用跟踪实测）。

这是日志量的 I/O 放大器，不是最初产生大量 CHAT 事件的根因。现有 `FileLoggerTest` 只验证行记录编码与内存日志快照，没有验证文件打开/flush/目录扫描次数、队列积压、批量落盘顺序、轮转和保留策略。首轮不得通过降低日志级别或删日志掩盖问题。

## 5. 现场量化证据与解释边界

- 12/21 日志总量：133,535 行、29,043,099 bytes（27.70 MiB）；CHAT 28,940,991 bytes（27.60 MiB），占 99.65%。
- `FRAGMENT_BUILD_COMPLETED`：43,997 次、10,183,270 bytes，占当日全部日志 35.06%。
- `P2P UDP开始发送`：27,390 次、8,134,830 bytes。
- `消息仍待确认并保留本地队列`：27,390 次、4,848,030 bytes。
- `authenticated packet prebuild`：8,821 次、1,105,212 bytes。
- 单条 113,186 字符长消息每次 378 片；12/21 的 43,997 次构建中 43,970 次为 target-prebuild、27 次为 ACK-window continuation。8,741 次发送入口快照显示 5 个待 ACK 目标中只有 1 个有可用端点；另 50 次五个待 ACK 目标均无可用端点。
- 构建 durationMs 为 elapsedRealtime 墙钟耗时，不是 CPU 时间。日志/构建次数证明工作重复和放大，不直接证明 CPU 百分比、电量消耗或 Android“系统安全服务耗电过快”告警因果关系。

## 6. 本批审计结论

| 子项 | 结论 |
|---|---|
| UI 入队前重复预构建 | 生产源码已证实；候选已有低成本 validator 原型，生产未修复 |
| 无路由/未到期/预算耗尽目标预构建 | 生产源码已证实；候选已有逐目标准入原型，但真实服务级反例测试不足 |
| ACK-window continuation 完整重建 | 生产源码已证实；未解决 |
| 稳定消息/目标认证包复用 | 设计可能，但短消息时间戳与 per-peer HMAC 约束需先解决；尚无缓存实现/测试 |
| 混合目标 Outbox 唤醒 | 消息级调度可能被无路由目标拉动；候选仍未完成逐目标调度 |
| FileLogger 文件 I/O 放大 | 源码机制已证实；高频 I/O 次数来自日志行统计推算，缺少运行时系统调用/吞吐测量 |
| CPU/能耗/系统告警因果 | 未测/未证实 |

## 7. 冻结的下一阶段实现与回归门禁

按最小风险顺序分开批次，不合并成一次大改：

### Batch A — 低成本入队校验 + 逐目标构建准入

1. 入队前只做 Unicode scalar、UTF-8 byte count、消息大小与最大分片数验证；短/长消息都不得提前构造 fragment/JSON/HMAC。
2. 在短包/分片昂贵构建前，逐目标检查：固定收件人状态、当前 route/endpoint、ACK 状态、预算剩余、目标重试是否到期。
3. 无路由、未到期、已 ACK、预算耗尽目标构建次数必须为 0。
4. 对资格快照与最终发送分离：最终仍执行事务性 `markAttempt()`、当前 RouteBinding、Socket/Listener Lease、generation 校验。
5. Path A 真实 send failure 必须通过真实生产发送链进入 Path B；禁止测试直接调用 fallback helper 伪造结果。
6. 不实现缓存，不改 FileLogger，不改变协议/数据库 schema，不减少日志。

### Batch A 必须具备的服务级反例测试

- 短消息：1 个可达目标 + 多个无路由目标；真实 TrackingService 发送入口仅为可达目标构建一个短包，其余构建数为 0。
- 长消息：1 个可达目标 + 多个无路由目标；实际认证分片编码仅发生于可达目标，构建计数精确到分片数；无路由目标为 0。
- 已 ACK、预算耗尽、重试未到期目标：真实服务入口构建数为 0，`markAttempt` 不增加。
- ACK 在快照后、构建前到达：不得构建或发送；ACK 在构建后、发送前到达：最终事务门禁拒绝发送且不重复消耗预算。
- Path/Lease 在准入后失效：最终门禁拒绝 UDP；不得用预检查结果授权。
- 网络/Peer/Path 恢复：对应目标重新准入并完成发送，不重置不相关目标预算。
- 混合目标：健康目标能独立发送，离线目标不能阻塞健康目标。
- 对旧生产实现建立红灯证明：至少一个测试必须在旧实现上因无资格目标产生非零构建而失败；新实现同一测试绿灯。不能只测 helper。
- 真实发送成功、ACK 与 Path A→B fallback 的既有门禁回归继续保留。

### Batch B — 逐目标 Outbox 调度

- 为每个未 ACK target 计算状态和 nextEligibleAt；调度下一最早有效事件，不用消息级一个 boolean 把所有目标合并。
- 无路由目标以 Network/Peer/Path 恢复事件优先；若保留探测，必须有明确低频上限和退避，不得 5 秒无意义反复拉起全量 Outbox。
- 预算耗尽目标不参与普通 timer；只有符合策略的真实恢复事件和 cooldown 才重开有限预算。
- 用虚拟时钟/可控 scheduler 测量 60 秒窗口的 wake 次数、扫描行数、无效发送准备次数；证明健康目标不会被离线目标拖慢。

### Batch C — ACK-window 重复构建与安全复用

- 先区分 raw fragment split/digest、target-specific authenticated packet build、实际发送窗口三个计数。
- 评估“每次只编码当前缺失 8 片 + completion probe”与有界 message/peer packet cache。
- 短消息时间戳必须先稳定化或证明不可缓存；per-peer target identity/HMAC 不得跨目标复用。
- 缓存 key 至少绑定 message_id、sender、peer、stable createdAt、body digest、protocol/key version；ACK bitmap 不属于 payload identity。
- 规定内存上限、TTL/LRU、单飞并发、ACK 更新、route 变化、消息终态、Service destroy 时的失效/释放。
- 缓存方案必须用同一测试比较构建次数、编码次数、内存峰值与 ACK/重试正确性；若准入修复后剩余开销已不显著，可以不引入缓存。

### Batch D — FileLogger 独立 I/O 优化

- 先建立可测的 writer seam：文件打开次数、写入次数、flush 次数、目录扫描次数、队列深度、排队时延、写入字节数。
- 评估批量 append/定期 flush 与轮转/清理节流；保留异常保护、日志顺序、跨天轮转、5MiB 文件上限、7天保留及诊断证据。
- 测试日志洪峰下队列有界/可观察，不允许无界内存积压；不能静默丢失必要错误/状态证据。
- 不通过降日志级别、删日志或只看日志文件变小来验收。

## 8. 资源测量口径

CI 首先使用确定性操作计数而非不稳定的墙钟阈值：
- validator calls / UTF-8 bytes scanned；
- fragment split calls / raw fragments produced；
- authenticated JSON/HMAC packet encode calls；
- target build attempts / admitted targets / rejected targets（按原因分类）；
- markAttempt transaction count / successful UDP datagrams；
- Outbox planner wake count / pending rows scanned / target route lookups；
- FileLogger tasks / open / append / flush / directory scan / queue high-water mark / bytes.

墙钟时间与 CPU time 分开报告。Android 设备端 CPU/磁盘/电量必须使用明确设备、OS、APK SHA、运行窗口和系统统计证据；没有这些证据时统一标记 `NOT_MEASURED`。不得从日志 durationMs 或系统弹窗推导电量因果。

## 9. 本批变更与权限边界

- 本审计只读；没有改 runtime/tests/workflow/schema/build。
- 没有创建新分支；继续保留既有候选作为历史/实现参考，但因分叉不能直接合并。
- 没有新 CI Run；候选既有 #4228 仅作候选历史证据。
- 没有构建/安装 APK、部署、真机或 Armbian 操作。
- 生产 runtime 修复、候选重建/移植、PR 合并和设备验证均需按既有授权流程单独执行。

最终状态：`ZL-03_SOURCE_AUDIT_COMPLETE / EXISTING_CANDIDATE_PROTOTYPE_NOT_ACCEPTED / TEST_PLAN_FROZEN / PRODUCTION_FIX_PENDING / CI_NOT_RUN_FOR_THIS_AUDIT / DEVICE_AND_ENERGY_EVIDENCE_PENDING`。


## 10. 经验资产回流

本批审计经验已登记为结构化知识资产：
- FP-DF-002：目标准入前重复构建认证消息包（来源项目内 CONFIRMED；生产修复 pending）。
- DR-DF-003：昂贵工作必须位于资格准入之后，最终门禁仍不可省略（GENERALIZED 候选）。
- TP-DF-003：真实服务路径的昂贵工作准入计数与旧实现红灯（PROPOSED，尚未执行）。
- RA-DF-002：拒绝用完整认证分片包构建器做入队前输入校验。
- 登记位置：docs/ENGINEERING_ASSET_REGISTRY.md §22；索引分别位于 docs/knowledge/。

没有新增设备/OEM现场兼容条目，也没有其他项目采用或独立验证证据。


## 11. Batch A 执行结果

Batch A 已在隔离候选分支完成：`test/zl03-batch-a-20261223`，最终 HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`。旧版 TrackingService 负向对照 #4267 命中 3 个预期失败；候选最终 CI #4273 为 8/8 jobs success。正式验收卡：`docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。

**Batch A 接受范围：**低成本入队 body/envelope 校验、逐目标准入、短/长混合目标 builder 计数、ACK-before-markAttempt 最终事务门禁、Path A→Path B 真实 UDP。生产分支未合并 runtime，未安装 APK、未做真机或能耗测试。

**未完成范围：**Batch B 逐目标 Outbox wake；Batch C ACK-window 完整分片重建/安全复用；Batch D FileLogger 独立 I/O。不得把 Batch A 的通过外推为整个 ZL-03 关闭。

## 12. Batch B 执行结果：逐目标 Outbox deadline 与唤醒所有权

Batch B 在隔离候选分支 test/zl03-batch-b-20261223 完成，最终 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220；基线为 Batch A 候选 bd45f12aa40428142f24af1d430aad684cda1dbb。

**确认的旧问题：**原 scheduleLanChatRetryFromOutbox() 以消息级 minimumAttempts 合成一个 wake，并把无路由目标纳入5秒探测；同一消息内一个目标的等待策略会牵动整个 Outbox。原布尔 wake 标志也不能表达“当前 timer deadline”，即时事件到达时可能留下较晚的旧 timer。

**候选实现：**
1. LanChatOutboxWakePlanner.earliestTargetRetryAtMs() 仅对未 ACK、预算未耗尽、有 fresh route 且实际消耗过 attempt 的目标计算 lastAttemptAt + retryDelay。
2. 无路由目标优先依赖 Network/Peer/Path 事件；另以每 peer 60秒低频 fallback 覆盖首次 peer.ack 丢失。该 fallback 是可靠性兜底，不是主发现机制；不是每5秒全局探测。
3. 用 ScheduledFuture + deadline + generation 管理唯一 Outbox wake；更早 deadline 替换更晚 timer；即时 retry event 取消旧 timer；服务销毁取消 timer 并清空 process-local probe state。
4. 一次计划中按 peer 去重 route lookup；loadPending() 上限从50调整到策略上限200，确保完整有界集合中最早 deadline 不被截断。legacy no-target rows 保留原 message-level fallback。
5. 复用既有 lanChatScheduler，不增加线程、DB schema、wire protocol 或第三方依赖。

**验证：**最终 CI #4284（Run 51275824332）8/8 jobs success；Python 615（1 skipped）、Windows Socket Binding 14（1 skipped）、三节点模拟器 Windows/Ubuntu 各57、Rescue2参考模型各15；Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false success。Artifact 17638971267，838,129 bytes。虚拟时间测试覆盖60秒窗口内一次 fallback、下一次 deadline 120秒；fresh route 会抑制 probe。

**成本：**相对 Batch A 候选7 files，+292/-48；生产 Java +184/-33，测试 +108/-15。接收测试把 Path A→B loopback 的 socket timeout 从2.5秒放宽到8秒，断言不变，仅消除过短等待窗口导致的 CI 偶发超时。

**证据限制：**当前是 E2 planner/virtual-time policy + source contract + full CI。没有 Android Service 实际 wall-clock timer 的可控调度集成测试，因此不能声称真实运行时60秒 wake次数或扫描行数已经测量。没有 E4/E5、真机、CPU/能耗测量；60秒是策略值，不是实测能耗收益。候选未合并/部署/安装。Batch C ACK-window rebuild/cache 与 Batch D FileLogger I/O 仍待完成。

## 13. Batch C 执行结果：ACK-window target-specific packet reuse

Batch C在隔离候选分支 test/zl03-batch-c-20261223完成，最终HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434；基线为Batch B候选 bacdec84dbf61071a044c6dcdbada4ec2dd6d220。

**确认问题：** ACK-window continuation每次收到有效分片ACK后调用完整fragment builder；即使只发送当前8片窗口，也重新对全文split、SHA-256、Base64，并生成所有分片的JSON/HMAC包。此前现场日志单条378片消息记录143次ACK-window continuation完整重建，累计约54,054片构建记录。

**候选实现：**
1. 新增 LanChatFragmentPacketCache，包装既有authenticated fragment builder；初次按目标构建后保存完整packet set，后续ACK-window continuation通过相同builder入口命中缓存。
2. Cache identity为 messageId × peerId；命中同时校验senderPeerId、targetPeerId、messageId、body、createdAtMs。target_peer_id参与packet认证，不允许跨peer复用字节。
3. 仅缓存完整且有效的encoded packet list；每个packet仍在初次构建时执行UDP datagram上限校验。
4. 内存限制：最多8项、4MiB估算保留量（编码包+body字符+列表引用），30分钟TTL、LRU；无定时器/后台清理线程；只在缓存访问时清理过期项。
5. Service销毁时清空进程内缓存。进程重启、过期、淘汰或key内容不一致时安全重建；Outbox body/createdAt和durable ACK bitmap保持权威，不增加DB schema。

**验证：**最终CI #4288（Run 51280081514）8/8 jobs success；Python615（1 skipped）、Windows Socket Binding14（1 skipped）、三节点模拟器Win/Ubuntu各57、Rescue2参考模型Win/Ubuntu各15；Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false success。Artifact17638734583，842,497 bytes。新增缓存策略5项单测；真实TrackingService packet builder集成测试验证同peer同key返回同一packet list、cache miss次数为1，另一peer独立构建并可通过HMAC decode验证target_peer_id；Python source contract验证ACK continuation仍通过统一builder入口。

**成本：**相对Batch B候选5 files，+292/-4；生产Java+143/-2，测试/契约+149/-2。无DB schema、wire fields、依赖、新线程或timer。

**证据限制：**本批未执行真实ACK ingress→continuation→UDP发送的E3重复ACK流程测试；cache命中测试直接调用真实TrackingService packet builder，源码契约确认continuation使用同一入口。没有E4/E5、真机、CPU/能耗实测。若原日志中的143次continuation全部命中同一cache entry，理论上可避免143次完整重建（约54,054片重新生成）；该值是机制推导，不是本轮测量。缓存TTL/容量/Service重启会触发安全重建。

## 14. Batch D：FileLogger批量I/O与保留清理节流

Batch D候选 `test/zl03-batch-d-20261223` HEAD `41af6b6f623171ed8ae487c341f566802aff999b`，基于生产HEAD `bd3ff1653e36e8661e55796d92b4b9e4df7754b5`。

**旧路径：** 每条log()调用创建一条executor任务；任务独立打开当前日志文件、append一行、flush、close，再调用cleanOldLogs扫描目录。12/21有132,422条CHAT行，旧实现对每条记录走同一I/O/cleanup代码路径；该值不是底层磁盘syscall实测。

**候选实现：**
1. 原有单线程writer改用ScheduledExecutorService执行一次性100ms合并调度，不新增线程/周期轮询。
2. log()立即更新Logcat与50条memory snapshot；在同一锁内串行化入队顺序。入队仅保存String和估算保留内存，不在调用线程执行UTF-8编码。
3. pending queue上限2048条/1MiB估算保留内存；每批最多64条/约64KiB估算保留内存。writer线程完成UTF-8行编码、FIFO append、一次flush和close；发生5MiB轮转时按文件段关闭/归档/重开。
4. 队列满时drop-oldest，oversized单条记录拒绝入文件队列；两者均累计计数，后续drain写出overflow marker。Logcat和memory snapshot仍保留调用记录。此为有界资源保护，可能牺牲过载时部分文件历史，必须在性能结论中披露。
5. retention首次成功batch执行，之后每进程每24h至多扫描一次；无清理线程/定时器。进程重启后首次成功batch重新检查。
6. 保留5MiB单文件预算、跨天轮转、唯一归档名、7天archive retention、归档失败保留原文件、INFO/WARN/ERROR和DEBUG分流语义。

**测试：** FileLoggerTest覆盖编码、3行批量单open/单flush/FIFO、异步queue drain顺序、24h清理节流、过期/近期archive保留、跨天归档、5MiB size rotation、记录数/估算内存队列上限与overflow marker、archive rename失败保留源文件、peer challenge failure memory snapshot。最终CI  #4298 8/8成功；Python613/1 skipped、Windows Socket Binding14/1 skipped、三节点各57、Rescue2模型各15、Android unit/debug/slim release成功。Artifact17643604350（833,346 bytes）。

**成本：** 4 files，+504/-63；生产FileLogger+289/-60；FileLogger tests+202/-2；DiagnosticExecutor test synchronization +12/-1；workflow+1。

**限制：** 未实测真机open/flush/目录scan次数、I/O bytes、CPU/电量、队列overflow发生频率；未做E4/E5。100ms缓冲会使进程突然终止时最多一小段pending logs未落盘；批量写失败不重试以避免部分append重复。没有生产runtime merge/install。正式验收见 `docs/repair-reviews/ZL-03_BATCH_D_ACCEPTANCE_REVIEW_20261223.md`。
