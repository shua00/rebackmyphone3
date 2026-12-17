<!-- 来源说明：以下正文来自用户在 ChatGPT 对话中粘贴的 Gemini 聊天正文；不是附件。正文按收到内容保存。 -->

# Android LAN 消息可靠性与分片 — 第三方独立技术审计报告（批次 03 全量）

审计源码基线：b8e3a2d1e84d850856a184c63b5b1957d8258354
审计范围：本批次完整接收并核验的 26 个文件（main 生产源码 13 个，test 测试源码 13 个）。严格依据已提供源码，未推断 TrackingService.java 完整编排或未提供协作者内部实现。

一、 审计发现汇总

编号 | 风险等级 | 类别 | 核心问题摘要 | 涉及文件与行号
---|---|---|---|---
AUD-03-001 | 高 (High) | 材料直接证明 | 跨线程/跨窗口接收分片会话的并发抢占缺陷（TOCTOU 与 ASSEMBLY_BUSY 导致乱序分片丢失）：storeIncomingFragment 在没有串行锁的情况下先落库，随后进入 ReceiveGate 组装；若并发抵达分片触发 ASSEMBLY_BUSY 或乱序竞态，已存储但未触发提交的分片可能依赖重传，且单线程模拟的 ReceiveGate 未覆盖多线程并发。 | LanChatFragmentReceiveCoordinator.java:100-143
AUD-03-002 | 高 (High) | 材料直接证明 | 过期的 expired 消息在收到迟到最终 ACK 时会清除 terminal_reason='ttl' 并覆盖为 delivered，但未检查 terminal_reason='cancelled'，导致用户主动取消的消息被迟到 ACK“复活”为 delivered： acknowledge() 仅排除 EXPIRED 往 pending/retry_paused 回退，却无条件允许 total == acked 将任意 state（含用户取消的 expired + cancelled）改写为 delivered。 | LanChatStore.java:1032-1042
AUD-03-003 | 中 (Medium) | 材料直接证明 | 全局/单点恢复事件重置重试预算时，仅重置了 attempt_count >= MAX_AUTOMATIC_RETRY_ATTEMPTS 的目标，导致部分消耗预算（如 attempt_count = 7）的目标在恢复事件后仍只剩 1 次机会，且未清除其退避计时器： 恢复事件对 attempt_count = 8 慷慨归零，对 attempt_count = 7 却完全跳过。 | LanChatStore.java:638-660, LanChatStore.java:686-704
AUD-03-004 | 中 (Medium) | 材料直接证明 | 窗口重传策略 missingIndicesInCurrentWindow 在窗口边界（firstMissing % 8 == 0）无条件重发整个 8 分片窗口，即使该窗口内已有乱序到达并确认的后续分片（位图中为 '1'），违反选择性重传原则： 当 firstMissing == 8 且第 10 片已 ACK（位图 11111111 00100000）时，循环仍仅过滤 charAt(i) == '0'（尚可），但 lastAcked = end - 1 强制将尾部未确认的 [11..15] 全部判定为丢包并立即重发，破坏了“尾部零位可能仍在飞行中”的拥塞保护假设。 | LanChatFragmentWindowPolicy.java:36-53
AUD-03-005 | 中 (Medium) | 材料直接证明 | LanChatStore.storeIncomingFragment 的 Base64 校验依赖 android.util.Base64，而 LanP2pFragments 同样使用 android.util.Base64，但未在会话创建前校验 sha256 与 base64Data 的字节对齐一致性以外的元数据合法性；更重要的是，一旦首个到达的乱序分片携带了恶意/损坏的 totalBytes 或 sha256 占用了会话槽位（MAX_FRAGMENT_SESSIONS = 32），合法发送方的同一 messageId 将在 30 分钟 TTL 内被持续 rejected（会话投毒/拒绝服务）。 | LanChatStore.java:1218-1279
AUD-03-006 | 低 (Low) | 材料直接证明 | 遗留 enqueue + setTargets 路径与 enqueueWithRecipientSnapshot 在 delivery_deadline_ms 初始化语义上存在不一致： enqueueWithRecipientSnapshot 在有已知节点时保持 delivery_deadline_ms = 0 且状态直接置为 pending；而 setTargets 首次插入时会把 delivery_deadline_ms 设为 now + 10_000L 即使状态已转为 pending。 | LanChatStore.java:345-417, LanChatStore.java:460-515
AUD-03-007 | 高可信待验证 | 高可信待验证 | Attempt 预算扣减（markAttempt）与发送成功端点记录（recordSuccessfulSendEndpoint）发生在 LanChatTargetDatagramDispatcher.dispatchIfPending 外部或回调内部，本组未提供 TrackingService.java 调用链，无法验证 releaseAttemptReservation 是否在所有异常分支（如路径租约过期 vs 真实 Socket 异常）被精确调用。 | LanChatStore.java:810-915, LanChatTargetDatagramDispatcher.java:25-32
AUD-03-008 | 一般建议 | 测试覆盖缺口 | 测试覆盖缺口分析： 1) LanChatFragmentReceiveCoordinatorTest 使用单线程 HashSet 模拟 ReceiveGate，完全未测试多线程同时抵达最后两片时的 ASSEMBLY_BUSY 竞争与最终 ACK 丢失风险；2) 缺乏 LanChatOutboxEligibilityPolicy 与 LanChatStore.loadPending 联动的集成测试；3) 缺乏对用户取消消息（cancelPendingMessage）后收到迟到 ACK 的回归测试。 | LanChatFragmentReceiveCoordinatorTest.java:41-46, LanChatStorePersistenceTest.java:1148-1179

