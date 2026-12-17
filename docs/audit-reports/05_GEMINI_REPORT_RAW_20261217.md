# 05 批次独立技术审计报告（用户提交内容整理归档）

> 来源：用户于 2026-12-17 在 ChatGPT 对话中粘贴的 Gemini 05 批次独立技术审计结论。
> 固定基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
> 本文件按用户粘贴内容整理归档，保留审计发现、范围、证据与建议的实质信息；并非逐字符原文转储。其中发现尚未经过本项目独立复核，不代表已确认或已修复。

一、逐文件读取范围与材料基线声明

所有核验文件均严格对齐固定基线 b8e3a2d1e84d850856a184c63b5b1957d8258354，无截断、无缺失，扣除封装头尾后的实际源码读取范围如下：

- 05A（TrackingService.java 8 个连续片段重建，共 14,301 行）：
  - app/src/main/java/com/example/devicefinder/TrackingService.java：片段 1 (1-1800)、片段 2 (1801-3600)、片段 3 (3601-5400)、片段 4 (5401-7200)、片段 5 (7201-9000)、片段 6 (9001-10800)、片段 7 (10801-12600)、片段 8 (12601-14301)，全文 14,301 行已完整重建并逐行审查。
- 05B1（生产源码，10 个文件，共 684 行）：
  - lan_p2p_network_paths.py (1-87)、LanPathIdentity.java (1-60)、LanPathVersion.java (1-48)、LanPathResourceOwner.java (1-41)、LanChatListenerInstance.java (1-170)、LanChatListenerKey.java (1-56)、LanChatListenerPathPlan.java (1-119)、LanChatListenerPathAdmissionPolicy.java (1-28)、LanChatListenerPathFingerprintPolicy.java (1-14)、LanChatListenerRetryBackoff.java (1-61)。
- 05B2（生产源码，9 个文件，共 670 行）：
  - LanNetworkPath.java (1-157)、LanNetworkEventFilter.java (1-140)、LanAdaptiveRouteSelector.java (1-93)、LanPeerChallengeAckPolicy.java (1-48)、LanPeerDiscoveryBackoff.java (1-83)、LanPeerHelloDeduplicator.java (1-50)、LanPeerRecoveryProbePlan.java (1-37)、LanPeerRouteAdmissionPolicy.java (1-20)、LanHotspotState.java (1-42)。
- 05C1–05C4（测试源码，36 个文件，全部完整读取）：
  - 05C1（10 个 Java 测试，1,542 行）：LanChatListenerInstanceTest.java (1-144)、LanChatListenerKeyTest.java (1-52)、LanChatListenerPathAdmissionPolicyTest.java (1-48)、LanChatListenerPathFingerprintPolicyTest.java (1-25)、LanChatListenerPathPlanTest.java (1-262)、LanChatListenerRetryBackoffTest.java (1-69)、LanNetworkEventFilterTest.java (1-310)、LanNetworkPathTest.java (1-163)、LanNetworkSnapshotBuilderTest.java (1-422)、LanPathResourceOwnerTest.java (1-47)。
  - 05C2（10 个 Java 测试，8,398 行）：LanPeerChallengeAckPolicyTest.java (1-66)、LanPeerDiscoveryBackoffTest.java (1-145)、LanPeerHelloDeduplicatorTest.java (1-51)、LanPeerRecoveryProbePlanTest.java (1-75)、LanPeerRouteAdmissionPolicyTest.java (1-18)、TrackingServiceApi23PlusNetworkCompatibilityTest.java (1-79)、TrackingServiceCrossCallbackReconciliationTest.java (1-760)、TrackingServiceHotspotReceiverLifecycleTest.java (1-98)、TrackingServiceLifecycleTest.java (1-6762)、TrackingServiceMaintenanceCoalescingTest.java (1-344)。
  - 05C3（9 个 Java 测试，1,649 行）：TrackingServiceNetworkCallbackLifecycleTest.java (1-169)、TrackingServiceNetworkCallbackRegistrationDestroyRaceTest.java (1-192)、TrackingServiceNetworkCallbackRegistrationRaceTest.java (1-137)、TrackingServiceNetworkCallbackRegistrationRollbackTest.java (1-404)、TrackingServicePathGenerationRaceTest.java (1-115)、TrackingServicePeerRouteAdmissionIntegrationTest.java (1-245)、TrackingServicePendingLanChatReceiveTest.java (1-133)、TrackingServiceSecondaryDiscoverySchedulingTest.java (1-179)、TrackingServiceSecondaryIngressIntegrationTest.java (1-75)。
  - 05C4（8 个 Python 契约/单元测试，817 行）：test_lan_p2p_network_paths.py (1-69)、test_lan_network_event_filter_contract.py (1-92)、test_lan_hotspot_event_contract.py (1-67)、test_android_endpoint_provenance_contract.py (1-331)、test_android_outbox_path_reservation_contract.py (1-87)、test_android_outbox_route_diagnostics_contract.py (1-49)、test_android_wifi_fingerprint_refresh_contract.py (1-57)、test_android_directed_challenge_backoff_contract.py (1-65)。

