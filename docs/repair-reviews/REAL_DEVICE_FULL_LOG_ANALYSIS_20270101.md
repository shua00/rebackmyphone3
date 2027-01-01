# 2027-01-01 真机全量日志分析基线与问题台账

## 1. 状态、范围与治理边界

- **当前阶段：** PHASE A — FULL FIELD-LOG INVENTORY / READ-ONLY ANALYSIS IN PROGRESS。
- **目的：** 对 2027-01-01 真机日志做全量问题盘点，不把调查范围限定为 PC 群聊；同时保留现有 PC Rescue2 群聊回归报告作为子专题。
- **分析工作线：** 独立于 U01–U39 原始审计闭合，也独立于 Integration 修复/验证工作线。
- **授权边界：** 本轮只读日志、源码和文档分析。未修改运行时代码、测试代码、构建配置、workflow 或数据库 schema；未触发 CI/AVD；未创建分支、PR 或合并；未要求用户进行 PC 操作或真机复现。
- **Production 边界：** Production 运行时代码保持冻结；Production 仅在本轮全量分析完成后同步最终问题状态与决策。
- **修复边界：** 尚未授权实施任何代码修复。所有候选问题先进入本报告台账，完成证据和根因分层后再统一排序。

## 2. 当前基线

| 用途 | 基线 | 说明 |
|---|---|---|
| 分析开始时 Integration code baseline | `251e35b8ea7615bffa2ea5e3fbfbfa6d4db7a72a` | 本轮现场源码比较基线；本报告与交接文档的首次归档提交为 `1b77cf633d77ff1e82688e10d4126eed2ea84cde`（docs-only），未改变运行时代码。后续继续前必须重新读取最新 HEAD。 |
| PC 现场最后运行源码基线 | `9ac4fc65f6a7f54d3684d85f7c7c97e58aaaa3fd` | 用户确认 PC 最后运行的是当前 Integration 最新版；日志自身 `git_commit=unavailable`，因此此 SHA 是用户确认 + 时间线基线，不是日志内嵌的密码学证明。 |
| Android ZTE / Redmi Note 8 V2520 | `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8` | 标签 `20261229-0842-V2520`；UTC+8 2026-12-29 08:42；Build APK #4953。 |
| Redmi 4X 现场版本 | `20261217-0125-V2520` | 比 ZTE/Note 8 的 12/29 构建早约 12 天；Android API 25。不可作为同构建横向样本。 |
| Production 当前 HEAD | `815e646ed6a6fa73601e24daaa037cc265a458ca` | 与此前记录的 `aebdf74b` 相比为文档提交；比较结果未见 Production 运行时代码变化。Production 继续冻结。 |

### 2.1 PC 版本身份可信度

PC 日志的 `build_version=20261126-1445`，且 `git_commit=unavailable`、`build_identity_status=unavailable`。该版本标签明显早于 2027-01-01 现场日期，不能用它证明 PC 二进制对应哪个 Git SHA。尊重用户确认“最后运行当前 Integration 最新版”，但文档必须保留“日志内无法独立证明二进制 SHA”的限制。

### 2.2 当前 Integration 源码基线（关键文件 Blob）

| 文件 | 当前 Integration Blob SHA |
|---|---|
| `rescue2.py` | `1842091d3aa647902a76d53703f7bb2ced94614a` |
| `lan_p2p_network_paths.py` | `93910c3714a247ff765b429eda2d931b7a0af5ea` |
| `app/src/main/java/com/example/devicefinder/TrackingService.java` | `cb17b026c1e0a1954985be9c2a602f183d4efa64` |
| `app/src/main/java/com/example/devicefinder/KeepAliveJobService.java` | `8564efea83900276a660d8d77ca69d634e3067b2` |
| `app/src/main/java/com/example/devicefinder/LanChatStore.java` | `f9d67d3b88752cdb8fbc580e7599ec12069287c1` |
| `app/src/main/java/com/example/devicefinder/LanChatPathRegistry.java` | `a134f3eb4b5963a1fba6f7c0fa623f7111a30cbc` |
| `app/src/main/java/com/example/devicefinder/LanChatPathDatagramSender.java` | `74670b7cd81396638dfd40b4f593ea1422587803` |

### 2.3 现场版本与当前源码的交叉核对

- PC 现场 SHA `9ac4fc65` 到当前 Integration HEAD：`rescue2.py`、`lan_p2p_network_paths.py`、`requirements-rescue2-admin.txt`、`requirements-lan-p2p.txt` 的 Blob SHA 相同。PC Path/ACK 相关代码在当前 HEAD 仍存在。
- `lan_p2p_core.py` 在 PC 现场 SHA 与当前 HEAD 不同；当前 HEAD 后续补入 `import uuid`。该差异不能解释 `PathMetadataUnavailable`，但 PC 日志没有 SHA，无法确认现场二进制是否包含该补丁。
- Android V2520 到当前 Integration：`TrackingService.java`、`LanChatStore.java` 文件级 Blob 有变化；但已逐方法比较，`getUniqueDeviceId()`、`startLocationUpdates()`、`acquireFreshLocation()`、`scheduleKeepAliveJob()` 及报告响应解析相关代码标记仍与 V2520 一致。`KeepAliveJobService.java` 与 `LanChatPathRegistry.java` Blob 完全相同；`LanChatStore.enqueueWithRecipientSnapshot()` 方法完全相同。
- `LanChatStore.upsertPeer()` 在 V2520 之后有变化：当前 Integration 增加了 sameObservedRoute 条件，允许同一 Peer/Path 观察路由上的特定序列竞争继续提交；因此 V2520 日志中的 `peer_store write_failed` 不可直接视为当前 HEAD 的同样行为，必须用当前测试验证。

## 3. 日志证据清单

| 设备/进程 | 路径 | Blob SHA | 版本/说明 |
|---|---|---|---|
| PC Rescue2 | `rz/270101/rescue2_runtime.log` | `ee5a69e94d80ad1210cae09990000e028117d1a5` | 2027-01-01 两次启动；用户确认 PC 真实 LAN IP 为 192.168.1.178，且当时启用 v2rayN。 |
| ZTE A2023BH | `rz/270101/ZTE_A2023BH_a631_20270101_133859_668202.log` | `204bc8ad8e475fbd95821e239a906e4fcdb78455` | MyOS 11.5.8 / Android 11 API 30 / V2520 20261229-0842。 |
| Redmi Note 8 | `rz/270101/Redmi_Note_8_9bbf_20270101_133900_011932.log` | `6a01f3237502601af9ab66da41acde59ef3256c1` | Android 15 API 35 / V2520 20261229-0842。 |
| Redmi 4X | `rz/270101/Redmi_4X_17cc_20270101_134154_339472.log` | `fc80b69242afeda4ad8554ce0d38e340dd53b37d` | ZIP 压缩日志包，内含 8 份文本日志，覆盖 2026-12-25 至 2027-01-01；Android API 25 / V2520 20261217-0125。 |

Redmi 4X 压缩包元数据：`runtimeLogTruncated=false`、`runtimeLogFlushComplete=true`；`diagnostic_history.reportCount=0`。因此运行时日志采集完整，但没有额外诊断历史快照。

## 4. 全量盘点的第一轮计数

下表为日志事件计数，不等于独立用户操作数；部分类别是周期性或重复日志。所有计数保留原始日志 SHA，可复查。

| 指标 | PC | ZTE | Redmi Note 8 | Redmi 4X |
|---|---:|---:|---:|---:|
| `peer.hello` 接收 | 27 | 32 | 63 | 229 |
| `peer.ack` 发送 | 0（PC 对入站 HELLO 的 ACK） | 32 | 63 | 229 |
| Peer Route verified | PC 侧未形成可比统计 | 24 | 37 | 236 |
| Challenge timeout | — | 79 | 35 | 81 |
| 持久化接收聊天消息 | 0 个 chat.fragment/message 处理事件 | 2 | 4 | 6 |
| REPORT HTTP 成功 | — | 100 | 77 | 278 |
| REPORT timeout | — | 11 | 9 | 35 |
| 主动定位刷新 timeout | — | 1 | 164 | 14 |
| 主动定位刷新成功 | — | 46 | 0 | 22 |
| 成功上报但无定位 | — | 0 | 77 | 0 |
| 日志上传失败 | — | 4 | 2 | 3 |
| HTTP 200 后下行 HTML/JSON 解析失败 | — | 0 | 2 | 0 |
| `startScan 返回 false` | — | 2 | 61 | 未见同类计数 |
| “UDP 监听已死”自愈日志 | — | 39 | 91 | 未见同类计数 |

