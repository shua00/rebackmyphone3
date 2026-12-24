# ZL-04 B3.1-B：Service Fragment Window 接入与 CI 验收（2026-12-23）

## 1. 结论

**B3.1-B 完成：独立窗口构建器已接入 TrackingService 的固定目标单播、wildcard 首窗广播和 ACK continuation。最终完整 CI Run #4353 对最终候选 SHA 8/8 成功。**

本批只修改候选分支；未合并、未安装、未部署。方案 B 已从独立 helper 进入真实 Service 调用链，但还没有完成 Path A→B 故障注入 E2E、完整 final chat.ack / Outbox terminal E2E 或设备 E4/E5。

## 2. 基线与候选

- 仓库：`shua00/rebackmyphone3`
- 复用候选分支：`test/zl04-target-admission-20261223`
- B3.1-B 基线（B3.1-A final）：`576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`
- 最终候选 HEAD / CI tested SHA：`a3eaf687fe320969a0d95cdeb0203fb876f97acf`
- 相对基线：10 commits ahead / 0 behind（逐文件提交，不代表 10 个独立功能批次）。
- 4 files changed，+197/-139（net +58）：
  - `LanChatFragmentWindowBuilder.java`：+8/-4
  - `TrackingService.java`：+123/-123
  - `LanChatFragmentWindowBuilderTest.java`：+19
  - `tests/test_lan_p2p_core.py`：+47/-12

未创建新分支、未创建 PR。

## 3. Service 接入内容

### 3.1 固定目标单播

- `transmitLocalUdpMessage()` 先读取稳定消息时间、当前已准入目标与路径快照。
- 仅对 route / ACK / retry admission 通过的目标调用 `buildAuthenticatedLanChatFragmentWindow()`。
- helper 初始化/读取目标持久 ACK bitmap，再调用 builder：
  - 有缺片：从包含 firstMissing 的 8 片对齐窗口构建，只为 bitmap=0 的分片做 JSON/HMAC。
  - bitmap 全 1：只构建最后一片 completion probe。
- 窗口构建和进度读取均在 `lanChatTransmitLock.lock()` 之前、目标 `markAttempt()` 之前。
- 实际发送仍由原来的 `store.markAttempt()` 与 `dispatchLanChatTargetPacket()` 负责最终目标预算、ACK recheck、RouteBinding、Socket/Listener Lease、generation 与 dispatch gate。
- 不再为每个目标创建全量 `List<byte[]>` authenticated fragment packet。

### 3.2 wildcard 首窗广播

- 无固定目标且 discovery window 仍开放时，只调用 `buildInitialWindow()` 构建 wildcard `target_peer_id="*"` 的首 8 片。
- 广播循环只发送 `Window.fragments` 中实际编码的包，不再先构建全消息 N 片再截取前 8 片。
- 原 discovery window、fragment ACK 临时 target admission 和后续定向 continuation 语义不变。

### 3.3 ACK continuation

- 收到经现有 RouteBinding / endpoint 规则接受的 fragment ACK 后，continuation 读取 durable bitmap。
- 只构建当前 8 片对齐窗口内仍缺失的片段；不再先生成整个消息的 packet list。
- 当 bitmap 全 1 时只构建最后一片 completion probe；fragment ACK 仍不等同于最终 delivery ACK。
- continuation 仍运行在既有 fragment-send executor，不取 `lanChatTransmitLock`，不调用 whole-message `markAttempt()`，不新增 worker/timer/polling。

### 3.4 Primary failure / fallback payload 形态

- primary failure handler 与 fallback dispatch 改为接收不可变 `Window`，复用同一 target-specific encoded window。
- fallback 重新读取当前 bitmap，只发送窗口中仍未 ACK 的 encoded fragment；原 fallback RouteBinding、Listener Lease、generation、distinct endpoint attempt 和最终 dispatch gate 保留。
- 本批只完成 fallback 与新 payload 形态的兼容，不宣称 Path A→B 故障注入 E2E 已验收；该项留在 B3.1-C。

## 4. 窗口边界修正

B3.1-A 的 builder 曾要求 `windowStart == firstMissing`。这对窗口中间出现第一个缺片的情况不正确：例如当前 8 片窗口中 index 0–2 已 ACK、index 3 首次缺失，窗口起点仍必须为 0，而不是 3。

本批修正为：
- `windowStart = floor(firstMissing / 8) * 8`
- builder 验证传入起点是包含 firstMissing 的对齐窗口。
- bitmap=1 的项不创建 JSON/HMAC；只编码窗口中 bitmap=0 的项。
- `Window.totalFragmentCount` 保存全消息分片总数，避免把本次最多 8 个 encoded entries 的数量误当成 bitmap 长度。

