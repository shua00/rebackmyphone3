# ZTE 12/18–22 日志审计问题总台账

> 状态：`ZL-01_COMPLETE / ZL-02_COMPLETE / FIX_NOT_STARTED / BATTERY_CAUSALITY_UNVERIFIED`  
> 建立日期：2026-12-22（GMT+8）  
> 本文是 2026-12-18 至 2026-12-22 ZTE A2023BH 日志审计的专题总台账；不替代 `GOVERNANCE_MASTER.md` 的全局状态入口。  
> **核心边界：** 9 批源码审计完成，不等于 24 项问题已修复；本轮没有修改 Android runtime、Python 服务或测试，也没有执行新 CI、安装 APK 或真机回归。

## 1. 固定审计基线与证据来源

### 1.1 源码与 CI 基线

| 项目 | 固定值 |
|---|---|
| 仓库 | `shua00/rebackmyphone3` |
| 审计分支 | `test/zte-init04-ready-gate-20261216` |
| 审计提交 | `6bd346eb9cbd642e920212b5c62a048d19ce18f4` |
| CI | Run #4029，Run ID `49858388723`，10/10 Jobs success |
| `TrackingService.java` Blob | `446c589893ec31345507c51dce3107a966d82226` |
| `SmsReceiver.java` Blob | `a778496c0b50ec5beb105470f6a056341444da1b` |
| `MyAccessibilityService.java` Blob | `6522ddf5c6e2f88f826fbd3900d544a65c677c9a` |
| `server2.py` Blob | `0b8ffa42a8f963ed0cf705c416bc8e796ecd5191` |
| `rescue2.py` Blob | `9272946eed57932958c04917a3389e46c738c10d` |

历史审计时生产权威分支核对基线为 `9d2a27c068e888d2a39b80596b9c784640a17e1e`。2026-12-23重新核对生产权威分支HEAD为`07d473bec2afd698d6225eade4e60688dfdd93b1`；生产源码Blob与只读审计候选并非完全相同，详见§7。不得将候选诊断日志或历史CI写成当前生产APK身份/真机修复证据。

### 1.2 现场原始材料

