# 全源码审计与覆盖率规范

## 1. 目标
采用完整基线、分层深审、跨模块复核和全局汇总，避免分段审计遗漏接口、状态所有权、并发、恢复和进程边界。全源码审计不等于把全部文件一次性塞给单个审计者。

## 2. 固定基线
每轮冻结 repository、branch、commit、工作树状态、子模块/生成代码/依赖版本、纳入/排除目录和理由、文件清单/大小/SHA-256、构建和测试环境。审计期间代码变化须建立新基线或明确差异，不得混合不同 commit 的结论。

## 3. 双维覆盖
文件状态：NOT_IN_SCOPE、NOT_REVIEWED、STATIC_REVIEWED、CALLCHAIN_REVIEWED、DYNAMIC_VERIFIED、INDEPENDENTLY_REVIEWED、BLOCKED。
行为覆盖至少登记：输入解析、身份授权、状态创建/更新/撤销、网络发送接收、ACK/重试/分片、持久化/幂等/恢复、并发/取消/迟到回调、进程启停/资源释放、OS/OEM/网络拓扑。
文件覆盖不能代替行为覆盖；文件全部阅读不代表所有行为已验证。

## 4. 分层审计步骤
1. 仓库地图：源码、测试、配置、CI、脚本、依赖和生成物。
2. 模块深审：职责、输入输出、状态所有权、错误处理、资源生命周期。
3. 生产调用链：真实入口到最终副作用，记录锁、线程/进程切换、数据库事务和网络路径。
4. 跨模块复核：发送/接收协议一致性、服务间身份/状态、回退和恢复。
5. 全局威胁审查：权限、信任边界、资源耗尽、密钥、依赖和构建供应链。
6. 动态验证：按风险执行单元/组件/instrumentation、跨进程集成、故障注入和 OS 矩阵。
7. 独立总复核：检查发现冲突、遗漏、严重性和证据质量。

## 5. 分段审计的补偿措施
每段关联统一模块图和接口契约；列出上游调用者、下游依赖、共享状态、线程/进程边界、持久化边界和异常返回。每完成一组分段立即做跨模块审计。跨模块协议和状态机至少验证代表性端到端路径；局部 helper 测试不得冒充生产调用链验证。

## 6. Device Finder 优先面
Android NetworkCallback、Service lifecycle、listener/socket generation、lease revoke；Path Generation/Listener Lease/Peer Route 状态所有权；LanDispatchGate、ACK ingress receipt、真实发送失败自动回退；UDP/TCP、分片、重试、重复/迟到 ACK、Inbox durable commit；server2.py/rescue2.py/chat.py 身份、scope、challenge/ACK 和独立进程；SQLite 并发/事务/恢复/配额；STA/AP/VPN/mobile/hotspot/STA+AP、多接口和 OEM；CI 是否强制关键验证。这些是审计优先级，不代表已确认漏洞。

## 7. 覆盖率报告
报告文件总数、纳入/排除数、各状态数量、未覆盖清单、关键入口/调用链/状态转换覆盖、动态测试环境/命令/结果/CI run、未验证的跨进程/OS/OEM/物理网络边界，以及发现与覆盖盲区的关系。不得把 100% 文件阅读写成 100% 审计完成。

## 8. 持续更新
产出机器可读 manifest、覆盖矩阵、模块/调用链图、发现矩阵和复核报告。每次代码变更后按 diff 更新受影响文件和调用链；阶段性审计仍检查未改模块与新代码的接口影响。


## 9. 强制资源效率与事件驱动正确性审计（2026-12-23起适用）

本节是每次后续源码审计的必检维度，不限于聊天/网络模块。每个相关行为链必须从事件/状态感知追踪到资格判定、昂贵工作、调度/唤醒、实际I/O、确认/持久化和失败恢复；不得只审计算法正确性或最终功能结果。

### 9.1 必检问题

