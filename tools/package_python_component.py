#!/usr/bin/env python3
"""Build source-bound minimal Rescue2 (RS) or Chat (CH) packages."""
import argparse
import hashlib
import json
import re
import zipfile
from pathlib import Path

try:
    from .generate_build_identity import generate_build_identity
except ImportError:
    from generate_build_identity import generate_build_identity

COMPONENTS = {
    "RS": {"source": "rescue2.py", "prefix": "rescue2"},
    "CH": {"source": "chat.py", "prefix": "chat"},
}
COMMON_RUNTIME_FILES = (
    "build_identity.py",
    "lan_p2p_core.py",
    "lan_p2p_network_paths.py",
)
README_NAME = "DEPLOYMENT_README.md"
MANIFEST_NAME = "manifest.json"
CHECKSUMS_NAME = "SHA256SUMS"
BUILD_VERSION_PATTERN = re.compile(
    r"^BUILD_VERSION\s*=\s*['\"]([^'\"]+)['\"]", re.MULTILINE
)


def _sha256(data):
    return hashlib.sha256(data).hexdigest()


def _json_bytes(value):
    return (json.dumps(value, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")


def build_component_package(source_root, output_dir, component, build_time_gmt8=None):
    component = str(component).upper()
    if component not in COMPONENTS:
        raise ValueError("component must be RS or CH")
    root = Path(source_root).resolve()
    output = Path(output_dir).resolve()
    source_name = COMPONENTS[component]["source"]
    runtime_names = (source_name,) + COMMON_RUNTIME_FILES

    identity_path = root / "build_identity.json"
    identity = generate_build_identity(
        root, output_path=identity_path, build_time_gmt8=build_time_gmt8)
    identity_bytes = _json_bytes(identity)
    identity_component = identity.get("components", {}).get(component)
    if not identity_component or identity_component.get("source_file") != source_name:
        raise ValueError("build identity does not contain the requested component")
    if identity_component.get("source_sha256") != _sha256((root / source_name).read_bytes()):
        raise ValueError("component source does not match build identity")

    payload = {}
    for relative in runtime_names:
        path = root / relative
        if not path.is_file():
            raise FileNotFoundError("required runtime file missing: {}".format(relative))
        payload[relative] = path.read_bytes()

    source_text = payload[source_name].decode("utf-8")
    version_match = BUILD_VERSION_PATTERN.search(source_text)
    if not version_match:
        raise ValueError("{} BUILD_VERSION not found".format(source_name))
    build_version = version_match.group(1)

    readme = """# {component} minimal deployment

Component: {component}
Build version: {version}
Python: 3.10+

Required runtime files are listed in manifest.json. Keep build_identity.json
beside the service script and shared modules so startup provenance is verified.

Optional network capability: install psutil from the deployment environment
(for example: python -m pip install 'psutil>=5.9,<8'). The service can start
without psutil, but interface enumeration and directed broadcast discovery
may be reduced. This archive intentionally does not vendor third-party wheels.

Set DF_CHAT_MODE=standalone when deploying CH independently. RS optional
device-management commands (adb, ip, arp, aapt/aapt2) are not bundled.
The RS archive excludes rescue2_admin_identity.py and cryptography, so its
Windows DPAPI administrator identity feature is unavailable in this package.
Runtime databases, logs, uploads, credentials, and user data are not
included; back up and preserve existing data separately.
""".format(component=component, version=build_version).encode("utf-8")

    runtime_info = {
        name: {"sha256": _sha256(data), "size_bytes": len(data)}
        for name, data in payload.items()
    }
    manifest = {
        "package_format": 1,
        "component": component,
        "build_version": build_version,
        "build_identity": identity,
        "python_minimum": "3.10",
        "runtime_files": runtime_info,
        "optional_dependencies": {
            "psutil": ">=5.9,<8; recommended for full network-interface enumeration"
        },
        "excluded_runtime_data": [
            "SQLite databases", "logs", "uploads", "received_logs", "credentials"
        ],
        "component_notes": (
            ["Set DF_CHAT_MODE=standalone for independent CH deployment."]
            if component == "CH" else
            ["ADB/ip/arp/aapt are not bundled; the Windows DPAPI administrator identity helper is excluded from this minimal archive."]
        ),
    }
    entries = dict(payload)
    entries["build_identity.json"] = identity_bytes
    entries[README_NAME] = readme
    entries[MANIFEST_NAME] = _json_bytes(manifest)
    checksums = {name: _sha256(data) for name, data in entries.items()}
    entries[CHECKSUMS_NAME] = "".join(
        "{}  {}\n".format(checksums[name], name) for name in sorted(checksums)
    ).encode("ascii")

    output.mkdir(parents=True, exist_ok=True)
    archive_name = "{}-{}-minimal.zip".format(
        COMPONENTS[component]["prefix"], build_version)
    archive_path = output / archive_name
    with zipfile.ZipFile(archive_path, "w", compression=zipfile.ZIP_DEFLATED,
                         compresslevel=9) as archive:
        for name in sorted(entries):
            info = zipfile.ZipInfo(name, date_time=(2020, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            archive.writestr(info, entries[name])

    archive_hash = _sha256(archive_path.read_bytes())
    checksum_path = output / (archive_name + ".sha256")
    checksum_path.write_text("{}  {}\n".format(archive_hash, archive_name),
                             encoding="ascii")
    return archive_path, checksum_path, manifest


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--component", required=True, choices=("RS", "CH"))
    parser.add_argument("--source-root", default=".")
    parser.add_argument("--output-dir", default="dist")
    args = parser.parse_args()
    archive, checksum, manifest = build_component_package(
        args.source_root, args.output_dir, args.component)
    print("package={}".format(archive))
    print("sha256_file={}".format(checksum))
    print("component={}".format(manifest["component"]))
    print("build_version={}".format(manifest["build_version"]))
    print("git_commit={}".format(manifest["build_identity"]["git_commit"]))
    print("build_time_gmt8={}".format(manifest["build_identity"]["build_time_gmt8"]))
    print("build_dirty={}".format(str(manifest["build_identity"]["build_dirty"]).lower()))
    print("runtime_files={}".format(",".join(manifest["runtime_files"])))
    print("archive_sha256={}".format(_sha256(archive.read_bytes())))


if __name__ == "__main__":
    main()
