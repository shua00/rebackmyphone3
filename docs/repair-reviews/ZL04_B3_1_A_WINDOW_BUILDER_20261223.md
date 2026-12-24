# ZL-04 B3.1-A：独立 Fragment Window Builder 实现与验证（2026-12-23）

## 1. 结论

**B3.1-A 完成：独立按需窗口构建器 + 8 个单元测试，最终 CI Run #4343 8/8 成功。**

本批仅在候选分支增加独立构建器和测试，没有接入 TrackingService；没有改发送调度、ACK 持久化、Path fallback、wire schema、数据库或生产分支运行时代码。

## 2. 基线与提交

- 仓库：`shua00/rebackmyphone3`
- 复用候选分支：`test/zl04-target-admission-20261223`
- B3.1-A 基线：`c43d193b634794f2388739be128c7a3ff96a2cec`
- 最终候选 HEAD：`576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`
- 4 个顺序提交；相对基线 4 commits ahead / 0 behind。
- 变更 2 个文件，+428/-0：
  - `app/src/main/java/com/example/devicefinder/LanChatFragmentWindowBuilder.java`：+203
  - `app/src/test/java/com/example/devicefinder/LanChatFragmentWindowBuilderTest.java`：+225

没有创建新分支或 PR。

## 3. 实现

新建 package-private `LanChatFragmentWindowBuilder`，与 TrackingService / Store / Route / Lease 解耦，暂不保留 packet bytes：

- `buildInitialWindow()`：首窗只编码最多 8 个 fragment；用于后续初始单播/广播接入。
- `buildAckWindow()`：验证 bitmap 长度/字符，要求 windowStart 与 firstMissing 一致且 8 对齐；仅编码当前窗口中 bitmap=0 的片段，已 ACK 片段不创建 JSON、不计算 HMAC。
- `buildCompletionProbe()`：要求 bitmap 全 1，只编码最后一片；不把 fragment ACK 等同于 final chat.ack。
- 通过现有 `LanP2pProtocol.create()` + `LanP2pProtocol.encode()` 生成 target-specific authenticated packet；不跨 peer 复用编码结果。
- `PacketEncoder` 是 package-private 测试 seam；测试计数包装器实际委托给真实 `LanP2pProtocol.encode()`，不是模拟计数。
- Window list 不可变；packet bytes 通过 defensive copy 暴露；每个 encoded packet 限制在 `MAX_DATAGRAM_BYTES` 内。
- 不新增 cache、线程、timer、polling、扫描、依赖或生产日志。

## 4. 测试

新增 8 个测试：

1. 378-fragment 首窗只执行 8 次真实 authenticated encode，并 decode 验证 packet type、target、index、count、digest 和 MTU。
2. ACK 窗口跳过已 ACK index，只编码缺失片段。
3. bitmap 推进到后续窗口，只编码该窗口缺失片段。
4. 全 ACK 后 completion probe 只编码最后一片。
5. 不同 peer 的同一消息生成不同 target-specific bytes，decode 得到各自 target ID。
6. wildcard 广播首窗仅 8 片，target ID 为 `*`。
7. bitmap 长度、字符、窗口边界、firstMissing 和 completion 条件不合法时，在 encoder 调用前拒绝。
8. 超过 UDP datagram 限制时拒绝；返回 packet bytes 和窗口 list 不可被外部修改。

测试使用 Robolectric SDK 34，因为 `LanP2pFragments.prepare()` 使用 Android `Base64` API。

## 5. CI 完整记录

| Run | SHA | 结果 | 说明 |
|---|---|---|---|
| #4340 / 51326813612 | `f6e32de06391d6f7e06667362c9b1a4e690732ed` | 8/8 success | 仅构建器代码提交；测试文件尚未加入，不作为 B3.1-A 最终验收 |
| #4341 / 51326892845 | `6de27d12d34018edb9bb437efb578c5513c87ffd` | failure | 新测试方法名以数字开头，Java 编译失败；已改为合法标识符 |
| #4342 / 51327430458 | `dd6d83835b1d63d4a875d952e9dc1e7040063be1` | failure | 测试未启用 Robolectric runner，Android Base64 API 在本地 JVM 测试环境抛 RuntimeException；已加 `@RunWith(RobolectricTestRunner.class)` / `@Config(sdk=34)` |
| **#4343 / 51328019313** | `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c` | **8/8 success** | **最终验收 run；所有 job 终态 success** |

Run #4343 所有 8 个 jobs 均成功：detect-android-changes、Python、Rescue2 Windows/Ubuntu、Windows socket binding、three-node simulator Windows/Ubuntu、Android build。

Android build step 成功完成：
- `testDebugUnitTest`
- `assembleDebug`
- `assembleRelease -PincludeDiagnostics=false`

Artifact：`app-diagnostic-and-slim-apks`，ID `17660417394`，849,872 bytes。仅生成构建产物，未安装或部署。

## 6. 变更范围与成本

- 运行时代码：只增加独立 builder 类，没有修改既有生产调用链；当前尚无 TrackingService caller。
- 测试：新增 8 个场景。
- 代码量：+428 行；没有删除或重写既有实现。
- 依赖 / schema / DB：0 变化。
- 生产分支：本批没有修改。

两次失败均已定位、修正并由最终 SHA 的完整 CI 覆盖；不能将前两次失败隐藏为“重跑成功”。

## 7. 尚未证明 / 下一批门槛

B3.1-A 只证明纯 builder 的按需构建能力，不证明线上发送链已经使用它。以下仍未完成：

- 首次固定目标单播与 admitted-target admission 的接入。
- 首次 wildcard 广播只构建 8 片的接入。
- ACK continuation 改为读取 bitmap 后只构建当前窗口。
- 窗口构建在对应 endpoint `markAttempt()` 前执行的 Service 级证据。
- Path A→B fallback、ACK race、RouteBinding / Listener Lease / generation gate。
- 长消息 fragment ACK durable bitmap → final chat.ack → Outbox terminal 的完整 E2E。
- 真实设备 E4/E5。

因此本批不能关闭 #4029，也不能宣称长消息消息可靠性问题已经修复。

## 8. 状态

`B3_1_A_BUILDER_IMPLEMENTED / 8_UNIT_SCENARIOS_PASS / CI_4343_8_OF_8 / CANDIDATE_ONLY / NOT_SERVICE_INTEGRATED / NOT_MERGED / NOT_INSTALLED`

建议下一批 B3.1-B：接入初始单播、wildcard 首窗广播和 ACK continuation；继续复用当前候选分支，并在最终 dispatch gate 与 markAttempt 顺序上增加 Service 级测试。
