# LAN P2P 三节点确定性仿真

## 目的与运行

将 ZTE、Redmi Note 8、Redmi 4X 的多路径通信场景转成可重复的逻辑时间测试，减少反复手工切网、逐条发消息和收集日志的成本。

仿真器位于仓库根目录 `lan_p2p_three_node_simulator.py`，测试位于 `tests/test_lan_p2p_three_node_simulator.py`。

```bash
python -m unittest tests.test_lan_p2p_three_node_simulator -v
```

## S1 基础模型语义

### 节点与路径身份

- 节点：`zte`、`note8`、`r4x`。
- 每条路径有稳定的 Path Identity、当前 IP、子网和广播域。
- 路由同时保存本端 `path_id` 与对端 `target_path_id`；不能只靠 IP 反查路径，因为同一设备的 STA/AP 可能出现相同或重叠地址。
- 路径撤销同时清除本节点以该路径为发送路径的路由，以及其他节点指向该路径身份的路由；不会按 IP 删除无关路径。

### 广播发现与单播可达性严格分离

- 广播发现由源/目标路径的广播能力、广播域和方向性广播阻断共同决定。
- 单播可达性由 `(source, source_path, target, target_path)` 四元组显式控制，默认不可达。
- 相同广播域只代表模型允许广播发现，不代表单播必然可达。
- 显式单播可达也不代表广播发现一定成功。
- 参考三机拓扑显式配置六个有向单播方向，不再用“同广播域”隐式推导单播可达。

### 消息、持久化与 ACK 阶段

模型分别记录：
1. `dispatched`：发送端成功完成模型中的 UDP dispatch。
2. `durable_messages`：接收端按消息 ID 幂等持久化。
3. `ack_sent`：接收端在持久化后生成/发送 ACK。
4. `acked`：发送端实际收到并接受 ACK。
5. `outbox`：尚未得到发送端 ACK 确认的消息，包括尚未 dispatch 或已 dispatch 但 ACK 丢失的消息。

因此，`send()` 返回的 delivered 表示本轮数据已到达接收端持久化阶段，不等于发送端已经收到 ACK；ACK 丢失时消息仍保留在 Outbox。

## 已覆盖场景

1. 首次发现慢、第二次已验证路由复用快。
2. 三机共享 LAN 下六个有向通信方向独立验证。
3. IP 子网相同但广播域不同，不能据此推断广播发现成功。
4. 广播发现成功不代表单播可达。
5. 单播可达不代表广播发现成功。
6. 单向单播 ACL 不被误报为双向成功。
7. 路由绑定对端精确 Path Identity，而不只是 endpoint IP。
8. R4X 切换网络只撤销受影响路径的路由。
9. 路径恢复后 Outbox 补发，ACK 后清队列。
10. ACK 丢失时区分 dispatch、接收持久化、ACK 发送和发送端 ACK 接收，并验证接收端幂等。
11. 不变量断言拒绝“未 dispatch 却已 ACK”和“已 dispatch、未 ACK、却不在 Outbox”等非法状态。

## 不变量

- 路由的源路径身份必须仍属于路由持有者。
- 路由的目标路径身份必须仍属于对应 Peer。
- 已 ACK 消息必须曾成功 dispatch，且不能继续留在 Outbox。
- 已 dispatch 但未 ACK 的消息必须留在 Outbox。
- 接收端 ACK 发送记录必须有对应的持久化记录。
- 发送端 ACK 记录必须能在其他节点找到接收端持久化与 ACK 发送证据。
- 接收端以消息 ID 幂等持久化，重复发送不能重复增加持久化记录。

## 重要边界

该仿真器是**场景参考模型/回归预言机**，不是 Android 网络栈或真实路由器的模拟器，也不直接证明生产 Java 调用链已经正确。

不能由该模型代替的设备层验证包括：

- Android `Network.bindSocket()` 和 OEM 对 wildcard/exact bind 的实际行为；
- STA/AP 同时工作时的驱动、接口和广播收包差异；
- 一级/二级路由器真实桥接、VLAN、NAT、客户端隔离和广播过滤；
- V2RayNG/VPN 对系统路由和 Network 枚举的实际影响；
- Android 7.1.2 的 Connectivity 回调和线程调度行为。

## 后续接入要求

后续应把模型中的每个关键不变量映射到生产 Java 单元测试或源码契约测试，至少包括：

- RouteBinding 必须绑定准确 Listener、Socket、PathVersion 和 Owner；
- 发送失败后备用路径必须通过准确 RouteBinding 重新授权，不能只换目标 IP；
- 不完整网络快照不得被误判为完整路径退休；
- 路径变更只撤销受影响 Path Identity；
- UI 按稳定 Peer ID 合并候选，但保留多 endpoint 的路径归属；
- 配对 COMMIT 必须通过候选 endpoint 所属的 Network path 发送；
- 首次发现与已验证路径复用分别度量，修复不得退化稳定单路径 O(1) 快路径。
