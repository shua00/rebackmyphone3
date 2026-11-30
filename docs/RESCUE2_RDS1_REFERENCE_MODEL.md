# Rescue2 RDS-1 参考模型首轮实现记录

状态：RDS-1 持续扩展中；C01/C03/C04/C05 已有 CI 成功证据；C07 Inbox 故障测试与 C10 报告保存/完成失败测试已提交，当前 CI 验收中  
日期：2026-11-30  
关联契约：[RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT.md](RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT.md)  
关联决策建议：[RESCUE2_RDS0_OPEN_DECISIONS.md](RESCUE2_RDS0_OPEN_DECISIONS.md)

## 1. 本轮实现

- 参考模型：`tools/rescue2_diagnostic_simulator.py`
- JSONL fixtures：`tests/fixtures/rescue2_rds/rds1_initial.jsonl`
- 单元测试：`tests/test_rescue2_diagnostic_simulator.py`
- CI：`.github/workflows/build.yml` 新增独立 Linux/Windows 矩阵 Job。

首轮覆盖两个确定性 vertical slice：
1. 批次 Outbox：发送成功、markDelivered 前崩溃、重启后重发；接收端按 eventId 去重。预期两次 transport send、一个唯一 inbox event、最终 outbox 无 pending。
2. Consent：任务注册、批准、在 expiresAt 边界读取；EXPIRED 是查询推导状态，持久化记录仍是原状态。

Fixture validator 检查版本、字段集合、scenarioId、seed、逻辑时钟起点、事件序号连续性、atMs 单调性和事件类型；未知事件拒绝，不静默忽略。

## 2. 当前模型边界

本轮模型是单进程、单 Store 实例的确定性参考模型，不是完整 Android 状态机模拟器。它没有模拟：
- 管理员签名、密钥信任、设备身份和网络 Transport；
- SharedPreferences/SQLite 的真实并发和故障语义；
- 多实例/多进程读改写竞态；
- Adapter 原子 claim、lease 或目标状态（这些仍待决策）；
- Probe worker 真实线程调度、interrupt 忽略、系统资源；
- Android 真实历史数据库与应用生命周期。

模型的 PROCESS_CRASH/PROCESS_RESTART 只验证已建模持久化状态和外部发送记录在模拟重启后保留；不是进程/磁盘故障注入的生产适配器测试。

## 3. 归因规则

- 当前模型已覆盖的已定义行为与生产组件不一致：先复核 fixture 和映射，再判断模型/测试/生产归因。
- 推荐目标语义与当前实现不同：标记 `EXPECTED_GAP`，不得自动登记为 `PRODUCTION_DEFECT`。
- 当前模型未覆盖的状态或组件：标记 `NOT_MODELED`，不做通过/失败推断。
- 本轮固定 seed 字段已纳入 fixture schema；首批场景为确定性事件序列，暂未使用随机调度器。

## 4. 测试与 CI 证据

- 本地执行结果：尚未在当前提交记录中建立；以 Linux/Windows 独立 CI Job 的实际 Run 结果为准。
- 新增 Job 名称：`Validate Rescue2 diagnostic reference model (ubuntu-latest/windows-latest)`。
- CI 执行 `py_compile` 和统一报告入口 `tools/run_unittest_report.py`，只运行 RDS-1 专项测试集合。
- CI 成功只证明参考模型/fixture 测试在对应 Runner 上通过，不证明 Android 生产组件、远程诊断 Transport、DPAPI 或真机行为。

## 5. 下一批实施顺序

1. 加入 Replay/Consent 双写失败窗口的当前行为模型场景，明确两阶段提交之间的故障点。
2. 加入多 Store 实例并发的“风险模型”，但输出应标注当前 SharedPreferences 实现的非原子窗口，不模拟成事务。
3. 加入 Probe timeout/ignore-interrupt 的抽象生命周期模型，明确调用返回与 worker 退出是两个独立事件；不声称 Python 模型能复现 JVM 线程中断。
4. 加入 cancel/complete 顺序竞态和历史保存失败窗口。
5. 完成这些场景后，再与 Java/Robolectric 共用 fixture 做 RDS-2 映射。

本轮没有修改 Android 生产代码、Android 测试或旧版 `pull_logs_multi()`；没有建立网络 Transport；没有恢复远程诊断开发；没有启动真机验收。


## 6. 首轮 CI 结果与导入路径修正

