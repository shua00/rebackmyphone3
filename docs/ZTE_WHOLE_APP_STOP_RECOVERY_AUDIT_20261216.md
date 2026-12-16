# ZTE 整包停止与生命周期恢复审计（2026-12-16）

## 结论摘要

本问题不能再归类为“息屏后 LAN Listener 不工作”。历史现场记录至少出现过一次明确的系统包停止序列：先冻结应用，随后出现 `stop com.example.devicefinder` 与 `am_uid_stopped`。但日志没有确定发起 stop 的具体系统组件/调用者，不能直接断言是电池策略、用户 Force-stop 或某个 ZTE 守护进程导致。

应用侧 INIT-01～04 只能改善 Android 允许进程运行之后的初始化恢复、状态诊断与 LAN Listener 重建；不能从应用内部解除 Package stopped，也不能保证系统在 stopped 状态下执行本应用的 Alarm、Job、Watchdog 或 Receiver。

## 现场证据时间线

### 2026-12-11：冻结后出现整包停止

历史文件：`zte_candidate_baseline.log`、`zte_full.log`（此前检索输出还提及 `zte_full.logfindstr.log`）。

- 约 01:53：出现 `DeviceFinder::WakeLock` 被移除及 `isToFrozen=true`。
- 约 01:56：LocationManagerService 相关日志显示应用进入冻结状态。
- PID 15769 在冻结后仍持续存在一段时间。
- 约 02:02：出现 `stop com.example.devicefinder` 与 `am_uid_stopped`。

这证明“冻结”和后续“包停止”是两个不同阶段；但日志没有确认 stop 的发起者或完整因果链。不能将其简化为单纯息屏，也不能把 ZTE 夜间策略写成已证实根因。

### 2026-12-12：另一轮启动成功，未见同类停止标记

设备：ZTE A2023BH，Android 11/API 30，MyOS 11.5.8_A2023BH_ZSS。构建：`20261211-1912-V2520`。

- 01:49:47，PID 15769 / 新 process session，初始化约 85ms。
- 02:44:23，PID 19945 / 新 process session，初始化约 82ms。
- 两轮均记录 UDP 8888 Listener bind、Job 10086 注册及定位/上报成功。
- 该轮日志没有找到 process-death、Service onDestroy、Package stop 或 `am_uid_stopped` 标记。

这说明启动路径可以成功，但不能证明整夜持续存活；也不能把这轮“没有停止标记”当作前一轮停止问题已解决。此前确认 INIT-01～04 候选未完成 ZTE 真机安装验收。

## 候选源码审计

本次读取分支：`test/lan-p2p-log3776-recovery-20261215`。

- `TrackingService.java` blob `4f25b57629561bf6ee83b027d75876af59ccb4ac`
- `TrackingServiceLifecycleTest.java` blob `878a06d27bcb903a0b1c365c25754bbf363f7b4e`
- `AndroidManifest.xml` blob `eadeba441aed3b44e4ea27eb069668064e064fb6`
- `KeepAliveJobService.java` blob `532c2219f9027a77e9a560a5369a7f19ac1122d7`
- `BootReceiver.java` blob `847b50fc3158cc90e46335b6600773dc3fb77f83`

### 已具备的 INIT 能力

1. **阶段持久化**：TrackingService 按阶段写入 SharedPreferences；记录 stage、outcome、failure、更新时间和 Service instance。后台阶段转换使用 commit；不进行周期性磁盘轮询。
2. **旧实例隔离**：新的 Service instance 成为 startup-state owner；旧实例晚到的 worker 不得覆盖新实例状态。
3. **失败重试**：FAILED、INTERRUPTED、ABORTED 且 worker 已退出、Service 未销毁时，允许重新执行完整 startup worker。
4. **READY 部分门禁**：READY 前要求前台服务提升成功，且 default-network 与 Wi-Fi NetworkCallback 均已注册。
5. **Listener 健康检查**：不只看 `isListeningForRescue`；还核对 Listener instance、Socket bound/open、receive thread alive、当前 Lease 与 Path Generation。selfHeal 在存在有效 LAN Path 且 Listener 不健康时请求重建。
6. **Job/Boot 入口**：KeepAliveJobService 每 15 分钟调度持久化 Job；Job 启动请求 TrackingService。BootReceiver 在开机广播时请求启动 TrackingService，启动失败时尝试调度 Job。

### 仍存在的关键边界

