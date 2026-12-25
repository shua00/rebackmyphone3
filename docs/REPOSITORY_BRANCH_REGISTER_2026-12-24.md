# Device Finder 分支收敛实时快照（2026-12-24）

## 1. 当前模型

- 生产权威分支：`feature/lan-p2p-v2-only`。
- 唯一长期日常集成分支：`integration/device-finder-mainline`。
- 专项/历史测试分支只作为来源、对照和证据；有效代码/测试经逐文件审查后吸收到长期集成分支。
- 生产权威文档仍只由生产权威分支维护。集成分支领先的是 runtime/tests/workflows，不取得权威文档地位。
- 只有用户明确授权的阶段性晋级，才允许从集成分支同步到生产；CI 通过本身不构成授权。

## 2. 当前主线精确状态

| 项目 | 值 |
|---|---|
| 长期集成分支 | `integration/device-finder-mainline` |
| 当前 HEAD（2026-12-24，PR #19 首批网络事件过滤吸收后） | `4be58cfd9d21664922e1e45403bc350f9ea50192` |
| 起始代码基线 | ZL-04 候选 `dfd5f6a4bde551a13501f26799266277e4870f7a` |
| 首批吸收来源 | `test/rescue2-fragment-diagnostics-20261222` @ `a9f2658d8d97df2260a9ef65907be15e0d91f212` |
| 首批最终提交 | `31ef81a9896ed72b6485607c31e7df300be8baa2` |
| 首批差异 | 12 files，+1,442 / -18 |
| 首批 CI | Run #4414 / `51417168227`，精确 SHA；7 success、1 skipped（Android build）；Python 630 tests / 1 skipped |
| 当前主线后续批次 | B-01/B-02/B-03 lifecycle batches 已完成；PR #19 首批只选择性吸收 LanNetworkEventFilter + 测试 + TrackingService callback 接入，当前 HEAD `4be58cfd9d21664922e1e45403bc350f9ea50192` |
| B-03 最终 CI | Build #4538 / Run `51590317522`，10/10 Jobs；93 suites、602 tests、0 failures/errors/skipped；目标类 14/14 |
| B-03 E4 Gate 1 | Run `51590317479`，双 AVD 真实 UDP 长消息验收通过；2×2700 chars，每条 9/9 fragments ACK，Inbox committed，cleanup 无残留 |
| 前一轮失败 | Run #4413 / `51416700182`：1 个 mock store 未接受 diagnostic_callback；已修正，失败记录保留 |
| 生产分支审计基线 | `a52c6a1a98a012947f2b860c43a3a75f640b7b89`（本快照文档提交前） |

首批吸收范围：`lan_p2p_core.py`、`rescue2.py` 的诊断原因分类/回调、6 个 Rescue2 长消息/UDP/队列/重启测试、独立诊断单测、Python 测试替身接口更新，以及集成分支 CI push trigger。未修改 Android runtime；Android build 因变更范围按规则 skipped。

## 3. PR 与来源关系

| PR | 标题 | Head | Base | 当前状态 |
|---:|---|---|---|---|
| #19 | [Draft] Selectively absorb INIT-04 and Stage-0 assets into Device Finder mainline | `test/stage0-cross-platform-faults-20261218` | `integration/device-finder-mainline` | Draft |
| #17 | [Draft] Selectively integrate ZL-03 A–D assets into Device Finder mainline | `integration/zl03-a-d-20261223` | `integration/device-finder-mainline` | Draft |
| #15 | [Draft] Stage-0 cross-platform process recovery and fault gates | `test/stage0-cross-platform-faults-20261218` | `test/stage0-three-service-e2e-20261218` | Draft |
| #14 | [Draft] Stage-0 three-service process E2E completion | `test/stage0-three-service-e2e-20261218` | `test/lan-p2p-recovery-init04-integration-20261217` | Draft |
| #11 | INIT-04: separate Core READY from LAN Listener READY | `test/zte-init04-ready-gate-20261216` | `test/lan-p2p-log3776-recovery-20261215` | Open |
| #10 | Audit-driven LAN P2P offline recovery and listener startup repair | `test/lan-p2p-log3776-recovery-20261215` | `test/lan-multipath-unified-repair-20261213` | Draft |
| #9 | Fix primary LAN listener snapshot authorization (isolated candidate) | `fix/primary-snapshot-dispatch-20261210` | `test/primary-snapshot-base-20261210` | Open |
| #1 | Feature/lan p2p v2 only | `feature/lan-p2p-v2-only` | `main` | Open |

