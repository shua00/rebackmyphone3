# Gemini LAN P2P 第三方审计问题覆盖盘点（第一阶段）

- 日期：2026-12-17
- 仓库：`shua00/rebackmyphone3`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 固定源码审计基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 范围：Gemini 01A（重新补审版）、01B、01C、02、03、04A、04B、05 的已归档报告；与当前统一矩阵逐条反向核对。
- 阶段性质：覆盖盘点与编号映射，不是全部问题的技术复核或测试执行；不代表任何修复授权。

## 1. 阶段结论

**第一阶段覆盖盘点完成，但 Gemini 全部问题的技术初核尚未完成。**

逐份报告清点得到 52 条报告级发现/待验证主张。当前统一矩阵有 U-01 至 U-27 共 27 个根因/问题条目。交叉映射结果：

| 覆盖类别 | 条数 | 说明 |
|---|---:|---|
| 已映射到现有 U 编号 | 31 | 包含部分映射；其中若干只覆盖了发现的一部分边界 |
| 已判不成立、降级或按需求边界关闭 | 9 | 需保留原始第三方判断及我方依据，不能删除报告记录 |
| 尚无独立 U 编号或映射不完整 | 12 | 进入第二阶段逐项源码/调用链核验前的待补覆盖项 |
| **合计** | **52** | 按报告编号/待验证条目计数，不等于 52 个独立漏洞 |

以上 52 条按报告清单计数：01A 6、01B 5、01C 6、02 4、03 8、04A 9（7 项编号发现 + 2 项待验证风险）、04B 8、05 6（5 项具体发现 + 1 项跨模块待验证项）。

**不能把 27 个 U 编号理解为 Gemini 只提出 27 项问题。** 现有矩阵确实存在未单独登记、仅在文字中提及、或只覆盖了部分语义的条目。尤其是测试治理类发现、01A 的条件性加固项、Python peer lease 状态，以及 04A 的跨进程边界，需要补齐。

## 2. 逐批次来源到矩阵的交叉表

状态定义：
- **已映射**：当前 U 编号能够指向该发现；不代表所有触发条件均已执行验证。
- **部分映射**：U 编号只覆盖了该发现的部分字段/边界。
- **不成立/降级**：我方已有固定基线核验记录，原报告的风险结论被否定或降级。
- **待补编号**：报告主张仍需进入独立核验，当前矩阵没有足够明确的 U 条目。
- **待验证边界**：报告明确要求跨模块、运行时或执行测试，不能当作确认缺陷。

### 01A — 6 项

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| AUDIT-01A-001 | Java/Python 正斜杠 canonical JSON 不一致 | U-01 | 已映射；源码差异已交叉确认，尚未执行双端 byte-level/HMAC 测试 |
| AUDIT-01A-002 | ReplayGuard 256 槽位耗尽 | U-27 | 已映射；Transport→ReplayGuard→Host 调用顺序已确认，尚无 256 条目真实 socket 耗尽/恢复测试 |
| AUDIT-01A-003 | 重复 JSON key last-wins、未知字段透传 | 无独立 U 编号 | 待补编号；未知字段进入 canonical/HMAC 已确认，重复键跨端解析差异未执行验证，不是已证实 HMAC bypass |
| AUDIT-01A-004 | Authenticator 阻塞读取、Socket timeout 与单 PSK overload | 无独立 U 编号 | 待补编号；已检查的 TCP client/server 在认证前设置 15s timeout；全仓调用点、线程池与密钥 provider 仍需盘点 |
| AUDIT-01A-005 | 远端 EC 曲线参数显式检查、SAS 模偏差 | 无独立 U 编号 | 待补编号；防御性加固建议；需 API/JCA Provider 负向测试，不能升级为已证实攻击 |
| AUDIT-01A-006 | ReplayGuard nowMs 回拨 | U-27 的边界说明 | 当前生产调用链使用 monotonic elapsed time，wall-clock 回拨风险关闭；保留未来调用方契约 |

