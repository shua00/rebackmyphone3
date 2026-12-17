"""Static contract for event-driven hotspot topology awareness and shared reconciliation."""

from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
SERVICE = ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java"


class LanHotspotEventContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = SERVICE.read_text(encoding="utf-8")

    def test_startup_seeds_initial_plan_and_registers_event_observer(self):
        self.assertIn("registerLanHotspotStateReceiver();", self.source)
        self.assertIn('refreshLanChatListenerPathPlan(lanCm, "service startup", startupPaths)', self.source)

    def test_receiver_observes_platform_events_and_requests_shared_reconcile(self):
        start = self.source.index("private void registerLanHotspotStateReceiver()")
        end = self.source.index("private void registerNetworkCallback()", start)
        method = self.source[start:end]
        self.assertIn('"android.net.wifi.WIFI_AP_STATE_CHANGED"', method)
        self.assertIn('"android.net.conn.TETHER_STATE_CHANGED"', method)
        self.assertIn("Context.RECEIVER_NOT_EXPORTED", method)
        self.assertIn("registerReceiver(receiver, filter);", method)
        self.assertIn('requestLanPathReconcile("hotspot/tethering event: " + action)', method)
        self.assertNotIn("postDelayed", method)
        self.assertNotIn("new Thread(", method)
        self.assertNotIn("startRescueListener(", method)
        self.assertNotIn("new DatagramSocket", method)

    def test_shared_reconcile_captures_once_and_publishes_chat_and_transfer_under_lock(self):
        start = self.source.index("private boolean refreshWifiLanTransport(String reason)")
        end = self.source.index("/** User-triggered refresh;", start)
        refresh = self.source[start:end]
        lock = refresh.index("synchronized (lanPathReconcileLock)")
        capture = refresh.index("captureLanPathSetForRefresh(cm)")
        chat = refresh.index("refreshLanChatListenerPathPlan(cm, reason, paths, false)")
        transfer = refresh.index("refreshLanTransferTcpListener(reason, cm, paths)")
        self.assertLess(lock, capture)
        self.assertLess(capture, chat)
        self.assertLess(chat, transfer)
        self.assertEqual(1, refresh.count("captureLanPathSetForRefresh(cm)"))

    def test_coordinator_is_bounded_event_driven_and_cancelled_on_destroy(self):
        start = self.source.index("void requestLanPathReconcile(String reason)")
        end = self.source.index("private void executeCoalescedMaintenance(", start)
        coordinator = self.source[start:end]
        self.assertIn("LAN_PATH_RECONCILE_DEBOUNCE_MS = 100L", self.source)
        self.assertIn("lanPathReconcileRerunRequested = true", coordinator)
        self.assertIn("scheduleLanPathReconcileLocked(LAN_PATH_RECONCILE_DEBOUNCE_MS)", coordinator)
        self.assertIn("finishLanPathReconcile()", coordinator)
        self.assertIn("cancelLanPathReconcile();", self.source)
        self.assertNotIn("scheduleAtFixedRate", coordinator)
        self.assertNotIn("scheduleWithFixedDelay", coordinator)

    def test_registration_race_is_closed_and_receiver_is_unregistered(self):
        self.assertIn("if (serviceDestroyed) {", self.source)
        self.assertIn("unregisterReceiver(receiver)", self.source)
        self.assertIn("unregisterReceiver(lanHotspotStateReceiver)", self.source)


if __name__ == "__main__":
    unittest.main()