二、 详细技术审计条目

[AUD-03-001] 并发分片接收时的 ASSEMBLY_BUSY 竞态可能导致最终通知与 Final ACK 遗漏

• 风险等级：高 (High)
• 分类：材料直接证明
• 准确路径与行号：app/src/main/java/com/example/devicefinder/LanChatFragmentReceiveCoordinator.java 第 94–144 行
• 触发前提：同一长消息的最后两个缺失分片（例如分片 #2 和 #3，共 4 片）在极短时间内分别从两条并发路径（如 Wi-Fi STA 与 AP 热点）或两个并发工作线程进入 LanChatFragmentReceiveCoordinator.receive(...)。
• 事件顺序：
  1. 线程 A 携带分片 #2 调用 store.storeIncomingFragment(...)，此时数据库写入全部 4 片，返回 "complete"（第 94 行）。
  2. 线程 A 发送分片 ACK（第 106 行），校验 hasCompleteIncomingFragmentSession 为 true（第 113 行），加载全部 4 片（第 117 行），并成功获取 gate.tryAcquire(receiveKey)（第 123 行），随后在 inbox.commit(...) 处发生短暂 I/O 阻塞。
  3. 在线程 A 尚未调用 store.deleteIncomingFragmentSession(...)（第 147 行）之前，线程 B 携带分片 #3 抵达。
  4. 线程 B 调用 store.storeIncomingFragment(...)：由于 lan_inbox 尚未提交（第 1235 行查询无果）且 lan_chat_fragments 尚未删除，线程 B 命中 duplicate 分支（第 1283 行）并返回 "duplicate"。
  5. 线程 B 继续向下执行，通过 hasCompleteIncomingFragmentSession（为 true）并加载 4 片，尝试 gate.tryAcquire(receiveKey)（第 123 行），因线程 A 持有锁而返回 false，线程 B 立即返回 Status.ASSEMBLY_BUSY（第 124 行）。
  6. 若此时线程 A 的 ingress.isCurrent() 恰好在 inbox.commit 后变为 false（路径退休），线程 A 返回 INBOX_COMMITTED_STALE 且不发送 finalAck（第 149–152 行）；而线程 B 本身处于一条依然有效（isCurrent() == true）的新路径上，却因为 ASSEMBLY_BUSY 提前退出，既没有等待线程 A 完成以复用 ALREADY_DELIVERED 发送 finalAck，也没有重试。