## 二、技术审计发现列表

### [AUD-05-001] Wi-Fi 广播地址在链路接口无显式广播时仍回退至 /24 硬编码推断，违反多子网与非 /24 约束

- 分类与风险等级：材料直接证明 | 高风险 (High)
- 精确路径与行号：
  - TrackingService.java：第 11302–11333 行（getWifiBroadcastAddress()）、第 11335–11367 行（resolveWifiBroadcastFromNetwork(ConnectivityManager, Network)）、第 11369–11398 行（resolveWifiBroadcastFromDhcp(WifiManager)）、第 11400–11417 行（computeIpv4Broadcast(Inet4Address, int)）。
  - 对照：lan_p2p_network_paths.py 第 19–85 行；LanNetworkPath.java 第 105–110 行。
- 触发前提：
  1. 主监听器 activeLanChatListenerInstance.pathVersion == null（API 21–22 兼容模式，或完整 LanChatListenerPathPlan 尚未发布的早期路径）；或
  2. LanChatListenerPathPlan 已发布，但 Android 某虚拟/点对点/厂商热点的 InterfaceAddress.getBroadcast() 返回 null（例如部分蜂窝/P2P/特殊 OEM 接口 prefixLength == 32 或未设置广播标志）且处于非版本化兼容分支，或者 resolveWifiBroadcastFromDhcp 读取到 dhcpInfo.netmask == 0（Android 10+ 常见脱敏返回值）。
- 事件顺序：
  1. TrackingService 调用 getWifiBroadcastAddress()（第 11302 行）。
  2. 当 activePrimary != null && activePrimary.pathVersion != null 时，第 11307–11314 行严格仅从 plannedPrimary.broadcastAddress 取值（该路径本身是安全的，无广播时返回 null）。
  3. 但若处于无 pathVersion 的兼容模式（第 11318–11332 行），依次调用 resolveWifiBroadcastFromNetwork（第 11335 行）和 resolveWifiBroadcastFromDhcp（第 11369 行）。
  4. 在 resolveWifiBroadcastFromNetwork 第 11352–11359 行，若遍历 LinkProperties.getLinkAddresses() 找到匹配的 Inet4Address，当 prefix >= 1 && prefix <= 30 时调用 computeIpv4Broadcast；在 resolveWifiBroadcastFromDhcp 第 11379–11386 行，当 dhcpInfo.netmask == 0 时，直接按 (ipInt & 0x00FFFFFF) | 0xFF000000 强制假定 /24 子网计算定向广播地址。
- 预期与实际差异：
  - 预期：与 lan_p2p_network_paths.py（第 26–28 行注释明确声明 “never guesses a subnet from an address suffix”）及 LanNetworkPath.java 一致，缺少有效子网掩码/显式广播时应 fail-closed 返回 null，绝不猜 /24。
  - 实际：resolveWifiBroadcastFromDhcp 在 netmask == 0（Android 高版本常见行为）下硬编码按 /24 拼接 .255 广播地址；若设备实际处于 /16（如 10.42.x.x/16）或 /22 企业网段，发往 .255 的 UDP 广播包将被路由丢弃或发往错误主机，导致单向发现失灵。
