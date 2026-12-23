# ZL-04 B3.1-C：Path A→Path B 与长消息最终 ACK / Outbox 闭环（2026-12-24）

## 1. 验收对象与边界

- 项目：Device Finder；候选仓库 shua00/rebackmyphone3。
- 候选分支：test/zl04-target-admission-20261223。
- B3.1-B 基线：a3eaf687fe320969a0d95cdeb0203fb876f97acf。
- 最终候选 / CI tested SHA：dfd5f6a4bde551a13501f26799266277e4870f7a。
- 最终 CI：Run #4412 / ID 51405532882，8/8 jobs success。
- 本报告只登记候选验证证据；不将候选 runtime/test 代码合入生产分支，不创建 PR，不安装或部署 APK。
- 本次生产分支变更仅为本报告及三份权威文档的 docs-only 同步。

## 2. B3.1-C 实施与验证内容

### 2.1 Path A→Path B

1. 长消息初始窗口：通过真实 sendLocalUdpMessage() Outbox 入口，注入 Path A UDP send failure；验证 Path B 实际收到当前 bounded window，而非全部 9 片。
2. ACK continuation：先经真实 Path A UDP socket 输入 8 个已认证 fragment ACK，使 durable bitmap 到达 111111110；下一窗口 fragment 8 在 Path A 发送失败后转 Path B。
3. continuation 两条路径捕获的 fragment 8 datagram bytes 完全相同（byte-for-byte）；continuation 不另起 retry epoch，attemptCount 保持本次 Path A/B 尝试预算；UDP send 本身不等于最终 delivered。
4. mixed-target 集成回归保持 recipient snapshot 独立：已 ACK 目标不重发，backoff/offline 目标不被错误激活，只有可用目标走 Path B；没有将 UDP send 误记为 durable ACK 或 terminal。

### 2.2 长消息完整链路

- 2700-byte / 9-fragment 消息从真实 Service Outbox send 入口开始。
- Path A 失败，Path B 发送首个 8-fragment window。
- 接收侧每个 fragment 通过真实 UDP receive / Service handler / fragment coordinator，只有 durable fragment ACK 才推进发送侧 bitmap。
- ACK continuation 发送最后一片；接收端完成重组与 SHA-256 校验并提交 Inbox。
- 测试有意丢弃第一次最终 chat.ack；发送端发出 completion probe，probe 再经 Path B UDP 进入接收 Service。
- 接收端识别已持久化 Inbox 并重发最终 ACK；测试核对 Inbox 正文、时间戳和 fragment-session 清理。
- 模拟 peer 将最终 authenticated chat.ack 经 Path A UDP ingress 送回发送 Service；Outbox target 只有在该 ACK 被验证和持久化后才进入 acked，单目标 Outbox 才 terminal。
- 该闭环是 CI loopback / Robolectric + UDP socket 集成证据，不是真机 E4/E5 证据。

### 2.3 旧 Inbox 时间戳向后兼容

发现旧版本 Inbox 的 created_at_ms 可能是本地接收时间，而新协议 completion probe 携带发送端原始创建时间。若将两者继续相等比较，升级前已提交但最终 ACK 丢失的消息可能无法恢复 ACK。

本次只调整“已存在 Inbox”识别：
- 身份由 receiver scope + authenticated sender peer ID + message ID 绑定；
- 正文必须同时匹配 UTF-8 byte length 与 SHA-256；
- 旧 Inbox 的本地 created_at_ms 不再作为重放拒绝条件；
- 已存在 Inbox 命中时不重新创建 fragment session / Inbox row；
- 未完成 fragment session 仍严格比较 created_at_ms、fragment count、total bytes 和 SHA-256。

新增回归测试覆盖：旧 Inbox 时间戳不同但正文相同允许识别为 delivered；正文冲突仍拒绝；未完成 session 时间戳不同仍拒绝。

## 3. RouteBinding / Listener Lease / ACK race 证据

复核现有测试并纳入本批验收范围：
- ACK receipt 绑定 message ID、peer ID、source address/port、ACK kind/index 与当前 dispatch context / Listener Lease generation。
- 错误 message、peer、endpoint、port 或替换后的 Lease 不得复用旧 receipt。
- Listener Lease 已撤销后不能新 capture；Path retirement 在 Path Write Gate 竞争中先获胜时，排队中的 receipt capture 必须失败。
- ACK 在当前 Lease 下 capture 后允许完成其受限 durable mutation，但不能授权后续 continuation；Lease revoke 后新到 ACK 不得持久化。
- target dispatch gate 串行化同一目标的 ACK 与下一次 datagram dispatch；不同目标可并发；异常退出后 gate entry 回收。

