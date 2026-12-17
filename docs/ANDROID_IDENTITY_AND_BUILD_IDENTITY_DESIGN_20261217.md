# Android Device Identity and Build Identity Design
日期：2026-12-17  
状态：设计提案（只读审计结论；尚未授权运行时代码实施）  
适用仓库：`shua00/rebackmyphone3`  
形成基线：`test/lan-p2p-recovery-init04-integration-20261217` @ `e781bcab03dfc50262dce1b4da4c3a603c0ca3ce`  
生产分支：`feature/lan-p2p-v2-only`（本文件不代表已合并或已批准生产实施）

## 1. 目的与范围

将目前容易混淆的“应用构建身份”和“手机设备身份”拆开，并明确安装实例、Peer 路由身份、服务进程身份之间的边界。本文用于后续实现、协议兼容和测试设计；不在本次引入运行时代码变更。

核心目标：

- 能准确回答某台设备当前运行的是哪个 APK 构建产物。
- 应用更新、卸载重装、备份恢复或签名密钥变化时，不把安装实例误认为物理设备，也不错误合并不同设备。
- 让可信的设备身份恢复/迁移成为显式、可审计的流程。
- 不破坏现有 LAN Peer 路由、ACK、Path Generation、Listener Lease 语义。

## 2. 已确认的现状与证据边界

### 2.1 Android 逻辑 Peer ID

当前 Android `TrackingService.getUniqueDeviceId()` 从应用私有偏好读取 `saved_device_id`；首次生成时读取 `Settings.Secure.ANDROID_ID`，再结合 `Build.MODEL` 和 Android ID 末四位形成 ID 并缓存。

因此该值是应用层逻辑标识，不是硬件序列号：

- 型号不是唯一值；Android ID 截取末四位会显著缩小区分空间。
- Android 8.0/API 26 及以上，ANDROID_ID 的作用域与应用签名密钥、Android 用户和设备有关；签名密钥变化可能导致值变化。
- 应用卸载可能清除应用私有偏好；备份/恢复行为又取决于 Android 备份配置，不能简单断言每次卸载后数据必然全部消失。
- 因此现有 ID 不具备跨签名变化、跨卸载重装的稳定设备身份保证。

### 2.2 已验证的 Debug APK 签名差异

从 GitHub Actions #4029 与 #4061 diagnostic APK 的 `META-INF/CERT.RSA` 提取证书并用 keytool 解析，证书 SHA-256 指纹分别为：

- #4029：`57:1C:99:EB:53:96:4E:D7:8B:70:3F:A3:B6:FB:F1:79:84:8F:D1:E6:22:3C:7F:F0:59:38:D4:20:FB:75:D4:E3`
- #4061：`8A:73:B5:80:70:91:E3:DF:CE:95:C5:25:7D:F0:3D:B3:31:76:D6:83:53:E1:14:AE:7A:B1:04:7B:DA:9F:C1:7C`

两者均显示为 Android Debug，但指纹不同。当前构建流程未见固定 Debug signing config，符合 CI runner 默认 Debug keystore 不同的情况。Android 平台的 ANDROID_ID 作用域规则使签名变化成为现场安装后 ID 变化的合理解释。

证据边界：目前没有取得现场同一台 Note 8 两次安装时的原始 ANDROID_ID，因此不能将 `06db` 到 `3225` 的变化百分之百归因于证书变化。用户提供的安装时序确认它们是同一物理手机的两个安装实例，而不是两台手机。

### 2.3 现有 Peer 与服务端身份

- Android 当前将 `device_id` 直接作为 Peer ID 使用；`lan_peers` 以 `peer_id` 为主键，outbox target 也按 Peer ID 记录。
- 当前没有独立的 Android `install_id` 和可信的 `device_identity` 关联层。
- Python 服务端已有 SQLite 持久化的服务身份（例如 `lan_service_identity`），在数据库保留时可跨进程重启稳定；它仍是服务实例逻辑身份，不是手机硬件身份。
- Android Keystore 现有用途是文件传输凭据加密，不等同于设备身份注册系统。应用命名空间密钥不能被视为卸载后必然保留。

