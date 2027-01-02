# WP4-B P0 故障注入测试计划

日期：2027-01-02  
基线：Integration `d5145909eb55ad805b141eb78713bc8b46446a0c`  
性质：测试实施（Python 首批）；非 runtime 实施授权

## 1. 本轮边界

本工作仅新增自动化测试，不修改 runtime、workflow 或 Production。目标是先验证现有 command lifecycle 的持久化与恢复，不先改变协议。

现有测试目录没有 server2 command queue/feedback 专项测试；Android 有 `ReportResponseContractTest`，但没有通用 command-feedback lifecycle 专项测试。

## 2. 关键协议语义

- Android 同时提交 `command_feedback` 与 `last_executed_cmd_ids`。
- server2 先持久化 report，再处理 feedback DB transaction，再处理 legacy executed IDs。
- `feedback_accepted` 表示有效 feedback 行成功持久化的数量，不表示终态数量或业务成功。
- 普通 action 可由 legacy executed ID 独立移除 pending command；`chat_msg` 还必须等待 shared-ID LAN Outbox ACK 持久化。
- Android `executing` 状态进程中断后，普通 action 转为 `uncertain` 并避免自动重放；这代表结果未知，不代表 failed。
- `accepted` 只表示设备处理入口接受，不代表异步任务最终成功。

## 3. P0-A：feedback 与 executed IDs 组合矩阵

| ID | Feedback | Executed IDs | 预期 |
|---|---|---|---|
| A1 | accepted | 同一 ID | DB 持久化；普通队列只移除一次 |
| A2 | accepted | 无 | feedback 终态可移除普通命令 |
| A3 | 无 | 同一 ID | legacy 兼容路径移除普通命令；不新增 feedback |
| A4 | retry_wait | 无 | feedback 持久化；命令保留 |
| A5 | executing | 同一 ID | feedback 可持久化；legacy ID 仍可独立移除，不能解释为业务成功 |
| A6 | 无效 status | 同一 ID | feedback 忽略；legacy ID 仍按兼容语义执行 |
| A7 | 重复 accepted | 重复 ID | UPSERT 幂等；只移除一次 |
| A8 | accepted 后迟到 executing | 无 | 终态不得回退 |
| A9 | succeeded/failed 后迟到 accepted | 无 | 最终状态不得覆盖 |
| A10 | chat_msg accepted | 同一 ID | 必须先有 shared-ID Outbox ACK，才可移除 HTTP fallback |

## 4. P0-B：持久化故障注入

| ID | 故障点 | 预期 |
|---|---|---|
| B1 | feedback INSERT/UPSERT 抛错 | 不确认 feedback；pending command 保留 |
| B2 | feedback DB commit 失败 | 事务回滚；pending command 保留 |
| B3 | feedback commit 成功、queue persist 失败 | feedback DB 可保留；内存队列恢复旧值；重试后收敛 |
| B4 | legacy executed IDs 的 queue persist 失败 | 内存与磁盘队列保持旧值；重复 ID 可安全重试 |
| B5 | 多命令终态清理中 queue persist 失败 | 不允许内存队列与持久队列分叉 |

重要：feedback DB 与 pending queue 是两个持久化阶段，不是一个跨库原子事务。测试目标是证明 crash/retry 后可收敛，不是假设两个存储同时回滚。

## 5. P0-C：服务端提交后 HTTP 响应丢失

使用可控 socket 替身驱动真实 `handle_client()` 请求处理路径，在服务端发送响应时注入连接断开；该首项不启动真实 TCP listener：

1. 提交含 feedback 与 executed IDs 的 report。
2. 等待 report DB、feedback DB 与队列处理完成。
3. 在发送 HTTP response 前主动断开连接。
4. 客户端重试同一 report。
5. 验证 report queue_id 幂等、feedback UPSERT 无重复逻辑记录、已终结普通命令不会重新执行。
6. 再覆盖 queue cleanup 持久化失败及服务端重启分支。

必须区分“服务端事务已提交”与“客户端收到 HTTP ACK”。响应丢失不撤销服务端提交，也不能让客户端提前删除未确认的本地数据。

## 6. P0-D：Android 进程中断恢复

使用 Robolectric 与同一 SharedPreferences backing store 重建 Service/controller；不用 sleep 模拟时序。

