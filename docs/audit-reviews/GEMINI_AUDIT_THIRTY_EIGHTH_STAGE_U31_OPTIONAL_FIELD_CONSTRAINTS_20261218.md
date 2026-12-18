# Gemini 第三十八阶段：U-31 可选协议字段控制字符、长度与下游消费者审计（2026-12-18）

## 1. 结论

U-31 对应 01C-F06，并扩展 U-18 的 message_id control-character 观察。通过 Android/Python 双向 fixtures 与下游消费者调用链核对，确认：

1. 两端对 peer identity 与普通可选 metadata/message fields 采用不同的约束：peer_id 拒绝 ISO controls 并限制 UTF-8 长度 128 bytes；metadata fields 仅要求 string，未设置同等级长度/控制字符约束。
2. `message_id` 约束按 packet type 不一致：`chat.message`、`chat.ack`、`chat.fragment.ack` 接受 129-byte ASCII ID；`chat.fragment` 限制为 128 UTF-8 bytes。两端行为一致，不是跨端解析差异。
3. C0/C1 control characters 可出现在 `sender_peer_type`、`service_id`、`network_scope`、`display_name` 与 `message_id`；peer_id 控制字符仍会被拒绝。512-character metadata fixtures 与 129-character non-fragment message IDs 均可通过双端 codec。
4. Android FileLogger 的磁盘行编码只转义 CR/LF；C0/C1 中其他字符（包括 U+0085 NEL）原样保留。更重要的是，`FileLogger.log()` 在磁盘编码前把原始 message 直接送入 Logcat `Log.i`，并把原始行写入内存快照。生产 TrackingService 的入站消息路径确实把来自已认证 packet 的 `message_id` 插入日志。
5. Rescue2 的结构化诊断字段 `message_id` 会先转成文本，只替换 CR/LF，不剔除其余 C0/C1 controls；对应入站 ACK/message 处理会把 packet 的 message_id 传给该诊断入口。

因此本阶段确认的是**低严重度输入/日志卫生缺口与 schema 一致性建议**，不是认证绕过、协议身份混淆或消息投递绕过。CR/LF 在 Android 磁盘日志路径会被转义；未证明任何日志查看器/采集器一定把 NEL 解释为新行，也未证明 UI 因长字段发生崩溃。

## 2. 双端执行测试

新增/复用测试资产：
- `app/src/test/java/com/example/devicefinder/LanP2pProtocolOptionalFieldConstraintsAuditTest.java`
- `tests/test_u31_optional_field_constraints_audit.py`
- `.github/workflows/u31-optional-field-constraints-audit.yml`
- marker `.audit/U31_OPTIONAL_FIELD_CONSTRAINTS_RUN`

### 已验证的正向输入

- metadata：`sender_peer_type`、`service_id`、`network_scope`、`display_name` 中含 U+0001、U+001F、U+007F、U+0085；双端接受。
- `message_id`：含上述控制字符的普通消息和分片消息 ID；双端接受。
- 长度：`display_name`、`service_id`、`sender_peer_type`、`network_scope` 各 512 ASCII characters；双端接受。
- `message_id`：`chat.message`、`chat.ack`、`chat.fragment.ack` 的 129 ASCII characters；双端接受；`chat.fragment` 的 128-byte 边界接受。

### 已验证的负向输入

- `sender_peer_id` 含控制字符；
- `target_peer_id` 含控制字符；
- `sender_peer_id` 为 129 UTF-8 bytes；
- `chat.fragment.message_id` 为 129 UTF-8 bytes。

Python 生成签名 fixtures；Android production codec decode 并 re-encode；Python production decoder 再读取 Android output。测试还检查 `FileLogger.encodeLineRecord()` 会把 CR/LF 转为可见的 `\\r` / `\\n`，阻止其在磁盘日志中形成额外物理行。

## 3. 执行结果

