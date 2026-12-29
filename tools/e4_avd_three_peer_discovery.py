#!/usr/bin/env python3
"""Run real first-discovery and authenticated Peer×Path binding checks on three AVD Guests."""
from __future__ import annotations
import argparse, json, os, re, sys, time, uuid
from pathlib import Path
from typing import Any
try:
    from tools.e4_avd_lifecycle import AvdLifecycle, LifecycleError, validate_guest_observations
    from tools.e4_avd_role_plan import RolePlanError, load_and_resolve
except ModuleNotFoundError:
    from e4_avd_lifecycle import AvdLifecycle, LifecycleError, validate_guest_observations
    from e4_avd_role_plan import RolePlanError, load_and_resolve

PEER_IDS = ("e4_receiver", "e4_observer")
CONTROL_TEST = "com.example.devicefinder.E4ThreeGuestProtocolControlTest"
RUNNER = "com.example.devicefinder.test/androidx.test.runner.AndroidJUnitRunner"

def parse_protocol_result(role: str, output: str) -> dict[str, Any]:
    matches = re.findall(r"E4_PROTOCOL_RESULT=(\{[^\r\n]*\})", output)
    if not matches:
        raise LifecycleError(f"{role} action produced no E4_PROTOCOL_RESULT")
    try:
        result = json.loads(matches[-1])
    except json.JSONDecodeError as exc:
        raise LifecycleError(f"{role} returned malformed protocol JSON: {exc}") from exc
    if result.get("role") != role or not result.get("ok"):
        raise LifecycleError(f"{role} action failed: {result}")
    if result.get("action") == "stop" and not result.get("stopped"):
        raise LifecycleError(f"{role} session did not stop cleanly: {result}")
    return result

def validate_empty_peer_readiness(result: dict[str, Any],
                                  expected_peer_ids: tuple[str, ...] = PEER_IDS) -> None:
    items = result.get("peerReadiness")
    if not isinstance(items, list):
        raise LifecycleError("initial peer-readiness result has no peerReadiness list")
    by_id = {item.get("peerId"): item for item in items if isinstance(item, dict)}
    if set(by_id) != set(expected_peer_ids):
        raise LifecycleError(f"initial peer identities differ: {sorted(by_id)}")
    for peer_id, item in by_id.items():
        if item.get("peerRowCount") != 0 or item.get("routeBindingCurrent") or item.get("ready"):
            raise LifecycleError(f"{peer_id} was preseeded before discovery: {item}")
    if result.get("allPeersReady"):
        raise LifecycleError("peers unexpectedly ready before first discovery")

def validate_authenticated_peer_readiness(
    result: dict[str, Any], expected_addresses: dict[str, str],
) -> dict[str, dict[str, Any]]:
    items = result.get("peerReadiness")
    if not isinstance(items, list):
        raise LifecycleError("discovery status has no peerReadiness list")
    by_id = {item.get("peerId"): item for item in items if isinstance(item, dict)}
    if set(by_id) != set(expected_addresses):
        raise LifecycleError(f"authenticated peer set differs: {sorted(by_id)}")
    validated = {}
    for peer_id, expected_ip in expected_addresses.items():
        item = by_id[peer_id]
        if item.get("peerRowCount", 0) <= 0:
            raise LifecycleError(f"{peer_id} has no persisted peer row: {item}")
        if not item.get("routeBindingCurrent") or not item.get("ready"):
            raise LifecycleError(f"{peer_id} has no current authenticated route binding: {item}")
        endpoint = item.get("endpoint", "")
        match = re.search(r"([0-9]{1,3}(?:\.[0-9]{1,3}){3}):([0-9]+)$", endpoint)
        if not match or match.group(1) != expected_ip or int(match.group(2)) != 8888:
            raise LifecycleError(f"{peer_id} route endpoint does not match Guest wlan0: {endpoint}")
        if not item.get("pathFingerprint") or int(item.get("listenerGeneration", 0)) <= 0:
            raise LifecycleError(f"{peer_id} route binding lacks Path/Listener generation evidence: {item}")
        validated[peer_id] = item
    if not result.get("allPeersReady") or result.get("readyPeerCount") != len(expected_addresses):
        raise LifecycleError(f"not all peers reached authenticated route readiness: {result}")
    return validated

