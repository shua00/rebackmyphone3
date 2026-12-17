# 04B1–04B4 第三方独立技术审计报告（聊天正文归档）

> 来源：用户于 2026-12-17 在 ChatGPT 对话中粘贴的 Gemini 完整报告正文；无独立附件。
> 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
> 说明：本文件为根据收到的聊天正文整理的 Markdown 归档副本，保留报告的材料清点、架构基线、发现编号/风险等级/路径行号/触发条件/调用顺序/结论边界和待补证据。排版有所整理，不宣称与聊天界面原始字节流逐字节相同。所有发现均为 Gemini 原始定性，尚非我方确认。

## 一、材料完整性核查

报告声明：共读取 22 个物理文件，含 `server2.py` 连续 3 分片，共 24 个输入源块；首尾标记完整，无截断或解析失败。报告逐项登记的源文件/行数如下（均声称全量读取，无未覆盖部分）：

| 组别 | 原始路径 | 源 blob SHA | 原始/读取行数 |
|---|---|---|---:|
| 04B1 | `chat.py` | `d76f66c22f6c279730bf5843bfc17bb5a48fa8dd` | 1216/1216 |
| 04B1 | `tests/test_chat_input_continuity.py` | `0fb6ec3ac44f8460a8f2332b95775835b614af8b` | 99/99 |
| 04B1 | `tests/test_lan_chat_delivery_ui.py` | `2254b42fd9f2d54d047774eb21b6c8910d3cf1fa` | 69/69 |
| 04B1 | `tests/test_lan_chat_ingress_ownership_contract.py` | `bf22a3093df96cbac9840f81190962062ca4a60a` | 589/589 |
| 04B2 | `rescue2.py` | `9a2b02abc64fb269cf55671d75c0fcb3c63207f3` | 3267/3267 |
| 04B2 | `tests/test_rescue2_admin_identity.py` | `c6342be26a6407022267c6f4c7519090e03e9b18` | 78/78 |
| 04B2 | `tests/test_rescue2_device_selection_contract.py` | `ab0bf8f2692856999d8cd831e263351be3c45377` | 71/71 |
| 04B2 | `tests/test_rescue2_diagnostic_pull_contract.py` | `c4901465d342a90aa710dc4f2f9f59528732e0dc` | 107/107 |
| 04B2 | `tests/test_rescue2_diagnostic_simulator.py` | `dd30d961a740d907797fcdc7c7f5c1b09d2c79a0` | 199/199 |
| 04B2 | `tests/test_rescue2_legacy_log_pull_diagnostics.py` | `7da895f18cb764ef6626175a04ae284a75d6d063` | 56/56 |
| 04B3 | `server2.py`（3连续分片） | `a34de7b1cd28ce62858fb3b355f7296106b540ef` | 6145/6145 |
| 04B3 | `tests/test_server2_active_peer_discovery_ui.py` | `5000dd913fedb7b89bce89eeaf25920283400054` | 60/60 |
| 04B3 | `tests/test_server2_diagnostic_logging.py` | `9df6daa41d314f44a3c020e63ff19615d934c9a1` | 91/91 |
| 04B3 | `tests/test_server2_mixed_recipient_discovery.py` | `079b17806d1c09e461b19542d11bfefb26e6c2f4` | 110/110 |
| 04B3 | `tests/test_server2_windows_lifecycle.py` | `2cc17f2510de1c4b8c38f5f0a02bf6330c986aa1` | 202/202 |
| 04B3 | `tests/test_server2_deploy_package.py` | `9e970eaf5e10c27fd5d9ef997db0ec29f42f4ab8` | 60/60 |
| 04B4 | `tests/test_lan_p2p_recovery_scan.py` | `167b7c1d18ab63d9e7940c7d1ae152e21920adf1` | 397/397 |
| 04B4 | `tests/test_lan_p2p_real_socket_e2e.py` | `22bb45fa630fd02e0874abffc2e3237f164407d2` | 630/630 |
| 04B4 | `tests/test_lan_p2p_three_node_simulator.py` | `dacc8ce3068d0195d0ec78f134ce6d0297e94965` | 1741/1741 |
| 04B4 | `tests/test_lan_p2p_transfer_service.py` | `c2218a3da979c190473bd476c9e66b61f5216ac9` | 259/259 |
| 04B4 | `tests/test_lan_p2p_transfer_runtime.py` | `09ec9f021d3a2a82c66e5164ff6f722cf43d302a` | 203/203 |
| 04B4 | `tests/test_lan_transport_isolation.py` | `cbc1a5c3fd984cecc30ca3f29547dafefea4021f` | 64/64 |

