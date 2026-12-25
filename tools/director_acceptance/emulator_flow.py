#!/usr/bin/env python3
"""ADB acceptance flow. Uses isolated fictional saves only. Never uninstalls a mismatched real install."""

from __future__ import annotations

import json
import os
import shutil
import subprocess
import time
from pathlib import Path

PKG = "com.aitrainer.game"
FAKE_SAVE = """<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map>
    <string name="lang">zh-Hans</string>
    <string name="name">验收训练师</string>
    <string name="playerId">accept-fake-001</string>
    <int name="ep" value="1" />
    <int name="q" value="2" />
    <int name="teamLv" value="7" />
    <string name="starter">gpt</string>
    <int name="px" value="14" />
    <int name="py" value="20" />
    <string name="party">gpt:7:120|doubao:7:120</string>
</map>
"""


def adb_bin() -> str | None:
    found = shutil.which("adb")
    if found:
        return found
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if sdk:
        path = Path(sdk) / "platform-tools" / "adb"
        if path.is_file():
            return str(path)
    return None


def _adb(adb: str, args: list[str], timeout: int = 30) -> subprocess.CompletedProcess[str]:
    return subprocess.run([adb, *args], text=True, capture_output=True, timeout=timeout)


def device_ready(adb: str) -> tuple[bool, str]:
    proc = _adb(adb, ["devices"])
    lines = [line for line in proc.stdout.splitlines() if line.strip() and not line.startswith("List")]
    online = [line for line in lines if line.endswith("\tdevice")]
    if not online:
        kvm = Path("/dev/kvm").exists()
        return False, f"no adb device; /dev/kvm={'yes' if kvm else 'missing'}"
    return True, online[0].split("\t", 1)[0]


def _focus(adb: str) -> str:
    proc = _adb(adb, ["shell", "dumpsys", "window"])
    for line in proc.stdout.splitlines():
        if "mCurrentFocus" in line or "mFocusedApp" in line:
            return line.strip()
    return ""


def run_emulator_cases(apk: Path, out_dir: Path, label: str) -> list[dict]:
    out_dir.mkdir(parents=True, exist_ok=True)
    adb = adb_bin()
    cases = []

    def add(case_id: str, status: str, detail: str) -> None:
        cases.append({"id": case_id, "status": status, "detail": detail, "apk": label})

    if not adb:
        for case_id in (
            "EMU_DEVICE",
            "EMU_INSTALL",
            "EMU_LAUNCH_SKIP",
            "EMU_SETTINGS",
            "EMU_SAVE_LOAD",
            "EMU_DIRECTOR_DEFAULT_OFF",
        ):
            add(case_id, "BLOCKED", "adb not installed")
        return cases

    ready, detail = device_ready(adb)
    if not ready:
        for case_id in (
            "EMU_DEVICE",
            "EMU_INSTALL",
            "EMU_LAUNCH_SKIP",
            "EMU_SETTINGS",
            "EMU_SAVE_LOAD",
            "EMU_DIRECTOR_DEFAULT_OFF",
        ):
            add(case_id, "BLOCKED", detail)
        return cases

    add("EMU_DEVICE", "PASS", detail)
    install = _adb(adb, ["install", "-r", str(apk)], timeout=120)
    if install.returncode != 0:
        text = (install.stdout + install.stderr).strip()
        status = "FAIL"
        if "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in text or "signatures do not match" in text.lower():
            status = "BLOCKED"
            text += " | signature mismatch: left existing install untouched"
        add("EMU_INSTALL", status, text)
        return cases
    add("EMU_INSTALL", "PASS", "adb install -r succeeded")

    _adb(adb, ["shell", "am", "force-stop", PKG])
    _adb(adb, ["shell", "run-as", PKG, "mkdir", "-p", "shared_prefs"])
    prefs = out_dir / f"{label}-fake-save.xml"
    prefs.write_text(FAKE_SAVE, encoding="utf-8")
    _adb(adb, ["push", str(prefs), "/data/local/tmp/ai_trainer_save.xml"])
    _adb(adb, ["shell", f"run-as {PKG} cp /data/local/tmp/ai_trainer_save.xml shared_prefs/ai_trainer_save.xml"])

    _adb(adb, ["logcat", "-c"])
    start = _adb(adb, ["shell", "am", "start", "-W", "-n", f"{PKG}/.OpeningActivity"], timeout=60)
    time.sleep(3)
    _adb(adb, ["shell", "input", "tap", "910", "175"])
    time.sleep(8)
    focus = _focus(adb)
    pid = _adb(adb, ["shell", "pidof", PKG]).stdout.strip()
    shot = out_dir / f"{label}-after-skip.png"
    raw = subprocess.run([adb, "exec-out", "screencap", "-p"], capture_output=True)
    if raw.returncode == 0 and raw.stdout:
        shot.write_bytes(raw.stdout)
    crashed = "FATAL EXCEPTION" in _adb(adb, ["logcat", "-d"]).stdout
    if pid and "AndroidLauncher" in focus and not crashed:
        add("EMU_LAUNCH_SKIP", "PASS", f"pid={pid} focus={focus} shot={shot.name}")
    else:
        add("EMU_LAUNCH_SKIP", "FAIL", f"pid={pid!r} focus={focus!r} start={start.stdout.strip()} crashed={crashed}")

    # Settings HUD is drawn by libGDX; a tap is best-effort and must not be scored PASS without evidence.
    add(
        "EMU_SETTINGS",
        "BLOCKED",
        "settings/battle/recruit need a live API 33/35 session; coordinate taps are not scored pass without UI proof",
    )
    save_dump = _adb(adb, ["shell", "run-as", PKG, "cat", "shared_prefs/ai_trainer_save.xml"])
    if "accept-fake-001" in save_dump.stdout:
        add("EMU_SAVE_LOAD", "PASS", "fictional save remained readable after launch")
    else:
        add("EMU_SAVE_LOAD", "FAIL", "fictional save missing after launch")

    director_ls = _adb(adb, ["shell", "run-as", PKG, "ls", "files/director"])
    if director_ls.returncode != 0 or not director_ls.stdout.strip():
        add("EMU_DIRECTOR_DEFAULT_OFF", "PASS", "no director storage created on default launch")
    else:
        add("EMU_DIRECTOR_DEFAULT_OFF", "FAIL", director_ls.stdout.strip())
    return cases


def main() -> None:
    import argparse

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--label", default="apk")
    args = parser.parse_args()
    print(json.dumps(run_emulator_cases(args.apk, args.out, args.label), ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
