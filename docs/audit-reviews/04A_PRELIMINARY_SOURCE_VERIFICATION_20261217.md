# LAN P2P 第三方审计：04A 固定基线独立初核

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计材料分支：`audit/lan-p2p-third-party-package-20261217`
- 第三方报告：`docs/audit-reports/04A_GEMINI_REPORT_RAW_20261217.md`
- 性质：我方固定基线独立初核；不构成修复授权或最终统一审计结论。
- 生产代码未修改；未合并、部署、构建 APK、安装或开展真机验收。

## 1. AUDIT-04A-01 — 分片会话过期后 completion probe 只重发尾片

**初核结论：成立，High；这是当前 Python 服务消息可靠性链路中的实质性死锁风险。**

固定基线 `send_outgoing_fragment_window()` 在 outgoing fragment bitmap 全 1 时：
- ACK 驱动调用（`mark_attempt=False`）不发送；
- 恢复/重试调用（`mark_attempt=True`）只发送最后一个分片，作为 completion probe。

固定基线 `store_incoming_chat_fragment()` 在每次写入前删除过期的 `lan_chat_fragment_sessions`。新到达的尾片会创建新 session，只含最后一个分片，返回 `stored`，而不是完成重组。它没有先按 message_id 查询已持久化的完整 Inbox/消息去重记录并据此重发最终 ACK。

服务层（chat.py/rescue2.py/server2.py）收到分片后先存 fragment，再尝试完整组装；若 cached 数量不等于 fragment_count 就返回，不发送 final chat.ack。它们没有在成功入 Inbox 后调用 core 删除 completed fragment session 的 API；completed session 作为带完整分片数据的 tombstone 保留 30 分钟。

触发路径：
1. 接收端收到所有分片并逐片 ACK，但最终 chat.ack 丢失，或 Inbox 提交失败/进程在提交前退出。
2. 30 分钟后接收端 session 过期清理。
3. 发送端通过 peer recovery 事件重开 exhausted retry epoch，bitmap 仍全 1，于是只发送最后一个分片。
4. 接收端创建仅含尾片的新 session，无法重组；发送端再次收到 fragment ACK，bitmap 仍全 1，再次只发送尾片。

因此该状态不会自行恢复完整消息。若 Inbox 已成功提交，core 仍不在 fragment ingress 入口查询 Inbox 去重记录；过期后同样不能仅凭尾片重新发出 final ACK。此项成立，High。

## 2. AUDIT-04A-02 — persist_outgoing_message 未创建 lan_peers 基础表

**初核结论：独立原语的初始化前提不自洽属实；生产服务已在 worker 启动时调用 ensure_outbox_retry_schema，第三方 High 定级不成立，暂列 Low API 契约/冷启动顺序风险。**

`persist_outgoing_message()` 自行创建 `lan_outbox` 与 `lan_outbox_targets`，不创建 `lan_peers`。而 `load_pending_outgoing_for_peer()` 会 JOIN `lan_peers`。因此在空数据库上仅调用 persist 后立即调用 pending 查询，确实可能出现 no such table。

但固定基线 chat.py、rescue2.py、server2.py 的 recovery worker 启动路径都会先调用 `ensure_outbox_retry_schema()`，其中创建 `lan_peers`；worker 未就绪时不会执行 pending 查询。因此报告描述的直接调用序列不是已证明的生产服务调用链。建议明确函数前置条件或让 persist 调用统一 schema initializer，但不按 High 生产故障处理。

报告还提及无外键级联造成孤儿行；当前核心 Outbox 清理是否会产生孤儿需要看具体清理路径，单凭缺少 FK 不能证明实际发生，列为低优先级存储治理建议。

## 3. AUDIT-04A-03 — 多个 bool API 静默吞掉存储异常

**初核结论：错误分类/可观测性缺口成立，Medium/Low 边界；尚未证明会造成不可恢复的消息丢失。**

`record_peer()`、`complete_peer_challenge()`、`acknowledge_outgoing_message()`、`record_successful_send_endpoint()` 等函数在异常时返回 False，而模块其他持久化函数会抛 `LanP2PStorageError`。调用方因此无法区分参数/业务拒绝与 SQLite lock、磁盘或权限异常。

实际服务调用多数会 fail-closed：peer 记录失败时不发 peer.ack；challenge 完成失败时不加入恢复队列；ACK 失败会等待重复 ACK/重试。当前未证明这些失败会被当作“空数据”继续发送到不可信端点，但它会隐藏数据库故障并延迟恢复。建议统一错误契约并加日志/指标，优先级 Medium（可观测性/可靠性），不是身份校验绕过。

