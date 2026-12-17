# U-02 第九阶段：定向未知 IP 的真实服务发送范围验证（2026-12-17）

## 1. 验证边界

- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 审计分支：`audit/lan-p2p-third-party-package-20261217`。
- 验证真实生产函数：`server2.resolve_target_devices()`、`server2._build_version_aware_commands()`、`server2.send_server2_v2_chat_from_outbox()`、`rescue2.send_chat_v2()`，以及 `lan_p2p_core` Outbox、discovery-window、packet/fragment send helpers。
- 使用隔离服务模块副本、临时 SQLite 和真实 UDP loopback socket。只把接口广播枚举和 discovery destination builder 替换为确定性 loopback 地址，以便捕获实际发出的 UDP 数据报；Outbox、状态门禁、编码、重试和发送 helper 均使用生产代码。
- 未修改生产运行时代码；未运行 Android/Gradle/APK、未部署、未连接设备；未触发 `.github/workflows/build.yml`。

## 2. 固定基线源码事实

| 文件 | Blob SHA |
|---|---|
| `server2.py` | `a34de7b1cd28ce62858fb3b355f7296106b540ef` |
| `rescue2.py` | `9a2b02abc64fb269cf55671d75c0fcb3c63207f3` |
| `lan_p2p_core.py` | `b027656adec09dc84125783fd5ac9105fa62fb09` |

### 2.1 Outbox admission 语义校正

固定基线 `persist_outgoing_message()` 的状态表达式为：

```python
"discovery_pending" if (not targets or allow_discovery) else "pending"
```

因此，**只要固定 recipient 集合为空，即使调用方传入 `allow_discovery=False`，Outbox 仍会进入 `discovery_pending`**。这与初步报告将该场景判为普通 `pending` 的说法不符。

- `send_discovery_broadcast_with_retries()` 先要求 Outbox state 为 `discovery_pending`，再调用 `begin_outgoing_discovery_window()` 和 `is_outgoing_discovery_pending()`，只有窗口有效才实际发送。
- `send_discovery_fragment_window()` 同样必须成功打开 discovery window 才发送首批分片。
- `acknowledge_outgoing_message()` 对未知 peer 的 ACK 要求 state 为 `discovery_pending`、deadline 已由实际 UDP dispatch 打开且尚未过期；窗口内允许认证 ACK 加入 recipient set。

结论：原 U-02 所称“空 recipient 情况 Outbox 没有打开 discovery admission”是错误定性。当前协议明确允许空 recipient 消息在首次实际 dispatch 时开启有界发现窗口，并允许窗口内的认证 ACK 建立首批收件人。

### 2.2 server2：定向未知 IP 被扩大为 LAN broadcast

固定基线 `/api/control` 调用链：

1. handler 接收 `target_ip`，调用 `resolve_target_devices(target_ip)`。
2. 若用户指定的单 IP 不在 HTTP device snapshot 中，`resolve_target_devices()` 返回空列表。
3. handler 调用 `_build_version_aware_commands(... allow_discovery=False)`；空 recipient 仍使 Outbox 进入 `discovery_pending`。
4. handler 随后调用 `send_server2_v2_chat_from_outbox(command, target_devs)`。此函数只接收固定 peer IDs，不再接收原始 `target_ip`。
5. `fixed_target_ids=[]` 时，发送函数枚举 `_lan_discovery_broadcast_addresses()` 并构造全部接口广播 destinations。
6. 短消息经 `send_discovery_broadcast_with_retries()` 发送 `target_peer_id="*"`、包含完整 body 的 `chat.message`；长消息经 `send_discovery_fragment_window()` 向相同广播 destinations 发送首 8 个 `target_peer_id="*"` 分片。

因此，**单个未知 IP 的定向请求在 server2 发送阶段丢失原始 IP，变成整个 LAN 的 discovery broadcast**。这是实际目标范围扩大，不是单纯 UI 文案或 Outbox 状态误报。

### 2.3 rescue2：保持用户选择的 IP 范围

固定基线 `rescue2.send_chat_v2(body, target_ips)`：

- 对单个未知 IP，`broadcast_all=False`、`target_ids=[]`。
- 空 recipient 使 Outbox 进入 `discovery_pending`，实际发送时打开有限 discovery window。
- 短消息使用 `build_chat_discovery_destinations([selected_ip], UDP_PORT)` 后发送；长消息使用相同 selected-IP destination 发送首 8 个分片。
- 不会因 `target_ids=[]` 自动改用所有接口 broadcast addresses。