class ThreePeerDiscoveryRunner(AvdLifecycle):
    def __init__(self, *args: Any, protocol_timeout: float = 45.0, **kwargs: Any):
        super().__init__(*args, **kwargs)
        self.protocol_timeout = protocol_timeout
        self.protocol_results: dict[str, Any] = {}
        self.sessions_configured: list[str] = []
        self.message_id = "e4-three-peer-" + uuid.uuid4().hex
        self.body = "E4 three-Guest authenticated discovery " + uuid.uuid4().hex[:12]

    def run_action(self, role: str, action: str, **arguments: str) -> dict[str, Any]:
        item = self.plan["roles"][role]
        argv = [
            self.adb, "-s", item["adb_serial"], "shell", "am", "instrument", "-w",
            "-e", "class", CONTROL_TEST, "-e", "e4Role", role,
            "-e", "e4Action", action,
        ]
        for key, value in arguments.items():
            argv.extend(["-e", key, value])
        argv.append(RUNNER)
        result = self._run(argv, 100, check=False)
        (self.runner_temp / f"e4-three-peer-{role}-{action}.txt").write_text(
            result.stdout, encoding="utf-8")
        if result.returncode != 0 or "OK (1 test)" not in result.stdout:
            raise LifecycleError(
                f"{role}/{action} instrumentation failed rc={result.returncode}: {result.stdout[-5000:]}")
        parsed = parse_protocol_result(role, result.stdout)
        self.protocol_results[f"{role}:{action}"] = parsed
        print(f"E4_PROTOCOL_ACTION role={role} action={action} ok=true", flush=True)
        return parsed

    def execute(self) -> int:
        exit_status, error_text = 0, ""
        try:
            self.provision()
            for role, item in self.plan["roles"].items():
                self.launch(role, item)
                self.wait_ready(role, item)
            validate_guest_observations(self.observations)
            for role, item in self.plan["roles"].items():
                self.install_and_probe_role(role, item)
            sender_ip = self.observations["sender"]["wlan0_ipv4"]
            receiver_ip = self.observations["receiver"]["wlan0_ipv4"]
            observer_ip = self.observations["observer"]["wlan0_ipv4"]
            self.run_action("sender", "configure", e4PeerIp=receiver_ip)
            self.sessions_configured.append("sender")
            self.run_action("receiver", "configure", e4PeerIp=sender_ip)
            self.sessions_configured.append("receiver")
            self.run_action("observer", "configure", e4PeerIp=sender_ip)
            self.sessions_configured.append("observer")
            before = self.run_action("sender", "peer_readiness", e4PeerIds=",".join(PEER_IDS))
            validate_empty_peer_readiness(before)
            self.run_action("sender", "discovery", e4MessageId=self.message_id, e4Body=self.body)
            deadline = time.monotonic() + self.protocol_timeout
            latest = {}
            while time.monotonic() < deadline:
                latest = self.run_action(
                    "sender", "discovery_status",
                    e4MessageId=self.message_id, e4PeerIds=",".join(PEER_IDS))
                try:
                    routes = validate_authenticated_peer_readiness(
                        latest, {"e4_receiver": receiver_ip, "e4_observer": observer_ip})
                    self.protocol_results["authenticated_routes"] = routes
                    break
                except LifecycleError:
                    time.sleep(0.75)
            else:
                raise LifecycleError(
                    "timed out waiting for both independently authenticated Peer×Path bindings; "
                    f"last_status={latest}")
            print("E4_THREE_PEER_DISCOVERY=passed "
                  f"message_id={self.message_id} peers={','.join(sorted(routes))}", flush=True)
        except Exception as exc:
            exit_status = 1
            error_text = f"{type(exc).__name__}: {exc}"
            print(f"E4_THREE_PEER_DISCOVERY=failed error={error_text}", file=sys.stderr, flush=True)
        finally:
            for role in reversed(self.sessions_configured):
                try:
                    self.run_action(role, "stop")
                except Exception as exc:
                    exit_status = 1
                    error_text = (error_text + "; " if error_text else "") + f"{role} stop: {exc}"
            for role, item in self.plan["roles"].items():
                try:
                    self.capture_diagnostics(role, item)
                except Exception as exc:
                    exit_status = 1
                    error_text = (error_text + "; " if error_text else "") + f"{role} diagnostics: {exc}"
            cleanup_ok = self.cleanup()
            if not cleanup_ok:
                exit_status = 1
            summary = {
                "status": "passed" if exit_status == 0 else "failed",
                "protocol_assertions": {
                    "initial_peer_state_empty": "passed" if "sender:peer_readiness" in self.protocol_results else "not_run",
                    "two_independent_authenticated_routes": "passed" if "authenticated_routes" in self.protocol_results else "failed_or_not_run",
                },
                "message_id": self.message_id,
                "guest_observations": self.observations,
                "protocol_results": self.protocol_results,
                "error": error_text,
                "cleanup_ok": cleanup_ok,
                "cleanup_per_role": self.cleanup_results,
            }
            (self.runner_temp / "e4-three-peer-discovery.json").write_text(
                json.dumps(summary, indent=2, sort_keys=True) + "\n", encoding="utf-8")
            self.write_cleanup_summary(cleanup_ok)
        return exit_status

def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--plan", required=True)
    parser.add_argument("--scenario", default="three_peer_discovery")
    parser.add_argument("--timeout-scale", type=float, default=1.0)
    parser.add_argument("--protocol-timeout", type=float, default=45.0)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--test-apk", type=Path, required=True)
    args = parser.parse_args(argv)
    if args.timeout_scale <= 0 or args.protocol_timeout <= 0:
        parser.error("timeout values must be positive")
    try:
        plan = load_and_resolve(args.plan, args.scenario)
    except RolePlanError as exc:
        print(f"AVD_ROLE_PLAN_INVALID: {exc}", file=sys.stderr)
        return 2
    android_home = Path(os.environ["ANDROID_HOME"])
    runner_temp = Path(os.environ.get("RUNNER_TEMP", "/tmp"))
    avd_home = Path(os.environ.get("ANDROID_AVD_HOME", runner_temp / "e4-three-peer-avds"))
    if not args.apk.is_file() or not args.test_apk.is_file():
        parser.error("APK paths must exist")
    runner = ThreePeerDiscoveryRunner(
        plan, runner_temp, android_home, avd_home, args.timeout_scale,
        args.apk, args.test_apk, protocol_timeout=args.protocol_timeout)
    return runner.execute()

if __name__ == "__main__":
    raise SystemExit(main())