特别说明：
- PR #16 已关闭（未合并），其有效 Rescue2 诊断代码/测试已选择性吸收到主线；原分支保留。
- PR #13 已关闭（未合并），其 INIT-04/Listener retry-budget 变更作为 PR #19 的上游来源统一审查；原分支保留。
- PR #18 曾错误地以 Stage-0 为主线基线，未合并即关闭；随后主线改为以最新 ZL-04 候选为基线。
- PR #17 与 PR #19 均指向长期集成分支，不再直接以生产分支为 base。
- PR #14/#15 是 Stage-0 内部依赖链；PR #10/#11/#9 是历史候选链，尚未宣布吸收。

## 4. 全部分支 HEAD 快照

本轮 GitHub Branch API 共返回 **42 个分支**。下表仅表示当前远端 HEAD，不代表这些 HEAD 都有精确匹配的绿色 CI，也不代表可删除。

| Branch | HEAD | 当前分类 |
|---|---|---|
| `archive/rescue2-diagnostics-2026-11-27` | `f610cdbb9767fcce65657cbf178d79ff90b07d0b` | 历史归档 |
| `audit/lan-p2p-third-party-package-20261217` | `068261cc057d0b38012531e5df53e87a7f907a23` | 独立审计 |
| `feature/lan-p2p-v2-only` | `583f886de212100c5084f73f92ae95fef403dbf4` | 生产权威（本次文档更新前 HEAD；仅文档提交） |
| `feature/lan-p2p-v2-only2` | `481dc2cf6f9ee31afacbb7760adaeca91b30b939` | 历史功能分支/待核验 |
| `fix/ci-test-lifecycle-races-20261203` | `1244ed339ad1868095702db9e7dffc6b8c4408f6` | 专项修复来源/待去重核验 |
| `fix/dialer-recovery-selfcheck-20261212` | `8d0cc92f41dedbae019b04809571218b535dc84c` | 专项修复来源/待去重核验 |
| `fix/lan-p2p-vpn-path-filter` | `e37b2d71222409f017486196d1f2cbbb99448ecb` | 专项修复来源/待去重核验 |
| `fix/p0-ts-net-01-no-wifi-lease-20261209` | `490da0825dd59d85e8a902634f93ab44e99d81cf` | 专项修复来源/待去重核验 |
| `fix/p0-ts-net-01-primary-ingress-lease-20261203` | `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` | 专项修复来源/待去重核验 |
| `fix/primary-snapshot-dispatch-20261210` | `a6bf44e941d8e0b01522dce484bb1927d0a96635` | 专项修复来源/待去重核验 |
| `fix/rs-ch-minimal-packages-20261213` | `6e5284898c7672e29bb70506da78d030725d33b6` | 专项修复来源/待去重核验 |
| `fix/source-identity-header-safety-20261213` | `6a927db839ac344a77f39b84e5241a68294ed364` | 专项修复来源/待去重核验 |
| `integration/device-finder-mainline` | `4be58cfd9d21664922e1e45403bc350f9ea50192` | 长期集成主线（B-01/B-02/B-03 + PR19 网络事件过滤首批已完成） |
| `integration/ts-lc-listener-ack-20261209` | `ff6fa9406c40a8c64fb422946ed971764e88e605` | 历史集成来源/待关系核验 |
| `integration/ts-lc-listener-ack-gate-20261209` | `464c0c0846e70a294a3e127058510cdb83aa2642` | 历史集成来源/待关系核验 |
| `integration/ts-reg-03-unregister-cleanup-20261209` | `220a6e532e6568c6e60821011316500b186c797d` | 历史集成来源/待关系核验 |
| `integration/zl03-a-d-20261223` | `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` | 历史选择性来源：A/B/D 已处理，C full packet cache 不吸收；PR #17 不整包合并 |
| `main` | `4235cdc258c71cd5f341e1a99ac8e580418ecfba` | 旧默认分支/PR #1 目标 |
| `test/fragment-build-observability-20261222` | `0acdc263e3cab423dc3a4400c909a5f868e33bf6` | 待资源/诊断审计 |
| `test/init-b01-b12-fault-injection-20261212` | `d805cc57508b4d216bb98d0e6fc0d38cf638ecd3` | 专项测试来源/待核验 |
| `test/lan-ap-path-admission-d-20261213` | `fade9842dba3277bb46b387771bac55248056375` | 专项测试来源/待核验 |
| `test/lan-multipath-acceptance-b-20261213` | `631d9bddf76d2ee22242293d4a1a5dcb423f25b6` | 专项测试来源/待核验 |
| `test/lan-multipath-runtime-c-20261213` | `63e4babc82f0de629366edf9c7208af6475f1404` | 专项测试来源/待核验 |
| `test/lan-multipath-unified-repair-20261213` | `81404edc6b0be905a943d72bed38e48c9823b9c0` | 专项测试来源/待核验 |
| `test/lan-p2p-log3776-recovery-20261215` | `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131` | INIT-04/Stage-0 历史来源 |
| `test/lan-p2p-recovery-init04-integration-20261217` | `e2e72ea1e1b509f35fbc48379a6ec61fa4576908` | INIT-04/Stage-0 历史来源 |
| `test/network-refresh-idempotency-20261212` | `ff59716293bc5061741d29bbe4f9653b1bfaff82` | 专项测试来源/待核验 |
| `test/primary-snapshot-base-20261210` | `84bb5b17a482f31ac004af7833b4e6bb2554f8ce` | 专项测试来源/待核验 |
| `test/r-ack-receipt-race-20261210` | `bbf019c8798ea6f18e5db797a4f2669cb29f129b` | 专项测试来源/待核验 |
| `test/r-ack-retry-gate-cleanup-20261210` | `727e6cd84c7d52c7e22f1ee5bbc7fabf9b43d940` | 专项测试来源/待核验 |
| `test/r-discovery-resource-characterization-20261210` | `9ad1fa201d3cc84f9fd093b0b346d1fe80ee52d7` | 专项测试来源/待核验 |
| `test/rescue2-fragment-diagnostics-20261222` | `a9f2658d8d97df2260a9ef65907be15e0d91f212` | R1 已吸收来源（证据保留） |
| `test/stage0-cross-platform-faults-20261218` | `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` | PR #19 来源；INIT-04/Stage-0 逐项吸收状态待核验，不按整分支待合并 |
| `test/stage0-three-service-e2e-20261218` | `4ac2c6e5b750335f7d2c6c67927da5df53e23819` | INIT-04/Stage-0 历史来源 |
| `test/startup-ready-instance-isolation-20261212` | `6ee49c9a822b08027cff8c5cfe0e3c96a08ed456` | 专项测试来源/待核验 |
| `test/trackingservice-network-snapshot-extraction-20261212` | `522961efe2b96b35705867580c7d5a2a52cbbe13` | 专项测试来源/待核验 |
| `test/zl03-batch-a-20261223` | `bd45f12aa40428142f24af1d430aad684cda1dbb` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl03-batch-b-20261223` | `bacdec84dbf61071a044c6dcdbada4ec2dd6d220` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl03-batch-c-20261223` | `115451c1ca5c79b323ce59121bd9ffd14a7ee434` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl03-batch-d-20261223` | `41af6b6f623171ed8ae487c341f566802aff999b` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl04-target-admission-20261223` | `dfd5f6a4bde551a13501f26799266277e4870f7a` | 已作为长期集成主线起始代码基线；PR #18 closed/unmerged 不代表内容缺失 |
| `test/zte-init04-ready-gate-20261216` | `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` | INIT-04/Stage-0 历史来源 |

