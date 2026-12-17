# Gemini LAN P2P 第五阶段：U-28 恢复路由语义与 loopback harness

日期：2026-12-17

## 1. 固定基线与边界

- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 只读固定基线的 `lan_p2p_core.py`、`server2.py`、`rescue2.py`、`chat.py` 与既有测试。
- 在审计分支新增测试 harness：`tests/test_u28_recovery_loopback.py`。
- 不修改生产业务源码，不修改既有测试，不修复、不合并、不部署。
- 不启动任何 GitHub Actions；`.github/workflows/build.yml` 明确标注 `do not start this workflow`。

## 2. 先校正 U-28 的设计语义

既有测试 `test_retry_only_returns_unacked_fixed_targets` 明确断言：Peer 从 active 降为 suspect 后，未完成的固定收件人消息仍可通过 `load_pending_outgoing_for_peer()` 返回历史 endpoint。说明恢复流程并非要求每次重发都必须持有当前 active lease；离线消息重试允许使用历史路由是既有设计行为。

因此，“loader 没有 active+lease SQL 条件”本身不是足以成立的缺陷描述。真正需要检查的是：**历史路由重试是否保持消息级 endpoint pinning，以及新观察到但尚未 challenge 验证的 endpoint 是否会被当作恢复目标。**

## 3. 真实调用链发现

### 3.1 通用恢复路径

1. `scan_recovery_peer_snapshot()` 先执行 `list_due_outgoing_peers()`，随后用 `list_known_peer_snapshot()` 读取 Peer 快照。
2. `list_known_peer_snapshot()` 返回历史 Peer 行，不过滤 `status='active'` 或 lease 是否仍有效。
3. server2/rescue2/chat.py 的恢复 worker 对快照中存在 endpoint 且端口受支持的 Peer 调用 `_resume_pending_v2_for_peer()`；该入口没有重新检查 status/lease。
4. `_resume_pending_v2_for_peer()` 再调用 `load_pending_outgoing_for_peer()`。该 loader 返回当前 `lan_peers.endpoint_ip/endpoint_port`，而非 target 上次成功发送的 `last_endpoint`。
5. 短消息和长消息随后都使用该返回 endpoint；长消息调用 `send_outgoing_fragment_window()`，但 endpoint 已由通用 loader 选定。

### 3.2 专用 fragment-window 路径的差异

`load_outgoing_fragment_targets_for_peer()` 有明确的 endpoint pinning：
- Peer 当前 active、lease 未过期且有 last_verified_at 时，采用当前已验证 route；
- 否则优先采用消息 target 保存的 `last_endpoint`；
- 只有没有历史 endpoint 时才回退当前 Peer endpoint。

这说明项目已经存在“新 lease 才能替换旧消息路由”的保护策略；但通用 pending-row 恢复路径没有沿用同样规则。恢复 worker 对 pending peer 走通用入口时，可能绕过专用 fragment helper 的保护。

## 4. 新增 U-28 证据与范围

U-28 应收窄并明确为：

**通用 Outbox recovery loader 在 scan/snapshot 后可能把 Peer 最近观察到、但尚未 challenge 验证的 endpoint 当作历史消息的发送 endpoint；它没有沿用专用 fragment loader 的 last-successful-endpoint pinning。**

触发窗口包括：
- due scan 在旧 active lease 下选中 peer；
- 在 peer snapshot / dispatch 前，新的 HELLO 将数据库 endpoint 更新为新地址并把 Peer 保持为 suspect；
- `list_known_peer_snapshot()` 仍返回该 Peer；
- 通用 loader 读取新 endpoint，服务层没有再次校验 active/lease/last_verified_at，于是向未验证地址发送。

对于短消息，due scan 到 snapshot 的竞态可以触发该路径。对于长消息，`list_due_outgoing_peers()` 还有 fragment retry 分支，历史未完成分片可进入 pending peer 集合；若随后走通用恢复入口，也会使用 generic loader 返回的新 endpoint。

这不是“所有 suspect Peer 都不应重试”的主张。应保留在历史成功 endpoint 上的重试能力；问题在于未验证的新 endpoint 不应覆盖消息级历史 endpoint。

## 5. Loopback harness 交付

新增文件：`tests/test_u28_recovery_loopback.py`。

四个用例：
1. **active lease positive control**：真实 SQLite + UDP loopback，active route 能正常发送，ACK route predicate 认可该 endpoint。
2. **short retry scan/snapshot race**：due scan 先在旧 active route 下选中 Peer；随后测试注入新的 suspect endpoint 并令 lease 过期；真实 core snapshot/loader/attempt/send 函数把短消息数据报发到新 endpoint，旧 endpoint 无数据报，route predicate 不认可新 endpoint。
3. **fragment retry scan**：先在 endpoint A 真实发送 8 个分片并建立消息级 endpoint 证据；将 Peer 改为 suspect、过期且 endpoint 更新为 B；真实 core scan/loader/fragment-window/send 函数再向 B 发送 8 个分片。
4. **fragment endpoint pinning positive control**：相同 route 更新条件下，专用 `load_outgoing_fragment_targets_for_peer()` 仍返回已成功使用的 endpoint A，而不是新 suspect endpoint B。

运行命令（需在固定基线或审计分支的仓库根目录）：

```bash
python -m unittest discover -s tests -p 'test_u28_recovery_loopback.py' -v
```

### 执行状态必须严格区分

- 测试源码已提交到审计分支。
- 本环境无法访问 GitHub 网络，也没有固定基线仓库的本地 checkout，因此**未实际运行该 harness**。
- 仅对测试源码文本做了 Python AST 语法解析；这是语法检查，不是 import、SQLite 或 UDP 执行结果。
- 未执行现有全量 Python 测试、未执行 loopback 运行、未执行 CI。不能声称测试通过或生产复现完成。

## 6. 当前结论

- U-28 从泛化的“lease SQL 缺失”收窄为**通用恢复路径的 endpoint provenance/pinning 不一致**，评级暂维持 Medium。
- 专用 fragment-window loader 已有正确的历史 endpoint pinning 逻辑，是可复用的实现参照；通用 loader 与服务恢复入口需在修复前进一步评估。
- 新 harness 设计为复现当前行为，不把发送到 suspect endpoint 当成期望产品行为；后续修复后应将断言反转为拒绝新 endpoint，并保留历史 endpoint 和 active route 正向控制。
- U-36 维持上一阶段结论：Low/条件性架构边界，不因本阶段升级。

## 7. 下一步门槛

本阶段的源码核验与 harness 编写已完成，但**执行门槛未关闭**。必须在真实仓库 checkout 上运行上述专用测试并检查数据报目的地址、数量与 endpoint provenance。随后再决定是否授权修复。现有 build workflow 仍不得启动；任何 CI 方案都需要另行明确授权。
