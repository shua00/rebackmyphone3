#!/usr/bin/env python3
"""Isolated three-Guest UDP topology probe; no Device Finder protocol state is touched."""
from __future__ import annotations
import argparse, json, os, subprocess, sys, time, uuid
from pathlib import Path
from typing import Any

try:
    from tools.e4_avd_lifecycle import AvdLifecycle, LifecycleError, validate_guest_observations
    from tools.e4_avd_role_plan import RolePlanError, load_and_resolve
except ModuleNotFoundError:
    from e4_avd_lifecycle import AvdLifecycle, LifecycleError, validate_guest_observations
    from e4_avd_role_plan import RolePlanError, load_and_resolve

TEST = "com.example.devicefinder.E4ThreeGuestUdpTopologyProbeTest"
RUNNER = "com.example.devicefinder.test/androidx.test.runner.AndroidJUnitRunner"

class TopologyProbeRunner(AvdLifecycle):
    def __init__(self, *args: Any, **kwargs: Any):
        super().__init__(*args, **kwargs)
        self.listeners: dict[str, subprocess.Popen] = {}
        self.listener_logs: dict[str, Any] = {}
        self.nonce = "e4topo-" + uuid.uuid4().hex[:12]
        self.probe: dict[str, Any] = {}

    def instrument(self, role: str, method: str, **extra: str) -> list[str]:
        serial = self.plan["roles"][role]["adb_serial"]
        argv = [str(self.adb), "-s", serial, "shell", "am", "instrument", "-w",
                "-e", "class", TEST + "#" + method, "-e", "e4Role", role]
        for k, v in extra.items():
            argv.extend(["-e", k, v])
        argv.append(RUNNER)
        return argv

    def start_listener(self, role: str, sender_ip: str) -> None:
        path = self.runner_temp / f"e4-topology-{role}-listener.txt"
        log = path.open("w", encoding="utf-8", buffering=1)
        self.listener_logs[role] = log
        p = subprocess.Popen(self.instrument(
            role, "listenOnTestPort", e4OwnIp=self.observations[role]["wlan0_ipv4"],
            e4SenderIp=sender_ip), stdout=log, stderr=subprocess.STDOUT)
        self.listeners[role] = p
        marker = "LISTENER_READY role=" + role
        deadline = time.monotonic() + 45
        while time.monotonic() < deadline:
            output = path.read_text(encoding="utf-8", errors="replace")
            if marker in output:
                print(marker, flush=True)
                return
            if p.poll() is not None:
                raise LifecycleError(f"{role} listener exited before ready: {output[-3000:]}")
            time.sleep(.2)
        raise LifecycleError(f"{role} listener readiness timeout: {path.read_text(errors='replace')[-3000:]}")

    def run_sender(self) -> None:
        args = dict(e4OwnIp=self.observations["sender"]["wlan0_ipv4"],
                    e4ReceiverIp=self.observations["receiver"]["wlan0_ipv4"],
                    e4ObserverIp=self.observations["observer"]["wlan0_ipv4"],
                    e4Nonce=self.nonce)
        result = self._run(self.instrument("sender", "sendUnicastAndDirectedBroadcast", **args),
                           90, check=False)
        path = self.runner_temp / "e4-topology-sender.txt"
        path.write_text(result.stdout, encoding="utf-8")
        if result.returncode or "OK (1 test)" not in result.stdout or "PROBE_COMPLETE" not in result.stdout:
            raise LifecycleError(f"sender topology probe failed rc={result.returncode}: {result.stdout[-5000:]}")
        self.probe["sender_output"] = result.stdout[-12000:]

    def collect_network_diagnostics(self, role: str, item: dict[str, Any]) -> None:
        serial = item["adb_serial"]
        path = self.runner_temp / f"e4-topology-{role}-network.txt"
        commands = [
            ("interfaces", ["shell", "ip", "-o", "addr", "show"]),
            ("routes", ["shell", "ip", "route", "show", "table", "all"]),
            ("rules", ["shell", "ip", "rule", "show"]),
            ("neighbours", ["shell", "ip", "neigh", "show"]),
            ("connectivity", ["shell", "dumpsys", "connectivity"]),
            ("wifi", ["shell", "dumpsys", "wifi"]),
            ("probe_logcat", ["shell", "logcat", "-d", "-s", "E4ThreeGuestTopology:I", "*:S"]),
        ]
        with path.open("w", encoding="utf-8") as f:
            f.write(f"role={role} serial={serial} wlan0={self.observations.get(role, {}).get('wlan0_ipv4')}\n")
            for label, cmd in commands:
                f.write(f"\n===== {label} =====\n")
                r = self._run([self.adb, "-s", serial, *cmd], 25, check=False)
                f.write(r.stdout[-50000:] + f"\nexit={r.returncode}\n")

    def stop_listeners(self) -> None:
        for role in ("observer", "receiver"):
            p = self.listeners.get(role)
            if p is None:
                continue
            try:
                p.wait(timeout=30)
            except subprocess.TimeoutExpired:
                self._run([self.adb, "-s", self.plan["roles"][role]["adb_serial"],
                           "shell", "am", "force-stop", self.package_name], 12, check=False)
                p.wait(timeout=12)
            output = (self.runner_temp / f"e4-topology-{role}-listener.txt").read_text(
                encoding="utf-8", errors="replace")
            packet_count = output.count("E4_TOPOLOGY_EVENT=PACKET role=" + role)
            if p.returncode or "OK (1 test)" not in output:
                raise LifecycleError(f"{role} listener instrumentation failed: {output[-3500:]}")
            if packet_count < 2 or f"LISTENER_COMPLETE role={role} packets=" not in output:
                raise LifecycleError(f"{role} listener did not complete unicast controls: {output[-3500:]}")
            print(f"LISTENER_COMPLETE role={role} packets={packet_count}", flush=True)
            self.listener_logs[role].close()

    def execute_probe(self) -> int:
        status, error = 0, ""
        try:
            self.provision()
            for role, item in self.plan["roles"].items():
                self.launch(role, item)
                self.wait_ready(role, item)
            validate_guest_observations(self.observations)
            for role, item in self.plan["roles"].items():
                self.install_and_probe_role(role, item)
            sender_ip = self.observations["sender"]["wlan0_ipv4"]
            self.start_listener("receiver", sender_ip)
            self.start_listener("observer", sender_ip)
            self.run_sender()
            self.stop_listeners()
            self.probe["listeners"] = {r: (self.runner_temp / f"e4-topology-{r}-listener.txt").read_text(
                encoding="utf-8", errors="replace")[-10000:] for r in ("receiver", "observer")}
            print("E4_THREE_GUEST_TOPOLOGY=passed", flush=True)
        except Exception as exc:
            status, error = 1, f"{type(exc).__name__}: {exc}"
            print(f"E4_THREE_GUEST_TOPOLOGY=failed error={error}", file=sys.stderr, flush=True)
        finally:
            for role, item in self.plan["roles"].items():
                try: self.collect_network_diagnostics(role, item)
                except Exception as exc:
                    status, error = 1, (error + "; " if error else "") + f"{role} diagnostics: {exc}"
            cleanup = self.cleanup()
            if not cleanup: status = 1
            summary = {"status": "passed" if status == 0 else "failed",
                       "nonce": self.nonce, "guest_observations": self.observations,
                       "probe": self.probe, "error": error, "cleanup_ok": cleanup,
                       "cleanup_per_role": self.cleanup_results}
            (self.runner_temp / "e4-three-guest-topology.json").write_text(
                json.dumps(summary, indent=2, sort_keys=True) + "\n", encoding="utf-8")
        return status

def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--plan", required=True)
    p.add_argument("--scenario", default="three_role_lifecycle")
    p.add_argument("--apk", type=Path, required=True)
    p.add_argument("--test-apk", type=Path, required=True)
    a = p.parse_args(argv)
    try: plan = load_and_resolve(a.plan, a.scenario)
    except RolePlanError as exc:
        print(f"AVD_ROLE_PLAN_INVALID: {exc}", file=sys.stderr); return 2
    if not a.apk.is_file() or not a.test_apk.is_file(): p.error("APK paths must exist")
    temp = Path(os.environ.get("RUNNER_TEMP", "/tmp"))
    home = Path(os.environ["ANDROID_HOME"])
    avd_home = Path(os.environ.get("ANDROID_AVD_HOME", temp / "e4-topology-avds"))
    runner = TopologyProbeRunner(plan, temp, home, avd_home, 1.0, a.apk, a.test_apk)
    return runner.execute_probe()

if __name__ == "__main__":
    raise SystemExit(main())
