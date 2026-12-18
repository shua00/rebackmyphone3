# LAN P2P 第三方统一审计跟踪记录

更新时间：2026-12-17  
审计源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`  
审计材料分支：`audit/lan-p2p-third-party-package-20261217`  
生产分支：`feature/lan-p2p-v2-only`（本记录不修改生产分支）

## 1. 工作纪律（本轮确定）

采用严格串行的双阶段流程，禁止边审计边复核、边审计边修复：

1. **第三方独立审计阶段**：按既定批次向 Google Gemini 提交材料并收集报告。我方只负责材料准备、文件完整性/哈希核验、提交批次登记和报告归档；不对审计发现作技术复核，不向 Gemini 暗示我方此前观察到的具体疑点，不修改源码。
2. **第三方审计收齐后**：冻结全部原始报告和提交材料，确认批次覆盖完整，再统一启动我方固定基线复核。
3. **统一复核完成后**：才可形成缺陷结论、测试计划和修复方案。任何代码修改均须另行授权；未经授权不修改生产分支、不合并、不部署、不安装 APK、不开展真机验收。

若新对话接续本工作，应先读取本文件和本轮材料清单，不根据聊天摘要自行推断审计进度。

## 2. 固定基线与边界

- 所有第三方报告必须明确对应源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 审计包分支：`audit/lan-p2p-third-party-package-20261217`。
- 审计包构建记录：Actions Run `50020487842`，Artifact ID `17100410302`，Artifact SHA-256：`78d96152e155ee77d6700a96e653f4a09b062bfd097b46c9b34707bc987ab9b4`，ZIP 756,214 bytes，保留至 2027-01-16。
- 5 组 Gemini 上传文本均由固定基线源文件生成；逐文件源 SHA 和分组 SHA 记录在本轮对话交接记录中。不得将后续分支或当前生产 HEAD 混入该基线。
- 当前生产分支 HEAD（记录时）：`3fd17977792e273d9822a66073762afbdc2f658b`。第三方审计工作不以此 HEAD 替换固定基线。

## 3. 批次登记

| 批次 | 范围/材料 | 第三方状态 | 我方复核状态 |
|---|---|---|---|
| 01A | Android 协议编码、身份认证、配对密码学与 ReplayGuard | Gemini 原报告已无法找回；不伪造 raw archive | **已完成我方固定基线补充独立源码审计** |
| 01B | Python 协议实现、Android 对照实现、跨语言测试及核心测试节选 | **已收到 Gemini 报告；8 个上传片段完整性核验通过（测试文件为明确节选）** | **封存，待 01A–05 收齐后统一复核** |
| 01C | 双向跨语言测试、异常输入、边界和回归（10 个上传文件） | **已收到正式审计文本并归档；附件正文缺少第一节，待确认是否有补充页** | **封存，待 01A–05 收齐后统一复核** |
| 02 | Android LAN 多路径核心机制：Path 生命周期、Generation、Listener Runtime、Peer×Path Registry、Dispatch Gate（10 个文件） | **已收到 Gemini 正式审计报告并原样归档** | **封存，待 01A–05 收齐后统一复核** |
| 03 | Android 消息可靠性与分片：发送/接收、ACK、去重、分片重组、重试与路径发送（26 文件，分 03A/03B/03C） | **已收到聊天正文报告并归档** | **封存，待 01A–05 收齐后统一复核** |
| 04A | Python LAN P2P 核心原语与完整测试（2 个源文件拆为 10 个上传片段） | **已收到 Gemini 报告并从聊天正文归档** | **封存，待 01A–05 收齐后统一复核** |
| 04B | Python 服务层及跨服务回归：chat.py、rescue2.py、server2.py 与服务/集成测试（04B1–04B4，共 24 文件） | **材料已准备、固定基线回读校验完成；待用户分组提交 Gemini** | 未开始 |
| 05 | 按既定第三方审计计划 | 待提交 | 未开始 |

说明：后续批次的精确文件范围以提交前生成的材料清单为准；不得在未核对固定基线前扩大范围。

## 4. 01A 报告完整性观察（仅登记，不作技术复核）

Gemini 01A 报告声称完整读取 4 个文件，但其报告所列行数与固定基线文件实际行数不一致：

| 文件 | 固定基线实际行数 | Gemini 报告声称行数 |
|---|---:|---:|
| `LanP2pProtocol.java` | 364 | 298 |
| `LanTransferAuthenticator.java` | 139 | 115 |
| `LanTransferPairingCrypto.java` | 186 | 158 |
| `LanTransferPairingReplayGuard.java` | 33 | 31 |

该记录只说明报告完整性需在最终统一验收时检查；不在第三方审计阶段对其具体发现作真伪判断。后续每批 Gemini 报告必须逐文件报告实际读取行数、是否完整、未读取范围和依据。

## 5. 每批第三方报告的最低交付要求

- 审计批次编号、固定 commit SHA、提交文件清单。
- 每个文件：实际读取行数、是否完整读取、未覆盖范围。
- 每项发现：唯一编号、严重级别、文件路径及准确行号、触发前提、事件/调用序列、预期与实际差异、影响范围、证据、现有测试覆盖情况。
- 明确区分：已由材料证明、高可信但待验证、仅建议/待验证。
- 给出最小可复现测试建议；不得把建议性加固直接描述成已证实缺陷。
- 不得推断未提交文件、未提供调用方或未覆盖运行环境的行为。
- 原始报告必须原样保存；后续整理不得覆盖原始报告。

## 6. 统一复核启动门槛

以下条件全部满足前，不启动我方技术复核：

- 01A–05 全部第三方批次均已提交并收到报告，或明确记录某批不适用及原因；
- 每批材料的文件清单、固定基线、文件完整性均已登记；
- Gemini 对每份报告的读取范围和限制均有明确说明；
- 原始报告与对应上传材料均已保存，可追溯。

达到门槛后，才建立统一问题总表，按固定基线逐项复核。第三方报告本身不是修复授权，也不自动构成缺陷成立证据。

## 7. 01B 材料记录

- **旧的 160,941 字符合并大文件已删除**，避免误上传并触发单文件截断风险。
- 现改为 8 个独立上传文件，全部位于 `docs/audit-materials/`；其中 `lan_p2p_core.py` 拆为 5 个连续片段，每段不超过 500 行，完整覆盖原始 2474 行，无重叠、无遗漏。其余为完整跨语言测试、完整 Android 协议文件和一份明确标注节选的核心测试文件。
- 固定基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 材料分支：`audit/lan-p2p-third-party-package-20261217`
- 分片材料提交记录：`c021d57d114f7f2f1e6fc874623d39bc7fcb097b`、`8fab64534c92f80e9ac4231b46a3bdce968c1104`、`45ac5428ef14a1f44f307184473b9d63759f5112`、`89bd3cfe3a38b4f7707633738d5621bdc970452c`、`0b6b91c1e216b67aa9a6305de8b1f0a00338f4d2`、`40730d73d045660443534615aa59b05c7f12cae5`、`20c41f9cd3968ee597de66b9e85e4ec57c98f509`、`dcbd981a89e6933eb47b60f2836771fc98939827`。
- 包含完整 `lan_p2p_core.py`（2474 行）、完整 `tests/test_lan_p2p_transfer_cross_language.py`（92 行）、完整 Android `LanP2pProtocol.java`（364 行），以及 `tests/test_lan_p2p_core.py` 的原始行号节选（4880–5030、5810–5940、6740–6810）。该测试文件总计 9657 行，明确标注为节选，不能声称完整审阅。
- 各源文件 blob SHA 已写入材料文件清单；材料文件内包含完整性要求和固定基线信息。
- 上传时请使用下面 8 个文件，全部上传同一 Gemini 对话：
  1. `LAN_P2P_GEMINI_01B_01_lan_p2p_core_part01_of05.txt`（原始 1–500 行）
  2. `LAN_P2P_GEMINI_01B_01_lan_p2p_core_part02_of05.txt`（原始 501–1000 行）
  3. `LAN_P2P_GEMINI_01B_01_lan_p2p_core_part03_of05.txt`（原始 1001–1500 行）
  4. `LAN_P2P_GEMINI_01B_01_lan_p2p_core_part04_of05.txt`（原始 1501–2000 行）
  5. `LAN_P2P_GEMINI_01B_01_lan_p2p_core_part05_of05.txt`（原始 2001–2474 行）
  6. `LAN_P2P_GEMINI_01B_02_cross_language_tests.txt`（完整 92 行）
  7. `LAN_P2P_GEMINI_01B_03_android_protocol.txt`（完整 364 行）
  8. `LAN_P2P_GEMINI_01B_04_core_test_excerpts.txt`（测试文件节选，明确原始行号）
- 8 个文件均可从本分支 `docs/audit-materials/` 目录打开。

## 8. 01B 提交指引（历史记录，已完成）

01B 的 8 个材料文件已由用户提交 Gemini，完整性报告及原始审计报告均已收回并归档。该批次不再等待提交；其发现保持第三方原始定性，待 01A–05 全部收齐后统一复核。


## 9. 01B 第三方报告登记（2026-12-17）

- **状态**：已收到 Gemini 独立审计报告；原始报告已归档至 `docs/audit-reports/01B_GEMINI_REPORT_RAW_20261217.md`，归档提交：`9c13f604137107df38998f1808962dd5a9c4ba3f`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **材料完整性**：Gemini 报告确认 8 个上传片段无截断、无解析失败；`lan_p2p_core.py` 五段连续覆盖原始 1–2474 行；`tests/test_lan_p2p_transfer_cross_language.py` 完整 92 行；`LanP2pProtocol.java` 完整 364 行；`tests/test_lan_p2p_core.py` 仅提供 353 行节选（原文件 9657 行，未提供其余 9304 行）。不得将该测试节选描述为完整文件。
- **报告发现登记**（以下均为第三方报告原始定性，尚非我方结论）：
  1. `AUDIT-01B-001`：High；声称 Android `JSONObject.quote` 与 Python `json.dumps` 对斜杠转义差异导致跨端 HMAC 验签失败；第三方定性“已由材料证明”。
  2. `AUDIT-01B-002`：Medium；声称特殊 Unicode 字符规范化存在跨语言差异风险；第三方定性“已由材料证明”。
  3. `AUDIT-01B-003`：Medium；声称过期 Peer lease 后 `status='active'` 可能残留；第三方定性“已由材料证明”，但上层调用方影响需额外源码。
  4. `AUDIT-01B-004`：Medium；声称核心测试存在源码文本断言而非真实跨语言执行的盲区；第三方定性“已由材料证明”，但其报告同时明确要求检查未提供的测试文件其余 9304 行。
  5. `AUDIT-01B-005`：Low；高频 ACK 路径重复 schema 检查的性能加固建议；第三方定性“一般性建议”。
- **报告指出的材料盲区**：未提供的 `tests/test_lan_p2p_core.py` 其余部分、`chat.py`/`rescue2.py`/`server2.py`、`TrackingService.java`/`LanChatStore.java`、`lan_p2p_transfer_auth.py`/`lan_p2p_transfer_tcp.py`。报告对这些内容未作可验证结论，并提出补充材料需求。
- **阶段纪律**：本登记仅归档第三方报告及其自述结论，不代表我方确认任何发现成立；当前不开展技术复核、不补交会影响独立审计的上下游材料、不修改业务源码。待 01A–05 全部报告收齐后，按固定基线统一复核。


## 10. 01C 材料记录（2026-12-17）

- **批次主题**：双向跨语言测试、异常输入、边界和回归。目标是审查 Android ↔ Python UDP JSON envelope 的双向编解码、HMAC/canonical 字节一致性、异常输入及回归测试证据。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **材料数量**：10 个上传文件，均从固定基线直接读取，未修改业务源码；10 个文件已逐一从审计分支回读，确认存在且 BEGIN/END 原始源码标记成对。
- **材料清单/提示词**：`docs/audit-materials/LAN_P2P_GEMINI_01C_MANIFEST_AND_UPLOAD_GUIDE_20261217.md`，提交：`72260fcbb97ac973d10a7bd7a254946cb6f66a49`。
- **五段完整测试源码**：`tests/test_lan_p2p_core.py` 分为 5 个片段，覆盖原始物理行 1–9656（1–2000、2001–4000、4001–6000、6001–8000、8001–9656）。已按顺序在分片间补换行后重建，与固定基线原文件逐字节一致，547,300 字符；无缺片、无重叠、无遗漏。
- **其余完整文件**：`lan_p2p_core.py`（2473 个物理源码行）、`LanP2pProtocol.java`（363 行）、`tests/test_lan_p2p_transfer_cross_language.py`（91 行）、`app/src/test/resources/lan_p2p_frame_vectors.json`（76 行）、`app/build.gradle`（133 行）。
- **行数口径说明**：01C 清单按不包含末尾换行符产生的空记录计算物理源码行数；若使用保留终止空记录的 split 计数，数字会多 1。该口径差异已在 manifest 中明确，避免将末尾换行误认为额外源码行。
- **提交纪律**：由用户在独立 Gemini 会话中上传全部 10 个文件。先逐文件核对读取字符数、源码行数、分片覆盖和解析状态；任何文件未完整读取时不得出具完整审计结论。提示词只给出审计范围和证据要求，不包含 01A/01B 具体发现。
- **阶段纪律**：01C 报告收回后只登记并原样归档；不立即技术复核、不修复源码。待 01A–05 全部第三方报告收齐后统一复核。


## 11. 01C 第三方独立审计报告登记（2026-12-17）

- **状态**：已收到 Gemini 01C 正式技术审计文本；原始上传内容已归档至 `docs/audit-reports/01C_GEMINI_REPORT_RAW_20261217.md`，归档提交：`8a0c5169b7461e201b9dbd09a15a39e84e47fe03`。
- **固定源码基线**：Gemini 报告所述基线为 `b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **报告覆盖声明**：Gemini 声称已完成本批 10 份材料的正式独立技术审计；报告列出 F01–F06、V01–V03、双向覆盖矩阵、后续补充材料及结论。
- **报告内容边界**：本次上传文本从“二、审计发现汇总与风险分级”开始，未包含第一节。归档时保留收到的正文并在归档文件头注明此情况；未自行补写缺失章节。若 Gemini 原报告另有第一节，应补充后再更新归档版本/补充附件。
- **第三方发现登记**（以下仅记录 Gemini 原始定性，不代表我方结论）：
  1. `01C-F01`：严重/阻断；报告声称 Android JSON 解析会忽略顶层 JSON 闭合后的尾部数据。
  2. `01C-F02`：高危/阻断；报告声称 Android 与 Python 对正斜杠转义不同，造成 canonical/HMAC 不一致。
  3. `01C-F03`：中危；报告声称 U+2028/U+2029 转义差异影响跨语言 HMAC。
  4. `01C-F04`：中危；报告声称深层嵌套输入及 null 处理存在风险。
  5. `01C-F05`：中危；报告声称 UDP JSON envelope 缺少真正双向跨语言执行测试。
  6. `01C-F06`：低危；报告声称部分标识符字段缺少对称控制字符校验。
  7. `01C-V01`–`01C-V03`：分别涉及 API Level 转义行为、TrackingService 异常隔离、Long.MIN_VALUE 解析边界，需额外材料/执行验证。
- **报告要求补充的材料**：Android Java 单元测试源码（包括 `LanP2pProtocolTest` 等）、`TrackingService.java` 与 `LanP2pFragments.java` 完整源码。该需求只登记，不在第三方审计阶段补交材料，以免改变既定独立审计边界。
- **报告文本完整性观察**：当前收到的上传文件为 182 个物理行，正文开头即为“二、审计发现汇总与风险分级”，因此本次归档不能确认 Gemini 报告是否还存在未提供的第一节。该点属于报告文本交付完整性，不是对技术发现的复核。
- **阶段纪律**：01C 第三方报告仅归档和登记；不开展我方技术复核、不与 01A/01B 发现交叉比对、不修复业务源码。待 01A–05 全部报告收齐后统一复核。


- **原始正文精确归档校正**：已从本轮上传附件直接读取完整 182 行正文（21,446 bytes），并替换归档文件中先前录入版本；本次归档正文与附件文本一致。归档更新提交：`1b45ca5480c288e275b2fead264eef77be880290`。附件本身从“二、审计发现汇总与风险分级”开始，未包含第一节，故仍标记为报告交付文本缺少第一节，未作补写。


## 12. 02 批次材料记录（2026-12-17）

- **批次主题**：Android LAN 多路径核心机制，覆盖 Path 生命周期、Generation、Listener Runtime、Peer×Path Registry、Dispatch Gate，以及对应单元测试。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **上传材料数量**：10 个文件，全部从固定基线读取；材料头记录原始路径、源 blob SHA、物理行数和字符数。
- **完整性回读**：10 个材料文件均已从 GitHub 审计分支回读，确认存在，且每个文件均包含成对 BEGIN/END 原始源码标记及来源路径、源 blob SHA。
- **材料清单/提示词指引**：`docs/audit-materials/LAN_P2P_GEMINI_02_MANIFEST_AND_UPLOAD_GUIDE_20261217.md`，创建提交：`9c9a6b840adabfb19e83accfbb26eb95b9079865`。
- **明确未覆盖范围**：本批未提供 `TrackingService.java`（固定基线约 851 KB）、Listener 辅助类型、Path Identity/Resource Owner/Version 以及 TrackingService 网络回调/竞态/集成测试。Gemini 不得推断这些未提供文件；依赖这些上下文的问题只能登记为待补证据。
- **阶段纪律**：当前仅准备和校验材料；用户在独立 Gemini 对话完成上传与审计。收到报告后只核验报告交付完整性、原样归档和更新 tracker；不做我方技术复核，不与 01A/01B/01C 发现交叉分析，不修改业务源码。


## 13. 02 批次第三方独立审计报告登记（2026-12-17）

- **状态**：已收到 Gemini 02 批次正式独立技术审计报告，原始上传文本已逐字归档至 `docs/audit-reports/02_GEMINI_REPORT_RAW_20261217.md`。
- **归档提交**：`558827c2a62d1dd259b35aa24d65b9517e1fe7b0`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **报告交付范围**：报告列出 10 个文件（5 个生产类及其 5 个对应测试类）的审查范围、8 个维度覆盖矩阵、4 项发现、待补充证据清单和最终结论。附件共 220 个物理行；原文中 AUD02-03 汇总行发生换行断裂，但详细发现章节有对应完整说明。归档保留原始排版，不作修订。
- **第三方发现登记**（仅记录 Gemini 原始定性，不代表我方确认）：
  1. `AUD02-01`：A 类、中危；报告声称 PeerRoute / RouteBinding 相关路径仅比较 long 型 listenerGeneration，未完整校验 LanPathVersion。
  2. `AUD02-02`：B 类、中危；报告认为 LanPathLifecycle 与 LanDispatchGate 的跨组件协调依赖调用方遵守 withPathWrites 嵌套纪律，需 TrackingService 源码验证。
  3. `AUD02-03`：B 类、低危；报告认为全局快照指纹拼接存在分隔符歧义的理论风险，需 LanNetworkPath.snapshotFingerprint() 规则补证。
  4. `AUD02-04`：C 类、低危；报告提出 getOnlyFreshPeerRouteBinding() 和 MAX_TRACKED_PATHS 异常原子性测试覆盖建议。
- **待补充证据**：TrackingService.java、LanNetworkPath.java、LanPathIdentity.java、LanPathVersion.java、LanPathResourceOwner.java、LanChatListenerKey.java、LanChatListenerInstance.java，以及相关集成测试；仅登记，不在本阶段补交。
- **阶段纪律**：本报告已原样归档；所有技术发现继续封存，不开展我方技术复核，不与其他批次发现交叉分析，不修改业务源码。待 01A–05 全部第三方报告收齐后统一复核。


## 14. 03 批次材料记录（2026-12-17）

- **批次主题**：Android LAN 消息可靠性与分片，覆盖消息发送/接收、ACK、去重、分片重组、Outbox、重试与路径 Datagram dispatch。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **材料数量**：26 个独立源码文件（13 个生产类、13 个测试类），全部从固定基线逐文件读取；材料封装头记录原始路径、源 blob SHA、源码物理行数及字符数。
- **上传限制处理**：按 Gemini 单次最多 10 文件限制拆分为 03A（01–09，9文件）、03B（10–18，9文件）、03C（19–26，8文件）。每组单独完成材料核验与正式审计；不可将某组未读文件声称已覆盖。
- **材料清单/提示词**：`docs/audit-materials/LAN_P2P_GEMINI_03_MANIFEST_AND_UPLOAD_GUIDE_20261217.md`，创建提交：`091bf08750d1da49835fdb6aaecca5512dabd59f`。
- **材料范围边界**：未提供完整 `TrackingService.java`、Python `chat.py`/`rescue2.py`/`server2.py`、`lan_p2p_core.py` 及未列出的辅助类/集成测试。本批不能被描述为完整端到端消息链路审计；跨服务 Python 部分留待 04A/04B。
- **阶段纪律**：当前只完成材料准备，不做我方技术复核，不引用其他批次发现，不修改业务源码。用户在独立 Gemini 对话分组上传；报告收到后只做交付完整性检查、原样归档及 Tracker 登记，待 01A–05 全部收齐后统一复核。


## 15. 03 批次第三方独立审计报告登记（2026-12-17）

- **状态**：已在对话中收到 Gemini 03 批次全量报告；报告自述覆盖固定基线的 26 个文件（13 个生产源码、13 个测试源码），并将审计范围限制在已提供材料内。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **报告交付形式（更正）**：报告由用户直接粘贴为完整聊天正文，无独立 .txt/.md 附件。本报告已据该聊天正文建立归档副本；不宣称与聊天界面字节级一致。
- **报告发现登记**（以下仅记录第三方原始定性，不代表我方确认）：
  1. `AUD-03-001`：High；报告声称分片并发接收遇到 `ASSEMBLY_BUSY` 时，可能出现有效路径未能代发 final ACK 的竞态。
  2. `AUD-03-002`：High；报告声称用户取消消息后，迟到 ACK 可能将 `expired/cancelled` 覆盖为 `delivered`。
  3. `AUD-03-003`：Medium；报告声称恢复事件仅重置达到最大重试次数的目标，部分消耗预算的目标不重置。
  4. `AUD-03-004`：Medium；报告声称分片窗口边界处首片未确认、后续片已 ACK 时，可能误重传窗口尾部仍在途分片。
  5. `AUD-03-005`：Medium；报告声称全局分片会话槽位及首片元数据锁定存在会话占槽/拒绝服务风险。
  6. `AUD-03-006`：Low；报告声称遗留 `enqueue + setTargets` 路径与快照路径的 `delivery_deadline_ms` 初始化语义不一致。
  7. `AUD-03-007`：高可信待验证；报告认为 attempt 预扣/释放及多路径回退的调用编排依赖未提供的 `TrackingService.java`。
  8. `AUD-03-008`：一般建议；报告列出并发 ReceiveGate、Eligibility/Store 联动、取消后迟到 ACK 等测试覆盖缺口。
- **报告明确的补证范围**：`TrackingService.java`、`LanChatDispatchContext.java`、路径管理/Dispatch Gate 类，以及 Python 跨端协议文件；仅登记，不在当前阶段补交或验证。
- **阶段纪律**：本登记只记录报告自述与交付状态，不对任何发现作技术复核，不与其他批次发现交叉分析，不修改业务源码。待 01A–05 全部报告收齐并完成原始报告归档后统一复核。


## 16. 03 批次报告归档完成记录（2026-12-17）

- **原始报告路径**：`docs/audit-reports/03_GEMINI_REPORT_RAW_20261217.md`。
- **归档提交**：`d6bd265679155c04a464e6b80cf20a11cb1bb971`。
- **来源**：用户在本轮对话中直接粘贴的 Gemini 聊天正文；Gemini 未提供独立附件。
- **回读检查**：归档文件已从 GitHub 重新读取；包含四个主要章节及 AUD-03-001 至 AUD-03-008 全部编号；首尾文本检查通过。
- **文本处理说明**：归档保留报告全部实质内容、发现描述、行号、代码片段及待补证清单；为 Markdown 文件可读性，对表格和列表缩进作了格式化排版。因此这是基于聊天正文建立的完整归档副本，不宣称与聊天界面原始字节流逐字节相同。
- **第三方发现状态**：所有发现继续保持 Gemini 原始定性，尚未由我方确认；不做技术复核，不修改源码。
- **统一复核门槛**：01A–05 报告收齐前继续封存。


## 17. 04A 批次材料记录（2026-12-17）

