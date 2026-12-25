# AVD 集成验收能力建设与 P19 批次执行计划

> 文档性质：Device Finder 当前阶段执行计划与验收能力建设主记录。  
> 权威关系：全局状态以 `GOVERNANCE_MASTER.md` 为准；工作线状态以 `WORKSTREAM_REGISTER.md` 为准；本文件保存 AVD 覆盖、验收批次和 P19 执行依赖。  
> 本计划不授权生产同步、PR #19 整包合并、APK 安装、服务部署或真实设备操作。

## 1. 用户确认的推进顺序

**DEC-20261225-001 — ACCEPTED**

按以下顺序推进，不按传统“先吸收代码、最后补测试”的方式倒置：

1. **恢复权威状态**：读取权威文档、分支台账和专题报告，刷新 GitHub HEAD、PR、CI/AVD 证据，识别已完成/已拒绝/待验收/确实未落地事项。此步骤本轮已完成初次核对。
2. **先推进验收能力建设**：先完成 AVD-01 覆盖矩阵和当前 Harness 有效性核查，再按缺口增强 AVD-02/03；不重复建设已有的双 AVD、三服务进程 Harness。
3. **再推进功能批次，并同步专项测试**：只处理既有决策中明确未落地且已授权的工作；代码、专项测试、故障场景、CI 和 AVD 证据一起推进。旧回归通过不能替代新专项验收。
4. **最后批次收敛**：每批按精确 SHA、测试、所有 Actions Jobs 终态、AVD 证据、未覆盖风险和授权状态收口；完成 P19 有效增量后再决定下一阶段。

本顺序不改变生产/集成双分支职责：`feature/lan-p2p-v2-only` 仍是唯一生产权威分支；`integration/device-finder-mainline` 是唯一长期日常集成分支。运行时代码和测试只在集成分支按批次推进；生产分支本轮只做权威 Markdown 记录。

## 2. 本轮恢复到的实时基线

核验时间：2026-12-25；提交本计划前再次核对。

| 项目 | 当前事实 |
|---|---|
| 生产权威分支 | `feature/lan-p2p-v2-only` |
| 生产 HEAD（本计划写入前） | `4421afe55f409160504298d37adbad1e1921a890` |
| 长期集成分支 | `integration/device-finder-mainline` |
| 集成 HEAD | `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f` |
| PR #19 | Open / Draft / Unmerged；来源 `test/stage0-cross-platform-faults-20261218` @ `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；不整包合并 |
| NSP-01 | 已完成：Provider 独立 capture/assembly seam 与测试；`NetworkSnapshotProviderTest` 6/6；Android 单测 619 项通过 |
| NSP-02 | 用户已授权在集成分支选择性接入 Provider；当前 HEAD 中 Provider 类/测试存在，但 `TrackingService` 尚未接入；不得整文件替换 `TrackingService.java` |
| Build #4544 | Run `51616719900`，精确 tested SHA = 集成 HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`；10/10 Jobs completed/success |
| E4 Gate 1 #58 | Run `51616720024`，同一精确 SHA；Job completed/success；Artifact `17781410574` |
| 历史失败 | E4 Gate 1 #38 / Run `51561587190`，tested SHA `a6735aa5ef49e7ffe29cc70c091a332c7aa83358`，failure；保留为失败历史，不覆盖 |
| #58 交付证据 | 双 AVD 固定 Wi-Fi、API 30；两条 2700 字符消息各 9/9 fragment ACK，Outbox target acked，Receiver Inbox committed，partialFragments=0；sender/receiver 角色 PID 分别记录为 5303/5376 |

### 2.1 当前 E4 证据边界

E4 Gate 1 #58 是有效的双 AVD 生产发送/接收链路证据，不是简单 UDP Echo：它验证真实 `TrackingService`、分片窗口、ACK bitmap、最终确认、Inbox 持久化和固定 Wi-Fi 下的双 AVD UDP 交付。

它**不证明** VPN、热点/STA+AP、多接口切换、Path A→B 系统路由故障、自然发现全闭环、Listener Lease 撤销竞态或 OEM 无线行为。

