# 二维码、蓝牙、NFC 快速连接与文件传输扩展路线

- 日期：2026-12-15
- 文档性质：产品能力规划与架构边界
- 状态：**FUTURE DESIGN / NOT IMPLEMENTED AS A COMPLETE FEATURE**
- 权威位置：shua00/rebackmyphone3 / feature/lan-p2p-v2-only
- 关联：DEVICE_COMMUNICATION_PLATFORM_STRATEGY_AND_ROADMAP.md、UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md、LAN_P2P_ARCHITECTURE_DECISIONS.md、FILE_TRANSFER_MODES_AND_REMOTE_POLICY.md、PROJECT_WIDE_EVENT_DRIVEN_LOW_RESOURCE_DESIGN_PRINCIPLES.md

> 本文记录未来扩展方向，不授权当前实现。当前唯一近期主线仍是 LAN P2P 可靠性与真实设备 Baseline；不得因此提前增加蓝牙/NFC权限、后台扫描、运行时代码、协议、数据库、依赖或 UI。

## 1. 结论

在现有 LAN P2P 基础上增加二维码、Bluetooth Low Energy（BLE）、NFC 快速连接，并在认证后复用通信底座进行文件传输，**技术上可行，且具有清晰的分阶段价值**。

推荐把三种近场方式定位为不同的“引导/发现/配对入口”，而不是三套平行的文件传输系统：

- QR：人工可见、跨平台、可离线交换邀请和公钥指纹。
- NFC：近距离轻触，交换短邀请、设备身份指纹或引导令牌。
- BLE：附近设备发现、低速控制/协商和连接引导；不默认承担大文件数据面。
- LAN P2P：同一局域网可达时优先使用现有已验证路径传输。
- Wi-Fi Direct / Wi-Fi Aware：只有当“附近但不在同一 LAN”成为明确需求并通过设备兼容性验证后再评估。
- Bluetooth Classic / BLE GATT 文件传输：作为特定场景回退方案单独评估，不与 LAN 文件通道混为一谈。
- WAN / Relay：属于后续阶段，不能由二维码或蓝牙配对自动解决 NAT/互联网可达性。

## 2. 三种快速连接入口的职责

| 入口 | 主要价值 | 适合交换 | 不应承担 |
|---|---|---|---|
| QR Code | 人工扫描、跨平台、可离线 | 短期邀请、Peer 公钥/指纹、协议版本、随机 nonce、有效期、能力摘要 | 长期共享密钥、永久授权、仅凭二维码内 IP 直接认定路由可达 |
| NFC | 近距离轻触，交互步骤少 | 短邀请、配对确认信息、临时会话引导数据 | 大数据传输、持续设备发现 |
| BLE | 附近设备自动发现、低功耗协商 | 临时设备标识、能力、会话建立引导、连接参数 | 默认大文件高速数据面、无边界后台扫描 |

### 2.1 QR 邀请流程

1. 发送端生成短期、一次性或有限次数的邀请。
2. 邀请包含协议版本、稳定 Peer Identity 或公钥指纹、随机挑战材料、过期时间、必要能力和校验信息。
3. 接收端扫描后先显示待连接设备身份与用户可确认信息。
4. 双方执行 nonce challenge 和密钥持有证明；二维码内容本身不是认证完成证明。
5. 认证后交换当前 LAN 候选端点；每一条 Peer×Path 仍需完成双向可达验证。
6. 同 LAN 可达时复用 LAN 快路径；不可达则诚实显示可用替代方式，不假称已连接。

二维码不能包含静态 RESCUE_SECRET、长期 bearer token 或可以无限重放的授权票据。IP、SSID、MAC、蓝牙地址只可作为候选或展示信息，不能成为设备身份。

### 2.2 BLE 邀请/发现流程

1. 用户主动进入“附近设备”或明确启用短时发现窗口。
2. BLE 广播只携带轮换的临时标识和协议服务标识，不暴露稳定身份、聊天内容或长期密钥。
3. GATT/安全会话协商交换临时挑战和能力。
4. 完成设备身份认证与用户确认后，交换 LAN 候选路径。
5. 若同一 LAN 上存在可验证路径，优先切换到 LAN 传输；BLE 保留为引导或小控制消息通道。
6. 用户关闭窗口、配对取消或 TTL 到期后停止扫描并释放资源。

BLE 背景扫描、Android 权限、系统版本差异、厂商限制、广播可见性、连接并发和电量行为都必须按真实设备验证。不得以持续扫描作为默认空闲状态。

### 2.3 NFC 邀请流程

