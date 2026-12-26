# Device Finder 分支继承关系图与渐进收敛路线（2026-12-26）

> 状态：第一版结构化路线图（基于既有 44 分支谱系/差异盘点；不是 44 分支全量增量审计，也不是合并授权）。
> 集成基线：此前代码审计基线 `69a035faad62d96dd06499d46d29d7de0b2d80d0`；当前 Integration 文档 HEAD 已推进到 `68d0de93265748a88fccc4115b5e37dd9c18fb68`。两者之间为 docs-only 更新，功能/代码差异仍以 69a 基线及后续明确记录为准。
> 生产权威：`feature/lan-p2p-v2-only`。本路线仅面向 `integration/device-finder-mainline`。

## 1. 目的与方法

采用 Branch Lineage-First Audit & Small-to-Large Convergence：
1. 先依据 Git ancestry、merge-base 和已登记 compare 结果建立分支谱系；
2. 完整继承的分支不重复审查已覆盖历史，只审查相邻节点独有增量；
3. 按独有功能规模、耦合度、依赖和风险，而非简单按提交总数排序；
4. 从小型、独立、可验证的增量逐步推进到更完整、更大型的后继分支；
5. 分支继承只缩小审计范围，不构成代码质量证明或合并批准；
6. 每项功能分别选择性处置，不整分支合并。

## 2. 当前事实基线

- GitHub 远端分支列表刷新结果：44 个分支，和累计台账登记数量一致。
- 44 个分支的名称、历史 HEAD、相对旧 integration 基线的 ahead/behind、merge-base、changed-file 数量见累计台账 §10；该表是既有 2026-12-25 谱系快照，不把旧 SHA 伪装成当前 HEAD。
- 当前 Integration HEAD：`68d0de93265748a88fccc4115b5e37dd9c18fb68`。
- 既有代码审计基线：`69a035faad62d96dd06499d46d29d7de0b2d80d0`。其后更新为审计文档，不改变 runtime 审计基线。
- 当前远端分支数刷新只确认数量与分支名快照；本轮未对全部 44 分支重新计算 compare，因此不宣称完成 44 个最新 HEAD 的全量 currentization。
- 44/44 初始谱系盘点完成 ≠ 44/44 独有功能审计完成。

## 3. 继承关系图（已登记谱系）

### A. INIT-04 / Stage-0 主链

```text
test/zte-init04-ready-gate-20261216
  -> test/lan-p2p-recovery-init04-integration-20261217
  -> test/stage0-three-service-e2e-20261218
  -> test/stage0-cross-platform-faults-20261218
```

已登记精确关系：INIT-04→Recovery 54 commits；Recovery→Three-Service 2 commits；Three-Service→Cross-Platform 39 commits。Cross-Platform 是这条线的最终演进审查入口；前三个节点保留阶段性独有增量和证据，不作为四个互不相关的整分支候选。Cross-Platform 与当前 integration 是分叉候选，不是当前 integration 的祖先。

### B. Primary Snapshot / Multipath 主链

```text
test/primary-snapshot-base-20261210
  -> fix/primary-snapshot-dispatch-20261210
  -> test/network-refresh-idempotency-20261212
  -> test/lan-multipath-acceptance-b-20261213
  -> test/lan-multipath-runtime-c-20261213
  -> test/lan-multipath-unified-repair-20261213
  -> test/stage0-cross-platform-faults-20261218
```

`test/lan-ap-path-admission-d-20261213` 是 Unified Repair 的前序谱系节点。该线只选一个最终语义入口做完整审查；中间节点只在需要定位功能首次引入、判断增量大小或恢复阶段性证据时回看。不要重复搬运已被后续版本演进的旧实现。

### C. B01 / Startup 主链

```text
test/init-b01-b12-fault-injection-20261212
  -> fix/dialer-recovery-selfcheck-20261212
  -> test/startup-ready-instance-isolation-20261212
  -> test/trackingservice-network-snapshot-extraction-20261212
  -> test/lan-p2p-log3776-recovery-20261215
  -> test/stage0-cross-platform-faults-20261218
```

以 Cross-Platform 为最终演进入口，按功能首次引入点和后续演进差异分批处理。B12 已有明确测试结论；不重新审查其已完成部分。Dialer Recovery UX 是独立可选项，不应与 Listener/Path 核心吸收捆绑。

### D. Build Identity / Header Safety 线

```text
fix/source-identity-header-safety-20261213
  -> fix/rs-ch-minimal-packages-20261213
```

