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
- **关联：** `FAILURE_PATTERNS.md#FP-DF-002`；`TEST_PATTERNS.md#TP-DF-002`。
