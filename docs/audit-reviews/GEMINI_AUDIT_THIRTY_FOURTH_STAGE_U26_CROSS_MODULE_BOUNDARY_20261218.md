# Gemini 第三十四阶段：U-26 跨模块持久化与消息完成边界核验（2026-12-18）

## 1. 范围与结论

本阶段对应 Gemini AUD-05-006。只核验其可在固定源码基线与隔离 CI 中验证的子项：
- Android SQLite 持久化层的多 helper / 多连接并发与事务原子性；
- Python Outbox 独立 SQLite connection 并发及 recipient snapshot 幂等；
- Android 分片消息在 Inbox 已持久化后收到迟到尾部分片时，完成 ACK 能否重放且不重建 partial session；
- 将已有 Android/Python 核心回归、U-28 loopback 与 U-23 schema 契约纳入同一隔离回归批次。

**本阶段结论：AUD-05-006 的 SQLite 并发子项获得直接运行证据；分片完成 ACK 子项获得 coordinator + SQLite 测试证据；跨端 wire-level 对称性和目标 OEM 真机行为仍未完成。U-26 维持 Pending，不认定为已确认生产缺陷。**

## 2. 固定基线与隔离边界

- 固定审计源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- Android `LanChatStore.java`、Python `lan_p2p_core.py` 与三服务源码均按该基线核验；本阶段没有修改 runtime。
- 所有新增测试、workflow、marker、报告只提交到 `audit/lan-p2p-third-party-package-20261217`。
- 生产分支 `feature/lan-p2p-v2-only` 与生产基准 `3fd17977792e273d9822a66073762afbdc2f658b` 比较结果为 `identical`，ahead 0 / behind 0。
- `.github/workflows/build.yml` 未触发；没有 APK build、deploy、install 或现场真机测试。

## 3. Android SQLite 直接并发测试

新增 `LanChatStoreMultiHelperConcurrencyAuditTest.java`，通过两个独立 `LanChatStore` helper 实例连接同一隔离 SQLite DB，并以 CountDownLatch 同步竞争：

1. **recipient snapshot 冻结**：两个 helper 同时为同一 message ID 提交不同单 peer snapshot。两个调用均成功返回，但最终 target 仅有一个，且只可能来自一个获胜事务；第三个 peer 的幂等重入不能扩展已冻结 target 集。
2. **Inbox 重复写入**：两个 helper 并发写入相同 receiver/sender/message/payload，最终仅一条 durable Inbox row；同一 message identity 携带冲突 body 被拒绝。
3. **attempt reservation CAS**：两个 helper 对同一 target/endpoint/timestamp 并发调用 `markAttempt`，恰有一个获准，attemptCount 为 1；随后 ACK 可使 target 成为最终 acked。

源码核对补充：
- `LanChatStore` 启用 SQLite WAL。
- `enqueueWithRecipientSnapshot`、`markAttempt`、`releaseAttemptReservation`、`storeIncoming` 使用 SQLite transaction。
- `markAttempt` 使用条件 UPDATE 对状态、attempt cap、endpoint 与 backoff 做原子准入；`releaseAttemptReservation` 用 endpoint + reservation timestamp + RESERVED 状态做精确 CAS。
- `storeIncoming` 采用唯一键冲突忽略后回读 body，区分同内容重复与冲突内容。

这证明了测试所覆盖 SQLite 行为，不等于覆盖任意多进程部署、磁盘 I/O 故障、OEM SQLite 实现差异或所有事务路径。

## 4. Python SQLite 并发直接测试

新增 `tests/test_u26_cross_module_concurrency_audit.py`：
- 两个并发调用各自打开独立 SQLite connection，竞争同一 message ID、不同固定 recipient。
- 验证最终仅保留一个 winner snapshot，不会把两个调用者的 recipient union。
- 再以第三个 recipient 幂等重入，确认既有 snapshot 不扩展。

此外，同一 workflow 执行既有 `tests/test_lan_p2p_core.py`（338 tests）、U-28 loopback（4 tests）和 U-23 schema bootstrap（3 tests），全部通过。它们是 Python core / loopback / schema 回归，不是 Android 与 Python 真实互发的跨语言 socket 测试。