前者是后者祖先（45 commits）。以 RS/CH final 为最终审查入口，拆成 identity、minimal package、Header Tool、ADB batch 等独立功能批次。F54/F56/F57 安全问题未闭环前不吸收对应实现。

### E. 平行分支（不得假设被上述主链继承）

- `fix/p0-ts-net-01-primary-ingress-lease-20261203`：与 Cross-Platform 平行分叉；保留 F48–F51 等独有增量。Cross-Platform 具备部分相似语义，不代表完整继承。
- `test/r-discovery-resource-characterization-20261210`：与 Unified Repair/Cross-Platform 平行分叉；部分 Snapshot/Primary 语义在 Cross-Platform 重实现，但不是完整 ancestry。
- `test/zl03-batch-a/b/c/d-20261223`：各批次不能仅凭名称推断为 PR #17 的线性后继；分别按当前主线差异处置。Batch A 只留 F60 test-only；B/D 已被演进实现覆盖；C 不吸收。
- `integration/rescue2-fragment-899-regression-20261225`：PR #21，单一测试增量 F61，独立于运行时分支吸收。
- `test/fragment-build-observability-20261222`：独立 timing/WakeLock 候选；timing 可适配评估，WakeLock 延期。
- P0 no-WiFi、R-ACK、TS Listener Gate、Rescue2 Diagnostics、PR20 等按台账标记为已存在/已合并/被替代，不重新排成待吸收分支。
- Audit 分支是审计资产，不是整体吸收候选；archive、main、feature2、VPN filter 等历史/祖先分支不产生新吸收动作。

## 4. 44 分支按谱系归组（索引）

完整 44 项历史 HEAD 和 disposition 以累计审计台账 §10 为唯一细节表。本节只做路线索引，避免复制两份易漂移的 SHA 清单。

| 分组 | 分支 |
|---|---|
| 历史/祖先/无需吸收 | archive/rescue2-diagnostics；feature/lan-p2p-v2-only2；fix/lan-p2p-vpn-path-filter；main；test/zl04-target-admission |
| 生产/集成基线 | feature/lan-p2p-v2-only；integration/device-finder-mainline |
| INIT-04 / Stage-0 | test/zte-init04-ready-gate；test/lan-p2p-recovery-init04-integration；test/stage0-three-service-e2e；test/stage0-cross-platform-faults |
| Primary Snapshot / Multipath | test/primary-snapshot-base；fix/primary-snapshot-dispatch；test/network-refresh-idempotency；test/lan-multipath-acceptance-b；test/lan-multipath-runtime-c；test/lan-multipath-unified-repair；test/lan-ap-path-admission-d |
| B01 / Startup | test/init-b01-b12-fault-injection；fix/dialer-recovery-selfcheck；test/startup-ready-instance-isolation；test/trackingservice-network-snapshot-extraction；test/lan-p2p-log3776-recovery |
| P0 / Listener parallel | fix/p0-ts-net-01-primary-ingress-lease；fix/p0-ts-net-01-no-wifi-lease |
| Build Identity | fix/source-identity-header-safety；fix/rs-ch-minimal-packages |
| ZL03 | integration/zl03-a-d；test/zl03-batch-a；test/zl03-batch-b；test/zl03-batch-c；test/zl03-batch-d |
| R-Discovery / ACK / Listener | test/r-discovery-resource-characterization；test/r-ack-receipt-race；test/r-ack-retry-gate-cleanup；integration/ts-lc-listener-ack；integration/ts-lc-listener-ack-gate；integration/ts-reg-03-unregister-cleanup；fix/ci-test-lifecycle-races |
| Rescue2 / PR test | integration/rescue2-receive-regression；integration/rescue2-fragment-899-regression；test/rescue2-fragment-diagnostics |
| 其他独立候选 | audit/lan-p2p-third-party-package；test/fragment-build-observability；fix/dialer-recovery-selfcheck |

> 注：上表是分组索引，某些分支具有跨主题关系；44 项的准确唯一清单以 §10 为准。重复出现的主题归类不代表增加分支计数。

## 5. 小到大收敛建议顺序

以下是审查/吸收候选顺序，不是自动实施或合并授权。

### Stage 0 — 已完成成果排除，先清理候选池

