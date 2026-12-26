# Device Finder 工作成果校准与后续计划（2026-12-26）

> 本文是本轮对话恢复后的项目状态校准记录。依据：2026-12-25 对话记录 `tempfs/rz/1217/4029/1226/c1.log` 至 `c8.log`、`1225` 原始日志、`zte18-22` 历史设备日志，以及当前 production / integration 权威文档与 GitHub 状态。  
> **不把对话中的阶段性说法自动当作最终事实；遇到前后更正，以最后的源码、日志、PR、CI 和台账证据为准。**

## 1. 当前基线与文档职责

- Production 权威分支：`feature/lan-p2p-v2-only`，当前文档 HEAD：`2b7f88aa99aaeb181b849ef224f2c2615cdfa640`。
- 长期集成分支：`integration/device-finder-mainline`，当前文档 HEAD：`9ba7d19f52e2fa43b497c018e5a9842ed198a073`；当前已验收 runtime/source 基线仍为 `69a035faad62d96dd06499d46d29d7de0b2d80d0`，其后 `9ba7d19f...` 是 docs-only 提交。
- 44 个远端分支的登记与谱系快照已经建立；分支登记是快照，不等于 44 个分支的每个独有功能增量都完成了语义审查。
- Production 的 Governance / Workstream / Roadmap 是全局决策与执行顺序权威；Integration 的累计审计台账和 Resume 是代码差异、测试、CI、吸收证据的技术账本。

## 2. 已完成工作：不得重新立项

### 2.1 P19 与日常 AVD 能力

P19 三项均已闭环，不再重复实施：
- Peer Discovery Backoff：策略、Service challenge 生命周期、ACK/路径失效回滚及单一 wake timer 已接入。
- Hotspot Listener Fence：active tether 准入、完整 Path 快照/子网隔离、独立 BROADCAST_INGRESS Lease、仅接收发现 HELLO、同 Path/Generation UNICAST 回复已实现。
- Outbox Eligibility Acceptance：已完成验收复核，不重做 runtime。

集成验收记录：P19 最终集成 HEAD `6866d54`；Build APK #4630 为 10/10 Jobs 成功，E4 Gate 1 #133 双 AVD 交付验收通过。生产 runtime 未改。P19 的 ZTE/OEM、热点 STA+AP、VPN、多网络真机验收仍是生产晋级前的独立门槛，不属于 P19 日常 CI 已证明范围。

BATCH-AVD-01 已完成；N1/N2/N4/N5/N6 有通过证据，N3 有 CI 11/11 的生产调用链证据。固定 Wi-Fi 双 AVD 不代表 VPN、移动网络、热点、STA+AP、漫游或 OEM 无线环境已通过。

### 2.2 已完成的吸收/替代结论

- ZL-03 A/B/D：选择性成果已在集成主线演进实现中；不重做。
- ZL-03 C：完整 per-message×peer packet cache 明确不吸收；当前 message-level payload cache + Fragment Window Builder 更合适。
- ZL-04 B1–B4/B3.1-C：已构成集成起始基线；真实 UDP ACK、8 片窗口推进、Path A→B、completion probe、最终 ACK 持久化已有端到端测试，不重新实现。
- NSP-01/02：已完成。
- P19、BATCH-AVD-01：已完成。
- ServiceRegistrationGate、ACK Receipt、Listener Runtime 等已存在或被主线演进版替代的核心机制，不因来源分支仍存在而重复移植。

### 2.3 分支专项审计已完成的范围

累计台账已完成以下六组独有增量详细审计，另完成 PR #21 的 PR 级测试审查：
1. P0 Primary Listener 平行分支：146 个独有提交、17 个净变化文件；不整体合并，F48–F51 为选择性候选；部分候选测试本身有错误断言/harness 问题。
2. R-Discovery：8 个独有提交、7 个净变化文件；关键 Snapshot fingerprint/rebind 语义在 Cross-Platform 后续版本有演进覆盖，但当前 integration 仍有 F03/F04 缺口。
3. Fragment Build Observability：16 个独有提交、4 个净变化文件；Timing 可选择适配，CPU WakeLock 暂缓，需真实能耗证据。
4. Build Identity / minimal package / Header Safety：逻辑线审计完成；F54–F57 的依赖闭包、符号链接、回滚、Token/ZIP 安全风险已登记，不整体合并。
5. Rescue2 Fragment Diagnostics：运行时代码和五个测试文件已在 integration；不再搬运。F59/G-M24 是当前同步诊断日志的性能/隐私风险，不是待吸收分支功能。
6. ZL03 Batch A：运行时及大部分测试已被主线替代；仅保留 F60 的 ACK-after-build/before-reservation Store race test 候选。
7. PR #21：只保留 F61 的 899-byte `chat.fragment` 测试增量；不吸收该分支专用 workflow filter。

