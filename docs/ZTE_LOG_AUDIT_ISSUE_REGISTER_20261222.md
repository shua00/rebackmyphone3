# ZTE 12/18–22 日志审计问题总台账

> 状态：`AUDIT_COMPLETE / FIX_NOT_STARTED / DEVICE_NOT_VERIFIED`  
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

当前生产权威分支 `feature/lan-p2p-v2-only` 的核对基线为 `9d2a27c068e888d2a39b80596b9c784640a17e1e`。它与上述审计候选不是同一个分支/提交；不得将候选 CI 结果写成生产代码或真机验证结果。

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

- 用户观察到 ZTE 单日日志约 27.60MB。
- 目前没有按模块、级别、事件类型计算日志字节占比，不能将 27.60MB 直接归因于分片、网络切换、定位循环或扫描中的任何单一模块。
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

## 6. 本台账当前状态

- 工作状态：`AUDIT_COMPLETE`（9 批只读源码审计结束）。
- 修复状态：`NOT_STARTED`（本专项 9 批没有修复提交）。
- 自动化验证状态：审计基线 Run #4029 成功，但它不是本轮修复 CI。
- 设备验证状态：`NOT_VERIFIED`（没有本轮修复后真机回归）。
- 主要未知：Note8 新定位系统原因、EBADF 触发、Rescue2 ValueError 具体原因及其长消息组装/final ACK、27.60MB/天日志模块字节分布。
- 下一项唯一主任务：不重复从头审计三服务接收链或重建 E2E harness。先核对 PR #16 诊断字段/测试与现场旧日志的可观测性差距；现有旧日志缺 message_id/index/reason_code，且 PR #16 尚未合并/部署，故不能直接从旧日志得到新诊断结果。若需采集新诊断日志，先单独提出候选验证/安装与设备授权计划；不合并 PR、不修改生产 runtime。
