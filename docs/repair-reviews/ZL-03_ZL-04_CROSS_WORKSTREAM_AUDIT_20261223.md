# ZL-03 ↔ ZL-04/ZL-05 跨工作线语义审计（2026-12-23）

> 状态：CROSS_WORKSTREAM_SOURCE_AUDIT_COMPLETE / INTEGRATION_NOT_ACCEPTED / TEST_PLAN_FROZEN / PRODUCTION_RUNTIME_UNCHANGED
>
> 本报告是只读源码、测试和 CI 证据审计。未修改 runtime/tests/workflow/schema/build；未创建或重置分支；未修改 PR；未合并候选；未安装 APK、部署或执行真机/Armbian 操作。

## 1. 审计目标与固定对象

本批回答三个问题：ZL-03 是否以 ZL-04 为代码基线；ZL-03 A–D 与 ZL-04/ZL-05 的重叠、冲突和缺失项是什么；如果继续集成，哪些语义应保留、替换或组合，哪些测试仍不足。

### 1.1 当前候选与共同祖先

| 项目 | 分支 | HEAD |
|---|---|---|
| ZL-03 A–D 集成 | integration/zl03-a-d-20261223 | 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1 |
| ZL-04/ZL-05 | test/zl04-target-admission-20261223 | 14f3dd92d99b4b6301adcab68182b6971db0b6a9 |

- 两条分支当前 compare merge-base：6d48010604b84ab0e2e235f703e82c1efdaed69c。
- compare 状态 diverged；以 ZL-04 为 base、ZL-03 为 head，ZL-03 ahead 199、behind 96。
- 因此 ZL-03 不是在 ZL-04 完成版上继续开发；两者是从共同历史分叉的并行工作线。文件名相同或 helper 逻辑相似，不构成父子关系。
- ZL-03 历史记录中的初始/实施基线（如 07d473...、99b4010...）是其批次形成过程中的基线标识；本次跨分支 compare 的 merge-base 应以完整 SHA 6d480106... 为准，不要混用。
- ZL-03 集成 PR #17 仍为 Draft/未合并；ZL-04/ZL-05 当前没有生产合并授权。

### 1.2 当前 compare 的文件范围

ZL-03 相对 ZL-04 compare 共 45 个文件，+5,892/-256：

| 范围 | 文件数 | additions | deletions |
|---|---:|---:|---:|
| Android runtime（app/src/main） | 9 | 1,019 | 207 |
| Android/Python tests（app/src/test、tests） | 13 | 1,319 | 43 |
| docs | 22 | 3,552 | 6 |
| workflow | 1 | 2 | 0 |

重点运行时代码差异：
- TrackingService.java：+321/-122；
- FileLogger.java：+289/-60；
- 新增 LanChatFragmentPacketCache.java；
- 新增 LanChatOutboxWakePlanner.java；
- LanChatRetryPolicy.java 增加低频路由探测策略；
- LanChatStore.java 的 pending 查询上限变化；
- LanP2pProtocol.java 增加最大分片 envelope 预检和显式 datagram-too-large 异常。

## 2. CI 证据（精确绑定候选 HEAD）

| 工作线 | Run | Run ID | tested HEAD | 结果 |
|---|---:|---|---|---|
| ZL-03 A–D integration | #4299 | 51297326082 | 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1 | 8/8 jobs success |
| ZL-04/ZL-05 | #4228 | 51243691554 | 14f3dd92d99b4b6301adcab68182b6971db0b6a9 | 8/8 jobs success |

两轮均核对到 8 个 job 全部 completed/success，覆盖 Python、Windows socket binding、Windows/Ubuntu 三节点模拟器、Windows/Ubuntu Rescue2 诊断参考模型、Android 变更检测和 build。测试套件内存在已登记的 skipped test；这不改变 job 终态，但不能描述成所有测试 case 均执行。

CI 证明各自候选的自动化组合，不证明两分支合并后的语义正确，不证明真实 Android 设备网络、E4/E5、现场 ACK 闭环、实际磁盘 I/O、CPU 或能耗。

## 3. 关键语义对照

### 3.1 UI 入队前校验与协议 envelope

