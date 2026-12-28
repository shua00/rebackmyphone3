# Device Finder AVD 验收平台：既有资产盘点、架构原则与演进计划

- **记录日期：** 2026-12-27
- **资产 ID：** `AVD-PLATFORM-001`
- **状态：** `DESIGN_BASELINED / PHASE_C_CI_VERIFIED / PHASE_E_E1_COMPLETE / E2_TAP_HOST_INFRA_VERIFIED / E2_API30_SYSTEM_INJECTION_STOPPED / AAOS_PREBUILT_ETHERNET_NOT_PROVEN`
- **权威实现分支：** `integration/device-finder-mainline`
- **治理映射：** Production `feature/lan-p2p-v2-only` 仅记录 Integration 资产与状态，不表示 Production 已同步。
- **范围：** Android Virtual Device (AVD) 自动化验收平台、场景模块、执行选择、诊断和证据管理。
- **授权边界（2026-12-27）：** 已获准仅在 Integration 上执行 Phase E 的验收测试、AVD workflow 与治理文档工作；不包含 Production runtime、生产分支写入、PR merge、APK 安装、部署、服务重启或真机/Armbian操作。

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

**状态：** `SOURCE_AUDIT_COMPLETE / IMPLEMENTATION_NOT_STARTED`（2026-12-27）。

已完成对 E4/U01 两个 workflow、五个主要 Instrumentation 场景、E4 Debug process harness、Debug process services 和 Gradle source-set 配置的静态审计。详细矩阵见 §12。

审计结论：
- 场景层已经有可独立调用的 G0、G1、N1、N2、U01 和 process-isolation 测试入口；主要缺口是 Host workflow 的选择/编排能力，而不是测试场景完全耦合。
- E4 workflow 约 814 行，将双 AVD 生命周期、网络隔离、G0/G1/N1/N2 顺序执行、ADB、诊断、超时、清理和 artifact 汇总集中在单个 job/shell 中；`workflow_dispatch` 没有场景输入。
- E4 Push path filter 覆盖大部分 `app/**`（排除 `app/src/test/**`），而 U01 也监听整个 `app/src/androidTest/**`；Android instrumentation 改动可能同时启动双 AVD Gate 和 API30/API35 ART 矩阵。
- U01 的单 AVD/API matrix 与 E4 双 AVD 拓扑目的不同，应保留独立 workflow，通过统一场景目录/证据格式关联，不强行合并执行器。
- `E4CrossProcessSessionHarness` 是约 1,075 行、强依赖 TrackingService 私有状态/反射和 E4 Debug Service 生命周期的领域测试夹具，不是通用插件框架；不整体抽象或复制。
- E4 ProductionDelivery、NetworkSwitch、IndependentProcessIsolation 三个测试类存在相似 Messenger request/bind 样板，但 IndependentProcessIsolation 有 process death/reconnect 语义，不能无差别统一 ServiceConnection 生命周期。仅把无状态 request 传输辅助列为低风险候选；暂不抽取。
- E4 workflow 的 ADB bounded calls、network snapshots、phase timing、process cleanup 和 artifacts 具有平台价值，但当前只有一个双 AVD Host workflow 消费者；在出现第二个真实消费者前，不建设泛化的 composite action / shell framework。先在 Phase C 以受控 profile 组织现有步骤。
- E4 当前 workflow 实际按序执行 G0、G1、N1、N2；`E4IndependentProcessIsolationTest` 是独立测试，不属于该双 AVD Gate 当前执行序列。
- G1 当前显式设置 `skipRouteBinding=true`，所以只能证明当前受控生产投递/分片/ACK相关行为，不能声称完整 Peer×Path 授权链已被双 AVD 端到端验证。

**退出：** 已明确每类资产的复用状态、调用者、不可抽象边界、触发策略风险和下一阶段实现顺序。无需为了完成审计而先改代码。

### Phase C — Selectable Scenario Execution

**状态：** IMPLEMENTED / CI_PENDING（2026-12-27；workflow 实施已提交，Actions 尚待终态验收）。

