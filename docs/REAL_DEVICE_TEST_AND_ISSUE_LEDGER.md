# 真机测试与问题闭环台账

> **项目级记录入口。** 本台账位于生产权威仓库 `shua00/rebackmyphone3` 的权威分支 `feature/lan-p2p-v2-only`。项目全局当前状态仍以 [GOVERNANCE_MASTER.md](GOVERNANCE_MASTER.md) 为唯一权威入口；本文件承载真机测试逐轮记录和问题闭环明细，不与治理总控竞争全局状态权威。
>
> 从本台账建立后的下一轮新真机测试开始执行。按测试应用的 **#编号** 建立记录，并以 APK SHA256 / Git commit 绑定被测版本。**不为建立台账而回头重复审计 rz/1212、rz/1213、rz/1216/3973。** 历史测试如将来确需追溯，按原测试 #编号比较代码差异和既有证据，不重新开展无目标的日志审计。

## 1. 权威关系与职责

- `GOVERNANCE_MASTER.md`：唯一全项目当前状态入口；只维护当前摘要、阶段状态、阻塞、授权和证据链接。
- 本台账：真机测试 #编号索引、测试版本绑定、相对基线代码差异、现场结果、Issue 明细及修复/复验闭环。
- 专题文档：保存特定模块的技术设计、协议、实现细节和专题验收证据。
- 测试仓库/隔离分支：保存候选代码与验证证据；不得将候选分支上的文档当作项目权威状态。
- 证据层级分开记录：源码审计、单测、CI、模拟器、真机是不同证据。CI 通过不代表真机通过；修复提交不代表问题已关闭。
- 生产运行时代码、测试代码、workflow 和 PR 的修改/合并仍遵守治理总控中的授权边界。

## 2. 测试编号总表

每轮新测试先登记一行。一个测试编号可覆盖多台设备、多个方向和多个网络场景；如同一编号分多次执行，使用子项标识（例如 `#NNNN-A`、`#NNNN-B`），不要另造不连续编号。

| 测试编号 | 日期/时区 | 设备/系统/ROM | APK 名称 / SHA256 | Build/version | Git 分支 / commit | 对比基线编号 / commit | CI Run / 结论 | 场景范围 | 结果摘要 | Issue IDs |
|---|---|---|---|---|---|---|---|---|---|---|
| 下一轮测试时新增 | | | | | | | | | | |

## 3. 问题总表

每个独立问题分配唯一 ID（`REAL-001` 起）。同一根因跨多个测试编号复现时沿用同一 Issue，并追加复现记录；不同根因不得为了减少条目而合并。

| Issue ID | 首次测试编号 | 设备/场景 | 问题摘要 | 分类/严重度 | 状态 | 修复 commit | 完整 CI | 修复版测试编号 | 真机复验 |
|---|---|---|---|---|---|---|---|---|---|
| REAL-001 | PHONE-ROUND-2027-01-01-CHAT-REGRESSION | PC Rescue2 + Android ZTE/Redmi Note 8 | Integration 最新版 PC 收到 HELLO 但 ACK Path 不可用，未收到群聊 payload；同时发现 Peer ID mismatch | PRODUCTION_DEFECT（Integration runtime scope）/ S1（暂定） | INVESTIGATING | — | — | 待修复后 | 待复验 |

状态统一使用：
- `OPEN`：新发现，尚未完成归因。
- `INVESTIGATING`：正在分析现场证据和代码差异。
- `FIX_IN_CANDIDATE`：候选分支已有修复，验证未全部完成。
- `CI_PASSED_WAITING_DEVICE`：修复提交的完整 CI 已通过，等待真机复验。
- `DEVICE_RETEST_FAILED`：修复版真机复验失败，继续开放。
- `CLOSED_VERIFIED`：修复版精确 commit 的完整 CI 通过，且相同或明确等价场景真机复验通过。
- `DEFERRED`：经明确决策暂缓，记录原因、风险和重新评估条件。

分类沿用项目缺陷台账规范：`PRODUCTION_DEFECT`、`MODEL_DEFECT`、`TEST_DEFECT`、`ENVIRONMENT_FAILURE`、`INCONCLUSIVE`；严重度沿用 S0–S3。证据不足时标记待确认，不猜测根因。

## 4. 单轮测试记录模板

