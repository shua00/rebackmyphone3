# Device Finder Peer×Path 与可靠投递架构契约
日期：2026-12-27
状态：BC-06A–F 已在 Integration 完成并通过对应精确 SHA/CI；Production runtime 未同步；OEM/现场验收仍未完成。

本文细化而不取代统一网络感知与自适应路由架构、TrackingService 所有权与生命周期设计及项目治理总控。统一网络感知文档负责总体分层；本文负责 Peer×Path、恢复授权、ACK 来源和最终发送边界。若实现与本文冲突，先审计并修订契约，不得在代码中私自形成第二套语义。

## 1. 目标与边界

同一个 Peer 可以拥有多条独立 Path。只有绑定精确 Peer×Path、endpoint、本机 OS 路径、Listener/Socket 实例及有效 Lease 的 RouteBinding 才能授权发送。恢复与 ACK 不得因异步竞态或旧端点信息跨路径借用授权。

本文不代表 LAN P2P 全部完成。发现质量、OEM 网络行为、STA/AP/VPN/漫游、真实设备交付、Rescue2 现场 final ACK、空闲功耗测量和完整 TrackingService 重构仍有独立验收门槛。

## 2. 核心实体

- Peer Identity：稳定远端设备身份，不由 IP、端口、SSID、网段或接口名定义。
- Path Identity：本机某条网络路径的身份/指纹及 Generation。Android 与 Python/Linux 的本地 Path 标识不要求相同。
- Endpoint：Peer 在某条 Path 上观察到的远端地址/端口；不是身份，也不是独立授权凭据。
- Listener/Socket：具体资源实例，必须关联实例身份、Generation/Owner 与生命周期 Lease。
- RouteBinding：已认证的 Peer×Path 路由绑定，关联 endpoint、路径元数据、Listener/Socket 实例、Generation/Version、验证状态及有效 Lease。
- Peer×Path Registry：保存每个 Peer 的多条独立路径绑定；不能退化成每 Peer 一个可发送 endpoint 的授权模型。

候选发现、单向收包、接口存在、同网段或 socket bind 成功均不能直接授予发送资格。Peer Identity、Path Identity、Endpoint、Listener/Socket 和 RouteBinding 不得合并成单一 IP/在线状态。

## 3. 持久化不变量

- lan_peers 只承担 Peer 身份记录，不作为路由授权的第二事实源。
- lan_peer_routes 是持久化 Peer×Path 路由状态的唯一权威表；route_version 单调推进，撤销/失效不能让旧授权复活。
- Path-bound challenge 必须关联精确 Peer×Path 与本地 ingress Path。
- 旧 endpoint 字段、缓存或兼容标记只能作为来源/诊断/候选信息，不能绕过当前 RouteBinding 验证。
- Schema 校验与迁移必须 fail-closed；版本化数据库中的畸形路由布局不得静默丢弃或重建可信路由行。

## 4. OS ingress Path metadata

- Linux 使用既有 UDP Socket 的 IP_PKTINFO 与 recvmsg/sendmsg；Windows 使用既有 Socket 的 WSARecvMsg/WSASendMsg IP_PKTINFO 能力。
- server2/rescue2/chat 将 ingress Path metadata 作为内部非 wire 属性，经既有 bounded dispatcher 传递。
- 本机路径元数据不得写入远端可控 JSON；不得信任远端自报的本地接口/路径身份。
- 不为每个接口额外创建 socket/thread；metadata 复用既有 socket 与 dispatcher。

## 5. RecoverySnapshot 与最终发送授权

RecoverySnapshot 是不可变决策输入快照，不是授权本身。它保留目标、消息/Outbox 状态、精确 Route token、Path metadata、endpoint、Lease/Owner/Generation、attempt/retry 状态及最新 ACK bitmap 等必要事实。

发送前必须在最终事务/门禁内重新读取并比较 Peer、目标、消息、Route/Path token、endpoint、Path metadata、Listener/Socket/Owner/Generation、Lease、Outbox/target 状态、retry/backoff 与最新 ACK bitmap。任一项不匹配即拒绝发送。禁止 endpoint-only、旧缓存或 sendto fallback 绕过路径授权。

## 6. Android Gate

- LanPathLifecycle.reconcileCompletePlan() 是完整路径计划与 Generation 发布的单一协调写入点。
- Path 状态、Route publication、dispatch suppression、retire/invalidation 在对应 Path Write Gate 下线性化。
- fixed-target send 在现有 Path Read Gate 内、紧邻 socket send，复核捕获的精确 RouteBinding、Peer、endpoint、PathVersion、Listener/Socket 实例、Owner/Generation 与有效 Lease。
- Registry 普通候选读取必须无副作用；不得在 Path Gate 内执行 SQLite。
- ACK ingress receipt 按既有 Gate/Receipt 规则处理；receipt 退休后可有限持久化收尾，但不得继续发送/恢复 continuation。

## 7. Python 最终发送与事务边界