1. **事件驱动感知：** 是否由真实网络/状态/用户/系统事件触发；是否存在重复扫描、固定频率轮询、空闲唤醒或无效重试。
2. **资源准入顺序：** 是否在序列化、编码、加密/认证、分片、数据库/文件操作等昂贵工作之前，过滤已完成、已ACK、未到期、预算耗尽、不可达或已过期对象。
3. **重复工作放大：** 同一消息/目标/状态在每轮重试是否重复做可避免的完整构建；工作量是否按真正需要处理的对象规模增长。
4. **调度与隔离：** 是否按对象状态和最早有效事件调度；退避/补偿探测是否有界；单个失败/不可达对象是否拖慢健康对象。
5. **恢复正确性：** 网络、Peer、Path、Listener、进程或资源恢复后能否及时重新准入；不能为降低资源而丢失恢复机会。
6. **预检查与最终门禁：** 前置检查后状态变化如何处理；最终事务/锁/lease/generation/身份校验是否仍存在且位于真实副作用之前。
7. **资源生命周期：** Socket、Listener、WakeLock、Executor、线程、文件句柄、缓存、数据库游标等是否有明确上限、关闭、撤销和代际隔离。
8. **规模与负载：** 单/多目标、短/长消息、低/高频、在线/离线/切换/恢复下，CPU、墙钟、唤醒、内存、网络、数据库和文件I/O如何变化。
9. **可观测性成本：** 诊断是否本身造成高频I/O/日志放大；关键指标是否低开销；严格区分CPU时间、墙钟时间、唤醒次数、I/O字节和日志字节。
10. **测试有效性：** 除最终功能成功外，必须断言无资格对象没有执行昂贵工作，或执行次数有明确上限；覆盖反例、故障注入、并发、迟到事件和恢复。

### 9.2 报告格式与证据等级

对每个适用检查项标记 `PASS`、`DEFECT`、`INSUFFICIENT_EVIDENCE` 或 `NOT_APPLICABLE`，附源码文件/方法、生产调用链、状态前后置条件、资源指标/计数、测试方法与精确tested SHA/CI Run。若只验证局部helper，不得声称真实生产调用链通过；若只有墙钟duration，不得推算CPU或电量；若只有日志减少，不得声称资源消耗下降。

### 9.3 最低行为场景

按模块适用性覆盖：有资格对象与无资格对象混合；已完成/已确认/预算耗尽；离线长时间等待；事件恢复后重新执行；预检查后状态失效；多个对象并发且一个失败；短/长载荷或小/大任务；高频诊断压力。网络发送类必须额外验证真实发送失败、路径回退和ACK/持久化语义不倒退。

### 9.4 关闭原则

资源优化不得以放宽认证/授权、取消最终门禁、削弱ACK/持久化、延迟必要恢复、降低必要诊断或删除日志来换取表面性能。只有功能正确性、无效工作抑制、资源有界、恢复及时性和可靠性不变量均有证据时，相关审计项才可关闭。


### 9.5 必检：空闲阻塞监听与多 Service 端到端状态闭环（2026-12-23起强制）

1. **空闲等待必须事件驱动：** 对长期 UDP/TCP Listener，检查 `SO_TIMEOUT`、周期 `sleep`、定时回查和无数据包唤醒。若没有明确协议/平台理由，空闲接收应阻塞等待 I/O，而不是固定间隔唤醒。禁止把“没有网络扫描”误判为“零空闲唤醒”。
2. **关闭必须是唤醒机制：** 证明 Lease/Owner 先撤销、socket 随后关闭、阻塞 receive 能退出、worker finally 释放资源；主动退役不进入失败退避，意外 socket 关闭仍触发有界恢复。必须检查 Path Generation 变更、Listener restart、Service destroy 三类路径。
3. **动态断言：** 至少验证 idle socket timeout 为 0 或等价阻塞语义；无输入时 worker 保持阻塞而非轮询；关闭后旧 worker 在有界时间退出；replacement socket/worker/Lease 正确发布；旧 generation/Lease 不能继续接收或发送。仅从源码看到 close() 不足以关闭动态行为项。
4. **双 Service 状态闭环：** 至少两个独立 Service 实例、独立身份、独立 durable stores；双向真实 UDP 消息和 ACK；接收端 Inbox commit 必须先于 ACK；发送端 Outbox 只能在 authenticated ACK 被正确绑定到 message/peer/endpoint/socket/listener generation/lease 后变为 delivered。
5. **边界必须逐项标注：** 区分独立对象、独立线程、独立 socket、独立 Service、独立进程、独立设备和真实物理网络。单 Service + fake peer、单 JVM + test packet seam、两个 Service 但共享数据库，均不得标注为双设备 E2E。若一个方向由生产 Listener 接收、另一个方向由测试 ingress seam 接收，必须明确说明。
6. **资源与恢复不可互换：** 不能通过延迟必要恢复、忽略 socket close、放宽认证/Lease 门禁或把 ACK 当作发送成功来降低唤醒。CPU、能耗没有实测时，只能报告阻塞/调用次数/墙钟等已测指标，不得推断电量收益。



