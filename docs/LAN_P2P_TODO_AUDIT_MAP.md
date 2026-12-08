# LAN P2P TODO 分组审计映射

更新：2026-12-08（P4-10 初步分组映射）

## 1. 审计范围与权威边界

- 本映射以生产仓库 `shua00/rebackmyphone3` 的 `docs/LAN_P2P_TODO.md` 为审计对象；本次读取分支：`feature/lan-p2p-v2-only`。
- TODO 是长期 backlog，不是当前执行授权。全局阶段、优先级、只读边界以 `GOVERNANCE_MASTER.md` 为准。
- 测试仓库 `shua00/rebackmyphone3test` 中同名文件是测试侧文档副本/工作记录，不取代生产仓库作为生产状态权威来源；两份文件内容及 Blob SHA 不同，不能仅凭统计相同认定镜像一致。
- 本轮只做标题/文本级初步分类和结构映射。**没有逐条完成生产源码、候选分支、CI、真机证据核验；没有修改任何 checkbox。**

## 2. 快照统计

| 项目 | 结果 |
|---|---:|
| Checkbox 总数 | 574 |
| 已勾选 | 335 |
| 未勾选 | 239 |
| 二级主分组 | 65 |
| 三级及更深标题节点 | 20 |
| 全部标题节点 | 85 |
| 含未勾选项的二级主分组 | 56 |
| 主分组类别初判 A/B/C/D/E（P4-11人工复核后） | 12/44/3/3/3 |

生产 TODO Blob SHA：`1834f615bb248a57feb0d860e1030289cfddc1cd`。

**计数口径纠正：**此前 P4-09 阶段性记录将标题分组数记为 74；本次按 Markdown 标题层级重新解析，实际为 65 个二级主分组、20 个下级标题节点，共 85 个标题节点。原有 574/335/239 checkbox 统计不受影响。此前的 74/65 标题分组口径不再沿用。

类别定义（仅初判）：
- **A — 当前架构约束/验收门槛候选**：原则、契约、安全、生命周期、协议、拓扑和性能边界。
- **B — 历史实施/验证记录候选**：按批次、日期、CI 或代码推进记录的历史事项。
- **C — 历史缺陷/修复记录候选**：缺陷、回归、兼容性问题及其修复记录。
- **D — 未决设计/待验证事项候选**：尚未定案、下一步、剩余计划或证据不足事项。
- **E — 未来功能/backlog 候选**：明确后续阶段、扩展功能或当前阶段不应提前实施的事项。

同一分组内可能混有不同性质的 checkbox；类别仅用于安排下一轮核验，**不等于该组所有条目均属于同一状态**。

## 3. 分组映射

