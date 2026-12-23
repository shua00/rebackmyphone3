# 缺陷模式索引（Failure Patterns）

> 用途：登记已确认、可复现的缺陷模式。条目状态与证据等级必须如实填写；本索引不替代问题台账和专题报告。

## FP-DF-001 — 空闲 UDP Listener 使用固定超时周期唤醒

- **类别/状态：** Failure Pattern / CONFIRMED（来源项目内验证）
- **来源项目：** Device Finder；来源修复候选 SHA：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`
- **触发条件：** UDP Listener 通过固定 `SO_TIMEOUT` 周期性结束 `receive()`，再以 timeout/continue 方式检查状态；在无数据、无路径变化的空闲期间仍重复唤醒。
- **问题机制：** 将资源生命周期/路径变化检测放进周期轮询，而不是由明确的撤销与 socket 关闭事件唤醒阻塞接收线程。它增加无有效工作时的调度与唤醒；本案例没有设备侧 CPU/能耗测量，不能量化实际电量影响。
- **已验证修复机制：** 空闲时阻塞在 `DatagramSocket.receive()`；Listener Lease/Owner 由路径写门撤销，关闭对应 socket 唤醒阻塞 worker；主动退役不应误记为故障，意外关闭仍走既有恢复预算。
- **回归测试：** `TrackingServicePrimaryListenerUdpLoopIntegrationTest.idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`。
- **证据：** E2 动态测试；CI Run #4228（8/8 jobs success），tested SHA 同上。详见 [Actions #4228](https://github.com/shua00/rebackmyphone3/actions/runs/51243691554)。
- **审计漏检教训：** 只确认 Listener 能启动、能接收和能重启，不足以证明空闲资源行为正确；必须单独检查空闲等待方式、唤醒来源、关闭路径和线程退出。此项是对本次问题的复盘结论，不推断此前每轮审计的具体遗漏过程。
- **适用范围：** 事件驱动的 socket/worker 生命周期设计；迁移到其他平台时需映射其取消/关闭语义。
- **限制：** E2 证明本测试组件生命周期中的阻塞与 socket-close 唤醒；不证明 OEM 后台策略、Path-change/Service-destroy 的所有现场组合，也不证明零 CPU/零能耗。
- **关联：** `DESIGN_RULES.md#DR-DF-001`；`TEST_PATTERNS.md#TP-DF-001`；`REJECTED_APPROACHES.md#RA-DF-001`。
- **复核状态：** Device Finder 内 CONFIRMED；跨项目采用/独立验证尚无证据。


## FP-DF-002 — 目标准入前重复构建认证消息包

- **类别/状态：** Failure Pattern / CONFIRMED（Device Finder 生产源码因果链与现场日志相互支持；生产修复尚未验收）
- **来源项目/模块：** Device Finder；Android LAN P2P / Outbox / TrackingService / FileLogger。
- **触发条件：** 入队校验调用完整分片包 builder；发送入口对所有未 ACK 目标预构建，再检查可用 Route/Endpoint、ACK、retry cooldown 和发送预算；fragment ACK continuation 每次重新构建完整分片集合。
- **问题机制：** 将 UTF-8 split、SHA-256、Base64、JSON 和 HMAC 等昂贵工作放在资格判断之前，或在只发送一个 ACK 窗口时重新构建未发送的全部分片。无资格目标仍承担构建成本；短消息也可能走完整分片校验路径。
- **现场证据：** 12/21 目标长消息 113,186 字符、每次 378 片；当日 43,997 次 FRAGMENT_BUILD_COMPLETED，其中 43,970 次 target-prebuild、27 次 ACK-window continuation；8,741 次入口快照中 99.43% 为 5 个待 ACK 目标仅 1 个有可用端点，另有 50 次五个目标均无端点。143 次 continuation 约对应 54,054 片重建。
- **源码证据：** 生产基线 feature/lan-p2p-v2-only HEAD bf6181227002d7939b2ec3bc038a0cec92a5489c；TrackingService.java Blob b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03；LanP2pFragments.java Blob 1efd22269dc3bb019c96a884e528949080e5411b。正式审计：docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md。
- **影响边界：** 构建记录/墙钟耗时证明重复工作，不等于成功 UDP 发送数、CPU 时间或电量；Android 系统安全服务耗电告警因果仍未证实。
- **适用范围：** 消息序列化、压缩、加密/签名、数据库物化、文件生成等昂贵操作；必须先判断操作对象是否具备真实执行资格。
- **修复状态：** Batch A 候选实现已通过旧版红灯对照（#4267）和最终绿色 CI（#4273），包括真实 TrackingService E3 路径。生产权威分支尚未合并/未修改 runtime；因此生产修复仍 pending。Batch A 只解决低成本入队校验和逐目标准入；Outbox 唤醒、ACK-window 重建/缓存、FileLogger I/O 分别留给 Batch B/C/D。
- **关联：** DESIGN_RULES.md#DR-DF-003；TEST_PATTERNS.md#TP-DF-003；REJECTED_APPROACHES.md#RA-DF-002。
- **跨项目状态：** 来源项目内 CONFIRMED；GENERALIZED 为候选规则，尚无其他项目采用/独立验证。