## 5. 当前待核验队列（不是待整包合并队列）

1. **INIT-04 / Stage-0（PR #19）**：仍按来源集合逐项核验。首批已选择性吸收 LanNetworkEventFilter（源类 SHA f132f0df2dea768a0aa42f71d107a78d5dd9319a）及其 10k callback storm / VPN / STA replacement 测试（源测试 SHA 04a80dae46d84757a4b7d5cde7c903a0ac9ea27c），并适配当前 TrackingService callback。当前主线 4be58cfd9d21664922e1e45403bc350f9ea50192。PR #19 仍 Open/Draft、1,407 commits / 173 changed files；其余 Stage-0 变更继续逐项分类，不整体合并。
2. **Fragment build observability**：保留为独立资源/诊断审计来源；不与 INIT-04/Stage-0 混成一个吸收包。
3. **其他旧分支**：按唯一提交、changed paths、实际文件语义、已登记吸收记录和精确 CI 证据逐项核对。PR Open/Closed、ahead/behind 或文件差异不能单独作为待吸收判据。

ZL-03 A/B/D 与 ZL-04 已从待吸收队列移除；ZL-03 C 的 full per-peer packet cache 明确不引入。详见 §7 吸收台账。

## 6. 收敛禁令与验收

- 不把任何测试分支整体覆盖到主线；不以文件数/代码行数代替语义审查。
- 每次吸收独立批次：源 SHA → diff/依赖 → 选入/拒绝清单 → commit → 精确 SHA CI 全 jobs 终态。
- CI 失败保留并修复；不把中间成功或 docs-only 后续 HEAD 当成最终被测 SHA。
- 生产权威分支不日常吸收测试分支；主线不自动晋级。
- 当前没有任何生产 runtime merge、APK install、device deploy 或 E4/E5 验收。
- 不删除/归档任何来源分支，直到其唯一价值、引用和证据均完成核验并按生命周期标准处置。

