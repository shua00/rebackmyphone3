# 01A 新发现定点核验记录

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 范围：Gemini 01A-003/004/005/006，以及 U-01/U-27 的调用链补证。
- 性质：固定基线源码与现有测试审阅；未运行新测试、未修改业务源码。所有“成立”仅指源码/调用链事实，不等同于已完成运行时复现。

## 1. 核验摘要

| 项目 | 核验结论 | 证据强度 | 后续缺口 |
|---|---|---|---|
| U-01 / AUDIT-01A-001 | slash canonical bytes 差异已由 01B/01C 独立确认；非 BMP 扩展键排序差异在源码层成立 | 已确认的跨端协议互操作缺陷 | 增加 Android API 30/34 与 Python 的双向 canonical-byte/HMAC 测试 |
| U-27 / AUDIT-01A-002 | pairing transport 在 Host handler 之前执行 ReplayGuard；未知 session CANCEL 可消耗槽位；全局 256 满额 fail-closed | 调用链确认，Medium 可用性风险 | 真实 socket 集成测试：256 个唯一 CANCEL、合法 REQUEST 被拒、TTL 后恢复；按源/peer 限流设计 |
| AUDIT-01A-003 | unknown fields 会被保留并纳入 canonical/HMAC；重复 JSON key 的 Java/Python 解析一致性尚未由本轮执行测试证明 | 部分确认 / 部分未决 | 明确未知扩展字段协议策略；对重复键、尾随数据做跨端解析测试 |
| AUDIT-01A-004 | Authenticator 本身不设置超时；已检查的生产 TCP Session/Client 边界会先设置 15s 超时；旧单 PSK overload 仍存在 | 条件性风险，已检查调用边界有缓解 | 全仓调用点盘点与线程池上限确认；防止新调用方遗漏 timeout 或误用 group PSK |
| AUDIT-01A-005 | 代码未显式检查远端 EC key 的曲线参数；将 SPKI 交给 JCA KeyFactory/ECDH；SAS 使用 32-bit 值取模 1,000,000 | 防御性建议，不是已证实绕过 | 在 Android API 21/25/30/35 目标 Provider 上测试非 P-256、畸形点和跨 Provider 行为 |
| AUDIT-01A-006 | Pairing transport 使用 System.nanoTime() 相对 monotonicOriginNanos 生成非负 elapsed ms，再传入 ReplayGuard | 当前生产调用链不支持 wall-clock 回拨触发 | 保留单调时钟契约测试；不要让未来调用方传 wall clock |

## 2. U-27：ReplayGuard admission 顺序

### 固定基线调用链

1. `LanTransferPairingControlTransport.Server.acceptLoop()` 对 accepted socket 设置 `DEFAULT_READ_TIMEOUT_MS`（10,000ms），然后提交有界 worker。
2. `serveOne()` 先调用 `readFrame()` 和 `LanTransferPairingControlProtocol.decode()`，完成帧长度、magic/version、消息类型、UUID session、peer ID 字符集、sequence、payload 结构校验。
3. 随后验证 targetPeerId 等于本机、senderPeerId 不等于本机。
4. **在调用 handler 前**执行 `replayGuard.accept(sessionId, senderPeerId, sequence, nowMs)`。
5. 只有 ReplayGuard 接受后才调用 `handler.onMessage(request)`；生产 Host handler 在 `LanTransferPairingControlHost.handle()` 中才查找 pending session。未知 session 的 CANCEL 返回 null，不会回滚 ReplayGuard 条目。

### 槽位耗尽机制

- `LanTransferPairingReplayGuard.MAX_SESSIONS = 256`。
- key 为 `sessionId + NUL + senderPeerId`；pairing wire protocol 要求 UUID session、peer ID 仅允许 `[A-Za-z0-9._:-]`，因此报告提及的 NUL 分隔符碰撞在当前 wire 约束下不可达。
- `accept()` 每次先清理已过期条目；新 key 在 entries 达 256 时直接 false，不驱逐活跃条目。
- Host 创建 Server 时使用 120,000ms replay TTL。Transport 的 `nowMs` 为 `System.nanoTime() - monotonicOriginNanos` 的毫秒值。
- 因此，满足 wire 结构与目标身份约束的唯一 session CANCEL 可在应用层查明“session 不存在”之前占用一个槽位；累计达到 256 个未过期不同 key 后，新 pairing REQUEST 也会在 handler 前被拒绝。按当前 TTL，槽位在约 120 秒窗口后清理恢复。