**共同点**
- 两边的 UI 入口都使用 LanP2pFragments.validateMessageBody() 做 Unicode scalar、UTF-8 字节数和消息/分片上限验证。
- 不再在入队前调用完整 fragment builder 执行 split、SHA-256、Base64、JSON/HMAC；这是正确的低成本校验方向。

**ZL-03 独有增强**
- LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(senderPeerId, messageId) 在入队前计算最大分片 JSON envelope 的保守上界。
- 用最长合法 peer ID budget probe 预检，避免消息已经落账后才发现某个目标 ID 令认证 datagram 超过 UDP 上限。
- 增加 DatagramTooLargeException，使“数据报超过上限”可被明确分类。

**审计结论**
- 应保留 ZL-03 的 worst-case envelope preflight；ZL-04 当前只有 body validator，没有该上界预检。
- 需要保留测试：最长合法 sender/target ID、引号/反斜线/控制字符、最大 message ID、最大分片数和 1200-byte 边界；证明预检不构建 fragment/HMAC，也不误拒绝实际协议允许的消息。

### 3.2 逐目标构建准入

- 两边的 LanChatTargetBuildAdmission.buildEligibleTargets() 核心资格判断相同：必须有 route endpoint；目标未 ACK；SQLite ACK 复核未确认；attempt 预算未耗尽；当前 endpoint 与上次 attempt endpoint 相同则必须满足 retry delay。
- 两边均明确：这是 advisory build gate；真正发送仍必须通过事务性 markAttempt()、RouteBinding、Socket/Listener Lease 和 generation 最终门禁。
- ZL-03 增加 BuildObserver 测试观察钩子，可按 peer 统计 short/fragment builder 调用；ZL-04 helper 没有该钩子。
- ZL-03 的 TrackingServiceLanFallbackIntegrationTest 已覆盖混合目标 short/long 场景：可达目标进入 builder；无路由、ACKed、backoff、预算耗尽目标不进入 builder；并验证 Path A→B 的实际 UDP dispatch。ZL-04 有纯 helper 测试和 fallback service test，但没有同等完整的混合目标 builder 计数覆盖。

**审计结论**
- 准入算法本身可复用；应把 ZL-03 的服务级混合目标计数测试带入后续整合。
- BuildObserver 是测试能力，不应被误认为生产运行时诊断计数；如果保留生产类中的 hook，需确保默认 null 时不分配对象、不启动线程、不改变策略。

### 3.3 Route snapshot、目标集合与 ACK wait set

**共同点**
- 两边先解析 route candidate snapshot，再执行目标构建准入。
- 发送阶段的 pendingChatAckPeers 和 CountDownLatch 只覆盖本轮 build-admitted peers；build-admitted 不代表可达成功。
- ACK ingress 都重新读取当前 latch/expected set，持久化 ACK 通过 target dispatch gate；首发现广播 ACK 仍受 message-scoped discovery window 约束，不会自动变成 reusable peer route。
- Fragment ACK 只确认分片接收/持久化，不等于最终 message chat.ack。

**差异：ACK grace 后的 route refresh 条件**
- ZL-03：hadUdpDispatchAttempt || routeCandidatePeerCount == 0。
- ZL-04：hadUdpDispatchAttempt || buildAdmittedPeerCount == 0。

当 route candidate 存在，但所有目标都因 retry backoff/预算/ACK 状态而未进入 builder 时，ZL-04 仍可能设置 route-refresh pending；ZL-03 识别“有 route candidate 但本轮没有 build admission”，不会仅因 build-admitted=0 而刷新路由。

**审计结论**
- ZL-03 的 route-candidate 语义更精确，更符合“backoff 不是网络恢复证据”及减少无效探测的原则。
- 整合后应保留独立计数：routeCandidates、buildAdmitted、actual UDP attempts、ACKed；不能用一个数量替代另一个。
- 增加测试：有 route candidate、但全部目标在 backoff 时，不触发额外 route discovery；真实发送失败或确实无 route 时，仍可按 cooldown/策略请求有界刷新。

### 3.4 Outbox retry deadline 与唤醒所有权（重要冲突）

