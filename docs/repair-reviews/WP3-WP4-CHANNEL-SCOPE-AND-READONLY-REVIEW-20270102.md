# WP3 / WP4 通道边界、现状与验收范围（2027-01-02）

## 1. 文档目的与基线

本记录固化 WP3 与 WP4 的只读源码核查结论、用户确认的 WP4 覆盖范围、实施顺序和验收门槛。它是 Integration 工作记录，不是代码实施授权。

- 仓库：`shua00/rebackmyphone3`
- 工作分支：`integration/device-finder-mainline`
- 本次写入前核验 HEAD：`d5d6d7f2da02542ec3c464db3526edd7203f34da`
- Production runtime 保持冻结；不在本工作中修改。
- 当前只读核查后续记录：`docs/WORKSTREAM_REGISTER.md` §1390–§1392。

## 2. WP3 与 WP4 必须保持的通道边界

### WP3 — Rescue2 直接 UDP 拉取日志，再由 Android HTTP 上传 PC

- PC Rescue2 通过 UDP 发送 `FIND_ME_UPLOAD_LOG`。
- Android `TrackingService` 收到命令后调用 `uploadLog(tempUrl, clearAfter)`，将日志 gzip 后 HTTP POST 到 PC Rescue2 的 LogReceiver。
- PC LogReceiver 保存上传文件并返回 JSON 回执。
- 这条链路不是 server2 的 `pending_commands` HTTP 通用下发队列；不能把 WP3 的 UDP 命令确认、日志上传回执与 WP4 的 server2 command feedback 混为同一 ACK。
- 已发现的核心缺口：当前多目标共用一个临时 URL；没有请求级 ID 贯穿 UDP 命令、Android HTTP 上传和 PC receipt；Android 以 HTTP 200 作为上传成功判断，未验证明确 JSON receipt 后再执行 clear-after。
- WP3 最小闭环因此涉及 PC Rescue2 路由/URL、Android 命令解析及 request ID 透传、PC receipt 持久化和 Android 成功回执校验。旧命令无 request ID 的兼容路径应保留，但标记为未关联，不能伪造请求关联。

### WP4 — server2 通用 HTTP 下行指令与反馈

- server2 通过持久化的 `pending_commands` 队列向 Android 下发 HTTP 指令；Android 在 report/report_batch 响应中取得 `pending_commands` 并分发。
- Android 通过 report/report_batch 上报 `command_feedback`；server2 将反馈写入 `command_feedback`，并返回 `feedback_accepted`。客户端只有在服务端明确确认后才应回收对应本地反馈。
- WP4 是上述通用队列和反馈契约的可靠性收尾，不是只修复某一个 action，也不是重写每个业务功能的执行逻辑。

## 3. WP4 覆盖范围（用户已确认）

**WP4 必须覆盖 server2 当前所有走通用 HTTP `pending_commands` 下发队列的指令及其反馈，陪护功能明确在内。**

覆盖范围不是按“查找设备”或某个单一功能抽样，而是按通用传输/调度/反馈机制全覆盖：

1. server2 当前所有可进入 `pending_commands` 的 action/type。
2. Android 对每种 action/type 的接收、解析、去重、分发入口和接受/拒绝结果。
3. 各业务 handler 的异步完成回调（如果存在），以及 `accepted` 与最终 `succeeded/failed` 的语义边界。
4. `command_feedback` 状态持久化、重启恢复、上报、服务端事务写入、`feedback_accepted` 确认和客户端回收。
5. 断网、超时、重复下发、重复反馈、HTTP 200 空响应/HTML/错误 JSON、服务端提交后响应丢失等失败恢复路径。
6. 陪护（陪护/守护类）相关 action 必须逐项列入 action inventory，并验证其真实路径确实经过通用队列；若发现某一陪护子功能使用独立 HTTP endpoint、UDP 或其他专用通道，则单独标出，不得虚称它已由 WP4 自动覆盖，应再确定是否纳入 WP4 扩展范围。

**当前尚未完成 action 全量清点。** 因此，本节确认的是 WP4 的范围规则，不表示已经证明所有业务 action 都经过该队列，也不表示每个 action 已完成测试。下一阶段必须先从 server2 的入队入口、管理端/调用端 action 产生点、Android dispatch 分支和陪护模块调用点建立双向清单，逐项追踪，不能只凭 UI 名称推断。

## 4. 当前已确认的 WP4 技术事实与风险

### server2

- `server2.py:init_db()` 建立持久化 `pending_commands` 表（命令 ID、设备 ID、action、payload、创建时间）。
- 同处建立 `command_feedback` 表，并对 `(command_id, device_id)` 建唯一约束，用于幂等反馈记录。
- `POST /api/report_batch` 与 `POST /api/report` 处理客户端反馈；服务端先完成 report 数据库写入，再处理 command feedback / executed IDs，响应 JSON 包含 `status`、`feedback_accepted`、`pending_commands` 等字段。
- 服务端按数据库事务结果决定是否确认，不能将“HTTP 请求到达”直接等同“反馈已持久化”。

### Android

- `TrackingService` 从 report 响应中读取 `pending_commands`，通过统一 dispatch 入口执行 action。
- 已有反馈状态包括 `received`、`executing`、`retry_wait`、`accepted`、`uncertain`、`succeeded`、`failed`；应在现有状态机上补强，不从头重写。
- `command_feedback` 保存在本地 SharedPreferences；`ackCommandFeedbackIfConfirmed()` 依据响应的 `feedback_accepted` 判断是否回收已确认反馈。
- 当前主 report 路径和 `postReportDirectly()` 存在响应体处理不够严格的问题：HTTP 200 会先被当作 report 成功；随后才尝试读取/解析 JSON。空响应、HTML 或无效 JSON 会进入解析异常路径。反馈自身在未得到足够 `feedback_accepted` 时会保留，但整体 report 成功标志与服务端业务 JSON 确认没有完全绑定，可能使 report 队列清理/重试语义与真实服务端接受状态不一致。
- 需要区分：report 数据前缀接受、command feedback 接受、pending command 下发三种不同确认语义；不能用一个 HTTP 200 代替三者。

## 5. WP4 必须建立的 action inventory

在任何 WP4 runtime 修改前，先形成可审计清单，至少包含：

| 字段 | 要求 |
|---|---|
| action/type | server2 实际入队的精确字符串 |
| 产生入口 | 管理端/API/自动化/其他服务端调用位置 |
| payload | 字段结构、可选项及兼容版本 |
| 下发路径 | pending_commands 的创建、筛选、返回位置 |
| Android 分发 | dispatch 分支与实际业务 handler |
| 陪护映射 | 是否属于陪护功能；关联的子功能/入口 |
| 执行语义 | 同步接受、异步执行、可否安全重放 |
| 反馈 | 状态变化触发点、最终回调是否存在 |
| 持久化/幂等 | 服务端唯一键、客户端本地记录、重启行为 |
| 测试证据 | 单测、服务端测试、端到端模拟覆盖 |
| 未知项 | 不可从代码证明的行为必须标 UNKNOWN |

清单必须同时从 server2 的 action 产生端向下追踪、从 Android dispatch 向上反查，避免遗漏只在一侧出现的 action。陪护必须作为独立核对项，不得因通用队列测试通过就自动宣称陪护业务结果已验证。

## 6. 建议实施与验证顺序（方案，不是授权）

| 批次 | 范围 | 预期收益 | 估计代码成本 |
|---|---|---|---|
| WP3-A | 按每个 Android 目标解析 PC 出口源地址，生成目标专属临时 URL | 消除多网卡/跨子网选错 PC 地址 | 小 |
| WP3-B | request ID 从 UDP 命令贯穿 Android HTTP 上传，并在 PC 持久化 receipt | 上传结果可与原始请求、目标设备可靠关联 | 中 |
| WP3-C | Android 校验明确 JSON receipt 后才报告成功/清理日志 | 避免 HTTP 200 假成功和日志误删 | 小 |
| WP4-0 | 全量 action inventory，陪护逐项映射 | 确认真实覆盖边界，防止漏项 | 小至中（以清点结果为准） |
| WP4-A | 严格校验 report/report_batch JSON 响应契约，区分 report accepted 与 feedback accepted；无明确确认则保留待重试数据 | 消除 HTTP 200 空体/HTML/坏 JSON 的假接受 | 小至中 |
| WP4-B | 现有反馈状态机的重启、离线、重复/丢响应、服务端持久化和 action 分发覆盖测试 | 证明通用闭环和各 action 接入情况 | 中，主要为测试 |
| WP4-C（仅在 inventory 暴露缺口时） | 补齐个别 action 的反馈回调或明确标注无法提供最终执行结果 | 避免把入口接受误称业务成功 | 按 action 单独估算，未定 |

顺序建议：WP3-A/B/C 与 WP4-0 可并行做只读/局部工作；WP4 runtime 修改必须在 action inventory 完成后再定文件范围。最后做跨链路验收，但 WP3 receipt 与 WP4 command feedback 仍保持不同 ID、不同确认语义和不同持久化记录。

## 7. WP4 验收门槛

- 全量 action inventory 完整，server2 入队 action 与 Android dispatch 双向对得上；陪护相关 action 全部明确列出并逐项标记覆盖/独立通道/未知。
- 每个 action 至少证明：接收、重复投递策略、执行入口结果、反馈状态和失败路径。异步 action 必须区分“已接受”与“最终完成”。
- 覆盖正常路径、断网重试、进程重启、重复反馈、反馈提交后响应丢失、HTTP 200 空响应/HTML/坏 JSON、服务端 DB 写入失败。
- server2 只有在反馈事务提交后确认；Android 只有在收到有效 JSON 且 `feedback_accepted` 足以确认对应反馈后回收本地反馈。
- report queue 的清理按服务端明确接受的记录前缀执行；不能把 HTTP 200 当作全部 report 数据已接受。
- 现有反馈状态机保持向后兼容；旧客户端/旧 action 的兼容策略必须有测试或明确限制。
- 不引入无条件轮询、常驻扫描、新后台线程或额外 wake source；继续复用现有按需 report/next_poll 调度。

## 8. 测试缺口与成本/能源约束

- 已发现 `TrackingServiceReportFailureIsolationTest.java`，需在实施前读取其具体断言并复用；它不能替代完整 command feedback 生命周期测试。
- `tests/test_u09_bounded_log_upload.py` 是 server2 gzip 日志解码边界测试，不是 WP3 request receipt 或 WP4 action/feedback lifecycle 的覆盖证据。
- 目前没有足够证据宣称 WP3 请求级回执、WP4 所有 action（含陪护）已被端到端覆盖；需完成测试树与调用链清点后再更新。
- 代码成本初估：WP3-A 小、WP3-B 中、WP3-C 小；WP4-A 小至中、WP4-B 中（测试为主）。WP4-0 是源码清点与文档工作，成本小至中；WP4-C 取决于实际 action 缺口。
- 能源：上述改动均应在现有主动命令/report 时机执行；不新增周期轮询、定时器、后台扫描、常驻线程或 wake lock。必要的重试沿用现有有界/事件触发调度，避免空转。

## 9. 授权与当前状态

- 本文及登记册更新仅为文档治理。
- WP3 runtime 实施仍需单独明确批准。
- WP4 runtime 实施仍需单独明确批准；用户本次确认的是 WP4 **覆盖范围**，不是代码实施授权。
- 不修改 Production runtime；不合并、不部署、不安装 APK、不启动现场真机测试。
- 不启动 CI/AVD，直至相应代码批次获得明确实施授权并完成成批改动。


## 10. WP4-0 第一轮 action inventory（Integration 当前源码）

### 10.1 server2 与 Android dispatch 对照结果

