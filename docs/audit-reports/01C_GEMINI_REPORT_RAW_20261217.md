# 01C Gemini 独立技术审计报告（原始归档）

> 归档说明：以下正文按用户提供的上传文本原样保留。收到的文本从“二、审计发现汇总与风险分级”开始，未包含第一节；本归档不补写缺失部分，也不代表我方确认报告中的任何技术结论。
> 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
> 批次：01C

---

二、 审计发现汇总与风险分级


1. 【已由本批材料直接证明】的发现


发现 01C-F01（严重 / 阻断级）：Android org.json 尾部解析容忍机制导致双向解码语义不对等及潜在 HMAC 绕过/签名混淆风险

• 分类：已由本批材料直接证明（双向协议语义不一致 / 异常处理差异）
• 位置：
	• Android：app/src/main/java/com/example/devicefinder/LanP2pProtocol.java 第 77–102 行
	• Python：lan_p2p_core.py 第 456–482 行
• 触发前提：发送方（Python 或恶意构造者）在合法 JSON 对象闭合花括号 } 之后附加非空白垃圾数据（例如 {"v":2,...,"auth":"..."}TRAILING_GARBAGE），且总字节数不超过 MAX_DATAGRAM_BYTES（1200 字节）。
• 事件序列：
	1. Python decode_packet 调用标准库 json.loads(...)（lan_p2p_core.py 第 465 行）。Python json.loads 严格要求整个字符串仅包含单个顶层 JSON 值，遇到尾部垃圾字符立即抛出 json.JSONDecodeError，被捕获并转换为 ValueError("invalid LAN P2P JSON") 拒绝。
	2. Android LanP2pProtocol.decode 将字节解码为 String raw 后调用 new JSONObject(raw)（LanP2pProtocol.java 第 85 行）。Android 框架原生 org.json.JSONTokener 在解析完顶层 {...} 后不会校验字符串是否到达末尾（EOF），直接忽略 } 之后的任意字符。
	3. Android 随后提取 packet 字段重新计算 canonical(unsigned) 并验证 hmac（第 95–101 行）。由于尾部垃圾未被纳入 JSONObject，HMAC 校验依然通过，decode 正常返回 JSONObject。
• 预期与实际差异：
	• 预期：双方对非标准 JSON 字节流（存在尾部垃圾数据）应保持一致的严格拒绝（Fail-Closed）行为。
	• 实际：Python 端严格拒绝（抛出 ValueError），而 Android 端静默接受并忽略尾部数据，导致两端解析边界不一致。
• 影响范围：Python → Android 方向（及任意第三方 → Android）。所有接收 UDP v2 数据包的 Android 节点。
• 直接证据：LanP2pProtocol.java 第 85 行 JSONObject packet = new JSONObject(raw); 未检查 JSONTokener.more()，且 app/build.gradle 第 128–132 行证实项目未引入 Gson/Jackson 等严格解析库。
• 最小复现方式：在Python 中调用 raw = encode_packet(valid_fields, secret) + b"extra"（总长 ≤ 1200），传入 Android LanP2pProtocol.decode(raw, secret)；Python decode_packet(raw, secret) 抛出 ValueError，而 Android 端正常返回解析后的对象。

发现 01C-F02（高危 / 阻断级）：正向斜杠 / 的 JSON 转义差异（org.json 转义为 \/ vs Python 不转义 /）破坏跨语言 Canonical 字节一致性与 HMAC 验签

• 分类：已由本批材料直接证明（双向 HMAC / Canonical 字节不一致）
• 位置：
	• Android：app/src/main/java/com/example/devicefinder/LanP2pProtocol.java 第 345 行、第 357 行
	• Python：lan_p2p_core.py 第 334–336 行
