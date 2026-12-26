# F61 G-M26 no-ACK Inbox guard — selective absorption closeout

Date: 2026-12-26  
Status: `CLOSED_WITH_EVIDENCE` — Integration only.

## Source and decision

Source branch: `test/f61-gm26-no-ack-inbox-20261226`, source HEAD `51cc84666e392b1f69bf3fdddff6941dfff93196`. The F61 source contained three commits not present by ancestry on Integration. Content comparison showed:
- Authenticated-only UDP receive event counting was already present in Integration.
- The F61-only workflow trigger adjustment existed to run CI on the isolated test branch and was not needed on the long-lived Integration branch.
- The missing functional proof was that a well-formed, same-size bad-HMAC datagram produces no UDP response and no Inbox row.

Only the missing test behavior was selectively ported. No new branch was created.

## Absorbed change

Integration commit: `f8097ab3dd502ba83a2bff8a86a9756faa0d12a8`  
Final tested tree SHA: same as above.

Changed file: `tests/test_rescue2_udp_listener_integration.py` only.

The test now:
1. Uses a unique invalid message ID `listener-invalid-899`, independent of the preceding valid message.
2. Preserves valid packet schema and 899-byte datagram size while corrupting only the HMAC.
3. Waits for the explicit `authentication_failed` rejection diagnostic.
4. Asserts no UDP response of any kind arrives for the rejected packet.
5. Queries `received_chat_messages` and asserts no row exists for the invalid message ID.
6. Restores the sender timeout for the following valid-after-reject regression path.

No Rescue2 runtime, protocol, schema, dependency, workflow, Listener, Socket, worker, timer or scan behavior was changed.

## Validation

Build #4706 / Run `51966528787`:
- Exact SHA `f8097ab3dd502ba83a2bff8a86a9756faa0d12a8`.
- Terminal conclusion: success.
- 9 executed jobs succeeded; conditional APK build job was skipped.
- Python communication services passed.
- Rescue2 diagnostic reference model passed on Ubuntu and Windows.
- Windows socket binding passed.
- Three-node simulator passed on Ubuntu and Windows.
- Android E4 dual-AVD direct UDP topology smoke passed, including two independent cold-boot AVDs and bidirectional UDP proof.
- Android E4 Debug process/SQLite isolation instrumentation passed and its report verification/upload steps passed.
- The Python job log confirms the integration listener test exercised the valid-after-reject path; the complete job exited successfully.

Earlier source-branch evidence: F61 Build #4668 / Run `51941245697`, source SHA `51cc84666e392b1f69bf3fdddff6941dfff93196`, 9 executed jobs success and conditional APK build skipped. This is historical source evidence, not a substitute for Build #4706.

## Code cost and benefits

- Runtime production code: 0 lines changed.
- One Python integration test file changed.
- Change adds a distinct negative-path proof for no ACK/no UDP response and no Inbox persistence after authentication rejection.
- Prevents a false-positive test in which a previous valid message's ACK could be mistaken for an invalid message's response.
- Existing authenticated-only receive-event accounting was retained without duplicate changes.

## Resource and near-zero-energy review

This is test-only. It does not change product runtime behavior, idle CPU, wakeups, network traffic, polling, timers, scans, Listener/Socket lifetimes, WakeLock or MulticastLock lifetimes. No new runtime resources are created. No power measurement was performed or claimed.

## Governance boundary

- Integration only; no Production runtime modification or promotion.
- No PR merge, deployment, APK installation, service restart, or real-device/OEM testing.
- F61's remaining unique workflow-only adjustment was deliberately not absorbed.
- Once branch/PR dependency checks are clear, the F61 source branch can be deleted; its relevant behavior and evidence are preserved in Integration and this review.
