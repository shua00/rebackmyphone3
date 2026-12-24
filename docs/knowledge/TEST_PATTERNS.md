# 测试模式索引（Test Patterns）

> 用途：登记可复用测试结构、断言和证据边界。具体测试代码仍以源码仓库中的测试文件为准。

## TP-DF-001 — 空闲阻塞 Listener 与关闭唤醒回归

- **类别/状态：** Test Pattern / CONFIRMED（Device Finder E2）
- **目标：** 防止 UDP Listener 回归为固定超时轮询，并验证关闭资源可唤醒阻塞 worker。
- **来源测试：** `app/src/test/java/com/example/devicefinder/TrackingServicePrimaryListenerUdpLoopIntegrationTest.java` — `idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`
- **核心步骤/断言：**
  1. 启动生产 Listener 生命周期并取得其 socket/worker。
  2. 断言 socket `SO_TIMEOUT == 0`。
  3. 空闲观察窗口内 worker 仍存活且 socket 未被关闭。
  4. 通过生产 restart/retire 路径撤销 Listener 并关闭旧 socket。
  5. 有界等待旧 worker 退出；确认新 socket、worker 和当前 Lease 发布。
  6. 确认新 Listener 仍无固定 receive timeout。
- **证据：** E2；候选 SHA `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；CI [#4228](https://github.com/shua00/rebackmyphone3/actions/runs/51243691554)，8/8 success。
- **不证明：** CPU/能耗数值；所有 path-change/Service-destroy/OEM 组合；多设备真实网络行为。
- **复用注意：** 空闲观察窗口应足以暴露原轮询间隔；不要仅断言线程最终退出，应同时断言无 timeout、空闲时不自行退出、关闭后有界退出。
- **关联：** `FP-DF-001`、`DR-DF-001`。

## TP-DF-002 — 两个 Service 对象的双向真实 UDP 与持久 ACK 会话

- **类别/状态：** Test Pattern / CONFIRMED（Device Finder E3）
- **目标：** 验证两个独立 Service 状态域间双向真实 UDP 数据报、接收端 durable Inbox、ACK 和发送端 Outbox 最终状态。
- **来源测试：** `app/src/test/java/com/example/devicefinder/TrackingServiceTwoInstanceUdpSessionIntegrationTest.java` — `twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession`
- **核心步骤/断言：**
  1. 建立两个独立 TrackingService 对象，各用独立身份偏好和 SQLite DB 文件，并断言 DB 路径不同。
  2. 两个方向分别经生产 Path-Gated datagram sender 发送 authenticated v2 消息。
  3. 接收端实际收到 UDP 数据报并走被覆盖的生产认证/处理链。
  4. 接收端先提交 durable Inbox，再发送 ACK。
  5. 发送端实际收到 ACK，走 authenticated handler/receipt/ACK worker/Store acknowledge 路径。
  6. 每个方向分别断言接收 Inbox 存在、发送 recipient target acked、Outbox delivered。
- **关键测试 seam：** 单 JVM 的 UDP/8888 端口限制下，其中一个 Service 的 ingress 使用测试持有的 UDP/8887 socket，再调用生产 authenticated packet handler。报告必须保留此限制。
- **证据：** E3（同进程真实 I/O）；候选 SHA `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；CI [#4228](https://github.com/shua00/rebackmyphone3/actions/runs/51243691554)，8/8 success。
- **不证明：** 独立 OS 进程（E4）、实体设备/真实 RF（E5）、Android↔Android 或 Android↔Rescue2 实机互操作。
- **复用注意：** 测试名含 TwoInstance 不足以证明 process independence；需显式记录每一端点和 seam。不能以 ACK 成功代替 Inbox durable commit 断言。
- **关联：** `DR-DF-002`。

## 证据复用规则

- 证据只对上述 tested SHA 生效；生产代码/测试代码变化后，按影响范围重跑。
- CI 全绿不提升 E2/E3 的测试层级；测试层级由真实拓扑和实际生产路径决定。
- 具体设备/OEM/现场兼容性应登记在 `FIELD_COMPATIBILITY.md`，不得从本索引推断。


## TP-DF-003 — 真实服务路径的昂贵工作准入计数与旧实现红灯

- **类别/状态：** Test Pattern / PROJECT_VALIDATED（Device Finder Batch A，E3；候选验证完成，生产未合并）
- **目的：** 证明不具备资格的目标在真实服务路径中不会触发昂贵构建，而不是只证明独立 helper 返回了正确集合。
- **被测路径：** 单参数 UI 入队 → 低成本消息校验 → durable Outbox/固定目标 → TrackingService.transmitLocalUdpMessage() → 路由/目标准入 → 实际短包/分片认证 builder → 最终 markAttempt() / Path-Gated UDP dispatch。
- **确定性计数：** validator calls、fragment split、fragment objects、authenticated JSON/HMAC encode、per-target packet builds、markAttempt transaction、UDP datagrams；另记录 Outbox wake/scan 和 route lookup。
- **核心矩阵：** 短/长消息；1 个可达 + 多个无路由；已 ACK；预算耗尽；retry 未到期/刚到期；ACK 在预检前后到达；Route/Lease 在预检后撤销；Peer/Path 恢复；健康目标与离线目标混合。
- **硬断言：** 无路由、已 ACK、预算耗尽、未到期目标的 build/HMAC/markAttempt/UDP 计数为 0；健康目标仍独立完成；恢复事件只重新准入对应目标；最终门禁拒绝预检后失效的资源。
- **旧版反例：** 已完成旧版 TrackingService 负向对照：临时旧实现运行 #4267，524 个 Android 测试中上述三个服务级测试按预期失败；修复候选最终 #4273 8/8 jobs 成功。旧版只加三处计数钩子，旧的预构建/目标循环逻辑不变。
- **证据要求：** 记录精确测试 SHA、CI Run、测试拓扑和注入 seam；CI 操作计数与设备 CPU/能耗分开报告。
- **关联：** FP-DF-002、DR-DF-003。正式测试冻结见 docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md。
- **状态边界：** PROJECT_VALIDATED（Device Finder Batch A，E3）；跨进程/真机仍未验证，CPU/能耗未测。候选未合并生产。


## TP-DF-004 — ACK 在构建准入回调之后、attempt reservation 之前到达

- **类别/状态：** Test Pattern / PROJECT_VALIDATED（E2 SQLite transaction test）。
- **目的：** 证明目标准入/构建回调不能授予发送权。ACK 若在 builder callback 执行后、事务性 `markAttempt()` 前提交，必须阻止新 dispatch 且不消耗 attempt_count。该 E2 测试只用计数器模拟 builder/dispatch 边界，不声称实际 UDP I/O。
- **双向顺序：** 同时测试 ACK-before-reservation（拒绝新发送）和 reservation-before-ACK（已预留的数据报可按既有语义继续）；两种顺序不能混为一谈。
- **测试：** `LanChatStorePersistenceTest.ackBetweenBuildAdmissionAndAttemptReservationRejectsNewDispatch`；`ackCommittedAfterAttemptReservationMayStillAllowAlreadyReservedDatagram`。
- **硬断言：** 前一种顺序下 markAttempt=false、synthetic dispatch counter=0、attempt_count不增加；后一种顺序只允许已经完成 reservation 的发送继续。实际数据报由 TP-DF-003 的 E3 服务测试覆盖。
- **证据：** 候选 HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`，最终 CI #4273。
- **限制：** 本模式验证 SQLite 最终门禁；builder callback 是测试 seam，不是实际 packet builder；Route/Lease/generation 的物理设备竞态仍需相应层级测试，不得外推为 E4/E5。

## TP-DF-005 — 逐目标 Outbox deadline、低频 lost-ACK fallback 与 timer ownership

- **类别/状态：** Test Pattern / PROJECT_VALIDATED（E2 policy/source-contract + CI）。
- **目的：** 验证不同目标按自己的 attempt/backoff 计算 deadline；无路由目标不产生5秒轮询；保留有限低频 fallback 防止首次 peer.ack 丢失；恢复事件可抑制 fallback 并取消过期 timer。
- **测试：** LanChatOutboxWakePlannerTest 覆盖 earliest target deadline、ACKed/unattempted/budget-exhausted exclusion、route recovery、60秒虚拟时间窗口只出现一次 fallback且下一次 deadline为120秒；tests/test_lan_p2p_core.py 覆盖完整有界 pending set、route lookup 去重、timer future/generation/cancel source contract。
- **CI：** 候选 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220；最终 #4284 / 51275824332，8/8 jobs success；Python 615（1 skipped），Windows Socket Binding14（1 skipped），三节点模拟器各57，Rescue2模型各15，Android unit/debug/release build success。
- **硬边界：** 虚拟时间测试调用纯 planner，不运行真实 Android scheduler；source-contract 不等于运行时集成。不能声称实测60秒内设备 wake 数、DB扫描行数、CPU或电量改善。后续应补可控 scheduler seam / service-level timer integration，再考虑更高证据等级。
- **关联：** FP-DF-003、DR-DF-005、RA-DF-003。

## TP-DF-006 — 目标专属认证包缓存的身份、边界与安全失效

- **类别/状态：** Test Pattern / PROJECT_VALIDATED（E2 cache policy + real builder/HMAC decode + source contract + CI）。
- **必须验证：** 同sender/recipient/message/body/createdAt重复请求命中且builder只执行一次；recipient变化不得共享；sender/body/createdAt变化必须miss；TTL过期、LRU/entry/byte上限触发安全淘汰；Service clear后重建。
- **认证验证：** 对真实packet builder输出至少解码首片并核对messageId、target_peer_id、created_at_ms；不同recipient分别解码，确认目标身份正确。
- **调用链契约：** ACK continuation必须调用缓存包装的统一builder；真正split/SHA/Base64/JSON/HMAC仅位于cache-miss builder。source-contract仅证明源码结构，不能代替真实ACK ingress/UDP流程。
- **CI：** 候选HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434；#4288 / 51280081514，8/8 jobs success；Python615（1 skipped）、Windows Socket Binding14（1 skipped）、三节点模拟器各57、Rescue2模型各15、Android unit/debug/release build success。
- **硬边界：** 没有E3真实ACK continuation重复ACK与UDP发包测试、E4/E5、真机、CPU/能耗测量。不得把理论避免构建量写成测得的CPU节省。
- **关联：** FP-DF-004、DR-DF-006、RA-DF-004。

## TP-DF-007 — FileLogger批次写入、维护节流与队列过载验证

- **状态：** PROJECT_VALIDATED（E2 filesystem + full CI）。
- **必须验证：** 多条记录在正常batch中使用单append stream/单flush；FIFO顺序；异步log()入口最终落盘；UTF-8与CR/LF escape；batch记录数/估算内存上限；pending queue条数/内存上限和overflow marker。
- **维护语义：** 同时覆盖5MiB size rotation、cross-day rotation、archive rename失败保留源文件、7-day retention、cleanup首次执行与24h throttle；重启后首次清理行为单独核验。
- **并发与耐久：** 并发log producer顺序、100ms coalescing延迟、进程终止pending窗口、writer exception/partial append策略；不允许为重试制造重复记录。
- **CI：** 候选HEAD `41af6b6f623171ed8ae487c341f566802aff999b`；Run  #4298 / 51289131055，8/8 jobs success；Python613/1 skipped、Windows Socket Binding14/1 skipped、三节点各57、Rescue2各15、Android unit/debug/slim release success。
- **证据边界：** 当前E2测试覆盖batch open/flush/FIFO、异步队列、size/day rotation、retention cadence；尚无持续过载、真实设备I/O/CPU/energy和E4/E5。
- **关联：** FP-DF-005、DR-DF-007、RA-DF-005。


## TP-DF-008：累计批次与独立批次的文件级集成验证

**适用：** 多个修复批次可能是逐批累积候选，也可能从相近但不同的生产文档基线独立开发。

**做法：**
1. 分别读取每批最终HEAD及其最终CI run，不以分支名或口头描述推断依赖。
2. 比较共同merge-base、基线间差异、候选间文件路径重叠。
3. 选择包含累计代码的主体候选；独立批次只移植其明确范围文件，workflow等共享文件需显式裁决。
4. 从当前生产HEAD创建集成分支，按文件内容组装，不把多条测试分支历史直接并入。
5. 在最终集成HEAD上完整运行全部CI；仅单批CI全绿不足以证明跨批次交互。
6. 将CI结论与设备/能耗/现场证据严格分层。

**本项目证据：** ZL-03 A–D，`integration/zl03-a-d-20261223`，CI #4299 8/8。跨项目状态仍为待独立验证。
