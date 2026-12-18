# LAN P2P 第三方审计：跨批次初步统一发现矩阵

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 状态：01A 已完成我方固定基线补充独立源码审计，并已收到 Gemini 重新独立补审报告；其余已初核批次为 01B、01C、02、03、04A、04B、05。Gemini 新报告已整理归档，01A 第三方报告交付缺口关闭。
- 本文件是阶段性统一矩阵，不是最终审计签核，不是修复计划授权。
- 未修改生产源码、未创建修复、未合并、未部署、未构建/安装 APK、未进行真机验收。

## 1. 统一根因矩阵（去重后）

| ID | 根因 / 影响 | 第三方来源 | 我方初核状态 | 优先级 |
|---|---|---|---|---|
| U-01 | Android/Python canonical JSON bytes 不一致：slash escaping，以及 Java UTF-16 vs Python Unicode code-point 对非 BMP 扩展键的排序差异 | 01B-001、01C-F02、01A-SUP-01、AUDIT-01A-001、第八阶段双向 codec 验证 | **双向执行确认**；Robolectric API30/34 + Python 3.13 实际生产 codec：clean 正向对照字节一致；slash 与非 BMP 扩展键双向 HMAC 拒绝。slash 为常见触发条件，非 BMP 扩展键为条件性触发条件 | High |
| U-02 | server2 定向未知 IP 在无固定 peer ID 时被发送层扩大为所有接口 LAN broadcast；rescue2 保持 selected-IP first-discovery | 04B-01、第九阶段真实 service SQLite/UDP loopback | **确认（范围收窄）**：server2 短消息与长分片均扩大到 LAN broadcast，显式 all groupcast 正向控制通过；rescue2 保持 selected IP，空 recipient 的 discovery window 与 ACK admission 正常。原“Outbox 未开放 admission”判断已否定；challenge-before-body 属策略边界 | High |
| U-03 | Python fragment bitmap 全 ACK 后只发尾片 probe；receiver 30min session TTL 过期后无法重组/重发 final ACK | 04A-01、第十阶段真实 recovery worker/receiver loopback + Android API30/34 Inbox 正向对照 | **条件性确认（Python）**：最终 ACK 丢失且 sender 恢复晚于 30min TTL 时，真实 server2 worker 只发尾片，Python receiver 无 Inbox fallback；Android durable Inbox 可重发 final ACK。正文已持久化，主要影响确认状态自愈 | Medium |
| U-04 | Python completed fragment session 保留完整 fragment 数据 30min，占全局 32 session / 2MiB base64 cache-char 配额 | 04A-05、第十一阶段真实 SQLite 容量复现 | **运行确认**：单一 peer 跨 server2/rescue2 scope 填满 32 个 completed sessions，64 fragment rows 保留；另一 peer 新会话被拒绝，TTL cleanup 后恢复。2MiB 字符上限由源码确认，本轮未单独压满 | Medium |
| U-05 | BoundedPacketDispatcher submit/close 非原子，close 可先令 worker 退出，submit 随后返回成功但任务无人消费 | 04A-06、第十二阶段三 lane 确定性竞态与三服务生命周期核对 | **class-level 确认；生产影响限定 shutdown**：ACK/peer/message lane 均可复现；三服务仅在 shutdown/atexit close，常态无 close/reopen 证据，对端可重试 | Low |
| U-06 | chat.py 独立模式与 rescue2 发送后未唤醒 recovery Event，worker idle wait(None) 时新 Outbox 无法启动 retry scan | 04B-04、04B-05、第十三阶段真实 worker/SQLite 确定性测试 | **运行确认（chat.py、rescue2）**：真实发送函数持久化 Outbox 后，已进入无限 wait 的真实 recovery worker 未被唤醒；server2 仅做源码正向对照 | Medium |
| U-07 | server2 recovery worker 未传 stop_event，signal 不唤醒无限等待 worker，start_server 缺 HTTP socket/executor 显式清理 | 04B-03、第十四阶段真实 worker/信号处理确定性测试 + start_server 源码核对 | **运行确认（worker/signal）+ 源码确认（HTTP/executor 清理）**；尚未做 OS 进程级 SIGTERM/CTRL_BREAK 和活跃请求 drain 测试 | Medium |
| U-08 | server2 接受 active 非 Android peer 的 chat.ack 后硬编码 peer_type/service_id 为 android/android-main | 04B-06、第十五阶段真实 handler + SQLite ACK 验证 | **运行确认**：有效 rescue2 身份 ACK 被接受后，持久化身份由 rescue2/peer_id 覆写为 android/android-main；Android 正向对照通过 | Medium |
| U-09 | rescue2 诊断上传先按 Content-Length 读取完整 body、之后才验 token，且 gzip/ZIP 解压无大小上限 | 04B-07、第十六阶段真实 handler + gzip/ZIP expansion 测试 | **运行确认**：未授权请求先完整读取再 403；超大 Content-Length 直接传入 read；授权 gzip 与 ZIP member 均无解压上限；正常授权压缩上传兼容 | Medium |
| U-10 | Android 分片窗口首片缺失但窗口内已有后续 ACK 时，仍把尾部零位全部当作丢失重传 | 03-004、第十七阶段 Android policy + production retry dispatcher JUnit | **运行确认**：bitmap `1111111101000000` 产生 `[8,10..15]` 冗余发送；新窗口正向对照 `[8..15]` 正常 | Medium |
| U-11 | fragment ACK 在位图快照后、发送 gate 前全部到达，gate 跳过零发包，但外层只按 message-level ACK 退款，attempt 仍被消耗 | 03-007、第十八阶段真实 SQLite Store + TargetDispatchGate 集成测试及 TrackingService 调用链核对 | **运行确认（Store/gate）+ 源码确认（primary/fallback refund predicate）**：零发送仍保留 attempt_count=1；final chat.ack 正向退款通过 | Medium |
| U-12 | Android 接收端全局 32 fragment-session 上限无 sender 配额；单个认证 Peer 可占满槽位并阻断其他 Peer 新会话 | 03-005、第十九阶段真实 LanChatStore SQLite 配额耗尽/TTL 恢复测试 | **运行确认**：单 sender 填满 32 槽后另一 sender 新会话被拒；TTL 清理后另一 sender 可成功创建 | Medium |
| U-13 | Android LanP2pProtocol JSONObject decode 接受顶层对象尾随垃圾与单引号 JSON，Python json.loads 严格拒绝 | 01C-F01、第二十阶段 API30/34 Android HMAC codec + Python strict parser 双端测试 | **跨端运行确认**：Android 接受 signed packet + suffix / single quotes；Python 拒绝；HMAC 语义字段未被修改，非认证绕过 | Medium |
| U-14 | Android JSON decode/recursive validation 无显式嵌套深度上限；理论 StackOverflowError 可越过 Exception catch | 01C-F04、第二十一阶段 1200-byte 最大深度 signed payload Robolectric API30/34 负向复现 | **未复现 StackOverflow**：530 层数组/175 层对象有效 HMAC payload 均通过；真实 ART/OEM listener stack 尚待真机验证 | Pending / Low（防御性） |
| U-15 | broadcast peer.challenge 的 expectedPeerId=null 时，nonce 在首个 ACK 后仍开放至 2.5s timeout；同一 peer 可再次 ACK 并更新 peer-wide endpoint | 04A-04、第二十二阶段 policy + SQLite upsert 测试及 service lifecycle 源码核对 | **机制确认（policy/store）+ 源码确认（nonce 保留至 timeout）**；不同 peer 共用 broadcast nonce 为预期，same-peer endpoint 更新影响取决于多路径语义 | Medium / Pending |
| U-16 | record_peer/remember_peer_challenge/complete_peer_challenge/acknowledge_outgoing_message/record_successful_send_endpoint 将业务拒绝与 SQLite 异常统一返回 False | 04A-03、第二十三阶段 5 APIs SQLite 失败/业务拒绝对照测试 | **运行确认**：5 个 bool API 均折叠两类失败；ensure_outbox_retry_schema 正向对照抛 LanP2PStorageError；当前大多 fail-closed | Medium / Low |
| U-17 | Android 本地接口枚举未排除 Point-to-Point NetworkInterface；未被 ConnectivityManager 标记为 CELLULAR/VPN 的私有 IPv4 隧道可进入 local candidate selector | 05-002、第二十四阶段 Android/Python filter 与 TrackingService selector 源码契约测试 | **源码/调用链确认**：Python 排除 pointopoint，Android 未排除；真实 OEM P2P interface 存在性与路由影响待真机验证 | Medium / Pending |
| U-18 | Android/Python message_id schema 均不拒绝 C0/C1 controls，而 peer_id 两端均拒绝 | 01C-F06、第二十五阶段 Android API30/34 + Python3.13 production codec 双端测试 | **跨端运行确认**：chat.message 的 message_id 接受 U+0001/U+001F/U+007F/U+0085；peer identity 正向拒绝；下游日志影响未实测 | Low |
| U-19 | RouteBinding.isCurrentAndUsable() 只检查 listener/path/generation，不直接比较完整 PathVersion | 02-01、第二十六阶段真实 listener replacement accessor 对照测试 + 全部主要 TrackingService send/fallback 调用链核对 | **API 契约缺口运行确认**：旧 binding accessor 可返回 true，但 registry.isCurrentBinding 返回 false；当前 send/fallback 路径均执行强校验，未发现发送边界绕过 | Low |
| U-20 | snapshotFingerprint 与 Lifecycle aggregate fingerprint 使用分隔符拼接 | 02-03、第二十七阶段 Android API30/34 边界测试与 identity/registry 调用链核验 | **碰撞未证实**：接口名允许 `|` 但受 Linux 15-byte 限制；Network/IP/prefix/broadcast 字段格式不支持跨字段对齐；PathGeneration 使用结构化 PathIdentity；专用 CI 通过。Listener/PeerRoute 以 fingerprint 作 key，但当前可达输入域未发现碰撞 | Low / Not substantiated |
| U-21 | getOnlyFreshPeerRouteBinding 单路径 fast-path 与 Lifecycle Path Identity 容量超限原子性测试缺口 | 02-04、第二十八阶段 direct registry/lifecycle tests | **测试缺口已关闭（本轮覆盖范围）**：唯一 unicast route 的精确 binding、0/多路径拒绝、broadcast role 排除、过期 route 清理均通过；1024 identity 容量超限在状态 mutation 前失败，current Snapshot/versions 不变 | Low / Test gap closed |
| U-22 | legacy setTargets 首次固定 targets 后状态转为 pending，但保留已写入的非零 discovery deadline | 03-006、第二十九阶段真实 LanChatStore SQLite + scheduler boundary tests | **字段组合运行确认，影响收窄**：getNextDiscoveryDeadline/finalizer/beginOrRead 均要求 discovery_pending；pending Outbox 仍可正常 load/retry/ACK；重复 setTargets 不扩张 frozen targets；当前 enqueueWithRecipientSnapshot 正向对照保持 deadline=0 | Low / stale metadata consistency |
| U-23 | persist_outgoing_message 不创建 lan_peers，recovery scan 依赖 ensure_outbox_retry_schema | 04A-02、第三十阶段 fresh SQLite + 三服务 AST startup/worker contract tests | **API 前置条件确认，生产调用链满足**：三个服务均在 listener bind/publish 后、worker start 前 ensure；worker 也在 scan 前重试 ensure；修正 AST selector 后 3/3 tests pass | Low / schema bootstrap contract verified |
| U-24 | 05-003 ListenerInstance.isIngressReady 不直接校验 ResourceOwner 活性 | 05-003、第三十一阶段 Java owner-revocation tests + production Java source contract | **局部 accessor 边界确认，未发现生产绕过**：Runtime.isCurrent 检查同一 ResourceOwner identity/active；TrackingService 唯一生产 accessor consumer 同时校验 Lease、PathVersion、Lifecycle；Java 2 tests + Python 3 tests 通过 | Low / local accessor contract limitation |
| U-25 | 05-004 onAvailable optimistic Wi-Fi membership 后续可能被 VPN capabilities 修正；membership/LinkProperties cache 32 项 eviction 与 re-admission | 05-004、第三十二阶段 Filter+Lifecycle+Runtime 测试、第三十三阶段 U-25 eviction supplement API30/34 tests | **条件性额外 reconcile 确认**：VPN correction/evicted active Network re-admission 可各触发一次有界 reconcile；重复事件被过滤；两个 Map 各自 cap 32（合计最多64），trim 保留当前 keep Network，onAvailable re-entry 清旧 snapshot；相同 Path Set 不推进 PathGeneration/Listener Lease | Low / conditional bounded reconcile cost |
| U-26 | 05-006 跨模块/真机边界 | 05-006；第三十四阶段 Android SQLite 91 tests、Python 346 tests + U-28/U-23 回归 | **SQLite 多 helper 并发/CAS 与分片迟到 ACK coordinator/store 子项已验证；双向 Android/Python wire-level、真实多路径 socket 与 OEM 真机仍未验证**，不是已确认缺陷 | Pending |
| U-27 | Pairing control transport 在 Host handler 语义校验前消耗全局 ReplayGuard 槽位；未知 session CANCEL 可填满 256 个条目并阻断新配对约 120 秒 | 01A-SUP-03、AUDIT-01A-002；第三十五阶段真实 Host/Transport TCP loopback | **直接复现**：1 个合法 P-256 REQUEST + 活动 CANCEL 正向控制后，255 个未知 session CANCEL 填满 256 槽；随后合法 REQUEST 在 Host listener 前被丢弃；独立 Guard 测试验证 TTL 到期恢复。需可访问 pairing TCP listener 且知道本机 peer ID/端口；非认证绕过 | Medium |

