# 全源码审计与覆盖率规范

## 1. 目标
采用完整基线、分层深审、跨模块复核和全局汇总，避免分段审计遗漏接口、状态所有权、并发、恢复和进程边界。全源码审计不等于把全部文件一次性塞给单个审计者。

## 2. 固定基线
每轮冻结 repository、branch、commit、工作树状态、子模块/生成代码/依赖版本、纳入/排除目录和理由、文件清单/大小/SHA-256、构建和测试环境。审计期间代码变化须建立新基线或明确差异，不得混合不同 commit 的结论。

## 3. 双维覆盖
文件状态：NOT_IN_SCOPE、NOT_REVIEWED、STATIC_REVIEWED、CALLCHAIN_REVIEWED、DYNAMIC_VERIFIED、INDEPENDENTLY_REVIEWED、BLOCKED。
行为覆盖至少登记：输入解析、身份授权、状态创建/更新/撤销、网络发送接收、ACK/重试/分片、持久化/幂等/恢复、并发/取消/迟到回调、进程启停/资源释放、OS/OEM/网络拓扑。
文件覆盖不能代替行为覆盖；文件全部阅读不代表所有行为已验证。

## 4. 分层审计步骤
1. 仓库地图：源码、测试、配置、CI、脚本、依赖和生成物。
2. 模块深审：职责、输入输出、状态所有权、错误处理、资源生命周期。
3. 生产调用链：真实入口到最终副作用，记录锁、线程/进程切换、数据库事务和网络路径。
4. 跨模块复核：发送/接收协议一致性、服务间身份/状态、回退和恢复。
5. 全局威胁审查：权限、信任边界、资源耗尽、密钥、依赖和构建供应链。
6. 动态验证：按风险执行单元/组件/instrumentation、跨进程集成、故障注入和 OS 矩阵。
7. 独立总复核：检查发现冲突、遗漏、严重性和证据质量。

## 5. 分段审计的补偿措施
每段关联统一模块图和接口契约；列出上游调用者、下游依赖、共享状态、线程/进程边界、持久化边界和异常返回。每完成一组分段立即做跨模块审计。跨模块协议和状态机至少验证代表性端到端路径；局部 helper 测试不得冒充生产调用链验证。

## 6. Device Finder 优先面
Android NetworkCallback、Service lifecycle、listener/socket generation、lease revoke；Path Generation/Listener Lease/Peer Route 状态所有权；LanDispatchGate、ACK ingress receipt、真实发送失败自动回退；UDP/TCP、分片、重试、重复/迟到 ACK、Inbox durable commit；server2.py/rescue2.py/chat.py 身份、scope、challenge/ACK 和独立进程；SQLite 并发/事务/恢复/配额；STA/AP/VPN/mobile/hotspot/STA+AP、多接口和 OEM；CI 是否强制关键验证。这些是审计优先级，不代表已确认漏洞。

## 7. 覆盖率报告
报告文件总数、纳入/排除数、各状态数量、未覆盖清单、关键入口/调用链/状态转换覆盖、动态测试环境/命令/结果/CI run、未验证的跨进程/OS/OEM/物理网络边界，以及发现与覆盖盲区的关系。不得把 100% 文件阅读写成 100% 审计完成。

## 8. 持续更新
产出机器可读 manifest、覆盖矩阵、模块/调用链图、发现矩阵和复核报告。每次代码变更后按 diff 更新受影响文件和调用链；阶段性审计仍检查未改模块与新代码的接口影响。