- **INIT-04 的 READY 闭环尚不完整**：startup worker 在 `LAN_PATH_AND_LISTENER` 阶段调用 `triggerRescueListener()`，但 Listener 启动是异步的；随后 READY gate 只硬性检查前台服务和两个 NetworkCallback，没有等待有效 LAN Path 对应的 Socket/Lease/Generation 真正 ready。因此 Service READY 不等于 LAN Listener READY。
- **Job 唤醒不是完整初始化**：Job/Alarm/无障碍入口主要提交 Service 并触发 selfHeal。只有 startup 尚未 READY 且上一次初始化已 FAILED/INTERRUPTED/ABORTED 时，才会重跑完整 startup worker；READY 后丢失的其他子系统由 selfHeal 的有限检查负责，不等于重新执行完整初始化。
- **15 分钟 Job 不是实时保活保证**：调度间隔受系统策略影响；`onStopJob()` 返回 false，不请求系统重试。
- **Package stopped 不可由应用自救**：包进入 stopped 状态后，应用自身 Job/Alarm/Watchdog/普通广播不能作为可靠的自恢复保证。必须区分“进程被杀但包仍可启动”和“包被系统/用户置为 stopped”；后者需要用户或具备系统权限的外部管理动作解除状态。
- Manifest 中的 `stopWithTask=false`、前台服务、开机 Receiver、忽略电池优化请求、WakeLock 等均不是 OEM 强制冻结/包停止的豁免证明。

## 下一批建议与验收边界

### 批次 A：补齐 INIT-04，不混入 P2P 路由策略

- 将 Core Service READY 与 LAN Listener READY 分开表达。
- 若当前完整 Path Plan 没有可用 LAN Path，Core Service 可以 READY，LAN 状态标记为 unavailable/waiting，不应因无 Wi-Fi 而卡死全局初始化。
- 若存在有效 primary LAN Path，则必须等到实际 Socket、receive thread、Lease、Path Generation 匹配后才发布 LAN Listener READY。
- Listener ready/failed/retired 事件驱动更新状态，不增加高频轮询。
- 新增服务级回归：有效 Path 下 READY 不得早于 Listener Lease；无 LAN Path 时不误判全局失败；Listener bind 失败后由真实生产事件恢复 READY；Service destroy 后旧 Listener 不得发布 READY。
- 运行完整 Android 单测与全套 CI，所有 Jobs 结束后再结批。

### 批次 B：ZTE 现场归因

下一次复现必须同时采集 Android 系统日志与应用诊断包，并保留以下判别点：

- `SERVICE_CREATE`、`SERVICE_START`、`SERVICE_DESTROY`、PID、processSession、serviceInstance。
- `isToFrozen`、WakeLock 移除、LocationManagerService 冻结/解冻。
- `stop com.example.devicefinder`、`am_uid_stopped` 及其前后系统日志上下文。
- Job 10086 的调度、触发、取消与执行结果；Boot/Alarm/Accessibility 唤醒入口。
- 用户/ADB/系统设置是否显式 Force-stop、撤销无障碍或修改后台运行权限。

没有 caller / 前后文证据前，不对停止发起者作归因。

## 本审计不代表

- 不代表 ZTE 整包停止根因已解决。
- 不代表 INIT-01～04 已通过 ZTE 真机验收。
- 不代表 CI 可替代息屏静置与系统级日志验收。
- 不授权修改生产分支、安装 APK、变更 ZTE 系统设置或合并 PR。
- 不增加高频心跳、盲目延长 ACK/TTL 或改变 LAN P2P 发现策略。


## 2026-12-16 INIT-04 实施记录

已在独立候选 PR [#11](https://github.com/shua00/rebackmyphone3/pull/11) 实施 Core READY 与 LAN Listener READY 分离：

- LAN Listener 状态持久化：`UNKNOWN`、`UNAVAILABLE_NO_PATH`、`STARTING`、`READY`、`FAILED`、`DESTROYED`。
- LAN READY 仅由真实 receive loop 在 Socket、线程、当前 Path Lease/Generation 校验通过并完成 `markIngressReady()) 后发布。
- 完整空 Path Plan 标记为 `UNAVAILABLE_NO_PATH`，不阻塞 Core Service READY。
- 旧 Listener 的迟到失败/退休事件不能覆盖替代路径状态。
- 不新增高频轮询、线程或网络探测。

实现细节与回归边界见 [INIT04_CORE_AND_LAN_READY_SEPARATION_20261216.md](INIT04_CORE_AND_LAN_READY_SEPARATION_20261216.md)。

PR #11 仍未合并，且当前无法从 GitHub workflow/status 查询确认对应完整 CI Run；因此本记录只标记为代码候选已实现，不标记 CI 验收完成或 ZTE 真机验收完成。
