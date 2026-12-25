# Device Finder 分支收敛实时快照（2026-12-26）

## 1. 本快照的用途与边界

本文件是生产权威分支维护的**实时分支清点快照**，用于防止重复审计、错误吸收和过早删除来源分支。它不是“全部分支待合并清单”。分支仍存在、PR 仍 Open、ahead/behind 较大、文件路径不同，均不能单独证明有待吸收功能。

- 生产权威分支：`feature/lan-p2p-v2-only`。
- 唯一长期日常集成分支：`integration/device-finder-mainline`。
- 集成分支负责日常 runtime/tests/workflows 集成和验收；生产权威分支维护全局治理事实、正式路线图和晋级规则。
- 专项/历史分支仅作为来源、对照或证据；按功能/文件语义选择性处置。
- 生产晋级必须有明确用户授权；CI 通过、PR 状态或分支继承关系均不构成生产晋级授权。
- 旧快照 `REPOSITORY_BRANCH_REGISTER_2026-12-24.md` 保留历史，不再代表当前分支数量或 HEAD。

## 2. 当前两条主线与 Git 关系

| 项目 | 当前值 |
|---|---|
| Production code HEAD before docs-only calibration | `c26ed6e99c8f7abab081ec2dd7af5529dd094881` |
| Integration code HEAD before docs-only calibration | `b614d59faebb1f164233c53231313b9e6b38033d` |
| Compare base | `feature/lan-p2p-v2-only` (pre-calibration code HEAD) |
| Compare head | `integration/device-finder-mainline` (pre-calibration code HEAD) |
| Merge base | `6d48010604b84ab0e2e235f703e82c1efdaed69c` |
| Integration ahead of production | 603 commits |
| Production ahead of integration | 283 commits |
| Compare status | `diverged` |

**解释：** 603/283 是 Git 提交祖先关系差异，不是功能数量、文件吸收数量或待合并工作量。两条分支都含有对方没有的历史，禁止直接 merge 整条分支或以 ahead 数量作为吸收计划。

## 3. PR 与主要来源状态（2026-12-26 实时核对）

| PR | Head | Base | GitHub 状态 | 当前处理 |
|---:|---|---|---|---|
| #17 | `integration/zl03-a-d-20261223` | `integration/device-finder-mainline` | Open / Draft / Unmerged | 不整包合并；A/B/D 已按台账处理，C 的完整 per-peer packet cache 明确不吸收 |
| #18 | `test/zl04-target-admission-20261223` | `integration/device-finder-mainline` | Closed / Unmerged | 其候选已作为集成主线起始基线；PR 关闭不表示功能缺失 |
| #19 | `test/stage0-cross-platform-faults-20261218` | `integration/device-finder-mainline` | Open / Draft / Unmerged | 173/173 文件 disposition 台账完成，但 PR 整体仅部分吸收；按剩余功能差异逐项处理 |

PR #19 的 173 文件清单和处置码见 `docs/repair-reviews/PR19_FULL_173_FILE_ABSORPTION_LEDGER_20261225.md`。不得重新做整份文件盘点；路径/blob 不同也不得直接判为功能缺失。

## 4. 全部远端分支 HEAD 清点（GitHub Branch API，2026-12-26）

本次实时查询返回 **44 个分支**。两个主线的 SHA 按文档写入前代码基线记录；本批只增加 Markdown 提交，代码树不变。其他来源分支 SHA 是清点时的远端 HEAD。HEAD 不表示代码通过当前 CI、不表示功能未吸收，也不表示可以删除。

