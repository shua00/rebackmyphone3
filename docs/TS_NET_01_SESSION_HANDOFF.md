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


## 4.1 现有服务级 harness 盘点与本轮证据（2026-12-05）

### 现有可复用测试

隔离分支的 `tests/test_lan_p2p_core.py` 已有真实服务子进程测试，不需要另建一套框架：

- `PythonRealServiceUdpListenerProcessTests.test_real_service_listener_dispatches_fragments_and_returns_durable_final_ack`：对 rescue2.py/chat.py/server2.py 分别复制真实服务文件到临时目录，在独立子进程导入模块，启动真实 `udp_listener()`、真实 `BoundedPacketDispatcher` 和真实业务 Handler；使用本机 UDP 回环完成分片、持久化 ACK、进程中断与恢复。
- `PythonRealServiceListenerRestartTests.test_listener_restart_resumes_from_durable_fragment_ack_bitmap`：验证真实服务 Listener 进程重启后按持久化分片 ACK bitmap 恢复。
- `test_python_udp_listener_recv_errors_release_socket_and_rebind`：目前是源码结构断言，检查异常处理、finally、close、rebind；不是 recvfrom 故障注入或动态并发复现。

GitHub Actions 运行 `47164581815`（2026-12-03，head `3f94cfb810fa0247d84251bba218ea45ee7a3d86`）的 `validate-python` job 成功；日志显示 `Ran 624 tests in 15.522s`，上述两个真实服务子进程测试均为 `ok`。当前隔离分支的 `tests/test_lan_p2p_core.py` Blob 与该 CI head 完全一致（`a1a6a94846a21e02adf60eb3778732f0ab9eae54`），但这只是该历史测试集在该 CI head 的成功证据，不代表本轮目标竞态已验证，也不代表当前文档 HEAD 触发过 CI。

### 代码基线核对

生产审计基线 `426d5c89fd7e1f0c3b7599c290978bb8fe16c647` 与当前隔离分支的以下生产文件 Blob 一致：

- `chat.py`: `a52f3fec6ee8e3d13955513bd99b5cc168c4c87c`
- `rescue2.py`: `80817b4dfb5b5e39d197c0d627440f62950abaab`
- `server2.py`: `72b4709d5a78583af022e0e034a161dc44978d91`
- `lan_p2p_core.py`: `4a88d97316b09e64662001592de1b902d457549c`

隔离分支测试文件与生产基线测试文件 Blob 不同；因此测试结论必须标明来自隔离分支，不可描述为生产分支已有测试覆盖。

### 当前真实缺口

现有真实服务测试覆盖正常 UDP Listener 收发、真实 Dispatcher、持久化分片和进程重启；没有动态覆盖以下完整顺序：

1. 真实服务 Listener 已成功发布 Socket；
2. 收到真实认证消息并提交 Dispatcher；让第一条任务在真实 Handler 前置屏障暂停，第二条同 lane 任务留在队列；
3. Listener 的下一次 recvfrom 被可控故障注入；
4. 在真实异常 backoff 屏障期间，验证全局 Socket 指针和真实业务发送入口仍读取旧 Socket；
5. 释放 backoff，验证 finally 撤销/关闭旧 Socket并发布新 Socket；
6. 新 Listener 发布后更新 Peer endpoint 为新地址 B，再释放旧 Dispatcher 任务，验证旧来源 A 是否覆盖 B；
7. Server2 在 recvfrom 已失败、backoff 尚未结束时通过真实 HTTP health 端口查询 readiness。

### 推荐扩展方式（尚未实施）

扩展现有子进程 harness，而不是重写 Listener 或 Dispatcher：

- 保留真实服务模块、真实 `udp_listener()`、真实 `BoundedPacketDispatcher`、真实业务 Handler 和真实 SQLite；
- 在子进程入口注入一个委托真实 UDP Socket 的 ControlledSocket：`bind/sendto/fileno/close` 委托真实 Socket；只在指定的 recvfrom 次数后注入一次 OSError，并通过 Event 暂停/恢复；这样可保留真实 loopback 数据报和发送行为，同时确定性控制失败时序；
- 只替换该服务模块的 Socket factory 入口，不全局替换标准库 socket 模块；对 `time.sleep` 使用模块级受控代理，避免污染其他线程；
- 通过真实认证 `chat.message` 数据报进入真实 Listener 和 Dispatcher；在 Handler 前置包装器处暂停第一条任务，确保第二条任务在旧 Listener 失效时仍排队；释放时调用原始 Handler，不以伪 Handler 代替业务处理；
- Server2 health 使用真实 TCP health listener 和真实 HTTP 请求验证；SQLite health DB 放在临时工作目录。测试端口冲突需显式检测并快速失败，不能随机改生产端口语义；
- 真实进程终止只用于测试清理，不声称验证了 graceful shutdown。

