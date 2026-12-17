# LAN P2P Gemini 05 批次材料清单与提交指南

- 批次：05（05A、05B1、05B2、05C1、05C2、05C3、05C4 七组）
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 材料分支：`audit/lan-p2p-third-party-package-20261217`
- 审计主题：Android TrackingService 网络回调与跨路径编排、LAN 路径枚举/快照、Path/Listener 身份与资源所有权、peer challenge/admission/recovery，以及对应集成/竞态测试。
- 总量：64 个上传材料文件，对应 57 个逻辑源文件；其中 TrackingService.java 被拆为 8 个连续片段。
- 来源：全部材料从固定基线直接读取；材料封装头记录原始路径、source blob SHA、原始物理行数、字符数或片段范围，并以 BEGIN/END SOURCE 标记包围正文。
- 说明：本批范围是根据前序批次已明确的未覆盖边界提出并准备的 05 方案；不改变此前报告，不代表我方已经确认任何第三方发现。

## 1. 为什么设置 05

此前批次已经分别覆盖 Python 协议/服务核心（01B/04A/04B）、Android 协议与消息可靠性组件（01A/01C/03）、Path 生命周期/Generation/Listener Runtime/Dispatch Gate 的部分核心组件（02）。仍需把 Android 服务级编排与路径底层连接起来，并补齐此前未提供的路径/Listener 辅助类型和对应服务集成测试。

05 的目标是审查实际跨层链路，而不是重复做单类代码审查：
1. Android `TrackingService.java` 对 NetworkCallback、热点/网络事件、路径快照、Path Generation、Listener Runtime、peer discovery/admission、恢复任务及 Service 生命周期的编排。
2. `lan_p2p_network_paths.py` 的 IPv4 接口枚举与定向广播地址计算，并与 Android 路径模型进行边界对照（不假设两端实现相同）。
3. Path Identity / Version / ResourceOwner 与 Listener Instance / Key / Plan / Admission / Fingerprint / RetryBackoff 的身份、代际和资源所有权语义。
4. 网络事件过滤、路径快照、peer challenge/admission/backoff/dedup/recovery policy。
5. 对应 Android 单元测试、callback 注册/注销竞态、跨回调 reconcile、路径 generation、peer route admission、secondary ingress/discovery 集成测试。
6. 服务停止/重建、网络回调并发、热点/STA/AP/VPN 路径变化、旧 generation 回调、listener socket 释放与重新创建等事件序列。

## 2. 与既有批次的边界

- `lan_p2p_core.py` 已由 04A 覆盖；本批不重复打包。
- `chat.py`、`rescue2.py`、`server2.py` 已由 04B 覆盖；本批不重复打包。
- `LanChatStore.java` 及消息/ACK/分片核心组件已由 03 覆盖；本批不重复打包。
- 02 已覆盖 `LanPathLifecycle`、`LanPathGenerationRegistry`、`LanChatListenerRuntime`、`LanChatPathRegistry`、`LanDispatchGate` 及其对应测试；本批只纳入服务编排所需的辅助身份/资源/网络类与尚未覆盖的测试。
- 本批没有生产机器当前安装文件、用户设备运行日志、实际数据库、密钥或部署环境变量。不得推断现场配置和真机行为。
- 本批测试只包括下列列出的 37 个测试文件（05C1–05C3 共 29 个 Java 测试，05C4 共 8 个 Python 契约/网络路径测试），不得描述为完整 Android 测试套件。

## 3. 上传分组

每组单独上传并先做完整性核验。所有组核验通过后，再在同一 Gemini 对话中发送统一正式审计提示词。每组最多 10 个文件。

### 05A — TrackingService.java 全文件（8 个连续片段）

原始文件：`app/src/main/java/com/example/devicefinder/TrackingService.java`  
固定基线 source blob SHA：`8aeaad3e948101b33b96a433397d3ed4d30f9d61`  
原始物理行数：14,301；全部 14,301 行拆成 8 段，连续无重叠：

