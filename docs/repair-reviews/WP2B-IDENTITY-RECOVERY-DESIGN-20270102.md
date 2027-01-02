# WP2B 身份丢失后的人工恢复入口设计（2027-01-02）

> **状态：只读设计建议；未授权实现。**
> 本文仅处理 WP2B B1+B2a 的剩余可用性缺口：旧安装已有数据，但本机 Peer ID 缺失、损坏或类型异常时，用户如何安全恢复。它不授权 B2b 长期设备密钥、B3 Outbox 收件人迁移、自动身份合并或 Production 修改。

## 1. 基线与核查范围

- Integration 基线：`751ba5ba213b38775d251dec7feb9e43783aeaa2`。
- Production 保持冻结；本设计不要求读取或修改 Production 运行时代码。
- 核查文件：`LanPeerIdentity.java`、`TrackingService.java`、`MainActivity.java`、`LauncherIconUtils.java`、`BootReceiver.java`、`AndroidManifest.xml`、`LanTransferCredentials.java`、`LanTransferPairingControlHost.java`、`ChatActivity.java`。
- 本轮只读；没有代码、测试、工作流、APK、真机或数据库改动。

## 2. 已确认的行为与缺口

### 2.1 身份保护本身正确

`LanPeerIdentity.resolve()` 会保留有效旧 ID；仅在可确认的干净安装上创建随机 UUID。若 ID 缺失但检测到旧业务偏好、聊天数据库、持久化传输凭据或初始化标记不一致，则抛出异常而不静默生成新 ID。这个 fail-closed 行为必须保留。

配对凭据按 Peer ID 分开保存。新 Peer ID 不会继承旧 Peer ID 的共享秘密；现有 SAS 配对需要双方重新确认。没有安全证据可从设备名、型号、Android ID 后缀、IP、MAC 或旧 endpoint 推导出原身份。

### 2.2 当前没有用户可达的恢复流程

- `MainActivity.finishWithToast()` 在 `startForegroundService()` 请求被接受后即异步隐藏桌面图标；它没有等待 TrackingService 的后台初始化结果。
- `TrackingService.startStartupInitializationWorker()` 的启动自检会调用身份解析，但自检外层 catch 会记录异常并继续；后续身份相关路径可能失败，也可能因当时没有可用 LAN Path 而暂时不触发。当前没有独立、明确的身份可用性门禁。
- 启动状态已有持久化的 stage/outcome/failure，但 MainActivity 没有读取它并导航到恢复页面。
- TrackingService 在启动早期的 SENSOR_DISCOVERY 阶段还会调用 `handleIconVisibility(true)`，同样早于 READY。
- `AndroidManifest.xml` 只有一个桌面 LAUNCHER alias（`VisibleAliasActivity`）；`ChatActivity` 虽 exported，但没有 launcher intent-filter，不是可靠的用户恢复入口。
- `BootReceiver` 目前只处理开机广播，没有处理应用更新后的 `MY_PACKAGE_REPLACED`。桌面 alias 的组件启用状态由 PackageManager 持久化，不能假设应用更新会自动恢复已隐藏的图标。

因此问题不只是缺少重置按钮，而是**身份异常时可能同时失去可靠的桌面入口和明确的错误状态**。

## 3. 推荐的最低复杂度方案

### A. 增加只读身份状态检查

在 `LanPeerIdentity` 增加无副作用的 inspect/status API，不生成 ID、不写 SharedPreferences、不解密或导出凭据。建议结果：

- `VALID`：已有合法 ID。
- `PRISTINE_NEW_INSTALL`：没有旧业务数据，可由正常首次初始化流程生成 ID。
- `RECOVERY_REQUIRED_MISSING`：ID 缺失，但检测到旧数据或初始化标记。
- `RECOVERY_REQUIRED_MALFORMED`：ID 类型或格式异常。
- `CHECK_FAILED`：检查本身遇到 I/O/存储异常；不得降级为干净安装。

状态对象只提供类别和安全提示，不向 UI 暴露共享秘密、Keystore 内容或完整偏好数据。

### B. 身份异常与桌面图标隐藏建立硬门禁

- 身份检查必须在任何身份相关 LAN listener、HELLO、报告身份字段和文件传输控制路径启用前完成。
- 身份状态不是 `VALID` 或 `PRISTINE_NEW_INSTALL` 时，不得启动依赖 Peer ID 的 LAN 身份操作；其他不依赖该身份的服务能力可按现有边界继续，不应为此新增常驻线程或周期唤醒。
- 将桌面图标隐藏延后到身份有效且现有服务启动门禁达到 READY 之后；删除 MainActivity 仅凭 startForegroundService 请求成功就隐藏图标的行为。
- 身份异常时显式保持/恢复 launcher alias 可见，并把状态写入独立、可识别的恢复状态，而不是只依赖自由文本 `startup_failure`。
- 对已安装版本中 alias 早已被禁用的设备，新增最小的应用更新恢复检查：在 `MY_PACKAGE_REPLACED` 接收器中只读 inspect 身份；仅当需要恢复时启用现有 `VisibleAliasActivity`。BootReceiver 可复用同一轻量 helper。不要为健康设备无条件显示图标。
- 云端 `hide_icon` 配置也必须服从身份异常门禁；远程配置不能绕过恢复入口保护。

