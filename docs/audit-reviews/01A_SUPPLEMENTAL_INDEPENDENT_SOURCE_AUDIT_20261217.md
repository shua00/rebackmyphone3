# LAN P2P 01A 补充独立源码审计

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 性质：因 01A Gemini 原报告无法找回，本文件是我方对固定基线的**补充独立源码审计**，不是第三方报告复原，也不声称复核了 Gemini 当时的具体发现。
- 生产源码未修改；未合并、部署、构建 APK、安装或开展真机验收。

## 1. 范围、基线与完整性

### 01A 四个核心文件

| 文件 | 固定基线物理行数 | 固定基线 blob SHA |
|---|---:|---|
| `LanP2pProtocol.java` | 364 | `eef7d89ecad8c7ec38fef49a1863a05103362925` |
| `LanTransferAuthenticator.java` | 139 | `15b35d0f1acda6ddb59a68bc54f0b91d98ef7f90` |
| `LanTransferPairingCrypto.java` | 186 | `6622110c9594114d7e4874a343d775683edd7265` |
| `LanTransferPairingReplayGuard.java` | 33 | `e99bcef90d38d28d07a3d1e0f44e921e407b2e27` |

以上行数与 Tracker 早先记录的 Gemini 自报读取行数 298/115/158/31 不一致。四个生产文件均直接从指定固定 commit 读取，未使用当前生产 HEAD 或后续提交内容。

### 对应测试

- `LanTransferAuthenticatorTest.java`：固定基线 185 行（测试含真实 loopback TCP 双端认证、错误 PSK、身份授权、按 peer 选密钥和跨语言派生向量）。
- `LanTransferPairingCryptoTest.java`：固定基线 54 行、3 个测试，覆盖 initiator/responder 派生一致、身份/nonce/公钥变更、同身份和明显畸形公钥拒绝。
- `LanTransferPairingReplayGuardTest.java`：固定基线 24 行、2 个测试，覆盖严格递增、session/sender 隔离、过期后重新初始化。
- 未发现独立的 `LanP2pProtocolTest.java` 或同名专用 Android JSON-envelope codec 测试类；现有 Python 测试中的源码契约断言及 transfer-frame golden vectors 不等同于 Android `LanP2pProtocol` 实际执行测试。

### 必要调用边界补读

为判断四个核心类是否在真实入口被正确使用，额外核对了固定基线中的：
- `LanTransferPairingControlTransport`、`LanTransferPairingControlHost`；
- `LanTransferPairingControlProtocol`、`LanTransferPairingHandshake`、`LanTransferPairingSession`；
- `LanTransferTcpSession`、`LanTransferTcpClient`；
- Python `lan_p2p_core.py` 的 canonical JSON 实现，以及 `lan_p2p_transfer_auth.py` 和对应测试。

这是补审所需的上下文，不代表把这些文件伪称为 01A Gemini 原上传材料。

## 2. 发现 A01-SUP-01：Android/Python canonical JSON 排序规则对非 BMP 对象键不一致

**结论：成立；Medium，跨语言互操作边界。与 U-01 canonical bytes 根因相关，但不同于已确认的 slash 转义差异。**

证据：
- Android `LanP2pProtocol.canonical(JSONObject)` 使用 `Collections.sort(keys)`，见固定基线文件约第 332–343 行；Java `String.compareTo` 按 UTF-16 code unit 排序。
- Python `_canonical_envelope_bytes()` 使用 `json.dumps(..., sort_keys=True, ...)`，见 `lan_p2p_core.py` 约第 280 行；Python 字符串排序按 Unicode code point。
- Android 与 Python 的 packet schema 校验只验证已知字段类型，没有拒绝未知扩展字段；两端都会把未知字段纳入 canonical/HMAC。

可复现排序反例：同一个对象含有键 U+E000 与 U+10000：
- Python code-point 顺序：U+E000、U+10000；
- Java UTF-16 code-unit 顺序：U+10000、U+E000。

两端 canonical JSON 的键顺序不同，因此即使值完全相同，也会得到不同 HMAC。该情况需要消息携带这类非 BMP 扩展键；当前已知标准字段名都是 ASCII，所以不是普通消息的普遍故障。建议统一 canonical 排序定义（例如明确按 Unicode scalar/code point 排序，或限定键名为 ASCII）并加入 Java/Python 同一向量测试。

**合并规则：** 作为 U-01（跨语言 canonical byte contract）的第二个已确认触发条件登记，不另算一个独立根因；原有正斜杠转义差异仍是更常见的已确认触发条件。

