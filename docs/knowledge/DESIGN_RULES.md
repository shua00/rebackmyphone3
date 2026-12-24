# 设计规则索引（Design Rules）

> 用途：登记可执行的设计不变量和禁止模式。规则应描述机制、前提和边界，不把单项目实现细节当作跨平台事实。

## DR-DF-001 — 空闲等待应由事件唤醒，不用固定轮询替代生命周期事件

- **类别/状态：** Design Rule / CONFIRMED（Device Finder 项目内）
- **规则：** 对可通过资源撤销/关闭唤醒的阻塞 I/O worker，空闲期优先采用阻塞等待；状态变化时由明确事件撤销资源所有权并关闭资源，唤醒 worker 完成退出/重建。不得仅为定期检查状态而设置固定短超时循环。
- **前提：** 资源关闭能可靠唤醒阻塞操作；关闭操作的所有权、并发安全和异常语义已定义。
- **必须保持的不变量：** 先撤销正确的 Lease/Owner，再关闭其资源；旧 worker 退出后才发布/确认新实例；主动退役与意外故障必须区分；恢复有界。
- **审计检查：** 搜索 socket read timeout、周期 timer、timeout 后 continue、定期扫描；追踪所有正常退役、路径变化、Service destroy 和异常关闭路径；检查关闭后 worker 是否有界退出。
- **资源证据：** 可用 E2 测试证明无固定超时轮询和关闭唤醒；CPU、调度次数、能耗结论必须另行测量。
- **来源证据：** Device Finder 候选 SHA `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；测试 `idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`；CI #4228，8/8 success。
- **适用范围/限制：** 可作为其他阻塞 I/O 生命周期设计的候选原则；必须核实目标 API 的 close/cancel 是否能唤醒阻塞调用，不可不加适配地照搬 Android DatagramSocket 代码。
- **跨项目状态：** GENERALIZED（候选通用规则）；尚无其他项目采用或独立验证证据。
- **关联：** `FAILURE_PATTERNS.md#FP-DF-001`；`TEST_PATTERNS.md#TP-DF-001`；`REJECTED_APPROACHES.md#RA-DF-001`。

## DR-DF-002 — 测试中的“独立”必须按进程、身份、存储和真实 I/O 分别证明

- **类别/状态：** Design Rule / CONFIRMED（证据边界规则）
- **规则：** 不得把两个对象、两个线程或两个 socket 简称为独立进程/双设备。测试报告应逐项说明 Service/对象、OS process、身份、数据库、端口、socket、真实 I/O 端点及生产处理链覆盖情况。
- **持久化消息不变量：** 接收端 durable Inbox commit 必须先于 ACK；发送端只有在 authenticated ACK 绑定正确消息/peer/endpoint/Listener generation/Lease 后才能确认对应 Outbox recipient。
- **审计检查：** 确认身份与 DB 独立；确认数据报真实收发；标明测试 ingress/egress seam；分别断言接收端 Inbox、发送端 ACK 状态和 Outbox 最终状态；双向会话必须逐方向验证。
- **来源证据：** 候选 SHA `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；测试 `twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession`；CI #4228，8/8 success。
- **适用范围：** 多组件/多进程/分布式系统测试设计；具体 ACK 绑定字段依协议和系统架构映射。
- **限制：** 本案例为两个独立 TrackingService 对象、身份和 SQLite 文件的同进程 E3 真实 UDP 集成；一个 ingress 使用测试持有的 UDP/8887 socket 并调用生产 authenticated handler。它不是 E4 独立 OS 进程，也不是 E5 实体设备。
- **跨项目状态：** GENERALIZED（候选通用规则）；尚无其他项目采用或独立验证证据。
- **关联：** `TEST_PATTERNS.md#TP-DF-002`。


## DR-DF-003 — 昂贵工作必须位于资格准入之后，最终门禁仍不可省略