### 01B — 5 项

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| AUDIT-01B-001 | slash escaping 导致跨语言 HMAC 不一致 | U-01 | 已映射；与 01C-F02、01A-001 同根因 |
| AUDIT-01B-002 | C1 控制字符及 U+2028/U+2029 序列化差异 | 误报/降级记录 | U+2028/U+2029 差异在 Android 30/34 核验不成立；C1 校验范围也未证明两端不对称 |
| AUDIT-01B-003 | 过期 lease 后 peer status 仍保持 active | 无独立 U 编号 | 待补编号；必须核查 chat.py/rescue2/server2 是否直接信任 snapshot status，而不复核 lease_expires_at |
| AUDIT-01B-004 | 仅源码字符串断言、缺少真实跨语言执行测试 | 与 01C-F05 文字交叉关联，但无独立 U 编号 | 待补编号；是测试治理根因，当前矩阵提到去重规则但没有对应 U 行 |
| AUDIT-01B-005 | 高频路径重复执行 PRAGMA table_info 的性能建议 | 无独立 U 编号 | 待补编号；低优先级性能建议，需先测量真实频率/成本，不应直接改造 |

### 01C — 6 项

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| 01C-F01 | Android JSON 顶层尾随数据/解析边界差异 | U-13 | 已映射；确认解析语义差异，未证明签名字段可被篡改或 HMAC 绕过 |
| 01C-F02 | slash canonical JSON 不一致 | U-01 | 已映射；与 01A-001、01B-001 合并 |
| 01C-F03 | U+2028/U+2029 转义差异 | 误报/降级记录 | Android 30/34 行为核验不支持报告结论 |
| 01C-F04 | JSON 嵌套结构/深度限制不足 | U-14 | 已映射；仍需确定 1200-byte envelope 内的触发深度、StackOverflowError 与 listener 恢复影响 |
| 01C-F05 | 缺少真实 Android/Python 双向执行测试 | 与 01B-004 文字交叉关联，但无独立 U 编号 | 待补编号；与 01B-004 同属跨语言测试治理根因 |
| 01C-F06 | peer_id/message_id/service_id/display_name 控制字符校验不对称 | U-18 | **部分映射**；U-18 目前只记录 message_id，未完整登记其余字段及下游影响 |

### 02 — 4 项

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| AUD02-01 | RouteBinding 只比较 listenerGeneration，不比较完整 PathVersion | U-19 | 已映射；局部 API 契约缺口成立，当前 TrackingService 发送边界另有完整 binding/pathVersion 校验 |
| AUD02-02 | PathLifecycle/Gate 原子协调依赖调用方纪律 | 误报/关闭 | 固定基线唯一发布调用位于 withPathWrites mutation 内，owner revoke 与 plan publish 同一写锁回调 |
| AUD02-03 | snapshotFingerprint 分隔符拼接存在歧义 | U-20 | 已映射；形式问题成立，真实 Network/interfaceName 碰撞前提未证明 |
| AUD02-04 | 查询方法与上限异常回滚测试缺口 | U-21 | 已映射；测试缺口，不等同运行时缺陷 |

### 03 — 8 项

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| AUD-03-001 | 并发分片接收 ASSEMBLY_BUSY 导致 final ACK 永久丢失 | 误报/降级 | 永久丢失未证实；completion probe 可命中已提交 Inbox 并重发 final ACK；并发测试缺口仍保留 |
| AUD-03-002 | 用户取消消息被迟到 ACK 复活 | 误报/需求语义关闭 | 当前注释定义为停止未来发送、保留 ACK history；迟到认证 ACK 可证明此前已发消息送达 |
| AUD-03-003 | 恢复事件只重置 attempt_count>=8 | 误报/策略关闭 | attempt_count=7 仍有一次预算，不属于已耗尽目标 |
| AUD-03-004 | fragment window 边界重传范围过大 | U-10 | 已映射；窗口 ACK/在途片段边界问题成立 |
| AUD-03-005 | Android 全局 32 fragment-session 槽位无 sender 隔离 | U-12 | 已映射；认证 Peer 可造成资源占用，需配额/并发测试 |
| AUD-03-006 | legacy setTargets 的 discovery deadline 字段不一致 | U-22 | 已映射；字段不变量问题，当前调度只消费 discovery_pending |
| AUD-03-007 | attempt 预扣与零 datagram 发送的退款边界 | U-11 | 已映射；TrackingService 调用链补证后确认存在零发包仍消耗 attempt 的路径 |
| AUD-03-008 | ReceiveGate 并发、窗口边界与取消 ACK 测试不足 | 无独立 U 编号 | 待补编号；与 03-001/002/004/005 有关联，但应逐个绑定测试，不应笼统称整个接收链无真实测试 |