- `server2.py:388–402` 的 `HTTP_SUPPORTED_ACTIONS` 当前包含 **24 个 action/type**。
- `TrackingService.java:12312–12459` 的 `dispatchHttpCommand()` 有 **24 个对应 switch case**；与 server2 白名单逐项比对，当前无缺失、无多余分支。
- `server2.py:3169–3225` 的 `POST /api/control` 对白名单 action 先解析目标设备，再调用 `enqueue_command()` 持久化 HTTP fallback；除 `chat_msg` 外，随后还会尝试对应 UDP fast-path。 `chat_msg` 在后续专用分支创建共享 message ID、持久化 LAN v2 Outbox，并另建 HTTP fallback 队列。
- `server2.py:1095–1144` 的 `enqueue_command()` 按 device/action/payload 去重，命令 ID 为随机 UUID，并将队列持久化；队列满时优先淘汰普通命令而保护可靠聊天 fallback。
- Offline detector 还会自动入队 `force_report` 与 `restart_udp`（`server2.py:2148–2149`），这两项不能只靠管理面板手动下发场景验收。

### 10.2 24 个通用队列 action 清单

| 分组 | action/type | Android dispatch 入口 | 初步执行语义 |
|---|---|---|---|
| 基础控制 | `force_report` | `sendReport(true, true)` | 触发上报；异步网络结果不等于 dispatch 返回 |
| 基础控制 | `play_alarm` | `playAlarm()` | 本地播放入口 |
| 基础控制 | `custom_msg` | `showFloatingMessage(payload)` | 悬浮消息；空 payload 仍返回 accepted |
| 消息 | `chat_msg` | v2 envelope 进入 durable Inbox；旧文本写聊天历史 | 有独立 message ID / Inbox 幂等路径；是唯一专用队列 fallback 分支 |
| 配置 | `change_server` | URL 校验、保存服务器地址并触发 report | 配置写入后触发异步上报 |
| 配置 | `change_config` | URL 校验并处理远程配置 URL | 入口接受，不代表后续配置获取/应用完成 |
| 聊天管理 | `clear_history` | 清除消息历史 | 本地同步操作 |
| 聊天管理 | `clear_chat` | 清空 chat_history 并通知 UI | 本地同步操作 |
| 聊天管理 | `lock_chat` | `setChatLocked(true)` | 本地状态变更 |
| 聊天管理 | `unlock_chat` | `setChatLocked(false)` | 本地状态变更 |
| 配置 | `set_sms_num` | 保存 emergency_sms_number | 空 payload 也返回 accepted，可能不实际更新 |
| 配置 | `set_cloud_log` | 保存 enable_cloud_log | 本地开关 |
| 诊断 | `upload_log` | `uploadLog(null, false)` | 启动异步上传；返回 accepted 不代表上传成功；属于 server2 命令，不等同 WP3 PC Rescue2 临时 URL 拉日志 |
| 诊断 | `locate_once` | `requestSingleLocationAndReport()` | 触发异步定位/上报 |
| 诊断 | `scan_wifi` | 新线程执行 Wi-Fi 扫描 | 异步任务，dispatch 先返回 accepted |
| 网络 | `restart_udp` | `requestRescueListenerRestart()` | 请求 Listener 重启 |
| 告警 | `test_low_battery` | 触发 report 和低电量短信流程 | 多个副作用；入口接受不等于短信/上报成功 |
| 模式 | `elder_mode` | `setElderMode()` | 本地模式状态变更 |
| 陪护 | `companion_on` | `CompanionModule.handleUdp(FIND_ME_PLUGIN...:on)` | 复用 CompanionModule；handler 返回 void |
| 陪护 | `companion_off` | `CompanionModule.handleUdp(FIND_ME_PLUGIN...:off)` | 复用 CompanionModule；handler 返回 void |
| 陪护 | `push_photo` | `CompanionModule.handleUdp(FIND_ME_PUSH_PHOTO...)` | 复用展示模块；handler/Activity 无最终渲染回执 |
| 陪护 | `push_video` | `CompanionModule.handleUdp(FIND_ME_PUSH_VIDEO...)` | 同上 |
| 陪护 | `push_audio` | `CompanionModule.handleUdp(FIND_ME_PUSH_AUDIO...)` | 同上 |
| 陪护 | `push_web` | `CompanionModule.handleUdp(FIND_ME_PUSH_WEB...)` | 同上 |

这份清单是当前源码白名单与 Android dispatch 的完整静态对照，不等于每个 action 的业务成功已被验证。后续仍需逐个追踪管理 UI/API 的产生入口、payload 约束、业务最终完成回调和自动化测试。

### 10.3 陪护明确走通用队列，但采用双通道快路径

已确认远程陪护的六个 action `companion_on`、`companion_off`、`push_photo`、`push_video`、`push_audio`、`push_web` 同时出现在 server2 白名单和 Android dispatch 中。server2 的 `/api/control` 会先把它们入队，再尝试 UDP fast-path；Android UDP listener 将 `FIND_ME_PLUGIN` / `FIND_ME_PUSH_*` 转交 `CompanionModule.handleUdp()`。因此陪护明确属于 WP4，但不能只测试 HTTP 队列路径，还必须覆盖 UDP 先到、HTTP fallback 后到，以及 HTTP 先到/UDP 重复到达的顺序。

当前 CompanionModule 的 `handleUdp()` 返回类型是 `void`；开关状态变更、URL 校验、去重、Activity 启动失败等只写日志，没有把实际结果回传给 `dispatchHttpCommand()`。Android dispatch 对六种陪护 action 均直接返回 `true`；对四种 push action，即使 payload 为空也会返回 `true`。因此当前 `accepted` 只能表示调用入口已走过，不能证明插件启用成功或媒体/网页真正显示。媒体相同 URL 有 8 秒本地去重窗，但这不是 command_id 级的可靠最终回执。

### 10.4 双通道去重存在重要边界

- `TrackingService.buildDedupKey()` 明确规定：`custom_msg` / `chat_msg` 按 payload 内容构造 key，覆盖 HTTP/UDP 双通道；其他 action 若有 HTTP `cmdId`，使用 `type|HTTP|cmdId`，UDP 则使用 `type|UDP`。
- 因而不能假设普通 action 的 UDP fast-path 和 HTTP fallback 共用同一个去重键。对非幂等或有明显副作用的 action，两个通道都送达时可能重复执行；对幂等状态设置类 action，重复可能无害但仍需测试。陪护开关是状态设置类；媒体展示另有 URL 时间窗去重，但没有请求级关联。
- 这是 WP4-0 必须继续分析的跨通道行为，不应在未厘清前简单增加全局去重或改变旧命令行为。

### 10.5 反馈状态当前更接近“入口接受”，不是统一的最终业务结果

- Android command processing 当前写入 `received`、`executing`、`retry_wait`、`uncertain`、`accepted`。
- 在当前 `TrackingService.java` 中，`succeeded` / `failed` 只出现在状态比较/保留逻辑，没有找到将通用 command feedback 实际写成这两个状态的调用点。
- dispatch 返回 true 后统一记录 `accepted`，detail 也明确写“设备端处理入口已接受；异步任务最终结果如有回调将另行更新”。目前未发现 CompanionModule 到 TrackingService 的完成回调。
- 因此 WP4 不应承诺“所有业务都能返回最终成功/失败”，而应按 action 分类：同步且可验证的本地变更、异步任务仅入口接受、具备最终回调的任务、无法可靠判断结果的任务。再决定哪些补回调，哪些明确将 `accepted` 定义为投递/入口接受，不能伪造 `succeeded`。

### 10.6 不属于 Android 通用队列的 server2 控制面动作

`POST /api/control` 还含 `set_offline_threshold`、`clean_device`、`clean_offline`、`clear_cmd_queue`、`cancel_cmd` 等服务端管理动作。它们不在 `HTTP_SUPPORTED_ACTIONS` 白名单中，不会作为 Android `pending_commands` 下发，也不进入 Android `command_feedback`。它们属于 server2 管理控制面，不应混入 WP4 的设备命令反馈验收；如需审计，应单列服务端管理动作工作项。


## 11. WP4-0 补充：混合快路径、反馈语义与现有测试证据

### 11.1 通用下发实际上是 UDP fast-path + HTTP durable fallback

`POST /api/control` 对 24 个白名单 action（除 `chat_msg` 专用分支外）先写入每设备 `pending_commands`，然后立即尝试 UDP fast-path。也就是说，server2 不是单一 HTTP 下发，而是“UDP 尽快执行 + HTTP 持久队列兜底”；Android 的 command feedback 经 HTTP report/report_batch 回传。WP4 必须把这三个阶段放在同一张时序图中审计：

1. 管理端发出控制请求，server2 入队并尝试 UDP。
2. Android 可能先通过 UDP 收到并执行；也可能之后通过 report 响应取到 HTTP pending command。
3. Android 上报 command_feedback / executed IDs；server2 事务写入后再确认并回收队列。

`chat_msg` 是特例：共享 message ID、LAN v2 durable Outbox 和 HTTP fallback 专门协调；不能套用普通 action 逻辑。

### 11.2 跨 UDP/HTTP 的去重不是全 action 统一

`TrackingService.buildDedupKey()` 的当前规则明确区分命名空间：`custom_msg` / `chat_msg` 按内容共享 key；其他 action 的 HTTP 路径使用 `type|HTTP|cmdId`，UDP 路径使用 `type|UDP`。因此不能把“HTTP fallback 后到”默认当作已经被 UDP 执行去重。WP4 必须逐 action 判断是否可能双执行、是否幂等，以及是否有副作用；不能贸然把所有 action 改成内容去重，也不能假设现状已保证 exactly-once。

### 11.3 server2 已明确区分 accepted 与最终业务完成

`server2.py:1206–1225` 的 `process_command_feedback()` 注释明确写出：`accepted` 只表示设备端处理入口已接受，不等于异步媒体/定位任务最终完成；`succeeded/failed` 才是最终结果，原设计预留后续细粒度回调扩展。服务端接受状态集合包含 received/executing/retry_wait/accepted/uncertain/succeeded/failed；其中 accepted/uncertain/succeeded/failed 可结束重复下发。

但当前 Android `TrackingService` 实际 command feedback 写入点只写 received、executing、uncertain、accepted、retry_wait；本次全文件检索没有发现将通用命令反馈实际更新为 succeeded/failed 的调用点。现有 `TrackingServiceReportFailureIsolationTest` 测试的是 HTTP report 失败时不得启动 LAN Primary Listener，并不验证 command feedback 状态机、服务端事务确认或命令生命周期。当前测试树中也没有发现专门覆盖 24 个 action / 陪护完成回调的端到端生命周期测试。这里的“未发现”是本轮检索结果，不代表未来不存在其他测试来源。

### 11.4 陪护六 action 的当前真实确认边界

- server2 对六个陪护 action 都先入 durable HTTP fallback 队列，再尝试相应 UDP 信令；Android UDP 监听把 `FIND_ME_PLUGIN:companion` 和 `FIND_ME_PUSH_*` 交给 CompanionModule。
- HTTP fallback 的 Android dispatch 对六项均调用 `CompanionModule.handleUdp()` 后立即返回 true；该方法返回 void。媒体展示的 `launchDisplay()` 也不向 TrackingService 返回渲染/播放结果，只记录启动日志或异常。
- 因此当前反馈对陪护最多证明“处理入口已调用”，不能证明 companion 开关状态最终正确，也不能证明 photo/video/audio/web 已成功渲染/播放。空 payload 的 push action 也会被 dispatch 返回 accepted。
- WP4 的陪护验收必须分别记录“命令接收”“插件状态切换”“展示 Activity 启动”“内容实际可见/播放”哪些能可靠自动验证；无法从应用内部可靠证明的最终呈现结果，不得伪报 succeeded。

### 11.5 WP4-0 当前结论与剩余工作