### Test #NNNN — YYYY-MM-DD

**A. 被测版本绑定**
- 应用测试编号：
- 测试日期/时区：
- 设备型号 / Android API / ROM：
- APK 文件名 / SHA256：
- versionName / versionCode / Build 时间：
- Git 仓库 / 分支 / commit SHA：
- GitHub Actions Run ID / URL / 最终状态：
- Artifact 名称 / ID / 来源：
- 是否能从 APK 内部 BuildInfo 或构建产物可靠绑定 commit：是 / 否；证据：

**B. 相对基线的代码差异（必填）**
- 基线测试编号 + APK SHA256 + commit：
- 本轮 commit 范围：
- 变更文件清单：
- 与测试目标直接相关的类 / 方法 / 调用链差异：
- 测试/模拟器/CI 变化：
- 本轮未改变或未覆盖的代码路径：
- 差异证据（commit compare / PR diff / 文件 Blob）：

**C. 设备与场景**
- 网络拓扑（STA / AP / 热点 / VPN / 移动网络等）：
- 设备角色、接口与必要网络信息（脱敏）：
- 操作步骤和测试数据：
- 预期行为：
- 执行次数、消息/文件大小、等待时限：

**D. 逐项现场结果**

| 序号 | 时间 | 设备/方向 | 场景/操作 | 实际结果 | 预期结果 | PASS/FAIL/未执行 | 原始证据路径 |
|---|---|---|---|---|---|---|---|
| 1 | | | | | | | |

**E. 发现的问题**
- 新增 Issue IDs：
- 关联既有 Issue IDs：
- 若未发现问题，写明“在本轮已执行场景中未观察到新问题”，并列出未覆盖边界。

**F. 本轮结论**
- 已验证场景：
- 失败场景：
- 未执行/证据不足场景：
- 是否满足进入下一批的门槛：
- 下一步及责任边界：

## 5. 单个问题详细记录模板

### REAL-NNN — 问题标题

- 状态：
- 主分类 / 次级标签 / 严重度：
- 首次测试编号 / 日期：
- 后续复现测试编号：
- 设备 / Android 版本 / ROM：
- 受影响 APK SHA256 / Build：
- 受影响 Git commit / 分支：
- 对比基线测试编号 / commit：
- 复现网络拓扑与步骤：
- 预期行为：
- 实际现象与频率：
- 原始证据（文件路径、时间范围、日志/诊断 ZIP/截图）：
- 相关代码文件、类、方法和生产调用链：
- 基线与问题版本的具体代码差异：
- 根因判断：`CONFIRMED` / `LIKELY` / `UNKNOWN`：
- 根因证据与已排除假设：
- 修复方案及风险：
- 修复分支 / PR：
- 修复 commit SHA：
- 完整 CI Run ID / URL / Job 数 / 结论（必须所有 Jobs 结束）：
- 修复版 APK SHA256 / Build / commit 绑定：
- 真机复验测试编号、设备和场景：
- 真机复验结果与证据：
- 关闭依据 / 暂缓原因：

## 6. 固定闭环

1. **测试前登记**：先写入测试 #编号，绑定 APK SHA256、Build、commit、CI 和设备/场景；选择明确的基线编号。
2. **代码差异比较**：比较本轮与基线的提交范围、文件清单和关键调用链，确认本轮真正改变了什么；不能只凭版本名推断。
3. **现场执行与留证**：按场景逐项记录 PASS / FAIL / 未执行，保存原始证据并注明时间；不能只写总体印象。
4. **逐项建 Issue**：每个独立问题建立唯一 ID，先记事实再做归因；没有新问题也记录覆盖范围和未覆盖边界。
5. **候选修复**：按项目授权边界在隔离候选中修复；Issue 关联修复 commit 和完整 CI。
6. **真机复验**：使用精确 SHA 绑定的修复 APK，在相同或明确等价场景复验；失败继续开放。
7. **关闭与汇总**：只有完整 CI 与真机复验均满足该 Issue 验收条件，才标记 `CLOSED_VERIFIED`；同步更新本台账和治理总控摘要/链接。

## 7. 建立时状态