## 3. 身份分层：规范定义

以下标识必须各司其职，不得互相替代。

| 标识 | 含义 | 生命周期 | 用途 |
|---|---|---|---|
| `build_id` | 一个确定构建产物的唯一标识 | 构建产物永久不变 | 日志、诊断包、版本追踪、问题复现 |
| `build_version` | 面向人的版本标签 | 版本发布周期 | UI、日志可读信息 |
| `device_identity` | 经注册/配对确认的逻辑设备身份 | 受控恢复/撤销 | 表示“这是此前注册的那台逻辑设备” |
| `install_id` | 一次应用安装实例 | 每次全新安装重新生成 | 区分重装前后实例、审计迁移 |
| `peer_id` | 当前协议中的 Peer 路由主体标识 | 按 Peer/协议兼容策略演进 | 消息投递、ACK、去重、outbox |
| `service_instance_id` | 当前进程或 Service 生命周期实例 | 进程/Service 重启时变化 | 生命周期诊断、并发隔离 |
| `path_id/generation/lease` | 网络路径与监听资源代际 | 随路径/监听生命周期变化 | 路由有效性和 ACK ingress 绑定 |

### 3.1 Build Identity

每个 APK 构建产物必须包含不可变的构建身份元数据：

- `build_id`：唯一值。建议由 CI 生成并嵌入，至少包含仓库标识、完整 Git commit、workflow run ID、构建变体及唯一构建序号/随机 nonce 的可验证组合；不得只用分钟级时间戳。
- `build_version`：保留现有 GMT+8 时间 + 产品版本标签的可读格式。
- `git_commit`：完整 commit SHA；无法确定时显式标记 `unknown`，不得伪造。
- `build_time_utc`：UTC ISO-8601 时间；如需展示 GMT+8，作为额外展示字段。
- `build_variant`：例如 diagnostic-debug / release。
- `protocol_version`：继续独立维护，不因 APK 版本变化自动递增。
- `signing_cert_sha256`：可在构建产物/诊断信息中计算并记录证书指纹；不能把证书指纹当作设备身份。

日志、诊断包、崩溃报告和 UI 诊断页应引用同一组 BuildInfo 字段，避免只记录一个可能重复的时间标签。

### 3.2 Install Identity

- 首次安装初始化时生成高熵随机 UUID，保存为 `install_id`。
- 同一安装实例的进程重启、Service 重启、普通应用升级应保持不变。
- 全新安装在本地状态未恢复时生成新值。
- Android Auto Backup/设备迁移可能恢复应用数据；实现时必须明确备份规则，决定是否排除 `install_id` 或通过安装恢复标志识别恢复场景，不能仅凭“卸载”假设。
- `install_id` 不是秘密，不是认证凭据，也不能单独证明设备连续性。

### 3.3 Device Identity

Android 不提供一个可由普通应用普遍读取、跨所有系统版本、签名变化、卸载重装都稳定且可公开使用的硬件唯一 ID。因此采用应用层逻辑身份：

- 首次可信注册时生成随机 `device_identity`（不可猜测的 UUID/随机标识）。
- 同时生成身份密钥对；私钥优先存放 Android Keystore，公钥指纹用于身份连续性证明。
- 注册记录应包含公钥指纹、创建时间、注册方式、当前/历史 install ID、状态（active/revoked）及迁移审计信息。
- Keystore 密钥可能因卸载、清除数据、系统重置或设备迁移而不可用；不得把它描述为永远存在。
- 对支持硬件保护/Key Attestation 的设备可记录安全级别作为风险信号，但它不是所有设备都可用的前置条件，也不能将其当成跨重装恢复的唯一途径。
- `device_identity` 是逻辑设备身份，不宣称是硬件制造商序列号。

### 3.4 Peer Identity

