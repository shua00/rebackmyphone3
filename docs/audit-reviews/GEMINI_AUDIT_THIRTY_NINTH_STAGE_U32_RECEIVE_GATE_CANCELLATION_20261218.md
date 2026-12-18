# Gemini 第三十九阶段：U-32 ReceiveGate 并发与取消后迟到 ACK 测试补齐（2026-12-18）

## 1. 结论

U-32 对应 AUD-03-008 的 ReceiveGate 并发/取消 ACK 测试覆盖缺口，并对 AUDIT-04A-07 的测试主题做边界拆分。

本阶段没有确认新的运行时漏洞。新增两项有针对性的回归测试：
1. **ReceiveGate 并发竞争**：两个并发 ingress 在完整分片会话上竞争组装；Path A 持有 gate 并在 Inbox commit 前暂停，Path B 命中 ASSEMBLY_BUSY；Path A commit 后路径变 stale、不发送 final ACK；Path B completion probe 随后利用 durable delivered marker 重发 final ACK。最终 Inbox 仅提交一次。
2. **用户取消后的迟到 ACK**：消息已有发送 attempt 和成功发送 endpoint 后被用户取消，状态进入 expired/cancelled 且不再出现在 pending retry；随后到达的迟到 ACK 仍可将其更新为 delivered。该行为符合代码注释定义的语义：取消停止未来重试，不能撤回已经发出的 UDP 消息；认证 ACK 可以证明先前发送已送达。

**U-32 结论：测试覆盖已针对上述两个具体场景补齐；未发现新的运行时缺陷。** 这是 SQLite/协调器层的确定性回归，不是双真机 UDP、多 socket 或 OEM 路径验收。

## 2. 新增测试

### 2.1 并发 ReceiveGate

文件：`app/src/test/java/com/example/devicefinder/LanChatFragmentReceiveCoordinatorTest.java`

测试：`concurrentCompleteFragmentArrivalsGateSingleInboxCommitAndAllowRecoveryProbe`

执行过程：
1. 使用真实 Robolectric SQLite `LanChatStore` 先持久化完整 fragment session。
2. 两个线程分别模拟 Path A 与 Path B 的重复完成分片 ingress，共享与生产实现一致的 `ConcurrentHashMap.newKeySet()` gate。
3. Path A 先获得 ReceiveGate，在 Inbox commit 前通过 CountDownLatch 暂停。
4. Path B 同时执行真实 coordinator/store 路径，因 gate 已被 Path A 持有而返回 `ASSEMBLY_BUSY`；Path B 不进入 Inbox commit，也不发送 final ACK。
5. 放行 Path A 完成 Inbox commit，再将 Path A ingress 标记为 stale；Coordinator 清理 fragment cache，返回 `INBOX_COMMITTED_STALE`，不发送 final ACK。
6. Path B 的 completion probe 再次到达，命中 durable delivered marker，返回 `ALREADY_DELIVERED` 并发送 final ACK；不重复写 Inbox、不重建 fragment cache。

断言覆盖：两条 ingress 各自的 fragment ACK、单次 Inbox commit、Path B 的 ASSEMBLY_BUSY、Path A stale commit、cache 清理、completion probe final ACK 恢复和 Inbox exactly-once。

### 2.2 用户取消与迟到 ACK

文件：`app/src/test/java/com/example/devicefinder/LanChatStorePersistenceTest.java`

测试：`lateAuthenticatedAckCanCompleteAlreadySentMessageAfterUserCancellation`

执行过程：
1. 建立固定收件目标，记录一次 attempt 和 successful send endpoint。
2. 用户取消后确认 Outbox 为 `expired / cancelled`，且不再出现在 pending retry 查询。
3. 对同一已发送目标应用迟到 ACK，确认消息状态变为 `delivered`，terminal_reason 清空，目标 ACK 进度完整。

这验证的是 durable store 状态语义；不等同于本测试直接运行 TrackingService 的真实 ACK ingress、Socket、endpoint admission 或 HMAC 网络路径。

