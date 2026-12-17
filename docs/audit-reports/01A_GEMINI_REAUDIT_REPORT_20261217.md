# 01A Gemini 独立补审报告（用户提交内容整理归档）

- 接收日期：2026-12-17
- 仓库：`shua00/rebackmyphone3`
- 固定基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计对象：`LanP2pProtocol.java`、`LanTransferAuthenticator.java`、`LanTransferPairingCrypto.java`、`LanTransferPairingReplayGuard.java`
- 来源：用户粘贴的 Gemini 完整审计回复。
- 归档性质：根据用户粘贴内容整理的结构化报告，不冒充逐字原始会话导出；保留报告的全部六项发现、文件级结论、未发现问题的安全边界、待补材料和核验问答。
- 注意：以下是 Gemini 的独立判断，尚未全部通过我方源码/调用链复核。严重等级是报告方评估，不等同于已确认生产漏洞。

## 1. 材料完整性核验

Gemini 声称四个文件均从 package 首行完整读取到末行，无截断、无省略，并实际核验 SHA：

| 文件 | 行数（含末行空行） | Gemini 声称 SHA 核验 |
|---|---:|---|
| LanP2pProtocol.java | 364（有效代码 363） | 与 `eef7d89e...` 一致 |
| LanTransferAuthenticator.java | 139（有效代码 138） | 与 `15b35d0f...` 一致 |
| LanTransferPairingCrypto.java | 186（有效代码 185） | 与 `6622110c...` 一致 |
| LanTransferPairingReplayGuard.java | 33（有效代码 32） | 与 `e99bcef9...` 一致 |

完整性结论：Gemini 报告材料核验通过。SHA 是 Gemini 自述实际验证，归档方未独立复算 Gemini 侧的验证过程。

## 2. 文件级结论（Gemini）

- **LanP2pProtocol.java**：报告认为 UTF-8、整数约束和常量时间 HMAC 比对总体较严谨；报告确认 Java `JSONObject.quote` 与 Python `json.dumps` 对正斜杠转义不同；另指出重复 JSON 键静默覆盖、未知字段透传、协议层自身不含时间戳/重放检查等边界。
- **LanTransferAuthenticator.java**：报告认为 PSK 双向挑战响应、nonce/transcript/domain separation 设计严谨，未发现直接认证绕过；提出阻塞式 `readFully` 依赖调用方 Socket timeout，以及单 PSK 便利重载可能被多设备场景误用。
- **LanTransferPairingCrypto.java**：报告认可 P-256 ECDH、角色固定 transcript、HKDF 风格派生和 SAS 绑定；提出未显式验证远端 ECDH 公钥曲线参数，以及 32 位随机数取模生成 6 位 SAS 的轻微模偏差。
- **LanTransferPairingReplayGuard.java**：报告认可 synchronized、按 session/sender 隔离、严格递增序列和容量满时 Fail-Closed；指出若未认证输入可先调用 accept，256 个不同 session 可耗尽全局容量；还讨论时间源单调性及 key 拼接的理论边界。

## 3. Gemini 六项发现

### AUDIT-01A-001 — Java/Python 正斜杠 canonical JSON 不一致
- 等级：Medium。
- 文件：`LanP2pProtocol.java`，报告引用第 339、357 行。
- 触发：键名或字符串值包含 `/`。
- 论点：Android `JSONObject.quote` 输出 `\/`，Python 默认 `json.dumps` 输出 `/`；双方 canonical 字节不同，HMAC 校验失败。
- 影响：跨语言互操作失败/消息不可用，不是认证绕过。
- 复现建议：构造 body 为 `http://example.com` 的消息，验证 Java/Python 两端 HMAC。

### AUDIT-01A-002 — ReplayGuard 256 会话容量耗尽
- 等级：Medium；类别：条件性风险。
- 文件：`LanTransferPairingReplayGuard.java`，报告引用第 8、28–29 行。
- 触发前提：调用方在身份认证/HMAC 校验之前调用 `accept`。
- 论点：`MAX_SESSIONS=256`，满容量时 Fail-Closed，不驱逐现有会话；攻击者以不同 sessionId 占满后，合法新会话被拒绝直至 TTL 过期。
- 影响：条件性配对 DoS；能否从网络触发取决于调用顺序和输入准入。
- 复现建议：在未认证调用路径下提交 256 个不同 sessionId，再提交合法新会话。

### AUDIT-01A-003 — 重复 JSON 键静默覆盖与未知字段透传
- 等级：Low；类别：条件性风险。
- 文件：`LanP2pProtocol.java`，报告引用第 82、97–98、218–267 行。
- 论点：`JSONObject(String)` 对重复键采用后者覆盖；未知字段未被 schema 拒绝，且会进入返回 JSONObject。
- 影响：不同解析器可能对重复键处理不一致；持有合法 PSK 的节点可发送未知扩展字段，业务层若未过滤可能产生语义差异。报告同时承认修改已签名字段仍不能直接绕过 Java HMAC。
- 复现建议：重复 body 键输入，观察解析结果；未知字段需要结合上层消费者评估。