**PC ACK 计数纠正：** 原 PC 专题报告中写的 54 次 `peer_hello_ack_send_failed` 把 27 条实际错误事件和 27 条 traceback 标题重复计数。正确的实际 ACK 发送失败为 **27 次**；另有 27 条对应 traceback。PC 日志中 `peer_hello_ack_sent=0`。

## 5. 关键问题与独立调查线

### F-CHAT-01 — PC Windows ingress Path 缺失，HELLO ACK 无法发送

**状态：现场症状已确认；具体 Path None 触发因素未确认。**

- PC 两次启动都记录真实 LAN IP 192.168.1.178，但 `subnet_broadcasts=` 为空、`beacon_sent=0`。
- PC 收到 27 个 `peer.hello`（23 来自 ZTE 192.168.1.137，4 来自 Redmi Note 8 192.168.1.77）；27 次 ACK 实际发送均因 `PathMetadataUnavailable` 失败，未见成功 ACK。
- PC 日志没有任何 `chat.fragment` / `chat.message` 处理事件。
- 当前 Integration `rescue2.py` 仍要求通过 `send_datagram_on_path(..., ingress_path)` 发送 HELLO ACK；当前 `recv_datagram_with_path(sock, 4096)` 调用未传入 Listener 启动时的 `interface_paths` 快照。
- `enumerate_ipv4_paths()` 依赖 `psutil`；缺包或接口查询异常会静默返回空集合。`requirements-rescue2-admin.txt` 未声明 psutil，而 `requirements-lan-p2p.txt` 有该依赖；部署是否安装 psutil 未确认。
- PC 当前 Path 文件和现场基线 Blob 完全相同；因此这条风险仍存在于当前 Integration。

### F-IDENTITY-01 — PC 与 Android Peer ID 均出现身份漂移，旧 Outbox 收件人不自动迁移

**状态：身份变化现场事实已确认；具体持久化数据丢失/迁移原因部分待证。**

- PC 旧 Peer ID：`rescue2-e863f19023bb48eaad95b2b0ca20d100`；新 Peer ID：`rescue2-843e809e20c544aa82c9b6315fe13743`。ZTE 对旧身份的定向 ACK 出现 8 次 `DIRECTED_PEER_MISMATCH`，同时又能发现/验证新身份。
- Redmi Note 8 先后观察到 ZTE 旧 ID `ZTE_A2023BH_929b` 与新 ID `ZTE_A2023BH_a631`。例如 1/1 13:30 的定向 challenge 仍期待旧 `_929b`，同一发现窗口却验证了新 `_a631`，旧 ID challenge 随后 timeout。
- Android 当前 Peer ID 由设备型号 + `ANDROID_ID` 后四位生成，并保存到 `device_finder_prefs/saved_device_id`。应用数据清除、重装或 Android ID 作用域变化可能导致身份变化；不能仅凭日志断言具体触发原因。
- PC Peer ID 从模块目录下的 `chat_dedup.sqlite3` 读取/生成，稳定性边界是 DB 文件而不是硬件。用户已确认曾在不同目录运行不同 Rescue2 版本；不同目录未共享 DB 是合理解释，但现场 DB 文件尚未取得。
- `LanChatStore.enqueueWithRecipientSnapshot()` 会冻结消息的已知收件人集合；发现窗口关闭后不会自动把新 Peer ID 加入旧消息。发送时 `resolveLanChatTargetRoutes()` 只接受与固定 target Peer ID 对应的当前 Peer×Path RouteBinding。
- 因此“新 ID 已发现/验证，但旧固定收件人仍离线、Outbox 保留待送达”与现场日志吻合。不能通过放宽 Peer ID 校验来修复；应保留身份安全边界，调查 DB/SharedPreferences 持久化和显式身份迁移/重新配对契约。

**跨端关联限制：** Android 日志合计出现 14 次对 PC 新 ID 的 Route verified（ZTE 11、Note 8 3）；而 PC 当前日志记录的 27 个入站 HELLO ACK 均失败。PC 日志没有 challenge nonce 与 Android 端事件的逐条关联，Android 端也没有 PC `runtime_instance_id`。这提示可能存在不同进程/版本的应答或日志相关性缺口，但目前不能认定是哪一种。必须在后续分析中保留为未决项。

### F-LOC-01 — Redmi Note 8 持续无法取得定位

**状态：功能异常现场事实已确认；设备/ROM/Provider 根因未确认。**

- Redmi Note 8 自检显示定位权限和后台定位权限已授予，GPS 开启，`FUSED_PROVIDER` 可用；`NETWORK_PROVIDER` 未启用，日志记录精度模式为 coarse。
- 程序确实请求 Fused/GPS 定位，但日志中 164 次主动刷新定位超时、0 次刷新成功。
- 77 次 HTTP 上报成功均标记“无定位”。
- 对照：ZTE 有 46 次主动刷新成功、仅 1 次超时，100 次上报均有定位；Redmi 4X 有 22 次刷新成功、14 次超时，278 次成功上报没有“无定位”记录。
- 当前 Integration 与 V2520 的 `getUniqueDeviceId()`、`startLocationUpdates()`、`acquireFreshLocation()` 方法一致；不能把它归咎于某个尚未实施的修复。下一步需只读核对 Android 15 ROM 的 Fused Provider/权限精度行为与异常日志缺口。

### F-UPLOAD-01 — PC 日志上传服务首次启动时广告了不可达的虚拟/非 LAN 地址

**状态：第一次启动的错误地址和设备端连接超时已确认；重启后的正确地址尚未验证上传成功。**

- PC 13:05:33 启动时 `local_ip=172.18.0.1`，HTTP receiver `advertised_ip=172.18.0.1`；本机同时存在真实 LAN IP 192.168.1.178。
- ZTE、Note 8、Redmi 4X 多次向 `172.18.0.1:9090` 上传日志，连接 15 秒超时。
- PC 13:38:39 再次启动时 `local_ip=192.168.1.178`，HTTP receiver 也改为广告 192.168.1.178。
- 没有捕获到第二次启动后 Android 再次上传的结果，因此不能宣称地址纠正后已验证成功。
- 当前 `get_local_ip()` 通过 UDP connect 到公网地址（如 8.8.8.8/114.114.114.114）推断本机 IP，而不是选择与 Android 设备同网段的 LAN Path。v2rayN 已启用是现场背景，但不能直接断言 172.18.0.1 就是 v2rayN 接口。

### F-REPORT-01 — HTTP 200 响应为 HTML，客户端下行 JSON 解析失败

**状态：两次现场响应异常已确认；服务器端原因未知。**

- Redmi Note 8 两次记录“上报已成功，但下行响应解析失败”，响应体以 `<!DOCTYPE` 开头。
- 当前 Integration 与 V2520 的报告逻辑一致：HTTP 200 后先设置 `success=true`，再尝试解析 JSON；解析失败只记录警告，不会把已成功的上传重新排队。
- 因此上传 body 被客户端视为成功，但该次响应中的命令/反馈不能被解析处理。需要服务器/代理端响应日志，不能仅凭客户端推断服务器实际业务处理结果。

### F-RESOURCE-01 — 15 分钟双保活与周期上报的空闲唤醒成本

**状态：周期机制和现场触发计数已确认；实际耗电量未测量。**

