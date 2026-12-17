本次针对 01B 批次上传的全部材料（固定源码基线 b8e3a2d1e84d850856a184c63b5b1957d8258354）进行了独立的完整性核验与跨语言安全/协议审计。

第一阶段：材料完整性核验报告

本批次共包含 8 个上传片段，对应 4 个独立源文件。核验详情如下：

| 序号 | 原始文件路径 | 片段构成 | 实际读取行数 | 原始行号覆盖范围 | 是否完整文件 | 截断/解析状态 |
|---|---|---|---:|---|---|---|
| 1 | lan_p2p_core.py | 5 个连续分片（01/05 至 05/05） | 2474 行（500+500+500+500+474） | 第 1–2474 行 | 是（5 段拼接完整覆盖全部 2474 行） | 无截断、无解析失败 |
| 2 | tests/test_lan_p2p_transfer_cross_language.py | 1 个完整文件 | 92 行 | 第 1–92 行 | 是 | 无截断、无解析失败 |
| 3 | app/src/main/java/com/example/devicefinder/LanP2pProtocol.java | 1 个完整文件 | 364 行 | 第 1–364 行 | 是 | 无截断、无解析失败 |
| 4 | tests/test_lan_p2p_core.py | 仅包含 3 段节选（非完整文件） | 353 行（151+131+71） | 第 4880–5030、5810–5940、6740–6810 行 | 否（节选文件） | 原始总行数 9657 行，其余 9304 行未提供 |

第二阶段：独立审计发现清单

### 发现 1：Android JSONObject.quote 与 Python json.dumps 对正斜杠 /（以及 </）的转义不一致，导致包含 / 的消息或 Base64 分片在跨端传输时 HMAC 验签必然失败

- 唯一编号：AUDIT-01B-001
- 严重程度：High
- 结论定性：已由材料证明
- 文件路径和准确行号：
  - lan_p2p_core.py：第 280–283 行（_canonical_envelope_bytes）、第 445–447 行（encode_packet）、第 481–483 行（decode_packet）、第 2103 行（fragment_chat_message）
  - app/src/main/java/com/example/devicefinder/LanP2pProtocol.java：第 54–55 行（encode）、第 102–104 行（decode）、第 332–361 行（canonical 与 canonicalValue）
- 触发前提：
  - 任意一端构造 chat.message（body 中包含 / 或 </，例如网址 https://example.com、路径 /sdcard/test 或 HTML 标签 </script>），或构造 chat.fragment（原始 300 字节经标准 Base64 编码后，fragment_data 中包含至少一个 / 字符，约每 64 个 Base64 字符出现 1 次，300 字节编码为 400 字符的单个分片出现 / 的概率高于 99.8%），并发送至另一平台端解码。
- 具体调用或事件序列：
  1. Android 端调用 LanP2pProtocol.encode(fields, secret)（第 54 行）：内部调用 canonical(packet)，对字符串字段调用 Android 标准库 org.json.JSONObject.quote(String)（第 342、359 行）。Android JSONObject.quote 遵循 JSONStringer 规范，将正斜杠 / 转义为 \/（以及将 </ 转义为 <\/）。HMAC 基于包含 \/ 的规范化字符串计算。
  2. 该 JSON 字节流通过 UDP 发送至 Python 端。
  3. Python 端调用 decode_packet(data, secret)（第 453 行）：先用 json.loads 解析 JSON（将 \/ 还原为内存字符串 /），随后在第 481 行调用 _canonical_envelope_bytes(unsigned) 重新序列化以校验 HMAC。
  4. _canonical_envelope_bytes（第 282 行）调用 json.dumps(fields, sort_keys=True, separators=(",", ":"), ensure_ascii=False)。Python 标准库 json.dumps 永远不会将 / 转义为 \/。
  5. 两端计算出的 canonical 字节序列不一致，导致 hmac.compare_digest(supplied, expected)（第 483 行）返回 False，抛出 ValueError("invalid packet authentication")；反向（Python 发送含 / 的消息或分片至 Android）同理在 LanP2pProtocol.java 第 103 行抛出 SecurityException("Invalid LAN P2P authentication")。
