# PC Rescue2 无法接收 Android 群聊消息：双端源码回归调查（2027-01-01）

## 1. 状态与治理边界

- **调查状态：** READ-ONLY SOURCE + FIELD-LOG ANALYSIS COMPLETE / ROOT CAUSE PARTIALLY CONFIRMED / FIX NOT STARTED。
- **现场问题：** PHONE-ISSUE-0002（与 Production 权威真机台账同步）；REAL-001（真机问题索引）。
- **测试逃逸审查：** TEST-ESCAPE-PHONE-ISSUE-0002，OPEN。
- **本报告归属：** Integration 的实现/验证证据；Production 权威状态与现场问题索引仍以 `feature/lan-p2p-v2-only` 的 `GOVERNANCE_MASTER.md`、`REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md` 和 `PHONE_FIELD_TEST_LEDGER.md` 为准。
- **授权边界：** 本轮只读分析和文档整理。没有修改运行时代码、测试代码、workflow、构建配置、数据库 schema；没有触发 CI、创建分支、合并 PR、部署、安装 APK、重启服务或操作真机。
- **后续修复基线：** 必须从修复开始时的最新 `integration/device-finder-mainline` HEAD 分支内实施；不得从 Android V2520 的旧 SHA、PC 现场 SHA、Production 分支或历史测试分支另起修复基线。每次实施前重新读取 Integration HEAD，并记录 exact base SHA。

## 2. 精确基线与证据等级

| 端/用途 | 基线 | 说明 |
|---|---|---|
| Android V2520 | `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8` | 标签 `20261229-0842-V2520`；0842 为 UTC+8。Build APK #4953 的 Job 在 2026-12-29 08:41:59 UTC+8 开始、08:44:23 结束，时间高度吻合。此映射为强关联，除非 APK 内部 BuildInfo/签名产物进一步绑定，不能称为 APK 字节级证明。 |
| PC 现场最后运行源码 | `9ac4fc65f6a7f54d3684d85f7c7c97e58aaaa3fd` | PC 最新启动日志为 2027-01-01 13:38:39 UTC+8；此前最近 Integration 提交为 13:37:26。日志自身 `git_commit=unavailable`，因此这是依据现场“最后运行当前 Integration 最新版”陈述与提交时间建立的源码基线，不是日志内嵌 SHA。 |
| 调查时最新 Integration HEAD | `22a4d80e35a045e675930876329c2305911e2b37` | 当前分支 ref 查询结果。PC 启动后 HEAD 又有提交；逐文件 Blob 比较确认 `rescue2.py`、`lan_p2p_network_paths.py`、`requirements-lan-p2p.txt` 与 PC 启动时基线相同。`lan_p2p_core.py` 后续仅补入 `import uuid`（提交 `88285944`），与本次 ingress Path/HELLO ACK 失败无关。 |
| Production 权威分支 | `aebdf74b02385f5a4c425c6039a76658a61dfccc` | 调查时 Production 分支 HEAD。Production 运行时代码未修改；其旧版 PC 接收路径仍使用普通 `recvfrom/sendto`，Path 枚举是可选广播候选，并保留有限广播兜底。 |

### 证据分层

- **现场直接事实：** 1 月 1 日 PC 日志、Android ZTE/Redmi Note 8/Redmi 4X 日志；用户确认 PC LAN IP、v2rayN 状态、尝试过不同 Rescue2 目录/版本，以及最后运行 Integration 最新版。
- **源码已确认：** Integration Windows ACK 发送前要求有效 ingress Path；Path 枚举依赖 psutil；当前 Listener 未复用启动时 Path 快照；Android 固定目标发送必须有当前已验证 Peer×Path Route。
- **强关联但未完全证明：** 12/26–27 Path-bound 改造与 1/1 现场 ACK 失败的时间/行为关联。
- **未知：** 现场具体是哪一项造成 Path None（psutil 未安装/接口枚举失败/ifindex 或 IP_PKTINFO 对应失败）；Android V2520 的 APK 字节与 Git SHA 的密码学绑定；PC 现场 DB 文件路径和目录间是否共享。

