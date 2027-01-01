# Python 服务构建身份生成与独立升级

本说明适用于 RS（rescue2.py）、SV（server2.py）和 CH（chat.py）。三个组件保留各自独立的 BUILD_VERSION、PROTOCOL_VERSION 和发布节奏；build_identity.json 只统一同一次源码构建的来源信息，不合并组件版本，也不让服务彼此依赖。

## 1. 在 Windows / Termux 源码工作区生成身份清单

先进入完整 Git 工作区根目录，确认当前 HEAD 和工作树状态，再执行：

Windows PowerShell：

    python .\tools\generate_build_identity.py --source-root . --output build_identity.json

Termux / Linux：

    pkg install git python
    python tools/generate_build_identity.py --source-root . --output build_identity.json

生成器读取 Git HEAD、工作树 dirty 状态、当前 GMT+8 时间，并分别提取 SV / RS / CH 的 BUILD_VERSION 和源码 SHA-256。输出文件默认与三个服务脚本同目录。若 GITHUB_SHA 存在，生成器会要求它与工作区 HEAD 完全一致；不一致时拒绝生成。

正式发布应从精确 Git commit 的干净工作树生成，build_dirty 应为 false。开发/诊断构建允许 dirty=true，但必须保留真实状态，不得手工伪装为 false。

## 2. 独立组件升级

- 只修改 SV 时，只更新 server2.py 的版本和源码；RS、CH 版本保持原值。
- 只修改 RS 时，只更新 rescue2.py 的版本和源码；SV、CH 版本保持原值。
- 只修改 CH 时，只更新 chat.py 的版本和源码；SV、RS 版本保持原值。
- 修改完成后重新生成 build_identity.json。清单仍记录三个组件各自的版本与源码哈希；运行中的服务只核验自己的组件条目。
- 独立交付某个服务时，必须将该服务脚本、build_identity.py、build_identity.json 以及该服务原本需要的运行模块放在同一代码目录；不得依赖另外两个服务进程。
- Armbian SV 包由 tools/package_server2_deploy.py 自动生成身份清单，不要求先在仓库根目录写入 build_identity.json。

可通过 DF_BUILD_IDENTITY_PATH 指定清单绝对路径；未设置时，服务默认读取自身脚本同目录的 build_identity.json。

## 3. 运行日志状态解释

- verified：清单结构有效，Git commit、GMT+8 时间、dirty 类型、当前组件版本和当前组件源码 SHA-256 均通过校验。
- unavailable：未找到清单，或没有可验证的来源身份。
- invalid：清单损坏、字段格式错误、组件版本不一致或源码哈希不匹配。

unavailable / invalid 不阻止服务启动；但不能把该进程当作已验证来源的构建。不要通过手工设置 DF_GIT_COMMIT 等旧环境变量绕过校验。

## 4. 安全边界

生成清单不会启动、停止或重启任何服务，不修改数据库、端口、网络发现策略或协议。部署前仍需将代码目录、运行数据目录和日志目录按各服务原有边界隔离；不得把候选代码指向生产数据库或覆盖正在运行的服务。


## 5. RS / CH / SV 最小运行文件闭包（Batch 5C 静态审计）

审计基线：隔离候选分支 fix/source-identity-header-safety-20261213，HEAD 6a927db839ac344a77f39b84e5241a68294ed364。本节是对该候选源码的静态依赖/路径/端口审计，不代表独立安装包已生成或现场验证。

### 5.1 三个服务的共同运行时文件

- build_identity.py：构建身份读取与本组件源码哈希核验。
- build_identity.json：由同一 Git 源码构建生成的身份清单；必须与服务代码版本配套，不能从另一 Commit 复制。
- lan_p2p_core.py：标准库实现的 LAN P2P 协议、SQLite 持久化、ACK、分片和恢复原语。
- lan_p2p_network_paths.py：本机 IPv4 接口与显式广播地址枚举。
- 目标服务脚本本身（RS=rescue2.py、CH=chat.py、SV=server2.py）。

上述共享模块不构成服务进程间依赖。三者的 Python 运行闭包不需要复制另外两个服务脚本，也不需要同时启动另外两个服务。源码使用 Python 3.10 语法（例如 str | None）；独立部署基线应明确要求 Python 3.10+。