报告明确未提供 `lan_p2p_core.py`、`lan_p2p_network_paths.py`、`TrackingService.java`、`LanChatStore.java`、生产环境变量和实例数据库；依赖这些内容的结论只能列为高可信待验证或待补证据。

## 二、架构与资源基线（报告称由材料直接证明）

| 维度 | chat.py | rescue2.py | server2.py |
|---|---|---|---|
| HTTP | 默认 8082（DF_CHAT_WEB_PORT） | 默认 9090（DF_RESCUE_LOG_PORT） | 8080 业务 / 8081 健康 |
| UDP 监听 | 独立模式 8890；代理模式不监听 | 8889 | 8887 |
| 对端 UDP | 8888 | 8888 | 8888 |
| P2P DB | DF_CHAT_DB_PATH 或脚本目录 `chat_history.sqlite3` | DF_RESCUE_DB_PATH 或脚本目录 `chat_dedup.sqlite3` | 脚本目录 `chat_dedup.sqlite3`，无环境变量覆盖 |
| 业务/追踪 DB | 无独立库，与 P2P 共用 CHAT_DB | 无独立库，均用 _CHAT_DEDUP_DB | CWD 下 `track_history.db` |
| 连接/事务 | 每次新建 SQLite 连接，timeout=5、busy_timeout=5000；仅 _claim_chat_message 使用 BEGIN IMMEDIATE | 每次新建连接；_CHAT_DEDUP_LOCK 只保护接收去重，恢复扫描无进程内锁 | track_history 写操作由 db_write_lock 串行；chat_dedup.sqlite3 由 CHAT_DEDUP_LOCK 与 lan_p2p_core 内部连接访问 |
| 共享关系 | 默认独立文件 | 与同目录 server2.py 共用 chat_dedup.sqlite3，以 receiver_scope/sender_scope 逻辑隔离 | 与同目录 rescue2.py 共用 chat_dedup.sqlite3，依赖 SQLite 文件锁和 busy_timeout |

## 三、核心发现（以下均为 Gemini 原始判断，非我方确认）

### 04B-01 — 定向单台/IP 发送可能触发通配符发现广播并暴露消息正文
**报告定级：High；报告分类：材料直接证明。**

- 位置：`server2.py:2177-2189`、`2223-2246`、`4241-4251`；`rescue2.py:1303-1315`。
- 报告描述的触发条件：server2 指定单个设备但无活跃路由，或 rescue2 选择了一个尚未在 peer_snapshot 中建立 peer_id 的单 IP 设备。
- 报告声称 server2 在 `allow_discovery=False` 且无活跃路由时可能只持久化 Outbox、未发 UDP，却因 `chat_packets` 非空而令 HTTP success=True（`server2.py:4263-4265`）。rescue2 则在 selected_ips 非空而 target_ids 为空时，以 `target_peer_id="*"` 发送含完整消息 body 的签名但未加密数据包（`rescue2.py:1218-1222`、`1303-1315`）。
- 报告预期：定向发送不得在目标端点完成挑战验证前以通配符发送正文；无活跃路由应先进行定向 challenge，并向控制台反馈等待握手。
- 报告指出的测试缺口：`test_server2_mixed_recipient_discovery.py` 未覆盖 HTTP /api/control 到服务发送函数的集成路径；rescue2 缺少 send_chat_v2 单测。
- 报告建议的最小复现：只通过 HTTP 上报注册设备、不完成 UDP peer.hello，然后在 rescue2 选择该设备发送并抓包检查目标字段与正文。
 
### 04B-02 — server2 群发固定收件人仅筛选 peer_type=android
**报告定级：Medium；报告分类：材料直接证明。**

- 位置：`server2.py:4156-4165`、`5088-5097`。
- 报告声称群发快照只纳入 `peer_type == "android"`，排除已握手的 rescue2/chat.py 节点；这些节点只能依赖约 10 秒发现窗口中的 chat.ack，若窗口内离线或 ACK 丢失，便未写入持久 `lan_outbox_targets`，窗口结束后无法获得该消息的离线补发资格。设备下拉列表同样只显示 Android peer。
- 报告指出 `test_lan_p2p_real_socket_e2e.py:249-260` 通过伪造 /api/report 注入节点，可能掩盖过滤问题。
- 最小复现建议：server2 与 rescue2 握手后关闭 rescue2，server2 群发，等待 11 秒再重启 rescue2，检查离线消息恢复。

### 04B-03 — server2 恢复线程与关闭信号/资源释放存在生命周期缺口
**报告定级：Medium；报告分类：材料直接证明。**