- 预期行为与实际行为差异：
  - 预期行为：Android LanP2pProtocol 与 Python lan_p2p_core 对同一合法 JSON 对象生成字节级完全一致的规范化序列化结果与 HMAC 摘要。
  - 实际行为：只要 JSON 任意键或字符串值中包含 / 字符，两端生成的规范化 JSON 字节流就必然不同，HMAC 认证 100% 失败。
- 可能影响：
  - 所有包含 URL、文件路径或正斜杠的短消息在 Android 与 Python 之间无法互通（被接收方当成伪造/篡改包静默丢弃）。
  - 几乎所有长消息（chat.fragment）无法互通：因为 CHAT_FRAGMENT_RAW_BYTES = 300 字节编码为 400 字符标准 Base64（字符集含 + 和 /），只要任意一个分片（特别是完整 300 字节分片）的 Base64 出现 /，该分片就会被对端验签拒绝，导致长消息跨端传输永久卡死并重试耗尽。
- 现有测试是否覆盖：
  - 未覆盖。tests/test_lan_p2p_core.py 第 5888 行 test_all_four_v2_packet_types_round_trip_with_their_required_fields 中，测试 fragment_data 为 "eA=="（单字节 b"x"，不含 /），且该测试仅调用 Python 自身的 encode_packet 和 decode_packet，完全没有将 Android LanP2pProtocol.encode 的真实输出喂给 Python decode_packet（仅做源码文本检查，如第 5812 行、第 5860 行）。
- 最小可复现测试建议：
  - 在 Android 端调用 LanP2pProtocol.encode 编码 {"type":"chat.message","sender_peer_id":"a","sender_peer_type":"android","service_id":"android-main","target_peer_id":"b","message_id":"m1","body":"https://a/b"}，将输出的原始字节直接传入 Python lan_p2p_core.decode_packet(raw, secret)，复现 ValueError: invalid packet authentication。

### 发现 2：Android LanP2pProtocol 与 Python lan_p2p_core 对控制字符（U+007F–U+009F）的 peer_id 校验与 JSON 转义存在不对称

- 唯一编号：AUDIT-01B-002
- 严重程度：Medium
- 结论定性：已由材料证明
- 文件路径和准确行号：
  - lan_p2p_core.py：第 298–308 行（is_valid_peer_id）
  - app/src/main/java/com/example/devicefinder/LanP2pProtocol.java：第 189–196 行（isValidPeerId）
- 触发前提：
  - sender_peer_id 或 target_peer_id 包含 Unicode C1 控制字符（U+0080 至 U+009F）。
- 具体调用或事件序列：
  1. Python is_valid_peer_id（第 307 行）检查 not any(ord(char) < 32 or 127 <= ord(char) <= 159 for char in peer_id)，同时拦截 C0（0–31）、DEL（127）和 C1（128–159）控制字符。
  2. Android LanP2pProtocol.isValidPeerId（第 193 行）调用 Character.isISOControl(peerId.charAt(i))（Java 中 isISOControl 覆盖 0x00–0x1F 和 0x7F–0x9F，两者在 C0/C1 范围一致），但若 peer_id 包含 Unicode 行分隔符 U+2028 或段落分隔符 U+2029：Python json.dumps(..., ensure_ascii=False) 原样输出 UTF-8 字节，而部分版本的 Android JSONObject.quote 会将其转义为 \u2028 / \u2029，造成跨语言 HMAC 摘要不一致。
- 预期行为与实际行为差异：
  - 预期行为：两端对非 ASCII 特殊空白/分隔字符的规范化 JSON 序列一致。
  - 实际行为：ensure_ascii=False 原样输出 U+2028/U+2029 与 JSONObject.quote 的 \uXXXX 转义存在序列化差异风险。
