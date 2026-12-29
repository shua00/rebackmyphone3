#!/usr/bin/env python3
"""Provision, boot, inspect and independently clean up role-mapped E4 AVD Guests.

CI host tooling only. This validates Guest lifecycle and network identity; it does
not execute or assert any Device Finder peer protocol behavior.
"""
from __future__ import annotations

import argparse
import ipaddress
import json
import os
import re
import signal
import subprocess
import sys
import time
from pathlib import Path
from typing import Any

try:
    from tools.e4_avd_role_plan import RolePlanError, load_and_resolve
except ModuleNotFoundError:
    # Direct script execution places tools/ rather than the repository root on sys.path.
    from e4_avd_role_plan import RolePlanError, load_and_resolve


class LifecycleError(RuntimeError):
    pass


def validate_guest_observations(observations: dict[str, dict[str, str]]) -> None:
    if not observations:
        raise LifecycleError("no Guest observations were collected")
    ids: dict[str, str] = {}
    ips: dict[str, str] = {}
    for role, item in observations.items():
        android_id = item.get("android_id", "").strip()
        wlan_ip = item.get("wlan0_ipv4", "").strip()
        if not android_id:
            raise LifecycleError(f"{role} did not expose an Android ID")
        if not wlan_ip:
            raise LifecycleError(f"{role} did not expose wlan0 IPv4")
        if android_id in ids:
            raise LifecycleError(f"duplicate Android ID for {ids[android_id]} and {role}")
        if wlan_ip in ips:
            raise LifecycleError(f"duplicate wlan0 IPv4 for {ips[wlan_ip]} and {role}")
        try:
            ipaddress.IPv4Address(wlan_ip)
        except ValueError as exc:
            raise LifecycleError(f"{role} exposed invalid wlan0 IPv4: {wlan_ip}") from exc
        ids[android_id] = role
        ips[wlan_ip] = role


def validate_instrumentation_result(role: str, output: str,
                                    expected_wlan_ip: str) -> dict[str, str]:
    """Validate one Guest's role service and explicitly Wi-Fi-bound UDP socket probe."""
    match = re.search(
        r"E4_ROLE_READY role=([a-z_]+) peer=([a-z0-9_]+) pid=(\d+) "
        r"android_id=([0-9a-fA-F]+) network=(\d+) interface=([a-zA-Z0-9_.-]+) "
        r"local=([0-9.]+)",
        output,
    )
    if not match:
        raise LifecycleError(f"{role} instrumentation did not emit E4_ROLE_READY evidence")
    actual_role, peer, pid, android_id, network, interface, local_ip = match.groups()
    if actual_role != role:
        raise LifecycleError(f"{role} instrumentation reported role {actual_role}")
    expected_peer = {"sender": "e4_receiver", "receiver": "e4_sender",
                     "observer": "e4_sender"}.get(role)
    if expected_peer is None or peer != expected_peer:
        raise LifecycleError(f"{role} reported unexpected peer identity: {peer}")
    if not android_id:
        raise LifecycleError(f"{role} instrumentation did not expose its app-scoped Android ID")
    if interface != "wlan0":
        raise LifecycleError(f"{role} selected Wi-Fi Network on unexpected interface: {interface}")
    if local_ip != expected_wlan_ip:
        raise LifecycleError(f"{role} Wi-Fi-bound socket IP {local_ip} != wlan0 {expected_wlan_ip}")
    if int(pid) <= 0 or int(network) <= 0:
        raise LifecycleError(f"{role} instrumentation returned invalid process/network identity")
    if "OK (1 test)" not in output:
        raise LifecycleError(f"{role} instrumentation did not finish with exactly one passing test")
    return {
        "role": actual_role, "peer": peer, "pid": pid, "android_id": android_id,
        "network": network, "interface": interface, "local_ipv4": local_ip,
    }