- **已完成的静态盘点：** server2 白名单 24/24 与 Android dispatch 24/24 精确对应；陪护六 action 明确属于该队列；发现 UDP fast-path + HTTP fallback、去重命名空间差异和最终结果回调缺口。
- **尚未完成：** 逐项核实管理 UI/API 的全部产生入口与 payload 校验；每个 action 的 UDP handler / HTTP handler 执行副作用和幂等性矩阵；异步任务是否存在业务层回调；server2 队列清理、feedback transaction、report prefix ack 的失败注入测试覆盖；陪护渲染结果可观测性边界。
- **范围排除提醒：** `upload_log` 是 server2 通用队列中的 action，Android 默认上传到当前 server URL；WP3 的 Rescue2 临时 URL UDP 拉日志是另一条独立链路。两者可能复用 Android `uploadLog()` 实现，但请求来源、目标 URL 和回执语义不同。


## 12. WP4-0 补充：UDP/HTTP 双通道重复执行风险矩阵

`TrackingService.java:10855–10881` 的 key 规则使 `custom_msg` / `chat_msg` 共享内容去重；`force_report_temp` 共享临时 URL 去重；其他 HTTP 命令按 command ID 建 `type|HTTP|cmdId`，UDP 则按 `type|UDP`。因此普通 action 的 HTTP fallback 不会仅凭该 map 命中先前 UDP action 的 key。

| action 类别 | 当前跨通道保护 | 需要 WP4 验证的重复副作用 |
|---|---|---|
| `custom_msg` | 按 payload 共享去重 key | 内容相同的重复消息是否被正确抑制；不同内容必须允许 |
| `chat_msg` | 特殊共享 message ID + durable Inbox/Outbox ACK | 保留现有专用机制，不并入普通 action 去重 |
| `companion_on/off` | 没有统一 command ID 跨通道 key；状态设置本身近似幂等 | UDP 与 HTTP fallback 都到达时确认状态和反馈只更新一次；不应重复 Toast/副作用 |
| `push_photo/video/audio/web` | CompanionModule 同 URL 8 秒内去重，不是 command ID 回执 | fallback 延迟超过 8 秒、相同 URL 新请求、不同 URL 连推、Activity 启动失败和实际显示结果 |
| `play_alarm`、`test_low_battery` | UDP/HTTP key 分离 | 重复响铃、重复短信/告警及重复上报 |
| `upload_log`、`locate_once`、`scan_wifi` | UDP/HTTP key 分离 | 重复上传、重复定位请求、重复扫描；异步任务结束结果目前没有统一反馈 |
| `force_report`、`restart_udp` | UDP/HTTP key 分离 | 重复上报、Listener 重启请求叠加；需验证现有 lifecycle gate 能否吸收重复请求 |
| 状态/配置类（change_server/config、clear/lock/unlock、set_sms_num/cloud_log、elder_mode） | 多数操作本身可幂等，但无通用跨通道关联 | 重复状态写入、change_server 重复触发 report、change_config 重复下载/应用；payload 为空/无效时不能假报业务成功 |

这张表是静态风险分类，不表示每项重复执行已经在运行中复现。实施前需结合 UDP 分支逐项确认；尤其不能把“本地操作幂等”直接等同“业务结果可靠”或“不会产生额外耗电/网络请求”。

**设计方向（待审查，不是实施决定）：** 最低复杂度的修复应先区分可幂等状态操作与非幂等副作用操作，再决定哪些 action 需要跨通道共享关联 ID/短期接收缓存，哪些只需把 UDP 发送结果标记为 fast-path 尝试、让 HTTP fallback 作为唯一执行权威。不要为所有命令新增全局轮询、后台队列或常驻去重线程。


## 13. WP4-0 第二轮：控制台 action 产生入口、队列语义与 payload 风险

### 13.1 action 产生入口

当前 `server2.py` 中 `enqueue_command()` 的调用点只有三类：

1. 通用 `POST /api/control`：对非 `chat_msg` 白名单 action 按每台目标设备入队，然后尝试 UDP fast-path。
2. `chat_msg` 专用分支：生成共享 message ID、先建 HTTP fallback，再持久化/发送 LAN v2 Outbox。
3. 离线检测线程：设备超过离线阈值且本轮首次告警时，自动入队 `force_report` 和 `restart_udp`（`server2.py:2148–2149`）。

因此，WP4 的来源测试不能只点管理台按钮，还必须覆盖离线检测器自动生成的两项命令。当前没有发现其他 `enqueue_command()` 调用点；这是对当前 `server2.py` 文件的静态检索结论。

### 13.2 当前管理台可见 action 与 API-only action

管理台当前明确可见的设备 action 入口包括：

- 状态/控制：`force_report`、`play_alarm`、`lock_chat`、`unlock_chat`、`clear_history`、`clear_chat`。
- 配置：`set_cloud_log`、`set_sms_num`。
- 诊断：`upload_log`、`locate_once`、`scan_wifi`、`restart_udp`、`test_low_battery`。
- 留言/聊天：`custom_msg`、`chat_msg`。
- 陪护：`companion_on`、`companion_off`，媒体入口根据 URL/文件类型生成 `push_photo/video/audio/web`。

`change_server`、`change_config`、`elder_mode` 仍在白名单和 Android dispatch 中，但当前管理台 HTML/JS 未发现对应可见按钮；它们仍可由持有 CONTROL_TOKEN 的其他调用方通过 `POST /api/control` 产生，故不得从 action inventory 中删去。服务端的 `set_offline_threshold`、`clean_device`、`clean_offline`、`clear_cmd_queue`、`cancel_cmd` 是控制面管理操作，不是 Android pending action。

### 13.3 入队、去重和 TTL 的真实行为

- `enqueue_command()` 对同一设备的相同 `action + payload` 不创建新 command ID，而是保留原 ID、刷新时间戳并持久化（`server2.py:1095–1144`）。所以重复点击相同媒体 URL 会刷新同一待发记录的 TTL；但每次 API 调用仍会再次尝试 UDP fast-path。
- 普通队列上限为每设备 50 条；满时优先淘汰一条非 `chat_msg` 指令，聊天 fallback 不被普通命令淘汰。
- 普通 action TTL 为 86400 秒；陪护开关与媒体展示 action（`companion_on/off`、`push_photo/video/audio/web`）TTL 为 7200 秒（`server2.py:358–379`）。源代码注释中 `cmd_ttl_for()` 的 docstring 仍写展示类 600 秒，与实际常量 7200 秒不一致，属于文档陈旧，不是当前运行值。
- 离线设备检测每 300 秒扫描一次，但 `offline_alerted` 状态用于抑制同一离线周期重复入队；设备恢复后才清除告警状态。此为 server2 现有后台任务，不是 WP4 应新增的 Android polling。

### 13.4 控制台 payload 校验与 Android 接受语义

`POST /api/control` 对设备 action 主要验证 JSON object、CONTROL_TOKEN/来源 IP 限制和 action 白名单；payload 没有统一 schema。具体合法性检查散落在 Android handler：

- `change_server` / `change_config` 会校验 URL；无效时 Android dispatch 返回 false。
- `chat_msg` 空 payload 直接返回 true（不执行聊天写入）；v2 envelope 缺字段时返回 false。
- `custom_msg` 空 payload 不显示任何内容，但仍返回 true。
- `set_sms_num` 空 payload 不更新号码，但仍返回 true。
- `set_cloud_log` 除字符串 `"1"` 外均写为 false（关闭），没有区分非法值与明确关闭。
- `push_photo/video/audio/web` 空 payload 不调用 CompanionModule，但仍返回 true。
- `upload_log`、`locate_once`、`scan_wifi`、`force_report`、`test_low_battery` 等异步操作在启动/提交入口后立即返回 true，不等待业务结果。

这意味着通用 `accepted` 的准确语义应是“dispatch handler 接受/已启动”，不能解释成 payload 已产生预期业务效果。WP4 最小补强应优先拒绝空/明显无效 payload，或将其明确记录为 no-op/invalid，而不是虚报成功；但具体哪些 payload 允许为空必须逐 action 固化，避免破坏旧调用兼容。

### 13.5 陪护 URL 协议能力存在前后端不一致

- 管理台 `uploadCompanionMedia()` 将 `rtmp://`、`rtsp://`、`srt://`、`ws://`、`hls://` 等识别为远程 URL，并按媒体特征路由到 push action。
- 但 Android `CompanionModule.isValidUrl()` 当前只接受 `http://` 或 `https://`。因此 UI 识别为可推送的某些协议会在 Android 被拒绝，且由于 `handleUdp()` 返回 void，HTTP feedback 仍可能显示 accepted。
- 管理台会把非图片/视频/音频后缀归到 `push_web`；最终是否能展示仍依赖 `RemoteDisplayActivity` 对 URL/content type 的处理。
- 这是一个可证实的跨层协议契约不一致。是否应支持这些协议属于业务兼容决策，WP4 应先把它作为陪护 action 验收项列出；不能未经批准扩大协议支持或更改显示行为。

### 13.6 陪护插件的实际状态语义

- `companion_on/off` 在 CompanionModule 中直接调用 `PluginRegistry.setEnabled()`，然后异步 Toast；函数没有返回成功/失败值。
- `AUTO_ARM_ON_PUSH = true`：即使先前 `companion_off`，后续 push action 到达时也会自动启用插件再继续处理。因此“先显式开启陪护”的 UI 文案不是严格前置条件；off 并不阻止下一次 push 自动重新上膛。
- push URL 同一地址在 8 秒内去重；这是静态全局 last URL/time 窗口，不是 command_id 级持久化去重，也不能证明内容已展示。
- `launchDisplay()` 在 `startActivity()` 不抛异常时只写“已唤起全屏容器”；代码注释也承认 Android 10+ 后台启动被系统拦截时可能没有可捕获异常。因此当前可观测边界最多是“已请求启动 Activity”，不能从该日志证明画面实际可见或媒体播放成功。

## 14. WP4-0 第二轮：双通道去重规则的代码级校正

**校正 §10.4 / §12 的概括：** `buildDedupKey()` 说明了 HTTP/UDP key 的命名规则，但不是所有 UDP handler 都调用 `isRecentlyExecuted()`。本轮核对到：

- UDP 分支确实使用 `isRecentlyExecuted()` 的 action 包括 `change_server`、`force_report`、`force_report_temp`、`play_alarm`、`custom_msg`、`upload_log`、`locate_once`、`scan_wifi`、`test_low_battery`。
- `clear_history`、`clear_chat`、`set_sms_num`、`set_cloud_log`、`lock_chat`、`unlock_chat`、`elder_mode`、`restart_udp` 的对应 UDP handler 当前只写入/更新部分 `recentExecutions` 标记，未统一先调用同一个 dedup gate。
- 陪护 UDP 旁路直接投递 `CompanionModule.handleUdp()`；模块内部只有相同 URL 8 秒窗口，没有 command ID。
- `LanUdpCommandDeduplicator` 在 UDP ingress 处目前明确针对 `FIND_ME_ALARM` 与 `FIND_ME_TEST_LOW_BATTERY` 做额外短期包级去重；不能把它当作 24 action 的通用去重器。
- HTTP dispatch 在执行前用带 cmdId 的 HTTP key 查 `isRecentlyExecuted()`；对于已执行过的普通 UDP action，因为 key 不同，通常不能命中 UDP 侧 key。只有使用共享内容 key 的 `custom_msg/chat_msg` 等特例可跨路径相互识别。

因此，跨通道重复风险不是所有 action 一样：一部分有 UDP 本地窗口去重，一部分仅有包级去重或没有统一门禁；HTTP fallback 与 UDP 的关联程度必须逐项列入测试矩阵。不要以“Android 已有 recentExecutions”概括成通用 exactly-once。