## 2. 已判不成立或第三方定性过重的发现

| 第三方编号 | 我方结论 | 依据 |
|---|---|---|
| 01B-002 / 01C-F03 | U+2028/U+2029 转义差异不成立 | AOSP Android 30/34 JSONStringer default 分支直接输出其他大于 U+001F 字符；C1 控制字符范围也无 Java/Python 不对称证据 |
| 02-02 | 当前 TrackingService PathLifecycle/Gate 调用风险关闭 | 唯一 reconcileCompletePlan 发布调用位于 withPathWrites(old∪new identities) mutation 内，owner 撤销与 plan 发布在同一写锁回调 |
| 03-001 | 永久 final ACK 丢失未证实 | fragment ACK 后 completion probe 可命中已提交 Inbox 并重发 final ACK；仍需补并发测试 |
| 03-002 | cancelled 被迟到 ACK 改为 delivered 与现有注释语义一致 | cancelPendingMessage 只停止未来发送并保留 ACK history；late authenticated ACK 可证明已发消息送达 |
| 03-003 | 恢复事件只重开 exhausted attempt_count>=8 是预期策略 | attempt_count=7 尚有一次预算，并未耗尽 |
| 04B-02 | Android-only 群发过滤按当前源码属于有意范围 | 代码注释明确限定当前 server2 管理台群发只纳入 Android peers；若需全服务节点群发须另立需求 |
| 05-001 | 第三方 /24 DHCP 代码定位不匹配固定基线 | 报告声称的 resolveWifiBroadcastFromDhcp/resolveWifiBroadcastFromNetwork/computeIpv4Broadcast 方法在 TrackingService 固定基线中不存在 |
| 05-005 | secondary retry 只有 5/15/45/135 秒不自动构成缺陷 | 测试已固化 secondary 独立预算；没有产品需求证明必须与 primary 共享 300 秒档 |

