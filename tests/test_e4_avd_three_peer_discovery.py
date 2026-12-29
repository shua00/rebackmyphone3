import unittest
from tools.e4_avd_three_peer_discovery import (
    LifecycleError, parse_protocol_result,
    validate_authenticated_peer_readiness, validate_empty_peer_readiness,
)

class E4ThreePeerDiscoveryTests(unittest.TestCase):
    def test_parse_requires_role_and_success(self):
        result = parse_protocol_result("sender",
            'E4_PROTOCOL_RESULT={"ok":true,"role":"sender","action":"stop","stopped":true}\n')
        self.assertTrue(result["stopped"])

    def test_parse_rejects_missing_result(self):
        with self.assertRaisesRegex(LifecycleError, "no E4_PROTOCOL_RESULT"):
            parse_protocol_result("sender", "OK (1 test)")

    def test_parse_rejects_wrong_role_or_failed_command(self):
        with self.assertRaisesRegex(LifecycleError, "action failed"):
            parse_protocol_result("sender",
                'E4_PROTOCOL_RESULT={"ok":false,"role":"receiver"}')

    def test_initial_state_requires_both_peers_empty(self):
        validate_empty_peer_readiness({"allPeersReady": False, "peerReadiness": [
            {"peerId":"e4_receiver","peerRowCount":0,"routeBindingCurrent":False,"ready":False},
            {"peerId":"e4_observer","peerRowCount":0,"routeBindingCurrent":False,"ready":False}]})

    def test_initial_state_rejects_preseeded_peer(self):
        with self.assertRaisesRegex(LifecycleError, "preseeded"):
            validate_empty_peer_readiness({"allPeersReady":False,"peerReadiness":[
                {"peerId":"e4_receiver","peerRowCount":1,"routeBindingCurrent":True,"ready":True},
                {"peerId":"e4_observer","peerRowCount":0,"routeBindingCurrent":False,"ready":False}]})

    def test_two_authenticated_routes_require_current_binding_and_exact_endpoints(self):
        result={"allPeersReady":True,"readyPeerCount":2,"peerReadiness":[
            {"peerId":"e4_receiver","peerRowCount":1,"routeBindingCurrent":True,"ready":True,
             "endpoint":"10.0.2.17:8888","pathFingerprint":"wifi-A","listenerGeneration":4},
            {"peerId":"e4_observer","peerRowCount":1,"routeBindingCurrent":True,"ready":True,
             "endpoint":"10.0.2.16:8888","pathFingerprint":"wifi-A","listenerGeneration":4}]}
        routes=validate_authenticated_peer_readiness(
            result,{"e4_receiver":"10.0.2.17","e4_observer":"10.0.2.16"})
        self.assertEqual(set(routes),{"e4_receiver","e4_observer"})

    def test_two_routes_reject_wrong_ip_or_missing_binding(self):
        result={"allPeersReady":True,"readyPeerCount":2,"peerReadiness":[
            {"peerId":"e4_receiver","peerRowCount":1,"routeBindingCurrent":True,"ready":True,
             "endpoint":"10.0.2.99:8888","pathFingerprint":"wifi-A","listenerGeneration":4},
            {"peerId":"e4_observer","peerRowCount":1,"routeBindingCurrent":False,"ready":False,
             "endpoint":"10.0.2.16:8888","pathFingerprint":"wifi-A","listenerGeneration":4}]}
        with self.assertRaises(LifecycleError):
            validate_authenticated_peer_readiness(
                result,{"e4_receiver":"10.0.2.17","e4_observer":"10.0.2.16"})

if __name__ == "__main__":
    unittest.main()
