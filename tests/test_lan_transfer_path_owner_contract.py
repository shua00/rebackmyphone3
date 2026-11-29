import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class LanTransferPathOwnerContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.service = (ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(encoding="utf-8")
        cls.tcp = (ROOT / "app/src/main/java/com/example/devicefinder/LanTransferTcpListener.java").read_text(encoding="utf-8")
        cls.discovery = (ROOT / "app/src/main/java/com/example/devicefinder/LanTransferDiscovery.java").read_text(encoding="utf-8")
        cls.pairing = (ROOT / "app/src/main/java/com/example/devicefinder/LanTransferPairingControlHost.java").read_text(encoding="utf-8")

    def test_transfer_resource_maps_are_keyed_by_logical_path_identity(self):
        self.assertIn("ConcurrentHashMap<LanPathIdentity, LanTransferTcpListener>", self.service)
        self.assertIn("ConcurrentHashMap<LanPathIdentity, LanTransferPairingControlHost>", self.service)
        self.assertIn("ConcurrentHashMap<LanPathIdentity, LanTransferDiscovery>", self.service)
        self.assertNotIn("ConcurrentHashMap<String, LanTransferTcpListener>", self.service)
        self.assertNotIn("ConcurrentHashMap<String, LanTransferDiscovery>", self.service)

    def test_each_transfer_resource_gets_an_independent_owner_for_shared_path_version(self):
        self.assertIn("new LanPathResourceOwner(version, lanPathLifecycle)", self.service)
        self.assertIn("LanPathResourceOwner owner)", self.service)
        self.assertIn("lanTransferTcpListeners.put(identity, listener)", self.service)
        self.assertIn("lanTransferPairingControlHosts.put(identity, host)", self.service)
        self.assertIn("lanTransferDiscoveries.put(identity, discovery)", self.service)

    def test_snapshot_only_discovery_change_updates_context_without_rebinding_receiver(self):
        self.assertIn("existing.updatePathSnapshot(path, fingerprint)", self.service)
        self.assertIn("private volatile PathSnapshot pathSnapshot", self.discovery)
        self.assertIn("public synchronized void updatePathSnapshot", self.discovery)

    def test_tcp_and_pairing_reuse_same_address_resources_for_snapshot_only_changes(self):
        self.assertIn("path.localAddress.equals(existing.getBoundAddress())", self.service)
        self.assertIn("version.equals(existing.pathVersion())", self.service)

    def test_retired_path_version_revokes_all_three_transfer_owners(self):
        method_start = self.service.index("private void revokeRetiredLanPathOwners(")
        method_end = self.service.index("private void requestRescueListenerRestart(", method_start)
        body = self.service[method_start:method_end]
        self.assertIn("listener.pathVersion()", body)
        self.assertIn("host.pathVersion()", body)
        self.assertIn("discovery.pathVersion()", body)
        self.assertIn("listener.close()", body)
        self.assertIn("host.close()", body)
        self.assertIn("discovery.close()", body)

    def test_peer_directory_still_uses_snapshot_fingerprint_not_path_identity(self):
        self.assertIn("LanTransferPeerDirectory.activatePath(this, fingerprint)", self.service)
        self.assertIn("String fingerprint = path.snapshotFingerprint()", self.service)
        self.assertIn("recordBeaconCandidate(context, packet, localPeerId, snapshot.fingerprint", self.discovery)


if __name__ == "__main__":
    unittest.main()