Harness 有效性仍有一个具体待补点：`E4DualAvdProductionDeliveryTest` 会采集 receiver runtime/registry listener count、Service socket 和网络信息，但目前这些 listener count 主要进入诊断文本，尚未找到对“唯一有效生产 Listener/Socket owner”的明确硬断言。Build #4544 的单 AVD isolation job 显示 5 个测试启动、3 个 skipped（含被明确 Ignore 的同模拟器长消息用例）；当前日志没有清晰列出每个非 skipped 测试的独立结果。因此不能只凭 Job success 宣称进程/DB/Socket 全部验收完成。

另有既有 `E4IndependentProcessIsolationTest`，覆盖不同 Linux PID、不同 SQLite 文件、跨进程数据隔离和进程死亡后的 Inbox 持久化；不得重建该能力，下一步是确认该测试在 CI 中的实际执行与结果可观测性，并补足 Gate 1 单 Listener 归属断言。

## 3. AVD 建设批次

### BATCH-AVD-01 — 覆盖矩阵与 Harness 有效性审计

状态：`IN_PROGRESS`；本计划写入后首先执行。

交付物：
- 将 Unit、Service Integration、单 AVD 多进程、E4 Gate 0 双 AVD UDP topology、E4 Gate 1 双 AVD 生产交付、真实设备的现有覆盖映射到功能/故障场景。
- 对每项区分：已验证、部分验证、仅诊断采集、未覆盖、设备待证。
- 审计测试是否确实运行：测试发现数、passed/failed/skipped/ignored、故障是否触发目标断言、tested SHA 与 artifact 对应。
- 审计 E4 进程/数据库/Socket 归属：PID、Service 进程名、SQLite path、UDP 8888/8887 socket owner、Listener runtime/registry count、Service Epoch、清理后资源状态。
- 不把环境启动失败、测试 Harness 缺陷误归为生产功能失败；也不把 Job success 误判为专项测试通过。

首个聚焦项：补齐 Gate 1 唯一 Listener/Socket owner 的硬断言，并让单 AVD 进程/SQLite isolation job 明确输出每个测试的实际执行结果；保留 #38 失败和 #58 成功两组历史证据。

通过条件：
- 每个已声称通过的场景都有精确 tested SHA、真实测试执行结果和目标断言证据。
- 关键进程/数据库/Socket 不匹配时测试必须失败，而不是只打印诊断。
- 未覆盖范围明确登记，不以 Gate 1 通过扩大结论。

### BATCH-AVD-02 — 统一专项验收契约与证据模板

依赖 AVD-01 初步矩阵。定义每个专项的行为变化、风险、不变量、前置拓扑、故障注入、预期结果、失败判据、测试层级、证据文件和退出条件。统一记录代码 SHA、测试 SHA、实际 tested SHA、Run/Job 终态、Artifact、设备/AVD 配置、PID/DB/Socket 归属、未覆盖项。

Skill/模板只负责流程和判定；测试代码负责断言；AVD Harness 负责环境、故障注入和证据采集；GitHub Actions 负责执行与留档。先复用现有能力，不建设平行工具或 ChatGPT 插件。

### BATCH-AVD-03 — 两个首批专项试点

1. **NET-SNAP-01 / NET-CB-01**：真实 Android NetworkSnapshotProvider adapter、Service 接入、网络状态变化/callback 顺序/重复事件/STA replacement；区分 FakeReader 逻辑验证与 Android 系统适配器证据。
2. **LAN-PATH-01 / ACK-RACE-01**：从生产 Service 真实发送入口触发 Path A send failure，验证 Path B 收到；验证 ACK capture 与 Listener Lease revoke、持久化、continuation 的竞态。复用已有 `TrackingServiceLanFallbackIntegrationTest`、`LanChatAckIngressReceiptTest` 等，不重复写 helper-only 测试。
3. **DISCOVERY-01 / SERVICE-RECOVERY-01**：自然发现、身份认证、端点交换、发送、ACK 完整闭环；网络切换与 Service/Listener 重启交错。列为后续试点，不在 AVD-01 前同时开工。

