# Gemini 第三方审计最终综合技术评价（U-01..U-38，2026-12-18）

## 1. 执行摘要

本轮将 Gemini 01A、01B、01C、02、03、04A、04B、05 的报告主张统一到 U-01..U-38，并完成了针对性源码核验、真实模块/SQLite/UDP/TCP 测试、跨语言执行、并发实验、性能基准和既有 socket 测试盘点。

**U-01..U-38 是 38 个追踪条目，不是 38 个漏洞。** 当前结果混合了：
- 生产行为已确认的问题；
- 需要明确条件才能触发的可靠性/安全边界；
- 已被生产调用链或运行时测试降级的局部 API 问题；
- 误报/需求边界；
- 低严重度 schema、日志、UI、性能和 API hardening 建议；
- 测试治理缺口；
- 尚待 Android ART/OEM/真机验证的条件性项目。

按统一矩阵的当前严重度：
- **High：U-01、U-02。**
- **Medium：U-03 及若干明确的服务可用性、资源治理、fragment/ACK、身份元数据和恢复路径问题。**
- **Low / Pending：其余大量 API contract、schema、性能、展示、条件性和测试治理条目。**
- U-03 是 Python fragment session TTL 后 final-ACK 自愈的条件性可靠性问题，**应为 Medium，不应计入 High**。此前矩阵摘要中的“3 项 High（U-01/U-02/U-03）”已在本次修正。

目前没有实施任何生产 runtime 修复。U-01/U-02 和多个 Medium 项仍需进入集中修复设计，但在此之前，异构三服务多进程 E2E 覆盖仍是关键验证缺口。

## 2. 技术结论：哪些发现最有价值

### 2.1 已确认、具有实际生产意义的核心问题

| U | 主要影响 | 评价 |
|---|---|---|
| U-01 | Android/Python canonical JSON 字节规则对 slash escaping、非 BMP 扩展键排序存在差异；跨语言 packet 会在 HMAC/canonicalization 阶段被拒 | **High，协议互通正确性**。双向 byte-level/HMAC 测试确认；不是密钥泄露，但会破坏特定字段组合下的跨端互通 |
| U-02 | server2 对没有固定 peer ID 的定向未知 IP，可能把正文发送扩大为所有接口 LAN broadcast；rescue2 保持 selected-IP first-discovery | **High，发送范围/隐私边界**。真实 SQLite/UDP loopback 已确认 server2 短消息与长分片的扩大行为；challenge-before-body 是产品策略边界，需在修复设计中明确 |
| U-03 | Python sender 全 fragment ACK 后只发送尾片 completion probe；receiver fragment session 过 30 分钟 TTL 后无法恢复 final ACK | **Medium，条件性可靠性问题**。真实 recovery worker/receiver loopback 确认；正文已持久化，主要是 sender delivery confirmation 无法自愈，不应描述为正文必然丢失 |
| U-04 | Python completed fragment session 保留完整数据占全局 32 session/2MiB 配额 | **Medium，资源耗尽**。SQLite 容量测试证明一个认证 peer 可跨 scope 填满全局 session 槽，阻止另一 peer 新会话 |
| U-06/U-07 | chat.py/rescue2 新 Outbox 未唤醒 idle recovery worker；server2 worker shutdown/signal 清理不完整 | **Medium，重试/服务生命周期可靠性**。实际 worker/event 与信号路径已验证；server2 HTTP/executor 清理仍有源码层边界 |
| U-08 | server2 接受有效非 Android peer 的 chat.ack 后硬编码 peer_type/service_id 为 Android | **Medium，身份元数据完整性**。真实 handler + SQLite 验证发生覆盖；需避免 ACK 消息类型覆盖已认证 peer identity metadata |
| U-09 | rescue2 上传在 token 验证前读取完整 body，gzip/ZIP 解压没有上限 | **Medium，远程资源耗尽**。真实 handler、gzip/ZIP expansion 测试确认；不需要认证即可触发 body read，授权压缩包仍可能扩张 |
| U-10/U-11 | fragment window 冗余重发；fragment ACK 全到达但零 datagram 发送时 attempt reservation 未退款 | **Medium，传输效率与重试预算正确性**。Android policy、真实 SQLite Store/dispatch gate 与调用链验证通过 |
| U-12 | Android 全局 32 fragment session 无 per-sender quota | **Medium，认证 peer 资源耗尽**。真实 LanChatStore SQLite 槽位耗尽/TTL 恢复测试确认 |
| U-27 | Pairing ReplayGuard 的全局 256 槽位可被未知 session CANCEL 消耗，阻断新合法 REQUEST 约 120 秒 | **Medium，配对服务可用性**。真实 Host/Transport TCP loopback 直接复现；前提是可访问 pairing TCP listener 并知道本机 peer ID/端口，不是认证绕过 |
| U-28 | 通用 Outbox recovery loader 在 scan 后使用当前 Peer endpoint，缺少与历史成功 endpoint 相同的 pinning 策略 | **Medium，恢复路径 endpoint provenance**。三服务真实 recovery worker + SQLite/UDP loopback 复现；保留 suspect 历史 endpoint retry 的既有设计，阻止未经验证的新 endpoint 替代它 |

