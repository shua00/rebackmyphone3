# LAN P2P 第三方审计：04B 固定基线独立初核

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计材料分支：`audit/lan-p2p-third-party-package-20261217`
- 第三方报告：`docs/audit-reports/04B_GEMINI_REPORT_RAW_20261217.md`
- 性质：我方独立服务层源码初核；不是修复授权或最终统一审计结论。
- 生产代码未修改；未合并、部署、构建 APK、安装或开展真机验收。

## 0. 第三方行号核对

04B 报告若干服务方法引用行号与固定基线不一致。例如：
- `rescue2.send_chat_v2()` 实际约第 1375 行开始，报告引用 1303–1315；
- rescue2 `_handle_upload_log()` 实际约第 696 行，报告引用 397–412；
- server2 收到 chat.ack 并调用 `record_peer(..., "android", ...)` 实际约第 2030 行，报告引用 1430–1434；
- server2 `send_server2_v2_chat_from_outbox()` 实际约第 2203 行开始。

因此以下以固定基线实际函数和调用链为准，不沿用第三方报告行号。

## 1. AUD-04B-01 — 定向未知 Peer 的通配符正文发送

**初核结论：核心安全/可靠性问题成立，High；报告对 server2 “不发 UDP” 的子结论不准确。**

### rescue2 分支

固定基线 `rescue2.send_chat_v2(body, target_ips)`：
- 若 target_ips 指定单个 IP，但 `peer_snapshot` 没有该 IP 的 peer_id，则 `target_ids=[]`，`broadcast_all=False`。
- packet 的 `target_peer_id` 仍为 `"*"`，正文完整包含在已签名但未加密的 `chat.message` 中。
- Outbox 调用 `persist_outgoing_message(... allow_discovery=broadcast_all)`，即该 directed 未知 IP 情况为 `allow_discovery=False`，状态不是 discovery_pending，且没有固定 recipient row。
- 后续 `elif selected_ips and not broadcast_all` 却调用 `send_discovery_broadcast_with_retries()`，把通配符正文包发送到用户选中的 IP/各发现端口。
- 因没有打开 discovery window，未知接收者的 chat.ack 不能合法加入该 Outbox 的 recipient set；即使对方收到正文，也无法建立正确的固定收件人 ACK/重试关系。

所以“定向未知 IP”被当作通配符正文发现包发送，与“未知设备只能通过初始 discovery window 内的认证 chat.ack 加入收件人集合”规则冲突。它不是整个子网广播，但对选定 IP 的身份尚未验证，可能把正文交给 IP 已复用/选错/非预期的服务节点；同时缺失可确认的 Outbox recipient。暂列 High（定向身份未验证正文发送 + 无 durable recipient）。

### server2 分支

