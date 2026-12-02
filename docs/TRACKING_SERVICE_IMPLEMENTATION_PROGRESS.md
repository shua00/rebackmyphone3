# TrackingService 核心基座实施进度与跨对话接续记录

> 建立日期：2026-12-01  
> 本文件是 TrackingService 专题的唯一进度接续入口。每批结束、CI 结果变化、审计基线变化或准备中断前更新。  
> 文档语言：中文；类名、方法名、协议字段、分支名、SHA、CI Run 保留原样。  
> 当前阶段：TS-RES-02 生产 CI 已通过、待现场/OEM 验收；TS-DB-07 隔离候选 CI 通过、独立审查待完成；T0-A 当前 SHA 六项只读静态复核完成，已确认 TS-LC-01/02、TS-LISTENER-01、TS-DATA-02、TS-NET-02，动态隔离验证待授权  
> 当前生产代码修改授权：TS-DB-07 仅授权测试仓库隔离分支验证 Python Outbox 200 条/8 MiB/7 天 TTL 候选；生产仓库代码、Inbox/Peer 清理、自动终态清理与 SQLite 维护均未获实现授权。

---

## 1. 当前实时基线

| 项目 | 当前值 |
|---|---|
| 仓库 | `shua00/rebackmyphone3` |
| 分支 | `feature/lan-p2p-v2-only` |
| TS-RES-02 生产同步提交 | `8c181a0a10aecd97afc2b8559652a70a9b85bee9` |
| 生产同步提交说明 | `fix: preserve report WakeLock until worker completion` |
| TrackingService 路径 | `app/src/main/java/com/example/devicefinder/TrackingService.java` |
| 当前 TrackingService Blob SHA | `8be30a62c67033284ff141fd04ce508866f11101` |
| 文件行数 | 11,161（按换行分割计数） |
| 生产代码修改 | 1 个文件、1 处 WakeLock 生命周期变更（TS-RES-02） |
| 测试代码修改 | 0 |
| 构建/依赖修改 | 0 |

重要：本表是本轮文档建档时的快照，不保证后续分支 HEAD 不变。每次继续工作必须重新读取远端 HEAD 和目标文件 SHA；若 SHA 变化，先判断风险台账哪些结论仍成立。

## 2. 本批完成记录

### TS-DOC-01：建立 TrackingService 专题文档体系

- 状态：已完成（文档体系已提交并回读核验）。
- 目标：建立治理总纲、审计风险台账、实施进度和资源所有权/生命周期四份文档，并更新 `docs/README.md`。
- 修改范围：仅 `docs/`。
- 明确未修改：`TrackingService.java`、LAN P2P 生产代码、测试代码、Manifest、构建脚本、CI workflow 和依赖。
- 设计要求：
  - 将 TrackingService 定位为长期 Android 核心 Service 入口/组合根；
  - 不限制未来健康、运动及其他功能扩展，但不提前建设通用插件框架；
  - 功能组件不反向依赖 TrackingService，不争夺全局生命周期；
  - 基座稳定性治理不得成为 LAN P2P 停摆的前置条件；
  - 风险台账必须区分历史线索、当前确认、实施和验证证据。
- 建档提交：`22007aecf07f959b98c78044bd08cd8d86bbcb2c`（四份专题文档 + README 索引，docs-only）。
- 进度记录校正提交：`65c1d2b1759f6781d61fe9a0e5959f96027bfc82`。
- CI：截至本次回读，未发现该提交关联的 workflow run；因此不宣称 CI 通过。未运行生产代码测试，符合 docs-only 范围。

## 3. 审计与 WifiLock 修复验证状态（2026-12-02）