这些问题具有相对清晰的输入、状态机、持久化和发送调用链，值得进入统一根因设计。尤其 U-01/U-02 不应与 Low hardening 或测试治理项混为一谈。

### 2.2 条件性、Low 或尚未证实的条目

- **U-05**：dispatcher submit/close race 可在 class-level barrier 测试复现，但生产 close 目前集中于 shutdown/atexit；实际影响限定于关闭阶段，Low。
- **U-13**：Android JSONObject 接受单引号与尾随垃圾、Python parser 严格拒绝；HMAC 仍绑定解析后的语义对象，未发现认证绕过。属于 parser strictness 差异。
- **U-14**：1200-byte signed payload 的 530 层数组/175 层对象在 Robolectric API30/34 未触发 StackOverflow；真实 ART/OEM listener stack 尚未测试，保留 Pending/Low。
- **U-15**：broadcast challenge nonce 在 TTL 内可由同一 peer 再次消费并更新 peer-wide endpoint；机制确认，但是否违反安全语义取决于共享密钥信任模型和 AP roaming/multi-path 需求，不能直接定为漏洞。
- **U-16**：多个 Python bool storage API 将业务拒绝与 SQLite 异常折叠为 False；错误可观测性契约缺口，当前多数 fail-closed，Medium/Low。
- **U-17**：Android interface enumerator 未过滤 Point-to-Point；Python 有明确过滤。代码/调用链差异成立，但目标设备是否有相关接口、是否进入 selector/造成实际错误路由仍待 OEM 真机验证。
- **U-18/U-31**：两端 message_id/metadata controls 与长度策略存在不一致或较宽松范围；当前主要是 schema/log hygiene，不是 auth bypass。需要按真实日志消费者和业务字段分级，不应笼统收紧所有字段。
- **U-19/U-24**：局部 RouteBinding/Listener READY accessor 不直接检查完整 PathVersion/ResourceOwner；TrackingService 发送边界还有 registry、Lease、PathVersion、owner 检查，未发现生产发送绕过。
- **U-20**：分隔符 fingerprint 理论上可构造歧义，但接口名长度限制和其他字段格式使当前可达输入域没有找到碰撞；Low / not substantiated。
- **U-21/U-32**：部分测试缺口已通过 direct registry、SQLite ReceiveGate 并发、stale commit 与 completion probe 测试补齐；剩余双 socket、同时不同 fragment 写事务与全仓测试质量仍未覆盖。
- **U-22/U-23**：旧 setTargets 可能保留 stale metadata；persist_outgoing_message API 本身要求 schema bootstrap，但三服务启动和 worker scan 均有 ensure 前置调用。当前未发现生产启动路径故障。
- **U-25**：NetworkCallback 乐观 membership 可能引起额外 reconcile，但有界且不推进相同 Path Set 的 PathGeneration/Lease，Low 性能项。
- **U-29**：Android/Python 对重复 JSON key 均 last-key-wins，含 escaped-equivalent key；HMAC 对折叠后的 effective object 校验，篡改最后生效值会失败。无 parser mismatch/HMAC bypass，Low parser hardening。
- **U-30**：六种 LAN packet type 的 Android/Python 双向 signed fixtures、canonical bytes equality 和 schema/HMAC negative matrix 已执行；主要测试治理缺口关闭。U-01 canonicalization 差异仍独立保留。
- **U-33**：生产 Authenticator 调用链在 readFully 前设置 15s socket timeout；listener 固定 2 workers + SynchronousQueue + reject-close；TrackingService 使用 per-peer secret provider，String group-PSK overload 无生产调用点。原始“生产握手无限阻塞/多 peer 误用同一 PSK”主张不成立；legacy API 仍可做 Low hardening。
- **U-34**：OpenJDK17 host JCA 拒绝 P-384、RSA SPKI、malformed X.509 EC key；Android ART/OEM Provider 未直接覆盖。显式 ECParameterSpec 比较仍可作为 defense-in-depth，不是已证实漏洞。
- **U-35**：fragment ACK 每次多开 SQLite connection 并执行 PRAGMA schema introspection；Linux file-backed microbenchmark baseline 0.653507ms/ACK，schema-ready reference 0.488417ms/ACK。绝对开销亚毫秒，Low 性能治理；production helper 比 audit benchmark 少一个 CREATE TABLE，实测为保守上界。
- **U-36**：module-level RLock 确实不跨进程；同 scope/shared DB 的 sendto→endpoint commit 窗口已由 spawn 子进程复现。但当前 server2/rescue2 虽共享 chat_dedup.sqlite3，sender_scope/receiver_scope 分别为 server2/rescue2；chat.py 默认独立 DB。当前 intended topology 未发现跨服务影响，Low conditional design boundary。
- **U-37**：chat.py 独立模式 initial send 使用动态 Guest_xxx，短消息和长消息 retry 均固定 Web_Guest；仅 UI label 不一致，peer identity/HMAC/message_id/delivery 不变，Low。
- **U-38**：项目已有真实 UDP/TCP 和多进程 server2 tests；真正缺少的是 server2.py、rescue2.py、chat.py 同时作为独立 OS processes 的异构 E2E，不是“没有 real-socket tests”。