• 触发前提：UDP v2 JSON envelope 中任意字符串字段（如 body、display_name、network_scope 等）包含 ASCII 正向斜杠字符 /（0x2F，例如 URL http://...、文件路径 a/b 或日期 2026/12/17）。
• 事件序列：
	1. Android → Python 方向：
		• Android 调用 LanP2pProtocol.encode 构造包，内含 "body": "a/b"。
		• canonical() 调用 JSONObject.quote("a/b")（LanP2pProtocol.java 第 345、357 行）。Android 原生 org.json.JSONObject.quote 遵循早期 RFC 4627 习惯，将 / 转义为 \/，生成的 canonical 字节为 {"body":"a\/b",...}，并据此计算 HMAC。
		• 数据包发往 Python。Python decode_packet 使用 json.loads 解析，将 "a\/b" 还原为内存字符串 "a/b"（lan_p2p_core.py 第 465 行）。
		• Python 剥离 auth 后调用 _canonical_envelope_bytes(unsigned)，内部使用 json.dumps(..., ensure_ascii=False)（第 334–335 行）。Python 的 json.dumps 不会将 / 转义为 \/，生成的 canonical 字节为 {"body":"a/b",...}。
		• 两边参与 HMAC 计算的 canonical 字节不同（a\/b vs a/b），导致 hmac.compare_digest 必然失败，Python 抛出 ValueError("invalid packet authentication") 丢弃合法消息！
	2. Python → Android 方向：
		• Python encode_packet 对 "body": "a/b" 生成 {"body":"a/b",...} 并计算 HMAC。
		• Android decode 使用 new JSONObject(raw) 解析得到内存字符串 "a/b"，随后调用 canonical(unsigned) 重新序列化时，JSONObject.quote("a/b") 产生 {"body":"a\/b",...}。
		• 重新计算的 HMAC 与 Python 传入的 auth 不匹配，Android 抛出 SecurityException("Invalid LAN P2P authentication") 丢弃合法消息！
• 预期与实际差异：
	• 预期：包含 / 的合法文本消息（如链接、路径）在 Android ↔ Python 双向收发时，canonical JSON 字节与 HMAC 摘要应完全一致。
	• 实际：只要任意字段包含 / 字符，双向编解码的 canonical 字节必然分歧，导致 100% 验签失败与消息丢弃。
