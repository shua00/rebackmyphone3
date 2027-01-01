#!/usr/bin/env python3
"""Build source-bound minimal Rescue2 (RS) or Chat (CH) packages."""
import argparse
import hashlib
import json
import re
import stat
import zipfile
from pathlib import Path

try:
    from .generate_build_identity import generate_build_identity, write_build_identity
except ImportError:
    from generate_build_identity import generate_build_identity, write_build_identity

COMPONENTS = {"RS": {"source": "rescue2.py", "prefix": "rescue2"},
              "CH": {"source": "chat.py", "prefix": "chat"}}
COMMON_RUNTIME_FILES = ("build_identity.py", "lan_p2p_core.py", "lan_p2p_network_paths.py")
BUILD_VERSION_PATTERN = re.compile(r'^BUILD_VERSION\s*=\s*["\']([^"\']+)["\']', re.MULTILINE)


def _sha256(data):
    return hashlib.sha256(data).hexdigest()


def _safe_source(root, relative):
    path = root / relative
    current = root
    for part in Path(relative).parts:
        current = current / part
        info = current.lstat()
        if stat.S_ISLNK(info.st_mode):
            raise ValueError("symlink runtime source rejected: " + relative)
    if not stat.S_ISREG(path.lstat().st_mode):
        raise ValueError("runtime source is not a regular file: " + relative)
    path.resolve(strict=True).relative_to(root)
    return path.read_bytes()


def _json_bytes(value):
    return (json.dumps(value, ensure_ascii=False, indent=2, sort_keys=True) + "\n").encode("utf-8")


def build_component_package(source_root, output_dir, component, build_time_gmt8=None):
    component = str(component).upper()
    if component not in COMPONENTS:
        raise ValueError("component must be RS or CH")
    root_arg = Path(source_root)
    if root_arg.is_symlink():
        raise ValueError("source root must not be a symlink")
    root = root_arg.resolve(strict=True)
    source_name = COMPONENTS[component]["source"]
    runtime_names = (source_name,) + COMMON_RUNTIME_FILES
    payload = {name: _safe_source(root, name) for name in runtime_names}
    requirements_name = "requirements-lan-p2p.txt"
    requirements_bytes = _safe_source(root, requirements_name)
    source_text = payload[source_name].decode("utf-8")
    match = BUILD_VERSION_PATTERN.search(source_text)
    if not match:
        raise ValueError(source_name + " BUILD_VERSION not found")
    build_version = match.group(1)

    identity_path = root / "build_identity.json"
    if identity_path.is_symlink():
        raise ValueError("build_identity.json must not be a symlink")
    identity = generate_build_identity(root, identity_path, build_time_gmt8)
    item = identity.get("components", {}).get(component)
    if not item or item.get("source_file") != source_name:
        raise ValueError("build identity does not contain requested component")
    if item.get("source_sha256") != _sha256(payload[source_name]):
        raise ValueError("component source does not match build identity")
    for name in COMMON_RUNTIME_FILES:
        expected = identity["runtime_files"].get(name, {}).get("sha256")
        if expected != _sha256(payload[name]):
            raise ValueError("runtime dependency changed during package build: " + name)

    identity_bytes = _json_bytes(identity)
    readme = ("""# {component} minimal deployment

Component: {component}
Build version: {version}
Python: 3.10+

Required runtime files are listed in manifest.json. Keep build_identity.json
beside the service script and shared modules so startup provenance is verified.

Install the external LAN P2P dependency with:
    python -m pip install -r requirements-lan-p2p.txt

The requirements file is included as an installation contract. Third-party
packages and wheels are not bundled. Runtime databases, logs, uploads,
credentials and user data are excluded; preserve existing data separately.
""".format(component=component, version=build_version)).encode("utf-8")
    runtime_info = {name: {"sha256": _sha256(data), "size_bytes": len(data)}
                    for name, data in payload.items()}
    manifest = {
        "package_format": 2, "component": component, "build_version": build_version,
        "build_identity": identity, "python_minimum": "3.10",
        "runtime_files": runtime_info,
        "external_dependencies": {
            "requirements_file": requirements_name,
            "packages": ["psutil>=5.9,<8"],
            "install_command": "python -m pip install -r requirements-lan-p2p.txt",
            "requirements_sha256": _sha256(requirements_bytes),
        },
        "excluded_runtime_data": ["SQLite databases", "logs", "uploads", "credentials"],
    }
    entries = dict(payload)
    entries["build_identity.json"] = identity_bytes
    entries[requirements_name] = requirements_bytes
    entries["DEPLOYMENT_README.md"] = readme
    entries["manifest.json"] = _json_bytes(manifest)
    entries["SHA256SUMS"] = "".join(
        "{}  {}\n".format(_sha256(entries[name]), name) for name in sorted(entries)
    ).encode("ascii")

    output = Path(output_dir).resolve()
    output.mkdir(parents=True, exist_ok=True)
    archive_name = "{}-{}-minimal.zip".format(COMPONENTS[component]["prefix"], build_version)
    archive_path = output / archive_name
    checksum_path = output / (archive_name + ".sha256")
    if archive_path.is_symlink() or checksum_path.is_symlink():
        raise ValueError("package output must not overwrite symlinks")
    with zipfile.ZipFile(archive_path, "w", compression=zipfile.ZIP_DEFLATED,
                         compresslevel=9) as archive:
        for name in sorted(entries):
            info = zipfile.ZipInfo(name, date_time=(2020, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            archive.writestr(info, entries[name])
    archive_hash = _sha256(archive_path.read_bytes())
    checksum_path.write_text("{}  {}\n".format(archive_hash, archive_name), encoding="ascii")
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
    print("archive_sha256={}".format(_sha256(archive.read_bytes())))


if __name__ == "__main__":
    main()