### 5.2 组件依赖与运行边界

| 组件 | 必需源码文件 | 可选能力 / 外部工具 | 默认监听与目标端口 | 默认持久化与日志 |
|---|---|---|---|---|
| RS | rescue2.py + 上述 4 个共同文件 | psutil 用于接口/广播枚举；Termux 运维菜单可选 adb、ip、arp、aapt/aapt2；Windows 管理员身份菜单才动态导入 rescue2_admin_identity.py 和 cryptography | TCP 接收端 9090；UDP 本机监听 8889；设备目标 UDP 默认 8888 | chat_dedup.sqlite3 默认脚本目录（DF_RESCUE_DB_PATH 可覆盖）；诊断日志默认脚本目录（DF_RESCUE_DIAG_LOG_PATH 可覆盖）；received_logs/ 相对当前工作目录 |
| CH | chat.py + 上述 4 个共同文件 | psutil 用于接口/广播枚举；代理模式额外需要可达的 SV HTTP/health 服务 | TCP Web 8082；独立模式 UDP 本机监听 8890；设备目标 UDP 默认 8888 | chat_history.sqlite3 默认脚本目录（DF_CHAT_DB_PATH 可覆盖）；诊断日志默认脚本目录（DF_CHAT_DIAG_LOG_PATH 可覆盖） |
| SV | server2.py + 上述 4 个共同文件 | psutil 用于接口快照/显式广播枚举；无其他 Python 第三方模块被本轮导入闭包审计确认 | TCP 业务 8080、独立 health 8081；UDP 本机监听 8887；设备目标 UDP 默认 8888 | track_history.db 与 uploads/logs、uploads/media 相对当前工作目录；chat_dedup.sqlite3 默认脚本目录；诊断日志默认脚本目录（DF_SERVER2_DIAG_LOG_PATH 可覆盖） |

端口均可通过源码中列明的 DF_* 端口变量调整；打包清单必须把监听端口与目标设备端口分开记录，不能将 UDP 8888 误记为这三个 Python 服务共同监听的端口。

### 5.3 CH 模式必须显式化

- DF_CHAT_MODE=standalone：不依赖 SV；CH 自己提供 Web UI、UDP listener、消息持久化与 P2P 恢复。
- DF_CHAT_MODE=proxy：必须连接配置的 SV HTTP 与 health endpoint；SV 不可达时启动失败。
- DF_CHAT_MODE=auto（默认）：启动时探测 SV，在线则进入 proxy，否则 standalone。模式在启动时确定，SV 后续掉线/恢复不会自动切换。
- 独立 CH 包/验收必须固定 DF_CHAT_MODE=standalone，避免机器上恰好有 SV 时测试悄悄变成代理模式。代理包则必须记录 DF_CHAT_SERVER2_URL 和 DF_CHAT_HEALTH_URL 的实际目标，并明确 SV 是外部服务依赖。

### 5.4 可选依赖的边界

- requirements-lan-p2p.txt 的 psutil>=5.9,<8 是完整 LAN P2P Path/多网卡发现能力的必需运行依赖，用于获取活动网卡及其显式广播地址。源码在缺少 psutil 时仍可导入/启动，但 Path 枚举会 fail closed，服务处于网络发现降级状态；不得把它描述为完整能力下的可选依赖。独立 RS/CH 部署必须先执行 `python -m pip install -r requirements-lan-p2p.txt`。
- RS 的 ADB、iproute2、net-tools、aapt/aapt2 仅服务于交互式设备管理/扫描能力，不是 RS HTTP/UDP listener 的 Python 硬依赖。Termux 可按需安装 android-tools、iproute2、net-tools。
- rescue2_admin_identity.py 只在 RS 管理员身份菜单路径动态导入；它依赖 cryptography，密钥保护器依赖 Windows DPAPI。非 Windows 默认路径 fail closed。不得把 requirements-rescue2-admin.txt 纳入 Termux/Armbian 基础依赖，也不得声称安装 cryptography 就能在 Termux 获得 DPAPI 能力。