此项检查是启动时/应用更新时的一次性事件操作，不引入 polling、扫描、定时器、额外 wake lock 或新常驻线程。

### C. 复用 MainActivity 做恢复页面，不另造完整设置体系

MainActivity 进入时先 inspect 身份状态：

- `VALID`：走现有正常引导/启动流程。
- `PRISTINE_NEW_INSTALL`：走现有首次初始化流程。
- `RECOVERY_REQUIRED_*`：展示专用恢复页面，不自动启动身份相关网络操作，也不隐藏图标。
- `CHECK_FAILED`：展示“无法检查本机身份数据，请保留应用数据并重试”，只提供重试/退出，不提供身份轮换按钮。

页面只需显示故障类别、影响范围和两个明确动作：取消/稍后处理；确认轮换本机 Peer ID。不要在页面显示或要求用户手工输入旧 Peer ID、密钥或 SAS。

### D. 仅在用户明确确认后轮换身份

增加一个受控的显式恢复方法，要求来自 UI 的确认路径；方法内部再次检查当前状态，拒绝对有效 ID 执行轮换，避免普通重试变成身份重置。

建议事务语义：

1. 确认当前状态仍是 `RECOVERY_REQUIRED_*`；如果检查状态已变化则中止并重新显示状态。
2. 生成新的 `android-UUID`。
3. 在同一 SharedPreferences editor commit 中写入新 ID、初始化标记和恢复完成元数据；同步 commit 后回读验证。
4. 只有验证成功后才允许身份依赖功能继续。
5. 若 commit 或回读失败，保持恢复阻断，不启动 LAN 身份操作；不得清空偏好、聊天数据库、传输任务或凭据。
6. 重复点击/重启必须幂等：已成功写入的新 ID 只被读取，不再次旋转。

不增加自动 alias、旧 ID 猜测、自动信任转移、密钥重置或 Outbox 修改。

## 4. 用户确认文案必须明确说明的后果

确认前应明确告诉用户：

- 本机将以一个新的 Peer ID 出现，其他设备会把它视为新设备。
- 必须在对端重新执行现有六位 SAS 的人工配对，并由双方确认。
- 旧 Peer ID 对应的信任记录保留为旧记录；不会复制或转移到新 Peer ID。
- 旧 Outbox 的 recipient target 不会自动迁移；排队中的旧目标消息可能继续无法投递。B3 尚未批准，不能承诺旧队列恢复。
- 本地聊天历史、文件、传输记录和其他应用数据不因身份轮换而删除。
- 这不是证明“仍是原来那台物理设备”的密码学连续性；没有原 ID/备份密钥时，不能声称恢复了原身份。

取消操作必须零写入、零身份变化。

## 5. 自动化验证矩阵

| 场景 | 预期结果 |
|---|---|
| 全新空数据安装 | 正常首次创建 UUID；不进入恢复页 |
| 有效旧 ID + 旧数据 | 保留 ID，正常启动 |
| ID 缺失 + 旧偏好/聊天 DB/配对凭据 | 进入恢复页；不自动创建 ID |
| ID 类型错误/格式非法/初始化标记孤立 | 进入恢复页；旧业务数据保留 |
| inspect 存储异常 | CHECK_FAILED；不显示轮换为默认补救 |
| 用户取消 | 所有身份/数据/凭据/outbox 不变 |
| 用户确认轮换 | 新 UUID 持久化且只创建一次；旧业务数据和旧信任记录保留 |
| 新 ID 与旧 ID 重新配对 | 新信任记录独立；双方 SAS 确认 |
| 旧 Outbox 目标 | 不迁移、不重写、不误报已恢复 |
| identity invalid + 冷启动/无 LAN Path | 图标保持可见；不因暂时没有 Path 掩盖身份异常 |
| 已隐藏图标后升级且身份异常 | MY_PACKAGE_REPLACED 检查重新启用现有 launcher alias |
| 云端 hide_icon=true 且身份异常 | 远程隐藏命令不能关闭恢复入口 |

建议优先用 JVM 单元测试覆盖状态分类和事务语义，再复用现有 API 30/API 35 instrumentation 验证组件可见性、应用更新广播与启动门禁；AVD 验证身份异常时 UI 可达和 LAN 身份操作被阻断。无需安排真机测试，除非后续发现 OEM 对 PackageManager 组件状态有无法模拟的差异。

## 6. 成本、收益与边界

- **收益：** 身份损坏不再让设备陷入“安全阻断但用户无法操作”的状态；恢复后可通过现有 SAS 流程建立新的明确信任关系。
- **代码成本：** 预计低到中等；集中在身份状态检查/受控轮换、MainActivity 恢复分支、图标隐藏门禁、应用更新入口及对应测试。优先复用现有类和 alias，不引入新的密钥体系或大规模设置页面。
- **运行成本：** 只在启动、应用更新和用户点击时执行；无 idle polling、全局扫描、额外定时器、常驻线程或 wake lock。
- **不解决：** 克隆 app data 后 UUID 被复制、B2b 密码学身份连续性、B3 Outbox 迁移、旧 PC 数据库迁移、远端旧信任记录清理。
- **审批边界：** 本文是设计建议，不等于实施授权。代码实现、测试/CI/AVD、APK 构建和现场验证需用户明确批准后再开始；Production 始终冻结。
