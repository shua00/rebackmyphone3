# TS-NET-01 会话接续与阶段 0 收敛摘要

> 本文件是 TS-NET-01 中断恢复入口，不替代专项实施计划、治理总控或事件日志。它只记录接续所需的当前摘要和下一步唯一优先任务。恢复时必须重新查询 GitHub 事实，本文中的 SHA 是记录时基线，不是永久实时状态。

- 专题：TS-NET-01 P0 网络感知与生命周期治理
- 生产仓库：`shua00/rebackmyphone3`
- 生产分支：`feature/lan-p2p-v2-only`
- 最近只读审计生产基线：`426d5c89fd7e1f0c3b7599c290978bb8fe16c647`
- 隔离审计分支：`fix/p0-ts-net-01-primary-ingress-lease-20261203`
- 本文建立时隔离分支 HEAD：`c2e9f4ef6f0c1eea3dad6ba2633648b90541024c`
- 阶段：`STAGE 0 / IN_PROGRESS / NOT PASSED`
- 当前权限：只读生产代码；允许隔离分支审计记录和文档更新；未授权生产修复、协议/数据库/依赖变更或阶段 1。

## 1. 恢复时必须先做

1. 查询生产分支和隔离分支的实时 HEAD；确认生产审计基线是否仍为本文记录的 SHA。
2. 读取 `docs/GOVERNANCE_MASTER.md`，再读取本文件、`docs/TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md` 和 `docs/GOVERNANCE_EVENTS/2026-12.md`。
3. 核对以上文档是否已包含本文记录的事件、审计补充和下一步；检查最近提交，避免重复执行或覆盖更新。
4. 若生产 HEAD 已变化，先判断已有审计结论是否仍适用于新基线；不能直接把旧基线结论外推。
5. 不依据聊天记录或本文 SHA 推断当前 CI、PR、分支、授权状态；需要时重新查询对应事实源。

## 2. 已完成的审计主题与结论