### 9.6 修复验收与证据/分支治理标准（2026-12-23起强制）

问题修复不得仅以代码提交或 CI 绿色作为完整结项。每项修复必须按 `docs/ISSUE_REPAIR_ACCEPTANCE_STANDARD.md` 完成根因、设计原则、测试设计、最终 CI、回归、成本、残余风险、独立复核和权威文档评价。测试可证明范围必须按 `docs/TEST_EVIDENCE_LEVELS.md` 标级，明确区分静态、单元、组件、同进程真实 I/O、独立进程、实体设备和长稳矩阵；不得跨级外推。分支复用/新建/关闭按 `docs/BRANCH_LIFECYCLE_STANDARD.md` 执行，禁止默认一问题一分支。生产同步仍需单独授权。


### 9.7 持续学习、缺陷预防与真机前移发现（2026-12-23起强制）

审计不只寻找当前代码缺陷，还必须检查本次变更是否复用已确认经验资产、是否引入已知失败模式，以及能否把风险前移到设计/编码/提交/CI 阶段。P0/P1、真机逃逸和每批修复必须进行学习复盘。审计输出应提出可执行的预防规则、旧缺陷回归测试、静态/CI 门禁或真机矩阵更新，并评估新增门禁的误报、运行时间和维护成本。具体执行见 `docs/EXPERIENCE_LEARNING_PREVENTION_STANDARD.md`。


### 9.8 昂贵工作前资格准入与多层状态计数（2026-12-23起强制）

1. **逐目标先准入后构建：** 对 split、digest、Base64、JSON、HMAC、序列化、压缩、磁盘物化和网络发送，逐一标出资格判断位置。无路由、已 ACK、预算耗尽、同 endpoint 冷却未到期的目标必须在昂贵 builder 前被排除；用确定性 builder/HMAC/IO 计数证明为 0。
2. **入队校验不得执行完整构建：** 校验 Unicode scalar、UTF-8 byte limit、fragment count 和 worst-case envelope budget；不得为了校验而构建/丢弃完整认证 packet。若有最大 ID/JSON escaping/MTU 约束，必须以有界的低成本上界计算保留原约束。
3. **状态必须分层：** 分别记录 route candidate、build admitted、attempt reserved、datagram dispatched、ACKed。零 build 不等于无 route；零 ACK 不等于没有 send；不能用一个总数替代各阶段。
4. **预检不是授权：** ACK/预算/backoff 在事务性 attempt reservation 复核；RouteBinding、socket/listener lease、generation 在真实发送边界复核。必须测试 ACK 在 prebuild 与 reservation 之间到达时阻断 dispatch；新 endpoint 不得通过重置预算获得资格。
5. **旧版负向对照：** 至少一个真实服务级测试必须在旧实现上红灯、新实现上绿灯。可使用测试计数钩子，但必须证明旧发送逻辑未改变，并记录旧版 commit/测试拓扑/失败断言。
6. **证据边界：** 操作计数证明重复工作减少，不等于 CPU 时间或电量收益。CPU、墙钟、能耗分开记录；无设备测量时写 NOT_MEASURED。E3 同进程真实 UDP 不得标注独立进程或实体设备。

