from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/example/devicefinder"


class LanNetworkEventFilterContractTests(unittest.TestCase):
    def read(self, name):
        return (JAVA / name).read_text(encoding="utf-8")

    def method(self, source, signature):
        start = source.index(signature)
        brace = source.index("{", start)
        depth = 0
        for index in range(brace, len(source)):
            if source[index] == "{":
                depth += 1
            elif source[index] == "}":
                depth -= 1
                if depth == 0:
                    return source[start:index + 1]
        raise AssertionError(f"Unclosed Java method: {signature}")

    def test_wifi_callback_filters_semantically_unchanged_events(self):
        service = self.read("TrackingService.java")
        callbacks = self.method(service, "private static final class WifiLanNetworkCallback")
        self.assertIn("lanNetworkEventFilter.onAvailable(network)", callbacks)
        self.assertIn("lanNetworkEventFilter.onLost(network)", callbacks)
        self.assertIn("shouldRefreshForCapabilities(network, capabilities)", callbacks)
        self.assertIn("shouldRefreshForLinkProperties(network, linkProperties)", callbacks)
        self.assertIn('requestLanPathReconcile("Wi-Fi available")', callbacks)
        self.assertIn('requestLanPathReconcile("Wi-Fi lost")', callbacks)
        self.assertIn('requestLanPathReconcile("Wi-Fi capabilities changed")', callbacks)
        self.assertIn('requestLanPathReconcile("Wi-Fi link properties changed")', callbacks)

    def test_default_network_generation_change_refreshes_environment_snapshot_without_peer_reset(self):
        service = self.read("TrackingService.java")
        refresh = self.method(service, "private void refreshPeerRoutesForNetworkChange(String reason)")
        changed = refresh.index("generation != previous")
        environment_refresh = refresh.index('requestLanPathReconcile("default network environment changed: " + reason)')
        self.assertLess(changed, environment_refresh)
        modern_path = refresh[environment_refresh:refresh.index(
            'FileLogger.logD("CHAT", "默认网络路径变化但保留 LAN peer', environment_refresh
        )]
        self.assertNotIn("invalidateVerifiedChatPeers", modern_path)
        self.assertIn("Build.VERSION.SDK_INT < Build.VERSION_CODES.M", refresh[:environment_refresh])

    def test_startup_snapshot_capture_and_publication_share_reconcile_lock(self):
        service = self.read("TrackingService.java")
        startup_refresh = self.method(
            service,
            "private void refreshLanChatListenerPathPlan(ConnectivityManager cm, String reason)"
        )
        self.assertTrue(startup_refresh.index("serviceDestroyed || lanDispatchGate.isServiceClosed()")
                        < startup_refresh.index("synchronized (lanPathReconcileLock)"))
        lock = startup_refresh.index("synchronized (lanPathReconcileLock)")
        capture_and_publish = startup_refresh.index(
            "refreshLanChatListenerPathPlan(cm, reason, currentLanTransferPathSet(cm))"
        )
        self.assertLess(lock, capture_and_publish)
        self.assertIn("slow startup snapshot captured first could overwrite a newer callback", startup_refresh)

    def test_filter_compares_only_path_relevant_capabilities_and_link_properties(self):
        source = self.read("LanNetworkEventFilter.java")
        capabilities = self.method(
            source,
            "public synchronized boolean shouldRefreshForCapabilities("
        )
        self.assertIn("LanNetworkPath.isWifiLanNetwork(capabilities)", capabilities)
        link_snapshot = self.method(source, "private static String linkSnapshot(")
        self.assertIn("properties.getInterfaceName()", link_snapshot)
        self.assertIn("properties.getLinkAddresses()", link_snapshot)
        self.assertIn("linkAddress.toString()", link_snapshot)
        self.assertIn("properties.getRoutes()", link_snapshot)
        self.assertIn("route.toString()", link_snapshot)
        self.assertNotIn("getDnsServers()", link_snapshot)

    def test_filter_is_bounded_and_does_not_create_polling_or_workers(self):
        source = self.read("LanNetworkEventFilter.java")
        self.assertIn("MAX_TRACKED_NETWORKS = 32", source)
        self.assertIn("trim(wifiLanMembership, network)", source)
        self.assertIn("trim(linkSnapshots, network)", source)
        for forbidden in ("Thread(", "new Timer", "scheduleAtFixedRate",
                          "scheduleWithFixedDelay", "Thread.sleep", "postDelayed"):
            self.assertNotIn(forbidden, source)


if __name__ == "__main__":
    unittest.main()