这意味着 rescue2 的当前行为是“向用户指定 IP 发送 wildcard first-discovery message，随后允许窗口内认证 ACK 加入 recipient”。消息正文确实在 peer ID/challenge 之前发送，但目标地址仍是用户选择的 IP。现有协议已经定义空 recipient discovery window 和 ACK admission；没有证据证明该路径本身违反当前协议契约。因此不把它与 server2 的 LAN 范围扩大合并定为同一缺陷。若产品要求所有定向未知 IP 必须先完成 peer challenge 才可发送正文，应作为后续明确的安全策略决策，而不是把当前行为直接判为代码漏洞。

## 3. 真实服务 SQLite + UDP loopback 测试

新增 `tests/test_u02_directed_discovery_scope.py` 与专用 workflow `.github/workflows/u02-directed-discovery-audit.yml`。

最终测试覆盖 5 项：

1. server2 单个未知 IP + 短消息：捕获到真实 UDP wildcard chat.message，destination 来自接口广播枚举，不是用户选择的 IP。
2. server2 单个未知 IP + 长消息：捕获 8 个 wildcard chat.fragment，destination 同样来自接口广播枚举。
3. server2 显式 `all`：广播仍然发生，作为预期 groupcast 正向控制。
4. rescue2 单个未知 IP + 短消息：捕获到真实 UDP chat.message，destination 保持选定 IP。
5. rescue2 单个未知 IP + 长消息：捕获到 8 个 chat.fragment，destination 保持选定 IP。

四个 directed-unknown-IP 场景（server2/rescue2 各短消息与长分片）还检查 Outbox state 为 `discovery_pending`、deadline 已打开，并验证窗口内未知 peer 的 ACK 可以加入 recipient set；server2 显式 all groupcast 正向控制检查了广播与 discovery window。

## 4. GitHub Actions 证据

- **最终 Run**：[50094561552](https://github.com/shua00/rebackmyphone3/actions/runs/50094561552)
- head SHA：`453364720f8d92c6d8d077e396ee56fa5bdb9531`
- 最终状态：`completed / success`
- 唯一 Job：`Reproduce U-02 with service SQLite and UDP loopback`，所有步骤成功。
- `py_compile`：`lan_p2p_core.py`、`server2.py`、`rescue2.py` 与测试文件成功。
- 测试：`Ran 5 tests in 2.787s / OK`。
- Artifact：[u02-directed-discovery-loopback-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50094561552/artifacts/17134584175)，ID `17134584175`，SHA-256 `d57bbc3838c99c2aa30271df8dd87641d2e027d08cd0953d04a0a71feceabe43`，保留至 2026-12-31。

### 首轮 harness 校准记录

- Run `50094259118` 失败，原因是 rescue2 隔离数据库未先初始化 `lan_peers` schema，以及长消息断言错误地期待 `chat.message` 而不是 `chat.fragment`。
- 测试 harness 已修正：先调用真实 `ensure_outbox_retry_schema()`，按短/长消息分别断言 packet type，并增加 server2 显式 all groupcast 正向控制。
- 最终 Run `50094561552` 五项全部通过。失败轮只说明 harness 配置/断言问题，不计入生产缺陷证据；未修改生产代码。

## 5. 结论与评级校准

**U-02：High，确认范围收窄至 server2 定向未知 IP 的 LAN 范围扩大。**

- server2 的 directed unknown-IP 短消息和长消息分片都被实际 loopback 复现为 LAN broadcast；这可能把正文发送给用户没有选择的 LAN peers，属于目标范围/隐私边界缺陷。
- server2 显式 `all` groupcast 仍能广播，正向控制通过。
- rescue2 的 directed unknown-IP 路径在短消息和长消息下均保持 selected-IP scope；其 discovery window 和 ACK admission 也按现有协议正常工作。其“peer challenge 前发送正文”是需要明确产品策略的条件性风险，当前不作为已证实漏洞。
- 原先“server2/rescue2 都缺少 Outbox discovery admission”的描述已被源码和运行测试否定。空 recipient 自动进入 `discovery_pending` 是现有设计行为。

本阶段只确认并缩小根因，没有设计或实施修复。后续集中修复设计应处理 server2 如何保留原始 selected-IP scope，同时保留显式 `all` groupcast 的既有行为；不得简单禁止所有空 recipient discovery。

## 6. 隔离复核

- 固定基线的 `server2.py`、`rescue2.py`、`lan_p2p_core.py` 均未修改。
- 专用 workflow 仅运行 Python compile 与该测试文件，不运行 Android/Gradle/APK。
- `.github/workflows/build.yml` 未修改、未触发。
- 无生产修复、无合并、无部署、无 APK、无设备测试。
