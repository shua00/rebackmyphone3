# P19 Peer Discovery / Backoff 审计与实施契约（2026-12-25）

## 1. 本批目标与范围

- Batch：`P19-PEER-BACKOFF-20261225-01`
- 目标：在长期集成主线实现 Peer-scoped confirmed-miss backoff，保留唯一 Outbox wake scheduler，消除 reservation 与真实 miss 混用。
- PR 来源：#19，`test/stage0-cross-platform-faults-20261218`，source SHA `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`，Open / Draft / Unmerged。
- 本次只读源码/测试审计并形成实施契约；没有修改 runtime、tests、workflow、schema 或 build，没有合并 PR，没有生产 runtime 变更，也没有 CI/AVD/真机验收声明。

## 2. 本次核验基线

- 生产权威分支核验前 HEAD：`ed42ae9a216b3831399e77370d24f48460813aaf`。
- 长期集成分支核验 HEAD：`1d25153bc3594c1a2b0cde1de5c8a21d62acef2a`。
- 集成分支关键文件：
  - `TrackingService.java` blob `25c6d716a65c907c24dd7a7369d3b6007b6a2bd0`
  - `LanChatOutboxWakePlanner.java` blob `d5b3ae5a543239787f220808e630c263c1d20c8e`
  - `LanChatRetryPolicy.java` blob `a910099952ff8faa0ac1057fc44d01776a55ca97`
  - `LanChatOutboxWakePlannerTest.java` blob `8beaa7a52789aef5e82451601356b5177e5edb72`
  - `TrackingServiceLanFallbackIntegrationTest.java` blob `5f19a18fb791bc97ab74b667aca9e174eedabdd4`
- PR #19 来源候选：
  - `LanPeerDiscoveryBackoff.java` blob `cba7683d3390c1d791898d7f8d9c0faa0252d8ca`
  - `LanPeerDiscoveryBackoffTest.java` blob `e388347b0f38a69028204d4453a4e78332858467`
  - 来源 `TrackingService.java` blob `8aeaad3e948101b33b96a433397d3ed4d30f9d61`

以上是本次查询到的 branch/commit/blob 证据；后续写代码前必须再次刷新分支 HEAD 和文件 blob，不得把本节基线当作未来写入基线。

## 3. 集成主线当前实现

### 3.1 已有能力

- `lanChatRouteProbeLastAtMs` 按 peer 保存最近 probe timestamp。
- `LanChatOutboxWakePlanner.shouldProbePeerNow()` 与 `earliestRouteProbeAtMs()` 实施固定 60 秒节流。
- 唯一 `LanChatOutboxWakeTimer` 负责 Outbox retry/probe deadline；没有每 Peer timer。
- peer-specific recovery event 只清除该 peer 的 timestamp；global path/listener recovery 清空整张 timestamp map。
- directed challenge 在 probe executor 入队边界预留 timestamp；executor admission rejection 会用 token/timestamp 比较后恢复先前值。
- 现有 Service integration tests 已覆盖真实 Path A send failure → Path B fallback、混合 target ACK/backoff 隔离和单一 Outbox wake planner；这些不是 Peer challenge/backoff 的 Service 级验收。

### 3.2 确认的缺口

1. 当前主线没有独立 confirmed-miss counter/deadline；持续离线 peer 仍按固定 60 秒节流。
2. reservation timestamp 与 cooldown deadline 是同一个值。worker 在 executor 接纳后若因 Service/socket stale、route 已恢复、endpoint 无效、target 已 ACK 等原因提前退出，当前没有统一 compare-and-restore；可能在没有实际探测的情况下留下 60 秒等待。
3. timestamp 使用 `System.currentTimeMillis()`，而 listener lease/route 生命周期主要使用 `SystemClock.elapsedRealtime()`。墙钟校准会影响 probe 间隔判断。
4. `LanChatOutboxWakePlannerTest` 只覆盖固定 60 秒节流和 deadline；集成分支没有发现 `LanPeerDiscoveryBackoff` 状态 helper，也没有 60/300/900 秒、并发 miss 去重和 challenge lifecycle 的 Service 级测试。
5. `TrackingServiceLanFallbackIntegrationTest` 的 mixed-target 测试验证持久化 target retry backoff 隔离，不等同于 Peer discovery miss backoff。

### 3.3 历史跨 Peer 误记账问题

