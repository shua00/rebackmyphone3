"""Shared, fail-closed reader for DeviceFinder Python build identity manifests."""
import hashlib
import json
import os
import re
from pathlib import Path


def _unavailable(component, build_version, protocol_version, runtime_instance_id,
                 config_fingerprint, status="unavailable"):
    return {
        "component": component,
        "build_version": build_version,
        "protocol_version": protocol_version,
        "git_commit": "unavailable",
        "build_time_gmt8": "unavailable",
        "build_dirty": "unavailable",
        "runtime_instance_id": runtime_instance_id,
        "config_fingerprint": config_fingerprint,
        "build_identity_status": status,
    }


def load_build_identity(component, build_version, protocol_version, source_path,
                        runtime_instance_id, config_fingerprint):
    """Load and verify provenance against this component's exact source bytes.

    A missing, malformed, mismatched, or unverifiable manifest never falls back
    to independently supplied environment values.
    """
    manifest_path = os.environ.get("DF_BUILD_IDENTITY_PATH", "").strip()
    if manifest_path:
        path = Path(manifest_path).expanduser()
    else:
        path = Path(source_path).resolve().with_name("build_identity.json")

    if not path.is_file():
        return _unavailable(component, build_version, protocol_version,
                             runtime_instance_id, config_fingerprint)

    try:
        manifest = json.loads(path.read_text(encoding="utf-8"))
        if manifest.get("schema_version") != 1:
            raise ValueError("unsupported schema")
        commit = str(manifest["git_commit"]).lower()
        build_time = str(manifest["build_time_gmt8"])
        dirty = manifest["build_dirty"]
        if not re.fullmatch(r"[0-9a-f]{40}", commit):
            raise ValueError("invalid commit")
        if not re.fullmatch(r"\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\+08:00", build_time):
            raise ValueError("invalid GMT+8 build time")
        if dirty not in (True, False):
            raise ValueError("invalid dirty flag")
        item = manifest["components"][component]
        if item["build_version"] != build_version:
            raise ValueError("component version mismatch")
        expected = str(item["source_sha256"]).lower()
        if not re.fullmatch(r"[0-9a-f]{64}", expected):
            raise ValueError("invalid source hash")
        actual = hashlib.sha256(Path(source_path).read_bytes()).hexdigest()
        if actual != expected:
            raise ValueError("component source hash mismatch")
        return {
            "component": component,
            "build_version": build_version,
            "protocol_version": protocol_version,
            "git_commit": commit,
            "build_time_gmt8": build_time,
            "build_dirty": str(dirty).lower(),
            "runtime_instance_id": runtime_instance_id,
            "config_fingerprint": config_fingerprint,
            "build_identity_status": "verified",
        }
    except Exception:
        return _unavailable(component, build_version, protocol_version,
                             runtime_instance_id, config_fingerprint,
                             status="invalid")
