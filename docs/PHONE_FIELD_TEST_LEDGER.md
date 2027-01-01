# Phone Field-Test Ledger

> Purpose: preserve every real-device test round and every observed field issue as a durable, independently traceable record. This ledger is separate from code-fix notes, third-party audit findings, and general project progress.
>
> Authority: production project documentation on `feature/lan-p2p-v2-only`. Update this ledger whenever a phone test is run, a new field issue is observed, evidence changes its classification, a fix is proposed/implemented, or a retest changes its status.

## 1. Non-negotiable recording rules

1. **One test round, one immutable round record.** Record the date/time, device(s), installed build/workflow/run, commit, APK identity when available, network topology, test steps, expected result, observed result, and raw evidence locations.
2. **One distinct symptom, one stable issue ID.** Do not merge different symptoms merely because they appeared in the same round. Do not create a new issue ID for a recurrence of an existing symptom; add a recurrence entry linked to the new test round.
3. **Never overwrite history.** Append dated updates. Corrections must state what was corrected and why. Preserve the original observation and evidence reference.
4. **Separate observation from diagnosis.** A field symptom is not a root cause. Use explicit confidence and evidence labels; do not promote an audit hypothesis or source-level suspicion to a confirmed field root cause without evidence.
5. **A fix is not a resolution.** Track code change, commit, build/workflow, all CI jobs, artifact identity, installation identity, and retest evidence separately. A fix is field-verified only after the relevant scenario is repeated on the device and the original symptom is no longer observed with adequate evidence.
6. **No silent test-to-fix-to-next-test transition.** Before another phone test begins, close the previous round's record with its issue links and current statuses, or explicitly mark what remains open and why.
7. **Cross-workstream isolation.** Audit work, architecture work, CI-only work, and documentation work may be linked as evidence, but must not replace this field ledger. Every cross-workstream task affecting a field issue must cite its stable field issue ID.
8. **Unknown means unknown.** Missing logs, unverified installed APK bytes, incomplete CI, or ambiguous device identity must be recorded as evidence gaps, not inferred away.

## 2. Status vocabulary

- `OBSERVED`: symptom directly observed on a device; diagnosis not established.
- `INVESTIGATING`: evidence collection or causal analysis in progress.
- `CORRELATED`: a plausible code/audit finding is mapped to the symptom, but causation is not proven.
- `ROOT_CAUSE_CONFIRMED`: causal chain supported by reproducible evidence.
- `FIX_IN_PROGRESS`: a candidate change is being developed; not yet validated.
- `FIX_CI_VERIFIED`: required CI completed successfully; not yet field-verified.
- `RETEST_PENDING`: eligible build exists; device retest has not been completed.
- `FIELD_VERIFIED`: original scenario retested successfully with sufficient evidence.
- `REOPENED`: symptom recurred after a claimed fix; retain prior history and append recurrence evidence.
- `BLOCKED`: progress depends on missing device/log/access/environment evidence.
- `CLOSED_NOT_REPRODUCED`: bounded retest failed to reproduce; state exact conditions and limitations. This is not proof that the issue never existed.

## 3. Test-round index

| Round ID | Date | Device/build identity | Workflow/run and commit | Result / record |
|---|---|---|---|---|
| `PHONE-ROUND-2026-12-19-4029` | 2026-12-19 (recording date; actual test time to be confirmed) | User-reported installed build `#4029`; device model and installed APK byte hash not yet independently verified | Workflow run `49858388723`; branch `test/zte-init04-ready-gate-20261216`; commit `6bd346eb9cbd642e920212b5c62a048d19ce18f4`; 10/10 jobs reported successful; artifact ZIP SHA-256 `a119738d6445f7eb1c054b4da9fdd763af1ac71c1c638a474bbe10428b82da8c` | Open investigation; see §4 |

Historical rounds such as #3490, #3496 and earlier tests are not reconstructed here as complete records until their original test conditions and evidence are rechecked. They must not be conflated with the #4029 round.

## 4. Current field issue register

### PHONE-ISSUE-0001 — #4029 message delivery / long-message reliability symptom

