# 暂停 / 未完成工作续接登记册

> 本登记册是治理总控的续接明细子文档，不取代 `GOVERNANCE_MASTER.md` 的唯一权威地位。目的：中断后按记录恢复，不重复无目标梳理。
> 建立基线：2026-12-19；生产权威分支 `feature/lan-p2p-v2-only`；核验 HEAD `3fd17977792e273d9822a66073762afbdc2f658b`。
> 本登记册记录的是暂停时已知事实，不代表相关分支、PR、CI 或外部环境在恢复时仍保持不变。恢复前必须刷新远端事实。

## 1. 续接规则

每项工作必须保留：唯一 ID、状态、目标、暂停原因、已完成证据、精确基线 SHA / Blob SHA / PR / Run ID、未完成事项、风险与证据边界、恢复前置条件、下一步动作、明确禁止事项。

恢复顺序：
1. 先读本登记册对应条目和它指向的专题文档/原始证据。
2. 重新查询生产与候选分支 HEAD、PR base/head、CI Run 的 tested SHA 和所有 Jobs 终态。
3. 比较当前 HEAD 与记录基线；若代码/测试 Blob 未变，只做定点复核，不重复全量审计；若有变化，只审查变化范围及受影响调用链。
4. 核对用户授权仍然有效。授权不明确时只读，不执行写入、合并、安装或部署。
5. 完成后更新本登记册、治理总控摘要和事件日志；关闭条目必须附精确证据，不能仅因长时间未处理而关闭。

状态：`PAUSED`（明确暂停）、`BLOCKED`（等待条件）、`IN_PROGRESS`（正在执行）、`READY_TO_RESUME`（恢复条件满足但尚未开始）、`CLOSED_WITH_EVIDENCE`（有证据关闭）。

## 2. 当前续接条目

### PAUSE-001 — Stage 0 Armbian 主机重启 / systemd 真实主机门禁