## 7. 分支吸收台账与防重复规则（2026-12-24）

本节是分支是否仍需吸收的当前索引。后续批次必须先查本节，再检查 Git 历史；不得因 PR 仍 Open、来源分支仍存在或 compare 显示文件差异就重新立项。

### 7.1 已吸收 / 已承接

| 来源 | 处置 | 已承接内容与依据 | 当前处理 |
|---|---|---|---|
| test/rescue2-fragment-diagnostics-20261222 @ a9f2658d8d97df2260a9ef65907be15e0d91f212（PR #16） | 选择性吸收 | 12 files，+1,442/-18；主线提交 31ef81a9896ed72b6485607c31e7df300be8baa2；Run #4414 / 51417168227：7 success、1 Android build skipped；Python 630 / 1 skipped。 | 已吸收；不重复导入。 |
| PR #19 首批网络事件过滤切片 | SELECTIVELY ABSORBED | 源 LanNetworkEventFilter.java @ f132f0df2dea768a0aa42f71d107a78d5dd9319a；源 LanNetworkEventFilterTest.java @ 04a80dae46d84757a4b7d5cde7c903a0ac9ea27c；当前主线提交 d3ffb621550094308eb8edc43facea2a9dd78c92（类）、ec79edb0f6ddddfe83efdca5ad7074f5266263f2（测试）、4be58cfd9d21664922e1e45403bc350f9ea50192（TrackingService 接入）。只改 3 个文件。 | 已完成；不代表 PR #19 整体已吸收。 |
| ZL-03 Batch A（PR #17 来源链） | 部分吸收 | target-level build admission / pre-build eligibility 语义已选择性进入主线；A 不是整包照搬，按既有边界接受。 | 不重新执行 A；只审查明确尚未承接的增量。 |
| ZL-03 Batch B（PR #17 来源链） | 已吸收 | Outbox wake/retry scheduling 语义已在主线；保留 per-target deadline、generation-owned single timer、peer-scoped/low-frequency bounded fallback 设计。 | 不重新吸收 B；若发现回归按缺陷修复处理，不作为重复吸收。 |
| ZL-03 Batch D（PR #17 来源链） | 选择性吸收 | 集成提交 37a84008b8d75f8acef21c29d57f6a236342e9a8；只吸收 FileLogger.java 与 FileLoggerTest.java。 | 不重复吸收这两个文件的同一批变更。 |
| ZL-04/ZL-05 B1–B4/B3.1-C 候选 test/zl04-target-admission-20261223 @ dfd5f6a4bde551a13501f26799266277e4870f7a（PR #18） | 已作为主线起始代码基线 | 长期集成分支从该候选 SHA 建立；该 SHA 是主线祖先。PR #18 closed/unmerged 是 PR 处置，不表示候选内容未进入主线。 | 不重复吸收 B1–B4/B3.1-C；后续只处理明确差异/新增风险。 |
| ZL-03 Batch A–D 聚合来源 integration/zl03-a-d-20261223 @ 5cadabf54fd4ae5dcb345bb9dcf2f920298570b1（PR #17） | 选择性审查，未整包合并 | A/B 已按上列处理；D 仅 FileLogger 两文件；PR #17 未合并，聚合分支其余变化不自动视为主线内容。 | 不以 PR #17 状态重新开启 A/B/D；C 按 §7.2 处理。 |

