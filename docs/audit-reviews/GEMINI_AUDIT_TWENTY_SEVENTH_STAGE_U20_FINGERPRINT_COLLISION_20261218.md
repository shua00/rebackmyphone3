# U-20 snapshotFingerprint 分隔符碰撞可达性核验

- 日期：2026-12-18
- 统一发现编号：U-20
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 结论：形式上存在分隔符拼接，但当前 Android 可达输入域内未发现 PathIdentity 或 path snapshot fingerprint 碰撞；第三方将其直接定性为路径身份混淆的证据不足。评级校准为 Low / Not substantiated。

## 1. 固定基线实现

- `LanPathIdentity.equals/hashCode()` 以 `kind`、Android `Network` 对象和 `interfaceName` 结构化比较；不依赖 `stableKey()` 字符串。
- `LanPathIdentity.stableKey()` 用于排序/诊断，interfaceName 是末尾字段；它不是身份判等依据。
- `LanNetworkPath.snapshotFingerprint()` 拼接 `kind | Network.toString() | interfaceName | IPv4/prefix | broadcast`。
- `LanPathLifecycle.reconcileCompletePlan()` 的版本 Map 以 `LanPathIdentity` 为键；PathGeneration 因此按结构化 identity 分配、保留和退休，不以 fingerprint 字符串作为 generation key。
- Lifecycle aggregate fingerprint 由按 stableKey 排序后的各 path snapshot fingerprint 以 `||` 连接。
- `LanChatPathRegistry` 的 listener key 与 PeerRoute 子 Map 使用 path fingerprint 字符串。如果真有 fingerprint 碰撞，理论上可能合并同一 listener role 或 peer 的 path route；因此本轮不能只停留在 identity equals 的源码核对。

## 2. 可达输入域分析

- Android interface name 来源于 `NetworkInterface.getName()`。Linux netdevice 名称上限为 IFNAMSIZ-1（15 bytes）；字符约束禁止斜线、冒号和空白，但允许竖线字符，因此不能简单假设 interfaceName 不含 `|`。
- `Network.toString()` 在 API 30/34 的 Robolectric ShadowNetwork 实例中不包含 `|`；Android Network 的字符串表示为 runtime network 标识，不由 interfaceName 拼接。
- `Inet4Address.getHostAddress()` 输出标准数字 IPv4 文本；prefix 是 1..32 十进制数字；broadcast 是标准 IPv4 文本或固定 `no-broadcast` sentinel。这些字段自身不包含 `|`。
- 对单 path fingerprint，若两个 interfaceName 不同而试图利用其中的 `|` 对齐字段边界，另一侧必须让 IPv4/prefix/broadcast 字段吸收一个竖线或非 IPv4 token；当前字段格式不允许这种匹配。接口名长度限制进一步排除了通过吸收完整后续 path 前缀制造 aggregate `||` 边界碰撞的路径。
- Python `IPv4InterfacePath` 是字段化 frozen dataclass；`lan_p2p_network_paths.py` 没有与 Android `snapshotFingerprint()` 对应的分隔符序列化或路径字符串 key，因此没有同一拼接碰撞面。

## 3. 执行验证

测试：`app/src/test/java/com/example/devicefinder/LanSnapshotFingerprintAuditTest.java`

专用 workflow：`.github/workflows/u20-snapshot-fingerprint-audit.yml`

marker：`.audit/U20_SNAPSHOT_FINGERPRINT_RUN`

4 个 JUnit 测试方法覆盖：
1. Linux 15-byte 范围内含 `|` 的接口名，与多个合法 IPv4/prefix/broadcast 字段组合，检查 448 个不同 snapshot 字符串无重复。
2. Android Network 标识、interfaceName 含分隔符时，identity 与 snapshot fingerprint 仍保持区分。
3. 两条不同路径进入同一 Lifecycle plan 后，PathIdentity、PathVersion、path fingerprint 和 ListenerKey 保持独立。
4. snapshot-only 地址变化更新 fingerprint，但保留原 PathGeneration。

测试类配置 Robolectric API 30/34。CI 执行日志确认测试任务成功，Gradle 构建成功；不将其表述为 OEM 真机或 Android ART 实测。

## 4. CI 证据

- Run：[50186631496](https://github.com/shua00/rebackmyphone3/actions/runs/50186631496)
- Head：`172c4130616c8f29f9fe4dcd5ba1e533fe5a14b7`
- 状态：`completed / success`
- 唯一 job：`Verify path snapshot fingerprint collision boundaries`，所有步骤终态 success。
- Artifact：[u20-snapshot-fingerprint-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50186631496/artifacts/17177671600)，ID `17177671600`，SHA-256 `9e81d75951b48961327d275074f7ee350d7dc245235fc020562c050e0abff7ce`，保留至 2026-12-31。

## 5. 对 PathGeneration、Listener Lease、PeerRoute 的影响判断

- **PathGeneration：** generation registry 以结构化 `LanPathIdentity` 为 key。即使未来发现展示/排序 fingerprint 冲突，也不能直接推导 generation 合并。
- **Listener Lease：** listener registry 以 `LanChatListenerKey(pathFingerprint, role)` 为 key。只有真实 path fingerprint 碰撞才可能合并 listener slot；当前受测可达输入没有发现碰撞。
- **PeerRoute：** registry 按 peerId 分组后以 pathFingerprint 为子 key。只有真实 path fingerprint 碰撞才可能让两条 route 互相覆盖；当前受测可达输入没有发现碰撞。
- ResourceOwner / PathVersion 仍提供更强生命周期边界；本轮不把字符串 fingerprint 当作身份认证或独立授权凭证。

## 6. 评级与边界

- **结论：** 原始“分隔符拼接存在，因此路径身份可碰撞”的推断未被证实。保留低优先级维护建议：若未来扩展 fingerprint 字段或允许任意来源的 interfaceName/Network 标识，可考虑 length-prefix 或结构化编码，避免依赖输入域约束。
- **评级：** Low / Not substantiated，不计入已确认运行时漏洞。
- **限制：** 本轮未枚举所有 OEM NetworkInterface 实例，未在 ZTE/Note8/Redmi 真机验证接口名来源；也未运行真实 socket Listener Lease / PeerRoute 多路径集成。当前结论由固定基线源码、Android API30/34 Robolectric 和专用 CI 支持。
- **生产隔离：** 只新增审计测试、workflow、marker 和报告；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。

## 7. 下一步

继续 U-21：直接验证 `getOnlyFreshPeerRouteBinding` 与 Lifecycle 超限异常时的原子回滚/状态不变量。U-20 不单独修复，纳入全量审计后的统一根因归并与集中修复设计。
