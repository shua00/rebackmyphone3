# U-03 第十阶段：Python completion probe 与 Android Inbox 恢复对照（2026-12-17）

## 1. 验证边界

- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 审计分支：`audit/lan-p2p-third-party-package-20261217`。
- Python：真实 server2 发送恢复 worker `_resume_pending_v2_for_peer()`、真实接收 handler `_handle_authenticated_v2_packet()`、core fragment sender/ACK/SQLite helpers；隔离 sender/receiver 数据库和真实 UDP loopback。
- Android：真实 `LanChatStore` + `LanChatFragmentReceiveCoordinator`，Robolectric API 30/34。
- 30 分钟 TTL 通过把持久化 `expires_at_ms` 设为过去时间确定性模拟；没有等待 30 分钟。
- 最终 ACK 由测试 relay 有意丢弃，以重现网络丢 ACK；fragment ACK 正常通过 UDP loopback。
- 未修改生产 runtime；未部署、未连接真机；Gradle 只执行指定 unit test，不执行 APK assemble；未触发 `.github/workflows/build.yml`。

## 2. 固定基线源码事实

| 文件 | Blob SHA |
|---|---|
| `lan_p2p_core.py` | `b027656adec09dc84125783fd5ac9105fa62fb09` |
| `server2.py` | `a34de7b1cd28ce62858fb3b355f7296106b540ef` |
| `rescue2.py` | `9a2b02abc64fb269cf55671d75c0fcb3c63207f3` |
| `chat.py` | `d76f66c22f6c279730bf5843bfc17bb5a48fa8dd` |
| `LanChatStore.java` | `ab27b72feb19eb1219dd2b907f9380a5ddede8fc` |
| `LanChatFragmentReceiveCoordinator.java` | `d6e35a8d4ec3bf4fa06d74fa8799aa3d08728546` |

### 2.1 Python 发送端

- `send_outgoing_fragment_window()` 在 ACK bitmap 全 1 且 `mark_attempt=True` 时只发送最后一个 fragment，作为 completion probe；不会重新发送整个正文。
- server2 `_resume_pending_v2_for_peer()` 从持久化 Outbox/Peer endpoint 读取 due target，并以 `mark_attempt=True` 调用该 helper。测试实际调用该恢复 worker，而非仅直接调用 helper。
- ACK-driven 后续窗口使用 `mark_attempt=False`，只在已确认窗口边界推进；最终 due recovery 则经 worker 和 retry backoff 门禁。

### 2.2 Python 接收端

- `store_incoming_chat_fragment()` 为 fragment session 设置 30 分钟 `expires_at_ms`；过期后下一次写入会清理 session 和关联 fragments。
- `server2.py`、`rescue2.py`、`chat.py` 的 fragment receive handler 结构一致：先调用 `store_incoming_chat_fragment()`，再调用 `load_incoming_chat_fragments()`；只有缓存数量达到 `fragment_count` 才 assemble、调用 `_claim_chat_message()` 并发送最终 `chat.ack`。
- 这三个 Python handler 在 fragment store 之前都没有像 Android 那样查询已提交的 durable Inbox。若 session 过期，只有尾片的新 session 无法重组完整正文，也就不会再次走到 final ACK 分支。

### 2.3 Android 接收端

- `LanChatStore.storeIncomingFragment()` 在检查/清理 fragment session 前，先查询 durable `lan_inbox`。
- 如果 sender/message/createdAt/body digest 与已提交 Inbox 行匹配，返回 `delivered`，不要求原 fragment session 仍存在。
- `LanChatFragmentReceiveCoordinator.receive()` 对 `delivered` 结果发送 fragment ACK 和 final `chat.ack`，从而支持过期后的 completion probe。

## 3. Python 真实服务 loopback 复现

新增 `tests/test_u03_fragment_expiry_audit.py`。测试构造两个隔离 server2 模块实例：发送端执行真实恢复 worker，接收端执行真实认证 packet handler；sender/receiver 使用独立 SQLite 数据库和 UDP loopback 端口 8887/8888。

执行过程：

1. 发送端持久化长消息，真实发送多个 fragment window；receiver handler 实际接收每个 UDP fragment，写入 SQLite 并返回 fragment ACK；发送端逐项持久化 ACK bitmap，最终 bitmap 全 1。
2. receiver 完成重组，并由真实 `_claim_chat_message()` 写入 `received_chat_messages`。测试 relay 丢弃 final `chat.ack`，模拟最终确认丢失。
3. **TTL 内正向对照**：真实 `server2._resume_pending_v2_for_peer()` 发送尾片 probe；完整 fragment tombstone 仍存在，receiver 返回 complete-duplicate 路径并再次生成 final `chat.ack`。relay 再次丢弃该 ACK。
4. 将 receiver session 的 `expires_at_ms` 设为过去时间，模拟 30 分钟缓存过期。
5. **TTL 后复现**：真实恢复 worker 再次发送尾片 probe；receiver 清除旧 session，只创建含最后一个 fragment 的新 partial session，返回 fragment ACK，但不再重组，也不生成 final `chat.ack`。
6. 再次执行同一恢复 worker，仍只发送尾片；receiver 只返回 fragment ACK，仍无 final ACK。
7. 最终断言：sender bitmap 仍全 1、Outbox target 状态仍为 `sent`；receiver 的完整 `received_chat_messages` 行仍存在，但新 fragment session 只有 1 个尾片。