旧实现曾将一次 message-level broadcast challenge 的 timeout 结果扩散到所有未 ACK 且无 fresh route 的目标，造成一个消息窗口推进多个 peer 的 miss。当前集成主线尚未引入 miss counter，因此不能说这个旧缺陷仍以相同形式存在；但新实现必须从数据结构和测试上阻断它：每个 peer 独立记账，A 的成功/失败不得改变 B 的 miss count/deadline。

## 4. PR #19 来源语义及需要修正的边界

来源 helper 提供 60 秒、5 分钟、15 分钟封顶的递增 delay、peer-scoped state、`recordMissIfDue()` 原子去重、认证成功单 peer reset、path invalidation clear 和 deadline 查询。10 项 helper 单测覆盖了基本策略与线程竞态。

不照搬来源 TrackingService，原因如下：

1. 来源的 `recordPeerDiscoveryMissesAfterChallengeWindow()` 按当前 message target 列表遍历所有未 ACK/无 route peer，但没有把“本次 challenge 实际成功 dispatch 的路径和 peer 集合”作为不可变结果传入。timeout timer 在异步 probe worker 完成 dispatch 前已安排；若 worker 因队列拒绝、地址解析失败或 stale path 提前退出，timeout 仍可能为未实际探测的 peer 记 miss。
2. 来源 empty-recipient global scope 使用 `recordMiss()`，不是 `recordMissIfDue()`；重复 global discovery window 可在 active backoff 内继续增加 miss。
3. 来源 10 项测试是纯策略测试，没有覆盖 Service 的实际 broadcast/directed challenge 交错、executor rejection、stale Listener Lease、ACK race 和实际 dispatch 结果关联。
4. 来源 helper 不拥有 timer/worker；该边界值得保留，但需要和主线现有 reservation 生命周期融合，不能再并行引入第二套 scheduler。

## 5. 实施契约

### 5.1 单一状态所有权

- 在 integration branch 由一个 peer-discovery state owner 管理 peer miss count/deadline、global scope 和 probe reservation token。
- 每个固定 peer 的 miss state 相互独立；empty-recipient discovery 使用独立 global scope。
- reservation 与 confirmed miss 必须是两个独立状态：reservation 只阻止重复入队/并发 challenge，不增加 miss count，也不自行生成 60 秒 cooldown。
- reservation token 必须绑定挑战 nonce、Path fingerprint、Listener generation/lease 和 peer identity；回滚必须 compare token，不能撤销后来更新的 reservation。

### 5.2 时间与退避

- 所有内存 deadline 使用单调时钟 `SystemClock.elapsedRealtime()`。
- confirmed miss delay：第 1 次 60 秒，第 2 次 300 秒，第 3 次及以后 900 秒封顶。
- 不创建第二个 timer；现有 Outbox wake planner 只查询最早有效 peer deadline，并继续由现有唯一 Outbox wake timer 负责唤醒。
- active reservation 期间不因 Outbox wake 重复发起同 peer challenge；挑战结束/回滚后由现有 planner 重新计算下一有效 deadline。

### 5.3 何时记 miss

仅以下条件全部满足时可记录 peer miss：

1. 本次 challenge 已在仍 current 的 Path/Listener lease 上实际成功 dispatch 至少一个 datagram；
2. challenge nonce 与 peer/path/generation 的绑定仍有效；
3. 对应 challenge window 已结束，且没有认证 Peer×Path route；
4. target 在结算时仍未 ACK、未终态，且确实属于本次已 dispatch challenge 的 expected-peer snapshot。

- directed dispatch 失败仅在 socket send 实际失败且 path context 仍 current、peer 仍无 fresh route 时记录；若只是 worker 未执行、路径失效、endpoint 校验失败或 target 已 ACK，则回滚 reservation，不记 miss。
- broadcast challenge 必须保存不可变的 expected-peer 集合和实际 dispatch 结果；不能仅凭 messageId 在 timeout 时重新读取所有 pending targets 并一概记账。
- 同 peer 的 broadcast 与 directed challenge 同时超时，统一通过原子 `recordMissIfDue(peerId)`，同一 backoff window 最多增加一次。
- global empty-recipient scope 也必须原子去重；未实际 dispatch 的空目标发现不能记 global miss。

### 5.4 reset 与回滚

