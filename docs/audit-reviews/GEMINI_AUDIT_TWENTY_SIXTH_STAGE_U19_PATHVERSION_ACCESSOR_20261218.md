# U-19 RouteBinding accessor versus full PathVersion validation verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify whether `RouteBinding.isCurrentAndUsable()` omits full `LanPathVersion` equality, whether that can return true for a stale binding after listener replacement, and whether production dispatch boundaries perform the stronger registry check.

## Source findings

- `RouteBinding.isCurrentAndUsable()` checks that the captured listener is usable, route/listener path fingerprints match, and route/listener numeric generations match. It does not compare the binding's captured `pathVersion` with the current listener's complete `LanPathVersion`.
- `LanChatPathRegistry.isCurrentBinding()` performs the stronger checks: captured/current `pathVersion` equality (including service epoch), current listener object identity and generation, and route object identity in the current Peer×Path map.
- TrackingService send/fallback boundaries call both `binding.isCurrentAndUsable()` and `lanChatPathRegistry.isCurrentBinding(binding)`; `isCurrentLanChatTargetBinding()` also checks peer ID and endpoint. `LanAdaptiveRouteSelector` filters candidate bindings through `registry.isCurrentBinding()`.
- Thus the accessor is locally weaker than its name may imply, but current reviewed production dispatch paths add the full PathVersion/registry check.

## Deterministic runtime test

Added `app/src/test/java/com/example/devicefinder/LanPathVersionAccessorAuditTest.java` and a dedicated audit-only workflow.

The test creates two distinct service epochs with the same logical path identity and same numeric path generation, captures a RouteBinding under the old epoch, then replaces the listener with a new socket and new PathVersion while leaving the old socket open. Results:
- `oldBinding.isCurrentAndUsable()` returns true.
- `registry.isCurrentBinding(oldBinding)` returns false.

JUnit XML confirms `tests=1`, `failures=0`, `errors=0`, `skipped=0`.

Final CI:
- Run: [50185394258](https://github.com/shua00/rebackmyphone3/actions/runs/50185394258)
- Head SHA: `feeddeb968e9a47f6807214d7824293498346557`
- Conclusion: `completed / success`
- JDK: 17; Gradle: 8.4
- Task: ` :app:testDebugUnitTest --tests com.example.devicefinder.LanPathVersionAccessorAuditTest `
- Result: `BUILD SUCCESSFUL`; 1/1 JUnit test passed.
- Artifact: [u19-path-version-accessor-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50185394258/artifacts/17176654986), ID `17176654986`, SHA-256 `7c4da584618af8e2bba5febdf5cd65e162ee3d998a1de4e306e795f559533539`, retained through 2026-12-31.

## Conclusion and severity

U-19 is **API-contract gap confirmed**: `isCurrentAndUsable()` alone is not a complete PathVersion freshness check. However, the stronger `isCurrentBinding()` exists and the reviewed TrackingService dispatch/fallback and route-selector call paths use it. No current production send-boundary bypass was found in this review. Keep severity Low and classify as defensive API hardening/documentation/test coverage, not a confirmed stale-route send vulnerability.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.