# AVD / CI 验收覆盖矩阵（2026-12-25，BATCH-AVD-01）

> 状态：`INITIAL_AUDIT / IN_PROGRESS`。资产存在不等于测试通过；Job success 不等于目标场景通过。  
> 当前集成候选：`6eacf4d21f1a83b4ce73d6e24fe415033a63fc64`；Build #4545 Run `51644091229`、E4 Gate 1 #59 Run `51644091238` 记录时仍在执行。  
> 上一已完成证据基线：`cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`；Build #4544 Run `51616719900` 10/10 Jobs success；E4 Gate 1 #58 Run `51616720024` success。

## 1. 分层覆盖

| 层级 | 现有资产 | 能证明什么 | 不能推出什么 |
|---|---|---|---|
| Unit / component | `NetworkSnapshotProviderTest`、`LanNetworkEventFilterTest`、`LanChatAckIngressReceiptTest`、`LanChatFragmentWindowBuilderTest`、`LanChatTargetBuildAdmissionTest`、`LanPathLifecycleTest` 等 | 生产策略类、状态机、ACK receipt、窗口构建、Generation/Lease 不变量 | FakeReader/fake socket 不等于真实 Android adapter、系统路由或 OEM 行为 |
| Service Integration | `TrackingServiceLanFallbackIntegrationTest`、`TrackingServiceAuthenticatedAckUdpIntegrationTest`、`TrackingServicePrimaryListenerUdpLoopIntegrationTest`、`TrackingServiceNetworkCallbackLifecycleTest`、`TrackingServiceNetworkCallbackRegistrationRollbackTest`、`TrackingServiceTwoInstanceUdpSessionIntegrationTest` | 生产 Service 入口、Path A send failure → Path B 收包、UDP/ACK、callback 生命周期、双实例和持久化交互 | 不等于两个独立 AVD 的网络栈，不覆盖真实 Wi-Fi/VPN/AP 驱动 |
| 单 AVD 多进程 | `E4IndependentProcessIsolationTest` + Debug-only `E4LocalProcessService` / `E4RemoteProcessService` | 不同 Linux PID、独立 SQLite 文件、跨进程数据隔离、进程死亡后 Inbox 持久化和新 Service Epoch | 同一模拟器的两个进程不是两个网络主机；同模拟器长消息 UDP 测试明确 Ignore |
| 双 AVD Gate 0 | `E4DualAvdUdpTopologySmokeTest` | 两个独立 cold-boot AVD guest 之间直接双向 UDP 拓扑预检 | 不代表生产协议消息交付或网络切换 |
| 双 AVD Gate 1 | `E4DualAvdProductionDeliveryTest` + `.github/workflows/e4-gate1-dual-avd.yml` | 真实 TrackingService 发送/接收、fragment window、ACK bitmap、最终确认、Inbox SQLite 持久化 | 固定 Wi-Fi、API30、同一 /24；不代表 VPN/hotspot/STA+AP/Path A→B/自然发现 |
| 真实设备 | ZTE A2023BH、Note8、Redmi 4X 历史现场日志 | 厂商系统、真实无线、后台限制和多设备交互的阶段性证据 | 不由 CI 自动覆盖；旧现场结果不绑定当前 integration SHA |

## 2. 专项场景矩阵

| 场景 | 已有测试 | 当前证据 | 主要缺口 |
|---|---|---|---|
| NET-SNAP-01 | `NetworkSnapshotProviderTest` | FakeReader capture/assembly 6/6 | AndroidNetworkReader 真系统适配、TrackingService 实际消费、API21–22/API23+ 系统行为 |
| NET-CB-01 | `LanNetworkEventFilterTest`、`TrackingServiceNetworkCallbackLifecycleTest`、`TrackingServiceNetworkCallbackRegistrationRollbackTest` | Unit + Service Integration | AVD 实际 callback 变化、重复/乱序事件、STA replacement |
| LAN-PATH-01 | `TrackingServiceLanFallbackIntegrationTest` | 从生产 Service send 入口注入 Path A 失败并验证 Path B 收包 | AVD 真实 Android Network/route 级 Path A 故障 |
| ACK-RACE-01 | `LanChatAckIngressReceiptTest`、`TrackingServiceAuthenticatedAckUdpIntegrationTest` | Unit + Service Integration | AVD 中 ACK capture、Listener Lease revoke、socket close、异步 persistence/continuation 竞态 |
| DISCOVERY-01 | `LanPeerChallengeAckPolicyTest`、broadcast ingress/peer route 策略测试 | Unit / partial Service | 自然 peer.hello→认证→endpoint exchange→单播→ACK 完整闭环 |
| SERVICE-RECOVERY-01 | `TrackingServiceLifecycleTest`、`E4IndependentProcessIsolationTest` | Service Integration / 单 AVD 进程重启 | Network change 与 Service/Listener restart 交错 |
| E4-PROCESS-01 | `E4IndependentProcessIsolationTest` | 单 AVD | 新增 XML 核验需证明两个关键测试真实执行且未 skip |
| E4-GATE1-01 | `E4DualAvdProductionDeliveryTest` | Gate1 #58 已通过；#59 验证新断言 | 当前 #59 终态待定 |

## 3. E4 Gate 1 #58 已核实事实

