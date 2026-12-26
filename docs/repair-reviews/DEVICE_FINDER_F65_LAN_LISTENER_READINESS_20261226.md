# F65：INIT-04 LAN Listener ingress readiness 选择性吸收评审（2026-12-26）

## 1. 批次范围与 ancestry

- 集成工作分支：`integration/device-finder-mainline`。
- F64 后基线：`60ea90160c6838d503030789e3a0491b0c48a79e`。
- F65 最终 Integration HEAD：`b7edfa6a009db60182589364add7c4ff00b05dfb`。
- 运行时代码最后提交：`c053fa7dd434ec3d75ff34ebe16e531e031db916`；其后的提交仅调整测试夹具和异常声明。
- 候选分支：`test/lan-p2p-recovery-init04-integration-20261217`，HEAD `e2e72ea1e1b509f35fbc48379a6ec61fa4576908`；其继承基线 `test/lan-p2p-log3776-recovery-20261215`，HEAD `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131`。
- Production authority HEAD：`441f4edb8390b8ad83a3cf32fb1a35ec123c9e69`，本批未修改。

候选 INIT-04 除 LAN Listener readiness 外，还带有 Core startup worker / startup READY 的更广泛生命周期改造。当前 Integration 没有对应的 `startupReady` 状态机或候选 worker 架构。F65 因此只选择性吸收“LAN Listener ingress readiness 与 Android Service 生命周期分离”的能力；没有复制整个候选 `TrackingService.java`，没有引入候选的 Core startup worker、额外启动阶段或其他未审计增量。Core startup READY 不是本批已实现的功能，也不在本批验收声明中。

## 2. 状态模型与并发约束

持久化 LAN Listener 状态：

| 状态 | 语义 |
|---|---|
| `UNKNOWN` | 当前 Service 实例尚未发布完整 PathPlan |
| `UNAVAILABLE_NO_PATH` | 完整 PathPlan 已发布，但没有可用 Primary LAN Path |
| `STARTING` | 存在 Primary LAN Path，精确 Listener 尚未通过 ingress-ready 验证 |
| `READY` | 精确 Listener 实例的 bound Socket、live worker、当前 Lease / PathVersion 以及所需 exact-owner MulticastLock 均已验证 |
| `FAILED` | 当前代际的 Primary Listener 启动或接收循环发生真实失败 |
| `DESTROYED` | 当前 TrackingService 实例进入销毁终态 |

实现要点：

- `LanChatListenerInstance` 新增该实例自己的 `ingressReady`，只允许绑定 Socket 与已启动 worker 存在、ResourceOwner 仍有效时完成一次 READY 标记；`requestStop()` 会同步撤销 readiness。
- `TrackingService` 在完整 PathPlan 发布、Primary Listener admission、精确 ingress Lease / MulticastLock 验证、Listener 失败/退休和 Service 销毁这些既有生命周期事件上更新状态。
- 状态写入在现有 `rescueLock` 下串行化；实例失败事件必须匹配当前 Listener generation，READY 必须匹配当前 active owner。旧 Listener 的迟到 finalizer 不能覆盖新 Listener 的状态。
- `DESTROYED` 在现有 `LanDispatchGate.closeService()` 关闭回调完成后再持有 `rescueLock` 发布，等待此前状态写入退出，避免新增反向 Gate/Lock 锁序。
- 持久化只使用现有 `device_finder_prefs`，新增键：`lan_listener_state_v1`、`lan_listener_detail_v1`、`lan_listener_updated_at_v1`。状态只在转换时写入；Service 创建时重置为 UNKNOWN。
- Service 创建时的 UNKNOWN 写入放在 `startForegroundNotification()` 之后，避免 SharedPreferences 首次初始化影响前台服务提升期限。

## 3. 代码与测试成本

相对 F64 SHA `60ea9016`，F65 运行时代码：

| 文件 | 变化 |
|---|---:|
| `LanChatListenerInstance.java` | +21 |
| `TrackingService.java` | +124 |
| **运行时代码合计** | **2 files, +145/-0** |

测试变化：

| 文件 | 变化 |
|---|---:|
| `LanChatListenerInstanceTest.java` | +28 |
| `TrackingServiceListenerLifecycleSeamTest.java` | +31/-2 |
| `TrackingServicePrimaryListenerUdpLoopIntegrationTest.java` | +26 |
| **测试合计** | **3 files, +85/-2** |

未修改协议、SQLite schema、Python 服务、Gradle/CI workflow、第三方依赖、APK 配置或模块结构。没有新增 Service、常驻线程、Executor、Scheduler、Timer、WakeLock、Listener、Socket 或 MulticastLock。

## 4. 测试覆盖与最终 CI

### 最终代码验收