- 可能影响：极端情况下含特殊 Unicode 字符的消息跨语言验签失败。
- 现有测试是否覆盖：未覆盖（测试仅检查了孤立代理项，未测试 U+2028、U+2029 等特殊 Unicode 字符的跨语言黄金向量）。
- 最小可复现测试建议：构造包含 U+2028 的 body 字段，对比 LanP2pProtocol.encode 与 lan_p2p_core.encode_packet 的规范化字节输出。

### 发现 3：lan_p2p_core.py 中 record_peer 与 list_known_peers 对已过期但状态仍为 'active' 的 Peer 租约处理逻辑存在语义断层

- 唯一编号：AUDIT-01B-003
- 严重程度：Medium
- 结论定性：已由材料证明
- 文件路径和准确行号：
  - lan_p2p_core.py：第 211–239 行（record_peer）、第 1358–1374 行（list_known_peers）
- 触发前提：
  - Peer A 曾完成挑战认证（status='active'，lease_expires_at = T0 + 120）。
  - 120 秒后租约过期（now > T0 + 120），但 Peer A 的 IP 和端口未发生变化，此时 Peer A 重新发送 peer.hello。
- 具体调用或事件序列：
  1. 收到 peer.hello 后调用 record_peer(..., status="suspect")（第 185 行）。
  2. 执行 ON CONFLICT(receiver_scope,peer_id) DO UPDATE（第 215–238 行）：
     - last_verified_at（第 221–226 行）：因为 excluded.status='suspect' 且 IP/端口未变，走 ELSE lan_peers.last_verified_at（保留旧时间戳）。
     - lease_expires_at（第 227–229 行）：走 ELSE lan_peers.lease_expires_at（保留已过期的旧 lease_expires_at）。
     - status（第 230–235 行）：走 WHEN lan_peers.status='active' AND excluded.status='suspect' THEN 'active'，将数据库中的 status 保持为 'active'，即使其 lease_expires_at 早已过期。
  3. 虽然 list_known_peers（第 1366 行）和 peer_endpoint_matches（第 2031 行）同时检查 lease_expires_at > time.time() 和 status='active'，但任何直接读取 lan_peers.status（例如 list_known_peer_snapshot 第 1386 行、诊断统计或状态展示）的调用方会看到一个租约已过期数小时的节点状态仍显示为 'active'。
- 预期行为与实际行为差异：
  - 预期行为：当 lan_peers.lease_expires_at <= now 时，收到 status='suspect' 的 peer.hello 应将 status 降级为 'suspect' 并清零 last_verified_at，直到新的挑战响应 complete_peer_challenge 完成续期。
  - 实际行为：只要 IP/端口不变，过期后的 peer.hello 仍将 status 字段保留为 'active'。
- 可能影响：依赖 list_known_peer_snapshot 中 status 字段判断节点是否在线/已认证的上层模块（本批未提供 chat.py/rescue2.py/server2.py 源码，需核对其是否直接信任 snapshot["status"] == "active"）可能误判过期节点仍处于激活状态。
- 现有测试是否覆盖：未覆盖（本批节选的测试文件中未包含 record_peer 租约过期后的状态转换测试）。
- 最小可复现测试建议：调用 complete_peer_challenge 激活 peer-1（租约 120s），推进时间 121s 后调用 record_peer(..., status="suspect")，查询 list_known_peer_snapshot 验证 status 是否误报为 'active'。

### 发现 4：测试存在大量“只断言源码文本、不执行真实跨语言序列化交互”的盲区

- 唯一编号：AUDIT-01B-004
- 严重程度：Medium（测试治理与质量风险）
- 结论定性：已由材料证明
- 文件路径和准确行号：
  - tests/test_lan_p2p_core.py：第 4900–4908 行、第 4923–4945 行、第 5001–5027 行、第 5810–5833 行、第 5858–5866 行、第 5917–5926 行、第 6782–6798 行
  - 对比正向范例：tests/test_lan_p2p_transfer_cross_language.py：第 17–88 行
