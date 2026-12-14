# LAN 多路径统一修复任务清单

> 范围：仅测试分支 `test/lan-multipath-unified-repair-20261213`。生产分支、生产运行时、设备安装和现场数据均冻结。
> 依据：原始多路径审计 A/B/C；本文件是后续批次唯一任务登记表。历史零散批次只作为证据，不另立平行主线。

## 总体验收原则

- A 多路径发现、B Secondary Listener/AP ingress、C 持久化与网络事件收敛分别验收，不以组件测试替代服务级闭环。
- 发送授权必须绑定当前 Path Version、Listener Lease、Socket 和资源 Owner；IP/SSID/CIDR 本身不构成设备身份或可发送路由。
- 路径失败、撤销或重建不得误伤其他路径；旧 Generation/旧 Worker 不得撤销新资源。
- 无空闲轮询、无无界并发、无额外发现风暴；不新增第三方运行时依赖。
- 每批提交后等待 Build APK workflow 的全部适用 jobs completed/success；仅当 detect-android-changes 成功判定无 Android 输入变化时，build 才允许 skipped，且不得将 skipped 记作构建成功。不得只看单个测试或提交状态。

## A. 完整多路径发现

| 批次 | 任务 | 验收标准 | 状态 |
|---|---|---|---|
| A1 | 审计群发发现入口、完整 Path Plan 来源、主/次路径任务生成及发送授权 | 调用链与缺口已明确；后续按 A2/A3 落地并服务级验证 | 已完成（审计） |
| A2 | 完整 Path Plan 上有界并发 HELLO 调度 | 每条有效路径独立使用自己的 Lease/Socket/广播地址；有界、去重、超时；不借用主 Socket | 已完成（实现+服务级调度测试+完整 CI） |
| A3 | HELLO→ACK→Challenge→Registry→群发目标服务级闭环 | 认证必须绑定当前 nonce/ingress Lease/Socket/Generation；当前 Peer×Path Route 才能授权群发；路径失败隔离 | 已完成（服务级 admission/dispatch 测试+完整 CI） |
| A4 | 发现任务与路径撤销/重建竞态 | 旧 Generation 任务失效；旧异步结果不能发布 Route 或清理新资源 | 已完成（同指纹计划替换竞态+路径移除重建服务级测试+完整 CI） |

## B. Secondary Listener 与 AP wildcard ingress

| 批次 | 任务 | 验收标准 | 状态 |
|---|---|---|---|
| B1 | Socket 创建/接口绑定测试 seam 审计与设计 | 可注入创建、绑定、失败；生产默认仍绑定精确 Network/接口，不弱化安全约束 | 已完成（Network binder seam + 精确绑定/失败关闭测试） |
| B2 | 服务级 ingress 收包闭环 | wildcard ingress 仅接收认证 peer.hello；持久化成功后通过同 Path Version 的 UNICAST Lease 回复 ACK/Challenge | 已完成（服务级非 HELLO 拦截 + 同 Path Version UNICAST 回复 Lease 测试） |
| B3 | stop、worker finally、owner revoke 并发竞态 | 旧实例 compare-and-remove；旧 finally 不删除新实例/端口/Lease | 已完成（Owner revoke、Socket close、Instance compare-remove 顺序与旧代隔离测试） |
| B4 | BindException 与重试恢复策略 | 端口占用、瞬时绑定失败、路径撤销分类明确；恢复有界且可测试 | 已完成（BindException 进入有界指数退避，不永久禁用 AP ingress retry） |


## B1–B4 完成说明

- **B1 Socket seam 与 fail-closed：** `LanSocketBinding` 已提供 package-private `AndroidDatagramSocketBinder` 注入 seam；生产入口仍固定使用真实 `Network.bindSocket`。`LanSocketBindingBroadcastListenerTest` 验证绑定的是 Path Snapshot 中精确 Network、Network bind 先于 wildcard port bind，Network bind 失败时不继续绑定；AP candidate 保持 exact-address UNICAST，独立 wildcard ingress 必须先通过完整路径快照策略。
- **B2 服务级 ingress 收包边界：** `TrackingService.handleSecondaryLanRealtimePacket()` 是生产 secondary receive-loop 使用的 package-private seam。`handleAuthenticatedLanPacket()` 对 `BROADCAST_INGRESS` 强制 `LanChatBroadcastIngressPolicy.allowsFrameType(type)`，只允许 `peer.hello`；其他 authenticated chat/ACK frame 在入队、持久化和 ACK 前被拒绝。新增 `TrackingServiceSecondaryIngressIntegrationTest`，经真实服务 packet handler 输入已认证 `chat.message`，断言没有创建 pending receive 或 Peer Route。已有 `LanChatDispatchContextTest.broadcastIngressResolvesOnlySamePathVersionUnicastReplyLease` 验证回复必须取得相同 Path Version 的 UNICAST Lease；`captureUnicastReplyContext` 不把 wildcard ingress Lease 转成发送权限。
- **B3 生命周期并发边界：** `LanChatListenerInstance` 的 Socket/Thread attach 受 stop/Owner active 检查；`requestStop()` 先 revoke 共享 Resource Owner。`LanChatListenerRuntime.remove()` 与 `removeInstance()` 按 Lease/Instance 对象身份 compare-and-remove。服务 stop 和 worker finally 均先撤销 Owner/Lease，再 close Socket，最后移除 Instance；AP ingress 端口使用 fingerprint + 端口值 compare-remove，旧 finally 不可释放不同端口的新分配。已有 Runtime/Instance/PathGeneration tests 与 A4 延迟旧清理测试共同覆盖。
- **B4 绑定失败恢复：** Secondary UNICAST bind/receive 失败仍只在 Path Version、Owner 和计划仍 current 时调度重试。修正 AP wildcard ingress 的 `BindException` 处理：之前它将 `retryAllowed=false`，使端口暂时占用后不会自动恢复；现在同样进入 AP ingress 专属指数退避，5 秒起步、三级增长、最大 300 秒，任务执行前重新校验 Service/Path Version、Ingress Port 与计划，路径撤销时不重试。成功 READY 后清除失败计数。
- **新增服务级测试：** `TrackingServiceSecondaryIngressIntegrationTest` 验证 AP wildcard ingress 的生产 handler 对非 HELLO authenticated frame fail-closed；新增 Python contract assertions 覆盖同 Path Version UNICAST 回复、teardown 顺序、compare-and-remove 和 BindException retry；原有 Java tests 覆盖精确 Network binder、绑定失败关闭、Owner revoke、Lease/Instance 替换及退役后上下文失效。
- **验收边界：** B 的代码/服务级模拟与完整 CI 不证明所有 OEM hotspot 驱动都能实际投递 wildcard 广播；仍需将来按用户明确安排的真机现场验收确认 AP 广播可达性。没有放宽源地址、帧类型、路径 Generation 或发送 Lease 校验。
- 本批只修改测试分支；未合并生产、未部署、未安装 APK、未改真机数据，也未安排真机测试。

## C. SQLite 兼容语义与网络事件收敛

