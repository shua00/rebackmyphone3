# Device Finder AVD 验收平台：既有资产盘点、架构原则与演进计划

- **记录日期：** 2026-12-27
- **资产 ID：** `AVD-PLATFORM-001`
- **状态：** `DESIGN_BASELINED / IMPLEMENTATION_NOT_STARTED`
- **权威实现分支：** `integration/device-finder-mainline`
- **治理映射：** Production `feature/lan-p2p-v2-only` 仅记录 Integration 资产与状态，不表示 Production 已同步。
- **范围：** Android Virtual Device (AVD) 自动化验收平台、场景模块、执行选择、诊断和证据管理。
- **非目标：** 本文不授权 Production runtime、应用测试代码、CI workflow、APK、部署、设备或服务变更。

## 1. 目的与核心决策

AVD 验收能力必须作为可长期复用的工程资产建设，而不是一次性测试脚本，也不是每增加一个需求就重新设计一套双模拟器环境。

**核心决策：平台能力与验收场景分离。** 复用现有双 AVD、Instrumentation、E4 debug process harness、ADB 诊断和清理经验；场景以独立测试类/小型模块接入。初期不建设动态类加载、复杂插件注册中心或第二套测试框架。

必须同时满足：
1. **可选择：** 按变更风险和目标选择场景组合，不必每次运行全部昂贵测试。
2. **可复用：** AVD 生命周期、角色分配、ADB timeout、网络快照、日志、artifact、清理和结果汇总只实现一次。
3. **可组合：** 一个验收配置可以组合基础拓扑、协议、生产投递、网络切换、故障恢复等场景，并声明依赖。
4. **可扩展：** 新验收优先新增场景模块/参数，不复制 Host orchestration、ADB helper 和诊断流程。
5. **可追溯：** 每次结果绑定 commit SHA、workflow/run、API level、AVD image/emulator version、场景参数、测试结果和 artifacts。
6. **有边界：** AVD/CI 证据不能冒充 OEM 真机、真实无线射频、多厂商 STA/AP/VPN、现场交付或功耗测量。

## 2. 既有资产盘点（基于 Integration 当前源码）

### 2.1 双 AVD Host workflow

**资产：** `.github/workflows/e4-gate1-dual-avd.yml`

已具备：
- Ubuntu runner、JDK 17、Gradle 8.4、KVM 和 Android Emulator 环境准备；
- 两台独立 cold-boot API 30 AVD，分别作为 Sender / Receiver；
- Guest Wi-Fi 地址、子网和网络状态检查；
- G0 直接 Guest-to-Guest UDP Echo；
- G1 生产 TrackingService 投递场景；
- AVD-N1 Wi-Fi loss/recovery 与 AVD-N2 NetworkCallback burst 场景；
- phase timing、失败网络快照、bounded logcat、诊断 artifact；
- ADB/进程超时与 best-effort cleanup，避免 Host 端永久挂起。

**当前局限：**
- G0/G1/N1/N2 仍由一个较大的 workflow 编排，场景选择粒度有限；
- ADB helper、启动、诊断和 cleanup 有相当部分内嵌于 workflow shell；
- workflow 固定 API 30 双 AVD，不能据此宣称 API 级矩阵已建立；
- `workflow_dispatch` 目前没有形成标准化的场景选择参数契约；
- AVD Guest 网络是 Emulator 提供的网络环境，不等于真实物理 Wi-Fi/射频拓扑。

### 2.2 已有 Android Instrumentation 场景资产

