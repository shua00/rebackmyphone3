# 源码头部与构建身份规范

- 规范编号：ENG-SOURCE-IDENTITY-01
- 状态：**候选实现完成（Batch 1–4）；生产未合入；Batch 5 现场验证待完成**
- 适用范围：Android 应用源码、Python 独立服务（RS / SV / CH）、构建脚本、CI 与测试证据
- 权威位置：生产仓库 `shua00/rebackmyphone3` / `feature/lan-p2p-v2-only`
- 本规范只定义工程约定；不改变协议、运行时行为、部署方式或版本兼容性。

## 1. 目标与基本原则

让源码文件、构建产物、运行进程和测试证据能够相互核对，回答：哪个组件、来自哪个源码提交、由什么构建产生、当前是哪一次运行、证据对应哪个产物？

必须区分五种身份，不得互相替代：

1. **Source Identity（源码身份）**：仓库相对路径、文件内容、Git Commit。
2. **Component / Semantic Version（组件与语义版本）**：组件简称、人工维护的组件版本标签、协议版本。
3. **Build Identity（构建身份）**：构建版本、构建时间、Git Commit、工作树是否 dirty。
4. **Runtime Identity（运行身份）**：每次进程启动生成的实例 ID，以及实际加载的构建身份和关键配置指纹。
5. **Test Evidence Identity（测试证据身份）**：被测产物 SHA256、源码 Commit、Build Identity、组件/设备/环境、测试时间、结果和原始日志。

文件头中的日期不能证明产物构建时间；构建版本不能单独证明源码 Commit；Commit 不能区分同一源码的不同构建配置；Runtime Instance ID 不能替代构建身份；CI 通过不能替代真机验收。

## 2. 现有机制：保留项与职责边界

### 2.1 `unify_headers.py`

保留其双层头部设计：

- 第一层是机器维护的简洁元数据：标题、文件职责、组件标识、协议/兼容边界、最近有意义的变更摘要。
- 第二层是人工维护的架构说明、运行约束、扩展边界和必要历史说明；自动化工具不得覆盖或重写这一层。
- 保留 `extra_meta`、有限条数的近期变更记录、迁移识别、备份/恢复能力。
- 保留先预览再写入的工作方式；任何批量操作必须先 dry-run，并审查完整 diff。

不再沿用静态全局构建批次/修改时间冒充每个文件真实变更时间的方式。工具的配置身份应从 basename 迁移到**仓库相对路径**；扫描、重复检测、报告、备份恢复均以规范化相对路径为主键。遇到路径不在清单、路径重复、头部结构不确定或备份冲突时，默认报告并停止该文件写入，不猜测。

### 2.2 `BuildInfo.java` 与 Gradle

保留 `BuildInfo.java` 作为 Android 的协议版本和人工语义标签入口：

- `PROTOCOL_VERSION` 仍是 Android 协议版本的权威常量。
- `CUSTOM_TAG` 仍承载人工维护的语义版本标签。
- `BUILD_VERSION` 继续组合 Gradle 自动生成版本与人工标签。
- Gradle 现有 GMT+8（`Asia/Shanghai`）构建时间生成机制予以保留。

构建 Commit、dirty 状态和构建时间等可复现身份由 Gradle/CI 自动注入，不再在多个 Java 类里复制手工常量；不得创建第二套与 `BuildInfo` 竞争的协议版本来源。源码头部不写最终 Commit SHA，避免自引用和每次提交都需要改写源码。

### 2.3 Python 独立服务

RS（`rescue2.py`）、SV（`server2.py`）、CH（`chat.py`）保留各自独立的版本和部署节奏。统一的是日志字段名和证据格式，不是强迫三个服务共用一个版本号，也不引入服务间运行时依赖。

已有的 RS / SV 启动版本输出和组件日志前缀予以保留；在此基础上逐步补齐 CH 的版本身份。组件构建信息必须在启动日志和结构化诊断事件中可见。

## 3. 组件简称登记

简称仅用于文件头、日志、测试报告和文档索引；正式文件路径、类名、API、协议字段仍使用完整名称。简称不得作为设备身份、Peer ID 或协议值。

