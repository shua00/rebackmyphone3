# Gemini LAN P2P 第三阶段：U-28 / U-36 隔离确定性实验

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 依据源码：`lan_p2p_core.py`、`chat.py`、`rescue2.py`；Git blob 与固定基线一致。
- 目标：对 U-28 lease 查询缺口和 U-36 跨进程 ACK 同步边界做可重复的隔离实验。
- 重要限制：实验在本会话隔离 Python 环境执行，未 checkout/import 项目模块；使用从固定基线逐字摘取的 SQL 谓词/结构与等价进程交错模型。**它们不是项目测试、不是生产函数端到端测试，也不是 CI。**

## 1. 阶段结论

第三阶段完成两项隔离实验：

- **U-28：SQL 级复现成功。** 同一 Peer 记录为 `status='active'` 但 `lease_expires_at=0`（已过期）时，固定基线的 `load_pending_outgoing_for_peer()` 查询仍返回该 Peer 的 endpoint 和消息正文；对照 `load_active_pending_targets()` 的 active+lease 查询返回 0 行。说明首次发送与恢复查询的准入条件不一致确实存在于 SQL 层。
- **U-36：跨进程同步窗口模型复现成功。** 进程 A 持有自己的 `threading.RLock`，模拟 UDP send 成功后、写入 `last_sent_endpoint` 前暂停；进程 B 持有另一把独立 RLock，仍可读取共享 SQLite 并按固定 ACK predicate 得到 no-match。随后 A 写入 endpoint。说明模块级锁无法跨进程保护 send→persist 临界区；但是否在当前部署中形成可达业务故障，仍取决于同一数据库、相同 sender_scope/message/peer 组合和真实 ACK 时序。

**本阶段没有证明 U-36 会导致错误 ACK 接受；模型展示的是 ACK 可能在 provenance 写入前被拒绝。**

## 2. U-28 隔离 SQL 实验

### 2.1 固定基线代码依据

`lan_p2p_core.py`：
- `load_pending_outgoing_for_peer()` 第 961–989 行：JOIN `lan_peers` 取得 endpoint，where 条件检查消息状态、目标 ACK 状态、重试次数和 backoff；没有 `p.status='active'` 或 `p.lease_expires_at>now`。
- `load_active_pending_targets()` 第 1810–1830 行：明确包含 `p.status='active' AND p.lease_expires_at>?`。
- `chat.py` 第 448 行和 `rescue2.py` 第 818 行调用 recovery loader；随后遍历返回行，使用返回 endpoint 构造消息并调用 `send_outgoing_packet()` 或 `send_outgoing_fragment_window()`。这两条调用链在 loader 与 send 之间没有再次执行 lease predicate。

### 2.2 实验 fixture

使用 SQLite 内存数据库，创建与生产查询涉及列等价的 `lan_outbox`、`lan_outbox_targets`、`lan_peers` 表。插入：
- 一条待发送消息，正文为 `sensitive body`；
- 一条未 ACK 的目标记录；
- Peer endpoint `10.0.0.9:8888`，status=`active`，lease_expires_at=`0`（明确过期）。

分别执行固定基线 loader SQL 与首次发送 helper SQL（使用固定基线 where 谓词）。

### 2.3 结果

| 查询 | 返回行数 | 结果 |
|---|---:|---|
| `load_pending_outgoing_for_peer` 等价 SQL | 1 | 返回过期 endpoint 和消息正文 |
| `load_active_pending_targets` 等价 SQL | 0 | lease 门禁阻止首次发送 |

运行输出：
```
U28 expired-lease fixture: loader_rows=1 active_dispatch_rows=0
U28 loader row endpoint/body: ('10.0.0.9', 8888)
```

### 2.4 结论边界

这证明查询准入缺口，不等于已观察到真实 UDP datagram。虽然已审查 chat.py/rescue2.py loader 后的发送链，仍未在真实项目模块中执行过期 lease→恢复 worker→socket send 的集成测试，也没有证明实际环境中存在 IP 重分配或第三方收到正文。

U-28 维持 **Medium、源码/调用链确认 + 隔离 SQL 复现**。下一步应在独立测试 DB 与 loopback UDP socket 中运行真实 loader/worker 函数，断言过期 lease 不产生 datagram；再测试有效 lease、过期后重新 challenge、endpoint 变化和 long-fragment 路径。

## 3. U-36 跨进程 ACK 隔离实验

### 3.1 固定基线代码依据