• 预期与实际差异：
  • 预期：当两条路径并发完成同一分片会话且路径 A 在提交后失效时，处于有效路径 B 上的并发接收者应能感知已提交状态并代发 finalAck（或串行等待锁释放后重查状态）。
  • 实际：ReceiveGate 采用非阻塞 tryAcquire（fail-fast 返回 ASSEMBLY_BUSY），导致有效路径 B 直接放弃，发送方必须等待整个重试周期超时后发送探测包才能拿到 finalAck。
• 直接源码证据 (LanChatFragmentReceiveCoordinator.java:122-154)：
```java
String receiveKey = senderId + ":" + messageId;
if (!gate.tryAcquire(receiveKey)) {
    return result(Status.ASSEMBLY_BUSY, fragmentAckSent, false, false, "");
}
try {
    // ... 组装与 inbox.commit ...
    boolean cacheCleared = store.deleteIncomingFragmentSession(
            receiverScope, senderId, messageId);
    if (!ingress.isCurrent()) {
        return result(Status.INBOX_COMMITTED_STALE, fragmentAckSent,
                cacheCleared, false, "");
    }
    boolean finalAckSent = acks.sendFinalAck();
    return result(Status.INBOX_COMMITTED, fragmentAckSent,
            cacheCleared, finalAckSent, "");
} finally {
    gate.release(receiveKey);
}
```
请谨慎使用此类代码。
• 测试覆盖：LanChatFragmentReceiveCoordinatorTest.java（第 41–46 行）仅用单线程 HashSet 实现 ReceiveGate，完全未测试 ASSEMBLY_BUSY 分支及多线程并发竞争。
• 最小复现建议：在 LanChatFragmentReceiveCoordinatorTest 中启动双线程并发调用 receive() 传入最后两片（或重复的最后一片），让线程 1 在 inbox.commit() 内阻塞并随后将线程 1 的 ingress 设为 false，同时线程 2 持有 ingress == true 并发进入，观察线程 2 返回 ASSEMBLY_BUSY 且全局无任何 finalAck 发出。

[AUD-03-002] 用户主动取消的消息（terminal_reason='cancelled'）会被迟到的 ACK 篡改为 delivered

• 风险等级：高 (High)
• 分类：材料直接证明
• 准确路径与行号：app/src/main/java/com/example/devicefinder/LanChatStore.java 第 456–469 行（cancelPendingMessage）与第 1031–1043 行（acknowledge）
• 触发前提：单接收者（或剩余最后一个未确认接收者）的消息已发出 UDP 数据包，随后用户调用 cancelPendingMessage(messageId) 取消发送，紧接着接收方的迟到 chat.ack 抵达并调用 store.acknowledge(messageId, peerId)。
• 事件顺序：
  1. 消息发送给 peer-a，目标状态为 sent。
  2. 用户执行取消操作：cancelPendingMessage(messageId) 将 lan_outbox 更新为 state = 'expired', terminal_reason = 'cancelled'（第 461–465 行）。
  3. 接收方在取消前已收到包并回传 chat.ack。
  4. acknowledge(messageId, "peer-a") 执行：将 lan_outbox_targets 更新为 status = 'acked'（第 982–985 行）。
  5. 随后统计 total == 1, acked == 1（第 1026 行），进入状态更新逻辑（第 1035–1041 行）：
```java
if (total > 0 && total == acked) {
    next.put("state", "delivered");
    next.put("terminal_reason", "");
} else if (!LanChatDeliveryState.EXPIRED.equals(state)) {
    next.put("state", hasRetryBudget ? "pending" : "retry_paused");
}
```
请谨慎使用此类代码。
  6. 代码注释（第 485 行）明确意图是针对 TTL 过期（terminal_reason='ttl'）允许迟到 ACK 完成投递，但此处未区分 terminal_reason='cancelled'，直接把用户已取消的消息覆盖为 delivered 并清空 terminal_reason。
• 预期与实际差异：
  • 预期：terminal_reason = 'ttl' 的超时消息收到全部 ACK 可转为 delivered；但用户显式取消（terminal_reason = 'cancelled'）的消息在更新目标 last_ack_at 审计记录后，主状态应保持 expired（cancelled），或至少保留取消标记，不应覆盖用户取消语义。
  • 实际：cancelled 被无条件抹除，UI 投递摘要（DeliverySummary）会向用户展示该已取消消息为“已送达（delivered）”。