### 7.2 明确拒绝 / 被替代

| 来源内容 | 决策 | 理由 / 替代 |
|---|---|---|
| ZL-03 Batch C LanChatFragmentPacketCache 完整 per-message×peer authenticated packet cache | **不吸收** | 不与 ZL-04 B3 payload cache 叠加；保留 ZL-04 B3.1 按需构建 ACK fragment window，单次最多构建 8 个缺失分片，all-acked 仅构建 completion probe。 |
| PR #17 中未选入的 workflow filtering、DiagnosticExecutorTest 旁支变化、整包 docs/候选组合 | **不吸收** | 这些内容不属于已批准的选择性吸收范围；PR #17 保持 Open/Draft 仅作为来源审查记录，不整包合并。 |

### 7.3 待核验（不预设缺失）

> **决策已更新：** 本节旧 Outbox keyset paging/固定窗口建议已被后续设计替代。当前权威规则是完整 200 条有界快照，不做 keyset paging；详见 §9.2 与 P19_OUTBOX_ELIGIBILITY_AND_CAPACITY_DESIGN_20261225.md。

| 来源 | 当前证据 | 未决事项 |
|---|---|---|
| PR #19 / test/stage0-cross-platform-faults-20261218 @ 4331df0185300fc3ccc3e00cb03c8de0e6f03a29 | Open/Draft；1,407 commits / 173 changed files；当前目标分支实时 HEAD 为 cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f（旧 4be58cf/31ef81a 为历史快照）。 | 已吸收：LanNetworkEventFilter + 测试 + callback 接入；当前主线已有 NetworkSnapshotProvider 类/测试但 Service 未接入。Outbox eligibility：来源语义接受进入设计、helper 不原样吸收，需 bounded paging；Peer backoff：与主线 single scheduler/reservation 互补设计，不增加第二 timer。其余 PR19 内容继续逐项核验。 |

### 7.4 防止再次重复工作的强制核对顺序