- 不重复：P19 三项、NSP-01/02、ZL-03 A/B/D、ZL-04 B1–B4/B3.1-C、BATCH-AVD-01、PR #20、Rescue2 Fragment Diagnostics。
- 不重复搬运已在 integration 的 ServiceRegistrationGate、ACK Receipt 核心、当前 Fragment PayloadCache/WindowBuilder、OutboxWakePlanner、FileLogger 等演进实现。
- 先把已完成、已替代、已否决和未审查的状态从候选池分开。

### Stage 1 — 小型独立增量（优先形成首批）

1. **F60 — ZL03 Batch A Store race test-only**：仅补 ACK 在 build admission 后、attempt reservation 前到达的精确竞态测试；不搬运 Batch A runtime。
2. **F61 — PR #21 899-byte chat.fragment test-only**：只考虑测试增量；先补 G-M26（invalid packet 使用唯一 message_id，并断言无 ACK、无 Inbox row、随后合法包仍成功），排除分支专属 workflow filter。PR #21 仍需独立用户批准后才吸收。
3. **P0 F48–F51**：从平行 P0 Primary Listener 分支只提取当前 Cross-Platform 与 integration 均缺失的独立行为；不要 cherry-pick 146 commits 或替换 TrackingService 整文件。F48–F51 的依赖是完整 Path Plan/Primary Admission/Listener Lease 语义；按一个可验证的 Listener contract 子批次组织。
4. **小型测试补充**：从已审计的 P0/Fragment/ACK 候选中，仅挑与当前主线接口兼容、可单独验证的测试意图；先确认未被现有测试覆盖。

### Stage 2 — 中型基础功能线（逐项推进）

1. **B01 / Startup / Ownership**：以 Cross-Platform 最终入口为参考，复用 B12 已确认成果；只处理当前缺失的 Owner fence、启动失败恢复、READY/STARTING 和 Snapshot-only rebind 增量。
2. **Primary Snapshot / Multipath**：按 coherent snapshot → PathSet conflict isolation → Primary selection/fingerprint → Admission → listener rebind 的依赖顺序；旧中间分支不重复审查，聚焦最终演进实现与当前主线差异。
3. **Fragment ACK/Retry**：在当前 Path A→B 真实发送路径上处理 U10 selective-hole/duplicate ACK bitmap progress、U11 attempt reservation identity、U12 quota fairness；不覆盖已完成 ACK Receipt 核心，不破坏 timeout-tail recovery。

### Stage 3 — 大型跨模块集成分支

1. **Cross-Platform / PR #19 Stage-0**：作为多条继承链的最终集成入口，按 Stage 2 已稳定的功能逐项提取；不整体合并 173 files/1407 historical commits。
2. **Python Recovery / Endpoint Authority**：先解决 U39 observation provenance、U28 atomic Peer/Path/Lease snapshot 与 send authorization，再做 deadline/event worker、Stop Event、service lifecycle 和 port/DB isolation。保持窄组件接口，不把复杂度堆入 TrackingService。
3. **Three-service E2E**：等运行时配置/生命周期 seam 可控后，组合 proxy/shared DB/378-517 fragments/rescue2 reverse send/all-service graceful shutdown。

### Stage 4 — 独立安全/运维工作线

1. Build Identity：先 F54 dependency closure 与 symlink integrity，再选择性吸收 identity/minimal package。
2. Header Tool：先修 F56 backup-root symlink escape 和批量写入 rollback。
3. ADB batch：F57 token host validation、下载/ZIP 解压资源上限未解决前不吸收。
4. Diagnostic Bundle：最后处理，前置条件为脱敏、容量、上传 consent、失败隔离和内存边界。

## 6. 当前推荐首批

**推荐先进入 F60 + F61 + P0 F48–F51 的“候选适配审查批次”，但不把三者混成一个代码提交。**

- F60/F61 是小型 test-only 增量，可先单独核对当前测试接口和 G-M26；是否吸收需用户批准。
- P0 F48–F51 是小于 Cross-Platform 的独立 runtime delta，但必须先明确 Path Plan/Listener Admission 前置条件和逐项测试；不建议现在直接 cherry-pick。
- 若目标是尽快推进 runtime 功能，P0 F48–F51 是第一条值得继续的实现审查线；若目标是先建立最小安全吸收闭环，先完成 F60/F61 测试候选审查。

## 7. 尚未完成与风险边界

