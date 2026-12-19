# 双仓库分支与 PR 关系快照 — 2026-12-19

> 本文是 2026-12-19 审计快照，不替代实时 GitHub 查询。当前权威状态仍由 `GOVERNANCE_MASTER.md` 维护。所有 SHA、分支数、PR 状态和 CI tested SHA 在恢复操作前必须重新核实。

## 1. 审计基准

- 生产仓库：`shua00/rebackmyphone3`
- 生产权威分支：`feature/lan-p2p-v2-only`
- 本轮审计时生产 HEAD：`3fd17977792e273d9822a66073762afbdc2f658b`
- 本轮开始时分支保护查询：`protected=false`；Rulesets 查询先前为空，传统 Branch Protection 查询权限返回 403。不能描述为已充分保护。
- 本轮盘点分支数量：生产仓库 34；测试仓库 23。此数量是 2026-12-19 快照，不是永久值。

## 2. Recovery / INIT-04 候选链

- `test/lan-multipath-unified-repair-20261213` → `test/lan-p2p-log3776-recovery-20261215`：PR #10 Open/Draft。
- `test/lan-p2p-log3776-recovery-20261215` → `test/zte-init04-ready-gate-20261216`：PR #11 Open。
- PR #12 Closed 且无 GitHub merge record；但 ancestry 比较显示当前 `test/lan-p2p-recovery-init04-integration-20261217` HEAD `e2e72ea1e1b509f35fbc48379a6ec61fa4576908` 同时包含 Recovery 分支 HEAD `08e93...` 与 INIT-04 分支 HEAD `4d0e...`。不能单凭 PR #12 closed 推断 INIT-04 没进入整合分支。
- 整合分支最后一个相关 docs-only 提交 `e2e72ea...` 相对其父 `b8e3a2d...` 只改 `docs/LAN_P2P_4_BATCH_AUDIT_20261217.md`；代码/测试基线没有被该最后提交改变。

## 3. 生产 PR 审计

### PR #13 — Listener retry budget / bulk candidate integration

- URL：https://github.com/shua00/rebackmyphone3/pull/13
- Head 分支：`test/lan-p2p-recovery-init04-integration-20261217`；审计 Head `e2e72ea1e1b509f35fbc48379a6ec61fa4576908`。
- 审计时 base SHA：`a0bfe2146504be6a5561535166476c4a9eb6b7b2`，落后于生产权威 HEAD。
- 169 个 changed files：Android runtime 44、Android/Python tests 89、Python runtime 5、docs 25、workflow 1、build/deployment 5。
- 结论：不是可直接合并的窄修复。应拆成 Android runtime、Android tests、Python runtime/Stage0 tests、build/deployment、docs/evidence 五个独立包，逐包审查。
- 状态/范围恢复时重查；不得整体合并。

### PR #14 — Stage0 three-service E2E

- URL：https://github.com/shua00/rebackmyphone3/pull/14
- Head SHA：`4ac2c6e5b750335f7d2c6c67927da5df53e23819`；changed files 2（workflow + `tests/test_stage0_listener_isolation.py`）。
- Run `50225795258` completed/success，验证该精确 SHA。仅为隔离候选 CI 证据。

### PR #15 — Cross-platform Stage0 faults

- URL：https://github.com/shua00/rebackmyphone3/pull/15
- 当前审计 Head：`4331df0185300fc3ccc3e00cb03c8de0e6f03a29`。
- Run `50282226214` completed/success，tested SHA 为 `da36a6bf371ea9db638de4d018b9bed48cb891fe`，不是当前 Head。tested SHA 到当前 Head 的后续差异是 5 个 docs 文件。
- 该 Run 的 Stage0 gate 仍为 `IN_PROGRESS / NOT PASSED / NOT EXIT`；Armbian 主机重启/systemd gate 延期未执行。不可将 CI success 等同 Stage0 Exit。

## 4. 第三方审计分支

- 分支：`audit/lan-p2p-third-party-package-20261217`
- 审计 HEAD：`068261cc057d0b38012531e5df53e87a7f907a23`，父提交 `215ffc6df3aa0f931f3606e927c5ec7dc6605468`。
- 这是从 INIT-04 整合基线派生的独立审计证据分支，不是 runtime successor。
- U-01 至 U-38、专用 workflows、audit tests、报告和原始材料应分开归档；仅把确认结论摘要/必要回归测试选择性吸收。
- 既有未决交付完整性：01A 原始报告缺失；01C 报告缺首段；05B1/B2 曾仅有 SHA/行数，全文重建未闭环。恢复时重新核对。

## 5. 操作结论

1. 不删除分支；先保留历史、候选、审计证据。
2. 不整体合并 PR #13。
3. PR #14/#15 的 CI 必须绑定各自实际 tested SHA；当前 Head 无对应 Run 时明确写明。
4. Stage 0 未 Exit；Armbian 主机操作按用户决定继续暂停。
5. 生产分支本轮只做文档治理，不触碰 runtime/tests/workflow/build/deployment。