- **First linked round:** `PHONE-ROUND-2026-12-19-4029`
- **Status:** `OBSERVED` / `INVESTIGATING` (specific symptom boundaries and raw evidence still need to be attached)
- **Observation:** User reports actual phone-running problems during the #4029 test. Earlier discussion identifies message delivery / long-message reliability as an important investigation area, but the exact #4029 reproduction steps, affected message IDs, and observed failure mode must be captured from the original field report/logs before narrowing this issue.
- **Build identity:** User-reported installed build #4029. Device-side APK byte hash is not yet available; artifact ZIP hash is not equivalent to installed APK hash.
- **Known build provenance:** workflow `49858388723`, commit `6bd346eb9cbd642e920212b5c62a048d19ce18f4`, branch `test/zte-init04-ready-gate-20261216`, 10/10 jobs success.
- **Evidence required:** phone logs; peer/server logs where applicable; exact reproduction steps; timestamp/time zone; sender and receiver device/build identities; message type/size; message_id; network state/path; whether receiver durably stored the message; final ACK and sender terminal-state evidence.
- **Required trace when message delivery is involved:** Outbox → fragment creation/send → fragment ACK/retry → receiver fragment cache → durable Inbox commit → final `chat.ack` → ACK ingress/path/listener generation → sender Outbox terminal state.
- **Audit correlation:** candidate mapping includes U-01/U-02/U-03/U-04/U-06/U-07/U-08/U-10/U-11/U-27/U-28. These are investigation leads only; no causal relationship to this field symptom is established.
- **Fix history:** none recorded as a fix for this specific field issue yet. Historical fixes already present in #4029 (including sender timestamp persistence, `ALREADY_DELIVERED` completion probing, and final-ACK resend behavior) must be evaluated against the exact observed failure path; their presence does not prove this issue is resolved.
- **Retest history:** none recorded for this issue after #4029.
- **Next evidence gate:** obtain and preserve raw #4029 phone and peer/server logs, identify at least one affected message_id where possible, then classify the failure path. Read-only investigation until the causal chain is supported.

## 5. Required template for each new test round

Copy this section for every new round; never replace a previous round.

### PHONE-ROUND-YYYY-MM-DD-NNNN

- Date/time and time zone:
- Test operator / test purpose:
- Device(s): model, Android version, device role:
- Installed build label:
- Workflow/run ID and URL:
- Branch / commit:
- Artifact filename and SHA-256:
- Installed APK SHA-256 (or explicitly unavailable):
- Install/update method and timestamp:
- Network topology: Wi-Fi/router, hotspot/AP, STA+AP, VPN, mobile data, subnet, relevant interfaces:
- Peer/server versions and identities:
- Preconditions and exact steps:
- Expected result:
- Observed result:
- Pass/fail/partial:
- Raw logs/captures and immutable locations:
- Known evidence gaps:
- Linked issue IDs:
- Round closeout: unresolved issues, retests required, next permitted action:

## 6. Required template for each issue

### PHONE-ISSUE-NNNN — short symptom title

- First observed round:
- First observed timestamp/time zone:
- Affected device(s) and roles:
- Exact reproduction steps:
- Expected vs observed behavior:
- Frequency / reproducibility:
- Message IDs / peer IDs / relevant identifiers (avoid secrets):
- Evidence links and hashes:
- Status:
- Diagnosis and confidence:
- Related source symbols / code paths:
- Related audit IDs (hypotheses, not proof):
- Fix candidates:
- Fix commits and changed files:
- CI workflow/run and complete job conclusion:
- Build/artifact identity:
- Device installation identity:
- Retest round(s), exact conditions, and evidence:
- Resolution decision and reviewer rationale:
- Recurrence/reopen history:

## 7. Fix and retest lifecycle

Each issue must have an append-only event trail:

| Date/time | Issue ID | Event | Evidence / commit / run | Status before → after | Notes |
|---|---|---|---|---|---|
| 2026-12-19 | PHONE-ISSUE-0001 | Initial ledger registration | #4029 workflow `49858388723`; commit `6bd346eb9cbd642e920212b5c62a048d19ce18f4` | new → OBSERVED / INVESTIGATING | Exact symptom and field logs pending |

A code fix may close its engineering task while the field issue remains `RETEST_PENDING`. A successful CI run may change status only to `FIX_CI_VERIFIED`; it must not be recorded as `FIELD_VERIFIED`.

## 8. Session handoff / resumption protocol

At the start of any later conversation or work session involving phone testing:

