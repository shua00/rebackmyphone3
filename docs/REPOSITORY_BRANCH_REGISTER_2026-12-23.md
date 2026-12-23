# 仓库分支与修复工作线收敛快照 — 2026-12-23

> 本文是 2026-12-23 远端只读盘点快照，取代 2026-12-19 快照作为本日期的分支盘点参考；不替代实时 GitHub 查询。SHA、PR 状态、CI tested SHA、分支保护和规则集在任何恢复/合并/归档操作前必须重新查询。本文不授权删除、归档、重置、合并、部署或安装 APK。

## 1. 审计范围与当前权威

- 仓库：`shua00/rebackmyphone3`
- 生产权威分支：`feature/lan-p2p-v2-only`
- 本次查询生产 HEAD：`320607b58ea22c2a6ceddfae7b9c7317718eb92b`
- 查询时远端分支：41 条；PR（state=all）返回 #1–#17，共17条。
- 本次没有查询测试仓库 `rebackmyphone3test` 的实时状态；本快照只覆盖生产仓库。
- 分支数不是工作线数量；历史、测试、审计、集成、生产并列存在，不能按数量推断重复实现或可删除性。
- 分支保护状态本次未重新验证；沿用旧快照中的 protected=false 只能作为历史记录，不能推断当前规则集。

## 2. 12/16 INIT-04 之后的主要工作线关系

### 2.1 Recovery / INIT-04
- Recovery 原始分支：`test/lan-p2p-log3776-recovery-20261215`，HEAD `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131`。
- INIT-04 原始分支：`test/zte-init04-ready-gate-20261216`，HEAD `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa`。
- Recovery + INIT-04 隔离整合：`test/lan-p2p-recovery-init04-integration-20261217`，HEAD `e2e72ea1e1b509f35fbc48379a6ec61fa4576908`。
- PR #12 已合并到上述隔离整合分支（2026-12-16），不是生产分支合并。PR #13 仍 Open/Draft，head 为整合分支、base 为生产分支。
- PR #10、#11 仍 Open；它们是上游候选关系，不表示生产已吸收。
- PR #13 是较大候选包。12/19 快照记录169个文件（Android runtime 44、Android/Python tests 89、Python runtime 5、docs 25、workflow 1、build/deployment 5）；此次未重新拉取 PR diff 复核该数字，故仅作为前次审计记录。不得整体合并，需按运行时代码、测试、Python/Stage-0、build/deployment、docs/evidence 分包评审。

### 2.2 第三方审计
- `audit/lan-p2p-third-party-package-20261217` 是审计材料/专用测试分支，不是 runtime successor。
- 继续保留 U-01～U-38 的来源材料、报告和专用测试；此前记录的01A报告缺失、01C首段缺失、05B1/B2全文重建问题应在审计材料交付闭环时重新核对。

### 2.3 Stage-0 测试能力
- `test/stage0-three-service-e2e-20261218` → `test/stage0-cross-platform-faults-20261218`：后者扩展跨平台进程/故障测试。
- PR #14：three-service E2E → Recovery/INIT-04 integration，Open/Draft。
- PR #15：cross-platform faults → three-service E2E，Open/Draft。
- 历史证据：#14 对应 Run #4078（10/10）；#15 对应 Run #4100（10 success、1 skipped），但 #4100 tested SHA 为 `da36a6bf371ea9db638de4d018b9bed48cb891fe`，不是当前分支 HEAD `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`。不能把旧 Run 写成当前 HEAD 的精确验证。
- Stage-0 gate 仍未 Exit；CI success 不等于 Armbian/systemd 主机重启验收。

### 2.4 12/22 诊断分支
- `test/fragment-build-observability-20261222`：Android Fragment build/CPU/WakeLock 诊断观测候选；不是修复合并包。此前记录 Run #4111 success；当前 HEAD `0acdc263e3cab423dc3a4400c909a5f868e33bf6`。本次未重新核实该 Run 的 tested SHA。
- `test/rescue2-fragment-diagnostics-20261222`：Rescue2 长分片接收/重传/组装/final ACK 诊断候选。PR #16 Open/Draft；此前记录 Run #4137 有7 success、1 build skipped。Build skipped 不得写成 Android build passed，也不证明现场部署或最终 ACK 已完成。
- 两者分别观察 Android 构建成本与 Rescue2 接收链，不应混称为同一修复，也不自动互相替代。

