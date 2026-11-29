import unittest

from lan_p2p_three_node_simulator import (
    Path,
    ThreeNodeLanSimulator,
    reference_three_phone_topology,
)


class ThreeNodeLanSimulatorTest(unittest.TestCase):
    def test_first_message_discovers_and_second_reuses_verified_route(self):
        sim = reference_three_phone_topology()
        ok1, first_ms = sim.send("note8", "zte", "m-1")
        ok2, second_ms = sim.send("note8", "zte", "m-2")
        self.assertTrue(ok1)
        self.assertTrue(ok2)
        self.assertGreater(first_ms, second_ms)
        self.assertEqual(second_ms, sim.reuse_cost_ms)
        sim.assert_invariants()

    def test_all_six_directions_on_shared_lan_are_independent_and_work(self):
        sim = reference_three_phone_topology()
        directions = [
            ("zte", "note8"), ("note8", "zte"),
            ("zte", "r4x"), ("r4x", "zte"),
            ("note8", "r4x"), ("r4x", "note8"),
        ]
        for index, (source, target) in enumerate(directions):
            delivered, _ = sim.send(source, target, "matrix-%d" % index)
            self.assertTrue(delivered, "%s -> %s" % (source, target))
        sim.assert_invariants()

    def test_same_ip_subnet_does_not_imply_same_broadcast_domain(self):
        sim = ThreeNodeLanSimulator()
        sim.attach_path("a", Path("a-wifi", "192.168.1.10", "192.168.1.0/24", "vlan-a"))
        sim.attach_path("b", Path("b-wifi", "192.168.1.20", "192.168.1.0/24", "vlan-b"))
        delivered, _ = sim.send("a", "b", "isolated")
        self.assertFalse(delivered)
        self.assertIn("isolated", sim.nodes["a"].outbox)

    def test_asymmetric_unicast_is_not_misreported_as_bidirectional(self):
        sim = reference_three_phone_topology()
        sim.allow_unicast("r4x", "r4x-router2", "zte", "zte-sta", False)
        sent, _ = sim.send("r4x", "zte", "one-way-fail")
        reverse, _ = sim.send("zte", "r4x", "reverse-ok")
        self.assertFalse(sent)
        self.assertTrue(reverse)

    def test_r4x_network_switch_retires_only_its_old_path(self):
        sim = reference_three_phone_topology()
        self.assertTrue(sim.send("note8", "zte", "before-switch")[0])
        sim.detach_path("r4x", "r4x-router2")
        sim.attach_path("r4x", Path(
            "r4x-router1", "192.168.1.42", "192.168.1.0/24", "router1"
        ))
        self.assertTrue(sim.send("note8", "zte", "note-zte-still-works")[0])
        self.assertFalse(sim.send("r4x", "zte", "r4x-now-isolated")[0])
        sim.assert_invariants()

    def test_outbox_recovers_after_path_returns_and_is_idempotent(self):
        sim = reference_three_phone_topology()
        sim.allow_unicast("r4x", "r4x-router2", "zte", "zte-sta", False)
        delivered, _ = sim.send("r4x", "zte", "queued-1")
        self.assertFalse(delivered)
        sim.allow_unicast("r4x", "r4x-router2", "zte", "zte-sta", True)
        self.assertEqual(sim.recover_outbox("r4x", "zte"), 1)
        self.assertIn("queued-1", sim.nodes["zte"].durable_messages)
        self.assertIn("queued-1", sim.nodes["r4x"].acked)
        self.assertNotIn("queued-1", sim.nodes["r4x"].outbox)
        self.assertEqual(sim.recover_outbox("r4x", "zte"), 0)
        sim.assert_invariants()

    def test_ack_loss_does_not_duplicate_receiver_persistence(self):
        sim = reference_three_phone_topology()
        sim.dropped_acks.add(("note8", "zte"))
        self.assertTrue(sim.send("note8", "zte", "ack-lost")[0])
        self.assertIn("ack-lost", sim.nodes["note8"].outbox)
        self.assertEqual(len(sim.nodes["zte"].durable_messages), 1)
        sim.dropped_acks.remove(("note8", "zte"))
        sim.recover_outbox("note8", "zte")
        self.assertEqual(len(sim.nodes["zte"].durable_messages), 1)
        self.assertIn("ack-lost", sim.nodes["note8"].acked)
        sim.assert_invariants()


if __name__ == "__main__":
    unittest.main()