| 上传文件 | 原始行范围 | 读取行数 | 正文字符数 |
|---|---:|---:|---:|
| `LAN_P2P_GEMINI_05A_01_TrackingService_part01_of08.txt` | 1–1800 | 1800 | 102,502 |
| `LAN_P2P_GEMINI_05A_02_TrackingService_part02_of08.txt` | 1801–3600 | 1800 | 95,299 |
| `LAN_P2P_GEMINI_05A_03_TrackingService_part03_of08.txt` | 3601–5400 | 1800 | 106,695 |
| `LAN_P2P_GEMINI_05A_04_TrackingService_part04_of08.txt` | 5401–7200 | 1800 | 104,424 |
| `LAN_P2P_GEMINI_05A_05_TrackingService_part05_of08.txt` | 7201–9000 | 1800 | 99,981 |
| `LAN_P2P_GEMINI_05A_06_TrackingService_part06_of08.txt` | 9001–10800 | 1800 | 112,494 |
| `LAN_P2P_GEMINI_05A_07_TrackingService_part07_of08.txt` | 10801–12600 | 1800 | 111,717 |
| `LAN_P2P_GEMINI_05A_08_TrackingService_part08_of08.txt` | 12601–14301 | 1700 | 93,635 |

### 05B1 — Python 网络路径枚举与 Path/Listener 辅助身份类型（10 个文件）

| 上传文件 | 原始路径 | 原始行数 | Source blob SHA |
|---|---|---:|---|
| `LAN_P2P_GEMINI_05B1_01_lan_p2p_network_paths.py.txt` | `lan_p2p_network_paths.py` | 87 | `a0ff69059cc0ba164603559fb757e56367cfb2a2` |
| `LAN_P2P_GEMINI_05B1_02_LanPathIdentity.java.txt` | `app/src/main/java/com/example/devicefinder/LanPathIdentity.java` | 60 | `f6fcac812b9e477f5fce8a62314c2e83562a0415` |
| `LAN_P2P_GEMINI_05B1_03_LanPathVersion.java.txt` | `app/src/main/java/com/example/devicefinder/LanPathVersion.java` | 48 | `15e23040cef82cb6f7e4909a193b2c956e20eeda` |
| `LAN_P2P_GEMINI_05B1_04_LanPathResourceOwner.java.txt` | `app/src/main/java/com/example/devicefinder/LanPathResourceOwner.java` | 41 | `5ab293933aad8bab9ec5933c6ad260bbb0c5b5e9` |
| `LAN_P2P_GEMINI_05B1_05_LanChatListenerInstance.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatListenerInstance.java` | 170 | `c53aa7d9d2f80a34be2ca18dd76f547ba5177441` |
| `LAN_P2P_GEMINI_05B1_06_LanChatListenerKey.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatListenerKey.java` | 56 | `1679fa05a4feab62737c0787b046cfb4e6544149` |
| `LAN_P2P_GEMINI_05B1_07_LanChatListenerPathPlan.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatListenerPathPlan.java` | 119 | `0da63fc52939267cf20943be4c23c064193314f9` |
| `LAN_P2P_GEMINI_05B1_08_LanChatListenerPathAdmissionPolicy.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatListenerPathAdmissionPolicy.java` | 28 | `89ddeeb9d6a1517a31bde4d4ba727528f3efa3f7` |
| `LAN_P2P_GEMINI_05B1_09_LanChatListenerPathFingerprintPolicy.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatListenerPathFingerprintPolicy.java` | 14 | `d0c177f11f6518ddd3e6289303f3078000870d5b` |
| `LAN_P2P_GEMINI_05B1_10_LanChatListenerRetryBackoff.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatListenerRetryBackoff.java` | 61 | `dd91875781871b949a95e886ab7c7f2c735727e7` |

### 05B2 — Network Path 与 Peer Policy 辅助类（9 个文件）

