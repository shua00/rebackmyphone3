"""Static contract for event-driven LAN file-transfer path reconciliation."""

from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
SERVICE = ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java"


class LanTransferEventDrivenContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = SERVICE.read_text(encoding="utf-8")

    def _method(self, signature, next_signature):
        start = self.source.index(signature)
        end = self.source.index(next_signature, start)
        return self.source[start:end]

    def test_no_unconditional_periodic_path_reconciliation_remains(self):
        self.assertNotIn("lanTransferPathRefreshRunnable", self.source)
        self.assertNotIn("periodic LAN path reconciliation", self.source)
        self.assertNotIn("postDelayed(lanTransferPathRefreshRunnable", self.source)

    def test_service_startup_seeds_chat_listener_and_transfer_from_one_snapshot(self):
        start = self.source.index("// Seed Chat, the primary Listener, and Transfer from one immutable startup")
        end = self.source.index("startLocationUpdates();", start)
        startup = self.source[start:end]
        lock = startup.index("synchronized (lanPathReconcileLock)")
        capture = startup.index("currentLanTransferPathSet(lanCm)")
        chat = startup.index("refreshLanChatListenerPathPlan(lanCm, \"service startup\", startupPaths)")
        rescue = startup.index("triggerRescueListener()")
        transfer = startup.index("refreshLanTransferTcpListener(\"service startup\", lanCm, startupPaths)")
        self.assertLess(lock, capture)
        self.assertLess(capture, chat)
        self.assertLess(chat, rescue)
        self.assertLess(rescue, transfer)
        self.assertEqual(1, startup.count("currentLanTransferPathSet(lanCm)"))
        self.assertNotIn("lan-transfer-startup-path-refresh", startup)

    def test_hotspot_and_tethering_events_refresh_chat_and_transfer_paths(self):
        receiver = self._method(
            "private void registerLanHotspotStateReceiver(",
            "private void registerNetworkCallback(",
        )
        self.assertIn("android.net.wifi.WIFI_AP_STATE_CHANGED", receiver)
        self.assertIn("android.net.conn.TETHER_STATE_CHANGED", receiver)
        self.assertIn('requestLanPathReconcile("hotspot/tethering event: " + action)', receiver)
        self.assertNotIn("currentLanTransferPathSet(cm)", receiver)
        refresh = self._method(
            "private boolean refreshWifiLanTransport(String reason)",
            "/** User-triggered refresh;"
        )
        self.assertIn("refreshLanChatListenerPathPlan(cm, reason, paths, false)", refresh)
        self.assertIn("refreshLanTransferTcpListener(reason, cm, paths)", refresh)
        self.assertEqual(1, refresh.count("captureLanPathSetForRefresh(cm)"))

    def test_all_transfer_resource_capture_wrappers_hold_the_shared_reconcile_lock(self):
        cases = (
            ("private void refreshLanTransferTcpListener(String reason)",
             "private void refreshLanTransferTcpListener(String reason, ConnectivityManager cm,",
             "currentLanTransferPathSet(cm)",
             "refreshLanTransferTcpListener(reason, cm, paths)"),
            ("private void refreshLanTransferPairingControlHost(String reason)",
             "private void refreshLanTransferPairingControlHost(String reason, LanTransferPathSet paths)",
             "currentLanTransferPathSet(cm)",
             "refreshLanTransferPairingControlHost(reason, currentLanTransferPathSet(cm))"),
            ("private void refreshLanTransferDiscovery(String reason)",
             "private void refreshLanTransferDiscovery(String reason, LanTransferPathSet paths)",
             "currentLanTransferPathSet(cm)",
             "refreshLanTransferDiscovery(reason, currentLanTransferPathSet(cm))"),
        )
        for signature, next_signature, capture, reconcile in cases:
            with self.subTest(method=signature):
                body = self._method(signature, next_signature)
                lock = body.index("synchronized (lanPathReconcileLock)")
                self.assertLess(lock, body.index(capture))
                self.assertLess(lock, body.index(reconcile))
                self.assertIn("lanDispatchGate.isServiceClosed()", body)

    def test_hotspot_captures_once_and_reconciles_chat_and_transfer_under_shared_lock(self):
        refresh = self._method(
            "private boolean refreshWifiLanTransport(String reason)",
            "/** User-triggered refresh;"
        )
        lock = refresh.index("synchronized (lanPathReconcileLock)")
        capture = refresh.index("captureLanPathSetForRefresh(cm)")
        chat = refresh.index("refreshLanChatListenerPathPlan(cm, reason, paths, false)")
        transfer = refresh.index("refreshLanTransferTcpListener(reason, cm, paths)")
        self.assertLess(lock, capture)
        self.assertLess(capture, chat)
        self.assertLess(chat, transfer)
        self.assertEqual(1, refresh.count("captureLanPathSetForRefresh(cm)"))

    def test_wifi_network_events_still_reconcile_transfer_resources(self):
        start = self.source.index("private boolean refreshWifiLanTransport(")
        end = self.source.index("/** User-triggered refresh;", start)
        refresh = self.source[start:end]
        self.assertIn("refreshLanTransferTcpListener(reason, cm, paths)", refresh)
        start = self.source.index("private static final class WifiLanNetworkCallback")
        end = self.source.index("static final class NetworkCallbackCleanupOwner", start)
        callbacks = self.source[start:end]
        self.assertIn('requestLanPathReconcile("Wi-Fi available")', callbacks)
        self.assertIn('requestLanPathReconcile("Wi-Fi lost")', callbacks)
        self.assertIn('requestLanPathReconcile("Wi-Fi link properties changed")', callbacks)


if __name__ == "__main__":
    unittest.main()
