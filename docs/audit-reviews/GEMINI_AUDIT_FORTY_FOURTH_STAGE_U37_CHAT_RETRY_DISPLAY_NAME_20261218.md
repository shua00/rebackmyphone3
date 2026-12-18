# Gemini 第四十四阶段：U-37 chat.py 独立模式 retry sender display_name 一致性验证（2026-12-18）

## 1. 结论

U-37 对应 04B-05 的低严重度展示一致性问题，已通过实际函数执行确认。

- chat.py 内嵌 Web UI 每次页面加载生成 `Guest_100..999` 名称，并将 `sender: myName` 放入 /send 请求。
- 初始独立模式发送 handler 将请求中的 sender 传给 `send_chat_v2(content, sender, message_id)`；`send_chat_v2` 构造的初始 packet 使用 `display_name=display_name`，因此初始 packet 显示名是动态 Guest_xxx。
- Outbox schema 不保存 display_name，`load_pending_outgoing_for_peer()` 无法从 durable row 恢复原显示名。
- `_resume_pending_v2_for_peer()` 对短消息 retry 构造 packet 时固定写入 `display_name="Web_Guest"`；长消息 fragment retry 也显式传 `display_name="Web_Guest"`。
- 本阶段实际执行初始、短消息 retry、长消息 retry 三条函数路径，确认初始 Guest_417 在两种 retry path 都变成 Web_Guest。

影响仅是 chat.py **独立模式**下重试消息的 sender label 不一致；peer_id、message_id、HMAC、消息正文和 ACK 语义不变。若某个设备只收到 retry，会显示 Web_Guest；其他收到初始发送的设备可能显示 Guest_xxx。**评级：Low / UI consistency**，不是身份认证或消息内容漏洞。

## 2. 执行测试

新增：`tests/test_u37_chat_retry_display_name_audit.py`。

测试 `test_initial_dynamic_guest_name_is_replaced_by_web_guest_on_short_and_long_retry`：

1. 导入真实 chat.py 模块，使用临时 SQLite path，避免触碰工作目录数据库。
2. 检查 HTML 确实生成 `Guest_` 名称并将 `myName` 作为 sender 提交。
3. 对真实 `send_chat_v2("first message", "Guest_417", "u37-msg-1")` 做网络/DB 边界替身，捕获实际构造的初始 packet，断言 display_name=`Guest_417`。
4. 对真实 `_resume_pending_v2_for_peer()` 注入一条短 Outbox row，替身只隔离 DB/UDP side effects，捕获 encode_packet 的实际 packet，断言 display_name=`Web_Guest`。
5. 注入一条长 Outbox row，强制普通 packet encode 返回 ValueError，捕获真实 fragment retry 调用参数，断言 display_name=`Web_Guest`。

这不是网络 E2E；它执行了真实 chat.py sender/retry 函数，替身仅隔离数据库和 UDP 副作用。

## 3. CI 结果

- 最终 Run：[50221356652](https://github.com/shua00/rebackmyphone3/actions/runs/50221356652)
- head SHA：`f7bbb3f6799c9706c59d9c84643f2a8a410dc708`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Python：**1 test / OK**。
- Artifact：[u37-chat-retry-display-name-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50221356652/artifacts/17192734261)，ID `17192734261`，SHA-256 `7e03bf87f549cf265151b5c1825af039885ff990e2b1171bb271d06eeaf5fe1d`。

## 4. 当前生产源码适用性

当前生产分支 `feature/lan-p2p-v2-only` HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`。

- 当前生产 chat.py HTML 含 `const myName = "Guest_"` 与 `sender: myName`。
- 当前生产 HTTP handler 将 sender 参数传给 `send_chat_v2(content, sender, message_id)`。
- 当前生产 `send_chat_v2()` 的函数体与 audit branch 有差异（持久化参数的 allow_discovery 选项不同），但初始 packet 的 `display_name=display_name` 行一致。
- `_resume_pending_v2_for_peer()` audit/production 函数体完全一致，短消息与长消息 retry 均使用 Web_Guest。
- 当前生产 Python Outbox schema 的 lan_outbox 不包含 display_name；持久化消息记录无法恢复原 Guest_xxx 名称。

## 5. 评级与建议

- **评级：Low / UI consistency**。
- 问题只影响显示标签；peer identity、消息 ID、内容、认证与 delivery state 不变。
- 集中修复设计可二选一：将 display_name 作为 message metadata 持久化到 Outbox 并在 retry 时读取；或明确 chat.py 使用稳定的固定显示名，使 initial/retry 一致。若扩展 Outbox schema，需评估迁移、旧消息 fallback 与 Python 三服务一致性。
- 不在本审计阶段修改 runtime；待 U-01..U-38 全量归并后统一决策。

## 6. 生产隔离

- 本阶段只新增 audit branch Python test、专用 workflow、marker 与文档。
- 未修改生产 runtime、数据库 schema、生产 workflow；生产 build.yml 未触发。
- 未合并、未构建/安装 APK、未部署或真机验收。

## 7. 下一步

继续 U-38：异构 server2/rescue2/chat.py 多进程测试覆盖盘点。重点避免把已有的真实 TCP/UDP socket tests 描述成“完全没有 real-socket tests”，而应区分现有单服务 socket tests 与缺少的三服务跨进程互通覆盖。