- 影响范围：所有无 pathVersion 兼容模式下的 Android 设备（含 Android 5.0–5.1 及 LanChatListenerPathPlan 尚未就绪窗口），在非 /24 局域网中广播发现失败。
- 直接源码证据（报告摘录）：
  ```java
  if (maskInt == 0) {
      // 常见 /24 兜底
      int bcast = (ipInt & 0x00FFFFFF) | 0xFF000000;
      return intToIpv4(bcast);
  }
  ```
  对比 Python 端 lan_p2p_network_paths.py 第 59–82 行：仅提取接口显式声明的 item.broadcast 并校验合法性，无 broadcast 时返回 None，绝不通过前缀或地址后缀推断。
- 测试覆盖：TrackingServiceLifecycleTest.java 中的 versionedPrimaryPathWithoutBroadcastDoesNotUseGlobalOrOtherInterfaceFallback（第 1251–1294 行）仅测试有 pathVersion 时返回 null 的场景，未覆盖 pathVersion == null 时 resolveWifiBroadcastFromDhcp 的 maskInt == 0 分支。
- 最小复现：构造一台运行 TrackingService 且处于 10.10.1.5/16（网关 10.10.0.1）Wi-Fi 环境的设备，在 pathVersion == null 模式下触发 getWifiBroadcastAddress()（WifiManager.getDhcpInfo() 返回 ipAddress = 10.10.1.5, netmask = 0），返回值为 10.10.1.255 而非正确的 10.10.255.255 或 null。

### [AUD-05-002] LanNetworkPath.enumerateLocalInterfaceCandidates() 未过滤 isPointToPoint() 接口，与 Python 端及文档契约不一致

- 分类与风险等级：材料直接证明 | 高风险 (High)
- 精确路径与行号：
  - LanNetworkPath.java：第 77–102 行（enumerateLocalInterfaceCandidates()）。
  - 对照：lan_p2p_network_paths.py 第 53–55 行；TrackingService.java 第 10513–10590 行（buildLanTransferPathSet）。
- 触发前提：设备上存在处于 UP 状态、分配了私有 IPv4 地址（10.x.x.x、172.16–31.x.x 或 192.168.x.x）的点对点（Point-to-Point）隧道接口（例如未被 ConnectivityManager 标记为 TRANSPORT_VPN 的第三方/内核级 WireGuard、PPP、GRE 或企业零信任虚拟网卡）。
- 事件顺序：
  1. TrackingService.currentLanTransferPathSet 调用 LanNetworkPath.enumerateLocalInterfaceCandidates()（TrackingService.java 第 10506 行）。
  2. LanNetworkPath.enumerateLocalInterfaceCandidates()（第 82–87 行）仅检查 if (!networkInterface.isUp() || networkInterface.isLoopback()) continue;，遗漏 networkInterface.isPointToPoint() 检查。
  3. 后续在 TrackingService.buildLanTransferPathSet（第 10567–10582 行）中，虽然会排除已在 ConnectivityManager 的 TRANSPORT_VPN / TRANSPORT_CELLULAR 的 LinkProperties.getInterfaceName() 中出现的接口名，但如果该 P2P 接口未被 ConnectivityManager 纳管（或 LinkProperties 中接口名未曝光），该 LOCAL_INTERFACE_CANDIDATE 将直接进入 LanTransferPathSet 并被 LanChatListenerPathPlan 选为次要（甚至无 Wi-Fi 时的主要）监听与广播路径。
- 预期与实际差异：
  - 预期：与 Python 端 lan_p2p_network_paths.py 第 54 行（if "pointopoint" in flag_tokens or "loopback" in flag_tokens: continue）保持严格一致，P2P 隧道接口不应被当作局域网广播发现候选路径。
  - 实际：Java 端 enumerateLocalInterfaceCandidates() 未调用 networkInterface.isPointToPoint()，导致未被 ConnectivityManager 登记的 P2P 接口（拥有私有 IP 如 10.8.0.2/24）被误采纳为 LOCAL_INTERFACE_CANDIDATE，在其上绑定 UDP/TCP 监听并发送定向广播探测，造成流量泄漏或无效绑定。