| 批次 | 任务 | 验收标准 | 状态 |
|---|---|---|---|
| C1 | SQLite 单 Peer 兼容行读写及恢复调用链审计 | 明确 SQLite 兼容提示与 Peer×Path Registry 的权威边界 | 已完成（审计+单行/多路径隔离回归测试） |
| C2 | 服务重启后的重新认证 | 持久化 endpoint/peer 不能直接授予发送权；当前路径重新验证后才建立 Route | 已完成（跨 Service Epoch 持久化恢复拒绝+重新认证服务级测试） |
| C3 | VPN/MOBILE/default Network 变化与跨 callback Path Set 收敛 | Generation 与 Wi-Fi Path Reconcile 保持独立语义；跨 callback 只执行必要的完整 Path Set 重读 | 已完成（快照/过滤回归 + 服务级共享协调器 + 完整 CI） |
| C4 | 多候选路径逐条验证与 Generation 隔离 | 候选独立成功/失败；单路径变化不影响其他路径；旧 Generation 不恢复为可发送 Route | 已完成（候选冲突隔离实现+多路径 Generation/Route 服务级生命周期测试） |



## A4 完成说明

- **发现任务去重竞态已修复：** 旧逻辑使用 Path Fingerprint + Plan 诊断指纹作为 pending key。两个不同的不可变 Plan 实例在拓扑指纹相同时会碰撞：旧任务仍排队时，新 Plan 的同路径任务被误判为重复；旧任务执行时又因 Plan 实例已替换而退出，造成新一代路径没有发现任务。
- **Plan 实例身份独立化：** `LanChatListenerPathPlan` 增加单调递增的进程内 `instanceToken`。发现任务 key 改为 Path Fingerprint + Plan instance token；旧任务的 finally 只移除自己的 token，不能释放或覆盖新 Plan 的 pending 状态。该 token 仅用于本进程任务身份/去重，不进入协议、不作为 Peer 身份或路径授权。
- **确定性队列竞态测试：** 扩展 `TrackingServiceSecondaryDiscoverySchedulingTest`，先占满两个 probe worker，再分别排入旧/新 Plan 的同路径发现任务。两 Plan 的诊断指纹相同，但新任务仍能独立排队；释放旧 worker 后，旧任务只清理旧 token，新任务 pending 状态保持；最后两任务都在没有 Listener 资源时安全退出。没有增加轮询、无限队列或额外线程。
- **路径移除/重建与旧异步结果测试：** 新增 `TrackingServicePathGenerationRaceTest`。同一 Path Identity 被完整移除再重新加入后，Generation 必须递增；旧 Owner 失效，旧 ACK 无法向 Registry 提交 Route；旧 Lease/Instance 的延迟 compare-and-remove 不能删除新一代 Listener；新一代 ACK 仍可正常建立当前 Route 并成为群发路由。
- **沿用既有所有权边界：** `LanChatListenerRuntime.remove(Lease)` 和 `removeInstance(instance)` 继续按对象身份 compare-and-remove；路径撤销时的 Path Version、Service Epoch、Listener Lease、Socket 和 Resource Owner 校验保持原有严格条件。未放宽发送授权，也未让旧任务转用新 Plan 资源。
- **完整 CI：** Run #3637（`49178024038`）在提交 `718a6819d493d07f03752841dc76d81882dfe45e` 上 `completed / success`，10/10 jobs 成功；包含 Python、Windows Socket/生命周期、三节点模拟器、Armbian package，以及 Android 单元测试和 Debug/Release APK 构建。
- 本批仅修改测试分支；未合并生产、未部署、未安装 APK、未改真机数据，也未安排真机测试。CI 成功不等于 AP/STA 真机现场验收；A/B/C 其他未完成批次状态不变。



## A3 完成说明

- **协议边界已确认：** 对本机 HELLO 的 peer.ack 是 challenge response，不是无条件的“发现即可信”。只有匹配仍有效的 pending nonce，并通过 LanPeerChallengeAckPolicy 的 ingress path、captured socket/generation/resource lease、Peer ID、source port 及定向 endpoint 校验，才进入异步持久化和 Route admission。
- **HELLO 接收端保持 suspect/verified 分离：** peer.hello 先经 observePeer() 持久化为观察记录；只有精确 ingress Lease 仍 current，且同一路径存在可回复的 UNICAST Lease，才发送 peer.ack。BROADCAST_INGRESS 不获得发送权限，也不借用主路径 Socket。
- **唯一服务级 Route 提交边界：** TrackingService.admitVerifiedPeerRouteForCurrentIngress() 在 ACK 持久化后，先校验精确 Path/Socket/Generation 当前性，再调用 LanChatPathRegistry.recordVerifiedPeer()，随后重新校验 Listener epoch，并按 Peer + Path + Socket + Generation + Endpoint 取回 current binding。任何阶段失效都不返回 admission success。
- **群发路由读取统一：** resolveCurrentPeerRouteForDispatch() 现在被 route freshness 检查、固定目标路由解析和 hasFreshLanChatPeerRoute() 共用。群发 payload 的多 Listener 路径只使用 Registry 中当前已验证的 Peer×Path binding；SQLite lan_peers 单 Peer 行仍是兼容提示，不是多路径权威状态或多 Listener 发送授权。原有单 Listener fallback 仍受精确 Generation、Listener 数量和 subnet 校验限制。
- **多路径隔离：** 同一 Peer 可在 STA/AP 各自保存独立 Route；撤销 AP 不清除 STA；旧 Socket/Generation 的延迟 ACK 不能覆盖替代 Listener 的 Route。路径绑定失败只拒绝该路径，不以 Peer-wide cache 或数据库兼容行补发。
- **消息收件人语义保持分离：** peer challenge 成功只建立可复用 Peer×Path Route，不会把新 Peer 追加入已存在的 Outbox recipient snapshot。首次发现窗口内的消息级目标仍须由该消息的 authenticated chat.ack / 分片 ACK 进入持久化目标账本，避免把“路由已验证”误当成“该消息已投递/应追加目标”。
- **新增 TrackingServicePeerRouteAdmissionIntegrationTest：** 覆盖 secondary-only Route 可成为群发 dispatch binding、同一 Peer 的 STA/AP 双路保留、撤销单路不影响另一路、旧 Listener Generation ACK 拒绝、无 outstanding challenge 的 ACK 不建 Route；并断言未认证前不能解析出可发送目标。现有 LanPeerChallengeAckPolicyTest、LanChatPathRegistryTest 与 Python 源码契约测试共同覆盖 nonce/ingress admission 顺序及多路径注册语义。
- **完整 CI：** Run #3633（49175946895）在提交 9b195c279ea2e9f83952e568dd22af8340e39b0b 上 completed / success，10/10 jobs 成功，包含 Python、Windows Socket/生命周期、三节点模拟器、Armbian package、Android 单元测试及 Debug/Release APK 构建。后续任务登记/测试同步提交会再次触发完整 CI。
- 本批仅修改测试分支；未合并生产、未部署、未安装 APK、未改真机数据，也未安排真机测试。CI 通过不等于 AP/STA 真机现场验收；A4、B、C 仍保持未开始。


## C1–C4 完成说明