**ZL-04 当前实现**
- scheduleLanChatRetryFromOutbox() 以消息级 minimumAttempts 和 hasUnattemptedRouteTargets 合成一个 wake delay。
- UNATTEMPTED_ROUTE_PROBE_MAX_DELAY_MS = 5,000；当消息级 retryAttempts 为 0 且存在未尝试目标时，可能以最多 5 秒的间隔重新唤醒 Outbox。
- 使用 lanChatRetryWakeScheduled 布尔量防止重复排程；该布尔量不保存 timer 的具体 deadline，也不能像 deadline owner 一样替换更晚 timer。
- 混合目标由消息级 retryAttempts 汇总，不能精确表达 Peer A 已到期、Peer B 无 route、Peer C backoff/exhausted 的不同下一动作。

**ZL-03 Batch B 实现**
- 新增 LanChatOutboxWakePlanner，按每个 target 的 lastAttemptAtMs + retryDelayAfterAttemptMs() 计算最早有效 deadline；只有未 ACK、预算未耗尽且 peer route fresh 的目标参与 target retry deadline。
- 无 route 目标优先依赖 Network/Peer/Path 恢复事件；额外保留每 peer 60 秒低频 fallback，覆盖首次 peer.ack 丢失。
- 使用唯一 ScheduledFuture、具体 deadline 和 generation；更早 deadline 替换较晚 timer，即时恢复事件取消旧 timer，stale callback 不能清理新 timer。
- 复用既有 scheduler，不新增常驻线程或周期 polling worker。
- LanChatStore.loadPending() 的 SQL limit 从硬上限 50 改为策略上限 200；否则 planner 请求 200 也只能看到前 50 条，可能漏掉后续更早的目标 deadline。

**审计结论**
- 两套 scheduler 不应并存。建议保留 ZL-03 的 per-target deadline + single owned timer + generation 机制；保留事件优先、低频 fallback 的边界。
- 不能把 ZL-04 的 5 秒全局唤醒作为主机制。5 秒值是策略上限，不是设备测量；实际唤醒/扫描次数尚未在 Android Service controlled scheduler 中测量。
- loadPending() 的 50/200 上限差异必须一起处理，否则仅移植 planner 仍会产生不完整扫描。
- 必须补 Service 级可控 scheduler 测试，验证 deadline 替换、即时事件取消、stale callback、单 timer、无路由低频 fallback、200 条 pending 完整性，以及一个离线 peer 不拖慢健康 peer。

### 3.5 Fragment packet cache

- ZL-03 新增 LanChatFragmentPacketCache；ZL-04 当前没有该类。
- Key 为 messageId + targetPeerId；命中复核 sender、target、message ID、body、createdAt 和 TTL。
- 每个 peer 的 packet bytes 独立 HMAC；不同 peer 不共享认证 packet。
- 上限 8 entries / 4 MiB estimated retained bytes；30 分钟 TTL、LRU；只在访问时淘汰，无定时器；Service destroy 清空。
- 缓存只包裹长消息 fragment builder；短消息的 created_at_ms 仍按构建时刻变化，不应直接缓存短包。
- ZL-03 已有 cache policy 单测及真实 TrackingService builder/HMAC decode 测试：同 peer 同 identity 复用，不同 peer 独立构建。
- 尚无完整真实 ACK ingress → continuation → UDP 发送的 E3 重复 ACK/fragment 窗口闭环测试；因此不能把缓存正确性扩大为现场端到端验收。

**审计结论**
- 缓存身份/隔离/容量设计可作为移植基础；必须补 TTL、LRU、identity mismatch、Service destroy、并发/重复调用、eviction 和实际 ACK-window continuation 测试。
- 缓存淘汰只应导致安全重建；ACK bitmap 与 packet identity 分离；不能跨 peer 复用 target-specific HMAC bytes。

### 3.6 Path/Lease/generation 最终发送门禁与 Path A→B