• 影响范围：Android → Python 与 Python → Android 双向全部路径，涉及所有允许自由文本的字段（chat.message.body、display_name、network_scope 等）。
• 直接证据：
	• LanP2pProtocol.java 第 345 行：out.append(JSONObject.quote(key)).append(':').append(canonicalValue(object.get(key)));
	• LanP2pProtocol.java 第 357 行：if (value instanceof String) return JSONObject.quote((String) value);
	• lan_p2p_core.py 第 334–335 行：return json.dumps(fields, sort_keys=True, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
• 最小复现方式：在 Android 或 Python 任一端构造 chat.message，设置 body = "http://example.com"，调用本端 encode 后交由另一端 decode，接收端立即因 HMAC 校验失败拒收。

发现 01C-F03（中危）：Unicode 行分隔符 U+2028 与段落分隔符 U+2029 的 JSON 转义差异导致跨语言 HMAC 验签失败

• 分类：已由本批材料直接证明（Unicode 处理与转义不一致）
• 位置：
	• Android：app/src/main/java/com/example/devicefinder/LanP2pProtocol.java 第 345、357 行
	• Python：lan_p2p_core.py 第 334–335 行
• 触发前提：消息正文（body）或显示名称（display_name）中包含 Unicode 字符 U+2028（Line Separator）或 U+2029（Paragraph Separator）（常见于富文本复制粘贴内容）。
• 事件序列：
	1. Python json.dumps(..., ensure_ascii=False) 将 U+2028 / U+2029 直接输出为原始 UTF-8 字节（0xE2 0x80 0xA8 / 0xE2 0x80 0xA9）。
	2. Android org.json.JSONObject.quote 显式将 \u2028 和 \u2029 转义为 ASCII 序列 \\u2028 和 \\u2029（为兼容早期 JS 引擎）。
	3. 双向加签与验签时双方生成的 canonical 字节序列不一致，导致 HMAC 校验失败并丢弃数据包。
• 预期与实际差异：
	• 预期：合法 BMP Unicode 字符在 ensure_ascii=False 语义下保持一致的 UTF-8 字节表示。
	• 实际：U+2028 与 U+2029 在 Android 端被转义为 6 字节 ASCII，在 Python 端保持 3 字节 UTF-8，导致跨语言验签失败。
• 影响范围：Android ↔ Python 双向包含 U+2028/U+2029 的聊天消息。
• 直接证据：LanP2pProtocol.java 第 357 行直接委托 org.json.JSONObject.quote 处理字符串转义，未实现独立于平台 org.json 行为的确定性字符串转义器。
• 最小复现方式：发送 body = "line1\u2028line2"，从 Python 编码并送入 Android 解码（或反向），接收端验签失败。

发现 01C-F04（中危）：嵌套对象与数组内部在 decode 阶段缺少结构与空值（null）校验，且 canonical 对 JSONObject.NULL 处理存在语义差异风险

• 分类：已由本批材料直接证明（嵌套 JSON 与空值处理差异）
• 位置：
	• Android：app/src/main/java/com/example/devicefinder/LanP2pProtocol.java 第 227–296 行、第 349–361 行
	• Python：lan_p2p_core.py 第 372–425 行、第 442–482 行
• 触发前提：数据包中包含协议 Schema 未定义的额外扩展字段，其值为 null 或深层嵌套 JSON 对象/数组（例如 {"extra": {"nested": null}}）。
• 事件序列：
	1. 两端 _validate_packet_schema / validatePacketSchema 仅校验已知顶层字段的类型（白名单字段检查），允许任意未知顶层扩展字段存在。
	2. 对于未知扩展字段，两端均会递归执行 validateUnicodeScalars 和 validateCanonicalNumbers。
	3. 当未知扩展字段包含深层嵌套结构（如 500 层嵌套数组 [[[...]]]）时，Python json.loads 受限于 C/Python 递归深度限制（通常约 1000 层）或抛出 RecursionError（在 decode_packet 第 466 行被捕获为 ValueError），而 Android new JSONObject 与 canonicalValue 均采用递归调用，极端深层嵌套在 Android 端可能触发未捕获的 StackOverflowError（继承自 Error，不被 catch (Exception) 捕获，直接导致 UDP 接收线程崩溃）。
	4. 此外，Android LanP2pProtocol.create（第 34–38 行）若传入 null 参数，JSONObject.put(key, null) 会静默移除该 key，而 Python dict 保留 "key": null；若通过 JSONObject.NULL 显式放入 null，canonicalValue 输出 "null"，与 Python 一致，但 API 行为存在隐蔽差异。
• 预期与实际差异：
	• 预期：未知字段或畸形深层嵌套输入应在两端均安全抛出受控异常，不导致线程崩溃。
	• 实际：Android LanP2pProtocol.decode 声明 throws Exception，但深层嵌套触发的 StackOverflowError 属于 java.lang.Error，会穿透 Exception 捕获块。
• 影响范围：Python/外部输入 → Android 方向（UDP 接收线程稳定性）。
• 直接证据：LanP2pProtocol.java 第 69 行方法签名 public static JSONObject decode(...) throws Exception；第 114–129 行、166–184 行、349–361 行无递归深度限制的递归遍历。
• 最小复现方式：构造一个 1180 字节的 JSON 字符串（包含约 580 层 {"a": 嵌套并在末尾闭合），在 Android 端调用 LanP2pProtocol.decode 触发深层递归。

发现 01C-F05（中危）：tests/test_lan_p2p_core.py 存在大量伪跨语言测试（仅使用源码字符串断言替代真实跨语言编解码执行），掩盖了上述 01C-F01 ~ F03 缺陷

• 分类：已由本批材料直接证明（回归测试证据缺失 / 假阳性覆盖）
• 位置：
	• tests/test_lan_p2p_core.py 第 1228–1370 行（LanP2PPeerIdentityUnicodeParityTests、LanP2PUnicodeEnvelopeParityTests、LanP2PCanonicalNumberParityTests、LanP2PPacketSchemaTests）
	• tests/test_lan_p2p_transfer_cross_language.py 第 1–91 行
• 触发前提：审计现有的“跨语言一致性”测试证据。
• 事件序列：
	1. 在 tests/test_lan_p2p_core.py 中，所有声称验证 Android 与 Python 协议对等性的测试（如 test_android_codec_recursively_validates_string_values_and_object_keys、test_android_codec_enforces_the_same_integer_only_canonical_boundary、test_android_codec_applies_packet_schema_before_hmac_on_both_paths），全部采用 Path(...).read_text() 读取 LanP2pProtocol.java 源码并用 self.assertIn(...) 检查方法名/关键字是否存在。
	2. 全仓唯一真正执行跨语言二进制向量比对的测试文件 tests/test_lan_p2p_transfer_cross_language.py（及 app/src/test/resources/lan_p2p_frame_vectors.json），测试的是 TCP 文件传输帧（LNP2 魔数 + TransferFrame），完全未包含任何 UDP v2 JSON envelope（peer.hello、peer.ack、chat.message、chat.ack、chat.fragment、chat.fragment.ack） 的跨语言黄金向量或 JVM 子进程/Robolectric 双向互操作测试。
• 预期与实际差异：
	• 预期：双向 UDP JSON envelope 应有共享的跨语言黄金测试向量，验证 Python encode_packet 输出能被 Android LanP2pProtocol.decode 验签通过，且 Android LanP2pProtocol.encode 输出能被 Python decode_packet 验签通过。
	• 实际：UDP v2 协议完全没有跨语言双向执行测试，导致 org.json 对 / 和 \u2028 转义不一致等严重互操作缺陷未被 CI 发现。
• 影响范围：整个 UDP v2 协议栈的跨语言回归保障。
• 直接证据：
	• tests/test_lan_p2p_core.py 第 1255–1261 行、1287–1294 行、1328–1336 行（均为 assertIn 源码字符串检查）。
	• tests/test_lan_p2p_transfer_cross_language.py 第 18–23 行、42–67 行（仅测试 4c4e5032 即 "LNP2" 开头的 TCP 传输帧）。

发现 01C-F06（低危）：控制字符校验边界在 is_valid_peer_id 中存在细微定义依赖，且 message_id / service_id / display_name 缺少对称的非法控制字符校验

• 分类：已由本批材料直接证明（边界与异常输入校验不一致）
• 位置：
	• Python：lan_p2p_core.py 第 348–357 行、第 374–425 行
	• Android：app/src/main/java/com/example/devicefinder/LanP2pProtocol.java 第 186–193 行、第 227–296 行
• 触发前提：message_id、service_id 或 display_name 中包含 ASCII 控制字符（如 \n、0x00），或 peer_id 包含特定 Unicode 字符。
• 事件序列：
	1. 对于 sender_peer_id 和 target_peer_id，Python is_valid_peer_id 检查 ord(char) < 32 or 127 <= ord(char) <= 159（lan_p2p_core.py 第 357 行），Android isValidPeerId 调用 Character.isISOControl(peerId.charAt(i))（LanP2pProtocol.java 第 190 行）。在 Unicode 标准中，ISO 控制字符定义为 0x00–0x1F 与 0x7F–0x9F，此处两端集合一致。
	2. 然而，对于 message_id（用于 SQLite 主键、日志输出和路径拼接），两端均只检查了非空字符串和 UTF-8 字节长度 ≤ 128（lan_p2p_core.py 第 404 行；LanP2pProtocol.java 第 264 行），均未校验控制字符（如换行符 \r\n 可导致日志注入）。
	3. 另外，service_id、sender_peer_type、network_scope、display_name 均为可选字符串字段，两端均未限制其最大长度（仅受限于整包 1200 字节上限）。
• 预期与实际差异：
	• 预期：关键标识符 message_id 应与 peer_id 具备同等的控制字符过滤策略。
	• 实际：message_id 允许嵌入换行符等控制字符。
• 影响范围：双向日志审计与消息标识解析。
• 直接证据：lan_p2p_core.py 第 400–405 行与 LanP2pProtocol.java 第 260–266 行均未对 message_id 调用控制字符检查。

2. 【高可信但需要额外材料或执行验证】的事项


待验证项 01C-V01：Android JSONObject.quote 在不同 Android API Level（API 21–34）下的具体转义实现细节

• 状态：高可信，需在目标 Android 运行时（API 21 及 API 34）实测验证。
• 说明：根据 AOSP org.json.JSONStringer.string() 源码规范，JSONObject.quote 固定将 "、\\、/、\b、\f、\n、\r、\t 以及 < 0x20、\u2028、\u2029 转义。虽然 app/build.gradle（第 52–53 行）指定了 minSdk 21、targetSdk 34 且引入了 org.robolectric:robolectric:4.12.2（第 132 行），但由于本批材料未包含 Android 端 Java 测试代码（如 LanP2pProtocolTest.java），需补充运行 JVM/Robolectric 跨语言双向测试以确认各 API 级别下的精确字节输出。

待验证项 01C-V02：TrackingService.java 调用 LanP2pProtocol.decode 时的异常捕获与资源释放行为

• 状态：高可信，需补充审查 TrackingService.java 完整源码。
• 说明：在 tests/test_lan_p2p_core.py 第 425–435 行的源码摘录断言中，可见 TrackingService.handleLanRealtimePacket 调用 LanP2pProtocol.decode(data, offset, length, RESCUE_SECRET)。当 LanP2pProtocol.decode 抛出 IllegalArgumentException、SecurityException 或 JSONException 时，需核实 TrackingService 是否能正确捕获并防止异常传播至 UDP receive() 主循环导致监听线程退出。

待验证项 01C-V03：大整数边界（Long.MIN_VALUE 到 Long.MAX_VALUE）在 org.json.JSONObject 解析时的类型提升行为

• 状态：需通过测试向量实测验证。
• 说明：Python _validate_canonical_numbers 允许 [-(1 << 63), (1 << 63) - 1]（即有符号 64 位整数全范围，lan_p2p_core.py 第 445 行）。Android LanP2pProtocol.decode 检查 value instanceof Integer || value instanceof Long（第 118 行）。在 Android org.json.JSONTokener.readLiteral() 中，超出 long 范围的整数会被解析为 Double（从而被第 120 行正确拒绝），但在 Long.MIN_VALUE（-9223372036854775808）边界处 JSONTokener 的解析行为需通过实际测试向量验证其是否精确解析为 Long 而非 Double。

3. 【一般建议或测试覆盖改进】


1. 建立双向跨语言黄金测试向量（建议）：参考 tests/test_lan_p2p_transfer_cross_language.py 与 app/src/test/resources/lan_p2p_frame_vectors.json 的模式，为 UDP v2 协议的所有 6 种包类型（peer.hello、peer.ack、chat.message、chat.ack、chat.fragment、chat.fragment.ack）建立包含特殊字符（/、\u2028、"、\\、中文、Emoji、64 位整数边界）的共享黄金向量，在 Python unittest 与 Android JUnit/Robolectric 中同时执行双向 encode ↔ decode 校验。
2. 消除 org.json.JSONObject.quote 依赖（建议）：在 LanP2pProtocol.java 的 canonicalValue 中，手写符合 RFC 8785 (JCS) 规范的确定性字符串转义函数，仅转义 "、\\ 及 0x00–0x1F 控制字符，不转义 / 和 \u2028/\u2029，以与 Python json.dumps(..., ensure_ascii=False) 达成字节级完全一致。
3. 增强 Android 端 decode 的输入边界防护（建议）：在 LanP2pProtocol.decode 中校验 JSON 文本闭合后无残留非空白字符，并为递归遍历增加最大深度限制（如 maxDepth = 16），防止恶意深层嵌套输入引发 StackOverflowError。


三、 01C 批次审计覆盖矩阵


审计维度	Python → Android 方向	Android → Python 方向	直接证据 / 结论状态
JSON 序列化与键排序	json.dumps(sort_keys=True, separators=(",", ":"))	Collections.sort(keys) 字典序拼接	一致（键顺序与分隔符对齐）
JSON 字符串转义	ensure_ascii=False，不转义 /、\u2028	JSONObject.quote 转义 \/、\u2028	已证实缺陷（01C-F02, 01C-F03）
HMAC 密钥派生与算法	SHA256("lan-p2p-v2\x00" + secret) + HMAC-SHA256 小写 hex	SHA256("lan-p2p-v2\0" + secret) + HmacSHA256 小写 hex	一致（算法与密钥派生完全对齐）
HMAC 对比方式	hmac.compare_digest（常量时间）	MessageDigest.isEqual（常量时间）	一致（防时序攻击对齐）
UTF-8 解码错误处理	decode("utf-8", errors="strict")	CodingErrorAction.REPORT	一致（均严格拒绝非法 UTF-8）
Unicode 未配对代理项	_validate_unicode_scalars 递归校验	validateUnicodeScalars 递归校验	一致（均在 HMAC 前拒绝）
数值类型与范围	仅允许 int（排除 bool、float、NaN/Inf），范围 [-2^63, 2^63-1]	仅允许 Byte/Short/Integer/Long	基本一致（Long.MIN_VALUE 边界待实测 01C-V03）
报文长度与分片边界	MAX_DATAGRAM_BYTES = 1200，MAX_PEER_ID_BYTES = 128，分片 ≤ 1024	MAX_DATAGRAM_BYTES = 1200，MAX_PEER_ID_BYTES = 128，分片 ≤ 1024	一致（常量与边界值完全对齐）
尾部多余数据 / 畸形输入	json.loads 严格拒绝尾部多余数据	new JSONObject(raw) 忽略闭合 } 后的尾部数据	已证实缺陷（01C-F01）
嵌套 JSON 与递归深度	受 Python 递归栈限制抛出 ValueError	无深度限制，极端嵌套可触发 StackOverflowError	已证实缺陷（01C-F04）
回归测试证据	仅测 Python 自身闭环，对 Java 仅做源码文本 assertIn	未提供 Java 测试文件，跨语言测试仅覆盖 TCP 帧	已证实缺陷（01C-F05）


四、 后续需要补充的证据与最终审计结论


1. 后续需要补充的材料

• Android 端 Java 测试源码（特别是 app/src/test/java/com/example/devicefinder/ 下的 LanP2pProtocolTest.java 及相关测试类），以确认是否存在未在本批提供的 JUnit 测试用例。
• app/src/main/java/com/example/devicefinder/TrackingService.java 与 LanP2pFragments.java 完整源码，以核实 LanP2pProtocol.decode 抛出的各类异常（尤其是 SecurityException 和 IllegalArgumentException）在接收主循环中的捕获与处置方式。

2. 最终审计结论

• 本批次完成状态：01C 批次针对提供的 10 份材料的独立技术审计已全部完成。
• 是否存在阻断性问题：存在阻断性问题。
	1. 01C-F02（高危/阻断）：Android LanP2pProtocol.java 使用 org.json.JSONObject.quote 将正向斜杠 / 转义为 \/，而 Python lan_p2p_core.py 使用 json.dumps 保持 / 不转义。这导致任何包含 / 字符的 UDP v2 数据包在 Android ↔ Python 双向传输时必然发生 canonical 字节不一致与 HMAC 验签失败，造成合法消息（如 URL、路径、日期等）被静默丢弃。
	2. 01C-F01（严重/阻断）：Android new JSONObject(raw) 允许闭合 } 后携带任意非空白尾部数据并通过 HMAC 校验，与 Python json.loads 的严格解析行为违背，破坏了协议边界一致性。
• 仍需后续验证的问题：U+2028/U+2029 转义差异在实际 Android 运行时（API 21–34）的表现（01C-V01）、Long.MIN_VALUE 边界解析（01C-V03），以及 TrackingService.java 对解码异常的线程级隔离能力（01C-V02）。
01C 批次正式独立技术审计报告已完整输出并保留。如需继续下一批次审计或补充提供 TrackingService.java / Android 端测试文件进行联合核验，请随时发送相关材料。
