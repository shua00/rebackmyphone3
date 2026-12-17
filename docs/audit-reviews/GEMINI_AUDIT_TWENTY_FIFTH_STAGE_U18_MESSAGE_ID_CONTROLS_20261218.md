# U-18 message_id C0/C1 control character acceptance verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether Android and Python production LAN P2P codecs reject C0/C1 control characters in `message_id`, and compare that behavior with the stricter peer identity validation.

## Source findings

- Android `LanP2pProtocol.validatePacketSchema()` uses `requirePacketString()` for chat message IDs, which checks presence/type/non-empty but does not reject C0/C1 controls.
- Python `_validate_packet_schema()` likewise uses `_require_packet_string()` for `message_id`, without a control-character predicate.
- Both runtimes apply stricter control-character rejection to peer IDs (`isValidPeerId` / `is_valid_peer_id`). Thus the inconsistency is between identity fields and message correlation IDs, not an Android-vs-Python disagreement.
- The 128-byte message ID limit is explicitly checked for fragment packets but not uniformly for ordinary chat.message/chat.ack schema validation; this stage did not expand scope to that separate length-contract question.

## Cross-runtime runtime tests

Added:
- `app/src/test/java/com/example/devicefinder/LanP2pMessageIdControlAuditTest.java`
- `tests/test_u18_message_id_controls.py`
- Dedicated workflow `.github/workflows/u18-message-id-controls-audit.yml`

Android API 30/34 production codec tests confirm a valid signed `chat.message` containing U+0001, U+001F, U+007F and U+0085 in `message_id` is encoded and decoded successfully. The same control characters are rejected when used in peer IDs.

Python 3.13 production `encode_packet()/decode_packet()` likewise accepts the controlled message ID and rejects the same characters in peer IDs.

Final CI:
- Run: [50184796764](https://github.com/shua00/rebackmyphone3/actions/runs/50184796764)
- Head SHA: `de02612b713c65597ee1ba34edaa2770a4682b0a`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4; Python: 3.13
- Android: 4/4 JUnit executions passed across API 30/34.
- Python: `Ran 2 tests / OK`.
- Artifact: [u18-message-id-controls-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50184796764/artifacts/17176407626), ID `17176407626`, SHA-256 `ed79fcfd55df32622478fda85c0844b32bff1db976deecc906d387226a20bf85`, retained through 2026-12-31.

## Conclusion and severity

U-18 is **cross-runtime behavior confirmed**: both protocol codecs accept C0/C1 controls in message IDs, while both reject the same controls in peer IDs. This is not an authentication bypass or cross-runtime parser differential. It is a low-severity schema-hardening inconsistency that may complicate log readability, diagnostics, or downstream correlation if sinks do not escape controls. Those downstream effects were not independently reproduced. Keep severity Low.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.