### 04A — 9 项（7 项编号发现 + 2 项待验证风险）

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| AUDIT-04A-01 | Python fragment session TTL 过期后 completion probe 无法恢复 final ACK | U-03 | 真实 server2 recovery worker/receiver loopback 确认；Android API30/34 durable Inbox 正向对照；Python-only 条件性确认，Medium（正文已持久化，发送端确认状态无法自愈） |
| AUDIT-04A-02 | persist_outgoing_message 独立调用缺少 lan_peers 初始化前置表 | U-23 | 已映射；独立 API 初始化前置条件成立，生产服务启动先 ensure schema，未证实当前生产服务故障 |
| AUDIT-04A-03 | bool 存储 API 折叠业务拒绝与持久化异常 | U-16 | 已映射；错误契约/可观测性缺口，当前多为 fail-closed |
| AUDIT-04A-04 | broadcast challenge nonce 可在 TTL 内重复消费 | U-15 | 已映射；条件性身份/endpoint 稳定性风险 |
| AUDIT-04A-05 | completed fragment session 保留数据与全局槽位 | U-04 | 真实 SQLite 复现：单 peer 跨 scope 占满 32 个全局槽位，64 fragments 保留，另一 peer 新 session 被拒绝；TTL 后回收。2MiB base64 cache-char cap 源码确认，未单独压满 |
| AUDIT-04A-06 | BoundedPacketDispatcher submit/close 竞态 | U-05 | 三 lane 确定性 barrier 复现；三服务 source/lifecycle 核对确认只在 shutdown/atexit close；生产影响 shutdown-only，Low |
| AUDIT-04A-07 | 测试质量/源码字符串断言/自相矛盾测试期望 | 无独立 U 编号 | 待补编号；报告汇总表又把 active lease 问题写入此编号，需回看原文并拆分主题，不能混为一项 |
| PENDING-04A-01 | load_pending 未校验 active lease 的上层调用影响 | 无独立 U 编号 | 待验证边界；现有服务只在 challenge 成功后将 peer 放入 recovery work set，尚未证实未验证 HELLO 可触发正文发送 |
| PENDING-04A-02 | _ACK_ENDPOINT_LOCK 仅进程内锁，跨进程共享 SQLite 的读写竞态 | 无独立 U 编号 | 待验证边界；当前 sender_scope/receiver_scope/UDP port 隔离未证明 TOCTOU 可利用 |

### 04B — 8 项

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| 04B-01 | 未知定向目标可能触发 wildcard discovery 广播并发送正文 | U-02 | 已映射并经真实 SQLite/UDP loopback 收窄：server2 directed unknown-IP 会扩大为 LAN broadcast；rescue2 保持 selected-IP first-discovery，Outbox admission 正常；challenge-before-body 为策略边界 |
| 04B-02 | server2 群发只筛选 Android peer | 误报/需求边界关闭 | 当前源码明确 Android-only 群发范围；不能把产品范围当作实现漏洞 |
| 04B-03 | server2 recovery worker/HTTP/executor shutdown 缺口 | U-07 | 已映射；生命周期关闭路径不完整 |
| 04B-04 | rescue2 发送后未唤醒 recovery worker | U-06 | 已映射；与 04B-05 同一模式，不代表同一个文件/调用点 |
| 04B-05 | chat.py 独立模式 retry wake 缺失及显示名问题 | U-06 | **部分映射**；retry wake 已映射，retry display name 固定 Web_Guest 未单独登记 |
| 04B-06 | chat.ack 覆写 peer_type/service_id | U-08 | 已映射；peer 身份元数据覆写成立；共享 DB 跨进程锁风险需另行验证 |
| 04B-07 | rescue2 上传日志 Content-Length/解压大小限制不足 | U-09 | 已映射；读 body 前未限长及解压后无上限成立 |
| 04B-08 | 测试文本断言偏多、异构服务集成场景缺失 | 无独立 U 编号 | 待补编号；已有 real-socket E2E，缺口应限定到独立进程/异构服务/失败与关闭场景 |

