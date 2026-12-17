# Gemini LAN P2P 第三方审计第二阶段：补充编号与定点源码核验

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 依据：01A 重新补审、01B、01C、02、03、04A、04B、05 归档报告；固定基线源文件与已有测试的只读审查。
- 本阶段范围：补充第一阶段发现的未编号/部分映射条目，追踪可静态确认的调用链与状态边界。
- 明确排除：不修改业务源码或测试源码；不实施修复；不执行新测试、CI、构建、APK 安装、部署或真机验收。

## 1. 阶段结论

**第二阶段完成了补充编号和一轮定点源码/调用链核验，但不是全部待验证项的执行级闭环。**

第一阶段列出的 12 个覆盖缺口已逐项处置：其中一些归并为新的统一问题编号；一些属于测试治理或低优先级性能建议；另一些因证据不足继续保持条件性/待验证，不强行升级为运行时漏洞。

本阶段新增统一编号 U-28 至 U-38。编号表示独立追踪条目，**不等于确认了 11 个安全漏洞**。当前源码层面最值得优先关注的是 U-28（恢复重发路径未复核 Peer lease），以及 U-35（fragment ACK 热路径重复执行 schema/PRAGMA 检查）。U-36 是跨进程同步风险假设，尚未证明可稳定触发。

## 2. 新增统一条目与核验结果

### U-28 — Python Outbox 恢复发送路径未校验 Peer lease（Medium，源码/调用链确认）

**来源**：AUDIT-01B-003；PENDING-04A-01。

**固定基线证据**：
- `lan_p2p_core.py` blob `b027656adec09dc84125783fd5ac9105fa62fb09`。
- `record_peer()` 第 221–235 行：当新观察为 suspect 且 endpoint 未变化时，UPSERT 保留原 `status='active'` 和 `lease_expires_at`；因此过期 lease 后数据库可保留 `status='active'` 的历史状态。
- `list_known_peer_snapshot()` 第 1380–1394 行返回 status 与 lease_expires_at，但本身不把过期 active 归一化为 suspect。
- `load_pending_outgoing_for_peer()` 第 961–989 行连接 `lan_peers` 并取 endpoint，但 SQL 没有 `status='active'` 或 `lease_expires_at > now` 条件。
- 对照：`load_active_pending_targets()` 第 1810–1830 行明确要求 `p.status='active' AND p.lease_expires_at>?`，新消息首次发送路径有 lease 门禁。
- `chat.py`、`rescue2.py`、`server2.py` 的恢复工作函数均调用 `load_pending_outgoing_for_peer()`；恢复发送逻辑据此取回 endpoint 并进入重发流程。

**判断**：问题不是“所有发送都会向过期 Peer 发包”。首次发送 helper 有正确 lease 条件；缺口集中在 Outbox recovery/retry 路径。恢复路径可能使用已过期的 endpoint。若旧 IP 已被其他设备重新分配，消息正文是明文 UDP payload，可能造成对错误 LAN 主机披露；但目标 Peer ID/HMAC 校验可限制对方伪装成目标设备，且实际影响取决于 IP 重分配、重试调度和接收端行为。暂定 Medium，不声称可绕过身份认证。

**证据状态**：源码与静态调用链确认；未执行过期 lease→恢复 worker→UDP 发包的端到端测试。需补：过期 lease 不发送、同 endpoint 重新 challenge 后恢复发送、endpoint 变化后旧 endpoint 不再收到正文的集成测试。

### U-29 — Android/Python 重复 JSON key 解析一致性未有执行证据（Info/Low，待验证）

**来源**：AUDIT-01A-003。

**证据**：
- Java `LanP2pProtocol.java` blob `eef7d89ecad8c7ec38fef49a1863a05103362925`，第 85 行使用 `new JSONObject(raw)`。
- 解析后的未知字段会留在 JSONObject，并经 `copyWithoutAuth()` 与 canonicalization 纳入 HMAC；因此未知字段不是绕过 HMAC 的旁路。
- 当前材料没有提供 Android 与 Python 对重复键（包括嵌套对象重复键）在目标 API 上的实际双端执行对照。

**判断**：常见 Android org.json 与 Python json 默认都采用后值覆盖，但本阶段不把一般实现印象当作目标 API 的实测结论。若两端均 last-wins，主要是协议规范明确性问题；若存在差异，才可能造成解析语义/HMAC 互操作失败。没有证据支持 HMAC bypass。

**证据状态**：解析入口和签名覆盖范围已核对；跨端重复键测试未执行。需补顶层/嵌套重复键、重复 auth、重复 type 的 Android API 21/30/34/35 与 Python 对照。

### U-30 — LAN P2P JSON codec 缺少独立 Android 双端执行测试（测试治理）

