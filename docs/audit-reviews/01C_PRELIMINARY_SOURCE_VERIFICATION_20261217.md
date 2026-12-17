# LAN P2P 第三方审计：01C 固定基线独立初核

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计材料分支：`audit/lan-p2p-third-party-package-20261217`
- 第三方报告：`docs/audit-reports/01C_GEMINI_REPORT_RAW_20261217.md`
- 性质：我方固定基线独立初核；不构成修复授权或最终统一审计结论。
- 生产代码未修改；未合并、部署、构建 APK、安装或开展真机验收。

## 1. AUDIT-01C-F01 — Android org.json 接受顶层 JSON 后尾随数据

**初核结论：解析边界差异成立；“HMAC 绕过/阻断级”定性过重，建议列为 Medium 协议严格性问题。**

固定基线 Android decode 使用 `new JSONObject(raw)`，之后基于解析出的对象重新 canonicalize 并验 HMAC。AOSP Android 30 的 `JSONObject(String)` 构造链通过 `JSONTokener.nextValue()` 读取一个顶层值；`JSONObject(JSONTokener)` 只确认结果是 JSONObject，没有检查 tokener 是否已到 EOF。AOSP JSONTokener 文档也明确说明其解析器是 lenient，成功解析不代表输入完全符合 JSON；同时 `more()` 可检查是否还有未消费输入，但本调用链未使用。参考：
- https://android.googlesource.com/platform/prebuilts/fullsdk/sources/android-30/%2B/refs/heads/androidx-room-release/org/json/JSONObject.java
- https://android.googlesource.com/platform/prebuilts/fullsdk/sources/android-30/%2B/refs/heads/androidx-room-release/org/json/JSONTokener.java

Python `json.loads()` 对合法对象闭合后附加非空白垃圾会拒绝；Android 端可忽略尾部并对已解析对象验证 HMAC。故解析边界不对称属实。

风险定性修正：
- 追加尾部数据不会改变已认证 JSONObject 的字段；因此不能仅凭此项称为“攻击者可伪造/修改已签名消息”或 HMAC 内容绕过。
- 但它允许修改后的原始 datagram 在 Android 被接受，而 Python 拒绝，且协议边界不再是完整 UDP payload。
- AOSP JSONTokener 还接受注释、单引号、未引用 key、非标准分隔符等 lenient 语法，扩大了解析差异面。

因此这是值得修复的 fail-closed/协议一致性问题，但当前未证明有已认证字段被篡改或被应用层错误解释。建议补充严格 EOF 校验及负向测试；严重度暂列 Medium。

## 2. AUDIT-01C-F02 — 正斜杠转义差异

**初核结论：成立，High；与 01B-001 是同一根因，不是独立缺陷。**

Android `JSONObject.quote()` 经 AOSP Android 30/34 `JSONStringer.string()` 对 `/` 转义；Python `json.dumps(..., ensure_ascii=False)` 保留 `/`。两端对含 slash 字符串的 canonical bytes 不一致，导致 HMAC 双向验签失败。

这是 01B-001 的重复发现，应在统一审计台账中合并为一个根因，保留两个第三方报告编号作为来源引用，不能重复计数为两个独立缺陷。

AOSP 证据：
- Android 30： https://android.googlesource.com/platform/prebuilts/fullsdk/sources/android-30/%2B/refs/heads/androidx-room-release/org/json/JSONStringer.java
- Android 34： https://android.googlesource.com/platform/prebuilts/fullsdk/sources/%2B/88c7ff1cd72d6305ec59f97aadc2198cc2dc3592/android-34/org/json/JSONStringer.java

## 3. AUDIT-01C-F03 — U+2028/U+2029 转义差异

**初核结论：不成立；第三方报告误读 AOSP Android 转义行为。**

AOSP Android 30 `JSONStringer.string()` 对引号、反斜杠、正斜杠和 C0 控制字符分别处理；default 分支对其他大于 U+001F 的字符直接 append。U+2028/U+2029 没有单独转义分支。Android 34 对应实现相同。Python `ensure_ascii=False` 也输出这两个字符的原始 UTF-8 字节。

所以报告声称 Android 将 U+2028/U+2029 固定转成 `\\u2028` / `\\u2029`，与本项目目标 AOSP 平台实现不符。若要保留该风险，必须提供具体 OEM ROM 或目标 API 运行时的实测字节差异；不能继续标记为“已证明”。

## 4. AUDIT-01C-F04 — 未知嵌套结构与递归深度

**初核结论：缺少显式深度上限属实；StackOverflowError 触发阈值及服务影响待执行验证。**

固定基线 `LanP2pProtocol.decode()` 在 1200-byte datagram 上限内解析 JSON 后，递归调用 `validateUnicodeScalars()`、`validateCanonicalNumbers()` 和 `canonicalValue()`；未见显式最大嵌套深度参数。AOSP Android 30 JSONTokener 的 `readObject()` / `readArray()` 也通过 `nextValue()` 递归解析，未见 parser depth guard。

