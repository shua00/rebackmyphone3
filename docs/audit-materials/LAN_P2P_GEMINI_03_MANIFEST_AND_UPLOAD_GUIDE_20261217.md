# LAN P2P Gemini 03 批次材料清单与上传指南

日期：2026-12-17  
审计主题：消息可靠性与分片（消息发送、接收、ACK、去重、分片重组、重试与路径发送）  
固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`  
材料分支：`audit/lan-p2p-third-party-package-20261217`

## 1. 审计边界

本批共 26 个独立源码文件，均从固定基线直接读取，材料文件仅增加封装头尾，不改动源码正文。包括 13 个 Android 生产类和 13 个对应/相关单元测试。

覆盖：ACK ingress receipt、消息投递状态、分片接收/重试/窗口策略、Outbox eligibility、路径 Datagram sender、重试策略、LanChatStore 持久化/分片会话、目标 Datagram dispatch、dispatch gate、LanP2pFragments。

**不在本批范围**：
- `TrackingService.java` 的完整网络回调与端到端编排（文件巨大，未纳入本批）。
- Python `chat.py`、`rescue2.py`、`server2.py` 及 Python 端到端消息服务；归入后续 04B。
- `lan_p2p_core.py`；归入后续 04A。
- Listener/Path 生命周期总体机制；已由 02 批次覆盖。
- 未列出的其他辅助类、集成测试、设备运行日志。

Gemini 不得推断上述未提供文件的行为；依赖这些上下文的问题只能列为待补充证据。本批不覆盖“完整端到端消息发送链路”，只覆盖所列组件与测试。

## 2. 上传分组

每组均少于 Gemini 每次最多 10 文件的限制。请分三组提交，分别先做材料完整性核验，再做该组正式审计。三组报告均标记为 03 批次子组 03A/03B/03C；不得把一组未读文件声称为已审计。

- **03A（文件 01–09，共 9 个）**：ACK ingress、Delivery state、Fragment receive/retry/window、Outbox、Path sender、Retry policy、LanChatStore。
- **03B（文件 10–18，共 9 个）**：Target datagram dispatch、dispatch coordinator/gate、LanP2pFragments，以及 ACK/Fragment receive/retry/window/Outbox 测试。
- **03C（文件 19–26，共 8 个）**：Pending receive、Retry policy 测试、Store delivered-fragment/session/persistence 测试、Target dispatcher/coordinator/gate 测试。

## 3. 文件清单

| # | 上传文件 | 原始路径 | 源 blob SHA | 源行数 |
|---:|---|---|---|---:|
| 01 | `LAN_P2P_GEMINI_03_01_LanChatAckIngressReceipt.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatAckIngressReceipt.java` | `7113dbec02959888fddc0f117fc1fe1ea1dc5d08` | 105 |
| 02 | `LAN_P2P_GEMINI_03_02_LanChatDeliveryState.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatDeliveryState.java` | `9ead74ad428eeaa4822d6e60a2298323f8c718e5` | 43 |
| 03 | `LAN_P2P_GEMINI_03_03_LanChatFragmentReceiveCoordinator.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatFragmentReceiveCoordinator.java` | `d6e35a8d4ec3bf4fa06d74fa8799aa3d08728546` | 179 |
| 04 | `LAN_P2P_GEMINI_03_04_LanChatFragmentRetryDispatcher.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatFragmentRetryDispatcher.java` | `649563616d40531976c8fff3ac7dcb543b282d4f` | 61 |
| 05 | `LAN_P2P_GEMINI_03_05_LanChatFragmentWindowPolicy.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatFragmentWindowPolicy.java` | `2221dd8965d46cc5d5b19d4da51a5eaffa1edcd2` | 60 |
| 06 | `LAN_P2P_GEMINI_03_06_LanChatOutboxEligibilityPolicy.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatOutboxEligibilityPolicy.java` | `183d7d8fe73edf0507c1b627481faa60644de737` | 27 |
| 07 | `LAN_P2P_GEMINI_03_07_LanChatPathDatagramSender.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatPathDatagramSender.java` | `49f4fc5ee15aa111c41a764482a2859410f1939d` | 63 |
| 08 | `LAN_P2P_GEMINI_03_08_LanChatRetryPolicy.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatRetryPolicy.java` | `cecaaa6da98c7b8667d4b50dabffa941c0d8bc56` | 138 |
| 09 | `LAN_P2P_GEMINI_03_09_LanChatStore.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatStore.java` | `ab27b72feb19eb1219dd2b907f9380a5ddede8fc` | 2535 |
| 10 | `LAN_P2P_GEMINI_03_10_LanChatTargetDatagramDispatcher.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatTargetDatagramDispatcher.java` | `d8d375e9e53b5f7e3d0a4dc3800d4ee302b99a45` | 34 |
| 11 | `LAN_P2P_GEMINI_03_11_LanChatTargetDispatchCoordinator.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatTargetDispatchCoordinator.java` | `a29557b87d70f24c2c759ccf96fd6804d2d7aa39` | 27 |
| 12 | `LAN_P2P_GEMINI_03_12_LanChatTargetDispatchGate.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatTargetDispatchGate.java` | `55cf934a70c45a3c5f96f9299d47f5e77ae301ab` | 79 |
| 13 | `LAN_P2P_GEMINI_03_13_LanP2pFragments.java.txt` | `app/src/main/java/com/example/devicefinder/LanP2pFragments.java` | `1efd22269dc3bb019c96a884e528949080e5411b` | 153 |
| 14 | `LAN_P2P_GEMINI_03_14_LanChatAckIngressReceiptTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatAckIngressReceiptTest.java` | `d562249d6c12de10fc45d175c98e7964f36d6d37` | 261 |
| 15 | `LAN_P2P_GEMINI_03_15_LanChatFragmentReceiveCoordinatorTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatFragmentReceiveCoordinatorTest.java` | `289fd722e7074e4473264aebf6c260bdf9f41d51` | 665 |
| 16 | `LAN_P2P_GEMINI_03_16_LanChatFragmentRetryDispatcherTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatFragmentRetryDispatcherTest.java` | `a7d4282f06ef2035763910033530154613929407` | 120 |
| 17 | `LAN_P2P_GEMINI_03_17_LanChatFragmentWindowPolicyTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatFragmentWindowPolicyTest.java` | `a161c7f9d448bab6a67cdc3a9447141b9eb5ace4` | 68 |
| 18 | `LAN_P2P_GEMINI_03_18_LanChatOutboxEligibilityPolicyTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatOutboxEligibilityPolicyTest.java` | `82a0f77cc836c3ef0398e15812d2e92a685f1eb9` | 38 |
| 19 | `LAN_P2P_GEMINI_03_19_LanChatPendingReceiveTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatPendingReceiveTest.java` | `b9eb26ae0da590cdfafb2e7f340da66d45e8f999` | 89 |
| 20 | `LAN_P2P_GEMINI_03_20_LanChatRetryPolicyTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatRetryPolicyTest.java` | `6d5247f5343d8efeef80ee2f170e9d83c0ba2562` | 133 |
| 21 | `LAN_P2P_GEMINI_03_21_LanChatStoreDeliveredFragmentTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatStoreDeliveredFragmentTest.java` | `cd2267cfc62e81741a673cf359b681bf663a3e9f` | 73 |
| 22 | `LAN_P2P_GEMINI_03_22_LanChatStoreFragmentSessionTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatStoreFragmentSessionTest.java` | `e16679578ba6197dbe0286b12f2d52aea0c307e2` | 179 |
| 23 | `LAN_P2P_GEMINI_03_23_LanChatStorePersistenceTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatStorePersistenceTest.java` | `ee15a59dd22b7016b6b97e18e1ba00fc43d4b2ef` | 1510 |
| 24 | `LAN_P2P_GEMINI_03_24_LanChatTargetDatagramDispatcherTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatTargetDatagramDispatcherTest.java` | `c93f2ca2fc67ca42000c6fffcc728bc2897a70eb` | 798 |
| 25 | `LAN_P2P_GEMINI_03_25_LanChatTargetDispatchCoordinatorTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatTargetDispatchCoordinatorTest.java` | `d739b5dbf22d37ec01c28c4c952d2a71cdc1e0c3` | 115 |
| 26 | `LAN_P2P_GEMINI_03_26_LanChatTargetDispatchGateTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatTargetDispatchGateTest.java` | `9096fc231c0a26d5bdea8da8e54a1a73e88c86b1` | 140 |

## 4. 完整性要求

每个材料文件封装头都包含固定 commit、原始路径、源 blob SHA、源码物理行数、字符数；正文由 BEGIN/END 标记包围。上传前应在 GitHub 中逐个打开文件，确认文件存在。

Gemini 第一阶段只做材料完整性核验：列出本组文件、逐文件报告实际读取字符数和源码行数、BEGIN/END 标记、源 SHA/路径/基线、是否截断/解析失败。不得在材料核验未通过时开始技术审计。

## 5. Gemini 第一阶段提示词（03A/03B/03C 每组分别使用）

```text
本次为 LAN P2P 第三方独立审计 03 批次的子组 [03A / 03B / 03C]。

