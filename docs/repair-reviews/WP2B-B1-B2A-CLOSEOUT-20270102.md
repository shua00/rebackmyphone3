# WP2B B1 + B2a 实施收尾

**日期：** 2027-01-02  
**分支：** integration/device-finder-mainline  
**代码基线：** 96567c9b2d69704d08402163c0fe49f8dbaa6940  
**状态：** B1+B2a 实施与 CI/AVD 验证通过  
**范围：** B1 身份唯一性/持久性；B2a 人工重新配对。B2b、B3 不在本批。

## 1. 实施结果

### B1：Android 本机 Peer ID

新增 LanPeerIdentity，由 TrackingService.getUniqueDeviceId() 统一调用。

- 干净新安装首次生成 android-<UUID>。
- 使用 SharedPreferences 同步 commit() 持久化，并回读确认。
- 已存在合法 saved_device_id 原样保留，不批量改写老设备身份。
- 身份缺失但检测到旧业务偏好、旧聊天数据库或持久化配对凭据时 fail closed，不静默生成新身份。
- 已有身份类型错误、格式非法、初始化标记存在但 ID 丢失时 fail closed。
- 识别 TrackingService 首次启动会先写入的生命周期元数据，避免把新安装误判为旧数据。
- 已有身份的读取路径直接读取单个 key，避免在每次消息路径复制整个 SharedPreferences Map。

PC 端没有重复造轮子：load_stable_peer_id() 已使用 SQLite lan_service_identity 表、BEGIN IMMEDIATE 事务及 uuid.uuid4().hex 持久化逻辑 Peer ID。本批未改 PC 身份实现。

### B2a：人工重新配对

复用现有配对 UI 和协议：

- 展示对端 Peer ID 与六位 SAS。
- 双方各自明确确认后才提交配对凭据。
- 新 Peer ID 是独立信任键，不继承旧 Peer ID 的共享秘密。
- 旧信任记录不会因为新 Peer ID 出现而自动合并或删除。

新增回归测试明确验证新旧 Peer ID 对应两条独立信任记录。没有新增自动别名、IP/MAC/名称匹配或身份推断。

## 2. 文件范围与实际成本

| 文件 | 改动 |
|---|---|
| app/src/main/java/com/example/devicefinder/LanPeerIdentity.java | 新增，83 行 |
| app/src/main/java/com/example/devicefinder/TrackingService.java | 委托新身份解析器，+1/-10 行 |
| app/src/test/java/com/example/devicefinder/LanPeerIdentityTest.java | 新增，103 行，9 个测试 |
| app/src/test/java/com/example/devicefinder/LanTransferCredentialsTest.java | 新增 14 行 B2a 回归测试 |

相对 WP2A 基线：生产代码新增 84 行、删除 10 行；测试新增 117 行。四个提交属于同一批次，后续提交用于修正首次启动元数据识别及降低身份读取热路径成本。

## 3. 自动化验证

### Build APK

- Run https://github.com/shua00/rebackmyphone3/actions/runs/53237439912
- 最新 SHA：96567c9b
- **24/24 Job success**
- Android 单元测试通过。
- Debug 与 Slim Release APK 构建通过。
- API 30 独立进程/SQLite 隔离 instrumentation 通过。
- 双 AVD UDP topology smoke 通过。

### E4 Dual-AVD Production Transport Gates 1+2

- Run https://github.com/shua00/rebackmyphone3/actions/runs/53237439908
- **第 2 次尝试 success**（只重跑失败 Job，没有重跑已成功的其他工作流）。
- G1：独立 AVD 生产长消息、分片、接收端进程重启恢复、ACK lease revoke 后 ACK 持久化通过。
- N1：Wi-Fi loss/recovery 通过。
- N2：NetworkCallback burst 后 Listener 状态有界通过。
- G2：独立 AVD 发现、人工 SAS 配对、TCP 文件传输、接收端进程重启恢复、聊天隔离通过。

首次尝试有一次间歇性失败：Path Revision must advance before ACK worker release。同一 SHA 重跑后 N4 成功，日志为 pathRevision=3 oldSocketCurrent=false oldPathCurrent=false。本批没有修改 Path Lifecycle/NetworkCallback 代码；不把这次首次失败隐去，也不把它当成 WP2B 身份改动缺陷。后续如复现，应作为独立路径生命周期工作项审查。

## 4. 未实施范围与限制

- **B2b 暂缓：** 未建立长期设备级身份密钥，不提供 Peer ID 变化后的密码学连续性证明。
- **B3 暂缓：** 未迁移旧 Outbox recipient target；已发送、部分 ACK 或终态消息都没有自动转移。
- 整体 app data/数据库复制会复制 UUID；随机 UUID 不提供克隆防护。
- 若身份缺失但旧业务数据仍存在，当前安全行为是 fail closed；没有增加原地重置身份 UI。不能为了重新配对而绕过保护。
- 没有真机测试、PC 现场数据库迁移或现场 APK 安装。
- 没有修改 Production、Gradle signingConfig、CI Secrets 或 workflow。

## 5. 关闭判定

**WP2B 本批 B1 + B2a 已完成。** 新安装身份随机化、旧身份兼容、身份数据异常 fail-closed、人工重新配对的独立信任语义均已落地；Build APK 24/24 与 E4 Dual-AVD Gate 1+2 最终通过。

B2b、B3 和任何现场数据恢复仍是独立审批范围。