### 安全边界与评级

- 不应描述为任意 UDP 包或任意畸形 TCP 数据都能触发。输入必须建立 TCP 连接、通过 10 秒读超时、形成合法控制帧，并使用有效 UUID/peer ID、正确目标身份和非本机 sender。
- 但此处没有 PSK/HMAC 或 pairing transcript proof 身份认证；ReplayGuard 是先于 Host session/业务语义判断的 anti-replay gate。攻击者无需先完成配对即可消耗配对服务 quota。
- 结论：**源码调用链确认，Medium 配对服务可用性风险**。worker 同时活跃上限 2、队列容量 8 限制并发，但不阻止顺序发送 256 个不同 session 的连接。
- 现有 `LanTransferPairingReplayGuardTest` 仅测试序列单调性、session/sender 隔离和 TTL 过期重建；`LanTransferPairingControlTransportTest` 没有 256 槽位耗尽或未知 session CANCEL 集成用例。

## 3. U-01：canonical JSON byte contract

- Java `LanP2pProtocol.canonical()` 使用 `Collections.sort(keys)`；Java String 自然顺序按 UTF-16 code unit 比较。
- Python `_canonical_envelope_bytes()` 使用 `json.dumps(sort_keys=True, separators=(",", ":"), ensure_ascii=False)`；Python 字符串键按 Unicode code point 排序。
- 对普通 ASCII 协议字段排序一致；若允许未知扩展键同时包含 BMP 私用区字符 U+E000 和非 BMP 字符 U+10000，两个排序规则可能产生不同顺序。当前 schema 未拒绝所有未知扩展字段，因此该条件可进入 canonical/HMAC。
- slash escaping 已由 01B-001、01C-F02 与 01A-001 独立交叉确认：Android JSONStringer/JSONObject.quote 对 `/` 的输出与 Python `json.dumps(ensure_ascii=False)` 不一致。字符串值或键含 slash 时可能导致跨端 HMAC 不一致。
- 本批没有运行 Android/Python 执行级互操作测试；结论继承此前 AOSP 源码核验和第三方交叉证据，不把源码比较冒充新测试结果。

## 4. AUDIT-01A-003：重复键与未知字段

- Java `LanP2pProtocol.decode()` 通过 `new JSONObject(raw)` 解析；Python 端使用标准 `json.loads`（由既有 Python 协议实现承担）。
- 两端均执行已知字段 schema 验证，但协议代码未实施全量字段 allowlist；未知字段会保留在解析对象中，并参与 canonical HMAC，而不是被静默剥离。
- 重复 JSON key 的解析策略需要 Android 实际 JSONTokener 版本与 Python parser 的执行级测试才能确认一致性。本批未执行该测试，因此不把 Gemini 所述 last-wins 直接提升为已证实跨端差异。
- 即使出现重复键解析差异，也须区分“解析语义/业务消费不一致”与“HMAC 绕过”；当前没有证据证明攻击者能修改已验签字段而通过认证。
- 结论：未知字段透传/纳入签名是源码事实；重复键跨端一致性未决。建议明确扩展字段兼容策略，并增加 duplicate-key 与未知字段的跨端向量。

## 5. AUDIT-01A-004：Authenticator timeout 与 PSK overload

