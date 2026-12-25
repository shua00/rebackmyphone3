# Python LAN P2P v2 Listener 生命周期与发送可靠性审计（2026-12-26）

## 1. 记录属性与范围

- Stable ID：`AUDIT-PY-LAN-LISTENER-20261226`
- 治理事件：`GOV-2026-12-26-01`
- 工作线：WS-ARCH（LAN P2P 架构与阶段性开发）
- 审计类型：源码静态审计、跨服务调用链审查、设计收敛；不是运行时验证。
- 候选审计快照：Cross-Platform / Stage-0 候选 `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`。
- 当时对照的 integration 历史基线：`69a035faad62d96dd06499d46d29d7de0b2d80d0`。
- 本次文档更新前实时分支核对：production `feature/lan-p2p-v2-only` HEAD `0dd263c78d0b7436c7d27406816c230399da300b`；integration `integration/device-finder-mainline` HEAD `b614d59faebb1f164233c53231313b9e6b38033d`。两分支 diverged，compare 显示 production ahead 279 / integration ahead 603（以 compare 的 base/head 方向为准）。这两个实时 HEAD 与上述历史审计快照不同。
- 因此，本报告记录的是 `4331df...` / `69a035f...` 代码快照上的审计结论；**不得直接把它当成当前 integration 或 production HEAD 的完整审计，也不得在实施前跳过当前差异复核。**
- 未发现/未验证事项必须保留 UNKNOWN 或 NOT TESTED；不得把源码推断写成已复现缺陷。

## 2. 核心结论

1. Android 已有 Listener Instance、Generation、Lease、Path/Dispatch Gate 和 ACK Ingress Receipt 等生命周期约束。Python 不应复制 Android 全部 Path/Peer 状态机；只需补足本地 UDP Listener 实例发布、撤销和发送授权边界。
2. Python 三服务（`chat.py`、`rescue2.py`、`server2.py`）在审计快照中共享相似模式：Listener 发布全局裸 Socket；Recovery Worker 取得 Socket 快照；Dispatcher 队列保存 Socket；处理器直接 `sendto()`；Listener finally 清理引用并关闭 Socket。
3. 全局 Socket 引用被清空，不会撤销 Worker 局部变量或 Dispatcher 队列中仍持有的旧 Socket。A→B 重绑后，旧任务仍可能对 A 发送或因 A 已关闭而失败。
4. Outbox attempt 先持久化、后执行 UDP 发送，是崩溃安全边界，不能简单改为 sendto 成功后才记账。但 Listener 在记账后、sendto 前撤销时，可能误耗 attempt；需要区分“预留后确认未发送”与“发送结果不确定”。
5. Challenge ACK 丢失/发送失败后的独立有限恢复计划，在该候选快照中未形成与 Outbox 相同的持久化 deadline/retry ledger。后续应有界、可取消、带 Peer/endpoint/Listener 身份。
6. Dispatcher READY、Worker 部分启动失败、Worker 意外退出、submit/close 并发、旧 Socket 任务等需要专门故障注入；现有测试不能仅凭相邻生命周期测试推断这些竞态已覆盖。
7. 该轮没有执行故障注入、CI、AVD 或真机测试；以上属于静态审计发现/风险假设，不是运行时复现结论。

## 3. Listener Publication / Send Context 设计建议

建议仅增加一个窄的本地 Listener 授权层，不接管 Peer identity、Peer Route、Outbox、ACK 或 retry budget。

```python
class ListenerPublication:
    def publish(self, context) -> bool: ...
    def revoke(self, expected_context) -> bool: ...
    def current(self): ...

class ListenerSendContext:
    def sendto(self, payload, address) -> bool: ...
```

### 3.1 Publication

- 仅允许 Socket 配置、bind、Dispatcher READY 后发布。
- 保存唯一当前有效 Context。
- `revoke(expected_context)` 以对象身份 compare，旧 Listener 的 finally 不得撤销新 Listener。
- publish/revoke/sendto 的身份授权使用同一把 Publication lock。

### 3.2 发送线性化

- 不采用 `if context.is_current(): sock.sendto(...)`，因为检查与发送之间存在 TOCTOU。
- `sendto()` 在 Publication lock 内完成实例有效性检查和短暂 UDP sendto；revoke 使用同一把锁。
- 撤销完成后旧 Context 不得开始新发送；Socket close 在撤销后锁外执行。
- Publication 临界区不得执行 SQLite、Peer 查询、编码、日志回调、等待或重试。
- 既定锁顺序：`ACK / Discovery → Send Lock → Publication Lock`。Publication 不得反向获取 ACK/Send lock。

### 3.3 Ingress 与主动恢复边界

- Dispatcher 任务携带收包时的 Ingress Context，不携带可被全局替换的裸 Socket。
- 旧 Listener 接收任务不得未经验证借用新 Listener Socket；已持久化消息依赖幂等重发/ACK 恢复，不能重复交付。
- Recovery Worker 不持有跨批次裸 Socket 快照；每个实际 Datagram 发送前获取当前有效 Context。
- 旧协议 UDP、HTTP、临时 Socket 和其他控制通道不自动纳入第一阶段，需另行审计。