测试结果要区分：真实服务函数、真实 Socket 委托、注入层、Handler 包装屏障、真实 DB 和 HTTP health。若 ControlledSocket 无法保留必要的 OS 行为，应增加一条真实 loopback Socket 的交叉验证，而不是把假 Socket 结果升级成网络集成结论。

### 服务差异与静态预期（不是动态结果）

- chat.py：无独立 Listener readiness 布尔量；异常 backoff 期间全局 `UDP_LISTENER_SOCKET` 仍指向旧 Socket，finally 才清空。
- rescue2.py：异常时先将 `UDP_OK=False`，但全局 Socket 指针仍保留到 finally；必须分别观察 `UDP_OK` 与真实发送入口是否仍使用旧 Socket。
- server2.py：recvfrom 异常后外层 except 先 sleep，再执行 finally；`UDP_LISTENING=False` 和 Socket 指针清理均在 finally。因此 DB 正常时，backoff 期间 health 静态上仍可能返回 `ready=true` / `udp_status=listening`。
- 三者 Dispatcher 均为模块级单例，Worker 跨 Listener Socket 重建；入队项只包含 envelope/socket/addr，无 Listener Generation/Ingress Context。

本轮没有修改测试或生产代码，没有运行新的 CI 或动态故障注入。阶段 0 仍 `IN_PROGRESS / NOT PASSED`。

### 4.2 本轮动态 recvfrom/backoff 注入结果（2026-12-05）

隔离分支测试提交 0396c5b0e48eac506d16b228b38461e82fe4c692，仅新增 PythonRealServiceRecvFailureBackoffTests.test_real_listener_retains_old_socket_until_backoff_finishes_then_rebinds。测试对 rescue2.py/chat.py/server2.py 分别复制生产服务文件并在独立子进程导入真实模块，启动真实 udp_listener()；Socket factory 返回委托真实 OS UDP Socket 的包装对象，仅对首个 Socket 的第一次 recvfrom() 注入 OSError。模块级 sleep 代理把生产异常退避停在可控屏障，释放后观察真实 finally 和下一轮 bind。

GitHub Actions run 47468136002（head 0396c5b0e48eac506d16b228b38461e82fe4c692）全部 jobs 成功；validate-python 明确显示新增测试 ok，总计 Ran 625 tests in 17.163s、OK (skipped=1)。

动态证据：三服务均在 backoff 屏障期间仍发布旧 Socket，全局指针仍指向该对象；包装器 fileno() 有效且未调用 close。释放 backoff 后，旧 Socket 经生产 finally 关闭，下一轮真实 bind 成功并发布新 Socket。rescue2 在 backoff 时 UDP_OK=False；server2 在 backoff 时 UDP_LISTENING=True；chat.py 无对应 readiness 布尔量。测试替身只控制首个 recvfrom 故障与 sleep 屏障；bind/fileno/close 和后续 recvfrom 使用真实 OS Socket。

仍未动态覆盖：真实生产发送入口是否在 backoff 期间使用旧 Socket；真实认证数据报进入 Dispatcher 后的 Handler 屏障及同 lane 旧任务；新 endpoint B 提交后释放旧任务 A 是否覆盖 B；Server2 真实 HTTP health 在 backoff 窗口的 ready/udp_status；graceful shutdown。进程终止只用于测试清理。

因此本轮仅把“recvfrom 故障→backoff 期间旧 Socket 仍发布且未关闭→finally 关闭→新 Socket 发布”升级为三服务动态证据。旧发送入口、Dispatcher 陈旧任务、endpoint 覆盖和 HTTP health 仍未完成。阶段 0 继续 IN_PROGRESS / NOT PASSED；不进入阶段 1，不修改生产运行时代码/协议/数据库/依赖。