- 本台账建立时尚未登记新的真机测试编号；从下一轮新测试开始使用。
- 不追补、不重审既有 `rz/1212`、`rz/1213`、`rz/1216/3973`。
- INIT-04 候选的自动化 CI Run #4021（ID `49818170809`）10/10 Jobs 成功；ZTE A2023BH Android 11 真机验收仍待执行。该信息只作为建立台账时的当前任务指针，不构成真机问题关闭或验收通过。


## 8. 2027-01-01 PC Rescue2 / Android 群聊回归

### REAL-001 — Integration PC Rescue2 无法接收 Android 群聊消息

- **状态：** `INVESTIGATING`；现场症状已观察，Path None 的具体子原因尚未确定；未实施修复。
- **分类/严重度：** `PRODUCTION_DEFECT`（仅指 Integration 候选运行时代码缺陷，不表示 Production 权威分支已出现同一代码回归）；S1 暂定，待按影响范围复核。
- **关联现场轮次：** `PHONE-ROUND-2027-01-01-CHAT-REGRESSION`；关联测试逃逸审查 `TEST-ESCAPE-PHONE-ISSUE-0002`。
- **Android 版本：** ZTE A2023BH 与 Redmi Note 8 日志均标记 `20261229-0842-V2520 (协议 v2)`；用户确认 0842 为 UTC+8 构建时间。强关联 Integration Build APK #4953 / SHA `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`（Job 08:41:59–08:44:23 UTC+8）；尚未取得 APK 内部 BuildInfo/字节哈希与 commit 的独立绑定。
- **PC 版本：** 用户确认最后运行当前 Integration 集成分支最新版。PC 最新启动日志为 2027-01-01 13:38:39 UTC+8；源码时间映射基线 `9ac4fc65f6a7f54d3684d85f7c7c97e58aaaa3fd`。日志 `git_commit=unavailable`，所以 SHA 为时间/分支映射，不是日志内嵌证明。调查时 Integration HEAD 为 `22a4d80e35a045e675930876329c2305911e2b37`；本问题涉及的 PC 接收/Path 文件与 PC 启动时 Blob 相同。
- **Production 对照：** Production 权威分支调查时 HEAD `aebdf74b02385f5a4c425c6039a76658a61dfccc`。该分支当前 PC 接收仍是普通 UDP `recvfrom/sendto`，并保留有限广播兜底；没有 Integration 12/26–27 的强制 ingress Path-bound ACK 变更。Production runtime 未修改、未同步、未部署。本次报告不能写成 Production 分支已实测复现同一代码故障；12/12–12/25 历史成功日志仅作为现场功能对照。
- **历史对照：** 12/12、12/15、12/16、12/25 PC 日志在真实 LAN IP `192.168.1.178` 上均记录 chat.message/chat.fragment 接收与持久化；12/25 记录 19 条 chat.fragment、17 条分片 ACK、3 条最终 ACK 成功。
- **本轮直接观察：** 1/1 PC 两次启动都看到 `192.168.1.178`，但 `subnet_broadcasts=` 为空、`beacon_sent=0`；共收到 27 条 `peer.hello`，54 条 `peer_hello_ack_send_failed`；HELLO ACK 失败原因包含 `PathMetadataUnavailable`；未观察到 `chat.fragment` 或 `chat.message` 处理事件。
- **PC 代码关联：** Integration `lan_p2p_network_paths.py::enumerate_ipv4_paths()`依赖 psutil，导入失败/接口查询异常会静默返回空集合；Windows ingress Path 解析失败时数据仍可解码，但 `send_datagram_on_path()`拒绝空 Path。12/26–27 提交 `81a9b12c`、`6dc11e73`引入 Path metadata 与 Path-bound ACK，移除旧广播兜底。
- **已确认部署契约缺口：** LAN-P2P requirements 有 psutil；Rescue2 admin requirements 不含；组件 ZIP 不携带第三方依赖，部署说明未强制安装/验证 LAN-P2P requirements。现场是否缺 psutil仍未知。
- **重要排除：** Path None 不能单独解释 PC 没有任何 chat.fragment 事件，因为 Listener 在无 Path 时仍会向 dispatcher 提交已解码的数据报，分片存储发生在 ACK 尝试之前。需要结合 Android Route 准入解释 payload 未发出。
- **Android 发送链：** V2520 的固定收件人必须有当前 Peer×Path RouteBinding 才能进入群聊 payload dispatch；数据库 endpoint 只是 challenge 候选。PC HELLO ACK 失败导致 Route admission 失败可解释没有 chat.fragment，但目前缺少同一 challenge nonce 的逐条关联日志，整体因果标记为 LIKELY。
- **第二独立症状：** ZTE 日志记录旧 PC Peer ID `rescue2-e863f19023bb48eaad95b2b0ca20d100` 与新 Peer ID `rescue2-843e809e20c544aa82c9b6315fe13743`，并有 8 次 `DIRECTED_PEER_MISMATCH`。身份 mismatch 是直接事实；不同目录没有沿用同一 `chat_dedup.sqlite3`是合理解释，但尚未取得现场 DB 路径/文件身份佐证。
- **用户确认环境背景：** `192.168.1.178` 是真实 PC LAN IP；PC 当时开启 v2rayN；PC 确实试过不同版本 Rescue2；最后运行的是 Integration 最新版。不得把虚拟接口 IP 擅自归属 v2rayN，也不得将 v2rayN 当作已证实根因。
- **原始证据：** `shua00/tempfs/rz/270101/rescue2_runtime.log`；`ZTE_A2023BH_a631_20270101_133859_668202.log`；`Redmi_Note_8_9bbf_20270101_133900_011932.log`；`Redmi_4X_17ccf_20270101_134154_339472.log`；历史 PC 日志 `rz/1213`、`rz/1215/3857`、`rz/1216/3973`、`rz/1217/4029/1225`。
- **专题分析：** Integration `docs/repair-reviews/REAL_DEVICE_PC_RESCUE2_GROUP_CHAT_REGRESSION_20270101.md`。
- **修复方向（未授权实施）：** 明确 psutil 依赖与启动诊断；复用 Listener Path 快照并按网络事件更新；区分 Packet Info/ifIndex/Path 枚举失败；补 Windows 真实多接口 HELLO→ACK→Route→群聊 E2E；制定 Peer DB 升级/换目录迁移契约；验证 Android Route 恢复后 Outbox 及时重发。不得放宽身份校验或退回无条件 payload 广播。
- **后续基线：** 修复必须从实施时最新 `integration/device-finder-mainline` HEAD 开始；Production 保持冻结，除非未来另行明确授权。
- **修复/CI/复验：** 尚无修复 commit、CI Run、修复版 APK 或真机复验；不得关闭。