## 3. Gemini 报告准确性与审计质量评价

### 3.1 值得肯定的部分

1. **跨语言协议视角有效**：U-01 的 canonical bytes 差异有实际影响；01B/01C/01A 对 slash escaping 的独立观察相互交叉。
2. **能提出跨模块状态机问题**：Outbox/recovery、fragment session、ACK、ReplayGuard、上传处理、服务生命周期等议题推动了实际调用链审查。
3. **覆盖面广**：Android Store/TrackingService/Path lifecycle、Python core、chat.py/rescue2.py/server2.py、pairing crypto/transport 都被纳入审查。
4. **提出了有价值的测试方向**：真实双向 codec、SQLite/UDP loopback、并发 barrier、上传解压限制、跨进程和 OEM Provider 等测试建议大多有明确验证价值。

### 3.2 误报、过度定性与需要校准的部分

1. **局部 API 缺口被误当作端到端绕过**：U-19/U-24 的局部 accessor 较弱，但生产发送边界存在更强 registry/lease/pathVersion/owner 门禁。
2. **平台行为推断不足**：U+2028/U+2029 差异未成立；ECDH 非 P-256 不能仅凭“无显式参数比较”就定为可利用漏洞；必须看实际 Provider 行为。
3. **状态机语义被忽略**：取消后迟到 ACK 可以证明已发送消息送达；历史 endpoint retry 是既有兼容行为；Android-only 群发是明确产品范围。若不核对注释、调用顺序和状态迁移，容易把合理设计误报。
4. **条件性风险未充分写出可达前提**：U-15 broadcast challenge、U-17 P2P interface、U-36 cross-process lock 都需要明确身份、scope、进程拓扑和真实消费者。
5. **测试治理结论过宽**：U-38 的“缺异构集成测试”方向成立，但项目已有 3 个 server2 独立进程真实 UDP/TCP E2E、Windows server2 生命周期和真实 TCP transfer；不能概括成没有 real-socket/multiprocess tests。
6. **严重度需要按实际影响重估**：U-03 是 final-ACK 自愈问题，不是正文必然丢失；应为 Medium，而非 High。U-33/U-34/U-36/U-37/U-35 等不应与核心协议/隐私风险同级。
7. **报告交付质量有可见问题**：01C 报告缺少第一节；05 摘要数量与正文条目数不一致；04A-07 标题/摘要与正文主题混合；05B1/05B2 封装正文逐字符重建尚未完成登记。这些降低了报告可直接作为签核材料的可靠性。

