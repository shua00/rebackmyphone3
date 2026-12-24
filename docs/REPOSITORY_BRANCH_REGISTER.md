# 双仓库分支关系与归档登记册

> **历史登记册提示（2026-12-19）：** 本文件主体包含 12 月 8 日及 12 月 14 日的历史盘点，旧分支数、HEAD、PR 状态和候选分类均不可作为当前实时事实。最新一次分支/PR 审计快照见 [REPOSITORY_BRANCH_REGISTER_2026-12-19.md](REPOSITORY_BRANCH_REGISTER_2026-12-19.md)；全局状态以 [GOVERNANCE_MASTER.md](GOVERNANCE_MASTER.md) 为准。任何操作前必须重新查询 GitHub 远端，不得只依据本文件历史表格执行合并、删除或归档。

> **实时复核提示（2026-12-08）：** 本文原 §1–§6 是较早的历史快照；最新分支 HEAD、比较关系、树计数、精确 SHA Push Run 与 PR 状态以 §7 为准。测试仓库当前仍为 20 个分支；旧表的分支数量正确，但 HEAD、compare 与部分 CI 快照需按 §7 更新。

> **快照日期：** 2026-12-08（P4-15/P4-16 文档整理前的分支关系盘点快照）。以下 HEAD 与分支数是当时的起点数据；P4-15/P4-16 后生产和测试权威分支均有文档提交推进，未据此更新分支关系图。恢复时必须重新查询实时分支 HEAD、CI、PR 和分支保护；不得把表中旧 HEAD 当作当前 HEAD。
>
> **权威分支：** 生产仓库 `feature/lan-p2p-v2-only`；隔离验证工作分支为测试仓库 `test/ts-net-01-p0-ingress-lease-20261205`。两个仓库的 `main` 均不是当前项目工作权威分支。
>
> **清理原则：** 本登记册只分类，不删除、不重置、不合并任何分支。任何清理操作都必须先检查 PR、CI、提交引用、专题文档和候选证据，并另行获得明确授权。

## 1. 盘点摘要

| 项目 | 生产仓库 | 测试仓库 |
|---|---:|---:|
| 分支数 | 7 | 20 |
| 盘点起点权威 HEAD | `98642e4bfd3fa7b4b0affb55b19cf13386863e21` | `9272da89692e0699427bc60b823d4c8928a257e6` |
| 当前权威分支 | `feature/lan-p2p-v2-only` | `test/ts-net-01-p0-ingress-lease-20261205` |
| 分支保护字段 | 全部分支 false | 全部分支 false |
| 保护规则核查 | Rulesets 查询为空；传统 Branch Protection 查询返回 403，详情未核实 | 本轮未发现启用的分支保护 |

两个仓库的 `main` 在盘点时都只有 38 个文件；生产权威分支有 306 个文件，测试权威分支有 325 个文件。两条 main 都是明显较早的骨架状态，不应作为当前开发或合并目标。

## 2. 生产仓库分支（7）

