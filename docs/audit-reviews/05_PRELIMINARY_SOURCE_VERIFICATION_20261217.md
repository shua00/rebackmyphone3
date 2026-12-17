# LAN P2P 第三方审计：05 批固定基线独立初核

- 日期：2026-12-17
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计材料分支：`audit/lan-p2p-third-party-package-20261217`
- 性质：我方独立源码核对的阶段性记录，不是修复提交，也不是最终统一审计结论。
- 生产代码：未修改；未合并、未部署、未构建 APK、未安装、未进行真机验收。

## 1. 本轮材料完整性核对

### 05A — TrackingService.java

固定基线原文件：
- 路径：`app/src/main/java/com/example/devicefinder/TrackingService.java`
- Blob SHA：`8aeaad3e948101b33b96a433397d3ed4d30f9d61`
- 8 个片段覆盖：1–1800、1801–3600、3601–5400、5401–7200、7201–9000、9001–10800、10801–12600、12601–14301。
- 逐片段将封装正文与固定基线对应范围比较，8/8 完全一致；按原顺序重建后与固定基线文件内容完全一致（826,755 字符）。
- 片段无缺口、无重叠。末尾换行的行数口径需注意：文件的 newline 数与不保留终止空记录的 split 行数相差 1，不应误判为缺行。

### 05B1 / 05B2 — 生产辅助类

- 19 个封装文件均可回读，BEGIN/END 标记完整。
- 逐文件将清单中的 source blob SHA 与固定基线真实 blob SHA 比较，19/19 一致。
- 原始物理行数与清单声明逐文件一致。
- 本轮核对到源文件身份和行数；尚未将 19 个封装正文逐字符重建比较，不能把此项描述为逐字符重建通过。

### 05C4 — Python / Android 契约测试

- 专用完整性提示词存在：`docs/audit-materials/LAN_P2P_GEMINI_05C4_INTEGRITY_PROMPT_20261217.md`。
- 8/8 文件回读；固定基线 commit、原始路径、source blob SHA、声明行数、实际正文行数、字符数及 BEGIN/END 标记均一致。
- 8 个源文件 blob SHA 与固定基线真实 blob SHA 逐一匹配。
- 这证明材料包本身可追溯且内容尺寸/行数吻合；不等同于证明 Gemini 当时确实按专用提示词逐文件读取。

## 2. 05 批发现独立初核

### AUD-05-001 — DHCP netmask 为 0 时硬编码 /24

**初核结论：不成立；第三方报告的源码定位与固定基线不匹配。**

报告声称固定基线的 `TrackingService.java` 存在 `resolveWifiBroadcastFromDhcp()`、`resolveWifiBroadcastFromNetwork()`、`computeIpv4Broadcast()`，并引用 `dhcpInfo.netmask == 0` 的 /24 兜底。

对固定基线完整文件（Blob SHA `8aeaad3e948101b33b96a433397d3ed4d30f9d61`）检索：
- 上述三个方法名均不存在；
- 报告引用的 DHCP netmask 兜底代码不存在；
- 实际 `getWifiBroadcastAddress()` 位于文件约第 7194 行，版本化路径使用当前 Path Plan 的显式广播地址；path-less 兼容路径读取所选 Network 的接口广播地址，找不到时回退到 limited broadcast `255.255.255.255`，并非报告描述的按 /24 猜测。

因此该项不能作为材料直接证明的缺陷，也不能按 Gemini 建议直接删除一个不存在的方法。应标记为第三方报告源码识别/行号错误，待最终报告复核时保留反证。

### AUD-05-002 — Java 本地接口枚举未过滤 Point-to-Point

**初核结论：代码缺口成立；实际影响仍有条件。**

固定基线 `LanNetworkPath.java`（Blob SHA `d8a4fdcc0358904899659198ab8d3def6414219b`）的 `enumerateLocalInterfaceCandidates()` 检查 `isUp()` 和 `isLoopback()`，但没有检查 `NetworkInterface.isPointToPoint()`。同一基线的 Python `lan_p2p_network_paths.py` 明确排除 `pointopoint` 标志。

调用链 `TrackingService.currentLanTransferPathSet()` → `buildLanTransferPathSet()` 会把不属于已识别 VPN/蜂窝接口名的本地候选加入候选集。因此，未被 ConnectivityManager 暴露/关联的私有地址 P2P 隧道接口存在进入候选集的路径。

限制：
- `LanNetworkPath` 文档将这些对象定义为候选，不等于证明一定会成功绑定、广播或发现 peer。
- 报告所述流量泄漏/错误监听影响需要以实际路径计划和 socket 绑定行为验证。
- 现有 `LanNetworkPathTest` 没有对接口枚举中的 Point-to-Point 过滤作运行时覆盖。