- `KeepAliveJobService` 注册持久化 15 分钟 JobScheduler 周期任务；`TrackingService.scheduleKeepAliveJob()` 另设 15 分钟 `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP)` 心跳；同时存在定时上报 Alarm。
- ZTE 约 45.7 小时内记录：15 分钟 Alarm 140 次、JobScheduler 保底唤醒 34 次、定时上报 Alarm 46 次、内存级周期计时器 7 次（合计上报触发 53 次）。
- Redmi Note 8 约 76 小时内记录：15 分钟 Alarm 184 次、JobScheduler 保底唤醒 101 次、定时上报 Alarm 63 次、内存级周期计时器 2 次（合计上报触发 65 次）。
- 这些是日志触发计数，不等于精确 CPU wake-lock 计数；多种触发可能时间重叠。仅凭电池百分比无法归因 App 耗电。
- 该机制与“near-zero idle / event-driven / 避免重复定时唤醒”的项目原则存在需要审查的张力，列为资源成本候选项，不在本轮直接修改。

### F-OBS-01 — “UDP 监听已死”自愈日志在无 LAN Path 时误报

**状态：日志语义问题已确认；未发现对应的 Listener crash 证据。**

- ZTE 有 39 次“自愈：UDP 监听已死”，Note 8 有 91 次。
- 同期 `LAN_LISTENER_STATE=UNAVAILABLE_NO_PATH` 分别 11/8 次；`Listener 启动/运行失败` 为 0；Listener bound 分别 14/13 次。
- 源码的 `triggerRescueListener()` 在没有有效 LAN Path 时会直接 defer，不会盲目启动 Listener。因此在 mobile-only/no-LAN 窗口，`isListeningForRescue=false` 被写成“监听已死”并不等于线程崩溃。
- 应把该日志状态拆分为“无可用 LAN Path”与“Listener thread/socket 真正死亡”；目前不把它列为 P0 监听崩溃。

### F-P2P-OBS-01 — Peer store / Route registry 阶段失败日志不能直接解释为数据库损坏

**状态：保护性拒绝与并发竞态的可能性较高；仍需更细诊断。**

- ZTE 有 1 条 `peer_store reason=write_failed`；Note 8 有 1 条同类记录及 4 条 `stage=registry reason=IllegalStateException`。
- V2520 的 `upsertPeer()` 在观察序列过期/推进时也会返回 false，并不只表示 SQLite 写入异常。当前 Integration 已对 sameObservedRoute 增加更宽容的序列处理，V2520 的单次 `write_failed` 可能已被当前 HEAD 缓解，仍需测试验证。
- `LanChatPathRegistry` 的异常保护 Listener/Generation/observation sequence 的新鲜性。Note 8 12/31 20:47:49 的一条 registry 拒绝与 Path generation 11→12 同秒发生，符合旧 Listener 代际失效的保护行为。
- 没有观察到 SQLiteException、database locked 或数据库损坏证据。日志未记录 IllegalStateException 的具体消息，当前无法对其余事件逐一归因。

## 6. 其他观察项（暂不判定为缺陷）

1. **REPORT timeout：** 4X 35、ZTE 11、Note 8 9 次。日志同时证明离线队列会保留并补发；Note 8 曾排队约 45KB/45 条并按 30+15 分批补发。需结合网络离线窗口，不把每次 timeout 都当代码缺陷。
2. **Wi-Fi scan throttling：** Note 8 61 次 `startScan 返回 false`，程序改读缓存（一次记录 15 个热点）。这与 Android 15 后台扫描限制相容；当前未记录缓存年龄，暂不判定数据错误。
3. **文件传输：** 日志显示 LAN_TRANSFER 配对控制 Host 和 Discovery candidate active/accepted，但没有端到端文件传输完成记录；本轮只能确认发现/配对路径活动，不能宣称文件传输已验收。
4. **进程稳定性：** ZTE/Note 8 日志未发现 FATAL EXCEPTION、ANR、OOM、SecurityException 或 SQLiteException。TASK_REMOVED 事件不等于进程崩溃；服务仍有后续启动记录。
5. **资源观测：** 日志内存占用字段大致为 ZTE 2–23MB、Note 8 3–26MB、4X 4–12MB；这些不是受控 RSS/CPU/电量测量。4X 电量样本约从 84% 到 65%，期间充电/使用情况未知，不作能耗归因。

## 7. 暂定优先级（不是修复授权）

| 暂定级别 | 项目 | 原因 |
|---|---|---|
| P1 candidate | F-CHAT-01 PC Path/HELLO ACK | 现场接收后 ACK 实际失败；当前 Integration 仍有同一源码路径。 |
| P1 candidate | F-IDENTITY-01 Peer ID 漂移 + 固定收件人 Outbox | PC 与 ZTE 均出现旧/新身份；旧 target 不会自动改绑新身份，直接影响群聊送达。 |
| 暂不纳入本轮 | F-LOC-01 Redmi Note 8 无定位 | 用户确认是长期存在的系统问题，明确要求本轮暂不分析；保留历史证据，不进入本轮修复候选。 |
| P2 candidate | F-UPLOAD-01 PC 日志上传地址选择 | 首次 PC 启动广告 172.18.0.1 导致设备上传超时；重启后广告地址已变为 192.168.1.178，尚无重测。 |
| P2 candidate | F-REPORT-01 HTTP 200 + HTML 下行解析失败 | 影响命令/反馈处理；仅两次，服务器端原因未知。 |
| P2 candidate | F-RESOURCE-01 周期唤醒成本 | 双 15 分钟保活 + 周期上报；需测量，不得凭电量百分比归因。 |
| P2/observability | F-OBS-01 / F-P2P-OBS-01 | 自愈状态文案与拒绝原因不够精确；未证明真实 Listener crash 或数据库故障。 |

上述编号仅为 Integration 分析候选编号，不是 Production 的最终 issue ID；不新增 U 编号。

## 8. Phase A 剩余未决事项与交接点

已完成对当前四份现场证据集的全量读取、计数复核和可用源码链分析。下列事项不是遗漏的本地分析步骤，而是现有日志/源码无法提供的外部事实：

1. **PC responder/runtime 精确归属仍未知：** PC 与 Android Peer ID 漂移、同 endpoint mismatch、13:09–13:40 PC log gap 已建立时间线；但 PC 日志没有自己的 Peer ID、逐包 challenge nonce，也没有 Android 可关联的 PC runtime_instance_id。无法判断 Android 收到的每个 ACK 对应哪个 PC 进程。Windows SO_REUSEADDR 是代码风险，不代表现场并发 bind 已证明。
2. **身份变化的触发动作仍未知：** ZTE 旧 ID `929b` 与 V2520 运行时新 ID `a631` 的交接时间已被日志夹定；PC `e863`→`843e` 同 endpoint 漂移已确认。不同 Debug 签名与不同 SQLite 目录是高置信度机制解释，但现场安装历史、SharedPreferences、SQLite 文件路径未提供，不能进一步证明具体操作。
3. **PC 日志上传的修正结果未知：** 错误 URL 生成机制和首次超时已确认；13:38 后广告 `192.168.1.178`，但没有后续上传结果。PC receiver 未写逐请求 access log，服务器/设备侧证据缺失。
4. **HTTP 200 + HTML 的服务器来源未知：** 两次 HTML 响应和客户端 success/parse 顺序已确认；没有云端/代理服务端日志，不能判断是登录页、反向代理、默认站点还是短时服务异常，也不能确认两次 report body 是否真正入库。
5. **资源成本只能到触发层：** 15m Alarm、JobScheduler、Report Alarm、内存 timer 的源码路径、次数和同秒重叠已去重；没有受控 CPU、radio、Doze、battery historian 或对照实验，不能给出耗电结论。Wi-Fi scan cache age 也未记录。
6. **文件传输未验收：** Note 8/ZTE 日志最多证明发现/配对候选活动；4X 八份日志没有任何 LAN_TRANSFER 事件。没有端到端文件完成证据。
7. **场景覆盖缺口：** 本轮可证明 Wi-Fi 子网切换、offline 窗口及 ZTE 一次 Wi-Fi/mobile 转换；没有明确 hotspot/SoftAP、STA+AP 或 Android VPN 证据。

