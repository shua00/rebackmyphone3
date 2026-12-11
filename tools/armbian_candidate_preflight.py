#!/usr/bin/env python3
"""Read-only preflight for an isolated Armbian server2 candidate instance.

This tool never creates directories, installs dependencies, starts processes,
opens databases, or modifies files. It briefly binds and releases candidate
ports to prove that they are available at preflight time.
"""
import argparse
import importlib.util
import json
import os
from pathlib import Path
import socket
import sys


RUNTIME_FILES = ("server2.py", "lan_p2p_core.py", "lan_p2p_network_paths.py",
                 "requirements-lan-p2p.txt")


def _inside(path, parent):
    try:
        return os.path.commonpath((str(path), str(parent))) == str(parent)
    except ValueError:
        return False


def validate_layout(code_dir, data_dir, protected_root="/root"):
    code = Path(code_dir).resolve(strict=True)
    data = Path(data_dir).resolve(strict=True)
    protected = Path(protected_root).resolve(strict=True)
    if not code.is_dir() or not data.is_dir():
        raise ValueError("code-dir and data-dir must both be existing directories")
    if code == data or _inside(code, data) or _inside(data, code):
        raise ValueError("code-dir and data-dir must be separate, non-overlapping directories")
    if _inside(code, protected) or _inside(data, protected):
        raise ValueError("candidate code/data directories must not be inside protected production root")
    missing = [name for name in RUNTIME_FILES if not (code / name).is_file()]
    if missing:
        raise ValueError("candidate code directory missing runtime files: " + ", ".join(missing))
    return {"code_dir": str(code), "data_dir": str(data),
            "chat_dedup_db": str(code / "chat_dedup.sqlite3"),
            "track_history_db": str(data / "track_history.db"),
            "uploads_dir": str(data / "uploads")}


def validate_python():
    if sys.version_info < (3, 10):
        raise ValueError("Python 3.10 or newer is required; found " + sys.version.split()[0])
    if importlib.util.find_spec("psutil") is None:
        raise ValueError("psutil is missing from this Python environment; install requirements-lan-p2p.txt into the isolated venv")
    return {"python": sys.version.split()[0], "executable": sys.executable,
            "psutil": importlib.util.find_spec("psutil") is not None}


def _check_one_port(port, kind):
    if not 1 <= int(port) <= 65535:
        raise ValueError("{} port must be in range 1..65535".format(kind))
    family = socket.AF_INET
    socktype = socket.SOCK_STREAM if kind == "tcp" else socket.SOCK_DGRAM
    with socket.socket(family, socktype) as sock:
        try:
            sock.bind(("0.0.0.0", int(port)))
        except OSError as exc:
            raise ValueError("{} port {} is unavailable: {}".format(kind.upper(), port, exc)) from exc


def validate_ports(http_port, health_port, udp_port):
    ports = (int(http_port), int(health_port), int(udp_port))
    if any(port < 1 or port > 65535 for port in ports):
        raise ValueError("all ports must be in range 1..65535")
    if ports[0] == ports[1]:
        raise ValueError("HTTP and health TCP ports must be different")
    _check_one_port(ports[0], "tcp")
    _check_one_port(ports[1], "tcp")
    _check_one_port(ports[2], "udp")
    return {"DF_HTTP_PORT": ports[0], "DF_HEALTH_PORT": ports[1],
            "DF_UDP_LISTEN_PORT": ports[2]}


def run_preflight(code_dir, data_dir, http_port, health_port, udp_port,
                  protected_root="/root"):
    return {"status": "PASS", "layout": validate_layout(code_dir, data_dir, protected_root),
            "runtime": validate_python(),
            "ports": validate_ports(http_port, health_port, udp_port),
            "side_effects": "none; ports were bound briefly and released"}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--code-dir", required=True)
    parser.add_argument("--data-dir", required=True)
    parser.add_argument("--protected-root", default="/root")
    parser.add_argument("--http-port", type=int, default=18080)
    parser.add_argument("--health-port", type=int, default=18081)
    parser.add_argument("--udp-port", type=int, default=18887)
    args = parser.parse_args()
    try:
        result = run_preflight(args.code_dir, args.data_dir, args.http_port,
                               args.health_port, args.udp_port, args.protected_root)
    except (OSError, ValueError) as exc:
        print(json.dumps({"status": "BLOCKED", "reason": str(exc)}, indent=2))
        return 2
    print(json.dumps(result, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
