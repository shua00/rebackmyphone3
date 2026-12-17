# LAN P2P 第三方审计：03 批固定基线独立初核

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计材料分支：`audit/lan-p2p-third-party-package-20261217`
- 第三方报告：`docs/audit-reports/03_GEMINI_REPORT_RAW_20261217.md`
- 范围补证：05A 提供的完整 `TrackingService.java`，用于关闭 03 报告明确列为待补证的 AUD-03-007。
- 性质：我方固定基线跨组件初核；不是修复授权或最终统一审计结论。
- 生产代码未修改；未合并、部署、构建 APK、安装或开展真机验收。

## 0. 第三方报告行号核对异常

03 报告对同一固定基线 `LanChatStore.java` 的多个引用行号与实际文件不符：
- `cancelPendingMessage()` 实际约第 794 行，报告引用第 456–469 行；
- `acknowledge()` 实际约第 1744 行，报告引用第 1032–1042 行；
- `resumeExhaustedRetriesForRecoveryEvent()` 实际约第 996 行，报告引用第 638–660 行；
- `storeIncomingFragment()` 实际约第 2069 行，报告引用第 1218–1279 行；
- `setTargets()` 实际约第 625 行，报告引用第 460–515 行。

03 清单中的源 blob SHA 与固定基线一致，故不是当前源码变更；应视为第三方报告行号定位错误。以下初核按固定基线中的实际方法和逻辑判断，不沿用错误行号。

## 1. AUD-03-001 — ReceiveGate ASSEMBLY_BUSY 可能导致 final ACK 缺失

**初核结论：并发竞争存在，但报告声称的永久 final ACK 遗漏不成立；属于可恢复的 ACK 延迟与测试覆盖缺口。**

固定基线 `LanChatFragmentReceiveCoordinator.receive()` 在 gate 忙时返回 `ASSEMBLY_BUSY`，但该分支之前已经发送了 fragment ACK。若另一个路径已提交 Inbox、但因 ingress 失效未发送 final ACK，当前有效路径的重复分片会在 `storeIncomingFragment()` 中查到完全一致的 Inbox 行并返回 `delivered`，随后协调器发送 fragment ACK 与 final ACK。

完整 TrackingService 还在每次 fragment ACK 后继续处理窗口状态：
- 若所有分片位图已 ACK，立即发送 completion probe；
- completion probe 以相同 messageId 重入接收端，命中已提交 Inbox 的 `delivered` 分支并重发 final ACK；
- 若仍有缺片，则继续选择性重传，最终仍会经过 completion probe。

所以该竞态可能导致当前一次接收返回 ASSEMBLY_BUSY、final ACK 延后，但现有 completion-probe 设计提供了恢复路径。不能把它定性为“消息/最终 ACK 永久丢失”的 High 缺陷。

测试方面，ReceiveCoordinatorTest 的 ReceiveGate 使用单线程 HashSet，确实没有直接覆盖双线程同时进入、A 提交后 ingress 失效、B gate busy 的事件序列。建议补充真实 CountDownLatch 双线程测试，验证 B 的 fragment ACK 后 completion probe 能使 final ACK 重发。

## 2. AUD-03-002 — cancelled 消息收到迟到 ACK 后变为 delivered

**初核结论：状态转换属实，但当前代码注释定义的语义是“取消后停止未来发送，已发出的消息仍可被迟到 ACK 证明送达”；不能直接判为缺陷。**

固定基线：
- `cancelPendingMessage()` 注释明确为 “User cancellation stops future sends but retains the row and ACK history.”，它将尚未 delivered/expired 的消息设为 `expired/cancelled`。
- `acknowledge()` 在所有固定目标均 ACK 后，会将状态设为 `delivered` 并清空 terminal_reason。
- 同文件 `allTargetsAcked()` 注释明确：“Expired messages stop retrying, but late authenticated ACKs may still complete delivery.”

因此代码把取消解释为停止后续重试/发送，不承诺撤回已经发出的 UDP 消息；迟到的认证 ACK 是接收方确实收到消息的证据。该行为与现有注释一致。第三方提出的“取消状态必须永远保持 cancelled”是另一种产品语义，并非当前实现不一致。

建议产品层明确“取消”是停止未来发送，还是绝对终态；若要绝对终态，才需要阻止迟到 ACK 改写状态并调整 UI。当前不列为已证实缺陷。

## 3. AUD-03-003 — Recovery Event 只重置 attempt_count >= 8

**初核结论：不是缺陷，第三方把“耗尽预算恢复”误当成“恢复事件统一重置所有预算”。**