## 3. 重复报告根因合并规则

- 01B-001 与 01C-F02：同一 Android/Python slash canonicalization 根因，只计 U-01 一项。
- 01B-004 与 01C-F05：同一 UDP JSON envelope 缺少真实 Android/Python 双向执行测试缺口，只计一项测试治理根因。
- 04B-04 与 04B-05：同一 retry wake 缺失模式，在 rescue2/chat.py 两个服务各有一个实现点，统一为 U-06。
- 04B-01：server2 与 rescue2 的空固定 recipient 通配符正文发送是同一 admission-gate 根因，统一为 U-02。
- 04B-02 与 04B-06：peer_type 错误覆写会污染 Android-only 筛选字段，但 Android-only 群发本身按当前需求边界不算缺陷。
- 04A-01 与 04A-05：同一 Python completed fragment session/tombstone 设计的两个后果：TTL 后 completion probe 无法恢复、完整 fragment data 占用全局配额；根因相关但分别保留 U-03/U-04。
- 03-005 Android fragment session 配额与 04A-05 Python fragment session tombstone 配额是不同实现，不能合并为同一代码缺陷。

## 4. 建议后续验证/修复批次（尚未执行）

### P0 — 安全与协议正确性
1. U-01：定义唯一跨端 canonical JSON 字节规则；增加 Android API 30/34 与 Python 双向 byte-level/HMAC 测试，覆盖 slash、Base64、Unicode、非 BMP 对象键排序。
2. U-02：强制 wildcard 正文发送必须满足持久 Outbox state=discovery_pending 且有效 discovery deadline；空 recipient + allow_discovery=false 必须拒绝发送或只发 challenge，不得发送 body。
3. U-03：设计跨 TTL 的 durable completion tombstone：至少保存 messageId、sender、body digest、final ACK 结果，使过期后 completion probe 仍能被确认；同时避免只发尾片无法恢复。
4. U-09：rescue2 upload 在读 body 前校验 token/Content-Length 上限，并限制解压后最大大小。