- `LanTransferAuthenticator.authenticateClient/ authenticateServer` 使用阻塞式 `DataInputStream.readFully()`，类自身没有设置 socket timeout。
- 已核对的生产服务端 `LanTransferTcpSession.serve()` 在调用 authenticateServer 前设置 `socket.setSoTimeout(socketTimeoutMs)`；默认构造参数为 15,000ms，且配置下限 1,000ms。
- 已核对的客户端 `LanTransferTcpClient.sendOffer(Socket,...)` 在 authenticateClient 前设置 15,000ms。
- pairing control transport 自身也在 accept 后设置 10,000ms timeout，但它使用独立的 pairing frame protocol，不调用 LAN transfer Authenticator。
- `authenticateServer(Socket,String,String,TrustedPeerAuthorizer)` 的旧 convenience overload 会把同一个 sharedSecret 提供给任意 peer；新 provider overload 可按 peer identity 取密钥。该 overload 的存在本身不是漏洞，风险在于未来多设备调用方误用 group PSK。
- 结论：Authenticator 的 timeout 依赖调用方这一 API 契约成立；已检查的主要生产 TCP 边界设置超时，暂未发现当前调用链漏设。全仓所有调用点/外部集成仍须持续约束。

## 6. AUDIT-01A-005：ECDH curve 与 SAS

- PairingCrypto 生成本地密钥时指定 `secp256r1`，并在 transcript 中绑定 `P-256/ECDH+HKDF-SHA256`。
- 远端 SPKI 经过长度边界后交给 `KeyFactory.getInstance("EC").generatePublic(...)`，随后进入 `KeyAgreement.getInstance("ECDH")`；源码没有显式读取 ECParameterSpec 并比较曲线参数。
- 现有测试覆盖双方派生一致、身份/nonce/key 变化、同身份与短畸形 key 拒绝；未覆盖合法编码但非 P-256 的 EC 公钥、无效曲线点和多个 Android Provider/API。
- SAS 从 HMAC 前 32-bit unsigned 值取模 1,000,000，存在极小 modulo bias；它不是密钥派生材料，也没有证据显示可形成实际认证绕过。
- 结论：作为防御性 Provider 兼容/曲线约束建议；在目标 Android API/Provider 实测前，不升级为安全缺陷。

## 7. AUDIT-01A-006：ReplayGuard 时钟契约

- Transport Server 在构造时记录 `System.nanoTime()` 起点；每个请求计算 `TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - monotonicOriginNanos)`。
- 该相对时间值用于 ReplayGuard TTL；不受系统 wall clock/NTP/用户改时钟回拨影响。
- ReplayGuard 本身仍接受调用方传入的 nowMs，并拒绝小于同条目的 lastAcceptedAt 的时间；这是合理的防回拨保护。
- 结论：Gemini 关于“外部 nowMs 可能回拨”的通用 API 风险在当前生产 pairing transport 调用链不成立；未来新增调用方必须继续传单调时钟。

## 8. 未执行项与下一批建议

本批没有运行构建、单元测试、Android Provider 测试、socket 压测或真机测试。以下仍需单独安排：

1. U-01：Android API 30/34 与 Python 的双向 canonical bytes/HMAC 测试，覆盖 slash、非 BMP 键排序、Unicode、控制字符。
2. U-27：真实 TCP 集成测试发送 256 个不同 UUID 的未知 session CANCEL，验证合法 REQUEST 被拒及 TTL 到期恢复；补并发/顺序混合与 per-source 限流设计。
3. AUDIT-01A-003：在 Android API 30/34 和 Python 上执行重复 JSON key、未知扩展字段、尾随垃圾解析向量。
4. AUDIT-01A-004：全仓枚举 Authenticator 所有调用点，验证每个 socket timeout、线程池/accept queue 上限和 PSK provider 选择。
5. AUDIT-01A-005：在目标 API 21/25/30/35 的 JCA Provider 上执行非 P-256 与畸形 EC 公钥测试。

## 9. 阶段纪律

- 仅审阅固定基线源码和已有测试；本报告不是测试运行结果。
- 未修改任何生产源码、测试源码、构建配置或运行配置。
- 未创建修复、未合并、未构建/安装 APK、未部署、未进行真机验收。
- 后续修复需单独授权；修复批次必须完成完整 CI 并审阅所有 jobs。
