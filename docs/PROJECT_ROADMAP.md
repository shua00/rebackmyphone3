# Device Finder 项目长期规划与阶段路线图

> 本文件记录长期目标、阶段顺序、依赖和退出门槛，不代替 GOVERNANCE_MASTER.md 的当前状态快照，也不直接授权实施。

## 1. 长期目标
建设可靠的 Device Finder LAN P2P 能力：无互联网时仍可在可达局域网内发现设备和传递消息；覆盖 Wi-Fi、移动网络、VPN、热点/AP、STA+AP、多接口和网络切换；以设备身份而非 IP 作为 Peer 身份；明确管理 Path Generation、Listener Lease、Peer Route 生命周期；保证持久化、分片、ACK、重试和恢复语义一致。

工程目标同样重要：关键行为可追踪、可复现、可仿真、可审计；生产变更有精确基线、独立审查、完整 CI 和必要的实体设备证据；跨会话连续性由仓库权威文档承担。

## 2. 规划原则
- 先证据、后诊断；先隔离验证、后生产同步。
- 先建立明确状态机和边界，再扩大功能。
- 只修复已证实问题，不因审计编号或假设直接批量改代码。
- 生产真实调用链优先于 helper-only 测试；真实进程边界优先于同进程替身。
- 自动化/仿真前置发现问题；真机验证 OEM、firmware、radio、power、真实 RF 等不可完全模拟的边界。
- 每阶段有进入条件、交付物、退出条件和残余风险；未达到退出条件不得越级。
- 路线图是规划，不是当前状态证明；恢复时对照总控和工作线登记册。
- 所有工作线的设计、实现、吸收、集成和验收均受 `GOVERNANCE_MASTER.md` §1 的跨工作线架构不变量约束；详细资源效率审计按 §3.67 执行。跨线冲突未完成裁决前，不并行叠加相互竞争的 scheduler/state owner。

## 3. 阶段路线图

### R0 — 现场问题证据化与运行版本确认
目标：针对 #4029 当前现场症状建立事实链。
交付：设备/对端原始日志、实际安装版本身份、复现步骤、message_id 时间线、现场问题分类。
退出条件：症状边界清楚；可复现则有 bounded reproduction，不可复现则明确证据限制；问题进入现场账本并关联 Test Escape Review。
当前约束：等待现场证据；根因确认前只读。

### R1 — 第三方审计成果复核与材料完整性
目标：继承 U-01..U-38，不从头重做；校准当前代码状态和原始材料完整性。
交付：PAUSE-007 收尾、报告 provenance、当前生产 Blob/diff 映射、风险分类和复核结论。
退出条件：原始/派生材料清楚区分；缺失材料封存；每项结论有证据边界；待处理项有稳定 ID。
依赖：按当前优先级恢复；明确高危事项可单独升级。

### R2 — Stage-0 三服务独立进程集成门禁
目标：server2.py、rescue2.py、chat.py 三种异构服务作为独立 OS processes 的完整 E2E。
交付：Linux/Windows harness、进程/端口/DB topology、challenge/ACK、短长消息、fragment ACK/retry/recovery、独立 shutdown/port release 证据。
退出条件：必需场景通过；known-bad/fault injection 能红灯；CI required jobs 全部终态；残余边界明确。
门禁：Stage 0 未 Exit 前不进入 Framework Design Freeze / 大规模生产 runtime patch。

### R3 — 验证体系和自我审计能力
交付：网络 fault injection、packet/ACK/fragment replay、多进程编排、SQLite contention、Android lifecycle/network simulation、竞态测试。
退出条件：关键测试有坏版本红灯/修复绿灯；纳入 CI gate；flaky 通过稳定性修复解决，不弱化断言。

### R4 — 全源码与跨模块审计体系
交付：源码 manifest、文件/行为双维覆盖矩阵、模块依赖图、关键调用链、跨语言协议核对、全局风险复核。
退出条件：每个纳入范围文件与行为路径有明确审计状态；排除项有理由；分段结果完成全局整合。文件覆盖率不等于行为覆盖率。

### R5 — 周期性第三方审计与发布候选治理
交付：审计者能力矩阵、试审记录、标准送审包、发现处理闭环、成本收益评价。
退出条件：第三方结论与内部复核分离；发现可复现；材料完整；修复进入 CI；残余风险有接受记录。

### R6 — 分阶段架构冻结与实施
目标：在 Stage 0、审计和验证门禁满足后，按小批次实施 LAN P2P 架构改进。
交付：架构决策、接口契约、实现批次、回归矩阵、完整 CI、候选构建与必要设备验证。
退出条件：每批达到验收标准；无未经授权的生产同步；设备风险单独验证。
本路线图不改变现有 Stage-0 gate，不代表当前已获 runtime 实施授权。

### R7 — 长期工程资产治理与跨会话连续性
目标：所有决策、计划、证据、测试、审计、运行材料和可复用经验均可跨会话恢复、追溯、复审和持续改进；将已确认缺陷经验转成可执行的设计/审计/测试/回归/CI门禁，并在适用时迁移到其他项目验证。
交付：
- 工作线登记册、handoff、接续提示词、持续校准和决策捕获；
- 项目专属/通用资产登记、五类知识索引、专题标准和原始证据关系；
- 资产 Stable ID、owner、生命周期、复审周期/触发器、去重/替代/退役机制；
- 缺陷学习复盘、回归样例、前移门禁、跨项目采用与独立验证记录；
- 资产健康度、同类缺陷复发、发现阶段、回归保护覆盖和门禁成本等分层指标。
退出条件：无聊天上下文的新会话可仅凭权威文档恢复当前工作；关键状态无冲突副本；正式资产均有来源、适用边界、责任与复审信息；重要缺陷经验能回流为可执行门禁；跨项目采用/验证如未发生则明确标注无证据；效果指标有可信口径，未测量项明确标记 NOT_MEASURED。不得以文档数量替代质量效果，也不得把真机专属问题伪装成自动化覆盖。

## 4. 里程碑变更控制
每阶段拆为小批次，记录目标、前置条件、输入基线、变更范围、步骤、测试计划、通过标准、回退策略、授权需求、证据归档和残余风险。用户改变目标或优先级时，更新路线图、工作线登记册、总控和治理事件。

## 5. 当前规划边界（2026-12-19）
- #4029 现场调查优先；等待原始设备及对端/服务端日志。
- 第三方审计复核和 PAUSE-007 保留，后续恢复。
- Stage-0 三服务独立进程 E2E 尚未完成。
- R1-R7 是规划，不表示已启动或完成。
- 未获授权不修改 runtime、测试、workflow、schema、build/deployment，不合并、不安装 APK、不部署/重启 Armbian、不执行真机测试。


## 6. ZL-03 资源效率修复路线（2026-12-23）

ZL-03 源码审计和测试方案已冻结，正式记录见 `docs/repair-reviews/ZL-03_RESOURCE_ADMISSION_AUDIT_20261223.md`。

1. Batch A：低成本入队校验 + 逐目标构建准入；必须以真实 TrackingService 混合目标反例证明无路由、未到期、已 ACK、预算耗尽目标零构建，并保留事务性发送/Path/Lease 最终门禁。
2. Batch B：逐目标 Outbox nextEligibleAt 与事件驱动恢复，避免单个无路由目标拉起全量消息扫描/构建。
3. Batch C：处理 ACK-window continuation 完整重建；先区分 raw split 与 target-specific HMAC packet，只有测量证明收益且生命周期/内存/密钥约束清楚时才实现缓存。
4. Batch D：独立评估 FileLogger 批量写入和目录清理节流；保留日志顺序、flush、轮转、容量和保留语义，不降级或删除必要日志。