- server2/rescue2/chat 的 fixed-target initial send、retry/recovery、fragment continuation 必须进入同一条消费 Route token 的 final dispatcher，并使用 path-bound send adapter。
- 复用既有 SQLite 与 socket/send lock；不增加平行授权框架或 endpoint-only fallback。
- 当前接受的事务边界为一个 datagram，或最多 8 个 datagram 的 bounded fragment flight；不是整条长消息、等待或整个 retry 生命周期的事务。
- 事务内重新验证最新 ACK bitmap 与 Route/target/Lease；成功发送证据逐 datagram 记录。不得未经新审计改成 per-datagram 或扩大成无界 flight。

## 8. ACK provenance

必须分离 ACK ingress evidence、attempt provenance 与 successful-egress provenance。ACK ingress 不得覆盖本地成功发送证据，也不得被当作本地发送成功。已知 fixed target 的 ACK 必须匹配认证 sender endpoint 与本地 OS ingress Path，并遵守 latest-successful-egress 语义。

当前保留单一 latest-successful-egress slot，不增加历史 ledger。后续成功发送切换到 Path B 后，迟到的 Path A ACK 可被拒绝并导致有限重传；不得无新证据重开该决策。首次发现窗口中的未知 Peer ACK admission 受短窗口、固定 recipient snapshot 和分片上限约束；普通 HELLO/route discovery 不得扩张收件人集合。

## 9. Path A → Path B

只有真实 Path A 发送失败处理链才能触发有界 fallback：dispatchLanChatTargetPacket() → handleLanChatPrimaryDispatchFailure() → 捕获并独立验证新的 Path B → 相同最终发送门禁。测试必须从真实发送入口制造 Path A 失败并观察 Path B 真实发送；不得直接调用 fallback helper 冒充生产链。不得无界 fan-out 或跨路径复用 Path A 授权。

## 10. TrackingService 长期职责

TrackingService 是 Android 服务生命周期与业务编排入口，不是第二套 Peer×Path 授权实现。它可以协调 Network Snapshot、Path Plan、Listener Lease、Discovery、Outbox、ACK 与恢复，但必须消费既有 Path lifecycle、Listener runtime、Peer×Path Registry、Selector、Path Gate 和业务存储边界。

未来重构按已审计职责 seam 渐进提取，每次一个 seam，保持原有生产调用链和生命周期测试；不得一次性拆分整个 TrackingService，不得在 Service 内复制 route table、route version、Lease 或 final authorization。Service ownership 细节仍以 TrackingService 专题设计为准。

## 11. 资源与近零能耗

- 网络感知以 NetworkCallback/OS 事件、Peer 状态变化和真实业务 ACK/RTT 为主；不得引入常态周期接口扫描或无界探测。
- 普通单路径快路径保持低分配；多路径候选仅在确有需要时构造。
- BC-06 未新增常驻 worker/thread/timer/polling/scan/socket/listener/multicast lock/wake lock。
- Python ingress Path resolution 当前会在入站流量时枚举本机接口，属于 active-burst 成本；应测量分片突发 CPU/耗时后再决定是否做 demand-driven cache。
- 当前没有 idle CPU、wakeup、battery 或 OEM 功耗实测，不得宣称 near-zero-energy 已实测。

## 12. 状态矩阵（2026-12-27）

| 项目 | Integration | Production | 真实设备/现场 |
|---|---|---|---|
| BC-06A–F | COMPLETE；BC-06F SHA 0eb79f960a584c5a3b7b9048c848d745f92f14e0，Run #52087552403 14/14 SUCCESS | Runtime 未同步；PR #17/#19 未合并 | OEM STA/AP/VPN/漫游未完成 |
| U28 | Integration code/CI authorization layer CLOSED | 未推广 | 不等于现场交付验证 |
| U01 | ART API30/API35 Run #52090413360 FAILED，继续 OPEN | 未同步 | 不适用作交付结论 |
| ZTE → Rescue2 final ACK | 不因 BC-06 自动关闭 | 未同步 | UNVERIFIED |
| Idle energy / burst CPU | 未测量 | 未测量 | 未测量 |

BC-06F 对应 Android 720/720、Python 688 pass/1 skipped、Windows/Linux 选定三节点模拟与竞争测试、E4 双 AVD direct UDP 等证据；这些是 Integration/CI/AVD 层证据，不替代 OEM 真机与现场安装版本证据。详见 Integration Workstream Register §1320。

## 13. 后续修改规则

任何修改本契约的批次必须说明受影响实体/Gate/事务/协议/schema/业务边界；提供 route replacement、Lease/Generation 失效、ACK 迟到/重复、目标终态、Path A→B 正反向竞态测试；证明单路径 idle 不新增扫描/轮询/唤醒/socket/listener/多余流量；提供 Android/Python 一致性证据；区分 Integration、Production、CI、AVD、OEM/现场状态；并同步更新统一网络感知主文档与工作线登记册，涉及 Service ownership 时同步更新其专题设计。

不得仅因接口更抽象而增加 Manager/Registry/Worker 平行层；不得以性能优化为由放宽身份认证、ACK 来源、RouteBinding 或最终发送门禁。