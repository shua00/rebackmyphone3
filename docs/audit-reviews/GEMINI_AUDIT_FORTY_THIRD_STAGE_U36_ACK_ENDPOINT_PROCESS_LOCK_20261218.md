# Gemini 第四十三阶段：U-36 ACK endpoint process-local lock 与服务 scope 隔离验证（2026-12-18）

## 1. 结论

U-36 对应 04A-02 / 04B-06 的条件性跨进程 ACK endpoint race。

**机制确实存在，但当前预期多服务拓扑不会让 server2/rescue2 竞争同一 Outbox row：**
- `_ACK_ENDPOINT_LOCK` 是模块级 `threading.RLock`，只在当前 Python 进程内有效。
- 本阶段用真实独立 spawn 子进程复现：进程 A 持有 lock，在 UDP sendto 与 successful-send endpoint 写入之间暂停；进程 B 即使访问同一个 SQLite 文件、同一个 sender_scope/message/peer，也不会被进程 A 的 RLock 阻塞，并会在 endpoint 尚未提交时读到 ACK route mismatch。
- 同一进程中的 ACK reader 则会等待 RLock，等 send 成功 endpoint 记录后再读取，得到匹配结果。
- 但当前生产默认部署中，server2.py 与 rescue2.py 虽然共用同目录的 `chat_dedup.sqlite3`，却分别使用 sender_scope/receiver_scope `server2` 与 `rescue2`；chat.py 默认使用独立 `chat_history.sqlite3`，scope 为 `chat.py`。
- `outgoing_ack_endpoint_matches`、`record_successful_send_endpoint` 均按 sender_scope + message_id + peer_id 查询；`record_peer` 按 receiver_scope + peer_id 作为逻辑键。server2/rescue2 不会因共享 DB 文件而读取/覆盖对方的 Outbox endpoint 或 peer row。

因此：
- **同一 scope 多进程共享同一 DB**：跨进程锁窗口真实存在，条件性风险确认。
- **当前 server2 + rescue2 预期双服务部署**：DB 文件共享，但 scope 隔离，未发现跨服务 ACK endpoint 误判或 peer type 覆盖证据。
- 评级为 **Low / conditional concurrency design boundary**，不是已确认当前部署漏洞。

## 2. 跨进程竞态复现

新增 `tests/test_u36_ack_endpoint_process_lock_audit.py`。

### 2.1 同 scope 两进程窗口

测试 `test_process_local_lock_does_not_cover_same_scope_cross_process_send_window`：

1. 创建 file-backed SQLite Outbox row，scope=`server2`，预留 target attempt，endpoint 仍未写入 `last_sent_endpoint`。
2. 父进程线程调用真实 `send_outgoing_packet()`，fake socket 的 `sendto()` 在 lock 内阻塞。
3. 使用 multiprocessing `spawn` 启动独立 Python 进程；子进程导入自己的 `lan_p2p_core`，调用真实 `outgoing_ack_endpoint_matches()`。
4. 子进程没有共享父进程的 threading.RLock，立即查询同一 DB/同一 scope，读到 endpoint 尚未提交，返回 false。
5. 父进程释放 sendto，`send_outgoing_packet()` 写入 successful-send endpoint 并释放锁。
6. 父进程同进程 ACK reader 等待 lock 后返回 true。

这确认 RLock 的保护边界是 process-local；SQLite 文件共享本身不会把 Python RLock 变成跨进程锁。

### 2.2 server2/rescue2 scope 隔离

测试 `test_server2_and_rescue2_sender_scopes_isolate_shared_database_rows`：

- 同一个 SQLite 文件分别建立 `server2` 与 `rescue2` 的 Outbox rows；
- 两个 scope 对各自 message/peer/endpoint 均匹配；
- 用 rescue2 scope 查询 server2 message、或反向查询，均返回 false；
- 同一 peer_id 在 receiver_scope=`server2` 与 `rescue2` 下可分别保留 android/desktop peer_type，互不覆盖。

## 3. 当前生产多服务拓扑核验

当前生产分支 `feature/lan-p2p-v2-only` 的相关默认配置：

| 服务 | 默认 DB | sender_scope | receiver_scope |
|---|---|---|---|
| chat.py | `chat_history.sqlite3` | `chat.py` | `chat.py` |
| rescue2.py | `chat_dedup.sqlite3` | `rescue2` | `rescue2` |
| server2.py | `chat_dedup.sqlite3` | `server2` | `server2` |

- server2/rescue2 默认 DB 文件相同；chat.py 默认 DB 文件不同。
- Outbox endpoint 查询与写入都带 sender_scope；peer upsert 使用 receiver_scope + peer_id，因此同一 DB 文件不会自动造成 scope 交叉。
- 三个服务的 ACK handler 都使用自身固定 scope 调用 core helper；没有发现将 server2 ACK 以 rescue2 scope 写入或反向读取的调用点。
- 若未来启动同一服务的两个实例、或将相同 sender_scope 配置给多个进程并指向同一 DB，跨进程竞态将重新适用；当前默认配置没有这种证据。

## 4. CI 结果

- 最终 Run：[50220917292](https://github.com/shua00/rebackmyphone3/actions/runs/50220917292)
- head SHA：`6019df0754d85333d6bdc9fbd83b1ad3f42490e6`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Python：**2 tests / OK**，包含独立 spawn process 与 file-backed SQLite。
- Artifact：[u36-ack-endpoint-process-lock-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50220917292/artifacts/17192643619)，ID `17192643619`，SHA-256 `1d57d7c4f86fb25d2ecb6a81a270564332e928ec36c83bb5b305db2d60815958`。

## 5. 当前生产源码适用性

- 当前生产 `lan_p2p_core.py` 中 `send_outgoing_packet()`、`outgoing_ack_endpoint_matches()`、`record_successful_send_endpoint()` 与 audit branch 函数体完全一致。
- 当前生产 chat.py、rescue2.py、server2.py 的 DB path 与 scope 行已逐项核对。
- 本测试复现的是 core helper 的跨进程同步边界；没有启动完整 server2/rescue2 进程或真实 UDP sockets，也没有证明当前默认双服务部署发生过该竞态。

## 6. 评级与建议

- **评级：Low / conditional concurrency design boundary**。
- 当前 intended topology 不需要为 server2/rescue2 共享 SQLite 文件而强行引入全局锁；它们的 sender/receiver scopes 已隔离相关记录。
- 若未来支持同一 sender_scope 的多进程实例，不能依赖 module-level RLock；应考虑 DB lease/claim token、跨进程 file lock，或确保同 scope 只由单进程持有。
- 不建议在当前审计阶段改动 runtime；将“同 scope 多进程”列入部署约束和未来扩展检查。

## 7. 生产隔离

- 仅新增 audit branch multiprocessing tests、专用 workflow、marker 和文档；未修改 runtime、数据库 schema 或生产 workflow。
- 生产 `.github/workflows/build.yml` 未触发；未合并、未构建/安装 APK、未部署或真机验收。

## 8. 下一步

继续 U-37；U-36 保留为条件性风险，不把当前 server2/rescue2 默认双服务运行误报为跨进程数据竞争漏洞。
