#!/usr/bin/env python3
"""Build a minimal, reproducible Armbian server2.py deployment archive."""
import argparse
import hashlib
import json
import os
import re
import subprocess
from datetime import datetime, timedelta, timezone
import zipfile
from pathlib import Path

RUNTIME_FILES = (
    "server2.py",
    "build_identity.py",
    "lan_p2p_core.py",
    "lan_p2p_network_paths.py",
    "requirements-lan-p2p.txt",
)
PREFLIGHT_SOURCE = Path("tools/armbian_candidate_preflight.py")
PREFLIGHT_ARCHIVE = "armbian_candidate_preflight.py"
ARCHIVE_README = "DEPLOYMENT_README.md"
ARCHIVE_MANIFEST = "manifest.json"
ARCHIVE_SUMS = "SHA256SUMS"
README_SOURCE = Path("deploy/armbian-server2/README.md")


def sha256_bytes(data):
    return hashlib.sha256(data).hexdigest()


def _git_output(source_root, *args):
    try:
        return subprocess.check_output(
            ["git", "-C", str(source_root), *args],
            stderr=subprocess.DEVNULL, text=True
        ).strip()
    except (OSError, subprocess.CalledProcessError):
        return ""


def _component_identity(source_root):
    components = {}
    for component, filename in (("SV", "server2.py"), ("RS", "rescue2.py"),
                                ("CH", "chat.py")):
        source = (source_root / filename).read_bytes()
        text = source.decode("utf-8")
        match = re.search(r'^BUILD_VERSION\s*=\s*["\']([^"\']+)["\']',
                          text, re.MULTILINE)
        if not match:
            raise ValueError("{} BUILD_VERSION not found".format(filename))
        components[component] = {
            "build_version": match.group(1),
            "source_sha256": sha256_bytes(source),
            "source_file": filename,
        }
    commit = (os.environ.get("GITHUB_SHA", "").strip()
              or _git_output(source_root, "rev-parse", "HEAD")).lower()
    if not re.fullmatch(r"[0-9a-f]{40}", commit):
        commit = "unavailable"
    status = _git_output(source_root, "status", "--porcelain", "--untracked-files=no")
    dirty = bool(status)
    build_time = (os.environ.get("DF_BUILD_TIME_GMT8", "").strip()\n                  or datetime.now(timezone(timedelta(hours=8))).isoformat(timespec="seconds"))
    return {
        "schema_version": 1,
        "git_commit": commit,
        "build_time_gmt8": build_time,
        "build_dirty": dirty,
        "components": components,
    }


