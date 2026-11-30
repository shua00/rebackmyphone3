# LAN P2P 三节点仿真器跨平台运行指南（第一版）

> 目标：在不依赖 Android Studio、Android 设备或真实局域网的前提下，独立运行 LAN P2P 三节点确定性仿真测试。  
> 适用范围：`lan_p2p_three_node_simulator.py` 与 `tests/test_lan_p2p_three_node_simulator.py`。  
> 状态：GitHub Actions 的 Linux/Windows 三节点仿真矩阵已在 Push 与 PR 两条完整工作流中通过；用户本地 Windows/Linux、macOS 和 Docker 尚未实测。

## 1. 运行对象与边界

- 模型实现：仓库根目录 `lan_p2p_three_node_simulator.py`。
- 场景测试：`tests/test_lan_p2p_three_node_simulator.py`。
- 测试框架：Python 标准库 `unittest`。
- 该独立仿真测试文件当前不要求 Android SDK、Gradle、ADB 或真实网络接口。
- `requirements-lan-p2p.txt` 当前包含 `psutil>=5.9,<8`，用于 LAN P2P Python 测试/服务的其他部分；单独运行三节点仿真测试时，模型本身使用 Python 标准库，不需要为本文件安装额外第三方依赖。
- 仿真器是确定性参考模型，不是 Android 网络栈、路由器、Wi-Fi STA/AP 或 UDP 物理链路模拟器。

## 2. 统一运行命令

所有平台优先使用同一报告入口，避免为不同系统维护不同测试逻辑。入口仅依赖 Python 标准库，先完成 unittest discovery，再执行测试，并输出稳定的 JSON 摘要：

```bash
python tools/run_unittest_report.py --start-dir tests --pattern test_lan_p2p_three_node_simulator.py
```

如需执行整个 Python 测试集合（不只是仿真器）：

```bash
python -m pip install -r requirements-rescue2-admin.txt -r requirements-lan-p2p.txt
python -m unittest discover -s tests -v
```

完整测试集合涉及更多模块和依赖；不要将独立仿真测试的依赖边界套用到整个仓库。

## 3. Windows PowerShell

在仓库根目录执行：

```powershell
python --version
python tools/run_unittest_report.py --start-dir tests --pattern test_lan_p2p_three_node_simulator.py
```

如果当前环境使用 Python Launcher，也可先用 `py -3 --version` 确认版本，再将命令中的 `python` 替换为 `py -3`。

注意：GitHub Actions 当前 Windows Job 专门运行 `test_lan_p2p_socket_binding.py`，并不等于整个三节点仿真文件已在 Windows Runner 上执行。Windows 本机执行上述仿真命令的结果应单独记录。

## 4. Linux / macOS Shell

在仓库根目录执行：

```bash
python3 --version
python3 tools/run_unittest_report.py --start-dir tests --pattern test_lan_p2p_three_node_simulator.py
```

当前 GitHub Actions 的 Linux Python Job 使用 `python3` 执行依赖安装、语法编译和完整 `unittest discover -s tests -v`。另新增独立矩阵 Job，在 `ubuntu-latest` 与 `windows-latest` 均使用 Python 3.13 执行同一三节点仿真文件和同一发现命令。T1—T5 历史 CI 报告过 572 项 Python 测试通过；新增矩阵 Job 的结果以对应提交 CI 为准。

## 5. Docker（可选隔离运行）

仓库当前没有将该仿真器专用 Docker 镜像作为已验证交付物。若本机已安装 Docker，可用官方 Python 镜像做一次临时隔离运行：

```bash
docker run --rm \
  -v "$PWD:/workspace" \
  -w /workspace \
  python:3.13-slim \
  python tools/run_unittest_report.py --start-dir tests --pattern test_lan_p2p_three_node_simulator.py
```

