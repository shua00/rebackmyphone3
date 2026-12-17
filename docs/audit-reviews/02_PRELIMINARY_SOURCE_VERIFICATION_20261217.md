# LAN P2P 第三方审计：02 批固定基线独立初核

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计材料分支：`audit/lan-p2p-third-party-package-20261217`
- 第三方报告：`docs/audit-reports/02_GEMINI_REPORT_RAW_20261217.md`
- 性质：我方跨层源码初核；不构成修复授权或最终统一审计结论。
- 生产代码未修改；未合并、部署、构建 APK、安装或开展真机验收。

## 1. AUD02-01 — PeerRoute/RouteBinding 未独立校验完整 PathVersion

**初核结论：局部 API 契约较弱属实；当前生产准入链路的风险已被更高层校验缓解，不能按第三方描述判为已证实运行时代际混淆。**

固定基线 `LanChatPathRegistry.RouteBinding` 保存 `pathVersion = listener.pathVersion`，但 `isCurrentAndUsable()` 只检查：
- listener 非空且 `listener.isUsable()`；
- route 非空；
- pathFingerprint 一致；
- `route.listenerGeneration == listener.generation`。

该方法自身不直接比较 `pathVersion`。兼容版 `recordVerifiedPeer(..., long)` 也只传入标量 generation；版本化重载接受 socket + generation，未显式接受 PathVersion/ResourceOwner。

但当前生产服务调用链还存在多层校验：
- TrackingService 的 `isCurrentLanChatIngress()` 校验 listener socket、generation、serviceInstanceId、Path Lifecycle 当前性及 listener.isUsable()。
- `admitVerifiedPeerRouteForCurrentIngress()` 在记录 route 前后各校验一次当前 ingress；随后通过 `findCurrentPeerRouteBinding()` 重新取得 binding，并同时要求 `binding.isCurrentAndUsable()` 与 `lanChatPathRegistry.isCurrentBinding(binding)`。
- 主/备用发送边界（例如 `isCurrentLanChatSendBinding()`、`isCurrentLanChatTargetBinding()`、fallback dispatch）也同时检查 binding accessor 与 `registry.isCurrentBinding()`。
- `isCurrentBinding()` 会检查 binding.pathVersion 与 listener.pathVersion 相等，并要求当前 registry listener 就是 binding.listener。

因此报告所述“只比对 long 即可造成跨 Service Epoch 路由被实际发送”的事件序列，没有覆盖当前服务层的二次校验。更准确结论：RouteBinding 的独立 accessor 和旧兼容入口的契约不够强，存在未来调用方误用风险；当前已审查的发送/准入路径没有证明发生代际混淆。暂列 Low/防御性 API 加固建议，不列为已证实 Medium 运行时缺陷。

## 2. AUD02-02 — PathLifecycle 与 DispatchGate 的原子协调依赖外部调用纪律

**初核结论：第三方所担心的调用方遗漏在当前 TrackingService 固定基线中未发生；此项作为已验证通过关闭。**

第三方报告因未收到 TrackingService，只能提出待核验风险。05A 后续提供的完整 TrackingService 已补齐证据。

固定基线 `TrackingService` 的完整路径发布调用：
1. 读取上一份 Path Lifecycle Snapshot。
2. 构建 affected identities 集合，包含 previous snapshot 中全部旧路径 identity 与 next plan 中全部新路径 identity。
3. 调用 `lanDispatchGate.withPathWrites(affected, () -> {...})`。
4. mutation 回调内执行 `lanPathLifecycle.reconcileCompletePlan(paths.paths())`、撤销退役 owner token，并与对应 immutable listener path plan / readiness 一起发布。
5. 离开 write gate 后才执行 `cleanupRetiredLanPathResources()` 等物理清理。

