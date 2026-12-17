# U-28 第六阶段：loopback harness 执行准备度与边界审计（2026-12-17）

## 结论

本阶段完成了 U-28 专用 harness 的执行前审计、调用范围校准和仓库执行入口核查；**没有执行四个测试用例**。当前可用 GitHub 连接只提供仓库读写与 Actions 结果读取，没有本地 checkout、远程 shell、Codespaces 命令执行或测试运行能力。容器网络不可达，不能用 clone 补齐环境。

因此本阶段的交付是“执行准备度审计完成、运行验收仍阻塞”，不是 U-28 loopback 复现通过，也不是修复完成。

## 固定对象

- 仓库：`shua00/rebackmyphone3`
- 分支：`audit/lan-p2p-third-party-package-20261217`
- 本阶段开始时分支 HEAD：`4c58c434c160386e560a2beee20cbd54e2872b93`
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- U-28 harness：`tests/test_u28_recovery_loopback.py`
- 本阶段 harness 调整前 blob：`bba0832a7a060d207fb14b297e14e157c470a82e`
- 修正运行说明后的 blob：`6858d95b866778348e681e9f027818c32c9ae58e`
- harness 说明修正提交：`f013bd399885584fead80de7db7b090124beb030`
- 审计分支读取到的核心文件 blob：`lan_p2p_core.py` = `b027656adec09dc84125783fd5ac9105fa62fb09`；`server2.py` = `a34de7b1cd28ce62858fb3b355f7296106b540ef`；`rescue2.py` 与 `chat.py` 的读取结果已用于调用链交叉核对。

## 本阶段完成的核查

### 1. 修正测试入口说明

原测试文件顶部使用 `python -m unittest tests.test_u28_recovery_loopback -v`。为避免依赖 `tests` 是否为可导入 package，以及环境中同名模块造成歧义，现统一改为仓库现有测试套件惯用的 discovery 方式：

```powershell
python -m unittest discover -s tests -p "test_u28_recovery_loopback.py" -v
```

该改动仅修正文档字符串，不改变测试逻辑；**没有执行该命令**。

### 2. 校准 harness 实际覆盖范围

四个用例直接调用真实 `lan_p2p_core.py` 中的 SQLite/UDP 函数，覆盖：
- active lease 正向控制；
- due scan 后 Peer endpoint 变更为 suspect/expired，短消息 generic loader 仍取新 endpoint；
- 同一类 endpoint 变化下，通用分片恢复输入取新 endpoint；
- 专用 `load_outgoing_fragment_targets_for_peer()` 在 suspect route 下保留 message-level `last_endpoint`。

但 harness **没有直接调用** `server2.py`、`rescue2.py` 或 `chat.py` 的真实 `_resume_pending_v2_for_peer()` worker。短消息 dispatch admission/send 顺序在测试辅助函数中按生产调用顺序组合；分片用例直接调用真实 core fragment sender。因此，即使四项执行通过，其证据级别也应表述为：

> 真实 core storage/packet/UDP helper 的 loopback 行为复现 + 服务层调用链静态核对。

不能扩大为三个服务 worker 的端到端集成测试，也不能证明完整服务线程、锁、事件队列或 socket 生命周期行为。

### 3. 确认执行入口边界

- `.github/workflows/build.yml` 顶部明确标注 `do not start this workflow`。
- 该 workflow 的 push branch filter 不包含本审计分支；其 `workflow_dispatch` 需要显式启动，故本阶段没有 dispatch，也不会用 push 触发它。
- 当前工具环境没有可执行仓库命令的 remote shell/Codespaces 能力；GitHub 文件读取不等于可执行 Python。
- 没有真实仓库 checkout，无法在本环境导入 `lan_p2p_core.py` 并运行 SQLite/UDP loopback。
- 没有运行测试、CI、构建、APK、部署或真机验收。

## 执行验收命令

在与该审计分支一致的真实 checkout 根目录运行：

```powershell
git rev-parse HEAD
python --version
python -m unittest discover -s tests -p "test_u28_recovery_loopback.py" -v
```

验收时应保存完整 stdout/stderr，并确认：
1. 四个测试均实际被发现和执行；
2. short race 数据报只到 endpoint B，endpoint A 超时；
3. fragment race 观察到 8 个 fragment 数据报发往 endpoint B；
4. dedicated fragment loader 返回 endpoint A；
5. active positive control 数据报到达 endpoint A；
6. 没有跳过、导入错误、端口绑定失败或未捕获异常。

## 阶段结论与下一门槛

- U-28 仍为 **Medium / 待执行验证**，根因限定为通用恢复路径的 endpoint provenance/pinning 不一致。
- 不能据此开始生产修复；也不能将“测试文件已写入仓库”表述成“loopback 已复现”。
- 下一步需要在本地 Windows checkout 或用户提供的可执行 checkout 中运行上述命令。若四项通过，再进入服务 worker 级集成验证；若失败，先修正 harness 本身，不修改生产逻辑。
- 生产分支、生产运行时代码、部署状态均未改变。