1. Read this ledger before relying on conversational memory.
2. Identify the latest test round, all open issues, their current status, and the next evidence gate.
3. Confirm the build actually installed on the phone; do not assume the latest CI artifact is installed.
4. Resume from the recorded next step; do not restart diagnosis or silently switch to another issue.
5. Before switching to audit or other project work, append a short handoff note: current round, open issue IDs, last verified evidence, next action, and what has explicitly not been done.
6. After every test, fix, CI completion, installation, or retest, append an update before starting the next round.

## 9. Current handoff

- Active field baseline: #4029 / `PHONE-ROUND-2026-12-19-4029`.
- Open field issue: `PHONE-ISSUE-0001`; exact failure signature and logs still need to be attached.
- Current rule: read-only evidence collection and source mapping; no runtime change until the #4029 failure path is established.
- Do not treat third-party audit findings as confirmed causes.
- Do not begin another phone test round without recording its build identity and linking its observations to this ledger.


## 10. Mandatory pre-field validation escape review

**A real-device issue is not considered fully investigated or remediated until we also explain why pre-device validation failed to detect it and improve that validation path.** Fixing the runtime symptom alone is insufficient.

For every `PHONE-ISSUE-NNNN`, create and maintain a linked **Test Escape Review** with these required questions:

1. **Expected detection point:** At which earlier stage should this class of failure have been detected (static/source contract, unit test, component/instrumentation test, deterministic simulation, concurrency/race test, cross-process integration, OS matrix, OEM/device compatibility check)?
2. **Why it escaped:** Was the test absent, assertion too weak, wrong call path, unrealistic fixture, same-process-only topology, wrong network/interface state, timing not exercised, logs/telemetry insufficient, CI job not required, or evidence incorrectly interpreted? Support the answer with the exact test and code/workflow evidence.
3. **Missing scenario fidelity:** Which real-world property was not represented—Android lifecycle, network callback ordering, socket/listener generation, lease revocation, ACK ingress, packet loss/reordering/duplication, fragmentation, multi-interface routing, VPN/hotspot/STA+AP, service process boundaries, SQLite contention, OEM API/provider behavior, or another explicitly named condition?
4. **Preventive test change:** Define the smallest deterministic test or harness improvement that would have caught the failure before a phone run. Prefer reproducing the production call chain and relevant process/network boundaries over testing helper methods in isolation.
5. **Proof the gate works:** First demonstrate that the new test fails against the known-bad behavior (or a controlled fault injection), then passes against the corrected behavior. Record exact test names, commits, workflow runs, all job conclusions, and logs/artifacts.
6. **Regression protection:** Identify which CI workflow/job becomes mandatory, how it is triggered, and how future changes cannot bypass it. If the test is flaky or nondeterministic, record stabilization work rather than weakening assertions.
7. **Residual field-only boundary:** State what still genuinely requires a physical device (OEM firmware, radio coexistence, power management, vendor network stack, real RF conditions, etc.) and why simulation cannot faithfully cover it.

### Test Escape Review template

- Review ID: `TEST-ESCAPE-PHONE-ISSUE-NNNN`
- Linked field issue and round:
- Expected earlier detection stage:
- Existing tests/harnesses inspected:
- Why existing validation missed it (evidence, not guess):
- Missing scenario/fidelity:
- Proposed deterministic reproduction:
- Known-bad/fault-injection red proof:
- Corrected-behavior green proof:
- Required CI job/workflow and enforcement:
- OS/process/network/device matrix implications:
- Remaining physical-device-only risk:
- Review status and next action:

### Required release gate before another phone round

Before authorizing the next real-device test for a fixed issue:

- The original field failure must have a bounded reproduction or a clearly documented limitation.
- The preventive simulation/test must reproduce the failure on the known-bad version or under controlled fault injection.
- The corrected candidate must pass that test and the relevant regression suite.
- Required CI workflows must finish; every job must reach a terminal conclusion.
- The exact tested commit and artifact identity must be recorded.
- Remaining physical-device-only coverage must be explicit.
- The issue may remain `RETEST_PENDING` until the actual device retest; no claim of field resolution before that retest.

If the team cannot reproduce the escape in simulation, do not silently waive the review. Record why it is inherently device-specific, add the strongest available proxy/observability test, and state the residual risk and approval boundary.

### Learning loop across issues

