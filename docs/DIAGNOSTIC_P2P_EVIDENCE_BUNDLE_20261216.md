# Diagnostic P2P Evidence Bundle — 2026-12-16

## Scope and safety boundary

This work is on `test/lan-p2p-log3776-recovery-20261215` / PR #10 only. It does not modify the production branch, `server2.py`, or `rescue2.py`. It does not change P2P discovery, listener, retry, ACK, or message timing policy.

The diagnostics-disabled slim build continues to use the legacy text-log upload path. The diagnostics-enabled build uses the unified ZIP evidence package for local export and remote upload.

## Unified local evidence package

`DiagnosticBundleExporter.writeZip(Context, OutputStream)` is the single package writer used by the local export UI and the diagnostics-enabled remote upload path.

The ZIP contains:

- `manifest.json`: schema/build/device metadata, wall-clock capture time, elapsed-realtime capture time, boot ID when readable, entry hashes, and bounded-log omission/flush flags.
- `collection_status.json`: source-level collection status for runtime logs and the committed diagnostic-history snapshot, including candidate/included file counts, byte counts, file-time range, flush status, omitted files, report count, and warnings.
- `logs/device_log*.txt`: bounded FileLogger runtime logs.
- `reports/diagnostic_history.json`: a consistent JSON snapshot read through `DiagnosticRunHistoryStore`; the active SQLite DB/WAL files are intentionally not copied.

Runtime logs remain bounded to 32 files and 32 MiB. The manifest/status must disclose omitted files and flush timeout; an incomplete collection must not be described as complete. Each ZIP entry has a SHA-256 entry record. The package does not add a new background collector, WakeLock, high-frequency scan, or P2P retry.

## Existing remote upload compatibility

The diagnostics-enabled `uploadLog()` path now:

1. Flushes pending FileLogger writes with the existing bounded 5-second barrier.
2. Calls the same `DiagnosticBundleExporter.writeZip()` used by local export.
3. Retains the generated `diagnostic_bundle_upload_<timestamp>.zip` in the app external-files directory.
4. Wraps the ZIP bytes in GZIP and posts them as `Content-Type: application/gzip` to the unchanged `/api/upload_log` URL with the existing token/device_id query parameters.
5. Refuses to send a GZIP request body larger than the server's 32 MiB request-body limit; the local ZIP remains available for manual export.
6. Does not delete source runtime logs on the diagnostics-enabled path, even if the legacy `clearAfter` flag is set. Failed uploads leave the ZIP on-device.

The current `server2.py` route authenticates the same query parameters, applies `gzip.decompress(body_part)`, and writes the decompressed bytes unchanged to its existing `.log` storage. Therefore the stored object is a ZIP byte stream despite the legacy `.log` suffix. No server protocol or server implementation change is required. The diagnostics-disabled path retains the legacy text concatenation behavior.

## Verification coverage

- Android exporter unit test checks ZIP entries, manifest metadata, collection status, and committed history.
- Python source-contract checks assert that the diagnostics-enabled path uses the shared ZIP exporter, GZIP envelope, 32 MiB guard, and source-log retention.
- Python source-contract checks assert that the unchanged server route decompresses GZIP and persists the resulting payload bytes.
- The transport test verifies GZIP round-trip preserves a ZIP local-header signature.
- Full GitHub Actions completion is still required; an in-progress or partially successful run is not accepted as a completed batch.
- CI success is not a substitute for three-device, ADB-disconnected, screen-off field validation.

## Known limitations / next validation

- Remote storage keeps the legacy `.log` filename; the decompressed content is ZIP. Server-side naming/preview improvements are intentionally out of scope to avoid changing `server2.py`.
- The request-body cap can prevent upload of a near-limit ZIP if the GZIP envelope exceeds 32 MiB. In that case the package remains local and the runtime log records the skip.
- Device/peer/network identifiers can appear in runtime diagnostics. Review the package before sharing it outside the trusted project environment; this batch does not silently rewrite identity fields.
- Confirm on-device that local export opens, remote upload returns HTTP 200, the received server file begins with ZIP signature `PK\x03\x04`, and the ZIP manifest hashes validate. Then run the planned screen-off 20–30 minute tests without ADB.

## Acceptance boundary

This batch is accepted only when the latest branch-head CI run has all jobs completed successfully. Device-level P2P reliability remains unaccepted until the exported packages from the ZTE, Note8, and Redmi 4X field run can reconstruct per-device timelines and message outcomes.