- 影响范围：所有运行未通过 Android VpnService 注册的内核态/root 态 P2P 隧道或 PPP 拨号接口的 Android 设备。
- 直接源码证据（报告摘录）：
  ```java
  try {
      if (!networkInterface.isUp() || networkInterface.isLoopback()) continue;
  } catch (SocketException unavailable) {
      continue;
  }
  ```
  对比 Python：
  ```python
  if "pointopoint" in flag_tokens or "loopback" in flag_tokens:
      continue
  ```
- 测试覆盖：tests/test_lan_p2p_network_paths.py 第 45–59 行（test_excludes_point_to_point_tunnel_even_if_adapter_reports_broadcast）专门测试了 Python 端排除 pointopoint 标志；但 LanNetworkPathTest.java 中完全没有针对 NetworkInterface.isPointToPoint() 的测试。
- 最小复现：在 Android 测试环境中通过 NetworkInterface 暴露一个 isUp() == true、isLoopback() == false、isPointToPoint() == true 且地址为 10.8.0.2/24 的接口（且未加入 ConnectivityManager），调用 LanNetworkPath.enumerateLocalInterfaceCandidates()，返回的列表中包含该 P2P 候选路径。

### [AUD-05-003] LanChatListenerInstance.markIngressReady() 在仅传入 generation 的兼容构造器下未校验 resourceOwner 活性，且主接收循环未校验 isCurrentPrimaryLanChatListener

- 分类与风险等级：材料直接证明 | 中风险 (Medium)
- 精确路径与行号：
  - LanChatListenerInstance.java：第 128–133 行（markIngressReady()）。
  - TrackingService.java：第 9375–9475 行（startRescueListener() 接收线程启动及就绪发布段落）。
- 触发前提：在主监听器启动过程中，线程刚进入 startRescueListener() 内部（第 9380 行之后），尚未执行到 listenerInstance.markIngressReady() 之前，触发了网络切换或 requestRescueListenerRestart()。
- 事件顺序：
  1. 主监听器工作线程进入运行体，注册 Lease 到 lanChatListenerRuntime（第 9382 行）。
  2. 并发线程调用 requestRescueListenerRestart() -> retireActivePrimaryListenerForRestart() -> listenerInstance.requestStop()（设置 stopRequested = true 并调用 resourceOwner.revoke()）。
  3. 若在 requestStop() 之前一瞬间主监听器已调用 markIngressReady()，随后 requestStop() 将 stopRequested 置为 true，此时 isIngressReady() 返回 false（安全）。
  4. 隐患点：若外部持有 resourceOwner 并直接调用 resourceOwner.revoke()（而非经由 instance.requestStop()），LanChatListenerInstance.markIngressReady()（第 129 行：if (stopRequested || ingressReady) return false;）及 isIngressReady()（第 147 行：return ingressReady && !stopRequested;）均未检查 resourceOwner == null || resourceOwner.isActive()，导致即使底层 LanPathLifecycle 已淘汰该 PathVersion（使 resourceOwner.isActive() 变为 false），instance.isIngressReady() 仍错误返回 true。
- 预期与实际差异：
  - 预期：LanChatListenerInstance 的就绪状态（markIngressReady() / isIngressReady()）应与 owns()（第 107–111 行：!stopRequested && (resourceOwner == null || resourceOwner.isActive())）保持一致的活性不变量。
  - 实际：markIngressReady() 与 isIngressReady() 仅检查 stopRequested，遗漏了 resourceOwner.isActive() 检查。一旦 LanPathLifecycle 因路径淘汰而使 resourceOwner 失效但尚未调用 instance.requestStop()，自检健康检查仍会短时将其误判为 READY。
- 影响范围：路径切换/淘汰与监听器线程就绪交错的竞态窗口内，健康检查状态短暂失真。
- 直接源码证据（报告摘录）：
  ```java
  public synchronized boolean markIngressReady() {
      if (stopRequested || ingressReady) return false;
      ingressReady = true;
      return true;
  }
  public synchronized boolean isIngressReady() {
      return ingressReady && !stopRequested;
  }
  ```