class AvdLifecycle:
    def __init__(self, plan: dict[str, Any], runner_temp: Path, android_home: Path,
                 avd_home: Path, timeout_scale: float = 1.0,
                 apk_path: Path | None = None, test_apk_path: Path | None = None):
        self.plan = plan
        self.runner_temp = runner_temp
        self.android_home = android_home
        self.avd_home = avd_home
        self.timeout_scale = timeout_scale
        self.apk_path = apk_path
        self.test_apk_path = test_apk_path
        self.package_name = "com.example.devicefinder"
        self.instrumentation_runner = "com.example.devicefinder.test/androidx.test.runner.AndroidJUnitRunner"
        self.role_readiness: dict[str, dict[str, str]] = {}
        self.adb = android_home / "platform-tools" / "adb"
        self.emulator = android_home / "emulator" / "emulator"
        self.avdmanager = android_home / "cmdline-tools" / "latest" / "bin" / "avdmanager"
        self.image = "system-images;android-30;google_apis;x86_64"
        self.processes: dict[str, subprocess.Popen] = {}
        self.logs: dict[str, Any] = {}
        self.started: list[str] = []
        self.observations: dict[str, dict[str, str]] = {}
        self.cleanup_results: dict[str, str] = {}

    def _run(self, argv: list[str], timeout: int, *, input_text: str | None = None,
             check: bool = True) -> subprocess.CompletedProcess:
        result = subprocess.run(
            [str(x) for x in argv], input=input_text, text=True, errors="replace",
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            timeout=max(2, int(timeout * self.timeout_scale)), check=False,
        )
        if check and result.returncode != 0:
            raise LifecycleError(
                f"command failed rc={result.returncode}: {' '.join(map(str, argv))}\n{result.stdout[-4000:]}"
            )
        return result

    def provision(self) -> None:
        self.avd_home.mkdir(parents=True, exist_ok=True)
        self.runner_temp.mkdir(parents=True, exist_ok=True)
        for role, item in self.plan["roles"].items():
            config = self.avd_home / f"{item['avd_name']}.avd" / "config.ini"
            if not config.exists():
                self._run([
                    self.avdmanager, "create", "avd", "--name", item["avd_name"],
                    "--package", self.image, "--device", "pixel_2", "--force",
                ], 120, input_text="no\n")
            if not config.exists():
                raise LifecycleError(f"{role} AVD config was not created: {config}")

    def launch(self, role: str, item: dict[str, Any]) -> None:
        log_path = self.runner_temp / f"e4-observer-{role}-emulator.log"
        log = log_path.open("w", encoding="utf-8")
        self.logs[role] = log
        argv = [
            str(self.emulator), "-avd", item["avd_name"],
            "-port", str(item["console_port"]),
            "-no-window", "-no-audio", "-no-boot-anim",
            "-no-snapshot-load", "-no-snapshot-save", "-wipe-data",
            "-gpu", "swiftshader_indirect", "-cores", "1", "-memory", "1024",
        ]
        process = subprocess.Popen(
            argv, stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT,
            start_new_session=True,
        )
        self.processes[role] = process
        self.started.append(role)
        print(f"E4_GUEST_LAUNCHED role={role} serial={item['adb_serial']} pid={process.pid}", flush=True)

    def _adb(self, serial: str, *args: str, timeout: int = 12, check: bool = True) -> str:
        return self._run([self.adb, "-s", serial, *args], timeout, check=check).stdout.strip()

    def wait_ready(self, role: str, item: dict[str, Any]) -> None:
        serial = item["adb_serial"]
        self._run([self.adb, "-s", serial, "wait-for-device"], 300)
        deadline = time.monotonic() + 300 * self.timeout_scale
        while time.monotonic() < deadline:
            state = self._adb(serial, "get-state", timeout=8, check=False)
            if state == "device":
                boot = self._adb(serial, "shell", "getprop", "sys.boot_completed", timeout=8, check=False)
                if boot.strip() == "1":
                    break
            time.sleep(max(1, int(2 * self.timeout_scale)))
        else:
            raise LifecycleError(f"{role} boot readiness timed out ({serial})")

        self._adb(serial, "shell", "svc", "wifi", "enable", timeout=12)
        deadline = time.monotonic() + 120 * self.timeout_scale
        wlan_ip = ""
        while time.monotonic() < deadline:
            output = self._adb(serial, "shell", "ip", "-4", "-o", "addr", "show", "dev", "wlan0",
                               timeout=10, check=False)
            match = re.search(r"\binet\s+([0-9.]+)/", output)
            if match:
                wlan_ip = match.group(1)
                break
            time.sleep(max(1, int(2 * self.timeout_scale)))
        if not wlan_ip:
            raise LifecycleError(f"{role} wlan0 IPv4 readiness timed out ({serial})")

        android_id = self._adb(serial, "shell", "settings", "get", "secure", "android_id",
                               timeout=10).strip()
        if not android_id or android_id.lower() == "null":
            raise LifecycleError(f"{role} did not expose a usable Android ID")
        self.observations[role] = {
            "avd_name": item["avd_name"],
            "adb_serial": serial,
            "console_port": str(item["console_port"]),
            "android_id": android_id,
            "wlan0_ipv4": wlan_ip,
            "boot_completed": "1",
        }
        print(f"E4_GUEST_READY role={role} serial={serial} android_id={android_id} wlan0={wlan_ip}", flush=True)

    def install_and_probe_role(self, role: str, item: dict[str, Any]) -> None:
        if self.apk_path is None or self.test_apk_path is None:
            raise LifecycleError("both --apk and --test-apk are required for app readiness")
        serial = item["adb_serial"]
        self._run([self.adb, "-s", serial, "install", "-r", self.apk_path], 180)
        self._run([self.adb, "-s", serial, "install", "-r", self.test_apk_path], 180)
        result = self._run([
            self.adb, "-s", serial, "shell", "am", "instrument", "-w",
            "-e", "class", "com.example.devicefinder.E4ThreeGuestRoleReadinessTest",
            "-e", "e4Role", role, self.instrumentation_runner,
        ], 300)
        output_path = self.runner_temp / f"e4-observer-{role}-instrumentation.txt"
        output_path.write_text(result.stdout, encoding="utf-8")
        self.role_readiness[role] = validate_instrumentation_result(
            role, result.stdout, self.observations[role]["wlan0_ipv4"],
        )
        print(f"E4_ROLE_APP_READY role={role} peer={self.role_readiness[role]['peer']} "
              f"pid={self.role_readiness[role]['pid']} network={self.role_readiness[role]['network']} "
              f"interface={self.role_readiness[role]['interface']} "
              f"local={self.role_readiness[role]['local_ipv4']}", flush=True)

    def capture_diagnostics(self, role: str, item: dict[str, Any]) -> None:
        serial = item["adb_serial"]
        path = self.runner_temp / f"e4-observer-{role}-diagnostics.txt"
        commands = [
            ("identity", ["shell", "getprop"]),
            ("android_id", ["shell", "settings", "get", "secure", "android_id"]),
            ("interfaces", ["shell", "ip", "-o", "addr", "show"]),
            ("routes", ["shell", "ip", "route", "show", "table", "all"]),
            ("links", ["shell", "ip", "-o", "link", "show"]),
            ("connectivity", ["shell", "dumpsys", "connectivity"]),
            ("wifi", ["shell", "dumpsys", "wifi"]),
            ("processes", ["shell", "ps", "-A"]),
            ("app_logcat", ["shell", "logcat", "-b", "all", "-d", "-v", "threadtime", "-t", "4000"]),
            ("crash_log", ["shell", "logcat", "-b", "crash", "-d", "-v", "threadtime"]),
        ]
        with path.open("w", encoding="utf-8") as stream:
            stream.write(f"role={role} serial={serial} avd={item['avd_name']}\n")
            for label, args in commands:
                stream.write(f"\n===== {label} =====\n")
                try:
                    result = self._run([self.adb, "-s", serial, *args], 20, check=False)
                    output = result.stdout
                    if label == "app_logcat":
                        lines = [line for line in output.splitlines()
                                 if "DF_" in line or "FileLogger" in line or "AndroidRuntime" in line]
                        output = "\n".join(lines[-600:])
                    stream.write(output[-60000:])
                    stream.write(f"\nexit={result.returncode}\n")
                except (subprocess.TimeoutExpired, OSError) as exc:
                    stream.write(f"DIAGNOSTIC_INCOMPLETE: {type(exc).__name__}: {exc}\n")
        print(f"E4_DIAGNOSTICS role={role} path={path}", flush=True)

    def cleanup(self) -> bool:
        all_ok = True
        for role in reversed(self.started):
            item = self.plan["roles"][role]
            serial = item["adb_serial"]
            process = self.processes.get(role)
            try:
                self._run([self.adb, "-s", serial, "shell", "am", "force-stop",
                           self.package_name], 12, check=False)
            except (subprocess.TimeoutExpired, OSError):
                pass
            try:
                self._run([self.adb, "-s", serial, "emu", "kill"], 8, check=False)
            except (subprocess.TimeoutExpired, OSError):
                pass
            try:
                if process and process.poll() is None:
                    os.killpg(process.pid, signal.SIGTERM)
                    try:
                        process.wait(timeout=max(2, int(8 * self.timeout_scale)))
                    except subprocess.TimeoutExpired:
                        os.killpg(process.pid, signal.SIGKILL)
                        process.wait(timeout=max(2, int(5 * self.timeout_scale)))
                self.cleanup_results[role] = "stopped"
            except (ProcessLookupError, subprocess.TimeoutExpired, OSError) as exc:
                all_ok = False
                self.cleanup_results[role] = f"cleanup_error:{type(exc).__name__}"
            finally:
                log = self.logs.get(role)
                if log:
                    log.close()
            print(f"E4_GUEST_CLEANUP role={role} result={self.cleanup_results.get(role)}", flush=True)
        return all_ok

    def execute(self) -> int:
        exit_status = 0
        error_text = ""
        try:
            self.provision()
            for role, item in self.plan["roles"].items():
                self.launch(role, item)
                self.wait_ready(role, item)
            validate_guest_observations(self.observations)
            if self.apk_path is not None or self.test_apk_path is not None:
                if self.apk_path is None or self.test_apk_path is None:
                    raise LifecycleError("both --apk and --test-apk must be supplied together")
                for role, item in self.plan["roles"].items():
                    self.install_and_probe_role(role, item)
            for role, item in self.plan["roles"].items():
                self.capture_diagnostics(role, item)
            mode = "three_role_app_readiness" if self.role_readiness else "guest_lifecycle_only"
            print(f"E4_OBSERVER_LIFECYCLE=passed mode={mode} protocol_assertions=NOT_RUN", flush=True)
        except Exception as exc:
            exit_status = 1
            error_text = f"{type(exc).__name__}: {exc}"
            print(f"E4_OBSERVER_LIFECYCLE=failed error={error_text}", file=sys.stderr, flush=True)
            for role in self.started:
                try:
                    self.capture_diagnostics(role, self.plan["roles"][role])
                except Exception as diagnostic_error:
                    print(f"DIAGNOSTIC_CAPTURE_ERROR role={role}: {diagnostic_error}", file=sys.stderr)
        finally:
            cleanup_ok = self.cleanup()
            if not cleanup_ok:
                exit_status = 1
            self.write_summary("passed" if exit_status == 0 else "failed", error_text)
            self.write_cleanup_summary(cleanup_ok)
            if not cleanup_ok:
                print("E4_CLEANUP=failed", file=sys.stderr, flush=True)
        return exit_status

    def write_summary(self, status: str, error: str = "") -> None:
        data = {
            "status": status,
            "protocol_assertions": "NOT_RUN",
            "observations": self.observations,
            "role_readiness": self.role_readiness,
            "error": error,
        }
        (self.runner_temp / "e4-observer-lifecycle.json").write_text(
            json.dumps(data, indent=2, sort_keys=True) + "\n", encoding="utf-8"
        )

    def write_cleanup_summary(self, cleanup_ok: bool) -> None:
        path = self.runner_temp / "e4-observer-cleanup.json"
        path.write_text(json.dumps({
            "cleanup_ok": cleanup_ok,
            "roles_started": self.started,
            "per_role": self.cleanup_results,
        }, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--plan", required=True)
    parser.add_argument("--scenario", default="three_role_lifecycle")
    parser.add_argument("--timeout-scale", type=float, default=1.0)
    parser.add_argument("--apk", type=Path)
    parser.add_argument("--test-apk", type=Path)
    args = parser.parse_args(argv)
    if args.timeout_scale <= 0:
        parser.error("--timeout-scale must be positive")
    try:
        plan = load_and_resolve(args.plan, args.scenario)
    except RolePlanError as exc:
        print(f"AVD_ROLE_PLAN_INVALID: {exc}", file=sys.stderr)
        return 2
    android_home = Path(os.environ["ANDROID_HOME"])
    runner_temp = Path(os.environ.get("RUNNER_TEMP", "/tmp"))
    avd_home = Path(os.environ.get("ANDROID_AVD_HOME", runner_temp / "e4-observer-avds"))
    if (args.apk is None) != (args.test_apk is None):
        parser.error("--apk and --test-apk must be supplied together")
    if args.apk is not None and (not args.apk.is_file() or not args.test_apk.is_file()):
        parser.error("APK paths must both exist")
    lifecycle = AvdLifecycle(plan, runner_temp, android_home, avd_home,
                              args.timeout_scale, args.apk, args.test_apk)
    return lifecycle.execute()


if __name__ == "__main__":
    raise SystemExit(main())
