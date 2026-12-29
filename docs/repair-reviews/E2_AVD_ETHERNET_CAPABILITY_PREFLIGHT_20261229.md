# E2 AVD Ethernet Capability Preflight — 2026-12-29

## Scope

This batch evaluates whether a stock Android Emulator system image can provide a real Android Ethernet Network for the Device Finder dual-LAN-path acceptance harness.

- Repository: `shua00/rebackmyphone3`
- Work branch: `integration/device-finder-mainline`
- Final tested commit: `aaecc150658e62e8aff840dc00a73831df426b95`
- No Android application runtime code changed.
- No production branch, real device, deployed service, or Armbian environment was touched.
- No Cellular or VPN Network is accepted as a substitute for an Ethernet LAN Path.

## Evidence

### Existing API 30 Google APIs image / TAP PoC

The previous E2 TAP PoC (Run `52526370867`) used `system-images;android-30;google_apis;x86_64`. The additional QEMU NIC did not appear in the Guest; `dumpsys ethernet` reported no Ethernet service. The Guest's second Android Network was Cellular, which is not eligible as a LAN Path.

### API 31 default x86_64 image

Workflow: `.github/workflows/e2-aosp-ethernet-capability-preflight.yml`

- Run `52528940945`: first diagnostic implementation exited early while probing a missing MAC; this was a harness error, not a system-image verdict.
- Run `52529370326`: diagnostic commands were made best-effort; the Guest booted, but the `ip link` inspection returned a permission error before the Ethernet service dump could be collected. This run was inconclusive about Ethernet service.
- Run `52531341513`: corrected evidence collection completed. Artifact ID: `18149760423`.
  - Installed image: `system-images;android-31;default;x86_64`, revision 5.
  - Emulator: 37.3.10.0.
  - Android Guest boot completed.
  - `dumpsys ethernet`: `Can't find service: ethernet`.
  - No Ethernet feature/service registration was reported.
  - Guest interfaces: `eth0` and `wlan0`.
  - `eth0` was Network 101 with `Transports: CELLULAR`; `wlan0` was Network 100 with `Transports: WIFI`.
  - Configured QEMU NIC MAC `52:54:00:31:00:01` was not visible in the Guest.
  - The observed paths are not two LAN Paths: one is Cellular, and the Guest has no Ethernet Network.

Run `52531341513` is a completed, expected capability-gate failure. It does not indicate an application runtime regression.

## Platform-source findings

- Android 12 EthernetTracker supports tracking multiple interfaces; this is a better framework baseline than Android 11's single-interface implementation. See https://android.googlesource.com/platform/frameworks/opt/net/ethernet/+/refs/heads/android12-d1-s6-release/java/com/android/server/ethernet/EthernetTracker.java
- The Android 12 generic Automotive image family does include Ethernet interface configuration, but the AOSP Automotive overlay configures `eth0;11,12,14;;`, omitting `NET_CAPABILITY_NOT_RESTRICTED`. The upstream change explicitly says it restricts Ethernet by default to prioritize Wi-Fi. That makes it unsuitable as an unmodified third-party-app LAN-path test fixture. See https://android.googlesource.com/device/generic/car/+/94942e4d8be0df7fabcb34e08a5a46e0103ad0a2/common/overlay/frameworks/base/core/res/res/values/config.xml and https://android.googlesource.com/device/generic/car/+/94942e4d8be0df7fabcb34e08a5a46e0103ad0a2%5E!/
- The Android 11 `aosp_x86_64` product file does not itself declare the Ethernet permission feature in the inspected release target; older historical product files that did so are not sufficient evidence for a current SDK image. See https://android.googlesource.com/platform/build/+/refs/tags/android-11.0.0_r46/target/product/aosp_x86_64.mk

## Conclusion

The API 31 default SDK image is not a viable Ethernet-capable AVD for this acceptance harness. The tested stock images do not currently establish a usable, app-accessible Ethernet Network plus Wi-Fi Network on distinct LAN subnets.

Do not weaken production path eligibility, relabel Cellular, or treat a QEMU NIC / TAP host interface as proof that Android registered an Ethernet Network.

## Next decision

Stop blind system-image substitutions. The next viable experiment should be a deliberately constructed test-only Android image or VM fixture with all of the following verified before any Path A/B scenario is attempted:

1. Android Ethernet service is present and running.
2. A Guest Ethernet interface is visible and receives a DHCP lease from the isolated LAN.
3. ConnectivityManager publishes that interface as `TRANSPORT_ETHERNET`.
4. The Ethernet Network is usable by an ordinary non-privileged Device Finder app (not restricted).
5. Wi-Fi remains a separate Network on a different subnet.
6. A second independent Path can be exercised without treating Cellular/VPN as LAN.

AOSP image customization/build cost and the Cuttlefish alternative should be compared before choosing the next fixture. No full Path A→Path B test should run until these gates pass.

## Sensing and energy assessment

This was CI-only image capability work. It adds no app runtime polling, wakeups, scans, listeners, sockets, or multicast-lock lifetime. It consumes CI runner time, image download bandwidth, and temporary VM resources. No phone idle-energy measurement was made; no near-zero-energy claim is made.
