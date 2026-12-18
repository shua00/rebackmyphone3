import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
JAVA_ROOT = ROOT / "app/src/main/java/com/example/devicefinder"


def extract(source, start, end):
    begin = source.index(start)
    finish = source.index(end, begin)
    return source[begin:finish]


class U25WifiAvailableOptimisticMembershipAuditTest(unittest.TestCase):
    def test_wifi_callback_routes_each_membership_event_through_semantic_filter(self):
        source = (JAVA_ROOT / "TrackingService.java").read_text(encoding="utf-8")
        callback = extract(
            source,
            "private static final class WifiLanNetworkCallback",
            "private static final class NetworkCallbackCleanupOwner",
        )
        available = extract(callback, "public void onAvailable(Network network)",
                            "public void onLost(Network network)")
        capabilities = extract(callback, "public void onCapabilitiesChanged",
                               "public void onLinkPropertiesChanged")
        links = callback[callback.index("public void onLinkPropertiesChanged"):]
        self.assertIn("lanNetworkEventFilter.onAvailable(network)", available)
        self.assertIn('requestLanPathReconcile("Wi-Fi available")', available)
        self.assertIn("lanNetworkEventFilter.shouldRefreshForCapabilities", capabilities)
        self.assertIn('requestLanPathReconcile("Wi-Fi capabilities changed")', capabilities)
        self.assertIn("lanNetworkEventFilter.shouldRefreshForLinkProperties", links)
        self.assertIn('requestLanPathReconcile("Wi-Fi link properties changed")', links)

    def test_reconcile_coordinator_coalesces_pending_events_and_lifecycle_deduplicates_same_snapshot(self):
        service = (JAVA_ROOT / "TrackingService.java").read_text(encoding="utf-8")
        request = extract(
            service,
            "void requestLanPathReconcile(String reason)",
            "private void scheduleLanPathReconcileLocked",
        )
        self.assertIn("pendingLanPathReconcileReasons.add(reason)", request)
        self.assertIn("if (lanPathReconcileRunning)", request)
        self.assertIn("lanPathReconcileRerunRequested = true", request)
        self.assertIn("if (lanPathReconcileScheduled) return", request)

        lifecycle = (JAVA_ROOT / "LanPathLifecycle.java").read_text(encoding="utf-8")
        reconcile = extract(
            lifecycle,
            "public synchronized Reconciliation reconcileCompletePlan",
            "public synchronized Snapshot currentSnapshot()",
        )
        self.assertIn("previous.snapshotFingerprint.equals(nextFingerprint)", reconcile)
        self.assertIn("return new Reconciliation(previous, previous", reconcile)

    def test_wifi_transport_and_vpn_exclusion_are_explicit(self):
        path = (JAVA_ROOT / "LanNetworkPath.java").read_text(encoding="utf-8")
        self.assertIn("capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)", path)
        self.assertIn("capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)", path)
        self.assertIn("return wifiTransport && !vpnTransport;", path)


if __name__ == "__main__":
    unittest.main()