At each round closeout, review whether the same validation gap appears in other issues. Consolidate reusable harness improvements (for example, network fault injection, deterministic ACK/fragment replay, multi-process service orchestration, Android lifecycle simulation) without merging unrelated field symptoms into one issue. Track each prevention improvement to its own commit and CI evidence.



## 6. 2027-01-01 PC Rescue2 / Android 群聊现场轮次

### PHONE-ROUND-2027-01-01-CHAT-REGRESSION

- **日期/时区：** 2027-01-01，日志时间按 UTC+8 记录。
- **目的：** 调查 Integration 升级后 PC Rescue2 无法接收 Android 对讲群聊消息；只读分析历史/当前 PC 与 Android 日志及双端源码。
- **设备：** ZTE A2023BH（Android 11 / MyOS 11.5.8）；Redmi Note 8；Redmi 4X；Windows PC Rescue2。
- **Android 构建标签：** ZTE 与 Redmi Note 8 均为 `20261229-0842-V2520 (协议 v2)`。用户确认 0842 是 UTC+8；强关联 Build APK #4953 / SHA `547cf256ac9ab8ddbf17491dd89a77dc1eac8fe8`，尚非 APK 字节级 SHA 与 Git commit 的独立证明。
- **PC 构建/运行：** 用户确认最后运行当前 Integration 最新版；最新 PC Listener 启动日志时间 13:38:39。源码映射到 Integration `9ac4fc65f6a7f54d3684d85f7c7c97e58aaaa3fd`；调查时最新 Integration HEAD `22a4d80e35a045e675930876329c2305911e2b37`。PC 日志未携带 git SHA。
- **环境事实：** PC 真实 LAN IP 为 `192.168.1.178`；PC 当时运行 v2rayN；用户确认曾尝试不同目录/版本的 Rescue2。最后运行版本为当前 Integration 最新版。不要将 v2rayN 或虚拟接口地址当作已证实根因。
- **结果：** PC 收到 27 条 `peer.hello`，54 条 HELLO ACK send failed（`PathMetadataUnavailable`）；两次 Listener 启动均 `subnet_broadcasts=` 空、`beacon_sent=0`；无 `chat.fragment` / `chat.message`处理事件。Android 日志显示旧/新 PC Peer ID mismatch，并出现 8 次 `DIRECTED_PEER_MISMATCH`。
- **历史对照：** 12/12、12/15、12/16、12/25 历史 PC 日志在相同真实 LAN IP 上曾接收并持久化手机对讲消息；12/25 有分片 ACK 和最终 ACK 成功。
- **原始证据路径：** `shua00/tempfs/rz/270101/rescue2_runtime.log`；ZTE `ZTE_A2023BH_a631_20270101_133859_668202.log`；Note 8 `Redmi_Note_8_9bbf_20270101_133900_011932.log`；Redmi 4X `Redmi_4X_17ccf_20270101_134154_339472.log`；历史 PC 日志 `rz/1213`、`rz/1215/3857`、`rz/1216/3973`、`rz/1217/4029/1225`。
- **关联 Issue：** PHONE-ISSUE-0002 / REAL-001。
- **结论边界：** 观察到的功能回归成立；Path None 的具体 Windows 子原因未确定；Android 不发固定目标 payload 与 Route admission 失败高度吻合但缺同 nonce 的完整跨端关联。此轮没有实施修复、CI、APK 安装或现场复测。

### PHONE-ISSUE-0002 — Integration PC Rescue2 收到 HELLO 但无法完成群聊接收

- **Status:** `OBSERVED` / `INVESTIGATING`。
- **分类：** Integration 运行时回归（代码缺陷范围）；关联 `TEST-ESCAPE-PHONE-ISSUE-0002`。
- **现场症状：** PC 收到 Android HELLO，但 ACK 因 ingress Path unavailable 失败；Android 未能形成对应有效 Peer×Path Route，PC 未收到群聊 payload。与此同时出现 PC Peer ID 漂移和旧身份定向挑战不匹配。
- **根因判断：** Path-bound 改造与 ACK 失败为 HIGH correlation；psutil/接口枚举/ifIndex/IP_PKTINFO 的具体失败点 UNKNOWN。Android Route admission 导致 payload 不发送为 LIKELY。不同目录 DB 未迁移导致 Peer ID 漂移为 LIKELY；身份 mismatch 本身 CONFIRMED。
- **Production 分支边界：** 当前 Production 源码仍使用普通 recvfrom/sendto 和旧广播兜底；本 Issue 记录的是 Integration 候选运行时回归，不宣称 Production branch 当前代码有同一 Path-bound defect。Production runtime 保持冻结。
- **修复/复验：** 无修复 commit、无 CI、无修复版 APK、无真机复验。不得关闭。

