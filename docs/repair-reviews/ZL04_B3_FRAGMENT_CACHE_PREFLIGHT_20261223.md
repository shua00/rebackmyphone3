# ZL-04/ZL-05 B3：fragment payload cache / protocol preflight（2026-12-23）

## 1. 目标与审计结论

B3 在 B1 Outbox scheduler、B2 ACK-grace route-refresh 之后，审计长消息发送/接收的分片准备成本、缓存边界和协议预检。

接收端原有持久化 partial-fragment cache 已有明确硬边界，不需要另建后台清理机制：
- 最多 32 个并行 fragment sessions；
- 所有 session 的 Base64 fragment data 总量最多 2 MiB；
- 单 session TTL 30 分钟，过期时间从 first_seen 固定计算，不滑动续期；
- expiry index + session/fragment 外键级联删除；
- 过期 session 在后续 fragment 写入或 load 时惰性清理，无定时扫描线程。
- storeIncomingFragment 校验 peer/message/session 元数据、fragment 数量与总字节数关系、canonical Base64、每片精确长度；相同 index 相同数据幂等返回 duplicate，不同数据冲突拒绝。
- fragment ACK 只确认该片已持久化；必须完成全片重组、整条 SHA-256 校验并成功写入 Inbox 后，才发送最终 chat.ack。

发送端发现的主要重复成本：一条长消息发给多个固定目标、或 ACK 推进到后续 8-fragment window 时，重复执行 UTF-8 编码、SHA-256、chunk copy 和 Base64。以上结果只依赖消息正文，不依赖目标 peer；只有包含 target_peer_id 的最终 JSON/HMAC datagram 必须逐目标生成。

## 2. 实施内容

候选分支：test/zl04-target-admission-20261223

### 2.1 明确协议预检结果

LanP2pFragments.preflightMessageBody() 返回不可变 preflight 结果：
- 精确 UTF-8 byte count；
- fragment count；
- 是否需要按 300-byte raw chunk 分片。

预检仅计数 UTF-8 scalar 并校验 surrogate pair，不分配 UTF-8 byte array、Fragment、Base64、digest 或认证 JSON。旧 validateMessageBody() 保留为兼容入口并委托给 preflight。

### 2.2 消息级 PreparedMessage

新增 LanP2pFragments.PreparedMessage：
- 一次生成 UTF-8 bytes、整条 SHA-256、chunk、Base64；
- 暴露只读 fragment list；
- 不包含 sender/target 认证 envelope；
- split() 保留原有可变 List 返回约定，内部委托 prepare 后复制列表，避免无意改变旧调用者契约。

### 2.3 有界、惰性发送缓存

新增 LanChatFragmentPayloadCache：
- key 为 messageId，同时校验相同 key 对应的 body，避免错误复用；
- 最多 4 条 entry；
- Base64 payload 总字符数不超过 768 KiB；
- 2 分钟 TTL，使用 elapsed realtime；
- LRU 淘汰；过期清理只在访问时发生；
- 不启动 timer、polling worker 或后台清理线程；
- 只缓存消息级 PreparedMessage，不缓存任何 target-specific authenticated packet；
- Service teardown 调用 close；关闭后的竞态调用仍可临时 prepare 当前工作，但不会重新留存到 cache。

缓存接入：
- 初次 transmit 对多个 fixed targets 共享同一份 prepared payload；
- ACK 驱动的后续 fragment window 继续按 messageId/body 复用；
- broadcast fragment 与 unicast target 的认证 datagrams 仍按目标分别构建，最终 UDP datagram size 检查不变。

### 2.4 接收端缓存与协议边界测试

新增测试覆盖：
- 32 sessions 可存储，第 33 个 session 被拒绝；
- TTL 到期后由下一次写入惰性清理，fragment rows 随 session 级联删除；
- 相同 fragment index + 相同内容幂等 duplicate；
- 相同 index + 不同内容拒绝，不覆盖原缓存；
- preflight 的 UTF-8 byte / 300-byte chunk 边界；
- PreparedMessage 与既有 split wire payload 一致且只读；
- payload cache 同 messageId/body 复用、body 变化替换、TTL 过期、entry cap/LRU、close 后不留存。

