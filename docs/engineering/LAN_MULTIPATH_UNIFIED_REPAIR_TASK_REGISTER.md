# LAN 多路径统一修复任务清单

> 范围：仅测试分支 `test/lan-multipath-unified-repair-20261213`。生产分支、生产运行时、设备安装和现场数据均冻结。
> 依据：原始多路径审计 A/B/C；本文件是后续批次唯一任务登记表。历史零散批次只作为证据，不另立平行主线。

## 总体验收原则

- A 多路径发现、B Secondary Listener/AP ingress、C 持久化与网络事件收敛分别验收，不以组件测试替代服务级闭环。
- 发送授权必须绑定当前 Path Version、Listener Lease、Socket 和资源 Owner；IP/SSID/CIDR 本身不构成设备身份或可发送路由。
- 路径失败、撤销或重建不得误伤其他路径；旧 Generation/旧 Worker 不得撤销新资源。
- 无空闲轮询、无无界并发、无额外发现风暴；不新增第三方运行时依赖。
- 每批提交后等待 Build APK workflow 全部 jobs completed/success；不得只看单个测试或提交状态。

## A. 完整多路径发现

| 批次 | 任务 | 验收标准 | 状态 |
|---|---|---|---|
| A1 | 审计群发发现入口、完整 Path Plan 来源、主/次路径任务生成及发送授权 | 画清调用链；识别路径遗漏、主路径耦合、Lease/Generation 边界；形成可测试缺口 | 进行中 |
| A2 | 完整 Path Plan 上有界并发 HELLO 调度 | 每条有效路径独立使用自己的 Lease/Socket/广播地址；有界、去重、超时；不借用主 Socket | 未开始 |
| A3 | HELLO→ACK→Challenge→Registry→群发目标服务级闭环 | 新 Peer 可由任一路径认证；仅验证路径进入目标集；失败路径不清空已验证路径 | 未开始 |
| A4 | 发现任务与路径撤销/重建竞态 | 旧 Generation 任务失效；旧异步结果不能发布 Route 或清理新资源 | 未开始 |

## B. Secondary Listener 与 AP wildcard ingress

| 批次 | 任务 | 验收标准 | 状态 |
|---|---|---|---|
| B1 | Socket 创建/接口绑定测试 seam 审计与设计 | 可注入创建、绑定、失败；生产默认仍绑定精确 Network/接口，不弱化安全约束 | 未开始 |
| B2 | 服务级 ingress 收包闭环 | wildcard ingress 仅接收认证 peer.hello；持久化成功后通过同 Path Version 的 UNICAST Lease 回复 ACK/Challenge | 未开始 |
| B3 | stop、worker finally、owner revoke 并发竞态 | 旧实例 compare-and-remove；旧 finally 不删除新实例/端口/Lease | 未开始 |
| B4 | BindException 与重试恢复策略 | 端口占用、瞬时绑定失败、路径撤销分类明确；恢复有界且可测试 | 未开始 |

## C. SQLite 兼容语义与网络事件收敛

| 批次 | 任务 | 验收标准 | 状态 |
|---|---|---|---|
| C1 | SQLite 单 Peer 兼容行读写及恢复调用链审计 | 明确 SQLite 兼容提示与 Peer×Path Registry 的权威边界 | 未开始 |
| C2 | 服务重启后的重新认证 | 持久化 endpoint/peer 不能直接授予发送权；当前路径重新验证后才建立 Route | 未开始 |
| C3 | VPN/MOBILE/default Network 变化 | 不因默认网络切换无条件撤销仍有效的 Wi-Fi LAN Path；仅受影响路径撤销 | 未开始 |
| C4 | 多候选路径逐条验证与 Generation 隔离 | 候选独立成功/失败；单路径变化不影响其他路径；旧 Generation 不恢复为可发送 Route | 未开始 |

## 已有证据归档（不等于主线完成）

- Secondary Paths HELLO 调度已有实现与 CI 证据：Run 49126924617。
- 多个未表示接口候选的 IPv4/prefix/broadcast 校验、按 Path Identity 去重及冲突 fail-closed 已有 CI 证据：Run 49128180322。
- 固定收件人未 ACK 的有限快速发现恢复已有 CI 证据：Run 49133004114。
- Listener Runtime 的 Lease/Instance identity、compare-and-remove、Path Resource Owner 已有组件实现；旧 Listener finally 测试修正后 CI：Run 49141824367（10/10 jobs success）。
- 上述证据均不替代 A3、B2、C2 的 TrackingService 服务级闭环，也不代表真机验收。

## A1 初始审计观察（待本批次补齐）

- 群发发现路径存在主 Listener 的广播发送与 `sendCurrentSecondaryPathPeerHellos()` 次路径发现两个入口；次路径使用自己的 Listener Lease、Socket、Path Fingerprint/Generation。
- 次路径发现按当前路径计划遍历实例，需进一步确认计划快照与每次群发的原子一致性，以及主路径与次路径是否都覆盖完整有效路径集合。
- `reconcileLanChatSecondaryListeners()` 基于 `plan.primary()+plan.secondary()` 生成完整路径集；次路径 UNICAST listener 和 wildcard ingress 是分开的资源角色。
- A1 仍需核对群发调度入口何时捕获 Path Plan、任务执行时是否重新验证计划/Lease、主广播失败是否会短路次路径；在这些点核实前不把 A1 标记完成。

## 批次执行记录

| 批次 | 提交 | CI | 结论 |
|---|---|---|---|
| A1 | 待完成 | 待完成 | 审计进行中 |