- 位置：`server2.py:1600-1601`、`1730-1752`、`2261-2269`、`6103-6138`。
- 报告声称 `_run_v2_recovery_retry_worker` 调用 `supervise_recovery_worker` 时未传 `stop_event=_V2_STOP_EVENT`；恢复循环使用 `while True`；信号处理只设置 stop event，没有唤醒 recovery wake/listener-ready event；start_server 退出时未显式关闭 TCP server socket，也未调用 executor.shutdown(wait=False)。
- 报告对比 chat.py:451-458 与 rescue2.py:725-736，认为它们检查 stop event 并在信号处理时唤醒 recovery event。
- 报告指出现有 recovery_scan 测试验证 helper 支持 stop_event，却没有验证 server2 实际调用传参；Windows lifecycle 测试依赖进程退出后的 OS 回收，未验证进程内优雅收敛。

### 04B-04 — rescue2 发送后未唤醒恢复调度器
**报告定级：Medium；报告分类：材料直接证明。**

- 位置：`rescue2.py:1245-1258`、`1316-1324`；对比 `chat.py:300-303` 和 server2 发送路径。
- 报告声称 rescue2 已持久化 Outbox 后，若 UDP listener 未就绪会返回 False；正常发送成功或失败后也未调用 `_V2_RECOVERY_WAKE_EVENT.set()`。若恢复线程正等待 `next_scan_at_ms=None` 且首轮消息静默丢包、没有 ACK 或其他事件，则超时重传可能永远不被调度。
- 报告指出 `test_lan_p2p_recovery_scan.py:129-151` 只检查 rescue2 worker 等待逻辑，未检查 send_chat_v2 的唤醒行为。
- 最小复现建议：完成握手后丢弃首帧 chat.message，观察是否在约 1.5 秒退避后重传。

### 04B-05 — chat.py 独立模式存在同类恢复唤醒缺口及发送者显示名问题
**报告定级：Medium；报告分类：材料直接证明。**

- 位置：`chat.py:295-351`、`394`、`443`、`854-857`。
- 报告声称独立模式 send_chat_v2 全程未唤醒 `_V2_RECOVERY_WAKE_EVENT`，静默 UDP 丢包后可能不再触发超时重传；重试构造消息时 display_name 固定为 `Web_Guest`，会丢失 Web 前端生成的动态 Guest_xxx 名称。另报告提及 /send 异常处理的本地历史保存路径使用相同 message_id，重试显示名固定。
- 报告称 04B1 没有启动 chat.py 进程的独立模式 UDP/HTTP 自动化测试。

### 04B-06 — rescue2/server2 同目录共享 chat_dedup.sqlite3，且 peer 类型可能被覆写
**报告定级：Medium；报告分类：材料直接证明。**

- 位置：`server2.py:299`、`1430-1434`、`1630-1635`；`rescue2.py:164-166`、`555-561`、`1143`。
- 报告声称 server2 的 CHAT_DEDUP_DB 路径硬编码脚本目录，不支持环境变量覆盖；rescue2 支持 DF_RESCUE_DB_PATH，默认同目录文件。若两服务同目录运行，将跨进程共享 SQLite 文件，进程内 Lock 无法互斥，只能依赖 SQLite 文件锁/busy_timeout。
- 报告还声称 server2 收到 chat.ack 后会调用 `record_peer(..., "android", "android-main", ...)`，可能把非 Android peer 的类型覆写为 android，并与 04B-02 的过滤逻辑耦合。
- 报告指出 server2 与 rescue2 的锁/重试处理不完全一致；实际部署目录、环境变量和并发锁等待需额外确认。

### 04B-07 — rescue2 诊断上传路径提示耦合与请求大小限制问题
**报告定级：Low/Medium；报告分类：材料直接证明。**

- 位置：`rescue2.py:397-412`、`1577`、`1600`；`server2.py:3721-3724`。
- 报告声称 pull_diagnostics_multi 打印的 URL 为 `/api/upload_log`，但 receiver_url 实际使用 `/api/report`，依赖 Android 端 buildApiUrl 替换路径尾部；对应测试覆盖了此约定。
- 报告认为 rescue2 的 `_handle_upload_log` 读取 Content-Length 时没有大小上限，可能导致大请求内存消耗；同时指出 `safe_id` 过滤路径分隔符，报告认为已消除路径遍历风险，日志/诊断 ZIP 落在 received_logs/，与聊天数据库和 UDP 对讲通道隔离。
- 报告指出 server2 的 /api/upload_log 对请求长度的上限允许至 32MB。

