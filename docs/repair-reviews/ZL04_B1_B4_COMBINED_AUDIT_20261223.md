# ZL-04/ZL-05 B1–B4 累计组合审计（2026-12-23）

## 1. 审计范围与结论

本次对候选分支 `test/zl04-target-admission-20261223` 的 B1 Outbox scheduler、B2 ACK grace route-refresh、B3 fragment payload cache / preflight、B4 mixed-target Path-A→Path-B Service integration 做累计差异和调用链审计。

**总判断：B1–B4 的主要状态门禁没有发现已证实的跨批次语义冲突；但长消息 ACK-window continuation 仍反复重建整条消息的 target-specific JSON/HMAC datagrams。这是与 #4029 日志膨胀直接相关的高优先级未闭环项。B1–B4 不应被评价为完整解决 #4029。**

本轮只读审计；没有修改候选代码、生产 runtime、测试或协议。

## 2. 固定基线与累计代码成本

- 候选分支：`test/zl04-target-admission-20261223`
- B1–B4 候选最终 HEAD：`c43d193b634794f2388739be128c7a3ff96a2cec`
- B1 初始候选基线：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`
- 相对 B1 初始基线：ahead 40 / behind 0
- 累计差异：18 files，+952 / -83
- 生产 runtime 文件变化仅在候选分支，不在生产权威分支；累计涉及 8 个 Java runtime 文件（4 新增、4 修改）及 10 个测试/契约文件。
- 当前生产权威分支 HEAD：`e01e55ff6f9b0c7b563cdf3a4d60ae738e0f63d2`；其 B4 同步仅为 Markdown 治理文档，未接收候选 runtime。
- 候选没有 PR、merge、cherry-pick、APK install 或设备部署。

## 3. 已确认的组合正确性

### 3.1 Outbox per-target deadline 与 timer ownership（B1）

已确认：
- fresh route 的目标按各自 lastAttemptAt + retry delay 计算最早 deadline；ACKed、预算耗尽、无 fresh route 目标不参与普通 target retry deadline。
- 无路由 peer 的 fallback probe 以 peer 为粒度，且真实 directed challenge admission 也有 cooldown；健康 peer 的短 deadline 不应反复触发离线 peer challenge。
- 单一 `LanChatOutboxWakeTimer` 保存具体 deadline 与 generation；更早 deadline 替换旧 timer，stale callback 被 generation 拒绝。
- pending SQL hard cap 与 planner 策略上限统一为 200；已有 75 条超过旧 50 条的回归。
- 未增加常驻线程或周期 polling worker。

边界：
- planner 与 timer 有独立单元测试，但没有看到覆盖 TrackingService 实际 scheduler、真实恢复事件、队列饱和、Service destroy 与 timer generation 的完整可控 Service 级组合测试。
- 75 条测试证明越过旧 50 条截断，不等于验证 200 上限及 201 条裁剪边界。
- `scheduleLanChatRetryFromOutbox()` 中 `activePeers` 被创建并填充，但没有后续读取；这是无功能价值的集合分配，应在后续小改中删除，避免每次 Outbox plan 产生无效对象与哈希写入。

### 3.2 ACK grace route refresh（B2）

已确认：
- `routeCandidates`、`buildAdmitted`、真实 UDP attempts、持久化 ACK 是独立事实。
- route candidate 存在但因 backoff 没有 build admission 时，不会仅因 admitted=0 触发 subnet discovery。
- all-targets-ACKed 与 no-fixed-target discovery window 分支独立。
- B2 没有改写 RouteBinding、Listener Lease、socket/listener generation 或最终发送 gate。

边界：
- 策略单测证明分类结果；现场网络切换下的实际 discovery 频率、冷却与能耗没有测量。
- 仍需端到端检查 ACK ingress、route refresh、Outbox retry 是否在真实事件交错时重复唤醒；当前证据主要由单元测试和现有 CI 组合提供。

### 3.3 Fragment preflight 与 payload cache（B3）

已确认：
- preflight 在分配 UTF-8 bytes、Fragment、Base64、digest 和 JSON 前完成 scalar 校验、UTF-8 byte count 与 fragment count 计算。
- PreparedMessage 不可变，消息级缓存按 messageId + body 校验，最多 4 entries / 768 KiB Base64 chars / 2 分钟 TTL，惰性过期、LRU、Service teardown close。
- 缓存不共享 target-specific authenticated packet；接收端 partial fragment store 保持 32 sessions / 2 MiB / 30 分钟固定 TTL，惰性清理；Inbox durable commit 前不发 final chat.ack。
- 未增加 timer、polling worker、网络扫描或依赖。

**高优先级发现：payload cache 没有缓存或延迟构建最终 target-specific datagrams。**

调用链复核：
1. `scheduleLanChatFragmentWindowAdvance()` 每次处理 fragment ACK continuation 时，调用 `buildAuthenticatedLanChatFragmentPackets(..., getOrPrepare(...))`。
2. `buildAuthenticatedLanChatFragmentPackets()` 遍历 `prepared.fragments` 的全部分片。
3. 对每个 fragment 重新创建 JSONObject、写入 message/target/index/count/size/SHA/Base64 字段，并调用 `LanP2pProtocol.encode()` 重新生成 authenticated JSON/HMAC bytes。
4. 只有在完整构建整条消息的 packet list 后，调用者才根据 ACK bitmap 选择当前 8-fragment window 发送；如果 bitmap 全 ACK，则只发送最后一个 completion probe，但仍先构建全部 packet。

因此 B3 缓存避免的是 UTF-8/SHA/chunk/Base64 重算，不避免每个 ACK window 的全量 JSON/HMAC packet 重建。对 378-fragment 长消息，每次 continuation 仍执行 O(378) 的 packet envelope/HMAC 构建，即使该窗口只发送最多 8 片。#4029 现场曾记录约 54,054 次重复 fragment build；该历史计数不能直接当作当前候选实测值，但当前源码调用结构确认了同类重复构建路径仍存在。

这意味着 B3 是部分成本优化，不是长消息重复构建问题的完整修复。下一批应优先决定：
- **方案 A：** 有界 per-message/per-peer authenticated packet cache，严格绑定 sender、target、messageId、body、createdAt、TTL 与协议版本；每个 peer 独立 HMAC bytes，淘汰只导致安全重建。
- **方案 B：** 改成按需构建当前 8-fragment window 与 completion probe，不再每次 continuation 构建全量 packet list；需确保初始发送、ACK bitmap、重试、Path A→B、RouteBinding/Lease 仍复用同一最终 dispatch gate。
- 应先用测量型 builder counter 证明每次 continuation 的 packet envelope 构建数量从 O(total fragments) 降到 O(window size)，并测试多 peer 认证隔离与内存上界。不可把缓存复用与 ACK bitmap 混为一谈，也不可缓存跨 peer 可复用的 HMAC bytes。

方案选择应以实测内存/CPU与最小代码成本为依据，不在本审计中直接实施。

### 3.4 Mixed-target 与 Path A→B（B4）

已确认：
- 新增 Service 级 mixed-target 短消息回归，从 TrackingService 两参数发送入口进入生产路径。
- 已 ACK peer 不重发；活动 peer 的 Path A send failure 进入生产 failure handler 并由 Path B loopback UDP 接管；no-route/backoff peer 不额外扣 attempt。
- UDP send 不冒充 final chat.ack；Outbox 不因单次 UDP send 提前 all-acked；Path B Listener Lease 仍 current。
- 同一候选既有 dispatcher real UDP、stale DispatchContext/replacement Lease generation fencing、ACK-before-dispatch、peer lock isolation tests 继续通过。

边界：
- B4 新增的 Service-level mixed-target 场景是短消息；长消息 builder admission 目前由 `LanChatTargetBuildAdmissionTest` helper-level 测试覆盖，并非同等的 Service-level fragmented mixed-target/ACK-window integration。
- ZL-03 旧分支曾有 short/long builder observer 场景，证明 ACKed、no-route、backoff、budget-exhausted targets 不进入昂贵 builder；这类服务级 observer coverage 尚未完整迁入当前 B4。
- B4 没有把 ACK ingress → fragment bitmap persistence → continuation → final authenticated chat.ack → Outbox terminal state 串成真实 Service 级完整长消息闭环。

## 4. 跨批次风险矩阵

| 优先级 | 项目 | 结论 | 后续处理 |
|---|---|---|---|
| P1 | 长消息 continuation 全量重建 target JSON/HMAC | 源码确认仍存在；B3 payload cache 未解决 | 下一批优先修复/验证 |
| P1 | 长消息 ACK-window → final ACK → Outbox terminal Service E2E | 当前无完整闭环证据 | 与 packet build 优化一起补测 |
| P2 | B1 Service-level timer/recovery integration | planner/timer 单测有，Service 组合证据不足 | 增加可控 scheduler 集成测试 |
| P2 | B4 long-fragment mixed-target builder observer | helper 测试有，Service-level coverage 不完整 | 增加长消息 Service 回归 |
| P2 | pending SQL 200/201 边界 | 已测试 75 > 50，未测试策略上限边界 | 补 200 与 201 测试 |
| P3 | `activePeers` 无用集合 | 只分配/填充，不消费 | 随后续 runtime 小改删除 |
| P1 field | #4029 实机最终 ACK 与 Outbox terminal | 仍 UNKNOWN / pending | 设备证据闭环，不以 CI 代替 |

## 5. 项目原则复核

| 原则 | 本轮判断 |
|---|---|
| 感知式、事件优先 | B1 事件优先与 per-peer cooldown 设计符合；需补 Service 级交错测试 |
| 近零空闲资源 | 未增加常驻轮询；但 B1 无用集合及 B3 continuation 重建带来非必要工作 |
| 不为无效目标构建数据包 | admission helper 在 route/ACK/backoff/budget gate 后调用 builder；短消息 helper test 证明。长消息 Service 级覆盖仍缺 |
| IP 不等于身份 | 发送仍要求 RouteBinding / Listener Lease / generation；本轮没有发现门禁放宽 |
| 最终 ACK 只在 durable Inbox commit 后 | 接收端既有实现及 fragment tests 保留；端到端现场交付仍未证明 |
| 多路径失败恢复 | B4 证明合成 path identity + real loopback Path A→B；不等同于物理多网络/OEM 验收 |
| 资源优化必须可测量 | 目前没有真机 CPU、唤醒、网络流量、磁盘 I/O 或能耗测量；不能声称实际节能百分比 |

## 6. CI 与证据分级

最终累计候选 SHA：`c43d193b634794f2388739be128c7a3ff96a2cec`。

- B1 Run #4308 / `51309884662`：8/8 success；曾有双 Service UDP receive timeout，重跑同 SHA build job 成功；保留间歇性观察项。
- B2 Run #4317 / `51312704341`：8/8 success；前序 Run #4312 的旧静态契约失败已记录并修正。
- B3 Run #4338 / `51315686128`：8/8 success；前序 #4329/#4336 静态契约失败已记录并修正。
- B4 累计最终 Run #4339 / `51317986843`：精确 tested SHA 与候选 HEAD 相同，8/8 jobs success；Python 617 tests / 1 skipped；Android unit/debug/release slim、Windows/Ubuntu simulator、Rescue2 reference model、socket binding 均通过。

证据分级：
- 自动化单元/契约/模拟器/loopback：通过；
- 精确候选 SHA 的最终 CI：通过；
- 物理 LAN、OEM ROM、真实设备网络切换、现场长消息端到端：未验收；
- #4029 最终 ACK / Outbox terminal：未闭环；
- E4/E5：pending。

## 7. 决策与下一批顺序

**B1–B4 组合审计完成，但整合验收不通过/不关闭。** 不建议直接进入 B5 FileLogger 移植；优先进入 B3.1：

1. 对照 ZL-03 packet cache 设计与当前 B3 payload cache，比较“有界 per-peer packet cache”与“按需 8-fragment window builder”两方案。
2. 选定最小内存、最少重复构建且不改变 wire/ACK/Path/Lease 语义的实现。
3. 增加构建计数测试：378 fragments、多个 ACK windows、多个 peers，验证每轮只构建当前窗口或缓存命中；target-specific HMAC 不能跨 peer 复用。
4. 增加 Service-level 长消息混合目标回归：ACKed、backoff、no-route、budget-exhausted、active target；真实 Path A failure → Path B loopback；ACK bitmap continuation 与 final ACK/Outbox terminal 断言。
5. 补 B1 Service-level controlled scheduler/recovery test 及 SQL 200/201 boundary。
6. 每个改动按独立小批执行；完整 CI 跟到终态；没有实机 E4/E5 证据之前不关闭 #4029。

B5 FileLogger 暂缓，避免在长消息核心重复构建成本尚未收敛时转移焦点。

**状态：** `B1_B4_COMBINED_AUDIT_COMPLETE / P1_FRAGMENT_PACKET_REBUILD_OPEN / SERVICE_LONG_MESSAGE_E2E_OPEN / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING`。