## 4. P19 功能批次（沿用既有决定，不重新审查）

### P19-NSP-02 — Provider 的 TrackingService 选择性接入

状态：`AUTHORIZED / NOT_IMPLEMENTED`。在 AVD-01 的测试有效性门槛确定后执行。

- 仅在 `integration/device-finder-mainline`。
- 以现有 `NetworkSnapshotProvider` 和 `NetworkReader` 测试 seam 为基础，选择性替换当前 Service snapshot assembly 入口。
- 保留现有锁、Generation 单一写入点、完整快照门槛、下游消费者和生命周期顺序。
- 不整体替换 `TrackingService.java`；不顺手吸收 PR #19 其他功能；不修改生产权威分支；不合并 PR #19。
- 必须有 Service 接入专项测试、旧回归和 AVD adapter 证据；FakeReader 通过不能写成真实 Android adapter 已验证。

### P19-OUTBOX-ELIGIBILITY

状态：`DESIGN_ACCEPTED / NOT_INTEGRATED`。

- 在完整最多 200 条有界快照上先执行 message-level/per-target eligibility，再选择最多 9 条；不采用来源 50 条读取上限，不引入当前阶段不必要的 keyset paging。
- target eligibility 必须考虑当前 endpoint 的 retry cooldown；批量读取 target snapshot，避免 N+1 查询。
- 保留现有 target-level build admission、事务性 attempt/ACK 门禁、3×3 批次和单一 Outbox scheduler。
- 不扩展容量公平性设计；只保留已确认的最低要求：7 天 TTL 可配置、TTL 到期只标 expired、自动终态历史清理与既有手动“清理已结束记录”并存、不自动删除未 ACK 且可恢复消息。

### P19-PEER-BACKOFF

状态：`DESIGN_ACCEPTED / NOT_INTEGRATED`。

- 保留当前唯一 Outbox scheduler/timer、reservation token 与 rollback/consume seam。
- 将已决定的递增 peer miss 状态接入唯一 peer failure policy；不新增第二 scheduler/timer。
- 保留 peer isolation、path invalidation、peer success reset、global scope 和并发 miss 去重语义。
- 不重新启动方案比选；按既有设计补实现和专项测试。

## 5. 每批统一退出门槛

- 变更前记录基线、行为变化、不变量和故障模型。
- 新增测试须证明目标故障下失败、修复后通过；测试缺陷与生产缺陷分开。
- 新专项测试与既有回归分别报告，互不替代。
- CI 所有必需 Jobs 到终态；失败保留、修复、重跑；记录最终 tested SHA。
- AVD 必须证明实际测试进程、数据库、Socket、APK/代码身份与预期一致。
- 记录未覆盖风险、真实设备必要性和授权状态。
- 不因 CI/AVD 绿灯自动合并、生产同步、安装 APK 或部署。

## 6. 暂停与禁止事项

- 不整包合并 PR #19；不重开已经完成的 ZL-03 A/B/D、ZL-04 或 NetworkCallback filter 评估。
- 不重复建设已有三服务独立进程 Harness、E4 Gate 0/1 或既有组件测试。
- 不把 PR #19 仍 Open 作为重新审查理由。
- 不以旧 CI 全绿替代新吸收功能的专项验收。
- 不修改生产 runtime、不改生产分支 PR、不安装 APK、不部署服务、不启动真实设备验收，除非另有明确具体授权。
- 不再深入扩张 Outbox 容量模型，除非实际阻塞或负载证据要求。

## 7. 当前唯一下一步

完成 BATCH-AVD-01 的覆盖矩阵和 Gate 1 Harness 有效性审计；优先核实“单 Listener/Socket owner 硬断言”和单 AVD isolation 测试的真实执行结果。完成后再进入 P19-NSP-02，不并行启动多个功能批次。


## 8. BATCH-AVD-01 覆盖矩阵与 Harness 修复进度

详细矩阵：`docs/AVD_COVERAGE_MATRIX_20261225.md`。