## 3. 现场历史对比：功能回归证据

同一真实 PC LAN IP `192.168.1.178`、UDP 监听端口 8889：

| 日志日期 | PC 行为 | 对讲接收证据 |
|---|---|---|
| 12/12 `rz/1213/rescue2_runtime.log` | 历史版本 | 170 UDP packets；56 `chat.message`；56 条持久化 |
| 12/15 `rz/1215/3857/rescue2_runtime.log` | 历史版本 | 178 UDP packets；17 `chat.message`；17 条持久化 |
| 12/16 `rz/1216/3973/rescue2_runtime.log` | 历史版本 | 42 UDP packets；5 `chat.message`；11 `chat.fragment` |
| 12/25 `rz/1217/4029/1225/rescue2_runtime.log` | 历史版本 | 45 UDP packets；19 `chat.fragment`；17 分片 ACK；3 最终 ACK 成功 |
| 1/1 `rz/270101/rescue2_runtime.log` | 最后运行 Integration 最新版 | 27 `peer.hello`；54 `peer_hello_ack_send_failed`；0 `chat.fragment` / `chat.message` 处理事件 |

12/25 Listener 日志有 `beacon_sent=3`、`subnet_broadcasts=255.255.255.255`；1/1 有真实 LAN IP 但 `subnet_broadcasts=` 为空、`beacon_sent=0`。这是功能退化的现场证据，不代表已证明具体根因。

PC 1/1 两次启动的关键数据：

| 时间（UTC+8） | PID | runtime_instance_id 前缀 | local_ip |
|---|---:|---|---|
| 13:05:33 | 17112 | `331e3deb` | `172.18.0.1` |
| 13:38:39 | 5836 | `c46e5889` | `192.168.1.178` |

两次均见真实 IP `192.168.1.178`；两次 `subnet_broadcasts=` 空、`beacon_sent=0`，并出现 HELLO ACK 的 `PathMetadataUnavailable`。用户已确认 PC 当时运行 v2rayN，且曾尝试不同版本/目录；不得把虚拟接口 IP 擅自归属 v2rayN，也不得把真实 LAN IP 误判为虚拟地址。

## 4. PC Integration 接收与 ACK 故障链

### 4.1 Path-bound 变更

- `81a9b12c65d216b95e11085f7a0c8027bc1361fb`（12/26）：引入本机 UDP ingress Path 元数据。
- `6dc11e73b799174bfbe64f4547b942beefb20184`（12/27）：HELLO ACK、challenge、message ACK、fragment ACK 等由普通 `sendto()` 改为 `send_datagram_on_path(..., ingress_path)`；同时移除旧启动广播兜底。
- 后续 `56184a0`、`58b32c6`继续收紧相关 Path 绑定。

此改动提高了本机出口接口授权精度，但把原先“收到合法数据报即可按来源地址回包”的能力变成“必须取得并验证本机 ingress Path 才能回包”。这对 Windows 多接口/虚拟接口场景引入兼容性要求。

### 4.2 现场错误位置

Integration `rescue2.py::udp_listener()`：
1. UDP socket bind `0.0.0.0:8889`；
2. 初始化 Packet Info；
3. 枚举 IPv4 Paths 和广播地址；
4. 接收数据报并解析 ingress Path；
5. 将合法 v2 packet 提交给 dispatcher；
6. HELLO 处理要求用该 ingress Path 回 ACK。

本次抛出 `PathMetadataUnavailable`，说明传给 `send_datagram_on_path()` 的 `ingress_path` 已经是 None；不是已有 Path 后 `WSASendMsg` 返回错误。

### 4.3 为什么真实 IP 可见但 Path 为空

- `get_all_local_ips()` 与 `enumerate_ipv4_paths()`是两套不同机制。前者能记录真实 IP，不代表后者成功。
- `enumerate_ipv4_paths()`依赖动态导入 `psutil`；ImportError 或接口查询异常会静默返回空集合。
- Windows `if_nametoindex()`失败时会留下 index=0 的 Path；后续 Route 字段验证要求 index>0。
- Beacon 要求 Path 同时具备有效广播地址和有效 Route 字段；因此广播列表可能为空或 Beacon 为 0。