### TEST-ESCAPE-PHONE-ISSUE-0002 — Windows 多接口 LAN Path/ACK 集成覆盖缺口

- **Review status:** OPEN。
- **Expected earlier detection:** Windows OS-specific integration/E2E test，在真实 LAN 接口、多虚拟接口、wildcard UDP listener 与 Packet Info 同时存在时，运行完整 HELLO→ACK→Route→群聊分片闭环。
- **Existing coverage inspected:** `tests/test_lan_p2p_network_paths.py`主要验证构造 Path、loopback Packet Info smoke、部分 Windows ingress/egress Path 解析；现有用例未证明真实多接口 Windows PC 场景的端到端正确性。
- **Why it escaped:** 当前证据支持测试拓扑与现场拓扑不匹配；测试没有覆盖真实 LAN + 多虚拟接口 + 运行时 Path 枚举/ifIndex/IP_PKTINFO + Path-bound HELLO ACK 完整生产 Listener 链。psutil 缺失时静默返回空 Path 的部署场景也未成为必测门禁。
- **Missing fidelity:** Windows wildcard bind、真实 LAN IPv4/广播、虚拟接口共存、ifIndex 映射、IP_PKTINFO 控制消息、网络接口变化、部署依赖缺失、实际 v2 HELLO/ACK 和 Android 固定目标群聊发送。
- **Proposed deterministic reproduction:** 用 Windows runner/受控虚拟接口拓扑建立 LAN 与第二接口；运行实际 Rescue2 listener；发送认证 HELLO；记录 Packet Info 与本地 Path 对应；断言 ACK 通过精确接口回发；然后执行 Android 或可复用协议驱动的固定目标 fragment delivery 和 durable ACK。另对 psutil 缺失、ifIndex 失败、IP_PKTINFO 缺失/截断分别故障注入。
- **Known-bad red proof:** 尚未完成。必须先在已知坏行为/受控 fault injection 下证明新测试失败，不能只新增一个绿色模拟测试。
- **Corrected green proof:** 尚未完成。修复后同一拓扑、同一测试必须通过。
- **Required gates:** Windows Python path/listener integration test、Python full suite、Android unit tests、Build APK workflow 全 Jobs 终态；按场景运行双端 E2E；最后真机复验。
- **Resource/energy boundary:** 测试可创建受控虚拟接口和有界流量；生产实现不得新增 idle polling、每包全接口扫描、额外常驻线程/Listener/Socket/MulticastLock/WakeLock。
- **Residual field-only risk:** OEM 路由策略、真实 Wi-Fi/热点共存、VPN 驱动行为、无线电切换和电量/wakeup 必须保留真机验收；AVD/Windows CI 不能替代。
- **Next action:** 在 Integration 最新 HEAD 上制定最小 red/green test plan；本记录不授权立即修改测试或运行时代码。


## PHONE-ROUND-2027-01-01-FULL-LOG-ANALYSIS — 四设备真机日志全量分析（非新现场复测）

- **类型：** 既有现场日志的只读分析扩展；不是新的真机运行轮次，不表示设备已重新测试。
- **设备与证据：**
  - PC：`rz/270101/rescue2_runtime.log`，Blob `ee5a69e94d80ad1210cae09990000e028117d1a5`。
  - ZTE A2023BH：`rz/270101/ZTE_A2023BH_a631_20270101_133859_668202.log`，Blob `204bc8ad8e475fbd95821e239a906e4fcdb78455`；Android 11/API30；V2520 20261229-0842。
  - Redmi Note 8：`rz/270101/Redmi_Note_8_9bbf_20270101_133900_011932.log`，Blob `6a01f3237502601af9ab66da41acde59ef3256c1`；Android 15/API35；V2520 20261229-0842。
  - Redmi 4X：`rz/270101/Redmi_4X_17cc_20270101_134154_339472.log`，Blob `fc80b69242afeda4ad8554ce0d38e340dd53b37d`；ZIP 内 8 份文本日志，覆盖 2026-12-25 至 2027-01-01；Android API25 / V2520 20261217-0125。