### P1 — 可靠性与资源治理
5. U-27：调整 pairing ReplayGuard admission：未知 session 控制消息不得消耗全局 quota；对新 REQUEST/已有 session 后续控制帧实施 per-source/per-peer 限流，并增加容量耗尽与恢复测试。
6. U-05：dispatcher submit/close 使用同一锁或状态机，确保 close 与 enqueue 原子化。
6. U-06：chat.py/rescue2 新 Outbox 写入后唤醒 recovery event；增加 silent-drop 重试测试。
7. U-07：server2 worker 传入 stop_event；信号处理唤醒 wait；start_server finally 关闭 server socket 并 shutdown executor。
8. U-10/U-11：补 fragment ACK window 边界和 zero-datagram attempt refund 测试。
9. U-04/U-12：Python/Android 分片会话增加 per-sender quota 和轻量 tombstone/TTL 清理策略。
10. U-08：peer_type/service_id 只允许由已验证身份信息更新，不得在 chat.ack 中硬编码 android。
11. U-14：构造不超过 1200 bytes 的合法 envelope 深嵌套测试，确定 API 21/30/34 触发阈值和 listener 恢复行为。

### P2 — 防御性和可维护性
12. U-13/U-18：严格 JSON EOF/语法校验与 message_id 字符约束。
13. U-15：明确 broadcast challenge 的共享密钥信任模型及多 endpoint 存储策略。
14. U-16/U-17/U-19/U-20：统一错误契约、P2P 接口过滤、PathVersion accessor 和无歧义 fingerprint。
15. U-21/U-22/U-23/U-24/U-25：补直接测试、清理状态字段和性能优化。

## 5. 审计闭环仍未满足的交付项

