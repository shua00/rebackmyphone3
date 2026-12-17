# U-21 only-fresh route binding 与 Lifecycle 容量原子性验证

- 日期：2026-12-18
- 统一发现编号：U-21
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 结论：原报告指出的两个直接测试覆盖缺口已补齐。当前实现的单路径 fast-path 行为与容量上限 fail-closed 行为均通过专用测试；未发现状态部分提交或错误路由选择。

## 1. 固定基线源码行为

### getOnlyFreshPeerRouteBinding

`LanChatPathRegistry.getOnlyFreshPeerRouteBinding(peer, now)`：
- 空/空白 peer ID 返回 null。
- 遍历当前 listener keys，只统计 UNICAST role；没有 unicast listener 或存在两个及以上 unicast listener 时返回 null。
- 恰有一个 unicast path 时，委托 `getFreshPeerRouteBinding(peer, path, now)`，要求 listener 存在且 usable、peer route 存在、lease 未过期且 route listenerGeneration 与当前 listener generation 匹配。
- BROADCAST_INGRESS role 不构成第二条 unicast path。
- 多 unicast listener 时返回 null 是保守的歧义拒绝；调用者仍可按明确 path 查询单条 route。

### Lifecycle capacity preflight

`LanPathLifecycle.reconcileCompletePlan()`：
1. 先构建并验证完整 identity map，拒绝 null/duplicate。
2. 计算本计划新增的、此前未跟踪的 PathIdentity 数量。
3. 在调用任何 `currentOrCreate()`、`retire()` 或发布新 Snapshot 前，检查 `trackedPathCount + additions <= MAX_TRACKED_PATHS`。
4. 超限时抛出 `IllegalStateException`；容量检查发生在 generation registry mutation 之前。

## 2. 新增直接测试

- `app/src/test/java/com/example/devicefinder/LanOnlyFreshPeerRouteBindingAuditTest.java`
- `app/src/test/java/com/example/devicefinder/LanPathLifecycleCapacityAtomicityAuditTest.java`
- 专用 workflow：`.github/workflows/u21-route-lifecycle-audit.yml`
- marker：`.audit/U21_ROUTE_LIFECYCLE_RUN`

6 个 JUnit 测试方法覆盖：
1. 恰有一条 fresh unicast path 时返回精确 listener/route binding，并确认 broadcast ingress role 不制造歧义。
2. 零条 unicast listener、空 peer ID、空白 peer ID 返回 null。
3. 第二条 unicast listener 出现后 fast path 返回 null，但显式 path lookup 仍可取回原 route。
4. 唯一 route 到期时不返回 binding，且 expired route 被清理。
5. Lifecycle 已跟踪 1024 个 identity 时，以一个新 identity 替换计划中的旧 identity，超限异常发生后 current Snapshot 对象、revision、tracked count、所有原 PathVersion 均保持不变，新增 identity 未被部分分配。
6. 初始计划超过 1024 个 identity 时失败，Lifecycle 仍未初始化，tracked count 保持 0。

## 3. CI 证据

- Run：[50187148993](https://github.com/shua00/rebackmyphone3/actions/runs/50187148993)
- Head：`fa474defe5a1b9fa4172b3ffb3f21497c5e9efa9`
- 状态：`completed / success`
- 唯一 job：`Verify only-fresh route lookup and capacity rollback`，测试、artifact 上传和清理步骤全部终态 success。
- Gradle：JDK17、Gradle8.4；`BUILD SUCCESSFUL in 52s`。
- Artifact：[u21-route-lifecycle-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50187148993/artifacts/17176903719)，ID `17176903719`，SHA-256 `f59638983e15d61af400a8aef52d89a55a264724089034d51e1dcfbaa6a8a932`，保留至 2026-12-31。

## 4. 结论、评级与限制

- **U-21 状态：测试缺口关闭（本轮覆盖范围内）。**
- **评级：Low / Test coverage gap closed；不是已确认运行时缺陷。**
- Lifecycle 容量拒绝路径有 preflight 保证，专用测试验证超限前后状态不变。
- 本轮未测试 `pathGeneration == Long.MAX_VALUE` 时 retirement overflow 的极端异常路径；也未对多线程并发调用做额外压力测试。结论不扩展到所有可能 JVM Error 或不可预期进程中断。
- getOnlyFresh 测试是直接 registry 单元测试，不是 TrackingService 完整发送链、真实 UDP 发送或真机 STA/AP 验收。

## 5. 生产隔离

仅新增审计测试、workflow、marker 和报告；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。

## 6. 下一步

继续 U-22：验证 legacy `setTargets` 是否可保留 pending 状态却带非零 discovery deadline，确认状态字段不一致是否会被实际调度器消费、是否影响恢复/群发语义。U-21 不单独修复，纳入全量审计后的统一根因归并。