- 最终 Run：[50201976350](https://github.com/shua00/rebackmyphone3/actions/runs/50201976350)
- head SHA：`aafcfee79d7b12ebbc84f4df954d744fcf4a14e1`
- 状态：`completed / success`；唯一 Job 的所有步骤均终态 success。
- Gradle：`BUILD SUCCESSFUL in 48s`。
- Android：3 个 JUnit 方法 × Robolectric API21/25/30/34 = **12 executions / 0 failures / 0 errors / 0 skipped**。
- Python 准备阶段：2 项测试通过；Android output 尚未生成时的交叉检查按设计 skip。
- Python 最终阶段：**3 tests / OK**，含 Android re-encoded fixtures 的字段级解码比对。
- Artifact：[u31-optional-field-constraints-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50201976350/artifacts/17184726417)，ID `17184726417`，SHA-256 `677ed9b55fe9cc2ae1a0e60c0337d84310ce95c8bbabd999b665159b05f345ad`。
- 当前 audit branch 中 U-31 Java/Python tests、workflow、Android codec、Python codec 文件与该 Run head 对应 blob 完全一致，Run 可复现当前 U-31 测试资产。

## 4. 下游消费者审计

### 4.1 Android

- `LanP2pProtocol.isValidPeerId()` 对 peer identity 拒绝 `Character.isISOControl`，并限制 UTF-8 长度 128 bytes。
- 可选 metadata fields 只校验 string 类型；本阶段 512-character 与 C0/C1 fixtures 通过。
- `chat.message`、`chat.ack`、`chat.fragment.ack` 的 message_id 只要求非空 string；`chat.fragment` 才检查 UTF-8 bytes 不超过 128。
- 入站 `message_id` 进入 TrackingService 的持久化/接收日志，例如 `P2P RX durable message=` 与 `P2P inbox SQLite commit message=`。
- `FileLogger.log()` 先将原始 msg 写入内存快照，并调用 `Log.i("DF_" + tag, msg)`；磁盘写入另走 `encodeLineRecord()`。该编码器只替换 CR 与 LF，不替换 U+0001/U+001F/U+007F/U+0085 等其他控制字符。因此磁盘物理 CR/LF 行注入已缓解，但 Logcat/内存快照和磁盘中的非 CR/LF controls 仍可能产生难读或被 Unicode-aware consumer 误解析的日志。
- 现有测试只验证 CR/LF 磁盘编码；未直接测试 Logcat/内存快照对 C0/C1 的呈现，也未测试真实日志采集器行为。

### 4.2 Python

- `rescue2.py` 的 `_diag_event()` 对 message_id 等字段做字符串化、长度截断，并只替换 CR/LF；U+0001/U+001F/U+007F/U+0085 不会被剔除。当前生产 Rescue2 中该 helper 与审计分支相同，且入站消息/ACK handler 会把 message_id 传入诊断事件。
- `chat.py` / `server2.py` 在本固定审计快照中的诊断实现与当前生产文件不同，因此本报告不把该快照下的 sink 行为外推到当前生产 CH/SV。Python codec validator 本身与当前生产 `lan_p2p_core.py` 中对应的 schema/canonicalization/HMAC 函数相同。
- 未发现这些字段被拼接进 SQL 语句；本阶段未发现 SQL injection 证据。长字段在当前 1200-byte datagram 上限内仍受总包长约束，但没有专门的 per-field display/metadata budget。

## 5. 评级与处理建议

- **评级：Low / input hygiene and diagnostic log integrity**。
- 不是跨端不一致：Java/Python 在本阶段覆盖的 controls、长度和 packet type 边界上表现一致。
- 不是认证绕过：所有正向 packet 仍需有效 HMAC；peer identity 的 controls/length gate 仍执行。
- 建议在集中修复设计阶段统一定义字段策略：peer identity、message_id、display_name、service_id、network_scope、sender_peer_type 各自的字符集与 UTF-8 byte limits；按业务兼容性决定是否拒绝控制字符或仅在 sink 端编码。
- 日志侧优先使用统一可逆 escaping/structured logging：至少覆盖全部 C0/C1、NEL、Unicode line separators；确保 Logcat、内存快照、磁盘和 Python 诊断入口使用同一安全表示。避免仅在文件写入时做 CR/LF 特判。
- 不建议在本审计阶段直接修改 runtime；先确认现存合法 peer metadata、设备名称和历史 message_id 的兼容边界，再把该项与 U-18 合并进入集中修复根因矩阵。

## 6. 当前生产分支适用性与隔离

- 当前生产分支 `feature/lan-p2p-v2-only` HEAD：`3fd17977792e273d9822a66073762afbdc2f658b`；本轮没有向生产分支写入。
- Android `LanP2pProtocol.java` audit/production blob 完全一致；Python codec 的 `_validate_packet_schema`、`encode_packet`、`decode_packet`、Unicode/canonical number/peer ID helpers 与当前生产分支逐函数文本一致。
- Android `FileLogger.log()` 与 `encodeLineRecord()` 方法在 audit/production 两侧逐方法相同；当前生产 TrackingService 仍存在将入站 message_id 写入 `P2P RX durable message=` / SQLite commit 日志的调用点。
- Rescue2 的 `_diag_event()` 在当前生产分支与 audit branch 相同；CH/SV 的 sink 不作跨分支推断。
- 生产 `.github/workflows/build.yml` 保留 `do not start this workflow` 注释；只运行 audit 专用 workflow。未修改生产 runtime、未修复、未合并、未触发生产 build、未构建/安装 APK、未部署或真机验收。

## 7. 下一步

继续 U-32；U-31 与 U-18 的 message_id controls 证据合并到统一矩阵，但保留独立字段范围、下游日志路径和严重度。等待全量发现归并后再决定是否集中实施 schema 与 logging hardening。
