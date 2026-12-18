# TrackingService 单文件审计与风险台账

> 建立日期：2026-12-01  
> 审计范围：仅 `app/src/main/java/com/example/devicefinder/TrackingService.java`  
> 基线分支：`feature/lan-p2p-v2-only`  
> 审计建立时复核基线 HEAD：`684d65c66b02847b0368051bcda628becfb89419`（历史快照，非当前分支 HEAD）
> 审计基线 TrackingService Blob：`8be30a62c67033284ff141fd04ce508866f11101`  
> 2026-12-08 复核：生产权威分支当前同路径文件 Blob 仍为 `8be30a62c67033284ff141fd04ce508866f11101`；该单文件内容与审计基线一致，但不代表调用方、测试或运行时行为均已复核。  
> 文件规模：11,161 行（按换行分割计数）  
> 状态说明：本表将前序静态审计结论作为待复核线索登记；由于部分结论来自先前分段读取，实施前必须在目标生产 SHA 上重新定位代码、调用链和相关测试。正文中各处“当前 HEAD/当前基线”均指相应子审计发生时的快照，不代表当前远端分支 HEAD。此台账不是对当前运行时行为的完整证明。

---

## 1. 证据与状态约定

### 1.1 证据等级

- **E0 线索**：搜索命中、命名推断、旧日志或未经复核的讨论。
- **E1 静态定位**：在固定文件 SHA 上找到代码位置，但调用关系/触发条件未完整确认。
- **E2 调用链确认**：已检查入口、调用链、状态条件和相关退出路径。
- **E3 自动化复现**：有针对性测试或故障注入稳定复现。
- **E4 设备/真实环境验证**：在注明的 Android 版本、设备、网络和构建中复现或验证。

证据等级不自动代表严重程度。风险等级与证据等级分别记录。

### 1.2 状态

`NEEDS_REVALIDATION` 表示从前序审计继承、需要当前 HEAD 重新定位；`CONFIRMED` 表示已完成当前快照上的证据闭环；`APPROVED` 表示修复方案获批准；`IMPLEMENTED` 表示代码已提交；`VERIFIED` 表示指定验证层通过。

## 2. 风险台账

| ID | 风险主题 | 初始风险 | 当前证据 | 状态 | 建议处理顺序 |
|---|---|---|---|---|---|
| TS-LC-01 | NetworkCallback/Receiver/LocationListener 注册与 Service 销毁竞态 | 高 | E2：该子审计历史基线 HEAD `2953bf825ad318dd38dd0e5140c71fc47e095935`；TrackingService Blob `8be30a62c67033284ff141fd04ce508866f11101`。NetworkCallback 成对注册和 batteryMonitor 注册均缺少注册完成后的销毁复查；startLocationUpdates 多 Provider 注册与 onDestroy removeUpdates(this) 可交错。热点 Receiver 已有注册后复查/注销保护，说明此类竞态可被显式闭合。 | CONFIRMED（静态竞态；E3/E4 复现待做） | T1 |
| TS-LC-02 | 临时 LocationListener 未纳入统一销毁清理 | 中 | E2：`requestSingleLocationAndReport()` 创建局部 singleListener 与独立 timeoutHandler，最长 60 秒超时任务未保存在 Service 字段；onDestroy 仅 `removeUpdates(this)`，不会移除该 listener 或该 timeoutHandler 的 callback。迟到回调可调用 sendReport；其 worker 入口的 `serviceDestroyed` guard 会阻止销毁后实际执行报告网络工作，但提交/拒绝日志路径仍可能被触发。 | CONFIRMED（静态清理缺口；运行时影响待验证） | T1 |
| TS-DB-01 | Store 关闭等待是否遗漏 reportExecutor 数据库写入 | 低（仅保留动态边界核验） | E2：检查 sendReport()/flushPendingReports() 及 TrackingService 内 Store 直接引用，未发现 reportExecutor 报告路径访问 LanChatStore | NO CONFIRMED DEFECT (static audit)；DB-LC-01 监听线程退出/Store 关闭边界仍待动态验证 | T1/T3 |
| TS-DB-02 | Service 销毁与延迟任务重新入队/执行器关闭竞态 | 低（动态边界待验证） | E2：核对销毁顺序、Scheduler/执行器关闭、各类任务拒绝处理及 Fragment ACK 提交拒绝后的状态清理 | NO CONFIRMED DEFECT (static audit)；Handler postDelayed 检查与提交之间窗口待动态验证 | T1 |
| TS-DB-03 | Store 引用发布/清空、旧新 Service helper 交叠及 Listener 退出边界 | 中（边界待验证） | E2：lanChatStore 为 volatile；LAN DB 执行器/Scheduler drain 后清空引用并 close；reportExecutor 无直接 Store 引用 | NO CONFIRMED DEFECT (static audit)；DB-LC-01 listener thread join 超时后是否仍处于同步 DB 操作待动态验证 | T1 |
| TS-DB-04 | Outbox/ACK/Inbox/Fragment SQLite 事务原子性与崩溃恢复 | 中（故障注入未做） | E2：检查 enqueue/recipient snapshot、ACK、Inbox persist-before-ACK、fragment assemble/commit/ACK 事务及幂等路径 | NO CONFIRMED DEFECT (static audit)；断电、强杀进程、磁盘写失败未验证 | T1/T3 |
| TS-DB-05 | Android/Python Outbox、接收去重表与 Peer 历史长期增长 | 高 | E2：生产 Android Outbox 有待发送硬上限/7d TTL、终态仅手动清理；生产 Python Outbox 无行数/正文上限、无 TTL/清理；两端接收去重表无清理；Peer 历史行参与收件人快照。Python 候选已在隔离分支验证但未同步生产 | CONFIRMED (static audit)；生产跨端长期存储增长风险仍存在 | T3 |
| TS-DB-06 | Android LanChatStore 长期运行/存储压力验证 | 中 | E3：隔离分支 Run 46833148923 completed/success，8/8 Jobs；Android Robolectric 覆盖 Outbox 600、Inbox 800、Peer 300、Fragment 32 上限/TTL；不覆盖 Python DB | VERIFIED (isolated automated CI, Android only)；生产同步、真机与 Python 压力验证未执行 | T3 |
| TS-DB-07 | Python Outbox 容量与 TTL 边界 | 中 | E3：测试仓库隔离候选 Run 46855931048 completed/success，8/8 Jobs；Python 619 tests（1 skipped），覆盖 200 条/8 MiB/7d TTL、旧库迁移、并发容量、过期 ACK/分片 ACK 阻断；Android unit tests、Debug/Release APK 成功 | VERIFIED (isolated automated CI; independent review pending) | 完成 Draft PR #2 独立审查；生产同步需另行授权。Inbox/Peer/终态历史仅保留风险登记，不纳入 DB-07 |
| TS-RES-01 | WifiLock 延迟释放任务可能释放后续任务持有的锁；Service Destroy 可能提前释放仍被报告 worker 使用的锁 | 高 | E3：旧基线 W1/W3/W9 真实 HTTP 报告 worker回归失败；W2 生命周期测试失败；W4 真实 executor queue 测试失败；候选 W1–W9 与最终完整 CI Run `46817694652` 全通过 | VERIFIED（自动化）；真机/资源验证待做 | T1 |
| TS-RES-02 | 报告 worker 与 Service destroy 共享 WakeLock；onDestroy 可能在报告 worker 网络操作结束前释放 WakeLock | 中 | E3：隔离候选 Run `46820903943` 通过；生产单文件同步提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`；生产 CI Run `46822790859` attempt 2 通过，8/8 Jobs 成功 | VERIFIED（自动化：隔离 + 生产 CI）；真机/OEM/资源验证待做 | T1 |
| TS-TEST-01 | ACK bitmap 生命周期测试在 Service destroy 后使用 Service 所有的旧 LanChatStore helper 读取，违反异步 Store drain/close 生命周期 | 中 | E2：代码调用链确认旧 helper 在 executor drain 后会关闭；生产 CI attempt 1 曾失败，后续基线复跑通过；测试仓库修正后完整 CI + Android build 独立复跑均通过 | VERIFIED（isolated test-only；生产测试文件未改） | 隔离修正已验证；生产测试文件仍待单独授权同步 |
| TS-LISTENER-01 | Listener 已运行分支形成无实际健康检查的 8 秒自重排任务 | 中 | E2：当前 TrackingService Blob `8be30a62c67033284ff141fd04ce508866f11101`；`triggerRescueListener()` 的 alreadyListening 分支安排 8 秒任务，任务清除 scheduled 标志后再次调用同一方法；Listener 仍运行时再次安排，直到 Listener 停止或 Service 销毁。该分支不检查 Thread/socket 健康，也不执行恢复操作。调用入口包括网络变化、报告失败、6 小时心跳和启动等 | CONFIRMED（静态周期唤醒链；E3 资源/行为验证待做） | T1/T2 |
| TS-NET-01 | 无有效 LAN path 时 Primary ingress Lease 发布失败并触发 UDP 重启循环 | P0 / 严重 | E3：2026-12-09 Note8/ZTE 日志 stale Lease 分别 263/432 次、MulticastLock 获取分别 267/443 次；E2：修复前生产调用链确认无效 sentinel 仍进入 Lease capture。 | **PRODUCTION_SYNCED / CI_PASSED；DEVICE_NOT_VERIFIED**：生产提交 `8b38832d68888fe81877a063ff8ea98e09d9e5fe`，生产 CI Run `48318266939` attempt 2 8/8 success；无有效 Path 准入策略已同步 | 等待生产 APK 双机闭环；保留其他 Listener/Path/ACK 风险，不关闭 TS-NET-01 整体 |
| TS-NET-01-OUTBOX | Outbox `sent` attempt reservation 被误判为 final ACK，阻断 UDP payload/未确认分片 | P0 / 严重 | E3：隔离真实发送探针 `sendCalls=0`、Socket current、目标状态 `sent`；2026-12-09 Note8/ZTE 双端消息 ID 不交叉出现、Inbox durable 日志计数为 0（日志埋点不完整，不能单独断言网卡未收包）。 | **PRODUCTION_SYNCED / CI_PASSED；DEVICE_NOT_VERIFIED**：生产 `LanChatStore.java` Blob `64db7139718ae98e089d7b5ad41f4a6c0ca0535e`；生产提交 `8b38832d68888fe81877a063ff8ea98e09d9e5fe`；生产 CI Run `48318266939` attempt 2 8/8 | 安装新生产 APK 后验证真实 Socket send → 对端 Inbox durable → chat.ack → Outbox acked；失败时按 messageId/fragment/endpoint 分层定位 |
| TS-NET-02 | Secondary 路径 Peer 已验证，但空目标消息首轮准入/主 Listener 故障降级仍依赖 Primary | 高 | E2：当前 TrackingService Blob `8be30a62c67033284ff141fd04ce508866f11101`；Secondary 只发送 peer.hello；Peer route admission 不加入已有 Outbox target；空目标消息首轮 chat.message/fragment 只广播 primary address；发送入口要求 rescueSocketRef + 当前 primary path 已绑定。固定目标的次路径 RouteBinding 可选用，但主 Listener bind 失败时不提升 Secondary | CONFIRMED（静态跨路径首发/降级缺口；E3 模拟器复现待做） | T1/T2 |
| TS-NET-03 | 热点/AP-only 广播 ingress 的实现边界和 OEM 行为未充分验证 | 中 | E1；单文件范围不能证明外部绑定实现 | NEEDS_REVALIDATION | T2 |
| TS-NET-04 | VPN/移动数据/无互联网 Wi-Fi/故障 Wi-Fi 等网络状态的诊断分类可能不完整 | 中 | E1；需检查快照生成和所有消费方 | NEEDS_REVALIDATION | T2 |
| TS-DATA-01 | 历史记录按换行裁剪可能破坏多行长消息边界 | 中 | E1 | NEEDS_REVALIDATION | T3 |
| TS-DATA-02 | 上传日志快照与并发写入/保留清理 | 高 | E2：生产路径旧File引用存在误删风险；E3：隔离候选Run 47026439909，8/8 Jobs通过，覆盖不可变快照、活动日志隔离、上传租约互斥、HTTP 200成功清理、HTTP 503失败保留、上传期间7天保留清理保护 | 生产缺陷仍CONFIRMED；隔离候选VERIFIED（独立审查/真机/OEM/真实网络断连待完成） | T3 |
| TS-DATA-03 | SharedPreferences 读改写并发可能覆盖消息历史 | 中 | E1 | NEEDS_REVALIDATION | T3 |
| TS-EXEC-01 | maintenanceExecutor 中慢速配对任务可能阻塞路径维护 | 中 | E1；需测量任务时长、队列和拒绝策略 | NEEDS_REVALIDATION | T3 |
| TS-EXEC-02 | reportExecutor 线程数/裸线程/HTTP 超时和并发边界需量化 | 中 | E1；线程池总数不能直接等同运行时线程数 | NEEDS_REVALIDATION | T3 |
| TS-EXEC-03 | recentExecutions 的 200 上限可能只清理过期项而无硬容量上限 | 低/中 | E1 | NEEDS_REVALIDATION | T3 |
| TS-SEC-01 | 客户端静态密钥/默认 HTTP 与远程服务兼容迁移风险 | 高 | E1；服务端实现不在本次单文件审计范围 | NEEDS_REVALIDATION | T4 |
| TS-SEC-02 | UDP 控制命令缺少足够的重放防护/去重可能不一致 | 高 | E1；须按每条命令检查认证、nonce、时间窗和幂等语义 | NEEDS_REVALIDATION | T4 |
| TS-SEC-03 | URL 校验可能过宽，目标主机/协议约束不足 | 中 | E1 | NEEDS_REVALIDATION | T4 |
| TS-LOC-01 | coarse 精度模式下部分单次定位路径可能仍尝试更高精度 Provider | 中 | E1；不能据此推断必然获得 GPS 数据 | NEEDS_REVALIDATION | T1/T4 |
| TS-REPORT-01 | reportInFlight 并发门禁可能使覆盖 URL 的报告被跳过且无补偿调度 | 中 | E1 | NEEDS_REVALIDATION | T3 |
| TS-REPORT-02 | 单次报告 fallback 路径与批量路径的响应命令处理可能不一致 | 中 | E1 | NEEDS_REVALIDATION | T3 |
| TS-UI-01 | 浮动历史窗口、告警声音恢复和延迟 Handler 任务未统一纳入销毁清理 | 中 | E1 | NEEDS_REVALIDATION | T1 |

## 3. 审计边界与明确不作出的结论

1. 本专题首轮审计只覆盖 TrackingService 单文件；Manifest、其他 Java 类、Server2/Rescue2、数据库 Schema、系统 OEM 行为和真实网络均不在其直接证明范围内。
2. 不能仅凭 12 个 Executor 字段或 18 个核心线程配置就认定运行时存在 18 个常驻线程；必须区分对象创建、线程启动、任务活跃、空闲线程存活和系统实际资源。
3. 不预设应把所有执行器合并为少数线程池。ACK、发现、消息分片、持久化和报告任务可能需要隔离；应依据队列阻塞、拒绝、延迟和资源数据判断。
4. 不能把网络无 VALIDATED/无互联网判定为 LAN 不可用。
5. 不能把主 Listener 失败直接等同所有 AP/STA 路径失败；也不能在没有路径验证证据时宣称备用 Listener 已能独立承担全部发现和首发。
6. APK 内固定密钥不构成可靠秘密，但直接更换密钥可能破坏服务端兼容；安全修复必须设计迁移。
7. 静态代码存在某个分支，不等于该分支在真实设备必然发生；需要说明触发条件和测试层级。
8. 历史审计中的方法名、行号和判断不得直接沿用到不同 SHA；每次复核重新定位。

## 4. 推荐优先级与关闭条件

### P0：生命周期/数据安全类
优先复核 TS-LC-01、TS-RES-01、TS-NET-01、TS-DATA-02；数据库线已完成 TS-DB-07 Python Outbox 候选隔离验证，当前等待独立审查；DB-LC-01（Listener 退出与 Store 关闭边界）仍单独保留动态验证。Inbox/Peer/终态历史清理不由 DB-07 自动承接。

### P1：LAN 路径正确性
复核 TS-NET-02、TS-NET-03、TS-NET-04。修复必须覆盖 Wi-Fi 有/无互联网、Wi-Fi 故障、移动数据、热点/AP、STA+AP、VPN 开/关、DHCP/IP 变化和多设备场景，并明确哪些可自动化模拟、哪些必须真机验证。

### P2：后台任务、数据和安全
复核其余 TS-DATA、TS-EXEC、TS-SEC、TS-REPORT 项。安全项若确认存在可利用的未授权控制或重放风险，应提升优先级。

每项关闭必须具备：
- 当前基线上的源码定位和完整调用链；
- 明确触发条件、影响和根因；
- 最小修复方案与未选方案比较；
- 针对性测试和相关旧场景回归；
- 完整 CI 证据；
- 需要平台行为证明时的真机证据；
- 复杂度/资源/兼容性影响记录。

## 5. 不属于本轮单文件结论的项目

以下内容应另开专题或扩大审计范围，不得混入 TrackingService 单文件风险结论：Manifest exported/permission 配置、其他类中的 SQL 拼接/日志脱敏、FileLogger 轮转实现、Android OEM 热点广播行为、服务端密钥轮换能力、完整健康/运动数据架构、第三方 SDK 合规性。

---

## 关联文档

- [治理总纲](TRACKING_SERVICE_STABILITY_GOVERNANCE.md)
- [实施进度](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md)
- [状态与资源所有权/生命周期契约](TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md)
- [LAN P2P 实施总路线](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md)


### TS-RES-01 专项更新（2026-12-02）

- 旧生产基线上的隔离回归测试已将风险从历史静态线索提升为可复现缺陷（E3）。W1/W3 使用真实报告 worker + 本机 HTTP 阻塞端点；W9 验证 Service Destroy 与真实报告 worker 交错；W2 是受控 worker 生命周期测试；W4 使用真实 reportExecutor 队列验证 destroy 后排队任务不应执行。
- 方案 A 已提交生产候选 `2120cefd171fde9a1e047b810c46d4a7de1d510f`，生产常规 CI Run `46810868823` 通过。该 CI 不包含专项 W1–W9 的独立证明。
- 测试仓库隔离验证分支 `test/trackingservice-wifilock-solution-a-2120cef` 已同步候选文件，Blob SHA `64a331bb3860d9bb3133396ab9e87f6fe91f6eef` 与生产候选一致；PR #1 当前等待专项 CI 结果。
- 状态拆分：缺陷 `CONFIRMED`；候选修复 `IMPLEMENTED`；修复验证 `OPEN / NOT VERIFIED`；真机与资源测量 `NOT RUN`。在专项回归、完整 CI 和测试质量审查通过前，不得将 TS-RES-01 标记为 `VERIFIED`。


### TS-RES-01 自动化验证结论（2026-12-02）

- 旧生产基线隔离测试保留了原始失败证据：W1/W2/W3/W4/W9 失败，W5/W6/W7/W8 通过；原始基线不是通过状态。
- 候选方案 A 的 `TrackingService.java` Blob SHA 为 `64a331bb3860d9bb3133396ab9e87f6fe91f6eef`，生产分支与隔离验证分支逐字节一致。
- 候选首次 Run `46812999967` 的 attempt 1 有 4 项非 WifiLock 测试失败，attempt 2 通过。调查确认 DiagnosticExecutor 测试存在全局 Probe worker slot 的异步释放竞态；ACK bitmap 测试在 Store 异步关闭窗口内查询旧 helper，存在测试时序竞态。
- 测试仓库隔离分支仅调整测试同步：在 DiagnosticExecutorTest 前等待上一 Probe worker 释放 slot；在 ACK bitmap 生命周期测试中等待 Store drain/close 完成后重新打开同一数据库核验持久化。没有删减、跳过或放宽断言，也没有改生产 DiagnosticExecutor/LanChatStore。
- 最终候选分支 HEAD：`65289303b84f140b039f1e53698c20e76eac4da3`；最终 CI Run `46817694652`：8/8 Jobs success，`:app:testDebugUnitTest` 与 Debug/Release APK 构建成功，Python、Windows Socket、双平台三节点模拟器、双平台 Rescue2 模型均成功。中间提交 Run `46817690330` 也成功。
- 结论：TS-RES-01 的 W1–W9 自动化回归与最终完整 CI 已通过，状态更新为 `VERIFIED (automated)`。这不代表 Android 真机、OEM 电源管理、现场网络或资源功耗已验收；这些仍为 NOT RUN。
- PR #1 保持 Draft/Open/未合并，仅作为隔离验证审查记录。生产候选文件 SHA 未变化，禁止把测试分支 PR 合并进生产仓库。

### TS-RES-02 相邻风险登记（2026-12-02）

- 当前报告 worker 会获取共享 `wakeLock`，并在 worker `finally` 中释放；Service 的 `onDestroy()` 也会检查并释放同一对象。
- 原始生产基线和方案 A 候选均存在这一所有权重叠；不是本次 WifiLock 修复引入的回归。
- Service destroy 若发生在报告 worker 的定位/HTTP 操作期间，`onDestroy()` 可能提前释放 WakeLock，worker 后续网络操作不再受该锁保护；worker finally 随后可能观察到锁已释放而不再执行释放。
- 当前证据为静态调用路径确认（E2），尚无专门并发故障注入测试或真机复现。不要直接扩大 TS-RES-01 修改范围。
- 后续独立验证建议：真实 report worker + 阻塞 HTTP endpoint；在请求进行中触发 Service destroy；断言 WakeLock 在 worker 完成前保持持有，完成后由唯一 owner 释放。另覆盖 queued report 在 destroy 后不启动/不 acquire WakeLock。


### TS-RES-02 自动化验证结论（2026-12-02）

- 旧基线测试分支 `test/trackingservice-wakelock-baseline-3cd9def`，原始基线 HEAD `09a711e229fd048b061f993f5e2eb769171acae7`，TrackingService Blob `3cd9def09d8f63c1e46cc0df13dba9814e1c67ea`。
- 旧基线 Run `46818936707`：W10 WifiLock 版本失败（属于 TS-RES-01）；W10 WakeLock active worker 版本通过；W11 的 destroy 后 WakeLock reacquire 断言失败。旧基线中 WakeLock active worker 断言通过，说明该特定竞争未由该测试稳定复现；但交叉验证随后证明 TS-RES-01 候选下失败，需结合交叉验证解释，不能把单次旧基线通过当作不存在缺陷。
- TS-RES-01 候选交叉验证 Run `46819761023`：W10 WakeLock active worker 锁保持断言失败；W10 WifiLock 通过；W11 不再失败。TS-RES-02 因此独立处理 active worker WakeLock owner 冲突。
- 隔离修复分支 `test/trackingservice-wakelock-ts-res02-fix`，HEAD `5fc356ccdd54198c8878506b04f91d3dd9a95f96`。生产候选代码改动仅在测试仓库：移除 `onDestroy()` 对报告 worker WakeLock 的释放，由报告 worker `finally` 唯一释放；同批修正 DiagnosticExecutor 测试等待真实 worker thread 完全退出后再结束清理。
- 最终 CI Run `46820903943`：`completed / success`，8/8 Jobs 成功。Android Job 执行 `gradle testDebugUnitTest assembleDebug`，`:app:testDebugUnitTest` 成功；Debug/Release APK 构建成功，Release `lintVitalRelease` 成功；APK artifact ID `15575162520`。
- CI 日志未提供逐测试 JUnit 报告，但 Android 单元测试 Gradle task 整体成功，故该任务没有失败测试。该结论属于隔离候选自动化验证，不等同生产代码已同步。
- 当前状态：TS-RES-02 隔离候选自动化验证通过；生产同步 = `IMPLEMENTED`（commit `8c181a0a10aecd97afc2b8559652a70a9b85bee9`，单文件）；生产 CI Run `46822790859` attempt 2 = `completed / success`（8/8 Jobs）；真机/OEM/后台限制/资源测量 = `NOT RUN`。
- 后续需独立审查修复差异与 finally 所有权，并在用户明确批准后才可同步生产；不得合并测试仓库 PR 作为生产同步方式。


### TS-RES-02 候选差异审查补充（2026-12-02）

- 对比隔离分支 `test/trackingservice-wakelock-tsres01-crosscheck` → `test/trackingservice-wakelock-ts-res02-fix`：ahead 3 commits、behind 0，差异仅 3 个文件。
- TrackingService.java 仅移除 onDestroy 对报告 worker WakeLock 的 release，保留 worker acquire 和 finally release；全文件检索未发现其他 WakeLock owner。reportInFlight 是单任务门禁，当前不存在多个报告 worker 并发 acquire 同一非引用计数锁的路径。
- DiagnosticExecutorTest 仅补充真实 worker thread join/终止断言；worker thread 引用在 started latch 放行前写入，清理先等待 Probe finally，再 join wrapper thread，修复的目标是避免测试之间的全局 worker slot 清理竞态。
- workflow 差异只涉及隔离分支触发范围/注释，不进入生产代码。
- 差异审查未发现额外生产行为改动；该审查属于本轮代码差异和静态调用点复核，不替代第二审查者或真机验证。
- TS-RES-02 当前状态：隔离自动化验证、代码差异审查及生产 CI 均通过；生产单文件同步已完成；真机/OEM/资源测量仍 `NOT RUN`。


### TS-RES-02 生产同步及 CI 跟踪（2026-12-02）

- 用户已明确批准单文件同步。
- 生产分支 `feature/lan-p2p-v2-only` 同步前 TrackingService Blob `64a331bb3860d9bb3133396ab9e87f6fe91f6eef` 与隔离 TS-RES-01 crosscheck 基线一致。
- 同步提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`；唯一变更文件 `app/src/main/java/com/example/devicefinder/TrackingService.java`；提交 diff 仅移除 onDestroy 的 WakeLock release 并补充注释。
- 同步后 Blob `8be30a62c67033284ff141fd04ce508866f11101`，与隔离候选 Blob 完全一致。
- 生产 CI Run `46822790859`（head 同步提交）attempt 1：7/7 非 Android Jobs 成功；Android `testDebugUnitTest` 475 项中 1 项失败，失败点为既有 `TrackingServiceLifecycleTest.java:850` 的 ACK bitmap/Store close 时序断言。
- 只重跑失败 Android build Job，未改代码；attempt 2 Job `143261645166` 成功。Android `testDebugUnitTest`、Debug APK、Release APK 与 `lintVitalRelease` 均成功，APK artifact ID `15576327795`（817,745 bytes）。最终 Run attempt 2 `completed / success`，8/8 Jobs 成功。
- Attempt 1 的失败登记为独立测试稳定性风险 TS-TEST-01；attempt 2 成功说明该测试时序不稳定迹象，不能将其当作 TS-RES-02 代码失败，也不能抹去 attempt 1 证据。
- 当前 TS-RES-02 状态：隔离自动化验证 `VERIFIED`；生产代码 `IMPLEMENTED`；生产 CI `VERIFIED`；真机/OEM/资源验证 `NOT RUN`。TS-TEST-01 需后续在测试仓库独立处理。


