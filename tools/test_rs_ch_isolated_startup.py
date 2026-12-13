#!/usr/bin/env python3
"""Run RS and CH package startup/health/shutdown checks in isolated temp directories."""
import argparse
import json
import os
from pathlib import Path
import signal
import socket
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request
import zipfile

from package_python_component import build_component_package


def _free_port(kind):
    family = socket.AF_INET
    sock_type = socket.SOCK_STREAM if kind == "tcp" else socket.SOCK_DGRAM
    with socket.socket(family, sock_type) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def _wait_ready(url, process, log_path, timeout=20):
    deadline = time.monotonic() + timeout
    last_error = None
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise AssertionError(
                "service exited before ready (code={}): {}".format(
                    process.returncode, log_path.read_text(encoding="utf-8", errors="replace")))
        try:
            with urllib.request.urlopen(url, timeout=1) as response:
                payload = json.loads(response.read().decode("utf-8"))
            if payload.get("ready") is True:
                return payload
        except (OSError, ValueError, urllib.error.URLError) as exc:
            last_error = exc
        time.sleep(0.2)
    raise AssertionError("service did not become ready: {} ({})".format(url, last_error))


def _assert_port_released(port, kind):
    if kind == "tcp":
        # A recently closed HTTP connection can remain in TIME_WAIT and make
        # bind() fail even though no listener exists. Probe the listener instead.
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
            sock.settimeout(0.5)
            result = sock.connect_ex(("127.0.0.1", port))
            if result == 0:
                raise AssertionError("TCP listener still accepts connections on {}".format(port))
        return
    # UDP has no connection/TIME_WAIT state; successful bind proves release.
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
        sock.bind(("0.0.0.0", port))


def _run_component(component, archive_path, root):
    work = root / component.lower()
    work.mkdir()
    with zipfile.ZipFile(archive_path) as archive:
        archive.extractall(work)

    if component == "RS":
        tcp_port, udp_port = _free_port("tcp"), _free_port("udp")
        env = os.environ.copy()
        env.update({
            "DF_RESCUE_LOG_PORT": str(tcp_port),
            "DF_RESCUE_UDP_LISTEN_PORT": str(udp_port),
            "DF_RESCUE_DB_PATH": str(work / "rescue-test.sqlite3"),
            "DF_RESCUE_DIAG_LOG_PATH": str(work / "rescue-test.log"),
            "DF_RESCUE_HEADLESS": "1",
        })
        service = work / "rescue2.py"
        health_url = "http://127.0.0.1:{}/ready".format(tcp_port)
        log_path = work / "rescue-test.log"
        ports = ((tcp_port, "tcp"), (udp_port, "udp"))
    else:
        tcp_port, udp_port = _free_port("tcp"), _free_port("udp")
        env = os.environ.copy()
        env.update({
            "DF_CHAT_MODE": "standalone",
            "DF_CHAT_WEB_PORT": str(tcp_port),
            "DF_CHAT_UDP_LISTEN_PORT": str(udp_port),
            "DF_CHAT_DB_PATH": str(work / "chat-test.sqlite3"),
            "DF_CHAT_DIAG_LOG_PATH": str(work / "chat-test.log"),
            "DF_CHAT_SERVER2_URL": "http://127.0.0.1:1",
            "DF_CHAT_HEALTH_URL": "http://127.0.0.1:1/health",
        })
        service = work / "chat.py"
        health_url = "http://127.0.0.1:{}/ready".format(tcp_port)
        log_path = work / "chat-test.log"
        ports = ((tcp_port, "tcp"), (udp_port, "udp"))

    with log_path.open("w", encoding="utf-8") as output:
        process = subprocess.Popen(
            [sys.executable, str(service)], cwd=str(work), env=env,
            stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT)
        try:
            health = _wait_ready(health_url, process, log_path)
            if component == "CH":
                assert health.get("proxy_mode") is False, health
            db_path = work / ("rescue-test.sqlite3" if component == "RS" else "chat-test.sqlite3")
            assert db_path.is_file(), "isolated database was not created"
            assert log_path.is_file(), "isolated diagnostic log was not created"
            log_text = log_path.read_text(encoding="utf-8", errors="replace")
            assert "build_identity_status=verified" in log_text, log_text
        finally:
            if process.poll() is None:
                process.send_signal(signal.SIGTERM)
                try:
                    process.wait(timeout=8)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait(timeout=3)
                    raise AssertionError("{} did not stop cleanly".format(component))
        if process.returncode not in (0, 143, 130):
            raise AssertionError("{} exited unexpectedly: {}".format(component, process.returncode))
        for port, kind in ports:
            _assert_port_released(port, kind)
        print("{} isolated startup/ready/verified/shutdown passed".format(component))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-root", default=".")
    parser.add_argument("--rs-archive", required=True)
    parser.add_argument("--ch-archive", required=True)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix="df-rs-ch-isolation-") as temp:
        root = Path(temp)
        _run_component("RS", Path(args.rs_archive).resolve(), root)
        _run_component("CH", Path(args.ch_archive).resolve(), root)


if __name__ == "__main__":
    main()