| 资产 | 当前文件 | 已证明的内容 | 不能据此证明 |
|---|---|---|---|
| G0 双 AVD UDP 拓扑 | `E4DualAvdUdpTopologySmokeTest.java` | 两台独立冷启动 Guest 的 Wi-Fi Network/LinkProperties/本机地址/Peer Route 检查及 Guest-to-Guest UDP Echo | Device Finder Peer 认证、Peer×Path 授权、生产聊天投递 |
| G1 生产投递 | `E4DualAvdProductionDeliveryTest.java` | 两台 AVD 通过真实 TrackingService 路径执行长消息、分片、ACK、Inbox 和恢复相关流程 | 完整 Peer 发现和真实 Peer×Path 授权链；测试配置存在 `skipRouteBinding`，该边界必须保留 |
| 网络切换 | `E4NetworkSwitchIntegrationTest.java` | 生产 TrackingService 的 Wi-Fi loss/recovery、Network/Path revision、Primary Listener 所有权与回调风暴后的稳定性 | OEM STA+AP、VPN、多真实接口、漫游及无线驱动行为 |
| 进程/SQLite 隔离 | `E4IndependentProcessIsolationTest.java` | Debug Service 处于不同 Linux PID、独立 SQLite 文件，数据不串读 | 两个独立 Guest 的网络通信；同一 Emulator 内两个进程不能替代双 AVD |
| ART 协议向量 | `U01ArtProtocolVectorTest.java` | 在真实 Android ART 上运行共享 Python golden vectors，验证编码字节、解码、v1/legacy拒绝和 malformed UTF-8 | 完整 LAN 发现/投递；未通过的 API 运行不能算已验收 |

### 2.3 已有 Debug 测试支撑资产

- `E4CrossProcessSessionHarness.java`：Debug-only 测试会话控制与跨进程协调。
- `E4LocalProcessService.java`、`E4RemoteProcessService.java`：独立进程角色。
- `E4ProcessProbeService.java`：进程/SQLite 探测支撑。
- 上述组件是测试夹具，不是 Production 运行时模块；必须保留 Debug/test source-set 隔离，不能被正式 APK 带入或被误认为生产功能。

### 2.4 协议和共享 fixture

- `app/src/test/resources/lan_p2p_chat_vectors.json`：Python/Android 共用协议 golden vectors。
- Robolectric 侧已有协议向量测试；`U01ArtProtocolVectorTest` 把其中一部分推进到真实 ART。
- U01 当前仍为 `ART_VALIDATION_OPEN`：历史 Run `#52090413360` 失败，不能把 ART 资产存在等同于 ART 验收通过。应先修复并完成 API 30/API 35 的真实 ART 运行，再将它登记为可复用的通过证据。

### 2.5 既有文档资产

本平台设计与以下既有标准协同，不另建重复制度：
- `docs/ENGINEERING_VALIDATION_STANDARD.md`：风险导向验证层级、known-bad/fault injection、CI终态和测试逃逸复盘。
- `docs/AUTOMATED_SIMULATION_ENGINEERING_PRACTICE.md`、`docs/AUTOMATED_SIMULATION_TESTING_GUIDE.md`：仿真工程和测试实践。
- `docs/ENGINEERING_ASSET_REGISTRY.md`：验证资产元数据、状态和复现要求。
- `docs/UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md`：网络事实、Path、Listener 和路径生命周期架构约束。

## 3. 目标平台结构

初期按五个薄层组织，尽可能复用现有文件和约定：

1. **Host Orchestrator（workflow 层）**
   - runner/SDK/JDK/Gradle/Emulator 安装；
   - AVD 创建、冷启动、serial 管理、角色分配；
   - 场景选择和依赖排序；
   - timeout、取消、进程组终止和最终清理。
2. **Topology/Profile（配置层）**
   - AVD 数量、API、image、设备 profile；
   - Sender/Receiver/Observer 角色；
   - 网络初始状态和可执行的网络变更；
   - 端口、nonce、peer 地址等运行参数。
3. **Scenario Modules（场景层）**
   - 使用 Android Instrumentation/JUnit 作为首选载体；
   - 每个场景只表达目标行为、前置条件、成功判据和失败信息；
   - 通过统一 instrumentation arguments 接收角色和配置；
   - 场景不得自行复制 AVD 启停和 Host 清理。