### FP-DF-002 Batch A 验证补充（2026-12-23）

旧版 `TrackingService` 的真实负向对照 #4267 在 524 个 Android 单元测试中命中 3 个预期失败；最终候选 #4273 为 8/8 jobs success。候选的服务级测试覆盖短/长混合目标、入队前校验、ACK/预算/冷却准入、Path A→Path B UDP。证据与限制见 `docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。CPU/能耗仍 NOT_MEASURED；本条不代表生产分支已合并修复。

## FP-DF-003 — 消息级 Outbox 唤醒把单个无路由目标放大为全局周期工作

- **类别/状态：** Failure Pattern / PROJECT_CONFIRMED（生产基线源码可复核；候选修复通过 CI）。
- **症状：** 多个固定目标共享一个消息级 minimumAttempts/wake deadline；一个无路由目标也能使 Outbox 每5秒安排全局 retry wake。多个目标的真实 backoff、当前 route 可用性和 ACK 状态无法由单一最小 attempt 表达。
- **伴随风险：** 仅用 AtomicBoolean wakeScheduled 表示 timer 存在，不记录 deadline/future，无法在即时恢复事件到达时可靠取消较晚旧 timer；旧 timer 可能压住新的较早 deadline。
- **根因：** 把目标级状态压扁为消息级调度状态；缺少 timer ownership、deadline replacement 和 stale callback generation。
- **修复模式：** per-target nextEligibleAt；无路由事件优先并保留明确低频 lost-ACK fallback；一个有 owner 的 future/deadline；earlier deadline replace；immediate event cancel；generation guard；route lookup per-peer coalescing。
- **证据：** 原源码在 Batch A 候选基线 bd45f12aa40428142f24af1d430aad684cda1dbb；候选修复 bacdec84dbf61071a044c6dcdbada4ec2dd6d220；最终 CI #4284。详见 Batch B acceptance review。
- **限制：** 当前 E2 planner/virtual-time policy + source contract + CI；尚无真实 Android timer 可控调度集成、真机/CPU/能耗数据。60秒 fallback 仍会触发共享 Outbox batch，不能把它描述为完全 peer-scoped I/O。
- **关联：** DR-DF-005、TP-DF-005、RA-DF-003。

## FP-DF-004 — ACK-window只发送小窗口，却反复完整重建目标专属分片包

- **类别/状态：** Failure Pattern / PROJECT_CONFIRMED（生产基线源码与现场诊断记录确认；候选修复通过CI）。
- **症状：** 每次收到fragment ACK后，continuation重新对整条body执行split、SHA-256、Base64、JSON/HMAC，随后只发送当前8片窗口或completion probe。
- **影响：** continuation次数与整条消息分片数相乘，重复CPU、分配和认证编码成本；消息越长、窗口越多，放大越明显。
- **根因：** packet builder与window sender耦合；没有稳定消息身份下的目标专属packet reuse。
- **修复模式：** 以messageId×peerId缓存完整target-specific authenticated packet set；命中核验sender/recipient/message/body/createdAt；严格entry/byte/TTL/LRU上限；Service destroy清理；miss/expiry/eviction/restart安全重建。
- **证据：** 生产源码continuation路径；现场378片/143次完整重建记录；候选HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434；CI #4288。
- **限制：** 54,054片为历史记录推导，不是本轮缓存运行测量；未做真实ACK→UDP E3、真机、CPU/能耗。跨peer HMAC packet绝不能共享。
- **关联：** DR-DF-006、TP-DF-006、RA-DF-004。

## FP-DF-005 — 每条日志都独立flush并触发历史目录清理，放大高频日志I/O

- **状态：** PROJECT_CONFIRMED（生产FileLogger源码确认；候选修复CI通过）。
- **症状：** log()每条记录提交独立executor任务；每个任务打开文件、追加单行、flush、close并调用archive directory cleanup。
- **影响：** 上游日志频率被转换成大量文件open/flush/close和目录扫描；这不是日志生成根因，但会增加存储I/O和worker负载。
- **修复模式：** 单writer FIFO批处理；调用线程只做轻量入队；批次有条数/内存上限；清理按低频cadence；保留轮转/保留期限；过载显式marker。
- **证据：** 生产FileLogger旧源码逐记录写/清理路径；12/21 CHAT 132,422行；候选HEAD `41af6b6f623171ed8ae487c341f566802aff999b`；CI  #4298。
- **限制：** 132,422是日志行数，不是实测磁盘syscall数；未测设备I/O、CPU或能耗；bounded queue overflow会舍弃部分文件队列记录但保留Logcat和memory snapshot。
- **关联：** DR-DF-007、TP-DF-007、RA-DF-005。