| # | 二级主分组 | 项数 | 已勾选 | 未勾选 | 初判 | 下属标题节点（各节点局部统计） |
|---:|---|---:|---:|---:|:---:|---|
| 1 | 网络感知落地与 #1035 回归基线（P0） | 6 | 0 | 6 | A | — |
| 2 | 新增 P0 架构目标：统一网络感知与自适应路由 | 18 | 9 | 9 | A | — |
| 3 | 2026-11-27 多 Listener runtime 审计结论（历史记录；当前状态见下方批次 B/C 更新） | 8 | 6 | 2 | B | — |
| 4 | 历史估算：到首次真机验收的剩余批次（2026-11-27；已失效） | 0 | 0 | 0 | D | — |
| 5 | 历史优先级快照：四级优先级（2026-11-27） | 0 | 0 | 0 | B | — |
| 6 | 历史批次与验收状态快照（2026-11-26） | 0 | 0 | 0 | B | — |
| 7 | P0 产品闭环验收 backlog：发现、配对、网络恢复与综合回归 | 10 | 9 | 1 | A | — |
| 8 | 第 4 批：网络恢复与交互闭环 | 5 | 3 | 2 | B | — |
| 9 | 通信安全与性能模式 | 7 | 4 | 3 | A | — |
| 10 | P2 封存成果：真机验收诊断模块（独立、可关闭、可复用） | 14 | 7 | 7 | B | — |
| 11 | P2 封存成果：多端诊断数据汇总通道（独立于文件传输） | 9 | 5 | 4 | B | — |
| 12 | 多设备与跨端验收矩阵（必须独立判定） | 8 | 1 | 7 | A | — |
| 13 | P2 封存成果与后续 TODO：Rescue2 超级管理权限 | 11 | 4 | 7 | E | — |
| 14 | 长消息聊天分片发送与确认 | 11 | 7 | 4 | B | — |
| 15 | 后续阶段 | 3 | 0 | 3 | B | — |
| 16 | P1/P2 边界：Rescue2 日志拉取与多手机遥控诊断 | 14 | 2 | 12 | B | — |
| 17 | P3 后续 TODO：实时语音对讲与语音消息（P0 真机验收通过前不实施） | 11 | 0 | 11 | E | — |
| 18 | P2 封存成果：Rescue2 独立管理员诊断任务协议 | 9 | 5 | 4 | A | — |
| 19 | P0 网络拓扑扩展 backlog：安卓热点主机 / 客户端 / 无互联网局域网 | 24 | 4 | 20 | E | 必须支持的拓扑（6项，0/6）；实现约束与技术路线（8项，0/8）；历史代码推进记录（2026-11-27）（6项，4/2）；热点专项验收报告必须单列（4项，0/4） |
| 20 | 统一 LAN P2P V2 网络架构与跨平台兼容矩阵（2026-11-27 新增） | 18 | 0 | 18 | A | 一、统一分层架构（10项，0/10）；二、网络接入与特殊拓扑兼容矩阵（0项，0/0）；三、跨平台节点组合验收矩阵（强制）（8项，0/8）；四、实施顺序与范围控制（0项，0/0） |
| 21 | 本批推进记录（2026-11-27）：Python 离线接口枚举第一步 | 9 | 5 | 4 | B | — |
| 22 | 下一批推进记录（2026-11-27）：Android 网络路径绑定边界第一步 | 8 | 4 | 4 | B | — |
| 23 | 下一批推进记录（2026-11-27）：Android 监听器路径快照接入第二步 | 9 | 5 | 4 | B | — |
| 24 | 本批推进记录（2026-11-27）：配对控制出站 TCP 路径绑定 | 10 | 7 | 3 | B | — |
| 25 | 本批推进记录（2026-11-27）：Python 跨平台接口绑定适配第一步 | 7 | 5 | 2 | B | — |
| 26 | 本批推进记录（2026-11-27）：Android 文件 TCP 出站路径快照统一 | 7 | 4 | 3 | B | — |
| 27 | 本批推进记录补充（2026-11-27）：Python 文件 TCP 路径绑定接入 | 7 | 5 | 2 | B | — |
| 28 | 本批推进记录（2026-11-27）：Python 文件传输监听器路径生命周期 | 8 | 5 | 3 | A | — |
| 29 | 范围修正（2026-11-27）：暂不支持 macOS | 5 | 4 | 1 | B | — |
| 30 | Python 文件传输生产宿主审计（2026-11-27） | 8 | 5 | 3 | B | — |
| 31 | 第一批推进记录（2026-11-27）：Python 文件接收服务骨架与逐设备信任接入 | 9 | 5 | 4 | B | — |
| 32 | 第一批次收尾与代码层完成记录（2026-11-27） | 8 | 5 | 3 | B | — |
| 33 | 第二批次推进记录（2026-11-27）：Android/Python 协议黄金向量 | 5 | 3 | 2 | A | — |
| 34 | 第二批次推进补充（2026-11-27）：帧协议跨语言一致性修正 | 7 | 5 | 2 | A | — |
| 35 | 第二批次推进补充（2026-11-27）：VERIFYING 状态崩溃恢复语义对齐 | 6 | 6 | 0 | B | — |
| 36 | 第二批次推进补充（2026-11-27）：重复 Offer / Chunk 幂等性 | 4 | 3 | 1 | B | — |
| 37 | 第二批次推进补充（2026-11-27）：取消清理语义对齐 | 4 | 4 | 0 | B | — |
| 38 | 第二批次推进补充（2026-11-27）：ACK 未被发送端观察后的跨连接恢复 | 2 | 2 | 0 | B | — |
| 39 | 第二批次推进补充（2026-11-27）：损坏 receipt、多页 Missing 与终态重放 | 13 | 11 | 2 | B | — |
| 40 | 第三批次推进（2026-11-27）：Android↔Python 双向真实 TCP 互通 | 5 | 4 | 1 | B | — |
| 41 | 第四批次并行推进（2026-11-27）：Android 热点 AP 本地接口路径 | 6 | 5 | 1 | B | — |
| 42 | 第五批次并行推进（2026-11-27）：Python 宿主网络路径自动刷新 | 17 | 15 | 2 | B | — |
| 43 | 第六批并行推进（2026-11-27）：Android 聊天 Listener 精确 STA 绑定 | 21 | 12 | 9 | B | 批次 A（2026-11-27）：单 Listener 生命周期实例化（9项，6/3）；批次 B 进展：AP/local-interface 路径规划（尚未完成第二 Listener）（7项，3/4） |
| 44 | 2026-11-27 批次 B/C 状态修订 | 6 | 3 | 3 | B | — |
| 45 | 2026-11-28 历史日志问题复核（代码核查，不等于真机验收） | 13 | 12 | 1 | B | 历史问题 1：固定收件人部分 ACK 后长期补发（6项，6/0）；历史问题 2：UDP 对讲长消息单包上限（7项，6/1） |
| 46 | 2026-11-28 三手机真机测试与修复记录 | 20 | 13 | 7 | C | 真机观测（0项，0/0）；本轮代码修复（代码/CI，不代表真机复验）（10项，10/0）；仍未通过/下一步（7项，0/7）；追加：发现链路诊断与 rescue2 多网卡广播（2026-11-28）（3项，3/0） |
| 47 | 文件传输双模式与远程策略（新增 P0 架构契约） | 10 | 3 | 7 | A | — |
| 48 | 批次 C 追加审计：peer.ack 持久化与 RouteBinding admission 顺序 | 5 | 2 | 3 | B | — |
| 49 | #1035 与 V2 握手差异复核（本轮继续审计） | 7 | 4 | 3 | B | — |
| 50 | #1035 普通 LAN 对讲回归：固定目标 endpoint fallback 差异（2026-11-28） | 8 | 4 | 4 | C | 兼容 fallback 的数据证据边界补充（0项，0/0） |
| 51 | #1035 单 Listener 历史 endpoint 兼容 fallback：实现进展（2026-11-28） | 29 | 19 | 10 | C | 最新验证结果补记（run #1954）（4项，3/1）；Registry admission 安全窗口收口（DB v15）（6项，5/1）；Android 日志保留与 Outbox 高频重试专项（2026-11-28）（7项，0/7） |
| 52 | 2026-11-29 事件驱动恢复专项：批次 A 测试基线 | 8 | 4 | 4 | B | — |
| 53 | 2026-11-30 三节点仿真 T14：生产发现窗口语义对齐 | 6 | 6 | 0 | B | — |
| 54 | 2026-12-01：R-08 目标级 ACK/dispatch 协调 | 11 | 9 | 2 | B | — |
| 55 | 2026-12-01 R-08：真实 UDP loopback 集成证据 | 9 | 7 | 2 | B | — |
| 56 | 2026-12-01 R-08：真实 Path Gate / Path Context loopback 组合测试 | 6 | 4 | 2 | B | — |
| 57 | 2026-12-01 R-08：共享生产 Path Datagram Sender | 8 | 5 | 3 | B | — |
| 58 | 2026-12-01 R-08：Path Lease revoke / stale context loopback | 5 | 4 | 1 | B | — |
| 59 | 2026-12-01 R-08：Socket close / Path Generation replacement loopback | 5 | 5 | 0 | B | — |
| 60 | 2026-12-01 R-06：Secondary Listener Destroy 生命周期 | 9 | 8 | 1 | A | — |
| 61 | 2026-12-01 R-06：真实 Secondary receive loop 交错 | 16 | 12 | 4 | B | — |
| 62 | 2026-12-01 R-06 剩余自动化计划收敛（L2） | 5 | 4 | 1 | D | — |
| 63 | 2026-12-01 R-08：普通 chat.ack 真实 Secondary UDP 接收闭环 | 8 | 7 | 1 | B | — |
| 64 | 2026-12-01 R-08：固定收件人快照的真实普通 ACK 入口负向验证 | 4 | 4 | 0 | B | — |
| 65 | 2026-12-01 R-08 未决语义：首次广播 flight 与后续 retry | 5 | 1 | 4 | D | — |

## 4. 证据核验状态与后续规则

当前所有分组统一标记为：**TEXT_ONLY / SOURCE_CI_DEVICE_EVIDENCE_PENDING**。不能因 checkbox 已勾选而视为生产验收完成，也不能因未勾选而推定当前获准实施。

后续逐组审计时，至少需要记录：
1. 对应生产源码路径及当前 Blob SHA（若为架构约束，则记录实现落点或尚未实现的明确说明）。
2. 对应隔离候选分支及精确 Candidate SHA；没有对应候选时明确记为 N/A。
3. 对应 CI workflow/run ID、结论和覆盖范围；文档文字或旧 run 不能替代当前 SHA 的 CI 证据。
4. 真机/端到端证据及设备、拓扑、构建号；没有实测时明确标记 NOT TESTED。
5. 与 Stage 0 Exit 条件、Framework Design Freeze 的关系，以及是否允许当前执行。

## 5. 治理限制

- Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
- Stage 0 Exit 前生产运行时代码、生产测试、协议、数据库结构、依赖保持只读。
- Stage 0 Exit 后先完成 Framework Design Freeze；冻结完成前不得把本 TODO 的未来功能项转为实施授权。
- 不批量调整 checkbox；只有完成逐项证据核验并确认其语义后，才可提出具体文档修订。


## 6. P4-11：P0 分组证据绑定（首轮，2026-12-08）

### 6.1 分类人工纠偏

标题关键词自动分类会把“回归基线/验收 backlog”误判成历史缺陷或历史实施。经检查具体条目性质后，人工纠正：
- 分组 1“网络感知落地与 #1035 回归基线（P0）”：C → A。六项均为尚未完成的项目级网络感知闭环/性能/业务路由验收门槛，当前 0/6。
- 分组 7“P0 产品闭环验收 backlog”：C → A。该组是产品闭环验收门槛，不是历史缺陷归档，当前 9/10；唯一未勾选项仍是双机真机验收。
- 分组 12“多设备与跨端验收矩阵”：B → A。该组要求独立判定各端/模拟/真机证据，当前 1/8。
- 主分组类别总数更新为 A/B/C/D/E = 12/44/3/3/3。该统计仍是主分组级别标签，不代表组内每个 checkbox 同质。