上述竞态由 receipt/gate/UDP integration tests 分层验证；没有声称在真机网络切换压力下完成竞态验收。

## 4. 代码成本

相对 B3.1-B 基线 a3eaf687... 至最终候选 dfd5f6a4...：
- 7 files，合计 +1001 / -44。
- runtime：TrackingService.java +96/-12；LanChatStore.java +24/-3；合计 +120/-15。
- tests/contracts：4 个 Java 测试文件与 1 个 Python contract 文件，合计 +881/-29。
- 主要测试成本集中在真实 Service/UDP fallback 与长消息闭环（TrackingServiceLanFallbackIntegrationTest.java +677/-15）；另有 authenticated ACK ingress、lifecycle seam、旧 Inbox timestamp/session strictness 测试。
- 这是一批有明确协议边界与回归证据的候选改动；不能把测试行数等同于生产复杂度，也不能因测试较多而忽略对 runtime +120/-15 的审查。

## 5. CI 证据与失败历史

### 最终成功

- Run #4411 / ID 51367660005 / SHA 4af557003a023a4d1cb83e9653ac901c31acf6c4：8/8 jobs success；这是旧 Inbox 时间戳兼容修复前的中间全绿。
- Run #4412 / ID 51405532882 / SHA dfd5f6a4bde551a13501f26799266277e4870f7a：最终精确 SHA，8/8 jobs success；Python 618 tests / 1 skipped；Android testDebugUnitTest、Debug APK、Slim Release APK 均成功。
- Artifact 17693916372，852,536 bytes；仅 CI 生成并上传，未安装/部署。

### 失败必须保留

| Run | 失败点 | 修正 / 结论 |
|---|---|---|
| #4401–#4403 | ACK 身份字段、source endpoint 绑定及 completion probe 后仍错误等待普通 fragment ACK；Android 581 项中曾有 1 项失败 | 修正 sender 字段、Path A/B endpoint fixture 与完成探测期望；完整失败日志保留在 Actions |
| #4404 | 长消息集成断言及 mixed-target UDP timeout | 后续分离诊断并修正测试收包/ACK 流程；不作为最终验收 |
| #4405–#4407 | Python 静态契约仍按旧 persistIncomingLanChat seam / 旧方法签名断言 | 同步 contract 到长消息专用持久化入口及 package-private seam |
| #4408 | 中间候选全绿 | 被后续测试修正提交 supersede，不作为最终 SHA |
| #4409 | 长消息测试把 UI undisplayed projection 当成 Inbox commit 证据；生命周期测试未覆盖 long-message persistence blocking seam | 改为直接查询 durable Inbox 表；让长消息持久化入口复用可阻塞的 lifecycle test seam |
| #4410 | Python contract 仍查找旧 private method signature | 更新为 package-private 方法签名 |
| #4411 | 全绿，但尚未覆盖旧 Inbox local timestamp 与新 sender timestamp 不同的升级场景 | 后续追加兼容修复，不以 #4411 作为最终验收 |
| #4412 | 最终候选 8/8 jobs success | 唯一最终验收 Run |

早期 #4401–#4403 与中间失败不是“无效轮询”：每次失败均用于定位协议字段、端点身份、完成探测状态机或测试契约问题；但只有 #4412 可作为本批最终 CI 通过证据。

## 6. 验收结论与未关闭事项

状态：B3_1_C_CANDIDATE_COMPLETE / CI_4412_8_OF_8 / LEGACY_INBOX_REPLAY_COMPATIBLE / NOT_MERGED。

已完成：初始窗口与 continuation Path A→B、相同 datagram bytes、mixed-target 隔离、ACK receipt/Lease/generation/dispatch gate 测试、长消息 Inbox/final ACK/Outbox terminal loopback E2E、旧 Inbox 时间戳兼容、最终完整 CI。

仍未完成：
- 候选 runtime/test 代码尚未合并生产分支。
- #4029 的整体问题关闭仍需现场证据与后续整体验收。
- ZTE / Note8 / Redmi 真实设备 E4/E5 未完成；CI loopback 不能替代真机网络切换、休眠、路由变化及持续可靠性验证。
- B1 intermittent dual-Service UDP receive timeout 仍为未诊断观察项。
- 本批不代表 ZL-04 所有问题台账关闭，也不代表部署批准。

后续：由权威文档登记本批候选证据；另行评估生产合并/Stage-0 与真机验收，未经授权不执行。