### 2.3 已有窗口覆盖的归属

- fragment selective retransmission/window 边界已由 U-10 单独验证，不在 U-32 重复计数。
- AUD-03-002 “取消消息被 ACK 复活”不能仅凭 expired/cancelled 状态转 delivered 就认定为缺陷；现有代码明确允许已发送消息的迟到认证 ACK 完成投递。
- AUDIT-04A-07 中关于全仓库源码字符串断言比例、重复测试定义及测试质量治理的更广泛主题不由本阶段两项测试关闭，仍需独立统计/审计。

## 3. CI 结果

- 最终 Run：[50218636507](https://github.com/shua00/rebackmyphone3/actions/runs/50218636507)
- head SHA：`345ff4a0a3173595e6261e90269893ba58c8a63e`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Gradle：`BUILD SUCCESSFUL in 1m 2s`。
- `LanChatFragmentReceiveCoordinatorTest`：**15 tests / 0 failures / 0 errors / 0 skipped**。
- `LanChatStorePersistenceTest`：**40 tests / 0 failures / 0 errors / 0 skipped**。
- 合计：**55 tests / 0 failures / 0 errors / 0 skipped**。
- Artifact：[u32-receive-gate-cancel-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50218636507/artifacts/17192795507)，ID `17192795507`，SHA-256 `3f8cc266dbbb70b23ca9eb6c8e7fdb9489e1cacee71eed620ab6a1344be3b118`。

## 4. 当前生产源码适用性核验

当前生产分支 `feature/lan-p2p-v2-only` HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`。

- `LanChatStore.cancelPendingMessage()` 与 `LanChatStore.acknowledge()` 在 audit/production 两侧方法体完全一致。
- TrackingService 的 ReceiveGate 实现两侧相同：以 ConcurrentHashMap-backed Set 的 `add(receiveKey)` / `remove(receiveKey)` 实现原子占用与释放。
- `LanChatFragmentReceiveCoordinator.java` 整体 blob 不同：audit branch 有额外的 FragmentSessionLoader 测试 seam 和 complete-session precheck；生产分支直接 load rows 后检查数量。本阶段测试调用的仍是相同签名的默认 coordinator overload。两侧从 `receiveKey` / `gate.tryAcquire` 开始，到 assemble、Inbox commit、fragment cache delete、stale ingress check、final ACK 和 gate release 的核心尾部代码逐字一致。
- 因此测试直接覆盖了当前生产实现共有的 ReceiveGate/commit/recovery 关键路径，但没有证明生产 coordinator 在所有不同 fragment 写入交错下的行为，也没有运行真实 TrackingService socket ingress。

## 5. 评级与边界

- **运行时漏洞：本阶段未确认。**
- **测试治理：** AUD-03-008 中“ReceiveGate 竞争和 stale commit 后 completion probe”测试缺口已补；“取消后迟到 ACK”语义有独立回归保护。
- **剩余边界：** 没有通过 barrier 强制两个不同的最后分片同时进入 SQLite 写事务；没有真实双 listener/socket、不同线程池和物理 Wi-Fi/AP 双路径；没有 OEM 真机测试。不得把本轮描述为真实网络并发集成。
- **AUDIT-04A-07：** 测试质量主题仍未关闭；源码字符串断言比例、重复测试方法/覆盖质量需要单独统计，不能因本阶段两个行为测试通过就宣布全仓测试质量问题解决。

## 6. 生产隔离

- 只新增/修改 audit branch 测试、专用 workflow、marker 与审计文档；未修改 production runtime、协议、数据库 schema、依赖或生产 workflow。
- 生产 `.github/workflows/build.yml` 未触发；未合并、未构建/安装 APK、未部署或真机验收。
- 固定审计基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。

## 7. 下一步

继续 U-33。U-32 的并发/取消语义证据应纳入最终综合矩阵；在 U-01..U-38 全量验证结束前，不提前实施零散 runtime 补丁。