### 05 — 6 项（5 项具体发现 + 1 项跨模块待验证）

| Gemini 编号 | 主题 | 当前映射 | 当前状态/边界 |
|---|---|---|---|
| AUD-05-001 | DHCP netmask=0 时 /24 广播兜底 | 误报/基线定位不匹配 | 报告所述方法在固定基线中不存在，不能按报告行号认定缺陷 |
| AUD-05-002 | Java 本地接口候选未过滤 Point-to-Point | U-17 | 已映射；代码缺口成立，候选是否实际进入绑定/造成错误流量待运行时验证 |
| AUD-05-003 | Listener READY accessor 未直接检查 ResourceOwner 活性 | U-24 | 已映射；局部不变量缺口，主服务门禁另有 owns/lease/pathVersion 检查 |
| AUD-05-004 | onAvailable 乐观标记 Wi-Fi membership 可能多一次 reconcile | U-25 | 已映射；条件性性能风险，不影响最终状态正确性 |
| AUD-05-005 | secondary retry backoff 少 300s 档 | 误报/需求证据不足 | 测试已固化 secondary 独立预算；无需求证明必须与 primary 曲线一致 |
| AUD-05-006 | LanChatStore/Python/OEM/硬件等跨模块边界 | U-26 | 已映射为待验证边界，不是已确认缺陷 |

## 3. 当前矩阵遗漏与映射不足清单

以下不是直接判定为新漏洞，而是覆盖盘点发现的“报告主张尚无合适 U 条目”或“U 条目覆盖不完整”：

1. **01A 条件性安全/健壮性项**：重复 JSON key、Authenticator 全仓调用点/线程池/PSK overload、ECDH 非 P-256 Provider 负向测试（AUDIT-01A-003/004/005）。
2. **Python Peer lease 状态**：record_peer 保留过期 active 状态后，上层是否误信 snapshot（01B-003）。
3. **跨语言测试治理**：01B-004 与 01C-F05 是同根因，矩阵文字已声明合并，却没有可追踪的 U 编号。
4. **性能建议**：01B-005 高频 PRAGMA schema 检查需先量化，不应与安全缺陷混列。
5. **Android 字段校验覆盖不足**：U-18 只记录 message_id，未完整覆盖 01C-F06 的 peer_id/service_id/display_name 校验和消费者影响。
6. **Android 接收并发测试**：03-008 所列 ReceiveGate 并发、取消后迟到 ACK、窗口边界测试需逐项追踪；不能因 03-001/002 被降级就删除测试要求。
7. **04A 测试治理与跨进程边界**：AUDIT-04A-07、PENDING-04A-01、PENDING-04A-02 需要拆开；04A-07 汇总表将 active lease 描述混入测试质量编号，报告自身存在分类/摘要不一致。
8. **异构服务集成测试**：04B-08 尚无 U 编号；应精确记录现有 real-socket 测试与仍缺的多进程/异构组合，不可夸大为“没有真实 socket 测试”。
9. **chat.py retry 显示名**：04B-05 的 Web_Guest 固定显示名未被 U-06 的 retry wake 根因完整覆盖。

## 4. 重复项与合并口径校正