## 3. 发现 A01-SUP-02：LanP2pProtocol.decode 接受 JSON 顶层值后的尾随数据

**结论：解析边界差异成立；Medium/Low，和 01C-F01 同根因，不重复计数。**

证据：
- `LanP2pProtocol.decode()` 在固定基线约第 85 行直接调用 `new JSONObject(raw)`，随后进行 schema 与 HMAC 校验。
- Android org.json 的 JSONObject/JSONTokener 解析路径不保证消费到输入 EOF；顶层合法对象后附加无关字符仍可能得到同一 JSONObject。
- Python `json.loads` 默认要求单一 JSON 文档并拒绝非空尾随数据。

影响边界：
- 尾随字节不进入解析后的 JSONObject，也不改变被 HMAC 覆盖的字段；因此不能据此声称攻击者能篡改已验签字段或绕过 HMAC。
- 但同一 datagram 的 Android/Python 接受集合不同，可能导致代理、日志、缓存、签名原文审计与实际接收端解释不一致。

建议使用严格 tokenizer/显式 EOF 校验，并测试合法 JSON + 空白、合法 JSON + 非空尾随字符、第二个 JSON 值等边界。

## 4. 发现 A01-SUP-03：未认证 pairing 控制消息可耗尽 ReplayGuard 全局 256 个槽位

**结论：成立；Medium，LAN 内配对服务可用性风险。**

证据链：
1. `LanTransferPairingControlTransport.Server.serveOne()` 先解析控制 envelope，再在调用 handler 之前执行 `replayGuard.accept(sessionId, senderPeerId, sequence, nowMs)`，固定基线约第 216–225 行。
2. `LanTransferPairingReplayGuard` 的全局 `MAX_SESSIONS=256`，容量满时对新 session fail-closed，约第 8、24–29 行。
3. pairing host 创建 Server 时 replay window 为 120,000ms，`LanTransferPairingControlHost.start()` 约第 108 行。
4. 对于一个格式合法、目标是本机、senderPeerId 合法且 sessionId 为不同 UUID 的 `CANCEL` envelope，ReplayGuard 会先消耗一个 (sessionId,senderPeerId) 槽位；随后 Host 对不存在的 session 返回 null，不会创建 pending session，也不会回滚 ReplayGuard entry（Host.handle 约第 289–301 行）。
5. 控制协议的 `CANCEL` 不要求认证 payload；`LanTransferPairingControlProtocol` 对 CANCEL 只要求 payload 为空。此 pairing 控制通道在用户确认前本来就不是 PSK-authenticated channel，ReplayGuard 也明确不是认证来源。
6. 因而同一 LAN 来源可发送 256 个不同 UUID 的合法 CANCEL 控制帧，填满全局 replay map；在 TTL 到期前，新的合法 pairing session 也被拒绝。Server 的 worker/queue 限制只限制并发，不阻止跨连接顺序填满槽位。

此项不导致凭据泄露或伪造已确认的 pairing proof，但可阻止用户在约 120 秒窗口内发起新的配对。现有 ReplayGuard 测试没有容量边界/未知 session 控制帧的集成测试。

建议：
- 未知 session 的 CANCEL/CONFIRM/COMMIT 不应先消耗全局 replay quota；
- 对新 REQUEST 与已存在 session 的后续控制消息采用不同 admission 规则；
- 增加 per-source/per-peer 速率限制与全局 pending-session 上限；
- 容量耗尽测试必须验证合法配对恢复时间与拒绝原因，而不是只测 fail-closed。

## 5. 其他核心文件结论

### LanTransferAuthenticator.java

**未发现已证实的认证绕过。**

- Client 固定校验预期 server peer ID，并验证 server proof；server 先执行 TrustedPeerAuthorizer，再按已声明的 client identity 选择 peer secret，最后验证 client proof。
- transcript 绑定 client/server ID 与双方 32-byte nonce；server/client/session 使用不同 domain separation。
- Java 与 Python `lan_p2p_transfer_auth.py` 的 key derivation、transcript 长度编码、HMAC domain 和会话密钥向量一致；Android 单元测试与 Python cross-language vector 对应。
- peer ID 进行 UTF-8 严格解码、长度限制和 C0/C1 控制字符校验；Java `Character.isISOControl` 与 Python 127–159/C0 检查范围相符。
- 生产接收端 `LanTransferTcpSession.serve()` 在认证前设置 socket read timeout；发送端也在认证前设置 15 秒超时，未发现该 API 在生产调用链上无限阻塞的证据。

