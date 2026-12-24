# ZL-04 B3.1：按需 Fragment Window Builder 方案评估（2026-12-23）

## 1. 评估范围与结论

本报告响应“优先评估方案 B”，只评估，不修改 runtime / tests / workflow / schema，不创建分支、不创建 PR、不合并、不构建/安装 APK、不执行设备操作。

评估对象：
- 当前 B1–B4 候选：`test/zl04-target-admission-20261223`，HEAD `c43d193b634794f2388739be128c7a3ff96a2cec`。
- 方案 A 的既有实现：ZL-03 Batch C `test/zl03-batch-c-20261223`，HEAD `115451c1ca5c79b323ce59121bd9ffd14a7ee434`；其后进入 `integration/zl03-a-d-20261223`，HEAD `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`。
- ZL-03 集成 PR #17 当前仍为 Draft / open / not merged；集成 Run #4299 / `51297326082` 精确 SHA 8/8 success。Batch C Run #4288 / `51280081514` 8/8 success。

**建议：B3.1 在 ZL-04 当前候选上优先实现方案 B（按需构建缺失 fragment window），保留 B3 的 PreparedMessage payload cache，不引入全量 per-peer packet cache。** 理由是 B 更符合近零资源、先准入后昂贵工作、按实际 ACK 进度生成数据报的原则，显著降低全量预构建和峰值保留；但它对初始发送、广播、ACK continuation、Path A→B fallback 的调用链改造较大，必须按本报告测试矩阵验证后才能接受。

方案 A 是已实现且有 CI 证据的备选，不应被丢弃；如方案 B 的代码复杂度或回归风险超过收益，可回退到 A 的有界 per-peer cache 设计，而不是重新发明 A。

## 2. 当前 B1–B4 的实际成本点

当前 B3 候选：
- `LanP2pFragments.PreparedMessage` 已缓存 UTF-8 bytes、SHA-256、fragment metadata 与 Base64 payload。
- `LanChatFragmentPayloadCache` 上限 4 entries / 768 KiB Base64 chars / 2 分钟 TTL；惰性过期、LRU、Service teardown close。
- `buildAuthenticatedLanChatFragmentPackets()` 仍遍历所有 fragments，为每片创建 JSONObject 并执行 `LanP2pProtocol.encode()`（canonical JSON + HMAC）。
- `advanceLanChatFragmentWindow()` 每次收到有效 fragment ACK 后，先重建完整 target-specific packet list，再读 ACK bitmap，只发送当前最多 8 片或最后一片 completion probe。
- 首次固定目标预构建也为每个 admitted peer 构建完整 packet list；无固定目标广播分支也构建完整 wildcard packet list，但实际只广播前 8 片。

因此需要优化的不只是 ACK continuation：**初始单播、初始广播和 Path fallback 都不能再要求完整 encoded packet list。**

## 3. 方案 A：既有全量 authenticated packet cache

既有实现：
- 文件：`LanChatFragmentPacketCache.java`。
- identity：messageId × targetPeerId；命中额外验证 senderPeerId、targetPeerId、messageId、body、createdAtMs。
- 每 peer 独立完整 HMAC packet list，不跨 peer 复用。
- 最多 8 entries、4 MiB 估算 retained bytes、30 分钟 TTL、LRU、惰性过期；Service destroy clear；无后台线程/timer。
- builder 在 cache monitor 外执行，避免不同 peer 的 crypto/encode 串行化。
- 测试覆盖同 peer 命中、跨 peer 不复用、sender/body/timestamp 变化、TTL/clear、entry/byte bound。
- Service integration test 通过真实 TrackingService builder 验证同 peer 命中和另一 peer 独立 HMAC；另有真实 Path A→B 首窗口 UDP 测试。

优势：
1. 改造小，保留原有 `List<byte[]>` 调用契约和 fallback 代码。
2. 同 peer ACK continuation 命中时不再重算任何 JSON/HMAC。
3. 已有 Batch C 单测、Service builder 集成测试和 A–D 组合 CI 证据。

不足：
1. 首次 cache miss 仍然构建全部 N 片，即使当前只发送 8 片。
2. 每个 eligible peer 都会预构建完整 packet list；多 peer × 长消息的 CPU 与临时分配随 peer 数线性增加。
3. 4 MiB 上限只限制最终 retained entries；当前实现是在 builder 完整返回后才计算 packetBytes，因此**不能限制一次 cache miss 的临时全量分配峰值**。超限时只是返回未缓存的完整 list。
4. 8-entry / 4 MiB LRU 对多 peer、多消息场景可能发生频繁淘汰；淘汰后安全重建，但重新承担完整构建成本。
5. 同一 key 的并发 miss 会在 monitor 外各自 builder，可能重复完整构建；当前缓存没有 same-key in-flight coalescing。
6. 即使接收端只需要前一两个窗口，完整尾部 JSON/HMAC 也已经预构建。

