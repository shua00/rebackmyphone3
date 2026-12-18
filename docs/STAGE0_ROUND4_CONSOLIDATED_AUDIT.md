# Stage-0 第 4 轮：集中审计与修复设计

日期：2026-12-18  
仓库：`shua00/rebackmyphone3`  
隔离分支：`test/stage0-cross-platform-faults-20261218`  
PR：[#15](https://github.com/shua00/rebackmyphone3/pull/15)（Draft / Open / 未合并）  
本轮性质：只读审计、证据归并、修复设计；不修改运行时代码。

## 1. 治理边界

- 生产权威分支 `feature/lan-p2p-v2-only` 保持冻结。
- 不触碰生产服务的 8080、8081、8888，不停止/重启现有服务，不读写生产数据库。
- 不部署、不安装 APK、不执行 Armbian 现场 smoke。
- PR #15 仍只作为隔离候选证据；本轮不合并、不改变其 Draft 状态。
- 第 3 轮 Armbian `chat.py` sender process restart 实机测试继续标记为 `DEFERRED`，不记为通过。
- CI Run #4100 的 Android Build Job 为 skipped；没有新 APK，不能记为 Android build pass。

## 2. 审计基线与证据身份

| 项目 | 精确身份 | 结论 |
|---|---|---|
| PR #15 | `test/stage0-cross-platform-faults-20261218` → `test/stage0-three-service-e2e-20261218` | Draft/Open/未合并 |
| 最终代码/测试 SHA | `da36a6bf371ea9db638de4d018b9bed48cb891fe` | Run #4100 精确验证的代码提交 |
| PR 当前 HEAD | `a8bdd232e18ec8820958ebefc4af65a5a816bd84` | docs-only 后续提交；不可误称 Run #4100 直接验证了该 docs commit |
| CI | [Run #4100](https://github.com/shua00/rebackmyphone3/actions/runs/50282226214) | completed；10 success、1 skipped、0 failure；全部 jobs 到终态 |
| Python | Run #4100 | 769 tests / 2 skipped |
| Windows Stage-0 E2E | Run #4100 | 6 tests / 1 skipped |
| Armbian 包 | Artifact `17220227459` | 123,735 bytes；Build Version `20261212-ports-r7`；SHA-256 `23a382f894f88c75efb282892a3504db7bd573e64c8bf74e24766653d6bc3382` |
| Android APK | Run #4100 | Build Job skipped；无新 APK |

## 3. 已有证据可确认的能力

1. Windows 三服务独立进程 E2E 已覆盖 `server2.py`、`chat.py`、`rescue2.py` 的独立启动、健康检查、UDP bind、认证 Peer×Service 路由、双向消息/ACK、sender restart 后 Outbox 恢复、rescue2 离线/恢复补投、server2 restart 后路由重建，以及隔离 SQLite/原数据库不污染。
2. Windows UDP ICMP reset 规避已进入三个 Python 服务的 listener 初始化：`configure_udp_listener_socket()` 在 Windows 使用 Winsock `WSAIoctl(SIO_UDP_CONNRESET)`，非 Windows 返回且不改变原路径。
3. WSAIoctl 参数单测已由 Run #4097 修正为真实断言；Run #4100 延续通过。
4. Linux CI 对真实隔离 `server2.py` 子进程分别发送 SIGTERM、SIGINT，验证 Ready、退出码、服务实际拥有的 TCP/UDP listener 端口释放和 SQLite `PRAGMA integrity_check`。
5. Armbian 最小包构建与校验通过。包内只含 server2 运行文件、依赖清单、只读 preflight、README、manifest 与校验和；不包含数据库、上传目录、日志、密钥或 systemd unit。
6. 以上是 CI/隔离进程证据，不等于 Armbian 主机部署、systemd 生命周期、Android 真机网络或无线多路径验收。

## 4. 本轮发现与风险分级

### R4-WIN-01 — WSAIoctl 初始化失败时 socket 清理/监听恢复不一致

**级别：P2（候选代码健壮性，未证明现场故障）**

静态调用点复核发现：
- `chat.py: udp_listener()` 与 `server2.py: udp_listener()` 在建立 socket 后、进入 try/finally 之前调用 `configure_udp_listener_socket()`。
- 若 Windows WSAIoctl 失败并抛出 OSError，socket 不会经过该函数的 finally close；异常也可能直接退出 listener 线程，绕过原有 bind/recv 异常重试逻辑。
- `rescue2.py` 在 try/finally 内调用配置函数，失败时仍会走 finally 关闭 socket，并由外层异常路径记录/重试。

**设计建议（本轮不实施）：**
1. 三个 listener 统一将 socket option/configuration、bind、启动 dispatcher 放在同一 try/finally 生命周期内。
2. 配置失败必须保持 fail-closed（不得在未成功配置的 Windows socket 上假装保护已启用），同时保证 socket 一定关闭。
3. 保留各服务既有重试节奏与 READY 语义；不新增后台线程、无限轮询或协议行为。
4. 增加故障注入：模拟 WSAIoctl 失败，断言 socket close、Ready 不发布、诊断可见、按既有服务策略恢复；不得弱化断言。

### R4-WIN-02 — Windows ICMP reset 目前缺少真实 Winsock 行为级回归

**级别：P2（证据缺口）**

现有单测 mock WSAIoctl 并断言 socket handle、control code、DWORD disabled value 和 buffer length；Windows 三服务 E2E 验证配置代码可随进程启动，但没有确定性触发“向关闭 UDP 端口发送后，后续 recv 不再收到 WSAECONNRESET”的真实 Winsock 行为。

**设计建议（本轮不实施）：**
- 在 Windows 专项 job 增加 loopback UDP 行为测试：使用真实 socket 调用配置函数，向本机未监听 UDP 端口触发 Port Unreachable，再验证 listener/接收循环仍存活且可接收后续有效 datagram。
- 对照组可验证未配置时的系统行为，但若 OS/CI 不稳定，不以对照组作为唯一断言；配置组必须明确证明后续有效 datagram 能到达。
- 该测试与当前三服务 E2E 分开，避免把平台 socket 行为误判成业务路由失败。

### R4-OPS-01 — systemd unit 与真实 Armbian 主机行为尚未验收

**级别：Stage-0 阻断门槛 / DEFERRED**

仓库递归文件树中没有可供审计的 systemd `.service` unit；部署包 README 明确说明包不携带 unit。Run #4100 只证明 Linux CI 子进程对 SIGTERM/SIGINT 的处理，不证明现场 unit 的 `User`、`WorkingDirectory`、`ExecStart`、`Restart`、`RestartSec`、`KillSignal`、`TimeoutStopSec`、`EnvironmentFiles`。

**处理原则：**
- 当前用户暂不方便远程操作 Armbian 主机，因此现场 sender restart 测试保持 DEFERRED。
- 不要求用户现在操作，不通过猜测补齐 unit 内容。
- 将来恢复时先只读采集 `systemctl cat devicefinder.service` 和指定 `systemctl show` 属性；任何 stop/restart、候选启动、部署或数据迁移仍需单独授权。

### R4-PKG-01 — 最小包是部署载荷，不是完整服务安装器

**级别：P2（边界说明，不是当前缺陷）**

打包脚本只封装 server2 运行所需文件及 preflight/元数据，排除数据库、uploads、日志、密钥和 systemd unit；这符合当前“最小候选载荷、与运行数据分离”的安全边界。它不提供可直接替换现场 unit 的服务安装器，也不能单独证明现场路径/权限/端口正确。

**设计建议：**
- 保持最小包边界，不在本轮把 unit 或数据库打入包。
- 后续若需要 systemd 模板，应作为单独、显式审查的候选资产，先对照现场 unit，不自动覆盖。
- 包验收继续要求 manifest、逐文件 SHA-256、ZIP SHA-256、包内容白名单和可复现性。

### R4-ANDROID-01 — Android 多路径首发与 primary-loss 语义是独立开放风险

**级别：独立架构风险，不属于本轮三服务进程修复**

既有风险台账已明确：固定目标且已有 secondary RouteBinding 时，secondary 单播/fallback 有测试；空目标首发仍使用 primary broadcast，primary Listener 未 bind/publish 时 secondary Listener 健康也不会自动接管 Outbox egress。不能将固定目标 failover 测试等同于 secondary-only 首发或 primary-loss promotion 已验证。

**设计建议：**
- 不在 Stage-0 Python 三服务批次中混改 Android 路由/协议。
- 后续独立建立 characterization matrix：primary positive control、secondary-only peer、primary bind failure + secondary ready、首次广播/窗口、固定目标 secondary 单播、ACK 与 Outbox 最终状态。
- 先确定语义与用户可见行为，再决定是否需要 runtime 修复；保持 discovery window / late-recipient 规则不变，除非另有明确批准。

## 5. 集中修复顺序（仅设计，不代表已授权实施）

| 顺序 | 工作 | 进入条件 | 验收证据 |
|---|---|---|---|
| 1 | R4-WIN-01 三 listener 初始化异常安全统一 | 单独批准候选代码修改 | WSAIoctl failure injection；socket close；READY/重试语义；三服务完整 CI |
| 2 | R4-WIN-02 真实 Windows UDP ICMP reset 行为测试 | Windows loopback 测试可稳定运行 | 配置后 ICMP 不杀死接收循环，后续有效 datagram 成功到达；完整 CI |
| 3 | R4-PKG-01 包内隔离启动/import smoke 补强（可选） | 不改变包内容白名单 | 只从解压包运行，隔离 code/data/ports；import、Ready、shutdown、SQLite integrity |
| 4 | R4-OPS-01 Armbian unit/host gate | 用户方便时提供只读 unit 信息；现场操作另行授权 | unit 属性审计、隔离候选进程测试；真实主机 sender restart 另列证据 |
| 5 | R4-ANDROID-01 Android 多路径语义审计 | 单独建立 Android 候选审计批次 | 正反对照测试 + 代表性真机证据 |

## 6. 第 4 轮结论

- 本轮只读集中审计已完成；未发现足以支持现在修改生产运行时的证据。
- 发现一个值得先修的候选健壮性问题：chat.py/server2.py 的 Windows socket 配置异常路径没有纳入 socket finally 生命周期；建议下一批先在隔离候选修复并补故障注入。
- 真实 Windows ICMP reset 行为测试仍是证据缺口，不应由 mock 单测或三服务启动通过替代。
- systemd/Armbian sender restart 保持 DEFERRED；不得把 CI package、POSIX subprocess 或 Windows E2E 说成现场通过。
- Android secondary 首发/primary-loss 是独立风险，不混入本轮修复。
- Stage 0 总状态仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`；本轮结束不触发生产同步、PR 合并或部署。

