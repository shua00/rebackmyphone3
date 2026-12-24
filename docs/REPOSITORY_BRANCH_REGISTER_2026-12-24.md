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
| 当前 HEAD | `31ef81a9896ed72b6485607c31e7df300be8baa2` |
| 起始代码基线 | ZL-04 候选 `dfd5f6a4bde551a13501f26799266277e4870f7a` |
| 首批吸收来源 | `test/rescue2-fragment-diagnostics-20261222` @ `a9f2658d8d97df2260a9ef65907be15e0d91f212` |
| 首批最终提交 | `31ef81a9896ed72b6485607c31e7df300be8baa2` |
| 首批差异 | 12 files，+1,442 / -18 |
| 最终 CI | Run #4414 / `51417168227`，精确 SHA；7 success、1 skipped（Android build） |
| Python | 630 tests，1 skipped，全部通过 |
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
| `feature/lan-p2p-v2-only` | `a52c6a1a98a012947f2b860c43a3a75f640b7b89` | 生产权威 |
| `feature/lan-p2p-v2-only2` | `481dc2cf6f9ee31afacbb7760adaeca91b30b939` | 历史功能分支/待核验 |
| `fix/ci-test-lifecycle-races-20261203` | `1244ed339ad1868095702db9e7dffc6b8c4408f6` | 专项修复来源/待去重核验 |
| `fix/dialer-recovery-selfcheck-20261212` | `8d0cc92f41dedbae019b04809571218b535dc84c` | 专项修复来源/待去重核验 |
| `fix/lan-p2p-vpn-path-filter` | `e37b2d71222409f017486196d1f2cbbb99448ecb` | 专项修复来源/待去重核验 |
| `fix/p0-ts-net-01-no-wifi-lease-20261209` | `490da0825dd59d85e8a902634f93ab44e99d81cf` | 专项修复来源/待去重核验 |
| `fix/p0-ts-net-01-primary-ingress-lease-20261203` | `6fec8eb5b8198e57c8f9e1939436fe4f9cd16648` | 专项修复来源/待去重核验 |
| `fix/primary-snapshot-dispatch-20261210` | `a6bf44e941d8e0b01522dce484bb1927d0a96635` | 专项修复来源/待去重核验 |
| `fix/rs-ch-minimal-packages-20261213` | `6e5284898c7672e29bb70506da78d030725d33b6` | 专项修复来源/待去重核验 |
| `fix/source-identity-header-safety-20261213` | `6a927db839ac344a77f39b84e5241a68294ed364` | 专项修复来源/待去重核验 |
| `integration/device-finder-mainline` | `31ef81a9896ed72b6485607c31e7df300be8baa2` | 长期集成主线 |
| `integration/ts-lc-listener-ack-20261209` | `ff6fa9406c40a8c64fb422946ed971764e88e605` | 历史集成来源/待关系核验 |
| `integration/ts-lc-listener-ack-gate-20261209` | `464c0c0846e70a294a3e127058510cdb83aa2642` | 历史集成来源/待关系核验 |
| `integration/ts-reg-03-unregister-cleanup-20261209` | `220a6e532e6568c6e60821011316500b186c797d` | 历史集成来源/待关系核验 |
| `integration/zl03-a-d-20261223` | `5cadabf54fd4ae5dcb345bb9dcf2f920298570b1` | 待选择性吸收（PR #17） |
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
| `test/stage0-cross-platform-faults-20261218` | `4331df0185300fc3ccc3e00cb03c8de0e6f03a29` | 待选择性吸收（PR #19） |
| `test/stage0-three-service-e2e-20261218` | `4ac2c6e5b750335f7d2c6c67927da5df53e23819` | INIT-04/Stage-0 历史来源 |
| `test/startup-ready-instance-isolation-20261212` | `6ee49c9a822b08027cff8c5cfe0e3c96a08ed456` | 专项测试来源/待核验 |
| `test/trackingservice-network-snapshot-extraction-20261212` | `522961efe2b96b35705867580c7d5a2a52cbbe13` | 专项测试来源/待核验 |
| `test/zl03-batch-a-20261223` | `bd45f12aa40428142f24af1d430aad684cda1dbb` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl03-batch-b-20261223` | `bacdec84dbf61071a044c6dcdbada4ec2dd6d220` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl03-batch-c-20261223` | `115451c1ca5c79b323ce59121bd9ffd14a7ee434` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl03-batch-d-20261223` | `41af6b6f623171ed8ae487c341f566802aff999b` | ZL-03 子批次来源（由集成候选汇总） |
| `test/zl04-target-admission-20261223` | `dfd5f6a4bde551a13501f26799266277e4870f7a` | 主线基线来源（B1–B4/B3.1-C） |
| `test/zte-init04-ready-gate-20261216` | `4d0e0a512aff9a8e9eef5051eeaed264c15ad0aa` | INIT-04/Stage-0 历史来源 |

## 5. 下一批吸收队列

1. **INIT-04 / Stage-0（PR #19）**：审查 Core READY 与 LAN Listener READY 分离、启动状态持久化、secondary AP broadcast ingress、Listener path plan、network snapshot/reconcile、三服务进程和跨平台 fault tests。不能用旧版 `TrackingService.java` 整体覆盖当前主线；逐模块移植并补完整 CI。
2. **ZL-03 A–D（PR #17）**：与 ZL-04 有 16 个 changed-path 重叠。保留 ZL-04 B3.1 按需 8-fragment window，不叠加 full per-peer packet cache；逐项评估 worst-case authenticated envelope preflight、Service mixed-target builder tests、FileLogger batch I/O 和 scheduler 语义。
3. **Fragment build observability**：检查 `test/fragment-build-observability-20261222` 的 instrumentation 是否增加常驻线程、定时器、WakeLock 或 idle work；仅保留低资源、可移除、确有诊断价值的部分。
4. **其他旧分支**：对照当前主线逐一检查 unique commits、changed paths、PR/CI/Artifact 与文档引用；先标记已承接/被替代/仍有价值/待查，不凭分支名删除。

## 6. 收敛禁令与验收

- 不把任何测试分支整体覆盖到主线；不以文件数/代码行数代替语义审查。
- 每次吸收独立批次：源 SHA → diff/依赖 → 选入/拒绝清单 → commit → 精确 SHA CI 全 jobs 终态。
- CI 失败保留并修复；不把中间成功或 docs-only 后续 HEAD 当成最终被测 SHA。
- 生产权威分支不日常吸收测试分支；主线不自动晋级。
- 当前没有任何生产 runtime merge、APK install、device deploy 或 E4/E5 验收。
- 不删除/归档任何来源分支，直到其唯一价值、引用和证据均完成核验并按生命周期标准处置。