- **C1 SQLite 权威边界：** `LanChatStore.lan_peers` 以 `peer_id` 为主键，最多保留一个 Peer-wide 兼容行；`observePeer()` 只记录 HELLO 观察，`upsertPeer()` 只写入一次 challenge 验证后的单行 endpoint/path/listener hint。该行不表达 STA/AP 多路径并存，也不能替代 `LanChatPathRegistry` 的 Peer×Path RouteBinding。多 Listener 群发目标和发送授权从 Registry 当前绑定读取；SQLite endpoint 只作为固定收件人身份快照/定向 challenge 候选。唯一兼容 payload fallback 仍限定为单个当前 UNICAST Listener、精确 Path/Generation/Service Epoch/endpoint 与有效 admitted marker，不扩展为多路径权威状态。新增 `LanChatStoreCachedRouteTest.onePeerCompatibilityRowCannotRepresentThePeerPathRegistry`，验证 SQLite 仍只有一行而 Registry 同时保留 STA/AP 两条 Route。
- **C2 服务重启重新认证：** `verified_route_admitted` 是 Registry admission 后的持久化提示，不是启动恢复指令。`hasFreshVerifiedPeerRoute()` 还要求完全匹配 `verified_listener_instance_id`、Path Fingerprint、Listener Generation、endpoint 与未过期 Lease；新的 `TrackingService` 拥有新的 `serviceInstanceId`，且新进程的 `LanChatPathRegistry` 从空状态开始，不从 SQLite 重建可发送 Route。新增 `TrackingServicePeerRouteAdmissionIntegrationTest.persistedRouteMarkerFromPreviousServiceCannotRestoreDispatchAfterRestart`：关闭并重开 SQLite 后，旧 Epoch marker 仍可留存，但 replacement Service 无法解析发送 Route；只有向新 Listener 完成新一轮 Route admission 后才恢复可发送状态。
- **C3 VPN/MOBILE/default Network 收敛：** `DefaultNetworkCallback` 的默认路由 Generation 变化只触发完整 Wi-Fi LAN Path Set 重新评估；API 23+ 不因 mobile/VPN 成为 Internet default 就直接清空所有已验证 LAN Peer。`WifiLanNetworkCallback` 由 `LanNetworkEventFilter` 按 Wi-Fi LAN membership 与完整 LinkProperties（接口、地址、路由）语义变化去重；VPN membership 被排除，重复 capabilities/link 回调不会重复枚举。完整快照保留仍存在的 Wi-Fi STA/AP Path Identity/Generation，只撤销真正消失或变化的路径。新增 `LanNetworkSnapshotBuilderTest.mobileDefaultAndVpnOverlayRetainUnderlyingWifiAndIndependentApPath`，覆盖 mobile default + VPN overlay + Wi-Fi STA + unrepresented AP；既有 `LanMultiNetworkLifecycleStressTest` 覆盖 VPN callback burst、STA overlap/late loss、AP 路径保留及无变化事件收敛。
- **C4 多候选逐条隔离：** 修复 `LanTransferPathSet.select()` 原先对任一未表示接口候选的无效/冲突都抛异常、导致整个 Path Set 失败的问题。现在候选逐条执行地址/前缀/广播校验；与 Android 已表示路径重叠的候选单独拒绝；两个未表示候选互相重叠时只拒绝冲突双方；同一 Path Identity 出现不同快照时只拒绝该 Identity。其他独立候选与 Android Wi-Fi 路径保留。`LanPathLifecycle` 继续按 Path Identity 独立分配 Generation，`LanChatPathRegistry` 按 Peer×Path 保存 Route。新增 `LanTransferPathSetTest` 覆盖冲突 pair 与独立候选并存；新增 `LanMultiNetworkLifecycleStressTest.independentlyAdmittedCandidatesKeepSeparateGenerationsAndRoutes`，验证一条候选移除/重建不会误伤另一条已验证路径，旧 Generation Route 不复活，新 Generation 必须重新认证。
- **测试/验收边界：** C1–C4 新增持久化、Service Epoch、Network snapshot 和多路径 Generation 测试；C3 的事件收敛使用真实生产快照构建器/事件过滤器与 Path Lifecycle 组合验证，不等同于 OEM Android 真机网络切换验收。没有数据库迁移、真机数据清理、生产合并或 APK 安装。
- **C 完整 CI 验收：** Run #3655（`49183971334`）在提交 `be6e288ca747ccfe8a686e972193d09633fc791a` 上 `completed / success`，10/10 jobs 全部成功；包含 Android `build`（Gradle 构建、APK variants 标记与上传）、Python 通信服务、Windows Socket/生命周期、三节点模拟器及 Armbian package 验证。该 Run 是 C1–C4 代码与测试提交的完整 CI 证据。
- 本批只修改测试分支；未合并生产、未部署、未安装 APK、未修改真机数据，也未安排真机测试。C 的代码/服务级测试与完整 CI 已通过；C3 的 OEM 网络切换行为及 A/B AP/STA 多路径仍不属于本次 CI 的真机验收范围。


## C3 补充：跨 callback Path Set Reconcile 完成说明

- **根因与 baseline：** 服务级 callback 交错测试确认，Default Network Generation 变化与 Wi-Fi membership callback 使用不同 maintenance key 时，会先后触发两次完整 Path Set capture。问题不在 `LanPathLifecycle.reconcileCompletePlan()` 的幂等性，而在两个入口分别读取完整拓扑。
- **共享协调器：** `requestLanPathReconcile(reason)` 统一接收 Default Network Generation 变化、Wi-Fi membership/LinkProperties 变化、热点/共享网络广播及发送路径校验请求。采用现有 `lanChatScheduler` 的 100ms 固定窗口 debounce；待执行事件合并原因，执行中事件最多要求一次后续完整重读；没有空闲轮询或新增常驻线程。维护队列拒绝时只进行一次事件关联的延迟重试。
- **语义分离：** `lastPeerRouteGeneration` 与 `refreshPeerRoutesForNetworkChange()` 仍独立读取、比较和推进 Default Network Generation；只有真实 Generation 变化才请求共享 Path Reconcile。Wi-Fi 事件仍先经 `LanNetworkEventFilter` 判断 membership 与完整 LinkProperties 变化，过滤重复/非 LAN 相关事件。没有把两种 callback 简单改成同一个 maintenance key，也没有丢失 API 21–22 的 default-route 兼容处理。
- **单次快照发布：** 共享任务最终进入 `refreshWifiLanTransport()`，在 `lanPathReconcileLock` 内 capture 一份完整不可变 `LanTransferPathSet`，并由同一快照供 Chat Listener 与 Transfer TCP Listener 消费。保留 `LanDispatchGate` Path Write Gate、`LanPathLifecycle.reconcileCompletePlan()`、Path Generation、Listener Owner/Lease 与锁外物理资源清理边界。
- **不完整快照与销毁：** Path Set capture 失败时不发布空拓扑、不推进 Path Generation、不撤销最后一份完整计划；Service destroy 先设置销毁 fence，再取消 coordinator pending future 和原因集合，迟到回调不能重新调度或发布。
- **服务级测试：** `TrackingServiceCrossCallbackReconciliationTest` 覆盖 Default Network + Wi-Fi callback 交错只 capture 一次、VPN Generation 单独变化、STA/AP membership burst 合并、协调执行期间连续事件最多一次 follow-up、不完整快照保留 Path Version/revision、Generation 不变不触发 capture、Service destroy 取消待执行任务及原始私有快照方法边界。同步更新 `TrackingServiceLifecycleTest.wifiLanCallbackBurstUsesSharedPathReconcileCoordinator`，以及 Python hotspot/network/transfer 源码契约，避免继续绑定旧的直接刷新调用形式。
- **完整 CI：** Run #3676（`49199947677`，attempt 2）在提交 `5331d2c1b09c93177bede9faa37b66d89fbe6b9e` 上 `completed / success`，10/10 jobs 全部成功。Android `testDebugUnitTest`、Debug APK、Slim Release APK 均成功；Python、Windows Socket/生命周期、三节点模拟器与 Armbian package 验证均成功。第一次 Android job 遇到 Maven Central HTTP 429，单独重跑 build job 后成功；最终成功结果包含完整 Android 构建，不是仅靠非 Android jobs 通过。
- **构建产物：** APK Artifact `16712636701`，878,486 bytes，SHA-256 `965c777e3e76d3281f0f449efaa73ec635e698e72d19782cdc29a00f3aa1cfe9`；Armbian Artifact `16712221565`，123,259 bytes。仅记录 Artifact 元数据，未下载、安装或部署。
- **验收边界：** C3 的服务级交错、协调与生命周期代码测试及完整 CI 已通过；VPN/STA/AP 的 OEM 真机回调顺序、实际无线拓扑与现场广播可达性仍未现场验收。本批仅修改测试分支；未合并生产、未改生产运行时代码、未启动 D、未安装 APK、未修改真机数据。