### AUDIT-01A-004 — Authenticator 读取超时依赖及单 PSK 重载误用
- 等级：Low；类别：条件性风险。
- 文件：`LanTransferAuthenticator.java`，报告引用第 45–56、61–64、72–87 行。
- 论点一：阻塞式 `readFully` 本身不设超时；若调用方未配置 `Socket.setSoTimeout`，半开/慢速对端可占用握手线程。
- 论点二：单 PSK 重载对所有通过 authorizer 的 peer 提供同一 secret；若多设备场景误用，会削弱 peer-specific 密钥隔离。
- 影响：依赖调用方 Socket 生命周期、线程池和实际重载选择；不是类内已证实的远程利用链。
- 复现建议：连接后发送部分 preamble/ID/nonce 并停顿；审查服务端实际重载调用点。

### AUDIT-01A-005 — ECDH 公钥参数显式检查缺失及 SAS 模偏差
- 等级：Info/Low；类别：设计建议/边界健壮性。
- 文件：`LanTransferPairingCrypto.java`，报告引用第 88–92、102–106、113–118 行。
- 论点一：解析远端 X.509 EC 公钥后未显式比较 ECParameterSpec 与本地 secp256r1；具体拒绝行为依赖 JCA Provider。
- 论点二：32 位随机值对 1,000,000 取模存在极小模偏差。
- 影响：前者是 Provider/平台健壮性问题，后者对人工 SAS 的实际影响极小；报告未证明可直接攻击成功。
- 复现建议：不同 Android/JCA Provider 下测试非 P-256 公钥输入；对 SAS 映射做统计/数学验证。

### AUDIT-01A-006 — ReplayGuard 时间戳信任边界
- 等级：Info；类别：设计建议。
- 文件：`LanTransferPairingReplayGuard.java`，报告引用第 19–25 行。
- 论点：类接收外部 nowMs，拒绝时间回退；如果调用方使用会回拨的 wall clock，合法后续消息可能被拒绝。报告也提到 sessionId/senderPeerId 拼接分隔符的理论碰撞，但认为受 peerId 字符集约束时不可达。
- 影响：取决于调用方时钟来源；不是类内证明的网络攻击。
- 复现建议：同一 session 首次 nowMs=10000，后续 nowMs=9999，观察拒绝。

## 4. 已检查且 Gemini 未发现直接问题的边界

1. 严格 UTF-8 解码及代理项检查（报告引用 Protocol 73–78、144–177；Authenticator 92–116）。
2. JSON 浮点数及非规范数字拦截（Protocol 108–128）。
3. HMAC/Magic/serverId 等常量时间比较（Protocol 99–100；Authenticator 48、52、76、85）。
4. Authenticator 双向绑定与域分离，包含带长度前缀的 peer ID、双端 nonce 和独立 domain（Authenticator 22–24、123–126）。
5. PairingCrypto 角色固定 transcript，敏感中间密钥清零（PairingCrypto 93–98、119–120、127–135）。
6. ReplayGuard synchronized 与 Fail-Closed 防止驱逐活跃重放窗口（ReplayGuard 19、29）。

## 5. Gemini 建议补充的材料

- Python 对端协议、认证和配对实现：验证 JSON 参数、canonical bytes、密钥派生和异常语义。
- UDP/TCP 网络收发调用方：验证 peerId 与来源 IP/端口/信任列表绑定、UDP 重放防护、Socket timeout、连接并发限制及实际 PSK 重载。
- 配对编排/UI 状态机：验证 ReplayGuard 调用时机、nowMs 时钟源、SAS 双端确认后密钥持久化、peerSecret 编码。
- Java-Python 特殊字符互操作测试：斜杠、Unicode 表情、控制字符等双向签名验证。

## 6. Gemini 总体结论

Gemini 认为四个组件在密码学原语、transcript 绑定、常量时间比较和基础输入边界方面整体较好；未发现直接认证绕过或私钥泄露的高危/严重漏洞。其唯一直接确认的缺陷是正斜杠 canonical JSON 不一致，其他主要为依赖上层调用方式的条件性风险或加固建议。其置信度自评为：四个 Java 文件内部逻辑 High；跨文件调用链和 Python 行为需补充材料。

## 7. 归档方状态说明

- 本报告由用户完整粘贴；本文件为整理归档版，不是 Gemini 原始会话导出。
- AUDIT-01A-001 与我方此前独立补充审计的 U-01 重叠；U-01 还包括 Java UTF-16 排序与 Python Unicode code-point 排序的条件性差异，Gemini 本次未提及该子问题。
- AUDIT-01A-002 与我方补充审计的 U-27 根因一致；Gemini 将触发前提明确标为“若鉴权前调用”，我方此前也已指出调用边界需要结合配对控制 Host/Protocol 验证。
- AUDIT-01A-003 至 006 为本次 Gemini 新报告提出的内容，均需逐项源码/调用边界复核；不可直接当作已确认生产漏洞。
- 本次仅归档和审计交叉核对；未修改生产源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。