低优先级 API 防御建议：`AuthenticatedPeer.sessionKey` 是 public final byte[]，final 只固定引用、不阻止调用者修改数组；建议改为私有数组加 clone accessor，或由帧 codec 接收只读封装。当前未发现不可信网络输入能直接修改该 Java 对象，不将其定为安全绕过。

### LanTransferPairingCrypto.java

**未发现已证实的 ECDH/HKDF/SAS 派生错误。**

- 明确使用 secp256r1/P-256 ECDH。
- transcript 对协议版本/算法标签、initiator/responder identity、双方公钥和 nonce 使用长度前缀编码，且角色顺序固定。
- HKDF-SHA256 的 salt/info 与 SAS domain 分离；两端角色测试验证派生 secret、transcript hash 和六位 SAS 一致。
- 身份、nonce、公钥变化会改变派生凭据；同身份和明显畸形公钥会被拒绝。
- 远端公钥通过 X509EncodedKeySpec 解析后进入 ECDH doPhase；当前未找到可绕过密钥协商校验的证据，但固定测试没有明确覆盖非 P-256 曲线、无效曲线点及畸形 SubjectPublicKeyInfo，故将这些列为待补充的负向测试，不宣称已验证所有 Provider/API 版本行为。

测试改进：增加非 P-256 EC 公钥、无效曲线点、错误 X.509 SubjectPublicKeyInfo、零 nonce/重复 nonce 的拒绝或策略测试；这些属于补强，不据此声称现有实现可被攻破。

低优先级内存卫生：`Result.peerSecret` 与 `transcriptHash` 暴露为 public final byte[]；`derive()` 清除了 shared secret 与 PRK，但没有清除所有中间派生数组，且 Result 的 secret 在会话构造后可能仍留在原 Result 对象中直到 GC。建议缩小数组可见性并增加明确的 secret handoff/清理生命周期；不将 JVM 堆内残留单独定为可远程利用漏洞。

### LanTransferPairingReplayGuard.java

- 严格递增 sequence、session/sender 分离、时间回拨拒绝、TTL 清理和容量满时 fail-closed 的基本逻辑成立。
- `sessionId + NUL + senderPeerId` 作为复合 key 在通用字符串输入上理论上存在分隔符碰撞，但生产入口的 `LanTransferPairingControlProtocol` 强制 sessionId 为 UUID、peer ID 为 ASCII 白名单，NUL 不可能进入；故不构成当前 wire path 缺陷。
- 主要问题是上一节 A01-SUP-03：ReplayGuard 在应用 handler 语义校验前消耗全局容量，未知 session 的合法 CANCEL 可以填满槽位。

## 6. 与既有统一矩阵的关联

| 本次编号 | 结论 | 统一矩阵关联 |
|---|---|---|
| A01-SUP-01 | canonical key ordering 对非 BMP 扩展键不一致 | 合并 U-01，不新增根因计数 |
| A01-SUP-02 | Android JSON parser 尾随数据接受差异 | 合并 01C-F01/U-13 |
| A01-SUP-03 | 未认证未知 session 控制帧可耗尽 ReplayGuard 256 槽位 | **新增 Medium 根因** |
| Authenticator | 双向 PSK、peer-specific secret、nonce transcript 与跨语言派生向量未发现绕过 | 不新增缺陷 |
| PairingCrypto | P-256/HKDF/SAS 派生与角色绑定未发现已证实缺陷 | 增加低优先级测试/内存卫生建议 |
| ReplayGuard key delimiter | wire 输入校验排除 NUL，当前不可达 | 不成立 |

## 7. 补审结论与交付边界

- 01A 不再是技术内容完全空白：已完成四个原核心文件及必要调用边界的固定基线补审。
- **不能恢复或认证 Gemini 原报告**：原始报告仍缺失，不能把本文件命名为 Gemini raw report，也不能声称复核了 Gemini 的原始发现编号。
- 新确认一项 Medium：A01-SUP-03 未认证 pairing 控制消息可耗尽 ReplayGuard 容量。
- U-01 增补一个非 BMP JSON key 排序触发条件；01C-F01 获得 01A 源码独立交叉印证。
- 未发现 LanTransferAuthenticator 或 LanTransferPairingCrypto 中已证实的认证/密钥派生绕过。
- 未运行修复测试或 GitHub Actions；没有代码修改，因此本轮不以 CI 作为验收结论。
- 未修改生产源码、未创建修复、未合并、未部署、未构建/安装 APK、未进行真机验收。