| ID | 崩溃点/持久状态 | 预期 |
|---|---|---|
| D1 | received，尚未 executing | 可重新分发 |
| D2 | executing，尚未 dispatch | 普通命令转 uncertain，不自动重放；chat_msg 可按稳定 Inbox ID 重放 |
| D3 | 副作用触发后、accepted commit 前 | 转 uncertain，防重复；结果未知 |
| D4 | accepted commit 后、executed ID apply 前 | 不重复 dispatch；重建并发送 executed ID |
| D5 | accepted + executed ID 已保存，HTTP response 丢失 | 重发确认，不重放副作用 |
| D6 | retry_wait 已 commit | 后续可重新尝试 |
| D7 | feedback 已发送且 server commit，HTTP response 丢失 | 本地 feedback 保留；重试幂等；确认后回收 |
| D8 | 旧 feedback 发送后，本地同 ID 已更新新状态 | 旧响应不得删除新 status/updated_at |

## 7. 测试落点与隔离要求

- Python：新增 `tests/test_server2_command_feedback_lifecycle.py`，使用 unittest、tempfile、sqlite3、patch 和可控 socket 替身驱动真实 `handle_client()`；server2 模块副本在临时工作目录导入。
- Android：新增 `TrackingServiceCommandFeedbackRecoveryTest.java`，使用 Robolectric 与同一 SharedPreferences backing store，覆盖 executing 重启转 uncertain、accepted 重启恢复 executed ID、retry_wait 可重试、旧 ACK 不删除较新状态。
- Cross-layer：先使用固定 JSON fixture 分层验证，不引入新协议字段。
- server2 的服务启动受 main guard 保护，但模块导入会初始化稳定 peer ID 等全局状态，并存在固定源码目录 SQLite 路径。直接 import 可能污染工作目录；新增测试前必须设计临时隔离副本/子进程或明确隔离 seam。当前不为测试便利修改生产模块。
- 不启动真实 UDP listener、offline detector、后台 report timer；不使用公网服务。

## 8. 顺序、成本与授权

实施顺序：Python 隔离夹具与 A/B、C 已完成并通过 CI；Android D 的首批四项已新增，待 CI 验证；之后再补剩余崩溃窗口与跨层组合验证。若测试失败，先确认是测试夹具、既有契约还是 runtime 缺陷，再提出最小修复。

实际新增：Python 生命周期测试约 234 行（含隔离夹具与 9 项测试）；Android Robolectric 首批约 160 行、4 项测试。后续只按实际缺口扩展，不预先扩大架构。runtime 代码成本目标为 0。收益是覆盖双确认路径、事务/队列失败、response lost 与 crash windows。产品能耗增量为零：不新增 Android polling、timer、常驻线程、wake lock 或 socket。

**最新状态（Build #5083，commit `52d2d9aabd4b1898e1a4cc9ef129fbae4b507fe3`）：Python 818 passed、4 skipped；Android `testDebugUnitTest` 共 800 tests、0 skipped、0 failures、0 errors，P0-D 已覆盖五项（首批四项 + D7）全部通过；Debug 与 slim Release APK 均构建成功。整轮 24 jobs 中 23 success、1 failure：双 AVD UDP smoke 因两个 AVD 获得相同 `wlan0=10.0.2.16`，在拓扑预检阶段失败，不能记作应用层 UDP 失败或通过。Android E4 process/SQLite isolation 与其余 Windows/Linux jobs 成功。runtime 未修改，workflow 未修改，Production runtime 继续冻结。**

## P0-C 首项实施记录

新增 `test_report_commit_and_feedback_survive_lost_http_response_and_retry`。该测试通过可控 socket 替身执行真实 `handle_client()`，在服务端发送成功响应时注入连接断开，然后以相同 `_queue_id` 和 feedback 重试。断言首次处理后反馈已持久化且普通命令已退出队列；重试返回 HTTP 200；reports 中同一 queue_id 仅一行；feedback 记录仍只有一行。它验证服务端提交后响应丢失的幂等收敛，不代表 exactly-once，也不覆盖真实 TCP 栈故障。

## P0-D Android 首批实施记录