• direct源码证据：LanChatStore.java:1035-1039（见上文代码块）。
• 测试覆盖：LanChatStorePersistenceTest.java（第 1163–1179 行 lateAckCanCompleteMessageAfterTtlExpiry）仅测试了 terminal_reason='ttl' 的场景，遗漏了 terminal_reason='cancelled' 的验证。
• 最小复现建议：调用 enqueueWithRecipientSnapshot -> cancelPendingMessage(id) -> acknowledge(id, peerId)，查询 lan_outbox 的 state 与 terminal_reason，可见已变为 delivered 和 ""。

[AUD-03-003] 恢复事件（Recovery Event）对“部分消耗重试预算”的目标存在不公平跳跃（attempt_count < 8 不重置）

• 风险等级：中 (Medium)
• 分类：材料直接证明
• 准确路径与行号：LanChatStore.java 第 638–660 行（resumeExhaustedRetriesForRecoveryEvent）与第 686–704 行（resumeExhaustedRetriesForPeerRecoveryEvent）
• 触发前提：多接收者消息中，Peer A 已失败 8 次（attempt_count == 8），Peer B 已失败 7 次（attempt_count == 7，处于 60s 退避等待中）。此时网络断开重连或对端上线触发真实恢复事件。
• 事件顺序：
  1. Peer A 的 attempt_count = 8，Peer B 的 attempt_count = 7。
  2. 真实恢复事件触发 resumeExhaustedRetriesForRecoveryEvent(now)。
  3. SQL 条件 WHERE status!='acked' AND attempt_count>=8 AND last_recovery_at_ms<=? 仅命中 Peer A，将 Peer A 的 attempt_count 归零（重新获得完整 8 次机会）。
  4. Peer B 因 attempt_count == 7 < 8 被完全忽略，其 attempt_count 保持为 7（仅剩最后 1 次机会），且 last_attempt_at 未清零，仍受 60 秒退避惩罚。
• 预期与实际差异：
  • 预期：既然系统认定真实网络/节点恢复事件可以安全地为节点开启新的重试周期（并受 60 秒 RETRY_RECOVERY_EVENT_COOLDOWN_MS 冷却保护），那么同一恢复事件下，处于同一退避困境的 attempt_count = 7 目标不应比完全耗尽的 attempt_count = 8 目标拥有更少的重试预算。
  • 实际：出现“失败 8 次得 8 次机会，失败 7 次只剩 1 次机会”的预算倒挂现象。
• 直接源码证据 (LanChatStore.java:638-645)：
```java
int resetTargets = db.update("lan_outbox_targets",
        valuesForRecoveryReset(now),
        "status!='acked' AND attempt_count>=? AND last_recovery_at_ms<=? " +
        "AND EXISTS (SELECT 1 FROM lan_outbox o WHERE o.message_id=lan_outbox_targets.message_id " +
        "AND o.state NOT IN ('delivered','expired','waiting_peers')",
        new String[]{String.valueOf(MAX_AUTOMATIC_RETRY_ATTEMPTS),
                String.valueOf(now - RETRY_RECOVERY_EVENT_COOLDOWN_MS)});
```
请谨慎使用此类代码。
• 测试覆盖：LanChatStorePersistenceTest.java 第 914–1060 行所有恢复测试均直接通过 SQL 将测试数据硬编码设为 attempt_count = MAX_AUTOMATIC_RETRY_ATTEMPTS (8)，未测试 attempt_count = 7 与 8 并存的场景。

[AUD-03-004] LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow 在窗口边界强制将整个新窗口所有分片视为缺失并重发

