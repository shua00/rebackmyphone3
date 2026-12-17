# LAN P2P Gemini 04B 材料清单与上传指南

- 批次：04B（分 04B1–04B4 四组上传；每组不超过 10 个文件）
- 主题：Python 服务层及跨服务回归证据，覆盖 \`chat.py\`、\`rescue2.py\`、\`server2.py\` 和服务/集成测试。
- 固定源码基线：\`b8e3a2d1e84d850856a184c63b5b1957d8258354\`
- 材料分支：\`audit/lan-p2p-third-party-package-20261217\`
- 材料总数：24 个上传文件，对应 22 个逻辑源文件（生产服务源码 3 个、测试源码 19 个）；其中 server2.py 拆为 3 个连续上传片段，因此上传文件数比逻辑源文件数多 2。
- 所有材料从固定基线直接读取。封装头记录原始路径、源 blob SHA、物理行数、字符数和片段范围；源码正文由 BEGIN/END SOURCE 标记包围。
- 04B 只准备材料和收集第三方报告；不在本阶段做我方技术复核或修改业务源码。

## 1. 审计范围与边界

本批覆盖：
1. \`chat.py\`：独立/代理双模式 LAN chat 服务入口、消息 ingress/egress、协议调用和服务生命周期。
2. \`rescue2.py\`：救援/调试终端服务、peer discovery/challenge、消息处理、诊断拉取与服务生命周期。
3. \`server2.py\`：同步服务、peer discovery、群发目标管理、ACK/服务入口及 Windows 生命周期。
4. 对应服务契约测试、发现/诊断测试，以及恢复扫描、真实 socket、三节点模拟器、传输服务/runtime、transport isolation 测试。

审查要求以实际提交的固定基线源码为准，追踪服务入口到 \`lan_p2p_core.py\` 持久化/调度原语的调用链，检查服务 scope、数据库文件、进程边界、消息/ACK/挑战处理、恢复扫描和资源关闭时序。

**不在本批范围**：
- Android \`TrackingService.java\`、\`LanChatStore.java\` 和 Android 端集成行为；
- 未列出的 Python 模块、生产机器当前安装文件、用户设备日志和运行时环境；
- 本批没有提供的部署配置、密钥、数据库实际内容。

不得根据其他批次报告、文件名或未提供代码推断行为。若某结论依赖未提供文件或现场配置，只能列为待补证据。

## 2. 分组与上传文件

每组单独进行材料完整性核验。四组均在同一个 Gemini 对话中上传；每条完整性核验提示词只针对当前组，不超过 10 个文件。全部四组核验通过后，再提交统一正式审计提示词。

### 04B1 — chat.py 与 LAN chat ingress/UI 测试（4 文件）

| 上传文件 | 原始路径 | 固定基线 blob SHA | 原始行数 |
|---|---|---|---:|
| \`LAN_P2P_GEMINI_04B1_01_chat.py.txt\` | \`chat.py\` | \`d76f66c22f6c279730bf5843bfc17bb5a48fa8dd\` | 1216 |
| \`LAN_P2P_GEMINI_04B1_02_test_chat_input_continuity.py.txt\` | \`tests/test_chat_input_continuity.py\` | \`0fb6ec3ac44f8460a8f2332b95775835b614af8b\` | 99 |
| \`LAN_P2P_GEMINI_04B1_03_test_lan_chat_delivery_ui.py.txt\` | \`tests/test_lan_chat_delivery_ui.py\` | \`2254b42fd9f2d54d047774eb21b6c8910d3cf1fa\` | 69 |
| \`LAN_P2P_GEMINI_04B1_04_test_lan_chat_ingress_ownership_contract.py.txt\` | \`tests/test_lan_chat_ingress_ownership_contract.py\` | \`bf22a3093df96cbac9840f81190962062ca4a60a\` | 589 |

### 04B2 — rescue2.py 与相关服务测试（6 文件）

| 上传文件 | 原始路径 | 固定基线 blob SHA | 原始行数 |
|---|---|---|---:|
| \`LAN_P2P_GEMINI_04B2_01_rescue2.py.txt\` | \`rescue2.py\` | \`9a2b02abc64fb269cf55671d75c0fcb3c63207f3\` | 3267 |
| \`LAN_P2P_GEMINI_04B2_02_test_rescue2_admin_identity.py.txt\` | \`tests/test_rescue2_admin_identity.py\` | \`c6342be26a6407022267c6f4c7519090e03e9b18\` | 78 |
| \`LAN_P2P_GEMINI_04B2_03_test_rescue2_device_selection_contract.py.txt\` | \`tests/test_rescue2_device_selection_contract.py\` | \`ab0bf8f2692856999d8cd831e263351be3c45377\` | 71 |
| \`LAN_P2P_GEMINI_04B2_04_test_rescue2_diagnostic_pull_contract.py.txt\` | \`tests/test_rescue2_diagnostic_pull_contract.py\` | \`c4901465d342a90aa710dc4f2f9f59528732e0dc\` | 107 |
| \`LAN_P2P_GEMINI_04B2_05_test_rescue2_diagnostic_simulator.py.txt\` | \`tests/test_rescue2_diagnostic_simulator.py\` | \`dd30d961a740d907797fcdc7c7f5c1b09d2c79a0\` | 199 |
| \`LAN_P2P_GEMINI_04B2_06_test_rescue2_legacy_log_pull_diagnostics.py.txt\` | \`tests/test_rescue2_legacy_log_pull_diagnostics.py\` | \`7da895f18cb764ef6626175a04ae284a75d6d063\` | 56 |

### 04B3 — server2.py 与相关服务测试（8 文件）

| 上传文件 | 原始路径 | 固定基线 blob SHA | 原始行数/分片 |
|---|---|---|---:|
| \`LAN_P2P_GEMINI_04B3_01_server2_part01_of03.txt\` | \`server2.py\` | \`a34de7b1cd28ce62858fb3b355f7296106b540ef\` | 1–2049 |
| \`LAN_P2P_GEMINI_04B3_01_server2_part02_of03.txt\` | \`server2.py\` | 同上 | 2050–4098 |
| \`LAN_P2P_GEMINI_04B3_01_server2_part03_of03.txt\` | \`server2.py\` | 同上 | 4099–6145 |
| \`LAN_P2P_GEMINI_04B3_02_test_server2_active_peer_discovery_ui.py.txt\` | \`tests/test_server2_active_peer_discovery_ui.py\` | \`5000dd913fedb7b89bce89eeaf25920283400054\` | 60 |
| \`LAN_P2P_GEMINI_04B3_03_test_server2_diagnostic_logging.py.txt\` | \`tests/test_server2_diagnostic_logging.py\` | \`9df6daa41d314f44a3c020e63ff19615d934c9a1\` | 91 |
| \`LAN_P2P_GEMINI_04B3_04_test_server2_mixed_recipient_discovery.py.txt\` | \`tests/test_server2_mixed_recipient_discovery.py\` | \`079b17806d1c09e461b19542d11bfefb26e6c2f4\` | 110 |
| \`LAN_P2P_GEMINI_04B3_05_test_server2_windows_lifecycle.py.txt\` | \`tests/test_server2_windows_lifecycle.py\` | \`2cc17f2510de1c4b8c38f5f0a02bf6330c986aa1\` | 202 |
| \`LAN_P2P_GEMINI_04B3_06_test_server2_deploy_package.py.txt\` | \`tests/test_server2_deploy_package.py\` | \`9e970eaf5e10c27fd5d9ef997db0ec29f42f4ab8\` | 60 |

\`server2.py\` 原始完整文件为 6145 行，三个连续片段无重叠、无遗漏。

### 04B4 — 跨服务恢复/传输/隔离测试（6 文件）

| 上传文件 | 原始路径 | 固定基线 blob SHA | 原始行数 |
|---|---|---|---:|
| \`LAN_P2P_GEMINI_04B4_01_test_lan_p2p_recovery_scan.py.txt\` | \`tests/test_lan_p2p_recovery_scan.py\` | \`167b7c1d18ab63d9e7940c7d1ae152e21920adf1\` | 397 |
| \`LAN_P2P_GEMINI_04B4_02_test_lan_p2p_real_socket_e2e.py.txt\` | \`tests/test_lan_p2p_real_socket_e2e.py\` | \`22bb45fa630fd02e0874abffc2e3237f164407d2\` | 630 |
| \`LAN_P2P_GEMINI_04B4_03_test_lan_p2p_three_node_simulator.py.txt\` | \`tests/test_lan_p2p_three_node_simulator.py\` | \`dacc8ce3068d0195d0ec78f134ce6d0297e94965\` | 1741 |
| \`LAN_P2P_GEMINI_04B4_04_test_lan_p2p_transfer_service.py.txt\` | \`tests/test_lan_p2p_transfer_service.py\` | \`c2218a3da979c190473bd476c9e66b61f5216ac9\` | 259 |
| \`LAN_P2P_GEMINI_04B4_05_test_lan_p2p_transfer_runtime.py.txt\` | \`tests/test_lan_p2p_transfer_runtime.py\` | \`09ec9f021d3a2a82c66e5164ff6f722cf43d302a\` | 203 |
| \`LAN_P2P_GEMINI_04B4_06_test_lan_transport_isolation.py.txt\` | \`tests/test_lan_transport_isolation.py\` | \`cbc1a5c3fd984cecc30ca3f29547dafefea4021f\` | 64 |

## 3. Gemini 第一阶段：逐组材料完整性核验

每次只针对当前上传组发送对应提示词，避免单条 prompt 引用超过 10 个文件。

**04B1 核验提示词**
\`\`\`text
这是固定基线 b8e3a2d1e84d850856a184c63b5b1957d8258354 的 04B1 材料组，共 4 个文件。请只核验材料完整性，不要技术分析。逐一列出文件名、原始路径、源 blob SHA、原始行数、实际读取行数、字符数和 BEGIN/END SOURCE 标记状态；确认 chat.py 完整 1216 行，三个测试文件分别完整 99、69、589 行。若有任何文件未完整读取、截断或解析失败，明确指出并停止，不得声称本组完整。
\`\`\`

**04B2 核验提示词**
\`\`\`text
这是固定基线 b8e3a2d1e84d850856a184c63b5b1957d8258354 的 04B2 材料组，共 6 个文件。请只核验材料完整性，不要技术分析。逐一列出文件名、原始路径、源 blob SHA、原始行数、实际读取行数、字符数和 BEGIN/END SOURCE 标记状态；确认 rescue2.py 完整 3267 行，五个测试文件分别完整 78、71、107、199、56 行。若有任何文件未完整读取、截断或解析失败，明确指出并停止，不得声称本组完整。
\`\`\`

**04B3 核验提示词**
\`\`\`text
这是固定基线 b8e3a2d1e84d850856a184c63b5b1957d8258354 的 04B3 材料组，共 8 个文件。请只核验材料完整性，不要技术分析。逐一列出文件名、原始路径、源 blob SHA、原始行数、实际读取行数、字符数和 BEGIN/END SOURCE 标记状态；特别确认 server2.py 三段连续覆盖 1–6145 行（1–2049、2050–4098、4099–6145），无缺片、重叠或截断；五个测试文件分别完整 60、91、110、202、60 行。若有任何问题，明确指出并停止。
\`\`\`

**04B4 核验提示词**
\`\`\`text
这是固定基线 b8e3a2d1e84d850856a184c63b5b1957d8258354 的 04B4 材料组，共 6 个文件。请只核验材料完整性，不要技术分析。逐一列出文件名、原始路径、源 blob SHA、原始行数、实际读取行数、字符数和 BEGIN/END SOURCE 标记状态；确认六个测试文件分别完整 397、630、1741、259、203、64 行。若有任何文件未完整读取、截断或解析失败，明确指出并停止。
\`\`\`

## 4. Gemini 第二阶段：统一正式独立审计提示词

只有 04B1–04B4 四组全部通过材料完整性核验后，才发送以下正式审计提示词：

\`\`\`text
现在开始 04B 正式独立技术审计。固定源码基线：
b8e3a2d1e84d850856a184c63b5b1957d8258354

本对话已分四组提供 04B1–04B4 材料。审计范围仅限这些材料中的 chat.py、rescue2.py、server2.py 及所列测试文件。请在报告中逐文件列出是否完整读取、实际行数/片段范围和任何未覆盖部分。

重点独立审查：
1. 服务启动、关闭、重启、监听器创建/销毁和线程/进程生命周期；服务并行运行时的资源所有权与隔离。
2. peer.hello、peer.challenge、peer.ack 的接收、验证、持久化、重复处理和路由状态推进；区分发现、挑战中、验证完成和可发送状态。
3. 服务层从 UDP/HTTP ingress 到核心持久化函数、恢复扫描、消息发送和 ACK 处理的完整调用链；列出调用者、参数、scope、端点来源和执行时机。
4. 每个服务使用的 SQLite 数据库文件路径、连接创建方式、receiver_scope/sender_scope、事务边界、跨线程/跨进程共享关系；不得仅根据注释推断实际路径或进程隔离。
5. pending/outbox 恢复、重试调度、peer 状态过滤、lease 过期、挑战完成前后的发送资格；检查是否存在调用顺序使未验证端点接触消息正文。
6. 多服务、多端口、多网卡场景中的 ACK endpoint 绑定、并发写入、重复回调、幂等性和竞态。
7. 群发目标列表、未知设备首次发现、ACK 对目标集合的影响；区分广播发现和已授权收件人集合更新。
8. 测试是否真正执行服务行为，还是仅做源码文本断言；识别测试遗漏、测试名/断言语义漂移、假阳性和缺少多进程/真实 socket 场景的地方。
9. 诊断拉取、日志传输、三节点模拟和 Windows 生命周期相关路径是否与普通 LAN 消息共用或隔离状态、数据库和端口；仅在材料可证明时下结论。

每项发现必须给出唯一编号、风险等级、精确文件路径和行号、触发前提、调用/事件顺序、预期与实际差异、影响、直接源码证据、现有测试覆盖与最小复现建议。严格区分“材料直接证明”“高可信待验证”“一般建议”。

边界：
- 本组没有 Android TrackingService.java/LanChatStore.java，也没有生产设备数据库、密钥、当前安装文件或现场日志。
- 不得推断未提供文件、运行配置、数据库实际内容或设备行为。
- 若数据库路径依赖环境变量、启动参数或外部配置，而材料不能确定实际值，必须列为待补证据。
- 不要引用其他批次的审计发现或把第三方先前报告当作本批证据；请仅依据本批实际材料独立得出结论。
- 不要修改源码，不要提交修复。
\`\`\`

## 5. 报告交付与归档纪律

- 04B1–04B4 每组都必须先有完整性核验结果；任何一组不完整，不得把 04B 作为整体开始正式审计。
- Gemini 正式报告需明确说明各文件读取范围、服务调用链证据和未提供上下文。
- 收到报告后，本方只做报告交付完整性检查、原样归档和 Tracker 更新；不提前技术复核，不对发现排序或修正。
- 01A–05 全部第三方报告收齐后，才启动固定基线统一复核。
- 未经另行授权，不修改业务源码、不合并、不部署、不安装 APK、不做真机验收。