## 4. AUDIT-04A-04 — 广播 challenge nonce 在窗口期可被同一 peer_id 多次消费

**初核结论：复用路径属实；风险依赖共享密钥信任模型及 endpoint 语义，暂列 Medium 条件性身份/路由稳定性风险。**

`send_startup_peer_beacon()` 记录 `expected_peer_id=""` 的广播 nonce。 `complete_peer_challenge()` 对空 expected_peer_id 不做 peer ID/IP/port 绑定，也只在 expected_peer_id 非空时删除 challenge 行。因此相同 nonce 在 TTL 内可被多个 peer.ack 使用；相同 peer_id 从另一个 endpoint 再次响应时会覆盖 `lan_peers` 当前 endpoint。

这不是普通未认证 LAN 节点可触发：peer.ack 仍需共享 HMAC secret。真正的风险是所有持有同一共享密钥的节点可使用广播 nonce 声称 peer_id，并在有效窗口内覆盖该 peer 的单 endpoint 记录。若同一设备多网卡响应属于预期行为，则当前 last-writer-wins 会造成 endpoint flapping；若 peer_id 必须代表唯一设备，则需要每设备身份凭据或记录每个 (peer_id, endpoint) 的验证结果，不能仅靠删除广播 nonce（那会阻止其他不同 peer 响应同一广播）。

建议先明确广播发现的身份信任模型和多端点数据模型，再设计修复。不能简单把广播 nonce 改成一次性全局消费。

## 5. AUDIT-04A-05 — completed fragment session 保留 30 分钟并占用全局容量

**初核结论：成立，Medium 可用性/资源公平性风险。**

固定基线常量为 `MAX_CHAT_FRAGMENT_SESSIONS=32`、`CHAT_FRAGMENT_SESSION_TTL_MS=30min`、`MAX_CHAT_FRAGMENT_CACHE_CHARS=2MiB`。每次新会话先统计全表 session 数；达到 32 就拒绝新会话。完成重组后 core 返回 `completed`，保留 session 与全部 Base64 fragment 数据作为 30 分钟 tombstone，以便重复尾片触发 final ACK。服务层组装并提交消息后没有删除该 session 的调用。

因此 32 条已完成长消息可以占满全局 32 个槽位；完成消息的 fragment data 也继续占用全局 2MiB cache。其他 sender/receiver scope 也共享这两个全局计数/缓存总量。后续新长消息会被拒绝，直到 TTL 清理。

这是一种为 ACK 恢复而做的 tombstone 设计，但保留完整正文且不区分 sender，容量代价过高。建议成功提交 Inbox 后保留轻量 digest tombstone（不保留 fragment data），并采用较短 ACK 重复窗口或有界容量策略；保留足够信息让重复尾片能重发 final ACK。

## 6. AUDIT-04A-06 — BoundedPacketDispatcher submit/close TOCTOU

**初核结论：成立，Medium 并发丢包风险。**

`submit()` 先检查 `_closed.is_set()`，调用 `start()` 后再 `put_nowait()`；`close()` 只设置 closed event 并 join worker，不与 submit 的 check+enqueue 使用同一锁。worker 循环条件为 `not closed or not queue.empty()`。

可发生：
1. submit 通过 closed 检查并完成 start；
2. close 设置 closed；
3. worker 看到队列空且 closed，退出；
4. submit 随后 put_nowait 成功并返回 True；
5. 该 item 留在无人消费的 queue。

这会让调用方误以为入队成功，实际数据包被遗弃。关闭时 0.1 秒 get timeout 本身只是轮询延迟，不是主要问题。修复需要把 closed 检查与 enqueue 和 close 的状态切换原子化；测试必须用 barrier 确定性控制交错。

## 7. AUDIT-04A-07 — 测试断言/服务层 pending 风险

**初核结论：拆分后大部分风险被 04B/05A 补证关闭；测试质量问题仍成立。**

- `load_pending_outgoing_for_peer()` SQL 本身没有过滤 `status='active'` 与未过期 lease，但固定基线服务层只在 peer.ack 通过 `complete_peer_challenge()` 后把 peer 加入 recovery work set；peer.hello 只记录 suspect、回 peer.ack 并发起反向 challenge，不直接触发 pending send。故“收到未验证 HELLO 即向 suspect endpoint 发正文”的待验证风险在当前调用链中未证实，关闭。
- 01B 已独立量化 `tests/test_lan_p2p_core.py` 中大量 `.read_text()`/源码断言；测试质量盲区成立，但不能说所有测试均为静态测试。
- 测试应覆盖上述完成会话 TTL、全局槽位占用、同一广播 nonce 多 endpoint、dispatcher submit/close 交错，以及恢复扫描是否只处理已验证 peer。

