# Armbian 最小部署包：server2.py

本目录中的打包脚本生成可复现 ZIP。包内只包含 server2.py、lan_p2p_core.py、lan_p2p_network_paths.py、requirements-lan-p2p.txt，以及 README、运行文件 SHA-256 清单和 manifest。不会打入 SQLite 数据库、上传文件、日志、密钥、systemd unit 或仓库其他 Python 模块。

## 运行条件

- Python **3.10 或更新版本**（网络路径模块使用 Python 3.10 类型语法）。
- 在目标机安装 requirements-lan-p2p.txt；当前列出 psutil>=5.9,<8。即使缺少 psutil，网络接口枚举会 fail-closed，但正式部署仍按依赖清单安装。
- 入口 server2.py 必须与两个 lan_p2p_*.py 模块放在同一目录。
- 运行目录还会使用既有 track_history.db、入口目录内的 chat_dedup.sqlite3，以及相对运行目录的 uploads/logs、uploads/media。这些是运行数据，不属于部署包。

## 部署前审查（不得跳过）

1. 先在 Armbian 只读核对 systemctl cat devicefinder.service、systemctl show -p User -p WorkingDirectory -p ExecStart devicefinder.service、python3 --version、sha256sum /root/server2.py。不要先停服务。
2. 确认当前 service 的 ExecStart、WorkingDirectory、运行用户、环境变量和监听端口。尤其确认 track_history.db 与 chat_dedup.sqlite3 的实际位置。当前已知旧 unit 以 /usr/bin/python3 -u /root/server2.py 启动；不要假定 unit 有 WorkingDirectory。
3. **先备份** /root/server2.py、/root/chat_dedup.sqlite3（若存在）、track_history.db（按其真实位置）、uploads/（按其真实位置）和 /etc/systemd/system/devicefinder.service。SQLite 活跃数据库应使用 SQLite backup API 或在维护窗口停止服务后备份；不要仅复制正在写入的数据库文件。
4. 解压到独立候选目录（例如 /opt/devicefinder-candidate/），先安装依赖并验证包内 SHA256SUMS、manifest.json 与 sha256sum。不得覆盖 /root/server2.py。
5. 在独立端口/独立数据目录运行候选实例做启动、Ready、UDP 握手和停止测试。当前代码默认端口与正式服务冲突；未完成端口隔离配置前，不允许在生产目标机同时启动候选服务，也不要擅自修改生产端口。
6. 候选验证通过、备份可恢复且用户另行明确授权后，才可安排维护窗口切换。切换时保留原有数据目录、环境变量、service 用户和 unit 语义；不要用包内文件替换数据库或凭据。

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

    sha256sum -c SHA256SUMS
    python3 -m py_compile server2.py lan_p2p_core.py lan_p2p_network_paths.py

该包仅是候选部署载荷，不代表 Armbian 已通过 Stage 0。当前目标机仍运行旧版 v2.5.13-r1；本候选包 Build Version 为 20261211-1915-r4，不得未经批准直接安装。
