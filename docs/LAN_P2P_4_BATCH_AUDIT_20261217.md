# LAN P2P 四批审计与修复记录（2026-12-17）

## 范围与执行规则

本记录覆盖四批：长消息/分片、发现与 Peer 状态、多路径回退、跨服务集成与验收。

执行原则：先核对生产调用链和现有测试；只有可定位的实现缺陷或测试失败才修改。没有证据的行为保持不变。所有修改仅位于候选分支；不合并生产、不安装 APK、不部署 Armbian、不声称完成真机验收。

候选分支：`test/lan-p2p-recovery-init04-integration-20261217`

## 第 1 批：长消息与分片可靠性

审计内容：
- 分片按 UTF-8 字节切分；当前单片原始数据 300 bytes、消息上限 256 KiB、最大分片数 1024（实际 256 KiB 上限对应最多 874 片）。
- Android 与 Python 均验证分片元数据、索引、长度、Base64、总长度和 SHA-256。
- 接收端先持久化片段再回 fragment ACK；完整重组并成功持久化 Inbox 后才回最终 `chat.ack`。
- 重复完整消息可再次触发最终 ACK，但不会重复持久化/显示。
- 发送端按 8 片窗口保存独立 ACK bitmap；缺片选择性重传；全部 fragment ACK 但最终 ACK 丢失时发送最后一片 completion probe。
- 覆盖乱序、重复、冲突、进程重启、Inbox 持久化失败、ACK 丢失、完成探测和 517 片规模。

结论：源码与现有自动化测试没有发现足以支持修改的缺陷，本批不改代码。自动化测试不能代替真实 Wi-Fi 丢包、休眠调度和 OEM 网络切换验证；长消息真机问题仍需设备验收。

## 第 2 批：发现、Peer 状态与路径更新

审计内容：
- HELLO 只记录 suspect Peer；只有匹配 nonce、Peer ID、源端点和当前 ingress/listener 的 `peer.ack` 才激活对应路由。
- challenge nonce、端点、服务身份及 ACK 入口均有独立验证；旧 listener generation 的迟到 ACK 不能覆盖新路由。
- 次级路径发现任务绑定 Path Plan；Plan 替换后旧任务不能投递到新路径。
- 启动/恢复探测为有限次数；正常空闲状态不进行持续扫描。
- Peer×Path Registry 与 Python/兼容 SQLite 的单 Peer 端点视图语义不同，不把后者当成 Android 多路径权威状态。

观察项（未修改）：`LanPeerDiscoveryBackoff` 的进程内状态表本身没有容量上限；不同且不响应的 Peer ID 可经认证 HELLO/挑战超时进入该表。当前未取得真实流量或内存压力证据；直接采用 LRU 淘汰会削弱被淘汰 Peer 的退避语义，因此本批不引入未经验证的淘汰策略，保留为压力测试观察项。

结论：没有发现正常发现/准入链路的确定性功能缺陷；不改代码。

## 第 3 批：多路径回退

发现并修复：
- 原实现的 `TrackingService.tryLanChatFallbackDispatch()` 和 `LanAdaptiveRouteSelector.selectFallbackBindings()` 都要求 UNICAST Listener 数量大于 1。
- 在 Path A 发送竞争期间其 Lease 被撤销、Path B 仍然有效的窗口中，当前只剩一个 Listener；旧门槛会错误拒绝唯一剩余的已认证 Path B。

修复：
- 移除两处 Listener 数量门槛。
- 保留精确 RouteBinding、Path fingerprint、Listener Lease、generation 和 endpoint 的有效性检查；只有实际存在不同于失败主路径的当前有效路由时才回退。
- 加强真实 UDP 回归测试：在主路径发送中途撤销 Path A Lease，只留下 Path B，再验证生产失败处理链自动从 Path B 发送未确认分片。
- 更新旧 Python 源码契约测试，使其验证按有效备用路由选择，而不是强制旧 Listener 数量条件。

最终测试修正：回归场景已在发送过程中主动撤销 Path A Lease，清理阶段改为断言再次 compare-and-remove 返回 false；这验证的是同一 Lease 不会被重复移除，不改变运行时逻辑。

## 第 4 批：跨服务集成与验收

审计内容：
- `chat.py`、`rescue2.py`、`server2.py` 使用共同 v2 packet codec/Outbox 核心；验证 HMAC、协议版本、Peer/Service identity、源端口和目标 Peer。
- 普通消息以 message_id + sender + receiver scope 持久化；同 ID 不同 body 冲突时拒绝 ACK；重复消息可幂等回 ACK。
- fragment ACK 只证明片段已持久化；最终 `chat.ack` 才是完整消息入箱后的终态证明。
- 长消息发现存在有界的 message-only 例外：在首次 discovery window 内，前 8 片的认证 fragment ACK 可以建立临时 Outbox target（上限 64），以便发送剩余分片；它不创建/更新全局 `lan_peers`，不授予通用路由信任。短消息未知接收者仍通过 discovery window 内的认证 `chat.ack` 加入。两者均不允许普通 HELLO 或路由发现扩展旧消息收件人。
- server2 的 HTTP chat fallback 与 LAN Outbox 共用 message_id；只有设备反馈持久化且对应 Outbox ACK 成功后才清理 fallback。失败或不确定结果保留 fallback。
- 真实 UDP 多进程测试覆盖三节点双向短消息、29 片长消息、逐 Peer ACK、重复消息和坏 HMAC。
- chat.py/rescue2.py 有真实子进程 UDP 发送、进程突然退出及 Outbox 恢复测试。
- 文件传输有 Python TCP 真实 socket offer/chunk/resume/completion 测试，并与 Android 共享 frame/auth golden vectors。

结论：没有发现足以支持额外运行时代码修改的缺陷。本批不改代码。CI 的真实 socket 测试使用隔离进程/loopback 环境，不等同于真实 WLAN 广播或 Android OEM 网络环境。

## 最终 CI 与边界

最终候选 HEAD：`b8e3a2d1e84d850856a184c63b5b1957d8258354`

GitHub Actions Run：`50010358576`
- 10/10 jobs success。
- Python suite：764 tests，OK（2 项按平台条件跳过）。
- Android `testDebugUnitTest`、`assembleDebug`、`assembleRelease` 成功。
- Windows Socket Binding、Windows/Ubuntu 三节点模拟器、Windows/Ubuntu Rescue2 reference model、server2 Windows process lifecycle、Armbian package build 均成功。
- APK artifact 已上传；未安装。未部署 Armbian。

生产分支审计时 HEAD：`3fd17977792e273d9822a66073762afbdc2f658b`，本轮未修改。
PR #13 仍 Open / Draft / Unmerged。

## 阶段结论

四批代码与自动化回归审计完成。唯一确认的运行时缺陷是“主路径 Lease 撤销后只剩一个备用 Listener 时，回退被数量门槛阻断”，已修复并由最终 10/10 CI 验证。其余观察项不凭猜测改动。

Install Identity / Device Identity 继续暂缓；当前重点仍是 LAN P2P。下一阶段只安排 ZTE STA/AP/VPN/多路径、设备休眠/恢复、真实广播与长消息的真机验收，不把 CI 通过等同于现场成熟。