### 04B-08 — 测试套件文本断言偏多、命名语义漂移和关键场景缺失
**报告定级：Medium；报告分类：材料直接证明。**

- 报告列出的源码文本断言文件/范围：`tests/test_chat_input_continuity.py:1-99`、`test_lan_chat_delivery_ui.py:1-69`、`test_lan_chat_ingress_ownership_contract.py:1-589`、`test_lan_transport_isolation.py:1-64`、`test_server2_active_peer_discovery_ui.py:1-60`、`test_server2_mixed_recipient_discovery.py:85-106`、`test_rescue2_diagnostic_pull_contract.py:67-103`。
- 报告认为这些测试主要通过源码子串/正则断言，可能在代码未执行或顺序错误时仍通过；`test_lan_p2p_recovery_scan.py` 对 rescue2 只检查 worker wait 逻辑，漏检发送路径 wake event；真实 socket E2E 通过伪造 HTTP report 注入 peer，可能改变生产过滤逻辑的测试前提。
- 报告列出的缺口：没有启动 chat.py 的独立/代理模式真实 Socket/HTTP E2E；没有 server2+rescue2+chat.py 异构进程互通测试（含共享/隔离 SQLite、短长消息和 ACK 互认）；Windows lifecycle 测试只在 Windows 运行，Linux/Armbian 缺少 SIGTERM/SIGINT 与端口释放验证。

## 四、专项审查维度总结（报告观点）

1. **服务生命周期与端口**：报告列出 chat.py 独立模式 UDP 8890/Web 8082、代理模式不绑定 UDP；rescue2 UDP 8889/HTTP 9090；server2 UDP 8887/HTTP 8080/Health 8081，并指出 server2 关闭路径缺口（04B-03）。
2. **peer 状态机**：报告概述三服务在 peer.hello 后先以 suspect 状态落库并回 ACK，再发起反向 nonce challenge；收到 peer.ack 后 complete_peer_challenge 并激活路由，加入恢复 peer 集合并唤醒恢复线程。报告将 rescue2 未知 peer 的通配符正文广播列为例外风险（04B-01）。底层 nonce 绑定和租约校验细节不在本组材料内。
3. **调用链**：接收链概述为 udp_listener → decode_packet → dispatcher.submit → authenticated packet handler → claim/dedup → record_peer(suspect) → chat.ack。发送链概述为 Web/CLI → encode/preflight → persist Outbox → active/discovery/fragment dispatch → wake event；报告认为 server2 唤醒而 chat.py/rescue2 遗漏（04B-04/05）。
4. **数据库路径**：server2 的 track_history.db 位于 CWD，P2P DB 位于脚本目录；rescue2 默认与 server2 共用脚本目录 chat_dedup.sqlite3；chat.py 默认 chat_history.sqlite3。部署环境变量和目录拓扑未提供。
5. **诊断与文件传输隔离**：报告认为 rescue2 诊断拉取通过 FIND_ME_UPLOAD_LOG 明文 UDP 控制信令和 HTTP 接收端处理，文件落盘 received_logs/，与聊天 v2 通道隔离；文件传输使用独立 TCP listener、TransferStore 和 PeerCredentialStore。

## 五、待补证据（报告明确的边界）

1. 未提供 `lan_p2p_core.py`、`lan_p2p_network_paths.py`：complete_peer_challenge 的 nonce 绑定、ACK 租约过期校验、startup beacon 发包、多网卡路径枚举过滤等细节不能由本组直接确认。
2. 未提供 Android `TrackingService.java`、`LanChatStore.java`：无法确认 Android 端面对多个 Python 服务端口同时发来 peer.hello 时的并发响应和路由表容量行为。
3. 未提供生产部署环境变量和目录拓扑：包括 DF_RESCUE_DB_PATH、DF_CHAT_DB_PATH、DF_LAN_PEER_UDP_PORTS、DF_LAN_DISCOVERY_BROADCAST_ADDRESSES，以及 server2/rescue2 是否同目录部署。
4. 报告中涉及跨模块调用方或运行环境的判断，须维持待补证据/待验证状态，不可扩展为已证明事实。

## 六、阶段结论与归档状态

- 本报告自述 04B1–04B4 四组材料均完成独立技术审计。
- 本归档只登记 Gemini 报告内容和其自身定性；不表示我方已确认 04B-01 至 04B-08 任一发现。
- 按既定双阶段纪律，待 01A–05 全部报告收齐、原始报告和材料范围登记完毕后，再统一固定基线复核。
- 当前不修改源码、不运行修复、不合并生产、不部署、不安装 APK、不开展真机测试。