- 状态：`PAUSED`（用户此前明确暂缓 Armbian 主机操作）。
- 目标：补齐 Stage 0 / Phase 0 所需的真实 Armbian 主机服务重启、systemd 生命周期与发送端恢复门禁。
- 已完成：GitHub CI 中 Armbian minimal package 构建/清单校验有成功记录；该证据只证明候选包构建，不证明主机部署或 systemd 运行。
- 当前全局门禁：Stage 0 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`；不得把 CI 包构建记为 Stage 0 Exit。
- 暂停原因：用户明确要求暂不操作 Armbian 主机。
- 未完成：真实主机部署前检查、systemd unit/启动策略核验、服务重启与发送端恢复、日志/进程/端口证据、失败恢复验证。
- 风险/边界：仓库缺少 systemd unit 的历史审计发现仍需恢复时复核；minimal package 不等于完整 installer；不得推断主机当前部署版本。
- 恢复条件：用户明确重新安排 Armbian 主机操作，并提供/确认可操作窗口与目标主机。
- 下一步：先核实候选包 SHA、安装清单、目标主机现状与回滚方式，再执行最小化主机门禁。
- 禁止：未获新授权不得部署、重启服务、改 systemd 或更换运行版本。

### PAUSE-002 — PR #13 大范围候选拆包与独立审查

- 状态：`PAUSED`（生产同步未授权；先拆包审查）。
- 目标：从“Preserve LAN Listener retry budget on unchanged manual refresh”候选中分离出可独立审查的最小工作包。
- 已知基线（2026-12-19 前次审计快照）：测试仓库分支 `test/lan-p2p-recovery-init04-integration-20261217` HEAD `e2e72ea1e1b509f35fbc48379a6ec61fa4576908`；PR #13 指向生产仓库，base 快照 `a0bfe2146504be6a5561535166476c4a9eb6b7b2`，该 base 落后于生产 HEAD `3fd17977792e273d9822a66073762afbdc2f658b`。
- 已完成：PR #13 文件清单审计，169 个变更文件：Android runtime 44、Android/Python tests 89、Python runtime 5、docs 25、workflow 1、build/deployment 5。PR 标题不能代表实际范围。
- 重要限制：上述 SHA/文件数为审计快照，恢复时必须重新读取 PR #13 当前 base/head 和 files。
- 未完成拆分：① Android Recovery/INIT-04 runtime；② Android regression tests；③ Python service runtime + Stage0 tests；④ build/deployment/diagnostics；⑤ docs/evidence。每个包需单独差异审查、回归和 CI。
- 风险：PR #13 是 bulk candidate integration，不是窄修复；不得整体合并；不得把候选 CI 当作生产验收。
- 恢复条件：先确认当前 PR #13 仍存在且分支未改写，再选定一个最小包开始；每次只推进一个包。
- 下一步：刷新 PR #13 files/base/head；按文件与依赖关系建立拆分清单，先处理无 runtime 副作用的证据/测试边界。
- 禁止：整体合并 PR #13、直接同步所有 169 个文件、生产运行时代码变更。

### PAUSE-003 — INIT-04 / Recovery 真机验收（ZTE 优先）

- 状态：`BLOCKED`（等待用户安排真机测试；当前无现场验收结论）。
- 目标：验证 Core READY 与 LAN Listener READY 分离、Listener 生命周期恢复、Path/Lease 与 Peer Backoff 组合行为，优先 ZTE A2023BH Android 11。
- 已完成：隔离候选曾完成 INIT-04/Recovery 组合测试与多轮 CI；历史精确检查点包括 Run #4046（ID `49945508707`，SHA `890b16b5d14e805882d5183286bf835bd2346779`，10/10 jobs success）、Run #4055（ID `49947324032`，SHA `b5abe6988ca08d89506c92f94bb3277b0cedd31d`，10/10 jobs success）、Run #4057（ID `49956014085`，SHA `085e9e7b229ad25b57e524b287e3dec65565700b`，10/10 jobs success）。
- 未完成：现场 APK 安装身份绑定、ZTE 真机验证、STA/AP/VPN/多路径场景、故障恢复/重启场景、原始日志留证。
- 风险：这些 Run 的 SHA 是历史候选，不代表当前候选 HEAD；CI_PASSED 不等于 DEVICE_VERIFIED；此前 CI APK SHA 不等于现场安装 APK SHA。
- 恢复条件：用户明确安排真机窗口，并确定待测候选 SHA / APK；测试前登记新的 Test #。
- 下一步：刷新候选分支和 CI；选择唯一精确 SHA；从 `REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md` 建立测试编号，记录 APK SHA256 后再安装测试。
- 禁止：未经授权自动安装 APK、部署服务或宣称真机通过。

### PAUSE-004 — 长消息 / 分片链路问题的根因确认与 #3496 后续

- 状态：`READY_TO_RESUME`（只读证据核对可继续；修复仍需先确认当前候选基线与授权）。
- 目标：继续追踪长消息发送、分片、接收、ACK 和 Python 服务链路，区分 Android 接收端、Python decode/schema、服务间转发与现场网络问题。
- 已知上下文：此前对 rz/1213 复杂现场日志及 #3490/#3496 相关候选有专门讨论；用户指出运行版本为 #3490，长消息问题明显，并要求回到 #3496 基础收敛。该信息来自此前对话摘要，尚未在本次审计中重新核验分支/commit/日志文件。
- 已有历史证据：旧审计发现 Python `decode_packet()` 总数据报上限 1200 bytes、`server2.py` 使用 `recvfrom(4096)`；协议另有 `fragment_data` 400 字符限制；Android 与 Python 标准分片 RAW_BYTES=300 对齐。仅凭这些常量不足以解释现场失败；缺原始 datagram 与完整异常堆栈时根因仍为 UNKNOWN。
- 未完成：重新读取 #3496 的精确 SHA、PR/Run、变更文件；对齐 #3490 实际安装 APK/BuildInfo；定位最新 rz/1213 日志；逐条关联 message_id、fragment index/count、payload bytes、decode error、ACK/timeout；确认真实端到端链路缺口。
- 恢复条件：可读取对应 GitHub 分支/PR/Actions 与 tempfs 日志；先确认原始日志当前版本和路径。
- 下一步：只读恢复 #3496 基线与日志索引；优先构建单消息端到端证据链，不先改代码。
- 禁止：未定位根因前扩大 UDP 上限、放宽协议校验、改生产 Python/Android runtime。

### PAUSE-005 — Windows UDP ICMP Port Unreachable 与 Listener 生命周期验证

- 状态：`PAUSED`（独立验证缺口，未证明故障恢复）。
- 目标：验证 Windows UDP socket 收到 ICMP Port Unreachable 后，Listener 仍可处理下一条合法 datagram。
- 已完成：历史审计发现 socket 配置（包括 WSAIoctl）位于 try/finally 之前，配置失败可能绕过资源释放/重试；候选最小生命周期重构曾被建议，但未记录为已实施。
- 未完成：真实 Windows UDP ICMP 故障注入、下一条有效 datagram 验证、socket/thread owner 与重试证据；对 chat.py/server2.py 的生命周期修复需单独审查。
- 风险：没有真实故障注入证据，不能宣称 Listener 能从该错误恢复。
- 恢复条件：具备 Windows 可控测试环境和明确候选 SHA。
- 下一步：先审查当前代码 socket 创建/配置/try-finally 边界，再设计可重复故障注入测试。
- 禁止：以普通单测或模拟异常替代真实 ICMP 场景结论。

### PAUSE-006 — Android Secondary Listener promotion / primary loss 覆盖缺口

- 状态：`PAUSED`（覆盖证据不足）。
- 目标：验证 secondary-only 首次发现，以及 primary Listener 丢失后 secondary promotion 是否按 Path/Lease/generation 正确完成。
- 已完成：历史第三方审计将该项标为未证明；未发现可引用的完整 Android 端端到端证据。
- 未完成：生产调用链审计、主 Listener revoke 与 secondary promotion 竞态、Peer route 更新、真实接收与 ACK、OEM/STA+AP 场景验证。
- 风险：不能仅凭双 Listener 存在或单测通过推断 promotion 端到端可靠。
- 恢复条件：Recovery/INIT-04 候选 SHA 与测试基线确定。
- 下一步：先从 Listener plan/reconcile、lease revoke、route registry、dispatch/ACK 追踪一条真实调用链，再补针对性测试。
- 禁止：未经证据将该能力标记为已验收。

### PAUSE-007 — 第三方审计交付完整性与原始材料重建

- 状态：`PAUSED`（**第一轮审计与专项复核已形成阶段性成果；仅交付材料完整性收尾仍未闭环**）。本状态不得解释为第三方审计工作线整体尚未开展或整体未完成。
- 目标：确认第三方审计报告、原始材料和重建产物完整、可追溯。
- 已完成：审计分支 `audit/lan-p2p-third-party-package-20261217` 的历史 HEAD `068261cc057d0b38012531e5df53e87a7f907a23`；U-01 至 U-38 执行记录及多项风险已整理。历史审计曾指出 01A 原始报告缺失、01C 报告缺首段、05B1/B2 只有 SHA/行数而未完成全文字节/字符重建。
- 未完成：重新核对分支 HEAD；补齐缺失原件或明确不可恢复；验证重建文件字节/字符数与 SHA；区分第三方原始结论与独立复核结论。
- 风险：不得把报告摘要等同原始报告；不得把第三方结论归属为独立复核。
- 恢复条件：原始材料可访问或用户确认接受“不可恢复”封存。
- 下一步：从 audit 分支读取 manifest/报告清单，逐项核对缺失文件与重建证据。
- 禁止：伪造缺失内容、把摘要补写成原始报告。

### PAUSE-008 — chat.py / rescue2.py Outbox wake gap 与跨服务行为

- 状态：`PAUSED`（已确认缺口，后续修复/复验未在本登记册中证实完成）。
- 目标：确保 Outbox 有待发送数据时，跨服务唤醒与发送责任边界一致，避免只因本地服务事件而漏发。
- 已完成：历史审计 U-06 指出 chat.py/rescue2.py sender Outbox wake gap；此前项目已完成部分 chat.py/rescue2.py/server2.py 协议语义对齐与 CI，但不能据此推断 U-06 已关闭。
- 未完成：重新核对当前代码是否仍有 gap；明确事件生产者、Outbox owner、wake signal、poll/timeout fallback；补跨进程 E2E 和重启场景。
- 风险：若重复使用旧审计结论，可能把已修复问题误列为开放；恢复时必须先做定点 Blob/diff 核验。
- 恢复条件：当前三个服务代码 SHA 可核实。
- 下一步：比较当前 chat.py/rescue2.py/server2.py 与 U-06 审计基线，只审查 Outbox wake 相关差异。
- 禁止：未核实当前代码前直接重复实施修复。

### PAUSE-009 — server2.py 896-byte 附近长消息解析边界

- 状态：`PAUSED`（根因未知；不得将长度常量直接定为根因）。
- 目标：解释并修复真实长消息失败边界，保持协议兼容和安全限制。
- 已完成：历史分析排除了“1200-byte 总 datagram 上限”与“recvfrom(4096)”直接解释 895/896 失败的假设；标准 300-byte RAW fragment 的 Base64 长度与 400 字符字段限制对齐。
- 未完成：获取原始 datagram、完整异常文本/堆栈、发送端分片元数据、服务端解码/组装轨迹、接收端 ACK；复现边界并定位真正校验失败点。
- 风险：盲目扩大包长或放宽 schema/auth 限制可能引入资源/安全回归。
- 恢复条件：可取得对应原始运行日志/数据包与候选精确 SHA。
- 下一步：优先读取最新 rz/1213 日志并构建单消息时间线，核对 #3496 与实际运行版本差异。
- 禁止：没有原始失败输入和完整异常证据前不修改长度限制或协议校验。

## 3. 通用恢复检查表

- [ ] 当前生产权威分支 HEAD 已刷新，确认仍是目标基线或已记录变化。
- [ ] 候选分支 HEAD、PR base/head、merge-base 已刷新。
- [ ] CI Run 的 tested SHA 与当前候选代码/测试 Blob 已绑定；所有 Jobs 已到终态，skipped 单独列明。
- [ ] 相关原始日志、artifact、报告可访问且 SHA/来源可核实。
- [ ] 当前授权范围明确；未授权操作保持只读。
- [ ] 选择单一条目恢复，不并行扩大多个工作包。
- [ ] 结束后更新本登记册、治理总控和事件记录。

## 4. 本次建立边界

- 本次仅登记暂停/未完成工作，不表示启动上述工作。
- 未修改 runtime、测试、workflow、build/deployment、协议或分支关系。
- 未合并 PR、未安装 APK、未部署 Armbian、未执行真机测试。
- 本登记册中的历史 SHA / Run 只用于定位旧证据；恢复时必须刷新，不得当作当前状态。


## 5. 2026-12-19 工作线优先级决策（#4029 现场问题优先）

### 决策
- **第一优先：手机实际运行问题调查。** 当前用户明确确认手机运行版本为 #4029。以 #4029 为现场版本标签，先取得与该安装版本对应的最新真机日志，建立单条长消息端到端证据链，定位当前真实故障。
- **第二优先：第三方审计问题汇总与独立复核。** PAUSE-007 继续保留，不关闭、不丢弃；待第一优先工作形成清晰的现场问题分类后，再重建第三方审计原始材料，逐项区分仍存在、已修复、未复现、证据不足。
- 此排序是工作顺序，不代表第三方审计风险较低，也不表示其发现已被否定。

### 第一优先工作边界
- 当前现场基线：用户报告手机运行 #4029；对应历史构建记录为 Run 49858388723，commit 6bd346eb9cbd642e920212b5c62a048d19ce18f4，10/10 jobs success。尚无设备安装 APK 字节级 SHA-256，因此设备版本身份仍是基于用户提供的 build label，未达到 APK 字节级独立绑定。
- #4029 源码已包含 sender timestamp 持久化、ALREADY_DELIVERED 重复完成探测与 final ACK 重发等历史修复；这只说明源码/CI覆盖，不证明当前真机行为正确。
- 不得将 #3490/#3496 或 rz/1213 旧日志归因到当前 #4029 现场；旧日志只作历史线索。
- 先收集当前 #4029 对应的手机原始日志和对端/服务端日志，记录设备角色、时间、build identity、message_id，再沿 Outbox 创建/发送、fragment ACK/重试、接收缓存、Inbox commit、final chat.ack、ACK ingress/path/listener generation、发送端 Outbox terminal state 逐段关联。
- 将结果明确分类为：发送未发生、部分分片/ACK丢失、接收端已持久化但最终 ACK 回传丢失、或证据不足。不得在根因确认前改代码。
- 本次排序记录本身不授权安装 APK、修改 runtime/tests/workflow、合并候选、操作 Armbian 或启动真机测试。

### 第二优先工作边界
- PAUSE-007 仍为 PAUSED：先刷新第三方 audit 分支 HEAD 和 manifest，核对原始报告缺失项、截断项及重建材料的字节/字符数与 SHA。
- 第三方结论必须标注来源；独立复核必须另列证据。不得把摘要补写成原始报告，也不得将第三方结论冒充独立发现。
- 在第一优先工作完成分类前，不以第三方清单启动大范围修复；如发现明确高危且可复现的安全问题，应单独升级并先报告用户。

### 当前状态
- 排序已确定；第一优先的现场证据收集尚未开始/完成，等待当前 #4029 日志材料。
- 第二优先保持暂停，未关闭。


## 6. 2026-12-19 第三方审计阶段成果与未完成事项校准

> 本节是对 PAUSE-007 的状态澄清与证据索引；不改变 §5 已确定的工作优先级。第三方审计工作线不是从零开始。

### 已完成的阶段性工作（审计/复核成果）

- 审计分支：`audit/lan-p2p-third-party-package-20261217`；最近已核对的历史 HEAD：`068261cc057d0b38012531e5df53e87a7f907a23`。恢复时必须刷新当前 HEAD，不把该 SHA 当作实时分支状态。
- 审计包：135 files；ZIP SHA-256：`78d96152e155ee77d6700a96e653f4a09b062bfd097b46c9b34707bc987ab9b4`；固定代码审计基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。该包哈希与基线仅用于识别原始审计输入。
- 专题主跟踪文档：`docs/THIRD_PARTY_LAN_P2P_AUDIT_TRACKER_20261217.md`（审计分支）；综合评估：`docs/audit-reviews/GEMINI_FINAL_COMPREHENSIVE_TECHNICAL_ASSESSMENT_20261218.md`；统一矩阵：`docs/audit-reviews/UNIFIED_PRELIMINARY_FINDINGS_MATRIX_20261217.md`。这些是审计分支证据来源，不是生产运行时代码。
- 第一轮第三方审查及后续专项验证已归档；tracker 历史记录覆盖 U-01 至 U-38，并推进至第 45 阶段。**38 个 U 编号是追踪项，不等于 38 个漏洞，也不等于 38 项均已修复。**
- U-38（第 45 阶段）Run `50221945230`：Linux、Windows 两个 jobs 均 success；20 tests / OK。覆盖 3-node independent server2 process UDP/TCP E2E、同进程三服务 worker + SQLite/UDP、TCP transfer、cross-language socketpair/golden frames、Windows server2 lifecycle。此结果只证明列明的测试范围通过。
- U-28 Run `50089711341`：6/6 tests passed。已验证真实恢复 worker（同进程 + SQLite/UDP）场景中，恢复路径可能向新的 suspect/expired endpoint 发包，而 fragment helper 仍 pin 历史 endpoint；该项仍为 Medium，尚未修复，且未覆盖三种服务独立 OS process E2E。
- 其他专项证据例：U-32 Run `50218636507`（55/55）、U-33 Run `50219434771`（31 tests）、U-34 Run `50219857908`、U-35 Run `50220404971`、U-36 Run `50220917292`、U-37 Run `50221356652`。各项结论与适用边界以审计 tracker 和对应专项报告为准；通过测试不能直接改写为漏洞已修复。
- 综合评估与统一矩阵已经对发现进行风险分层：包括 U-01/U-02 高优先级关注项、U-03 条件性 Medium、U-27 Medium、U-28 Medium，以及若干 Low、条件性、未复现或测试治理项。恢复时必须逐项重新核对当前生产 Blob/diff 与证据，不得把历史评级直接当作当前生产漏洞状态。
- U-33 的专项结论不支持此前某些 timeout/per-peer PSK 风险假设；U-34 在 host JCA 环境拒绝非 P-256/畸形 key，但 Android ART/OEM Provider 未覆盖；U-36 证明 process-local lock 窗口存在，但当前 server2/rescue2 sender scopes 不同，未据此确认当前拓扑跨服务竞争漏洞；U-37 是 UI label consistency；U-38 是集成测试覆盖缺口，不是“没有任何 socket tests”。

### 尚未完成的三类工作（必须与已完成审计分开）

1. **审计交付材料完整性收尾（PAUSE-007 原目标）**
   - 01A 旧版 Gemini 原始报告曾无法找回；后续重新独立补审的报告不是旧报告恢复。
   - 01C 报告正文缺第一节，从第二节开始。
   - 05 报告摘要声称 6 项发现，但正文只有 5 项具体发现，另有一项待验证边界。
   - 05B1/05B2 的 19 个文件已核对 source blob SHA 与行数，但封装正文尚未全部逐字符重建验证。
   - 04A-07 报告标题、摘要与实际内容分类不一致。
   - 目标是补齐原件或明确标注不可恢复，校验重建材料的字节/字符数和 SHA，区分第三方原始结论与后续独立复核。不得伪造原始内容。
2. **Stage-0 三服务异构独立进程 E2E（U-38 暴露的下一道验证门槛）**
   - 当前 U-38 的三服务 worker 覆盖不能替代同时启动 `server2.py`、`rescue2.py`、`chat.py` 三种异构服务作为独立 OS processes 的完整 E2E。
   - 缺口包括 standalone/proxy chat.py 启动模式、真实 shared/isolated DB topology 与 scope、三服务 challenge/ACK、短/长消息、fragment ACK/retry/recovery、独立 shutdown 与 port release。
   - 综合报告建议先建立 Stage-0 harness，Linux + Windows CI 优先；该门槛未通过前不启动生产 runtime patch。
3. **生产问题逐项集中修复与验收**
   - 尚未由这批审计成果授权或完成生产 runtime 修复、生产同步、部署或真机验收。
   - 每项发现须重新核对当前生产代码和调用链，按“仍存在 / 已修复 / 未复现 / 条件性 / 证据不足 / 测试治理缺口”分类；只有有确切证据的项目才进入独立修复批次。

### 状态定义与当前安排

- 第三方审计与专项复核：**已完成一轮大规模阶段性审查与多轮专项验证**，成果应保留，不重置。
- 审计交付完整性：**未完成 / PAUSE-007**。
- Stage-0 三服务异构独立进程 E2E：**未完成 / 后续验证门槛**。
- 生产集中修复：**尚未开始 / 需逐项复核与单独授权**。
- 当前执行优先级仍为 §5：先调查手机 #4029 现场实际问题；随后恢复第三方审计材料收尾与问题独立复核。排序不代表审计风险降级。
- 本次校准只更新治理记录；不修改 runtime、tests、workflow、schema 或 build/deployment，不合并、不安装 APK、不部署/重启 Armbian、不执行真机测试。


## 7. 手机真机测试长期问题账本（独立主记录）

- 手机现场测试与缺陷生命周期现已独立登记于 `docs/PHONE_FIELD_TEST_LEDGER.md`。该文件是每轮真机测试、每个现场症状、复发、修复、CI、安装身份和真机复测的长期主账本；不得用普通会话摘要、修复 PR 或第三方审计 tracker 替代。
- 每轮测试使用稳定 Round ID；每个独立症状使用稳定 Issue ID。复发追加到原 Issue，不覆盖旧记录；不同症状不得为了方便合并成一个 issue。
- 代码修复、CI 通过、APK 生成、APK 安装、真机复测是不同证据阶段。CI 通过不得写成真机已解决；只有原场景充分复测后才可标记 FIELD_VERIFIED。
- 工作切换或会话结束前，必须写入当前 Round、未结 Issue、最近验证证据、下一步与未执行事项；后续恢复先读账本，不凭记忆猜测。
- 首个登记基线为用户报告当前运行的 #4029：Run `49858388723` / commit `6bd346eb9cbd642e920212b5c62a048d19ce18f4`。设备安装 APK 字节级 SHA 尚未取得；现场症状的精确复现步骤和原始日志仍待补充。此条不代表根因已确认或问题已解决。
- 历史 #3490/#3496 等轮次待按原始证据回填，不得将历史日志当作 #4029 当前现场证据。
- 此账本仅管理真机现场问题，不改变当前执行排序：先 #4029 现场调查，再恢复第三方审计；也不授权 runtime 修改、安装或下一轮真机测试。


### 真机问题必须反向改进前置验证（强制要求）

- 每个 `PHONE-ISSUE` 除了记录现场根因和修复，还必须建立关联的 `TEST-ESCAPE-PHONE-ISSUE-NNNN` 复盘：本应在哪一级仿真/自动化测试发现、为什么漏检、缺失了什么真实场景保真度、需要补什么确定性测试，以及如何证明新测试能拦截已知坏行为。
- 复盘范围按问题选择：静态/源码契约、单元/组件测试、Android 生命周期与网络状态模拟、并发/竞态、丢包/乱序/重复包、分片与 ACK、跨进程服务集成、Linux/Windows CI、OEM/设备边界。不得只补一个与生产调用链脱节的 helper 单测。
- 新门禁必须有“坏版本红灯”证据（原缺陷版本或受控 fault injection 下失败）和“修复版本绿灯”证据，并登记测试名、commit、完整 workflow/job 终态及日志。
- 下一轮真机测试前，必须先完成适用的前置模拟/CI 回归门禁；若问题确实只能由实体设备发现，需明确设备专属因素、可用代理验证和剩余风险，不能把“模拟困难”当作不复盘的理由。
- 真机问题修复完成不代表验证体系改进完成；两者分别跟踪、分别验收。具体模板和 release gate 见 `docs/PHONE_FIELD_TEST_LEDGER.md` §10。


## 8. 第三方审计与工程验证能力提升计划

恢复此工作线时，先阅读以下规范和复盘，不从头重做既有审计：
- `docs/THIRD_PARTY_AUDIT_STANDARD.md`
- `docs/SOURCE_AUDIT_COVERAGE_STANDARD.md`
- `docs/ENGINEERING_VALIDATION_STANDARD.md`
- `docs/ENGINEERING_ASSET_REGISTRY.md`
- `docs/audit-reviews/THIRD_PARTY_AUDIT_RETROSPECTIVE_20261219.md`

### 已完成的制度化文档批次
已在生产权威分支新增上述四份标准和一份阶段性复盘，并在治理总控登记。其内容明确区分第三方外审、内部自审、独立复核；定义送审材料 manifest/完整性门禁、全源码文件与行为双维覆盖、分段后的跨模块复核、known-bad 红灯/修复绿灯、CI 门禁和工程资产登记。

### 仍开放的实质工作
1. PAUSE-007 材料完整性收尾：逐项恢复/封存原始材料状态，核验报告摘要、正文、文件数、字符/字节和 SHA；补审不得冒充原始报告。
2. U-01..U-38 当前生产 HEAD 定点映射与独立复核：保留既有证据，不重置 tracker，不把编号视为确认漏洞。
3. Stage-0 三服务异构独立进程 E2E：server2.py、rescue2.py、chat.py 独立 OS processes，覆盖真实 DB topology/scope、challenge/ACK、短长消息、分片 ACK/retry/recovery、独立 shutdown/port release；Linux + Windows CI 优先。
4. 自我审计/仿真能力分批落地：网络故障注入、fragment/ACK replay、多进程编排、Android lifecycle/network simulation、SQLite contention、listener/lease race harness。
5. 建立审计者能力矩阵与小范围试审流程，并用成本收益/覆盖证据评价第三方交付质量。

### 执行边界
本次仅建立 Markdown 规范与阶段复盘；未修改 runtime/tests/workflow/schema/build/deployment，未执行完整审计材料重建、Stage-0 harness、runtime 修复、PR 合并、APK 安装、部署或真机测试。#4029 现场调查仍是第一优先级；审计工作线按既有成果恢复。



## 9. 项目可靠记忆、工作线路与新对话接续制度

项目长期状态以生产权威分支文档为可靠记忆，不依赖超长对话或模型记忆。新增标准入口：
- 工作线路：`docs/WORKSTREAM_REGISTER.md`
- 长期路线图：`docs/PROJECT_ROADMAP.md`
- 会话交接标准：`docs/SESSION_HANDOFF_STANDARD.md`
- 通用新对话提示词：`docs/NEW_SESSION_RESUME_PROMPT.md`
- 工程资产登记：`docs/ENGINEERING_ASSET_REGISTRY.md`

恢复规则：先读 GOVERNANCE_MASTER，再读工作线登记、路线图、本登记册和专题账本；之后刷新 GitHub 当前 HEAD、PR、tested SHA、Run、全部 Jobs 和关键 Blob。历史对话和历史 SHA 只能提供定位线索，不能证明当前状态。

每条工作线必须有稳定 WS-ID、优先级、状态、目标、阶段、基线、完成证据、未完成事项、依赖、阻塞、下一项唯一任务、验收标准和禁止事项。每次批次、工作线切换、会话结束或上下文超长预警均须写入 handoff；未完成事项不能因切换会话而消失。

新对话必须使用 NEW_SESSION_RESUME_PROMPT.md，并进行实时证据核验。提示词本身不是验证；需执行一次不依赖旧聊天上下文的接续演练，验证是否能正确恢复 P0/P1 工作线、暂停事项、证据边界和授权限制。

本制度建立不改变既定优先级：#4029 现场问题仍为第一优先，第三方审计复核随后；不授权 runtime 修改、合并、安装 APK、部署/重启 Armbian 或启动真机测试。