- Peer ID 继续是协议路由身份；不要在没有协议迁移设计前直接把现有 `peer_id` 列替换成 `device_identity`。
- 后续可建立 `device_identity` 与一个或多个 `install_id/peer_id` 的受信映射。
- 一台逻辑设备可在历史上对应多个安装实例；同一安装实例也可能因数据恢复而延续旧的本地 Peer 状态。映射必须有证据与状态，不能简单一对一硬编码。
- ACK、消息去重、outbox target 和路由选择仍必须绑定明确的 Peer/消息/端点/Socket/Listener generation/lease；设备身份恢复不能使旧 ACK 自动有效。

## 4. 重装与身份迁移策略

### 4.1 默认安全行为

检测到新的 `install_id` 或新的公钥时，默认视为新安装实例/待确认身份，不自动合并旧 Peer。

### 4.2 允许的恢复方式（后续产品设计确认后实施）

按安全强度和用户体验选择一种或组合：

1. **旧安装仍可访问的显式迁移**：旧安装签署一次性迁移声明，将新安装公钥绑定到既有 `device_identity`。
2. **用户主动配对恢复**：由用户在旧设备、可信账户或管理员端确认新公钥；使用短时、一次性、抗重放的配对挑战。
3. **恢复码/恢复凭据**：用户预先保存高熵恢复秘密；服务端只存验证材料，执行限时、限次和审计。
4. **受控管理员恢复**：对无法访问旧安装的设备，由可信管理员人工确认；必须留下操作者、理由、时间和撤销记录。

不得仅凭以下信息自动合并身份：IP 地址、MAC 地址、设备型号/名称、ANDROID_ID 后四位、相同 SSID、相同局域网或相似出现时间。

### 4.3 迁移完成后的状态

- 旧 install/peer 记录标记为 superseded 或 retired，不立即物理删除。
- 新 install 与旧 device identity 的关联记录包含证明类型、签名/验证结果、时间和操作者（若有）。
- 对未确认的旧 Peer 保持隔离/待确认，不把其 outbox ACK 状态迁移到新 Peer。
- 提供撤销、解绑、重复恢复冲突和多设备并存处理规则。

## 5. 协议与数据库演进原则

1. 新字段先以可选字段方式扩展协议；旧客户端仍可按现有 Peer ID 工作。
2. Hello/ACK 可逐步携带 `build_id`、`build_version`、`install_id`、`device_identity` 公钥指纹/能力字段；敏感恢复凭据不得放入广播包。
3. 广播阶段只交换发现所需的最小信息；身份注册、证明和迁移走明确的挑战-响应或已认证通道。
4. 版本字段用于诊断/能力协商，不直接作为身份认证依据。
5. 数据库迁移必须保留旧 Peer 历史、消息状态和 ACK 证据；迁移脚本需可重复执行并具备回滚/备份策略。
6. 新旧 Peer 同时在线时，除非可信映射已经完成，否则按两个独立路由主体处理。

## 6. CI 签名与构建身份

- Debug 与 Release 签名配置必须明确分离。
- Debug APK 若需要跨 CI run 覆盖安装，必须评估稳定签名方案；密钥只能放在受控 CI Secret/安全存储中，不得提交仓库、写入日志或打包进 artifact。
- 对来自 fork/不可信 pull request 的 workflow，不得暴露签名 Secret；这类任务应使用无 Secret 的临时 Debug 签名，或跳过需要受保护密钥的签名步骤。
- Release 密钥与 Debug 密钥绝不能共用；Release 签名仍需独立发布权限和审计。
- 若 CI 无法安全使用稳定 Debug 密钥，应明确接受“不可覆盖安装”的诊断构建，并在安装说明中要求先卸载；不能让测试者误以为每次 APK 都可直接覆盖安装。
- 不得为了稳定 ANDROID_ID 而把固定 Debug 证书误当作设备身份方案。固定签名只能减少签名变化导致的安装身份扰动，不能解决卸载清数据和设备身份恢复问题。

