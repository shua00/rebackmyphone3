# 阶段一跨批次语义复核与后续验收顺序（2026-12-25）

> 文档性质：阶段一复核报告与六阶段执行门禁记录。  
> 权威分支：`feature/lan-p2p-v2-only`。本报告记录审查证据及其边界，不代表生产运行时代码已改变。  
> 本次权威文档基线：生产 HEAD `3205a83de902ab0bf7557f849cadd7a0600f8651`。  
> 范围：只读源码/测试/CI/AVD/PR 元数据审查；不修改 runtime、tests、workflow、schema，不安装 APK、不部署、不运行真机验收。

## 1. 阶段一复核结论：四项跨批次语义审查

审查对象为长期集成分支 `integration/device-finder-mainline`，精确 SHA `6866d54bf82490a9494e544d69c2b49ee6408b52`。该结论不自动代表生产分支的代码或运行时状态。

| 审查项 | 复核结论 | 已核实语义 | 限制/未覆盖边界 |
|---|---|---|---|
| A — 目标准入、最终发送门、Path A→B fallback | `REVIEW_B_PASSED_WITH_LIMITATIONS` | `LanChatTargetBuildAdmission` 仅是预构建资源优化；发送授权仍由事务性 attempt、目标级 dispatch coordinator、ACK 检查、Path Gate、RouteBinding 与 Listener Lease/generation 最终校验控制。集成测试覆盖真实 Path A 发送失败后进入既有 Path B fallback 链。 | 极端 RouteBinding 变化组合仍有证据边界；预准入不得替代最终发送门。 |
| B — 事件驱动 wake planner/timer/retry/backoff | `REVIEW_B_PASSED_WITH_LIMITATIONS` | Peer probe 与 Outbox retry deadline 合并到 earliest wake；generation token 阻止 stale callback；共享单一 Outbox timer；single-flight coalescing；reservation 在队列拒绝/任务提前退出时回滚。 | Outbox scheduler 与 Handler 同时拒绝时，本次唤醒会清除 pending 标记；后续恢复依赖新事件。未证明资源同时不可用后仍能自主恢复，不应因此增加轮询器或重复 scheduler。 |
| C — 分片窗口、ACK continuation、最终 ACK | `REVIEW_PASSED` | `LanChatFragmentPayloadCache` 缓存 message-level PreparedMessage；窗口构建最多 8 个缺失分片；生产 Service loopback 测试覆盖 Path A→B、持久 ACK bitmap、窗口推进、completion probe、Inbox commit、final ACK 丢失重放及 Outbox terminal。ACK 在 Lease revoke 前捕获与 revoke 后禁止旧 context 继续授权也有独立测试。 | 这是精确集成 SHA 上的 CI/loopback/Service 证据，不是现场 RF、多接口或 OEM 行为验收。 |
| D — FileLogger 单 writer/批量写入 | `REVIEW_B_PASSED_WITH_LIMITATIONS` | 正常路径采用单一 writer executor、有限队列、批量 drain、单次打开/flush；正常异步顺序和轮转策略有测试。 | 写入/轮转失败时 batch 可能丢失；scheduler 拒绝后队列可能等待后续 log；没有显式 shutdown flush 保证。该实现是 best-effort diagnostic logging，不应误称为持久化日志队列。 |

**阶段一总判定：** `REVIEW_B_PASSED_WITH_LIMITATIONS`。A/B/D 保留明确异常资源边界；C 的 Service 长消息闭环通过。该判定只表示四项语义复核完成，不表示所有故障组合均已覆盖，不表示生产同步或设备验收完成。

### 1.1 CI 绑定证据

- Workflow：Build APK，Run #4630 / Run ID `51744126132`。
- Branch：`integration/device-finder-mainline`。
- Tested SHA：`6866d54bf82490a9494e544d69c2b49ee6408b52`，与该轮集成 HEAD 精确一致。
- 结果：completed / success，10/10 Jobs success。
- Android 单测与 Debug/diagnostic slim Release 构建成功；双 AVD direct UDP topology smoke 成功；Android E4 process/SQLite isolation Job 成功。
- 日志包含 `TrackingServiceLanFallbackIntegrationTest.longOutboxDeliveryAdvancesWindowsProbesCompletionAndPersistsFinalAck` 执行记录。
- Artifact 元数据：unit test reports `17831308877`；E4 process isolation reports `17832677117`；dual-AVD diagnostics `17831878810`；APK artifacts `17832865145`。
- 测试报告 ZIP 曾下载，但本轮未成功解析 XML；因此本报告不声称已获得完整测试方法清单或逐项 XML 统计。CI Job success 与目标专项断言证据分别记录，不混为一谈。

## 2. #4029 原始问题 Test Escape Review

**状态：** `P0_EVIDENCE_GATE_HELD / TEST_ESCAPE_REVIEW_NOT_CLOSED`。

当前可确认：
- #4029 对应原始 field issue `PHONE-ISSUE-0001`，台账要求将原始现场问题、安装版本身份、复现步骤、message/peer 标识和完整日志关联。
- 既有 CI/候选测试可作为逃逸审查对象，但不能替代原始现场证据，也不能凭 CI 绿灯推断现场问题已修复。
- 真正完成 Test Escape Review 必须回答预期检测点、实际逃逸原因、缺失场景保真度、最小确定性复现、known-bad/fault-injection red proof、corrected-behavior green proof、强制 CI gate 及剩余 field-only 风险。