### 3.1 文件 / 组件命名空间

| 简称 | 对应对象 | 职责 |
|---|---|---|
| TS | `app/src/main/java/com/example/devicefinder/TrackingService.java` | Android 后台服务、定位/保活与网络生命周期协调 |
| BI | `app/src/main/java/com/example/devicefinder/BuildInfo.java` | Android 协议版本与人工语义标签入口 |
| RS | `rescue2.py` | PC 救援、设备调试及独立 LAN 服务 |
| SV | `server2.py` | PC 同步、管理和消息服务 |
| CH | `chat.py` | 独立/代理双模式 Web 对讲 |

### 3.2 Android 架构职责命名空间

| 简称 | 对应对象 | 职责 |
|---|---|---|
| LH | `LanPathLifecycle` | 完整 Path Snapshot / Generation 生命周期协调 |
| RG | `LanChatPathRegistry` | Peer×Path Route 注册表 |
| DG | `LanDispatchGate` | 发送授权与路径撤销的并发边界 |
| AR | `AckIngressReceipt` | ACK 入站时捕获的精确路由/监听器身份凭据 |

若类名或文件路径调整，必须先更新本表及引用；不允许复用已登记简称指向不同对象。新增简称必须有稳定职责和实际跨文件引用价值，避免为每个类机械造缩写。

## 4. 文件头规范

### 4.1 推荐字段

关键文件的机器元数据层按实际适用性选择字段：

- 文件/组件名称与一句话职责。
- Component Alias（如 TS / RS / SV / CH / BI）。
- Protocol（仅当文件确实参与协议语义）。
- Compatibility / Runtime Boundary（仅记录长期有效且可验证的边界）。
- Last Meaningful Change：该文件最近一次有意义的源码变更日期，明确标注时区（统一 GMT+8）；不得因运行头部脚本而刷新。
- Recent Changes：仅记录该文件实际发生的近期重要变更，保留有限条数；完整历史由 Git 和 CHANGELOG 承担。

不是每个文件都必须拥有全部字段。小型工具类使用精简头部；关键生命周期、协议、持久化和构建入口文件才保留更完整的架构说明。头部内容必须可由当前源码或权威设计文档核实，过期描述应标为历史/待核实，不得继续作为当前事实。

### 4.2 时间语义

- `Last Meaningful Change`：源码/职责的实际变更时间，不是脚本运行时间，不是构建时间。
- `Build Time GMT+8`：每次构建由构建系统生成。
- `Runtime Started At`：每次进程启动记录。
- Git Commit 时间：以 Git 元数据为准。