## 15. WP4 当前最小实施候选（只读建议）

结合当前代码证据，建议把后续 runtime 方案拆成三类，不要一次性重写 24 个 action：

1. **WP4-A — 通用 HTTP 响应与队列确认契约（小至中）：** 主 report 与 `postReportDirectly()` 先验证 JSON/必需字段，再分别处理 report 接受、feedback_accepted 和 pending command；空体/HTML/坏 JSON 时保留本地待确认数据。server2 继续先事务持久化反馈再回队列 ACK。为每条已发送 feedback 按 command ID 精确确认，而不只比较一个数量门槛，属于可选的更强一致性增强，需核对响应协议兼容后估算。
2. **WP4-B — action payload/dispatch 语义和测试（中，测试为主）：** 固化 24 action schema/允许空 payload、同步/异步结果分类、UDP/HTTP 顺序矩阵；先给空 payload no-op 及 Companion URL 协议不匹配加回归测试。仅在确认旧行为和产品意图后修正 handler，不直接改业务。
3. **WP4-C — 只针对确证的非幂等双通道风险（按 action 单独小至中/待定）：** 对响铃、低电量短信、媒体推送、日志上传等，基于 command ID 的最小跨通道关联或由一条通道承担执行权威；优先复用现有 `recentExecutions` / durable command ID，不新增后台扫描、轮询或常驻线程。必须防止把 UDP 发送成功误当作设备已执行。

当前还不能给出可靠的 WP4 runtime 精确文件变更清单，因为 UI/API、payload、UDP handler 和测试矩阵尚需完整收尾。以上是方案候选，不是授权或最终设计决定。


## 16. WP4-0 最后收口：report/report_batch 确认字段与队列清理

### 16.1 服务端两个 report 入口的响应契约

| 接口 | 服务端持久化顺序 | 响应字段 | 客户端应分别确认 |
|---|---|---|---|
| `POST /api/report` | 先 `save_report()`；成功后写 command_feedback；再处理 legacy executed IDs；再构造 pending commands | `status=success`、`feedback_accepted`、`config`、`pending_commands`、`next_poll_seconds` | 当前 report 接受、feedback 接受数量、下行 commands 是否可解析/分发 |
| `POST /api/report_batch` | 按 reports 顺序逐条 `save_report()`；每条成功后处理该条 feedback 与 executed IDs；遇到首条失败即停止 | `status=success`、`accepted`、`accepted_is_prefix=true`、累计 `feedback_accepted`、`config`、`pending_commands`、`next_poll_seconds` | 仅按明确 prefix 删除前 N 条本地 report；feedback 数量必须对应该 accepted prefix；下行响应单独解析 |

server2 的批量接口已显式返回 `accepted_is_prefix=true`，客户端 `postReportBatchDirectly()` 只在 HTTP 200、JSON 可解析、且服务端声明 prefix 语义时返回正的 acceptedCount；这是较严格的离线批量删除门槛。

### 16.2 目前最明显的客户端不一致：单条 HTTP 200 被当作 report 接受

- 主动 `sendReport()` 路径在收到 HTTP 200 后立即设置 `success=true`，随后才尝试解析 JSON、调用 `ackCommandFeedbackIfConfirmed()` 和 `parseResponse()`。若 body 为空、HTML 或坏 JSON，解析失败只记日志，但 report 仍记成功；其后会清理本次随报的 `last_executed_cmd_ids`、更新最后成功上报时间，并不把该 report 作为失败重试。
- `postReportDirectly()`（离线队列单条补发）也在 HTTP 200 后立即更新成功上报时间；即使 JSON 解析失败，也只保留 command_feedback，然后仍返回 true。调用方可能因此从本地离线 report queue 删除该 report 行。
- 与之相反，`postReportBatchDirectly()` 对 HTTP 200 空体/坏 JSON 返回 acceptedCount=0，不删除 report queue 项。
- 因此当前单条在线、单条离线补发、批量离线补发对“服务端是否明确接受 report”的判断不一致。WP4-A 应最小化统一为：HTTP 状态成功 + Content-Type/JSON 合法 + 必需业务字段有效后，才确认 report 本身已接受；command_feedback 还必须另外满足 feedback_accepted 条件。HTTP 200 本身不能清理 report 或 executed ID。
- 主动 report 响应 JSON 解析失败时，当前 pending_commands 也不会被 parseResponse 处理；下一次正常 report 才可能重新取得命令。这个重取行为不能弥补 report body 已被错误标记成功造成的 telemetry loss。

### 16.3 server2 的 feedback_accepted 与队列清理语义

- server2 在 `process_command_feedback()` 中先把 feedback rows 写入 `command_feedback` 并 commit，再根据终态（accepted/uncertain/succeeded/failed）清理 pending command；若反馈事务失败，report handler 不应返回正常成功响应。
- `accepted` 和 `uncertain` 都是停止重复下发的终态；server 注释明确 accepted 只代表处理入口接受，uncertain 代表无法确认执行结果，二者均不代表异步业务最终成功。
- `received` / `executing` / `retry_wait` 被持久化但不清理 pending command。设备会在后续 report 再次收到同一 command_id；Android 通过持久化 executed IDs、feedback 状态及短期 dedup 决定是否重放/抑制。
- `last_executed_cmd_ids` 是旧版兼容路径：server 在 feedback 之后另行调用 `process_executed_commands()`，普通 action 可仅凭 executed ID 删除队列；chat_msg 额外要求 shared-ID Outbox ACK 已持久化。因此 current Android 同时发送 feedback 与 executed IDs，WP4 测试必须覆盖两套确认路径的相互作用，不能只测 feedback table。
- server 的 `feedback_accepted` 是数量，不是 command_id 列表。单条 report 中客户端以数量是否覆盖 sent feedback 数量决定回收；batch 接口累计 accepted prefix 中各 report 的 feedback 数量，再按总量门槛确认。当前结构在服务端按输入逐条处理、只累计有效反馈的前提下可工作，但不是逐 command ID 的显式回执协议。若未来改变批处理或客户端打包方式，应优先保留数量与 accepted-prefix 的严格对应；是否升级为 ID-level ACK 属于额外协议变更，不是 WP4-A 的必要前提。

### 16.4 WP4-A 最小文件候选

| 文件 | 作用 | 变更候选 |
|---|---|---|
| `app/src/main/java/com/example/devicefinder/TrackingService.java` | 主 report、postReportDirectly、postReportBatchDirectly 响应解析和本地 report/feedback/ID 清理 | 统一 JSON 合同；HTTP 200 body 无效时不清 report、不回收 executed IDs；feedback 仍按反馈确认单独回收 |
| `server2.py` | report/report_batch 的字段和事务响应 | 先以测试锁定现有字段/事务语义；除非测试暴露缺陷，不需要为最小 WP4-A 重写 server |
| 新增 Python tests | server response/transaction contract | 覆盖 report/report_batch、feedback DB commit 失败、accepted prefix、pending queue rollback、executed_ids 兼容路径 |
| 新增 Android Robolectric tests | 客户端 HTTP response contract | 200 JSON 正常、200 空体/HTML/坏 JSON、feedback_accepted 不足、batch prefix 与单条补发一致 |

**最小实现建议：** 首批优先只改 TrackingService.java + 新增 Android 测试；server2.py 先由 Python 契约测试锁定，除非测试证明 server 响应字段/事务顺序本身不满足当前协议，否则避免同时改 server。代码成本初估小至中，收益是避免 HTTP 200 假成功导致本地 report/执行回执丢失；无新增网络请求、轮询或后台线程，能源成本近零。

## 17. WP4-0 收口结论与未授权边界

- 24 个 action 的 server 白名单和 Android HTTP dispatch 24/24 对应；管理台可见入口与 API-only action 已分类；离线检测自动入队 force_report/restart_udp 已纳入来源清单。
- 陪护六 action 明确经过通用 pending queue + UDP fast-path；发现媒体协议 UI/Android 校验不一致、AUTO_ARM_ON_PUSH 自动上膛、8 秒 URL 去重不是 command ID 回执、实际渲染无回执。
- 反馈状态目前以入口 accepted 为主；accepted/uncertain 会终止 pending queue 重发，异步业务的 succeeded/failed 当前没有通用 Android 回调实现。
- 主 report 与 postReportDirectly 的 HTTP 200 假成功处理，是当前 WP4-A 最小高收益候选；batch path 已较严格，需保持其 prefix 规则。
- WP4-A 最小实现建议只动 TrackingService.java + 新增 Android 响应契约测试，server2.py 先用测试锁定既有事务/字段合同；WP4-B 再做 24 action 业务语义矩阵与模拟测试；WP4-C 只针对确证的跨通道非幂等 action。
- 本轮已完成 WP4-0 静态审计阶段的主要源码清点；若后续新增代码或发现新 action source，应重新核对。本结论不表示 24 个业务 action 的实际成功结果均已验证。
- 仍需 runtime 授权后才能实施 WP4-A/B/C。当前未修改 runtime/tests/workflows、未运行 CI/AVD、未构建 APK、未部署或现场测试。

## 18. WP3-A/B/C 第二轮源码核对：目标路由、请求关联与回执清理（2027-01-02）

### 18.1 当前代码事实

- `rescue2.py:get_local_ip()` 通过 UDP socket connect 到公网探测地址（`8.8.8.8:80` / `114.114.114.114:53`）获取一个本机出口 IP；它不是按每台 Android 目标地址选择的 LAN 出口地址。主菜单启动时只计算一次 `local_ip`，默认拉日志 URL 因而被所有目标共用。
- `pull_logs_multi(target_ips, temp_url, clear_after)` 当前将同一个 `temp_url` 放进所有 `FIND_ME_UPLOAD_LOG` UDP 命令。发送后等待 30 秒，每 0.5 秒检查 `DISCOVERED_DEVICES[*].last_log` 与源 IP；它无法证明新收到的日志对应当前这次请求，也不能可靠区分同一目标的并发/延迟上传。
- `LogReceiver._handle_upload_log()` 验证 token、解压并写入日志文件后，更新内存中的 `RECEIVED_LOGS` / `DISCOVERED_DEVICES.last_log`，最后只返回 `{"status":"ok"}`。没有 request ID、设备级请求关联、持久化 receipt 或重复请求幂等记录。日志文件本身落盘，不等于请求回执已持久化。
- `TrackingService` 的 `FIND_ME_UPLOAD_LOG` UDP parser 目前只解析 secret、URL 和 `:clear` 后缀；以完整 URL 参与现有短期 dedup。`uploadLog(tempUrl, clearAfter)` 将 URL 传给 `buildApiUrl()`，后者只保留 scheme/host/port 并重建 `/api/upload_log`，因此 base URL query 会被丢弃。
- Android 上传端目前只附加 `token` 与 `device_id`；收到 HTTP 200 后将响应体读成字符串并记录“上传成功”，未解析 JSON 或核对 receipt。`clearAfter` 为 true 时随即删除本次枚举到的日志文件。因此空体、HTML 代理页或错误 JSON 的 HTTP 200 都可能触发本地日志清理。
- `server2.py` 的独立 `/api/upload_log` 端点也返回 `status=ok`（含 filename/size），但不回显未知的 request ID。它是 WP4 通用 `upload_log` action 的服务端接收端，不应误当作 Rescue2 PC `LogReceiver` 的 request receipt。

### 18.2 WP3-A：每目标出口路由