因此当前控制面路径发布确实遵循测试要求的写锁嵌套方式，而且锁集合覆盖旧计划与新计划的 identity 并集。AUD02-02 的“TrackingService 可能在 gate 外调用 reconcile”不适用于固定基线实际实现。仍应保留 API 设计层面的外部编排约束，但本批 B 风险不成立。

## 3. AUD02-03 — 快照指纹以分隔符拼接可能产生歧义

**初核结论：拼接形式属实；碰撞前提尚未证明，暂列 Low 条件性设计风险。**

固定基线 `LanPathLifecycle.reconcileCompletePlan()` 以 `||` 拼接各路径 `snapshotFingerprint()`。而 `LanNetworkPath.snapshotFingerprint()` 内部也使用 `|` 分隔 kind、network.toString、interfaceName、IPv4、prefix 和 broadcast。

所以编码形式本身不是严格的长度前缀/无歧义序列化。是否能在生产中形成两个不同有效路径计划的相同 fingerprint，取决于系统生成的 `Network.toString()` 和 interfaceName 是否允许出现分隔符组合，以及各字段的约束。第三方给出的任意字符串反例没有证明这些字符串可由 Android 网络对象实际产生。

当前没有证据证明 OEM/Linux 网络接口名能在本应用目标环境中构造出该碰撞，也没有复现。暂列 Low/条件性风险；可在未来把 fingerprint 改为长度前缀或结构化 hash，但不应在没有可达性证据时作为阻断修复。

## 4. AUD02-04 — 查询 API 与容量异常原子回滚测试缺口

**初核结论：测试覆盖建议基本成立，Low。**

`getOnlyFreshPeerRouteBinding()` 在测试类中缺少直接调用覆盖；`LanPathLifecycle.reconcileCompletePlan()` 的 MAX_TRACKED_PATHS 超限分支也缺少跨组件“异常后 currentSnapshot 不变”的直接回归测试。

但现有 `LanPathGenerationRegistryTest` 已覆盖 1024 Tombstone 上限，Lifecycle 在创建/退役前先做容量检查，源码顺序支持异常前不部分修改旧快照的预期。当前缺的是更贴近 public API 的回归锁定，而不是已发现的逻辑错误。

建议新增两个独立测试：
1. 0/1/2 个 UNICAST listener 情况下验证 `getOnlyFreshPeerRouteBinding()`，同时证明 BROADCAST_INGRESS 不计入单播数量。
2. 让 Lifecycle 接近 MAX_TRACKED_PATHS，再传入超限完整计划，断言抛异常且 currentSnapshot、revision、旧 PathVersion 全部保持不变。

## 5. 02 批初核结论表

| 第三方编号 | 第三方定性 | 我方初核 |
|---|---|---|
| AUD02-01 | Medium，PeerRoute 仅比对 generation | **局部 API 契约缺口成立；当前生产发送/准入链路由 PathVersion/registry 二次校验兜底，未证实运行时缺陷** |
| AUD02-02 | Medium，Lifecycle/Gate 调用可能失序 | **当前 TrackingService 实际调用正确，风险关闭** |
| AUD02-03 | Low，fingerprint 分隔符碰撞 | **编码形式可改进；生产可达碰撞未证明，条件性风险** |
| AUD02-04 | Low，测试覆盖盲区 | **成立，补充测试建议** |

## 6. 全局关联与后续

- AUD02-01 与 05 批 AUD05-003 都涉及 owner/path readiness 的分层校验，但并非同一个问题；必须区分 accessor 局部状态与 TrackingService 真实发送门禁。
- AUD02-02 已由 05A TrackingService 完整源码补证关闭。
- AUD02-03 需要实际 Android interfaceName/network metadata 可达性测试，不能用任意字符串假设直接定缺陷。
- AUD02-04 可纳入后续测试治理批次，与 01B/01C 的跨语言测试缺口分开统计。

本轮仅新增审计记录；未修改生产源码、未创建修复、未合并、未部署、未构建/安装 APK、未进行真机验收。