1. **01A Gemini 报告已补齐**：已收到重新独立审计报告并整理归档至 `docs/audit-reports/01A_GEMINI_REAUDIT_REPORT_20261217.md`；此前丢失的旧报告仍未恢复，本次报告作为新的独立审计证据。
2. **01C 报告第一节缺失**：归档已标记交付不完整；如不能补交，最终审计应将其作为第三方报告缺项。
3. **05 报告计数不一致**：摘要称六项发现，正文只有 5 个具体发现，AUD-05-006 是待验证边界；05C4 的“7 个源码断言测试”与材料清单 8 个文件的描述也不一致。
4. **05B1/05B2 材料正文逐字符重建尚未登记**：本轮核验了 19 个 source blob SHA 与物理行数，尚未将封装正文逐字符重建比较；不得把此项描述为逐字符完整性通过。
5. **尚未执行修复回归 CI**：当前仅完成源码审计和文档归档；任何修复都必须另行授权、单批完成、跑完整 CI 并审阅所有 jobs，CI 未结束不算该轮完成。
6. **真机与 OEM 行为尚未验收**：U-14/U-17/U-20/U-26 等必须补充目标 Android API、OEM 与实际多路径测试。

## 6. 阶段结论

- 已完成固定基线初核/补审：01A（我方补审）、01B、01C、02、03、04A、04B、05。
- 仍未完成：01A Gemini 原报告恢复（保留为第三方交付缺口）；05B1/05B2 封装正文逐字符完整性核对；U-14/U-15/U-17/U-20 等条件性验证。
- 按统一矩阵当前评级，U-01/U-02 为 High；U-03 是 Python fragment TTL 后 final-ACK 自愈的条件性 Medium 可靠性问题；U-27 为 Medium 配对服务可用性问题。不得把 U-03 计为 High。以上条目值得进入独立复现/集中修复设计，但**本文件不授权修改代码**。
- 所有审计记录仅提交到 `audit/lan-p2p-third-party-package-20261217`，生产分支保持不变。


## 7. 01A Gemini 重新独立补审交叉核对（2026-12-17）

- Gemini 材料核验：四文件均报告完整读取，行数与固定基线登记一致，Gemini 声称实际核验 Git blob SHA。材料清单及提示词见 `docs/audit-materials/01A_GEMINI_REAUDIT_MANIFEST_AND_INTEGRITY_20261217.md`。
- 报告归档：`docs/audit-reports/01A_GEMINI_REAUDIT_REPORT_20261217.md`。这是根据用户粘贴内容整理的结构化归档，不是原始会话导出。
- AUDIT-01A-001 与 U-01 独立交叉确认：双方均指出 `JSONObject.quote` 与 Python 默认 JSON 序列化对 `/` 的输出差异。Gemini 本次未提及我方 U-01 中 Java UTF-16 与 Python Unicode code-point 对非 BMP 扩展键排序差异；该子项仍按我方独立源码发现保留，需跨端测试验证。
- AUDIT-01A-002 与 U-27 独立交叉确认：双方均指出 ReplayGuard 全局 256 槽位及 Fail-Closed 可形成容量拒绝服务。Gemini 将风险明确限定为“若调用方在身份认证/HMAC 前调用 accept”；我方补审进一步定位到 pairing control transport 在应用 handler 语义校验前调用 ReplayGuard，未知 session CANCEL 可消耗槽位。仍需保留“认证层/准入层”边界描述，不应简化成任何未认证数据包都可直接触发。
- AUDIT-01A-003：重复 JSON 键静默覆盖和未知字段透传。暂列条件性解析/业务语义风险；需核对 Python parser 与所有上层消费者，不能宣称 HMAC 绕过。
- AUDIT-01A-004：Socket timeout 由调用方设置，以及单 PSK overload 的多设备误用风险。类内可确认阻塞读取及便利重载语义；是否构成生产风险必须查真实调用点、socket timeout 和线程池限制。
- AUDIT-01A-005：远端 EC 公钥参数显式校验与 SAS 模偏差。作为防御性健壮性建议；Provider 是否拒绝非 P-256 key 需在目标 Android API/JCA Provider 实测。SAS 模偏差的实际安全影响极低。
- AUDIT-01A-006：ReplayGuard 外部时间戳回拨风险。条件性时钟契约问题；需核实生产调用方传入的是 elapsed realtime 还是 wall clock。报告同时提到的 NUL key delimiter 碰撞受 peer ID 字符集限制，当前不升级为有效漏洞。
- 新报告没有发现直接认证绕过或密钥泄露；其余 003–006 均不能直接标记为生产已确认漏洞。
- 本次更新仅同步第三方报告和矩阵，不修改生产源码，不执行修复、合并、构建、部署或真机验收。


## 8. 01A 新发现定点核验结果（2026-12-17）

