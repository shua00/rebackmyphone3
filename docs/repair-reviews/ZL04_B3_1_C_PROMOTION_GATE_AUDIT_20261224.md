# ZL-04 B3.1-C 晋级前独立审计（2026-12-24）

## 1. 审计结论

**结论：B3.1-C 批次候选验收成立；当前不具备生产晋级/合并批准条件。**

- B3.1-C 最终候选：`test/zl04-target-admission-20261223` / `dfd5f6a4bde551a13501f26799266277e4870f7a`。
- 最终 CI #4412 / Run ID `51405532882`，精确 SHA，8/8 jobs success。
- 生产权威分支：`feature/lan-p2p-v2-only` / `7a7dc7828de5d30e0a62f29dbfa079054480bd17`。
- 当前阻断不是 #4412 CI；是累计候选的跨工作线集成差异、部分 Service 级覆盖缺口，以及尚未完成的 E4/E5 设备证据。
- 本审计只读代码和文档；本次生产分支只增加本报告及三份权威文档，不修改 runtime、tests、workflow、schema 或 build 配置；不建 PR、不合并、不安装、不部署。

## 2. 分支与基线关系

### 2.1 候选与当前生产分支

两边共同 merge-base：`6d48010604b84ab0e2e235f703e82c1efdaed69c`。

- 当前生产 HEAD 相对 merge-base：250 commits，34 files，+6,002 / -6；变更均为 docs。
- B3.1-C 候选相对 merge-base：209 commits，32 files，+4,651 / -380；变更包含 runtime、tests 和 build workflow。
- 直接比较当前生产 HEAD 与候选：diverged，候选 ahead 209 / behind 250。
- 两边自 merge-base 以来的 changed-path 集合没有同路径重叠；这说明生产分支近期 docs-only 演进没有直接改写候选涉及的源码路径，但不等于已完成合并树验证。
- 候选不是一个只含 B3.1-C 的小补丁。若整体晋级，将累计带入 ZL-04/ZL-05B、B1–B4、B3.1-A/B/C 等既有候选变更；范围必须按 32 个文件和累计语义审查，不能只按最后一个提交评估。
- 当前未发现该 ZL-04 候选的 PR；候选分支未启用保护规则。

### 2.2 与 ZL-03 A–D 集成候选

ZL-03 集成候选：`integration/zl03-a-d-20261223` / `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`，Draft PR #17，未合并。它与 ZL-04 候选同样以 `6d480106...` 为 merge-base。

- ZL-03 相对 merge-base：199 commits / 45 files / +5,892 / -256。
- ZL-04 相对 merge-base：209 commits / 32 files / +4,651 / -380。
- 两候选 diverged；相互 compare 为 ZL-04 ahead 209 / behind 199。
- 两条工作线有 **16 个 changed-path 重叠**：build.yml、LanChatOutboxWakePlanner、LanChatRetryPolicy、LanChatStore、LanChatTargetBuildAdmission、LanP2pFragments、LanP2pProtocol、TrackingService，以及对应的 Outbox planner/store/admission/fragment/fallback/Python contract 测试。
- 因此不能整体 merge PR #17，也不能把两边同名文件直接覆盖。需要按语义选择、移植和重测。

## 3. 跨工作线语义复核

### 3.1 必须保留 ZL-04 B3.1-C 的按需窗口方案

- ZL-03 Batch C 使用 `LanChatFragmentPacketCache`，缓存 per-peer 完整 authenticated packet list；cache miss 仍先完整构建 N 片，最终 4 MiB retained cap 不约束 miss 时临时峰值。
- ZL-04 候选使用 `LanChatFragmentPayloadCache` 保存 message-scoped PreparedMessage，再由 `LanChatFragmentWindowBuilder` 只构建当前缺失 ACK window（最多 8 个 target-specific JSON/HMAC datagrams）或最后一片 completion probe。
- B3.1-C 已验证初始窗口、ACK continuation、completion probe 和 Path A→B 复用同一窗口 bytes。不要把 ZL-03 全量 packet cache 叠加到 B3.1-C 上，否则会重新引入全量构建与第二套大对象缓存。
- payload cache 是有界惰性缓存：最多 4 entries、768 Ki Base64 chars、2 分钟 TTL，无独立 worker/timer；但其计数只统计 Base64 chars，不是实际 heap bytes，也不计原始 body/String、对象与 List 元数据。资源结论应写作“Base64 字符预算有界”，不得写成“总堆内存严格不超过 768 KiB”。