### 2.5 ZL-03 A–D
- A → B → C 为累积候选；D 为独立 FileLogger 候选。
- A：`test/zl03-batch-a-20261223` HEAD `bd45f12aa40428142f24af1d430aad684cda1dbb`，最终 CI #4273 / 8-of-8。
- B：`test/zl03-batch-b-20261223` HEAD `bacdec84dbf61071a044c6dcdbada4ec2dd6d220`，最终 CI #4284 / 8-of-8。
- C：`test/zl03-batch-c-20261223` HEAD `115451c1ca5c79b323ce59121bd9ffd14a7ee434`，最终 CI #4288 / 8-of-8。
- D：`test/zl03-batch-d-20261223` HEAD `41af6b6f623171ed8ae487c341f566802aff999b`，最终 CI #4298 / 8-of-8。
- A–D 集成：`integration/zl03-a-d-20261223` HEAD `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1`，CI #4299 / 8-of-8，PR #17 Open/Draft。
- 集成验收只覆盖 A–D 内部组合，不代表已与 ZL-04/ZL-05 或 Recovery/INIT-04 整合，也不代表 E4/E5、CPU、能耗或现场验收完成。

### 2.6 ZL-04 / ZL-05
- 当前候选承载分支：`test/zl04-target-admission-20261223`，HEAD `14f3dd92d99b4b6301adcab68182b6971db0b6a9`。
- 已记录 ZL-04 target admission、ZL-05A retry snapshot、ZL-05B route snapshot/target pre-encoding、ZL-05B-10/11 UDP sender/ACK/listener lifecycle、ZL-05B-12 blocking idle receive 与双 TrackingService durable UDP session。
- Run #4228 为该候选记录的最终 8/8 CI 证据。该分支没有生产 PR。
- ZL-03 与 ZL-04/ZL-05 是独立演进的工作线，不是父子候选关系。历史 compare 显示共同祖先为 `6d480106...`；ZL-03 实施基线更新至 `99b4010...`。ZL-03 A 与 ZL-04 候选的 `LanChatRetryPolicy.java`、`LanChatStore.java` blob 相同，而 `LanChatTargetBuildAdmission.java`、`TrackingService.java`、`LanP2pProtocol.java` 不同。必须进行跨工作线语义审计，不能直接按 PR 顺序合并。

## 3. PR 实时状态快照（查询时）

| PR | head → base | 状态 | 说明 |
|---|---|---|---|
| #17 | integration/zl03-a-d → production | Open / Draft | ZL-03 A–D 集成候选，未合并 |
| #16 | rescue2-fragment-diagnostics → production | Open / Draft | Rescue2 诊断候选 |
| #15 | stage0-cross-platform-faults → stage0-three-service-e2e | Open / Draft | Stage-0 跨平台扩展 |
| #14 | stage0-three-service-e2e → Recovery/INIT-04 integration | Open / Draft | Stage-0 E2E |
| #13 | Recovery/INIT-04 integration → production | Open / Draft | 大范围候选，不得整体合并 |
| #12 | INIT-04 → Recovery | Closed / Merged | 合并目标是隔离 Recovery 分支 |
| #11 | INIT-04 → Recovery | Open | INIT-04 原始 PR |
| #10 | Recovery → multipath unified repair | Open / Draft | Recovery 上游 PR |
| #9 | primary-snapshot-dispatch → primary-snapshot-base | Open | 隔离候选 PR |
| #8 | r-discovery characterization → production | Closed / unmerged | 已关闭但无 merge record |
| #7 | r-ack-receipt-race → production | Closed / Merged | 生产已合并 |
| #6 | r-ack-retry-gate-cleanup → r-ack-receipt-race | Closed / Merged | 合入隔离候选 |
| #5 | ts-reg-03 integration → production | Closed / Merged | 生产已合并 |
| #4 | ts-lc-listener-ack-gate integration → production | Closed / Merged | 生产已合并 |
| #3 | p0-ts-net-01-no-wifi-lease → production | Closed / Merged | 生产已合并 |
| #2 | ci-test-lifecycle-races → production | Closed / Merged | 生产已合并 |
| #1 | production → main | Open | 生产分支与 main 的长期 PR |