**明确排除：** Redmi Note 8 定位问题按用户决定从本轮范围排除，不再分析、不进入修复候选；原始 F-LOC-01 证据保留。Note 8 的群聊、身份、HTTP、上传、资源与网络问题仍在范围内。

**阶段结论：** Phase A 对当前可用现场日志和 Integration 源码的离线分析已达到“可冻结”状态。未决项均已标注为缺少外部证据，不应通过猜测补齐，也不需要反复重扫已读取的日志。下一步应先冻结分析台账，再生成统一修复优先级/批次建议；此阶段仍不改代码、不触发 CI/AVD、不要求用户 PC 现场操作。只有用户明确授权后才进入修复。

## 9. 长对话恢复快照

- 分析主报告：本文件；进度索引：`docs/WORKSTREAM_REGISTER.md §1370–§1382`。
- Integration **运行时代码分析基线**：`251e35b8ea7615bffa2ea5e3fbfbfa6d4db7a72a`；当前 Integration HEAD：`ceb2ed9ac85f79d1039cc719e4cb1ee37e79e15d`。从分析代码基线到当前 HEAD 共 16 个提交，GitHub compare 确认只改了 3 份文档，无运行时代码/测试/workflow 变化。
- Production **运行时代码冻结基线**：`815e646ed6a6fa73601e24daaa037cc265a458ca`；当前 Production HEAD：`ede1133472d006df86910f14922c83a81b0322e4`。其后 4 个提交仅改 3 份权威文档，无运行时代码/测试/workflow 变化。
- 当前阶段：Phase A 可冻结；未开始代码修复。
- 不要求用户启动 PC、运行命令、重现或现场验证；PC 暂不可用。
- 不把现场问题并入 U01–U39；不另起群聊架构；不放宽 Peer ID/Path 安全边界。

## Addendum B — Historical identity timeline, unlogged PC responder, and Redmi 4X resource evidence

### B1. Identity timeline expansion from the Redmi 4X archive

The 8-file Redmi 4X archive provides a longer peer-history window than the 1/1 snapshots. Its route-verified peers include:

| Peer ID | First/last observed route verification | Endpoint(s) in 4X log | Interpretation limit |
|---|---|---|---|
| `ZTE_A2023BH_1dce` | 12/25 00:18 – 12/26 16:57 | 192.168.1.8 / .4 / .6 | Same model label; physical unit not proven. |
| `ZTE_A2023BH_929b` | 12/26 17:42 – 12/30 08:14 | 192.168.1.4 / .6 / .8 / .52 / .35 / .5 / .223 | Same model label; later Note 8 still targets this old ID. |
| `ZTE_A2023BH_a631` | 12/31 19:08 – 12/31 21:36 | 192.168.1.35 / .5 | Matches the 1/1 ZTE log identity; .35 was also used by `_929b` earlier. |
| `rescue2-e863...` | 12/25 08:05 – 12/28 17:45 | 192.168.1.178:8889 | Historical PC identity at the user-confirmed PC LAN address. |
| `rescue2-4cd4...` | 12/25 20:23 – 12/31 21:36 | 192.168.1.13/.14:8889 | Could be another PC, another interface, or another Rescue2 installation; do not map to the .178 PC without evidence. |
| `Redmi_Note_8_3225` | 12/25 11:32 | 192.168.1.187:8888 | Historical Note 8 model identity; current 1/1 Note 8 log uses `Redmi_Note_8_9bbf`. |

The 4X itself continues to use `Redmi_4X_17cc` throughout its archive. Additional ZTE IDs `_7ed8` and `_2e9a` appear in peer observations but have no route-verified entry in this summary; they are not counted as verified identity transitions.

The same-model IDs and overlapping/reused endpoints strongly suggest identity churn for at least some test devices, but the log set does not contain serial numbers or an authoritative physical-device inventory. Multiple physical devices of the same model remain possible. The PC identities at .178 and .13/.14 may also represent separate hosts or different installations; they must not be merged by assumption.

### B2. Strong evidence of an unlogged PC responder during the 1/1 route-verification window

- Redmi Note 8 verifies the new PC ID `rescue2-843e...` from `192.168.1.178:8889` at approximately 13:33, 13:34 and 13:37.
- The supplied PC `rescue2_runtime.log` has no inbound `peer.hello_received` events in the 13:09–13:40 gap. Its second logged process starts at 13:38:39; the 13:33/13:34/13:37 Android route verifications predate that start.
- The PC log contains only the 13:05 and 13:38 starts, while the Android endpoint sees a responder at .178:8889 during the gap. The `rz/270101` folder contains only this one PC runtime log; the tempfs tree search found no second 1/1 PC runtime log.
- This strongly suggests another/unlogged listener or process, or an incomplete log source. The user's confirmed history of running multiple Rescue2 versions/directories makes this plausible, but the responding executable and its Peer ID persistence file cannot be identified from available logs.
- Do not attribute every Android Route verified event to the logged Integration process. Future evidence should correlate challenge nonce, PC `runtime_instance_id`, PID, executable path, Peer ID and listener port.

### B3. Upload timing correction

The last observed Redmi 4X upload attempt to `172.18.0.1:9090` is at approximately 13:38:16, before the second PC process advertises `192.168.1.178` at 13:38:39. Thus none of the supplied Android logs verifies upload success after the PC corrected its advertised address.

### B4. Resource and stability extension

- Redmi 4X (older 20261217-0125 build) records about 590 15-minute keepalive Alarm events, 245 JobScheduler periodic wake events and 250 report-related Alarm events across roughly 157 hours. These are trigger-log counts, not deduplicated CPU wake locks; some may overlap.
- The 4X archive contains no FATAL EXCEPTION, ANR, OOM, SecurityException or SQLiteException markers. Its logged memory field ranges about 4–12MB; battery samples move from about 84% to 65% over the archive, but charging and user activity are uncontrolled.
- Current Android code also requests a persistent Fused location subscription with a 60-second minimum interval and 0m distance in the relevant mode. This is an additional resource-review candidate, not proof of actual 60-second radio use or battery drain.

These additions refine F-IDENTITY-01 and F-RESOURCE-01. They do not change the read-only boundary or authorize implementation.

## Addendum C — CI Debug signing-key comparison explains Android Peer ID churn

### C1. Actual APK certificate evidence

Two retained GitHub Actions artifacts were downloaded and their diagnostic Debug APK certificates were inspected with `keytool -printcert`:

| Build | Commit | Workflow run | Artifact | Diagnostic APK SHA-256 | Debug APK certificate SHA-256 |
|---|---|---:|---:|---|
| Build APK #4552 (2026-12-24) | `a5dda4174f0ca779728ca1deaf7e092f70313d0a` | `51685111361` | `17809240947` | `13265a7ef5292c1a5f31c2c915e28e78bee9deee07c9daf9cf1948ce8b76a5ed` | `F8:C8:47:FE:01:EC:20:57:BF:4E:31:D8:F3:F5:E0:5C:06:22:6C:E4:92:29:4B:0F:8D:B8:B1:B2:94:C1:E3:F8` |
| Build APK #4953 (2026-12-29; V2520) | `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8` | `52418447889` | `18100689451` | `b0ad723300d5b93550218cbdea2512fa86b0880c696a5315daa331e74821975c` | `24:26:8F:08:7B:03:EF:E1:21:E3:C8:20:3A:CD:5B:47:FF:FE:16:3B:6D:54:39:60:02:56:64:C4:D6:E0:54:E9` |

The certificate fingerprints are different. Both certificates identify as `CN=Android Debug`; their validity start times align with their respective build runs. This is direct artifact evidence that the Debug signing identity was not stable across these two CI builds.

### C2. Build-pipeline source evidence

- `.github/workflows/build.yml` builds the diagnostic APK using `gradle testDebugUnitTest assembleDebug` (around line 889); the AVD job also invokes `assembleDebug`.
- `app/build.gradle` defines no explicit `signingConfigs` or `signingConfig`; the workflow does not install or restore a fixed debug keystore. The release artifact is explicitly `app-release-unsigned.apk`.
- Therefore the diagnostic artifact uses the Android Gradle Plugin's default Debug signing configuration, and the retained artifacts prove that its signing certificate differs between at least Build #4552 and #4953.

