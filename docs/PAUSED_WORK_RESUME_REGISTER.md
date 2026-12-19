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

- 状态：`PAUSED`（交付证据未闭环）。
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
