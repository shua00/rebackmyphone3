# PR #19 / Stage-0 选择性吸收审计（2026-12-25）

## 结论

**第一批基线核对与源码分类已完成；本批不吸收任何运行时代码，不合并 PR #19。**

当前应继续把 `integration/device-finder-mainline` 作为唯一日常集成工作分支。PR #19 的 Stage-0 源分支与集成分支历史和文件状态差异很大，不能通过整分支合并或覆盖式复制来处理。已识别出少量值得进入下一批逐项验证的独立验收资产。

## 基线核对

- 集成分支存在：`integration/device-finder-mainline`。
- 本次 compare 返回的集成分支端点：`418917157a56a562c2baade18ff642b67e080894`（与本次已知的 26.13 文档提交一致）。
- 生产权威分支：`feature/lan-p2p-v2-only`。
- integration 对 production 的比较状态为 `diverged`；接口报告 ahead=469、behind=272，merge-base=`6d48010604b84ab0e2e235f703e82c1efdaed69c`，production endpoint=`ed42ae9a216b3831399e77370d24f48460813aaf`。
- 该比较是分叉历史，不可把 ahead 数量解释为“尚未进入生产的 469 个待合入功能”。后续如需量化差异，必须基于 merge-base、文件内容和功能证据分开核对。
- PR #19 仍为 Draft/Open/Unmerged。其描述明确要求内部审计、选择性保留，不做整分支自动合并，不触碰生产部署。

## PR #19 / Stage-0 源分支关系

