# Gemini 第四十五阶段：U-38 现有真实 Socket 覆盖盘点与异构多进程缺口（2026-12-18）

## 1. 结论

U-38 对应 AUDIT-04B-08。报告中“异构服务集成测试缺失”的方向基本成立，但若将其表述为“项目没有真实 socket tests / 没有多进程测试”则不准确。

本阶段对现有测试进行分类，并在 Linux + Windows 两种 runner 上重跑了最相关的 20 项测试。

**准确结论：项目已有真实 UDP、TCP 和 server2 多进程 E2E；缺少的是 server2.py、rescue2.py、chat.py 三种异构服务同时作为独立 OS processes 运行时的完整互通验收。** 这属于测试覆盖缺口，不是已确认运行时漏洞。

## 2. 已有测试覆盖（不得误称“没有 real-socket tests”）

| 测试文件 | 实际覆盖 | 进程/Socket 边界 |
|---|---|---|
| `tests/test_lan_p2p_real_socket_e2e.py` | 3 个独立生产 server2.py 节点；真实 UDP discovery、双向 groupcast、长消息、duplicate、offline peer long-tail recovery；另有真实 TCP offer/chunk resume/completion | **多 OS processes + real UDP/TCP**；全部节点是 server2，不含 rescue2/chat.py |
| `tests/test_server2_windows_lifecycle.py` | Windows 原生 server2 进程、UDP peer handshake、CTRL_BREAK shutdown、UDP 端口释放 | **Windows OS process + real UDP**；单服务 |
| `tests/test_u28_recovery_worker_integration.py` | chat.py、rescue2.py、server2.py 三个真实 recovery worker，SQLite/UDP loopback；active endpoint positive control 与 route-change race | **三服务模块同一 Python process**；真实 UDP/SQLite，但不是独立 OS processes |
| `tests/test_lan_p2p_transfer_network.py` | 真实 loopback TCP listener/client、idle timeout、admission limit、path binding、durable offer/resume/publish | **real TCP sockets**；传输子系统，不是三服务聊天进程集成 |
| `tests/test_lan_p2p_transfer_cross_language.py` | Android/Python golden frames、认证派生、wire bytes | socketpair / fixture 级交叉验证；不是独立进程网络互通 |
| `tests/test_lan_p2p_three_node_simulator.py` | 三节点发现/发送/恢复状态机模拟 | deterministic simulator；不应计为 real-socket coverage |
| `tests/test_rescue2_diagnostic_simulator.py` | rescue2 诊断/服务行为模拟 | simulator；不应计为 rescue2 独立进程 E2E |

U-36 新增的 multiprocessing 测试证明了 Python module-level RLock 的跨进程边界和 scope isolation，但只针对 core helper + SQLite，不是三服务进程 E2E。

## 3. 本阶段 CI 重跑结果

