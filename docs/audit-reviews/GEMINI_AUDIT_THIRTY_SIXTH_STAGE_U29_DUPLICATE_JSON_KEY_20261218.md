# Gemini 第三十六阶段：U-29 Android / Python 重复 JSON key 解析与 HMAC 语义核验（2026-12-18）

## 1. 结论

U-29 对应 01A-003 的重复 JSON key 双端解析主张。通过同一组签名重复键 datagram 的双向交叉测试，确认：
- Android `org.json.JSONObject` 与 Python `json.loads` 对重复 object key 均采用 **last-key-wins**；
- 两端对 JSON escape 后相同的 key（例如 `"type"` 与 `"t\\u0079pe"`）也按解码后的 key 名合并，后值覆盖前值；
- HMAC 校验针对解析后、重复键折叠后的 effective object 重新 canonicalize；
- 有效签名对应的重复键 packet 两端均接受；若改变最后生效的 body 或 auth 值而不重签，两端均以 authentication failure 拒绝。

**未发现 Android/Python 重复键解析差异，也未发现 HMAC 绕过。**重复键仍属于非规范 JSON 输入接受问题，可列为 Low / parser hardening 建议，不应计为已确认安全漏洞。

## 2. 测试设计

新增：
- `app/src/test/java/com/example/devicefinder/LanP2pProtocolDuplicateKeyAuditTest.java`
- `tests/test_u29_duplicate_json_key_audit.py`
- `.github/workflows/u29-duplicate-json-key-audit.yml`
- marker `.audit/U29_DUPLICATE_JSON_KEY_RUN`

使用固定 secret `u29-fixed-secret` 与同一 packet schema，Python 和 Android 各自生成签名包，并对 wire JSON 注入相同重复键变体：

| Fixture | 变体 | 预期 |
|---|---|---|
| duplicate-type | `type=peer.hello` 后再写 `type=chat.message` | 接受，后值生效 |
| escaped-duplicate-type | 原始 `type` 后再写 `t\\u0079pe` | 接受，解码后的重复 key 后值生效 |
| duplicate-body | `body=attacker` 后再写 `body=payload` | 接受，后值与签名语义一致 |
| duplicate-auth | 错误 auth 在前、有效 auth 在后 | 接受，后值生效 |
| tampered-body | `body=payload` 后再写 `body=tampered`，保留原签名 | 拒绝 HMAC |
| tampered-auth | 有效 auth 在前、错误 auth 在后 | 拒绝 authentication |

双向路径：
1. Python 生成签名重复键 fixtures；Android Robolectric 测试读取并 decode。
2. Android 使用 `LanP2pProtocol.encode()` 生成自己的签名包，再注入相同重复键变体；Python `decode_packet()` 读取并验证。
3. Android 测试分别在 Robolectric API30 与 API34 执行。

## 3. 执行结果

- 最终 Run：[50199807120](https://github.com/shua00/rebackmyphone3/actions/runs/50199807120)
- head SHA：`1f6ee0a0e01274f248c9d1f7bd440af753fdd180`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Gradle：`BUILD SUCCESSFUL in 54s`。
- Android：2 个 JUnit 方法在 API30/API34 各执行一次，共 **4 executions / 0 failures / 0 errors / 0 skipped**。
- Python 准备阶段：Python parser 测试通过；Android output 尚未生成的交叉检查按设计 skip。
- Python 最终阶段：**2 tests / OK**，确认 Python 自身解析与 Android 输出包解析均符合预期。
- Artifact：[u29-duplicate-json-key-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50199807120/artifacts/17182014823)，ID `17182014823`，SHA-256 `196922c593ab3f0443cc17d2824e97dacadafbe095db24c8ae56ed6e83df2f74`。

## 4. 首轮失败归因

- Run `50199274420`：workflow 准备阶段同时设置 Android output 环境变量，Python 在 Android fixtures 生成前尝试读取不存在文件。修正为准备阶段只生成 Python fixtures。
- Run `50199354716` 与 `50199426281`：Gradle 解析 Robolectric/Android 构建依赖时 Maven Central 对 `jsr305:3.0.2` 返回 HTTP 429，未形成 parser 行为失败证据。
- 最终 workflow 增加一次有界 Gradle retry 后，Run `50199807120` 完整通过。
- 所有实验均在隔离审计分支；没有触发生产 `build.yml`。

## 5. 影响评估

- 重复键不会让 Android 与 Python 对同一 raw packet 得出不同的 effective object；本次覆盖的顶层 schema key、body、auth 与 escaped-equivalent key 结果一致。
- HMAC 绑定的是最后生效的解析对象。仅插入前置冲突值不改变 effective object；改变最后生效值会导致 HMAC 失败。
- 重复键让同一语义对象存在多种 wire-level 表示，不符合严格 canonical JSON 输入习惯；未来可考虑拒绝重复键以减少 parser ambiguity，但这属于协议收紧，需兼容性评估，不应直接作为当前 HMAC bypass 修复。
- 未覆盖所有嵌套对象层级、所有 schema 字段、第三方中间代理对重复键的处理；结论限定于本阶段覆盖的 parser/runtime 与 fixtures。

## 6. 评级与生产隔离

- **评级：Low / parser hardening**；U-29 的双端差异主张未成立，不是认证绕过或 HMAC bypass。
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 未修改生产 runtime、未修复、未合并、未构建/安装 APK、未部署或真机验收。
- 下一步转入 U-30：LAN JSON codec 双端执行覆盖完整性；与 U-01 已确认的 slash escaping / non-BMP key sorting canonicalization 差异分开追踪。