TrackingService 的 `handleLanRealtimePacket()` 只捕获 `Exception`，不捕获 `StackOverflowError`。外层监听线程同样以 `catch (Exception)` 处理运行异常；Error 会越过 catch，但仍执行 finally，关闭该监听 socket 并尝试按现有退避计划重启。因此潜在影响更准确地说是远程输入可触发 listener 退出/重建，是否能在 1200 字节内稳定触发以及是否可持续造成 listener churn，尚未实测。

第三方给出的“约 580 层对象嵌套、约 1180 字节”示例不成立：对象每层有 key/分隔符开销，不能按数组每层两个括号的字节数估算。应改用合法顶层 envelope 中的未知深层数组字段，按真实编码字节数构造测试，并分别在 API 21、30、34 运行。
 
**状态：高可信待验证，不列为已证实崩溃。** 最小测试需要记录：
- 实际 UDP payload 字节数；
- 最大嵌套深度；
- Android API/设备与线程栈环境；
- decode 是否抛 StackOverflowError；
- listener finally/retry 是否执行；
- 连续恶意包能否使重启/退避持续发生。

## 5. AUDIT-01C-F05 — 缺少真实 Android/Python UDP JSON envelope 双向测试

**初核结论：成立，Medium 测试治理风险；与 01B-004 同一测试缺口。**

固定基线完整 `tests/test_lan_p2p_core.py` 共 9,657 行、338 个测试方法，存在大量读取 Java 源文件并执行字符串断言的测试。全仓既有 `tests/test_lan_p2p_transfer_cross_language.py` 与共享向量覆盖的是 TCP transfer frame codec，不是 UDP v2 JSON envelope。Android test 目录没有 `LanP2pProtocolTest.java`。

该缺口与 01B-004 合并统计，不重复计为两个测试缺陷。后续应建立真正运行 Android codec（JUnit/Robolectric/Android instrumentation 任选可靠方案）与 Python codec 的双向字节级黄金测试，覆盖六种 UDP packet type、slash、Base64、中文/Emoji、U+2028/U+2029、控制字符、尾随垃圾、深层嵌套和 64-bit integer 边界。

## 6. AUDIT-01C-F06 — message_id 控制字符与其他字符串字段限制

**初核结论：校验不对称属实；影响有限，暂列 Low。**

`message_id` 在两端 schema 中要求非空字符串，但未像 peer ID 一样拒绝 C0/C1 控制字符；因此含换行符等值可通过 envelope schema 校验。其他可选字符串字段也主要受 datagram 总长度约束。

这支持“输入校验策略不一致”的事实，但不能直接推断日志注入或路径穿越已发生。需要进一步核实 message_id 在日志/路径/数据库展示的所有使用点是否转义或安全参数化。暂列 Low，建议在统一协议字段约束中评估，不作为阻断项。

## 7. 01C 发现合并表

| 第三方编号 | 第三方定性 | 我方初核 |
|---|---|---|
| 01C-F01 | 严重/阻断，尾部垃圾/HMAC 绕过 | **解析边界差异成立；HMAC 绕过定性过重，Medium** |
| 01C-F02 | High，slash canonical mismatch | **成立；与 01B-001 合并为同一根因** |
| 01C-F03 | Medium，U+2028/U+2029 mismatch | **不成立；AOSP Android 30/34 不转义这两个字符** |
| 01C-F04 | Medium，深层嵌套/StackOverflow | **无深度限制属实；可触发阈值和服务影响待实测** |
| 01C-F05 | Medium，伪跨语言测试 | **成立；与 01B-004 合并为同一测试缺口** |
| 01C-F06 | Low，message_id 控制字符 | **校验缺口成立；下游影响待核实** |

## 8. 全局关联与后续

- 01B-001 与 01C-F02：同一 canonical slash escaping 根因，合并计数。
- 01B-002 与 01C-F03：第三方对 U+2028/U+2029 的转义描述不受 AOSP Android 30/34 源码支持，统一标记为待目标 OEM 实测；当前不成立。
- 01B-004 与 01C-F05：同一 UDP JSON envelope 缺少真实跨端执行测试，合并计数。
- 01C-F01：保留为 Android lenient JSON parser 接受 trailing bytes/非标准语法的独立协议边界问题。
- 01C-F04：保留为深层嵌套输入可用资源耗尽/监听器重启的待执行验证项。
- 01C-F06：保留为低优先级字段校验一致性问题。

01C 报告本身缺第一节，归档中已明确标记；本初核不补写第三方缺失内容。未修改生产源码、未修复、未执行完整 CI、未安装 APK、未进行真机验收。