统一格式需显式标注 GMT+8 或采用 ISO 8601 偏移量 `+08:00)。不得混用本地时间、UTC 和未注明时区的时间。

### 4.3 自动工具安全要求

后续改造 `unify_headers.py` 时必须满足：

1. 配置键为仓库相对路径，路径分隔符规范化；不以 basename 作为唯一身份。
2. 默认只读审计 / dry-run；真正写入必须显式选择，并输出将改动的路径和 diff。
3. 只触碰受控的第一层元数据，不覆盖第二层人工说明。
4. 重复运行具备幂等性：输入不变时第二次运行零 diff。
5. 备份和恢复按相对路径精确定位；多同名文件不能互相覆盖或被误恢复。
6. 对未知文件、重复配置、解析失败、历史格式歧义和备份冲突 fail closed，生成报告，不自动猜测。
7. 只在目标文件确实发生有意义的源码变更时更新其 Last Meaningful Change / Recent Changes；不得把一次全仓扫描视为全仓文件均已修改。
8. 支持单文件预览和小范围白名单；禁止默认全仓批量重写。
9. 自动化测试覆盖路径冲突、同名文件、双层头部保留、备份恢复、异常中断、幂等和零改动 dry-run。

## 5. 统一构建身份字段协议

Android 与 Python 组件逐步输出以下同名字段；字段缺失时明确标为 unavailable，不得伪造或从文件头推测。

| 字段 | 含义 | 来源 / 生成时机 |
|---|---|---|
| `component` | TS / RS / SV / CH 等稳定组件标识 | 组件常量 |
| `build_version` | 组件构建/语义版本 | Android BuildInfo / Python 现有版本配置 |
| `protocol_version` | 协议版本 | 组件现有协议常量 |
| `git_commit` | 精确源码 Commit | CI / 构建时注入 |
| `build_time_gmt8` | 构建时间（GMT+8） | Gradle / CI / Python 构建流程 |
| `build_dirty` | 构建工作树是否含未提交修改 | 构建时 Git 检查；正式验收构建应为 false |
| `runtime_instance_id` | 本次进程实例 ID | 每次进程启动生成，不持久复用 |
| `config_fingerprint` | 关键有效配置的稳定指纹 | 运行时计算；不得记录密钥或敏感配置明文 |

字段可在结构化诊断事件中使用 snake_case；普通启动日志也应清晰输出同等信息。日志不得泄露密钥、认证材料、完整聊天内容或其他敏感数据。

Python 服务仍可单独启动、升级、回滚。它们无需彼此导入版本模块，也不要求与 Android 同时发布。若未来提取公共构建工具，只允许构建期复用，不得形成运行时互相依赖。

## 6. 测试证据绑定规则

每份验收证据至少绑定：

- 仓库、分支、精确 Git Commit。
- 组件和构建版本、协议版本、构建时间、dirty 状态。
- 实际测试产物的单文件 SHA256（例如 APK 必须计算 APK 文件本身，不能用 ZIP artifact 的 SHA256 代替）。
- 运行实例 ID（适用时）、设备型号/API/网络场景或 Python 主机/OS。
- 测试起止时间（GMT+8）、测试步骤/场景、结果、关键日志位置。
- CI Run / Job / Artifact ID（若由 CI 产生）。

证据必须明确区分源码静态审计、单元测试、CI 构建、服务集成、真实 LAN、真机和生产部署。候选 CI 成功不等于真机验证；不同 Commit、不同 APK 或不同 Python 文件不得共用同一份通过结论。

## 7. 实施顺序与门禁

本规范批准记录后，实施仍按独立批次进行，不把规范记录视为源码改造授权：

1. **Batch 1 — 工具只读审计**：梳理 `unify_headers.py` 的全部目标路径、配置、调用方式、备份结构和现有头部；建立完整相对路径清单；实现前先形成 dry-run 设计与测试用例。
2. **Batch 2 — 头部工具最小改造**：路径键、只读审计、幂等、精确备份/恢复和 fail-closed；不批量刷新旧头部。
3. **Batch 3 — 构建身份注入**：先审计 Gradle `AUTO_BUILD_VERSION` 生成链，再补 Android 的 Git Commit / dirty / build time；随后为 RS、SV、CH 分别补齐一致启动字段。
4. **Batch 4 — CI 与证据绑定**：校验构建身份字段、APK 单文件 SHA256、Python 组件身份和测试报告；缺字段或 dirty 状态不符合正式构建要求时给出明确失败原因。
5. **Batch 5 — 真实运行验证**：验证 Android 与 RS/SV/CH 的独立部署、日志可区分性、旧版本兼容和现场证据关联。

每批必须小范围提交、测试、完整 CI 后再进入下一批。不得因本规范而新增第三方运行时依赖，不得改变 LAN 协议、数据库 schema、网络发现策略、服务启动关系或部署配置。生产 runtime 保持冻结；任何运行时代码修改都必须先在隔离候选分支完成审计、测试和证据验证，并另行取得明确授权。

## 8. 当前审计基线与未完成事项

本规范来自对生产权威分支 `d5ef781d866989c2202f5b48b41764bd644a02f0` 及隔离候选分支 `909f454d02095236f4b276ae276db234464d4dbd` 的静态文件审计。审计确认：

- 现有双层头部、`extra_meta`、有限历史、备份/恢复、`BuildInfo.java` 和 Gradle GMT+8 时间生成值得保留。
- `unify_headers.py` 当前配置以 basename 为键，静态目标构建批次/修改时间可能制造错误时间信息；尚未完成路径级改造。
- Android `BuildInfo.java` 保留 `PROTOCOL_VERSION`、`CUSTOM_TAG`、`BUILD_VERSION` 的职责；构建 Commit / dirty 状态尚待核实并接入。
- RS、SV 已有独立版本常量和启动版本输出；CH 尚未具备同等统一构建身份字段。
- TS / RS / SV / CH / BI 与 LH / RG / DG / AR 简称在本规范登记；正式代码仍以完整名称为准。

以上均为静态审计结论，不代表本规范涉及的工具、构建身份或 CI 改造已经实施或通过测试。


## 9. 候选实现与验证记录（2026-12-13）

本节记录隔离候选分支的实施状态，不改变生产权威分支的代码状态，也不构成生产运行时合入或部署授权。

### 9.1 工具与文件头门禁

- Batch 1 只读审计完成：24 个配置目标均存在；以仓库相对路径作为唯一配置键；发现 server2.py 与 AndroidManifest.xml 是旧混合头部，迁移时必须保留原说明层。
- Batch 2 安全改造完成：路径校验、精确嵌套备份/恢复、排斥符号链接、独占备份创建、单文件原子替换、预检失败时不写源码；新增 7 项安全测试。
- Batch 3 进一步收敛：默认执行 --audit，只读分类头部结构；--dry-run 和 --apply 必须显式提供构建批次及 per-file JSON manifest。manifest 只列出本次确实发生有意义源码变更的文件，每个文件分别提供 change_time（GMT+8）和 change_summary；未列出的文件保持不变。恢复操作也必须显式 --apply。
- 不再允许单一全局时间/摘要套用到全部 24 个文件。没有准确的逐文件变更事实时，不创建 manifest，不执行源码头部刷新。
- 候选 CI 已验证 24 个目标的只读结构审计；server2.py 和 AndroidManifest.xml 仍标记为 legacy-mixed，尚未执行迁移写入。

### 9.2 Build Identity 实施

- Android Gradle 继续生成原有 AUTO_BUILD_VERSION，并额外注入完整 git_commit、build_dirty、ISO 8601 GMT+8 build_time_gmt8、构建配置 SHA-256 指纹；BuildInfo.java 作为 TS 的统一字段出口。
- TrackingService 启动日志输出 TS build identity，并复用既有 serviceInstanceId 作为 runtime_instance_id；未增加协议字段、数据库 schema 或第三方运行时依赖。
- RS / SV / CH 各自保留独立版本与部署节奏；各自启动日志输出相同字段集合，使用各自的随机进程实例 ID，以及只包含非敏感有效配置项的配置指纹。
- Python 构建 Commit、构建时间和 dirty 状态通过 DF_GIT_COMMIT、DF_BUILD_TIME_GMT8、DF_BUILD_DIRTY 显式注入；没有注入时必须输出 unavailable，不得用脚本启动时间或源码文件修改时间伪造构建时间。

### 9.3 CI 与产物证据

- 候选 Run #3525（Commit f67483046157f530888e25925860d130a6fd349b）完整成功，包含 Android Debug 单测、Debug APK、Slim Release APK、Python/跨平台验证及 Armbian 包任务。
- Android Artifact ID 16661328506；Debug APK：516,776 bytes，SHA-256 c80d15d7030437769489eda28324a66bed4b46150d7c4082f7da4f98a3de9763；Slim Release APK：351,911 bytes，SHA-256 1195e6da824b3d9bb31ef89c6515767bf7e8f31fa3908a88f84fcd57978937b7。两个哈希已从 ZIP 内各自 APK 单文件重新计算核对，与 Artifact 中的 build-identity.txt 一致。
- 两个 APK 均绑定 Commit f67483046157f530888e25925860d130a6fd349b、build_dirty=false、组件 TS、协议 v2；Debug 与 Slim 的构建时间和配置指纹分别记录，不能互相替代。
- 后续 Run #3530（候选 HEAD e9420117c5cfce9af27e608e56b28cff7d2b770c）完整成功：Python 721 tests、2 skipped；跨平台 Socket / server2 / Rescue2 / 三节点验证和 Armbian 包成功。Android Build 按路径门禁跳过，因为该提交未修改 Android 构建输入；Android 构建证据由 Run #3525 提供。

### 9.4 尚未完成的门禁

- 尚未根据逐文件真实变更时间和摘要生成 per-file manifest；24 个源码文件没有被批量刷新，两个 legacy-mixed 头部也没有被实际迁移。
- 尚未完成 RS / SV / CH 在目标 Windows、Termux、Armbian 环境中的实际启动日志核对；未注入上述 DF_BUILD_* 环境变量的部署会如实显示 unavailable。
- 尚未完成 Android 真机与 PC 服务的独立部署验证、旧版本兼容验证和现场证据关联。
- 生产权威分支仅允许本规范/治理状态的文档更新；候选运行时代码尚未合入、未部署。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


### 9.5 失败修复与最终候选 CI（Run #3532）

- Run #3531 在新增的实际启动日志测试中发现 chat.py 的 _build_identity_fields() 使用 re.fullmatch()，但文件缺少 import re。这是可复现的运行时 NameError，不是测试假失败。
- 候选分支已在 Commit 5b8925250353e11003a61cdd8f68030deee667d0 补齐 import re；新增 smoke test 分别加载 RS/SV/CH 模块，写入各自诊断日志，并验证组件、Commit、GMT+8 构建时间、runtime_instance_id 与 config_fingerprint。
- Run #3532（ID 49081154444）完整 success。Python 全量测试 722 passed / 2 skipped；Python source-header 只读审计成功；Windows Socket Binding、server2 Windows lifecycle、Rescue2 Windows/Ubuntu、三节点 Windows/Ubuntu、Armbian 最小包全部成功。Android Build 按路径门禁 skipped（该提交只修复 Python chat.py 和测试，没有 Android 构建输入变更）。
- 本轮没有刷新任何源码文件头，也没有创建 .header_backup；没有部署 RS/SV/CH 或 Android APK。生产 runtime 仍冻结。


### 9.6 Python 共享构建清单与独立组件版本（Batch 5A，2026-12-13）

- 隔离候选分支 fix/source-identity-header-safety-20261213；候选 HEAD：fa7d90ce87bcaccc674827302475bbf78a8db4ca。
- 保留 RS / SV / CH 各自独立的 BUILD_VERSION、协议版本和发布节奏；统一构建身份不合并组件版本。清单以 components.RS/SV/CH 分别记录每个组件的版本、源码文件名和 SHA-256。
- 新增共享读取模块 build_identity.py。三个服务的启动身份函数通过该模块读取 build_identity.json；清单包含 schema_version、Git commit、GMT+8 构建时间、dirty 状态及逐组件版本/源码哈希。运行时校验清单格式、Commit、时间、dirty 类型、组件版本和当前服务源码 SHA-256。
- 运行状态增加 build_identity_status：verified 表示清单和当前组件源码匹配；清单缺失输出 unavailable；清单损坏或版本/哈希不匹配输出 invalid。可用 DF_BUILD_IDENTITY_PATH 指定清单路径；默认读取服务脚本同目录的 build_identity.json。
- Armbian SV 最小包增加 build_identity.py 与 build_identity.json，SHA256SUMS 覆盖共享读取模块和身份清单；manifest 同时保留独立 RS/SV/CH 版本与源码哈希。数据库、上传目录、日志和密钥仍不进入包。
- 候选 Run #3547（ID 49084142740）完整 success，候选 Commit fa7d90ce87bcaccc674827302475bbf78a8db4ca。Python 全量测试 723 passed / 2 skipped；只读头部审计、Windows server2 Ready/UDP 握手/优雅停止、Stage 0 三服务隔离监听、Windows Socket Binding、Rescue2 Windows/Ubuntu、三节点 Windows/Ubuntu、Armbian 包测试/构建/校验均通过。
- Armbian 包：Build Version 20261212-ports-r7；Git Commit 与候选 HEAD 一致；build_time_gmt8 2026-12-13T15:54:38+08:00；build_dirty=false；ZIP 内包 SHA-256 7d4761928989eb9b8c94c6a250ee426a37d29f5b1a7364bdb1c75c0b84477e1d；CI Artifact ID 16663288238（Artifact ZIP digest 92d8b85d05ab1738b0166c2520dc08c62a1a9fad9eb1024e6f1ca7951953ba32）。
- 同次 CI 因 workflow 文件变化也执行 Android 构建，Debug / Slim Release 均成功。Artifact ID 16663602718；Debug 20261213-1555-V2520，SHA-256 a1466c3422c4fb6e7c28b04b73245fe2a54988eef65fe7b5908dfdfbe23bda46；Slim 20261213-1556-V2520，SHA-256 d2a5cac7547e4b82fc61f3a55c3a4dbc73d26dab58182a611d31ff0a8412f4d1。两者均绑定同一候选 Commit、build_dirty=false；本次 Android 构建不是 Python 运行时验证。
- Batch 5A 只证明候选代码和 Armbian SV 包的自动化构建/测试；没有在 Armbian、Windows 或 Termux 现场部署，没有启动/升级现有 PC 服务，也没有验证 RS/CH 独立部署包。Windows/Termux 的清单生成和启动入口仍待 Batch 5B；真机与现场部署门禁仍未完成。
- 本批没有修改生产 runtime。候选代码未合入、未部署；Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT，生产 runtime 继续冻结。



### 9.7 Windows / Termux 构建身份生成器（Batch 5B，2026-12-13）

- 隔离候选分支 fix/source-identity-header-safety-20261213；候选 HEAD：6a927db839ac344a77f39b84e5241a68294ed364。
- 新增 tools/generate_build_identity.py，供 Windows、Termux 和普通 Git 工作区生成同一 schema 的 build_identity.json。生成器读取当前 Git HEAD、GMT+8 时间、完整工作树 dirty 状态，并逐一提取 RS/SV/CH 的独立 BUILD_VERSION、源文件路径和 SHA-256。
- 生成器验证 GITHUB_SHA（若存在）必须与工作区 HEAD 完全相等；拒绝非 Git 工作区、无效 Commit 或非 +08:00 时间；写入采用同目录临时文件、fsync 和原子替换。dirty 检测排除生成器自身输出文件，避免重复运行把自身输出误判为源码修改；生成文件加入 .gitignore。
- Armbian package builder 已改为复用该生成器，不再维护第二份组件版本/源码哈希提取逻辑。Windows workflow 新增 generator 专项测试；Ubuntu 与 Windows 均执行临时 Git 仓库、干净/dirty、单组件版本更新、Commit mismatch 和时间格式测试。
- 候选 Run #3554（ID 49085054851）完整 success，HEAD 6a927db839ac344a77f39b84e5241a68294ed364。Python 全量测试 726 passed / 2 skipped；Windows build identity generator 3/3 passed；Windows server2 lifecycle、Socket Binding、Rescue2 Windows/Ubuntu、三节点 Windows/Ubuntu、Armbian package 测试/构建/校验全部成功；Android Debug/Slim 构建也成功。
- Armbian SV 包：Build Version 20261212-ports-r7；Commit 6a927db839ac344a77f39b84e5241a68294ed364；build_time_gmt8 2026-12-13T16:05:07+08:00；build_dirty=false；包内 ZIP SHA-256 f63df9cfdbbd7b2c6ff6737893027e0b05f5a97ad6334738b18f909f8e1a9746；Artifact ID 16663808515；Artifact ZIP digest bfd541d5cdfbc06dd62c1df3cc371695ce81223106fac91cf38a39da373a6e69。
- Android 同次构建：Artifact ID 16663927188；Debug 20261213-1605-V2520，SHA-256 11fc22a95735f9f24dcd5e548502c098a0dff527d326ee3dcca6a67113c99dee；Slim 20261213-1607-V2520，SHA-256 e24fa940fe7b2f28c2b84c65aba85e00c70d90c03fccd2c1c66ecf7402aa05f2；两者 Commit 一致且 build_dirty=false。
- 已有 Windows 自动化证明生成器在 Windows Git/Python 环境可用；Termux 尚未进行真实设备执行或部署。没有部署到 Windows/Termux/Armbian，没有重启 PC 服务，也没有 RS/CH 独立包的现场验证。Termux 现场运行、目录权限和设备实际 Git/Python 版本仍需核对。
- Batch 5B 仅完成通用清单生成、Windows/Ubuntu 自动化和 Armbian SV 包复用；生产 runtime 未修改，候选未合入、未部署。Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT，生产 runtime 继续冻结。


### 9.8 RS / CH / SV 依赖闭包与数据边界审计（Batch 5C，2026-12-13）

- 静态审计候选分支 fix/source-identity-header-safety-20261213，HEAD 6a927db839ac344a77f39b84e5241a68294ed364。共同运行文件闭包为目标服务脚本 + build_identity.py + 配套 build_identity.json + lan_p2p_core.py + lan_p2p_network_paths.py；LAN P2P 核心模块仅使用 Python 标准库，不需要另外两个服务进程。
- 确认 Python 3.10+ 语法基线。psutil 是接口/广播能力的软依赖，不是服务 import/start 的硬依赖；缺失时网卡枚举为空，发现能力不能视为等价。
- RS：TCP 9090、UDP listener 8889、设备目标 UDP 8888；DB 默认脚本目录 chat_dedup.sqlite3，可由 DF_RESCUE_DB_PATH 覆盖；诊断日志可配置；received_logs/ 相对当前工作目录。ADB/ip/arp/aapt 为交互式运维可选工具。管理员身份模块只在菜单路径动态加载，cryptography + Windows DPAPI 仅 Windows 专属，Termux 不纳入基础依赖。
- CH：TCP Web 8082、独立 UDP listener 8890、设备目标 UDP 8888；DB 默认脚本目录 chat_history.sqlite3，诊断日志可配置。standalone 不依赖 SV；proxy 依赖 SV HTTP/health；默认 auto 会启动时探测并固定模式。独立部署必须显式 DF_CHAT_MODE=standalone。
- SV：TCP 8080/8081、UDP listener 8887、设备目标 UDP 8888；主业务 DB track_history.db 和 uploads/* 相对当前工作目录，P2P DB chat_dedup.sqlite3 在脚本目录。当前尚无统一 SV 数据根目录配置，打包器不得移动代码后假定数据自动迁移。
- RS 与 SV 在同一目录部署时默认共享同一个 chat_dedup.sqlite3 文件；分目录包会改变默认共享关系。拆分必须明确数据保留/迁移方案，不得静默创建空库。
- 仅完成静态审计与治理文档记录；未生成 RS/CH 包、未修改运行代码/依赖/端口/DB schema/workflow，未部署、未重启服务。现场验证与 Stage 0 门禁仍未通过；生产 runtime 继续冻结。详细矩阵见 docs/PYTHON_SERVICE_BUILD_IDENTITY.md §5–6。


### 9.9 RS / CH 最小独立包生成与 CI 证据（Batch 5D，2026-12-13）

- 候选分支 fix/rs-ch-minimal-packages-20261213，CI HEAD 68fbbff1767b6690e71161d025cc48ac96414ced；新增 tools/package_python_component.py 与 tests/test_python_component_package.py，workflow 增加 RS/CH 独立包 job。
- RS、CH 包分别只带对应服务脚本、build_identity.py、lan_p2p_core.py、lan_p2p_network_paths.py、build_identity.json、部署说明、manifest、SHA256SUMS。manifest 绑定独立版本、构建身份与逐文件 hash；内部 SHA256SUMS 和外部 ZIP sidecar 均由 CI 校验。ZIP 条目固定排序和时间戳。
- CH 独立包要求 DF_CHAT_MODE=standalone。psutil 作为可选/推荐依赖不 vendoring；Termux 基础包不包含 Windows DPAPI 组件或第三方 ADB 工具。数据库、日志、uploads、密钥均不进入包。
- Run #3556 / 49086702054：10 jobs success，APK job 按路径门禁 skipped；Python 729 passed / 2 skipped；RS/CH 包内容、哈希、可重复性和上传成功。RS ZIP SHA256 7ead35297dc41cd9f75a44efb00c8d3ff4a45ed1bfd7a791f73bde633d5ca7e7，Artifact 16664214047；CH ZIP SHA256 6fd5ab8214b6e871c8bc8a33a506b1945b5c28622f2ad466b021d44e47ebb69b，Artifact 16664986141。
- 仅生成候选包并完成 CI；未安装、部署或切换现有服务，不等同现场验收。候选未合入，生产 runtime 冻结，Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。详情见 docs/PYTHON_SERVICE_BUILD_IDENTITY.md §7。


### 9.10 RS / CH 包最终候选复验与能力边界澄清（2026-12-13）

- 最终候选 HEAD 18cd10fd36e9cdbd7841e4c64be01c010e0cd7dd；Run #3558 / 49087003186：10 jobs success，Android APK build 按路径门禁 skipped；Python 729 passed / 2 skipped；RS/CH 包精确文件集、SHA256 和 artifact 上传通过。
- README 已澄清 RS 最小包不包含 rescue2_admin_identity.py 和 cryptography，因此 Windows DPAPI 管理员身份功能在此包中不可用（不仅仅是 Termux 不可用）。
- 最终 RS ZIP SHA256 a7ca4b2a969ae5e09d9b8e52bd4ba940adb99806678a711e32cb81c16b05db1f，Artifact 16664083730；最终 CH ZIP SHA256 6c44c51fc357b7878e1eea23f6c4ee2be8551b1ae4fee03070d3e48388f99aaf，Artifact 16664851611。Artifact digests 分别为 7fc9647402bacf43dba24c8fdeab83389a76171f74a03a49ed37a471112ab0e5 和 4ae49511da2c474204734e20a8527f8ad860408ffbf2648d2467be346590d845。
- 该复验只刷新候选包说明和测试；不构成现场安装/运行验收，生产 runtime 仍冻结，Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。



### 9.11 RS / CH 临时目录启动与身份/端口退出验收（Batch 5E，2026-12-13）

- 候选分支 fix/rs-ch-minimal-packages-20261213，最终 HEAD d6da312fadd9bab9fa4c7d2179cf32de69b2ad22。新增工具化临时目录验收：解压 RS/CH 最小包到分离目录，使用隔离 TCP/UDP 端口、DB 与诊断日志启动实际服务进程。
- RS headless listener 必须通过 HTTP /ready；CH 强制 DF_CHAT_MODE=standalone，将 SV URL 指向不可用地址，仍须 Ready 且 proxy_mode=false。两者诊断日志均要求 build_identity_status=verified。
- 退出门禁：SIGTERM 后进程退出；TCP connect_ex 不再连接成功，UDP 端口可重新 bind。测试只操作临时目录，不触碰现有服务和数据。
- Run #3561 / 49088120286：10 jobs success，Android APK job 按路径门禁 skipped；Python 729 passed / 2 skipped；RS/CH isolated startup/ready/verified/shutdown 全通过，Armbian SV package job 也成功。
- RS ZIP SHA256 69104867c28c0f67fca92c051d9ec2cb3a370f55d925cc2a7185c03581270945，Artifact 16665515975，Artifact digest 91c2b381a568db83d77c7b9604baa571ca26989cd35c1f039629232e6f8be124。CH ZIP SHA256 d645c38d9ff3079dc1f9f006aa142a3f4d5dc58051dcd56c423a13636ed70694，Artifact 16664934101，Artifact digest 3a0f8a3e19333f30569a3d4ec15a899f4f42d0cc4efa25525a84a34646a4e09c。
- 构建时间 2026-12-13T16:39:35+08:00，build_dirty=false。Run #3560 首次失败是测试脚本将 TCP TIME_WAIT 误判为 listener 未释放；改为 connect_ex 探测后，Run #3561 通过。
- 此证据仅覆盖 Ubuntu CI 的临时目录实际进程启动与关闭，不代表 Windows/Termux/Armbian 现场部署。未安装/迁移/重启任何现有服务，候选未合入，生产 runtime 冻结，Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。