方案 A 仍是低改造、快速止血的可用 fallback，但其资源上界弱于表面上的 4 MiB cache cap。

## 4. 方案 B：按需构建当前 ACK window

### 4.1 核心结构

继续复用 B3 的 `PreparedMessage`（message-scoped，持有已验证的 fragment Base64 payload）；不保留完整 target-specific packet list。

建议引入轻量的目标描述和窗口结果（命名可在实现时调整）：
- `PreparedTargetFragments`：senderPeerId、targetPeerId、messageId、stable createdAtMs、PreparedMessage；不含完整 encoded packet list。
- `FragmentWindow`：windowStart / fragment indexes / 本窗口实际编码的 byte[]；最多 8 个 packet，或 completion probe 的 1 个 packet。
- Builder 接收 bitmap/window 与目标身份，只为 bitmap 中尚缺的片段执行 JSON/HMAC encode。返回的窗口数据只在当前发送/fallback 调用链短暂存活。

所有 packet 仍由现有 `LanP2pProtocol.create()` + `encode()` 构建；target_peer_id 必须写入并参与 HMAC。不得跨 peer 复用 encoded bytes。

### 4.2 各发送路径

**固定目标初始单播**
1. 继续由 `LanChatTargetBuildAdmission` 过滤 ACKed、无 route、backoff、预算耗尽目标；不合格 peer 不创建目标数据报。
2. 短消息仍走现有 `chat.message` 单包路径，不改变短包 timestamp 行为。
3. 目标需要分片时，只保存 target descriptor + 共享 PreparedMessage，不预构建 N 片。
4. 进入真实 target dispatch 后，先初始化 fragment progress 并读取 bitmap；选取当前对齐的 8-fragment window，只编码其中 bitmap=0 的片段。
5. **窗口编码必须发生在 `markAttempt()` 之前**，以保证本地 JSON/HMAC/MTU 构建失败不消耗 endpoint retry budget。
6. `markAttempt()` 仍是发送预算持久化门禁；其后仍必须经过 `isCurrentLanChatTargetBinding()` 和 `dispatchLanChatTargetPacket()` / `LanChatTargetDatagramDispatcher`。

**ACK-window continuation**
1. 先验证 ingress RouteBinding、socket、listener generation、Lease 与 peer/source endpoint。
2. 读取 durable Outbox body、target 状态和 ACK bitmap。
3. firstMissing 仍必须满足现有 8 片边界规则；只编码当前窗口中 bitmap=0 的片段。
4. 若 bitmap 全 1，**只构建最后一个 fragment** 作为 completion probe，不能构建完整 list。
5. 继续通过原 `dispatchLanChatTargetPacket()` 最终 target gate；continuation 不额外扣 whole-message retry attempt。
6. ACK bitmap、final chat.ack 与 Outbox terminal 语义不变。

**无固定目标的首次广播**
- 当前代码构建完整 wildcard fragment list，却只广播前 8 片。
- B 应只为 `target_peer_id="*"` 构建前 8 片。
- 后续 fragment ACK continuation 仍按已认证 peer ID 构建 peer-specific packet；不能把 wildcard HMAC bytes 复用于单播 peer。

**Path A→Path B fallback**
- 当前 `handleLanChatPrimaryDispatchFailure()` / `tryLanChatFallbackDispatch()` 接收完整 `List<byte[]>`。
- 需要改为接收 PreparedTargetFragments 和当前 FragmentWindow（或等价受控接口）。
- Path A 与 Path B 使用同一 peer identity，当前窗口未变化时应直接复用已生成的同一 byte[]，避免重复编码；若 fallback 前 durable bitmap 已推进，按新 bitmap 重新构建至多一个当前窗口。
- fallback 的窗口构建也必须先于对应 fallback endpoint 的 `markAttempt()`；每个 distinct endpoint 的预算仍由现有 durable gate 记账。
- 不得放宽 RouteBinding、Listener Lease、Path Generation、socket generation 或 target dispatch gate。

### 4.3 资源预期

设总分片数 N、窗口宽度 W=8、实际构建窗口次数 K：
- 当前 B3 continuation：每次 continuation 编码 N 片，成本约 O(K×N)。
- 方案 A：每 peer cache miss 编码 N 片，后续命中近 O(1)，但全量预构建与完整 list retained/temporary allocation 仍存在。
- 方案 B：每次实际需要的窗口只编码最多 W 片，成本 O(实际缺失片段数)，峰值 encoded packet buffer 为 O(W)，不为尚未需要的尾部片段提前生成 JSON/HMAC。