## 已有证据归档（不等于主线完成）

- Secondary Paths HELLO 调度已有实现与 CI 证据：Run 49126924617。
- 多个未表示接口候选的 IPv4/prefix/broadcast 校验、按 Path Identity 去重及冲突 fail-closed 已有 CI 证据：Run 49128180322。
- 固定收件人未 ACK 的有限快速发现恢复已有 CI 证据：Run 49133004114。
- Listener Runtime 的 Lease/Instance identity、compare-and-remove、Path Resource Owner 已有组件实现；旧 Listener finally 测试修正后 CI：Run 49141824367（10/10 jobs success）。
- 上述证据均不替代 A3、B2、C2 的 TrackingService 服务级闭环，也不代表真机验收。

## A1 初始审计观察（待本批次补齐）

- 群发消息的发现由 `shouldDiscoverPeers` 受 `LanChatRetryPolicy.shouldRunPeerDiscovery(...)` 和 `peerDiscoveryInFlight` 限流；任务进入 `lanChatProbeExecutor`，先验证主 Listener Socket/Generation，再执行主广播和次路径发现。
- 主路径广播地址目前来自 `preparedBroadcastAddress` 或 `getWifiBroadcastAddress()`，并以主 Listener 的 `socketDispatchContext` 发送；这是主路径发现，不代表完整 Path Plan。
- 次路径通过 `sendCurrentSecondaryPathPeerHellos()` 读取 volatile `lanChatListenerPathPlan` 的 `secondary()`，逐条查找 `BROADCAST_INGRESS` 之外的 `UNICAST` Instance/Lease/Socket，并验证 `isCurrentSecondaryLanChatListener()` 后发送；每条路径使用自己的 Path Fingerprint/Generation、dispatch context 和 nonce。
- `refreshLanChatListenerPathPlan()` 在 `lanPathReconcileLock` 下构造 `LanChatListenerPathPlan`，再在 `LanDispatchGate.withPathWrites(affected)` 内与 `LanPathLifecycle.reconcileCompletePlan()` 一起发布；不完整快照保留上一次完整计划。`reconcileLanChatSecondaryListeners()` 从 primary + secondary 完整列表安排次路径 Listener 和独立 wildcard ingress。
- 已确认的调度缺口：群发发现 worker 在入口处要求主 Socket 仍 current；若主 Listener 在任务执行前失效，即使某个次路径 Lease 仍有效，该轮次也直接返回，次路径 HELLO 不会执行。此行为需在 A2/A4 明确是否允许“主路径失效但次路径独立可用”的发现。
- 另一个验证缺口：次路径计划在 worker 内重新读取，非群发时捕获的同一 Path Plan 快照；虽然逐路径重新验证 Instance/Lease/Generation 可阻止旧资源发送，但尚无 TrackingService 测试证明一次发现窗口只消费同一完整计划，且每条有效路径恰好得到独立发现任务。
- 主广播地址解析或主广播外层异常发生在次路径调用之前；异常会进入外层 catch，导致该轮次跳过次路径发现。每个端口的 send 异常虽单独捕获，但主广播准备阶段异常仍可能短路次路径。这是 A2 的明确修复/测试目标。
- `reconcileLanChatSecondaryListeners()` 基于 `plan.primary()+plan.secondary()` 生成完整路径集；次路径 UNICAST listener 和 wildcard ingress 是分开的资源角色。已有组件级 Lease/Generation 保护，但尚无 A3 的服务级握手闭环。
- A1 结论：完整 Path Plan 已存在并发布；次路径 HELLO 已实现，但调度仍被主 Listener 健康状态及主广播准备/异常路径耦合，且发现任务未捕获单一计划快照。A1 审计完成；不把现状判为 A 主线完成。

## 批次执行记录

| 批次 | 提交 | CI | 结论 |
|---|---|---|---|
| A1 | 5a533333（任务登记）及本次审计更新 | 基线 Run 49141824367：10/10 success；本次仅文档更新未产生 workflow run | 审计完成；发现主 Listener/主广播短路次路径的耦合，转 A2 修复 |
| A2 | 525d360a / e5852e2a / fc0c24e8 / 7501956c / 70fb6738 | Run 49148207557：10/10 jobs completed/success | 完成；次路径独立有界调度，不再受主路径 Listener/广播准备/发送异常短路；未做真机验收 |


## A2 完成说明

- `TrackingService` 在发现窗口开始时捕获同一个不可变 `LanChatListenerPathPlan`，并在主路径 challenge ingress 注册及主广播 worker 之前，逐条为 secondary path 提交独立任务。
- 次路径任务使用各自 UNICAST Listener、Socket、Lease、广播地址和独立 nonce；不借用主 Socket。执行器为 2 个工作线程、64 项有界队列；按 Path Fingerprint + 捕获计划指纹去重。
- Worker 执行前要求捕获计划仍是当前计划实例，并重新校验路径仍在计划中、Listener Instance/Lease/Socket 仍 current。路径计划被替换后，旧任务直接退出，不转用新计划资源。
- 主 Listener 失效、主路径广播地址解析失败、主路径发送异常或主 challenge ingress 注册失败，都发生在次路径任务已经独立排队之后，不再阻断次路径任务。
- 新增 `TrackingServiceSecondaryDiscoverySchedulingTest`，验证无主 Listener Socket/Lease 时仍为两条次路径分别排队，并验证同指纹的新计划不能被旧任务接管；同步更新 Python 源码契约测试。
- 首次 CI Run 49147852126 发现旧 Python 契约测试仍绑定旧 helper 名称，已随实现边界更新；修正后的 Run 49148028752 Python 校验成功，Run 49148207557 完整 10/10 jobs 成功（含 Android `testDebugUnitTest`、Debug/Release APK 构建和 Python/Windows 验证）。
- 本批只修改测试分支；没有合并生产、部署、安装 APK 或安排真机测试。CI 通过不代表 AP/STA 真机多路径现场验收完成。


## D. 自动化测试体系完善（真机测试最小化）

### 目标与执行原则

