#!/usr/bin/env python3
"""Inspect an AI Niang Saga APK: package, version, signature, ABI, permissions, inventory."""

from __future__ import annotations

import hashlib
import json
import os
import shutil
import subprocess
import zipfile
from pathlib import Path

FIXED_RELEASE_CERT_SHA256 = "3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649"
DIRECTOR_MARKERS = (
    "director-run.jsonl",
    "director-error.jsonl",
    "com/aitrainer/game/director",
    "AI Director",
)


def _which(name: str) -> str | None:
    found = shutil.which(name)
    if found:
        return found
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk:
        return None
    candidates = []
    if name in {"aapt", "aapt2", "apksigner"}:
        build_tools = Path(sdk) / "build-tools"
        if build_tools.is_dir():
            for child in sorted(build_tools.iterdir(), reverse=True):
                candidates.append(child / name)
    if name == "adb":
        candidates.append(Path(sdk) / "platform-tools" / "adb")
    for path in candidates:
        if path.is_file() and os.access(path, os.X_OK):
            return str(path)
    return None


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _run(cmd: list[str]) -> subprocess.CompletedProcess[str]:
    return subprocess.run(cmd, text=True, capture_output=True)


def inspect_apk(apk: Path) -> dict:
    apk = apk.resolve()
    result: dict = {
        "path": str(apk),
        "exists": apk.is_file(),
        "sha256": None,
        "size": None,
        "package": None,
        "versionName": None,
        "versionCode": None,
        "minSdk": None,
        "targetSdk": None,
        "nativeCode": [],
        "permissions": [],
        "certSha256": None,
        "fixedReleaseCert": False,
        "hasEnergy4": False,
        "hasDirectorClasses": False,
        "entryCount": 0,
        "inventorySha256": None,
        "errors": [],
    }
    if not apk.is_file():
        result["errors"].append("apk missing")
        return result

    result["sha256"] = sha256_file(apk)
    result["size"] = apk.stat().st_size

    aapt = _which("aapt")
    if aapt:
        badging = _run([aapt, "dump", "badging", str(apk)])
        if badging.returncode != 0:
            result["errors"].append(badging.stderr.strip() or "aapt dump badging failed")
        else:
            for line in badging.stdout.splitlines():
                if line.startswith("package:"):
                    for token in line.split():
                        if token.startswith("name="):
                            result["package"] = token.split("=", 1)[1].strip("'")
                        elif token.startswith("versionName="):
                            result["versionName"] = token.split("=", 1)[1].strip("'")
                        elif token.startswith("versionCode="):
                            result["versionCode"] = token.split("=", 1)[1].strip("'")
                elif line.startswith("sdkVersion:"):
                    result["minSdk"] = line.split(":", 1)[1].strip().strip("'")
                elif line.startswith("targetSdkVersion:"):
                    result["targetSdk"] = line.split(":", 1)[1].strip().strip("'")
                elif line.startswith("native-code:"):
                    result["nativeCode"] = [
                        part.strip().strip("'") for part in line.split(":", 1)[1].split()
                    ]
                elif line.startswith("uses-permission:"):
                    name = line.split("name=", 1)[-1].strip().strip("'")
                    result["permissions"].append(name)
    else:
        result["errors"].append("aapt not found")

    apksigner = _which("apksigner")
    if apksigner:
        certs = _run([apksigner, "verify", "--print-certs", str(apk)])
        text = (certs.stdout or "") + (certs.stderr or "")
        if certs.returncode != 0:
            result["errors"].append(text.strip() or "apksigner verify failed")
        for line in text.splitlines():
            if "SHA-256 digest:" in line:
                result["certSha256"] = line.split(":", 1)[1].strip().lower()
                break
        result["fixedReleaseCert"] = result["certSha256"] == FIXED_RELEASE_CERT_SHA256
    else:
        result["errors"].append("apksigner not found")

    names: list[str] = []
    director_hits = 0
    with zipfile.ZipFile(apk) as archive:
        names = sorted(archive.namelist())
        result["entryCount"] = len(names)
        result["hasEnergy4"] = "assets/art/vfx/energy4.png" in names
        for name in names:
            if name.endswith(".dex"):
                data = archive.read(name)
                director_hits += sum(data.count(marker.encode("utf-8")) for marker in DIRECTOR_MARKERS)
    result["hasDirectorClasses"] = director_hits > 0
    inventory = "\n".join(names).encode("utf-8")
    result["inventorySha256"] = hashlib.sha256(inventory).hexdigest()
    result["directorMarkerHits"] = director_hits
    return result


def main() -> None:
    import argparse

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    args = parser.parse_args()
    print(json.dumps(inspect_apk(args.apk), ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