新增 `app/src/test/java/com/example/devicefinder/TrackingServiceCommandFeedbackRecoveryTest.java`，只通过 Robolectric、反射调用既有生命周期入口与 SharedPreferences backing store，不修改 `TrackingService.java`。首批覆盖：
- D2：重启后 `executing` 转 `uncertain`，并持久化 executed ID，避免普通副作用命令自动重放。
- D4：重启后 `accepted` 不再分发，并补齐 executed ID。
- D6：`retry_wait` 仍可进入下一次处理；未知测试 action 保持 retry_wait 且不被标记已执行。
- D8：旧 feedback 响应不能清理本地较新 status/updated_at。



## P0-D 首批 CI 验证记录（Build #5082）

- 测试提交：`d64914b8e3b57019495c82541ce3926faf1b484b`；workflow run `53270533259`。
- `build` job `164971087624` success；日志确认 `:app:testDebugUnitTest` 任务执行并成功，随后 `assembleDebug` 与 `assembleRelease -PincludeDiagnostics=false` 均 `BUILD SUCCESSFUL`。Android 单测报告 artifact 已上传（243 个文件）；Debug 与 slim Release APK artifact 已上传。
- P0-D 首批四项随完整 `testDebugUnitTest` 成功：executing→uncertain 重启保护、accepted 重启后不重复分发并补齐 executed ID、retry_wait 保持可重试、旧 receipt 不清除较新 feedback 状态。CI job console 未打印总单测数，故不在此臆报数量；可从上传的 XML 报告核对。
- 全 workflow jobs 均 success；Python 818 passed、4 skipped；Android E4 Debug process/SQLite isolation 与双 AVD UDP topology smoke success。
- **当前状态：P0-A/B/C 与 Android P0-D 首批均通过 CI。** 这只关闭首批测试项，不代表 WP4-B P0-D 全部崩溃窗口完成，也不代表 24 action 的跨通道重放矩阵完成。下一步只补剩余高价值崩溃窗口，不扩大到 runtime 修复，除非测试证明确有缺陷并另行授权。


## P0-D Android D7 与 Build #5083 验证记录

- 测试提交：`52d2d9aabd4b1898e1a4cc9ef129fbae4b507fe3`；workflow run `53273550717`。
- 新增 `feedbackSurvivesRestartAndOnlyExplicitServerReceiptClearsIt`：先持久化一条 accepted feedback，再销毁并重建服务；验证未确认反馈跨重启保留、`feedback_accepted=0` 不清理、`feedback_accepted=1` 只清理本次快照。测试仅调用既有持久化/ACK入口，无真实 HTTP、无命令副作用。
- Android 报告 artifact `android-unit-test-reports` 已下载并核验：117 个 XML suites，合计 800 tests、0 skipped、0 failures、0 errors；`TrackingServiceCommandFeedbackRecoveryTest` 5/5 passed（原四项 + D7）。`:app:testDebugUnitTest`、Debug APK、slim Release APK 均成功。
- Python：818 tests，4 skipped，OK。Android E4 Debug process/SQLite isolation 成功；Windows/Linux 其余验证 jobs 成功。
- **AVD 拓扑阻塞（不得误判）：** `Android E4 dual-AVD direct UDP topology smoke` job failed。其启动的两个独立 API 30 AVD 分别报告 `wlan0=10.0.2.16`，相同地址使 sender/receiver 无法形成可区分的 guest IPv4 拓扑，脚本在拓扑预检处退出，未进入应用层 UDP echo 断言。Netsim 统计显示两个 emulator WIFI device 均注册并有无线帧交换，未见其统计中的 Wi-Fi hostapd/network/client/frame/transmission errors。现有证据更支持本轮 AVD 地址分配/拓扑建立问题，尚不能证明是应用 UDP 缺陷；也不能宣称双 AVD UDP 通过。诊断 artifact：`e4-dual-avd-network-diagnostics`。
- 全 workflow 24 jobs：23 success、1 failure（上述双 AVD job）。Build APK job success。未修改 workflow 来绕过该失败。
- **状态：** Android P0-D 已验证五项；P0-D 其他窗口仍未全部覆盖。P0-A/B/C Python 与已实现的 Android D2/D4/D6/D7/D8测试通过。后续应继续剩余窗口测试，并单独修复/复核双 AVD 测试环境拓扑，不能将其归为代码回归。


## P0-D 剩余窗口复核与新增测试（2027-01-02）