- 将自动化测试作为主要缺陷发现手段；真机只验证自动化环境不能可靠证明的 OEM 网络栈、无线拓扑和系统生命周期行为。
- 不以测试数量、源码命中或 CI 绿灯代替行为覆盖；每项需求必须标注测试层次、可观察结果和证据边界。
- 优先扩展现有 JUnit/Robolectric、真实 Socket、多节点模拟器和 Python/Windows 集成测试，不为覆盖率引入平行测试框架或第三方运行时依赖。
- 所有批次仅在测试分支执行；不合并生产、不部署、不安装 APK、不清理设备数据、不启动 D。

### 测试层次与真机边界| 层次 | 自动化职责 | 真机必要性 |
|---|---|---|
| L1 静态/源码契约 | 关键安全边界、禁止旧入口、协议字段与依赖约束；只作辅助证据 | 否 |
| L2 单元/状态机 | Generation、Lease、Peer×Path、过滤、去重、超时、重试预算 | 否 |
| L3 服务级集成/并发 | TrackingService 真实 handler、跨 callback、异步 worker、资源撤销、ACK/Route admission | 否 |
| L4 多实例端到端/故障注入 | 多独立节点、真实 UDP/TCP Socket、发现、普通消息、ACK、分片、群发、丢包/乱序/延迟 | 通常否 |
| L5 Android 平台/OEM | ConnectivityManager 实际回调、VPN/STA/AP、后台冻结、无线驱动投递 | 仅保留自动化无法证明的专项真机验证 |

### 第 1 批：现有测试资产盘点与缺口审计

状态：已完成（基于当前任务登记及关键测试源码抽样审计；不是全仓测试文件逐个计数）。

已核查的关键证据：
- `TrackingServiceCrossCallbackReconciliationTest`：覆盖共享 debounce、跨 callback 合并、执行中 follow-up、不完整快照保持 Path Version/revision、destroy 取消 pending；但测试 seam 返回空 `LanTransferPathSet`，主要证明协调/调度边界，不证明真实非空快照被 Chat 与 Transfer 双消费者一致应用。部分断言依赖 250ms 睡眠。
- `LanMultiNetworkLifecycleStressTest`：组合生产 `LanNetworkEventFilter`、`LanPathLifecycle`、`LanChatPathRegistry`，覆盖 STA/AP/VPN、迟到 loss、候选冲突、Generation 和资源计数；但 Harness 自己模拟资源创建/退役，不等同于 TrackingService 生产资源协调闭环。
- `TrackingServicePathGenerationRaceTest`：覆盖 Path 移除/重建、旧 ACK 拒绝、旧 Lease/Instance compare-and-remove 不误删新资源；测试直接调用 Route admission seam，不覆盖线上 UDP 收包到持久化/ACK 的完整链路。
- `TrackingServicePeerRouteAdmissionIntegrationTest`：覆盖服务级 Route admission、STA/AP 双路、单路撤销、旧 Generation ACK、Service Epoch 持久化恢复边界；部分场景直接构造 Registry 状态，不能替代真实协议收包。
- `TrackingServiceSecondaryIngressIntegrationTest`：覆盖生产 secondary packet handler 对 wildcard ingress 非 HELLO 帧 fail-closed；但不是完整 socket receive-loop 与远端节点端到端验证。
- `TrackingServiceSecondaryDiscoverySchedulingTest`：覆盖次路径独立任务排队和 Plan 实例身份；仍需与多实例真实 Socket 发现闭环区分。
- 当前测试资产已包含 Python/Windows Socket 生命周期、三节点模拟器和 Android Gradle 测试/构建；CI 汇总通过不自动证明各场景的端到端覆盖。

已确认的覆盖断层：
1. C3 协调器测试的快照替身为空 Path Set，缺少“同一份非空不可变快照被 Chat 与 Transfer 两个生产消费者采用”的直接断言。
2. 多网络 Stress Harness 与 TrackingService 服务级测试分开，缺少一条测试证明从真实事件入口、完整快照构建、Path Lifecycle、Listener/Lease 资源发布/撤销到最终 Route 的闭环。
3. 已有 ACK/Route admission 测试较多，但从真实 DatagramPacket/Socket ingress 到分片接收、持久化、ACK 出站的完整跨组件证据仍需逐条盘点。
4. 三节点模拟器已有资产，但必须确认它实际运行生产协议/服务端逻辑、使用真实 Socket 与独立持久化状态；否则只能作为模型测试，不能标记为真实多节点 E2E。
5. 长消息（如 8700 bytes / 29 fragments）、丢包/乱序/重复/超时、部分 ACK 与恢复，需要形成稳定、可重复的自动化矩阵。
6. C3 coordinator 的 maintenance executor 拒绝重试需要有限预算；不得无限每 250ms 自我调度。该项属于已知实现风险，列入第 2 批。
7. 若测试依赖固定 Thread.sleep 判断异步任务“不会再发生”，优先改为可控 Scheduler/Clock、Latch 或可观测队列边界，降低时序抖动。

### 第 2 批：C3 非空快照与资源发布闭环补强

状态：已完成（测试分支服务级测试 + 完整 CI 通过；不代表 OEM 真机网络验收）。

实现与验证：
- **非空 Path Set 经过生产协调入口：** `TrackingServiceCrossCallbackReconciliationTest.nonEmptyPathSetIsPublishedToChatAndTransferDiscoveryAsOneVersion` 通过 `refreshWifiLanTransport()` 触发完整共享协调路径，测试替身仅控制捕获到的不可变快照，不替代 Chat/Transfer 消费实现。
- **Chat 消费验证：** 非空快照发布为 `LanChatListenerPathPlan`，主路径身份与捕获快照一致。
- **Transfer Discovery 消费验证：** 真实本机 IPv4 接口上启动 Discovery 资源，确认其 Path Generation 与 Chat 一致；快照指纹与捕获路径一致。
- **Transfer TCP Listener 消费验证：** 使用真实本机 TCP Socket 和系统分配临时端口（port 0），确认 Listener 已运行、绑定捕获的本机地址，并持有相同 Path Generation。
- **不完整快照保护：** 注入 Path Set capture 失败后，断言原 Discovery/TCP Listener 对象仍保留、两个 Owner 仍 active、TCP 仍运行、Path Generation 不变；不发布空拓扑或撤销最后一份完整资源。
- **同一 Path Identity 的 LinkProperties 变化：** 变更接口地址但保留逻辑 Identity，断言 Chat Plan 更新地址、Path Generation 不变、Discovery 保留原运行实例并更新快照指纹；旧地址 TCP Listener 关闭且 Owner revoked，不留下旧 Listener。
- **测试边界与可重复性：** 凭据通过包内测试 seam 注入，生产仍调用原安全凭据加载方法；TCP 测试使用临时端口，生产仍使用默认端口。若 CI 没有可绑定的 site-local IPv4 接口，测试明确失败，不允许 Assumption skip。原 C3 协调测试的 3 处 `Thread.sleep(250ms)` 已改为有界事件队列等待。
- **既有竞态测试稳定化：** 完整回归发现 `TrackingServiceSecondaryDiscoverySchedulingTest.replacementPlanCanQueueWhileOldSameFingerprintTaskIsStillPending` 原先假设释放一个线程后另一个 queued task 会保持 pending，实际线程池可能连续执行两个任务。测试已改为在旧任务与替代任务之间插入可控 FIFO barrier，并在第二 worker 保持阻塞时确认旧 token 单独清理；完成 barrier 后再释放第二 worker。没有改动生产调度逻辑。
- **完整 CI：** Run #3689（`49217063386`）在提交 `92df68ae5e9c0a024a1befde6df2f334d30c3c11` 上 `completed / success`，10/10 jobs 全部成功；Android `testDebugUnitTest`、Debug APK、Slim Release APK 均成功；Python、Windows Socket/生命周期、三节点模拟器和 Armbian package 验证均成功。
- **CI 过程中的失败与修正：** Run #3685（`49215429265`）发现上述既有次路径调度测试失败，定位为测试对共享线程池中间调度状态的错误假设；经 FIFO barrier 重构后由 #3687/#3688/#3689 回归。#3689 是包含 Chat Path Plan 精确快照指纹断言的最终代码版本完整通过证据。
- **验收边界：** 本批证明服务级非空快照、Chat/Transfer Discovery/TCP Listener 的资源发布与保留/退役语义；没有证明远端设备 UDP 广播可达、TCP 文件传输协议端到端互通、Android OEM ConnectivityManager 回调顺序、VPN/STA/AP 真正无线切换或系统后台冻结。没有真机测试、没有安装 APK、没有生产合并/部署。
### 第 3 批：有界调度与故障注入