| Branch | HEAD | 分类/处置提示 |
|---|---|---|
| `archive/rescue2-diagnostics-2026-11-27` | `f610cdbb9767fcce65657cbf178d79ff90b07d0b` | 历史归档来源 |
| `audit/lan-p2p-third-party-package-20261217` | `068261cc057d0b38012531e5df53e87a7f907a23` | 独立审计来源 |
| `feature/lan-p2p-v2-only` | `c26ed6e99c8f7abab081ec2dd7af5529dd094881` | 生产权威分支 |
| `feature/lan-p2p-v2-only2` | `481dc2cf6f9ee31afacbb7760adaeca91b30b939` | 历史功能分支；待核验 |
| `fix/ci-test-lifecycle-races-20261203` | `1244ed339ad1868095702db9e7dffc6b8c4408f6` | 专项修复来源；待去重及语义核验 |
| `fix/dialer-recovery-selfcheck-20261212` | `8d0cc92f41dedbae019b04809571218b535dc84c` | 专项修复来源；待去重及语义核验 |
| `fix/lan-p2p-vpn-path-filter` | `e37b2d71222409f017486196d1f2cbbb99448ecb` | 专项修复来源；待去重及语义核验 |
| `fix/p0-ts-net-01-no-wifi-lease-20261209` | `490da0825dd59d85e8a902634f93ab44e99d81cf` | 专项修复来源；待去重及语义核验 |
| `fix/p0-ts-net-01-primary-ingress-lease-20261203` | `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` | 专项修复来源；待去重及语义核验 |
| `fix/primary-snapshot-dispatch-20261210` | `a6bf44e941d8e0b01522dce484bb1927d0a96635` | 专项修复来源；待去重及语义核验 |
| `fix/rs-ch-minimal-packages-20261213` | `6e5284898c7672e29bb70506da78d030725d33b6` | 专项修复来源；待去重及语义核验 |
| `fix/source-identity-header-safety-20261213` | `6a927db839ac344a77f39b84e5241a68294ed364` | 专项修复来源；待去重及语义核验 |
| `integration/device-finder-mainline` | `b614d59faebb1f164233c53231313b9e6b38033d` | 唯一长期集成主线 |
| `integration/rescue2-fragment-899-regression-20261225` | `bed89f22bcc81a6adc2afbd64d3766f8c92dd866` | 历史集成/专项候选；不可自动视为主线 |
| `integration/rescue2-receive-regression-20261225` | `ff41c908e252af9f0fba098312925eeb664ad8e3` | 历史集成/专项候选；不可自动视为主线 |
| `integration/ts-lc-listener-ack-20261209` | `ff6fa9406c40a8c64fb422946ed971764e88e605` | 历史集成/专项候选；不可自动视为主线 |
| `integration/ts-lc-listener-ack-gate-20261209` | `464c0c0846e70a294a3e127058510cdb83aa2642` | 历史集成/专项候选；不可自动视为主线 |
| `integration/ts-reg-03-unregister-cleanup-20261209` | `220a6e532e6568c6e60821011316500b186c797d` | 历史集成/专项候选；不可自动视为主线 |
| `integration/zl03-a-d-20261223` | `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` | ZL-03 聚合来源；A/B/D已选择性处理，C不吸收；PR#17 |
| `main` | `4235cdc258c71cd5f341e1a99ac8e580418ecfba` | 旧默认分支/非当前工作主线 |
| `test/fragment-build-observability-20261222` | `0acdc263e3cab423dc3a4400c909a5f868e33bf6` | 专项测试/候选来源；待按语义和证据核验 |
| `test/init-b01-b12-fault-injection-20261212` | `d805cc57508b4d216bb98d0e6fc0d38cf638ecd3` | 专项测试/候选来源；待按语义和证据核验 |
| `test/lan-ap-path-admission-d-20261213` | `fade9842dba3277bb46b387771bac55248056375` | 专项测试/候选来源；待按语义和证据核验 |
| `test/lan-multipath-acceptance-b-20261213` | `631d9bddf76d2ee22242293d4a1a5dcb423f25b6` | 专项测试/候选来源；待按语义和证据核验 |
| `test/lan-multipath-runtime-c-20261213` | `63e4babc82f0de629366edf9c7208af6475f1404` | 专项测试/候选来源；待按语义和证据核验 |
| `test/lan-multipath-unified-repair-20261213` | `81404edc6b0be905a943d72bed38e48c9823b9c0` | 专项测试/候选来源；待按语义和证据核验 |
| `test/lan-p2p-log3776-recovery-20261215` | `08e93e4e7dff2ddb2c6a5b4d34347402a8fc5131` | 专项测试/候选来源；待按语义和证据核验 |
| `test/lan-p2p-recovery-init04-integration-20261217` | `e2e72ea1e1b509f35fbc48379a6ec61fa4576908` | 专项测试/候选来源；待按语义和证据核验 |
| `test/network-refresh-idempotency-20261212` | `ff59716293bc5061741d29bbe4f9653b1bfaff82` | 专项测试/候选来源；待按语义和证据核验 |
| `test/primary-snapshot-base-20261210` | `84bb5b17a482f31ac004af7833b4e6bb2554f8ce` | 专项测试/候选来源；待按语义和证据核验 |
| `test/r-ack-receipt-race-20261210` | `bbf019c8798ea6f18e5db797a4f2669cb29f129b` | 专项测试/候选来源；待按语义和证据核验 |
| `test/r-ack-retry-gate-cleanup-20261210` | `727e6cd84c7d52c7e22f1ee5bbc7fabf9b43d940` | 专项测试/候选来源；待按语义和证据核验 |
| `test/r-discovery-resource-characterization-20261210` | `9ad1fa201d3cc84f9fd093b0b346d1fe80ee52d7` | 专项测试/候选来源；待按语义和证据核验 |
| `test/rescue2-fragment-diagnostics-20261222` | `a9f2658d8d97df2260a9ef65907be15e0d91f212` | PR#16来源；有效代码/测试已选择性吸收 |
| `test/stage0-cross-platform-faults-20261218` | `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` | PR#19来源；173文件台账完成、整体部分吸收 |
| `test/stage0-three-service-e2e-20261218` | `4ac2c6e5b750335f7d2c6c67927da5df53e23819` | 专项测试/候选来源；待按语义和证据核验 |
| `test/startup-ready-instance-isolation-20261212` | `6ee49c9a822b08027cff8c5cfe0e3c96a08ed456` | 专项测试/候选来源；待按语义和证据核验 |
| `test/trackingservice-network-snapshot-extraction-20261212` | `522961efe2b96b35705867580c7d5a2a52cbbe13` | 专项测试/候选来源；待按语义和证据核验 |
| `test/zl03-batch-a-20261223` | `bd45f12aa40428142f24af1d430aad684cda1dbb` | ZL-03子批次来源；按既有吸收台账处置 |
| `test/zl03-batch-b-20261223` | `bacdec84dbf61071a044c6dcdbada4ec2dd6d220` | ZL-03子批次来源；按既有吸收台账处置 |
| `test/zl03-batch-c-20261223` | `115451c1ca5c79b323ce59121bd9ffd14a7ee434` | ZL-03子批次来源；按既有吸收台账处置 |
| `test/zl03-batch-d-20261223` | `41af6b6f623171ed8ae487c341f566802aff999b` | ZL-03子批次来源；按既有吸收台账处置 |
| `test/zl04-target-admission-20261223` | `dfd5f6a4bde551a13501f26799266277e4870f7a` | ZL-04集成起始基线；PR#18 closed/unmerged |
| `test/zte-init04-ready-gate-20261216` | `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` | 专项测试/候选来源；待按语义和证据核验 |