- 01A-001、01B-001、01C-F02 合并 U-01；01A-SUP-01 的非 BMP key 排序是同一 canonical byte contract 的另一触发条件。
- 01A-002 与 01A-SUP-03 合并 U-27；必须保留“合法 TCP pairing control frame + UUID/peer ID/target 条件”，不能写成任意未认证 UDP 包即可耗尽。
- 01B-002 与 01C-F03 的 U+2028/U+2029 子结论均不成立；C1 范围另需避免把报告内部互相矛盾的文字当作独立问题。
- 01B-004 与 01C-F05 是同一跨语言执行测试治理根因；应建立一个正式 U 编号，再把两个报告来源同时挂入。
- 04B-04/05 的 retry wake 是同一缺陷模式，但 chat.py/rescue2 是两个实际实现点；固定显示名属于另一独立展示问题。
- 04A-01 与 04A-05 分别是 TTL 后 completion 无法恢复与 tombstone 占用容量，根因相关但影响不同，保留 U-03/U-04。
- 03-005 Android fragment session 配额与 04A-05 Python fragment session 配额是不同平台实现，不能合并为一个代码缺陷。
- 04A-07 与 PENDING-04A-01 的 lease 描述可能重复或错置；在回读原始报告及源码前不合并、不重复计为独立根因。

## 5. Gemini 报告的技术评价（阶段性，不是最终评分）

### 值得肯定

1. **跨语言协议审查有实际价值**：01B/01C 对 Java org.json 与 Python json 的 canonical 字节差异给出了明确输入、调用链和可复现方向；slash escaping 最终与我方独立核验交叉一致。
2. **能从局部实现提出系统性风险**：ReplayGuard 全局配额、分片 session TTL/容量、异构服务 retry wake、dispatcher shutdown 等问题，推动了跨模块调用链检查。
3. **材料分批审查覆盖面较广**：从协议、Python core、Android store、path lifecycle、TrackingService 到 server2/rescue2/chat.py，形成了有价值的外部视角。
4. **明确提出缺失材料和测试建议**：若报告注明材料缺口，便有助于界定结论置信度；部分发现促成了真实调用链补证。

### 需要纠正或提高的地方

1. **局部代码事实不能直接升级为端到端漏洞**：例如 RouteBinding 只比较 listenerGeneration，但 TrackingService 发送边界还有 registry/pathVersion 二次校验；必须沿生产调用链核实。
2. **跨平台行为不能仅凭 API 名称推断**：U+2028/U+2029、EC 公钥 Provider、Android API/OEM 差异应通过目标运行时或可复现执行验证。
3. **状态机必须按注释、产品语义和调用顺序整体判断**：取消后迟到 ACK、重试预算恢复、Android-only 群发等被报告定性过重；需先明确状态机契约。
4. **测试质量批评应精确描述**：存在源码字符串断言不等于整个测试套件没有执行测试；项目已有 Python/Java 单测和部分 real-socket E2E。应逐个测试确认实际执行了什么。
5. **报告内部编号、摘要和正文需要一致**：04A-07 的标题与汇总表语义不一致；05 报告摘要称六项，正文是五项具体问题加一项待验证边界；01C 报告缺少第一节；这些应作为交付质量问题单独记录。
6. **风险等级需要以可达性和影响为基础**：需要明确攻击者权限、网络可达性、认证前提、受影响平台、失败模式与恢复条件，避免将“理论 API 缺口”标为 High。
7. **需要区分缺陷、测试缺口、性能建议、需求选择和待验证假设**：这些不能混在一个“漏洞数量”中。

### 阶段性总体评价

Gemini 的价值主要在于**扩大审查视角、提出可证伪假设、发现跨语言/跨模块边界**；它不应被当作最终安全裁决者。其报告适合作为外部发现输入，而非直接作为缺陷清单或修复指令。对本项目而言，最可靠的工作方式是把每条主张落到固定源码基线、真实调用链、状态机不变量和可执行测试上，再决定是否成立。

## 6. 经验总结：后续第三方审计应采用的证据标准

