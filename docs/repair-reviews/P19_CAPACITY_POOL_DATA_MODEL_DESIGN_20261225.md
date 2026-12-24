# P19 Outbox 容量分池数据模型与 Admission 设计（2026-12-25）

## 1. 目标与边界

本设计把已获用户确认的容量分池原则转成可实施前的逻辑模型、容量关系、状态迁移约束、配置边界与验证计划。目标是避免 `waiting_peers` 冻结记录、`retry_paused` 可恢复积压长期挤占新消息入队空间，同时不丢失任何未 ACK 且仍可恢复的固定目标消息。

本轮只完成设计，不改 runtime、tests、workflow、schema、build/deployment；不确定新容量数字；不执行 CI、AVD、真机或 Armbian。所有实现仍需用户另行授权，并只在 `integration/device-finder-mainline` 分批实施。

## 2. 核心建议

### 2.1 以现有 Outbox state 推导逻辑池，不新增重复 pool 状态列

**首选：pool 是派生分类，不是第二套持久状态。**

建议映射：

| 逻辑池 | 识别条件（设计候选） | 语义 |
|---|---|---|
| ACTIVE | 非终态，且 state 既不是 `waiting_peers` 也不是 `retry_paused` | 当前可调度、可发送或等待常规 retry 的消息 |
| RECOVERY | state = `retry_paused` | 暂停但仍可能由真实 peer/global recovery 重新开启的消息 |
| RETAINED | state = `waiting_peers` | 首次发现窗口结束后的冻结收件人结果，不因普通新 peer 出现而扩大 recipient snapshot |
| TERMINAL | state = `delivered` 或 `expired`（以及实现中经审计确认的其他终态） | 不参与非终态 admission 池；按独立历史清理/保留规则管理 |

实现前必须从当前集成分支源码枚举全部实际 state 写入点、查询条件和迁移历史，确认 ACTIVE 的精确 allowlist 与全部终态。**未知 state 不得静默归入 ACTIVE 或 TERMINAL**；应让诊断可见，并使容量 admission fail closed，直到分类明确。不能仅凭本设计表直接改 SQL。

理由：
- 避免 `state` 与新增 `pool_class` 双重事实源产生漂移。
- 状态转移即逻辑池转移，减少跨表同步。
- 若未来确有无法由 state 稳定推导的需求，再以单独 ADR 证明显式字段的必要性，并规定唯一写入点/一致性约束。

### 2.2 消息行是容量计量单位，target 行不是

- 行数配额按 Outbox message row 计数；多 peer targets 不把一条消息重复计为多条 Outbox 消息。
- 正文字节配额按 message body 的 UTF-8 byte length 计量，保持与现有 8 MiB 语义兼容。
- target 数、fragment 数、索引/SQLite page、日志和诊断数据不混入 body-byte 计量；它们需要单独测量 DB/storage overhead，不能误称为已被 8 MiB 覆盖。
- 同 messageId 幂等入队不重复占用行数/正文额度；更新已有记录必须按事务后的实际分类和正文长度重新核算。

## 3. 容量关系：分池上限 + 全局硬上限

配置模型建议先定义字段语义，不定义数字：

- `global_max_rows`、`global_max_body_bytes`：所有非终态 Outbox 消息共享的硬上限。
- `active_max_rows`、`active_max_body_bytes`：ACTIVE 池上限。
- `recovery_max_rows`、`recovery_max_body_bytes`：RECOVERY 池上限。
- `retained_max_rows`、`retained_max_body_bytes`：RETAINED 池上限。
- `active_new_admission_reserve_rows`、`active_new_admission_reserve_bytes`：活动池中为新消息 admission 保护的容量空间；暂不确定其实现表达式和数值。

每次 admission 都必须同时满足：
1. 目标池的行数与正文 bytes 上限；
2. 全局非终态行数与正文 bytes 硬上限；
3. 活动池新消息预留规则；
4. 当前消息 TTL/过期处理规则。

### 3.1 配额语义建议

建议把各池上限定义为**硬的 per-pool ceiling**，同时设置**全局硬上限**。池额度不是彼此可透支的独立存储分区；但全局上限始终是最终安全边界。配置校验至少要求每个池上限不大于对应 global cap；是否进一步要求三池额度之和不大于 global cap，取决于产品选择：
- 若三池额度代表“预留分区”，则必须约束其总和不超过 global cap，但会产生某池空闲、另一池满载时的容量闲置。
- 若三池额度代表“各自最大允许值”，则可以允许额度之和大于 global cap，由事务性 global cap 裁决总量，池间不能越过各自 ceiling。

