# Rescue2 一键拉取诊断 ZIP（2026-12-16）

## 使用入口

启动当前版本 Rescue2，在主菜单进入 **D. 诊断工具**，选择 **[6] 一键拉取诊断 ZIP**，再选择一台或多台目标设备。

Rescue2 自动将本机接收地址作为临时上传目标，并向设备发送现有 FIND_ME_UPLOAD_LOG UDP 命令。诊断版 Android 的既有 uploadLog() 会生成并保留统一诊断 ZIP，通过 gzip HTTP POST 上传到 Rescue2 的 /api/upload_log 接收器。

不需要输入自定义 URL，不需要修改 Android 命令协议，也不需要修改 server2.py。

## 接收与成功判定

Rescue2 不再只按“HTTP 上传有数据”判定诊断成功，而是检查 ZIP：
- ZIP local-file signature 存在；
- zipfile.testzip() 未发现 CRC/成员损坏；
- 同时包含 manifest.json、collection_status.json、reports/diagnostic_history.json；
- 校验三个控制文件的 JSON/schema，并核对 manifest 中 collection_status 与诊断历史条目的 SHA-256 和字节数。

有效诊断包以 .diag.zip 保存到 received_logs/，并更新设备的 last_diagnostic、文件名和大小。普通日志仍保存为 .log；普通 ZIP 或损坏 ZIP 不会计入诊断包成功。

等待窗口为 90 秒。结果按目标 IP 区分：
- 已验证诊断 ZIP；
- 收到上传但不是完整诊断 ZIP（例如 slim/旧版 APK，或 ZIP 不完整）；
- 未收到上传。

诊断包上传不发送 :clear，不会触发清理手机本地日志。Android 诊断版仍按现有实现保留本地 ZIP 和运行日志。

## 数据边界

诊断 ZIP 内容由 Android 的 DiagnosticBundleExporter 生成，包含 manifest、采集状态、运行日志和诊断历史快照。Rescue2 只接收、校验和保存，不解析聊天正文或修改 P2P 协议。

当前接收器仍使用 Rescue2 自身配置的 RESCUE_SECRET 校验上传 token。PC/手机必须能通过局域网访问 Rescue2 的 LOG_PORT（默认 9090）。

## 验收边界

CI 源码/单元测试通过后，仍需在实际 Windows Rescue2 + 诊断版 APK 上验证：
1. D[6] 能对 ZTE、Note8、Redmi 4X 分别下发；
2. Rescue2 显示有效 ZIP 收到，而不是只显示 UDP 指令已发；
3. received_logs/*.diag.zip 可执行 ZIP integrity test 并解压；
4. ZIP 内 manifest entry hashes 与实际文件一致；
5. 设备本地上传 ZIP 仍保留。

本功能不会证明息屏保活或 P2P 可靠性已经修复；它只是把现场证据可靠地收集到 Rescue2。