- 已完成 Unit、Service Integration、单 AVD 多进程、E4 Gate0/1、历史实机覆盖初始盘点。
- 发现 Gate1 Listener count 只诊断、缺唯一 owner 硬断言；单 AVD isolation job 缺少逐项测试报告。
- integration commit `6eacf4d21f1a83b4ce73d6e24fe415033a63fc64` 已加入 PID/process/SQLite path、Listener/Registry count=1、socket bound/open、receiver listener thread active 断言；Build workflow 增加两个 isolation 测试的 JUnit XML 必须通过核验与 Artifact 上传。
- Build #4545 / Run `51644091229` 与 E4 Gate1 #59 / Run `51644091238` 记录时仍在执行；本批未结案。
- 下一步：等待所有 Jobs 终态，核对实际测试报告和 Gate1 断言；失败保留并修复重跑。


## 9. BATCH-AVD-01 最终验收记录（2026-12-25）

- Tested integration SHA：`a5dda4174f0ca779728ca1deaf7e092f70313d0a`。
- Build #4552 / Run `51685111361`：10/10 Jobs success；APK build、Python/Windows checks、Android unit tests、E4 process isolation、双 AVD direct UDP topology smoke 全部成功。
- E4 Gate 1 #65 / Run `51685111266`：success；sender/receiver instrumentation 均为 `OK (1 test)`；artifact `17808619152`。
- `LanChatStorePersistenceTest`：39 tests、0 failures、0 errors；`finalMessageAckCompletesFragmentBitmapWhenLastFragmentAckRaces` 在最终 SHA 报告中真实执行并通过（artifact `17808811751`）。
- E4 process/SQLite isolation：`servicesRunInDifferentProcessesWithIndependentSqliteLedgers` 与 `completedInboxSurvivesReceiverProcessDeathAndUsesFreshServiceEpoch` 均在最终 SHA 报告中真实执行并通过（artifact `17809096627`）。
- Dual-AVD topology smoke：Sender/Receiver 均通过 Wi-Fi NetworkCallback readiness；LinkProperties 同时具有本机地址与对端路由；direct UDP echo passed。修正仅在 androidTest Harness。
- 证据边界仍为固定 Wi-Fi/API30 双 AVD；VPN/Hotspot/STA+AP/active network switch/production Path-A→B/natural discovery/Listener ACK revoke race 不在本批覆盖范围。


**编号勘误：** 本计划 §9 原写 Build #4553；正确编号为 Build **#4552**（Run ID `51685111361`），10/10 Jobs success。E4 Gate 1 #65（Run ID `51685111266`）success。


## 10. P19-NSP-02 最终验收（2026-12-25）

- Integration tested SHA：`bdb9549ca8eeaf8ae31ef5758bc5518e352d28ba`。
- Build #4556 `51690112082` 与 #4557 `51690329842`：均 10/10 Jobs success；E4 Gate 1 #68 `51690112028` 与 #69 `51690329886`：均 success。
- `TrackingServiceNetworkSnapshotIntegrationTest` 3/3：VPN 空 IPv4 不跨接口回填；不完整快照不推进 Generation/changed_at；旧 in-flight capture 不覆盖更新 capture。Build #4557 单测 artifact `17810781548`：96 suites、623 tests、0 failures、0 errors。
- Gate 1 #69 在两台独立 API30 AVD 上真实执行 AndroidNetworkReader：sender `WIFI/wlan0/10.0.2.16`、receiver `WIFI/wlan0/10.0.2.17`、gateway `10.0.2.2`；两端地址均与各自 guest wlan0 相符。Gate 1 两条 2700 字符消息各 9 fragments，ACK bitmap `111111111`，Outbox acked，Inbox committed；进程/SQLite 隔离通过。
- Gate 0 dual-AVD direct UDP topology smoke：#4556、#4557 success。#4555 attempt 1 failure、attempt 2 success，保留为环境瞬时失败及重测记录。
- 证据边界：本次真实 adapter 覆盖 API30 Wi-Fi；VPN、移动网络、Hotspot/STA+AP、活动网络切换、OEM 系统仍未由本批 AVD 证明。
- 生产 runtime 未修改；不等于整个 LAN P2P 全部验收完成。