### 6.2 Python 三服务 Listener P0 Harness：精确证据

**证据身份**
- 固定生产 Baseline commit：`1570d632f6be86a7895ad95b401b49706b90c13e`。
- 隔离 Candidate 代码 SHA：`07aadce80e2657de1951daeb0d9ff54adaff57b6`。
- 测试仓库隔离分支当前 HEAD（本次实时读取）：`4ebeec03fef7b31d05b7aaff6e8d442bdb32c7fd`。
- CI Run：`47982911095`，Run 的 `head_sha` 精确等于 Candidate SHA；8 Jobs 中 7 success、1 skipped（Android Build 因路径过滤），Python 652 tests / 1 skipped。
- Run 后隔离分支相对 Candidate 的 compare 仅含 docs 文件变更；候选代码和测试未被后续文档提交改变。

**Baseline 源码身份核对**
测试 fixture `tests/fixtures/ts_net_01_python_baseline.json` 声明固定源 commit 与五个文件 Blob。逐个重新读取生产仓库 Baseline 与当前生产分支，确认 fixture Blob = Baseline Blob = 当前生产 Blob：

| 文件 | Blob SHA |
|---|---|
| `chat.py` | `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c` |
| `rescue2.py` | `80817b4dfb5b5e39d197c0d627440f62950abaab` |
| `server2.py` | `72b4709d5a78583af022e0e034a161dc44978d91` |
| `lan_p2p_core.py` | `4a88d97316b09e64662001592de1b902d457549c` |
| `lan_p2p_network_paths.py` | `53dd385d5e6a3c17136449c6e2bbbbf3402b72ea` |

因此，这组服务级复现使用的五个固定生产源码文件，当前仍与生产分支内容逐字节对应（Git Blob 一致）。这加强了“当前生产 Python 源码仍包含被复现行为”的判断；但仍不代表已实施修复。

**P0 场景及结论**
| 场景 | 服务级证据 | 严格结论 |
|---|---|---|
| P0-1 / 1b | 三服务真实 Listener/UDP/SQLite endpoint race | 旧 Message lane 可覆盖新 HELLO endpoint；nonce-verified endpoint 也可能被旧地址覆盖并降级 suspect |
| P0-1c | 真实 Listener rebind challenge | 旧 Listener challenge nonce 可在新 Listener 上被接受；缺少发起挑战时的 Listener Generation 绑定 |
| P0-2 | Server2 recvfrom 故障 + HTTP health 查询 | Listener 进入接收故障退避时 health 仍返回 200、ready=true、udp_status=listening；仅证明 Server2 |
| P0-3 | 三服务真实 loopback receiver | Listener 退避期间发送入口仍可取得旧 Socket，receiver 收到消息 |
| P0-4 | 真实 Listener rebind + SQLite | 旧 Dispatcher 任务可完成 durable claim，并尝试经已关闭的旧 Socket 发送 ACK；没有证明 ACK 成功送达 |
| P0-5 | Socket 发布与 Recovery Worker 启动之间设置屏障 | Worker 启动完成前 Socket 已全局发布且可发送；没有证明启动异常后的整个 backoff 区间仍保持发布 |

**当前生产关联结论**
- P0-1/1b/1c/2/3/4/5 是服务级 loopback/SQLite 隔离证据；当前生产五个 Python 源码 Blob 与固定 Baseline 一致，因此这些复现对当前生产 Python 源码仍有直接关联。
- 该证据不是修复验证，不是物理 LAN、多网卡、Android OEM、Armbian systemd 或真机验收。
- 当前生产分支没有同步该 Candidate 的修复；不得把测试仓库 CI success 解释为生产通过。

### 6.3 与 TODO 分组的映射和缺口

- 分组 1 的六个项目级门槛当前仍 0/6。Python Harness 为“旧 endpoint/Listener generation/health-readiness/socket-dispatch 生命周期”提供了部分服务级证据，但**不覆盖 #1035 普通 LAN 双 Android 双向发现、route verified、真实消息/ACK 闭环，也不覆盖物理 STA/AP 热点**。
- 分组 2 的 18 项当前 9/9。已勾选的 RouteBinding、Selector、Listener runtime 和 generation/owner 代码记录，不能由 Python Harness 替代 Android 证据；未勾选的 P0-A fallback、普通路由器 Android/Python 快路径回归、P0-B 跨平台语义、P0-C Rescue2/Server2 统一网络感知仍须分别核验。
- 分组 7 的 9/10 代码/组件记录不等于双机真机产品闭环；剩余真机验收未完成。
- 分组 12 的 1/8 不足以证明多设备、三设备或 Android-Python 物理互通；模拟器/单测/loopback 需与真机证据分开。
- 本轮没有修改生产运行时代码、测试代码、协议、schema、依赖或 workflow；没有生产修复或生产同步授权。

### 6.4 当前证据状态

| 维度 | 状态 |
|---|---|
| 固定生产 Baseline ↔ 当前生产 Python 源码 Blob | **MATCH（5/5）** |
| 隔离 Candidate CI | **PASS（7 success / 1 skipped）** |
| P0 服务级动态复现 | **已覆盖 P0-1/1b/1c/2/3/4/5** |
| 当前生产修复 | **NOT IMPLEMENTED / NOT VERIFIED** |
| 物理 LAN / Android OEM / Armbian systemd | **NOT TESTED BY THIS HARNESS** |
| Stage 0 Exit | **NOT PASSED / NOT EXIT** |

下一步应先完成 P0 缺陷的最小修复边界和反方审查设计，继续留在隔离分支；在 Stage 0 退出及 Framework Design Freeze 前，不进入生产实施。

### 6.5 分组 2：Android P0-A 路由与 Listener 代码边界（首轮静态核验）

**当前生产源码 Blob（实时读取）**
| 文件 | 当前 Blob SHA |
|---|---|
| TrackingService.java | 8be30a62c67033284ff141fd04ce508866f11101 |
| LanAdaptiveRouteSelector.java | b87b4e3d60a53968ab2f5d71753f8f35a47abff7 |
| LanChatPathRegistry.java | 8b39a146f8e716daf65d0489be332a3a5fa27b99 |
| LanChatListenerRuntime.java | 0e622ca4365b0b96f082c2dde5ffa5a206b61c6d |
| LanPathLifecycle.java | d82042b0fb04b5cbba9c0160697eee7a797c158f |
| LanPathGenerationRegistry.java | 4bbb13c67f56886aa2a912468a9be6430a5eb39e |
| LanPathResourceOwner.java | 1de8c516333bacc862bfecd34d0707bf6b075936 |
| LanDispatchGate.java | 722da18bbde1d4fdd003c94a5c1280a89e8eaef0 |