## 8. PENDING-04A-02 — _ACK_ENDPOINT_LOCK 仅进程内锁

**初核结论：跨进程锁事实成立；当前具体竞态未证明。**

server2 与 rescue2 默认同目录共享 `chat_dedup.sqlite3`，但两者使用不同的 `sender_scope`（`server2` / `rescue2`）、不同的 UDP 监听端口和各自的 message_id；chat.py 默认另用 `chat_history.sqlite3`。ACK endpoint 查询和更新均按 sender_scope/message_id/peer_id 隔离，ACK 返回到对应发送服务监听端口。当前未证明 server2 与 rescue2 会对同一 sender_scope/message row 并发执行 sendto→last_sent_endpoint 关键区间。

共享 SQLite 文件仍可能发生普通写锁竞争，但 busy_timeout=10s；这不等同于报告提出的跨进程 ACK endpoint TOCTOU。暂不列缺陷，需在实际部署覆盖 DF_CHAT_DB_PATH/DF_RESCUE_DB_PATH 的情况下再核验。

## 9. 04A 初核结论表

| 第三方编号 | 第三方定性 | 我方初核 |
|---|---|---|
| 04A-01 | High，过期会话后 completion probe 永久死锁 | **Python 条件性确认，Medium**；Android durable Inbox fallback 可恢复，正文已持久化，主要影响发送端确认状态 |
| 04A-02 | High，缺少 lan_peers 基础表 | **独立 API 前置条件问题；生产服务已初始化 schema，Low** |
| 04A-03 | Medium，存储异常静默返回 False | **成立为错误可观测性/可靠性缺口，Medium/Low** |
| 04A-04 | Medium，广播 nonce 可重复消费 | **成立为条件性身份/路由稳定性风险，依赖信任模型** |
| 04A-05 | Medium，completed session 占用全局槽位 | **成立，Medium** |
| 04A-06 | Medium，dispatcher close/submit race | **成立，Medium** |
| 04A-07 | Low，测试盲区及 suspect 路由风险 | **测试盲区成立；suspect 发送风险由服务层调用顺序关闭** |
| PENDING-04A-01 | 未验证 peer 可能被恢复发送 | **当前服务层只在成功 challenge 后调度恢复，未证实** |
| PENDING-04A-02 | 跨进程 ACK endpoint lock | **共享 DB 事实成立；不同 scope/port 下具体竞态未证明** |

## 10. 后续

- 04A-01 与 03 Python fragment recovery 同根因：fragment bitmap 全 ACK 后只发送尾片，receiver session 过期且 Inbox/dedup 不可查询时无法恢复；在总台账合并为一个“完成探测依赖短期 fragment session”根因。
- 04A-05 是同一 tombstone 设计的容量后果，需与 04A-01 一起设计：轻量 ACK tombstone 既能重发 final ACK，又不应保留 2MiB fragment body/32 slots。
- 04A-06 可独立修复与测试。
- PENDING-04A-01 由 04B 服务调用链补证关闭；PENDING-04A-02 保留部署配置验证项。

本轮仅新增审计记录；未修改生产源码、未创建修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 11. U-03 第十阶段运行验证后的范围与评级校准（2026-12-17）