### REAL-001 — 2027-01-01 全量日志分析补充（计数纠正与独立问题候选）

- **补充主报告：** Integration `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`；此报告扩展到 PC、ZTE、Note 8、Redmi 4X，不再局限于群聊。
- **计数纠正：** PC 的实际 `peer_hello_ack_send_failed` 为 27 次；旧记录中的 54 把 27 条 traceback 标题重复计入。旧计数由本补充记录纠正。
- **因果边界修订：** Android 端有 14 次对 PC 新 ID 的 Route verified，但 PC 日志在 13:09–13:40 无对应入站 HELLO，第二个有记录进程 13:38:39 才启动。另有未记录 PC responder/进程或日志覆盖缺口的可能性很高；当前不能把所有 Route verified 都归因于这份 PC runtime log。
- **身份连续性：** Android Build APK #4552 与 #4953 的 diagnostic Debug APK 证书指纹不同；CI 无固定 Debug keystore。API30/API35 的 ANDROID_ID 受 app-signing key 作用域影响，构建签名不稳定是 ZTE/Note8 Peer ID 漂移的高置信度解释；具体每个历史 ID 与 APK run 的映射仍待证。PC Peer ID 由模块目录下 `chat_dedup.sqlite3` 持久化，不同目录可能产生不同 ID。
- **新增独立候选（暂不分配新 REAL/PHONE issue ID）：** Note 8 持续无定位；PC 日志上传 URL 首次选错接口地址；HTTP 200 返回 HTML 导致下行 JSON 解析失败；多重周期唤醒成本；hotspot/STA+AP/Android VPN 场景覆盖缺口。均以 Integration 主报告的证据和置信度为准。
- **当前状态：** `REAL-001` 与 `PHONE-ISSUE-0002` 继续 OPEN / INVESTIGATING；Phase A 全量只读分析尚未冻结。待全部日志问题盘点完成后统一更新 Production issue 台账。
- **边界：** 本轮仅文档登记；Production runtime/tests/workflow/build/schema 保持冻结；不实施修复、不触发 CI/AVD、不要求用户 PC 现场操作；不把现场问题混入 U01–U39。


