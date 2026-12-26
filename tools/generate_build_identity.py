#!/usr/bin/env python3
"""Generate a source-bound identity manifest for independent Python services."""
import argparse
import hashlib
import json
import os
import re
import stat
import subprocess
import tempfile
from datetime import datetime, timedelta, timezone
from pathlib import Path

COMPONENT_SOURCES = (("SV", "server2.py"), ("RS", "rescue2.py"), ("CH", "chat.py"))
COMMON_RUNTIME_FILES = ("build_identity.py", "lan_p2p_core.py", "lan_p2p_network_paths.py")
_BUILD_TIME = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\+08:00$")
_COMMIT = re.compile(r"^[0-9a-f]{40}$")
_VERSION = re.compile(r'^BUILD_VERSION\s*=\s*["\']([^"\']+)["\']', re.MULTILINE)


def _git(root, *args):
    try:
        return subprocess.check_output(["git", "-C", str(root), *args],
                                       stderr=subprocess.DEVNULL, text=True).strip()
    except (OSError, subprocess.CalledProcessError):
        return ""


def _safe_file(root, relative):
    rel = Path(relative)
    if rel.is_absolute() or not rel.parts or any(part in ("", ".", "..") for part in rel.parts):
        raise ValueError("unsafe source path: " + str(relative))
    current = root
    for index, part in enumerate(rel.parts):
        current = current / part
        info = current.lstat()
        if stat.S_ISLNK(info.st_mode):
            raise ValueError("symlink source rejected: " + str(relative))
        if index < len(rel.parts) - 1 and not stat.S_ISDIR(info.st_mode):
            raise ValueError("source parent is not a directory: " + str(relative))
    if not stat.S_ISREG(current.lstat().st_mode):
        raise ValueError("source is not a regular file: " + str(relative))
    resolved = current.resolve(strict=True)
    resolved.relative_to(root)
    return resolved


def _safe_output(root, output_path):
    raw = Path(output_path)
    candidate = raw if raw.is_absolute() else root / raw
    try:
        relative = candidate.absolute().relative_to(root)
    except ValueError:
        raise ValueError("build identity output must remain inside source root")
    if not relative.parts or any(part in ("", ".", "..") for part in relative.parts):
        raise ValueError("build identity output path is not normalized inside source root")
    current = root
    for part in relative.parts[:-1]:
        current = current / part
        if os.path.lexists(current) and (current.is_symlink() or not current.is_dir()):
            raise ValueError("unsafe build identity output parent")
    target = root / relative
    if target.is_symlink():
        raise ValueError("build identity output must not be a symlink")
    return target


def _dirty(root, excluded):
    status = _git(root, "status", "--porcelain", "--untracked-files=all")
    for line in status.splitlines():
        name = line[3:].strip().strip('"')
        if " -> " in name:
            name = name.rsplit(" -> ", 1)[-1].strip('"')
        if name != excluded:
            return True
    return False


def generate_build_identity(source_root, output_path=None, build_time_gmt8=None,
                            expected_commit=None):
    root_arg = Path(source_root)
    if root_arg.is_symlink():
        raise ValueError("source root must not be a symlink")
    root = root_arg.resolve(strict=True)
    if not root.is_dir():
        raise ValueError("source root must be a directory")
    head = _git(root, "rev-parse", "HEAD").lower()
    if not _COMMIT.fullmatch(head):
        raise ValueError("source_root must be inside a Git worktree with a full HEAD commit")
    requested = (expected_commit if expected_commit is not None else
                 os.environ.get("GITHUB_SHA", "")).strip().lower()
    if requested and requested != head:
        raise ValueError("GITHUB_SHA does not match source_root HEAD")
    build_time = (build_time_gmt8 or os.environ.get("DF_BUILD_TIME_GMT8", "").strip()
                  or datetime.now(timezone(timedelta(hours=8))).isoformat(timespec="seconds"))
    if not _BUILD_TIME.fullmatch(build_time):
        raise ValueError("build_time_gmt8 must be ISO 8601 with +08:00 offset")
    components = {}
    for component, filename in COMPONENT_SOURCES:
        source = _safe_file(root, filename).read_bytes()
        match = _VERSION.search(source.decode("utf-8"))
        if not match:
            raise ValueError(filename + " BUILD_VERSION not found")
        components[component] = {
            "build_version": match.group(1), "source_file": filename,
            "source_sha256": hashlib.sha256(source).hexdigest(),
        }
    runtime_files = {}
    for filename in COMMON_RUNTIME_FILES:
        data = _safe_file(root, filename).read_bytes()
        runtime_files[filename] = {"sha256": hashlib.sha256(data).hexdigest(),
                                   "size_bytes": len(data)}
    excluded = None
    if output_path is not None:
        excluded = _safe_output(root, output_path).relative_to(root).as_posix()
    return {
        "schema_version": 1, "git_commit": requested or head,
        "build_time_gmt8": build_time, "build_dirty": _dirty(root, excluded),
        "components": components, "runtime_files": runtime_files,
    }


def write_build_identity(manifest, output_path, source_root="."):
    root = Path(source_root).resolve(strict=True)
    path = _safe_output(root, output_path)
    path.parent.mkdir(parents=True, exist_ok=True)
    data = (json.dumps(manifest, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")
    descriptor, temporary = tempfile.mkstemp(prefix=path.name + ".", suffix=".tmp", dir=str(path.parent))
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
    parser.add_argument("--build-time-gmt8")
    args = parser.parse_args()
    root = Path(args.source_root).resolve()
    output = _safe_output(root, args.output)
    manifest = generate_build_identity(root, output, args.build_time_gmt8)
    write_build_identity(manifest, output, root)
    print("identity_file={}".format(output))
    print("git_commit={}".format(manifest["git_commit"]))
    print("build_time_gmt8={}".format(manifest["build_time_gmt8"]))
    print("build_dirty={}".format(str(manifest["build_dirty"]).lower()))


if __name__ == "__main__":
    main()