| 上传文件 | 原始路径 | 原始行数 | Source blob SHA |
|---|---|---:|---|
| `LAN_P2P_GEMINI_05B2_01_LanNetworkPath.java.txt` | `app/src/main/java/com/example/devicefinder/LanNetworkPath.java` | 157 | `d8a4fdcc0358904899659198ab8d3def6414219b` |
| `LAN_P2P_GEMINI_05B2_02_LanNetworkEventFilter.java.txt` | `app/src/main/java/com/example/devicefinder/LanNetworkEventFilter.java` | 140 | `f132f0df2dea768a0aa42f71d107a78d5dd9319a` |
| `LAN_P2P_GEMINI_05B2_03_LanAdaptiveRouteSelector.java.txt` | `app/src/main/java/com/example/devicefinder/LanAdaptiveRouteSelector.java` | 93 | `66750346e66c126ac7faf7a8165bd1c9d650cafe` |
| `LAN_P2P_GEMINI_05B2_04_LanPeerChallengeAckPolicy.java.txt` | `app/src/main/java/com/example/devicefinder/LanPeerChallengeAckPolicy.java` | 48 | `b6ff3a8e29cbd7e6cbeea5b5f032ab931c8bdab2` |
| `LAN_P2P_GEMINI_05B2_05_LanPeerDiscoveryBackoff.java.txt` | `app/src/main/java/com/example/devicefinder/LanPeerDiscoveryBackoff.java` | 83 | `cba7683d3390c1d791898d7f8d9c0faa0252d8ca` |
| `LAN_P2P_GEMINI_05B2_06_LanPeerHelloDeduplicator.java.txt` | `app/src/main/java/com/example/devicefinder/LanPeerHelloDeduplicator.java` | 50 | `52eb2de66707bc8cbc6b8554a0ebcc988b95223d` |
| `LAN_P2P_GEMINI_05B2_07_LanPeerRecoveryProbePlan.java.txt` | `app/src/main/java/com/example/devicefinder/LanPeerRecoveryProbePlan.java` | 37 | `f7594232eedb257559c2ffa99305f111329542a1` |
| `LAN_P2P_GEMINI_05B2_08_LanPeerRouteAdmissionPolicy.java.txt` | `app/src/main/java/com/example/devicefinder/LanPeerRouteAdmissionPolicy.java` | 20 | `0ed15b6c78c82648904bce92b6350cda979b8f57` |
| `LAN_P2P_GEMINI_05B2_09_LanHotspotState.java.txt` | `app/src/main/java/com/example/devicefinder/LanHotspotState.java` | 42 | `90920f1d50c365dc8cafec07770d6858484a9433` |

### 05C1 — Listener/Network/ResourceOwner 测试（10 个文件）

上传文件依次为：
1. `LAN_P2P_GEMINI_05C1_01_LanChatListenerInstanceTest.java.txt` — `LanChatListenerInstanceTest.java`（144 行）
2. `LAN_P2P_GEMINI_05C1_02_LanChatListenerKeyTest.java.txt` — `LanChatListenerKeyTest.java`（52 行）
3. `LAN_P2P_GEMINI_05C1_03_LanChatListenerPathAdmissionPolicyTest.java.txt` — `LanChatListenerPathAdmissionPolicyTest.java`（48 行）
4. `LAN_P2P_GEMINI_05C1_04_LanChatListenerPathFingerprintPolicyTest.java.txt` — `LanChatListenerPathFingerprintPolicyTest.java`（25 行）
5. `LAN_P2P_GEMINI_05C1_05_LanChatListenerPathPlanTest.java.txt` — `LanChatListenerPathPlanTest.java`（262 行）
6. `LAN_P2P_GEMINI_05C1_06_LanChatListenerRetryBackoffTest.java.txt` — `LanChatListenerRetryBackoffTest.java`（69 行）
7. `LAN_P2P_GEMINI_05C1_07_LanNetworkEventFilterTest.java.txt` — `LanNetworkEventFilterTest.java`（310 行）
8. `LAN_P2P_GEMINI_05C1_08_LanNetworkPathTest.java.txt` — `LanNetworkPathTest.java`（163 行）
9. `LAN_P2P_GEMINI_05C1_09_LanNetworkSnapshotBuilderTest.java.txt` — `LanNetworkSnapshotBuilderTest.java`（422 行）
10. `LAN_P2P_GEMINI_05C1_10_LanPathResourceOwnerTest.java.txt` — `LanPathResourceOwnerTest.java`（47 行）

### 05C2 — Peer Policy 与服务生命周期/跨回调测试（10 个文件）

上传文件依次为：
1. `LAN_P2P_GEMINI_05C2_01_LanPeerChallengeAckPolicyTest.java.txt` — 66 行
2. `LAN_P2P_GEMINI_05C2_02_LanPeerDiscoveryBackoffTest.java.txt` — 145 行
3. `LAN_P2P_GEMINI_05C2_03_LanPeerHelloDeduplicatorTest.java.txt` — 51 行
4. `LAN_P2P_GEMINI_05C2_04_LanPeerRecoveryProbePlanTest.java.txt` — 75 行
5. `LAN_P2P_GEMINI_05C2_05_LanPeerRouteAdmissionPolicyTest.java.txt` — 18 行
6. `LAN_P2P_GEMINI_05C2_06_TrackingServiceApi23PlusNetworkCompatibilityTest.java.txt` — 79 行
7. `LAN_P2P_GEMINI_05C2_07_TrackingServiceCrossCallbackReconciliationTest.java.txt` — 760 行
8. `LAN_P2P_GEMINI_05C2_08_TrackingServiceHotspotReceiverLifecycleTest.java.txt` — 98 行
9. `LAN_P2P_GEMINI_05C2_09_TrackingServiceLifecycleTest.java.txt` — 6,762 行
10. `LAN_P2P_GEMINI_05C2_10_TrackingServiceMaintenanceCoalescingTest.java.txt` — 344 行