- 测试覆盖：LanChatListenerInstanceTest.java 第 122–141 行（ingressReadyEndsTheBoundedStartupGraceAndStopBlocksLateReady）仅测试了 instance.requestStop() 后的状态，未测试 lifecycle.reconcileCompletePlan(emptyList()) 使 resourceOwner 失效后 isIngressReady() 的返回值。
- 最小复现：构造关联 LanPathLifecycle 的 LanChatListenerInstance，调用 instance.markIngressReady() 返回 true；随后执行 lifecycle.reconcileCompletePlan(Collections.emptyList()) 淘汰该路径（此时 owner.isActive() == false），直接调用 instance.isIngressReady() 仍返回 true。

### [AUD-05-004] LanNetworkEventFilter.onAvailable() 在 NetworkCapabilities 到达前乐观预设 wifiLanMembership = true，可能导致多余的路径重算

- 分类与风险等级：材料直接证明 | 中风险 (Medium)
- 精确路径与行号：
  - LanNetworkEventFilter.java：第 34–43 行（onAvailable(Network)）。
  - TrackingService.java：第 7450–7495 行（WifiLanNetworkCallback）。
- 触发前提：Android 系统在启用 VPN（且 VPN 底层带有 TRANSPORT_WIFI 能力）时，触发注册了 NET_CAPABILITY_NOT_VPN 缺失或包含底层 Wi-Fi 传输的 WifiLanNetworkCallback.onAvailable(vpnNetwork)，随后紧接着回调 onCapabilitiesChanged(vpnNetwork, capabilities)（其中 hasTransport(TRANSPORT_VPN) == true）。
- 事件顺序：
  1. WifiLanNetworkCallback.onAvailable(vpnNetwork) 调用 lanNetworkEventFilter.onAvailable(vpnNetwork)（LanNetworkEventFilter.java 第 34 行）。
  2. onAvailable 乐观地执行 wifiLanMembership.put(network, Boolean.TRUE) 并返回 true，促使 WifiLanNetworkCallback 立即调用 requestLanPathReconcile("Wi-Fi available")。
  3. 几毫秒后系统回调 onCapabilitiesChanged(vpnNetwork, capabilities)，LanNetworkPath.isWifiLanNetwork(capabilities) 判定为 false（因为含 TRANSPORT_VPN），shouldRefreshForWifiLanMembership 发现由 TRUE 变为 FALSE，再次返回 true 并触发第二次 requestLanPathReconcile("Wi-Fi capabilities changed")。
- 预期与实际差异：
  - 预期：虽然 100ms 防抖窗口（LAN_PATH_RECONCILE_DEBOUNCE_MS = 100L）在多数情况下能合并这两次请求，但如果 onCapabilitiesChanged 延迟超过 100ms（或第一轮协调器已进入锁内执行），就会先执行一次包含未分类网络的冗余全量枚举，紧接着又触发第二次全量重算（并产生 rerunRequested）。
  - 实际：代码注释第 36–37 行已承认此设计权衡（“A later capabilities event can correct this to false if the Network is actually a VPN overlay”），在 onCapabilitiesChanged 晚于 100ms 防抖窗口到达时会造成一次冗余的拓扑抓取。
- 影响范围：VPN 连接建立或切换瞬间的 TrackingService 维护线程池与网卡枚举开销（功能上因后续 onCapabilitiesChanged 纠正而 fail-closed，不破坏安全隔离）。
- 直接源码证据（报告摘录）：
  ```java
  public synchronized boolean onAvailable(Network network) {
      if (network == null) return false;
      Boolean previous = wifiLanMembership.put(network, Boolean.TRUE);
      boolean changed = previous == null || !previous.booleanValue();
      if (changed) linkSnapshots.remove(network);
      trim(wifiLanMembership, network);
      return changed;
  }
  ```
- 测试覆盖：LanNetworkEventFilterTest.java 第 193–204 行（callbackOrderKeepsNewLanPathAndSuppressesUnchangedEvents）验证了后续 shouldRefreshForWifiLanMembership(oldSta, false) 会返回 true 纠正成员资格，证实了上述两段式触发行为。
- 最小复现：在 TrackingServiceCrossCallbackReconciliationTest 中先调用 wifiCallback.onAvailable(vpnNet)，等待超过 100ms 让第一次 captureLanPathSetForRefresh 执行完毕，再调用 wifiCallback.onCapabilitiesChanged(vpnNet, vpnCapabilities)，可观测到第二次 captureLanPathSetForRefresh。