- 源分支：`test/stage0-cross-platform-faults-20261218`。
- PR 描述给出的文档源 SHA：`4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；代码等效 CI SHA：`da36a6bf371ea9db638de4d018b9bed48cb891fe`，对应 Run #4100 / 50282226214（PR 描述记录 9 success、Android build skipped）。
- 与 integration 的 ref compare 也显示历史分叉（ahead=1407、behind=733、merge-base=`3f48995e857212dd42b94063f9e2e398511f8161`）。此结果同样不能用于整分支合并判断。
- PR #19 文件清单横跨 Android 运行时、测试、Python 服务、CI workflow 和历史文档；需要按文件/语义审计。

## 文件与功能分类

### A. 已被集成分支当前实现取代：不复制旧实现

已对以下关键文件在 integration 与 Stage-0 源分支的内容做逐文件核对，均不相同：

- `TrackingService.java`：integration 版本约 682 KB，Stage-0 源分支约 827 KB。当前 integration 已包含后续 Network/Path/Listener/ACK 生命周期实现及 Gate1 双 AVD 证据。不得用 Stage-0 版本整体覆盖。
- `LanChatStore.java`：两边均有独立演进；当前 Outbox、ACK、分片持久化与目标准入已由 integration 当前实现及 N4/N5/N6 验收覆盖。不得整体回退。
- `LanPathLifecycle.java`、`LanChatPathRegistry.java`：源分支与 integration 均有差异；保留当前 Path Generation、Listener Lease、Peer×Path 结构，不从旧分支整文件替换。
- `lan_p2p_core.py`、`rescue2.py`、`server2.py`：源分支版本与 integration 版本大小和内容均不同。当前 Python 服务已有后续端口隔离、运行生命周期及 CI 约束；不复制旧服务文件。仅允许针对可复现缺口做最小补丁。
- `.github/workflows/build.yml`：integration 已有后续完整 Build、双 AVD 拓扑和稳定诊断 Artifact 流程。不能用 Stage-0 workflow 覆盖。

### B. 值得进入下一批逐项验证的独立验收资产

以下文件在 integration 分支未找到同路径文件，Stage-0 源分支存在，具备候选价值，但**本批不直接吸收**：

1. `tests/test_server2_posix_shutdown_lifecycle.py`
   - 动态分配隔离端口；启动独立 server2 子进程；验证 health/UDP dispatcher Ready；发送 POSIX 信号；检查 TCP/UDP listener 释放及 SQLite integrity。
   - 候选价值：补足 Python server2 在 POSIX 下的真实子进程关闭/资源释放验收。
   - 下一批门槛：核对当前 server2 shutdown contract、端口环境变量、退出码与 CI 平台；修正与当前实现的差异后，在 Linux CI 独立运行。

2. `tests/test_server2_windows_lifecycle.py`
   - Windows 原生子进程组、CTRL_BREAK、HTTP/health/UDP listener、Peer HELLO/ACK challenge、SQLite 路径与 UDP socket 释放。
   - 候选价值：补足 Windows 原生生命周期和 UDP peer 握手的端到端覆盖。
   - 下一批门槛：确认当前 Windows runner 支持的 signal/端口策略；改为无固定端口冲突的动态隔离端口；单独运行并检查清理。

3. `tests/test_stage0_listener_isolation.py`
   - 包含 Windows UDP ICMP Connection Reset 配置契约、非 Windows 不变性、可配置隔离 UDP 端口的子进程验证。
   - 候选价值：补足 Windows UDP listener 行为与端口隔离契约。
   - 下一批门槛：核对当前 `lan_p2p_core.py` 实际 socket 配置和端口来源；只保留当前实现仍缺失的断言，避免重复测试或把 mock 契约当作真实 Windows 运行证据。

注意：integration 已有 `tests/test_rescue2_udp_receiver_process_restart.py`，且 Android 双 AVD N6 已证明接收 Service 进程死亡后的 SQLite 分片恢复；这不能替代上面针对 Python server2 POSIX/Windows 进程关闭的测试，也不能反过来声称这些 Stage-0 测试已经由 N6 覆盖。

### C. 仅作历史证据，不覆盖当前治理文档

- Stage-0 源分支的 `docs/GOVERNANCE_MASTER.md` 与 integration 版本内容不同；`docs/WORKSTREAM_REGISTER.md` 在 Stage-0 源分支不存在。
- 生产权威文档仍以 `feature/lan-p2p-v2-only` 上的治理文档为准；集成分支继续维护其自身工作记录。
- Stage-0 审计文档可作为历史风险证据，不能整体替换当前治理主文档、工作流登记或当前验收矩阵。

## 验收覆盖同步判断

本次没有运行时功能吸收，因此不触发 Android 双 AVD 新 Gate。下一批若吸收 Python server2 lifecycle / Windows UDP listener 相关测试，验收分工应为：

- Linux CI：POSIX SIGTERM/SIGINT、listener 释放、SQLite integrity。
- Windows CI：CTRL_BREAK、真实 UDP peer challenge、socket 释放、SQLite 路径/完整性。
- 双 Android AVD：不适合证明 Python server2 的 Windows/POSIX 进程信号语义；无需为了形式统一增加重复 AVD 测试。
- 真机：本批无新增硬件验收需求。

## 本批执行边界与完成状态

- 只读核对 GitHub 分支、PR 元数据、文件列表、关键源码文件和 CI 资产。
- 未修改 Android/Python 运行时代码。
- 未运行或宣称运行 Stage-0 候选测试。
- 未更新 production branch。
- 未合并或关闭 PR #19。
- 未部署、构建或安装 APK。

**状态：** `BATCH_1_BASELINE_VERIFIED / PR19_FILE_LEVEL_TRIAGE_DONE / NO_RUNTIME_ABSORPTION / POSIX_WINDOWS_SERVER2_TESTS_CANDIDATES_FOR_NEXT_BATCH / PRODUCTION_UNTOUCHED / PR19_DRAFT_OPEN_UNMERGED`


---

## 2026-12-25 当前 integration HEAD 勘误与续审记录

> 本节追加于原始批次记录之后。上文基线 SHA `418917157a56a562c2baade18ff642b67e080894` 是历史快照，不再代表当前 integration。不要删除历史记录；以本节及累计台账为当前复核入口。

### 当前快照

- 当前 integration：`integration/device-finder-mainline`
- 当前审计 HEAD：`69a035faad62d96dd06499d46d29d7de0b2d80d0`
- 生产权威分支：`feature/lan-p2p-v2-only`；两分支历史分叉，不能按 ahead/behind 数量推断待吸收功能。
- PR #19 仍为 Draft/Open/Unmerged；只允许逐项选择性审查，不整分支合并。
- 本节由累计审计台账 `DEVICE_FINDER_CUMULATIVE_AUDIT_LEDGER_20261225.md` 继续维护。

### 对上文 Python 生命周期描述的正式勘误

上文 A 类中“当前 integration Python 服务已有后续端口隔离、运行生命周期及 CI 约束”的概述不准确，撤回该表述。对当前 HEAD 的源码复核结果：

- `server2.py` SHA `72b4709d5a78583af022e0e034a161dc44978d91`：HTTP/UDP 端口仍是固定常量；恢复 Worker 使用 `Event.wait(1.0)`；Worker 和 supervisor 仍是无限循环；没有统一 Stop Event。
- `rescue2.py` SHA `018cb187a811c0ffe89ed58e1fec23bf09648ed4`：仍使用固定监听端口；没有候选 Stage-0 Stop Event/端口环境变量组合。
- `chat.py` SHA `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c`：仍使用固定监听端口；没有统一 Build Identity 和 Stop Event。
- 当前 integration 没有 Stage-0 候选中的 `DF_HTTP_PORT`、`DF_HEALTH_PORT`、`DF_UDP_LISTEN_PORT`、`_V2_STOP_EVENT`、deadline-aware recovery supervisor。
- 当前恢复 Worker 每秒扫描是现状，不等于事件驱动近零空闲调度。

Stage-0 Cross-Platform 分支的端口隔离、Stop Event、deadline-aware worker 和三服务进程测试是候选成果，不是当前 integration 已有能力。候选本身也有缺陷：server2 调用 `supervise_recovery_worker()` 时没有传入 Stop Event，supervisor 可能在停止后重新启动 Worker；Build Identity 在该分支也只接入 Rescue2，尚非三服务统一能力。详见累计台账 §6。

### 记录规则

所有后续发现、纠正和分支处置以累计台账中的稳定 ID 追加；旧结论被推翻时写入更正记录，不覆盖或遗忘历史证据。