PR #8 的 closed 状态不能解读为已合并；PR #12 的 merged 目标是隔离分支。PR 状态应与 base/head 和 merge SHA 一起判断。

## 4. 41 个远端分支完整清单

以下 SHA 是本次查询到的 branch HEAD；不等于该分支已通过 CI 的 tested SHA。

| 分支 | 查询时 HEAD |
|---|---|
| `archive/rescue2-diagnostics-2026-11-27` | `f610cdbb9767fcce65657cbf178d79ff90b07d0b` |
| `audit/lan-p2p-third-party-package-20261217` | `068261cc057d0b38012531e5df53e87a7f907a23` |
| `feature/lan-p2p-v2-only` | `320607b58ea22c2a6ceddfae7b9c7317718eb92b` |
| `feature/lan-p2p-v2-only2` | `481dc2cf6f9ee31afacbb7760adaeca91b30b939` |
| `fix/ci-test-lifecycle-races-20261203` | `1244ed339ad1868095702db9e7dffc6b8c4408f6` |
| `fix/dialer-recovery-selfcheck-20261212` | `8d0cc92f41dedbae019b04809571218b535dc84c` |
| `fix/lan-p2p-vpn-path-filter` | `e37b2d71222409f017486196d1f2cbbb99448ecb` |
| `fix/p0-ts-net-01-no-wifi-lease-20261209` | `490da0825dd59d85e8a902634f93ab44e99d81cf` |
| `fix/p0-ts-net-01-primary-ingress-lease-20261203` | `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` |
| `fix/primary-snapshot-dispatch-20261210` | `a6bf44e941d8e0b01522dce484bb1927d0a96635` |
| `fix/rs-ch-minimal-packages-20261213` | `6e5284898c7672e29bb70506da78d030725d33b6` |
| `fix/source-identity-header-safety-20261213` | `6a927db839ac344a77f39b84e5241a68294ed364` |
| `integration/ts-lc-listener-ack-20261209` | `ff6fa9406c40a8c64fb422946ed971764e88e605` |
| `integration/ts-lc-listener-ack-gate-20261209` | `464c0c0846e70a294a3e127058510cdb83aa2642` |
| `integration/ts-reg-03-unregister-cleanup-20261209` | `220a6e532e6568c6e60821011316500b186c797d` |
| `integration/zl03-a-d-20261223` | `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` |
| `main` | `a0a8b5145bf79bf778c82c9c1093e1419a864a90` |
| `test/fragment-build-observability-20261222` | `0acdc263e3cab423dc3a4400c909a5f868e33bf6` |
| `test/init-b01-b12-fault-injection-20261212` | `d805cc57508b4d216bb98d0e6fc0d38cf638ecd3` |
| `test/lan-ap-path-admission-d-20261213` | `fade9842dba3277bb46b387771bac55248056375` |
| `test/lan-multipath-acceptance-b-20261213` | `631d9bddf76d2ee22242293d4a1a5dcb423f25b6` |
| `test/lan-multipath-runtime-c-20261213` | `63e4babc82f0de629366edf9c7208af6475f1404` |
| `test/lan-multipath-unified-repair-20261213` | `81404edc6b0be905a943d72bed38e48c9823b9c0` |
| `test/lan-p2p-log3776-recovery-20261215` | `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131` |
| `test/lan-p2p-recovery-init04-integration-20261217` | `e2e72ea1e1b509f35fbc48379a6ec61fa4576908` |
| `test/network-refresh-idempotency-20261212` | `ff59716293bc5061741d29bbe4f9653b1bfaff82` |
| `test/primary-snapshot-base-20261210` | `84bb5b17a482f31ac004af7833b4e6bb2554f8ce` |
| `test/r-ack-receipt-race-20261210` | `bbf019c8798ea6f18e5db797a4f2669cb29f129b` |
| `test/r-ack-retry-gate-cleanup-20261210` | `727e6cd84c7d52c7e22f1ee5bbc7fabf9b43d940` |
| `test/r-discovery-resource-characterization-20261210` | `9ad1fa201d3cc84f9fd093b0b346d1fe80ee52d7` |
| `test/rescue2-fragment-diagnostics-20261222` | `a9f2658d8d97df2260a9ef65907be15e0d91f212` |
| `test/stage0-cross-platform-faults-20261218` | `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` |
| `test/stage0-three-service-e2e-20261218` | `4ac2c6e5b750335f7d2c6c67927da5df53e23819` |
| `test/startup-ready-instance-isolation-20261212` | `6ee49c9a822b08027cff8c5cfe0e3c96a08ed456` |
| `test/trackingservice-network-snapshot-extraction-20261212` | `522961efe2b96b35705867580c7d5a2a52cbbe13` |
| `test/zl03-batch-a-20261223` | `bd45f12aa40428142f24af1d430aad684cda1dbb` |
| `test/zl03-batch-b-20261223` | `bacdec84dbf61071a044c6dcdbada4ec2dd6d220` |
| `test/zl03-batch-c-20261223` | `115451c1ca5c79b323ce59121bd9ffd14a7ee434` |
| `test/zl03-batch-d-20261223` | `41af6b6f623171ed8ae487c341f566802aff999b` |
| `test/zl04-target-admission-20261223` | `14f3dd92d99b4b6301adcab68182b6971db0b6a9` |
| `test/zte-init04-ready-gate-20261216` | `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` |