## 6. 独立包设计约束与未决事项

1. RS、CH 最小包按 5.1 的五文件闭包构成；不要把数据库、运行日志、上传内容、密钥、ADB 工具或其他服务脚本打入源码包。
2. SV 最小包同样需要五文件闭包，但它另有主业务数据库、上传目录和媒体目录。当前 track_history.db 与 uploads/* 依赖当前工作目录；chat_dedup.sqlite3 固定在脚本目录。SV 还没有统一的数据库根目录环境变量。独立安装器在解决数据目录/迁移策略前，不得直接把代码目录移动到新位置并假定旧数据会自动沿用。
3. RS 与 SV 默认都使用名为 chat_dedup.sqlite3 的文件，默认位置是各自脚本目录；若两个脚本同目录运行，会共享同一个 SQLite 文件（receiver_scope 用于逻辑隔离）。独立包放入不同目录后会自然分开，但这会改变数据文件位置。部署/拆分时必须显式决定是保留共享文件还是迁移为独立文件，禁止静默新建空库导致 peer/outbox 身份丢失。
4. RS 的 received_logs/、SV 的 uploads/logs 和 uploads/media 是运行数据，不属于可覆盖的发布文件。发布/回滚必须保留并核对目录。
5. 本批未新增 RS/CH 打包器、未修改端口/DB 配置、未创建安装脚本，也未启动或停止任何服务。下一批若实施包生成，先增加文件闭包清单与路径/数据迁移测试，再做独立目录 smoke test；现场服务切换另需用户授权。


## 7. RS / CH 最小独立包生成（Batch 5D，2026-12-13）

候选实现分支：fix/rs-ch-minimal-packages-20261213；CI 验证 HEAD：68fbbff1767b6690e71161d025cc48ac96414ced。

### 7.1 包内容与约束

新增 tools/package_python_component.py，支持 --component RS|CH。每个 ZIP 严格包含对应服务脚本、build_identity.py、lan_p2p_core.py、lan_p2p_network_paths.py、build_identity.json、DEPLOYMENT_README.md、manifest.json、SHA256SUMS；不包含另一个服务脚本、SV、数据库、日志、uploads、received_logs、凭据或第三方 wheel。

manifest 记录组件/独立 BUILD_VERSION、Python 3.10 最低版本、配套 build_identity、每个运行文件 SHA256/size、可选 psutil 依赖和排除的数据类型。SHA256SUMS 覆盖 ZIP 内除自身以外的全部文件；旁置 .sha256 校验整个包 ZIP。ZIP 条目固定时间戳与排序，支持同一输入可重复生成。打包器在生成前检查 Git HEAD 与 GITHUB_SHA 一致（CI），并通过 build_identity.json 核验对应服务源码 SHA256。

psutil 不随包 vendoring；部署者可按需安装 requirements-lan-p2p.txt 所约束的 psutil>=5.9,<8。缺失时服务可能启动，但完整网卡/广播枚举能力不保证。CH 部署说明要求独立模式显式设置 DF_CHAT_MODE=standalone。RS 包不包含 Windows DPAPI 管理员身份可选模块，也不捆绑 ADB/ip/arp/aapt 工具。

### 7.2 CI 结果与候选产物

GitHub Actions Run #3556，Run ID 49086702054，HEAD 68fbbff1767b6690e71161d025cc48ac96414ced：10 个 job 成功，Android APK build job 按路径门禁跳过；Python 全套 729 passed / 2 skipped。RS/CH 包 job 的编译、单测、精确 ZIP 文件集、内部 SHA256SUMS、外部 ZIP sidecar 校验及 artifact 上传均成功。

| 包 | 独立组件版本 | ZIP SHA256 | Actions Artifact ID | Artifact ZIP digest |
|---|---|---|---:|---|
| RS | 20261126-1445 | 7ead35297dc41cd9f75a44efb00c8d3ff4a45ed1bfd7a791f73bde633d5ca7e7 | 16664214047 | 58c0f9a84456115adf7eac69315cadabb1e531c24ecad41b5e7914b0626d749b |
| CH | 20261122-P2P-r2 | 6fd5ab8214b6e871c8bc8a33a506b1945b5c28622f2ad466b021d44e47ebb69b | 16664986141 | 732daca3d8086087db4a6df66d0b92670a1386fcd81735b8e1a6b73eaf311c87 |

构建身份 build_dirty=false；build_time_gmt8=2026-12-13T16:23:36+08:00。Artifact 下载入口：
- RS：https://github.com/shua00/rebackmyphone3/actions/runs/49086702054/artifacts/16664214047
- CH：https://github.com/shua00/rebackmyphone3/actions/runs/49086702054/artifacts/16664986141

### 7.3 验收边界

本批完成自动化构建与归档完整性校验，不代表 Termux / Windows 现场部署或服务启动验收。未安装包、未迁移数据库、未启动/停止/重启现有服务；未更改 RS/CH/SV 运行端口、数据库 schema 或服务逻辑。RS 与 SV 的历史 chat_dedup.sqlite3 同目录共享关系仍需单独设计迁移；SV 数据根目录问题不属于本批。候选包不合入生产，生产 runtime 继续冻结，Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


### 7.4 最终候选说明修订与复验（2026-12-13）

为避免误解，RS 最小包 README 明确说明：本包排除了 rescue2_admin_identity.py 与 cryptography，因此 Windows DPAPI 管理员身份能力也不属于该最小包；不能仅凭宿主机是 Windows 就假定此可选能力可用。该说明和断言已在候选分支更新，并完成完整复验。

最终候选 HEAD：18cd10fd36e9cdbd7841e4c64be01c010e0cd7dd。Run #3558 / 49087003186：10 jobs success，Android APK build 按路径门禁 skipped；Python 729 passed / 2 skipped；RS/CH 包测试、构建、精确文件集、校验和上传通过。

最终 RS ZIP SHA256：a7ca4b2a969ae5e09d9b8e52bd4ba940adb99806678a711e32cb81c16b05db1f；Artifact ID 16664083730；Artifact ZIP digest 7fc9647402bacf43dba24c8fdeab83389a76171f74a03a49ed37a471112ab0e5。
最终 CH ZIP SHA256：6c44c51fc357b7878e1eea23f6c4ee2be8551b1ae4fee03070d3e48388f99aaf；Artifact ID 16664851611；Artifact ZIP digest 4ae49511da2c474204734e20a8527f8ad860408ffbf2648d2467be346590d845。
两包 build_dirty=false，build_time_gmt8=2026-12-13T16:27:02+08:00。最终下载入口：
- RS：https://github.com/shua00/rebackmyphone3/actions/runs/49087003186/artifacts/16664083730
- CH：https://github.com/shua00/rebackmyphone3/actions/runs/49087003186/artifacts/16664851611

本节 §7.2 的 Run #3556 是先前成功候选；最终交付引用以本节 Run #3558 / HEAD 18cd10fd 为准。


## 8. RS / CH 隔离临时目录启动验收（Batch 5E，2026-12-13）

候选分支：fix/rs-ch-minimal-packages-20261213；最终测试 HEAD：d6da312fadd9bab9fa4c7d2179cf32de69b2ad22。

### 8.1 验收覆盖

- CI 从当前候选 Commit 分别生成 RS / CH ZIP，并解压到两个全新的临时目录；两者使用各自独立的 TCP/UDP 端口、SQLite 文件、诊断日志和工作目录。
- RS 通过 DF_RESCUE_HEADLESS=1 启动真实 rescue2.py listener；HTTP /ready 必须 ready=true，独立 UDP listener 与 dispatcher 必须就绪。
- CH 固定 DF_CHAT_MODE=standalone，并将 server2 URL 指向不可用的 127.0.0.1:1；/ready 必须 ready=true 且 proxy_mode=false，证明该独立包启动不依赖 SV。
- 两个进程启动日志都必须包含 build_identity_status=verified；测试核对临时数据库和诊断日志确实在各自临时目录中生成。
- 分别发送 SIGTERM 并等待进程退出；TCP 通过 connect_ex 确认不再有 listener，UDP 通过重新 bind 确认端口释放。测试不连接、不停止、不重启现有用户服务，也不访问现有数据库目录。

### 8.2 CI 证据与产物

Run #3561 / 49088120286，候选 HEAD d6da312fadd9bab9fa4c7d2179cf32de69b2ad22：10 个 job success，Android APK build 按路径门禁 skipped；Python 全量 729 passed / 2 skipped。RS、CH 的隔离启动、Ready、身份 verified、优雅退出和端口释放均通过；Armbian SV 包任务也成功。

构建时间 2026-12-13T16:39:35+08:00，build_dirty=false。
- RS 版本 20261126-1445；ZIP SHA256 69104867c28c0f67fca92c051d9ec2cb3a370f55d925cc2a7185c03581270945；Artifact ID 16665515975；Artifact ZIP digest 91c2b381a568db83d77c7b9604baa571ca26989cd35c1f039629232e6f8be124。
- CH 版本 20261122-P2P-r2；ZIP SHA256 d645c38d9ff3079dc1f9f006aa142a3f4d5dc58051dcd56c423a13636ed70694；Artifact ID 16664934101；Artifact ZIP digest 3a0f8a3e19333f30569a3d4ec15a899f4f42d0cc4efa25525a84a34646a4e09c。

下载入口：
- RS：https://github.com/shua00/rebackmyphone3/actions/runs/49088120286/artifacts/16665515975
- CH：https://github.com/shua00/rebackmyphone3/actions/runs/49088120286/artifacts/16664934101

### 8.3 测试修正与边界

Run #3560 的第一次尝试暴露了验收脚本的 TCP 检查误判：HTTP 请求刚结束时，TIME_WAIT 可能使 bind() 失败，即使 listener 已关闭。该次失败不是服务运行故障。脚本随后改为 TCP connect_ex 探测 listener、UDP 重新 bind 检查 socket 释放；Run #3561 最终通过。

本批证明的是 GitHub Ubuntu runner 中临时目录的真实进程启动/Ready/退出，不等于 Windows PC、Termux 或 Armbian 现场部署验收。未安装候选包到任何现有服务目录，未迁移数据库，未触碰生产进程。候选未合入；生产 runtime 继续冻结，Stage 0 仍 IN_PROGRESS / NOT PASSED / NOT EXIT。


## 9. RS 数据库路径覆盖与身份连续性（WP2A，2027-01-01）

DF_RESCUE_DB_PATH 现由 rescue2.py 在初始化稳定 Peer ID 之前解析，且同一个解析结果同时供 PEER_NODE_ID 与全部 RS 持久化逻辑使用。

- 未设置 DF_RESCUE_DB_PATH：继续使用 rescue2.py 所在目录的 chat_dedup.sqlite3，与旧版本默认位置一致。
- 已设置：必须提供非空绝对文件路径；支持 ~ 展开，并规范化为真实绝对路径。
- 自动创建缺失的父目录；路径指向目录、变量为空、路径为相对路径或父目录不可用时，初始化明确失败，不回退到旧数据库。
- Peer ID、Peer/Path、去重记录、Outbox、ACK 与恢复状态必须继续使用同一个数据库文件。不同目录中的数据库保持独立；不按 IP 推断身份，不自动复制或合并数据库。

### 9.1 迁移现有数据库

迁移必须在 Rescue2 停止后执行。先备份旧数据库；若存在 SQLite -wal / -shm 文件，必须按 SQLite 安全备份流程处理，不能在服务运行时只复制主数据库文件。优先使用 SQLite Backup API；迁移后执行 PRAGMA integrity_check，并核对 lan_service_identity、Peer/Route、待发送 Outbox、收件人 ACK/分片 ACK 等状态。验证通过前保留原数据库和回滚路径。应用启动不会自动迁移、合并或清空旧库。

### 9.2 本轮授权边界

本轮仅实施 PC 数据库路径统一及自动化验证。Android Debug 固定签名暂不启用：不配置 CI Secrets、不生成或发布稳定签名密钥、不宣称不同 Debug APK 可覆盖升级。Release/Production 签名和 Production runtime 均不修改。WP2B 的可信重配对及旧 Outbox 收件人迁移仍需单独审批。
