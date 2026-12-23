# ZL-04/ZL-05 B4：mixed-target / Path-A→Path-B 真实发送链集成回归（2026-12-23）

## 1. 目标与范围

B4 在 B1 per-target Outbox scheduler、B2 ACK grace route-refresh、B3 fragment payload cache / protocol preflight 之后，补足 Service 级混合目标发送回归。

本批重点不是单独调用 fallback helper，而是从 TrackingService 的真实发送入口进入现有生产发送链，验证不同目标的 ACK、路由与退避状态彼此隔离，并让 Path A 的真实 socket send 异常进入生产 `handleLanChatPrimaryDispatchFailure()`，再由 Path B 的有效 RouteBinding / Listener Lease 接管。

## 2. 实施内容

候选分支：`test/zl04-target-admission-20261223`

- B4 base：`e02b90751a1e1c5ae9196bbed38303411ae51c51`
- B4 final / tested SHA：`c43d193b634794f2388739be128c7a3ff96a2cec`
- compare：ahead 1 / behind 0
- 变更：仅 `app/src/test/java/com/example/devicefinder/TrackingServiceLanFallbackIntegrationTest.java`，+67 / -0；没有生产 runtime 文件变化。

新增 `mixedTargetsKeepAckedAndBackoffPeersIsolatedWhileLivePeerUsesPathBFallback()`：

1. 建立三个固定 Outbox targets：一个预先持久化 ACK、一个具备 Path A/Path B 当前路由、一个无路由且已有持久化 retry attempt。
2. 通过 TrackingService 两参数 `sendLocalUdpMessage(message, messageId)` 真实发送入口执行，不直接调用 fallback helper。
3. Path A socket 仍保持 bound，但其 `send()` 注入 IOException；生产异常处理入口尝试 Path B。
4. Path B 使用真实 UDP socket 将测试目的地址重定向至 loopback receiver，接收完整的 authenticated chat datagram。
5. 断言 ACK target attemptCount=0；活动 target 的 Path A 与 Path B 两个不同 endpoint attemptCount=2；无路由/backoff target attemptCount 仍为1。
6. 断言 Path B endpoint evidence 只归属活动 peer；UDP send 成功不等于 final authenticated `chat.ack`；Outbox 在仍有未 ACK target 时不能进入 all-acked terminal state。
7. 断言 Path A listener 仍 bound，Path B Listener Lease 仍 current。

## 3. 与既有门禁测试的组合覆盖

本批新增 Service-level mixed-target 场景；同一候选基线中已有以下独立回归继续执行：

- `LanChatTargetDatagramDispatcherTest.failedPrimaryLeaseSelectsVerifiedFallbackAndSendsRealUdpDatagram`：真实 UDP fallback dispatcher、已验证 Path B route。
- `LanChatTargetDatagramDispatcherTest.oldContextCannotBorrowReplacementLeaseAfterPathGenerationChanges`：旧 DispatchContext 不得借用替换后的 Listener Lease；Path Generation 必须递增。
- `LanChatTargetDispatchGateTest.committedAckBeforeDispatchPreventsDatagramInsideSharedTargetGate`：持久化 ACK 先于发送门禁时，不再发 datagram。
- `LanChatTargetDispatchGateTest.ackWaitsOnlyForCurrentDatagramAndThenBlocksNextDispatch`：ACK 与同目标 datagram 串行化。
- `LanChatTargetDispatchGateTest.differentTargetsCanDispatchConcurrently`：不同 peer 不共享目标锁。

因此本批不是重写 Path/Lease/generation gate；是把已有底层门禁与 Service 的混合目标、真实主路径失败和备用路径接管连起来验证。

## 4. CI 证据

最终 Actions：[Run #4339](https://github.com/shua00/rebackmyphone3/actions/runs/51317986843)

- Run ID：`51317986843`
- run number：`4339`
- tested SHA：`c43d193b634794f2388739be128c7a3ff96a2cec)，与候选 final HEAD 完全一致。
- 8/8 jobs completed / success。
- Python：617 tests，1 skipped，0 failures。
- Windows socket binding、Windows/Ubuntu three-node simulator、Windows/Ubuntu Rescue2 diagnostic reference model 均成功。
- Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 均成功。
- Artifact：`17654444647`，845,883 bytes；仅构建，未安装。

本批 Run #4339 没有失败 job，也没有重跑。Android build job 实际执行了 unit tests、Debug APK 和 slim Release APK 构建。

## 5. 代码成本与原则复核

- 生产 Java：0 files / 0 lines。
- 测试：1 file / +67 lines。
- 第三方依赖、线程、timer、polling、网络扫描、数据库 schema、wire protocol：均无新增。
- 没有放宽 retry budget、ACK 语义、RouteBinding、Listener Lease 或 generation gate。
- 已 ACK target 不重发；无路由/backoff target 不因其他 peer 的 Path A 失败而重复扣预算。
- UDP send 仅是传输层动作，不被升级为最终交付 ACK。
- 本批测试用 Robolectric 合成 path identity / network fixture，并以 loopback 验证真实 UDP socket 行为；不是物理 LAN、OEM ROM 或真机现场验收。

## 6. 未覆盖项与证据边界

- 本批没有验证真实 Android 设备上的 STA+AP、VPN、多网络切换、OEM socket 生命周期或物理多 peer LAN。
- 没有现场 CPU、耗电、idle wakeup、网络流量或日志 I/O 测量。
- 没有完成 #4029 的现场最终 ACK / Outbox terminal state 闭环。
- E4/E5 设备验收仍 pending。
- B1 双 Service UDP receive timeout 仍保留为先前 CI 的间歇性观察项；Run #4339 本身没有复现失败。
- CI green 仅证明精确候选 SHA 的自动化验证成功，不等同于独立 A 级审查、生产同步授权或设备验收。

## 7. 分支与操作边界

- 候选分支仍为 `test/zl04-target-admission-20261223`；没有新建分支。
- 没有创建 PR、合并、cherry-pick、生产 runtime 同步、APK 安装或设备部署。
- 生产权威分支 `feature/lan-p2p-v2-only` 本批只接收治理 Markdown 文档；生产 runtime 与测试代码均未修改。

**状态：** `B4_IMPLEMENTED / FINAL_CI_GREEN / SERVICE_MIXED_TARGET_INTEGRATION_TESTED / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING`。

下一批工作应先完成 B1–B4 组合候选的代码差异与治理原则复核，再决定是否需要补充集成测试；不得因 B4 单项 CI 通过而宣称 ZL-04/ZL-05 或 #4029 现场问题整体关闭。
