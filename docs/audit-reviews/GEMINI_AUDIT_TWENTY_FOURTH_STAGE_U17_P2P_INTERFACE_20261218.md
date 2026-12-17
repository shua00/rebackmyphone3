# U-17 Android local-interface Point-to-Point filter verification

Date: 2026-12-18  
Fixed source baseline: `b8e3a2d1e84d850856a184c63b5b1957d8258354`

## Scope

Verify the reported mismatch between Python's local-interface enumerator and Android's `LanNetworkPath.enumerateLocalInterfaceCandidates()`, and trace whether an unrepresented point-to-point private IPv4 interface can flow into the production LAN path selector.

## Source/call-path findings

- Android enumeration filters `!isUp()` and `isLoopback()`, then accepts usable site-local IPv4 + prefix + broadcast; it never calls `NetworkInterface.isPointToPoint()`.
- Python `iter_local_ipv4_candidates()` explicitly excludes both `pointopoint` and `loopback` interface flags.
- TrackingService calls Android enumeration from `currentLanTransferPathSet()` and `enumerateUnrepresentedLanCandidates()`.
- TrackingService excludes interface names represented by ConnectivityManager CELLULAR or VPN transports. An UP private-IPv4 point-to-point interface not represented by those transports is not excluded by that filter.
- `LanTransferPathSelector.select()` accepts a sole complete `LOCAL_INTERFACE_CANDIDATE` with usable private IPv4, prefix, and matching broadcast. The candidate model does not retain a point-to-point attribute, so downstream selection cannot reject it.

## Deterministic source-contract verification

Added `tests/test_u17_point_to_point_filter.py` and a dedicated audit-only workflow. Three tests passed:
1. Android enumerator contains UP/loopback/private-IPv4 checks but no `isPointToPoint()` exclusion.
2. Python enumerator explicitly excludes point-to-point and loopback flags.
3. TrackingService passes unrepresented local candidates to the selector after excluding only interfaces represented as cellular/VPN; the selector accepts a sole complete local candidate without a point-to-point property.

Final CI:
- Run: [50184493207](https://github.com/shua00/rebackmyphone3/actions/runs/50184493207)
- Head SHA: `5672f0a582bbb0e3fe37b8f32779398f96245980`
- Conclusion: `completed / success`
- Python: 3.13.18
- Tests: `Ran 3 tests in 0.010s / OK`
- Artifact: [u17-point-to-point-filter-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50184493207/artifacts/17177280937), ID `17177280937`, SHA-256 `e5dadf13f90eef20f7a8b247c7f46781913b98fa736997c2f3f75d0abfcb9ca5`, retained through 2026-12-31.

## Conclusion and severity

U-17 is **source-confirmed as an Android/Python filter mismatch**, and the TrackingService candidate path shows that an unrepresented P2P interface could reach the selector if it is UP, has private IPv4, a valid prefix and matching broadcast, and is the sole eligible local candidate.

The actual presence of such a third-party/kernel tunnel on a target Android OEM, and whether its route/broadcast semantics make it a usable LAN path, were not reproduced. Do not describe it as an observed production tunnel leak. Keep severity Medium / Pending pending API/OEM device enumeration and route behavior tests.

## Isolation

Only audit test/workflow/marker/report/matrix/tracker materials were added or updated on the audit branch. No production runtime source was modified, fixed, merged, deployed, built into an APK, or tested on a physical device. Production `build.yml` was not triggered.