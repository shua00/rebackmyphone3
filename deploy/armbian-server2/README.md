# Armbian 最小部署包：server2.py

本目录中的打包脚本生成可复现 ZIP。包内包含 server2.py、build_identity.py、lan_p2p_core.py、lan_p2p_network_paths.py、requirements-lan-p2p.txt，以及 build_identity.json、只读预检工具、README、运行文件 SHA-256 清单和 manifest。不会打入 SQLite 数据库、上传文件、日志、密钥、systemd unit 或仓库其他 Python 模块。SV、RS、CH 各自保留独立 BUILD_VERSION；同一次源码构建共享 Git commit、GMT+8 构建时间和 dirty 状态。

## 运行条件

- Python **3.10 或更新版本**（网络路径模块使用 Python 3.10 类型语法）。
- 在目标机安装 requirements-lan-p2p.txt；当前列出 psutil>=5.9,<8。缺少 psutil 时接口枚举 fail-closed，不会猜测广播地址；正式部署仍应按依赖清单安装。
- 端口可通过环境变量覆盖：DF_HTTP_PORT（默认 8080）、DF_HEALTH_PORT（默认 8081）、DF_UDP_LISTEN_PORT（默认 8887）。HTTP 与 health 端口必须不同；所有端口必须为 1–65535。未设置时保持现有默认值。
- 入口 server2.py 必须与两个 lan_p2p_*.py 模块放在同一目录。
- 数据路径边界：track_history.db 与 uploads/logs、uploads/media 相对于进程 WorkingDirectory；chat_dedup.sqlite3 位于 server2.py 所在目录。这些是运行数据，不属于部署包。
- **隔离候选实例时必须同时隔离代码目录和 WorkingDirectory**：例如代码放 /opt/devicefinder-candidate/code，数据目录设为 /opt/devicefinder-candidate/data；不要把候选 WorkingDirectory 指向 /root，也不要把候选脚本放到 /root。这样候选 chat_dedup.sqlite3、track_history.db 和 uploads 都不会碰生产数据。

## 部署前审查（不得跳过）

1. 先在 Armbian 只读核对 systemctl cat devicefinder.service、systemctl show -p User -p WorkingDirectory -p ExecStart devicefinder.service、python3 --version、sha256sum /root/server2.py。不要先停服务。
2. 确认当前 service 的 ExecStart、WorkingDirectory、运行用户、环境变量和监听端口。尤其确认 track_history.db 与 chat_dedup.sqlite3 的实际位置。当前已知旧 unit 以 /usr/bin/python3 -u /root/server2.py 启动；不要假定 unit 有 WorkingDirectory。
3. **先备份** /root/server2.py、/root/chat_dedup.sqlite3（若存在）、track_history.db（按其真实位置）、uploads/（按其真实位置）和 /etc/systemd/system/devicefinder.service。SQLite 活跃数据库应使用 SQLite backup API 或在维护窗口停止服务后备份；不要仅复制正在写入的数据库文件。
4. 解压到临时暂存目录（例如 /opt/devicefinder-candidate/stage/），验证包内 SHA256SUMS、manifest.json、build_identity.json 与 ZIP SHA-256。运行时身份读取器还会核对当前组件 BUILD_VERSION 和源码 SHA-256；缺失或不匹配时身份状态为 unavailable/invalid，不会把环境变量或文件夹名称当成可信来源。创建独立目录 /opt/devicefinder-candidate/code 与 /opt/devicefinder-candidate/data；只将 server2.py、build_identity.py、build_identity.json、lan_p2p_core.py、lan_p2p_network_paths.py、requirements-lan-p2p.txt 和 armbian_candidate_preflight.py 放入 code。不要把数据库、uploads 或旧生产文件复制到候选目录。不得覆盖 /root/server2.py。
5. 在候选专用虚拟环境安装依赖（不要安装到系统 Python）：`python3 -m venv /opt/devicefinder-candidate/venv`，然后使用该 venv 的 pip 安装 `/opt/devicefinder-candidate/code/requirements-lan-p2p.txt`。接着运行 `/opt/devicefinder-candidate/venv/bin/python /opt/devicefinder-candidate/code/armbian_candidate_preflight.py --code-dir /opt/devicefinder-candidate/code --data-dir /opt/devicefinder-candidate/data --http-port 18080 --health-port 18081 --udp-port 18887`。该工具只检查路径、Python/psutil 和端口是否可绑定；不创建目录、不安装依赖、不启动进程、不打开数据库。预检 PASS 后，才进入另行授权的候选启动步骤。
6. 在独立端口/独立数据目录运行候选实例做启动、Ready、UDP 握手和停止测试。设置 DF_HTTP_PORT、DF_HEALTH_PORT 为经 ss 确认未占用的 TCP 端口；DF_UDP_LISTEN_PORT 默认 8887（当前旧服务监听 8888），仍须先确认 UDP 端口未占用。不得修改正式服务端口。
7. 候选验证通过、备份可恢复且用户另行明确授权后，才可安排维护窗口切换。切换时保留原有数据目录、环境变量、service 用户和 unit 语义；不要用包内文件替换数据库或凭据。

## 回滚原则

- 回滚前停止候选服务。
- 恢复原 server2.py、原 unit 和原环境配置；只在确有必要且经过一致性检查时恢复数据库备份。
- 保留故障现场日志，记录切换前后文件 SHA-256、服务状态和时间。
- systemctl daemon-reload 仅在 unit 文件确有变化时执行；本最小包本身不要求修改 unit。
- 未经用户单独批准，不执行部署、服务重启、数据库迁移或数据回滚。

## 打包与校验

在仓库根目录执行：

    python3 tools/package_server2_deploy.py --source-root . --output-dir dist
    unzip -l dist/server2-*-armbian-minimal.zip
    sha256sum -c dist/server2-*-armbian-minimal.zip.sha256

解压后在包目录执行：

    python3 -m py_compile armbian_candidate_preflight.py

    sha256sum -c SHA256SUMS
    python3 -m py_compile server2.py lan_p2p_core.py lan_p2p_network_paths.py

该包仅是候选部署载荷，不代表 Armbian 已通过 Stage 0。当前目标机仍运行旧版 v2.5.13-r1；候选包 Build Version 以包内 manifest.json 为准，不得未经批准直接安装。
