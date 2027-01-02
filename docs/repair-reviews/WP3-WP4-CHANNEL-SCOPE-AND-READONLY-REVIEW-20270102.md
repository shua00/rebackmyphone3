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