1. 读取本台账和 GOVERNANCE_MASTER.md 最新治理段落。
2. 确认来源 PR 的 head SHA、base branch、当前目标分支 HEAD；PR 创建时的 base SHA 只能作为历史锚点。
3. 先查来源提交是否已成为当前主线祖先；若非祖先，再做 merge-base、唯一提交、changed-path 与文件级语义对照。
4. 对每个功能/文件记录 absorbed / partial / rejected / superseded / pending / unknown，不得把 unknown 自动转换成 pending。
5. 记录接受的具体文件/语义、对应主线 commit SHA、CI tested SHA 与 Jobs 终态；失败尝试和修正必须保留。
6. 更新台账后才可开始下一项吸收；禁止整包 merge、直接覆盖当前 TrackingService.java 或仅凭 PR 状态重复审查。

**本次纠正边界：**本轮代码只进入长期集成分支；生产权威分支仅更新 Markdown。未改生产 runtime/tests/workflows/schema/build；未 merge/cherry-pick、未改变 PR 状态、未创建/删除/归档分支、未安装 APK、不部署或操作设备。

### 7.5 PR #19 首批网络事件过滤吸收记录（2026-12-24）

- 来源分支：test/stage0-cross-platform-faults-20261218 @ 4331df0185300fc3ccc3e00cb03c8de0e6f03a29。
- 接收分支：integration/device-finder-mainline @ 4be58cfd9d21664922e1e45403bc350f9ea50192。
- 变更文件仅 3 个：新增 LanNetworkEventFilter.java（139 lines）；新增 LanNetworkEventFilterTest.java（309 lines）；TrackingService.java（+16/-4，给 WifiLanNetworkCallback 增加语义过滤）。
- 接入保留当前主线 executeMaintenance("wifi-lan-refresh") 和 executeCoalescedMaintenance，不移植 PR19 的 requestLanPathReconcile 旧接入形态。
- 测试覆盖稳定事件 10,000 次、VPN membership 变化、IPv6-only 忽略、IPv4 gateway/route 变化、同 tuple 新 Network、STA overlap/late loss、缓存上限 32。
- CI：Build #4539 / Run 51606784692 通过；E4 Gate1 #53 / Run 51606784657 通过。Build #4540 / Run 51606790962 通过；E4 Gate1 #54 / Run 51606790807 通过。Build #4541 / Run 51606804912 最终 Attempt 3 通过（10/10 Jobs）；Attempt 1、2 的 direct UDP topology smoke 均因 Sender AVD 未取得 wlan0 IPv4 失败，Attempt 3 成功；E4 Gate1 #55 / Run 51606804940 通过。
- 最终 E4 Gate1 证据：Sender/Receiver instrumentation 各 OK (1 test)；两条 2700-character 消息均 bitmap=111111111、targetStatus=acked；Receiver Inbox committed，partialFragments=0。Artifact：Build APKs 17776303382；unit-test reports 17776103819；E4 diagnostics 17776504672。
- 本批次的流程教训：三个文件分三次 push 造成三组重复 Build/E4 workflows。后续多文件批次必须先组装单个 Git tree/commit，再一次 push；所有已触发运行仍须跟踪到终态。


## 8. PR #19 Outbox eligibility 与 Peer discovery 互补评估（2026-12-25）

本节是对 §2、§5、§7.3 历史快照的增量更新；历史记录不删除，但实时状态以本节和 GOVERNANCE_MASTER.md §3.105 为准。