- **主题**：Python LAN P2P 核心原语与完整核心测试，审查范围仅限 `lan_p2p_core.py` 与 `tests/test_lan_p2p_core.py`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **材料清单/提示词**：`docs/audit-materials/LAN_P2P_GEMINI_04A_MANIFEST_AND_UPLOAD_GUIDE_20261217.md`，创建提交：`c0c4d2e4bbe52c85846551160cf7a7dbb1408d67`。
- **材料数量**：10 个上传文件。完整 `lan_p2p_core.py`（固定基线 blob `b027656adec09dc84125783fd5ac9105fa62fb09`，2473 行）拆为 5 段；完整 `tests/test_lan_p2p_core.py`（blob `12234cca60bcea23aa27c0b55c6dd654f7904473`，9656 行）拆为 5 段。
- **回读完整性**：10 个材料文件逐一从 GitHub 回读；每个文件 BEGIN/END 标记完整。分别按原顺序拼接 5 段后，与固定基线两个原始源文件内容逐字符完全一致（113187 字符、547300 字符）；无缺段、无重叠、无遗漏。
- **边界**：`chat.py`、`rescue2.py`、`server2.py` 服务层实现归入 04B；Android `TrackingService.java`、未列出的模块和运行日志不在 04A 范围。不得推断未提供文件的行为。
- **与早期批次关系**：相关源文件曾以不同子集或节选出现在 01B/01C；本批重新提供固定基线完整连续源码及完整测试，要求独立审查本组材料，不引用其他批次报告。
- **阶段纪律**：当前仅完成材料准备和完整性校验；尚未提交 Gemini，未进行我方技术复核，不修改业务源码。收到报告后仅核验交付完整性、原样归档并更新 Tracker；待 01A–05 收齐后统一复核。


## 18. 04A 批次第三方独立审计报告登记（2026-12-17）

- **状态**：已收到用户粘贴的 Gemini 04A 完整报告正文，并归档至 `docs/audit-reports/04A_GEMINI_REPORT_RAW_20261217.md`。
- **归档提交**：`72e4f9204edce324a9266edebd43dd37088c79e7`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **报告覆盖声明**：报告限定于固定基线 `lan_p2p_core.py`（1–2473 行）及 `tests/test_lan_p2p_core.py`（1–9656 行），未引用或推断未提供文件。
- **第三方发现登记**（均为 Gemini 原始定性，尚非我方确认）：
  1. `AUDIT-04A-01`：High；分片完成探测在接收端会话 TTL 过期后只重发尾片，报告声称可能形成无法重组/确认的状态。
  2. `AUDIT-04A-02`：High；报告声称 `persist_outgoing_message` 初始化的 schema 缺少 `lan_peers` 依赖表及外键级联约束。
  3. `AUDIT-04A-03`：Medium；报告声称多个存储操作吞没异常并以 False 返回，无法区分业务拒绝与数据库故障。
  4. `AUDIT-04A-04`：Medium；报告声称广播挑战对同一 peer_id 缺少单次消费/去重限制。
  5. `AUDIT-04A-05`：Medium；报告声称已完成分片会话保留数据及槽位 30 分钟，可能导致容量耗尽。
  6. `AUDIT-04A-06`：Medium；报告声称 `BoundedPacketDispatcher.submit()` 与 `close()` 存在关闭竞态。
  7. `AUDIT-04A-07`：Low；报告声称测试套件存在源码文本断言依赖、测试命名/断言语义偏差和覆盖盲区。
- **高可信待验证风险登记**（尚非我方确认）：
  1. `PENDING-04A-01`：需在 04B 核验服务层调用 `load_pending_outgoing_for_peer` 的时机，以及是否可能在 peer challenge 完成前向 suspect/过期 lease 端点发送消息。
  2. `PENDING-04A-02`：需在 04B 核验服务进程是否共享 SQLite 文件及 scope；若跨进程共享，进程内 `_ACK_ENDPOINT_LOCK` 是否不足以提供互斥。
- **后续补证范围**：04B 重点检查 `chat.py`、`rescue2.py`、`server2.py` 及对应服务测试；仅用于验证报告明确列出的跨模块问题和服务层边界，不提前形成我方技术判断。
- **阶段纪律**：本次只登记和归档第三方报告，不进行技术复核、不交叉比对其他批次、不修改业务源码。待 01A–05 全部报告收齐后统一复核。
- **归档说明**：报告来自聊天正文，无独立附件；文件保留全部发现、风险等级、行号、证据和建议的实质内容，并作 Markdown 排版整理，不宣称字节级等同于聊天界面文本。


## 19. 04B 批次材料记录（2026-12-17）

- **主题**：Python 服务层与跨服务回归证据，覆盖 `chat.py`、`rescue2.py`、`server2.py` 及服务/集成测试。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **材料清单/上传提示词**：`docs/audit-materials/LAN_P2P_GEMINI_04B_MANIFEST_AND_UPLOAD_GUIDE_20261217.md`，提交：`53fc524ccca7b1b2747828ac408a48cd0a869513`。
- **材料数量**：24 个文件，按 Gemini 每组最多 10 个文件限制拆为四组：
  - 04B1：`chat.py` + 3 个 LAN chat ingress/UI 测试，共 4 文件。
  - 04B2：`rescue2.py` + 5 个服务测试，共 6 文件。
  - 04B3：`server2.py`（3 个连续分片）+ 5 个服务测试，共 8 文件。
  - 04B4：恢复扫描、真实 socket E2E、三节点模拟器、传输服务/runtime、transport isolation 测试，共 6 文件。
- **固定基线源码信息**：
  - `chat.py`：1216 行，blob `d76f66c22f6c279730bf5843bfc17bb5a48fa8dd`。
  - `rescue2.py`：3267 行，blob `9a2b02abc64fb269cf55671d75c0fcb3c63207f3`。
  - `server2.py`：6145 行，blob `a34de7b1cd28ce62858fb3b355f7296106b540ef`，分片范围 1–2049、2050–4098、4099–6145。
- **完整性回读**：`chat.py`、`rescue2.py`、`server2.py` 均从固定基线重新读取；材料封装后的源码正文逐字符重建与源文件完全一致。所有 24 个上传材料文件均已回读；材料均含 BEGIN/END SOURCE 标记。测试文件均以完整文件提供，未做节选。
- **范围边界**：本批未提供 Android `TrackingService.java`/`LanChatStore.java`、设备数据库/密钥、生产安装文件或现场日志；不得据此推断 Android 端或真实部署环境行为。
- **阶段纪律**：当前仅准备并校验材料，尚未提交 Gemini，未做我方技术复核，不修改业务源码。用户须按 manifest 中 04B1–04B4 分组上传并逐组核验；全部通过后再正式审计。报告收回后只做交付完整性检查、原样归档和 Tracker 登记，待 01A–05 收齐后统一复核。


## 20. 04B1–04B4 第三方独立审计报告登记（2026-12-17）

- **状态**：已收到用户粘贴的 Gemini 04B1–04B4 全量独立技术审计报告正文；无独立附件。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **材料范围**：报告自述读取 22 个物理文件，含 `server2.py` 三个连续片段，共 24 个输入源块；所有列出文件均声称首尾标记完整、全量读取且无未覆盖范围。材料清单、blob SHA 和行数详见 `docs/audit-reports/04B_GEMINI_REPORT_RAW_20261217.md`。
- **报告归档**：`docs/audit-reports/04B_GEMINI_REPORT_RAW_20261217.md`；归档提交：`f84ece0c964947770d89542d69d5c9ee9bf0413c`。来源为用户粘贴的聊天正文；归档为 Markdown 整理副本，不宣称与聊天界面字节级一致。
- **第三方发现登记**（仅记录 Gemini 原始定性，尚非我方确认）：
  1. `04B-01`：High；报告声称定向单台/IP 发送在未知 peer 情况下可能走通配符发现广播并暴露完整消息正文，同时 server2 可能在未实际触达活跃 peer 时返回 success。
  2. `04B-02`：Medium；报告声称 server2 群发固定收件人仅筛选 `peer_type == "android"`，可能排除 rescue2/chat.py 并造成发现窗口结束后的离线消息无法补发。
  3. `04B-03`：Medium；报告声称 server2 恢复线程未接入 stop_event/唤醒关闭事件，且退出路径未显式关闭 TCP server socket/线程池。
  4. `04B-04`：Medium；报告声称 rescue2 的 send_chat_v2 提交 Outbox 后未唤醒恢复调度器，静默丢包时可能不再重传。
  5. `04B-05`：Medium；报告声称 chat.py 独立模式存在同类恢复唤醒缺口，重试显示名另有固定为 Web_Guest 的问题。
  6. `04B-06`：Medium；报告声称 server2/rescue2 同目录时共享 chat_dedup.sqlite3，DB 路径配置和跨进程并发控制不一致，且 server2 chat.ack 路径可能覆写 peer_type。
  7. `04B-07`：Low/Medium；报告涉及 rescue2 诊断上传路径提示耦合、请求大小限制，并指出 safe_id 过滤路径分隔符及日志通道隔离。
  8. `04B-08`：Medium；报告指出源码文本断言占比、测试语义漂移及 chat.py/异构服务真实 socket 测试缺口。
- **报告明确边界/待补证据**：未提供 `lan_p2p_core.py`、`lan_p2p_network_paths.py`、Android `TrackingService.java`/`LanChatStore.java`、生产环境变量及实例数据库；涉及底层 nonce/lease、Android 并发路由、部署拓扑等判断不得视为材料直接证明。
- **阶段纪律**：04B1–04B4 报告现已收到并归档。所有发现继续保持 Gemini 原始定性；不在本阶段开展我方技术复核、不交叉比对、不修改业务源码。待 01A–05 全部报告收齐并完成交付完整性登记后统一复核。


## 21. 05 批次材料规划与准备状态（2026-12-17）

- **性质**：05 的具体范围此前未有可确认的既定清单；本节记录的是根据 01A–04B 已登记边界形成的新批次方案，不倒填为此前已约定。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **审计材料分支**：`audit/lan-p2p-third-party-package-20261217`。
- **材料清单/提示词**：`docs/audit-materials/LAN_P2P_GEMINI_05_MANIFEST_AND_UPLOAD_GUIDE_20261217.md`；提交 `cd13f131e8ed51a50dcea3878440671ae91fb451`。
- **材料准备状态**：共 64 个上传材料文件，对应 57 个逻辑源文件；全部位于 `docs/audit-materials/05/`。分为七个 Gemini 上传子组，每组不超过 10 个文件：
  - **05A（8 文件）**：完整 `TrackingService.java`，固定基线原始 14,301 行，拆成 8 个连续片段，范围 1–14,301，无计划中的重叠/空档。
  - **05B1（10 文件）**：`lan_p2p_network_paths.py` 与 Path Identity/Version/ResourceOwner、Listener Instance/Key/Plan/Admission/Fingerprint/RetryBackoff 辅助类。
  - **05B2（9 文件）**：`LanNetworkPath`、`LanNetworkEventFilter`、`LanAdaptiveRouteSelector`、Peer challenge/discovery/dedup/recovery/admission policy 与 `LanHotspotState`。
  - **05C1（10 文件）**：Listener/Network/ResourceOwner 对应测试。
  - **05C2（10 文件）**：Peer policy 测试及 TrackingService API compatibility、cross-callback reconciliation、hotspot receiver lifecycle、service lifecycle、maintenance coalescing 测试。
  - **05C3（9 文件）**：TrackingService NetworkCallback lifecycle/registration rollback/race、PathGeneration、PeerRouteAdmission、pending receive、secondary discovery/ingress 集成测试。\n  - **05C4（8 文件）**：Python 网络路径枚举测试，以及 Android endpoint provenance、network event、hotspot、Outbox route/reservation、Wi-Fi fingerprint、directed challenge/backoff 契约测试。
- **材料来源纪律**：全部材料从固定 commit 读取；每个上传文件头包含源路径、源 blob SHA、物理行数/字符数或片段范围，以及 BEGIN/END SOURCE 标记。TrackingService.java 八段物理行范围为 1–1800、1801–3600、3601–5400、5401–7200、7201–9000、9001–10800、10801–12600、12601–14301。
- **范围去重**：不重复打包 04A 已覆盖的 `lan_p2p_core.py`、04B 已覆盖的 Python 服务、03 已覆盖的 `LanChatStore.java`/消息 ACK 与分片组件、02 已覆盖的 PathLifecycle/GenerationRegistry/ListenerRuntime/PathRegistry/DispatchGate 核心类及对应测试。
- **材料边界**：05 测试清单是明确选择的 29 个相关测试文件，不代表完整 Android 测试套件；未提供现场数据库、密钥、运行环境变量、设备日志和实际安装包。
- **第三方状态**：材料已准备并登记；尚未提交 Gemini，尚未收到 05 报告。需按 05A→05B1→05B2→05C1→05C2→05C3→05C4 顺序逐组上传并完成完整性核验；七组均通过后才发统一审计提示词。
- **我方复核状态**：封存待 01A–05 全部第三方报告收齐后统一复核。此阶段不分析报告技术内容、不修改业务源码、不合并生产、不部署、不安装 APK、不开展真机验收。


## 22. 05C4 独立完整性核验提示词补齐（2026-12-17）

- **问题更正**：05C4 虽已列入 05 总清单，但此前 manifest 的通用完整性模板标题只列出 05B1/05B2/05C1/05C2/05C3，未明确包含 05C4；因此不能认为用户已获得可直接使用的 05C4 专用提示词。
- **新增提示词**：`docs/audit-materials/LAN_P2P_GEMINI_05C4_INTEGRITY_PROMPT_20261217.md`。
- **清单更新**：`docs/audit-materials/LAN_P2P_GEMINI_05_MANIFEST_AND_UPLOAD_GUIDE_20261217.md` 已增加 05C4 专用提示词入口，并把统一正式审计门槛明确为七组全部通过。
- **05C4 核验对象**：8 个指定上传文件；逐文件核验实际源码物理行数（69、92、67、331、87、49、57、65）、封装头基线/路径/blob SHA、字符数（如有）、BEGIN/END SOURCE 标记、完整读取状态、截断/缺段/重复/解析异常。
- **通过门槛**：8 个文件全部到齐且完整读取，实际正文行数与清单一致，封装元数据和标记完整；任一项失败即判本组未通过，补传后重验。
- **当前状态**：仅补齐并登记提示词文档；尚未收到 Gemini 对 05C4 的完整性核验结果，05C4 仍为待用户上传/核验；不代表已通过，也不开始技术审计。
- **提交记录**：提示词文档提交 `d548b47032d27f93fb2b2b0cd7366e91117b7308`；05 manifest 更新提交 `833b8789fc859b3ec04b4e662776b20f3f4949f5`。


## 23. 05 批次独立技术审计报告已收到（2026-12-17）

- **报告来源**：用户在 ChatGPT 对话中粘贴的 Gemini 05 批次报告；非附件。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **报告声明覆盖**：05A TrackingService.java 全量 14,301 行（8 个连续片段重建）；05B1/05B2 共 19 个生产辅助源码文件；05C1–05C4 共 36 个测试文件。
- **报告归档**：`docs/audit-reports/05_GEMINI_REPORT_RAW_20261217.md`，提交 `e2bc3568638367ba40c506425c90da742de47c32`。
- **报告列出的发现**：
  - AUD-05-001：无 pathVersion 兼容分支中 DHCP netmask=0 时按 /24 推断广播地址（报告评级 High）。
  - AUD-05-002：Java 本地接口枚举未排除 isPointToPoint() 接口（报告评级 High）。
  - AUD-05-003：Listener ingress-ready 状态未同步检查 resourceOwner 活性（报告评级 Medium）。
  - AUD-05-004：NetworkEventFilter.onAvailable 乐观预置 Wi-Fi membership，可能触发冗余拓扑重算（报告评级 Medium）。
  - AUD-05-005：secondaryRetryDelayMs 退避曲线未达到 300s 上限且比主监听器少一次退避（报告评级 Medium）。
  - AUD-05-006：LanChatStore 并发/事务、Python 核心跨端行为、OEM 真机行为列为高可信待验证边界；不是已证实缺陷。
- **报告内部分类待澄清**：报告开头称“6 项确定性缺陷/边界不一致（2 高、3 中、1 低/一般建议）”，但正文实际编号 AUD-05-001 至 005 共五项直接发现，AUD-05-006 明确属于待验证项，未见单独列出的第六项低风险/一般建议。正式复核时需向报告方澄清，不能自行补造第六项。
- **覆盖范围边界**：报告自身承认未提供 LanChatStore.java、lan_p2p_core.py、chat.py、rescue2.py、server2.py，也没有现场设备日志与 OEM 行为证据；这些问题仍须依赖其他批次或真机证据。
- **状态**：报告已收到并归档；所有 AUD 编号仍是第三方待复核项，尚未由本项目独立复现/确认。没有修改生产代码、没有合并、没有构建/安装/部署，也没有启动真机测试。
- **下一步复核顺序建议（仅计划，不代表已获授权修改）**：
  1. 先独立核验 AUD-05-001 与 AUD-05-002 两项高风险网络边界；
  2. 再核验 AUD-05-003 生命周期不变量、AUD-05-005 退避语义；
  3. AUD-05-004 作为性能/事件节流边界，评估是否真实造成额外全量快照；
  4. AUD-05-006 分别交叉核验 03/04 批次或补充材料，真机/OEM 项保留为现场验证项。


## 24. 05 批我方固定基线初核登记（2026-12-17）

- **初核记录**：`docs/audit-reviews/05_PRELIMINARY_SOURCE_VERIFICATION_20261217.md`。
- **记录提交**：`15646c44157fd3317e9c00fad81d71afd96c7e05`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；仅在审计分支新增审计记录，没有修改生产源码。
- **材料完整性核对**：
  - 05A TrackingService.java 八个连续片段逐片段与固定基线对应范围一致，重建全文与固定基线内容完全一致。
  - 05B1/05B2 共 19 个生产辅助类：清单 source blob SHA 与固定基线真实 blob SHA 逐文件匹配，行数匹配，封装标记完整。
  - 05C4 独立提示词文件存在；8 个测试文件的基线、原始路径、blob SHA、源码行数/字符数及 BEGIN/END 标记核对通过。
  - 该核对不代表 Gemini 当时确实逐文件按专用提示词读取 05C4。
- **05 批发现初核状态**（我方结论，非第三方原始评级）：
  1. AUD-05-001：报告声称的 DHCP /24 方法在固定基线 TrackingService.java 中不存在，报告行号/源码定位与固定基线不匹配，暂判不成立。
  2. AUD-05-002：Java 本地接口枚举未排除 Point-to-Point 的代码缺口成立；但候选进入路径后的实际绑定/流量影响仍需行为测试。
  3. AUD-05-003：READY accessor 未直接校验 ResourceOwner 活性属局部不变量缺口；主/次监听器服务就绪门禁还会校验 owner/Runtime Lease/Path Lifecycle，尚未证明运行时 READY 误报。
  4. AUD-05-004：仅能支持条件性冗余协调/性能风险，不是已证实功能或安全缺陷。
  5. AUD-05-005：secondary 与 primary 退避预算差异属实，但测试已固化该策略；没有产品要求证明必须一致，暂不判为缺陷。
  6. AUD-05-006：保持跨模块/真机待验证边界。
- **全局报告归档缺口**：
  - `docs/audit-reports/` 当前没有 01A 报告文件；历史记录仅证明曾收到报告且行数声明不匹配，当前可检索上下文没有报告全文，不能伪造原文归档。
  - 01C 报告归档仍缺原报告第一节。
  - 05 报告摘要声称六项发现，但正文仅有五项具体发现，AUD-05-006 为待验证边界；同时 05C4 的测试类型数量描述需逐文件澄清。
- **阶段纪律**：本节只记录初核证据；没有修改业务源码、没有创建修复、没有合并、没有构建/安装/部署、没有真机验收。全局审计闭环尚未宣布完成。


## 25. 01B 批我方固定基线初核登记（2026-12-17）

- **初核记录**：`docs/audit-reviews/01B_PRELIMINARY_SOURCE_VERIFICATION_20261217.md`。
- **记录提交**：`954a7e200eb06b23348b208b17d299e6f6a99142`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **AUDIT-01B-001**：成立。Android AOSP JSONStringer 在 Android 30/34 对正斜杠进行转义，Python `json.dumps(..., ensure_ascii=False)` 不转义；相同逻辑字符串导致 canonical bytes 不一致，含 slash 的跨端 envelope HMAC 会失败。
- **AUDIT-01B-002**：不成立。Java `Character.isISOControl()` 与 Python 的 C0/C1 peer ID 控制字符检查范围一致；AOSP Android 30/34 JSONStringer 对 U+2028/U+2029 直接输出原字符，未发现报告声称的转义差异。
- **AUDIT-01B-003**：陈旧数据库状态成立：旧 active peer 的 lease 过期后收到同 endpoint suspect HELLO，UPSERT 可保留 `status=active` 与旧过期 lease。但现有 `list_known_peers`、`peer_endpoint_matches` 和 server2 当前设备列表同时校验 lease；chat.py/rescue2.py 使用历史 snapshot 仅冻结 recipient identity，不等于活动路由。错误路由影响未证实，暂列 Low/状态语义一致性。
- **AUDIT-01B-004**：测试治理风险成立。完整固定基线 `tests/test_lan_p2p_core.py` 统计 9,657 行、338 个 test 方法、288 个 `.read_text()` 调用、1,500 个 `assertIn`、194 个 `assertNotIn`；没有 `javac` 或 Java runtime 启动调用，Android 测试目录未发现 `LanP2pProtocolTest.java`。现有 transfer frame golden tests 不等于 LAN P2P JSON envelope 双向执行测试。
- **AUDIT-01B-005**：重复 schema 元数据检查存在，列为低优先级性能优化建议，不是功能缺陷。
- **外部平台证据**：AOSP Android 30 `JSONStringer.java`：https://android.googlesource.com/platform/prebuilts/fullsdk/sources/android-30/%2B/refs/heads/androidx-room-release/org/json/JSONStringer.java；Android 34 同源实现链接见初核文档。
- **阶段纪律**：本轮只新增审计记录；未修改业务源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 26. 01C 批我方固定基线初核登记（2026-12-17）

- **初核记录**：`docs/audit-reviews/01C_PRELIMINARY_SOURCE_VERIFICATION_20261217.md`。
- **记录提交**：`ecd316274675da36e7e30c6e1fcd8253727b870f`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **01C-F01**：Android `JSONObject(String)` / JSONTokener 只读取一个顶层值且不验证 EOF；AOSP Android 30 文档明确 parser lenient。Android 接受尾部垃圾、Python `json.loads` 拒绝，解析边界差异成立；但尾随字节不改变已解析且已验签字段，不能称为已证实 HMAC 内容绕过，暂列 Medium。
- **01C-F02**：slash escaping mismatch 成立，与 01B-001 是同一根因，合并统计。
- **01C-F03**：U+2028/U+2029 mismatch 不成立；AOSP Android 30/34 JSONStringer default 分支直接 append 其他大于 U+001F 的字符，不支持报告所称转义差异。
- **01C-F04**：Android JSON decode/recursive validation 没有显式深度上限，且 StackOverflowError 不会被 TrackingService 的 Exception catch 捕获；finally 会关闭并尝试重启监听器。1200-byte payload 内的稳定触发阈值与可持续 listener churn 尚未实测，列为高可信待验证。
- **01C-F05**：真实 UDP JSON envelope 双向执行测试缺口成立，与 01B-004 合并统计；TCP transfer frame golden tests 不等于 UDP JSON envelope interop tests。
- **01C-F06**：message_id 未对 C0/C1 做 peer ID 同等级校验，字段校验不对称成立；日志/路径等下游影响未核实，暂列 Low。
- **全局合并规则**：01B-001/01C-F02 同根因；01B-004/01C-F05 同测试缺口；01B-002/01C-F03 均不支持 U+2028/U+2029 mismatch。
- **外部 AOSP 证据**：Android 30 JSONObject.java / JSONTokener.java / JSONStringer.java，链接见 01C 初核文档。
- **阶段纪律**：仅新增审计记录；未修改业务源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 27. 02 批我方固定基线初核登记（2026-12-17）