## 7. 诊断字段建议

最小建议字段：

```text
build_id
build_version
git_commit
build_time_utc
build_variant
protocol_version
signing_cert_sha256

device_identity                 # 未注册时为空/unknown
device_identity_key_fingerprint # 未注册时为空/unknown
install_id
peer_id
service_instance_id

network_path_id
path_generation
listener_lease_id
```

诊断输出不得包含私钥、恢复码、访问令牌或可重放的迁移凭据。对身份字段可按隐私策略脱敏展示，但内部日志关联值必须保持稳定可关联。

## 8. 分阶段实施顺序

| 阶段 | 内容 | 验收重点 |
|---|---|---|
| A | Build Identity：build_id、commit、时间、variant、证书指纹 | 任意 APK/诊断包可反查精确构建；同一构建所有日志字段一致 |
| B | CI Debug 签名策略 | 可信 CI 构建签名可预测；不可信 PR 不泄露 Secret；Release 密钥隔离 |
| C | Install Identity | 进程/Service 重启与普通升级保持；全新安装生成新 ID；备份恢复行为有测试 |
| D | Device Identity 注册密钥 | 注册、签名证明、撤销、Keystore 不可用处理 |
| E | 受控迁移协议 | 旧到新安装的显式授权、重放防护、审计、冲突处理 |
| F | Peer/DB 兼容迁移 | 旧客户端互通；旧 Peer 历史保留；ACK/outbox 不误迁移 |

优先先完成 A，再单独评审 B。C-F 不得与 BuildInfo 小改动混成一个大批次。

## 9. 必须覆盖的测试矩阵

- 同一签名、同一设备：进程重启、Service 重启、普通升级。
- 同一设备：不同 Debug 签名构建的卸载重装。
- 同一设备：相同签名卸载重装、应用数据清除。
- 同一设备：Auto Backup/设备迁移恢复与禁用备份两种配置。
- 不同 Android 用户/工作资料配置文件。
- 多台相同型号设备同时在同一 LAN。
- ANDROID_ID 后缀碰撞模拟；不得导致 Peer 合并。
- 同一物理设备两个安装实例同时在线；未完成迁移前必须隔离为两个 Peer。
- 迁移挑战过期、重放、签名错误、旧密钥丢失、恢复码错误、重复恢复。
- APK 的 build_id、Git commit、workflow run、证书指纹与诊断包元数据一致。
- 新旧协议混合运行；身份字段缺失时仍保持旧协议兼容。

## 10. 明确禁止事项

- 不把 ANDROID_ID、IMEI、序列号、MAC 地址或其截断值作为跨版本/跨安装的普适身份承诺。
- 不按 IP、型号、设备名、SSID 或时间相近自动合并 Peer。
- 不因新安装 ACK 到达而替旧 Peer 自动完成消息 ACK。
- 不把 build_version/build_id 当作认证凭据。
- 不在普通 UDP 广播中发送私钥、恢复码或可重放迁移 token。
- 不在本设计阶段直接修改生产分支、现有 Peer 主键、数据库结构或运行时身份逻辑。

## 11. 当前状态与决策门

本文件记录的是基于只读代码审计和 #4029/#4061 APK 签名证据形成的设计提案。以下事项仍需独立决策和实施授权：

- 是否采用固定 CI Debug 签名，以及如何处理不可信 PR workflow。
- Device Identity 注册/恢复由本地配对、账户服务还是管理员恢复承载。
- Peer ID 与 Device Identity 的映射表和协议字段细节。
- Android 备份规则与 install_id 恢复语义。
- 数据库迁移和旧客户端兼容窗口。

在这些决策完成前，现有运行时身份逻辑保持不变。


## 12. 2026-12-17 候选分支实现核对（A1/A2 与签名策略）

本节记录候选分支 `test/lan-p2p-recovery-init04-integration-20261217` 的后续只读核对结果，不代表生产分支已经采用这些实现。