## 4. Outbox attempt / fragment 账本边界

### 4.1 必须保留的崩溃安全语义

- attempt 先持久化、后发送，防止“UDP 已发出、进程崩溃、账本仍显示未尝试”。
- attempt 粒度为 message × peer target；长消息窗口/Completion Probe 仍受目标级预算约束，分片 ACK bitmap 独立记录已确认片。
- sendto 授权后失败、发送结果不确定、UDP 已成功但成功端点证据写库失败、UDP 成功后进程崩溃：保守保留 attempt。
- 长消息窗口已有任何 Datagram 可能发出时，不得退还该窗口预留。

### 4.2 需要显式区分的状态

1. durable attempt reservation 已提交；
2. Context 在任何 sendto 前明确拒绝（可证明没有 Datagram 发出）；
3. Context 授权后 sendto 抛错（保留 attempt）；
4. UDP 成功但 `last_sent_endpoint` 持久化失败（保留 attempt）；
5. UDP 成功后进程崩溃（保留 attempt）。

建议引入唯一 reservation/ticket，只有确认尚未发生任何 sendto 的本次预留，才允许 compare-token 条件撤销；禁止直接 `attempt_count -= 1`，以免并发发送互相覆盖。对多分片窗口，若无法证明零片发出，保留 reservation。

### 4.3 待验证控制流疑点

静态审查提出：当恢复批次开始时预算未耗尽、批次内消耗第 8 次 attempt 后，普通 due 查询可能排除 exhausted target，而 cooldown 到期本身未必触发新的 verified-peer recovery epoch。该项是**待故障注入确认的控制流疑点**，不是已复现的永久停滞缺陷。

## 5. Challenge 恢复建议

- Challenge 计划按 Peer ID + endpoint + Listener generation/version 标识。
- 有界重试，使用新 nonce；不创建独立常驻 timer/worker，不做固定周期扫描。
- 成功的 nonce-bound ACK 使对应旧计划失效；Peer 换 IP/端口、Listener 撤销或服务停止时旧计划失效。
- ACK 完成与 Challenge 实际发送需有 Peer 级线性化边界，避免“Worker 取出计划→ACK 成功→仍发旧 Challenge”。
- 计划等待使用单一 Recovery Worker 的 deadline/event wake；内存 Challenge deadline 使用 monotonic clock，跨重启持久化 Outbox deadline 保留 wall clock。
- 需定义重试上限、冷却、失败终态和 Outbox 恢复联动；禁止无限 Challenge 重试。

## 6. Dispatcher / Worker 生命周期风险

- Dispatcher 队列保存旧 Socket 会让 Listener 重绑后排队任务继续引用旧实例。
- `close()` 不等于 Listener revoke；两者生命周期独立。
- Worker 空闲轮询、部分 `Thread.start()` 失败后列表残留、`is_ready` 未检查 worker alive、submit/close 竞态、逐 Worker join 导致总关闭时间累积，均需单独测试。
- 推荐有界队列 + 阻塞等待 + 明确停止唤醒（sentinel 或等价机制），不用 100ms 空闲轮询；submit/close 状态切换需原子化；整体 shutdown 使用一个 deadline。
- 任何 Worker READY 必须同时确认线程存活和服务未关闭；启动失败需完整回滚，允许安全重试。

## 7. 风险优先级（静态审计）

| Priority | 风险 | 证据状态 |
|---|---|---|
| P0 | Challenge 丢失/发送失败后缺少独立有限恢复触发 | 候选源码审计；未做 UDP 故障注入 |
| P0 | Listener A→B 后 Recovery/Dispatcher 仍可能持有旧 Socket | 候选源码审计；未做同进程 A→B 故障注入 |
| P1 | Context 明确拒绝仍可能消耗 Outbox attempt | 设计交界风险；需 reservation 测试 |
| P1 | exhausted target cooldown 是否自动重开 epoch | 控制流疑点；待故障注入 |
| P1 | 长消息部分发送与 Listener 切换的预算/bitmap 交界 | 组合场景缺少直接测试 |
| P1 | Challenge ACK 与 deadline/endpoint 变化竞态 | 未来计划实现前置测试 |
| P1 | Dispatcher 部分启动、意外退出、submit/close 竞态 | 现有测试未证明完整覆盖 |
| P2 | 多次 Listener 重绑后的实例/Worker/任务残留 | 需压力测试 |

## 8. 故障注入矩阵（实施前验收要求）