- 认证 route 成功：只 reset 该 peer 的 miss state，并释放/完成该 peer 对应的 reservation；不清除其他 peer。
- 真实 path trust invalidation：清除全体 peer/global miss state，并使绑定旧 generation/lease 的 reservation/challenge 失效。
- routine callback、重复 snapshot、单 peer ACK、普通 Outbox wake 不得清空全体 backoff。
- executor rejection、stale path/socket、route 已恢复、invalid endpoint、target ACK race、challenge setup failure：compare-token rollback；只有真实 dispatch 后的有效 timeout/failure 才转成 confirmed miss。
- Service teardown 清理本实例 reservation；内存 miss state 不持久化，Service 新实例自然从空状态启动。不得将跨实例重启误判为同一实例重复 miss。

## 6. 必须增加的验收矩阵

### 6.1 纯策略单测

- 60/300/900 秒递增与封顶、elapsedRealtime deadline overflow。
- peer A/B 隔离；认证 A 只 reset A；global scope 独立。
- 同 peer broadcast + directed 并发 miss 原子去重；global 重复窗口也去重。
- reservation token：重复 reserve 被拒、executor rejection rollback、旧 token 不得回滚新 reservation、完成/取消释放。
- deadline 查询正确组合 backoff 与 active reservation；不产生第二 scheduler。

### 6.2 TrackingService 集成测试

- 实际 directed challenge 成功 dispatch 后 timeout，恰好记一次 miss。
- 实际 broadcast challenge 只结算本次 expected-peer snapshot；未 dispatch、executor rejection、stale path 不记 miss。
- 一个 broadcast window 中 A ACK、B timeout：A reset/成功，B 只增加一次 miss。
- broadcast 与 directed 同 peer timeout 竞态：只增加一次。
- worker 在队列中等待时 target ACK、route 恢复或 Listener Lease revoke：reservation 正确释放，不留下假 cooldown。
- executor rejection compare-and-restore，不覆盖并发更新。
- peer A recovery 不清除 peer B backoff；global path invalidation 才清空全体。
- 验证唯一 Outbox wake timer 的最早 deadline 和 teardown 取消；无 per-peer timer/第二 retry loop。

### 6.3 双 AVD 与真机边界

- 双 AVD：无预置 peer 的自然发现、peer 暂时不可用后恢复、A 恢复不影响 B、route event 能及时绕过该 peer 自身 cooldown、ACK/Outbox 完整闭环。
- CI：并发 miss、队列拒绝、dispatch failure、stale generation、ACK race、时钟边界等确定性故障注入。
- 真机保留：OEM Wi-Fi 行为、热点/STA+AP、VPN/多 Network、无线漫游和射频环境；双 AVD 固定 Wi-Fi 不能替代这些场景。

## 7. PR #19 相关功能的状态校准

- Peer Discovery/backoff：主线固定 60 秒节流已存在；递增 confirmed-miss state 与 token 生命周期尚未集成；状态为 `DESIGN_CONTRACT_READY / NOT_IMPLEMENTED / NOT_CI_VERIFIED`。
- Outbox eligibility：本次读取到集成分支已有独立 `LanChatOutboxEligibilityPolicy`、对应测试及 TrackingService 调用点；实现基于完整 200 条快照、bulk target snapshot、eligibility 后最多 9 条。此事实纠正旧登记中“未集成”的表述。其当前完整 CI 适用性本轮未重新核验，后续作为验收复核，不再预设重新实现。
- Hotspot：仍是后续独立切片；本批不改其实现或验收状态。
- PR #19 仍 Open/Draft/Unmerged；本批不整体合并，不复制来源 TrackingService/LanChatRetryPolicy。

## 8. 本批结果与下一步

- 审计：`READ_ONLY_AUDIT_COMPLETE`。
- 实施契约：已明确状态 owner、单调时钟、miss 记账条件、reservation rollback、reset 边界和测试矩阵。
- runtime/test/CI/AVD/真机：本批均未执行。
- 新顺序：`P19-PEER-BACKOFF` → `P19-HOTSPOT-LISTENER-FENCE` → `P19-OUTBOX-ELIGIBILITY-ACCEPTANCE`（先核对现有实现与最终 SHA 的完整 CI，再仅补缺口）。
- 下一批代码只允许在 `integration/device-finder-mainline`；写入前重新读取 HEAD/blob。生产 runtime 不动，PR #19 不整体合并。
