# 失败与拒绝方案索引（Rejected Approaches）

> 用途：保留有证据说明不采用原因的方案，防止后续批次重复尝试。仅记录有明确来源和适用边界的结论。

## RA-DF-001 — 用固定短 SO_TIMEOUT 轮询空闲 Listener 状态

- **类别/状态：** Rejected Approach / CONFIRMED（本案例已由修复与回归测试取代）
- **被拒绝做法：** 对空闲 UDP Listener 设置固定短 `SO_TIMEOUT`（本案例原实现为 3000 ms），每次 `SocketTimeoutException` 后立即 continue，以周期唤醒方式检查是否需要重启/退出。
- **不采用原因：** 空闲时持续产生无有效接收工作的唤醒；生命周期变化本身已有资源撤销和 socket close 机制可作为唤醒源。周期轮询没有必要地引入定时唤醒。
- **替代机制：** `SO_TIMEOUT=0` 阻塞 receive；在正确撤销 Listener Lease/Owner 后关闭 socket，唤醒 worker；区分主动退役与意外关闭。
- **证据：** Device Finder 候选 SHA `14f3dd92d99b4b6301adcab68182b6971db0b6a9`；E2 测试 `idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`；CI #4228 8/8 success。
- **限制：** 不据此宣称已测得具体 CPU/电量节省；若目标平台无法通过 close/cancel 唤醒阻塞操作，应重新设计并测量其替代方案，不应机械套用。
- **关联：** `FP-DF-001`、`DR-DF-001`、`TP-DF-001`。

## 记录边界

仅把有明确失败/修复证据的方案登记为 CONFIRMED；尚未实际试验的候选方案应另标 PROPOSED，不得写入“已拒绝”事实清单。