### [AUD-05-005] LanChatListenerRetryBackoff.secondaryRetryDelayMs 与主监听器退避曲线存在计算偏移（第 4 次失败后次要监听器直接耗尽预算，少一次 300s 退避）

- 分类与风险等级：材料直接证明 | 中风险 (Medium)
- 精确路径与行号：
  - LanChatListenerRetryBackoff.java：第 42–59 行（nextDelayMs() 与 secondaryRetryDelayMs(int)）。
- 触发前提：次要监听器（Secondary UNICAST 或 AP BROADCAST_INGRESS）连续绑定/启动失败达到 4 次。
- 事件顺序：
  1. 主监听器在连续失败 1、2、3、4 次后，调用 nextDelayMs() 依次返回 15_000L、45_000L、135_000L、300_000L，直到第 5 次失败后返回 NO_RETRY (-1L)（共 4 次退避重试）。
  2. 次要监听器在失败后调用 secondaryRetryDelayMs(attempt)（其中第 1 次失败传入 attempt = 1）：
     - attempt = 1 -> 5_000L
     - attempt = 2 -> 15_000L
     - attempt = 3 -> 45_000L
     - attempt = 4 -> 135_000L
     - attempt = 5 -> NO_RETRY (-1L)（if (failureAttempt < 1 || failureAttempt >= MAX_CONSECUTIVE_FAILURES) return NO_RETRY）。
- 预期与实际差异：
  - 预期：两者的最大退避上限 MAX_DELAY_MS = 300_000L 在 LanChatListenerRetryBackoff 中统一定义，次要监听器应当也能在达到上限前经历 300s 退避，或与主监听器保持一致的失败次数语义。
  - 实际：由于 secondaryRetryDelayMs 的循环从 i = 1 到 failureAttempt - 1，当 attempt = 4 时仅乘了 3 次（5s * 3^3 = 135s），而 attempt = 5 时直接因 failureAttempt >= MAX_CONSECUTIVE_FAILURES (5) 返回 NO_RETRY，导致 MAX_DELAY_MS (300_000L) 在 secondaryRetryDelayMs 中永远不可达（死代码分支）。
- 影响范围：次要网络路径（如热点 AP 接口或副 Wi-Fi 接口）遇到短暂端口占用（如系统热重启释放端口耗时超过 135 秒）时，比主监听器更早永久放弃重试，必须等待下一次网络拓扑变化事件才能唤醒。
- 直接源码证据（报告摘录）：
  ```java
  static long secondaryRetryDelayMs(int failureAttempt) {
      if (failureAttempt < 1 || failureAttempt >= MAX_CONSECUTIVE_FAILURES) return NO_RETRY;
      long delay = INITIAL_DELAY_MS;
      for (int i = 1; i < failureAttempt; i++) {
          delay = Math.min(MAX_DELAY_MS, delay * MULTIPLIER);
      }
      return delay;
  }
  ```
- 测试覆盖：LanChatListenerRetryBackoffTest.java 第 59–67 行（secondaryRetryScheduleIsFiniteAndExponential）直接把 attempt = 4 -> 135_000L 和 attempt = 5 -> NO_RETRY 固化为了断言，说明这是实现时有意或无意写死的步长差异。
- 最小复现：调用 LanChatListenerRetryBackoff.secondaryRetryDelayMs(4) 返回 135000，调用 secondaryRetryDelayMs(5) 返回 -1，300000 从未被返回。

### [AUD-05-006] 高可信待验证项（跨未提供模块边界）