- 建议新增小型 `_route_source_ip_for_target(target_ip)`：使用 IPv4 UDP socket 对目标 IP/设备 UDP 端口执行 `connect()`，读取 `getsockname()[0]` 作为操作系统针对该目标选出的本机源地址；UDP connect 不发送应用数据包。结果为空、回环或无效时 fail closed，不回退到公网 `get_local_ip()`。
- 只对指向本机 LogReceiver 的 URL 替换 URL host；显式外部/自定义接收 URL 保持原样，不能把外部服务器域名替换成本机 IP。用现有 `urlparse` 结构保留 scheme、port、path 和已有 query。
- 对每个目标分别构造 URL，再发送对应 UDP 命令；不再把单一公网出口 `local_ip` 作为所有目标的地址。
- 本机 HTTP 接收端当前绑定 `0.0.0.0:9090`，因此目标专属 LAN IP 可以访问同一个 listener，无需新增 listener 或端口。
- 失败边界：目标路由无法解析时跳过该目标并报告失败，不发送一个可能指向虚拟网卡/错误子网的 URL。

### 18.3 WP3-B：请求 ID 与 PC 持久化 receipt

- PC 对每个目标单独生成随机 UUID request ID；仅对本机 Rescue2 LogReceiver URL 将其加入临时 URL query。不同目标、不同拉取轮次使用不同 ID；UDP 重发同一命令则复用同一 ID。
- Android 从临时 URL query 读取 request ID，在重建 `/api/upload_log` URL 时显式透传；不能依赖当前 `buildApiUrl()`，因为它会丢弃 base query。
- PC `LogReceiver` 对 request ID 做格式/长度校验，并将日志与结构化 receipt 持久化。receipt 至少记录 `request_id`、`device_id`、`status`、文件名、字节数、内容 SHA-256 和接收时间；不得记录 token、日志正文或认证秘密。
- 同 request ID + 同 device ID + 同内容的重复上传应返回原 receipt，不重复创建日志；同 request ID 对应不同设备或不同内容应拒绝并返回冲突，不覆盖原记录。文件与 receipt 应先持久化，再发送成功响应。
- 旧命令无 request ID 仍可走兼容上传路径，但响应必须明确是 uncorrelated；不得为旧请求伪造原始 request ID。外部自定义 URL（例如 server2）不支持回显 request ID 时，不得强制套用 PC LogReceiver 的相关性校验。

### 18.4 WP3-C：Android 回执校验与 clear-after

- HTTP 200 不再单独代表上传成功。Android 必须先读取完整响应体、解析有效 JSON，并验证 `status == "ok"`。
- 当本次请求带 request ID 时，还必须验证响应 request ID 与设备 ID 精确匹配；任何缺失/不匹配/坏 JSON/空体/HTML/非 200 都保留日志，不执行 clear-after。
- 无 request ID 的旧命令与自定义接收端走兼容的 uncorrelated 路径：仍要求有效 JSON `status == "ok"`；不声称请求级关联。当前 server2 `/api/upload_log` 的 JSON 响应满足该状态字段，旧版 PC LogReceiver 的 `{"status":"ok"}` 也可继续被识别为 uncorrelated receipt。
- `clearAfter=false` 时无论回执是否成功均不清理日志；`clearAfter=true` 仅在 receipt 验证成功后清理本次上传文件。文件删除失败应记录数量，不得把部分删除描述为全部清空。

### 18.5 现有测试与最小测试计划

- 现有 `tests/test_rescue2_legacy_log_pull_diagnostics.py` 只锁定旧 `pull_logs_multi` 的单 URL / `last_log` 等待行为；新实现需将其改为兼容性断言，并增加目标路由、每目标唯一 ID、同 ID 重放和 receipt 关联测试。
- 现有 `tests/test_u09_bounded_log_upload.py` 测试的是 `server2.py` gzip 解码大小边界，不覆盖 Rescue2 LogReceiver receipt，也不覆盖 Android clear-after。
- 当前 Android 单测树没有 `uploadLog` / request receipt 专项测试。`TrackingServiceReportFailureIsolationTest` 是 report 故障隔离测试，不是日志上传测试。
- 新增 PC 自动化覆盖：多目标选路（模拟不同目标对应不同源 IP）、request ID 不同/重放、持久化 receipt、相同 ID 内容冲突、token 错误、损坏 gzip、写入失败、成功响应丢失后重放。
- 新增 Android Robolectric/本地 HTTP fixture 覆盖：正确匹配 receipt + clear、request ID 不匹配不清理、设备 ID 不匹配不清理、HTTP 200 空体/HTML/坏 JSON 不清理、HTTP 非 200 不清理、无 request ID 的有效 `status=ok` 兼容路径、`clearAfter=false` 不删除日志。
- 不修改 `server2.py` 的通用 `upload_log` 行为，除非后续专项测试证实其现有 JSON receipt 契约有缺陷。

### 18.6 更新后的成本、收益与能源评估（仍为方案）

| 子项 | 最小运行时代码范围 | 收益 | 代码成本 |
|---|---|---|---|
| WP3-A | `rescue2.py` | 多网卡/虚拟网卡场景按目标选对 PC LAN 地址，避免错误上传 URL | 小 |
| WP3-B | `rescue2.py` + `TrackingService.java` | 请求、设备、文件、回执一一关联；重放可幂等识别 | 中 |
| WP3-C | `TrackingService.java` | HTTP 200 假成功不再误删日志 | 小 |
| 自动化 | PC Python 测试 + Android Robolectric 测试 | 覆盖跨端协议与失败恢复，不依赖真机 | 中（主要测试工作） |

- 预计总运行时代码范围集中在两个既有文件：`rescue2.py` 与 `TrackingService.java`；测试为一组 Python 回归测试和一组 Android Robolectric 测试。若为了测试隔离需要抽取纯 helper，再单独评估，不预先扩大模块数。
- 不新增 Android 后台线程、轮询、定时器、wake lock 或常驻任务；Android 只在用户发起 UDP 拉日志后执行现有上传线程。PC 侧继续复用现有主动拉取的 30 秒有界等待，不增加后台扫描。路由解析只在每次主动拉取时按目标执行一次。
- 本节是只读源码审计与方案，不构成 runtime 实施授权；Production runtime 继续冻结。
 
## 19. WP3-A/B/C Integration 实施与验证结果（2027-01-02）

### 实施结果
- Integration 当前最终代码/测试 HEAD：`15098571ca43e2da08559d07d57bf6579bced8b1`。Production runtime 未修改。
- `rescue2.py`：按目标 IPv4 路由选择本机源 IP；只改写本机 LogReceiver URL；每目标 UUID request ID；SQLite 持久化 receipt；同 ID/设备/内容幂等重放；ID 冲突返回 409；损坏 gzip 返回 400。旧 Android 未透传 request ID 时，只报告源 IP/last_log 未关联上传，不冒充请求级成功。
- `TrackingService.java`：保留 URL query 中 request ID 并透传到 `/api/upload_log`；HTTP 200 后解析 JSON `status=ok`；关联请求还校验 request ID/device ID；只有有效 receipt 才允许 clear-after。失败时保留日志。
- 新增 `LogUploadReceipt.java` 与 Android Robolectric 测试；新增 PC HTTP/SQLite/路由测试并更新旧兼容测试。未修改 `server2.py`、CI workflow、签名或部署配置。

### 最终验证
| 验证 | 结果 |
|---|---|
| 最终提交 PC Python 回归（Build workflow `53257046082`） | **809 passed, 4 skipped** |
| E4 Gate 1+2 双 AVD UDP（`53255564929`） | **success** |
| E4 Three-Guest 认证发现（`53255564954`） | **success** |
| E4 Three-Role Observer（`53255564988`） | **success** |
| 最终提交 Build workflow（`53257046082`） | **24/24 jobs success**，含 Python、Android E4 Debug process/SQLite、双 AVD UDP smoke、Windows BC-08A |
| Android `testDebugUnitTest` / APK Build（2f 提交） | 791 项中仅 1 项失败：未修改的 `FileLoggerTest.pendingQueueAlsoEnforcesEstimatedRetainedMemoryLimit`（`FileLoggerTest.java:246`）；其余 790 项无失败。单 job 重跑未进入测试，Maven Central 返回 HTTP 429。Debug app 与 instrumentation APK 已在 E4 工作流成功构建。 |

Android 单测唯一失败不在本次 WP3 修改文件或逻辑内；本批不扩展范围修改 FileLogger。不能把该次 Android 全量 unit-test job 宣称为完全绿色。

### 成本、收益与能源
- 运行时代码集中于 `rescue2.py`、`TrackingService.java` 和新增 `LogUploadReceipt.java`；测试为一组 PC Python 测试、一组 Android Robolectric 测试及旧兼容测试更新。实现成本**中等**。
- 收益：按目标选路、请求级关联、幂等回执、HTTP 200 假成功不再误删日志；旧无 ID 命令与外部接收 URL 保持兼容。
- 不新增 Android 轮询、常驻线程、定时器、wake lock 或后台任务；沿用用户主动拉取与既有上传线程，PC 侧复用原 30 秒有界等待。

### 当前处置
- **WP3-A/B/C runtime 已实施；PC 809 项回归及 E4/UDP 验收通过。**
- Android 全量单测保留一项 FileLogger 独立失败；重跑受 Maven 429 阻断，单独记录，不在 WP3 中修复。
- Production runtime 继续冻结；WP4 仍需独立授权。

## 20. WP4-A Integration 实施与 FileLogger 单测只读调查（2027-01-02）

### 20.1 WP4-A 报告业务回执门槛

- server2 当前 /api/report 与 /api/report_batch 的成功响应均为 JSON status: "success"；HTTP 200 仅表示 HTTP 层响应，不是业务接受回执。
- 单条主动上报与离线逐条补发：必须解析 JSON object 且 status == "success"，否则不标记 report 成功、不回收 executed IDs、不更新最后成功时间；主动上报将本条加入现有离线队列。
- 批量补发：除 status == "success" 外，还必须有布尔值 accepted_is_prefix == true 和整数 accepted，且范围在 0..batchSize；否则不能回收任何批次记录。
- HTTP 200 但批量业务回执无效时，本轮不立即逐条 fallback 重发，避免“服务端已处理但响应体无效”情况下同一批记录在同一轮重复写入；整批保留到下一次既有调度重试。
- feedback_accepted 单独按非负 JSON 整数校验；不满足数量门槛时保留本地 command_feedback。report accepted 与 feedback accepted 仍是两个独立确认。
- FIND_ME_REPORT_TEMP 的 override URL 继续保留既有临时探测行为，不强制套用正式 server2 下行 JSON 契约；该路径不回收正式 command feedback/executed IDs。

### 20.2 FileLoggerTest 单项失败只读调查

- 失败日志确认唯一失败为 FileLoggerTest.pendingQueueAlsoEnforcesEstimatedRetainedMemoryLimit，失败位置 FileLoggerTest.java:246，对应断言是 assertEquals(0, FileLogger.pendingLogCountForTests())，不是 1 MiB 上限或丢弃计数断言。
- 源码的队列淘汰算法在入队时同步执行；每条测试记录估算约 6 KiB，500 条输入必然触发 1 MiB 上限并淘汰旧记录。测试失败发生在手动 drain 之后对全局静态队列要求绝对为空。
- FileLogger.log() 允许其他服务/异步线程在测试执行期间继续向同一个静态队列写入；drainPendingLogs() 只在持锁时取批，文件写入期间锁外执行，新的生产者可继续入队。因此 drain 返回前后并不保证全局生产者已静默，最后的全局队列空断言存在并发敏感性。
- 结论：当前证据更支持测试隔离/并发断言脆弱，而非队列容量算法错误；尚未通过重跑证实稳定复现，且原重跑在测试启动前受 Maven Central HTTP 429 阻断。不修改 FileLogger runtime，不把该项算作 WP4-A 修复。
- 建议后续若要修测试，应让断言只验证本测试入队的记录/overflow marker 已持久化，或为测试提供可控 producer quiescence/隔离队列；不要扩大 FileLogger runtime 的功能范围。

### 20.3 成本、收益与能源边界