**静态核验观察**
- LanAdaptiveRouteSelector.selectPrimaryBinding() 对 unicastListenerCount() <= 1 直接使用 getFreshPeerRouteBinding()；多 Listener 才构造 fresh bindings 列表。符合普通单 Listener O(1) 快路径的代码意图。
- selectFallbackBindings() 只在多 Listener 情况下生成候选，最多 MAX_FALLBACK_ROUTES = 2，且逐个复核 binding 当前有效性。
- TrackingService 已调用 selectPrimaryBinding()，并存在 tryLanChatFallbackDispatch()；该 fallback 当前由主发送路径抛出异常的 catch 分支触发。函数注释也明确为 primary UDP send failure 后的同消息恢复。
- **尚未发现 ACK timeout 分支调用 tryLanChatFallbackDispatch() 的证据。**因此 TODO 中“显式发送失败/ACK 超时与备用 RouteBinding 回退闭环”不能整体勾选；当前最多证明显式发送异常路径有 fallback 实现，ACK 超时驱动的切换、路径失败事实回写和重试幂等仍需单独核验。
- LanChatListenerRuntime 的职责是 Path/Socket/Generation Lease 注册与身份化撤销；它自身明确不拥有线程和 Socket close，避免将资源创建/关闭放在 Runtime monitor 内。
- LanPathLifecycle 管理完整逻辑路径计划与 Path Generation；LanDispatchGate 将最终授权检查与 UDP dispatch、Service/Path retirement 串行化，锁内动作限制为短小的 socket send。
- 上述是代码静态核验，不等于真实 Android 网络接口/OEM 行为或物理 STA/AP 验收。

**单测与 CI**
- 相关测试文件 Blob：LanAdaptiveRouteSelectorTest.java f95d0405c9882fa885cf45a1be993200bea1788d；LanChatListenerRuntimeTest.java 2881c7dd2cde28a3ed825351ca6e9b0132e8dbc2；LanChatPathRegistryTest.java 767f654cf7d34f5bdafa0d33eec10c955735d3be；LanDispatchGateTest.java cb947c46dc1006efe9d0ad05c3bf8e14d3fc5534；LanPathLifecycleTest.java ad1d57fdd396904bbc06b898f61932dc2e3e7e6a；LanPathGenerationRegistryTest.java a1dd12ac9760fd23ba9dcc27c3162aa59542b3ee；LanPathResourceOwnerTest.java 0f6e5133cfaabba1bd13ae1aa8b066cfc7a20a52。
- 最近一组覆盖当前 TrackingService 与上述代码状态的完整 Push Run：47125149014，Run head SHA 660d8ee554072b61138f6bc9e2bbd3a9a85a2488，8/8 Jobs success，包含 Android build success。
- 从该 Run head SHA 到当前生产 HEAD 的 compare 仅含 docs 文件变更；当前运行时代码/测试树未在其后改变。此 CI 证据可以支持该代码树的自动化验证，但不代表真机验收。

**分组 2 的剩余未决项**
- P0-A：普通路由器双/多 Android/Python 快路径回归仍未完成真实跨端验收。
- P0-B：Android/Python 对齐的 path state、route lease、failure reason、route decision 公共语义仍未形成完整可复用契约。
- P0-C：Rescue2/Server2 网络感知复用、热点发现、跨网络指令、双向文件互传与业务账本隔离仍属于未完成目标。
- 目前能证明的是 Android 侧若干路由/Listener 组件和自动化测试，不是整个统一 Network Awareness Control Plane 已完成。

### 6.6 分组 1：#1035 普通 LAN 回归基线与受限 endpoint 兼容

**历史基线身份**
- #1035 对应源码快照 commit：ad911d29651165c991f759fb4fd5e31a9ed2e7a6。
- 该快照对应 Push Run 45754370135，head_sha 精确为 ad911d29651165c991f759fb4fd5e31a9ed2e7a6；Run success，validate-python、detect-android-changes、build 三项成功。
- Run 45754370135 是自动 CI/构建证据，不是手机间现场测试记录。项目既有历史记录中 #1035 有双 Android 普通 LAN 双向对讲成功的现场基线；不能把该历史结果外推为当前 V2 已通过。
- 当前 TODO 仍要求先恢复并实测普通 LAN 双 Android 双向发现、peer.hello/peer.ack、route verified、消息与 ACK 闭环；该 6 项门槛保持 0/6。

**确定的代码行为差异**
- #1035 会在当前内存 verified route 缺失时，使用 Outbox target 持久化 endpoint 进行目标 Peer ID 绑定的认证 payload 单播，并记录实际成功发送 endpoint，供同一 messageId ACK 校验。
- 当前 V2 不允许直接把 peer-wide SQLite endpoint 当作多路径 payload 授权；多 Listener 仍要求 path-scoped RouteBinding。
- 后续已实现受限单 Listener 兼容策略：仅当前唯一 Listener、当前 Service/Listener/Path Generation、有效 durable verified lease、精确 endpoint、当前 LAN IPv4 subnet 全部匹配时才允许 cached endpoint fallback；每次 dispatch 边界重新校验。旧记录升级后不自动获得资格。
- 当前生产相关 Blob：TrackingService.java 8be30a62c67033284ff141fd04ce508866f11101；LanChatCachedRoutePolicy.java fc89e4039de9adc6bd8109ba0f1b4f8cff2ad5fa；LanChatStore.java 976899b9ad71e3a817455814eb155b6748e64308。
- 相关测试 Blob：LanChatCachedRoutePolicyTest.java 823475c7e6693e1b9355fc3ec6e10d024cad14a9；LanChatStoreCachedRouteTest.java 23db7b203748a0802fe47d97c9ca7705093c9e65。

**CI 证据**
- DB v15 受限 fallback 的历史 PR Run 46131608015 head 1419cf6ad8d2e85a6027e6cb6be20269600c88e1 为 success；它是当时的代码快照，不单独代表当前树。
- 当前相关 Android/Python 代码树的后续完整 Push Run 47125149014 head 660d8ee554072b61138f6bc9e2bbd3a9a85a2488 为 8/8 Jobs success，Android build success；该 SHA 到当前生产 HEAD 的 compare 仅 docs 变化，故当前代码/测试树未被后续改变。
- 这证明代码与自动化测试/构建通过，不证明 #1035 普通 LAN 双 Android 现场回归已解决。

**当前判断**
- 已有明确兼容设计和单 Listener 受限 fallback 代码，不应无条件恢复旧版 peer-wide endpoint 直投。
- #1035 的双 Android 历史行为与当前 V2 的现场回归仍需在指定设备/拓扑上重新验收；必须记录双向发现、双向 challenge/ACK、RouteBinding、fallback 是否命中、实际成功 endpoint 和最终消息 ACK。
- 因此分组 1 六项仍保持 0/6；不得因代码/CI 通过而批量勾选。


### 6.7 分组 7：配对、发现、网络恢复与产品闭环证据分层