### 4.4 已确认的部署契约缺口

- `requirements-lan-p2p.txt`包含 `psutil>=5.9,<8`。
- `requirements-rescue2-admin.txt`只有 cryptography，不包含 psutil。
- `tools/package_python_component.py`不把第三方依赖放进部署 ZIP；部署说明说第三方包不随包分发，但没有强制/验证安装 LAN-P2P requirements。

结论：部署契约缺口已确认；现场是否缺 psutil 未确认。不能将“psutil 未安装”写成现场根因。

### 4.5 Path 快照与 Windows 测试覆盖

- Listener 启动时已有 `interface_paths`，但 Windows `recv_datagram_with_path()`调用没有传入该快照；缺省时每个数据报会重新执行 `enumerate_ipv4_paths()`。
- 这增加数据报热路径的接口枚举工作，并可能使一个 Listener 生命周期内使用不一致的接口视图。
- 现有 Windows Packet Info smoke test主要覆盖 loopback/构造 Path；未覆盖真实 LAN + 多虚拟接口 + ifIndex + wildcard listener + 真实 HELLO/ACK 完整路径。

## 5. 关键区分：Path=None 不等于 PC 丢弃消息

当前 Integration 的 `recv_datagram_with_path()`即使 ingress Path 解析失败，仍返回 data 和 remote addr，Listener 可继续解码并提交 packet dispatcher。

PC 收到 `chat.fragment`后的处理顺序是：
1. 检查目标 Peer、来源端口和 message_id；
2. `store_incoming_chat_fragment()`持久化分片；
3. 记录持久化结果；
4. 再尝试 Path-bound fragment ACK。

因此，如果手机已将 `chat.fragment`送达 PC，即使 ACK 回发失败，通常也应留下分片接收/存储事件。

1/1 PC 日志没有任何 `chat.fragment` 或 `chat.message`处理事件。因此 Path None 直接解释 HELLO ACK 失败，但**不能单独解释数据报为何完全没有到达处理链**。还需解释 Android 为什么没有发送 payload。

## 6. Android V2520 群聊发送链

### 6.1 现有机制，不需要重做架构

V2520 的 Android 群聊使用：
- 首次发现窗口广播；
- 固定收件人逐 Peer 单播；
- 每个 Peer 独立 ACK；
- 长消息分片、ACK 位图和选择性补发；
- 已 ACK Peer 跳过，不阻塞其他 Peer。

这与 Python Rescue2 的单目标、多目标、首次发现广播、固定目标重试模型在行为上相容。当前没有证据支持另起一套群聊架构。

### 6.2 Route 是发送授权，不是 IP/数据库记录

`TrackingService.resolveLanChatTargetRoutes()`把 SQLite endpoint 当作定向 challenge 候选，不把它当 payload dispatch 授权。固定目标必须取得当前有效 Peer×Path RouteBinding，并通过 `isDispatchEligible()`；发送器还会在最终发送时复核 Path Lease、Listener、Socket、Generation 和 Route binding。

这项安全边界不应为恢复群聊而放宽。

### 6.3 为什么 PC 只收到 HELLO，没有群聊 payload

当消息已有固定收件人时，Android 不会无条件广播 payload。固定目标若没有当前有效 Route，就不能进入单播 dispatch；系统会保留 Outbox 并继续发现/挑战流程。

因此当前现场链条高度吻合：
PC 收到 HELLO → PC ACK 因 ingress Path 不可用而失败 → Android 无法完成对应 Route admission → 固定目标没有 dispatch eligibility → PC 收不到 `chat.fragment`。

这是能解释“PC 有 HELLO，但没有任何聊天分片”的跨端因果链。尚缺同一 nonce/challenge 的逐条关联日志，故整体因果标记为 LIKELY，而非完全复现证明。

## 7. 第二条独立问题：PC Peer ID 漂移

Integration 的 `PEER_NODE_ID`从组件目录下的 `chat_dedup.sqlite3`读取/生成；稳定性边界是数据库文件，不是 PC 硬件。