## 5. CI 证据登记规则与当前缺口

每个关键分支必须分别登记：
1. 当前 branch HEAD SHA；
2. tested SHA（Actions run 的 head_sha）；
3. Run ID/编号、event、结论、各 job 的 skipped/cancelled；
4. Artifact ID/大小（如有）；
5. tested SHA 到当前 HEAD 的差异，以及差异是否仅 docs；
6. PR head SHA/base SHA/merge 状态。

本快照可确认的重点精确证据：
- ZL-03 A #4273、B #4284、C #4288、D #4298、集成 #4299：均按前述验收卡记录为最终候选 CI 8/8。
- ZL-04/ZL-05B-12 #4228：前述验收记录称最终候选 SHA 对应 8/8。
- Stage-0 #4100：tested SHA 与当前 branch HEAD 不同，差异不能忽略；Stage-0 仍未 Exit。
- Recovery/INIT-04 #4038：前次登记的 tested SHA 为 `ccfdcbe7de570d6c971f7198fd9bf76453445810`，当前整合 HEAD 为 `e2e72ea1...`；不能仅凭分支名将旧 Run 等同当前 HEAD 验证。
- Fragment observability #4111、Rescue2 diagnostics #4137：本次未重新获取对应 run 对象的 head_sha/jobs 逐项数据；沿用历史验收记录时必须注明待精确复核。
- 对其余历史分支，本快照不宣称全部当前 HEAD 都有最新绿色 CI。

## 6. 收敛分类与处置建议（不执行删除）