- 两边均保留 dispatchLanChatTargetPacket() → target datagram dispatcher → sendLanUdpPacket() → LanChatPathDatagramSender 的最终发送路径；仍需校验 target pending 状态、RouteBinding、Listener Lease、socket 和 generation。
- 两边在 primary UDP send 抛出异常后都尝试 tryLanChatFallbackDispatch()；备用路径必须是当前有效、独立认证的 RouteBinding/Lease，且每个 endpoint 都通过持久化 markAttempt()。
- 组织差异：ZL-03 在发送循环 catch 内直接调用 fallback；ZL-04 抽出 handleLanChatPrimaryDispatchFailure()，正常发送和 fault-injection test 复用同一处理入口。
- ZL-03 的混合目标 short/long service integration test 用实际 TrackingService 入口、真实 UDP socket 和 loopback receiver 验证 Path A send failure → Path B dispatch；路径身份/网络由 Robolectric/测试 fixture 合成，不是物理 LAN。
- ZL-04 的显式 handler seam 应保留，避免回归测试绕开生产失败决策；整合时不得同时保留两套 fallback 调用，防止同一次异常重复 charge attempt。

**审计结论**
- 保留 ZL-04 的 handler seam，保持 ZL-03 的真实 Service send-entry、混合目标和 long-fragment Path A→B 测试。
- 发送成功只记录 successful endpoint，不可把 UDP send 成功当成最终 authenticated chat.ack；测试必须继续断言 Outbox target 未被错误 ACK。

### 3.7 FileLogger（ZL-03 Batch D）

- ZL-04 仍为逐条单线程任务：每条 log 独立 open/append/flush/close，并执行目录清理。
- ZL-03 改为现有单线程 writer 上的 100ms one-shot coalescing、有界 FIFO pending queue、每批最多 64 条/约 64KiB estimated retained memory；正常批次一次 open/flush/close；清理每进程首次成功 batch 执行，之后每 24 小时至多一次。
- Queue 上限 2,048 条或 1MiB estimated retained memory；过载时丢弃最旧的待写文件记录并累计 overflow marker；Logcat 与 50 条 memory snapshot 仍即时更新。
- 保留 5MiB 文件轮转、跨天归档、7 天归档保留、archive rename 失败保留源文件。
- FileLogger 公共调用面（log、logD、getMemoryLogs）与 TrackingService 的使用保持兼容，和 ZL-04 listener/ACK 改动没有直接运行时耦合。
- 已记录的 trade-off：100ms 缓冲中的日志在进程异常终止时可能未落盘；队列过载会丢最旧的文件记录并留下 marker；文件写入失败不重试，避免部分 append 后重试产生重复。设备真实 I/O、CPU、能耗和现场 queue overflow 频率均未测。

**审计结论**
- D 在代码依赖上相对独立，可单独移植；但不能把 CI 文件系统测试说成现场 I/O/能耗收益。
- 后续必须明确接受上述 buffer/overflow/write-failure trade-off；若关键诊断事件必须保证落盘，需要另行设计可验证的持久化/优先级机制，不应悄悄声称当前 writer 不丢日志。

## 4. #4029 现场问题与 ZL-03 的准确关系

- #4029 现场问题是 ZL-03 的问题来源/量化证据之一，不是 ZL-03 或 ZL-04 的代码祖先。
- 现场长消息约 113,186 字节、378 个分片；现场日志显示大量 fragment build 和 ACK-window continuation 重建。ZL-03 Batch A 针对入队/目标准入前无效构建，Batch B 针对 Outbox wake，Batch C 针对 ACK-window 重建，Batch D 针对日志文件 I/O 放大。
- ZL-03 资源审计记录 378 片、143 次 ACK-window continuation，约 54,054 片重复构建记录；这表示重复构建量，不代表同等数量的数据报成功发送。
- 现场 PHONE-ISSUE-0001 的端到端根因仍 UNKNOWN；ZTE 是否收到最终 ACK、发送端 Outbox 是否进入终态未闭环。ZL-03 CI 通过不代表 #4029 现场问题已解决。
- 不要把现场标识 #4029 与 INIT-04 的 Actions Run #4029 混为一谈；ZL-03 A–D 集成 CI 是 #4299，ZL-04/ZL-05 候选 CI 是 #4228。

## 5. 冲突/缺失/组合决策矩阵