### 05C3 — NetworkCallback 注册/注销竞态与 Peer/Ingress 集成测试（9 个文件）

上传文件依次为：
1. `LAN_P2P_GEMINI_05C3_01_TrackingServiceNetworkCallbackLifecycleTest.java.txt` — 169 行
2. `LAN_P2P_GEMINI_05C3_02_TrackingServiceNetworkCallbackRegistrationDestroyRaceTest.java.txt` — 192 行
3. `LAN_P2P_GEMINI_05C3_03_TrackingServiceNetworkCallbackRegistrationRaceTest.java.txt` — 137 行
4. `LAN_P2P_GEMINI_05C3_04_TrackingServiceNetworkCallbackRegistrationRollbackTest.java.txt` — 404 行
5. `LAN_P2P_GEMINI_05C3_05_TrackingServicePathGenerationRaceTest.java.txt` — 115 行
6. `LAN_P2P_GEMINI_05C3_06_TrackingServicePeerRouteAdmissionIntegrationTest.java.txt` — 245 行
7. `LAN_P2P_GEMINI_05C3_07_TrackingServicePendingLanChatReceiveTest.java.txt` — 133 行
8. `LAN_P2P_GEMINI_05C3_08_TrackingServiceSecondaryDiscoverySchedulingTest.java.txt` — 179 行
9. `LAN_P2P_GEMINI_05C3_09_TrackingServiceSecondaryIngressIntegrationTest.java.txt` — 75 行


### 05C4 — Python 网络路径与 Android 网络/Outbox 契约测试（8 个文件）

上传文件依次为：
1. `LAN_P2P_GEMINI_05C4_01_test_lan_p2p_network_paths.py.txt` — `tests/test_lan_p2p_network_paths.py`（69 行）
2. `LAN_P2P_GEMINI_05C4_02_test_lan_network_event_filter_contract.py.txt` — `tests/test_lan_network_event_filter_contract.py`（92 行）
3. `LAN_P2P_GEMINI_05C4_03_test_lan_hotspot_event_contract.py.txt` — `tests/test_lan_hotspot_event_contract.py`（67 行）
4. `LAN_P2P_GEMINI_05C4_04_test_android_endpoint_provenance_contract.py.txt` — `tests/test_android_endpoint_provenance_contract.py`（331 行）
5. `LAN_P2P_GEMINI_05C4_05_test_android_outbox_path_reservation_contract.py.txt` — `tests/test_android_outbox_path_reservation_contract.py`（87 行）
6. `LAN_P2P_GEMINI_05C4_06_test_android_outbox_route_diagnostics_contract.py.txt` — `tests/test_android_outbox_route_diagnostics_contract.py`（49 行）
7. `LAN_P2P_GEMINI_05C4_07_test_android_wifi_fingerprint_refresh_contract.py.txt` — `tests/test_android_wifi_fingerprint_refresh_contract.py`（57 行）
8. `LAN_P2P_GEMINI_05C4_08_test_android_directed_challenge_backoff_contract.py.txt` — `tests/test_android_directed_challenge_backoff_contract.py`（65 行）

## 4. Gemini 完整性核验提示词

每次只上传当前组的文件，再复制对应模板。不得让 Gemini 在完整性核验阶段开始技术审计。

**05A 完整性核验**
```text
请只执行材料完整性核验，不开始技术审计。
固定基线：b8e3a2d1e84d850856a184c63b5b1957d8258354
本组是 TrackingService.java 的 8 个连续片段，原文件共 14,301 行。
逐个读取 8 个文件，核对每个封装头中的原始路径、source blob SHA、行范围和 BEGIN/END SOURCE。
确认范围严格连续覆盖 1–14,301 行，无缺行、重叠、重复、截断、解析错误。
明确列出每段实际读取行数和未读取范围。不要分析代码，不要引用其他批次，不要修改源码。
```

**05B1 / 05B2 / 05C1 / 05C2 / 05C3 完整性核验**
```text
请只执行本组材料完整性核验，不开始技术审计。
固定基线：b8e3a2d1e84d850856a184c63b5b1957d8258354
逐个读取本组所有上传文件；核对封装头中的原始路径、source blob SHA、原始物理行数、字符数和 BEGIN/END SOURCE。
逐文件报告实际读取行数、是否完整、是否存在截断/缺段/重复/解析失败。明确列出任何未读取文件或范围。
不得把材料封装行计入源码行数；不得推断未提供文件；不得分析代码；不得引用其他批次。
```

