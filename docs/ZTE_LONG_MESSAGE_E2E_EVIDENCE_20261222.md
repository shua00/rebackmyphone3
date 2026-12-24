# ZTE 长消息端到端证据索引（2026-12-22）

> 状态：`PARTIAL_E2E_CORRELATED / ANDROID_TARGETS_CONFIRMED / RESCUE2_INCOMPLETE`  
> 方法：只读关联 ZTE ADB、Rescue2 UDP 日志与固定审计提交源码；没有修改 runtime、没有重放报文、没有安装 APK。  
> 目标消息：`a9047ddc-3468-4c33-8dbe-8255c5e7ec61`

## 1. 固定原始证据

| 文件 | Blob SHA | 相关内容 |
|---|---|---|
| [ZTE ADB pull log](https://github.com/shua00/tempfs/blob/main/rz/1217/4029/adb_pull_192.168.1.163_41791_1b47cfcb82d641e5a52bbd7a28fbfa67.log) | `0842eae8e7a772841f7851bcf0e6a74d3ca621f6` | 目标消息全部构建、fragment ACK 位图、final chat.ack 持久化、Outbox 待确认 |
| [Rescue2 fragment log](https://github.com/shua00/tempfs/blob/main/rz/1217/4029/rescue2log1730.log) | `fb08064a3695ba02ea442168599829a01c4b8ec3` | UDP 接收、chat.fragment 计数、ValueError reject、peer 身份与恢复事件 |
| [ZTE 12/18–22 device log](https://github.com/shua00/tempfs/blob/main/rz/1217/4029/zte18-22/device_log.txt) | `4bcfdf34ce5c071471a86728a7d28a9bd3cc9cd2` | 另一条 113,186-char 消息及早间多目标构建量化；不是本节目标 message_id |
| Android 源码 | `test/zte-init04-ready-gate-20261216` / `6bd346eb9cbd642e920212b5c62a048d19ce18f4` | `TrackingService.java` fragment ACK、chat.ack 入账与接收端 Inbox commit 语义 |

注意：ZTE ADB 文件和 Rescue2 日志时间均为 2026-12-22，来源 IP 与窗口相符；但 Rescue2 旧日志没有 message_id / fragment_index，因此 Rescue2 单个 datagram 只能按时间/IP强相关，不能伪造逐包 ID 映射。

## 2. 发送端目标消息概况

- ZTE ADB 日志记录目标消息正文 `bodyChars=113186`，分片总数 `378`。
- 18:50:45 首次入队验证后，固定收件人快照为 3 个：`Redmi_4X_17cc`、`Redmi_Note_8_3225`、`rescue2-e863f19023bb48eaad95b2b0ca20d100`。
- 初始三目标均有已验证路径和发送端点。
- 同一 message_id 的 ACK bitmap 与 final chat.ack 是不同确认层级。源码中 `processAuthenticatedLanChatFragmentAck()` 仅记录分片 bitmap，日志固定写 `finalDelivery=false`；最终 `chat.ack` 走独立的 `processAuthenticatedLanChatAck()` 并持久化目标完成状态。
- 不能把 378 个 fragment ACK 直接等同于整条消息已交付。

## 3. 按目标拆分的最终结果

| 目标 | Fragment ACK 记录 | 唯一片索引 | 最终 `chat.ack persisted` | 结论 |
|---|---:|---:|---|---|
| Redmi 4X `Redmi_4X_17cc` | 415 | 378/378（0–377 全覆盖） | 18:50:54 | **完整消息交付确认已到达 ZTE 并持久化** |
| Note8 `Redmi_Note_8_3225` | 378 | 378/378（0–377 全覆盖） | 18:51:31 | **完整消息交付确认已到达 ZTE 并持久化** |
| Rescue2 `rescue2-e863f19023bb48eaad95b2b0ca20d100` | 39 | 31/378（0–31 内缺 index 27） | 未找到该 message_id 的最终 `chat.ack persisted` | **只确认少量分片；整条消息未完成确认** |

### 3.1 Redmi 4X

- ZTE 日志对该目标收到 415 条分片 ACK 持久化记录，覆盖 378 个唯一索引，0–377 全部存在；多出的记录是重复 ACK，不代表超过 378 片。
- 18:50:54，ZTE 记录：
  `P2P chat.ack persisted message=a9047ddc-3468-4c33-8dbe-8255c5e7ec61 peer=Redmi_4X_17cc receiptAdmitted=true routeMatch=true ...`
- 这条记录来自最终 `chat.ack` 入账路径，而不是 `chat.fragment.ack`。按固定源码，Android 接收端仅在完整消息 Inbox commit 后进入 final chat.ack 发送阶段。
- 因此可确认：4X 对该消息的完整接收已由最终 ACK 确认，且 ZTE 已持久化该目标完成状态。当前日志没有单独 UI 截图，但这不影响协议层 Inbox/final ACK 结论。

### 3.2 Redmi Note8

- ZTE 日志记录 378 条分片 ACK，覆盖 0–377 全部索引。
- 18:51:31，ZTE 记录目标 `Redmi_Note_8_3225` 的 `P2P chat.ack persisted`。
- 同样可确认：Note8 完整消息 Inbox commit 后的最终 ACK 已到达 ZTE 并持久化。

### 3.3 Rescue2

- ZTE 只记录 39 条 `chat.fragment.ack` 入账，唯一索引为 0–31 中除 27 外的 31 个索引；其最高位图值为 31/378。该记录全部是 `finalDelivery=false`。
- ZTE 对该 message_id 的 `chat.ack persisted` 为 0 条；目标消息在 18:51:34 后持续显示 `2/3` 待确认，最后一次相关日志 18:59:15 仍为 `2/3`。
- Rescue2 日志的源端是 `192.168.1.163:8888`，其 peer 身份为 `ZTE_A2023BH_1dce`；与 ZTE ADB 中该发送设备的局域网端点/时间窗口相符。
- Rescue2 日志在 18:50:47.585–18:50:50.116 收到 39 个 `chat.fragment` 数据报（长度 895/896 bytes）；随后在 18:50:50.101–18:50:51.884 记录 7 个 `bytes=899 error_type=ValueError` reject。与 ZTE 的 39 条 Rescue2 fragment ACK 记录在数量和时间窗口上高度吻合，但因旧日志缺 message_id/index，不能把 39 个接收和 7 个 reject 逐包精确分配给该消息。
- 整份 Rescue2 日志共 75 条 `chat.fragment` 接收，122 条 reject：110 条 899 bytes、12 条 660 bytes，均为 ValueError。总数跨多个时段和可能多条消息，不能全部归因于本目标消息。
- 没有找到本目标 message_id 的 Rescue2 durable assembly / Inbox commit / final ACK 发送记录；ZTE 侧也没有该目标的 final `chat.ack persisted`。
- 结论：Rescue2 目标未完成端到端交付确认；失败很可能位于分片接收/校验/重组链，但具体 ValueError 条件尚未闭合。

## 4. 源码语义交叉核验

固定审计提交 `TrackingService.java`：
- 约 L11718–11795：收到 `chat.fragment.ack` 后校验端点、更新目标分片 ACK bitmap，日志明确写 `finalDelivery=false`。
- 约 L11898–11906：`chat.ack` 经过来源/路由校验后调用 `store.acknowledge(messageId, senderId)`，并输出 `P2P chat.ack persisted`。
- 约 L11971–11993：fragment ACK 报文类型为 `chat.fragment.ack`，只表达分片收到/缓存确认。
- 约 L11995–12066：接收端 fragment 先进入协调器；仅 `INBOX_COMMITTED`、`ALREADY_DELIVERED` 或 `INBOX_COMMITTED_STALE` 等 durable 状态才进入成功后续路径；成功后记录 `P2P long RX durable`，并由协调器执行 final ACK 发送。
- 这些源码语义支持将 4X/Note8 的 sender-side final chat.ack 持久化作为完整 Inbox commit 的协议证据；不支持把 Rescue2 的 fragment ACK 当作整条消息成功。

## 5. 当前证据闭合程度

| 环节 | 4X | Note8 | Rescue2 |
|---|---|---|---|
| ZTE 构建 378 片 | 已证实 | 已证实 | 已证实 |
| 对端 fragment ACK bitmap 全部 378 片 | 已证实 | 已证实 | 否，仅 31 个唯一索引 |
| 对端完整 Inbox commit 的间接协议证据 | final chat.ack 已持久化 | final chat.ack 已持久化 | 未取得 |
| ZTE final chat.ack 入账 | 已证实 | 已证实 | 未发现 |
| ZTE 目标最终状态 | 已 ACK | 已 ACK | 持续 pending，2/3 |
| 对端 UI 实际显示 | 未单独取证 | 未单独取证 | 未取证 |

## 6. 根因判断与下一步

### 已经可以下的结论
1. 本次样本不是“所有 Android 收件端都无法接收长消息”：4X 和 Note8 均完成了 378/378 分片确认，并向 ZTE 回送最终 `chat.ack`。
2. 本次样本中，未完成的是 Rescue2 目标；ZTE 仍对该目标保留待确认状态。
3. Rescue2 接收日志中存在与目标发送窗口强相关的 899-byte ValueError reject；899 bytes 小于协议 1200-byte datagram 上限，因此不能用“包太大”解释。
4. 目前最值得优先查的是 Rescue2 解码/验证/fragment receive/assembly 链，而不是先改 Android 的分片缓存或把所有目标统一归因于发送端。

### 仍不能下的结论
- 不能断言 7 个 899-byte reject 就是索引 27 或任何特定片；接收日志缺 message_id/index。
- 不能断言 39 个接收数据报与 39 条 ACK 记录一一对应，尽管时间/数量高度吻合。
- 不能断言 ValueError 一定来自 HMAC、JSON、schema 或 Base64 中的某一项；旧日志没有 reason_code/异常堆栈。
- 不能宣称 Rescue2 完整重组、持久化或向 ZTE 发送过该消息 final ACK。
- 不能仅凭协议 ACK 推导 UI 界面展示成功；UI 证据未单独收集。

### 下一项最小任务
1. 只读审计 Rescue2 当前/候选 `decode_packet()`、fragment schema validation、fragment store、duplicate handling、final ACK 的异常分支。
2. 使用 PR #16 诊断增强的 reason_code/异常堆栈能力，核对 899-byte 报文究竟落在哪个校验分支；不合并 PR，不直接把候选当生产运行版本。
3. 对 Rescue2 生成/捕获带 message_id、fragment_index、datagram_length、reason_code 的同一轮新日志；在接收端验证 378/378、durable commit、final ACK 发出，并在 ZTE 侧确认 final ACK persisted。
4. 在 Rescue2 问题闭合前，暂不把 Android 发送端分片缓存作为本次交付失败的首要修复项；缓存仍可作为独立性能优化任务，不能替代接收端根因修复。

## 7. 状态

- 4X：`DELIVERY_ACK_CONFIRMED`
- Note8：`DELIVERY_ACK_CONFIRMED`
- Rescue2：`FRAGMENT_PARTIAL / FINAL_ACK_NOT_OBSERVED / ROOT_CAUSE_UNKNOWN`
- 全链路：`PARTIAL_E2E_CORRELATED`
- 本批：只读证据关联；无代码修复、无 CI、无部署、无 APK 安装、无真机复测。
