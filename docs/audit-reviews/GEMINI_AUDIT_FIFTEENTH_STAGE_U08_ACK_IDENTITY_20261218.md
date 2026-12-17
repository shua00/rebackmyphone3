# U-08 server2 chat.ack peer identity overwrite verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Finding

When server2 accepts a valid `chat.ack` from a peer whose endpoint is already an active route, it calls:

```python
record_peer(CHAT_DEDUP_DB, "server2", sender, "android", "android-main",
            addr[0], addr[1], "active")
```

The values are hard-coded and are not taken from the authenticated ACK envelope. The handler's earlier `packet_service_identity_matches()` check allows a valid non-Android identity where `sender_peer_type != "android"` and `service_id == sender_peer_id`; therefore a rescue2/chat.py service peer can pass ACK validation and then be persisted as Android.

This is not an unauthenticated spoof: the test uses a valid active route, a durable pending message for that peer, and a correctly bound non-Android service identity. The defect is identity-type corruption after valid ACK acceptance.

## Runtime test

Added `tests/test_u08_server2_ack_identity.py`. It imports the actual server2 module from an isolated copy, creates a real SQLite Outbox and active peer route, then invokes the actual `_handle_authenticated_v2_packet()` handler with valid ACK envelopes.

Two cases:
- Non-Android rescue2 peer with `service_id == sender_peer_id`: persisted identity changes from `(rescue2, peer_id)` to `(android, android-main)`.
- Android peer with `service_id == android-main`: remains `(android, android-main)` (positive control).

Final CI:
- Run: [50178321236](https://github.com/shua00/rebackmyphone3/actions/runs/50178321236)
- Head SHA: `4ef6c3686a6d30e96fda27e8eca60af63ff0c839`
- Conclusion: `completed / success`
- Python: 3.13.18
- Compile: `py_compile` succeeded
- Tests: `Ran 2 tests in 0.275s / OK`
- Artifact: [u08-server2-ack-identity-log](https://github.com/shua00/rebackmyphone3/actions/runs/50178321236/artifacts/17174415812), ID `17174415812`, SHA-256 `b21f74242a68cbd11809efe2ce0b5750860a6d84af2968f6e3ea3fcd628eb9be`, retained through 2026-12-31.

## Calibration history

Initial Run [50178237514](https://github.com/shua00/rebackmyphone3/actions/runs/50178237514) failed because the test used an invalid rescue2 `service_id`; protocol identity requires non-Android `service_id == sender_peer_id`. The fixture was corrected to use the valid identity. The corrected full run passed. No production code or expected behavior was changed.

## Conclusion and limits

U-08 is **runtime-confirmed**: a valid active non-Android peer's accepted ACK causes server2 to overwrite its persisted type/service identity as Android. This can corrupt peer classification and downstream Android-only recipient filtering. The Android positive control passes. Keep severity Medium.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was changed; no fix, merge, APK build, deployment, device test, or production build workflow was run.