### TS-TEST-01 隔离修复验证结论（2026-12-02）

- 根因：测试在 Service Destroy 后继续通过 Service 持有的旧 `LanChatStore` helper 查询 ACK bitmap；生产 `closeLanChatStoreAfterExecutors()` 会等待已接受的执行器任务排空，随后清空 Service 引用并异步关闭该 helper。测试查询与关闭线程存在竞态，不能把偶发的 helper 访问失败直接认定为生产持久化缺陷。
- 旧测试精确基线：测试仓库分支 `test/trackingservice-ts-test-01` 提交 `9f611a6dbcfe2994e61fe2669d841e80a0d404a5`，测试文件 Blob 与生产相同为 `94ad72f4fa646a98e441b3e85ad1a09fb82964c7`。未经修正的基线在 Run `46824976283` attempt 1、attempt 2 均通过，但日志可见 CloseGuard 警告，说明单次成功不能排除竞态。
- 修正提交：`da66d7c17f61f1e0c11ba0542bb67625d591489e`，只改测试文件。等待 Store 引用清空且 `LanChat-Store-Close` 线程结束后，通过新建 helper 读取 ACK bitmap，验证数据跨 Store close/reopen 持久化；新 helper 在 finally 中关闭。未删除或放宽原有业务断言。
- 完整 CI Run `46825787742` attempt 1：8/8 Jobs success，Android `:app:testDebugUnitTest`、Debug APK、slim Release APK 成功；artifact ID `15576789536`。
- 稳定性复跑：同一 Run attempt 2 的 Android build Job `143271654336` success；`:app:testDebugUnitTest`、Debug APK、Release APK 再次成功；artifact ID `15578425041`。Run attempt 2 最终 `completed / success`。
- 生产分支当前 HEAD `533beaa5d2f1d38b77328b887070f42c5f244441`；生产测试文件 Blob 仍为 `94ad72f4fa646a98e441b3e85ad1a09fb82964c7`，生产 TrackingService Blob 仍为 `8be30a62c67033284ff141fd04ce508866f11101`。测试修正未同步生产，也未改生产 Java。
- 结论：TS-TEST-01 作为测试生命周期使用错误已在隔离测试仓库修复并通过完整 CI 与 Android build 复跑，标记 `VERIFIED (isolated test-only)`。这不代表生产测试文件已经更新；如需同步测试修正，仍需单独授权。未发现 TS-RES-02 生产修复引入该问题的证据。


### TS-LC-01 / TS-LC-02 当前 SHA 复核（2026-12-02）

- 复核基线：生产分支 `feature/lan-p2p-v2-only`，HEAD `2953bf825ad318dd38dd0e5140c71fc47e095935`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`；`TrackingServiceLifecycleTest.java` Blob `94ad72f4fa646a98e441b3e85ad1a09fb82964c7`。
- TS-LC-01：`registerNetworkCallback()` 在注册 default 与 Wi-Fi 两个 NetworkCallback 后没有 `serviceDestroyed` 复查；`registerBatteryMonitor()` 注册动态 Receiver 后没有销毁复查。`startLocationUpdates()` 在启动线程上连续请求多个 Provider，`onDestroy()` 的 `removeUpdates(this)` 与这些请求没有共同同步/注册后补偿。相邻的 `registerLanHotspotStateReceiver()` 已采用“注册→发布字段→检查销毁状态→必要时立即 unregister”的防竞态模式。
- TS-LC-02：`requestSingleLocationAndReport()` 的 listener 与 60 秒 timeout Handler 均为局部对象；`onDestroy()` 清理 Service 字段 `handler`、`locationManager.removeUpdates(this)`，不能代替清理该独立 Handler 上的回调，也无法按 listener 身份注销 singleListener。listener 的位置回调和 timeout runnable 均未先检查 `serviceDestroyed`。
- 影响边界：迟到的单次定位回调会调用 `sendReport()`；报告 worker 入口已有 `serviceDestroyed` 检查，故静态代码未证明它会在销毁后继续发起 HTTP 请求。当前确认的是系统监听/超时回调的生命周期清理缺口及销毁后的多余提交路径，不扩大为数据损坏或实际网络发送结论。
- 测试覆盖：当前 `TrackingServiceLifecycleTest.java` 中未检索到 NetworkCallback、动态 Receiver、LocationListener、`requestLocationUpdates` 或 `removeUpdates` 的注册/注销专项测试；E3 故障注入尚未执行，E4 真机/OEM 验证未执行。
- 本次只读审计未修改 Java、测试、Manifest、构建脚本或依赖；本台账更新仅记录证据，不代表代码修复获批。


### T0-A-02～T0-A-04：Store 关闭、锁所有权与 LAN Listener/Lease 当前 SHA 复核（2026-12-02）

- 复核基线：生产 HEAD `2953bf825ad318dd38dd0e5140c71fc47e095935`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`。Listener 运行时相关文件：`LanChatListenerRuntime.java` Blob `0e622ca4365b0b96f082c2dde5ffa5a206b61c6d`；`LanPathResourceOwner.java` Blob `1de8c516333bacc862bfecd34d0707bf6b075936`；`LanPathLifecycle.java` Blob `d82042b0fb04b5cbba9c0160697eee7a797c158f`。
- T0-A-02 Store 关闭：`reportExecutor` 没有直接访问 `LanChatStore` 的调用点。UDP authenticated ingress 的 Peer/Control/Message/Fragment/ACK 持久化分别提交到 `lanChatPeerExecutor`、`lanChatControlExecutor`、`lanChatIoExecutor`、`lanChatAckExecutor` 等；`onDestroy()` 对这些执行器 shutdown，Store closer 等待相关执行器终止后再清空引用并关闭 Store。Listener join 有界 1 秒，但已检查的 ingress 分支在 Listener 线程内只做解析/提交，SQLite 操作在被等待的执行器内完成；Listener 退出超时本身尚不能证明 DB 并发关闭。结论：当前静态调用链未确认 DB-LC-01 缺陷，仍需动态故障注入。
- T0-A-03 锁所有权：`wifiLock` 仅在单飞报告 worker 中 acquire，并在同一 worker `finally` 中按 `wifiLockAcquired` 释放；`wakeLock` 也由该 worker acquire/finally release。`onDestroy()` 不再提前释放这两把报告锁。未发现新的锁 owner 或延迟释放路径；真机/OEM 电源行为与资源前后测量仍未执行。
- T0-A-04 sentinel/Lease：`NO_WIFI`、`ERROR`、`UNAVAILABLE` 会使 LAN 发送门禁失败，协议 network scope 为空；版本化 Listener 要求当前 PathVersion、有效 fingerprint、已绑定 Socket 和精确 ingress Lease。Primary/Secondary Listener 在 Path Write Gate 下发布，ResourceOwner 与 PathVersion 绑定；Runtime/Registry 通过 Lease/Socket/Owner 身份比较删除，旧实例不能删除替换实例。完整路径快照失败时保留最后完整计划，完整空计划才退休旧路径。当前静态审计未确认 stale Lease 或无效 sentinel 被当作可用 LAN 路径的问题。
- 新确认的相邻风险 TS-LISTENER-01：`triggerRescueListener()` 在 `isListeningForRescue=true` 时安排 8 秒任务；任务执行后清除标志并再次调用 `triggerRescueListener()`，若 Listener 仍运行便再次安排。此链不检查线程/Socket 健康，也不做恢复动作；网络变化、报告失败或 6 小时心跳等任一触发源在 Listener 正常运行时即可启动持续 8 秒重排，直到 Listener 停止或 Service 销毁。该任务是单个有界调度任务反复重排，不是无限累积队列；但会造成不必要的周期唤醒，并可能与 Listener 自身指数退避重复。
- 当前主 Listener 真实失败退避为 5 秒起、乘数 3、上限 300 秒；失败线程 finally 会撤销自身 Lease、关闭 Socket、移除 Instance 后再安排重试。Secondary Listener 同样以 PathVersion/Owner 约束并在 Socket 关闭后移除 Instance。
- 本批只读复核未修改 Java、测试、Manifest、构建脚本或依赖；尚未对上述新发现实施修复，也未运行专项 CI/真机测试。