- **关键计数纠正：** 原 CHAT-REGRESSION 记录 PC 有 54 次 HELLO ACK send failed；全量复核发现 27 条实际失败事件 + 27 条 traceback 标题，实际失败为 **27 次**。历史条目中的 54 由本补充记录纠正。
- **高置信度身份线索：** Build APK #4552（commit `a5dda417`）与 #4953（commit `547cf256`）的 diagnostic Debug APK 实际证书 SHA-256 不同；build workflow 使用 `assembleDebug`，无固定 Debug keystore。Android API30/API35 的 ANDROID_ID 受 app-signing key 影响，可能导致 Peer ID 重生和旧 Outbox recipient 不再匹配。PC ID 另由目录内 SQLite DB 稳定。
- **其他现场观察：** Note 8 77 次成功上报均无定位；PC 第一次广告 172.18.0.1 导致日志上传超时，第二次启动广告 192.168.1.178 但未有修正后成功样本；Note 8 两次 HTTP 200/HTML 下行解析失败；多重周期唤醒需评估；当前日志没有 hotspot/STA+AP/Android VPN 证据。
- **主报告：** Integration `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`；完整计数、源码基线、身份时间线、置信度和续接点以该报告为准。
- **状态：** Phase A 仍在进行；无代码修复、无 CI/AVD、无 APK 安装、无现场复测；不新增 U 编号或 Production issue ID。


### PHONE-ROUND-2027-01-01-FULL-LOG-ANALYSIS 补充 — Windows UDP 多进程端口共享

- Integration 与 Production 的 PC Listener 均在 UDP 8889 wildcard bind 前设置 `SO_REUSEADDR=1`，未设置 `SO_EXCLUSIVEADDRUSE`。
- Windows 文档明确允许通过 `SO_REUSEADDR` 共享同一地址端口，第二次 bind 后行为不确定。PC 多目录/多版本运行背景与 Android 收到未在当前 PC 日志中出现的 ACK 相吻合。
- 这是源代码风险 + 现场相关性，不是多进程并发已证实；没有 PC 现场验证。详见 Integration 主报告 Addendum G。


### PHONE-ROUND-2027-01-01-FULL-LOG-ANALYSIS — Phase A 冻结状态补充

- **状态更新：** 既有现场日志的全量离线分析已完成并冻结可用证据；不是新的真机运行轮次，也不表示现场复测或修复验收。
- **主报告：** Integration `docs/repair-reviews/REAL_DEVICE_FULL_LOG_ANALYSIS_20270101.md`；分析与续接状态以报告 §8/§9、WORKSTREAM_REGISTER §1370–§1382 为准。
- **Note 8 定位排除：** 用户明确要求本轮不再分析 Note 8 长期系统定位问题；原始 F-LOC-01 证据保留，不进入修复候选。Note 8 的身份、群聊、HTTP、上传、资源和网络问题继续在范围。
- **关键补充：** PC/ZTE identity 时间线；PC get_local_ip 默认路由出口导致错误临时上传 URL；HTTP 200 + HTML 响应解析异常；4X 25 次 Socket closed 均为 no-path Path retirement；4X JobScheduler dispatch 245（此前 328 计数作废）；周期唤醒同秒去重统计。
- **当前状态：** Phase A 分析冻结；`REAL-001` 与 `PHONE-ISSUE-0002` 仍 OPEN；未实施修复、未触发 CI/AVD、未安装 APK、未进行新的现场测试。Production 运行时代码保持冻结。


### PHONE-ROUND-2027-01-01 — WP1/WP2 文件级修复方案补充

- Integration 已建立文件级红绿测试计划：`docs/repair-reviews/REAL_DEVICE_WP1_WP2_FILE_TEST_PLAN_20270101.md`。
- Path 收包维持每个实际 datagram 到达时动态枚举当前接口；不传入启动时静态 Path 快照。此行为不是 idle polling。
- WP1 新增依赖诊断/部署包安装指引、Windows UDP 8889 exclusive bind、ACK 精确 Path 测试。
- WP2A 新增稳定 Debug 签名和 `DF_RESCUE_DB_PATH` 实现；数据库默认路径保持兼容。WP2B可信 re-pair/Outbox迁移独立审批。
- 当前所有发现仍为方案状态；无代码修改、无 CI/AVD、无 APK 构建/安装、无现场复测。Production runtime 继续冻结。
