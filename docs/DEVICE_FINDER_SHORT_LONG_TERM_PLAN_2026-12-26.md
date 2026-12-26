# Device Finder 短期与长期执行计划

- 日期：2026-12-26
- 权威仓库/分支：shua00/rebackmyphone3 / feature/lan-p2p-v2-only
- 日常集成分支：integration/device-finder-mainline
- 本文件是计划入口；全局当前状态以 docs/GOVERNANCE_MASTER.md 为准，工作线状态以 docs/WORKSTREAM_REGISTER.md 为准，执行顺序以 docs/PROJECT_ROADMAP.md 为准。

## 一、当前基线

- F50 已达到 CI_VERIFIED / AVD_VERIFIED：Build Run 51901351299 成功，runtime baseline 43938e777c6c56c414f623357f9ff163e307243c；E4 Gate 1 Run 51905571090 成功，Integration HEAD 9c36de33b75b7caafd31d68b324ea22406a79f4c，唯一 Job 160478760357 success。
- E4 artifact：17895267391，236845 bytes，SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f。
- Receiver ROLE_READY 精确 owner 锁断言通过；自然发现、2700 字符消息、接收重启后分片恢复、Inbox/ACK 持久化、N1 Wi-Fi loss/recovery、N2 callback burst 通过。Sender 不承担 Primary Listener 锁，held=false 为预期。
- 尚无 F50 真机/OEM/Doze/屏幕关闭验收结论；Stage-0 未 Exit；WS-ARCH PAUSED。
- 用户已明确：#4029 不再是当前首要工作；主线重点是稳步、有序完成分支独有功能增量审查与选择性吸收。

## 二、短期计划（下一批次）

### S0 — F50 文档 closeout（已完成）
- 精确 SHA、Run、Job、artifact、关键日志和证据边界已同步到累计审计台账、续接文档、工作流登记和权威治理文档。
- 验收：证据可从 GitHub Actions 和 artifact 追溯；状态为 CI_VERIFIED / AVD_VERIFIED；不宣称真机或生产发布完成。
- 禁止：重复运行已通过测试；把 Sender 的 held=false 误记为失败；生产同步/安装/部署。

### S1 — P0 Primary Listener 后续切片审查
- 先审 F51 failure accounting：stop intent 快照、Owner/Lease/Generation identity、迟到 finally、replacement failure budget。
- 同步核实 F46 Thread.start failure recovery、F47 pre-start generation handoff、F07 单一可替换 retry scheduler 的依赖，避免重复 timer/worker。
- 每个切片形成当前 Integration 基线差异、最小接口、竞态测试矩阵、资源/能耗影响、回归矩阵和授权需求。
- F48 依赖完整 PathPlan/Primary Admission，后置；不得从 incomplete/pathless plan 启动 Listener。
- 未经对应切片明确授权，不开始 runtime 修改。

### S2 — 已审计分支功能收敛
- 以 44 分支谱系和六组独有增量专题审计为输入；只分析后继分支相对当前主线的增量，不重做已继承的历史审计。
- 每个 feature slice 记录：来源分支/commit、merge-base、当前主线状态、依赖、差异文件、测试缺口、风险、建议处置。
- 依赖/风险优先于机械规模；默认先做独立、低耦合、可验证切片，但不得把 small-first 变成硬规则。
- 不整分支 merge，不 cherry-pick 大段历史，不覆盖整个 TrackingService。

### S3 — 独立 test-only 候选
- F60 Store race test 与 F61 PR #21 899-byte fragment regression 分开处理。
- F61 必须先补 G-M26：invalid packet 使用唯一 message_id，断言不发 ACK、不产生 Inbox row，随后合法包仍成功。
- PR #21 未获独立批准前不吸收、不合并；test-only 工作不得与 runtime 批次捆绑。

## 三、长期计划

### L1 — 主线功能收敛
- 完成全部 44 分支独有增量审计和 disposition；更新最新 HEAD/compare 快照。
- 以 integration/device-finder-mainline 为唯一日常集成主线，按 feature slice 稳定吸收；生产分支只接收经用户明确授权的晋级成果。
- 对每个已吸收切片保留设计、测试、CI、双 AVD 和必要设备证据，明确 ABSORB/PARTIAL/SUPERSEDED/REJECT/DEFER/NO_DELTA。

### L2 — Stage-0 / Cross-Platform
- 先完成 U28 atomic Peer/Path/Lease snapshot 与 U39 observation provenance/endpoint authority。
- 再推进 Python recovery worker 的 deadline/event lifecycle、Stop Event、service/port/DB isolation。
- 最后组合 proxy/shared DB、长分片、Rescue2 reverse send、三服务 graceful shutdown。
- Stage-0 未达到退出门槛前不得解冻 WS-ARCH 实施；当前 WS-ARCH PAUSED。

### L3 — 验收体系
- CI 自动化 + 双 AVD 日常集成验收为主；真实设备保留给 OEM、硬件、无线环境、多路径、Doze/屏幕关闭及发布风险。
- 逐步增强双 AVD 对网络切换、回调突发、Listener/Lease、进程重启、分片恢复和 ACK 持久化的覆盖。
- 所有 required CI Jobs 必须到 terminal；CI not finished = batch not finished。

