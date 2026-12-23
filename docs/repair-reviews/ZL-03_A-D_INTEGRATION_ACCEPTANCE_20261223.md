# ZL-03 A–D 集成验收记录（2026-12-23）

## 1. 集成结论

**集成候选已建立，自动化集成 CI 全部通过；尚未批准生产运行时代码合并、APK 安装或设备部署。**

- 生产权威分支：`feature/lan-p2p-v2-only`
- 集成起点（生产 HEAD）：`14daf4ef45297a6b9301b8d835120964174d1583`
- 集成候选分支：`integration/zl03-a-d-20261223`
- 集成候选最终 HEAD：`5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`
- 最终 CI：[#4299](https://github.com/shua00/rebackmyphone3/actions/runs/51297326082)，Run ID `51297326082`，8/8 jobs success。
- Artifact：`17647692527`，`app-diagnostic-and-slim-apks`，846,720 bytes。只作为构建证据，未安装。

## 2. 基线和候选关系审计

四批候选不是四个可直接顺序合并的独立提交：

| 批次 | 最终候选 | 最终 CI | 关系 |
|---|---|---|---|
| A | `bd45f12aa40428142f24af1d430aad684cda1dbb` | [#4273](https://github.com/shua00/rebackmyphone3/actions/runs/51261595705) | A 独立候选 |
| B | `bacdec84dbf61071a044c6dcdbada4ec2dd6d220` | [#4284](https://github.com/shua00/rebackmyphone3/actions/runs/51275824332) | 累积包含 A+B |
| C | `115451c1ca5c79b323ce59121bd9ffd14a7ee434` | [#4288](https://github.com/shua00/rebackmyphone3/actions/runs/51280081514) | 累积包含 A+B+C |
| D | `41af6b6f623171ed8ae487c341f566802aff999b` | [#4298](https://github.com/shua00/rebackmyphone3/actions/runs/51289131055) | 独立 FileLogger 候选 |

- A/B/C 的共同代码祖先为生产基线 `99b4010e7b07d2082f4c24118481275a160a815b`。
- D 基于 `bd3ff1653e36e8661e55796d92b4b9e4df7754b5`；该基线相对 99b4010 只有 docs 变化。
- 当前生产 HEAD `14daf4e...` 相对 bd3ff 也只有 docs 变化。因此 D 的 FileLogger 代码可与 C 的累计 A–C 代码组合，而不覆盖 A–C 的运行时代码。
- C 与 D 的文件路径重叠只有 `.github/workflows/build.yml`。集成保留 C 的 workflow，并单独引入 D 的三个文件：`FileLogger.java`、`FileLoggerTest.java`、`DiagnosticExecutorTest.java`。
- 集成分支从当前生产 HEAD 新建，再按文件内容组装候选；没有把 A/B/C/D 的测试分支提交历史直接合并到生产分支。

## 3. 集成变更范围

相对生产起点 `14daf4e...`：

- 23 files changed
- +2,340 / -250
- 覆盖 A 的低成本消息准入和逐目标构建、B 的逐目标 Outbox wake planning、C 的 ACK-window fragment packet cache、D 的 FileLogger bounded asynchronous batch I/O。
- 新增/修改 Android Java、Android tests、Python contract tests 和 CI workflow。
- C 与 D 之间没有运行时代码文件路径冲突；workflow 由 C 版本保留，并增加本集成分支的 CI push trigger。

## 4. 最终集成 CI 证据

[#4299](https://github.com/shua00/rebackmyphone3/actions/runs/51297326082) 最终 HEAD 为 `5cadabf...`，8/8 jobs success：

| Job | 结果 |
|---|---|
| Python | 615 tests，1 skipped |
| Windows Socket Binding | 14 tests，1 skipped |
| Three-node simulator | Windows 57 × 2 profile；Ubuntu 57 × 2 profile，全部通过 |
| Rescue2 diagnostic reference model | Windows 15；Ubuntu 15，全部通过 |
| Android change detection | success |
| Android build | `testDebugUnitTest`、`assembleDebug`、`assembleRelease -PincludeDiagnostics=false` 成功 |

Android build log 显示 Debug unit tests、Debug APK 和 slim Release APK 构建均成功。没有从日志中提取或声称 Android 单测总数。

Artifact `17647692527`，846,720 bytes；未安装、未部署。

## 5. 集成审计结论与证据边界

**通过：**
- A–D 代码内容可在当前生产 HEAD 上组成单一候选。
- 文件路径冲突检查通过（唯一重叠 workflow 已明确处理）。
- 最终集成分支完整 CI 8/8 success。
- Debug 和 diagnostics-stripped Release 构建通过。

**尚未证明：**
- E4/E5 真机多设备现场兼容性；
- ZTE/Note8/Redmi 现场消息及时性、成功率和长时间运行；
- FileLogger 真实设备 open/flush/目录扫描 syscall 计数；
- CPU、内存峰值、能耗或电池收益；
- 真实过载情况下队列溢出频率及异常退出日志损失窗口。

因此本记录是 **INTEGRATED_CANDIDATE_CI_ACCEPTED**，不是生产部署验收。不得把 CI 绿灯表述为现场性能/能耗已验证。

## 6. 生产状态

- 生产分支未合并任何 A–D 运行时代码。
- 未创建生产发布、未安装 APK、未操作真机。
- 已建立 Draft PR [#17](https://github.com/shua00/rebackmyphone3/pull/17)，base 为当前生产分支；PR 可合并性为 true，但保持 Draft、未合并。
- 集成候选保持独立分支；下一步进行 PR 评审及 Stage-0/真机证据计划。