Batch A 示例与证据：`docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。

### 9.9 Outbox 逐目标调度、低频恢复兜底与 timer 所有权（2026-12-23起强制）

1. 不得把多个 fixed target 的 attempt count、retry delay、route availability 折叠成单一 message-level minimum；逐目标计算 nextEligibleAt。
2. 有 fresh route 的目标按自身 lastAttemptAt + retryDelay 计算；无 route 目标由 Network/Peer/Path 事件优先唤醒。若首次 peer.ack 可能丢失，允许有明确低频上限的 per-peer fallback；禁止5秒全局 route probe。
3. Outbox timer 必须记录 future/deadline；更早 deadline 替换更晚 timer；即时恢复/发送事件取消旧 timer；generation/token 防止 stale callback 清理新 timer；Service destroy cancel timer。
4. 一次调度计划内 route lookup 按 peer 去重；pending query 必须有界且覆盖策略容量，不能因 LIMIT 截断更早 deadline。
5. 测试必须覆盖：目标间 backoff 不互相覆盖；ACKed/预算耗尽/无资格目标不创建重试 deadline；无 route fallback 上限；route 恢复立即优先；timer replace/cancel/stale callback；pending capacity 边界。
6. 证据分层：纯 planner 虚拟时间测试是 E2 policy evidence，不等于 Android Service 实际 timer 集成；source-contract 不等于运行时验证。CPU、wake count、DB scan rows 和能耗必须分别测量，不能由60秒常量推断节能收益。

Batch B 示例与边界：docs/repair-reviews/ZL-03_BATCH_B_ACCEPTANCE_REVIEW_20261223.md。

### 9.10 ACK-window认证分片packet reuse与缓存安全边界（2026-12-23起强制）

1. 对ACK continuation审计时，分别统计raw split/digest、target-specific JSON/HMAC packet build、实际发送窗口；不能用“发送8片”掩盖每次重建整条消息的成本。
2. 复用认证包时，缓存key必须包含recipient身份；命中必须核验sender、recipient、messageId、body和稳定createdAt。含target_peer_id/HMAC的packet bytes禁止跨peer共享。
3. 缓存必须同时限制entry数量、估算字节数和TTL，使用有界LRU/惰性过期；不得为缓存新增常驻线程、poller或高频清理timer。
4. Service/process owner销毁时清空进程内缓存；expiry/eviction/restart/key mismatch必须安全重建；durable Outbox与ACK bitmap仍是事实来源。
5. 测试至少覆盖同peer重复命中、跨peer隔离、sender/body/timestamp变更、TTL、entry/byte上限、Service clear、真实packet认证字段解码；源码契约不得冒充真实ACK→UDP集成。
6. 性能结论分开报告构建次数、分片生成量、CPU、内存和能耗。历史日志推导的可避免工作量不是本轮实测收益。

Batch C示例与证据边界：docs/repair-reviews/ZL-03_BATCH_C_ACCEPTANCE_REVIEW_20261223.md。

### 9.11 FileLogger高频I/O、队列与清理节流（2026-12-23起强制）

1. 审计日志写入时同时统计上游事件行数、入队任务数、文件open/flush/close、目录扫描和实际写入bytes；日志行数不能直接冒充磁盘syscall计数。
2. 调用线程必须与编码/文件I/O分离；检查每条log是否触发任务分配、UTF-8编码、文件open/flush/close或目录遍历。
3. 单writer批处理必须保持FIFO；明确batch records/bytes、pending records/retained memory、coalescing delay和overflow policy。
4. 队列有界时，丢弃必须计数并可见；明确Logcat、memory snapshot和file persistence各自的保留语义。
5. 分别验证5MiB rotation、day rollover、archive failure、retention days、cleanup cadence、进程重启后的首次cleanup。
6. 报告100ms缓冲导致的异常退出丢失窗口、写失败与partial append重试/重复策略；不能宣称无损，除非有durability证据。
7. 性能收益分开报告batch open/flush counts、真实设备I/O、CPU、内存和能耗；CI文件系统测试不等于现场性能实测。

Batch D示例与证据边界：`docs/repair-reviews/ZL-03_BATCH_D_ACCEPTANCE_REVIEW_20261223.md`。


### 9.12 多批次修复集成审计（2026-12-23起强制）

1. 每批确认最终候选HEAD和对应终态CI，不以中间run或相近分支代替。
2. 明确区分累计候选与独立候选；审查共同merge-base、候选基线相互差异、当前生产HEAD差异。
3. 用文件路径交集识别重叠；共享workflow/配置文件不得静默覆盖。
4. 集成分支必须从当前生产HEAD创建；将累计候选作为主体，独立候选仅移植其授权范围文件。
5. 计算最终集成diff并运行最终HEAD完整CI。各批分别CI通过不能替代集成CI。
6. 生产runtime是否合并、是否安装APK、是否进行现场测试分别记录，不得从集成CI推断部署许可。
7. 参考：`docs/repair-reviews/ZL-03_A-D_INTEGRATION_ACCEPTANCE_20261223.md`。