### 12.1 Build Identity A1 当前实现

核对文件：`app/build.gradle`、`BuildInfo.java`。

- 构建元数据读取 `GITHUB_ACTIONS`、`GITHUB_RUN_ID`、`GITHUB_RUN_ATTEMPT`、`GITHUB_SHA`；本地构建尝试读取 Git commit 与工作区状态。
- `BuildInfo` 已暴露 build ID、来源、完整 commit、UTC 时间、UTC+08:00 时间、variant、Run/Attempt 和 dirty 状态。
- 现有可读 `BUILD_VERSION` 与 `PROTOCOL_VERSION=2` 保持原语义。
- 当前 A1 尚未计算并暴露 `signing_cert_sha256`；证书指纹仍是待独立实现/验收的字段，不能因为 build ID 已有就宣称构建身份字段全部完成。

### 12.2 CI 签名策略现状

核对文件：`app/build.gradle`、`.github/workflows/build.yml`、根 `build.gradle`、`gradle.properties`，以及候选 HEAD 的递归 Git tree。

- `app/build.gradle` 没有声明自定义 `signingConfigs`，也没有给 Debug/Release 绑定受控 keystore。
- CI 对 Debug 执行 `assembleDebug`，因此由 Android Gradle Plugin 使用 runner 默认 Debug signing 配置；GitHub hosted runner 的默认 Debug keystore 不应假设跨 runner/run 稳定。
- CI Release 使用 `assembleRelease -PincludeDiagnostics=false`，上传产物名明确为 `release-unsigned.apk`；它不是可直接作为正式发布包的签名 APK。
- Workflow 未引用签名相关 Secrets，也没有把 keystore 或 key properties 纳入仓库；候选 HEAD 的 tracked tree 未发现 keystore、`.jks`、`.keystore` 或 `key.properties` 文件。
- #4029 与 #4061 的 Debug APK 证书指纹不同，和当前未配置固定 Debug signing key 的实现相吻合。由此可确认跨 Run 覆盖安装不能作为默认保证；安装前应检查签名，签名不匹配时只能在明确接受本地数据清除风险后卸载重装。
- 目前没有固定 Debug Secret 暴露风险，因为当前 workflow 没有使用此类 Secret。若未来引入固定签名，必须同时设计 fork/不可信 PR 的 Secret 隔离；不得只为方便覆盖安装而直接把私钥放入普通构建任务。

### 12.3 当前 Android 逻辑 Peer ID 的源码事实

核对文件：`TrackingService.java` 中 `getUniqueDeviceId(Context)`（候选 blob `dda7fb3c1315ec63cb52fcd885d59a59e9ddb5ac`）。

- 读取 `device_finder_prefs/saved_device_id`；不存在时按 `Build.MODEL + ANDROID_ID 末四位` 生成并保存。
- 该值被服务启动日志作为 `device_id` 输出；同一 resolver 被注释为 Service transport 与 ChatActivity UI 共用的 Peer identity resolver。
- `LanChatStore` 的 `lan_peers.peer_id` 是主键，outbox target 和 ACK 进度也以 peer ID 为关联键。
- 因此当前值同时承担设备展示 ID 与 LAN Peer 路由主体标识，尚无独立的 install ID/device identity 绑定层。SharedPreferences 数据丢失、ANDROID_ID 作用域变化或重新生成都可能产生新的逻辑 Peer ID。
- 这是既有实现的行为描述，不是建议继续把该值当作稳定硬件身份；也不授权直接替换 Peer ID 或自动迁移历史 outbox/ACK。

### 12.4 阶段门更新