4. **Shared Harness Utilities（共享支撑层）**
   - bounded ADB 调用、状态快照、日志、phase timing、artifact；
   - Guest 侧网络/进程状态探测；
   - 仅封装语义一致且确有重复的逻辑，不为抽象而抽象。
5. **Evidence & Reporting（证据层）**
   - JUnit XML、logcat、dumpsys/connectivity、ip route/address、phase timing；
   - workflow/run、commit、API/image/emulator version、场景选择和 artifact 关联；
   - 区分测试断言失败、环境/基础设施失败、timeout/cleanup失败和证据采集不完整。

### 3.1 轻量插件契约

初期“插件”指可独立选择的场景模块，不要求运行时动态加载代码。每个模块必须声明：

- Stable Scenario ID 和测试入口；
- 目的、风险类别、成功判据；
- API/AVD数量/角色要求；
- 前置条件、依赖场景和互斥条件；
- 可配置参数及默认值；
- 最大运行时间、资源和清理责任；
- 产生的报告/日志/artifact；
- 证据保真度、已知限制和不覆盖范围。

新场景通过 allowlist 注册（测试类/方法映射），不能把任意外部字符串直接拼接为 shell 命令。场景失败后仍须运行必要的诊断和清理步骤。

### 3.2 不做的抽象

- 不做通用动态插件加载器、反射扫描市场或复杂依赖注入框架；
- 不做第二套 Android test runner；
- 不复制现有 E4 harness / ADB timeout / process cleanup；
- 不把所有场景强行改成同一种测试形态；
- 不将单台 AVD 多进程测试标记为双设备网络测试；
- 不为选择性执行而削弱必需的 CI gate 或跳过依赖场景。

## 4. 场景目录与可选执行组合

| Profile | 场景组合 | 典型触发 |
|---|---|---|
| `smoke` | AVD启动、Guest网络就绪、G0 UDP拓扑 | Emulator/网络基础变更 |
| `protocol` | U01 ART vectors + 必要协议单测/Robolectric | 协议、canonical JSON、UTF-8、认证封装变更 |
| `process` | 独立PID/SQLite隔离 | Service进程、数据库隔离、进程模型变更 |
| `delivery` | G0 + G1生产投递 | TrackingService、分片、ACK、Inbox/Outbox变更 |
| `network` | G0 + AVD-N1/N2 | NetworkCallback、Path/Listener、网络切换变更 |
| `recovery` | G1 + 网络切换 + 后续故障恢复插件 | Route/Lease/Listener revoke、Path A→B变更 |
| `full` | 当前所有已实现且适用的插件 | release candidate、专项完整验收 |

这些 profile 是规划中的选择接口，不代表当前 workflow 已支持上述命令或 UI。初期可先通过 workflow_dispatch 的受控输入或独立 job 选择测试类实现；默认值应安全且可复现。

**依赖原则：** G1 依赖 G0 网络拓扑可用；网络切换依赖 Guest 网络和生产 Listener 就绪；恢复场景依赖生产投递基线。选择 profile 时自动展开依赖，不能只运行末端场景。

## 5. CI 触发与成本治理

- PR/Push 的快速单测和静态检查继续作为低成本默认层。
- 只在 Android 网络/Service/协议相关源文件或验收基础设施变化时触发相应 AVD 插件；文档-only 变更不应无意义启动双 AVD。
- 高成本双 AVD Gate 保留独立、显式的 workflow/job，并可手动运行。
- API 30/API 35 ART 运行应由协议相关变更或明确验收请求触发；U01 通过前不得把该 job 标成稳定绿灯。
- Full profile 用于候选版本/专项批次，不应成为每次无关提交的默认负担。
- 所有 required job 必须达到终态；按 profile 选择不构成绕过分支要求或隐去失败。
- AVD emulator 启动、测试执行、诊断采集、清理分别计时，长期观察 flaky、timeout 和 runner 成本。

## 6. 验收资产和证据标准