- 详细记录：`docs/audit-reviews/01A_TARGETED_FINDINGS_VERIFICATION_20261217.md`（提交 `c254793a75d8594774a05a01bb2b3a8a0a66344f`）。
- **U-27**：确认 Transport 在 Host handler 之前调用 ReplayGuard；合法未知 session CANCEL 可占用全局 256 槽。满额后新 REQUEST 在 handler 前被拒，TTL 120s；Transport 使用 `System.nanoTime()` 相对时间，不受 wall-clock 回拨影响。当前缺少 256 条目耗尽与恢复的真实 socket 集成测试。
- **U-01**：源码确认 Java UTF-16 key sort 与 Python Unicode code-point sort 对非 BMP 扩展键不一致；slash escaping 已由 01B/01C/01A 交叉确认。尚未运行双端 byte-level/HMAC 测试。
- **AUDIT-01A-003**：未知扩展字段被保留并纳入 canonical/HMAC；重复 JSON key 的 Android/Python parser 实际一致性未执行验证，保留未决，不能称为 HMAC bypass。
- **AUDIT-01A-004**：Authenticator 阻塞 readFully 不自行设 timeout；已检查的主要生产 TCP 服务端/客户端边界在认证前设置 15s timeout。单 PSK overload 存在，仍需全仓调用点盘点。
- **AUDIT-01A-005**：未显式比较远端 EC 曲线参数；依赖 JCA Provider。现有测试缺非 P-256/无效点/API Provider 覆盖；列防御性建议。
- **AUDIT-01A-006**：当前生产 pairing transport 传入 monotonic elapsed ms；wall-clock 回拨风险在当前调用链不成立。
- 本次只做源码与既有测试审阅，未运行新测试/CI；未修改业务源码、未修复、未合并、未构建/安装/部署或真机验收。


## 9. Gemini 全部报告覆盖盘点（第一阶段，2026-12-17）

- 完整逐批次交叉表与技术评价：`docs/audit-reviews/GEMINI_AUDIT_COVERAGE_INVENTORY_20261217.md`。
- 报告级清点：01A 6、01B 5、01C 6、02 4、03 8、04A 9、04B 8、05 6，共 **52 条报告级发现/待验证主张**。
- 当前矩阵 U-01 至 U-27 共 27 项；52 不代表 52 个独立漏洞。
- 覆盖结果：31 条映射到现有 U（含部分映射），9 条已判不成立/降级/需求边界关闭，12 条尚无独立 U 编号或映射不完整。
- 主要待补：01A-003/004/005、01B-003/004/005、01C-F05、01C-F06 字段校验扩展、03-008、04A-07 与两个 pending 风险、04B-05 显示名和 04B-08 异构服务测试。
- 本阶段完成的是覆盖盘点，不是所有技术问题初核完成。第二阶段先补编号与来源映射，再按生产可达性、跨模块调用链和执行证据逐项核验。
- Gemini 的阶段性技术评价及审计经验总结已归档在上述覆盖盘点文档；最终对外评价应等第二阶段核验完成后再定稿。
- 本阶段仅更新审计文档；不代表修复授权，不涉及业务源码、测试源码、CI、APK、部署或真机验收。


## 10. 第二阶段补充编号与定点核验（2026-12-17）

第二阶段完整记录：`docs/audit-reviews/GEMINI_AUDIT_SECOND_STAGE_VERIFICATION_20261217.md`（提交 `ebb27a0df158dff83a94f2fdc9de80d8196c0540`）。