- E4 双 AVD workflow_dispatch.profile 提供 smoke、delivery、network、full 四个固定 allowlist 选项；Push/PR 不读取手动输入，始终解析为 full。
- E4 依赖展开固定为：smoke = G0；delivery = G0 + G1；network = G0 + N1 + N2；full = G0 + G1 + N1 + N2。G0 是全部双 AVD profile 的强制拓扑前置；N1/N2 不强制依赖 G1。
- U01 保持独立单 AVD workflow；workflow_dispatch.api_target 提供 api30、api35、both，Push/PR 始终运行 API 30 + 35。
- E4 与 U01 分别输出场景/profile 或 API matrix 元数据；E4 记录每个场景的 passed/skipped 状态及原因，Step Summary 显示依赖和结果。
- E4 Push/PR path filter 从宽泛 app/** 收窄为 LAN/TrackingService/Path/Listener/协议实现、E4 场景/Debug harness、构建配置文件；U01 从整个 app/src/androidTest/** 收窄为协议实现、共享 vectors、U01 测试入口和构建配置。协议实现变化仍触发相关验证；仅 golden-vector fixture/U01 测试变更不再无条件启动双 AVD。
- process-isolation 保持独立单 Guest 测试资产，本阶段不伪装成双 AVD profile；待有明确 Host workflow 消费者时再单独接入。
- 未抽取 composite action、shell framework 或通用插件加载器；继续复用现有 AVD 生命周期、bounded ADB、诊断、超时和清理。

**退出：** smoke/protocol/delivery/network 均有受控选择入口；依赖自动展开；Push/PR 默认完整 gate；无任意 shell/class 输入；CI 完成后再将状态更新为 PHASE_C_COMPLETE.
### Phase D — Shared Harness Extraction
- 只抽取经 Phase B 证明重复的 ADB bounded execution、Guest snapshot、diagnostic collection、phase timing、cleanup；
- 保持 helper 可直接运行、可单测、超时明确；
- 任何抽取都要做旧/新 workflow 结果等价对照。

**退出：** 至少两个不同场景复用同一支撑实现；known-bad 与正常场景均能验证；cleanup失败可检测。

### Phase E — G1/G2 Coverage Expansion
- 先审计现有 E4：G1 已从空 Peer/Route 状态经真实广播发现、challenge `peer.ack` 身份/端点/Listener Lease 校验、Path Gate 下的 Peer×Path RouteBinding 提交，再完成消息/分片 ACK 与 Inbox 持久化；`skipRouteBinding=true` 仅阻止 Harness 在角色配置阶段预置路由，不代表自然发现后绕过生产 RouteBinding。
- 保留已有 N4 ACK ingress 捕获后 Lease 撤销竞态、N5 空状态自然发现/收件人授权门禁、N6 分片/进程恢复场景，以及 Robolectric 真实 Service send-entry Path A→B 测试；不得重复实现或以直接调用 fallback helper 替代生产入口。
- 先完成 E1 AVD 双 Network 可行性判定：必须证明两个不同 Android `Network` 对象、独立接口地址/路由和各自绑定 Socket 的有效性；重复 IP、同一 Network 的多个 Socket、逻辑 Path 标签均不算多路径。
- 只有 E1 通过，才建立 E2 双 AVD 真实 Path A→B / 跨路径 ACK 验收；若当前 Emulator 无法提供独立路径，保留现有单路径 AVD + Path A→B Robolectric 证据，并把真实多路径留给专门网络仿真或 OEM 真机验收。
- 对每项明确 AVD 可模拟的事实、生产 Listener owner 边界、资源清理和真机残余风险。

**退出：** 生产调用链、失败路径、持久化结果和资源生命周期均有可追溯测试证据；多路径结论必须由真实独立 Android Network 证据支持，不以 helper 直接调用或重复接口冒充真实路径。

### Phase F — G3 Matrix & Regression Policy
- 修复并通过 U01 ART API30/API35；
- 根据风险和耗时建立 API matrix 与 nightly/release-candidate profile；
- 统计 flaky、运行时长、失败类型和诊断完整度。

**退出：** API矩阵有明确覆盖理由；CI required job 和人工专项验收边界清晰；不把每次提交都变成全矩阵。

## 10. 当前状态、未完成项与授权边界

- **设计：** 已建立本平台资产盘点、架构边界和 Phase A–F 计划；Phase A、Phase B 静态审计完成。
- **现有工具：** Phase A/B 静态审计、Phase C profile/触发映射与 CI 验证均完成；E4 G0/G1/N1/N2、U01 ART API30/API35、720 Android unit tests 的最终证据见 §14.5。
- **G1 证据：** 自然发现、认证 `peer.ack`、Peer×Path RouteBinding 提交及 ACK/Inbox 持久化已经纳入 G1 真实双 AVD 流程；仍受单 Wi-Fi Network、Sender 测试自有 ACK ingress Socket 等 Harness 边界约束，不等于双 Network 或双端完整生产启动拓扑。
- **G2 证据：** N4/N5/N6 已包含在 G1 场景内部；真实 Service send-entry Path A→B 与 ACK/Lease 负向边界已有 Robolectric/单元级覆盖，但尚无真实双 Network AVD Path A→B。
- **ART：** U01 Run `#52106613462` API30/API35 均通过，每个 API 3/3 测试；AGP UTP compatibility flag 将在 AGP 9 升级前重新评估。
- **OEM/现场：** STA+AP、VPN、多接口、漫游、OEM电源策略、真实无线和三设备互通仍需专门真机验收。
- **能耗：** idle CPU/wakeup/battery/active-burst 测量尚未建立；AVD 不能替代功耗仪器或真机测量。
- **授权：** Phase E 当前仅授权 Integration 上 AVD workflow 诊断/验收测试和相关治理文档；本批不修改 Production runtime/生产分支，不执行 PR merge、部署、APK安装、服务重启、Armbian或物理设备操作。

## 11. 复核触发条件

出现以下情况时更新本专题主记录：E4 workflow 拆分或触发策略变化；Scenario ID/参数契约变化；AVD image/API/emulator 升级；新增或废弃场景；U01 ART 状态变化；测试夹具进入/退出 Debug source set；cleanup/ADB 超时策略变化；真机发现新的测试逃逸；平台开始采集性能/功耗代理指标。



## 12. Phase B：现有资产复用边界审计（2026-12-27）

### 12.1 审计基线

- Integration HEAD：`ab695ced00c733f77111f28a60ef95b3564bc402`。
- E4 workflow：`.github/workflows/e4-gate1-dual-avd.yml`（814 lines；blob `adf056f0eadceed00a997bbfcd03ee332a853b15`）。
- U01 workflow：`.github/workflows/u01-art-protocol-vectors.yml`（102 lines；blob `ac462deef2b2a8ee34406bc2b0fe02f8a79ad949`）。
- Android source-set：`app/build.gradle`（blob `ec024210c720f7fcf59660dc652bbcac32d8681c`；Debug harness 位于 `src/debug`，向 androidTest 暴露共享 vectors assets）。
- 这是源码结构/调用路径审计，不代表本轮重新运行过任何 CI/AVD 测试。

### 12.2 资产复用矩阵

| 资产 | 当前消费者/入口 | 判定 | 后续处理 |
|---|---|---|---|
| E4 dual-AVD Host orchestration | E4 workflow 一个双 AVD workflow | **单一消费者、强场景绑定** | 保留现有编排；Phase C 增加受控 profile/场景选择。第二个真实双 AVD 消费者出现前不做通用 action/framework |
| AVD boot、serial、ADB timeout、process-group cleanup | E4 workflow shell | **可复用平台能力，但尚无跨 workflow 复用证据** | Phase C 先明确调用契约；Phase D 仅在第二消费者或多 profile 真实共享后抽取 |
| Guest network snapshot / route / socket / connectivity diagnostics | E4 workflow 的 `capture_network_state` 等函数 | **候选共享诊断能力** | 保留 bounded timeout 和诊断不完整标记；将诊断采集与断言分开，避免把诊断失败误作产品失败 |
| phase timing / artifact summary | E4 workflow | **低耦合平台能力** | 可形成统一结果字段；不先建独立报告服务 |
| G0 UDP topology smoke | E4 workflow 单独调用 `E4DualAvdUdpTopologySmokeTest#directGuestToGuestUdpEcho` | **场景模块已存在** | 保留 Guest sender/receiver role 和 nonce 参数；由 profile 选择调用 |
| G1 production delivery | E4 workflow 调用 `E4DualAvdProductionDeliveryTest#productionLongMessageDeliveryAcrossIndependentAvds` | **自然发现与单路径 Peer×Path 授权已在场景内验证** | `skipRouteBinding=true` 只清空既有发现状态并跳过 Harness 预置；后续 N5 通过真实广播 `peer.ack` 校验和 Path Gate 提交 RouteBinding。仍不证明双 Network 或双端完整生产 Listener 启动拓扑 |
| N1 Wi-Fi loss/recovery | E4 workflow 调用 `E4NetworkSwitchIntegrationTest#wifiLossAndRecoveryAdvanceProductionNetworkAndPathLifecycle` | **场景模块已存在** | 作为 network/recovery profile 插件入口 |
| N2 callback burst | E4 workflow 调用 `E4NetworkSwitchIntegrationTest#wifiCallbackBurstsKeepListenerStateBounded` | **场景模块已存在** | 与 N1 可单独选择，也可由 network/full profile 组合 |
| Process/SQLite isolation | `E4IndependentProcessIsolationTest` | **独立场景，不属于当前 E4 dual-AVD workflow 顺序** | 保留单 AVD、多 Linux process 的证据定位；不能标记为双 Guest 网络验收 |
| E4 Debug process services | `E4LocalProcessService`、`E4RemoteProcessService`、`E4ProcessProbeService` | **专用 Debug fixture** | 继续保持 `src/debug` 隔离；不进入 Production APK，不改成通用 Service 框架 |
| E4 cross-process session harness | `E4CrossProcessSessionHarness` | **领域专用、反射耦合强** | 保留其真实 TrackingService 控制/状态探测能力；不整体拆分、不复制为第二套框架 |
| U01 ART protocol vectors | 独立 U01 workflow，API 30/35 单 AVD matrix | **独立场景模块与独立执行拓扑** | 保留单独 workflow；统一 Scenario ID、结果元数据和证据格式，不并入双 AVD 生命周期 |
| Shared Python/Android golden vectors | `app/src/test/resources/lan_p2p_chat_vectors.json` 通过 Gradle androidTest assets 提供 | **已复用的稳定 fixture** | 继续作为跨语言唯一向量源，不复制成 API 专属文件 |

### 12.3 真实重复点与不应合并的边界

**低风险重复：**
- `E4DualAvdProductionDeliveryTest`、`E4NetworkSwitchIntegrationTest`、`E4IndependentProcessIsolationTest` 都实现 Messenger request/reply 样板。
- 前两者的 Service bind 和 request/reply 结构高度相似；第三者增加断线、进程死亡和 reconnect 状态。
- 后续可评估只抽取无状态 request/reply helper；bind/connection lifecycle 保持场景所有权，不能用一个简化 Bound 类型抹掉 reconnect 语义。
- `executeShellCommand` 在 E4 ProductionDelivery 与 NetworkSwitch 中重复，但它是小型 test utility；仅在确有调用者和统一超时/输出上限契约时与 request helper 同批处理，不单独制造提交。

**明确不合并：**
- E4 双 AVD 自定义 Host orchestration 与 U01 的 `android-emulator-runner`：拓扑和生命周期不同。
- G0 UDP echo 与 G1 生产 TrackingService delivery：前者验证 Guest 网络底座，后者验证应用数据路径，不能合并成一个模糊断言。
- N1/N2 与 G1：网络故障/回调风暴有独立前置条件和退出判据，应可单独运行。
- Process isolation 与双 AVD：一个验证同 Guest 多进程/数据库隔离，一个验证不同 Guest 网络，证据不可互换。
- E4 Debug harness 与生产运行时：Harness 是 Debug 测试夹具，不是新的 runtime ownership layer。

### 12.4 触发策略与选择性执行缺口

当前 E4 workflow：
- Push path filter 覆盖 `app/**`，排除 `app/src/test/**`，并监听自身 workflow；因此许多与双 AVD 无关的 app/androidTest 改动也可能触发完整双 AVD 流程。
- `workflow_dispatch` 无 inputs，G0/G1/N1/N2 固定按序执行，没有 profile 选择。
- 单 job 包含双 AVD cold boot、网络准备、Guest isolation、G0 preflight、G1 delivery、N1/N2、诊断和 cleanup。

当前 U01 workflow：
- 使用 API 30/35 matrix 和单 AVD emulator runner。
- Push path 包含整个 `app/src/androidTest/**`，因此部分 androidTest-only 改动会与 E4 双 AVD workflow 重叠触发。
- 其 API matrix 价值独立，不应为统一平台而退化为单 API 或与 E4 强行共享 Guest topology。

### 12.5 Phase C 实施设计

1. 建立受控 Scenario ID allowlist：`g0-topology`、`g1-production-delivery`、`n1-wifi-recovery`、`n2-callback-burst`、`process-isolation`、`u01-art-vectors`。ID 映射到固定测试入口，不允许自由输入 shell 命令或类名。
2. 建立 Profile：`smoke`、`delivery`、`network`、`process`、`protocol`、`full`。Profile 展开为固定场景列表并检查依赖。
3. 双 AVD workflow 的 Push/PR required 默认行为保持现有完整 E4 gate，不允许通过选择参数绕过 required checks；手动 dispatch 才允许选择 profile，默认 `full`。
4. U01 保持独立 API 30/35 workflow；process isolation 保持独立单 Guest process profile。统一的是 Scenario ID、run metadata、结果分类和 artifact 命名，不强制统一执行器。
5. 精细化 Push path filters：协议向量变更不应无条件启动双 AVD；E4场景代码/双 AVD编排变更应触发 E4；生产网络/TrackingService 关键源文件仍触发适当的 required gate。先绘制路径→场景映射，再改 workflow。
6. 每个 profile 的依赖展开结果必须出现在 Step Summary；被选择跳过的场景要明确列出原因，不能静默跳过。
7. 先在现有 E4 workflow 中实现选择/编排，不同时抽取通用 composite action。若后续第二个双 AVD workflow 真正复用 ADB/diagnostic/cleanup，再按 Phase D 抽取共享 Host helper。

### 12.6 Phase B 代码成本判断

- **本批代码改动：** 0 行；本轮仅做静态审计和文档更新。
- **当前最值得复用的资产：** 既有独立场景入口、E4 Debug role harness、跨语言 golden vectors、bounded diagnostics/cleanup 经验。
- **最高收益下一步：** 受控 profile/Scenario ID 和 path-trigger 映射，解决“不能选、重复触发、平台编排与场景耦合”。
- **暂缓：** 动态插件加载器、通用双 AVD action、全面拆分 1,075 行 E4 harness、统一所有 ServiceConnection lifecycle。
- **能耗/资源原则：** AVD Host orchestration 不改变手机运行时能耗；场景执行本身是 CI active workload。生产代码的近零能耗仍需另做事件驱动/资源生命周期审计及真机测量，不能由 AVD 通过替代。


## 13. Phase C：受控场景选择与触发映射实施（2026-12-27）

### 13.1 场景与依赖 allowlist

| Entry point | Selection | Expanded scenarios / API | Dependency rule |
|---|---|---|---|
| E4 workflow_dispatch | smoke | g0-topology | 双 Guest 网络拓扑与 UDP Echo |
| E4 workflow_dispatch | delivery | g0-topology → g1-production-delivery | G1 必须先通过 G0 |
| E4 workflow_dispatch | network | g0-topology → n1-wifi-recovery → n2-callback-burst | N1/N2 各自建立生产 Service/Listener；不要求 G1 长消息投递 |
| E4 workflow_dispatch | full（默认） | G0 → G1 → N1 → N2 | 原有完整 E4 顺序 |
| U01 workflow_dispatch | api30 / api35 / both（默认） | U01 ART vectors on selected API(s) | 独立单 AVD matrix；Push/PR 固定 both |

- 所有 E4 场景入口仍使用固定 Instrumentation class/method 和固定 Host 命令；用户只能选择枚举值，不能输入类名、shell 或任意参数。
- Push/PR 不接受 profile/API 缩减：E4 始终 full，U01 始终 API 30 + 35。
- process-isolation 仍是单 Guest、多进程/SQLite 证据，不纳入双 AVD E4 profile，也不由此宣称完成可选执行入口。

### 13.2 Path → Scenario 映射

| Changed paths | Workflow | Rationale |
|---|---|---|
| TrackingService.java、LanChat*.java、LanPath*.java、LanPeer*.java、LanNetwork*.java、LanDispatchGate.java、NetworkSnapshotProvider.java、LanP2pProtocol.java | E4 full + U01 both（协议实现） | 生产网络/路径/投递/协议行为改变 |
| E4 G0/G1/N1/N2 Instrumentation 测试、E4 Debug session harness/services | E4 full | 场景契约或测试基础设施改变 |
| LanP2pProtocol.java、U01ArtProtocolVectorTest.java、lan_p2p_chat_vectors.json | U01 both | ART 编码/解码/共享 golden-vector 契约 |
| 仅 U01ArtProtocolVectorTest.java 或 vectors fixture | 不触发 E4 | 避免测试向量/ART-only 修改无条件启动双 AVD |
| Gradle/Android manifest/Emulator workflow 编排配置 | 对应 E4/U01 workflow | 构建或验收执行环境改变 |

当前过滤器不把普通文档、与 LAN/TrackingService 无关的 Android UI 资源或其他 androidTest 类作为 E4/U01 的默认触发条件。若未来新增场景依赖，必须先把其源文件路径加入映射并同步本节。

### 13.3 状态与证据边界

- 当前实现状态：IMPLEMENTED / CI_VERIFIED（Integration SHA `48de1240eec81edbe5c52e71f1bc73d5b7d696ca`；最终验证见 §14.5）。
- E4 的 G1 `skipRouteBinding=true` 是 Harness 角色配置阶段“不预置 RouteBinding”的开关；G1 内部 N5 从空状态执行自然发现，真实校验 `peer.ack` 并通过 Path Gate 提交 Peer×Path RouteBinding。因此 G1 已证明单 Wi-Fi 路径上的发现/认证/授权链，而不是完整双 Network 路径。
- G1 Receiver 使用真实生产 Listener；Sender ACK ingress 仍由 Debug Harness 自有 Socket 承担。此拓扑边界不应被描述为双端均由完整生产启动流程建立 Listener。
- network profile 仍只验证 AVD 可模拟的 Wi-Fi Network/Listener 生命周期；不证明 OEM STA+AP、VPN、多接口、漫游或真实射频行为。
- AVD profile 是 CI active workload，不改变生产 Android idle 能耗；近零能耗仍须通过生产源码资源生命周期审计与真机 idle/active 测量验证。
- Phase C 未抽取共享 harness，未改生产 runtime、协议源码、Instrumentation test source 或数据库 schema。为 U01 codec-only ART 测试增加了 test-build-only BootReceiver manifest placeholder（默认仍 enabled，仅 U01 显式关闭），并在 U01 命令中关闭 AGP Unified Test Platform；普通 debug/release/E4 构建默认 BootReceiver 仍启用。

## 14. Phase C CI failure analysis and bounded AVD diagnostics (2026-12-27)

### 14.1 Observed runs

- E4 final workflow revision run `52099331298` (commit `3a0bc741392f864775c5d4be4df79a82e7785275`) failed before G0/G1 scenario execution. The dual-AVD boot phase completed in 40.451 s; `guest_network_and_route_ready` ended as interrupted after 120.602 s. The diagnostics artifact `17971857724` contains both emulator logs and phase timings.
- Both E4 emulator logs report Android boot completion (sender 37.398 s, receiver 41.487 s) and successful Netsim Wi-Fi initialization. The workflow then failed to obtain wlan0 IPv4 within its 120 s readiness window. The logs alone do not establish whether Wi-Fi association, guest interface configuration, or Netsim lifecycle caused the missing address.
- U01 run `52099057719` had API 30 and API 35 jobs on separate hosted runners. Both logs repeatedly queried `emulator-5554` and received `device not found` from the first boot polling attempts. The user manually cancelled the jobs; therefore the subsequent missing-XML checks are cancellation fallout, not evidence of ART test failures.
- Earlier E4 run `52099307700` completed successfully on the preceding workflow revision. This demonstrates run-to-run variability and does not validate the later revision's readiness diagnostics.

### 14.2 Corrective workflow hardening

- E4 wlan0 readiness now checks that the expected ADB serial remains present and, on timeout/disappearance, captures bounded diagnostics: `adb devices`, device state, IPv4 addresses, link state, Wi-Fi status, `dumpsys wifi`, and `dumpsys connectivity`. The diagnostics are written to the existing E4 artifact path.
- U01 emulator boot timeout is reduced from 900 s to 360 s so a missing ADB serial cannot occupy most of a job indefinitely.
- U01 XML assertions now run only after the emulator/instrumentation action succeeds. A boot failure remains a failed test job, but no longer creates a second misleading “no XML reports” failure; successful instrumentation still requires all three expected ART test cases.
- These changes improve failure localization and bound waiting. They do not claim to repair a hosted-runner/Netsim root cause; a clean rerun is required to determine whether the infrastructure failure recurs.

### 14.3 Evidence boundary and status

- No Android runtime, instrumentation test source, Gradle build, APK, or Production branch runtime file is changed by this hardening.
- E4 G0/G1/N1/N2 have not been validated by run `52099331298`; it stopped before scenario execution. U01 ART vectors remain unverified because both jobs were cancelled before instrumentation.
- Phase C remains CI-pending until the hardened E4 full run and U01 API 30/35 required coverage reach successful terminal states.
- Energy impact: no phone runtime behavior changes. A bounded AVD boot timeout limits CI runner occupancy; it is not evidence of handset energy improvement.


### 14.4 API 35 instrumentation result handoff: isolate UTP from app boot startup

- Run 52102929112 (Integration commit 519a8ebcfd7efd86c244fd0741d1ee6770e4dfe3): API 30 completed all three U01 tests and passed XML validation; API 35 reported INSTRUMENTATION_FAILED / Test run failed to complete. No test results.
- API 35 artifact 17974371461 (Run 52104043888, U01-only BootReceiver suppression, Runner 1.5.2): Guest logcat records all three named test methods started and finished, then run finished: 3 tests, 0 failed, 0 ignored. No Device Finder BootReceiver/TrackingService startup, FATAL EXCEPTION or am_crash. Nevertheless XML says tests=0 and test-result.textproto says ABORTED / INSTRUMENTATION_FAILED. This proves that suppressing app startup alone does not fix the UTP result handoff.
- Run 52105533311 (Integration commit a5ff0bcf355399f96a8b7ac0944de1fb530222fc) upgraded only androidx.test:runner 1.5.2 to 1.6.2 and reverted BootReceiver suppression. API 35 again produced tests=0 / ABORTED. Its logcat additionally shows BOOT_COMPLETED -> BootReceiver -> TrackingService during AndroidJUnitRunner.onStart, followed immediately by ActivityManager force-stop/deletePackageX and 'Crash of app ... running instrumentation'. Therefore boot-service startup can collide with the instrumentation lifecycle when enabled, but it is not the only failure: the earlier suppressed run still failed at UTP handoff. Runner 1.6.2 did not resolve the failure and is reverted to 1.5.2 to avoid an unproven dependency change.
- API 30 in Run 52105533311 passed; E4 dual-AVD delivery and all non-build regression jobs passed. The generic Build job failed one Robolectric test out of 720: TrackingServiceAuthenticatedAckUdpIntegrationTest.longFragmentMessageArrivesThroughRealUdpIngressAndCommitsInboxBeforeFinalAck expected chat.fragment.ack but received chat.ack at line 195. This is outside the U01 dependency path; it is being rerun without source changes to determine whether it is a timing/flaky test or a real ACK ordering defect. Do not weaken its assertion.
- Executed experiment: Integration commit `48de1240eec81edbe5c52e71f1bc73d5b7d696ca`, U01 Run `52106613462`. The U01 command passes `-Pu01DisableBootReceiver=true` and `-Pandroid.experimental.androidTest.useUnifiedTestPlatform=false`, while retaining AndroidX Test Runner 1.5.2. Both API30 and API35 complete successfully. Their XML reports each contain exactly 3 named U01 test cases with failures=0, errors=0, skipped=0; API35 artifact `17975610506`, API30 artifact `17975440644`. API35 Guest logcat has no `DF_BOOT` or `TrackingService` startup and includes a normal Runner run-finished event. This confirms the legacy AGP test execution path restores the result handoff; do not attribute the fix to the ineffective Runner 1.6.2 upgrade.
- AGP emits a deprecation warning for `android.experimental.androidTest.useUnifiedTestPlatform=false`: current default is true and the option will be removed in AGP 9.0. The current project uses AGP 8.1.4. Reassess this test-runner selection before an AGP 9 upgrade; do not remove the compatibility switch until API30/API35 XML and instrumentation results are independently verified on the replacement path.
- The three-test XML assertion remains mandatory; logcat completion alone is never accepted as CI success.
- Energy/runtime assessment: all changes are test-build-only. The app's default BootReceiver remains enabled; only the codec-only U01 build disables it to prevent boot-time TrackingService from competing with instrumentation. No production runtime, idle sensing, listener/socket, wakeup or normal APK behavior changes. No handset energy claim is made.


## 14.5 Phase C final CI verification (2026-12-27)

- **Integration tested SHA:** `48de1240eec81edbe5c52e71f1bc73d5b7d696ca`; Phase C implementation and CI verification are complete on Integration only.
- **U01 ART:** Run `52106613462` SUCCESS. API30 XML artifact `17975440644` and API35 XML artifact `17975610506` each report exactly 3 tests, 0 failures, 0 errors, 0 skipped. The U01 gate retains its full three-case assertion on both APIs.
- **E4 full profile:** Run `52106613365` SUCCESS. G0 direct Guest-to-Guest UDP topology, G1 production TrackingService long-message delivery/durable ACK, N1 Wi-Fi loss/recovery, and N2 NetworkCallback burst all report `passed`. Diagnostic/timing artifact `17975810265`; measured phases include AVD boot/guest ready 49.180 s, guest network/route ready 18.043 s, G0 4.195 s, G1 production sender delivery/durable ACK 22.278 s, N1 6.976 s, N2 30.371 s. These are CI wall-clock timings, not phone energy measurements.
- **Build/regression:** Run `52106613405` SUCCESS. The final unit-test artifact `17975251222` contains 105 XML files totaling 720 tests, failures=0, errors=0, skipped=0. E4 dual-AVD direct UDP topology smoke, Debug process/SQLite isolation, Python, Windows socket binding, RS/CH packages, BC-06D concurrency, Rescue2 reference model, and three-node simulator jobs all pass.
- **Transient unit-test failure follow-up:** the prior Run `52105533333` initially had one Robolectric failure in `TrackingServiceAuthenticatedAckUdpIntegrationTest.longFragmentMessageArrivesThroughRealUdpIngressAndCommitsInboxBeforeFinalAck` (expected `chat.fragment.ack`, observed `chat.ack`). Re-running only the failed Build job without source changes passed; artifact `17975560150` also contains 720 tests, 0 failures/errors/skips. Do not weaken the assertion; retain it as a flake/watch item and investigate if it recurs.
- **Scope and evidence boundary:** no Production branch code or governance files were changed, no runtime/protocol/test-source/schema changes were made in Phase C, and no PR merge/deployment/APK installation/real-device operation occurred. G1's `skipRouteBinding` clears pre-seeded discovery state and suppresses Harness-side route prepopulation; the same G1 scenario then performs natural broadcast discovery, authenticates `peer.ack`, commits the exact Peer×Path RouteBinding and validates ACK/Inbox persistence. It proves that chain on one Wi-Fi path, not simultaneous multi-Network operation or complete production Listener startup on both endpoints. OEM STA+AP/VPN/multi-network/roaming, real-radio behavior, and handset idle/power measurements remain outside AVD evidence.
- **Near-zero-energy assessment:** no production runtime behavior or idle resource lifetime changed. U01's BootReceiver suppression is confined to the codec-only test build; default app builds keep the receiver enabled. CI emulator work is host-side active workload and is not evidence of handset near-zero energy.


## 15. Phase E：G1/G2 证据边界校准与 E1 双 Network 可行性诊断（2026-12-27）

### 15.1 G1 现有证据复核

- Integration E4 workflow 只执行 `E4DualAvdProductionDeliveryTest#productionLongMessageDeliveryAcrossIndependentAvds` 一个 Instrumentation 方法；该方法内部按真实 Sender/Receiver 角色执行自然发现、消息投递、ACK/持久化和进程/Lease场景。
- Harness 的 `skipRouteBinding=true` 在 `configureSender()` / `configureReceiver()` 中先调用 `clearPeerDiscoveryState()`，并跳过 Harness 为角色配置预置 Peer RouteBinding；它不关闭 TrackingService 的自然发现/认证逻辑。
- G1 内部 N5 从空 `lan_peers` / RouteBinding 状态开始，发送真实广播 `peer.hello`，接收端经 challenge `peer.ack` 入口完成身份、nonce、端点、Listener Lease/Generation 校验；生产 `TrackingService` 随后在 Path Write Gate 下提交 Peer×Path Registry 路由，再允许精确 `chat.ack` 增加收件人。
- N4 在真实 ACK ingress receipt 捕获后撤销网络/Listener Lease，再验证延迟持久化权限；N6 覆盖分片 ACK、Inbox 持久化及 Receiver 进程重启恢复。以上场景属于同一 G1 Instrumentation 方法内部，不是独立 workflow profile。
- G1 的剩余拓扑限制：当前 workflow 为避免模拟蜂窝 `eth0` 与 Wi-Fi `wlan0` 在同一 `10.0.2.0/24` 上形成重叠路由，并避免两个 Guest 的蜂窝 `eth0` 都使用 `10.0.2.15`，而关闭蜂窝接口；Receiver 使用真实生产 UDP Listener，Sender ACK ingress 使用 Harness 自有 Socket。故现有 G1 证明单 Wi-Fi 路径的自然发现与授权链，不证明双 Android Network 上的 Peer×Path 或双端完整生产 Listener 拓扑。

### 15.2 E1 双 Network 诊断的判定标准

- 仅当同一 Guest 同时报告至少两个不同 Android `Network` 对象，且对应不同 TRANSPORT/接口、非重叠可用地址与可区分路由，并能分别绑定 UDP Socket 时，才可判为双 Network 候选。
- 若不同 Android `Network` 的 LinkProperties 仍落在同一 IPv4 子网、路由重叠，或不同 Guest 在同一传输上拿到重复地址，则判定当前 AVD Guest 拓扑不适合真实双路径 E2E；不得以接口数量或 Network handle 数量单独判通过。
- E1 已采集现有 E4 双 AVD 在关闭蜂窝接口之前的只读快照。结果：两个 Guest 都同时报告不同的 `Network` 对象（WIFI 与 CELLULAR，均 CONNECTED/VALIDATED）；Sender `wlan0=10.0.2.16/24`、`eth0=10.0.2.15/24`，Receiver `wlan0=10.0.2.17/24`、`eth0=10.0.2.15/24`。两种 Transport 都使用 `10.0.2.0/24` 和 gateway `10.0.2.2`；两个 Guest 的 CELLULAR `eth0` 地址重复为 `10.0.2.15`，策略路由虽分表但地址空间/下一跳重叠。因此“有两个 Network 对象”成立，但“不具备两条独立、可区分的 LAN Path”也成立。
- `dumpsys connectivity` 明确列出 Wi-Fi 与 Cellular NetworkAgent；`ip addr` / 全路由表证实接口与地址重叠。`svc data state` 不是有效查询语法（只返回 usage），`ip link show` 诊断在该 root shell 下返回 Permission denied；这两项不作为结论依据。`settings global mobile_data=1` 与 Cellular NetworkAgent 足以证明移动数据网络处于启用/连接状态。
- E1 结论：**当前 API30 Google APIs + Emulator 36.5+ 双 AVD 拓扑不适合真实双 Network Path A→B E2E**。保留 E4 既有 Wi-Fi-only 隔离；不得移除 `eth0` 隔离或把两个 Network handle 直接视为可互通的双路径。
- 若 E1 不通过，下一步只评估能提供不同子网/独立路由域的可控网络仿真器或虚拟路由拓扑；在此之前 E2 标记 BLOCKED，不向现有 E4 增加伪多路径场景。

### 15.3 官方 Emulator 能力参考与边界

- Android Emulator 文档列出 Wi-Fi（AndroidWifi，API 25+）、Cellular（API 30+）和 Ethernet（API 15+）能力，但“支持这些传输”本身不证明同一 Guest 可同时得到两条独立、可用的 LAN 路径。
- Emulator Console 的 `network` 命令只管理 Ethernet/Cellular；移动数据可通过 GSM data state 控制。E1 必须以 Guest 运行时 NetworkCapabilities、LinkProperties、接口地址/路由和 Socket 绑定证据为准。
- 参考：[Android Emulator networking](https://developer.android.com/studio/run/emulator-networking)、[Interconnecting Emulator instances](https://developer.android.com/studio/run/emulator-networking-interconnect)、[Send emulator console commands](https://developer.android.com/studio/run/emulator-console)、[Advanced emulator networking](https://developer.android.com/studio/run/emulator-networking-advanced)。
- **实测证据：** E4 Run `#52108676040` 在 Integration SHA `beaf43c7b7db87b05891f254106b78239eb165ea` 完成 SUCCESS；双 AVD 均成功采集 pre-isolation network inventory，artifact `17976680275`。G0/G1/N1/N2 全部 passed。阶段耗时：Guest ready 84.940 s、网络准备 17.114 s、G0 3.368 s、G1 durable delivery/ACK 21.101 s、N1 5.881 s、N2 29.562 s。以上是 CI wall-clock，不是能耗测量。
- **E1 判定：** 同一 Guest 有两个独立 Network handle/Transport，但 Wi-Fi/Cellular 的 IPv4 地址空间和路由域重叠，且 Cellular eth0 地址跨 Guest 重复；当前拓扑不通过独立双 Path 验收标准。E2 当前 AVD 实施阻塞。
- **范围/资源：** 本次只增加 CI Host 侧有界 ADB 快照和治理文档；没有 Android runtime、Instrumentation source、APK、协议、Service、Listener、Socket、WakeLock、MulticastLock 或数据库改动。快照不创建常驻任务、不扫描网络、不改变 Guest 网络状态；无手机能耗结论。
- **当前决策：** 保持 E4 Wi-Fi-only；Phase E 下一项是评估可控虚拟路由/网络仿真拓扑是否能提供不重叠子网和可验证独立路由。只有该拓扑通过 E1 标准后才设计 E2；否则保留现有 AVD 单路径 + Robolectric Path A→B 证据，并把多路径验证留给真机。

### 15.4 可替代拓扑评估（只读设计结论）

- **Emulator 36.5+ Netsim shared Wi-Fi：** 官方互联模型将同一 Host 上的多个 AVD 放到共享虚拟 Wi-Fi 网络，适合当前 G0/G1 Guest-to-Guest LAN；官方高级参数只记录单个 `--wifi <SSID> [PASSWORD]` AP 配置，没有 documented 的“每 Guest 多个独立 Wi-Fi AP / 多个独立 L2 网络”能力。不能据此构造同一 Guest 的两条 Wi-Fi Path。
- **Legacy Emulator networking：** 使用 `-feature -WiFiPacketStream` 可回退到旧模型，但官方说明每个 Emulator 位于各自隔离的虚拟路由器后；Guest-to-Guest 需要 Host 端口重定向。它适合验证经 Host redirection 的控制/代理链，不等同于两个 Guest 之间直接可达的 LAN Path，也不能直接作为 E2 的生产路径证据。
- **Host UDP relay / port redirection：** 可以作为单独的“Network-bound Socket + relay”实验，检查应用是否确实将 Socket 绑定到不同 Android Network，并检查 relay 前后的协议/ACK；但中继改变了数据路径和对端可达性，不能标记为 LAN P2P 的真实 Path A→B 或广播发现验收。
- **Host TAP / Linux network namespaces：** 进一步静态核对发现，当前 Android Emulator QEMU2 源码将 -net-tap 接入默认 mynet NIC；同一 QEMU2 启动路径另行创建 virtio-wifi 设备及独立网络 backend。因此存在“保留现有 Wi-Fi/Netsim、仅将默认 eth0 网络接到 Host TAP”的双 Network 候选，不再视为纯理论方案。GitHub-hosted runner 的 /dev/net/tun、CAP_NET_ADMIN、network namespace 与 TAP owner 权限尚未在本项目实际 Runner 上探测；Guest Transport/NetworkCapabilities 也尚未实测。进入独立 PoC 候选，不能提前认定通过。
- **方案取舍：** 暂不采用 Host relay 冒充 LAN Path，也不修改现有 E4 的 Wi-Fi-only 稳定拓扑。当前最可靠的证据组合是：Robolectric 真实 Service send-entry Path A→B 覆盖调度/Lease/RouteBinding 逻辑；E4 双 AVD 覆盖单 Wi-Fi 自然发现/认证/消息 ACK；真实多网络端到端仍由具备独立 STA/AP/VPN/蜂窝路径的硬件环境验收。

### 15.5 QEMU2 Host TAP + isolated network namespace：静态可行性审计（2026-12-27）

#### 源码与拓扑证据

- 当前 QEMU2 主启动路径 android-qemu2-glue/main.cpp 为默认网络设备创建 mynet backend：若提供 opts->net_tap，backend 使用 tap,id=mynet,...,ifname=<tap>；否则回退 user-mode backend。随后将该 backend 连接到目标架构的默认 virtio-net 设备。
- 同一启动路径在 kFeature_VirtioWifi 启用时，另外创建 virtio-wifi 网络设备和独立 backend；该设备有自己的 Wi-Fi backend 配置分支。结合 E1 已实测的 wlan0 + eth0，可提出一个具体实验：只把默认 NIC 改接 TAP；Guest 侧是否对应 eth0、以及实际 Transport，均由 PoC 运行时确认；保留现有 Wi-Fi/Netsim 路径，以此消除当前 Cellular/默认 NIC 与 Wi-Fi 共用 10.0.2.0/24 的地址/路由重叠。
- Android Emulator QEMU2 参数组装代码会把 opts->net_tap 传入 QEMU2；QEMU2 网络初始化代码明确实现 TAP backend。这里的证据是上游源码静态实现，不等于本项目下载的 Emulator 36.5 二进制已运行验证；PoC 必须先记录精确 Emulator 版本并实测。
- -shared-net-id 不作为当前首选：QEMU2 源码只设置 net.shared_net_ip boot property，实际 inter-emulator NIC/socket 配置仍在 #if 0 的 TODO 块中；经典 QEMU1 分支虽然保留共享 NIC/multicast 实现，但 -engine classic 已被官方标为 deprecated，不应为 API30 E2E 建立在弃用引擎上。
- TAP 运行前提：QEMU TAP 文档要求 Host 存在 /dev/net/tun；非特权 Emulator 进程必须能打开指定 TAP。当前 E4 workflow 使用 runs-on: ubuntu-22.04 标准 GitHub-hosted runner，并已有 sudo 的 KVM/软件包操作；但 workflow 没有检查 /dev/net/tun、CAP_NET_ADMIN、ip netns 或 Emulator 用户对 TAP 的访问权限。GitHub 文档说明标准 hosted job 在独立 VM 上运行，但不能据此推断本仓库当前 Runner 的 TUN/TAP 设备和内核能力必然可用。以上 Host 前提全部标记为待 PoC 探测。
- 官方参考与源码：Android Emulator QEMU2 网络 backend（android-qemu2-glue/main.cpp：opts->net_tap → tap,id=mynet；独立 virtio-wifi backend）；QEMU2 Emulator 参数组装（android/main-qemu-parameters.cpp）；Android Emulator engine 文档（-engine classic 为 deprecated）；QEMU TAP 文档（需要 /dev/net/tun；非特权进程需预配置 TAP 权限/helper）；GitHub-hosted runner 文档（标准 runner 为每个 job 新建 VM）。这些静态来源不替代当前 Runner/Guest 的实测。

#### 候选 PoC 拓扑（尚未执行）

```text
AVD Sender wlan0 (existing Wi-Fi/Netsim)  <------>  AVD Receiver wlan0
AVD Sender default NIC -- tap-sender --+
                                       +-- br-df-e2 -- veth-host <--> veth-router
AVD Receiver default NIC - tap-receiver+                         isolated netns
                                                                  DHCP only
                                                                  192.168.77.0/24
```

- 两个 TAP 设备保留在 Emulator 进程所在 Host namespace，以便 Emulator 通过 -net-tap <tap-name> 打开；通过 Host bridge 接入 veth，再把 veth peer 移入独立 router namespace。DHCP 服务只在该隔离网段提供地址，不配置外网 NAT/默认出口；Wi-Fi/Netsim 保持原样。
- TAP 侧使用与 Wi-Fi/Netsim 不重叠的独立 IPv4 子网。具体网段、DHCP lease、bridge multicast/IGMP snooping 参数在 PoC 时固定并记录，不能在此先假设 Guest 已获得目标地址。
- 若 Host 探测失败（缺少 TUN、权限/Capability 不足、network namespace 不可创建或 TAP 无法被 Emulator 打开），立即停止并保留 E4，不转用 UDP relay 冒充 LAN。
- 该拓扑仍是 CI 虚拟 Ethernet/默认 NIC + Wi-Fi 仿真，不等同于真实蜂窝射频、OEM STA+AP、VPN 或多物理无线电；它只可能为 Android Network 并发、Socket 绑定、独立路由和 LAN 数据面提供更真实的虚拟证据。

#### PoC 分阶段验收门槛

1. **Host preflight（不启动 AVD）：** 记录 runner image/kernel；检查 /dev/net/tun、ip tuntap、ip netns、CAP_NET_ADMIN；创建并删除临时 TAP/netns，验证 Emulator 运行用户能打开 TAP。任何失败均 fail-fast，不进入后续步骤。
2. **单 AVD 双 Network：** 用独立临时 AVD 启动现有 Wi-Fi/Netsim + -net-tap；采集 ip -o -4 addr、ip route show table all、ip rule、dumpsys connectivity、dumpsys wifi。必须看到两个不同 Android Network、不同接口/Transport、非重叠地址与可区分路由；明确记录默认 NIC 实际 Transport，不能把接口名当作 Transport 证据。
3. **双 AVD TAP L2：** 两个 Guest 使用不同 TAP、同一隔离 bridge/DHCP subnet；确认各自唯一地址、ARP/邻居解析、双向 UDP unicast。再单独验证 broadcast/multicast discovery；不以 unicast 成功替代广播证据。
4. **Android Network 绑定：** 在测试代码中枚举 NetworkCapabilities/LinkProperties，并分别用对应 Network.bindSocket() 发包；从 Host pcap 与 Guest 日志核对实际出接口、源/目的 IP、ACK。要求 Wi-Fi 与 TAP 两条路径分别可用，且关闭其中一路后另一路仍可达。
5. **应用层 E2E：** 只有前四步通过，才设计独立 E2 场景/工作流；先覆盖真实 Service send-entry、自然发现/授权、Path A→B、ACK/Inbox 和撤销/恢复。不得修改现有 E4 Wi-Fi-only 基线，除非新场景能证明完全不影响其原有 G0/G1/N1/N2。
6. **清理：** 以 EXIT trap 有界停止 AVD/ADB/DHCP，删除 netns、veth、bridge、TAP；清理失败必须在 artifact 中明确报告，不能静默吞掉。

#### 当前判定、成本与资源边界

- **判定：** E2 从 BLOCKED_CURRENT_AVD 调整为 POC_CANDIDATE_PENDING_RUNNER_AND_GUEST_PROBE。源码路径已找到，Host 权限和 Guest 双 Network 数据面仍未验证；这不是 E2 完成或 CI 通过。
- **实现收益：** 若 PoC 成功，可在现有双 AVD 上增加一个独立、可控子网，同时保留 Wi-Fi/Netsim，覆盖 Android 多 Network、Socket 绑定、路由选择、LAN UDP 与广播。无需引入 Host UDP relay，也不要求先修改生产网络代码。
- **代码/维护成本：** 本轮为源码/工作流静态审计与文档更新，代码成本 0。未来 PoC 会增加 Host 网络编排与清理复杂度；必须单独隔离、可选择启停、失败即清理，只有第二个真实场景消费者出现后再评估抽取共享 helper。
- **近零能耗：** TAP/bridge/netns/DHCP 仅在 CI Host 活跃验收期间创建，不能在 Android Guest/生产 APK 中引入常驻轮询、扫描、Socket 或 Listener；PoC 完全在 CI 侧，不改变手机 idle 行为。无手机能耗实测，不作近零能耗结论。
- **范围：** 仅 Integration 治理文档；没有修改 E4 workflow、AVD 参数、Instrumentation source、Android runtime、APK、协议、数据库或 Production 文件；未启动 PoC、未运行 Actions、未安装 APK、未部署/重启服务、未操作 Armbian 或真机。

### 15.6 QEMU2 双 Guest 第二块 TAP 网卡 PoC 结果与 Android 11 Emulator 服务边界（2026-12-27）

#### 实测结果（Run #52117792364）

- Integration tested SHA：`99b4ab20516577e3bf4e84b7a5f72572b23184bb`；E2 专用 workflow Run #52117792364 FAILED，Job #161155346332；artifact #17979900752。
- Host TAP/namespace、Emulator 37.3.10.0、API30 AVD、Debug/Instrumentation APK build、双 AVD 启动均通过。QEMU 启动命令分别添加第二个 `virtio-net-pci`，并使用唯一 MAC。
- Guest 内核确实创建第二接口：`/sys/class/net/eth1` 指向 `devices/pci0000:00/0000:00:17.0/virtio19/net/eth1`；`/proc/net/dev` 也列出 eth1。但 eth1 收发计数为 0，没有 IPv4 地址；当前 NetworkAgent 仍只有 Wi-Fi `wlan0` 和 Cellular `eth0`。DHCP 服务端日志没有看到来自两台 Guest 的 DHCP Discover/Request/ACK，因此本轮没有进入 Network.bindSocket、UDP unicast 或 broadcast。
- Guest 的 `dumpsys ethernet` 返回 `Can't find service: ethernet`。AOSP Android 11 SystemServer 源码明确在 Emulator 环境跳过 Ethernet Service 启动，注释说明其会干扰 QEMU SLIRP 的 eth0 网络。故当前 API30 Google APIs Emulator 镜像没有 EthernetTracker 系统服务接管新增 eth1；接口名 eth1 符合默认 regex 也不能弥补服务未启动。
- 官方源码证据：AOSP Android 11 SystemServer 对 Emulator 跳过 Ethernet Service；非 Emulator 设备则按 FEATURE_ETHERNET/FEATURE_USB_HOST 等条件启动；EthernetServiceImpl.start() 才创建并启动 EthernetTracker。参考 Android 11 SystemServer 与 platform-tools-30 EthernetServiceImpl。

#### 结论与下一步决策

- **结论：** QEMU2 第二块 virtio-net-pci 已经到达 Guest Kernel；失败边界不在 Host TAP、QEMU PCI 枚举或 DHCP 地址池，而在 Android 11 Emulator 没有启动 Ethernet Service。此前把问题归为“第二块网卡未呈现”不准确，现已更正。
- **停止条件：** 不再对当前 API30 Emulator 反复调整 eth1 MAC、DHCP、接口名或通过 adb shell 手工拉起接口来冒充 Android Ethernet 管理。此类操作无法证明应用 UID 通过系统 Ethernet Network 绑定 Socket。
- **后续候选：** 单独评估具备 FEATURE_ETHERNET 且实际启动 EthernetService 的 API30 Automotive/AOSP 系统镜像，或可复现的自建 AOSP API30 Emulator system image。先做只读镜像/启动服务条件审计；再决定是否值得新建独立单 Guest PoC。不能把 Automotive 镜像默认认定为 Wi-Fi/Netsim 同时可用，必须先验证。
- **备选边界：** 若找不到可维护且不修改系统镜像的 API30 Ethernet Service 环境，则 E2 的 Android Network.bindSocket + 双 AVD LAN E2E 继续标记为当前 Emulator 平台阻塞；保留 E1 + E4 + Robolectric真实 Service dispatch证据组合，等待硬件多网络验收。Host relay、手工地址或 UID/权限放宽不得标记为真实 LAN E2E。

#### 成本、资源与状态

- **实现收益：** 本轮证明第二个 QEMU virtio NIC 可枚举为 Guest eth1，并查明 API30 Emulator 系统服务限制，避免继续浪费在 DHCP/MAC 层的无效试错。
- **代码成本：** 增加独立 PoC 工作流诊断（Guest sysfs/PCI/Connectivity/Ethernet service）；没有 Android 生产代码变化。诊断 workflow 后续运行仍需验证。
- **近零能耗：** 所有 TAP/bridge/netns/DHCP 均为 CI Host 临时资源；不进入 APK，不创建手机常驻任务、timer、polling、scan、Socket 或 Listener。无手机能耗测量，不作近零能耗实测声明。
- **当前状态：** `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_EMULATOR_ETHERNET_SERVICE_ABSENT / NETWORK_BINDING_NOT_TESTED`。PoC失败不是LAN协议失败，也不是Android应用Socket绑定失败。
- **范围：** 仅 Integration PoC workflow/test probe 与文档；没有修改 E4、Production runtime、协议、数据库、TrackingService 或 APK生产配置；无Production同步、PR merge、部署、真机/Armbian操作。


### 15.7 API 30 Automotive / AOSP System Image 可行性审计（2026-12-27）

#### 审计问题与源码事实

- 目标不是仅安装一个带 Ethernet feature 的镜像，而是让 Android framework 启动 Ethernet Service，由 EthernetTracker 管理第二接口并向应用公开独立 ETHERNET Network；之后才能测试应用 UID 的 Network.bindSocket()、双 Guest UDP 与 broadcast。
- AOSP Android 11.0.0_r5 的 SystemServer 在启动早期读取 `ro.kernel.qemu` 形成 `isEmulator`；启动网络服务时，只有 `!isEmulator` 才启动 `ETHERNET_SERVICE_CLASS`。模拟器分支明确记录“Not starting Ethernet service (emulator)”，理由是 Ethernet service 会干扰 QEMU SLIRP 使用的 IPv4/eth0。该判断是 Emulator 环境门控，不是 eth1 命名、DHCP 或 FEATURE_ETHERNET 单独可覆盖的条件。
- Android 11 EthernetService 的启动链为 SystemServer → EthernetService → PHASE_SYSTEM_SERVICES_READY → EthernetServiceImpl.start()；后者才会创建/启动 EthernetTracker。没有 Binder service 时，修改 iface regex、增加 MAC、静态配置 Guest eth1 都不能构成 Android Network 管理证据。
- 官方 Automotive emulator 文档列出 API 30 Intel x86_64 image，但没有说明它修改了 SystemServer 的 emulator guard，也没有证明 EthernetService 可用或 Wi-Fi/Netsim 与第二 Ethernet Network 能并存。因此 Automotive image 的“存在”不能推导出“可用作 E2 环境”。

#### 候选方案评估

1. **原版 API 30 Automotive image：不作为默认下一步。** 它仍通过 Android Emulator/QEMU 启动；若镜像沿用 Android 11 标准 SystemServer guard，仍会跳过 Ethernet Service。公开文档没有给出该镜像的服务启动例外。为它单独下载、启动、排查 Wi-Fi/Netsim 和服务状态，预期收益低；只有镜像已经在 Runner 缓存/本地可用时，才值得做一次极短只读 preflight（读取 `getprop ro.kernel.qemu`、`dumpsys ethernet`、`pm list features`、`dumpsys connectivity`），任一不满足即停止，不进入 TAP/DHCP/双 Guest。
2. **自建、修改过的 API 30 AOSP Emulator system image：技术上可行，但维护成本高。** 理论上可在测试专用 SystemServer 中以显式测试配置允许 EthernetService 启动，并将 `config_ethernet_iface_regex` 限定到第二接口（例如 eth1），避免 EthernetTracker 接管 QEMU SLIRP 的 eth0；之后必须验证服务启动、eth1 LinkProperties/NetworkCapabilities、应用 UID bindSocket、双向 UDP、广播和 Wi-Fi/Netsim 并存。此镜像是修改过的 Android framework 测试平台，不是 stock Android/OEM 行为证据。需要维护 API30 AOSP 源码/构建环境、镜像产物与版本、framework patch、启动配置和回归；不应在当前短生命周期 GitHub-hosted Runner 上临时引入完整 AOSP 构建链，也不应以修改 `ro.kernel.qemu` 或关闭 Emulator 标志的方式绕过 guard，因为这会影响其他系统服务并改变被测平台语义。
3. **实际 API 30 硬件或具备独立 STA/AP/USB-Ethernet 的设备：最可信但不属于当前授权动作。** 需要另行明确授权后才能安排真机测试；本轮不连接、不操作任何设备。

#### 决策与停止条件

- **决策：** 不启动 Automotive image 的专门 CI 下载/双 Guest 试验；不启动 AOSP system image 构建；E2 保持阻塞状态。若未来已有现成 API30 Automotive 镜像可用，只允许先做一次只读服务 preflight，确认 `dumpsys ethernet` 存在、`ro.kernel.qemu`/服务日志与 Network 列表后再评估；没有 Ethernet Binder service 即停止。
- **不接受的替代：** Host UDP relay、手工 IP/路由、手动启动接口、仅内核 eth1 枚举、改名为 eth1、仅有 FEATURE_ETHERNET、绕过应用 UID 网络权限，均不能代替系统 Ethernet Network + Network.bindSocket + 双 Guest LAN E2E。
- **状态保持：** `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_EMULATOR_ETHERNET_SERVICE_ABSENT / NETWORK_BINDING_NOT_TESTED`。E2 不是 LAN 协议失败，也不是应用 Socket 绑定失败；这两项尚未被触达。

#### 收益、成本、能耗与范围

- **收益：** 明确区分了“API30 Automotive 镜像可下载”与“Android Ethernet Service 实际启动”；避免将 Automotive 名称当作平台能力证据，并避免无收益的重复 MAC/DHCP 调参。
- **成本：** 本轮只读源码/官方文档审计，代码成本 0；未启动新 AVD、未下载镜像、未构建 AOSP。自建镜像的持续构建、patch 维护和平台偏差成本明显高于当前 E2 证据收益，暂不立项。
- **近零能耗：** 本轮没有 Guest/手机运行，不引入 APK timer、polling、scan、socket、listener 或常驻服务；没有设备能耗测量，不作近零能耗实测声明。
- **CI 状态：** 诊断增强提交 `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94` 仍未取得可核验的 Actions run；本轮没有将其描述为通过，也没有触发新 CI。
- **范围：** 只读审计与本记录；未修改 workflow、Instrumentation、Android runtime、APK、协议、数据库或 Production；无 PR merge、Production 同步、部署、APK 安装、服务重启、Armbian 或真机操作。

#### 外部依据

- AOSP Android 11.0.0_r5 SystemServer： https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-11.0.0_r5/services/java/com/android/server/SystemServer.java
- Android 11 EthernetService： https://android.googlesource.com/platform/frameworks/opt/net/ethernet/+/refs/tags/platform-tools-30.0.0/java/com/android/server/ethernet/EthernetService.java
- Android Automotive emulator image availability (API 30 x86_64)： https://developer.android.com/training/cars/testing/emulator


### 15.8 §15.7 源码分支校准与 API30 根因重新定界（2026-12-27）

> **更正声明：本节优先于 §15.7 中关于“Android 11.0.0_r5 因 ro.kernel.qemu 跳过 EthernetService”的表述。该表述将不同 AOSP 源码快照混用，不能作为当前 API30 Google APIs 镜像的已证实根因。**

#### 校准后的源码事实

- 精确查看 AOSP tag `android-11.0.0_r5` 的 `frameworks/base/services/java/com/android/server/SystemServer.java`，其 Ethernet 启动条件是 `FEATURE_ETHERNET || FEATURE_USB_HOST`，随后启动 `ETHERNET_SERVICE_CLASS`；该 tag 对应片段没有 `!isEmulator` 门控。源码链接：https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-11.0.0_r5/services/java/com/android/server/SystemServer.java（StartEthernet 段）。
- 另一份 AOSP SystemServer 快照确实包含 `if (!isEmulator) start EthernetService; else skip because QEMU SLIRP uses eth0`，但目前未证明该快照就是当前 Google APIs API30 system image 所使用的确切源码版本。因此只能作为一个可能的产品/分支差异，不能据此认定 API30 根因。
- 当前 Run #52117792364 的实测仍然有效：Guest Kernel 有 eth1、`dumpsys ethernet` 无服务、无 eth1 IPv4、DHCP 没有收到 Guest Discover/Request。它证明服务/接口接管未发生，但没有单独证明原因是 emulator guard、缺少 `FEATURE_ETHERNET/USB_HOST`，还是产品资源配置。
- AOSP Android 11 Ethernet Service 启动后才会创建 EthernetTracker；Tracker 只管理匹配 `config_ethernet_iface_regex` 的接口。服务存在与 eth1 被接管是两个独立验收点。

#### Automotive 线索的正确解释

- 官方 API30 Automotive x86_64 image 确实存在，但官方列表不披露其 PackageManager feature、SystemServer 分支或 Ethernet regex。
- AOSP `device/generic/car` 的一个 2021-07-30 产品 overlay 变更，将 `config_ethernet_iface_regex` 设为 `do_not_match`，注释明确说这是为避免内置 EthernetTracker 运行并抢占 Wi-Fi 默认网络。该证据说明某些 AAOS 产品配置可能主动禁用 EthernetTracker；但目前没有确认该 overlay 是否进入官方 API30 Automotive 镜像，不能直接套用到该镜像。
- 因此 Automotive 镜像并非已证实不可用，也并非已证实可用。唯一可靠的低成本判别方式是对实际镜像做只读 preflight：
  1. `pm list features` / PackageManager API：确认 `android.hardware.ethernet` 或 `android.hardware.usb.host`；
  2. `dumpsys ethernet`：确认 Binder service 是否存在；
  3. `dumpsys ethernet` 输出/系统资源或启动日志：确认 Tracker regex 是否匹配 eth1；
  4. `dumpsys connectivity`：确认是否出现 InterfaceName=eth1 的 ETHERNET Network，且现有 Wi-Fi/Netsim 仍在。
  任一前置条件失败即停止，不启动 DHCP/双 Guest/UDP 测试。

#### 更新后的方案与状态

- **原版 API30 Automotive image：** 从“无须尝试”调整为“仅在镜像已缓存或安装成本很低时，做一次只读 preflight”。若 feature 缺失、service 缺失、regex 不匹配或 Wi-Fi/Netsim 被破坏，立即停止；不得直接进入完整双 Guest PoC。
- **自建测试镜像：** 不预设需要修改 SystemServer。先根据实际镜像证据决定是否只需产品 feature 声明与 Ethernet regex overlay；若确需修改 framework/SystemServer，必须独立评估构建成本与服务冲突。任何自建镜像均只作为修改过的平台测试证据，不代表 stock Android/OEM 行为。
- **当前 E2 状态不变：** `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_ETHERNET_SERVICE_OR_TRACKER_NOT_ADOPTING_ETH1 / NETWORK_BINDING_NOT_TESTED`。具体缺失点仍待 Run 9 与后续只读 feature/资源探针进一步定位；不能宣称 Network.bindSocket、UDP 或广播已测。
- **Run 9：** E2 Run #52119190746（run_number 9）对应诊断增强 SHA `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94`。本节记录时该 run 为 `in_progress`；Host preflight、Emulator/API30 image 安装、APK build、TAP bridge、双 AVD 创建均已完成，Guest 网络验收步骤仍运行。Workflow 当前诊断包含 Ethernet service、properties、Connectivity、eth1 sysfs 和 logcat，但未显式输出 `pm list features` 或实际资源 regex；即使该 run 结束，也需按 artifact 实际覆盖范围判断，不能从无服务单独推断 feature 根因。

#### 成本、能耗与范围

- 本节为源码分支纠错和审计范围收敛，代码成本 0；未下载 Automotive image、未构建 AOSP、未改 workflow/runtime/Instrumentation/Production。
- 没有 Guest/手机常驻任务、timer、polling、scan、socket/listener 或能耗测量；不作近零能耗实测声明。
- 无 Production 同步、PR merge、部署、APK 安装、服务重启、Armbian 或真机操作。

#### 依据

- AOSP Android 11.0.0_r5 SystemServer（feature gate）：https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-11.0.0_r5/services/java/com/android/server/SystemServer.java
- AOSP EthernetService startup：https://android.googlesource.com/platform/frameworks/opt/net/ethernet/+/refs/tags/platform-tools-30.0.0/java/com/android/server/ethernet/EthernetService.java
- AOSP generic car overlay commit (2021-07-30, regex do_not_match)：https://android.googlesource.com/device/generic/car/+/e25acc5fdc73f7c00d003be81c542a4112f71ba6%5E1..e25acc5fdc73f7c00d003be81c542a4112f71ba6/
- Official API30 Automotive image availability：https://developer.android.com/training/cars/testing/emulator


### 15.9 Run 9 诊断结果与 API30 feature/overlay 探针补强（2026-12-27）

#### Run 9 终态证据

- **Run：** #52119190746，tested SHA `7f026f44f8a6adc4525a0fbd7cd3822f9f62af94`，最终 `completed / failure`；Job #161159870866 最终 failure；artifact #17979304272（18,792 bytes，SHA256 `b0b3eba6ca85fade12eb6cecae0319ea7381879a190323662927bb5346881055`）。
- Host TAP/namespace、Emulator 37.3.10.0/API30 image、Debug/Instrumentation APK build、TAP bridge/DHCP namespace、双 AVD 创建均成功。Guest 网络验收步骤失败；cleanup 与 artifact upload 成功。
- Artifact 中 sender Guest 已枚举 `eth1`（PCI/virtio sysfs path 存在），但 `/proc/net/dev` 的 eth1 RX/TX 均为 0、无 IPv4；Guest 只有 Wi-Fi `wlan0` 与 Cellular `eth0` 两个 Android Network，未出现 eth1 ETHERNET Network；`dumpsys ethernet` 为 `Can't find service: ethernet`。
- DHCP 日志只有 dnsmasq 启动与地址池配置，没有 Guest DHCP Discover/Request/ACK；pcap 仅 24 bytes（空 capture header），未观察到 UDP 数据包。故本轮没有到达 Android Network.bindSocket 或应用层 UDP/broadcast。
- Emulator 启动日志显示 QEMU 用户态启动属性 `qemu=1`，但 artifact 没有 Guest `pm list features`、Guest `ro.kernel.qemu`、有效 `config_ethernet_iface_regex` 资源值；因此不能区分 feature 未声明、SystemServer 产品/分支 guard、EthernetTracker regex 不匹配等可能原因。

#### 诊断补强

- 在既有 E2 专用 workflow 的 Guest failure diagnostics 中追加：`getprop ro.kernel.qemu/ro.boot.qemu/ro.boot.hardware/ro.hardware`、`pm list features`、`cmd overlay lookup --verbose android android:string/config_ethernet_iface_regex`、`cmd overlay list android`。保留原 Ethernet service、eth1、Connectivity、logcat 诊断。
- 该变更仅修改 Integration 的 E2 test workflow，不改 APK/Instrumentation/Android runtime/E4/Production。提交：`404960da9222df354fdae8987f53cb71f4feb419`。
- **Run 10：** #52120060472，run_number 10，针对该诊断提交的 Push run；记录时状态 `queued`，尚无结果。必须等其 terminal state，并检查 artifact 是否实际包含 feature 与有效 regex 值。

#### 决策边界

- API30 精确 AOSP tag `android-11.0.0_r5` 的服务启动条件为 `FEATURE_ETHERNET || FEATURE_USB_HOST`；当前镜像缺服务的确切原因仍未证明。另一 AOSP snapshot 的 emulator guard 不得直接套用。
- Automotive generic product overlay 存在 `do_not_match` regex 以防 EthernetTracker 抢占 Wi-Fi 的证据，但尚未证明该 overlay 对应官方 API30 Automotive 镜像。原版 Automotive 仍只允许低成本只读 preflight；不得直接开完整双 Guest 测试。
- **状态：** `E2_TAP_KERNEL_NIC_PRESENT / ANDROID11_ETHERNET_SERVICE_OR_TRACKER_NOT_ADOPTING_ETH1 / NETWORK_BINDING_NOT_TESTED`。E2 失败是平台 Network 暴露前置条件失败，不是 LAN P2P 协议或应用 Socket 绑定失败。
- **成本/能耗：** 诊断仅在 CI 启动期运行，不在 Android Guest/Production 常驻；没有手机 idle/能耗测量。无生产改动、部署、安装、服务重启、Armbian 或真机操作。


### 15.10 Run 10 根因收敛：API30 Google APIs 镜像缺少 Ethernet/USB Host feature（2026-12-27）

#### Run 10 终态证据

- **Run：** #52120060472，run_number 10，tested SHA `404960da9222df354fdae8987f53cb71f4feb419`，最终 `completed / failure`；Job #161162603622 failure；artifact #17979939112（20,124 bytes，SHA256 `7435f50084a2d1825af7fbcf59c8f1c89fd5894ea76a9c33c62e6c4fb3533961`）。
- Host TAP/namespace、Emulator/API30 image、APK build、双 AVD 创建均成功；Guest 网络验收仍因 eth1 没有 Android Network 而失败；diagnostics 与 cleanup、artifact upload 成功。
- **关键 feature 证据：** Guest `pm list features` 输出不包含 `android.hardware.ethernet`，也不包含 `android.hardware.usb.host`。Guest `ro.kernel.qemu=1`，`ro.boot.hardware=ro.hardware=ranchu`。
- **关键资源证据：** `cmd overlay lookup --verbose android android:string/config_ethernet_iface_regex` 得到默认值 `eth\\d`，overlay list 中 framework `android` 没有启用覆盖。该 regex 能匹配 eth1，但也匹配 QEMU SLIRP 的 eth0；不能在启动 EthernetService 后不加限制地使用。
- **服务与网络证据：** `dumpsys ethernet` 仍为 `Can't find service: ethernet`；Android Network 仍只有 WIFI/wlan0 与 CELLULAR/eth0；Guest eth1 由 virtio_net 驱动枚举，但 RX/TX 为 0、无 IPv4；DHCP 没有 Discover/Request/ACK，pcap 24 bytes（空）。
- **根因收敛：** 精确 AOSP tag `android-11.0.0_r5` 的 SystemServer 仅在 PackageManager 声明 `FEATURE_ETHERNET` 或 `FEATURE_USB_HOST` 时启动 EthernetService。结合当前镜像缺少两项 feature 且无 Ethernet Binder service，当前 Google APIs API30 镜像最直接、可验证的阻塞是**系统镜像未声明 Ethernet/USB Host feature，故 EthernetService 根本没有启动**。这比此前的 emulator-guard 假设有更直接的运行时证据；仍保留产品分支差异可能，但不再作为首要根因。

#### 方案更新：不构建完整 AOSP，先做 disposable AVD feature + eth1-only overlay PoC

- 现有默认 regex `eth\\d` 会匹配 eth0 与 eth1。只增加 Ethernet feature 而不限定接口，会有接管 QEMU SLIRP eth0 的风险。因此测试 shim 必须同时满足：
  1. 在一次性 Guest 的系统权限 feature XML 中加入标准 `android.hardware.ethernet` 声明；
  2. 在启动服务前把 `config_ethernet_iface_regex` 运行时覆盖为仅 `eth1`；
  3. 重启 Guest 后确认 `dumpsys ethernet` 存在、有效 regex 为 eth1、Ethernet Network 的 InterfaceName=eth1，且原 Cellular eth0 / Wi-Fi wlan0 仍保持；
  4. 只有上述成立，才继续 DHCP、Network.bindSocket、双 Guest UDP unicast/broadcast。
- 下一轮仅在 disposable API30 AVD 内探测 `adb root` / `adb remount` 和 Android 11 `cmd overlay fabricate` 能否完成上述 test-only shim；若 root/remount/fabricated overlay 任一不可用，立即停止，不手工绕过 Android framework、不修改 Production、不启动完整 AOSP 构建。
- 即使 PoC 成功，它证明的是**带测试 feature 与 eth1-only resource overlay 的修改版 API30 Emulator** 能暴露第二个 Android Network，不是 stock Google APIs、stock AAOS 或 OEM 真机证据。Automotive 官方 API30 image 的实际 feature/regex 仍未知；一个 AAOS 产品分支曾使用 `do_not_match` regex 的线索仍需视为分支证据，不外推到 API30 镜像。

#### 当前状态、成本与范围

- **状态更新：** `E2_KERNEL_ETH1_PRESENT / API30_ETHERNET_AND_USB_HOST_FEATURES_ABSENT / DEFAULT_REGEX_ETH_DIGIT_MATCHES_ETH0_AND_ETH1 / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED`。
- **CI：** Run 9 #52119190746 FAILED；Run 10 #52120060472 FAILED。两轮失败均发生在 Android Network 暴露前置条件，非应用 bindSocket/UDP 失败。Run10 诊断增强已证明 feature 与 regex 状态。
- **成本：** Run10 仅增强 diagnostics，未改 Android app/runtime；下一轮计划是短小的 disposable Guest system overlay PoC，不引入完整 AOSP 构建系统。
- **近零能耗：** 所有工作均在 CI 启动期 disposable AVD；无 APK 常驻 timer/polling/scan/listener/网络任务，无能耗测量，不作近零能耗实测声明。
- **范围：** 未改 Production、E4、LAN P2P runtime/protocol/database；无 PR merge、部署、APK 安装到真机、服务重启、Armbian 或真实设备操作。Guest system overlay 方案尚未执行。

#### 外部依据

- Android 11.0.0_r5 SystemServer feature gate：https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-11.0.0_r5/services/java/com/android/server/SystemServer.java
- 标准 Ethernet feature XML：https://android.googlesource.com/platform/frameworks/native/+/7ca6bd603d274a58ccf5749cb6df079b1b570022/data/etc/android.hardware.ethernet.xml
- Android 11 `cmd overlay fabricate` shell implementation：https://android.googlesource.com/platform/frameworks/base/+/6a2ca782d497e6fdb616f6a273409786a0b81f99/services/core/java/com/android/server/om/OverlayManagerShellCommand.java


### 15.11 Disposable AVD feature/eth1-only overlay PoC 已启动（2026-12-27）

- **目的：** 在不构建完整 AOSP、不修改 APK/Android app runtime 的前提下，验证一次性 API30 Guest 能否通过系统 feature 声明启动 EthernetService，并通过资源覆盖只跟踪 eth1，避免默认 eth\d 同时匹配 QEMU SLIRP eth0。
- **实现：** E2 专用 workflow 在两个 Guest 的首次网络验收前执行：
  1. adb root 并验证 uid 0；
  2. 用 Android 11 cmd overlay fabricate 将 android:string/config_ethernet_iface_regex 临时覆盖为 eth1，验证有效资源值；
  3. adb remount，仅向 disposable Guest 的 /system/etc/permissions/df-e2-ethernet-feature.xml 注入标准 android.hardware.ethernet feature XML；
  4. 重启 Guest，确认 PackageManager feature、有效 regex=eth1 和 Ethernet Binder service；
  5. 只有前置条件通过，才继续 DHCP、eth1 IPv4、双 Network、Network.bindSocket 与双 Guest UDP/broadcast。
- **代码范围：** 仅修改 .github/workflows/e2-tap-dual-avd-udp-poc.yml，提交 3399412a235f83fdda2180a7848d3224f2886a41。不修改 app source、Instrumentation test source、Production runtime、E4 workflow 或协议。
- **Run 11：** #52121090811，run_number 11；记录时状态 queued，尚无结论。必须跟踪至 terminal state 并检查 artifacts；若 root/remount/fabricate 任一步失败，视为 test-shim 前置条件失败，不跳过检查继续网络测试。
- **证据边界：** 即使通过，也只证明带 test-only feature XML 与 eth1-only resource overlay 的修改版 API30 Emulator 能创建第二 Network，不代表 stock Google APIs/AAOS/OEM 行为。失败则停止，不扩大为完整 AOSP 构建。
- **近零能耗/范围：** 只在 CI 启动期的一次性 Guest 中执行；不引入 APK timer/polling/scan/listener；无设备能耗测量。没有 Production/真机/Armbian 操作。


### 15.12 Run 11：API30 root 可用，但不支持 cmd overlay fabricate（2026-12-27）

- **Run：** #52121090811，run_number 11，tested SHA 3399412a235f83fdda2180a7848d3224f2886a41，最终 completed/failure；Job #161165898154 failure；artifact #17980743894（22,079 bytes，SHA256 36cb5b4e45461d904ae52261e3ca37b74542f13b65554e7467f6ad4fd6769a9a）。
- Host TAP/API30 image/APK build/双 AVD 启动均成功；Guest disposable shim 开始执行。
- adb root 成功，Guest id 明确返回 uid=0(root)。
- 随后执行 cmd overlay fabricate 返回 Unknown command: fabricate，shell step exit code 255。脚本因此按设计立即停止；adb remount、feature XML 注入、Guest reboot、EthernetService/Tracker 启动均未执行。
- **结论：** 当前 Google APIs API30 镜像具备 root adb，但其 OverlayManagerShellCommand 没有 fabricate 子命令。AOSP 某些后续/不同分支包含该命令，不能把它外推到此镜像；本轮失败是 test-shim 工具能力边界，不是 Android Ethernet feature gate 或网络数据面的新证据。
- **下一方案：** 只在 disposable AVD 中构建一个极小 static RRO APK（targetPackage=android，resource config_ethernet_iface_regex=eth1），将其预置到 /product/overlay，同时把标准 Ethernet feature XML 放入 /product/etc/permissions。先验证 adb remount 是否可用；随后 reboot 检查 RRO 生效、PackageManager feature、Ethernet service 和 eth1 Network。Android RRO 文档说明：若目标包没有定义 overlayable 集合，overlay 必须预装在系统镜像或使用目标签名；因此测试包应预置在产品分区，不能当普通 data APK 安装。静态 RRO 是否能被当前镜像接受仍需实测。
- 若 adb remount 失败、RRO 无法构建/加载、或 eth0 仍被接管，停止该路线；不转向完整 AOSP build，不改变真实设备或 Production。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_ETHERNET_AND_USB_HOST_FEATURES_ABSENT / CMD_OVERLAY_FABRICATE_UNAVAILABLE / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **能耗/范围：** 仅 CI disposable Guest 启动期执行；无 APK 常驻 timer/polling/scan/listener、无能耗测量。无 app/runtime/Production/E4 修改，无部署、真机或 Armbian 操作。

外部依据：Android RRO preinstall/signature policy https://source.android.com/docs/core/runtime/rros


### 15.13 Run 12/13：静态 RRO 构建成功，但 AVD 默认系统分区不可 remount（2026-12-27）

- **Run 12：** #52121908993，tested SHA 02ac628e3f4eb6ee3aca14e9af275e40675bf8f3，completed/failure；artifact #17980423825。
- **Run 13：** #52121935120，tested SHA d223dad0213ec2ce440bc6a9a561019dd3f7d358，completed/failure；artifact #17981690647（19,295 bytes，SHA256 a6d2b6ae70d445e1f5609de8b5375ab1b0b79943fdc9d17efe4ea8ebae961597）。
- 两轮 Host TAP/API30/APK build/双 AVD 均成功；Run13 额外把 static RRO 构建产物上传 artifact。AAPT2 成功拉取 framework-res.apk、compile/link overlay，keytool/apksigner 成功生成 signed RRO APK（8,526 bytes；unsigned 1,331 bytes）。因此 static RRO 的构建路径已验证。
- 两轮均在 Guest adb remount 阶段停止。adb root 仍成功；但 Emulator 未以 -writable-system 启动，remount 尝试建立 scratch/OverlayFS 时失败：写入 logical partition metadata 返回 Operation not permitted，无法挂载 overlayfs，system/product 等分区仍为 read-only；exit code 10。没有向 Guest 分区 push 文件，没有 feature XML 注入或 reboot，也没有 EthernetService/Tracker 测试。
- **根因：** 这不是静态 RRO 编译失败，而是当前 AVD 启动方式没有提供可写 system image。官方 Emulator 命令行文档明确要求启动时加 -writable-system，之后再执行 adb remount；该 flag 创建仅在本次 Emulator session 存活的临时可写 system image。
- **下一步：** E2 workflow 已在提交 34382e9b2a0da2413c41047121fed081edb192ff 中给两个 AVD 的启动命令加 -writable-system，并把 RRO/feature XML 目标路径改为 /system/overlay 与 /system/etc/permissions，避免依赖 product partition remount。Run 14 #52122484791 已启动，等待终态。若 adb remount 仍失败，则停止静态 RRO/feature 注入路线。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / AVD_WRITABLE_SYSTEM_NOT_YET_ENABLED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **能耗/范围：** 只在 CI disposable AVD 执行；不引入 APK 常驻任务/轮询/扫描/监听，无能耗测量；无 app/runtime/Production/E4 修改，无部署、真机或 Armbian 操作。

外部依据：Android Emulator -writable-system 指引 https://developer.android.com/studio/run/emulator-commandline ; AOSP adb remount OverlayFS sequence https://android.googlesource.com/platform/system/core/+/refs/heads/main/fs_mgr/README.overlayfs.md


### 15.14 Run 14：-writable-system + adb remount 成功，需先 reboot 才能写入（2026-12-27）

- **Run：** #52122484791，run_number 14，tested SHA 34382e9b2a0da2413c41047121fed081edb192ff，最终 completed/failure；Job #... failure；artifact #17981680741（19,336 bytes，SHA256 f94d5e9ebcc5bd892469c10926db77211681b0d921176e550adf0a8a59f50068）。
- Host TAP/API30/APK build/双 AVD 启动、static RRO build/sign 均成功；adb root 成功。
- **关键进展：** 带 -writable-system 启动后，adb remount 返回 remount succeeded，并报告 Using overlayfs for /system、/vendor、/product、/system_ext；同时提示 Now reboot your device for settings to take effect。
- **失败原因：** 脚本在 remount 返回后立即 mkdir /system/overlay，未先 reboot；Guest 因 overlayfs 尚未挂载而返回 Read-only file system。故 feature XML/RRO 尚未 push，未重启加载 overlay，也未触发 EthernetService。
- **下一步：** 调整顺序为 adb remount → adb reboot → wait-for-device → adb root → wait_boot → 写入 /system/overlay 与 /system/etc/permissions → reboot → 检查 feature、静态 RRO、有效 regex=eth1、Ethernet service、eth1 Network 和 eth0/wlan0 保持。任何一步失败都保留 artifact 并停止后续 UDP。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / ADB_REMOUNT_CONFIGURED_REBOOT_REQUIRED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **能耗/范围：** 一次性 CI Guest；无 APK 常驻任务、timer/polling/scan/listener 或能耗测量；无 Production/app runtime/E4/真机/Armbian/部署改动。



### 15.15 Run 15：修正 remount 后首次重启顺序（2026-12-27）

- **提交：** 3f19b5da16ac527bac726885613e0eace67b5e55，仅修改 E2 workflow。
- **调整：** remount 成功后立即 reboot；wait-for-device；重新 adb root；wait_boot；随后才写入 /system/overlay 与 /system/etc/permissions；写入后再 reboot 加载 RRO 与 feature XML。
- **Run 15：** #52123008187，run_number 15，记录时 queued；尚无结果。必须等待终态并检查 artifact。若第一次 reboot 后 system 仍只读、RRO 安装/加载失败或 feature 未被 PackageManager 识别，停止后续 UDP。
- **边界：** 仍只操作 disposable API30 AVD；static RRO 和 feature XML 只为验证 Android Network exposure。即使通过也只是 modified emulator evidence，不代表 stock Android/AAOS/OEM。
- **当前状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / ADB_REMOUNT_CONFIGURED_REBOOT_REQUIRED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **能耗/范围：** CI 启动期一次性 Guest；无 APK 常驻任务、timer/polling/scan/listener 或能耗测量；无 Production/app runtime/E4/真机/Armbian/部署改动。


### 15.16 Run 15：remount 后 reboot 未恢复 ADB；改按 AOSP 两阶段流程（2026-12-27）

- **Run：** #52123008187，run_number 15，tested SHA 3f19b5da16ac527bac726885613e0eace67b5e55，最终 completed/failure；Job #... failure；artifact #17982211318（19,311 bytes，SHA256 68e8db8aead82392b29d45b409e5cf954644d03df7bdbf49d9f6a69297fbf4ef）。
- AVD 使用 -writable-system；static RRO AAPT2 build/sign 成功；adb root 成功。
- adb remount 自动关闭 system verity，并成功配置 OverlayFS：system/vendor/product/system_ext 均报告 Using overlayfs；命令返回 remount succeeded。
- 脚本随后立即 adb reboot，等待 emulator-5554 重新出现 300 秒，最终 exit 124。Guest ADB 没有恢复；emulator host log 仅记录初始 Boot completed，随后 cleanup 时 adb 显示 device not found/offline。没有执行第二次 root、没有 push RRO/feature XML、没有第二次启动验证。
- **判断：** 当前流程把 adb remount 的“disable verity + overlayfs setup”合并操作放在 reboot 之前；这不是 AOSP 文档建议的标准顺序。AOSP OverlayFS cookbook 建议 adb root → adb disable-verity → adb reboot → adb wait-for-device → adb root → adb remount。需要按该顺序重试，避免在第一次重启前就执行完整 remount setup。
- **下一步：** 保留 -writable-system；改为 adb root → adb disable-verity → reboot/wait → adb root/wait_boot → adb remount → 检查 system 可写 → push RRO/feature XML → reboot/wait → 验证 feature/overlay/service/eth1 Network。若第二阶段 remount 或 reboot 仍失败，停止该路线。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / WRITABLE_SYSTEM_ENABLED / DISABLE_VERITY_REBOOT_ADB_RECONNECT_UNVERIFIED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable CI Guest only；无 app/runtime/Production/E4 改动；无手机常驻任务/能耗测量；无真机/Armbian/部署。



### 15.17 Run 16：切换为 AOSP disable-verity → reboot → remount 标准顺序（2026-12-27）

- **提交：** 2011bb5f6776efff16298bb4fd006c90077a54d3，仅修改 E2 workflow。
- **新顺序：** adb root → adb disable-verity → adb reboot/wait → adb root/wait_boot → adb remount → 写入 /system/overlay 与 /system/etc/permissions → reboot/wait → 验证静态 RRO、feature、Ethernet service 与 eth1 Network。
- **Run 16：** #52124231836，run_number 16，记录时 queued；必须跟踪 terminal state 和 artifact。
- **停止条件：** disable-verity/reboot 后 ADB 不恢复、remount 失败、写入失败、RRO/feature 未加载或 eth0/wlan0 受影响，均停止后续 UDP。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / DISABLE_VERITY_REBOOT_REMOUNT_SEQUENCE_PENDING / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable AVD/CI only；无 app/runtime/Production/E4 改动，无设备常驻任务或能耗测量，无真机/Armbian/部署。


### 15.18 Run 16：disable-verity 成功，但 reboot 后 ADB 仍未恢复（2026-12-27）

- **Run：** #52124231836，run_number 16，tested SHA 2011bb5f6776efff16298bb4fd006c90077a54d3，最终 completed/failure；Job #... failure；artifact #17982565749（19,588 bytes，SHA256 9b88f6912f3abe918b82cfe8472445ca90c2913080e7f9c40681346193b26324）。
- **证据：** adb root 成功；adb disable-verity 返回 using overlayfs / Successfully disabled verity / Now reboot your device for settings to take effect。随后 adb reboot，等待 emulator-5554 300 秒，最终 exit 124；Host Emulator log 只记录初始 boot completed，随后出现 adb error: closed / device not found / device offline，没有第二次 boot completed。
- 因此第二阶段 adb root、adb remount、写入 /system/overlay 与 /system/etc/permissions、第二次 reboot、feature/RRO/service/Network 验证全部未执行。static RRO 仍已成功构建，但未被 Guest 加载。
- **判断：** 按 AOSP cookbook 分离 disable-verity 与 reboot 后，Guest 仍无法恢复 ADB；因此不能继续把问题归结为脚本忘记 reboot。当前 API30 Google APIs AVD 在 writable-system + verity change + guest reboot 这一段存在平台/启动边界，根因尚未确定。
- **最后一次低成本尝试：** 使用 AOSP 文档建议的 adb remount -R 代替显式 disable-verity + adb reboot；随后 adb wait-for-device、adb root、adb remount，再尝试写入。若仍不能恢复设备连接，立即停止当前 AVD 系统注入路线，不再继续改 reboot 命令或引入完整 AOSP build。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / DISABLE_VERITY_SUCCEEDED / GUEST_REBOOT_ADB_RECONNECT_FAILED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable CI AVD only；无 Guest 文件写入、无 APK 常驻任务/轮询/扫描/监听，无能耗测量；无 app/runtime/Production/E4/真机/Armbian/部署改动。



### 15.19 Run 17：使用 adb remount -R 的执行计划（2026-12-27）

- **提交：** ddf36ffc0bbf94779148301d2d8e34f4c7ed416a，仅修改 E2 workflow。
- **顺序：** adb root → adb remount -R → wait-for-device → adb root/wait_boot → adb remount → 写入 system overlay/feature XML → reboot/wait → 验证 overlay/feature/service/eth1 Network。
- **Run 17：** #52125388692，run_number 17，记录时 in_progress；等待 terminal state 和 artifact。
- **停止条件：** remount -R 或 reboot 后 ADB 不恢复、第二阶段 remount/写入失败、RRO/feature 不加载、EthernetService/eth1 Network 不出现、或 eth0/wlan0 受影响，均停止，不继续 UDP。
- **状态：** E2_KERNEL_ETH1_PRESENT / API30_FEATURES_ABSENT / STATIC_RRO_BUILD_VERIFIED / ADB_REMOUNT_R_BOUNDED_REBOOT_PENDING / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable API30 AVD/CI only；无 app/runtime/Production/E4/真机/Armbian/部署改动；无 Guest/手机常驻 timer/polling/scan/listener 或能耗测量。


### 15.20 Run 17：remount -R 已完成 OverlayFS 配置并触发 reboot，但 ADB 断连返回码使脚本提前退出（2026-12-27）

- **Run：** #52125388692，run_number 17，tested SHA ddf36ffc0bbf94779148301d2d8e34f4c7ed416a，最终 completed/failure；Job #161179634340；artifact #17982795838（19,373 bytes，SHA256 78128013ec8e51d5fead5e0a66648baff6cf15ac325e714f3f0871b9c784f4ef）。
- Host TAP/namespace、API30 system image、Debug/instrumentation APK、双 AVD 启动均成功。static RRO build/sign 已完成。
- Guest 端 adb root 成功；adb remount -R 输出 Disabling verity for /system、Using overlayfs for system/vendor/product/system_ext、Successfully setup overlayfs、rebooting device。随后 ADB 命令以 exit 255 返回；bash set -e 立即终止步骤，没有执行后续 wait-for-device、root/wait_boot、写入 RRO/feature XML 或 reboot 后验证。
- **判断：** 与 Run16 不同，Run17 已执行到 remount -R 主动触发 reboot；255 是 reboot 断开 transport 时 adb 客户端的返回，不应直接当作 remount 前置失败。但不能仅凭输出认定 Guest 已重新启动，必须以 wait-for-device + wait_boot 验证。
- **修正：** commit 40dcb7f2d9291570ef51c6e40b15656912e317a3 捕获 remount -R 的输出和退出码；仅当日志明确包含 rebooting device 时容忍非零退出，然后仍强制等待设备重连并通过 wait_boot；若无该标记则 fail closed。
- **Run18：** #52127650712，tested SHA 40dcb7f2d9291570ef51c6e40b15656912e317a3，记录时 queued。等待终态与 artifact。
- **状态：** E2_KERNEL_ETH1_PRESENT / STATIC_RRO_BUILD_VERIFIED / REMOUNT_R_CONFIGURED_OVERLAYFS / REBOOT_RECONNECT_NOT_YET_VERIFIED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** 仅 disposable CI AVD；无 app/runtime/Production/E4 改动，无 APK 常驻任务、polling、scan、listener 或能耗测量；无真机/Armbian/部署。


### 15.21 Run 18：容忍 remount -R 断连后，Guest 仍未恢复 ADB（2026-12-27）

- **Run：** #52127650712，run_number 18，tested SHA 40dcb7f2d9291570ef51c6e40b15656912e317a3，最终 completed/failure；Job #161186831725；artifact #17983696906（19,413 bytes，SHA256 287da839c8e1602768af3df55cd3e2be2fca7f985de6d2958a1d524442d7f0e5）。
- Host TAP/namespace、API30 system image、Debug/instrumentation APK、双 AVD 启动、static RRO build/sign 均成功。Guest adb root 成功；adb remount -R 再次成功配置 system/vendor/product/system_ext OverlayFS，并明确输出 rebooting device。
- 本轮修复已生效：脚本捕获 remount -R exit 255，仅在输出明确包含 rebooting device 时容忍，然后继续 wait-for-device；不再因 255 提前退出。但 Guest 在 300 秒窗口内仍未恢复 ADB，等待以 exit 124 结束。
- Artifact 的 Host Emulator log 记录初始 Boot completed；随后出现 emulator-5554 not found/offline 的 adb 警告；清理阶段 Host emulator 进程仍可被 adb emu kill 关闭。不能据此确认 Guest reboot 完成或卡在哪个 boot 阶段。当前 artifact 未包含 reboot 后的 Guest boot log / ADB server diagnostics；该缺口需要下一轮定点补齐。
- e2-tap-udp.pcap 只有 24-byte 空文件，tcpdump 报 TAP bridge interface disappeared，0 packets captured。此证据只说明 UDP 阶段没有执行，不能判定 UDP 数据路径失败。
- 没有 push RRO/feature XML，没有第二阶段 reboot/overlay/PackageManager feature/EthernetService/eth1 Network 验证，也没有 Network.bindSocket()、unicast/broadcast 测试。
- **下一步（最后一次低成本诊断）：** commit 6748fc3355ff2d4d194c0e475fa68c94ee254cdb 在 Guest reboot 等待阶段增加 adb reconnect device、一次 host ADB server restart 和 transport/process diagnostics。Run19 #52129050637 正在执行。若 ADB server restart 后仍不能恢复 Guest，按既定停止条件终止当前 Google APIs API30 AVD system-injection 路线，不再循环尝试 reboot 命令或转向完整 AOSP build。
- **状态：** E2_KERNEL_ETH1_PRESENT / STATIC_RRO_BUILD_VERIFIED / REMOUNT_R_CONFIGURED_OVERLAYFS / GUEST_REBOOT_ADB_RECONNECT_FAILED / ETHERNET_SERVICE_NOT_STARTED / NETWORK_BINDING_NOT_TESTED。
- **范围/能耗：** disposable CI AVD only；无 Guest 文件注入、无 app/runtime/Production/E4 改动，无手机常驻任务/轮询/扫描/监听或能耗测量；无真机/Armbian/部署操作。


### 15.22 Run 19：最后一次 ADB transport 恢复诊断失败，停止当前 API30 system-injection 路线（2026-12-27）

- **Run：** #52129050637，run_number 19，tested SHA 6748fc3355ff2d4d194c0e475fa68c94ee254cdb，最终 completed/failure；Job #161191326327；artifact #17983919598（19,521 bytes，ZIP SHA256 6314bb46f05f1f8f5165b84fd9c3abac8d305399e07d89e215528c5571a1eb3a）。
- **阶段通过：** Host TAP/namespace preflight、Emulator/API30 image install、Debug/instrumentation APK build、isolated TAP bridge/DHCP namespace、两台 API30 AVD 创建均成功；两个 Guest 初始启动并完成前置准备，Sender adb root 成功，static RRO build/sign 成功。
- **失败点：** Sender 执行 adb remount -R，输出 Disabling verity、system/vendor/product/system_ext 使用 OverlayFS、Successfully setup overlayfs、rebooting device。脚本正确容忍 reboot 期间 adb exit 255；45 秒初次 wait 后仍 offline，adb reconnect device 未恢复。随后唯一一次 host ADB server restart 后，emulator-5554 与 emulator-5556 都显示 offline；最终 180 秒 wait-for-device exit 124。
- **Host TAP 证据：** cleanup snapshot 中 tapdfe20 为 UP；tapdfe21 为 NO-CARRIER/state DOWN。tcpdump 报 bridge interface disappeared、0 packets captured；PCAP 为空。由于 Sender reboot/ADB 断连且 Receiver TAP 也无 carrier，不能声称双 Guest TAP 数据面建立完成。
- **未触达：** 没有完成 Guest reboot 后 boot/wait 验证；RRO/feature XML 未 push；没有验证 feature flags、effective eth regex、EthernetService、eth1 Android Network；没有执行 Network.bindSocket、UDP unicast/broadcast。日志中的后续测试命令只是脚本定义，不代表执行。
- **结论/停止决策：** Run19 是此前约定的最后一次低成本诊断；adb reconnect 与一次 host ADB server restart 均未恢复 transport，触发停止条件。停止当前 Google APIs API30 AVD writable-system/remount/system-injection 路线；不再重复 reboot/remount 变体，不升级为完整 AOSP build。Run19 的失败属于 Guest/ADB 生命周期与当前仿真平台可用性阻塞，不是 LAN UDP/Device Finder 数据路径失败证据。
- **可保留资产：** Host TAP/namespace 能力预检、双 AVD 创建、唯一 MAC、静态 DHCP 分配、Instrumentation 编译和静态 RRO 构建/签名均有独立价值；但本轮没有端到端 Guest TAP 网络证明。后续若继续 E2，先评估无需 Guest reboot/system injection 的预置 Ethernet-capable system image 或其他明确支持第二 Android Ethernet Network 的平台；必须先证明 EthernetService 与 eth1 Network 可用，再投入 UDP 数据面。不得把 Host relay 当作 Guest-to-Guest LAN 证据。
- **最终状态：** E2_HOST_TAP_NAMESPACE_PREFLIGHT_PASS / E2_DUAL_AVD_CREATED / E2_TAP_SECOND_GUEST_NO_CARRIER / API30_SYSTEM_INJECTION_STOPPED / GUEST_ADB_RECONNECT_FAILED / ETHERNET_SERVICE_NOT_VERIFIED / NETWORK_BINDING_NOT_TESTED / UDP_NOT_TESTED。
- **范围/能耗：** disposable CI only；无成功的 Guest system file injection，无 app/runtime/Production/E4/真实设备/Armbian/部署操作；无手机常驻 timer/polling/scan/listener 或能耗测量。


### 15.23 Run19 后的预置镜像候选评估：AAOS 不能直接视为 Ethernet 解决方案（2026-12-27）

- Android 官方 Automotive Emulator 文档列出 API30 x86_64 Automotive with Play Store system image；也列出 API32、API35 Automotive images。但官方文档没有承诺这些 images 提供 Android Ethernet transport、EthernetService 或 eth1 管理能力。
- AOSP Android 11 SystemServer 的一个正式源码版本明确在 isEmulator 为 true 时不启动 EthernetService，注释原因是避免与 QEMU SLIRP 在 eth0 上冲突。因此，单纯把当前 API30 Google APIs image 换成 API30 Automotive image，并不能据此推断 EthernetService 会启动。
- 另一 Android 11 mainline-extservices 源码分支使用 PackageManager FEATURE_ETHERNET 或 FEATURE_USB_HOST 条件启动 EthernetService，说明启动策略存在分支差异；但不能把该分支行为直接套用到 Google 发布的 Automotive image。
- Android EthernetTracker 本身支持多个匹配 config_ethernet_iface_regex 的接口；因此下一候选的关键不是“是否 AAOS”，而是目标预置 image 是否同时满足：SystemServer 确实启动 EthernetService、FEATURE_ETHERNET/USB_HOST 状态符合启动条件、资源中 eth regex 覆盖 eth1、eth1 出现后能注册独立 TRANSPORT_ETHERNET Network。
- **下一步仅做静态可行性审计：** 对可公开获取的 API32/API35 Automotive image 包元数据、AOSP 对应版本 SystemServer 启动条件和资源配置做比对；只有找到明确的 image/source 证据后，才提议一次 disposable CI boot-only probe。不得启动 Guest system injection、不得改写 system 分区、不得开始 UDP 数据面。
- **来源：** Android Automotive Emulator image availability: https://developer.android.com/training/cars/testing/emulator ; Android 11 emulator EthernetService guard: https://android.googlesource.com/platform/frameworks/base/%2B/f62d690b00c3808496e6a5c35f3942c78fbb15d5/services/java/com/android/server/SystemServer.java ; Android 11 mainline-extservices feature-gated startup: https://android.googlesource.com/platform/frameworks/base/%2B/refs/heads/android11-mainline-extservices-release/services/java/com/android/server/SystemServer.java ; API30 EthernetTracker multi-interface behavior: https://android.googlesource.com/platform/prebuilts/fullsdk/sources/android-30/%2B/refs/heads/androidx-room-release/com/android/server/ethernet/EthernetTracker.java .
- **状态：** API30_GOOGLE_APIS_SYSTEM_INJECTION_STOPPED / AAOS_PREBUILT_IMAGE_STATIC_AUDIT_CANDIDATE / ETHERNET_SERVICE_NOT_YET_PROVEN / UDP_NOT_TESTED。


### 15.24 API32/API35 Automotive 预置镜像静态审计：缺少启动与 eth1 跟踪的正向证据（2026-12-27）

- **审计范围：** 只读公开 SDK/AOSP 文档、源码和产品配置；未下载/启动 Guest、未触发 CI、未改 workflow/App/runtime。
- **镜像可获得性：** API32 Automotive x86_64 image 有公开索引记录；API35 Automotive Google APIs / Play Store x86_64 包也有公开包索引记录。SDK 平台与 Automotive system-image package 是不同 package；“存在该 package”不代表它具备目标网络服务。官方 Android SDK 文档说明 system image package 按 form factor/ABI 分发，但没有承诺 Ethernet transport。
- **SystemServer 条件：** Android 12/较新 AOSP 的 SystemServer 在 FEATURE_ETHERNET 或 FEATURE_USB_HOST 存在时启动 EthernetService；这只是服务启动条件，不是某个 Google Automotive image 已声明 feature 的证据。Android 11 emulator 的无条件跳过实现仍是 API30 特定历史风险，不能直接外推到 API32/API35。
- **AAOS 产品配置反证：** AOSP device/generic/car 的 2021 common overlay 明确把 config_ethernet_iface_regex 设为 do_not_match，注释说明是为了避免内置 EthernetTracker 接管 Wi-Fi 默认网络。该配置足以证明“AAOS 有 EthernetService 代码/feature”与“AAOS 跟踪 eth1”不是同一回事；但目前未取得 API32/API35 Google 预构建镜像的实际 overlay/resource dump，不能断言该历史 overlay 原样存在于这两个具体包。
- **接口匹配：** AOSP 当前通用配置默认 eth\\d，Connectivity 模块在较新 Android 版本可用默认 regex；但最终行为取决于目标镜像合并后的资源值。只有确认有效 regex 能匹配 eth1 且不错误接管 QEMU SLIRP eth0，才有继续意义。
- **审计结论：** API32/API35 Automotive 当前为 **UNVERIFIED / NO-GO FOR BOOT-ONLY CI**。目前没有可绑定到具体 Google image revision 的正向证据同时证明：EthernetService 启动、Ethernet/USB feature gate 满足、资源中 eth regex 覆盖 eth1、eth1 出现后能注册独立 TRANSPORT_ETHERNET Network。历史 AAOS overlay 反而提供了明确负向先验。不得启动 boot-only CI，也不得恢复 system injection/remount 路线。
- **下一步门槛：** 只有拿到具体镜像 revision 对应的 pm list features/feature XML、合并后的 config_ethernet_iface_regex、SystemServer 实际分支/启动条件的可靠证据（可来自已发布镜像的可审计包内容或可信构建源码）后，才重新评估一次只读 boot-only probe。若无法取得这些证据，保留 E1 单 Network 与 E2 Host TAP infra 的已知边界，不继续消耗 CI。
- **来源：** AOSP AAOS common overlay：https://android.googlesource.com/device/generic/car/%2B/e25acc5fdc73f7c00d003be81c542a4112f71ba6%5E1..e25acc5fdc73f7c00d003be81c542a4112f71ba6/；AOSP SystemServer feature-gated Ethernet startup：https://android.googlesource.com/platform/frameworks/base/%2B/3ede7b493004b9c614f6c5ad21d38d8c39884470/services/java/com/android/server/SystemServer.java；Connectivity regex resource：https://android.googlesource.com/platform/packages/modules/Connectivity/%2B/69b176143f05dd07864b25c9bc6d867a5e1144c2/service/ServiceConnectivityResources/res/values/config.xml；Android SDK system-image package model：https://developer.android.com/studio/run/managing-avds。
- **能耗/范围：** 纯静态研究；没有设备运行、无新增 timer/polling/scan/listener、无能耗测量；无 Integration runtime/workflow 变更、无 Production/真机/Armbian/部署操作。


### 15.25 AVD 专题阶段性收口与三 AVD 重新立项门槛（2026-12-27）

- **当前决策：** AVD 专题暂时收口；保存自动化测试 ROI 与后续验证建议，不立即尝试 3 AVD。该决定不是宣告 Phase E/E2 完成：E1 已完成；E2 只证明 Host TAP/namespace 与双 AVD 创建等基础设施，尚未证明两台 Guest 拥有独立 Android Ethernet Network，也未执行 Guest-to-Guest UDP。
- **停止原因：** 当前双 AVD 的核心证据缺口仍是 Android Guest 网络栈未管理第二 TAP 接口（EthernetService/eth1 Network 未成立）。增加第三台 Guest 不会修复该底层前置条件，只会增加 ADB、拓扑、DHCP、路由、日志和 CI 成本。API30 Google APIs remount/system-injection 路线已停止；API32/API35 Automotive 无具体镜像正向证据，仍为 NO-GO FOR BOOT-ONLY CI。
- **已保存的自动化 ROI 建议：** (1) 对失败统一标记 PRODUCT / TEST / HARNESS / ENVIRONMENT / UNKNOWN；(2) 每项失败注明是否进入目标测试、是否触达真实生产路径、是否可复现；(3) 默认优先快速单测/Robolectric/协议向量/Python 测试，单 AVD 验证 ART/Framework，双 AVD 仅用于确有必要的端到端双节点路径；(4) ADB/镜像/网络前置条件失败时尽早停止，不继续烧长时 CI；(5) 不为抽象复用而建设通用框架；(6) 逐批统计真实生产缺陷的捕获、根因定位、修复和回归验证数量，并与测试代码、工具代码及 CI 时间成本对照。
- **三 AVD 不作为默认扩容：** 只有出现明确且当前双节点无法覆盖的生产风险，才重新立项。候选场景包括：三节点广播/发现与成员状态传播；一个发送者向两个接收者的组播/扇出；多发送者并发、重复 ingress/ACK 去重；节点间路径选择或故障切换。但每个场景必须先写清生产代码路径、预期不变量、双 AVD 为什么不足、三 AVD 的独有观测证据和通过标准。
- **三 AVD 启动门槛：** 先解决 Guest 网络平台前置条件，并用两台 Guest 证明独立 Android Network、Network.bindSocket 与双向 UDP；再证明三台 Guest 的网络可达、唯一地址/MAC、稳定 ADB 生命周期及可收集的逐节点日志/pcap。先做一次限时 disposable CI PoC，若前置检查失败立即停止；不为此恢复 system injection/remount 或完整 AOSP build。
- **范围与能耗：** 本次仅文档决策，无 workflow/runtime/Production/真实设备/Armbian/部署改动，无 CI 触发；无手机常驻行为或能耗测量。自动化平台不能替代 OEM 无线电、STA/AP/热点/VPN 组合、漫游/RF 干扰、后台保活和真实功耗验证。
- **阶段状态：** AVD_TOPIC_PAUSED / PHASE_E1_COMPLETE / E2_HOST_INFRA_PARTIAL / E2_GUEST_ETHERNET_AND_UDP_UNPROVEN / THREE_AVD_DEFERRED_PENDING_SCENARIO_AND_PLATFORM_GATE。


### 15.26 双 Android TV Guest TAP Ethernet 与双向 UDP：端到端网络基座验收通过（2026-12-28）

- **实验分支/精确被测 SHA：** `experiment/avd-tv-single-guest-20261228` / `c0c96408496a28aa8e58e3c32997ebbd26540b2b`。该分支从集成分支基点 `bfe6ecdd4f4de22e7fb926de51797c5e5da3a6f5` 派生；本次结果尚未吸收到集成分支。
- **GitHub Actions：** Run [#52188141823](https://github.com/shua00/rebackmyphone3/actions/runs/52188141823)，run_number 20，completed/success；唯一 Job “Two Android TV Guests, TAP Ethernet, bidirectional UDP” completed/success。构建、TAP bridge/DHCP/双 AVD、Guest 启动、APK 安装、UDP+TAP capture、gate summary、artifact upload 全部成功。
- **Artifact：** ID `18008060475`，名称 `android-tv-dual-guest-ethernet-udp-52188141823`，71,368 bytes，SHA-256 digest `1cd045f8b6d28933388441aed652b22f0d5d2278cbec87c9e689dde753358a4f`，截至记录时未过期。
- **拓扑与 Guest 网络证据：** 两台 Android TV API 36 x86_64 Guest 分别连接独立 TAP NIC（Host `tapdftv0` / `tapdftv1`），DHCP 分别获得 `192.168.77.111/24` 与 `192.168.77.112/24`。两端均通过 Android ConnectivityManager 获得绑定到 `eth1` 的 `TRANSPORT_ETHERNET` + `NET_CAPABILITY_NOT_RESTRICTED` Network；instrumentation 持有 NetworkCallback，并成功对 DatagramSocket 调用 `Network.bindSocket()`。
- **Guest-to-Guest UDP：** Sender/Receiver instrumentation 均为 `OK (1 test)`。应用测试报文完成双向序列：`DF-TV-PING`（.111→.112）、`DF-TV-PONG`（.112→.111）、`DF-TV-REVERSE`（.112→.111）、`DF-TV-FINAL`（.111→.112）。这证明当前 disposable AVD 网络基座的双向单播可达，不是 Device Finder 生产协议/发现/ACK/组播的端到端证明。
- **Host-side PCAP 独立证据：** workflow 使用 Host `any`（Linux cooked v2 / SLL2）抓包接口、UDP 18887 filter；Receiver 完成后给 AF_PACKET socket 2 秒排空，再向实际 tcpdump PID 发送 SIGINT 并等待退出/flush。Artifact 中 PCAP 非空（624 bytes），tcpdump 报告 8 packets captured / 0 dropped；离线解码确认四种应用层标记及两端地址。此前“filter hits > 0 但 captured=0”的证据缺口在本次 Run 中关闭。SLL2 packet list 保留并显示 `tapdftv0` / `tapdftv1` 的接口标签，因此可对本次捕获的各帧做逐接口归因；但它是 Linux cooked v2 capture，不是原始 Ethernet header PCAP，也不直接提供逐接口聚合计数。Gate 汇总 `TV_DUAL_GUEST_UDP_GATE=PASS`。
- **失败历史的解释边界：** 先前 Run 的空 PCAP 是抓包收尾/读取证据缺口，不能倒推 Guest UDP 不通；本次非空 Host-side PCAP 与离线 payload 解码才是本批抓包验收依据。Run #52155660042（中间 workflow 版本）不作为最终证据。
- **阶段状态修正：** 原 §15.25 的 `E2_HOST_INFRA_PARTIAL / E2_GUEST_ETHERNET_AND_UDP_UNPROVEN` 更新为：`E2_DUAL_GUEST_ETHERNET_AND_BIDIRECTIONAL_UDP_PROVEN_ON_ANDROID_TV_API36`。三 AVD 仍 deferred；没有当前双节点证据要求扩容到三节点。当前集成线已具备可重复执行的双 Guest gate，但不代表完整 Device Finder LAN P2P 验收完成。
- **吸收状态：** `INTEGRATION_ABSORBED / INTEGRATION_CI_PASSED`。PR [#23](https://github.com/shua00/rebackmyphone3/pull/23) 以 squash 合并，集成分支提交 `061400695ee9d9a58b36532c1deb2aad30d1abf4`。仅吸收双 Guest workflow、`AndroidTvDualGuestUdpTest.java` 与 Debug-only `CHANGE_NETWORK_STATE` 权限，共 3 个文件；29 个实验分支提交未整体合并。合并后的精确集成 SHA 对应 Run [#52193892794](https://github.com/shua00/rebackmyphone3/actions/runs/52193892794)，completed/success，唯一 Job 全部步骤成功；Artifact ID `18008579377`，69,861 bytes，SHA-256 `2fe76ad4157b7262e138443a43ec6cf5cc3455d79fe036d12b1f5b44728bcfa9`。该 Artifact 再次确认两端 instrumentation `OK (1 test)`、DHCP `.111/.112`、624-byte SLL2 PCAP、8 packets captured / 0 dropped、四种 payload 及 `tapdftv0` / `tapdftv1` 接口标签，`TV_DUAL_GUEST_UDP_GATE=PASS`。
- **单 Guest 独立 gate 的处置：** 单 Guest workflow 与 `AndroidTvEthernetProbeTest.java` 未吸收到集成分支。PR 阶段两次单 Guest Job 均未进入 instrumentation：Guest ADB transport 未就绪、TAP `NO-CARRIER`、DHCP bind 失败；首次 Artifact 明确记录 QEMU 打开 `/dev/net/tun` 时 `Operation not permitted`。归类为 `ENVIRONMENT / HARNESS-PREFLIGHT`，不是 Android 断言失败。双 Guest instrumentation 已分别对两个 Guest 验证 Ethernet Network 与 `Network.bindSocket()`，因此本批不为重复覆盖保留失败的独立 gate。单 Guest 独立模块仍留在实验分支，待平台问题有明确修复证据后再单独评估。
- **代码与安全边界：** 本批仅触及实验分支 workflow、`app/src/androidTest/**` 与 `app/src/debug/AndroidManifest.xml`；主 Manifest、Release Manifest、生产 runtime 未修改。Debug-only 权限只服务 instrumentation NetworkRequest，不随 Release 合并权限。未安装到实体设备、未部署/重启服务、未运行 Armbian/真机验收。
- **感知/能耗审计：** workflow 在 CI 中一次性启动/终止 tcpdump、dnsmasq 与两个 disposable AVD；2 秒等待仅用于一次性抓包队列排空，不是应用运行时 timer/polling。没有新增手机常驻扫描、网络轮询、listener 或 multicast lock；没有设备 idle CPU/wakeup/traffic 或电池测量，因此不宣称 near-zero energy。
- **剩余边界：** 当前证明仅覆盖该 API36 Android TV AVD image、该 TAP/bridge/DHCP 拓扑、IPv4 双向 UDP 单播。尚未覆盖 Device Finder 生产发送/接收调用链、广播/组播发现、协议认证/ACK/分片/重试、Wi-Fi STA/AP/VPN/移动数据组合、OEM Android、后台保活、真实 RF 和功耗。

## 15.27 — Sender NetworkSnapshot reuse and 3-AVD extension boundary（2026-12-28）

- The SenderService follow-up now uses the common neutral NetworkSnapshot; Worker retains the complete immutable path list and obtains one snapshot per Offer/TCP-session attempt. A multi-path unit test asserts two independent path candidates survive the projection. This is a reusable data contract for future multi-peer and third-role scenarios.
- Gate 2 E4 remains a reusable independent-process capability. Its provider uses the per-attempt snapshot interface and fails if Worker regresses to old independent path/Network getters. The E4 harness and artifacts remain in the repository; no AVD test module was removed.
- The existing platform design's Sender/Receiver/Observer role model remains the intended 3-AVD extension. **3-AVD execution is still deferred and is not claimed complete.** The current host workflow still launches two fixed AVD serials; before a third guest is introduced, host orchestration must move to a role-to-serial map, dynamic per-role setup/cleanup and diagnostics, and a scenario-specific Observer contract.
- Do not add a third guest merely to raise device count. Require a distinct third-node scenario (e.g. observer/relay/multi-peer route behavior) and prove the dual-AVD gate cannot cover it. Keep each AVD capability as an independently selectable module with common preflight, role contract, diagnostics and cleanup.
- No physical device, OEM radio or power measurement is implied by this AVD evidence.


### 15.28 — Production SenderService Gate 2 and reusable two-role E4 foundation（2026-12-29）

- **Exact Integration code SHA:** `21bdb8000a408b23d07fe4e1f9547377efcf2585`. Build APK Run #4943 / ID `52372796170` 24/24 success; Gate 1+2 Run #230 / ID `52372796484` 1/1 success.
- **What the two-AVD capability now covers:** independent cold-boot Guests; direct UDP topology preflight; separate sender/receiver process roles; production Chat delivery/ACK and network-loss/callback-burst cases; production File Transfer discovery, authenticated pairing, TCP listener, foreground SenderService enqueue/queue, 64 MiB / 256 production chunks, receiver process restart after 8 durable chunks, final hash verification, Transfer OFF resource cleanup and Chat-after-OFF.
- **Reusable acceptance structure retained:** role-specific Debug services, explicit role/nonce/peer arguments, scenario-gated instrumentation, common AVD preflight, phase timing, per-role logcat/instrumentation capture, diagnostic artifacts and bounded cleanup. Gate 2 is additive; Gate 1 and direct UDP topology modules remain selectable and are not replaced by the file-transfer test.
- **3-AVD foundation:** the two-role E4 contract is reusable as the Sender/Receiver portion of a future Sender/Receiver/Observer scenario. The current host workflow still launches two fixed serials. A separate future batch must add role-to-serial mapping, dynamic Guest setup/cleanup, per-role network/process diagnostics, and a scenario-specific Observer contract. It must first state why a third Guest reveals a behavior that two cannot. **No 3-AVD execution or completed 3-AVD orchestrator is claimed.**
- **Code cost:** from Sender snapshot baseline a2d37e0 to the tested SHA, five test/harness/workflow files changed +207/-134 (net +73); production source delta 0. The new foreground role service and manifest declaration are Debug-only.
- **Energy / scope:** no production polling, recurring timer, scan, thread, socket, listener, multicast lock or wake lock was added. Instrumentation waits/status checks are test-only. No power measurements. No OEM STA/AP/VPN/hotspot/radio or physical-device claims. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.
