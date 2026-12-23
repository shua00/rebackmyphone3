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