| 新编号 | 来源 | 主题 | 当前结论 |
|---|---|---|---|
| U-28 | 01B-003、PENDING-04A-01 | 通用 Outbox recovery loader 未保持 endpoint provenance/pinning；scan 后新 suspect endpoint 可能覆盖消息历史 endpoint | **三服务真实 recovery worker SQLite/UDP loopback 集成复现**：chat.py/rescue2.py/server2.py scan→batch→resume→UDP sender 真实运行，竞态仅由 due_peer_loader seam 注入；active lease 正向控制通过。Medium；非 Android/Windows/Armbian/OEM 真机验收 |
| U-29 | 01A-003 | 重复 JSON key 双端解析 | **双向 signed fixture 直接验证**：Android API30/34 JSONObject 与 Python json.loads 均 last-key-wins（含 escaped-equivalent key）；HMAC 对折叠后的 effective object 验证，改动最后生效 body/auth 会失败。未发现双端差异或 HMAC bypass；Low / parser hardening |
| U-30 | 01B-004、01C-F05 | LAN JSON codec 双端执行测试缺口 | **主要测试治理缺口已补齐并确认性重跑**：六种 packet type 的 Android/Python 双向 signed byte fixtures、逐字节相等与对端 decode；Robolectric API21/25/30/34 共 8 executions，0 failure/error/skip；Python 最终 2 tests 通过；schema/HMAC negative matrix 通过。Run #50216938705 completed/success。API35 与真实多路径设备仍待补；U-01 slash/non-BMP 差异独立保留 |
| U-31 | 01C-F06 | 可选字段控制字符/长度策略不完整 | **双端 API21/25/30/34 验证**：peer_id 拒绝 controls/129 bytes；metadata controls 与 512-char fields、非 fragment message_id 129 bytes 接受，fragment message_id 128-byte cap；Android 入站 message_id 进入 FileLogger 原始 Logcat/内存路径，磁盘仅转义 CR/LF，Rescue2 诊断也仅转义 CR/LF。Low / schema + log hygiene；非 auth bypass，需合并 U-18 评估 |
| U-32 | 03-008、04A-07 测试主题 | ReceiveGate 并发/取消/窗口测试不足 | **具体缺口已补测**：真实 SQLite + production coordinator overload 双线程 gate 竞争，Path A stale commit 后 Path B completion probe 恢复 final ACK、Inbox exactly-once；用户取消后已发送消息的迟到 ACK 语义回归。Run #50218636507：55 tests / 0 fail。U-10 已覆盖窗口边界；真实双 socket/同时不同 fragment 写事务与 04A-07 全仓测试质量审计仍待验证。测试治理，不是运行时漏洞 |
| U-33 | 01A-004 | Authenticator 全仓调用点、线程池与 PSK overload | **生产调用链已核验并执行验证**：服务端 listener/session 与客户端均在 readFully 前设 15s timeout；2 个 worker + SynchronousQueue + reject-close；TrackingService 使用 per-peer secret provider，SenderWorker 按 targetPeerId 取 key，String group-PSK overload 无生产调用点。新增 partial preamble 1s timeout 实测；31 tests / 0 fail。Low API misuse hardening，当前生产风险未成立 |
| U-34 | 01A-005 | ECDH Provider 负向测试 | OpenJDK17 host JCA 负向测试：P-384、RSA SPKI、malformed X.509 均被 provider 拒绝；4 tests / 0 fail。未覆盖 Android ART/OEM Provider；无显式 ECParameterSpec 比较仍属 defense-in-depth 建议。未证实漏洞 |
| U-35 | 01B-005 | fragment ACK 热路径重复 schema/PRAGMA 检查 | **file-backed SQLite microbenchmark 完成**：128 ACK × 3 轮；baseline 0.653507ms/ACK vs schema-ready reference 0.488417ms/ACK（1.338×）；每 ACK 2 connections + 1 PRAGMA table_info，reference 1 connection。当前生产 helper 少一个 CREATE TABLE，时间为保守上界；计数仍适用。Low 性能治理，无 runtime 修复 |
| U-36 | PENDING-04A-02、04B-06 边界 | ACK endpoint 锁仅进程内有效 | **spawn 子进程复现同 scope/shared DB 窗口**：跨进程 RLock 不共享；但当前 chat.py 独立 DB，server2/rescue2 虽共用 chat_dedup.sqlite3，sender_scope/receiver_scope 分别为 server2/rescue2，ACK/peer 查询按 scope 隔离。当前 intended topology 未发现跨服务影响；Low 条件性风险，仅同 scope 多进程适用 |
| U-37 | 04B-05 | chat.py retry 固定 Web_Guest 显示名 | **真实函数执行确认**：Web UI 初始 Guest_417 → send_chat_v2 保留动态名；短消息与长消息 retry 均固定 Web_Guest。Outbox 不持久化 display_name；仅独立模式 UI label 不一致。Run #50221356652：1 test / OK。Low，不影响 peer identity/auth/delivery |
| U-38 | 04B-08、04A-07 测试主题 | server2/rescue2/chat.py 异构多进程测试不足 | **现有覆盖已盘点并重跑**：3 个独立 server2 processes + real UDP/TCP（3 tests）；三服务 recovery workers 同进程 + UDP/SQLite（6）；TCP network（6）；cross-language（4）；Windows server2 process lifecycle（1）；合计 20 / OK。真正缺口是三种服务同时作为独立 OS processes 的共享/隔离 DB、scope、UDP/HTTP、retry 与 shutdown E2E。测试治理，不是运行时漏洞 |

### 第二阶段归类校正

- U-28 已由第五阶段重新收窄：suspect Peer 使用历史 endpoint 重试是既有设计；风险是通用 loader 取当前 Peer endpoint，而专用 fragment loader 会在无有效新 lease 时 pin 到 `last_endpoint`。详见第五阶段报告；loopback harness 尚未运行。
- U-35 有源码热路径证据，但尚无测量，保持性能建议，不作为安全漏洞。
- U-36 仅证明进程内锁不跨进程；SQLite 自身仍有事务语义，不能据此宣称 ACK 错误接受或必然丢失。
- U-29/U-31/U-33/U-34 均保留条件性或防御性边界。
- U-30/U-32/U-38 属于测试工程缺口，不加入运行时漏洞计数。
- U-37 是消息展示一致性问题，与 U-06 retry wake 分离。
- U-18 的字段范围已扩展到 U-31；U-06 仍只表示 retry wake，不吞并 U-37。

本阶段仅更新审计文档；未修改生产/测试源码，未执行新测试或 CI，未修复、合并、构建/安装 APK、部署或真机验收。


## 11. 第三阶段隔离确定性实验结果（2026-12-17）

完整实验记录：`docs/audit-reviews/GEMINI_AUDIT_THIRD_STAGE_EXPERIMENTS_20261217.md`（提交 `2cd65e5d0a3b53421900d157bb07940cf37e9fd0`）。