B 不承诺所有情况下总 HMAC 次数一定低于 A：如果全部 N 片都要发送，二者都至少需要为每个 peer 生成 N 个不同认证 packet；B 的主要收益是**不提前构建未到达窗口的数据报、避免全量 packet list 峰值内存，并把每次 ACK continuation 的重建上限从 N 降到 W**。若重复 ACK 导致同一窗口多次重建，计数测试应暴露；同一窗口的短时复用只能在确有证据后增加，不能先引入无界缓存。

## 5. 方案比较与决策

| 维度 | 方案 A：全量 per-peer cache | 方案 B：按需 window builder |
|---|---|---|
| 已有代码/CI | 有 Batch C + A–D 集成证据 | 尚未实现，需新测试 |
| 改造范围 | 小到中 | 中到大，需改发送/continuation/fallback 数据契约 |
| 初次构建工作 | 每个 peer 全部 N 片 | 当前需要的最多 8 片 |
| ACK continuation | cache hit 后无 JSON/HMAC 重建 | 每次只编码当前缺失窗口，最多 8 片 |
| 峰值 encoded bytes | 完整 packet list；cache retained cap 4 MiB，但临时 build 不受 cap 限制 | 当前窗口，最多 8 datagrams |
| 多 peer 扩展 | 每 peer 一份完整 packet list，cache 可能淘汰/重建 | 共享 PreparedMessage；每 peer 只按需编码 |
| 跨 peer HMAC 隔离 | identity 已验证，不共享 | 每次以 peer ID 独立构建，不共享 |
| fallback | 直接传完整 list，代码简单 | 需复用/重建当前窗口，改造较复杂 |
| 无 ACK 尾部数据 | 初次已全部构建 | 不生成 |
| Service restart | cache 清空后完整重建 | 从 Outbox body 重建 PreparedMessage，再按需编码 |
| 主要风险 | cache 峰值/淘汰/同 key 并发 miss | bitmap 与窗口、fallback、ACK race 的组合语义 |

**选择建议：方案 B。** 方案 A 作为已验证回退实现保留，不把它直接叠加到 B3 payload cache 上。否则同时保留 payload cache 与 full packet cache，会形成两套大对象缓存，扩大内存和生命周期复杂度。

## 6. 实现前必须冻结的边界

1. 只优化 long-fragment packet envelope construction；短消息 `chat.message` 不纳入 packet cache，不改其 timestamp/HMAC 行为。
2. B3 `PreparedMessage` 是消息级数据；encoded packet 必须 target-specific。不可跨 peer 复用。
3. fragment count、total bytes、SHA-256、fragment index、createdAtMs 与 Outbox durable body 一致。
4. fragment progress 初始化、bitmap 读取、window selection 的顺序必须明确；本地 builder failure 不得先扣 attempt。
5. 同一 window 的 Path A→B fallback 尽可能复用完全相同的 bytes；不同 bitmap 只构建新的当前窗口。
6. all-fragments-ACKed 时只发送最后 fragment completion probe；它不等于 final chat.ack。
7. final authenticated `chat.ack` 仍只能在接收端完整重组、SHA 验证和 durable Inbox commit 后产生。
8. 不改 wire fields、protocol version、DB schema、retry budget、ACK semantics 或 Path/Lease/generation gate。
9. 不新增线程、timer、polling、网络扫描、依赖或 per-fragment production log。
10. builder observer / counters 仅测试可见；不以高频 FileLogger 统计替代单测。

## 7. B3.1 必须补齐的测试矩阵

### Builder 精确成本
- 378 fragments：首次窗口只编码缺失的前 8 片；不得调用完整 N 片 builder。
- 逐窗 ACK bitmap 推进：每次 continuation 的 packet encode count ≤ 8；all-acked completion probe = 1。
- 窗口内部分 ACK：只编码 bitmap=0 的片段。
- 同一窗口重复/并发 ACK：验证 coalescing 与最多窗口构建上限；不同 listener Lease 上的并发不能产生全量重建。
- 过期/Service close 后 PreparedMessage 安全重建；payload cache 原有容量、TTL、LRU、close 测试继续通过。

### 身份与协议
- 两个 peer 同 body/messageId 仍分别生成 target_peer_id/HMAC；decode 验证 target_peer_id。
- sender、messageId、createdAtMs、body、fragment count/total bytes/SHA/index 全部与 durable Outbox 一致。
- wildcard 首窗口与 peer-specific continuation 不得复用认证 bytes。
- 每片仍满足 MAX_DATAGRAM_BYTES。

### 发送与恢复集成
- ACKed、no-route、backoff、budget-exhausted peer 的 fragment envelope build count=0。
- 初始 Path A 真实 socket send failure → Path B loopback；同一窗口 packet bytes 可复用，且每 distinct endpoint attempt 正确记账。
- Path A 部分发送后 ACK bitmap 前进，再走 Path B；不得重发已 ACK fragment，不得漏掉当前缺失窗口。
- ACK 在 window build 与 markAttempt 之间到达：最终 target dispatch gate 必须阻止已 ACK fragment。
- Service-level long message：fragment ACK bitmap durable commit → continuation → final authenticated chat.ack → Outbox all-targets-acked terminal。
- final ACK 丢失：completion probe 只构建/发送最后一片，接收端可重发 final chat.ack。
- 网络路径/Listener Lease/generation 在窗口构建期间失效：旧 context 不得发送；消息保留 durable retry。

