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


## RA-DF-002 — 用完整认证分片包构建器做入队前输入校验

- **类别/状态：** Rejected Approach / CONFIRMED（生产源码显示该做法产生可证明的重复构建；生产代码尚未移除）
- **被拒绝做法：** 在消息持久化入队前调用完整 buildAuthenticatedLanChatFragmentPackets() 验证消息大小/合法性，然后丢弃构建结果。
- **不采用原因：** 该 builder 会执行 UTF-8 byte[]、split、SHA-256、Fragment、Base64、认证 JSON 和 HMAC。短消息也会执行一次完整分片编码；长消息随后在真实发送阶段再次构建。输入准入只需要 Unicode scalar 和精确 UTF-8 字节/分片数检查。
- **替代方向：** 低成本 validateMessageBody() 只计算/验证边界；真实 packet builder 延迟到每个目标通过 Route/ACK/retry/budget 准入之后。
- **证据：** 生产 TrackingService.java Blob b344abf59ad1f6529a3a9cb7ab04fe23dc4a1a03；候选 validator Blob 2d8c32a8943edc9a449964c0d6f3e78f6f652ccf；审计 docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md。
- **限制/当前状态：** Batch A 候选已实现低成本 body validator + 最大目标 ID UDP envelope 上界检查，并在真实 TrackingService 路径完成旧版红灯 #4267 / 新版绿灯 #4273。生产 runtime 仍未合并；因此这是候选验证完成，不是生产修复已部署。
- **关联：** FP-DF-002、DR-DF-003、TP-DF-003。


## RA-DF-003 — 用5秒全局 Outbox polling 兜底无路由固定目标

- **类别/状态：** Rejected Approach / CONFIRMED（源码机制已确认，候选替代方案已通过 CI）。
- **被拒绝做法：** 只要某消息存在未尝试/无路由目标，就以固定5秒周期唤醒整个 Outbox。
- **不采用原因：** 一个 peer 的路由缺失被放大为消息级/全局工作；目标间 retry/backoff 和 route 可用性不同，单一 minimumAttempts 不准确；旧 timer 也缺少可取消/替换的 deadline ownership。
- **替代：** 逐目标 nextEligibleAt；Network/Peer/Path 事件优先；每 peer 60秒低频 fallback 仅用于 lost initial peer.ack；支持 timer replace/cancel/generation。不是完全取消可靠性兜底，也不是把5秒改成更大的全局常量。
- **证据：** Batch B 候选 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220；CI #4284；见 docs/repair-reviews/ZL-03_BATCH_B_ACCEPTANCE_REVIEW_20261223.md。
- **限制：** 低频 fallback 仍调用共享 Outbox batch；未测真实设备 wake/扫描/能耗，尚无 Service-level timer controlled integration test。
- **关联：** FP-DF-003、DR-DF-005、TP-DF-005。

## RA-DF-004 — 只按messageId共享或缓存跨peer的认证分片packet bytes

- **类别/状态：** Rejected Approach / CONFIRMED（协议身份约束已确认）。
- **被拒绝做法：** 将同一messageId的认证fragment packet bytes直接用于多个recipient，或只按messageId缓存而忽略target_peer_id、sender、body、createdAt。
- **不采用原因：** 每个fragment包含target_peer_id并独立HMAC；跨peer复用会把认证包绑定到错误接收者，身份不一致时不能发送。
- **替代：** messageId×peerId隔离；命中核验sender/recipient/message/body/createdAt；缓存容量、TTL、LRU严格有界；过期/淘汰/重启安全重建。
- **证据：** Batch C候选HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434；真实builder/HMAC decode集成测试；CI #4288。
- **限制：** 当前没有跨项目独立验证；不声称实测CPU/能耗收益。
- **关联：** FP-DF-004、DR-DF-006、TP-DF-006。

## RA-DF-005 — 每条日志单独flush/清理，或用无限队列掩盖写入积压

- **状态：** REJECTED（资源成本与无界内存风险已由源码审计确认）。
- **拒绝做法：** 每条log都打开/刷新/关闭文件并扫描archive目录；或仅把逐条任务放进无界executor队列，不限制积压内存。
- **原因：** 高频事件数量直接放大文件I/O与目录扫描；无界队列在写入速度低于生产速度时可能无限占用内存。
- **替代：** 单writer FIFO批次、one-shot coalescing、有界条目/估算内存、低频retention cleanup、显式overflow marker；调用线程不执行UTF-8编码/文件I/O。
- **代价：** 100ms缓冲和过载时丢弃部分文件队列记录必须明确披露；Logcat和memory snapshot仍即时记录。不可声称零丢失。
- **证据：** Batch D candidate HEAD `41af6b6f623171ed8ae487c341f566802aff999b`；CI  #4298；验收卡。
