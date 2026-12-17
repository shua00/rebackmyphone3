# LAN P2P 第三方审计：01B 固定基线独立初核

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计材料分支：`audit/lan-p2p-third-party-package-20261217`
- 第三方报告：`docs/audit-reports/01B_GEMINI_REPORT_RAW_20261217.md`
- 性质：我方固定基线独立初核；不是修复授权或最终跨批次审计结论。
- 生产代码未修改；未合并、部署、构建 APK、安装或开展真机验收。

## 1. AUDIT-01B-001 — JSON 正斜杠转义导致 HMAC canonical 不一致

**初核结论：成立，High。**

固定基线 Android `LanP2pProtocol.canonicalValue()` 对字符串调用 `JSONObject.quote()`；Python `_canonical_envelope_bytes()` 使用 `json.dumps(sort_keys=True, separators=(",", ":"), ensure_ascii=False)`。

AOSP Android 30 的 `JSONStringer.string()` 明确把 `/` 与引号、反斜杠一并写为反斜杠转义（`case '/': out.append('\\\\').append(c)`），见：
- https://android.googlesource.com/platform/prebuilts/fullsdk/sources/android-30/%2B/refs/heads/androidx-room-release/org/json/JSONStringer.java
- Android 34 同一实现亦包含该分支：https://android.googlesource.com/platform/prebuilts/fullsdk/sources/%2B/88c7ff1cd72d6305ec59f97aadc2198cc2dc3592/android-34/org/json/JSONStringer.java

Android 30/34 是本项目相关运行平台/目标平台范围内的实际平台实现证据。Python `json.dumps(..., ensure_ascii=False)` 不会对正斜杠做该转义。JSON 解析会把 `\/` 还原为 `/`，但接收方在验 HMAC 时重新 canonicalize，因此 Android 与 Python 对含 `/` 的键/字符串值会产生不同待签名字节。该差异是双向的。

- Android canonical：字符串 `https://a/b` 中的斜杠会被转义。
- Python canonical：相同字符串保留原始斜杠。
- 因此同一逻辑 JSON 对象的 canonical bytes 不同，HMAC 不可能匹配。

该项报告关于“含 slash 的消息/分片跨端验签失败”的核心机制得到源码支持。报告对 Base64 单分片概率的具体数值没有在本轮重新计算，不把该概率作为已核实事实。

**下一步验证要求（不改源码）：**
1. 增加/运行一个只读的 Android 平台 codec 复现实验：分别对 `/`、`</`、Base64 含 `/` 的值记录 Android 30/34 canonical 字节。
2. 用同一字段在 Python 端生成 canonical 字节，比较十六进制结果。
3. 最终修复方案必须统一跨端 canonical 规则，并增加真实 Android→Python、Python→Android 双向字节级测试；不得只增加源码字符串断言。
4. 在测试通过前，不应将跨端含 slash 消息/分片视为已兼容。

## 2. AUDIT-01B-002 — Peer ID C1 控制字符 / U+2028、U+2029 规范化差异

**初核结论：第三方报告的 C1 不对称主张不成立；U+2028/U+2029 转义差异也未获 Android 平台源码支持。**

- Python `is_valid_peer_id()` 排除 C0、DEL 与 C1。
- Android `isValidPeerId()` 调用 `Character.isISOControl()`，Java 对应 ISO control 范围覆盖 C0 与 C1；报告自身也承认这部分范围一致。
- 第三方报告转而提出 U+2028/U+2029 可能被部分 Android 版本 `JSONObject.quote()` 转义。但 AOSP Android 30 `JSONStringer.string()` 的 default 分支对所有大于 U+001F 的其他字符直接 append；U+2028/U+2029 没有单独转义分支。Android 34 代码亦相同。Python `ensure_ascii=False` 对这两个字符同样输出 UTF-8 原字符。

因此当前固定基线与相关 AOSP Android 30/34 实现不支持此项 HMAC 不一致结论。除非能提供目标设备 ROM 的不同 `org.json` 实现或可复现实测差异，否则应撤销 AUDIT-01B-002 的已证实缺陷定性。

## 3. AUDIT-01B-003 — 过期 Peer 的数据库 status 仍保留 active

**初核结论：存储状态字段确有陈旧语义；报告所称的现有服务层错误路由尚未证明。**

