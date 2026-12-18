import ast
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
JAVA_ROOT = ROOT / "app/src/main/java/com/example/devicefinder"


def method_body(source, signature, next_signature):
    start = source.index(signature)
    end = source.index(next_signature, start)
    return source[start:end]


class U24ListenerReadyResourceOwnerAuditTest(unittest.TestCase):
    def test_instance_ready_accessor_is_local_state_not_resource_authorization(self):
        source = (JAVA_ROOT / "LanChatListenerInstance.java").read_text(encoding="utf-8")
        body = method_body(
            source,
            "public synchronized boolean isIngressReady()",
            "public synchronized boolean isStopRequested()",
        )
        self.assertIn("return ingressReady && !stopRequested;", body)
        self.assertNotIn("resourceOwner", body)
        self.assertNotIn("isActive()", body)

    def test_runtime_current_lease_checks_shared_active_resource_owner(self):
        source = (JAVA_ROOT / "LanChatListenerRuntime.java").read_text(encoding="utf-8")
        body = method_body(
            source,
            "public synchronized boolean isCurrent(Lease lease)",
            "public synchronized Lease get(String pathFingerprint)",
        )
        self.assertIn("lease.resourceOwner == lease.registryListener.resourceOwner", body)
        self.assertIn("lease.resourceOwner == null || lease.resourceOwner.isActive()", body)
        self.assertIn("lease.pathVersion.equals(lease.registryListener.pathVersion)", body)

    def test_only_production_ready_gate_composes_instance_ready_with_lease_and_path_checks(self):
        service_path = JAVA_ROOT / "TrackingService.java"
        source = service_path.read_text(encoding="utf-8")
        body = method_body(
            source,
            "private boolean isPathUnicastListenerReady(LanNetworkPath path)",
            "private void startSecondaryLanChatBroadcastIngressListener",
        )
        self.assertIn("instance != null && instance.isIngressReady() && lease != null", body)
        self.assertIn("lease.pathVersion.equals(instance.pathVersion)", body)
        self.assertIn("lanChatListenerRuntime.isCurrent(lease)", body)
        self.assertIn("lanPathLifecycle.isCurrent(lease.pathVersion)", body)

        # Ensure no other production Java class consumes the local READY accessor as
        # an authorization predicate without going through the reviewed service gate.
        consumers = []
        for java_file in JAVA_ROOT.glob("*.java"):
            text = java_file.read_text(encoding="utf-8")
            if ".isIngressReady()" in text:
                consumers.append(java_file.name)
        self.assertEqual(["TrackingService.java"], sorted(consumers))


if __name__ == "__main__":
    unittest.main()