1. **固定审计基线**：每一批材料都标注 commit SHA、文件 blob SHA、行号范围、文件总行数；审计期间不漂移基线。
2. **先做完整性，再做技术判断**：分片文件须验证连续行号、首尾、拼接长度与 SHA；明确节选材料，不能将节选误称完整文件。
3. **每个发现必须给出完整触发链**：输入来源 → 解码/认证 → 状态更新 → 持久化 → 调度/发送 → 失败与恢复；列出前置权限和网络条件。
4. **跨语言协议必须做真实双向字节测试**：Java encode → Python decode、Python encode → Android decode；比较 canonical bytes 与 HMAC，不以两端各自 round-trip 或源码字符串断言代替。
5. **并发问题必须使用确定性屏障测试**：明确线程交错点、锁/队列/状态快照；不以单线程模拟推断并发安全或竞态必然发生。
6. **测试覆盖按行为分层**：纯单元、调用链集成、真实 socket、多进程异构服务、Android API/OEM 真机分别标记；“有测试”不等于“测试了目标风险”。
7. **风险评级显式写出可利用前提**：认证状态、局域网可达性、密钥持有条件、资源成本、影响范围、持续时间、恢复机制。
8. **维护双向追踪矩阵**：每个第三方编号必须映射到 U 编号或明确的误报/建议/待验证状态；每个 U 编号必须反向列出全部报告来源，避免漏项和重复计数。
9. **禁止从代码味道直接跳到漏洞结论**：API 局部缺口、未使用的兼容构造器、理论碰撞、微小统计偏差，先确认生产可达性和实际消费者。
10. **最终报告分开给出技术结论与审计质量评价**：对发现准确性、证据完整性、误报率、遗漏率、严重等级校准、测试建议质量分别评价；对报告交付缺失、行号偏差、摘要计数不一致也要评价。

## 7. 第二阶段进入条件与工作顺序

第二阶段不是立即修复，而是对 12 条未单独映射项及部分映射项做定点核验，建议顺序：

1. **先补矩阵编号与来源链接**：给跨语言测试治理、过期 peer lease、字段校验、测试缺口、异构服务集成缺口建立独立条目；把 01A-003/004/005 作为条件性核验项登记。
2. **先核实可能影响线上行为的跨模块问题**：01B-003 peer lease 消费者；04A 两项 pending；04B-05 固定显示名；04B-08 异构服务真实集成测试。
3. **再核实协议与密码学健壮性**：01A-003 duplicate JSON key；01A-004 全仓 Authenticator 调用点；01A-005 目标 API/JCA Provider 负向测试设计。
4. **最后处理测试治理与性能建议**：01B-004/01C-F05、03-008、04A-07、04B-08；01B-005 先测量再决定是否优化。
5. 每项状态必须明确标为：源码确认、调用链确认、已有测试覆盖、测试已执行、条件性、未证实、误报/需求边界。没有执行的测试不得写成通过。

## 8. 本阶段未做事项

- 未修改任何 Android/Python 业务源码或测试源码。
- 未实施修复、未创建修复分支、未合并 PR。
- 未运行新测试、未运行 CI、未构建/安装 APK。
- 未部署服务、未进行 Armbian 或真机验收。
- 本文只建立来源覆盖与下一阶段核验清单，不替代最终技术审计报告。


## 8. 第二阶段补充编号与定点源码核验（2026-12-17）

- 详细报告：`docs/audit-reviews/GEMINI_AUDIT_SECOND_STAGE_VERIFICATION_20261217.md`。
- 新增统一编号 U-28 至 U-38，共 11 个追踪条目；不是 11 个已确认漏洞。
- 第一阶段 12 个未编号/部分映射缺口均已分配后续处置：运行时路径风险、测试治理、性能建议、条件性安全/健壮性项分开管理。
- 主要新增源码结论：U-28 recovery loader 缺少 active+lease SQL predicate；U-35 fragment ACK 热路径重复 schema ensure/PRAGMA；U-37 chat.py retry 固定 Web_Guest 显示名。
- 主要待执行证据：过期 lease 真实恢复发包；重复 JSON key 双端解析；可选字段 Python/消费者对照；Authenticator 全仓调用点；Android JCA Provider 负向测试；PRAGMA benchmark；跨进程 ACK 交错；三服务独立进程集成。
- 主要测试治理：U-30 跨语言 codec、U-32 ReceiveGate 并发、U-38 异构多进程测试。不能将其计入运行时漏洞数。
- 当前结论：第二阶段源码/静态调用链核验完成，但执行级验证仍未完成。Gemini 全部问题的技术初核仍未闭环。
- 仅文档更新；没有源码修改、修复、新测试/CI、APK、部署或真机验收。