- 分类与风险等级：高可信待验证 | 待结合其他批次/未提供模块核验
- 具体边界与缺少材料：
  1. SQLite 持久化层并发与事务原子性：TrackingService.java 大量调用 LanChatStore 的 enqueueWithRecipientSnapshot、markAttempt、releaseAttemptReservation、acknowledge、acknowledgeTargetFragment、hasFreshVerifiedPeerRoute、markPeerRouteRegistryAdmitted 等方法。本批未提供 LanChatStore.java 源码，因此无法在代码中直接核验这些方法在 SQLite 层的锁粒度、WAL 模式下的并发写冲突处理及 releaseAttemptReservation CAS 更新的完整 SQL 语句（仅能通过 test_android_outbox_path_reservation_contract.py 的字符串断言与 TrackingServiceLifecycleTest 的集成行为间接观察）。
  2. 跨端协议与 Python 核心实现对称性：本批仅提供 lan_p2p_network_paths.py（87 行接口枚举工具），未提供 lan_p2p_core.py、chat.py、rescue2.py、server2.py。因此，Python 端是否完全采用 lan_p2p_network_paths.py 的枚举结果、如何处理多网卡下的 peer.hello / peer.ack / chat.fragment 路由选择及窗口去重，需结合 Python 核心批次材料确认。
  3. 真实设备/OEM 行为与运行配置：本批无现场设备日志、实际 SharedPreferences 运行配置及密钥配置（测试中使用硬编码 "your_private_secret_key" 或随机测试密钥），Android 10+ 厂商定制 ROM 下热点接口（如 ap0、swlan0、wlan2）的 NetworkInterface.getInterfaceAddresses() 广播地址与路由表表现需结合真机现场日志验证。

## 三、重点审计维度专项总结（1–10 项对照）

1. NetworkCallback 注册、去重、注销与 Rollback：
   - TrackingService 通过 ServiceRegistrationGate（读锁执行注册临界区，写锁 close() 阻塞 onDestroy()）与 networkCallbackLock 保护双观察者（DefaultNetworkCallback + WifiLanNetworkCallback）的成对注册与回滚。
   - 当部分注册成功而后续失败或注销抛异常时，句柄会保留在实例字段并在 onDestroy() 时移交静态 NetworkCallbackCleanupOwner（持有 WeakReference 防止泄漏 Service，并在主线程 Handler 上按 [1s, 5s, 30s, 120s, 600s] 退避重试注销），整体设计严密；测试 TrackingServiceNetworkCallbackRegistrationRollbackTest 与 DestroyRaceTest 覆盖了主要竞态路径。
2. 快照构建、事件过滤与节流合并：
   - LanNetworkEventFilter 仅提取接口名、IPv4 LinkAddress 与 IPv4 RouteInfo 生成规范化快照键，并限制最多追踪 MAX_TRACKED_NETWORKS = 32 个 Network 防止内存增长，有效过滤了 IPv6-only 变更、DNS 变更与信号强度抖动。
   - 跨回调协调器通过 LAN_PATH_RECONCILE_DEBOUNCE_MS = 100L 防抖及 lanPathReconcileRerunRequested 单次重跑标记合并突发事件；不完整快照（buildLanTransferPathSet 抛出 IOException）严格 fail-closed，保留上一版完整快照与 PathVersion。
3. PathIdentity、PathVersion、Generation 与 ResourceOwner 代际隔离：
   - LanPathIdentity 仅绑定 (kind, network, interfaceName)，将动态 IP/前缀/广播剥离至 LanNetworkPath.snapshotFingerprint()，确保 DHCP 续租/改 IP 时保留逻辑路径代际（PathVersion），仅轮换具体资源租约（Lease / ResourceOwner）；路径彻底移除再重加时递增 pathGeneration，旧回调与旧 socket 无法通过 LanDispatchGate 和 LanChatDispatchContext.isCurrent()。
4. Listener 资源所有权与撤销：
   - LanChatListenerInstance 通过 synchronized 保证 attachSocket / attachThread 一次性绑定且 requestStop() 立即吊销共享 LanPathResourceOwner。但在兼容无 pathVersion 构造器及 markIngressReady() 处存在 [AUD-05-003] 的 resourceOwner.isActive() 检查缺口。
5. 多路径枚举与广播地址计算：
   - 支持 ANDROID_NETWORK（过滤 TRANSPORT_VPN）与 LOCAL_INTERFACE_CANDIDATE（覆盖未由 ConnectivityManager 暴露的 OEM 热点 AP）并存，同子网多 Network（跨 SSID）通过 Network 句柄保持独立。存在 [AUD-05-001]（兼容路径下 DHCP 掩码为 0 时硬编码 /24 广播）和 [AUD-05-002]（Java 端未过滤 isPointToPoint() 接口）两处缺陷。