仓库：[`shua00/rebackmyphone3`](https://github.com/shua00/rebackmyphone3)

| 分支 | HEAD（盘点起点） | 与生产权威分支关系 | Push CI / PR | 分类与处理建议 |
|---|---|---|---|---|
| `feature/lan-p2p-v2-only` | `98642e4` | 当前权威分支 | 当前 HEAD 无 Push Run（本轮为文档提交） | **保留：生产权威。** 所有生产状态与授权以此分支的治理总控为准 |
| `main` | `a0ae132` | diverged；3 commits ahead / 3053 behind；树仅 38 文件 | Run [47116748517](https://github.com/shua00/rebackmyphone3/actions/runs/47116748517) success；PR [#1](https://github.com/shua00/rebackmyphone3/pull/1) Open，head 为生产权威分支、base 为 main | **保留：旧默认分支。** `app/build.gradle` 与权威分支不同，main 缺少当前 diagnostics 可选构建配置；PR #1 不应仅凭 mergeable 状态直接合并 |
| `feature/lan-p2p-v2-only2` | `481dc2c` | 生产权威分支祖先；无独有提交 | Run [45780217731](https://github.com/shua00/rebackmyphone3/actions/runs/45780217731) success | **历史基线。** 当前权威分支已包含其历史；保留供追溯，暂不删除 |
| `archive/rescue2-diagnostics-2026-11-27` | `f610cdb` | 生产权威分支祖先；无独有提交 | Run [45883687354](https://github.com/shua00/rebackmyphone3/actions/runs/45883687354) failure | **历史归档。** 失败是该历史 SHA 的 CI 记录，不代表当前权威分支失败 |
| `fix/ci-test-lifecycle-races-20261203` | `1244ed3` | diverged；4 commits ahead / 219 behind；差异报告涉及 2 个测试文件，但两个文件 Blob 与生产权威分支完全相同 | 当前分支 HEAD 无 Push Run；PR [#2](https://github.com/shua00/rebackmyphone3/pull/2) Closed / Merged | **已合并历史分支。** 文件内容已与生产权威一致；可列为后续归档候选，但先保留以完成 PR/提交引用核对 |
| `fix/lan-p2p-vpn-path-filter` | `e37b2d7` | 生产权威分支祖先；无独有提交 | Run [46119562906](https://github.com/shua00/rebackmyphone3/actions/runs/46119562906) failure | **历史修复分支。** 当前权威分支已包含其历史；失败 Run 不应当作当前失败 |
| `fix/p0-ts-net-01-primary-ingress-lease-20261203` | `6fec8eb` | diverged；共同祖先 `74cce04`；146 commits ahead / 217 behind；17 个差异文件，包含运行时代码、测试和 workflow | Run [47493794802](https://github.com/shua00/rebackmyphone3/actions/runs/47493794802) failure | **需修复/重点审查。** 这是生产仓库分支，不是测试仓库隔离分支；失败涉及测试时间替身缺少 `strftime`。保持只读，不合并、不删除，不把它当作已验收修复 |

### 2.1 生产分支关系结论

- `feature/lan-p2p-v2-only2`、archive、VPN fix 均为当前权威分支祖先；它们不是独立于权威分支的未合并候选。
- lifecycle fix 分支虽然提交图分叉，但其 compare 报告中的两个测试文件 Blob 已与生产权威分支一致，PR #2 已合并。它可以进入后续归档候选清单，但不在本轮删除。
- P0 ingress Lease 分支是唯一包含大规模独有生产运行时代码/测试/workflow 差异的重点分支；CI failure 尚未修复，不能合并。
- `main` 与权威分支差异大且文件规模明显较小。PR #1 保持 Open；不建议在没有明确迁移方案时合并或重置。

## 3. 测试仓库分支（20）

仓库：[`shua00/rebackmyphone3test`](https://github.com/shua00/rebackmyphone3test)

下表的“祖先”指分支 HEAD 是当前 TS-NET-01 隔离分支历史上的祖先，没有独有提交；“分叉”表示存在独有候选提交，不能仅按时间判断已被替代。

| 分支 | HEAD（盘点起点） | 与 TS-NET-01 权威隔离分支关系 | Push CI / PR | 分类与处理建议 |
|---|---|---|---|---|
| `test/ts-net-01-p0-ingress-lease-20261205` | `9272da8` | 当前隔离权威分支 | 当前 HEAD 无 Push Run；Harness 代码 SHA `07aadce` 对应 Run [47982911095](https://github.com/shua00/rebackmyphone3test/actions/runs/47982911095)，7 Jobs success、Android Build skipped | **保留：当前 TS-NET-01 隔离分支。** 不等于生产验收 |
| `test/ts-data-02-log-upload-snapshot` | `a4e74c9` | diverged；53 commits ahead / 216 behind；13 个差异文件 | 当前 HEAD 无 Push Run；代码 SHA `27d242a` 对应 Run [47047132814](https://github.com/shua00/rebackmyphone3test/actions/runs/47047132814) 8/8 success | **保留：独立专题候选。** 日志上传代码/测试仍有多设备、网络切换和现场风险 |
| `test/ts-db-07-python-outbox-bounds` | `85b9472` | diverged；14 commits ahead / 216 behind；8 个差异文件 | 当前 HEAD 无 Push Run；代码 SHA `7a8bf2e` 对应 Run [46855931048](https://github.com/shua00/rebackmyphone3test/actions/runs/46855931048) 8/8 success；Draft PR [#2](https://github.com/shua00/rebackmyphone3test/pull/2) Open | **保留：独立专题候选。** 等待独立审查；不生产同步 |
| `test/ts-lc-01-02-registration-race` | `cb69f75` | diverged；59 commits ahead / 216 behind；13 个差异文件 | 当前 HEAD 无 Push Run；代码 SHA `7d8b510` 对应 Run [47008816846](https://github.com/shua00/rebackmyphone3test/actions/runs/47008816846) 8/8 success | **保留：当前 TS-LC 候选。** 使用 ServiceRegistrationGate；与 registrationLock 旧候选分开 |
| `test/ts-lc-01-02-registration-destroy-race-prod-baseline` | `3e62802` | diverged；19 commits ahead / 216 behind；12 个差异文件 | 当前 HEAD 无 Push Run；历史代码 SHA `d311be6` 对应 Run [46881280116](https://github.com/shua00/rebackmyphone3test/actions/runs/46881280116) 8/8 success；Draft PR [#4](https://github.com/shua00/rebackmyphone3test/pull/4) Open | **保留：旧 registrationLock 候选。** 与当前 ServiceRegistrationGate 实现不同，不得混用测试证据 |
| `test/ts-lc-01-02-registration-destroy-race` | `9a2d106` | diverged；11 commits ahead / 1814 behind；5 个差异文件 | 当前 HEAD 无 Push Run；相关旧 PR [#3](https://github.com/shua00/rebackmyphone3test/pull/3) Closed / Superseded，但 PR head SHA 与当前分支 HEAD 不同 | **历史候选。** 保留以追溯 base mismatch；不可把 PR #3 状态当作当前分支完整状态 |
| `test/ts-listener-01-noop-reschedule-prod-baseline` | `150d523` | diverged；19 commits ahead / 216 behind；11 个差异文件 | 当前 HEAD 无 Push Run；代码 SHA `5812c70` 对应 Run [46883571471](https://github.com/shua00/rebackmyphone3test/actions/runs/46883571471) attempt 2，8/8 success | **保留：独立 Listener 候选。** 真机/OEM 与独立审查仍需单独处理 |
| `test/trackingservice-wifilock-solution-a-2120cef` | `6528930` | diverged；4 commits ahead / 271 behind；4 个差异文件 | Run [46817694652](https://github.com/shua00/rebackmyphone3test/actions/runs/46817694652) 8/8 success；Draft PR [#1](https://github.com/shua00/rebackmyphone3test/pull/1) Open | **保留：独立 WifiLock 候选/验证记录。** 与当前生产文件 Blob 不完全相同，不能仅按旧生产同步记录归档 |
| `test/ts-db-06-storage-pressure` | `cae82b5` | 当前 TS-NET-01 分支祖先；无独有提交 | 当前 HEAD 无 Push Run；实际测试代码 SHA `e17ba9a` 对应 Run [46833148923](https://github.com/shua00/rebackmyphone3test/actions/runs/46833148923) 8/8 success；Run 后 36 个提交仅 docs 变化 | **历史已验证专题分支。** 报告和证据保留；代码历史已进入 TS-NET-01 分支祖先链 |
| `test/trackingservice-ts-test-01` | `da66d7c` | 当前 TS-NET-01 分支祖先；无独有提交 | Run [46825787742](https://github.com/shua00/rebackmyphone3test/actions/runs/46825787742) attempt 2，8/8 success | **历史已验证测试分支。** 代码历史已进入当前隔离分支祖先链 |
| `test/trackingservice-wakelock-ts-res02-fix` | `5fc356c` | 当前 TS-NET-01 分支祖先；无独有提交 | Run [46820903943](https://github.com/shua00/rebackmyphone3test/actions/runs/46820903943) 8/8 success | **历史已验证候选。** 保留证据，不再视为独立于当前隔离分支的未合并候选 |
| `test/trackingservice-wakelock-baseline-3cd9def` | `170424b` | 当前 TS-NET-01 分支祖先；无独有提交 | Run [46818936707](https://github.com/shua00/rebackmyphone3test/actions/runs/46818936707) failure | **失败历史基线。** 保留失败记录，不作为成功证据 |
| `test/trackingservice-wakelock-tsres01-crosscheck` | `64539a7` | 当前 TS-NET-01 分支祖先；无独有提交 | Run [46819761023](https://github.com/shua00/rebackmyphone3test/actions/runs/46819761023) failure | **失败交叉验证分支。** 保留失败记录，不作为成功证据 |
| `test/trackingservice-wifilock-94f7dcda` | `09a711e` | 当前 TS-NET-01 分支祖先；无独有提交 | Run [46806955520](https://github.com/shua00/rebackmyphone3test/actions/runs/46806955520) failure | **失败历史基线。** Solution A 是另一条独立分叉候选 |
| `test/ts-listener-01-noop-reschedule` | `481dc2c` | 当前 TS-NET-01 分支祖先；无独有提交 | 当前 HEAD 无 Push Run | **历史基础分支。** 新的 production-baseline 候选独立分叉，需保留各自证据边界 |
| `archive/rescue2-diagnostics-2026-11-27` | `f610cdb` | 当前 TS-NET-01 分支祖先；无独有提交 | 当前 HEAD 无 Push Run | **历史归档。** 不再是独立候选 |
| `feature/lan-p2p-v2-only`（测试仓库） | `94f7dcd` | 当前 TS-NET-01 分支祖先；无独有提交 | Run [46765399546](https://github.com/shua00/rebackmyphone3test/actions/runs/46765399546) failure | **历史基线。** 不得与生产仓库同名分支混淆 |
| `feature/lan-p2p-v2-only2`（测试仓库） | `481dc2c` | 当前 TS-NET-01 分支祖先；无独有提交 | 当前 HEAD 无 Push Run | **历史基线。** 当前隔离分支已在其历史之后继续演进 |
| `fix/lan-p2p-vpn-path-filter`（测试仓库） | `e37b2d7` | 当前 TS-NET-01 分支祖先；无独有提交 | 当前 HEAD 无 Push Run | **历史修复分支。** 不再是独立候选 |
| `main`（测试仓库） | `bcd2f66` | diverged；2 commits ahead / 2997 behind；树仅 38 文件 | Run [46849601971](https://github.com/shua00/rebackmyphone3test/actions/runs/46849601971) success | **旧默认分支。** 与当前 325 文件隔离工作分支差异极大，不作为测试或生产合并目标 |

## 4. PR 对照

### 生产仓库

| PR | 状态 | Base → Head | 分支登记结论 |
|---|---|---|---|
| [#1 Feature/lan p2p v2 only](https://github.com/shua00/rebackmyphone3/pull/1) | Open / 非 Draft | `main` ← `feature/lan-p2p-v2-only` | 当前权威分支到旧 main 的 PR；不应仅凭 mergeable 状态合并 |
| [#2 Fix flaky Android lifecycle unit tests](https://github.com/shua00/rebackmyphone3/pull/2) | Closed / Merged | `feature/lan-p2p-v2-only` ← `fix/ci-test-lifecycle-races-20261203` | 变更已合并；分支保留至归档检查完成 |

### 测试仓库

| PR | 状态 | Base → Head | 分支登记结论 |
|---|---|---|---|
| [#1 WifiLock Solution A](https://github.com/shua00/rebackmyphone3test/pull/1) | Draft / Open | `test/trackingservice-wifilock-94f7dcda` ← `test/trackingservice-wifilock-solution-a-2120cef` | 独立候选；未关闭审查前保留 |
| [#2 TS-DB-07 Outbox bounds](https://github.com/shua00/rebackmyphone3test/pull/2) | Draft / Open | `test/ts-db-06-storage-pressure` ← `test/ts-db-07-python-outbox-bounds` | 独立候选；等待审查 |
| [#3 TS-LC 旧候选](https://github.com/shua00/rebackmyphone3test/pull/3) | Closed / 未合并 | `feature/lan-p2p-v2-only2` ← `test/ts-lc-01-02-registration-destroy-race` | 已标记 Superseded；保留分支作为历史 |
| [#4 TS-LC registrationLock 候选](https://github.com/shua00/rebackmyphone3test/pull/4) | Draft / Open | `test/ts-db-07-python-outbox-bounds` ← `test/ts-lc-01-02-registration-destroy-race-prod-baseline` | 与当前 ServiceRegistrationGate 候选不同；不混用证据 |
| [#5 Fragment continuation lease](https://github.com/shua00/rebackmyphone3test/pull/5) | Closed / 未合并 | `feature/lan-p2p-v2-only` ← `test/ts-net-01-p0-ingress-lease-20261205`（PR head SHA `0fc9250`） | 旧 TS-NET 候选 PR；当前隔离分支已继续演进至 `9272da8`，PR 不代表最新分支 HEAD |

## 5. 清理分类与建议顺序

### 保留为当前权威/独立候选

- 生产：`feature/lan-p2p-v2-only`。
- 测试：`test/ts-net-01-p0-ingress-lease-20261205`。
- 独立专题候选：TS-DATA-02、TS-DB-07、TS-LC-01/02 当前候选、TS-LC registrationLock 历史候选、TS-LISTENER-01 production-baseline、WifiLock Solution A。

### 保留为历史/归档候选（不再独立于当前隔离分支）

- 生产：`feature/lan-p2p-v2-only2`、`archive/rescue2-diagnostics-2026-11-27`、`fix/lan-p2p-vpn-path-filter`。
- 测试：archive、feature 两条、fix/vpn、TS-TEST-01、WakeLock 三分支、WifiLock baseline、TS-DB-06、旧 Listener no-op 分支。
- 这些分支 HEAD 是当前 TS-NET-01 分支祖先；可在后续做引用/PR/文档依赖检查后，提出归档或删除方案。本次不执行清理。

### 已合并/内容已同步，待归档核查

- 生产 `fix/ci-test-lifecycle-races-20261203`：PR #2 已合并，两个差异测试文件 Blob 与生产权威分支相同。
- 不因 PR merged 就立即删除分支；先检查是否有文档、工作流、外部引用依赖。

### 需修复/重点审查

- 生产 `fix/p0-ts-net-01-primary-ingress-lease-20261203`：146 个独有提交、17 个差异文件、Push CI failure。保持只读，先修测试 Harness/时间替身，再重新审查完整差异和 CI；不自动同步生产。

### 不作为合并目标

- 两个仓库的 `main`：均为 38 文件的旧骨架分支，与当前工作分支差异很大。
- 测试仓库旧 feature 分支的失败 Run 不得当作当前生产权威分支失败。

## 6. 后续清理门槛

1. 先确认分支是否被 Open PR、Draft PR、Issue、Workflow、Release、文档链接或外部自动化引用。
2. 确认当前权威分支是否完整包含该分支所需的代码/测试/文档；仅“是祖先”不自动等于可删除，仍需检查专题证据是否有独立价值。
3. 对独立候选，明确其当前有效性、与生产代码的差异、CI 对应 SHA 和审查状态。
4. 归档时先更新本登记册、专题 README 和证据登记册；需要删除时单独向用户说明具体分支、影响和可恢复方式并取得授权。
5. 不把“无 Push Run”解释为通过/失败；不把旧 SHA 的 CI 结果自动转移到当前 HEAD。
6. 分支保护字段当前均为 false；在任何生产协作合并前，需先重新核实仓库 Rulesets/Branch Protection 权限和实际设置。



## 7. P4-17 全分支实时复核（2026-12-08）

> 本节为 P4-17 分支复核快照，取代 §1–§3 中旧 HEAD/分支数/compare 关系。Compare 基准为生产权威分支 SHA 7f429fa3cd3fb8f6cc1a4823854528fe5657fc86、测试权威分支 SHA b249b99b2ebd41f4360117477e6614497500f333；随后生产仅有本批治理 Markdown 提交，未改动分支拓扑或代码。表内 HEAD/compare 是审计时快照，不是当前实时 HEAD；恢复时重新查询。全部 27 个分支的递归 Git Tree 均 truncated=false。表内文档计数为 Markdown + TXT；不是仓库总文件数。精确 SHA 的 Push Run 未找到时，不代表通过或失败。

### 7.1 生产仓库（7 个分支）

| 分支 | 当前 HEAD | Compare（ahead / behind；差异文件） | Markdown + TXT | 精确 HEAD Push Run | 当前分类 |
|---|---|---|---:|---|---|
| feature/lan-p2p-v2-only | 7f429fa3cd3fb8f6cc1a4823854528fe5657fc86 | 权威基准 | 60 + 5 | 无匹配 Run（本轮 docs-only） | 生产权威分支；PR #1 Open |
| archive/rescue2-diagnostics-2026-11-27 | f610cdbb9767fcce65657cbf178d79ff90b07d0b | 0 / 1949；祖先 | 9 + 4 | Run 45883687354 failure | 历史归档分支；保留失败历史 |
| feature/lan-p2p-v2-only2 | 481dc2cf6f9ee31afacbb7760adaeca91b30b939 | 0 / 2007；祖先 | 8 + 3 | Run 45780217731 success | 历史基线；已进入权威分支祖先链 |
| fix/ci-test-lifecycle-races-20261203 | 1244ed339ad1868095702db9e7dffc6b8c4408f6 | 4 / 356；2 文件 | 54 + 5 | 无匹配 Run | PR #2 Closed/Merged；保留待归档核查 |
| fix/lan-p2p-vpn-path-filter | e37b2d71222409f017486196d1f2cbbb99448ecb | 0 / 1302；祖先 | 14 + 5 | Run 46119562906 failure | 历史修复分支；失败只属于该 SHA |
| fix/p0-ts-net-01-primary-ingress-lease-20261203 | 6fec8eb5b8198e57c8f9e1939436fe4f9cd16648 | 146 / 354；17 文件 | 56 + 5 | Run 47493794802 failure | 重点隔离候选；保持只读，不合并、不同步 |
| main | a0ae1325039e2907eccf7259dfbfc97d493a8e1b | 3 / 3190；compare API 返回 1 个 ahead-side 文件 | 1 + 3 | Run 47116748517 success | 旧默认分支；树共 38 文件；PR #1 base |

### 7.2 测试仓库（20 个分支）

| 分支 | 当前 HEAD | Compare（ahead / behind；差异文件） | Markdown + TXT | 精确 HEAD Push Run | 当前分类 |
|---|---|---|---:|---|---|
| test/ts-net-01-p0-ingress-lease-20261205 | b249b99b2ebd41f4360117477e6614497500f333 | 权威基准 | 54 + 5 | 无匹配 Run（本轮 docs-only） | 当前隔离权威分支；PR #5 已关闭但 PR head SHA 为旧值 0fc9250 |
| archive/rescue2-diagnostics-2026-11-27 | f610cdbb9767fcce65657cbf178d79ff90b07d0b | 0 / 1810；祖先 | 9 + 4 | 无匹配 Run | 历史归档 |
| feature/lan-p2p-v2-only | 94f7dcda038122c973c22e445f2796dd31ead849 | 0 / 344；祖先 | 50 + 5 | Run 46765399546 failure | 历史测试基线；不是生产同名分支 |
| feature/lan-p2p-v2-only2 | 481dc2cf6f9ee31afacbb7760adaeca91b30b939 | 0 / 1868；祖先 | 8 + 3 | 无匹配 Run | 历史基线 |
| fix/lan-p2p-vpn-path-filter | e37b2d71222409f017486196d1f2cbbb99448ecb | 0 / 1163；祖先 | 14 + 5 | 无匹配 Run | 历史修复分支 |
| main | bcd2f66909b7ef1aebe0491cec7ffd999f03bc16 | 2 / 3051；compare API 未返回文件列表 | 1 + 3 | Run 46849601971 success | 旧默认分支；树共 38 文件 |
| test/trackingservice-ts-test-01 | da66d7c17f61f1e0c11ba0542bb67625d591489e | 0 / 313；祖先 | 50 + 5 | Run 46825787742 success | 历史已验证分支 |
| test/trackingservice-wakelock-baseline-3cd9def | 170424bbd0f823dc5bb65814af517c09b175d792 | 0 / 323；祖先 | 50 + 5 | Run 46818936707 failure | 失败历史基线 |
| test/trackingservice-wakelock-ts-res02-fix | 5fc356ccdd54198c8878506b04f91d3dd9a95f96 | 0 / 317；祖先 | 50 + 5 | Run 46820903943 success | 历史已验证修复 |
| test/trackingservice-wakelock-tsres01-crosscheck | 64539a721a4466166c407ee331e4905cbb129e3c | 0 / 320；祖先 | 50 + 5 | Run 46819761023 failure | 失败交叉验证历史分支 |
| test/trackingservice-wifilock-94f7dcda | 09a711e229fd048b061f993f5e2eb769171acae7 | 0 / 325；祖先 | 50 + 5 | Run 46806955520 failure | 失败历史基线；Solution A 独立分叉 |
| test/trackingservice-wifilock-solution-a-2120cef | 65289303b84f140b039f1e53698c20e76eac4da3 | 4 / 325；4 文件 | 50 + 5 | Run 46817694652 success | 独立 WifiLock 候选；PR #1 Draft/Open |
| test/ts-data-02-log-upload-snapshot | a4e74c9e5f53c6b0c1b7b515c117047c5d53bf1e | 53 / 270；13 文件 | 53 + 5 | 无匹配 Run | 独立 TS-DATA-02 候选；Run 47047132814 对应较早代码 SHA |
| test/ts-db-06-storage-pressure | cae82b5e15d6a8a383ca4e97aa3d41d37dc213c0 | 0 / 270；祖先 | 52 + 5 | 无匹配 Run | 历史验证分支；报告保留 |
| test/ts-db-07-python-outbox-bounds | 85b9472b8f121d8dd5d18b2df485c1998cf35add | 14 / 270；8 文件 | 52 + 5 | 无匹配 Run | 独立 TS-DB-07 候选；PR #2 Draft/Open |
| test/ts-lc-01-02-registration-destroy-race | 9a2d1064e8b2b2196da0ecdaf05e74e5b603d903 | 11 / 1868；5 文件 | 9 + 3 | 无匹配 Run | 历史候选；PR #3 Closed/未合并，PR head 与分支 HEAD 不同 |
| test/ts-lc-01-02-registration-destroy-race-prod-baseline | 3e62802247ff7f51f76bd5fe9d91efc51139746b | 19 / 270；12 文件 | 53 + 5 | 无匹配 Run | registrationLock 旧候选；PR #4 Draft/Open |
| test/ts-lc-01-02-registration-race | cb69f75d64d3c46008871e3fd59366669c9559c5 | 59 / 270；13 文件 | 52 + 5 | 无匹配 Run | ServiceRegistrationGate 候选；Run 47008816846 对应较早代码 SHA |
| test/ts-listener-01-noop-reschedule | 481dc2cf6f9ee31afacbb7760adaeca91b30b939 | 0 / 1868；祖先 | 8 + 3 | 无匹配 Run | 历史基础分支 |
| test/ts-listener-01-noop-reschedule-prod-baseline | 150d52398c34f1073310a4a1749429cbc64e52d9 | 19 / 270；11 文件 | 53 + 5 | 无匹配 Run | 独立 Listener 候选；Run 46883571471 对应较早代码 SHA |

### 7.3 当前 PR 快照

| 仓库 | PR | 当前状态 | Base ← Head | 注意事项 |
|---|---:|---|---|---|
| 生产 | #1 | Open / 非 Draft | main ← feature/lan-p2p-v2-only | head SHA 与生产权威 HEAD 7f429fa... 一致 |
| 生产 | #2 | Closed / Merged | feature/lan-p2p-v2-only ← fix/ci-test-lifecycle-races-20261203 | 分支仍保留；不要因合并自动删除 |
| 测试 | #1 | Draft / Open | test/trackingservice-wifilock-94f7dcda ← test/trackingservice-wifilock-solution-a-2120cef | 独立候选 |
| 测试 | #2 | Draft / Open | test/ts-db-06-storage-pressure ← test/ts-db-07-python-outbox-bounds | 独立候选 |
| 测试 | #3 | Closed / 未合并 | feature/lan-p2p-v2-only2 ← test/ts-lc-01-02-registration-destroy-race | PR head SHA 5d7477a...，不等于当前分支 HEAD 9a2d106... |
| 测试 | #4 | Draft / Open | test/ts-db-07-python-outbox-bounds ← test/ts-lc-01-02-registration-destroy-race-prod-baseline | registrationLock 旧候选 |
| 测试 | #5 | Closed / 未合并 | feature/lan-p2p-v2-only ← test/ts-net-01-p0-ingress-lease-20261205 | PR head SHA 0fc9250...，不等于当前隔离分支 HEAD b249b99... |

### 7.4 复核结论与边界

- 当前分支数为生产 7、测试 20；所有 branch API 返回的 protected 字段均为 false。该字段不能替代 Rulesets/Branch Protection 完整核验；传统 Branch Protection 读取权限仍需单独确认。
- 精确 SHA Push workflow 结果只表示该 SHA 是否存在 push 事件 Run。当前生产/测试权威 HEAD 均无精确匹配 Push Run；文档路径过滤下这是预期结果，不应标为 CI success。
- 表中旧 SHA 的成功/失败 Run 只属于该 SHA；对当前分支 HEAD 没有 Run 的，必须写“无精确 HEAD Push Run”，不得把旧 Run 移植为当前 HEAD 结果。
- 分支比较显示的祖先关系、ahead/behind 与文件数用于风险分类，不自动授权删除、重置、合并或同步。保留所有分支，清理需另行授权。
- 当前生产 P0 ingress Lease 分支仍为独立失败候选；不与测试仓库 TS-NET-01 分支混淆，不合并、不同步。


## 7.5 P4-19 恢复时实时 HEAD / CI 复核（2026-12-08）

| 仓库 | 权威分支 | 当前 HEAD | 对 P4-17 基准 compare | Push Run / Check Runs |
|---|---|---|---|---|
| 生产 | `feature/lan-p2p-v2-only` | `7fb3d872681c16d110b055239b636edd8f37e987` | ahead 41 / behind 0；8 个变化文件，全部 Markdown | 无精确 SHA Push Run；Check Runs=0 |
| 测试 | `test/ts-net-01-p0-ingress-lease-20261205` | `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c` | ahead 12 / behind 0；12 个变化文件，全部 Markdown/TXT | 无精确 SHA Push Run；Check Runs=0 |

- 分支数量实时复核仍为生产 7、测试 20，共 27。§7.1–§7.2 是 P4-17 基准快照，§7.5 是本次恢复的 HEAD 快照；不要混用两者。
- 本轮重读的两个权威分支 Git Tree 均未截断。根目录 RDS1 兼容副本的三个 `docs/` 相对链接已修正且目标存在；不再作为待修复项。
- docs-only 变更没有触发匹配 CI；无 Push Run/Check Runs 不代表通过。完整审计边界见生产 `DOCUMENT_AUDIT_REGISTER.md` DOC-032。


## 7.6 P4-19 GitHub 引用与 PR 实时核验（2026-12-08）

- 在 10 份高引用文档中抽取 148 个唯一 GitHub URL：134 个 Actions Run（全部 completed；生产 60 success/4 failure，测试 58 success/12 failure）、7 个 PR、5 个跨仓库文件链接、2 个仓库根链接；详见生产 DOCUMENT_AUDIT_REGISTER.md DOC-033。
- 生产 PR #1 当前 Open/非 Draft，head SHA 已更新为 `aa1d2e317ab2e8fc91890e1551cdce461b0956e2`，与生产权威分支当前 HEAD 一致；PR #2 Closed/Merged。测试 PR #1/#2/#4 Draft/Open，#3/#5 Closed/未合并；#5 PR head SHA 仍旧于测试权威分支 HEAD。
- 本节记录本次实时 PR 快照；§7.3 的 P4-17 PR 表为历史快照，不应将旧 PR head SHA 当作当前值。非 GitHub 外链仍未全量核验。


## 7.7 P4-19 非 GitHub 外链与 PR head 快照（2026-12-08）

- 10 份高引用文档中的 4 个 Android/AOSP 文档 URL 已访问核验；内网地址示例不作为外链。其他专题文档非 GitHub URL 仍待全量扫描。
- 生产 PR #1 在 HEAD `28561e9d8ff46c7eb33aa94072bbfa9149aca551` 时 Open / 非 Draft，head SHA 与当时权威分支 HEAD 一致；生产 PR #2 Closed/Merged。PR #1 会随分支后续提交自动推进，本文记录的是本次核验快照。
- 详见生产 DOCUMENT_AUDIT_REGISTER.md DOC-034；P4-19 仍 OPEN。


## 7.8 P4-19 当前工作范围与 PR/HEAD 快照（2026-12-08）

- 本次更新前生产权威分支 HEAD `88f3966061a87fe0cd74331cc32c1cfe6ad27066`，P4-17 基准 compare ahead 45 / behind 0、8 个变化文件（均 Markdown）；测试权威分支 HEAD `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c`，ahead 12 / behind 0、12 个变化文件（均 Markdown/TXT）。
- 生产 PR #1 Open / 非 Draft，head SHA 与更新前生产 HEAD 精确一致；本次文档提交会同步推进分支与 PR head。生产 Push Run=0、Check Runs=0，docs-only 未触发 CI。
- 全局状态摘要已从 P4-17 旧口径更新为 P4-17/P4-18 完成、P4-19 进行中；详细边界见 DOCUMENT_AUDIT_REGISTER.md DOC-036。§7.1–§7.7 均是各自日期的快照，不应覆盖实时 GitHub 事实。


## 7.9 P4-19 双仓库权威分支实时 HEAD 校准（2026-12-08）

- 生产权威分支 `feature/lan-p2p-v2-only`：本次校准前 HEAD `b583e0b73ef00121da15cd589790d3b270965efc`；生产 PR #1 Open / 非 Draft，head SHA 与该 HEAD 一致。当前文档提交后需重新读取最新 HEAD。
- 测试权威分支 `test/ts-net-01-p0-ingress-lease-20261205`：当前 HEAD `0e652d5f43604fde1fdc48867a7bcc0c0d1b073c`；P4-15 被测代码/测试 SHA 仍为 `0cc3a895...`，P0 服务 Harness SHA 为 `07aadce...`，对应 CI 见 DOC-037。分支 HEAD 的后续文档提交不改变历史被测代码 SHA。
- 两仓库分支数量仍为生产 7、测试 20。§7.1–§7.9 是带日期的审计快照；操作前重新查询 GitHub。

## 7.10 P4-19 双仓库分支目录实时刷新（2026-12-08）

- 本轮重新读取两仓库 Branch API：生产 7 个分支、测试 20 个分支，合计 27 个；未发现分支数量变化。该轮刷新的是分支名/HEAD 列表，不重新声称对 27 个 Tree 做了本轮完整内容审计；此前 27 个 Tree 未截断的核验记录见 P4-17。
- 本次生产登记提交前，生产权威分支 feature/lan-p2p-v2-only HEAD 为 804f795e737be34440b76c22919a9de4229388af；测试权威分支 test/ts-net-01-p0-ingress-lease-20261205 HEAD 为 9e0352f99b7a5d746bb2425e4376eccda85b406c。两者均为 docs-only 后续 HEAD，不是被测代码候选 SHA。
- 生产 PR #1 为 Open / 未合并，head SHA 804f795e737be34440b76c22919a9de4229388af，与登记提交前生产权威 HEAD 一致，base 为 main。
- 两个权威 HEAD 均无精确匹配 Push Workflow Run、Check Runs=0；本轮文档路径未触发 CI，不得标记 CI success。生产提交本身会再次推进生产 HEAD，后续恢复需重新读取。
- 其他 25 个分支在本轮只刷新其分支名/HEAD，不据此重做 compare、PR 依赖或 Tree 内容审计；保留既有分类和清理禁令，任何归档/删除/合并仍需单独授权。
## 7.11 P4-19 最新双仓库权威 HEAD / 分支数快照（2026-12-08）

- Branch API 本轮复核：生产 7 个、测试 20 个，共 27 个分支；未发现分支数量变化。
- 本次登记提交前生产权威分支 feature/lan-p2p-v2-only HEAD：955eb65dbbb100f0f2958c336c14d9a3cf50cd1e。
- 本次登记提交前测试权威分支 test/ts-net-01-p0-ingress-lease-20261205 HEAD：3a68e0d15fb72968e16d01eb7a3be28527ba8981。
- 生产 PR #1 Open / 未合并，head 与登记提交前生产权威 HEAD 一致，base=main。
- 两个权威 HEAD 均无精确 Push Workflow Run、Check Runs=0；本轮相关变更仅为 Markdown，未触发 CI，不表述为通过。本次登记提交将再次推进生产 HEAD，恢复时重新读取。
- 本轮只刷新分支数和两个权威 HEAD；此前 27 个 Tree truncated=false 的完整性证据仍引用 P4-17，不声称本轮重新扫描了全部 Tree。
## 7.12 P4-19 R-08 文档校准后的双仓库 HEAD 快照（2026-12-08）

- Branch API 复核仍为生产 7、测试 20，共 27 个分支。
- 本次总控/分支登记提交前，生产权威分支 HEAD 为 043aaa4cbbf191ee10eb86252f61fd329634aa5f；测试权威分支 HEAD 为 d7462d73185231b90ac50ae5017c3a6f98df5501。
- 生产 PR #1 Open / 未合并，head 与本次登记提交前生产权威 HEAD 一致，base=main。
- 两个权威 HEAD 均无精确 Push Workflow Run、Check Runs=0；本轮仅 Markdown 文档变更，未触发 CI，不表述为通过。
## 7.13 P4-19 文档安全/部署证据校准后的分支快照（2026-12-08）

- Branch API 最新复核仍为生产 7、测试 20，共 27 个分支。
- 本次分支登记提交前生产权威分支 HEAD：3ca8032c1ababf67cc69e1b20e0a11127e850f50；测试权威分支 HEAD：d7462d73185231b90ac50ae5017c3a6f98df5501。
- 生产 PR #1 Open / 未合并，head 与本次登记提交前生产权威 HEAD 一致，base=main。
- 两个权威 HEAD 均为 docs-only 后续提交，无精确 Push Workflow Run、Check Runs=0；未触发 CI，不表述为通过。
- DOC-056 已将 systemd 10s 属性记录降级为未验证；DOC-057 完成 66 份 Markdown/TXT 凭据模式扫描。此前 27 个 Git Tree truncated=false 的完整性证据仍来自 P4-17，不代表本轮重扫所有 Tree。
## 7.14 P4-19 当前审计登记后的权威 HEAD 快照（2026-12-08）

- Branch API 最近复核分支数：生产 7、测试 20，共 27。
- 本次分支登记提交前生产权威 HEAD：c70de1f0e3096f4f39307a3257b6a8a215f9e361；测试权威 HEAD：d7462d73185231b90ac50ae5017c3a6f98df5501。
- 生产 PR #1 Open / 未合并，head 与本次登记提交前生产权威 HEAD 一致，base=main。
- 两个权威 HEAD 均为 docs-only 后续状态，无精确 Push Workflow Run、Check Runs=0；没有触发 CI，不表述为通过。
- P4-19 当前完成项与剩余边界见生产 GOVERNANCE_MASTER.md 3.1、DOCUMENT_AUDIT_REGISTER.md DOC-051～DOC-057。
## 7.15 P4-19 全文路径核验后的双仓库快照（2026-12-08）

- Branch API 最近复核分支数仍为生产 7、测试 20，共 27。
- 本次登记提交前生产权威 HEAD：41907d10c0114bad3465b45a1cbfefdbf1f5d741；测试权威 HEAD：d7462d73185231b90ac50ae5017c3a6f98df5501。
- 生产 PR #1 Open / 未合并，head 与本次登记提交前生产权威 HEAD 一致，base=main。
- 两个权威 HEAD 均无精确 Push Workflow Run、Check Runs=0；仅 Markdown 变更未触发 CI，不表述为通过。
- 文档路径存在性扫描见 DOC-058；66 份文档路径均在生产仓库或明确指定的测试仓库/历史分支中找到。

## 7.16 P4-19 最新权威 HEAD / PR / 分支数校准（2026-12-08）

- Branch API 实时分支数：生产仓库 7 个、测试仓库 20 个，共 27 个。
- 生产权威分支 feature/lan-p2p-v2-only HEAD：42ee618623390fb1c16ea1f1f341d8eedfd13980。生产 PR #1 Open / 非 Draft，head 与当前生产权威 HEAD 精确一致，base=main；PR #2 Closed / Merged。
- 测试权威隔离分支 test/ts-net-01-p0-ingress-lease-20261205 HEAD：b760394db83ca419047be05466fb829c3083eb38。测试 PR #1/#2/#4 Open / Draft；#3/#5 Closed / 未合并。五个 PR head SHA 均不等于当前测试权威分支 HEAD；不能把这些 PR 当作当前隔离分支的状态或成果边界。
- 本节只刷新两个权威分支、分支数量及指定 PR 状态；其他分支仍未在本轮重做逐分支 compare/Tree/PR 依赖审计。不得据此删除或归档任何分支。
- 生产当前 HEAD 后续 docs-only 提交的 Push Run/Check Runs 需按新 SHA 再查；此前 docs-only 提交无匹配 CI，不表述为 CI 通过。详细文档终审状态见生产 DOCUMENT_AUDIT_REGISTER.md DOC-077。


## 7.17 P4-19 剩余专题文档复核后的双仓库实时分支快照（2026-12-08）

- Branch API 实时刷新：生产仓库 7 个分支、测试仓库 20 个分支，共 27 个。
- 生产权威分支 `feature/lan-p2p-v2-only`：`3caa90ad835ce1957d93173f89a904c0766cf006`。
- 测试权威隔离分支 `test/ts-net-01-p0-ingress-lease-20261205`：`b760394db83ca419047be05466fb829c3083eb38`。
- 生产 PR #1 Open / 非 Draft，head 与本次刷新生产 HEAD 精确一致，base=main；PR #2 Closed / Merged。
- 测试 PR #1/#2/#4 Draft/Open，#3/#5 Closed/未合并；五个 PR head 均不等于当前测试权威隔离分支 HEAD。PR 状态不能替代隔离分支状态。
- 本次只刷新分支名称、HEAD、分支数量和五个 PR 状态；没有重新执行全部 27 个分支 compare/独有提交/文档引用/外部依赖审计，不据此授权删除、重置、合并或归档任何分支。
- 生产 HEAD 本次为文档提交前快照；提交后需重新读取最新 HEAD 与 PR head。docs-only 是否触发 CI 以该 SHA 的实际 Workflow/Check Runs 为准，不预称 CI 通过。


## 7.18 2026-12-14 双仓库分支价值筛查与候选归并结论

- 本节是本登记册最新分支价值快照，覆盖 §1–§7.17 中历史数量/HEAD/分类口径；旧快照保留追溯，不可作为当前分支数量或合并建议。
- 本次完整分支目录复核：生产仓库 27 个分支，测试仓库 27 个分支。生产权威分支 `feature/lan-p2p-v2-only` 写入前 HEAD `183dda941ebfed42b3b90edf0788eeea8449b569`；当前 Android unified 候选 `test/lan-multipath-unified-repair-20261213` 最新 HEAD `250692818e6b4a14540401f483d94e634b693565`（相对审计基线 `14384774665ea2c2c122d82b6fde7b9c01d245e6` 增加 6 个 test-only commits）。
- 最终候选 Run #3714 / `49271511176` 精确对应 unified HEAD，10/10 jobs success；Android Artifact `16743166590`（881,920 bytes），Armbian Artifact `16743476169`（123,259 bytes）。Android 三 Service discovery/groupcast、Secondary Listener startup/scheduled discovery、Python、Windows Socket、Linux/Windows 三节点模拟器、Rescue2、Armbian package 全部通过。候选改动仅 `TrackingServiceLifecycleTest.java`，6 个 test-only commits，+439/-0；无 PR、无生产合并。
- **已由 unified 候选承接，不再重复移植：** `fix/p0-ts-net-01-no-wifi-lease-20261209`（Listener admission / Outbox reservation / fragment bitmap）；`test/r-ack-receipt-race-20261210`（ACK Receipt）；`test/r-ack-retry-gate-cleanup-20261210`（Dispatch Gate cleanup）；`test/r-discovery-resource-characterization-20261210`（Snapshot-only rebind）；`integration/ts-lc-listener-ack-20261209`（delayed route ACK Receipt 传递 / no-op retry）；`integration/ts-lc-listener-ack-gate-20261209`（ServiceRegistrationGate）；`integration/ts-reg-03-unregister-cleanup-20261209`（callback unregister cleanup）；`fix/ci-test-lifecycle-races-20261203`（test teardown / worker slot release）；P0 primary ingress lease 分支的有效实现已由 unified 前序批次承接。结论是功能/测试已承接，不代表这些分支整体合并。
- **相对 unified 无独有提交（ahead=0），不需再搬：** `fix/dialer-recovery-selfcheck-20261212`、`fix/primary-snapshot-dispatch-20261210`、`fix/lan-p2p-vpn-path-filter`、`test/lan-ap-path-admission-d-20261213`、`test/lan-multipath-acceptance-b-20261213`、`test/lan-multipath-runtime-c-20261213`、`test/network-refresh-idempotency-20261212`、`test/primary-snapshot-base-20261210`、`test/init-b01-b12-fault-injection-20261212`、`test/startup-ready-instance-isolation-20261212`、`test/trackingservice-network-snapshot-extraction-20261212`。
- **保留独立 Python 交付候选：** `fix/rs-ch-minimal-packages-20261213` 有独立组件身份、RS/CH 最小包、manifest/hash、可复现归档和隔离启动/Ready/SIGTERM/端口释放验证；Run #3561 / `49088120286` success。不得整体 merge 到 Android unified。其继承的 `fix/source-identity-header-safety-20261213` 不需另立重复工作线。
- **保留独立 Stage 0 证据：** 测试仓库 `candidate/ts-net-01-server2-ip-provenance-20261209` 的 UDP provenance、stale target、batch report publication 证据不属于 Android unified；`test/ts-db-07-python-outbox-bounds` 保留审计材料；`test/ts-lc-01-02-registration-destroy-race` 与 `test/ts-net-01-consolidated-runtime-20261209` 作为历史证据，不整体合并。
- 后续策略：停止旧 Android 分支吸收；只在 unified 候选开展整体回归准入审计。所有分支保留，不删除、不重置、不合并；若后续出现新独有提交，必须重新 compare 和 patch 审计后才决定是否吸收。


- 后续证据边界：broadcast-style 测试用同一 nonce 分发到两个 UDP 端口，Secondary Path 使用本机接口地址单播目标；这些不是物理 L2 broadcast / STA-AP OEM 验收。Run #3711 的共享 Preferences 测试夹具问题由 per-Service isolated namespace 修正；Run #3713 attempt 1 的 Maven Central HTTP 429 由同代码 rerun attempt 2 通过。后续审计不得重复筛查已记录的旧分支，也不得把这些 loopback UDP 结果提升为真机验证。


## 7.19 2026-12-19 历史登记册状态声明

- 本文件中 §1–§7.18 的历史数量、HEAD、PR 状态、ahead/behind、候选分类和清理建议均按各自日期理解；尤其 §1 的生产 7 / 测试 20 及 §7.18 的生产 27 / 测试 27，不能代表 2026-12-19 当前数量。
- 2026-12-19 的分支目录盘点为生产 34、测试 23；权威生产分支在本轮审计起点 HEAD 为 `3fd17977792e273d9822a66073762afbdc2f658b`。完整审计快照、PR #13～#15、tested SHA 与 Stage 0 边界见 [REPOSITORY_BRANCH_REGISTER_2026-12-19.md](REPOSITORY_BRANCH_REGISTER_2026-12-19.md)。
- 最新生产权威 HEAD 由 [GOVERNANCE_MASTER.md §3.47](GOVERNANCE_MASTER.md#347-2026-12-19-治理快照校准与暂停工作续接入口) 维护；不得将本文件的旧快照覆盖总控。
- 本文件保留历史审计细节供追溯，不再承担当前分支目录的实时登记职责。未来需要新的分支盘点时，新增带日期的快照并更新总控链接，不要无日期覆盖旧历史。