| 子系统 | ZL-03 | ZL-04/ZL-05 | 后续整合原则 |
|---|---|---|---|
| 入队 body validation | 有 | 有 | 保留共同低成本 validator |
| Worst-case fragment envelope | 有 | 缺 | 移植 ZL-03 |
| Target build admission | 有 | 有，核心逻辑相同 | 保留同一 helper；带入 ZL-03 service-level mixed-target tests |
| Build observer | 有 | 缺 | 仅作为受控测试 seam |
| Route refresh criterion | routeCandidateCount | buildAdmittedCount | 采用更精确的 ZL-03 语义并补回归 |
| Outbox scheduler | per-target deadline + generation timer | message-level minAttempts + bool + 5s cap | 单一调度器，采用 ZL-03 机制 |
| Pending query cap | 200 | store SQL hard cap 50 | 与 policy 统一到 200，并测 51–200 条 |
| Fragment packet cache | 有界 per-message/per-peer cache | 缺 | 移植并补 ACK ingress→continuation E3 |
| Primary failure handler | catch 内联 | 显式 handler seam | 保留 ZL-04 seam，禁止双重 fallback |
| Path/Lease/generation final gate | 保留 | 保留 | 不削弱；真实 Path A→B 回归 |
| FileLogger | Batch D 批量 I/O | 旧逐条 I/O | D 可独立移植；接受并记录丢日志边界 |
| 现场 E4/E5 | 未完成 | 未完成 | 不得由 CI 推断现场完成 |

## 6. 下一阶段实施建议（本报告不授权执行）

若用户批准进入代码集成，优先复用现有 ZL-04/ZL-05 候选分支作为承载，不新建分支；理由是该候选包含 ZL-05B-10/11/12 的 Listener、真实 UDP ACK、blocking idle receive 和双 TrackingService 会话验证。按以下顺序小批移植，不 cherry-pick/merge PR #17 整包：

1. **B1：调度统一** — 引入 ZL-03 per-target planner、single owned deadline/generation timer、60s per-peer fallback；统一 loadPending 上限；保留 ZL-04 的恢复事件与 peer-scoped retry 语义。
2. **B2：ACK refresh 精确化** — route candidate/build admitted/actual dispatch 三种计数分开；避免仅因 build admitted=0 就触发 route refresh。
3. **B3：缓存和协议预检** — 移植 worst-case envelope validator 与 bounded fragment packet cache；补完整 identity/TTL/LRU/eviction/Service destroy 测试及 ACK ingress→continuation→UDP E3。
4. **B4：Service-level 混合目标与 Path A→B 回归** — 保留 ZL-04 primary failure handler seam，移植 ZL-03 mixed short/long target build observer tests；验证 ACK-before-markAttempt、预算/backoff、final ACK 和 attempt 记账。
5. **B5：FileLogger 独立移植** — 保留 D 的有界批量 I/O 测试；明确记录 process-kill buffer loss、overflow drop 和 write-failure no-retry trade-off。
6. 每批完整 CI 跟到所有 jobs 终态；失败必须修复并重测；测试 SHA、branch HEAD、Artifact 和验收卡分开登记。CI 完成后再判断是否需要 E4/E5 现场复验。

## 7. 本批结论与边界

- **代码关系：** ZL-03 与 ZL-04/ZL-05 为并行分叉，不是父子候选。
- **可组合部分：** ZL-03 目标准入、逐目标调度、分片缓存、FileLogger 优化，与 ZL-04 Listener/ACK/Path lifecycle 可以组合，但必须按上述语义门禁整合。
- **主要冲突：** Outbox scheduler（5s message-level vs 60s per-peer/per-target）、timer ownership、ACK grace route-refresh 判定、pending query 50 vs 200。
- **生产决策：** 不合并 PR #17，不整体 cherry-pick；PR #17 保持 Draft。没有生产 runtime 修改或生产同步授权。
- **证据边界：** 两个候选各自 CI 8/8；ZL-03 有 Service-level real UDP loopback 测试，但没有物理 LAN/设备验证；CPU、磁盘 I/O 和能耗未测；#4029 现场最终 ACK/Outbox 终态仍 pending。
- **本批变更：** 只读审计；后续仅更新生产权威 Markdown 治理记录。

最终状态：CROSS_WORKSTREAM_SOURCE_AUDIT_COMPLETE / INTEGRATION_NOT_ACCEPTED / TEST_PLAN_FROZEN / PRODUCTION_RUNTIME_UNCHANGED。