### TS-DATA-02 当前 SHA 复核（2026-12-02）

- 基线：生产 HEAD `44169209e447f72f27454873c5fab6810e4b7841`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`；`FileLogger.java` Blob `7cb7dab4206e237b7c1fb2010641b267747cd4bb`。
- `uploadLog()` 在独立裸线程中枚举 `device_log.txt` 与 `device_log_*.txt`，按 `File` 路径逐个读取并压缩；读取过程没有与 FileLogger 的 `fileExecutor` 建立屏障，也没有锁住活动文件/轮转。HTTP 200 且 `clearAfter=true` 时，按枚举时保存的 File 对象逐个 `delete()`。
- `FileLogger.log()` 将写入任务提交给独立单线程 `fileExecutor`；`writeToFile()` 可能因跨日或超过 5 MiB 将 `device_log.txt` rename 为唯一归档名，再创建新的 `device_log.txt` 并继续写入。上传线程持有的旧 File 对象只保存路径名，不是稳定文件身份；上传期间发生轮转后，按旧路径删除会命中新建的活动日志。即使未轮转，上传开始后追加到活动文件的新日志也可能在成功后被一并删除。
- 因此确认的是：`clearAfter=true` 的上传快照与清理边界不原子，可能丢失上传期间新增日志；不代表每次上传都会发生。HTTP 非 200 时不会执行该删除分支。
- 尚未做 E3 并发故障注入，也未做真机文件系统行为验证。建议后续最小候选采用 FileLogger 单线程执行器上的“封存活动日志/建立不可变上传快照”边界，上传成功后只删除本次快照文件；不得按活动日志路径清理，也不得在本专题中顺带改日志格式或轮转策略。该方案仅为候选，尚未获代码实施授权。
- 本次只读审计未修改 Java、测试或文件日志实现。


### TS-NET-02 当前 SHA 完整链路复核（2026-12-02）

- 基线：生产 HEAD `8b1398ebad799e03e03a3477aab78127b231c4b1`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`；`LanChatListenerPathPlan.java` Blob `a4c927f2a7a6c3e7d1269075a67e62e6c8396454`；`LanAdaptiveRouteSelector.java` Blob `b87b4e3d60a53968ab2f5d71753f8f35a47abff7`；`LanChatStore.java` Blob `976899b9ad71e3a817455814eb155b6748e64308`。
- Discovery：Primary `broadcastLanPeerHello()` 使用当前主路径广播地址；每个 Secondary Listener 启动时调用 `sendSecondaryPathPeerHello()`，在各自路径广播 `peer.hello`。`peer.hello` 仅建立 suspect presence 并发起同路径挑战；`peer.ack` 经过 nonce、Peer/endpoint、Ingress Lease/Resource Lease ID、Path Generation 校验后才持久化并写入路径 Registry。
- Message admission：`peer.ack` 成功后的代码明确说明 Registry route admission 只建立可复用认证路由，不会把 Peer 加入已创建消息的 Outbox 收件人集合。空目标消息开始发现窗口后，`transmitLocalUdpMessageInternal()` 的 `broadcasts` 仅由预先解析的 `preparedBroadcastAddress`（主路径）组成；首轮 `chat.message` 或前 8 个分片只向该广播地址发送。`LanChatStore.acknowledge()` 仅允许发现窗口内的该 message `chat.ack` 创建临时 target；`admitBroadcastFragmentAckTarget()` 仅允许发现窗口内首轮 0..7 分片的认证 fragment ACK 创建 target。
- 由此确认跨路径首发缺口：新 Peer 若只能通过 Secondary path 收到 peer.hello 并完成 route verification，但没有收到该 message 的首轮 payload，就不会产生该 message 的 ACK/fragment ACK，也不会进入现有 Outbox target；发现窗口关闭后该消息会被结算，不能再向晚加入设备补发。固定目标已有有效次路径 RouteBinding 时，`LanAdaptiveRouteSelector` 能选择该绑定并在主发送失败后尝试最多两个 fallback；这不能弥补空目标首轮广播只发 Primary 的问题。
- Primary 降级：`transmitLocalUdpMessage()` 先要求 `rescueSocketRef` 存在且 `hasUsableWifiLanPath()` 认定当前 Path Plan 的 Primary 已绑定。`startRescueListener()` 固定按 Path Plan Primary 启动；Primary bind 失败进入指数退避，未见按 Listener readiness 将仍可用的 Secondary 自动提升为新的 Primary。若 Primary 路径从完整 Path Set 中消失，Path Plan 可重新选择剩余路径；但“Primary 仍在 Path Set、其 Listener bind 持续失败、Secondary Listener 正常”这一状态没有独立发送降级通路。
- 本结论为 E2 静态调用链确认，尚未在三节点模拟器或真机复现。建议后续隔离验证两组最小场景：① A 的 Secondary-only Peer 在已有消息 WINDOW 内加入，首轮消息是否经该路径到达并被准入；② Primary bind 被故障注入、Secondary 仍健康时，Outbox 是否能经 Secondary 首发/重试。不要在修复前改变 WINDOW 截止时间或旧消息准入语义。
- 本次未修改 Java、测试、协议、数据库 Schema 或构建配置。


### TS-LC-01 / TS-LC-02 隔离候选进展（2026-12-02）

- 当前生产代码基线仍为 `TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`；生产 Java/测试代码未修改。
- 已在测试仓库 `shua00/rebackmyphone3test` 的隔离分支 `test/ts-lc-01-02-registration-destroy-race` 实施候选；基线提交 `481dc2cf6f9ee31afacbb7760adaeca91b30b939`，最终候选提交 `707d790b9accf0b584260e83193e8cd4055d11c4`。
- TS-LC-01 候选以 Service 实例级 `registrationLock` 串行化 Battery Receiver、NetworkCallback 成对注册、常规 LocationListener、单次定位 Listener 注册与 Service 销毁状态发布；销毁后入口拒绝注册，并统一注销/撤销 Receiver 与 NetworkCallback 引用。
- TS-LC-02 候选把单次定位 Listener、timeout Handler、timeout Runnable 纳入 Service 字段所有权；定位成功、60 秒超时、重复触发及 Service 销毁均走统一清理路径。
- 自动化测试包括注册临界区持锁期间触发 onDestroy 的确定性并发测试、销毁资源引用清理测试、销毁后注册入口拒绝测试，以及既有 Service 生命周期回归。
- 最终隔离 CI Run `46878452390` 全部成功：Python 校验、Android `testDebugUnitTest`、Debug APK、Slim Release APK 均通过；Artifact `app-diagnostic-and-slim-apks` 631,232 bytes，ID `15601671934`。
- 证据边界：已验证 Java 锁串行化和 Service 资源清理；没有模拟 Android Framework 内部注册 API 故障，也没有真机/OEM 定位与网络回调验证。不能将隔离 CI 通过等同于生产修复完成。
- 状态：隔离候选 CI 通过，等待独立审查。无第二个独立审查账号时保留隔离候选，不合并、不同步生产。生产同步必须另行明确授权。


### TS-LC-01 / TS-LC-02 基线一致性校正与复验（2026-12-02）

- 发现此前隔离候选 PR #3 的基线选择错误：其基于测试仓库 `feature/lan-p2p-v2-only2`（`TrackingService.java` Blob `9e2432c252b46f05c48c83aaa8319fd0174125e3`），与生产 Blob `8be30a62c67033284ff141fd04ce508866f11101` 不一致；尤其 `onDestroy()` 与 `triggerRescueListener()` 存在差异。PR #3 已关闭且未合并，其 CI 不作为生产等价候选证据。
- 已重新建立隔离分支 `test/ts-lc-01-02-registration-destroy-race-prod-baseline`，基于测试仓库 `test/ts-db-07-python-outbox-bounds` commit `85b9472b8f121d8dd5d18b2df485c1998cf35add`；该分支基线 `TrackingService.java` Blob 与生产完全一致（`8be30a62c67033284ff141fd04ce508866f11101`）。
- 新候选保留生产原有 `lanDispatchGate.closeService()` teardown publication：在关闭 Service dispatch gate 的 publication 内取得 `registrationLock`、发布 `serviceDestroyed` 并清理单次定位资源，再继续撤销 LAN Path Resource Owners；后续在同一锁内注销 Battery Receiver/NetworkCallback。
- 新候选验证代码 commit：`d311be6745e7e2a7d4c260def6e462568caa6010`。CI Run `46881280116` 8/8 Jobs 全通过：Python、Windows/Linux 三节点模拟器、Windows Socket Binding、Windows/Linux Rescue2 reference model、Android 单元测试、Debug APK、Slim Release APK、Artifact 上传。
- Artifact `app-diagnostic-and-slim-apks`：818,969 bytes，ID `15601129439`。
- 新 Draft PR #4：<https://github.com/shua00/rebackmyphone3test/pull/4>；仍等待独立审查。无第二个审查账号时保留 Draft，不合并。
- 生产 Java/测试代码仍未修改；生产同步仍需独立明确授权。真机/OEM Framework 回调故障注入尚未完成。


### TS-LISTENER-01 隔离候选进展（2026-12-02）

- 已复核生产 `TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`：`triggerRescueListener()` 的 already-listening 分支确实在 8 秒后再次调用自身；Listener 仍运行则继续安排下一轮。该判断与生产代码一致。
- 正确测试基线采用测试仓库 `test/ts-db-07-python-outbox-bounds` commit `85b9472b8f121d8dd5d18b2df485c1998cf35add`，其 TrackingService Blob 与生产一致。没有使用旧的 `feature/lan-p2p-v2-only2`。
- 隔离候选分支：`test/ts-listener-01-noop-reschedule-prod-baseline`；候选修改 commit `73e2cea0f99722588984a440197f0cd5c1cbe7a4`。
- 最小修改：already-listening 分支直接返回，删除无实际恢复动作的 8 秒递归重排状态；保留 Listener `finally` 中网络代际切换即时恢复和真实 bind/receive 失败指数退避。
- Python 源码契约测试已更新；CI Run `46883571471` 的 Python、Windows/Linux 三节点模拟器、Socket Binding、Windows/Linux Rescue2 reference model 等 7 个非 Android Build jobs 已通过；Android Build APK step 仍在运行，未有最终结论。
- 状态：隔离候选待完整 CI 结果；未创建 PR、未同步生产。若 Android Build 失败，必须读取日志并修复后复跑；不得将当前状态记为完成。


### TS-DATA-02 隔离候选验证（2026-12-03）