`lan_p2p_core.py`：
- 第 9 行：`_ACK_ENDPOINT_LOCK = threading.RLock()`。
- 第 1898–1918 行：`send_outgoing_packet()` 在进程内锁内执行 UDP `sendto()`，再调用 `record_successful_send_endpoint()` 持久化成功 endpoint。
- 第 2040–2062 行：`outgoing_ack_endpoint_matches()` 在同一模块锁内读取 `last_sent_endpoint` 并比较 ACK 来源。
- 这些代码的锁只在当前 OS 进程内有效。SQLite 的事务/数据库锁不自动扩展成对“sendto 到 endpoint 写入”整个外部网络临界区的跨进程互斥。

### 3.2 实验模型

使用两个独立 OS 进程和同一 SQLite 文件：
- 进程 A 创建自己的 RLock，模拟 sendto 成功后暂停，尚未写入 `last_sent_endpoint`。
- 进程 B 创建自己的 RLock；A 暂停时，B 执行与生产 `outgoing_ack_endpoint_matches()` 相同的 endpoint predicate。
- B 完成读取后，A 才写入 endpoint。

### 3.3 结果

```
U36 modeled cross-process ACK interleaving:
[('ack_match=False', 'sender_persisted')]
final_endpoint=10.0.0.9:8888
```

进程 B 在 A 仍持有自身 RLock 时成功进入，并在 endpoint provenance 写入前读到 no-match。A 随后完成持久化。

### 3.4 结论边界

- 实验确认的是 Python 进程内锁的作用域，以及共享 SQLite 上一个可能的读写时序窗口。
- 实验没有导入/调用项目的真实 `send_outgoing_packet()` 和 `outgoing_ack_endpoint_matches()`。
- 没有证明部署中的两个服务会使用相同 sender_scope；若 sender_scope 不同，ACK SQL predicate 会隔离记录。
- 没有证明 ACK 会错误接受，也没有证明被拒绝后重试不能恢复。
- 因此 U-36 继续保持 **条件性可靠性风险、业务影响未确认**，不得升级为安全漏洞。

下一步若要做生产级验证，必须先确定是否存在同一 DB + 同一 sender_scope 的多进程拓扑，再用两个真实 worker 进程、loopback UDP socket 和同步屏障捕获 sendto→persist 窗口，并测量 ACK 重试/最终交付结果。

## 4. 本阶段执行与证据清单

| 项目 | 结果 |
|---|---|
| 固定基线源码检查 | 完成 |
| U-28 等价 SQL 隔离实验 | 通过，复现 loader 仍返回过期 Peer |
| U-36 两进程 RLock/SQLite 时序模型 | 通过，复现进程 B 可在 A 持锁时读到未写入 provenance |
| 项目真实 Python 模块测试 | 未执行 |
| loopback UDP 集成测试 | 未执行 |
| server2/rescue2/chat.py 多进程拓扑确认 | 未完成 |
| GitHub Actions / CI | 未启动 |
| Android build / APK / 真机 | 未执行 |

CI 工作流 `.github/workflows/build.yml` 在文件头明确标注 `do not start this workflow`。本阶段遵守该限制，没有 dispatch 或触发 workflow。也没有新增测试文件、修改生产代码或测试代码。

## 5. 给 Google AI 的阶段性技术评价补充

1. U-28 是高价值的路径差异发现：首次发送有 lease gate，而恢复发送查询缺少同等门禁；但影响级别仍需真实 socket 验证，不能仅凭 SQL 结果宣称已发生明文泄露。
2. U-36 对锁作用域的判断成立；真正有价值的审计表述应限定为“同进程线程互斥不能保护跨进程 send→persist 窗口”，而不是笼统声称共享 SQLite 一定导致 ACK 错乱。
3. 本阶段验证了审计中一个重要纪律：隔离 SQL/进程模型能证明机制，不足以代替生产函数测试。报告必须标记测试层级、实际调用对象、环境和未覆盖因素。
4. Gemini 报告中涉及跨服务共享数据库时，应同时提供 sender_scope、DB path、进程模型证据。只证明多个模块导入同一个 helper，不能推导它们共享同一条 ACK provenance 记录。

## 6. 下一步建议

先完成 U-28 的真实项目函数 + loopback UDP 集成测试；U-36 先查明三服务 DB path 与 sender_scope 是否可能重叠，只有确认拓扑可达后才做真实多进程竞态测试。不要先改生产实现，也不要用新增锁掩盖尚未证实的部署条件。