每次运行至少记录：
- commit SHA / 实际 checkout SHA；
- workflow 文件版本、Run ID、Job ID 和每个 Job 的终态；
- API level、system image、Emulator 版本、AVD profile；
- 场景 ID、方法名、角色、参数、依赖展开结果；
- 测试总数、失败/错误/跳过数和 JUnit XML；
- Guest 网络状态、必要的 logcat/dumpsys 和 Host phase timings；
- artifact ID/下载文件 SHA256（若用于后续现场版本归因）；
- cleanup 结果、遗留进程/AVD/Socket 检查；
- 已证明/未证明事项和残余风险。

失败分类：
1. **ASSERTION_FAILURE：** 目标行为/不变量不成立；
2. **ENVIRONMENT_FAILURE：** runner、SDK、镜像、KVM或Emulator环境不可用；
3. **ORCHESTRATION_FAILURE：** ADB卡住、角色编排、超时或Host进程管理失败；
4. **CLEANUP_FAILURE：** AVD、进程或资源未按契约终止；
5. **EVIDENCE_INCOMPLETE：** 测试可能执行，但日志/XML/artifact不足以判断。

不得把环境失败误报为产品缺陷，也不得把 instrumentation 成功但 Host 未清理/未退出误报为整轮通过。

## 7. LAN-P2P 验收分层（G0–G3）

### G0 — AVD 与网络基础
目标：证明 Emulator Guest 网络和双设备拓扑基础可用。现有 G0 UDP smoke 是基础资产。退出条件：独立 AVD、地址/路由/Network 事实、Guest-to-Guest UDP 双向 Echo、角色退出和 cleanup 可重复。

### G1 — Device Finder 真实应用链路
目标：由真实 TrackingService/协议/Listener/Inbox/ACK 路径完成双 Guest 投递。现有 E4 Gate 1 是部分基础。后续需审计并补齐 Peer 发现、真实身份认证、Peer×Path route binding 和完整授权链；当前 `skipRouteBinding` 测试配置不能作为这些能力的证明。

### G2 — 网络变化与故障恢复
目标：验证 NetworkCallback、Path Generation、Listener Lease、ACK ingress、Route fallback 和恢复边界。已有 AVD-N1/N2 覆盖 Wi-Fi loss/recovery 与 callback burst；仍需针对真实 Path A→B、Lease revoke race、迟到 ACK 和多路径组合建立可控故障场景。AVD 场景只能验证模拟器支持的行为。

### G3 — 跨 API 与回归稳定性
目标：按风险选择 API 30/API 35 等运行矩阵，验证协议和生命周期兼容性、重复运行稳定性与失败诊断。U01 ART 是首个 API 30/API 35 资产，但当前失败/OPEN，先修复再纳入通过基线。不能为追求矩阵数量而对每次变更全量启动所有 API。

## 8. 近零能耗与资源边界

AVD 本身不是手机 idle 功耗测量工具。对生产代码的验收仍需结合静态资源审计、instrumentation trace、真机 idle/active 测量。

每个网络/恢复插件需检查：
- NetworkCallback 是否事件驱动，是否存在额外轮询/定时扫描；
- listener/socket/multicast lock 是否只在需要时持有并由正确 owner 释放；
- callback storm、网络切换和失败重试是否有界；
- idle CPU、wakeups、网络包量和后台工作是否有可测代理；
- AVD 中未模拟的 OEM 电源策略、射频和驱动行为是否明确列为真机验证项。

不能因为 AVD 测试通过、没有明显 log 或没有新增线程，就宣称近零能耗已证明。

## 9. 演进计划与阶段退出条件

### Phase A — Asset Baseline（当前）
- 完成现有 workflow、Instrumentation、Debug harness、golden vectors 和文档资产盘点；
- 固定本文件为 AVD 专题主记录；
- 登记各资产的能力、限制、来源和状态；
- 不改 runtime、不重写 workflow。