- 用户授权范围：仅测试仓库隔离分支实施并发回归与最小修复候选；生产代码不得修改/同步/合并。
- 测试仓库：`shua00/rebackmyphone3test`；分支 `test/ts-data-02-log-upload-snapshot`；隔离基线 `85b9472b8f121d8dd5d18b2df485c1998cf35add`。
- 代码验证提交：`5bbb78ece24cad2773574be0612df6e6a10891cc`；最终隔离分支 HEAD（含专题文档）：`d97fd19979e4ed7d6a9240cebd01552b4b230f40`。
- 候选实现：FileLogger 单线程执行器封存活动/归档日志为不可变快照；TrackingService 上传只读快照；成功且 clearAfter=true 只清理本次快照；上传失败或 clearAfter=false 保留快照；AtomicBoolean 租约拒绝重叠上传；活动上传期间 cleanOldLogs() 跳过上传快照，避免 7 天清理规则删除正在读取的文件。
- 新增 `FileLoggerUploadSnapshotTest` 四项回归：成功清理与新活动日志隔离、clearAfter=false 保留、租约互斥/释放后可重试、活动上传期间过期快照不被保留清理删除。
- 完整 CI：Run `47021532733`，completed/success，8/8 Jobs；Python、Windows Socket Binding、Linux/Windows 三节点模拟器、Linux/Windows Rescue2、Android 单元测试、Debug/Slim Release APK 均通过。Artifact `app-diagnostic-and-slim-apks` 820,553 bytes，ID `15680670168`。
- 详细测试和变更边界见测试仓库 [TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md](https://github.com/shua00/rebackmyphone3test/blob/test/ts-data-02-log-upload-snapshot/docs/TS_DATA_02_LOG_UPLOAD_SNAPSHOT.md)。
- 证据状态：E3 隔离自动化验证通过，已包含本地HTTP 200/503真实上传线程故障注入及异常路径连接disconnect清理；独立审查、真机/OEM文件系统行为、真实网络断连/远端中途断连仍未完成。生产缺陷不能因为隔离候选通过而标记为已修复。
- 生产分支源代码保持不变：TrackingService Blob `8be30a62c67033284ff141fd04ce508866f11101`；FileLogger Blob `7cb7dab4206e237b7c1fb2010641b267747cd4bb`。无生产同步、无合并、无生产CI。


### TS-NET-01 P0：Primary ingress Lease stale 循环（2026-12-03，GOV-2026-12-03-013）

- **证据基线**：生产分支 `feature/lan-p2p-v2-only` HEAD `74cce04635644a6e783254684bf1a93cfd835304`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`。旧记录中“静态审计未确认 stale Lease”只适用于当时证据，现已被现场日志和当前HEAD调用链推翻；保留历史记录，不再作为当前结论。
- **当前HEAD根因链**：`startRescueListener()` 在无 Path Plan 时仍可能从 `wifiLanFingerprint` 取得非空 sentinel（`NO_WIFI`/`ERROR`/`UNAVAILABLE`）。该情形 `listenerPathVersion == null`，走 legacy publication；`publishPrimarySocket` 将 sentinel 判为无效 fingerprint，跳过 `lanChatListenerRuntime.register()`，但后续以 `listenerPathFingerprint != null` 为条件仍调用 `LanChatDispatchContext.capture()`，返回 null 并抛出 `Primary ingress Lease became stale after publication`。MulticastLock 在 Socket bind、Lease register/capture 之前获取，导致每轮失败都先获取锁。
- **现场日志**：2026-12-03 19:05:29、19:05:34、19:05:39、19:05:44、19:05:49、19:05:54；每轮顺序均为 MulticastLock acquire → Lease stale exception → 5秒 retry。运行时症状已确认；此日志尚不能单独证明设备当时不存在有效AP候选，路径计划来源仍须结合当时网络快照核对。
- **独立待查**：每轮日志“第1次重连”与当前代码的 `recordFailure()` / `nextDelayMs()` 计数路径存在表象不一致，需检查 `LanChatListenerRetryBackoff` 实例、`markReady()`、服务实例重建和延迟任务取消/重入；不能预设是单一原因。
- **修复要求**：将有效路径准入前移；无有效 STA/AP path 时完全不创建 primary listener、不获取 MulticastLock、不安排固定重试；等待 Network/hotspot/path-plan 事件。允许经过严格验证的 `LOCAL_INTERFACE_CANDIDATE` AP path；不允许用“NO_WIFI即禁用UDP”掩盖热点路径。建立 startup readiness barrier，阻止 selfHeal 与初始 plan 竞争；仅真实有效路径 bind/receive 故障使用有界指数退避。HTTP报告失败与UDP恢复解耦。
- **回归要求**：覆盖无效 sentinel、有效 STA、AP-only候选、startup/selfHeal早到、无效→有效路径事件、有效→失效撤销、快速 generation 更新、stale Lease拒绝dispatch、无路径无轮询、HTTP失败不触发UDP Listener重启；断言无路径期间 MulticastLock不获取且无5秒/8秒唤醒循环。
- **状态**：P0 / CONFIRMED / IMPLEMENTING。隔离分支 `fix/p0-ts-net-01-primary-ingress-lease-20261203` 已从生产HEAD `74cce04635644a6e783254684bf1a93cfd835304` 建立；生产代码未改。

### TS-NET-01 P0：Outbox attempt reservation 被误判为 ACK（2026-12-06）

- **状态：CONFIRMED / ISOLATED_FIX_AND_CI_PASSED / PRODUCTION_NOT_FIXED。**
- 生产基线：`feature/lan-p2p-v2-only` 运行时代码 HEAD `ed388ef825cc6001ee6cc6933ade2be92acf2dfb`；`LanChatStore.java` Blob `976899b9ad71e3a817455814eb155b6748e64308`，与审计基线 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647` 一致。
- `markAttempt()` 将目标状态写为 `sent`，表示发送预算已预留；原 `isTargetAcked()` 和 `isTargetFragmentAcked()` 将其误当成 final ACK，导致发送在 UDP 调用前被阻断、未 ACK 分片被屏蔽。
- 隔离测试仓库真实 Outbox sender 探针 Run `47574318132` / SHA `0418b488043b87721d9c90a3b815cdbd883c742b` 动态观察到 `sendCalls=0`、Socket 仍 current、目标状态 `sent`。
- 隔离修复提交 `0e62357acaf9822d6cdb1ba62aa1cb53cb978033`；修正后的真实发送回归提交 `f11148a72c9ad3bfa1ea51c992eb74f1bcfaf1e8`；最终测试命名提交 `aa4723fe361c915c8406eee5cba8ecc360aec4e5`。Run [47580571988](https://github.com/shua00/rebackmyphone3test/actions/runs/47580571988) 精确对应最终 SHA，8/8 Jobs 成功。
- 测试覆盖真实 SQLite 状态门禁、fragment ACK bitmap、Coordinator、真实 Outbox sender 入口和解码后的协议数据报；发送端使用 loopback relay，不是双机真实 LAN 验收。
- 生产代码未修改、未合并隔离分支。需单独审议状态迁移/重试/恢复/ACK 的完整写入调用图后，才能制定生产修复方案。阶段0仍未通过。
- 专项证据与 CI 详情见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.34。


### TS-NET-01：Android Fragment / ACK Context 传播与 ACK 队列 revoke 竞态（2026-12-06）

- **状态：STATIC_AUDIT_COMPLETE / STATIC_RACE_CANDIDATE / DYNAMIC_NOT_VERIFIED。**
- 生产基线：`feature/lan-p2p-v2-only` 运行时代码 HEAD `ed388ef825cc6001ee6cc6933ade2be92acf2dfb`；审计基线 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647`。
- Fragment 接收的 Context 传播、durable fragment store、Fragment ACK、Inbox commit、cache cleanup、final Chat ACK 和 Path Gate 发送授权已静态映射；组件测试覆盖 Coordinator、SQLite Store、Context 和 Datagram Dispatcher。
- 入站 Fragment ACK / final Chat ACK 被排入 `lanChatAckExecutor` 后，worker 首先要求原 Context 仍 current，且在 worker 中重新查询 RouteBinding。若 ACK 已在有效 Listener 上接收、但 Listener 在 worker 执行前撤销，该 ACK 可能被丢弃。当前仅为静态控制流结论，未动态复现。
- 可能影响 ACK bitmap/最终送达状态落账和重传次数；未证明消息正文丢失或 Inbox 回滚。
- 当前缺少真实 TrackingService Handler + ACK Executor Barrier 的 revoke/rebind 并发测试。下一步在隔离分支构造真实 ACK 入队、旧 Lease 撤销、新 Listener 重建、worker 释放的正向与负向对照；允许 message-scoped durable ACK drain，但旧 Socket 不得继续发送。
- 详细证据见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.35；阶段0仍未通过。


### TS-NET-01 Outbox target 状态读写闭环复核（2026-12-06）

- **状态：STATIC_CALL_GRAPH_REVIEWED / ISOLATED_FIX_CI_PASSED / PRODUCTION_NOT_FIXED。**
- 生产状态机：`pending` = 尚未预留发送预算；`sent` = 已预留发送预算（不是最终 ACK）；`acked` = 最终消息 ACK。
- 写入点复核：目标快照创建写 pending；`markAttempt()` 写 sent 并递增预算；发送错误和成功端点记录不改变状态；分片 ACK 只更新 bitmap；最终 `acknowledge()` 才写 acked。
- 读取点复核：Retry/Recovery、聚合投递状态和 TrackingService Target.status 检查均以 acked 为唯一完成状态；错误集中于 `isTargetAcked()` / `isTargetFragmentAcked()` 两个门禁。
- 隔离修复候选仅改这两个门禁，保留未知状态 fail-closed，不需要 schema 迁移；历史 sent 记录在修复后重新允许按预算重试。
- 生产修复前仍需审查 ACK 队列与 Listener revoke 竞态、预算预留后进程崩溃恢复和 SQLite 并发。阶段0仍未通过。
- 详细状态矩阵见 `TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` §0.36。


### TS-NET-01：已入队 ACK 跨 Listener revoke 动态缺陷（2026-12-06）

- **状态：DYNAMICALLY_CONFIRMED / ISOLATED_TEST_PASSED / PRODUCTION_NOT_FIXED。**
- 真实 TrackingService ACK Handler 通过真实协议 HMAC、真实 ACK Executor 和 SQLite 测试：有效 Fragment ACK 与 Final Chat ACK 在旧 Listener current 时接收并入队；worker 被阻塞期间撤销旧 Lease；同 Path Generation Listener 和 Peer RouteBinding 重建后，释放 worker，两个 ACK 仍未落账。
- 已动态确认旧 ingress Context 的 worker-time current 检查会丢弃已经接收的消息级 ACK。尚未证明真实 Outbox 重传次数或用户可见影响。
- 修复方向：入队时捕获受限的不可变 ingress receipt；只允许已验证的消息级 durable ACK mutation drain；后续 UDP 发送和 Peer route 更新仍要求当前 Lease。必须增加错误 HMAC、错误 Peer/endpoint、discovery window 关闭等负向对照。
- 隔离测试 SHA `92174aa1c0c125ff44bcd9003aafcfea63fbe953`；CI Run [47595546360](https://github.com/shua00/rebackmyphone3test/actions/runs/47595546360) overall `completed/success`。Artifact SHA256 `ad45307e8b2ac08201c1fd380c968ba1a9b009fd432647b9b8eca2d7691cd9f3`。
- 生产运行时代码未修改；详细证据见专项计划 §0.37。阶段0仍 `IN_PROGRESS / NOT PASSED`。


#### TS-NET-01 ACK ingress 动态证据补充（2026-12-06）

- **动态确认缺陷并完成两类控制对照。**
- 复现组：有效 Fragment ACK / Final Chat ACK 在旧 Listener current 时入队；旧 Listener revoke、同 Path Generation 重建新 Listener 和 RouteBinding；释放 worker 后两种 ACK 均未落账。
- 正向控制：相同 Handler 在新 Listener Context 始终 current 时，正确 HMAC 的 Fragment ACK 和 Final Chat ACK 均成功落账。
- 认证负向控制：错误 HMAC 不进入 ACK Executor 队列，不改变 final target 状态。
- 最新测试 SHA `3a503967abbad9f54de9e74aaaa9a027b8e6f579`；Run [47596058937](https://github.com/shua00/rebackmyphone3test/actions/runs/47596058937) 8/8 Jobs completed/success。Artifact SHA256 `d83cb2dcdbffb2025ffd77e7b2b6c5a82f6e9f3a013431b1bc44e5d14b9f85f7`。
- 正确 HMAC + 错误 endpoint 的负向对照已通过；尚缺正确 HMAC + 错误 Peer ID 组合及 discovery window 关闭边界。没有验证真实重传次数或双机 LAN 端到端影响。生产运行时代码未修改。


#### TS-NET-01 ACK ingress 动态矩阵收敛（2026-12-06）

- **状态：DYNAMICALLY_CONFIRMED / AUTHORIZATION CONTROLS PASSED / ISOLATED CI PASSED / PRODUCTION NOT FIXED。**
- 已动态覆盖：
  - 正确 HMAC、正确 Peer ID、正确 endpoint、旧 Listener 当前时成功入队；worker 执行前旧 Lease revoke + 同 Path Generation 新 Listener/RouteBinding 建立后，Fragment ACK 和 Final Chat ACK 均未落账。
  - 新 Listener Context 始终 current 时，正确 ACK 正常落账。
  - 错误 HMAC 不进入 ACK worker、不写账。
  - 正确 HMAC + 正确 Peer ID，但 source endpoint 与当前 Registry/SQLite 固定 endpoint 不一致，不写 Fragment bitmap / Final ACK。
- 最终测试 SHA `08722327b1cb9d290b055d77e741d85b24242cb6`；CI Run [47596445684](https://github.com/shua00/rebackmyphone3test/actions/runs/47596445684) 8/8 Jobs completed/success。Artifact SHA256 `f4b9f9e1a362629078ef24d307ae8734fe89a09ba83aa5bda78cf97a060061ef`。
- 当前已足以进入隔离分支最小修复设计/实现，但仍需覆盖错误 Peer ID 和 discovery window 关闭边界；修复后必须重新跑上述矩阵。尚未证明实际重传次数或用户可见影响。生产运行时代码未修改。


#### TS-NET-01 ACK ingress 风险状态更新（2026-12-06）

- ACK 入队后 Listener revoke 导致已验证 ACK 被丢弃：从 STATIC_RACE_CANDIDATE / DYNAMIC_NOT_VERIFIED 升级为 DYNAMICALLY_CONFIRMED；隔离分支已通过最小 Receipt 修复及完整回归。
- 修复策略：接收时用 Path Gate read-side 原子捕获 message-scoped ingress receipt；worker 可用该证据完成 ACK durable mutation。旧 Listener 的发送能力、Peer route/cache 写入能力不随 Receipt 延续。
- 最终隔离 SHA 1e49bf0f3420abee468d1f7aa3e40f8d6dfd2c40；Run [47612142323](https://github.com/shua00/rebackmyphone3test/actions/runs/47612142323) 8/8 Jobs success。
- 负向矩阵包含错误 HMAC、错误 endpoint、错误 Peer ID + discovery window closed；正向矩阵包含 current-context 和 revoke/rebind 后 ACK durable commit。
- **生产状态：NOT FIXED / NOT MERGED。** 当前风险台账只记录隔离修复结果；生产移植需单独授权。真实双机 LAN、重传量化、stale Fragment Receipt 后零 UDP send 独立计数器仍待验证。

- **修复范围收窄说明**：当前 Receipt 只覆盖 ingress 时已匹配精确 current RouteBinding 的 ACK。仅依赖 legacy expected/attempted endpoint 或 discovery-window/broadcast admission grace、且 ingress 时没有 RouteBinding 的 ACK，仍无 Receipt，revoke-before-worker 仍可能丢失；不得将本轮描述为所有 ACK revoke race 均已修复。详见专项计划 §0.38.1。


#### TS-NET-01 集中修复准备度与阶段0续审记录（2026-12-06）

- 集中修复采用 A生命周期与资源所有权、B Ingress/身份可信度、C消息持久化/投递状态、D Listener/Readiness、E跨端集成/资源治理五批次。
- 依赖关系：A先建立契约；B/C/D协调实施；E做跨端和资源收敛。允许一个批次覆盖多个问题，但不得丢失各问题独立证据和回归断言。
- 已有隔离 CI 通过：Outbox sent/ACK状态门禁；精确 RouteBinding ACK Receipt。其他已动态确认项包括 Peer Challenge TOCTOU、Python endpoint 回退、Listener/Dispatcher跨世代、Server2 health假就绪、退避期间旧Socket发送。
- ACK Receipt 只覆盖 ingress时精确 RouteBinding，legacy/discovery fallback 仍有边界；真实双机网络、OEM/API、多接口、停服/systemd、资源预算未完成。
- 复用既有审计记录，不重跑完整审计；后续只做增量证据与回归。生产代码保持只读。
- 下一审计工作包：Python 三服务停服与资源收敛（SIGTERM/SIGINT、Listener stop/restart、Dispatcher close-vs-submit、queued work drain/reject、线程/Socket/DB close）。


#### Python 服务停服风险台账（2026-12-06）

- chat.py / rescue2.py / server2.py：无统一 stop event/API、无显式 SIGTERM 有序停服；模块级 UDP Listener 和 recovery worker 为 daemon 长循环。
- 三服务生产代码均未调用 BoundedPacketDispatcher.close()。
- BoundedPacketDispatcher close-vs-submit：隔离动态测试确认可发生 submit=True 但无 worker 消费，队列残留；状态 DYNAMICALLY_CONFIRMED。
- BoundedPacketDispatcher close timeout：隔离动态测试确认 close 可返回时仍有 active handler 和 queued item；close timeout 不代表 drain 完成。
- server2 另有 health accept、offline_detector 300秒循环、cmd_cleaner 3600秒循环；主 TCP accept break 后无显式 server close / executor shutdown。
- 生产 Blob 与隔离 SHA/Run 见专项计划 §0.40、治理事件 GOV-2026-12-06-007。
- 实际 systemd unit、SIGTERM/SIGINT真实子进程退出、DB关闭和消息 drain 尚未验证；不得宣称完整停服审计完成。


#### systemd 部署证据补充（2026-12-06）

- 历史部署记录：Armbian /etc/systemd/system/devicefinder.service；root 执行 /usr/bin/python3 -u /root/server2.py；当时 HTTP 8080、health 8081、UDP 8888。
- 曾见一次 systemd stop/deactivate/stop/start 序列，并恢复 2 条 HTTP pending commands；不构成应用层 drain 证据。
- 实际 unit 文件和 SIGTERM/TimeoutStopSec/强制 kill 细节未取得，保留为 UNVERIFIED。


- server2 TCP server 补充：BoundedSemaphore(50)+ThreadPoolExecutor(15)限制已接纳连接数；handle_client 初始读取超时3秒、后续头/体读取超时10秒且 finally 关闭 client socket。但主 listener/health socket 无显式 close，accept loop break 后无 executor.shutdown；启动后台线程后主 TCP bind 失败也无回收。整体停服 drain 未动态验证。


#### Python 三服务入口/退出路径补充（2026-12-06）

- chat.py：独立模式先启动 daemon UDP Listener，再启动 HTTPServer.serve_forever；KeyboardInterrupt 仅打印退出，没有 HTTPServer.shutdown/server_close、Listener stop 或 Dispatcher close。
- rescue2.py：先启动 daemon LogReceiver，再启动 daemon UDP Listener，随后进入菜单；KeyboardInterrupt 调用 sys.exit(0)，没有暴露/关闭 LogReceiver server handle，也没有 Listener/Dispatcher stop。
- server2.py：先启动 health/UDP/offline-detector/cmd-cleaner 四个 daemon threads，再 bind 主 TCP；bind 失败直接 return。KeyboardInterrupt 只 break accept loop，没有 server.close、executor.shutdown、Dispatcher close 或 worker join。
- 这些是源码路径静态结论；真实子进程信号、在途请求 drain、SQLite 关闭和资源退出仍未动态验证。详见专项计划 §0.40.1。


#### Python command feedback / Outbox reconciliation 风险补充（2026-12-06）

- 生产基线 `server2.py` Blob `72b4709d5a78583af022e0e034a161dc44978d91`；生产 HEAD `571822ce0fe89fa82f0fb1e793e4838c89815db6`。
- 静态确认：`process_command_feedback()` 已计算从 SQLite 回读为 accepted/succeeded 的 `persisted_chat_acks`，但旧 ACK 循环使用未筛选的 candidate 列表。既有 chat_msg failed 终态拒绝迟到 succeeded 覆盖时，旧路径仍可能 ACK Outbox 并删除 HTTP fallback。风险类别：反馈状态与投递状态不一致。
- 隔离修复 `e60e6029ea66f2da6e82e1537298224984eb7763` 改为仅消费持久化回读候选；回归 Run [47668543276](https://github.com/shua00/rebackmyphone3test/actions/runs/47668543276) 成功，Python 637 passed / 1 skipped。
- 隔离跨进程测试覆盖 chat.py/rescue2.py/server2.py 接收 claim 与历史恢复、server2 HTTP 命令队列恢复、Outbox attempt/ACK ledger 恢复。
- **生产运行时代码未修改；该修复尚未进入生产分支。** 真实 Android↔Python 网络 E2E、设备副作用 exactly-once、断电级持久化和端到端恢复仍未验证。


#### Android HTTP command interruption / restart 补充（2026-12-06）

- 隔离 Robolectric Run [47669833785](https://github.com/shua00/rebackmyphone3test/actions/runs/47669833785) 成功，覆盖非 chat `executing → uncertain` 后禁止重放，以及 chat_msg 稳定 ID fallback 在服务重建后重新进入 Inbox dispatch、accepted 后再重建不重复进入 dispatch。
- 非 chat 选择 `uncertain` 避免可能重复副作用，但自动结果确认/补偿仍未建立。
- **开放风险：** `recordCommandFeedback()` 的 SharedPreferences `commit()` 失败只记日志，未阻止 dispatch。若 executing 状态写入失败且进程在副作用中途退出，accepted 与 executedIds 尚未持久化，重启后可能重复执行。当前静态确认，尚无 commit-failure 故障注入动态证据。
- Chat 测试使用 Inbox dispatch override seam；真实 SQLite Inbox durability 由独立 Store 测试覆盖，不将 override 测试夸大为真实持久化。
- 第1批仍未关闭；生产运行时代码未修改。


#### Android executing marker commit failure（2026-12-06）

- 隔离故障注入 Run [47670663032](https://github.com/shua00/rebackmyphone3test/actions/runs/47670663032) 动态确认：SharedPreferences command_feedback commit 被强制失败，进程在副作用完成但 executedIds 保存前中断，新 Service 对同一非 chat 命令再次 dispatch，副作用计数 1→2。
- 隔离修复 `0c57bf5a79e4e5f498718f559b763dfb3093fb3f`：非 chat 命令在 executing marker commit 失败时 fail-closed，不启动副作用；稳定 message_id chat_msg 作为可幂等重放例外。
- 回归测试提交 `776451d842ed13c1f4b1181ed31e3e314a1a70d4`；Run [47671484636](https://github.com/shua00/rebackmyphone3test/actions/runs/47671484636) 第2次尝试最终 `success`，8/8 Jobs 成功：Python 637 passed / 1 skipped，Linux/Windows 三节点模拟器与 Rescue2 参考模型、Windows Socket Binding、Android `testDebugUnitTest`、Debug APK 和 Slim Release 构建均通过。首次 Windows Rescue2 Job 失败后定向重跑成功；首次失败日志不可取，原因未定。
- Artifact `app-diagnostic-and-slim-apks` 为 821,238 bytes ZIP，SHA-256 `d6678291295185d9d7ca5dffb4ac49c1c599ba7f21c7cbcdcd3036d3860dea83`（ZIP 摘要，不是单个 APK 摘要）。
- **生产 TrackingService 未修改；隔离 fail-closed 修复未回灌。** 本次只证明隔离 CI；不证明生产构建、真机行为或 exactly-once。阶段0第1批继续开放。


#### Python HTTP feedback / Outbox 跨进程恢复补充（2026-12-07）

- 隔离测试 `tests/test_ts_net_01_outbox_process_restart_recovery.py` 新增两个真实子进程边界：accepted feedback 先于 Outbox row 持久化后退出，重启后创建 Outbox 并重放 feedback，最终 ACK 与 fallback queue 清理成功；terminal failed feedback 在重启后仍阻止迟到 succeeded 将 Outbox 误标 ACK。
- 最终 SHA `553d244bbd5c6577ae4e0f3e2bad5e39d9ee5c54`，Run [47710217105](https://github.com/shua00/rebackmyphone3test/actions/runs/47710217105) success；Python 639 tests / 1 skipped，两项新增测试均通过。Android Build 因路径过滤跳过。
- 两个中间测试提交的夹具问题已修正：新增方法最初未被 unittest discovery 收集；随后测试 payload 类型断言错误。最终提交将方法纳入测试类，并通过生产 decode helper 解析持久化 payload。Run 47710130785 的失败属于测试夹具断言失败，不是生产实现缺陷。
- 该证据限于临时 SQLite 数据库的真实进程退出/重启，不证明设备断电级 durability、网络送达或 exactly-once。生产运行时代码未修改；阶段0第1批继续开放。


#### Android API 21/22 LAN 路径兼容门禁（2026-12-07）

- 隔离测试 SHA `f3e5d5e8ac08563203ad056e22332253db52b9c5`，Run [47710592177](https://github.com/shua00/rebackmyphone3test/actions/runs/47710592177) success；Android 日志确认 API 21、API 22 两条 `TrackingServicePreMNetworkCompatibilityTest` 用例均实际执行，`testDebugUnitTest` 与 `assembleDebug` 成功，APK artifact 上传成功。
- 验证范围：API 21/22 不绑定 Network-bound DatagramSocket，不调用 API 23+ 的 Network Path/Transfer PathSet 枚举，使用默认路由兼容路径。
- 仅 Robolectric 旧 API 分支验证；真实 API 21/22 设备、OEM 网络栈、无互联网 Wi-Fi、VPN/蜂窝并存、AP 广播投递和实际网络切换尚未验证。
- 生产 `TrackingService.java` 与其他运行时代码未修改；隔离测试不等同生产构建或真机验收。阶段0第2批继续开放。


#### API 23+ NetworkCallback 与 Wi-Fi 路径观察覆盖差距（2026-12-07，静态）

- `TrackingService.registerNetworkCallback()` 使用默认网络观察器（API 24+ 为 default callback；API 21–23 为 INTERNET capability request）和独立的 Wi-Fi transport observer（不要求 INTERNET），分别观察默认路径与所有 Wi-Fi 网络；事件经 maintenance executor 和 debounce 处理。
- `LanNetworkPath.isWifiLanNetwork()` 排除 VPN transport，即使其底层承载为 Wi-Fi，也不把 VPN Network 当作直接 Wi-Fi LAN path。
- 现有 `LanNetworkPathTest`、`LanTransferPathSelectorTest`、`TrackingServiceLifecycleTest` 固定 Robolectric SDK 34；新增隔离测试只覆盖 API 21/22 门禁。尚无 API 23/24/25 逐版本执行证据，也未找到独立 NetworkCallback 事件顺序/注册失败回滚测试。
- 无互联网 Wi-Fi 的 NetworkRequest 配置不要求 INTERNET，但尚未动态证明真实设备在蜂窝默认网络并存时必然收到 Wi-Fi 回调或具备可用 LAN 数据路径。
- 风险定级为验证缺口，不是已复现生产缺陷。需要 API 23/24/25 测试、可控回调事件序列，以及 ZTE Android 11、Note8 Android 15、Redmi 4X API25 真机验证；当前均未完成。


#### Android API 23/24/25 LAN 路径门槛测试补充（2026-12-07）

- 隔离提交 `491201b8ce8d0e7365548a1a6cc99ef7bf06bb49` 新增 `TrackingServiceApi23PlusNetworkCompatibilityTest.java`，分别覆盖 Robolectric SDK 23、24、25 的 Network-bound path/transfer path API 门槛与无网络 fail-closed。
- 首次 Run [47714111337](https://github.com/shua00/rebackmyphone3test/actions/runs/47714111337) 因既有 Outbox 测试立即读取异步 `last_sent_endpoint` 而失败；隔离测试修订提交 `ba2f36e99a7648d5e8a11649f4843586cd14ad80` 加入限时轮询，不改生产运行时代码。
- Run [47715936027](https://github.com/shua00/rebackmyphone3test/actions/runs/47715936027) 精确 SHA 匹配且 success；Android `testDebugUnitTest`、`assembleDebug` 成功，APK artifact 上传成功，7 个前置 job 全部通过。API23/24/25 测试类已编译进入成功测试任务；日志未逐项打印用例名称，因此证据不升级为逐项日志确认。
- Artifact `app-diagnostic-and-slim-apks` 为 821,291 bytes ZIP。该测试只验证 Robolectric API 分支门槛，不代表真实设备网络回调、无互联网 Wi-Fi、VPN/蜂窝并存或 OEM 行为。
- CI 另见 API21/22测试启动线程 `NoSuchFieldError: SECURITY_PATCH` 和 SQLite `CloseGuard` 未关闭警告；均未使本次任务失败，后续资源/兼容性批次再定点调查。
- 生产运行时代码未修改；阶段0第2批继续开放。


#### API 23/24/25 NetworkCallback 注册、事件入口与注销测试（2026-12-07）

- 隔离测试提交 `b73b76471ab33b001cb4e3e20805989bd21c73dc` 的 `TrackingServiceNetworkCallbackLifecycleTest` 在 Robolectric SDK 23/24/25 覆盖默认网络与 Wi-Fi 两个 callback 的注册持有、四类 callback 应用入口直接调用、Service destroy 后从 ConnectivityManager 注册集合注销。
- 最终 Run [47725934192](https://github.com/shua00/rebackmyphone3test/actions/runs/47725934192) 精确 SHA 匹配且整体 success；Android unit test（511 tests completed，无失败）、Debug APK、Slim Release APK 构建及 artifact 上传成功；7 个前置 job 全部成功。Artifact ZIP 为 821,360 bytes。
- 三次中间失败均定位为测试夹具/断言问题：Network 构造不合法、测试抢在启动工作线程注册前断言、错误假设 onDestroy 会清空 callback 字段。最终测试直接调用注册方法以隔离启动线程调度；destroy 后断言 callback 已注销而字段仍保留原引用。生产运行时代码未修改。
- 证据级别：Robolectric 应用层注册/注销和直接回调入口的任务级通过；CI 日志未逐项打印三条新用例名称。直接调用不模拟系统 NetworkRequest 匹配或真实 framework 事件投递。
- 仍未覆盖真实设备无互联网 Wi-Fi 与蜂窝默认网络并存、VPN/蜂窝切换、STA/AP 热点事件、部分注册失败回滚、回调乱序/并发及 OEM 行为。属于待验证边界，不将其记为已解决。



#### Android API 23/24 NetworkCallback 成对注册失败回滚测试（2026-12-07）

- 隔离测试文件 `TrackingServiceNetworkCallbackRegistrationRollbackTest.java` 使用自定义 Robolectric Shadow 在 ConnectivityManager 注册入口注入 `SecurityException`；SDK 23 覆盖 INTERNET 默认请求失败及 Wi-Fi 第二观察器失败，SDK 24 覆盖 default callback 失败及 Wi-Fi 第二观察器失败。
- 四条场景均断言两个 callback 字段清空、注册集合无残留；Wi-Fi 第二观察器失败时验证已注册的默认观察器被注销。验证的是应用层成对注册回滚控制流，不是 Android framework/OEM 的真实注册失败。
- 早期 CI [47730198556](https://github.com/shua00/rebackmyphone3test/actions/runs/47730198556) 因测试使用 Robolectric 4.12.2 不支持的注解属性而编译失败；[47730547556](https://github.com/shua00/rebackmyphone3test/actions/runs/47730547556) 与 [47730955391](https://github.com/shua00/rebackmyphone3test/actions/runs/47730955391) 因 Shadow 调用旧 API 不支持的 NetworkRequest 查询方法而在测试任务失败，均为测试夹具问题。
- 最终隔离 SHA `5906d6354f18f679f7c40e177c34f0ceef239789` 的 Run [47731347729](https://github.com/shua00/rebackmyphone3test/actions/runs/47731347729) 精确 SHA 匹配且整体 success；7 个前置 job 全部成功，Android unit test、Debug APK、Slim Release APK 与 artifact 上传成功。CI 未逐项打印四个新用例名称，按测试任务级证据记录。
- 生产运行时代码未修改。API25 单独失败注入、注销失败、真实系统注册失败、OEM 行为、无互联网 Wi-Fi/蜂窝并存、VPN/热点切换仍未验证；阶段0第2批继续开放。


#### API25 NetworkCallback 注销失败导致回滚残留（2026-12-07）

- **静态代码证据：** `TrackingService.registerNetworkCallback()` catch 分支忽略 `unregisterNetworkCallback()` 异常，随后无条件清空 `networkCallback` 与 `wifiLanNetworkCallback` 字段。若注销失败，服务失去可再次注销的 callback 引用；`onDestroy()` 也无法通过已清空字段重试。
- **隔离动态证据：** 最终隔离提交 `d627b6d28d8306f91a522ea5305805112fed9f2a`，测试文件 `TrackingServiceNetworkCallbackRegistrationRollbackTest.java`。Robolectric SDK 25 注入“默认 observer 注册成功 → Wi-Fi observer 注册失败 → 回滚 unregister 失败”，观察到两个服务字段均为空，但 Shadow system-side 注册集合残留一个 callback。该结果证明应用控制流会遗失句柄；不等于真实 Android framework/OEM 在现场必然产生同样残留。
- **API覆盖：** 默认 observer 注册失败及第二 observer 注册失败现覆盖 SDK 23/24/25。SDK25注销失败组合故障单独覆盖。
- **CI：** Run [47734868610](https://github.com/shua00/rebackmyphone3test/actions/runs/47734868610)，head SHA 精确匹配 `d627b6d28d8306f91a522ea5305805112fed9f2a`，整体 success；7 个前置 job + Android build 全部成功，unit-test、Debug APK、Slim Release APK及artifact上传成功（ZIP 821,310 bytes）。CI日志为任务级通过，未逐项打印新用例名称。
- **风险状态：** 生产运行时代码未修改；该问题仍是开放风险，不能因隔离测试通过而标为已修复。后续应在隔离分支设计保留待清理句柄/状态及可重试注销的最小修复，并增加反向回归；真实系统/OEM注销失败及真机资源影响尚未验证。


#### API 23/24/25 NetworkCallback 注销失败句柄保留与重试（2026-12-07）

- **隔离实现：** SHA `aa4f42f41a4b188db060b4a548a293acb6a75958`。新增成对注册状态；注销成功或框架明确表示 callback 已未注册时才清空句柄；其他注销异常保留引用。每次重新注册前先清理遗留 observer，清理失败则停止注册；注册失败回滚与 `onDestroy()` 共用安全清理逻辑。
- **隔离回归：** 最终隔离 SHA `e4f0328db40c53975e8f466f91f13325da18fb38`。覆盖 SDK25 注销失败保留句柄、清理失败阻止重复注册、首次 unregister 失败后下一次 register 成功清理旧句柄并仅建立一对新 observer、destroy 持续注销失败时保留两个句柄；API23/24/25 正常 destroy 路径验证成功注销后字段清空及注册状态复位。
- **CI：** Run [47737670315](https://github.com/shua00/rebackmyphone3test/actions/runs/47737670315) head SHA 精确匹配，8/8 jobs success；Python与模拟器/Rescue2任务通过，Android `testDebugUnitTest`、Debug APK、Slim Release APK构建成功，artifact上传成功（821,975 bytes ZIP）。日志只提供测试任务级成功证据，未逐项打印新增用例名称。
- **中间失败归因：** Run 47736417589/47736462804 为旧 Python 静态断言仍检查旧实现结构；Run 47737273301 的 Android unit-test 暴露正常销毁后字段应清空、以及 Wi-Fi observer 注销结果不确定时句柄也必须保留的测试预期问题。均已修正，最终 Run 47737670315 成功。
- **风险状态：** 隔离分支已修复应用层句柄遗失与重试前重复注册风险；生产运行时代码仍未修改、风险尚未在生产关闭。若 `onDestroy()` 时注销持续失败，Service 销毁后没有后续 Service-owned retry，系统侧 callback 是否残留及真机资源影响未知。真实 framework/OEM 行为和 API23/24/25 真机网络矩阵仍未验证。


#### Service 销毁后的进程级 NetworkCallback 接管（2026-12-07）

- **设计依据：** Manifest 未指定独立进程，应用组件默认同进程；minSdk=21。原匿名 callback 会强引用外层 Service，不能直接由 static 队列持有。
- **隔离修复：** SHA 0b9867e5705ca4c515554f6da06a62abefdd4564。Default/Wi-Fi callback 改为静态类，只以 WeakReference 指向 Service；进程级 owner 接管 onDestroy() 注销失败句柄，持有应用级 ConnectivityManager 与 callback，不强引用 Service。
- **重试策略：** 复用主 Looper Handler，不创建新线程；延迟 1s/5s/30s/120s/600s，有限五次重试。后续 Service 注册前同步清理，仍失败则 fail-closed；超过重试预算仍将句柄保留至后续 Service 尝试或进程退出。
- **回归：** 覆盖 destroy 失败句柄转交、下一 Service 注册前清理、callback static/WeakReference 结构、主 Handler 与重试预算；直接注册测试先停止异步 startup，隔离测试竞争。
- **CI：** Run [47746988524](https://github.com/shua00/rebackmyphone3test/actions/runs/47746988524)，最终 SHA 精确匹配，8/8 jobs success；Android testDebugUnitTest、Debug APK、Slim Release APK成功，artifact 823,789 bytes。CI日志仅按 unit-test 任务级通过记录。
- **生命周期边界：** 若五次重试均失败且进程持续存活、没有新 Service 创建，不再定时重试，owner 保留句柄直到后续 Service 尝试或进程退出。此策略不保证永久性 framework/OEM 故障可恢复。
- **风险状态：** 隔离应用层接管与有限重试通过 CI；生产运行时代码未修改、未回灌。真实 Android framework/OEM unregister 异常及真机资源影响未验证，不能关闭生产风险或阶段0第2批。


#### Wi-Fi / VPN transport admission 与默认网络诊断分类（2026-12-07）

- **静态路径证据：** currentLanTransferPathSet() 枚举全部 Android Networks，使用 LanNetworkPath.isWifiLanNetwork() 筛选 Wi-Fi LAN。predicate 不检查 NET_CAPABILITY_INTERNET，所以无互联网 Wi-Fi 不会仅因缺少 INTERNET capability 被拒绝；VPN transport 被明确排除，即使同一 capabilities 同时包含 Wi-Fi transport 也不准入。Cellular-only/VPN-only/Ethernet-only 不准入 Wi-Fi LAN PathSet。
- **静态诊断风险：** buildNetworkSnapshot() 原先先判断 WIFI 再判断 CELLULAR/ETHERNET，没有 VPN 优先分支。若 active capabilities 同时含 VPN 与 Wi-Fi transport，快照可能标记 WIFI。这只是诊断 transport label 的歧义，不可推导为 LAN Path Selector 将 VPN 纳入。
- **隔离修正：** SHA 79fd82faa8c57129867be95b3ba2290a0925b664 抽取 classifyNetworkTransport() 并令 VPN 优先；最终测试提交 SHA d0530f52a95744f5b52fda3b1fb28025be0e8b12。该修正只影响默认网络快照诊断标签，不改网络选择、Socket 绑定或 Peer 路由。
- **测试：** LanNetworkPathTransportMatrixTest.java 在 Robolectric SDK 23/24/25 覆盖 Wi-Fi（含无 INTERNET 策略输入）、cellular、VPN、VPN+Wi-Fi、Ethernet、未知组合；验证 VPN+Wi-Fi 的默认网络标签优先为 VPN。测试直接调用布尔 transport helper，不模拟 Android 系统真实 capabilities 生成或回调投递。
- **CI：** Run [47752175749](https://github.com/shua00/rebackmyphone3test/actions/runs/47752175749)，最终 SHA 精确匹配，8/8 jobs success；Android unit-test、Debug APK、Slim Release APK成功，artifact ZIP 824,027 bytes。按 unit-test 任务级证据记录，日志未逐项点名测试方法。
- **中间失败：** Runs 47750553542、47750942073 的新测试夹具分别误用 NetworkCapabilities.addTransportType() 和不存在的 NetworkCapabilities.Builder，编译失败；已改为对应用层布尔 predicate/helper 的测试，最终 CI 通过。
- **未验证：** Android 实际 VPN/underlay capabilities 组合、VPN 分流与真实 UDP 路由、无互联网 Wi-Fi 真机可达、STA/AP 热点事件投递、OEM AP 接口枚举和切换收敛均未验证。Hotspot receiver 目前只有源码级 event-only 证据。
- **风险状态：** 隔离分支诊断分类修正通过 CI；生产运行时代码未修改、未回灌。不得将 Robolectric 结果描述为真实 Android 网络矩阵通过；阶段0第2批继续开放。


#### STA/AP 热点事件投递与 PathSet 收敛（2026-12-07）

- **静态发现：** TrackingService 动态监听 WIFI_AP_STATE_CHANGED 与 TETHER_STATE_CHANGED；API33+ 使用 RECEIVER_NOT_EXPORTED，低版本使用旧注册重载。Receiver 仅触发重新枚举，不信任广播 extras。完整 PathSet 由 ConnectivityManager Wi-Fi Networks + 未表示的本地 LAN 接口候选组成；不完整快照 fail-closed 并保留最后完整 PathPlan。
- **缺陷：** hotspot-path-refresh 原先没有进入 executeMaintenance 的 coalesced allowlist，重复热点广播会重复排队系统快照刷新。
- **隔离修正：** SHA 2737118fdcaf1e7b0b8687bf6ad4cec0fd7c9185，将 hotspot-path-refresh 纳入既有合并通道；突发事件合并为一个排队任务及最多一次 rerun，无新线程/轮询。
- **新增测试：** TrackingServiceHotspotEventMatrixTest SDK23/25/33，直接调用 Receiver.onReceive，验证两种 action 混合突发合并、API33 注册路径和 Service destroy 后不再入队。LanTransferPathSetTest 新增 STA/AP 共存、AP 消失/重现、STA 切换时保留 AP 的逻辑矩阵。
- **CI：** 最终 SHA 2b0c78996de6cf1bf492bcf1b2b7fafefe4e8083，Run [47755582691](https://github.com/shua00/rebackmyphone3test/actions/runs/47755582691) 精确匹配，8/8 jobs success；Android unit-test、Debug APK、Slim Release APK及 Python/模拟器/Socket Binding 任务通过；artifact ZIP 824,117 bytes。
- **限制：** Receiver 测试直接调用 onReceive，不证明 Android/OEM 真正广播投递；PathSet 测试使用构造路径，不执行真实系统接口枚举；未验证真实热点接口识别、UDP/Socket 可达、Listener generation 收敛及延迟。
- **风险状态：** 隔离修复与 Robolectric/CI 通过；生产运行时代码未修改、未回灌。ZTE Android11、Note8 Android15、Redmi4X API25 真机热点切换与广播兼容性仍开放。


#### 本地网卡枚举完整性与 AP 候选误判风险（2026-12-07）

- **源码对照：** 生产与隔离分支的 `LanNetworkPath.java`、`LanTransferPathSet.java` blob SHA 相同；两边均从 ConnectivityManager 收集 Wi-Fi Network，再把未被表示的本地私网 IPv4 接口候选并入 PathSet。生产运行时代码未修改。
- **风险 R1（枚举不完整被当作接口消失）：** `enumerateLocalInterfaceCandidates()` 对单个 NetworkInterface 调用 `isUp()` 时，若抛出 SocketException 会直接 continue；没有向上报告 snapshot incomplete。热点/接口切换期间若检查异常，可能发布缺少该接口的 PathSet 并提前撤销旧路径。静态代码证据，未有真机复现。
- **风险 R2（候选身份不够精确）：** 本地候选基于 active + 非 loopback + site-local IPv4；ConnectivityManager 排除项目前仅显式覆盖 CELLULAR/VPN。Ethernet、bridge、虚拟/厂商接口可能成为“未表示 AP 候选”；多个候选时整个 PathSet fail-closed，存在可用性冲突。候选并非可达性证明。
- **测试差距：** 当前 Robolectric 测试构造 LanNetworkPath 输入，未覆盖真实 ConnectivityManager 快照与 NetworkInterface 枚举的正常/异常/竞态；此前的 SDK23/25/33 Receiver 测试也只直接调用 onReceive。
- **下一步：** 仅在隔离分支抽取可注入枚举快照边界，补充接口检查异常、down/空地址、枚举整体失败、Cellular/VPN 排除、Ethernet/虚拟接口和多候选冲突测试。无法确认完整性的快照必须保留上次完整 PathSet；测试通过后再评估最小修复。
- **状态：** 开放审计风险；本批无运行时代码改动、无 CI 新提交；真机矩阵仍需 ZTE Android11、Note8 Android15、Redmi4X API25 验证。


#### 本地网卡枚举不完整快照 fail-closed 修复（2026-12-07）

- **隔离修复：** 最终隔离 SHA `e1ba927f6f7995404720be7322caf5189c00aa74`；实现提交 `cfee6f27a5a54594e5e5844a271927cb4b9709bd`。为 `LanNetworkPath` 增加可注入 InterfaceSnapshotSource；逐接口 up/loopback/address 快照先完整采集，状态检查 SocketException、null snapshot 或缺失接口身份均向上失败，不再把未知状态静默当作接口不存在。明确空快照与不完整快照区分，候选列表不可变。
- **回归：** 新增 `LanNetworkInterfaceEnumerationTest.java`，覆盖正常私网地址、down、loopback、空地址、link-local、非法 prefix、source整体异常、null snapshot、明确空快照、缺失身份和不可变结果。测试的整体异常注入不是对真实 NetworkInterface.isUp() 单接口故障的直接 mock；逐接口系统采集异常由生产 source 向上传播。
- **CI：** Run [47762450842](https://github.com/shua00/rebackmyphone3test/actions/runs/47762450842)，head SHA 精确匹配，8/8 jobs success；Android unit-test、Debug APK、Slim Release APK及artifact上传成功；Python、Windows Socket Binding、Linux/Windows模拟器、Rescue2参考模型全部通过。artifact ZIP 825,726 bytes。
- **风险拆分：** R1（不完整枚举误当接口消失）已在隔离分支修复并通过应用层测试/CI；生产代码未修改、未回灌，生产风险不能标记关闭。R2（Ethernet/bridge/虚拟/OEM接口可能被误认作 AP 候选、多个候选导致 fail-closed 可用性下降）仍开放，本批未修复。
- **证据边界：** 未验证真实 Android ConnectivityManager + NetworkInterface 联合枚举、OEM 热点接口识别、真实 STA/AP切换、UDP/Listener可达性；三台真机矩阵仍待执行。阶段0继续开放。


#### R2：本地私网接口候选身份不精确（2026-12-07 进一步审计）

- **生产调用链：** `currentLanTransferPathSet()` 合并 Android Wi-Fi Network 与 `enumerateUnrepresentedLanCandidates()`。后者只排除 ConnectivityManager 中明确标记为 CELLULAR/VPN 的接口；Ethernet、bridge、虚拟及 OEM 私有接口没有通用的类型排除/身份关联。候选枚举只检查 up、非 loopback、site-local IPv4；PathSet 对唯一候选不验证其真实接口角色。
- **可推导误准入：** 唯一未表示的 `eth0` / `br0` 私网 IPv4 候选满足现有 selector 条件时会被加入 PathSet。若真实 AP 与 Ethernet/bridge 同时出现，则多个候选会令整体 PathSet 失败；因为 Wi-Fi PathSet 与本地候选在一次选择中共同构建，可能连已验证 STA 路径的本轮更新也无法发布，调用方保留旧完整快照。
- **测试差距：** 现有 `LanTransferPathSetTest` 覆盖多候选拒绝、Cellular/VPN 显式排除、STA/AP构造快照；未覆盖单一 Ethernet/bridge 误准入，也未使用真实系统网络快照。该结论来自静态控制流，不是设备复现。
- **平台 API 约束：** 项目 minSdk21/targetSdk34/compileSdk34；Manifest 未声明 MANAGE_WIFI_INTERFACES/TETHER_PRIVILEGED。官方 TetheringManager 的 tethered interface callback 与 TetheringInterface 为 API36；API33 WifiManager AP 类型常量不等于活动接口枚举，reportCreateInterfaceImpact 需要 MANAGE_WIFI_INTERFACES 且只预测接口创建影响；AOSP TETHER_STATE_CHANGED 的 interface-name extras 标记 @hide。官方资料： [TetheringManager callback](https://developer.android.com/reference/android/net/TetheringManager.TetheringEventCallback)、[TetheringInterface](https://developer.android.com/reference/android/net/TetheringInterface)、[WifiManager](https://developer.android.com/reference/android/net/wifi/WifiManager#reportCreateInterfaceImpact(int,boolean,java.util.concurrent.Executor,java.util.function.BiConsumer))、[AOSP ConnectivityManager](https://android.googlesource.com/platform/frameworks/base/+/20b699db64798141e981031de3a23c666cccfe5a/core/java/android/net/ConnectivityManager.java#312)。
- **决策：** 目前没有证据证明 API21-35 普通应用可跨 OEM 稳定获得活动 Wi-Fi AP interfaceName。不得靠 eth0/br0/wlanX 白名单、私网段或热点开关+唯一候选作通用身份依据。本批不修改运行时代码，不宣称 R2 已修复。
- **后续约束：** 引入候选来源/角色证据；未知候选只保留诊断属性，不直接准入 AP Listener/广播。将已验证 Android Wi-Fi Path 与 AP 候选歧义分层，避免无关 Ethernet/bridge 阻断 STA PathSet；旧 AP 路径仍需完整快照或最后已知良好保留门禁。真机需在 ZTE Android11/API30、Note8 Android15/API35、Redmi4X/API25 验证热点关闭/开启、STA+AP、外接 Ethernet/bridge（若支持）、切换窗口和真实 Socket 源地址。
- **状态：** R2 审计发现已细化，修复仍待证据与设计；R1 生产风险未关闭，真机矩阵未完成，阶段0继续开放。


#### R2a：排除 ConnectivityManager 已表示的非 Wi-Fi 接口（2026-12-07）

- **隔离修正：** 最终隔离 SHA `c6c53cc13010e27e335033066efacaad1701b057`。新增 transport 过滤 helper，并在 `enumerateUnrepresentedLanCandidates()` 中把已由 ConnectivityManager 表示的 CELLULAR/VPN/ETHERNET/BLUETOOTH/unknown/non-Wi-Fi Network interfaceName 加入排除集合；混合 Wi-Fi+非 Wi-Fi transport 也不会作为“纯 Wi-Fi 未表示 AP 候选”再次准入。LinkProperties/interfaceName 不完整时 fail-closed。
- **测试：** `LanNetworkPathTransportMatrixTest` 覆盖纯 Wi-Fi 保留、Ethernet、Bluetooth、Cellular、VPN、Wi-Fi+Ethernet 与 unknown transport 排除，SDK23/24/25 matrix。它验证的是 transport helper，不模拟真实设备的 ConnectivityManager Network/LinkProperties 快照。
- **CI：** 实现提交 `f03b81e85ca4d2392c45331fda5814a52ec7fe48` 的 Run 47764827332 首轮因既有 NetworkCallback rollback 测试启动线程竞争失败（API23 default registration failure 被 startup worker 先消费）。最终测试隔离提交 `c6c53cc13010e27e335033066efacaad1701b057` 修正为先 join startup、清理其 observer，再注入故障。Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856) head SHA 精确匹配且 8/8 jobs success；Android unit-test、Debug APK、Slim Release APK及artifact上传成功；artifact ZIP 826,201 bytes。
- **剩余风险：** 仅能排除 ConnectivityManager 已表示的非纯 Wi-Fi interface。未表示的 Ethernet/bridge/虚拟/OEM私有接口仍可能被当作唯一 AP candidate；多 orphan candidates 仍可能使整体 PathSet 失败。没有解决 API21-35 普通应用跨 OEM AP interfaceName 的权威识别来源。
- **生产边界：** 生产 TrackingService blob 仍为 `8be30a62c67033284ff141fd04ce508866f11101`，LanNetworkPath blob 仍为 `c7706047a2838375d8a7800a7afcca3873b386bb`；未修改生产运行时代码，未回灌隔离修复。R2 部分缓解但仍开放；真机矩阵未完成。


#### Python Fragment 跨 Listener 世代首批动态验证（2026-12-07）

- **隔离测试：** `tests/test_lan_p2p_core.py` 新增两条跨服务 subprocess 故障注入，覆盖 chat.py/rescue2.py/server2.py：
  1. 首片段在旧 Listener generation durable store 后暂停；Listener rebind；旧 Fragment ACK 尝试 retired Socket；新 Listener 收到尾片段、重组并 exactly-once claim，发送当前 ACK，Peer endpoint 保持新端口。
  2. 完整消息 claim 已持久化后暂停；Listener rebind；旧任务继续 drain 并尝试在 retired Socket 发送最终 Chat ACK。
- **CI：** 最终隔离 SHA `c6c53cc13010e27e335033066efacaad1701b057` 的 Run [47765609856](https://github.com/shua00/rebackmyphone3test/actions/runs/47765609856) 精确匹配，8/8 Jobs success；Python 日志实际执行上述两用例并通过，639 tests / 1 skipped。
- **证据含义：** durable fragment/claim 可跨 Listener rebind 继续；旧 Fragment ACK/最终 Chat ACK 仍会尝试旧 Socket，不能因 durable side effect 成功就推导旧 Socket 发送授权有效。尚未完成 Android 对照、跨端 E2E 或 production fix。
- **后续：** Android challenge revoke-vs-SQLite commit、Fragment/ACK Context/Lease/Generation 传播；再做跨端生命周期契约、Python shutdown/systemd、真实设备接口/OEM和资源预算。生产运行时代码未修改；阶段0未退出。


#### Android peer.ack 撤销-vs-SQLite upsert 竞态（2026-12-07）

- **新隔离测试：** `TrackingServicePeerChallengeHandlerTest.peerAckRevokedDuringSqliteUpsertCommitsOnlyUnadmittedRouteHint()`。使用第二个 SQLite 连接持有 writer transaction，确认生产控制线程已进入 `LanChatStore.upsertPeer()` 后撤销 Path Owner/Runtime Lease，再释放数据库锁。
- **观察结果：** durable `lan_peers` 行可以提交，但 `verified_route_admitted=0`；post-store Context gate 阻止 Registry route、compatibility cache、routeVersion 和 challenge latch promotion。该持久行不是已授权 RouteBinding。
- **已有窗口：** revoked-before-worker 测试确认不产生 Peer row；post-Registry+marker 测试确认撤销后 Registry route 不再可用，但兼容提示缓存仍可能更新。
- **CI：** 最终隔离 SHA `8f5293e8bc3c6333e50c8943e692de231a63cebb` 的 Run [47766858427](https://github.com/shua00/rebackmyphone3test/actions/runs/47766858427) 精确匹配，8/8 Jobs success；Android unit-test、Debug/Slim Release APK、artifact上传成功；Python 639 tests / 1 skipped。
- **未完成：** 未测试 revoke 与 `markPeerRouteRegistryAdmitted()` 第二个 SQLite transaction 同时发生；兼容缓存被 revoke 后仍更新的行为需核对 recipient WINDOW deadline。生产运行时代码未修改；阶段0仍未退出。


#### Android Fragment 接收端 Inbox commit-vs-revoke 边界（2026-12-07）

- **新增测试：** `LanChatFragmentReceiveCoordinatorTest` 增加 Inbox commit 返回后立即 revoke 的用例，以及已 delivered completion probe 在 Fragment ACK 后、final Chat ACK 前 revoke 的用例。
- **验证结果：** Inbox commit 可以保持 durable，但撤销后不发送 final Chat ACK；replacement Context completion probe 通过 `ALREADY_DELIVERED` 完成最终 ACK，Inbox 不重复提交、partial fragment session 不重建。已 delivered 分支若 Fragment ACK 后失去 Context，也必须抑制 final ACK。
- **组合覆盖：** 与已有 stale-after-fragment-store 测试一起，覆盖 fragment store 后撤销、Inbox commit 中撤销、completion probe 两段 ACK 之间撤销三个 coordinator 阶段。
- **CI：** 最终隔离 SHA `f4962358877dfc4f8b43fb4600df35fd6cd3260c` 的 Run [47767702869](https://github.com/shua00/rebackmyphone3test/actions/runs/47767702869) 精确匹配，8/8 Jobs success；Android unit-test、Debug/Slim Release APK及artifact上传成功；Python 639 tests / 1 skipped。
- **未完成：** coordinator 级 Guard/AckSender 替身测试不替代 TrackingService 实际 DatagramSocket/Listener 集成；旧 ACK Receipt worker 的 retired Socket send attempt 仍需实测计数器；marker commit-vs-revoke 与 compatibility cache 对 WINDOW recipient snapshot 的影响仍开放。生产运行时代码未修改。


#### TrackingService ACK Receipt 后续 retired Socket 发送计数器（2026-12-07）

- **测试增强：** `authenticatedAcksQueuedBeforeSamePathRebindPersistWithoutOldSocketAuthority()` 使用 `CountingDatagramSocket` 计数旧 Listener 的 send 调用；在 ACK Executor 和 Fragment continuation Executor 两个 barrier 都 drain 后，断言旧 Socket sendCalls 为 0。
- **行为：** 精确 Receipt 允许已验证的 Fragment ACK 位图和 final Chat ACK 在同 Path Generation Listener rebind 后完成 durable mutation；但旧 Context 触发的 Fragment window continuation 不得向 retired Socket 发送。
- **CI：** 最终隔离 SHA `0eceff2eced48d152b2763466215b9603941806f` 的 Run [47768514544](https://github.com/shua00/rebackmyphone3test/actions/runs/47768514544) 精确匹配，8/8 Jobs success；Android unit-test、Debug/Slim Release APK和artifact上传成功；Python 639 tests / 1 skipped。
- **边界：** 这是 TrackingService Robolectric 集成与 Socket 子类计数器验证，不是真机/OEM网络栈验证。marker transaction revoke race、兼容缓存对固定 WINDOW recipient snapshot 的影响仍开放；生产运行时代码未修改。


#### Late Registry-admission marker 与固定 WINDOW recipient snapshot（2026-12-07）

- **Late marker 测试：** `lateRegistryAdmissionMarkerAfterRevokeCannotAuthorizeRetiredListener()` 在 Peer row 与 Registry route 已提交后撤销 Owner/Lease，再模拟 `markPeerRouteRegistryAdmitted()` 延迟提交。即使 DB marker=1，旧 Socket send gate 和当前 Registry route lookup 仍拒绝。该测试验证提交结果的授权门禁，不是 SQLite 事务内部的并发锁注入。
- **Same-path 语义：** 同 Path Generation 的 replacement Listener 可按既有设计复用此前已验证 route marker；Path Generation 变化拒绝旧 marker。不能把“旧 Socket 不可用”扩大解释为“同一逻辑 Path Generation 的新 Socket 也必须丢弃已验证 Peer”。
- **Recipient WINDOW：** `verifiedChatPeers` 可参与 `initializeLanChatRecipientSnapshot()` 的 message-level recipient candidate；`isDiscoveryPending()` 和事务内 `setTargets()` 双重校验固定 `delivery_deadline_ms`，过期/冻结后不会新增 target。兼容 cache 更新不延长窗口、不重写已冻结 target；endpoint 本身不构成 ACK 或 payload send 授权。
- **CI：** 最终隔离 SHA `5c3b13d6f74644dcfc789ded82f6ddfc5653c328` 的 Run [47769354472](https://github.com/shua00/rebackmyphone3test/actions/runs/47769354472) 精确匹配，8/8 Jobs success；Android unit-test、Debug/Slim Release APK及artifact上传成功；Python 639 tests / 1 skipped。
- **边界：** 静态审计 + 隔离状态测试，不是 marker SQLite transaction 内部并发注入；生产运行时代码未修改。阶段0继续开放。


#### Python Dispatcher close/submit/drain 与服务退出风险（2026-12-07）

- **Dispatcher race：** `submit()` 的 closed check/start-workers/queue-put 非原子；可复现 close 使 Worker 全部退出后 submit 仍返回 True、队列留下 stranded item。 `close(timeout)` 只限时 join，不保证 Worker 已停止或队列 drain 完成；handler 可能在 close 返回后继续运行。
- **服务调用：** chat.py/rescue2.py/server2.py 均创建模块级 Dispatcher，但 Listener finally 没有关闭 Dispatcher，服务代码没有任何 `_V2_PACKET_DISPATCHER.close()` 调用。
- **退出路径：** chat.py KeyboardInterrupt 只打印；rescue2.py KeyboardInterrupt 后 sys.exit；server2.py KeyboardInterrupt 只 break HTTP accept loop。三个服务均无 SIGTERM handler/atexit 统一关闭；daemon Listener/worker 线程没有 stop event/join；server2 的 ThreadPoolExecutor/HTTP TCP socket 没有显式 shutdown/close。
- **测试：** `tests/test_lan_p2p_core.py` 新增 submit-close stranded queue 与 close timeout worker alive 两个确定性复现。最终 SHA `4ca0ceff37334ffb4fca49ca3cde6db88b2400de` 的 Run [47770271060](https://github.com/shua00/rebackmyphone3test/actions/runs/47770271060) 7/7 执行 Jobs success；Python 641 tests / 1 skipped，两项新增测试通过；Android build 按路径过滤 skipped。
- **systemd 现场边界校正：** 旧记录曾声称 devicefinder.service 为 SIGTERM、10s stop timeout、SendSIGKILL、Restart=always/3s，且对应旧版 v2.5.13-r1；但 unit 文件内容与原始 systemctl show 输出未保留，治理事件也将这些属性记为未知。该数值组降级为 HISTORICAL_CLAIM / NOT VERIFIED，不作为当前已确认部署属性。已确认的仅为 unit 路径、root 下运行的 /usr/bin/python3 -u /root/server2.py 与一次 stop/start 观察。
- **下一步：** 只在隔离分支设计/验证有序 shutdown 状态机和 SIGTERM/KeyboardInterrupt/systemd stop budget；生产运行时代码保持只读，阶段0不退出。


#### Python process shutdown 状态机提案（design-only，待批准）

- Dispatcher 为进程级 owner，Listener socket/receive loop 为 generation 级 owner；Listener rebind 不关闭全局 Dispatcher，process shutdown 才关闭 admission。
- 状态建议：RUNNING → QUIESCING（停止新 ingress）→ ADMISSION_CLOSED（原子拒绝 submit）→ DRAINING（有界等待 accepted/in-flight）→ SEND_REVOKED（deadline 后禁止旧 Socket send）→ RESOURCES_CLOSED（UDP/HTTP/executor/background workers/DB）→ STOPPED（结构化报告）。
- submit closed check、worker start、queue put 必须线性化；drain 必须返回 accepted/completed/cancelled/in-flight/queue depth/workers alive/timed out，不能以 void join 假装已排空。
- SIGTERM 与 KeyboardInterrupt 进入同一 coordinator；signal handler 只唤醒主循环。现有 systemd stop timeout 10s，内部 deadline 候选 7.5s，须隔离压测后批准。
- 下一阶段只先做隔离测试和设计评审，不改生产 runtime/协议/依赖；阶段0未退出。


## 2026-12-08 GOV-2026-12-08-001：WINDOW recipient deadline 与 Store transaction gate 动态验证

- **隔离仓库/分支：** `shua00/rebackmyphone3test` / `test/ts-net-01-p0-ingress-lease-20261205`。
- **测试：** `LanChatStorePersistenceTest.lateCompatibilityCandidateCannotExpandExpiredDiscoveryWindow`。在真实 LanChatStore/SQLite 中构造仍开放的 discovery_pending 消息及既有目标，验证截止时间前可增加候选；deadline 过期后再次调用 setTargets() 不新增 target、不延长绝对 deadline，且以幂等 no-op 返回。
- **CI：** 隔离提交 `72f4c66e7e14496a5b66cedfb9fec1dcf25bd4a1`；Run [47916893507](https://github.com/shua00/rebackmyphone3test/actions/runs/47916893507) 精确匹配，8/8 Jobs success。Android testDebugUnitTest、Debug/Release APK、Python 650 tests / 1 skipped、Windows Socket Binding、Linux/Windows 三节点模拟器及 Rescue2 参考模型通过。
- **证据边界：** 这是 Store transaction gate 的动态验证，不是 compatibility cache → authenticated UDP handler → Store 的单一端到端并发注入。既有真实 handler 测试继续证明 Listener revoke 后 compatibility cache 更新不能恢复旧 Registry send authority；本测试补足过期窗口的最终持久化准入门控。
- **生产边界：** 本事件仅同步审计证据与文档；生产 TrackingService/LanChatStore 运行时代码、协议、SQLite schema、依赖及配置未修改。
- **状态：** 该 Store deadline 子项 `ISOLATED_VERIFIED`；TS-NET-01 整体仍 OPEN，Stage 0 仍 `IN_PROGRESS / DRAFT / NOT EXIT`。不得进入 Framework Design Freeze；顺序保持 `Stage 0 Exit → Framework Design Freeze → Implementation`。


## 2026-12-08：Fragment continuation final-send gate revoke 竞态动态验证

- 隔离测试 TrackingServiceLifecycleTest.fragmentContinuationBlockedAtFinalDispatchGateCannotSendAfterLeaseRevocation 使用真实 TrackingService Listener/Socket/Lease/Owner/DispatchContext 与 LanChatStore；生产 ACK processor 持久化 Fragment bitmap 并触发 continuation。
- 测试在 Path Write gate 内等到 continuation 线程调用栈明确到达生产 LanChatPathDatagramSender.send() / LanDispatchGate.dispatch()，再撤销 Owner、移除 Lease、释放 gate。旧 Socket 未关闭，UDP receiver 实收 0 个 Fragment 数据报。
- 最终隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2；Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174) 8/8 Jobs success，Android unit tests、Debug/Release APK、Python、双平台 simulator/Rescue2 reference model、Windows Socket Binding success。
- 测试从生产 processAuthenticatedLanChatFragmentAck() 入口进入；外层 HMAC decode 不在本测试内，仍由既有 authenticated ingress 测试覆盖。该证据关闭“Fragment continuation 完成 Store 读取后，Listener revoke 与最终 UDP send 之间是否可能让旧 Socket 发包”的隔离动态缺口。
- 生产运行时代码、协议、SQLite schema、依赖与 CI workflow 未修改。物理 LAN、OEM/STA/AP/VPN 真机矩阵仍开放；TS-NET-01 与 Stage 0 均未 Exit。


## 2026-12-08：ACK Receipt 与旧 Listener UDP 发送权限分离审计

- AckIngressReceipt.matches() 按 messageId、peerId、ACK type、fragmentIndex、Socket、Path、Generation、Resource Lease ID、endpoint 和 RouteBinding 精确绑定；Receipt 仅授权消息级 ACK 持久化，不授权 peer route 或 UDP send。
- 既有 authenticatedAcksQueuedBeforeSamePathRebindPersistWithoutOldSocketAuthority 使用真实 HMAC Fragment ACK 与 chat.ack、生产 packet handler、阻塞 ACK executor 和 SQLite Store。旧 Owner/Lease revoke 后，同路径替代 Listener 可接管；释放 worker 后两类 ACK 均持久化，旧 CountingDatagramSocket.sendCalls=0，替代 Context 正向控制通过。
- 既有 destroyDrainsAcceptedAuthenticatedFragmentBeforeClosingStoreAndSuppressesFinalAck 证明 Destroy drain 的持久化完成与 final chat.ack suppression。
- 以上测试在隔离 SHA 0fc925052d9453de9e2514ef855e3412878734e2 的 Run [47955769174](https://github.com/shua00/rebackmyphone3test/actions/runs/47955769174) 8/8 Jobs success 中执行；生产运行时代码未修改。
- ACK Receipt 持久化与旧 Listener 发送权限分离子项 ISOLATED_VERIFIED；真实 OEM/物理 LAN 多网络矩阵仍开放，TS-NET-01 / Stage 0 未 Exit。


### TS-NET-02 当前生产 SHA 多路径首发/Primary 降级复核（2026-12-08）

**当前源码身份：** 本轮重新读取生产分支文件；TrackingService.java Blob 8be30a62c67033284ff141fd04ce508866f11101，LanChatListenerPathPlan.java Blob a4c927f2a7a6c3e7d1269075a67e62e6c8396454，LanAdaptiveRouteSelector.java Blob b87b4e3d60a53968ab2f5d71753f8f35a47abff7，LanChatStore.java Blob 976899b9ad71e3a817455814eb155b6748e64308。与 2026-12-02 静态审计记录的关键运行时代码 Blob 一致；当前生产分支前移主要是治理文档提交，未发现本批涉及的运行时代码更新。

**当前调用链确认（E2 静态证据）：**

1. Path Plan：LanChatListenerPathPlan.from() 优先选择 ConnectivityManager 指定的 Wi-Fi Network 为 primary，其余 validated paths 进入 secondary。API 23+ 才会启动 secondary Listener；API 21–22 明确保持单路径。
2. Secondary Listener：reconcileLanChatSecondaryListeners() 为 secondary path 创建独立 Listener/Socket/Lease；sendSecondaryPathPeerHello() 仅在对应 secondary path 的 broadcastAddress 上发送 peer.hello。它没有发送 Outbox chat.message 或首轮 Fragment 的职责。
3. 空目标消息首发：transmitLocalUdpMessage() 先要求 rescueSocketRef 存在且未关闭，再要求 hasUsableWifiLanPath()；存在 Path Plan 时该函数只返回 isCurrentBoundPrimaryPath(plan.primary())。因此 secondary Listener 健康但 primary Listener 未成功绑定/发布时，发送入口仍 fail-closed，消息保留且不消耗发送预算。
4. 空目标首次 payload：transmitLocalUdpMessageInternal() 对 pendingTargetIds 为空的消息，只使用预先解析的 preparedBroadcastAddress；该地址由 getWifiBroadcastAddress() 从当前 primary Path Snapshot 取得。首个 chat.message 或前 8 个 Fragment 只发往该 primary 广播地址，不遍历 secondary paths。
5. Peer 与消息收件人分离：secondary peer.hello / peer.ack 可以建立路径级已验证 RouteBinding；但 peer.ack 本身不把 Peer 加入已创建消息的 Outbox recipient snapshot。只有 discovery WINDOW 内收到该 message 的 chat.ack 或首轮 0..7 Fragment ACK 才能创建 message-scoped temporary target。若 Secondary-only Peer 只收到 secondary peer.hello、未收到该消息首发 payload，就没有该消息 ACK，不能加入此消息 target。
6. 固定收件人发送：有固定 target 时，LanAdaptiveRouteSelector.selectPrimaryBinding() 在多 Listener 场景可选取当前有效的 secondary RouteBinding；peerSocket/DispatchContext 可随 RouteBinding 指向 secondary Listener。主路径发送异常后，tryLanChatFallbackDispatch() 最多尝试两个已验证备用 RouteBinding。该 fallback 只在已有 primary send 入口、primary target dispatch 失败且存在 primaryBinding 时调用；不能解决 primary Listener 从未 bind/publish 的情形。
7. 因此当前是两个不同边界：固定收件人且已有 secondary RouteBinding 时，可以走 secondary 单播；空目标首发和 primary Listener 未发布时，secondary 尚不能独立承担 Outbox egress。

**现有测试覆盖：**

- LanChatListenerPathPlanTest.wifiStaRemainsPrimaryAndHotspotCandidateBecomesSecondary：覆盖 STA/AP path plan 排序。
- LanAdaptiveRouteSelectorTest.multiPathPrefersRequestedFreshPathAndBuildsFallbackOnlyOnDemand：覆盖多 Listener route 选择与有界 fallback selector。
- TrackingServiceLifecycleTest.ordinaryChatAckUsesProductionSecondaryListenerAndRespectsDiscoveryWindow：覆盖真实 secondary Listener 接收普通 chat.ack、窗口开放时建立 message-scoped target、关闭窗口后拒绝 late ACK；不证明空目标首发 payload 被发送到 secondary。
- TrackingServicePeerChallengeHandlerTest.samePathSocketReplacementCanReuseDurableRouteAndReserveOutboxAttempt 与 realOutboxSenderSendsAfterAttemptReservationAndRejectsNewPathGeneration：覆盖固定目标的 RouteBinding/attempt/send gate，不覆盖 primary bind failure 时的 secondary promotion。
- 当前未发现覆盖以下端到端场景的测试：① Secondary-only Peer 在既有 WINDOW 内只经 secondary 接收首发 chat.message/Fragment；② primary bind 被故障注入而 secondary Listener 仍健康时 Outbox 可否经 secondary 首发/重试；③ 固定目标 secondary 单播的真实 Socket 正向对照与 primary failover 的完整组合。

**风险结论与边界：**

- R1：空目标 first-discovery 仅广播 primary；secondary-only peer 即使完成 peer.ack route verification，也可能收不到该 message payload，因而无法产生该 message ACK 并加入既有 WINDOW。
- R2：primary bind/publish 失败时，secondary Listener 健康不能使 Outbox send path 自动降级；transmitLocalUdpMessage() 的 rescueSocketRef + hasUsableWifiLanPath(primary) 双门禁会提前返回。
- R3：固定目标 secondary 单播/fallback 与空目标首发/primary promotion 是不同路径，不应把 selector 单元测试当作整体 failover 已验证。
- 本结论是当前生产源码的 E2 静态调用链复核，不是三节点模拟器/真实设备复现。生产运行时代码、协议、SQLite schema、依赖与配置未修改。
- 下一步应先明确多路径首发与 primary-loss 的语义边界，再在隔离分支建立最小 characterization/positive-control 矩阵；不在 Stage 0 审计中直接实现生产修复，也不改变已固定的 WINDOW deadline / late-recipient 规则。

### TS-NET-01 即时 P0 生产同步结果（2026-12-09，GOV-2026-12-09-042）

#### 1. Outbox attempt reservation 不等于 final ACK

- 生产修复提交：`8b38832d68888fe81877a063ff8ea98e09d9e5fe`（PR #3 squash merge）。生产 Store Blob：`64db7139718ae98e089d7b5ad41f4a6c0ca0535e`。
- 修复语义：只有 `TARGET_ACKED` 才返回目标级完成；`TARGET_PENDING` 与 `TARGET_ATTEMPT_RESERVED` 均继续检查持久化 fragment ACK bitmap。未知状态、缺失行与存储异常仍 fail-closed。
- 候选隔离 CI Run `48317588774`：8/8 Jobs success。生产分支 CI Run `48318266939`：attempt 1 因 Maven Central 对 `com.google.code.findbugs:jsr305:3.0.2` 返回 HTTP 429 失败；attempt 2 仅重跑失败 Build Job 后 completed/success，8/8 Jobs success。
- 生产 Artifact：`app-diagnostic-and-slim-apks`，818,564 bytes，ID `16293167416`。

#### 2. 无有效 LAN Path 时 Primary ingress Lease/MulticastLock 循环

- 生产修复纳入同一提交；新增 `LanChatListenerPathFingerprintPolicy`（Blob `d0c177f11f6518ddd3e6289303f3078000870d5b`），确保 Lease publication/capture 与 MulticastLock 准入使用一致的有效路径判定。无有效 LAN path 时不再走需要 Primary Lease 的 Listener 发布路径。
- 生产 `TrackingService.java` Blob：`846487d29c5161f1bd9706cd031c8d64e6929f40`。候选与生产 CI 均通过。

#### 3. 设备日志关联与验证边界

- 2026-12-09 Note8 日志统计 `Primary ingress Lease became stale` 263 次、`MulticastLock 已获取` 267 次；ZTE 分别 432 次与 443 次。两份日志中本机发送的聊天 messageId 均未在对端日志出现；两端 `P2P RX durable` 与 `P2P inbox SQLite commit` 埋点计数均为 0。
- 该证据支持“消息未形成可见的对端持久化接收链”，但由于日志没有覆盖所有网卡接收/早期丢弃路径，不能仅凭缺少 RX 日志断言 UDP 数据报未抵达网卡。Peer Hello/Route verified 不是聊天消息 ACK。
- **当前结论：** P0 代码修复已同步且自动化构建通过；真实双机消息恢复尚未验证。必须使用本提交构建的 APK 做 ZTE↔Note8 双向消息测试，核对 messageId、fragment、Inbox commit、final chat.ack 和 Outbox `acked`。

#### 4. 未包含的独立风险

- ACK ingress Receipt（旧 Listener revoke/rebind 后合法 ACK 持久化）仍是隔离验证成果，未同步生产。
- TS-LC-01/02 注册与销毁竞态、TS-LISTENER-01 alreadyListening 8 秒无效重调度仍未同步生产。
- TS-NET-02 Secondary Listener 首发/Primary-loss 降级语义仍独立开放。
- 本批仅关闭两个代码层 P0 修复项的“生产同步 + CI”子状态，不关闭 TS-NET-01，不标记 Stage 0 Exit，也不宣称设备聊天恢复。
 
### TS-LC / Listener / ACK Receipt / R-REG-3 生产同步更正（2026-12-09，GOV-2026-12-09-043）

本节更新并 supersede 本台账较早记录中“TS-LC、ACK Receipt、Listener 仍未同步生产”的状态。本批运行时代码合并提交为 `0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`；后续治理文档提交为 docs-only，不改变运行时代码。

- PR #4 `4207f33b1abbc41592264fd920b0e3f4724d8ff2`：ServiceRegistrationGate、单次定位请求状态锁、Listener no-op 8 秒重试清理、ACK ingress Receipt 已同步。
- PR #5 `0bc9c7fc5ecb0a5bd6c522799a80896f882670f8`：NetworkCallback 独立注销、失败句柄保留、进程级有限退避重试、static callback + WeakReference 已同步。
- PR #4 候选/生产 Run `48333494814`、`48334777133` 均 8/8 Jobs success；PR #5 候选 Run `48338443831` 8/8 success；生产 Run `48339240670` attempt 1 Maven Central HTTP 429，attempt 2 8/8 Jobs success。
- PR #5 生产 APK Artifact `16301918494`，826,423 bytes；SHA-256 `0dff334d188c62c94075c66a37322b09a4948095f97353898a25ca625b87ff85`。

#### R-REG 风险状态

| ID | 当前结论 | 证据边界 |
|---|---|---|
| R-REG-1 | 生产注册入口由 ServiceRegistrationGate 串行化 | Gate 单测通过；真实 startup/selfHeal 双入口 ConnectivityManager 注册集合测试尚未移植到当前生产套件 |
| R-REG-2 | teardown 前关闭 Gate，等待已进入注册动作；销毁后注册入口拒绝 | Robolectric/Gate 应用层测试通过；真实 Binder IPC barrier 与 OEM 行为未验证 |
| R-REG-3 | 独立 unregister、失败句柄保留、进程级有限重试、新 Service 注册前重试已实现 | API 23/24/25 Robolectric failure injection 通过；显式断言第一项 unregister 失败时第二项仍会执行；真实 OEM Framework 行为未验证 |
| R-REG-4 | TaskRemoved 观察项，不计为已确认缺陷 | 按既有边界继续观察 |

#### 尚未完成的验证

1. ACK ingress Receipt 的 stale-context 精确异步交错尚未独立做端到端动态注入；当前仅有源码契约和常规 Android CI。
2. ZTE ↔ Note8 双向聊天尚未用本生产 HEAD 的 APK 完成一次闭环；必须核对 Inbox durable commit、最终 chat.ack 和 Outbox acked。
3. TS-NET-01 仍 OPEN；Stage 0 仍 `IN_PROGRESS / NOT PASSED / NOT EXIT`。上述生产同步不代表 Stage 0 Exit。

 
### Stage-0 跨平台进程恢复 / Windows UDP ICMP reset 验证（2026-12-18，PR #15）

- 候选 HEAD：`822b34f0d66ab6a989f1c0ed58aedc8c2bcba1f8`；PR #15 保持 Draft/Open/未合并。
- Windows UDP Listener 通过 Winsock `WSAIoctl(SIO_UDP_CONNRESET)` 禁止 ICMP Port Unreachable 转换为接收循环中的 WSAECONNRESET；非 Windows 不改变行为。此项覆盖 server2.py、chat.py、rescue2.py 的 listener socket 初始化。
- Run [#4096](https://github.com/shua00/rebackmyphone3/actions/runs/50278799271)：10 Jobs success、1 skipped、0 failure；Python 767 tests / 2 skipped。Windows 三服务 E2E、server2 lifecycle、Windows/Linux 三节点模拟、Windows socket binding、Rescue2 双平台模型及 Armbian package 均通过。
- 三服务 E2E 实际覆盖双向消息、目标 ACK、sender restart Outbox 恢复、rescue2 离线/恢复补投、server2 restart 后 Peer 路由重建，以及隔离数据库保护；不是单纯启动 smoke。
- Armbian package Artifact `17217269140`，123,735 bytes，SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`。这只是 CI 构建产物，不代表主机部署或 systemd 运行通过。
- Android build skipped（无 Android build input），不计成功；无新 APK。
- **剩余风险/限制：** Windows 单测中 WSAIoctl 输入长度目前有一行无断言比较表达式，需修成显式断言；POSIX-only HTTP bind conflict 测试在 Windows 被跳过；真实 Armbian 主机当前 `devicefinder.service` 为历史未知版本，必须保持只读，不得停止/重启。
- 下一步：补齐断言质量；在隔离环境做 systemd unit 静态/模拟验证、SIGTERM/SIGINT 停服与端口释放/SQLite 可重启性；真实主机 smoke 另需明确授权。Stage 0 不 Exit。

 
### Run #4097 补充验证（2026-12-18）

- 修复 WSAIoctl 单测 input-buffer length 无断言比较表达式，改为显式 `assertEqual`；提交 `ebf0cfbc29d068331fea62b350dc1a2f8b208956`。
- Run [#4097](https://github.com/shua00/rebackmyphone3/actions/runs/50281098491) completed/success，10 success、1 skipped、0 failure。Python 767 tests / 2 skipped；Windows Stage-0 6 tests / 1 skipped；Windows 三服务 E2E、Windows server2 lifecycle、Windows/Linux 模拟器、Rescue2 双平台、Armbian package 均通过。Linux 全量测试中的 POSIX HTTP bind-conflict 也通过。
- Armbian Artifact `17220481415`，123,735 bytes，Build Version `20261212-ports-r7`，SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`。Android build skipped（无 Android build input），无新 APK。
- 本次只补测试断言，不改运行时代码；PR #15 最新 HEAD `ebf0cfbc29d068331fea62b350dc1a2f8b208956`，Draft/Open/未合并。下一项审计为隔离 POSIX SIGTERM/SIGINT 进程关闭与 systemd unit 行为；生产 `devicefinder.service` 继续只读。

 
### POSIX server2 进程关闭验证 — Run #4100（2026-12-18）

- Candidate 新增 `tests/test_server2_posix_shutdown_lifecycle.py`，分别对真实隔离子进程发送 SIGTERM/SIGINT，验证 Ready、预期退出码、实际 HTTP/health/UDP listener 释放、SQLite `integrity_check`。
- Run #4098 两个用例均通过预期退出码断言，但端口释放 probe 误将 TCP TIME_WAIT 当作 listener 未释放。此为测试探测假阴性，不是运行时缺陷证据。
- Run #4099 通过：TCP bind probe 增加 SO_REUSEADDR；SIGTERM/SIGINT 两用例通过，Python 769 tests / 2 skipped。
- Run #4100 最终通过并收敛 probe 范围：不再检查 server2 只用于 sendto 的 `DF_DEVICE_UDP_PORT`，只检查 server2 实际监听的 UDP port，并输出具体 TCP/UDP 失败端口。CI [#4100](https://github.com/shua00/rebackmyphone3/actions/runs/50282226214)：10 success、1 skipped、0 failure；Windows 三服务 E2E、Armbian package 均通过。
- Armbian Artifact `17220227459`，123,735 bytes，Build Version `20261212-ports-r7`，SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382`；Android build skipped，无新 APK。
- **风险边界：** 子进程信号退出不等于 systemd unit 停服验收；unit 的 KillSignal、TimeoutStopSec、Restart、User、WorkingDirectory、EnvironmentFile 仍需现场只读核对。历史生产 `devicefinder.service` 不得停止或重启。PR #15 最新 HEAD `da36a6bf371ea9db638de4d018b9bed48cb891fe`，Draft/Open/未合并。


### 2026-12-18 — Stage-0 第 4 轮集中审计补充（PR #15）

- 完整审计设计见 `docs/STAGE0_ROUND4_CONSOLIDATED_AUDIT.md`。
- R4-WIN-01（P2，候选健壮性）：`chat.py` 与 `server2.py` 在 try/finally 外调用 `configure_udp_listener_socket()`；WSAIoctl 失败时 socket 不能保证 close，且异常可能绕过原有 listener retry。建议将配置、bind、dispatcher startup 统一纳入 socket 生命周期 finally，并做 WSAIoctl failure injection；保持 fail-closed、Ready 门禁及既有重试策略。
- R4-WIN-02（P2，证据缺口）：当前 mock 验证 WSAIoctl 参数，Windows 三服务 E2E 验证进程可启动，但尚无真实 Winsock loopback 证据证明 ICMP Port Unreachable 不会终止 recv loop。建议增加发送到未监听 UDP 端口后再接收有效 datagram 的行为测试。
- R4-OPS-01（Stage-0 阻断/DEFERRED）：仓库不含 systemd unit，最小包也不含 unit；CI POSIX SIGTERM/SIGINT 不验证现场 unit 属性。用户暂不方便远程操作，Armbian sender restart 实机验证保持 DEFERRED；不停止/重启生产服务。
- R4-PKG-01：最小包仅是可校验候选载荷，不是 service installer；继续排除数据库、uploads、日志、密钥和 systemd unit。
- R4-ANDROID-01：secondary-only discovery first payload / primary listener loss 的 egress 语义独立开放；固定目标 secondary 单播测试不覆盖该情形，不在本批 Python 修复中混改。
- Run #4100 与代码 SHA、PR 当前 docs-only HEAD 的关系、Android build skipped 和 Armbian artifact 均已在审计报告中精确记录。Stage 0 继续 `IN_PROGRESS / NOT PASSED / NOT EXIT`。