### C3. Android ID consequence and confidence

Android's official documentation states that on API 26+ `ANDROID_ID` is unique to the combination of app-signing key, user and device, and may change when the APK signing key changes or after a factory reset. On pre-API-26 devices it is not scoped by app-signing key in the same way. References:
- https://developer.android.com/reference/android/provider/Settings.Secure#ANDROID_ID
- https://developer.android.com/about/versions/oreo/android-8.0-changes

The app's `getUniqueDeviceId()` builds the Peer ID from the model and the last four characters of `ANDROID_ID`, then saves it in SharedPreferences. The following chain is therefore strongly supported:

1. A new CI Debug APK has a different signing certificate.
2. Android will not install an APK signed by a different certificate as an in-place update; switching signing keys normally requires uninstall/reinstall.
3. Uninstall removes the app's `saved_device_id` preference.
4. The new installation reads the new signing-key-scoped `ANDROID_ID` and generates a new Peer ID on API30/API35 devices.
5. Existing peers and frozen Outbox recipient snapshots continue to reference the old Peer ID.

This is now the **highest-confidence explanation for at least part of the ZTE/Note 8 identity churn**, subject to mapping each old/new Peer ID to the exact installed build. It is not yet proof that every observed ID transition came from Build #4552 → #4953; other signing-key changes, factory resets, Android users or multiple physical devices remain possible.

The Redmi 4X is API25 and retained `Redmi_4X_17cc` in its archive; this is consistent with pre-API-26 Android ID behavior but is not, by itself, proof of which APK builds were installed on it.

**Correction to the earlier wording in F-IDENTITY-01:** clearing app data or reinstalling with the *same* signing key does not normally change ANDROID_ID on API26+; the official docs say the value remains stable across uninstall/reinstall when the signing key is unchanged (with a legacy OTA exception). The demonstrated signing-key change is the more relevant mechanism here.

### C4. Impact and boundary

- This is a build-pipeline / identity-continuity finding, not a reason to weaken Peer ID authentication or automatically rebind old messages to a different identity.
- A stable diagnostic signing key or an explicit identity migration contract may be considered only after the full field-log analysis is complete and the user authorizes implementation.
- No workflow, signing configuration, keystore, source code or APK was modified in this investigation.


**Build configuration file hashes:** `.github/workflows/build.yml` Blob `91f466df4c5ee6f779cf342584222379ef200309`; `app/build.gradle` Blob `9647a6812c03707626669cc463cea15ab35eae0f`. The workflow and Gradle file were read from the same Integration source baseline used in this analysis.

## Addendum D — Network-scenario coverage and Redmi Note 8 location-provider analysis

### D1. Network transitions actually present in the logs

| Device | Network log lines | Path Generation advances | Observed IP/path changes | What is not evidenced |
|---|---:|---:|---|---|
| ZTE A2023BH | 1,198 | 22 | Wi-Fi `192.168.1.223`, mobile `10.8.172.26`, later Wi-Fi `192.168.1.137`; one clear Wi-Fi→mobile→Wi-Fi transition is present. | No explicit hotspot/SoftAP, STA+AP or VPN state. |
| Redmi Note 8 | 223 | 17 | Wi-Fi `192.168.249.97` → OFFLINE → Wi-Fi `192.168.71.11` → later `192.168.1.77`. | No mobile, hotspot/SoftAP, STA+AP or VPN state. |
| Redmi 4X | 179 | 25 | Wi-Fi subnets/addresses include `192.168.10.3`, `192.168.1.4`, `.90`, `.9`, `.42`; 25 OFFLINE state events. | No mobile, hotspot/SoftAP, STA+AP or VPN state. |

The repeated `NETWORK status update` lines are not all network switches; Path Generation changes are the more useful topology-change signal. The logs do not include SSID/BSSID or an AP-role marker, so the different Wi-Fi subnets cannot be classified as home routers, phone hotspots, STA+AP, or roaming between known APs.

**Coverage conclusion:** this round provides evidence of Wi-Fi network changes, offline windows, and one ZTE Wi-Fi/mobile transition. It does **not** provide evidence that hotspot/AP, STA+AP, Android VPN, or mixed router+hotspot scenarios were tested. PC v2rayN being enabled is a confirmed PC-side background condition, not proof that an Android VPN scenario was exercised. This is a field-test coverage gap, not a demonstrated product defect.

### D2. Redmi Note 8 location: provider presence versus an actual fix

- The Note 8 log shows API35, coarse accuracy mode, GPS enabled, `FUSED_PROVIDER` present and `NETWORK_PROVIDER` disabled.
- The current code's `acquireFreshLocation()` waits only about **3 seconds** for a fresh fix. `startLocationUpdates()` registers a Fused update request with a 60-second minimum interval and 0m minimum distance.
- Android's LocationManager documentation says `FUSED_PROVIDER` was added in API31 and, if present, may combine inputs from other providers; provider presence does not guarantee that a location fix will arrive within this app's 3-second wait. GPS fix responsiveness also depends on GNSS signal conditions. Reference: https://developer.android.com/reference/android/location/LocationManager#FUSED_PROVIDER
- With coarse mode and no enabled Network Provider, Fused is the principal viable source in the observed state. A 3-second timeout may be too short for a cold/slow fix; a ROM/provider issue or background throttling is also possible.
- The logs do not record provider callback latency, per-provider request exceptions, or why each request returned no fix. Therefore the current conclusion is: **location outage confirmed; 3-second deadline/provider behavior is a leading hypothesis, not a proven sole root cause.**

### D3. Resource review refinement

The persistent 60-second Fused subscription is an additional periodic location-request cost candidate. This does not prove a 60-second GPS radio wake: Android providers control actual delivery and may batch/throttle. Resource review must distinguish API request cadence, callback cadence, radio activity and CPU wakeups; no battery-cost attribution is available in this log set.


## Addendum E — PC Path failure counters and cross-end correlation observability

- The PC summary counters report `udp_packet_info_unavailable=0` and `udp_path_metadata_unavailable=0`, while the same log contains 27 actual `PathMetadataUnavailable` exceptions when sending HELLO ACKs.
- This means the current counters do not expose the failure observed at the final Path resolution/send gate, or the counter update is skipped on that branch. Do not treat zero counter values as evidence that ingress Path metadata was healthy.
- The PC log also does not emit the peer's challenge nonce on `peer_hello_received` / ACK failure, and Android logs do not include the responding PC `runtime_instance_id`, PID or executable path. This prevents exact matching of Android Route verified events to a PC process.
- Recommended future observability requirements (not implemented): log packet type + challenge nonce + source/destination endpoint + local Path fingerprint + ifIndex + runtime_instance_id + process PID + Peer ID on both receive and ACK result; distinguish Packet Info missing, Path enumeration empty, ifIndex unmapped, destination mismatch, and send syscall failure.
- No code or logging changes were made in this analysis.


## Addendum F — Current-round power/thermal observations

- The current 1/1 ZTE and Redmi Note 8 logs contain no explicit “high power”, “system security service high power”, thermal warning, CPU, Doze or WakeLock diagnostic event.
- Sparse battery temperature samples: ZTE 36.0°C while charging at start and 33.2°C after unplugged; Note 8 32.0°C at start and 27.2°C later. These are only two samples per device, not continuous thermal monitoring.
- The earlier ZTE #4029 “system security service high power use” observation is not repeated in the current 1/1 ZTE log. Keep it as a historical prior-round observation, not a confirmed recurrence in this round.
- Battery percentages and these sparse temperatures do not establish App-attributable drain. The periodic wake-source counts remain a resource-cost candidate requiring controlled comparison.


### C5. Historical build-source cross-check

The two APKs are from the same Integration commit lineage: Build #4552 commit `a5dda4174f0ca779728ca1deaf7e092f70313d0a` is an ancestor of Build #4953 commit `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8` (comparison reports 686 commits ahead from #4552 to #4953).