固定基线 `record_peer()` 的 UPSERT 在旧记录 status 为 active、收到同 endpoint 的 suspect HELLO 时：
- 不清零旧 `last_verified_at`；
- 保留旧 `lease_expires_at`；
- `status` 分支仍保留 `active`。

因此租约过期后再次收到同 endpoint 的 HELLO，数据库可以出现 `status='active'` 但 `lease_expires_at <= now` 的陈旧组合。

不过当前调用方核查结果：
- `list_known_peers()` 明确同时要求 `lease_expires_at > now` 与 `status='active'`。
- `peer_endpoint_matches()` 也作为活动端点验证入口，不把过期 lease 当作当前路径。
- `chat.py` 与 `rescue2.py` 使用 `list_known_peer_snapshot()` 构造历史 recipient identity 集合；这用于保留离线收件人 ID，不等于授予其当前路由资格。
- `server2.py` 构造当前 Android peer 设备表时同时检查 `status == 'active'` 和 `lease_expires_at > now`。

因此当前材料没有证明该陈旧状态会使现有服务向过期 endpoint 发送消息或将其作为活动 peer。它仍是数据库状态一致性/诊断语义问题，风险应从 Medium 下调为 Low/待产品语义确认；不得把它描述成已证实的错误路由。

## 4. AUDIT-01B-004 — 源码文本断言代替 Java/Python 真实跨端协议测试

**初核结论：测试治理缺口成立，Medium（测试质量风险，不是运行时缺陷）。**

固定基线完整 `tests/test_lan_p2p_core.py` 为 9,657 物理行、338 个 test 方法。本轮静态计数：
- `.read_text()` 调用：288；
- `self.assertIn()`：1,500；
- `self.assertNotIn()`：194；
- `subprocess.run/Popen()`：19；
- `javac` 调用：0；
- Java runtime 启动形式 `java -...`：0。

其中多个 Android 协议测试读取 `LanP2pProtocol.java` 源码并检查字符串/方法名；完整 Android 测试目录中没有 `LanP2pProtocolTest.java`。现有 `tests/test_lan_p2p_transfer_cross_language.py` 的真实黄金向量针对 TCP transfer frame codec，不等于 Android LAN P2P JSON envelope 的双向执行测试。

结论：第三方指出的测试盲区成立。完整测试套件并非全部是静态测试——它也包含真实 Python socket/subprocess 测试；应准确表述为“Android JSON codec 与 Python JSON codec 缺少真实双向字节级互通测试”，不能泛化成整个测试套件没有运行时测试。

## 5. AUDIT-01B-005 — 高频 ACK 路径重复执行 schema 检查

**初核结论：Low 性能优化建议成立，不是功能缺陷。**

固定基线 `record_outgoing_fragment_ack()` 和 `initialize_outgoing_fragment_progress()` 在事务前调用 `ensure_outbox_retry_schema()`；该 schema helper 会检查表结构/列并执行幂等 DDL。高频 ACK 下会重复做 schema 元数据检查。

是否值得缓存/迁移到进程初始化阶段，需结合真实 ACK 速率、SQLite 锁等待和连接开销评估。当前不建议为了静态优化而增加额外迁移状态或缓存复杂度。

## 6. 01B 初核结论表

| 第三方编号 | 第三方定性 | 我方初核 |
|---|---|---|
| AUDIT-01B-001 | High，slash canonical mismatch | **成立，High** |
| AUDIT-01B-002 | Medium，C1/U+2028/U+2029 mismatch | **不成立；AOSP Android 30/34 不支持该转义差异** |
| AUDIT-01B-003 | Medium，过期 Peer 仍 active | **陈旧 DB 状态成立；当前错误路由影响未证实，暂列 Low/语义一致性** |
| AUDIT-01B-004 | Medium，源码字符串测试盲区 | **成立，测试治理风险** |
| AUDIT-01B-005 | Low，重复 schema 检查 | **成立为性能优化建议，不是缺陷** |

## 7. 边界与后续

- 01B 的 `tests/test_lan_p2p_core.py` 上传材料是 353 行明确节选；本轮为核实测试结构而读取了固定基线完整文件，但这不改变 Gemini 当时的独立审计材料范围。
- 本轮没有对 01A 报告作推断；其原始正文当前未能从项目归档或可检索历史上下文恢复。
- 未修改生产代码，未创建修复，未执行完整 CI，也未进行设备验收。
