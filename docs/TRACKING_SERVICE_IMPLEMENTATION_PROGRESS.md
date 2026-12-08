# TrackingService 专题历史进度与证据索引

> 文档定位：本文件保留 2026-12-01 至 2026-12-02 建档及早期专题批次的历史进度、关键提交锚点和证据索引。**它不是当前状态、实施授权或下一步工作的权威来源。**
>
> 当前全局状态、Stage 0、P4-19、分支/PR/CI、授权与唯一接续入口以 [GOVERNANCE_MASTER.md](GOVERNANCE_MASTER.md) 为准；当前风险与后续动态审计证据以 [TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md) 为准。

## 1. 专题文档职责

| 文档 | 唯一职责 |
|---|---|
| [TRACKING_SERVICE_STABILITY_GOVERNANCE.md](TRACKING_SERVICE_STABILITY_GOVERNANCE.md) | 长期治理原则、不变量、工作流程与分阶段路线 |
| [TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md](TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md) | 资源所有权、生命周期、并发与网络路径契约 |
| [TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md) | 风险条目、当前/历史证据、隔离候选、动态验证与待核验边界 |
| 本文件 | 早期实施进度摘要、关键历史提交锚点及旧批次证据入口 |

详细逐批记录不在本文件重复维护，统一查阅风险台账；旧计划中的“下一步”不得覆盖治理总控。

## 2. 早期专题批次摘要（历史快照）

### TS-RES-01：WifiLock 生命周期

- 生产候选仅修改 `TrackingService.java`，候选 Blob：`64a331bb3860d9bb3133396ab9e87f6fe91f6eef`；生产常规 CI Run `46810868823` 曾为 8/8 Jobs success，但不替代专项回归。
- 隔离验证分支 `test/trackingservice-wifilock-solution-a-2120cef` 对齐上述生产候选；最终 Run `46817694652` 为 8/8 Jobs success。W1–W9 自动化专项在当时记录为 `VERIFIED (automated)`。
- 原始失败和测试自身清理竞态均保留；真机/OEM 与资源前后测量当时未执行。

### TS-RES-02：WakeLock 生命周期

- 隔离候选 `test/trackingservice-wakelock-ts-res02-fix` 的 TrackingService 变更仅调整 Service teardown 与报告 worker 的 WakeLock 所有权。
- 曾按用户授权单文件同步至生产：提交 `8c181a0a10aecd97afc2b8559652a70a9b85bee9`，生产 TrackingService Blob 为 `8be30a62c67033284ff141fd04ce508866f11101`。
- 生产 Run `46822790859` attempt 2 为 8/8 Jobs success；attempt 1 的测试时序失败仍作为历史事实保留。真机/OEM 电源管理验证当时未执行。

### TS-TEST-01：ACK bitmap / Store close 测试生命周期

- 该问题来自测试在 Service destroy 后继续访问旧 Store helper；隔离测试只调整测试等待与重新打开数据库核验方式，不修改生产 Java。
- 测试修正后 Run `46825787742` attempt 1 与 Android build 独立复跑均成功；状态曾记为 `VERIFIED (isolated test-only)`。不构成生产测试同步授权。

### TS-DB-01～TS-DB-07：数据库生命周期与长期存储

- TS-DB-01～04：当时生产 SHA 的静态审计未确认对应关闭/事务缺陷；断电、强杀、磁盘故障等动态验证未完成。
- TS-DB-05：确认长期增长风险，包括 Inbox/Peer/终态历史与 SQLite 空间维护边界；不代表已发生数据丢失。
- TS-DB-06：隔离 Android 存储压力 CI 曾通过；不等于生产分支或真机性能验收。
- TS-DB-07：Python Outbox 200 条 / 8 MiB / 7 天 TTL 候选曾在隔离 CI 通过，PR #2 当时 Open/未合并；Inbox/Peer/终态历史与 SQLite 缩容不属于该候选范围。
- 以上均为早期批次记录；当前候选/PR 状态以实时 GitHub 与治理总控为准。

### T0-A / T0-B：早期静态审计与隔离候选

- 2026-12-02 的 T0-A-01～06 是当时生产 SHA 的 E2 静态调用链复核；曾确认 TS-LC-01、TS-LC-02、TS-LISTENER-01、TS-DATA-02、TS-NET-02 等风险。该历史结论不替代风险台账后续动态证据。
- T0-B-01 的首个候选使用了错误的旧生产基线，PR #3 已关闭且未合并；随后以 `test/ts-db-07-python-outbox-bounds` 的生产等价基线重新验证，候选提交 `d311be6745e7e2a7d4c260def6e462568caa6010`，Run `46881280116` 8/8 Jobs success，PR #4 当时 Draft/Open。
- T0-B-02 曾提出移除 Listener 已运行时无效 8 秒递归重排；候选提交 `73e2cea0f99722588984a440197f0cd5c1cbe7a4` 的 Run `46883571471` 仅确认 7 个非 Android Build jobs 成功，Android APK 结果当时未完成，不能标记完整 CI 通过。
- 上述候选均按当时隔离范围记录；生产同步必须核对当前分支、Blob、PR、审查和授权，不能沿用旧基线或旧状态。

## 3. 不在风险台账重复出现的历史提交锚点

以下 8 个 SHA 是旧版进度文档中存在、但风险台账未重复收录的唯一提交锚点，故在压缩时单独保留：

| SHA | 历史用途 |
|---|---|
| `22007aecf07f959b98c78044bd08cd8d86bbcb2c` | 建立四份 TrackingService 专题文档及 README 索引 |
| `65c1d2b1759f6781d61fe9a0e5959f96027bfc82` | 专题进度记录校正 |
| `a2928c53160154620adad367555e0aceed758cac` | TS-RES-01 隔离验证分支同步提交 |
| `6afca5027d927c720a68b1008280285e6b29bfe9` | TS-RES-01 隔离 CI push branch filter 配置 |
| `5778267986b67f5d1354c73843dd725a24f8cc7b` | DiagnosticExecutor 测试清理竞态修正 |
| `170424bbd0f823dc5bb65814af517c09b175d792` | W10/W11 WifiLock/WakeLock 隔离测试提交 |
| `64539a721a4466166c407ee331e4905cbb129e3c` | TS-RES-02 候选差异审查基线 |
| `4235f935e38939bad075b16339009dd00bb93dd9` | T0-A-06 主/次 Listener 链路静态审计基线 |

旧进度文档中的 21 个 Actions Run ID 均已在风险台账中出现；本次压缩未发现需要额外迁移的唯一 Run ID。具体 Job、attempt、失败原因、测试范围和证据边界应查风险台账原条目。

## 4. 批次记录与恢复规则

- 每个技术结论必须区分生产基线 SHA、隔离候选 SHA、测试结果、生产同步与设备验证；不能把隔离 CI 写成生产验收。
- 代码批次需记录基线 Blob、修改文件、复杂度预算、测试/CI、设备证据、资源结果、兼容与回滚。
- 新发现优先按根因分组，不按方法逐个打补丁；生产代码变更需具体批次授权。
- 旧文档中 T0-A/T0-B 的“下一步工作计划”已过时，不作为当前任务队列。当前恢复时只按治理总控的唯一接续入口推进。

## 关联文档

- [治理总控](GOVERNANCE_MASTER.md)
- [审计与风险台账](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md)
- [稳定性治理总纲](TRACKING_SERVICE_STABILITY_GOVERNANCE.md)
- [资源所有权与生命周期契约](TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md)
- [项目文档总索引](README.md)