- **U-28：隔离 SQL 实验复现成功。** 使用固定基线 loader SQL 和等价首次发送 predicate，expired lease Peer 仍被 recovery loader 返回（1 行），active+lease 首次发送查询返回 0 行。chat.py/rescue2.py 后续调用链已追到 send 函数。证据层级是等价 SQL + 静态调用链，不是项目真实模块或 UDP 集成测试。U-28 维持 Medium，需真实 loader/worker + loopback UDP 验证。
- **U-36：两进程时序模型复现成功。** A 进程持有自己的 RLock，模拟 sendto 后尚未写入 last_sent_endpoint；B 进程的独立 RLock 不阻塞，执行生产 ACK predicate 等价 SQL 得到 no-match；A 随后完成写入。证明锁不能跨进程，但未证明部署中存在相同 DB + 相同 sender_scope，也未证明错误接受或最终交付失败。继续列为条件性可靠性风险。
- 本阶段未调用真实项目 Python 函数，未运行 loopback UDP、未执行项目测试/CI。工作流文件头注明 do not start this workflow，因此没有触发 workflow。
- 不得将隔离模型结果标注为生产复现或 CI 通过。



## 12. 第四阶段：U-36 拓扑可达性与 U-28 lease 入口再核验（2026-12-17）

完整记录：`docs/audit-reviews/GEMINI_AUDIT_FOURTH_STAGE_TOPOLOGY_20261217.md`（提交 `770d067fa40d0d56360670190691a27569157d3d`）。

- **U-36 结论收窄并建议降级 Low/条件性架构风险**：server2 与 rescue2 默认可能共享同目录 `chat_dedup.sqlite3`，但分别使用 `sender_scope=server2` 与 `sender_scope=rescue2`；chat.py 默认独立 DB 且使用 `sender_scope=chat.py`。ACK endpoint predicate 同时按 scope/message/peer/endpoint 匹配。共享 DB 本身不足以让两个不同服务的 Outbox 行互相进入 ACK 匹配窗口。只有同一 scope 被多个进程实例共用 DB 等异常/未来拓扑，第三阶段模型窗口才具备业务可达条件。当前不认定默认三服务拓扑存在 ACK 错误接受或交付失败。
- **U-28 风险收窄但保留 Medium**：`load_pending_outgoing_for_peer()` 自身没有 active+lease SQL 条件；但常规 `list_due_outgoing_peers()` 上游扫描有 active+unexpired lease gate，首次发送 `load_active_pending_targets()` 也有该条件。恢复 worker 在 scan/挑战确认到实际 dispatch 之间仍可能遇到 lease 到期，最终恢复发送函数未再次校验；目前没有真实 UDP 证据证明此竞态已触发。
- **验证状态**：本阶段完成固定基线数据库路径、sender_scope、ACK/发送调用链及 U-28 上游入口静态核验；未运行真实模块、loopback UDP、项目测试、CI、构建、APK、部署或真机验收。
- **下一步**：优先建立真实模块级 U-28 测试 harness，覆盖 scan 后 lease 到期、active lease 正向控制、endpoint 变化、短消息与分片。workflow 仍明确禁止启动，不得擅自触发 CI。



## 13. 第五阶段：U-28 endpoint provenance 与 loopback harness（2026-12-17）

完整记录：`docs/audit-reviews/GEMINI_AUDIT_FIFTH_STAGE_U28_LOOPBACK_HARNESS_20261217.md`。

- **U-28 语义校正**：既有 `test_retry_only_returns_unacked_fixed_targets` 明确允许 Peer 降为 suspect 后继续从历史 endpoint 恢复未完成固定收件人消息。因此“没有 active+lease predicate”不能单独作为缺陷。真正风险是通用 loader 返回当前 `lan_peers.endpoint`，未像 `load_outgoing_fragment_targets_for_peer()` 一样在无有效新 lease 时 pin 到 `last_endpoint`。
- **调用链证据**：`scan_recovery_peer_snapshot()` 先 due scan 再读取未过滤 active/lease 的历史 peer snapshot；服务恢复入口只检查 peer/endpoint/支持端口，不复核 status/lease/last_verified_at；通用 loader 取当前 endpoint。scan 与 snapshot/dispatch 间 route 变化可导致旧的 due eligibility 搭配新的 suspect endpoint。
- **测试 harness**：审计分支新增 `tests/test_u28_recovery_loopback.py`，含 active route 正向控制、短消息 scan/snapshot race loopback、分片 route-change loopback、专用 fragment loader 历史 endpoint pinning 对照。
- **执行边界**：测试文件已提交，但未在本环境运行；仅通过 AST 语法解析。环境无 GitHub 网络且无仓库 checkout；未执行 SQLite/UDP 测试、现有测试套件或 CI。不得标记测试通过。
- **评级**：U-28 暂维持 Medium，但根因描述收窄为通用恢复路径 endpoint provenance/pinning 不一致，而不是禁止所有 suspect/historical retries。修复应保留旧成功 endpoint 的恢复能力，阻止未经验证的新 endpoint 覆盖它。
- **U-36**：维持第四阶段 Low/条件性架构边界结论。
