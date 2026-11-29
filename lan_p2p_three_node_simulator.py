"""Deterministic three-node LAN P2P reference simulator.

This is a scenario oracle for path identity, asymmetric reachability, discovery,
route reuse/fallback, and durable Outbox recovery. It deliberately does not claim
to emulate Android ConnectivityManager, OEM sockets, or real router forwarding.
"""
from __future__ import annotations

from dataclasses import dataclass, field
from typing import Dict, Iterable, List, Optional, Set, Tuple


@dataclass(frozen=True)
class Path:
    identity: str
    ip: str
    subnet: str
    broadcast_domain: str
    broadcast_enabled: bool = True


@dataclass
class Route:
    peer_id: str
    path_id: str
    endpoint_ip: str
    verified_at_ms: int
    expires_at_ms: int


@dataclass
class Node:
    peer_id: str
    paths: Dict[str, Path] = field(default_factory=dict)
    routes: Dict[Tuple[str, str], Route] = field(default_factory=dict)
    durable_messages: Set[str] = field(default_factory=set)
    outbox: Set[str] = field(default_factory=set)
    acked: Set[str] = field(default_factory=set)


class ThreeNodeLanSimulator:
    """Logical-time simulator; every reachability direction is independently controlled."""

    def __init__(self, lease_ms: int = 120_000) -> None:
        self.now_ms = 0
        self.lease_ms = lease_ms
        self.nodes: Dict[str, Node] = {}
        self.unicast: Dict[Tuple[str, str, str, str], bool] = {}
        self.broadcast_blocked: Set[Tuple[str, str]] = set()
        self.dropped_acks: Set[Tuple[str, str]] = set()
        self.discovery_cost_ms = 1_200
        self.reuse_cost_ms = 80
        self.events: List[dict] = []

    def add_node(self, peer_id: str) -> Node:
        node = self.nodes.setdefault(peer_id, Node(peer_id))
        return node

    def attach_path(self, peer_id: str, path: Path) -> None:
        self.add_node(peer_id).paths[path.identity] = path
        self.events.append({"at": self.now_ms, "event": "path.add", "peer": peer_id,
                            "path": path.identity})

    def detach_path(self, peer_id: str, path_id: str) -> None:
        node = self.nodes[peer_id]
        node.paths.pop(path_id, None)
        for key in [k for k in node.routes if k[1] == path_id]:
            node.routes.pop(key, None)
        self.events.append({"at": self.now_ms, "event": "path.remove", "peer": peer_id,
                            "path": path_id})

    def allow_unicast(self, source: str, source_path: str,
                      target: str, target_path: str, allowed: bool = True) -> None:
        self.unicast[(source, source_path, target, target_path)] = allowed

    def block_broadcast(self, source_domain: str, target_domain: str,
                        blocked: bool = True) -> None:
        pair = (source_domain, target_domain)
        if blocked:
            self.broadcast_blocked.add(pair)
        else:
            self.broadcast_blocked.discard(pair)

    def _can_unicast(self, source: str, source_path: str,
                     target: str, target_path: str) -> bool:
        explicit = self.unicast.get((source, source_path, target, target_path))
        if explicit is not None:
            return explicit
        a = self.nodes[source].paths[source_path]
        b = self.nodes[target].paths[target_path]
        return a.broadcast_domain == b.broadcast_domain

    def _discover(self, source: str, target: str, target_path: Path) -> Optional[Route]:
        source_node = self.nodes[source]
        for source_path in source_node.paths.values():
            if (source_path.broadcast_enabled
                    and source_path.broadcast_domain == target_path.broadcast_domain
                    and (source_path.broadcast_domain, target_path.broadcast_domain)
                    not in self.broadcast_blocked
                    and self._can_unicast(source, source_path.identity,
                                          target, target_path.identity)):
                self.now_ms += self.discovery_cost_ms
                route = Route(target, source_path.identity, target_path.ip,
                              self.now_ms, self.now_ms + self.lease_ms)
                source_node.routes[(target, source_path.identity)] = route
                self.events.append({"at": self.now_ms, "event": "route.verified",
                                    "source": source, "target": target,
                                    "path": source_path.identity})
                return route
        return None

    def send(self, source: str, target: str, message_id: str) -> Tuple[bool, int]:
        started = self.now_ms
        sender, receiver = self.nodes[source], self.nodes[target]
        if message_id in sender.acked:
            return True, 0

        candidates = sorted(
            (r for (peer, _), r in sender.routes.items()
             if peer == target and r.expires_at_ms > self.now_ms
             and r.path_id in sender.paths),
            key=lambda r: r.verified_at_ms, reverse=True)

        delivered = False
        for route in candidates:
            target_path = next((p for p in receiver.paths.values()
                                if p.ip == route.endpoint_ip), None)
            if target_path and self._can_unicast(source, route.path_id,
                                                 target, target_path.identity):
                self.now_ms += self.reuse_cost_ms
                delivered = True
                break
            # A failed route is not silently treated as a successful UDP send.
            sender.routes.pop((target, route.path_id), None)

        if not delivered:
            for target_path in receiver.paths.values():
                route = self._discover(source, target, target_path)
                if route and self._can_unicast(source, route.path_id,
                                               target, target_path.identity):
                    delivered = True
                    break

        if not delivered:
            sender.outbox.add(message_id)
            self.events.append({"at": self.now_ms, "event": "outbox.pending",
                                "source": source, "target": target, "id": message_id})
            return False, self.now_ms - started

        receiver.durable_messages.add(message_id)
        if (source, target) not in self.dropped_acks:
            sender.acked.add(message_id)
            sender.outbox.discard(message_id)
            self.events.append({"at": self.now_ms, "event": "message.acked",
                                "source": source, "target": target, "id": message_id})
        else:
            sender.outbox.add(message_id)
        return True, self.now_ms - started

    def recover_outbox(self, source: str, target: str) -> int:
        sender, receiver = self.nodes[source], self.nodes[target]
        recovered = 0
        for message_id in sorted(tuple(sender.outbox)):
            if message_id in sender.acked:
                sender.outbox.discard(message_id)
                continue
            delivered, _ = self.send(source, target, message_id)
            if delivered and message_id in sender.acked:
                recovered += 1
        return recovered

    def assert_invariants(self) -> None:
        for node in self.nodes.values():
            for (peer, path_id), route in node.routes.items():
                assert peer == route.peer_id
                assert path_id == route.path_id
                assert path_id in node.paths, "route survived retirement of its own path"
            assert node.acked <= node.outbox.union(node.acked)
        for source, node in self.nodes.items():
            for message_id in node.acked:
                assert any(message_id in peer.durable_messages
                           for peer_id, peer in self.nodes.items() if peer_id != source), (
                    "sender ACK ledger cannot outrun receiver durable persistence"
                )


def reference_three_phone_topology() -> ThreeNodeLanSimulator:
    sim = ThreeNodeLanSimulator()
    sim.add_node("zte")
    sim.add_node("note8")
    sim.add_node("r4x")
    sim.attach_path("zte", Path("zte-sta", "192.168.1.8", "192.168.1.0/24", "router2"))
    sim.attach_path("zte", Path("zte-ap", "192.168.210.67", "192.168.210.0/24", "zte-hotspot"))
    sim.attach_path("note8", Path("note8-sta", "192.168.1.71", "192.168.1.0/24", "router2"))
    sim.attach_path("r4x", Path("r4x-router2", "192.168.1.42", "192.168.1.0/24", "router2"))
    return sim