用户确认曾在不同目录运行不同 Rescue2 版本。若不同目录没有沿用同一 DB，就可能生成不同 Peer ID；复制/迁移同一 DB 则可能保持 ID。

ZTE 现场：
- 旧身份：`rescue2-e863f19023bb48eaad95b2b0ca20d100`；
- 新身份：`rescue2-843e809e20c544aa82c9b6315fe13743`；
- 对旧身份定向挑战出现 `DIRECTED_PEER_MISMATCH` 8 次；
- 新身份又能通过其他挑战建立 Route。

这是现场身份不匹配的直接证据；“不同目录未共享 DB 导致变化”是高度合理但尚未由现场 DB 文件确认的解释。Android 拒绝身份不匹配是正确安全行为，不应删除。

## 8. 问题分类与根因置信度

| 项目 | 分类 | 置信度 | 结论 |
|---|---|---|---|
| PC Path-bound ACK 失败 | Integration 运行时回归 | HIGH correlation / exact subcause UNKNOWN | Path 元数据改造后，现场收到 HELLO 但无法取得 ingress Path；具体是 psutil、接口索引还是 IP_PKTINFO 未确认 |
| Android 不发送固定目标 payload | 跨端机制结果 | LIKELY | 当前 Route 准入策略解释了无 payload；需要挑战 nonce 关联进一步证明 |
| PC Peer ID 变化 | 身份/部署问题 | MISMATCH CONFIRMED / DB cause LIKELY | 两个身份和 mismatch 事件直接可见；DB 分目录原因待 DB 证据 |
| Windows 测试漏检 | 测试覆盖缺口 | CONFIRMED | 现有 loopback/模拟 Path 测试没有覆盖真实多接口 Windows LAN 完整链 |
| Production 代码是否同样有 Path-bound 回归 | 不适用/未发现 | NOT PRESENT IN CURRENT PRODUCTION SOURCE | 当前 Production 仍是普通 recvfrom/sendto 和有限广播兜底；不把 Integration 运行时回归误报成 Production 代码回归 |

## 9. 代码成本与最小修复边界（尚未授权实施）

| 修复方向 | 预期收益 | 预计代码成本 | 风险/约束 |
|---|---|---|---|
| 明确安装/检查 psutil 运行时依赖 | 避免半工作状态和静默空 Path | 低 | 安装流程/部署文档/启动诊断；不能只加 fallback 掩盖依赖 |
| 复用 Listener Path 快照并按网络事件更新 | 一致 Path 视图，避免每包重枚举 | 低–中 | 网络切换时必须及时刷新，不能长期使用陈旧接口快照 |
| 补足 Windows Packet Info 诊断 | 精确区分 no packet info、ifIndex、目的地址、枚举失败 | 低–中 | 只增加被动诊断；不得周期轮询 |
| Windows 真实多接口 E2E/故障注入 | 捕获同类回归 | 中 | 需要稳定可重复的 Windows runner 拓扑或受控模拟 |
| DB 身份迁移/部署契约 | 避免升级/换目录导致 Peer ID 漂移 | 低–中 | 必须保留身份真实性，禁止放宽 Android identity check |
| Android Outbox Route 恢复时机核查 | 恢复后尽快重新投递 | 低–中 | 保留固定收件人语义、逐 Peer ACK 和选择性补发 |

不得把“Path=None 时退回无条件 sendto/广播所有 payload”作为修复。目标是识别并授权真实 ingress Path，而不是移除身份和 Path 安全边界。

## 10. 四项验收条件

| 维度 | 必须满足的验收 |
|---|---|
| 安全 | Peer ID、challenge nonce、端点、Path fingerprint、Listener generation 均可验证；不因兼容性而接受身份不匹配或任意 IP |
| 可靠 | 多目标逐 Peer 独立投递；ACK/分片位图/选择性补发有效；单个 Peer 失败不影响其他 Peer |
| 有效 | PC 在历史已支持的真实 LAN 场景重新收到 Android 群聊；消息持久化、最终 ACK 与 Outbox 状态一致 |
| 即时 | 事件驱动的 Path refresh / Route recovery；不引入 idle polling、重复全局扫描或无界重试；空闲成本不回退 |