**来源**：AUDIT-01B-004、01C-F05。

**判断**：两份报告指向同一跨语言测试治理根因，合并为一个编号。现有 Java Authenticator 的跨语言向量测试并不等同于 `LanP2pProtocol` 的完整 JSON codec 双向测试；Python 测试与源码契约测试也不能替代 Android encode→Python decode、Python encode→Android decode 的真实字节/HMAC执行。与 U-01 互补：U-01 是已确认的字节规范差异；U-30 是缺少能持续防止此类差异回归的测试护栏。

**证据状态**：现有测试材料审阅；未运行测试。需补 Android API 21/25/30/34/35 的双向字节向量、未知扩展键、slash、非 BMP key 排序、转义和错误输入矩阵。

### U-31 — 可选协议字段控制字符/长度约束覆盖不完整（Low，局部 schema 缺口）

**来源**：01C-F06；原 U-18 只记录 message_id 子项。

**证据**：Java `LanP2pProtocol.validatePacketSchema()` 对 `sender_peer_type`、`service_id`、`network_scope`、`display_name` 主要检查是否为 String；peer_id 有独立控制字符与字节长度校验；message_id 有非空检查，fragment message_id 另有 128-byte 上限。当前源码审阅未发现这些可选字符串字段统一的控制字符/长度策略。

**判断**：U-18 的原条目覆盖范围过窄，扩展为 U-31，并在矩阵注明与 U-18 的关系。它目前是 schema hardening / 下游展示与日志边界风险，不是身份认证绕过。还需逐字段检查 Python 对应 schema 和 server/UI/log consumers，才能判断两端是否不对称及是否存在注入影响。

**证据状态**：Java schema 源码已核对；Python 全字段对照及下游消费者审查未完成；未执行输入测试。

### U-32 — ReceiveGate 并发/取消/窗口边界测试仍需逐项补齐（测试治理）

**来源**：AUD-03-008；与 03-001/002/004/005 相关但不合并为同一运行时根因。

**判断**：03-001 的“final ACK 永久丢失”与 03-002 的“取消后迟到 ACK 复活”均未被证明是运行时缺陷；这不等于接收并发测试充分。U-32 独立追踪测试覆盖：ASSEMBLY_BUSY 与 completion probe 交错、取消与认证 ACK 交错、fragment window 边界和重复/乱序 ACK、sender quota/session capacity。不得把单元测试或源码字符串断言计作上述并发执行证据。

**证据状态**：测试报告与既有测试设计审阅；未执行新并发测试。

### U-33 — Authenticator 全仓调用点/线程池与 PSK overload 误用审计未闭环（待验证）

**来源**：AUDIT-01A-004。

**证据**：
- `LanTransferAuthenticator.java` blob `15b35d0f1acda6ddb59a68bc54f0b91d98ef7f90`，认证内部使用 `DataInputStream.readFully()`，类自身不设置 socket timeout。
- 已检查的服务端 `LanTransferTcpSession.serve()` 在认证前调用 `socket.setSoTimeout(socketTimeoutMs)`（默认构造配置由调用方提供）。
- 已检查的客户端 `LanTransferTcpClient` 在认证前设置 15,000ms timeout。
- 类仍提供 sharedSecret convenience overload 与 PeerSecretProvider overload。

**判断**：已检查的主要 client/server 调用边界具有读超时，不能据此宣称当前路径存在无限阻塞。全仓 call-site、socket accept executor/queue 上限、构造器 timeout 配置以及是否有多设备误用单 PSK overload，尚未逐一完成；保留待验证，不升级为漏洞。

### U-34 — ECDH 非 P-256/畸形公钥的目标 Android Provider 负向测试缺口（防御性建议）

**来源**：AUDIT-01A-005。

**证据**：`LanTransferPairingCrypto.java` blob `6622110c9594114d7e4874a343d775683edd7265` 使用 `KeyFactory`、`X509EncodedKeySpec`、`KeyAgreement`，本阶段未发现显式将远端 `ECParameterSpec` 与 secp256r1 逐字段比较的代码。JCA Provider 可能在导入/密钥协商时拒绝不兼容 key，但不能只凭 Provider 名称假定所有 API/设备行为一致。

**判断**：目前是防御性验证缺口，不是已证实 ECDH 绕过。SAS 32-bit modulo bias 影响极小，单独不列漏洞。

**证据状态**：源码与现有 3 项 pairing crypto tests 清单审阅；未执行 Android API/JCA Provider 负向测试。

### U-35 — Outbox fragment ACK 热路径重复 schema/PRAGMA 检查（Low，性能建议）

**来源**：AUDIT-01B-005。