- 初始完整 Python 回归 Run `46362525182`（Push）与 `46362531160`（PR）失败；专项 RDS-1 Linux/Windows Job 均成功，但完整 `unittest discover -s tests` 无法从仓库根目录导入位于 `tools/` 的模型模块。
- 根因：测试依赖专项报告入口把 `tools/` 加入 `sys.path` 的运行环境；完整项目发现入口没有该隐含条件。归类为 `TEST_DEFECT`，不是生产代码缺陷。
- 修正提交：`04f228ebfcd449652fed3c1f3172603f34a8a2f2`，测试显式将仓库内 `tools/` 目录加入模块搜索路径。
- 修正后的 Push Run [46362661365](https://github.com/shua00/rebackmyphone3/actions/runs/46362661365) 已 `completed/success`：完整 Python 回归、RDS-1 Linux/Windows 专项 Job、LAN 三节点 Linux/Windows Job、Windows Socket Binding 全部成功；Android Build 因本次 Push 不涉及 Android 文件而按 path gate 跳过。
- 同一 SHA 的 PR Run [46362669789](https://github.com/shua00/rebackmyphone3/actions/runs/46362669789) 在本记录更新时仍在执行 Android Build；因此 PR 完整 Workflow 尚未最终验收。
- 以上只证明 Python 模型/测试和当前 CI 门禁通过；不证明 Android 诊断组件、远程 Transport、DPAPI 或真机行为通过。


### 同一修正提交的 PR 完整 CI 最终验收

- PR Run [46362669789](https://github.com/shua00/rebackmyphone3/actions/runs/46362669789)，head SHA `04f228ebfcd449652fed3c1f3172603f34a8a2f2`，最终 `completed/success`。
- Linux 完整 Python 回归 `577 tests`，`OK (skipped=1)`；新增 RDS-1 专项 Linux/Windows Job 均成功。
- LAN 三节点仿真 Linux/Windows、Windows Socket Binding、Android Build Job 均成功；Android Build 执行 `testDebugUnitTest assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false`，APK 变体标记和 Artifact 上传成功。
- Push Run [46362661365](https://github.com/shua00/rebackmyphone3/actions/runs/46362661365) 同样 `completed/success`；其 Android Build 按 Push path gate 跳过。两种触发路径的结果需分别理解。
- 该 CI 证明代码编译、自动化测试和 APK 构建成功；不代表 Android 真机验收、DPAPI 实测、Probe 真实运行或远程 Transport 端到端通过。


## 7. RDS-C02 Replay/Consent 失败窗口场景

- 新增事件：`REPLAY_CONSUME`、`CONSENT_REGISTER`，模型分别记录 taskId/nonce ledger 与 PENDING consent row。
- 新增 fixture：`RDS-C02-replay-consumed-consent-register-fails`。模拟 Replay 消费成功、Consent 持久化失败、进程重启、同一任务重投。
- 预期可观察结果：Consent task row 不存在；Replay task/nonce key 仍存在；重投结果为 `REPLAY_REJECTED`。这忠实表达当前两个持久化 Store 分离时的失败窗口，不是对推荐单库事务目标的模拟。
- 新增测试验证上述状态组合。当前仍是单进程抽象模型；不模拟 SharedPreferences 的真实跨实例竞态，也不证明 Android 实际存储故障已发生。
- 最新场景代码提交：`5b742e87f0d29089dd03a6a6f000aa14ba63fa69`；fixture 提交：`977008d7b5a173db92b7fd86c86d2d524849b9ee`；测试提交：`b27874056a127fdbcdb2b3afd04bdf5243ce0009`。
- Push Run [46363034974](https://github.com/shua00/rebackmyphone3/actions/runs/46363034974) 已 `completed/success`：Linux 完整 Python 回归 578 tests、1 skipped；RDS-1 专项 Linux/Windows Job、LAN 三节点 Linux/Windows、Windows Socket Binding 全部成功。Push Android Build 按 path gate 跳过。
- 同一 SHA 的 PR Run [46363040863](https://github.com/shua00/rebackmyphone3/actions/runs/46363040863) 在本节记录时其 Android Build 仍在执行；待完成后补记最终状态。


### RDS-C02 的 PR 完整 CI 最终验收

- PR Run [46363040863](https://github.com/shua00/rebackmyphone3/actions/runs/46363040863) 对应 `b27874056a127fdbcdb2b3afd04bdf5243ce0009`，最终 `completed/success`。
- Linux 完整 Python 回归、RDS-1 专项 Linux/Windows、LAN 三节点 Linux/Windows、Windows Socket Binding 全部成功；Android Build 的 debug unit tests、debug APK、slim release build、APK artifact 上传均成功。
- 该结果关闭了前一节记录的 PR Build pending 状态；不构成真机或远程诊断验收。

## 8. RDS-C01 并发执行检查交错场景

- 新增事件：`ADAPTER_CHECK_APPROVED`、`PROBE_START`、`PROBE_FINISH`、`HISTORY_SAVE`、`TASK_MARK_COMPLETED`。
- 新增 fixture：`RDS-C01-two-adapters-pass-approved-check-before-completion`。通过确定性事件交错表达两个 Adapter 都先通过 APPROVED 检查，然后分别启动 Probe，之后才竞争报告保存/完成状态。
- 该场景的目标是验证当前代码结构允许“两个调用都越过状态检查后再执行”的 interleaving；它不是 JVM 真线程/屏障测试，不能单独作为实际并发竞态已在 Android 运行时复现的证据。
- 预期模型输出：Probe starts=2；History save attempts=2；同 runId、同内容时唯一历史记录=1；Consent 完成转换仅一个成功，第二个失败。
- 当前代码提交：`e290ab0214764b85cacec1bed61e708cab75afa6`；fixture 提交：`1eaafc8b77ec332c78c92c6fdd6c760e65379bcd`；测试提交：`e7b1f9453303cce5136e5e1984b115072c518e01`。
- 该场景的 Push/PR CI 正在运行，完成后补记结果；在此之前不宣称 C01 测试通过。


### RDS-C01 Push CI 结果

- C01 代码/fixture/测试提交 `e7b1f9453303cce5136e5e1984b115072c518e01` 对应 Push Run [46363336470](https://github.com/shua00/rebackmyphone3/actions/runs/46363336470)，最终 `completed/success`。
- Linux 完整 Python 回归 579 tests，1 skipped；RDS-1 专项 Linux/Windows、LAN 三节点 Linux/Windows、Windows Socket Binding 全部成功。
- Push Android Build 按 path gate 跳过；同提交 PR Run [46363343021](https://github.com/shua00/rebackmyphone3/actions/runs/46363343021) 的 Android Build 在本记录时仍在执行。
- 579 项通过仅表示模型和现有 Python 自动化回归成功；C01 是确定性交错抽象，不等同于真实 Android 多线程竞态测试。

## 9. RDS-C04 Probe 超时/取消后忽略中断

### 9.1 生产实现核查

以当前分支 `5af02871acd04a77ebc041c812ea43396f95355b` 的源码为审查快照：

- `DiagnosticExecutor.runOne()` 为每个 Probe 创建独立 `FutureTask` 和 daemon `Thread`，线程名为 `DiagnosticProbe-*`。
- 超时或取消时调用 `task.cancel(true)` 后立即构造 `TIMEOUT`/`CANCELLED` 结果并返回；没有 `Thread.join()`、worker 退出确认或等待清理。
- 当前实现不是有界线程池，没有线程池容量、队列长度或拒绝策略可供建模。单次诊断按测试计划逐个启动 Probe，但多个并发 `execute()` 调用不受该方法内的全局 worker 数上限约束。
- Java interrupt 是协作式取消；Probe 若忽略中断或执行不可中断操作，不能由 `FutureTask.cancel(true)` 强制终止。

### 9.2 C04 参考模型场景

- 新增事件：`PROBE_WORKER_START`、`PROBE_CALL_RETURN`、`PROBE_WORKER_INTERRUPT`、`PROBE_WORKER_EXIT`、`EXECUTOR_RETURN`。
- Fixture：`RDS-C04-timeout-worker-ignores-interrupt`。
- 场景模拟两个 Probe worker 启动、调用方分别收到 TIMEOUT/CANCELLED、中断被忽略；第一个 worker 退出后仍有一个活动 worker，第二个随后独立退出。
- 模型快照分别记录调用方返回时仍存活的 daemon worker 数，以及最终 worker 数。预期第一次 executor 返回时仍有 2 个活动 worker，之后依次降为 1 和 0。
- 本模型把“调用方返回”和“worker 退出”建模为独立事件；不模拟 JVM 调度、真实 Thread interrupt 标志或 Android 资源占用。

### 9.3 归因与后续验证

- 这是从当前源码控制流直接映射出的生命周期风险模型，不是 Android 线程泄漏的运行时复现，也不是已确认的生产缺陷。
- 已补充 Java 单元测试 `timeoutReturnsBeforeProbeWorkerThatIgnoresInterruptExits()`：Probe 忽略 interrupt 并等待 CountDownLatch，断言执行结果已为 TIMEOUT 时 worker 仍未退出，再于 finally 释放屏障并等待 worker 结束。该测试对应 Push/PR Run `46367118728` / `46367123753`，两条 Android Build 尚在执行，待最终状态补记。
- 推荐的有界 worker 池、最大并发数、排队/拒绝策略属于 RDS-0 目标建议；当前生产实现并未采用，C04 不将其当成现状。
- 本轮未修改 Android 生产代码；新增的 Java 单元测试仅验证现有线程生命周期行为。旧版 `pull_logs_multi()` 未改动；远程诊断仍封存；真机验收仍暂停。

### RDS-C04 CI 最终验收补记

- Java 单元测试 `timeoutReturnsBeforeProbeWorkerThatIgnoresInterruptExits()` 所在提交 `88c863df686bfd528cfcc79bec0d0025f699b19e` 的 Push Run [46367118728](https://github.com/shua00/rebackmyphone3/actions/runs/46367118728) 与 PR Run [46367123753](https://github.com/shua00/rebackmyphone3/actions/runs/46367123753) 均最终 `completed/success`。
- 文档更新提交 `3937bedea8617fdd58e21de9f95a7a684b50ed33` 的 PR Run [46367312785](https://github.com/shua00/rebackmyphone3/actions/runs/46367312785) 也 `completed/success`。
- 因此 C04 Python 模型、Linux/Windows 专项、Java/Robolectric 屏障测试和 Android Build 均有 CI 成功证据；仍不等于真实 Android 设备运行时或长期负载验收。

## 10. RDS-C03 ReplayStore / ConsentStore 跨实例读改写交错

### 10.1 生产实现核查

- `DiagnosticTaskReplayStore.acceptOnce()` 与 `DiagnosticTaskConsentStore.registerPending()` 都声明为 `synchronized`，但锁对象是各自 Store 实例；不同实例不共享 monitor。
- 两个 Store 构造函数从 Application Context 获取同名 SharedPreferences，因此独立实例共享同一底层偏好文件。
- ReplayStore 的 `getAll()`、逐项检查、容量判断与最终 `Editor.commit()` 是多个独立操作；ConsentStore 的 `getString()`/`getAll()` 检查与最终 `Editor.commit()` 同样不是跨实例原子 compare-and-set。
- SharedPreferences 单次 Editor commit 的持久化不等于前置读、检查、后置写构成一个原子事务。

### 10.2 C03 确定性交错模型

- 新增事件：`REPLAY_INSTANCE_READ`、`REPLAY_INSTANCE_COMMIT`、`CONSENT_INSTANCE_READ`、`CONSENT_INSTANCE_COMMIT`。
- Fixture：`RDS-C03-two-store-instances-stale-read-then-commit`。
- Replay A/B 两实例先后读取共享存储，均观察到 taskId/nonce 未出现；随后分别提交，模型记录两个实例调用均返回 ACCEPTED。
- Consent A/B 两实例均观察到 task row 不存在；随后分别提交 PENDING，模型记录两个实例调用均返回 ACCEPTED，最终共享存储只有一条 task row。
- 该模型突出“两个调用都可能报告成功”与“最终存储只有一个同键记录”的区别。它不是实际 SharedPreferences 线程竞态复现，不证明真实运行中每次都会发生。

### 10.3 归因与后续验证

- 当前模型只证明代码结构存在非原子窗口；不能单独登记生产缺陷，也不能把此结果当成 Robolectric 多线程压力测试结论。
- 后续若需真实适配器验证，可在 Robolectric 中创建两个 Store 实例并用 CountDownLatch 同步并发调用，重复执行不同 taskId/nonce 和同 taskId/nonce 两类用例；概率压力测试只能提供观察证据，不应替代确定性线性化测试。
- 若要稳定复现 stale-read，需要可控的存储适配器/测试 seam，在读快照与 commit 之间设置屏障；是否引入此 seam 或改为 SQLite 原子约束，应先确认目标语义，不为测试而无必要扩大生产 API。
- 当前推荐目标仍以 RDS-0 开放决策为准：若明确支持单进程多实例，需共享锁/单一协调器或原子存储约束；若仅支持单实例，应明确并强制实例生命周期约束。尚未批准生产修复方案。
- 本轮未修改 Android 生产代码、Android Store 测试、CI workflow 或旧版 `pull_logs_multi()`；远程诊断仍封存；真机验收仍暂停。
### RDS-C03 CI 结果

- 模型提交 `732681db4870a8400617a138f2bc4cae95195177` 的 Push Run [46368384133](https://github.com/shua00/rebackmyphone3/actions/runs/46368384133) 与 PR Run [46368392141](https://github.com/shua00/rebackmyphone3/actions/runs/46368392141) 均成功。
- Fixture 提交 `8b7ae5b3e8a4d56fa7dad9825a1d2635ff9ad42b` 的 Push Run [46368426272](https://github.com/shua00/rebackmyphone3/actions/runs/46368426272) 与 PR Run [46368434246](https://github.com/shua00/rebackmyphone3/actions/runs/46368434246) 均成功。
- 测试提交 `e2dcec6cc592c583c5cfa87b7fca9779d7bdc1f2` 的 Push Run [46368458652](https://github.com/shua00/rebackmyphone3/actions/runs/46368458652) 与 PR Run [46368465904](https://github.com/shua00/rebackmyphone3/actions/runs/46368465904) 均成功，PR Build 成功。
- 以上是参考模型和完整 CI 证据，不是 SharedPreferences 多线程运行时复现。

## 11. RDS-C05 取消与完成的跨实例提交顺序

- 新增事件：`CONSENT_TRANSITION_READ`、`CONSENT_TRANSITION_COMMIT`，把状态检查与状态写入分成两个可交错事件。
- Fixture：`RDS-C05-cancel-complete-commit-order-wins`。两个任务分别模拟 CANCELLED 先提交/COMPLETED 后提交，以及 COMPLETED 先提交/CANCELLED 后提交。
- 两个独立实例都先读取 APPROVED，因此模型允许两个操作都根据旧快照返回 ACCEPTED；最终状态由最后一次持久化提交覆盖决定。
- 测试断言任务 A 最终 COMPLETED、任务 B 最终 CANCELLED，并验证两个顺序中两次调用都可能报告成功。
- 该模型只针对跨实例无共享锁的当前读改写结构；同一个 Store 实例的方法级 `synchronized` 会串行化调用。它不是 Android 运行时竞态复现，不意味着推荐语义已获批准。
- C05 当前仅有 Python 参考模型与 fixture 测试；Android/Robolectric 适配器并发验证尚未实施。生产修复需先确定线性化点及单实例/多实例支持范围。
## 12. RDS-C07 接收端 Inbox 持久化失败与重复投递

### 12.1 生产实现核查

- `DiagnosticBatchCoordinator.receive()` 先校验 batch、participant 与时间边界，再调用 `Store.acceptIncoming()`；只有该调用正常返回后，才返回 ACCEPTED 或 DUPLICATE。存储异常不会被吞掉，调用方会观察到失败。
- `DiagnosticBatchLocalStore.acceptIncoming()` 通过 SQLite 事务插入 inbox row；成功后才 `setTransactionSuccessful()`，并在 finally 中 `endTransaction()`。
- 新 inbox row 的 eventId 是主键；重复 eventId 通过 `CONFLICT_IGNORE` 返回 false，对应 DUPLICATE。接收端数据由 `received()` 查询暴露，因此正常路径是先持久化、再供聚合读取。
- 现有 Coordinator 测试覆盖成功接收后重复投递返回 DUPLICATE；原有 LocalStore 测试覆盖重复事件幂等，但此前没有直接注入 inbox INSERT 失败的回滚测试。

### 12.2 C10 模型与生产适配器测试

- 新增事件 `RECEIVE_EVENT`，明确区分接收尝试、inbox 持久化失败、首次成功持久化与已持久化 eventId 的重复投递。
- Fixture：`RDS-C07-inbox-persistence-failure-retry-deduplicates`。同一 eventId 的三次接收依次为：存储失败（无 inbox row、不可暴露）、重试成功（持久化并接受）、再次投递（识别重复）；唯一 inbox 记录数最终为 1。
- 新增 Python 测试断言失败、成功、重复三种结果和最终唯一记录数。
- 新增 Robolectric/SQLite 适配器测试 `inboxInsertFailureRollsBackAndRetryIsDeduplicated()`：用 SQLite BEFORE INSERT trigger 注入 `RAISE(ABORT)`，断言异常向上传递、失败事务没有 inbox row；移除 trigger 后同一 envelope 重试成功，再次提交返回 false，最终只查询到一条 inbox row。该测试所在提交 `032192ef487b5cc14acaaf94b3bd61003f2d3138` 的 Push Run [46369984937](https://github.com/shua00/rebackmyphone3/actions/runs/46369984937) 与 PR Run [46369991278](https://github.com/shua00/rebackmyphone3/actions/runs/46369991278) 均最终 `completed/success`，Android Build 与 Python/跨平台专项均成功。

### 12.3 证据边界与后续风险

- C10 直接验证 SQLite 插入失败时的事务回滚与重试去重；不覆盖磁盘设备故障、SQLite commit 返回不确定、进程在 commit 临界点被杀或真实网络 Transport。
- 若数据库事务已经提交但调用方在收到成功结果前崩溃，重投应由 eventId 主键识别为 DUPLICATE；这是 SQLite 持久化与接收去重设计的预期恢复路径，仍需独立 crash-window 适配器测试时再补。
- 当前 Transport 仍是接口注入点，没有真实网络实现；C10 不代表远程诊断回传链路已接通。
- 本轮未修改 Android 生产代码、旧版 `pull_logs_multi()` 或远程诊断封存状态；未启动真机验收。
## 13. RDS-C10 报告保存成功、markCompleted 失败

### 13.1 生产实现核查

- `DiagnosticTaskRunAdapter.execute()` 的顺序为：检查信任与 APPROVED → 执行 Probe → `DiagnosticRunRecorder.executeAndRecord()` 持久化报告 → `consentStore.markCompleted()`。
- `DiagnosticRunHistoryStore.save()` 使用独立 SQLite 事务保存报告；Consent 状态由独立 SharedPreferences 管理，两者不是同一事务。
- 若 `markCompleted()` 返回 false，Adapter 抛出 `IllegalStateException("Diagnostic report saved but consent state could not be completed")`；已保存的历史报告不会自动回滚。

### 13.2 C10 模型与 Robolectric 验证

- Fixture：`RDS-C10-report-saved-mark-completed-fails`。任务先 APPROVED，Probe 执行期间状态被取消；Probe 仍完成并保存报告，随后 markCompleted 因当前状态已是 CANCELLED 而失败。
- Python 模型测试断言历史记录数为 1、最终 Consent 状态为 CANCELLED、完成转换结果为 `COMPLETION_REJECTED`。
- 为测试注入自定义只读 Probe，新增包内测试 seam `executeWithProbes()`；公开生产入口仍固定使用 `DiagnosticProbeCatalog.localReadOnlyTests(context)`，没有改变正常生产 Probe 目录或执行顺序。
- Robolectric 测试 `reportRemainsSavedWhenMarkCompletedFailsAfterConsentChangesDuringProbe()` 在 Probe 内确定性取消 Consent，随后断言 Adapter 抛出“report saved”异常、HistoryStore 中报告仍存在、Consent 最终为 CANCELLED。

### 13.3 证据边界

- 该测试证明当前两个持久化步骤不是原子事务，并验证报告保存后状态提交失败的可观察结果；它不模拟 SharedPreferences 磁盘写失败或进程恰在两步之间崩溃。
- 是否需要 outbox/reconciliation 状态或可恢复完成提交属于 OPEN_DECISION；本轮没有擅自改变状态机、自动补偿或删除已保存报告。
### C07 / C10 首轮 CI 证据

- 修正 C07 fixture 选择器与 eventId 后，提交 `f4178320ec51a376347a410ec9f7dca59fbc84f8` 的 Push Run [46371180145](https://github.com/shua00/rebackmyphone3/actions/runs/46371180145) `completed/success`：完整 Python 回归、RDS-1 Linux/Windows 专项、LAN 三节点 Linux/Windows、Windows Socket Binding 全部成功。Android Build 按 Push path gate 跳过。
- 同 SHA PR Run [46371189478](https://github.com/shua00/rebackmyphone3/actions/runs/46371189478) 的 Python/跨平台任务均成功，Android Build 在本记录时仍 `in_progress`，待最终验收。
- 此前因 C07 测试误选了 C10 fixture 而失败的 Run 属测试选择器/fixture 编号映射错误；已修正，不是生产代码缺陷。
### C10 自动化验证结果

- 包含 C07/C10 Python 模型、C10 Robolectric Adapter 测试、C07 SQLite/Robolectric 测试的代码提交 `f4178320ec51a376347a410ec9f7dca59fbc84f8`：Push Run [46371180145](https://github.com/shua00/rebackmyphone3/actions/runs/46371180145) 与 PR Run [46371189478](https://github.com/shua00/rebackmyphone3/actions/runs/46371189478) 均最终 `completed/success`。
- PR Run 包含 Android Build，故新增包内 Probe 注入 seam、Adapter C10 测试、SQLite C07 测试均经过 `testDebugUnitTest` 编译/执行门禁；Push Run 的 Android Build 按 path gate 跳过。
- 文档更新提交 `f648022ceea0976cace0d7efeedcea220fb20d87` 的 PR Run [46371356765](https://github.com/shua00/rebackmyphone3/actions/runs/46371356765) 在本记录时仍在执行；代码测试提交的 PR 已成功，不受后续纯文档 Run 状态影响。

## 14. RDS-C08 任务有效期边界（左闭右开）

- RDS-0 契约要求验证 `now=createdAt`、`expiresAt-1`、`expiresAt`，并确认左闭右开语义。
- Python 参考模型新增 `TASK_VERIFY` 事件，按 `createdAtMs <= now < expiresAtMs` 给出验证结果；fixture 同时覆盖 createdAt 前一毫秒、createdAt、expiresAt 前一毫秒、expiresAt。
- 新增 fixture：`RDS-C08-task-expiry-left-closed-right-open`。预期顺序为 REJECTED、ACCEPTED、ACCEPTED、REJECTED。
- Android Robolectric `DiagnosticTaskVerifierTest` 使用真实签名/信任验证路径补充 createdAt、expiresAt-1、createdAt-1、expiresAt 四个边界断言；没有修改生产验证逻辑。
- 证据边界：Python fixture 是参考模型；Robolectric 测试验证 Android verifier 的有效期判定，不代表真实设备时钟漂移、签名密钥保护或远程任务链路通过。
- 本轮未修改远程诊断封存状态、旧版 `pull_logs_multi()` 或真机验收状态。

## 15. RDS-C09 容量边界与满载策略（Android 适配器补测）

- Replay ledger 的容量单位是有效 key entry，不是 task 数；每个新任务同时写入 task key 和 nonce key，因此 admission 必须保证 activeEntries + 2 <= 1024。源码复核发现原判断只检查 activeEntries >= 1024，在 1023 个现存条目时仍会写入两个条目，导致超过上限。该项按 PRODUCTION_DEFECT 处理：将容量判断改为预留两个槽位，并用 1022/1023 边界验证 1024 正好可满、超出则 fail-closed。
- Consent：64 个 PENDING/APPROVED 活跃任务上限；256 个未过期保留任务记录上限。达到上限后拒绝新注册，不淘汰终态记录。Robolectric 测试直接预置 SharedPreferences 状态，分别验证第 65 个活动任务和第 257 条保留记录被拒绝。
- Outbox：128 条未投递报告达到上限后拒绝新报告；未投递记录不因普通保留清理或容量压力被淘汰。既有 pendingOutboundIsNeverEvictedAndFullQueueFailsExplicitly() 已验证拒绝与数量保持。
- Inbox：512 条上限；第 513 条插入时按 created_at_ms ASC, sequence_no ASC 淘汰最旧 inbox 行。新增 SQLite/Robolectric 测试验证数量仍为 512 且最小时间戳前移一条。
- History：100 条上限；第 101 条保存后保留最新 100 条，淘汰最旧记录。新增 SQLite/Robolectric 测试验证首尾保留边界。
- Python 参考模型新增 CAPACITY_SEED 预置事件，并通过七条共享 JSONL C09 fixture 覆盖 Replay 两侧边界、Consent 两种满载拒绝、Outbox 满载拒绝、Inbox 最旧淘汰、History 最旧淘汰；Android Robolectric/SQLite 适配器测试分别验证真实 Store 行为。
- 证据边界：这些测试使用 Robolectric/SQLite/SharedPreferences，不代表厂商 ROM、真实进程崩溃或多进程并发行为；不改变远程诊断封存状态，不触发真机验收。

### C09 Python 参考模型与跨平台 CI 最终验收

- `tools/rescue2_diagnostic_simulator.py` 新增 `CAPACITY_SEED`，用于在确定性场景中预置指定存储容量；模型同时显式执行 Replay 双 entry admission、Consent 活跃/保留容量、Outbox 满载拒绝、Inbox 最旧淘汰和 History 最新 100 条保留策略。
- 新增七条 JSONL fixtures：`RDS-C09-replay-exact-fit`、`RDS-C09-replay-overflow`、`RDS-C09-consent-active-full`、`RDS-C09-consent-retained-full`、`RDS-C09-outbox-full`、`RDS-C09-inbox-full-evicts-oldest`、`RDS-C09-history-full-keeps-newest`。Python 测试逐项断言拒绝/接受结果、最终计数及被淘汰/保留对象。
- 模型提交 `47c010fd736ad1bbe44e38fdf8617a65242ebd46` 的 Push Run `46374661132` 与 PR Run `46374667475` 均 `completed/success`；完整 Python 回归、RDS-1 Linux/Windows、LAN 三节点 Linux/Windows、Windows Socket Binding 全部成功，PR Build APK 与 Artifact 上传也成功。
- Android 适配器边界测试和 Replay 修复在前一提交 `be31e53e56d705dae1b6540fb369f90617ead273` 的 PR Run `46373703503` 已通过 `testDebugUnitTest`、Debug/Release APK 构建和 Artifact 上传。相同 SHA 的 Push Run `46373696133` 因 Maven Central HTTP 429 失败，归类 `ENVIRONMENT_FAILURE`；不能覆盖同 SHA PR 成功证据。
- 因此 C09 的参考模型/JSONL 与 Android Robolectric/SQLite 适配器两层验证均已有成功 CI 证据。此结论只针对仿真与自动化测试，不代表真机验收、真实网络或远程诊断链路通过。
## 16. RDS-C11 进程重启后的 Replay / Inbox 持久化去重

- Replay fixture `RDS-C11-replay-persists-across-restart`：同一 taskId/nonce 首次消费成功；模拟进程崩溃与重启后再次消费必须返回 REPLAY_REJECTED，task 与 nonce 两条 ledger entry 均仍存在。
- Inbox fixture `RDS-C11-inbox-deduplicates-after-restart`：同一 eventId 首次持久化返回 RECEIVE_ACCEPTED_DURABLE；进程重启后再次接收返回 RECEIVE_DUPLICATE，最终仍只有一条 inbox row。
- Android Replay 适配器由现有 `persistsTaskAndNonceReplayProtectionAndPrunesExpiredEntries()` 覆盖：新建 Store 实例后，同 taskId 与同 nonce 均拒绝；Inbox 新增 SQLite/Robolectric 测试，关闭并重新创建 `DiagnosticBatchLocalStore` 后验证同 eventId 仍被拒绝且原 row 可读。
- 证据边界：Store 实例重建/Robolectric 模拟持久化对象重建，不等同于真实 Android 进程被系统杀死、设备重启、厂商存储损坏或多进程并发。

## 15. RDS-C12 SQLite 清理时钟边界

- 生产适配器核查确认：`DiagnosticBatchLocalStore` 使用 `created_at_ms < now - 14 days` 清理 Inbox 与已投递 Outbox；未投递 Outbox 不参与过期清理。`DiagnosticRunHistoryStore` 使用 `started_at_ms < now - 30 days` 清理历史。
- 两个 Store 原先在清理路径直接调用 `System.currentTimeMillis()`，无法由测试固定时间；现增加包内 `TimeSource` 注入构造器，公开默认构造器仍使用系统墙钟，产品默认行为不变。
- 新增 Robolectric/SQLite 确定性边界测试：cutoff-1 应删除，cutoff 精确相等应保留，cutoff+1 应保留；Batch 同时验证已投递 Outbox 过期删除、未投递 Outbox 不删除。History 使用 `started_at_ms` 作为保留判定字段。
- 证据边界：注入时钟只控制 Store 的墙钟读取，不代表 `DiagnosticExecutor` 的 `System.nanoTime()` 单调耗时或外部系统时钟已被统一；真实系统时钟跳变仍按当前墙钟语义处理。待 CI 验证。


## 17. RDS-C05 Android 适配器并发 Claim 回归修复（2026-11-30）

- C05 原始并发测试提交 `0f1c29ddee07d0ab234298e597a742b0c0c2a0c9` 首轮 CI 失败，根因是测试夹具签名域分隔符写错（Java NUL 分隔符误写为双反斜线文本），归类为 `TEST_DEFECT`，不是生产代码失败。
- 修正提交 `aefc9185eb1dde1fbf282ea726523b486f2fc8e3` 的 Push Run `46380451487`、PR Run `46380460745` 均成功，确认测试可进入目标调用链。
- 修正后的 C05 测试在同一个已批准任务上启动两个并发 Adapter 调用；两者均先通过 APPROVED 检查并尝试进入 Probe，观察到两个 Probe 实际执行。由此确认原生产实现存在“检查 APPROVED 与开始 Probe 之间没有原子占用”的重复执行风险，归类为 `PRODUCTION_DEFECT`。
- 修复提交 `e3f2c2372988fdc7ab0746b838f11a47f0d01906` 引入 `APPROVED -> RUNNING` 原子 Claim、完成/失败终态及取消兼容；随后提交 `3970930642802edfc189bd1c63ed733a6bb86306` 移除注册路径上的测试屏障死锁风险，并加入 SQLite Outbox 重开测试；提交 `88a2ef0aa1376f2ed2543690cfe08c71708d2ce5` 修正单赢家测试屏障计数。
- 当前回归测试使用两个独立的 `DiagnosticTaskConsentStore` 实例并发争抢同一任务，预期只有一个调用进入 Probe，另一调用收到 `SecurityException`，最终状态为 COMPLETED。它验证的是单 Android 进程内跨 Store 实例 Claim；不证明跨 Android 进程原子性。
- 设计边界：当前实现以静态进程锁协调 SharedPreferences 状态转换。若未来组件运行在独立 Android 进程，必须改用 SQLite 条件更新/事务或其他跨进程原子机制；不得把进程内锁描述成跨进程锁。
- 状态：C05 修复代码已提交，最终 Android/Robolectric CI 结果待最新提交 `88a2ef0` 及其后续测试加固提交的 Actions 运行结束后补记。未启动真机验收；远程诊断仍封存；旧版 `pull_logs_multi()` 未修改。

## 18. RDS-C13 Outbox 投递检查点失败与 SQLite 重开恢复（2026-11-30）

- 首轮测试提交 `3fa2b140a7b1319251903796f67cb99284288c58` 使用 MemoryStore 故障注入：接收端已接受 eventId 后，发送端 markDelivered 检查点失败；重建 Coordinator 后重投，接收端返回 DUPLICATE，最终发送端标记 Delivered。Push Run `46380520647`、PR Run `46380531802` 均成功。
- 该首轮测试只证明 Coordinator 在共享内存 Store 状态下的 at-least-once 重试/去重语义，不是持久化或真实进程崩溃恢复。
- 后续新增 `DiagnosticBatchLocalStore` SQLite 适配器测试：发送端已把事件写入 SQLite，接收端已持久化后，注入发送端 markDelivered 检查点异常；关闭并重开 SQLite Outbox，再重试同一 eventId，接收端必须返回 DUPLICATE，最终 Outbox 清空且 Inbox 仍只有一条记录。
- SQLite 重开测试模拟数据库对象/协调器重建，保留真实 SQLite 已提交状态；仍不等同于 OS 强杀进程、设备重启、断电或存储介质故障。
- 代码提交 `3970930642802edfc189bd1c63ed733a6bb86306` 已包含该测试；Android/Robolectric CI 结果待最新提交运行结束后补记。远程 Transport 仍未实现，远程诊断继续封存。