## 5. 分支吸收与收敛的防重复规则

每个候选功能必须先查权威工作线登记和专题 ledger，再核对当前 integration HEAD：

1. 先判断来源 commit 是否为 integration 祖先；若不是，使用 merge-base、unique commits、changed paths 和语义级审查。
2. 每项标记为 `ABSORBED`、`PARTIAL`、`REJECTED`、`SUPERSEDED`、`PENDING` 或 `UNKNOWN`；不得把 UNKNOWN 自动改成 PENDING。
3. 已吸收的 ZL-03 A/B/D、ZL-04 起始基线、NSP-01/02、P19 Peer Backoff、Hotspot Listener Fence、Outbox Eligibility Acceptance、Rescue2 既有选择性吸收成果，不得因来源分支/PR 仍存在而重新开发或重新审计。
4. PR #19 173/173 文件台账已完成；只处理 ledger 指明的剩余差异，保留已接受/替代/拒绝决定。
5. 分支删除/归档必须单独核实唯一价值、PR 引用、CI 证据和文档引用；本快照不授权删除、归档、合并或改分支。
6. 所有新吸收以单一批次完成审查、实现、测试和证据归档；避免多次小提交重复触发 CI。

## 6. 当前工作方向

- 近期项目执行优先级仍以生产权威 `GOVERNANCE_MASTER.md` §3.117、§3.118、最新工作线登记及 `PROJECT_ROADMAP.md` 为准。
- 当前 P0 是 #4029 Test Escape Review 的原始证据映射；Rescue2 ValueError/真实分片复现随后按既定门槛推进。
- PR #19 Stage-0 跨平台候选按 POSIX → Windows server2 → Windows Listener 的顺序逐项审查；不抢占 #4029/Rescue2/综合验收门槛。
- WS-ARCH Python Listener 仅完成静态审计，仍 PAUSED；不得据此开始实现。
- AVD 已有 N1/N2/N4/N5/N6 通过、N3 CI 11/11 的证据；固定 Wi-Fi 双 AVD不能外推 VPN/mobile/Hotspot/STA+AP/OEM/RF。
- 不以本分支快照替代 Stage-0 Exit、真机验收或生产晋级审批。

## 7. 本次核对边界

- Branch API：44 branches；两条主线 HEAD 与 compare 结果如上。
- PR #17/#18/#19 状态已实时查询。
- 本轮只更新 Markdown 治理资产；没有修改 runtime/tests/workflows/schema/build，没有合并 PR、触发 CI、安装 APK、部署或操作设备。