固定源码基线：
b8e3a2d1e84d850856a184c63b5b1957d8258354

本组文件范围：
[按本指南对应子组的文件编号逐项列出]

请先不要开始技术审计，只做材料完整性核验：
1. 列出收到的全部文件名。
2. 逐文件报告实际读取字符数、源码物理行数和是否完整。
3. 核对 BEGIN/END 标记、原始路径、源 blob SHA 和固定基线。
4. 检查截断、缺段、重复、解析失败。
5. 明确未完整读取的文件和未覆盖范围。
6. 区分封装头尾与原始源码正文，不把封装行计入源码行数。

只有本组全部文件确认完整读取后，才可进入正式审计。若有任何材料不完整，请停止，不要出具完整审计结论。
```

## 6. 正式审计提示词（本组完整性核验通过后使用）

```text
现在开始本组正式独立技术审计。固定源码基线：
b8e3a2d1e84d850856a184c63b5b1957d8258354

主题：Android LAN 消息可靠性与分片。仅审查本组实际收到且完整读取的文件。

重点检查：
1. ACK ingress 与消息/Peer/endpoint/Listener/lease 绑定、重复 ACK、迟到 ACK 和过期引用。
2. 消息投递状态机、去重键、重复入箱、ACK 时机与持久化边界。
3. 分片接收、乱序/重复/缺片、会话隔离、重组边界、超时清理及资源上限。
4. 分片重试、窗口策略、重试次数/退避/重复发送和取消语义。
5. Outbox eligibility、持久化恢复、状态转换和消息是否可能丢失或重复。
6. Path datagram send、目标 dispatch、dispatch gate、发送失败与回退语义。
7. 并发交错、异步回调、进程重启和资源释放时序。
8. 测试是否覆盖真实调用链和关键事件序列，而不只是内部状态/源码文本断言。

每项发现必须提供唯一编号、风险等级、准确路径和行号、触发前提、事件顺序、预期/实际差异、影响、直接源码证据、测试覆盖及最小复现建议。区分材料直接证明、高可信待验证、一般建议。

严格限制：本组未提供 TrackingService.java 完整编排、Python chat.py/rescue2.py/server2.py、lan_p2p_core.py 及未列出的辅助类/集成测试。不得推断未提供代码行为；依赖未提供上下文的问题只能列为待补证据。不得引用其他批次报告，不得修改源码或提交修复。完整保留本组原始报告。
```