此命令只用于独立仿真测试；它不是仓库当前 CI 的等价镜像，也不验证 Docker 网络模式、真实接口绑定或容器资源限制。首次运行需要拉取镜像，因而依赖 Docker Hub 网络可达性。

## 6. 当前验证矩阵

| 环境 | 已有证据 | 当前结论 |
|---|---|---|
| GitHub Actions Linux | T1—T5 完整 Python 测试集合历史通过（572 tests）；提交 `d21e9142d6cb9614348673721baa0ce93273e8e8` 的专用三节点仿真 Job 在 Push/PR 两条 Run 均通过，完整 workflow 与 APK Build 也均成功 | <strong>矩阵及完整工作流均已验证通过</strong> |
| GitHub Actions Windows | Windows Socket Binding 专项测试通过；提交 `d21e9142d6cb9614348673721baa0ce93273e8e8` 的专用三节点仿真 Job 在 Push/PR 两条 Run 均通过，完整 workflow 与 APK Build 也均成功 | <strong>矩阵及完整工作流均已验证通过</strong> |
| 本地 Windows | 尚无本轮可核实的运行记录 | 待执行 |
| 本地 Linux | 尚无本轮可核实的运行记录 | 待执行 |
| macOS | 尚无本轮可核实的运行记录 | 未验证 |
| Docker Python 镜像 | 仅提供可执行命令，尚未运行 | 未验证 |

## 7. 运行记录要求

每次跨平台执行至少记录：

- 日期、操作系统及版本；
- Python 版本；
- 仓库分支与完整 commit SHA；
- 测试命令；
- 测试总数、通过、失败、跳过；
- 运行墙钟时间；
- 失败时保存完整输出、退出码和环境信息。

跨平台比较时固定 commit、测试集合、Python 版本和依赖；如环境无法完全一致，应明确标记差异。不要只记录“通过”，也不要把 Windows Socket Binding 专项通过写成 Windows 全量仿真通过。

## 8. 统一测试报告

跨平台 CI 使用 `tools/run_unittest_report.py`，报告入口本身为可复用的 Python 标准库工具。输出行以 `TEST_REPORT_JSON=` 开头，字段包括：发现数、实际运行数、通过/失败/错误/跳过数、预期失败与意外成功数、发现耗时、执行耗时、总耗时、Python 版本、平台标识和退出码。CI 日志保留 unittest 逐项结果及机器可读摘要，便于后续采集和比较。

计时边界：`discovery_seconds` 包含测试发现/加载；`execution_seconds` 包含 unittest 执行；`total_seconds` 覆盖发现与执行及报告准备。它们是测试进程内墙钟时间，不是 CPU 时间，也不代表内存峰值、网络流量或整个 GitHub Workflow 耗时。

## 9. 报告入口首轮实测样本

新 runner 在提交 `23fcb90573dcfab1bad010a0460dff06df9881b1` 的 Push Run `46359469888` 与 PR Run `46359476067` 中均实际运行。两条 Run 的 Linux/Windows Job 都输出有效 `TEST_REPORT_JSON`，每端均发现并运行 38 项、38 项通过、失败/错误/跳过均为 0，退出码为 0。

Push Run 的 Linux/Windows `total_seconds` 分别为 0.018069s / 0.020134s；PR Run 分别为 0.016758s / 0.024786s。该样本仅验证计时报告链路，测试很短且 Runner/Python 环境并非完全一致，不用于性能排名。两条完整 Workflow 的 APK Build 在本次记录时仍在运行，最终结论待补。

## 10. 下一步

1. 在 Linux 与 Windows 分别运行独立仿真命令，记录真实结果。
2. 确认两端输出一致后，再将独立仿真任务拆为明确的 CI Job 或复用入口。
3. Docker 运行应在实际执行并核对依赖、路径挂载与报告输出后，才升级为受支持环境。
4. 后续可将统一报告格式和资源采样接入运行入口；不应为了跨平台而复制业务模型或改变模型语义。