## 8. B1 实施结果（用户批准后，2026-12-23）

B1 已在现有候选分支 `test/zl04-target-admission-20261223` 完成，最终 HEAD `402375538350ebd643d01e9cee5b1c829a902f3c`，相对起点 `14f3dd92d99b4b6301adcab68182b6971db0b6a9` ahead 9 / behind 0，9 files，+386/-44。完整实施、测试和 CI 证据见 `docs/repair-reviews/ZL04_B1_OUTBOX_SCHEDULER_IMPLEMENTATION_20261223.md`。

最终 Actions Run #4308 / `51309884662` 在精确 tested SHA 上 8/8 jobs completed/success；Python 616 tests / 1 skipped；Android `testDebugUnitTest`、Debug build、Release build 成功。Android build 首次出现一次双 Service UDP session receive timeout，重跑同一 SHA 的失败 build job 后成功；作为间歇性测试观察项保留。

B1 已完成 per-target deadline、single generation-owned timer、60s per-peer route fallback、真实 directed challenge dispatch cooldown、global/peer recovery 例外、1.5s bounded continuation 和 pending SQL limit 200。未修改生产 runtime；候选未合并、未创建 PR、未安装 APK、未做 E4/E5 设备验收。下一批为 B2 ACK route-refresh 语义审计/修复。


## 9. B2 ACK grace route-refresh 实施结果（2026-12-23）

B2 已在原候选分支完成，HEAD `db111737b6f1aa24dac2eb1502bea6c2aa33bfb3`；相对 B2 起点 `402375538350ebd643d01e9cee5b1c829a902f3c` ahead 9 / behind 0，5 files，+116/-21。新增独立 `LanChatAckGraceRouteRefreshPolicy`，把 routeCandidates、buildAdmitted、actual UDP attempts 和 durable ACK 分开。存在 route candidate 但目标因 retry backoff 未获 build admission 时，不再触发 subnet discovery；没有候选或真实 UDP attempt 后缺 ACK 才允许受限 refresh。空目标 discovery-window、all-ACK、冷却与最终 Path/Lease/send gate 保持独立。

最终 CI Run #4317 / `51312704341`，精确 SHA，8/8 jobs success；Python 616 / 1 skipped；Windows/Ubuntu 模拟器、Rescue2 reference model、Android unit/debug/release 均通过。Artifact `17654032176`，843,181 bytes，未安装。Run #4312 的旧静态契约失败 3 failures / 2 errors 已通过更新测试语义修复；最终 Run #4317 绿灯。

候选-only，无 PR/merge/cherry-pick/生产 runtime 修改，无设备 E4/E5 验收。#4029 最终 ACK/Outbox terminal state 仍 pending；B1 双 Service UDP receive timeout 仍为间歇性 CI 观察项。下一批 B3 fragment cache / protocol preflight。


## 10. B3 fragment payload cache / protocol preflight 实施结果（2026-12-23）

B3 在原候选分支完成，HEAD e02b90751a1e1c5ae9196bbed38303411ae51c51；相对 B2 base db111737b6f1aa24dac2eb1502bea6c2aa33bfb3 ahead 21 / behind 0，8 files，+383/-18。新增 UTF-8 protocol preflight、immutable message-scoped PreparedMessage 与有界惰性 LRU cache（4 entries / 768 KiB / 2min）。跨目标与 ACK window 复用 UTF-8/SHA/Base64 fragments；目标专属 JSON/HMAC datagram 独立构建。没有 timer、polling worker 或扫描；Service teardown close。

接收端既有 durable fragment cache bounds 经补测：32 sessions / 2 MiB / 30min TTL；惰性清理与 session cascade；相同 fragment duplicate 幂等、冲突 index reject；Inbox commit 前不发 final ACK。

最终 CI Run #4338 / 51315686128，精确 final SHA，8/8 jobs success；Python 617 / 1 skipped；Windows/Ubuntu simulator、Rescue2 model、socket binding、Android unit/debug/release 均通过。Artifact 17656255228，846,106 bytes，SHA256 c526f96eb123102be9afc1f2f9df25f2655206752a1746184c645e7911b6ca45，未安装。Run #4329 2 failures、Run #4336 1 failure 均为旧静态契约的边界/调用层级断言，修正后 Run #4338 全绿。

