# 文档索引

> **日常只需从这里开始。** 全项目当前状态、阶段门槛、授权和接续步骤以 [GOVERNANCE_MASTER.md](GOVERNANCE_MASTER.md) 为唯一权威入口；本文件只负责导航。专题文档负责技术契约、实现细节和证据，不得覆盖总控状态。
>
> 生产仓库 `shua00/rebackmyphone3` 保存生产事实与正式规范；测试仓库 `shua00/rebackmyphone3test` 保存隔离候选和验证证据。测试分支、PR 或 CI 通过均不代表生产已同步或获得授权。

>
> 本轮文档整理已按 DOC-084 封存；未决历史证据、P4-19 与 Stage 0 状态以 [GOVERNANCE_MASTER.md §3.9](GOVERNANCE_MASTER.md#39-文档整理收尾与证据封存2026-12-09doc-084) 为准。

## 1. 最短阅读路径

1. [GOVERNANCE_MASTER.md](GOVERNANCE_MASTER.md)：当前状态、优先级、阶段门槛、授权和接续入口。
2. [PAUSED_WORK_RESUME_REGISTER.md](PAUSED_WORK_RESUME_REGISTER.md)：未完成、暂停、阻塞工作及恢复条件、基线、下一步和禁止事项；恢复任务前必须阅读对应条目。
3. [DOCUMENT_AUDIT_REGISTER.md](DOCUMENT_AUDIT_REGISTER.md)：文档治理审计、引用问题和 P4-19 验收记录；仅在处理文档治理时阅读。
4. 按当前任务选择下方专题主文档；不要按目录顺序通读全部历史材料。
5. 需要核对隔离候选时，查看测试仓库 [TEST_EVIDENCE_REGISTER.md](https://github.com/shua00/rebackmyphone3test/blob/test/ts-net-01-p0-ingress-lease-20261205/docs/TEST_EVIDENCE_REGISTER.md) 及对应专题报告。

## 2. 全局治理与仓库管理

| 文档 | 用途 |
|---|---|
| [GOVERNANCE_MASTER.md](GOVERNANCE_MASTER.md) | 唯一权威当前状态、专题状态、授权边界和恢复步骤 |
| [PAUSED_WORK_RESUME_REGISTER.md](PAUSED_WORK_RESUME_REGISTER.md) | 暂停/未完成工作续接登记；保存恢复条件、历史证据定位和下一步 |
| [GOVERNANCE_EVENTS/2026-12.md](GOVERNANCE_EVENTS/2026-12.md) | 按日期记录治理决策与交付证据；仅作历史追溯 |
| [REPOSITORY_BRANCH_REGISTER.md](REPOSITORY_BRANCH_REGISTER.md) | 双仓库分支/PR/CI 盘点快照；操作前必须重新查询远端 |
| [DOCUMENT_AUDIT_REGISTER.md](DOCUMENT_AUDIT_REGISTER.md) | 文档审计登记册；记录冲突、链接、状态语义和 P4-19 证据 |
| [LAN_P2P_TODO_AUDIT_MAP.md](LAN_P2P_TODO_AUDIT_MAP.md) | LAN P2P TODO 分组与审计映射；不改变 TODO 状态或授予实施权限 |

## 3. LAN P2P 与统一网络控制面

| 文档 | 用途 |
|---|---|
| [LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md](LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md) | LAN P2P 专题技术进展与历史实施证据 |
| [LAN_P2P_TODO.md](LAN_P2P_TODO.md) | LAN P2P 长期 backlog；执行顺序以治理总控为准 |
| [LAN_P2P_RELIABLE_DELIVERY_DESIGN.md](LAN_P2P_RELIABLE_DELIVERY_DESIGN.md) | 可靠消息投递设计与协议机制 |
| [LAN_P2P_ARCHITECTURE_DECISIONS.md](LAN_P2P_ARCHITECTURE_DECISIONS.md) | 架构方案对比、选择理由与决策边界 |
| [LAN_P2P_ACCEPTANCE_MATRIX.md](LAN_P2P_ACCEPTANCE_MATRIX.md) | 完整验收矩阵与证据门槛 |
| [LAN_P2P_REAL_DEVICE_ACCEPTANCE_PLAN.md](LAN_P2P_REAL_DEVICE_ACCEPTANCE_PLAN.md) | 真机验收计划；不代表真机测试已执行 |
| [LAN_P2P_V2_PERFORMANCE_AND_ADAPTER_POLICY.md](LAN_P2P_V2_PERFORMANCE_AND_ADAPTER_POLICY.md) | 多路径适配、性能与资源成本约束 |
| [LAN_P2P_AP_DUAL_LISTENER_DESIGN.md](LAN_P2P_AP_DUAL_LISTENER_DESIGN.md) | AP/local-interface 双 Listener 设计边界 |
| [LAN_P2P_EVENT_DRIVEN_RECOVERY_TEST_BASELINE.md](LAN_P2P_EVENT_DRIVEN_RECOVERY_TEST_BASELINE.md) | 事件驱动恢复测试基线 |
| [LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT.md](LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT.md) | 多 Listener 历史运行时审计快照 |
| [LAN_P2P_V2_CONTINUITY_AUDIT.md](LAN_P2P_V2_CONTINUITY_AUDIT.md) | 特定提交范围的 V2 接续审计快照 |
| [UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md](UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md) | 项目级网络感知与自适应路由架构目标 |
| [TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md) | TS-NET-01 专项计划与阶段门槛；当前状态以治理总控为准 |

## 4. 仿真、测试与验收

| 文档 | 用途 |
|---|---|
| [AUTOMATED_SIMULATION_TESTING_GUIDE.md](AUTOMATED_SIMULATION_TESTING_GUIDE.md) | 项目级仿真测试规范、证据层级和 CI 纪律 |
| [AUTOMATED_SIMULATION_ENGINEERING_PRACTICE.md](AUTOMATED_SIMULATION_ENGINEERING_PRACTICE.md) | 仿真试点工程实践与经验总结 |
| [LAN_P2P_THREE_NODE_SIMULATION.md](LAN_P2P_THREE_NODE_SIMULATION.md) | 三节点模型和历史场景 |
| [LAN_P2P_SIMULATION_DEFECT_LEDGER.md](LAN_P2P_SIMULATION_DEFECT_LEDGER.md) | 仿真缺陷归因与证据台账 |
| [LAN_P2P_SIMULATOR_PRODUCTION_TRACEABILITY.md](LAN_P2P_SIMULATOR_PRODUCTION_TRACEABILITY.md) | 仿真结果与生产/自动化/真机证据追踪 |
| [REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md](REAL_DEVICE_TEST_AND_ISSUE_LEDGER.md) | 真机测试 #编号、APK/commit 基线差异、逐项问题与修复/CI/真机复验闭环；项目级记录入口 |
| [LAN_P2P_SIMULATOR_RISK_GRAPH.md](LAN_P2P_SIMULATOR_RISK_GRAPH.md) | 仿真阶段历史风险图谱 |
| [LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE.md](LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE.md) | Windows/Linux/Docker 运行指南及环境验证边界 |
| [LAN_P2P_SIMULATOR_PHASE_REVIEW_2026-11-30.md](LAN_P2P_SIMULATOR_PHASE_REVIEW_2026-11-30.md) | 仿真阶段复盘快照 |
| [LAN_P2P_CI_RESOURCE_BASELINE_2026-11-30.md](LAN_P2P_CI_RESOURCE_BASELINE_2026-11-30.md) | 仿真 CI 耗时、测试量与资源指标基线 |
| [LAN_P2P_EVENT_DRIVEN_RECOVERY_TEST_BASELINE.md](LAN_P2P_EVENT_DRIVEN_RECOVERY_TEST_BASELINE.md) | 事件驱动恢复专项测试基线 |
| [engineering-assets/DEFECT_LEDGER_TEMPLATE.md](engineering-assets/DEFECT_LEDGER_TEMPLATE.md) | 缺陷台账模板 |
| [engineering-assets/SIMULATION_RESOURCE_METRICS_TEMPLATE.md](engineering-assets/SIMULATION_RESOURCE_METRICS_TEMPLATE.md) | 仿真资源指标模板 |

## 5. TrackingService 与数据可靠性

| 文档 | 用途 |
|---|---|
| [TRACKING_SERVICE_STABILITY_GOVERNANCE.md](TRACKING_SERVICE_STABILITY_GOVERNANCE.md) | TrackingService 稳定性原则与阶段路线 |
| [TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md](TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md) | 线程、回调、Socket、锁和持久化资源所有权契约 |
| [TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md](TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md) | TrackingService 审计风险台账 |
| [TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md](TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md) | TrackingService 早期实施进度与历史证据索引；当前状态以治理总控和风险台账为准 |
| [TS_LC_01_02_REGISTRATION_DESTROY_RACE.md](TS_LC_01_02_REGISTRATION_DESTROY_RACE.md) | 注册/销毁竞态专题报告 |
| [TS_DB_07_RETENTION_POLICY_DESIGN.md](TS_DB_07_RETENTION_POLICY_DESIGN.md) | Python Outbox 容量与 TTL 策略设计 |
| [TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md](TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md) | 网络控制面专项计划 |

## 6. Rescue2、诊断与文件传输

| 文档 | 用途 |
|---|---|
| [RESCUE2_RDS1_REFERENCE_MODEL.md](RESCUE2_RDS1_REFERENCE_MODEL.md) | RDS-1 仿真试点与收尾记录 |
| [RESCUE2_RDS0_OPEN_DECISIONS.md](RESCUE2_RDS0_OPEN_DECISIONS.md) | RDS-0 决策与实施状态记录 |
| [RESCUE2_RDS_C02_SQLITE_INTAKE_DESIGN.md](RESCUE2_RDS_C02_SQLITE_INTAKE_DESIGN.md) | C02 SQLite Intake 事务设计与验收 |
| [RESCUE2_RDS_DEFECT_LEDGER.md](RESCUE2_RDS_DEFECT_LEDGER.md) | RDS 缺陷归因台账 |
| [RESCUE2_RDS_ENABLEMENT_CHECKLIST.md](RESCUE2_RDS_ENABLEMENT_CHECKLIST.md) | 远程诊断未来启用门槛；不是启用授权 |
| [RESCUE2_RDS_SIMULATION_PILOT_SUMMARY.md](RESCUE2_RDS_SIMULATION_PILOT_SUMMARY.md) | RDS 仿真试点总结 |
| [RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT.md](RESCUE2_DIAGNOSTIC_SIMULATION_CONTRACT.md) | RDS 仿真契约与状态不变量 |
| [RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md](RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md) | 诊断任务仿真可行性审查 |
| [RESCUE2_DIAGNOSTICS_ARCHIVE.md](RESCUE2_DIAGNOSTICS_ARCHIVE.md) | 诊断阶段历史封存记录 |
| [FILE_TRANSFER_MODES_AND_REMOTE_POLICY.md](FILE_TRANSFER_MODES_AND_REMOTE_POLICY.md) | 文件传输模式、远程策略与安全边界 |

## 7. 项目级规范、研究与历史档案

| 文档 | 用途 |
|---|---|
| [PROJECT_WIDE_EVENT_DRIVEN_LOW_RESOURCE_DESIGN_PRINCIPLES.md](PROJECT_WIDE_EVENT_DRIVEN_LOW_RESOURCE_DESIGN_PRINCIPLES.md) | 事件驱动、低资源设计原则 |
| [PROJECT_WIDE_SOFTWARE_FOOTPRINT_AND_COMPLEXITY_OPTIMIZATION.md](PROJECT_WIDE_SOFTWARE_FOOTPRINT_AND_COMPLEXITY_OPTIMIZATION.md) | 软件体积、复杂度与维护成本优化规范 |
| [PROJECT_WIDE_MINIMUM_COMPLEXITY_MODULARITY_AND_CODE_EFFICIENCY_ARCHIVE.md](PROJECT_WIDE_MINIMUM_COMPLEXITY_MODULARITY_AND_CODE_EFFICIENCY_ARCHIVE.md) | 最小复杂度、模块化与代码效率方法档案 |
| [PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md](PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md) | 跨专题工程方法、决策与讨论档案 |
| [CROSS_CONVERSATION_ENGINEERING_EXPERIENCE_ARCHIVE.md](CROSS_CONVERSATION_ENGINEERING_EXPERIENCE_ARCHIVE.md) | 跨对话工程经验归档 |
| [PRODUCT_IDEAS_AND_REQUIREMENTS_BACKLOG.md](PRODUCT_IDEAS_AND_REQUIREMENTS_BACKLOG.md) | 长期产品构想与需求候选池 |
| [IPMSG_ANDROID_APK_REVERSE_ENGINEERING.md](IPMSG_ANDROID_APK_REVERSE_ENGINEERING.md) | IPMsg 双 APK 静态逆向、协议参考、Android 实现对照及 V2 适配结论 |
| [IPMSG_CLONE_1.1.11_REFERENCE_ANALYSIS.md](IPMSG_CLONE_1.1.11_REFERENCE_ANALYSIS.md) | IPMessenger Clone 1.1.11 的 DEX 深度证据与调用路径分析 |

## 8. 操作、日志与其他文件

| 文档 | 用途 |
|---|---|
| [GENERAL_RUNTIME_LOG_REVIEW_TODO.md](GENERAL_RUNTIME_LOG_REVIEW_TODO.md) | 非 P2P 运行日志观察与后续事项 |
| [main-activity-flow.md](main-activity-flow.md) | MainActivity 首装引导流程 |
| [ADB_Debug_Cheatsheet.txt](../ADB_Debug_Cheatsheet.txt) | ADB 调试命令速查；执行前确认设备与命令副作用 |
| [Guide.txt](../Guide.txt) | 用户/维护使用指南 |
| [CHANGELOG.txt](../CHANGELOG.txt) | 版本变更历史 |
| [RESCUE2_RDS1_REFERENCE_MODEL.md](../RESCUE2_RDS1_REFERENCE_MODEL.md) | 根目录历史副本；维护时以 docs/ 下版本为准 |
| [requirements-lan-p2p.txt](../requirements-lan-p2p.txt) / [requirements-rescue2-admin.txt](../requirements-rescue2-admin.txt) | 专项 Python 依赖清单 |

## 9. 历史盘点与目录快照

以下文件仅用于追溯特定治理批次的文件树、Blob SHA 或双仓库文档分布，不属于日常阅读入口；当前数量和状态必须重新查询 GitHub：

- [DOCUMENT_CATALOG_P4-18.md](DOCUMENT_CATALOG_P4-18.md)：P4-18 双仓库文档目录历史快照。
- [DOCUMENT_INVENTORY_2026-12-08.md](DOCUMENT_INVENTORY_2026-12-08.md)：P4-16 文件树历史快照。
- [DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md](DOCUMENT_INVENTORY_P4-17_REFRESH_2026-12-08.md)：P4-17 文件树与 Blob 差异历史快照。

## 10. 文档维护规则

- 当前状态只在 `GOVERNANCE_MASTER.md` 维护；专题文档不得复制并宣称全局实时状态。
- 新建文档前先判断能否更新现有专题文档；过程性审计优先登记到 `DOCUMENT_AUDIT_REGISTER.md`，避免一事多文。
- 每个主题尽量只保留一个当前主文档；历史报告必须明确基线、日期和证据边界。
- 删除、合并或重命名文档前，先迁移独有事实并检查全仓库入链、锚点和跨仓库引用；不得只因文件重复或过长就直接删除。
- 文档整理不改变 TODO checkbox、代码、测试、协议、schema、依赖、workflow、分支或 PR 状态。
- 设计批准、CI 通过、隔离候选完成、生产同步和真机验收是不同状态，不得混写。