At both build commits:
- Build #4552 `.github/workflows/build.yml` Blob `a10a5ec345236dca39f13d004e305897f9906738` invokes `assembleDebug`; `app/build.gradle` Blob `aa609d080b1fc09fc025d0f7c38af4a57369258b` has no explicit signing configuration.
- Build #4953 `.github/workflows/build.yml` Blob `91f466df4c5ee6f779cf342584222379ef200309` invokes `assembleDebug`; `app/build.gradle` Blob `24f4bb19e4ad49683ee55569d3a579f316862843` has no explicit signing configuration.

Thus the different Debug certificates are not explained by a deliberate signing-config change between these two commits. Both build paths rely on the default Debug signing setup, while the resulting certificates differ. This further supports an unstable CI Debug keystore as the cause.


### C6. Same Android package identity across the compared builds

At both Build #4552 and #4953 commits, `app/build.gradle` declares the same `applicationId "com.example.devicefinder"`, `versionCode 1`, and `versionName "1.0"`; no `applicationIdSuffix` is present. Thus these diagnostic Debug APKs target the same Android package, not parallel installable packages. Because their signing certificates differ, Android cannot accept the new APK as a normal in-place update; the usual installation path requires uninstalling the previous package first, which removes `saved_device_id` SharedPreferences. On the next launch, the new signing-key-scoped `ANDROID_ID` produces a new Peer ID.


## Addendum G — Windows UDP multi-process port-sharing hazard

### G1. Source facts

- Integration `rescue2.py` creates the UDP listener socket, sets `SO_REUSEADDR=1` before bind (current source around line 1397), then binds wildcard `0.0.0.0:8889` (around line 1399).
- No `SO_EXCLUSIVEADDRUSE` setting exists in the Integration listener.
- Production `rescue2.py` also sets `SO_REUSEADDR=1` before binding `0.0.0.0:8889` (around lines 1227–1229). This is an inherited behavior, not a newly introduced Integration regression.
- The old Production listener uses ordinary `recvfrom()` / `sendto()` and does not require the Integration Path metadata gate to send HELLO ACKs.

### G2. Windows socket semantics

Microsoft documents that on Windows `SO_REUSEADDR` allows another socket to bind to a port already in use; after a second bind succeeds, behavior for sockets sharing that port is indeterminate. `SO_EXCLUSIVEADDRUSE` prevents another socket from forcibly binding the same address/port. References:
- https://learn.microsoft.com/windows/win32/winsock/using-so-reuseaddr-and-so-exclusiveaddruse
- https://learn.microsoft.com/windows/win32/winsock/so-exclusiveaddruse

### G3. Field correlation

- The user confirmed that multiple Rescue2 versions/directories were tried on the PC.
- Android verifies a PC Peer ID from `192.168.1.178:8889` during 13:33/13:34/13:37, while the supplied Integration PC log has no inbound HELLO events from 13:09 to 13:40.
- An old Production process sharing the same UDP port could receive some packets and successfully ACK them through its legacy `recvfrom/sendto` path, while the Integration process logs Path failures for packets delivered to it. This is consistent with the evidence and would explain the cross-end discrepancy.
- The 4X archive also sees two Rescue2 IDs at different endpoints (.178 and .13/.14), but this does not prove they are two processes on the same physical PC.

**Assessment:** high-priority Windows multi-instance bind hazard; actual simultaneous process count and packet distribution are not proven because no complete per-process logs or Windows socket table are available. This should be investigated before attributing all ACK/Route results to one executable. No code was changed.


## Addendum H — PC 临时日志上传 URL 的源头与可复现代码链

### H1. 源码链

- Integration `rescue2.py:get_local_ip()`（约 377–404 行）先用 UDP socket `connect(8.8.8.8:80)` / `connect(114.114.114.114:53)`，再返回 `getsockname()`。这取得的是操作系统到公网目标的路由出口地址，不保证是与 Android 设备同网段、可从 Android 访问的 LAN 地址。
- Windows 上如果默认路由选择了 VPN/虚拟接口，返回值可能是虚拟接口地址；但本次不能仅凭 `172.18.0.1` 认定具体由 v2rayN 创建。
- `main()` 启动时只计算一次 `local_ip`，并将其传给菜单；菜单 [1]/[2]/[3] 及 C-4 生成临时 HTTP URL 时使用该启动值。
- `pull_logs_multi(target_ips, temp_url, clear_after)` 将该 URL 放进 `FIND_ME_UPLOAD_LOG` UDP 指令，Android 收到后把它作为 `tempUrl` 优先于已配置的云端 URL。

### H2. 现场时间线

- PC 第一次启动 13:05:33，receiver 广告 `172.18.0.1:9090`；Note 8 在 12:58:33、13:07:17、13:37:40 的上传指令日志仍使用 `http://172.18.0.1:9090/api/report`，其中 13:30:51 明确连接超时 15 秒。
- PC 第二次启动 13:38:39，receiver 广告改为 `192.168.1.178:9090`；Android 最后一条可见的上传 URL 仍在 13:37:40，早于第二次启动。没有第二次启动后使用 `192.168.1.178` 的上传结果。
- 因此，**地址选择算法缺少 LAN Path/目标网段约束已由源码确认；本次错误地址及连接超时由现场日志确认；修正后的上传成功尚未验证。**

### H3. 接收端日志缺口

- PC `LogReceiver` 的 `/api/upload_log` 成功处理后会更新内存 `RECEIVED_LOGS` 并打印收到日志，但 `log_message()` 被覆盖为空实现；收到 HTTP 请求不会形成标准 access log。
- 现有 PC runtime log 只记录 receiver 启动，不记录每个上传请求的接收结果。因此缺少接收记录不能单独证明请求未到达；当前提供的日志中也没有可核实的 `RECEIVED_LOGS` 计数或控制台输出。
- 后续需在本机接收端增加低成本、可关联的上传完成事件（设备ID、客户端IP、字节数、结果、request ID），但本轮不改代码。

## Addendum I — HTTP 200 非 JSON 与离线反馈回执语义

- Note 8 在 2026-12-29 11:33:54、11:50:02 两次记录 `上报已成功，但下行响应解析失败`，异常正文以 `<!DOCTYPE` 开头。这是两次 HTTP 200 返回 HTML 而非预期 JSON 的直接客户端证据。
- 当前 Integration `TrackingService.sendReport()` 在收到 HTTP 200 后先设置 `success=true`，再尝试 JSON 解析；解析失败只记日志，不会将该上报重新排入离线队列。该策略将“上报 body 已被 HTTP 端点接受”与“下行命令响应可解析”分开，但若 200 实际来自登录页、反向代理错误页或默认站点，则可能误把未处理的 body 视为成功。服务器/代理来源和 body 是否入库均未知。
- 两次 HTML 响应发生在 PC 本地 receiver 现场轮次之前；PC receiver 的 `/api/report` 路由源码会返回 JSON，不能把这两次响应归因于本地 PC receiver。更可能来自默认云端 URL 或中间代理，但没有服务器侧证据，不能定案。
- Note 8 10:55:32 的三条“离线补发成功但反馈确认不可读”是另一条代码路径：`postReportDirectly()` 对 HTTP 200 返回 true、允许删除已发送的离线 report 项，但 JSON/反馈确认失败时会保留 `command_feedback` 本地回执以便幂等补交。它不等同于两次 HTML 解析错误，也不能据此判定回执丢失。
- PC 本地 receiver 的 `/api/report` 与 `/api/upload_log` 都返回 JSON；当前客户端缺少 Content-Type/响应结构诊断，建议未来按 endpoint、HTTP code、Content-Type、response prefix/hash、request ID 区分 JSON、HTML、空响应及代理错误页。不得把完整敏感响应体写入常规日志。

## Addendum J — 15 分钟唤醒机制的源码执行关系（不等于耗电测量）

