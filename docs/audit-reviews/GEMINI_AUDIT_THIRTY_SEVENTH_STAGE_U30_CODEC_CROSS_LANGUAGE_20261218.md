# Gemini 第三十七阶段：U-30 LAN P2P JSON codec 双向执行覆盖补齐（2026-12-18）

## 1. 结论

U-30 合并了 01B-004 与 01C-F05，原主张是缺少真实 Android/Python 双向执行测试。本阶段新增跨语言向量生成、Android decode/encode、Python decode 的闭环护栏。

**在 ASCII canonicalization 域内，六种 LAN P2P packet type 的 Android/Python 双向 wire bytes 完全一致，双方都能解码对端输出；扩展字段确实参与 HMAC，schema 负例与扩展字段篡改均被拒绝。** 因此 U-30 的主要测试治理缺口已补齐，范围限定为 Robolectric API21/25/30/34 与本阶段定义的 fixtures。

本阶段不覆盖 API35 真机，也不把 U-01 已确认的 slash escaping / non-BMP object-key sorting 字节差异当作通过；它们继续独立追踪。

## 2. 新增测试资产

- `app/src/test/java/com/example/devicefinder/LanP2pProtocolCrossLanguageAuditTest.java`
- `tests/test_u30_codec_cross_language_audit.py`
- `.github/workflows/u30-codec-cross-language-audit.yml`
- marker `.audit/U30_CODEC_CROSS_LANGUAGE_RUN`

### 双向执行路径

1. Python 使用生产 `encode_packet()` 生成六种 signed fixtures。
2. Android 生产 `LanP2pProtocol.decode()` 读取 Python 原始字节；Android 生产 `LanP2pProtocol.encode()` 再生成同一 packet。
3. 对每种 packet，测试逐字节比较 Python 与 Android 输出；Android 输出写入独立目录。
4. Python 生产 `decode_packet()` 再读取 Android 生成的字节并验证语义。
5. Android Robolectric 分别在 API21、25、30、34 执行。

### 六种 packet type

- `peer.hello`
- `peer.ack`
- `chat.message`
- `chat.ack`
- `chat.fragment`
- `chat.fragment.ack`

每种 packet 都包含同一组 ASCII common identity fields 与嵌套未知扩展 `x_audit`（object + array + boolean + integer），覆盖递归 canonicalization 和未知字段 HMAC 覆盖。

### 负向 schema/HMAC 矩阵

Python 生成 HMAC 正确但 schema 无效的签名包，Android/Python 都应拒绝：
- peer.hello 的 `challenge_only` 类型错误；
- peer.ack 的 `reply_nonce` 类型错误；
- chat.ack 的 status 非 `stored`；
- chat.fragment 的 index 超出 count；
- chat.fragment.ack 的 status 非 `received`；
- 非整数 `created_at_ms`。

另将有效包的未知扩展字段 `x_audit.k` 改值而不重签，Android/Python 均以 authentication failure 拒绝，证明 unknown extension 被纳入 HMAC。

## 3. 执行结果

- 初次完整通过 Run：[50200508294](https://github.com/shua00/rebackmyphone3/actions/runs/50200508294)，保留为首轮证据。
- **本次确认性重跑**：[50216938705](https://github.com/shua00/rebackmyphone3/actions/runs/50216938705)，head SHA `af79cbb3ff75b9e885bef7efcdd2ac7ddebba622`，`completed / success`；唯一 Job 所有步骤终态 success。
- Gradle：`BUILD SUCCESSFUL in 1m 9s`。
- Android：2 个 JUnit 方法 × Robolectric API21/25/30/34 = **8 executions / 0 failures / 0 errors / 0 skipped**。JUnit XML 明确记录 `tests=8, failures=0, errors=0, skipped=0`。
- Python 准备阶段：Python parser/schema 矩阵通过；Android 输出尚未生成时的 cross-check 按设计 skip。
- Python 最终阶段：**2 tests / OK**，包括六种 Python 自测、Android 输出逐字节相等和 Android 输出经 Python production decoder 解码。
- 本次 Artifact：[u30-codec-cross-language-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50216938705/artifacts/17191437907)，ID `17191437907`，SHA-256 `61b49424de2f1db08bd68d2e5eff5b9b89714341f6d7f87143faf7baf84fed4a`。

### 当前生产分支适用性复核（2026-12-18 确认性重跑后）

- 当前生产分支 `feature/lan-p2p-v2-only` HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`；本轮没有向生产分支写入任何内容。
- Android `LanP2pProtocol.java` 在 audit branch 与当前生产分支的 Git blob 完全一致（`eef7d89ecad8c7ec38fef49a1863a05103362925`）。
- Python `lan_p2p_core.py` 整体 blob 不同，因此不能把整文件哈希宣称为相同；但 U-30 实际调用的 `_canonical_envelope_bytes`、`_validate_packet_schema`、`encode_packet`、`decode_packet`，以及它们使用的 `_validate_unicode_scalars`、`_validate_canonical_numbers`、`_validate_peer_id_fields`、`_require_packet_integer`、`_require_packet_string`、`_envelope_key`，逐函数文本与当前生产分支完全一致。故本轮 codec 结论可适用于这些生产 codec 代码路径；不能外推到该 Python 文件其他不同部分。
- 生产 `.github/workflows/build.yml` 内容仍含明确的 `do not start this workflow` 注释；本轮只触发 audit branch 的 U-30 专用 workflow，没有触发生产 build workflow。

## 4. 证据边界

- **已证明**：六种 ASCII packet fixtures 的 Android/Python 双向 byte equality；对端 decode 成功；nested unknown extension 被签名覆盖；六类 schema/HMAC negative cases 在两端拒绝。
- **未证明**：U-01 slash escaping 与 non-BMP key ordering 已知差异的修复。它们不属于本阶段正向 byte-equality fixtures，仍是独立 canonicalization 缺陷。
- **未覆盖**：Android API35 Robolectric/真机；实际 UDP socket、Wi-Fi/hotspot/VPN 多路径；第三方 JSON parser/代理；全部可选字段组合和超大边界。
- **不等同**：本阶段是生产 codec 类的真实双向字节/HMAC执行，不是设备间网络集成测试或 OEM 现场验收。

## 5. 评级与后续

- U-30：测试治理缺口在六种 packet type 与 API21/25/30/34 范围内关闭；不属于运行时漏洞。
- U-01：slash escaping 与非 BMP key ordering 仍保留独立协议字节差异，不能因 U-30 harness 成功而关闭。
- API35 目标设备需后续现场验证或在受支持的 Robolectric 版本升级后补测。
- 固定审计源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。未修改生产 runtime、未修复、未合并、未构建/安装 APK、未部署或真机验收。
- 下一项：U-31 可选协议字段控制字符/长度约束；逐字段比较 Java/Python validator 与日志/UI consumers，避免把 schema hardening 直接夸大为 auth bypass。