### 3.3 Gemini 的综合定位

Gemini 适合担任**外部假设生成与代码审查第二视角**，不适合直接充当漏洞裁决或修复规格来源。其高价值输出必须经过：
- 固定 commit/blob/行号；
- 完整生产调用链；
- 身份/权限/网络前置条件；
- 状态机与数据库语义；
- 双端/多进程/真实 socket 的可执行证据；
- 正向控制与失败对照；
- 严重度与影响范围校准。

本轮证明，Gemini 的发现中既有真实重要问题，也有需要大幅降级或关闭的主张。不能用“报告条数”衡量审计质量。

## 4. 根因归并：后续修复不应按报告编号逐条打补丁

建议将已确认问题归并为以下工作域：

### A. Protocol canonicalization / validation
涉及 U-01、U-13、U-18、U-29、U-30、U-31、U-34。
- 先定义唯一跨语言 canonical JSON contract；
- 区分解析宽松、schema 不一致、日志卫生和真正 HMAC/身份风险；
- 不将 duplicate key、controls、ECDH Provider hardening 与 U-01 byte mismatch 混为同一修复。

### B. Discovery / identity / route admission
涉及 U-02、U-08、U-15、U-17、U-19、U-20、U-23、U-24、U-25、U-36。
- 明确 unknown target、broadcast discovery、正文 admission 的策略边界；
- peer identity metadata 只能由经过验证的身份上下文更新；
- 只有在当前拓扑可达时才将 process-local lock 视为生产风险；
- 将 P2P interface 过滤和 fingerprint hardening 与已证实发送错误分开。

### C. Outbox / ACK / fragment lifecycle
涉及 U-03、U-04、U-06、U-10、U-11、U-12、U-22、U-28、U-32、U-35、U-37。
- 统一 fragment session、durable Inbox、completion probe、ACK、attempt reservation、retry wake、endpoint provenance；
- 保留已验证历史 endpoint retry 能力；
- 将高频 schema ensure 优化与 correctness fix 分开；
- display_name 是 message metadata，不是 peer identity。

### D. Service lifecycle / admission / resource governance
涉及 U-05、U-07、U-09、U-27、U-33。
- dispatcher close、worker stop、HTTP/executor shutdown；
- 上传 body/解压限额；
- pairing ReplayGuard admission；
- Authenticator timeout 和 worker pool 当前已有边界，不应重复修复。

### E. Test governance / platform evidence
涉及 U-14、U-21、U-26、U-30、U-32、U-34、U-38。
- 区分 pure unit、source contract、same-process integration、real socket、multi-process、Android ART/OEM、真机多路径；
- 测试缺口不计为 runtime vulnerability；
- 任何测试声明都应标注真实执行的层级。

## 5. 当前测试证据的真实覆盖边界

### 已经具备的强证据
- Android/Python canonicalization、schema、duplicate-key 与多 packet type 双向 codec；
- Android SQLite Store/fragment/ACK/ReceiveGate 并发；
- Python 三服务 recovery worker 的真实函数、SQLite 和 UDP loopback；
- 三个独立 server2.py 进程的真实 UDP/TCP E2E；
- Windows server2 process UDP handshake、CTRL_BREAK shutdown 与端口释放；
- 真实 TCP transfer listener/client、idle timeout、admission limit；
- U-36 独立 spawn process + SQLite scope isolation；
- Authenticator partial preamble socket timeout；
- ECDH host JCA negative keys；
- fragment ACK SQLite schema benchmark。