- WP4-A 代码修改仅集中于 TrackingService.java 与纯回执校验 helper；增加单元测试覆盖空响应、HTML、坏 JSON、错误状态、缺失/错误 batch prefix、反馈确认值类型。
- 收益：HTTP 200 空体/HTML/错误 JSON 不再清理 report queue 或回收 executed IDs；批量接口仅按服务端明确接受前缀删除；反馈回执类型严格。
- 代码成本：小至中；主要是响应契约 helper、两处单条成功门槛和一处批量前缀门槛，测试成本中等。
- 能源：不新增轮询、定时器、线程、wake lock、socket 或后台任务；重试复用现有 report/离线补发调度。Production runtime、workflow/CI 配置均不修改。
- 状态：WP4-A 实施与验证完成；Build、双 AVD、Three-Guest（第 2 次尝试）及 Observer Lifecycle 均通过。FileLogger 只读调查完成，未修改 runtime/tests。

## 21. WP4-A 最终 CI/AVD 验收闭合（2027-01-02）

- Integration 代码提交：e6b2b6a72615eb3d5a2faac4e4e45e1bc5da304f。
- Build workflow #53260935965：24/24 jobs success。Android Gradle 的 testDebugUnitTest、assembleDebug、assembleRelease 均成功；单元测试报告汇总 795 tests、0 failures、0 errors、0 skipped。新增 ReportResponseContractTest 4/4 通过；FileLoggerTest 13/13 通过，包括此前失败的 pendingQueueAlsoEnforcesEstimatedRetainedMemoryLimit。
- E4 Dual-AVD Gate 1+2 #53260935830：success；Debug app/instrumentation APK build、双独立 AVD 生产 UDP Chat/File Transfer 验证通过。
- E4 Three-Role Observer Lifecycle #53260935863：success。
- E4 Three-Guest Authenticated Discovery #53260935900：第 1 次 attempt 失败于 sender ACK Listener instance publish；日志显示生产 Listener READY 后，测试夹具触发 retire，Service 自愈随即重新启动 Listener，夹具安装 ACK Listener 时发生竞争。未改动 Listener/Production 代码。仅重跑失败 job，第 2 次 attempt success；最终 artifact 中五项协议断言全部 passed：初始 peer 状态为空、两个接收端 Inbox 提交、Sender ACK ingress 连续性、两个独立 authenticated route、双 Peer 长消息 fragment ACK。该失败按一次性测试竞态记录，不计为本次 WP4-A 功能缺陷。
- FileLogger 失败测试在本次完整单测中通过；结合之前单次失败与重跑前 Maven 429，现阶段最合理处置为保留只读调查结论，不修改 FileLogger runtime 或测试。若以后重复失败，再单独定位测试隔离/producer quiescence。
- **最终状态：WP4-A 已实施并通过 Build + Android 单测 + E4 验收；FileLogger 调查完成、暂不改动。Production runtime 与 CI workflow 均未修改。**


## 22. WP4-B 第一轮只读生命周期与 action 风险审查（2027-01-02）

### 22.1 审查边界与证据基线

- 审查基线：Integration HEAD `64ca6ad965dede8e3af07b6d1d62957f774cae58`；WP4-A 最终 runtime commit 为 `e6b2b6a72615eb3d5a2faac4e4e45e1bc5da304f`。
- 本轮只读核对 `TrackingService.java`、`server2.py`、`CompanionModule.java`、Android 单测目录、instrumentation 测试目录及现有 WP4 action inventory。
- 未修改 runtime、tests、workflow 或 Production；未运行 CI/AVD、未部署、未进行真机操作。
- 当前 Android unit test 中有 `ReportResponseContractTest` 和 `TrackingServiceReportFailureIsolationTest`，但没有专门的 command-feedback 生命周期测试类；instrumentation 目录也没有覆盖通用 HTTP action/feedback 的 E2E 测试。现有 E4 测试证明 LAN/UDP 拓扑与传输，不等同于 WP4 command lifecycle 证据。

### 22.2 已核实的反馈状态机

| 阶段 | Android 当前行为 | server2 当前行为 | 审查结论 |
|---|---|---|---|
| 接收 | 记录 `received` / 进入解析分发 | 持久化非终态反馈 | 可重试，不结束队列 |
| 执行中 | 记录 `executing` | 持久化非终态反馈 | 进程中断后需处理不确定结果 |
| 入口接受 | dispatch 返回 true 后记录 `accepted`，并保存 executed ID | 持久化后将普通命令从 pending queue 移除 | 只证明入口接受，不证明异步业务完成 |
| 暂不接受 | 记录 `retry_wait` | 保留 pending command | 后续 report 可再次投递 |
| 执行中断 | 非 chat 命令的旧状态为 executing 时改记 `uncertain`，并避免自动重放 | `uncertain` 是终态，会结束普通命令重复下发 | 防止重复副作用，但可能无法自动恢复“实际未执行”的命令 |
| 最终结果 | 当前未发现通用调用点写入 `succeeded/failed` | 服务端接受并保留终态优先级 | 服务端协议预留了最终态，客户端目前没有通用完成回调 |

Android 的 `recordCommandFeedback()` 会避免迟到的早期状态覆盖 accepted/uncertain 或最终状态；server2 的 UPSERT 也保护已持久化的终态。服务端先 commit feedback，再清理 pending queue；数据库写入失败时不应把反馈当作已接受。此处仍需故障注入测试验证，不把静态代码顺序当作运行时故障证明。

### 22.3 关键一致性边界：feedback 与 executed IDs 双确认路径

- Android 当前同时发送 `command_feedback` 与 `last_executed_cmd_ids`。
- server2 的 report 处理顺序是：先保存 report，再调用 `process_command_feedback()`，之后另行调用 `process_executed_commands()`。
- 普通 action 的 legacy executed ID 路径可以独立删除 pending command；chat_msg 例外，必须等待共享 ID 的 LAN Outbox ACK 持久化。
- 因此，WP4-B 必须测试 feedback 与 executed IDs 同时到达、只到达其一、feedback 项无效/缺失、服务端 feedback 写入失败、队列持久化失败，以及响应在服务端提交后丢失。不能只验证 feedback 表，也不能把 executed ID 当成与业务最终结果等价。
- 当前 Android 的本地反馈回收使用服务端 `feedback_accepted` 数量门槛，并以 command_id/status/updated_at 匹配当前记录；report accepted、feedback accepted 和 pending command 分发仍是三个独立语义。

### 22.4 Action 风险分层（基于当前 24 项 inventory）

| 风险组 | Action | WP4-B 必须证明的行为 |
|---|---|---|
| 可重复的本地状态设置 | `lock_chat`、`unlock_chat`、`clear_chat`、`clear_history`、`elder_mode`、`set_cloud_log`、`set_sms_num`、`companion_on/off` | HTTP/UDP 双到达时状态一致；空值/非法值不应虚报有效变更；重复设置不产生额外副作用 |
| 有外部副作用/不可简单重放 | `play_alarm`、`test_low_battery`、`upload_log`、`locate_once`、`scan_wifi`、`force_report`、`restart_udp`、`change_server`、`change_config` | UDP 先到/HTTP fallback 后到、反向顺序、超出短期去重窗重放时，验证重复短信/告警/上传/定位/扫描/配置拉取/Listener 重启风险 |
| 用户可见内容/陪护 | `custom_msg`、`chat_msg`、`push_photo`、`push_video`、`push_audio`、`push_web` | custom_msg 内容去重与不同内容放行；chat_msg 保持 shared message ID/Inbox/Outbox ACK；陪护需分别区分入口接受、Activity 启动请求、实际展示/播放 |
| 自动生成 | `force_report`、`restart_udp` | 除管理端显式下发外，覆盖离线检测器自动入队、设备恢复后的状态复位和同一离线周期不重复告警 |

当前 HTTP/UDP key 并非全 action 共用；普通 action 的 HTTP key 含 command ID，UDP key 使用独立命名空间。部分 UDP handler 经过 recent-execution gate，部分仅更新标记或走独立处理；陪护直接进入 CompanionModule。不能从局部 dedup 推断 exactly-once。

### 22.5 陪护专项的已证实限制

- 六个陪护 action 均进入 server2 pending queue，并可走 UDP fast-path；HTTP dispatch 调用 `CompanionModule.handleUdp()` 后立即返回 true，而该方法返回 void。
- `push_photo/video/audio/web` 的空 payload 在 HTTP dispatch 中仍会返回 true，但不会调用模块。
- CompanionModule 当前只接受 http/https URL；管理端媒体入口还识别 rtmp/rtsp/srt/ws/hls 等协议，形成前后端能力不一致。该问题是静态契约差异，不代表本轮已复现真实播放失败。
- `AUTO_ARM_ON_PUSH=true` 表示 push 到达时可自动启用此前关闭的陪护插件；同 URL 8 秒窗口只是局部抑制，不是 command_id 级幂等回执。
- `startActivity()` 未抛异常只表示发出启动请求；系统可能在后台限制场景中不实际展示。因此不能将当前 accepted 提升为“媒体已展示/播放成功”。

### 22.6 WP4-B 当前缺口与推荐测试顺序

1. **P0 反馈/队列一致性**：服务端 feedback commit 失败、pending queue 持久化失败、executed IDs 与 feedback 双路径、服务端提交后 HTTP 响应丢失、重复 feedback、进程重启后 executing/uncertain/retry_wait 恢复。
2. **P1 双通道重放矩阵**：24 action 按幂等/非幂等分类，覆盖 UDP→HTTP、HTTP→UDP、延迟 fallback、重复控制请求刷新 TTL；优先覆盖 play_alarm、test_low_battery、upload_log、locate_once、scan_wifi、force_report、restart_udp 与陪护 push。
3. **P1 payload 合同**：空 payload、非法 URL、错误布尔值、未知 action、缺字段 envelope；尤其锁定 custom_msg、set_sms_num、set_cloud_log、push_* 的现状与兼容规则。
4. **P2 陪护可观测性**：插件状态切换、Activity 启动请求与实际显示分别验证；对当前无法从应用内可靠证明的呈现结果标记 UNKNOWN，不增加虚假的 succeeded 回执。
5. **P2 最终态边界**：只有业务层存在可靠完成/失败事件时才考虑 succeeded/failed；否则保持 accepted 的“入口接受”语义，不为每个 action 添加新线程或轮询。

### 22.7 结论、成本与能源

- **WP4-B 只读审查第一轮完成，尚未完成动态测试闭环。** 已定位最重要的验证缺口是反馈与 executed IDs 双路径、服务端提交后丢响应、进程中断状态恢复、普通 action 跨 UDP/HTTP 重放，以及陪护实际展示不可观测。
- 当前没有证据要求立即重写 24 个 action，也没有证据支持全局 exactly-once 改造。建议先补自动化/模拟测试，再按确证失败逐 action 决策。
- 预期主要成本为测试与故障注入，中等；若仅新增纯 helper/测试，运行时代码成本可为零。任何 command ID 跨通道统一、payload 拒绝或陪护协议扩展均需另行评估兼容性，不纳入本轮。
- 能源：本轮零代码/零运行时成本；后续测试优先在 Python/Robolectric/本地 HTTP fixture/现有 E4 harness 内完成，不新增 Android polling、timer、常驻线程、wake lock 或 socket。
- **授权边界：本轮不构成 WP4-B runtime 实施授权。Production runtime 继续冻结。**


## 23. WP4-B P0 故障注入测试计划（2027-01-02）