**当前推荐第二种：per-pool ceiling + global hard cap。** 它允许按实际积压调整各池上限，同时不突破全局总量。必须在诊断中区分“pool ceiling reached”和“global cap reached”，给出明确拒绝原因。

### 3.2 新消息 headroom 仍需精确定义

用户已批准活动池为新消息保留 admission headroom，但 reserve 的计数对象和释放时机必须与现有 schema 对齐。不能凭空假定当前有可靠的 `first_attempt_at` 或 `ever_dispatched` 字段。

实施前必须核实：
- 是否能从现有持久字段可靠区分“尚未首次 dispatch 的新入队消息”与“已进入 retry 生命周期的 ACTIVE 消息”；
- 若不能，选择新增最小持久标记，还是改为按 ACTIVE pool watermark/优先级规则保护 headroom；
- 新消息首次 dispatch 后何时释放 reserve；
- 多 target 消息部分 ACK、首次发送失败、仅 discovery 的消息如何计量；
- 并发 enqueue 与 recovery promotion 同时发生时谁优先。

建议把 headroom 视为 admission 规则，而非第四个持久池。未完成上述字段审计和状态转换证明前，不冻结具体算法。无论采用哪种实现，reserve 不能导致恢复消息永久饥饿；应有有界等待/公平性验证。

## 4. 状态迁移与恢复行为

| 事件 | 预期逻辑迁移 | 必须保持的约束 |
|---|---|---|
| 新消息成功入队 | → ACTIVE | 只有通过 pool + global + reserve 检查后才对用户确认已入队 |
| 首次发现窗口结束且无固定收件人 | ACTIVE → RETAINED | recipient snapshot 冻结；普通 peer beacon 不得重新打开或扩展 |
| attempt budget 用尽 | ACTIVE → RECOVERY | 不丢消息/targets；不占 ACTIVE 配额 |
| 对应 peer/global 的真实恢复事件 | RECOVERY 中相关工作重新具备资格；必要时转回 ACTIVE | 只恢复事件 scope 覆盖的 targets；不能清除无关 peer 状态 |
| 成功 ACK/所有 targets 完成 | → TERMINAL | ACK/Outbox 原子语义不变 |
| TTL 到期 | → TERMINAL expired | 到期前不能因容量压力提前静默淘汰 |
| terminal cleanup | TERMINAL 历史清理 | 与非终态池 admission 分离；保留期另行配置/评审 |

**关键未决点：RECOVERY → ACTIVE 的容量冲突。** 若 ACTIVE 已达上限，恢复事件不能丢失，也不能无条件突破池上限。候选行为：
- 保持消息处于 RECOVERY，保留“已恢复/待提升”的可重试资格，在 ACTIVE 有空间时再原子提升；
- 或为恢复提升定义受控优先级/容量保留；
- 不建议把恢复消息直接塞入 ACTIVE 并突破 ceiling，也不建议因为当前 ACTIVE 满而清除其恢复资格。

需要进一步检查现有 recovery event 是即时重置持久 target 状态，还是仅唤醒 scheduler；再决定是否需要持久化“ready-to-resume”状态。不可在此阶段擅自增加第四个池或第二个 timer。

## 5. 配置与动态调整

### 5.1 集中配置

建议一个不可变 `OutboxCapacityConfig` 快照作为唯一配置入口，集中承载上述字段；Store admission 每个事务开始时使用同一配置快照，避免一笔事务中途读到不同配置版本。配置来源、持久化位置和用户可见调参界面暂不决定。

### 5.2 校验

- 所有 row/byte/reserve 数值必须非负；需要正数的全局硬上限必须大于零。
- 每个 pool ceiling 不得超过 global cap。
- reserve 不得超过 ACTIVE ceiling 或 global cap。
- 对 overflow、单位转换、UTF-8 bytes 计算和整数边界做安全校验。
- 非法配置不能静默回退到无限制或扩大容量；使用安全的已知默认配置并记录诊断，或拒绝启用新配置。具体 fail-safe 策略在实现前单独确定。
- 配置版本需可诊断；每次 admission 记录配置版本与拒绝类别，不记录消息正文。

### 5.3 调参时的在途数据

调低上限时：
- 不删除、不改写、不提前过期现存消息。
- 允许现存池短暂超过新 ceiling，标记为 over-limit；暂停该池新增 admission/晋升，直到自然 ACK、TTL 或合法清理释放空间。
- 全局硬上限调低后若现存非终态记录已超过新值，也不能静默删除；拒绝新的非终态入队，继续允许 ACK、过期状态转换和必要恢复处理。
调高上限时：
- 新额度对后续 admission 生效；不要求重写旧记录。
- 配置更新必须原子切换快照，不能在并发事务中混用版本。

