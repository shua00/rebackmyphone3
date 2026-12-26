import unittest
from pathlib import Path


class PeerRouteAdmissionContractTest(unittest.TestCase):
    def test_peer_row_marker_failure_does_not_abort_current_path_route(self):
        source = Path(
            "app/src/main/java/com/example/devicefinder/TrackingService.java"
        ).read_text(encoding="utf-8")

        marker = source.index(
            "boolean registryMarkerCommitted = store.markPeerRouteRegistryAdmitted("
        )
        ingress = source.index("boolean ingressStillCurrent", marker)
        marker_block = source[marker:ingress]
        self.assertIn("if (!registryMarkerCommitted)", marker_block)
        self.assertNotIn("return;", marker_block)

        release = source.index(
            "LanPeerRouteAdmissionPolicy.shouldReleaseChallengeWaiter(", ingress
        )
        promote = source.index(
            "LanPeerRouteAdmissionPolicy.shouldPromoteCompatibilityCache(", release
        )
        latch = source.index("latch.countDown();", promote)
        self.assertLess(marker, release)
        self.assertLess(release, promote)
        self.assertLess(promote, latch)

        route_check = source[ingress:release]
        self.assertIn("findCurrentPeerRouteBinding", route_check)
        self.assertIn("isCurrentBinding", route_check)
        cache_block = source[promote:latch]
        self.assertIn("verifiedChatPeerRouteVersions.put", cache_block)
        self.assertIn("verifiedChatPeers.put", cache_block)
        self.assertIn("verifiedChatPeerSeen.put", cache_block)


if __name__ == "__main__":
    unittest.main()