- 独立测试计划：`docs/repair-reviews/WP4-B-P0-FAULT-INJECTION-TEST-PLAN-20270102.md`。
- 覆盖 feedback/executed_ids 双路径组合、feedback DB 与 pending queue 持久化失败、服务端提交后 HTTP 响应丢失、Android 八个进程中断窗口。
- 已确认当前测试树没有 server2 command feedback 专项测试；Android 现有 ReportResponseContractTest 不能替代 command lifecycle 测试。
- server2 导入阶段会初始化全局 peer identity/SQLite 路径；Python 测试必须先实现隔离，避免污染源码目录。
- 初估新增 Python 250–400 行、Robolectric 180–300 行；runtime 代码成本目标为 0。仅测试实施，不新增产品后台机制或能耗。
- **状态：测试设计完成；测试代码尚未实施；runtime 未修改；Production 继续冻结。**


## 24. WP4-B P0 自动化测试首批实施与 CI（2027-01-02）

- Python 测试：`tests/test_server2_command_feedback_lifecycle.py` 新增 9 项，包含临时目录隔离导入、feedback/executed_ids 组合、队列持久化故障，以及真实 `handle_client()` 路径的 HTTP 响应丢失后同一 `_queue_id` 重试。
- Build #5080（commit `cfb44f64`）：Python 817 passed、4 skipped；新增的首批 8 项全部通过。Build、双 AVD E4 Debug/UDP、Windows/Linux 恢复和三节点模拟均 success；APK job 按路径规则 skipped。
- Build #5081（commit `ba93f145`）：Python 818 passed、4 skipped；新增 P0-C 响应丢失测试通过。所有 23 个 workflow jobs 均 success，APK job 按路径规则 skipped。双 AVD 直接双向 UDP、Android E4 Debug process/SQLite isolation、Windows/Linux 恢复任务均 success。
- Android P0-D 首批新增 `TrackingServiceCommandFeedbackRecoveryTest.java` 四项测试，待下一轮 Build/Android E4 验证；当前尚未宣称其通过。
- 当前所有新增均为测试与文档；runtime 代码成本 0，workflow 未改，Production runtime 冻结；没有新增产品轮询、timer、常驻线程、wake lock 或 socket。
- **状态：Python P0-A/B/C 已验收；Android P0-D 首批测试已编写、待 CI。**


## 25. WP4-B P0 Android 首批恢复测试通过 CI（2027-01-02）

- 测试提交：`d64914b8e3b57019495c82541ce3926faf1b484b`；Build #5082 / run `53270533259` 全部 jobs success。
- Android `testDebugUnitTest` 成功，包含 `TrackingServiceCommandFeedbackRecoveryTest` 首批四项；Debug APK 与 `-PincludeDiagnostics=false` slim Release APK 均构建成功，测试报告与 APK artifacts 上传完成。CI job 日志未输出全量 Android 单测总数，本记录不推测总数。
- Python 818 passed、4 skipped；Android E4 Debug process/SQLite isolation、双 AVD direct UDP topology smoke，以及 Windows/Linux 既有验证 jobs 均 success。
- 四项覆盖 executing 重启转 uncertain、accepted 重启后不重复 dispatch 并补齐 executed ID、retry_wait 可重试、旧 receipt 不得清除较新 feedback。它们验证当前恢复状态机行为，不证明副作用 exactly-once，也不代表 P0-D 八个窗口全部闭合。
- **边界：** 本次仅测试与文档；未改 `TrackingService.java` / 其他 runtime、workflow、Production；无新增 polling/timer/常驻线程/wake lock/socket。WP4-B P0-D 首批测试已通过，剩余窗口与 P1 双通道/陪护语义验证仍未闭合。


## 26. WP4-B Android D7 通过；Build #5083 双 AVD 拓扑预检阻塞（2027-01-02）

- 测试提交 `52d2d9aabd4b1898e1a4cc9ef129fbae4b507fe3` / Build #5083 / run `53273550717`。
- Android 新增 D7：反馈跨服务重启持久化；未获 `feedback_accepted` 时保留；明确确认后仅回收发送快照。完整 `testDebugUnitTest` 报告 117 suites、800 tests、0 skipped、0 failures、0 errors；`TrackingServiceCommandFeedbackRecoveryTest` 5/5。Debug 与 slim Release APK success。
- Python 818 passed、4 skipped；Android E4 process/SQLite isolation、其余 Windows/Linux jobs success。
- 全 workflow 24 jobs 中 23 success、1 failure。唯一失败为双 AVD direct UDP topology smoke：两个独立 API30 emulator 的 `wlan0` 都为 `10.0.2.16`，脚本在拓扑预检阶段退出，尚未执行应用层 UDP echo。Netsim 已注册两个 WIFI 设备并观察到无线帧交换；现有日志更指向地址分配/拓扑问题，不能认定应用 UDP 回归，也不能宣称此项通过。诊断 artifact `e4-dual-avd-network-diagnostics` 已留存。
- 不修改 workflow/CI 配置来规避失败；待独立诊断 AVD 网络地址/路由初始化后重跑。此失败不影响 Android 单元测试与 APK 构建结果。
- 成本/边界：仅增加一项 Robolectric 测试及文档；runtime 0 行、workflow 0 行、Production 0 行；无新增 polling/timer/thread/wake lock/socket。Production runtime 继续冻结。
- 状态：P0-D 当前已覆盖 D2/D4/D6/D7/D8；D1/D3/D5 仍需有针对性的测试设计。WP4-B 整体尚未闭合。


## 27. WP4-B Android D1/D3/D5 覆盖复核与新增测试（2027-01-02）

- Integration 测试提交：`603f1ce740b85bbfd0a6f292377bd7201d0e65c2`；新增 D1、D5 两项 Robolectric 测试，均为 test-only，尚待 CI。
- D1：持久化 `received` 后重建 Service，再次处理相同 pending command；以无副作用的 unsupported action 作为探针，确认进入 dispatch attempt 并回到 `retry_wait`，而不是被误判为 executed。
- D3：代码顺序为先持久化 `executing`、再 dispatch、后写 `accepted`。副作用发生后但 accepted 前崩溃，重启时与 D2 具有相同可观察持久状态；已有 executing→uncertain/no-replay 测试覆盖恢复保护。当前夹具不触发真实副作用，因此不宣称已证明副作用实际发生；不为测试启动 alarm/companion 等真实动作。
- D5：新增 accepted feedback 与 executed ID 同时已持久化时的重启/重收测试；补足旧 D4（accepted 存在但 executed ID 尚缺失，重启后补齐）的另一组合。
- 当前 D1/D2/D4/D5/D6/D7/D8 有直接自动化用例；D3 的状态保护由 D2 共同覆盖，但副作用已发生这一事实不可由无副作用测试证明。新增两项待 CI。
- 成本/边界：只增加 Android 测试约 50 行与文档；runtime 0 行、workflow 0 行、Production 0 行；无新增 polling/timer/常驻线程/wake lock/socket。双 AVD 拓扑失败继续独立跟踪，不在本批修改 workflow。


## 28. WP4-B Android D1/D5 通过；Build #5084 重跑全绿（2027-01-02）

