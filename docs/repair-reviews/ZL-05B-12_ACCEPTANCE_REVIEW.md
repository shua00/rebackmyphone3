# ZL-05B-12 修复验收与经验复盘

日期：2026-12-23  
评审对象：候选分支 `test/zl04-target-admission-20261223`  
基线：`2c69e78c01cb677c6e31a8750e1d5b9f4161647e`  
最终候选：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`  
最终 CI：Actions Run #4228 / `51243691554`（8/8 jobs success）

## 1. 结论摘要

本轮修复在源码和候选自动化证据层面通过：主 UDP Listener 不再以固定 3000ms `SO_TIMEOUT` 周期唤醒；空闲时阻塞在 `DatagramSocket.receive()`，生命周期退役通过撤销精确 Listener Lease/Owner 并关闭 socket 唤醒 worker。新增双 TrackingService 对象双向真实 UDP/Inbox/ACK/Outbox 会话测试。

**阶段结论：**
- `ROOT_CAUSE_CONFIRMED`：PASS（固定超时 + timeout/continue 造成周期性空闲唤醒）。
- `CODE_FIX_VERIFIED`：PASS（候选源码与动态测试证据）。
- `CI_GREEN`：PASS（最终候选 SHA 对应 #4228，8/8）。
- `SIMULATOR_OR_CROSS_PROCESS_VERIFIED`：INSUFFICIENT_EVIDENCE（双 Service 是同进程 E3，不是独立 OS 进程）。
- `PHYSICAL_DEVICE_VERIFIED`：INSUFFICIENT_EVIDENCE（未安装 APK、未进行真机互操作）。
- `DOCUMENTED_AND_REVIEWED`：PASS（本评审及权威文档回写完成）。

不得将本轮描述为完整双设备 E2E、E4/E5 或现场问题全部关闭。

## 2. 基线与变更成本

对比 `2c69e78c01cb677c6e31a8750e1d5b9f4161647e...14f3dd92d99b4b6301adcab68182b6971db0b6a9`：
| 文件 | 变更 | additions | deletions |
|---|---:|---:|---:|
| `TrackingService.java` | 修改 | 18 | 14 |
| `TrackingServicePrimaryListenerUdpLoopIntegrationTest.java` | 修改 | 40 | 0 |
| `TrackingServiceTwoInstanceUdpSessionIntegrationTest.java` | 新增 | 458 | 0 |
| **合计** | **3 文件** | **516** | **14** |

生产代码净增 4 行；测试代码新增 498 行。没有新增依赖、生产线程、定时器、轮询器、扫描器、数据库字段或协议字段。测试夹具中的等待/轮询只用于有界同步，不是生产后台工作。生产运行时资源变化的定量 CPU、调度次数、能耗数据未测，不宣称具体电量收益。

## 3. 根因与原则符合性

旧实现：
- 主 Listener socket 设置 `setSoTimeout(3000)`；
- 每次 `SocketTimeoutException` 后立即 `continue`；
- 即使没有数据报，也约每 3 秒唤醒接收 worker 检查循环条件。

这不是网络扫描，但仍违反“可由生命周期事件唤醒时，不以固定周期轮询替代事件”的低空闲工作原则。

候选实现：
- 移除固定 SO_TIMEOUT 和 timeout/continue 分支；
- 空闲接收阻塞于 `receive()`；
- 主动 restart 先退役当前 Listener incarnation/Lease，再关闭其 socket；Service teardown 也关闭 owned ingress socket；
- 外层 `SocketException` catch 区分已请求停止/Service 销毁与有效生命周期中的意外关闭，后者仍进入失败处理；
- finally 仍撤销具体 Listener 资源并清理其自身 socket/实例，避免旧 worker 清理新实例资源。

原则判定：事件驱动、精确资源所有权、Lease 先撤销后关闭、异常关闭与主动退役区分、有界恢复均符合源码审查结果。真实 OEM/网络切换下的关闭唤醒仍需真机矩阵验证。

## 4. 测试有效性与旧版本回归能力

### E2：空闲 Listener 阻塞与关闭唤醒
测试：`idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart`。
- 直接断言生产 Listener socket `getSoTimeout() == 0`；
- 空闲 350ms 后 worker 仍存活、socket 未关闭；
- 走生产 `requestRescueListenerRestart()`，要求旧 worker 有界退出；
- 要求新 socket、新 worker、新 Lease 发布，Lease current，且新 socket 仍为 SO_TIMEOUT=0。

**旧版本失败能力：**基线源码确实设置 3000ms SO_TIMEOUT，因此旧版本会在第一项 `SO_TIMEOUT == 0` 断言失败。350ms 本身短于旧超时，单独并不能证明 3 秒周期唤醒；真正使坏版本失败的是直接配置断言。此次通过源码对照确认该反例，未实际 checkout 基线 SHA 并执行测试，故记为 `OLD_VERSION_FAILURE_CONFIRMED_BY_SOURCE_CONTRAST`，不是旧版本实跑证据。

### E3：双 TrackingService 对象双向真实 UDP 会话
测试：`twoIndependentServicesCompleteBidirectionalDurableUdpAndAckSession`。
- 两个 Service 对象、独立身份偏好和独立 SQLite DB 文件；
- 两方向使用生产 Path-Gated sender 发送 authenticated v2 消息；
- 接收端真实 UDP 收包、认证、Inbox durable commit 后才发 ACK；
- 发送端实际收 ACK，走 authenticated handler/ACK receipt/ACK worker/Store acknowledge，断言 recipient acked 和 Outbox delivered；
- 两方向分别断言 Inbox 与 Outbox 最终状态。

**必须保留的 seam：**单 JVM 端口约束下只有一端运行生产 UDP/8888 主 Listener receive loop；另一端 ingress 使用测试持有的 UDP/8887 socket，再调用该 Service 的生产 authenticated packet handler。故这是 E3 同进程真实 I/O，不是 E4 独立 OS 进程，也不是 E5 实体设备。

## 5. CI 与失败处理

最终 SHA 对应 Actions #4228（ID `51243691554`），8/8 jobs 全部终态成功。Python 616 tests（1 skipped）；Windows Socket Binding 14 tests（1 skipped，Linux `SO_BINDTODEVICE` smoke 在 Windows 按预期跳过）；Windows/Ubuntu three-node simulator 各 57 tests；Windows/Ubuntu Rescue2 diagnostic reference model 各 15 tests；Android unit tests、debug/release APK 构建成功。

中间失败没有隐藏：#4221–#4225 编译失败暴露 receive 内层 try/catch 调整不完整；#4226 暴露测试 helper 缺失；均修复后由最终 SHA 的 #4228 完整重测。早期 SHA 的绿色结果不替代最终候选证据。

## 6. 漏检复盘与预防改进

**为何此前审计漏检：**既有审计重心集中在 Path/Lease 正确性、Listener 代际、接收循环的消息处理与失败恢复；没有把“空闲期是否存在无业务价值的周期唤醒”作为独立资源审计维度。固定超时被当作常规接收保护机制，未追问它是否有必要、是否存在更直接的生命周期唤醒源。

**最低成本可靠检查：**
1. 源码审计搜索 `setSoTimeout`、`SocketTimeoutException`、timeout 后 continue、周期 timer/扫描；
2. 对每个命中点追踪 timeout 的业务目的，区分“防止永久阻塞”与“用周期唤醒检查生命周期”；
3. 若资源关闭可唤醒阻塞 I/O，要求明确 Lease/Owner 撤销和 close 唤醒路径；
4. 回归测试断言 timeout 配置本身，并验证空闲不自退、关闭后有界退出、重建后新 Lease 有效。

**改进落点：**既有 `DR-DF-001`、`FP-DF-001`、`TP-DF-001` 和 `RA-DF-001` 已覆盖机制与测试。本次将该漏检复盘链接到本评价卡；后续源码审计继续执行上述搜索与生命周期调用链检查，不再新增重复知识条目。

## 7. 残余风险与下一步

1. ZTE A2023BH、Note8、Redmi 4X 的 Android↔Android 双向消息/ACK 和 STA/AP/VPN/热点/STA+AP/漫游/断网恢复仍待真机验证。
2. 两个独立 Android OS 进程或两台物理设备同时运行各自生产 Listener 的 E4/E5 验证仍待完成。
3. Android↔Rescue2 实机互操作、长消息/分片在物理网络中的完整闭环仍待完成。
4. path-change、Service destroy 在各 OEM/网络组合下的关闭唤醒行为需要现场矩阵验证。
5. CPU、线程调度、内存、网络、日志和电量变化未做设备测量。

**分阶段处置：**代码/CI 阶段通过；跨进程和现场阶段保持 pending。候选未合并，APK 未安装。本评审不授权生产 runtime 修改、合并、部署或真机操作。

## 8. 证据索引

- 候选分支：`test/zl04-target-admission-20261223`
- 最终 SHA：`14f3dd92d99b4b6301adcab68182b6971db0b6a9`
- 对比基线：`2c69e78c01cb677c6e31a8750e1d5b9f4161647e`
- CI：[#4228](https://github.com/shua00/rebackmyphone3/actions/runs/51243691554)
- Artifact：[#17626345098](https://github.com/shua00/rebackmyphone3/actions/runs/51243691554/artifacts/17626345098)
- 相关知识：`FP-DF-001`、`DR-DF-001`、`DR-DF-002`、`TP-DF-001`、`TP-DF-002`、`RA-DF-001`