**尚未完成：**其他 PENDING/SELECTIVE 分支的全部独有增量审查；INIT-04/Stage-0 继承链的全部独有测试/行为 disposition；PR #19 的 173 个路径在最新主线基线上的逐行 currentization。

## 3. PR / 分支状态的准确解释

- PR #20：已 squash merge，merge commit / integration runtime baseline 为 `69a035faad62d96dd06499d46d29d7de0b2d80d0`。Run #4631 候选验收 10/10；合并后 Run #4632 10/10。它只补接收连续性与 rejection-reason 分类测试，不修改协议/解码规则/运行时；**不证明历史现场 ValueError 根因已修复**。
- PR #21：当前 Open、非 Draft、Unmerged、mergeable；head `bed89f22bcc81a6adc2afbd64d3766f8c92dd866`，base 为当前 integration docs HEAD `9ba7d19f...`。精确 head Run #51759581004 的 10 项 checks 全部成功。它增加真实 UDP Listener 对合法 899-byte `chat.fragment` 的接收/ACK，以及同尺寸错误 HMAC 拒绝后继续处理合法包的测试；没有 runtime/protocol 修改。G-M26 仍建议加强 invalid packet 的唯一 message_id、无 ACK、无 Inbox row 断言。**未得到用户明确合并批准，不合并。**
- PR #17 仍 Open/Draft/Unmerged；其 ZL03 A–D 历史已进入 integration ancestry，不等于还要合并 PR。
- PR #18 Closed/Unmerged；ZL-04 已在 integration 起始基线。
- PR #19 Open/Draft/Unmerged；173 个文件清单存在，但不整体合并。

## 4. #4029 Test Escape Review：现有证据与真正缺口

### 4.1 已有现场证据，不得再说“日志未提供”

原始资料已存在并被多轮分析：
- `tempfs/rz/1217/4029/zte18-22`：设备日志及 `rescue2_runtime.log`（Blob `c79b4edd66e594ab6862a3b53508033e166f1484`）。
- `tempfs/rz/1217/4029/1225`：`device_log.txt`、`rescue2_runtime.log`。
- `tempfs/rz/1217/4029/1226/c1.log`–`c8.log`：昨天的分析、纠正与审计过程。

### 4.2 Android 发送侧 Test Escape 已确认