**TODO 语义与代码/自动化证据**
- 分组 7 当前为 9/10；唯一未勾选项是双机真机验收。该计数只反映原清单勾选状态，不是产品验收完成度。
- 配对代码测试存在明确证据：LanTransferPairingHandshakeTest.java（Blob a0a595e64a80b2c682bcd8b639f7f7e1bba24dfd）、LanTransferPairingControlHostTest.java（b62a3337c521614530a0dbdda9dab0a350afcdeb）、LanTransferPairingInitiatorTest.java（33aa7fe4fc7fd914e5014248360cb4b37b7f14fd）。覆盖握手身份/会话/序列校验、Host/Initiator 状态、双方确认门槛、拒绝/取消及多会话等组件行为。
- Host/Initiator 测试使用 loopback 地址与本机控制通道；它证明本机进程内/loopback 交互，不证明两台 Android 设备经真实 Wi-Fi 的发现、SAS 人工核对、凭据提交或网络切换恢复。
- LAN_P2P_REAL_DEVICE_ACCEPTANCE_PLAN.md 当前明确标记“待执行”，并要求记录设备/API、APK/commit、拓扑、双端日志、消息 ID 和结果状态；本轮未找到与当前生产 HEAD/APK 精确关联的完整双机配对/恢复报告。

**当前分层判断**
| 维度 | 当前证据 | 判断 |
|---|---|---|
| 生产代码存在 | 配对 Host/Initiator/Handshake 等实现及相关组件测试 | 已有代码，不等于端到端通过 |
| 自动化 | Java 组件与 loopback 控制通道测试 | 有覆盖；非物理网络 |
| 模拟器 | 三节点模型包含发现、路由、Outbox/ACK、重启等状态场景 | 只验证模型语义 |
| 双 Android 真机 | 当前版本双向发现、双端 SAS、提交/拒绝/取消、文件传输及切网恢复的完整记录 | NOT VERIFIED |
| 当前产品闭环 | 同一 runId/设备版本/网络拓扑下双端证据关联 | NOT VERIFIED |

**结论**：分组 7 的 9/10 不应被解释为 90% 产品验收完成；唯一开放项覆盖了多个关键真机环节。保持原 checkbox 不变。

### 6.8 分组 12：多设备与跨端验收矩阵证据分层

**Python 多目标自动化**
- tests/test_lan_multi_peer_acceptance.py（Blob 2af37af025640cb52f5ea835c305b736744831f4）覆盖三固定目标扇出、逐目标 ACK、全部 ACK 才可完成、重复 ACK 幂等，以及已发送消息的收件人快照不被迟到设备扩张。
- 这是 Python SQLite/账本级自动化；测试中的 Android peer ID 是测试数据，不代表实际连接三台 Android 手机，也不证明 Android 群聊 UI/真实三机网络存在。

**三节点网络仿真**
- lan_p2p_three_node_simulator.py 与 tests/test_lan_p2p_three_node_simulator.py（测试 Blob 056dcb4a203f3a917988f4f41b5c0851694cff6d）以 ZTE、Note8、R4X 为节点模型，覆盖六个有向方向、广播域与单播可达性分离、双路由隔离、路径撤销/恢复、Outbox/ACK 和节点运行时重建。
- 仿真文档明确其为场景参考模型/回归预言机，不是 Android 网络栈或真实路由器模拟器；不证明 Network.bindSocket()、OEM STA/AP、路由器 NAT/客户端隔离、VPN 实际行为或 Android 进程调度。
- 模型重建使用仿真持久状态容器，不是 SQLite 文件/真实进程 crash consistency。

**Android-Python 跨语言自动化**
- tests/test_lan_p2p_transfer_cross_language.py（Blob 2855a1514c0626cc21e2aa07d61686036dc95a3b）与 Android LanTransferFrameCodecTest 等共享 golden vectors，验证帧字节、编解码和认证派生一致性。
- Python 测试使用 socketpair() 验证本地字节流读写；它不是 Android APK 与 Python 服务通过真实 LAN 的双向 Socket 互通测试。
- 当前未找到同一测试批次下 Android↔Python 真实发现、配对/认证、Offer/Chunk/ACK、SHA-256、断点续传和进程重启恢复的跨端联测报告。

**设备矩阵与现场证据**
- 真机验收计划要求分别执行双机、三机、二级路由、STA/AP、恢复与 VPN 对照场景，并记录每个方向的发现/消息/ACK 结果。
- 当前文档/自动化证据没有形成与当前生产 commit、APK 版本、设备/API、网络拓扑及双方日志绑定的完整三机或 Android-Python 真机报告。既有设备/拓扑观察可作为历史问题线索，不能冒充当前版本验收结果。

| 验收层 | 双 Android | 三台 Android | Android ↔ Python |
|---|---|---|---|
| 单测/账本 | 有组件测试 | Python 固定目标账本有三目标用例 | 有共享协议向量 |
| 模拟/模型 | 有相关路径模型 | 有三节点确定性仿真 | 未证明真实跨端网络 |
| 真实 Socket/LAN | 当前版本完整双机报告未找到 | 未找到 | 未找到 |
| 真机端到端 | NOT VERIFIED | NOT VERIFIED | NOT VERIFIED |

**结论**：分组 12 的 1/8 仍是合理的 checkbox 记录口径；不能因三节点仿真或 golden vectors 将其提升为多设备/跨端验收通过。保持原 checkbox 不变。


### 6.9 分组 2：P0-B / P0-C Python 与 Rescue2/Server2 当前实现边界（首轮静态核验）

**P0-B：跨平台网络感知语义**

当前生产 Python 源码身份：
| 文件 | Blob SHA | 当前可确认职责 |
|---|---|---|
| lan_p2p_network_paths.py | 53dd385d5e6a3c17136449c6e2bbbbf3402b72ea | IPv4 interface/path 枚举与 directed broadcast 地址 |
| lan_p2p_core.py | 4a88d97316b09e64662001592de1b902d457549c | peer endpoint/active 状态、nonce challenge、消息 Outbox/ACK 等共享 Python 核心 |
| rescue2.py | 80817b4dfb5b5e39d197c0d627440f62950abaab | Rescue2 UDP Listener、发现/聊天/旧管理命令入口 |
| server2.py | 72b4709d5a78583af022e0e034a161dc44978d91 | Server2 UDP 发现/聊天入口、HTTP command queue 与反馈 |

具体观察：
- lan_p2p_network_paths.py 的 IPv4InterfacePath 只有 interface_name、address、prefix_length、broadcast_address；枚举器过滤无效/不可用接口并生成广播地址。它不是完整的路径生命周期模型。
- lan_p2p_core.py 的 record_peer() 使用 lan_peers(receiver_scope, peer_id) 主键，持久化 peer endpoint、last_verified_at、lease_expires_at、status；表虽有 network_scope 字段，但当前写入路径没有填充可用于区分本地 Path Identity/Generation 的值。一个 peer 记录仍是 peer-wide endpoint 状态，不是 Peer×Path route lease。
- Python 已有 nonce challenge、endpoint 匹配和 active/suspect 状态；这些是身份/endpoint 认证基础，不能等同于 Android path-scoped RouteBinding、Path Generation、Resource Owner 的等价实现。
- Python tests/test_lan_p2p_network_paths.py（Blob 54f27f847b51d44e6a1c02e2ecb6322b4539aa9b）覆盖接口枚举、过滤、无 psutil fail-closed；没有覆盖跨平台统一 Path State/Lease/Failure Reason/Route Decision 状态机。
- Python tests/test_lan_p2p_core.py（Blob db99b78a11ab56a11111214e668246cecc335294）包含大量 Android/Python源码契约与 Python服务级回归，但不构成 Android 与 Python 两套运行时共用的路径状态/租约接口。
- 统一架构文档已定义跨平台语义原则；当前代码层仍是 Android path-scoped route 与 Python peer-wide active endpoint 两种粒度。P0-B 的公共语义、事件模型、错误分类和可复用接口尚未完成。