当前：源码审计完成、测试方案冻结；生产修复未完成。既有候选与生产分支分叉，不直接合并。未跑本批 CI，未构建/安装 APK，未进行设备/能耗验证。不得将日志 duration 或系统耗电弹窗写成 CPU/电量因果证据。


## 7. ZL-03 Batch A 完成状态（2026-12-23）

**Batch A 已完成候选验证：**低成本入队校验 + 逐目标准入。最终候选 `test/zl03-batch-a-20261223` HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`；旧版红灯 #4267；最终 CI #4273 8/8 jobs success。生产 runtime 未合并，未安装 APK，未做真机/能耗测试。

后续保持独立批次：
1. Batch B：逐目标 Outbox nextEligibleAt/wake 调度。
2. Batch C：ACK-window 重复完整分片构建及安全有界复用。
3. Batch D：FileLogger 文件写入/目录清理 I/O 优化，保留日志和轮转语义。

不得因 Batch A 通过而关闭整个 ZL-03。

## 8. ZL-03 Batch B 当前状态（2026-12-23，取代 §6/§7 中 Batch B pending 的阶段描述）

**Batch B candidate verified：** test/zl03-batch-b-20261223 HEAD bacdec84dbf61071a044c6dcdbada4ec2dd6d220；最终 CI #4284 8/8 jobs success，Python 615（1 skipped），Windows Socket Binding 14（1 skipped），三节点模拟器 Windows/Ubuntu 各57，Rescue2 Windows/Ubuntu 各15，Android unit/debug/release build success。

- 有当前路由的目标按自己的 lastAttemptAt + retryDelay 计算 deadline。
- 无路由目标以 Network/Peer/Path 恢复事件为主；每 peer 保留60秒低频兜底，防止首次 peer.ack 丢失后永久滞留。
- 更早 deadline 替换较晚 timer；即时 retry event 取消旧 timer；generation 阻止过期回调误清理新 timer。
- route lookup 按 peer 去重；pending scan 使用完整有界上限200；无新线程、DB schema、wire protocol 或第三方依赖。

**证据限制：**虚拟时间验证的是 planner 策略，不是 Android Service 实际60秒 wall-clock timer；无 E4/E5、真机、CPU/能耗测量。候选未合并/部署/安装。下一步 Batch C：ACK-window fragment rebuild/cache；随后 Batch D：FileLogger I/O。ZL-03 继续 ACTIVE。

## 9. ZL-03 Batch C 当前状态（2026-12-23）

**Batch C candidate verified：** test/zl03-batch-c-20261223 HEAD 115451c1ca5c79b323ce59121bd9ffd14a7ee434；最终CI #4288 8/8 jobs success，Python615（1 skipped）、Windows Socket Binding14（1 skipped）、三节点模拟器Win/Ubuntu各57、Rescue2模型Win/Ubuntu各15，Android unit/debug/release build success。

- ACK-window continuation通过统一builder读取进程内缓存，避免每次ACK后重复split/SHA-256/Base64/JSON/HMAC完整分片集合。
- Cache严格按 messageId×peerId隔离，并复核sender、recipient、body、createdAtMs；不能跨peer复用认证包。
- 限额8项/4MiB/30min TTL/LRU；不增加后台清理工作；Service销毁清空；淘汰/重启时安全重建。
- 相对Batch B候选：5 files，+292/-4；生产Java+143/-2，测试/契约+149/-2。

**证据限制：**缓存策略单测、真实TrackingService builder/HMAC decode集成测试、源码契约和完整CI通过；没有完整ACK ingress→continuation→真实UDP的E3流程复测，也没有E4/E5、真机、CPU/能耗实测。现场378片/143次 continuation对应约54,054片重建属于机制推导的可避免工作量，不是本轮性能实测。候选未合并/部署/安装。下一步Batch D：FileLogger I/O批处理/清理节流；ZL-03仍ACTIVE。

## 10. ZL-03 Batch D 当前状态与跨批次评审入口（2026-12-23）

**Batch D candidate verified：** `test/zl03-batch-d-20261223` HEAD `41af6b6f623171ed8ae487c341f566802aff999b`；最终CI  #4298 8/8 success；Python613（1 skipped）、Windows Socket Binding14（1 skipped）、三节点模拟器Win/Ubuntu各57、Rescue2模型Win/Ubuntu各15、Android unit/debug/release slim build success。Artifact17643604350（833,346 bytes），未安装。

- FileLogger从每条日志一次open/append/flush/close/cleanup scan，改为单线程100ms coalescing、FIFO批量append、正常批次单open/flush/close。
- 每批最多64条/约64KiB估算保留内存；pending queue最多2048条/1MiB估算保留内存；overflow显式marker；logcat与memory snapshot即时写入。
- 5MiB轮转、跨天归档、7天保留不变；历史目录清理首次成功写入后每进程每24h至多一次。
- 成本4 files，+504/-63；生产FileLogger +289/-60。
- 证据为文件系统E2测试+完整CI；没有真机磁盘I/O、CPU/能耗或E4/E5。100ms缓冲和队列过载丢弃边界见Batch D验收卡。
- A/B/C/D候选尚未合并/部署/安装。下一步做跨批次组合评审与集成回归，评估E3 ACK continuation及E4/E5门槛；ZL-03仍ACTIVE，不能仅凭A-D各自CI绿灯就认定组合完成。


## §8 ZL-03 A–D 集成候选阶段（2026-12-23）

A–D 独立批次完成后，已从当前生产HEAD建立集成候选 `integration/zl03-a-d-20261223`；CI #4299 8/8 success。下一阶段为候选评审与Stage-0/真机证据补齐，不得把集成CI成功等同于现场性能验收或自动合并生产。详见 `docs/repair-reviews/ZL-03_A-D_INTEGRATION_ACCEPTANCE_20261223.md`。


## §9 ZL-04/ZL-05 B1–B3 候选批次进度（2026-12-23）

- B1 per-target Outbox deadline / single timer：候选 CI #4308 8/8；详见 B1 实施报告。
- B2 ACK grace route-refresh 判定统一：候选 CI #4317 8/8；route candidate 与 build admission / UDP attempt / durable ACK 分离。
- B3 fragment payload cache / protocol preflight：候选 CI #4338 8/8；同一长消息的 UTF-8/SHA/Base64 fragments 跨目标和 ACK windows 复用；目标认证报文独立；缓存有界、惰性过期、无后台 worker。
- 当前承载分支仍为 test/zl04-target-admission-20261223，B3 final e02b90751a1e1c5ae9196bbed38303411ae51c51。B1–B3 均候选-only，未创建 PR/合并/部署/安装。
- 下一批建议 B4 mixed-target / Path-A→Path-B 生产入口集成回归；完成完整 CI 后再评估组合候选。#4029 最终 ACK/Outbox terminal state、设备 E4/E5 仍未闭环。


## §10 ZL-04/ZL-05 B4 mixed-target / Path-A→Path-B 集成回归（2026-12-23）

B4 已在现有候选分支完成；报告：`docs/repair-reviews/ZL04_B4_MIXED_TARGET_PATH_A_TO_B_INTEGRATION_20261223.md`。

- 候选 `test/zl04-target-admission-20261223`；base e02b90751a1e1c5ae9196bbed38303411ae51c51；final/tested SHA c43d193b634794f2388739be128c7a3ff96a2cec；1 test file，+67/-0；生产 runtime 0。
- 新增真实 TrackingService send entry 的 mixed-target 测试：ACKed peer 不重发；live peer Path A send failure 进入生产 failure handler 并经 Path B real loopback UDP；no-route/backoff peer 不额外扣 attempt。
- 断言 final ACK / Outbox terminal state 不会由 UDP send 成功冒充；Path B Listener Lease current。已有 Path generation stale-context、ACK dispatch gate 与真实 fallback dispatcher 测试继续通过。
- 最终 CI #4339 / 51317986843，8/8 success；Python 617/1 skipped；Windows/Ubuntu simulator、Rescue2 model、socket binding、Android unit/debug/release slim build 均成功。Artifact 17654444647，845,883 bytes，未安装。
- 本轮无 CI failure/rerun；无生产 Java、依赖、线程、timer、polling、DB schema 或 wire protocol 变化。
- 证据为 Robolectric 合成 Path identity + real loopback UDP；不是物理 LAN/真机验收。E4/E5、#4029 final ACK/Outbox terminal state、CPU/能耗测量仍 pending。
- 候选-only，未创建 PR/合并/cherry-pick/安装/部署。B1–B4 自动化候选批次已完成，下一步为组合差异与项目原则复核，不自动关闭整个 ZL-04/ZL-05。


## §11 B1–B4 累计组合审计与 B3.1 优先级（2026-12-23）

报告：`docs/repair-reviews/ZL04_B1_B4_COMBINED_AUDIT_20261223.md`。

B1–B4 累计候选 HEAD `c43d193b634794f2388739be128c7a3ff96a2cec`，相对 B1 baseline ahead 40 / behind 0；18 files，+952/-83；最终 Run #4339 8/8 success。

审计发现：B3 payload cache 只复用 UTF-8/SHA/chunk/Base64；每次 fragment ACK continuation 仍重建全部 target-specific JSON/HMAC packet list，再选择最多 8 片发送。长消息重复构建成本仍在，#4029 不能关闭。另缺 Service-level long-message ACK-window → final chat.ack → Outbox terminal E2E；B4 Service mixed-target 新测试只覆盖 short message。

下一批优先 B3.1：评估 per-peer packet cache 与按需 8-fragment window builder，选最小内存/最低重复构建方案；补长消息 mixed-target、ACK continuation、final ACK 和 Outbox terminal 测试。并补 B1 controlled scheduler Service integration、SQL 200/201 边界，清理 `activePeers` 无用集合。B5 FileLogger 暂缓。

本轮只读审计，无代码修改；未 PR/merge/cherry-pick/install/deploy。E4/E5 与 #4029 现场闭环仍 pending。


## §12 ZL-04 B3.1 按需 Fragment Window Builder（2026-12-23）

方案评估报告：`docs/repair-reviews/ZL04_B3_1_WINDOW_BUILDER_DESIGN_EVALUATION_20261223.md`。

ZL-03 Batch C 已有方案 A（per-peer full authenticated packet cache），Run #4288 8/8；A–D 集成候选 Run #4299 8/8，PR #17 仍 Draft/not merged。A 有缓存命中与 peer isolation 证据，但首次 miss 仍构建完整 N 片，4 MiB cap 只限制 retained cache，不限制全量 builder 的临时峰值。

B3.1 推荐方案 B：复用 ZL-04 B3 PreparedMessage，只为当前 ACK bitmap 缺失窗口最多 8 片生成 JSON/HMAC；全 ACK 只构建最后一片 completion probe；初始 wildcard broadcast 只构建首 8 片；短消息路径不变。窗口构建必须在对应 endpoint markAttempt 前，Path A→B fallback 复用同一窗口 bytes 或按最新 bitmap 重建最多 8 片，原 RouteBinding/Lease/generation/dispatch gate 保持不变。

实施须另行授权，拆 B3.1-A builder/count tests、B3.1-B initial/broadcast/continuation integration、B3.1-C fallback + long-message final ACK/Outbox terminal E2E。B5 FileLogger 暂缓；#4029、E4/E5 pending。当前只完成设计评估，未改 runtime/tests。


## §13 ZL-04 B3.1-A Window Builder 已完成（2026-12-23）

报告：`docs/repair-reviews/ZL04_B3_1_A_WINDOW_BUILDER_20261223.md`。

候选 `test/zl04-target-admission-20261223` 最终 SHA `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c`。新增独立 `LanChatFragmentWindowBuilder` +203 行和 8 场景测试 +225 行。378 片首窗实际 encode 8 次；ACK bitmap skip、推进窗口、all-acked completion probe 1 片、peer HMAC isolation、wildcard 首窗、bitmap 边界、MTU 均有测试。

最终 Run #4343 / 51328019313，8/8 jobs success；Android unit tests、debug build、slim release build 均通过。#4341 Java 标识符错误、#4342 Robolectric runner 缺失已修复并如实保留历史记录。

当前只完成独立 builder，不接入 TrackingService。下一步 B3.1-B 接入 initial unicast/broadcast/ACK continuation；B3.1-C 接 Path A→B、long-message final ACK/Outbox terminal E2E。#4029 与 E4/E5 仍 pending。


## §14 ZL-04 B3.1-B Service Window 接入完成（2026-12-23）

报告：`docs/repair-reviews/ZL04_B3_1_B_SERVICE_WINDOW_INTEGRATION_20261223.md`。

候选 `test/zl04-target-admission-20261223`，最终 SHA `a3eaf687fe320969a0d95cdeb0203fb876f97acf`。Service 已接入 fixed-target unicast、wildcard broadcast first window、ACK continuation；仅构建当前 8 片对齐窗口中的 missing fragments，all-acked 只构建最后一片 completion probe。窗口构建 / bitmap progress 读取位于 `markAttempt()` 前；target-specific HMAC isolation 与原最终 dispatch gates 保留。fallback payload 改为 Window 并跳过最新 bitmap 中已 ACK 项。

4 files +197/-139。Run #4353 / 51332574683，精确 SHA，8/8 success；Python 618 tests / 1 skipped；Android unit tests、debug、slim release 全通过。Artifact 17663335149 / 850,204 bytes，未安装。迁移期 #4346–#4351 Python contract failures、#4352 Android build skip 已记录，不能把它们算作最终成功。

下一批 B3.1-C：Path A→B 实际故障注入、mixed-target outcome、ACK race、final chat.ack / Outbox terminal E2E。#4029 与 E4/E5 仍 pending；无 PR/merge/install/deploy。


## §15 ZL-04 B3.1-C Path A→Path B 与长消息可靠性闭环完成（2026-12-24）

专项报告：docs/repair-reviews/ZL04_B3_1_C_PATH_FALLBACK_LONG_MESSAGE_E2E_20261224.md。

候选分支 test/zl04-target-admission-20261223 最终 SHA dfd5f6a4bde551a13501f26799266277e4870f7a，相对 B3.1-B 基线 a3eaf687fe320969a0d95cdeb0203fb876f97acf。初始 8 片 window 与 ACK continuation 均验证 Path A 真实 send failure → Path B；continuation Path A/B datagram bytes 完全相同。mixed-target 维持 peer 独立状态与预算。

长消息 2700 bytes / 9 fragments 经 Service Outbox、真实 UDP send/receive handler、durable fragment ACK、completion probe、reassembly/SHA-256、Inbox commit、最终 ACK loss/replay、sender Outbox terminal 的 loopback E2E。另补旧 Inbox 时间戳兼容：相同 sender/message ID/body length/SHA-256 的已提交 Inbox 可在 timestamp 不同的升级场景重发 final ACK；未完成 fragment session 仍严格检查 timestamp。

最终 Run #4412 / 51405532882，精确 SHA，8/8 jobs success；Python 618 tests / 1 skipped；Android unit tests、Debug、Slim Release 均通过。Artifact 17693916372 / 852,536 bytes，仅生成未安装。失败历史与代码成本详见专项报告。

本批只证明候选 CI/loopback 证据，不等同真机网络可靠性验收。候选尚未合并；#4029 整体关闭、ZTE/Note8/Redmi E4/E5、B1 intermittent dual-Service UDP receive timeout 均 pending。未经后续授权不合并、不部署。


## §16 ZL-04 B3.1-C 晋级前审计结论（2026-12-24）

B3.1-C 候选 `dfd5f6a4bde551a13501f26799266277e4870f7a` 的 CI #4412 / 51405532882 为精确 SHA 8/8 success，批次验收成立。但当前生产分支与候选共同 merge-base 为 `6d48010604b84ab0e2e235f703e82c1efdaed69c`，候选相对生产 ahead 209 / behind 250，累计涉及 32 files；生产自 merge-base 的 34 files 均为 docs，路径无重叠。该候选晋级范围包含此前 ZL-04/ZL-05B/B1–B4/B3.1 代码，不是单独 7-file B3.1-C 补丁。

ZL-03 A–D 集成候选与 ZL-04 同 merge-base，有 16 个 changed-path 重叠；不得整体 merge PR #17 或叠加其 full per-peer packet cache。保留当前 B3.1 按需 window、B1 per-target/generation timer、B2 route-candidate policy、failure handler seam 与 Inbox replay compatibility；补 worst-case fragment envelope preflight、Service long mixed-target builder observer、TrackingService controlled scheduler integration、双 Service/独立 SQLite 长消息 E3。

当前长消息 final ACK 证据为单 Service + test ingress seam 的 E3；双 Service E3 目前只覆盖短消息。独立 OS process E4、实体设备 E5/E6、B1 intermittent dual-Service UDP timeout 根因均 pending。#4029 未关闭。

状态：`PROMOTION_BLOCKED / CROSS_WORKSTREAM_INTEGRATION_REQUIRED / DEVICE_E4_E5_PENDING / NOT_MERGED`。详见专项报告。


## §17 长期集成主线建立与首批分支收敛（2026-12-24）

建立唯一长期日常集成分支 `integration/device-finder-mainline`，当前 HEAD `31ef81a9896ed72b6485607c31e7df300be8baa2`。主线以 ZL-04 候选 `dfd5f6a4bde551a13501f26799266277e4870f7a` 为起点；生产权威分支 `feature/lan-p2p-v2-only` 保持唯一权威，不日常吸收测试分支，权威文档仍以生产分支为准。

首批选择性吸收 Rescue2 fragment diagnostics：源分支 `test/rescue2-fragment-diagnostics-20261222` @ `a9f2658d8d97df2260a9ef65907be15e0d91f212`，12 files +1,442/-18。Run #4413 首轮 1 个 mock store 未接受 diagnostic_callback 的错误，修正后 Run #4414 / 51417168227 精确 SHA 7 success / 1 Android build skipped，Python 630 tests / 1 skipped。PR #16 closed/not merged；来源分支保留。

INIT-04/Stage-0 由内部 PR #19 继续审查；ZL-03 A–D 由内部 PR #17 继续审查。均不得整体覆盖主线；ZL-04 B3.1 按需 8-fragment window 方案保持优先，ZL-03 full per-peer packet cache 不叠加。Fragment observability 分支需先审计是否引入常驻资源或额外唤醒。

当前远端 42 branches / 8 open PRs。详细快照见 `docs/REPOSITORY_BRANCH_REGISTER_2026-12-24.md`。当前没有生产 runtime merge、APK install、device deploy 或 E4/E5 完成声明。阶段性生产晋级必须另行评审并获用户明确授权。


## §18 PR #19 Outbox eligibility 与 Peer discovery 互补方案（2026-12-25）

专项评估：`docs/repair-reviews/PR19_OUTBOX_PEER_DISCOVERY_COMPLEMENT_REVIEW_20261225.md`。

- 不机械二选一：采用来源的 message-level eligibility 语义，但必须补有界分页/继续扫描；来源当前只过滤 Store 返回的 50 条候选，不能解决候选窗口外饥饿。当前主线先取最多 200 条，再处理最多 9 条，也没有该消息级过滤阶段。
- 保留主线 target-level build admission、每次 wake 最多 9 条、单一 generation-owned Outbox timer、event-driven recovery。
- 采用来源 peer miss 递增 backoff（60s→5min→15min cap）的状态策略，但不移植第二套 scheduler；reservation 防重复入队，confirmed miss 记录失败，二者分离。
- 下一阶段先完成 P19-OUTBOX-DESIGN / P19-PEER-BACKOFF-DESIGN：keyset cursor 与扫描预算、peer state owner、deadline 合并、reservation rollback/consume 语义、短/长离线恢复测试。未获授权不改 runtime/tests/workflow。
- 状态：`DESIGN_RECOMMENDED / NOT_IMPLEMENTED / NOT_CI_VERIFIED / NOT_DEVICE_VERIFIED`。


## §19 P19 Outbox 候选筛选与容量公平性（2026-12-25）

详见 `docs/repair-reviews/P19_OUTBOX_ELIGIBILITY_AND_CAPACITY_DESIGN_20261225.md`。

- 当前 200 同时是总未终态行数上限和候选读取上限；不是只读窗口。暂不引入 keyset paging。
- 集成主线应在完整最多 200 条快照上先做 message/per-target eligibility，再应用 9 条 wake cap；保持 3×3、target build admission、事务性 `markAttempt` 与 peer-scoped recovery 边界。来源 PR #19 的 50 行 cap 不足，且需优化 N+1 target 查询。
- eligibility 必须检查 target 对当前 endpoint 的 retry cooldown；仅有 fresh route 不足以证明消息此刻可发送。
- 容量是独立问题：`waiting_peers`、`retry_paused` 都占用 200 行/8 MiB；前者冻结，后者可恢复。设计活动/恢复/保留池和硬总上限，不自动淘汰未 ACK 消息，具体数值待负载测试。
- ACK fragment ingress 的 messageId lookup 不应遍历 retry candidate list；改为精确 Store lookup 的设计与测试独立跟进。
- 状态：`DESIGN_RECOMMENDED / CAPACITY_POLICY_OPEN / NOT_IMPLEMENTED / NOT_CI_VERIFIED`。


## §20 P19 Outbox 容量分池数据模型设计草案（2026-12-25）

专项设计：`docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md`。

- 首选 state-derived logical pools，不引入重复 pool_class；未知 state 必须 fail closed。
- 采用 per-pool ceilings + global hard cap；row 以 Outbox message 计，body bytes 以 UTF-8 计，DB/index overhead 单独测量。
- 配置集中、不可变快照；支持调参，降低上限不删除在途记录；容量 admission 与状态迁移必须事务化。
- 新消息 reserve 的计量/释放、恢复消息提升公平性、配置来源/热更新、终态历史 retention 均为开放设计项；不拍板数值。
- 当前只完成设计草案，无 runtime/schema/test/workflow 变化，无 CI/AVD/真机验证。


## §21 P19 容量分池设计的集成源码核查（2026-12-25）

- 六种现有 message state 已核实，可派生 ACTIVE/RECOVERY/RETAINED/TERMINAL，不需重复 pool_class。
- enqueue 的统一 global cap 检查已经在 SQLite transaction 内；per-pool cap 还必须接入状态迁移和 recovery promotion。
- ACTIVE 满载时 recovery 必须保留资格；新消息 headroom 的现有持久标记可行性仍待完整迁移审计。
- 详细证据见 `docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md` §11。
- 只读源码审计；无 runtime/schema/tests/workflow 修改，无 CI/AVD/设备验收。


## §22 P19 容量分池专项测试缺口（2026-12-25）

- 现有测试只覆盖统一 200 行、waiting_peers 占用、delivered 释放、UTF-8 bytes 和恢复 cooldown。
- 新增分池后必须覆盖 RECOVERY/RETAINED 独立 ceiling、global cap、headroom、recovery promotion 满载公平性、并发入队、动态配置、旧迁移与未知状态。
- 详细见 `docs/repair-reviews/P19_CAPACITY_POOL_DATA_MODEL_DESIGN_20261225.md` §12；本轮无测试/代码/CI/AVD 变化。


## §23 P19 Outbox retention 与容量公平性补充设计（2026-12-25）

- 7 天 TTL 必须可调；当前实现仍为编译期常量，入队时固化 deadline。配置变化是否追溯既有消息待定，建议默认只影响新消息。
- 自动终态历史清理目前缺失；手动“清理已结束记录”已经存在，应复用。TTL expiry、自动终态保留期、手动清理必须分离。
- 自动清理需要可靠终态时间戳，并复用现有 Outbox maintenance scheduler；不得新增重复 worker/timer。
- Headroom 首次 dispatch reservation 标记可从现有持久字段推导，但需迁移/部分 ACK/恢复 reset 测试。
- Recovery grant 与 ACTIVE promotion 分离；满载时持久保留资格，容量释放后经现有单一 Outbox scheduler 公平晋升；补 ACK/TTL 容量释放后的 re-plan 触发。
- 详见 Outbox 专项报告 §13–§14。只读审计与文档更新，无 runtime/schema/test/workflow/CI/AVD/设备验收。


## §24 2026-12-25 执行顺序校准：AVD 能力先行、P19 分批同步验收

- 用户确认：先恢复权威状态；优先推进 AVD/验收能力建设；随后按既有决定实施 P19 未完成项并同步专项测试；最后逐批收敛证据。
- 首批 `BATCH-AVD-01`：盘点 Unit、Service Integration、E4 Gate 0/1、真实设备覆盖；核实测试是否真实执行、skipped/ignored、PID/SQLite/Socket/Listener owner 和 artifact/tested SHA。不得重建已有 Harness。
- AVD-01 完成后，执行已授权的 `P19-NSP-02`，仅在 `integration/device-finder-mainline` 选择性接入 NetworkSnapshotProvider；保留 Service 锁、Generation 和消费者，不整文件替换 TrackingService。
- 后续按既有决策依次推进 Outbox eligibility、Peer backoff；每批实现与专项测试同步，不重开已完成的比选，不扩张容量模型。
- 最终每批须绑定精确代码/测试 SHA、所有必需 CI Jobs 终态、专项 AVD 证据、未覆盖风险与授权状态。生产同步仍需单独明确授权。
- 专项执行主记录：`docs/AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md`。


### §24.1 BATCH-AVD-01 初始覆盖盘点与 Harness 修复

- 已建立 `AVD_COVERAGE_MATRIX_20261225.md`，明确 Unit/Service/单 AVD/E4 Gate0/E4 Gate1/实机覆盖与未覆盖边界。
- 集成候选 `6eacf4d21f1a83b4ce73d6e24fe415033a63fc64` 增加进程/SQLite 身份、唯一 Listener/Registry 与 Socket 硬断言，并要求两个关键 isolation 测试在 JUnit XML 中真实通过。
- Build #4545 / Run `51644091229` 与 E4 Gate1 #59 / Run `51644091238` 尚待终态；批次仍 IN_PROGRESS。


## 24.2 PR #19 全量台账闭环后的执行顺序

- `P19-LEDGER-COMPLETE` 已完成：173/173 文件 disposition 登记；PR #19 仍 Draft，禁止把台账完成表述为 PR 全量吸收。
- BATCH-AVD-01 在 integration SHA `a5dda4174f0ca779728ca1deaf7e092f70313d0a` 通过：Build #4552 10/10、E4 Gate 1 #65 success。双 AVD 固定 Wi-Fi/API30 证据边界按 AVD Coverage Matrix 执行。
- 下一步先执行已授权 `P19-NSP-02`；之后依次推进 Outbox eligibility、Peer Discovery/Recovery、Hotspot state/registration fence、Stage-0 cross-platform process tests。
- 路径快照/实例 token/fresh route、广播端口、fragment retry、transmit order、INIT-04、build identity 等未决项按台账拆分小批次；DiagnosticBundleExporter、Rescue2 ADB 扩展和 Armbian package/preflight 暂缓。


**编号勘误（2026-12-25）：** 本节原写 Build #4553，正确编号为 **#4552**（Run ID `51685111361`）；该 run 10/10 Jobs success。


## 24.3 P19-NSP-02 完成与下一批（2026-12-25）

- `P19-NSP-02` 已完成：`TrackingService.buildNetworkSnapshot()` 接入 Provider；最新采集序列与 Generation 发布在同一锁内，只有最新完整快照推进 Generation；不完整快照不触发网络切换副作用；移除 report 的全局 IP 回填。
- 最终集成 SHA：`bdb9549ca8eeaf8ae31ef5758bc5518e352d28ba`。Build #4557 `51690329842` 10/10 Jobs success；E4 Gate 1 #69 `51690329886` success。Build #4556 `51690112082` 10/10、Gate 1 #68 `51690112028` success。
- 单测 623/623，失败 0、错误 0；Service 专项 3/3。Gate 1 #69 两端真实 adapter 均为 WIFI/wlan0，IP 与 guest wlan0 一致；双向长消息 9-fragment ACK 和 Inbox 持久化成功。
- #4553/#4554 旧 Python contract failure 已修正；#4555 topology smoke attempt 1 failure、attempt 2 success；后续 #4556/#4557 topology smoke success。失败证据保留。
- 覆盖范围仅为 API30 AVD Wi-Fi；VPN/mobile/Hotspot/STA+AP/OEM 仍是独立后续专项。无生产 runtime 修改，无 PR #19 merge。
- 下一批：`P19-OUTBOX-ELIGIBILITY`，严格按已接受的消息级 eligibility + 目标级 admission 最小方案实施。


## 24.4 执行顺序纠偏（2026-12-25；替代 §24.3 的历史下一步）

§24.3 中“下一批 P19-OUTBOX-ELIGIBILITY”是当时记录的计划，现已由更新后的权威决定替代，不再代表当前下一步。当前 P19 顺序以 `GOVERNANCE_MASTER.md` §3.114 和 `WORKSTREAM_REGISTER.md` §72 为准：

1. `P19-PEER-BACKOFF`
2. `P19-HOTSPOT-LISTENER-FENCE`
3. `P19-OUTBOX-ELIGIBILITY-ACCEPTANCE`

本路线图保留历史阶段记录，不覆盖原文；恢复时不得从 §24.3 的历史“下一批”直接启动工作。

## 24.5 P19 三项完成与验收结果（2026-12-25）

§24.4 所列顺序已全部完成：

1. `P19-PEER-BACKOFF` — integration 实施与 CI/双 AVD 验收通过（Build APK #4626；E4 Gate 1 #132）。
2. `P19-HOTSPOT-LISTENER-FENCE` — integration 实施与 CI/双 AVD 验收通过（E4 Gate 1 #133；Build APK #4630，10/10 Jobs）。
3. `P19-OUTBOX-ELIGIBILITY-ACCEPTANCE` — 现有实现只读复核通过；无 runtime 重做。

详细证据见 `repair-reviews/P19_IMPLEMENTATION_AND_ACCEPTANCE_20261225.md`。integration HEAD 为 `6866d54bf82490a9494e544d69c2b49ee6408b52`。本节只记录 integration 证据；production runtime 未修改，PR #19 未合并。真实 OEM/Hotspot/STA+AP/VPN/多网络设备验收仍须独立完成后，才可讨论 promotion。


## 24.6 六阶段顺序：阶段一复核、#4029、Rescue2、CI/AVD、真机、PR #19（2026-12-25）

执行主记录：`repair-reviews/STAGE1_CROSS_BATCH_AND_ACCEPTANCE_REVIEW_20261225.md`。

按用户确认顺序执行，不跳项、不提前关闭后续门槛：

1. **四项跨批次语义审查：** 已完成；A/B/D 为 `REVIEW_B_PASSED_WITH_LIMITATIONS`，C 为 `REVIEW_PASSED`，总体 `REVIEW_B_PASSED_WITH_LIMITATIONS`。审查对象是 integration SHA `6866d54bf82490a9494e544d69c2b49ee6408b52`。
2. **#4029 Test Escape Review：** 未关闭；P0 证据门禁继续保持。先补原始日志、稳定复现、安装 APK SHA 和消息链，再完成逃逸原因、known-bad red / corrected green 与强制 CI gate 审查。
3. **Rescue2 ValueError / 真实分片复现：** 根因仍 UNKNOWN；先取得原始 datagram/traceback/fragment metadata，再完成隔离复现及修正前后对照。
4. **CI / 双（多）AVD 综合验收复核：** #4630 integration SHA 精确匹配、10/10 Jobs success；现有双 AVD/进程隔离/长消息测试证据按矩阵登记，未覆盖网络与 OEM 场景不得外推。
5. **真机验收：** 暂未启动；待 #4029、Rescue2、CI/AVD 综合门槛满足后，按设备/拓扑/APK SHA/日志台账执行。
6. **PR #19 下一批：** POSIX server2 shutdown/port release/SQLite integrity → Windows server2 native shutdown/Peer handshake/UDP socket release → Windows UDP Listener/ICMP reset/port isolation。第一项先确认候选测试文件的准确 repo/ref/path，既有读取 404 未解决前不开始源码判断。

**授权边界：** 本节只登记执行顺序和证据状态，不授权 runtime/test/workflow 修改、PR merge、APK install、部署、CI触发或真机操作。PR #19 仍不得整包合并。

 

## 24.7 双分支与分支吸收工作校准（2026-12-26）

当前权威执行状态以 `GOVERNANCE_MASTER.md` §3.119 和 `WORKSTREAM_REGISTER.md` §76 为准；分支实时快照见 `REPOSITORY_BRANCH_REGISTER_2026-12-26.md`。

### 当前工作顺序

1. **已完成：** 第一轮分支谱系梳理、ZL-03 A/B/D 选择性吸收与 C 不吸收决策、ZL-04 起始基线确认、PR #19 173/173 文件 disposition、BATCH-AVD-01、P19-NSP-01/02、P19 Peer Backoff、P19 Hotspot Listener Fence、P19 Outbox Eligibility Acceptance。不得重复审查/开发这些已关闭批次；PR #19 整体仍仅部分吸收。
2. **当前 P0：#4029 Test Escape Review。** 按 §24.6 和专项报告补齐原始现场日志、安装 APK 精确 SHA、消息端到端时间线和稳定复现；完成逃逸原因、known-bad red / corrected green 与强制 CI gate 证据。证据未齐不得关闭 P0。
3. **随后：Rescue2 ValueError / 真实分片复现。** 获取原始 datagram、完整 traceback、fragment metadata/index/reason code；先建立 known-bad red，再做最小修正和 corrected green。根因 UNKNOWN 期间不做推测性 runtime patch。
4. **再后：CI / 双（多）AVD 综合验收矩阵复核。** 复核 N1/N2/N4/N5/N6 通过、N3 CI 11/11 的证据边界；检查实际执行/skipped、测试 SHA、artifact/XML 和覆盖差异。不得把固定 Wi-Fi/API30 证据外推为 VPN/mobile/Hotspot/STA+AP/OEM/RF 已通过。
5. **门槛满足后：阶段性真机验收。** 绑定设备、网络拓扑、APK SHA、日志和测试场景；只验证 AVD 无法替代的 OEM、真实无线、多路径和发布风险。
6. **PR #19 剩余跨平台候选：** 按 POSIX server2 shutdown/port release/SQLite integrity → Windows server2 native shutdown/Peer handshake/UDP release → Windows UDP Listener/ICMP reset/port isolation 顺序逐项审查。先确认准确 repo/ref/path，再匹配当前服务契约；每批代码与测试同步，完整 CI 后再进入下一批。
7. **WS-ARCH Python Listener：** 继续 PAUSED。12/26 审计为静态分析和设计收敛，不是故障注入/运行时复现，不授权实施。只有 Stage-0/项目门禁允许且获得相应授权后，才刷新当前 HEAD 差异并提出最小候选。

### 分支收敛规则

- 不以 603/283 commit divergence、PR Open、分支仍存在或 changed-path 数量决定吸收。
- 已吸收、部分吸收、拒绝、被替代和未知必须分别登记；不得把 unknown 自动变成 pending。
- integration 是唯一日常集成基线；production 只接收明确授权的晋级成果。
- 文档归属、当前 HEAD、测试 SHA、CI 终态、PR 状态必须分开记录。
- 本路线图是执行顺序，不构成 runtime/test/workflow 修改、PR merge、生产同步、APK install、部署或真机操作授权。


## 24.8 对话恢复后的工作成果与执行顺序校准（2026-12-26）

详细状态、证据及防重复清单见 `docs/PROJECT_RECONCILIATION_2026-12-26.md`。

1. **不重复已闭环批次：** P19、NSP-01/02、ZL-03 A/B/D、ZL-04 B1–B4/B3.1-C、BATCH-AVD-01、PR #20。
2. **当前 P0：** #4029 Test Escape Review。原始日志已存在并完成多轮分析；Android 发送侧重复预构建逃逸已确认，但现场规模 red/green、APK SHA 和逐包消息时间线仍未闭环。
3. **随后：** Rescue2 899-byte 认证失败同包对照。8 次 authentication_failed、5 次未分类 ValueError；PR #20 测试合并不等于现场根因修复，PR #21 测试候选仍未合并。
4. **再后：** CI/双 AVD 覆盖矩阵补缺，复用 N1/N2/N4/N5/N6 和 N3 已有证据；门槛满足后才开展阶段性真机验收。
5. **跨平台候选：** 先将 PR #19 173 路径逐行 currentize，再按 POSIX server2 → Windows server2 → Windows UDP Listener 逐项审查、适配、测试、完整 CI；不整体合并。
6. **保持暂停：** WS-ARCH Python Listener 仅静态审计完成，仍 PAUSED；Stage-0 未 Exit。

执行纪律：批次式修改、单一集中提交、Actions 全部 Jobs 到终态；不刷屏、不重复已完成测试、不增加 TrackingService 复杂度、不引入重复 Timer/Worker 或周期轮询。此路线图不构成 runtime/PR/生产晋级/设备操作授权。


## 24.9 短期与长期执行计划（2026-12-26）

本节为当前有效路线，覆盖此前把 #4029 放在首位的旧队列。详细责任、证据和续接入口见 docs/DEVICE_FINDER_SHORT_LONG_TERM_PLAN_2026-12-26.md 与 docs/PROJECT_RECONCILIATION_2026-12-26.md。

### 短期（当前连续工作批次）
1. **F50 文档 closeout 已完成**：Build Run 51901351299、E4 Gate 1 Run 51905571090 和 artifact 17895267391 已记录；F50 为 CI_VERIFIED / AVD_VERIFIED，不将 AVD 证据写成真机证据，也不重复跑已通过测试。
2. P0 Primary Listener：审查 F51 failure accounting、F46/F47 Thread/start-generation handoff、F07 replaceable retry scheduler 的依赖和竞态；形成最小可测试切片。F48 等待完整 PathPlan/Admission。
3. 分支收敛：从已审计候选的独有增量开始逐项 currentize、适配和验收；依赖关系与风险优先，small-first 仅为默认排序启发式。
4. F60/F61 作为独立 test-only 项目处理；PR #21 的 G-M26 未补齐且未获批准前不得吸收/合并。

### 中长期（持续迭代）
- 完成 44 分支全部独有增量的差异审计和 disposition，优先复用后继分支的完整继承关系，避免重复分析历史代码。
- 稳定 integration 主线的 feature-slice 集成与双 AVD 日常验收；每个批次完整 CI 到终态、AVD 验收和证据归档。
- 按依赖推进 Cross-Platform/Stage-0：U28/U39 endpoint authority、Python recovery 生命周期、proxy/shared DB、长分片、Rescue2 reverse send、三服务 graceful shutdown。
- 完成 Build Identity、Header Tool、ADB batch、Diagnostic Bundle 等独立安全/运维工作线的安全前置条件后再决定吸收。
- 保留真实设备专项验收，覆盖 OEM、热点/STA+AP、VPN、多路径、Doze、屏幕关闭及复杂无线环境。

### 批次门禁
每个功能切片依次记录：差异审计 → 依赖/设计 → 明确授权 → 实现 → 单元/集成测试 → 全部 CI Jobs 终态 → 双 AVD → 必要时真机 → 文档 closeout。任一阶段失败或证据不足，不推进到下一阶段。一个完整批次集中提交；避免零散提交造成 CI 重复消耗。路线图本身不自动授权 runtime、PR merge 或生产晋级。


## 24.10 P0 Listener 生命周期增量 currentization（2026-12-26）

P0 Primary Listener 分支已完成 F49/F50 的相应收敛；当前 Integration 对照仍显示 F51 failure accounting、F07 replaceable retry、F46 Thread.start recovery、F47 pre-start generation handoff 有独有增量。初步代码证据显示 Integration 的 finally 在 revoke 后检查 stop flag，可能抑制真实 failureCount；P0 通过 pre-cleanup snapshot 修正。P0 还有 12 项 Python 静态契约检查，但缺少关键并发路径的确定性 Java 运行时测试。

**当前处置：REVIEWED / ADAPTATION_REQUIRED。** 先补动态竞态测试与 F50 exact-owner MulticastLock 适配审查，再决定最小 feature slice。不得 cherry-pick 整个 P0 分支或覆盖 TrackingService；不得在缺少对应授权时修改 runtime。专题证据见 docs/repair-reviews/P0_PRIMARY_LISTENER_F51_F46_F47_F07_CURRENTIZATION_20261226.md。

## 2026-12-26 milestone status update

The narrow primary-listener test-seam scaffold is now CI/dual-AVD verified (Build Run `51908033563`, E4 Gate 1 Run `51907829261`). Android unit reports confirm 663/663 tests passing, including the four new seam tests. This does not close F51/F46/F47/F07. The next planned step remains behavior-level deterministic lifecycle coverage and an explicit decision on the minimum runtime adaptation needed; no runtime fix is implied by the passing seam scaffold. Detailed evidence is in the integration branch currentization record.


## 24.11 F60/F61/F62 Integration-only closeout and next branch-convergence gate (2026-12-26)

The Integration line has now closed three bounded batches while Production runtime remains unchanged:

1. **F60:** Store persistence-race timestamp assertion strengthened; test-only, Build #4666 success on `1a05bd5a`.
2. **F61:** isolated G-M26 proof passed on `51cc8466`: distinct invalid message ID receives no UDP response and creates no Inbox row; subsequent valid fragment is ACKed and stored. PR #21 remains OPEN/unmerged pending its own proof and separate approval.
3. **F62:** peer route admission no longer discards a current Peer×Path route when the one-row-per-peer SQLite compatibility marker loses a CAS race. Current ingress and exact Registry binding still gate waiter release; the marker gates only peer-wide cache promotion. Build #4671 10/10 success on `e45bb4f7`; Android 697 tests, Python 644 tests, API30 process/SQLite and dual-AVD UDP pass. E4 Gate 1 #155 rerun attempt 2 passed.

F62 is a selective extraction from the later B→C→D multipath lineage, not a branch merge. Its four-file delta is +212/-19; no new product thread, timer, polling, scan, listener/socket, multicast-lock or idle-network behavior. No idle-power measurement was made.

**Next:** refresh the remaining candidate queue by Git ancestry, select one independent dependency-closed slice, and keep PR #21 isolated until separately approved. Production remains a governance/authority branch; no runtime promotion is implied by Integration CI success.


## 24.12 F63 Integration-only convergence closeout and next gate (2026-12-26)

F63 closed on Integration final tested SHA `6ee1609e80f6442f99662c5cbf9f6e86df29ac71` (Build #4683 10/10 success; E4 Gate 1 #162 success). The fix suppresses a failed exact Peer×Path route for outbound dispatch without deleting the authenticated binding used by reverse ACK ingress. The single-listener cached endpoint fallback cannot bypass the suppression; partial fragment dispatch retains ACK authority; fresh peer.ack clears suppression. No branch-wide candidate merge.

Evidence: Android 703 pass, Python 646 pass/1 skip, Debug/Release build, API30 process/SQLite, dual-AVD direct UDP; E4 natural discovery, long-message Inbox commits, fragment restart recovery, and ACK after lease revoke all pass. Cost +386/-13 across 11 files (runtime +102/-9; tests/contracts +284/-4). No new product thread/timer/polling/scan/listener/socket/multicast lock or periodic network activity; no idle-power measurement.

**Next:** continue ancestry-first selective convergence on Integration. Keep PR #21 isolated until separately approved. Production remains the authority/governance branch; no runtime promotion is implied by Integration CI success.


## 24.13 F65 Integration closeout and INIT-04 Core startup readiness gate — 2026-12-26

F65 is closed with evidence on Integration only: tested SHA `b7edfa6a009db60182589364add7c4ff00b05dfb`, Build #4698 / Run `51955451274`, 10/10 Jobs success, Android 705 tests with zero failures/errors/skips, API30 process/SQLite isolation and dual-AVD direct UDP passed. E4 Gate 1 #167 also passed on the last runtime SHA. The slice adds separate persisted LAN Listener ingress readiness; it does not mark Core startup readiness, Production promotion, or device/OEM verification complete.

F66 Core startup readiness was explicitly authorized on 2026-12-26 and is now being adapted on isolated Integration-derived branch `fix/f66-core-startup-readiness-20261226` (PR #22, open/unmerged). The implementation addresses foreground-first preference access, finite event-driven retry (maximum two attempts per Service instance), persisted stage/outcome/failure/instance/attempt state, process-wide owner/write serialization, Core/LAN readiness independence, and selfHeal coalescing. It reuses the existing one-shot startupThread and adds no second worker, scheduler, timer, polling loop or scan. Exact-head Build APK CI and E4 Gate 1 dual-AVD validation are still pending; F66 is not closed and no Production promotion is authorized.

Production runtime remains unchanged. Integration CI is not a Production promotion gate; Production promotion requires its own explicit approval and acceptance.


## 24.14 L3-B01 审计报告归档与后续工程队列（2026-12-30）

L3-B01 的有界架构审查阶段已完成报告归档，状态为 `REVIEW_PHASE_CLOSED_WITH_LIMITATIONS`。详细证据、E1–E5、九场景矩阵、资源成本和未闭合项见独立审计报告：

- [L3-B01-FINAL-CLOSEOUT-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/L3-B01-FINAL-CLOSEOUT-20261230.md)
- 生产权威状态摘要：`docs/GOVERNANCE_MASTER.md` §3.72
- 工作线登记：`docs/WORKSTREAM_REGISTER.md` §1321

### 保留的工程/验收任务

1. **R1 — ACK Receipt 权限边界（已证实问题，OPEN）：** 迟到且已准入的 Receipt 除消息级 ACK 持久化外，还会改变 Peer 级探测/退避/Reservation 状态。需要隔离消息持久化与当前 Peer/Path 状态更新，并增加 retired Listener 回归。
2. **R2 — Fingerprint/Snapshot 时序（竞态未证实，OPEN）：** 增加确定性并发 barrier 测试，覆盖 Fingerprint Guard、Snapshot publish、Listener bind/restart 与 send eligibility；不得用轮询规避。
3. **R3 — Discovery 资源成本（OPEN）：** 活跃 Discovery 有 15 秒 Beacon 与 1 秒接收 timeout 唤醒；先建立 wakeup/traffic 代理测量，再评估资源生命周期或调度优化。没有测量前不宣称近零能耗。
4. **R4 — OEM/物理网络验收（OPEN）：** STA/AP、VPN、漫游、AP-only、多接口与真实 Path A→B 场景需绑定安装 APK SHA、拓扑、Listener/Lease/Route、ACK 和消息结果。

### 后续工作顺序与门禁

- 按此前用户确认的顺序，L3-B01 报告归档后，下一工作线进入 **Code-Cost closeout**；先做成本、重复实现、兼容层和删除风险审计，再决定是否形成候选清理批次。
- Code-Cost 审计不自动授权删除代码、修改 runtime/tests/workflow/schema/build、触发 CI、合并 PR、部署或设备操作。
- 生产权威分支继续作为治理与生产状态基线；Integration 继续承载日常集成/候选开发。未经明确批准不得把 Integration 代码同步到生产。
- 本节只登记审计顺序与残余任务，不覆盖其他已登记的 P0/Stage-0 门禁，也不把 L3-B01 的审查阶段结案写成整个项目架构冻结或 Stage-0 Exit。


## 24.15 Code-Cost-01 成本审计结论与后续门禁（2026-12-30）

Code-Cost-01 已完成有界只读审计，状态为 `BOUNDED_REVIEW_CLOSED_NO_CODE_CHANGE`。报告：[CODE-COST-01-CLOSEOUT-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/CODE-COST-01-CLOSEOUT-20261230.md)。基线为 Integration `760615d1740aa4e4aa2b47c68bb42bc2ed28789b`，与 L3-B01 同一源码快照。

### 处置结论
1. **核心 Path 架构保留：** Snapshot、PathSet、Validator、Identity、Version、Generation Registry、Lifecycle、Resource Owner 的职责边界不同；不为减少文件数而合并。
2. **旧单路径 Selector 链列为清理候选：** 先完成全调用方、反射、构建入口盘点；不得误删仍在使用的 Wi-Fi 选择器、失败分类器及 Snapshot/Lifecycle 主链。
3. **Transfer PathSet 薄包装列为清理候选：** 先迁移包装测试到公共 PathSet 并检查外部/反射引用，再决定删除。
4. **IPv4 算法统一列为重构候选：** 先补 /31-/32、无效前缀、广播准入及 CIDR overlap 边界测试，保留 Android Path 可无 directed broadcast、local-interface candidate 必须有 broadcast 的语义差异。
5. **Discovery/TCP/Pairing 资源成本列为测量项：** 每 Path 资源和线程可能叠加；Discovery 1 秒 receive timeout / 15 秒 Beacon；TCP/Pairing core workers 可能保留到 Owner 关闭。没有 wakeup/CPU/电量测量，不作近零能耗声明。
6. **旧兼容构造器保留待盘点：** 不在本批删除。

### 下一批门禁
- 完成 whole-scope caller/reflection/build inventory；
- 设计并补齐 IPv4 contract tests；
- 再形成一个依赖闭合、范围最小的清理/重构候选批次；
- 实现需要另行授权，且必须完成 exact-SHA CI；
- 能耗优化先测量，不用增加轮询或第二套 scheduler 作为替代。

本次只读审计与文档归档；没有改 runtime/tests/workflow/build/schema，没有触发 CI、合并 PR、部署、安装 APK 或操作设备。生产 runtime 继续冻结。


## 24.16 Code-Cost-02 调用方盘点与测试迁移顺序（2026-12-30）

Code-Cost-02 已完成有界只读调用方盘点，报告：[CODE-COST-02-CALLER-INVENTORY-20261230.md](https://github.com/shua00/device-finder-audit-evidence/blob/main/CODE-COST-02-CALLER-INVENTORY-20261230.md)。基线为 Integration HEAD `760615d1740aa4e4aa2b47c68bb42bc2ed28789b` / Tree `8adb341a7e8c5ef86ff037e01cf13409f797a1a9`；扫描范围为 248 个 Java/Kotlin 文件和 18 个 build/workflow/Manifest 配置文件。

### 盘点结论

1. **旧 Selector 链暂不能删除：** API23+ compatibility test 通过反射引用旧 TrackingService helper。先迁移测试，再完成全 source/test/build/reflection inventory。SenderWorker.NetworkProvider 的同名接口方法是独立契约。
2. **PathSet wrapper 可列候选：** 生产范围未发现消费者；12 个 wrapper tests 与共享 snapshot assertion 先迁移到 LanPathSet，保留行为覆盖，再重查调用方。
3. **兼容构造器分开处置：** 测试使用的 Discovery/TCP/Pairing 构造方式暂留；生产完整 Path/Owner/per-peer secret provider 路径必须保留；外部消费者未完全确定。
4. **IPv4 统一先补合同测试：** /1,/10,/20,/24,/30 广播，/31,/32 无广播，/0,/33 非法，CIDR overlap、非八位对齐和 unsigned-octet 边界；保留 Android Path 与 local candidate 的不同准入语义。

### 建议执行顺序（不构成实施授权）

- 独立批次 A：迁移 PathSet wrapper tests，验证后再评估删除 wrapper。
- 独立批次 B：迁移 API compatibility reflection test，重做全引用盘点后再评估旧 Selector 删除。
- 独立批次 C：补 IPv4 contract tests，再独立统一算法。
- 构造器清理不与以上批次捆绑，需独立决策。

所有实现批次仍需明确授权和 exact-SHA CI。此次不修改代码、测试或构建配置，不触发 CI。感知/能耗方面不增加扫描、轮询、定时器或资源；没有功耗实测，不作 near-zero energy 声明。生产 runtime 继续冻结。