一次测试文件创建遗漏 branch 参数短暂落入 main，随即删除并确认当前树无残留；详见 B3 专项报告。候选-only，无 PR/merge/cherry-pick/生产 runtime 修改/安装部署/设备验收。#4029 最终 ACK/Outbox terminal state、E4/E5 仍 pending；B1 UDP timeout 观察项保留。下一批 B4 mixed-target / Path-A→Path-B 集成回归。


## 11. B4 Service mixed-target / Path-A→Path-B 集成回归结果（2026-12-23）

B4 已按既定顺序在 ZL-04/ZL-05 承载候选完成；正式报告：`docs/repair-reviews/ZL04_B4_MIXED_TARGET_PATH_A_TO_B_INTEGRATION_20261223.md`。

- Candidate base e02b90751a1e1c5ae9196bbed38303411ae51c51；final/tested SHA c43d193b634794f2388739be128c7a3ff96a2cec；1 test file，+67/-0；production runtime 0 files。
- 新增混合目标 Service integration：同一 Outbox message 中一个目标已 ACK、一个目标有 Path A/Path B route、一个目标无 route 且处于 retry backoff。通过 TrackingService 两参数发送入口执行，Path A socket send 失败进入显式 `handleLanChatPrimaryDispatchFailure()`，Path B 通过真实 UDP loopback 接收。
- 结果断言：ACKed peer attempt=0；活动 peer 两个 distinct endpoint attempts=2；无路由/backoff peer attempt 保持1；UDP send 不产生 final ACK；Outbox 不提前 all-acked；Path B Listener Lease current。
- 与 B4 组合的既有测试还覆盖 dispatcher real UDP fallback、旧 DispatchContext 不能借用 replacement Lease、Path Generation 递增、ACK-before-dispatch 和不同 peer 并发。
- 最终 CI Run #4339 / 51317986843，精确 tested SHA，8/8 success；Python 617/1 skipped；Android unit/debug/release slim、Windows/Ubuntu simulator、Rescue2 reference model、Windows socket binding 均通过；Artifact 17654444647 / 845,883 bytes，未安装。
- 本批只新增测试，不修改生产实现；未引入线程/timer/polling/扫描/schema/wire change。Robolectric synthetic paths + loopback UDP 不是 physical LAN/device acceptance。
- #4029 final ACK/Outbox terminal state、E4/E5、现场 CPU/energy 仍 pending；B1 双 Service UDP receive timeout 保留为观察项。
- 不创建 PR、不合并 ZL-03 整包、不 cherry-pick、不同步 production runtime。下一阶段先审查 B1–B4 累计候选与项目原则，再决定补测或后续工作。

**状态：** B4_SERVICE_MIXED_TARGET_INTEGRATION_TESTED / CANDIDATE_ONLY / FINAL_CI_GREEN / DEVICE_ACCEPTANCE_PENDING。


## 12. B1–B4 累计候选复核结果（2026-12-23）

累计审计专项报告：`docs/repair-reviews/ZL04_B1_B4_COMBINED_AUDIT_20261223.md`。