- A1 Build Identity：候选实现已通过 #4063/#4068/#4072 对应构建验证；A2 报告兼容性审计已通过 #4072（10/10 Jobs）。
- CI signing policy：只读审计已完成；当前没有固定 Debug 签名配置，Release 是 unsigned。是否引入稳定 Debug 签名仍是独立产品/安全决策，本批未修改签名策略。
- Install Identity：源码现状已定位，但尚未实施。下一阶段应先设计 install ID 的生成、备份/恢复语义、升级保持与卸载重装边界，再单独评审；不得把它直接替换当前 peer ID。
- 所有上述实现目前仍只在候选分支；PR #13 仍 Open/Draft/Unmerged，生产分支不变。


## 13. Install Identity 状态转换矩阵（2026-12-17）

本节完成 Install Identity 的设计阶段审计；不引入运行时代码，不更改 Peer ID、数据库或备份策略。

### 13.1 当前备份配置核对

核对候选 HEAD 的 `app/src/main/AndroidManifest.xml`：

- `<application>` 未显式声明 `android:allowBackup`。
- 未声明 `android:fullBackupContent` 或 `android:dataExtractionRules`。
- Manifest 中没有可见的备份排除规则。当前不能据此断言所有 Android 版本和 OEM 的备份/设备迁移行为完全一致；实际行为还受系统版本、用户设置和厂商实现影响。
- 因此，当前代码没有为 `saved_device_id`、未来 `install_id` 或 Peer/Outbox 数据建立明确、可验收的备份边界。不能把“卸载必然清除全部状态”或“恢复必然保留全部状态”作为实现假设。

### 13.2 Install ID 生命周期规范

1. `install_id` 使用密码学安全随机源生成 UUID v4（或等价至少 122-bit 随机值）；它是标识符，不是认证凭据。
2. 唯一初始化入口负责读取/创建；同一进程内并发首次访问必须只产生一个值，写入成功后才向调用方发布。
3. 建议将权威 `install_id` 放在应用私有的 `noBackupFilesDir`，使用原子写入/替换和格式校验。该目录按 Android Auto Backup 规则排除；但设备到设备迁移及 OEM 恢复路径仍须实机验证，不能推断所有迁移工具行为相同。
4. 普通进程重启、Service 重启、应用内组件重建和同签名正常覆盖升级必须保持原值。
5. 清除应用数据、全新安装或权威身份文件丢失时，不得从旧 Peer ID、ANDROID_ID、设备型号、IP 或 MAC 推导/重建旧 `install_id`；应创建新值并记录状态转换原因。
6. `install_id` 初始化失败时应显式报告 unavailable/error，不得临时生成每次启动都变化的值，也不得降级复用 `peer_id`。
7. 不将 `install_id` 用作 LAN 认证、消息 ACK 授权或身份迁移凭据。

### 13.3 状态转换矩阵

| 事件/场景 | install_id 预期 | 本地旧 Peer/Outbox 状态 | 自动恢复/合并规则 |
|---|---|---|---|
| 进程重启 | 保持 | 保持 | 不触发迁移 |
| TrackingService 停止后重建 | 保持 | 保持 | 不触发迁移 |
| 同签名、正常应用升级 | 保持 | 保持 | 继续原 Peer 路由身份 |
| 同签名升级且 schema 更新 | 保持 | 按独立 DB migration 规则处理 | 不因版本变化生成新 ID |
| 用户清除应用缓存（非数据） | 保持 | 保持 | 不触发迁移 |
| 用户清除应用数据 | 新建 | 原数据视为已清除；若外部恢复出旧数据则另行判定 | 不得复用旧 install_id |
| 卸载后全新安装、无数据恢复 | 新建 | 新沙箱，无旧本地状态 | 作为新安装；不得自动认领旧 Peer |
| 卸载后重装并恢复了备份数据 | 新建 | 恢复的数据可能包含旧 Peer/Outbox | 标记为 restore-pending；隔离身份敏感操作，未经显式证明不得把旧 Peer/ACK 绑定到新安装 |
| Android 设备到设备迁移/厂商迁移 | 默认新建 | 可能恢复部分应用数据 | 视为 restore-pending；只有经验证的迁移证明才能恢复 device identity 关联 |
| 签名证书变化导致无法覆盖安装，随后卸载安装 | 新建 | 取决于卸载和恢复行为 | 不把新签名/相同包名视为旧安装证明 |
| Android 多用户/工作资料分别安装 | 各自独立 | 各自沙箱独立 | 不跨用户自动合并 |
| install_id 文件损坏/缺失，但发现恢复数据标记 | 新建 | 旧 Peer/Outbox 可能存在 | restore-pending，禁止静默恢复旧路由主体 |
| install_id 文件损坏/缺失，且无恢复证据 | 新建并记录异常 | 保留可恢复数据但不自动信任 | 需要显式恢复/配对流程 |

