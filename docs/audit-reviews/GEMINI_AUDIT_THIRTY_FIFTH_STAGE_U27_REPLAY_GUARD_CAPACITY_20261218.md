# Gemini 第三十五阶段：U-27 Pairing ReplayGuard 全局容量与 TCP 准入复现（2026-12-18）

## 1. 结论

U-27 对应 Gemini 01A-SUP-03 / AUDIT-01A-002。**已通过真实项目 TCP loopback 集成复现：合法格式但未绑定任何活动配对 session 的 CANCEL 帧，在 Host 语义校验之前占用全局 ReplayGuard 槽位；256 个活跃槽位填满后，新的合法 P-256 REQUEST 在到达 Host listener 前被丢弃。**

这是 pairing control plane 的可用性问题（DoS），不是认证绕过、密钥泄露或配对成功。风险成立的前提是攻击者能访问 pairing TCP listener，并知道目标设备的 public peer ID / listener port。评级维持 **Medium**。

## 2. 固定源码边界

- 固定审计源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
- 核心源码：`LanTransferPairingReplayGuard.java`、`LanTransferPairingControlTransport.java`、`LanTransferPairingControlHost.java`、`LanTransferPairingControlProtocol.java`。
- 本阶段只新增测试、专用 workflow、marker 和报告；未修改以上 runtime 源码。

## 3. 调用链与根因

1. `LanTransferPairingControlTransport.Server.serveOne()` 先读取长度前缀 TCP frame，再调用 `LanTransferPairingControlProtocol.decode()`。
2. Decode 只验证 frame/version/type/UUID/peer ID/sequence/payload 的结构边界；`CANCEL` 允许空 payload，不要求已存在 session，也不包含已建立配对密钥的认证证明。
3. Transport 接着检查 `targetPeerId == localPeerId` 且 sender 不是本机，再调用 `replayGuard.accept(sessionId, senderPeerId, sequence, nowMs)`。
4. **ReplayGuard 在调用 Host handler 之前执行。** 它以 `sessionId + NUL + senderPeerId` 为 key，持有单个全局最多 256 项的 access-order LinkedHashMap；达到上限时对新 key fail-closed，不驱逐尚未过期的旧 key。
5. `LanTransferPairingControlHost.handle()` 才检查活动 session。未知 session 的 `CANCEL` 会直接返回 null，不产生配对状态变化；但它在此之前已经消耗 ReplayGuard 槽位。
6. Host 使用的 replay window 为 120,000 ms；Transport 的 `nowMs` 来自 `System.nanoTime()` 相对 monotonic origin，因此本路径不受 wall-clock 回拨影响。

## 4. 测试设计与正向控制

新增 `app/src/test/java/com/example/devicefinder/LanTransferPairingReplayGuardAuditTest.java`，包含两个测试：

### A. Guard 容量与 TTL 边界

- 256 个不同 session/sender key 在同一时间点全部接受。
- 第 257 个 live key 被拒绝。
- 在 TTL 到期前 1 ms 仍被拒绝。
- 在 `now >= expiresAt` 边界，旧条目被清理，新 key 可被接受。
- 该单元测试使用 1,000 ms 测试 TTL，以避免等待生产 120 秒；生产 Host 的 120,000 ms 配置通过源码调用链核对。

### B. 实际 Host + TCP loopback

- 启动真实 `LanTransferPairingControlHost` / `LanTransferPairingControlTransport.Server`，使用真实 loopback TCP socket 与长度前缀协议 frame。
- **正向控制 1**：真实 P-256 `REQUEST` 成功到达 Host listener，收到 `RESPONSE`。
- **正向控制 2**：对已存在 session 发送 sequence=2 的合法 `CANCEL`，收到 `ACK`，Host pending session 被清理；证明合法活动 session 的 CANCEL 没有被本测试错误地当成攻击。
- 之后从单一未配对 sender 发送 255 个 session UUID 各不相同、target 指向本机、空 payload 的结构合法 `CANCEL`。这些未知 session CANCEL 在 Host handler 返回 null 前消耗 255 个新槽位；加上正向控制留下的一个槽位，达到 256。
- 再发送另一个 peer 的真实 P-256 `REQUEST`；TCP 被静默关闭，Host listener callback 计数不增加，证明新请求在 ReplayGuard 准入阶段被挡下。

这是实际生产 Host/Transport 类的 TCP loopback 集成，不是纯粹的 ReplayGuard helper 模型；但仍不是跨设备 Wi-Fi、热点或 OEM 真机测试。

## 5. CI 结果与失败归因

专用 workflow：`.github/workflows/u27-replay-guard-audit.yml`，仅由审计分支 marker `.audit/U27_REPLAY_GUARD_RUN` 触发。

- 最终 Run：[50198652198](https://github.com/shua00/rebackmyphone3/actions/runs/50198652198)
- head SHA：`b84825110253e5007957fb900363c700e5557f5c`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Gradle：`BUILD SUCCESSFUL in 56s`。
- JUnit：ReplayGuard audit 2 tests + pairing protocol 4 tests，**6 tests / 0 failures / 0 errors / 0 skipped**。
- Artifact：[u27-replay-guard-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50198652198/artifacts/17183368217)，ID `17183368217`，SHA-256 `9dece653f1a66d3f8ff096a17e8a7202baa80437ce7288306b3c3bac6a171b04`。

前两轮失败均为测试 harness 断言问题，不是生产代码测试失败：
- Run `50198316051`：Java `InputStream.read()` 在 EOF 返回 -1，而不是抛 `EOFException`；修正 EOF 断言后 Run `50198363200` 通过。
- Run `50198505048`：合法活动 session 的 CANCEL 按协议返回 ACK，测试错误地期待静默关闭；改为验证 ACK 和 session 清理后，最终 Run `50198652198` 全部通过。
- 失败 run 与最终 run 均只运行隔离审计 workflow；未触发生产 `build.yml`。

## 6. 风险边界与后续设计方向（不实施修复）

- 攻击者需要能连接 pairing TCP listener，并知道本机 peer ID/端口；测试没有证明互联网远程可达。
- 每个 CANCEL 必须是结构合法 frame，含有效 UUID、合法 sender peer ID 和正确 target peer ID；但不需要现有 session 或已配对密钥证明。
- 全局槽位按 session+sender 分配，不按 sender 设置配额；单一 sender 使用不同 UUID 即可填满。
- 新 pairing session 在现有条目到期前被 fail-closed；生产 Host TTL 为 120 秒。攻击者可在条目过期后再次填充。
- 不影响已占有 replay slot 且序列递增的活动 session；测试专门验证了活动 CANCEL 正常返回 ACK。
- 后续集中修复设计需保留活动 session 的 replay protection 和 CANCEL 语义，同时避免未知 session control frame 先占用全局 replay 容量；还需考虑按 sender 资源配额、REQUEST 与 session-bound control 的不同准入策略、并发竞态和恢复测试。本阶段不改 runtime，不单独打补丁。

## 7. 生产隔离

生产分支 `feature/lan-p2p-v2-only` 与基准 `3fd17977792e273d9822a66073762afbdc2f658b` 仍为 `identical`、ahead 0 / behind 0。生产 `build.yml` 未触发；没有 runtime 修改、合并、APK build、部署、安装或真机验收。
