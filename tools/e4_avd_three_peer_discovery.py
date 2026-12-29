#!/usr/bin/env python3
"""Run real first-discovery and authenticated Peer×Path binding checks on three AVD Guests."""
from __future__ import annotations
import argparse, json, os, re, subprocess, sys, time, uuid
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
STOP_ACTION = "com.example.devicefinder.E4_THREE_PEER_STOP"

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

def validate_multi_peer_delivery(
    delivery: dict[str, Any], expected_addresses: dict[str, str], message_id: str,
) -> None:
    if not isinstance(delivery, dict) or not delivery.get("allTargetsAcked"):
        raise LifecycleError(f"multi-peer long-message delivery did not complete: {delivery}")
    status = delivery.get("finalStatus", {})
    expected_peers = set(expected_addresses)
    if status.get("targetCount") != len(expected_peers) or status.get("ackedTargetCount") != len(expected_peers):
        raise LifecycleError(f"Outbox target/ACK count differs: {status}")
    required_sender_state = (
        "ackReceiverRunning", "sessionSocketCurrent", "sessionDispatchContextCurrent",
        "sessionPathVersionCurrent", "sessionResourceOwnerActive", "sessionRouteBindingCurrent",
    )
    missing_sender_state = [field for field in required_sender_state if not status.get(field)]
    if missing_sender_state:
        raise LifecycleError(f"Sender ACK ingress/dispatch state is not current ({missing_sender_state}): {status}")
    fragment_count = int(delivery.get("fragmentCount", 0))
    if fragment_count <= 1:
        raise LifecycleError(f"payload did not exercise multi-fragment delivery: {fragment_count}")
    targets = status.get("peerTargets")
    if not isinstance(targets, list):
        raise LifecycleError("sender status has no per-peer target evidence")
    by_id = {item.get("peerId"): item for item in targets if isinstance(item, dict)}
    if set(by_id) != expected_peers:
        raise LifecycleError(f"Outbox target peer set differs: {sorted(by_id)}")
    for peer_id, expected_ip in expected_addresses.items():
        item = by_id[peer_id]
        bitmap = item.get("fragmentAckBitmap", "")
        if not item.get("acked") or bitmap != "1" * fragment_count:
            raise LifecycleError(f"{peer_id} did not durably ACK every fragment: {item}")
        if not item.get("routeBindingCurrent") or item.get("routeEndpoint", "").lstrip("/") != expected_ip + ":8888":
            raise LifecycleError(f"{peer_id} route binding changed before delivery completion: {item}")
        if int(item.get("attemptCount", 0)) <= 0:
            raise LifecycleError(f"{peer_id} has no production dispatch attempt: {item}")
    logs = status.get("senderRecentLogs", "")
    if "E4_DIAG fragment dispatch message=" + message_id not in logs:
        raise LifecycleError("production dispatchLanChatTargetPacket fragment evidence missing")
    for peer_id in expected_peers:
        if "peer=" + peer_id not in logs:
            raise LifecycleError(f"production fragment dispatch evidence missing for {peer_id}")


def validate_recipient_inbox(
    result: dict[str, Any], role: str, expected_body: str,
) -> None:
    if result.get("role") != role or not result.get("inboxPresent"):
        raise LifecycleError(f"{role} did not commit the received message to Inbox: {result}")
    if result.get("inboxBody") != expected_body or result.get("partialFragmentCount") != 0:
        raise LifecycleError(f"{role} Inbox content/fragment completion differs: {result}")
    for field in ("receiverSocketCurrent", "receiverDispatchContextCurrent",
                  "receiverPathVersionCurrent", "receiverResourceOwnerActive"):
        if not result.get(field):
            raise LifecycleError(f"{role} Listener lifecycle lost {field}: {result}")