- **类别/状态：** Design Rule / CONFIRMED（来源项目源码与现场证据确认问题机制；通用化候选）
- **规则：** 对每个目标执行昂贵序列化、分片、摘要、编码、签名、磁盘物化或网络发送前，先以低成本状态完成资格准入。无资格对象必须证明昂贵工作计数为 0。前置准入只是资源过滤，不是授权；真正副作用前仍须在正确事务/同步边界复核状态、资源代际和所有权。
- **消息发送映射：** 先检查固定收件人、ACK、预算、重试到期、当前 Route/Endpoint，再构建目标专属认证包；UDP 前仍执行事务性 markAttempt()、RouteBinding、Socket/Listener Lease 和 generation 复核。
- **入队校验映射：** 只做 Unicode scalar 与 UTF-8 字节/大小边界验证；不得用完整 fragment/JSON/HMAC builder 验证输入。
- **隔离原则：** 一个无路由/未到期目标不能触发其他目标的昂贵构建，也不能拖慢健康目标；恢复事件必须能重新准入对应目标。
- **缓存约束：** 目标身份进入认证数据/HMAC 时，不能跨 peer 复用完整认证 packet；只有稳定消息元数据和密钥/协议版本均绑定后，才可讨论同 message+peer 的复用。
- **最终门禁：** ACK、Route、Lease、generation 可能在预检查后变化；发送边界必须重新校验，不能因预构建成功就绕过事务性预算和资源所有权检查。
- **来源证据：** ZL-03 审计记录 docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md；生产基线 HEAD bf6181227002d7939b2ec3bc038a0cec92a5489c；现场构建统计见问题台账 §7.2–§7.4。
- **适用范围/限制：** 可迁移到其他昂贵、可重复的计算/IO流水线；各系统需定义权威资格状态、并发竞态窗口和最终副作用门禁。不能把一次快照当作长期授权。
- **跨项目状态：** GENERALIZED（候选通用规则）；尚无其他项目采用或独立验证证据。
- **关联：** FAILURE_PATTERNS.md#FP-DF-002；TEST_PATTERNS.md#TP-DF-003；REJECTED_APPROACHES.md#RA-DF-002。


## DR-DF-004 — 分离路由可用、构建准入、发送预留与 ACK 状态

- **类别/状态：** Design Rule / PROJECT_VALIDATED（Device Finder Batch A）；GENERALIZED 候选，尚无其他项目采用或独立验证。
- **规则：** 不得把 route candidate、build admitted、attempt reserved、datagram dispatched 和 ACKed 合并为一个“可发送”状态。每层具有不同成本、竞态和恢复语义，必须分别计数和审计。
- **调度要求：** 只有缺少/失效路由才触发 route refresh；若存在路由但目标因同端点冷却或预算耗尽而未准入，不能误判为无路由。一个无资格目标不得触发其他目标的昂贵构建。
- **授权边界：** 预构建和目标准入只是资源过滤。ACK、预算、retry backoff 必须在事务性 attempt reservation 处复核；RouteBinding、Socket/Listener Lease 和 generation 必须在真实发送边界复核。
- **多端点要求：** 新的已验证 endpoint 可以独立获得准入，但不能通过重置 durable attempt count 绕过预算。
- **来源证据：** ZL-03 Batch A 候选 `bd45f12aa40428142f24af1d430aad684cda1dbb`；CI #4273；旧版红灯 #4267；审计/验收见 `docs/repair-reviews/ZL-03_BATCH_A_ACCEPTANCE_REVIEW_20261223.md`。
- **限制：** 同进程 E3 与 SQLite E2；无独立进程、实体设备或能耗证据。跨项目状态仍为候选。
- **关联：** FP-DF-002、DR-DF-003、TP-DF-003、TP-DF-004。

## DR-DF-005 — Outbox 唤醒按目标 deadline 计算，恢复事件优先

