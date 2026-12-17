"""U-17 source-contract checks for Android/Python point-to-point filtering."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA_PATH = ROOT / "app/src/main/java/com/example/devicefinder/LanNetworkPath.java"
PYTHON_PATH = ROOT / "lan_p2p_network_paths.py"


def extract_braced_method(source, signature):
    start = source.index(signature)
    open_brace = source.index("{", start)
    depth = 0
    for index in range(open_brace, len(source)):
        if source[index] == "{":
            depth += 1
        elif source[index] == "}":
            depth -= 1
            if depth == 0:
                return source[open_brace:index + 1]
    raise AssertionError(f"Unclosed method body: {signature}")


class U17PointToPointFilterTests(unittest.TestCase):
    def test_android_local_interface_enumerator_omits_point_to_point_filter(self):
        source = JAVA_PATH.read_text(encoding="utf-8")
        method = extract_braced_method(
            source, "public static List<LanNetworkPath> enumerateLocalInterfaceCandidates()")
        self.assertIn("networkInterface.isUp()", method)
        self.assertIn("networkInterface.isLoopback()", method)
        self.assertIn("isUsableLanIpv4(address)", method)
        self.assertNotIn("isPointToPoint()", method)

    def test_python_local_interface_enumerator_explicitly_excludes_point_to_point(self):
        source = PYTHON_PATH.read_text(encoding="utf-8")
        self.assertIn('"pointopoint" in flag_tokens', source)
        self.assertIn('"loopback" in flag_tokens', source)

    def test_tracking_service_can_pass_unrepresented_private_p2p_candidate_to_selector(self):
        service = (ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8")
        selector = (ROOT / "app/src/main/java/com/example/devicefinder/LanTransferPathSelector.java").read_text(
            encoding="utf-8")
        self.assertIn("LanNetworkPath.enumerateLocalInterfaceCandidates()", service)
        self.assertIn("!excludedInterfaces.contains(candidate.interfaceName)", service)
        self.assertIn("TRANSPORT_CELLULAR", service)
        self.assertIn("TRANSPORT_VPN", service)
        self.assertIn("candidate.kind == LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE", selector)
        self.assertIn("isComplete(candidate, true)", selector)
        self.assertNotIn("isPointToPoint", selector)



if __name__ == "__main__":
    unittest.main()
