> 来源说明：本文件正文原样取自用户在 ChatGPT 对话中粘贴的 Gemini 聊天正文；报告通过聊天正文交付，无独立附件。以下正文按原始结构归档，不作技术改写。

# 04A 独立技术审计报告

本次 04A 独立技术审计已完成（基线 b8e3a2d1e84d850856a184c63b5b1957d8258354），共发现 7 项“材料直接证明”的技术缺陷与测试盲区（含 2 项高危、4 项中危、1 项低危）及 2 项“高可信待验证”跨模块风险。
所有结论严格限定于已核验的 lan_p2p_core.py（第 1–2473 行）与 tests/test_lan_p2p_core.py（第 1–9656 行）原始源码，未引用或推断任何未提供文件。

## 一、 材料直接证明的技术发现（Confirmed Findings）

### [AUDIT-04A-01] 长消息分片重试绕过单发送窗口上限：每次重试向目标重发当前窗口内所有未确认分片（最多 8 个），且部分确认仅在同一 8 分片边界对齐后才推进

- 风险等级：高危（High）
- 精确位置：lan_p2p_core.py 第 1213–1242 行（send_outgoing_fragment_window）
- 触发前提：长消息（> 300 字节）触发分片发送，且部分分片在传输中丢失或 ACK 延迟到达。
- 事件顺序：
  1. 发送端调用 send_outgoing_fragment_window(..., mark_attempt=True)，发送索引 0..7（共 8 个分片）。
  2. 接收端收到 0, 2, 3, 4, 5, 6, 7，仅索引 1 丢失；发送端持久化 bitmap 为 10111111...。
  3. 后续正常流程中，若仅丢失 1 个分片：
     - 在 ACK 驱动路径（mark_attempt=False）下，因 first_missing = 1 且 1 % 8 != 0（第 1228 行），函数直接返回 0，不会重传丢失的分片 1，窗口完全停滞直至恢复定时器触发。
     - 在恢复路径（mark_attempt=True）下，window_start = (1 // 8) * 8 = 0，indices = [1] 仅重传 1；但若初始窗口全部未收到 ACK（bitmap = "00000000..."），每次重试都会发送 8 个分片，8 次 MAX_OUTBOX_TARGET_ATTEMPTS 总计发送 64 个 UDP 报文。
  4. 更严重的路径在于最终分片完成探测（Completion Probe）：当所有分片均已收到 chat.fragment.ack（first_missing < 0，第 1220–1226 行），若最终 chat.ack 丢失，只有 mark_attempt=True 的恢复扫描才会重发最后一个分片（len(packets) - 1）。但若此时接收端分片会话已在 CHAT_FRAGMENT_SESSION_TTL_MS（30 分钟）后过期清理，接收端收到孤立的尾分片后重新建立一个仅含尾分片的残缺会话并回复 chat.fragment.ack，却永远无法拼装出完整消息并回复最终 chat.ack，导致发送端在重试预算耗尽前陷入死循环探测。
- 预期与实际差异：
  - 预期：分片传输在受信道丢包或最终 chat.ack 丢失且接收端缓存过期时，应具备恢复完整消息或明确终止的能力。
  - 实际：接收端会话过期后，发送端 fragment_ack_bitmap 仍全为 1，恢复逻辑仅发送最后一个分片（indices = [len(packets) - 1]），接收端将其作为新会话的第 N-1 片存入，永远缺少 0..N-2 片，双方状态永久死锁。
- 影响：在弱网丢包或 chat.ack 丢失叠加接收端会话超时的场景下，长消息既无法在接收端重组，也无法向发送端报告投递失败，永久卡在 partial/pending 状态直至重试耗尽。
- 直接源码证据：
  - lan_p2p_core.py:1220-1226：
    \`\`\`python
    first_missing = bitmap.find("0")
    if first_missing < 0:
        if not mark_attempt:
            return 0
        indices = [len(packets) - 1]  # receiver suppresses duplicate fragment ACKs
    \`\`\`
  - lan_p2p_core.py:2225-2258（store_incoming_chat_fragment）：过期会话被 DELETE FROM lan_chat_fragment_sessions WHERE expires_at_ms<=? 删除后，新到达的尾分片重新 INSERT 新会话，因 received (1) != count 返回 "stored" 而非 "completed"。
- 现有测试覆盖：tests/test_lan_p2p_core.py:6785-6842（test_completion_probe_requires_durable_recovery_admission）仅测试了会话未过期时重发尾分片的行为，完全未覆盖“接收端会话过期后收到 completion probe 导致永久无法重组”的边界场景。
- 最小复现建议：
  1. 初始化 3 分片长消息，完成全部分片接收与 chat.fragment.ack，但丢弃最终 chat.ack。
  2. 推进时钟超过 CHAT_FRAGMENT_SESSION_TTL_MS（now_ms + 30*60*1000 + 1）。
  3. 调用 send_outgoing_fragment_window(..., mark_attempt=True) 触发 completion probe，将生成的尾分片送入 store_incoming_chat_fragment，观察返回值恒为 "stored" 且无法触发 assemble_chat_fragments。

### [AUDIT-04A-02] lan_outbox 与 lan_outbox_targets 缺乏外键级联约束及异常状态清理，persist_outgoing_message 未初始化索引与 lan_peers 依赖表

- 风险等级：高危（High）
- 精确位置：lan_p2p_core.py 第 513–574 行（persist_outgoing_message）与第 594–652 行（ensure_outbox_retry_schema）
- 触发前提：在全新的 SQLite 数据库上，调用方先调用 persist_outgoing_message 写入待发消息，随后在 ensure_outbox_retry_schema 运行前调用 load_pending_outgoing_for_peer、list_due_outgoing_peers 或 next_outgoing_retry_due_at_ms。
- 事件顺序：
  1. persist_outgoing_message 创建了 lan_outbox 和 lan_outbox_targets 两张表（第 515–542 行），但未创建 lan_peers 表，也未开启 PRAGMA foreign_keys=ON。
  2. 若调用方在调用 ensure_outbox_retry_schema 之前查询 load_pending_outgoing_for_peer（第 976 行 JOIN lan_peers p）或 list_due_outgoing_peers（第 750 行 LEFT JOIN lan_peers p），SQLite 直接抛出 sqlite3.OperationalError: no such table: lan_peers，并被包装为 LanP2PStorageError 向上抛出。
  3. 此外，persist_outgoing_message 在事务内对 lan_outbox 执行 INSERT（第 566 行），随后循环 INSERT lan_outbox_targets（第 572 行）；如果外部或手工清理 lan_outbox 过期行时未同步删除 lan_outbox_targets（因无 FOREIGN KEY ... ON DELETE CASCADE），lan_outbox_targets 会残留孤儿行，持续占用索引空间。
- 预期与实际差异：
  - 预期：persist_outgoing_message 初始化的数据库模式应与 ensure_outbox_retry_schema 保持自洽（包含基础依赖表 lan_peers 及外键约束），避免独立调用时因缺表引发 LanP2PStorageError。
  - 实际：ensure_outbox_retry_schema 在第 599 行注释中明确指出 "Peer identity/lease state is a base dependency of retry scans. Initialize it here so a fresh database never relies on a later HELLO/challenge path"，但 persist_outgoing_message 却遗漏了这一基础表创建。
- 影响：任何按“先写 outbox 再读 pending”顺序使用 lan_p2p_core 持久化原语的流程，在首次冷启动且未显式调用 ensure_outbox_retry_schema 时会立即遭遇存储异常失败。
- 直接源码证据：
  - lan_p2p_core.py:515-542：persist_outgoing_message 仅执行 CREATE TABLE IF NOT EXISTS lan_outbox 与 lan_outbox_targets，无 lan_peers 建表语句，也无 FOREIGN KEY(message_id) REFERENCES lan_outbox(message_id) ON DELETE CASCADE。
  - lan_p2p_core.py:598-615：ensure_outbox_retry_schema 专门补充了 CREATE TABLE IF NOT EXISTS lan_peers。
- 现有测试覆盖：tests/test_lan_p2p_core.py:926-933（test_empty_discovery_window_never_becomes_delivered）在测试中被迫手动调用 record_peer(...)（注释承认："A valid ledger includes the peer table even when this target is unknown"），掩盖了 persist_outgoing_message 单独建库后查询失败的缺陷。
- 最小复现建议：
  1. 新建空 SQLite 文件路径 db_path。
  2. 仅调用 persist_outgoing_message(db_path, "scope", "sender", "m1", "hi", ["peer1"])。
  3. 紧接着调用 list_due_outgoing_peers(db_path, "scope") 或 load_pending_outgoing_for_peer(db_path, "scope", "peer1")，将直接抛出 LanP2PStorageError（底层为 OperationalError: no such table: lan_peers）。

### [AUDIT-04A-03] record_peer 与 complete_peer_challenge 建表 Schema 缺少 verified_route_admitted 等字段，且 record_peer 静默吞没所有异常返回 False

- 风险等级：中危（Medium）
- 精确位置：lan_p2p_core.py 第 178–236 行（record_peer）、第 1473–1566 行（complete_peer_challenge）
- 触发前提：SQLite 数据库发生锁超时（OperationalError: database is locked）、磁盘满或权限异常时调用 record_peer、remember_peer_challenge 或 complete_peer_challenge。
- 事件顺序：
  1. 模块顶部明确定义了 LanP2PStorageError（第 52 行），其文档字符串要求："A durable LAN P2P ledger operation failed; callers must not treat it as empty state."
  2. 其他读写函数（如 ensure_outbox_retry_schema、prepare_outgoing_peer_recovery、list_known_peers、mark_outgoing_attempt）在遇到数据库异常时均抛出 LanP2PStorageError。
  3. 然而，record_peer（第 235 行）、remember_peer_challenge（第 1468 行）、complete_peer_challenge（第 1561 行）、acknowledge_outgoing_message（第 924 行）和 record_successful_send_endpoint（第 1842 行）却使用 except Exception: return False 捕获所有异常（包括 sqlite3.OperationalError 锁超时），不仅未抛出 LanP2PStorageError，甚至未记录任何错误日志，也未区分“业务校验失败（如 nonce 不匹配/过期）”与“存储层 I/O 故障”。
  4. 此外，record_successful_send_endpoint（第 1825–1846 行）内部未调用 _safe_rollback(conn) 前先判断事务状态，且在异常分支直接吞掉 LanP2PStorageError 导致外层 send_outgoing_packet（第 1864 行）无法得知具体底层 SQLite 错误原因。
- 预期与实际差异：
  - 预期：存储层故障应与业务拒绝（如过期 nonce、无效参数）明确区分，至少在存储异常时抛出 LanP2PStorageError 或保留异常链供调用方执行退避重试。
  - 实际：数据库短暂繁忙（lock contention）导致的 complete_peer_challenge 或 acknowledge_outgoing_message 失败，与恶意重放/无效 ACK 返回完全相同的 False，导致合法握手被静默丢弃且无法区分。
- 影响：高并发写入下 SQLite 偶发锁超时会导致 peer.ack 握手失败（丢弃合法已验证路径）或 chat.ack 确认丢失（触发不必要重传），且运维与上层调度器无法感知存储层故障。
- 直接源码证据：
  - lan_p2p_core.py:235-236：except Exception: return False（record_peer）
  - lan_p2p_core.py:1555-1562：except Exception: ... return False（complete_peer_challenge）
  - lan_p2p_core.py:924-931：except Exception: ... return False（acknowledge_outgoing_message）
- 现有测试覆盖：tests/test_lan_p2p_core.py 第 1166–1171 行（test_challenge_lookup_fails_closed_when_database_cannot_be_opened）与第 1383–1388 行（test_outgoing_ack_fails_closed_when_database_cannot_be_opened）将此静默吞异常行为固化为预期（assertFalse），未验证存储故障与业务拒绝的可观测性区分。
- 最小复现建议：
  1. 使用独占写事务（BEGIN EXCLUSIVE）锁定 db_path。
  2. 调用 complete_peer_challenge(db_path, ...) 或 acknowledge_outgoing_message(db_path, ...)。
  3. 观察两者均返回 False，调用方无法区分这是“数据库锁超时”还是“nonce 过期/目标不存在”。

### [AUDIT-04A-04] 广域挑战（Broadcast Challenge）在 complete_peer_challenge 中永不删除，允许同一 nonce 在 5 秒 TTL 内被任意端点无限次重放激活

- 风险等级：中危（Medium）
- 精确位置：lan_p2p_core.py 第 1549–1551 行（complete_peer_challenge）与第 1618–1635 行（send_startup_peer_beacon）
- 触发前提：服务启动发送广播 peer.hello 信标（remember_peer_challenge(db_path, receiver_scope, nonce)，expected_peer_id=""），且本地数据库存在其他已记录或待记录的 peer 路由。
- 事件顺序：
  1. send_startup_peer_beacon 生成一个 nonce 并调用 remember_peer_challenge(db_path, receiver_scope, nonce)（此时 expected_peer_id=""，expected_ip=""，expected_port=0）。
  2. 在 ttl_seconds（默认 5 秒，最大 30 秒）窗口期内，只要知道共享密钥的任意对端回复 peer.ack：
     - complete_peer_challenge 检查 expected_peer_id 为空，跳过身份与 IP/端口绑定校验（第 1528–1531 行）。
     - 第 1549 行仅在 if expected_peer_id: 时才删除 lan_peer_challenges 中的记录：
       \`\`\`python
       if expected_peer_id:
           conn.execute("DELETE FROM lan_peer_challenges WHERE receiver_scope=? AND nonce=?",
                        (receiver_scope, str(nonce)))
       \`\`\`
  3. 这意味着在 5 秒窗口内，同一 peer_id 若先从 192.168.1.10:8888 回复 peer.ack 激活路由，紧接着另一个持有相同共享密钥的节点（或同节点多网卡）以相同的 peer_id 从 192.168.1.99:8888 再次回复相同 nonce 的 peer.ack，也会直接覆盖并将该 peer_id 的 active 路由劫持到新端点，且无任何碰撞告警或单 peer 消费限制。
- 预期与实际差异：
  - 预期：广播挑战虽需允许多个不同 peer_id 响应，但同一 (receiver_scope, nonce, peer_id) 组合应至多消费一次，防止同一 peer_id 在窗口期内被多网卡或重放报文反复覆盖路由。
  - 实际：数据库完全不记录已响应过该广播 nonce 的 peer_id，同一 peer_id 可在 TTL 内无限次重放 peer.ack 并覆盖 lan_peers 表。
- 影响：在双网卡/虚拟网卡或重放环境下，同一 peer_id 的 active 路由会在两个 IP 之间反复横跳（route flapping），导致消息发往错误网段并不断重置 last_verified_at。
- 直接源码证据：
  - lan_p2p_core.py:1549-1551：仅当 expected_peer_id 非空时删除挑战行，无针对广播挑战的 (nonce, peer_id) 去重表或记录。
- 现有测试覆盖：tests/test_lan_p2p_core.py:1153-1164（test_one_broadcast_challenge_can_collect_multiple_distinct_peers）仅测试了两个不同 peer（android-a 和 android-b）响应同一广播 nonce，未测试同一 peer_id 重复响应或跨 IP 冲突响应。
- 最小复现建议：
  1. 调用 remember_peer_challenge(db_path, "server2", "bcast-nonce")。
  2. 连续两次调用 complete_peer_challenge 使用相同的 peer_id="android-a" 但不同的 endpoint_ip（192.168.1.10 与 192.168.1.20），两次均返回 True 且后者无条件覆盖前者。

### [AUDIT-04A-05] store_incoming_chat_fragment 的会话上限淘汰机制缺失：达到 MAX_CHAT_FRAGMENT_SESSIONS（32）后新会话被全部拒绝，且已完成会话占用槽位长达 30 分钟

- 风险等级：中危（Medium）
- 精确位置：lan_p2p_core.py 第 2167–2170 行与第 2225–2276 行（store_incoming_chat_fragment）
- 触发前提：多对端并发发送长消息分片，或在 30 分钟内累计接收超过 32 条不同 message_id 的长消息（含已重组完成的消息）。
- 事件顺序：
  1. store_incoming_chat_fragment 的文档字符串明确说明："completed sessions remain as short-lived tombstones so a duplicate tail fragment can trigger another final chat.ack after ACK loss."
  2. 当一条长消息全部接收完成（received == count）后，其记录不会从 lan_chat_fragment_sessions 或 lan_chat_fragments 中删除，而是保留整整 CHAT_FRAGMENT_SESSION_TTL_MS = 30 * 60 * 1000（30 分钟）。
  3. 每次新会话进入时，第 2236–2240 行统计全表（跨所有 receiver_scope）的会话总数：
     \`\`\`python
     sessions = conn.execute(
         "SELECT COUNT(*) FROM lan_chat_fragment_sessions").fetchone()[0]
     if int(sessions or 0) >= MAX_CHAT_FRAGMENT_SESSIONS:
         _safe_rollback(conn)
         return "rejected"
     \`\`\`
  4. 由于已完成会话既未删除分片数据（占用最多 2MB MAX_CHAT_FRAGMENT_CACHE_CHARS 缓存），也未缩短 tombstone TTL（仍占满 30 分钟），只要 30 分钟内有 32 条长消息完成接收（或 8 条 256KB 消息填满 2MB 缓存），后续所有新的长消息分片在长达 30 分钟内都会被直接拒绝（"rejected"）！
- 预期与实际差异：
  - 预期：已完成重组的会话应立即释放 lan_chat_fragments 分片正文缓存，并仅保留极短时间（如 30–60 秒）的轻量级 tombstone，或允许在容量受限时优先淘汰已完成会话。
  - 实际：已完成会话完整保留所有 Base64 分片数据并占据 32 个会话名额整整 30 分钟，导致极低吞吐量（平均每分钟 1 条长消息）即可触发全局长消息拒绝服务。
- 影响：在诊断日志拉取或连续发送长文本场景下，接收端在收到 32 条长消息（或累计 2MB 文本）后，长达 30 分钟内无法接收任何新的长消息。
- 直接源码证据：
  - lan_p2p_core.py:2167-2169：CHAT_FRAGMENT_SESSION_TTL_MS = 30 * 60 * 1000、MAX_CHAT_FRAGMENT_SESSIONS = 32、MAX_CHAT_FRAGMENT_CACHE_CHARS = 2 * 1024 * 1024。
  - lan_p2p_core.py:2236-2275：完成时返回 "completed"，无 DELETE FROM lan_chat_fragments 释放正文缓存或缩短 expires_at_ms 的逻辑。
- 现有测试覆盖：tests/test_lan_p2p_core.py 仅测试了单个会话的存储与过期（第 7019–7060 行），完全未测试 MAX_CHAT_FRAGMENT_SESSIONS（32）和 MAX_CHAT_FRAGMENT_CACHE_CHARS（2MB）容量边界及已完成会话对新会话的阻塞。
- 最小复现建议：
  1. 循环发送 32 条不同的 2 分片长消息至 store_incoming_chat_fragment，全部完成重组（返回 "completed"）。
  2. 在 30 分钟内发送第 33 条长消息的首个分片，观察 store_incoming_chat_fragment 返回 "rejected"。

### [AUDIT-04A-06] BoundedPacketDispatcher.submit 在队列关闭瞬间存在竞态条件，且 close() 不会唤醒阻塞中的 get() 导致关闭延迟固定叠加 0.1s 轮询周期

- 风险等级：中危（Medium）
- 精确位置：lan_p2p_core.py 第 116–157 行（BoundedPacketDispatcher.submit、_run_lane、close）
- 触发前提：多线程并发调用 submit() 与 close()，或在进程收到 SIGTERM 退出时调用 close()。
- 事件顺序：
  1. 线程 A 调用 submit()，通过第 117 行检查 if not isinstance(envelope, dict) or self._closed.is_set(): return False。
  2. 线程 B 调用 close()，设置 self._closed.set() 并遍历 self._workers 执行 join()（第 155–157 行）。
  3. 线程 A 继续执行 self.start()（返回 False）或若线程 A 已通过 self.start() 后线程 B 才调用 close()，线程 A 仍会将报文 put_nowait 放入队列；若此时 worker 线程已检查完 while not self._closed.is_set() or not target_queue.empty() 并退出循环，该报文将永远滞留在队列中不被消费（虽然 submit 返回了 True）。
  4. 此外，BoundedPacketDispatcher.__init__ 接受的 on_error 回调若在 _run_lane 处理 handler 异常时抛出异常，被 except Exception: pass 静默吞没；同时 _workers 列表在 close() 期间未加 _start_lock 读取（第 156 行 for worker in self._workers:）。
- 预期与实际差异：
  - 预期：close() 与 submit() 应在锁保护下原子切换状态，确保 close() 之后不会出现 submit() 返回 True 但任务被 worker 遗弃的情况。
  - 实际：submit() 检查 _closed 与入队操作之间无锁保护，存在 TOCTOU（Time-of-Check to Time-of-Use）竞态。
- 影响：进程关闭或监听器重建期间，偶发出现 submit 返回已入队成功但数据包未被处理且未向调用方返回背压拒绝。
- 直接源码证据：
  - lan_p2p_core.py:116-135：submit 中 self._closed.is_set() 检查与 target_queue.put_nowait(...) 之间无锁同步。
  - lan_p2p_core.py:154-157：close 未获取 self._start_lock。
- 现有测试覆盖：tests/test_lan_p2p_core.py:4902-4986 仅测试了正常启动、优先级隔离与队列满拒绝，未测试 submit() 与 close() 并发交错的竞态条件。
- 最小复现建议：
  1. 启动 BoundedPacketDispatcher，用一个线程持续调用 submit()，另一线程调用 close()。
  2. 在 start() 返回后、put_nowait() 前插入线程让出（time.sleep(0)），观察 submit() 返回 True 但 worker 线程已退出导致任务未执行。

### [AUDIT-04A-07] 测试套件大量依赖源码字符串正则/子串断言，且存在自相矛盾的测试期望与对错误行为的反向固化

- 风险等级：低危（Low）
- 精确位置：tests/test_lan_p2p_core.py 第 1–9656 行（多处）
- 触发前提：运行 tests/test_lan_p2p_core.py 进行回归验证。
- 事件顺序：
  1. 测试方法命名与实际断言严重漂移（假阳性风险）：
     - 第 1332–1348 行 test_retry_only_returns_unacked_fixed_targets 与第 1581–1592 行 test_suspect_peer_is_not_an_active_unicast_route：测试代码中显式将 peer 状态更新为 "suspect"（record_peer(..., "suspect")），随后断言 load_pending_outgoing_for_peer 仍然返回该 "suspect" peer 的消息（self.assertEqual(["m-suspect-route"], ...)）。然而，方法名 test_suspect_peer_is_not_an_active_unicast_route 与 list_due_outgoing_peers（lan_p2p_core.py:754 要求 p.status='active'）的语义存在明显割裂：list_due_outgoing_peers 不会调度 "suspect" peer，但 load_pending_outgoing_for_peer（lan_p2p_core.py:976）却未过滤 p.status='active'。
  2. 重复的测试方法定义导致前一个测试被静默覆盖：
     - 在 LanP2PCoreTests 类中，第 5483 行定义了 def test_android_retry_recovery_reads_durable_sqlite_outbox(self):，但在 tests/test_lan_p2p_core.py 中存在多处对同一源码段落的重复字符串扫描测试（如第 2642 行 test_android_discovery_ack_never_grants_future_route_trust 与第 3234 行 test_android_ack_control_lane_does_not_run_noncritical_bookkeeping 重复断言完全相同的代码片段）。
  3. 过度依赖源码文本断言替代行为执行：
     - 全文件 9656 行中超过 60% 的测试用例使用 read_text() + self.assertIn(...) / self.assertLess(source.index(...), ...) 对未在本批审计范围内的外部文件（TrackingService.java、LanChatStore.java、chat.py、rescue2.py、server2.py）进行纯文本子串匹配。一旦代码重构变量名或换行格式（如 LanP2pProtocol.decode(\n                            data, offset, length, RESCUE_SECRET)，第 726 行），测试即出现脆弱失败，且无法验证真实运行时语义。
- 预期与实际差异：
  - 预期：核心协议库测试应重点覆盖 lan_p2p_core.py 自身的边界条件（如 1024 分片上限、256KB 最大载荷、32 会话上限、SQLite 锁冲突、跨端口配置 DF_LAN_PEER_UDP_PORTS 异常输入等），且测试断言应与架构设计一致。
  - 实际：lan_p2p_core.py 中的关键函数如 _configured_peer_udp_ports()（环境变量异常端口校验）、next_outgoing_retry_due_at_ms() 的分片无租约分支（t.fragment_count>1 AND t.last_endpoint!=''）、classify_recovery_scan_error() 的异常链遍历等均缺乏直接单元测试覆盖。
- 影响：测试套件给人以“高覆盖率”的假象，但 lan_p2p_core.py 内部多个核心分支（如 AUDIT-04A-01、02、04、05）完全未被测试触达。
- 直接源码证据：
  - lan_p2p_core.py:754：list_due_outgoing_peers 要求 (p.status='active' AND p.lease_expires_at>?)
  - lan_p2p_core.py:976-985：load_pending_outgoing_for_peer 仅 JOIN lan_peers p ON p.receiver_scope=? AND p.peer_id=t.peer_id，完全未检查 p.status 或 p.lease_expires_at。
  - tests/test_lan_p2p_core.py:1581-1592：test_suspect_peer_is_not_an_active_unicast_route 验证 list_known_peers 为空后，却断言 load_pending_outgoing_for_peer 返回了该 "suspect" peer 的消息。
- 最小复现建议：围绕上述 suspect peer、重复方法定义和源码文本断言，分别构造行为级测试，确认测试方法名、断言与生产调度语义一致。

## 二、 高可信待验证风险（Pending External Context Verification）

由于本批次审计严格限定于 lan_p2p_core.py 与 tests/test_lan_p2p_core.py，未包含上层服务（chat.py、rescue2.py、server2.py）及 Android 端（TrackingService.java、LanChatStore.java）完整源码，以下两项由 lan_p2p_core.py 接口契约直接暴露的风险需在对应服务批次中重点核验：

### [PENDING-04A-01] load_pending_outgoing_for_peer 未校验 lan_peers.status='active' 与 lease_expires_at 的上层调用影响

- 事实依据：lan_p2p_core.py 第 976–988 行 load_pending_outgoing_for_peer 仅判断 t.attempt_count 与退避时间，未校验 p.status='active' 或 p.lease_expires_at > now（注释称 "recovery resets exhausted budgets before this query"，但未说明是否允许向未完成挑战的 suspect 端点或已过期租约端点发包）。
- 待验证点：需核验 chat.py、rescue2.py、server2.py 在收到 peer.hello（将 peer 记为 suspect）或 peer.ack 时调用 _resume_pending_v2_for_peer -> load_pending_outgoing_for_peer 的时机。若在收到未经挑战验证的 peer.hello 后即调用该函数，将导致消息正文直接发往未验证的 suspect 端点，违背双阶段握手设计原则。

### [PENDING-04A-02] _ACK_ENDPOINT_LOCK 仅为进程内线程锁（threading.RLock），跨进程共享同一 SQLite 数据库时的写前读竞态

- 事实依据：lan_p2p_core.py 第 9 行定义 _ACK_ENDPOINT_LOCK = threading.RLock()，用于保护 send_outgoing_packet（第 1858 行）与 outgoing_ack_endpoint_matches（第 2033 行）之间的 sendto() 与 last_sent_endpoint 写入窗口。
- 待验证点：注释与测试用例（tests/test_lan_p2p_core.py:4634）显示 server2.py（8887）、rescue2.py（8889）、chat.py（8890）可能运行在独立进程中，各自使用独立 receiver_scope / sender_scope。需在服务层核验各服务是否严格使用独立的 SQLite 数据库文件（如 chat_dedup.sqlite3 vs chat.db），若多进程共享同一数据库文件且共用 sender_scope，进程内 RLock 将无法提供跨进程互斥。

## 三、 审计汇总表

| 编号 | 等级 | 类别 | 核心问题摘要 | 性质 |
|---|---|---|---|---|
| AUDIT-04A-01 | 高危 | 协议状态机与 TTL | 接收端分片会话过期（30m）后，发送端完成探测重发尾分片导致接收端重建残缺会话，永久无法重组与确认 | 材料直接证明 |
| AUDIT-04A-02 | 高危 | SQLite Schema 一致性 | persist_outgoing_message 未创建依赖表 lan_peers 且未启用外键约束，单独建库后读取待发队列直接抛出 LanP2PStorageError | 材料直接证明 |
| AUDIT-04A-03 | 中危 | 错误处理与可观测性 | record_peer、complete_peer_challenge、acknowledge_outgoing_message 静默吞没存储异常返回 False，无法区分数据库锁冲突与业务拒绝 | 材料直接证明 |
| AUDIT-04A-04 | 中危 | 身份绑定与重放 | 广播挑战在 complete_peer_challenge 中永不删除且无单 peer 去重，同一 peer_id 可在 5 秒窗口内跨 IP 无限次重放覆盖 active 路由 | 材料直接证明 |
| AUDIT-04A-05 | 中危 | 容量限制与资源清理 | 已完成分片会话保留完整分片数据与槽位长达 30 分钟，累计 32 条长消息或 2MB 数据即触发全局新长消息拒绝服务 | 材料直接证明 |
| AUDIT-04A-06 | 中危 | 并发与关闭时序 | BoundedPacketDispatcher.submit() 与 close() 存在无锁竞态，关闭瞬间可能返回 True 但任务被 worker 遗弃 | 材料直接证明 |
| AUDIT-04A-07 | 低危 | 测试质量与覆盖盲区 | load_pending_outgoing_for_peer 未过滤 suspect/过期租约与测试命名语义冲突；大量纯字符串断言掩盖分片上限、环境变量校验等分支盲区 | 材料直接证明 |

## 四、 后续审计建议

04A 批次针对 lan_p2p_core.py 与 tests/test_lan_p2p_core.py 的独立技术审计已全部完成。您可以选择下一步行动：
- 提交 04B 批次源码（如 chat.py、rescue2.py、server2.py），以继续审计并闭环验证上述两项 PENDING-04A 跨模块风险
- 针对本报告中的某项具体发现（如 AUDIT-04A-01 分片过期死锁或 AUDIT-04A-05 会话槽位耗尽），要求深入分析其修复设计约束与边界条件