状态：已完成（测试分支服务级故障注入 + 完整 CI 通过；不代表 OEM 真机网络验收）。

实现与验证：
- **有限重试预算：** 'LAN_PATH_RECONCILE_MAX_REJECT_RETRIES' 固定为 2，含义是首次 maintenance executor submission 失败后最多再重试 2 次（总计最多 3 次提交尝试）；重试延迟为 250ms。预算只属于当前一组待处理网络事件，不是周期任务。
- **保留真实 dirty state：** executor 拒绝时恢复本次提交捕获的原始事件原因；不再用通用的 maintenance queue retry 覆盖原因。预算耗尽后保留待处理原因、标记 retry exhausted、清空 pending future 并停止自我调度。
- **事件驱动恢复：** 预算耗尽后只有新的真实网络回调调用 requestLanPathReconcile() 才重置预算并重新排程；新的回调与已有 dirty reasons 合并，重试读取当前完整系统快照，不使用旧事件携带的过期拓扑。
- **拒绝窗口内事件合并：** 若新事件在 executor submission 尚未返回时到达，拒绝后的有限重试会消费合并后的全部 dirty reasons；清除重复 follow-up 标记，避免成功重试后又无意义地进行第二次完整 Path Set capture。
- **调度器自身拒绝：** 若 lanChatScheduler 不接受任务，保留 dirty reasons 并进入等待新事件唤醒状态，不在 scheduler rejection 路径内反复提交自身。
- **销毁竞态：** cancelLanPathReconcile() 取消已排程 Future、清空 dirty reasons、retry count 和 exhausted 状态；Service destroy fence 使迟到事件不再重新调度。
- **服务级故障注入：** 扩展 TrackingServiceCrossCallbackReconciliationTest，覆盖单次拒绝后重试成功、连续拒绝达到预算上限后停止、预算耗尽后新事件唤醒、submission 拒绝窗口内多事件合并为一次恢复、destroy 取消已排程 retry。测试替身仅在 D3 指定用例中接管 executor/refresh seam；其他既有协调器测试继续经过生产 executor 和真实 refreshWifiLanTransport() 路径。
- **CI 过程中的测试边界修正：** 首轮 Android 回归发现 D3 测试替身无条件拦截 refresh seam，导致 5 个既有协调器测试没有进入 Path Set capture；已将替身改为显式启用，仅 D3 故障注入用例接管提交和刷新，其余测试回到生产路径。最终 Run #3695 在最终提交上通过。
- **完整 CI：** Run #3695（49224108876）在提交 6086d467ed73d101ebf87c4d7be652e3a55e06ce 上 completed / success，10/10 jobs 全部成功；Android testDebugUnitTest、Debug APK、Slim Release APK 均成功；Python、Windows Socket/生命周期、三节点模拟器和 Armbian package 验证均成功。
- **验收边界：** 本批证明协调器在 executor/scheduler 拒绝、事件并发到达、预算耗尽和 Service destroy 条件下不会无界自我调度，并可由新事件恢复。没有证明 Android OEM 网络回调行为、真实 Wi-Fi/VPN/AP 拓扑切换或后台冻结；没有安排真机测试、安装 APK、生产合并或部署。

### 第 4 批：多实例真实 Socket E2E 审计与补强

状态：已完成（真实 UDP 多进程 + 真实 TCP Listener/Session + 完整适用 CI 通过）。

**审计结论先明确：** `lan_p2p_three_node_simulator.py` 文件头明确将自身定义为 deterministic logical-time scenario model，不使用真实 UDP/TCP Socket，也不运行 Android/server2 生产收包 Handler。因此继续把它保留为可控拓扑/故障场景模型，不将它改名或误标为真实 E2E。真实 Socket 证据由新增独立测试 `tests/test_lan_p2p_real_socket_e2e.py` 提供。

**真实 UDP 三节点：**
- 启动 3 个独立 `server2.py` 子进程；每个实例使用独立代码目录、独立 `chat_dedup.sqlite3`、独立 HTTP/Health/UDP 端口和独立稳定 Peer ID。三个实例通过 loopback UDP Socket 互通，使用生产 `udp_listener()`、`BoundedPacketDispatcher`、`_handle_authenticated_v2_packet()`、协议 HMAC 编解码、SQLite Outbox/Inbox/Peer/ACK Ledger。
- 通过真实 `/api/discovery/refresh` 控制入口发起 HELLO；验证每个实例都通过 nonce challenge 建立另外两个 Peer 的 active 路由，而不是只凭收到 HELLO 或 IP 推断已验证。
- 普通群发 A→B/C、反向 B→A/C：从真实 `/api/control` chat_msg 入口触发生产 Outbox 和 UDP dispatch；验证两个接收端持久化正文，并验证发送端分别持久化两个 Peer 的 `chat.ack`。
- 长消息 8700 bytes：实际发送 29 个生产分片；接收端经真实 UDP Handler 持久化、重组并返回 fragment ACK/final ACK；发送端两个目标的 ACK bitmap 均为 29 位全 1，且各自最终状态为 acked。
- 重复投递：通过真实 UDP Socket 将同一已认证消息数据报重复投递两次；接收端返回两份幂等 ACK，但 durable Inbox 仍只有一条消息记录。
- 鉴权故障注入：错误 HMAC 数据报不得进入接收端持久化 Inbox。

**真实 TCP 文件传输：**
- 使用生产 `TransferTcpServer` 实际 bind loopback 临时端口；客户端通过 `connect_transfer_peer()` 和 `authenticate_tcp_client()`，服务端通过 `authenticate_tcp_server()` 执行双向 PSK challenge，建立 session secret。
- 通过生产 `serve_transfer_session()`、TransferStore 和 TransferFilesystem 完成真实 TCP Offer、Chunk、Missing、Complete 协议会话。
- 传输 8193 bytes 文件（3 个 chunk），故意不发送 chunk 1；第一次 Complete 必须返回缺失索引 `[1]`，补发后第二次 Complete 才能完成。最终校验 SQLite 状态为 COMPLETED，接收文件字节与原始 payload 完全一致。
- 输出文件名断言遵循生产 Filesystem 的 transfer-key 前缀规则，避免测试绕过真实文件冲突保护。

