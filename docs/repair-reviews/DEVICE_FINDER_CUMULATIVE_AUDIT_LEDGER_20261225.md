# Device Finder 累计分支审计与选择性吸收台账

> 文档类型：持续审计检查点（非吸收授权）
> 日期：2026-12-25
> 仓库：`shua00/rebackmyphone3`
> 当前审计主线：`integration/device-finder-mainline`
> 固定源码基线：`69a035faad62d96dd06499d46d29d7de0b2d80d0`
> 生产权威分支：`feature/lan-p2p-v2-only`
> 状态：`AUDIT_IN_PROGRESS / READ_ONLY_SOURCE_REVIEW / NO_RUNTIME_ABSORPTION`

## 0. 恢复入口与硬性规则

本文件是本轮分支审计的累计检查点。对话中断后，先读本节、§1、§2、§9，再按“下一步”继续；不要重新执行已经完成的分支谱系盘点或重复审查已标记完成的功能。

1. 当前 integration HEAD 必须先从 GitHub 重新读取；若变化，记录新 HEAD，并只复核受影响差异，不覆盖历史基线。
2. 生产权威仍是 `feature/lan-p2p-v2-only`。integration、test、audit 分支的代码/CI不能描述成生产已同步或生产已验证。
3. 当前工作只做审计和文档记录；不改 runtime、不合并 PR、不部署、不安装 APK、不启动真机测试。后续若需实现或吸收，必须按专题取得明确授权。
4. 不整分支合并；按功能/文件/语义选择性吸收。旧分支中的同名文件不等于当前缺失；不同文件名也不等于功能缺失。
5. CI 证据绑定精确 tested SHA、Run ID 和 Job 终态。测试分支通过不等于当前 integration 或生产通过；当前源码静态相似也不能替代当前 HEAD 复测。
6. 保持项目不变量：即时可靠通信、项目感知、事件驱动、近零空闲能耗。不得用 1 秒轮询、重复 timer 或全局扫描掩盖调度缺陷；不得增加 TrackingService 的无边界复杂度，优先抽取内聚职责和窄接口。
7. 重要更正追加到 §8；不得静默覆盖旧结论。所有候选最终进入 FEATURE_ABSORPTION_LEDGER、INTEGRATION_GAP_REGISTER、BRANCH_DISPOSITION 和 CI_EVIDENCE_INDEX。

## 1. 固定基线与分支治理

### 1.1 当前固定 HEAD

| 对象 | 分支/提交 | 说明 |
|---|---|---|
| integration | `69a035faad62d96dd06499d46d29d7de0b2d80d0` | 本轮代码审计基线 |
| INIT-04 | `test/zte-init04-ready-gate-20261216` @ `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` | READY Gate 基线 |
| Recovery | `test/lan-p2p-recovery-init04-integration-20261217` @ `e2e72ea1e1b509f35fbc48379a6ec61fa4576908` | INIT-04 后继 |
| Three-Service | `test/stage0-three-service-e2e-20261218` @ `4ac2c6e5b750335f7d2c6c67927da5df53e23819` | 三服务进程测试历史节点 |
| Cross-Platform | `test/stage0-cross-platform-faults-20261218` @ `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` | INIT-04 Stage-0 主要候选审查入口 |
| Audit | `audit/lan-p2p-third-party-package-20261217` @ `068261cc057d0b38012531e5df53e87a7f907a23` | U01-U38 独立审计资产 |
| ZL-03 | `integration/zl03-a-d-20261223` @ `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` | 与当前 integration 分叉 |
| PR #21 | `integration/rescue2-fragment-899-regression-20261225` @ `bed89f22bcc81a6adc2afbd64d3766f8c92dd866` | `TEST_ONLY_SELECTIVE_CANDIDATE / REVIEWED / AWAIT_USER_APPROVAL`；+35/-4 test lines add valid 899-byte chat.fragment + bad-HMAC same-size case; 10/10 CI; base 69a is 81 commits behind current but only docs changed; mergeable=true |

### 1.2 谱系结论

- INIT-04 → Recovery：54 commits ahead / 0 behind。
- INIT-04 → Three-Service：56 ahead / 0 behind。
- INIT-04 → Cross-Platform：95 ahead / 0 behind。
- Recovery → Three-Service：2 ahead / 0 behind。
- Three-Service → Cross-Platform：39 ahead / 0 behind。
- 以上是 Stage-0 内部继承关系，不代表它们是当前 integration 的祖先。
- INIT-04、Recovery、Three-Service、Cross-Platform、Audit 相对当前 integration 均为分叉审查对象；Audit 分支不整体吸收。
- 当前 integration 与生产权威分支也处于 diverged 状态；不可把 commit ahead 数量当成“待生产吸收功能数”。

### 1.3 44 分支盘点边界

44 个远端分支的第一轮 HEAD/merge-base/ahead-behind/文件差异规模盘点已完成。此项只是谱系清点，不代表 44 个分支均完成逐文件/行为审计。下一轮按功能重叠和历史来源分组，避免同一成果在多个旧分支重复排批。

## 2. 统一分支与 PR 处置

| 来源 | 当前状态/事实 | 处置 |
|---|---|---|
| PR #11 INIT-04 READY | Open；后续已由 PR #12 合入 Recovery | 历史验证入口，不作为当前 integration 吸收入口 |
| PR #12 INIT-04 → Recovery | 已合并到 Recovery | 谱系证据 |
| PR #14 Recovery → Three-Service | Draft/Open | Stage-0 内部历史节点 |
| PR #15 Three-Service → Cross-Platform | Draft/Open | 以 Cross-Platform 为最终审查入口 |
| PR #16 Rescue2 diagnostics | Closed/unmerged | 只提取差异化测试和诊断资产 |
| PR #17 ZL-03 A-D | Draft/Open，45 files，base stale | 按功能选择性审查，不整分支合并 |
| PR #19 Stage-0 | Draft/Open，173 files，base stale | 173 文件旧清单需以当前 69a HEAD 重新映射 |
| PR #20 Rescue2 receive regression | 已合并，merge commit `69a035fa...` | 已在当前 integration；不重复吸收 |
| PR #21 Rescue2 fragment 899 regression | Open；base snapshot `69a035fa...`，当前 integration 已前进 81 docs-only commits；head `bed89f22...` | `TEST_ONLY_SELECTIVE_CANDIDATE / REVIEWED / AWAIT_USER_APPROVAL`；10/10 checks success；mergeable=true；未合并 |
| `fix/p0-ts-net-01-primary-ingress-lease` | 旧版 P0 前驱 | 由 Cross-Platform 演进版统一审查，不单独排批 |
| `fix/p0-no-wifi-lease` | 关键语义已在当前主线 | `ALREADY_PRESENT`，不重吸收 |
| `integration/ts-lc-listener-ack-gate`、`integration/ts-reg-03-unregister-cleanup` | ServiceRegistrationGate/测试 Blob 与当前主线匹配 | `ALREADY_PRESENT` |
| `test/r-ack-receipt-race`、`test/r-ack-retry-gate-cleanup` | ACK Receipt 核心类/测试与当前主线匹配或被更新实现替代 | 合并为历史证据，不重复排批 |
| `fix/ci-test-lifecycle-races` | DiagnosticExecutor 测试已在当前主线；生命周期测试更完整 | `ALREADY_PRESENT_OR_SUPERSEDED` |
| `test/fragment-build-observability-20261222` @ `0acdc263e3ca` | 16 commits / 4 net paths vs CrossPlatform; Run 51036379229 10/10 incl Android Build | `TIMING_DIAGNOSTIC_SELECTIVE / WAKELOCK_DEFERRED`；WakeLock 当前覆盖每次消息预检，需当前 PayloadCache/Builder 适配与能耗证据 |
| `test/rescue2-fragment-diagnostics-20261222` | PR #16 closed; runtime diagnostics already present; all 5 new test files exact-Blob present in current integration; branch-only diagnostic tests moved to `test_lan_p2p_fragment_diagnostics.py`; production docs same/newer | `NO_ABSORPTION`; only current runtime logging risk F59/G-M24 remains |
| `fix/rs-ch-minimal-packages-20261213` + `fix/source-identity-header-safety-20261213` | 逻辑连续的 Build Identity/最小包/Header Tool 工作线 | 合并为一个逻辑审查单元，四个独立功能批次 |
| `archive/rescue2-diagnostics-2026-11-27` | 历史归档 | 不吸收 |

### 2.1 PR #17 ZL-03 A-D 的当前语义状态

- **A Target Build Admission**：当前已有 `LanChatTargetBuildAdmission`（SHA `32e1424478bfc204fb57814f83e67304859b3feb`）并接入 TrackingService；候选独有测试“changed verified endpoint bypasses same-endpoint cooldown without resetting budget”当前测试中缺失，列为 test-only coverage candidate。
- **B Outbox Wake Planner**：当前已有演进版 `LanChatOutboxWakePlanner`（SHA `342900b407a8ee94be6182dc96657bb6f4b9d600`），并组合 PeerDiscoveryBackoff/单一 WakeTimer；不复制旧 helper。
- **C Fragment Packet Cache**：候选整包 per-message×peer cache 不吸收。当前 `LanChatFragmentPayloadCache`（SHA `b87b23b8e9367a720f14923910e2ca52bbc7cc18`）+ `LanChatFragmentWindowBuilder`（SHA `3d53dea3c9c1e10d75ad40487f77c3a3c5630721`）缓存消息级 payload、只编码当前缺失窗口，属于演进/替代设计。
- **D FileLogger Batch I/O**：当前 FileLogger（SHA `b0dbc3592726c3468c9ef2e92f16ac2bb90ea4aa`）已有有界队列/批量写/合并/清理节流；11 项测试，等价实现已存在。
- **重要谱系更正**：PR #17 head `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` 与当前 integration `69a035fa...` 是 `diverged`，共同祖先 `6d48010604b84ab0e2e235f703e82c1efdaed69c`；不能标记为当前 integration ancestor。PR #17 head 自身 8/8 checks；当前 integration HEAD 10/10 checks。两者均不能替代逐功能比较。

## 3. U01-U38 审计发现映射（当前 integration 源码状态）

状态说明：
- `SOURCE_CONFIRMED`：当前源码路径/语义已核实，不代表当前 HEAD 已运行专项回归。
- `RERUN_REQUIRED`：Audit 旧 Run 不足以证明当前 HEAD，必须在当前基线适配并复测。
- `CONDITIONAL`：依赖真实设备/多进程/产品语义条件，尚无生产故障证据。
- `NOT_CONFIRMED`：测试未复现或当前调用链已有保护。
- `TEST_CANDIDATE`：测试资产有价值，尚未进入当前 integration。

| ID | 级别 | 当前结论 | 当前处置/下一步 |
|---|---|---|---|
| U01 | HIGH / PARTIALLY_FIXED | Integration Java serializer 已修正 slash escaping 与非 BMP key code-point 排序，并通过共享六类 v2 wire/HMAC vectors；ART API30/API35 仍未执行 | 保留 OPEN：增加 ART API30/API35↔Python 双向 vectors，并补齐 quote/backslash/C0、malformed UTF-8、duplicate-key policy |
| U02 | HIGH | server2 用户指定未知 IP 时，空 fixed Peer 集合可能退化为全接口/全网广播，扩大目标范围 | 当前源码确认；保留原始 IP 目标意图，定向发现或明确失败；当前 HEAD loopback 回归待补 |
| U03 | MEDIUM | Python Fragment Session 注释称 completed tombstone，但实际 TTL 未延长；过期后重放尾片会创建不完整 Session，无法恢复最终 ACK | 当前源码确认；超过 TTL 的 final-ACK replay regression |
| U04 | MEDIUM | Python Fragment Session 数量/字节预算全局 COUNT/SUM，不按 Peer/receiver scope 公平隔离 | 当前源码确认；按 Peer/Scope 配额和公平性测试 |
| U05 | LOW | BoundedPacketDispatcher close/submit 竞态可能出现 submit 返回成功但任务无人消费；限于 shutdown 路径 | Audit Run 竞态证据；当前调用影响/修复方案待核实 |
| U06 | LOW | Python Worker 虽可由 ACK 事件唤醒，但仍每秒 wait/scan；chat.py/rescue2.py 新 Outbox 路径未主动 wake | `PYTHON_RECOVERY_WORKER_AND_ENDPOINT_AUTHORITY`；deadline/event scheduler + idle wake 测量 |
| U07 | MEDIUM | 当前 server2 worker/supervisor 为无限循环，无统一 Stop Event/退出围栏 | 与 U06 同批；候选 Stop Event 传递本身还有缺陷 |
| U08 | MEDIUM | server2 chat.ack active-route 分支将 Peer 类型硬编码为 android/android-main，可能覆盖 Rescue2 身份 | 当前源码确认；按已认证 envelope 保留/验证服务类型 |
| U09 | MEDIUM | Rescue2 上传先按 Content-Length 读 body 后验 token；gzip 解压无展开大小上限 | 当前源码确认；读取前限长、认证后有界解压/并发/时间预算 |
| U10 | MEDIUM | 当前 Fragment Builder 对 bitmap `1111111101000000` 仍可能重发 `[8,10,11,12,13,14,15]`，选择性洞重传预期仅 `[8]` | 当前源码语义确认；测试/修复需覆盖尾部超时恢复、Path A→B、Lease 失效 |
| U11 | MEDIUM | Android Fragment attempt 先记账后查 ACK；ACK 竞态导致所有 datagram 被跳过时可能消耗未发送 attempt，缺 reservation 身份绑定退款 | 需引入 reservation token/compare-release，不能简单 attempt_count-1 |
| U12 | MEDIUM | Android Fragment Session 32 个全局 cap、2MiB 全局 cache budget，未按 Peer/receiver scope 隔离 | 当前 Store SQL 确认；与 U04 分开测试/修复 |
| U13 | MEDIUM | Android JSONObject/JSONTokener 宽松语法；需要评估单引号/注释/尾随数据严格性和兼容性 | parser strictness hardening；非已证实 HMAC 绕过 |
| U14 | LOW | API30/34 Robolectric 深度 JSON 530 array/175 object 未复现 StackOverflow | 保留 ART 真机待验证，不列确认故障 |
| U15 | CONDITIONAL | Broadcast challenge 可在短有效窗口由多个 Peer×Path 响应；当前 PathRegistry 支持同 Peer 多 Path | 保留 multipath 语义；不得简单改为 nonce 单次消费 |
| U16 | LOW | Python record_peer/challenge API 将业务拒绝与 DB 异常折叠为 False，调用方难以诊断 | 错误分类/可观测性改进，不是已证实数据损坏 |
| U17 | MEDIUM | Android NetworkInterface 枚举未显式过滤 isPointToPoint；无真实 OEM P2P 错误路径复现 | OEM 网络分类待验证；不能误过滤 Wi-Fi Direct |
| U18 | LOW | Android message_id 可含控制字符；FileLogger 只处理 CR/LF；日志先写内存/Logcat | schema/log hygiene；验证真实 CR/LF/C0/C1 通过所有 sink |
| U19 | LOW | RouteBinding accessor 未独立比较完整 PathVersion，但真实发送路径还检查 Lease/Owner/Registry | 防御性 API 契约改进；无已证实 stale-route bypass |
| U20 | LOW | Fingerprint collision 只有理论可能，无错误路由实证 | 保留观察，不先改 hash 方案 |
| U21 | NOT_CONFIRMED | 生命周期原子性测试覆盖较好 | 保留现有证据，不重复移植 |
| U22 | LOW | legacy setTargets deadline 不一致只出现在 SharedPreferences 迁移路径 | 无当前投递影响证据；低优先级 |
| U23 | NOT_CONFIRMED | Python schema bootstrap 正常入口/Worker 调用前已有 ensure schema | API 前置条件记录，不列当前故障 |
| U24 | NOT_CONFIRMED | 本地 READY bit 可能残留 true，但 Owner revoke 后 Runtime Lease/Owner/Service gate 阻止实际消费 | 不把 READY bit 单独当授权；无绕过证据 |
| U25 | LOW | NetworkEventFilter Map 各自最多 32 项；事件合并/PathVersion 去重，额外 reconcile 有界 | 低优先级性能监测 |
| U26 | TEST_CANDIDATE | Audit 分支 Android Fragment receive 测试比当前多 7 项跨 Path/并发/迟到尾片场景 | 适配当前接口后优先 test-only 吸收 |
| U27 | MEDIUM | Pairing ReplayGuard 256 全局槽位、120s TTL；TCP Transport 在 Host 活动会话准入前消耗槽位；三个生产类 Blob 与 Audit 完全相同 | Audit Run `50198652198` 6/6 loopback；当前 HEAD 需重跑，先做会话准入/身份验证再占容量 |
| U28 | MEDIUM / CLOSED_ON_INTEGRATION | due-Peer/known-Peer 两次读取不再直接授权 egress；每个目标经 immutable RecoverySnapshot + final Route/Lease/target CAS | BC-06D/F exact-SHA CI 与 Windows/Linux race evidence 通过；ZTE→Rescue2 field final-ACK remains separately UNVERIFIED; BC-07B/U39/U08 remain separate |
| U29 | NOT_CONFIRMED | 两端 duplicate JSON key 都 last-key-wins；改变字段不重签名会两端都拒绝 | 非已证实认证绕过 |
| U30 | ADOPTED_SHARED_TEST_ASSET | 六类 v2 packet vectors 已合并为 Python/Android 共用 fixture，逐字节比较 wire/HMAC 并验证 v2-only 拒绝路径 | Python + Robolectric Android exact-SHA CI pass；ART API30/API35 remains U01 residual |
| U31 | LOW | FileLogger CR/LF 编码不覆盖全部控制字符；Rescue2 diag 字面替换需实测真实控制字符 | 日志卫生/隐私硬化；不宣称已脱敏 |
| U32 | TEST_CANDIDATE | Android Fragment 跨 Path、最终 ACK 恢复、并发 commit、517 片完整提交等候选测试 | 前六项优先适配；性能项单独基准 |
| U33 | LOW | PSK overload 多为防御性硬化，当前无生产调用触发证据 | 可保留，不阻塞主线 |
| U34 | LOW | JCA 对非 P-256/畸形 EC key 拒绝有 JVM 证据，缺 ART/OEM Provider 实测 | 低优先级 ART/OEM 验证 |
| U35 | LOW | Fragment ACK schema PRAGMA 约 0.165ms/ACK | 性能低风险；不先优化 |
| U36 | CONDITIONAL | process-local lock 仅在同 scope 多进程共享 DB 时产生跨进程竞争；默认服务 scope 不同 | 记录拓扑前提，不夸大为当前竞态 |
| U37 | LOW | chat.py 首发与 retry display name 不一致，偏 UI | 非协议/投递故障 |
| U38 | TEST_CANDIDATE | 三服务独立进程 E2E 已在 Cross-Platform 候选中存在，但 proxy/shared DB/长分片/rescue2 发起/三服务优雅关闭等仍缺 | Stage-0 E2E 继续补齐，不宣称完整验收 |

### 3.1 关键 U 项原始证据索引

- U02 Audit loopback Run `50094561552`：5/5（旧候选版本；当前 HEAD 仍需复测）。
- U03 Audit Run `50096195503`：Python TTL 后失败、Android positive control；当前 Python 实现不同，需当前 HEAD 复测。
- U04 Audit Run `50097426405`：32 Session 全局配额阻塞其他 Peer/Scope；当前源码机制仍在，需当前 HEAD 复测。
- U06/U07：当前源码已确认 1 秒轮询/无 Stop Event；Stage-0 候选 worker 需修复 stop_event 传递后再验收。
- U14：API30/34 深层 JSON 测试未复现。
- U27 Audit Run `50198652198`：6/6 真实 TCP loopback；Guard/Transport/Host 三个生产类当前 Blob 与 Audit 完全相同。
- U16/U17/U18/U25/U31 等 Audit Runs 的历史通过结果不能替代当前 HEAD 的 runtime 复测。

## 4. 当前主线重要差距与选择性候选

### 4.1 PATH_PLAN_AND_LISTENER_RECONCILIATION（优先候选批次）

当前主线缺口：
- `LanTransferPathSet` 遇到多个未表示 AP 候选时可能整体拒绝，连同已验证 STA Path 一起丢失。
- 当前 `currentLanTransferPathSet()` 未将真实 Default Wi-Fi Network/route fingerprint 传入 Primary 选择；无 preferredNetwork 时 `LanChatListenerPathPlan.from(paths)` 可能按排序选择首项。
- Primary Listener Admission 未要求完整 Path Plan；Path Plan 缺失时仍可能走兼容 fallback 并 wildcard bind UDP 8888。
- 同一 PathGeneration 下 Snapshot stale 或 Preferred Primary 改变时，没有完整 rebind 检查。
- Soft AP ENABLING/DISABLING 中间状态仍可能触发路径刷新。
- 当前没有同等的 Peer×Path×Nonce HELLO 去重及 Listener READY 后有界恢复探测 burst。

以 Cross-Platform 演进版为候选，不单独吸收旧 P0 分支：
1. Path Set：保留所有已验证 STA 和互不重叠 AP；只拒绝冲突 AP 子集。
2. Primary：使用真实 Default Wi-Fi Network/route fingerprint；Mobile Default 不等于没有 LAN。
3. Admission：现代 Android 必须有完整计划和有效 LAN Primary；API21–22 才允许已验证 legacy Wi-Fi fallback。
4. Listener rebind：同一 PathGeneration 内 snapshot stale 或 primary-plan mismatch 都需处理。
5. Hotspot：只对稳定 AP 状态发布/刷新 Path Snapshot。
6. READY 后有界 0/2/5s probe；与现有 Backoff、Lease、Generation、Service Epoch 合并，不新增永久 scheduler。
7. 同 Path nonce dedupe：Peer×Path×Nonce 有界短窗口。
8. `DirectedChallengeAdmissionRegistry` 在候选中没有实际调用点，不吸收为 runtime。

候选证据：Admission Policy 6 tests；PathSet 35 tests；Cross-Platform 的相关代码等效 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe` 有 10 successful checks、1 skipped；最终文档 HEAD `4331df...` 自身无 Check Runs，8 个后续提交仅改文档。最新 PathSet 冲突隔离代码提交 `10ace52d...` 的 build skipped 且 Python failure，需当前 integration 重新构建。

### 4.2 PYTHON_RECOVERY_WORKER_AND_ENDPOINT_AUTHORITY

合并审查 U06/U07/U08/U28：
- 取得一致、带 provenance 的 Peer/Path/Lease 快照，避免 due Peer 与 known Peer 两次读取竞态。
- 只对当前合法 endpoint/lease 恢复发送；区分历史最后成功 endpoint 与新变化、尚未验证的 endpoint。
- 等待最近持久化 Retry Deadline 或事件，不每秒扫描。
- Stop Event 必须传入 worker 和 supervisor；Stop 后不允许 supervisor 重新启动已退出 worker。
- chat.py/rescue2.py 新 Outbox enqueue 必须发出正确 wake。
- ACK 更新保留/验证 envelope 的 service type，不硬编码 android。
- 测试覆盖 worker deadline、event wake、Stop/Signal、endpoint 变更、suspect/expired lease、ACK Peer 类型、Executor/DB 异常。

Stage-0 候选文件 SHA：server2 `a03c8ee79e9cd2dba1c37073ffc55c1619ca239f`；rescue2 `e3cdab130f5be0f1fb1f9913ac73e2f9c8492770`；chat `b50fe3add5176b123866378e6d9417790d8510f4`。候选 server2 supervisor 调用漏传 Stop Event；rescue2 仍有 sleep(1)/bind error sleep(5/10)，需修复后再吸收。

### 4.3 STAGE0_RUNTIME_LIFECYCLE / PORT_ISOLATION / PROCESS_E2E

当前 integration：
- server2 固定 8080/8887，恢复 Worker 每秒 wait/scan，无 Stop Event。
- rescue2 固定 9090/8889，无候选 Stop Event/可配置端口组合。
- chat 固定 8082/8890，无统一 Stop Event/Build Identity。
- 当前无 DF_HTTP_PORT/DF_HEALTH_PORT/DF_UDP_LISTEN_PORT 环境覆盖。

Cross-Platform 候选：
- 有三服务独立 OS 进程 E2E，使用临时目录、隔离 SQLite、loopback 和独立端口；验证 Peer Challenge/ACK、双向消息、三服务分别重启、Outbox 保留固定接收人并恢复投递。
- 仍缺 chat.py proxy 模式/启动顺序、server2/rescue2 shared DB 拓扑、长消息 Fragment ACK/window/retry、rescue2 发起反向消息、三服务各自 graceful shutdown/端口释放/DB 完整性。
- Windows server2 lifecycle 使用固定端口 18080/18081/8887/8888，有 runner 冲突风险；POSIX 预留端口后关闭再启动有小型 TOCTOU 窗口。
- server2 候选 start_server 尚未证明 HTTP server/executor 在 finally 中显式关闭、活跃请求 drain；不能把 server2 生命周期测试外推成三服务关闭已完成。

### 4.4 BUILD_IDENTITY_AND_PACKAGE_PROVENANCE

当前 integration 没有统一 `build_identity.py`；server2/rescue2 是静态 BUILD_VERSION，chat 无统一身份。
`fix/rs-ch-minimal-packages` 与 `fix/source-identity-header-safety` 是一条逻辑候选线，拆为：
- Android + Python 三服务 Build Identity；
- RS/CH 最小包构建和 runtime closure manifest；
- Armbian server2 最小包/preflight；
- `unify_headers.py` 安全化（默认只读、显式 apply、逐文件 manifest/备份/恢复）。

限制：Python Reader 当前只验证组件主脚本 SHA，不等于验证所有共享依赖；包 manifest/SHASUMS 与 runtime reader 校验是两件事。Header Tool 多文件批量写入中途失败不会自动回滚此前成功写入文件。最终候选 HEAD `6e528489...` Run `49317220470`：10 个执行 checks 成功，Android build 因无 Android 改动跳过；中间失败和后续修复应保留在证据索引。

### 4.5 RESCUE2_FRAGMENT_FAULT_TESTS

- PR #21 base snapshot 69a035fa is 81 commits behind current integration; intervening changes are docs-only and GitHub marks mergeable=true. Current test file already covers 378 fragments and 899-byte chat.message; PR adds valid/bad-HMAC 899-byte chat.fragment plus post-reject listener recovery. Exact head CI 10/10.
- PR #16 closed/unmerged 的独有资产包括接收进程重启 SQLite 恢复、UDP queue overflow 后 ACK channel 仍工作、dispatcher restart/backpressure/worker failure。
- 避免重复：PR #21 已覆盖部分 378-fragment listener path；PR #16 保留其独立 restart/overflow/dispatcher tests。只吸收适配当前主线后的测试，不覆盖 runtime 文件。

### 4.6 ANDROID_FRAGMENT_RECEIVE_AND_SEND

- U10：当前 Builder 只跳过 ACK bitmap 已确认片；当后续 ACK 证明前面有洞时，仍会重发窗口内所有其他未 ACK 片。需评估 selective-hole retransmission，且保留尾部超时恢复。
- U11：attempt reservation 需要唯一 token/compare-release，未发送任何 datagram 时才释放；部分发送需保留 attempt/endpoint 证据。
- U12：全局 Session/byte quota 需要 Peer/receiver scope 公平性。
- U26/U32：Audit branch 的跨 Path final ACK replay、late-tail、concurrent commit、517-fragment 等测试适配当前 seam 后优先 test-only。
- 旧 `LanChatFragmentRetryDispatcher` 不直接替换当前 Builder+PayloadCache；ZL03 C 的整包 target cache 不吸收。
- 当前 fair `ReentrantLock(true)` 发送锁保留；Cross-Platform `LanChatTransmitOrderGate` 没有证明解决当前性能瓶颈，且 ticket 在构建完成后才 reserve，可能提前消耗 discovery attempt，暂不吸收。

### 4.7 LISTENER_READY_RETRY_AND_SHUTDOWN

Cross-Platform 候选值得选择性提取：
- `LanChatListenerInstance` 实例级 ingressReady、STARTING grace、stop 后禁止迟到 READY。
- Listener RetryBackoff 的有限快速失败预算/NO_RETRY/Path Change reset，但必须有低频有界自愈恢复，不能五次失败后永久停摆。
- onDestroy 先关闭 Registration Gate、发布 DESTROYED，再关闭 Dispatch Gate/撤销资源。
- 主 Listener retry 使用单 Runnable 槽，Runnable 出队后仍验证身份。
- 次级 Listener 当前主线按 Role/Path 隔离的预算和 Broadcast Ingress 资格更完整，不覆盖。
- 需补 Retry 已出队时销毁、替代 Listener READY 后旧失败迟到、旧 Service 网络回调、Maintenance 已排队时销毁等测试。

### 4.8 DIAGNOSTIC_BUNDLE_EXPORT

Audit 分支 exporter 有 ZIP manifest/hash、32 files/32MiB 名义预算、100 history rows/30d、独立 SQLite API、5s log flush barrier、后台导出/上传；不包含 raw DB/WAL。
风险：无自动日志脱敏；远程命令可触发上传；copyEntry 读到 EOF 未执行硬预算；上传 gzip ByteArrayOutputStream 导致内存峰值；只有 3 个测试。
处置：`SELECTIVE_CANDIDATE / DEFERRED_SECURITY_REVIEW`。先明确 consent/redaction、硬流式上限、临时 GZIP 文件上传和失败隔离测试。Exporter 类/测试有成功 Android CI，但后续 TrackingService upload call chain 的最新代码树未完整验证。

### 4.9 FRAGMENT_BUILD_OBSERVABILITY

分支 `test/fragment-build-observability-20261222` HEAD `0acdc263...` 10/10 checks success。Timing diagnostics 可适配当前窗口构建；WakeLock guard 60s timeout/release finally 的生命周期值得保留，但旧候选按完整 per-target packet build 设计，当前只构建最多 8 片窗口。需 API30/35 测量后决定是否加 WakeLock。

## 5. PR #19 173 文件台账当前化要求

生产分支旧文件 `PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md` 的基线是 integration `a5dda417...`，已落后当前 HEAD；当前 integration 相对该基线前进 96 commits、30 files changed。旧台账不能继续按原执行顺序使用。

当前校准：
- D1 `P19-OUTBOX-ELIGIBILITY`：已实现并接入当前 TrackingService，不再是待吸收。
- D2 `P19-PEER-DISCOVERY-RECOVERY`：Android Backoff helper 部分实现；Python worker 仍每秒轮询，内存态/持久化/重启语义仍需核查。
- D3 `P19-HOTSPOT-LISTENER-FENCE`：Hotspot Interface Registry 已接入，但完整 Soft AP 状态机/Registration Fence/Listener 角色切换仍需审查。
- P5 Build Identity：未进入当前 integration，另列独立工作线。
- P6 Python Stage-0 runtime：未吸收；当前 server2/rescue2/chat 仍固定端口/无统一 Stop Event/无 deadline-aware worker。
- P7 point-to-point interface filter：仍待设备分类验证。
- P8 Stage-0 tests：候选存在，尚未完整适配当前主线。
- D4 Diagnostic Bundle：延期，需先关闭隐私/尺寸/内存边界。
- PR19 的 173 路径清单是历史 inventory；应以 69a 当前 HEAD 重算文件级状态，不以旧基线数字宣称当前已完成。

## 6. 候选 CI 证据索引（非当前主线等价证明）

| 候选/主题 | 精确 SHA / Run | 结果 | 证据边界 |
|---|---|---|---|
| Cross-Platform 源码等效 CI | `da36a6bf371ea9db638de4d018b9bed48cb891fe` | 10 success + 1 skipped（Android build） | 后续 8 commits 到 `4331df...` 仅文档；最终 HEAD 自身无 checks |
| Cross-Platform Stage-0 E2E | 同上源码树 | 独立进程/Windows/Linux/Armbian jobs 成功 | 不覆盖 proxy/shared DB/完整长分片/三服务优雅关闭 |
| PR #17 ZL-03 | `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` | 8/8 | 与当前 integration 分叉 |
| 当前 integration | `69a035faad62d96dd06499d46d29d7de0b2d80d0` | 10/10 | 当前 integration 基线，不代表生产权威分支 |
| PR #21 Rescue2 fragment 899 | `bed89f22bcc81a6adc2afbd64d3766f8c92dd866` | 10/10 | PR open/mergeable；test-only delta reviewed; await user approval |
| Rescue2 fragment diagnostics | `a9f2658d8d97df2260a9ef65907be15e0d91f212` | 7 success + Android build skipped | PR #16 closed/unmerged |
| Fragment build observability | `0acdc263e3cab423dc3a4400c909a5f868e33bf6` | 10/10 | 旧全包构建调用模型，WakeLock 不可直接照搬 |
| RS/CH minimal package | `6e5284898c7672e29bb70506da78d030725d33b6` / Run `49317220470` | 10 success，Android build skipped | Build Identity/runtime closure 仍有边界 |
| P0 Admission/Path | `7318ac485c`, `7932652341`, `be6e288ca7` | 各 10/10 | 较早核心改动通过；最新 `10ace52d...` build skipped/Python failure |
| Diagnostic exporter | `f7510c0669c7cd32bb197abf655afd5f6beac565` | 10/10 | exporter 类/测试成功；后续 TrackingService call chain 未完整验证 |
| U27 ReplayGuard | Audit Run `50198652198` | 6/6 loopback | 当前三个生产类 Blob 相同；当前 HEAD 仍需 rerun |
| U02/U03/U04 | Runs `50094561552`, `50096195503`, `50097426405` | 旧候选回归通过 | 当前源码版本有变化，需当前 HEAD 复测 |

## 7. 最终交付物结构

审计完成时，统一交付以下四份逻辑表（可同一文件分节或拆成文件，但只能有一个主入口）：

1. **FEATURE_ABSORPTION_LEDGER**：来源分支/commit、功能/文件、当前主线 owner/Blob SHA、语义差异、测试/CI、风险、处置、依赖。
2. **INTEGRATION_GAP_REGISTER**：当前主线缺口、源码证据、影响、复现测试、验收标准、责任模块。
3. **BRANCH_DISPOSITION**：44 分支逐项 HEAD/merge-base/ahead-behind、谱系分组、重复/替代/已吸收/待审/不吸收理由。
4. **CI_EVIDENCE_INDEX**：Run ID、tested SHA、Job 终态、跳过/失败、代码等效关系、证据限制。

处置枚举固定为：
`ALREADY_PRESENT`、`SUPERSEDED`、`SELECTIVE_CANDIDATE`、`TEST_ONLY_CANDIDATE`、`CURRENT_GAP_CONFIRMED`、`RERUN_REQUIRED`、`CONDITIONAL_DEVICE_VALIDATION`、`DEFERRED_SECURITY_REVIEW`、`DO_NOT_ABSORB`、`NOT_CONFIRMED`。

## 8. 更正记录（不可删除）

- **C-001 / PR #17 谱系更正**：此前误称 PR #17 head 是当前 integration ancestor；精确 compare 显示 `diverged`，merge-base `6d480106...`。已撤销 ancestor 结论。
- **C-002 / PR19 Stage-0 Python runtime 更正**：旧选择性审计文档称当前 Python 服务已有端口隔离/生命周期能力，当前 integration 源码复核证明不成立；见同目录 `PR19_STAGE0_SELECTIVE_ABSORPTION_AUDIT_20261225.md` 的正式勘误。
- **C-003 / U-10 当前 Builder 更正**：当前 Builder 对 bitmap `1111111101000000` 仍重发 `[8,10,11,12,13,14,15]`，不是只补洞 `[8]`；需当前 HEAD regression。
- **C-004 / P0 Admission 吸收来源更正**：P0 是历史前驱；以 Cross-Platform 演进版作为 Path/Listener 批次唯一候选来源。
- **C-005 / PR #17 ZL-03 语义处置**：A/B/D 当前已有等价/演进实现；C 被当前窗口+payload cache 设计替代；只留独有测试候选。
- **C-006 / Python U-03 tombstone 注释更正**：当前 Session TTL 创建时设定，完成后未延长；注释不等于实现 tombstone。

## 9. 下一步恢复队列（从这里继续，不重做前项）

### 已完成并锁定，不重复审查
- 44 branches 第一轮谱系/差异规模盘点。
- INIT-04 → Recovery → Three-Service → Cross-Platform 继承链。
- PR #17 A/B/C/D 功能语义比较和分叉关系更正。
- Cross-Platform Path/Listener 候选第一轮比较。
- Stage-0 Python 当前源码端口/Stop Event/Worker 对照。
- Audit U01-U38 第一轮映射及 U02/U03/U04/U06/U07/U08/U10/U12/U27/U28 关键当前源码复核。
- PR #21 / PR #16 Rescue2 测试资产去重。
- Build Identity、Diagnostic Bundle、Fragment Build Observability 候选第一轮审查。
- ACK Receipt/ServiceRegistrationGate/旧 lifecycle 分支重复成果去重。

### 下一批继续
1. 完成剩余旧分支功能审查：`fix/primary-snapshot-dispatch`、`test/primary-snapshot-base`、`test/network-refresh-idempotency`、`test/lan-multipath-*`、`test/lan-ap-path-admission`、`test/init-b01-b12-fault-injection`、`fix/dialer-recovery-selfcheck`；逐项标记当前主线等价/独有增量。
2. 复核 Cross-Platform Path/Listener 剩余调用点与竞态测试，尤其 primary listener snapshot rebind、PathSet conflict isolation、AP state transition、HELLO dedupe、probe burst。
3. 复核 Android Fragment ACK/Retry 与 Path A→B fallback 组合边界；不重审已确认的 ACK Receipt 核心类。
4. 将 PR19 173 文件清单以当前 69a HEAD 重算，修正 D1/D2/D3/P5/P6/P7/P8/D4 状态；不要仅更新日期。
5. 补齐 44 分支逐项 BRANCH_DISPOSITION 表。
6. 完成后先提交台账供用户复核/批准，再统一组织吸收；不在审计中途零散移植。

### 每次恢复必须先做

- 读取当前 integration HEAD。
- 读取本文件 §0、§1、§8、§9。
- 对照 GitHub 当前 PR/branch/CI 状态。
- 仅执行 §9 未完成项。
- 本批完成后追加新的检查点和精确 SHA；不要重跑已经锁定的源码审查。

## 10. 本次检查点提交边界

- 仅新增/更新审计文档。
- 未修改 Android/Python runtime、测试、workflow、schema、build/deployment。
- 未合并或关闭任何 PR。
- 未更新生产权威分支。
- 未构建、安装 APK、部署或重启服务。
- 当前 integration workflow 的 push paths 明确不包含 `docs/**`；本次纯文档提交预期不触发 CI。提交后仍需核实 Actions 实际事实。


---

## 4.10 Primary Snapshot / Multipath 分支组第二轮源码复核（2026-12-25）

> 本节以 Cross-Platform HEAD `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` 为最终候选源码入口；当前 integration 源码仍以 §1 的 `69a035fa...` 为基线。当前分支文档 HEAD 后续有文档提交，不改变上述 runtime 基线。

### 4.10.1 分支谱系与审查入口

这组旧分支不是多个独立吸收单元，而是连续演进链：

`test/primary-snapshot-base` (`84bb5b17...`)
→ `fix/primary-snapshot-dispatch` (`a6bf44e9...`)
→ `test/network-refresh-idempotency` (`ff597162...`)
→ `test/lan-multipath-acceptance-b` (`631d9bdd...`)
→ `test/lan-multipath-runtime-c` (`63e4babc...`)
→ `test/lan-multipath-unified-repair` (`81404edc...`)
→ `test/stage0-cross-platform-faults` (`4331df01...`).

- primary-snapshot-base → primary-snapshot-dispatch：324 commits ahead / 0 behind。
- primary-snapshot-dispatch → network-refresh-idempotency：71 ahead / 0 behind。
- network-refresh-idempotency → multipath-acceptance-B：214 ahead / 0 behind。
- multipath-acceptance-B → multipath-runtime-C：8 ahead / 0 behind。
- multipath-runtime-C → multipath-unified-repair：219 ahead / 0 behind。
- AP-path-admission-D HEAD `fade9842...` 是 Unified Repair 的祖先；Unified Repair 相对其前进 212 commits。
- Cross-Platform 相对 Unified Repair：369 ahead / 0 behind，merge-base 正是 Unified Repair HEAD。
- 该组分支相对当前 integration 的共同祖先为 `3f48995e857212dd42b94063f9e2e398511f8161`；均为分叉候选，不得整分支合并。
- 因 Cross-Platform 已包含 Unified Repair 及之前增量，旧分支只保留历史引入点和独有证据；不再分别排批。

### 4.10.2 当前 integration 与 Cross-Platform 的关键 Blob 对照

| 文件/功能 | 当前 integration | Cross-Platform | 结论 |
|---|---|---|---|
| `TrackingService.java` | `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9` | `8aeaad3e948101b33b96a433397d3ed4d30f9d61` | 大文件语义差异；只提取窄职责和测试 |
| `LanTransferPathSet.java` | `a4791169baf96292f8339a714f9e7cc9ef9d79c5` | `c947c3b05c82cc16bacdcc696aea1b7f0e256f86` | 候选增加 Primary Wi-Fi/Route 元数据及冲突候选隔离 |
| `LanTransferPathSetTest.java` | `cf1b693a2da53ec95db0f1c71e2346eca5cf6d1f` | `960711aa6e254a33d2d04ee8934c9af9f800d01f` | 当前约 10 项；候选 35 项 |
| `LanChatListenerPathPlan.java` | `f7c11bd85cc537f153b96ada26b504aceee6c018` | `0da63fc52939267cf20943be4c23c064193314f9` | 候选增加 instanceToken、snapshot stale、primary mismatch |
| `LanChatListenerInstance.java` | `8d436b7374d837db9a24548b831839229184c00e` | `c53aa7d9d2f80a34be2ca18dd76f547ba5177441` | 候选增加实例级 ingressReady、STARTING grace、stop 后禁止迟到 READY |
| `LanChatListenerPathAdmissionPolicy.java` | absent | `89ddeeb9d6a1517a31bde4d4ba727528f3efa3f7` | 当前主线缺失；候选有 6 项测试 |
| `LanHotspotState.java` | absent | `90920f1d50c365dc8cafec07770d6858484a9433` | 候选解析 Soft AP 状态并过滤中间状态 |
| `LanPeerHelloDeduplicator.java` | absent | `52eb2de66707bc8cbc6b8554a0ebcc988b95223d` | 候选 5s/256-entry Peer×Path×Nonce 去重，TrackingService 实际调用 |
| `LanPeerRecoveryProbePlan.java` | absent | `f7594232eedb257559c2ffa99305f111329542a1` | 候选有限 0/2/5s 恢复探测，TrackingService 主/次路径均有调用 |
| `LanChatBroadcastIngressPortPolicy.java` | absent | `f825cf6254d3e4e94802a6da98eac226f6fbcfcb` | 候选分配 8887/8889/8890，最多 3 条 wildcard ingress |
| `LanChatBroadcastIngressPolicy.java` | `218432c6218c652ddb3ac22215b8185e935c81d3` | `aafbd1af89a028bccd213bbee159e13fc0e68e51` | 候选强化 source/subnet 校验，但移除 activeTetherInterfaces 准入条件，需审查范围扩大 |
| `LanSocketBinding.java` | `ed2d70b7ce56aa78b90fa58e1adb7ec7f8fa0a70` | `3777f6bc0aa706617ed974cf1071c8ed288a2a90` | 当前 AP wildcard ingress 使用 8888；候选使用独立 alternate HELLO port |
| `LanChatListenerRetryBackoff.java` | `64316f821b7d727cd65f89d61309c3d487d0f3fc` | `dd91875781871b949a95e886ab7c7f2c735727e7` | 候选新增 5 次连续失败上限、NO_RETRY、Path Change reset |
| `LanNetworkEventFilter.java` | `f132f0df2dea768a0aa42f71d107a78d5dd9319a` | `f132f0df2dea768a0aa42f71d107a78d5dd9319a` | 完全相同，已在主线 |
| `NetworkSnapshotProvider.java` | `cab86e13894346c4b101a06e2a18f7e0fe75b094` | `f400285175d0f5e64768e6bd289929f9aeec8122` | 当前版本更完整；保留当前版本，不吸收候选旧实现 |
| `LanPeerRouteAdmissionPolicy.java` | absent | `0ed15b6c78c82648904bce92b6350cda979b8f57` | 候选封装两项真实语义；当前 TrackingService 仍采用更严格的 inline marker-CAS 门禁 |

### 4.10.3 当前主线缺口与候选语义

1. **Primary Listener Admission**：当前 `startRescueListener()` 未调用完整 Path Plan admission policy；候选要求 Path Plan 已完整发布，现代 Android 必须有有效 planned primary；API 21–22 仅允许独立验证过的 legacy Wi-Fi fallback。当前可能在 mobile-only/Path Plan 尚未完成时走 pathless fallback/wildcard UDP 8888。处置：`CURRENT_GAP_CONFIRMED / HIGH`。
2. **Primary Route 选择**：候选从一次完整 Network snapshot 中读取真实 active Network；若 active 属于 Wi-Fi Path，则选它；只有一个 Wi-Fi Path 时选唯一项；mobile default 且有多个 Wi-Fi Path 时不伪造 default primary，而保留完整 LAN Path Set。当前主线未把 active Wi-Fi Network/route fingerprint 传入 Path Set/Plan。处置：`SELECTIVE_CANDIDATE / MEDIUM`。
3. **PathSet 冲突隔离**：当前多于一个未表示 AP candidate 时整体抛错，可能连有效 STA Path 一起丢失；候选允许多个互不重叠 candidate，只拒绝与已表示 Path 冲突或相互重叠的候选集合，保留所有独立 STA/AP Path。处置：`CURRENT_GAP_CONFIRMED / MEDIUM`。
4. **Primary Listener Rebind**：候选 `primaryListenerSnapshotIsStale()` 在 PathGeneration 保留但 LinkProperties 快照变化时撤销具体 Listener Lease；`primaryListenerPathDiffersFromPlan()` 在旧 Path 仍 active 但不再是 Preferred Primary 时迁移 Primary 角色。当前主线缺这两项判定。处置：`CURRENT_GAP_CONFIRMED / MEDIUM`。
5. **Soft AP 过渡状态**：Cross-Platform 最终版本 `LanHotspotState.shouldReconcilePathSnapshot()` 只允许 ENABLED/DISABLED/FAILED 发布快照；ENABLING/DISABLING/UNKNOWN 不触发 Soft AP 快照刷新；TETHER_STATE_CHANGED 仍独立触发刷新。候选有 5 项状态测试。处置：`SELECTIVE_CANDIDATE / MEDIUM`。
6. **HELLO 去重**：Cross-Platform TrackingService 在验证 exact ingress Context current 后，才以 Peer×Path×Nonce 做 5s/256-entry 有界去重；旧 Listener 不可抢占新 Listener 的 nonce。候选有 5 项测试。处置：`TEST_AND_RUNTIME_CANDIDATE`。
7. **Listener READY 与启动宽限**：候选 Instance 在 Socket/Lease/Owner 有效后才 markIngressReady；STARTING 15s grace 由 TrackingService 使用；stop 后 isIngressReady=false 且拒绝迟到 READY。当前 Instance 无这些状态。处置：`SELECTIVE_CANDIDATE / MEDIUM`。
8. **Listener Retry Budget**：候选 primary/secondary 最多 5 次连续失败，5s/15s/45s/135s/300s 有界退避；成功 READY 或 Path Change 重置。预算耗尽后等待新 Path Event 或 user refresh，不做无限重试。风险：若同一路径的瞬态 bind/receive 故障恢复却没有 Network/Path Event，可能长期不自愈。不能机械吸收“5 次永久停止”；需要确认所有可恢复事件都会 reset，或设计低频、有界且事件驱动的重新准入。处置：`PERFORMANCE_RELIABILITY_REVIEW_REQUIRED`。
9. **AP wildcard ingress 端口隔离**：当前 integration 的 secondary BROADCAST_INGRESS 仍用 UDP/8888，与 UNICAST 端口共用；候选按完整 Path Plan 给最多 3 个 unrepresented candidates 分配 8887/8889/8890，协议 HELLO 发送端已向 8888/8887/8889/8890 广播；8888 保留给单播 chat/ACK。候选优先保留 Primary AP 的 ingress，其他按稳定 fingerprint 排序。处置：`SELECTIVE_CANDIDATE / MEDIUM`，需 Windows/Android 端口冲突和多 AP 设备验证。
10. **AP ingress 准入范围扩大**：当前主线 `LanChatBroadcastIngressPolicy` 还要求 interface 出现在 `LanHotspotInterfaceRegistry` 的 active tether 集合；Cross-Platform 候选移除了 activeTetherInterfaces 参数，只要求候选是合法 unrepresented local interface、broadcast/subnet 完整、与其他 Path 不重叠，并限制帧为 peer.hello、来源在精确 subnet。它因此从“已确认 tether AP”扩大为“所有合格 unrepresented local LAN candidate”。此改变不能仅当成重构；需评估 Ethernet/Wi-Fi Direct/虚拟接口是否应获得 wildcard HELLO ingress。处置：`CONDITIONAL_SECURITY_AND_DEVICE_CLASSIFICATION_REVIEW`。
11. **U17 point-to-point**：Cross-Platform `LanNetworkPath.enumerateLocalInterfaceCandidates()` 仍只检查 isUp/isLoopback 和 IPv4 site-local/prefix/broadcast，没有 `NetworkInterface.isPointToPoint()` 或 virtual 分类。不能直接过滤所有 point-to-point（可能误伤 Wi-Fi Direct）；需 OEM/接口类型验证。U17 保持 open。
12. **Secondary Path HELLO**：Cross-Platform 新增按消息 discovery window 调度所有当前 secondary Path 的 HELLO；task key 使用 Path fingerprint + PathPlan instanceToken，Runnable 执行时要求 exact captured Plan 仍 current。当前主线没有同等 `pendingSecondaryDiscoveryPaths`/Plan instance token；相同诊断 fingerprint 的新 Plan 可能被旧 pending task 抑制。处置：`SELECTIVE_CANDIDATE / MEDIUM`，需验证调度只在真实 discovery window 触发，不形成 idle polling/额外 discovery storm。
13. **Peer×Path admission 与 SQLite 兼容行**：当前主线在 `markPeerRouteRegistryAdmitted()` CAS 失败时直接 return；候选允许已成功写入 Path Registry 且 ingress Context/current binding 仍有效的 Peer×Path route 保留，CAS 只决定是否提升 Peer-wide compatibility cache/marker。这样另一条 Path 并发覆盖 SQLite 单行时不会丢弃已认证的独立 Path Route。处置：`CURRENT_SEMANTIC_GAP / MEDIUM`；吸收时必须保留 PathVersion/Lease/Owner/current binding 检查。
14. **Service 销毁状态发布**：当前 onDestroy 先关闭 Registration Gate，调用 super/logging 后才在 Dispatch Gate 回调中设置 serviceDestroyed；候选先关闭 Registration Gate，再在 rescueLock 下设置 serviceDestroyed、发布 Listener DESTROYED、取消 Listener Retry、清空 PathPlan ready，再执行 super/资源撤销。处置：`SELECTIVE_LIFECYCLE_CANDIDATE / MEDIUM`。
15. **Network Snapshot Provider**：候选旧版没有当前主线的 NetworkReader 注入 seam、完整捕获控制和 API21/22 兼容覆盖；不吸收候选文件。NetworkEventFilter 两边 SHA 完全一致，不重复吸收。
16. **Peer Route Admission Policy helper**：候选小类本身不是独立功能目标；需要吸收的是“Registry Route current 与 ingress current 决定 waiter release；SQLite marker 只决定 compatibility cache promotion”的语义及测试。

### 4.10.4 测试资产与证据边界

Cross-Platform 候选测试包括：
- `LanTransferPathSetTest`：35 项，覆盖多个 disjoint candidate、冲突候选隔离、保留 STA、Primary Wi-Fi/Route 选择。
- `LanChatListenerPathAdmissionPolicyTest`：6 项。
- `LanChatListenerInstanceTest`：包含 STARTING grace、READY、stop 后禁止迟到 READY。
- `LanChatListenerRetryBackoffTest`：5 项，覆盖有限预算和 Path Change reset。
- `LanHotspotStateTest`：5 项。
- `LanPeerHelloDeduplicatorTest`：5 项。
- `LanPeerRecoveryProbePlanTest`：8 项。
- `LanChatBroadcastIngressPortPolicyTest`：覆盖端口唯一、顺序稳定、Primary 优先和 3 条上限。
- `LanPrimaryListenerLifecycleIntegrationTest`：5 项，使用真实 PathLifecycle/ResourceOwner/ListenerRuntime/DispatchContext/DispatchGate 和 loopback UDP；它不是完整 TrackingService Android callback 测试，仍需与 Service callback/reconcile tests 组合。
- `TrackingServiceCrossCallbackReconciliationTest`、`TrackingServicePathGenerationRaceTest`、`TrackingServiceSecondaryDiscoverySchedulingTest` 等补足 Service 协调器边界。

CI：
- Cross-Platform 源码等效 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe` 有 10 successful checks、1 skipped（Android build）。
- 最终文档 HEAD `4331df...` 是其后 8 个文档提交；这些提交不改代码/测试/workflow，故该 CI 对最终源码树等效，但最终文档 HEAD 自身没有 Check Runs。
- Unified Repair HEAD `81404edc...` Run `49445911010` 10/10 成功；它是历史前驱，不代替 Cross-Platform 当前候选证据。
- 所有候选 CI 都不是当前 integration/生产验证；当前 integration 需在获准吸收后按最终合并批次重新运行。

### 4.10.5 本批处置

- 将 `primary-snapshot-base`、`primary-snapshot-dispatch`、`network-refresh-idempotency`、`lan-multipath-acceptance-B`、`lan-multipath-runtime-C`、`lan-ap-path-admission-D`、`lan-multipath-unified-repair` 标记为 `HISTORICAL_PREDECESSOR / REVIEW_VIA_CROSS_PLATFORM`。
- Cross-Platform 是这一组的唯一最终候选审查入口，不整分支合并。
- 候选优先功能批次：`PATH_PLAN_AND_LISTENER_RECONCILIATION`、`AP_BROADCAST_INGRESS_PORT_ISOLATION`、`PEER_PATH_ADMISSION_CAS_SEMANTICS`、`LISTENER_READY_RETRY_AND_DESTROY_FENCE`、`SECONDARY_PATH_DISCOVERY_SCHEDULING`。
- 不吸收：候选旧版 `NetworkSnapshotProvider`；与当前相同的 `LanNetworkEventFilter`；未接入的 `DirectedChallengeAdmissionRegistry`。
- 暂缓/需裁决：activeTether 准入范围扩大、point-to-point/virtual interface 分类、5 次失败硬停止的自愈策略、最多 3 条 AP wildcard ingress 的容量边界。
- 本批仅源码/测试/CI 静态复核；未修改 runtime、未运行候选测试、未合并分支。

## 8. 更正记录追加

- **C-007 / Multipath 谱系更正**：Unified Repair HEAD `81404edc...` 是 Cross-Platform HEAD `4331df...` 的祖先，Cross-Platform 前进 369 commits；本组以 Cross-Platform 为最终审查入口。
- **C-008 / Soft AP 状态过滤更正**：Unified Repair 前驱版本只记录 Soft AP 状态后仍无条件 reconcile；只有 Cross-Platform 最终版本增加 `shouldReconcilePathSnapshot()` 并抑制 ENABLING/DISABLING/UNKNOWN。不得把前驱版本误记为已过滤。
- **C-009 / Listener RetryBackoff 更正**：Unified Repair 前驱中的 RetryBackoff 与当前主线相同；Cross-Platform 后续版本才增加 5 次失败预算/NO_RETRY/Path Change reset。当前主线无此硬上限。
- **C-010 / Network 组件去重**：Cross-Platform 的 `LanNetworkEventFilter` 与当前 integration Blob SHA 完全相同；当前 `NetworkSnapshotProvider` 比候选版本更完整，不应吸收候选旧文件。
- **C-011 / AP ingress scope 更正**：Cross-Platform 移除了当前主线 activeTetherInterfaces 准入条件，扩大 wildcard ingress 到所有合格 unrepresented local candidates；必须作为独立准入策略变更审查，不能仅视为端口重构。
- **C-012 / Peer×Path CAS 更正**：当前主线 CAS 失败会丢弃当前仍有效的 Registry Route；候选允许 Path Route 独立于 SQLite compatibility marker，列为新发现的当前语义缺口。

## 9. 下一步恢复队列更新

### 已完成并锁定，不重复审查
- 44 branches 第一轮谱系/差异规模盘点。
- INIT-04 → Recovery → Three-Service → Cross-Platform 继承链。
- PR #17 A/B/C/D 功能语义比较和分叉关系更正。
- Cross-Platform Path/Listener 候选第一轮比较。
- Stage-0 Python 当前源码端口/Stop Event/Worker 对照。
- Audit U01-U38 第一轮映射及 U02/U03/U04/U06/U07/U08/U10/U12/U27/U28 关键当前源码复核。
- PR #21 / PR #16 Rescue2 测试资产去重。
- Build Identity、Diagnostic Bundle、Fragment Build Observability 候选第一轮审查。
- ACK Receipt/ServiceRegistrationGate/旧 lifecycle 分支重复成果去重。
- primary-snapshot-base → primary-snapshot-dispatch → network-refresh-idempotency → multipath B/C/D → unified repair → Cross-Platform 分支组的谱系与主要功能差异审查。

### 下一批继续
1. 已确认 B12 是独立的 Startup Service Instance Ownership 测试组；剩余工作是将 B01-B12 候选 LifecycleTest 与当前分散测试类逐项去重，不能把候选 82 个方法直接算作 68 个主线缺失。
2. 复核 `test/lan-p2p-log3776-recovery-20261215` 的 517-fragment、Outbox fairness、Path A→B、真实 UDP ACK 等测试资产；以 Cross-Platform 最终版本为入口，区分历史窗口算术测试与后续 selective-hole retry dispatcher。
3. 复核 startup-ready 候选：保留 service-instance startup ownership/foreground+observer READY gate/启动失败一次重试/selfHeal defer-and-replay 语义；排除 10 分钟 `Thread.sleep` Watchdog，避免引入周期空闲唤醒；将逻辑评估为可抽取 coordinator，不把复杂度堆回 TrackingService。
4. 单独处置 Dialer 8866 recovery-mode / MainActivity Device Admin 回归 UX；5678 Elder Mode 与 4321 Self Check 当前已存在，不重复吸收。
5. 复核 Android Fragment ACK/Retry 与 Path A→B fallback 组合边界；不重审已确认的 ACK Receipt 核心类。
6. 将 PR #19 173 文件清单以当前 69a 源码基线重算，修正 D1/D2/D3/P5/P6/P7/P8/D4 状态；不要仅更新日期。
7. 补齐 44 分支逐项 BRANCH_DISPOSITION 表。
8. 完成后先提交台账供用户复核/批准，再统一组织吸收；不在审计中途零散移植。


---

## 4.11 B01-B12 / Dialer / Startup Ready / Network Snapshot 分支组复核（2026-12-25）

### 4.11.1 分支谱系

该组同样是一条连续演进链，以 Cross-Platform 为最终候选入口：

`test/init-b01-b12-fault-injection-20261212` (`d805cc57508b4d216bb98d0e6fc0d38cf638ecd3`)
→ `fix/dialer-recovery-selfcheck-20261212` (`8d0cc92f41dedbae019b04809571218b535dc84c`)
→ `test/startup-ready-instance-isolation-20261212` (`6ee49c9a822b08027cff8c5cfe0e3c96a08ed456`)
→ `test/trackingservice-network-snapshot-extraction-20261212` (`522961efe2b96b35705867580c7d5a2a52cbbe13`)
→ `test/lan-p2p-log3776-recovery-20261215` (`08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131`)
→ Cross-Platform `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`.

精确 compare：
- init B01-B12 → Dialer：40 commits；
- Dialer → Startup Ready：29 commits；
- Startup Ready → Network Snapshot Extraction：248 commits；
- Network Snapshot Extraction → Log3776：482 commits；
- Log3776 → Cross-Platform：117 commits。
- 以上均为前者祖先、后者后继；相对当前 integration 的共同祖先仍是 `3f48995e...`。
- `fix/lan-p2p-vpn-path-filter` HEAD `e37b2d7...` 已是当前 integration 祖先，标记 `ALREADY_INTEGRATED / NO_ACTION`。
- 旧分支不分别整分支审查；以 Cross-Platform 最终源码/测试树为审查入口，追溯前序文档只为理解语义和测试来源。

### 4.11.2 Snapshot-only 更新后的发送授权（高优先级当前缺口）

当前 integration Blob：
- `LanPathLifecycle.java` `d82042b0fb04b5cbba9c0160697eee7a797c158f`：Snapshot 只存 Path list、PathVersion map、全局 fingerprint/revision；没有按 Path Identity 保存动态 Snapshot Fingerprint，也没有 `isCurrentSnapshot()`。
- `LanPathResourceOwner.java` `1de8c516333bacc862bfecd34d0707bf6b075936`：`isActive()` 只校验 Owner active + PathGeneration current。
- `LanChatDispatchContext.java` `4ab22200e67a15a889d9e231933b9afc363998a3`：`isCurrent()` 校验 Listener Lease/Owner/PathVersion/ServiceEpoch/runtime current，不校验当前 Path Snapshot；Gate 内 action 只再次检查 runtime Lease。
- `LanDispatchGate.java` `722da18bbde1d4fdd003c94a5c1280a89e8eaef0`：当前与 Cross-Platform 完全相同；继续使用既有 Service Read + Path Read/Write Gate，不需另造锁。

Cross-Platform：
- `LanPathLifecycle.java` `4aaecbc6948e56a11ed1954addeb3e48f97971f5`：Snapshot 增加 `Map<LanPathIdentity,String> pathSnapshotFingerprints`，发布完整 Path Plan 时原子生成；新增 `isCurrentSnapshot(version,fingerprint)`。
- `LanPathResourceOwner.java` `5ab293933aad8bab9ec5933c6ad260bbb0c5b5e9`：新增 `matchesCurrentSnapshot()`。
- `LanChatDispatchContext.java` `817381be7232517b1ae14ea9023435533e969898`：`isCurrent()` 加入精确 Snapshot 校验；`dispatch()` 在 Gate 前及 Gate 内 action 执行前再次检查 `isCurrent()`。Path Plan 发布通过现有 Path Write Gate 与真实 UDP send 排序，避免 Snapshot 已更新后旧 Context 越过 Gate 发送旧 Endpoint。
- Path A Snapshot 更新不影响 Path B；Path Generation 不因 Snapshot-only 变化而递增。

当前风险：Snapshot-only 更新已发布、旧 Listener 物理撤销尚未完成时，旧 Listener Lease/Owner 仍可能在相同 PathGeneration 下被判为 current，发送旧 Endpoint。处置：`SNAPSHOT_ONLY_DISPATCH_CONTEXT_INVALIDATION / HIGH-PRIORITY SELECTIVE CANDIDATE`。当前 HEAD 必须补真实 Gate/UDP 回归，不允许只测 boolean。

候选新增测试：
- `LanChatDispatchContextTest.retiringAndRebuildingPathADoesNotInvalidatePathBContext`
- `LanChatDispatchContextTest.snapshotOnlyChangeInvalidatesOldDispatchContextImmediately`
- `LanChatDispatchContextTest.peerRouteGuardRejectsDatagramInsidePathDispatchGate`
- `LanPathLifecycleTest.wiredApRoamWithSameIpv4TupleReplacesNetworkBoundPathIdentity`
- `LanPrimaryListenerLifecycleIntegrationTest` 5 项真实 PathLifecycle/Owner/ListenerRuntime/DispatchContext/DispatchGate + loopback UDP 场景。
当前 integration 的 DispatchContextTest 没有上述 3 项；PathLifecycleTest 没有 wired AP roam same IPv4 tuple 专项用例。

### 4.11.3 Startup Ready / Instance Ownership

当前 integration `TrackingService.java` SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9` 没有候选的 `startupReady`、`startupStateLock`、`startupInstanceId`、启动 stage/outcome/failure 状态机。当前有 selfHeal，但未把完整初始化 Worker 的 READY/失败重试/实例归属形成独立状态机。

Cross-Platform `TrackingService.java` SHA `8aeaad3e948101b33b96a433397d3ed4d30f9d61` 新增：
- 每个 Service Instance 的 startup state owner，防止旧实例迟到写入新实例 READY。
- 只在 stage 变化时持久化 stage/outcome/failure/time；不周期写盘。
- Startup worker 完成 foreground promotion 检查、Network Observer 注册检查后才发布 core `startupReady`。
- Core service READY 与 LAN Listener READY 是两个独立能力；移动网络/暂时没有 LAN Path 不应让核心 Service 永远无法 READY。
- Startup Worker 未完成时的 selfHeal 请求合并为一个 pending 标志；Worker 结束后只重放一次 health pass。
- 只有 FAILED/INTERRUPTED/ABORTED 且 worker 已退出时才尝试一次启动恢复；避免重复启动并发初始化。
- onDestroy 先关闭 Registration Gate，再发布 serviceDestroyed/Listener DESTROYED、取消 retry、清空 startupReady，之后才执行 super/物理资源清理。

测试资产：候选 `TrackingServiceLifecycleTest` 82 个测试方法；当前同名文件 14 个方法，但很多候选测试已经分散到当前其他专用测试类，不能把 68 个方法差直接计为缺失。必须按语义跨文件去重。值得优先保留的候选主题：
- startupReady 归属精确 Service Instance、destroy 清除；
- foreground promotion 和两类 Network Observer 均为 READY 前置；
- core READY 与 LAN Listener READY 分离；
- 旧 Service 不可发布新 READY/启动 Worker；
- startup stage failure 可持久化并按 terminal state 重试；
- Worker 运行中 selfHeal 合并、完成后仅一次重放；
- 已出队 Primary retry 在 destroy 后不能执行或恢复身份；
- primary retry 不排队等待一个已经运行的 Listener；
- Service destroy 取消 pending retry；
- Job/Alarm retry budget 有界并按 Job ID 隔离。

**不吸收的周期 Watchdog：** 同一候选 `startWatchdog()` 创建线程后执行 `while (!serviceDestroyed) Thread.sleep(10 * 60 * 1000)`，每 10 分钟醒来检查上报时间，必要时强制 sendReport。这是周期空闲唤醒，与项目 near-zero-idle/event-driven 原则冲突；当前 integration 没有该 watchdogThread。Startup Ready 的实例归属/状态机可继续评估，但必须剔除该周期 Watchdog，优先复用已有 Alarm/Job/真实事件触发。
- 候选 startup worker 是一次性后台初始化；stage 写入按变化发生，不是轮询。
- `startupRecoveryDecisionMatrixCoversB01ThroughB11` 明确覆盖 B01–B11；B12 另由 `startupStateOwnershipRejectsLateOlderInstanceWrites`、`staleServiceCannotPublishReadyOrStartAnotherWorker`、`startupStateOwnerMustBeExactNonEmptyInstanceId` 三项测试覆盖。

处置：`STARTUP_READY_INSTANCE_ISOLATION / SELECTIVE_CANDIDATE`；先提取小型 StartupReadinessCoordinator/StateOwner，不把更多状态机堆回 TrackingService；不吸收 10 分钟 Watchdog。

### 4.11.4 Dialer Recovery UX（独立可选项）

当前 integration `DialerReceiver.java` SHA `b2f7ead7498f6d28bd551b7848fde30e6a678576` 已有：
- 5678：切换 Elder Mode；
- 4321：Self Check 通知；
- 8866：直接打开 MainActivity。

Cross-Platform `DialerReceiver.java` SHA `887e7dde0e5c16f5b56c1059b4afc37ff3058a19` 将 8866 改为带 `EXTRA_RECOVERY_MODE=true` 的恢复入口；`MainActivity.java` SHA `a11ecb076fdd07f06d518fbf736cd8a76164a26e` 增加 Device Admin 返回结果处理与 recovery flow，避免隐藏图标/Device Admin 恢复时 Activity 卡在空白或等待状态。
处置：`DIALER_RECOVERY_ENTRY / OPTIONAL_UX_CANDIDATE`，与 P2P runtime、Startup Ready 状态机分开审批。5678/4321 当前已有，不重复吸收。

### 4.11.5 Snapshot Builder / Multi-Network 测试资产

Cross-Platform 新增 `LanNetworkSnapshotBuilderTest`（12 项，当前 integration 无同名文件），覆盖：
- 单次枚举每个相关 Network 对象只读取一次，保留 STA+AP；
- 多 STA 时 active Wi-Fi 优先；active Network 为 cellular 时唯一 Wi-Fi fallback；
- Mobile default/VPN overlay 下保留底层 Wi-Fi 和独立 AP；
- 多个非 Default Wi-Fi 保留完整 Path inventory，不伪造 Primary；
- 不完整 Wi-Fi LinkProperties/Caps/Cellular/VPN snapshot fail closed；
- Wi-Fi 无可用 LAN IPv4 不发布无效 Path，也不阻塞独立 AP；
- 同 IPv4 interface candidate 连接 Wi-Fi callback handoff；
- 无 Android Network 时，完整空 Path Set 与单个 unrepresented AP 的区别。

当前 integration 已有：
- `NetworkSnapshotProviderTest` SHA `8106050430935669d9a3d6b050e071ee544ada3e`：6 项；
- `LanTransferPathSetTest` SHA `cf1b693a2da53ec95db0f1c71e2346eca5cf6d1f`：约 11 项；
- `TrackingServiceNetworkSnapshotIntegrationTest` SHA `2814057fc4ae9f6fcd5ceee6fcf511d38a5e3817`：4 项。
候选 12 项有重叠，但对完整 PathSet 构建/primary selection 的覆盖仍有独立价值。优先适配为 test-only 或把纯 PathSet builder 抽出为窄接口，不吸收候选旧版 `NetworkSnapshotProvider`（当前版本更完整）。

Cross-Platform 还新增 `LanMultiNetworkLifecycleStressTest`（当前 integration 无同名文件，3 项）：
- STA/AP/VPN overlap + late loss + stable burst 时 Path/Resource 数量有界；
- 独立 candidate 维持独立 Generation/Route；
- Path snapshot reorder 不增加 revision、不重建资源。
列为 `MULTI_NETWORK_LIFECYCLE_STRESS_TESTS / TEST_ONLY_CANDIDATE`。

### 4.11.6 其他测试差异与去重

- `LanChatListenerRuntime.java` 当前与 Cross-Platform Blob SHA 完全相同；候选 `LanChatListenerRuntimeTest` 仅新增一项“retiring BROADCAST_INGRESS role preserves same-path UNICAST peer route”，列 test-only。
- `LanChatAckIngressReceiptTest` 当前与候选测试方法集合相同；不重复吸收。
- `TrackingServiceNetworkCallbackRegistrationRollbackTest` 候选比当前多 `processOwnerAutomaticallyRetriesUnregisterOnMainLooper` 一项；列 test-only candidate。
- `TrackingServiceNetworkCallbackLifecycleTest` 候选多 `callbacksFromDestroyedServiceCannotAffectReplacementService` 一项；当前可能由其他 Service epoch/race tests 部分覆盖，先按测试语义确认。
- `LanPathLifecycleTest` 候选多 `wiredApRoamWithSameIpv4TupleReplacesNetworkBoundPathIdentity`。
- `LanChatDispatchContextTest` 候选多 3 项 Path A/B、Snapshot-only invalidation、Path route guard 测试。
- `DirectedChallengeAdmissionRegistry` 虽有类和单测，但 Cross-Platform TrackingService 未找到实际调用点，继续标记 `UNUSED_CANDIDATE / DO_NOT_ABSORB_AS_RUNTIME`。
- `LanDispatchGate.java` 当前与候选 Blob SHA 完全相同；不重吸收。
- `ServiceRegistrationGate.java` 当前与候选 Blob SHA 完全相同；不重吸收。

### 4.11.7 Log3776 长消息/Outbox 测试资产

`test/lan-p2p-log3776-recovery` 文档明确的测试资产：
- 517-fragment receive：所有片到齐后只提交一次 Inbox、只发一次最终 ACK；completion probe 恢复丢失 final ACK，不重建 Inbox。
- 517-fragment ACK bitmap：内部洞、乱序 ACK、重复 ACK 幂等，SQLite reopen 后 bitmap 保持。
- 真实 TrackingService Outbox/UDP/ACK 集成、固定收件人保留、Path A 部分失败后 Path B 只补未确认窗口。
- Network callback 10,000 次相同 Capabilities/LinkProperties burst 的稳定状态测试：仅第一次有效快照触发 PathSet refresh。
- 历史 `LanChatFragmentWindowPolicy` 的早期版本只做窗口算术，不能把它当成已解决 interior-hole retransmission；Cross-Platform 后续 `LanChatFragmentWindowPolicy` + `LanChatFragmentRetryDispatcher` 才是 selective-hole 发送候选。必须按精确 Blob/调用链区分历史版本。
- Log3776 文档中的 CI Run #3979 对应 SHA `0b37653c4e9f2b10c36e34048754d229f513d72f`，10/10 jobs success；该分支仍是候选，不是生产或当前 integration 通过证据。

### 4.11.8 本批处置

- B01-B12 → Dialer → Startup Ready → Snapshot Extraction → Log3776 → Cross-Platform：`HISTORICAL_PREDECESSOR / REVIEW_VIA_CROSS_PLATFORM`。
- `fix/lan-p2p-vpn-path-filter`：`ALREADY_INTEGRATED / NO_ACTION`。
- `SNAPSHOT_ONLY_DISPATCH_CONTEXT_INVALIDATION)：优先功能候选。
- `STARTUP_READY_INSTANCE_ISOLATION)：选择性设计/测试候选，剔除周期 Watchdog。
- `LanNetworkSnapshotBuilderTest`、`LanMultiNetworkLifecycleStressTest`、上述额外 Lifecycle/DispatchContext/Listener/NetworkCallback 测试：按当前测试分布去重后 test-only 选择性吸收。
- Dialer 8866 recovery mode：可选 UX，单独审批。
- 不吸收 `DirectedChallengeAdmissionRegistry` runtime（无调用点）；不吸收候选旧 `NetworkSnapshotProvider`；不吸收 10 分钟 Watchdog。
- 本批仍为只读源码/测试/文档审计，没有运行候选测试、没有 runtime 修改、没有 PR 合并。

## 8. 更正记录追加

- **C-013 / Snapshot-only send authorization**：当前 integration `LanPathLifecycle` 没有 per-path Snapshot Fingerprint map，`LanChatDispatchContext` 未在 Gate 内验证动态 Snapshot；Cross-Platform 增加 `isCurrentSnapshot` + ResourceOwner/Context 两阶段校验，列高优先级当前缺口。
- **C-014 / Startup Ready 与 Watchdog 区分**：Cross-Platform 的 Startup Ready Instance Ownership 是一次性状态机；同一候选的 `startWatchdog()` 另有 10 分钟 Thread.sleep 循环，不能因 startup state 有价值就连同 Watchdog 吸收。
- **C-015 / B01-B12 覆盖范围**：矩阵方法名只覆盖 B01–B11；B12 由三项独立的 Service Instance Ownership/late-write tests 覆盖，不应只搜索矩阵方法名。
- **C-016 / Candidate test count**：Cross-Platform `TrackingServiceLifecycleTest` 82 个方法、当前同名文件 14 个方法；大量测试已分散到当前其他专用类，不能把差值直接算成缺失。
- **C-017 / Dialer state**：当前 5678 Elder Mode、4321 Self Check 已存在；候选独有的是 8866 Recovery Mode 与 MainActivity Device Admin 返回流程。
- **C-018 / Network Snapshot test split**：当前已有 NetworkSnapshotProvider 6 项、PathSet 约 11 项、TrackingService Snapshot Integration 4 项；候选 12 项 Builder test 是额外组合覆盖，不是当前完全没有 Network Snapshot 测试。


### 4.11.9 TrackingServiceLifecycleTest 跨文件去重结果（第一轮）

候选 Cross-Platform `TrackingServiceLifecycleTest` 有 82 个测试方法，当前 integration 同名文件只有 14 个；但当前测试不是集中在一个文件，不能按文件内方法数差直接判定缺失。已核实当前 integration 的专用测试覆盖：

- `TrackingServicePrimaryListenerUdpLoopIntegrationTest`（SHA `220390f1c384a032846032ed2b606496e86f77cd`）：真实 Primary Listener 接收 ACK；空闲 Listener 阻塞等待且没有轮询，Socket close 唤醒重启。
- `TrackingServiceLanFallbackIntegrationTest`（SHA `cd8c8a2000c4a51bdcdccd6c19dcb2b08c3f2a6a`）：固定目标 Path A→B fallback、长消息 Fragment Window fallback、部分发送后相同 Datagram bytes 走 Path B、Outbox 窗口推进/完成探测/最终 ACK、单一 deadline WakeTimer、Service destroy 关闭 timer。
- `TrackingServiceAuthenticatedAckUdpIntegrationTest`（SHA `aaa218f134cca250dd5073fbc641dbdf1930f2da`）：真实 UDP ACK、错误 Peer/Source Endpoint 拒绝、Lease revoke 后 ACK 处理、Fragment ACK durable mutation 与 continuation 授权边界。
- `TrackingServiceTwoInstanceUdpSessionIntegrationTest`（SHA `9eea744ac3bdfdf34280863584b98d2e82084b37`）：两个独立 Service 双向 durable UDP/ACK 和长 Fragment Outbox/Inbox。
- 当前 `TrackingServiceLifecycleTest`（SHA `c957452422e7cdd16f0a89399b06e6281a207e46`）：Destroy/Worker/Registration 关闭、服务实例身份、注册入口拒绝、live Listener 不创建周期 no-op retry 等。

因此，候选 LifecycleTest 中关于真实 ACK、固定目标、长消息、Path A→B、Outbox deadline 和大部分 teardown 的方法有明显跨文件覆盖；不重复吸收整套候选测试文件。

仍需单独核对/保留的差异：
- startupReady/Startup State Owner/foreground promotion/observer pair/selfHeal defer-and-replay（当前没有等价 startupReady state machine）；
- `LanChatDispatchContextTest` 的 3 项 Snapshot-only/Path A-B/route guard 测试；
- `LanPathLifecycleTest.wiredApRoamWithSameIpv4TupleReplacesNetworkBoundPathIdentity`；
- `LanChatListenerRuntimeTest.retiringBroadcastIngressRolePreservesSamePathUnicastPeerRoute`；
- `TrackingServiceNetworkCallbackRegistrationRollbackTest.processOwnerAutomaticallyRetriesUnregisterOnMainLooper`；
- `TrackingServiceNetworkCallbackLifecycleTest.callbacksFromDestroyedServiceCannotAffectReplacementService`；
- `LanMultiNetworkLifecycleStressTest` 3 项；
- `LanNetworkSnapshotBuilderTest` 12 项组合 PathSet/Primary selection 测试。

当前同名 `LanChatAckIngressReceiptTest` 与候选方法集合相同；`LanChatListenerRuntime.java`、`LanDispatchGate.java` 与候选代码 Blob 相同。这些均不作为 runtime 吸收项。

处置：`TRACKING_SERVICE_LIFECYCLE_TEST_DEDUP / PARTIAL`。后续应继续把候选测试名映射到当前所有专用测试类，而不是仅比较同名文件。

---

## 4.12 Fragment ACK / Selective Retry / Path A→B 当前发送链复核（2026-12-25）

### 4.12.1 U-10 更正：Cross-Platform selective-hole policy 也有窗口边界缺陷

Cross-Platform `LanChatFragmentWindowPolicy` SHA `2221dd8965d46cc5d5b19d4da51a5eaffa1edcd2` 的 `missingIndicesInCurrentWindow()`：
1. 先在当前 8-fragment window 中找到 `lastAcked`；
2. 但当 `firstMissing % WINDOW_SIZE == 0` 时，无条件执行 `lastAcked = end - 1`；
3. 这把“窗口边界上已有后续 ACK 的部分在途窗口”误判成“新窗口首次发送”。

将原始 U10 bitmap `1111111101000000` 代入：
- firstMissing=8，window=[8,16)；
- index 9 已 ACK，原始 lastAcked=9；
- 因 firstMissing 位于窗口边界，候选代码把 lastAcked 覆盖为 15；
- 实际返回 `[8,10,11,12,13,14,15]`，不是预期的 `[8]`。

因此：
- 当前 `LanChatFragmentWindowBuilder.buildAckWindow()` 对该 bitmap 返回相同的全部未 ACK 片；
- Cross-Platform 的 `LanChatFragmentWindowPolicy` 只解决“firstMissing 不在窗口边界”的 interior hole；
- 候选测试 `completedWindowMakesNextWindowReadyForInitialSend` 证明全新窗口可以发送 8 片，但没有证明“窗口已发出、已有部分 ACK”的边界情形。

正确判定至少要区分：
- 当前窗口没有任何 ACK 证据：可视为新窗口首次发送，发全部片；
- 当前窗口已有后续 ACK：只重发 firstMissing 到 lastAcked 之间的洞，不重发 lastAcked 之后仍可能在途的尾部片。
对 bitmap `1111111101000000`，应只发 `[8]`。
仍需增加窗口边界部分 ACK、多个洞、无 ACK/全丢失、尾部超时恢复的测试。U10 状态更正为 `CURRENT_AND_CANDIDATE_GAP / MEDIUM / CURRENT_HEAD_TEST_REQUIRED`。

### 4.12.2 Cross-Platform RetryDispatcher 的适用边界

候选：
- `LanChatFragmentRetryDispatcher.java` SHA `649563616d40531976c8fff3ac7dcb543b282d4f`；
- `LanChatFragmentRetryDispatcherTest.java` SHA `a7d4282f06ef2035763910033530154613929407`，7 项测试；
- `LanChatFragmentWindowPolicyTest.java` SHA `a161c7f9d448bab6a67cdc3a9447141b9eb5ace4`，6 项测试。

Dispatcher 的价值：每个 fragment callback 前检查 Currentness；Listener Lease 失效后停止剩余发送；统计 attempted/sent/stale。测试覆盖窗口内洞、多个洞、尾部未确认不重发、窗口初始发送、Lease 失效中止、单片失败后继续其他洞、非法/全 ACK bitmap。

但候选 TrackingService 的 ACK continuation 调用：
- 先调用 `buildAuthenticatedLanChatFragmentPacketsWithDiagnostics()` 构造整条消息的完整 target-specific packet list；
- 再由 RetryDispatcher 选择部分 index；
- 发送异常由外层 catch 记录 deferred，没有调用当前主线的 `handleLanChatContinuationDispatchFailure()` / verified Path B fallback。

这与当前主线设计不兼容：
- 当前主线 `LanChatFragmentPayloadCache` 只缓存消息级 PreparedMessage；
- `LanChatFragmentWindowBuilder` 每次只构建最多 8 片当前窗口；
- 当前 continuation 在 Path A 失败且 RouteBinding/Lease 仍 current 时，会把同一份已编码 Window 交给 `tryLanChatFallbackDispatch()`，Path B 复用完全相同 datagram bytes，不另收费 Outbox retry epoch。

处置：不吸收候选 TrackingService continuation 代码，不恢复全消息 per-target packet build，不丢弃当前 Path B fallback。只提取经修正的“选择性 fragment index”策略，适配当前 WindowBuilder/PreparedMessage/Path B 发送链；是否需要独立 RetryDispatcher 类待评估，当前 send loop 已逐片检查 `ingressContext.isCurrent()` 并通过 `dispatchLanChatTargetPacket()` 进入 Target Dispatch Gate/Path Gate。

### 4.12.3 当前主线 Path A→B continuation 已有真实集成证据

当前 integration `TrackingService.java` SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`：
- `advanceLanChatFragmentWindow()` 通过 Path A 当前 RouteBinding、Listener Lease、固定收件人 Outbox 目标验证 ACK 来源；
- 使用 `LanChatFragmentPayloadCache` 获取消息级 PreparedMessage；
- `LanChatFragmentWindowBuilder` 构建最多 8 片当前 ACK Window 或 final completion probe；
- 每片发送前重新检查 ingress Context current；
- `dispatchLanChatTargetPacket()` 经 `LanChatTargetDatagramDispatcher.dispatchIfPending()` 与 Path/Lease Gate；
- Path A 发送失败后，只有 ingress Context 与 primary RouteBinding 仍 current 才允许 Path B；
- `handleLanChatContinuationDispatchFailure()` 调用 `tryLanChatFallbackDispatch(..., chargeFallbackAttempt=false)`，要求原 target 已有 charged attempt；Path B 读取最新 ACK bitmap，跳过已 ACK 片，并重用相同 encoded bytes；
- Path B 成功后持久化成功 Endpoint；partial window 失败也保留已成功 Endpoint 证据。

当前 `TrackingServiceLanFallbackIntegrationTest` SHA `cd8c8a2000c4a51bdcdccd6c19dcb2b08c3f2a6a`：
- `longFragmentWindowFallsBackThroughProductionSendEntryWithoutBuildingTail`：9 片消息首次只发送 8 片，Path B 只接收首窗口，attempt/ACK 状态正确；
- `continuationWindowPathAFailureFallsBackWithIdenticalDatagramBytes`：真实 Path A UDP Listener 收到 8 个 fragment ACK，bitmap 变为 `111111110`，后续 fragment 8 的 Path A send 失败后 Path B 收到相同 datagram bytes；continuation 不增加新的 Outbox retry epoch；
- `realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB`：真实 TrackingService 发送入口经 Path A 失败自动走 Path B；
- 同文件还有 long mixed target、固定收件人、deadline wake、Service destroy timer 等回归。

因此 Path A→B 的基本 continuation 设计不是当前缺口；真正缺少的是把 selective-hole policy 正确接入该既有发送链，并覆盖窗口边界部分 ACK。不能用候选旧 Dispatcher 替换当前 Path B continuation。

### 4.12.4 U-11：Attempt reservation 竞态仍在当前主线

当前首发流程顺序：
1. 先构建目标的 `LanChatFragmentWindowBuilder.Window`（当时读取 ACK bitmap）；
2. `store.markAttempt(messageId, peerId, endpoint, "")` 事务性设置 `TARGET_ATTEMPT_RESERVED` 并 `attempt_count=attempt_count+1`；
3. 再次读取 ACK bitmap；
4. 对预构建片逐个调用 `dispatchLanChatTargetPacket()`；
5. `LanChatTargetDatagramDispatcher.dispatchIfPending()` 在 Target Dispatch Gate 内重新检查目标/Fragment ACK；若已 ACK 则不执行 UDP send。

若 ACK 在 Window 构建或 markAttempt 后、实际 datagram 前到达，所有预构建片可能被 dispatch gate 跳过，`dispatchedAny=false`；但 `markAttempt()` 已增加 attempt_count、将状态设为 `TARGET_ATTEMPT_RESERVED`。当前 `LanChatStore` 没有与该次 reservation 唯一绑定的 release/compare-refund API，不能安全地直接 `attempt_count-1`，因为并发 Path/Executor 可能已有另一 reservation 或部分发送。

当前 `LanChatStore.markAttempt()` SHA `615a6415b1be8d037058c5cd7cf750c929216c88`；当前 `LanChatTargetDispatchCoordinator` SHA `a29557b87d70f24c2c759ccf96fd6804d2d7aa39`。Coordinator 的 ACK/fragment ACK recheck 能防止重复发送已 ACK 片，但不会撤销此前 reservation。

处置：`U11 / MEDIUM / CURRENT_SOURCE_CONFIRMED`。修复需返回唯一 reservation token（可评估用 attempt epoch/count+endpoint+timestamp CAS，或显式 token），仅当同一 reservation 仍 current 且没有任何 datagram 成功时才 compare-release；部分发送必须保留 attempt 和成功 Endpoint 证据；不得无条件 decrement。

### 4.12.5 本批验收矩阵

当前主线后续实现/测试必须覆盖：
1. 窗口内部洞：后续片已 ACK，只补洞；
2. 窗口边界洞：`1111111101000000` 只补 index 8；
3. 新窗口全零 ACK：首次发送 8 片；
4. 当前窗口无任何 ACK：超时后仍能重发整窗口，不能永久丢尾片；
5. Path A 部分发送失败：Path B 只补仍未 ACK 的片，复用相同 encoded bytes；
6. ACK 在 reservation 后、UDP 前到达：若零 datagram dispatch，精确释放同一 reservation；
7. 多 Path 并发 reservation：不能误释放另一 Path/Executor reservation；
8. 部分发送后失败：保留 attempt 与成功 Endpoint，不能退款；
9. Listener/Path Snapshot 在窗口发送中撤销：停止后续片；旧 Context 不得借 Path B 继续发送；
10. 固定 recipient snapshot 不变，任何 retry/Path B 都不能扩大收件人集合。

## 8. 更正记录追加

- **C-019 / U10 selective-hole candidate 更正**：Cross-Platform `LanChatFragmentWindowPolicy` 对 firstMissing 位于窗口边界时无条件把 lastAcked 设为窗口尾，故 bitmap `1111111101000000` 仍返回 `[8,10,11,12,13,14,15]`；候选没有完整解决 U10。
- **C-020 / Fragment RetryDispatcher 适配边界**：Cross-Platform ACK continuation 先构建完整 per-target packet list，且没有当前主线的 verified Path B continuation fallback；不吸收候选调用链，只适配经修正的 index policy 到当前 8-packet WindowBuilder 和 Path A→B 机制。
- **C-021 / U11 reservation**：当前 `markAttempt` 在最终 ACK gate 前增加 attempt_count；如果所有片随后因并发 ACK 被 dispatchIfPending 跳过，当前没有唯一 reservation compare-release。修复必须按 reservation 身份退款，不可直接 decrement。

## 9. 下一步恢复队列更新

### 已完成并锁定，不重复审查
- U10 当前 Builder 与 Cross-Platform policy 的窗口内部/边界行为比较；已确认两者均未解决窗口边界部分 ACK。
- 当前 Path A→B continuation 的真实发送/相同 datagram bytes/不增加新 retry epoch 证据。
- U11 markAttempt → ACK bitmap recheck → dispatchIfPending 竞态的当前源码链。

### 下一批继续
1. 设计并测试 U10 正确的窗口边界选择性重传策略，保留全窗口超时恢复。
2. 为 U11 设计唯一 reservation token/compare-release，并补 ACK race、多 Path reservation、部分发送不退款测试。
3. 将选择性洞策略与当前 Path A→B continuation 集成验收；旧 Candidate Dispatcher 不覆盖当前发送链。
4. 完成 B01-B12 startup test cross-file 去重；B12 证据已找到，重点确认当前主线是否有其他类覆盖相同 stale-instance fence。
5. 复核 Log3776 517-fragment/Outbox fairness/Path B 其余差异测试。
6. PR #19 173 文件台账当前化；补齐 44 分支逐项处置。
7. 所有吸收仍需用户复核/批准后统一组织。


---

## 4.13 Fragment Receive / 517-part / Recovery Concurrency 第二轮复核（2026-12-25）

### 4.13.1 当前完整 Session 反复读取的性能问题

当前 integration：
- `LanChatFragmentReceiveCoordinator.java` SHA `b5c7ba71304aa8eaf3c7838b70f0b5085a84f5c7`；
- 每次 `storeIncomingFragment()` 返回 stored/duplicate/complete 后，Coordinator 都调用 `store.loadIncomingFragments(receiverScope,senderId,messageId,nowMs)`，读取完整 Session 的所有 `fragment_data`，然后用 `cached.size() != fragmentCount` 判断是否已完整。
- 517 片场景会在每次 arrival 物化不断增长的 Session；这是重复读取 Base64 数据和对象分配，不只是一个 COUNT 查询。

Cross-Platform：
- `LanChatFragmentReceiveCoordinator.java` SHA `d6e35a8d4ec3bf4fa06d74fa8799aa3d08728546`；
- 增加 `FragmentSessionLoader` 注入 seam；
- 先调用 `LanChatStore.hasCompleteIncomingFragmentSession(receiverScope,senderId,messageId,fragmentCount,nowMs)`；
- 未完整则立即返回 PARTIAL；只有完整时才调用 Loader 读取有序 Fragment rows 并组装；
- `LanChatStore.java` SHA `ab27b72feb19eb1219dd2b907f9380a5ddede8fc` 新增 scalar `COUNT(*)` + Session metadata/expiry 查询，使用既有 `idx_lan_fragments_session(receiver_scope,sender_peer_id,message_id)`；
- 完整 Session 的 Base64 数据只在组装阶段读取一次。

这是真实 runtime 性能改进候选，不只是测试 seam。它减少每个 arrival 的完整 BLOB/对象物化；但 `COUNT(*)` 仍扫描对应 Session 的索引项，不能宣称为严格 O(1)。当前候选 characterization test 只统计完整 Session Loader 次数和返回行数，没有测量 COUNT query 的 SQLite wall-clock/CPU，也没有证明 Android API30/35 的实际耗时。处置：`FRAGMENT_RECEIVE_FULL_SESSION_READ_AMPLIFICATION / SELECTIVE_PERFORMANCE_CANDIDATE`；先补 API25/30/35 真实 SQLite benchmark/trace，再决定是否进一步维护 session received_count。

### 4.13.2 候选 Fragment Receive 测试差异

当前 integration `LanChatFragmentReceiveCoordinatorTest` SHA `03cd45db614af010e27a05b40e9e4853452dd7e1` 有 8 个核心测试方法，覆盖：
- 乱序片完整组装后先提交 Inbox 再最终 ACK；
- final ACK 丢失后的 completion probe；
- Inbox commit 失败时不发最终 ACK、保留片段；
- stale ingress 不持久化/不 ACK；
- Fragment ACK send failure 后重复片仍可 ACK；
- commit 后 ingress stale 时保留 durable Inbox；
- process/store reopen 后最后片通过 production Coordinator 完成；
- 已送达 Inbox digest mismatch 拒绝。

Cross-Platform `LanChatFragmentReceiveCoordinatorTest` SHA `289fd722e7074e4473264aebf6c260bdf9f41d51` 在此基础上增加：
1. 同一 Message 从第二条 Path 到达时复用已提交 Inbox、返回 final ACK，不重复 commit；
2. Path A final ACK 丢失后 Path B completion probe 汇合 sender Outbox/receiver Inbox 两份 ledger；
3. Inbox commit 成功后 Path A Lease 立即退休，Path B completion probe 仍可恢复最终 ACK；
4. 517 片所有 arrival 的完整 Session Loader 只执行一次、只返回 517 行；
5. 517 片全部到齐后只提交一次 Inbox/最终 ACK；重复 completion probe 只重复 final ACK。

证据边界：
- Path A final ACK lost → Path B completion probe 测试明确是两个 SQLite ledger 的 model/integration test；它手动调用 `senderStore.acknowledge()`，不是实际 UDP Listener ingress。
- Path retired after Inbox commit 测试通过 `IngressGuard` boolean supplier 模拟 currentness，不是完整 ListenerRuntime/DispatchGate/真实 UDP。
- 517 最大规模 commit 测试为避免重复触发当前全 Session read，直接把前 516 片写入 Store，仅最后一片通过 Coordinator；它证明 commit/ACK 边界，不单独证明 517 次完整 production ingress。
- 517 full-session read characterization test 才覆盖 517 次 Coordinator arrival 和 Loader 调用次数。

处置：前 3 项作为跨 Path/final ACK 的 test-only 候选，需与当前真实 UDP Listener/ACK tests 组合；后 2 项分别作为性能基线和最大规模 commit correctness test。适配当前 Coordinator 接口后选择性加入，不整文件覆盖。

### 4.13.3 517-part Recovery Concurrency

Cross-Platform 新增 `LanChatRecoveryConcurrencyIntegrationTest.java` SHA `de7290539fa491c5745b28bf6516b9b581ee4816`，2 项测试：
- 7 条固定收件人 Outbox 消息；一个 Peer 已 ACK、另一个 Peer 离线并耗尽 retry；Store reopen 后 Recovery Event 只重开离线固定目标，不能追加 late joiner，恢复 ACK 后所有消息完成。
- 517 片 ACK bitmap 中间洞/乱序/重复 ACK 在 SQLite reopen 后保持，ACK bitmap 不代表 whole-target delivered。

当前 integration 没有同名测试类。测试资产价值明确，但需与当前 Store 已有的 retry exhaustion/resume、fixed recipient、Fragment ACK bitmap 测试去重；其中 `markAttempt(..., nowMs)` 测试 seam 若当前 Store 没有，需适配，不直接搬运候选 Store。
处置：`FRAGMENT_RECOVERY_CONCURRENCY / TEST_ONLY_CANDIDATE`。

### 4.13.4 与当前 U03/U04/U12 的边界

- 新的 `hasCompleteIncomingFragmentSession()` 只减少完整 Fragment rows 的反复读取，不修复 Python U03 的 TTL 后 final ACK tombstone。
- 它不修复 Android U12：`storeIncomingFragment()` 仍使用全局 Session COUNT 和全局 Fragment bytes SUM，没有 Peer/receiver scope 配额公平性。
- 候选 Cross-Platform `LanChatStore` 也没有解决 U12；不能因为有新增 scalar query 就标记资源公平性已完成。

### 4.13.5 本批处置

- `LanChatFragmentReceiveCoordinator`：候选标量完整性查询/Loader seam 是选择性性能候选；不整类覆盖，保留当前状态/ACK/Inbox/Lease 语义。
- `LanChatStore.hasCompleteIncomingFragmentSession`：候选可提取，但先验证 SQL query plan、API25/30/35 SQLite 耗时和 Session expiry/cleanup 竞态。
- `LanChatFragmentReceiveCoordinatorTest` 新增的跨 Path/517 测试：test-only 候选，按上文证据边界适配。
- `LanChatRecoveryConcurrencyIntegrationTest`：test-only 候选，先与现有 Store tests 去重。
- 不吸收候选旧 TrackingService/全量 packet retry 调用链；U10/U11/Path A→B 依 §4.12 处理。

## 8. 更正记录追加

- **C-022 / Fragment receive 517 performance**：当前 Coordinator 每片 arrival 都读取完整 Session；Cross-Platform 新增 scalar completeness query，只在完整后 materialize rows。它是 runtime 性能候选，不是单纯 test-only。
- **C-023 / 517 Path B evidence boundary**：候选 Path A final ACK lost → Path B completion probe 是 SQLite ledger model，不是真实 UDP ingress；需要与当前真实 Listener/ACK 测试组合。
- **C-024 / U03/U12 boundary**：Fragment receive scalar completeness query 不修复 Python TTL tombstone，也不修复 Android 全局 Fragment quota fairness。


---

## 5.1 PR #19 173-file Ledger 当前 integration HEAD 重算（2026-12-25）

### 5.1.1 精确基线关系

- PR #19 source branch/head：`test/stage0-cross-platform-faults-20261218` @ `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`。
- 当前 integration runtime/source baseline：`69a035faad62d96dd06499d46d29d7de0b2d80d0`；后续 `80039818...` 是本台账 docs-only 提交，不改变 runtime tree。
- PR #19 与当前 integration：`diverged`；共同祖先 `3f48995e857212dd42b94063f9e2e398511f8161`；PR source ahead 1407 / integration ahead 773；compare 仍返回 173 changed files。
- 生产权威分支仍是 `feature/lan-p2p-v2-only`；PR #19 仍 Draft/Open/Unmerged。
- 旧 PR19 Full Ledger 的 integration baseline `a5dda4174f0ca779728ca1deaf7e092f70313d0a` 相对当前 69a 前进 96 commits / 30 changed paths。旧 173-path inventory 仍保留；本节把这 30 个当前主线变化映射回旧 disposition，不把旧表当成当前状态。
- 旧生产分支 ledger 文件 Blob `514079224156b294a45e732071908a5ed8436d73` 未修改；本次只在 integration 累计审计台账中记录 currentization，避免改写生产权威分支。

### 5.1.2 30 个当前主线变化路径映射

| 当前 integration 自 a5dda 后变化路径 | 当前状态 | PR19 disposition 更新 |
|---|---|---|
| `.github/workflows/build.yml` | 已扩展当前 integration 的 E4/dual-AVD gates | W1 部分实现；保留当前 workflow，不复制 Stage-0 workflow |
| `.github/workflows/e4-gate1-dual-avd.yml` | 当前新增 E4 dual-AVD gate | 当前主线验收能力；不等于 Stage-0 三服务进程 E2E |
| `E4DualAvdProductionDeliveryTest.java` | 当前 dual-AVD 真实生产发送/接收测试已更新 | P8 部分覆盖 |
| `E4DualAvdUdpTopologySmokeTest.java` | 当前 dual-AVD UDP topology smoke 已更新 | P8 部分覆盖 |
| `E4NetworkSwitchIntegrationTest.java` | 当前新增 Network switch integration test | P8/P13 部分覆盖；不等于三节点 Path migration 全覆盖 |
| `E4CrossProcessSessionHarness.java` | 当前 dual-AVD cross-process session harness 已更新 | P8 部分覆盖 |
| `LanChatBroadcastIngressPolicy.java` | 当前仍要求 active tether interface；不含 alternate port policy | P11 仍待选择性审查 |
| `LanChatListenerPathPlan.java` | 当前已更新，但仍缺 Cross-Platform snapshot-stale/primary-mismatch/instanceToken 完整语义 | P10 部分，不关闭 |
| `LanChatOutboxEligibilityPolicy.java` | 当前新增并接入 TrackingService；SHA `2f95d0cb9e166dcad0a2a89b4100c3999dd78f02` | D1 从 pending 更新为 `IMPLEMENTED / CURRENT_EQUIVALENT` |
| `LanChatOutboxWakePlanner.java` | 当前演进版与 PeerDiscoveryBackoff/单一 WakeTimer 集成 | D2 Android scheduler 部分实现 |
| `LanChatStore.java` | 当前演进 Store 保留 Outbox/Fragment ledger/ACK 语义 | R4 保留当前版本；U11 reservation refund 仍缺 |
| `LanHotspotInterfaceRegistry.java` | 当前新增并接入 tether interface snapshot；SHA `aa8f93defd81b14f97083f4a010504f71d05d7fd` | D3 部分实现，不等于完整 Soft AP state machine/Listener role fence |
| `LanPeerDiscoveryBackoff.java` | 当前新增并接入 TrackingService；SHA `7a7a91b4646beb5166c203d163ad7d217385a3f4` | D2 Android 部分实现；内存/重启持久化语义仍待核查 |
| `LanSocketBinding.java` | 当前 AP wildcard ingress 仍使用 UDP/8888；无 8887/8889/8890 port ownership policy | P1/P11 仍待审查 |
| `TrackingService.java` | 当前已选择性演进，整文件替换仍拒绝；SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9` | R2 继续保持 selective semantics only |
| `LanChatBroadcastIngressPolicyTest.java` | 当前 active-tether/subnet/source policy 测试已扩展 | P11 现有策略有测试；alternate-port/primary AP/多 wildcard port 测试仍缺 |
| `LanChatListenerPathPlanTest.java` | 当前计划/路径测试已扩展 | P10 部分；snapshot-only stale/primary mismatch 专项仍缺 |
| `LanChatOutboxEligibilityPolicyTest.java` | 当前新增并与 policy 一起运行 | D1 测试已实现 |
| `LanChatOutboxWakePlannerTest.java` | 当前 WakePlanner 测试已扩展，10 项 | D2 Android scheduler 测试部分实现 |
| `LanChatStorePersistenceTest.java` | 当前持久化测试已扩展 | R4 当前版本保留；U11 unique reservation token/refund 仍缺 |
| `LanHotspotInterfaceRegistryTest.java` | 当前新增 Registry tests | D3 registry 层已测试；Soft AP transitional state filter/Registration Fence 仍缺 |
| `LanPeerDiscoveryBackoffTest.java` | 当前新增 Backoff tests | D2 Android helper 已测试；持久化/重启/跨服务 scope 仍需核查 |
| `TrackingServiceLanFallbackIntegrationTest.java` | 当前 Path A→B/长 Fragment continuation 真实集成测试已扩展 | P13/P14 部分覆盖；保留 current Path B implementation |
| `TrackingServiceNetworkSnapshotIntegrationTest.java` | 当前新增 Snapshot/Service integration tests | NSP-02 current integration evidence；P13 部分覆盖 |
| `docs/WORKSTREAM_REGISTER.md` | integration branch 内文档变化 | 仅作为 integration 记录；生产权威文档仍在生产分支 |
| `PR19_STAGE0_SELECTIVE_ABSORPTION_AUDIT_20261225.md` | integration branch 新增审计记录并追加 current-head 勘误 | 作为历史审计入口；本累计台账是当前恢复入口 |
| `tests/test_lan_hotspot_event_contract.py` | 当前 Python hotspot contract 测试扩展 | D3 test contract 部分覆盖；不代表 Android Soft AP state machine 已完成 |
| `tests/test_lan_p2p_core.py` | 当前 Python core 测试扩展，保留当前 8 项 current-only tests | P8 部分；28 项候选 Stage-0 tests 仍需匹配 runtime 后选择性适配 |
| `tests/test_lan_secondary_listener_contract.py` | 当前 secondary listener contract tests 扩展 | P2 部分；候选 AP readiness/alternate-port/revoke-before-close/bind retry 场景仍需映射 |
| `tests/test_rescue2_udp_listener_integration.py` | 当前 PR #20 receive regression 已合并；PR #21 又增加 899-byte/auth tests 但尚未合并 | P8/P13 部分；PR #21 仍是独立 test-only candidate |

### 5.1.3 旧 disposition 的当前校准

| 旧代码 | 旧结论 | 当前结论 |
|---|---|---|
| D1 Outbox Eligibility | Accepted design / implementation pending | `IMPLEMENTED / CURRENT_EQUIVALENT`；当前 policy + tests 已接入 TrackingService，不再列待吸收 |
| D2 Peer Miss/Backoff | Implementation pending | `PARTIAL`；Android Backoff + WakePlanner 已有，内存态/持久化/重启与 Python deadline worker 未完成 |
| D3 Hotspot State/Registration Fence | Design accepted / pending | `PARTIAL`；HotspotInterfaceRegistry 已有，Soft AP transitional-state filter、完整 Listener role/Registration fence 仍缺 |
| P1 AP broadcast ingress ports | Pending | `CURRENT_GAP`；当前仍以 8888 wildcard ingress 为主，alternate port ownership 未吸收 |
| P2 Listener path admission/readiness | Pending | `CURRENT_GAP`；当前缺完整 PathPlan admission/Instance ingressReady |
| P3 Fragment retry dispatcher | Pending | `NOT_READY / CANDIDATE_INCOMPLETE`；候选 boundary bitmap policy 仍错误，候选 TrackingService continuation 也不保留当前 Path B fallback |
| P4 Transmit-order gate | Pending | `NOT_JUSTIFIED`；当前已有 fair ReentrantLock，无性能证据证明需要额外 Gate |
| P5 Build Identity | Selective candidate reviewed | `CURRENT_GAP / DEPENDENCY_CLOSURE_REQUIRED`；候选已审，未吸收；Reader 目前只核验 component script |
| P6 Python Stage-0 runtime | Pending | `CURRENT_GAP_CONFIRMED`；当前三服务固定端口、无 Stop Event、server2 1 秒扫描 |
| P7 point-to-point/VPN interface filter | Pending | `CONDITIONAL / DEVICE_CLASSIFICATION_PENDING`；当前无 isPointToPoint filter，不能误过滤 Wi-Fi Direct |
| P8 Stage-0 tests | Pending | `PARTIAL`；E4 dual-AVD/network-switch/UDP topology 已进入当前 integration；Stage-0 三服务独立进程 E2E 的 proxy/shared DB/长分片/三服务 graceful shutdown 仍缺 |
| P9 INIT-04 wake/re-entry/receiver lifecycle | Pending | `PARTIAL / SEMANTIC_MAPPING_REQUIRED`；当前有 lifecycle/ACK/Service tests，Startup Ready Instance state machine 仍缺 |
| P10 Path/Listener/Route snapshot currentness | Pending | `CURRENT_GAP`；当前 Path Plan 已演进，但 Snapshot-only Context invalidation/plan instance token/primary mismatch 仍缺 |
| P11 BroadcastIngressPolicy | Pending | `PARTIAL`；当前 active tether/source/subnet policy 已有；alternate ports/primary AP ingress/多路径端口容量未解决 |
| P12 Build Identity/diagnostic metadata | Selective candidate reviewed | `BUILD_IDENTITY_CANDIDATE / DIAGNOSTIC_BUNDLE_DEFERRED`；身份信息候选未吸收；Diagnostic Bundle 仍需隐私/尺寸/内存审核 |
| P13 Android Service integration/race/stress/receive tests | Pending | `PARTIAL`；当前 E4/Path A→B/Network Snapshot tests 已扩展，跨 Path/517-fragment/Listener stale context 仍有候选 |
| P14 three-node migration/retired-path ACK recovery | Pending | `PARTIAL`；当前有 dual-AVD switch 和 Path A→B，真实三节点多路径/退休 ACK recovery 仍缺 |
| P15 ACK ingress ownership vs peer marker | Pending | `CURRENT_SEMANTIC_GAP`；当前 marker CAS 失败仍可能丢弃 current Peer×Path route，需选择性修正 |
| D4 Diagnostic Bundle | Deferred | `DEFERRED_SECURITY_REVIEW`；无完整 ZIP exporter，隐私/尺寸/上传内存边界未闭合 |
| W1 workflow | Keep current workflow | `PARTIAL / CURRENT_E4_GATES_PRESENT`；当前已有 E4 dual-AVD gate，不复制 Stage-0 workflow |
| R2 TrackingService whole-file | Reject | 继续拒绝整文件替换，只吸收窄职责语义/测试 |
| R4 Store | Keep current evolved store | 继续保留当前 Store；另审 U11 reservation 和 U12 quota |
| R5 Receive coordinator | Keep current receive coordinator | 保留当前 ACK/Inbox/Lease 语义；候选 `hasCompleteIncomingFragmentSession` 是独立性能优化，不因旧 loader seam 记录而拒绝 |

### 5.1.4 当前结论

1. 旧 173 文件清单仍是 PR #19 source branch 的完整历史 inventory；本节将当前 30 个 integration 变化路径映射回 disposition，不重新命名或删除旧路径。
2. D1 已在当前 integration 实现；不能再按“pending”排入吸收批次。
3. D2/D3 部分实现；不得把一个 helper/Registry 说成完整 Recovery/Hotspot 状态机。
4. P6 Python Stage-0 runtime 仍缺失；PR19 旧概述中“当前 Python 已有端口隔离/生命周期”已在 PR19 selective audit 文档追加正式勘误。
5. E4 dual-AVD gates 是当前 integration 的验收增强，但不是完整 Stage-0 三服务独立进程验收。
6. PR #19 仍 173 files / Draft/Open / Unmerged；不得据此直接合并。下一步应将本节状态同步到完整 FEATURE_ABSORPTION_LEDGER 的每个 PR19 path row，再由用户复核。

## 8. 更正记录追加

- **C-025 / PR19 D1 更正**：旧 173-file ledger 将 Outbox Eligibility 标为 pending；当前 integration 已新增并接入 `LanChatOutboxEligibilityPolicy` 与测试，D1 更新为 implemented/current equivalent。
- **C-026 / PR19 D2/D3 更正**：当前 integration 已有 `LanPeerDiscoveryBackoff`、`LanChatOutboxWakePlanner`、`LanHotspotInterfaceRegistry`；D2/D3 应为 partial，而不是全未实现。
- **C-027 / PR19 E4/P8 更正**：当前 integration 已增加 E4 dual-AVD、UDP topology、Network switch、cross-process session tests/workflow；P8 为 partial，不再写成完全未集成。
- **C-028 / PR19 173 paths count**：当前 integration 与 PR19 Cross-Platform source 的精确 compare 仍是 173 changed files；旧 173-path inventory 数量不变，但 disposition 必须按当前 69a 主线状态重算。


---

## 10. 全部 44 个远端分支 BRANCH_DISPOSITION（2026-12-25）

统一比较基线：integration runtime HEAD `69a035faad62d96dd06499d46d29d7de0b2d80d0`。表中：
- `B/I` = branch-only commits / integration-only commits；
- `Δfiles` = GitHub compare changed file count；
- `MB` = merge-base 前 8 位；
- 这些数字描述 Git 历史关系，不表示所有 changed files 都是可吸收增量。
- 当前 integration branch 文档 HEAD 为 `b3c2cd5efb5794c7c821bdfded95c41cacbe218f`，在 69a 后只有本累计审计文档提交；runtime 基线仍是 69a。

| # | Branch @ HEAD (12-char) | B/I | MB | Δfiles | BRANCH_DISPOSITION / 后续动作 |
|---:|---|---:|---|---:|---|
| 1 | `archive/rescue2-diagnostics-2026-11-27` @ `f610cdbb9767` | 0/2857 | f610cdbb | 0 | `ARCHIVE_ANCESTOR / NO_ACTION` |
| 2 | `audit/lan-p2p-third-party-package-20261217` @ `068261cc057d` | 2011/773 | 3f48995e | 300 | `AUDIT_ASSET_ONLY`；保留 U01–U38 发现/测试/证据，不合并 Audit 分支 |
| 3 | `feature/lan-p2p-v2-only` @ `0dd263c78d0b` | 279/509 | 6d480106 | 48 | `PRODUCTION_AUTHORITY`；生产权威边界，integration 不替代它 |
| 4 | `feature/lan-p2p-v2-only2` @ `481dc2cf6f9e` | 0/2915 | 481dc2cf | 0 | `ANCESTOR / NO_ACTION` |
| 5 | `fix/ci-test-lifecycle-races-20261203` @ `1244ed339ad1` | 4/1264 | 0f83ec63 | 2 | `ALREADY_PRESENT_OR_SUPERSEDED`；DiagnosticExecutorTest 已相同，Lifecycle 语义由当前专用测试覆盖 |
| 6 | `fix/dialer-recovery-selfcheck-20261212` @ `8d0cc92f41de` | 531/773 | 3f48995e | 59 | `LINEAGE_PREDECESSOR`；属于 B01→Startup→Snapshot→Log3776→CrossPlatform 逻辑链，不独立合并 |
| 7 | `fix/lan-p2p-vpn-path-filter` @ `e37b2d712224` | 0/2210 | e37b2d71 | 0 | `ANCESTOR / NO_ACTION` |
| 8 | `fix/p0-ts-net-01-no-wifi-lease-20261209` @ `490da0825dd5` | 6/787 | 37502e4b | 6 | `FUNCTIONALLY_PRESENT / NO_BRANCH_MERGE`；Path fingerprint/reserved-target 语义已在当前主线，保留差异证据 |
| 9 | `fix/p0-ts-net-01-primary-ingress-lease-20261203` @ `6fec8eb5b819` | 146/1262 | 74cce046 | 17 | `PARALLEL_CANDIDATE`；不是 CrossPlatform 祖先。CrossPlatform 有相似 Admission/PathSet 语义，但该分支仍有独有增量，需单独检查，不整分支合并 |
| 10 | `fix/primary-snapshot-dispatch-20261210` @ `a6bf44e941d8` | 526/773 | 3f48995e | 56 | `LINEAGE_PREDECESSOR`；由 network-refresh/multipath 线演进到 CrossPlatform |
| 11 | `fix/rs-ch-minimal-packages-20261213` @ `6e5284898c76` | 910/839 | 3f48995e | 100 | `AUDIT_COMPLETE / SELECTIVE_CANDIDATES / NO_BRANCH_MERGE`；同一身份/头部工作线最终入口；另含独立 ADB batch 候选，token/ZIP 资源风险未解决 |
| 12 | `fix/source-identity-header-safety-20261213` @ `6a927db839ac` | 865/839 | 3f48995e | 96 | `LINEAGE_PREDECESSOR / NO_SEPARATE_MERGE`；是 RS/CH final 的祖先（45 commits behind）；其 Android/Python identity、Header Tool 安全改动已在 final 入口复核 |
| 13 | `integration/device-finder-mainline` @ `e0bc6c71190b` (snapshot before this docs update) | docs-only +8 / runtime 0 | 69a035fa | docs only | `CURRENT_INTEGRATION`；runtime 基线 69a，累计审计台账在本分支持续维护 |
| 14 | `integration/rescue2-fragment-899-regression-20261225` @ `bed89f22bcc8` | 1/81 | 69a035fa | 2 | `PR21_TEST_ONLY_REVIEWED / AWAIT_USER_APPROVAL`；10/10 checks，base 后续 81 commits 仅 docs；mergeable=true；仅 F61 测试增量，排除 branch trigger |
| 15 | `integration/rescue2-receive-regression-20261225` @ `ff41c908e252` | 1/1 | 6866d54b | 2 | `PR20_ALREADY_MERGED_BY_SQUASH`；PR #20 已合并，不重复吸收原分支 |
| 16 | `integration/ts-lc-listener-ack-20261209` @ `ff6fa9406c40` | 11/786 | 8b38832d | 5 | `ALREADY_PRESENT_OR_SUPERSEDED`；ServiceRegistrationGate 核心和测试已在当前主线，旧 TrackingService 不覆盖 |
| 17 | `integration/ts-lc-listener-ack-gate-20261209` @ `464c0c0846e7` | 10/785 | 83fb3cf8 | 6 | `ALREADY_PRESENT_OR_SUPERSEDED`；ServiceRegistrationGate 与当前 Blob 相同 |
| 18 | `integration/ts-reg-03-unregister-cleanup-20261209` @ `220a6e532e65` | 15/784 | 4207f33b | 6 | `ALREADY_PRESENT_OR_SUPERSEDED`；API23 compatibility/registration rollback tests 已相同或被当前更完整版本替代 |
| 19 | `integration/zl03-a-d-20261223` @ `5cadabf54fd4` | head is ancestor of current integration 69a035fa | current integration contains this head | 0 remaining commits from this head | `ANCESTOR_ALREADY_INTEGRATED / NO_MERGE_ACTION`；PR #17 原45文件增量历史已进入当前主线，不再列为待吸收；仅保留 ZL03 A/B/D 的测试/语义差异审查，Batch C 明确不吸收 |
| 20 | `main` @ `4235cdc258c7` | 15/4098 | 1dafa815 | 1 | `HISTORICAL_BASELINE / NO_ACTION` |
| 21 | `test/fragment-build-observability-20261222` @ `0acdc263e3ca` | 1324/773 | 3f48995e | 161 | `SELECTIVE_TIMING_AND_WAKELOCK_CANDIDATE`；相对 CrossPlatform 只有 16 commits/4 files，Timing 可适配，WakeLock 需 API30/35 能耗测量 |
| 22 | `test/init-b01-b12-fault-injection-20261212` @ `d805cc57508b` | 571/773 | 3f48995e | 61 | `LINEAGE_PREDECESSOR`；B12 ownership tests 已确认，当前主线缺同等 owner fence；通过后续 Startup/CrossPlatform 入口审查 |
| 23 | `test/lan-ap-path-admission-d-20261213` @ `fade9842dba3` | 826/773 | 3f48995e | 88 | `LINEAGE_PREDECESSOR`；Unified Repair 的祖先，最终以 CrossPlatform 语义入口审查 |
| 24 | `test/lan-multipath-acceptance-b-20261213` @ `631d9bddf76d` | 811/773 | 3f48995e | 86 | `LINEAGE_PREDECESSOR`；不独立合并 |
| 25 | `test/lan-multipath-runtime-c-20261213` @ `63e4babc82f0` | 819/773 | 3f48995e | 87 | `LINEAGE_PREDECESSOR`；不独立合并 |
| 26 | `test/lan-multipath-unified-repair-20261213` @ `81404edc6b0b` | 1038/773 | 3f48995e | 118 | `LINEAGE_PREDECESSOR`；CrossPlatform 是其后继 +369 commits |
| 27 | `test/lan-p2p-log3776-recovery-20261215` @ `08e93e4e7dff` | 1290/773 | 3f48995e | 158 | `LINEAGE_PREDECESSOR`；517-fragment/Outbox/ACK 测试按 §4.12–4.13 选择性提取 |
| 28 | `test/lan-p2p-recovery-init04-integration-20261217` @ `e2e72ea1e1b5` | 1366/773 | 3f48995e | 169 | `INIT04_STAGE0_LINEAGE_PREDECESSOR`；与 Three-Service/CrossPlatform 构成线性谱系 |
| 29 | `test/network-refresh-idempotency-20261212` @ `ff59716293bc` | 597/773 | 3f48995e | 61 | `LINEAGE_PREDECESSOR`；后续由 multipath B/C/Unified/CrossPlatform 演进 |
| 30 | `test/primary-snapshot-base-20261210` @ `84bb5b17a482` | 202/773 | 3f48995e | 24 | `LINEAGE_BASE`；后续由 primary-snapshot-dispatch 等分支演进 |
| 31 | `test/r-ack-receipt-race-20261210` @ `bbf019c8798e` | 13/777 | 599b8588 | 12 | `ALREADY_PRESENT_OR_SUPERSEDED`；ACK Receipt/RetryProbe 核心 Blob 与当前主线相同 |
| 32 | `test/r-ack-retry-gate-cleanup-20261210` @ `727e6cd84c7d` | 7/777 | 599b8588 | 11 | `OVERLAPPING_HISTORICAL_CANDIDATE`；与 r-ack-receipt-race 重叠，不独立排批 |
| 33 | `test/r-discovery-resource-characterization-20261210` @ `9ad1fa201d3c` | 210/773 | 3f48995e | 27 | `PARALLEL_AUDIT_COMPLETE / NO_DIRECT_ABSORPTION`；对 Unified Repair 有 8 个独有 commits；runtime 与全部新增测试语义已在 CrossPlatform 演进版复现；当前 integration 仍缺该能力 |
| 34 | `test/rescue2-fragment-diagnostics-20261222` @ `a9f2658d8d97` | 29/606 | 9d2a27c0 | 11 | `RUNTIME_AND_TESTS_ALREADY_INTEGRATED / NO_ABSORPTION`；5 个新测试文件与当前 integration Blob 完全相同；诊断 reason tests 已迁入专用文件；PR #16 Closed/Unmerged |
| 35 | `test/stage0-cross-platform-faults-20261218` @ `4331df018530` | 1407/773 | 3f48995e | 173 | `PR19_PRIORITY_SELECTIVE_CANDIDATE`；PR #19 Draft/Open/Unmerged，逐功能审查，不整分支 merge |
| 36 | `test/stage0-three-service-e2e-20261218` @ `4ac2c6e5b750` | 1368/773 | 3f48995e | 169 | `INIT04_STAGE0_LINEAGE_PREDECESSOR`；CrossPlatform 后继 +39 commits |
| 37 | `test/startup-ready-instance-isolation-20261212` @ `6ee49c9a822b` | 560/773 | 3f48995e | 61 | `LINEAGE_PREDECESSOR`；Startup Ready 状态机通过 CrossPlatform 最终入口审查 |
| 38 | `test/trackingservice-network-snapshot-extraction-20261212` @ `522961efe2b9` | 808/773 | 3f48995e | 85 | `LINEAGE_PREDECESSOR`；Network Snapshot builder/test 语义通过 CrossPlatform 最终入口审查 |
| 39 | `test/zl03-batch-a-20261223` @ `bd45f12aa404` | 180/584 | 6d480106 | 34 | `RUNTIME_AND_DOCS_ALREADY_SUPERSEDED / ONE_TEST_ONLY_CANDIDATE`；主线已覆盖实现与大部分测试；唯一未见等价测试为 ACK 在 build admission 后、attempt reservation 前到达的 Store race |
| 40 | `test/zl03-batch-b-20261223` @ `bacdec84dbf6` | 191/509 | 6d480106 | 36 | `EVOLVED_IMPLEMENTATION_PRESENT`；当前 OutboxWakePlanner + Backoff 更完整，不合并旧实现 |
| 41 | `test/zl03-batch-c-20261223` @ `115451c1ca5c` | 195/509 | 6d480106 | 38 | `SUPERSEDED / DO_NOT_ABSORB`；per-message×peer packet cache 与当前 message-level payload cache/window builder 重复且缓存范围更大 |
| 42 | `test/zl03-batch-d-20261223` @ `41af6b6f6231` | 160/509 | 6d480106 | 25 | `EQUIVALENT_IMPLEMENTATION_PRESENT`；当前 FileLogger 已有 bounded batch writer/queue/cleanup tests |
| 43 | `test/zl04-target-admission-20261223` @ `dfd5f6a4bde5` | 0/300 | dfd5f6a4 | 0 | `ANCESTOR / NO_ACTION`；当前 integration 已包含该基线 |
| 44 | `test/zte-init04-ready-gate-20261216` @ `4d0e0a512aff` | 1312/773 | 3f48995e | 159 | `INIT04_STAGE0_LINEAGE_PREDECESSOR`；作为 Recovery/Three-Service/CrossPlatform 的前序证据，不独立合并 |

### 10.1 谱系分组与关键更正

1. **当前祖先/无需吸收**：archive、feature2、fix/lan-p2p-vpn-path-filter、test/zl04。
2. **INIT04 / Stage0 线性谱系**：ZTE INIT04 → Recovery → Three-Service → CrossPlatform；以 CrossPlatform 为最终审查入口。
3. **Primary Snapshot / Multipath 线性谱系**：Primary Snapshot Base → Primary Snapshot Dispatch → Network Refresh → Multipath B → Runtime C → Unified Repair → CrossPlatform；AP Admission D 是 Unified Repair 祖先。
4. **B01 / Startup / Log3776 线性谱系**：B01-B12 → Dialer → Startup Ready → Network Snapshot Extraction → Log3776 → CrossPlatform。
5. **平行候选而非历史前驱**：
   - P0 Primary Listener Admission 与 CrossPlatform 分叉；CrossPlatform 语义相似/更完整，但 P0 分支仍有独有提交，须保留单独 disposition。
   - R-Discovery 与 Unified Repair/CrossPlatform 分叉；CrossPlatform 重实现部分谓词，不代表其 8 个独有提交/测试全部被继承。
   - P0 no-WiFi、ZL03 A-D、Fix RS、Fragment Build Observability、Rescue2 Diagnostics、R-ACK、TS Listener Gate 都是独立候选或历史资产。
6. **PR 状态**：PR #19 CrossPlatform Draft/Open；PR #17 ZL03 A-D Draft/Open；PR #21 Rescue2 Fragment 899 Open；PR #20 Rescue2 Receive 已合并；PR #16 Rescue2 diagnostics Closed/Unmerged。
7. **绝不按 changed-file count 推断吸收量**：44 个分支中有大量历史祖先、平行分叉、已合并、测试资产和语义等价实现。只有逐项 Feature Ledger 才能决定是否吸收。

## 8. 更正记录追加

- **C-029 / P0 Primary lineage 更正**：`fix/p0-ts-net-01-primary-ingress-lease` 与 CrossPlatform 是平行分支（CrossPlatform 相对 P0 为 1896 ahead / P0 有 146 unique commits），不是 CrossPlatform 历史前驱。CrossPlatform 有相似 Admission/PathSet 语义，但 P0 独有增量仍需独立审查。
- **C-030 / R-Discovery lineage 更正**：`test/r-discovery-resource-characterization` 与 Unified Repair 分叉（Unified 相对 R-Discovery 836 ahead / R-Discovery 有 8 unique commits），不是 Unified/CrossPlatform 祖先。CrossPlatform 重实现部分 Snapshot stale/Primary mismatch 谓词，不代表继承了 R-Discovery 全部测试/提交。
- **C-031 / 44-branch inventory**：全部 44 个远端分支已按当前 69a runtime 基线重算 ahead/behind/merge-base/file count，并建立本节 BRANCH_DISPOSITION；仍有平行候选的独有测试需逐项审查，不能标记为全量完成。


---

## 10.2 已审计平行/选择性候选分支组的独有增量结论（2026-12-25）

### 10.2.1 P0 Primary Listener 分支（146 commits parallel delta；完成本轮文件/语义复核）

精确关系：
- P0 Primary source branch `fix/p0-ts-net-01-primary-ingress-lease-20261203`，HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`；TrackingService blob `42b94d5f778d8e567b11dfa28399823b935f502e`。对当前 integration：146 branch-only / 1262 integration-only，merge-base `74cce04635644a6e783254684bf1a93cfd835304`；净差异 17 files。146 是独有提交数，不是功能/文件数。
- CrossPlatform 相对 P0：1896 CrossPlatform-only / 146 P0-only，merge-base 同为 `74cce046...`；两者是平行分支，不存在祖先/后继关系。未找到以该 P0 分支为 head/base 的 PR。
- P0 TrackingService SHA `42b94d5f778d8e567b11dfa28399823b935f502e`；P0 contract test SHA `a2eb86dd14a804d4c10d04a8084828d1810f3b4d`；P0 Python core tests SHA `ae7e6b32e6a2c74771200b59c9d4de0d1f522640`。

代码语义对照：
- P0 `LanChatListenerPathAdmissionPolicy` SHA `9d2e65a9817f6c28c26ce770f9a5649935f40120` 有 7 tests；CrossPlatform 同名类 SHA `89ddeeb9d6a1517a31bde4d4ba727528f3efa3f7` 有 6 tests。CrossPlatform 更严格：所有 admission（含 API21–22 legacy fallback）都要求 usable fingerprint；P0 允许 verified legacy fallback 在 fingerprint=null 时启动。保留 CrossPlatform 严格语义，不吸收 P0 的 pathless/null-fingerprint 放宽。
- P0 `LanTransferPathSet` SHA `b88d3cda5ec5e56e764070e887b395ad98879f15`；CrossPlatform SHA `c947c3b05c82cc16bacdcc696aea1b7f0e256f86`。CrossPlatform 35 tests，支持多个 disjoint AP candidates、冲突候选局部隔离、保留有效 STA、Primary Wi-Fi Network/route fingerprint；P0 只允许一个 unrepresented candidate，候选多于一个时整体丢弃（有 STA 时保 STA）。PathSet 采用 CrossPlatform 演进版，不吸收 P0 旧实现。
- P0 `LanNetworkPathTest` no-broadcast/point-to-point-or-restricted interface 测试仅作接口分类证据，不证明所有 P2P interface 都应过滤；U17 仍需 OEM/真实接口证据。
- P0 `TrackingService.java` 相对共同祖先有 284 行级净差异。**不能再将其整体概括为“CrossPlatform 已完整覆盖”**：F46/F47 和 retry-slot 有 CrossPlatform 同类实现；但 P0 还包含 F48–F51 四项当前 integration 与 CrossPlatform 都未具备的有效修正，见下。
  - F46 Thread.start failure 有 receive-loop finally 之外的失败记账/有界 retry；F47 attachThread/startAllowed 之前发生 Path Generation handoff 时补发 event-driven restart。P0 与 CrossPlatform 都有，当前 integration 缺失；按 CrossPlatform 作为后续实现基线，保留 P0 contract 作为证据。
  - P0 retry 使用单一可替换 Runnable 槽，启动新 Listener 时取消旧 retry、onDestroy 时取消、Runnable 出队后核验自身身份；CrossPlatform 有同类实现，当前 integration 缺失。归入 F07，不重复建批。
  - **F48** P0 hotspot/tethering receiver 在完整 PathPlan 已就绪、存在 primary、但 Listener 缺失时调用一次 admission；当前 integration 与 CrossPlatform 只刷新 Path/Transfer，不会在该事件上主动唤醒缺失的 Primary。P0 是唯一已核对到的有效实现。
  - **F49** P0 的 HTTP report failure 分支只执行 remote config recovery，不触发 `triggerRescueListener()`；当前 integration 与 CrossPlatform 在 HTTP 连续失败时都会触发本地 UDP Listener restart，混淆 Internet/HTTP 与本地 LAN ingress 故障。P0 修正应选择性保留。
  - **F50** P0 在 Socket publish 后捕获 `LanChatDispatchContext` 并验证 currentness/Instance/Socket/Owner/Path Generation，再于 listener Thread 的 Runnable 内 acquire MulticastLock；该 acquire 在实际执行上发生于 `listenerThread.start()` 之后、`markReady()` 和首个 `receive()` 之前（不能仅按 lambda 源码文本位置判断执行先后）。当前 integration 则在 socket create/bind/capture 前、外层 Thread.start 前 acquire。P0 行为可作为选择性参考，但不得复制其无条件 acquire；当前 integration 的 `requiresIngressLease` guard 应保留。验收需覆盖失败 admission 零持锁、stale lease 不迟到 acquire、正常 acquire/release exactly once 与 replacement owner 隔离。
  - **F51** P0 在 finally cleanup 前读取 `stopRequestedBeforeCleanup`，再 revoke Listener Resource；普通失败才增加 RetryBackoff。当前 integration 与 CrossPlatform 先 revoke（内部 requestStop）再读 stop 状态，普通失败会被误分类为 intentional stop，失败预算不增长。P0 修正应选择性保留；还需验证 same-generation/no-replacement-owner/destroyed 三项二次门禁。
  - P0 `triggerRescueListener()` 在 complete PathPlan/no-path admission 前置检查，live listener 不安排 recurring wake；CrossPlatform 有 `canAdmitPrimaryListenerLocked()` 同类 preflight，当前 integration 缺少完整 no-path gate。不要放宽成 pathless wildcard listener。

测试去重与处置：
- P0 `tests/test_lan_p2p_core.py` 317 tests；当前 integration 同文件 319 tests；CrossPlatform 338 tests。P0 相对 CrossPlatform 有 8 个不同测试名，其中 `test_python_chat_ack_requires_verified_peer_route_in_all_services` 与 `test_fragment_ack_advances_next_window_without_retry_budget_or_fifo_lock` 在当前 integration 已存在同名测试，不能重复吸收。
- `test_python_chat_ack_requires_verified_peer_route_in_all_services`：当前三服务源码均检查 active peer route / sent endpoint route，且不使用 discovery ACK bypass；当前测试已存在，判 `ALREADY_COVERED`。
- `test_fragment_ack_advances_next_window_without_retry_budget_or_fifo_lock`：当前仍有异步 continuation、durable ACK bitmap、RejectedExecution 保留等语义，但发送窗口已演进为 `LanChatFragmentWindowBuilder` + PayloadCache，并增加 Path A→B exact-byte fallback；P0 的 `firstMissing % 8` 旧实现不可照搬。保留为行为测试思想，按当前 Builder/Path B 适配，不重复吸收旧方法。
- `test_already_running_primary_listener_does_not_schedule_recurring_wakeup`：当前 integration 已有同名测试/等价 idle blocking 约束，判 `ALREADY_COVERED`。
- `test_real_listener_retains_old_socket_until_backoff_finishes_then_rebinds`：保留为 Python ingress readiness 与 outbound send capability 分离的策略候选；不能单独由“旧 Socket 仍 open”推导 Listener 仍 ready。与 U40/F52 同批裁决。
- `test_p0_1_real_dispatcher_endpoint_overwrite_race_all_services`：测试先延迟旧 chat.message Handler，再写入较新的 HELLO，最后断言旧 Handler 覆盖新 endpoint；这个期望方向错误。应反转为旧 arrival/低证据等级事件不得覆盖更新且已验证的 HELLO。归入 U39，不吸收原断言。
- `test_p0_2_server2_health_reports_ready_during_real_listener_backoff`：原测试断言 backoff 时 `ready=true`，与 readiness 语义相反；改为 `process alive=true / UDP ingress ready=false`，并单独报告 outbound socket send capability。原断言不吸收。
- `test_p0_3_real_send_entries_use_old_socket_during_backoff`：是独立 outbound capability 策略证据，不能直接判错或照搬；只有定义 ingress Lease 已失效但旧 Socket 是否允许有限 outbound send、并保证不接收/不 ACK/不恢复旧 Listener 身份后，才适配测试。
- `test_p0_4_old_dispatcher_tasks_finish_persistence_after_listener_rebind`：保留 test-only 候选。目标是旧 ingress task 可完成 durable Inbox claim，但 retired Socket 不可发 ACK；符合 ACK 持久化权利与后续发送授权分离。当前 P0 CI 的 rescue2 子测试在 claim 阶段失败，日志明确显示测试替换的 `TimeNamespace` 缺少 `strftime`；修复 harness、动态化源端口并适配当前 Receipt/Lease API 后再执行。
- P0 独有 `tests/test_ts_net_01_primary_listener_admission_contract.py` SHA `a2eb86dd14a804d4c10d04a8084828d1810f3b4d` 共 12 项静态源码契约测试；本次 P0 validate-python 日志中这 12 项全部通过。它们证明代码结构满足契约，不代替 Android 编译、Robolectric、双 AVD 或 OEM 真机验收。

P0 精确 CI 结论：
- P0 HEAD `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` / Run `47493794802`：6 checks success、`validate-python` 失败、Android Build skipped；共运行 629 tests，4 failures、1 skipped。
- 4 个失败为 P0_1 三服务子场景均在 claim marker 等待阶段超时，以及 P0_4 rescue2 子场景在 claim 阶段失败；该子场景日志明确为测试 monkeypatch 的 `TimeNamespace.strftime` 缺失。P0_1 失败发生在最终 endpoint-precedence assertion 前，不能作为生产代码行为结论。
- P0_2 与 P0_3 原测试通过，但其 ready=true / 旧 Socket 继续 send 的策略预期尚未获设计批准。
- Android Build 被跳过，因此 P0 Java runtime 和 Java tests 没有由该 Run 验证。P0 static contract green ≠ Android build/test green。

P0 最终处置（修正旧结论）：
- Runtime：`NO_P0_BRANCH_MERGE / SELECTIVE_RUNTIME_CANDIDATE`。PathSet/AdmissionPolicy 采用 CrossPlatform 更严格演进语义；F46/F47/F07 以 CrossPlatform 为候选基线；F48/F49/F50/F51 从 P0 提取行为与契约，逐项适配当前 integration，不复制整个 TrackingService。
- Tests：`SELECTIVE_TEST_ONLY`。保留反转后的 U39、修正后的 U40/F52、F52 send-capability policy、P0_4 durable persistence；旧 Socket 测试需先定策略；Fragment continuation 测试按当前 Builder 重写。
- 不把 P0 作为 CrossPlatform 历史前驱；保留平行候选关系。

### 10.2.2 R-Discovery 分支（8 commits parallel delta；完成本轮文件/语义复核）

精确关系：
- Branch `test/r-discovery-resource-characterization-20261210` HEAD `9ad1fa201d3cc84f9fd093b0b346d1fe80ee52d7`；相对 Unified Repair `81404edc6b0be905a943d72bed38e48c9823b9c0`：8 branch-only / 836 Unified-only，merge-base `84bb5b17a482f31ac004af7833b4e6bb2554f8ce`，7 changed paths。
- 相对当前 integration：210 branch-only / 773 integration-only，merge-base `3f48995e857212dd42b94063f9e2e398511f8161`，27 changed paths。相对 CrossPlatform 也非祖先/后继；属于平行候选。
- 8 个独有提交：`42ab0c9cc6c9` exact listener fingerprint fix；`b491c5723ff3` consistency tests；`0a825a4b39ca`、`e29b1957aada`、`619815c3d153` audit/governance docs；`2cb98423bd6d` predicate tests；`9b001fb6bd68` snapshot-only rebind fix；`9ad1fa201d3c` snapshot-only rebind tests。
- 7 个 net changed paths：`LanChatListenerPathFingerprintPolicy.java`、`TrackingService.java`、对应 Policy/PathPlan 两个 test files、`GOVERNANCE_MASTER.md`、`LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md`、`R_DISCOVERY_RESOURCE_AUDIT_2026-12-10.md`。无独立 Python/runtime 服务改动。
- PR #8（head 曾指向中间 commit `619815c3...`）已 Closed/Unmerged；final branch head 之后还有测试/实现提交；当前没有可合并 PR。

代码差异与 CrossPlatform 等价实现：
- R-Discovery Policy SHA `5b39b3bd0f2538481b4ede2c9262c3b49962c3d2` 增加 `requiresSnapshotRebind(hasActiveListener, pathGenerationCurrent, activeFingerprint, currentFingerprint)`。
- R-Discovery TrackingService SHA `50d2048e2dc1c560ff2ee79573d6cc05b1a0a17c` 做两项实质修复：
  1. active primary Listener fingerprint 与当前 Lifecycle Snapshot fingerprint 不同，即使 Path Generation 仍 current，也要撤销/重建该具体 Listener Lease/Owner/Socket；
  2. 有 plannedPrimaryPath 时，Listener Lease 使用 `plannedPrimaryPath.snapshotFingerprint()`，不能使用 `wifiLanFingerprint` 这种 transport-change digest 充当授权凭据。
- CrossPlatform 并非只“类名相似”，它已把这两项语义重构到 `LanChatListenerPathPlan`：
  - `primaryListenerFingerprint(plannedPrimaryPath, legacyTransportFingerprint)`；
  - `primaryListenerSnapshotIsStale(active, currentSnapshot)`；
  - `primaryListenerPathDiffersFromPlan(active, plan)`；
  - CrossPlatform TrackingService 实际调用这些方法，检测 Snapshot stale 和 Primary role mismatch 并重启资源。
- CrossPlatform PathPlan SHA `0da63fc52939267cf20943be4c23c064193314f9`；TrackingService SHA `8aeaad3e948101b33b96a433397d3ed4d30f9d61`。CrossPlatform 将 R 的单一 Snapshot stale predicate 扩展为 Snapshot stale + selected Primary role mismatch + plan instance token 等统一协调。
- 当前 integration PathPlan SHA `f7c11bd85cc537f153b96ada26b504aceee6c018`，TrackingService SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`：没有上述三个 PathPlan helper，也没有 `activePrimarySnapshotStale` / `primary-path-snapshot-changed` 决策；startRescueListener 未使用 `primaryListenerFingerprint`。因此这不是“当前主线已吸收”，而是“CrossPlatform 候选已实现、当前 integration 尚缺”。
- R-Discovery `LanPathLifecycle.java` SHA `4aaecbc6948e56a11ed1954addeb3e48f97971f5`、Owner SHA `5ab293933aad8bab9ec5933c6ad260bbb0c5b5e9`、DispatchContext SHA `817381be7232517b1ae14ea9023435533e969898` 与 CrossPlatform 对应文件 Blob 相同；当前 integration 仍有不同实现，需按 F03 选择性吸收 CrossPlatform 完整 Snapshot/Dispatch Gate，而非重复拿 R-Discovery 旧文件。

测试逐项去重：
- R-Discovery `LanChatListenerPathFingerprintPolicyTest` SHA `585cceedc3304578408e213589cc85c16a9f0975`：6 tests；新增 snapshot rebind/unchanged snapshot/no listener/retired generation 四项。
- R-Discovery `LanChatListenerPathPlanTest` SHA `73f0e2997262ee37c3ee0a1ad1d25b593c518ad0`：10 tests；新增 exact Lifecycle fingerprint、Snapshot-only replacement、Secondary Snapshot isolation 三项。
- CrossPlatform `LanChatListenerPathPlanTest` SHA `3c72a9892114d6f4d5078017fe1a469af0e0c858`：16 tests，包含 R 的全部 10 个测试意图/名称，并额外覆盖 transport digest 与授权 fingerprint 区分、生产 Snapshot stale 决策、Primary switch、same-subnet 多 Network、secondary retention。
- CrossPlatform Policy test SHA `ca0e9dc527c27f636efed3286d6db242068d6347` 保留 sentinel/ingress lease tests；Snapshot predicate 已移到 PathPlan，避免双重状态 helper。R 的新增测试无需整文件吸收。
- 当前 integration PathPlan test SHA `4ed8597e3e48e4958493836d907f5be7d5adb71a` 没有 Snapshot-only/lease fingerprint 相关测试；这些测试仅在 CrossPlatform 候选中。

CI 证据：
- R-Discovery final HEAD `9ad1fa201d3cc84f9fd093b0b346d1fe80ee52d7`、核心 fix `9b001fb6bd687dcb43be576193c3397c8701ed6d`、`42ab0c9cc6c9` 均无 Check Runs。
- 早期 ancestor `6389c6c4e5e5361a47f7b034e438ebd59d09aefa` Run #3030 有 8/8 success，但 final R-Discovery HEAD 比它多 12 commits，不能把该 Run 标成 final HEAD CI。
- CrossPlatform 等价/演进源码 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe` 有 10 successful、1 skipped（Android Build）；证明候选 Java tests/源码在 CI 中执行，但不构成 Android APK/Java Build 证据。

R-Discovery 最终处置：
- Branch：`PARALLEL_AUDIT_COMPLETE / NO_DIRECT_ABSORPTION`；不合并整分支。
- Runtime：`REIMPLEMENTED_IN_CROSSPLATFORM_CANDIDATE`；优先按 CrossPlatform PathPlan + TrackingService 实现和测试，不再重复吸收 R 的旧 helper。
- Current integration：仍是 F03/F04 高优先级缺口；CrossPlatform 不是生产权威分支，仍须经过统一吸收批次和 CI/AVD/设备验收。
- Tests：`COVERED_BY_CROSSPLATFORM_CANDIDATE`；不重复搬运 R 的 6+10 测试，最终吸收时确认 CrossPlatform 16 PathPlan tests 全部进入候选集并在精确 SHA 通过。


### 10.2.3 Fragment Build Observability 分支（16 commits / 4 net changed paths；完成本轮源码审计）

精确关系与 CI：
- Branch `test/fragment-build-observability-20261222` HEAD `0acdc263e3cab423dc3a4400c909a5f868e33bf6`；相对 CrossPlatform `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`：16 branch-only / 99 CrossPlatform-only，merge-base `6bd346eb9cbd642e920212b5c62a048d19ce18f4`，4 net changed paths。
- 16 commits：fragment build timing、timing tests、branch CI enable/restore、diagnostic guard tests、per-build CPU WakeLock、WakeLock lifecycle tests、minSdk21 compatibility、concurrency/failure test fixes。
- 4 paths：`.github/workflows/build.yml`（+2/-1）、新增 `LanChatBuildWakeLockGuard.java`、`TrackingService.java`（+122/-18）、新增 `FragmentBuildTimingTest.java`。
- Final HEAD Run `51036379229`：10/10 checks success，包含 Android `build`、Python、Windows/Linux simulators、Rescue2、Windows socket binding、Armbian package。该 Run 是最终 HEAD 精确 SHA 的完整成功证据。
- Workflow diff 仅把该实验分支加入 branch filter，并在 detect-android-changes 中强制 build；这是候选分支的 CI enablement，不应把该 branch name 过滤条件带入生产 workflow。
- 未找到关联 PR。该分支相对当前 integration 是旧基线分叉（1324 ahead / 837 behind），不能直接 merge。

源码行为：
- Guard SHA `3e4aa30caa7c72f50ac5a0e904a046ee402509e8`：每次调用创建独立 PARTIAL_WAKE_LOCK，reference-counted=false，60s timeout；Operation 成功/异常均 finally release；factory/acquire/release/diagnostic 异常被隔离，不阻断 Fragment build。
- TrackingService SHA `cdcee2df51375d62013422e9a3e00c5538b250b0`：计时记录 elapsedRealtime、uptimeMillis、current-thread CPU nanos、线程名/ID、前后 PowerManager 状态；成功/失败均记录 Fragment build event。
- Timing 公式：threadCpuMs = CPU counter delta；sleepApproxMs = elapsed - uptime（近似设备 deep-sleep 时间，不是线程 sleep）；awakeNonCurrentThreadMs = uptime - current-thread CPU（近似当前线程未运行时间，不等于其他线程 CPU 精确用量）。字段名称/说明应保持“approximate”，不可当作精确功耗或 CPU attribution。
- **WakeLock 使用范围过宽**：`sendLocalUdpMessage()` 每条消息在 durable enqueue 前都会调用 `buildAuthenticatedLanChatFragmentPacketsWithDiagnostics(..., "enqueue-validation")`；该方法无论最终是单包还是多片，都会先获取 WakeLock。因此不是“仅长消息/实际重分片时才获取”，而是每条出站消息预检都获取一次。其他调用点还包括 broadcast/target prebuild（大包路径）和 ACK-window continuation（每次 continuation 重新 build 时）。
- **Power telemetry 不能证明该局部 WakeLock 状态**：`buildLanPowerDiagnosticSnapshot()` 中的 `cpuWakeLockHeld` 读取 TrackingService 的成员 `wakeLock`，不是 `LanChatBuildWakeLockGuard` 此次创建的局部 WakeLock；所以 powerStart/powerEnd 的该字段不能用来判断本次 Fragment-build WakeLock 是否 held。应增加明确的 per-build lock state/diagnostic，或去掉误导字段。
- 60s 是硬上限而不是正常持锁时长；finally 会在 build 返回后及时释放。Guard 对异常/并发隔离设计合理，但没有真实 Android PowerManager 生命周期测试或电量测量。
- 当前 integration TrackingService SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9` 没有 Guard、Timing helper 或该 build wrapper；当前使用 `LanChatFragmentPayloadCache` + `LanChatFragmentWindowBuilder`，而候选每次 continuation 会重新构建完整 packet list。不能把候选 TrackingService 方法直接复制到当前架构。
- Candidate `FragmentBuildTimingTest` SHA `c7b853247e51b73dad2b8380f7c5ee83df1f28b8` 共 12 tests：CPU/sleep/awake timing、无效/倒退 counter、异常 power snapshot、log contract、成功/失败 acquire-release、acquire failure、并发独立 lock、timeout 后不 double-release、missing lock/diagnostic failure。全部为 JVM fake lock/计算测试；不覆盖真实 PowerManager、API21/30/35、OEM Doze、电池消耗或发送延迟。
- Candidate branch 的 Android Build 成功，证明编译/单元测试可通过；不证明 WakeLock 具有净收益。

最终处置：
- Timing/diagnostic：`SELECTIVE_DIAGNOSTIC_CANDIDATE`。若吸收，应把 timing helper 与当前 `LanP2pFragments.PreparedMessage` / PayloadCache / WindowBuilder 接口对接；日志需考虑采样/限频，避免每个 ACK continuation 高频记录。保留 elapsed/uptime/thread CPU 三种不同维度，但把 sleep/awake 指标标为近似值。
- WakeLock runtime：`DEFERRED_PENDING_MEASURED_BENEFIT`。当前“每条消息预检都获取”不符合近零空闲能耗/最小额外开销原则；在证明 screen-off/Doze 下 Fragment build 确有 suspend/延迟问题之前，不吸收该策略。若有证据，再评估只在真实多片构建且超过阈值时 acquire，缩短 timeout，并保持 per-invocation独立锁/异常隔离。
- 验收门槛：API21/30/35 真机或等效 Android runtime；单片预检不持锁；多片 build 的 acquire/release 成对；异常/Service destroy/并发无泄漏；屏幕亮/灭、Doze、battery optimization 下的构建时延、消息到达时延和增量电量对照；当前 PayloadCache 命中时不重复创建/持锁。
- 不吸收 TrackingService 整文件，不合并该分支，不把 branch-specific workflow filter 带入生产。

### 10.2.4 Build Identity / package / Header Tool / ADB 工作线（最终树审计完成）

分支关系：
- `fix/source-identity-header-safety-20261213` HEAD `6a927db839ac344a77f39b84e5241a68294ed364` 是 `fix/rs-ch-minimal-packages-20261213` HEAD `6e5284898c7672e29bb70506da78d030725d33b6` 的祖先；RS/CH final 比 Header predecessor 多 45 commits、0 behind。按一条逻辑工作线审查，Header branch 不单独合并。
- Header predecessor 相对 CrossPlatform：69 ahead / 611 behind，merge-base `909f454d02095236f4b276ae276db234464d4dbd`，21 changed paths。RS/CH final 相对 CrossPlatform：114 ahead / 611 behind，同一 merge-base，24 changed paths。与当前 integration 分别 865/839、910/839 ahead/behind，merge-base `3f48995e...`；不适合直接 merge。
- Header predecessor CI Run `49085054851`：10/10 success，包含 Android Build。RS/CH final CI Run `49317220470`：10 executed checks success、Android Build skipped；final 45 commits 未改 Android source paths，因此 Header SHA 的 Android Build 对该 Android tree 等价，但不是 RS final exact-SHA Build。两个分支均无关联 PR。

Build Identity：
- 当前 integration `BuildInfo.java` 只有 BUILD_VERSION/COMPONENT/PROTOCOL_VERSION；没有 GIT_COMMIT、BUILD_DIRTY、BUILD_TIME_GMT8、CONFIG_FINGERPRINT。当前三 Python services 无 `build_identity.py` import/identity startup event；仓库无 build_identity.py、Python package tools。
- Candidate Android BuildInfo/Gradle 注入 Git commit、dirty、GMT+8 build time 和 config fingerprint；Python SV/RS/CH 使用独立 BUILD_VERSION，共享同一次源码 commit/time/dirty，服务启动时输出 identity fields。
- Android `CONFIG_FINGERPRINT` 仅对 `applicationId|minSdk|targetSdk|includeDiagnostics|protocol-v2` 做 SHA-256，不是完整 source/dependency/build configuration fingerprint；命名和文档应明确它是 selected-config fingerprint。
- Python `build_identity.py` SHA `56c5a3b9f76d` reader 检查 schema、commit、GMT+8 time、dirty flag、当前 component BUILD_VERSION 和当前 component source SHA；missing/mismatch 返回 unavailable/invalid，不从环境变量拼凑身份。它**没有**验证 `lan_p2p_core.py`、`lan_p2p_network_paths.py`、`build_identity.py` 等共享 runtime dependency bytes。
- Generator SHA `aaa39c110a2d` 计算 SV/RS/CH 三个 service script hash、commit/time/dirty；不生成 dependency closure hashes。Package manifests 虽然列出 runtime_files SHA256，但运行时 reader 不检查这些字段；因此 `build_identity_status=verified` 只能解释为 component source verified，不是 package/runtime dependency closure verified。
- Generator `write_build_identity()` 对 output_path 调用 Path.resolve 后写入；若 `build_identity.json` 本身是 symlink，可能跟随到 root 外写入。Package builders 对 runtime path 只用 `is_file()/read_bytes()`，会跟随 symlink；需要 root containment + symlink rejection。
- Build identity 是 provenance metadata，不是数字签名；SHA256SUMS/sidecar 能检测意外损坏，但不能单独证明包来自可信发布者。

SV/RS/CH 与 Armbian minimal packages：
- RS/CH package builder SHA `7349860b8258`，SV/Armbian package builder SHA `a4920bb33172`。RS 包含 rescue2.py + build_identity.py + lan_p2p_core.py + lan_p2p_network_paths.py；CH 包含 chat.py + 同三共享文件。SV 包含 server2.py + 同三共享文件 + requirements-lan-p2p.txt + read-only preflight tool。均生成 build_identity.json、README、manifest、SHA256SUMS 和 ZIP sidecar SHA256；固定 ZIP 时间戳，可复现。
- 包明确不包含 SQLite DB、日志、uploads、credentials、systemd unit；RS 不含 `rescue2_admin_identity.py`/cryptography，Windows DPAPI administrator identity 功能在该 minimal package 中不可用；psutil 不随包携带，缺失时接口枚举/定向广播能力降低；CH 独立运行需 `DF_CHAT_MODE=standalone`。这些限制在 README 中已披露。
- `test_python_component_package.py` 3 tests 检查 RS/CH exact file closure、组件身份、SHA256SUMS、可复现 ZIP、未知组件/缺文件/无 BUILD_VERSION；`test_server2_deploy_package.py` 2 tests 检查 SV package 内容/身份与可复现性。
- `tools/test_rs_ch_isolated_startup.py` 在独立临时目录/DB/端口启动 RS 与 CH，检查 ready、build_identity_status=verified、DB/log 创建、SIGTERM 停止和端口释放；不验证真实 peer challenge/message/ACK，也不检查 SQLite integrity。free port socket 在启动子进程前关闭，有小 TOCTOU；测试工具直接 `zipfile.extractall`，未对输入 archive 做 path containment。
- Armbian package 的 SHA256SUMS 覆盖 runtime files/preflight/build_identity.json/build_identity.py，但不含 manifest.json/README；外部 ZIP sidecar SHA 覆盖整包，但内部清单不完整。
- 当前 integration 的 `app/build.gradle` 已有 `includeDiagnostics`、diagnostics source exclude 和 `assembleRelease -PincludeDiagnostics=false` 支持；当前 workflow 也已执行 slim release build。该能力不是这条 branch 新增，不要重复吸收。候选分支额外把 Git identity 绑定到 Debug/Slim APK SHA 和构建 metadata，可选择性审查。

Header Tool Safety：
- 当前 integration `unify_headers.py` SHA `14aea535cce5`：默认执行批量写入；restore 接受 basename 并遍历备份目录，可能命中多个文件；写入前只做较弱备份处理。
- Candidate `unify_headers.py` SHA `1a197616f142`：默认只读 AUDIT；dry-run/apply 互斥；apply 要求 build-batch + 每文件 change-manifest；路径拒绝绝对路径/..；目标路径做 realpath containment；manifest 拒绝重复键/未知目标/非 GMT+8；先完成 preflight 与备份，再 atomic replace；restore 要精确 repo-relative path。
- Candidate 12 tests 覆盖 LF/CRLF、相对路径、精确 restore、dry-run 不写、备份冲突阻止批次、默认只读、显式 manifest、GMT+8、只更新选择文件和 history parse。
- **仍未达到可安全 apply**：apply 创建 `.header_backup` 时没有验证 backup root/父目录不是 symlink；restore 先把 backup root realpath 当作信任边界，没有验证其仍位于 repo root，因此 symlinked backup root 可把备份读写导向 root 外。多文件写入若中途失败，代码直接退出，不自动回滚已写入的前序文件；只留下备份供人工恢复。缺 symlink backup root、mid-write fault/rollback tests。应保留候选安全改进，但修完后再启用 apply。

Rescue2 ADB batch（与 Build Identity/Package 分离）：
- RS final branch 的 `rescue2.py` SHA `3ba7bdf8510e` 新增多设备选择、最多 8 worker 并发、逐设备结果、唯一 artifact 名、APK 安装/权限/截图/录屏/日志/系统信息等操作；26 tests 覆盖选择/取消/设备隔离/部分成功/清理/显式清除数据和签名冲突卸载确认。强制停止、清数据、签名冲突卸载均有显式用户确认；未确认时不自动卸载/清数据。
- **安全阻断**：`download_and_install_apk()` 仅用 `"github" in url.lower()` 判断是否提示 GitHub Token，然后把 Bearer token 放入任意输入 URL 的 Authorization header；攻击者可让用户输入 `https://evil.example/path/github/file.apk`，令 token 发往非 GitHub host。未验证 HTTPS scheme/hostname/redirect target。另下载和 ZIP 解压无总字节/展开字节/文件数上限；`_safe_extract_zip` 只防路径穿越，不防 ZIP bomb。26 tests 未覆盖 token host/redirect 和 ZIP bomb。
- 该 ADB console 是独立用户功能，不是 minimal package 必需内容；不与 Build Identity 一起吸收。需先修 token host allowlist/redirect auth stripping、bounded streaming download/zip expansion，再单独用户批准。

最终处置：
- Build Identity：`SELECTIVE_PROVENANCE_CANDIDATE`；先补 runtime dependency closure/symlink integrity，再进入统一吸收批次。
- SV/RS/CH packages：`SELECTIVE_PACKAGE_CANDIDATE`；包边界与隔离启动有价值，补完整运行时哈希校验、symlink rejection、message-flow/DB integrity tests。
- Header Tool：`SECURITY_HARDENING_CANDIDATE / NOT_READY_TO_APPLY`；先修 backup root symlink 与 mid-batch rollback。
- ADB batch：`SEPARATE_OPTIONAL_FEATURE / SECURITY_FIX_REQUIRED`；token leak/ZIP resource caps 修复并单独批准前不吸收。
- 整条分支：`NO_BRANCH_MERGE`；不把 TrackingService、rescue2.py 或 build.yml 整文件覆盖到当前 integration。




### 10.2.5 Rescue2 Fragment Diagnostics / fault-test branch（完成最终树与测试 Blob 审计）

分支关系与 CI：
- Branch `test/rescue2-fragment-diagnostics-20261222` HEAD `a9f2658d8d97df2260a9ef65907be15e0d91f212`；相对当前 integration 29 branch-only / 606 integration-only，merge-base `9d2a27c068e888d2a39b80596b9c784640a17e1e`，11 changed paths。它不是 INIT-04 后代；PR #16 Closed/Unmerged。
- Final HEAD Run `51054382293` conclusion success：7 checks success，Android Build skipped（Python-only change）。
- 这条 branch 不需要 merge，也不需要 cherry-pick；以下核验显示其运行时/测试/文档资产已分别进入当前 integration 或生产权威文档。

Runtime source dedupe：
- Branch `rescue2.py` 的 23 个 fragment/ACK/reassembly event names 在当前 integration `rescue2.py` SHA `018cb187a811c0ffe89ed58e1fec23bf09648ed4` 全部存在；`_diag_event`、reason classifier、rotating logger、source endpoint/peer/message fields 也已存在。
- Branch `lan_p2p_core.py` 的 `chat_fragment_rejection_reason()` 和 `store_incoming_chat_fragment(..., diagnostic_callback=...)` 在当前 integration core SHA `0d947c83e3eb334c735b4c14506799d3bf06334d` 已存在。当前 handler 对 callback failure 也做隔离。
- 不复制 `rescue2.py` 或 `lan_p2p_core.py`，避免覆盖当前 U39 endpoint ordering、Recovery、ACK 和最新 listener 行为。

测试 Blob 核验：
- 以下五个新增测试文件在 branch 与当前 integration 的 Blob SHA **完全一致**，所有 9 个 test methods 已经在当前主线，不是待吸收资产：
  - `tests/test_rescue2_fragment_fault_injection.py` — `b5b56144e2b7ec15de4c109b1866e98a600dd952`（2 tests：378-fragment fault/ACK loss、899-byte auth rejection）。
  - `tests/test_rescue2_real_udp_fragments.py` — `d3b28e1d0b64ed527d3444fe0e83f4a5e2d98288`（1 test：378 fragments real UDP/retransmission/final ACK loss）。
  - `tests/test_rescue2_udp_receiver_process_restart.py` — `7be663759f4409b649512cb6684801bb800ee2f9`（1 test：receiver process restart resumes partial fragments）。
  - `tests/test_rescue2_udp_queue_overflow.py` — `9ee38863820003c313a8c60a9bd9889e4d8ebc3c`（1 test：real listener message queue overflow + same-ID retry）。
  - `tests/test_rescue2_dispatcher_restart.py` — `cde4ad63cdb61439a040f0bedd99b1e89f46e614`（4 tests：two independent bounded lanes, worker exception continuation, dispatcher restart/final ACK）。
- Branch `tests/test_lan_p2p_core.py` has 315 tests; current has 319. The two branch-only diagnostic reason tests were moved to current `tests/test_lan_p2p_fragment_diagnostics.py` SHA `2536e80c20c6f399149e1ec03b91c46f72d9ad3c` under names `test_rejection_reason_classifies_metadata_encoding_and_length` and `test_storage_rejection_callback_reports_stable_reasons` with equivalent assertions. The third branch-only worst-case preflight assertion is superseded by current `test_android_and_python_share_peer_budget_while_ui_uses_cheap_body_admission`.
- Branch `tests/test_rescue2_udp_listener_integration.py` 378-fragment/899-byte listener test is present in current under same test name; current version adds decoder rejection reason coverage. PR #21 separately adds the missing 899-byte chat.fragment variant (F61).
- Therefore all branch test intents are already represented in current integration. No F58 test-only candidates remain.

Documentation dedupe:
- Branch governance/workstream/roadmap/asset/events, ZTE issue register, ZL-03/ZL-05B audit/review, standards and knowledge docs are present in production authoritative branch `feature/lan-p2p-v2-only` at identical or newer versions. No docs absorption.

Current runtime risk (not a branch delta):
- `_DIAG_LOGGER` uses synchronous `RotatingFileHandler`, bounded at 4 MiB × 4 backups. `chat_fragment_store_result` is logged before Fragment ACK; disk I/O can delay ACK, occupy message worker and contribute to bounded queue pressure.
- Fields include peer_id, message_id, source_ip, source_port and fragment_index. Sanitizer filters secret/token/password/body/content/payload/raw/auth keys but does not redact Peer/Message IDs or endpoint IP/port. No message body is logged. If exported, add redaction and consent.
- Current tests prove rotating-file bounds but do not measure diagnostics-on/off ACK latency or redaction. Keep F59/G-M24 as current runtime risk; it is not a reason to absorb this branch.

Final disposition:
- Runtime: `ALREADY_INTEGRATED / NO_RUNTIME_ABSORPTION`.
- Tests: `ALL_PRESENT_IN_CURRENT_INTEGRATION / NO_TEST_ABSORPTION` (five exact Blob files + two moved diagnostic tests + one superseded preflight assertion).
- Docs: `ALREADY_PRESENT_IN_PRODUCTION_AUTHORITY / NO_DOC_ABSORPTION`.
- Whole branch: `NO_BRANCH_MERGE`; PR #16 remains Closed/Unmerged. Do not copy tests or overwrite current service files.


### 10.2.6 ZL03 Batch A parallel branch（完成最终树与文档审计）

分支关系与 CI：
- `test/zl03-batch-a-20261223` HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`；相对当前 integration 180 ahead / 584 behind，merge-base `6d48010604b84ab0e2e235f703e82c1efdaed69c`，34 changed paths。相对 `integration/zl03-a-d-20261223` 51 ahead / 70 behind，merge-base `99b4010e7b07d2082f4c24118481275a160a815b`，16 changed paths；它是平行线，不是 ZL03 A–D 的直接前驱/后继。
- Final HEAD Run `51261595705`：8/8 checks success，包含 Android Build。无关联 PR。
- `integration/zl03-a-d-20261223` head `5cadabf54fd4` 已是当前 integration 祖先；PR #17 不需要 merge。该 Batch A branch 不应因名字相同而被当作待合并 A 批次。

Runtime code 与测试覆盖：
- Branch 的 7 个 Java runtime paths（LanChatRetryPolicy、LanChatStore、LanChatTargetBuildAdmission、LanP2pFragments、LanP2pProtocol、TrackingService）在当前 integration 均有同名且更新的实现；Blob SHA 分别不同，当前版本包含更多 route snapshot/Lease/Owner/Generation/DispatchGate 语义。当前 `TrackingService.resolveLanChatTargetRoutes()` 只把 current binding 或 fresh verified peer route 放入 candidate snapshot；`LanChatTargetBuildAdmission.buildEligibleTargets()` 使用该 snapshot，后续仍通过 RouteBinding/Dispatch gate 复核，不接受任意未验证 endpoint。
- Current `LanChatTargetBuildAdmission.java` SHA `32e1424478bf`，`LanChatRetryPolicy.java` SHA `a910099952ff`，`LanChatStore.java` SHA `615a6415b1be`。当前 policy 的 `targetBuildAdmissionMirrorsTransactionalRetryRules` 已覆盖 changed verified endpoint bypass same-endpoint cooldown 且不重置 retry budget；branch `changedVerifiedEndpointCanBypassSameEndpointCooldownWithoutResettingBudget` 不再是缺口。
- Branch `TrackingServiceLanFallbackIntegrationTest` 5 tests，current file SHA `cd8c8a2000c4` 有 13 tests，包含 mixed ACK/backoff peers、long fragment window Path A→B fallback、exact datagram bytes 等更完整测试。Branch 的 5 个测试意图均被 current 测试覆盖/扩展；不复制旧测试文件。
- Branch `TrackingServiceNetworkCallbackRegistrationRollbackTest` 的测试方法集合与 current 相同。
- Branch `LanP2pProtocolAdmissionTest` 4 tests，current 6 tests（包含额外 sender/target identity budget）；`LanP2pFragmentsTest` branch 5、current 7；`LanChatRetryPolicyTest` branch 7、current 9；均由 current 版本覆盖。
- Branch `LanChatTargetBuildAdmissionTest` 的 changed endpoint case 已由 current `LanChatRetryPolicyTest.targetBuildAdmissionMirrorsTransactionalRetryRules` 覆盖。
- Branch `tests/test_lan_chat_delivery_ui.py` 旧的“UI admission 做 Fragment framing preflight”语义已被 current 的 cheap UTF-8 body admission 取代，避免 UI 做昂贵 packet build；不吸收旧断言。Ingress ownership contract test 方法相同。Python core test branch-only assertions也被 current peer-budget/cheap-admission版本覆盖。
- Branch `LanChatStorePersistenceTest` 37 tests，current 43 tests；唯一未在 current 同名/其他当前测试中找到等价覆盖的是 `ackBetweenBuildAdmissionAndAttemptReservationRejectsNewDispatch`。Current `LanChatTargetDispatchGateTest.committedAckBeforeDispatchPreventsDatagramInsideSharedTargetGate` 覆盖 ACK 在发送前阻止数据报，current Store test `ackCommittedAfterAttemptReservationMayStillAllowAlreadyReservedDatagram` 覆盖 ACK 在 reservation 后不撤销已预留发送；但缺少两者之间的精确交错测试。保留 F60 test-only 候选：ACK 在 build admission 后、attempt reservation 前提交时，reservation 必须失败、attempt_count 保持 0、dispatch count 为 0。
- Branch 的 `.github/workflows/build.yml` 改动仅是分支/验证触发配置，不应把 test branch filter 合入正式 workflow。

文档增量去重：
- Branch 的 17 个 docs paths 在 production authoritative branch `feature/lan-p2p-v2-only` 均已有对应资产；多数 production Blob 与 branch 不同且更长/更新，或完全相同。包括 GOVERNANCE_MASTER、WORKSTREAM_REGISTER、PROJECT_ROADMAP、ENGINEERING_ASSET_REGISTRY、GOVERNANCE_EVENTS、ZTE issue register、ZL-03 resource admission audit、ZL-05B-12 acceptance review、五份 engineering standards 和五份 knowledge docs。
- `EXPERIENCE_LEARNING_PREVENTION_STANDARD`、`ISSUE_REPAIR_ACCEPTANCE_STANDARD`、`TEST_EVIDENCE_LEVELS`、knowledge FIELD_COMPATIBILITY、ZL-05B-12 acceptance review 等 exact same Blob；`BRANCH_LIFECYCLE_STANDARD`、`SOURCE_AUDIT_COVERAGE_STANDARD`、GOVERNANCE/WORKSTREAM/ROADMAP/ASSET/EVENTS/ZTE/ZL03 audit/knowledge DESIGN_RULES/FAILURE_PATTERNS/REJECTED_APPROACHES/TEST_PATTERNS 均已有生产分支更新版本。无需从 test branch 复制文档，也不覆盖生产权威文件。

最终处置：
- Runtime code: `ALREADY_SUPERSEDED_BY_CURRENT_INTEGRATION / NO_ABSORPTION`。
- Docs: `ALREADY_PRESENT_IN_PRODUCTION_AUTHORITY / NO_DOC_ABSORPTION`。
- Tests: `SELECTIVE_TEST_ONLY`，只保留 F60 的 ACK-after-build/before-reservation Store race regression。
- Whole branch: `NO_BRANCH_MERGE`；不 cherry-pick 180 commits，不合并 branch，不覆盖 TrackingService/Store/Protocol/Fragments 或生产文档。


### 10.2.7 PR #21 — exact 899-byte chat.fragment regression（PR 级审计完成）

PR/分支与基线：
- PR #21 `integration/rescue2-fragment-899-regression-20261225` head `bed89f22bcc81a6adc2afbd64d3766f8c92dd866`，base snapshot `69a035faad62d96dd06499d46d29d7de0b2d80d0`；Open、非 Draft、未合并，GitHub mergeable=true。相对 base 1 commit ahead / 0 behind，2 files changed：`.github/workflows/build.yml` +1、`tests/test_rescue2_udp_listener_integration.py` +35/-4。
- PR exact head Run `51759581004`：10/10 checks success，包含 build、validate-python、Windows/Linux simulator、E4 dual-AVD direct UDP topology smoke、E4 Debug process/SQLite isolation、Windows socket binding。
- 当前 integration HEAD `bac503c216f89ef9a620dee41149ad8e702af45b` 相对 PR base 69a 有 81 commits ahead / 0 behind；compare 只有 3 个 docs paths changed（累计审计恢复文档、累计台账、PR19 selective audit 文档），无 runtime/test/workflow changes。因此 PR base 虽旧，测试 patch 与当前主线仍可应用；GitHub 标记 mergeable=true。

测试增量：
- 当前 integration test 已有 899-byte `chat.message` 成功、同长度 bad-HMAC `chat.message` 拒绝，以及拒绝后继续成功处理下一条合法 fragment。
- PR #21 把 bad-HMAC 测试对象从 valid 899-byte chat.message 改为 valid 899-byte `chat.fragment`；新建 300-byte fragment body，通过 display_name padding 生成恰好 899 bytes 的合法编码包，断言收到 `chat.fragment.ack` 和最终 `chat.ack`；随后同样长度的 HMAC-invalid fragment 应在 dispatcher 前被拒绝，并确认 Listener 仍可处理后续合法 fragment。
- 这补上了当前缺失的“899-byte chat.fragment 类型路径”测试；当前 `MAX_DATAGRAM_BYTES=1200`，所以 899 是特定历史回归 wire size，不是协议最大 datagram limit。

需要的小幅测试强化：
- 当前 PR 测试把 invalid HMAC packet 复制自刚刚成功处理的 valid fragment，因此沿用同一 message_id；它断言拒绝诊断事件，但没有直接断言 invalid packet 不产生 ACK，也无法用 Inbox 查询证明 invalid packet 没有新建记录（因为同 ID 已有 valid row）。
- 建议在最终吸收前将 invalid fragment 改用同长度但唯一的 message_id，并显式断言：限定时间内没有 fragment/message ACK；该 invalid message_id 没有 Inbox row；紧接着的 post-reject valid fragment仍成功 ACK/持久化。此项列 G-M26，属于测试加强，不阻断当前 PR 的主要价值。
- Test harness 复用固定 sender source port 8887，receiver ephemeral port 通过 probe bind 后 close 再由 Listener bind，存在小 TOCTOU；这是现有测试 harness 的继承风险，不是本 PR 新增 runtime 风险。

Workflow 变更：
- `.github/workflows/build.yml` 只增加 PR 专属 branch name 到触发过滤列表；它是让该测试分支运行 CI 的配置，不是产品功能。统一吸收时不带入这条 branch-specific trigger。

最终处置：
- `TEST_ONLY_SELECTIVE_CANDIDATE / CI_GREEN / AWAIT_USER_APPROVAL`。
- 只保留 `tests/test_rescue2_udp_listener_integration.py` 的 899-byte chat.fragment 增量；不吸收 branch-specific workflow filter，不改 runtime。
- PR #21 不自动合并；用户批准统一吸收后，可 cherry-pick test-only commit 或把测试 patch 选择性落到当前主线，并补 G-M26 断言。


### 10.2.8 INIT-04 Stage0 / CrossPlatform three-service E2E and lifecycle gaps

Current integration baseline vs CrossPlatform candidate:
- CrossPlatform HEAD `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`; final HEAD itself has no Check Runs. Source/test-equivalent SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe` passed 10 checks, 1 skipped (Android Build); the 8 commits from that SHA to final HEAD were docs-only. Use this as Stage0 candidate evidence, not current integration evidence.
- Current integration lacks these four candidate test files:
  - `tests/test_stage0_listener_isolation.py` SHA `362dd7f3bc9b3ab2decfa1bd760433d72a496df2` — 6 tests.
  - `tests/test_lan_p2p_recovery_scan.py` SHA `167b7c1d18ab63d9e7940c7d1ae152e21920adf1` — 22 tests.
  - `tests/test_server2_posix_shutdown_lifecycle.py` SHA `b0d096b11a85549da635d73d933fd48b11833db6` — 2 tests.
  - `tests/test_server2_windows_lifecycle.py` SHA `2cc17f2510de1c4b8c38f5f0a02bf6330c986aa1` — 1 test.
- Current mainline has stronger adjacent tests, but not one all-three-process isolated topology:
  - `test_rescue_chat_server2_cross_service_udp_delivery_and_ack_isolation` exercises pairwise real UDP directions (rescue2→chat, chat→server2, server2→rescue2) with long messages; not all three OS processes in one simultaneously running topology.
  - `test_real_service_listener_dispatches_fragments_and_returns_durable_final_ack` and process-restart tests cover 378-fragment receive/restart behavior.
  - `test_chat_standalone_udp_listener_rebinds_and_proxy_mode_avoids_udp_conflict` verifies proxy-mode listener avoidance by source contract, not an actual proxy-mode multi-process forwarding/start-order test.
  - Three-node simulator covers topology behavior, not production service processes.

What Stage0 three-service E2E already proves:
- Starts server2.py, chat.py (standalone mode) and rescue2.py as three independent OS processes with isolated HTTP/UDP ports and separate temporary SQLite DBs.
- Verifies health/listener readiness, Peer Challenge/ACK and routes, chat→server2/rescue2 sends, server2→chat/rescue2 reverse sends, fixed recipient outbox while a receiver is offline, sender/receiver restart recovery, and HTTP port conflict observability.
- It does not send from rescue2; current pairwise test covers rescue2→chat separately.
- It uses short messages; current pairwise tests cover long fragment payloads separately, not in this same three-process E2E.

Missing integrated scenarios:
1. `chat.py` proxy mode with server2 startup order and real forwarding; current test only asserts proxy mode avoids opening a conflicting UDP listener.
2. Shared production DB topology: current default server2.py and rescue2.py both use `chat_dedup.sqlite3`, while chat.py uses `chat_history.sqlite3`; Stage0 E2E assigns separate DB files to all three, so it does not exercise concurrent server2/rescue2 shared-DB behavior.
3. Long 378/517-fragment delivery inside the three-process topology; current long-fragment tests are separate.
4. rescue2-originated message in the same three-process topology; current pairwise tests cover this separately.
5. Graceful shutdown of all three services with active request drain and resource closure.

Runtime differences:
- Current integration hashes: chat.py `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c`; server2.py `72b4709d5a78583af022e0e034a161dc44978d91`; rescue2.py `018cb187a811c0ffe89ed58e1fec23bf09648ed4`; lan_p2p_core.py `0d947c83e3eb334c735b4c14506799d3bf06334d`.
- Current chat/server2/rescue2 workers still include 1.0s wait/poll and have no service Stop Event. CrossPlatform Stage0 candidate adds Stop Event/signal handling, event/deadline-driven recovery wait and isolated `DF_*` port/DB/log config; core adds `next_outgoing_retry_due_at_ms`, `recovery_scan_wait_timeout_seconds`, `scan_recovery_peer_snapshot`, `supervise_recovery_worker`, `process_recovery_work_batch`, `classify_recovery_worker_error`.
- Candidate source hashes: chat.py `b50fe3add5176b123866378e6d9417790d8510f4`; server2.py `a03c8ee79e9cd2dba1c37073ffc55c1619ca239f`; rescue2.py `e3cdab130f5be0f1fb1f9913ac73e2f9c8492770`; core `1107e1632c73c08597c4e14299318216e9210382`.
- Keep U28 endpoint provenance unresolved: Stage0 worker's due scan and known-peer snapshot are still separate reads; do not enable a suspect/expired new endpoint solely because a stale due snapshot exists.
- The POSIX/Windows lifecycle tests cover server2 only. `start_server()` still lacks explicit HTTP server/executor drain proof under active requests; chat/rescue graceful stop is not tested. Windows lifecycle test uses fixed ports 18080/18081/8887/8888; POSIX and Stage0 free-port helpers close the reservation socket before child bind (TOCTOU).

Disposition:
- F62: `PRIORITY_TEST_CANDIDATE / INCOMPLETE_ACCEPTANCE_GATE`; adapt the three-process E2E after runtime config and lifecycle seams are in place.
- F63: `PRIORITY_RUNTIME_CANDIDATE / HIGH`; extract cohesive deadline/event-driven RecoveryWorker and ServiceLifecycle/RuntimeConfig components; avoid growing TrackingService or adding polling.
- F64: `TEST_ONLY_CANDIDATE / PARTIAL_COVERAGE`; expand server2-only lifecycle tests to chat.py/rescue2.py and active HTTP drain.
- No Stage0 whole-branch merge. Runtime changes must preserve current ACK/route/lease/Path A→B behavior and fix U28 before new recovery sends are authorized.


## 8. 更正记录追加

- **C-032 / P0 unique tests**：P0 Primary 分支并非全量被替代；其 317 项 Python core tests 与当前同名文件高度重合（当前 319），但保留若干 Listener backoff/endpoint precedence/process persistence test ideas。旧 Socket 继续发送与当前 Lease retire 语义冲突，不照搬。
- **C-033 / R-Discovery unique delta**：R-Discovery 的 Snapshot Lifecycle/Owner/DispatchContext 核心 Blob 已在 CrossPlatform 完全复现；其独有历史提交不构成独立 runtime 吸收批次。
- **C-034 / B12 correction**：后续检查 B01-B12 分支 commit history，找到 6b471322（B01–B12 ownership/retry tests）、9fbe7044（late stage write assertion）、649f98e8（field access correction）。B12 由三个独立 Service Instance Ownership tests 覆盖；final branch HEAD d805cc5 的 CI 10/10 success。此前“B12 UNVERIFIED”结论撤销。
- **C-035 / ZL03 batch ancestry**：ZL03 A/B/C/D 四个 batch 分支均与 PR17 head diverged，不能说 PR17 是它们的完整线性后继；按 feature-level disposition 和当前主线等价实现处理。


---

## 11. FEATURE_ABSORPTION_LEDGER（累计功能吸收台账，当前基线 69a）

本表是最终吸收决策的主索引。每个来源分支的代码/测试证据已在前文逐项记录；本表给出当前主线状态、吸收意见与依赖。所有“候选”都不是 merge 批准。

| ID | 功能/缺口 | 来源分支与关键 SHA | 当前 integration 状态/对应实现 | 处置 | 依赖/验收门槛 |
|---|---|---|---|---|---|
| F01 | 完整 Path Set + Primary Wi-Fi route selection | CrossPlatform `4331df018530`；PathSet `c947c3b05c82` | 当前 `LanTransferPathSet` `a4791169...`；未选 active Default Wi-Fi，多个 AP candidate 冲突时可能连有效 STA 一并拒绝 | `PRIORITY_SELECTIVE_CANDIDATE` | 一次 coherent Network snapshot；保留 STA+AP；Mobile/VPN default 不误判无 LAN；只拒绝冲突候选；35+ PathSet tests |
| F02 | Primary Listener admission | CrossPlatform AdmissionPolicy `89ddeeb9d6a1`；P0 parallel `9d2e65a9817f` | 当前无 AdmissionPolicy；无计划时 `startRescueListener` 可退回 wildcard UDP/8888 | `HIGH_PRIORITY_GAP` | API23+ complete PathPlan/valid Primary；API21–22 verified legacy Wi-Fi fallback；mobile-only 不启动 pathless Listener |
| F03 | Snapshot-only DispatchContext invalidation | CrossPlatform/R-Discovery Lifecycle `4aaecbc6948e`、Owner `5ab293933aad`、Context `817381be7232` | 当前 Lifecycle `d82042b0...`、Owner `1de8c516...`、Context `4ab22200...` 无 per-path Snapshot Fingerprint | `HIGH_PRIORITY_GAP` | Path Write/Read Gate 内发布/发送排序；旧 Context Snapshot 变化立即失效；Path A 更新不影响 Path B；真实 UDP test |
| F04 | Listener Plan Primary mismatch/snapshot stale rebind | CrossPlatform `LanChatListenerPathPlan` `0da63fc52939` | 当前 PathPlan `f7c11bd85cc5`；TrackingService 未对同 Generation snapshot stale / Preferred Primary mismatch 做完整 rebind | `SELECTIVE_CANDIDATE` | 与 F01–F03 同批；旧 Listener 不能占据新 Primary |
| F05 | Soft AP stable-state filtering | CrossPlatform `LanHotspotState` `90920f1d50c3` | 当前已有 `LanHotspotInterfaceRegistry` `aa8f93defd81`，但 AP ENABLING/DISABLING/UNKNOWN 事件仍可触发 Path refresh | `PARTIAL / SELECTIVE` | transitional state 不发布新 Snapshot；stable state 触发一次 reconcile；事件 coalesce |
| F06 | Same-path HELLO dedup | CrossPlatform `LanPeerHelloDeduplicator` `52eb2de66707` | 当前无同等 Peer×Path×Nonce 5s bounded dedup | `SELECTIVE_TEST_AND_RUNTIME_CANDIDATE` | 仅在 ingress Lease current 后占用；不能跨 Path 去重；256-entry bounded |
| F07 | Listener READY state / bounded retry / Service destroy fencing | CrossPlatform `LanChatListenerInstance`、RetryBackoff、TrackingService | 当前 Runtime/Lease/Owner 有基础机制，但实例级 ingressReady、retry budget hard stop、单一 replaceable retry Runnable、destroy 前 serviceDestroyed 发布不完整 | `SELECTIVE_CANDIDATE` | 保留现有次级 Listener role/path budget；有限快速 retry + 有界低频自愈；销毁/迟到回调/出队 Runnable race tests |
| F08 | Listener READY 后 Recovery Probe Burst | CrossPlatform `LanPeerRecoveryProbePlan` `f7594232eedb` | 当前没有 0/2/5s plan helper；已有 PeerDiscoveryBackoff/单 WakeTimer | `SELECTIVE_CANDIDATE` | 一次性 event-driven burst；PathPlan token/Lease/Generation/ServiceEpoch 检查；不增加第二周期 scheduler |
| F09 | Python 指定 IP 不得退化全 LAN broadcast（U02） | Audit/Stage0；当前 `server2.py` `72b4709d5a78` | 指定 IP 未知 Peer 时 `fixed_target_ids=[]`，server2 发送子网及 global broadcast | `HIGH_PRIORITY_CURRENT_DEFECT` | 显式目标 IP 保留到 Outbox/route metadata；定向 challenge/验证或明确失败；绝不静默扩大目标 |
| F10 | Python Fragment TTL 后 final ACK recovery（U03） | Audit/Stage0；`lan_p2p_core.py` `0d947c83e3eb` | completed session 没有独立 tombstone/TTL extension；TTL 后尾片重放新建 partial session，不能恢复 final ACK | `MEDIUM_CURRENT_GAP` | durable Inbox digest/body-length match 后可重发 final ACK；不重复 Inbox commit；TTL/重启/重复尾片 tests |
| F11 | Python Fragment quota Peer fairness（U04） | Audit；`lan_p2p_core.py` `0d947c83e3eb` | Session COUNT 与 Fragment bytes SUM 均全局统计，不按 sender/receiver scope 配额 | `MEDIUM_CURRENT_GAP` | per-peer/per-scope cap + global hard cap；单 Peer 不得占满全局资源 |
| F12 | Python Recovery Worker deadline/event/Stop/provenance（U06/U07/U28） | CrossPlatform Stage0 `4331df018530`；当前 `server2.py` `72b4709d5a78` | 当前 1s wait/scan、无 Stop Event；due Peer 与 known Peer 分两次读；pending loader/mark_outgoing_attempt 不验证 current active route/version，suspect endpoint 可穿透到 sendto | `HIGH/MEDIUM SELECTIVE CANDIDATE` | 原子 Peer×Path×Lease snapshot；next deadline or event wait；interruptible Stop；失败分类退避；无 1s polling |
| F13 | Python ACK 不得硬编码 Peer type（U08） | Audit/Stage0；当前 server2 `72b4709d5a78` | chat.ack active_route 更新 `android/android-main`，可覆盖 rescue2 类型 | `MEDIUM_CURRENT_GAP` | 保留 envelope/service identity；按真实 Peer×Service scope 验证，不硬编码 |
| F14 | Rescue2 upload size/decompression limits（U09） | Audit；当前 `rescue2.py` `018cb187a811` | 先读 Content-Length body 再验证 token；gzip.decompress 无展开上限 | `MEDIUM_SECURITY_GAP` | 读取前压缩 body cap；认证后 streaming bounded decompression；并发/时间限制；上传失败隔离 |
| F15 | Android selective-hole fragment retry（U10） | CrossPlatform Policy `2221dd8965d4` + Dispatcher `649563616d40` | 当前 Builder `3d53dea3c9c1` 与候选 Policy 都在窗口边界部分 ACK 时重发尾部未确认片；Store duplicate ACK 仍返回 saved，scheduler 缺 bitmap-progress dedupe | `NOT_READY / NEEDS_POLICY_FIX` | 边界 bitmap `1111111101000000` 只发 [8]；无 ACK 窗口仍能 timeout 重发；保留 current Path B fallback |
| F16 | Android Attempt charge timing（U11） | Audit；当前 Store `615a6415b1be`、Coordinator `a29557b87d70`、Path Sender `8ad34ea00bd2` | markAttempt 当前在 Target/Path Gate 之前；ACK/Path 竞态可导致零 datagram 仍消耗 attempt | `MEDIUM_CURRENT_GAP` | 优先在 Target Gate ACK 检查 + Path Gate currentness 验证后、socket.send 前 charge-on-first-send；若无法做到，再用 reservation token/compare-release；部分/失败发送语义单独测试 |
| F17 | Android Fragment quota Peer fairness（U12） | Audit；当前 LanChatStore | 全局 Session COUNT/Fragment bytes SUM，不按 Peer/scope 配额 | `MEDIUM_CURRENT_GAP` | per-peer/per-scope soft quota + global cap；公平回收 |
| F18 | Android receive full-session read amplification | CrossPlatform Coordinator `d6e35a8d4ec3` / Store `ab27b72feb19` | 当前 Coordinator 每片都 materialize 完整 Fragment Session | `SELECTIVE_PERFORMANCE_CANDIDATE` | scalar completeness query 后只完整读取一次；API25/30/35 SQLite query plan/CPU benchmark；不误报 O(1) |
| F19 | Cross-path Fragment Inbox/final ACK tests（U26/U32） | Audit/CrossPlatform Coordinator tests | 当前 Coordinator 8 tests；候选新增 Path B Inbox reuse/final ACK、commit后 Path retired、517-fragment once commit/perf | `TEST_ONLY_CANDIDATE` | 适配 current Coordinator；model tests 不冒充真实 UDP；与现有 Listener/ACK loopback tests 组合 |
| F20 | Python Stage0 ports/process lifecycle/deadline worker | CrossPlatform `4331df018530` | 当前三服务固定端口、无 Stop Event、无统一 port override；Stage0 worker 代码未进入当前主线 | `PRIORITY_SELECTIVE_CANDIDATE` | 修 candidate server2 supervisor Stop Event 参数 bug；rescue2 sleep interruptible；所有服务独立 graceful shutdown/端口释放/DB完整性 |
| F21 | Stage0 three-service independent-process E2E | CrossPlatform `tests/test_stage0_listener_isolation.py` | 当前有 E4 dual-AVD 和部分 Python process tests；未吸收完整三服务独立进程 topology | `TEST_ONLY_PRIORITY_CANDIDATE` | proxy/shared DB/long fragment/rescue2 outbound/all-service shutdown/port isolation |
| F22 | Android + three Python service Build Identity | Fix RS `6e5284898c76` / source identity `6a927db839ac`; reader `56c5a3b9f76d`; generator `aaa39c110a2d` | Current BuildInfo lacks Git commit/dirty/time/config fields; Python services have no build_identity reader; current Gradle already supports diagnostics flag/slim variant | `SELECTIVE_PROVENANCE_CANDIDATE / DEPENDENCY_CLOSURE_GAP` | Same Git commit/GMT+8 time/dirty status and independent component versions; Android CONFIG_FINGERPRINT is only appId/minSdk/targetSdk/diagnostics/protocol subset; Python verified status checks only component script hash, not shared runtime files |
| F23 | RS/CH/Armbian minimal packages | Fix RS `6e5284898c76` | 当前没有统一 runtime closure manifest/package builder | `SELECTIVE_CANDIDATE` | exact runtime closure、SHA256SUMS、optional deps、exclude DB/credentials/logs；运行时依赖 hash 验证策略 |
| F24 | Header tool safety | Fix RS `6e5284898c76` | 当前 `unify_headers.py` 旧工具安全能力需按候选核对 | `SELECTIVE_TOOLING_CANDIDATE` | 默认只读、显式 apply、per-file manifest/backup/restore；多文件非事务回滚风险需明示 |
| F25 | Diagnostic Bundle Exporter | Audit `068261cc057d` | 当前只有单份 report 导出；无完整 ZIP bundle | `DEFERRED_SECURITY_REVIEW` | redaction/remote consent/strict archive cap/streaming gzip/history cap/failure isolation |
| F26 | Pairing ReplayGuard capacity exhaustion（U27） | Audit；当前 Guard `e99bcef90d38`、Transport `deb75d985742`、Host `182ae718866a` | 三个类与 Audit 完全相同；未知 Session CANCEL 可在 Host admission 前占满全局 256 槽位 | `MEDIUM_CONFIRMED_CURRENT_GAP` | Session/Peer admission before replay slot；或 per-peer quota/reserved capacity；当前 HEAD loopback rerun |
| F27 | Android/Python canonical JSON HMAC bytes（U01） | Audit + Android API30/34 public source | Android JSONObject.quote/JSONStringer slash escaping 与 Python json.dumps 可能不一致；非 BMP key sort 也可能不同 | `HIGH_PROTOCOL_COMPATIBILITY_GAP` | custom canonical byte serializer; API30/35 real runtime + Python bidirectional golden vectors for slash/Unicode/keys |
| F28 | Android JSON parser strictness（U13） | Audit Android API30 JSONObject/JSONTokener | `new JSONObject(raw)` lenient; single quote/comments/trailing content compatibility risk | `LOW/MEDIUM_HARDENING` | strict full-consumption parser; compatibility corpus; no proven HMAC bypass |
| F29 | Python Storage Error classification（U16） | Audit; current `record_peer` etc | DB errors still return False, collapse rejection and storage fault | `LOW_ERROR_VISIBILITY` | typed result/exception or structured reason; preserve fail-closed behavior |
| F30 | P2P interface classification（U17） | Audit; current `LanNetworkPath` | Android no explicit isPointToPoint filter; Python filters IFF_POINTOPOINT | `CONDITIONAL_OEM_REVIEW` | real OEM/Wi-Fi Direct/tun evidence before policy; do not blanket-filter P2P |
| F31 | Message/log control character hardening（U18/U31） | Audit | message_id accepts controls; FileLogger disk encoding mainly escapes CR/LF; Rescue2 diagnostic filter requires real CR/LF test | `LOW_HARDENING` | protocol field constraints + sanitize before memory/Logcat/disk/export; no claim of redaction today |
| F32 | Broadcast challenge multi-path semantics（U15） | Audit | one broadcast nonce can collect multiple Peer endpoints; current PathRegistry is Peer×Path | `PRODUCT_SEMANTICS_REVIEW` | preserve multipath; don't change nonce to single-use without product/path model |
| F33 | RouteBinding PathVersion accessor（U19） | Audit | accessor alone not full authorization; send path checks Registry/Owner current | `LOW_API_CONTRACT` | narrow helper/contract tests; no confirmed stale-send bypass except F03 |
| F34 | Other lower-risk Audit items | U05/U14/U20/U21/U22/U23/U24/U25/U29/U30/U33/U34/U35/U36/U37/U38 | detailed in §4; mostly bounded, conditional, already covered, or test-only | `NO_IMMEDIATE_RUNTIME_ABSORPTION` | preserve evidence; promote only with reproducible current-head impact |
| F35 | ZL03 A/B/D | ZL03 branches A/B/D; PR17 | TargetBuildAdmission, evolved OutboxWakePlanner, bounded FileLogger already in current mainline | `ALREADY_PRESENT_OR_EVOLVED` | only A changed-verified-endpoint cooldown test remains test candidate |
| F36 | ZL03 C per-message×peer packet cache | ZL03 C `115451c1ca5c` | Current PayloadCache stores message-level prepared payload; WindowBuilder encodes <=8 packets | `SUPERSEDED / DO_NOT_ABSORB` | do not add target-specific full packet cache |
| F37 | FileLogger batching | ZL03 D | Current FileLogger bounded batch writer/queue/cleanup policy | `ALREADY_PRESENT` | no replacement |
| F38 | TransmitOrderGate | CrossPlatform | Current fair ReentrantLock already serializes send phase; candidate reserves ticket after packet build and may consume discovery attempt before dispatch | `NOT_JUSTIFIED` | require lock wait/hold performance evidence before reconsidering |
| F39 | ServiceRegistrationGate / ACK Receipt / Listener Runtime | TS/R-ACK branches | Core code/tests already exact or evolved in current integration | `ALREADY_PRESENT_OR_SUPERSEDED` | no duplicate absorption |
| F40 | E4 dual-AVD integration gate | Current integration | dual-AVD delivery/UDP topology/network switch/cross-process harness already present | `CURRENT_ACCEPTANCE_CAPABILITY` | retain; does not replace Stage0 three-service E2E |
| F41 | Rescue2 Fragment 899 chat.message regression | PR #21 `bed89f22bcc8` | Current integration already tests 899-byte chat.message; PR21 adds chat.fragment variant | `BASE_CASE_ALREADY_COVERED / SEE F61` | Do not duplicate old chat.message test; retain only chat.fragment delta F61 |
| F42 | Dialer recovery UX | CrossPlatform | current 5678 Elder Mode/4321 Self Check; candidate 8866 Recovery Mode + Device Admin return handling | `OPTIONAL_UX_CANDIDATE` | separate product approval, not core runtime |
| F43 | Endpoint observation order/provenance（U39） | P0_1 test + current Python `record_peer` | 当前 suspect peer upsert uses Handler completion time and can demote newer nonce-verified route to suspect | `MEDIUM_CURRENT_GAP` | capture ingress timestamp/sequence + evidence kind; per-Peer×Path candidate routes; combine with U28 atomic worker snapshot |
| F44 | Startup Service Instance Ownership / B12 | B01-B12 branch `d805cc57508b`; CrossPlatform `8aeaad3e9481` | 当前 TrackingService `9a5cc9075b8c` 有 startupThread/serviceInstanceId，但无 activeStartupServiceInstanceId、startupOutcome/stage、ownsStartupState；onDestroy 较晚才置 serviceDestroyed | `MEDIUM_PRIORITY_SELECTIVE_CANDIDATE` | owner-fenced stage/terminal/READY writes；stale Service 不能 start worker/publish READY；onDestroy 早期 fence + DESTROYED；跨类去重后吸收 B12 tests |
| F45 | Startup failure recovery / B01–B11 | B01-B12 branch `d805cc57508b`; CrossPlatform `8aeaad3e9481` | 当前 startup worker catch 只记录异常后退出；无统一 terminal outcome/retry decision/restart worker；候选 selfHeal 可按 FAILED/INTERRUPTED/ABORTED 重启，但没有 retry count/backoff budget | `PARTIAL_CANDIDATE / NEEDS_BOUNDED_POLICY` | 有界 event-driven retry count/backoff；不增加 10min polling Watchdog；只在 worker terminal + Service owner current + not READY 时重试；并发 selfHeal coalesce；明确永久失败条件 |
| F46 | Primary Listener Thread.start failure recovery | P0 Primary 42b94d5f778d / CrossPlatform 8aeaad3e9481; current 9a5cc9075b8c | 当前 catch 清理 Instance 后直接 rethrow；未记录 Primary RetryBackoff 或安排 receive-loop 之外的恢复；候选在 same-generation failure 下记录失败并使用单一 bounded retry，在 generation changed 时重新 admission | CURRENT_GAP / MEDIUM | 注入 Thread.start RuntimeException；same generation 只记一次 retry；generation changed 转新 admission；Service destroyed no-op；不能无限重试 |
| F47 | Primary pre-start handoff restart trigger | P0 42b94d5f778d / CrossPlatform 8aeaad3e9481; current 9a5cc9075b8c | 当前 attachThread=false 与 startAllowed=false 两分支清理 Instance 后直接 return；Path Generation 若在发布到 attach/start 间变化，之前被旧 Instance 阻塞的 Network callback 没有后续触发 | CURRENT_GAP / MEDIUM-HIGH | cleanup 后仅当 service current 且 captured generation != current generation 时 triggerRescueListener；保留 PathPlan admission；Path A/B、destroy、same-generation rejection tests |
| F48 | Absent Primary Listener is not re-admitted on unchanged Network/Hotspot event | P0 42b94d5f778d / CrossPlatform 8aeaad3e9481; current 9a5cc9075b8c | 当前 refreshWifiLanTransport 在 fingerprint null/unchanged 时直接 return；hotspot receiver 只刷新 Path Plan/Transfer，不触发 Primary admission；PathPlan refresh 本身不在无 active primary 时启动 Listener | CURRENT_GAP / MEDIUM | Network/Hotspot real state event 后对已发布完整 PathPlan 做一次 isPrimaryListenerMissing admission；无路径不启动；已有 Listener 不重复启动；Soft AP transitional state 不触发 |
| F49 | HTTP report failure must not trigger local UDP Listener restart | P0 TrackingService 42b94d5f778d; P0 contract a2eb86dd14a8; current 9a5cc9075b8c; CrossPlatform 8aeaad3e9481 | 当前与 CrossPlatform sendReport consecutiveFailures>=1 分支均调用 triggerRescueListener；P0 已移除该耦合并保留 fetchRemoteConfig | P0_SELECTIVE_FIX_CANDIDATE / LOW-MEDIUM | HTTP/remote reachability failure 不得重启本地 LAN Listener；保留 fetchRemoteConfig；网络/热点 Path event 才负责本地 Listener admission；加独立故障注入测试 |
| F50 | fix/p0-ts-net-01-primary-ingress-lease-20261203 @ 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648 | 仅将 MulticastLock acquisition 从 Listener admission 后/Socket create 前移动到 exact Socket publish + current ingress Lease/Owner/Generation/DispatchContext 验证之后、Listener READY/首个 receive 之前；保留当前 requiresIngressLease predicate；不复制 P0 无条件 acquire；owner identity 精确绑定，release 只允许原 Listener owner 或 Service teardown。 | SELECTIVE_ENERGY_CANDIDATE | INTEGRATED / CI_PENDING / AVD_GATE1_PENDING | 实现提交 e25e351f20e9bff67c800d70e782bd906fee90d9；TrackingService/runtime 与测试 Blob、完整 CI/AVD Run 记录见 §28.8。静态契约更新提交 4cdd8c2ed26f9babe32a9202d66e72ac8c35d3e9；额外未发布 Socket 拒绝断言提交 de96731942e06c548690b474010b8488e32c2a48。 | Robolectric 已验证当前 Lease acquire/release exactly once、legacy/no-context/未发布 Socket/失效 Lease/拒绝 admission 不 acquire、旧 Listener 不释放 replacement owner；659 unit tests 0 failures/errors/skips。Build APK #142 / Run 51899695510 全部 Jobs success；E4 direct UDP topology smoke 与 Debug process/SQLite isolation success。Gate1 Run #139 / 51899481803 attempt 1 在生产测试前因 receiver table wlan0 缺少 peer subnet 路由失败（artifact 17893247636）；Wi-Fi/LinkProperties 有对应路由但 per-network IPv4 table 未安装，严格断言未放宽。attempt 2 正在重跑（Job 160461140854）；Gate1 终态前不得关闭 F50。 |
| F51 | Listener failure stop-intent snapshot before self-revoke | P0 contract a2eb86dd14a8 / P0 TrackingService 42b94d5f778d; current 9a5cc9075b8c; CrossPlatform 8aeaad3e9481 | current 与 CrossPlatform finally 都先 revokeLanChatListenerResource()（内部 requestStop），之后才读 isStopRequested()；P0 已在 revoke 前 snapshot stopRequestedBeforeCleanup，普通失败才 recordFailure | P0_SELECTIVE_FIX_CANDIDATE / MEDIUM-HIGH | Snapshot stop intent before revoke；再在 rescueLock 下验证 same generation/no replacement owner/not destroyed 后记失败；结合 MAX_CONSECUTIVE_FAILURES/NO_RETRY 与单一 pending retry；intentional stop 不计数，stale failure 不污染 replacement |
| F52 | Python server2 liveness/readiness during UDP receive backoff (U40) | current server2 72b4709d5a78; CrossPlatform Stage0 server2 a03c8ee79e9c; P0 test branch 6fec8eb5b819 | UDP_LISTENING / _V2_LISTENER_READY_EVENT remain true during exception sleep and are cleared only in finally; /ready can report ready while receive loop has exited | CURRENT_SOURCE_CONFIRMED / MEDIUM | Immediately publish ingress-not-ready before retry delay; keep process liveness true; if old Socket may still send outbound, expose separate send capability; add real subprocess recvfrom fault test |
| F53 | Fragment build timing diagnostics and per-build CPU WakeLock | `test/fragment-build-observability-20261222` HEAD `0acdc263e3ca`; Guard `3e4aa30caa7c`; TrackingService `cdcee2df5137`; Test `c7b853247e51` | Current has no timing helper/Guard and uses PayloadCache + WindowBuilder; candidate times every build but acquires a partial WakeLock even for every single-message enqueue preflight; powerStart/end cpuWakeLockHeld reads the service-level lock, not the local build lock | `SELECTIVE_DIAGNOSTIC_CANDIDATE / WAKELOCK_DEFERRED` | Port timing only after adapting to current cache/builder; correct approximate metric labels and per-build lock telemetry; do not acquire on single-fragment preflight; require API21/30/35 screen-off/Doze latency and incremental energy evidence before any WakeLock policy |
| F58 | Rescue2 fragment diagnostics branch asset deduplication | branch HEAD `a9f2658d8d97`; five test files: fault `b5b56144e2b7`, real UDP `d3b28e1d0b64`, process restart `7be663759f44`, queue overflow `9ee388638200`, dispatcher `cde4ad63cdb6` | All five file Blob SHAs are exactly identical in current integration; all 9 test cases are already present. Two diagnostic-reason tests from branch core file are moved to current `tests/test_lan_p2p_fragment_diagnostics.py` SHA `2536e80c20c6`; old worst-case preflight assertion is superseded by current cheap-admission test. Runtime events/callbacks also present; docs in production are same/newer | `ALREADY_INTEGRATED / NO_ABSORPTION` | Do not port tests or runtime. Preserve only audit evidence; F59/G-M24 track current synchronous logging privacy/latency risk separately |
| F59 | Synchronous Rescue2 fragment diagnostics logging privacy/latency | current rescue2.py `018cb187a811`; core `0d947c83e3eb`; branch diagnostic event design `4818ed…` | RotatingFileHandler writes synchronously on dispatcher worker; fragment store result is logged before fragment ACK; fields include peer_id/message_id/source_ip/source_port/fragment_index; key filter removes body/payload/token/auth but does not redact IDs/IP; log size bounded 4MB×4 but no per-fragment latency or redaction test | `CURRENT_RUNTIME_RISK / MEDIUM` | Measure ACK p50/p95 with diagnostics on/off under 378 fragments and queue pressure; consider bounded async logger/coalescing; redact or pseudonymize endpoint/peer/message identifiers before export; never log body; add no-blocking/field-redaction tests |
| F60 | ACK arrives after target packet build but before attempt reservation | branch `test/zl03-batch-a-20261223` HEAD `bd45f12aa404`; test `LanChatStorePersistenceTest` `e559a286a7fb`; current Store `615a6415b1be` | Current Store has transactional `markAttempt` recheck and current DispatchGate test covers ACK before send; current Store test covers ACK after reservation; no direct current test found for the interval between build admission and reservation | `TEST_ONLY_SELECTIVE_CANDIDATE / MEDIUM-HIGH` | Adapt `ackBetweenBuildAdmissionAndAttemptReservationRejectsNewDispatch` to current Store API; assert reservation rejected, attempt count remains zero, no datagram dispatch; keep complementary after-reservation test |
| F61 | Exact 899-byte authenticated chat.fragment UDP receive/reject regression | PR #21 head `bed89f22bcc8`; test file `1032a7cf8f14`; current listener test `4493fa201d47` | Current test already proves 899-byte chat.message accepted, bad HMAC rejected, and next valid fragment delivered; PR adds schema-valid 899-byte chat.fragment (300-byte payload) accepted with fragment + final ACK, then same-size bad-HMAC fragment rejected and listener remains healthy | `TEST_ONLY_SELECTIVE_CANDIDATE / CI_GREEN` | Selectively add test-only delta; keep branch-specific build.yml trigger out; strengthen invalid packet assertion with unique message_id + no ACK/no Inbox row; clarify 899 is a tested wire size, not MAX_DATAGRAM_BYTES (1200) |
| F62 | Three-service isolated-process Stage0 integration E2E | CrossPlatform `tests/test_stage0_listener_isolation.py` SHA `362dd7f3bc9b3ab2decfa1bd760433d72a496df2`; source-equivalent CI `da36a6bf371ea9db638de4d018b9bed48cb891fe` | Current integration has pairwise process/UDP tests and three-node simulator, but no single test launching server2.py + chat.py + rescue2.py simultaneously with isolated ports/DBs, active discovery, fixed-recipient outbox, sender/receiver restart | `PRIORITY_TEST_CANDIDATE / INCOMPLETE_ACCEPTANCE_GATE` | Adapt after Stage0 runtime env/port isolation is selected; extend with chat proxy mode/start order, production shared server2/rescue2 DB, long 378/517-fragment payload, rescue2-originated send, and graceful shutdown of all services |
| F63 | Event/deadline-driven Python recovery worker + Stop Event/port configuration | CrossPlatform chat `b50fe3add517`; server2 `a03c8ee79e9c`; rescue2 `e3cdab130f5b`; core `1107e1632c73`; current chat `a52f3fec6ee8`, server2 `72b4709d5a78`, rescue2 `018cb187a811`, core `0d947c83e3eb` | Current chat/server2/rescue2 recovery loops still use 1.0s polling/wait and lack service Stop Event; no DF_* isolated port/DB overrides. Candidate adds Event wake on new work/deadline, Stop Event/signal handling and per-service port/DB/log overrides | `PRIORITY_RUNTIME_CANDIDATE / HIGH` | Extract cohesive RecoveryWorker/ServiceLifecycle/RuntimeConfig components; one durable deadline scheduler, coalesced wakeups, bounded backoff, explicit Stop; preserve current DB schema/ACK/endpoint semantics and fix U28 atomic route provenance before enabling sends |
| F64 | Cross-platform graceful shutdown and resource-drain regression | CrossPlatform POSIX test `b0d096b11a85` (2 tests); Windows test `2cc17f2510de` (1 test); current integration lacks both files | Candidate exercises SIGTERM/SIGINT and Windows CTRL_BREAK for server2 UDP port release/SQLite integrity; does not prove chat.py/rescue2.py graceful stop, active HTTP request drain, health-server close or executor shutdown | `TEST_ONLY_CANDIDATE / PARTIAL_COVERAGE` | Adapt tests to all three services; assert UDP/HTTP/health ports released, active requests drained, executor and DB closed, no late worker restart; replace fixed ports and port-reservation close/rebind TOCTOU with isolated port allocation |
| F54 | Build identity runtime dependency closure and package path integrity | `build_identity.py` `56c5a3b9f76d`; generator `aaa39c110a2d`; RS/CH package tool `7349860b8258`; Armbian package tool `a4920bb33172` | Manifest contains runtime_files hashes, but load_build_identity verifies only current component script; package builders follow symlinked runtime files; generator output Path.resolve can follow build_identity.json symlink; runtime does not verify shared modules/SHA256SUMS | `PROVENANCE_PARTIAL / HIGH` | Verify every packaged runtime dependency against manifest at startup or clearly label component-only verification; reject symlink/escape paths for source files and identity output; test tampered lan_p2p_core/network_paths and symlinked inputs/output |
| F55 | Minimal SV/RS/CH reproducible packages and isolated startup | `tools/package_server2_deploy.py` `a4920bb33172`; `tools/package_python_component.py` `7349860b8258`; package tests `a5ddca013335`, `20c602d8b091`; isolated startup `30554c10a2b5` | Exact minimal runtime file lists, deterministic ZIP, SHA256SUMS/sidecar, no DB/logs/uploads/credentials; RS excludes DPAPI admin identity and optional psutil degrades network enumeration; isolated tests prove startup/ready/identity/shutdown/port release but not actual message flow; Armbian sums omit manifest/README | `SELECTIVE_PACKAGE_CANDIDATE / NEEDS_CLOSURE_HARDENING` | Preserve independent SV/RS/CH versions and minimal package boundaries; runtime closure/hash verification before deployment; include manifest/readme in internal sums; add network smoke and DB integrity; keep service code/data directories separate; no package deployment without separate approval |
| F56 | Header Tool safe audit/apply/restore | candidate `unify_headers.py` `1a197616f142`; tests `5535fb6d0586`; current tool `14aea535cce5` | Current tool defaults to writing all configured files and restore by basename may match multiple; candidate defaults read-only, requires explicit --apply + per-file manifest, exact relative restore, preflight and atomic per-file writes; but backup root symlink is not rejected and a mid-batch write failure leaves earlier files modified without rollback | `SECURITY_HARDENING_CANDIDATE / NOT_READY_TO_APPLY` | Keep read-only default, explicit manifest and exact restore; validate backup root and every ancestor against symlinks/escape; transactional rollback or explicit partial-state recovery; add symlink-root and injected mid-write failure tests; keep backups private |
| F57 | Rescue2 multi-device ADB batch console | `rescue2.py` `3ba7bdf8510e`; tests `766cbca85bb3`; 26 tests | Bounded concurrency max 8, per-device results, explicit selection/cancel, confirmation before clear-data/uninstall; `download_and_install_apk` prompts/sends Bearer token whenever substring `github` occurs anywhere in URL, with no host allowlist; arbitrary download and ZIP expansion have no byte/file-count caps | `SEPARATE_OPTIONAL_FEATURE / SECURITY_FIX_REQUIRED` | Do not absorb with Build Identity; validate exact HTTPS GitHub host and redirect auth stripping; bounded streaming download and decompressed size/file count; add token-exfiltration and ZIP-bomb tests; user approval for ADB feature separately |



### 11.1 已有能力明确不重复吸收

以下 current mainline components are preserved; their old branches/tests remain lineage evidence only:
- `ServiceRegistrationGate` + unregister rollback/compatibility tests；
- `LanChatAckIngressReceipt` + RetryProbe admission；
- `LanChatListenerRuntime`、Path-scoped Lease/Owner/Generation；
- `LanChatOutboxEligibilityPolicy`；
- `LanPeerDiscoveryBackoff` + `LanChatOutboxWakePlanner`；
- `LanHotspotInterfaceRegistry`；
- `LanChatFragmentPayloadCache` + `LanChatFragmentWindowBuilder`；
- `FileLogger` bounded batch writer；
- fair transmit lock；
- E4 dual-AVD gate；
- current Path A→B continuation fallback with identical encoded bytes.
不允许用旧分支 TrackingService/LanChatStore/NetworkSnapshotProvider 覆盖当前版本。

---

## 12. INTEGRATION_GAP_REGISTER（按风险与当前证据）

| Gap ID | 严重度 | 当前缺口 | 主要来源 | 处置优先级 |
|---|---|---|---|---|
| G-H01 | High | Android/Python canonical HMAC byte mismatch for slash/non-BMP | U01 | P0 protocol compatibility |
| G-H02 | High | Explicit target IP may widen to LAN broadcast | U02 | P0 delivery scope correctness |
| G-H03 | High | Pathless wildcard Primary Listener may start without verified LAN Path | P0/Stage0 PathPlan | P0 listener admission |
| G-H04 | High | Snapshot-only Path change does not invalidate old DispatchContext inside Gate | R-Discovery/CrossPlatform | P0 stale endpoint send prevention |
| G-M01 | Medium | Python Fragment final ACK cannot recover after TTL | U03 | P1 receive reliability |
| G-M02 | Medium | Python/Android Fragment global quotas lack Peer fairness | U04/U12 | P1 resource fairness |
| G-M03 | Medium | Python worker 1s scan/no Stop; due scan→known snapshot→pending loader is non-atomic, and mark_outgoing_attempt does not authorize Peer route/lease | U06/U07/U28 | P1 recovery worker |
| G-M04 | Medium | chat.ack overwrites Peer type as Android | U08 | P1 peer identity |
| G-M05 | Medium | Rescue2 upload body/gzip expansion unbounded | U09 | P1 resource/security |
| G-M06 | Medium | Fragment window boundary retransmits trailing unACKed packets; duplicate ACK can requeue same bitmap after worker completion | U10 | P1 sender reliability/efficiency |
| G-M07 | Medium | Attempt reservation can be consumed with zero UDP dispatch | U11 | P1 retry budget correctness |
| G-M08 | Medium | Pairing ReplayGuard global capacity can be exhausted before session admission | U27 | P1 pairing availability |
| G-M09 | Medium | Startup Ready/Listener lifecycle state ownership incomplete | CrossPlatform lifecycle | P1 lifecycle |
| G-M10 | Medium | Python Stage0 port isolation/process Stop/deadline worker absent | PR19 P6 | P1 deployment/runtime |
| G-M11 | Medium | Build identity/provenance absent across Android + three Python services | Fix RS | P2 reproducibility |
| G-M12 | Medium | Delayed chat.message persistence can overwrite a newer verified route, clear last_verified_at and demote it to suspect by Handler completion time | U39/P0_1 | P1 endpoint provenance with U28 |
| G-M13 | Medium | Startup worker/stage/READY writes are not fenced by active Service instance; serviceDestroyed is published late in onDestroy | B12/CrossPlatform | P1 lifecycle ownership fence |
| G-M14 | Medium | Startup worker failure has no unified terminal state/retry decision; candidate retry is not budgeted | B01-B11/CrossPlatform | P1 bounded event-driven startup recovery |
| G-M15 | Medium | Primary Listener Thread.start exception is rethrown without a bounded retry schedule | P0/CrossPlatform | P1 primary listener recovery |
| G-M16 | Medium-High | Path Generation handoff between Instance publication and worker attach/start can lose the only replacement trigger | P0/CrossPlatform | P1 listener handoff correctness |
| G-M17 | Medium | Network/Hotspot event can publish a complete Path Plan but leave an absent Primary Listener absent when Wi-Fi fingerprint is unchanged | P0/CrossPlatform | P1 absent-primary self-heal |
| G-M18 | Medium-High | Listener cleanup calls requestStop before reading stop intent; ordinary failures are misclassified as intentional stop and do not increment retry budget | P0/CrossPlatform | P1 retry budget correctness |
| G-M19 | Medium | server2 UDP receive loop exits but readiness flag/event remains true through retry sleep | U40 | P1 liveness/readiness separation |
| G-M24 | Medium | Rescue2 per-fragment diagnostic file writes are synchronous before ACK; peer/message IDs and endpoint IP/port are not redacted | F59 | P1 latency/privacy review; bounded async or coalesced diagnostics and export redaction |
| G-M25 | Medium-High | ACK-before-attempt-reservation interleave is not directly asserted in current LanChatStorePersistenceTest; existing tests cover ACK before send and ACK after reservation, leaving this exact transaction boundary unpinned | F60 | P1 test-only regression: ACK after build admission but before reservation must reject reservation and consume zero attempt |
| G-M26 | Low-Medium | PR21 899-byte invalid-HMAC fragment reuses the already-valid fragment message_id and does not explicitly assert no fragment/message ACK or no new Inbox row; current code rejects before dispatcher but regression assertion can be stronger | F61 | Test hardening: unique invalid message_id of same encoded length; assert no ACK and no persisted Inbox row, then valid post-reject fragment still succeeds |
| G-M27 | High | Current chat.py/server2.py/rescue2.py recovery loops retain 1.0s polling/wait and no service Stop Event; idle CPU/wakeup and shutdown lifecycle remain periodic rather than deadline/event driven | F63 | P0/P1 architecture correction: shared deadline/event scheduler, coalesced wakes, bounded backoff, Stop Event; no 1s poll; retain peer/path-scoped work and near-zero idle energy |
| G-M28 | Medium-High | Stage0 three-service process E2E uses standalone chat mode, separate DBs, short messages and chat/server2-originated sends; no combined proxy/shared-DB/long-fragment/rescue2-originated scenario or all-service graceful stop | F62 | Extend three-process E2E across proxy startup order, shared server2/rescue2 DB, 378/517 fragments, rescue2 reverse send, and restart/offline fixed-recipient recovery |
| G-M29 | Medium | Stage0 shutdown evidence covers server2 only; no chat/rescue lifecycle tests, active HTTP request drain, health-server close or executor shutdown proof; fixed Windows ports and close-before-bind port reservation can collide | F64 | All-service POSIX/Windows lifecycle tests; active request drain; dynamic port ownership/isolated runner; explicit server_close/executor shutdown and DB integrity |
| G-M20 | High | Build identity status verifies component script only; shared runtime dependency hashes in package manifest are not enforced; symlinked package inputs/output may escape source root | F54 | P1 runtime provenance closure and symlink tests |
| G-M21 | Medium-High | Header Tool backup root may be symlinked outside repository; apply has no rollback after partial multi-file write | F56 | P1 harden before any --apply run |
| G-M22 | High | Rescue2 ADB download can send GitHub Bearer token to arbitrary host when URL merely contains 'github'; unbounded download/ZIP expansion | F57 | P0 security fix before ADB feature absorption |
| G-M23 | Low-Medium | RS/CH isolated startup test releases reserved ports before process bind and uses extractall on generated ZIP; no message-flow/DB-integrity test | F55 | P2 harden harness and add network/DB smoke |
| G-L08 | Low-Medium | Primary MulticastLock is acquired before exact ingress Lease/DispatchContext is captured | P0 contract | Reduce unnecessary lock-held startup window |
| G-L07 | Low-Medium | HTTP report failure unnecessarily calls local triggerRescueListener | P0 contract | Remove cross-plane coupling |
| G-L01 | Low | Lenient Android JSON parser | U13 | Hardening |
| G-L02 | Low | Storage errors collapsed into False | U16 | Observability |
| G-L03 | Low | Message/log control characters | U18/U31 | Log/protocol hygiene |
| G-L04 | Low/Conditional | Point-to-point interface classification | U17 | OEM evidence first |
| G-L05 | Low | Full Fragment Session rows repeatedly materialized | F18 | Performance benchmark first |
| G-L06 | Low | Diagnostic ZIP export has privacy/size/memory gaps | Audit exporter | Deferred |
| G-C01 | Conditional | Multi-path broadcast nonce semantics | U15 | Product semantics |
| G-C02 | Conditional | JCA Provider/OEM EC key behavior | U34 | ART/OEM validation |
| G-C03 | Conditional | same-scope multi-process DB lock | U36 | deployment topology |
| G-C04 | Test coverage | Stage0 three-service E2E missing proxy/shared DB/long fragments/all-service graceful shutdown | U38/PR19 P8 | Test gate |

### 12.1 No-defect / no-immediate-action register

- U05: Dispatcher close/submit race only during shutdown; low.
- U14: deep JSON 530 arrays/175 objects did not reproduce StackOverflow on Robolectric API30/34.
- U19: RouteBinding accessor not complete authorization, but actual dispatch checks current Registry/Owner; no proven bypass.
- U20: fingerprint collision no real collision/route misdelivery evidence.
- U21: lifecycle atomicity tests cover main transitions.
- U22: legacy setTargets deadline is migration-only; no observed delivery impact.
- U23: schema bootstrap precondition is met on current normal paths.
- U24: local READY bit is not authorization; Runtime Lease/Owner gate remains authoritative.
- U25: event maps bounded and callback bursts coalesced; bounded reconcile overhead.
- U29: duplicate JSON keys are last-key-wins on both sides; no authentication bypass shown.
- U30: six packet-type vectors are now adopted as a shared Python/Android fixture with exact wire/HMAC checks; Robolectric/Python pass, ART API30/API35 remains under U01.
- U33: PSK overload defensive hardening; no production callsite evidence.
- U34: non-P256 JCA provider rejection has JVM evidence, ART/OEM test pending.
- U35: per-fragment ACK schema PRAGMA measured about 0.165ms/ACK; low performance risk.
- U36: process-local locks matter only for multiple processes sharing the same DB scope; current service scopes normally separate.
- U37: chat.py retry display name fallback is UI-only.
- U38: Stage0 E2E is a coverage gap, not evidence of missing all real socket tests.

---

## 13. TEST_CI_EVIDENCE_INDEX（精确 SHA 证据）

| Evidence scope | Exact SHA / Run | Result | Interpretation |
|---|---|---|---|
| Current integration source baseline | `69a035faad62d96dd06499d46d29d7de0b2d80d0` / Run `51758019822` | 10/10 checks success | Current runtime/AVD/UDP/SQLite integration baseline |
| PR #19 CrossPlatform source-equivalent tree | `da36a6bf371ea9db638de4d018b9bed48cb891fe` | 10 successful, 1 skipped | Final CrossPlatform `4331df...` is 8 later docs-only commits; final head itself has no Check Runs |
| PR #17 ZL03 A-D | `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` / Run `51297326082` | 8/8 success | PR17 branch test evidence only; branch diverged/stale |
| PR #21 Rescue2 Fragment 899 | `bed89f22bcc81a6adc2afbd64d3766f8c92dd866` | 10/10 success | Test-only candidate; PR open/unmerged |
| PR #20 Rescue2 receive merge | `69a035faad62d96dd06499d46d29d7de0b2d80d0` | 10/10 success | Already merged; current baseline |
| PR #16 Rescue2 diagnostics | `a9f2658d8d97df2260a9ef65907be15e0d91f212` | 7 success, Android Build skipped | Closed/unmerged; tests only |
| Fragment build observability | `0acdc263e3cab423dc3a4400c909a5f868e33bf6` | 10/10 success | Timing/WakeLock candidate; current mainline still needs API30/35 energy evidence |
| Fix RS minimal packages | `6e5284898c7672e29bb70506da78d030725d33b6` / Run `49317220470` | 10 executed success, Android build skipped | Build Identity/package candidate; no current runtime absorption |
| Android BuildInfo commits | `8c54408e2836975815c5489b83e13eebfd7dfb01`, `2f45e02cd57795e248a544e445c237673c4265c6` | 10/10 each | Build Identity Android source evidence |
| P0 admission intermediate commits | `7116b6861c`, `962621834f`, `5f0a6ed1c3` | 8/8 each | Intermediate code/test evidence |
| P0 branch final HEAD | `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` | validate-python failed; Android build skipped | Do not call final branch all green |

| P0 final CI exact run | Run 47493794802 / validate-python check 145592223529 | 6 checks success, validate-python failed (629 tests: 4 failures, 1 skipped), Android Build skipped | 3 P0_1 service subcases timed out before endpoint assertion; P0_4 rescue2 failed because test TimeNamespace omitted strftime; 12 P0 static contract tests passed; Java runtime unbuilt/unverified |
| P0 selective listener corrections | TrackingService 42b94d5f778d / contract tests a2eb86dd14a8 | Source review: F48 hotspot absent-primary wake; F49 HTTP failure isolation; F50 current Lease before MulticastLock; F51 stop-intent snapshot before self-revoke | Valid P0-only fixes; adapt selectively; no whole branch merge |
| R-Discovery final HEAD | `9ad1fa201d3cc84f9fd093b0b346d1fe80ee52d7` / core fixes `9b001fb6bd68`, `42ab0c9cc6c9` | No Check Runs on final/fix SHAs; early ancestor `6389c6c4...` Run #3030 8/8 but final head is 12 commits later | Do not claim final R-Discovery head green; CrossPlatform equivalent tree `da36a6bf...` 10 success, 1 skipped (Android Build) |
| Rescue2 Fragment Diagnostics final HEAD | `a9f2658d8d97df2260a9ef65907be15e0d91f212` / Run `51054382293` | 7 checks success, Android Build skipped; final workflow conclusion success | Runtime diagnostics already exist in current integration; branch-specific test-only deltas must be deduplicated; no code merge |
| ZL03 Batch A final HEAD | `bd45f12aa40428142f24af1d430aad684cda1dbb` / Run `51261595705` | 8/8 checks success including Android Build | No PR; 34 paths vs current integration and 16 paths vs ZL03 A-D; runtime/test/docs already superseded except F60 test-only race |
| PR #21 exact head | `bed89f22bcc81a6adc2afbd64d3766f8c92dd866` / Run `51759581004` | 10/10 checks success incl build + E4 dual-AVD + Windows/Linux simulators | +35/-4 test changes; 899-byte chat.fragment valid/HMAC-invalid regression; branch-specific workflow trigger excluded; PR open, mergeable, awaiting user approval |
| Fragment Build Observability final HEAD | `0acdc263e3cab423dc3a4400c909a5f868e33bf6` / Run `51036379229` | 10/10 checks success incl Android Build and Armbian package | Unit tests validate fake WakeLock/timing only; no real device energy/Doze evidence; branch workflow filter is test-only |
| Header Safety/Identity predecessor final HEAD | `6a927db839ac344a77f39b84e5241a68294ed364` / Run `49085054851` | 10/10 checks success including Android Build (debug tests + slim release build) | Exact predecessor SHA green; Header Tool 12 tests and Build Identity tests included |
| RS/CH minimal package final HEAD | `6e5284898c7672e29bb70506da78d030725d33b6` / Run `49317220470` | 10 executed checks success; Android Build skipped; RS/CH package + Armbian package jobs completed | Final branch exact SHA green for Python/package; Android tree unchanged since predecessor SHA, but not exact final SHA Android build |
| Build Identity / package test inventory | build identity contract `5ef559defe5f`; generator `424a36394850`; RS/CH package `20c602d8b091`; Armbian package `a5ddca013335`; Header Tool `5535fb6d0586`; ADB batch `766cbca85bb3` | 8 + 3 + 3 + 2 + 12 + 26 tests, validate-python passed in final RS run | Tests do not cover shared dependency tamper, package symlink, header backup-root symlink/partial rollback, GitHub token host leak, ZIP bomb |
| P0 contract source | a2eb86dd14a804d4c10d04a8084828d1810f3b4d / P0 Python test file ae7e6b32e6a2c74771200b59c9d4de0d1f522640 | Source reviewed; final validate-python failed | Treat as test design evidence only until current integration adapted and green |
| CrossPlatform pre-start handoff test | LifecycleTest 6daff31e137299e6f383c6e85f8c2854e63ad762 | Contains pathGenerationChangeBeforeWorkerAttachCompletesPrimaryHandoff | Candidate test exists; source-equivalent CI da36a6bf... skipped Android Build, so not current Android build evidence |
| U39/U28 current Python regression | Current core 0d947c83e3eb334c735b4c14506799d3bf06334d; current tests f95f00d858bdf42855883b1fdceabce3e2ae2860 | Source-confirmed; no U39 delayed-handler or U28 due-worker route-auth test executed | New deterministic tests required |
| U40 readiness fault window | Current server2 72b4709d5a78583af022e0e034a161dc44978d91; Stage0 server2 a03c8ee79e9cd2dba1c37073ffc55c1619ca239f | Source-confirmed; no runtime fault-injection test | P0-2 expected ready=true is wrong; add alive=true/ready=false subprocess test |
| Log3776 long-message batch | `0b37653c4e9f2b10c36e34048754d229f513d72f` / Run `3979` | 10/10 success | 517-fragment/Outbox historical evidence |
| U02 directed IP | Run `50094561552` | 5/5 | Audit loopback reproduction; current source path matched, current-head rerun required |
| U03 Fragment TTL | Run `50096195503` | Audit reproduced Python TTL final-ACK failure; Android positive control | Current source mechanism still present; current-head runtime rerun required |
| U04 quota fairness | Run `50097426405` | 32 sessions block another Peer/scope | Current source mechanism still present; current-head runtime rerun required |
| U16 storage error classification | Run `50183949441` | 6/6 | Current API still collapses errors to False |
| U17 interface classification | Run `50184493207` | 3/3 static call-chain tests | No real OEM P2P interface reproduction |
| U18 Message ID controls | Run `50184796764` | Android API30/34 + Python tests pass | Schema hardening evidence, low severity |
| U27 ReplayGuard exhaustion | Run `50198652198` | 6/6 TCP loopback | Production classes identical to current; current HEAD rerun still required |
| U31 log controls | Run `50201976350` | Android repeated runs + Python pass | Current diagnostic sink still needs real CR/LF runtime test |

说明：旧 Audit/PR/branch CI 只能证明对应精确 SHA；不得把候选分支 CI 写成当前 integration 或生产分支 CI。所有 docs-only 台账提交因 workflow path filter 没有触发 Actions，这不等于 runtime tests 通过或失败。

---

## 14. 统一吸收批次顺序（供用户复核，不是执行批准）

1. **Batch A — Protocol correctness & explicit admission**：U01 canonical byte serializer、U02 selected-IP target preservation、U27 ReplayGuard admission、F60 ACK-after-build/before-attempt-reservation Store race test。先固定协议字节、目标范围、身份准入；通过 API30/35 + Python golden vectors、TCP loopback 和 Store transaction regression。
2. **Batch B — Path Plan / Primary Listener authority**：F01–F08、F46–F51、U17 conditional classification。顺序：coherent Network snapshot → Primary Wi-Fi/PathSet conflict isolation → Admission Policy → per-Path Snapshot fingerprint/DispatchContext gate → Primary Listener READY/STARTING → Thread.start failure recovery → pre-start handoff re-trigger → absent-primary Network/Hotspot wake → stop-intent snapshot + bounded single retry → MulticastLock after current ingress Lease。不覆盖 TrackingService 整文件；复用 Path Write/Read Gate、Lease、Owner、Generation、Service Epoch；不允许 pathless fallback。
3. **Batch C — Fragment sender/receiver correctness**：U10 boundary selective holes + duplicate ACK bitmap-progress dedupe、U11 charge-on-first-send/reservation identity、U12 quota fairness、F18 scalar completeness/performance benchmark、U26/U32 cross-path receive tests。保留 current Path A→B exact-byte fallback、fixed recipient snapshot、timeout tail recovery；不得把 ACK continuation no-op 用于 timeout。
4. **Batch D — Python recovery/endpoint authority**：U03 TTL final ACK、U04 quota、U06/U07/U28 deadline/event/Stop/atomic PeerRecoverySnapshot/route-version send authorization、U39 ingress observation timestamps/evidence ordering、U40/F52 liveness/readiness separation、F63 event/deadline worker and Stop Event、U08 Peer type、U09 upload cap、U02 targeted discovery。保留 fragment last_successful_endpoint fallback；generic due worker 不得向 suspect current endpoint 发送；随后再引入 Stage0 port isolation/three-service lifecycle。
5. **Batch E — Build Identity & packaging**：先修 F54 dependency closure/symlink integrity；再选择性吸收 Android/Python identity、RS/CH/Armbian minimal packages；Header Tool 先修 F56 backup-root symlink + transaction rollback；ADB batch F57 独立，不进入此批。
6. **Batch F — Diagnostics**：只有在 Build Identity、redaction、strict archive/gzip caps、remote upload consent、failure isolation 完成后才考虑 Diagnostic Bundle。
7. **Test-only intake**：PR21 899-byte/378-fragment UDP regression、Rescue2 378-fragment fault tests、CrossPlatform/Log3776 517-fragment/Path B tests、P0-4 durable queued task after Listener rebind；P0-2 readiness assertion必须反转；P0-3 old Socket send policy单独裁决。逐项适配，不整体合并。
8. **No-absorption list**：ZL03 C packet cache、TransmitOrderGate（无性能证据）、旧 TrackingService/LanChatStore/NetworkSnapshotProvider 整文件替换、unused DirectedChallengeAdmissionRegistry、10-minute Watchdog、未脱敏 Diagnostic Bundle 现状、P0 whole branch、CrossPlatform whole branch、RS/CH whole branch、Rescue2 PR16 whole branch、ZL03 Batch A whole branch、ADB batch until token/ZIP caps fixed、Header Tool until symlink/rollback fixed。

每批必须先完成代码/测试适配、CI 精确 SHA 全绿、双 AVD 集成；真机仅用于 OEM/硬件/复杂网络风险和发布验收。所有批次由用户先复核本台账并明确批准后才能开始统一吸收。不要拆成反复 one-file commits；完成整批后一次性提交并跟踪 CI 到终态。


---

## 4.12.6 U10 正确策略的调用模式边界（避免误伤 timeout tail recovery）

进一步核对 CrossPlatform TrackingService 后确认：`LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow()` 只在 authenticated Fragment ACK continuation 调用；Outbox timeout/retry 使用独立的全量 missing-index 遍历（`isMissing(bitmap,i)`），因此“ACK continuation 只补洞”与“timeout 必须重发未确认尾片”本来就是两种不同调度语义。

当前 integration `LanChatFragmentWindowBuilder.buildAckWindow()` 同时承担 initial send、ACK continuation 和 retry window 构建，若直接把它整体改成 selective-hole，会有尾部未确认片永远等不到重发的风险。正确做法是把策略显式分开，而不是让一个 bitmap helper 猜测触发原因。

建议的纯策略输入：
- `bitmap`；
- `fragmentCount`；
- `windowSize=8`；
- `mode = INITIAL_OR_TIMEOUT | ACK_CONTINUATION`。

**ACK_CONTINUATION 模式：**
1. `firstMissing < 0`：返回 `COMPLETION_PROBE`（仅最终片）。
2. 计算 `start=floor(firstMissing/8)*8`、`end=min(fragmentCount,start+8)`。
3. 在当前窗口内找到真实 `lastAcked`，不得因 `firstMissing % 8 == 0` 覆盖它。
4. 当前窗口没有任何 ACK（`lastAcked < start`）：这是新窗口首次发送，返回当前窗口所有 missing。
5. 当前窗口存在 ACK，但 `lastAcked < firstMissing`：没有后续 ACK 证明存在洞，返回 `NO_OP / WAIT_FOR_ACK_OR_TIMEOUT`。
6. 当前窗口存在后续 ACK（`lastAcked >= firstMissing`）：只返回 `[firstMissing,lastAcked]` 内的 missing index，尾部 `lastAcked+1..end` 保持 in-flight，不重复发送。

**INITIAL_OR_TIMEOUT 模式：**
- 返回当前 8-fragment window 内全部 missing index；不得只返回洞。
- 这样即使最后几片从未 ACK，也能在 timeout/backoff 后恢复；不能因 ACK continuation 的 no-op 永久饿死 tail。

例子：
- `1111111101000000`：ACK_CONTINUATION => `[8]`；INITIAL_OR_TIMEOUT => 当前 window 的所有 missing（`[8,10,11,12,13,14,15]`）。
- `1100000000000000`：ACK_CONTINUATION => `NO_OP`（firstMissing=2，当前窗口没有后续 ACK 证明洞）；INITIAL_OR_TIMEOUT => 当前窗口全部 missing。
- `1111111100000000`：上一窗口刚完成后首次进入新窗口，ACK_CONTINUATION => `[8,9,10,11,12,13,14,15]`；但同一旧窗口 ACK 的重复包不得在该窗口已发送后再次触发这次 initial send，需由 bitmap-progress dedupe 抑制。
- `1111111111111111`：COMPLETION_PROBE，仅发送最后片。
- `1101011011110000`：当前窗口 [0,8)，firstMissing=2、lastAcked=6，ACK_CONTINUATION 只发送 `[2,4]`，不发送 7 及后续仍在途片。

**与现有发送链的组合：**
- Initial/Outbox timeout 继续走当前 PayloadCache + WindowBuilder，最多构建 8 个 missing packets，并正常使用 Outbox Attempt Reservation。
- ACK continuation 走新的 selective index policy，不新建 Outbox retry attempt；逐片经过 `dispatchLanChatTargetPacket()` 和当前 ingress/Lease Gate。
- Path A 失败后仍调用当前 `handleLanChatContinuationDispatchFailure()`，Path B 只发送尚未 ACK 的 selected packets，并复用同一份 encoded bytes，`chargeFallbackAttempt=false`。
- 不恢复 CrossPlatform 的全消息 per-target packet list；不将旧 RetryDispatcher 作为发送入口。

**必需测试：**
1. 窗口边界 partial ACK：bitmap `1111111101000000` 的 ACK continuation 只发送 [8]。
2. 新窗口全零：发送全部 8 片。
3. 有 firstMissing 但无 later ACK：ACK continuation no-op，不消耗 retry budget。
4. timeout 模式对同一 bitmap 发送当前窗口所有 missing。
5. 多洞：只发送 firstMissing 到 lastAcked 的洞。
6. completion probe：所有片 ACK 后只发最终片。
7. Path A partial failure：Path B 只发 selected missing packets，datagram bytes 相同。
8. ACK 在 selected index dispatch 前到达：dispatch gate 跳过已 ACK 片，不误发。
9. Listener/Path snapshot 变化：停止剩余 selected packets；旧 Context 不可 fallback。
10. timeout tail：最后片无后续 ACK时，timeout 必须再次尝试，不能被 ACK continuation no-op 永久压住。

此策略是设计/测试方案，不是已实现修复；在当前 integration 完成 deterministic tests 和精确 SHA CI 前，U10 仍保持 Open。


## 4.12.7 U10 补充：重复 ACK 也会重新排队，当前/候选都缺 bitmap-progress dedupe

当前主线进一步核对：
- `LanChatStore.acknowledgeTargetFragment()` 在 bitmap bit 已为 `1` 时仍返回 `true`（valid/duplicate 均视为 saved）。
- `processAuthenticatedLanChatFragmentAck()` 只判断 `saved`，不区分 ACK bit 是否发生 0→1 变化；随后总是调用 `scheduleLanChatFragmentWindowAdvance()`。
- `scheduleLanChatFragmentWindowAdvance()` 的 active key 是 Message×Peer×PathFingerprint×ListenerGeneration×Lease；worker active 时 duplicate ACK 置 pending，worker 完成后会再跑一次；worker 已完成后到达的 duplicate ACK 会重新建立任务。
- `advanceLanChatFragmentWindow()` 当前使用 `buildAckWindow()`，把当前 8-fragment window 的全部 missing 片发送出去。

因此当前行为不只是“部分 ACK 后立即重发尾部”，还包括：同一 bitmap 的重复 ACK 可在每个 worker 结束后再次触发同一窗口发送。Active/pending coalescing 限制了并发任务数量，但没有记住“该 bitmap 在该 Path/Lease 上已成功处理过”。

CrossPlatform candidate 同样没有 durable/process-local bitmap progress dedupe；它的 selective policy 在 interior hole 时可返回 no-op，但在窗口边界 partial ACK 时仍会全量重发；若窗口内没有 ACK，则把它视为新窗口 initial send。重复上一窗口 ACK 在新窗口已经发送后仍可能触发该 initial-send 分支，除非外层 ACK scheduler 明确去重。

### 修正后的 U10 实现约束

1. Store ACK API 应区分 `ACK_CHANGED`、`ACK_DUPLICATE`、`ACK_INVALID`，不能让 valid duplicate 等同于 progress。
2. ACK_CHANGED 才推进 bitmap-based selective continuation；ACK_DUPLICATE 默认不重发。
3. 若 bitmap 已全 1、target 尚未收到 final `chat.ack`，ACK_DUPLICATE 仍可触发/重试 final completion probe；这条路径必须有独立的 bounded dedupe/backoff。
4. continuation scheduler 应记录已处理 bitmap/progress version；worker active 时只在 bitmap version 真正变化时置 pending。相同 bitmap 在 worker 完成后再次到达，不得再次发同一窗口。
5. Executor rejected / Path A+Path B 都失败时，不得把该 bitmap 标记为成功处理；保留 durable ACK bitmap，让下一新 ACK 或 Outbox timeout 重新尝试。
6. 进程重启后 process-local dedupe 清空是允许的；Outbox timeout 是持久化恢复路径，不要求周期性全局扫描。
7. 若两条 Path 同时为同一 Message×Peer×bitmap 排队，必须评估是否允许并行重复发送；优先一个 logical continuation admission，Path B 仅作为 Path A dispatch failure fallback。不要把每条 Path 都变成独立 retry timer。
8. 完整保留 Path A→B exact-byte fallback、fixed recipient snapshot、Listener Lease/PathVersion currentness。

### U10 新增确定性测试

- ACK_CHANGED 触发一次 continuation；ACK_DUPLICATE 在 worker 完成后不再发送同一 bitmap。
- ACK_DUPLICATE 在 worker active 时不创建无意义 pending pass。
- ACK_CHANGED 在 worker final bitmap read 后到达时只保留一个 follow-up。
- Executor reject 时不记 processed bitmap；下一次有效事件可恢复。
- Path A send success 后 Path B duplicate ACK 不重复发同一窗口。
- Path A send failure 后只允许一个 Path B fallback，复用相同 datagram bytes。
- all-fragment ACK bitmap + final chat.ack 丢失时，duplicate fragment ACK 仍可触发 bounded completion probe。
- service restart 后 durable bitmap 保留；首次 recovery event 可恢复一次，不周期扫描。

U10 仍为 `MEDIUM / CURRENT_SOURCE_CONFIRMED / CANDIDATE_POLICY_INCOMPLETE`；当前与候选都未达到可吸收状态。

## 8. 更正记录追加

- **C-036 / U10 duplicate ACK scheduling**：当前 `acknowledgeTargetFragment()` 对重复 bit 仍返回 true，ACK handler 每次都会 schedule Fragment Window Advance；active/pending coalescing 不记录已处理 bitmap，worker 完成后的 duplicate ACK 可再次触发同窗口发送。U10 修复必须加入 ACK_CHANGED/ACK_DUPLICATE 语义和 bitmap-progress dedupe，同时保留 all-ACK completion probe 与 timeout recovery。


## 4.12.8 U11 设计细化：优先在双 Gate 内 charge-on-first-send，避免事后退款

当前真实调用链：
- `TrackingService.dispatchLanChatTargetPacket()` → `LanChatTargetDatagramDispatcher.dispatchIfPending()`；
- `LanChatTargetDispatchCoordinator.dispatchIfPending()` 在 Target Gate 内检查 whole-target ACK 和 fragment ACK，再执行 sender callback；
- `LanChatPathDatagramSender.send()` → `LanChatDispatchContext.dispatch(LanDispatchGate,LanPathLifecycle,...)`，在 Path Gate 内重新验证 exact Lease/Owner/PathVersion，然后调用 `socket.send()`；
- 但 initial send 的 `store.markAttempt()` 当前在调用 `dispatchLanChatTargetPacket()` 之前；Primary failure fallback 的 `markAttempt()` 也在 fallback datagram dispatch 之前。

**首选修复不是无条件 decrement，也不一定需要新增 DB token：**
1. 给 `LanChatPathDatagramSender` 增加窄的 `beforeSendAdmission` callback；在 `context.dispatch()` 已验证 exact Path/Lease/Owner、socket 未关闭后、`socket.send()` 前执行。
2. `LanChatTargetDispatchCoordinator` 已持有 Target Gate，先检查目标/Fragment ACK；只有通过 ACK 检查才进入 sender callback。因此 callback 在 Target Gate + Path Gate 双重授权后执行。
3. 每个目标/Endpoint attempt 持有一个小的 `AttemptChargeContext`：第一个真实 datagram 调用 `markAttempt()`；同一 window 后续片不重复 charge。若第一片因 ACK 被跳过，charge 状态保持未触发，下一片仍可成为首个实际发送。
4. 若所有片都因 ACK 跳过、目标已 final-ACK、或 Path/Lease 在 Path Gate 前失效，callback 不执行，不产生 attempt_count。
5. `markAttempt()` 返回预算拒绝时，必须返回独立 `ATTEMPT_BUDGET_REJECTED` 结果，不得当成网络 IOException 触发 Path B fallback。
6. UDP send 在 admission 后真正执行但抛 I/O failure，仍计为一次真实 send attempt；这与“ACK gate 跳过、没有执行任何 UDP send”区分。
7. Path A primary failure 后，Path B 不同 Endpoint 仍按现有 `chargeFallbackAttempt=true` 规则单独 charge 一次；ACK continuation 的 Path B fallback 继续 `chargeFallbackAttempt=false`，复用已 charge attempt。
8. 保留 `matchesAttemptedAckEndpoint` 的短暂 grace：markAttempt 在 socket.send 前完成；ACK 若在 socket.send 后、last_sent_endpoint success bookkeeping 前到达，可等一次 delayed recheck。
9. Target Gate → Path Gate 是当前 dispatch 的既有顺序；beforeSendAdmission 不得再获取反向锁或调用会反向进入 Target Gate 的代码。测量 DB transaction 对 Gate hold time 的影响。
10. 若无法把 charge 放入双 Gate 的最终发送点，再采用唯一 reservation token + compare-release，并增加 last-successful-reservation identity；禁止裸 `attempt_count-1`。

### U11 deterministic tests
- Target final ACK 在 dispatch gate 前已提交：send skipped，attempt_count 不增加。
- Fragment ACK 在 packet build 后、dispatch gate 前到达并覆盖全部预构建片：所有 packet skipped，attempt_count 不增加，Outbox 不因空发送进入 retry_paused。
- 多片窗口首个 pending packet charge 一次；后续 7 片不重复 charge。
- 首个 packet 已 ACK、第二个 packet pending：第二个 packet 执行 charge 后发送。
- Path/Lease stale before Path Gate：beforeSendAdmission 不执行，不 charge。
- Attempt budget denied：不 send、不 fallback。
- Socket send I/O failure after admission：按真实 attempt 计费；若 Path B fallback 是新 endpoint，按当前 distinct-endpoint 规则计费一次。
- ACK 与 send 并发：Target Gate 保证 ACK 不会插入 markAttempt 与 socket.send 之间；ACK 在 success bookkeeping 前到达时只触发一次 grace recheck。
- ACK continuation Path B fallback：不重复 charge；同一 Outbox attempt、相同 encoded bytes。
- 双 Path 并发：同一 Target Gate 不会因两个 endpoint 同时开始而重复 charge 同一 endpoint attempt；Path B 的不同 endpoint 是否独立 charge 按明确策略测试。

U11 当前结论：`MEDIUM / CURRENT_SOURCE_CONFIRMED / DESIGN_REFINED_NOT_IMPLEMENTED`。优先尝试双 Gate 内 charge-on-first-send；只有实现边界证明不可行时，才增加 reservation CAS schema。


---

## 4.14 U39 — Python endpoint observation order race（P0_1）

<badge>MEDIUM</badge> <badge color="warning">CURRENT SOURCE CONFIRMED</badge>

当前 integration:
- `lan_p2p_core.py` SHA `0d947c83e3eb334c735b4c14506799d3bf06334d`，`record_peer()` lines 128–187；
- `server2.py` SHA `72b4709d5a78583af022e0e034a161dc44978d91`，authenticated `peer.hello` lines 1680–1710、`chat.message` lines 1830–1860。

机制：
1. `peer.hello`（包含 `challenge_only`）先调用 `record_peer(..., status="suspect")`；
2. `chat.message` 在 Inbox claim 后也调用 `record_peer(..., status="suspect")`；
3. `record_peer()` 在 SQL upsert 中无条件更新 `endpoint_ip/endpoint_port/last_seen_at`，而 `last_seen_at` 是 handler 执行时的 `time.time()`，不是 UDP ingress 时的观察时间；
4. 若较早到达的 chat.message 被 Inbox/Dispatcher 延迟处理，较新的 HELLO 先写库，旧消息任务随后仍会覆盖较新的 endpoint，并把旧 endpoint 记成更新观察；
5. 该行状态仍是 suspect，但当前 Recovery Worker 的 known-peer snapshot 包含非 active/lease 过期行，后续可能把这个旧 endpoint 当作恢复目标（与 U28 叠加）。

P0 测试 `test_p0_1_real_dispatcher_endpoint_overwrite_race_all_services`（P0 branch `6fec8eb5...`）当前断言旧 chat.message task 应覆盖新 challenge-only HELLO endpoint。这个预期没有被当前数据模型的 evidence rank 支持：两种事件都写 suspect，不能因为消息处理更晚就推断它的 endpoint 更新。该测试证明了可控并发写入顺序，但其期望值需要重新定义。

修复/设计方向：
- UDP ingress 时立即捕获 `observed_at_ms` 或单调 ingress sequence，并把它传给异步持久化；禁止使用处理完成时间代表收包时间。
- 最小兼容方案：`record_peer(..., observed_at, evidence_kind)`，SQL 只允许较新的 observation 更新单行兼容 endpoint；如确实需要 message evidence 优先于 challenge-only HELLO，必须显式定义 evidence rank，不能依赖线程完成顺序。
- 更符合多路径模型的方案：按 Peer×Path/Endpoint 保存多个 suspect candidates；各自 challenge 验证后晋升 active route；legacy `lan_peers` endpoint 只作为兼容摘要。
- Recovery Worker 不得把任意 suspect/expired row 直接当作可发送 endpoint；历史 last-success endpoint 与新变化未验证 endpoint 必须分开。
- 与 U28 同批处理：atomic Peer×Path×Lease snapshot 和 endpoint provenance。

必需测试：
1. t1 chat.message ingress at A，阻塞 persistence；t2>t1 challenge_only HELLO ingress at B，先提交；释放 A；最终 endpoint selection 必须按显式 observation/evidence policy 决定，不能按 DB write completion order。
2. 同 Peer A/B 两条 Path 同时存在时，两条候选都保留或按已定义优先级选择，不覆盖身份。
3. stale A delayed task 不得把 B 的 newer active lease 撤销或改成 suspect。
4. Recovery Worker 不得向未经验证的新 endpoint 发送；允许的历史 last-success recovery 必须有独立有界规则。
5. 三服务 server2/rescue2/chat 使用相同语义，动态端口、独立 DB scope 测试。

## 8. 更正记录追加

- **C-037 / P0_1 endpoint race**：P0_1 测试的断言“旧 chat.message 任务应覆盖较新的 challenge-only HELLO endpoint”不能直接作为正确协议语义。当前两者都写 `suspect`，且 record_peer 用 handler completion time 更新 last_seen_at。新增 U39：Ingress observation order/evidence provenance race；与 U28 合并设计，但保留独立测试和处置。


## 4.15 B12 — Startup Service Instance Ownership（已找到，不再标 UNVERIFIED）

### 来源与证据
- B01-B12 branch final HEAD：`d805cc57508b4d216bb98d0e6fc0d38cf638ecd3`。
- B12 test commits：
  - `6b471322d0179a56724b9818f3839a999633f8c0`：增加 `startupStateOwnershipRejectsLateOlderInstanceWrites`、`staleServiceCannotPublishReadyOrStartAnotherWorker`、`startupStateOwnerMustBeExactNonEmptyInstanceId`，以及 B01–B11 retry decision matrix。
  - `9fbe704437085a6f4a9f7c0cd31bbf2039e686cb`：在 late old-instance test 中补 `recordStartupStage("READY")` 写入断言。
  - `649f98e8774e2e108bccb8f87afc7f33f75effa6`：改为直接通过 TrackingService field access helper 读取旧实例字段。
- Final B01-B12 HEAD `d805cc5...` Check Runs：Run `48920916654`，10/10 success，包含 Android Build。中间 commits `9fbe704...` Run `48920386700`、`649f98e...` Run `48920804612` 的 Android build 曾失败，后续 branch HEAD 修复并通过；保留这段历史，不只写最终绿灯。
- CrossPlatform `TrackingService.java` SHA `8aeaad3e948101b33b96a433397d3ed4d30f9d61`、`TrackingServiceLifecycleTest.java` SHA `6daff31e137299e6f383c6e85f8c2854e63ad762` 包含这些实现/测试。

### 当前 integration 对照
- Current `TrackingService.java` SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`：有 `startupThread` 和 `serviceInstanceId`，但无 `activeStartupServiceInstanceId`、`startupOutcome`、`startupStage`、`ownsStartupState()`、`recordStartupStage()`、`recordStartupTerminal()`、`publishStartupReady()`。
- Current `TrackingServiceLifecycleTest.java` SHA `c957452422e7cdd16f0a89399b06e6281a207e46`：14 个 @Test；B01-B12 branch file `ef497a91b67a8860f06c5bc7631919987642506b` 有 52 个 @Test，CrossPlatform file `6daff31e...` 有 82 个 @Test。不能把数量差直接当成缺失数量；需要对当前所有 lifecycle/registration/maintenance test classes 跨文件去重。但上述三项 B12 test names 在当前同名 LifecycleTest 中确实不存在。
- Current onCreate 直接创建并启动匿名 `TrackingService-Startup` thread；阶段只靠 `serviceDestroyed` / interrupt 检查，没有 active Service instance owner token。
- Current onDestroy 先 close registrationGate、super/log，然后才在 `lanDispatchGate.closeService()` callback 中设置 `serviceDestroyed=true`；之后还要关闭 Transfer/Pairing resources 才 interrupt startupThread。存在 teardown 已开始但 startup worker 仍可能继续的窗口。
- CrossPlatform onCreate 先设置 `activeStartupServiceInstanceId=serviceInstanceId`，所有 stage/terminal/READY writes 通过 `ownsStartupState()` 精确检查；worker start 也检查 owner。
- CrossPlatform onDestroy 在 `super.onDestroy()` 前、`rescueLock` 下早期设置 `serviceDestroyed=true`，对当前 owner 发布 DESTROYED、取消 Listener retry、关闭 PathPlan admission；后续 `publishStartupReady(false)` 和 `recordStartupTerminal("DESTROYED")` 也受 owner fence 保护。

### 处置
`B12` 不是未验证项，而是 `STARTUP_SERVICE_INSTANCE_OWNERSHIP / MEDIUM_PRIORITY_SELECTIVE_CANDIDATE`。吸收重点是最小的 owner token + early destroy fence + READY/terminal/stage write gate，不是整份 TrackingService 替换。先将 52/82 项候选 LifecycleTest 与当前分散的 14 项同名测试及其他 lifecycle tests 跨文件去重，再决定新增测试集。

必需测试：
1. old instance late terminal write 被拒绝；
2. old instance late stage READY write 被拒绝；
3. stale instance 不能 publish startupReady=true；
4. stale instance 不能启动第二个 startup worker；
5. owner id 必须是精确且非空的 instance id；
6. onDestroy 一开始就 fence callbacks/worker，再进行耗时 teardown；
7. service restart 后新 owner 能正常完成 startup，不被旧 owner 阻塞；
8. startup retry 只对 FAILED/INTERRUPTED/ABORTED terminal outcomes 触发，不重复 READY/RUNNING/NOT_STARTED。



## 4.15.1 B01–B11 — Startup failure recovery decision matrix（候选部分实现，需补预算）

当前 integration `TrackingService.java` SHA `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`：
- onCreate 创建一次性 `startupThread`；
- 每个阶段检查 `serviceDestroyed` / interrupt；
- catch 只记录异常，worker 退出；
- 没有 `startupOutcome`、`shouldRetryStartupInitialization()`、`retryFailedStartupInitialization()`，也没有统一 READY gate；
- 后续 selfHeal 主要修 Listener/Network，不会重启失败的完整 Startup Worker。

CrossPlatform 候选 `TrackingService.java` SHA `8aeaad3e948101b33b96a433397d3ed4d30f9d61`：
- `shouldRetryStartupInitialization(ready,workerAlive,destroyed,outcome)` 只允许 terminal `FAILED/INTERRUPTED/ABORTED` 重试；
- `selfHeal()` 先 defer startup worker still running 的请求；worker 结束后只 replay 一个 pending self-heal；
- `retryFailedStartupInitialization()` 在 READY=false、worker 已结束、Service 未销毁、terminal outcome 可重试时重启原初始化顺序；
- B01–B11 decision matrix test 验证 READY/RUNNING/NOT_STARTED/UNKNOWN/null 不重试，FAILED/INTERRUPTED/ABORTED 可重试。

**缺口：**候选没有 per-Service retry count/max attempts/explicit backoff budget。若每次后续 selfHeal 都可重新启动 worker，持续失败时可能反复初始化。不能把候选当前逻辑直接判为完整有界恢复。

建议修复：
1. Startup Retry Budget 独立组件，按 Service Instance/Startup Epoch 记录连续失败次数；
2. 只由真实失败终态和有效恢复事件触发，不周期扫描；
3. bounded exponential backoff + max attempts；新的有效 Network/Permission/Foreground state change 可按策略重置或重新开放；
4. 同一时间最多一个 startup worker；startup worker 运行期间的 selfHeal 只 coalesce 一个 pending event；
5. READY 必须同时满足 foreground promotion、Network observers、Service owner current；
6. 达到 max attempts 后记录明确 terminal/degraded 状态，不无限重启；用户主动重启或新的明确恢复条件才重新开放预算；
7. 10-minute report watchdog 不得成为启动恢复的唯一触发源，也不得新增 10-minute listener/startup polling。

验收：FAILED/INTERRUPTED/ABORTED 各自的 retry eligibility、max attempts、backoff、event reset、duplicate selfHeal coalescing、stale owner no-op、READY 不重复初始化、永久失败降级、Service destroy 立即停止。



## 4.15.2 F45 触发时机：候选 retry 只从 selfHeal 入口检查，不由失败终态主动安排

当前和 CrossPlatform 的 `startWatchdog()` 都是 10 分钟 sleep loop，主要检查 `PREF_LAST_SUCCESS_REPORT_TIME` 并调用 `sendReport()`；它不是 Listener/Startup recovery worker，也不应被扩展成新恢复轮询。

CrossPlatform `retryFailedStartupInitialization()` 的调用点在 `selfHeal()`：
- `selfHeal()` 先检查 startup worker 是否仍运行；若运行则设置 `selfHealPendingDuringStartup`，worker 结束后合并一次 selfHeal；
- 若 Startup 未 READY 且 worker 已结束，再检查 FAILED/INTERRUPTED/ABORTED，满足时重新启动 worker；
- Startup Worker catch/finally 记录 terminal outcome；只有启动期间已有 `selfHealPendingDuringStartup=true` 时，finally 才 post `scheduleSelfHeal("startup-settled")`。这个回放的是此前已经到达的 selfHeal 事件，不是每次失败都无条件自动重试。

因此 candidate 能在**下一次 selfHeal 事件**到达时恢复；如果 selfHeal 事件在 Startup worker 运行期间到达，会 coalesce 一个并在 worker 结束后回放；如果失败后没有新的/待处理 selfHeal/network/permission/foreground event，则不会主动安排 retry。当前 selfHeal 由多类事件调度，不应把 10 分钟 report watchdog 当作唯一来源。

F45 推荐策略：
1. Worker 失败终态本身是一次真实事件；按错误分类决定是否安排一个 one-shot retry。
2. 采用 bounded retry budget（例如有限次数，具体次数需结合错误分类/设备证据确定）和 bounded exponential delay；每个 Service Instance 只有一个可替换的 pending retry Runnable。
3. 网络、权限、Foreground/notification、Network observer 等真实状态变化可以取消延迟并立即 re-evaluate；不能靠每秒/每分钟扫描。
4. READY、RUNNING、NOT_STARTED、UNKNOWN、DESTROYED 不重试；FAILED/INTERRUPTED/ABORTED 也必须先检查 error class、remaining budget、current owner。
5. 连续失败达到上限后进入明确 DEGRADED terminal state；只由新的明确恢复条件或用户/系统 Service restart 重开预算。
6. SelfHeal 与 startup retry 共用一个 scheduler/ownership gate，不并行启动第二个初始化线程；startup 中到达的多个 selfHeal 事件合并一个 pending bit。
7. 不新增 10-minute watchdog；现有 report watchdog保持原职责，startup retry 不能依赖它。


## 8. 更正记录追加

- **C-038 / F45 retry trigger precision**：CrossPlatform Startup Worker finally 仅在 `selfHealPendingDuringStartup` 为 true 时 replay `scheduleSelfHeal("startup-settled")`；不是每次 FAILED 都无条件自动重试。没有待处理 selfHeal 时，失败终态等待下一真实 selfHeal 事件。此前“失败终态本身立即调度 retry”的措辞不准确，现按实际调用条件修正。


## 4.15.3 Startup state persistence 的能耗/线程边界

CrossPlatform 候选 `persistStartupStateLocked()`：
- 只在 startup stage/outcome 变化时写入，没有 timer/polling；
- 后台 Startup Worker 用 `SharedPreferences.Editor.commit()` 同步完成当前阶段记录后再继续；
- 主线程的 initial marker / onDestroy terminal marker 使用 `apply()`，避免主线程同步磁盘写；
- `startupFailure` 截断为 256 chars，写入 instance id 和更新时间。

这比周期性写状态或新增 watchdog 好；但 `recordStartupStage/Terminal` 在 `startupStateLock` 内执行持久化，后台 commit 慢时 onDestroy 获取同一 lock 可能等待。吸收前应：
1. 将 owner fence 与可选诊断持久化分离；owner correctness 不依赖 SharedPreferences 成功。
2. 考虑抽出窄接口 `StartupStateStore`，避免把更多诊断状态塞入 TrackingService。
3. 保留只写 stage transition、无周期任务；可用 apply/后台单线程串行写入，但要保证 retry 决策读到正确 terminal outcome。
4. 增加慢磁盘/commit false/Preferences unavailable 时 owner fence 仍正确、onDestroy 不长时间阻塞的测试。



## 4.15.4 B12 与当前分散测试类的第一轮跨文件去重

当前 integration 的相关测试文件已检查：
- `TrackingServiceLifecycleTest.java` SHA `c957452422e7cdd16f0a89399b06e6281a207e46`：14 项 @Test；覆盖 destroy closes ingress/interrupts owned workers、recreated service gets fresh instance identity，但没有 active startup owner / late old-instance stage-terminal-READY write fence。
- `TrackingServiceNetworkCallbackLifecycleTest.java` SHA `4f41ecf9f05f257d53b60875aab9713f22d560aa`：3 项测试，覆盖 callback registration/teardown lifecycle，不覆盖 startup state owner。
- `TrackingServiceNetworkCallbackRegistrationRollbackTest.java` SHA `1f155e47fae9aaac06753cd0d607adc803730e2f`：11 项，覆盖 callback pair registration rollback/retry，不覆盖 startup owner.
- `TrackingServiceTwoInstanceUdpSessionIntegrationTest.java` SHA `9eea744ac3bdfdf34280863584b98d2e82084b37`：2 项 API34 real UDP + isolated SQLite tests；创建两个独立 Service，等待各自 startup worker 完成后主动 quiesce callback/listener，再构造 synthetic two-node topology。它证明双 Service 身份/DB/UDP session 隔离，但没有重叠 startup worker、old owner late write、stale READY 或 stale worker restart。
- `TrackingServicePrimaryListenerUdpLoopIntegrationTest`、`TrackingServiceNetworkSnapshotIntegrationTest` 覆盖 Listener/Network snapshot 真实集成，不覆盖 Startup owner token。

结论：B12 三项 owner-fence tests 在当前分散测试类中没有找到等价覆盖。保留这些现有测试，不要把候选 82 项全部搬进同名文件；只适配 B12 三项和必要的 startup retry budget tests，并在双 Service integration test 中增加“旧 Service worker 被新 owner 替换后不能继续发布/启动”的真实实例场景。

- **C-039 / B12 cross-file dedupe**：当前 TwoInstance UDP test 只在两个 Service 各自 startup 完成后才建立拓扑，不等于 B12 的 overlapping/stale startup owner test；不可把它标为 B12 已覆盖。


## 4.16 U01 — Android/Python canonical JSON byte parity（当前源码精确对照）

Current blobs:
- Android `LanP2pProtocol.java` SHA `e453ba0574dd23b85d4b01756e89372da0c3eda5`：
  - `canonical(JSONObject)` 用 `Collections.sort(keys)`；
  - key/value string 都用 `JSONObject.quote()`；
  - arrays preserve order；
  - integer-only number validation 已存在。
- Python `lan_p2p_core.py` SHA `0d947c83e3eb334c735b4c14506799d3bf06334d`：
  - `json.dumps(fields, sort_keys=True, separators=(",", ":"), ensure_ascii=False)`；
  - integer-only canonical number validation 已存在。

确定差异：
1. Android API30/34 `JSONObject.quote()/JSONStringer` 会对字符串中的正斜杠 `/` 做反斜杠转义；Python `json.dumps(... ensure_ascii=False)` 不转义 `/`。例如字符串 `https://host/a` 的 canonical UTF-8 字节不同。
2. Java `String.compareTo/Collections.sort` 按 UTF-16 code unit 排序；Python 字符串排序按 Unicode code point。含非 BMP key 与 BMP 私用区 key 混排时，排序顺序可能不同。
3. 两端对 fractional/NaN/Infinity/out-of-range integer 已有拒绝策略；不要把 U01 误写成所有数字都不一致。

当前测试覆盖边界：
- `tests/test_lan_p2p_core.py` `LanP2PUnicodeEnvelopeParityTests` 只验证 Python 拒绝 unpaired surrogate、Android 源码存在递归 Unicode scalar validation；没有实际 Android HMAC canonical byte golden vector。
- `LanP2pProtocolAdmissionTest.java` 覆盖 peer/message id Unicode admission，不覆盖 slash escaping 或非 BMP object-key sorting。
- Audit U30 六种 packet type 的 codec tests 可作为扩展向量基础，但需检查其是否真正覆盖 slash/non-BMP key；不能把 packet-type coverage 当作 canonical-byte parity proof。
- 当前尚无 API30/API35 Android runtime ↔ Python 双向 HMAC golden-vector 测试。

建议修复：
- Android 不再调用 `JSONObject.quote` 作为 canonical string writer；实现小型 canonical JSON writer，严格匹配 Python当前格式：不 escape slash、escape quote/backslash/control chars、非 ASCII scalar 直接 UTF-8、对象 key 按 Unicode code point 排序、数组顺序不变、整数十进制、bool/null 小写。
- Python保留现有 `json.dumps` 作为 reference encoder，或两端共同切换到明确标准；不要只改一侧。
- 若未来允许 float，必须先定义两端统一 number canonicalization；当前 integer-only boundary 应保留。
- 不改变 HMAC key derivation/domain separation、packet schema、fixed target semantics。

必需测试向量：
1. URL/path slash：`https://example.test/a/b?q=x/y`。
2. quote/backslash/control chars：`"\\\n\t\u0001`。
3. non-BMP value（emoji）与 BMP U+E000 + U+10000 两个 object keys 的排序。
4. nested object/array、null/bool/int、unknown extension fields。
5. 六类 packet：peer.hello、peer.ack、chat.message、chat.ack、chat.fragment、chat.fragment.ack。
6. Android API30 + API35 实际运行时和 Python 互相 encode/decode，逐字节 canonical bytes 与 HMAC 都一致。
7. 负向：unpaired surrogate、fractional/NaN/Infinity/out-of-range number、malformed UTF-8、duplicate keys policy。

历史审计结论：`U01 / HIGH / CURRENT_SOURCE_CONFIRMED / CROSS_LANGUAGE_GOLDEN_TEST_MISSING`（当时状态）。这是协议兼容/消息可靠性问题，不是已证明的 HMAC authentication bypass。

**Current disposition (2026-12-27; supersedes only the test-missing status above):** Integration commits `f8a9b5e0` and `cd9650f1` corrected Java code-point key ordering and slash escaping. Shared fixture `app/src/test/resources/lan_p2p_chat_vectors.json` now covers all six v2 packet types, URL/script slash sequences, Chinese/newline and U+E000/U+10000 mixed extension keys; Python and Robolectric Android independently encode/decode the same exact wire/HMAC bytes. v1-tagged chat and legacy plaintext are rejected by the v2-only decoder. Exact tested HEAD `0eb79f960a584c5a3b7b9048c848d745f92f14e0`, Run #52087552403: Android 720/720 and Python 688 passed/1 skipped. The Android vector test uses Robolectric, not ART; API30/API35 ART vectors, quote/backslash/all C0 controls, malformed UTF-8 and duplicate-key policy remain open. U01 is therefore `PARTIALLY_FIXED / ART_VALIDATION_OPEN`, not closed.


---

## 4.17 P0 Listener Backoff / queued Dispatcher task continuation（2026-12-25）

### 4.17.1 当前三服务的 Listener socket 与 Dispatcher worker 生命周期

当前 integration runtime baseline 69a035fa... 的相关 Blob：

| 文件 | 当前 integration SHA | P0 Primary branch SHA | 结论 |
|---|---|---|---|
| server2.py | 72b4709d5a78583af022e0e034a161dc44978d91 | 同 SHA | 完全相同 |
| chat.py | a52f3fec6ee8e3d13955513bd99b5cc168c4c87c | 同 SHA | 完全相同 |
| rescue2.py | 018cb187a811c0ffe89ed58e1fec23bf09648ed4 | 80817b4dfb5b5e39d197c0d627440f62950abaab | 当前版本有后续诊断增量，不能覆盖 |
| lan_p2p_core.py | 0d947c83e3eb334c735b4c14506799d3bf06334d | 4a88d97316b09e64662001592de1b902d457549c | 当前版本有后续存储/端口等增量，不能覆盖 |
| tests/test_lan_p2p_core.py | f95f00d858bdf42855883b1fdceabce3e2ae2860 | ae7e6b32e6a2c74771200b59c9d4de0d1f522640 | P0 测试集不在当前主线；逐项选取 |

当前三服务都使用共享的 BoundedPacketDispatcher，每个进程内 ACK、Peer、Message 三个有界 Worker Lane 在首次提交时启动。UDP Listener socket 失败并重绑定时，不会关闭整个 Dispatcher；已提交的 durable Message task 可以继续运行。这是有价值的职责隔离：Listener socket 生命周期不应取消已经接收并进入有界队列的 Inbox 持久化任务。

### 4.17.2 P0-4：旧 Listener 重绑定后，旧 Message task 仍完成 Inbox 持久化

P0 测试 test_p0_4_old_dispatcher_tasks_finish_persistence_after_listener_rebind 位于 P0 branch fix/p0-ts-net-01-primary-ingress-lease-20261203 的 tests/test_lan_p2p_core.py，Blob ae7e6b32e6a2c74771200b59c9d4de0d1f522640，约 lines 9080–9148。当前同名测试文件 Blob f95f00d858bdf42855883b1fdceabce3e2ae2860 没有该测试。

测试场景：
1. 第一个 chat.message 进入 Message Lane；_claim_chat_message 已完成 durable Inbox claim 后，测试 Barrier 暂停 Handler。
2. 第二个消息进入同一有界 Message Lane 的队列。
3. 注入 Listener recvfrom 失败；Listener 退出接收循环、等待 backoff、在 finally 关闭旧 Socket，再绑定并发布新 Socket。
4. 新 Listener 已重绑定后，释放第一个 Handler；两个 queued Message task 都完成 Inbox 持久化。
5. 两个 Handler 仍持有旧 Socket 引用，尝试通过已关闭的旧 Socket 发 ACK；OS send 失败，服务 Handler 捕获 OSError。测试通过 .closed-send marker 观察到调用发生。

正确结论：该测试证明旧 Listener 代际的 durable Inbox work 不因 Socket 重绑定而被取消；它不证明旧 Socket 仍有发送授权，也不证明 ACK 成功送达。旧 Socket 已关闭，测试观察到的只是一次失败的 sendto 尝试。不要把它描述为“旧 Listener 可以在新 Listener 启动后继续发送”。

候选价值：TEST_ONLY_SELECTIVE_CANDIDATE，建议适配到当前三服务代码，保留“重绑定后 Inbox claim 仍完成”的行为。适配时必须：
- 把测试发送端固定绑定的 UDP 8887/8888/8889 改为动态端口（此场景发送的是 chat.message，当前 Handler 不要求源端口属于 Discovery port allowlist）。
- 用动态 Listener bind port 和独立临时 SQLite；不要依赖宿主机固定端口。
- 明确记录旧 Socket 已关闭，再释放被阻塞 Handler。
- 精确断言两个 Inbox row 均 durable；旧 Socket ACK 不得到达发送端；允许记录旧 Socket 上的失败发送尝试，但不能把该尝试当成功。
- tracked_submit 应在确认原始 submit() 成功后才发布 queued marker，避免测试在队列拒绝时误报。
- 保留当前 rescue2.py 诊断行为，不用 P0 旧文件覆盖。
- 运行在当前 integration 精确 SHA；P0 分支最终 CI 曾有 validate-python failure，不能将其写成最终全绿证据。

### 4.17.3 P0-3：Receive backoff 期间旧 Socket 仍可能提供 outbound send 能力

P0 测试 test_p0_3_real_send_entries_use_old_socket_during_backoff 覆盖 chat.py/rescue2/server2 的 v2 send，以及 server2 legacy send。当前三服务源码仍保留 UDP_LISTENER_SOCKET 引用；在 Listener 捕获 receive error 后，异常处理先执行 5s/10s backoff sleep，之后才进入 finally 清理：
- UDP_LISTENER_SOCKET 在 sleep 期间仍指向旧 Socket；
- UDP_LISTENING/UDP_OK 也在 finally 才变 false；
- send entry 可以在 backoff 窗口内取得旧 Socket 并完成一次实际 UDP send（前提是该 Socket 的 send 方向仍可用）；
- 进入 finally 后 Socket 才关闭，下一代 Listener 才能绑定并发布。

这与 Android Path/Listener Lease 语义不同，不能直接移植成“旧 Listener Lease 在撤销后仍可发送”。对 Python 服务而言，receive failure 后 Socket 可能仍具备 outbound send 能力，但接收就绪和发送 Socket 可用是两个不同状态。处置：CONDITIONAL_TEST_ONLY / SEMANTICS_REVIEW。若保留旧 Socket outbound send，需要独立的 send_socket_available/generation capability；不得继续把 receive-ready 报告为 true。

### 4.17.4 P0-2 readiness 断言需要反转：当前 server2 在 Listener backoff 窗口报告 stale READY（新增 U40）

当前 integration server2.py SHA 72b4709d5a78583af022e0e034a161dc44978d91：
- udp_listener() bind 后设置 UDP_LISTENING=True；
- recvfrom 失败后进入外层 except，先 time.sleep(5)；
- 只有异常 sleep 完成后才执行 finally，将 UDP_LISTENING=False 并关闭 Socket；
- health_server() 在 sleep 期间读取到 UDP_LISTENING=True，因此只要 DB 查询成功，仍返回 HTTP 200 / ready=true。

CrossPlatform Stage0 server2 SHA a03c8ee79e9cd2dba1c37073ffc55c1619ca239f 也有相同时间窗口：异常分支先 sleep，再到 finally 设置 UDP_LISTENING=False 并清除 _V2_LISTENER_READY_EVENT。它增加了 /health liveness 与 /ready readiness 分离及 Dispatcher readiness，但静态测试 test_python_services_expose_distinct_liveness_and_readiness 只检查源码中存在两个 endpoint 和 dispatcher.is_ready，没有验证真实 receive failure/backoff 窗口；所以不能认为它已修复 stale READY。

P0 test_p0_2_server2_health_reports_ready_during_real_listener_backoff 把 backoff 期间仍返回 ready=true 当作正确行为。这个断言应反转：进程/HTTP liveness 应保持 alive=true；UDP ingress readiness 应立即变为 false，而不是等 backoff sleep 结束。若旧 Socket 仍允许 outbound send，应单独报告 send capability，不能把它混成 Listener ingress readiness。

新增发现：U40 / SERVER2_STALE_READINESS_DURING_RECEIVE_BACKOFF / MEDIUM / CURRENT_SOURCE_CONFIRMED。

建议修复/测试：
1. receive loop 发现不可恢复错误时，先发布 ingress-not-ready（并清除 Listener Ready Event），再进入 retry delay；不能等 finally。
2. liveness endpoint 仍报告进程 alive，HTTP health server 继续响应。
3. readiness endpoint 返回 not-ready/503，明确 udp_ingress_status=retrying 或 not_listening。
4. 若决定允许旧 Socket 在 backoff 中继续 outbound send，独立暴露其 generation/availability；重绑定后旧代 Socket 绝不能被新发送入口获取。
5. 通过真实 subprocess + injected recvfrom failure 验证 failure→backoff→rebind 全过程；HTTP health port 与 UDP Listener port 都使用动态端口，避免固定 8081/8888 冲突。
6. 验证 finally/Stop Event/启动失败/端口占用分支均正确清理 Ready Event 和 Socket owner。
7. 对 chat.py/rescue2.py 做同样的 liveness/readiness 状态审查；不能因 server2 的 /health 修复就宣称三服务一致。

### 4.17.5 P0 Listener Admission contract tests 的处置补充

P0 独有静态文件 tests/test_ts_net_01_primary_listener_admission_contract.py SHA a2eb86dd14a804d4c10d04a8084828d1810f3b4d 有 12 项。此前已确认 PathPlan admission、no-path/no-polling、Generation-before-owner-revoke、Primary admission、multicast Lease ordering 与 CrossPlatform 候选重叠；不整文件复制。

本轮确定：
- test_no_path_returns_before_start_and_live_listener_does_not_poll 的“不轮询”原则与当前真实 Primary Listener idle-blocking test 一致；Path admission 语义仍需 F02 吸收。
- test_thread_start_failure_has_recovery_without_receive_loop_finally、test_prestart_handoff_cannot_drop_the_only_primary_restart_trigger、test_http_report_failure_does_not_restart_udp_listener、test_hotspot_and_network_path_events_can_wake_an_absent_primary 是需要继续跨文件映射的独立测试意图；本轮未将它们标成已覆盖。
- P0 旧 Listener Socket 在 backoff 期间发送的策略与 Android Listener Lease 退休语义不同；只可作为 Python 三服务独立状态模型候选。
- P0-2 readiness test 的断言方向错误，必须按 U40 重新设计，不能原样吸收。

---

## 4.18 P0 Primary Listener failure/handoff/event admission contract（2026-12-25）

### 4.18.1 Thread.start failure：当前主线缺少无 receive-loop 的恢复入口（F46）

精确源码：
- Current integration TrackingService SHA：9a5cc9075b8cb39fc27b44c8a13276e505bd76b9。
- P0 Primary TrackingService SHA：42b94d5f778d8e567b11dfa28399823b935f502e。
- CrossPlatform TrackingService SHA：8aeaad3e948101b33b96a433397d3ed4d30f9d61。
- P0 static contract test SHA：a2eb86dd14a804d4c10d04a8084828d1810f3b4d，method test_thread_start_failure_has_recovery_without_receive_loop_finally。

当前主线 Primary Listener 的 start catch：revoke Listener resource、清理 active Instance/Thread/listening flag、从 ListenerRuntime 移除 Instance，然后直接 throw startFailure。它没有调用 lanChatListenerRetryBackoff.recordFailure()，也没有安排 Primary retry Runnable。Thread 从未成功 start，因此 receive-loop finally 永远不会运行，也没有 finally 可安排恢复。该异常可能由外层网络刷新捕获，但没有自动 Primary recovery guarantee。

P0/CrossPlatform 候选行为：
- 如果 captured listenerGeneration 已落后于 lanSocketGeneration，则把它当作 Path handoff，触发一次新的 Primary admission，不给旧 generation 记失败预算。
- 如果 generation 仍相同、Service 未销毁、slot 已清空，则记录一次 RetryBackoff failure，安排单一 replaceable delayed retry；达到 NO_RETRY 时等待新 Path Event，不无限循环。
- CrossPlatform 候选还在 retry Runnable 执行时复核当前 Service/Path/Listener slot identity。

处置：F46 / PRIMARY_LISTENER_THREAD_START_FAILURE_RECOVERY / CURRENT_GAP / MEDIUM。P0 test 目前是静态源码 contract，不是实际 Thread.start fault injection；CrossPlatform LifecycleTest 也没有命中 listener-thread-start-failed 的专门 runtime test。吸收前必须增加窄测试 seam（例如可注入 Primary Listener Thread factory/start operation），覆盖：
1. Thread.start 抛 RuntimeException 后旧 Instance/Owner/Lease/MulticastLock 全部清理；
2. same generation 只消耗一次 retry budget，并只排一个 Runnable；
3. retry 被新 Path Generation 替代时旧 retry 不得抢占；
4. Service destroy/Registration close 后不安排 retry；
5. budget exhausted 等待 Path Event，不新增周期轮询。

### 4.18.2 Pre-start handoff：当前两个分支清理后没有补发新 Primary admission（F47）

当前 integration startRescueListener()：
- listenerInstance.attachThread(listenerThread) == false 时 revoke resource、清理 active Instance、removeInstance，然后直接 return；
- startAllowed == false 时做同样清理，然后直接 return；
- 两个分支都没有比较 captured listenerGeneration 与当前 lanSocketGeneration，也没有在旧 Instance slot 清空后补触发新 admission。

P0 与 CrossPlatform 候选都在清理后执行 generation comparison：若 Service 仍存活且 captured generation 已变化，调用 triggerRescueListener()。原因是 Path callback 可能已经在旧 Instance 占位时尝试过启动；callback 被旧 Instance 的 active flag 阻挡；若之后 attach/start 被拒绝，若不补发触发，新的完整 Path Plan 不会自动获得 Primary Listener。

CrossPlatform runtime test：
- TrackingServiceLifecycleTest.java SHA 6daff31e137299e6f383c6e85f8c2854e63ad762；
- pathGenerationChangeBeforeWorkerAttachCompletesPrimaryHandoff；
- 使用 HandoffBeforeThreadAttachService 的 deterministic seam，在 attach 前发布 replacement Path Set，验证新 Primary Socket/Lease 建立，旧 Path Lease 消失。
当前 integration 同名 LifecycleTest SHA c957452422e7cdd16f0a89399b06e6281a207e46 没有该测试，也没有两个 generation re-trigger 分支。

处置：F47 / PRIMARY_PRESTART_HANDOFF_RETRIGGER / CURRENT_GAP / MEDIUM-HIGH。建议只提取两处 generation-checked re-trigger 和 runtime test，不覆盖 TrackingService。测试必须区分：
- Path generation 变化：清理旧 Instance 后应触发新 admission；
- generation 未变、attach 失败：只清理/记录，不无限立即重试；
- Service destroy：不触发；
- Path Plan incomplete/no usable primary：Admission Policy 拒绝，不得 pathless fallback。

### 4.18.3 Network/Hotspot event 对 absent Primary 的恢复缺口（F48）

当前 integration：
- refreshLanChatListenerPathPlan() 负责完整 Path Plan 发布、旧 Path retirement 和 Secondary reconciliation，但没有在“新 Plan 已完整、没有 active Primary”时启动 Primary。
- refreshWifiLanTransport() 在 wifiLanFingerprint == null 或 fingerprint unchanged 时更新 fingerprint 后直接 return；没有检查 Primary 是否缺失。
- registerLanHotspotStateReceiver() 在事件后刷新 Path Plan 和 Transfer TCP listener，但没有触发 Primary admission。
- 因此当 Primary Listener 因启动/失败/销毁竞态而缺失，而新的 Network/Hotspot callback 带来相同 Wi-Fi fingerprint 或仅新增 AP candidate 时，Path Plan 可以正常刷新，但不会因此补建 Primary Listener。

P0 Primary TrackingService SHA 42b94d5f：
- hotspot event 在完整 Path Plan 发布后检查 lanChatPathPlanReady、currentPlan.primary()!=null、!isListeningForRescue，再触发 Primary；
- Wi-Fi fingerprint unchanged 分支也检查完整 Path Plan 和 Listener missing 后触发；
- changed branch 继续执行原 Generation handoff，不双重启动。

CrossPlatform TrackingService SHA 8aeaad3e：
- Path Plan refresh 支持 allowPrimaryListenerStart 参数；一般完整计划发布后可 admission；
- Network coordinator 的 fingerprint reconciliation 使用 false 避免重复 start，随后统一检查 isPrimaryListenerMissing()；
- Hotspot callback 进入 coalesced Path Reconcile，稳定 Soft AP 状态才更新 snapshot；reconcile 完成后可唤醒缺失 Primary。
- 候选实现优于直接把 P0 hotspot receiver 方法整体复制，因为它保留 Registration Gate 和 Soft AP transitional state filtering。

处置：F48 / ABSENT_PRIMARY_EVENT_WAKE / CURRENT_GAP / MEDIUM。需要当前主线测试：
1. 同一完整 Wi-Fi Path Plan、Primary missing，收到一次 Network callback，创建唯一 Primary Listener；
2. Wi-Fi fingerprint 不变但 Primary missing，也要恢复；
3. Hotspot stable ENABLED / TETHER event 新增 AP Path，Primary missing，完成一次 admission；
4. ENABLING/DISABLING/UNKNOWN 不触发 snapshot/admission；
5. 已有 current Primary 时重复 callback 不 churn Socket/Lease；
6. 无完整 Path Plan/无可用 LAN Path 时不启动 pathless Listener；
7. maintenance executor rejection 时只 coalesce 有界重试，不加周期扫描。

### 4.18.4 HTTP report failure 与 LAN Listener 的跨平面耦合（F49）

当前 integration 与 CrossPlatform 候选的 sendReport() failure branch 都在 consecutiveFailures >= 1 && !serviceDestroyed 时调用 triggerRescueListener()，随后 fetchRemoteConfig()。P0 Primary branch 删除了这个 Listener trigger，并明确区分 HTTP/report reachability 与 local LAN UDP ingress。

该调用只在 Listener 已不运行时才会实际启动，但 HTTP/Internet/server outage 与本地 LAN Path/Listener 状态没有因果关系。它可能在远程上报失败时无端启动本地 Listener，违背事件来源隔离并增加无关唤醒。不能把“任意外部失败”当成 LAN Listener recovery event。

处置：F49 / REPORT_FAILURE_RESTARTS_PRIMARY_LISTENER / CURRENT_CROSSPLATFORM_GAP / LOW-MEDIUM。只移除 sendReport failure branch 的 triggerRescueListener，保留 fetchRemoteConfig 和现有 report retry；测试在 Primary 缺失时注入 HTTP failure，确认 report path 不启动 Listener。真实 Network/Hotspot/Path callback 仍负责本地 Listener admission。

### 4.18.5 P0 admission contract 12 项的当前处置更新

| P0 contract test | 当前结论 |
|---|---|
| startup readiness after complete Path snapshot | 设计由 PathPlan publish gate 支持；当前需结合 F02 admission 复核 |
| no Path returns before start / live listener no polling | no-polling 已有当前 Primary Listener idle-blocking runtime test；Pathless admission 仍是 F02 gap |
| generation before Path owner revoke | 当前 PathLifecycle/Path Write Gate 已有测试，不重复 |
| generation before handoff owner revoke | 当前 generation retirement tests 已覆盖主要顺序，不重复 |
| reject sentinel before socket start | 当前无完整 AdmissionPolicy，F02 gap |
| multicast lock after ingress Lease capture | 当前 Listener/DispatchContext 相关测试已覆盖主要 lease ordering；仍需与最终 admission组合 |
| failure backoff snapshots stop intent | 需要结合当前 Listener Instance/Retry tests，候选状态保护可选择性吸收 |
| retry is single replaceable and cancelled by new admission | 当前主线有部分 pending retry slot/identity保护；需单独检查主 Listener retry implementation，不把 P0旧实现覆盖次级 role budget |
| Thread.start failure recovery | F46，当前直接 rethrow，无 retry；P0 static only，需 runtime fault injection |
| pre-start handoff cannot lose only restart trigger | F47，CrossPlatform runtime test 有，当前缺代码/测试 |
| HTTP report failure does not restart UDP Listener | F49，当前和 CrossPlatform 都仍有 trigger，P0 static test发现 |
| Hotspot/Network event wakes absent Primary | F48，当前 PathPlan refresh 不保证启动 absent Primary；需真实 callback test |

## 8. 更正记录追加

- C-043 / Primary Thread.start failure：此前将 current Primary Thread.start 误判为已有恢复；实际 current catch 直接 rethrow，只有 Secondary worker catch 有 retry。新增 F46。
- C-044 / Pre-start handoff：current attachThread=false 与 startAllowed=false 都清理后直接 return；P0/CrossPlatform 有 generation-checked re-trigger。新增 F47。
- C-045 / Absent Primary event wake：current PathPlan refresh 不自动 admission；Wi-Fi fingerprint unchanged branch早退，Hotspot receiver不触发 Primary。新增 F48。
- C-046 / HTTP report failure coupling：current 与 CrossPlatform sendReport failure 都触发 Primary Listener；P0 移除该无因果耦合。新增 F49。



---

## 4.19 P0 Listener failure accounting / MulticastLock / retry scheduler contract（2026-12-25）

### 4.19.1 Failure accounting bug：self-revoke 被误判成 external stop（F51）

精确源码：
- Current integration TrackingService SHA 9a5cc9075b8cb39fc27b44c8a13276e505bd76b9；LanChatListenerRetryBackoff SHA 64316f821b7d727cd65f89d61309c3d487d0f3fc。
- CrossPlatform TrackingService SHA 8aeaad3e948101b33b96a433397d3ed4d30f9d61；RetryBackoff SHA dd91875781871b949a95e886ab7c7f2c735727e7。
- P0 Primary TrackingService SHA 42b94d5f778d8e567b11dfa28399823b935f502e；其 RetryBackoff Blob 与当前相同。
- P0 static contract test SHA a2eb86dd14a804d4c10d04a8084828d1810f3b4d，method test_failure_backoff_snapshots_stop_intent_before_own_cleanup_revokes_instance。

当前 revokeLanChatListenerResource(instance) 的 revoke Runnable 首先调用 instance.requestStop()，随后撤销 Listener Lease/Owner。当前 Primary receive-loop finally 的顺序是：
1. revokeLanChatListenerResource(listenerInstance)；
2. 关闭 Socket、移除 Instance；
3. 在 failure accounting 条件中检查 !listenerInstance.isStopRequested()；
4. 只有条件成立才 recordFailure()。

因为步骤 1 已经由自身 cleanup 将 stopRequested 设为 true，步骤 3 对普通 receive/bind/Lease failure 也为 false，导致 failureCount 不增长。当前 nextDelayMs() 因此反复返回初始 5s；虽有 handler.postDelayed，但 backoff 永远不会指数增长，且没有 max attempts。

CrossPlatform candidate 虽新增 MAX_CONSECUTIVE_FAILURES=5、NO_RETRY 和 shouldRetry()，但 finally 仍在 revoke 后检查 listenerInstance.isStopRequested()，所以普通失败同样无法增加计数；五次失败硬上限实际上不可达。P0 的修正是先捕获 stopRequestedBeforeCleanup，再 revoke，然后使用快照判断是否属于 external stop。

吸收不能只复制 P0 的一行快照。为避免旧 Listener failure tail 污染新 Listener retry budget，建议组合：
- cleanup 前 snapshot external stop intent；
- Path Write 下 revoke exact Owner/Lease/socket；
- 在 rescueLock 内复核 captured generation 仍 current、Service 未销毁、active Primary slot 仍为空、旧 failure 属于当前 Listener；
- 只有 genuine failure 且 no replacement owner 时 recordFailure；
- retry count 达 5 时 NO_RETRY，等待新 Path Event/user refresh；Path Change reset；
- single pending retry Runnable 的 identity/replace/cancel；旧已出队 Runnable 不得重新 admission。

必需测试：
1. 正常 recv/bind/Lease failure：cleanup 前 stopRequested=false，cleanup 后仍记录一次 failure；
2. Service destroy/intentional handoff：cleanup 前 stopRequested=true 或 generation changed，不记 failure；
3. old Listener delayed finally 在 replacement READY 后恢复：不能增加 replacement failureCount；
4. 五次连续真实失败后达到 NO_RETRY，不再安排 retry；
5. 新 Path Generation 或成功捕获 exact ingress Lease 按定义 reset budget；
6. retry Runnable 已 dequeue 后被新 admission/destroy cancel，旧 Runnable identity check no-op；
7. 失败后只存在一个 replaceable retry，不能产生多个 Handler callback。

处置：F51 / CURRENT_AND_CROSSPLATFORM_BUG / MEDIUM-HIGH。必须修正 stop-intent snapshot 与 owner/generation serialization 后，CrossPlatform 的 max-attempt budget 才有意义。

### 4.19.2 MulticastLock 应在当前 ingress Lease 捕获后 acquire（F50）

P0 contract test test_multicast_lock_is_acquired_only_after_ingress_lease_capture 明确要求：
- LanChatDispatchContext.capture() 成功；
- primaryIngressContext.isCurrent() 仍 true；
- 然后才 acquire MulticastLock；
- Acquire 仍发生在 listenerThread.start() 前，确保真正开始 receive 前已持有锁。

当前 integration TrackingService SHA 9a5cc907... 的 startRescueListener() 在 Instance admission 后很早就 acquire MulticastLock（method line 69），而 LanChatDispatchContext.capture() 位于之后（约 line 171）。CrossPlatform candidate 也是 acquire 在 capture 前（约 line 83 vs 185）。P0 SHA 42b94d5f... 则在 Context capture/currentness 检查后 acquire（约 line 176 vs 195）。

当前顺序意味着在 Socket 创建、bind、Lease 注册、Context capture 之前就持有 MulticastLock；如果中途失败，锁会在 cleanup 时释放，但启动失败/阻塞窗口会无必要延长锁持有时间。它不是已证明的消息安全绕过，而是 Listener resource admission 与无线能耗边界问题。

处置：F50 / SELECTIVE_ENERGY_CANDIDATE / LOW-MEDIUM。只调整 acquire 时点，不把 MulticastLock acquire 放进 Path Write Gate；要求 exact Listener Instance/Lease/Owner/DispatchContext current 后、Thread.start 前 acquire。测试：Admission rejected/Socket bind failure/Lease capture failure 不获取锁；正常启动只 acquire 一次；destroy/retire release exactly once；Path A handoff 不误释放 Path B/新 Instance 的锁。

### 4.19.3 Single replaceable retry scheduler：当前主线仍是匿名 Handler Runnable

当前 integration：
- TrackingService 没有 scheduleLanChatListenerRetry()/cancelLanChatListenerRetry()；
- 没有 pendingLanChatListenerRetry identity slot；
- receive-loop finally 每次直接 handler.postDelayed(anonymous Runnable, retryDelayMs)；
- onDestroy 依赖 removeCallbacksAndMessages(null)，无法对已出队 Runnable 做对象身份验证；
- retry helper 没有与新 Listener admission 共用的单一取消入口。

P0 与 CrossPlatform 候选均有 pendingLanChatListenerRetry、schedule/cancel helper；新 admission 先 cancel 旧 deadline；Runnable 执行时检查 pending identity；Service destroy 在 teardown 前取消。当前 LanChatListenerRetryBackoff 没有 max attempts/NO_RETRY/resetForPathChange，CrossPlatform 增加了这些 API，但由于 §4.19.1 的 stop-intent bug，failure count 目前仍不能正确增加。

处置：与 F07/F46/F51 同批，不再新增重复 feature ID。保留当前 secondary listener role/path retry budgets；Primary retry scheduler 使用单一 replaceable slot、Service/Path/Generation/Instance identity checks 和 bounded attempt budget，不增加第二套周期 scheduler。

### 4.19.4 P0 contract 6/7/8 的证据状态

| Contract | 当前主线 | CrossPlatform | P0 |
|---|---|---|---|
| MulticastLock after ingress Lease | acquire 在 DispatchContext capture 前 | 同样在 capture 前 | capture/current 后、Thread.start 前 acquire |
| Snapshot stop intent before cleanup | revoke/requestStop 后才读 isStopRequested，普通失败不计数 | 同样的顺序 bug；MAX_FAILURES 因而不能生效 | 有 snapshot；仍需与 current-owner/generation guard 合并 |
| Single replaceable retry | 匿名 postDelayed；无 pending identity slot；dequeued Runnable 无身份复核 | 有 pending identity slot/cancel helper 和执行时身份检查 | 有 pending identity slot/cancel helper 和执行时身份检查 |



---

## 4.20 U39 Endpoint Observation Provenance × U28 Recovery Snapshot（2026-12-25）

### 4.20.1 当前源码事实与竞态闭环

当前 integration baseline 69a035fa...：
- lan_p2p_core.py SHA 0d947c83e3eb334c735b4c14506799d3bf06334d；
- server2.py SHA 72b4709d5a78583af022e0e034a161dc44978d91；
- record_peer() lines 128–188；
- list_due_outgoing_peers() lines 698–738；
- load_pending_outgoing_for_peer() lines 880–916；
- list_known_peer_snapshot() lines 1299–1319；
- complete_peer_challenge() lines 1410+；
- server2 recovery worker lines 1433–1640。

当前 record_peer() 的单行表约束为 PRIMARY KEY(receiver_scope, peer_id)，没有 Endpoint Observation timestamp/sequence。函数在 Handler 实际执行时取 now=time.time()，并将 endpoint_ip/port、last_seen_at 无条件更新为本次 Handler 的输入与执行时间。对同一 Peer：
- peer.hello 以 status=suspect 写入来源 Endpoint；
- chat.message 在 durable Inbox claim 后也以 status=suspect 写入来源 Endpoint；
- complete_peer_challenge() 对 nonce 绑定的 Endpoint 写 status=active，并更新 last_verified_at/lease_expires_at；
- 延迟完成的旧 chat.message Handler 后写入时，可能覆盖较新 active Endpoint，清除 last_verified_at 并把 Peer status 降为 suspect。

所以 U39 不只是“last write wins endpoint”：它可以撤销一个较新、已通过 nonce challenge 的有效路由。Handler 完成时间不能代表 UDP 观察时间。

### 4.20.2 U39 正确语义边界

1. UDP ingress observation time 必须在 Listener recvfrom 返回后、提交到 BoundedPacketDispatcher 前捕获；不能等排队后的 Handler 开始执行才打时间戳。
2. chat.message、peer.hello 都是认证的入站观察，但它们本身只证明单向来源可达，不能替代 nonce-bound peer.ack 的双向验证。
3. suspect observation 只有在其 ingress observed_at 不早于当前 route 的最新有效观察/验证时，才可按既有策略触发 Endpoint 变化处理；更早的 delayed observation 必须被忽略，不能覆盖/降级较新的 active route。若是更新的 Endpoint observation，继续遵循当前测试约定：新 IP/port 不继承旧 Endpoint 的验证状态，必须重新 challenge。
4. 旧 Message Handler 仍应完成 durable Inbox claim；其 stored ACK 仍发给该消息实际收到的 addr，不应改发到后来的 Endpoint。若 Listener Socket 已关闭，ACK 发送失败由发送方从新 Endpoint 重试；不能因新 Endpoint 而篡改原始消息的 ACK 目标。
5. 多个 Endpoint 都可能分别完成 nonce challenge。若产品需要同时保留多个 active Peer×Endpoint/Path Route，应新增 route table；lan_peers 可继续作为兼容摘要/首选 route。若当前仍采用单行模型，首选 Endpoint 必须由 peer.ack 的 ingress observation time/verification evidence 决定，而不是 Handler commit order。
6. 同一 Endpoint 的重复 suspect observation 可刷新 last_seen/observation time，但不得刷新 last_verified_at/lease；只有匹配 nonce、Peer、IP、port 的 peer.ack 才能激活精确 Route。新 Endpoint observation 继续按现有策略清除旧 Endpoint 的 verified state；本轮修复只防止更旧的 Handler completion 回滚较新的 observation。

### 4.20.3 U39 必需确定性测试

**U39-A / delayed old Message cannot overwrite newer verified Endpoint**
1. t1：Peer P 从 Endpoint A 发出 authenticated chat.message；UDP ingress 捕获 observed_at=t1，Dispatcher 将任务提交到 Message Lane。
2. 测试在 _claim_chat_message 完成 durable Inbox claim 后暂停 A Handler，确保它还未执行 record_peer。
3. t2>t1：P 从 Endpoint B 发出 challenge_only peer.hello，记录 B 为 suspect。
4. t3：本端对 B 发出 nonce-bound challenge，B 返回匹配 peer.ack；complete_peer_challenge 将 B 激活。
5. 释放 A Handler；A 继续完成 Inbox 与 stored ACK 流程。
6. 断言：Inbox 只提交一次；旧 A 观察不能覆盖 B active Route、不能清除 B last_verified_at/lease、不能把 B 降为 suspect；ACK 仍针对原始 A datagram addr；A 只保留为历史/候选观察（若设计保留）。
7. 同一测试分别在 Listener 未重绑定、Listener 已重绑定（旧 Socket closed）两种场景运行，区分 durable persistence 与 ACK transport。

**U39-B / Handler completion order cannot replace ingress observation order**
- 先捕获 A(t1)，再捕获 B(t2)，但让 B Handler 先 commit、A Handler 后 commit。
- Endpoint selection/compatibility summary 必须依据 observed_at/evidence/version，而非 SQL commit 顺序。
- 相同 timestamp 使用稳定 observation sequence/row ID tie-break；不得依赖线程调度。

**U39-C / challenge ACK ordering uses ingress observation time**
- 对同一 Peer 的 A、B 两个 Endpoint 分别发出 nonce challenge；
- 先在 ingress 收到 B 的有效 peer.ack，再收到 A 的有效 peer.ack，但故意让 A Handler 先/后完成交错；
- 若 B ACK 的 ingress observed_at 更新，较早收到的 A ACK 即使 Handler 更晚完成，也不得把 Preferred Route 回滚到 A；若 A ACK 确实更晚到达，它是新的有效双向证据，可按明确策略更新首选 Endpoint。
- 如果产品要求 A、B 同时保留为 active route，使用 Peer×Endpoint/Path route table；若仍使用单行摘要，必须按 ACK ingress observation time/verification evidence 决定，不按 SQL commit order。
- 过期、已消费或 endpoint mismatch 的 nonce 不得激活。

**U39-D / old suspect observation cannot demote newer active route**
- 当前 active B + 未过期 lease，B 的 verified/observation time=t3；
- 一个在 t1<t3 从 A 收到的 chat.message Handler 被延迟到 t4 才调用 record_peer；
- A 的旧观察必须被忽略，B 的 active status、last_verified_at、lease 和 endpoint 保持不变。
- 另一个真正新到达的 A observation t5>t3 仍按当前既定策略作为 Endpoint change 处理：A 不继承 B 的验证状态，需重新 nonce challenge；是否暂时保留 B 作为备用 Route 属于独立 multipath policy。

### 4.20.4 U28 Recovery Worker 当前跨查询竞态

当前 server2 worker：
1. list_due_outgoing_peers() 返回 Peer ID 列表；
2. 独立调用 list_known_peer_snapshot() 读取当前 Peer endpoint；
3. 迭代 Peer ID，调用 _resume_pending_v2_for_peer()；
4. _resume_pending_v2_for_peer() 再次调用 load_pending_outgoing_for_peer()，使用第三次查询读到的当前 lan_peers.endpoint_ip/port；
5. send_outgoing_packet()/fragment sender 发送。

这些查询不在同一 SQLite transaction/一致性快照内。两个明确风险：
- due scan 时 P 的 Endpoint A 是 active；scan 后 P 的 Endpoint 变为 B/suspect/expired；known snapshot 或 pending loader 读到 B；Worker 仍根据 A 时刻的 due ID 对 B 发送。
- list_due_outgoing_peers() 的 fragment_count>1 分支只要求 t.last_endpoint 非空，不要求 Peer 当前 active/lease valid；但 _resume_pending_v2_for_peer() 调用的 load_pending_outgoing_for_peer() 最后 JOIN 当前 lan_peers 行，读取当前 Endpoint B，而不是明确使用此前成功发送的 t.last_endpoint A。该 loader 没有 p.status='active' 或 p.lease_expires_at>now 条件。注意：另一条 ACK-driven helper load_outgoing_fragment_targets_for_peer() 已实现更安全的选择——当前 Peer route active 且 lease 未过期时用当前 Endpoint，否则用该 Message 的 last_endpoint；现有 test_python_broadcast_fragment_target_retries_without_active_peer_lease 覆盖了这一策略。不能误删这个历史 Endpoint 有界恢复能力；缺口在于 Worker due-scan 路径仍通过 load_pending_outgoing_for_peer() 绕过它。

这与 U39 形成闭环：旧观察可把 Peer 行改成 suspect/new endpoint；U28 Worker 随后跨查询读取新 Endpoint，并可能把它当作恢复目的地。

### 4.20.5 U28 修复/验收建议

优先用一个窄 storage API 取代三次分散读取：
- load_due_peer_recovery_snapshot(db_path, sender_scope, receiver_scope, now_ms, limit)；
- 在同一 SQLite read transaction 中返回 Peer ID、Route/Endpoint ID、endpoint_ip/port、route_version、status、lease_expires_at、observed_at、due target IDs、last_successful_endpoint；
- 查询明确区分当前 active route 与历史 last-successful endpoint；
- 不把 suspect/expired candidate endpoint 当作新的发送授权；
- Worker 发送前使用 route_version/lease identity 做一次 compare-and-authorize；若 route 已改变，跳过并等待新 route event，不要重新查询后悄悄换成另一条未经验证 Endpoint。

历史 Endpoint 语义：
- t.last_endpoint / last_successful_endpoint 只能作为“此前确实成功发送过”的有限恢复证据；
- 仅对该 target/message 的有界 retry budget 和明确的 fragment recovery policy 有效；
- 不能把历史成功 Endpoint 写回 Peer 当前 active route；
- 当前 active route 变更时，必须明确决定是沿用历史 Endpoint 做有限补发，还是等待新 nonce verification；不能由 JOIN 当前 lan_peers endpoint 隐式决定。

现有覆盖必须保留：test_python_broadcast_fragment_target_retries_without_active_peer_lease 已验证 ACK-driven helper 在无 active lease 时沿用 last_endpoint；test_python_peer_endpoint_change_bypasses_stale_retry_backoff 已验证新 verified endpoint 可绕过旧 target backoff。这两项都没有覆盖 _retry_deferred_v2_peer_recoveries → _resume_pending_v2_for_peer 的 due-scan 路径。

必需新增测试：
1. Due scan 捕获 A active/version 7；随后 B suspect/version 8；Worker 不得向 B 发送。对短消息可 defer；对 Fragment 只能按现有 last_endpoint 明确的历史恢复策略选择 A，不能悄悄改发 B。
2. Due scan 后 A lease 过期；Worker 不得继续把 A 当 current active route。
3. Fragment retry 的 last_successful_endpoint=A，current peer candidate=B suspect；ACK-driven helper 沿用 A；若 B 变为 active/version 9，则新 snapshot 可按 policy 切换到 B。
4. B 完成 nonce challenge/version 9 后，新 Recovery snapshot 可以向 B 发送。
5. route version 在 snapshot capture 与 send admission 间变化时，compare-and-authorize 失败并 defer。
6. 多个 Peer 的 due snapshot 不因单个 Peer endpoint update 交叉污染。
7. Recovery worker 收到新的 route event 时 coalesce；不通过 1s polling 反复重查。


### 4.20.7 当前测试覆盖矩阵（防止重复审计）

| 当前测试 | 已证明 | 未证明 |
|---|---|---|
| test_same_endpoint_hello_keeps_verified_status_but_route_change_invalidates_it | 同 Endpoint suspect HELLO 不清除 active；新 IP/port 必须重新验证 | 观察时间与 Handler 完成顺序不同的并发 |
| test_unverified_same_endpoint_hello_cannot_extend_verified_peer_lease | 同 Endpoint unverified HELLO 不延长 verified lease | 旧 Handler 不得覆盖较新 Endpoint |
| test_ack_route_requires_active_peer_and_rejects_changed_suspect_endpoint | ACK route 只接受 active exact endpoint；新 suspect Endpoint 拒绝 | old observation rollback |
| test_python_peer_endpoint_change_bypasses_stale_retry_backoff | 新 verified Endpoint 可绕过旧 target retry deadline | due scan 与后续 endpoint query 的原子性 |
| test_python_broadcast_fragment_target_retries_without_active_peer_lease | ACK-driven fragment loader 在无 active lease 时沿用 target.last_endpoint；新 active route 可替代它 | due-scan Worker 是否绕过此 helper、改用 suspect current endpoint |
| test_directed_peer_challenge_requires_matching_nonce_identity_and_endpoint | nonce、Peer、IP、port 绑定验证 | 两个 Endpoint/Handler completion order 与 route summary 关系 |

本轮没有发现覆盖 U39-A/B/D 或 U28 due-scan→known snapshot→pending loader race 的当前真实 subprocess test。不得把以上现有单测误标成竞态已解决。

### 4.20.6 处置

- U39 / ENDPOINT_OBSERVATION_ORDER_RACE：CURRENT_SOURCE_CONFIRMED / MEDIUM-HIGH；按 Endpoint observation/evidence 设计，不吸收 P0 旧测试中“旧任务应覆盖新 Endpoint”的错误断言。
- U28 / ENDPOINT_PROVENANCE_RECOVERY_RACE：CURRENT_SOURCE_CONFIRMED / MEDIUM-HIGH；需要原子 Recovery snapshot 与 send authorization。
- 不直接整体吸收 P0 branch 的 lan_p2p_core.py/server2.py/rescue2.py；只保留测试场景、timestamp provenance、atomic snapshot helper 语义。
- 保留当前 BoundedPacketDispatcher durable work 与 ACK lane 隔离；不得因 Listener 重绑定取消已经接受的 Inbox persistence。
- 不增加周期轮询；Recovery 由 ACK/Peer route state change/Outbox due deadline event 唤醒，按单一 deadline scheduler 工作。

## 8. 更正记录追加

- C-047 / U39 verified-route demotion：延迟 chat.message 的 record_peer 不只是覆盖 Endpoint，还可把较新 nonce-verified active route 降级为 suspect 并清除 last_verified_at。U39 测试必须包含 active B，不只 challenge_only HELLO B。
- C-048 / U28 fragment endpoint：fragment due scan 可由历史 t.last_endpoint 触发，但 pending loader JOIN 当前 lan_peers endpoint，可能把恢复发送从历史成功 A 隐式切换到新 suspect B。
- C-049 / U39 ACK destination：旧 Message Handler 的 stored ACK 目标仍应是原始 datagram addr；不要把后来的 Peer preferred endpoint 替换成该消息 ACK 目标。


---

## 4.21 U39 timestamp propagation / U28 send authorization implementation boundary（2026-12-25）

### 4.21.1 BoundedPacketDispatcher 当前没有 ingress observation metadata

Current integration lan_p2p_core.py SHA 0d947c83e3eb334c735b4c14506799d3bf06334d：
- BoundedPacketDispatcher.submit(envelope, sock, addr) 只把三元组放入 ACK/Peer/Message queue；
- _run_lane() 只把 envelope、sock、addr 传给 Handler；
- 三个 UDP listener 在 recvfrom 后 decode_packet，再调用 submit；没有传递 recvfrom 完成时刻；
- 因此 Handler 无法区分“数据报实际到达时间”与“排队后 Handler 开始执行时间”。

当前三个调用入口：
- server2.py SHA 72b4709d5a78583af022e0e034a161dc44978d91，udp_listener lines 1961+；
- chat.py SHA a52f3fec6ee8e3d13955513bd99b5cc168c4c87c，udp_listener lines 738+；
- rescue2.py SHA 018cb187a811c0ffe89ed58e1fec23bf09648ed4，udp_listener lines 1291+。

建议的窄接口：
- recvfrom 返回后立即 capture ingress observation（wall-clock ns + process-local sequence），然后 decode/authenticate；
- BoundedPacketDispatcher.submit 增加 optional observation argument，队列 item 保存 (envelope,sock,addr,observation)；
- 三个生产 Handler 接受可选 observation metadata；现有不带 metadata 的 Dispatcher unit tests 可继续使用三参数 Handler/submit，避免破坏 ACK lane/backpressure tests；
- 仅在 authenticated packet 通过 decode 后将 observation 传给 record_peer/complete_peer_challenge；
- 不把 observation metadata 写入/混入协议 JSON/HMAC payload。

### 4.21.2 SQLite Observation ordering

当前 record_peer() 没有 observed_at 参数，last_seen_at 使用 Handler 执行时 time.time()。建议增加持久化的 last_observed_at_ns（必要时带 observer_epoch/sequence tie-break）：
- 对同一 Peer 的 endpoint update，只有 incoming observation order 不早于当前 last_observed_at_ns 才能更新 endpoint/route state；
- 更早的 delayed Handler 仍可完成自己的 Inbox claim/ACK，但其 Peer metadata write 应是 no-op；
- 同 Endpoint suspect HELLO 仍可更新 last_seen/observation freshness，但不得延长 verified lease（保留 test_unverified_same_endpoint_hello_cannot_extend_verified_peer_lease）；
- 新 IP/port 且 observed_at 更新时，仍按当前测试约定 invalidates old verification；新 Endpoint 不继承旧 last_verified_at；
- complete_peer_challenge() 同样使用 peer.ack 的 ingress observation time，而不是 Handler completion time；挑战 expiry 应按 ACK 到达时刻判断，不能因 ACK Lane 排队而错误延长/缩短 nonce 有效期。
- 对同时有效的多个 Endpoint，若仍使用单行 compatibility row，则选择规则按最新有效 ingress observation/verification evidence；若要保留多条 active route，另建 Peer×Endpoint/Path table，不在本轮偷偷改变 route policy。

### 4.21.3 U28 实际发送缺口：mark_outgoing_attempt 不检查 Peer Route

当前 lan_p2p_core.py：
- mark_outgoing_attempt() lines 1235–1274 只检查 Outbox target 状态、attempt_count、last_endpoint/backoff 和 Outbox state；它不验证 lan_peers.status、lease_expires_at、endpoint 或 route version。
- load_pending_outgoing_for_peer() lines 880–916 直接 JOIN 当前 lan_peers 并返回 endpoint_ip/port；没有 p.status='active' / lease_expires_at>now 条件。
- server2 _resume_pending_v2_for_peer() 将该 endpoint 用于短消息和长消息；短消息先 mark_outgoing_attempt，长消息调用 send_outgoing_fragment_window(mark_attempt=True)，之后都可进入 send_outgoing_packet。
- 因此即使 Worker due scan 当时选中的是 A active，后续 known snapshot/pending loader 读到 B suspect，mark_outgoing_attempt 也不会阻止向 B 发送。这不是仅有“snapshot不一致”的抽象风险，而是可穿透到实际 sendto 的授权缺口。

必须保留的现有正确路径：
- load_outgoing_fragment_targets_for_peer() lines 1183–1233 已明确检查 Peer active + lease 未过期；若无 active verified route，则使用该 Message 的 t.last_endpoint；若有新 active verified route，则优先当前 Endpoint。
- test_python_broadcast_fragment_target_retries_without_active_peer_lease 已验证历史成功 Endpoint 的有限 Fragment retry；不得为了 U28 把这条路径一并禁掉。
- 缺口是 due-scan worker 通过 _resume_pending_v2_for_peer()/load_pending_outgoing_for_peer() 绕过该 helper，使用没有 route provenance 的当前 Peer row endpoint。

### 4.21.4 建议的最小 send authorization contract

不要仅仅在 Worker 最初扫描时判断一次 active；需要将 Endpoint provenance 一直带到 attempt admission：
- Route snapshot 输出 route_id/version、endpoint、status、lease expiry、observed_at 和 due targets；
- 当前 verified route send：attempt admission 必须原子检查 Peer status=active、lease>now、endpoint exact match、route_version exact match；
- 历史 successful endpoint retry：只允许明确标记为 LAST_SUCCESSFUL_ENDPOINT 的 fragment recovery，要求 t.last_endpoint exact match、target attempt budget/deadline 仍有效；不能把它升级成 Peer active route；
- suspect/expired/newly observed Endpoint 不可作为 CURRENT_VERIFIED_ROUTE；
- 若 route version 在 snapshot 与 attempt admission 间变化，拒绝本次发送并等待新 route event；不得重新查询后悄悄替换成另一个 suspect Endpoint；
- attempt admission 与 ACK/send endpoint bookkeeping 保持当前持久化顺序，不能把“已成功发送 endpoint”提前写入；
- 网络发送不持有长时间 SQLite transaction；通过短事务 compare-and-authorize 后再 sendto，使用精确 version/endpoint 复核。

### 4.21.5 当前测试缺口与最小回归集合

现有 Dispatcher 测试：
- test_bounded_packet_dispatcher_keeps_ack_lane_live_during_peer_and_message_work：证明 ACK Lane 不被 Peer/Message work 阻塞；
- test_bounded_packet_dispatcher_rejects_overflow_without_unbounded_queueing：证明有界队列 overflow 拒绝；
- test_all_python_udp_listeners_dispatch_authenticated_packets_off_receive_loop：证明三服务都 offload Handler。
这些测试必须保留；timestamp metadata 不得让 ACK Lane 重新被长任务阻塞，也不得引入无限队列。

新增测试：
1. Dispatcher 将 recvfrom observation metadata 原样传到三个 Handler，ACK/Peer/Message Lane 顺序与隔离不变。
2. 同一 Peer 的 A(t1) Message Handler 延迟，B(t2) HELLO/ACK 已更新；A(t1) 后完成不能回滚 B(t2/t3)。
3. complete_peer_challenge 使用 peer.ack ingress time，排队延迟不能改变 challenge expiry/route freshness。
4. Worker due scan A active/version 7，随后 B suspect/version 8；attempt admission 拒绝向 B sendto。
5. Fragment last_successful_endpoint=A + current suspect B：仅走显式 LAST_SUCCESSFUL_ENDPOINT helper，不能由 generic pending loader 改发 B。
6. B verified/version 9 后新 snapshot 可向 B 发送，且旧 A Handler不能再回滚。
7. route version changed between snapshot and attempt admission，拒绝发送；ACK/Outbox state 不被错误推进。
8. all three services use the same metadata contract；rescue2 diagnostics continue to record source IP/port without changing route trust.

处置：U39/U28 继续列 `CURRENT_SOURCE_CONFIRMED / MEDIUM-HIGH`。实现时优先抽窄的 IngressObservation 和 PeerRecoverySnapshot/RouteAuthorization helper；不要把 DB read transaction、网络发送和长 Handler 放在同一锁/事务里；不要新增 1s poller。

## 8. 更正记录追加

- **C-050 / U28 mark attempt is not route authorization**：mark_outgoing_attempt 只校验 Outbox target/backoff，不校验 Peer status/lease/endpoint/route version；load_pending_outgoing_for_peer 的 suspect endpoint 可以穿透到 sendto。
- **C-051 / Fragment historical endpoint path**：load_outgoing_fragment_targets_for_peer 已有 active-lease-or-last_endpoint 选择策略并有测试覆盖；U28 修复不得破坏该历史 Endpoint 有界恢复路径。due-scan worker 的 _resume_pending_v2_for_peer 仍可绕过它。
- **C-052 / Dispatcher observation metadata**：当前 Dispatcher queue item 只有 envelope/socket/address；所有 Handler 完成顺序都无法恢复真实 UDP ingress 顺序。增加可选 metadata，不改变协议包/HMAC，也不破坏三参数测试 Handler。


---

## 5.1.3 PR #19 173-path inventory 的当前语义覆盖/更正表（2026-12-25）

PR #19 当前仍 OPEN / DRAFT / UNMERGED；head 4331df0185300fc3ccc3e00cb03c8de0e6f03a29，base 仍停在 dfd5f6a4bde551a13501f26799266277e4870f7a。以 runtime baseline 69a035fa... 对 head compare：diverged，merge-base 3f48995e857212dd42b94063f9e2e398511f8161，source ahead 1407 / integration ahead 773，仍 173 changed files。不能直接合并。

旧 production ledger 514079224156b294a45e732071908a5ed8436d73 已有 173/173 path inventory 和原始 disposition；本节不改写生产权威文件，而是在 integration cumulative ledger 中给出当前语义覆盖。下表列出所有因本轮 U/F 审计而需要更正或细化的关键 PR19 path rows；未列路径继续沿用旧 173-path inventory 的文件级 note，但必须按 30-path currentization §5.1.2 解释当前 Blob/状态。旧 disposition counts 不再当作当前吸收状态统计，最终需由本表+旧 inventory 重算。

| PR19 row | Path / old code | 当前语义状态 / 新处置 | 证据与剩余边界 |
|---:|---|---|---|
| 13,54 | LanChatFragmentReceiveCoordinator.java / Test (R5) | KEEP_CURRENT + SELECTIVE_PERFORMANCE_CANDIDATE | 候选 scalar completeness COUNT(*) 避免每片完整 materialize Session；API25/30/35 SQLite timing/query plan 未测。Path A→B model tests 不是真实 UDP ingress。 |
| 14,55 | LanChatFragmentRetryDispatcher.java / Test (P3) | NO_PARALLEL_DISPATCHER_CLASS | 当前 WindowAdvance + per-fragment dispatchIfPending + Path A→B exact-byte fallback 已提供主要 Lease/Path checks；只提取测试思想，不覆盖当前协调器。 |
| 15,56 | LanChatFragmentWindowPolicy.java / Test (S2) | STRUCTURE_SUPERSEDED; U10 SEMANTIC_FIX_REQUIRED | 不增加平行 Policy；当前 Builder 与 CrossPlatform Policy 都有 window-boundary partial-ACK bug，U10 按 §4.12 设计修正。 |
| 16,57 | LanChatListenerInstance.java / Test (P10) | SELECTIVE_CANDIDATE | 当前缺 instance-level ingressReady/STARTING grace/stop 后拒绝迟到 READY；CrossPlatform 有状态实现和测试。 |
| 17,58 | LanChatListenerPathAdmissionPolicy.java / Test (P2) | HIGH-PRIORITY CANDIDATE | 当前 Primary admission 不要求完整 PathPlan/usable primary；保留 API21–22 verified legacy fallback，不接受 pathless wildcard start。 |
| 18,59 | LanChatListenerPathPlan.java / Test (P10) | HIGH-PRIORITY CANDIDATE | 当前缺 instanceToken、snapshot-stale、preferred-primary mismatch rebind；与 per-path snapshot fingerprint 一起验收。 |
| 19,60 | LanChatListenerRetryBackoff.java / Test (P10) | DO_NOT_ABSORB_AS_IS | Candidate MAX_FAILURES/NO_RETRY 被 F51 stop-intent ordering bug 使计数无法增长；结合 P0 pre-revoke snapshot + exact current owner/generation + single pending retry slot + bounded max 5。 |
| 20,62 | LanChatOutboxEligibilityPolicy.java / Test (D1) | IMPLEMENTED / CURRENT_EQUIVALENT | 当前 integration 已新增、接入 TrackingService 并有 tests；从待吸收队列移除，不重复吸收。 |
| 21 | LanChatPathDatagramSender.java (P10) | KEEP_CURRENT; TARGETED_GUARD_REVIEW | 当前 Path DispatchContext/LanDispatchGate 保留；只比较候选额外 guard 是否有独立的实际发送授权，不能重复加锁。 |
| 22,49,63 | LanChatPathRegistry.java / Selector / Tests (P10) | KEEP_MULTIPATH_REGISTRY; SELECTIVE_FRESHNESS/FAILURE_ACCOUNTING | 当前 Peer×Path Registry 已存在；需审查 fresh-route-only selection 和 dispatch failure accounting，不替换整类。 |
| 24,68 | LanChatStore.java / PersistenceTest (R4/P10) | KEEP_CURRENT_STORE; U11 GAP OPEN | 当前 39-test Store suite 保留；attempt 在 ACK recheck/实际 UDP send 前记账，需唯一 reservation token 或 gate 内 beforeSendAdmission；不做裸 attempt_count--。 |
| 25,70 | LanChatTransmitOrderGate.java / Test (P4) | DO_NOT_ABSORB | 当前 fair ReentrantLock 已串行发送；候选 Gate 在 packet build 后才 reserve ticket，且可能提前消耗 discovery attempt；无锁瓶颈/延迟证据。 |
| 26,71 | LanHotspotState.java / Test (D3) | PARTIAL_REGISTRY; STATE_MACHINE MISSING | 当前 LanHotspotInterfaceRegistry 已接入，但缺 ENABLED/DISABLED/FAILED 稳定状态过滤及 transitional state suppression；候选状态类可选择性吸收。 |
| 28,74,139,155 | LanNetworkPath.java / Test; lan_p2p_network_paths.py / Test (P7/P10) | OEM_CLASSIFICATION_PENDING | 当前没有 isPointToPoint/virtual classification；不要 blanket reject Wi-Fi Direct/P2P；需真实 OEM/接口证据。 |
| 29,30,53,76 | LanPathLifecycle / ResourceOwner / DispatchContext / Tests (P10) | HIGH-PRIORITY CANDIDATE | 当前缺 per-Path Snapshot Fingerprint/isCurrentSnapshot；snapshot-only update 可让旧 DispatchContext 在物理撤销前继续 current；候选 guard 需 Path A/B isolation test。 |
| 31,77 | LanPeerDiscoveryBackoff.java / Test (D2) | PARTIAL_ANDROID_IMPLEMENTATION | 当前 helper + WakePlanner 已接入；仍缺 Python deadline worker、持久化/重启语义和完整跨服务 peer state ownership。 |
| 32–34,47,48,65,78–80,99,101,168 | PeerHelloDeduplicator/RecoveryProbePlan/RouteAdmission/related tests (F1) | FUSION_ONLY; NO_STANDALONE_COPY | 当前统一 Peer/Path/ACK owners 已覆盖部分语义；只映射独有行为，不新建第二套 registry/scheduler。Peer×Path Registry 与 SQLite compatibility marker CAS 仍需保留独立性。 |
| 35,82,83 | LanSocketBinding.java / BroadcastListener Tests (P1/P10) | SELECTIVE_PORT_POLICY CANDIDATE | 当前 AP wildcard ingress 仍用 8888；候选 8887/8889/8890 最多三条并保留 8888 unicast，需端口冲突/多 AP/STA+AP验证；不复制旧 binder。 |
| 36,86 | LanTransferPathSet.java / Test (P10) | SELECTIVE_PATHSET_CANDIDATE | 当前多于一个 unrepresented AP candidate 可能整体拒绝；候选只隔离重叠/冲突集合，保留独立 STA/AP；保留 Primary Wi-Fi/route fingerprint 语义。 |
| 39,75 | NetworkSnapshotProvider.java / BuilderTest (A2) | KEEP_CURRENT_PROVIDER | 当前 Provider + NetworkReader seam + NSP-02 Service publication tests + API30 dual-AVD real adapter evidence 更完整；不覆盖为候选旧 Provider。 |
| 41,92 | TrackingService.java / LifecycleTest (R2/P9) | WHOLE-FILE REJECTED; SELECTIVE F44–F51 | 继续只提取 startup owner fence、bounded retry、Primary admission/handoff/retry accounting、Hotspot/network wake 等窄语义；82 candidate test methods 不等于 68 missing tests。 |
| 42–46,103–106 | Diagnostic Bundle / report models / tests (D4/P12) | DEFERRED / PRIVACY-REVIEW | 当前 DiagnosticReport pipeline 保留；Exporter 缺 total archive hard cap/redaction/streaming gzip cap，不能因 173-file presence 就吸收。 |
| 50,149 | LanChatAckIngressReceiptTest / ingress ownership contract (P15) | CURRENT CORE RETAINED; ONE ASSERTION CANDIDATE | ACK Receipt核心 Blob/方法覆盖已在主线；只提取 Peer compatibility marker 不能授权 RouteBinding 的独立断言。 |
| 52 | LanChatBroadcastIngressPortPolicyTest (P1) | SELECTIVE_TEST CANDIDATE | 与端口 helper 同批；当前 8888 wildcard ingress/单播冲突边界仍待解决。 |
| 57,61,81 | ListenerInstance/Runtime/PrimaryListener lifecycle tests | SELECTIVE_TEST/RUNTIME CANDIDATE | 当前 ListenerRuntime/Lease/Owner 基础保留；候选 ingressReady、broadcast role retirement、STARTING grace 和旧失败不能污染新 READY 的竞态测试仍有价值。 |
| 64,89,100,102 | PendingReceive/SecondaryIngress tests (P13) | TEST-ONLY MAPPING REQUIRED | 当前 receive coordinator/secondary listener 已有部分测试；需逐项去重并保留真实 ListenerRuntime/DispatchGate evidence。 |
| 72,90,93,95,96,98 | MultiNetworkStress/CrossCallback/Maintenance/Network registration/PathGeneration tests (P13) | SELECTIVE_INTEGRATION_TEST CANDIDATE | 当前有 NetworkCallback lifecycle/rollback/PathGeneration partial tests；candidate cross-callback, destroy-register, maintenance coalescing, 10k burst 等需方法级去重，不能按文件缺失直接吸收。 |
| 88 | DeviceAdmin UI test (D7) | DEFERRED | 与 LAN core 无直接依赖，保留延后。 |
| 91,150 | HotspotReceiverLifecycle / hotspot event contract (D3) | SELECTIVE_TEST CANDIDATE | Registry tests已在主线；stable state、transitional suppression、registration fence、coordinator cancellation 仍缺。 |
| 97 | NetworkCallbackRegistrationRollbackTest (T1) | KEEP_CURRENT | 当前主线更完整版本保留，不替换。 |
| 108,138,141 | chat.py / lan_p2p_core.py / server2.py (P6) | STAGE0_RUNTIME MISSING; SELECTIVE CANDIDATE | 当前仍无 DF_* port override、Stop Event、deadline-aware recovery worker；1s wait/sleep polling仍在。Stage0 candidate也有 U39 observation-order缺口及 U40 stale READY backoff窗口，不能整文件覆盖。 |
| 140 | rescue2.py (D5/P6 mixed scope) | SPLIT DISPOSITION | ADB/device-selection/diagnostic expansion D5 deferred；Stage0 UDP port/Stop Event/worker lifecycle P6 selectively review；当前 diagnostics additions must be preserved。 |
| 143 | Android endpoint provenance contract (P10) | TEST CANDIDATE / U39-U28 | 当前没有跨 Handler ingress observation ordering 或 Recovery route snapshot/authorization tests；与 Python U39/U28 分开，不混同。 |
| 145 | Outbox path reservation contract (P10) | TEST CANDIDATE / U11 | unique reservation identity/compare-release 或 beforeSendAdmission；部分发送保留 attempt/endpoint evidence。 |
| 154 | tests/test_lan_p2p_core.py (P8) | KEEP_CURRENT + SELECTIVE STAGE0/P0 TESTS | 当前更大 suite 保留；P0-4 durable queued task after Listener rebind 可测试化，P0-2 ready=true assertion 必须反转，P0-3 old Socket send policy需单独决定；U39/U28新测试未覆盖。 |
| 156,157,169–171 | real-socket E2E/recovery scan/Windows-POSIX lifecycle/listener isolation (P8) | PRIORITY TEST CANDIDATE; NOT INTEGRATED | CrossPlatform真实三进程 E2E 主体有效，但 proxy/shared DB/long fragments/rescue2 reverse send/all-service graceful drain仍缺；Windows fixed ports/posix reserve TOCTOU需修正。 |
| 158 | Three-node simulator (P14) | SELECTIVE TEST CANDIDATE | 两端迁移、稳定收件人集合、retired-path ACK recovery 五项仍需适配当前 Path/ACK owners。 |
| 159,161 | Secondary listener / transfer event-driven contracts (P2) | PARTIAL / SELECTIVE TEST | AP readiness/alternate port/revoke-before-close/bounded bind retry/shared reconcile snapshot 仍待实现；保留 event-driven no-polling。 |
| 165 | Server2 active peer discovery UI (P6) | SELECTIVE TEST CANDIDATE | limited-broadcast fallback 需与 U02 explicit IP target 不扩大到所有接口的约束一起审查。 |

### 5.1.4 PR19 disposition 计数与吸收批次更正

1. 旧 PR19 Full Ledger 的 173/173 路径 inventory 仍有效，但原始 disposition counts 是以 a5dda integration 为基线，不能作为 69a current status 的最终统计。
2. D1 rows 20/62 已实现，不再是 pending；D2 rows 31/77 部分实现；D3 rows 26/71 部分实现。
3. R5 rows 13/54 不是简单“只加 loader seam”：有独立 517-fragment completeness-check 性能候选，先测 SQLite 再决定。
4. S2 rows 15/56 的类结构被替代，但 U10 的边界语义在当前 Builder 和 CrossPlatform Policy 都仍有缺陷。
5. P10 rows 12/16/18/19/21/22/29/30/36/41/53/57/59/60/61/63/68/74/76/83/86/98 等必须按 §4.10–4.19 的新发现更新，不能笼统称为“source delta pending”。
6. P6 rows 108/138/141 和 mixed-scope row 140 不能说“Stage0 runtime partially present”：当前 Python runtime still lacks port/stop/deadline worker; Stage0 candidate itself still has U39/U40 issues.
7. F46–F51 是从 P0 平行分支发现的当前 Primary Listener gaps；它们不是 PR19 原始 173-file count 的新增路径，但直接改变 PR19 TrackingService/Listener/Retry path 的吸收条件。
8. U39/U28 当前 Python gaps 也不是通过复制 PR19 Python files 就能修复；Stage0 runtime/test必须带 ingress timestamp + route authorization contract。
9. PR #19 继续保持 Draft/Open/Unmerged；用户复核前不合并。最终吸收需按 §14 的依赖顺序组织批次，并对每批在当前精确 integration SHA 重跑完整 CI/双 AVD gate。

## 8. 更正记录追加

- C-040 / P0-4 interpretation：旧 Dispatcher task 在 Listener rebind 后完成 Inbox 持久化是有效语义；其旧 Socket ACK send 在已关闭 Socket 上失败。该测试不是旧 Socket 发送授权证明。
- C-041 / P0-2 readiness：P0-2 将 receive-backoff 中 stale ready=true 当作预期；当前 server2 和 Stage0 candidate 都先 sleep 后清理 Ready flag/event。新增 U40；应保持 liveness true、ingress readiness false。
- C-042 / Python Listener backoff split：P0-3 旧 Socket outbound send 与 ingress readiness 必须分离；不能把 Android Lease retire semantics 直接套到 Python，也不能以 outbound socket 可用证明 Listener ready。



## 10.2 分支审计完成度边界与未完成项（2026-12-25，防止误报）

**审计口径必须区分：分支盘点、关系/谱系分类、独有增量文件级审计、吸收决策。四者不是同一件事。**

- 远端分支盘点：GitHub API 当前返回 44 个远端分支；§10 有 44 条对应记录。此项完成。
- 关系/谱系登记：44/44 分支均有 HEAD、merge-base/ahead-behind 快照和初步 disposition。此项完成到“关系登记”层面，不等于 44 个分支的每个独有提交都已逐项审完。
- 已完成独有增量/文件级审计的专题分支组：
  1. P0 Primary Listener：146 个独有提交、17 个净变化文件；完成最终树/核心测试语义复核。整分支不合并，F48–F51 选择性候选，P0_1/2 测试断言反转，P0_4 test-only 适配。
  2. R-Discovery：相对 Unified Repair 8 个独有提交、7 个净变化文件；Snapshot fingerprint/rebind 语义和全部测试意图由 CrossPlatform 演进版覆盖；R 分支不直接吸收，当前 integration 仍有 F03/F04 缺口。
  3. Fragment Build Observability：16 个独有提交、4 个净变化文件；Timing 诊断选择性候选，WakeLock 暂缓；最终 HEAD 10/10 CI。
  4. Build Identity/Header Safety 逻辑线：Header predecessor +45 commits 到 RS/CH final；分别审查 21-path 与增量 7-path，身份、包、Header Tool、ADB batch 均有独立 disposition；整分支不合并，F54–F57 未决风险已登记。
  5. Rescue2 Fragment Diagnostics：29 个独有提交、11 个净变化路径；诊断运行时已在当前 integration，5 个新增测试文件 Blob 与当前主线完全相同，诊断 reason tests 已迁移到专用文件；PR16 整分支无吸收项，F59/G-M24 仅记录当前日志风险。
  6. ZL03 Batch A：180/584 commits vs current integration、34 net paths；运行时/大部分测试已被 current integration 演进版覆盖，17 项候选文档在生产权威分支已有相同或更新版本；只保留 F60 一项 Store race test。
  7. PR #21：单提交/2 paths（workflow branch filter + 899-byte fragment test），精确 head Run 51759581004 10/10；只保留测试文件增量，不吸收 workflow branch filter。
- 仍待完成的分支/PR 专题审计：
  1. Rescue2 branch audit 已完成（§10.2.5）；运行时、5 个测试文件和文档均已在当前 integration/生产权威文档中，**没有待吸收测试**。仅 F59/G-M24 是当前 runtime 日志性能/隐私风险，不属于分支吸收项。
  2. ZL03 Batch A branch audit 已完成（§10.2.6）；不再列为待审分支。统一测试批次仅保留 F60 ACK-after-build/before-reservation Store race test。
  3. PR #21 已在 §10.2.7 完成审计：10/10 CI、mergeable=true、仅测试增量；不再列为待审 PR。F61 保留为测试候选，G-M26 为合并前的小幅断言加强；等待用户批准，不自动合并。
  4. INIT-04 Stage0 线性谱系：CrossPlatform 的三服务 E2E 仍缺 proxy/shared DB/long fragments/rescue2 reverse send/all-service graceful drain；不得将 predecessor 的主要入口审过误说成所有独有测试均已结案。
  5. 其他尚未逐项核验的远端分支独有提交/测试差异：需继续按 §10 BRANCH_DISPOSITION 的 PENDING/SELECTIVE 标记核对，不重新盘点全部分支。
- 已按继承关系归并而不逐分支合并的 predecessor（Recovery、Three-Service、Unified Repair、Network Snapshot、Startup 等）已有谱系归属和主要功能入口审查；最终仍要确保每项独有测试/行为有明确 disposition，不能仅凭祖先关系自动判定吸收。
- PR #19 的 173/173 路径名称 inventory 已登记；旧 production ledger 的原始状态计数不能当作当前状态。integration cumulative ledger 已按旧基线与当前 integration 比较出 30 个变化路径并作关键语义覆盖；**173 个路径尚未全部在最新主线基线上重新核对 Blob、当前实现和最终吸收状态**。最终 review 前仍需逐行 currentize 173 行。
- §10 row 19 更正：integration/zl03-a-d-20261223 head 5cadabf54fd4 已是当前 integration 69a035fa... 的祖先；PR #17 原45文件增量历史已进入当前主线，处置 ANCESTOR_ALREADY_INTEGRATED / NO_MERGE_ACTION；A/B/D 仅保留语义/测试差异，C 不吸收。

**当前总状态：44/44 分支盘点、关系登记和初步处置完成；6 个独有增量专题分支组已完成详细审计，另 PR #21 测试候选已完成 PR 级审查；其他分支/PR 专题仍有待审；PR19 173/173 文件名清单完成但最新基线逐行 currentization 未完成；统一吸收尚未获批准、未执行。**

后续按本节未完成项和 §9 恢复队列继续；每完成一项立即更新 §10/§11/§13 与恢复文档，记录精确 SHA、测试状态、语义处置和剩余风险。不要重新扫描已确认的 44 个分支谱系。


## 10.3 2026-12-26 对话恢复：#4029 现场证据、PR20/21 与防重复校准

本节将 12/25–12/26 对话记录与原始日志结论并入累计台账；不覆盖前文历史快照。

### #4029 / ZTE 现场证据（已有，不得重索）
- 原始来源：`tempfs/rz/1217/4029/zte18-22`、`tempfs/rz/1217/4029/1225`；历史分析在 `tempfs/rz/1217/4029/1226/c1.log`–`c8.log`。
- Android 长消息：113,186 bytes / 378 fragments。12/21 事件计数必须区分 3 preflight、1,651 target prebuild、144 ACK-window continuation；另一窗口 1,508 rounds × 5 targets = 7,540 target prebuild。12/25 另一消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61` 记录 245 次完整 378-fragment 构建。
- Rescue2 12/25：13 个 899-byte 拒绝，8 个 `authentication_failed`，5 个 ValueError 未分类；同一来源一条 17-fragment 消息完成 ACK、重组、持久化及 final ACK。不能推断 378-fragment 消息已完整交付。
- 两次运行身份：integration Rescue2 Build `20261126-1445`（rescue2 SHA `018cb187...`，core `0d947c83...`）；12/16 INIT04 Rescue2 Build `20261216-1700`（rescue2 SHA `9272946...`，core `b027656...`）。两版 decode/HMAC 核心流程无明显差异；外围运行身份、端口、诊断、Stop/Recovery 能力不同。不得把换版本视为认证修复。
- 逐包 message_id/index、原始 datagram、两端签名输入摘要、RESCUE_SECRET 一致性仍未知。#4029 仍 `PARTIALLY_MAPPED / RED_GREEN_PENDING`；日志已存在，阻塞点不是日志缺失。

### PR20 / PR21 状态校准
- PR #20 merged 到 `69a035faad62d96dd06499d46d29d7de0b2d80d0`；Run #4631 和 post-merge #4632 均 10/10。仅测试接收连续性/rejection reason，不改 runtime/protocol，不证明现场根因修复。
- PR #21 `bed89f22bcc81a6adc2afbd64d3766f8c92dd866`，Open、非 Draft、Unmerged、mergeable；Run #51759581004 10/10。仅新增真实 899-byte `chat.fragment` valid/bad-HMAC receive regression；G-M26 建议补 unique invalid message_id、no ACK/no Inbox row。不得未经批准合并。

### 防重复与当前剩余
- P19、NSP、ZL-03 A/B/D、ZL-04 B1–B4/B3.1-C、BATCH-AVD-01、PR20 均不重新实施。
- Rescue2 diagnostics runtime + 五个测试文件已在 integration；无待搬运测试。F59/G-M24 是同步日志性能/隐私风险。
- PR19 173-path inventory 已有，但最新 integration baseline 逐行 currentization 未完成；此前 30 changed paths mapping 不等于 173/173 最新核验。
- Stage0 组合 E2E 仍缺 proxy/shared DB/长分片/Rescue2 反向发送/三服务 graceful shutdown；F62–F64 保留。
- WS-ARCH Listener 为静态审计，Stage-0 未 Exit，WS-ARCH 继续 PAUSED。

### 下一步
按 production 权威路线：#4029 red/green → Rescue2 同包认证对照 → CI/AVD 矩阵补缺 → 阶段性真机 → PR19 逐行 currentize 后按 POSIX → Windows server2 → Windows Listener 推进。不得把本节视为实现或合并授权。


## 27. 分支谱系优先审计与小到大收敛规则（2026-12-26）

长期治理规则已由 production 权威文档确立：`docs/BRANCH_LINEAGE_FIRST_CONVERGENCE.md`。本台账后续执行必须遵守：
- 先核实 Git ancestry、merge-base、继承完整性和相邻谱系节点，再审查独有增量；不得把 44 个分支默认当成 44 次互不相关的全量代码审计。
- 完整继承的后续分支只对相对前序节点新增的代码、测试和语义做增量审查；对 cherry-pick/rebase/压缩提交/部分继承须额外核对 patch 与行为等价性。
- 默认小型、独立、低耦合分支先行，再推进中型和大型、高集成度分支；依赖和风险可调整顺序。
- 每项增量明确登记 ABSORB/PARTIAL/SUPERSEDED/REJECT/DEFER/NO_DELTA/UNREVIEWED；继承关系不等于质量证明，不等于批准合并。
- 已吸收、已被主线演进替代或已否决的内容不重复搬运；只有基线变化或新证据推翻原结论时才重开，并记录原因。

**本轮状态**：这是治理规则确认，不是 44 分支继承图/吸收排序已完成。下一项是复用现有清点和专题结果，整理“继承关系图 + 独有增量规模 + 依赖 + 小到大吸收顺序”。不重扫全部分支；不重做已完成 P19、NSP、ZL-03/04、BATCH-AVD-01、PR20 和已完成专题审计。


## 28. 功能吸收与销项闭环台账（2026-12-26）

### 28.1 台账定位与防重复原则
本节作为累计审计台账内唯一的**功能级销项闭环登记区**，不另建平行总表。现有 §10 `BRANCH_DISPOSITION` 继续管理来源分支谱系/分支处置；既有 `FEATURE_ABSORPTION_LEDGER` 继续保留 F01 起的功能审计历史；`INTEGRATION_GAP_REGISTER` 管理尚存缺口；§13 `TEST_CI_EVIDENCE_INDEX` 管理精确 SHA 的测试/CI 证据。本节将这些维度连接为可审计的功能关闭记录，不复制它们的全部细节。

**吸收原则：以功能切片为吸收单位，以分支谱系为审计范围与来源追溯依据。** 分支 ancestry/merge-base 只减少重复审查，不构成质量证明或吸收批准。禁止仅因某分支完整继承已审节点，就整分支合并；每项功能独立评估、独立处置、独立验证。

### 28.2 功能项生命周期状态
每个功能项应使用以下阶段状态之一，并记录变更日期和证据：
- `UNREVIEWED`：尚未完成源码/行为审查。
- `REVIEWED`：已完成差异审查，但未批准实现/吸收。
- `APPROVED`：用户已批准进入实现批次；不表示代码已改。
- `IMPLEMENTING`：正在当前集成分支实施。
- `INTEGRATED`：代码已进入 Integration；不表示 CI 或功能验收通过。
- `CI_VERIFIED`：精确集成提交的全部适用 Actions Jobs 到终态且通过；需列出 Run/Job 证据。
- `AVD_VERIFIED`：规定的双 AVD/集成场景验收通过；需列出 Gate/Run/场景。
- `DEVICE_VERIFIED`：需要真实设备验证的项目完成指定设备/OEM/网络场景；不是所有功能的强制阶段。
- `CLOSED`：所需阶段全部满足，验收标准通过，残余风险/限制已记录，关闭依据明确。
- `BLOCKED`：存在未解决依赖、失败或证据缺口。
- `DEFERRED`：明确延期，记录重启条件。
- `REJECTED` / `SUPERSEDED` / `NO_DELTA`：分别记录拒绝、被更新实现替代、对当前基线无独立增量；必须保留原因和依据。

不得把 `INTEGRATED`、`CI_VERIFIED`、`AVD_VERIFIED`、`DEVICE_VERIFIED` 混为一谈。CI 通过不自动等于设备验收；代码进入 Integration 不自动等于吸收销项关闭。PR merged 也不自动替代功能验收。

### 28.3 每项功能的必填销项字段
后续功能行至少记录：
1. Feature ID / 简短名称；
2. 来源分支及来源 HEAD/关键 commit（可多个）；
3. 谱系父节点、merge-base 或平行分支关系；
4. 当前 Integration 基线及审查 Blob/commit；
5. 功能边界、明确不吸收内容、依赖项；
6. 处置：`ABSORB` / `PARTIAL` / `SUPERSEDED` / `REJECT` / `DEFER` / `NO_DELTA` / `UNREVIEWED`；
7. 用户授权记录（需要时）；
8. 实现 commit、变更文件/Blob；
9. 测试清单与结果；
10. 精确 SHA 对应 Actions Run、全部 Jobs 终态；
11. AVD/真实设备验收（适用时）；
12. 剩余风险、回滚/恢复说明；
13. 最终状态、关闭日期和关闭依据。

### 28.4 当前销项记录（初始化）
| Feature | 来源 | 功能切片 / 吸收边界 | 处置 | 当前状态 | 集成/CI/验收证据 | 未关闭项 / 下一动作 |
|---|---|---|---|---|---|---|
| F49 | `test/p0-primary-listener-20261215`（P0 Primary Listener；与 Cross-Platform 平行） | 仅移除 `sendReport()` failure 分支对 `triggerRescueListener()` 的调用；保留 `consecutiveFailures`、`fetchRemoteConfig()`、report queue/retry、过载退避、overrideUrl 和所有独立 Network/Hotspot/Path admission。不得整分支/整文件替换。 | `PARTIAL`（选择性吸收已完成） | `CLOSED`（2026-12-26） | 适配审查基线 TrackingService Blob `9a5cc9075b8cb39fc27b44c8a13276e505bd76b9`；实现提交 `58eb95bc33d2544e2a2a564d9e9f8f3c5a7d305b`；runtime Blob `479e82de7686f0d8129ac629ad8ca0a800c5faac`；新增测试 Blob `6806815fd33b2e979cec6602e544a2c2aac21aa1`。Build APK Run #4636 / `51893082582`：10/10 Jobs success；`testDebugUnitTest` 共 656 tests、0 failures/errors/skips，F49 定向测试 1/1 通过。E4 Gate 1 Run #135 / `51893082578`：1/1 Job success；双 AVD 两条 2700-byte/9-fragment 消息完整交付、durable ACK bitmap 与 final ACK、Inbox/fragment cleanup；AVD-N1 Wi-Fi loss/recovery、AVD-N2 callback burst 通过。 | F49 专属 HTTP 503→remote-config fetch→不启动 Primary Listener 的因果断言由 Robolectric 定向测试覆盖；该 HTTP fixture/副作用断言不需要再复制到 AVD。Gate1 是同一 SHA 的生产 UDP/网络生命周期回归，不把它误称为 HTTP 503 专项 AVD 测试。无剩余 F49 阻塞项；不需要真机/OEM 验收。 |
| F50 | `fix/p0-ts-net-01-primary-ingress-lease-20261203` @ `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` | 仅将 MulticastLock acquisition 从 Listener admission 后/Socket create 前移动到 exact Socket publish + current ingress Lease/Owner/Generation/DispatchContext 验证之后、Listener READY/首个 receive 之前；保留当前 `requiresIngressLease` predicate；不复制 P0 无条件 acquire；release 仍按当前 owner identity exactly once。 | `SELECTIVE_ENERGY_CANDIDATE` | `REVIEWED`（待用户批准实现） | P0 TrackingService blob `42b94d5f778d8e567b11dfa28399823b935f502e`；P0 contract test blob `a2eb86dd14a804d4c10d04a8084828d1810f3b4d`；Integration TrackingService blob `479e82de7686f0d8129ac629ad8ca0a800c5faac`。只读核对发现 P0 acquire 位于 listener Runnable 内，实际在 Thread.start 后、READY/receive 前；静态测试只验证文本顺序。 | 当前 Integration 无 MulticastLock 定向 runtime test；P0 contract test 非运行时锁测试。实施前需批准测试 seam/窄组件方案；覆盖 failed admission/bind/lease、stale-currentness race、single acquire/release、stale owner 不释放 replacement；AVD Gate1 增加 held/released 状态断言。 |

### 28.5 迁移规则与防重复
- 本表先为当前执行中的 F49 建立完整生命周期记录；不把历史 F01–F52 的旧状态自动推定为已关闭。
- 后续每当一个功能进入实现/验证/关闭阶段，更新本节对应行，并同步 §13 精确 SHA 证据索引、§10 分支处置（仅在分支整体处置变化时）和恢复入口。
- 已完成批次（P19、NSP-01/02、ZL03 A/B/D、ZL04、BATCH-AVD-01、PR20 等）沿用原有详细证据，不重新执行；需要纳入销项闭环视图时，只做证据引用映射，不重跑审计/测试。
- 对尚未逐项审完的 44 分支独有增量，状态必须保持 `UNREVIEWED` 或当前真实审查状态，不得因本表建立而整体改成已销项。
- 所有功能必须有唯一 Feature ID；同一功能跨分支重实现时，通过来源关系/实现证据关联，不重复创建语义相同的吸收任务。


### 28.6 F49 销项关闭证据（2026-12-26）

- **最终状态：`CLOSED`**。关闭依据为精确实现提交 `58eb95bc33d2544e2a2a564d9e9f8f3c5a7d305b` 的所有适用 CI Jobs 到终态且成功，定向回归与现有 E4 双 AVD 生产网络验收均通过。
- Build APK #4636：Run ID `51893082582`，head SHA 与实现提交一致；started `2026-12-26T03:53:19Z`，completed success（最后更新 `03:57:44Z`）；10/10 Jobs success。Android unit-test artifact `17890521736`，209 个文件；100 个 JUnit XML suites 汇总 656 tests、0 failures、0 errors、0 skipped。新增 `TrackingServiceReportFailureIsolationTest#httpReportFailureFetchesRemoteConfigWithoutStartingPrimaryListener` 为 1/1 pass。
- Gate 1 #135：Run ID `51893082578`，同一 head SHA；completed success（`03:57:29Z`），1/1 Job success。Artifact `17889749134` 包含 sender/receiver instrumentation logs、网络状态、Traffic counters、N1/N2 诊断。两侧 `productionLongMessageDeliveryAcrossIndependentAvds` 均通过；sender 20.301s、receiver 17.515s。两条 2700-byte 消息各为 9 fragments，sender 断言 durable ACK bitmap `111111111` 和 authenticated final ACK；receiver 断言完整 SQLite Inbox body、partial fragment count 为 0。AVD-N1 Wi-Fi loss/recovery 4.471s、AVD-N2 callback burst 28.072s 均通过。Gate0 topology smoke sender/receiver 分别 0.052s / 1.831s；Debug process/SQLite isolation Job success。
- **AVD 适用性判定**：F49 的独有行为是本地 HTTP report 失败后的控制流隔离；本地 HTTP fixture + Robolectric 能直接、确定性地断言 503、config GET 仍执行、failure counter 保留、Primary Listener 未被创建。把这个 HTTP fixture 再搬入 AVD 不增加必要的网络/硬件覆盖，因此 F49 专项 AVD 测试判定为 N/A；同 SHA 的 E4 Gate1 作为生产 UDP Listener/网络路径无回归证据保留，但不冒充 F49 HTTP 503 专项验收。
- 无生产分支同步、PR 合并或部署；F49 只进入 Integration。回滚边界是 revert 实现提交 `58eb95b`，不影响来源分支历史。


### 28.7 F50 只读适配审查（2026-12-26）

**精确来源确认**
- Repository：`shua00/rebackmyphone3`
- Source branch：`fix/p0-ts-net-01-primary-ingress-lease-20261203`
- Source HEAD：`6fec8eb5b8198e57c8f9e1939436fe4f9cd16648`
- P0 TrackingService blob：`42b94d5f778d8e567b11dfa28399823b935f502e`
- P0 contract test：`tests/test_ts_net_01_primary_listener_admission_contract.py` blob `a2eb86dd14a804d4c10d04a8084828d1810f3b4d`
- Current Integration TrackingService blob：`479e82de7686f0d8129ac629ad8ca0a800c5faac`（F49 已在此 blob）

**实际执行顺序校正**
- Current Integration：`startRescueListener()` 在 Instance admission 后、创建 Listener Thread 前就获取 MulticastLock；socket create/bind、socket publish、`LanChatDispatchContext.capture()` 均发生在 acquire 之后。当前还受 `LanChatListenerPathFingerprintPolicy.requiresIngressLease(listenerPathFingerprint)` 约束。
- P0：`LanChatDispatchContext.capture()` 在 source line 10037、currentness check 在 10040、acquire 在 10056；但这些语句处于传给 `new Thread(() -> { ... })` 的 Runnable body 中，实际执行发生在外层 `listenerThread.start()`（source line 10457）之后。Acquire 发生在 `lanChatListenerRetryBackoff.markReady()`、peer beacon/outbox scheduling 和首个 `rescueSocket.receive()` 之前。
- P0 contract test `test_multicast_lock_is_acquired_only_after_ingress_lease_capture` 只检查 source text 中 `capture()` 的 index 小于 `multicastLock.acquire()`；它没有检查 Thread.start 的 runtime order，也没有真实锁状态、失败 admission 或 acquire/release race。
- 因此，旧记录“P0 在 Thread.start 前 acquire”的结论错误，现已修正。**F50 的正确目标不是必须在 Thread.start 前 acquire，而是在 exact current ingress Lease 验证后、Listener READY 和首次 receive 前 acquire。** Listener Thread 已启动但尚未进入 receive loop，不会提前接收数据；无需为锁获取而把 Socket/Lease 全部前移到 Thread.start 之前。

**适配边界**
- 只移动 acquire 时点；保留当前 `requiresIngressLease` guard，避免 P0 无条件 acquire 导致 legacy/no-lease 路径锁获取范围扩大。
- Acquire 前必须在当前 owner/lifecycle 同步域中再次核对：Service not destroyed、active Listener Instance exact match、Instance owns published Socket、ResourceOwner active、PathVersion current、DispatchContext current。
- 不把 acquire 放入 Path Write Gate；不改变 PathPlan、Listener Admission、socket bind、retry/backoff、HELLO/ACK 或 Path A→B fallback。
- 现有 release helper 已在 `rescueLock` 下串行化；receive-loop finally 仅由当前 owning Listener release，onDestroy 和 attach/start failure 路径继续使用同一幂等 helper。实现时必须保留 stale old Listener 不得释放 replacement owner's lock。

**测试与 AVD 适用性**
- 当前 `TrackingServiceLanFallbackIntegrationTest.java`（blob `cd8c8a2000c4a51bdcdccd6c19dcb2b08c3f2a6a`）没有 MulticastLock assertions；P0 Python static contract test 不是 runtime Android test。
- 需要定向测试：rejected admission / bind failure / Lease capture failure / stale Lease 在 acquire 前失效均不 acquire；正常 current Listener 在 READY/receive 前 acquire 一次；destroy/retire release exactly once；stale Listener finally 不释放 replacement owner。
- **AVD 适用：是。** E4 debug `E4CrossProcessSessionHarness` 已能读取 active Listener、Lease、Socket、Owner、Path 状态；可扩展只读 `multicastLockHeld` 状态，Gate1 receiver 在 ROLE_READY 后断言 held，N1 Wi-Fi loss/retire 后断言 released，recovery 新 Listener READY 后断言 reacquired。AVD 能验证 Android Service/lock lifecycle 与网络路径；不能替代真实 OEM 对 multicast 接收、Doze/屏幕关闭和实际能耗的真机验收。
- **当前处置：`REVIEWED / APPROVAL_PENDING`。** 本次只读审查未改 runtime、未新增测试、未触发应用 CI；需要用户批准后才进入单一实现批次。


### 28.8 F50 implementation and verification in progress (2026-12-26)

**Implementation**
- Authorized scope: move MulticastLock acquisition to after exact published Socket + current ingress Lease/PathVersion/ResourceOwner/DispatchContext validation, before Listener READY/first receive; retain requiresIngressLease; exact owner-only release; add Robolectric lifecycle tests and E4 lock-state assertions.
- Runtime implementation commit: e25e351f20e9bff67c800d70e782bd906fee90d9.
- TrackingService: removed early admission-time acquire; added post-capture acquireLanMulticastLockForCurrentListener with checks for exact active Listener Instance, published Socket, owned Thread, Service generation, current PathVersion, active ResourceOwner and current DispatchContext. Added multicastLockOwner identity; listener cleanup releases only if it still owns that exact lock; onDestroy remains the sole unconditional Service teardown release.
- Test and AVD tool changes in same runtime commit:
  - TrackingServiceLanFallbackIntegrationTest: normal acquire/release exactly once; legacy/no-context/failed socket publication/stale Lease/rejected admission no acquire; delayed old Listener release cannot release replacement owner.
  - E4CrossProcessSessionHarness: read-only multicastLockHeld status in network status and per-role diagnostics.
  - E4DualAvdProductionDeliveryTest: sender and receiver ROLE_READY require held lock.
  - E4NetworkSwitchIntegrationTest: N1 requires held at baseline, released after Wi-Fi loss/old Listener retirement, reacquired after recovery.
- Python source-contract test tests/test_lan_p2p_core.py was updated to enforce capture → owner-aware acquire → READY order and owner-specific release (commit 4cdd8c2ed26f9babe32a9202d66e72ac8c35d3e9). A Robolectric assertion for unpublished Socket admission was added in de96731942e06c548690b474010b8488e32c2a48.

**CI evidence**
- Run 51899481888 (runtime commit): Python validation failed because the pre-existing static source-contract test still expected the removed early multicastLock.acquire() in admission; all other jobs, including Debug process/SQLite isolation and dual-AVD direct UDP topology smoke, succeeded; build skipped due failed dependency. This was a stale test contract, subsequently updated.
- Run 51899666635 (contract update): all Jobs success; validate-python success; dual-AVD direct UDP topology smoke and Debug process/SQLite isolation success; Android APK build skipped because the commit changed only test-contract files.
- Run 51899695510 (latest app test commit): all Jobs success. Build APK completed, uploaded APK and test reports. testDebugUnitTest: 659 tests, 0 failures, 0 errors, 0 skipped; TrackingServiceLanFallbackIntegrationTest: 16 tests, 0 failures/errors/skips. E4 direct guest UDP topology smoke and Debug process/SQLite isolation both succeeded.
- E4 Gate1 Run #139 / 51899481803, attempt 1: failed before application production-role tests. Receiver emulator 10.0.2.17 had wlan0 up and LinkProperties reported 10.0.2.0/24, but ip route show table wlan0 had no IPv4 peer subnet route and ip route get 10.0.2.16 returned Network unreachable. Artifact 17893247636 contains the failure snapshot. This is an AVD guest per-network route installation failure, not an F50 application assertion; route gate was not weakened.
- Gate1 same-job retry attempt 2 is currently in_progress, Job 160461140854. Must follow every step through terminal result. If it reaches application roles, inspect sender/receiver MulticastLockHeld assertions, N1 release/reacquire assertions, N2 stability, and final artifact/timing. If route installation fails again, retain the failure evidence and investigate AVD guest network re-registration before further retry.
- F50 is not closed until Gate1 completes successfully. No production branch sync, PR merge or deployment.

**Next action:** continue monitoring Run 51899481803 attempt 2 / Job 160461140854; only after its terminal result update F50 to CI/AVD verified or record the remaining blocker.


### 28.9 F50 E4 Gate1 AVD route-environment blocker and bounded recovery (2026-12-26)

- Build retry for Run 51901351299 completed successfully: all 10 Jobs success; the earlier FileLogger pending-queue failure did not reproduce. This is a successful retry, not grounds to alter FileLogger production logic.
- E4 Gate1 Run 51901351355 / Job 160473532356 failed before either production-role instrumentation began. The failing phase was `guest_network_and_route_ready`.
- Artifact 17895315824 (SHA256 `f585e110a1c04314ef8733c4a86ba90bc659207df4dc3f2c083665d93279a655`) shows emulator-5554 wlan0=10.0.2.17 and peer=10.0.2.16. Wi-Fi Network 100 was CONNECTED; LinkProperties and the main route table listed 10.0.2.0/24 via wlan0, but `ip route show table wlan0` contained IPv6 routes only and `ip route get 10.0.2.16 from 10.0.2.17` returned Network is unreachable. Previous Gate1 attempt had the same mismatch on the other guest. This is a repeatable AVD policy-route initialization fault, not an application UDP or MulticastLock assertion.
- The strict gate remains unchanged: it still requires the IPv4 peer subnet route in the actual wlan0 policy table; no route is injected and no LinkProperties/main-table fallback is accepted.
- Environment-only recovery: if either guest fails the strict route check, perform one bounded Wi-Fi disable/enable cycle on both guests. Confirm each wlan0 loses its IPv4 address before re-enabling, refresh both addresses and /24 subnets, require distinct addresses and a shared subnet, then rerun the same strict active-Wi-Fi + policy-route check for both guests. If recovery fails, the job remains failed with diagnostics.
- No Android runtime behavior changed in this correction. F50 remains `CI_VERIFIED / AVD_GATE1_PENDING`; production-role lock assertions and N1/N2 acceptance have not yet run in this attempt.


## F50 closeout — latest CI and dual-AVD evidence (2026-12-26)

- Runtime implementation baseline: Integration commit 43938e777c6c56c414f623357f9ff163e307243c. Build Run 51901351299 completed/success, 10/10 Jobs success.
- Latest diagnostic-only E4 Gate 1 run: 51905571090, HEAD 9c36de33b75b7caafd31d68b324ea22406a79f4c, run completed/success; Job 160478760357 completed/success and every step passed. This commit adds bounded netd route provisioning diagnostics only; it does not change Android runtime behavior or relax route/acceptance assertions.
- Artifact: 17895267391, e4-gate1-dual-avd-diagnostics, 236845 bytes, SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f.
- Receiver production role: MULTICAST_LOCK_ROLE_READY held=true exactOwner=true before ROLE_READY. Sender role logs held=false exactOwner=false; expected because the Sender role is not the Primary Listener owner and must not acquire that lock.
- Production delivery evidence: natural discovery starts with zero initial targets and expands only after authenticated chat.ack; two 2700-character messages committed to Receiver Inbox; restart recovery restored 8 unfinished fragments and completed a 2700-character message; lease-revoke scenario committed ACK after old socket/path became non-current.
- N1 Wi-Fi loss/recovery passed; N2 callback burst passed. Strict guest route validation remained in force; one bounded environment Wi-Fi re-registration completed before production instrumentation, without route injection or relaxing the gate.
- F50 state: CI_VERIFIED / AVD_VERIFIED. Not DEVICE_VERIFIED, not production-synced, and not a release approval. OEM/Doze/screen-off/physical Wi-Fi behavior remains for the planned real-device stage.
- No runtime code changed in diagnostic-only commit 9c36de3. Do not rerun F50 merely to reproduce already-passed evidence unless a later runtime SHA changes or a concrete regression is found.


## P0 F51/F46/F47/F07 currentization review (2026-12-26)

- Integration HEAD at review start: 0e6ef033aebc4ecd0221542e947ae516830336de; TrackingService Blob fbb4d4d0148aca2ad29eb5ea1a54a6268ec8f104.
- P0 candidate HEAD: 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648; TrackingService Blob 42b94d5f778d8e567b11dfa28399823b935f502e.
- Compare: merge-base 74cce04635644a6e783254684bf1a93cfd835304; P0 ahead 146 / behind 1382; compare reports 17 changed paths. This is a provenance/delta boundary, not permission to merge the branch.
- F51 current Integration finalizer invokes revokeLanChatListenerResource(listenerInstance), which calls requestStop(), and only afterward tests !listenerInstance.isStopRequested() before recording failure. This makes genuine bind/receive failures liable to be suppressed. P0 snapshots stopRequestedBeforeCleanup before its own revoke and uses the snapshot for failure accounting.
- F07 current Integration uses anonymous handler.postDelayed callback without a replaceable identity. P0 stores pendingLanChatListenerRetry, cancels replaced callbacks, checks pending identity inside callback, cancels on new admission and onDestroy, and refuses scheduling while a listener is already active.
- F46 current Integration catches Thread.start RuntimeException, cleans up, then rethrows without completing recovery. P0 distinguishes generation handoff (immediate event-driven trigger) from same-generation startup failure (record failure and schedule retry).
- F47 current Integration attachThread/startAllowed failure paths can clean up and return without a generation-changed handoff. P0 checks generation and triggers admission when the old pre-start Instance was invalidated by a new generation.
- P0 static contract test a2eb86dd14a804d4c10d04a8084828d1810f3b4d contains 12 source-level checks for F51/F07/F46/F47 ordering and recovery. The inspected Java backoff test Blob 297960d6384461e740ea02f61456ca947aa1b1f6 is identical in both branches and tests only backoff arithmetic; no deterministic Java runtime race tests for the above lifecycle behaviors were found in the inspected test inventory.
- Residual test requirements: (1) genuine failure increments once; (2) intentional stop/destroy does not increment; (3) stop-intent-vs-snapshot race has a defined outcome; (4) stale old Listener finally cannot affect replacement failure budget/owner/lock; (5) already-dequeued stale retry Runnable is no-op after replacement/cancel/destroy; (6) Thread.start injected failure cleans Owner/Lease/Socket/MulticastLock and follows bounded retry; (7) pre-start generation change causes exactly one new admission; (8) duplicate events do not create duplicate retry/admission.
- Adaptation constraint: P0 branch still uses legacy releaseLanMulticastLock() without exact owner argument, while Integration F50 uses owner-aware releaseLanMulticastLock(listenerInstance). Preserve the Integration F50 owner identity semantics; never copy P0's old lock-release implementation wholesale.
- Status: REVIEWED / ADAPTATION_REQUIRED. Read-only audit only; no runtime/test/workflow changes authorized by this review.


### 28.10 Authorized narrow listener test-seam batch (2026-12-26)

- User approved package-private test seams and deterministic seam tests only; no runtime defect fixes.
- Integration commit `d51e3c593473bb905b3ef4ccca82202ae269bbff` changes only `TrackingService.java` and adds `TrackingServiceListenerLifecycleSeamTest.java`.
- Two seams preserve exact default operations: Thread.start and Handler.postDelayed. Four tests verify the delegation and injection/capture points.
- This is not F51/F46/F47/F07 closure. No stop-intent snapshot, stale-owner finalizer guard, retry callback identity/cancellation, start-failure recovery, or pre-start generation handoff was implemented.
- Build APK Run `51907829193` and E4 Gate 1 Run `51907829261` remain in progress at this checkpoint. Build must run unit tests and report the new test class; both workflows must be followed to terminal state.
- Continue updating the continuation/currentization docs after CI terminal results. No production sync, PR merge, install, deployment or real-device operation.


## 8. Source-contract correction and CI retry — 2026-12-26

- First Build APK Run `51907829193` reached `validate-python` and failed one of 633 tests: `test_primary_listener_rechecks_destroy_state_before_thread_start_and_socket_bind` still searched for the literal `listenerThread.start()`, which moved behind the new exact-delegation seam. The failure was a stale source-text expectation, not an Android runtime or network failure. The Build job was skipped because its validation dependency failed.
- Corrective commit: `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`, changing only `tests/test_lan_secondary_listener_contract.py`. The contract now checks that `startLanChatListenerThread(listenerThread)` remains after the `startAllowed` gate and separately asserts that the seam's default implementation still contains `listenerThread.start();`. No check was removed or relaxed.
- Retry Build APK Run: `51908033563`, head SHA `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`, in progress at this checkpoint. Its Android unit-test/build job has not yet reached terminal state.
- E4 Gate 1 Run `51907829261`, tested app/source SHA `d51e3c593473bb905b3ef4ccca82202ae269bbff`, remains in progress. It tests the same Android app code as the retry SHA; the retry commit only changes a Python source-contract test.
- Continue following all jobs in the retry Build and E4 Gate 1 runs to terminal state. Do not call the batch complete until the full Build passes, `testDebugUnitTest` reports the new Java seam test class, and the applicable E4 run is terminal.

### 28.11 Listener test-seam CI and dual-AVD terminal evidence (2026-12-26)

- Build Run `51908033563`: terminal success, 10/10 jobs. Tested commit `369adf4fe55e52e1ffbe7007d46f127fa92f3cdc`.
- Android unit-test artifact `17895424674` parsed: 101 suites / 663 tests / 0 failures / 0 errors / 0 skipped. New `TrackingServiceListenerLifecycleSeamTest`: 4 tests, all passed.
- Build artifacts: diagnostic/slim APKs `17896890335`; dual-AVD network diagnostics `17896910903`; process isolation reports `17896219001`.
- E4 Gate 1 Run `51907829261`: terminal success on app source `d51e3c593473bb905b3ef4ccca82202ae269bbff`. Separate cold-boot API30 AVDs completed production receiver ROLE_READY and sender delivery/durable ACK; N1 Wi-Fi loss/recovery and N2 callback-burst phases succeeded. Diagnostics artifact `17896661104`.
- Build-run dual-AVD UDP/long-message smoke and E4 process/SQLite isolation jobs passed. Phase durations and exact artifact refs are in `DEVICE_FINDER_F51_F46_F47_F07_CURRENTIZATION_20261226.md`.
- Close only the narrow seam scaffold gate as CI/dual-AVD verified. F51/F46/F47/F07 remain open because tests do not yet exercise their lifecycle races or recovery contracts. Next step is behavior-level deterministic harness design, not automatic runtime modification.
- No production sync, merge, install, deployment or real-device test.



### 28.12 F46/F47 minimal runtime adaptation — terminal evidence and cost (2026-12-26)

- Integration commit `fb6acc2d50afbce0b860393ab6e9883979b67b49`; 3 files, +114/-1 (115 changed lines): TrackingService +51/-1, lifecycle test +40, Python contract test +23.
- Build Run `51909618146` attempt 2: 10/10 jobs success; Android reports 668 tests, 0 failures/errors/skips. E4 Gate 1 Run `51909618209` attempt 2: success.
- E4 dual-AVD proves natural discovery/route-cache population after authenticated chat.ack, durable ACK for two 2700-character messages, receiver restart recovery of 8 partial fragments, ACK after lease revoke, Wi-Fi loss/recovery, and callback-burst stability.
- Five new Java decision tests plus four seam tests pass. Residual limitation: the five decision tests cover the pure recovery classifier; they do not force the entire private listener start/cleanup/retry path with an injected Thread.start failure. Keep F46/F47 classified as CI/AVD verified, not exhaustively race-proof.
- Benefit: generation-aware immediate handoff and same-generation bounded retry selection without breaking F50 exact-owner MulticastLock semantics. Cost: 51 runtime lines net +50, 63 test lines; no dependency, new worker, polling, or module. Favorable localized trade-off with the above test-coverage caveat.
- F51/F07 remain open; no production sync/merge/deployment/device operation.


### 28.13 F02 complete PathPlan / Primary Admission gate — Integration closeout (2026-12-26)

- Integration final tested SHA: `7714233479a1bffafa74f63fbaf60b3b2e076f89`; production TrackingService Blob: `8f216a6577151320aec1214a492c394fa7e8fb91`.
- Runtime delta: `lanChatPathPlanReady` becomes true only after successful publication of a complete path snapshot, including complete empty. Both `triggerRescueListener()` and `startRescueListener()` require the pure `LanChatListenerPathAdmissionPolicy`; modern Android needs a concrete planned primary and usable fingerprint. API21–22 verified legacy Wi-Fi fallback remains.
- Tests: 7 Java policy cases; 3 Python source-contract tests; existing listener seam, primary UDP and two-Service integration fixtures aligned with explicit PathPlan readiness.
- Build #4658 (`51930618638`) 10/10 jobs success; Android 689/0/0/0; Python 639 tests. Dual-AVD direct UDP passed on final SHA; API30 process/SQLite isolation passed. Gate1 #151 (`51930163000`) passed on prior tree SHA `4e30c0ac`; final tree differs only by test-fixture readiness, and the TrackingService Blob is identical. Gate1 confirms production delivery/durable ACK, N1 Wi-Fi loss/recovery, and N2 three callback-burst cycles with one Listener/Lease/Network after each settle.
- Cost: 7 files +192/-8; runtime TrackingService +37/-3, new pure policy class +28. No dependencies, workers, scheduler, timer, polling, scan, socket or MulticastLock changes.
- Energy: event-driven readiness only; no new idle work. No idle-power measurement; no measured near-zero-energy claim.
- Initial Build #4657 had two two-Service setup failures because the test fixture omitted ready publication after installing a synthetic complete PathPlan; fixed in #4658 without relaxing production admission.
- F02 is now the prerequisite satisfied for F48; next absorb only optional-AP ambiguity preservation, then F48 absent-primary event wake. No production promotion/merge/deploy/install/real-device validation.


### 28.14 Optional AP ambiguity preservation — Integration closeout (2026-12-26)

- Integration final tested SHA: `096304116174fda58b6045943db47a84204f9926`.
- `LanTransferPathSet.select()` now discards multiple ambiguous optional unrepresented candidates only when already-validated Android Network paths exist; the verified STA set is preserved. Without a verified Android path, ambiguity remains an IOException/fail-closed result. Cellular/VPN-only candidates remain excluded.
- Two files, +31/-4. `LanTransferPathSetTest`: 12 tests, 0 failures.
- Build #4659 (`51931712460`) 10/10 jobs success; Android 691/0/0/0; Python 639 tests. Dual-AVD direct UDP, API30 process/SQLite isolation and Gate1 #152 (`51931712342`) passed.
- Gate1 diagnostics artifact `17905034168`: long-message delivery/durable ACK, N1 Wi-Fi loss/recovery and N2 three Wi-Fi cycles; settled state retained one Listener/Lease/Network while generation/path revision advanced.
- No TrackingService change, new dependency/class/module, worker, scheduler, timer, polling, scan, socket, Listener or MulticastLock change. This is a snapshot selection fix only; no new idle work or network traffic. No idle-power measurement.
- Next: F48 event-driven absent-primary wake; preserve F02 readiness and F50/F51/F07 ownership. No production promotion/merge/deploy/install/real-device validation.


### 28.15 F48 absent-primary event wake — Integration closeout (2026-12-26)

- Integration final tested tree SHA: `9ae0754b390a6b61a4a3ffb1cbba482048b58d4c`; production TrackingService Blob: `e712c5a1b1dcca14cdb7f3d92d151a3a8b3a55b5`.
- Event sources: unchanged-fingerprint Wi-Fi path refresh after PathPlan publication; hotspot/tethering broadcast after registry and PathPlan refresh; explicit user refresh. All use a single F02-gated helper.
- F07 preservation: `triggerRescueListener()` returns while the existing replaceable retry callback is pending; the callback clears its identity before requesting the original handoff. Event storms cannot cancel or bypass a pending backoff.
- Tests: 3 new Java lifecycle-seam tests; 3 Python source contracts. Build #4661 (`51933431803`) 10/10 jobs success; Android 694/0/0/0; Python 642 tests.
- Dual-AVD direct UDP job `160567442286` and process/SQLite job `160567442523` passed. E4 Gate 1 #153 (`51932946073`) passed on preceding tree; final commit `9ae0754b` changes only a test field name, and the TrackingService Blob is identical. Gate 1 artifact `17907015144` confirms durable long-message delivery/ACK, N1 Wi-Fi loss/recovery and N2 three callback cycles with one Listener/Lease/Network per settled cycle.
- Cost: 3 files +163/-15; runtime TrackingService +31/-4. No new timer, polling, scan, worker, scheduler, socket or MulticastLock. No idle-power measurement.
- Initial Build #4660 had one test-only NoSuchFieldException caused by a misspelled readiness field; corrected and retested in #4661. No production change.
- Next: F49 remove only the unrelated HTTP/report failure wake of the LAN UDP Primary; preserve report/config retry. No production promotion/merge/deploy/install/real-device validation.


### 28.16 F49 HTTP/report and LAN Listener decoupling — already satisfied (2026-12-26)

- Integration final tested tree SHA: 2df36a3a973fa0131649585c31edc9ae13105136; production TrackingService Blob unchanged from F48 (e712c5a1b1dcca14cdb7f3d92d151a3a8b3a55b5).
- Source audit: sendReport() contains no triggerRescueListener(); failure accounting, fetchRemoteConfig(), and scheduleNextReport() remain.
- One Python source-contract test added (+11/-0). Build #4662: 9 jobs success, Android Build skipped by change detection; Python 643 tests pass; dual-AVD direct UDP and process/SQLite isolation pass. Android unit and Gate 1 evidence remain from #4661/#153 on identical runtime Blob.
- No runtime code cost, new listener/socket/worker/timer/polling/scan or energy impact. No idle-power measurement.
- F49 is closed as already implemented; P0 selective absorption has no remaining identified Primary Listener runtime delta. Next: F60 Store race test-only audit. F61 requires G-M26 and separate approval.


## 10.4 Second-pass 44-branch lineage verification and stale-disposition corrections — 2026-12-27

The second-pass checkpoint is `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md`. It refreshes the 44-branch inventory (42 sources excluding Production and Integration) and recomputes every source branch against pre-audit Integration HEAD `9f4b45b9b0e3ba9aeecde84f0e4ff130a4516d0c`. Compare counts are Git metadata, not feature or absorption counts.

**Corrections that supersede conflicting earlier statements:**

1. B01 / Startup ancestry is Dialer Recovery Selfcheck → Startup Ready Instance Isolation → B01-B12 Fault Injection → Network Snapshot Extraction → Log3776 Recovery → Cross-Platform. Direct edge additions: 29 / 11 / 237 / 482 / 117 commits, all with zero behind. Earlier B01 → Dialer ordering was wrong.
2. ZL03 A → B → C is a verified chain (11 then 4 commits); D diverges from A. `integration/zl03-a-d` is separately diverged. PR #17 remains Open/Unmerged; compare against the pre-audit Integration baseline is 199 ahead / 743 behind / 45 changed files. Withdraw the old row-19 assertion `ANCESTOR_ALREADY_INTEGRATED`; selected A/B/C/D feature dispositions remain valid, but they do not establish that PR #17 was merged or the branch fully absorbed.
3. PR #21 remains Open/Unmerged. F61 G-M26 is already absorbed but is a distinct negative-ingress proof for an invalid 899-byte `chat.message`; it does not replace PR #21's schema-valid 899-byte `chat.fragment` positive-path coverage. Keep PR #21 separate and approval-gated.
4. PR #19 remains Draft/Open/Unmerged and is the final convergent audit endpoint for INIT-04, Snapshot/Multipath, and B01/Startup lineages. Preserve the 173/173 path inventory and existing dispositions; finish current-head Blob/semantic currentization without rebuilding the inventory.
5. PR #20 is Closed/Merged by squash; do not re-absorb its source branch.

The 42-branch compare table, verified edges, provisional branch classes, and Pass B currentization queue are recorded in the second-pass checkpoint. The checkpoint is the current source for the refreshed structural snapshot; this section does not claim all 42 branches' feature semantics are fully closed.

No runtime/test/workflow changes or merge/promotion/deployment/device operations were performed.


## 29. BC-06F cross-platform closeout and U01/U28/U30 audit/field cross-map — 2026-12-27

- Exact Integration HEAD `0eb79f960a584c5a3b7b9048c848d745f92f14e0`; Build Run #52087552403: 14/14 jobs SUCCESS. Android 105 suites/720 tests; Python 688 pass/1 skip; Windows/Linux selected simulator and BC-06D race suites pass.
- U28's original two-read Peer/endpoint TOCTOU is closed at the fixed-target authorization boundary by the per-target immutable RecoverySnapshot and final exact Route/Path/Lease/Outbox/target/retry/bitmap transaction. All three Python service wrappers carry the exact route token into core dispatch. This does not close BC-07B worker polling/Stop lifecycle, U39 observation ordering or U08 peer-type semantics.
- U30's six packet-kind vectors are adopted as a shared fixture and pass Python + Robolectric Android exact wire/HMAC tests. This is stronger than the former test-only candidate but not actual ART API30/API35 proof.
- U01's two confirmed canonicalization defects are fixed in Integration Java: slash escaping and Unicode code-point key ordering. Shared tests include slash/script text, Unicode/newline and mixed BMP/non-BMP extension keys. Keep U01 PARTIALLY_FIXED until ART API30/API35 execution and remaining quote/backslash/control/UTF-8/duplicate-key policy tests are supplied.
- Field cross-map: prior ZTE→Rescue2 long-message missing-final-ACK sample remains unresolved/UNVERIFIED; this batch has no current installed server/APK identity or post-change field trace. AVD Gate 1 is controlled API30 evidence, not OEM/Armbian evidence.
- Resource boundary: no new runtime idle work primitive or energy claim; no device/battery measurement. Production remains untouched; PR #17/#19 remain Draft/Open/Unmerged.
