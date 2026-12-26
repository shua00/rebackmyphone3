"""Fail-closed verifier for DeviceFinder Python component build identity."""
import hashlib
import json
import os
import re
import stat
from pathlib import Path

REQUIRED_RUNTIME_FILES = {"build_identity.py", "lan_p2p_core.py", "lan_p2p_network_paths.py"}


def _unavailable(component, build_version, protocol_version, runtime_instance_id,
                 config_fingerprint, status="unavailable"):
    return {
        "component": component, "build_version": build_version,
        "protocol_version": protocol_version, "git_commit": "unavailable",
        "build_time_gmt8": "unavailable", "build_dirty": "unavailable",
        "runtime_instance_id": runtime_instance_id,
        "config_fingerprint": config_fingerprint,
        "build_identity_status": status,
    }


def _regular_file_without_symlinks(base, relative):
    base = Path(base).resolve()
    rel = Path(relative)
    if rel.is_absolute() or not rel.parts or any(part in ("", ".", "..") for part in rel.parts):
        raise ValueError("unsafe runtime manifest path")
    current = base
    for index, part in enumerate(rel.parts):
        current = current / part
        info = current.lstat()
        if stat.S_ISLNK(info.st_mode):
            raise ValueError("symlink in runtime dependency path")
        if index < len(rel.parts) - 1 and not stat.S_ISDIR(info.st_mode):
            raise ValueError("runtime dependency parent is not a directory")
    if not stat.S_ISREG(current.lstat().st_mode):
        raise ValueError("runtime dependency is not a regular file")
    resolved = current.resolve(strict=True)
    resolved.relative_to(base)
    return resolved


def _read_manifest(source_path):
    override = os.environ.get("DF_BUILD_IDENTITY_PATH", "").strip()
    if Path(source_path).is_symlink():
        raise ValueError("component source must not be a symlink")
    source = Path(source_path).resolve(strict=True)
    candidate = Path(override).expanduser() if override else source.with_name("build_identity.json")
    if candidate.is_symlink():
        raise ValueError("build identity manifest must not be a symlink")
    if not candidate.is_file():
        raise FileNotFoundError("build identity manifest missing")
    return json.loads(candidate.read_text(encoding="utf-8")), source.parent


def load_build_identity(component, build_version, protocol_version, source_path,
                        runtime_instance_id, config_fingerprint):
    """Verify component and every declared shared runtime dependency by exact bytes."""
    try:
        manifest, runtime_root = _read_manifest(source_path)
    except FileNotFoundError:
        return _unavailable(component, build_version, protocol_version,
                             runtime_instance_id, config_fingerprint)
    except Exception:
        return _unavailable(component, build_version, protocol_version,
                             runtime_instance_id, config_fingerprint, "invalid")
    try:
        if manifest.get("schema_version") != 1:
            raise ValueError("unsupported schema")
        commit = str(manifest["git_commit"]).lower()
        build_time = str(manifest["build_time_gmt8"])
        dirty = manifest["build_dirty"]
        if not re.fullmatch(r"[0-9a-f]{40}", commit):
            raise ValueError("invalid commit")
        if not re.fullmatch(r"\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\+08:00", build_time):
            raise ValueError("invalid GMT+8 build time")
        if type(dirty) is not bool:
            raise ValueError("invalid dirty flag")
        item = manifest["components"][component]
        if item["build_version"] != build_version:
            raise ValueError("component version mismatch")
        source_rel = item["source_file"]
        source = _regular_file_without_symlinks(runtime_root, source_rel)
        if source.resolve() != Path(source_path).resolve(strict=True):
            raise ValueError("component source path mismatch")
        expected_source = str(item["source_sha256"]).lower()
        if not re.fullmatch(r"[0-9a-f]{64}", expected_source):
            raise ValueError("invalid component source hash")
        if hashlib.sha256(source.read_bytes()).hexdigest() != expected_source:
            raise ValueError("component source hash mismatch")
        runtime_files = manifest.get("runtime_files")
        if not isinstance(runtime_files, dict) or set(runtime_files) != REQUIRED_RUNTIME_FILES:
            raise ValueError("runtime dependency closure is incomplete or unexpected")
        for relative, metadata in runtime_files.items():
            if not isinstance(metadata, dict):
                raise ValueError("invalid runtime dependency metadata")
            expected = str(metadata.get("sha256", "")).lower()
            if not re.fullmatch(r"[0-9a-f]{64}", expected):
                raise ValueError("invalid runtime dependency hash")
            dependency = _regular_file_without_symlinks(runtime_root, relative)
            if hashlib.sha256(dependency.read_bytes()).hexdigest() != expected:
                raise ValueError("runtime dependency hash mismatch: " + relative)
        return {
            "component": component, "build_version": build_version,
            "protocol_version": protocol_version, "git_commit": commit,
            "build_time_gmt8": build_time, "build_dirty": str(dirty).lower(),
            "runtime_instance_id": runtime_instance_id,
            "config_fingerprint": config_fingerprint,
            "build_identity_status": "verified",
        }
    except Exception:
        return _unavailable(component, build_version, protocol_version,
                             runtime_instance_id, config_fingerprint, "invalid")
