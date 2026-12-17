# Gemini LAN P2P 第四阶段：U-36 部署可达性与 U-28 恢复入口再核验

日期：2026-12-17

## 1. 固定范围与限制

- 固定生产源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 只读取该 commit 的 `chat.py`、`rescue2.py`、`server2.py`、`lan_p2p_core.py`。
- 只新增/更新审计分支文档；不改业务源码或测试源码。
- 不执行项目测试、loopback UDP、CI、Android build/APK、部署或真机测试。
- `.github/workflows/build.yml` 顶部标注 `do not start this workflow`；本阶段未启动任何 workflow。

## 2. U-36：ACK endpoint 锁跨进程风险的真实部署可达性

### 2.1 数据库路径与进程边界

| 服务 | 固定基线数据库路径配置 | 默认文件名 | sender_scope |
|---|---|---|---|
| `server2.py` | `CHAT_DEDUP_DB = os.path.join(dirname(__file__), "chat_dedup.sqlite3")` | `chat_dedup.sqlite3` | `server2` |
| `rescue2.py` | `DF_RESCUE_DB_PATH` 可覆盖；默认脚本目录下文件 | `chat_dedup.sqlite3` | `rescue2` |
| `chat.py` | `DF_CHAT_DB_PATH` 可覆盖；默认脚本目录下文件 | `chat_history.sqlite3` | `chat.py` |

`server2.py` 与 `rescue2.py` 默认路径在脚本同目录部署时指向同一个 SQLite 文件；二者是不同 Python 服务进程/入口，但其 Outbox 行通过不同的 `sender_scope` 隔离。`chat.py` 默认使用不同文件，也允许显式配置覆盖路径。

### 2.2 ACK 与发送调用链

- `send_outgoing_packet()` 在 `_ACK_ENDPOINT_LOCK` 内执行 UDP `sendto()`，随后持久化 `last_sent_endpoint`。
- `outgoing_ack_endpoint_matches()` 在同一模块锁内查询 `sender_scope + message_id + peer_id + endpoint`。
- 三个服务分别传入固定 scope：`server2`、`rescue2`、`chat.py`；各自 ACK handler 也使用本服务对应的 scope。
- 因此，虽然 server2/rescue2 在同目录默认可能共享 SQLite 文件，但正常拓扑下它们不会用相同 scope 查询对方 Outbox 行；`chat.py` 也有独立 scope。

### 2.3 结论与评级修正

上一阶段双进程模型证明了 Python `RLock` 不跨 OS 进程，以及“相同 DB、相同 sender_scope、相同消息”的 ACK 查询可能穿过另一个进程的 sendto→endpoint 持久化窗口。但固定基线的正常服务分工将 scope 分别限定为 server2/rescue2/chat.py，当前没有证据表明常规三服务拓扑会让两个进程同时处理同一 scope 的同一 Outbox 行。

因此：
- **U-36 不应描述成 server2 与 rescue2 共用 DB 就会触发。** 共享 DB 本身不足以成立，scope 必须同时重合。
- 目前只保留为**低优先级、部署条件性并发边界**：例如同一服务被重复启动、同一 scope 被多个进程实例共用同一 DB，或未来架构把同 scope 的发送与 ACK 接收拆到不同进程。
- 不认定当前默认三服务部署已存在 ACK 丢失、错误接受或最终交付失败。
- 若后续部署确认每个 scope 始终只有一个进程，U-36 可从运行时风险清单关闭，保留为架构约束/测试建议。

## 3. U-28：恢复发送入口的 lease 检查再核验

### 3.1 SQL 层事实

`load_pending_outgoing_for_peer()` 的 SQL 根据 Outbox 状态、target ACK 状态、attempt/backoff 和 peer endpoint 取待重试行；SQL 本身没有 `p.status='active'` 或 `p.lease_expires_at > now` 条件。

对照：
- `list_due_outgoing_peers()` 的常规恢复扫描分支包含 `p.status='active'` 与 `p.lease_expires_at > now`。
- `load_active_pending_targets()` 的首次发送路径也包含 active + unexpired lease 条件。
- `list_known_peer_snapshot()` 是历史身份快照，会返回状态/lease 字段，但不主动过滤过期 Peer。

### 3.2 服务层入口

- `rescue2.py` 的 `_resume_pending_v2_for_peer()` 调用 `load_pending_outgoing_for_peer()`，随后直接使用返回的 endpoint 构造短消息或分片发送；本函数内没有第二次 lease predicate。
- `server2.py` 对应恢复发送路径同样调用该 loader 并继续进入发送函数。
- `chat.py` 也使用该 loader；其独立模式发送路径与服务端模式需分别按实际运行模式理解。
- 恢复 worker 的常规 due-peer 扫描上游有 active + lease 筛选；但 loader 自身没有重复校验，且从扫描/挑战确认到实际 UDP dispatch 之间存在时间窗口。

### 3.3 结论与评级

第三阶段等价 SQL fixture 证明 loader 查询可返回过期 lease 的 Peer；本阶段调用链再核验发现，上游常规 due-peer 扫描会先筛选 active + unexpired lease。因此不能把“loader 返回 expired peer”直接等同于“正常恢复 worker 必然发送给 expired peer”。

仍存在的具体边界是：Peer 在上游扫描/挑战确认后、loader 读取或 UDP dispatch 前 lease 到期，恢复入口没有在最终发送前重新校验 lease；loader 也被其他调用路径复用，不能仅依赖单一上游前置条件作为函数契约。

- U-28 保留为 **Medium / lease-expiry race and helper-contract gap**，但触发条件收窄为“恢复流程中 lease 在准入与实际发送之间失效，或调用者绕过 active-peer 前置筛选”。
- 第三阶段隔离 SQL fixture 不是生产模块复现；本阶段仍未证明真实 UDP 发包发生在 lease 已过期之后。
- 最终闭环仍需真实项目函数测试：构造 active peer → lease 在 scan 后过期 → 执行恢复 dispatch，断言不会向旧 endpoint 发包；并提供 active lease 正向控制、lease 刷新/endpoint 变化和短消息/分片覆盖。

## 4. 本阶段结论

1. U-36 已完成数据库路径、scope 与服务边界核对：正常服务 scope 分离，不能仅凭共享 SQLite 推断跨进程竞态可达；评级建议降为 Low/条件性架构风险。
2. U-28 完成 SQL 与服务层上游准入再核验：上游扫描有 lease gate，但最终恢复 dispatch 缺少独立 lease 再验证；风险收窄，不撤销。
3. 没有执行真实项目模块测试、loopback UDP、项目测试、CI、构建、APK、部署或真机验收。
4. 没有修改生产/测试源码；生产分支不在本阶段写入范围。

## 5. 下一阶段建议

优先为 U-28 建立仅限审计分支的真实模块测试 harness，覆盖“scan 后 lease 过期”竞态与正向控制。由于当前 workflow 明确禁止启动，不得以 CI 作为本阶段验证手段；先在隔离环境中验证测试 harness 的可运行性，再单独评估是否需要用户授权解除 CI 限制。U-36 暂不投入修复，除非部署证据显示同一 scope 由多个进程共享。
