# U-28 第七阶段：三个 Python 服务真实恢复 worker 集成验证

日期：2026-12-17

## 1. 目标与固定范围

目标是在不修改生产运行时代码的前提下，验证 U-28 endpoint provenance/pinning 风险是否能经过三个服务自己的真实恢复 worker 走到 UDP 发送端，而不只是通过 core helper 或测试代码模拟服务层调用。

固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。

测试分支：`audit/lan-p2p-third-party-package-20261217`。

本批只增加审计测试、专用 GitHub Actions workflow、触发标记与审计文档。没有修改 `chat.py`、`rescue2.py`、`server2.py` 或 `lan_p2p_core.py` 的生产实现。

## 2. 测试实现

测试文件：`tests/test_u28_recovery_worker_integration.py`。

专用 workflow：`.github/workflows/u28-recovery-worker-integration.yml`。

每个服务模块都从临时目录副本导入，SQLite 数据库和诊断日志均放在独立临时目录。测试启动实际的：

- `chat.py::_retry_deferred_v2_peer_recoveries()`
- `rescue2.py::_retry_deferred_v2_peer_recoveries()`
- `server2.py::_retry_deferred_v2_peer_recoveries()`

服务 worker 实际执行其恢复事件队列、`scan_recovery_peer_snapshot()`、`process_recovery_work_batch()` 与该服务自己的 `_resume_pending_v2_for_peer()`。测试包装器只记录 scan/resume 的进入情况；resume wrapper 委托原始服务函数执行，并断言实际回调的 peer 与 snapshot endpoint。

竞态由 scan helper 已有的 `due_peer_loader` 注入点确定性制造：先读取旧 active/due Peer，再把 Peer 当前 endpoint 更新到 B，并置为 suspect、lease expired；随后让真实 worker 继续完成 snapshot、批处理和恢复发送。发送端使用真实项目 packet/fragment sender，接收端使用本机 UDP loopback。

## 3. 测试覆盖

最终拆分为 6 个独立 unittest：

| 服务 | 正向控制 | 竞态场景 |
|---|---|---|
| chat.py | active endpoint A 收到短消息 + 8 个分片 | endpoint B 未验证时收到短消息 + 8 个分片 |
| rescue2.py | active endpoint A 收到短消息 + 8 个分片 | endpoint B 未验证时收到短消息 + 8 个分片 |
| server2.py | active endpoint A 收到短消息 + 8 个分片 | endpoint B 未验证时收到短消息 + 8 个分片 |

每个场景检查：
- 实际收到 1 个 `chat.message` 和 8 个 `chat.fragment`；
- 消息 ID 和包类型匹配预期；
- 数据报只到预期 endpoint；
- 实际服务 `_resume_pending_v2_for_peer()` 被调用，peer 与传入 endpoint 与 snapshot 一致；
- 正向控制 endpoint A 保持 active；
- 竞态 endpoint B 仍为 suspect，lease 已过期，`peer_endpoint_matches()` 不把 B 认作 active route。

## 4. 首轮失败与测试边界校准

- Run [50088635216](https://github.com/shua00/rebackmyphone3/actions/runs/50088635216)：测试 harness 使用随机 ephemeral UDP 端口。服务 worker 的生产入口会检查 `is_supported_peer_udp_port()`，随机端口不在协议允许端口集内，因此 worker 正确拒绝进入 resume dispatch；6 个子场景均没有发送数据报。
- Run [50089241936](https://github.com/shua00/rebackmyphone3/actions/runs/50089241936)：加入 scan/resume 进入点诊断后，观察到 scan 被反复调用但 resume callback 没有进入，确认是测试端口不满足服务端口准入，不是生产代码回归。
- 修正只发生在测试 harness：接收端改用默认协议允许端口 8887/8888；未放宽生产端口准入，也未改任何运行时逻辑。
- Run [50089543585](https://github.com/shua00/rebackmyphone3/actions/runs/50089543585)：端口校准后，聚合的 6 个 service/scenario 子场景成功。
- 最终确认进一步将 6 个场景拆成 6 个独立 unittest，并增加断言，明确验证每个真实服务 resume callback 的 peer 和 snapshot endpoint。

上述失败属于 harness 配置校准过程。它们揭示并确认服务入口的 supported-port gate 确实生效，不应被误记为 U-28 生产行为反例。

## 5. 最终 CI 证据

最终 workflow run：[50089711341](https://github.com/shua00/rebackmyphone3/actions/runs/50089711341)。

- head SHA：`4b1eae1f1457d74deac3600d33435134f54fb03a`
- event：`push`
- branch：`audit/lan-p2p-third-party-package-20261217`
- final status/conclusion：`completed / success`
- Python：3.13.18
- `py_compile`：`lan_p2p_core.py`、`chat.py`、`rescue2.py`、`server2.py`、integration test 全部成功。
- unittest：6 tests，全部通过；`Ran 6 tests in 0.804s / OK`。
- 六个独立测试均为 `ok`：三个服务各自的 active endpoint 正向控制，以及各自的 short + fragment endpoint-change race。
- 唯一 Job 的 checkout、Python setup、compile、test、artifact upload、post-job cleanup 全部成功。
- 日志 Artifact：[u28-worker-integration-log](https://github.com/shua00/rebackmyphone3/actions/runs/50089711341/artifacts/17132287674)，Artifact ID `17132287674`，SHA-256 `4187d051f12cfcb4436830ac361d59457e93dcb83abe0c19f7d2e9b1f1430041`，保留至 2026-12-31。

## 6. 结论与证据边界

U-28 已在三个 Python 服务的真实恢复 worker 路径上得到一致复现：

1. 旧 active/due scan 结果与后续新 suspect/expired endpoint snapshot 组合；
2. 三个真实 worker 都进入自己的 `_resume_pending_v2_for_peer()`；
3. 短消息与分片恢复都向新 endpoint B 发送；
4. B 发送时仍未通过 active lease 验证；
5. active endpoint A 正向控制正常，未发现测试修复破坏该路径。

因此 U-28 从“core helper loopback 已复现”升级为“chat.py/rescue2.py/server2.py 三个 Python 服务真实 worker 的 SQLite/UDP loopback 集成已复现”，维持 Medium。

边界：
- 这是 Ubuntu GitHub runner / Python 3.13 上的隔离 SQLite + UDP loopback 集成，不是 Windows、Armbian 或生产网络部署测试。
- 不覆盖 Android 接收端或 Android 发件端。
- 不代表真实设备端到端或现场网络复现。
- 本批未实施修复，未更改生产运行时代码，未合并、部署、构建 APK 或连接设备。

## 7. 下一门槛

建议下一批提出最小修复方案：统一短消息和通用分片恢复的 endpoint provenance 选择规则，优先保留消息级最后成功 endpoint；只有新 endpoint 完成 challenge/active lease 验证后才允许切换。必须保留现有合法历史路由恢复能力，并复用本批六个服务集成场景作为修复前后回归门槛。

本报告不构成生产修复授权。修复、合并、构建、部署和真机验收均需按项目流程另行授权。