**证据**：`lan_p2p_core.py` blob `b027656adec09dc84125783fd5ac9105fa62fb09`：
- `persist_outgoing_message()` 第 544 行执行 `PRAGMA table_info(lan_outbox_targets)`。
- `ensure_outbox_retry_schema()` 第 637 行执行同类 PRAGMA 并执行 schema/index ensure。
- fragment ACK 持久化路径在本函数内再次调用 `ensure_outbox_retry_schema(db_path)`（约第 1056 行），因此高分片数消息可能在 ACK 热路径反复做 schema ensure，而不只是服务启动时做一次。
- `chat.py`、`rescue2.py`、`server2.py` worker 启动与 schema-not-ready recovery 路径也会调用 ensure；这些启动/恢复调用本身不构成问题。

**判断**：报告提出的性能担忧有明确热路径入口，但没有 benchmark、数据库规模或耗时数据。归类 Low 性能建议，不应直接通过删除 schema 校验来修复。后续可考虑将 schema version/cache 绑定到 DB lifecycle，并保留迁移失败 fail-closed。

**证据状态**：源码调用频率路径确认；未运行性能基准。

### U-36 — ACK endpoint 发送/验收互斥仅为进程内锁（条件性跨进程风险）

**来源**：PENDING-04A-02、04B-06 的共享 SQLite 跨进程锁疑问。

**证据**：`lan_p2p_core.py` 的 `_ACK_ENDPOINT_LOCK` 是模块级 `threading.RLock()`。发送路径在 `sendto()` 与写入 `last_sent_endpoint` 期间持锁；ACK 匹配路径读取同一记录时也持该锁。该锁无法协调另一个 Python 进程的独立模块实例。SQLite 仍提供自身事务/写锁，但不能替代这段跨进程 send→persist/read 临界区。

**判断**：跨进程竞态机制存在；实际危害取决于 server2/rescue2/chat.py 是否共享同一 DB、同一 sender_scope/message target，以及 ACK 到达窗口。当前尚未证明会造成错误 ACK 接受；较可能的后果是 ACK 在 provenance 尚未提交时被拒绝，随后依靠重试恢复。暂定条件性可靠性风险，非身份绕过。

**证据状态**：锁实现与 ACK predicate 源码确认；共享 DB 配置/真实并发 socket 交错未执行验证。

### U-37 — chat.py 恢复重发固定使用 Web_Guest 显示名（Low，展示一致性）

**来源**：04B-05 的部分映射子项。

**证据**：`chat.py` blob `d76f66c22f6c279730bf5843bfc17bb5a48fa8dd`，恢复重发构造 `chat_packet` 时将 `display_name` 固定为 `"Web_Guest"`（第 467 行附近），而初次发送路径接收调用者提供的 `display_name`。

**判断**：这是可确认的重试消息显示名不一致，不是消息路由或认证漏洞。影响是重试送达时 UI 显示名可能从原发送者变成 Web_Guest。应与 U-06 retry wake 分开追踪。

**证据状态**：源码对照确认；未执行 UI/消息重试场景。

### U-38 — 异构服务独立进程/共享 SQLite 的真实集成测试不足（测试治理）

**来源**：04B-08；与 04A-07 测试治理部分相关，但范围更窄。

**判断**：不得把报告概括成“项目没有 real-socket 测试”。当前已有 socket 级与服务内集成测试；未被充分证明的是 server2、rescue2、chat.py 作为独立 OS 进程运行、共享/隔离 DB 配置组合、跨进程 ACK 与 retry worker 交错、各自 shutdown/restart 的异构集成覆盖。04A-07 标题/汇总表把 active lease 风险与测试质量混写，属于报告分类质量问题；active lease 已单独归入 U-28。

**证据状态**：已有测试类别与服务实现边界审阅；未执行多进程集成测试。

## 3. 第一阶段 12 个缺口逐项处置