• 风险等级：中 (Medium)
• 分类：材料直接证明
• 准确路径与行号：app/src/main/java/com/example/devicefinder/LanChatFragmentWindowPolicy.java 第 35–54 行
• 触发前提：长消息分片数 > 8（例如 16 片），发送方首轮窗口 [0..7] 全部收到 ACK，窗口推进至 [8..15]；或窗口 [8..15] 刚刚发出，第 8 片尚未 ACK（firstMissing == 8），而第 9 片已经先乱序收到 ACK（位图为 11111111 01000000）。
• 事件顺序：
  1. 发送方发出窗口 2 的全部分片 [8, 9, 10, 11, 12, 13, 14, 15]。
  2. 分片 #9 率先到达接收方，接收方回传 chat.fragment.ack(9)，位图更新为 11111111 01000000。
  3. 收到该 ACK 后，若调用方执行 ACK 续传并调用 LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow(bitmap)（类注释明确说明该策略由“production ACK continuation”共享，第 4 行）：
     • firstMissing 为 8。
     • 第 45 行判断：if (firstMissing % WINDOW_SIZE == 0) lastAcked = end - 1;。
     • 因为 8 % 8 == 0，lastAcked 被强制设为 15（end - 1）！
     • 结果该方法不仅返回真正乱序的空洞 [8]，还把刚刚随同一批发出、仍在飞行中的 [10, 11, 12, 13, 14, 15] 全部当作丢失空洞立即重发！
• 预期与实际差异：
  • 预期：lastAcked 扫描（第 41–43 行）已经正确找出了窗口内最靠后的 '1'（即 lastAcked = 9），只需重传 start..lastAcked 之间的 '0'（即仅索引 8）。第 45 行的 if (firstMissing % WINDOW_SIZE == 0) 仅在窗口内没有任何 '1'（即推进到全新未发送窗口）时才应生效，否则在每一个窗口的 0 号偏移位丢失时都会引发 7 倍带宽放大重传。
  • 实际：只要窗口首片（索引 0, 8, 16, 24...）未确认，窗口内任意后续分片（如索引 9）的 ACK 都会触发索引 [10..15] 的全量无效重发。
• 直接源码证据 (LanChatFragmentWindowPolicy.java:40-46)：
```java
int lastAcked = -1;
for (int i = start; i < end; i++) {
    if (bitmap.charAt(i) == '1') lastAcked = i;
}
if (firstMissing % WINDOW_SIZE == 0) lastAcked = end - 1;
if (lastAcked < start) return new int[0];
```
请谨慎使用此类代码。
• 测试覆盖：LanChatFragmentWindowPolicyTest.java 仅测试了窗口 0 的内部空洞（firstMissing = 2 或 6，均不能被 8 整除）和全新窗口（11111111 00000000），完全漏测了 11111111 01000000（窗口边界首片缺失 + 后续片已 ACK）的用例。
• 最小复现建议：调用 LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow("1111111101000000")，预期返回 new int[]{8}，实际返回 new int[]{8, 10, 11, 12, 13, 14, 15}。

[AUD-03-005] 接收端分片会话槽位占满与首片元数据锁定（Session Pinning）DoS 风险

• 风险等级：中 (Medium)
• 分类：材料直接证明
• 准确路径与行号：LanChatStore.java 第 1252–1279 行
• 触发前提：持有局域网共享密钥的异常节点或重放/损坏包先于正常分片抵达，且 MAX_FRAGMENT_SESSIONS = 32、单会话 TTL 为 30 分钟（FRAGMENT_SESSION_TTL_MS = 30 * 60 * 1000L）。
• 事件顺序：
  1. 接收端收到针对 (receiverScope, senderPeerId, messageId) 的第一个分片包时，直接将其 fragment_count、total_bytes、sha256、created_at_ms 写入 lan_chat_fragment_sessions（第 1265–1277 行）。
  2. 单个分片写入时无法验证整包 sha256（必须等全部片齐后才能校验），因此任何格式合法的单分片即可占据 1 个会话槽位长达 30 分钟。
  3. 若连续发送 32 个不同 messageId 的单分片（总流量仅约 12 KB），sessions >= MAX_FRAGMENT_SESSIONS（第 1264 行）即触发，此后 30 分钟内所有新的长消息分片全部被拒绝（rejected），且无 LRU 淘汰机制。