测试提交：`603f1ce740b85bbfd0a6f292377bd7201d0e65c2`。本批只增加两项 Robolectric 测试，不修改 runtime。

- **D1（received 后重启）：新增覆盖。** `receivedCommandAfterServiceRestartRemainsEligibleForDispatch` 重建 Service 后再次处理同一 pending command，使用明确不支持的测试 action 作为无副作用探针，断言它未被当成终态/已执行而跳过，并确实走到 dispatch attempt（结果为 `retry_wait`，executed ID 不增加）。这验证“允许重试分发”的门控，不声称真实业务 action 成功。
- **D3（副作用触发后、accepted commit 前）：不另造重复测试。** 现有执行顺序是先持久化 `executing`，再调用 dispatch，随后才写 `accepted`。因此该崩溃窗口重启后可观察到的持久状态与 D2 同为 `executing`；当前恢复策略对普通副作用命令统一转 `uncertain` 并禁止自动重放。既有 `executingCommandAfterServiceRestartBecomesUncertainWithoutReplay` 覆盖这一状态保护。测试夹具无法安全证明“副作用确已发生”，也不应为此启动真实 alarm/companion 等副作用；D3 的业务副作用发生事实仍属不可由当前测试证明的部分。
- **D5（accepted + executed ID 已保存、HTTP response 丢失）：新增组合覆盖。** `acceptedCommandWithPersistedExecutedIdSurvivesLostResponseWithoutRedispatch` 在同一持久化 backing store 中预置 accepted feedback 与 executed ID，重建 Service 并重收相同 pending command，断言状态与 executed ID 均保留。它补足此前 D4 测试“accepted 已保存但 legacy executed ID 缺失、重启后补齐”的另一侧组合。HTTP 响应丢失本身由服务端 P0-C 和本地反馈 D7 分别覆盖，不将本测试描述为真实网络故障注入。

**当前 Android P0-D 覆盖矩阵：** D1、D2、D4、D5、D6、D7、D8 有自动化测试；D3 的恢复判定与 D2 同状态、由 D2 测试覆盖其 no-replay 状态保护，但“副作用确已触发”不可由当前无副作用夹具证明。新增两项尚待 CI 验证。WP4-B 仍未闭合，尤其不代表 24 类 action 的副作用语义或 exactly-once 已验证。


## P0-D D1/D5 与 Build #5084 最终验证记录

- 测试提交 `603f1ce740b85bbfd0a6f292377bd7201d0e65c2`；workflow run `53274677606`（Build #5084）。
- 首次 Android build 执行 802 tests，只有既有 `FileLoggerTest.pendingQueueAlsoEnforcesEstimatedRetainedMemoryLimit` 在第 246 行失败；D1/D5 Recovery 测试未失败。仅重跑失败的 Android build job `164985353699`，未改源码、测试或 workflow。
- 重跑结果：`:app:testDebugUnitTest` success；Debug APK 与 `-PincludeDiagnostics=false` slim Release APK 均 `BUILD SUCCESSFUL`。测试报告 artifact `18456203258`，APK artifact `18457290068`。
- D1 `receivedCommandAfterServiceRestartRemainsEligibleForDispatch` 与 D5 `acceptedCommandWithPersistedExecutedIdSurvivesLostResponseWithoutRedispatch` 均在最终成功的 Android 单测任务中通过。D1 是无副作用 dispatch 门控探针；D5 是已持久化 accepted + executed ID 的重启/重收组合，不代表真实 HTTP 丢包注入。
- 重跑后 Build #5084 所有 jobs success。双 AVD direct UDP topology smoke 本轮 success；Android E4 Debug process/SQLite isolation success；Python 与 Windows/Linux 验证 jobs success。前次 AVD 相同 wlan0 地址问题本轮未复现，不修改 workflow，也不宣称已查明其根因。
- 首次 FileLogger 单项失败在重跑中未复现，保留为一次未定因的测试波动/隔离风险；不声称产品代码已修复，也不放宽该断言。
- **状态：**P0-D D1/D2/D4/D5/D6/D7/D8 有自动化测试，D3 的恢复状态保护由 D2 覆盖；D3 实际副作用发生仍不可由当前安全夹具证明。P0-D 当前自动化范围通过 Build #5084。WP4-B 整体仍未闭合。
