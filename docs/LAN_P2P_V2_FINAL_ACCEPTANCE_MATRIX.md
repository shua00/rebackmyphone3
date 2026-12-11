# LAN P2P v2 最终验收矩阵与证据边界

日期：2026-12-11  
适用范围：隔离候选 PR #9（`fix/primary-snapshot-dispatch-20261210` → `test/primary-snapshot-base-20261210`）  
状态：应用层确定性验证矩阵已收敛；Stage 0 未通过；真机验收暂停。

## 1. 验收结论

六批并发/生命周期验收已经覆盖 Path Snapshot 构建、Network 事件过滤、刷新合并、单一快照发布事务、主 Listener 接管、资源 Owner 隔离、旧 Generation 清理、Service destroy 以及 Chat/Transfer/Discovery 跨资源 teardown。最终第六批 Run #3147（48743023875）8/8 Jobs 成功。

这意味着候选分支具备较完整的**应用层确定性测试证据**，不意味着 LAN P2P 已通过端到端现场验收。尤其不能将 Robolectric、loopback socket 或模拟网络测试等同于 Android OS/OEM 的真实多网络路由与回调行为。

## 2. 验收矩阵

| 维度 | 关键验证入口 | 已证明内容 | 当前结论 |
|---|---|---|---|
| Path Snapshot 完整性与读取成本 | `LanNetworkSnapshotBuilderTest`：单次枚举、每个 Network 的 capabilities/LinkProperties 读取次数、STA+AP、VPN/Cellular 排除、歧义 Wi-Fi fail-closed、不完整输入不发布部分路径 | 应用层快照算法按预期读取；不完整输入整体拒绝；不把 IP 当设备身份 | 已覆盖（单元/计数桩） |
| Network 事件状态机 | `LanNetworkEventFilterTest`、`TrackingServiceLifecycleTest.wifiLanNetworkCallbackWiresOrderedEventsIntoPathFilter`、`LanMultiNetworkLifecycleStressTest` | 重复事件抑制、VPN LinkProperties burst 排除、STA overlap/late onLost、新旧 Network 隔离、稳定事件压力下不持续刷新 | 已覆盖（状态机/服务回调类） |
| 刷新合并与快照发布顺序 | `TrackingServiceMaintenanceCoalescingTest.callbackBurstDuringRefreshProducesOnlyOneNecessaryRerun`、`serializedSnapshotCaptureAndPublicationCannotBeOvertakenByNewerRefresh`；生产调用点 source-contract tests | 1,000 次并发重复事件最多产生必要的一次 rerun；捕获与发布由同一 `lanPathReconcileLock` 串行化；Startup/Hotspot/Transfer wrappers 共享完整快照 | 已覆盖（确定性并发 + 源码结构契约） |
| 主 Listener Socket/Lease 接管 | `LanPrimaryListenerLifecycleIntegrationTest`、`TrackingServiceLifecycleTest` | Snapshot-only 更新替换具体 Lease 而不改变 Path Generation；旧 Listener finally 不撤销 replacement；不完整快照保留最后完整 Listener；绑定失败后有效事件可恢复 | 已覆盖（Robolectric + 本地 DatagramSocket） |
| Network Socket Binding 契约 | `LanSocketBindingBroadcastListenerTest` | 精确 Network 对象绑定、绑定先于端口 bind、只调用一次；绑定失败 fail-closed，不退化为 wildcard listener | 已覆盖（应用调用契约；非内核路由证明） |
| Dispatch / ACK / Outbox / Inbox | `TrackingServiceLifecycleTest` 中真实 UDP + 独立 SQLite endpoint、固定 Outbox 收件人恢复、ACK 持久化/重启幂等相关用例；`LanPrimaryListenerLifecycleIntegrationTest.staleSnapshotContextEmitsNoUdpAndReplacementContextEmitsRealDatagram` | 过期快照不发 UDP；replacement context 可发送；服务级真实 loopback UDP 与独立 SQLite 验证消息/ACK 闭环和恢复约束 | 已覆盖（本机闭环；不代表跨设备网络） |
| 多路径稳定性与资源 churn | `LanMultiNetworkLifecycleStressTest.staApVpnOverlapLateLossAndStableBurstKeepPathAndResourceCountsBounded`、`pathSnapshotReorderingDoesNotAdvanceRevisionOrRecreateResources` | STA/AP/VPN 组合、晚到旧 STA loss、稳定 callback burst、快照顺序变化不造成不必要 Generation/Socket/Lease 重建 | 已覆盖（确定性模拟） |
| Transfer 三类资源独立 Owner 与 rollback | `LanTransferTcpListenerTest`、`LanTransferPairingControlHostTest`、`LanTransferDiscoveryTest` | TCP/Pairing/Discovery 的 bind rollback、独立 Owner 关闭隔离、真实本地 TCP/UDP 资源关闭与重试 | 已覆盖（组件级） |
| Service 资源 Map 交接与全局 teardown | `TrackingServiceLifecycleTest.serviceTransferMapsRetainReplacementOwnersAndTeardownAllPathResources`、`concurrentRetiredPathCleanupAndServiceDestroyRevokeAllResourceFamilies` | 旧 Generation 延迟清理不能误删 replacement；Chat + TCP + Pairing + Discovery Owner 撤销；Socket/Map 清理；destroy 后拒绝新发布 | 已覆盖（确定性服务级 monitor race） |
| 构建与跨平台回归 | Run #3147 | Android unit tests、Debug APK、Slim Release APK、Python、Windows Socket Binding、Linux/Windows three-node simulator、Linux/Windows Rescue2 均通过 | 已覆盖（8/8 Jobs） |

