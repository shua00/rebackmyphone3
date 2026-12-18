import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app/src/main/java/com/example/devicefinder/LanNetworkEventFilter.java"


class U25NetworkMembershipEvictionSupplementTest(unittest.TestCase):
    def test_both_maps_have_independent_hard_caps_and_keep_current_network(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertIn("private static final int MAX_TRACKED_NETWORKS = 32;", source)
        trim = source[source.index("private static <T> void trim("):]
        self.assertIn("while (values.size() > MAX_TRACKED_NETWORKS)", trim)
        self.assertIn("if (!candidate.equals(keep))", trim)
        self.assertIn("values.remove(remove)", trim)

    def test_membership_reentry_clears_old_link_snapshot_and_loss_clears_both_maps(self):
        source = SOURCE.read_text(encoding="utf-8")
        available = source[source.index("public synchronized boolean onAvailable"):
                           source.index("public synchronized boolean onLost")]
        lost = source[source.index("public synchronized boolean onLost"):
                      source.index("public synchronized boolean shouldRefreshForCapabilities")]
        self.assertIn("if (changed) linkSnapshots.remove(network)", available)
        self.assertIn("trim(wifiLanMembership, network)", available)
        self.assertIn("wifiLanMembership.remove(network)", lost)
        self.assertIn("linkSnapshots.remove(network)", lost)

    def test_link_snapshot_cache_is_also_bounded(self):
        source = SOURCE.read_text(encoding="utf-8")
        snapshot = source[source.index("synchronized boolean shouldRefreshForLinkSnapshot"):
                          source.index("private static String linkSnapshot")]
        self.assertIn("trim(linkSnapshots, network)", snapshot)


if __name__ == "__main__":
    unittest.main()
