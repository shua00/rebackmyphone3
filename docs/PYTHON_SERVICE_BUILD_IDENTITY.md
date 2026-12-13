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

- requirements-lan-p2p.txt 的 psutil>=5.9,<8 用于获取活动网卡及其显式广播地址。源码在缺少 psutil 时仍可导入/启动，但接口枚举返回空；因此它是服务启动的软依赖，却是完整多网卡定向广播能力的推荐运行依赖。不能把“进程能启动”表述为“网络发现能力等价”。
- RS 的 ADB、iproute2、net-tools、aapt/aapt2 仅服务于交互式设备管理/扫描能力，不是 RS HTTP/UDP listener 的 Python 硬依赖。Termux 可按需安装 android-tools、iproute2、net-tools。
- rescue2_admin_identity.py 只在 RS 管理员身份菜单路径动态导入；它依赖 cryptography，密钥保护器依赖 Windows DPAPI。非 Windows 默认路径 fail closed。不得把 requirements-rescue2-admin.txt 纳入 Termux/Armbian 基础依赖，也不得声称安装 cryptography 就能在 Termux 获得 DPAPI 能力。

## 6. 独立包设计约束与未决事项

1. RS、CH 最小包按 5.1 的五文件闭包构成；不要把数据库、运行日志、上传内容、密钥、ADB 工具或其他服务脚本打入源码包。
2. SV 最小包同样需要五文件闭包，但它另有主业务数据库、上传目录和媒体目录。当前 track_history.db 与 uploads/* 依赖当前工作目录；chat_dedup.sqlite3 固定在脚本目录。SV 还没有统一的数据库根目录环境变量。独立安装器在解决数据目录/迁移策略前，不得直接把代码目录移动到新位置并假定旧数据会自动沿用。
3. RS 与 SV 默认都使用名为 chat_dedup.sqlite3 的文件，默认位置是各自脚本目录；若两个脚本同目录运行，会共享同一个 SQLite 文件（receiver_scope 用于逻辑隔离）。独立包放入不同目录后会自然分开，但这会改变数据文件位置。部署/拆分时必须显式决定是保留共享文件还是迁移为独立文件，禁止静默新建空库导致 peer/outbox 身份丢失。
4. RS 的 received_logs/、SV 的 uploads/logs 和 uploads/media 是运行数据，不属于可覆盖的发布文件。发布/回滚必须保留并核对目录。
5. 本批未新增 RS/CH 打包器、未修改端口/DB 配置、未创建安装脚本，也未启动或停止任何服务。下一批若实施包生成，先增加文件闭包清单与路径/数据迁移测试，再做独立目录 smoke test；现场服务切换另需用户授权。