- TrackingService 启动阶段同时注册：15 分钟 AlarmManager keep-alive（`scheduleKeepAliveJob()`）、15 分钟持久化 JobScheduler（`KeepAliveJobService.scheduleJob()`）、周期上报 Alarm；进程存活期间还运行 in-memory report Runnable。
- `ACTION_KEEP_ALIVE` 会执行 maintenance/self-heal 并重新安排下一次 keep-alive Alarm；`ACTION_JOB_WAKE_UP` 走独立 self-heal 路径。两者不是同一个系统调度器，也不是同一 PendingIntent。
- 报告执行使用 `reportInFlight` 防重；硬件 Alarm 与内存计时器有 2 秒撞车保护；自愈路径另有 in-flight 合并。因此日志中不同唤醒计数不能直接相加为同等数量的完整服务启动/报告。
- 每次 report worker 最多持有 60 秒 PARTIAL_WAKE_LOCK；WifiLock 仅在 `enableWifiLock` 配置启用时获取，均在 worker finally 释放。它不是常驻持锁，但重复调度可能增加 CPU/无线电唤醒机会。
- 现场 ZTE 约 45.7h 记录 Alarm 140、Job 34、report-related 48；Note 8 约 76h 记录 Alarm 184、Job 101、report-related 63；4X 旧构建约 157h 记录 Alarm 590、Job 328、report-related 250。均为事件日志计数，存在同刻合并/重叠，不能作为精确 CPU wake-lock 次数或电池耗电归因。
- Note 8 12-29 11:33:50 同一秒出现两次 JobService 收到调度并分别启动 TrackingService 的日志（startId 27/28）。这是一条值得保留的重复调度/日志观察，尚不能判断是系统重复投递、日志重复，还是应用重复启动请求。

## Addendum K — 用户明确排除 Note 8 定位问题

- 用户于 2027-01-01 明确说明 Redmi Note 8 定位问题与系统有关、长期存在，本轮暂不分析。
- 原始 F-LOC-01 证据和此前观察保留作为历史材料；本轮不再查 ROM、Fused Provider、权限、定位超时或定位修复方案。
- F-LOC-01 从本轮优先级表和待办任务中移除，不进入本轮修复批次。此排除只针对 Note 8 定位，不排除该设备的群聊、身份、HTTP、上传、资源及网络问题。


## Addendum L — Redmi 4X eight-log archive deep scan and count corrections

### L1. Collection integrity and process lifecycle

- The ZIP contains 8 runtime text logs totaling **14,640 lines**, plus manifest/collection metadata. `runtimeLogTruncated=false`, `runtimeLogFlushComplete=true`, all 8 candidate runtime logs included. Diagnostic history reports zero snapshots; raw DB is intentionally not included.
- The app process changes from PID 20890 / processSession `6ca23815-47bd-471e-ba5b-fbb9af5a02a7` to PID 2834 / processSession `05f1d22a-ce6d-41da-9530-349d01d46846` at 2026-12-29 20:35. A `BOOT_COMPLETED` broadcast is logged at 20:36:27. This is consistent with a device reboot/restart boundary, not evidence of a crash.
- Across the included runtime logs there are no captured `FATAL EXCEPTION`, fatal signal, ANR, OOM, SecurityException or SQLiteException events. This does not exclude OS-level crash records absent from the archive.

### L2. The 25 “Socket closed” events are intentional Path retirement

- The 4X archive contains 25 `UDP ❌ 监听异常: Socket closed` lines and 26 “监听已绑定 8888” lines.
- Every sampled close is adjacent to `LAN_LISTENER_STATE=UNAVAILABLE_NO_PATH`, reason `all-lan-paths-retired`, and network/Wi-Fi loss; the log then reports the old listener generation retired and a new Wi-Fi socket generation being rebuilt.
- Therefore these 25 events are expected socket closure during network-path retirement, not 25 independent listener crashes. The older 2026-12-17 build logs the expected close at ERROR level, which is misleading.
- Current Integration source now distinguishes intentional retirement in the `SocketException` catch (around `TrackingService.java` 11763–11770) and logs only unexpected socket closure as failure. Preserve a regression test that intentional stop does not raise listenerFailed or emit a failure event.

### L3. Wake-source count correction

Recounting the eight raw files by event triplets gives:

| Event | Count | Counting rule |
|---|---:|---|
| 15-minute keep-alive Alarm | 590 | `WAKE_SOURCE=ALARM_KEEPALIVE` / matching 15-minute alarm log |
| JobScheduler periodic wake | **245** | `JobService 收到系统调度`, submit and periodic-wake log triplets |
| Report Alarm | 250 | `WAKE_SOURCE=ALARM_REPORT` / matching report alarm log |

The earlier report's 328 JobScheduler count is superseded by the raw-file recount of **245 actual JobService dispatches**. Do not sum these counts as unique CPU wake locks; the same wall-clock windows can overlap and the service coalesces some work.

### L4. Other 4X observations

- **REPORT:** 278 successful reports, 35 `REPORT timeout` events and one `Connection reset`; offline queue and later replay events are present. The timeouts must be interpreted with the 25 offline/path-loss windows, not all classified as code defects.
- **LAN file transfer:** zero `LAN_TRANSFER` or other file-transfer events across all eight logs. This device archive does not provide file-transfer end-to-end acceptance evidence.
- **P2P identity history:** the archive references `rescue2-e863f19023bb48eaad95b2b0ca20d100` at `192.168.1.178:8889` and `rescue2-4cd4ca9d299f4bda82e3c213de8e7072` at `192.168.1.13/.14:8889`. It also contains several ZTE_A2023BH suffixes (`1dce`, `7ed8`, `2e9a`, `929b`, `a631`). This proves multiple identities/endpoints were observed over the archive window, not that they were simultaneous processes or one physical device. Keep the physical-device mapping unknown.
- This remains an older Android API25 / `20261217-0125-V2520` comparison sample, not the same build as ZTE/Note 8 `20261229-0842-V2520`.



## Addendum M — Cross-device Peer ID timeline and PC responder/process correlation

### M1. ZTE Android Peer ID transition is now directly bracketed

- Redmi Note 8's peer history first sees `ZTE_A2023BH_929b` at 2026-12-29 09:39:48; the last old-ID reference is a directed challenge timeout at 2027-01-01 13:37:40, expected endpoint `192.168.1.223:8888`.
- The same Note 8 log first sees `ZTE_A2023BH_a631` at 2026-12-31 07:07:12 and continues to receive/verify it through 2027-01-01 13:36:54 at endpoint `192.168.1.137:38471`.
- ZTE's own 12/30 runtime log starts with `device_id: ZTE_A2023BH_a631`, build `20261229-0842-V2520`, and IP `192.168.1.223`. At 16:03:31 it successfully verifies PC ID `rescue2-e863...` at `192.168.1.178:8889`.
- Thus the old ZTE ID `929b` remains in other devices' peer/recipient state after the actual ZTE runtime identifies as `a631`. This is a concrete stale-identity/old-Outbox continuity problem, not merely an abstract possibility. The exact install event and whether Build #4953 alone caused the transition are still not directly logged.
- The different Debug APK signing certificates, API30 ANDROID_ID signing-key scope, same package name, and uninstall/reinstall requirement remain the leading explanation for the ZTE transition. The per-device mapping to the exact APK artifact remains unproven.

### M2. PC Peer ID changed at the same observed LAN endpoint

- ZTE 12/30 verified `rescue2-e863f19023bb48eaad95b2b0ca20d100` at `192.168.1.178:8889`.
- On 2027-01-01 ZTE receives `rescue2-843e809e20c544aa82c9b6315fe13743` from the same `192.168.1.178:8889` endpoint; a directed ACK bound to the old expected ID is rejected as `DIRECTED_PEER_MISMATCH`. The log contains 41 references to the new ID.
- The PC's two recorded process starts are 13:05:33 (`runtime_instance_id=331e3deb...`) and 13:38:39 (`runtime_instance_id=c46e5889...`), both reporting build_version `20261126-1445`. The supplied PC log has no inbound HELLO events between 13:09 and 13:40; Android sees the new PC ID at 13:11–13:35 and 13:37:25, before the second recorded process starts.
- Therefore PC identity drift at the same LAN endpoint is confirmed, but the responding process cannot be tied to either recorded runtime instance from current logs. Possible explanations include a different process/log, a logging gap/rotation, or a process launched from another directory. Do not state that simultaneous processes are proven.
- The 4X archive independently observed `rescue2-e863...` at `.178:8889` and `rescue2-4cd4...` at `.13/.14:8889` across its multi-day window. This confirms multiple PC-side identities/endpoints were present in the environment over time, but not that they were the same physical PC or simultaneous.