第十阶段报告 `docs/audit-reviews/GEMINI_AUDIT_TENTH_STAGE_U03_FRAGMENT_TTL_20261217.md` 与最终 Run [50096195503](https://github.com/shua00/rebackmyphone3/actions/runs/50096195503) 已将 04A-01 从静态推断升级为运行证据，并修正原始 High 评级。

- Python 真实 server2 sender recovery worker `_resume_pending_v2_for_peer()` + receiver handler `_handle_authenticated_v2_packet()` 已通过 SQLite/UDP loopback 复现：所有 fragment ACK bitmap 为 1、正文已提交到 `received_chat_messages`、final `chat.ack` 丢失；TTL 内 completion probe 可重发 final ACK；fragment session 过期后，同一 worker 只发尾片，receiver 仅建立单片 partial session 并发 fragment ACK，不再生成 final ACK。
- Android API 30/34 的真实 `LanChatStore` + `LanChatFragmentReceiveCoordinator` 正向对照通过：首次 final ACK 故意失败后，超过 TTL 再收到尾片仍能从 durable Inbox 命中并重发 final ACK。
- Python `server2.py`、`rescue2.py`、`chat.py` 三个 receiver handler 结构相同；本轮实际运行覆盖 server2，另外两者通过固定基线源码交叉核对，尚未分别做 runtime 参数化测试。
- **最终评级改为 Medium、限定 Python receiver**：正文已持久化，现有证据证明的是 final delivery confirmation 无法在 TTL 后自动恢复、sender target 留在 `sent`，不是正文丢失。触发依赖 final ACK 丢失且 sender 恢复晚于 30 分钟 TTL。
- U-04 completed fragment session 的缓存占用/槽位容量后果仍是独立 finding，不与 U-03 合并；统一修复设计时应一起考虑，但不能用无限延长 fragment body TTL 代替 durable Inbox fallback。

本节 supersede 第 9 节初核表中 04A-01 的 High 评级；未修改生产源码，未实施修复。


## 12. U-04 第十一阶段 SQLite 容量复现（2026-12-17）

第十一阶段报告 `docs/audit-reviews/GEMINI_AUDIT_ELEVENTH_STAGE_U04_FRAGMENT_CAP_20261217.md` 与最终 Run [50097426405](https://github.com/shua00/rebackmyphone3/actions/runs/50097426405) 将 04A-05 从源码推断升级为真实 SQLite store 运行证据。

- 使用真实 `fragment_chat_message()` 和 `store_incoming_chat_fragment()`，同一个 sender peer 在同一 SQLite DB 中交替创建 server2/rescue2 scope 的 32 个双片 completed sessions。
- 32 个 session rows 和 64 个 fragment rows 全部保留 30 分钟；session count 与 cache-char sum 查询不按 receiver_scope/sender_peer_id 隔离。
- 在 base64 cache-char 总量远低于 2 MiB 的情况下，第 33 个不同 peer、第三个 receiver scope 的新 session 仍返回 `rejected`，证明单独的全局 32-slot cap 已足以造成拒绝服务。
- 将 session expiry 设为过去时间后，下一次真实 store 调用先清理旧 sessions，再接受新会话。
- **评级维持 Medium**：这是有硬上限、TTL 可回收的长消息接收可用性/公平性风险；单个已认证 peer 可占用所有全局槽位 30 分钟。2 MiB 上限是 `LENGTH(fragment_data)` 的 base64 字符量，本轮源码确认其全局查询，但没有单独将该 byte/char cap 压满。
- Android 对照：U-03 第十阶段已实际验证 coordinator 在 durable Inbox commit 后删除 completed fragment session；Android 的 incomplete-session flood 属 U-12，不与 Python completed-session retention 混并。

本节仅新增证据与评级说明，不实施修复。


## 13. U-05 第十二阶段 dispatcher 竞态与生产生命周期校准（2026-12-17）

第十二阶段报告 `docs/audit-reviews/GEMINI_AUDIT_TWELFTH_STAGE_U05_DISPATCHER_SHUTDOWN_RACE_20261217.md` 与最终 Run [50098298765](https://github.com/shua00/rebackmyphone3/actions/runs/50098298765) 已通过确定性 barrier test 复现 submit/close 交错：

- ACK、peer-control、message 三个 lane 均可在 submit 已通过 closed 检查、尚未入队时暂停；close 设置 closed 并 join 全部 workers 后，恢复 submit 仍返回 True，任务留在 queue、handler 不执行。
- 正常 close 前 submit 被消费；close 后 submit 返回 False，两个控制测试通过。
- server2/rescue2/chat.py 均在 UDP listener 收到并 decode packet 后直接调用 dispatcher.submit；listener 没有在 decode 后、submit 前再次检查 stop event。
- 三服务 dispatcher close 只出现在 atexit/KeyboardInterrupt shutdown 生命周期；没有证据显示正常运行中会 close/reopen。shutdown 路径没有先 join UDP listener，因此最后一个已收到、正在处理的 datagram 仍有竞态窗口。
- 该竞态只影响服务关闭瞬间的 in-flight packet；对端未收到 ACK 后可重试。**评级从初步 Medium 下调为 Low / shutdown-only**，不视为正常运行期间的常态消息丢失。

本节 supersede 第 9 节 04A-06 的初步 Medium 评级。未修改生产源码、未实施修复。