**P0-C：Rescue2 / Server2 网络感知与业务路由**

- Rescue2 已有 v2 chat UDP Listener、一次性 startup peer beacon、peer challenge、逐 peer Outbox/ACK；这些证明 LAN 聊天控制/投递能力存在，不代表 Rescue2 对每个设备消费统一的 path-aware route/session state。
- Rescue2 的旧管理命令 send_udp() 仍创建临时 UDP Socket，向 UDP_DEVICE_PORT 发送旧命令字符串；该发送入口没有消费已认证 Peer×Path RouteBinding，也不是 P0-C 所定义的 UDP/HTTP 同 commandId 回退闭环。v2 chat 使用独立 Listener Socket 和 message_id/ACK，不应与旧管理命令混为一谈。
- Server2 的 request_active_peer_discovery() 是用户触发/节流的认证 LAN HELLO burst；HTTP pending_commands 有持久化、按 action TTL 恢复及 command_feedback(command_id, device_id) 记录。这些是现存能力，但当前静态代码没有证明 UDP command 与 HTTP fallback 共用同一 commandId/operationId、统一 queued/sent/accepted/executing/terminal 状态、幂等执行账本及跨通道恢复。
- Server2 chat_msg HTTP fallback 与 LAN v2 chat 共享 message identity 的既有路径属于聊天消息回退，不可外推为一般 Rescue2 管理命令跨 UDP/HTTP 路由。
- tests/test_server2_active_peer_discovery_ui.py（Blob 3a481a94f489cbdcb63f522d6f58081661f3eef9）覆盖页面触发节流发现和按活动接口广播；这是自动化行为，不是热点 NAT/客户端隔离/跨子网出站会话真机验收。
- 当前生产文档/测试中未找到与 P0-C 全目标相符的 Android↔Rescue2 双向 Offer/接受拒绝/分块/逐块 ACK/SHA-256/断点续传/重启恢复端到端验收报告。相关文件传输组件或协议测试不能替代完整产品联测。

**证据分层与结论**
| P0 子项 | 已有证据 | 尚缺证据/实现 |
|---|---|---|
| P0-B 本地 IPv4 感知 | Python IPv4 interface 枚举；Android Network/Path 组件 | Android/Python 对齐的 Path Identity/Generation、Lease、Failure Reason、Route Decision 契约 |
| P0-B 路径认证 | Python nonce challenge/active endpoint；Android path-scoped RouteBinding | Peer×Path 双端代际、统一租约/失败事实和跨端接口 |
| P0-B 质量反馈/回退 | Android 有限 fallback 基础；Python 有 ACK/重试账本 | ACK timeout 驱动备用 RouteBinding、RTT/成功率/失败质量事实闭环 |
| P0-C LAN 发现/聊天 | Rescue2/Server2 v2 beacon、peer challenge、逐目标 ACK | Rescue2 统一连接状态与按业务选择已验证 path/session |
| P0-C 命令跨网 | Server2 HTTP 持久队列/TTL/feedback；Rescue2 旧 UDP 管理命令 | 同一 commandId/operationId 跨 UDP/HTTP/session、执行幂等、TTL 与结果状态闭环 |
| P0-C 热点/跨 NAT | 有接口广播枚举和定向发现基础 | Android 主动出站认证会话/中继会合、热点/NAT/隔离实机验证 |
| P0-C 双向文件 | Android/Python 各自存在文件传输相关组件/协议基础 | Rescue2 与 Android 真实双向产品流程、完整性/断点恢复/重启联测 |

**严格结论**：P0-B 为设计原则已有、实现语义未对齐；P0-C 有既有 LAN chat、HTTP command queue 和分立传输能力，但统一网络感知/跨通道命令/热点跨网/双向文件产品闭环尚未得到验证。不得据此更改任何 TODO checkbox。


### 6.10 P4-13：测试仓库隔离候选与生产差异核对（2026-12-08）

**核对基准**
- 生产分支：feature/lan-p2p-v2-only，HEAD `e1b673ad2fd06324654e0b1ff8c204bfef162835`。
- 测试分支：test/ts-net-01-p0-ingress-lease-20261205，HEAD `4ebeec03fef7b31d05b7aaff6e8d442bdb32c7fd`。
- 以下 test Blob 是隔离分支候选，不是生产实现身份；不同仓库不能只凭文件名/相同职责视为已同步。

**A. Python 三服务进程生命周期候选（有实现和服务级自动化）**

| 文件 | 生产 Blob | 测试候选 Blob |
|---|---|---|
| lan_p2p_core.py | `4a88d97316b09e64662001592de1b902d457549c` | `1428a74472e6c152539a2e1c3f3d0e6cf322f373` |
| chat.py | `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c` | `7b7cea6f4d3eccfc671a789da2b1c2f2c72c9d42` |
| rescue2.py | `80817b4dfb5b5e39d197c0d627440f62950abaab` | `4cda44e7b0163402022981acfe1a709081ccba80` |
| server2.py | `72b4709d5a78583af022e0e034a161dc44978d91` | `91e8dc754a5449659dea95384025d22c17495e11` |
| lan_p2p_network_paths.py | `53dd385d5e6a3c17136449c6e2bbbbf3402b72ea` | `53dd385d5e6a3c17136449c6e2bbbbf3402b72ea` |

隔离候选包括：
- `ProcessShutdownCoordinator`：进程级幂等 shutdown 状态机、SIGTERM 请求、dispatcher admission/drain、send revoke、资源清理和有界超时报告。
- chat.py / rescue2.py：将 HTTP/UDP Listener、恢复 Worker、菜单/服务退出纳入同一进程关闭流程。
- server2.py：先绑定主 TCP Listener，再启动 health/UDP/maintenance worker；主端口 bind 失败不应遗留后台线程；跟踪 active HTTP socket、executor futures、UDP/health/main sockets 和 recovery worker。
- 新增真实子进程测试：`tests/test_ts_net_01_chat_rescue2_listener_shutdown.py`（Blob `574e3a7b6f24ba91ed4101ca931bf011f13ede8f`）、`tests/test_ts_net_01_server2_bind_failure_threads.py`（`d826f42310a6135085329cd057a1f7198e58b4f1`）、`tests/test_ts_net_01_server2_sigterm_shutdown.py`（`a073a22a17e083ffc9bd00d36fbac6ef33b2a4e6`）、`tests/test_ts_net_01_server2_subprocess_shutdown.py`（`d49f66f1261275c953d98aa3bef8a3247fdad116`）。
- 相关成功 CI：Run `47778110625`（core shutdown coordinator）、`47783287014`（chat lifecycle）、`47783852835`（Rescue2 shutdown test 调整后）、`47801533284`（Server2 shutdown/worker lifecycle）。Run `47801533284` 的 Python validation 成功；该系列 Run 是不同提交上的分项/增量验证，不应合并表述为单一的同 SHA 全矩阵 Run。Run `47782666559` 曾失败，后续测试调整后 Run `47783852835` 成功。
- P0 Listener Harness Run `47982911095` head `07aadce80e2657de1951daeb0d9ff54adaff57b6`，7 Jobs success、Python 652 tests / 1 skipped、Android Build skipped；它验证该 Harness 快照，不是所有后续候选提交的统一验收。
- **生产差异**：当前生产 chat.py/rescue2.py/server2.py/lan_p2p_core.py Blob 与上述隔离候选均不同；不能说生产已具备这套 shutdown coordinator。该候选属于进程资源生命周期治理，不是 P0-B 的跨平台 Path State/Lease 语义，也不解决 P0-C 命令跨通道路由。