1. 用户主动选择“轻触连接”。
2. NFC/NDEF 交换短期邀请或引导 URI/令牌。
3. 接收端确认对端身份；必要时转入 QR 或应用内二次确认。
4. 认证完成后仍由 Network Awareness 找到并验证真实数据路径。
5. NFC 仅完成带外引导，不持有长期连接状态。

NFC 不是持续发现机制，也不意味着两台设备已经拥有高带宽通道。

## 3. 统一的连接建立状态机

建议未来统一呈现一个业务状态机，但底层 Provider 分离：

IDLE → INVITE_CREATED / DISCOVERING → CANDIDATE_FOUND → IDENTITY_VERIFIED → PATH_VALIDATING → CONNECTED → TRANSFER_READY

失败/终态至少包括：CANCELLED、EXPIRED、REJECTED、AUTH_FAILED、NO_REACHABLE_PATH、RESOURCE_UNAVAILABLE。

重要约束：
- QR、NFC、BLE 的输出只是邀请或候选，不直接写入可信 Route Registry。
- 用户确认、设备身份认证、路径可达验证是不同步骤。
- 配对成功不等于文件接收授权；每次文件 Offer 仍需接收端明确 Accept。
- 连接引导与数据传输分别记录状态和超时；一种入口失败不能污染其他入口或既有 LAN 路由。
- 同一 Peer 多入口重复发现应幂等合并，不能产生重复 Peer 或重复传输任务。

## 4. 文件传输的数据面策略

### 第一优先级：复用已验证 LAN 路径

- 复用 Peer Identity、Trust、Path Registry、Session 和 Transport 能力。
- 文件使用独立 transfer_id，与 message_id 完全隔离。
- Offer / Accept / Reject / Cancel / Resume 使用控制面。
- 数据面使用独立流式通道，优先评估 TCP；后续可按实测评估 QUIC。
- 分块、每块摘要、整文件 SHA-256、断点续传、背压、并发限制和临时文件原子提交必须具备。
- 网络切换时保留已验证块，重新验证路径后续传；不能要求从头发送，也不能把部分块当作完成。

### 第二优先级：附近但没有共同 LAN

先验证 Wi-Fi Direct 或 Wi-Fi Aware 的设备/Android 版本覆盖，再决定是否支持。它们可建立局部高速数据链路，但会引入权限、系统 API、网络并存、地址协商、OEM 差异和链路切换复杂度。

### 第三优先级：Bluetooth 文件回退

BLE 的主要价值是发现和控制。大文件通过 Bluetooth 传输通常吞吐和用户体验不如 Wi-Fi 类链路；如要支持，应作为显式、可测量的低速回退模式，并提供预计耗时、大小限制、取消和恢复策略。

## 5. 安全与隐私边界

- 使用每设备独立身份密钥；不要将应用内共享常量或长期 token 放入二维码/广播。
- 邀请包含随机数、明确有效期、一次性/有限次数使用限制和协议版本。
- 通过签名或认证密钥持有证明绑定邀请内容，防止篡改和重放。
- BLE 使用轮换临时标识，避免永久设备 ID 被附近观察者跟踪。
- 配对与文件接收分别授权；文件名只作为显示元数据，接收路径由接收端生成/选择。
- 文件传输校验完整性；若涉及敏感文件，应在传输会话中使用认证加密。
- 所有入口支持用户取消、撤销配对和清除短期邀请。
- 日志不记录二维码原文、邀请秘密、密钥、文件内容或可长期跟踪的 BLE 标识。

当前 LAN 架构决策已明确：现有共享 HMAC 常量不是设备级安全身份，也不提供消息机密性。快速连接功能不得把该旧机制包装成安全配对方案；独立设备身份与配对信任应在 Framework Design Freeze 后另行设计和审查。

## 6. 与现有架构的映射

| 现有/目标边界 | 快速连接扩展职责 |
|---|---|
| Peer Identity & Trust | 所有入口最终绑定同一稳定设备身份 |
| Discovery Providers | QR/NFC/BLE 产生邀请或候选 |
| Network Awareness | 收集本机接口、网络与路径事实 |
| Peer×Path Registry | 只有双向验证后才记录可用 LAN 路径 |
| Session / Security | 完成密钥认证、会话密钥与权限范围 |
| Route Selection | 按业务和实际可达性选择 LAN/BLE/Wi-Fi Direct 等通道 |
| File Transfer Service | 独立 transfer_id、Offer/Accept、分块账本、校验和续传 |
| Resource Governance | BLE 扫描窗口、连接数、文件并发、带宽和后台预算 |

不新增第二套设备身份系统或并行 RouteManager。每种近场技术以 Provider/Adapter 形式接入，生命周期和权限由明确的所有者管理。

## 7. 分阶段实施建议

### Q0 — 当前阶段：不实施入口扩展