### 3.2 B1/B2 旧跨工作线结论需要按当前候选更新

先前跨工作线报告早于 ZL-04 B1/B2 最终实现，不能直接沿用其中“ZL-04 仍是 message-level/5s wake”和“缺少独立 route-candidate policy”的旧结论。

当前 ZL-04 候选已有：
- per-target retry deadline；
- 单一 generation-owned `LanChatOutboxWakeTimer`；
- 无 fresh route 时按 peer 的 60 秒低频 fallback，并要求历史 endpoint/允许端口；
- 未尝试但已有 fresh route 的 target 使用 1.5 秒 bounded continuation；
- `LanChatAckGraceRouteRefreshPolicy` 区分 route candidate、build admission、actual UDP attempt 和 durable ACK。

这些机制应作为当前整合基线，不应回退到旧 message-level wake 或 5 秒全局轮询。ZL-03 旧实现与当前候选仍需逐项比较；不能仅因旧报告曾推荐 ZL-03 scheduler 就整套替换。

### 3.3 仍应补入的低成本协议 envelope preflight

- ZL-03 候选有 `validateWorstCaseChatFragmentEnvelope(senderPeerId, messageId)`，在不做 split/Base64/HMAC 的情况下估算最大 authenticated fragment envelope。
- 当前 ZL-04 候选的 `LanP2pFragments.preflightMessageBody()` 只检查 UTF-8 scalar、消息字节数和 fragment count；`LanP2pProtocol.encode()` 在实际 packet 构建时才执行 1200-byte datagram 上限。
- 当前 `LanP2pProtocolDatagramLimitTest` 使用最大 target peer ID 与 400-char fragment payload，但 sender ID 和 message ID 是短值；它不是 sender/message/target 全部上界组合的 admission 前置证明。
- 建议将 ZL-03 的 cheap worst-case envelope validator 语义移植/重写到当前候选，在 Outbox admission 前运行；补最大 sender ID、最大 message ID、最大 target ID、最大合法 fragment payload 和非法 Unicode/ID 测试。保留实际 encode 的最终 1200-byte gate。

### 3.4 Service-level mixed-target builder 覆盖仍有缺口

- 当前候选有 helper-level `LanChatTargetBuildAdmissionTest.longMessageFragmentBuilderRunsOnlyForAdmittedTargets`。
- 当前候选 Service integration 有 mixed short-message target 隔离，也有 long-message 单 target window / Path A→B 和 ACK continuation；但没有等价的 Service-level **long mixed-target builder counter** 证明 ACKed、no-route、backoff、budget-exhausted targets 不进入昂贵 fragment builder。
- ZL-03 候选曾有 `longMixedTargetsBuildFragmentsOnlyForEligiblePeerAndSendWindowOverPathB` 与 build observer。应把该行为测试移植/重写到当前 window builder，而不是直接复制 ZL-03 的 full packet-cache 语义。

### 3.5 Outbox scheduler 缺 Service 级受控时钟集成验证

- 当前有 `LanChatOutboxWakePlannerTest` 和 `LanChatOutboxWakeTimerTest`，证明纯 deadline 计算、单 timer、generation stale callback rejection。
- `TrackingServiceLifecycleTest` 当前覆盖 ACK continuation/lifecycle drain，但未发现将受控 scheduler/clock 注入真实 `TrackingService.scheduleLanChatRetryFromOutbox()` 的集成测试。
- 应补 Service 级测试，验证 durable pending targets → planner deadline → 单 timer arm/replace → wake → bounded retry → re-arm/cancel；包括 Service destroy、stale callback、process-restart/unattempted fresh route、per-peer cooldown 与无固定轮询。
- 不得把 timer helper 单测描述为完整 Service scheduler 集成验收。

### 3.6 长消息最终 ACK / Outbox 闭环的证据边界需精确标注

