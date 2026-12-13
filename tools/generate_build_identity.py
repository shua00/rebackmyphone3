#!/usr/bin/env python3
"""Generate a source-bound build_identity.json for independent Python services."""
import argparse
import hashlib
import json
import os
import re
import subprocess
import tempfile
from datetime import datetime, timedelta, timezone
from pathlib import Path

COMPONENT_SOURCES = (
    ("SV", "server2.py"),
    ("RS", "rescue2.py"),
    ("CH", "chat.py"),
)
_BUILD_TIME_PATTERN = re.compile(
    r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\+08:00$"
)
_COMMIT_PATTERN = re.compile(r"^[0-9a-f]{40}$")
_VERSION_PATTERN = re.compile(
    r'^BUILD_VERSION\s*=\s*["\']([^"\']+)["\']', re.MULTILINE
)


def _git_output(root, *args):
    try:
        return subprocess.check_output(
            ["git", "-C", str(root), *args],
            stderr=subprocess.DEVNULL, text=True
        ).strip()
    except (OSError, subprocess.CalledProcessError):
        return ""


def _output_relative_path(root, output_path):
    if output_path is None:
        return None
    try:
        return Path(output_path).resolve().relative_to(root.resolve()).as_posix()
    except ValueError:
        return None


def _is_dirty(root, excluded_output=None):
    status = _git_output(root, "status", "--porcelain", "--untracked-files=all")
    if not status:
        return False
    for line in status.splitlines():
        path = line[3:].strip()
        if " -> " in path:
            path = path.rsplit(" -> ", 1)[-1]
        if excluded_output and path.strip('"') == excluded_output:
            continue
        return True
    return False


def generate_build_identity(source_root, output_path=None, build_time_gmt8=None,
                            expected_commit=None):
    """Return a manifest; output_path is excluded from dirty-state detection."""
    root = Path(source_root).resolve()
    head = _git_output(root, "rev-parse", "HEAD").lower()
    if not _COMMIT_PATTERN.fullmatch(head):
        raise ValueError("source_root must be inside a Git worktree with a full HEAD commit")
    requested_commit = (expected_commit if expected_commit is not None else os.environ.get("GITHUB_SHA", "")).strip().lower()
    if requested_commit and requested_commit != head:
        raise ValueError("GITHUB_SHA does not match source_root HEAD")
    commit = requested_commit or head

    build_time = (build_time_gmt8 or os.environ.get("DF_BUILD_TIME_GMT8", "").strip()
                  or datetime.now(timezone(timedelta(hours=8))).isoformat(timespec="seconds"))
    if not _BUILD_TIME_PATTERN.fullmatch(build_time):
        raise ValueError("build_time_gmt8 must be ISO 8601 with +08:00 offset")

    components = {}
    for component, filename in COMPONENT_SOURCES:
        source_path = root / filename
        if not source_path.is_file():
            raise FileNotFoundError("component source missing: {}".format(filename))
        source = source_path.read_bytes()
        match = _VERSION_PATTERN.search(source.decode("utf-8"))
        if not match:
            raise ValueError("{} BUILD_VERSION not found".format(filename))
        components[component] = {
            "build_version": match.group(1),
            "source_file": filename,
            "source_sha256": hashlib.sha256(source).hexdigest(),
        }

    return {
        "schema_version": 1,
        "git_commit": commit,
        "build_time_gmt8": build_time,
        "build_dirty": _is_dirty(root, _output_relative_path(root, output_path)),
        "components": components,
    }


def write_build_identity(manifest, output_path):
    path = Path(output_path).resolve()
    path.parent.mkdir(parents=True, exist_ok=True)
    data = (json.dumps(manifest, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")
    descriptor, temporary = tempfile.mkstemp(prefix=path.name + ".", suffix=".tmp",
                                               dir=str(path.parent))
    try:
        with os.fdopen(descriptor, "wb") as stream:
            stream.write(data)
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(temporary, path)
    except Exception:
        try:
            os.unlink(temporary)
        except OSError:
            pass
        raise
    return path


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-root", default=".")
    parser.add_argument("--output", default="build_identity.json")
    parser.add_argument("--build-time-gmt8", default=None)
    args = parser.parse_args()
    output = Path(args.output)
    if not output.is_absolute():
        output = Path(args.source_root).resolve() / output
    manifest = generate_build_identity(
        args.source_root, output_path=output,
        build_time_gmt8=args.build_time_gmt8)
    write_build_identity(manifest, output)
    print("identity_file={}".format(output))
    print("git_commit={}".format(manifest["git_commit"]))
    print("build_time_gmt8={}".format(manifest["build_time_gmt8"]))
    print("build_dirty={}".format(str(manifest["build_dirty"]).lower()))
    for component in ("SV", "RS", "CH"):
        item = manifest["components"][component]
        print("{}_build_version={}".format(component.lower(), item["build_version"]))
        print("{}_source_sha256={}".format(component.lower(), item["source_sha256"]))


if __name__ == "__main__":
    main()