## 14. 第三阶段至第四十五阶段执行证据更新（2026-12-18）

本节补充第二阶段 U-28..U-38 的后续执行证据与 U-38 测试覆盖盘点；不代表所有条目均为漏洞或已修复。

| U 编号 | 新增执行证据 | 当前结论/剩余边界 |
|---|---|---|
| U-28 | 第七阶段真实 chat.py/rescue2.py/server2.py recovery worker + SQLite/UDP loopback，Run #50089711341，6 tests / 0 fail | 通用恢复路径 endpoint provenance/pinning 风险得到真实 worker 级确认；测试 seam 只注入 scan/snapshot 竞态，仍不是三个 OS processes |
| U-29 | Android API30/34 + Python 双向 signed duplicate-key fixtures，Run #50199807120 | 两端均 last-key-wins，escaped-equivalent keys 一致；改动最后生效 body/auth 会 HMAC fail；无 parser mismatch / HMAC bypass，Low hardening |
| U-30 | 六类 LAN packet 双向 Android/Python encode/decode、canonical bytes equality 与 schema/HMAC negative matrix，API21/25/30/34 + Python | 主要 codec execution test gap 已补；U-01 slash/non-BMP canonicalization 差异仍独立保留，API35/OEM real runtime 仍待补 |
| U-31 | Android/Python 可选字段 controls/长度矩阵与 Logcat/diagnostic consumer 影响检查 | Low schema/log hygiene；不等同认证绕过，message_id 的下游日志处理边界需在最终修复归并时评估 |
| U-32 | 双线程 ReceiveGate 竞争、Path A stale commit、Path B completion probe ACK recovery、取消后迟到 ACK；Run #50218636507，55 tests / 0 fail | 具体并发/取消场景已补测；真实双 socket、同时不同 fragment SQLite writes 与 04A-07 全仓测试质量治理仍未覆盖 |
| U-33 | Authenticator 全部识别生产调用链、15s socket timeout、2 worker + SynchronousQueue、per-peer secret provider；1s partial preamble timeout；Run #50219434771，31 tests / 0 fail | 当前生产路径没有未设 timeout 的阻塞握手或 group-PSK overload 误用；legacy String overload 是未来 API misuse 风险 |
| U-34 | OpenJDK17 host JCA 拒绝 P-384、RSA SPKI、malformed X.509；Run #50219857908，4 tests / 0 fail | 当前 host provider 未复现非 P-256 接受；Android ART/OEM Provider 未直接覆盖，ECParameterSpec 显式比较仍属 defense-in-depth |
| U-35 | File-backed SQLite 128 fragment ACK × 3 轮 benchmark；Run #50220404971 | baseline 0.653507ms/ACK，schema-ready reference 0.488417ms/ACK；每 ACK 额外 connection + PRAGMA，Low 性能治理；时间为 audit helper 保守上界 |
| U-36 | spawn 子进程真实复现 same-scope/shared-DB sendto→endpoint commit 窗口；另验证 server2/rescue2 scope 隔离；Run #50220917292 | module RLock 不跨进程；当前 server2/rescue2 虽共用 chat_dedup.sqlite3，但 scope 不同，未发现默认拓扑跨服务影响；Low conditional |
| U-37 | 实际执行 chat.py 初始 send、短消息 retry、长消息 fragment retry；Run #50221356652 | 初始 Guest_xxx，retry 固定 Web_Guest；仅独立模式 UI label 不一致，Low |
| U-38 | Linux + Windows 重跑现有 socket/process tests，Run #50221945230，20 tests / 0 fail | 项目已有三 server2 OS processes real UDP/TCP、Windows server2 lifecycle、三服务同进程 recovery worker UDP、TCP transfer；真正缺口是 server2/rescue2/chat.py 同时独立 OS processes 的异构 E2E |