### L4 — 安全与运维
- Build Identity：dependency closure、symlink integrity。
- Header Tool：backup-root symlink escape、批量写入 rollback。
- ADB batch：token host validation、下载/ZIP 解压资源上限。
- Diagnostic Bundle：脱敏、容量、用户 consent、失败隔离和内存边界。
- 未解决前不吸收相关风险实现。

## 四、问题线优先级
- #4029 Test Escape Review 与 Rescue2 auth/ValueError 保留独立问题线；按最新现场/CI 证据继续，但不再作为分支功能收敛主线的首要前置阻塞项。
- 不得弱化认证、改变分片尺寸或以猜测替代同包证据。
- PR #20 已合并，不重复；PR #21 仍 test-only/open，独立审批。

## 五、批次闭环和更新纪律
每批依次完成：差异审计 → 依赖/设计 → 明确授权 → 实现 → 单元/集成测试 → 全部 CI Jobs 终态 → 双 AVD → 必要时真机 → 文档 closeout。

每个重要状态变化同步：GOVERNANCE_MASTER、WORKSTREAM_REGISTER、PROJECT_ROADMAP、专题台账、续接文档。记录日期、branch、HEAD/代码 SHA、Run ID、artifact、测试结论、证据边界、残余风险和唯一下一步。文档更新前重读最新 HEAD/Blob SHA；冲突即停止并重新核实，不覆盖、不强推。

## 六、明确不授权事项
本计划及其文档提交不构成 runtime/test/workflow 实现授权、PR merge、生产同步、APK 安装、部署或真实设备操作授权。每个高风险/运行时切片仍需在对应范围内取得明确授权。


## P0 lifecycle currentization status (2026-12-26)

Read-only comparison has identified unique candidate deltas F51/F46/F47/F07 that are not yet safely absorbed. Integration currently checks stopRequested after cleanup revokes the Instance, retains anonymous retry callbacks, and does not complete every Thread.start/pre-start generation handoff path. P0 has static source contracts but no inspected deterministic Java tests for these lifecycle races. Status: REVIEWED / ADAPTATION_REQUIRED. Require dynamic race tests and F50 exact-owner MulticastLock adaptation before implementation. No runtime authorization is implied.

## 2026-12-26 reconciliation update

The first authorized Primary Listener test-seam scaffold is complete at the CI/dual-AVD level: Build Run `51908033563` passed 10/10 jobs; 663 Android unit tests passed with zero failures/errors/skips; E4 Gate 1 Run `51907829261` passed, including ROLE_READY/durable ACK, Wi-Fi recovery and callback-burst phases. The app-source change exists only on `integration/device-finder-mainline`; this production branch has received documentation currentization only.

F51/F46/F47/F07 remain unresolved as runtime race/recovery work. Four seam tests validate delegation/injection only and must not be used as evidence that the race defects are fixed. The next work item is to design behavior-level deterministic tests, determine which minimal seams are needed, and obtain explicit authorization before any runtime behavior change.


## 2026-12-26 branch-convergence update — F65 and INIT-04 Core audit

- F51/F07/F46/F47 and the related Primary Listener lifecycle slices are already closed on Integration; F65 has now closed the separate LAN ingress readiness slice. Do not reopen these completed batches without new evidence.
- F65 exact tested SHA: `b7edfa6a009db60182589364add7c4ff00b05dfb`; Build #4698 / Run `51955451274`, 10/10 Jobs success; Android 705 tests / zero failures, errors and skips; E4 Gate 1 #167 passed on runtime SHA `c053fa7dd434ec3d75ff34ebe16e531e031db916`.
- Current next item is the read-only reviewed INIT-04 Core startup readiness increment. Status: `READ_ONLY_REVIEWED / ADAPTATION_REQUIRED`. It is not yet authorized for runtime implementation because it introduces persistent Core state and retry semantics. The candidate's foreground ordering, unbounded-per-wake retry behavior, missing SharedPreferences assertions, possible stale-writer race and lack of full-worker Core READY with LAN unavailable must be addressed first.
- If separately approved, reuse the current one-shot startupThread, keep Core READY independent of F65 LAN READY, put preference access after foreground promotion, define finite event-driven retry semantics, serialize Service-owner handoff and persistence, and add real worker/persistence/concurrency tests. No second worker, scheduler, timer, polling or scan.
- Production HEAD `441f4edb8390b8ad83a3cf32fb1a35ec123c9e69` remains unchanged. Integration evidence is not Production promotion or device verification. Full audit: `docs/repair-reviews/DEVICE_FINDER_INIT04_CORE_STARTUP_READINESS_AUDIT_20261226.md` on Integration.


## F66 status override — 2026-12-26

The user has explicitly authorized F66. Implementation is in progress on isolated Integration-derived branch `fix/f66-core-startup-readiness-20261226`, PR #22 open/unmerged. The current code/test checkpoint is `b65e0823d06025a1ca866a0769cd9f75849dce3d`; runtime delta +198/-3 and new tests +263. F66 uses the existing one-shot startup worker, Core/LAN readiness separation, foreground-first preference access, process-wide owner/write fencing, two attempts maximum per Service instance, and existing-wake-only retry/selfHeal coalescing. Exact-head Build APK and E4 Gate 1 remain pending; no closeout or Production promotion yet. Detailed review is on Integration in `DEVICE_FINDER_INIT04_CORE_STARTUP_READINESS_AUDIT_20261226.md`.