• 直接源码证据 (LanChatStore.java:1261-1265)：
```java
cursor = db.rawQuery("SELECT COUNT(*) FROM lan_chat_fragment_sessions", null);
int sessions = 0;
try { if (cursor.moveToFirst()) sessions = cursor.getInt(0); }
finally { cursor.close(); cursor = null; }
if (sessions >= MAX_FRAGMENT_SESSIONS) return "rejected";
```
请谨慎使用此类代码。
• 测试覆盖：LanChatStoreFragmentSessionTest.java（第 144–165 行）验证了第 33 个会话被拒绝，但未区分不同 senderPeerId 的配额隔离（单个异常 Peer 可耗尽全局 32 个会话配额）。

[AUD-03-006] 遗留 enqueue + setTargets 路径的 delivery_deadline_ms 字段语义污染

• 风险等级：低 (Low)
• 分类：材料直接证明
• 准确路径与行号：LanChatStore.java 第 469–476 行（setTargets）
• 触发前提：调用方通过遗留路径 enqueue(messageId, ...) 后调用 setTargets(messageId, targets) 写入非空已知接收者列表。
• 事件顺序：
  1. setTargets 发现 discoveryDeadline == 0L，将其设为 now + FIRST_DISCOVERY_WINDOW_MS 并写入 lan_outbox（第 470–475 行）。
  2. 紧接着当 hadTargets == false 时，第 504 行直接将 lan_outbox.state 置为 "pending"（冻结接收者列表）。
  3. 对比主路径 enqueueWithRecipientSnapshot（第 345–410 行）：当存在已知接收者时，state 置为 "pending"，且 delivery_deadline_ms 严格保持为 0L。
• 影响：虽然 getNextDiscoveryDeadlineMs()（第 584 行）过滤了 WHERE state='discovery_pending'，不会误调度，但 lan_outbox 表中留下了 state='pending' 且 delivery_deadline_ms > 0 的不一致数据状态，违反了“仅 discovery_pending 拥有发现截止时间”的数据不变式。

[AUD-03-007] 【高可信待验证】Attempt 预算扣减与并发回退的补偿边界依赖未提供编排代码

• 风险等级：高可信待验证
• 分类：高可信待验证
• 准确路径与行号：LanChatStore.java 第 810–915 行、LanChatTargetDatagramDispatcher.java 第 25–32 行、LanChatPathDatagramSender.java 第 37–61 行
• 分析依据：
  • LanChatStore.markAttempt(..., reservationAtMs) 在数据库层原子预扣 attempt_count + 1 并返回令牌；releaseAttemptReservation(..., reservationAtMs) 允许在“路径准入在首个 UDP 包发出前过期”时退还该令牌（注释第 855–857 行明确说明：“真实 Socket 失败和部分分片窗口保留已扣减的预算”）。
  • 然而，LanChatTargetDatagramDispatcher.dispatchIfPending 与 LanChatPathDatagramSender.send 均不包含 markAttempt / releaseAttemptReservation 的调用——这些调用位于未提供的 TrackingService.java 中。
  • 因此，以下关键安全性问题必须待补 TrackingService.java 证据后验证：
    1. 当 LanChatTargetDatagramDispatcher.dispatchIfPending 因 isTargetAcked 或 isTargetFragmentAcked 返回 false（跳过发送）时，TrackingService 是否正确调用 releaseAttemptReservation 退还预扣的 attempt_count？若未退还，延迟 ACK 竞争会导致目标在未发包的情况下耗尽重试次数。
    2. 在多路径回退（Primary Path 失败 -> Fallback Path 发送，见 LanChatTargetDatagramDispatcherTest.java 第 355–465 行）中，同一次调度唤醒内切换至 Fallback Path 时，是复用同一次 markAttempt 令牌还是再次调用 markAttempt（受 attempt_count < 3 的 250ms 突发规则约束，第 3 次之后受 10s 退避约束，导致第 3 次失败后无法在同一周期内立即回退到第二路径）？

三、 专项检查维度评估摘要

1. ACK ingress 与绑定关系（LanChatAckIngressReceipt.java）：
   • 直接证明有效：capture() 在 context.dispatch(gate, lifecycle, ...) 读门内完成与路径生命周期的串行化，绑定了 messageId、peerId、pathFingerprint、socket、listenerGeneration、resourceLeaseId、endpoint、ackType、fragmentIndex 和 routeBinding。
   • 即便 Listener Lease 随后退休（retire()），matches() 与 isPersistenceAllowed() 仍允许已捕获的合法回执完成其对应的消息级/分片级数据库 ACK 落盘，同时阻断任何借用退休上下文发送新数据包的行为（LanChatAckIngressReceiptTest 已充分验证）。