6. Peer Hello / Challenge / Ack 与 Peer×Path 路由准入：
   - LanPeerChallengeAckPolicy 按严格顺序校验活性、未过期 nonce、路径匹配、代际当前性、非空/非自身 peerId、合法端口（8887–8890）及定向 challenge 的精确 IP+端口。
   - LanPeerHelloDeduplicator 采用带访问顺序的 LinkedHashMap（上限 256 条、5 秒窗口）抑制同一 peerId|pathFingerprint|nonce 在单播与广播入口的双重投递。
   - LanPeerDiscoveryBackoff 按 peerId 独立计次退避（1 分钟 -> 5 分钟 -> 15 分钟），避免单节点离线拖垮全局发现。
7. 消息接收入口与路径并发：
   - 入箱（LanChatStore）与回执（chat.ack）通过 LanChatAckIngressReceipt、LanChatDispatchContext 及 PendingLanChatReceive 监视器串行化。路径失效后，即使消息已入箱，撤销的 DispatchContext 也会阻断迟到的 chat.ack 发送或确认过期 Outbox 目标。
8. 事件驱动调度与关闭路径：
   - 各类调度（lanChatScheduler、lanChatIoExecutor、lanChatAckExecutor、lanChatProbeExecutor、maintenanceExecutor）在 onDestroy() 中均有取消待处理任务、关闭 LanDispatchGate、吊销所有 ResourceOwner、关闭 socket 并等待执行器排空后关闭 LanChatStore 的确定性关闭链。
9. 测试质量评估（运行时测试 vs 源码文本断言）：
   - 运行时测试（05C1–05C3）：TrackingServiceLifecycleTest、CrossCallbackReconciliationTest、NetworkCallbackRegistrationRollbackTest 等大量使用真实本地 UDP DatagramSocket、可控屏障（CountDownLatch）、Robolectric ShadowNetwork / 自定义 ShadowConnectivityManager 以及隔离 SQLite 数据库进行并发与故障注入测试，真实覆盖了大多数竞态与回滚场景。
   - 源码文本断言（05C4）：test_lan_network_event_filter_contract.py、test_lan_hotspot_event_contract.py、test_android_endpoint_provenance_contract.py 等 7 个 Python 测试文件本质上是基于源码字符串切片和子串匹配（assertIn / assertLess）的静态结构契约测试，并未执行 Java/Android 代码；一旦代码重构变量名或拆分辅助方法，这些测试可能误报失败，且无法验证运行时行为。
10. Android 与 Python 边界对照：
   - Python 端 lan_p2p_network_paths.py 严格排除了 pointopoint 与 loopback 接口，且仅使用接口显式上报的 broadcast 字段，无广播时返回 None，绝不猜测子网；Android 端在现代 LanNetworkPath 路径上遵循了显式广播原则，但在 LanNetworkPath.enumerateLocalInterfaceCandidates() 遗漏了 isPointToPoint() 过滤（[AUD-05-002]），且在 TrackingService.resolveWifiBroadcastFromDhcp() 保留了 /24 兜底推断（[AUD-05-001]）。

## 四、最小复现与验证优先级建议

1. 优先修复/验证高风险边界（[AUD-05-001] 与 [AUD-05-002]）：在 LanNetworkPathTest 中补充 isPointToPoint() == true 接口的过滤断言，并在 TrackingService 中核查无 pathVersion 兼容模式下 resolveWifiBroadcastFromDhcp 的 /24 推断是否可直接移除以对齐 fail-closed 策略。
2. 加固生命周期不变量（[AUD-05-003] 与 [AUD-05-005]）：在 LanChatListenerInstance.markIngressReady() 与 isIngressReady() 中补齐 resourceOwner == null || resourceOwner.isActive() 校验；核对 LanChatListenerRetryBackoff.secondaryRetryDelayMs 的步长指数是否应与主监听器对齐。

05 批次独立技术审计已完成。若您需要继续深入，请告知：
- 需要针对哪一项发现（如 [AUD-05-001] 至 [AUD-05-005]）补充更细粒度的调用栈追踪
- 或准备开始其他批次（如 LanChatStore 或 Python 核心模块）的审计