def build_package(source_root, output_dir):
    source_root = Path(source_root).resolve()
    output_dir = Path(output_dir).resolve()
    build_identity = _component_identity(source_root)
    output_dir.mkdir(parents=True, exist_ok=True)
    payload = {}
    for relative in RUNTIME_FILES:
        path = source_root / relative
        if not path.is_file():
            raise FileNotFoundError("required runtime file missing: {}".format(relative))
        payload[relative] = path.read_bytes()
    readme_path = source_root / README_SOURCE
    if not readme_path.is_file():
        raise FileNotFoundError("deployment README missing: {}".format(readme_path))
    readme = readme_path.read_bytes()
    preflight_path = source_root / PREFLIGHT_SOURCE
    if not preflight_path.is_file():
        raise FileNotFoundError("candidate preflight tool missing: {}".format(preflight_path))
    preflight = preflight_path.read_bytes()
    build_identity_bytes = (json.dumps(build_identity, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")

    server_text = payload["server2.py"].decode("utf-8")
    version_match = re.search(r'^BUILD_VERSION\s*=\s*["\']([^"\']+)["\']',
                              server_text, re.MULTILINE)
    if not version_match:
        raise ValueError("server2.py BUILD_VERSION not found")
    build_version = version_match.group(1)
    files = {
        name: {"sha256": sha256_bytes(data), "size_bytes": len(data)}
        for name, data in payload.items()
    }
    preflight_info = {"sha256": sha256_bytes(preflight), "size_bytes": len(preflight)}
    manifest = {
        "package_format": 1,
        "build_version": build_version,
        "build_identity": build_identity,
        "python_minimum": "3.10",
        "runtime_files": files,
        "preflight_tool": {PREFLIGHT_ARCHIVE: preflight_info},
        "runtime_notes": [
            "SQLite runtime databases are intentionally not included.",
            "Existing track_history.db and chat_dedup.sqlite3 must be backed up and preserved.",
            "psutil is installed from requirements-lan-p2p.txt; network-path enumeration degrades closed if unavailable.",
            "Candidate isolation supports DF_HTTP_PORT, DF_HEALTH_PORT, and DF_UDP_LISTEN_PORT overrides.",
            "Keep candidate code directory and working data directory separate from production paths.",
            "track_history.db and uploads are relative to WorkingDirectory; chat_dedup.sqlite3 is beside server2.py.",
            "The read-only preflight tool checks paths, dependencies, and port availability; it never starts the server.",
        ],
        "isolated_validation": {
            "environment": {
                "DF_HTTP_PORT": "unused TCP port, default 8080",
                "DF_HEALTH_PORT": "unused TCP port, default 8081",
                "DF_UDP_LISTEN_PORT": "unused UDP port, default 8887"
            },
            "data_layout": {
                "track_history.db": "WorkingDirectory/track_history.db",
                "uploads": "WorkingDirectory/uploads/",
                "chat_dedup.sqlite3": "directory containing server2.py/chat_dedup.sqlite3"
            }
        },
    }
    manifest_bytes = (json.dumps(manifest, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")
    all_checksums = {name: files[name]["sha256"] for name in RUNTIME_FILES}
    all_checksums[PREFLIGHT_ARCHIVE] = preflight_info["sha256"]
    all_checksums["build_identity.json"] = sha256_bytes(build_identity_bytes)
    all_checksums["build_identity.py"] = files["build_identity.py"]["sha256"]
    sums = "".join("{}  {}\n".format(all_checksums[name], name)
                   for name in sorted(all_checksums)).encode("utf-8")

    archive_name = "server2-{}-armbian-minimal.zip".format(build_version)
    archive_path = output_dir / archive_name
    entries = dict(payload)
    entries[ARCHIVE_README] = readme
    entries[PREFLIGHT_ARCHIVE] = preflight
    entries[ARCHIVE_MANIFEST] = manifest_bytes
    entries["build_identity.json"] = build_identity_bytes
    entries[ARCHIVE_SUMS] = sums
    with zipfile.ZipFile(archive_path, "w", compression=zipfile.ZIP_DEFLATED,
                         compresslevel=9) as archive:
        for name in sorted(entries):
            info = zipfile.ZipInfo(name, date_time=(2020, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            archive.writestr(info, entries[name])
    archive_hash = hashlib.sha256(archive_path.read_bytes()).hexdigest()
    checksum_path = output_dir / (archive_name + ".sha256")
    checksum_path.write_text("{}  {}\n".format(archive_hash, archive_name), encoding="ascii")
    return archive_path, checksum_path, manifest


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-root", default=".")
    parser.add_argument("--output-dir", default="dist")
    args = parser.parse_args()
    archive, checksum, manifest = build_package(args.source_root, args.output_dir)
    print("package={}".format(archive))
    print("sha256_file={}".format(checksum))
    print("build_version={}".format(manifest["build_version"]))
    print("git_commit={}".format(manifest["build_identity"]["git_commit"]))
    print("build_time_gmt8={}".format(manifest["build_identity"]["build_time_gmt8"]))
    print("build_dirty={}".format(manifest["build_identity"]["build_dirty"]))
    print("runtime_files={}".format(",".join(manifest["runtime_files"])))
    print("preflight_tool={}".format(PREFLIGHT_ARCHIVE))
    print("archive_sha256={}".format(hashlib.sha256(archive.read_bytes()).hexdigest()))


if __name__ == "__main__":
    main()