- **类别/状态：** Design Rule / PROJECT_VALIDATED（Device Finder Batch B 候选，E2 + CI）；GENERALIZED 候选，尚无其他项目采用/独立验证。
- **规则：** 固定收件人的重试资格和 nextEligibleAt 必须逐目标计算；不得把多目标的 attempt count 折叠成消息级最小值后作为全局调度依据。
- **事件优先：** Network、Peer、Path/route 恢复事件应立即唤醒相关重试；无路由目标不得用5秒全局探测作为主机制。为覆盖首次 peer.ack 丢失，可保留有明确上限的低频 fallback（本项目候选为每 peer 60秒）。
- **timer 所有权：** 一个 Outbox wake 必须持有明确 deadline/future；更早 deadline 替换更晚 timer；即时事件取消旧 timer；用 generation/token 防止已取消回调清理新 timer；Service destroy 必须 cancel。
- **成本约束：** route lookup 应按 peer 去重；pending query 必须有界且覆盖策略容量；不增加 idle worker、poller、scan 或 DB schema，除非有测量和迁移理由。
- **证据：** Batch B 候选 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220；CI #4284；验收见 docs/repair-reviews/ZL-03_BATCH_B_ACCEPTANCE_REVIEW_20261223.md。
- **限制：** 虚拟时间测试只验证 planner 策略；未验证 Android Service 实际 timer 的 wall-clock 行为、真机资源或能耗。跨项目状态仍为候选。
- **关联：** FP-DF-003、TP-DF-005、RA-DF-003、DR-DF-004。

## DR-DF-006 — 认证包缓存必须按收件人隔离、校验完整身份并严格有界

- **类别/状态：** Design Rule / PROJECT_VALIDATED（Device Finder Batch C，E2 + CI）；GENERALIZED 候选，尚无其他项目采用/独立验证。
- **规则：** 缓存已认证/已签名的网络包时，key至少包含所有影响认证内容的身份维度。本项目为messageId×peerId；命中再校验sender、recipient、messageId、body和稳定createdAt。
- **禁止：** 不得跨recipient复用包含target identity/HMAC的packet bytes；不得仅按messageId缓存；不得把可变byte[]或不完整分片集合视为安全缓存命中。
- **资源约束：** 必须同时限制entry数量、估算字节数和TTL；采用有界LRU/惰性过期，不为缓存新增常驻worker或高频清理timer。Service/process owner销毁时清理进程内优化缓存。
- **降级：** miss、identity mismatch、expiry、eviction、process restart必须安全重建；缓存不能成为Outbox、ACK bitmap或持久化消息的唯一来源。
- **证据：** 候选HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434；CI #4288；验收见 docs/repair-reviews/ZL-03_BATCH_C_ACCEPTANCE_REVIEW_20261223.md。
- **限制：** 当前为本项目E2策略/真实builder测试；跨项目状态仍为候选。
- **关联：** FP-DF-004、TP-DF-006、RA-DF-004、DR-DF-005。

## DR-DF-007 — 高频文件日志必须合并I/O并节流维护扫描，同时显式界定缓冲丢失

- **状态：** PROJECT_VALIDATED（Device Finder Batch D，E2 filesystem tests + full CI）；GENERALIZED candidate，尚无跨项目采用/独立验证。
- **规则：** 不得让每条高频日志都独立open/append/flush/close并触发目录扫描。使用单writer FIFO批次，限制batch size和pending memory；清理/轮转维护按事件或低频cadence触发，不得逐记录扫描。
- **调用线程：** 入队路径只做轻量格式化、memory snapshot和有界队列管理；UTF-8编码及文件I/O留在writer线程。
- **过载：** pending queue必须有明确条数/内存上限；若丢弃文件队列记录，必须累计计数并写出可见marker，Logcat/内存快照行为要明确，不得静默丢弃。
- **耐久性：** 明确最大缓冲延迟、flush时机、进程突然退出可能丢失的pending窗口、写失败/部分append时的重试与重复风险。
- **保留语义：** 测试FIFO、换日/size rotation、archive failure、retention age、清理频率和并发生产者；不能以I/O优化破坏诊断顺序或唯一归档证据。
- **证据：** Batch D candidate HEAD `41af6b6f623171ed8ae487c341f566802aff999b`；CI  #4298；验收卡ZL-03_BATCH_D_ACCEPTANCE_REVIEW_20261223.md。
- **限制：** 没有设备I/O/CPU/energy测量；跨项目状态仍为候选。
- **关联：** FP-DF-005、TP-DF-007、RA-DF-005。