### 13.4 恢复检测与备份边界建议

- 权威 `install_id` 不应只放在普通 SharedPreferences/数据库中，否则它可能与应用备份数据一起恢复，导致新安装错误地继承旧安装实例 ID。
- 若产品需要识别“新安装但恢复了旧应用数据”，可设计一个单独的、非秘密的 restore marker：它随允许备份的应用数据恢复，而权威 install ID 不随备份恢复。启动时发现 marker 存在但权威 install ID 不存在，应生成新 ID 并进入 `restore-pending`。
- restore marker 只用于检测“可能发生过数据恢复”，不能证明设备连续性；不能作为 device identity 恢复授权。
- 如果选择全应用禁用备份，必须先审计现有应用数据、用户配置和产品恢复体验，不能为了 install ID 单独改变所有数据的备份行为。
- 在备份策略定案前，任何恢复来的 `peer_id`、outbox target、ACK 进度、配对信任或 Keystore 引用均不得被默认为有效。需单独验证其来源、密钥可用性和绑定关系。
- 当前 Manifest 没有明确备份策略；本设计不擅自添加 `allowBackup=false`，也不擅自加入备份规则。

### 13.5 初始化与并发要求

- 使用一个进程内单例/同步临界区作为唯一创建入口；所有 Service/UI/Receiver 调用同一 resolver。
- 写入采用临时文件 + flush/sync（可用时）+ 原子 rename；读取时校验 UUID 格式与 schema version。
- 只有持久化成功后才返回新 ID；写入失败不得把未持久化值当成稳定身份对外广播。
- 初始化日志只记录状态、原因和脱敏/哈希后的关联值；不输出任何密钥材料。若完整 install ID 用于内部诊断关联，应明确诊断包访问控制与保留策略。
- 不在网络回调、ACK ingress 或高频路径中执行初始化磁盘写入；应在应用身份初始化阶段完成并缓存结果。
- `service_instance_id` 仍按 Service/进程生命周期单独生成；它不得复用 install ID。

### 13.6 C 阶段验收门

在批准运行时代码实施前，必须先完成以下决策与测试设计：

1. 明确应用数据备份策略：保留备份、排除身份/Peer 数据，还是整体禁用；逐项说明用户数据影响。
2. 确认 restore marker 的备份域、清除时机及不同 Android API/OEM 的行为；不能把 marker 当认证。
3. 明确恢复数据中旧 Peer、Outbox、ACK、配对密钥的隔离/保留策略。
4. 对 API 21、23+ Auto Backup、Android 12+ 数据提取规则以及目标真机 OEM 恢复行为设计验证；覆盖 ZTE Android 11、Note 8 Android 15、Redmi 4X Android 7.1。
5. 单元测试覆盖并发首次初始化、损坏文件、原子写入失败、普通升级保持、数据清除、无备份重装、带恢复数据重装和多用户隔离。
6. 集成测试证明新 install ID 不会改变现有 Peer 主键，也不会让旧 ACK/outbox 状态自动跨安装生效。

**阶段结论：** Install Identity 生命周期规则和预期状态转换已定义；当前备份策略存在明确配置缺口，restore-pending 的运行时实现尚未授权/实施。C 阶段设计可进入下一轮产品决策，但在备份边界与旧 Peer 数据隔离策略明确前，不应开始代码实现。