- 测试提交：`603f1ce740b85bbfd0a6f292377bd7201d0e65c2`；Build #5084 / run `53274677606`，Integration 分支。
- 首次 Android build 的 `:app:testDebugUnitTest` 执行 802 项，只有既有 `FileLoggerTest.pendingQueueAlsoEnforcesEstimatedRetainedMemoryLimit` 在 `FileLoggerTest.java:246` 失败；WP4-B 新增/既有 `TrackingServiceCommandFeedbackRecoveryTest` 项未失败。未修改代码或 workflow，选择仅重跑失败的 Android build job。
- 重跑 job `164985353699` success：`:app:testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。Android 单测报告 artifact `android-unit-test-reports`（artifact `18456203258`）已上传；Debug/slim Release APK artifact `app-diagnostic-and-slim-apks`（artifact `18457290068`）已上传。
- 日志确认 Recovery Worker 测试集通过；D1/D5 两项在该测试类中均通过。首次失败的 FileLogger 用例在重跑中未再阻断构建；由于不是代码修复后验证，不将其归因为已修复的产品缺陷，也不直接认定其根因已查明。
- Build #5084 最终所有 workflow jobs 均 success；Python、Windows/Linux 相关验证均 success；Android E4 Debug process/SQLite isolation success；双 AVD direct UDP topology smoke 本轮 success，前次相同 wlan0 地址导致的拓扑预检失败未复现。
- **边界与成本：**本批仍为测试与文档；runtime 0 行、workflow 0 行、Production 0 行；没有新增 polling/timer/常驻线程/wake lock/socket。没有修改 CI 配置来规避失败。
- **状态：**D1/D5 测试通过 CI；本次 Build #5084 验证批次全绿。WP4-B 整体仍未闭合：D3 的实际副作用发生事实、24 类 action 跨通道语义/重放矩阵、P1 双通道与陪护语义仍需独立处理；不能据此宣称 exactly-once。


## 29. WP4-B P1 UDP/HTTP 跨通道重放测试矩阵（2027-01-02）

- 新增专项测试设计：`docs/repair-reviews/WP4-B-P1-CROSS-CHANNEL-REPLAY-TEST-MATRIX-20270102.md`，commit `2ed781d4c2a6a32f738c2ff3ac84bbc38b216424`。
- P1-A 优先覆盖 `play_alarm`、`test_low_battery`、`upload_log`、`locate_once`、`scan_wifi` 的 UDP→HTTP / HTTP→UDP 重放，分别计数副作用入口或异步任务提交，不触发真实短信、GPS 等副作用。
- P1-B 覆盖陪护开关与 push_photo/video/audio/web：8 秒 URL 窗口内/外、同 URL 新 command ID、空/非法 payload、Activity 启动失败；自动化不得启动真实媒体，也不得把入口 accepted 描述为实际显示/播放成功。
- P1-C 检查 force_report / restart_udp 既有 lifecycle gate；P1-D 检查状态设置类与 payload 兼容行为。测试应区分 server2 入队去重、Android 执行去重、同命令重试和新命令。
- 实施次序：先只读确认现有测试 seam，再将 P1-A 做成一个 test-only 批次；完成完整 CI 后再推进 P1-B。P1-C/D 后续按证据与成本安排。
- 边界：此为测试矩阵，不是运行时修改授权。runtime 0 行、workflow/CI 0 行、Production 0 行；不增加 polling/timer/thread/wake lock/socket；secrets 继续禁用。当前没有声称 P1 测试已实现或 WP4-B 已闭合。


## 30. WP4-B P1-A test seam implemented on isolated test branch (2027-01-02)

- Branch: `test/wp4b-cross-channel-replay-20270102`, based exactly on Integration SHA `97f51e3de62b359820e9bfa1ecab7ab3182071b7`.
- Added a narrow per-Service `CrossChannelCommandExecutor` seam for `play_alarm`, `test_low_battery`, `upload_log`, `locate_once`, and `scan_wifi`; UDP and HTTP paths now enter the same executor while preserving their existing independent dedup keys and transport-specific behavior.
- Added `TrackingServiceCrossChannelReplayTest` for UDP→HTTP and HTTP→UDP. HTTP traverses `parseResponse()`; UDP traverses the extracted dispatcher invoked by the UDP receive branch. A fake executor counts invocations; no real alert/SMS/upload/location/scan side effects are started.
- This does not unify keys or fix the duplicate-execution risk. It makes that current behavior directly testable.
- Validation is pending: the existing build workflow's push allowlist excludes the new test branch, no workflow file was changed, and this session could not invoke workflow_dispatch or clone the repo locally. Do not claim tests/build passed.
- P1-A test seam implementation is isolated on the test branch; Integration and Production remain unchanged. P1-A is not closed until the new tests and full required validation pass.


## 31. WP4-B P1-A cross-channel replay characterization passes Build #5085 (2027-01-02)

- Isolated branch: `test/wp4b-cross-channel-replay-20270102`; CI allowlist commit `552e856eedbd696826f3e4bc3356057a0dec0d67` added only this branch to the existing build workflow push allowlist, with explicit approval. No other workflow logic changed.
- Build #5085 / run `53278607355`: all 24 jobs success, including Android dual-AVD UDP topology smoke, Android E4 process/SQLite isolation, Python, Windows/Linux process/recovery suites, and Android build.
- Android XML artifact `18457797786` independently parsed: 804 tests, 0 failures, 0 errors, 0 skipped. `TrackingServiceCrossChannelReplayTest`: 2/2 passed, covering UDP→HTTP and HTTP→UDP across the five P1-A actions. Debug and slim Release APK builds passed; APK artifact `18457797788` uploaded.
- The two tests characterize current duplicate invocation due to separate UDP/HTTP dedup namespaces. They do not fix duplication, exercise UDP socket authentication/receive, prove actual side-effect completion, or establish exactly-once.
- Boundary/cost: isolated test branch only; Integration and Production unchanged. One push allowlist line was added to this test branch's existing workflow; no workflow logic changes, no new dependency, no polling/timer/worker/wake lock/socket. P1-A test characterization passes; remediation and P1-B/C/D remain open.


## 32. WP4-B P1-B companion/media read-only audit (2027-01-02)

- UDP and HTTP both converge on CompanionModule.handleUdp(); unlike P1-A, media pushes share a process-local 8-second same-URL suppression window. Different URL is admitted; same URL after the window is admitted; HTTP command ID is not part of this key.
- companion_on/off has no matching duplicate gate. Off commits plugin disabled and broadcasts cleanup; a later push while disabled auto-enables the plugin because AUTO_ARM_ON_PUSH=true.
- HTTP dispatch returns true after calling a void handler; empty payload skips the handler but still returns true, and invalid URL is rejected inside CompanionModule without propagating rejection to HTTP feedback. Accepted feedback therefore does not mean render success.
- Admin UI accepts several streaming schemes as remote URLs, but Android CompanionModule accepts only HTTP/HTTPS. This is a static compatibility mismatch; no protocol broadening is authorized or proposed.
- Activity launch attempt is distinct from Activity visibility and from media render completion. Future tests must use fakes/pure routing seams and avoid real Activity, WebView, VideoView, MediaPlayer, network or stream side effects.
- No Companion-specific test class or injected clock/display seam exists. P1-B requires a small isolated test seam; current work is read-only design only. No runtime/test changes made for P1-B.


## 33. WP4-B P1-B companion test seam and coverage (test branch, 2027-01-02)

- Test branch `test/wp4b-cross-channel-replay-20270102` now contains a narrow `CompanionModule.DisplayTestHooks` seam for fake time and launch-request capture. The production default preserves the existing system clock and Activity-launch method; no behavior policy was changed.
- New `CompanionModuleReplayTest` covers both cross-channel orders inside the 8-second URL window, the exact 8-second boundary, different URLs, distinct HTTP command IDs, companion on/off, off→push auto-arm, empty/unsupported payload acceptance, and photo/video/audio/web type mapping.
- HTTP tests pass through `TrackingService.parseResponse()`; UDP tests call `CompanionModule.handleUdp()` directly, not the UDP socket/authentication layer.
- The fake launcher records only launch attempts. No Activity, WebView, player, network or stream is started; tests make no claim about visibility or render completion.
- The existing 8-second URL-only dedup and `AUTO_ARM_ON_PUSH=true` behavior are intentionally preserved. RTSP and other unsupported schemes remain rejected by Android. No Production, Integration, or workflow changes were made in this implementation batch.
- P1-B CI validation is pending; this is characterization coverage, not a cross-channel behavior fix or render-completion guarantee.


### 33.1 P1-B full CI result (Build #5087, 2027-01-02)

- Tested commit `b4303f2e8492b40c6406e3065524100e71489be8`; workflow run `53282621203`; **24/24 jobs success**.
- Android report artifact `18460156482`: 119 suites, 811 tests, 0 failures, 0 errors, 0 skipped. `CompanionModuleReplayTest` 7/7 passed. Debug and slim Release APKs built successfully (artifact `18459109050`).
- E4 dual-AVD direct UDP topology smoke, E4 Debug process/SQLite isolation, Python and Windows/Linux validation jobs succeeded.
- Earlier seam-only Build #5086 exposed one unrelated pre-existing long-fragment UDP integration-test failure at line 213; the final test-bearing Build #5087 full Android suite passed with zero failures. No change was made to that unrelated test.
- P1-B test seam and characterization coverage are CI-validated. No claim is made for actual UDP socket ingress/authentication, Activity visibility, render completion, or exactly-once. Behavior remediation remains open.


## 34. WP4-B P1-C force_report / restart_udp read-only audit (2027-01-02)

- Server `enqueue_command()` coalesces same device/action/payload while a row is pending, retaining its command ID; management `/api/control` queues the command before sending its UDP fast-path signal. Offline detector separately queues force_report + restart_udp once per offline-alert transition.
- `force_report`: UDP uses `force_report|UDP` plus the 60-second recent-execution gate; HTTP uses `force_report|HTTP|<cmdId>`. The namespaces do not intersect. HTTP dispatch calls `sendReport(true,true)`; therefore both channel entries can trigger the report path for one logical management request. Same-ID HTTP retries are separately guarded by command feedback/executed IDs; new command IDs are distinct requests.
- `restart_udp`: UDP only writes `recentExecutions["restart_udp"]` then breaks out of the receive loop. A full-source reference check found no read of this marker. The loop's finally path retires the concrete listener and normally schedules retry/backoff unless generation/stop state changed.
- HTTP `restart_udp` calls `requestRescueListenerRestart()`, which uses `lanPathReconcileLock`, retires the primary listener, increments `lanSocketGeneration`, reconciles secondary listeners, and closes the old socket or triggers startup. The old listener detects generation change and hands off immediately. This is a distinct lifecycle route, not shared cross-channel dedup.
- A single management operation can therefore request a UDP loop exit/retry and later an HTTP explicit generation restart; timing determines whether both occur. Source evidence establishes independent routes and ineffective UDP marker, not a guaranteed double restart on every request.
- Safe test design: fake report-entry counter and fake listener lifecycle decision; cover channel order, duplicate UDP, same/new HTTP IDs, and UDP-fast-path + queued fallback. No real HTTP report, socket bind/close, listener worker, media/network side effect, or exactly-once claim.
- HTTP accepted/feedback proves entry acceptance only: not server receipt of a subsequent report or replacement listener READY/ingress.
- **Status:** P1-C audit/docs only. Runtime 0 lines, tests 0 lines, workflow 0 lines, dependencies/resources 0. Test seam and characterization require explicit approval; no P1-C behavior fix has been made.

## 35. WP4-B P1-C approved test seam and full CI result (2027-01-02)

- User approved a minimal characterization-only seam for `force_report` and `restart_udp`, on `test/wp4b-cross-channel-replay-20270102` only. No behavior remediation or workflow edit was included.
- `TrackingServiceP1CReplayTest` passed 5/5. Fakes observe report-entry and restart lifecycle requests without real report networking, socket bind/close, or listener workers. Coverage is entry/decision characterization only; it does not prove server receipt, exactly-once execution, listener READY, or packet ingress.
- The same full run also passed the pre-existing `TrackingServiceCrossChannelReplayTest` 2/2 and `TrackingServiceListenerLifecycleSeamTest` 23/23. No real listener worker was started.
- Full Actions run #5090 / `53284450876`: 24/24 jobs succeeded. Android unit XML: 120 suites / 816 tests, 0 failures, 0 errors, 0 skipped. `testDebugUnitTest`, Debug APK, and slim Release APK all succeeded. Python, Windows/Linux, E4 dual-AVD direct UDP topology, and E4 process/SQLite isolation jobs succeeded.
- An earlier attempt exposed a Python static source-contract failure because the first seam changed the visible HTTP restart invocation. The final seam keeps the production default path as a direct `requestRescueListenerRestart("restart_udp")` call and only uses the fake when explicitly injected. The contract test remained intact and passed.
- **Cost/energy:** narrow test seams and fake-backed unit tests; no dependency, timer, polling, thread, wakelock, socket, network side effect, or new background resource. No workflow changes. Production default behavior remains the original route.
- **Disposition:** P1-C test automation/characterization CLOSED on the isolated test branch. P1-C cross-channel duplicate-risk remediation, proof of actual report delivery, and proof of listener READY/ingress remain OPEN. P1 overall and WP4-B overall are not closed by this batch.



## 36. WP4-B P1-D state-setting/payload compatibility read-only audit (2027-01-02)

- **Source scope:** test branch `test/wp4b-cross-channel-replay-20270102`; Android `TrackingService.java` UDP parser (lines 11592–11714), HTTP dispatcher (around 12430–12510), HTTP pending-command parser (around 12044 onward), and server2 `POST /api/control` (lines 3170–3367) plus `enqueue_command()` (around 1095). Read-only only; no runtime/test/workflow edits.
- Server2 accepts `payload` without action-specific type validation, queues supported commands before UDP fast path, and preserves non-null payload types in the queue; `None` is normalized to an empty queue payload while the UDP signal uses Python string interpolation. This creates a potential representation mismatch for JSON null and non-string values.
- **change_server:** UDP's `saveNewServerUrl()` rejects invalid URLs internally but the caller still resets failure state, requests a report, and breaks the listener loop. HTTP validates first and returns false without those effects. UDP uses action-only `change_server|UDP` dedup, so different URLs can suppress each other during the 60-second window; HTTP is command-ID keyed.
- **change_config:** UDP calls `handleUpdateConfigUrl()` without outer validation; that helper invokes the validating save helper and then still resets fetch time and calls `fetchRemoteConfig()`. HTTP rejects invalid/empty URLs before dispatch. No UDP dedup gate found.
- **Payload coercion:** UDP trims `set_sms_num`, `set_cloud_log`, `elder_mode`, and `custom_msg` values. HTTP stores `set_sms_num` raw and only when non-empty; `set_cloud_log`/ `elder_mode` do not trim. Consequently whitespace-only or padded values can diverge. UDP `elder_mode` also retains a bare-frame toggle fallback when the third field is absent; the normal server-generated empty payload includes the delimiter and sets false.
- **custom_msg:** UDP trims before content dedup; HTTP uses raw content for the shared content key and treats empty payload as accepted no-op. UDP empty content can still reach `showFloatingMessage()`. That method saves history and invokes server sync, so duplicate entry can repeat additional side effects.
- **Idempotent state operations:** `clear_history` and `clear_chat` clear distinct stores (`msg_history` and `chat_history`); `lock_chat`/ `unlock_chat` are absolute bool setters. Their UDP recent-execution markers are written but no matching read/gate was found. Repeated same-action delivery is state-idempotent but can repeat notifications; opposite lock/unlock actions are order-sensitive. UDP lock/unlock also shows a toast; HTTP does not.
- **Safe-test boundary:** existing private HTTP `parseResponse(JSONObject)` can be invoked with Robolectric. Pure preference helpers can be inspected reflectively. No general P1-D UDP dispatcher seam or injected fake for report/config fetch/display was found; UDP parser is inline in the listener loop. Existing UDP integration tests use datagram sockets, which are outside this P1-D no-socket/no-worker constraint. Any dispatcher/fake seam requires separate explicit approval.
- **Proposed cases:** cross-channel order; same/new HTTP IDs; valid/invalid URL; same/different server URL within the UDP dedup window; empty/whitespace/null/wrong-type values; explicit versus bare elder-mode payload; custom message whitespace/empty; isolated clear stores; lock/unlock order. Keep chat_msg on LAN v2 path. Do not change current compatibility behavior during characterization.
- **Cost/status:** read-only, runtime 0, tests 0, workflow 0, dependencies/resources 0. P1-D audit recorded; no implementation authorized. WP4-B/P1 remains open.