候选 HEAD `c43d193b634794f2388739be128c7a3ff96a2cec`；B1 baseline `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；ahead 40 / behind 0；18 files，+952/-83。最终累计 Run #4339 精确 SHA 8/8 success。

- B1 per-target deadline / generation timer 与 B2 route candidate 判定组合没有发现已证实冲突；B1 Service-level controlled scheduler integration 仍缺。
- B3 message-scoped payload cache 保留身份/TTL/LRU/close 边界，但没有复用最终 target-specific JSON/HMAC bytes。
- `scheduleLanChatFragmentWindowAdvance()` 每次 continuation 仍调用 `buildAuthenticatedLanChatFragmentPackets()`；该 builder 遍历全部 fragments 重建 packet envelopes，再由 ACK bitmap 选最多 8 片。重复成本仍是 O(total fragments) 每 window。
- B4 Service mixed-target short-message Path A→B 通过；helper-level long-message builder admission 测试存在，但缺 Service-level long-fragment mixed-target、ACK-window continuation 与 final ACK/Outbox terminal 完整闭环。
- pending SQL 75-row test 越过旧 50 cap，但 200/201 boundary 未测；`activePeers` 无用集合仍存在。

**决策：** 不进入 B5 FileLogger；先做 B3.1，比较 bounded per-peer packet cache 与按需 window builder，补 Service-level long-message E2E、B1 scheduler integration 和 SQL boundary。保留 ZL-04 的 handler seam 与 Path/Lease/generation final gate，不允许跨 peer HMAC 复用。现场 #4029/E4/E5 不因 CI 绿灯关闭。


## 13. B3.1 方案 A/B 对照评估（2026-12-23）

专项报告：`docs/repair-reviews/ZL04_B3_1_WINDOW_BUILDER_DESIGN_EVALUATION_20261223.md`。

ZL-03 Batch C 已有方案 A `LanChatFragmentPacketCache`，Batch C Run #4288 8/8；A–D 集成候选 Run #4299 8/8，PR #17 Draft/open/not merged。该方案 per-peer cache identity 与 HMAC isolation 有证据，但 full list miss 仍先构建全部 N 片，4 MiB cache limit 不约束 build 时临时峰值，同 key 并发 miss 可能重复完整构建。

ZL-04 B3.1 推荐方案 B：保留 B3 PreparedMessage payload cache，只构建当前 ACK bitmap 缺失窗口最多 8 片；all-acked 只构建最后一片 completion probe；初始 broadcast 只构建 wildcard 首 8 片；短消息不变。B 对初始发送、广播、continuation 和 Path A→B fallback 的改造较大，必须在 endpoint markAttempt 前构建，并保持原最终 dispatch gate。

本轮只评估和文档同步，未修改 runtime/tests。方案 A 保留为回退参考；方案 B 实施尚未开始，需单独授权。#4029 final ACK/Outbox terminal 与 E4/E5 继续 pending。


## 14. B3.1-A 独立窗口构建器完成（2026-12-23）

报告：`docs/repair-reviews/ZL04_B3_1_A_WINDOW_BUILDER_20261223.md`。

ZL-04 候选 `test/zl04-target-admission-20261223` 最终 SHA `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`，新增 builder/test 两文件 +428/-0，8 个测试覆盖 378 片首窗最多 8 次真实 encode、ACK skip/窗口推进、completion probe 1 片、peer HMAC isolation、wildcard、bitmap 边界和 MTU。Run #4343 / 51328019313 8/8 success；Android unit tests、debug、slim release build 均通过。

只新增独立 builder，没有接入 TrackingService；初始单播、广播、ACK continuation、markAttempt 顺序和 Path A→B 仍待 B3.1-B/C。中间失败 #4341/#4342 已修复并保留记录。#4029 与 E4/E5 pending。


## 15. B3.1-B Service Fragment Window 接入完成（2026-12-23）

报告：`docs/repair-reviews/ZL04_B3_1_B_SERVICE_WINDOW_INTEGRATION_20261223.md`。

ZL-04 候选 `test/zl04-target-admission-20261223`，基线 B3.1-A `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`，最终 SHA `a3eaf687fe320969a0d95cdeb0203fb876f97acf`。4 files +197/-139。TrackingService 已把 fixed-target unicast、wildcard broadcast first flight、ACK continuation 接入独立 builder；只构建当前 8 片对齐窗口中的 missing entries，all-acked 只构建最后一片 completion probe。window/progress 准备在 markAttempt 前；fallback 复用 Window，并在发送前按最新 durable bitmap 跳过已 ACK 项。RouteBinding / Lease / generation / final dispatch gate 保持。

新增 partial ACK aligned-window 单测，总计 9 个 builder scenarios。Run #4353 / 51332574683 对最终 SHA 8/8 success；Python 618 tests / 1 skipped；Android unit tests、debug APK、slim release APK success。Artifact 17663335149 / 850,204 bytes，未安装。迁移期失败 #4346–#4351 与 path-filter skip #4352 均记录于专项报告。

本批不证明 Path A→B 故障注入 E2E 或 final ACK / Outbox terminal E2E；E4/E5 pending，#4029 未关闭。下一批 B3.1-C。
