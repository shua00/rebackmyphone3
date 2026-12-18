# U-25 supplementary Wi-Fi Network membership / LinkProperties cache eviction 可达性核验

- 日期：2026-12-18
- 统一发现编号：U-25 supplementary
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 结论：membership Map 与 LinkProperties snapshot Map 各自有 32 项硬上限；trim 会保护当前传入的 keep Network，淘汰最早的其他条目。一个仍活跃但已被淘汰的 Network 在后续 capabilities callback 到达时会重新 admission 并请求一次 reconcile；onAvailable 重新 admission 时还会清除该 Network 的旧 LinkProperties baseline。重复事件随后被去重。两个 Map 独立存在，因此合计缓存上限是 64 项，而不是 32 项；仍然是严格有界。评级 Low / bounded re-admission reconcile cost。

## 1. 固定基线实现

- `LanNetworkEventFilter.MAX_TRACKED_NETWORKS = 32`。
- `wifiLanMembership` 与 `linkSnapshots` 是两个独立的 LinkedHashMap，各自调用同一个 `trim(values, keep)`。
- trim 在 size 超过 32 时，从插入顺序最早的 key 开始移除，但跳过当前 `keep` Network，确保本次 callback 的 Network 不会被自己的 trim 淘汰。
- `onAvailable(network)` 在 membership 新增/重新 admission 时清除该 Network 的旧 LinkProperties snapshot，再 trim membership map。
- `shouldRefreshForWifiLanMembership()` 和 `shouldRefreshForLinkSnapshot()` 分别更新各自 Map 并独立 trim。
- `onLost(network)` 同时清除 membership 与 LinkProperties snapshot；任一 Map 中仍有条目就会报告 known/lost。
- 被淘汰的仍活跃 Network 在后续 capabilities callback 到达时，previous=null，当前 membership=true 会被重新 admission 并返回一次 refresh=true；下一次相同 capabilities 被去重。
- 两个 Map 独立有界，各自最多 32 项；最坏合计 64 项。不存在随 Network 数量无限增长的缓存路径。

## 2. 直接测试

- Java：`app/src/test/java/com/example/devicefinder/LanNetworkEventFilterEvictionSupplementTest.java`
- Python source contract：`tests/test_u25_network_membership_eviction_supplement.py`
- 专用 workflow：`.github/workflows/u25-network-membership-eviction-supplement.yml`
- marker：`.audit/U25_NETWORK_MEMBERSHIP_EVICTION_SUPPLEMENT_RUN`

2 个 Java JUnit 方法，Robolectric API30/34：
1. 构造 33 个 membership Network 触发第一个 entry eviction，并构造 32 个独立 LinkProperties-only Network 验证两个 Map 分别封顶 32；随后重新 admission 一个已被 membership eviction 的 Network，确认当前 keep 不会被 trim 删除、最早的剩余 membership 被淘汰、旧 LinkProperties baseline 被清除、首个新 snapshot 只刷新一次，onLost 清理两张表。
2. 33 个仍活跃 Network 中最老 Network 被淘汰后，下一次 capabilities callback 只触发一次 re-admission；重复 capabilities 与相同 LinkProperties 均被去重，缓存继续保持有界。

3 个 Python unittest：
1. 确认两个 Map 共用 32 项上限，并且 trim 保留当前 keep Network。
2. 确认 onAvailable re-entry 清除旧 LinkProperties snapshot，onLost 清理两张 Map。
3. 确认 LinkProperties snapshot Map 也有独立 trim。

## 3. CI 证据

- 首轮 Run：[50190163730](https://github.com/shua00/rebackmyphone3/actions/runs/50190163730)，测试样本只创建 32 个 membership entry，没有跨越 32 项上限；测试错误地期待发生 eviction。Python 3 tests 通过。
- 第二轮 Run：[50190198119](https://github.com/shua00/rebackmyphone3/actions/runs/50190198119)，同一测试数据边界错误，不能作为运行时缺陷证据。
- **最终 Run**：[50190491871](https://github.com/shua00/rebackmyphone3/actions/runs/50190491871)
- Head：`4511a46a3dd852da3a9f479b02727c3aa95cbcad`
- 状态：`completed / success`
- 唯一 job：`Verify bounded Network membership eviction and re-entry`，所有步骤终态 success。
- Gradle：JDK17、Gradle8.4；`BUILD SUCCESSFUL in 57s`，2 个 Java 测试方法所在任务通过，Robolectric API30/34。
- Python：3 tests / OK。
- Artifact：[u26-network-membership-eviction-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50190491871/artifacts/17180141372)，ID `17180141372`，SHA-256 `0d02758fef9533bf007a8183b60e40fd32e4ba14c8b54214e0bcdcc4a2f921ab`，保留至 2027-01-01。

## 4. 评级与边界

- **机制确认：** 超过 32 个活跃/被观察 Network 时，较早 membership entry 会被淘汰；后续 callback 可重新 admission 并触发一次额外 reconcile。
- **安全性：** 当前 keep Network 不会被本次 trim 淘汰；onAvailable re-entry 清除旧 link snapshot；onLost 清理任一 Map 中遗留状态；两个 Map 各自有硬上限。
- **性能影响：** 如果系统同时观察到超过 32 个 Wi-Fi Network 并持续收到被淘汰 Network 的 capabilities callback，可能发生有界重复 admission/reconcile；通常的 STA/AP 网络数量远低于该阈值。未测量真实 OEM 多网络风暴的 CPU/调度开销。
- **评级：** Low / bounded re-admission reconcile cost；不是内存无界或错误删除当前 Network 的缺陷。
- **限制：** 直接执行生产 Filter；NetworkCallback 由 ShadowNetwork/Robolectric 模拟，没有在真机建立超过 32 个活跃 Wi-Fi Network callback 的压力场景。

## 5. 生产隔离

仅新增审计测试、workflow、marker 和报告；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。

## 6. 下一步

继续 U-27：核验 LanNetworkEventFilter 的 membership 与 LinkProperties 双 Map 分离是否会在 callback 顺序交错时产生 stale cache/false refresh，尤其是旧 Network delayed onLost、replacement Network 相同 interface/IP、以及 trim 后迟到 LinkProperties 的组合。U-25 supplementary 不单独修复，留待全量审计后的统一根因归并。
