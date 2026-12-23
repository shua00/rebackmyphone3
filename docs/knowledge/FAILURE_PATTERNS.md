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