上述策略使配置可调，但不会让“调低容量”变成数据丢失操作。

## 6. 数据库迁移与兼容

首选不新增 `pool_class` 列，因此纯粹的分池策略可以不需要为每条消息写入重复分类。但配置持久化可能仍需要新表/偏好项；必须先确定配置生命周期。

迁移/兼容原则：
1. 迁移前审计当前 schema version、所有 state 值和历史记录分布。
2. 旧状态按 state 映射到逻辑池；不认识的 state 进入诊断/阻断，不自动删除。
3. 若未来确需新增字段，只允许一个权威写点，并提供旧版本回滚/降级读取策略。
4. 数据迁移不重置 attempts、ACK bitmap、recipient snapshot、created_at、TTL、messageId 或 target retry deadlines。
5. 迁移失败不得部分应用池分类；应事务回滚。
6. 新配置缺失时使用经评审的兼容默认配置，不能把所有记录迁到 ACTIVE 以“修复”容量。

## 7. 事务性 Admission 设计

所有 enqueue、state transition、recovery promotion、terminal transition 必须在同一 SQLite transaction 中进行相关容量核算与写入：

1. 取得同一不可变 config snapshot。
2. 在事务内执行到期状态更新（沿用现有 TTL 语义），不做超出 TTL 的提前淘汰。
3. 检查 messageId 幂等存在性；若已存在，按幂等契约处理，不重复计数。
4. 读取/计算全局与目标池 row/body-byte 使用量。
5. 校验目标池 ceiling、global hard cap、active reserve 和状态迁移资格。
6. 执行 insert/update/state transition。
7. 事务提交后才向调用方报告 accepted。
8. 失败时明确返回可诊断的拒绝类别（pool full / global rows / global bytes / reserve / invalid state/config / DB error）；不得误报发送成功。

SQLite 写事务串行化可作为并发入队的基础，但必须确认当前 transaction mode、所有容量检查都在同一事务内、没有外部预读后再写的 TOCTOU 窗口。必要时用并发测试证明不超限。不能仅依赖“SQLite 通常会串行”作为证据。

## 8. 观测与诊断

最小诊断字段建议：
- config_version；
- 每池 rows/body_bytes 与各自 ceiling；
- global rows/body_bytes 与 global cap；
- reserve configured/available；
- admission result/rejection reason；
- over-limit-after-config-change 标记；
- unknown-state count。

诊断不得输出正文、HMAC、认证 token 或隐私内容。计数采样应避免每次调度都做高成本全表扫描；是否维护 aggregate counter 由压力测量决定，初版可事务内批量聚合。

## 9. 验证计划

### 9.1 逻辑与边界
- 每个合法 state 到唯一 pool；未知 state fail closed。
- ACTIVE/RECOVERY/RETAINED/TERMINAL 状态迁移矩阵完整；waiting_peers 不因普通 peer discovery 重新开放。
- 同 messageId 幂等 enqueue 不重复占容量。
- row 与 UTF-8 body bytes 分别达到上限、刚好等于上限、超过 1 单位。
- 每池 ceiling 与 global cap 同时触发时拒绝原因稳定且可诊断。
- target rows 不重复计入 Outbox message row cap。

### 9.2 并发与动态调参
- 多线程并发 enqueue 不突破任一 pool/global cap。
- enqueue 与 recovery promotion 交错，不丢失恢复资格、不突破 reserve。
- 配置快照更新与入队并发，不出现混用配置版本。
- 调低配置时不删除既有记录，阻止超限池继续新增；调高后容量正确恢复。
- 无效/溢出配置 fail closed；缺失配置使用兼容默认值。
- UTF-8 多字节字符、空正文、最大正文和整数边界。

### 9.3 恢复、公平性与存储
- retained pool 满载不能吞掉活动池新消息预留，但 global cap 仍最终约束总量。
- recovery pool 满载时不丢已有可恢复记录；真实恢复后能有界重新进入调度。
- ACTIVE backlog 不得长期消耗全部新消息 headroom；新消息与恢复消息均需有界公平性。
- TTL 释放容量与 terminal history cleanup 分离验证。
- 合成不同消息大小/targets 数量的压力集，测量事务耗时、SQLite query count、DB page/WAL 增长、内存峰值和队列满载拒绝率。

### 9.4 AVD/CI 目标（未来获准实现后）
- CI：状态分类、配置边界、事务/并发、迁移兼容、动态调参、recovery promotion、幂等与拒绝语义。
- 双 AVD：多 peer 混合可达、waiting_peers 保留、retry_paused 恢复、活动池满载时新消息 headroom、global cap 与 TTL 释放。
- 真机：只补充 OEM 后台限制、SQLite 实际存储/性能、长时间离线与厂商网络恢复差异。