- 当前长期集成主线 HEAD：`cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`。相对 4be58cfd9d21664922e1e45403bc350f9ea50192 前进 3 commits，changed files 仅 `NetworkSnapshotProvider.java` 与 `NetworkSnapshotProviderTest.java`。Provider 类/测试存在；当前 TrackingService 尚未调用 Provider。
- PR #19 head 仍为 `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`，Open/Draft，1,407 commits / 173 changed files；不整包合并。
- **Outbox eligibility — SOURCE_SEMANTICS_ACCEPTED_FOR_DESIGN / NOT_INTEGRATED：** 来源 helper 在 Store 最多 50 条候选内过滤后选 9 条；当前主线 Store 最多 200 条，Service 直接处理 3×3。两者都存在固定候选窗口外饥饿风险。下一步设计 bounded keyset paging + scan budget + continuation；保留 target-level build admission、attempt/ACK最终门禁。
- **Peer discovery backoff — COMPLEMENT_RECOMMENDED / NOT_INTEGRATED：** 当前主线 60 秒 per-peer reservation + OutboxWakePlanner + single timer；来源 60/300/900 秒 miss backoff + atomic dedupe。保留当前 scheduler/reservation，将递增 miss 状态作为唯一 peer failure policy；不增加第二 scheduler/timer。明确 path invalidation、peer recovery、global scope 和异步 reservation rollback/consume 规则。
- 本轮没有代码吸收或测试执行；PR #19 仍逐项待审。后续批次必须先完成 P19-OUTBOX-DESIGN 与 P19-PEER-BACKOFF-DESIGN，再单独请求实施授权。


## 9. P19 Outbox eligibility 与容量公平性设计纠偏（2026-12-25）

权威报告：`docs/repair-reviews/P19_OUTBOX_ELIGIBILITY_AND_CAPACITY_DESIGN_20261225.md`。

- 当前主线 200 行同时是 `hasOutboxCapacity` 的入队上限和 `loadPending` 读取上限；非终态中的 waiting_peers/retry_paused 也计入。此前 keyset paging / “第 201 条候选”提案由本节纠正：当前阶段不需要跨 200 行分页。
- PR #19 来源仍只有 50 行候选读取，再做 eligibility；采用其筛选语义但要在完整 200 条快照上实施，并批量读取 targets、检查 target retry cooldown。
- 容量分池待设计：waiting_peers 冻结、retry_paused 可恢复，两者均占 200 行/8 MiB；不自动淘汰未 ACK；新消息 admission headroom 与 retained hard cap 的数值待负载测量。
- ACK fragment handler 以全局 loadPending 候选列表查 messageId，可能错过被筛掉但仍存在的记录；精确 ID lookup 独立跟进。
- PR #19 仍逐项审查；本节不是 runtime 吸收或 CI/AVD 通过声明。


## 9. 2026-12-25 实时校准与后续批次

### 9.1 实时分支与 PR 状态
- 生产权威分支 `feature/lan-p2p-v2-only`：本次文档写入前 HEAD `4421afe55f409160504298d37adbad1e1921a890`。
- 长期集成分支 `integration/device-finder-mainline`：实时 HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`。
- PR #19：仍 Open/Draft/Unmerged；source `4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；不整包合并。
- 本节是 2026-12-25 增量快照；前文 2026-12-24 HEAD/PR 记录保留为历史，不覆盖实时事实。

### 9.2 PR #19 进度更新
- NetworkCallback filter：已选择性吸收，既有 Build/E4 证据保持有效；不重新审查。
- NSP-01：已完成。Provider class/tests 在 integration HEAD；Provider 专项测试 6/6、Android 单测 619 项；Build Run `51616719900` 10/10 Jobs success，E4 Gate 1 Run `51616720024` success。
- NSP-02：用户已授权仅在 integration branch 选择性接入 TrackingService；当前仍未接入。不得整文件替换 TrackingService，也不得借此吸收 PR #19 其他内容。
- Outbox eligibility：沿用完整 200 条有界快照、message/per-target eligibility、最多 9 条、endpoint retry cooldown 的既定方向；不引入不必要 keyset paging。
- Peer backoff：沿用单一 Outbox scheduler/reservation 与递增 peer miss state 的既定组合；不增加第二 timer，不重新比选。

### 9.3 AVD / E4 当前证据与缺口
- Build #4544 Run `51616719900`，tested SHA = integration HEAD `cacc0a463a1ab1689a2c619b4b1e3f5040c0be9f`，10/10 Jobs success。
- E4 Gate 1 #58 Run `51616720024`，同一 SHA，success；两条 2700-char 消息均 9/9 ACK，Inbox committed，partialFragments=0。
- 该证据只覆盖固定 Wi-Fi 双 AVD 生产交付。Listener runtime/registry count 已采集，但需增加唯一 owner 硬断言；单 AVD process/SQLite job 的实际测试列表和 skipped 情况需更清晰留档。
- 历史 E4 Gate 1 #38 Run `51561587190` failure 保留，不因后续 #58 通过而删除。