## 11. 测试逃逸与后续门禁

必须补齐 known-bad red proof 和 fixed green proof：
1. Windows wildcard listener + Packet Info + 真实 LAN 接口 + 多虚拟接口；断言真实数据报映射到正确本机 Path。
2. psutil 缺失、接口枚举异常、if_nametoindex 失败、IP_PKTINFO 缺失/截断分别注入；每种必须产生可区分诊断，不能静默表现为“监听正常”。
3. 运行完整 HELLO → ACK → directed challenge → Route activation → Android fixed-target chat.fragment → PC durable fragment store → fragment ACK → final ACK。
4. Path generation/接口变化时，旧 Path 必须失效，新 Path 事件驱动刷新；不能复用陈旧 Path。
5. PC DB 换目录/升级/迁移测试，验证身份稳定策略和显式迁移；不得自动信任新 Peer ID。
6. Android 固定收件人快照、Route 不可用、Route 恢复、Outbox retry 和已 ACK Peer 隔离测试。
7. Windows + Linux Python suite、Android unit、双/三节点 E2E（按场景必要性）、完整 Build APK workflow 全部 Job 终态；最后再安排真机复验。

### 资源与能耗要求

- 不增加常驻线程、每包全接口扫描、周期轮询、重复 Listener/Socket、额外 MulticastLock/WakeLock。
- 网络变化和明确挑战/Outbox 事件触发 Path/Route 恢复。
- 有界重试并在无待处理工作时休眠。
- 必须报告新增代码行数、删除行数、生产代码净成本、测试成本，以及 CPU/wakeup/traffic/battery 实测状态；没有实测不得宣称 near-zero energy。

## 12. 当前处置与下一步

- PHONE-ISSUE-0002 / REAL-001：OPEN / INVESTIGATING。
- TEST-ESCAPE-PHONE-ISSUE-0002：OPEN。
- U01–U39 审计闭合台账不受影响；本现场问题不自动生成新的 U 编号。
- Production runtime 保持冻结；本报告不授权同步或修改 Production。
- 后续实施必须从**实施开始时最新 Integration HEAD**出发，先整批完成最小修复与自审，再进行红/绿测试和完整 CI；不得回退到旧 SHA 开发，也不得为此新建分支，除非之后有明确必要性与授权。


## Addendum 2027-01-01 — Full-log cross-check, count correction, and identity evidence

The subsequent full-log inventory is tracked in `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`. That report is the current cross-device analysis ledger and supersedes this report where it adds broader device evidence.

**Count correction:** the PC log contains 27 actual `peer_hello_ack_send_failed` events plus 27 corresponding traceback headers. The earlier “54 failures” count double-counted the traceback headers. Correct actual send-failure count: **27**; `peer_hello_ack_sent=0`.

**Causal-model refinement:**
- Android field logs show 14 Route-verified events for the new PC identity `rescue2-843e809e20c544aa82c9b6315fe13743` (ZTE 11, Redmi Note 8 3), while the PC runtime log records all 27 inbound HELLO ACK attempts failing. The PC log lacks per-challenge nonce correlation and Android logs lack PC `runtime_instance_id`; this discrepancy remains unresolved and may involve another process/response path. Do not claim every cross-end route attempt failed.
- The field logs also show ZTE identity rollover from `ZTE_A2023BH_929b` to `ZTE_A2023BH_a631`. Android derives its Peer ID from model + Android ID suffix persisted in SharedPreferences. Fixed-recipient Outbox snapshots do not automatically rebind to a newly discovered Peer ID. This is an independent delivery blocker and must be analyzed without weakening identity checks.
- The broader log review identified a separate Redmi Note 8 location outage, a first-start PC log-upload endpoint mismatch, two HTTP-200/HTML response parse failures, and periodic wake-source cost candidates. See the full-log report for evidence and confidence boundaries.

This addendum does not authorize code changes or CI/AVD execution.