### 广播与边界
- 无固定 peer 时只编码/广播 wildcard 前 8 片。
- 后续 ACK continuation 使用 peer-specific target identity。
- 200/201 Outbox boundary 与 B1 scheduler Service integration 属于累计组合审计的独立 P2，不因 B3.1 通过而遗漏。

## 8. 实施顺序与验收门槛

B3.1 建议拆成三个小批，避免一次改动过大：
- **B3.1-A：** 新增纯 window builder / test observer，验证范围、bitmap、count、MTU、HMAC peer isolation；暂不改 Service。
- **B3.1-B：** 接入首次单播、首次广播与 ACK continuation；builder 必须在 markAttempt 前；保留原 final dispatch gate。
- **B3.1-C：** 改 Path A→B fallback 数据契约，增加 Service-level long-message partial-send / bitmap-race / final ACK / Outbox terminal 集成回归。

每批使用现有 `test/zl04-target-admission-20261223`，先检查是否可复用，不新建分支；每批独立提交、完整 CI 跟到终态，记录失败与重跑；候选 SHA 与 CI tested SHA 必须一致。

最终验收必须证明：
- ACK continuation 不再全量构建 N 片；
- 每次实际窗口最多构建 8 片（completion probe 1 片）；
- 不为未 admitted target 构建 packet；
- 多 peer HMAC 隔离；
- Path A→B、ACK bitmap、final ACK、Outbox terminal 不回归；
- 没有新增 idle work / background worker / timer / polling / scan。

**状态：** `B3_1_DESIGN_EVALUATED / OPTION_B_RECOMMENDED / OPTION_A_REFERENCE_RETAINED / IMPLEMENTATION_NOT_STARTED / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING`。


## 9. B3.1-A 实施结果（2026-12-23）

方案 B 的第一阶段已在候选分支完成：新增独立 `LanChatFragmentWindowBuilder`，只负责 initial window、ACK bitmap window 和 all-acked completion probe 的 target-specific JSON/HMAC 构建；不接 TrackingService、不持久化 packet bytes。新增 8 个单测，使用真实 `LanP2pProtocol.encode()` 的计数包装器证明 378 片首窗只编码 8 片、ACKed skip、窗口推进、completion probe 只编码最后一片、peer isolation 和 wildcard 首窗。

最终候选 SHA `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`；Run #4343 / 51328019313 8/8 success，Android unit tests / debug / slim release build 均通过。变更 2 文件 +428/-0。两次中间失败（#4341 Java 方法名、#4342 Robolectric runner）已修复并保留在专项报告。

B3.1-A 已完成；B3.1-B Service 接入尚未开始。当前没有生产调用者，不能宣称真实发送链已实现按需构建。详见 `ZL04_B3_1_A_WINDOW_BUILDER_20261223.md`。


## 10. B3.1-B Service 接入结果（2026-12-23）

方案 B 已完成 Service 接入：固定目标单播通过持久 ACK bitmap 构建当前窗口；wildcard discovery 首次广播只构建 8 片；fragment ACK continuation 只构建当前 8 片窗口或 all-acked completion probe。窗口构建及 progress bitmap read 在 FIFO lock / `markAttempt()` 之前。fallback 改为接收不可变 Window 并复用 target-specific bytes，dispatch 时按最新 bitmap 跳过已 ACK entries。原 RouteBinding / Listener Lease / generation / final target dispatch gate 保留。

修正了 partial ACK 的对齐边界：firstMissing 位于窗口内部时，windowStart 仍为 floor(firstMissing/8)*8；builder 只为 bitmap=0 的当前窗口条目执行 JSON/HMAC。新增第 9 个单测覆盖 index 0–2 ACK、3–7 missing。

候选 SHA `a3eaf687fe320969a0d95cdeb0203fb876f97acf`；Run #4353 / 51332574683 8/8 success，Python 618 tests / 1 skipped，Android unit tests / debug / slim release build 均通过。4 files +197/-139，Artifact 17663335149 / 850,204 bytes，未安装。

#4346–#4351 迁移期旧 source-contract 断言失败、#4352 Android build path-filter skip 均保留记录；#4353 是最终完整 CI。B3.1-B 完成，但 Path A→B fault-injection E2E、mixed-target outcome、ACK race、final chat.ack / Outbox terminal E2E、E4/E5 仍未完成。下一批 B3.1-C。#4029 不关闭。