- Run `51616720024`，tested SHA `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`，Job success。
- 两个独立 cold-boot AVD，API30，Wi-Fi-only，同一 /24；测试前执行进程与 8887/8888 socket 基线清理。
- Sender/Receiver 角色 PID 分别记录为 5303 / 5376。
- 两条 2700 字符消息各 9 个协议分片，均 `ackBitmap=111111111`、`targetStatus=acked`；Receiver Inbox committed，`partialFragments=0`。
- 该证据是固定 Wi-Fi 双 AVD 生产交付，不是 UDP Echo；不证明 VPN/热点/Path A→B/自然发现/ACK revoke race。

## 4. BATCH-AVD-01 已发现缺口与当前修复

1. `E4ProcessProbeService` 已阻止 Debug role Service 通过 Alarm/JobScheduler 启动默认进程 TrackingService，避免第二个 UDP Listener。
2. Gate 1 已采集 PID、Service socket、Listener runtime/registry count 和网络诊断；旧测试只输出 Listener count，未硬断言恰好一个。
3. integration commit `6eacf4d` 已增加 role PID/process/SQLite path、Listener/Registry count=1、socket bound/open、receiver listener thread active 硬断言。
4. 单 AVD isolation job 旧日志显示 5 个测试开始、3 个 skipped，但没有清晰逐项报告。commit `6eacf4d` 已增加 JUnit XML 核验与 Artifact 上传，要求以下两项存在且不得 skipped/fail/error：
   - `servicesRunInDifferentProcessesWithIndependentSqliteLedgers`
   - `completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch`
5. 新断言仍待 Build #4545 Run `51644091229` 和 E4 Gate 1 #59 Run `51644091238` 终态确认；此前不得标记完成。

## 5. 明确未覆盖

VPN 与底层 Wi-Fi/移动网络并存、Hotspot/AP/STA+AP、AP roaming、多接口与 active Network 替换、系统级 Path A→B、ACK receipt/Listener Lease revoke 竞态、自然发现完整闭环、网络切换与 Service restart 交错、长期后台/功耗/OEM/真实射频。

## 6. 下一步

等待 Build #4545 与 E4 Gate 1 #59 所有 Jobs 终态；检查新增断言真实执行、XML 报告与 Artifact。失败保留、修复、重跑。通过后完成 AVD-01 首个 Harness validity 子项，再进入已授权的 P19-NSP-02；NET-SNAP-01/NET-CB-01 adapter 验收同步纳入该批。


## 7. BATCH-AVD-01 结案证据与覆盖边界

| Gate | 最终 SHA | 结果 | 证据 |
|---|---|---|---|
| Build #4552 | `a5dda4174f0ca779728ca1deaf7e092f70313d0a` | 10/10 Jobs success | Run `51685111361` |
| E4 Gate 1 #65 | `a5dda4174f0ca779728ca1deaf7e092f70313d0a` | success | Run `51685111266`，artifact `17808619152` |
| LanChatStorePersistenceTest | `a5dda4174f0ca779728ca1deaf7e092f70313d0a` | 39/39 pass，0 failure/error | artifact `17808811751` |
| E4 process/SQLite isolation | `a5dda4174f0ca779728ca1deaf7e092f70313d0a` | 两项指定测试真实执行并通过 | artifact `17809096627` |
| Dual-AVD topology smoke | `a5dda4174f0ca779728ca1deaf7e092f70313d0a` | 两端 Wi-Fi Network/LinkProperties route ready，direct UDP echo pass | Build #4552 topology job |

**覆盖边界：** 固定 Wi-Fi/API30 双 AVD 不证明 VPN、Hotspot/STA+AP、active network switching、生产 Path-A→B、natural discovery end-to-end 或 Listener ACK revoke race。后续按专项 ID 继续，不扩大本批结论。


**编号勘误：** 本矩阵中原写 Build #4553 / Build #4553 topology job，正确均为 Build **#4552**（Run ID `51685111361`）。该 run 的 topology smoke job 已完成且成功。


## 8. NET-SNAP-01 / P19-NSP-02 最新覆盖状态（2026-12-25）

| 项目 | 状态 | 最终证据 | 仍未覆盖 |
|---|---|---|---|
| Provider capture/assembly（FakeReader seam） | PASS | NSP-01 Provider unit tests；Build #4556/#4557 单测套件 | 真实系统接口仍需以 AVD/实机验证，不把 FakeReader 等同真实 adapter |
| TrackingService Provider 接入与 Generation 发布 | PASS | `TrackingServiceNetworkSnapshotIntegrationTest` 3/3；Build #4557 artifact `17810781548` | 多 Service 实际并发/系统回调顺序另属 NET-CB-01 / SERVICE-RECOVERY-01 |
| AndroidNetworkReader 真机系统 API adapter | PASS（API30 Wi-Fi AVD） | E4 Gate 1 #69 Run `51690329886`，artifact `17810432337`；sender `10.0.2.16/wlan0`、receiver `10.0.2.17/wlan0`，Transport WIFI，IP 与 wlan0 一致 | VPN、mobile-only、Hotspot/STA+AP、VPN+Wi-Fi coexistence、OEM 行为 |
| E4 Gate 1 production delivery | PASS | Build #4557 10/10；Gate 1 #69 success；两条 2700-char / 9-fragment / final ACK / Inbox commit | 不代表自然发现、Path A→B、ACK revoke race 全部覆盖 |

**CI 收敛：** Build #4556 Run `51690112082` 和 #4557 Run `51690329842` 均 10/10 Jobs success；Gate 1 #68/#69 均 success。Build #4555 首次 topology smoke failure 已在 attempt 2 成功，且后续 #4556/#4557 再次通过。旧 Python contract 失败在 Provider 归属契约修正后通过。生产 runtime 未改。
