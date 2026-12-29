#!/usr/bin/env python3
"""Validate scenario-specific AVD role assignments before any Guest is launched.

This is host-side CI tooling only. It does not start emulators or issue ADB commands.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any

SUPPORTED_ROLES = frozenset({"sender", "receiver", "observer"})
SCENARIOS = {
    "gate0_topology": {
        "required_roles": frozenset({"sender", "receiver"}),
        "required_capabilities": frozenset({"avd_boot", "guest_network_preflight", "gate0_udp_topology"}),
    },
    "gate1_chat": {
        "required_roles": frozenset({"sender", "receiver"}),
        "required_capabilities": frozenset({"avd_boot", "guest_network_preflight", "gate1_chat_delivery"}),
    },
    "gate2_transfer": {
        "required_roles": frozenset({"sender", "receiver"}),
        "required_capabilities": frozenset({"avd_boot", "guest_network_preflight", "gate2_file_transfer"}),
    },
    "full": {
        "required_roles": frozenset({"sender", "receiver"}),
        "required_capabilities": frozenset({
            "avd_boot", "guest_network_preflight", "gate0_udp_topology",
            "gate1_chat_delivery", "network_loss_recovery", "callback_burst",
            "gate2_file_transfer", "process_restart_recovery",
            "per_role_diagnostics", "bounded_cleanup",
        }),
    },
    "three_peer_discovery": {
        "required_roles": frozenset({"sender", "receiver", "observer"}),
        "required_capabilities": frozenset({
            "avd_boot", "guest_network_preflight", "per_role_diagnostics",
            "bounded_cleanup", "authenticated_peer_discovery",
            "peer_route_binding_validation",
        }),
    },
    "three_role_lifecycle": {
        "required_roles": frozenset({"sender", "receiver", "observer"}),
        "required_capabilities": frozenset({
            "avd_boot", "guest_network_preflight", "per_role_diagnostics",
            "bounded_cleanup",
        }),
    },
}
PORT_MIN = 5554
PORT_MAX = 5682
ROLE_RE = re.compile(r"^[a-z][a-z0-9_]{0,31}$")


class RolePlanError(ValueError):
    """Raised when a role plan cannot safely describe the requested scenario."""


def resolve_role_plan(plan: dict[str, Any], scenario: str) -> dict[str, Any]:
    """Return a normalized, validated role map; reject ambiguity before launch."""
    if not isinstance(plan, dict):
        raise RolePlanError("role plan must be a JSON object")
    if plan.get("schema_version") != 1:
        raise RolePlanError("schema_version must be 1")
    if scenario not in SCENARIOS:
        raise RolePlanError(f"unknown scenario: {scenario}")

    roles = plan.get("roles")
    if not isinstance(roles, dict) or not roles:
        raise RolePlanError("roles must be a non-empty object keyed by role ID")
    unknown_roles = set(roles) - SUPPORTED_ROLES
    if unknown_roles:
        raise RolePlanError(f"unknown role IDs: {sorted(unknown_roles)}")

    scenario_spec = SCENARIOS[scenario]
    missing_roles = scenario_spec["required_roles"] - set(roles)
    if missing_roles:
        raise RolePlanError(f"scenario {scenario} missing roles: {sorted(missing_roles)}")

    capabilities = plan.get("capabilities")
    if not isinstance(capabilities, list) or any(not isinstance(x, str) for x in capabilities):
        raise RolePlanError("capabilities must be a list of strings")
    if len(capabilities) != len(set(capabilities)):
        raise RolePlanError("capabilities must not contain duplicates")
    missing_capabilities = scenario_spec["required_capabilities"] - set(capabilities)
    if missing_capabilities:
        raise RolePlanError(
            f"scenario {scenario} missing capabilities: {sorted(missing_capabilities)}"
        )

    normalized: dict[str, Any] = {}
    seen_ports: dict[int, str] = {}
    seen_avds: dict[str, str] = {}
    for role_id, assignment in roles.items():
        if not isinstance(role_id, str) or not ROLE_RE.fullmatch(role_id):
            raise RolePlanError(f"invalid role ID: {role_id!r}")
        if not isinstance(assignment, dict):
            raise RolePlanError(f"assignment for {role_id} must be an object")
        avd_name = assignment.get("avd_name")
        if not isinstance(avd_name, str) or not avd_name.strip():
            raise RolePlanError(f"{role_id}.avd_name must be a non-empty string")
        if avd_name != avd_name.strip() or any(ch.isspace() for ch in avd_name):
            raise RolePlanError(f"{role_id}.avd_name must not contain whitespace")
        port = assignment.get("console_port")
        if isinstance(port, bool) or not isinstance(port, int):
            raise RolePlanError(f"{role_id}.console_port must be an integer")
        if port < PORT_MIN or port > PORT_MAX or port % 2 != 0:
            raise RolePlanError(
                f"{role_id}.console_port must be an even port in {PORT_MIN}..{PORT_MAX}"
            )
        if port in seen_ports:
            raise RolePlanError(
                f"duplicate emulator port {port}: {seen_ports[port]} and {role_id}"
            )
        if avd_name in seen_avds:
            raise RolePlanError(
                f"duplicate AVD name {avd_name}: {seen_avds[avd_name]} and {role_id}"
            )
        seen_ports[port] = role_id
        seen_avds[avd_name] = role_id
        normalized[role_id] = {
            "role": role_id,
            "avd_name": avd_name,
            "console_port": port,
            "adb_serial": f"emulator-{port}",
        }

    # Keep stable output independent of input JSON ordering.
    ordered_roles = {role: normalized[role] for role in sorted(normalized)}
    return {
        "schema_version": 1,
        "scenario": scenario,
        "capabilities": sorted(capabilities),
        "roles": ordered_roles,
    }


def load_and_resolve(plan_path: str | Path, scenario: str) -> dict[str, Any]:
    try:
        plan = json.loads(Path(plan_path).read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise RolePlanError(f"cannot read role plan {plan_path}: {exc}") from exc
    return resolve_role_plan(plan, scenario)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--plan", required=True, help="JSON role-plan file")
    parser.add_argument("--scenario", required=True, choices=sorted(SCENARIOS))
    parser.add_argument("--format", choices=("json", "github-env"), default="json")
    args = parser.parse_args(argv)
    try:
        resolved = load_and_resolve(args.plan, args.scenario)
    except RolePlanError as exc:
        print(f"AVD_ROLE_PLAN_INVALID: {exc}", file=sys.stderr)
        return 2

    if args.format == "json":
        print(json.dumps(resolved, sort_keys=True, separators=(",", ":")))
    else:
        # GitHub environment output is intentionally allow-listed and line-safe.
        for role, item in resolved["roles"].items():
            prefix = role.upper()
            print(f"E4_{prefix}_AVD={item['avd_name']}")
            print(f"E4_{prefix}_PORT={item['console_port']}")
            print(f"E4_{prefix}_SERIAL={item['adb_serial']}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