**B. Android Network transport 分类候选（有测试，最终精炼提交 CI 未通过）**

| 文件 | 生产 Blob | 测试候选 Blob |
|---|---|---|
| LanNetworkPath.java | `c7706047a2838375d8a7800a7afcca3873b386bb` | `f38bce2604a8133b91d1a81eed612c6e453733b8` |
| LanAdaptiveRouteSelector.java | `b87b4e3d60a53968ab2f5d71753f8f35a47abff7` | `b87b4e3d60a53968ab2f5d71753f8f35a47abff7` |
| LanNetworkPathTransportMatrixTest.java | 生产分支不存在 | `b65847269df8d01c89693de6b3b62a1f2da0f620` |

- 候选新增 `isExcludedLocalCandidateTransport/Network`：只允许纯 Wi-Fi Network 作为对应本地候选来源；排除 cellular、VPN、Ethernet、Bluetooth、混合 transport 和 unknown Network，防止把已由非 Wi-Fi Network 表示的接口误认作 AP 候选。
- Transport matrix 测试覆盖 Wi-Fi/VPN 组合、非 Wi-Fi transport 排除及诊断标签；这是纯策略/组件测试，不证明 OEM 热点接口发现或 STA/AP 真机行为。
- 较早快照 `cfee6f27a5a54594e5e5844a271927cb4b9709bd` 的 Run `47762430048`（含 Android build）成功；随后加入非 Wi-Fi 接口排除的最终候选提交 `f03b81e85ca4d2392c45331fda5814a52ec7fe48`，Run `47764827332` 的 Build APK 失败。当前隔离分支包含该最终候选 Blob，未找到该 Blob 后续成功的 Android build Run。不能将较早提交的绿灯转移给后续代码。
- 该策略候选应先定位并修复 APK build failure，再重新跑完整 Android CI；在此之前仅标记为 candidate / CI NOT PASSED。

**C. P0-B/P0-C 差异结论**

- Python 候选虽新增 ProcessShutdownCoordinator，但 `lan_p2p_network_paths.py` 与生产 Blob 完全相同；`lan_p2p_core.py` 的 `lan_peers` 仍以 `PRIMARY KEY(receiver_scope, peer_id)` 保存 peer-wide endpoint/status/lease，没有新增 Peer×Path Identity/Generation lease。
- Android 候选的新增点是 transport candidate 过滤，不是跨平台公共 Path State、Failure Reason、Route Decision 契约；selector 与生产 Blob 相同。
- Rescue2/Server2 候选虽有进程关闭和 Listener 生命周期改进，但没有证明普通管理命令使用同一 commandId/operationId 跨 UDP/HTTP/session 回退，也没有补齐热点 NAT 主动出站会话及 Android↔Rescue2 双向文件端到端验收。
- **复用判断**：Python shutdown coordinator/真实进程测试是可独立评审的隔离候选；Android transport 分类是待修 CI 的隔离候选；两者都不应被登记为 P0-B/P0-C 已完成。生产 runtime、tests、协议、schema、依赖保持只读；TODO checkbox 不变。


### 6.11 P4-14：Python 三服务 shutdown 候选最终完整性与残余风险审查（2026-12-08）

**核对基准与 CI 身份**
- 生产分支实时 HEAD：`7f4bfa3753d16a4f7834bf182d121b29446f0fc4`；测试分支实时 HEAD：`4ebeec03fef7b31d05b7aaff6e8d442bdb32c7fd`。
- 测试候选 Python 源码 Blob：`lan_p2p_core.py 1428a74472e6c152539a2e1c3f3d0e6cf322f373`、`chat.py 7b7cea6f4d3eccfc671a789da2b1c2f2c72c9d42`、`rescue2.py 4cda44e7b0163402022981acfe1a709081ccba80`、`server2.py 91e8dc754a5449659dea95384025d22c17495e11`。生产对应 Blob 仍为 P4-13 表格记录的不同值；本轮再次读取生产分支确认其 Blob 未变。
- Process-shutdown 接入提交 `2757688ad3d52df55fa912f688c0a8756cbab69d` 对应 Run `47801533284` attempt 2 success；该 Run 的 head_sha 精确匹配，8 Jobs success。
- 后续 Python P0 Harness 提交 `07aadce80e2657de1951daeb0d9ff54adaff57b6` 对应 Run `47982911095` success，7 Jobs success、Python 652 tests / 1 skipped、Android Build skipped。比较 `2757688` 至 `07aadce`，三服务 shutdown 源码和四个 shutdown 专项测试文件未变化；后续到测试分支当前 HEAD 仅有文档变化。因此可引用该后续 Python 全套测试结果作为相同 Python shutdown 文件快照的补充回归证据，但不能称为生产 CI 或现场验收。
- 生产分支四个 Python 文件 Blob 与测试候选不同；候选仍未同步生产。