**退出：** 资产清单和证据边界完成；权威文档索引一致。

### Phase B — Reuse Boundary Audit
- 对 E4 workflow shell、Instrumentation helper、Debug service harness 做重复逻辑盘点；
- 区分必须保留的场景特有逻辑与可共享的 ADB/diagnostic/cleanup；
- 先证明至少两个现有场景可复用同一 helper，再决定抽取边界；
- 审计 workflow trigger、path filter、API matrix 和失败分类。

**退出：** 有精确重复点、调用者、迁移计划和回归用例；没有为了抽象而抽象。

### Phase C — Selectable Scenario Execution
- 引入 allowlist 场景目录和 profile/dependency 定义；
- 通过受控 workflow_dispatch inputs 或 job matrix 选择场景；
- 保留原有默认 E4 Gate 行为和 required checks，不静默改变门禁；
- 输出统一场景清单、参数、结果和 artifact summary。

**退出：** 至少 smoke/protocol/delivery/network 四类场景可选择执行；依赖自动展开；不复制启动/诊断/清理代码。

### Phase D — Shared Harness Extraction
- 只抽取经 Phase B 证明重复的 ADB bounded execution、Guest snapshot、diagnostic collection、phase timing、cleanup；
- 保持 helper 可直接运行、可单测、超时明确；
- 任何抽取都要做旧/新 workflow 结果等价对照。

**退出：** 至少两个不同场景复用同一支撑实现；known-bad 与正常场景均能验证；cleanup失败可检测。

### Phase E — G1/G2 Coverage Expansion
- 补真实应用 Peer discovery/authentication/Peer×Path route binding 验收；
- 补 Path A→B 真实调用链、Lease revoke、ACK迟到/重复/错误 ingress 和多网络切换；
- 对每项明确 AVD 可模拟的事实及真机残余风险。

**退出：** 生产调用链、失败路径、持久化结果和资源生命周期均有可追溯测试证据；不以 helper 直接调用替代真实入口。

### Phase F — G3 Matrix & Regression Policy
- 修复并通过 U01 ART API30/API35；
- 根据风险和耗时建立 API matrix 与 nightly/release-candidate profile；
- 统计 flaky、运行时长、失败类型和诊断完整度。

**退出：** API矩阵有明确覆盖理由；CI required job 和人工专项验收边界清晰；不把每次提交都变成全矩阵。

## 10. 当前状态、未完成项与授权边界

- **设计：** 已建立本平台资产盘点、架构边界和 Phase A–F 计划。
- **现有工具：** E4 dual-AVD workflow、G0、G1、N1/N2、process/SQLite isolation、U01 ART 场景存在；可复用程度仍需 Phase B 审计。
- **ART：** U01 Run `#52090413360` 历史失败，保持 OPEN；不能登记为 API 30/API 35 通过。
- **完整 LAN-P2P：** Peer discovery/authentication/Peer×Path route binding 仍需补齐 AVD 端到端证据；Path A→B/Lease/ACK race 的双 AVD 场景尚未全部建立。
- **OEM/现场：** STA+AP、VPN、多接口、漫游、OEM电源策略、真实无线和三设备互通必须另做真机验收。
- **能耗：** idle CPU/wakeup/battery/active-burst 测量尚未建立；AVD 不能替代功耗仪器或真机测量。
- **授权：** 本文是设计和资产治理记录，不授权 runtime/test/workflow/build/schema 变更，不授权 PR merge、部署、APK安装、服务重启、Armbian或物理设备操作。

## 11. 复核触发条件

出现以下情况时更新本专题主记录：E4 workflow 拆分或触发策略变化；Scenario ID/参数契约变化；AVD image/API/emulator 升级；新增或废弃场景；U01 ART 状态变化；测试夹具进入/退出 Debug source set；cleanup/ADB 超时策略变化；真机发现新的测试逃逸；平台开始采集性能/功耗代理指标。