| 第一阶段缺口 | 第二阶段处置 | 结果 |
|---|---|---|
| 01A-003 duplicate JSON key / unknown fields | U-29 | unknown fields 纳入 HMAC 已确认；duplicate-key 双端执行待测 |
| 01A-004 Authenticator timeout / PSK overload | U-33 | 已检查主要 client/server timeout；全仓调用点与线程池待补 |
| 01A-005 ECDH Provider negatives | U-34 | 防御性测试建议；未证实漏洞 |
| 01B-003 stale active Peer lease | U-28 | 恢复查询缺少 lease predicate，源码/调用链确认 |
| 01B-004 + 01C-F05 cross-language test gap | U-30 | 同根因合并，测试治理项 |
| 01B-005 repeated PRAGMA | U-35 | fragment ACK 热路径重复 ensure/PRAGMA 有源码证据；无性能数据 |
| 01C-F06 optional field validation | U-31 | U-18 扩展，不把局部 schema 缺口升级为 auth bypass |
| 03-008 ReceiveGate concurrency tests | U-32 | 独立测试治理项，保留运行时争议结论 |
| 04A-07 report classification mismatch | U-32/U-38 + delivery-quality note | 不是独立运行时漏洞；测试主题拆分 |
| PENDING-04A-01 active lease upper-layer impact | U-28 | 与 01B-003 合并，恢复调用链确认 |
| PENDING-04A-02 process-local ACK lock | U-36 | 条件性跨进程风险，待真实多进程交错验证 |
| 04B-05 fixed Web_Guest name | U-37 | 独立展示一致性问题 |
| 04B-08 heterogeneous process test gap | U-38 | 独立测试治理项 |

## 4. 本阶段结论分类

| 类别 | 条目 | 解释 |
|---|---|---|
| 源码/静态调用链确认 | U-28、U-35、U-37 | 具体代码行为可直接定位；运行时影响仍需执行测试或 benchmark |
| 结构/契约缺口，需跨端或下游验证 | U-29、U-31、U-33、U-34 | 不能写成已证实漏洞 |
| 测试治理 | U-30、U-32、U-38 | 是证据覆盖不足，不是生产行为本身的漏洞 |
| 条件性跨进程风险 | U-36 | 进程内锁边界明确，跨进程实际影响未证实 |

## 5. 给 Google AI 的阶段性技术评价补充

本阶段验证进一步说明 Gemini 的优势和局限：

1. **有效发现**：Peer lease、schema/PRAGMA 热路径、重试显示名和多进程 ACK 同步等问题，确实能从报告线索追到具体源码行为；U-28 尤其体现了“新发送路径有 lease gate，但恢复路径可能遗漏”的跨路径差异。
2. **需要更精确的表述**：报告应区分“Peer status 字段仍显示 active”与“所有生产发送都把它当 active”。本次发现首次发送 helper 有 lease 条件，真正的缺口在 recovery loader；如果不追调用链，容易夸大影响。
3. **性能建议必须有热路径证据和测量**：01B-005 的 PRAGMA 提示并非空泛，因为 fragment ACK path 确实再次 ensure schema；但没有 benchmark 就不能给出性能损害等级或要求立即改造。
4. **测试缺口不能等同运行时故障**：03-008、04B-08 应作为单独测试工程任务，不应加入漏洞计数。
5. **跨进程风险需多进程执行证明**：指出 threading lock 不跨进程是正确的局部事实；是否导致 ACK 丢失、延迟或错误状态，仍取决于 DB/服务部署拓扑和事件交错。
6. **严重等级应与可达性、明文数据、身份校验、恢复能力联动**：U-28 暂定 Medium 而非 High；U-36 仍是条件性风险；U-29/U-34 不应在没有差异执行证据时称为漏洞。

### 审计经验补充

- 对每个发送/恢复入口分别检查准入条件；不要只审计首次发送 helper。
- SQLite 状态字段需同时检查时间租约，不应仅凭 `status='active'` 判断路由仍有效。
- 对消息正文敏感性评估，应检查错误 endpoint 的明文数据暴露，而不只检查对端是否能通过 HMAC 验证。
- 热路径 schema migration/PRAGMA 应通过调用频率、fragment 数量与 benchmark 量化。
- 进程内锁、SQLite transaction、OS 进程间同步是三个不同层次，不能相互替代。
- 测试治理项单独计数；不与运行时漏洞数混合。
- 对跨端 parser/crypto/provider 差异，必须在目标运行时做 byte-level/negative execution。

## 6. 未完成事项与下一阶段边界

本阶段仍未完成：
1. U-28 的过期 lease→恢复 worker→实际 UDP 明文发送集成复现与修复验证。
2. U-29 重复 JSON key 的 Android API/Python 双端执行测试。
3. U-31 Python schema 与 server/UI/log 下游字段消费全链路审计。
4. U-33 Authenticator 全仓 call-site、executor/accept queue 和所有 timeout 配置盘点。
5. U-34 API 21/25/30/35 JCA Provider 对非 P-256、畸形 SPKI、无效 EC 点的负向测试。
6. U-35 fragment ACK 路径性能 benchmark。
7. U-36 server2/rescue2/chat.py 共享数据库配置核实与确定性多进程 ACK 交错测试。
8. U-30/U-32/U-38 所列测试新增与执行。

**没有运行新测试或 CI，因此不宣称任何运行时复现/回归通过。** 后续若用户授权，可以先对 U-28/U-36 设计隔离测试，不应直接改生产代码。