- **初核记录**：`docs/audit-reviews/02_PRELIMINARY_SOURCE_VERIFICATION_20261217.md`。
- **记录提交**：`f12ee2cf90370e2cca929751d29c327d0196774d`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **AUD02-01**：RouteBinding accessor 只检查 listenerGeneration 的局部 API 缺口属实；但 TrackingService 当前发送边界同时调用 `registry.isCurrentBinding()`，并在 route 准入前后校验完整 ingress socket/generation/serviceEpoch/Path Lifecycle，未证实生产路径代际混淆。暂列 Low/防御性 API 风险。
- **AUD02-02**：05A 完整 TrackingService 证明当前唯一 `reconcileCompletePlan()` 发布调用位于 `lanDispatchGate.withPathWrites(old identities ∪ new identities)` mutation 内；owner 撤销和 plan 发布在同一写锁回调，物理清理在锁外。该风险对固定基线关闭。
- **AUD02-03**：snapshotFingerprint 使用分隔符拼接，编码不具备严格长度前缀；但 Android 系统 Network/interfaceName 是否能产生碰撞字符串组合未证明，暂列 Low 条件性设计风险。
- **AUD02-04**：`getOnlyFreshPeerRouteBinding()` 和 Lifecycle 超限异常快照不变性缺少直接测试，列为 Low 测试改进项。
- **阶段纪律**：仅新增审计记录；未修改业务源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 28. 03 批我方固定基线初核登记（2026-12-17）

- **初核记录**：`docs/audit-reviews/03_PRELIMINARY_SOURCE_VERIFICATION_20261217.md`。
- **记录提交**：`7e4bc73eb1178bccd1a4cd4e1d2efd0036d77851`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **报告定位问题**：03 Gemini 报告中 LanChatStore.java 多个方法行号与固定基线实际行号明显不一致；材料清单 source blob SHA 一致，故以实际固定基线方法核查，不沿用报告行号。
- **AUD-03-001**：ASSEMBLY_BUSY 并发窗口存在，但分片 ACK 已先发；TrackingService 在 fragment ACK 后可发 completion probe，接收端命中已提交 Inbox 后重发 final ACK。永久 final ACK 丢失未证实，列为 ACK 延迟与并发测试缺口。
- **AUD-03-002**：cancelPendingMessage 注释为停止未来发送、保留 ACK 历史；allTargetsAcked 注释允许 expired 消息由迟到认证 ACK 完成投递。现有行为与注释一致，不列缺陷；取消是否绝对终态需产品定义。
- **AUD-03-003**：恢复函数只重开 exhausted attempt_count>=8 目标；attempt_count=7 尚有一次预算，不构成倒挂缺陷。
- **AUD-03-004**：窗口边界位图 `1111111101000000` 会把未确认但仍在飞行的窗口尾部片段纳入立即重传；TrackingService 每次 fragment ACK 后会调用窗口续传，成立，Medium。
- **AUD-03-005**：全局 32 分片会话配额、30 分钟 TTL、无 sender 级隔离；持有共享密钥的单一 Peer 可用多片消息首片占满全局槽位，成立，Medium 认证节点资源滥用风险。
- **AUD-03-006**：legacy setTargets 可留下 state=pending 且 delivery_deadline_ms>0；调度只按 discovery_pending 使用 deadline，当前无功能影响，Low 数据不变量问题。
- **AUD-03-007**：05A 完整 TrackingService 补证：fragment-level ACK 使 dispatchIfPending 返回 false 时，外层只在 message-level isTargetAcked 为 true 时退款；如果窗口候选片在发送前全部被 fragment ACK，零 datagram 仍消耗一次 attempt。成立，Medium。
- **AUD-03-008**：并发 ReceiveGate、窗口边界位图、单一 sender 配额和取消语义测试有缺口；按主题拆分，不泛化为整组无真实测试。
- **阶段纪律**：仅新增审计记录；未修改业务源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 29. 04A 批我方固定基线初核登记（2026-12-17）

- **初核记录**：`docs/audit-reviews/04A_PRELIMINARY_SOURCE_VERIFICATION_20261217.md`。
- **记录提交**：`21da6192fd276686b01ddf9124498647211a98f8`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **04A-01**：Python sender 在 fragment bitmap 全 ACK 后只发尾片 completion probe；receiver 的 30min session TTL 到期后，单尾片会创建不完整新 session，服务层无法重组/查询已提交消息来重发 final ACK。通过 post-TTL peer recovery 可进入该状态，成立，High。
- **04A-02**：persist_outgoing_message 不单独创建 lan_peers，独立 API 顺序存在初始化前置条件；chat.py/rescue2/server2 worker 启动均调用 ensure_outbox_retry_schema，生产服务调用链未证实故障，暂列 Low。
- **04A-03**：多个 bool API 将 SQLite/持久化异常折叠为 False，调用方不能区分业务拒绝与存储故障；大多 fail-closed，主要是可观测性/可靠性缺口。
- **04A-04**：广播 challenge nonce 对空 expected_peer_id 不消费/不绑定来源，窗口内同一 peer_id 可多次从不同 endpoint 更新当前记录；受共享密钥信任边界约束，列为条件性身份/路由稳定性风险。
- **04A-05**：Python completed fragment session 保留完整 fragment data 30min；全局 32 session/2MiB 配额，无 sender 隔离；完成消息可占满槽位，成立，Medium。
- **04A-06**：BoundedPacketDispatcher submit 的 closed 检查与 enqueue 非原子，close 可使 worker 先退出、随后 submit 成功入队无人消费，成立，Medium。
- **04A-07/PENDING-04A-01**：load_pending SQL 不校验 active lease，但当前服务只在 complete_peer_challenge 成功后把 peer 放入 recovery work set；未验证 HELLO 不会直接触发 pending 正文发送，待验证风险关闭。
- **PENDING-04A-02**：server2/rescue2 默认共享 SQLite 文件但 sender_scope/UDP port/message row 隔离；跨进程 ACK endpoint TOCTOU 未证明，普通 SQLite 锁竞争另行监控。
- **根因合并**：04A-01 与 03 Python fragment completion probe/TTL 依赖同根因；04A-05 是其 tombstone 资源成本后果。
- **阶段纪律**：仅新增审计记录；未修改业务源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 30. 04B 批我方固定基线初核登记（2026-12-17）

- **初核记录**：`docs/audit-reviews/04B_PRELIMINARY_SOURCE_VERIFICATION_20261217.md`。
- **记录提交**：`d6344d16c84cd7715cf1a4e9ffdb342519185da3`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **04B-01**：核心风险成立，High。rescue2 定向未知 IP 时以 `target_peer_id="*"` 发送完整正文，但 Outbox `allow_discovery=False` 且无 recipient row；server2 空固定 recipient 分支同样不检查 `state=="discovery_pending"`，会把 wildcard 正文发送到全部 LAN discovery broadcast destinations。Gemini 对 server2 “只持久化不发 UDP”的子结论不准确。
- **04B-02**：server2 群发筛选 Android peer 属实，但源码明确标注 Android-only 群发范围，当前不作为缺陷；与 04B-06 peer_type 覆写耦合另行处理。
- **04B-03**：server2 supervise_recovery_worker 未传 stop_event；core 默认 None 会无限循环；start_server 未显式关闭 HTTP socket/executor，成立，Medium 生命周期风险。
- **04B-04/05**：rescue2/chat.py 发送路径没有唤醒 retry event；core wait(None) 为无限等待；server2 发送路径会 wake，形成实现差异。成立，Medium。
- **04B-06**：server2 收到 active chat.ack 后无条件 `record_peer(...,"android","android-main")`，可能覆写 rescue2/chat.py peer_type/service_id，成立；共享 DB 与跨进程 ACK endpoint race 因 sender_scope/receiver_scope/UDP port 隔离尚未证明。
- **04B-07**：rescue2 _handle_upload_log 在检查 token 前按 Content-Length 读取完整 body，无大小限制，后续 gzip.decompress 也无解压后上限，成立，Medium。
- **04B-08**：异构服务独立进程、空 recipient 发送门禁、retry wake、shutdown 和上传上限缺少集成覆盖，成立；现有 real socket E2E 不应被概括为完全没有真实测试。
- **报告行号**：若干 04B 引用行号与固定基线实际方法位置不一致；初核按固定基线方法定位。
- **阶段纪律**：仅新增审计记录；未修改业务源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 31. 跨批次初步统一发现矩阵登记（2026-12-17）

- **统一矩阵**：`docs/audit-reviews/UNIFIED_PRELIMINARY_FINDINGS_MATRIX_20261217.md`。
- **提交**：`0b1a7a1dafc29f5bb5a1418cfa01adbc06732e42`。
- **已完成初核**：01B、01C、02、03、04A、04B、05；01A 因第三方报告全文未归档且当前上下文无法恢复，尚未进行技术复核。
- **去重后的优先根因**：
  - U-01：Android/Python slash canonical JSON bytes 不一致，HMAC 跨端失败（High）。
  - U-02：无固定 recipient 时 server2/rescue2 仍可能发送 wildcard 正文，且未开放持久 discovery admission（High）。
  - U-03：Python fragment completion probe 依赖 30min session，过期后只发尾片无法恢复 final ACK（High）。
  - U-04/U-05/U-06/U-07/U-08/U-09/U-10/U-11/U-12：completed fragment tombstone 资源占用、dispatcher close/submit race、retry wake 缺失、server2 shutdown、peer_type 覆写、rescue2 upload 无上限、Android fragment window 过度重传、attempt reservation 零发包消耗、Android fragment session 全局槽位滥用（Medium）。
- **误报/降级**：01B-002/01C-F03 U+2028/U+2029 不支持；02-02 当前 TrackingService PathWrite Gate 正确；03-001 永久 ACK 丢失未证实；03-002/03-003 与当前状态机注释/预算策略一致；04B-02 是显式 Android-only 范围；05-001 报告方法在固定基线不存在。
- **尚未闭环**：01A 原始报告恢复；01C 第一节缺失；05B1/B2 封装正文逐字符重建；U-14/U-15/U-17/U-20 等条件性验证；任何修复后的完整 CI 与真机验收。
- **阶段纪律**：统一矩阵和各批初核均仅在审计分支新增文档；未修改生产源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 32. 01A 固定基线补充独立源码审计登记（2026-12-17）

- **补审文档**：`docs/audit-reviews/01A_SUPPLEMENTAL_INDEPENDENT_SOURCE_AUDIT_20261217.md`。
- **文档创建提交**：`373f60ba408048b4e52bb40bad3a591c943ef2ba`；测试清单与证据边界校正提交：`ba9c15a71129ced0a7d7194272f1fb13ea3e3a1e`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **核心文件与 SHA**：
  - `LanP2pProtocol.java`：364 行，blob `eef7d89ecad8c7ec38fef49a1863a05103362925`。
  - `LanTransferAuthenticator.java`：139 行，blob `15b35d0f1acda6ddb59a68bc54f0b91d98ef7f90`。
  - `LanTransferPairingCrypto.java`：186 行，blob `6622110c9594114d7e4874a343d775683edd7265`。
  - `LanTransferPairingReplayGuard.java`：33 行，blob `e99bcef90d38d28d07a3d1e0f44e921e407b2e27`。
- **测试覆盖**：AuthenticatorTest 185 行，含 loopback TCP 双端认证、错误 PSK、身份授权、per-peer credential 和跨语言派生向量；PairingCryptoTest 54 行/3 tests；ReplayGuardTest 24 行/2 tests。未发现独立 Android `LanP2pProtocolTest.java`。
- **调用边界补读**：PairingControlTransport/Host/Protocol/Handshake/Session 与 LanTransferTcpSession/TcpClient；Python `lan_p2p_core.py`、`lan_p2p_transfer_auth.py` 及相关测试。该范围为我方补审上下文，不代表 Gemini 原上传材料。
- **A01-SUP-01**：Java UTF-16 code unit 排序与 Python Unicode code-point 排序对 U+E000/U+10000 等非 BMP 扩展对象键顺序不同；两端 schema 允许未知扩展键并纳入 HMAC。成立，作为 U-01 canonical byte contract 的条件性触发场景合并，不新增根因计数。
- **A01-SUP-02**：Android `new JSONObject(raw)` 可能接受顶层 JSON 后的尾随数据，Python json.loads 拒绝；尾随字节不改变已解析且验签字段。与 01C-F01/U-13 同根因，确认解析边界差异，不认定 HMAC 内容绕过。
- **A01-SUP-03**：PairingControlTransport.Server 在 handler 前先调用 ReplayGuard；合法但未知 session 的 CANCEL 仍消耗一个全局槽位。256 个不同 UUID + sender key 的 CANCEL 可填满 MAX_SESSIONS=256，Host 对未知 CANCEL 返回 null，不回滚条目；新 pairing request 在 120s replay window 内被拒绝。成立，新增 U-27 Medium LAN pairing availability risk。
- **未发现已证实缺陷**：LanTransferAuthenticator 的双向 PSK、peer-specific secret、nonce/transcript/domain-separated HMAC 与 Python 共享向量一致；LanTransferPairingCrypto 的 P-256/ECDH、长度前缀 transcript、HKDF/SAS 角色派生测试一致。非 P-256/畸形曲线点等仍列负向测试补强，不声称已覆盖所有 Android Provider。
- **ReplayGuard key delimiter 理论碰撞**：当前 wire path 的 sessionId 强制 UUID、peer ID 为 ASCII 白名单，NUL 不可达，不列缺陷。
- **矩阵更新**：统一矩阵更新提交 `ada49619118f58aa7e89ff30353fbcaa6ca85a39`；U-01 增补非 BMP key 排序触发条件，新增 U-27。
- **报告缺失边界**：Gemini 01A 原报告正文/原始附件仍未恢复；补审文档不是 Gemini raw report，也不代表复核了其原始发现编号。第三方报告交付缺口继续保留。
- **阶段纪律**：仅审计分支新增/更新文档；未修改生产源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 33. 01A Gemini 重新独立补审材料准备（2026-12-17）

- **材料清单与完整性指引**：`docs/audit-materials/01A_GEMINI_REAUDIT_MANIFEST_AND_INTEGRITY_20261217.md`。
- **提交**：`9e42ad514721b3b0e034552d6cac8ca87ea79d73`。
- **固定基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **重新上传范围**：四个原核心文件，固定链接、实际物理行数、Git blob SHA 均已登记；没有把我方补审发现写入 Gemini 材料提示。
- **上传前置门槛**：Gemini 必须先逐文件报告收到状态、实际可读取行数、首尾完整性、截断/省略情况及 SHA 是否实际验证。四个文件均确认完整后，才发送正式独立审计提示词。
- **状态**：材料已准备，尚未由用户重新上传 Gemini；尚未收到新的第三方报告。
- **隔离纪律**：本次不恢复、不覆盖、不伪造旧 Gemini 报告；我方 01A 补充独立源码审计仍单独保留。未修改生产源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 34. 01A Gemini 重新独立补审报告已收到并交叉核对（2026-12-17）

- **报告归档**：`docs/audit-reports/01A_GEMINI_REAUDIT_REPORT_20261217.md`。
- **归档提交**：`ecbcae854aaa440255c300d73c1c5a5028441834`。
- **性质**：根据用户粘贴的 Gemini 完整回复整理的结构化归档，非原始会话导出；此前丢失的旧报告没有恢复，也没有伪造。
- **材料完整性**：Gemini 声称四个固定基线文件完整读取且核验 SHA；实际行数（含末尾空行）分别为 364、139、186、33，与清单一致。
- **交叉矩阵更新**：`docs/audit-reviews/UNIFIED_PRELIMINARY_FINDINGS_MATRIX_20261217.md`，提交 `90ecb4bd4af5583fe652158e39be3cec4233e00a`。
- **独立交叉确认**：
  - AUDIT-01A-001 与我方 U-01 的 slash escaping 问题一致；我方另有非 BMP 扩展键排序子项，Gemini 本次未提及。
  - AUDIT-01A-002 与我方 U-27 ReplayGuard 256 槽位耗尽问题一致；Gemini 将触发条件限定为 accept 在认证前执行。我方补审已定位到 pairing control transport 在应用 handler 语义校验前执行 ReplayGuard，未知 session CANCEL 可消耗槽位。
- **新增待核验项**：
  - AUDIT-01A-003：重复 JSON 键 last-wins 与未知字段透传，须核对 Python parser 和上层业务消费，不构成已证实 HMAC 绕过。
  - AUDIT-01A-004：Authenticator Socket timeout 依赖与单 PSK overload 多设备误用，须核实真实调用点、timeout、线程池和密钥 provider。
  - AUDIT-01A-005：ECDH 远端曲线参数显式校验及 SAS 模偏差；先列防御性建议，Provider 行为需目标 API 实测。
  - AUDIT-01A-006：ReplayGuard nowMs 时钟回拨契约；须核实调用方是否使用单调时钟。
- **当前结论**：Gemini 未报告直接认证绕过或密钥泄露；只有 AUDIT-01A-001 是文件内直接确认的跨语言互操作缺陷。AUDIT-01A-002 是源码确认的容量机制风险，但能否由未认证输入触发须按调用链边界验证。003–006 均保持条件性/建议，不升级为生产已确认漏洞。
- **后续顺序**：先做 01A 四项新发现的定点调用链/跨语言核验；与 U-01/U-27 现有证据合并，避免重复开项。再决定是否进入修复批次，修复仍需用户单独授权。
- **边界**：本次仅归档和审计矩阵更新；未修改生产源码、未修复、未合并、未部署、未构建/安装 APK、未进行真机验收。


## 35. 01A 新发现定点核验完成（2026-12-17）

- **核验记录**：`docs/audit-reviews/01A_TARGETED_FINDINGS_VERIFICATION_20261217.md`。
- **提交**：`c254793a75d8594774a05a01bb2b3a8a0a66344f`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；只读取固定基线生产源码和已有测试。
- **U-27 调用链确认**：Transport 对 accepted socket 设置 10s timeout；解码合法 pairing control frame、检查 target/sender 后，在调用 Host handler 前执行 ReplayGuard。Host 才进行 pending session 语义查找；未知 session CANCEL 返回 null，但不会回滚 guard entry。ReplayGuard 全局 256 槽、满额 fail-closed，Host TTL 120s。合法结构的未知 session CANCEL 可消耗 quota，达到 256 后合法新 REQUEST 在 handler 前被拒绝。攻击前提包括可建立 TCP 连接、构造合法 UUID/peer ID/目标身份帧；不是任意畸形数据包即可触发。评级维持 Medium。
- **U-27 测试缺口**：现有 ReplayGuard 单测只覆盖 sequence/session/sender/TTL；Transport 测试未覆盖 256 个未知 CANCEL、请求拒绝与 TTL 恢复。未执行新集成测试。
- **U-01 补证**：Java `Collections.sort(String)` 与 Python `json.dumps(sort_keys=True)` 对非 BMP 扩展键存在 UTF-16/code-point 排序差异；slash escaping 已由 01B/01C/01A 独立交叉确认。当前未运行双端 byte-level/HMAC 测试。
- **AUDIT-01A-003**：未知字段未被全量 allowlist 拒绝，且进入 canonical/HMAC；重复 JSON key 跨 Android/Python 的实际 parser 行为未执行验证，保留未决，不声称 HMAC bypass。
- **AUDIT-01A-004**：Authenticator 的 readFully 是阻塞读取，类本身不设 timeout；已检查的生产 LanTransferTcpSession 服务端与 LanTransferTcpClient 客户端在认证前设置 15s timeout。旧单 PSK overload 仍存在，但是否误用需全仓调用点/线程池审计。
- **AUDIT-01A-005**：未显式检查远端 ECParameterSpec 曲线；JCA KeyFactory/ECDH Provider 接手验证。现有测试没有非 P-256/无效点/API Provider 覆盖；SAS 32-bit modulo bias 极小，列防御性建议。
- **AUDIT-01A-006**：当前 pairing transport 使用 `System.nanoTime()` 相对起点计算 elapsed ms，故 wall-clock 回拨不影响当前生产调用链；未来调用方须维持 monotonic clock 契约。
- **阶段纪律**：本批只做源码/既有测试审阅并新增审计文档；未运行新测试/CI、未修改生产或测试源码、未修复、未合并、未构建/安装 APK、未部署、未真机验收。后续修复仍需单独授权。


## 36. Gemini 全部审计问题第一阶段覆盖盘点完成（2026-12-17）

- **覆盖盘点文档**：`docs/audit-reviews/GEMINI_AUDIT_COVERAGE_INVENTORY_20261217.md`。
- **文档提交**：`afe48df7e59d88e420ebcae5481336f330f76d71`。
- **范围**：01A 重新补审、01B、01C、02、03、04A、04B、05 八份报告；逐条反向核对当前统一矩阵。
- **报告级清点**：共 52 条发现/待验证主张（01A 6、01B 5、01C 6、02 4、03 8、04A 9、04B 8、05 6）。
- **当前矩阵**：U-01 至 U-27 共 27 个条目；其中并非每条 Gemini 主张都有独立 U 编号。
- **交叉映射结果**：31 条已映射（含部分映射）；9 条已判不成立/降级/按需求边界关闭；12 条尚无独立 U 编号或映射不完整。52 是报告级主张计数，不等于 52 个独立漏洞。
- **主要覆盖缺口**：01A-003/004/005 条件性项；01B-003 peer lease 状态与 01B-004/01C-F05 跨语言测试治理；01B-005 性能建议；01C-F06 字段校验只部分进入 U-18；03-008 测试缺口；04A-07 与两个 pending 风险；04B-05 固定显示名、04B-08 异构服务集成测试。
- **报告交付/质量问题**：01C 报告缺第一节；04A-07 标题与汇总表语义不一致；05 摘要六项与正文五项具体发现加一项待验证边界的表达不够清晰；测试缺口描述需避免把“存在源码断言”扩大成“没有真实测试”。
- **技术评价与经验总结**：已写入覆盖盘点文档，作为最终提交给 Gemini/Google AI 的独立评价输入；阶段评价强调 Gemini 擅长提出跨语言/跨模块可证伪假设，但局部 API 事实、平台推断和状态机结论必须经固定基线调用链与执行测试复核。
- **下一阶段**：先补齐无 U 编号/部分映射项，再做剩余源码与跨模块定点核验；不进入修复阶段，除非用户另行授权。
- **阶段纪律**：仅新增审计文档与更新 tracker；未修改生产或测试源码、未修复、未合并、未运行新测试/CI、未构建/安装 APK、未部署、未进行真机验收。


## 37. Gemini 全部审计问题第二阶段补充编号与定点核验完成（2026-12-17）

