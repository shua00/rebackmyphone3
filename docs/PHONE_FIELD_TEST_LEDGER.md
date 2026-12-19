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