当前 `longOutboxDeliveryAdvancesWindowsProbesCompletionAndPersistsFinalAck`：
- 在 Robolectric 中创建一个 `TrackingService` 实例；
- 使用测试管理的 UDP sockets 进行真实本机数据报收发；
- 入站 fragment / ACK 通过测试 socket receive 后，直接调用生产 `handleSecondaryLanRealtimePacket()`，不是由两个独立 Service 的真实 listener loops 完成；
- 接收端 Inbox commit 和 Service 生成的 final ACK 已被观察；随后测试另行构造一个 authenticated peer `chat.ack` 输入发送端 handler，以断言 Outbox target terminal。
- 因而该测试是 **E3 同进程真实 UDP + production handler test-ingress seam**，不是两个独立 Service 的长消息 peer-to-peer E2E，也不是 E4。

另有 `TrackingServiceTwoInstanceUdpSessionIntegrationTest` 使用两个独立 Service 对象和不同 SQLite 文件，双向验证短消息 UDP/Inbox/ACK（仍属同进程 E3）；它没有覆盖长消息 fragment window / completion probe / final ACK loss-replay。

建议下一批补齐两个 Service 对象、独立 SQLite、不同 peer identity 的长消息 E3 闭环；再按证据标准开展独立 OS process E4 和实体设备 E5。不得把现有测试外推成 E4/E5。

## 4. 晋级门禁矩阵

| 门禁 | 当前状态 | 说明 |
|---|---|---|
| B3.1-C 候选精确 SHA CI | PASS | #4412，8/8；Python 618 / 1 skipped；Android unit/debug/slim release success |
| 候选 vs 当前生产文件级审查 | PARTIAL | merge-base 已确认；production delta docs-only；候选累计 32 files，需整体审查 |
| ZL-03/ZL-04 跨工作线整合 | BLOCKED | 16 个重叠路径；方案 A/B、scheduler、protocol preflight、admission tests 需重新裁定 |
| worst-case envelope admission | GAP | 当前只有实际 encode size gate；缺 cheap preflight admission |
| Service long mixed-target builder coverage | GAP | helper 有；等价 Service builder observer test 缺 |
| TrackingService scheduler integration | GAP | 只有 planner/timer 单测，缺 Service controlled scheduler integration |
| long-message independent-Service E3 | GAP | 当前长消息 E3 使用单 Service + test ingress seam；双 Service 只覆盖短消息 |
| independent-process E4 | PENDING | 未完成 |
| real-device E5 / E6 | PENDING | ZTE、Note8、Redmi 及 STA+AP/VPN/漫游/休眠/恢复矩阵未完成 |
| B1 intermittent dual-Service UDP timeout | OPEN OBSERVATION | #4308 曾出现 timeout；#4412 通过不等于根因已定位 |
| production merge / install / deploy | NOT AUTHORIZED | 本审计不授予任何 runtime 晋级或部署权限 |

## 5. 建议下一阶段

继续复用现有 ZL-04 候选分支，不新建分支、不整体合入 ZL-03 PR #17。下一阶段建议作为一个独立的“跨工作线整合与晋级前补测批次”：

1. 以当前 B3.1-C 候选为承载，保留 B3.1 按需窗口 builder、B1 per-target/generation timer、B2 route-candidate semantics、primary failure handler seam、RouteBinding/Lease/generation final gate，以及 legacy Inbox replay compatibility。
2. 移植/重写 worst-case fragment envelope preflight，并确保在 Outbox admission 前执行。
3. 补 Service-level long mixed-target builder observer tests。
4. 补 TrackingService controlled scheduler integration tests。
5. 补双 Service / 独立 SQLite 的长消息 E3 final ACK loss-replay / Outbox terminal 测试；随后再进入独立进程 E4。
6. 完成后在最终累计候选 SHA 上跑完整 CI；任何后续 merge tree 也必须单独完整 CI。
7. 依设备矩阵完成 E5/E6；将 B1 timeout 作为待定位观察项持续追踪。

本阶段不建议直接生产 merge。按分支生命周期标准，当前应登记为 `DEVICE_PENDING / INTEGRATION_AUDIT_BLOCKED / NOT_MERGED`，不是 `READY_FOR_PRODUCTION`。

## 6. 最终结论

B3.1-C 的代码批次与 CI 验收完成，不撤销 #4412 的通过事实；但候选晋级审计发现跨工作线集成和 E3/E4/E5 证据缺口。#4029 现场问题仍未关闭。

状态：`B3_1_C_CANDIDATE_CI_ACCEPTED / PROMOTION_BLOCKED / CROSS_WORKSTREAM_INTEGRATION_REQUIRED / DEVICE_E4_E5_PENDING / NOT_MERGED`。
