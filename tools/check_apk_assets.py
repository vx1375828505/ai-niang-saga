#!/usr/bin/env python3
"""Verify that built Android APK(s) contain all required runtime assets and native libs."""

import hashlib
import json
import struct
import sys
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent.parent
OPENING_SHA256 = "cd9d90567452babfa084bcff0c474014389e05d9b94e8d4202a2366d01d88ba9"


def verify_elf64_16kb_aligned(apk_path: Path, lib_name: str, data: bytes) -> None:
    if len(data) < 64 or data[:4] != b"\x7fELF" or data[4] != 2 or data[5] != 1:
        raise SystemExit(f"{apk_path}: {lib_name} is not a valid 64-bit little-endian ELF")
    e_phoff = struct.unpack_from("<Q", data, 32)[0]
    e_phentsize, e_phnum = struct.unpack_from("<HH", data, 54)
    load_checked = 0
    for i in range(e_phnum):
        off = e_phoff + i * e_phentsize
        p_type = struct.unpack_from("<I", data, off)[0]
        if p_type == 1:  # PT_LOAD
            p_align = struct.unpack_from("<Q", data, off + 48)[0]
            load_checked += 1
            if p_align < 16384 or (p_align % 16384) != 0:
                raise SystemExit(
                    f"{apk_path}: {lib_name} PT_LOAD #{load_checked} alignment is {p_align} (< 16384; Android 15+ 16KB page incompatible)"
                )
    if load_checked == 0:
        raise SystemExit(f"{apk_path}: {lib_name} has no PT_LOAD segments")


def collect_expected_assets() -> set[str]:
    expected = {
        "assets/fusion-pixel.ttf",
        "assets/art/fonts/Hud.otf",
        "assets/content/cards.json",
        "assets/content/core.json",
        "assets/content/market.json",
        "assets/content/lang/zh-Hans.json",
        "assets/content/lang/zh-Hant.json",
        "assets/content/lang/en.json",
        "assets/art/edition/packed/gpt_hurt.png",
        "assets/art/edition/packed/deepseek_down.png",
        "assets/art/edition/packed/doubao_down.png",
        "assets/art/edition/packed/kimi_down.png",
        "assets/art/edition/packed/qianwen_down.png",
        "assets/art/edition/packed/deepseek_hurt.png",
        "assets/art/edition/packed/index.json",
        "assets/art/edition/packed/district.jpg",
        "assets/art/edition/packed/kimi-cast.json",
        "assets/art/edition/packed/kimi-cast.png",
        "assets/art/vfx/sheets.txt",
        "assets/art/vfx/score.txt",
        "assets/art/audio/theme.mp3",
        "assets/art/audio/cue_tap.ogg",
        "assets/art/audio/cue_win.ogg",
    }

    # Packed edition actors, frames, and HD portraits
    index_data = json.loads((ROOT / "art/edition/packed/index.json").read_text(encoding="utf-8"))
    for frame_file in index_data.get("frames", {}).keys():
        expected.add(f"assets/art/edition/packed/{frame_file}.png")
    for actor in index_data.get("actors", {}).values():
        img = actor.get("image")
        if img:
            expected.add(f"assets/art/hd/{img}.png")
    for boss in ("boss_altman", "boss_musk", "boss_liang", "boss_jensen"):
        expected.add(f"assets/art/hd/{boss}.png")

    # Region & premiere backgrounds present in art/edition/packed/
    for jpg in (ROOT / "art/edition/packed").glob("*.jpg"):
        expected.add(f"assets/art/edition/packed/{jpg.name}")

    # VFX sheets and battle body audio
    sheets_lines = [
        line.strip()
        for line in (ROOT / "art/vfx/sheets.txt").read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.strip().startswith("#")
    ]
    for idx, line in enumerate(sheets_lines):
        expected.add(f"assets/art/vfx/sheet{idx}.png")
        for token in line.split():
            expected.add(f"assets/art/audio/battle/body_{token}.wav")

    # Trainer avatar layers present in art/trainer/
    for png in (ROOT / "art/trainer").glob("*.png"):
        expected.add(f"assets/art/trainer/{png.name}")

    return expected


def verify_apk(apk_path: Path, expected: set[str], startup_font_bytes: bytes) -> None:
    with ZipFile(apk_path) as bundle:
        names = bundle.namelist()
        name_set = set(names)

        # Startup font exact byte check
        font_key = "assets/fusion-pixel.ttf"
        if names.count(font_key) != 1 or bundle.read(font_key) != startup_font_bytes:
            raise SystemExit(f"{apk_path}: missing, duplicate, or mismatched startup font ({font_key})")

        # Opening video check (supports AGP release resource-path shortening, e.g. res/X.mp4)
        mp4_entries = [n for n in name_set if n.startswith("res/") and n.endswith(".mp4")]
        if not any(hashlib.sha256(bundle.read(n)).hexdigest() == OPENING_SHA256 for n in mp4_entries):
            raise SystemExit(f"{apk_path}: missing or corrupted opening.mp4 under res/ (candidates: {mp4_entries})")

        # Native libraries check (arm64-v8a always required, 16KB ELF aligned)
        required_libs = {
            "lib/arm64-v8a/libgdx.so",
            "lib/arm64-v8a/libgdx-freetype.so",
        }
        missing_libs = sorted(required_libs - name_set)
        if missing_libs:
            raise SystemExit(f"{apk_path}: missing native libs: {missing_libs}")
        for lib in sorted(required_libs):
            verify_elf64_16kb_aligned(apk_path, lib, bundle.read(lib))

        # Battle move_*.wav count check (43 gestures)
        move_wavs = [n for n in name_set if n.startswith("assets/art/audio/battle/move_") and n.endswith(".wav")]
        if len(move_wavs) < 43:
            raise SystemExit(f"{apk_path}: expected >= 43 battle move wavs, found {len(move_wavs)}")

        missing_assets = sorted(expected - name_set)
        if missing_assets:
            preview = missing_assets[:20]
            raise SystemExit(
                f"{apk_path}: missing {len(missing_assets)} required assets (first 20): {preview}"
            )

    print(
        f"OK: {apk_path} verified ({len(expected)} required entries + opening.mp4 + {len(move_wavs)} move wavs + 16KB-aligned arm64-v8a natives)"
    )


def main() -> None:
    font_bytes = (ROOT / "fusion-pixel.ttf").read_bytes()
    if not font_bytes:
        raise SystemExit("Root fusion-pixel.ttf is empty")

    if len(sys.argv) > 1:
        apks = [Path(arg) for arg in sys.argv[1:]]
    else:
        apks = sorted((ROOT / "android/build/outputs/apk/debug").glob("*.apk"))
    if not apks:
        raise SystemExit("No APK files found to verify")

    expected = collect_expected_assets()
    for apk in apks:
        if not apk.is_file():
            raise SystemExit(f"APK not found: {apk}")
        verify_apk(apk, expected, font_bytes)


if __name__ == "__main__":
    main()
