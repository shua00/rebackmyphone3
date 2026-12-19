# Handoff — v4 Independent Cold-Start Rehearsal

- Handoff ID: HANDOFF-20261219-V4-COLDSTART-01
- Date/time: 2026-12-19 (GMT+8)
- Workstream: WS-ASSETS (acceptance subtask); project technical priority remains WS-FIELD / PHONE-ISSUE-0001
- Batch: BATCH-CONTINUITY-COLDSTART-V4-2026-12-19-01
- Authoritative repository/branch: shua00/rebackmyphone3 / feature/lan-p2p-v2-only
- Rehearsal-start production HEAD: d877e4ba84414615ec38d8428d66d85c691d0354
- Governance-record commit chain after rehearsal: fec025933b1a506cd5404042ae510ddbe03e1f71 → f57c03ffa8a182a8566d99799f25aaea45ed4481 → 1d6d07f5344e01c013bb1e92b873a19ad188639f → 2f9443f03c43a6e7b066d2b2999e79fcc17bbee7 → c197b0663fd99a741f0ddfa4bcaf259cda862fe0
- Handoff creation commit / production HEAD at creation: 2f9443f03c43a6e7b066d2b2999e79fcc17bbee7

## Acceptance result

COLD_START_REHEARSAL_PASSED.

The v4 prompt was used as the first project instruction in a separate conversation. Project facts were recovered from the production authoritative branch and refreshed GitHub facts. The rehearsal restored all nine workstreams with their stable IDs, priorities, statuses and distinct responsibilities. WS-AUDIT, WS-SOURCE-AUDIT and WS-THIRD-PARTY were kept separate. No old-chat summary was used to fill project facts.

## Recovered workstreams

| ID | Priority | Status | Responsibility / current task |
|---|---:|---|---|
| WS-FIELD | P0 | BLOCKED / INVESTIGATING | #4029 field issue; collect raw phone/peer/server logs and correlate one message_id |
| WS-AUDIT | P1 | PAUSED | Preserve U-01..U-38; finish PAUSE-007 materials and map findings to current production code |
| WS-STAGE0 | P1 | PLANNED / NOT PASSED | Three heterogeneous services as independent OS processes E2E |
| WS-VALIDATION | P1 | PLANNED | Simulation, fault injection and test-escape prevention |
| WS-SOURCE-AUDIT | P2 | PLANNED | Full-source and cross-module audit coverage method |
| WS-THIRD-PARTY | P2 | IN_PROGRESS | Third-party audit system, auditor screening and supplier capability matrix |
| WS-SELF-AUDIT | P1 | PLANNED | Embed self-audit and independent review in batch acceptance |
| WS-ASSETS | P1 | IN_PROGRESS | Maintain continuity assets; v4 rehearsal completed |
| WS-ARCH | P2 | PAUSED / gated | LAN P2P architecture; Stage-0 → Design Freeze → Implementation gate |

## Live GitHub evidence

- Production branch HEAD at rehearsal: d877e4ba84414615ec38d8428d66d85c691d0354, confirmed as PR #1 head. Its commit changes only docs/NEW_SESSION_RESUME_PROMPT.md. No Push workflow run was returned for this docs-only HEAD.
- PR #1: Open / Unmerged; base main at 1dafa8152a12a37b433ea7944ada80ce087ea882; head feature/lan-p2p-v2-only at the rehearsal-start SHA above.
- v4 prompt Blob SHA at rehearsal: d93d38129d6d9b7df1ac87793ebdf00d9db1ccd6.
- PHONE-ROUND-2026-12-19-4029 / PHONE-ISSUE-0001: Run 49858388723, tested SHA 6bd346eb9cbd642e920212b5c62a048d19ce18f4, all 10/10 jobs completed/success. APK artifact 17029367039, 936802 bytes, ZIP SHA-256 a119738d6445f7eb1c054b4da9fdd763af1ac71c1c638a474bbe10428b82da8c.
- Artifact and CI success do not prove device-installed APK byte identity or field resolution. Device APK SHA-256, exact reproduction, affected message_id and raw phone/peer/server logs remain unavailable in the authoritative field ledger.
- PR #10/#11/#13/#14/#15 are Open / Unmerged. PR #13 base a0bfe2146504be6a5561535166476c4a9eb6b7b2 is 88 commits behind current production HEAD at rehearsal (current HEAD is its descendant); do not treat PR #13 as based on current production. PR #15 Run 50282226214 tested old SHA da36a6bf371ea9db638de4d018b9bed48cb891fe, not current PR head 4331df0185300fc3ccc3e00cb03c8de0e6f03a29.

## Unknowns / blockers

- PHONE-ISSUE-0001 remains OBSERVED / INVESTIGATING; root cause UNKNOWN.
- No original message trace is present in the field ledger. Need one message_id across Outbox → fragment send/ACK/retry → receiver cache → durable Inbox commit → final chat.ack → ACK ingress/path/listener generation → sender terminal state.
- Stage 0 remains IN_PROGRESS / NOT PASSED / NOT EXIT.
- PAUSE-001 through PAUSE-009 remain individually tracked; no pause is silently closed.

## Next single action

Obtain the latest #4029 raw logs from the phone and the relevant peer/server, including timestamps, device roles and at least one affected message_id where possible. Continue read-only evidence mapping before proposing a runtime fix.

## Authorization / prohibited actions

Documentation governance and read-only GitHub verification only. No runtime/tests/workflow/schema/build/deployment changes; no PR merge or production sync; no APK installation; no Armbian deployment/restart; no new device test or test-version change.