- **第二阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_SECOND_STAGE_VERIFICATION_20261217.md`。
- **报告提交**：`ebb27a0df158dff83a94f2fdc9de80d8196c0540`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **新增统一编号**：U-28 至 U-38，共 11 个追踪条目；不代表新增 11 个已确认漏洞。
- **重点源码/调用链确认**：
  - U-28：`record_peer()` 对同 endpoint 的 suspect 观察保留原 active status/lease；`list_known_peer_snapshot()` 返回历史状态；`load_pending_outgoing_for_peer()` 未在 SQL 中校验 status/lease。chat.py、rescue2.py、server2.py 的恢复工作路径调用该 loader。首次发送的 `load_active_pending_targets()` 则有 active+lease predicate。结论限定为 recovery path 风险，Medium，端到端 UDP 测试未执行。
  - U-35：persist outgoing 与 fragment ACK 路径可重复触发 schema ensure/PRAGMA；热路径证据成立，无 benchmark，按 Low 性能建议登记。
  - U-37：chat.py retry payload 将 display_name 固定为 Web_Guest，和初发传入名称不一致；Low 展示问题。
- **条件性/待验证**：U-29 重复 JSON key 双端解析；U-31 可选字段控制字符/长度与 Python/消费者对照；U-33 Authenticator 全仓 call-site/线程池；U-34 目标 Android JCA Provider 负向测试；U-36 跨进程 ACK endpoint 锁实际影响。
- **测试治理条目**：U-30 跨语言 JSON codec 双向执行；U-32 ReceiveGate 并发/取消/窗口；U-38 异构服务独立进程/共享 DB 测试。均不计作运行时漏洞。
- **报告编号整理**：04A-07 的标题/汇总语义不一致；active lease 影响单列 U-28，测试治理拆入 U-32/U-38。
- **文档复核状态**：本阶段报告已创建；矩阵与覆盖盘点随后更新并需复读核验。
- **阶段纪律**：仅审计分支文档；未修改源码/测试、未修复、未执行新测试/CI、未构建/安装 APK、未部署或真机验收。


## 38. Gemini LAN P2P 第三阶段隔离实验完成（2026-12-17）

- **报告**：`docs/audit-reviews/GEMINI_AUDIT_THIRD_STAGE_EXPERIMENTS_20261217.md`。
- **提交**：`2cd65e5d0a3b53421900d157bb07940cf37e9fd0`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **U-28**：固定基线 loader SQL 的隔离 SQLite fixture 返回 expired lease Peer（1 row）；首次发送 helper 等价 SQL 返回 0 row。chat.py 与 rescue2.py loader 后直接使用返回 endpoint 构造短消息/分片发送，静态调用链未见第二次 lease gate。结论：SQL 准入缺口复现；尚未运行真实项目模块或 loopback UDP。维持 Medium。
- **U-36**：两个 OS 进程各持有独立 RLock 的模型中，B 可在 A 持锁时执行 ACK endpoint predicate，得到 no-match；A 随后持久化 endpoint。结论：进程锁不跨进程、窗口机制成立；业务影响仍取决于相同 DB/sender_scope/peer/message 部署条件。继续条件性风险。
- **证据级别纪律**：隔离 SQL/进程模型 ≠ 生产函数测试 ≠ socket 集成 ≠ CI ≠ 真机。
- **未执行**：真实项目模块测试、loopback UDP、多进程服务拓扑确认、GitHub Actions、Android build、APK、设备验收。
- **工作流限制**：`.github/workflows/build.yml` 顶部明确写有 `do not start this workflow`，本阶段未 dispatch。
- 无源码/测试源码修改，无修复或合并。



## 39. U-36 拓扑可达性与 U-28 lease 入口再核验完成（2026-12-17）

- **第四阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_FOURTH_STAGE_TOPOLOGY_20261217.md`。
- **报告提交**：`770d067fa40d0d56360670190691a27569157d3d`。
- **统一矩阵更新**：`docs/audit-reviews/UNIFIED_PRELIMINARY_FINDINGS_MATRIX_20261217.md`，提交 `6f218c6643b26fc4ef2f5d9f8cccff9b08221e28`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **U-36 拓扑结果**：server2/rescue2 默认可能共享同目录 `chat_dedup.sqlite3`，但 scope 分别为 `server2`、`rescue2`；chat.py 默认 `chat_history.sqlite3` 且 scope 为 `chat.py`。ACK 匹配以 scope/message/peer/endpoint 为联合条件。正常服务分工没有证据表明多个进程会处理同一 scope 的同一 Outbox 行。第三阶段两进程模型仍证明 RLock 不跨进程，但其业务窗口只在同 scope 多进程共享 DB 等条件下可达。建议 U-36 降为 Low/条件性架构风险；不认定默认部署存在 ACK 错误接受/丢失。
- **U-28 入口结果**：recovery loader SQL 本身缺 active+lease predicate；常规 due-peer scan 上游含 active+unexpired lease gate，首次发送路径也含该条件。恢复 scan/挑战确认与最终 UDP dispatch 之间仍可能发生 lease 到期，最终发送处没有再次检查。保留 Medium，但限定为 lease expiry race/helper contract gap；未证明实际过期后 UDP 发包。
- **验证边界**：本阶段仅固定基线静态源码/调用链审阅；没有真实模块执行、loopback UDP、项目测试、CI、构建、APK、部署或真机测试。
- **下一批**：建立真实项目模块级 U-28 harness，验证 scan 后 lease 过期不得发包，并包含 active lease 正向控制、endpoint 更新、短消息与分片；CI workflow 仍禁止启动。
- **纪律**：仅审计分支文档更新；未修改生产/测试源码、未修复、未合并。



## 40. U-28 endpoint provenance 定点核验与 loopback harness 编写（2026-12-17）

- **第五阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_FIFTH_STAGE_U28_LOOPBACK_HARNESS_20261217.md`。
- **统一矩阵更新**：`docs/audit-reviews/UNIFIED_PRELIMINARY_FINDINGS_MATRIX_20261217.md`，提交 `dbc88a4bbaef8f7b97cd2b1a9d6a2c230264b650`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **关键语义校正**：既有 `test_retry_only_returns_unacked_fixed_targets` 明确允许 suspect Peer 使用历史 endpoint 重试。U-28 不能再泛化为“lease 过期即不允许任何恢复发送”。
- **新根因描述**：`scan_recovery_peer_snapshot()` 先取 due peer，再读包含历史状态的 Peer snapshot；服务恢复入口没有复核 active/lease/last_verified_at；通用 `load_pending_outgoing_for_peer()` 返回 Peer 当前 endpoint，不像专用 `load_outgoing_fragment_targets_for_peer()` 在新 route 未验证时优先 pin 到消息的 `last_endpoint`。因此 scan 与 snapshot/dispatch 间的 endpoint 更新可把旧 due eligibility 与新 suspect endpoint 组合，导致短消息或通用分片恢复路径向未验证 endpoint 发送。
- **Harness**：新增 `tests/test_u28_recovery_loopback.py`，四个用例覆盖 active lease 正向控制、短消息 scan/snapshot race、分片 route-change、专用 fragment loader 的历史 endpoint pinning 对照。
- **Harness 提交**：`d5d83f8df3cf3de7ad65ae3e96b0b26ec184ada6`（测试文件后续校正 endpoint predicate 断言，最终 blob SHA `bba0832a7a060d207fb14b297e14e157c470a82e`）。
- **执行状态**：测试源码已提交，但本环境没有固定基线仓库 checkout 且网络不可达，未实际运行 SQLite/UDP loopback；仅做 AST 语法解析。未运行现有测试套件或 CI。不能写成测试通过。
- **评级**：U-28 暂维持 Medium，限定为 endpoint provenance/pinning 不一致；未来修复应阻止未经验证的新 endpoint 替换消息级历史 endpoint，同时保留合法历史路由恢复。U-36 维持 Low/条件性架构边界。
- **下一门槛**：在真实仓库 checkout 上运行专用 harness，核验四个用例的数据报目的地址和数量；只有执行证据成立后再讨论修复授权。现有 build workflow 继续禁止启动。
- **纪律**：仅审计分支新增测试 harness 与审计文档；没有修改生产运行时代码、没有修复、没有合并或部署。


## 41. U-28 loopback harness 执行准备度审计完成（2026-12-17）

- **第六阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_SIXTH_STAGE_U28_HARNESS_READINESS_20261217.md`。
- **报告提交**：`cb0431dde484e11505b6db7ab2332852ab41df92`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- **Harness 运行说明修正**：将不稳定的 module invocation 改为 `python -m unittest discover -s tests -p "test_u28_recovery_loopback.py" -v`；仅修改 docstring，未改测试逻辑。新 blob SHA：`6858d95b866778348e681e9f027818c32c9ae58e`；提交 `f013bd399885584fead80de7db7b090124beb030`。
- **覆盖范围校准**：四个用例直接调用真实 `lan_p2p_core.py` SQLite/UDP helper，但没有直接调用 server2/rescue2/chat.py 的 `_resume_pending_v2_for_peer()` worker。短消息 admission/send 顺序由测试 helper 按生产调用顺序组合，分片直接调用 core fragment sender。因此通过后只能认定 core helper loopback 复现 + 服务层静态调用链核对，不能称为三个服务 worker 端到端集成。
- **执行环境结果**：当前连接没有仓库命令执行/remote shell/Codespaces 能力；本地容器网络不可达，无法 checkout。未运行测试命令、CI、build workflow、APK、部署或真机验收。
- **Workflow 边界**：`.github/workflows/build.yml` 顶部仍明确 `do not start this workflow`；审计分支不在 push branch filter 内，未 dispatch。
- **U-28 状态**：Medium / 待执行验证。不得将 harness 编写或静态审阅写成 loopback 已复现；不得进入生产修复。
- **下一门槛**：在真实 checkout 执行报告所列命令，保存完整输出并检查四个 UDP endpoint/数量断言；若通过，再补服务 worker 级集成验证。若失败，先修 harness，不改生产逻辑。
- **纪律**：仅审计分支测试说明和文档更新；生产分支/运行时代码未改，未修复、未合并、未部署。


## 42. U-28 GitHub Actions loopback workflow 已建立（2026-12-17）

- **工作流文件**：`.github/workflows/u28-recovery-loopback-audit.yml`；审计分支链接：`https://github.com/shua00/rebackmyphone3/blob/audit/lan-p2p-third-party-package-20261217/.github/workflows/u28-recovery-loopback-audit.yml`。
- **提交**：`7475fe59d188e48e2a9db903c23b3d1849aac57a`；最终 workflow blob SHA：`5881f274db4397939efe487b37b9788a2fdd0cf9`。
- **触发边界**：仓库默认分支为 `main`，GitHub `workflow_dispatch` 仅对默认分支上存在的 workflow 接收手动触发；本工作流只存在于审计分支，因此不采用不可用的 workflow_dispatch。改为仅监听审计分支上的 `.audit/U28_LOOPBACK_RUN` 路径。创建/修改 workflow 文件本身不会命中该路径；只有后续明确创建或更新该标记文件才会启动测试。
- **执行内容**：Ubuntu runner + Python 3.13；先 py_compile `lan_p2p_core.py` 和 `tests/test_u28_recovery_loopback.py`，再用 unittest discovery 运行单个 U-28 loopback harness；完整日志上传为 `u28-loopback-test-log` artifact（保留 14 天）。
- **权限/排除项**：仅 `contents: read`；checkout 禁用 persist credentials；不安装第三方依赖、不运行 Android/Gradle、不构建 APK、不打包 server2、不部署、不连接设备。`build.yml` 未修改、未触发。
- **初始状态**：workflow 文件已回读核对；标记文件尚未创建时未触发 Actions。后续执行结果见第 43 节。
- **分支隔离（workflow 创建时）**：审计分支提交为 `7475fe59d188e48e2a9db903c23b3d1849aac57a`；后续执行提交与最新文档提交见第 43 节。生产分支未改变。
- **后续状态**：用户已授权并执行；最终 Actions 结果与后续验证门槛见第 43 节。
## 43. U-28 loopback harness GitHub Actions 执行完成（2026-12-17）