**完整 CI：** Run #3699（`49226265601`）在最终测试提交 `a990e97330d3372676d06ba45150ed2342598a20` 上 `completed / success`。Python 全套 `714 tests`，`OK (skipped=2)`；新增真实 UDP 三节点用例和真实 TCP 会话用例均通过。Windows server2 生命周期、Windows Socket binding、Ubuntu/Windows 三节点逻辑模拟器、Rescue2 模型和 Armbian package jobs 全部成功。Android `build` job 因本批仅修改 Python 测试、`detect-android-changes=false` 而按路径策略跳过；没有 Android 源码变化需要重建 APK。

**验收边界：** 真实 UDP 三节点用 loopback 单播地址与独立端口，证明生产 server2 UDP 收发、协议 Handler、持久化与 ACK 的多实例闭环；不等同于真实 Wi-Fi 广播、多网卡、STA/AP/VPN、Android Java 客户端或 OEM 无线栈。真实 TCP 证明 Python `TransferTcpServer`/Session/Store/Filesystem 的 Socket 闭环，不证明 Android Transfer TCP Listener 与 Python/Android 设备互通。丢失 chunk 恢复、重复数据报和错误 HMAC 已覆盖；实际无线丢包/乱序、Android 后台冻结仍留在后续平台专项边界。没有真机测试、APK 安装、生产合并或部署。

### 后续批次计划

| 批次 | 工作 | 完成标准 | 状态 |
|---|---|---|---|
| D1 | 测试资产盘点与覆盖缺口审计 | 形成层次/证据边界/缺口清单；本节即审计记录 | 已完成 |
| D2 | C3 快照与资源发布闭环补强 | 非空快照、同一快照双消费者、失败/撤销/销毁时 Lease 与资源最终状态有确定断言；消除不必要 sleep | 已完成（Run #3689，10/10 jobs success） |
| D3 | 有界调度与故障注入 | coordinator executor reject 有限重试预算；覆盖拒绝、恢复唤醒、destroy 竞态；无自调度风暴 | 已完成（Run #3695，10/10 jobs success） |
| D4 | 多实例真实 Socket E2E 审计与补强 | 独立真实 Socket 验收器运行生产 UDP Handler 与 TCP Listener/Session；覆盖发现、双向消息、ACK、长消息、群发和故障注入 | 已完成（Run #3699，9 个适用 jobs 全部成功） |
| D5 | 自动化准入门槛与真机最小矩阵 | CI job 与需求矩阵可追溯；真机用例仅保留 OEM 网络栈/真实无线/冻结等不可模拟项 | 已完成（Run #3703，9/9 适用 jobs success；Android build 按路径策略 skipped） |

### 真机最小化准入规则

- D2–D4 自动化门槛全部通过前，不安排新一轮真机回归。
- 每个拟保留真机用例必须写明：自动化已覆盖的部分、剩余不可模拟变量、设备提供的唯一证据、通过/失败判据。
- 设备测试不再承担协议逻辑、分片算法、ACK 语义、Generation/Lease 竞态等本可自动化发现的问题。
- 若自动化测试失败，先在测试分支定位修复；不得通过“上真机看看”绕过自动化失败。
- 本计划不授权生产合并、APK 安装或设备操作。

### D5 自动化准入门槛与真机最小矩阵

状态：已完成（需求追溯矩阵、CI 准入契约测试、最小设备专项矩阵已登记；最终 CI 证据见本节执行记录）。

#### 1. 需求—测试—CI—证据追溯矩阵

| 需求域 | 必须保留的自动化证据 | 测试层次 | CI Job / 入口 | 通过证据与不可外推边界 |
|---|---|---|---|---|
| Path Generation、Listener Lease、Owner、Peer×Path Route、旧代隔离 | Android 对应单元/服务级测试：LanPathLifecycle*、LanChatPathRegistry*、TrackingServicePathGenerationRaceTest、TrackingServicePeerRouteAdmissionIntegrationTest | L2/L3 | build：gradle testDebugUnitTest（仅 Android 输入变化时必需） | 证明状态机和服务级生命周期；不证明 OEM 网络回调实际顺序 |
| 完整 Path Set、跨 callback 收敛、Chat/Transfer 共用快照、资源保留/退役 | TrackingServiceCrossCallbackReconciliationTest、LanMultiNetworkLifecycleStressTest、LanTransferPathSetTest | L2/L3 | build：gradle testDebugUnitTest（Android 输入变化时）；Python 全套契约测试 | 证明生产协调/快照消费者及模型状态；不证明无线拓扑真实出现 |
| Secondary ingress、认证帧策略、同路径 UNICAST 回复、资源 teardown | TrackingServiceSecondaryIngressIntegrationTest、LanChatDispatchContextTest、Python source-contract tests | L2/L3 | build（Android 输入变化时）+ validate-python | 证明 handler/admission 与生命周期约束；不证明热点驱动真实广播投递 |
| 协调器拒绝、有限重试、事件唤醒、destroy fence | TrackingServiceCrossCallbackReconciliationTest 的 D3 fault-injection cases | L3 | build（Android 输入变化时） | 证明有界调度与故障恢复；不证明 OEM 系统调度器/后台冻结行为 |
| 协议认证、真实 UDP 多节点发现、双向消息、群发、持久化 ACK、长消息/分片/重复包 | tests/test_lan_p2p_real_socket_e2e.py | L4 process + real socket | validate-python：python3 -m unittest discover -s tests -v | 三个独立 server2 进程、独立 SQLite、loopback UDP；不是 Wi-Fi 广播/Android Java 客户端验收 |
| TCP 文件传输认证、缺块恢复、完成持久化 | tests/test_lan_p2p_real_socket_e2e.py | L4 real socket | validate-python | 真实 Python TCP Listener/Session/Store/Filesystem；不等于 Android Transfer TCP Listener 互通 |
| UDP Socket 绑定与平台差异 | tests/test_lan_p2p_socket_binding.py | L4 platform | validate-windows-socket-binding + validate-python | Windows 与 CI 主机 Socket API 行为；不证明 Android Network.bindSocket / OEM 行为 |
| server2 Ready、UDP handshake、进程退出/回收 | tests/test_server2_windows_lifecycle.py | L4 process | validate-windows-server2-lifecycle + validate-python | Windows 原生进程生命周期；不证明 Android Service 生命周期 |
| 可控多节点拓扑、乱序/延迟/故障场景模型 | tests/test_lan_p2p_three_node_simulator.py | L4 simulation | validate-three-node-simulator（Ubuntu + Windows） | 逻辑时间模型；仅模型证据，不能替代真实 Socket E2E |
| Rescue2 诊断参考模型 | tests/test_rescue2_diagnostic_simulator.py | simulation | validate-rescue2-diagnostic-simulator（Ubuntu + Windows） | 仅参考模型；不作为 LAN 网络成功证据 |
| Armbian 部署包内容/可复现性/校验和 | tests/test_server2_deploy_package.py、tests/test_armbian_candidate_preflight.py | packaging | package-server2-armbian | 证明包构建与只读预检；不代表部署或设备运行验收 |

#### 2. CI 准入规则

每次相关变更必须满足：