- Build #4698 / Run `51955451274`，精确 tested SHA：`b7edfa6a009db60182589364add7c4ff00b05dfb`。
- **10/10 Jobs completed/success**。
- Android 单测报告 Artifact `17915400371`：**705 tests / 0 failures / 0 errors / 0 skipped**。
- `testDebugUnitTest`、`assembleDebug` 成功；`assembleRelease -PincludeDiagnostics=false` 成功。
- API30 E4 process/SQLite isolation 成功；双冷启动 AVD direct UDP topology smoke 成功；Windows Socket Binding、Python、Windows/Ubuntu 三节点模拟器和 Rescue2 diagnostic reference jobs 全部成功。
- 双 AVD 日志：Sender `SENDER_ECHO_OK`，Receiver `RECEIVED_AND_ECHOED`；双方 instrumentation 均 `OK (1 test)`。最终测试中直连 UDP echo 首次尝试成功。
- APK Artifact `17913844823`；仅作为 CI 构建工件，未下载安装到真机、未部署。

### 独立生产入口证据

- E4 Gate 1 #167 / Run `51954664032`：精确 runtime SHA `c053fa7dd434ec3d75ff34ebe16e531e031db916`，1/1 Job success。该 SHA 是最终代码中最后一笔运行时代码变更；后续仅测试变更。
- Build #4695 / Run `51954968302`，tested SHA `1335c5c7fb7420e165d3310b464df46198146212`：10/10 Jobs success，Android 705 tests 全通过。包含生产 Primary Listener UDP loop 的 READY / ACK / failure / intentional stop / stale finalizer 断言。
- 最终 SHA #4698 再次执行完整 Build APK、单测、双 AVD 和进程隔离门禁，均成功。

### 失败—修复—复测闭环

中间 CI 失败均保留，不以删除测试、跳过 Android 构建或降低断言处理：

1. #4688 / Run `51954304917`、#4692 / Run `51954595279`、#4694 / Run `51954949863` 暴露既有 retry identity seam test 与 Service startup 的竞态：测试在 startup 尚未稳定时注入失败，startup 产生的 retry callback 可能被误认为当前测试 callback。修复为先 `awaitStartup()`，再注入 `injectedStartFailure`，随后执行 retry/admission 交错；最终 #4698 该测试通过。
2. #4689 / Run `51954319840`、#4690 / Run `51954339790`、#4691 / Run `51954434972` 暴露测试中未限定的反射类型 `Method` 编译错误。修复为 `java.lang.reflect.Method`；后续构建通过。
3. #4696 / Run `51955098227`、#4697 / Run `51955357714` 暴露 `awaitStartup()` 的受检异常未声明。测试方法增加 `throws Exception`；最终 #4698 编译和单测通过。
4. #4697 的双 AVD UDP smoke 在模拟器路由修复后仍出现 20 次无 echo，导致该中间 Run 失败。最终 SHA #4698 对相同双 AVD 直连 UDP 门禁复测成功，Sender/Receiver 均完成 echo，双方 instrumentation 均 `OK (1 test)`。两次间没有运行时代码变化，因此将该次记录为中间模拟器拓扑非确定性失败，不将其误判为产品代码修复证据；保留失败诊断 artifact 供追溯。

## 5. 近零能耗与资源生命周期复核

- 行为仍由已有 PathPlan、Listener owner/Lease、失败/停止和 Service teardown 事件驱动；没有增加轮询或周期 Timer。
- readiness 健康检查只在已有状态转换事件调用，不在空闲期反复检查 Socket / Lease。
- 没有新增网络扫描、广播、探测、UDP 流量、Socket、Listener、线程、WakeLock 或 MulticastLock 生命周期。
- SharedPreferences 使用异步 `apply()`，仅在状态转换和每次 Service 创建时写入；FileLogger 仅记录状态转换，不逐包或周期记录。
- 既有 MulticastLock exact-owner acquire/release 语义未改变；READY 检查要求所需锁仍归当前 Listener 实例所有。
- Wi-Fi、无 Internet Wi-Fi、mobile-only、VPN、hotspot / STA+AP 和 Path Generation 变化仍由既有 PathPlan 与 Listener lifecycle 处理；没有增加新的路径选择或探测策略。
- 没有做真机 idle-power、CPU wakeup 或后台流量测量。因此只确认没有引入新的周期性活动，不宣称已实测近零能耗。

## 6. 结论、边界与后续

- **F65 Integration readiness slice：CLOSED_WITH_EVIDENCE。**
- 仅修改 `integration/device-finder-mainline`；Production authority branch `feature/lan-p2p-v2-only` 未收到运行时代码或测试变更。
- 没有合并候选分支、没有创建/合并 PR、没有部署、没有安装 APK、没有重启服务、没有进行真机/OEM 验收。
- INIT-04 候选中 Core startup worker / Core READY 改造仍未吸收，必须作为独立差异另行评审；不得把 F65 说成完整吸收 INIT-04。
- F65 的 READY 是 LAN ingress 能力状态，不等于 Android Service 的整体初始化完成，也不等于远端 Peer 已在线或聊天投递成功。
- 下一步回到 ancestry-first selective convergence：审计 INIT-04 候选中尚未吸收的 Core startup readiness 状态增量。当前 Integration 已有 one-shot `startupThread`，不得引入第二个 worker / scheduler；先确认能否仅复用现有 worker 生命周期做状态发布。若需要改变启动架构或新增常驻资源，先列为独立决策，不直接实施。F02、optional-AP ambiguity、F48、F49、F51/F07 等已关闭项不得重复吸收。