## 5. 分片完成 ACK 边界

在 `LanChatFragmentReceiveCoordinatorTest` 增加 8,700-byte / 29-fragment 场景：
- 全部分片到达后，Inbox commit 一次，final `chat.ack` 发出一次，partial fragment session 清理；
- 随后模拟已在途的尾部分片再次到达；
- 每个迟到重复分片得到 fragment ACK，并从 durable Inbox 识别为 ALREADY_DELIVERED，重放 final `chat.ack`；
- Inbox 不重复 commit，partial session 不被重建。

另有 `LanChatStoreDeliveredFragmentTest` 和既有 coordinator/store tests 一起运行。该测试是 coordinator + SQLite 行为测试，不是实际 Android DatagramSocket 到 Python service 的端到端消息传输，也不证明无线丢包现场必然按同样顺序发生。

## 6. CI 结果

专用 workflow：`.github/workflows/u26-cross-module-boundary-audit.yml`，仅由审计分支 marker `.audit/U26_CROSS_MODULE_BOUNDARY_RUN` 触发。

- 最终 Run：[50193049748](https://github.com/shua00/rebackmyphone3/actions/runs/50193049748)
- head SHA：`251ac20242489cd50b12ddb99d066f3d773b18b4`
- 状态：`completed / success`；唯一 Job 的所有步骤终态 success。
- Gradle：`BUILD SUCCESSFUL`。
- Android JUnit：10 个测试类合计 **91 tests，0 failures，0 errors，0 skipped**。
- Python：U-26 concurrency 1 test、lan_p2p_core 338 tests、U-28 loopback 4 tests、U-23 schema 3 tests，全部 `OK`。
- Artifact：[u26-cross-module-boundary-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50193049748/artifacts/17179558557)，ID `17179558557`，SHA-256 `00ac6263f85e6de29b19381466b7beea4a0616097eac018382243d776cd4b668`。

## 7. 尚未关闭的证据缺口

1. **跨端 wire-level 对称性**：本阶段比对了 Android `LanP2pProtocol` 与 Python `encode_packet/decode_packet` 的字段、类型、长度和 schema 规则，但没有新增同一组 golden datagram 在 Android encode → Python decode、Python encode → Android decode 的双向 byte-level/HMAC 测试。U-01 的 canonicalization 差异必须继续独立处理，不能用本阶段 Python core 测试替代。
2. **真实多路径路由**：没有在多个活动 Network、热点 AP、VPN 并存条件下让 Android 与 chat.py/rescue2.py/server2.py 真正交换 peer.hello / peer.ack / chat.fragment，并验证接收 socket、源 endpoint、ACK 与 route binding。
3. **OEM 设备行为**：现有 2026-12-13 ZTE / Note8 / Redmi 4X 历史日志可作背景线索，但不是本轮固定基线构建的现场验收；不能据此宣称 U-26 真机子项完成。需补充目标 ROM、构建 SHA、接口/路由快照、长消息分片与 ACK 时间线、发送端/接收端配对日志。
4. **故障矩阵**：尚未直接覆盖 SQLite busy/locked、进程异常退出/重启、WAL checkpoint、磁盘空间耗尽和服务多进程共享同一数据库的部署拓扑。

## 8. 评级与下一步

- SQLite 多 helper 并发与关键 CAS：本阶段测试缺口关闭；未观察到本次测试场景中的 recipient union、重复 Inbox 行或双重 attempt reservation。
- 分片迟到重复：coordinator/store 层确认 durable Inbox 可驱动 final ACK 重放；仍需真实 UDP 跨服务验证。
- AUD-05-006 总体：**Pending / 未验证边界**，不是已确认缺陷。当前证据不足以支持“SQLite 并发不安全”或“Android/Python 协议已完全对称”的结论。
- 下一步：先完成 U-26 双向 golden packet/HMAC 与至少一个真实 socket 跨模块场景；OEM 多路径验收需独立现场证据。完成前不得关闭 U-26。