以下审计针对生产基线 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647`，不等于生产动态验收：

- Android Path/Peer 状态模型、Path Generation、Listener Generation、Resource Owner、Chat Listener 生命周期和 STA/AP 主次路径隔离已静态审计。
- Android Chat HELLO/ACK 的 Socket、Path、Listener、Lease 绑定已检查；历史 endpoint、Outbox 候选及缓存路由旁路已检查，未发现 SQLite 残留 endpoint 在 Registry admission 前直接授权 Chat payload 的路径。结论不外推 Transfer/Pairing/Discovery。
- Python `chat.py`、`rescue2.py`、`server2.py` 的 Challenge、Peer endpoint 写入、Dispatcher 多 lane、旧任务和 Listener 重建边界已审计。
- 已用生产函数体提取 harness、临时 SQLite 与确定性屏障复现陈旧 Challenge 覆盖新 endpoint、旧消息回写 endpoint、Dispatcher close 后旧队列继续执行，以及 Server2 ACK 检查—落账—续租之间的 endpoint 竞态。它们是函数/调度语义级确定性复现，不是完整服务集成测试，也不代表现场故障发生概率。
- Python 三服务 Listener 静态审计发现：接收异常后的退避发生在 finally 清理旧 Socket 之前；期间全局发送指针可能仍暴露旧 Socket。模块级 Dispatcher 跨 Listener 重建复用，任务没有 Listener Generation/Ingress Context 门禁；没有发现服务级 Listener/Dispatcher graceful shutdown 闭环。
- Server2 health 的 `ready` / `udp_status` 直接依赖 `UDP_LISTENING`；recvfrom 已失败但仍处于退避时可能继续报告 ready/listening。该项为静态可达性结论，尚未做服务级动态验证。
- Android/Python 内部 Path、Peer、Lease 模型不要求类或数据库一一对应；应先统一语义和最小证据契约，再按端能力逐步补齐。

详细证据见专项计划 0.30–0.34 及治理事件 `GOV-2026-12-05-035` 至 `039`。

## 3. 已确认的架构边界

1. 网络环境事实、通信能力、端到端质量、可信度/时效、局部拓扑关系是不同维度；不应因此拆成多个互相竞争的状态子系统。
2. 拓扑是本地观察事实与已验证通信关系派生的局部视图，不是第二个 Path 状态权威；不做全网扫描、全网物理拓扑还原或持续全 Peer×接口探测。
3. Attachment、Socket、Path、Peer、Route、Resource Owner 含义不同，不可混用。Listener 存活、Socket 可发送、Socket 可接收、Ingress 证据有效也必须区分。
4. 本地观察事实由观察端拥有。远端声明可保留来源、时间和证据等级，但不会自动变成本地观察或激活本地 Path/Peer Route。
5. A→B 成功不推出 B→A 成功；第三方不能替两端宣告双向可达；Chat UDP 验证不自动授权 Transfer TCP。
6. Android/Python 多端协同应增强路径信息互通，但每端必须独立工作；跨端先统一证据语义和最小交换契约，不强制统一内部实现或共享本地 Generation。
7. 简单 LAN 快速路径不得增加无谓常驻线程、周期扫描、额外握手流量或唤醒；优先复用已有事件、Worker、Socket 和状态存储。
8. 修复必须区分消息内容的幂等持久化权限与 Peer endpoint/Route 状态更新权限；陈旧证据不能仅靠全局 SQLite 锁解决。

## 4. 当前唯一优先任务

**建立 Python 三服务真实 Listener 服务级可控 harness**，暂不并行展开其他局部审计。

必须覆盖并可控暂停以下顺序：

1. Listener Socket 创建、bind、发布；
2. recvfrom 注入异常；
3. Listener 进入异常退避屏障；
4. 屏障期间并发发送路径读取全局 Socket 指针；
5. finally 撤销指针并关闭旧 Socket；
6. 新 Socket 创建、bind、发布；
7. 旧 Dispatcher 队列任务继续执行；
8. 观察 Peer endpoint/状态是否被旧任务覆盖；
9. 对 Server2 同时断言 health/readiness 在接收循环失效期间不误报正常。

Harness 要尽量复用生产 Listener/Dispatcher/Handler 函数和真实服务启动路径，使用可控 Socket factory、假 Socket 或本地 UDP Socket、Event 屏障；明确标注哪些代码是真实生产函数，哪些是测试替身。不能仅用重新实现的伪代码证明生产行为。记录每个服务的差异，避免为统一测试而抹平真实差异。

完成后输出：复现矩阵、每项是否复现、关键状态轨迹、测试边界、生产缺陷与 harness 缺陷分栏、最小修复边界候选及反方风险。若不能建立真实服务级 harness，应说明阻塞点并降低结论等级，不得将函数级复现升级表述为集成复现。

## 5. 后续待办（非并行优先项）

只有当前唯一优先任务完成并分析后，才按需推进：

- Peer endpoint 的观察版本/CAS 最小模型：明确 endpoint 更新的证据新旧关系、Challenge 与 Listener 上下文、旧消息可执行的有限权限；比较 CAS、按 Peer 串行化及二者组合的复杂度与代价。
- Android/Python 最小统一证据契约：来源端、观察时间/有效期、Attachment/路径提示、方向性、通信类型、验证等级、端点和证据关联；不跨端复用本地 Generation。
- 现有网络质量数据审计：区分 RSSI/链路指标、真实端到端 RTT、ACK/排队/处理时间；优先复用现有业务事件，不引入持续探测。
- 拓扑事实来源审计：只确认已有 OS 网络事件、接口/路由、Peer 通信证据和 Server2 观察可提供什么；不预设新增扫描或中央拓扑库。
- 对上述未覆盖面做一次缺口评估，确认它们是否会改变架构职责、关键状态模型、修复边界或验收标准。

## 6. 阶段 0 收敛规则

阶段 0 不以“审完所有函数/文件”为通过条件。满足以下条件时，才可提交阶段 0 终稿供用户审阅：

- 关键生产调用链和状态所有权已足以解释已知 P0 故障及跨端风险；
- 对影响架构职责、状态模型、最小修复边界的关键不确定性，已取得足够证据，或明确列为阻塞/未验证；
- 已形成有反方论证的架构决策、最小修复方案候选、资源/复杂度/副作用分析；
- 每项验收标准都可执行，并区分静态、函数级、服务集成、CI、真机和长期资源证据；
- 剩余未审计项已证明不会改变当前决策，或明确延后并记录风险；
- 阶段 0 终稿明确写出通过/不通过理由和阶段 1 的进入门槛。

停止无边界局部审计的判据：新增审计不再改变模块职责、状态权威、证据契约、修复边界或验收标准时，应停止扩张审计范围，转入决策和收敛；不能为了“覆盖率”继续审阅无关函数。

## 7. 禁止事项与授权边界

阶段 0 未通过前：

- 不修改生产运行时代码、生产测试、协议、数据库结构或依赖；
- 不进入阶段 1 正式实现，不把隔离分支验证称为生产验收；
- 不把静态可达性称为动态复现，不把函数级 harness 称为服务集成测试；
- 不因 systemd 进程重启成功就声称应用层 graceful shutdown 已完成；
- 不接入 AP wildcard，不引入全局扫描、常驻探测、额外常驻线程或无必要 LAN 快速路径流量；
- 不擅自同步生产分支、合并 PR、修改 CI workflow 或进行不可逆操作。

审计阶段可以讨论修复方向、方案优缺点、最小修复边界和验收标准；不实施正式生产修复。重要架构决策要给出反方观点、资源成本、复杂度和副作用，避免迎合式结论。