## 10. 决策状态与下一步

已确认：
- `waiting_peers` 从 ACTIVE 容量分离，保留但受 retained/global/TTL 硬限制。
- `retry_paused` 独立作为可恢复积压。
- 不自动淘汰未 ACK 且仍可恢复的固定目标消息。
- 容量数值暂定且未来必须可调。

本设计建议：
- pool 分类优先由现有 state 派生，不新增重复 `pool_class` 状态列。
- per-pool ceiling + global hard cap；各池上限是独立 ceiling，不是可突破 global 的额外配额。
- 配置通过不可变快照集中管理；调低上限不删现存记录。
- enqueue/state transition/recovery promotion 的容量检查与写入必须事务化。

仍未决定：
1. 当前所有 state 的完整 allowlist 与 terminal 状态；
2. active new admission reserve 的可靠计量字段/算法；
3. RECOVERY 满载或 ACTIVE 满载时的 promotion fairness；
4. 配置持久化来源、默认值、热更新/重启生效边界；
5. aggregate counters 与 SQL 统计的性能取舍；
6. terminal history 的独立保留/清理期限；
7. 各池具体容量数字。

状态：`CAPACITY_POOL_DATA_MODEL_DESIGN_DRAFT / STATE_DERIVED_POOL_RECOMMENDED / CONFIG_TUNABLE_REQUIRED / NO_NUMERIC_DEFAULTS / NOT_IMPLEMENTED / NOT_CI_VERIFIED`。


## 11. 集成主线源码核查补充（2026-12-25）

### 11.1 精确基线