### REAL-001 补充 — Windows UDP 多进程共享端口风险

Integration 与 Production 的 `rescue2.py` 均在 UDP 8889 wildcard bind 前设置 `SO_REUSEADDR=1`，无 `SO_EXCLUSIVEADDRUSE`。Microsoft 文档指出 Windows 上多个 sockets 共享端口时收包行为不确定。结合 PC 多目录/多版本背景及 Android 端在 PC 日志空档验证 .178:8889 的现象，旧 Production Listener 与 Integration Listener 可能竞争同一 UDP 端口；旧版 `recvfrom/sendto` 可成功 ACK，而 Integration Path gate 失败。此为高优先级关联候选，尚未证明现场并发进程。Production runtime 继续冻结；无代码修复。


### REAL-001 — Phase A 全量现场日志分析冻结补充（2027-01-01）

- **状态：** 现有现场日志和可用源码的离线分析已完成并冻结；`REAL-001` 仍 OPEN，等待下一阶段修复批次决策，不得关闭为已解决。
- **证据主报告：** Integration `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`，当前 Integration HEAD `8511457cb3f2acdabfce525229880b3c0af3e039`（文档归档）；分析运行时代码基线 `251e35b8`。Production 运行时代码基线 `815e646e`，继续冻结。
- **本轮分析候选：** PC Path/ACK；PC/ZTE Peer ID 漂移与旧 Outbox recipient；Windows UDP 多进程共享端口风险（并发未证）；PC 日志上传 URL 默认路由选择；HTTP 200 + HTML；周期唤醒成本；Listener no-path 误报；Peer store/registry 拒绝原因精度；文件传输/网络场景覆盖缺口。
- **Note 8 定位排除：** 用户确认其为长期系统问题，本轮暂不分析，不进入修复候选；保留原始证据。Note 8 其他问题仍在范围。
- **未决边界：** PC responder/runtime/nonce 无法从现有日志归属；现场 APK安装与DB状态未知；PC上传地址纠正后无成功样本；HTML来源需服务端/代理证据；没有真实耗电测量；文件传输未端到端验收。
- **问题状态：** `REAL-001`、`PHONE-ISSUE-0002`、`TEST-ESCAPE-PHONE-ISSUE-0002` 保持 OPEN / INVESTIGATING。未新增新的 REAL/PHONE issue ID。
- **治理：** Production runtime/tests/workflow/build/schema 不修改、不部署；本轮仅更新权威文档。下一步先出统一修复批次建议，未经用户明确授权不实施、不触发 CI/AVD、不要求用户 PC 现场操作。


### REAL-001 — WP1/WP2 文件级计划补充（2027-01-01）

- **状态仍为 OPEN。** 仅完成 Integration 最新源码的文件级只读复核与红绿测试设计。
- **新增确认项：** PC `DF_RESCUE_DB_PATH` 在部署身份文档中已承诺，但 Integration `rescue2.py` 未读取该环境变量；数据库路径仍默认为脚本目录。属于部署契约实现缺口。
- **修复边界：** WP1保留按入站datagram动态解析Path，不采用可能过期的启动快照；补 psutil 依赖诊断和部署包安装指引；Windows UDP 8889改为独占监听并做双进程测试。WP2A稳定诊断Debug签名、实现PC DB路径覆盖；WP2B可信身份替换和旧Outbox迁移必须单独审批。
- **身份签名因果尚未证实：** 当前Android Peer ID从持久化 `saved_device_id` 读取，首次生成依赖 ANDROID_ID；CI Debug APK无固定签名配置。签名变化+卸载重装可解释身份变化，但缺少现场 APK cert fingerprint，保持“高置信度机制解释”而非根因定论。
- **依据：** Integration文件 `REAL_DEVICE_WP1_WP2_FILE_TEST_PLAN_20270101.md`；运行时代码基线仍为 `251e35b8`，最新文档HEAD另见 Integration 分支。
- **治理：** 无运行时代码/测试/workflow/build/schema改动；无CI/AVD、无APK部署、无用户PC操作。Production runtime继续冻结。