### M3. Port-sharing risk remains a separate code-level candidate

- Integration and Production both set `SO_REUSEADDR=1` before wildcard UDP `0.0.0.0:8889` bind and do not set `SO_EXCLUSIVEADDRUSE`.
- This is inherited behavior and can permit same-port multi-process binding on Windows with indeterminate packet distribution. It is a plausible explanation for the missing cross-process correlation, but the field evidence above proves identity drift and log/runtime ambiguity, not simultaneous binds.
- Future test must run two distinct Rescue2 runtime instances on Windows and assert deterministic exclusive ownership / clear startup refusal, while preserving legitimate single-instance LAN operation. No PC field operation is requested.

### M4. Identity/outbox investigation boundary

- Preserve strict Peer ID and Path validation; do not accept an ACK for a different expected Peer ID merely because the IP/port matches.
- Any future repair must distinguish: (a) same logical device after signing-key/build transition, (b) a genuinely different physical peer, and (c) another Rescue2 installation/database directory. An explicit trusted re-pair or identity migration policy is required before old fixed recipient snapshots can be reassigned.
- The exact SQLite/SharedPreferences state from the field devices is unavailable. Do not assume database deletion or data loss as fact.


## Addendum N — Listener self-heal and Peer admission failure reason precision

### N1. “UDP listener dead” is a confirmed false-positive condition

- Current Integration `TrackingService.selfHeal()` reads only `isListeningForRescue`; when false it logs `自愈: UDP 监听已死，重新拉起` and calls `triggerRescueListener()` (around lines 2019–2028).
- But the same current source models `UNAVAILABLE_NO_PATH` as a valid state, and `triggerRescueListener()` defers when no primary LAN Path exists. In a mobile-only/offline window, `isListeningForRescue=false` is expected; it does not mean the Listener thread/socket died.
- The ZTE/Note8 field logs contain 39/91 “UDP listener dead” self-heal messages, while explicit `UNAVAILABLE_NO_PATH` states are present and Listener bind/start failures are zero. The log wording is therefore not a reliable failure signal.
- Current source should distinguish: `UNAVAILABLE_NO_PATH`, `STARTING`, `READY`, `FAILED`, and `DESTROYED`; only a failed listener while a valid Path exists should trigger “listener dead” recovery.

### N2. `peer_store reason=write_failed` conflates freshness rejection and storage failure

- Current `LanChatStore.upsertPeer()` returns false for several non-I/O reasons, including observation-epoch/sequence freshness fences; it also catches SQLite/runtime exceptions and returns false.
- Current `TrackingService` maps every false result to `stage=peer_store reason=write_failed` (around lines 9768–9772). The field log's single such event cannot prove an actual SQLite write failure.
- There is no captured SQLiteException/database-locked/corruption evidence in the supplied ZTE/Note8 runtime logs. The event may be a legitimate stale-observation rejection, especially around repeated HELLOs; exact cause is unavailable.
- Future diagnostics should return/record a typed result such as `stale_observation`, `invalid_context`, `constraint_rejected`, `sqlite_error`, `other_storage_error`, without logging sensitive database content.

### N3. Registry IllegalStateException is a protected admission rejection with insufficient detail

- Current `LanChatPathRegistry.recordVerifiedPeerLocked()` can throw when there is no active Path listener, the ingress listener epoch changed, or a newer peer observation superseded the challenge ingress.
- Current `TrackingService` catches RuntimeException and records only `registryFailure.getClass().getSimpleName()`; therefore field logs show only `reason=IllegalStateException`, not which invariant rejected the route.
- The Note8 event at 2026-12-31 20:47:49 coincides with Path Generation 11→12. This strongly fits a stale listener/Path-epoch rejection, but cannot prove the exact exception message.
- These events should not be counted as route/database corruption without a typed reason. Add tests for each protected rejection and assert no stale RouteBinding is published.


## Addendum O — Scheduled wake timestamp de-duplication

The following counts are derived from exact timestamped trigger records, not battery or CPU measurements:

| Device | Keep-alive Alarm | JobScheduler | Report Alarm | In-memory report timer | Total trigger records | Unique trigger timestamps | Timestamps with 2+ source types |
|---|---:|---:|---:|---:|---:|---:|---:|
| ZTE (≈45.7h) | 140 | 34 | 46 | 7 | 227 | 212 | 14 |
| Note 8 (≈76h) | 184 | 101 | 63 | 2 | 350 | 262 | 64 |
| Redmi 4X (≈157h) | 590 | 245 | 250 | 0 | 1,085 | 859 | 175 |

Same-second overlaps:
- ZTE: Alarm+report 14; Alarm+Job 1; Job+report 1 (one triple-source timestamp).
- Note 8: Alarm+report 52; Alarm+Job 12; Job+report 13 (two timestamps include all three sources).
- Redmi 4X: Alarm+report 142; Alarm+Job 25; Job+report 19.

This shows that some sources fire at exactly the same second and application-level `reportInFlight` / self-heal guards can coalesce work. It does not mean the OS only woke once: separate AlarmManager/JobScheduler deliveries may still cause wakeups before the app merges them. The unique timestamp count is only a lower bound on distinct wake episodes because events separated by a few seconds may belong to the same maintenance window. No battery attribution is made.


## Addendum P — WP1/WP2 source-level verification (2027-01-01)

1. **Path freshness correction:** `rescue2.py` captures startup `interface_paths` for the startup beacon, but calls `recv_datagram_with_path(sock, 4096)` without a Path snapshot. `lan_p2p_network_paths.resolve_windows_ingress_path(paths=None)` enumerates current interfaces when each datagram arrives. The socket receive is blocking, so this is packet-triggered active-work, not an idle polling loop. The repair plan now explicitly preserves this freshness behavior; passing the static startup snapshot would risk stale Path resolution after Wi-Fi/VPN/adapter changes.
2. **psutil packaging gap:** `requirements-lan-p2p.txt` already declares `psutil>=5.9,<8`, but the Python component package builder does not include that requirements file or an install command in its generated README. The deployment identity document calls psutil optional/soft. Missing psutil and interface-query exceptions are silently collapsed to an empty Path tuple. The repair should add explicit degraded-state diagnostics and package install instructions without vendoring dependencies.
3. **Windows UDP bind:** current `rescue2.py` sets `SO_REUSEADDR` before binding UDP 8889. Simultaneous PC processes were not proven in the field; this remains a Windows socket-ownership risk, to be closed with exclusive bind semantics and a two-process Windows test.
4. **PC DB path contract mismatch:** `docs/PYTHON_SERVICE_BUILD_IDENTITY.md` claims `DF_RESCUE_DB_PATH` can override the Rescue2 database path, but current `rescue2.py` hardcodes `chat_dedup.sqlite3` beside the script. Implement the documented override while retaining the existing default and requiring explicit full-database migration; do not merge unrelated portable directories.
5. **Android signing mechanism:** current `app/build.gradle` has no explicit Debug signing config and the workflow builds/uploads Debug APKs without a stable signing keystore. `TrackingService.getUniqueDeviceId()` persists `saved_device_id`, and if absent derives it from model plus the last four characters of `ANDROID_ID`. Signing-key churn followed by uninstall/reinstall is a plausible explanation for identity changes, but the field logs contain no APK certificate fingerprints; it is not a proven cause.
6. **Scope split:** WP2A stabilizes diagnostic signing and PC DB path continuity. WP2B (authenticated, user-approved identity re-pair and old Outbox recipient migration) remains a separate security/product design gate. No IP-based identity substitution or automatic recipient rewrite is allowed.

Detailed file/test plan: `docs/repair-reviews/REAL_DEVICE_WP1_WP2_FILE_TEST_PLAN_20270101.md`. No runtime or test changes were made in this analysis.