### Listener / Publication
- LS-01：Worker 取得 A，A revoke、B publish；旧 Worker 不再使用 A。
- LS-02：A 的 Dispatcher 任务排队后 A 关闭、B 发布；旧任务不借用 B。
- LS-03：A→B，Outbox deadline 到期；新主动发送使用 B。
- LS-04：A→B→C 多次重绑；无失效实例、额外 Worker 或任务泄漏。
- LS-05：A 的 finally 晚于 B publish；A 不得撤销 B。
- LS-06：sendto 与 revoke 并发；观察结果符合 Publication lock 线性化顺序。
- LS-07：B bind/配置/Dispatcher READY 失败；B 不得发布 READY，资源完整清理。

### Challenge / Peer recovery
- CH-01：真实 UDP 丢弃 Challenge ACK；有限重试后恢复或明确终止。
- CH-02：计划取出后 Peer 换 IP/port；不得向旧 endpoint 发送。
- CH-03：deadline 与有效 ACK 并发；成功认证使旧计划失效。
- CH-04：Listener A 关闭、B READY；恢复使用 B，不产生重复 Worker。
- CH-05：重试耗尽；不无限重试，也不静默永久挂起。

### Outbox / Fragment
- OB-01：reservation 后 Context 明确拒绝且确认零 sendto；仅撤销本次 reservation。
- OB-02：Context 授权后 sendto 失败；attempt 保留。
- OB-03：UDP 成功、成功端点写库失败；不得错误标记 delivered。
- OB-04：UDP 成功后立即终止进程；重启后账本保守一致。
- OB-05：长消息窗口中途 A revoke；ACK bitmap 保留，部分发送 attempt 不被错误退还。
- OB-06：第 8 次 attempt 在批次内耗尽；cooldown 到期后的 epoch 恢复有明确事件/证据。
- OB-07：Completion Probe 重发；不破坏 bitmap/消息幂等性。
- OB-08：两个 Worker 并发竞争同一消息；不重复 reservation、不超预算。

### Dispatcher / Process
- DP-01：Worker 空闲关闭；阻塞等待被明确唤醒退出。
- DP-02：第二/第三个 Worker 启动失败；部分启动回滚并可重新启动。
- DP-03：Worker 意外退出；READY/health 正确撤销。
- DP-04：submit 与 close 并发；不遗留无人消费任务。
- DP-05：队列满时关闭；在整体 deadline 内退出。
- DP-06：Handler 阻塞时关闭；shutdown budget 不按 Worker 数累加。
- DP-07：三服务连续重绑；Worker/队列/Socket 数量保持有界。

测试必须尽量走真实生产调用路径、真实 UDP、独立 SQLite 和独立 OS process；helper-only 测试不能替代端到端证据。已存在的测试只做语义映射，不重复建立已通过的 Stage-0 三服务 harness。

## 9. 建议实施依赖（不是授权）

A. ListenerPublication / ListenerSendContext 公共接口与线性化单测。
B. 三服务 Listener/Dispatcher 接入、Ingress Context 和 Worker 生命周期。
C. Recovery Worker 当前 Context 获取、有限 Challenge 计划和 Peer 级竞态边界。
D. Outbox reservation、Context 拒绝处理、cooldown epoch 和 fragment 组合场景。
E. 三服务真实 UDP 故障注入、全量 CI 和跨平台回归。

A 是 B/C/D 的前置条件；B/C 完成后再验收 D。每个实现批次先审当前 integration HEAD 的差异，确认新代码没有已覆盖同一机制；一次完成一个批次再提交，避免活跃实现期间反复小提交触发 CI。

## 10. 验收与治理边界

- CI：确定性并发/生命周期/预算测试、Windows/Linux 三服务进程测试、全部 required jobs 到达终态；报告精确 tested SHA 和 Run。
- 双 AVD：验证 Android 生产 Listener/Lease/Generation/ACK/fragment 路径；不以 Python loopback 代替 Android UDP。
- 真机：仅承担 OEM、真实无线、多接口、STA+AP、Hotspot、VPN、射频和发布关键场景。
- 既有双 AVD Gate 0/1、N1–N6 等证据只对各自精确场景有效；不自动证明本报告提出的 Python A→B/Dispatcher/Challenge 故障已通过。
- Stage-0 当前仍为 `IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT`；不得越过 Stage-0 Exit → Framework Design Freeze → Implementation 门禁。
- WS-ARCH 保持 `PAUSED / 按门禁恢复`。本报告和测试矩阵不构成 runtime、tests、workflow、schema、build、PR、merge、production sync、APK install、deployment、Armbian restart 或真机测试授权。

## 11. 未完成事项

- 没有对当前 integration HEAD `b614d59faebb1f164233c53231313b9e6b38033d` 和 production HEAD `0dd263c78d0b7436c7d27406816c230399da300b` 重新完成代码差异审计；进入实现前必须先做。
- 没有执行 LS/CH/OB/DP 故障注入。
- 没有触发 CI、双 AVD 或真机验收。
- 没有修改 runtime、tests、workflow、schema、build 或部署资产。
- 没有创建/更新 PR，没有合并任何分支。
- 任何从候选快照推导的风险均需在当前代码上复核；若现有 integration 已解决，记录为已有能力并删除重复实现计划。