**代码审查发现**
1. **Listener 与进程资源所有权：** Dispatcher 是进程级资源，`close_admission()` 会永久关闭当前实例；普通 Listener rebind 不应调用它。chat/Rescue2/Server2 当前将 UDP Socket 保留到 Dispatcher drain 后再关闭，方向正确；但没有覆盖“Listener 重建期间已有排队任务继续完成、旧 Listener Socket/新 Listener Socket 所有权交接”的专门服务级测试。同进程重新启动整个服务也不能复用已关闭的 Dispatcher 实例，需明确为新进程重启或显式重建 Dispatcher。
2. **Dispatcher drain 超时：** 使用共享 monotonic deadline；超时后报告 worker/queue/in-flight 状态，但不会强制终止 handler。Coordinator 仍会继续撤销发送权限并关闭 Socket，最终报告状态字段为 STOPPED，同时另以 `timed_out` 和 Dispatcher 指标表达未完全排空。STOPPED 只能解释为关闭流程走到报告点，不能解释为所有 Worker 已退出。
3. **Coordinator 回调与并发：** callback 同步运行，不能被 deadline 强制抢占；并发非 owner 调用等待完成事件时没有自身等待上限。一般 Exception 会记入报告，但 BaseException 不在该捕获范围内；若主线程在清理回调中被 KeyboardInterrupt/第二次 SIGTERM 打断，后续资源清理可能被跳过。
4. **Rescue2 SIGTERM 重入风险（本轮新增）：** Rescue2 先安装 Coordinator 的 Event-only SIGTERM handler，随后覆盖为会抛出 KeyboardInterrupt、用于打断菜单 `input()` 的 handler。该 handler 在 shutdown finally 完成前仍处于注册状态；第二次 SIGTERM 可再次抛出 KeyboardInterrupt，打断 Coordinator 的 drain/revoke/close_resources 顺序。现有测试只注入单次 SIGTERM，未覆盖第二次 SIGTERM。该项为静态调用链确认的竞态风险，尚未通过动态测试复现。
5. **启动失败回滚：** Server2 主 TCP bind/listen 失败后关闭主 Socket，且不启动后台线程；该路径有真实子进程测试。未覆盖 health/UDP Listener 自身 bind 失败、Recovery Worker schema 初始化遭 SQLite 长锁、Thread.start 中途失败等部分启动失败场景，也未证明这些失败会使服务整体启动失败并完整回滚，而不是以部分能力继续运行。
6. **HTTP 请求与停止预算：** Server2 关闭已登记的活动客户端 Socket、取消 pending Future，并等待 Executor Future 最多 2 秒；一个阻塞于客户端 `recv()` 的 SIGTERM 测试证明 Socket-close 可释放该类 handler。另一 SIGINT 子进程测试以 15 个活动 worker 和额外连接验证 Executor 工作可延迟进程退出，但没有覆盖长时间 SQLite/文件/外部 I/O，也未断言该场景的 shutdown report 与 7.5 秒总预算。无法由客户端 Socket 关闭打断的业务调用仍可能使非 daemon Executor worker 延迟解释器退出。
7. **chat/Rescue2 HTTP handler：** chat 使用同步 `HTTPServer.handle_request()`，请求 handler 若长期阻塞，主线程需等 handler 返回后才继续退出循环；现有测试只验证监听端口释放，没有持有中的 HTTP 请求。Rescue2 使用 `ThreadingHTTPServer` daemon request threads；关闭监听 Socket不等于等待活动日志上传事务完成，现有测试也没有在 SIGTERM 时保持上传请求活动。
8. **Recovery Worker 测试边界：** chat 的 SIGINT/SIGTERM 子进程测试均将 Recovery Worker 启动函数替换为空函数；Rescue2 的 SIGTERM 测试也 stub 了 Recovery Worker。Rescue2 有单独 SIGINT/菜单退出测试实际启动 Worker，但不能外推为 chat/Rescue2 在 SIGTERM 与 Worker 并发运行时均已验收。

**审查结论与后续验证要求**
- Python shutdown 候选具备真实子进程、端口释放、Server2 单活动 HTTP handler 关闭及部分 Worker 生命周期自动化证据；属于可供后续独立审查的隔离候选，不是无残余风险的完整生命周期验收。
- 当前优先补测：Rescue2 双 SIGTERM；chat/Rescue2 活动 HTTP handler + SIGTERM；chat/Rescue2 SIGTERM 下真实 Recovery Worker；Server2 health/UDP bind 失败与 SQLite 长锁启动/退出；Dispatcher drain 超时后 Socket 关闭及报告一致性；Listener rebind 时排队任务与 Socket generation 所有权；Armbian systemd StopTimeout 实测。
- 不在本批修改隔离候选代码或测试；生产 runtime/tests/protocol/schema/dependencies/workflow 与 574 项 TODO checkbox 均保持不变。Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`，不构成 TS-NET-01 Exit 或 Framework Design Freeze。


### 6.12 P4-15：Python 三服务 shutdown 服务级故障注入与隔离修正（2026-12-08）

**核对身份**
- 测试分支 HEAD：`0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`；生产分支基准 HEAD：`4824334e8a80edef7f869ffce1c1dcd62c64a417`。
- 测试候选 Blob：chat.py `5ff1b05f1acebae64d0af3a2f44704e31560e8d2`；rescue2.py `1c9826f1f20eb7769cdc2897cf6a7402c7a3e217`；server2.py `c4ce7193c4b972feb6512cc56dfa371fcfa817a6`。
- 测试文件 Blob：`test_ts_net_01_chat_rescue2_listener_shutdown.py 67491d29fc3b89ed4f0d81af039ecc7312516a3c`；`test_ts_net_01_server2_sigterm_shutdown.py 50276e86eba77d288da2075c1571108140947d74`；`test_ts_net_01_python_shutdown_audit.py bf5688d249ded3a3c00fb96ffdb47c15c698a94f`。
- 生产对应 Blob 仍为 chat.py `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c`、rescue2.py `80817b4dfb5b5e39d197c0d627440f62950abaab`、server2.py `72b4709d5a78583af022e0e034a161dc44978d91`；没有同步。

**本批复现与修正**
1. Rescue2 双 SIGTERM：真实子进程在第一次 SIGTERM 已进入 Dispatcher drain 后接收第二次 SIGTERM，旧 handler 再次抛出 KeyboardInterrupt，子进程退出码 -2，清理中断；修正为 one-shot interrupt，第二次及后续信号只置位请求。最终回归通过。
2. chat 活动 HTTP + Recovery Worker：真实 HTTP handler 在主线程持有期间收到 SIGTERM，等待 handler 正常返回后关闭 Listener；同时启动真实 Recovery Worker 并确认 join 后不存活。
3. Rescue2 活动 HTTP + Recovery Worker：动态确认 ThreadingHTTPServer 默认 daemon request thread 会在 server_close 后被遗弃；修正为 daemon_threads=false / block_on_close=true，server_close 等待活动请求完成。真实 Recovery Worker 在 SIGTERM 下退出。
4. Server2 health/UDP bind 冲突：主 TCP Listener 可独立启动；health 绑定失败、UDP 绑定重试时收到 SIGTERM，后台线程退出，主端口关闭。
5. Server2 SQLite schema lock：真实 SQLite EXCLUSIVE writer lock 阻塞 UDP startup thread；bounded join 后线程仍 alive。旧报告 timed_out=false，修正为聚合 threads_alive、活动连接、Future 和 executor worker 状态，资源仍存活时将 timed_out 置 true 并加入 errors。
6. Dispatcher drain timeout：真实 UDP Socket + in-flight handler，drain 超时后仍执行 send revoke 与 Socket close；返回报告保留 timed_out=true，Worker 释放后完成清理。

**CI**
- Run [`48027387023`](https://github.com/shua00/rebackmyphone3test/actions/runs/48027387023) 精确 head SHA 匹配 `0cc3a8951d6abd58f8eb9d51e7f9a4f1cbce6df1`，整体 success；Python 659 tests / 1 skipped，Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2 reference model jobs 成功；Android Build skipped。
- 这是一组测试仓库隔离候选的自动化证据，不是生产 CI、APK build、真机 LAN 或 Armbian systemd 验收。

**残余风险**
- Listener rebind 时已排队旧 Socket task 与新 Listener Socket 的 generation/所有权交接尚无服务级专项测试；旧任务可能持有旧 Socket 引用。不得把本批 Dispatcher process shutdown 测试外推为 Listener rebind 正确。
- Armbian systemd 的真实 SIGTERM、KillSignal、TimeoutStopSec/StopTimeout、日志与进程退出时间仍待设备部署验证。
- chat 同步 HTTP handler 和 Rescue2 非 daemon handler 在请求不结束时仍可能延长 shutdown；本批只验证可释放的 held request，不证明所有阻塞业务调用均有硬上界。
- SQLite lock 用例证明报告能标记仍存活 Worker；不证明可强制终止 SQLite 阻塞调用。
- 本批仅修改测试仓库隔离候选代码/测试；生产 runtime/tests/protocol/schema/dependencies/workflow 和 TODO checkbox 均未修改。Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
