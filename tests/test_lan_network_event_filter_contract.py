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
        self.assertIn('refreshWifiLanTransport("Wi-Fi available")', callbacks)
        self.assertIn('refreshWifiLanTransport("Wi-Fi lost")', callbacks)

    def test_filter_compares_only_path_relevant_capabilities_and_link_properties(self):
        source = self.read("LanNetworkEventFilter.java")
        capabilities = self.method(
            source,
            "public synchronized boolean shouldRefreshForCapabilities("
        )
        self.assertIn("LanNetworkPath.isWifiLanNetwork(capabilities)", capabilities)
        link_snapshot = self.method(source, "private static String linkSnapshot(")
        self.assertIn("properties.getInterfaceName()", link_snapshot)
        self.assertIn("address.getHostAddress()", link_snapshot)
        self.assertIn("linkAddress.getPrefixLength()", link_snapshot)
        self.assertIn("LanNetworkPath.isUsableLanIpv4(address)", link_snapshot)
        self.assertNotIn("getDnsServers()", link_snapshot)
        self.assertNotIn("getRoutes()", link_snapshot)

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
