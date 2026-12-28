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

    def test_service_startup_seeds_transfer_resources_once(self):
        start = self.source.index("// Seed the initial plan once;")
        end = self.source.index("startLocationUpdates();", start)
        startup = self.source[start:end]
        self.assertIn("captureLanPathReconcileSnapshot(lanCm)", startup)
        self.assertIn('reconcileLanPathSnapshot(initial, "service startup")', startup)
        self.assertNotIn("buildWifiLanFingerprint(cm)", startup)

    def test_hotspot_and_tethering_events_refresh_chat_and_transfer_paths(self):
        receiver = self._method(
            "private void registerLanHotspotStateReceiver(",
            "private void registerNetworkCallback(",
        )
        self.assertIn("android.net.wifi.WIFI_AP_STATE_CHANGED", receiver)
        self.assertIn("android.net.conn.TETHER_STATE_CHANGED", receiver)
        self.assertIn("captureLanPathReconcileSnapshot(cm)", receiver)
        self.assertIn("reconcileLanPathSnapshot(snapshot, reason)", receiver)
        self.assertIn("wakeAbsentPrimaryListenerAfterPathEvent(reason)", receiver)

    def test_wifi_network_events_still_reconcile_transfer_resources(self):
        start = self.source.index("private void refreshWifiLanTransport(")
        end = self.source.index("/** User-triggered refresh;", start)
        refresh = self.source[start:end]
        self.assertIn("captureLanPathReconcileSnapshot(cm)", refresh)
        self.assertIn("reconcileLanPathSnapshot(snapshot, reason)", refresh)
        self.assertIn("snapshot.wifiFingerprint()", refresh)
        start = self.source.index("private static final class WifiLanNetworkCallback")
        end = self.source.index("static final class NetworkCallbackCleanupOwner", start)
        callbacks = self.source[start:end]
        self.assertIn("requestLanPathReconcile(\"Wi-Fi available\")", callbacks)
        self.assertIn("requestLanPathReconcile(\"Wi-Fi lost\")", callbacks)
        self.assertIn("requestLanPathReconcile(\"Wi-Fi link properties changed\")", callbacks)
        self.assertNotIn("refreshWifiLanTransport(", callbacks)
        coordinator = self._method(
            "void runLanPathReconcileRefresh(",
            "private void finishLanPathReconcile(",
        )
        self.assertIn("refreshWifiLanTransport(reason)", coordinator)
        reconcile = self._method(
            "private boolean reconcileLanPathSnapshot(",
            "private void reconcileLanChatListenerResources(",
        )
        self.assertIn("refreshLanTransferResources(snapshot, reason)", reconcile)


    def test_ambiguous_wifi_keeps_transfer_path_set_complete_without_guessing_chat_primary(self):
        projection = self._method(
            "private LanChatListenerPathPlan projectLanChatListenerPathPlan(",
            "private boolean reconcileLanPathSnapshot(",
        )
        self.assertIn("snapshot.hasAmbiguousWifiSelection()", projection)
        self.assertIn("paths.containsIdentity(previousPlan.primary().identity())", projection)
        self.assertIn("LanChatListenerPathPlan.from(paths, snapshot.preferredWifiNetwork())", projection)

    def test_shared_lifecycle_publication_precedes_best_effort_chat_projection(self):
        reconcile = self._method(
            "private boolean reconcileLanPathSnapshot(",
            "private void reconcileLanChatListenerResources(",
        )
        publish_at = reconcile.index("lanPathLifecycle.reconcileCompletePlan(paths.paths())")
        chat_projection_at = reconcile.index("projectLanChatListenerPathPlan(snapshot, paths)")
        transfer_refresh_at = reconcile.index("refreshLanTransferResources(snapshot, reason)")
        self.assertLess(publish_at, chat_projection_at)
        self.assertLess(chat_projection_at, transfer_refresh_at)
        projection_failure = reconcile[
            chat_projection_at:reconcile.index("lanChatListenerPathPlan = nextPlan", chat_projection_at)
        ]
        self.assertIn("catch (Exception invalidProjection)", projection_failure)
        self.assertNotIn("return false", projection_failure)


    def test_chat_and_transfer_are_independent_consumers_of_the_same_path_set(self):
        resources = self._method(
            "private void refreshLanTransferResources(LanPathReconcileSnapshot snapshot, String reason)",
            "private void refreshLanTransferTcpListener(LanPathSet paths, String reason)",
        )
        self.assertIn("LanPathSet paths = snapshot.pathSet();", resources)
        self.assertIn("refreshLanTransferPairingControlHost(paths, reason)", resources)
        self.assertIn("refreshLanTransferDiscovery(paths, reason)", resources)
        self.assertIn("refreshLanTransferTcpListener(paths, reason)", resources)
        self.assertNotIn("captureLanPathReconcileSnapshot", resources)

    def test_transfer_feature_off_releases_transfer_resources_without_extra_snapshot_capture(self):
        wrapper = self._method(
            "private void refreshLanTransferResourcesFromCurrentSnapshot(",
            "private void refreshLanTransferResources(",
        )
        disabled = wrapper[:wrapper.index("return;")]
        self.assertIn("!LanTransferFeature.isEnabled(this)", disabled)
        self.assertIn("stopLanTransferPairingControlHost();", disabled)
        self.assertIn("closeLanTransferPairingInitiators();", disabled)
        self.assertIn("stopLanTransferDiscovery();", disabled)
        self.assertIn("stopLanTransferTcpListener(", disabled)
        self.assertNotIn("captureLanPathReconcileSnapshot", disabled)
        resources = self._method(
            "private void refreshLanTransferResources(LanPathReconcileSnapshot snapshot, String reason)",
            "private void refreshLanTransferTcpListener(LanPathSet paths, String reason)",
        )
        self.assertIn("!LanTransferFeature.isEnabled(this)", resources)
        self.assertIn("stopLanTransferPairingControlHost();", resources)
        self.assertIn("closeLanTransferPairingInitiators();", resources)
        self.assertIn("stopLanTransferDiscovery();", resources)
        self.assertIn("stopLanTransferTcpListener(", resources)

if __name__ == "__main__":
    unittest.main()
