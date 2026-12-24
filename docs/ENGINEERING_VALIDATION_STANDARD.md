# 工程自我审计与验证规范

## 1. 目标
自我审计是持续工程活动，不是发布前临时 checklist。要在真实设备之前以可重复验证发现逻辑、并发、网络、生命周期和跨进程缺陷。实现者自审不能替代独立复核；单元测试不能替代真实调用链；同进程测试不能替代跨进程测试；模拟通过不能消除 OEM/射频风险。

## 2. 每批变更自审
记录变更目的、影响资产、风险级别、不变量；修改前后生产调用链和状态机；输入边界、错误路径、资源所有权和生命周期；并发时序、取消/超时、迟到回调和重复事件；测试及其有效性理由；适用的 known-bad/fault-injection 红灯和修复绿灯；必需 CI jobs 终态；未覆盖风险和设备验证需求。
自审分实现者检查、独立代码/设计复核、自动化验证三层。高风险改动不得由唯一实现者自行批准。

## 3. 风险导向测试层级
按故障机理选择最早且足够真实的层级：静态分析/源码契约；单元/组件；Android instrumentation/lifecycle；并发/race；网络故障注入；多进程集成；OS/设备矩阵；物理设备。不得为追求测试数量堆叠无关测试。

## 4. Device Finder 仿真路线
建设可组合、确定性的 harness：
- packet fault injector：drop/delay/reorder/duplicate/corrupt；
- fragment/ACK replay：丢失、重复、迟到、重放、最终 ACK 丢失；
- multi-process orchestration：server2.py、rescue2.py、chat.py 独立 OS process；
- network topology simulator：多接口、路由变化、VPN/hotspot/STA+AP；
- Android lifecycle/network callback simulator；
- SQLite contention/transaction fault harness；
- listener/socket generation 与 lease revoke race harness；
- 统一 message_id、peer、endpoint、generation、lease、ACK、持久化状态的结构化 trace。
优先复用生产入口、协议、数据库和 Socket；mock 仅用于不可控边界，并注明保真度限制。

## 5. 测试有效性证明
新增预防性测试必须在原缺陷版本或受控 fault injection 下失败，修复版本通过。失败必须由目标断言触发，而不是编译、环境或无关超时。记录 test name、fault model、commit、workflow/run、全部 jobs、日志和 artifact。不得靠弱化断言、扩大 timeout 或跳过测试处理 flaky。
无法建立 known-bad 时，记录原因、最强替代验证和残余风险，不得静默豁免。

## 6. 测试逃逸复盘
每个真机/集成/外部审计发现都回答：本应在哪层发现；现有测试为何漏检（引用具体测试/断言/调用链/workflow）；缺失何种进程、网络、生命周期、并发、数据库、OS/OEM 保真度；最小确定性复现；红灯/绿灯证据；CI 强制 job；仍需真实设备验证的因素。
现场修复与验证能力改进分别验收。现场 issue 只有原场景设备复测后才能 FIELD_VERIFIED。

## 7. CI 与候选门禁
CI 覆盖对应风险层，required jobs 由分支保护/规则强制。必须报告每个 job 终态，不只看 workflow 汇总。必需 job queued/in_progress/cancelled/skipped/failed 时不得称完整通过，除非有预先批准且记录的条件豁免。
候选真机测试前要求 bounded reproduction 或明确限制、预防测试红绿证据、相关回归全绿、required CI 全部终态、commit/artifact 身份固定、设备专属风险登记。

## 8. 资产回馈
每轮 closeout 汇总可复用验证缺口，增强通用 harness；不同症状仍保持独立 issue。测试、故障模型、trace schema、known-bad 样例和 CI 门禁均登记为验证资产。
