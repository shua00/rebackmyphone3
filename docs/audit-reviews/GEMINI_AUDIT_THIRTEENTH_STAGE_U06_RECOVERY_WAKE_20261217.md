# U-06 第十三阶段：recovery worker idle wake 缺口验证（2026-12-17）

## 1. 验证边界

- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 审计分支：`audit/lan-p2p-third-party-package-20261217`。
- 实际启动 `server2.py`、`rescue2.py`、`chat.py` 各自的 `_retry_deferred_v2_peer_recoveries()` worker 线程。
- worker 使用真实 `scan_recovery_peer_snapshot()`、due peer 查询、`process_recovery_work_batch()` 与各服务真实 `_resume_pending_v2_for_peer()`；仅包装 scan 入口计数。
- 使用真实 `send_chat_v2()`（rescue2/chat.py）和 `send_server2_v2_chat_from_outbox()`（server2）写入 Outbox 并执行初次发送；UDP socket 用可记录 `sendto()` 的 fake socket，discovery destination 固定为 loopback。
- 用可观察的 Event wrapper 确认 worker 实际进入 `wait(None)`；没有用 sleep 轮询代替 worker 状态。
- 未修改生产 runtime；未部署、未连接设备；未触发 `.github/workflows/build.yml`。

## 2. 固定基线源码事实

### 2.1 Recovery worker idle 行为

- 三个服务的 worker 在完成当前 recovery scan 后，调用 `next_outgoing_retry_due_at_ms()`。
- 当 Outbox 没有待重试 target 时，该函数返回 `None`。
- `recovery_scan_wait_timeout_seconds(None)` 返回 `None`，worker 进入 `_V2_RECOVERY_WAKE_EVENT.wait(None)`，即无定时上限的 idle wait。
- 新 Outbox 写入数据库不会自动改变已经阻塞的 Event；必须由发送路径或其他网络/ACK事件显式 `.set()` 才能唤醒 worker。

### 2.2 发送路径差异

- `server2.py` 的 `send_server2_v2_chat_from_outbox()` 在初次发送/发现广播后调用 `_wake_retry_scheduler()`，该函数会 set recovery wake Event。
- `rescue2.py` 的 `send_chat_v2()` 持久化 Outbox、执行初次发送，但该发送路径没有 set recovery wake Event。
- `chat.py` standalone `send_chat_v2()` 同样持久化 Outbox 并执行 discovery broadcast/active-peer send，但不 set recovery wake Event。
- 因此 rescue2/chat.py 的新 Outbox 可能在 worker 已经 `wait(None)` 后写入；没有其他 peer/ACK/network 事件时，worker 不会重新 scan，也不会按 Outbox backoff 发起后续 retry。

## 3. 实际 worker + 真实 sender path 验证

新增 `tests/test_u06_recovery_wake_audit.py`。测试为三个服务分别建立隔离 SQLite DB，并插入一个 active known peer（endpoint 127.0.0.1:8888）。

每个服务均执行：

1. 启动真实 `_retry_deferred_v2_peer_recoveries()` worker，Event 初始唤醒一次，让 worker 完成空 Outbox scan。
2. 通过 Event wrapper 确认 worker 随后进入 `wait(None)`；此时 scan count=1。
3. 调用服务真实发送函数，持久化带固定 peer target 的 Outbox，并通过 fake UDP socket 完成初次发送。
4. 读取数据库确认 Outbox row 已存在。

### 3.1 rescue2

- 调用真实 `rescue2.send_chat_v2(body, [peer_ip])`。
- 初次发送成功，Outbox 已持久化。
- 发送路径没有 set wake Event；200ms 内 scan count 仍为 1，worker 继续 idle wait(None)。
- 模拟一个后续外部 wake，worker 才进行第二次 scan，并由真实 recovery worker 向 active peer endpoint 发出 due retry。

### 3.2 chat.py standalone

- 以 `DF_CHAT_MODE=standalone` 导入并调用真实 `chat.send_chat_v2(body, display_name, message_id)`。
- 初次 discovery/active-peer send 成功，Outbox 已持久化。
- 发送路径没有 set wake Event；scan count 仍为 1。
- 后续手动 wake 后，worker scan 并通过真实 recovery path 发出 due retry。

### 3.3 server2 positive control

- 持久化 fixed-target Outbox，并调用真实 `server2.send_server2_v2_chat_from_outbox()`。
- 发送路径自动 set recovery wake Event；worker scan count 从 1 增至 2。
- 再次将 target attempt 标记为 due 并 wake，真实 worker 发出后续 retry。
- 该正向对照证明测试捕获的是发送路径缺少 wake，而不是 worker 本身不能被唤醒或不能执行 retry。

测试使用 fake UDP socket，观察的是真实 worker 的发送调用/数据报记录，不声称完成真实网络对端 ACK 或端到端投递。

## 4. GitHub Actions 证据

- **最终 Run**：[50099731398](https://github.com/shua00/rebackmyphone3/actions/runs/50099731398)
- head SHA：`a968e5b79ff51f98b376cbc16fa8473f385279df`
- 最终状态：`completed / success`
- 唯一 Job：`Reproduce idle recovery worker wake gap`，所有步骤成功。
- Python 3.13.18；`py_compile` 成功；`Ran 1 test in 1.522s / OK`。
- Artifact：[u06-recovery-wake-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50099731398/artifacts/17137603035)，ID `17137603035`，SHA-256 `00ff2d8f75d49cb521515e5f7115962b8f018535884de30d811923b8f75e37fc`，保留至 2026-12-31。

### 初版 harness 范围升级

Run `50099267940` 首版已证明 idle worker 不会因 rescue2/chat.py 新 Outbox 自动醒来；第二版加入 active known peer，并验证后续手动 wake 会触发真实 worker 向 peer 发送 due retry。最终结论以 Run `50099731398` 为准。

## 5. 结论与严重度

**U-06：Medium，确认，限定 rescue2 与 chat.py standalone sender path。**

- 新 Outbox 在 worker 已经进入 `wait(None)` 后创建时，rescue2/chat.py 的发送路径不会主动唤醒 recovery worker。
- 如果没有 peer/ACK/network 事件或进程重启等其他 wake source，worker 不会重新 scan；已持久化消息可能只完成首次发送/发现广播，后续自动 retry 延迟到其他事件发生。
- server2 具有 `_wake_retry_scheduler()` 正向实现，证明同一 worker 架构可以在 Outbox 创建后及时触发 scan。
- 该问题不表示 Outbox 数据丢失；消息仍在 SQLite，且后续任意有效 wake 可触发 recovery。影响是无响应/发送失败场景下自动 retry 可能无限期等待，因此维持 Medium。

本阶段只验证，不设计或实施修复。统一修复设计时应考虑所有 Outbox 创建入口是否都能发出 wake，并确保 Event 与 retry deadline 竞态下不会丢失唤醒。

## 6. 隔离复核

- 固定基线 `lan_p2p_core.py`、`server2.py`、`rescue2.py`、`chat.py` 未修改。
- 新增内容仅为审计测试、专用 workflow、触发 marker 和报告。
- `.github/workflows/build.yml` 未修改、未触发。
- 无生产修复、无合并、无 APK、无部署、无设备测试。