新增单测覆盖上述 partial-window case（index 0–2 ACK，3–7 missing，只执行 5 次真实 protocol encode）。

## 5. 测试与质量门禁

### Android 单测

`LanChatFragmentWindowBuilderTest` 从 8 个增加到 9 个场景，新增 partial ACK aligned-window 测试。既有测试继续验证真实 Protocol encode 次数、ACK skip、窗口推进、completion probe、peer HMAC isolation、wildcard、bitmap bounds、MTU 和 defensive-copy。

### Python / 静态 Service contract

更新现有 source-contract tests，检查：
- 固定目标窗口构建在 FIFO transmit lock 和 `markAttempt()` 之前；
- wildcard broadcast 使用 builder initial window；
- ACK continuation 调用 ACK bitmap window / completion probe builder；
- Service 不再保留全量 authenticated fragment packet builder；
- internal send / fallback 使用 Window.totalFragmentCount、encoded entries 和原 target dispatch gate。

## 6. CI 全部历史

| Run | 最终状态 | 说明 |
|---|---|---|
| #4344 / 51331443538 | success | builder 对齐窗口边界修正提交 |
| #4345 / 51331480572 | success | partial ACK 单测提交 |
| #4346–#4351 | failure | Service 逐步迁移期间，Python source-contract 仍引用旧全量 packet list / 旧窗口边界 / 旧 helper 签名；按实际新调用链逐项更新。Python job 失败使依赖它的 Android build 跳过；不是 Android 编译结果 |
| #4352 / 51332251233 | success | Python 618 tests、1 skipped，其他平台 job 通过；Android build 因该提交只改 Python 测试、路径过滤器判定无 Android 输入而跳过，非完整验收 |
| **#4353 / 51332574683** | **8/8 success** | **最终验收 run，tested SHA 精确等于候选 HEAD** |

Run #4353：
- Python：618 tests，1 skipped，0 failures。
- Windows socket binding：success。
- Rescue2 diagnostic reference model：Windows + Ubuntu success。
- Three-node simulator：Windows + Ubuntu success。
- Android build：success。
  - `testDebugUnitTest`：success
  - `assembleDebug`：success
  - `assembleRelease -PincludeDiagnostics=false`：success
- Artifact：`app-diagnostic-and-slim-apks`，ID `17663335149`，850,204 bytes。仅生成，未安装。

#4346–#4351 的失败没有隐藏：均为迁移过程中的旧 source-contract 断言未同步；#4352 的 Android build skip 也单独记录。最终 #4353 在 Android 源文件变更触发下完成全量 8/8。

## 7. 资源与代码成本评估

- Service 变化 +123/-123：主要是把全量 packet list 表达替换为 Window entries，不是新增第二套发送链。
- Builder +8/-4：增加全消息 fragment count 并允许 firstMissing 位于对齐窗口内部。
- Java tests +19；Python contract tests +47/-12。
- 相对 B3.1-A 总体 +197/-139，net +58。
- 不新增第三方依赖、线程、timer、polling、扫描、DB schema 或 wire schema。
- 复用既有 message-scoped PreparedMessage cache；target-specific JSON/HMAC bytes 仅按当前窗口生成，不跨 peer 复用。

## 8. 未完成 / 不得过度声明

- Path A 实际发送失败 → `handleLanChatPrimaryDispatchFailure()` → 已验证 Path B 的真实 fault-injection E2E。
- ACK race 下的 RouteBinding / Listener Lease / generation / final dispatch gate 端到端回归。
- fragment bitmap durable completion → completion probe → Inbox commit → final `chat.ack` → Outbox terminal state 的完整 E2E。
- 多目标 mixed outcome（已 ACK / backoff / no-route）下无重复发送与终态核对。
- 真实设备 E4/E5，长消息多 peer、网络切换、进程重启和能耗/CPU 测量。

因此 B3.1-B 不关闭 #4029，也不等同于现场消息可靠性问题已完全修复。

## 9. 状态

`B3_1_B_SERVICE_INTEGRATED / 9_BUILDER_UNIT_SCENARIOS / CI_4353_8_OF_8 / CANDIDATE_ONLY / NOT_MERGED / NOT_INSTALLED / E4_E5_PENDING`

建议下一批 B3.1-C：真实 Path A→B 故障注入、mixed-target outcome、ACK race 和 final ACK / Outbox terminal E2E；仍复用当前候选分支，不新建分支。