- **用户授权**：用户明确同意执行 U-28 专用 loopback harness；据此仅在审计分支创建触发标记 `.audit/U28_LOOPBACK_RUN`。
- **触发提交**：`533a9e139c9eaaf1508573af36388d27dbc159d3`；触发文件仅记录授权范围，明确排除 Android/Gradle、APK、部署、生产改动和设备测试。
- **Workflow Run**：[Run 50085809510](https://github.com/shua00/rebackmyphone3/actions/runs/50085809510)，workflow `.github/workflows/u28-recovery-loopback-audit.yml`，event=`push`，branch=`audit/lan-p2p-third-party-package-20261217`，head SHA=`533a9e139c9eaaf1508573af36388d27dbc159d3`；最终 status=`completed`、conclusion=`success`。
- **Job**：唯一 Job `U-28 SQLite and UDP loopback harness` 成功完成；checkout、Python 3.13 setup、py_compile、unittest、artifact upload 及 post-job cleanup 均为 success。
- **测试结果**：`python -m py_compile lan_p2p_core.py tests/test_u28_recovery_loopback.py` 成功；unittest discovery 执行 4 项并全部通过（Ran 4 tests in 1.252s / OK）：
  1. active lease 正向控制，发送至已验证 endpoint；
  2. fragment retry scan 可复现向新的 suspect/expired route dispatch；
  3. 专用 fragment target helper 在 Peer suspect 时仍 pin 到最后成功 endpoint；
  4. short retry scan/snapshot race 可复现向新的 suspect/expired route dispatch。
- **日志 Artifact**：[u28-loopback-test-log](https://github.com/shua00/rebackmyphone3/actions/runs/50085809510/artifacts/17131745175)，Artifact ID `17131745175`，SHA-256 `7b9d1a807db9fcde59181f15c33050dedb7b15829fdf4f07cedd80c5e95a4d11`，保留至 2026-12-31。
- **证据定性**：这证明固定审计分支当前 harness 在 GitHub Ubuntu runner / Python 3.13 上成功编译并运行；四个 SQLite + UDP loopback 用例通过。它不是 server2/rescue2/chat.py 三个真实恢复 worker 的端到端集成测试，也不是 Android、Windows、Armbian 或真机验证。U-28 的 endpoint provenance/pinning 行为已在 core helper loopback 层复现，生产服务层影响仍由静态调用链支撑。
- **分支隔离复核**：生产分支 `feature/lan-p2p-v2-only` 与原基准 `3fd17977792e273d9822a66073762afbdc2f658b` compare 为 `identical`（ahead 0 / behind 0）；生产源码未修改。build.yml 未修改、未触发；未构建 APK、未部署、未连接设备。
- **结论/下一门槛**：U-28 从“harness 待执行”提升为“core helper SQLite/UDP loopback 已复现”；维持 Medium，尚不授权或实施生产修复。下一步应单独设计并执行三个服务真实恢复 worker 的集成测试，再决定是否进入最小修复与回归批次。


## 44. U-28 三服务真实恢复 worker 集成验证准备完成（2026-12-17）

- **集成测试**：`tests/test_u28_recovery_worker_integration.py`，当前 blob SHA `28510519135396ed3b784c84c3f1fd1f08af2b3a`。
- **独立工作流**：`.github/workflows/u28-recovery-worker-integration.yml`，blob SHA `a746ce9d3ececde84ac4d5ba5df4ef52b2d6a3d7`。只监听审计分支上的 `.audit/U28_WORKER_INTEGRATION_RUN` 路径；仅执行 Python compile 与单个 integration test，不触发 Android/Gradle、APK、server2 部署或设备测试。
- **真实执行路径**：测试在临时目录副本中导入三个服务模块，数据库与诊断日志均隔离到临时目录；启动每个服务真实 `_retry_deferred_v2_peer_recoveries()` 循环，经过真实 `scan_recovery_peer_snapshot`、`process_recovery_work_batch` 与该服务的 `_resume_pending_v2_for_peer()`，调用真实 core packet/fragment sender 并通过 UDP loopback 接收。
- **确定性竞态注入**：只在 scan helper 的 due-loader 测试 seam 中，在 due scan 已取得旧 active peer 后将 Peer endpoint 更新为 B 并置为 suspect/expired；scan 实现、服务 worker、恢复发送函数和 UDP socket 路径均使用项目真实代码。
- **覆盖设计**：三个服务分别覆盖 active endpoint 正向控制，以及 short message + 已有 fragment progress 的恢复竞态；核对数据报数量、消息 ID、类型、实际接收 endpoint，并检查 B 仍未通过 active-route 验证。每种场景逐服务运行。
- **执行状态**：测试与专用 workflow 已提交并执行；初始端口配置问题及最终成功证据见第 45 节。
- **边界**：只修改审计分支测试/工作流/文档；不修改生产运行时代码，不触发 build.yml，不合并、不部署、不构建 APK、不进行真机验收。最终执行结果与证据级别将在本节后续补记。


## 45. U-28 三个 Python 服务真实恢复 worker 集成验证通过（2026-12-17）

- **第七阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_SEVENTH_STAGE_U28_REAL_WORKER_INTEGRATION_20261217.md`，提交 `b90f0deadfc4150a56e67c0bc5ddff4973c0de15`。
- **最终测试文件**：`tests/test_u28_recovery_worker_integration.py`，blob SHA `27fd127152d58717ac7d9ffbc989a29ce8c31932`。
- **专用 workflow**：`.github/workflows/u28-recovery-worker-integration.yml`，blob SHA `a746ce9d3ececde84ac4d5ba5df4ef52b2d6a3d7`。
- **最终 Run**：[50089711341](https://github.com/shua00/rebackmyphone3/actions/runs/50089711341)，head SHA `4b1eae1f1457d74deac3600d33435134f54fb03a`，最终状态 `completed / success`。
- **完整 Job 结果**：checkout、Python 3.13.18 setup、py_compile、6 项 unittest、Artifact 上传和 post-job cleanup 全部 success。
- **测试结果**：`Ran 6 tests in 0.804s / OK`。六项分别覆盖 chat.py、rescue2.py、server2.py 的 active endpoint 正向控制，以及三个服务各自的 short message + fragment retry route-change race。每项均显式断言真实 `_resume_pending_v2_for_peer()` 回调接收到预期 peer 和 snapshot endpoint。
- **数据报证据**：每个场景检查 1 个短消息包和 8 个分片包的类型、message_id、数量和实际 UDP 接收端。正向控制发至 active endpoint A；竞态场景发至 endpoint B，且 B 在发送时仍是 suspect/expired，`peer_endpoint_matches()` 不认定 B 为 active route。
- **最终日志 Artifact**：[u28-worker-integration-log](https://github.com/shua00/rebackmyphone3/actions/runs/50089711341/artifacts/17132287674)，Artifact ID `17132287674`，SHA-256 `4187d051f12cfcb4436830ac361d59457e93dcb83abe0c19f7d2e9b1f1430041`，保留至 2026-12-31。
- **失败校准记录**：Run `50088635216` 和 `50089241936` 使用随机 ephemeral 端口，未通过生产 `is_supported_peer_udp_port()` 准入，故 worker 没有进入 resume callback。诊断确认是 harness 端口配置错误，不是生产代码回归。测试改用协议允许的 8887/8888 后通过；没有放宽生产准入或改运行时逻辑。Run `50089543585` 已先验证端口校准；最终 Run `50089711341` 再以 6 个独立测试和显式 resume callback 断言完成最终确认。
- **证据升级**：U-28 从 core helper SQLite/UDP loopback 复现，升级为三个 Python 服务真实恢复 worker 的 SQLite/UDP loopback 集成复现；维持 Medium。
- **生产隔离复核**：`feature/lan-p2p-v2-only` 与基准 `3fd17977792e273d9822a66073762afbdc2f658b` 仍为 `identical`（ahead 0 / behind 0）。审计分支与固定源码基线的新增文件均为审计材料、报告、测试、workflow 和触发标记；未修改生产源码。build.yml 未修改、未触发；未构建 APK、未部署、未连接设备。
- **下一门槛**：另行提出最小 endpoint provenance/pinning 修复方案，保留合法历史 endpoint 恢复能力，并使用本批 6 项集成测试做修复前后回归。当前没有实施生产修复；合并、部署、构建和真机验收仍需单独授权。


## 46. U-01 Android/Python canonical JSON 双向生产 codec 验证完成（2026-12-17）

- **第八阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_EIGHTH_STAGE_U01_CANONICALIZATION_20261217.md`，提交 `57edba13de7f0a47ba8d2edcf8aa6d6881b527fe`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。Android `LanP2pProtocol.java` blob `eef7d89ecad8c7ec38fef49a1863a05103362925`；Python `lan_p2p_core.py` blob `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：新增 Android Robolectric 审计测试 `app/src/test/java/com/example/devicefinder/LanP2pCanonicalizationAuditTest.java`，以及 Python 对 Android 输出的验证 `tests/test_u01_canonicalization_audit.py`。执行真实生产 Android `LanP2pProtocol.encode/decode` 与 Python `encode_packet/decode_packet`，未用模拟 canonicalizer 代替。
- **最终 Run**：[50093018882](https://github.com/shua00/rebackmyphone3/actions/runs/50093018882)，head SHA `4b46d278730f85bbcde2c4460f92d98da4e8c51b`，最终 `completed / success`。唯一 Job 所有步骤成功。
- **Android JUnit**：Robolectric API 30、34 各执行 clean、slash、non-BMP 三个测试；JUnit XML 为 `tests=6, skipped=0, failures=0, errors=0`。
- **Python**：Python 3.13.18，py_compile 成功；3 项测试全部通过（clean Android bytes 可接受且与 Python 完全相同；slash 与 non-BMP Android bytes 均被 Python HMAC 校验拒绝）。
- **双向结果**：
  1. clean ASCII chat.message：Python → Android 接受；Android → Python 字节完全相同且接受。
  2. body 为 `open https://example.com/a/b`：Python → Android HMAC 拒绝；Android → Python HMAC 拒绝。Android 输出将斜杠编码为 `\\/`，Python 不转义普通斜杠。
  3. 对象含 U+E000 与 U+10000 扩展键：Python → Android HMAC 拒绝；Android → Python HMAC 拒绝。Java UTF-16 顺序与 Python Unicode code-point 顺序相反。
- **Artifact**：[u01-canonicalization-audit-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50093018882/artifacts/17133408921)，ID `17133408921`，SHA-256 `7abdc99aa6759d05200885ea6e17ff0a9e454ef5f144803a5c8f31205ea6b937`，保留至 2026-12-31。包含 6 项 Android JUnit XML、HTML 报告和三份 Android 生成原始 JSON。
- **首轮校准**：Run `50092642451` 失败；测试参考向量遗漏 `v=2`，导致 HMAC 正向对照无效。该轮所有测试结果均不计入缺陷证据；补齐版本字段后重新生成向量，最终 Run `50093018882` 全量通过。该失败属于测试夹具错误，不是生产代码缺陷。
- **证据结论/评级**：U-01 High，双向生产 codec 执行确认。slash 是常见触发条件，正常聊天正文含 URL/路径即可触发；非 BMP 扩展键排序差异为条件性触发。API 35 的 AOSP `JSONStringer` 源码也有相同 slash 转义分支，但本轮实际 Robolectric runtime 只执行 API 30/34。
- **矩阵**：`docs/audit-reviews/UNIFIED_PRELIMINARY_FINDINGS_MATRIX_20261217.md` 已更新 U-01 为“双向执行确认”。
- **生产隔离**：固定基线与审计分支的 `LanP2pProtocol.java`、`lan_p2p_core.py`、`chat.py`、`rescue2.py`、`server2.py` blob SHA 均一致；`.github/workflows/build.yml` blob SHA `5ac9a4f2d674ba87f9b2737f60aea79fb8e1fb15` 未变且未触发。未修改生产 runtime、未修复、未合并、未构建 APK、未部署、未进行真机验收。
- **下一门槛**：继续按全量矩阵验证下一项高优先级问题 U-02；U-01 暂不单独修补，留待所有问题验证完毕后统一根因归并与修复设计。


## 47. U-02 定向未知 IP 的 server2/rescue2 真实发送范围验证完成（2026-12-17）

- **第九阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_NINTH_STAGE_U02_DIRECTED_DISCOVERY_20261217.md`，最终 blob SHA `7077eb6488befbc59acea9b3db74924ee1cdcd3a`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；server2 `a34de7b1cd28ce62858fb3b355f7296106b540ef`；rescue2 `9a2b02abc64fb269cf55671d75c0fcb3c63207f3`；core `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：`tests/test_u02_directed_discovery_scope.py`；专用 workflow `.github/workflows/u02-directed-discovery-audit.yml`。隔离导入真实 server2/rescue2 模块，使用临时 SQLite 与真实 UDP loopback socket；只替换接口广播枚举/destination builder 为确定性 loopback 地址。
- **最终 Run**：[50094561552](https://github.com/shua00/rebackmyphone3/actions/runs/50094561552)，head SHA `453364720f8d92c6d8d077e396ee56fa5bdb9531`，`completed / success`。唯一 Job 所有步骤成功。
- **测试结果**：`Ran 5 tests in 2.787s / OK`。五项覆盖 server2 directed unknown-IP 短消息广播、server2 directed unknown-IP 长分片广播、server2 explicit all groupcast 正向控制、rescue2 directed unknown-IP 短消息 selected-IP、rescue2 directed unknown-IP 长分片 selected-IP。
- **server2 结果**：单个未知 IP 解析为空固定 peer IDs 后，`send_server2_v2_chat_from_outbox()` 不再持有原始 selected IP，空 fixed-target 分支使用所有接口广播地址。真实 UDP loopback 捕获 wildcard chat.message 正文和首 8 个 wildcard chat.fragment，目的地址为接口广播 destination 而不是所选单 IP。显式 `all` groupcast 正向控制也按预期广播。
- **rescue2 结果**：单个未知 IP 的短消息与长分片均发往 selected-IP destination，没有扩大到全 LAN。它在 peer challenge 前发送 wildcard first-discovery 正文，但这是 selected-IP 范围内的 first-discovery 行为。
- **Outbox 语义更正**：`persist_outgoing_message()` 状态条件是 `discovery_pending if (not targets or allow_discovery) else pending`；空 recipient 即使 `allow_discovery=False` 仍进入 `discovery_pending`。实际 send helper 开启有限 discovery window，窗口内认证 ACK 可加入 recipient set。因此初步报告“Outbox 未开放 discovery admission”的判断被源码和真实 loopback 证据否定。
- **Artifact**：[u02-directed-discovery-loopback-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50094561552/artifacts/17134584175)，ID `17134584175`，SHA-256 `d57bbc3838c99c2aa30271df8dd87641d2e027d08cd0953d04a0a71feceabe43`，保留至 2026-12-31。
- **失败校准**：Run `50094259118` 的测试夹具未初始化 rescue2 所需 `lan_peers` schema，且 long-fragment 断言类型错误。修正 harness 并加入 explicit all groupcast positive control 后，最终 Run 5/5 通过；未修改生产逻辑。
- **结论/评级**：U-02 High，范围收窄至 server2 directed unknown-IP → all-interface LAN broadcast。rescue2 selected-IP first-discovery 不作为同一 confirmed defect；challenge-before-body 是需明确产品安全策略的条件性问题。矩阵与 04B 初核报告已添加更正，旧 admission-gate 结论被 supersede。
- **生产隔离**：仅审计分支新增测试、workflow、报告和文档；无生产 runtime 修改、无修复、无合并、无 APK、无部署、无设备测试；build.yml 未修改、未触发。
- **下一门槛**：继续验证下一项高优先级问题 U-03；U-02 暂不单独修补，留待全量问题验证完成后统一根因归并与修复设计。


## 48. U-03 Python fragment TTL 后 final ACK 恢复缺口验证完成（2026-12-17）

- **第十阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TENTH_STAGE_U03_FRAGMENT_TTL_20261217.md`，提交 `3ba0764ace04e99332b3f959b2f763fd012f3dac`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。core `b027656adec09dc84125783fd5ac9105fa62fb09`；server2 `a34de7b1cd28ce62858fb3b355f7296106b540ef`；rescue2 `9a2b02abc64fb269cf55671d75c0fcb3c63207f3`；chat.py `d76f66c22f6c279730bf5843bfc17bb5a48fa8dd`；Android LanChatStore `ab27b72feb19eb1219dd2b907f9380a5ddede8fc`；Android receive coordinator `d6e35a8d4ec3bf4fa06d74fa8799aa3d08728546`。
- **测试实现**：`tests/test_u03_fragment_expiry_audit.py`、`app/src/test/java/com/example/devicefinder/LanChatFragmentExpiryAuditTest.java`、`.github/workflows/u03-fragment-expiry-audit.yml`。使用隔离 SQLite、真实 UDP loopback 8887/8888、真实 server2 sender recovery worker 与 receiver handler，以及 Android Robolectric API30/34。
- **最终 Run**：[50096195503](https://github.com/shua00/rebackmyphone3/actions/runs/50096195503)，head SHA `20b86ebccc85d5c75f31edc39c9de4faff757272`，`completed / success`。唯一 Job 全部步骤成功。
- **Python 运行结果**：py_compile 成功；真实 `server2._resume_pending_v2_for_peer()` 在 due retry 状态下发送完成探测尾片；真实 receiver handler 首次完整重组并通过 `_claim_chat_message()` 持久化正文；final chat.ack 被 relay 故意丢弃。TTL 内 tail probe 作为正向对照可再次生成 final ACK；把 30 分钟 session 设为过期后，worker 仍只发送尾片，receiver 只建立单片 partial session并发送 fragment ACK，不再生成 final ACK。重复 probe 仍无 final ACK；sender bitmap 全 1、Outbox target 仍为 `sent`，receiver durable Inbox/message row 仍存在。测试 `Ran 1 test in 0.509s / OK`。
- **Android 正向对照**：Robolectric API30/34 两项通过，JUnit XML `tests=2, skipped=0, failures=0, errors=0`。真实 `LanChatStore` 的 durable Inbox lookup 使过期后尾片返回 `delivered`，真实 coordinator 重发 final ACK。Gradle `BUILD SUCCESSFUL`。
- **Artifact**：[u03-fragment-expiry-audit-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50096195503/artifacts/17134434764)，ID `17134434764`，SHA-256 `f0799cab5537c8240d062e40ec537f53c337f0d7d453d1f84342a6b4bbdd11f4`，保留至 2026-12-31。
- **校准记录**：首轮 Run `50095492427` 的测试把 ACK-driven window advancement 错误地当成每次新的 retry attempt，触发生产 backoff gate。已改为首窗口 mark attempt、后续 ACK 窗口 mark_attempt=false、最终 completion probe 通过 due retry 状态进入真实 `_resume_pending_v2_for_peer()`。最终 Run 50096195503 全部通过。
- **范围/评级**：U-03 Medium，确认但限定为 Python 接收端。触发条件为 final ACK 丢失且 sender 恢复晚于 30 分钟 fragment TTL；正文已持久化，主要影响发送端确认状态自动恢复，不是已证实的正文丢失。Python `server2/rescue2/chat.py` 三个 handler 结构同构；本轮实际运行覆盖 server2，另两者做源码交叉核对，未分别做 runtime 参数化测试。
- **矩阵与原报告校准**：统一矩阵 U-03 从 High 下调 Medium；04A 初核报告第 9 节 High 结论被第 11 节 supersede；覆盖清单同步更新。U-04 fragment tombstone 槽位/容量问题仍独立保留。
- **生产隔离**：未修改生产 runtime、未实施修复、未合并、未构建 APK、未部署、未连接设备；`.github/workflows/build.yml` 未修改、未触发。
- **下一门槛**：继续验证下一项高优先级问题 U-04（completed fragment session tombstone 占用与全局槽位/内存边界）；U-03 暂不单独修补，留待全量问题验证完成后统一设计。


## 49. U-04 Python completed fragment session 全局容量耗尽验证完成（2026-12-17）

- **第十一阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_ELEVENTH_STAGE_U04_FRAGMENT_CAP_20261217.md`，提交 `a5e793b9c87047186f49a12b77b149e04b3403c9`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`lan_p2p_core.py` blob `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：`tests/test_u04_fragment_session_cap_audit.py`；专用 workflow `.github/workflows/u04-fragment-session-cap-audit.yml`。真实 `fragment_chat_message()` 和 `store_incoming_chat_fragment()` + 隔离 SQLite。
- **最终 Run**：[50097426405](https://github.com/shua00/rebackmyphone3/actions/runs/50097426405)，head SHA `d1cb5defd1cc7c31f04296937d1b89f65c47ed43`，`completed / success`。唯一 Job 所有步骤成功。
- **测试结果**：Python 3.13.18，py_compile 成功；`Ran 1 test in 0.274s / OK`。
- **实际复现**：同一个 peer 跨 server2/rescue2 两个 receiver_scope 创建 32 个双片 completed sessions；32 session rows 和 64 fragment rows 保留；全局 cache-char 总量远低于 2 MiB。第 33 个来自另一 peer、第三个 scope 的新 session 返回 `rejected`，没有淘汰旧 completed session。将 expires_at_ms 设为过去时间后，下一次真实 store 调用清理旧 sessions 并接受新消息。
- **资源边界校准**：32 session count 与 2 MiB `MAX_CHAT_FRAGMENT_CACHE_CHARS` 均为全局 DB 查询，不按 receiver_scope 或 sender_peer_id 隔离。2 MiB 是 base64 fragment_data 字符量；本轮只运行压满 32-slot cap，未单独压满 byte/char cap。
- **默认部署影响**：server2 默认 `chat_dedup.sqlite3`；rescue2 默认同一文件（除非设置 `DF_RESCUE_DB_PATH`）；因此默认 server2/rescue2 共享 32 slots。chat.py 默认独立 `chat_history.sqlite3`。
- **Artifact**：[u04-fragment-session-cap-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50097426405/artifacts/17136477524)，ID `17136477524`，SHA-256 `6a6ec4266ca84d674ec5787cf3d8119631ccc27ce9b7814da9a0b2eea2d3e1a1`，保留至 2026-12-31。
- **结论/评级**：U-04 Medium，确认 Python completed-session retention 造成的全局容量/公平性风险；一个已认证 peer 可以在 30 分钟内填满所有 slots，阻断其他 peer 的新长消息。U-03 是 TTL 后 final ACK 无法恢复；U-04 是 TTL 前全局容量被占用，两者相关但后果独立。
- **Android 对照**：U-03 API30/34 测试已验证 Android coordinator 在 durable Inbox commit 后删除 completed fragment session；Android incomplete-session flood 仍归 U-12 独立审计。
- **生产隔离**：未修改 production runtime、未修复、未合并、未部署、未构建 APK、未真机验收；`.github/workflows/build.yml` 未修改、未触发。
- **下一门槛**：继续验证下一项问题 U-05（BoundedPacketDispatcher submit/close 竞态）；U-04 暂不单独修补，留待全量问题验证完成后统一根因归并与修复设计。


## 50. U-05 BoundedPacketDispatcher submit/close shutdown 竞态验证完成（2026-12-17）

- **第十二阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWELFTH_STAGE_U05_DISPATCHER_SHUTDOWN_RACE_20261217.md`，提交 `b7331be7a2d3896c66663365802c5ee5cc5e81bd`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；core `lan_p2p_core.py` blob `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：`tests/test_u05_dispatcher_close_race_audit.py`；专用 workflow `.github/workflows/u05-dispatcher-close-race-audit.yml`；触发 marker `.audit/U05_DISPATCHER_CLOSE_RUN`。
- **最终 Run**：[50098298765](https://github.com/shua00/rebackmyphone3/actions/runs/50098298765)，head SHA `eb7cb5009bf582e8a4674a96c3d86b4791a6a7ac`，`completed / success`。唯一 Job 全部步骤成功。
- **测试结果**：Python 3.13.18，py_compile 成功；`Ran 3 tests in 0.415s / OK`。ACK、peer、message 三 lane 的 deterministic barrier race 全部复现；正常 submit 与 close 后 submit 控制通过；三服务 source/lifecycle 检查通过。
- **竞态事实**：submit 通过 closed check 和 start 后在 put_nowait 前暂停；close 设置 closed 并 join 全部 workers；恢复 submit 后仍返回 True，但任务留在 queue、handler 不执行。该交错在三个 lane 都成立。
- **生产生命周期校准**：server2/rescue2/chat.py 均在 UDP listener 中 submit；close 只出现在 atexit/KeyboardInterrupt shutdown 路径，未发现正常运行期间 close/reopen。shutdown 未先 join UDP listener，因此最后一个已接收 datagram 有竞态窗口；对端未收到 ACK 后可重试。
- **评级**：U-05 从初步 Medium 下调为 Low / shutdown-only；class-level race 确认，但没有证据证明常态运行期间丢包。
- **Artifact**：[u05-dispatcher-close-race-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50098298765/artifacts/17138080565)，ID `17138080565`，SHA-256 `0291a7140f3b1a3a06e69a80bce4a3ae74723e62c706ae8699f07322705595cb`，保留至 2026-12-31。
- **矩阵/初核报告**：U-05 severity 已改为 Low；04A 初核报告第 13 节 supersede 初步 Medium 评级；覆盖清单同步更新。
- **生产隔离**：未修改 production runtime、未修复、未合并、未部署、未构建 APK、未真机验收；build.yml 未修改、未触发。
- **下一门槛**：继续验证 U-06：chat.py 独立模式与 rescue2 发送后未唤醒 recovery Event，导致 worker idle wait 时新 Outbox 无法启动 retry scan。U-05 暂不单独修补，留待全量验证完成后统一设计。


## 51. U-06 Outbox recovery wake 确定性运行验证完成（2026-12-18）

- **第十三阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_THIRTEENTH_STAGE_U06_OUTBOX_WAKE_20261218.md`，提交 `53497117aa81e93ec27bb9fa79f173dd227c26d3`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；chat.py `d76f66c22f6c279730bf5843bfc17bb5a48fa8dd`；rescue2.py `9a2b02abc64fb269cf55671d75c0fcb3c63207f3`；server2.py `a34de7b1cd28ce62858fb3b355f7296106b540ef`。
- **测试实现**：`tests/test_u06_outbox_wakeup.py`；专用 workflow `.github/workflows/u06-outbox-wakeup-audit.yml`；marker `.audit/U06_OUTBOX_WAKE_RUN`。
- **最终 Run**：[50177753808](https://github.com/shua00/rebackmyphone3/actions/runs/50177753808)，head SHA `f98da1f1711dca0de51c900d48790593a62c10fa`，`completed / success`。唯一 Job 所有步骤成功。
- **测试结果**：Python 3.13.18；py_compile 成功；`Ran 2 tests in 0.180s / OK`。两个用例均启动真实 chat.py/rescue2 recovery worker，等待其进入 event wait，再调用真实 send_chat_v2 和 SQLite Outbox persistence；确认 Outbox 已写入但 wake event 未置位。
- **夹具校准**：首轮 Run `50177680244` 中 rescue2 用例查询了错误的调用方 message_id（rescue2 自己生成 UUID）；修正测试 UUID 控制后第二轮完整通过。未改生产逻辑。
- **server2 对照**：源码中 `send_server2_v2_chat_from_outbox()` 在成功发送分支调用 `_wake_retry_scheduler()`；本阶段未对 server2 sender 做 runtime positive-control。
- **结论/评级**：U-06 对 chat.py standalone 与 rescue2 运行确认，维持 Medium。边界是 worker 已处于无限 idle wait 时新 Outbox 无法唤醒；后续 peer challenge、ACK、listener event 或重启可能唤醒，当前证据证明 retry scheduling/liveness 缺陷，不证明 Outbox 数据丢失。
- **Artifact**：[u06-outbox-wake-log](https://github.com/shua00/rebackmyphone3/actions/runs/50177753808/artifacts/17172846800)，ID `17172846800`，SHA-256 `0e45c5a5b77487aef25ac746d8988e57c6c03b8e9bda0b387e2a31b174fc5694`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；`build.yml` 未触发。
- **下一门槛**：继续全量验证 U-07（server2 recovery worker stop_event / executor / HTTP socket shutdown 生命周期）；U-06 暂不单独修复，留待全量验证后统一根因归并和修复设计。


## 52. U-07 server2 recovery worker / shutdown 生命周期验证完成（2026-12-18）

- **第十四阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_FOURTEENTH_STAGE_U07_SERVER2_SHUTDOWN_20261218.md`，提交 `2d0939dcf0e710e2cb7c00a033e7dac1e3a80a32`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；server2.py blob `a34de7b1cd28ce62858fb3b355f7296106b540ef`；lan_p2p_core.py blob `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：`tests/test_u07_server2_shutdown_lifecycle.py`；专用 workflow `.github/workflows/u07-server2-shutdown-audit.yml`；marker `.audit/U07_SERVER2_SHUTDOWN_RUN`。
- **最终 Run**：[50178007174](https://github.com/shua00/rebackmyphone3/actions/runs/50178007174)，head SHA `4b58ce98e88067e4e9886c4362332ffb84084eb9`，`completed / success`。唯一 Job 所有步骤成功。
- **测试结果**：Python 3.13.18；py_compile 成功；`Ran 4 tests in 0.929s / OK`。覆盖真实 recovery loop 等待、真实 signal handler、supervisor 调用参数，以及 start_server 资源清理源码检查。
- **确认事实**：worker 在 wait(None) 时仅设置 stop event 不会退出；signal handler 关闭 UDP socket但不唤醒 recovery event；supervisor 未传 stop_event；start_server 没有显式关闭 HTTP server socket 或 shutdown executor 的 finally 路径。
- **证据边界**：尚未在独立 OS 进程中注入真实 SIGTERM/CTRL_BREAK，也未验证活跃 HTTP 请求 drain 和实际进程退出时延。故 U-07 维持 Medium，不夸大为所有部署必然无法退出。
- **Artifact**：[u07-server2-shutdown-log](https://github.com/shua00/rebackmyphone3/actions/runs/50178007174/artifacts/17173601740)，ID `17173601740`，SHA-256 `f1918d18a1cae308f219ac6077c22dd5a195301d8b792f68ec6decc098cc3dc2`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；`build.yml` 未触发。
- **下一门槛**：继续验证 U-08（server2 对 active chat.ack 无条件覆写 peer_type/service_id）；U-07 暂不单独修复，留待全量验证后统一根因归并和修复设计。


## 53. U-08 server2 chat.ack peer identity 覆写运行验证完成（2026-12-18）

- **第十五阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_FIFTEENTH_STAGE_U08_ACK_IDENTITY_20261218.md`，提交 `206637ef4c6f21e928485de56a20e233f4feed0c0`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；server2.py `a34de7b1cd28ce62858fb3b355f7296106b540ef`；core `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：`tests/test_u08_server2_ack_identity.py`；专用 workflow `.github/workflows/u08-server2-ack-identity-audit.yml`；marker `.audit/U08_SERVER2_ACK_IDENTITY_RUN`。
- **最终 Run**：[50178321236](https://github.com/shua00/rebackmyphone3/actions/runs/50178321236)，head SHA `4ef6c3686a6d30e96fda27e8eca60af63ff0c839`，`completed / success`。唯一 Job 所有步骤成功。
- **测试结果**：Python 3.13.18；py_compile 成功；`Ran 2 tests in 0.275s / OK`。真实 server2 `_handle_authenticated_v2_packet()` + SQLite Outbox/active route：有效 rescue2 ACK 被接受后，peer identity 从 `rescue2 / sender_peer_id` 改写为 `android / android-main`；Android positive control 保持正确。
- **夹具校准**：首轮 Run `50178237514` 使用无效 rescue2 service_id；协议要求非 Android 的 `service_id == sender_peer_id`。修正后完整重跑通过，未改生产逻辑。
- **结论/评级**：U-08 运行确认，Medium。确认的是有效非 Android active peer ACK 造成身份字段污染，可能影响 Android-only recipient filtering；不是未认证 ACK 绕过。
- **Artifact**：[u08-server2-ack-identity-log](https://github.com/shua00/rebackmyphone3/actions/runs/50178321236/artifacts/17174415812)，ID `17174415812`，SHA-256 `b21f74242a68cbd11809efe2ce0b5750860a6d84af2968f6e3ea3fcd628eb9be`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；`build.yml` 未触发。
- **下一门槛**：继续验证 U-09（rescue2 诊断上传在 token 校验前读取完整 Content-Length body，且缺少压缩/解压后大小上限）；U-08 暂不单独修复，留待全量验证后统一根因归并和修复设计。


## 54. U-09 rescue2 诊断上传请求体与解压限制验证完成（2026-12-18）

- **第十六阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_SIXTEENTH_STAGE_U09_RESCUE2_UPLOAD_LIMITS_20261218.md`，提交 `4793f00fa54f547c0916c7fde2a418584069df7a`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；rescue2.py blob `9a2b02abc64fb269cf55671d75c0fcb3c63207f3`。
- **测试实现**：`tests/test_u09_rescue2_upload_limits.py`；专用 workflow `.github/workflows/u09-rescue2-upload-limits-audit.yml`；marker `.audit/U09_RESCUE2_UPLOAD_LIMITS_RUN`。
- **最终 Run**：[50178914368](https://github.com/shua00/rebackmyphone3/actions/runs/50178914368)，head SHA `85fa21a685dcc122fd13b105477c32a0afbb8dd6`，`completed / success`。唯一 Job 所有步骤成功。
- **测试结果**：Python 3.13.18；py_compile 成功；`Ran 4 tests in 0.117s / OK`。真实 `LogReceiver._handle_upload_log()` 验证未授权请求先完整读取 body 再 403；超大 Content-Length 直接传入 read；授权 gzip 完整解压并保存；真实 ZIP classifier 访问高压缩比大 member 时没有大小上限。
- **授权兼容性**：合法 token 的普通 gzip 日志上传仍返回 HTTP 200 并写入解压后的原始数据；诊断 ZIP完整 schema 的兼容性未在本阶段单独构造测试包验证。
- **线程并发边界**：接收器使用 `ThreadingHTTPServer`，并发请求分别处理；无界读取/解压可叠加资源消耗。测试未进行破坏性内存耗尽或确定 DoS 阈值。
- **夹具边界**：1.5GB Content-Length 使用 fake reader 验证传参，不分配 1.5GB；gzip/ZIP使用小型压缩样本验证无上限逻辑。
- **结论/评级**：U-09 运行确认，Medium。LAN可达性受主机防火墙/网络边界影响；本阶段不证明公网可达，也不量化耗尽阈值。
- **Artifact**：[u09-rescue2-upload-limits-log](https://github.com/shua00/rebackmyphone3/actions/runs/50178914368/artifacts/17174142040)，ID `17174142040`，SHA-256 `acbb557e132a088c84996a807cc707560f674bf58267becb4e7cd2bf3d3be857`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；`build.yml` 未触发。
- **下一门槛（已按统一矩阵校正）**：U-10 实际对应 Android 分片窗口边界选择性重传（Gemini 03-004），不是 upload receiver/report handler；现已由第十七阶段验证。U-09 暂不单独修复，留待全量验证后统一根因归并和修复设计。


## 55. U-10 Android 分片窗口边界选择性重传验证完成（2026-12-18）

- **第十七阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_SEVENTEENTH_STAGE_U10_FRAGMENT_WINDOW_20261218.md`，提交 `c5a422e5bb8592616ee1df39b36c0dfb1b1336b2`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanChatFragmentWindowPolicy.java` blob `2221dd8965d46cc5d5b19d4da51a5eaffa1edcd2`；`LanChatFragmentRetryDispatcher.java` blob `649563616d40531976c8fff3ac7dcb543b282d4f`；`TrackingService.java` blob `8aeaad3e948101b33b96a433397d3ed4d30f9d61`。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanChatFragmentWindowAuditTest.java`；专用 workflow `.github/workflows/u10-fragment-window-audit.yml`；marker `.audit/U10_FRAGMENT_WINDOW_RUN`。
- **最终 Run**：[50179242652](https://github.com/shua00/rebackmyphone3/actions/runs/50179242652)，head SHA `855f5d1d745752fa827c383029e6e4c874ef84ad`，`completed / success`。JDK17、Gradle8.4；仅运行目标 ` :app:testDebugUnitTest`。
- **JUnit 结果**：4 tests、0 failures、0 errors、0 skipped。bitmap `1111111101000000` 实际返回并由 production retry dispatcher 发送 `[8,10,11,12,13,14,15]`；选择性重传预期应仅为 `[8]`。fresh window `1111111100000000` 正向对照仍发送 `[8..15]`；interior-hole 正向对照保持选择性。
- **结论/评级**：U-10 运行确认，Medium。是窗口边界上的冗余重传/带宽放大，不证明消息损坏或 ACK 丢失。未来修复必须保留 fresh window 的首次发送行为，不能简单删除整个边界分支。
- **Artifact**：[u10-fragment-window-audit-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50179242652/artifacts/17174527498)，ID `17174527498`，SHA-256 `bd34313ad5f2d44f51be15c35b015f2a3081b78ad5cb87f61c670dbdc07848b3`，保留至 2026-12-31。
- **证据边界**：运行真实 policy 与 retry dispatcher；TrackingService 调用链静态核对。未启动 Android service/UDP 真机，不做APK构建。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-11（Android fragment ACK 竞争导致发送前 gate 跳过但外层按 message-level ACK 退款，可能零发包消耗 attempt）；U-10 暂不单独修复，留待全量验证后统一根因归并和修复设计。


## 56. U-11 Android fragment ACK / attempt reservation 竞争验证完成（2026-12-18）

- **第十八阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_EIGHTEENTH_STAGE_U11_FRAGMENT_ATTEMPT_REFUND_20261218.md`，提交 `53ae9ebfe56db25806b7be0e9d26ba7890c713c7`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanChatStore.java`、`TrackingService.java`、`LanChatTargetDispatchCoordinator.java`、`LanChatTargetDatagramDispatcher.java` 的审计基线内容未改。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanChatFragmentAttemptRefundAuditTest.java`；专用 workflow `.github/workflows/u11-fragment-attempt-refund-audit.yml`；marker `.audit/U11_FRAGMENT_ATTEMPT_REFUND_RUN`。
- **最终 Run**：[50180280941](https://github.com/shua00/rebackmyphone3/actions/runs/50180280941)，head SHA `d6369a91259958641e71e13db57fd7b188bd3923`，`completed / success`。JDK17、Gradle8.4，目标 Android JUnit 任务完成。
- **JUnit 结果**：3 tests、0 failures、0 errors、0 skipped。真实 SQLite Store + target dispatch coordinator/gate：在初始位图快照 `00` 后、实际发送 gate 前写入两个 fragment ACK；两个 datagram callback 均被 gate 跳过，零发包，但 target 仍为非 final-ACK，`attempt_count=1` / `attempt_reserved`。最终 message-level ACK 正向对照可成功退还精确 reservation。
- **主/备用路径证据边界**：运行测试覆盖真实 Store 与共用 target gate；TrackingService primary/fallback fragment helper 均调用该 gate，外层仅在 message-level `isTargetAcked()` 为真时 refund，此调用关系通过源码核对。未把测试表述为直接运行私有 TrackingService primary/fallback helper。
- **CI 校准**：Run `50179802775` 因 Robolectric android-all 下载 HTTP429 失败；Run `50180110312` 因 Maven Central POM parent `org.ow2:ow2:1.5` 解析失败；均非测试断言失败。第三次 Run `50180280941` 成功，未放宽断言或修改 runtime。
- **结论/评级**：U-11 在 Store/dispatch gate 集成边界运行确认，TrackingService primary/fallback 退款条件源码确认，Medium。证据说明 ACK 竞争可能在没有实际 UDP 发送时消耗一次 attempt。
- **Artifact**：[u11-fragment-attempt-refund-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50180280941/artifacts/17172933900)，ID `17172933900`，SHA-256 `1bc1b5239e47593cfc44c077404586421cf44c7fd2a75fe83169e315bcb2062b`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续按统一矩阵验证 U-12；U-11 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 57. U-12 Android fragment-session 全局配额 / sender 隔离验证完成（2026-12-18）

- **第十九阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_NINETEENTH_STAGE_U12_FRAGMENT_SESSION_QUOTA_20261218.md`，提交 `58c8773b9316981b8d77f35eafa94d9ccc884154`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanChatStore.java` blob `ab27b72feb19eb1219dd2b907f9380a5ddede8fc`。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanChatFragmentSessionQuotaAuditTest.java`；专用 workflow `.github/workflows/u12-fragment-session-quota-audit.yml`；marker `.audit/U12_FRAGMENT_SESSION_QUOTA_RUN`。
- **最终 Run**：[50180722164](https://github.com/shua00/rebackmyphone3/actions/runs/50180722164)，head SHA `6bb400e237c3d84fc4b8847fed8b3054de12b7b2`，`completed / success`。JDK17、Gradle8.4，目标 Android JUnit 任务完成。
- **JUnit 结果**：2 tests、0 failures、0 errors、0 skipped。实际 SQLite Store 中单个 sender 创建 32 个不同 message session 后，第二个 sender 的合法新 session 返回 `rejected`，表中仍只有一个 sender；30min TTL 到期后，新 sender 的请求先清理过期记录并成功插入。
- **结论/评级**：U-12 运行确认，Medium。认证共享密钥 Peer 可耗尽全局 32 槽位并暂时阻断其他 Peer 新分片会话；不是未认证攻击。未量化真机资源消耗或实时 UDP 并发影响。
- **Artifact**：[u12-fragment-session-quota-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50180722164/artifacts/17174793693)，ID `17174793693`，SHA-256 `8deecaa6e10cfce633b65e96ed257d6f37a9248ad3fb6d84c81d90bef20e528f`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续按统一矩阵验证 U-13（Android JSON decode 对顶层对象后的尾随垃圾/非标准语法与 Python 严格解析差异）；U-12 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 58. U-13 Android/Python JSON parser strictness 差异验证完成（2026-12-18）

- **第二十阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTIETH_STAGE_U13_JSON_STRICTNESS_20261218.md`，提交 `32cb2871bc0a236bcde50cf17077a5c67a3661a4`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanP2pProtocol.java` blob `eef7d89ecad8c7ec38fef49a1863a05103362925`。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanP2pJsonStrictnessAuditTest.java`、`tests/test_u13_python_json_strictness.py`；专用 workflow `.github/workflows/u13-json-strictness-audit.yml`；marker `.audit/U13_JSON_STRICTNESS_RUN`。
- **最终 Run**：[50181245519](https://github.com/shua00/rebackmyphone3/actions/runs/50181245519)，head SHA `0d185a6aeb595d797cba5b9ed01179bd76641b7c`，`completed / success`。Android API30/34 JUnit 6 executions 全通过；Python3.13 strict parser 2/2 通过。
- **验证事实**：使用真实 `LanP2pProtocol.encode/decode` 和有效 HMAC：Android 接受完整签名 packet、追加 trailing garbage 的 packet、将 JSON 双引号改为单引号的 packet；Python `json.loads` 对 trailing data 与 single-quoted JSON 均拒绝。
- **结论/评级**：U-13 跨端解析严格度差异运行确认，Medium 暂定。明确不是 HMAC bypass/认证伪造：未修改任何语义字段，Android 对解析后的规范对象验证 HMAC，尾随字节被忽略。
- **Artifact**：[u13-json-strictness-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50181245519/artifacts/17173944474)，ID `17173944474`，SHA-256 `70a7e63aaca9b568b2451efd6e390ee682019fc31c13a7187913570b0623dc5b`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-14（Android JSON recursive validation 缺少显式嵌套深度上限，StackOverflowError 是否可在协议包大小限制内触发并逃逸现有 Exception catch）；U-13 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 59. U-14 Android JSON nesting depth bounded-packet 负向复现完成（2026-12-18）

- **第二十一阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_FIRST_STAGE_U14_JSON_DEPTH_20261218.md`，提交 `cd8a8fcdf079dfc0fb55b343226c8a70c933171f`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanP2pProtocol.java` blob `eef7d89ecad8c7ec38fef49a1863a05103362925`；`TrackingService.java` blob `8aeaad3e948101b33b96a433397d3ed4d30f9d61`。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanP2pJsonDepthAuditTest.java`；专用 workflow `.github/workflows/u14-json-depth-audit.yml`；marker `.audit/U14_JSON_DEPTH_RUN`。
- **最终 Run**：[50182526704](https://github.com/shua00/rebackmyphone3/actions/runs/50182526704)，head SHA `49f53064c159f6289e569cbb59d6d654087b5044`，`completed / success`。JDK17、Gradle8.4；4/4 JUnit execution 通过（API30/34 各跑数组与对象深度样本）。
- **输入边界**：有效 HMAC 签名的 530 层嵌套数组与 175 层嵌套对象均不超过 1200 bytes，真实 `LanP2pProtocol.decode()` 完整解析并完成 HMAC 验证，没有 StackOverflowError。
- **首轮实验**：540 层无 auth 数组样本也未触发 StackOverflow，但由于缺少有效 HMAC，不足以覆盖 canonical/HMAC 递归路径；最终结论以第三轮有效签名测试为准。第二轮为将测试从无签名 parse/validation 路径提升到完整签名路径的中间版本。
- **结论/评级校准**：U-14 的“1200-byte 内可触发 StackOverflow”在 Robolectric API30/34 host JVM 环境未复现；源码仍无显式 max-depth，且 `catch(Exception)` 不捕获 Error，但不能宣称生产崩溃。降为 Pending / Low 防御性建议，等待真实 ART/OEM listener thread 测试。
- **Artifact**：[u14-json-depth-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50182526704/artifacts/17176166429)，ID `17176166429`，SHA-256 `893827c26b3c2d628299c651ebdb4d5ee39132375e0036dfa8c2823912c8dd8d`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-15（认证广播 challenge nonce 在 expected_peer_id 为空时的重复消费与 endpoint 更新语义）；U-14 不进入确认漏洞清单，除非真机 ART 复现 StackOverflow。


## 60. U-15 broadcast peer.challenge nonce reuse / endpoint update 验证完成（2026-12-18）

- **第二十二阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_SECOND_STAGE_U15_CHALLENGE_REUSE_20261218.md`，提交 `ab0fac7a62ca29b137531f31ab475b8c9311ae5e`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanPeerChallengeAckPolicy.java` 与 `TrackingService.java` 审计基线内容未改。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanPeerChallengeReplayAuditTest.java`；专用 workflow `.github/workflows/u15-broadcast-challenge-reuse-audit.yml`；marker `.audit/U15_BROADCAST_CHALLENGE_REUSE_RUN`。
- **最终 Run**：[50183310549](https://github.com/shua00/rebackmyphone3/actions/runs/50183310549)，head SHA `5ddaf6e944d91d66c6c5dcdffeded3def90ff7ba`，`completed / success`。JDK17、Gradle8.4；3/3 JUnit tests 通过。
- **验证事实**：同一 broadcast challenge state（expectedPeerId=null）对同一 peer 的两个不同 source IP 均返回 ACCEPT；真实 `LanChatStore.upsertPeer()` 第二次调用将 peer-wide endpoint 覆盖为第二个地址。正向对照：同一 broadcast challenge 可收集两个不同 peer；directed challenge 仍严格匹配 peer+endpoint。
- **生命周期证据**：TrackingService 只对 directed challenge 立即移除 nonce；broadcast challenge 的 pending map/latch 保留至 `PEER_CHALLENGE_TIMEOUT_MS=2500ms` 定时清理。first ACK 的 `latch.countDown()` 不会删除 pending nonce。
- **结论/评级**：机制确认但影响条件化，Medium/Pending。要求发送方持有共享 LAN secret 且在 2.5s live window 内；same-peer 多 endpoint/roaming 是否应允许同 nonce 多次 endpoint 更新仍需产品语义定界。不能描述为未认证攻击。
- **Artifact**：[u15-broadcast-challenge-reuse-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50183310549/artifacts/17177071259)，ID `17177071259`，SHA-256 `f5d1f33dd0a6ad3b350284ce4396aaa199cf3507680e4abd3b44420e7f80bce8`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-16（bool 型存储 API 折叠业务拒绝与 SQLite/磁盘异常，调用方无法区分）；U-15 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 61. U-16 Python bool storage API 业务拒绝/SQLite 故障语义验证完成（2026-12-18）

- **第二十三阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_THIRD_STAGE_U16_STORAGE_ERRORS_20261218.md`，提交 `02f0798b4e8297840a22a70eb0f851bf080f2693`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`lan_p2p_core.py` blob `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：`tests/test_u16_storage_error_semantics.py`；专用 workflow `.github/workflows/u16-storage-error-semantics-audit.yml`；marker `.audit/U16_STORAGE_ERROR_SEMANTICS_RUN`。
- **最终 Run**：[50183949441](https://github.com/shua00/rebackmyphone3/actions/runs/50183949441)，head SHA `7bc4d796aa5dfc0480329de2efbd126a246cb119`，`completed / success`。Python3.13.18；py_compile 成功；6/6 tests 通过。
- **运行确认**：`record_peer`、`remember_peer_challenge`、`complete_peer_challenge`、`acknowledge_outgoing_message`、`record_successful_send_endpoint` 五个 API 均将真实 SQLite open/missing-table failure 与业务拒绝统一返回 False。正向对照 `ensure_outbox_retry_schema` 在不可用 DB 路径抛出 `LanP2PStorageError`。
- **结论/评级**：U-16 运行确认，Medium/Low。当前多数路径 fail-closed，主要影响故障分类、退避重试、运维可观测性；未模拟真实磁盘满或持续 lock contention。
- **Artifact**：[u16-storage-error-semantics-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50183949441/artifacts/17176832391)，ID `17176832391`，SHA-256 `c3411c300dc2e42e4685632291521e7283235f615dc44feddd630cb015e6f74e`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-17（Python Outbox schema 初始化、legacy migration 与恢复 worker 入口的 schema readiness 契约）；U-16 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 62. U-17 Android Point-to-Point interface filter / selector 调用链核验完成（2026-12-18）

- **第二十四阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_FOURTH_STAGE_U17_P2P_INTERFACE_20261218.md`，提交 `663fa7cee46abc479ddd7e126a8000cf91a41cf8`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanNetworkPath.java` blob `d8a4fdcc0358904899659198ab8d3def6414219b`；`TrackingService.java` blob `8aeaad3e948101b33b96a433397d3ed4d30f9d61`；`lan_p2p_network_paths.py` source control verified.
- **测试实现**：`tests/test_u17_point_to_point_filter.py`；专用 workflow `.github/workflows/u17-point-to-point-filter-audit.yml`；marker `.audit/U17_POINT_TO_POINT_FILTER_RUN`。
- **最终 Run**：[50184493207](https://github.com/shua00/rebackmyphone3/actions/runs/50184493207)，head SHA `5672f0a582bbb0e3fe37b8f32779398f96245980`，`completed / success`；3/3 source-contract tests 通过。
- **源码/调用链事实**：Android enumerator 只过滤 down/loopback 与不可用 IPv4，不调用 `NetworkInterface.isPointToPoint()`；Python counterpart 显式排除 `pointopoint`。TrackingService 将 unrepresented candidates 传入 `LanTransferPathSelector`，仅排除被 ConnectivityManager 标记为 CELLULAR/VPN 的接口；唯一完整 private IPv4 local candidate 可被 selector 接受。
- **证据边界**：测试为 source-contract/static call-chain，不是对真实 NetworkInterface 实例的动态注入；尚未在目标 OEM/API 设备上证明存在 UP private-IPv4 P2P interface，也未测量实际路由/广播影响。
- **结论/评级**：U-17 源码与候选调用链确认，Medium/Pending。不能描述为已观测的生产 tunnel traffic leak。
- **Artifact**：[u17-point-to-point-filter-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50184493207/artifacts/17177280937)，ID `17177280937`，SHA-256 `e5dadf13f90eef20f7a8b247c7f46781913b98fa736997c2f3f75d0abfcb9ca5`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-18（message_id 控制字符校验与日志/存储/跨端协议语义边界）；U-17 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 63. U-18 message_id C0/C1 控制字符跨端 codec 验证完成（2026-12-18）

- **第二十五阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_FIFTH_STAGE_U18_MESSAGE_ID_CONTROLS_20261218.md`，提交 `d5aa17927704ccb44fa6ccb2ed59dc90bfabe0d7`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanP2pProtocol.java` blob `eef7d89ecad8c7ec38fef49a1863a05103362925`；`lan_p2p_core.py` blob `b027656adec09dc84125783fd5ac9105fa62fb09`。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanP2pMessageIdControlAuditTest.java`、`tests/test_u18_message_id_controls.py`；专用 workflow `.github/workflows/u18-message-id-controls-audit.yml`；marker `.audit/U18_MESSAGE_ID_CONTROLS_RUN`。
- **最终 Run**：[50184796764](https://github.com/shua00/rebackmyphone3/actions/runs/50184796764)，head SHA `de02612b713c65597ee1ba34edaa2770a4682b0a`，`completed / success`。Android API30/34 4/4 JUnit execution 通过；Python3.13 2/2 通过。
- **验证事实**：Android/Python 真实 codec 均接受 chat.message message_id 中 U+0001/U+001F/U+007F/U+0085；两端 peer_id validator 对相同控制字符均拒绝。不是跨端差异，也不是认证绕过。
- **结论/评级**：U-18 跨端运行确认，Low。属于 message ID schema hardening 不一致；日志/诊断下游影响未独立复现。
- **Artifact**：[u18-message-id-controls-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50184796764/artifacts/17176407626)，ID `17176407626`，SHA-256 `ed79fcfd55df32622478fda85c0844b32bff1db976deecc906d387226a20bf85`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-19（RouteBinding accessor 只检查 listenerGeneration，未直接比较完整 PathVersion；需区分 API 契约局部缺口与 TrackingService 发送边界二次校验是否足够）；U-18 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 64. U-19 RouteBinding accessor / PathVersion 完整性核验完成（2026-12-18）

- **第二十六阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_SIXTH_STAGE_U19_PATHVERSION_ACCESSOR_20261218.md`，提交 `3ea71c42ead7c078cc8223508b214b256f62937e`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanChatPathRegistry.java` source baseline verified；`TrackingService.java` blob `8aeaad3e948101b33b96a433397d3ed4d30f9d61`。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanPathVersionAccessorAuditTest.java`；专用 workflow `.github/workflows/u19-path-version-accessor-audit.yml`；marker `.audit/U19_PATH_VERSION_ACCESSOR_RUN`。
- **最终 Run**：[50185394258](https://github.com/shua00/rebackmyphone3/actions/runs/50185394258)，head SHA `feeddeb968e9a47f6807214d7824293498346557`，`completed / success`。JDK17、Gradle8.4；1/1 JUnit 通过。
- **运行确认**：同一路径 fingerprint + 同 numeric generation，但 serviceEpoch 不同的 listener replacement 后，旧 binding 的 `isCurrentAndUsable()` 仍 true；`registry.isCurrentBinding()` 正确 false。
- **调用链校准**：TrackingService fallback、send binding、route admission、commit binding 等主要路径均在弱 accessor 后执行 `isCurrentBinding()`；`LanAdaptiveRouteSelector` 也按 registry 完整检查过滤候选。未发现当前 send boundary 只依赖弱 accessor 的路径。
- **结论/评级**：U-19 API 契约局部缺口运行确认，Low。属于防止未来调用者误用的 API/documentation/test hardening，不是当前已证实 stale-route payload send 漏洞。
- **Artifact**：[u19-path-version-accessor-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50185394258/artifacts/17176654986)，ID `17176654986`，SHA-256 `7c4da584618af8e2bba5febdf5cd65e162ee3d998a1de4e306e795f559533539`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-20（snapshotFingerprint 使用分隔符拼接而非无歧义编码；检查实际 Android interfaceName/Network 字符集是否存在可达碰撞）；U-19 暂不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 65. U-20 snapshotFingerprint 分隔符碰撞可达性核验完成（2026-12-18）

- **第二十七阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_SEVENTH_STAGE_U20_FINGERPRINT_COLLISION_20261218.md`，提交 `c1ba584207d662a1649eef2db040ba82fd318de6`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanPathIdentity.java`、`LanNetworkPath.java`、`LanPathLifecycle.java`、`LanPathGenerationRegistry.java`、`LanChatListenerKey.java`、`LanChatPathRegistry.java` 与 `lan_p2p_network_paths.py` 均按固定审计基线核对。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanSnapshotFingerprintAuditTest.java`；专用 workflow `.github/workflows/u20-snapshot-fingerprint-audit.yml`；marker `.audit/U20_SNAPSHOT_FINGERPRINT_RUN`。
- **最终 Run**：[50186631496](https://github.com/shua00/rebackmyphone3/actions/runs/50186631496)，head SHA `172c4130616c8f29f9fe4dcd5ba1e533fe5a14b7`，`completed / success`。JDK17、Gradle8.4；测试任务和唯一 job 全部成功。
- **执行覆盖**：4 个 JUnit 方法；Robolectric 配置 API30/34。包含 Linux 15-byte interfaceName 样本（含允许出现的 `|`）、448 个 path snapshot 组合唯一性、Android Network rendering、Lifecycle PathIdentity/PathVersion 与 ListenerKey 隔离、snapshot-only change 保持 PathGeneration。
- **源码结论**：PathGeneration map 使用结构化 `LanPathIdentity`，不依赖 fingerprint；ListenerKey 和 PeerRoute 子 map 使用 pathFingerprint，因此若有真实碰撞会影响 listener/route 分离。当前 Android 可达字段约束（Network 标识、15-byte 接口名、数字 IPv4/prefix/broadcast）下未发现可构造的跨字段碰撞。Python counterpart 使用字段化 dataclass，无同类 fingerprint 拼接。
- **评级校准**：U-20 从“形式确认/待验证”校准为 **Low / Not substantiated**；分隔符拼接可作为未来维护风险，但没有证据表明当前可达输入可造成 PathIdentity、Listener Lease 或 PeerRoute 混淆。未计入已确认运行时漏洞。
- **Artifact**：[u20-snapshot-fingerprint-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50186631496/artifacts/17177671600)，ID `17177671600)，SHA-256 `9e81d75951b48961327d275074f7ee350d7dc245235fc020562c050e0abff7ce`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-21（`getOnlyFreshPeerRouteBinding` 与 Lifecycle 超限异常原子回滚/状态不变量）；U-20 不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 66. U-21 only-fresh route binding / Lifecycle 容量原子性直接测试完成（2026-12-18）

- **第二十八阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_EIGHTH_STAGE_U21_ROUTE_LIFECYCLE_ATOMICITY_20261218.md`，提交 `e9ebe639a6246dc24783e31997bb5f389e4bf7a4`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanChatPathRegistry.java`、`LanPathLifecycle.java`、`LanPathGenerationRegistry.java` source blobs 均与基线一致。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanOnlyFreshPeerRouteBindingAuditTest.java`、`app/src/test/java/com/example/devicefinder/LanPathLifecycleCapacityAtomicityAuditTest.java`；专用 workflow `.github/workflows/u21-route-lifecycle-audit.yml`；marker `.audit/U21_ROUTE_LIFECYCLE_RUN`。
- **最终 Run**：[50187148993](https://github.com/shua00/rebackmyphone3/actions/runs/50187148993)，head SHA `fa474defe5a1b9fa4172b3ffb3f21497c5e9efa9`，`completed / success`。JDK17、Gradle8.4；6 个 JUnit 方法所在测试任务通过，唯一 job 所有步骤终态 success。
- **运行事实**：getOnlyFreshPeerRouteBinding 对唯一 fresh unicast path 返回匹配 listener/route binding；零路径/多 unicast path/过期 route 返回 null；broadcast ingress 不计为第二条 unicast path；多路径时显式 path lookup 仍可用。Lifecycle 在 1024 identity cap 下拒绝新增 identity 时，current Snapshot、revision、tracked count、全部原 PathVersion 不变；超限初始 plan 不产生任何 tracked identity。
- **结论/评级**：U-21 本轮测试缺口已关闭，Low / Test coverage gap closed；不是已确认 runtime defect。未覆盖 generation Long.MAX_VALUE retirement overflow、并发压力、TrackingService 真实发送链或真机 UDP。
- **Artifact**：[u21-route-lifecycle-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50187148993/artifacts/17176903719)，ID `17176903719`，SHA-256 `f59638983e15d61af400a8aef52d89a55a264724089034d51e1dcfbaa6a8a932`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-22（legacy `setTargets` pending state 与非零 discovery deadline 的字段一致性及调度器可达影响）；U-21 不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 67. U-22 legacy setTargets pending/deadline 状态不一致与调度影响核验完成（2026-12-18）

- **第二十九阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_TWENTY_NINTH_STAGE_U22_LEGACY_SET_TARGETS_DEADLINE_20261218.md`，提交 `b30961f54cb976b7f9a960fce81c1850ccbe91f3`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanChatStore.java` blob `ab27b72feb19eb1219dd2b907f9380a5ddede8fc`；`TrackingService.java` blob `8aeaad3e948101b33b96a433397d3ed4d30f9d61`。
- **测试实现**：`app/src/test/java/com/example/devicefinder/LanChatLegacySetTargetsDeadlineAuditTest.java`；专用 workflow `.github/workflows/u22-legacy-set-targets-deadline-audit.yml`；marker `.audit/U22_LEGACY_TARGETS_DEADLINE_RUN`。
- **最终 Run**：[50187655069](https://github.com/shua00/rebackmyphone3/actions/runs/50187655069)，head SHA `d4048c1cce483900a691cb83d1bb7a629c774a55`，`completed / success`。JDK17、Gradle8.4；3 个 JUnit 方法，Robolectric API30/34 配置，测试任务和唯一 job 全部成功。
- **运行确认**：legacy `setTargets()` 首次写 target 时可先写非零 deadline，再把 outbox state 设为 pending。真实 SQLite 测试确认 `getNextDiscoveryDeadlineMs()` 不调度它、finalizer 不结算、`beginOrReadDiscoveryWindow()` 返回 CLOSED；pending row 仍被 loadPending 读取、可 markAttempt 并 ACK 到 delivered。重复 setTargets 不扩大冻结收件人；新路径 `enqueueWithRecipientSnapshot()` 正向对照保持 pending deadline=0。
- **调用链校准**：TrackingService 的 `initializeLanChatRecipientSnapshot()` 调用 setTargets 仅位于 legacy SharedPreferences migration；正常 current snapshot path 使用 enqueueWithRecipientSnapshot。Discovery timer/finalizer、beginOrRead 与 isDiscoveryPending 均以 state=discovery_pending 为准，stale deadline 不进入调度。
- **结论/评级**：字段不一致机制运行确认，但未发现调度/发送/ACK 功能影响；Low / stale metadata consistency，不计入已确认运行时交付漏洞。
- **Artifact**：[u22-legacy-targets-deadline-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50187655069/artifacts/17177622461)，ID `17177622461`，SHA-256 `50fbe293b4dd99f2a68e1a023eee06e7a5ca8f78c3999067fab2436f72eb9a91`，保留至 2026-12-31。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。
- **下一门槛**：继续验证 U-23（`persist_outgoing_message` 的 schema 初始化前置条件及全部 service startup/worker 调用路径是否先 ensure schema）；U-22 不单独修复，留待全量验证后统一根因归并与集中修复设计。


## 68. U-23 Python Outbox / lan_peers schema bootstrap 前置条件核验完成（2026-12-18）

- **第三十阶段报告**：docs/audit-reviews/GEMINI_AUDIT_THIRTIETH_STAGE_U23_OUTBOX_SCHEMA_BOOTSTRAP_20261218.md，提交 115545d1f48ebf1acb7c170c3e9ceb8b19029595。
- **固定源码基线**：b8e3a2d1e84d850856a184c63b5b1957d8258354；lan_p2p_core.py blob b027656adec09dc84125783fd5ac9105fa62fb09；chat.py blob d76f66c22f6c279730bf5843bfc17bb5a48fa8dd；rescue2.py blob 9a2b02abc64fb269cf55671d75c0fcb3c63207f3；server2.py blob a34de7b1cd28ce62858fb3b355f7296106b540ef。
- **测试实现**：tests/test_u23_schema_bootstrap_audit.py；专用 workflow .github/workflows/u23-outbox-schema-bootstrap-audit.yml；marker .audit/U23_OUTBOX_SCHEMA_BOOTSTRAP_RUN。
- **首轮测试失败**：Run 50188115289，原因是 AST 测试错误选择调用 worker starter 的 UDP startup function，未定位实际 _start_v2_recovery_retry_worker 函数；不是 runtime test failure。
- **最终 Run**：[50188200695](https://github.com/shua00/rebackmyphone3/actions/runs/50188200695)，head SHA c82f24a59d91ef4ad93c3454e21b1b22f125bddb，completed / success。Python3.12.16，3 tests / OK，唯一 job 所有步骤终态 success。
- **运行事实**：新 SQLite DB 上 persist_outgoing_message() 创建 outbox/outbox_targets 但不创建 lan_peers；未 ensure 就直接 due-peer scan 会抛 LanP2PStorageError；ensure 后 scan 正常。AST 验证 chat.py/rescue2.py/server2.py 均在 listener bind/publish 后、worker start 前 ensure，worker 自身也在 recovery scan 前 retry ensure。
- **结论/评级**：API schema precondition 确认，但当前三个服务生产调用链满足；Low / schema bootstrap contract verified，不是已确认运行时故障。
- **Artifact**：[u23-schema-bootstrap-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50188200695/artifacts/17178676193)，ID 17178676193，SHA-256 9aa699ccd46386b760a87d93e6bdb117ce49771a6aa494337551fd97bb566a31，保留至 2027-01-01。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 build.yml 未触发。
- **下一门槛**：继续验证 U-24（Listener READY accessor 是否直接校验 ResourceOwner 活性，以及 TrackingService 就绪门禁是否补足 owns/lease/PathVersion 校验）；U-23 不单独修复，留待全量验证后统一根因归并。


## 69. U-24 Listener READY accessor / ResourceOwner 活性边界核验完成（2026-12-18）

- **第三十一阶段报告**：docs/audit-reviews/GEMINI_AUDIT_THIRTY_FIRST_STAGE_U24_LISTENER_READY_OWNER_20261218.md，提交 a8096d2c030166430a85cf76e1aa598ec3822950。
- **固定源码基线**：b8e3a2d1e84d850856a184c63b5b1957d8258354；LanChatListenerInstance.java blob 9f87e93ef14a029d2149c948dcd5cc21e810a4f1；LanChatListenerRuntime.java blob 0e622ca4365b0b96f082c2dde5ffa5a206b61c6d；LanPathResourceOwner.java blob 5ab293933aad8bab9ec5933c6ad260bbb0c5b5e9；TrackingService.java 以固定基线核验。
- **测试实现**：app/src/test/java/com/example/devicefinder/LanListenerReadyResourceOwnerAuditTest.java；tests/test_u24_listener_ready_owner_audit.py；专用 workflow .github/workflows/u24-listener-ready-owner-audit.yml；marker .audit/U24_LISTENER_READY_OWNER_RUN。
- **首轮 Run**：50188624726，Gradle 在配置阶段从 dl.google.com 下载 AGP 8.1.4 Read timed out；未进入编译/测试，不作为代码失败证据。
- **最终 Run**：[50189018640](https://github.com/shua00/rebackmyphone3/actions/runs/50189018640)，head SHA 388f3c3e1f660cfcb499ecb9a43ddca07ec15005，completed / success。Gradle BUILD SUCCESSFUL in 45s，2 个 Java 测试方法所在任务通过；Python 3 tests / OK；唯一 job 全部步骤终态 success。
- **运行事实**：ResourceOwner 单独 revoke 或 Lifecycle 退休 PathVersion 后，Instance local isIngressReady bit 可暂时仍 true；Runtime.isCurrent(Lease) 会因同一 ResourceOwner inactive 而 false。TrackingService 是生产 Java 中唯一 isIngressReady consumer，其正式 READY gate 同时要求 Lease PathVersion 匹配、Runtime Lease current、Lifecycle current。生产创建路径把同一个 ResourceOwner 对象传给 Instance 和 Runtime Lease。
- **结论/评级**：局部 accessor 语义边界确认，但没有生产绕过或实际 READY 假阳性证据；Low / local accessor contract limitation，不计入已确认运行时授权漏洞。
- **Artifact**：[u24-listener-ready-owner-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50189018640/artifacts/17178264347)，ID 17178264347，SHA-256 fd85d49ed821fd0eed24a94439ab1b6bae13b5815d75bb6635922ee7168f85ca，保留至 2027-01-01。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 build.yml 未触发。
- **下一门槛**：继续 U-25，核验 onAvailable Wi-Fi membership 乐观标记是否仅造成额外 topology reconcile，以及后续 LinkProperties/Capabilities 回调、去重与 PathGeneration/Listener Lease 是否保持稳定。


## 70. U-25 Wi-Fi onAvailable optimistic membership / topology reconcile 影响核验完成（2026-12-18）

- **第三十二阶段报告**：docs/audit-reviews/GEMINI_AUDIT_THIRTY_SECOND_STAGE_U25_WIFI_OPTIMISTIC_MEMBERSHIP_20261218.md，提交 34c874e25857381e6783771ec9c2fc01f0e1585c。
- **固定源码基线**：b8e3a2d1e84d850856a184c63b5b1957d8258354；LanNetworkEventFilter.java blob f132f0df2dea768a0aa42f71d107a78d5dd9319a；TrackingService.java、LanPathLifecycle.java、LanNetworkPath.java 均按固定基线核验。
- **测试实现**：app/src/test/java/com/example/devicefinder/LanWifiAvailableOptimisticMembershipAuditTest.java；tests/test_u25_wifi_available_membership_audit.py；专用 workflow .github/workflows/u25-wifi-available-membership-audit.yml；marker .audit/U25_WIFI_AVAILABLE_MEMBERSHIP_RUN。
- **首轮 Run**：50189491700，测试 harness 错误：Android compile API 不暴露 NetworkCapabilities.addTransportType()，Python callback extractor 结束 marker 写错；非 runtime failure。
- **最终 Run**：[50189770834](https://github.com/shua00/rebackmyphone3/actions/runs/50189770834)，head SHA 0f8c11145a87dc47012bd5488130b35917d2a326，completed / success。Gradle BUILD SUCCESSFUL，2 个 Java 测试方法所在任务通过；Python 3 tests / OK；唯一 job 全部步骤终态 success。
- **运行事实**：onAvailable 首次 optimistic membership=true，后续 VPN classification 将其修正为 false 时可能请求一次额外 reconcile；重复 VPN capabilities 与 VPN LinkProperties 不会重复触发。若请求尚未执行会被 coordinator 合并；若已 running 则最多由新事件请求一次 rerun。相同完整 Path Set 被 Lifecycle fingerprint 去重，复用原 Snapshot/PathVersion/PathGeneration；现有 Runtime Listener Lease 仍 current。
- **结论/评级**：Low / conditional extra reconcile；是事件时序带来的有界性能成本，不是路径错误或 listener lease churn。
- **Artifact**：[u25-wifi-membership-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50189770834/artifacts/17179286196)，ID 17179286196，SHA-256 f04d5ada9d63bb973892ccb990c0835c31ee9cc163c2ed42cdb64fcb5912a84f，保留至 2027-01-01。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 build.yml 未触发。
- **下一门槛**：继续 U-26，核验 Wi-Fi membership Map 32 项 eviction 后，仍活跃 Network 是否可能因重复 capabilities/LinkProperties 事件重新 admission/reconcile；确认淘汰不误删当前 Network 且缓存有界。


## 71. U-25 membership / LinkProperties eviction 补充核验完成（2026-12-18）

- **第三十三阶段报告**：docs/audit-reviews/GEMINI_AUDIT_THIRTY_THIRD_STAGE_U25_NETWORK_MEMBERSHIP_EVICTION_SUPPLEMENT_20261218.md，提交 da29318c7510678da8207bb9944c7ab7d4f97c0e。
- **归类校正**：该工作是 U-25（05-004 callback membership/extra reconcile）的 eviction 子场景补充，不是 U-26。统一矩阵 U-26（05-006 跨模块/真机边界）保持 Pending，未被本项替代或关闭。
- **测试实现**：app/src/test/java/com/example/devicefinder/LanNetworkEventFilterEvictionSupplementTest.java；tests/test_u25_network_membership_eviction_supplement.py；专用 workflow .github/workflows/u25-network-membership-eviction-supplement.yml；marker .audit/U25_NETWORK_MEMBERSHIP_EVICTION_SUPPLEMENT_RUN。
- **最终 Run**：[50190883155](https://github.com/shua00/rebackmyphone3/actions/runs/50190883155)，head SHA 574ae166d57763ed99d448f2a6ce9860cff64769，completed / success。Gradle BUILD SUCCESSFUL，2 个 Java 测试方法所在任务通过（Robolectric API30/34）；Python 3 tests / OK；唯一 job 全部步骤终态 success。
- **运行事实**：membership 与 LinkProperties snapshot 两个 Map 各自最多 32 项，合计最多 64 项。超过 cap 后淘汰最早非 keep 项；仍活跃的被淘汰 Network 后续 capabilities 可重新 admission 并触发一次 refresh；onAvailable re-entry 清理该 Network 的旧 LinkProperties baseline；重复事件去重，onLost 清理两张 Map。当前 keep Network 不会被自身 trim 删除。
- **评级**：Low / conditional bounded re-admission reconcile cost；不属于 U-26 cross-module/real-device boundary，也不是无界内存或 PathGeneration/Listener Lease churn。
- **Artifact**：[u25-network-membership-eviction-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50190883155/artifacts/17179693460)，ID 17179693460，SHA-256 03e71866fe65fb57654289d759cb9877ca398ba724c6df691752c6c2bc781362，保留至 2027-01-01。
- **生产隔离**：仅审计分支新增测试、workflow、marker、报告并更新矩阵/tracker；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 build.yml 未触发。
- **下一门槛**：进入真正的 U-26（AUD-05-006 跨模块/真机边界）：基于现在已提供的 LanChatStore、Python core/services 与历史现场日志，先补齐 SQLite 并发/事务、跨端协议/路由调用链；明确哪些仍必须留待 OEM 真机数据，不能把静态源码契约当成真机证据。


## 72. U-26 跨模块持久化与分片完成边界：CI 子项完成，总体仍 Pending（2026-12-18）

- **第三十四阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_THIRTY_FOURTH_STAGE_U26_CROSS_MODULE_BOUNDARY_20261218.md`，提交 `fabeb4d475f2b88b513ec7661afec7b2a56a3cdc`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；Android `LanChatStore`、Python `lan_p2p_core.py` 与三服务均按该基线核验；没有 runtime 修改。
- **Android 测试**：新增 `LanChatStoreMultiHelperConcurrencyAuditTest`，两个独立 helper 竞争同一 DB，覆盖 recipient snapshot 不 union、重复 Inbox 只保留一条且拒绝冲突 body、attempt reservation 单赢家 CAS。并核对 WAL、transaction、条件 UPDATE 和精确 reservation refund CAS。
- **分片补充测试**：`LanChatFragmentReceiveCoordinatorTest` 新增 8,700-byte / 29-fragment 全部完成后，迟到尾部分片触发 fragment ACK + final chat.ack 重放，Inbox 不重复提交且 partial session 不重建。属于 coordinator + SQLite 测试，不是 Android DatagramSocket ↔ Python service 端到端。
- **Python 测试**：新增独立 connection 并发 Outbox recipient snapshot 测试；既有 `test_lan_p2p_core.py` 338 tests、U-28 loopback 4 tests、U-23 schema 3 tests 同批通过。
- **最终 Run**：[50193049748](https://github.com/shua00/rebackmyphone3/actions/runs/50193049748)，head SHA `251ac20242489cd50b12ddb99d066f3d773b18b4`，`completed / success`。Gradle `BUILD SUCCESSFUL`；Android 10 个测试类共 **91 tests / 0 failures / 0 errors / 0 skipped**；Python 1 + 338 + 4 + 3 tests 全部 `OK`；唯一 Job 所有步骤终态 success。
- **Artifact**：[u26-cross-module-boundary-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50193049748/artifacts/17179558557)，ID `17179558557`，SHA-256 `00ac6263f85e6de29b19381466b7beea4a0616097eac018382243d776cd4b668`。
- **结论/评级**：SQLite 多 helper 并发与 CAS 子项本轮测试缺口关闭；分片迟到重复的 coordinator/store 行为获得正向证据。没有发现本轮场景中的 recipient union、重复 Inbox 行或双 reservation。**U-26 总体仍 Pending**：双向 Android/Python golden datagram/HMAC、真实多路径 socket 跨模块互通、目标 OEM 当前构建现场日志，以及 SQLite busy/locked、crash/restart、WAL checkpoint 等仍未覆盖。
- **历史设备日志边界**：2026-12-13 ZTE / Note8 / Redmi 4X 日志只作历史背景，不等同本轮固定基线构建验收；不能据此关闭 OEM 子项。
- **生产隔离**：生产分支与 `3fd17977792e273d9822a66073762afbdc2f658b` 比较为 `identical`、ahead 0 / behind 0；生产 `build.yml` 未触发；无 runtime 修复、合并、APK build、部署、安装或真机验收。
- **下一门槛**：继续 U-27 ReplayGuard 全局容量耗尽与 TTL 恢复真实 TCP 集成验证；U-26 的双向 wire-level 与 OEM 真机证据保留待办，后续必须补齐，不得静默关闭。


## 73. U-27 Pairing ReplayGuard 全局容量拒绝服务：TCP loopback 集成复现完成（2026-12-18）

- **第三十五阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_THIRTY_FIFTH_STAGE_U27_REPLAY_GUARD_CAPACITY_20261218.md`，提交 `712df5366608999d8bd37805759ece427056caed`。
- **固定源码基线**：`b8e3a2d1e84d850856a184c63b5b1957d8258354`；`LanTransferPairingReplayGuard`、`LanTransferPairingControlTransport`、`LanTransferPairingControlHost`、`LanTransferPairingControlProtocol` 均未修改。
- **调用链确认**：Transport 在 Host handler 之前执行 ReplayGuard；decode 只做 frame/schema/UUID/peer ID 结构校验；未知 session CANCEL 空 payload 可通过结构校验并消耗全局槽位；Host handler 发现 session 不存在后才返回 null。Guard 全局 cap=256，Host replay window=120,000ms，使用 System.nanoTime 相对单调时间。
- **测试实现**：`LanTransferPairingReplayGuardAuditTest.java` 两项测试：256/257 容量与 TTL 到期边界；真实 Host/Transport loopback TCP 连接，先验证 P-256 REQUEST 成功和活动 session CANCEL ACK/清理，再发送 255 个不同 UUID 未知 CANCEL 填满剩余槽位，随后真实合法 P-256 REQUEST 在 Host listener callback 前被静默关闭。
- **最终 Run**：[50198652198](https://github.com/shua00/rebackmyphone3/actions/runs/50198652198)，head SHA `b84825110253e5007957fb900363c700e5557f5c`，`completed / success`；Gradle `BUILD SUCCESSFUL in 56s`；ReplayGuard 2 tests + pairing protocol 4 tests，合计 **6 / 0 failures / 0 errors / 0 skipped**；唯一 Job 所有步骤终态 success。
- **Artifact**：[u27-replay-guard-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50198652198/artifacts/17183368217)，ID `17183368217`，SHA-256 `9dece653f1a66d3f8ff096a17e8a7202baa80437ce7288306b3c3bac6a171b04`。
- **失败归因**：Run 50198316051 的 EOF assertion 把 `InputStream.read()` 返回 -1 误写为期待 EOFException；Run 50198505048 将合法活动 CANCEL 的 ACK 误期待为静默关闭。两者均为 harness 断言错误；最终修正后 Run 50198652198 全部通过。中间 Run 50198363200 在 EOF 修正后通过，但未包含活动 CANCEL 正向控制。
- **结论/评级**：Medium / pairing control plane availability DoS。单一未配对 sender 可通过不同 UUID 的未知 session CANCEL 消耗全局 256 槽；新的合法 pairing REQUEST 在槽位到期前 fail-closed。需要能访问 pairing TCP listener 并知道本机 peer ID/端口；本阶段不证明互联网可达，也不是认证绕过或凭据泄露。活动 session 的递增序列 CANCEL 仍能正常 ACK。
- **生产隔离**：生产 runtime 源码未修改；生产分支与 `3fd17977792e273d9822a66073762afbdc2f658b` 仍 identical、ahead 0 / behind 0；生产 `build.yml` 未触发，无 APK build/deploy/install 或真机验收。
- **下一门槛**：U-28 已完成三服务真实恢复 worker SQLite/UDP loopback 集成（§45）；U-29 本阶段双向 duplicate-key/HMAC fixtures 已完成，继续 U-30 LAN JSON codec 双端执行覆盖完整性审计。U-26 跨端多路径 socket 与 OEM 真机证据仍保留 Pending；U-27 暂不单独修复，等待全量发现归并。


## 74. U-29 重复 JSON key 双端解析与 HMAC 语义验证完成（2026-12-18）

- **第三十六阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_THIRTY_SIXTH_STAGE_U29_DUPLICATE_JSON_KEY_20261218.md`，提交 `47be820d3101bce0962e2779fdfcbd45b3b290b4`。
- **测试实现**：`LanP2pProtocolDuplicateKeyAuditTest.java` + `test_u29_duplicate_json_key_audit.py` + 专用 workflow `.github/workflows/u29-duplicate-json-key-audit.yml`；Python→Android 和 Android→Python 双向传递相同签名重复键 fixtures，Android Robolectric API30/34。
- **验证结果**：两端均采用 last-key-wins；escaped-equivalent JSON key 也按解码后的 key 名覆盖。重复 type/body/auth 的后值生效，HMAC 对折叠后的 effective object 校验；改动最后生效 body 或 auth 而不重签，两端均拒绝。未发现 parser mismatch 或 HMAC bypass。
- **最终 Run**：[50199807120](https://github.com/shua00/rebackmyphone3/actions/runs/50199807120)，head SHA `1f6ee0a0e01274f248c9d1f7bd440af753fdd180`，`completed / success`；Gradle `BUILD SUCCESSFUL in 54s`；Android 2 方法 × API30/34 = **4 executions / 0 failures / 0 errors / 0 skipped**；Python final 2 tests / OK；唯一 Job 所有步骤终态 success。
- **Artifact**：[u29-duplicate-json-key-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50199807120/artifacts/17182014823)，ID `17182014823`，SHA-256 `196922c593ab3f0443cc17d2824e97dacadafbe095db24c8ae56ed6e83df2f74`。
- **失败归因**：Run 50199274420 为 workflow 在 Python fixture 准备阶段过早检查 Android 输出目录；Run 50199354716、50199426281 为 Maven Central 对 jsr305 依赖返回 HTTP 429。最终 workflow 修正 fixture 顺序、加入一次有界 Gradle retry 后成功；不是 runtime parser failure。
- **结论/评级**：Low / parser hardening。重复键不是双端差异或 HMAC bypass；它使语义相同 packet 存在多种 raw JSON 表示，未来可考虑拒绝重复键，但需要协议兼容性评估。本阶段不实施 runtime 改动。
- **生产隔离**：固定基线 `b8e3a2d1e84d850856a184c63b5b1957d8258354`；只新增审计测试、workflow、marker、报告和文档；未修改 runtime、未修复、未合并、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：U-30 六种 packet type 的双向 Android/Python byte/HMAC execution 已通过（§75）；继续 U-31 可选协议字段控制字符/长度约束，逐字段比较 Java/Python validator 与日志/UI consumers。U-01 slash/non-BMP canonicalization 差异和 API35 真机验证仍独立保留。


## 75. U-30 LAN JSON codec 双向执行覆盖补齐（2026-12-18）

- **第三十七阶段报告**：`docs/audit-reviews/GEMINI_AUDIT_THIRTY_SEVENTH_STAGE_U30_CODEC_CROSS_LANGUAGE_20261218.md`，提交 `2a72d9327651d05f7c61a34b36755a81086fcdc1`。
- **新增测试资产**：`LanP2pProtocolCrossLanguageAuditTest.java`、`test_u30_codec_cross_language_audit.py`、`u30-codec-cross-language-audit.yml`；固定审计分支 marker 触发。
- **双向路径**：Python production `encode_packet` 生成六种 signed packet，Android production `LanP2pProtocol.decode` 读取；Android `encode` 再生成字节，逐字节比较 Python output；Python production `decode_packet` 读取 Android output。
- **覆盖类型**：peer.hello、peer.ack、chat.message、chat.ack、chat.fragment、chat.fragment.ack；每种带 nested unknown extension `x_audit`，验证未知扩展字段纳入 HMAC。
- **负向矩阵**：peer.hello challenge_only 类型、peer.ack reply_nonce 类型、chat.ack status、chat.fragment index/count、fragment ACK status、非整数 created_at_ms；另修改 unknown extension 而不重签，双方 HMAC 拒绝。
- **Android 执行**：Robolectric API21/25/30/34，2 方法 × 4 API = **8 executions / 0 failures / 0 errors / 0 skipped**。
- **Python 执行**：最终 2 tests / OK；准备阶段 1 test pass，Android output 未生成时的 cross-check 按设计 skip。
- **最终 Run**：[50200508294](https://github.com/shua00/rebackmyphone3/actions/runs/50200508294)，head SHA `04bbfee06f99e5dcc11ef24dc2831b19a933115d`，`completed / success`；Gradle `BUILD SUCCESSFUL in 50s`；唯一 Job 所有步骤终态 success。
- **Artifact**：[u30-codec-cross-language-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50200508294/artifacts/17184895638)，ID `17184895638`，SHA-256 `d8ad7afdaf550a30eec2fe6896645e963c6ca6d51afbeabce91f2581a0d2b619`。
- **结论**：01B-004/01C-F05 的主要测试治理缺口在六种 packet type 与 API21/25/30/34 范围内关闭；本阶段是 codec 双向字节/HMAC测试，不是 UDP socket 或真机多路径集成。
- **未覆盖边界**：API35 真机/Robolectric、第三方 parser/代理、完整 optional-field 组合；U-01 slash escaping 与 non-BMP key ordering 的已知 canonicalization 字节差异不在本阶段正向向量中，仍独立保留。
- **生产隔离**：固定基线 `b8e3a2d1e84d850856a184c63b5b1957d8258354`；无 runtime 修改、无修复/合并、无 APK build/deploy/install 或真机验收。
- **下一门槛**：继续 U-31 可选协议字段控制字符/长度约束的 Java/Python 全字段对照与下游消费者审查。


## 76. U-30 确认性重跑完成（2026-12-18）

- **重跑目的**：在当前固定审计分支头重新执行 U-30 双向 codec workflow，确认此前第三十七阶段结论可复现；不增加 runtime 变更。
- **Run**：[50216938705](https://github.com/shua00/rebackmyphone3/actions/runs/50216938705)，head SHA `af79cbb3ff75b9e885bef7efcdd2ac7ddebba622`，`completed / success`；唯一 Job 所有步骤均终态 success。
- **Android**：JUnit XML 为 `tests=8, failures=0, errors=0, skipped=0`；两项测试分别在 Robolectric API21、25、30、34 执行。Gradle `BUILD SUCCESSFUL in 1m 9s`。
- **Python**：准备阶段 1 项 parser/schema 测试通过，尚无 Android output 的交叉检查按设计 skip；最终阶段 2 tests / OK，包含 Android 输出逐字节对照和 Python 对 Android 输出的 decode。
- **Artifact**：[u30-codec-cross-language-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50216938705/artifacts/17191437907)，ID `17191437907`，SHA-256 `61b49424de2f1db08bd68d2e5eff5b9b89714341f6d7f87143faf7baf84fed4a`。
- **证据边界**：确认六种 packet fixture 的双向 byte equality、对端 decode、unknown extension HMAC 覆盖与本阶段 schema/HMAC negative matrix；不代表 API35 真机、实际 UDP、多路径、第三方 parser 或完整 optional-field 组合已经验证。
- **生产隔离与适用性复核**：生产分支 HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`，本轮没有向生产分支写入。Android `LanP2pProtocol.java` audit/production blob 完全一致；Python `lan_p2p_core.py` 整体 blob 不同，但 U-30 使用的 `_canonical_envelope_bytes`、`_validate_packet_schema`、`encode_packet`、`decode_packet` 及其 canonicalization/schema/HMAC helpers 逐函数文本与当前生产分支完全一致。结论仅适用于这些相同 codec 路径，不外推至 Python 文件其他部分。生产 `.github/workflows/build.yml` 保留 `do not start this workflow` 注释；只触发 audit 专用 workflow，生产 build 未触发；未合并、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：按原计划继续 U-31 可选字段控制字符/长度约束；逐字段比对 Android/Python validator，并追踪日志/UI consumers，区分协议 hardening 与真实下游风险。


## 77. U-31 可选字段约束与下游日志消费者审计完成（2026-12-18）

- **第三十八阶段报告**：docs/audit-reviews/GEMINI_AUDIT_THIRTY_EIGHTH_STAGE_U31_OPTIONAL_FIELD_CONSTRAINTS_20261218.md。
- **最终 Run**：[50201976350](https://github.com/shua00/rebackmyphone3/actions/runs/50201976350)，head SHA aafcfee79d7b12ebbc84f4df954d744fcf4a14e1，completed / success；唯一 Job 所有步骤终态 success。当前分支中的 U-31 Java/Python tests、workflow、Android/Python codec 与该 Run 对应 blob 完全一致。
- **Android**：3 个 JUnit 方法 × Robolectric API21/25/30/34 = **12 executions / 0 failures / 0 errors / 0 skipped**；Gradle BUILD SUCCESSFUL in 48s。
- **Python**：准备阶段 2 tests pass（1 项 Android output cross-check 按设计 skip）；最终 3 tests / OK。
- **Artifact**：[u31-optional-field-constraints-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50201976350/artifacts/17184726417)，ID 17184726417，SHA-256 677ed9b55fe9cc2ae1a0e60c0337d84310ce95c8bbabd999b665159b05f345ad。
- **协议字段结果**：peer_id controls/129 UTF-8 bytes 拒绝；metadata C0/C1 controls 与 512-char fields 接受；chat.message/chat.ack/chat.fragment.ack 的 129-byte message_id 接受；chat.fragment message_id 128-byte 边界接受、129 bytes 拒绝。双端一致，不是 parser mismatch。
- **下游消费者结果**：Android 入站 message_id 会进入 TrackingService 日志；生产 FileLogger.log 的 Logcat/内存写入发生在磁盘编码前，原始控制字符可达；磁盘 encoder 只转义 CR/LF，其他 C0/C1 原样保留。Rescue2 当前生产 _diag_event 同样只替换 CR/LF，message_id 进入其诊断事件。此为 Low 级日志卫生缺口；未证明下游 log collector 必然将 NEL 解释为新行，亦未证明 UI 崩溃。
- **评级**：Low / schema consistency + diagnostic log hygiene；不是 auth bypass。与 U-18 的 message_id controls 观察相关联，但字段矩阵、packet type 长度差异和日志消费者路径在本节独立留证。
- **生产适用性**：当前生产 HEAD 仍为 3fd17977792e273d9822a66073762afbdc2f658b。Android LanP2pProtocol blob 与生产一致；Python codec schema/encode/decode 与 validator helpers 逐函数一致；FileLogger.log/encodeLineRecord 方法一致，生产 TrackingService 入站 message_id 日志点存在；生产 Rescue2 _diag_event 与审计分支一致。CH/SV 日志 sink 不作跨分支推断。
- **生产隔离**：仅 audit branch 新增报告/矩阵/Tracker；未修改 runtime、未修复/合并、未触发生产 build、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：继续 U-32；U-18/U-31 message_id controls 统一列为同一类输入/日志卫生根因候选，待全量 U-01..U-38 完成后集中归并，不提前逐项打补丁。


## 78. U-32 ReceiveGate 并发与取消后迟到 ACK 回归完成（2026-12-18）

- **第三十九阶段报告**：docs/audit-reviews/GEMINI_AUDIT_THIRTY_NINTH_STAGE_U32_RECEIVE_GATE_CANCELLATION_20261218.md。
- **最终 Run**：[50218636507](https://github.com/shua00/rebackmyphone3/actions/runs/50218636507)，head SHA 345ff4a0a3173595e6261e90269893ba58c8a63e，completed / success；唯一 Job 所有步骤终态 success。
- **测试结果**：LanChatFragmentReceiveCoordinatorTest 15 tests；LanChatStorePersistenceTest 40 tests；合计 **55 / 0 failures / 0 errors / 0 skipped**。Gradle BUILD SUCCESSFUL in 1m 2s。
- **Artifact**：[u32-receive-gate-cancel-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50218636507/artifacts/17192795507)，ID 17192795507，SHA-256 3f8cc266dbbb70b23ca9eb6c8e7fdb9489e1cacee71eed620ab6a1344be3b118。
- **ReceiveGate 场景**：真实 SQLite 完整 fragment session + 双线程 + ConcurrentHashMap-backed gate；Path A 持有 gate 并在 Inbox commit 前暂停，Path B 返回 ASSEMBLY_BUSY；Path A durable commit 后 ingress stale、cache 清理且 withheld final ACK；Path B completion probe 命中 delivered marker 并恢复 final ACK。Inbox exactly-once。
- **取消/迟到 ACK 场景**：已预留发送 attempt 且记录成功 endpoint 的消息被取消后变为 expired/cancelled、从 pending retry 移除；迟到 ACK 可将其更新为 delivered。这与代码定义的“取消停止未来重试，不撤回已发送 datagram”一致，不是消息复活漏洞。
- **边界校正**：U-10 已覆盖 fragment window boundary；本轮不把窗口测试重复算入。没有测试两个不同的最后 fragment 同时进入 SQLite 写事务、真实双 listener/socket ingress 或 OEM 多路径；AUDIT-04A-07 的全仓源码字符串断言/重复测试质量审计仍未关闭。
- **生产适用性**：生产 HEAD 仍为 3fd17977792e273d9822a66073762afbdc2f658b。LanChatStore cancelPendingMessage/acknowledge 方法体一致；TrackingService ConcurrentHashMap-backed ReceiveGate 实现一致；Coordinator 文件有 audit-only loader seam/precheck 差异，但从 gate acquisition 到 commit/cache delete/stale check/final ACK 的核心代码与生产一致。本轮未触及 production runtime。
- **生产隔离**：只新增 audit branch 测试、专用 workflow、marker 和文档；生产 build.yml 未触发，未合并、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：继续 U-33；U-32 的两个具体行为场景已补测，仍保留真实 socket/OEM 与更广泛测试质量边界。


## 80. U-33 Authenticator 调用点、Socket timeout、线程池与 PSK overload 审计完成（2026-12-18）

- **第四十阶段报告**：docs/audit-reviews/GEMINI_AUDIT_FORTIETH_STAGE_U33_AUTHENTICATOR_CALLSITES_20261218.md。
- **最终 Run**：[50219434771](https://github.com/shua00/rebackmyphone3/actions/runs/50219434771)，head SHA ba6bf9ee00e1a5ffa24b0d11fd3358a26844f21d，completed / success；唯一 Job 所有步骤终态 success。
- **测试结果**：LanTransferAuthenticatorTest 6、LanTransferTcpSessionTest 16、LanTransferTcpListenerTest 3、LanTransferCredentialsTest 4、LanTransferSenderWorkerStateTest 2；合计 **31 tests / 0 failures / 0 errors / 0 skipped**。Gradle BUILD SUCCESSFUL in 53s。
- **Artifact**：[u33-authenticator-callsite-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50219434771/artifacts/17192527431)，ID 17192527431，SHA-256 7f1fabc9bf54de8862c50c82408e65cc64b988b95646a84b9cfb59f673a91a5c。
- **Timeout 结论**：服务端 TrackingService → LanTransferTcpListener → LanTransferTcpSession 与客户端 LanTransferTcpClient 均在 Authenticator readFully 前设置 15s SO_TIMEOUT；新 partial magic 测试将 session timeout 降至 1s，真实 loopback TCP 在约 1.019s 超时。未发现当前生产路径的无限阻塞握手。
- **资源上限**：Listener 固定 2 worker、SynchronousQueue 无排队缓冲、AbortPolicy 饱和拒绝后关闭 accepted socket；单个慢握手最多占一个 worker 一个 timeout 窗口。未做 2-worker 长时压力测试。
- **PSK 结论**：String overload 确实是 group PSK 语义，但当前 TrackingService production listener 使用 credentials::secretFor + trustedPeerIds authorizer；SenderWorker 按 targetPeerId 取 peer-specific secret；String overload/constructors 未发现生产调用点。旧 v1 group PSK 只按显式 trusted allow-list 迁移，new pairing 使用 per-peer secret map。评级 Low / future API misuse hardening，当前生产风险未成立。
- **生产适用性**：LanTransferAuthenticator、LanTransferTcpSession、LanTransferTcpClient、LanTransferTcpListener、LanTransferCredentials 五个 Java 文件 audit/production blobs 完全一致；TrackingService listener provider 调用片段一致。
- **生产隔离**：仅 audit branch 新增 timeout test、workflow、marker 与报告；生产 runtime/credentials schema/workflow 未修改，生产 build.yml 未触发；未合并、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：继续 U-34 ECDH Provider 对非 P-256/畸形 EC 公钥的负向行为验证；不预设为可利用漏洞。


## 81. U-34 ECDH Provider 非 P-256 / 畸形公钥负向验证完成（2026-12-18）

- **第四十一阶段报告**：docs/audit-reviews/GEMINI_AUDIT_FORTY_FIRST_STAGE_U34_ECDH_PROVIDER_NEGATIVE_20261218.md。
- **最终 Run**：[50219857908](https://github.com/shua00/rebackmyphone3/actions/runs/50219857908)，head SHA e1ee2d07db30165fa29586e925f93710326cfc11，completed / success；唯一 Job 所有步骤终态 success。
- **测试结果**：LanTransferPairingCryptoTest **4 tests / 0 failures / 0 errors / 0 skipped**；Gradle BUILD SUCCESSFUL in 43s。
- **Artifact**：[u34-ecdh-provider-negative-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50219857908/artifacts/17192458303)，ID 17192458303，SHA-256 c146ed3ae9ea34bf0523fed143b242406a7c5fb6bba4fb6d75bb925cf45403。
- **负向结果**：当前 OpenJDK 17 host JCA provider 拒绝 P-384 remote EC key、RSA SubjectPublicKeyInfo 和 malformed X.509 EC bytes；合法 P-256 initiator/responder derive 正向对照仍通过。
- **边界**：本轮没有 Android ART/OEM JCA Provider 真机/emulator 执行；Robolectric/JVM 不能替代真实平台 Provider。生产代码没有显式 ECParameterSpec 比较，仍是 defense-in-depth 建议，但当前 provider 未复现跨曲线接受。
- **SAS bias 校准**：2^32 mod 1,000,000 = 967,296；最大相对偏差约 0.0233%，绝对差约 1/2^32，属极小数学偏差，不构成实用漏洞。
- **生产适用性/隔离**：LanTransferPairingCrypto.java audit/production blob 完全一致；仅 audit branch 新增测试、workflow、marker 和文档，未修改 runtime、未合并、未触发生产 build、未构建/安装 APK、未部署或真机验收。
- **评级**：防御性测试建议 / Info-Low；未证实漏洞。
- **下一门槛**：继续 U-35 fragment ACK 热路径重复 schema/PRAGMA 检查性能核验，先 benchmark 再决定是否进入集中修复。


## 82. U-35 fragment ACK schema/PRAGMA 热路径 benchmark 完成（2026-12-18）

- **第四十二阶段报告**：docs/audit-reviews/GEMINI_AUDIT_FORTY_SECOND_STAGE_U35_FRAGMENT_ACK_SCHEMA_BENCHMARK_20261218.md。
- **最终 Run**：[50220404971](https://github.com/shua00/rebackmyphone3/actions/runs/50220404971)，head SHA c9ff33dec7cffeb8a0754ba8e5675cf761ec1317，completed / success；唯一 Job 所有步骤终态 success。
- **测试结果**：1 benchmark test / OK；128 ACK × 3 轮 file-backed SQLite microbenchmark。
- **测量值**：baseline median 0.653507 ms/ACK；schema-ready reference 0.488417 ms/ACK；ratio 1.338×，差值约 0.165090 ms/ACK。Baseline 每轮 256 connections / 128 ensure calls / 128 PRAGMA table_info；reference 每轮 128 connections / 0 ensure / 0 PRAGMA。
- **Artifact**：[u35-fragment-ack-schema-benchmark](https://github.com/shua00/rebackmyphone3/actions/runs/50220404971/artifacts/17192383724)，ID 17192383724，SHA-256 712a6e4cc31a72f3015510db1a1b1b80d17bbe1aadbfeda510fb54e1e6f6bebd。
- **调用点**：chat.py、rescue2.py、server2.py 的 fragment ACK handler 均调用 record_outgoing_fragment_ack；该函数每次调用 ensure_outbox_retry_schema，产生额外 connection 与 PRAGMA table_info。
- **生产适用性**：record_outgoing_fragment_ack 函数体与当前生产 core 完全一致；生产 ensure helper 少一个 audit-only lan_peers CREATE TABLE，但仍有额外 connection、PRAGMA 与表/索引 IF NOT EXISTS 检查。因此计数适用，绝对时间是保守上界。
- **评级**：Low 性能治理建议，不是正确性/安全漏洞。microbenchmark 不是真实 UDP end-to-end，也未测 Windows/Armbian/多服务 DB contention；暂不修改 runtime，集中修复阶段再决定 schema-ready cache/初始化边界。
- **生产隔离**：仅 audit branch 新增 benchmark test/workflow/marker/report；生产 runtime 与 build.yml 未修改/未触发，未合并、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：继续 U-36；将 U-35 保留为可量化的 Low 性能项。


## 83. U-36 ACK endpoint process-local lock 与服务 scope 隔离验证完成（2026-12-18）

- **第四十三阶段报告**：docs/audit-reviews/GEMINI_AUDIT_FORTY_THIRD_STAGE_U36_ACK_ENDPOINT_PROCESS_LOCK_20261218.md。
- **最终 Run**：[50220917292](https://github.com/shua00/rebackmyphone3/actions/runs/50220917292)，head SHA 6019df0754d85333d6bdc9fbd83b1ad3f42490e6，completed / success；唯一 Job 所有步骤终态 success。
- **测试结果**：2 Python tests / OK；真实 multiprocessing spawn 子进程 + file-backed SQLite。
- **Artifact**：[u36-ack-endpoint-process-lock-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50220917292/artifacts/17192643619)，ID 17192643619，SHA-256 1d57d7c4f86fb25d2ecb6a81a270564332e928ec36c83bb5b305db2d60815958。
- **机制复现**：同 scope 同 DB 时，进程 A 持有 module-level threading.RLock 并停在 sendto→successful endpoint commit 窗口；spawn 子进程 B 不受该 RLock 阻塞，查询时读到 endpoint 尚未提交而返回 false；同进程 ACK reader 则等待锁，commit 后返回 true。跨进程锁边界确认。
- **当前部署隔离**：生产 chat.py 默认 chat_history.sqlite3 / scope chat.py；rescue2.py 与 server2.py 默认共用 chat_dedup.sqlite3，但 sender_scope/receiver_scope 分别为 rescue2/server2。ACK endpoint query/write 带 sender_scope；peer upsert 带 receiver_scope + peer_id。共享文件不等于共享记录。
- **结论/评级**：Low 条件性 concurrency boundary；当前 intended server2+rescue2 双服务 topology 未发现跨服务竞争。只有同 sender_scope 多进程共用 DB 时才适用；未来如支持该部署方式，需 DB lease/claim token 或跨进程锁，不能依赖 RLock。
- **生产适用性**：当前生产 core 的 send_outgoing_packet/outgoing_ack_endpoint_matches/record_successful_send_endpoint 与 audit 函数体一致；生产服务 DB paths/scopes 已核验。
- **生产隔离**：仅 audit branch 新增 multiprocessing tests、workflow、marker、报告；未修改 runtime/schema/build workflow，未触发生产 build，未合并、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：继续 U-37；不把当前双服务共享文件误报为跨进程数据竞争漏洞。


## 84. U-37 chat.py retry display_name 一致性验证完成（2026-12-18）

- **第四十四阶段报告**：docs/audit-reviews/GEMINI_AUDIT_FORTY_FOURTH_STAGE_U37_CHAT_RETRY_DISPLAY_NAME_20261218.md。
- **最终 Run**：[50221356652](https://github.com/shua00/rebackmyphone3/actions/runs/50221356652)，head SHA f7bbb3f6799c9706c59d9c84643f2a8a410dc708，completed / success；唯一 Job 所有步骤终态 success。
- **测试结果**：1 Python test / OK；执行 chat.py 初始发送、短消息 retry、长消息 fragment retry 的真实函数，DB/UDP side effects 用替身隔离。
- **Artifact**：[u37-chat-retry-display-name-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50221356652/artifacts/17192734261)，ID 17192734261，SHA-256 7e03bf87f549cf265151b5c1825af039885ff990e2b1171bb271d06eeaf5fe1d。
- **验证结果**：Web UI 生成 Guest_417；初始 send_chat_v2 packet 保留 Guest_417；短消息 retry packet 与长消息 fragment retry 都固定 Web_Guest。Outbox schema 未持久化 display_name，无法恢复原动态名字。
- **评级**：Low / UI consistency；仅 chat.py 独立模式 sender label 不一致，不影响 peer identity、message_id、HMAC、正文或 ACK 状态。
- **生产适用性**：当前生产 chat.py UI 与 handler 确认动态 Guest 名称；send_chat_v2 初始 display_name 变量传递相同；_resume_pending_v2_for_peer audit/production 函数体完全一致；生产 Outbox schema 无 display_name 字段。
- **生产隔离**：只新增 audit branch 测试、workflow、marker 和报告；生产 runtime/schema/build workflow 未修改，生产 build.yml 未触发，未合并、未构建/安装 APK、未部署或真机验收。
- **下一门槛**：继续 U-38，盘点单服务 socket tests 与缺少的 server2/rescue2/chat.py 异构多进程互通覆盖。


## 85. U-38 现有真实 Socket 覆盖盘点与异构多进程缺口完成（2026-12-18）

- **第四十五阶段报告**：docs/audit-reviews/GEMINI_AUDIT_FORTY_FIFTH_STAGE_U38_EXISTING_SOCKET_COVERAGE_20261218.md。
- **最终 Run**：[50221945230](https://github.com/shua00/rebackmyphone3/actions/runs/50221945230)，head SHA d8139ed844dc839760979bb49940027aede13377，completed / success；Linux + Windows 两个 Job 均终态 success。
- **Linux 测试**：3-node independent server2 process real UDP/TCP E2E 3 tests；chat/rescue2/server2 recovery workers same-process + real UDP/SQLite 6 tests；TCP transfer network 6 tests；cross-language socketpair/golden frames 4 tests；合计 19 / OK。
- **Windows 测试**：server2 native process UDP handshake + CTRL_BREAK shutdown/port release 1 / OK。
- **总计**：20 tests / OK，无失败/错误/跳过。
- **Artifacts**：
  - Linux [u38-linux-existing-socket-coverage](https://github.com/shua00/rebackmyphone3/actions/runs/50221945230/artifacts/17194145606)，ID 17194145606，SHA-256 d59a3a07575f2b0a3bfd870a9e069ecb4d4f8a165211ccbe7d58f59e3dbb3676。
  - Windows [u38-windows-server2-lifecycle](https://github.com/shua00/rebackmyphone3/actions/runs/50221945230/artifacts/17193098458)，ID 17193098458，SHA-256 e52de25ab7360517dbed1e225b263da696e45ecb3923a485ef83cf7075ce5894。
- **首轮失败归因**：Run 50221811880 的测试命令全部通过，Linux artifact upload path 配置错误导致 Job failure；修正 artifact path 后最终 Run 50221945230 两 Job success。
- **覆盖校正**：不能写“项目没有 real-socket tests”或“没有多进程 tests”。已有 3 个 server2 OS processes 的 UDP/TCP E2E、Windows server2 lifecycle、真实 TCP transfer；U-28 三服务 worker 同进程但真实 UDP/SQLite；U-36 core helper 有 spawn-process 测试。
- **真实缺口**：没有同时启动 server2.py、rescue2.py、chat.py 三种异构服务为独立 OS processes 的 E2E；未覆盖其默认 DB/shared scope topology、chat standalone/proxy startup order、三服务真实 UDP challenge/ACK、短/长消息、fragment ACK/retry/recovery 与分别 shutdown/port release。
- **评级**：测试覆盖/集成治理缺口，不是运行时漏洞。
- **生产隔离**：只新增 audit branch coverage workflow/marker/report 并重跑现有测试；未修改 runtime/schema/service code，生产 build.yml 未触发，未合并、未构建/安装 APK、未部署或真机验收。
- **下一阶段**：U-01..U-38 第一轮验证已建立统一矩阵；下一步应先形成 Gemini 综合评价、根因归并、严重度校准和 Stage-0 三服务异构多进程 E2E 设计，再讨论集中修复。


## 86. U-01..U-38 Gemini 最终综合技术评价完成（2026-12-18）

- **综合报告**：docs/audit-reviews/GEMINI_FINAL_COMPREHENSIVE_TECHNICAL_ASSESSMENT_20261218.md。
- **第一轮状态**：U-01..U-38 已有统一编号、报告来源映射、阶段性结论和证据边界；38 个追踪条目不等于 38 个漏洞，也不等于全部修复完成。
- **严重度校准**：U-01/U-02 为 High；U-03 是 Python fragment TTL 后 final-ACK 自愈的条件性 Medium，已修正 Matrix 旧摘要中将其计为 High 的不一致；U-27 为 Medium 配对服务可用性问题。其余大量项目属于 Medium reliability/resource、Low hardening/performance/UI、条件性或测试治理。
- **Gemini 质量评价**：在跨语言协议、fragment/ACK、资源配额、上传处理、服务生命周期等方向提出了有价值假设；但对局部 accessor、JCA Provider、Authenticator timeout、process-local lock、socket test coverage 等存在过度推断或需按生产调用链降级的主张。报告交付本身也有 01C 缺节、05 计数不一致、04A-07 分类混合等质量问题。
- **已确认重点**：U-01 canonicalization、U-02 server2 broadcast scope、U-03 Python final ACK recovery、U-04 fragment quota、U-06/U-07 retry/lifecycle、U-08 peer metadata overwrite、U-09 upload resource limits、U-10/U-11 fragment/attempt behavior、U-12 Android session quota、U-27 ReplayGuard admission、U-28 endpoint provenance。
- **条件性/降级重点**：U-14 ART StackOverflow 未复现；U-15 broadcast challenge 语义依赖 trust/multipath；U-17 P2P interface 真实可达性待 OEM；U-20 fingerprint collision 未证实；U-33 当前 production timeout/per-peer PSK 风险未成立；U-34 host JCA 拒绝非 P-256，ART/OEM 未覆盖；U-36 same-scope 多进程窗口真实但当前 server2/rescue2 scopes 隔离；U-37 仅 UI label；U-38 是异构多进程测试缺口而非无 socket tests。
- **测试覆盖**：已存在三 server2 processes real UDP/TCP、Windows server2 lifecycle、三服务 worker same-process UDP/SQLite、真实 TCP transfer、Android/Python 双向 codec、SQLite 并发和 spawn process tests；仍缺 server2/rescue2/chat.py 三种服务同时作为独立 OS processes 的完整 E2E。
- **下一门槛**：Stage-0 三服务异构独立进程 harness（standalone/proxy 两种 chat.py 模式、shared/isolated DB、scope、UDP challenge/ACK、短/长消息、fragment retry、进程 shutdown/port release），Linux + Windows CI 优先。harness 完成前不开始生产 runtime patch。
- **生产隔离**：生产分支 HEAD 仍为 3fd17977792e273d9822a66073762afbdc2f658b；生产 build.yml SHA d5f839ee7c92e52f444fde875a4c0f3e61a0bd63，`do not start this workflow` 保留；audit branch 没有 Build APK workflow run。未修改生产 runtime/schema/build.yml，未合并、未构建/安装 APK、未部署或真机验收。