## 3. 尚未通过或尚未证明的项目

| 项目 | 缺失证据 | 不得作出的结论 |
|---|---|---|
| Stage 0 Python Listener Harness | 新增真实子进程 Harness：分别启动三个 UDP Listener，Ready endpoint 成功后执行 `peer.hello` → ACK / reverse nonce challenge → nonce-bound ACK，验证 `peer_endpoint_matches` 激活；SIGTERM 后进程退出码 143 且 UDP 端口可重新绑定。dispatcher 显式 ready barrier、health/readiness、Stop Event/SIGTERM 已由 CI 覆盖。仍缺目标机 `/root/server2.py` 实际文件/运行版本与 systemd 现场核对。 | 代码级 Harness 已通过；部署版本门禁未通过，Stage 0 仍 NOT PASSED |
| Android OS NetworkCallback / OEM 行为 | ZTE Android 11 等真实设备上的回调交错、STA/AP/VPN 并存、热点切换与漫游证据 | 不得宣称 OEM/系统回调竞态已验证 |
| 真实 Network.bindSocket 路由 | 在真实 Android Network 上绑定后进行跨接口收发与抓包验证 | 不得把测试 seam 通过等同于内核路由通过 |
| 多设备真实 LAN 发现与消息 | 三手机同网段发现、HELLO/ACK、Chat、重启恢复、无 Internet 与热点场景实测 | 不得宣称真实三设备通信已恢复 |
| 现场恢复时延 | 网络断开/恢复、地址变化、旧 Listener 退役、新 Listener ready 到 Outbox 自动恢复的端到端计时 | 不得宣称“快速恢复”已达到现场指标 |
| 静置资源与功耗 | 稳定网络静置期间 CPU、唤醒、扫描/枚举次数、Socket/线程/电量 telemetry | 不得宣称近零资源或无发现风暴已现场验收 |

## 4. 进入 Stage 0 的顺序门禁

1. **代码级 Python Listener Harness 已完成；部署核验仍未完成。** 候选分支现已对 `chat.py` / `rescue2.py` / `server2.py` 做真实子进程启动、Ready、Peer nonce challenge、SIGTERM 和 UDP 端口释放验收。
2. 当前生产仓库 `server2.py` 可见元数据为 `BUILD_VERSION = 20261122-1200-r3`，文件变更记录顶部可见 `v2.5.13-r1`；这与先前记录的“仓库 r4”说法不一致。不能据此推断 `/root/server2.py` 的已安装版本。必须核对目标机文件 SHA-256、脚本版本常量、systemd ExecStart/运行 PID 对应文件。
3. 目标机核验后，若版本不一致，先确定是否需要部署同步；未经用户授权不覆盖目标机文件。完成目标机版本/服务入口一致性证明后，才可将 Stage 0 标记 PASSED。
4. Stage 0 通过后，再单独制定 Android 真机矩阵与现场回滚方案；必须取得用户明确授权后才能恢复真机验收或变更生产分支。

## 5. CI 与分支状态

- 第六批最终验证：Run #3147 / 48743023875，8/8 Jobs success。
- Stage 0 Listener 子批最终验证：Run #3163 / 48748210912，8 Jobs 均有最终结论，7 success、Android build skipped by path gate；Python 636 passed / 1 skipped。Run #3152 / #3157 另分别验证 dispatcher readiness barrier 与 Stop Event/SIGTERM。
- 最终测试代码 SHA：`a358a7d203fba401a526c815edc904de86fa65c7`；Artifact：`16500410268`（842,261 bytes，所列 SHA 为 ZIP digest，不是 APK 单文件 digest）。
- PR #9：Open、未合并；base `test/primary-snapshot-base-20261210`；候选分支仍为隔离审计/验证用途。
- 生产分支 `feature/lan-p2p-v2-only` HEAD：`3f48995e857212dd42b94063f9e2e398511f8161`，本轮未修改。
- Stage 0：IN_PROGRESS / NOT PASSED。真机验收：暂停。PR 可合并状态不构成合并授权。

## 6. 证据解释规则

- CI 全绿只表示对应提交的自动化 Job 通过；不能替代 Stage 0 或真机验收。
- 测试中的 loopback socket 是真实本机 socket，但不是 Wi-Fi/热点/VPN 跨接口链路。
- Robolectric 证明应用层对象与调用顺序，不证明 Android framework、ConnectivityService、OEM 或内核调度。
- 源码结构契约证明调用点边界，不证明运行时操作系统事件时序。
- Artifact ZIP digest 不能当作 APK SHA-256。