### U-38 测试覆盖分层校正

- **真实多进程 + real UDP/TCP**：`test_lan_p2p_real_socket_e2e.py` 启动 3 个独立 server2.py 进程；覆盖 discovery、双向 groupcast、长消息/duplicate、offline peer recovery、TCP offer/chunk resume/completion。
- **真实 Windows process + UDP**：`test_server2_windows_lifecycle.py` 覆盖 server2 启动、peer handshake、CTRL_BREAK shutdown 和 UDP port release。
- **三服务 worker + real UDP/SQLite，但同进程**：`test_u28_recovery_worker_integration.py` 实际调用 chat.py/rescue2.py/server2.py 的 recovery worker；不能写成三种服务的独立 OS processes。
- **真实 TCP transfer sockets**：`test_lan_p2p_transfer_network.py`；不等于聊天服务的三进程互通。
- **socketpair / golden bytes**：`test_lan_p2p_transfer_cross_language.py`；不等于网络接口或独立服务进程。
- **纯 simulator**：`test_lan_p2p_three_node_simulator.py` 与 `test_rescue2_diagnostic_simulator.py` 不计入 real-socket E2E。
- 因此，任何第三方总结都不得称项目“没有 real-socket tests”或“没有多进程 tests”；应精确表述为“缺少三种异构服务同时作为独立 OS processes 的完整互通测试”。

### 第一轮审计收束

- U-01..U-38 已有统一编号、来源追踪和阶段性状态；U 编号数量不等于漏洞数量。
- 当前仍有 High 根因与需要独立修复设计的 Medium 项；也有误报、Low hardening、性能/UI 建议、条件性风险和测试治理缺口。
- U-14/U-17/U-20/U-26 的 Android ART/OEM/多路径真机边界仍未完成；U-38 的三服务异构独立进程 E2E 尚未建立。
- 下一步应先完成 Gemini 综合技术评价与根因归并，再建立 Stage-0 三服务异构进程 harness；在这两项完成前，不开始零散 runtime patch。
- 所有本节新测试、workflow、marker 和报告均位于隔离 audit branch；没有生产 runtime、数据库 schema、生产 workflow、APK、部署或真机改动。


## 15. 最终综合评价完成与下一阶段门槛（2026-12-18）

- 最终综合技术评价：`docs/audit-reviews/GEMINI_FINAL_COMPREHENSIVE_TECHNICAL_ASSESSMENT_20261218.md`。
- U-01..U-38 已全部有统一编号、报告来源、阶段性状态和证据边界；38 项不等于 38 个漏洞。
- 严重度校准：U-01/U-02 为 High；U-03 为条件性 Medium；U-27 为 Medium。矩阵旧摘要中把 U-03 计为 High 的错误已修正。
- Gemini 的真实发现、误报/过度定性、条件性风险、测试治理缺口和交付质量问题已分别归档；最终评价不是按报告条数计分。
- 生产隔离最终核验：生产 branch HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`；生产 build.yml SHA `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63` 保留 `do not start this workflow`；audit branch 没有 Build APK workflow run。
- **下一阶段唯一优先工作**：Stage-0 三服务异构独立进程 E2E harness（server2.py + rescue2.py + chat.py），覆盖 standalone/proxy startup order、shared/isolated DB、sender/receiver scope、真实 UDP challenge/ACK、短/长消息、fragment retry/recovery、独立 shutdown/port release，Linux + Windows CI 优先。
- Stage-0 harness 完成并通过前，不进入生产 runtime 集中修复；后续修复需按统一根因批次设计，不按 Gemini 原始报告逐条打补丁。