只读核查长期集成分支 `integration/device-finder-mainline`，HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`：

- `LanChatStore.java` Blob `5b93b0f160b7e6ef2b5b82beae87f27c738c6c41`。
- `LanChatRetryPolicy.java` Blob `a910099952ff8faa0ac1057fc44d01776a55ca97`。
- `LanChatDeliveryState.java` Blob `9ead74ad428eeaa4822d6e60a2298323f8c718e5`。
- `TrackingService.java` Blob `b3002c4393d20a32ab828d479111643140444d2c`。

### 11.2 当前 message state 已核实为六种

`LanChatDeliveryState` 明确声明六个 message-level state，且 Store 写入/迁移路径与其一致：

| state | 逻辑池 | 源码语义 |
|---|---|---|
| `discovery_pending` | ACTIVE | 等待首次 discovery/首轮收件人窗口；不是终态 |
| `pending` | ACTIVE | 固定目标消息仍有可处理的发送/重试工作 |
| `retry_paused` | RECOVERY | retry epoch 耗尽后暂停，真实 global/peer recovery 可重新开启 |
| `waiting_peers` | RETAINED | 首次发现窗口结束且无固定收件人；冻结结果，不接受晚加入设备 |
| `delivered` | TERMINAL | 所有固定目标完成 ACK |
| `expired` | TERMINAL | TTL 到期或显式取消的终态账本 |

因此，state-derived 三池方案有直接源码依据；当前不需要新增 `pool_class` 列来表达这三种逻辑池。实现前仍应增加 state allowlist/unknown-state 测试，并审计历史数据库迁移后的实际分布。

### 11.3 容量核算和事务边界已核实

- `LanChatStore.DB_VERSION=15`；当前 `lan_outbox` 没有 `pool_class` 列。
- `enqueueWithRecipientSnapshot()` 与 `enqueue()` 都先 `beginTransaction()`，再对新 messageId 调用 `hasOutboxCapacity()`，随后在同一事务内插入 Outbox 行；固定 recipient snapshot/target rows 也在同一事务内完成。
- `hasOutboxCapacity()` 先把 TTL 到期的非终态行转为 `expired`，再统计 `state NOT IN ('delivered','expired')` 的行数和正文 BLOB bytes；当前 200 行与 8 MiB 限制确实包含 `discovery_pending`、`pending`、`retry_paused`、`waiting_peers`。
- incoming body 使用 Java UTF-8 bytes，存量 body 使用 SQLite `LENGTH(CAST(body AS BLOB))`；两者计量口径相符。
- `clearTerminalOutboxRecords()` 只删除 `delivered/expired` 及其 target rows；`waiting_peers` 不会被该清理删除，直到 TTL 将其转为 expired 后才进入终态清理范围。
- 这证明现有 enqueue 的全局容量核算处于事务内；但新增 per-pool ceiling 还必须覆盖所有状态迁移和 recovery promotion，不能只改 `hasOutboxCapacity()`。

### 11.4 RECOVERY → ACTIVE 是实际存在的事务状态迁移

- global recovery 与 peer-scoped recovery 都在 SQLite transaction 内，将符合 scope 的 `retry_paused` 消息改为 `pending`，并重置对应 target 的 retry attempt state。
- 这些 recovery 更新当前没有容量池检查，因为现状只有统一 global cap。加入 ACTIVE ceiling 后，必须在同一事务内检查目标 ACTIVE pool 容量再提升。
- 若 ACTIVE 满载，消息必须留在 RECOVERY 并保留“可恢复”资格；不能先重置 attempt counters/消费 recovery event，再发现 ACTIVE 无槽位。promotion 必须做到“容量可用时原子提升”，或设计等价的持久/可重试资格机制。
- 现有方法本身已有事务边界，后续可在此处加入 gate；但调度公平性和事件重试语义仍需独立设计。

### 11.5 新消息 headroom 的现有标记线索

当前没有显式 `first_dispatch_at` / `ever_dispatched` 列，但存在候选持久证据：
- 固定 target 首次 `markAttempt()` 会在事务中增加 `attempt_count`、写入 `last_attempt_at`，即使实际 socket send 后续失败也已经记录一次 dispatch reservation。
- target recovery reset 会把 `attempt_count`、`last_attempt_at` 清零，但保留 `last_recovery_at_ms`。
- discovery-only 消息使用 `retry_attempt_count`、`last_retry_at_ms`；recovery reopen 会设置 `last_event_retry_at_ms`。
- 因而可以研究组合这些字段构造稳定的 `ever_attempted` 派生谓词，可能不需要新增 schema 列；但必须覆盖旧版本迁移、恢复重置、部分 ACK、多 target 和 discovery-only 路径。当前不能仅凭这些线索宣称已证明无新增字段需求。

### 11.6 本轮源代码审计结论

- `STATE_DERIVED_POOL_MAPPING_SOURCE_CONFIRMED`：六个 state 到 ACTIVE/RECOVERY/RETAINED/TERMINAL 的映射有源码依据。
- `ENQUEUE_GLOBAL_CAP_CHECK_TRANSACTIONAL_CONFIRMED`：两条主要 enqueue 入口在事务内执行统一容量检查。
- `RECOVERY_PROMOTION_REQUIRES_NEW_POOL_GATE`：当前 recovery promotion 没有 per-pool admission gate，是未来实施时必须处理的真实接入点。
- `HEADROOM_MARKERS_CANDIDATE_ONLY`：已有持久标记可研究，但尚未证明所有旧数据/状态路径均可安全推导。
- 本轮仅只读源码与文档；没有修改集成分支 runtime/tests/workflow/schema，也没有执行 CI/AVD/设备验收。


## 12. 现有专项测试覆盖核查（2026-12-25）

集成主线 `LanChatStorePersistenceTest.java` Blob `f6d472abd4c9a33c73eba3989d85423423373853`，`LanChatRetryPolicyTest.java` Blob `832f2b3077a27210830bcd528cfe281182c7901d`。

已覆盖：
- 当前固定 200 行边界；`waiting_peers` 仍占统一容量；`delivered` 转终态后释放容量。
- 聚合 UTF-8 正文 bytes 上限。
- target-level retry pause、peer-scoped/global recovery、recovery cooldown 与进程重开后的 deadline。
- loadPending 75 条读取及 caller limit 行为。

尚未覆盖（不能把现有测试误称为容量分池验收）：
1. `retry_paused` 从 ACTIVE 容量独立计量；RECOVERY 池自身 row/byte ceiling。
2. `waiting_peers` retained ceiling 与 global hard cap 的交互。
3. ACTIVE/RECOVERY/RETAINED 三池同时混合、单池满载与全局满载的拒绝原因。
4. recovery promotion 在 ACTIVE 满载时不消费恢复资格、不重置计数，并在容量释放后有界恢复。
5. 新消息 admission headroom 与首次 dispatch/恢复重置/多 target 部分 ACK 的边界。
6. 并发 enqueue 下 per-pool/global row 与 byte 上限均不超限。
7. 动态调低配置不删除既有行、over-limit 处理；动态调高与配置快照并发。
8. unknown state、旧 schema migration、UTF-8 多字节边界与 terminal history retention。
9. SQLite 事务竞争、query count、WAL/page 增长与压力数据下的耗时/内存。

结论：已有统一容量与恢复行为测试可作为回归基线；分池必须新增针对新状态空间和 admission 算法的专项测试，不能仅改常量后沿用旧容量测试。