建议后续最小验证：为接口枚举引入可注入接口源/测试 seam，证明 up + non-loopback + private IPv4 + point-to-point 的接口不会进入候选列表；再验证候选过滤不误伤 OEM AP 接口。此处只记录测试建议，不改代码。

### AUD-05-003 — Listener READY 未检查 ResourceOwner 活性

**初核结论：局部不变量缺口存在，但报告把它提升为 READY 误报的结论过强。**

`LanChatListenerInstance.markIngressReady()` 和 `isIngressReady()` 仅检查 `stopRequested`，没有直接检查 `resourceOwner.isActive()`；`owns()` 则会检查 owner 活性。

但 TrackingService 的主要实际就绪路径还有更高层校验：
- 主监听器在 READY 发布前调用 `isPrimaryLanListenerHealthy()`；该方法通过 `instance.owns(socket, thread)`、Runtime Lease 当前性和 `lanPathLifecycle.isCurrent(pathVersion)` 复核。
- 次要 UNICAST 就绪判断 `isPathUnicastListenerReady()` 同样检查 Runtime Lease 当前性及 Path Lifecycle 当前性。

因此，局部 accessor 在 owner 失效后仍可能返回 true，但目前找到的主要服务就绪门禁并不只依赖该 accessor。尚无证据证明会产生对外可见的 READY 状态或错误收包。暂列防御性不变量加固/待验证，不列为已证实运行时故障。

### AUD-05-004 — onAvailable 乐观标记 Wi-Fi membership

**初核结论：条件性冗余协调风险，不是功能/安全缺陷。**

`WifiLanNetworkCallback` 的 NetworkRequest 只声明 `TRANSPORT_WIFI`，未附加 `NET_CAPABILITY_NOT_VPN`。`onAvailable()` 先乐观写入 Wi-Fi membership；后续 capabilities 若表明该 Network 实际是 VPN overlay，会纠正 membership 并触发再次协调。

如果 capabilities 回调晚于 100ms debounce 且第一轮协调已执行，可能发生额外一次快照/接口枚举。该发现依赖系统是否向该请求交付同时带 Wi-Fi/VPN transport 的 Network，以及事件间隔；功能状态会在 capabilities 回调后纠正。列为低优先级性能/事件合并优化，不作为阻断缺陷。

### AUD-05-005 — secondary retry 少于 primary 的一档退避

**初核结论：实现差异属实；是否为缺陷取决于产品策略，当前不成立为缺陷。**

secondary helper 明确产生 5s、15s、45s、135s，之后 NO_RETRY；primary 的实例退避状态另外产生 5s、15s、45s、135s、300s。对应测试也明确断言 secondary 第 4 次为 135s、第 5 次停止。

源码和测试证明这是当前已固化的策略差异；没有材料证明 secondary 必须与 primary 具有相同重试预算。除非产品需求明确要求一致，否则不应仅因 MAX_DELAY_MS 在 secondary helper 中不可达就改动。

### AUD-05-006 — 跨模块/真机待验证边界

保持待验证，不转化为已确认缺陷。涉及 LanChatStore 事务并发、Python 服务层真实调用链及 OEM/现场网络行为，必须分别引用对应批次源码和测试证据。

## 3. 当前阶段判定

| 项目 | 当前判定 |
|---|---|
| 05A TrackingService 材料重建 | 通过，逐片段及整体内容一致 |
| 05B1/05B2 生产类来源元数据 | 通过，19/19 blob SHA 与行数匹配 |
| 05C4 材料自身完整性 | 通过，8/8 |
| AUD-05-001 | 第三方源码定位不匹配，暂判不成立 |
| AUD-05-002 | 代码缺口成立，影响范围待行为验证 |
| AUD-05-003 | 局部不变量缺口；运行时 READY 误报未证实 |
| AUD-05-004 | 条件性冗余协调/性能风险 |
| AUD-05-005 | 固化策略差异，不足以判缺陷 |
| AUD-05-006 | 待跨模块补证 |

## 4. 尚未关闭的全局交付问题

- 当前审计分支 `docs/audit-reports/` 目录没有 `01A_GEMINI_REPORT_RAW_20261217.md`。历史对话可确认曾收到 01A 报告，但目前可检索到的历史上下文不含报告全文/发现详情，不能伪造或根据摘要重建“原始报告”。需要找回原文后再归档。
- 01C 报告已归档，但原始交付从第二节开始，第一节缺失；若无法补交，应明确把它作为报告交付不完整，而非默认为完整报告。
- 05 报告自称六项发现，但正文只有 AUD-05-001 至 AUD-05-005 五项具体发现；AUD-05-006 是待验证边界。报告摘要与正文数量不一致。
- 05 报告把 05C4 描述为“7 个源码字符串断言测试”，而材料清单是 8 个文件；必须逐文件区分测试类型，不能把 8 个全部笼统归类。

在上述全局交付问题处理前，不宣布整个第三方审计已完成最终闭环。后续统一复核继续固定基线，不修改生产代码。