- 44 分支最新 HEAD/compare 快照尚未全量 currentize；本轮刷新了分支数量和名称，但没有重算 44 个 compare。
- B01、Multipath 两条继承链的所有相邻节点 ahead/behind 数字尚未在本版逐对重算；沿用既有台账谱系结论。
- 仍未完成全部 44 个独有增量审计；特别是 Cross-Platform 173-path currentization/PR19、U39/U28/Python Worker、P0 F48–F51 的当前基线适配仍有工作。
- Stage0 仍不是 Exit；WS-ARCH 仍 PAUSED。
- 本路线不批准 PR merge、runtime 修改、部署或生产同步。

## 8. 下一接续点

下一步先做 **P0 F48–F51 的最小独有增量切分和依赖核实**，同时将 F60/F61 保持为独立 test-only 候选。先复核当前 integration 的 Path Plan/Primary Admission/Listener Lease 入口与 P0 对应方法，再形成按功能的适配清单、测试矩阵和建议批次。不要重新审计 P0 的 146 个提交，不要重新审计 Cross-Platform 的全部 1407 个提交，不要重做已完成的 P19/NSP/ZL03/ZL04/BATCH-AVD-01/PR20。


## 9. Current execution order after F50 closeout (2026-12-26)

This section supersedes the older Stage 1/Section 8 suggestion that treated F49 as the next P0 slice and presented F60/F61 as the immediate first absorption batch.

1. **F50 is complete at CI/AVD evidence level**: Build 51901351299 and E4 Gate 1 51905571090 succeeded on the exact recorded SHAs. Do not repeat F50 tests without a changed runtime or a concrete regression.
2. **P0 Primary Listener next review target**: F51 failure accounting first, with F46 Thread.start failure recovery, F47 pre-start generation handoff, and F07 replaceable retry scheduler treated as a dependency-connected lifecycle contract. First currentize against the latest Integration source and build the race matrix; no runtime edit until the relevant slice is explicitly authorized.
3. **Feature convergence remains the main program objective**: use the 44-branch genealogy and completed delta audits; advance independent, low-coupling slices where prerequisites are satisfied, but let dependency/risk override size. Do not repeat inherited historical audits or absorb whole branches.
4. **F48 remains downstream** of complete PathPlan/Primary Admission; no pathless or incomplete-plan Listener.
5. **F60/F61 stay separate test-only candidates** and do not block the P0 runtime review. F61 requires G-M26 and separate approval for PR #21.
6. **Stage-0/Cross-Platform** remains long-term: PR #19 173-path currentization, U28/U39 endpoint authority, Python recovery lifecycle and three-service E2E gaps remain open. WS-ARCH PAUSED; Stage-0 NOT EXIT.
7. #4029 and Rescue2 authentication/ValueError remain separate issue tracks but are not the current top-priority gate for feature convergence, per latest user decision.

Batch discipline: one cohesive implementation batch, one consolidated commit, all required CI jobs to terminal, then dual AVD and necessary device evidence; update authoritative docs and handoff at each state change.


## 10. P0 lifecycle feature delta after F50 (2026-12-26)

The P0 branch is still a parallel candidate, not a merge target. Current comparison against Integration reports merge-base 74cce04635644a6e783254684bf1a93cfd835304, P0 ahead 146 / behind 1382, and 17 changed paths.

- F49 and F50 are already integrated and verified at CI/AVD level; do not absorb those historical implementations again.
- Remaining P0 feature deltas for review are F51 failure accounting, F07 replaceable retry callback, F46 Thread.start failure recovery, and F47 pre-start generation handoff.
- Integration currently checks stop intent after its own revoke, uses an anonymous Handler retry callback, rethrows Thread.start failure, and can return from pre-start failure without generation re-admission.
- P0 contains a 12-case Python static contract suite, but deterministic Java race tests for these lifecycle cases were not found. Backoff arithmetic tests alone do not prove listener lifecycle wiring.
- Adapt only feature slices; preserve Integration's F50 owner-aware MulticastLock identity and current Path/Lease/Generation architecture.
- Next step: dynamic race-test design and test seam review, then smallest independently verifiable implementation proposal. No whole-branch cherry-pick, no TrackingService whole-file replacement, no runtime authorization.


## 11. Current branch-convergence state after F02 closeout (2026-12-26)

F51/F07 and their prerequisites F46/F47 are closed on Integration. The next Primary Listener convergence sequence is now:

1. **F02 complete PathPlan / Primary Admission — CLOSED** at Integration HEAD `7714233479a1bffafa74f63fbaf60b3b2e076f89`. A complete snapshot readiness bit and a pure admission policy prevent modern pathless/incomplete-plan Listener starts. Both trigger and direct start entry enforce the gate.
2. **Optional AP ambiguity preservation — NEXT bounded slice.** P0 `LanTransferPathSet` currently differs by a small behavior: ambiguous optional unrepresented AP candidates should be dropped when at least one validated Android Network/STA path already exists; if no validated Android path exists, remain fail-closed. Do not copy the whole P0 branch.
3. **F48 absent-primary event wake — AFTER AP ambiguity slice.** On complete non-empty PathPlan publication, wake an absent primary from Wi-Fi path refresh (including unchanged Wi-Fi fingerprint) and hotspot/tethering callbacks. No polling or timer. Keep wake gated by `lanChatPathPlanReady` and a concrete planned primary.
4. F60/F61 remain separate test-only candidates; F61 still requires G-M26 and separate approval for PR #21. #4029/Rescue2 and Stage-0 remain separate/later tracks.

Final Build Run #4658 (`51930618638`) passed 10/10 jobs on the final Integration SHA; 689 Android tests and 639 Python tests passed. Dual-AVD direct UDP and process/SQLite isolation passed. Gate 1 #151 (`51930163000`) passed on the same `TrackingService.java` Blob; the intervening commit changed only a test fixture. See currentization review §13 and Workstream Register §30.

Do not mark F48 complete from F02 readiness alone. Do not merge whole P0 branch or re-audit inherited code.


## 12. Current branch-convergence state after optional AP ambiguity closeout (2026-12-26)

The optional AP ambiguity slice is now CLOSED at Integration SHA `096304116174fda58b6045943db47a84204f9926`. The path-set selector retains already validated Android Network/STA paths when multiple optional unrepresented candidates are ambiguous, discards those optional candidates, and remains fail-closed when no validated Android path exists. Cellular/VPN-only inputs still produce no LAN path.

Evidence: Build #4659 (`51931712460`) 10/10 jobs success; 691 Android tests and 639 Python tests pass; final-SHA dual-AVD direct UDP, API30 process/SQLite isolation and E4 Gate 1 #152 (`51931712342`) pass. Gate 1 confirms long-message delivery/durable ACK, N1 Wi-Fi loss/recovery and N2 three-cycle callback-burst stability with one Listener/Lease/Network after each settled cycle.

**Next and only next P0 slice: F48 absent-primary event wake.** With F02 complete-plan admission and optional AP ambiguity handling closed, wake an absent Primary Listener only when a complete non-empty PathPlan becomes available. Cover Wi-Fi fingerprint-unchanged, Wi-Fi path appearance, hotspot/tethering callbacks, no-primary startup, and already-listening no-duplicate behavior. Preserve F02 readiness and F50/F51/F07 lifecycle ownership. No polling, timer, scan, recurring retry or second scheduler.


## 13. F48 event wake closed; F49 is next (2026-12-26)

F48 is CLOSED on Integration tree SHA `9ae0754b390a6b61a4a3ffb1cbba482048b58d4c`. After complete PathPlan refresh, unchanged STA fingerprint, hotspot/tethering and explicit user-refresh events can wake an absent Primary. The helper requires F02 readiness plus a concrete primary; the trigger preserves the existing F07 retry identity and does not bypass pending backoff. Build #4661: 10/10 jobs success, 694 Android tests and 642 Python tests pass; dual-AVD direct UDP, process/SQLite isolation and Gate 1 #153 pass.

**Next: F49 HTTP/report and LAN Listener decoupling.** The P0 branch removes an unrelated `triggerRescueListener()` call from HTTP/report failure handling. Audit the exact `sendReport()` failure path and retain report/remote-config retry. The change should not touch F48 event wake, F02 Admission or F07 retry. This is the final small P0 independence slice before broader branch queue refresh. Do not merge the P0 branch wholesale.


## 14. P0 Primary Listener selective absorption complete; F60 is next (2026-12-26)

F49 is already satisfied on Integration: sendReport() contains no triggerRescueListener() call; report retry and remote-config refresh remain. One 11-line Python source contract now protects this invariant. Build #4662 completed with 9 success and the Android Build job skipped by change detection; Python 643 tests, dual-AVD direct UDP and API30 process/SQLite isolation passed. Android unit suite and Gate 1 evidence remain valid from #4661/#153 because the runtime Blob is identical.

**P0 selective absorption status:** F49 no-op verified; F50 exact-owner lock semantics preserved; F51/F46/F47/F07 and F48 closed; F02 admission and optional AP ambiguity prerequisites closed. No remaining identified P0 Primary Listener runtime delta from this candidate branch is queued.