### 9.4 下一步
- 首先执行 `BATCH-AVD-01` 覆盖矩阵与 Harness 有效性审计。
- 随后执行已授权 `P19-NSP-02`；然后按既有决策推进 Outbox eligibility、Peer backoff。
- 详细计划与通过标准见 `docs/AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md`。


### 9.5 BATCH-AVD-01 覆盖矩阵与 Harness 验收候选

> 历史状态快照：本节 Build #4545 / Gate 1 #59 的 in-progress 状态仅代表当时；最终结论以 §10 和 Build #4552 / Gate 1 #65 证据为准。

- 覆盖矩阵：`docs/AVD_COVERAGE_MATRIX_20261225.md`；执行计划：`docs/AVD_INTEGRATION_ACCEPTANCE_PLAN_20261225.md`。
- 集成分支 commit `6eacf4d21f1a83b4ce73d6e24fe415033a63fc64` 增加 role PID/process/SQLite path、Listener/Registry count=1、socket 状态硬断言；单 AVD isolation job 增加两项测试的 JUnit XML 核验与 Artifact 上传。
- Build #4545 Run `51644091229`、E4 Gate 1 #59 Run `51644091238` 记录时 in_progress；本批尚未验收。
- 本批只改集成分支测试/CI workflow，生产 runtime 未改。


## 10. PR #19 全量文件台账与 BATCH-AVD-01 结案（2026-12-25）

- PR #19 固定源 SHA：`4331df0185300fc3ccc3e00cb03c8de0e6f03a29`；173/173 文件逐项登记，PR 仍为 Draft，未合并。
- 集成审计 SHA：`a5dda4174f0ca779728ca1deaf7e092f70313d0a`；路径/blob 比较为 2 exact、85 different、86 missing；这些数字不是语义吸收结论，逐项处置见 [`PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md`](repair-reviews/PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md)。
- BATCH-AVD-01 最终 SHA `a5dda4174f0ca779728ca1deaf7e092f70313d0a`：Build #4552 `51685111361` 10/10 Jobs success；E4 Gate 1 #65 `51685111266` success。生产 runtime 未修改。
- §7.3 旧 keyset paging 建议已明确废止；Outbox 采用完整 200 条有界快照、不做 keyset paging。
- 下一批按既有授权执行 P19-NSP-02，不重新审查已决策功能域。


> **编号勘误：** 本登记 §9.5 / §10 原写 Build #4553；正确为 Build **#4552**，Run ID `51685111361`。Gate 1 #65（Run ID `51685111266`）编号正确。


## 10.2 P19-NSP-02 与 Actions 编号后续核对（2026-12-25）

- 本分支仍是生产文档权威；NSP-02 runtime/test 只进入 `integration/device-finder-mainline`，最终 SHA `bdb9549ca8eeaf8ae31ef5758bc5518e352d28ba`。
- Build #4556 `51690112082`、Build #4557 `51690329842` 均 10/10 Jobs success；E4 Gate 1 #68 `51690112028`、#69 `51690329886` 均 success。Build #4557 对应真实 Android adapter dual-AVD test；623 unit tests 0 failures/errors。
- **编号区分：** Run `51685111361` 实际为 #4552（此前误标 #4553）；新发生的真实 Build #4553 是 Run `51689603108`，#4554 是 `51689690809`。两者因旧 Python contract fail，修订后 #4555+ 通过。#4555 `51689900303` attempt 1 topology failure，attempt 2 success。
- 旧 Build #4553 错标的更正不代表禁止后续真实 run 使用编号 #4553；所有后续编号以 GitHub run metadata 为准。
