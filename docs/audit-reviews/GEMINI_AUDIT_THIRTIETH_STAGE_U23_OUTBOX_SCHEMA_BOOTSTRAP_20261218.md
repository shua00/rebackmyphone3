# U-23 Python Outbox / lan_peers schema bootstrap 前置条件验证

- 日期：2026-12-18
- 统一发现编号：U-23
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 结论：`persist_outgoing_message()` 确实只创建 `lan_outbox` 与 `lan_outbox_targets`，不创建 `lan_peers`；独立调用后直接执行 `list_due_outgoing_peers()` 会因缺少 `lan_peers` 而抛出存储错误。但 chat.py、rescue2.py、server2.py 三个生产服务的 listener startup 均在启动 recovery worker 前执行 `ensure_outbox_retry_schema()`；worker 自身也在 scan 前重试 ensure。当前调用链未发现可达的 schema-ordering 缺陷。

## 1. API 前置条件

固定基线 `lan_p2p_core.py`：
- `persist_outgoing_message()` 创建/迁移 `lan_outbox` 和 `lan_outbox_targets`，事务内固定 recipients；不创建 `lan_peers`。
- `list_due_outgoing_peers()` 查询时 LEFT JOIN `lan_peers`，若该表不存在会抛出 `LanP2PStorageError`。
- `ensure_outbox_retry_schema()` 是完整 retry/recovery schema bootstrap，创建 `lan_peers`、outbox tables 并迁移 target columns。
- 因此 `persist_outgoing_message()` 的契约不是“独立完成全部 recovery schema”；在任何 recovery scan 前必须 ensure schema。

## 2. 三服务真实调用链源码核对

### chat.py
- 消息发送路径调用 `persist_outgoing_message()`。
- UDP listener 完成 bind 并发布 `UDP_LISTENER_SOCKET` 后调用 `_start_v2_recovery_retry_worker()`。
- worker starter 先调用 `ensure_outbox_retry_schema(CHAT_DB)`，再启动线程。
- `_retry_deferred_v2_peer_recoveries()` 在 schema-ready 标志为 false 时再次 ensure；ensure 成功后才调用 `scan_recovery_peer_snapshot()`。

### rescue2.py
- 消息发送路径调用 `persist_outgoing_message()`。
- UDP listener bind/publish 后调用 recovery worker starter。
- starter 与 worker 的 ensure-before-start / ensure-before-scan 顺序与 chat.py 一致，DB path 为 `_CHAT_DEDUP_DB`。

### server2.py
- Web chat persistence 路径调用 `persist_outgoing_message()`。
- UDP listener bind/publish 后调用 recovery worker starter。
- starter 与 worker 在 scan 前 ensure，DB path 为 `CHAT_DEDUP_DB`。

因此，即使消息发送路径在 listener/recovery worker 尚未启动前先创建了 outbox tables，恢复 worker 也不会在 `lan_peers` schema 未初始化时开始 due-peer scan。若 startup ensure 失败，worker 的 schema-ready gate 会在后续扫描前重试；不会把缺表错误当成空队列。

## 3. 执行测试

测试：`tests/test_u23_schema_bootstrap_audit.py`

专用 workflow：`.github/workflows/u23-outbox-schema-bootstrap-audit.yml`

marker：`.audit/U23_OUTBOX_SCHEMA_BOOTSTRAP_RUN`

3 个 Python unittest：
1. 使用全新 SQLite DB 调用真实 `persist_outgoing_message()`，确认只创建 outbox/outbox_targets、不创建 lan_peers；直接调用 due-peer loader 触发 `LanP2PStorageError`；执行 ensure 后 lan_peers 出现且 due-peer scan 正常返回。
2. 对 chat.py、rescue2.py、server2.py 做 AST 调用顺序验证：UDP listener bind/publish 在 worker start 之前；worker starter ensure 在 thread start 之前；recovery worker ensure 在 scan 之前。
3. 核验三个 service 的 persistence、recovery worker 与 scan 代码路径彼此分离，防止将 persist helper 的 schema 边界误读成 worker 可在未 ensure 时扫描。

首轮 CI 的 AST 测试把 UDP startup caller 误当成 worker starter，导致三项 service subtests 失败；这属于审计测试的函数选择错误。已修正为按函数名精确定位 worker starter 并完整重跑。修正后 3/3 tests passed。

## 4. CI 证据

- 首轮失败（测试自身选择错误）：[Run 50188115289](https://github.com/shua00/rebackmyphone3/actions/runs/50188115289)，不作为生产缺陷证据。
- **最终 Run**：[50188200695](https://github.com/shua00/rebackmyphone3/actions/runs/50188200695)
- Head：`c82f24a59d91ef4ad93c3454e21b1b22f125bddb`
- 状态：`completed / success`
- 唯一 job：`Verify outbox schema bootstrap preconditions`，所有步骤终态 success。
- Python：3.12.16；`Ran 3 tests` / `OK`。
- Artifact：[u23-schema-bootstrap-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50188200695/artifacts/17178676193)，ID `17178676193`，SHA-256 `9aa699ccd46386b760a87d93e6bdb117ce49771a6aa494337551fd97bb566a31`，保留至 2027-01-01。

## 5. 评级与限制

- **API 前置条件：确认。** persist helper 不创建 lan_peers；单独调用后立即 due scan 会失败。
- **生产调用链：未发现缺陷。** 三个服务都在 worker 启动前 ensure，并在 worker scan 前提供 retry ensure gate。
- **评级：Low / schema bootstrap contract verified；不是当前可达运行时故障。**
- **限制：** 三服务启动顺序采用 AST 源码契约测试，没有在同一进程中动态启动 chat.py/rescue2.py/server2.py 并故意制造 schema ensure 失败；实际 service integration / Windows 多进程启动压力未在本批执行。

## 6. 生产隔离

仅新增审计测试、workflow、marker 和报告；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。

## 7. 下一步

继续 U-24：核对 server2/rescue2/chat.py 在服务进程启动时的 schema bootstrap、DB path/receiver_scope 隔离与 worker singleton 状态是否存在跨服务共享或初始化顺序差异。U-23 不单独修复，留待全量审计后的统一根因归并。