- 长消息 `add4ca81-bd79-4aeb-b558-afcbaf2075e8`：113,186 bytes / 378 fragments。
- 12/21 日志统计：1,798 条 FRAGMENT_BUILD_COMPLETED 中，3 条入队校验、1,651 次 target prebuild、144 次 ACK-window continuation；不能把 1,798 全算成重复 target prebuild。
- 另一日志窗口记录 1,508 轮 × 5 个待 ACK 目标 = 7,540 次完整 target prebuild；多轮没有可用发送端点，仍进行了昂贵的完整构建。
- 12/25 另一长消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61` 同为 113,186 bytes / 378 fragments，记录到 245 次完整 378 片构建。它与前述消息/日志窗口必须分开统计。
- 已定位旧代码基线 `6bd346eb9cbd642e920212b5c62a048d19ce18f4` 的测试逃逸点：完整目标分片预构建发生在真实路由/目标准入之前，相关测试没有约束无路由时禁止昂贵构建，也没有锁定跨重试 payload 复用。
- 当前 integration 已有 TargetBuildAdmission、message-level FragmentPayloadCache、按需 WindowBuilder，以及混合目标/真实 UDP/Path B/ACK 窗口测试。Run #4630 10/10 成功。
- 但当前回归没有直接重放 113,186-byte / 378-fragment、1,508 轮现场规模；候选 CI 绿灯不能代替现场规模 red/green。

### 4.3 Rescue2 接收侧证据必须单独看

12/25 日志中：
- 899-byte UDP 拒绝共 13 次：8 次明确 `authentication_failed`，另 5 次只有 ValueError、没有 reason_code。
- 同一 ZTE 发送的一条 17-fragment 消息（`7a86affc-a6b6-4dd2-81a3-c5de4426590b`）完整接收、逐片 ACK、重组、入库并发送 final ACK。
- 378-fragment 长消息没有完整交付证据；发送端后续虽验证 Rescue2 路由，仍未观察到最终 ACK。
- 899-byte 不是协议长度上限问题：当时上限 1,200 bytes；同一接收时段有 895/896-byte 分片正常接收，且后续测试证明合法 899-byte 包可通过。

两次 Rescue2 启动身份已由用户明确并核对：
- 17:22:48：integration `rescue2.py`，Build `20261126-1445`，Blob `018cb187a811c0ffe89ed58e1fec23bf09648ed4`；配套 core `0d947c83e3eb334c735b4c14506799d3bf06334d`。
- 17:34:15：`test/zte-init04-ready-gate-20261216` 的 `rescue2.py`，Build `20261216-1700`，Blob `9272946eed57932958c04917a3389e46c738c10d`；配套 core `b027656adec09dc84125783fd5ac9105fa62fb09`。
- 两版外围能力不同（实例/构建身份、端口配置、诊断、Stop Event、恢复 worker 等），但 `decode_packet()` 的关键 HMAC 流程没有发现明显差异。不能把换版本当成认证修复。
- 尚未把每个拒绝 datagram 与 Android 的 message_id/fragment_index 对齐；没有原始被拒绝数据报或两端签名输入摘要，也没有确认两次运行的 `RESCUE_SECRET` 一致性。

### 4.4 #4029 当前判定

`PARTIALLY_MAPPED / ANDROID_ESCAPE_CONFIRMED / RESCUE2_AUTH_FAILURE_OBSERVED / ROOT_CAUSE_UNCONFIRMED / RED_GREEN_PENDING`。

未完成项：
1. 精确安装 APK SHA、设备/网络/操作步骤与对应消息时间线绑定。
2. 对 Android 发送端与 Rescue2 接收端建立同一 datagram 的安全认证对照（字段摘要、长度、message_id、fragment_index、签名输入摘要、接收端重算摘要；不记录密钥/正文）。
3. 在已知旧版本上形成可重复的 known-bad red，在修正版本上形成 corrected green；覆盖现场 378 片和关键重复构建约束。
4. 确认强制 CI gate 能稳定捕获这个逃逸，而不只是一般长消息成功。

#4029 P0 不关闭；但理由是 red/green 和现场关联证据未闭环，不是原始日志缺失。

## 5. Stage-0 / Python Listener：已审计与未授权边界

- `test/stage0-cross-platform-faults-20261218` 是 INIT-04 → Recovery → Three-Service 线性谱系的最终审查入口；Recovery/Three-Service 只做历史追溯，不各自重复完整审查。
- Cross-Platform 三服务 E2E 目前仍不完整：当前集成有 pairwise process/UDP 和长分片测试，但缺一个同时启动 `server2.py + chat.py + rescue2.py` 的完整生产拓扑测试，尚未组合 proxy 模式、共享生产 DB、378/517 分片、Rescue2 反向发送、发送/接收进程重启和三服务优雅关闭。
- 候选 Stage-0 有独立进程/端口/恢复测试；source-equivalent SHA `da36a6bf...` 的 CI 10 项成功、1 项跳过（Android Build），不能把它说成最终 Cross-Platform HEAD 的精确 CI，也不能视为 Stage-0 Exit。
- 当前 Python 服务仍有 1 秒 polling/wait、缺统一 Stop Event/端口隔离；U28/U39 endpoint provenance 与原子授权快照必须先解决，不能先启用新的恢复发送。
- F62/F63/F64 是 Stage-0 组合 E2E、事件/截止时间恢复 Worker、跨平台 shutdown 的候选与缺口。
- WS-ARCH Python Listener 专项审计已完成静态分析与设计收敛（报告：`PYTHON_LAN_P2P_LISTENER_RELIABILITY_AUDIT_20261226.md`），但没有故障注入/CI/AVD；Stage-0 仍 IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT；WS-ARCH 保持 PAUSED。没有实施授权。

## 6. 分支/功能审计的真实完成度

| 层级 | 当前结论 |
|---|---|
| 44 个远端分支清点 | 完成 |
| 44/44 分支 HEAD、谱系、初步 disposition 登记 | 完成 |
| 六组独有增量专题审计 + PR #21 PR 级审查 | 完成 |
| 44 个分支的全部独有提交/测试/语义差异 | 未完成 |
| PR #19 173 路径历史 inventory | 完成 |
| PR #19 在最新 integration 基线上的 173 行逐项 currentization | 未完成；此前只映射了 30 个主线变化路径 |
| 已接受功能的逐批吸收与验收 | 进行中；不能等同于审计结论 |
| Stage-0 Exit / 真机发布验收 | 未完成 |

## 7. 后续唯一工作计划

### P0 — 先完成 #4029 Test Escape Review
复用上述日志和已有统计，不重读全部历史日志、不要求用户重新上传。补齐 APK SHA/消息时间线、现场规模 red/green 和强制 CI 逃逸门禁。不得先做猜测性协议修复。

### P1 — Rescue2 认证失败的同包对照
以 8 次 authentication_failed 为已知事实、5 次未分类 ValueError 为未知；构建受控 PC/CI 复现，记录 Android 发送签名输入摘要与 Rescue2 重算摘要，逐个包关联。不得扩大 1,200-byte 限制、放宽 HMAC、改变分片尺寸来“试修”。

### P2 — CI / 双 AVD 综合矩阵复核
复用已通过 N1/N2/N4/N5/N6 和 N3 CI 11/11 证据；重点核对 SHA、实际执行/skipped、artifact/XML 与真实缺口。只补缺，不重跑已证明且未变更的项目。

### P3 — 阶段性真机验收
仅当前置证据满足后开展；设备、拓扑、APK SHA、日志和场景绑定。聚焦 AVD 无法替代的 OEM、真实无线、VPN、Hotspot、STA+AP、多网络与发布风险。

### P4 — PR #19 剩余候选按既定顺序收敛
先做 PR19 173 行最新基线 currentization；再按 POSIX server2 shutdown/port release/SQLite integrity → Windows server2 native shutdown/Peer handshake/UDP release → Windows UDP Listener/ICMP reset/port isolation，逐项审查和适配。不得整分支合并。

### 长期候选吸收顺序（只作为审查/提案，不构成实施授权）
- Batch A：协议字节一致性、显式目标准入、ReplayGuard、F60 Store race。
- Batch B：PathSet/Primary Listener admission、Snapshot fingerprint、READY/STARTING、失败发布保护、F46–F51。
- Batch C：Fragment selective-hole、ACK bitmap dedupe、attempt reservation、quota fairness、跨 Path 接收测试。
- Batch D：Python Recovery Worker / endpoint authority（U02/U03/U04/U06/U07/U08/U28/U39/U40、F62/F63/F64）。
- Batch E：Build Identity / minimal package / Header Tool；先解决 F54/F56 安全闭包。
- Batch F：Diagnostic Bundle，保持延后，先完成脱敏、容量、上传授权和失败隔离审查。

所有候选都需用户逐批复核与明确授权；不把“列入候选”视为批准合并或实施。

## 8. 永久执行约束

- 一批完整修改、整体 diff review、一个集中提交，再触发必要 CI；不再逐文件小提交刷 Actions。
- “CI 未到终态 = 本轮未完成”；记录精确 SHA、每个 Job 的 success/failure/skipped。
- 不以候选分支 CI 代替当前 integration CI，不以 CI 绿灯代替真机现场修复。
- 不重复 P19、NSP、ZL-03/04、BATCH-AVD-01、PR #20 已完成成果。
- 不整文件覆盖 `TrackingService.java`；优先窄职责组件，避免增加 TrackingService 复杂度。
- 保持事件驱动、近零空闲能耗；不新增重复 Timer/Worker，不以 1 秒轮询替代 deadline/event。
- 生产 runtime 冻结，除非候选证据满足门禁且另获明确晋级授权。


## 9. 分支谱系优先审计与小到大收敛（2026-12-26）

长期规则见 [BRANCH_LINEAGE_FIRST_CONVERGENCE.md](BRANCH_LINEAGE_FIRST_CONVERGENCE.md)。后续不默认逐个分支从零审计：先核实 Git ancestry/merge-base/继承完整性，再审查相邻谱系节点的独有增量，并与当前 integration 代码、测试和已吸收成果对照。

默认从小型、独立、低耦合、可单独验证的增量开始，逐步推进到中型和大型、高集成度分支。顺序受依赖与风险约束，不机械按代码量排序；继承关系不构成质量证明或合并批准。每项增量明确记录 ABSORB、PARTIAL、SUPERSEDED、REJECT、DEFER、NO_DELTA 或 UNREVIEWED。

下一接续点：复用现有 44 分支清点和专题审计结果，整理“继承关系图 + 独有增量规模 + 依赖 + 小到大吸收顺序”。此项尚未完成，不能把规则建立误报为分支图已完成。