最终 Run：[50221945230](https://github.com/shua00/rebackmyphone3/actions/runs/50221945230)

- head SHA：`d8139ed844dc839760979bb49940027aede13377`
- 状态：`completed / success`；Linux 与 Windows 两个 Job 均终态 success。
- Linux：
  - `test_lan_p2p_real_socket_e2e.py`：**3 tests / OK**（3 个独立 server2 processes，真实 UDP/TCP）。
  - `test_u28_recovery_worker_integration.py`：**6 tests / OK**（三服务 worker 同进程、真实 UDP/SQLite）。
  - `test_lan_p2p_transfer_network.py`：**6 tests / OK**（真实 TCP）。
  - `test_lan_p2p_transfer_cross_language.py`：**4 tests / OK**。
  - Linux 合计：**19 tests / OK**。
- Windows：
  - `test_server2_windows_lifecycle.py`：**1 test / OK**（真实 Windows server2 process、UDP handshake、CTRL_BREAK shutdown/port release）。
- 总计：**20 tests / OK**，没有失败/错误/跳过。

Artifacts：
- Linux：[u38-linux-existing-socket-coverage](https://github.com/shua00/rebackmyphone3/actions/runs/50221945230/artifacts/17194145606)，ID `17194145606`，SHA-256 `d59a3a07575f2b0a3bfd870a9e069ecb4d4f8a165211ccbe7d58f59e3dbb3676`。
- Windows：[u38-windows-server2-lifecycle](https://github.com/shua00/rebackmyphone3/actions/runs/50221945230/artifacts/17193098458)，ID `17193098458`，SHA-256 `e52de25ab7360517dbed1e225b263da696e45ecb3923a485ef83cf7075ce5894`。

执行历史：首轮 Run `50221811880` 中 Linux 测试命令本身全部通过，但 artifact path 指向不存在的子目录，导致 Job 最终失败；修正 workflow artifact path 后，最终 Run `50221945230` 两个 Job 均通过。首轮失败是证据打包配置问题，不是测试行为失败。

## 4. 尚缺的异构独立进程场景

现有测试没有一项同时启动以下三个服务为独立 OS processes：

1. `server2.py`
2. `rescue2.py`
3. `chat.py`

缺少的不是“单个 UDP/TCP socket 能否工作”，而是多服务真实部署拓扑组合：

- server2/rescue2 在同一目录共享默认 `chat_dedup.sqlite3)，但分别使用 sender_scope/receiver_scope `server2` 与 `rescue2`；
- chat.py 默认使用独立 `chat_history.sqlite3`；
- chat.py 启动顺序影响 standalone/proxy mode：先启动 chat.py 可保持独立 UDP listener；server2 已运行后启动 chat.py 则进入 proxy mode；
- 三个独立进程同时持有不同 UDP/HTTP listener、自己的 worker/executor 和模块级锁；
- 尚无测试在上述拓扑中完成 pairwise peer challenge/ACK、短消息、长消息 fragment ACK、retry/recovery、跨服务 Outbox/peer scope isolation、单进程退出与端口释放的完整验证。

## 5. 推荐的 Stage-0 异构服务 E2E 设计

这应作为下一阶段的专用测试工程，不应通过零散生产补丁实现：

### 场景 A：chat.py standalone + rescue2.py + server2.py

- 在隔离临时目录复制固定 production source；
- 先启动 chat.py，使其进入 standalone mode；随后启动 rescue2.py 与 server2.py；
- server2/rescue2 使用共享 chat_dedup.sqlite3，chat.py 使用独立 chat_history.sqlite3；
- 检查服务端口 readiness、peer_id、sender_scope、receiver_scope；
- 使用真实 loopback UDP 完成双向 challenge/ACK；
- 发送短消息与长消息，验证 fragment ACK/final ACK、Outbox delivered、重复包去重；
- 人为丢弃首轮 ACK/fragment ACK，验证真实 retry/recovery；
- 分别关闭三个进程，检查 worker 退出、socket close、UDP/HTTP 端口释放和 DB 文件状态。

### 场景 B：server2.py + rescue2.py + chat.py proxy mode

- 先启动 server2，再启动 chat.py；
- 验证 chat.py 不重复绑定独立 UDP listener，而是经 server2 HTTP proxy path 发送；
- 同时运行 rescue2，确认 server2/rescue2 scope 隔离；
- 验证代理请求的动态 sender display name 与 retry 行为边界。

### 平台与执行约束

- 优先 Linux/Windows CI，使用隔离临时工作目录与固定可用端口检查；
- 真实 UDP/TCP sockets，不能只用 fake socket、socketpair 或同进程函数调用替代；
- 每个进程独立日志、PID、启动/停止状态和 DB 路径；
- 不触发生产 build.yml，不构建 APK、不部署、不进行真机验收；
- 在该 E2E harness 稳定前，不把它计为已经完成的测试覆盖。

## 6. 评级与生产隔离

- **评级：测试覆盖缺口 / integration governance，不是运行时漏洞。**
- 已有 real-socket tests 的事实应保留；真正未覆盖的是三服务独立 OS process topology。
- 本阶段只新增 coverage workflow/marker/report，并重跑既有测试；没有修改任何 runtime、协议、数据库 schema 或服务代码。
- 生产 `.github/workflows/build.yml` 未触发；未合并、未构建/安装 APK、未部署或真机验收。

## 7. U-01..U-38 第一轮审计收束状态

- U-01..U-38 已全部建立统一编号、来源映射和阶段性状态；这不等于 38 项均为漏洞，也不等于全部风险已修复。
- 已有若干明确误报/需求边界、Low hardening/performance/UI 项、条件性风险、执行证据不足的 Pending 项和测试治理缺口。
- 生产 runtime 仍保持固定基线状态；没有开始集中修复。
- 下一阶段应先形成 Gemini 综合评价与根因归并报告：逐项评价发现准确性、误报/漏报、严重度校准、生产可达调用链、跨语言/跨模块证据、测试质量和报告交付质量；再设计一套完整 Stage-0 异构服务 E2E harness。只有完成这两项，才进入集中修复方案讨论。
