# Device Finder 项目长期规划与阶段路线图（历史副本）

> **历史规划副本提示（2026-12-26）：** 本文件内容截至 2026-12-19，仅作历史规划与阶段背景留存，不是当前执行计划。当前路线以生产权威分支 `feature/lan-p2p-v2-only` 的 `docs/PROJECT_ROADMAP.md` 为准；全局状态以该分支 `docs/GOVERNANCE_MASTER.md` 为准。集成分支不维护竞争性的全局路线图。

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

**进度更新（2026-12-28）：** Integration 的 BC-08A 三服务独立进程 E2E 批次已完成：tested SHA `c99073386871df699a4719b9c3d0ebe5dc0a5c46`，Run [#4882](https://github.com/shua00/rebackmyphone3/actions/runs/52235702555) success（18 个适用 Jobs success，Android Build 因无 Android 变更跳过）。Windows/Ubuntu 覆盖真实独立进程、Rescue2 生产发送入口、378/517 分片、固定接收者/离线目标、发送端/接收端重启、跨服务 ACK 身份隔离。此结果只关闭 BC-08A 对应 Integration 子项；DB topology/scope 更广矩阵、challenge/endpoint 负向矩阵、短消息边界、BC-08B shutdown/port release、Armbian systemd 与真实设备/现场仍未关闭，R2/Stage-0 不得标为完成。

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

### R7 — 长期资产维护与跨会话连续性
目标：所有决策、计划、证据、测试、审计和运行材料可跨会话恢复。
交付：工作线登记册、handoff、接续提示词、工程资产登记、文档完整性检查。
退出条件：无聊天上下文的新会话可仅凭权威文档恢复当前工作；关键状态无冲突副本；资产有来源、版本和使用说明。

## 4. 里程碑变更控制
每阶段拆为小批次，记录目标、前置条件、输入基线、变更范围、步骤、测试计划、通过标准、回退策略、授权需求、证据归档和残余风险。用户改变目标或优先级时，更新路线图、工作线登记册、总控和治理事件。

## 5. 当前规划边界（2026-12-19）
- #4029 现场调查优先；等待原始设备及对端/服务端日志。
- 第三方审计复核和 PAUSE-007 保留，后续恢复。
- BC-08A Integration 三服务独立进程 E2E 已于 2026-12-28 完成（Run #4882）；R2 全部退出条件仍未满足，BC-08B 与其余 Stage-0 门槛继续开放。
- R1-R7 是规划，不表示已启动或完成。
- 未获授权不修改 runtime、测试、workflow、schema、build/deployment，不合并、不安装 APK、不部署/重启 Armbian、不执行真机测试。


### 2026-12-28 BC-08A 进度补记
- Integration BC-08A 已通过完整适用 CI；精确证据与剩余边界见 `GOVERNANCE_MASTER.md §3.70` 和 `WORKSTREAM_REGISTER.md §1348`。
- 下一批为 BC-08B graceful shutdown/HTTP drain/DB close/port release；不得将 BC-08A 通过推断为 Stage-0 Exit 或 Production runtime 授权。


### 2026-12-28 BC-08B 进度补记
- Integration BC-08B 正常负载三服务 graceful shutdown 已通过 Windows/Ubuntu 专项测试及 Run #4900 全部适用 CI（21 success、Android build 条件跳过）；精确证据与范围边界见 GOVERNANCE_MASTER.md §3.71 和 WORKSTREAM_REGISTER.md §1350。
- 保留 active HTTP slow-client/straggler fault injection 为明确未覆盖项；不能据此宣称所有 handler 故障下均有硬退出上界。Stage-0/R2 不得标为 Exit，Production runtime 仍无变更授权。

### 2026-12-28 BC-08B squash 证据链校准（以本补记为准）
- 更正前一条 BC-08B 补记中将 Run #4900 当作最终验收的表述：Run #4900 是 squash 前提交 ce90801ec6375e4ae984edf3ad9964fae411fc0a 的验证；最终 squash 代码提交为 1428a856fbd61aeb020cb2d9e28a531867050a34，其 tree 与 #4900 被测 tree 完全一致。
- 最终 squash SHA 的直接验收为 Run #4901（https://github.com/shua00/rebackmyphone3/actions/runs/52259983732）：22/22 Jobs success，0 failure、0 skipped、0 active。最终 docs commit 为 9b286cb34e9e65df253b777a6faf57a1d8f9aa7c（本轮校准前 HEAD）。
- BC-08B 只关闭正常负载 graceful shutdown / worker drain / SQLite integrity / TCP+UDP port release 的已测范围。HTTP straggler、非 socket 卡死 handler 的硬超时仍未证明；DB 并发/崩溃矩阵、challenge/endpoint 负向矩阵、短消息边界、Armbian systemd、真实设备/OEM/现场及功耗仍开放。Stage-0/R2 不得标为 Exit。

### 2026-12-28 BC-09 Pass B 实时分支与 Cross-Platform 当前化补记
- 实时仓库共有 46 refs：原第二轮审计 42 个 source/candidate refs 全部仍在，新增两个 AVD 候选 refs；Production 与 Integration 为两个控制 refs。BC-09 需要按 44 个候选 refs 更新最终处置，不能沿用历史 44 total / 42 source 的计数。
- PR #19 仍 Draft/Open/Unmerged；head `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`，base 仍为 `9b286cb34e9e65df253b777a6faf57a1d8f9aa7c`，当前 Integration `5111d6126bba59d6c632ad57b06bdc622474cbf8`；compare 1407 ahead / 1293 behind / 173 paths。U28/U39/Python Worker/BC-08 E2E+shutdown 已由 Integration 后续批次关闭，不再从 PR #19 重吸收。
- 新增 AVD 分支处置：PR #23 已 merged（merge SHA `061400695ee9d9a58b36532c1deb2aad30d1abf4`），双 Guest Ethernet/UDP 的 3 个文件 Blob 与当前 Integration 一致；`integration/avd-tv-ethernet-gates-20261228` 为已吸收后的历史分支。`experiment/avd-tv-single-guest-20261228` 保留 standalone single-Guest workflow/test；其此前未进入 instrumentation 的尝试属环境前置失败，明确 DEFER，不算 Android 断言失败，也未吸收。
- PR #19 剩余重点为旧 `TrackingServiceCrossCallbackReconciliationTest` 16 个断言与当前 `LanNetworkEventFilter` / coalesced maintenance 实现的逐项映射。发现 maintenance submit rejection 与 callback filter 已更新状态之间存在待验证的恢复竞态；目前列为 `PARTIAL / TARGETED_REGRESSION_REQUIRED`，不是已证实 bug。
- 本阶段仅文档/只读审计；Stage-0/R2 仍 NOT EXIT；Production runtime 与 Production docs 未改。

### 2026-12-28 PR #19 source-test assertion mapping update
- 已完成 `TrackingServiceCrossCallbackReconciliationTest` 16 个 source test methods 的第一轮逐项映射。当前 Integration 对 IPv6-only filter 与 incomplete snapshot retention 有直接等价覆盖；callback burst、VPN/STA membership、listener retry budget等有部分替代覆盖；maintenance executor rejection/replay recovery 与 Chat/Transfer 同代发布仍缺直接等价证据。
- 发现队列拒绝后依赖后续 callback、而 NetworkEventFilter 已更新缓存可能造成重复回调被抑制的待验证交错；尚未复现，不认定为已证实 bug。下一步只做真实 callback→filter→maintenance seam 的 bounded regression 设计/验证，暂不改 runtime。

### 2026-12-28 BC-09 Pass B — P0 Primary 分支当前化
- P0 分支 12 项静态 admission/lifecycle assertions 已由 BC-03 关闭；Admission Policy 与 Transfer Path Set 代码/测试 Blob 已与当前 Integration 完全一致。旧 TrackingService 不吸收。
- P0 Python source test 文件在 317 个方法中有 10 个当前 Integration 不同名；其中多项已被更强 route/lease/worker/observation tests 替代，但 P0-1 endpoint overwrite、P0-2 health during listener backoff、P0-3 send during backoff、P0-4 old dispatcher persistence after rebind 仍需精确行为映射。P0 branch HEAD 没有可核实的 Actions run，不把 source tests 当作通过证据。
- Branch disposition 暂为 `SELECTIVE_FEATURES_REMAIN`；只对证据确认的独立缺口另立小批次，不合并整条旧分支。

### 2026-12-28 P0-1..P0-4 listener/backoff semantics current化
- 当前代码仍保留旧 socket 到 5s/10s interruptible retry wait 结束：server2 health 在此期间仍 ready，chat/rescue2/server2 发送入口仍可读取该 socket；已进入 handler 的 dispatcher 任务可继续完成 durable persistence，旧 socket ACK 可能失败。上述均是当前代码路径，不是已验证的测试结果。
- P0-1 源测试是旧 bug reproducer（期望旧 Message task 覆盖较新 HELLO）；U39 已加入 observation watermark 拒绝旧序列，回归测试必须反转期望。四个 P0 场景都缺少当前 Integration 的直接真实进程测试，建议单独测试批次；尚未开始，等待明确授权。

### 2026-12-28 BC-09 Pass B — P0 targeted regression evidence

- P0-1..P0-4 are now directly exercised by `tests/test_p0_primary_ingress_e2e.py` against independent service processes on Windows and Ubuntu. All four tests passed on both operating systems.
- Exact code SHA `72950235bda22dd49230ad65a57f70a90c1b2104`; Actions Run #4919 / ID `52272724102`: 23/23 applicable jobs success; Android Build skipped by path filter; no failures. Full Python validation passed.
- The four P0 behavior slices are closed for current Integration evidence. P0 branch remains selective-only pending remaining assertion mapping; PR #19 callback reconciliation remains a separate unresolved Pass B item. No branch merge or runtime cherry-pick.
- Test-only change: no runtime energy/sensing behavior changed. No power measurements. Stage-0/R2 remains IN_PROGRESS / NOT EXIT.


### 2026-12-28 BC-09 Pass B — Cross-Callback reconciliation recovery complete

- The suspected Path Set queue-rejection/filter interleaving has been addressed on Integration. Default Network and Wi-Fi callbacks now share a coordinator with dirty-state retention, finite rejection retries, new-event wake-up, one follow-up during active refresh, and destroy cancellation.
- Exact tested SHA: e0747dc656aab6b80551bcf066997adc854d90c1. Two code commits total: implementation ec6d913c76cc256f22ffa9a9094c79472bb1ca1c plus one consolidated correction e0747dc656aab6b80551bcf066997adc854d90c1.
- Build APK Run #4921 / ID 52276423715: 24/24 Jobs success; Python 715 tests / 3 skipped / 0 failures; Android testDebugUnitTest, Debug APK and Slim Release APK succeeded. E4 Gate 1 Run #213 / ID 52276423700: 1/1 success, including production UDP, natural authenticated discovery, durable long-message delivery, fragment restart recovery, lease-revocation ACK, AVD-N1 and AVD-N2.
- Remaining Pass B work: continue assertion-level work on same immutable Path Set generation across Chat/Transfer, VPN + Wi-Fi exactly-once capture, STA/AP latest topology enumeration, pre-dispatch debounce cancellation, endpoint-hint retention, manual-refresh Listener retry-budget preservation. Do not recreate the 173-path PR #19 inventory or merge PR #19 wholesale.
- Runtime energy review: existing scheduler/executor reused; event-triggered 100ms debounce and at most two 250ms one-shot retries; no idle polling, scans, new worker, socket/listener, multicast lock or wake lock. No power measurements.
- No Production, Armbian, deployment or real-device operation. Stage-0/R2 remains IN_PROGRESS / NOT EXIT.

### 2026-12-28 Integration evidence — shared Path Snapshot + dual-AVD File Transfer Gate 2

- The transport-neutral shared snapshot refactor is now followed by a dedicated dual-AVD File Transfer E2E Gate 2. Exact tested Integration SHA: `e9e795d134568829be139c51507e6a580f44068b`.
- Build APK Run #4933 / ID `52309899825`: 24/24 jobs success; Python 722 tests / 3 skipped; Android unit tests 739 / 0 skipped. E4 Gate 1 + Gate 2 Run #224 / ID `52309899928`: 1/1 success.
- Gate 2 delivered 4 MiB / 256 chunks over TCP, survived receiver process restart after 8 durable chunks, completed and verified SHA-256. File Transfer OFF released Transfer-owned resources; Chat configured only afterward and still delivered a message.
- The shared coordinator now publishes neutral Path Lifecycle before best-effort Chat projection; Chat projection cannot veto Transfer refresh. E4 roles do not configure Chat sessions before Transfer.
- Evidence and boundaries: `repair-reviews/DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md`. The E4 harness drives production Worker `run()`, not the full UI/foreground SenderService queue. No OEM/physical-radio claims.
- Next planned work is a lightweight code-cost review; this evidence does not change Stage-0/R2 exit status or authorize Production promotion.

### 2026-12-28 code-cost review — shared LAN Path Snapshot

- Read-only review completed at tested code SHA `e9e795d134568829be139c51507e6a580f44068b`. Shared snapshot batch +954/-358; Gate 2 follow-up +1164/-42; combined net +1718 lines (production source net +298; test/harness/workflow net +1420). Sharing did not reduce source LOC.
- Keep Snapshot, PathSet and Validator as distinct responsibilities. The Transfer compatibility adapter remains used by `LanTransferSenderService`; the SenderService still performs its own path enumeration and may recapture during one worker attempt. Snapshot is API 23+, so preserve API 21/22 behavior.
- No runtime changes made. The next candidate, if separately authorized, is a focused SenderService migration to one neutral snapshot per worker network-attempt boundary, with API 21/22 fallback. Detailed review: `repair-reviews/DEVICE_FINDER_SHARED_PATH_SNAPSHOT_COST_REVIEW_20261228.md`.

### 2026-12-28 — SenderService shared snapshot reuse completed

- Integration runtime change: SenderService now uses the neutral LanPathReconcileSnapshot; no longer performs independent getAllNetworks/Capabilities/LinkProperties/interface enumeration. Worker Offer and TCP-session attempts each use one immutable NetworkSnapshot for both path and Network binding.
- API21/22 compatibility is retained by not calling getActiveNetwork() below API23; unique Wi-Fi selection is allowed, multiple Wi-Fi remains ambiguous. API below21 fails closed.
- Build APK Run #52319211280: 24/24 jobs success; Python 722 tests / 3 skipped; Android unit tests 747 / 0 skipped. E4 direct dual-AVD UDP and process/SQLite passed. Gate2 Run #52316268721: 1/1 success.
- Code cost from 2bf2475 to a2d37e0: production source +82/-94 (net -12); tests/Harness/contracts +199/-15 (net +184); total +281/-109. The adapter wrapper remains for now pending full production reference audit and migration of its 12-test suite to neutral PathSet.
- E4/Gate2 enhancements remain. Multi-path snapshot preservation is unit-tested; 3-AVD is not executed. Existing Sender/Receiver/Observer platform model remains the foundation; host serial-role orchestration is future work. See repair-reviews/DEVICE_FINDER_SENDER_NETWORK_SNAPSHOT_REUSE_20261228.md.


### 2026-12-29 — Dual-AVD Gate 2 foreground SenderService queue E2E complete

- Exact tested Integration SHA: `21bdb8000a408b23d07fe4e1f9547377efcf2585`.
- Build APK Run #4943 / ID `52372796170`: 24/24 jobs success; Python 722 tests / 3 skipped; Android unit tests 747 / 0 skipped; Debug and Slim Release APKs built. Gate 1+2 Run #230 / ID `52372796484`: 1/1 success. Direct dual-AVD UDP topology smoke passed; E4 process/SQLite report 2 passed / 1 skipped.
- Gate 2 now covers production foreground SenderService enqueue/queue, not just Worker.run(): one durable active queue item, second simultaneous job rejected, foreground service active, 64 MiB TCP transfer / 256 × 256 KiB production chunks, terminal queue clear and Service stop.
- Receiver restarted after 8 durable chunks (PID 6416 → 6557), restored state, completed 256 chunks and verified final file SHA-256 against source. File Transfer OFF released Transfer-owned resources; Chat configured afterward and succeeded.
- Gate 1 retained: production Chat durable ACK, receiver restart/fragment recovery, Wi-Fi loss/recovery and callback-burst/listener boundedness all passed. Detailed evidence and artifacts are in `repair-reviews/DEVICE_FINDER_DUAL_AVD_FILE_TRANSFER_GATE2_20261228.md`.
- Gate 2 E2E duration 45.677 s. The full build and all applicable CI jobs are terminal success. No production runtime changes were required for the harness corrections.
- AVD platform value: retain reusable two-role process harness, scenario selection, diagnostics and cleanup. This is a base for a future Observer/third role, not a completed 3-AVD host orchestrator; role-to-serial mapping and Observer contract remain future work. Do not add a third Guest without a distinct scenario not coverable by two.
- Code cost from a2d37e0 to tested SHA: 5 test/harness/workflow files +207/-134 (net +73); production source delta 0. No new production polling/timers/scans/threads/sockets/listeners/locks. No power measurements or near-zero-energy claim.
- No Production changes, merge, deployment, APK installation, service restart, Armbian or physical-device operation. Stage-0/R2 remains IN_PROGRESS / NOT EXIT; WS-ARCH remains paused.
