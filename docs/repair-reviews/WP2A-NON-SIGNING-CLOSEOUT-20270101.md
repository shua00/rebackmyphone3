# WP2A 批次阶段性收尾：PC 数据库路径与 Android 进程重启身份持久性

**日期：** 2027-01-01  
**实现分支：** `integration/device-finder-mainline`  
**实现提交：** `c9a9d25712e56a8f8ddcdc84283f826131620c23`  
**状态：** <badge>非签名范围自动化验证已通过</badge>；WP2A 整体仍因签名连续性暂缓而部分完成。

## 已完成

1. PC Rescue2 的 `DF_RESCUE_DB_PATH` 覆盖已实现。Peer ID 初始化和全部 SQLite 持久化统一使用同一规范化路径；未配置时保持脚本目录旧默认值。无效配置 fail closed，不回退、不自动合并。
2. 新增 `tests/test_rescue2_db_path.py`，覆盖默认路径、绝对路径覆盖、父目录创建、无效路径、数据库复制后的 Peer ID 连续性及不同数据库身份隔离。
3. `docs/PYTHON_SERVICE_BUILD_IDENTITY.md` §9 记录路径语义、停止服务后的 SQLite 安全迁移和回滚核验要求。
4. 本次新增 Debug-only Android E4 自动化验证：通过真实独立进程中的 `TrackingService.getUniqueDeviceId()` 写入非默认测试 Peer ID，杀死该进程并重建 Service，再验证 Peer ID 仍由 SharedPreferences 原值返回。测试不触碰正式应用进程，也不改变生产 Peer ID 生成规则。

## 明确未完成 / 暂缓

- **Debug 固定签名：用户明确暂缓启用。** 不配置 CI Secrets，不创建或启用稳定签名密钥，不变更 Gradle signingConfig / APK 签名工作流，不宣称跨 CI 构建 APK 可覆盖升级。API 30/35 的 update-install 和证书指纹验收因此不属于本阶段完成项。
- WP2B 可信重新配对、旧 Outbox 收件人迁移仍未获单独审批，不实施。
- 没有执行 PC 现场数据库迁移、APK 安装或真机测试；CI/AVD 通过也不替代现场验收。

## 验收边界

- 上一提交 `18e9188` 的 CI Run `53155256710` 已完成，24 个 Job 全部成功。
- 本次 Android 进程重启身份测试由现有 `android-e4-process-isolation` Job 在 API 30 instrumentation 中执行，已通过。
- 提交 `c9a9d25` 主 CI Run `53156436110`：24/24 Job success；E4 三 Guest 认证发现 Run `53156436035` success；E4 三角色 Observer 生命周期 Run `53156436095` success。三条工作流均对应同一提交 SHA。
- 不引入轮询、后台扫描、额外定时器或新的唤醒源；新增逻辑仅在 Debug E4 测试服务和测试执行时运行。

## 结果判定

**结论：WP2A 非签名部分已完成（自动化验证通过）。** WP2A 整体仍因签名连续性暂缓而保持部分完成；WP2B 保持未授权。CI/AVD 结果不等于 PC 现场迁移、Android APK 跨构建覆盖升级或真机验收。