仍缺：
- 原始现场日志与完整异常/消息链；
- 精确复现步骤和稳定失败签名；
- 现场安装 APK SHA-256 与对应代码/构建身份；
- 可把原始失败映射到具体测试调用链的证据。

因此不得把本节标记为 Escape Review complete，不得解除 P0。下一步仅对照原始 #4029 资料逐条映射现有测试；无法复现的部分必须登记为设备特有边界及最强可用代理测试，不能静默豁免。

## 3. Rescue2 ValueError 诊断闭环与真实分片复现

**状态：** `NOT_CLOSED / RAW_DATAGRAM_REPRODUCTION_PENDING`。

当前已知边界：
- 历史审计已指出 Android 分片尺寸与 Python 标准分片上限对齐；896-byte 总数据报边界不能仅凭 `decode_packet()` 1200-byte 上限或 `recvfrom(4096)` 解释。
- Python `fragment_data` 的 400 字符上限不能单独解释标准 300-byte raw fragment 的失败。
- ValueError 仍可能来自 JSON/schema/auth/fragment assembly 等校验；没有原始 datagram、完整 ValueError 文本/traceback、fragment index 与 reason code 的一一关联时，根因必须保持 UNKNOWN。
- Android 侧分片成功、候选 loopback 成功或 CI 全绿，都不能代替真实 Android→Rescue2 的原始失败数据报复现。

关闭条件：
1. 固化失败现场的原始 UDP datagram（字节级）、长度、接收端口/接口、时间戳与 SHA-256；
2. 固化完整 traceback、解析阶段、message_id、fragment index/count、peer/endpoint（脱敏）及 reason code；
3. 用原始 datagram 在隔离 harness 中复现同一 ValueError，证明 known-bad red；
4. 对最小修正验证 corrected green，并验证短消息、标准分片、边界分片、乱序/重复/丢片和认证失败；
5. 将真实分片路径与 Service/receiver process boundary 绑定到精确 commit、CI 和 artifact。

在上述证据形成前，不登记根因、不宣称诊断闭环完成，也不修改 Rescue2 runtime。

## 4. CI / 双（多）AVD 综合验收复核

**当前结论：** `INTEGRATION_CI_AND_API30_DUAL_AVD_EVIDENCE_PRESENT / MATRIX_NOT_FULLY_CLOSED`。

- #4630 在精确 integration SHA `6866d54bf82490a9494e544d69c2b49ee6408b52` 10/10 Jobs success。
- 双 AVD direct bidirectional UDP topology smoke 成功；Android E4 process/SQLite isolation Job 成功。
- B3.1 长消息 Service loopback 与 ACK/final completion/Inbox 持久化有生产调用链测试执行证据。
- 本次审查不把 topology smoke 等同于完整业务发现闭环，也不把固定 Wi-Fi/API30 证据扩展到 VPN、移动网络、Hotspot/STA+AP、活动网络切换、OEM 网络栈或真实 RF。
- 单 AVD/双 AVD 既有报告 ZIP 未完成 XML 解析；完整测试方法/每个 case 的执行计数仍需以可读报告复核。

后续综合矩阵至少分别记录：CI deterministic fault injection、单 AVD 多进程/SQLite、双 AVD 真实 Service UDP/ACK、三节点或多 AVD 场景、网络状态矩阵、进程重启恢复、Listener/Lease revoke race。每一项绑定 tested SHA、实际测试名、passed/failed/skipped、Run/Job、artifact 和边界。

## 5. 真机验收

**状态：** `NOT_STARTED_FOR_THIS_SEQUENCE / #4029_P0_GATE_HELD`。

真机验收暂不启动。启动前必须完成 #4029 Test Escape Review 的证据门槛、Rescue2 原始分片复现/诊断闭环、对应 CI/AVD 综合验收，并明确具体设备、拓扑、安装 APK SHA-256、测试步骤、原始日志位置和回滚边界。真机验收结果必须逐轮追加到 `PHONE_FIELD_TEST_LEDGER.md`，不能由 CI/AVD 成功替代。

## 6. PR #19 审计报告下一批任务

PR #19 仍为 Draft/Open/Unmerged；不整包合并。按审计报告给出的顺序执行：

1. POSIX：`server2` shutdown、端口释放与 SQLite 完整性；
2. Windows：`server2` 原生进程关闭、Peer 握手与 UDP socket 释放；
3. Windows：UDP Listener / ICMP reset 与端口隔离契约。

当前阻塞：此前尝试读取 POSIX 候选测试文件返回 404，未取得原始文件内容；尚未确认其准确仓库、分支和路径。因此第一项尚未开始语义审查。先确认 PR #19 head repo/ref/tree 中真实存在的文件，再逐项审查已有测试，不重复建设已存在的 process harness。若文件不存在或路径不符，记录证据并查找审计报告中的准确候选路径，不猜测、不改文件。

## 7. 本轮授权与副作用边界

- 本次只更新生产权威 Markdown；没有生产 runtime、测试、workflow、schema 或 build 配置修改。
- 没有合并 PR、cherry-pick、改变 PR 状态、创建/删除分支、触发 CI、安装 APK、部署服务或操作真实设备。
- 集成分支 #4630 与生产权威分支的文档记录必须保持证据隔离。
- Stage-0 仍按既有总控状态独立判定；本报告不宣称 Stage-0 Exit。