| 材料 | Blob SHA | 用途 |
|---|---|---|
| [ZTE 12/18–22 device_log.txt](https://github.com/shua00/tempfs/blob/main/rz/1217/4029/zte18-22/device_log.txt) | `4bcfdf34ce5c071471a86728a7d28a9bd3cc9cd2` | ZTE 主设备日志，约 22,087 行 |
| [ZTE ADB pull log](https://github.com/shua00/tempfs/blob/main/rz/1217/4029/adb_pull_192.168.1.163_41791_1b47cfcb82d641e5a52bbd7a28fbfa67.log) | `0842eae8e7a772841f7851bcf0e6a74d3ca621f6` | 长消息分片、ACK 窗口续发与构建耗时 |
| [Rescue2 fragment log](https://github.com/shua00/tempfs/blob/main/rz/1217/4029/rescue2log1730.log) | `fb08064a3695ba02ea442168599829a01c4b8ec3` | 分片接收、解码失败与 reject 统计 |
| [Rescue2 runtime log](https://github.com/shua00/tempfs/blob/main/rz/1217/4029/zte18-22/rescue2_runtime.log) | `c79b4edd66e594ab6862a3b53508033e166f1484` | Rescue2 运行时辅助证据 |
| [12/18–22 ZTE 现场目录](https://github.com/shua00/tempfs/tree/main/rz/1217/4029/zte18-22) | — | 同期 ZTE 日志集合 |

日志可证明的事实按文件和事件类型引用；目前没有为 LT-01 至 LT-24 的每一项都建立独立 message_id/逐行一对一映射。不得把同一目录中的相关日志误写成每个 LT 编号都已有直接现场复现。

## 2. LT-01 至 LT-24 问题明细

状态术语：
- **源码已证实**：固定审计提交中的调用链/条件足以证明该代码路径或缺口存在。
- **运行时待证**：具体设备是否触发、触发频率和系统层根因仍需原始运行证据。
- **未修复/未验收**：这 9 批审计没有提交修复，也没有通过候选 CI 或真机回归关闭该项。

### 2.1 定位缓存、新鲜度与时间语义（LT-01–LT-10）

| ID | 问题与源码锚点 | 审计结论 / 仍缺证据 |
|---|---|---|
| LT-01 | `TrackingService.sendReport()` 刷新定位超时后仍可能沿用旧的 `lastLocation`。 | 源码路径已证实；需按单次报告关联定位请求、回调、超时和最终上报，量化现场触发。未修复/未验收。 |
| LT-02 | 旧 last-known 缓存可能绕过刷新；已审计路径存在“缓存年龄超过约 15 分钟仍可跳过刷新”的条件。 | 源码路径已审计；具体 ZTE 现场频率待按时间线核对。未修复/未验收。 |
| LT-03 | 单次/主动刷新路径接受第一个非空定位回调，没有充分证明它一定是本次请求之后的新鲜定位。 | 回调接受语义已审计；回调时间与缓存年龄的现场影响待证。未修复/未验收。 |
| LT-04 | last-known/fallback 路径缺少统一的绝对最大年龄准入门槛。 | 源码缺口已证实；旧坐标继续进入上报链可由代码解释。未修复/未验收。 |
| LT-05 | Provider 变化后的监听重注册/恢复路径存在缺口；`onProviderEnabled/Disabled()` 未形成可靠的监听健康恢复闭环。 | 源码风险已识别；设备 Provider 状态变化时是否实际触发仍需运行时证据。未修复/未验收。 |
| LT-06 | 定位年龄/时间语义依赖墙上时钟（如 `Location.getTime()`），存在系统时间调整导致年龄判断偏差的风险。 | 时间计算方式已审计；没有现场时钟跳变证据证明它是本次故障的实际触发原因。未修复/未验收。 |
| LT-07 | 报告时间与定位采集时间混用；服务端历史时间可由报告 `timestamp` / 接收时间解析，而不是可靠采用 `location.time`。锚点：`server2.py` 的报告校验/保存路径、`resolve_history_ts()`。 | 源码已证实报告时间可能掩盖旧定位采集时间。现场旧坐标与新报告时间的逐条映射仍需 message_id 证据。未修复/未验收。 |
| LT-08 | 管理地图从 `ALL_DEVICES_STATUS` 读取位置，主要校验坐标格式/范围，没有统一的位置年龄准入。 | 源码已证实地图可能展示过期坐标；不能把坐标合法等同于位置新鲜。未修复/未验收。 |
| LT-09 | `/api/history` 返回历史轨迹时丢失位置质量/新鲜度字段。锚点：`server2.py:727–735, 3795–3802`。 | 源码已证实；历史接口主要保留坐标与轨迹时间，缺少定位年龄、精度、provider 等信息。未修复/未验收。 |
| LT-10 | 历史/报告数据的定位质量元信息不足，包括近期位置、采集单调时钟、mock/垂直精度等辅助质量信息。 | 源码数据链已审计；缺失字段限制事后区分“旧坐标”和“新采集坐标”。未修复/未验收。 |

### 2.2 前台服务、监听并发、唤醒与权限（LT-11–LT-15）

| ID | 问题与源码锚点 | 审计结论 / 仍缺证据 |
|---|---|---|
| LT-11 | `startForegroundNotification()` 在 LOCATION 前台服务启动失败后回退 DATA_SYNC，却仍设置 `isForegroundStarted=true`。 | 源码已证实：该布尔状态不代表 LOCATION FGS 真正有效。ZTE 上是否走到回退分支仍需设备日志。未修复/未验收。 |
| LT-12 | `requestSingleLocationAndReport()`、`acquireFreshLocation()` 与常规定位回调使用不同监听/锁，缺少统一请求代际与结果仲裁；多个路径可写 `lastLocation`（审计锚点包括 TrackingService 约 6585、6610、6841 行）。 | 并发结构已证实；具体是否发生旧回调覆盖新结果需要 callback/request generation 时间线。未修复/未验收。 |
| LT-13 | Alarm、KeepAlive、Heartbeat 等唤醒/补偿路径不等于重新注册定位监听；`TASK_REMOVED` 有 Alarm/Job 双通道恢复，但不构成 force-stop、强杀或重启后的通用恢复保证。锚点：`TrackingService.java:13993–14051`。 | 源码恢复路径已解释；Alarm 延迟、Job 是否实际执行、监听是否恢复仍需设备运行证据。未修复/未验收。 |
| LT-14 | 运行时权限撤销/降级后，`startLocationUpdates()` 的注册失败路径主要记录 `SecurityException`，未保证旧位置停止上报或完成权限恢复状态转换。 | 源码风险已证实；需设备权限撤销/恢复的实际日志证明触发链。未修复/未验收。 |
| LT-15 | `MyAccessibilityService` watchdog 的 `isTrackingServiceRunning()` 只检查 `ActivityManager.getRunningServices()` 中是否存在 TrackingService，不检查定位回调、监听注册或 UDP Listener READY。锚点：`MyAccessibilityService.java:25–64, 76–101`。 | 源码已证实：服务进程存在不等于定位/网络能力健康。现场是否发生“服务在但能力失效”仍需运行时证据。未修复/未验收。 |

### 2.3 短信、自愈、快照与临时监听（LT-16–LT-20）

| ID | 问题与源码锚点 | 审计结论 / 仍缺证据 |
|---|---|---|
| LT-16 | `SmsReceiver.replyLocationViaSms()` 读取 NETWORK/GPS last-known，仅比较 `Location.getTime()`，没有最大年龄门槛，也不走统一 `sendReport()` 新鲜度路径。 | 源码已证实：短信回复可能返回旧缓存坐标，不等于短信时刻实时定位。未修复/未验收。 |
| LT-17 | `selfHeal()` 只检查 `locationManager.getProviders(true)` 是否非空，不能证明 listener 已注册或持续收到回调；Provider enabled/disabled 回调未形成有效恢复。 | 源码已证实；“provider 可用但 listener 不健康”仍需现场触发证据。未修复/未验收。 |
| LT-18 | `sendReport()` 先将 `lastLocation` 复制到局部变量；并发回调即使更新缓存，本次报告仍可能继续使用旧局部快照。 | 快照时序风险已证实；需同一报告的 callback/refresh/report 时间线证明现场是否命中。未修复/未验收。 |
| LT-19 | `acquireFreshLocation()` 使用独立临时 listener/`CountDownLatch`，不受单次请求锁和统一生命周期所有权管理；服务销毁/回调期间存在竞态窗口。 | 生命周期结构已证实；具体是否造成 ZTE 的监听泄漏、迟到回调或失败仍需运行证据。未修复/未验收。 |
| LT-20 | 恢复路径主要检查服务、Provider、网络/LAN 等基础设施，不检查最近有效定位回调、listener 注册状态、本次请求后的新采集或位置年龄。 | 源码已证实恢复判据不等于定位健康判据。未修复/未验收。 |

### 2.4 离线合并、历史、地图与 Rescue2（LT-21–LT-24）

| ID | 问题与源码锚点 | 审计结论 / 仍缺证据 |
|---|---|---|
| LT-21 | `TrackingService.java:7414–7462` 离线/静止合并主要比较顶层报告 `timestamp`、距离、电量和回执，不检查 `location.time` / `age_s`；较新的报告时间可能让旧坐标进入合并结果，之后再由 `resolve_history_ts()` 写入历史。 | 源码已证实；现场是否发生某一条旧坐标被新报告时间覆盖，仍需逐条数据关联。未修复/未验收。 |
| LT-22 | `server2.py:827–836, 916–958` 的 reports 保存 `location_time`、`location_age_s`、accuracy、provider；但 history 与 `/api/history`（约 727–735、3795–3802）仅保留/返回 device、lat、lng、timestamp。 | 源码已证实历史层丢失质量/新鲜度信息。未修复/未验收。 |
| LT-23 | `server2.py:5954–5967` 地图主要验证经纬度格式/范围，没有按位置年龄排除；列表约 4440–4453 处的 30 分钟红色提示属于显示警示，不是地图数据准入门槛。 | 源码已证实过期坐标仍可能被地图接受。未修复/未验收。 |
| LT-24 | Rescue2 位置展示/状态路径没有充分展示 `location.time` / `age_s` 等新鲜度信息，无法单靠界面区分旧位置和新采集位置。 | 源码已审计；缺少新鲜度展示是可解释的可观测性缺口，不等于 Rescue2 已造成旧坐标。未修复/未验收。 |

## 3. 跨问题日志证据与独立发现

### 3.1 长消息分片重复构建（性能问题，非 LT 编号）

- ZTE 主日志中目标消息 `add4ca81-bd79-4aeb-b558-afcbaf2075e8` 有约 7,695 条 `FRAGMENT_BUILD_COMPLETED`，1,539 条批次摘要。
- 批次耗时中位数约 780ms、P95 约 953ms、P99 约 24,645ms；19 次超过 10s，16 次超过 30s，15 次超过 60s，10 次超过 120s；最大约 216,336ms。
- 19 个超过 10s 的批次中，13 个在开始前 120s 内有最近的 screenOff + deviceIdle power snapshot；这是 Doze 相关性线索，不足以证明 Doze 是唯一根因。
- ADB 日志目标消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61` 共 378 片、143 次 ACK-window continuation 完整重建，累计重复构建约 54,054 片；构建耗时中位数约 109ms、最大约 132ms。
- 143 次构建不等于 143 次成功发送。后续单条消息证据关联见 `ZTE_LONG_MESSAGE_E2E_EVIDENCE_20261222.md`：Redmi 4X 与 Note8 已有 378/378 fragment ACK 和最终 `chat.ack persisted`；Rescue2 仅 31 个唯一分片 ACK，未见该 message_id 的 final chat.ack，Outbox 对应目标持续 pending。
- 源码审计确认 ACK 窗口续发每次调用 builder 重建全部分片，再读取 ACK bitmap 选择窗口；编码发生在共享 UDP 发送锁之前，不足以证明它直接占用共享 FIFO 发送锁，但存在 CPU/SQLite/执行器竞争风险。
- 分片缓存目前只有接口/Key/并发/预算/生命周期设计；尚未实现、接入 TrackingService 或跑缓存组件 CI。不得写成“重复构建问题已修复”。

### 3.2 Rescue2 分片解码失败（根因 UNKNOWN）

- `rescue2log1730.log` 中统计到 75 条 `chat.fragment` 接收、122 条 reject；其中 110 条数据报长度为 899 bytes、12 条为 660 bytes，均伴随 ValueError。
- 899 bytes 小于协议 `MAX_DATAGRAM_BYTES=1200`；因此不能仅凭总长度判定报文超限或非法。
- 代码接收路径为 `recvfrom(4096)` → `decode_packet(data, RESCUE_SECRET)`。失败后记录 reject 并继续处理。
- 旧日志缺少足够的 reason_code、原始 datagram、完整异常堆栈、message_id 和 fragment_index，无法逐包归因。ValueError 可能涉及 JSON/schema/auth/fragment assembly 等校验；目前不能锁定具体条件。
- 源码显示 final ACK 只在完整消息持久化成功后尝试发送；重复片可能走 fragment ACK。**源码中“尝试发送”不等于 ZTE 实际收到 final ACK。**
- 对目标消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61`，Redmi 4X 与 Note8 的完整消息 final `chat.ack` 已到达 ZTE 并持久化；Rescue2 的完整组装/durable commit/final ACK 仍未证实。Rescue2 同时段 39 条 fragment 接收、7 条 899-byte ValueError reject 与 ZTE 侧 ACK 数量/时间高度吻合，但缺 message_id/index，不能逐包精确映射。详见 `ZTE_LONG_MESSAGE_E2E_EVIDENCE_20261222.md`。

### 3.3 网络切换、EBADF 与服务恢复

- Alarm 可能延迟；Job 是补偿机制，不是及时定位更新或 Listener 恢复保证。
- `TASK_REMOVED` 存在 Alarm/Job 恢复路径，但不能推导出 force-stop、强杀或重启均可自动恢复。
- 网络切换时旧 Socket 正常退役是可能路径；EBADF 是否由 Socket 退役与并发发送竞态引起，仍需同一 Socket/Listener generation、close、send、exception 的运行时序列。
- HTTP 超时与 DNS 失败路径已做源码审计；目前没有足够证据把某次 ZTE 上报失败唯一归因到该路径。

### 3.4 日志体积

- 历史观察：用户报告ZTE单日日志约27.60MB；该观察最初尚无字节级归因。ZL-01已于2026-12-23完成按日志日期、标签、事件模板的字节统计，结果见§7；不再沿用“完全没有模块字节分布”的旧结论。
- 分片构建/ACK/重试日志是优先核查对象；网络切换、Listener 重建、EBADF 与发现/扫描日志也需纳入字节统计。定位循环当前证据不足以单独解释全部增长。

## 4. 已完成与未完成的边界

### 已完成
1. 9 批源码审计完成，覆盖 LT-01 至 LT-24 及相关 Android/服务端调用链。
2. 固定了源码审计分支、提交、CI Run 和主要源文件 Blob SHA。
3. 已将“源码已证实”“可由代码解释”“需要运行时证据”“当前证据不足”分开。
4. 对长消息 ACK 窗口重复构建完成量化；对 Rescue2 899/660-byte ValueError 失败完成日志统计。

### 尚未完成
1. LT-01 至 LT-24 均没有在这 9 批中完成代码修复和修复后 CI/真机验收。
2. Note8 持续无法取得新定位的 Android 系统层原因未闭合。
3. EBADF 的具体触发时序未闭合。
4. Rescue2 899-byte/660-byte ValueError 的具体解码条件未闭合。
5. 目标消息的 ZTE final ACK：4X 与 Note8 已持久化；Rescue2 未发现。Rescue2 的完整组装/durable commit 与最终 ACK 仍未闭合。
6. Rescue2 是否完成该消息的完整组装与 durable commit 未闭合。
7. 27.60MB/天日志增长尚无模块级字节分布。
8. 尚未建立所有 LT 项与原始日志行的一对一索引。

### 独立 Python 诊断候选，不得混为 Android 修复
- PR #16：[[Draft] Rescue2 long-fragment lifecycle diagnostics](https://github.com/shua00/rebackmyphone3/pull/16)。
- 候选提交：`a9f2658d8d97df2260a9ef65907be15e0d91f212`；Run #4137 / ID `51054382293`，8 Jobs completed：7 success、1 skipped（build）；因此没有 Android build 通过证据。Python 625 tests，1 skipped。
- 该候选增强 Rescue2 诊断/接收端测试证据；它不等于 Android ZTE APK 已修复，也不证明 Rescue2 长消息交付成功。独立消息样本已证实 4X/Note8 final ACK；PR 仍为 Draft/Open/Unmerged，不在本批合并。


### 三服务独立进程 E2E 既有候选覆盖（2026-12-22 纠偏）
- **PR #14 / Run #4078：** 已覆盖三服务独立 OS processes、server2 独立重启、路由恢复、server2→chat.py/rescue2.py 反向投递和逐目标 durable ACK；Run ID `50225795258` 精确测试 SHA `4ac2c6e5b750335f7d2c6c67927da5df53e23819`，10/10 Jobs success。
- **PR #15 / Run #4100：** 已将三服务进程 E2E 扩展至 Windows job，并有 POSIX server2 shutdown/port release 测试；Run ID `50282226214` 测试旧 SHA `da36a6bf371ea9db638de4d018b9bed48cb891fe`，当前 HEAD `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` 与 tested SHA 之间 8 commits 仅 docs-only。Run 11 Jobs 中 10 success、1 build skipped；不能写成当前 HEAD 精确 CI 或 Android build 通过。
- **PR #16 / Run #4137：** 已有真实 UDP 378-fragment 重传/final ACK 丢失恢复与独立 OS receiver process 重启后续收测试；Run ID `51054382293` 精确测试 SHA `a9f2658d8d97df2260a9ef65907be15e0d91f212`，8 Jobs 中 7 success、1 build skipped；Python 625 tests、1 skipped。该候选补充 Rescue2 诊断与接收端验证。
- **共同边界：** PR #14/#15/#16 当前均 Draft/Open/Unmerged；候选 CI 只证明各自 tested SHA 和测试范围，不证明生产同步、Android ZTE APK 修复或目标现场消息 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61` 已由 Rescue2 完整接收。PR #16 的新诊断字段没有在旧现场日志中出现；不能用候选测试倒推旧日志已包含 reason_code。
- **纠偏结论：** “建立三服务独立进程 harness”已不是未开始任务；后续只核对完整 Stage-0 矩阵的剩余缺口，禁止重复搭建基础设施或重写已有测试。

## 5. 后续验证顺序与关闭标准

| 顺序 | 任务 | 最低关闭证据 |
|---:|---|---|
| 1 | 定位新鲜度链（LT-01–10、16–20） | 同一设备/同一报告关联 request generation、provider、listener 注册、回调时间、Location.getTime()/elapsedRealtime、缓存年龄、最终上报字段；候选修复后覆盖超时、旧缓存、权限撤销、Provider 变化与服务恢复。 |
| 2 | 离线合并/历史/地图/Rescue2 展示（LT-07–10、21–24） | 同一条位置记录从 Android 采集、离线合并、server2 reports、history API、地图和 Rescue2 展示的字段/时间戳一致性测试；过期数据必须有明确准入/警示语义。 |
| 3 | Rescue2 长消息接收根因 | 对 `a9047ddc-3468-4c33-8dbe-8255c5e7ec61` 补齐 Rescue2 reason_code、message_id/index、durable commit 与 final ACK；复现 899/660-byte ValueError。4X/Note8 final ACK 已确认，不再重复作为未知项。 |
| 4 | Rescue2 ValueError 根因 | 捕获原始 datagram（受控脱敏）、完整异常类型/堆栈、reason_code、message_id、fragment_index；复现 899/660-byte 两类报文并有坏例红灯/修复绿灯。 |
| 5 | 网络/EBADF 与恢复 | 同一 Path/Socket/Listener generation 的 create、publish、send、close、revoke、exception、rebind 时序；分别验证 Wi-Fi/VPN/多网卡/网络切换。 |
| 6 | 日志体积 | 对完整 24h 日志按模块/级别/event 计算字节占比，并与采样频率、重复事件和消息负载关联。 |

关闭规则：
- 源码修复完成 ≠ CI 通过；CI 通过 ≠ 真机通过；真机单次通过 ≠ 长期稳定。
- 每项修复必须绑定精确候选 SHA、完整 CI Run 和覆盖该缺陷的测试；设备相关项还需绑定实际安装 APK SHA、设备型号/Android 版本、复现步骤与原始日志。
- 任何生产 runtime 同步仍需独立明确授权；本台账不授予合并、部署、APK 安装或真机测试权限。

## 6. 历史状态快照（截至 2026-12-22）

- 当时状态：9批只读源码审计完成；修复未开始；设备未验证。
- 当时主要未知包括27.60MB/天日志的模块字节分布；该未知已由2026-12-23的ZL-01统计部分关闭，详见§7。
- 当时提出的PR #16诊断可观测性差距仍有效：旧现场Rescue2日志缺少message_id/index/reason_code；不能从旧日志反推逐包关联。
- 本节为历史快照；当前日志专项状态和唯一下一步以§7为准。

## 7. ZTE日志增长定量归因与发送链源码审计（BATCH-ZL-01-02-2026-12-23）

### 7.1 原始证据与统计口径

- 原始目录：[tempfs/rz/1217/4029/zte18-22](https://github.com/shua00/tempfs/tree/main/rz/1217/4029/zte18-22)。
- 统计只按每行日志内的本地日期时间戳筛选12-21，按UTF-8实际字节数计量；滚动文件可能包含跨日内容，未将文件大小直接当作当日大小。
- 12/21统计覆盖滚动文件：device_log_2026-12-21_115333_832.txt Blob 9611c0f8f0bbb571e1b6373cc1069100732d9c54；device_log_2026-12-21_134547_844.txt Blob 78c0fa1e8ed49ac41ed8b47c877213085f94bfe4；device_log_2026-12-21_150658_286.txt Blob 1c64117c7025b6f5ef3c8bcf47da587642319e4d；device_log_2026-12-21_171831_405.txt Blob 6d1b9e37ecd63e50949c0054757d5b30748e469a；device_log_2026-12-21_190455_361.txt Blob 462f03dc01763402e0578c28e6fba731e611dd67；device_log_2026-12-22_000246_889.txt Blob 6c2f0342aa3ce1299b87b3501eb222c02ab4c649（仅计入其中时间戳为12/21的行）。
- 12/21共133,535行、29,043,099 bytes（27.70 MiB）；其中CHAT为28,940,991 bytes（27.60 MiB），占99.65%。其余标签合计102,108 bytes（约0.35%）。

### 7.2 12/21 CHAT字节贡献

| 事件类型 | 次数 | 字节 | 占当日全部日志 |
|---|---:|---:|---:|
| FRAGMENT_BUILD_COMPLETED | 43,997 | 10,183,270 | 35.06% |
| P2P UDP开始发送 | 27,390 | 8,134,830 | 28.01% |
| 消息仍待确认并保留本地队列 | 27,390 | 4,848,030 | 16.69% |
| 其他CHAT事件 | 11,929 | 2,524,553 | 8.69% |
| authenticated packet prebuild | 8,821 | 1,105,212 | 3.81% |
| SQLite Outbox补发批次 | 9,967 | 1,016,634 | 3.50% |
| Peer Backoff | 3,047 | 827,687 | 2.85% |
| Discovery broadcast | 994 | 402,883 | 1.39% |

### 7.3 单条长消息重复构建

- 目标message_id：`add4ca81-bd79-4aeb-b558-afcbaf2075e8`；正文113,186字符；每次拆分378个分片。
- 12/20–12/21合计45,793条分片构建完成记录、9,054条该message_id的发送入口记录；其中12/21单日分别为43,997条构建记录和8,791条发送入口记录。
- 12/21的43,997条FRAGMENT_BUILD_COMPLETED全部对应这一条message_id；其中target-prebuild 43,970条，ack-window-continuation 27条。约等于每次发送入口为5个未ACK目标各自重建一次完整378分片数据包。
- 12/21该消息8,791次发送入口中，8,741次（99.43%）快照为：固定目标7、已ACK 2、待ACK 5、已验证路由1、可用发送端点1、无可用端点4；另50次为5个待ACK目标全部没有可用端点。多数轮次只有一个目标有可用端点，仍对五个未ACK目标执行预构建。
- durationMs是构建包装器使用SystemClock.elapsedRealtime()记录的墙钟耗时，不是CPU时间；12/20–21合计构建记录中位数157ms、P95为922ms。不能将该值直接换算为CPU占用或电量。

### 7.4 源码因果链与生产分支交叉核对

- 只读诊断基线：test/zte-init04-ready-gate-20261216 HEAD 4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa。该候选TrackingService.java Blob 446c589893ec31345507c51dce3107a966d82226在发送入口为每个status非acked目标构建单播包；长消息单包编码失败后逐目标构建分片包。路由/端点选择和markAttempt发送预算门禁在后续发送阶段才执行。因此没有路由/当前不能发送的未ACK目标仍会先承担完整预构建开销。
- 该候选LanP2pProtocol.java Blob eef7d89ecad8c7ec38fef49a1863a05103362925：每个分片调用协议编码，包含SHA-256/HMAC-SHA256认证；LanP2pFragments.java Blob 1efd22269dc3bb019c96a884e528949080e5411b：对正文做UTF-8分片和SHA-256摘要。
- 生产权威分支本轮核对HEAD：07d473bec2afd698d6225eade4e60688dfdd93b1。生产TrackingService.java Blob b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03仍保留所有未ACK目标先构建完整数据包、再进入路由/发送预算检查的结构；生产LanChatStore.java Blob fcb366a55374fc49aa1c0e22c6ea209f84da3c68仍以任一未ACK且未耗尽目标决定消息是否可继续排队；生产LanChatRetryPolicy.java Blob 9b54f461d10ec26678ba4a9c3d1da4b06d501f85的Peer discovery cooldown与首轮Outbox retry delay均为1,500ms，未尝试路由探测上限为5,000ms。未尝试/无路由目标可以让消息继续待处理并保持快速唤醒；每轮发送准备又对所有未ACK目标重复构建。
- 安装身份边界：现场日志含FRAGMENT_BUILD_COMPLETED诊断字段；该字段存在于上述审计候选包装器，但当前生产TrackingService.java Blob不含该逐目标事件包装器。现有日志未绑定安装APK SHA/BuildConfig自动版本与Git commit，故不能仅凭日志断言现场APK精确来自哪个分支/提交。可确认的是：生产权威源码仍存在同类所有未ACK目标先预构建结构。

### 7.5 日志写入器的额外I/O放大

- 生产FileLogger.java Blob 7cb7dab4206e237b7c1fb2010641b267747cd4bb：每次log()同时写Logcat，并提交单线程文件执行器；每条文件记录单独打开FileWriter、append、flush、close，随后调用cleanOldLogs()扫描日志目录。
- 12/21文件中有132,422条CHAT行。这意味着约13.2万次CHAT文件记录写入路径；按当前实现，每条都触发一次文件打开/刷新/关闭和旧日志目录清理检查。它是高日志量带来的额外磁盘I/O放大因素，但不是最初产生日志的根因。

### 7.6 测试覆盖缺口、耗电关联与批次结论

- 现有LanP2pFragmentsTest覆盖分片/组装、大小边界和坏片拒绝；LanChatRetryPolicyTest覆盖独立重试延迟；LanChatStorePersistenceTest覆盖每目标8次预算、独立目标恢复和冷却；FileLoggerTest只覆盖行记录编码及内存快照。
- 未发现测试覆盖：混合一个有路由目标+多个未尝试/无路由目标时的整体唤醒节奏；目标不可发送/尝试预算已耗尽时不应重复构建；同一message_id/peer的已认证分片包跨重试复用；高频FileLogger写入吞吐/批量落盘。
- 日志根因判断：日志增长的主要字节来源已确认是CHAT；单条长消息重复分片预构建是最大单一事件类型；当前生产源码中的预构建顺序和1.5s调度参数为高置信度放大机制。
- 耗电告警边界：用户报告ZTE数日间歇出现“系统安全服务耗电过快”。本轮没有告警精确时间、Android BatteryStats/bugreport或系统安全服务进程耗电证据，不能证明该系统告警由Device Finder、日志写入或P2P发送引起。重复JSON/HMAC构建、调度唤醒和逐行文件I/O具有增加应用CPU/磁盘活动的合理机制，但系统告警因果关系仍为UNVERIFIED。
- 批次状态：ZL-01_COMPLETE / ZL-02_COMPLETE / NO_RUNTIME_CHANGE。未修改runtime/tests/workflow；未创建分支、合并PR、构建/安装APK、部署或执行真机测试；没有新CI Run。
- 下一步唯一主任务：ZL-03，基于生产HEAD 07d473bec2afd698d6225eade4e60688dfdd93b1设计最小候选修复与回归测试：先阻止无路由/预算未到期/已耗尽目标触发无效全量预构建；再为稳定消息/目标安全复用已认证分片包；修正混合目标状态下的Outbox唤醒节奏；最后验证FileLogger写入负载。先给出方案和测试门禁，不直接修改生产runtime，不降低日志级别、不删日志。耗电告警关联另需采集告警时间和系统电池统计。

## 8. ZL-03修复方案与后续审计标准（DESIGN_BASELINED，2026-12-23）

### 8.1 修复判断

缺陷不是单纯“日志级别太高”或“分片算法慢”，而是资源准入顺序错误：生产发送入口在最终逐目标路由/端点/发送预算检查之前，对全部未ACK目标预构建数据包。短消息也经过相同入口，因此存在同类无效预构建；长消息因每个目标都可能构建N片JSON/HMAC而显著放大。立即发送和Outbox重试共用主要发送入口。

### 8.2 首轮最小修复

- 构建之前逐目标筛选：未ACK、预算未耗尽、重试已到期、存在当前可用Route/Endpoint并具备发送窗口资格。
- 仅为通过准入的目标构建短消息单包或长消息分片包；无路由/无端点/未到期/已ACK/预算耗尽目标本轮构建计数必须为0。
- 发送时保留事务性markAttempt与RouteBinding、Socket/Listener Lease/generation复核；预检查与真实发送之间状态变化由最终门禁拦截。
- 保留Path A真实发送链：dispatchLanChatTargetPacket() → handleLanChatPrimaryDispatchFailure() → 已验证Path B；禁止测试直接调用fallback helper伪造成功。
- 第一轮不实现分片缓存、不改FileLogger、不降低日志级别、不删除必要日志。先修准入并测量剩余成本；逐目标重试调度作为后续独立批次，不与准入前移混成大改。

### 8.3 调度与资源原则

- 调度按目标状态和最早有效事件计算；无路由目标等待网络/Peer/Path事件，并辅以低频有界探测，不能每轮重建整条消息的全部目标包。
- 一个不可达目标不能拖慢可达目标；目标恢复必须能及时重新评估并投递。
- 目标数增加时，昂贵构建工作量随真正可发送目标数增长，而非所有未ACK目标数增长。
- 缓存只有在准入修复后仍测得明显重复成本时，另立设计与验证批次，明确key、内存上限、ACK位图、失效、并发和生命周期。

### 8.4 最低回归门禁

1. 短消息：1个可达目标+多个无路由目标，只构建/发送可达目标；其余构建数为0。
2. 长消息：同样混合目标场景，仅可达目标生成必要N片；不可达目标的分片构建/认证计数为0。
3. 已ACK、预算耗尽、重试未到期目标构建数为0，且不消耗发送预算。
4. 网络/Peer/Path恢复事件能重新准入目标并完成投递。
5. 准入后Route/Socket/Listener Lease失效时，最终门禁拒绝发送。
6. Path A真实发送失败走既有生产失败链并验证Path B。
7. ACK迟到/重复、多目标并发、网络切换不造成重复预算消耗或健康目标阻塞。
8. 空闲无路由期间唤醒/探测次数有明确上限；不能只看日志变少或消息最终成功。

### 8.5 未来代码审计强制要求

所有后续代码审计必须增加“资源效率与事件驱动正确性”维度，覆盖状态感知、目标准入、昂贵工作前过滤、重复编码/认证/DB/文件I/O、调度与唤醒上限、健康目标隔离、恢复及时性、竞态/最终门禁、资源生命周期和规模放大。必须覆盖短/长消息、单/多目标、在线/离线/恢复；报告源码调用链、正反向测试、无效工作计数/资源指标与未覆盖项。只验证最终功能成功不够，必须证明无资格时不做无效工作。

### 8.6 状态边界

- ZL-01_COMPLETE / ZL-02_COMPLETE / ZL-03_DESIGN_BASELINED。
- IMPLEMENTATION_NOT_STARTED / CI_NOT_RUN / DEVICE_NOT_VERIFIED。
- 该方案不授权生产runtime修改、PR合并、APK安装或部署；系统安全服务耗电告警因果关系仍为UNVERIFIED。
- 下一步：复核可复用分支和现有测试，确认精确候选基线后实施首轮目标级准入修复。


## 9. ZL-04分支与测试覆盖复核（2026-12-23）

- 当前生产测试已有ACK后探测抑制、Peer恢复筛选、重试时间策略、未尝试路由探测上限、固定收件人/ACK持久化/每目标8次预算、发送阶段ACK并发门禁、loopback UDP与过期Path Lease拒绝、分片编解码边界。
- 关键缺口不是“没有ACK/重试/分片测试”，而是没有验证这些状态是否在昂贵数据包构建之前完成逐目标准入。也没有短消息/长消息混合可达性构建计数、无资格目标零构建和混合目标真实Outbox调度端到端测试。
- 旧test/fragment-build-observability-20261222分支的FragmentBuildTimingTest测试CPU/墙钟诊断和WakeLock guard，不测试目标准入；该分支与当前生产HEAD高度分叉，不复用。
- 现存相关候选分支均明显分叉或基线过旧，故不直接复用。新建`test/zl04-target-admission-20261223`，初始SHA与生产HEAD `6d48010604b84ab0e2e235f703e82c1efdaed69c`完全相同。
- 当前仅完成分支/测试复核。没有runtime/tests/workflow改动，没有CI/构建/安装/设备测试。下一步在该候选实施最小逐目标准入，短/长消息均要断言无资格目标构建计数为0，并保留最终发送事务门禁和Path A→Path B真实链。


## 10. ZL-05A候选目标重试快照与策略基础（2026-12-23）

- 在隔离候选`test/zl04-target-admission-20261223`（base `6d48010604b84ab0e2e235f703e82c1efdaed69c`）完成第一段实现，HEAD `e010408bc593648c1540f58d123cb456a955cd1e`。
- `LanChatStore.Target`与`loadTargets()`现在暴露现有SQLite列`last_attempt_endpoint`/`last_attempt_at`；无DB schema变更。
- `LanChatRetryPolicy.isTargetBuildEligible()`复用现有重试delay，按ACK、attempt cap、候选endpoint、endpoint是否变化和上次尝试时间进行只读预判。它是advisory gate；事务性`markAttempt()`仍为最终门禁。
- 新增策略测试和目标快照持久化测试。文件回读确认代码/断言写入成功，但未运行Gradle/JUnit。
- **尚未形成实际资源优化：** TrackingService预构建循环尚未调用该策略，故不能宣称无路由/未到期目标已停止构建。统一真实路由选择与准入集合、短/长消息构建计数、恢复与ACK观察行为仍在ZL-05B。
- Actions查询未发现该候选分支run；Build APK workflow push分支过滤不包含该分支，workflow_dispatch尚未执行。无CI通过证据。
- 无PR、无合并、无生产runtime同步、无APK构建/安装、无部署/设备验证。系统安全服务耗电告警因果仍为UNVERIFIED。
- 状态：ZL-05A_CODE_ADDED / NOT_INTEGRATED / TESTS_NOT_RUN / CI_NOT_RUN / DEVICE_NOT_VERIFIED。


## 11. ZL-05B：路由前预编码与异常降级审计（2026-12-23）

复核候选 `test/zl04-target-admission-20261223` 的 `TrackingService.transmitLocalUdpMessage()` / `transmitLocalUdpMessageInternal()`：固定目标的单包/分片预构建先于真实路由选择；路由选择包含 `LanAdaptiveRouteSelector.selectPrimaryBinding()`、`lanChatPathRegistry.isCurrentBinding()`，以及在严格单监听器约束下的 `LanChatCachedRoutePolicy.isEligible()` 和 `store.hasFreshVerifiedPeerRoute()`。因此目标构建准入必须复用完整路由资格规则，不能用 peer 存在或 `hasFreshLanChatPeerRoute()` 简化替代。

ACK latch 当前从真实 `dispatchEndpoints` 派生。未来按预编码资格过滤时，必须同时限制 `awaitingPeerIds` 为有实际 prepared packet/fragment 的目标，避免对未发送目标等待 ACK。最终发送仍保留 `markAttempt()`、RouteBinding/Socket/Listener Lease/generation 的二次校验和真实 Path-A 失败处理链。

`LanP2pProtocol.encode()` 超限与协议/输入校验错误目前未使用专用异常区分，而发送端捕获任意 `Exception` 就回退分片；需在实现中引入专用超限异常，其他异常不得触发分片回退。

本节为审计结论与实施门槛，不代表修复已落地。测试、CI、APK、设备验证均未执行。


## 12. ZL-05B-1：编码超限异常分类修复

候选分支新增专用 `LanP2pProtocol.DatagramTooLargeException`，由 `encode()` 在实际 UTF-8 编码字节数超过 `MAX_DATAGRAM_BYTES` 时抛出。`TrackingService` 两处（空目标广播、固定目标定向发送）由捕获任意 `Exception` 改为仅捕获专用超限异常后构建分片；其他输入/协议/认证构建异常直接进入原有失败处理，不再被错误解释为消息过长。

新增单元测试覆盖超限分类及无效协议类型不触发超限分类。候选 HEAD `674b440ead1cac4929d23a901d891a34a9ecedd0`。测试/CI/设备验证均未执行；生产运行时代码未改。此为 ZL-05B 第一子步骤，不代表目标预编码准入已完成。


## 13. ZL-05B-2：路由资格解析集中化

候选 `TrackingService` 已把原固定目标路由解析循环抽取为 `resolveLanChatTargetRoutes()`，返回只读包装的 `LanChatTargetRouteSnapshot`。规则保持原样：优先选当前 path-scoped RouteBinding 并检查 registry current；只有严格单监听器兼容路径满足当前 socket/lease/generation、持久化验证路由、同子网策略时才接受 SQLite endpoint。此抽取没有改变发现/challenge顺序和真实发送边界的最终校验。

审计特别确认快照当前仍在预编码完成之后调用。因此它目前是规则集中化，不是性能修复；无路由目标仍会在前面构建数据包/分片。ACK 等待集合尚未随预编码资格过滤。底层选择器/缓存策略/Path Registry 测试已有覆盖，但无本次服务级快照测试。测试/CI/APK/设备均未运行/验证。候选 HEAD `b4c8693b670550f1d9741f5746975a8b64f6ebc2`；生产运行时代码未改。


## 14. ZL-05B-3：构建前目标准入接入

候选 `TrackingService` 已把路由快照解析移到固定目标预编码之前。每个目标必须同时满足：当前路由候选存在、目标未 ACK（快照和构建前二次读取）、重试预算未耗尽、端点变化或既有退避时间已到，才构建短包/长消息分片。构建后只将实际准入目标的 endpoint/RouteBinding 放入只读快照，发送阶段 ACK 等待集合来自该集合，避免等待未发送目标。

空目标首次发现广播仍按原逻辑；固定目标 directed challenge 和 discovery 仍执行。最终 `markAttempt()`、RouteBinding/Lease/socket generation 校验保持。新增混合目标策略测试：一条有效目标应准入，四类无路由/退避/ACK/预算耗尽目标应被排除。测试尚未运行，CI push 查询 0 runs，build.yml 不含候选分支，APK/设备未验证。候选 HEAD `75b0490fdfe7eb7f11b09633945a3183442f24b9`；生产运行时代码未改。


## 15. ZL-05B-3：最终 CI 通过

候选最终 HEAD `d2f0c7924493f1306ca6313643a417cacd714385`，Actions Run `51209718083` 终态 `success`，8/8 jobs 成功。Python 测试 613 passed，1 skipped；Windows socket binding、双平台 three-node simulator、双平台 Rescue2 diagnostic reference model 均通过。Android `testDebugUnitTest assembleDebug` 通过，slim release `assembleRelease -PincludeDiagnostics=false` 通过，APK artifact 上传成功（`app-diagnostic-and-slim-apks`，artifact ID `17612231150`，ZIP 831,096 bytes）。

此前 Python 静态契约测试因源代码职责从 `transmitLocalUdpMessageInternal()` 抽取到 `resolveLanChatTargetRoutes()` 而失配，已同步更新契约；Android 协议测试因缺少 Robolectric runner 导致 `org.json` stub 异常，已添加 `@RunWith(RobolectricTestRunner.class)`。最终 CI 结果覆盖当前候选代码和测试。候选分支单独加入自身 push filter 以触发本次 CI，生产 workflow 未改。APK 未安装，真实设备/混合网络验收仍待进行；生产运行时代码未改，未合并。

状态：`ZL-05B-3_PREBUILD_ADMISSION_IMPLEMENTED / CI_GREEN / DEVICE_VALIDATION_PENDING`。


## 16. ZL-05B-4：构建准入诊断语义修正与 CI 状态

候选 `test/zl04-target-admission-20261223` HEAD `42f225b0d2ab364dd2054bb9edeb8951bb4c4188`。修正此前诊断把构建准入数命名为 reachable 的语义错误：分开记录真实路由候选数、实际 packet/fragment build admission/ACK wait 数、已验证路径路由数；补充 `preLockRouteAdmissionMs`，将 ACK grace completion 的对应变量一并改名为 `buildAdmittedPeerCount`。此变更仅修正可观测性，不改变准入规则、重试策略或最终发送门禁。

Actions Run `51212108282` 的 Python、Windows socket binding、Windows/Ubuntu simulator、Windows/Ubuntu Rescue2 reference model 均成功。Android build 首次尝试因 Maven Central 多个依赖请求 HTTP 429 失败，属于依赖仓库限流；已重跑失败 job，尚未取得终态。前序静态契约测试对旧命名的断言已更新；Run `51211958447` 验证作业成功但 Android build 因仅变更测试文件而跳过，不能作为 APK 构建证据。

未新增端到端构建调用计数或 Path A→Path B 实际备用 UDP 集成测试；真实设备与混合网络验收仍未执行。生产运行时代码未改、未合并。状态：`DIAGNOSTICS_UPDATED / NON_ANDROID_CI_GREEN / ANDROID_BUILD_RETRY_PENDING / DEVICE_VALIDATION_PENDING`。


## 17. ZL-05B-4：候选 CI 终态通过

候选 HEAD `42f225b0d2ab364dd2054bb9edeb8951bb4c4188`，Actions Run `51212108282` 最终 `success`，8/8 jobs 成功。Python 613 tests / 1 skipped；Windows socket binding、双平台 three-node simulator、双平台 Rescue2 diagnostic reference model 全部通过。Android `testDebugUnitTest assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false` 均通过，artifact `app-diagnostic-and-slim-apks` ID `17612087315`，ZIP 831,532 bytes，SHA-256 `bbdd423ad15ee160b89a76a7d00e809aa9946c902f70a0ceb56c9eccc36b0842`。

首次 Android build 因 Maven Central HTTP 429 失败，重跑失败 job 后通过；未更改依赖或构建配置。未安装 APK/未做实机验证。短长消息服务级构建调用计数、混合目标 ACK 等待集成测试及 Path A→Path B 实际备用 UDP 仍待补证。生产运行时代码未改、未合并。

状态：`ZL-05B-4_DIAGNOSTICS_UPDATED / CI_GREEN / DEVICE_VALIDATION_PENDING`。


## 18. ZL-05B-5：真实服务准入 seam 与 Path A→B 组件 UDP 验证

候选 `test/zl04-target-admission-20261223` HEAD `98fb6d595758fe5945945db430aa287cdf2ee47c`。生产新增 `LanChatTargetBuildAdmission` seam，`TrackingService.transmitLocalUdpMessage()` 使用该类在昂贵编码/分片前完成 per-target endpoint、ACK、retry budget、endpoint-change/backoff 准入；builder 成功后才把 peer 放入 admitted set。filtered RouteSnapshot 传给 internal sender，ACK wait 集合从 filtered dispatch endpoints 生成；事务性 `markAttempt()` 与最终 path/lease/socket generation 门禁保留。

Android 测试覆盖 mixed targets、短消息 builder invocation、113,186 字节长消息实际分片、route restoration、builder failure 不进入 ACK set。Path A socket 关闭后，选择仍有效的 Path B route binding/lease，并通过生产 `LanChatPathDatagramSender` + `LanChatTargetDatagramDispatcher` 实际发出 loopback UDP 数据报。Python 静态契约另外验证 TrackingService primary exception catch 调用 fallback helper，helper 再进入真实 target dispatcher。注意：没有直接实例化 TrackingService 私有 fallback orchestrator；完整 Service 级 Path A→B 故障注入仍未覆盖，不能把组件测试夸大为整条 Service E2E。

最终 Actions Run `51215783726` 终态 success，8/8 jobs 成功；Python 616/1 skipped；Windows socket binding、Windows/Ubuntu simulator、Windows/Ubuntu Rescue2 reference model、Android unit tests、Debug APK、slim Release APK 全部成功。Artifact `17614145993`，834,069 bytes，SHA-256 `f96c5fe9107d541770831ad2680aa468b96cbcf4b4abc87ce0276b0dd774068a`。中间静态断言、测试文件结构/import、Robolectric 环境问题均已修复，最终 run 覆盖最终候选 HEAD。

无 APK 安装或 ZTE 实机/混合网络验证；无生产合并。状态：`ZL-05B-5_COMPONENT_TESTS_COMPLETE / CI_GREEN / TRACKINGSERVICE_E2E_AND_DEVICE_VALIDATION_PENDING`。


## 19. ZL-05B-6：TrackingService Path A 故障后的 Path B 实际接管

候选最终 HEAD `a7996a11c6a2f8e2f78a3da86cad4e68f5eeb348`，分支 `test/zl04-target-admission-20261223`。本批新增真实 TrackingService 对象级故障注入：使用服务自有 Path Registry/Listener Runtime/Lifecycle/Store，建立双路径独立 generation、owner、socket、listener lease 与已认证 peer route；关闭 Path A socket，生产 `dispatchLanChatTargetPacket()` 发送边界确实抛出 SocketException，随后生产 `handleLanChatPrimaryDispatchFailure()` 进入真实 `tryLanChatFallbackDispatch()`。Path B 经 RouteBinding/Lease/Owner/DispatchContext 校验，事务性第二次 `markAttempt()` 写入 endpoint `192.168.51.12:8887`，并通过生产 `LanChatPathDatagramSender` 实际发出 UDP，receiver 成功收到 payload。测试确认 Path A 仍关闭、Path B lease 仍有效，且没有把 UDP send 当作最终 `chat.ack`。

诊断输出：runtimeListeners=2、registryListeners=2、Path B lease/socketUsable/leaseCurrent/ownerActive/registryListener/routeBinding 均为 true、fallbackCount=1。测试夹具先前重复注册 Listener 导致 Runtime 保存的对象与 Registry 当前对象身份不一致；移除重复注册后符合生产注册语义。另将 Path A RouteBinding 捕获前移到关闭 socket 之前，避免在路径失效后要求 Registry 返回一个已不可用的主路由。

Run `51227833459`（#4191）终态 success，8/8 jobs 成功；Python 616 tests / 1 skipped；Windows socket binding、Windows/Ubuntu simulator、Windows/Ubuntu Rescue2 reference model、Android unit tests/Debug/Release 均成功。Artifact `17617349662`，833,842 bytes，SHA-256 `40f3c6404e89bdca74827ea6b7ec7f98618b45082702c5cc5dde12e095a0cc53`。

验证边界：本批覆盖真实 TrackingService failure handler/helper 和 Path B 实际 UDP；主路径真实 send failure 通过生产发送边界注入，异常后显式调用生产 handler，并非从 `transmitLocalUdpMessage()` 全链路启动。完整消息生命周期与 ZTE/Note8/Redmi 4X 混合网络实机验证仍待完成。无生产合并、无 APK 安装。
状态：`ZL-05B-6_SERVICE_PATH_A_TO_B_UDP_VERIFIED / CI_GREEN / DEVICE_VALIDATION_PENDING`。


## 20. ZL-05B-7：真实发送入口触发 Path A 故障并自动回退 Path B

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD `0d309b4ad1a3f8d9605e8097336f4c9c5d0a5312`。测试通过服务自有 `LanChatStore` 先持久化固定收件人 Outbox 记录，不手动预记 `markAttempt()`；再调用 TrackingService 双参数 `sendLocalUdpMessage(message,messageId)`，进入真实 `transmitLocalUdpMessage()` 发送链。Path A socket 保持 bound/open 且 Lease/Generation/Owner 有效，仅真实 UDP `send()` 操作抛出 SocketException。测试没有直接调用 dispatcher、`handleLanChatPrimaryDispatchFailure()` 或 fallback helper；生产发送异常 catch 自动进入 failure handler 和 `tryLanChatFallbackDispatch()`。Path B 通过当前 RouteBinding/Lease/Owner 门禁并实际发送 UDP，receiver 收到带 message_id 的 `chat.message`。断言 attemptCount=2、lastAttemptEndpoint=`192.168.51.12:8887`、Path A 仍 bound/open、Path B lease current、发送后仍未 ACK。

Run `51230977364`（#4195）终态 success，8/8 jobs 全部成功。Python 616 tests / 1 skipped；Windows socket binding 14 / 1 skipped；双平台 three-node simulator 各 57 tests；双平台 Rescue2 model 各 15 tests；Android unit tests、Debug APK、slim Release APK 均成功。Artifact ID `17619329245`，834,008 bytes，ZIP SHA-256 `63177c778b6ad0218e5a8a337b707312464a3796ff5bfac6b55111d83b0002ca`。

证据边界：覆盖持久化 Outbox 记录后的双参数服务发送 overload，不包含单参数 UI 入口的异步持久化/ID 生成，也不包含 authenticated ACK 返回或设备网络测试。两次中间 build 失败为 Android SDK Network 构造器可见性问题，最终 Robolectric 反射夹具修复已由 Run #4195 验证。生产 runtime 未改、未合并、APK 未安装。
状态：`ZL-05B-7_SEND_ENTRY_AUTOMATIC_PATH_FALLBACK_VERIFIED / CI_GREEN / DEVICE_AND_ACK_VALIDATION_PENDING`。


## 21. ZL-05B-8：单参数 UI 入队前重复分片构建与真实发送入口验证

候选分支：`test/zl04-target-admission-20261223`；最终 HEAD：`75f22563663ec94242a896d028484f9cf8caa68f`。

源码审计确认单参数 `TrackingService.sendLocalUdpMessage(String)` 原先在异步持久化前调用 `buildAuthenticatedLanChatFragmentPackets()`。这会对短消息也执行 split/SHA-256/Base64/Fragment/认证 JSON/HMAC 构建；结果未复用，真实发送阶段再次按目标构建。现已改为 allocation-light `LanP2pFragments.validateMessageBody()`，只做 Unicode scalar 检查和精确 UTF-8 字节计数，限制非空、256 KiB 与分片数量，不创建 encoded bytes/fragment/digest/Base64/packet。真实 `split()` 继续使用相同 validator，协议行为不变。

单参数 UI overload 集成测试通过真实 TrackingService：生成 ID → 持久化 executor → Store 原子 Outbox+recipient snapshot → immediate executor → 真实发送链。Path A 保持 bound/open，仅真实 socket send 失败；生产 fallback 自动发 Path B UDP，receiver 收到消息。attemptCount=2，lastAttemptEndpoint=`192.168.51.12:8887`，Path A 仍 bound/open，发送后仍未 ACK。超出 256 KiB 的输入不入 Outbox。UTF-8/Unicode 边界单测覆盖新准入边界；另以最大合法 peer ID 和 400-byte Base64 fragment 验证认证分片仍符合 UDP 1200-byte 上限；Python source-contract 检查无提前 packet builder。

Run `51235295678`（#4207）终态 success，8/8 jobs 成功：Python 616/1 skipped；Windows socket binding 14/1 skipped；双平台 simulator 各 57；双平台 Rescue2 model 各 15；Android unit tests、Debug、slim Release 均成功。Artifact ID `17622730114`，833,975 bytes，ZIP SHA-256 `e31e072b9d6e32f1b07536fcaddb79fc168a45fb1269c911a60e0e0499e3fe2e`。

证据边界：已覆盖单参数 UI 服务入口至 Path B UDP；没有 authenticated `chat.ack` 回包闭环、ACK 迟到/重复/撤销竞态或真实设备混合网络验证。源码移除的是可观察到的重复预构建路径，没有 CPU/电量基准，不量化资源收益。候选含 Android runtime 优化，生产权威分支未修改、未合并，APK 未安装。
状态：`ZL-05B-8_UI_ENTRY_AND_PREBUILD_COST_FIX_VERIFIED / CI_GREEN / AUTHENTICATED_ACK_AND_DEVICE_VALIDATION_PENDING`。


## 22. ZL-05B-9：authenticated chat.ack 的真实 UDP 入站与持久化验收

候选最终 HEAD：`bcc27f1cf4ac391b7620035ebc41b0573dde097d`；新增测试 `TrackingServiceAuthenticatedAckUdpIntegrationTest.java`，本批仅测试文件变更。

真实 UDP sender socket 发送 HMAC 认证的 `chat.ack`，接收 socket 实际收包，调用生产 realtime packet handler，经过 ACK ingress receipt 对 message/peer/source endpoint/socket/listener generation/lease/path version 的绑定后，由 ACK executor 持久化至 `LanChatStore.acknowledge()`。有效 ACK 后 target=acked、Outbox all-targets-acked/delivered。重复 ACK 处理后状态不回退；错误 peer、错误来源端口 8889、Lease 撤销后才到达的 ACK 均不得确认目标。既有 receipt 测试验证“先捕获后撤销”只允许精确 message-scoped durable mutation，不恢复 route/dispatch；path write gate 先撤销则捕获失败。

边界：真实 UDP receive + 生产 packet handler seam + SQLite mutation；并非生产 listener thread receive loop 或两台真实设备完整互操作。测试发送端使用协议编码器，不替代 Android↔Android/Rescue2 实测。Run #4211 `51237602222` 终态 success，8/8 jobs；Python 616/1 skipped，Windows socket binding 14/1 skipped，双平台 simulator 各 57、双平台 Rescue2 model 各 15，Android unit tests/Debug/slim Release 均成功。Artifact ID `17622502309`，834,088 bytes，ZIP SHA-256 `b3296790c3594a8e39d1fde85ced62bb0e9f7589a58ab5bddfa840f778c8467e`。

Run #4209 曾因测试端口断言误期待 8887 而在生产 handler 前失败，端口断言已修正；Run #4210 全绿；重复 ACK 状态等待加强后的 #4211 为最终证据。无生产 runtime 变更、无候选合并、无 APK 安装。真实设备、双设备与混合网络验证仍待执行。
状态：`ZL-05B-9_ACK_INGRESS_AND_DURABLE_ACK_VERIFIED / CI_GREEN / DEVICE_INTEROP_PENDING`。



## 23. ZL-05B-10/11：真实 UDP 消息—ACK 回环与生产主 Listener receive-loop / Lease 撤销验证（2026-12-23）

候选分支 `test/zl04-target-admission-20261223` 最终 HEAD：`2c69e78c01cb677c6e31a8750e1d5b9f4161647e`。相对 ZL-05B-9 的差异仅为两个 Android 测试文件（一个修改 37 行、一个新增 243 行）；候选及生产分支均未修改生产 runtime。生产分支本次只更新治理/台账文档。

**ZL-05B-10 — 生产 Path-Gated UDP sender 与远端 peer socket 的消息/ACK 回环：**
- 使用生产 `LanChatPathDatagramSender`、当前 `LanChatDispatchContext` 和真实绑定的 UDP sender socket 发出协议 v2 HMAC 认证的 `chat.message`。
- 独立 peer `DatagramSocket` 在真实 UDP 收包后验证源端口，使用生产 `LanP2pProtocol.decode()` 验证 HMAC/协议并检查 message_id/body。
- peer socket 再通过反向 UDP 方向发回 authenticated `chat.ack`；sender socket 实际 receive 后进入生产 `TrackingService.handleSecondaryLanRealtimePacket()`，经 authenticated decode、ACK ingress receipt、ACK worker 和 `LanChatStore.acknowledge()`，断言 recipient target acked 且 Outbox all-targets-acked/delivered。
- 这证明生产 path-gated sender 与远端 UDP endpoint 的消息/ACK 双向传输闭环；**远端是独立 socket peer，不是第二个独立 TrackingService 实例**。测试 ACK 入站后使用生产 package-private realtime packet seam；因此不宣称已完成两个独立服务实例或 Android↔Android/Android↔Rescue2 实机端到端互操作。

**ZL-05B-11 — 生产主 Listener 接收循环与 Lease 撤销隔离：**
- 通过真实 `TrackingService.triggerRescueListener()` 启动主 Listener；测试构造当前 Path Plan/PathVersion，等待 Listener 在 UDP/8888 发布对应 Runtime/Registry Lease，数据报由生产 Listener worker 自己的 `DatagramSocket.receive()` 循环接收，不调用测试侧 packet handler seam。
- peer socket 向 UDP/8888 发送 authenticated `chat.ack`；生产主 Listener 解析、捕获 ACK ingress receipt 并持久化，Outbox recipient target 成为 acked/delivered。
- 随后撤销 Listener **实际持有的** `Lease.resourceOwner` 并从 Runtime 移除该 Lease，再发送新的迟到 ACK；测试确认 target 未被确认、Outbox 不会错误转为 delivered。该用例覆盖“Lease 撤销后才到达”的真实 Listener receive-loop 时序。
- 测试处理 service startup 可能先建立兼容 Listener 的竞态：若已有启动 Listener，则经生产 `requestRescueListenerRestart()` 退役旧资源并让新 Listener 绑定测试 PathVersion；不直接伪造 Runtime Lease 或直接调用接收处理器。

**CI 最终证据：**Actions Run `51240506419`（#4220）第 2 次 attempt 终态 `success`，8/8 jobs 全部成功。Python 616 tests / 1 skipped；Windows Socket Binding 14 tests / 1 skipped；Windows/Ubuntu three-node simulator 各 57 tests；Windows/Ubuntu Rescue2 diagnostic reference model 各 15 tests；Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。Artifact `app-diagnostic-and-slim-apks` ID `17624910273`，834,050 bytes，GitHub artifact ZIP SHA-256 `82e638a6c0475aaf0e59c655b83c8ea5c690c7a3299bbd4bfd15291f13f28ff5`。最终证据对应候选最终 HEAD。

**失败与修复记录：**
- #4212/#4213 的早期编译失败来自测试引用了错误 sender 类名，以及新增 Listener 测试遗漏 Robolectric runner import；均修正，没有跳过测试。
- #4217 的 Android 单测发现测试夹具使用了不存在的 `chat.msg` 类型及写死 `/24` 前缀；按协议 v2 `chat.message` 和实际网卡 prefix/broadcast 修正。#4218 的 sender/ACK 回环测试通过，Listener 夹具仍暴露路径前缀问题；#4219 修正后 8/8 全绿。
- #4220 第一次 attempt 在 Gradle 配置阶段因外部依赖 `org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.8.20-RC2` 解析失败，未进入测试；仅重跑失败的 build job 后，第 2 次 attempt 8/8 全绿。没有放宽认证、路径、Lease 或 ACK 门禁，没有跳过 Android 测试。

**仍未关闭的边界/后续项：**
1. 当前 ZL-05B-10 是“生产 sender + 独立远端 UDP socket + 真实 ACK 回流”，不是两个独立 `TrackingService` 实例的完整会话；独立服务实例及真实 Android↔Android/Android↔Rescue2 互操作仍需设备验证。
2. ZL-05B-11 源码检查发现主 Listener 仍设置 `SO_TIMEOUT=3000`，`SocketTimeoutException` 后直接 `continue`；空闲时接收线程约每 3 秒醒来一次。它没有执行网络扫描，但不满足严格的零周期唤醒目标。本批仅增加测试，未擅自修改生产接收循环；必须作为后续低功耗/事件驱动专项审计项，评估 blocking receive + socket close/revoke 的确定性退出方案，并以真实停止/重建/路径代际测试证明不会损失恢复能力。
3. 未安装 APK；ZTE A2023BH、Note8、Redmi 4X、STA+AP/VPN/漫游及多设备发现/双向 ACK 真机测试仍待进行。

生产权威分支运行时代码未改，候选未合并，APK 未安装。
状态：`ZL-05B-10_UDP_PATH_SENDER_AND_ACK_RETURN_VERIFIED / ZL-05B-11_PRIMARY_LISTENER_RECEIVE_LOOP_AND_LEASE_REVOCATION_VERIFIED / CI_GREEN / TWO_SERVICE_INSTANCE_AND_DEVICE_INTEROP_PENDING / IDLE_WAKEUP_AUDIT_OPEN`。



## 24. ZL-05B-12：空闲 Listener 阻塞接收与双 TrackingService 双向持久化会话（2026-12-23）

本节更新并**取代**§3.82/§35/§23/GOV-2026-12-23-17 中“主 Listener 仍每 3 秒醒来”及“两个 Service 实例尚未验证”的旧状态。旧结论对应 ZL-05B-10/11 的旧候选 HEAD `2c69e78c01cb677c6e31a8750e1d5b9f4161647e`，不得继续作为当前状态引用。

**最终候选基线**
- Repo：`shua00/rebackmyphone3`
- Branch：`test/zl04-target-admission-20261223`
- Final HEAD：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`
- 相对 ZL-05B-9/ZL-05B-10/11 基线只改 3 个文件：生产 `TrackingService.java`（18 additions / 14 deletions）、`TrackingServicePrimaryListenerUdpLoopIntegrationTest.java`（+40）、新增 `TrackingServiceTwoInstanceUdpSessionIntegrationTest.java`（458 lines）。没有修改协议认证、Path/Lease/ACK gate、Outbox/Inbox schema 或 Python 服务。
- 生产权威分支本次仍仅更新文档；候选未合并，APK 未安装。

### A. 关闭空闲 Listener 周期唤醒

生产候选 `TrackingService` 主 UDP Listener：
- 删除 `rescueSocket.setSoTimeout(3000)` 和 `SocketTimeoutException` 后立即 `continue` 的轮询分支；空闲 receive worker 现在停在阻塞式 `DatagramSocket.receive()`，不按固定间隔醒来检查。
- 真实资源退役顺序仍是先通过 Path Write Gate 撤销精确 Listener Lease/Owner，再关闭它拥有的 socket；socket close 唤醒阻塞 receive，进入原有 catch/finally 清理。
- 新增 `SocketException` 分支：若 Service 已销毁或 Listener 已请求停止，按正常生命周期唤醒处理，不计入失败退避；若 socket 在有效 Listener 生命周期内意外关闭，仍记录失败并进入既有恢复预算。
- Path 代际/主路径变更仍经 `refreshLanChatListenerPathPlan()` → `requestRescueListenerRestart()` 退役旧 socket；Service 销毁经 `closeLanChatIngressSocket()` 关闭 socket，并对 owned receive worker 做有界 join。没有引入新 timer、poller 或扫描。

动态测试 `idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`：
- 对生产 Listener socket 断言 `getSoTimeout()==0`；空闲等待 350ms 后同一 worker 仍存活且 socket 未关闭。
- 调用生产 `requestRescueListenerRestart()` 后，旧阻塞 worker 必须在 3 秒内退出；新 socket、新 worker、新 Lease 必须发布且 Lease current；新 socket 同样 `SO_TIMEOUT=0`。
- 本测试直接动态证明 idle blocking + restart wakeup；path-change 与 Service-destroy 的关闭调用链另经源码复核，尚未以真机/OEM 组合替代现场验证。

### B. 两个独立 TrackingService 的双向 UDP / Inbox / Outbox 闭环

新增 `TrackingServiceTwoInstanceUdpSessionIntegrationTest.twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession`：
- 两个独立 `TrackingService` 实例，各自独立 peer identity preferences 和独立 SQLite database file；测试断言两份 DB path 不同。
- A→B：A 使用生产 `LanChatPathDatagramSender` + Path-Gated `LanChatDispatchContext` 发出 authenticated v2 `chat.message`；B 的真实主 Listener UDP/8888 receive loop 接收、认证并提交自己的 Inbox；只有持久化成功后才发 `chat.ack`。A 的独立 UDP/8887 ingress socket 实际收到 ACK，进入 A 的生产 authenticated packet handler / ACK receipt / ACK worker / `LanChatStore.acknowledge()`，确认 A Outbox recipient acked、all-targets-acked/delivered。
- B→A：反向使用 B 的生产 Path-Gated sender 发消息；A 的独立 UDP/8887 socket 实际收包并进入 A 的生产 authenticated packet handler，提交 A 自己的 Inbox 后发 ACK；B 的真实 UDP/8888 主 Listener receive loop 接收 ACK 并持久化确认 B Outbox delivered。
- 两个方向均断言接收方 Inbox 记录存在、发送方 recipient target acked、Outbox delivered；ACK 不会先于 Inbox durable commit。

**必须保留的测试边界：**这是两个独立 Service 对象、两份身份/SQLite 状态和双向真实 UDP socket 数据报的完整会话验证；其中一个 Service 使用生产主 Listener receive loop，另一个 Service 的 ingress 是测试持有的 UDP/8887 socket，再调用该 Service 的生产 authenticated packet handler。由于单 JVM 中两个主 Listener 不能独占同一个 UDP/8888，本测试不声称两个生产主 Listener worker 同时运行，也不等同于两个独立 Android 进程、两台物理手机或 Android↔Rescue2 实机互操作。它比单 Service + 裸 peer socket 更强，但物理设备验证仍不可省略。

### CI 最终证据
- Actions Run #4228，ID `51243691554`，最终 commit 与候选 HEAD 一致，状态 `success`，8/8 jobs 全部终态成功。
- Python：616 tests（1 skipped）；Windows Socket Binding：14 tests（1 skipped，为 Windows 环境下的 Linux SO_BINDTODEVICE smoke test 按预期跳过）；Windows / Ubuntu three-node simulator：各 57 tests；Windows / Ubuntu Rescue2 diagnostic reference model：各 15 tests。
- Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功；Build job 终态 success，测试任务不是 UP-TO-DATE。
- Artifact `app-diagnostic-and-slim-apks` ID `17626345098`，834,627 bytes；GitHub artifact ZIP SHA-256：`271700830bc5c509d10ad3b3620eea2ae8b8b93e7220a644d66b513c957b8143`。
- [最终 Actions Run](https://github.com/shua00/rebackmyphone3/actions/runs/51243691554)

**失败与修复历史（保留，不隐藏）：**
- #4221–#4225 暴露阻塞 receive 修改时内部 try/catch 结构未完整调整，导致 Java 编译失败；修复为让 `receive()` 的 SocketException 直接进入 Listener 外层生命周期 catch，未通过跳过测试绕过。
- #4226 生产 Java 编译通过，但 Android test compile 发现双 Service 测试缺少无参反射 helper；已补齐。
- #4228 是包含最终候选 HEAD 的完整绿色验收轮，8/8 全绿。早期失败 run 是中间提交证据，不改变最终 run 的成功结论。

**仍待真机/跨进程验证：**
1. ZTE A2023BH、Note8、Redmi 4X 上的 Android↔Android 双向收发/ACK、STA/AP/VPN/热点/STA+AP/漫游和断网恢复。
2. 两个独立 Android 进程或两台物理设备同时运行各自生产 Listener 的现场互操作。
3. Android↔Rescue2 实机互操作、长消息/分片在物理网络中的完整闭环。
4. 本批没有安装 APK，也没有把 CI socket 环境结果描述为电量/CPU 实测。

状态：`ZL-05B-12_BLOCKING_IDLE_RECEIVE_AND_SOCKET_CLOSE_WAKEUP_VERIFIED / TWO_TRACKINGSERVICE_BIDIRECTIONAL_DURABLE_UDP_SESSION_VERIFIED_WITH_ONE_PRODUCTION_PRIMARY_LISTENER / CI_GREEN / PHYSICAL_DEVICE_AND_CROSS_PROCESS_INTEROP_PENDING`。


## 25. ZL-05B-12 修复验收与经验复盘（2026-12-23）

正式评价卡：`docs/repair-reviews/ZL-05B-12_ACCEPTANCE_REVIEW.md`。

**结论：**根因确认、候选代码修复、E2 Listener 动态验证、E3 双 Service 同进程真实 UDP 会话及最终 CI 均通过；跨进程/实体设备验证仍为 `INSUFFICIENT_EVIDENCE`，不能关闭为完整现场问题。

**成本复核：**相对基线 `2c69e78c01cb677c6e31a8750e1d5b9f4161647e`，仅 3 个文件变化：生产 `TrackingService.java` +18/-14；既有 Listener 测试 +40；新增双 Service 测试 +458。无新增生产线程、定时器、轮询、扫描、依赖、协议或数据库字段。CPU/调度/能耗实测未做。

**回归能力复核：**Listener 测试的 `SO_TIMEOUT == 0` 断言可直接使旧 3000ms timeout 实现失败；本次以基线源码对照确认该反例，未实际 checkout 旧 SHA 实跑。350ms 空闲窗口本身短于旧超时，不能单独作为旧版本失败证明。

**漏检复盘：**此前审计没有把“空闲期无业务价值的周期唤醒”作为独立资源审计维度。后续必须搜索 `setSoTimeout`、`SocketTimeoutException`、timeout 后 continue、周期 timer/扫描，并追踪其业务目的、资源撤销与关闭唤醒路径。复用既有 `DR-DF-001`、`FP-DF-001`、`TP-DF-001`，不重复建知识条目。

**最终证据：**候选 SHA `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；Actions #4228 / `51243691554`，8/8 jobs success。该证据不提升 E2/E3 测试层级。候选未合并、APK 未安装、未进行真机操作。


## 26. ZL-03 资源准入与消息构建成本审计（2026-12-23）

正式审计记录：`docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md`。

**固定基线纠偏：**本次读取生产权威分支 `feature/lan-p2p-v2-only` HEAD 为 `bf6181227002d7939b2ec3bc038a0cec92a5489c`。§7.4 原记载的 `07d473...` 是较早历史快照，不再作为本批基线。

**生产源码结论：**
1. 单参数 UI 入队前仍调用完整 `buildAuthenticatedLanChatFragmentPackets()` 做校验；短消息也执行 split/SHA-256/Base64/认证 JSON/HMAC，结果丢弃，真实发送再构建。
2. `transmitLocalUdpMessage()` 对所有未 ACK 固定目标预构建短包/完整分片，再进入路由/端点和事务性 `markAttempt()` 最终门禁；无路由、未到重试时间、已耗尽预算目标可先承担昂贵构建。
3. fragment ACK-window continuation 再次构建整条消息全部分片，然后只发送当前窗口；现场 378 片、143 次 continuation 对应约 54,054 片重复构建记录。
4. Outbox 以消息级 `minimumAttempts` + `hasUnattemptedRouteTargets` 计算 wake delay；单个未尝试目标可把整条 Outbox 的唤醒拉到 5s 探测上限。候选尚未完成逐目标 nextEligibleAt 调度。
5. FileLogger 每条 INFO/WARN/ERROR 独立打开/append/flush/close，并调用目录清理；12/21 的 132,422 条 CHAT 行对应约同量级的写任务和目录清理检查（源码结构推算，非系统调用跟踪）。

**既有候选复核：**`test/zl04-target-admission-20261223` HEAD `14f3dd92d99b4b6301adcab68182b6971db0b6a9` 有低成本 validator 和逐目标构建准入原型，且有候选 CI #4228；但与当前生产 HEAD merge-base 为 `6d480106...`，ahead 96 / behind 114。准入测试主要验证 helper，没有通过真实 TrackingService 混合目标路径精确断言生产 builder/HMAC 次数、Outbox wake 和实际 UDP；故不验收为生产修复，不直接合并。

**测试方案已冻结：**先做低成本入队校验 + 逐目标准入；必须有真实 TrackingService 红灯反例、短/长混合目标构建计数、ACK/预算/冷却/恢复竞态、最终 Path/Lease 门禁和 Path A→B 真实发送。之后分别处理逐目标 Outbox 调度、ACK-window 重复构建/缓存、FileLogger I/O；不得一次性大改，不降日志级别、不删日志。

**边界：**本批只读审计和文档记录；未修改 runtime/tests/workflow/schema/build，未创建分支/PR、未合并、未构建/安装 APK、未执行真机测试；本批没有新 CI。CPU/电量与“系统安全服务耗电过快”因果关系仍为 NOT_MEASURED / UNVERIFIED。

状态：`ZL-03_SOURCE_AUDIT_COMPLETE / CANDIDATE_PROTOTYPE_PRESENT_NOT_ACCEPTED / TEST_PLAN_FROZEN / PRODUCTION_FIX_PENDING`。


## 27. ZL-03 Batch A 候选修复验收（2026-12-23）

- **状态：** Batch A candidate verified；生产 runtime merge pending。最终候选 `test/zl03-batch-a-20261223` HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`。
- **修复范围：** UI 入队低成本 UTF-8/body + worst-case UDP envelope 校验；逐目标 Route/ACK/budget/retry admission；builder 只为 admitted targets 执行；ACK wait set 只含成功构建目标。
- **负向对照：** 旧 TrackingService 运行 #4267，524 个 Android tests 中 3 个目标测试预期失败，证明旧版无资格预构建与 UI fragment preflight 可被测试捕获。
- **最终 CI：** #4273 / `51261595705`，8/8 jobs success；Python 614 tests（1 skipped）；Windows Socket Binding 14（1 skipped）；Windows/Ubuntu three-node 各57；Windows/Ubuntu Rescue2 各15；Android unit tests/debug/release build success。Artifact `17632892745`，835,315 bytes。
- **证据等级：** 同进程真实 UDP E3；ACK/SQLite final gate E2。没有 E4/E5、真机、CPU/电量测量。
- **成本：** 16 files，+1,254/-137；生产 Java +405/-114，测试 +848/-23，workflow +1。无 DB schema、协议 wire fields、依赖、线程/timer/scanner。
- **后续：** Batch B Outbox 调度、Batch C ACK-window 重建/缓存、Batch D FileLogger I/O；各批独立验收。详见 `docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。

## 28. ZL-03 Batch B Outbox wake 调度候选验证（2026-12-23）

- **状态：** Batch B candidate verified；production runtime merge pending。候选 test/zl03-batch-b-20261223 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220，基于 Batch A 候选 bd45f12aa40428142f24af1d430aad684cda1dbb。
- **根因：** 原消息级 wake 将不同目标的 retry deadline 折叠为 minimumAttempts，并让单个无路由目标触发5秒全局探测；即时恢复事件也可能留下旧 timer。
- **修复：** 每目标按 lastAttemptAt + retryDelay；无路由 peer 由事件优先，60秒低频 fallback 兜住首次 peer.ack 丢失；一个拥有明确 deadline 的 timer 可被更早 deadline 替换，立即 retry 取消旧 timer，generation 防止 stale callback；每个 peer 的 route lookup 在一次计划中只做一次。
- **完整 CI：** #4284 / 51275824332，8/8 jobs success；Python 615（1 skipped）、Windows Socket Binding 14（1 skipped）、三节点模拟器 Windows/Ubuntu 各57、Rescue2 模型各15；Android unit/debug/release build success。Artifact 17638971267（838,129 bytes）。
- **代码成本（相对 Batch A 候选）：** 7 files，+292/-48；生产 Java +184/-33；测试 +108/-15。无 DB schema、协议字段、依赖、新线程。
- **证据边界：** E2 planner/虚拟时间策略测试、源码契约与 CI；没有 Android Service 真实 timer 可控时钟集成测试、真机、独立进程、CPU/能耗证据。60秒是策略值，不是实测节能数据。
- **未做事项：** 未合并、未部署、未安装 APK、未操作设备。Batch C/D 仍待完成。验收卡：docs/repair-reviews/ZL-03_BATCH_B_ACCEPTANCE_REVIEW_20261223.md。

## 29. ZL-03 Batch C ACK-window 重复分片构建候选修复（2026-12-23）

- **状态：** candidate verified；production runtime merge pending。候选 test/zl03-batch-c-20261223 HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434，基于Batch B候选 bacdec84dbf61071a044c6dcdbada4ec2dd6d220。
- **根因：** 每次有效 fragment ACK 触发advanceLanChatFragmentWindow()，完整调用分片builder，重新split全文、SHA-256、Base64、构造全部target-specific认证JSON/HMAC；之后只读ACK bitmap并发送当前8片窗口/最终completion probe。
- **修复：** 新增 LanChatFragmentPacketCache，统一包装现有authenticated fragment builder。按messageId×peerId缓存完整目标专属包集合；命中需同时匹配sender、recipient、messageId、body和createdAtMs。不同peer不共享包字节。
- **边界：** 8 entries、4MiB估算保留内存、30min TTL、LRU；无定时器/后台清理线程；Service destroy清空；cache miss/expiry/eviction/process restart安全重建。Outbox与ACK bitmap仍是持久化事实来源。
- **最终CI：** #4288 / 51280081514，8/8 jobs success；Python615（1 skipped）、Windows Socket Binding14（1 skipped）、三节点模拟器各57、Rescue2模型各15；Android testDebugUnitTest、assembleDebug、assembleRelease slim success。Artifact17638734583（842,497 bytes）。
- **成本：** 相对Batch B候选5 files，+292/-4；生产Java+143/-2；测试/契约+149/-2。无DB schema、协议字段、依赖、新线程或定时器。
- **证据限制：** helper/cache单测；真实TrackingService packet builder与HMAC decode集成测试；Python源码契约；完整CI。未做真实ACK ingress→continuation→UDP的E3端到端重复ACK测试、E4/E5、真机、CPU/能耗测量。既有378片/143次continuation可推导缓存命中时避免约54,054片重复生成，但不是本轮测量值。
- **未做事项：** 未合并、未部署、未安装APK。Batch D FileLogger I/O待做。验收卡 docs/repair-reviews/ZL-03_BATCH_C_ACCEPTANCE_REVIEW_20261223.md。

## 30. ZL-03 Batch D FileLogger逐行I/O放大候选修复（2026-12-23）

- **状态：** candidate verified；production runtime merge pending。候选 `test/zl03-batch-d-20261223` HEAD `41af6b6f623171ed8ae487c341f566802aff999b`；生产基线 `bd3ff1653e36e8661e55796d92b4b9e4df7754b5`。
- **根因：** 每次FileLogger.log()提交一个executor任务；每条记录独立FileWriter open/append/flush/close，并在每条写入后扫描archive目录。12/21日志有132,422条CHAT行；这是源码路径的I/O放大计数上界，不是磁盘syscall实测。
- **修复：** 100ms一次性coalescing；复用原有单writer线程；FIFO queue批量写入，最多64 records/约64KiB估算保留内存；writer线程编码UTF-8；正常批次一次open/flush/close。
- **资源上限：** pending queue最多2048条或1MiB估算保留内存；溢出drop-oldest并在文件恢复写入时输出计数marker；Logcat与50条memory snapshot仍即时接收每条调用。
- **清理：** 每进程首次成功batch清理，之后至少间隔24h；无后台timer；重启后下一次成功写入重新检查。
- **语义保留：** 5MiB文件预算、跨天归档、唯一归档名、7天保留、归档失败保留源文件、INFO/WARN/ERROR持久化、DEBUG仅Logcat。
- **CI：**  #4298 / 51289131055，8/8 jobs success；Python613/1 skipped；Windows Socket Binding14/1 skipped；三节点Win/Ubuntu各57；Rescue2 Win/Ubuntu各15；Android unit/debug/slim release success。Artifact17643604350，833,346 bytes。
- **成本：** 4 files，+504/-63；生产Java+289/-60；测试+214/-2；workflow+1。测试额外修复DiagnosticExecutor failure-code测试的worker-slot时序隔离。
- **证据限制：** 文件系统E2 batch writer/queue order/rotation/retention tests与CI；没有设备真实open/flush/scan计数、CPU、能耗、过载频率或E4/E5。100ms缓冲和队列overflow行为是明确折衷，见验收卡。
- **未做：** 未合并、未部署、未安装APK。下一步A-D跨批次集成评审，不直接关闭ZL-03。
- 验收：`docs/repair-reviews/ZL-03_BATCH_D_ACCEPTANCE_REVIEW_20261223.md`。


## ZL-03 A–D 跨批次集成状态（2026-12-23）

- A/B/C 为累计候选，D 为独立 FileLogger候选；已按基线/merge-base/文件重叠审计后组装为 `integration/zl03-a-d-20261223`。
- 集成HEAD：`5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`；CI #4299 8/8；23 files，+2,340/-250。
- 已覆盖A逐目标构建准入、B Outbox wake planning、C fragment packet cache、D bounded async FileLogger。
- 状态为集成候选CI通过，不代表真机E4/E5、现场性能、CPU/能耗或生产合并已完成。
- 详细证据：`docs/repair-reviews/ZL-03_A-D_INTEGRATION_ACCEPTANCE_20261223.md`。
