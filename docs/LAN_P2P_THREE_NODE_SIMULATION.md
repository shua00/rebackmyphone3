# LAN P2P 三节点确定性仿真

## 目的

将 ZTE、Redmi Note 8、Redmi 4X 的多路径通信场景转成可重复的逻辑时间测试，减少反复手工切网、逐条发消息和收集日志的成本。

仿真器位于仓库根目录 `lan_p2p_three_node_simulator.py`，测试位于 `tests/test_lan_p2p_three_node_simulator.py`。

运行：

```bash
python -m unittest tests.test_lan_p2p_three_node_simulator -v
```

## 建模对象

- 节点：`zte`、`note8`、`r4x`。
- 路径：每条路径有独立 Path Identity、IP、子网和广播域。
- 网络：单播可达性按源节点/源路径/目标节点/目标路径分别控制；广播域独立于 IP 子网。
- 路由：按 Peer + Path Identity 保存验证时间和租约；路径撤销只删除该路径的路由。
- 消息：接收端先持久化，再由 ACK 释放发送端 Outbox；ACK 丢失允许重复传输但不重复持久化。

## 首批自动场景

1. 双机首次发现耗时高于第二次已验证路由复用。
2. 三机共享 LAN 下六个有向通信方向逐一验证。
3. IP 子网相同但广播域不同，不能据此推断广播发现成功。
4. 单向单播 ACL，分别验证两个方向，不把单向成功误报为双向成功。
5. R4X 切换网络只撤销 R4X 自己的旧路径；Note 8 与中兴之间的既有路径不应被模型全局清除。
6. 路径恢复后 Outbox 有界补发，ACK 后清队列。
7. ACK 丢失后允许重试，但接收端按消息 ID 幂等持久化。

## 重要边界

该仿真器是**场景参考模型/回归预言机**，不是 Android 网络栈或真实路由器的模拟器，也不直接证明生产 Java 调用链已经正确。它能验证场景假设和期望不变量，并为后续生产代码测试提供可复现输入。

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