固定基线 `send_server2_v2_chat_from_outbox(command_str, fixed_target_ids)`：
- 当 `fixed_target_ids` 为空时，`needs_discovery_destinations=True)，目的地址来自所有 LAN discovery broadcast addresses。
- 空固定目标分支无条件调用 `send_discovery_broadcast_with_retries()` / `send_discovery_fragment_window()`，并没有要求 `stored.state == "discovery_pending"`。
- 但 `_build_version_aware_commands(... allow_discovery=False)` 对定向未知 ID 情况持久化的状态为 pending，未开放发现窗口、没有目标行。
- 因此空固定目标分支仍会把 `target_peer_id="*"`、含完整 body 的包发往所有 LAN discovery destinations；而 Outbox 没有相应 recipient rows，认证 ACK 也不能把未知 peer 加入该 pending 消息。

这比 Gemini 报告声称的“只持久化、不实际发 UDP”更严重：固定基线实际存在未经 discovery-window admission 的 LAN wildcard body broadcast。应与 rescue2 分支合并为同一个根因：**无固定收件人时，发送层未以持久 Outbox discovery state 作为通配符正文发送的强制门禁。**

说明：server2 HTTP success 在此代码中语义是“消息已持久化到 LAN Outbox/HTTP fallback”，页面 extra_msg 也明确写“LAN消息已持久化”；不能单凭 success=true 说它谎报已送达。但没有 recipient rows 的消息不能被当成可靠投递成功。

## 2. AUD-04B-02 — server2 群发只选择 peer_type=android

**初核结论：过滤事实成立；按当前源码注释属于有意的 Android-only 群发范围，不作为缺陷。**

固定基线 server2 在群发历史 recipient snapshot 时明确筛选 `peer_type == "android"`，设备列表也筛选 active、未过期 Android peer。源码注释写明“Include currently authenticated Android peers”。这与服务端管理台向 Android 设备群发的现有边界一致。

因此 rescue2/chat.py 不进入 server2 Android-only 群发集合，并不能仅凭此认定为缺陷。若产品要求 server2 群发覆盖所有 LAN 服务 peer，则需要明确扩展产品范围和 UI 选择语义；不能把当前显式 Android-only 筛选当作意外漏收。

但 peer_type 在 chat.ack 处理中被无条件覆写的问题（见 04B-06）会污染这个筛选字段，需单独修正。

## 3. AUD-04B-03 — server2 恢复线程与 HTTP 服务关闭不完整

**初核结论：成立，Medium 生命周期/资源收敛风险。**

- server2 `_run_v2_recovery_retry_worker()` 调用 `supervise_recovery_worker()` 未传 `stop_event=_V2_STOP_EVENT`。
- core `supervise_recovery_worker(worker_loop, stop_event=None)` 的循环条件是 `stop_event is None or not stop_event.is_set()`；因此未传 stop_event 时会永久重启/运行，不会响应 server2 stop event。
- recovery worker 的 wait 在 `next_scan_at_ms is None` 时可无限等待；server2 signal/KeyboardInterrupt 路径没有配对唤醒 recovery event。
- `start_server()` 退出路径设置 stop event、关闭 UDP socket、关闭 packet dispatcher，但没有显式关闭 HTTP listening socket，也没有 `executor.shutdown()`。

worker 为 daemon 线程，故不能简单说它必然阻止进程退出；但若进程内其他非 daemon executor 任务仍在，恢复线程和监听资源可能在服务停止后继续存在。建议传入 stop_event、信号时唤醒 wait、在 finally 中关闭 server socket 并 shutdown executor。

## 4. AUD-04B-04 / 04B-05 — rescue2 与 chat.py 发送后未唤醒恢复调度器

**初核结论：两者均成立，Medium；server2 对照实现已唤醒。**

core `recovery_scan_wait_timeout_seconds(None)` 返回 None；Python `Event.wait(None)` 表示无限等待。三个服务 recovery worker 在没有到期 retry deadline、没有 queued peer/fragment work 时会将 next scan deadline 设为 None。

- server2 的 `send_server2_v2_chat_from_outbox()` 在各发送分支调用 `_wake_retry_scheduler()`，会唤醒持久 Outbox retry worker。
- rescue2 的 `send_chat_v2()` 在 Outbox 持久化并发送成功/失败后，没有设置 `_V2_RECOVERY_WAKE_EVENT`。
- chat.py 独立模式的 `send_chat_v2()` 同样没有设置该事件。
- 两者的 recovery worker 主要在 peer.ack、fragment ACK、listener publish、signal 等事件到达时才被唤醒。

因此若 worker 已处于 idle wait(None)，新消息首轮 UDP 静默丢包且没有 ACK/其他事件，持久 retry worker 不会因新 Outbox 行而被唤醒；后续超时重试可能停滞。此项与 server2 对照路径形成明确实现差异。

chat.py 在代理模式不运行独立 UDP listener 时由代理服务处理发送/重试；该发现针对 chat.py 独立模式。

## 5. AUD-04B-06 — 共享 SQLite 与 peer_type 覆写

**初核结论：peer_type 覆写成立；跨进程 ACK endpoint 竞争未证实。**

### peer_type 覆写

server2 在接收 chat.ack 并确认 `active_route` 后，调用：
`record_peer(CHAT_DEDUP_DB, "server2", sender, "android", "android-main", addr[0], addr[1], "active")`

该代码不使用 envelope 中的 `sender_peer_type` / `service_id`，会把原先由 peer.ack 记录为 rescue2/chat.py 的节点改写为 android/android-main。此后设备列表、Android-only 群发过滤和恢复诊断都会读取错误的 peer type/service ID。成立，Medium 数据身份一致性问题。应保留已验证的 peer type/service ID，或只在来源明确为 Android 时更新为 android。

### 共享 DB / 进程锁

server2 与 rescue2 默认同目录使用 `chat_dedup.sqlite3`，但两者使用不同 sender_scope/receiver_scope、不同 UDP listener port 和独立 message_id；chat.py 默认另用 `chat_history.sqlite3`。ACK endpoint 查询/更新按 scope + message_id + peer_id 隔离，ACK 也回到对应服务监听端口。

因此“文件共享且进程锁非共享”是事实，但当前材料没有证明两个进程会对同一 sender_scope/message row 并发执行同一 sendto→endpoint persistence 临界区。不能将跨进程锁不足直接定为 ACK endpoint race。普通 SQLite write contention 仍需监控，当前不列为已确认缺陷。

## 6. AUD-04B-07 — rescue2 诊断上传无 Content-Length 上限且先读后鉴权

**初核结论：成立，Medium 安全/资源耗尽风险。**

固定基线 rescue2 `LogReceiver._handle_upload_log()`：
1. 先执行 `length = int(self.headers.get("Content-Length", 0))`；
2. 立即 `body = self.rfile.read(length)`；
3. 之后才检查 query token；
4. 无请求体最大长度限制；
5. 随后尝试 `gzip.decompress(body)`，也无解压后尺寸上限。

接收器绑定 `0.0.0.0:9090`。因此无效 token 的客户端仍可在 token 检查前迫使服务读取大请求体/等待长请求；合法 token 还可提交压缩炸弹式内容导致解压后内存膨胀。报告关于 safe_id 过滤路径分隔符的判断成立，当前未发现通过 device_id 直接构造路径穿越；但这不抵消请求大小/先读后鉴权问题。

server2 的 HTTP raw-socket 接收器有 `HTTP_MAX_BODY_BYTES` 上限（32MB）；rescue2 应在读取前校验 Content-Length，并设置解压后大小上限、读超时与并发限制。

## 7. AUD-04B-08 — 测试覆盖缺口

**初核结论：成立，Medium 测试治理风险；但报告不能泛化为所有测试均为静态。**

- 缺少 chat.py 独立模式启动进程后的真实 UDP/HTTP 重试测试；
- 缺少 server2 + rescue2 + chat.py 异构进程组合的 SQLite scope、短/长消息、ACK 与 peer_type 互认测试；
- 缺少 directed unknown-IP、空固定 recipient 但 allow_discovery=false 的正文广播禁止测试；
- 缺少 rescue2 upload Content-Length/解压后大小边界测试；
- 缺少 server2 stop_event、recovery wait 唤醒、HTTP socket/executor 收敛测试；
- 现有 04B4 有 real socket E2E 与三节点模拟器，不应描述为“完全没有真实 socket 测试”；缺口是未覆盖这些特定服务组合和真实独立进程生命周期。

## 8. 04B 批初核结论表

| 第三方编号 | 第三方定性 | 我方初核 |
|---|---|---|
| 04B-01 | High，定向未知 Peer 通配符正文/Server2 无实际发送 | **核心风险成立，High；server2 实际会在空 recipient 分支向 LAN 广播，报告子结论不准确** |
| 04B-02 | Medium，群发仅 Android peer | **过滤事实成立，但源码明确 Android-only，当前不列缺陷** |
| 04B-03 | Medium，server2 worker/socket/executor lifecycle | **成立，Medium** |
| 04B-04 | Medium，rescue2 未唤醒 retry worker | **成立，Medium** |
| 04B-05 | Medium，chat.py 未唤醒 retry worker / retry display name | **唤醒缺口成立，Medium；显示名固定问题另列低优先级 UI 语义** |
| 04B-06 | Medium，共享 DB/进程锁及 peer_type overwrite | **peer_type 覆写成立；跨进程 ACK endpoint race 未证明** |
| 04B-07 | Low/Medium，rescue2 upload size/path | **无大小上限且先读后鉴权成立，Medium；safe_id 路径过滤有效** |
| 04B-08 | Medium，测试缺口 | **成立，按异构进程、发送门禁、上传上限和生命周期补测** |

## 9. 全局关联与后续

- 04B-01 与既定“未知 peer 只能通过认证 chat.ack 加入 discovery_pending recipient set”规则直接冲突；需要统一修复 server2/rescue2 两条空 recipient 发送路径。
- 04B-03 仅影响 server2 生命周期；chat.py/rescue2 已有 stop event/wake 处理作为对照。
- 04B-04/05 与 04B-03 不同：前者是消息发送后的 retry wake 缺失，后者是进程退出时 worker stop 缺失。
- 04B-06 peer_type 覆写与 04B-02 的 Android-only 过滤耦合，需合并评估。
- 04B-07 与 04B chat 业务协议隔离，但仍是同一 rescue2 服务的 HTTP DoS 面。
- 04B 报告为用户粘贴正文整理归档，且部分行号不匹配；本初核按固定基线函数定位，不将其声称的原始行号当作权威。

本轮仅新增审计记录；未修改生产源码、未创建修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 10. U-02 第九阶段真实服务 loopback 后的结论更正（2026-12-17）

本节 supersede 本文第 1 节 AUD-04B-01 中关于 Outbox admission 的早期判断；原始 04B-01 结论表中的“server2/rescue2 空 recipient admission gate 缺口”不再作为最终定性。

1. **Outbox 状态判断更正**：固定基线 `persist_outgoing_message()` 的状态条件是 `"discovery_pending" if (not targets or allow_discovery) else "pending"`。空 recipient 即使 `allow_discovery=False` 也会进入 `discovery_pending`。实际发送 helper 会检查该状态并开启有限 discovery window；窗口内认证 ACK 可加入 recipient set。因此“Outbox 未开放 discovery admission”不成立。
2. **server2 缺陷确认**：当用户指定单个未知 IP、`resolve_target_devices()` 返回空固定 peer IDs 时，`send_server2_v2_chat_from_outbox()` 不再持有原始 selected IP，空 fixed-target 分支改用所有接口广播地址。真实 UDP loopback 已复现短消息 wildcard `chat.message` 和长消息前 8 个 wildcard `chat.fragment` 都发往接口广播 destination，而非用户指定 IP。
3. **rescue2 行为校准**：单个未知 IP 分支使用 selected-IP destinations；真实 UDP loopback 已复现短消息和长消息分片都保持 selected IP，没有扩大到所有接口 broadcast。它确实在 peer challenge 前发送 wildcard first-discovery 正文，但 Outbox window/ACK admission 是开放的。当前证据不足以将此定为协议漏洞；challenge-before-body 应列为需明确的产品安全策略。
4. **最终证据**：第九阶段报告 `docs/audit-reviews/GEMINI_AUDIT_NINTH_STAGE_U02_DIRECTED_DISCOVERY_20261217.md`；Run [50094561552](https://github.com/shua00/rebackmyphone3/actions/runs/50094561552)，5 tests / OK，真实 SQLite + UDP loopback。
5. **最终 U-02 范围**：High 仅保留 server2 directed unknown-IP → LAN broadcast scope expansion；rescue2 selected-IP first-discovery 不再作为同一 confirmed defect。显式 server2 `all` groupcast 正向控制通过，原有全 LAN 群发行为应保留。