### 仍然缺少的关键证据
1. **三种异构服务同时作为独立 OS processes**：server2.py + rescue2.py + chat.py。
2. server2/rescue2 共享默认 chat_dedup.sqlite3、不同 sender/receiver scopes 的实际并发运行。
3. chat.py standalone mode 与 proxy mode 两种启动顺序和生命周期。
4. 三服务真实 UDP challenge/ACK、短消息、长消息、fragment ACK/final ACK、retry/recovery。
5. 三进程分别关闭/重启时 worker、HTTP server、UDP socket、DB lock 和端口释放。
6. Android ART/OEM Provider、嵌套 JSON、Point-to-Point interface 与 ZTE 多路径实际影响。
7. Armbian/Windows 文件系统/SQLite 并发性能与真实网络 ACK latency。

## 6. 下一阶段：Stage-0 异构服务 E2E，不是立即修复

建议先建立专用测试 harness：

### Stage-0A：独立服务启动与 scope 验证
- 复制固定 production source 到隔离临时工作目录；
- 分别启动 chat.py standalone、rescue2.py、server2.py 三个独立进程；
- 验证 UDP/HTTP listener readiness、进程 PID、peer ID、sender_scope/receiver_scope；
- 确认 server2/rescue2 默认共享 chat_dedup.sqlite3，chat.py 默认独立 chat_history.sqlite3；
- 检查 chat.py 启动顺序决定 standalone/proxy mode。

### Stage-0B：真实网络消息/恢复
- 使用真实 loopback UDP 完成 pairwise challenge/ACK；
- 覆盖短消息、长消息 fragment、final ACK、重复消息去重；
- 丢弃首轮 ACK/fragment ACK，验证 recovery worker 重试；
- 验证 Outbox/Inbox 与 peer scopes 不互相覆盖。

### Stage-0C：进程关闭/重启
- 分别终止三个进程；
- 验证 worker 停止、HTTP/UDP socket close、端口释放、SQLite 可重新打开；
- 重启后验证 durable Outbox/Inbox 状态和 retry 行为。

### 执行约束
- Linux + Windows CI 优先；真实 socket，不用 simulator/socketpair 替代；
- 每个服务独立日志、PID、DB 路径与状态快照；
- 专用 audit workflow，不触发生产 build.yml；
- 先完成并验证 harness，再将测试缺口状态更新为 closed；
- 这一步完成前，不开始生产 runtime patch。

## 7. 生产隔离与审计完整性

截至本报告：
- 生产分支 `feature/lan-p2p-v2-only` HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`。
- 生产 `.github/workflows/build.yml` blob SHA 为 `d5f839ee7c92e52f444fde875a4c0f3e61a0bd63`，保留 `do not start this workflow`。
- audit branch 上没有名为 Build APK 的 workflow run；生产分支没有本轮新增 Build APK run。
- 本轮新提交仅为 audit branch 测试、专用 audit workflows、markers 和审计文档；没有修改生产 runtime、协议、数据库 schema、生产 build workflow。
- 未合并、未构建/安装 APK、未部署、未执行 Armbian smoke 或真机验收。

## 8. 最终建议

1. 不要把 U-01..U-38 当成 38 个漏洞，也不要按 Gemini 报告编号逐项打补丁。
2. 先完成 Stage-0 三服务异构独立进程 E2E，补齐当前最大的系统级验证缺口。
3. 将 U-01/U-02/U-03、U-04/U-06/U-07/U-08/U-09/U-10/U-11/U-12/U-27/U-28 按根因归并，形成集中修复批次和兼容性约束。
4. U-14/U-17/U-20/U-26/U-34 的 ART/OEM/多路径证据应明确列为 Pending，不可用 host JVM/静态代码替代。
5. 在用户批准前保持生产 runtime 不变；修复阶段必须按完整批次实施、每个 CI job 终态、完整回归证据通过后才算该轮完成。

**总评：Gemini 帮助发现了若干真实且重要的协议、广播范围、fragment/ACK、资源与恢复问题；同时也存在把局部 API 缺口、条件性架构边界和测试治理问题定性过重的情况。经过固定基线、调用链和执行测试校准后，审计结论比原始报告更窄、更可操作。当前第一轮 U-01..U-38 的证据矩阵已建立，但 Stage-0 异构多进程 E2E 和若干 ART/OEM/真机边界仍未闭环，因此尚不具备直接开始生产集中修复的全部证据条件。**