**Next:** audit F60 (test/zl03-batch-a) as a separate test-only candidate. Verify branch ancestry/merge-base and compare only its incremental Store race test. Do not absorb runtime code. F61 (PR #21) remains separate and requires G-M26 plus separate explicit approval. #4029/Rescue2 remain separate/later tracks.



## 15. F60 ZL03 Batch A Store race test absorbed; CI topology stabilized (2026-12-26)

F60's narrow Store race delta is CLOSED on Integration SHA `31d638f28cf1848dab9d59297be9d14d8657c959`. Only `LanChatStorePersistenceTest.java` changed for the Store behavior (+39 lines): ACK committed between target build admission and attempt reservation rejects a new datagram; ACK committed after reservation does not retroactively revoke that already-reserved datagram but blocks subsequent attempts. No production Java copied.

Build #4665 / Run `51938729455`: 10/10 jobs success. Android unit task, Debug/Release build, API30 independent process/SQLite, Python, Rescue2 model, Linux/Windows simulator, Windows socket binding and dual-AVD direct UDP passed. Final dual-AVD evidence includes association to Netsim AndroidWifi, distinct active Wi-Fi Network IDs 100/101, dynamic fwmark validation on each wlan0, bidirectional ping and actual UDP echo at both endpoints.

The two earlier dual-AVD failures were CI topology/setup defects, not Store runtime failures: one assumed fixed Network ID 100; the next exposed cold-boot clients that scanned but did not associate. Workflow-only corrections now derive fwmark from active netId, explicitly request one-shot association to the known-open Netsim AP, and capture full connectivity state on address acquisition failure. No fake IP, relaxed route assertion, product runtime modification or extra product activity.

Energy/maintenance assessment: +39 test lines; workflow-only harness repair. No production thread, timer, polling, scan, listener/socket/MulticastLock lifetime or idle network activity added. No idle-power measurement.

**Next:** refresh the F60 candidate branch and ancestry to see whether any other independently scoped F60 increment remains. F61/PR #21 stays gated by G-M26 and separate approval; no branch-wide absorption.


## 16. F60 final-SHA CI and evidence verification — 2026-12-26

The earlier section 15 closeout on `31d638f` is superseded by final tested Integration SHA `1a05bd5acab04a2133bc43f5a2c20a8e1a883a37`. Build #4666 / Run `51939473037` completed **10/10 jobs success** on that exact SHA.

- Android unit report artifact `17909270369`: 695 tests, 0 failures, 0 errors, 0 skipped. Debug/Release build passed.
- Python validation: 643 tests, one skipped, successful.
- API30 process/SQLite isolation passed: separate service processes/independent ledgers, and completed Inbox recovery across receiver-process death with a fresh service epoch.
- Dual-AVD direct UDP: sender `10.0.2.17`, receiver `10.0.2.16`; each instrumentation side passed one test; logs prove actual request/echo with `SENDER_ECHO_OK` and `RECEIVED_AND_ECHOED`. Active Wi-Fi netIds 100/101, wlan0 routes and dynamic fwmark policy checks passed.
- Test-only precision change: reservation timestamp is compared against `beforeAttempt` captured immediately before `markAttempt`; no production Store code changed.
- ZL03 Batch A branch-wide merge remains explicitly rejected: ancestry and review show separately scoped runtime work beyond F60. Only the narrow Store race coverage was selected.
- Energy: no new product timers, polling, scans, workers, sockets, listeners, multicast locks or idle network traffic. One-shot Wi-Fi association is emulator harness setup only. No idle-power measurement.
- Production runtime remains untouched; no promotion, deployment, installation or real-device acceptance.

**Next:** refresh candidate ancestry/workstream queue and select the next independent bounded batch. F61/PR #21 remains behind G-M26 plus separate approval.


## 17. F61 / PR #21 audited; G-M26 remains a hard pre-absorption gate (2026-12-26)

PR #21 remains OPEN and unmerged. Candidate branch comparison against current Integration: one commit ahead, 172 behind; merge base `69a035faad62d96dd06499d46d29d7de0b2d80d0`. Net delta: `tests/test_rescue2_udp_listener_integration.py` (+35/-4) and `.github/workflows/build.yml` (+1). This is a narrow test/workflow change, but not a safe branch-wide merge.

The candidate extends the real UDP listener test to a schema-valid authenticated 899-byte `chat.fragment`, validates fragment/final ACKs, mutates HMAC, observes authentication rejection, and proves a subsequent valid fragment is accepted. However, the invalid packet is made by mutating the valid packet and therefore keeps the same `message_id`; the test does not explicitly assert absence of ACK or absence of a persisted Inbox row for a distinct invalid ID. It therefore does not satisfy G-M26. Current Integration's prior 899-byte bad-HMAC test has the same evidence gap.

**G-M26 required proof:** distinct message_id on invalid packet; bounded assertion that neither fragment ACK nor chat ACK is emitted; database assertion that no Inbox/received-message row exists for that invalid ID; then a subsequent valid packet succeeds and is acknowledged/stored. This must be validated as a separate isolated gate. PR #21 absorption requires a further separate explicit approval after G-M26 passes.

No runtime/protocol behavior change, Production modification, deployment, or device operation is authorized by this audit.


## 18. F61 G-M26 isolated negative-ingress proof passed; PR #21 still held (2026-12-26)

The isolated G-M26 branch `test/f61-gm26-no-ack-inbox-20261226` passed Run #4668 at SHA `51cc84666e392b1f69bf3fdddff6941dfff93196`. Run #4668 reached terminal state: 9 jobs success and one path-gated Android build job skipped. Python suite: 643 tests, zero failures, one skip. The real UDP listener test proves a unique bad-HMAC `message_id` receives no UDP response during the bounded rejection window, creates no `received_chat_messages` Inbox row, and does not prevent a subsequent valid fragment from receiving fragment/final ACKs and being stored/reassembled.

API30 E4 process/SQLite isolation passed its two required cases. The separate dual-AVD direct UDP test passed: `10.0.2.16` to `10.0.2.17`, Wi-Fi Network 100, wlan0 routes present, and both `SENDER_ECHO_OK` / `RECEIVED_AND_ECHOED` markers observed. Android build job was skipped by path-based detection because only tests/workflow changed; the E4 jobs built the Debug APK/instrumentation artifacts.

This closes G-M26 as an isolated evidence gate, **not** PR #21 absorption. PR #21 remains OPEN/unmerged; its own branch does not contain the distinct-invalid-ID/no-response/no-Inbox assertions. Keep it isolated pending separate explicit approval. No branch-wide merge, runtime/protocol change, Production modification, deployment or device operation.

Cost and energy: test file +42/-4 and one workflow branch-filter line. No product runtime threads, timers, polling, scans, listeners, sockets, multicast-lock lifetimes or idle network traffic changed; no idle-power measurement was made.

**Next:** resume ancestry-first candidate queue refresh and take the next bounded dependency-closed audit batch; leave PR #21 held unless separately approved.


## 19. F62 Peer×Path admission vs peer-wide SQLite marker race selectively closed (2026-12-26)

The selected later multipath descendant was `test/lan-multipath-unified-repair-20261213` (HEAD `81404edc6b0be905a943d72bed38e48c9823b9c0`, merge base `3f48995e857212dd42b94063f9e2e398511f8161`, 1038 ahead / 954 behind Integration). Its B→C→D ancestry was used to avoid re-auditing inherited work. The full branch was **not** merged. Only the Peer×Path route admission / peer-wide compatibility-marker CAS behavior was extracted.

SQLite `lan_peers` is one row per `peer_id`; concurrent authenticated peer.hello on STA/AP can replace the compatibility row after one exact path's Registry route is admitted. Old Integration returned on marker CAS failure, delaying the challenge waiter despite a still-current authenticated Peer×Path binding. F62 now revalidates exact ingress and binding: current path completes the waiter, while a failed peer-wide marker prevents only compatibility-cache promotion. Stale ingress or retired path still blocks. Outbox recipient snapshots and message ACK authority remain unchanged.

Final Integration SHA `e45bb4f71e8c75fd9eae148de718e7f8ce100f1f`; four files, +212/-19. Build #4671 Run `51943406705`: 10/10 success; Python 644 pass/1 skip; Android 697 pass/0 failures; Debug/Release builds pass; API30 process/SQLite and dual-AVD UDP pass. E4 Gate 1 #155 rerun attempt 2 passed, including 2700-character message delivery, fragment-restart recovery, and ACK-after-lease-revoke evidence.

Energy review: no new product thread, scheduler, timer, polling, scan, listener/socket, multicast-lock or idle-network activity. New SQLite/DatagramSocket fixtures are test-only. No idle-power measurement. Production runtime remains untouched; no deployment/device operation.

**Next:** continue ancestry-first selective convergence on the next independent candidate. Keep PR #21 gated and unabsorbed pending separate approval.


## 20. F63 Peer×Path outbound suppression preserves reverse ACK authority (2026-12-26)

The selected source was the later B→C→D multipath descendant `test/lan-multipath-unified-repair-20261213` (HEAD `81404edc6b0be905a943d72bed38e48c9823b9c0`, merge base `3f48995e857212dd42b94063f9e2e398511f8161`, 1038 ahead / 954 behind Integration). Only exact-path dispatch-failure handling was extracted; no branch-wide merge occurred.

An initial implementation removed the failed Peer×Path route. The real send-entry fallback regression showed that this also removed authenticated reverse ACK authority: Path A's outbound send could fail while the peer still returned valid fragment ACKs over Path A after Path B delivered the message. The final design therefore marks only the exact current PeerRoute as outbound-suppressed, not deleted. The current Registry binding remains valid for ACK ingress. Primary and fallback selectors exclude suppressed routes; the send-boundary guard also prevents the single-listener SQLite cached-endpoint fallback from bypassing suppression. Partial dispatch keeps the route; a fresh authenticated peer.ack creates a new route and clears suppression. Stale failure cannot suppress a replacement route.

If another authenticated outbound path exists, it is selected without discovery reset. If no alternate remains, the existing discovery cooldown is reset and the next Outbox wake/event may rediscover; no immediate scan or new timer is created.

Final tested SHA `8c46d8948f0136ad42dd985261966050745efae3`; 11 files, +386/-13. Build #4682 Run `51948334386`: 10/10 success, Android 703 pass, Python 646 pass/1 skip, Debug/Release build, API30 E4 process/SQLite and dual-AVD direct UDP smoke pass. E4 Gate 1 #161 Run `51948334398` passed natural discovery, long-message delivery, fragment-restart recovery and ACK-after-lease-revoke. E4 Gate #160's initial failure was a test observation race; same-SHA rerun passed and the final test waits for the asserted cache state.

Energy review: one in-memory route suppression flag and checks at existing selectors/send gate only. No new thread, scheduler, timer, polling, scan, listener, socket, multicast lock or periodic traffic. Listener lifetime is unchanged; no idle-power measurement.

**Next:** ancestry-first selective convergence on the next independent candidate. PR #21 remains gated; Production runtime is not promoted.


## 20. Second-pass lineage verification override — 2026-12-27

This section supersedes any earlier genealogy/disposition statement in this map that conflicts with the direct Git comparisons recorded in `DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md`.

- Pre-audit Integration baseline: `9f4b45b9b0e3ba9aeecde84f0e4ff130a4516d0c`; 44 remote branches refreshed, 42 source branches compared against that exact baseline.
- **B01 / Startup order correction:** the verified order is Dialer Recovery Selfcheck → Startup Ready Instance Isolation → B01-B12 Fault Injection → TrackingService Network Snapshot Extraction → Log3776 Recovery → Cross-Platform. The previous order that placed B01 before Dialer was reversed. Direct edge deltas are 29 / 11 / 237 / 482 / 117 commits, each with zero behind.
- **ZL03 correction:** Batch A → Batch B → Batch C is a verified ancestry chain (11 then 4 commits); Batch D diverges from A. `integration/zl03-a-d` is a separate diverged candidate, not a proven ancestor of current Integration. PR #17 is Open/Unmerged. Its compare against the pre-audit Integration baseline is 199 ahead / 743 behind / 45 changed files. The old claim that this branch HEAD was already an Integration ancestor is withdrawn.
- **PR #21 / F61 distinction:** F61 G-M26 no-ACK/no-Inbox is closed on Integration, but it does not supply PR #21's separate schema-valid 899-byte `chat.fragment` positive-path test. PR #21 remains Open/Unmerged and approval-gated.
- **Cross-Platform remains the final review endpoint** for the INIT-04, Snapshot/Multipath, and B01/Startup ancestry groups. Do not repeat inherited predecessor audits; use the 173-path inventory and current feature-slice ledger.
- Full 42-branch current compare table, direct ancestry evidence, and remaining queue: `docs/repair-reviews/DEVICE_FINDER_44_BRANCH_SECOND_PASS_AUDIT_20261227.md`.

This is a documentation correction only. No runtime/test/workflow changes, branch merge, PR merge, Production promotion, deployment, APK installation, or device operation.
