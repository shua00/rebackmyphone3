# U-04 第十一阶段：Python completed fragment session 全局槽位耗尽验证（2026-12-17）

## 1. 验证边界

- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 审计分支：`audit/lan-p2p-third-party-package-20261217`。
- 直接执行真实 `lan_p2p_core.fragment_chat_message()` 与 `store_incoming_chat_fragment()`，使用隔离 SQLite 数据库和确定性 `now_ms`。
- 验证 completed session 保留、全局 32 槽位上限、跨 `receiver_scope` 共享、不同 peer 被拒绝，以及 TTL 清理后的恢复。
- 本轮没有进行真实 UDP 发送；U-04 是 SQLite 存储/容量边界，实际生产服务 handler 在 U-03 阶段已验证会把完整分片交给该 store，且完成后不删除 Python fragment session。
- 未修改生产 runtime；未部署、未连接真机；未触发 `.github/workflows/build.yml`。

## 2. 固定基线源码事实

- `MAX_CHAT_FRAGMENT_SESSIONS = 32`
- `CHAT_FRAGMENT_SESSION_TTL_MS = 30 * 60 * 1000`
- `MAX_CHAT_FRAGMENT_CACHE_CHARS = 2 * 1024 * 1024`
- 新 session 创建前执行 `SELECT COUNT(*) FROM lan_chat_fragment_sessions`，不带 `receiver_scope` 或 `sender_peer_id` 过滤。
- 缓存容量检查执行 `SELECT SUM(LENGTH(fragment_data)) FROM lan_chat_fragments`，同样不按 scope 或 peer 隔离。该 2 MiB 指 base64 `fragment_data` 字符量，不是原始消息正文总字节。
- completed session 不删除 `lan_chat_fragment_sessions` 或 `lan_chat_fragments`；保留完整分片数据，直到固定 TTL 到期。新 session 到达时才执行 `DELETE ... WHERE expires_at_ms<=?`。
- 达到 32 sessions 或 2 MiB cache-char cap 时，store 返回 `rejected`；没有 LRU、completed-session early cleanup 或 per-peer quota。

### 默认数据库共享边界

- `server2.py` 默认使用同目录 `chat_dedup.sqlite3`。
- `rescue2.py` 的 `DF_RESCUE_DB_PATH` 默认值也是同目录 `chat_dedup.sqlite3`。
- 因此在默认配置下，server2/rescue2 的不同 `receiver_scope` 共用同一组 32 个 fragment sessions 和 2 MiB cache-char budget；若 `DF_RESCUE_DB_PATH` 被显式改为独立路径，则容量池随数据库分离。
- `chat.py` 默认使用独立 `chat_history.sqlite3`，除非通过环境变量改为共享路径。

## 3. 真实 SQLite 运行复现

新增 `tests/test_u04_fragment_session_cap_audit.py`：

1. 使用同一个 sender peer，在单一 SQLite DB 中交替创建 `server2` 和 `rescue2` scope 的 32 个不同长消息 session。
2. 每条消息由真实 `fragment_chat_message()` 生成两个合法 fragment；通过真实 `store_incoming_chat_fragment()` 写入两片并完成重组状态。
3. 每个 session 都返回 `completed`，但 32 个 session row 与 64 个 fragment row 均保留；每个 session 的 `expires_at_ms` 都是首次接收时间 + 30 分钟。
4. 查询确认 32 个 session 全部属于同一个 sender peer、横跨两个 receiver scopes；总 base64 cache chars 远低于 2 MiB，因此本复现单独触发的是 32-slot cap，而不是 byte cap。
5. 第 33 个新 message 来自另一个 peer、使用第三个 receiver scope，第一片即返回 `rejected`；数据库仍保持 32 sessions/64 fragments，没有淘汰旧 completed session。
6. 将旧 sessions 的 `expires_at_ms` 设为过去时间，再通过真实 store 写入新消息；store 的正常 TTL cleanup 删除旧 session，新消息第一片返回 `stored`，数据库只剩一个新 session/fragment。

因此，**单个已认证 peer 可以在一个数据库中填满全部 32 个 session 名额，并让其他 peer 的新长消息在 TTL 到期前无法开始接收**。即使这些 32 条消息都已经完成、正文已由服务层持久化，fragment payload 仍占据完整槽位。

## 4. Android 对照

U-03 第十阶段的 Android API30/34 测试已验证：`LanChatFragmentReceiveCoordinator` 在 durable Inbox commit 后调用 `deleteIncomingFragmentSession()`。因此 Android 虽然也有 32 session/2 MiB 上限，但正常完成并提交 Inbox 的会话不会像 Python 一样长期保留完整 fragment payload。

这不代表 Android 对 incomplete-session flood 没有风险；Android 的全局槽位/发送者隔离属于独立 U-12，不与本 U-04 Python completed-session retention 混为一项。

## 5. GitHub Actions 证据

- **最终 Run**：[50097426405](https://github.com/shua00/rebackmyphone3/actions/runs/50097426405)
- head SHA：`d1cb5defd1cc7c31f04296937d1b89f65c47ed43`
- 最终状态：`completed / success`
- 唯一 Job：`Reproduce global completed-session slot exhaustion`，所有步骤成功。
- Python 3.13.18；`py_compile` 成功；`Ran 1 test in 0.274s / OK`。
- Artifact：[u04-fragment-session-cap-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50097426405/artifacts/17136477524)，ID `17136477524`，SHA-256 `6a6ec4266ca84d674ec5787cf3d8119631ccc27ce9b7814da9a0b2eea2d3e1a1`，保留至 2026-12-31。

## 6. 结论与严重度

**U-04：Medium，确认，限定 Python completed-session retention。**

- 完成的 fragment session 保留完整 fragment payload 30 分钟。
- 32 个全局槽位跨 receiver_scope 共享，没有 per-sender quota，也没有 completed-session early cleanup。
- 单个已认证 peer 可以占满全部槽位，导致其他 peer 的新长消息被拒绝，直到 TTL cleanup。
- 2 MiB base64 cache-char 上限也在同一全局数据库范围执行；本轮 runtime 测试隔离并确认 32-slot cap，未单独把 cache-char 容量填满。
- 严重度维持 Medium：影响窗口内的新长消息接收可用性，但有硬上限且 TTL 到期可回收；短消息路径不依赖该 fragment session 表。

U-04 与 U-03 根因相关但影响不同：U-03 是 TTL 后无法恢复 final ACK；U-04 是 TTL 前 completed payload 长期占用全局容量。不能把两者简单合并，也不能靠无限延长 TTL 解决。

本阶段只验证，不设计或实施修复。后续统一方案需要同时考虑 ACK recovery 的持久化证据与 fragment payload 的释放/配额公平性。

## 7. 隔离复核

- 固定基线 `lan_p2p_core.py`、`server2.py`、`rescue2.py`、`chat.py` 和 Android 主源码均未修改。
- 新增内容仅为审计测试、专用 workflow、触发 marker 和审计文档。
- `.github/workflows/build.yml` 未修改、未触发。
- 无生产修复、无合并、无 APK、无部署、无设备测试。