1. detect-android-changes 必须成功；它是 Android build 条件的判定证据，不是功能测试。
2. validate-python、validate-windows-socket-binding、validate-windows-server2-lifecycle、Ubuntu/Windows 两个 validate-three-node-simulator matrix jobs、Ubuntu/Windows 两个 validate-rescue2-diagnostic-simulator matrix jobs、package-server2-armbian 均必须 completed/success。任何失败、取消或未完成均不得判定批次通过。
3. 若变更触及 app/**、Gradle/Android 构建输入或 .github/workflows/build.yml，build 必须执行并通过 testDebugUnitTest、Debug APK 和 Slim Release APK 构建/打包。若仅 Python/tests/docs 变化，build 可由 detect-android-changes=false 合法跳过；该跳过不豁免上述必需验证 Job。
4. 以最终提交对应的 workflow run 与最新 attempt 的 job 结果为准；不得用旧提交的绿灯、单测局部成功或模拟器成功替代最终提交 CI。
5. 对 D4 真实 Socket 验收，必须同时保留 tests/test_lan_p2p_real_socket_e2e.py 进入 validate-python 全套 unittest discovery 的事实；逻辑三节点模拟器只登记为 simulation。
6. CI workflow 或本准入文档的关键入口发生变化时，必须运行 tests/test_lan_p2p_acceptance_gate.py；该测试也被全套 Python unittest discovery 自动执行。

本批新增准入契约：tests/test_lan_p2p_acceptance_gate.py 检查必需 CI job 名称、Python 全套测试入口、D4 真实 Socket 测试文件存在、逻辑时间模拟器与真实 Socket 证据明确区分、Android build 条件门槛及本节真机边界条目。该测试用于防止配置/登记回退，不替代被检查的行为测试。

#### 3. 真机最小矩阵（只保留不可由 CI 可靠证明的变量）

| 专项 | 最小设备/拓扑 | 自动化已覆盖 | 真机唯一新增证据 | 通过判据 | 失败判据 |
|---|---|---|---|---|---|
| Android OEM ConnectivityManager 与 Path Set 收敛 | 一台目标 OEM Android（优先 ZTE Android 11）；同一 Wi-Fi 下执行 Wi-Fi 断开/恢复，并单独切换 mobile/VPN default | Snapshot builder、事件过滤、跨 callback debounce、Generation/Lease、资源发布与撤销 | OEM 实际 callback、LinkProperties 与系统网络切换顺序 | 每次拓扑稳定后只发布当前完整 Path Set；旧路径/旧 Lease 退役，新路径无需手动重启或重发即可恢复 | 稳定网络后仍保留旧地址/旧 Lease、误清除仍有效 Wi-Fi 路径、重复 reconcile 风暴或服务崩溃 |
| 真实 Wi-Fi 广播与 STA/AP 多路径 | 一台目标 OEM Android 作热点/AP，另一台 Android 作 STA 客户端；只在目标设备确实支持并需验证并发 STA+AP 时增加第三台 | Peer challenge、Peer×Path、Lease/Generation、AP ingress handler 策略 | 无线驱动对广播/多播/定向 UDP 的实际投递、STA/AP 同时存在时的真实接口与地址表现 | 每个实际可达路径独立完成认证并形成当前 Route；单路撤销不影响另一路；不借用旧 Socket/地址 | 广播不可达导致发现失败、错误路径获得 Route、撤销一路误伤另一路或旧路径继续发送 |
| VPN overlay 与底层 Wi-Fi 并存 | 同一台目标 OEM Android；保持 Wi-Fi LAN，同时启用/关闭 VPN，观察默认网络在 Wi-Fi/mobile/VPN 间变化 | VPN/default Network Generation 分离、Wi-Fi membership 过滤、完整快照模型 | OEM 实际 NetworkCallback 顺序及 VPN 下 Socket/路由选择 | VPN/default 变化不误清除底层 Wi-Fi LAN；当前 LAN 路径可继续发现/通信 | VPN 出现即清空有效 LAN Route，或流量错误绑定到无效接口 |
| Android 后台冻结/进程生命周期 | 一台目标 OEM Android；前台建立 LAN 会话后熄屏/后台，随后恢复前台 | Service destroy fence、任务取消、Python/Windows server 进程生命周期；无法复现 OEM Doze/OEM 电源策略 | OEM Doze、进程冻结/恢复、Socket 存活和系统回调恢复 | 后台期间资源/任务行为符合既定前台服务策略；恢复后自动重建当前路径，不需用户重发消息 | 旧 Socket 被当作当前路径、恢复后永久失联、无限重试/扫描或消息必须人工重发 |

设备数量约束：首轮专项最多两台 Android 设备；只有在验证同一设备 STA+AP 并发、且两台设备无法构造该拓扑时，才临时增加第三台。优先复用目标 OEM 设备与现有 Android 对端，不为重复验证协议、分片或 ACK 增加设备。每项真机测试必须保存网络状态、版本/Build、关键 callback 与 Path/Lease/Generation 日志；不采集无关个人数据。

真机执行准入：本表是未来可执行的最小计划，不表示本批已经进行设备测试。每次执行仍须用户明确授权；自动化门槛失败时先修复测试分支，不得转交真机。任何真机结果只补充 OEM/无线/系统变量证据，不覆盖或豁免自动化 CI。

#### 4. D5 执行记录与结论

**最终 CI 准入证据：** Run #3703（ID 49227844973），最终验证提交 568dd08ba1cdaeba6550d4a12e2dfc1b81a97095，completed/success。10 个 workflow jobs 中，9 个适用 jobs 全部 completed/success：validate-python、validate-windows-socket-binding、Windows server2 lifecycle、Ubuntu/Windows 三节点模型、Ubuntu/Windows Rescue2 模型、detect-android-changes、package-server2-armbian。Android build 因本批没有 Android 源码/构建输入变化，由成功的 detect-android-changes 判定后 skipped；这不是 APK build 成功，也不影响本批 Python/Windows/模型/包验证准入。Python 全套 719 tests，OK（skipped=2）；D5 acceptance gate 与 D4 真实 UDP 三节点/真实 TCP Socket 测试均通过。

CI 修正记录：Run #3700 先发现验收契约测试提交早于 D5 文档提交，导致它检查到旧登记文件；调整提交顺序并补齐文档后继续。Run #3701 的真实 Socket 长消息断言发现目标状态已 acked 时 bitmap 仍未完全持久化；测试等待条件已加强为两个目标的 29 位 bitmap 全部为 1，未降低验收标准。Run #3702 捕获测试调用处换行转义造成的 Python SyntaxError，修正后由 #3703 最终通过。以上均在测试分支修正，没有通过跳过测试或放宽断言绕过。

- 新增 tests/test_lan_p2p_acceptance_gate.py，将 CI job、Python discovery、D4 真实 Socket 验收器、逻辑模拟器证据类型、Android 条件构建及真机边界固化为自动化契约。
- CI 路径规则已核实：tests/** 变化会触发 Build APK workflow；detect-android-changes 对本批 Python 测试/文档变化应输出 build_apk=false，但所有 Python、Windows、双平台模型和 Armbian 验证仍必须运行。Android build 合法 skipped，不记作成功 build，也不构成准入失败。
- 真机矩阵收敛为四类唯一平台证据：OEM ConnectivityManager/LinkProperties、真实 Wi-Fi 广播及 STA/AP、VPN overlay 与底层 Wi-Fi、Android 后台冻结/恢复。协议、ACK、长消息、文件传输、状态机、并发和重试不列为真机专属任务。
- 本批不触发真机测试，不安装 APK，不合并生产，不部署，不修改设备数据。