## 3. 代码成本

B3 相对 B2 final：
- 8 files changed；
- +383 / -18（net +365）；
- 候选 compare：ahead 21 / behind 0；这 21 是逐文件顺序提交数，不代表 21 个独立功能批次。
- 没有增加第三方依赖、线程、timer、网络扫描或轮询。

## 4. CI 证据

最终 Run：[Actions #4338](https://github.com/shua00/rebackmyphone3/actions/runs/51315686128)
- Run ID：51315686128
- tested SHA：e02b90751a1e1c5ae9196bbed38303411ae51c51（与候选最终 HEAD 一致）
- 8/8 jobs completed / success。
- Python：617 tests，1 skipped，0 failures。
- Windows/Ubuntu 三节点 simulator、Rescue2 diagnostic reference model、Windows socket binding 均成功。
- Android testDebugUnitTest、assembleDebug、assembleRelease -PincludeDiagnostics=false 成功。
- Artifact ID：17656255228；size：846,106 bytes；SHA256：c526f96eb123102be9afc1f2f9df25f2655206752a1746184c645e7911b6ca45。仅生成，未安装。

### 失败轮次记录

- Run #4329：Python 617 tests 中 2 failures。一个旧 UI contract 的字符串截取区间把新 prepare() 方法也包含在 preflight validator 检查中；另一个旧长消息测试仍要求 builder 直接调用 split(body)。两者均是契约边界未随职责拆分更新，不是 runtime test failure。Python job failure 使依赖的 Android build 未运行。
- Run #4336：Python 617 tests 中 1 failure。旧测试在 transmitLocalUdpMessageInternal 中寻找 cache 调用，但真实 cache lookup 位于预构建 transmitLocalUdpMessage 和 ACK window continuation 层。将断言改为检查真实调用边界。Python job failure 使依赖的 Android build 未运行。
- Run #4338：上述契约调整后 Python 617/1 skipped；所有 8 jobs 成功，Android unit/debug/release 均实际执行成功。最终验收只采用 Run #4338 的精确最终 SHA。

## 5. 分支与操作边界

- 候选分支：test/zl04-target-admission-20261223；B3 base db111737b6f1aa24dac2eb1502bea6c2aa33bfb3；final e02b90751a1e1c5ae9196bbed38303411ae51c51。
- 未创建 PR（复核无匹配 PR）、未合并、未 cherry-pick。
- 生产 authoritative branch feature/lan-p2p-v2-only 在 B3 docs 同步前与 B2 docs HEAD 813451c24ef884891b04bae2f6fc93ff3a7bb3c7 完全相同；本批 runtime 只在候选分支。
- 操作纠错记录：一次创建测试文件时遗漏 branch 参数，文件短暂落在默认分支 main；立即以删除提交 4235cdc258c71cd5f341e1a99ac8e580418ecfba 删除，并确认该路径在 main 已不存在。该文件是测试源码，不是 runtime；没有保留在默认分支当前树，也没有进入生产 authoritative branch。此操作失误如实记录，不将其描述为从未发生。
- 未安装 APK、未部署设备、未进行现场 CPU/能耗或 Armbian 验收。

## 6. 证据边界与后续

- B3 证明的是候选代码在当前 Python、Windows/Ubuntu 模拟、Android unit/Robolectric 与 APK build 通过；不是实际设备长消息/多 peer/重启/网络切换验收。
- #4029 最终 ACK / Outbox terminal state 仍未闭环；E4/E5 仍 pending。
- B1 双 Service UDP receive timeout 继续作为间歇性 CI 观察项；B3 不宣称已定位或消除该问题。
- B3 未改变 final ACK 必须 Inbox committed、RouteBinding、Listener Lease、generation 和 final send gate。

**状态：** B3_IMPLEMENTED / FINAL_CI_GREEN / CANDIDATE_ONLY / NOT_MERGED / DEVICE_E4_E5_PENDING。

下一批建议 **B4：mixed-target / Path-A→Path-B 真正集成发送链回归**，通过生产入口、真实 dispatch failure handler 和 fallback dispatcher 验证组合行为；继续保留 per-target retry、RouteBinding/Lease 与 ACK durable state 门禁。