- TrackingService 原始审计基线 Blob：`3cd9def09d8f63c1e46cc0df13dba9814e1c67ea`；生产候选提交：`2120cefd171fde9a1e047b810c46d4a7de1d510f`；候选文件 Blob：`64a331bb3860d9bb3133396ab9e87f6fe91f6eef`。
- 生产候选方案 A 仅修改 TrackingService.java，生产常规 CI Run `46810868823` 8/8 Jobs success；该结果不替代 WifiLock 专项回归。
- 测试仓库原隔离分支 `test/trackingservice-wifilock-94f7dcda` 基线 `09a711e229fd048b061f993f5e2eb769171acae7` 保留旧代码和历史失败证据：W1/W2/W3/W4/W9 失败，W5/W6/W7/W8 通过。旧分支专项测试总结果为 484 tests completed, 5 failed。
- 已新建验证分支 `test/trackingservice-wifilock-solution-a-2120cef`，同步生产候选 TrackingService.java；验证分支文件 Blob 与生产候选均为 `64a331bb3860d9bb3133396ab9e87f6fe91f6eef`。
- 验证分支同步提交：`a2928c53160154620adad367555e0aceed758cac`；CI push branch filter 配置提交：`6afca5027d927c720a68b1008280285e6b29bfe9`。
- 初次候选 CI Run `46812999967`：attempt 1 因 4 项非 WifiLock 测试失败；W1–W9 的原失败项未再出现。attempt 2 完整通过。4 项失败包括 DiagnosticExecutor 全局 worker slot 的测试间清理竞态，以及 Service destroy 后立即读取异步关闭 Store 的 ACK bitmap 测试时序。
- 为消除测试自身的竞态（不改变生产逻辑、不删除或放宽断言），隔离分支新增两项测试修正：`5778267986b67f5d1354c73843dd725a24f8cc7b` 等待前一 Probe worker 释放 slot；`65289303b84f140b039f1e53698c20e76eac4da3` 等待 Store drain/关闭后重新打开数据库验证 ACK bitmap 持久性。
- 测试修正后，Run `46817690330`（中间提交）和最终 Run `46817694652`（最终 HEAD `65289303b84f140b039f1e53698c20e76eac4da3`）均为 `completed / success`，最终 Run 8/8 Jobs success；`:app:testDebugUnitTest`、Debug/Release APK、Python、Windows Socket、双平台三节点模拟器、双平台 Rescue2 模型均通过。
- 最终隔离分支 `TrackingService.java` Blob SHA 仍为 `64a331bb3860d9bb3133396ab9e87f6fe91f6eef`，与生产候选完全一致。生产候选文件未被本轮测试修正触碰。
- 隔离验证 PR：[#1](https://github.com/shua00/rebackmyphone3test/pull/1)，仍为 Draft/Open/未合并；它用于保留隔离验证证据，不应合并到测试旧基线或误当作生产 PR。
- 当前结论：TS-RES-01 的 W1–W9 自动化专项回归及最终完整 CI 已通过，可标记为 `VERIFIED (automated)`。首次失败记录保留；测试同步竞态已修正。真机/现场验证、Android OEM 行为验证及资源前后测量仍为 `NOT RUN`，不能宣称端到端验收完成。
- 测试辅助线程清理仍有一项待审查：`stopStartupWorker()` 和 `LocalHttpEndpoint.close()` 目前 join 后未断言线程确已终止；本批未扩大范围修改这两处。
- 相邻风险 TS-RES-02（报告 worker 与 Service destroy 共享 WakeLock 的提前释放）是原始基线已有问题，不属于方案 A 改动；单独登记，后续独立验证，不混入 TS-RES-01。
- 本轮未修改生产 Java、依赖、Manifest 或构建配置；生产候选仍冻结，不追加代码，不自动合并或同步。

## 3A. TS-RES-02 WakeLock 生命周期隔离修复（2026-12-02）

### 基线复现与交叉验证

- 测试仓库：`shua00/rebackmyphone3test`；旧基线分支：`test/trackingservice-wakelock-baseline-3cd9def`。
- 原始测试基线 HEAD：`09a711e229fd048b061f993f5e2eb769171acae7`；原始 TrackingService Blob：`3cd9def09d8f63c1e46cc0df13dba9814e1c67ea`。
- W10/W11 测试提交：`170424bbd0f823dc5bb65814af517c09b175d792`。相对原始基线只新增隔离 workflow 分支过滤和 `TrackingServiceWifiLockTest.java` 中的测试，不改生产代码/依赖。
- 旧基线 Run `46818936707`：Android Job 失败；W10 WifiLock 断言失败，W10 WakeLock 版本通过；W11 在 `wakeLockReacquiredAfterDestroy` 断言失败。其余五项失败与 TS-RES-01 原有 W1/W2/W3/W4/W9 缺陷相符。该证据说明 WakeLock 的 active worker 生命周期问题在原始基线已存在，并非 TS-RES-01 引入。
- TS-RES-01 候选交叉验证分支：`test/trackingservice-wakelock-tsres01-crosscheck`；TrackingService Blob 与已验证方案 A 候选一致：`64a331bb3860d9bb3133396ab9e87f6fe91f6eef`。
- 交叉验证 Run `46819761023` 最终失败：W10 WakeLock active worker 锁保持断言失败；W10 WifiLock 在 TS-RES-01 候选下通过；W11 在 TS-RES-01 候选下不再失败（destroy 后排队任务由既有 guard 阻止）。由此将 WakeLock active worker 缺陷独立归入 TS-RES-02。

### 隔离修复实现

- 修复分支：`test/trackingservice-wakelock-ts-res02-fix`。
- 最终候选 HEAD：`5fc356ccdd54198c8878506b04f91d3dd9a95f96`。
- `TrackingService.onDestroy()` 不再释放报告 worker 共享的 `wakeLock`；报告 worker 的 `finally` 是该锁的唯一释放点。Service teardown 不与 active worker 争抢所有权。
- 核对当前 `TrackingService` 中该 WakeLock 仅服务于报告 worker 路径，没有发现其他独立业务 owner，因此本修复未引入新的锁/计数器/调度器。
- 同批修正 `DiagnosticExecutorTest` 的测试清理竞态：等待 worker 退出 latch 后，再对真实 worker thread 执行有界 join 并断言线程终止，确保执行器 wrapper 完成 slot 释放后才结束测试。未删除、跳过或放宽原有断言。
- 测试分支 workflow push filter 仅用于触发该隔离分支 CI；没有把 TS-RES-02 修复同步到生产仓库。

### TS-RES-02 生产 CI 最终结果（2026-12-02）

- Run：`46822790859`；最终 attempt：2；最终结论：`completed / success`；[GitHub Actions](https://github.com/shua00/rebackmyphone3/actions/runs/46822790859)。
- Attempt 1 曾失败：Android 单元测试 475 项中 1 项失败，`TrackingServiceLifecycleTest.destroyRejectsFragmentWindowContinuationAfterPersistingAuthenticatedAckBitmap`，断言位置 line 850。7 个非 Android Job 均成功。
- 失败调查：该测试文件在生产分支与隔离候选 Blob SHA 完全相同（`94ad72f4fa646a98e441b3e85ad1a09fb82964c7`），不属于 TS-RES-02 单文件同步改动。失败点读取 Service destroy 期间的旧 `LanChatStore` helper，涉及异步 Store drain/close 时序；因此登记为独立测试稳定性问题，不扩大本批生产修复范围。
- 仅重跑失败的 Android build Job（不改代码）：attempt 2 Job ID `143261645166` 成功。Android `:app:testDebugUnitTest` 成功，`assembleDebug` 成功，Release `lintVitalRelease` 与 `assembleRelease` 成功，artifact 标记和上传成功。
- Attempt 2 的该生命周期测试仅输出 SQLite CloseGuard 资源告警栈，未作为失败测试；整个 Gradle test task 成功。日志未提供可读的逐测试汇总数量，不对通过项总数作额外推断。
- Attempt 2 的 8/8 Jobs 全部成功。Artifact：`app-diagnostic-and-slim-apks`，ID `15576327795`，大小 817,745 bytes，包含 diagnostic Debug 与 slim Release APK。
- 最终结论：TS-RES-02 生产同步后的自动化 CI = `VERIFIED (production CI)`。这不代表真机/OEM/后台限制验证完成。
- 额外待办：将上述 ACK bitmap / Store close 测试时序列为 `TS-TEST-01`，后续单独在测试仓库复现和修复；未经单独批准，不夹带进入本次 TS-RES-02 单文件生产同步。

### TS-RES-02 生产单文件同步（2026-12-02）

- 用户授权：明确同意将 TS-RES-02 单文件修复同步至生产分支。
- 生产分支：`shua00/rebackmyphone3:feature/lan-p2p-v2-only`。
- 同步前生产 TrackingService Blob：`64a331bb3860d9bb3133396ab9e87f6fe91f6eef`，与隔离 TS-RES-01 crosscheck 基线完全一致。
- 来源候选：测试仓库分支 `test/trackingservice-wakelock-ts-res02-fix`，HEAD `5fc356ccdd54198c8878506b04f91d3dd9a95f96`；候选 TrackingService Blob：`8be30a62c67033284ff141fd04ce508866f11101`。
- 生产同步提交：`8c181a0a10aecd97afc2b8559652a70a9b85bee9`；同步后生产 Blob 回读为 `8be30a62c67033284ff141fd04ce508866f11101`，与隔离候选完全一致。
- Commit diff 核验：仅修改 `app/src/main/java/com/example/devicefinder/TrackingService.java`；仅删除 `onDestroy()` 中对报告 worker WakeLock 的释放，并添加说明注释；报告 worker acquire 与 finally release 不变。没有合并测试分支，没有带入测试文件、workflow 或依赖变更。
- 生产 CI Run：`46822790859`（[GitHub Actions](https://github.com/shua00/rebackmyphone3/actions/runs/46822790859)），head SHA 与生产同步提交一致。
- 最终 CI：Run `46822790859` attempt 2 `completed / success`，8/8 Jobs 成功。Attempt 1 的 Android 单元测试 475 项中 1 项失败；仅重跑失败的 Android build Job 后 attempt 2 成功，未修改代码。
- Android `:app:testDebugUnitTest`、Debug APK、Release APK、`lintVitalRelease`、artifact 标记与上传均成功。Artifact ID `15576327795`，大小 817,745 bytes。
- Attempt 1 失败的 `TrackingServiceLifecycleTest` 断言属于独立测试时序风险 TS-TEST-01，已登记并保留失败证据；attempt 2 通过不抹除该问题。
- 下一步：真机/OEM 验收；TS-TEST-01 在测试仓库单独复现处理，不夹带进入 TS-RES-02 生产同步。
- 真机/OEM 验收仍未进行；生产 CI 通过不等于现场验收通过。

### TS-RES-02 候选差异审查补充（2026-12-02）

- 对比基线：`test/trackingservice-wakelock-tsres01-crosscheck`（`64539a721a4466166c407ee331e4905cbb129e3c`）；候选：`test/trackingservice-wakelock-ts-res02-fix`（`5fc356ccdd54198c8878506b04f91d3dd9a95f96`）。Compare 显示 ahead 3 commits、behind 0。
- 实际差异仅 3 个文件：`TrackingService.java` 删除 onDestroy 中对共享 WakeLock 的释放并加所有权注释（净改动 2 additions / 1 deletion）；`DiagnosticExecutorTest.java` 增加两个真实 worker thread 的引用、join 和线程终止断言（11 additions）；workflow 仅调整隔离分支说明并加入该分支 push filter（2 additions / 2 deletions）。
- 全量检索候选 TrackingService 中的 WakeLock 引用：Service 字段创建、报告 worker acquire、同一 worker finally release；未发现其他业务路径 acquire/release。当前 `reportInFlight` 单任务门禁保证报告 worker 不并发争用这个非引用计数 WakeLock。
- onDestroy 对 reportExecutor 使用 `shutdown()`，允许已接受任务队列排空；worker 入口的 `serviceDestroyed` guard 阻止销毁后才启动的排队报告任务继续执行。W11 覆盖“任务确定仍在队列中时先 destroy，再释放 executor blockers”的场景。
- DiagnosticExecutor 测试修正的顺序正确：Probe 线程先设置 AtomicReference，再 countDown started latch；清理先释放 worker、等待 Probe finally latch，再 join 实际 worker thread 并断言线程结束，避免执行器 wrapper 尚未释放全局 slot 时下一个测试开始。
- 差异审查结论：未发现扩大生产行为范围的额外改动；TS-RES-02 核心修复与唯一 WakeLock owner 原则一致。该审查是代码差异/静态调用点审查，不替代另一位审查者的独立复核，也不替代真机验证。
- 当前下一步：生产单文件同步和生产 CI 已完成；保持本批生产 Java 变更范围不再扩大。后续真机/OEM 验收与 TS-TEST-01 测试稳定性修复分别建项处理。

### 最终自动化 CI 结果

- Run：`46820903943`；链接：[GitHub Actions](https://github.com/shua00/rebackmyphone3test/actions/runs/46820903943)。
- HEAD：`5fc356ccdd54198c8878506b04f91d3dd9a95f96`；结论：`completed / success`。
- 8/8 Jobs 成功：Android build、Python、Windows Socket、双平台三节点模拟器、双平台 Rescue2 模型及 Android 变更检测。
- Android 日志确认执行 `gradle testDebugUnitTest assembleDebug`，`:app:testDebugUnitTest` 成功；Debug APK 成功。Release APK 构建及 `lintVitalRelease` 成功。
- APK artifact：`app-diagnostic-and-slim-apks`，Artifact ID `15575162520`，包含 diagnostic Debug 与 slim Release 两个 APK。
- 该次 Android Job 未单独上传 JUnit XML/逐测试报告；可确认 Gradle 单元测试任务整体成功，不能从日志提取逐项耗时/逐项报告。测试任务成功意味着该任务内没有失败测试。
- 当前结论：TS-RES-02 修复候选的自动化验证状态为 `VERIFIED (automated, isolated)`。W10/W11 测试与此前 W1–W9 回归均包含在该候选的 Android 单元测试任务中；但不将隔离测试仓库结果等同生产同步或真机验收。
- 真机/OEM 电源管理、真实网络请求期间的系统 WakeLock 行为、后台限制与资源测量仍为 `NOT RUN`。
- TS-RES-02 已按用户授权单文件同步至生产，提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`；生产 CI Run `46822790859` attempt 2 已 `completed / success`，8/8 Jobs 通过。未合并隔离 PR，也未带入测试代码/workflow。

### 下一步

1. 安排真机验收：报告 HTTP 请求阻塞期间销毁 Service、请求成功/失败/超时、排队任务、连续创建销毁及 Android OEM 后台限制。
2. 单独建立 TS-TEST-01 测试稳定性修复任务，在测试仓库复现 ACK bitmap 与 Store close 时序问题；生产测试代码暂不改动。
3. 生产 CI 已通过，但真机验证完成前，不将 TS-RES-02 标记为全层级完成。

## 4. 下一批工作计划

### T0-A：按当前 SHA 复核高优先级风险（只读）

1. 生命周期注册/销毁竞态：NetworkCallback、Receiver、LocationListener。
2. LanChatStore 与 reportExecutor 的关闭/写入顺序。
3. WifiLock 的获取、延迟释放和并发所有权。
4. 无有效 LAN 路径 sentinel 与 Listener/Lease 创建、发布和重试。
5. 日志上传期间文件增长与 clear/delete 的原子性。
6. 主/次 Listener 的发现、首发、Peer 接入和路径降级完整链路。

每项必须记录方法、调用入口、状态条件、退出路径、关联类/测试和当前 SHA 下的代码定位。先不改代码。

### T0-B：提出第一批修复候选

- 将确认的问题按根因分组，而不是按方法逐个打补丁。
- 优先选择改动面最小、能覆盖完整根因的修复。
- 明确是否触及 LAN P2P 生产路径以及需要哪些回归。
- 提供代码增删、状态/线程/队列变化预算和回滚方式。
- 等待用户对具体代码批次单独批准。

### 后续阶段

按 [治理总纲](TRACKING_SERVICE_STABILITY_GOVERNANCE.md) 的 T1—T6 推进。优先级允许依据新证据调整，但不得跳过复核、测试和记录。

## 5. 每批必须填写的记录

| 字段 | 要求 |
|---|---|
| 批次 ID / 目标 | 一个紧密相关的问题组 |
| 基线 HEAD / 文件 SHA | 精确到提交和 Blob |
| 问题与根因 | 证据、触发条件、影响 |
| 方案比较 | 最小修复、薄边界提取、更大调整 |
| 修改文件 | 实际变更清单 |
| 复杂度预算 | 代码、状态、线程、队列、定时器、依赖变化 |
| 测试 | 命令、通过/失败/跳过数、覆盖边界 |
| CI | Run ID、结论、关键任务 |
| 设备证据 | 设备、Android 版本、网络矩阵、构建标识 |
| 资源结果 | 可测量项及前后对比；不可得项明确标注 |
| 回滚/兼容 | 回滚点、服务端兼容、数据迁移 |
| 风险状态 | PROPOSED / NEEDS_REVALIDATION / CONFIRMED / APPROVED / IMPLEMENTED / VERIFIED |
| 下一步 | 唯一明确接续节点 |

## 6. 当前暂停/恢复规则

- 当前批次只建立文档，不代表生产代码修复已获批准。
- 用户说“继续”时，默认从本文件“下一批工作计划”接续；若需要改代码，仍须先提交具体方案并获得明确批准。
- 若 LAN P2P 工作期间发现 TrackingService 基础缺陷，先判断是否影响当前生产路径；可并行做只读复核和测试准备，不应擅自扩大代码改动。
- 若出现高危数据损坏、安全或生命周期问题，应明确说明并提出优先处理方案。
- 任何新功能（包括健康、运动）进入实现前，先定义权限/同意、数据生命周期、资源预算、故障隔离和验证契约。

---

## 关联文档

- [治理总纲](TRACKING_SERVICE_STABILITY_GOVERNANCE.md)
- [审计与风险台账](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md)
- [状态与资源所有权/生命周期契约](TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md)
- [项目文档总索引](README.md)


### TS-TEST-01 隔离修复与自动化验证结论（2026-12-02）

- 风险来源：生产 CI Run `46822790859` attempt 1 的 `TrackingServiceLifecycleTest.destroyRejectsFragmentWindowContinuationAfterPersistingAuthenticatedAckBitmap` 在 line 850 失败；attempt 2 未改代码重跑通过。该测试在 Service Destroy 后继续通过 Service 所拥有的旧 `LanChatStore` helper 读取 ACK bitmap，而 `TrackingService.closeLanChatStoreAfterExecutors()` 会在已接受任务排空后异步清空引用并关闭该 helper。测试与异步关闭生命周期存在竞态。
- 隔离基线：测试仓库 `shua00/rebackmyphone3test`，分支 `test/trackingservice-ts-test-01`。提交 `9f611a6dbcfe2994e61fe2669d841e80a0d404a5` 将 `TrackingServiceLifecycleTest.java` 恢复为生产当前文件的精确内容（Blob SHA `94ad72f4fa646a98e441b3e85ad1a09fb82964c7`）；生产 `TrackingService.java` 与测试分支均为 Blob `8be30a62c67033284ff141fd04ce508866f11101`。未修改生产仓库。
- 未修复基线验证：Run `46824976283` attempt 1、attempt 2 均通过 Android build；attempt 1 日志仍显示目标测试访问旧 helper 时的 SQLite CloseGuard 警告栈。该结果说明测试具有时序敏感性，单次重跑通过不能证明测试稳定。
- 测试修正提交：`da66d7c17f61f1e0c11ba0542bb67625d591489e`，唯一变更文件为 `app/src/test/java/com/example/devicefinder/TrackingServiceLifecycleTest.java`。测试等待 Service 的 Store 引用清空且 `LanChat-Store-Close` 线程退出，再创建新的 `LanChatStore` helper 核验 ACK bitmap 在关闭/重开后仍持久存在，最后关闭新 helper。原有业务断言未删除或放宽；没有修改生产 Java、依赖、Manifest 或协议。
- 修正后完整 CI：Run `46825787742` attempt 1，`completed / success`，8/8 Jobs 成功；Android `:app:testDebugUnitTest`、Debug APK 和 slim Release APK 构建均成功。Artifact ID `15576789536`。
- 稳定性复核：同一 Run 的 attempt 2 重跑 Android build Job `143271654336` 成功；`:app:testDebugUnitTest`、Debug APK 和 Release APK 构建均成功。Run attempt 2 `completed / success`；Artifact ID `15578425041`。两次修正后 Android build 均通过。
- 当前生产分支核验：HEAD `533beaa5d2f1d38b77328b887070f42c5f244441`；生产测试文件 Blob 仍为 `94ad72f4fa646a98e441b3e85ad1a09fb82964c7`，生产 TrackingService Blob 仍为 `8be30a62c67033284ff141fd04ce508866f11101`。本专题没有生产代码或生产测试代码变更。
- 结论：TS-TEST-01 已在测试仓库修正测试生命周期用法，并经修正后完整 CI + Android build 独立复跑验证通过，状态为 `VERIFIED (isolated test-only)`。不将测试修正同步到生产；生产原测试文件仍保持原样，后续若要同步测试修正需另行明确授权。TS-RES-02 生产修复范围与结论不变。



## TS-DB-01～TS-DB-07：数据库生命周期、完整性与长期存储治理（2026-12-02）

本节将前序分段审计、隔离测试与当前结论统一登记。生产代码基线：分支 feature/lan-p2p-v2-only，HEAD 684d65c66b02847b0368051bcda628becfb89419；TrackingService Blob 8be30a62c67033284ff141fd04ce508866f11101。除 TS-DB-06 明确标注的隔离测试外，以下结论均不是设备级运行时证明。

| 专题 | 当前结论/证据 | 状态 | 下一步 |
|---|---|---|---|
| TS-DB-01 Store 关闭等待 | 已检查 sendReport()/flushPendingReports() 及 TrackingService 内 Store 直接引用；未发现 reportExecutor 报告路径直接访问 LanChatStore。不能仅因 reportExecutor 未纳入 Store drain 就认定 DB 并发关闭缺陷 | NO CONFIRMED DEFECT (static audit) | 动态验证 DB-LC-01：Listener 退出与 Store close 的边界 |
| TS-DB-02 销毁与延迟任务入队 | 已核对 onDestroy 顺序、Scheduler/执行器关闭、Discovery/Outbox/Fragment 等任务的拒绝处理；未确认延迟任务在销毁后重新入队的缺陷 | NO CONFIRMED DEFECT (static audit) | 对 Handler postDelayed 检查与提交之间窗口做故障注入 |
| TS-DB-03 Store 引用与关闭 | volatile 引用、执行器 drain、关闭线程清空引用后 close 的顺序已核对；新旧 Service helper 交叠仍需动态验证 | NO CONFIRMED DEFECT (static audit) | 验证 DB-LC-01：Listener join 超时后是否仍可能进行同步 DB 操作 |
| TS-DB-04 SQLite 事务原子性 | Outbox+recipient snapshot、ACK、Inbox persist-before-ACK、Fragment assemble/commit/ACK 的事务和幂等路径已静态核对 | NO CONFIRMED DEFECT (static audit) | 断电/强杀进程/磁盘写失败故障注入尚未执行 |
| TS-DB-05 长期存储增长 | Android Outbox 有待发送硬上限/7 天 TTL、终态仅手动清理；Python Outbox 原生产基线无待发送容量/TTL；Android Inbox 与 Python received_chat_messages 无清理；Peer 历史行参与收件人快照 | CONFIRMED (static audit) | Python Outbox 容量/TTL 由 TS-DB-07 隔离候选处理；Inbox/Peer/终态历史/SQLite 空间风险保留登记，是否另立专题以后按实际需求决定 |
| TS-DB-06 存储压力验证 | 测试仓库隔离分支 test/ts-db-06-storage-pressure；Run 46833148923，8/8 Jobs 成功；Android Robolectric 覆盖 Outbox 600、Inbox 800、Peer 300、Fragment 32 会话上限/TTL；未覆盖 Python DB | VERIFIED (isolated automated CI, Android only) | 生产/真机长期运行、设备性能与 Python DB 压力未验收；Robolectric 数字不可当作手机性能结论 |
| TS-DB-07 Python Outbox 容量/TTL | 测试仓库隔离候选 Run 46855931048，8/8 Jobs；Python 619 tests（1 skipped），Android unit tests 与 Debug/Release APK 成功；Draft PR #2 Open/Draft、未合并，独立审查尚未提交 | VERIFIED (isolated automated CI; independent review pending) | 完成 PR #2 独立审查；生产同步必须另行授权。Inbox/Peer/终态历史/SQLite 空间策略仅登记风险，不纳入本专题 |

### TS-DB-07 当前范围与红线

1. 本专题只治理 Python Outbox Pending 容量（200 条/8 MiB）与 7 天 TTL 候选；容量满时拒绝新消息，不驱逐已有 Pending。
2. TTL 到期将未完成消息标记 expired，保留 Outbox/recipient 历史；过期后普通 ACK、分片 ACK 和 bitmap 恢复不得复活消息。
3. Inbox 去重、Peer 身份、终态 Outbox 历史、SQLite 文件缩容仅保留风险登记，不在 DB-07 设计或实施清理。
4. 不设计接收端消息年龄拒收、旧版 sender 兼容窗口或 Inbox 墓碑期限；7 天 Outbox TTL 不得推导为 Inbox 可删除期限。
5. 不修改生产代码。生产同步须另行明确授权，且先完成隔离分支独立审查。

### 证据边界

- TS-DB-01～04 是当前代码快照上的静态调用链审计结论，不等于动态故障注入通过。
- TS-DB-06 是隔离测试仓库的 Robolectric/CI 证据，不等于生产分支测试或真机性能验收。
- TS-DB-05 是长期增长风险确认，不代表已经发生用户数据丢失。
- TS-DB-07 的 Python Outbox 容量/TTL 候选仅在测试仓库隔离分支通过自动化 CI，独立审查待完成；生产代码未修改。Inbox 去重、Peer 身份、终态历史和 SQLite 空间策略只登记风险，不属于 DB-07。
- 详细审计与候选策略：[TS_DB_07_RETENTION_POLICY_DESIGN.md](TS_DB_07_RETENTION_POLICY_DESIGN.md)。已纠正 Outbox 清理调用链：ChatActivity 存在用户确认的手动终态清理，不存在自动清理。


## T0-A-01：当前 SHA 生命周期注册/销毁竞态复核（2026-12-02）

- 状态：只读静态复核完成；发现两项已登记风险的当前代码证据，尚未实施修复。
- 当前生产基线：分支 `feature/lan-p2p-v2-only`，HEAD `2953bf825ad318dd38dd0e5140c71fc47e095935`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`。
- 相关测试基线：`TrackingServiceLifecycleTest.java` Blob `94ad72f4fa646a98e441b3e85ad1a09fb82964c7`。
- TS-LC-01：NetworkCallback 成对注册、batteryMonitor 动态 Receiver 注册及多 Provider 定位监听注册，均存在与 `onDestroy()` 并发交错的窗口；其中 NetworkCallback 与 batteryMonitor 注册路径未见注册完成后的销毁复查，`startLocationUpdates()` 与 `removeUpdates(this)` 未共享注册/注销同步边界。对照：`registerLanHotspotStateReceiver()` 已实现注册后复查并在销毁竞态下立即注销。
- TS-LC-02：`requestSingleLocationAndReport()` 创建局部 `singleListener` 和独立 60 秒 timeout Handler，均未纳入 Service 字段；`onDestroy()` 的 `removeUpdates(this)` 与 Service 主 `handler.removeCallbacksAndMessages(null)` 无法清理这组局部资源。迟到回调会尝试调用 `sendReport()`；报告 worker 入口的 `serviceDestroyed` guard 阻止销毁后继续执行实际报告工作，因此目前不推断为销毁后仍发送 HTTP。
- 测试缺口：当前生命周期测试未覆盖 NetworkCallback、动态 Receiver、LocationListener 注册与销毁交错；E3 故障注入和 E4 真机/OEM 验证尚未执行。
- 证据等级：E2（当前 SHA 调用链/注册与退出路径静态确认）；状态为静态竞态/清理缺口已确认，运行时复现待做。
- 本批未修改生产 Java、测试、Manifest、构建配置或依赖；未触发代码 CI。
- 下一步：继续 T0-A 其余项目的只读复核，重点核对 Store 关闭顺序、WifiLock 所有权、无效 LAN 路径下 Listener/Lease、日志上传与清理并发、主/次 Listener 完整链路。任何代码修复仍需单独方案和明确授权。


## T0-A-02～T0-A-04：Store 关闭、锁所有权与 LAN Listener/Lease 当前 SHA 复核（2026-12-02）

- 状态：完成当前 SHA 静态调用链复核；未修改生产代码。
- 基线：生产 HEAD `2953bf825ad318dd38dd0e5140c71fc47e095935`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`。
- T0-A-02 Store 关闭顺序：未发现 `reportExecutor` 直接访问 `LanChatStore` 的调用点。UDP authenticated ingress 中 Peer、Control、Message、Fragment、ACK 的持久化工作交给被 Store closer 等待的专用执行器；Listener 本身主要解析并提交任务。onDestroy 有界 join Listener 后关闭/排空相关执行器，Store closer 等所有相关执行器终止后再清空引用并 close。结论：当前静态调用链未确认 DB-LC-01 缺陷；Listener join 超时、队列拒绝与 Store close 的动态交错仍待故障注入。
- T0-A-03 WifiLock/WakeLock：当前 WifiLock 仅由单飞 report worker acquire，并在同一 worker finally 中按实际 acquire 状态 release；WakeLock 同样由 report worker acquire/finally release。onDestroy 不再提前释放这两把报告锁。未发现新增 owner 或延迟释放路径；真机/OEM 行为与资源测量待做。
- T0-A-04 sentinel/Listener/Lease：`NO_WIFI`、`ERROR`、`UNAVAILABLE` 会关闭 LAN 发送门禁；版本化 Listener 必须拥有有效 PathVersion、有效 fingerprint、已绑定 Socket 与精确 ingress Lease。Primary/Secondary Listener 在 Path Write Gate 下发布；Runtime/Registry 通过 Lease、Socket、PathVersion、ResourceOwner 身份比较注销；不完整快照保留最后完整计划。当前静态审计未确认 stale Lease 删除新 Lease 或无效 sentinel 被当作可用路径。
- 新确认相邻风险 TS-LISTENER-01：`triggerRescueListener()` 在 Listener 已运行时安排 8 秒任务，任务清除 scheduled 标志后再次调用同一方法；Listener 仍运行就再次安排。该任务不检查 Thread/Socket 健康，也不执行恢复操作。网络变化、报告失败或 6 小时心跳等入口在 Listener 正常运行时即可启动持续 8 秒重排，直到 Listener 停止或 Service 销毁。队列只有一个待执行任务，不是无界积压，但会造成不必要的周期唤醒并与 Listener 指数退避重复。
- 主 Listener 真实失败退避：5 秒起、乘数 3、上限 300 秒；失败线程 finally 撤销自身 Lease、关闭 Socket、移除 Instance 后再安排重试。Secondary Listener 同样受 PathVersion/Owner 约束，先关闭 Socket 再移除 Instance。
- 证据：E2 静态调用链确认；没有新增 E3 故障注入或 E4 真机验证。本批未改 Java、测试、Manifest、构建配置或依赖；无代码 CI 运行。
- 下一步：继续 T0-A-05 日志上传期间文件增长与 clear/delete 原子性，再做 T0-A-06 主/次 Listener 发现、首发、Peer 接入和路径降级完整链路。TS-LISTENER-01 只提出最小修复候选，未经单独授权不修改代码。


## T0-A-05：日志上传期间文件增长与清理并发复核（2026-12-02）

- 状态：当前 SHA 静态调用链确认 TS-DATA-02；未修改代码。
- 基线：生产 HEAD `44169209e447f72f27454873c5fab6810e4b7841`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`；`FileLogger.java` Blob `7cb7dab4206e237b7c1fb2010641b267747cd4bb`。
- `uploadLog()` 在独立裸线程中枚举日志文件并读取压缩；没有与 FileLogger 的单线程 `fileExecutor` 建立写入屏障或文件身份快照。上传 HTTP 200 且 `clearAfter=true` 后，按枚举时的旧 `File` 路径执行 `delete()`。
- `FileLogger.writeToFile()` 由独立 `fileExecutor` 追加写入；跨日或活动文件超过 5 MiB 时，会把 `device_log.txt` rename 为唯一归档文件，再创建新的 `device_log.txt`。上传期间即使只发生追加，上传后按原活动文件路径删除也可能删除上传开始后新增的日志；若发生轮转，旧 `File` 对象仍指向 `device_log.txt` 路径，删除可能命中新建的活动文件。
- 结论：确认 clearAfter=true 上传快照与清理不是原子操作，存在上传期间新增日志丢失窗口；并非每次上传必然发生。HTTP 非 200 不执行该清理分支。
- 证据等级：E2 静态调用链确认；E3 并发故障注入、E4 真机文件系统验证均未执行。
- 最小候选方向：在 FileLogger 单线程执行器上封存活动日志/建立不可变上传快照；上传成功后仅删除本次快照文件，不能按活动日志路径删除。该方案尚未获代码实施授权，不顺带改日志格式或轮转策略。
- 本批未修改 Java、测试、FileLogger、构建配置或依赖；无代码 CI 运行。
- 下一步：T0-A-06 主/次 Listener 的发现、首发、Peer 接入和路径降级完整链路审计。


## T0-A-06：主/次 Listener 发现、首发、Peer 准入与路径降级复核（2026-12-02）

- 状态：当前 SHA 静态完整链路复核完成；确认 TS-NET-02；未修改代码。
- 基线：生产 HEAD `4235f935e38939bad075b16339009dd00bb93dd9`；`TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101`；`LanChatListenerPathPlan.java` Blob `a4c927f2a7a6c3e7d1269075a67e62e6c8396454`；`LanAdaptiveRouteSelector.java` Blob `b87b4e3d60a53968ab2f5d71753f8f35a47abff7`；`LanChatStore.java` Blob `976899b9ad71e3a817455814eb155b6748e64308`。
- 发现链：Primary 与 Secondary Listener 都会在各自路径发送 peer.hello；Peer.hello 先写 suspect presence，再通过同路径 peer.ack challenge 验证；peer.ack 的 nonce、Peer/endpoint、Ingress Lease、Resource Lease ID、Path Generation 通过校验后，才提交持久 Peer route 和 Registry route。
- 消息准入缺口：peer.ack 路由验证只建立可复用路由，不把新 Peer 加入已创建 Outbox target。空目标消息首轮 chat.message/前 8 个分片只向 `preparedBroadcastAddress`（Primary 广播地址）发送；消息级 chat.ack 或首轮 fragment ACK 才能在 WINDOW 内建立该消息的临时 target。因此只通过 Secondary 路径完成 peer.hello/peer.ack、却未收到该消息首轮 payload 的新 Peer，无法用该消息 ACK 加入现有 Outbox。
- 路径降级缺口：固定 target 的有效次路径 RouteBinding 可被 `LanAdaptiveRouteSelector` 选用，并可在主发送失败后最多尝试两个 fallback；但发送入口仍要求主 `rescueSocketRef` 存在且当前 Path Plan Primary 已绑定。若 Primary 仍留在 Path Set 但 Listener 持续 bind 失败、Secondary 仍健康，没有看到自动提升 Secondary 的发送降级路径。
- 路径真正消失时，完整 Path Set reconciliation 可以重新选择剩余路径；上述缺口是 Primary Listener bind failure，而不是 Path identity 被移除。
- 结论：TS-NET-02 E2 静态跨路径首发/降级缺口确认；三节点模拟器与真机尚未执行。后续最小场景：① Secondary-only 新 Peer 在既有消息 WINDOW 内加入；② Primary bind 故障但 Secondary 正常时验证 Outbox 是否可继续首发/补发。不得借此改变已定稿的 WINDOW 截止时间和晚加入设备准入语义。
- T0-A 六项静态复核总览：
  - 静态风险确认：TS-LC-01、TS-LC-02、TS-LISTENER-01、TS-DATA-02、TS-NET-02。
  - 当前静态未确认缺陷：TS-DB-01/03（Store 关闭/Listener DB 边界）、TS-RES-01/02（WifiLock/WakeLock 所有权）、TS-NET-01（sentinel/Lease 精确身份）；相应动态/真机验证仍待做。
  - 全部结论为 E2 静态调用链证据；T0-A 尚未执行 E3 专项故障注入或 E4 真机/OEM 验证。
- 本批只读审计没有修改生产 Java、测试、协议、数据库 Schema、Manifest、构建配置或依赖；没有代码 CI 运行。
- 下一步需在测试仓库隔离分支为确认风险建立确定性专项测试，先覆盖生命周期注册/销毁竞态，再按授权范围实施最小修复；随后分别验证 Listener 无意义 8 秒重排、日志快照/清理原子性、Secondary 首轮准入与 Primary 失效降级。独立审查和生产同步仍需分别完成/授权。


## T0-B-01：TS-LC-01 / TS-LC-02 注册与销毁竞态隔离修复（2026-12-02）

- 状态：测试仓库隔离候选已实现，最终 CI 通过；等待独立审查。生产代码未修改。
- 隔离仓库/分支：`shua00/rebackmyphone3test` / `test/ts-lc-01-02-registration-destroy-race`。
- 基线：测试分支 `feature/lan-p2p-v2-only2`，commit `481dc2cf6f9ee31afacbb7760adaeca91b30b939`。
- 最终候选：commit `707d790b9accf0b584260e83193e8cd4055d11c4`。
- TS-LC-01：新增实例级 registrationLock；Battery Receiver、NetworkCallback 成对注册、常规定位监听和单次定位监听均在锁内注册；onDestroy 在同一锁内发布 serviceDestroyed，后续注册入口拒绝执行，并在锁内注销 Receiver/NetworkCallback、撤销字段引用。Battery Receiver 增加重复注册保护。
- TS-LC-02：单次定位 Listener、timeout Handler/Runnable 改为 Service 字段所有权；成功、超时、重复请求和销毁路径统一清理；服务销毁后不再由单次定位回调触发报告。
- 测试：确定性注册临界区/销毁互斥测试；单次定位与系统回调引用清理；销毁后注册入口拒绝；既有生命周期回归。
- 最终 CI： [Run 46878452390](https://github.com/shua00/rebackmyphone3test/actions/runs/46878452390)，Python、Android 单元测试、Debug APK、Slim Release APK 全通过。Artifact `app-diagnostic-and-slim-apks` 631,232 bytes，ID `15601671934`。
- 证据边界：自动化验证覆盖锁串行化和资源引用清理；尚未进行 Android Framework 注册 API 故障注入、真机或 OEM 验证。
- 独立审查尚未完成；无第二个审查账号时保持隔离候选，不合并、不生产同步。生产同步另需明确授权。
- 下一步：等待独立审查；之后按审查意见在隔离分支修复/复测。独立审查通过并取得生产同步授权后，才同步生产并跑生产 CI/真机验收。
- 后续专题仍分开处理：TS-LISTENER-01（8 秒无效重排）、TS-DATA-02（日志上传/清理竞态）、TS-NET-02（Secondary 首轮准入与 Primary 失效降级），不得混入本批。


### T0-B-01 基线一致性校正与生产等价复验（2026-12-02）

- 纠正：首个隔离分支 `test/ts-lc-01-02-registration-destroy-race` 基于测试仓库 `feature/lan-p2p-v2-only2`，其 TrackingService 与生产源码不一致；PR #3 已关闭且未合并，Run 46878452390 不作为本专题生产等价验证证据。
- 正确隔离基线：测试仓库 `test/ts-db-07-python-outbox-bounds`，commit `85b9472b8f121d8dd5d18b2df485c1998cf35add`；基线 `TrackingService.java` Blob `8be30a62c67033284ff141fd04ce508866f11101` 与生产 `feature/lan-p2p-v2-only` 完全一致。
- 新隔离分支：`test/ts-lc-01-02-registration-destroy-race-prod-baseline`；候选验证代码 commit `d311be6745e7e2a7d4c260def6e462568caa6010`。
- 生产 `onDestroy()` 通过 `lanDispatchGate.closeService()` 关闭 dispatch gate。新候选保留该顺序，在 teardown publication 内取得 `registrationLock`、发布销毁状态并清理单次定位资源，再撤销 LAN Path Resource Owners；后续在同一锁内注销 Battery Receiver/NetworkCallback。
- 最终 CI：[Run 46881280116](https://github.com/shua00/rebackmyphone3test/actions/runs/46881280116)，8/8 Jobs 通过：Python、Windows/Linux 三节点模拟器、Windows Socket Binding、Windows/Linux Rescue2 reference model、Android 单元测试、Debug APK、Slim Release APK 和 Artifact 上传。
- Artifact：`app-diagnostic-and-slim-apks`，818,969 bytes，ID `15601129439`。
- 新 Draft PR #4：[production-equivalent TS-LC-01/02 candidate](https://github.com/shua00/rebackmyphone3test/pull/4)，等待独立审查。PR #3 已关闭且未合并。
- 生产代码仍未修改；生产同步需独立明确授权。Android Framework 故障注入、真机/OEM 验收仍未完成。
- 后续 TrackingService 隔离分支必须先核对 `TrackingService.java` 基线 Blob 与生产目标 SHA；不再默认使用 `feature/lan-p2p-v2-only2`。当前已验证的测试仓库生产等价源基线是 `test/ts-db-07-python-outbox-bounds` commit `85b9472...`。


## T0-B-02：TS-LISTENER-01 无效 8 秒递归重排隔离验证（2026-12-02）

- 状态：测试仓库生产等价基线上的最小候选已提交；CI 尚未全部完成。
- 正确基线：`test/ts-db-07-python-outbox-bounds` commit `85b9472b8f121d8dd5d18b2df485c1998cf35add`；TrackingService Blob 与生产完全一致（`8be30a62c67033284ff141fd04ce508866f11101`）。
- 隔离分支：`test/ts-listener-01-noop-reschedule-prod-baseline`；候选代码 commit `73e2cea0f99722588984a440197f0cd5c1cbe7a4`。
- 根因：生产 `triggerRescueListener()` 在 Listener 已运行时安排 8 秒任务，任务清除 flag 后再次调用自身；Listener 仍运行就再次安排。该任务不检查 Thread/Socket 健康、不执行恢复动作。
- 候选：already-listening 分支直接返回；删除 `rescueListenerRetryScheduled` 字段；保留 Listener `finally` 中真实网络代际切换即时恢复及 bind/receive 失败指数退避。
- 新增 Python 源码契约测试：禁止 8 秒调度和递归调用，同时验证真实失败退避仍存在。
- CI Run [46883571471](https://github.com/shua00/rebackmyphone3test/actions/runs/46883571471)：Python、Windows/Linux 三节点模拟器、Windows Socket Binding、Windows/Linux Rescue2 reference model 共 7 个非 Android Build jobs 已通过；Android Build APK step 尚在运行，未取得最终结论。
- 不创建可合并 PR、不标记批次完成，直至 Android 单元测试、Debug/Release 构建及所有 CI jobs 完成。若失败，先读日志并在隔离分支修复/复跑。
- 生产代码未修改；生产同步需独立明确授权。
