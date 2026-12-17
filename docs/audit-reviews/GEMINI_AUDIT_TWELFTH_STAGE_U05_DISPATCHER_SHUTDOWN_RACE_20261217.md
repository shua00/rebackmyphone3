# U-05 第十二阶段：BoundedPacketDispatcher submit/close 竞态验证（2026-12-17）

## 1. 验证边界

- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 审计分支：`audit/lan-p2p-third-party-package-20261217`。
- 真实执行 `lan_p2p_core.BoundedPacketDispatcher`，用 `threading.Event` 在 `submit()` 通过 closed 检查、进入 `put_nowait()` 前暂停，确定性控制 `close()` 完成 worker join 后再恢复 submit。
- 覆盖 ACK、peer-control、message 三个 lane；另有正常 submit 与 close 后 submit 的正反向控制。
- 静态核对 `server2.py`、`rescue2.py`、`chat.py` 的 listener submit 与 shutdown/atexit close 调用点。
- 未修改生产 runtime；未部署、未连接设备；未触发 `.github/workflows/build.yml`。

## 2. 固定基线源码事实

`BoundedPacketDispatcher.submit()` 的顺序为：

1. 检查 envelope 类型与 `_closed.is_set()`。
2. 调用 `start()`，确认 worker ready。
3. 选择 ACK/peer/message queue。
4. 直接 `put_nowait()` 并返回 True。

`close()` 则独立设置 `_closed`，然后 join 当前 worker；submit 与 close 没有共享状态锁或原子入队门禁。

worker 循环条件是：

```python
while not self._closed.is_set() or not target_queue.empty():
```

因此，在 queue 仍为空时 close 可以让 worker 退出；如果一个已通过 closed 检查的 submit 随后才执行 `put_nowait()`，队列会在所有 worker 退出后收到任务。submit 仍返回 True，但任务无人消费。

## 3. 确定性竞态复现

新增 `tests/test_u05_dispatcher_close_race_audit.py`：

### 3.1 三个 lane 的竞态

分别对 `chat.ack`、`peer.hello`、`chat.message`：

1. 启动三个 dispatcher workers，等待 ready。
2. 暂时包装目标 queue 的 `put_nowait()`：submit 到达该点时发出 barrier event 并等待。
3. submit thread 已完成 closed 检查和 start；主线程调用真实 `close()`。
4. close 返回前确认所有 workers 已退出，目标 queue 仍为空。
5. 释放 submit barrier；原始 `put_nowait()` 把任务放入已无 worker 的 queue。
6. 断言 submit 返回 True、handler 从未执行、queue 中留有 1 个未完成任务。

三个 lane 均确定性复现同一 TOCTOU 交错。

### 3.2 正反向控制

- 正常关闭前 submit：handler 正常消费，测试通过。
- close 完成后再 submit：submit 返回 False，测试通过。
- 因此失败窗口准确位于“submit 已通过 closed 检查，但尚未完成队列插入”之间，不是 dispatcher 普遍不消费任务。

## 4. 三个 Python 服务的生产调用链核对

- `server2.py`、`rescue2.py`、`chat.py` 均在 UDP listener 中调用同一个 `_V2_PACKET_DISPATCHER.submit(envelope, sock, addr)`。
- 三个 listener 都是在收到并解码 packet 后直接 submit；没有在 decode 后、submit 前再次检查 `_V2_STOP_EVENT`。
- 三个服务均通过 `atexit.register(_V2_PACKET_DISPATCHER.close)` 注册 close；KeyboardInterrupt 路径也会设置 stop event 并 close dispatcher。
- signal handler 会设置 stop event 并关闭 UDP socket，随后由退出/atexit 路径 close dispatcher。
- **close 只出现在服务 shutdown/atexit 生命周期，没有证据显示正常运行期间会主动关闭并重开同一个 dispatcher。**
- UDP listener 是独立 daemon thread；shutdown 代码没有先 join listener 再 close dispatcher。因此 stop event/close 与 listener 已经收到、正在解码的最后一个 packet 存在并发窗口。
- caller 只在 submit 返回 False 时记录 queue-full/retry-required；竞态中的 True 会被当作成功接收，不会触发本地 queue-full 诊断。对端仍可通过没有收到 ACK 后重试。

## 5. GitHub Actions 证据

- **最终 Run**：[50098298765](https://github.com/shua00/rebackmyphone3/actions/runs/50098298765)
- head SHA：`eb7cb5009bf582e8a4674a96c3d86b4791a6a7ac`
- 最终状态：`completed / success`
- 唯一 Job：`Reproduce deterministic dispatcher shutdown race`，所有步骤成功。
- Python 3.13.18；`py_compile` 成功；`Ran 3 tests in 0.415s / OK`。
- 三 lane race、normal-submit control、post-close rejection control、三服务 source call-site check 全部通过。
- Artifact：[u05-dispatcher-close-race-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50098298765/artifacts/17138080565)，ID `17138080565`，SHA-256 `0291a7140f3b1a3a06e69a80bce4a3ae74723e62c706ae8699f07322705595cb`，保留至 2026-12-31。

## 6. 结论与严重度校准

**U-05：Low，class-level race 确认，生产影响限定为 shutdown 边界。**

- 竞态本身真实、确定、覆盖三个 lane。
- 生产服务只在 shutdown/atexit close dispatcher；当前没有证据表明正常运行期间存在 close/reopen 触发。
- 可影响的是服务关闭瞬间已收到但尚未入队的最后一个 datagram；submit 错误返回 True，任务留在无 worker 的 queue。对端通常会因未收到 ACK 而重试，服务重启后有机会恢复。
- 因此不把它定为常态消息丢失或高严重度协议缺陷；下调初步 Medium 为 **Low / shutdown-only**。如果未来支持热重启 dispatcher 或在运行时主动 close，该风险需要重新评级。

本阶段只验证和校准，不设计或实施修复。集中修复设计时可将 submit/close 生命周期原子化，但不得据此改变正常 ACK/peer/message lane 的隔离和队列容量策略。

## 7. 隔离复核

- 固定基线 `lan_p2p_core.py`、`server2.py`、`rescue2.py`、`chat.py` 未修改。
- 新增内容仅为审计测试、专用 workflow、触发 marker 和报告。
- `.github/workflows/build.yml` 未修改、未触发。
- 无生产修复、无合并、无 APK、无部署、无设备测试。