完成现有 LAN P2P 的三设备真机可靠性、长消息、自动恢复和低资源 Baseline。当前架构的身份安全差距、事件驱动和资源基线必须明确记录。

### Q1 — 文件传输先行（LAN）

在 Phase 0 退出和 Framework Design Freeze 之后，完成 LAN 文件传输：Offer/Accept、分块、校验、断点续传、资源限制和进程重启恢复。先证明数据面可复用已验证 LAN Path。

### Q2 — QR 快速配对（优先入口）

QR 最容易跨 Android/PC、无需新增无线后台权限，适合首先做成快速连接入口。先实现短期邀请、身份确认和 LAN 候选发现，不先做公网邀请/远程连接。

### Q3 — BLE Nearby Discovery

在 QR 和 LAN 文件传输稳定后，增加用户主动触发的 BLE 附近发现。BLE 只负责发现/引导，优先把数据面切换到已验证 LAN。

### Q4 — NFC Tap-to-Connect

在统一邀请/配对协议稳定后接入 NFC NDEF；由于其主要价值是减少交互步骤，优先级低于 QR 和 BLE。

### Q5 — Wi-Fi Direct / Wi-Fi Aware / WAN

只有当产品需求和设备覆盖数据证明有价值时再进入专项研究。不能将其作为 LAN 稳定性工作中的顺手扩展。

## 8. 验收矩阵

- QR：过期、重放、篡改、重复扫描、错误身份、跨平台解析、取消。
- BLE：权限拒绝、扫描窗口结束、重复广播、标识轮换、后台限制、多个设备并发、断连和资源释放。
- NFC：空标签、恶意/过期标签、重复触碰、应用未安装/未启动、身份确认。
- Path：发现候选但不可达、双向验证失败、IP 变化、LAN 切换、旧路径撤销。
- File：拒绝、取消、重复 Offer、重复/损坏块、进程重启、空间不足、整文件摘要不匹配、路径切换续传。
- 资源：空闲不扫描；BLE 仅在用户授权窗口内工作；文件大流量不得阻塞 Chat ACK/控制通道。
- 现场证据：必须覆盖不同 Android API/OEM；模拟器和 CI 不能替代真实 NFC/BLE/无线共存测试。

## 9. 项目复杂度定位：与普通路由器比较

不能简单用“比路由器难几倍”量化。两者复杂度来源不同：

- 普通家用路由器的数据转发快路径通常是成熟的 L2/L3 转发、NAT、DHCP、DNS、Firewall 等固定职责；它未必需要管理每个应用 Peer 的消息持久化、身份配对、离线任务和端到端 ACK。
- 高级路由器/企业路由系统还要处理动态路由协议、策略路由、多 WAN、VPN、QoS、安全隔离、硬件卸载和高可用，其复杂度可能远高于本项目某些子系统。
- Device Finder 是运行在不可控 Android/PC 端点上的分布式应用系统：要同时处理设备身份、发现、Peer×Path 动态路由、移动 OS 生命周期、可靠消息、离线恢复、并发 ACK、文件持久化和用户授权。
- 因此，相比普通家用路由器的基础转发功能，Device Finder 的端到端应用状态与生命周期协调更复杂；相比完整企业级路由器/网络操作系统，则不能笼统断言谁更复杂。

本项目当前复杂度的主要来源不是“路由算法多高级”，而是 TrackingService 集中协调太多跨层生命周期，加上多个 Peer/Path/Lease/Owner/ACK/Outbox 状态并发变化。治理方向应是明确单一状态所有权、减少重复调度与重复状态，而不是机械增加模块。

## 10. 当前明确不做

- 不在 Phase 0 未通过时引入 QR/BLE/NFC 运行时代码或权限。
- 不让 BLE 成为默认常驻扫描器。
- 不把 QR/NFC 作为路由可达性证明。
- 不以 BLE 大文件传输替代 LAN 高速数据通道。
- 不同时建设 QR、BLE、NFC、Wi-Fi Direct、WAN/Relay 多条新路径。
- 不把近场配对成功等同于文件传输授权或文件传输完成。
- 不为扩展入口引入第二套身份、Peer Registry 或网络管理总控。

## 11. 结论

推荐产品演进顺序：

**可靠 LAN P2P → LAN 文件传输 → QR 快速配对 → BLE 附近发现 → NFC 轻触配对 → 按需求评估 Wi-Fi Direct/Wi-Fi Aware 与 WAN。**

这条路线能最大化复用当前已建设的 Peer Identity、Network Awareness、Peer×Path、Session 和可靠投递能力；每个入口只解决“如何快速找到并认证对方”，而不是重新发明传输系统。它也能避免在 LAN 基础尚未稳定时，把无线权限、后台扫描、跨链路状态和文件数据面复杂度同时引入。