| 分类 | 分支范围 | 建议 |
|---|---|---|
| 生产权威 | `feature/lan-p2p-v2-only` | 唯一生产权威 |
| 当前工作候选 | ZL-04/ZL-05、ZL-03 integration | 保留；先完成跨工作线审计 |
| 历史父候选 | multipath、Recovery、INIT-04 原始分支 | 暂保留，确认吸收关系和证据可追溯后再考虑归档 |
| 整合候选 | Recovery+INIT-04 integration | 保留；PR #13 拆包审查，不整体合并 |
| 测试资产 | Stage-0 两分支、fault injection、network refresh、startup isolation、ACK race 等 | 保留测试资产；评估是否已被更高层测试完整覆盖 |
| 诊断/观测 | Fragment observability、Rescue2 diagnostics | 保留至现场诊断问题关闭或证据迁移完成 |
| 第三方审计 | audit/lan-p2p-third-party-package | 独立保留，不并入 runtime |
| 已有生产修复候选 | fix/*、integration/ts-*、部分 test/r-* | 对照 PR #2–#9 的 merge 目标、merge SHA 和当前生产祖先关系后逐个判断；不凭名称删除 |
| 未解释分支 | feature/v2-only2、若干早期 fix/test 分支 | 标记 NEEDS_REVIEW；先检查唯一提交、PR 引用、CI/Artifact 和文档引用 |

**当前不提出删除清单。** 在逐分支检查 merge-base、独有提交、文件差异、PR/CI/artifact 引用和文档引用前，不将任何分支标记为可删除。归档与删除是不同操作；归档前仍须确认其证据已迁移且可恢复。

## 7. 本快照发现的治理缺口与下一步

1. 12/19 快照已过期；本文件记录 12/23 的41分支和17 PR 状态。
2. 工作线专题记录已较完整，但全局 branch → workstream → PR → tested SHA 关系此前没有单一入口。
3. PR #12 的 merge target 是隔离整合分支；PR #8 closed 但未 merge；PR #13/#17 仍 Draft。只记录 open/closed 会误判。
4. CI 绿色必须绑定 tested SHA，不可用当前分支名或后续 docs-only HEAD 替代。
5. ZL-03 A–D 内部集成已验收，但与 ZL-04/ZL-05 的功能重叠尚未解决。下一项技术审计应对照 TrackingService 的目标资格、route snapshot、ACK wait set、retry/deadline、fragment builder/cache、最终 attempt/lease gate 和 UDP Path A→B；逐项决定保留、替换或组合。
6. Stage-0 的 CI 与真实主机重启 Exit 必须分开管理。
7. 当前只读盘点不证明分支历史可删除或候选可生产合并。

## 8. 本次变更边界

本次分支盘点基于 GitHub 远端只读 API 和现有权威文档；未创建/删除/归档/重置分支，未修改 PR 状态，未合并候选，未安装 APK，未部署设备，未执行 Armbian 或真机测试。本文为文档快照，不是新的 runtime CI 证据。


## 9. ZL-04/ZL-05 B1 后续快照（2026-12-23）

本节是 §4 初始快照之后的增量，不覆盖历史起点。

| 项目 | 最新值 |
|---|---|
| 分支 | `test/zl04-target-admission-20261223` |
| B1 起点 | `14f3dd92d99b4b6301adcab68182b6971db0b6a9` |
| 最新 HEAD | `402375538350ebd643d01e9cee5b1c829a902f3c` |
| compare | ahead 9 / behind 0 |
| changed files | 9，+386/-44 |
| CI | Run #4308 / `51309884662`，8/8 jobs success |
| PR | 本批未创建 PR；未合并 |

B1 已完成 per-target Outbox deadline、single generation timer、per-peer 60s fallback 与真实 directed challenge cooldown、recovery event 例外、1.5s bounded continuation、pending SQL limit 200。详细报告：`docs/repair-reviews/ZL04_B1_OUTBOX_SCHEDULER_IMPLEMENTATION_20261223.md`。

Run #4308 首次 Android build 有一次双 Service UDP receive timeout；重跑失败 build job 后同一 SHA 成功。此间歇性现象作为后续 CI 观察项，不将首次失败从证据记录中删除。

本次没有生产 runtime 变化、APK 安装或设备验收。下一项为 B2 ACK route-refresh 语义；B2 完成前不进入 B3。


## §10 B2 ACK grace route-refresh 增量（2026-12-23）

| 项目 | 最新值 |
|---|---|
| 分支 | `test/zl04-target-admission-20261223` |
| B2 起点 | `402375538350ebd643d01e9cee5b1c829a902f3c` |
| 最新 HEAD | `db111737b6f1aa24dac2eb1502bea6c2aa33bfb3` |
| compare | ahead 9 / behind 0 |
| changed files | 5，+116/-21 |
| CI | Run #4317 / `51312704341`，8/8 jobs success |
| PR | 本批未创建 PR；未合并 |

B2 已把 ACK grace route refresh 拆为独立策略：route candidate 存在但 build admission 为0（retry backoff）不触发 discovery；没有 route candidate 或发生真实 UDP attempt 后缺 ACK 时允许受限 refresh；all-ACK 不刷新，空目标仍由 discovery-window 管理。完整报告：`docs/repair-reviews/ZL04_B2_ACK_GRACE_ROUTE_REFRESH_20261223.md`。

Run #4312 首轮旧契约 3 failures / 2 errors，修正后 Run #4317 精确最终 SHA 8/8 success。Run #4312 Android build 曾被连续 push 的路径检测漏过，Run #4317 已完整执行 Android unit/debug/release build。Artifact `17654032176`，843,181 bytes，SHA256 `417173e0a0a8958940f2e9c56d06434b7b24c513dbc066f7b3bff1494ab4047a`，未安装。

没有生产 runtime 变化、PR、APK 安装或设备验收。#4029 最终 ACK/Outbox 终态未闭环。B1 UDP receive timeout 继续登记为间歇性 CI 观察项。下一批 B3。


## §11 B3 fragment payload cache / protocol preflight 增量（2026-12-23）

| 项目 | 最新值 |
|---|---|
| 分支 | test/zl04-target-admission-20261223 |
| B3 base | db111737b6f1aa24dac2eb1502bea6c2aa33bfb3 |
| 最新 HEAD | e02b90751a1e1c5ae9196bbed38303411ae51c51 |
| compare | ahead 21 / behind 0 |
| changed files | 8，+383/-18 |
| CI | Run #4338 / 51315686128，8/8 jobs success |
| PR | 未创建；未合并 |

B3 增加 message-scoped immutable PreparedMessage 与 bounded lazy fragment payload cache，跨目标和 ACK window 复用 UTF-8/SHA/Base64 分片；target-specific JSON/HMAC 保持独立。Cache 4 entries / 768 KiB / 2min lazy TTL，无 timer/worker，Service teardown close。接收端既有 cache bounds（32 sessions / 2 MiB / 30min）补充了 expiry、cascade、duplicate/conflict tests。

Run #4329 两个旧契约失败，Run #4336 一个旧调用层级断言失败；更新后 Run #4338 精确 final SHA 8/8 success。Python 617/1 skipped；Windows/Ubuntu simulator、Rescue2、socket binding、Android unit/debug/release 成功。Artifact 17656255228，846,106 bytes，SHA256 c526f96eb123102be9afc1f2f9df25f2655206752a1746184c645e7911b6ca45，未安装。

一次 test file 创建遗漏 branch 参数，短暂落入 main 后立即删除，当前 main 树已确认无残留；无生产 authoritative branch runtime 变化。详见 B3 专项报告。#4029 最终 ACK/Outbox terminal state 与 E4/E5 仍 pending；下一批 B4。


## §12 B4 mixed-target / Path-A→Path-B Service integration 增量（2026-12-23）

| 项目 | 最新值 |
|---|---|
| 候选分支 | `test/zl04-target-admission-20261223` |
| B4 base | `e02b90751a1e1c5ae9196bbed38303411ae51c51` |
| 最新候选 HEAD / tested SHA | `c43d193b634794f2388739be128c7a3ff96a2cec` |
| compare | ahead 1 / behind 0 |
| changed files | 1 test file，+67/-0；生产 runtime 0 |
| CI | Run #4339 / `51317986843`，8/8 jobs success |
| Artifact | `17654444647`，845,883 bytes，未安装 |
| PR | 未创建；未合并 |

B4 新增 Service-level mixed-target 回归：ACKed target 不重发；有效 Path A 发送失败后，经生产 failure handler 转入 Path B 真实 loopback UDP；无路由/backoff target 不增加 attempt；UDP send 不冒充 final chat.ack；Outbox 不提前 terminal。已有 stale DispatchContext/replacement Lease generation fencing 与 target dispatch gate 测试继续执行。

Run #4339 Python 617/1 skipped；Android unit/debug/release slim、Windows/Ubuntu simulator、Rescue2 model、Windows socket binding 均成功。本轮无 CI failure/rerun。详见 `docs/repair-reviews/ZL04_B4_MIXED_TARGET_PATH_A_TO_B_INTEGRATION_20261223.md`。

候选-only，无生产 runtime 修改、无 APK 安装或设备验收。#4029 final ACK/Outbox terminal state、E4/E5 仍 pending；B1 双 Service UDP timeout 观察项保留。


## §13 B1–B4 累计组合审计增量（2026-12-23）

| 项目 | 值 |
|---|---|
| 候选分支 | `test/zl04-target-admission-20261223` |
| 最终 HEAD | `c43d193b634794f2388739be128c7a3ff96a2cec` |
| B1 baseline | `14f3dd92d99b4b6301adcab68182b6971db0b6a9` |
| 累计 compare | ahead 40 / behind 0 |
| 累计代码差异 | 18 files，+952/-83 |
| 最终累计 CI | Run #4339 / 51317986843，8/8 success |
| 本轮代码变化 | 0 |
| PR / merge | 无 |

审计报告：`docs/repair-reviews/ZL04_B1_B4_COMBINED_AUDIT_20261223.md`。

P1：fragment ACK continuation 仍每轮全量重建 target-specific JSON/HMAC packet list；B3 payload cache 只缓存 message-scoped fragment payload。P1：缺 Service-level long-message ACK-window → final ACK → Outbox terminal 闭环；B4 mixed-target Service test 仅短消息。P2：缺 scheduler Service integration 与 SQL 200/201 边界；P3：Outbox planner `activePeers` 无用集合。

B1–B4 候选保持 candidate-only；本轮无 runtime 修改。B5 暂缓，下一批 B3.1。#4029 / E4/E5 pending。


## §14 B3.1 Fragment Window Builder 设计评估（2026-12-23）

| 项目 | 值 |
|---|---|
| ZL-04 候选 | `test/zl04-target-admission-20261223` |
| ZL-04 候选 HEAD | `c43d193b634794f2388739be128c7a3ff96a2cec` |
| ZL-03 Batch C 方案 A | `test/zl03-batch-c-20261223` @ `115451c1ca5c79b323ce59121bd9ffd14a7ee434` |
| ZL-03 A–D 集成候选 | `integration/zl03-a-d-20261223` @ `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` |
| Batch C CI | Run #4288 / 51280081514，8/8 |
| A–D 集成 CI | Run #4299 / 51297326082，8/8 |
| PR #17 | Draft / open / not merged |
| 本批代码修改 | 0 |

报告：`docs/repair-reviews/ZL04_B3_1_WINDOW_BUILDER_DESIGN_EVALUATION_20261223.md`。

评估建议方案 B：只为 ACK bitmap 当前缺失窗口最多 8 片构建 target-specific JSON/HMAC；all-acked 仅构建最后一片 completion probe；broadcast 首窗只构建 8 片；短消息不变。方案 A 保留为已验证回退，但 full list cache miss 仍需先完整构建，4 MiB cap 不能限制构建时临时峰值。

B3.1 尚未实施。需先获授权，按 builder、Service 接入、Path A→B/final ACK E2E 分批。未 PR/merge/install/deploy。


## §15 B3.1-A Window Builder 实现与 CI（2026-12-23）

| 项目 | 值 |
|---|---|
| 候选分支 | `test/zl04-target-admission-20261223` |
| B3.1-A 基线 | `c43d193b634794f2388739be128c7a3ff96a2cec` |
| 最终候选 HEAD | `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c` |
| 文件变化 | 2 files，+428/-0 |
| 最终 CI | Run #4343 / 51328019313，8/8 success |
| Android 测试/构建 | testDebugUnitTest、assembleDebug、slim assembleRelease success |
| Artifact | 17660417394，849,872 bytes，未安装 |
| PR / merge | 无 |

报告：`docs/repair-reviews/ZL04_B3_1_A_WINDOW_BUILDER_20261223.md`。两次失败 (#4341 Java 标识符、#4342 Robolectric runner) 已记录并修正；#4343 精确验证最终 SHA。

仅新增独立 builder 和测试，尚未接入 Service；不视为消息发送链已优化或 #4029 已关闭。下一批 B3.1-B。


## §16 B3.1-B Service Window 接入与 CI（2026-12-23）

| 项目 | 值 |
|---|---|
| 候选分支 | `test/zl04-target-admission-20261223` |
| B3.1-A 基线 | `576f84e6d75ae3e5319f2c081e41e6cbe22ee27c` |
| 最终候选 HEAD / tested SHA | `a3eaf687fe320969a0d95cdeb0203fb876f97acf` |
| 文件变化 | 4 files，+197/-139 |
| 最终 CI | Run #4353 / 51332574683，8/8 success |
| Python | 618 tests，1 skipped |
| Android | testDebugUnitTest、assembleDebug、slim assembleRelease success |
| Artifact | 17663335149，850,204 bytes，未安装 |
| PR / merge | 无 |

报告：`docs/repair-reviews/ZL04_B3_1_B_SERVICE_WINDOW_INTEGRATION_20261223.md`。#4346–#4351 迁移期静态契约失败、#4352 Android path-filter skip 均如实记录；#4353 是最终完整验收。

Service 已接入单播、广播首窗、ACK continuation；窗口最多 8 片，completion probe 1 片；partial ACK 对齐窗口修正。fallback 仅适配 Window 载荷，未声称 Path A→B fault-injection E2E 完成。#4029、E4/E5 pending。