这证明：**Python sender 的实际恢复 worker 在 TTL 后只能重复发送尾片，而 Python receiver 缺少 durable Inbox duplicate lookup，不能重新发出最终 ACK。** 正文已经到达并持久化；卡住的是 sender 的 delivery confirmation 状态和自动恢复路径。

## 4. Android API 30/34 正向对照

新增 `app/src/test/java/com/example/devicefinder/LanChatFragmentExpiryAuditTest.java`：

- Robolectric API 30、34 各运行一次。
- 真实 `LanChatFragmentReceiveCoordinator` 收齐全部 fragments，调用真实 `LanChatStore.storeIncoming()` 提交 durable Inbox，删除 fragment session。
- 测试 AckSender 故意让第一次 final ACK 发送失败。
- 在超过 `LanChatStore.FRAGMENT_SESSION_TTL_MS` 的时间点，再向 coordinator 提交尾片。
- `LanChatStore.storeIncomingFragment()` 命中 durable Inbox，返回 `delivered`；coordinator 返回 `ALREADY_DELIVERED` 并成功重发 final ACK。
- JUnit XML：`tests=2, skipped=0, failures=0, errors=0`。

Android 正向对照说明 30 分钟 fragment cache TTL 本身并非必然导致该问题；关键差异是 Android 有 durable Inbox fallback，而 Python 没有。

## 5. GitHub Actions 证据

- **最终 Run**：[50096195503](https://github.com/shua00/rebackmyphone3/actions/runs/50096195503)
- head SHA：`20b86ebccc85d5c75f31edc39c9de4faff757272`
- 最终状态：`completed / success`
- 唯一 Job：`Reproduce Python TTL stall and Android Inbox recovery)，所有步骤成功。
- Android：`gradle :app:testDebugUnitTest --tests com.example.devicefinder.LanChatFragmentExpiryAuditTest`，`BUILD SUCCESSFUL`；JUnit API30/34 两项全通过。
- Python：`py_compile` 成功；`Ran 1 test in 0.509s / OK`。
- Artifact：[u03-fragment-expiry-audit-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50096195503/artifacts/17134434764)，ID `17134434764`，SHA-256 `f0799cab5537c8240d062e40ec537f53c337f0d7d453d1f84342a6b4bbdd11f4`，保留至 2026-12-31。包含 Android JUnit XML/HTML、Gradle 日志和 Python loopback 日志。

### 首轮 harness 校准

Run `50095492427` 的第一版 harness 将每个 ACK-driven window 都错误地作为新的 retry attempt，触发生产 retry backoff 门禁，导致测试没有按生产调用顺序推进。已修正为：首个窗口标记 attempt、后续已 ACK 窗口使用 `mark_attempt=False`，最终 probe 通过 due timestamp 模拟 recovery worker 可执行状态；随后进一步把 final probes 改为真实 `server2._resume_pending_v2_for_peer()`。最终 Run `50096195503` 全部通过。首轮失败不计入生产缺陷证据。

## 6. 结论与严重度校准

**U-03：Medium，确认，但限定为 Python 接收端的条件性 final-ACK 恢复缺口。**

触发条件必须同时满足：

1. 长消息全部 fragment ACK 已到达发送端；
2. receiver 已完成组装并持久化正文；
3. final `chat.ack` 丢失；
4. sender 在 receiver 的 30 分钟 fragment session 过期后才恢复/重试。

在此条件下，sender 只发送尾片；Python receiver 无 durable Inbox fallback，不能重组完整正文，也不能再次发 final ACK。Outbox target 会继续保持 `sent`，无法自动转为最终已确认状态。

评级从初步 High 下调为 **Medium**：receiver 已持久化完整正文，当前证据证明的是发送端确认状态无法自愈、可能持续尾片探测/保持未确认，而不是已证实的正文丢失。若后续发现它会导致更广泛的资源耗尽或实际消息丢失，再重新校准严重度。

Android API30/34 已有 Inbox fallback；Python `server2/rescue2/chat.py` 三个 handler 均存在同一缺口。当前实际运行测试覆盖 server2 sender worker + server2 receiver handler；rescue2/chat.py 的同构 handler 通过固定基线源码核对，尚未分别做三服务 runtime 参数化测试。

本阶段只验证根因与影响，不设计或实施修复。后续统一修复设计应考虑：在 fragment cache 过期后，依据 durable Inbox 的 message identity/digest 恢复 final ACK；不能简单无限延长 fragment body 缓存 TTL。

## 7. 隔离复核

- 固定基线 `lan_p2p_core.py`、`server2.py`、`rescue2.py`、`chat.py`、`LanChatStore.java`、`LanChatFragmentReceiveCoordinator.java` 均未修改。
- 新增内容仅为审计测试、专用 workflow、触发 marker 和审计文档。
- 未修改 `.github/workflows/build.yml`，未触发其构建流程。
- 未修改生产 runtime、未修复、未合并、未构建 APK、未部署、未进行真机验收。
