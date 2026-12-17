# U-01 第八阶段：Android/Python canonical JSON 双向验证（2026-12-17）

## 1. 验证边界

- 固定生产源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 审计分支：`audit/lan-p2p-third-party-package-20261217`。
- 仅增加审计测试、专用 workflow、触发标记和本报告；不修改生产运行时代码。
- 验证对象：Android `LanP2pProtocol.encode/decode` 与 Python `lan_p2p_core.encode_packet/decode_packet` 的真实生产实现。
- Android 执行环境：Robolectric Android API 30、34；Python 3.13.18。
- 未运行 APK assemble、未部署、未连接真机；未触发 `.github/workflows/build.yml`。

## 2. 源码核验

固定基线文件 SHA：

| 文件 | Blob SHA |
|---|---|
| `app/src/main/java/com/example/devicefinder/LanP2pProtocol.java` | `eef7d89ecad8c7ec38fef49a1863a05103362925` |
| `lan_p2p_core.py` | `b027656adec09dc84125783fd5ac9105fa62fb09` |
| `tests/test_lan_p2p_core.py` | `12234cca60bcea23aa27c0b55c6dd654f7904473` |

- Android `canonical(JSONObject)` 对对象键执行 `Collections.sort(keys)`，键和值字符串都通过 `JSONObject.quote()` 编码。
- Python `_canonical_envelope_bytes()` 使用 `json.dumps(sort_keys=True, separators=(",", ":"), ensure_ascii=False)`。
- Android API 30/34/35 对应的 `org.json.JSONStringer` 字符串转义实现将 `/` 转为 `\/`；Python 此配置保留普通 `/`。
- Java `String.compareTo` 的排序单位是 UTF-16 code unit；Python 字符串排序按 Unicode code point。对于键 U+E000 与 U+10000，Java 顺序为 U+10000、U+E000；Python 顺序为 U+E000、U+10000。
- Android 和 Python 的 packet schema 均未禁止额外扩展键，因此非 BMP 扩展键在当前协议边界内可被接受；但本次没有证据表明常规生产包会使用此类键。

## 3. 双向运行测试

审计测试文件：

- `app/src/test/java/com/example/devicefinder/LanP2pCanonicalizationAuditTest.java`
- `tests/test_u01_canonicalization_audit.py`
- `.github/workflows/u01-canonicalization-audit.yml`

### Android 端（真实生产 codec）

Robolectric 在 API 30、34 各执行三个用例；JUnit XML 明确记录 6 tests、0 failures、0 errors：

1. **ASCII 正向对照**：Python 生成的无特殊字符 chat.message 被 Android 接受；Android encode 的字节与 Python encode 字节完全相同。
2. **Slash 反向拒绝**：Python 对 body `open https://example.com/a/b` 生成的有效 HMAC 报文被 Android decoder 拒绝；Android 对相同字段生成的 JSON 使用 `https:\/\/example.com\/a\/b`，字节与 Python 不同。
3. **非 BMP 扩展键反向拒绝**：Python 生成的有效 HMAC 报文被 Android decoder 拒绝；Android 输出键顺序为 U+10000 在 U+E000 前，与 Python 相反。

### Python 端（真实生产 codec）

Python 3.13.18 对 Android 实际 codec 输出的三个文件执行：

- clean：与 Python `encode_packet` 字节完全一致，`decode_packet` 成功。
- slash：字节不一致，`decode_packet` 因 HMAC 不匹配拒绝。
- non-BMP：字节不一致，`decode_packet` 因 HMAC 不匹配拒绝。

结果：`Ran 3 tests / OK`。

## 4. GitHub Actions 证据

- **最终 Run**：[50093018882](https://github.com/shua00/rebackmyphone3/actions/runs/50093018882)
- head SHA：`4b46d278730f85bbcde2c4460f92d98da4e8c51b`
- 最终状态：`completed / success`
- 唯一 Job：`Reproduce U-01 on Android API 30/34 and Python`，所有步骤成功。
- Gradle：` :app:testDebugUnitTest --tests com.example.devicefinder.LanP2pCanonicalizationAuditTest ` 成功；只执行 unit test task，不执行 APK assemble。
- JUnit XML：`tests=6, skipped=0, failures=0, errors=0`。
- Python：`py_compile` 成功；3 个跨运行时测试全部通过。
- Artifact：[u01-canonicalization-audit-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50093018882/artifacts/17133408921)，ID `17133408921`，SHA-256 `7abdc99aa6759d05200885ea6e17ff0a9e454ef5f144803a5c8f31205ea6b937`，保留至 2026-12-31。
- Artifact 包含 Android API 30/34 的 JUnit XML、HTML 报告，以及 Android 生成的 clean/slash/nonbmp 原始 JSON 字节文件。

### 首轮校准记录

Run [50092642451](https://github.com/shua00/rebackmyphone3/actions/runs/50092642451) 失败。复核确认是测试向量生成器遗漏了协议版本字段 `v=2`，导致正向对照本身无效；该轮所有 HMAC 负向断言也不计入证据。已修正三个 Python 参考向量并在 Run 50093018882 完整重跑。首轮不作为缺陷证据，也不作为通过记录。

## 5. 结论与评级

**U-01：High，确认。**

- Slash escaping 是常见、可直接触发的互操作性缺陷：普通聊天正文只要包含 URL、路径等斜杠字符，Android 与 Python 对同一 JSON 对象生成不同 canonical bytes，进而生成不同 HMAC；双向实际 codec 测试均已复现拒绝。
- 非 BMP 扩展键排序差异也已在双向实际 codec 测试复现；其触发依赖扩展字段使用此类键，属于条件性子情形。
- 这不是单纯 wire JSON 外观差异，而是 HMAC 输入字节不一致。
- 本阶段只确认根因和行为，不设计、不实施修复。后续集中修复设计必须与其他协议兼容性问题一起审查，不能在此处单独打补丁。

## 6. 限制与未覆盖项

- Robolectric 实际执行 API 30、34；Android API 35 的 AOSP `JSONStringer` 源码具有相同 slash 转义分支，但本轮没有在 API 35 runtime 上执行测试。
- 没有进行真实 UDP socket、跨设备真机、Windows 或 Armbian 测试；本轮是两端生产 codec 的双向执行验证。
- 非 BMP 扩展键虽通过 schema 边界，但当前没有证据表明正常应用流量会构造该类扩展键。
- 未测试所有 packet type 的全部字段组合；canonicalizer 为公共编码/验签入口，已通过 chat.message 的有效协议包证明同一字节契约问题。

## 7. 隔离复核

在固定基线与审计分支逐文件比对，以下生产源码 blob SHA 完全相同：

- `LanP2pProtocol.java`：`eef7d89ecad8c7ec38fef49a1863a05103362925`
- `lan_p2p_core.py`：`b027656adec09dc84125783fd5ac9105fa62fb09`
- `chat.py`：`d76f66c22f6c279730bf5843bfc17bb5a48fa8dd`
- `rescue2.py`：`9a2b02abc64fb269cf55671d75c0fcb3c63207f3`
- `server2.py`：`a34de7b1cd28ce62858fb3b355f7296106b540ef`

`.github/workflows/build.yml` blob SHA 仍为 `5ac9a4f2d674ba87f9b2737f60aea79fb8e1fb15`，与固定基线相同；本轮没有触发该 workflow。无生产源码修改、无修复、无合并、无部署、无 APK、无真机验收。