只有七组材料都通过完整性核验后，才进入正式审计。

## 4A. 05C4 专用完整性核验提示词

05C4 有独立提示词，不能仅套用通用模板。详细上传清单、逐文件核验要求、可复制提示词和通过标准见：

`docs/audit-materials/LAN_P2P_GEMINI_05C4_INTEGRITY_PROMPT_20261217.md`。

**05C4 必须单独完成完整性核验并明确通过，不能因其他六组通过而推定通过。**

## 5. 统一正式审计提示词（七组全部核验通过后使用）

```text
现在开始 05 批次独立技术审计。固定源码基线：
b8e3a2d1e84d850856a184c63b5b1957d8258354

本批包括 05A、05B1、05B2、05C1、05C2、05C3、05C4 七组材料。请只依据本对话中实际上传且已完整读取的材料进行审计。先重建 TrackingService.java 的 8 个连续片段，再结合 Path/Listener/Network/Peer 辅助类型和测试审查跨层调用链。

重点：
1. TrackingService 的 NetworkCallback 注册、回调、去重、注销、rollback、Service destroy/recreate 生命周期；注册失败、重复注册、异步回调迟到、回调与 stop/destroy 交错。
2. 网络能力/LinkProperties/Network/接口地址变化如何形成快照；事件过滤、快照指纹、重算/合并/节流是否会漏掉真实拓扑变化或制造无意义风暴。
3. Path Identity、PathVersion、Generation、ResourceOwner 的身份作用域、相等性、失效和代际隔离；旧回调/旧 socket/旧 lease 是否可能越权更新当前状态。
4. Listener Instance/Key/PathPlan/Admission/Fingerprint/RetryBackoff 的资源所有权、创建/复用/撤销、socket 关闭、失败回退和容量边界。
5. 多路径（STA、AP/热点、STA+AP、VPN、移动网络、多网卡、漫游）枚举、过滤、广播地址计算和 endpoint 选择；不要假设 IPv4 /24 或把 IP 当身份。
6. peer hello/challenge/ack、挑战准入、重复 hello、恢复 probe、peer route admission 与 Path/Listener 生命周期之间的一致性。
7. 消息接收入口与路径变化并发时，ACK/入箱/去重是否绑定正确的 peer、endpoint、path generation 和 listener incarnation。
8. 事件驱动调度是否会漏唤醒、重复唤醒、无效扫描或在停止后继续运行；检查资源/线程/回调是否有确定的关闭路径。
9. 测试是否执行真实行为，是否覆盖真实事件顺序、跨回调并发、旧 generation 回调、rollback、热点变化和多路径组合；区分源码文本断言与运行时测试。
10. Android 与 Python 路径枚举/广播地址语义的边界对照；仅对两端实际提供的代码作判断，不推断未提供模块。

每项发现必须给出唯一编号、风险等级、精确路径和行号、触发前提、事件顺序、预期与实际差异、影响范围、直接源码证据、测试覆盖和最小复现。严格区分：
- 材料直接证明；
- 高可信待验证（指出缺少的调用方/运行配置/模块）；
- 一般建议。

必须逐文件报告读取范围。若某片段未完整读取，必须缩小结论范围，不得声称完整审计。

边界：
- 本批没有提供 LanChatStore.java、lan_p2p_core.py、chat.py/rescue2.py/server2.py、现场数据库/密钥/运行配置/设备日志；这些已属于其他批次或未提供现场证据。
- 不得推断未提供文件的内部实现或真实部署行为。
- 不得引用、复述或猜测其他批次的审计报告/发现；本批保持独立。
- 不修改源码，不提交修复，不提出未经证据支持的确定性缺陷结论。
```

## 6. 报告交付要求

- 报告必须明确列出 05A–05C4 每个文件的实际读取行数、是否完整、未覆盖范围。
- 对 TrackingService.java 必须报告重建后的 14,301 行覆盖是否连续完整；不可只阅读局部片段后声称全文件审计。
- 对每个缺陷给出准确行号和事件序列，并区分直接证据与依赖其他批次/未提供上下文的待验证项。
- 原始报告请完整保留；可以直接粘贴聊天正文，无需一定提供独立附件。
- 我方在第三方报告全部收齐前只登记交付完整性、归档原文和更新 Tracker，不进行技术复核或修复。
- 未经另行授权，不修改业务源码、不合并生产、不部署、不安装 APK、不开展真机验收。