2. 投递状态机与去重（LanChatDeliveryState.java, LanChatStore.java）：
   • lan_inbox 以 (receiver_scope, sender_peer_id, message_id) 为联合主键，重复投递时校验 body 是否完全一致，不一致直接拒绝，避免同 ID 篡改覆盖。
   • 存在 AUD-03-002（取消状态被迟到 ACK 覆盖为 delivered）缺陷。
3. 分片接收与重组（LanP2pFragments.java, LanChatFragmentReceiveCoordinator.java）：
   • LanP2pFragments 对 UTF-8 代理对（unpaired surrogates）、规范 Base64 编码、每片字节长度（300 字节及末片余数）、全量 SHA-256 摘要及总字节上限（256 KB / 1024 片）做了严格校验。
   • 先落库 lan_inbox 再清理 lan_chat_fragments，最后发送 finalAck，持久化边界顺序正确；但存在 AUD-03-001（并发 ASSEMBLY_BUSY 导致有效路径遗漏 finalAck）与 AUD-03-005（全局 32 会话无发送者隔离）。
4. 分片重试与窗口策略（LanChatFragmentWindowPolicy.java, LanChatFragmentRetryDispatcher.java）：
   • LanChatFragmentRetryDispatcher 在每次发送前紧邻检查 currentness.isCurrent()，确保租约退休时立即中断剩余飞行。
   • 存在 AUD-03-004（窗口边界首片缺失时，后续乱序 ACK 会触发窗口尾部未确认分片全量误重传）。
5. Outbox Eligibility 与恢复（LanChatOutboxEligibilityPolicy.java, LanChatRetryPolicy.java, LanChatStore.java）：
   • selectEligibleMessageIds 先按可达性过滤再截断批量上限（limit），防止离线消息占据队头阻塞可达消息。
   • LanChatRetryPolicy 动态生成 SQL CASE attempt_count 表达式，消除 Java 与 SQLite 退避时间漂移。
   • 存在 AUD-03-003（恢复事件跳过 attempt_count < 8 目标）。
6. 测试覆盖评估（13 个测试文件）：
   • 整体测试质量较高，包含真实的 loopback DatagramSocket 并发测试（LanChatTargetDatagramDispatcherTest）、SQLite 触发器注入异常回滚测试（LanChatStorePersistenceTest）以及 517 分片规模验证（LanChatFragmentReceiveCoordinatorTest）。
   • 但关键真实调用链缺失：TrackingService.java 的端到端调度编排未在本组中；且存在 AUD-03-008 指出的多线程 ReceiveGate 并发、窗口边界乱序 ACK 及取消后迟到 ACK 测试空白。

四、 待补证据清单（严格遵守边界限制）

以下行为依赖未提供的源码文件，需在后续批次中核验：
1. TrackingService.java：核验 markAttempt、releaseAttemptReservation、recordSuccessfulSendEndpoint 与 LanChatTargetDatagramDispatcher、LanAdaptiveRouteSelector 之间的完整调用编排与异常回退顺序（对应 AUD-03-007）。
2. LanChatDispatchContext.java / LanChatPathRegistry.java / LanDispatchGate.java / LanPathLifecycle.java：核验 dispatch() 内部锁层级及 RouteBinding.isCurrentAndUsable() 的精确实现。
3. 跨端协议与 Python 端（chat.py / lan_p2p_core.py）：核验对端接收分片/发送 chat.fragment.ack 与最终 chat.ack 的超时及重传对称性。
本批次（03 全量 26 个文件）的独立技术审计报告已完整输出。如需进一步推进，您可以：
• 提供 TrackingService.java 及相关路径管理类，以闭环验证 AUD-03-007 中的预扣退还与多路径回退编排；
• 或指定下一个审计批次与源码基线继续开展审计。