方法名与注释均明确是 `resumeExhaustedRetriesForRecoveryEvent()`：只有 attempt_count 已达到 MAX_AUTOMATIC_RETRY_ATTEMPTS 的 exhausted target 才需要重开一个 retry epoch。attempt_count=7 的目标尚余一次自动尝试，并未耗尽；保留其剩余预算和退避状态是符合有限重试策略的。

若业务想把网络恢复事件定义为所有未 ACK 目标的全新预算，则需另立产品规则；不能以“7 次失败的目标不公平”为由直接认定当前 SQL 错误。

## 4. AUD-03-004 — 窗口首片未 ACK 时过早重传窗口尾部

**初核结论：成立，Medium。**

`LanChatFragmentWindowPolicy.missingIndicesInCurrentWindow()` 先扫描当前窗口最后一个 ACK 位，但当 `firstMissing % 8 == 0` 时，无条件把 `lastAcked` 改为 `end - 1`。当位图为 `1111111101000000`：
- firstMissing = 8；
- 第 9 片（索引 9）已经 ACK；
- 第 8、10–15 片尚未 ACK；
- 方法返回 `[8,10,11,12,13,14,15]`，而不是只重传已被后续 ACK 证明存在空洞的索引 8。

关键是 TrackingService 在每次 fragment ACK 后都会执行 ACK window continuation，并调用 `LanChatFragmentRetryDispatcher.dispatch()`，后者直接使用此策略。因此在第 9 片 ACK 后，尚在飞行中的 10–15 片可能被立即重复发送。该行为与策略注释“trailing zero bits may simply still be in flight”相矛盾，会造成窗口边界处的冗余重传与带宽放大。

现有测试覆盖了完整新窗口 `1111111100000000`，但缺少“首片缺失 + 后续片已 ACK”的边界用例。建议新增该位图的精确断言；后续修复需区分“窗口首次启动”与“已启动窗口内 ACK 续传”，不能仅凭 firstMissing 在边界就把整个窗口视为可重传。

## 5. AUD-03-005 — 全局 32 个分片会话可被单一认证 Peer 占满

**初核结论：成立为 Medium 可用性/资源公平性风险；前提是攻击者持有共享协议密钥。**

固定基线 `storeIncomingFragment()`：
- 每次写入前删除已过期会话；
- 新会话创建时查询 `SELECT COUNT(*) FROM lan_chat_fragment_sessions`；
- 全表会话数达到 `MAX_FRAGMENT_SESSIONS=32` 即拒绝新会话；
- 没有按 senderPeerId 的配额，也没有活跃会话 LRU/驱逐策略；
- 单会话 TTL 为 30 分钟。

任一能生成合法 HMAC 的 Peer 可以为 32 个不同 messageId 各发送一个合法的多片消息首片（fragment_count >= 2），使 32 个不完整 session 占位，直到过期或完整组装清理。因为配额是全局而非按 sender 隔离，其他合法 Peer 的长消息也会被拒绝。

限制：这是“持有共享密钥的认证 Peer”滥用风险，不是任意 LAN 未认证节点可触发的漏洞。现有 32 会话上限对总资源有保护作用，但缺少发送者隔离。建议增加每 sender/session 配额，或在全局达到上限时采用有界且安全的过期/低进度淘汰策略；不可无条件驱逐正在正常组装的会话。

## 6. AUD-03-006 — legacy setTargets 保留非零 discovery deadline

**初核结论：状态字段不一致属实，但当前调度路径不消费该 deadline，暂列 Low 数据清洁问题。**

遗留 `setTargets()` 在 discovery_pending 且 deadline=0 时先写入 now+10s；随后首次有目标时将 state 置为 pending。主路径 `enqueueWithRecipientSnapshot()` 在已有目标时保持 deadline=0。于是可能出现 `state='pending'` 且 `delivery_deadline_ms>0`。

但发现窗口调度按 `state='discovery_pending'` 过滤；该 deadline 不会使 pending 消息再次扩展收件人或改变发送资格。属于数据库字段不变量不统一，不是已证明的投递/调度错误。可在后续迁移或 legacy API 收敛时清理。

## 7. AUD-03-007 — ACK 竞争导致未实际发送却消耗一次 attempt 预算

**初核结论：成立，Medium；05A 完整 TrackingService 已补齐原报告缺少的调用链证据。**

固定基线的目标发送顺序：
1. TrackingService 对每个 Peer 调用 `store.markAttempt(..., reservationAtMs)`，预扣一次 target attempt。
2. 分片发送随后读取 ACK bitmap，并按该快照选择当前窗口缺片。
3. 每个 fragment 都通过 `LanChatTargetDatagramDispatcher.dispatchIfPending()` 进入 target gate。
4. `LanChatTargetDispatchCoordinator.dispatchIfPending()` 在 gate 内检查：若整个 target 已 ACK，返回 false；若 fragmentIndex 已被 ACK 且不是 completionProbe，也返回 false；否则才执行 UDP send。
5. 发送窗口返回 false 时，外层只在 `store.isTargetAcked(messageId, peerId)` 为 true 时调用 `releaseAttemptReservation()`。