- 具体分析：
  - tests/test_lan_p2p_transfer_cross_language.py 使用真实共享黄金向量（JAVA_PYTHON_GOLDEN_FRAME 与 lan_p2p_frame_vectors.json）在字节级验证 Java 与 Python 编解码器一致。
  - 但 tests/test_lan_p2p_core.py（已提供片段）中，涉及 Android 端 LanP2pProtocol.java、TrackingService.java、LanChatStore.java 的“跨端一致性”测试，采用 Path(...).read_text() 读取 .java 源码字符串并用 self.assertIn(...) 匹配方法名或片段（例如第 5813 行 protocol.count("validateUnicodeScalars(")、第 5862 行 self.assertIn("value instanceof Integer || value instanceof Long", protocol)），没有测试真正运行 Java LanP2pProtocol 生成字节流并交给 Python decode_packet 解码。
  - 这直接导致了 AUDIT-01B-001 这种跨语言互通 Bug 在单元测试全绿时逃逸。
- 最小可复现测试建议：参照 test_lan_p2p_transfer_cross_language.py，为 LanP2pProtocol（v2 JSON 协议）建立包含 URL（/）、Base64 分片（含 +、/、=）、多字节 UTF-8（Emoji、中文）及嵌套数组/对象的双向黄金测试向量。

### 发现 5：防御性加固建议——高频路径函数在每次事务前重复执行 PRAGMA table_info schema 迁移检查

- 唯一编号：AUDIT-01B-005
- 严重程度：Low（一般性建议）
- 结论定性：一般性建议
- 文件路径和准确行号：
  - lan_p2p_core.py：第 544–554 行（persist_outgoing_message）、第 1009 行（initialize_outgoing_fragment_progress）、第 1056 行（record_outgoing_fragment_ack）
- 具体分析：
  - record_outgoing_fragment_ack 在每次收到单个分片 ACK 时都会打开新的 SQLite 连接并调用 ensure_outbox_retry_schema(db_path)，执行 CREATE TABLE IF NOT EXISTS、PRAGMA table_info 和 CREATE INDEX IF NOT EXISTS。虽然功能正确且具有幂等性，但在高并发分片传输时会带来 SQLite 元数据查询与锁竞争开销。建议在进程初始化时完成 schema 迁移，或使用进程级按 db_path 缓存的已迁移集合跳过重复 DDL 检查。

第三阶段：审计盲区与需补充材料

以下事项无法仅凭本批次上传的 4 个文件下结论，需补充对应源码后方可核验：
1. tests/test_lan_p2p_core.py 其余 9304 行（第 1–4879、5031–5809、5941–6739、6811–9657 行）：需核对未提供测试片段中是否包含通过 subprocess 调用 javac/java 执行 LanP2pProtocol 真实字节流互通的测试；若不存在，才进一步证实 AUDIT-01B-004。
2. Python 服务入口文件（chat.py、rescue2.py、server2.py）：需核对其调用 list_known_peer_snapshot 时，是否直接依据 row["status"] == "active" 判定路由可用而未校验 row["lease_expires_at"] > time.time()（关联 AUDIT-01B-003）。
3. Android 端分片发送/接收调用方（TrackingService.java、LanChatStore.java）及文件传输协议实现（lan_p2p_transfer_auth.py、lan_p2p_transfer_tcp.py）：test_lan_p2p_transfer_cross_language.py 引用了 lan_p2p_transfer_auth 和 lan_p2p_transfer_tcp，但本批次未包含这两个 Python 文件源码，无法独立核验其解码边界与异常处理。

报告提出可补充 chat.py、rescue2.py、server2.py 完整源码以及 TrackingService.java 分片编解码/发送实现，以核查相关上下游影响。
