# Device Finder Integration Continuation — 2026-12-26

## Latest verified baseline
- Integration HEAD: 9c36de33b75b7caafd31d68b324ea22406a79f4c.
- Runtime implementation baseline for F50: 43938e777c6c56c414f623357f9ff163e307243c.
- Build Run 51901351299: success, 10/10 Jobs.
- E4 Gate 1 Run 51905571090: success; Job 160478760357 all steps success.
- Artifact 17895267391, 236845 bytes, SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f.
- F50 = CI_VERIFIED / AVD_VERIFIED; not DEVICE_VERIFIED and not production-synced.

## F50 evidence summary
Receiver ROLE_READY held=true exactOwner=true. Sender held=false is expected for the non-listener sender role. Natural discovery, two 2700-character messages, receiver restart recovery of 8 unfinished fragments, Inbox persistence, ACK after lease revoke, N1 Wi-Fi loss/recovery and N2 callback burst passed. The route-readiness gate remained strict; only bounded environment Wi-Fi re-registration was used.

## Next short-term work
1. F51 failure accounting currentization and race matrix.
2. F46 Thread.start failure recovery, F47 generation handoff, F07 single replaceable retry scheduler dependency audit.
3. Selective branch feature convergence based on current Integration deltas and genealogy; no whole-branch merges.
4. F48 only after complete PathPlan/Primary Admission.
5. Keep F60/F61 as separate test-only candidates; F61 requires G-M26 and separate PR #21 approval.

## Long-term work
- Complete 44-branch unique-delta audit/currentization.
- Cross-Platform/Stage-0: U28/U39 endpoint authority, Python recovery lifecycle, proxy/shared DB, long fragments, Rescue2 reverse send, three-service graceful shutdown.
- Strengthen dual AVD as daily integration acceptance; reserve real devices for OEM, hardware, complex wireless, Doze/screen-off and release-critical risks.
- Keep WS-ARCH PAUSED and Stage-0 NOT EXIT until explicit gates pass.

## User priority correction
#4029 and Rescue2 authentication/ValueError remain independent issue tracks but are not the current first priority. The main focus is orderly functional convergence and selective absorption of audited branches.

## Safety and governance
No whole-branch merge, no TrackingService whole-file replacement, no duplicate timers/workers or high-frequency polling. No auth weakening or fragment-size change. No runtime/test/workflow implementation, PR merge, production sync, APK install, deployment or device action without the corresponding explicit authorization.
