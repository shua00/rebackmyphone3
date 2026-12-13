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