问题在于 fragment ACK 只更新分片位图，不会立即把 target 的整体 status 改为 acked。若发送线程读取 bitmap 后，之前在途的 fragment ACK 恰好在 dispatch gate 中先完成，窗口内所有候选 fragment 的 `dispatchIfPending()` 都可能返回 false，实际没有任何 UDP datagram 发出；但外层 `isTargetAcked()` 仍为 false（final chat.ack 尚未到），于是 reservation 不退还，attempt_count 被错误扣减。

同一逻辑也存在于 fallback fragment window：Path B 预扣 attempt 后，逐片调用 `dispatchLanChatTargetPacket()`；若全部被 fragment ACK gate 跳过，代码只在 message-level `isTargetAcked()` 时退款，fragment-level 全部已 ACK 的情况仍可能不退款。

这是“ACK 已到、发送门禁正确跳过数据包”与“attempt 预算退款条件只看 message-level ACK”之间的缺口。高并发/延迟 ACK 竞争下可无发包消耗预算，增加有限重试提前耗尽风险。

建议补充一个可确定复现的测试：先 markAttempt 预扣；让 ACK worker 在 dispatch gate 内把窗口内所有候选 fragment 标记为 ACK；随后执行窗口 dispatch，断言发送回调调用次数为 0、返回 dispatched=false，并验证该 reservation 被精确退款且不覆盖更新的 attempt/ACK 状态。退款必须保留 timestamp CAS，且只有确认本次 reservation 零 datagram 时才退款；一旦窗口已有任何 fragment 发出，预算仍应保留。

## 8. AUD-03-008 — 测试覆盖缺口

**初核结论：部分成立，需拆分，不应把整组测试说成单线程或没有真实运行测试。**

- ReceiveCoordinatorTest 的 ReceiveGate 是 HashSet 实现，没有并发 gate 竞争测试；应补双线程测试。
- WindowPolicyTest 缺少 `1111111101000000` 边界用例；应补。
- PersistenceTest 缺少取消后迟到 ACK 的显式产品语义测试；但该测试应先确定“取消是停止未来发送还是绝对终态”。
- Session test 验证 32 会话上限与 TTL，但没有验证每 sender 配额/单一 sender 耗尽全局配额。
- 本批其他测试包含真实 Robolectric、SQLite 与 loopback DatagramSocket 测试；不能概括为“仅模拟/没有真实运行测试”。

## 9. 03 批初核结论表

| 第三方编号 | 第三方定性 | 我方初核 |
|---|---|---|
| AUD-03-001 | High，ASSEMBLY_BUSY 丢 final ACK | **并发窗口存在；completion probe 可恢复，永久丢 ACK 未证实** |
| AUD-03-002 | High，cancelled 被迟到 ACK 复活 | **与现有“取消只停止未来发送、迟到 ACK 可确认送达”注释一致，不列缺陷；需产品语义确认** |
| AUD-03-003 | Medium，恢复事件跳过 attempt_count<8 | **不成立；恢复方法仅重开已耗尽预算** |
| AUD-03-004 | Medium，窗口边界过早重传 | **成立，Medium** |
| AUD-03-005 | Medium，全局分片会话槽位 pinning | **成立，Medium；限持有共享密钥的认证 Peer** |
| AUD-03-006 | Low，legacy deadline 不一致 | **数据不变量差异成立，当前调度无功能影响，Low** |
| AUD-03-007 | 高可信待验证，attempt 退款边界 | **经 TrackingService 完整调用链补证，成立，Medium** |
| AUD-03-008 | 测试缺口 | **部分成立，按并发、窗口边界、会话配额和取消语义拆分补测** |

## 10. 全局关联与后续

- AUD-03-007 由 05A 完整 TrackingService 补证，现可从待验证升级为已确认的 attempt 预算退款缺口。
- AUD-03-004 应与实际 ACK continuation 一起验证，不能只单测纯策略函数。
- AUD-03-005 的威胁前提是认证 Peer；需在安全模型中明确共享密钥信任边界。
- AUD-03-002 需要产品决定取消语义，不可未经确认就改状态机。
- 03 报告行号错误已记录；本初核以固定基线实际方法为准。

本轮仅新增审计记录；未修改生产源码、未创建修复、未合并、未部署、未构建/安装 APK、未进行真机验收。
