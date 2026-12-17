# U-09 rescue2 diagnostic upload body/authentication/decompression limits verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify request-body read ordering, declared Content-Length handling, gzip expansion, ZIP member expansion, and compatibility of an authorized compressed upload. Audit-only; no runtime source changes.

## Source findings

In `LogReceiver._handle_upload_log()`:

1. `Content-Length` is converted to int and passed directly to `self.rfile.read(length)`.
2. The complete body is read before query parsing and `RESCUE_SECRET` token comparison.
3. There is no explicit maximum request-body length or rejection of an excessive declared length before the read.
4. After authorization, `gzip.decompress(body)` expands the entire gzip payload in memory; no decompressed-size or expansion-ratio cap is applied.
5. `classify_diagnostic_upload()` uses `ZipFile.testzip()` and subsequent `archive.read()` calls without per-entry or aggregate uncompressed-size limits.
6. `start_log_receiver()` uses `ThreadingHTTPServer`, so simultaneous upload requests are handled by separate request threads. The unbounded body/decompression work therefore also creates a concurrent resource-exhaustion surface.

## Runtime tests

Added `tests/test_u09_rescue2_upload_limits.py`, importing the actual rescue2 module from an isolated copy and invoking the actual `LogReceiver._handle_upload_log()` and `classify_diagnostic_upload()` functions with controlled in-memory request streams.

Four tests passed:

- Unauthorized request: the full 256 KiB body is read before the handler returns 403; no file is stored.
- Excessive declared Content-Length: a declared 1,500,000,000-byte length is passed directly to `rfile.read()` without an earlier size rejection. The fake stream prevents a real allocation.
- Authorized gzip request: a highly compressible payload expands and is written in full; the upload remains accepted (HTTP 200), confirming ordinary authorized compressed upload compatibility.
- ZIP member: a highly compressed member with a 3.9 MiB uncompressed size is visited by the actual ZIP validation path; the classifier has no member-size cap. The archive is classified as a generic ZIP because its diagnostic schema is intentionally incomplete.

Final CI:
- Run: [50178914368](https://github.com/shua00/rebackmyphone3/actions/runs/50178914368)
- Head SHA: `85fa21a685dcc122fd13b105477c32a0afbb8dd6`
- Conclusion: `completed / success`
- Python: 3.13.18
- Compile: `py_compile` succeeded
- Tests: `Ran 4 tests in 0.117s / OK`
- Artifact: [u09-rescue2-upload-limits-log](https://github.com/shua00/rebackmyphone3/actions/runs/50178914368/artifacts/17174142040), ID `17174142040`, SHA-256 `acbb557e132a088c84996a807cc707560f674bf58267becb4e7cd2bf3d3be857`, retained through 2026-12-31.

## Conclusion and severity

U-09 is **runtime-confirmed** for authentication ordering, unbounded declared body read, gzip expansion, and ZIP member decompression. An unauthenticated LAN client can make the threaded receiver read a request body before its token is rejected; an authorized or token-bearing client can cause unbounded gzip/ZIP expansion. Concurrent requests multiply memory and thread pressure.

Keep severity at **Medium** provisionally. This stage demonstrates the missing bounds and execution order; it does not conduct a destructive memory-exhaustion test, establish a precise denial-of-service threshold, or prove remote Internet reachability. The receiver binds to `0.0.0.0`; practical exposure depends on host firewall and LAN reachability.

The test's 1.5 GB Content-Length case uses a fake reader and does not allocate 1.5 GB. The gzip/ZIP tests use small, bounded fixtures to prove expansion without risking the CI runner.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime code was changed; no fix, merge, APK build, deployment, device test, or production build workflow was run.