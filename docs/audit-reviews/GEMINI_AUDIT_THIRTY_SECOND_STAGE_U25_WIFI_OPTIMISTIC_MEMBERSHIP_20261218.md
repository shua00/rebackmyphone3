# U-25 Wi-Fi onAvailable 乐观 membership 与额外 topology reconcile 影响核验

- 日期：2026-12-18
- 统一发现编号：U-25
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 结论：WifiLanNetworkCallback.onAvailable 对新 Network 先乐观记录 Wi-Fi membership 并请求一次 Path reconcile；后续 capabilities 若将其分类为 VPN overlay，会请求一次纠正 reconcile。该额外工作是有意的事件顺序容错。重复 capabilities 被抑制，VPN LinkProperties 被忽略；reconcile coordinator 会合并尚未执行的请求，Lifecycle 对相同完整 Path Set 返回原 Snapshot，PathGeneration 与现有 Listener Lease 不发生 churn。评级 Low / conditional extra reconcile，未发现路径状态或 listener 生命周期错误。

## 1. 固定基线事件语义

- `LanNetworkEventFilter.onAvailable(network)` 对首次/重新出现的 Network 写入 optimistic Wi-Fi membership=true，并清除该 Network 的旧 LinkProperties baseline；同一 Network 的重复 onAvailable 返回 false。
- Filter 注册在 Wi-Fi transport NetworkRequest 上，但 onAvailable 可能早于完整 capabilities；若该 Network 实际为 VPN overlay，后续 `shouldRefreshForCapabilities()` 将 membership 从 true 修正为 false，并请求一次 Path reconcile。
- 之后重复 VPN capabilities 不再请求 reconcile。
- membership=false 后，LinkProperties 更新直接返回 false，不枚举本地接口。
- `LanNetworkPath.isWifiLanTransport(wifi, vpn)` 明确要求 wifi=true 且 vpn=false。
- TrackingService 的 `requestLanPathReconcile()` 会将 reasons 合并到 pending set；已 scheduled 时不再重复排程，正在 running 时只置 rerunRequested。
- `LanPathLifecycle.reconcileCompletePlan()` 若完整 snapshot fingerprint 未变化，返回 previous Snapshot，不推进 revision/PathGeneration、不退休路径。
- `LanChatPathRegistry` 中已存在的 Listener Lease 因 PathVersion/PathIdentity 未变化而继续 current。

## 2. 测试实现

- Java：`app/src/test/java/com/example/devicefinder/LanWifiAvailableOptimisticMembershipAuditTest.java`
- Python source contract：`tests/test_u25_wifi_available_membership_audit.py`
- 专用 workflow：`.github/workflows/u25-wifi-available-membership-audit.yml`
- marker：`.audit/U25_WIFI_AVAILABLE_MEMBERSHIP_RUN`

2 个 Java JUnit 测试，Robolectric API30/34：
1. 模拟 onAvailable optimistic membership=true，随后 Wi-Fi+VPN transport correction membership=false；确认可能出现两次 refresh decision；VPN LinkProperties 和重复 capabilities 不产生第三次 refresh；两次相同 complete Path Set reconcile 复用同一 Snapshot、PathVersion、PathGeneration 和 Listener Lease。
2. 正常 Wi-Fi membership 在 onAvailable 后不会被相同 Wi-Fi capabilities 重复触发；首次 loss 清除 membership，重复 loss 被抑制。

3 个 Python unittest：
1. 检查 WifiLanNetworkCallback 的 onAvailable/capabilities/link-properties 回调均通过 LanNetworkEventFilter 决策后请求 reconcile。
2. 检查 reconcile coordinator 对 scheduled/running 事件的合并，以及 Lifecycle 的相同 fingerprint no-op。
3. 检查 Wi-Fi/VPN transport exclusion policy。

## 3. CI 证据

- 首轮 Run：[50189491700](https://github.com/shua00/rebackmyphone3/actions/runs/50189491700)，测试 harness 问题：Android compile API 不暴露 `NetworkCapabilities.addTransportType()`，且 Python callback extractor 的结束 marker 错误；不是 runtime 失败。
- **最终 Run**：[50189770834](https://github.com/shua00/rebackmyphone3/actions/runs/50189770834)
- Head：`0f8c11145a87dc47012bd5488130b35917d2a326`
- 状态：`completed / success`
- 唯一 job：`Verify Wi-Fi callback membership correction and path stability`，所有步骤终态 success。
- Gradle：JDK17、Gradle8.4；`BUILD SUCCESSFUL`，2 个 Java 测试方法所在测试任务通过。
- Python：3 tests / OK。
- Artifact：[u25-wifi-membership-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50189770834/artifacts/17179286196)，ID `17179286196`，SHA-256 `f04d5ada9d63bb973892ccb990c0835c31ee9cc163c2ed42cdb64fcb5912a84f`，保留至 2027-01-01。

## 4. 评级与边界

- **机制确认：** 新 Network 的 onAvailable 可先 optimistic membership=true，随后 VPN capabilities correction 可请求额外一次 reconcile。
- **性能影响：** 若两个事件在 debounce 窗口内到达会合并；若第一轮已开始，则允许一轮 rerun。该额外 reconcile 是有界且由新平台事件驱动。
- **正确性：** 相同 Path Set 的 reconcile 不推进 PathGeneration，不替换 Listener Lease；VPN LinkProperties 不触发额外本地接口枚举。
- **评级：** Low / conditional extra reconcile；属于性能/事件时序成本，不是路径错误或资源生命周期回归。
- **限制：** 测试直接执行生产 Filter、Lifecycle、Runtime 和 Lease 类；TrackingService callback/request coordinator 使用 Python source-contract 验证，没有在 Android 真机或完整 ConnectivityManager callback dispatcher 上测量实际回调时序与 CPU 开销。

## 5. 生产隔离

仅新增审计测试、workflow、marker 和报告；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。

## 6. 下一步

继续 U-26：验证 Wi-Fi membership Map 的 32 项 eviction 是否会在仍活跃 Network 被淘汰后，因重复 capabilities/LinkProperties 事件导致一次不必要的重新 admission/reconcile；检查 eviction 不会错误删除当前 Network 或让缓存无界增长。U-25 不单独修复，留待全量审计后的统一根因归并。