class ThreePeerDiscoveryRunner(AvdLifecycle):
    def __init__(self, *args: Any, protocol_timeout: float = 45.0, **kwargs: Any):
        super().__init__(*args, **kwargs)
        self.protocol_timeout = protocol_timeout
        self.server_processes: dict[str, subprocess.Popen] = {}
        self.server_logs: dict[str, Any] = {}
        self.protocol_results: dict[str, Any] = {}
        self.message_id = "e4-three-peer-" + uuid.uuid4().hex
        # Deterministic ASCII payload large enough to require multiple Chat fragments.
        self.body = "E4THREEPEERMULTI" + uuid.uuid4().hex + ("0123456789abcdef" * 160)

    def _instrument_argv(self, role: str, method: str, **arguments: str) -> list[str]:
        item = self.plan["roles"][role]
        argv = [self.adb, "-s", item["adb_serial"], "shell", "am", "instrument", "-w",
                "-e", "class", CONTROL_TEST + "#" + method, "-e", "e4Role", role]
        for key, value in arguments.items():
            argv.extend(["-e", key, value])
        argv.append(RUNNER)
        return [str(x) for x in argv]

    def start_recipient_server(self, role: str, sender_ip: str) -> None:
        item = self.plan["roles"][role]
        path = self.runner_temp / f"e4-three-peer-{role}-server.txt"
        log = path.open("w", encoding="utf-8", buffering=1)
        self.server_logs[role] = log
        process = subprocess.Popen(
            self._instrument_argv(role, "holdReceiverRoleForThreePeerDiscovery",
                                  e4PeerIp=sender_ip,
                                  e4MessageId=self.message_id,
                                  e4Body=self.body),
            stdout=log, stderr=subprocess.STDOUT,
        )
        self.server_processes[role] = process
        deadline = time.monotonic() + 90.0
        marker = f"E4_PROTOCOL_SERVER_READY role={role}"
        while time.monotonic() < deadline:
            output = path.read_text(encoding="utf-8", errors="replace")
            if marker in output or "INSTRUMENTATION_STATUS: E4_PROTOCOL_SERVER_READY=" in output:
                print(f"E4_PROTOCOL_SERVER_READY role={role}", flush=True)
                return
            if process.poll() is not None:
                raise LifecycleError(
                    f"{role} instrumentation exited before Listener readiness: "
                    f"{path.read_text(encoding='utf-8', errors='replace')[-4000:]}")
            time.sleep(0.25)
        raise LifecycleError(
            f"{role} Listener readiness timed out: "
            f"{path.read_text(encoding='utf-8', errors='replace')[-4000:]}")

    def run_sender_scenario(self, receiver_ip: str, observer_ip: str) -> dict[str, Any]:
        argv = self._instrument_argv(
            "sender", "runSenderDiscoveryScenario",
            e4PeerIp=receiver_ip,
            e4ExpectedObserverIp=observer_ip,
            e4ReceiverIp=receiver_ip,
            e4ObserverIp=observer_ip,
            e4DiscoveryMode="directed_unicast",
            e4MessageId=self.message_id,
            e4Body=self.body,
            e4TimeoutSeconds=str(int(self.protocol_timeout)),
        )
        result = self._run(argv, int(self.protocol_timeout) + 180, check=False)
        path = self.runner_temp / "e4-three-peer-sender-scenario.txt"
        path.write_text(result.stdout, encoding="utf-8")
        if result.returncode != 0 or "OK (1 test)" not in result.stdout:
            raise LifecycleError(
                f"sender discovery instrumentation failed rc={result.returncode}: "
                f"{result.stdout[-7000:]}")
        parsed = parse_protocol_result("sender", result.stdout)
        if not parsed.get("senderAckIngressCurrent") or not parsed.get("senderSessionStopped"):
            raise LifecycleError(f"sender ACK ingress/session lifecycle failed: {parsed}")
        initial = parsed.get("initialReadiness", {})
        final = parsed.get("finalReadiness", {})
        validate_empty_peer_readiness(initial)
        expected_addresses = {"e4_receiver": receiver_ip, "e4_observer": observer_ip}
        routes = validate_authenticated_peer_readiness(final, expected_addresses)
        delivery = parsed.get("multiPeerDelivery")
        validate_multi_peer_delivery(delivery, expected_addresses, self.message_id)
        self.protocol_results["sender_scenario"] = parsed
        self.protocol_results["authenticated_routes"] = routes
        self.protocol_results["multi_peer_delivery"] = delivery
        return parsed

    def stop_recipient_servers(self) -> None:
        for role in reversed(("receiver", "observer")):
            process = self.server_processes.get(role)
            if process is None:
                continue
            item = self.plan["roles"][role]
            try:
                self._run([
                    self.adb, "-s", item["adb_serial"], "shell", "am", "broadcast",
                    "-a", STOP_ACTION, "-p", self.package_name, "--receiver-registered-only",
                ], 15, check=False)
                try:
                    process.wait(timeout=25)
                except subprocess.TimeoutExpired:
                    self._run([
                        self.adb, "-s", item["adb_serial"], "shell", "am", "force-stop",
                        self.package_name,
                    ], 12, check=False)
                    self._run([
                        self.adb, "-s", item["adb_serial"], "shell", "am", "force-stop",
                        self.package_name + ".test",
                    ], 12, check=False)
                    process.wait(timeout=12)
                log_path = self.runner_temp / f"e4-three-peer-{role}-server.txt"
                output = log_path.read_text(encoding="utf-8", errors="replace")
                if process.returncode != 0 or "OK (1 test)" not in output:
                    raise LifecycleError(
                        f"{role} persistent Listener session did not stop cleanly: {output[-4000:]}")
                result_lines = [
                    line.split("E4_PROTOCOL_SERVER_RESULT=", 1)[1]
                    for line in output.splitlines()
                    if "E4_PROTOCOL_SERVER_RESULT=" in line
                ]
                if not result_lines:
                    raise LifecycleError(f"{role} produced no multi-peer Inbox verification result")
                recipient_result = json.loads(result_lines[-1])
                validate_recipient_inbox(recipient_result, role, self.body)
                self.protocol_results.setdefault("recipient_inbox", {})[role] = recipient_result
                print(f"E4_PROTOCOL_SERVER_STOPPED role={role}", flush=True)
            except Exception as exc:
                raise LifecycleError(f"{role} server cleanup failed: {exc}") from exc
            finally:
                log = self.server_logs.get(role)
                if log:
                    log.close()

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
            self.start_recipient_server("receiver", sender_ip)
            self.start_recipient_server("observer", sender_ip)
            self.run_sender_scenario(receiver_ip, observer_ip)
            print("E4_THREE_PEER_SENDER_STAGE=completed "
                  f"message_id={self.message_id} peers={','.join(PEER_IDS)}", flush=True)
        except Exception as exc:
            exit_status = 1
            error_text = f"{type(exc).__name__}: {exc}"
            print(f"E4_THREE_PEER_DISCOVERY=failed error={error_text}", file=sys.stderr, flush=True)
        finally:
            try:
                self.stop_recipient_servers()
            except Exception as exc:
                exit_status = 1
                error_text = (error_text + "; " if error_text else "") + str(exc)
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
                    "initial_peer_state_empty": "passed" if "sender_scenario" in self.protocol_results else "not_run",
                    "two_independent_authenticated_routes": "passed" if "authenticated_routes" in self.protocol_results else "failed_or_not_run",
                    "sender_ack_ingress_continuity": "passed" if self.protocol_results.get("sender_scenario", {}).get("senderAckIngressCurrent") else "failed_or_not_run",
                    "two_peer_long_message_fragment_ack": "passed" if "multi_peer_delivery" in self.protocol_results else "failed_or_not_run",
                    "both_recipient_inboxes_committed": "passed" if set(self.protocol_results.get("recipient_inbox", {})) == {"receiver", "observer"} else "failed_or_not_run",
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
        print("E4_THREE_PEER_PROTOCOL=" + ("passed" if exit_status == 0 else "failed"),
              flush=True)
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
