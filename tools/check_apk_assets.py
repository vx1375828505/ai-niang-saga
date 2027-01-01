#!/usr/bin/env python3
"""Verify that built Android APK(s) contain all required runtime assets and native libs."""

import hashlib
import json
import re
import struct
import sys
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent.parent
OPENING_SHA256 = "cd9d90567452babfa084bcff0c474014389e05d9b94e8d4202a2366d01d88ba9"

REQUIRED_CONTENT_JSONS = (
    "content/cards.json",
    "content/core.json",
    "content/market.json",
    "content/staging.json",
    "content/weather.json",
    "content/lang/zh-Hans.json",
    "content/lang/zh-Hant.json",
    "content/lang/en.json",
    "content/packs/_index.json",
)

REQUIRED_WORLD_FIXED = (
    "art/world/night/night-streetlight.png",
    "art/world/night/night-window-warm.png",
    "art/world/night/night-sign-cyan.png",
    "art/world/night/night-sign-pink.png",
    "art/world/weather/rain.png",
    "art/world/weather/wind.png",
    "art/world/weather/lightning.png",
    "art/world/ui/banner-victory.png",
    "art/world/ui/banner-defeat.png",
    "art/world/ui/banner-recruit.png",
    "art/world/ui/banner-conquer.png",
    "art/world/ui/recruit-card-frame.png",
    "art/world/ui/result-victory-bg.jpg",
    "art/world/ui/result-defeat-bg.jpg",
    "art/world/ui/result-recruit-bg.jpg",
    "art/world/ui/valuation.png",
    "art/world/ui/warning.png",
    "art/world/ui/hp-fill.png",
    "art/world/ui/hp-frame.png",
    "art/world/ui/leaderboard.png",
    "art/world/ui/plaza-board-bg.jpg",
    "art/world/ui/world-hall-bg.jpg",
    "art/world/ui/world-tree-bg.jpg",
    "art/world/ui/cleared.png",
    "art/world/ui/ready.png",
    "art/world/ui/locked.png",
    "art/world/ui/star-on.png",
    "art/world/ui/star-off.png",
)

REQUIRED_VFX_SHEETS = (
    "particles",
    "dust",
    "runes",
)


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


def parse_wired_boss_ids(root: Path = ROOT) -> list[str]:
    artbook = (root / "core/src/main/kotlin/com/aitrainer/game/ArtBook.kt").read_text(encoding="utf-8")
    m = re.search(r"\bval\s+bosses\s*=\s*mapOf\(([^)]+)\)", artbook, re.S)
    if not m:
        raise SystemExit("Unable to parse ArtBook.bosses whitelist from ArtBook.kt")
    ids = sorted(set(re.findall(r'"([a-z0-9_]+)"\s+to\s+', m.group(1))))
    if not ids:
        raise SystemExit("ArtBook.bosses whitelist is empty")
    return ids


def parse_runtime_boss_foes(root: Path = ROOT) -> set[str]:
    story = (root / "core/src/main/kotlin/com/aitrainer/game/Story.kt").read_text(encoding="utf-8")
    story_foes = set(re.findall(r'Boss\(\s*"[^"]+"\s*,\s*"([a-z0-9_]+)"', story))
    aibosses = (root / "core/src/main/kotlin/com/aitrainer/game/world/AiBosses.kt").read_text(encoding="utf-8")
    co_foes: set[str] = set()
    for line in aibosses.splitlines():
        stripped = line.strip()
        if not stripped.startswith("co("):
            continue
        # co(node, person, worth, worthAsOf, company, cap, capAsOf, listed, foe, ult, ...)
        args = [a.strip() for a in stripped[3:].rstrip("),").split(",")]
        if len(args) >= 9:
            foe_lit = args[8]
            if len(foe_lit) >= 2 and foe_lit.startswith('"') and foe_lit.endswith('"'):
                co_foes.add(foe_lit[1:-1])
    if not story_foes or len(co_foes) < 20:
        raise SystemExit(
            f"Unexpected parsed boss foes: story={sorted(story_foes)} co_count={len(co_foes)}"
        )
    return story_foes | co_foes


def parse_known_energy_atlases(root: Path = ROOT) -> list[str]:
    src = (root / "core/src/main/kotlin/com/aitrainer/game/EnergyArt.kt").read_text(encoding="utf-8")
    m = re.search(r"val\s+KNOWN_ATLASES\s*=\s*listOf\(([^)]+)\)", src, re.S)
    if not m:
        raise SystemExit("Unable to parse EnergyArt.KNOWN_ATLASES from EnergyArt.kt")
    atlases = re.findall(r'"([a-z0-9_-]+)"', m.group(1))
    if not atlases:
        raise SystemExit("EnergyArt.KNOWN_ATLASES is empty")
    return atlases


def parse_world_map_ids(root: Path = ROOT) -> list[str]:
    src = (root / "core/src/main/kotlin/com/aitrainer/game/world/MapLayouts.kt").read_text(encoding="utf-8")
    ids = re.findall(r'MapLayout\(\s*id\s*=\s*"([a-z0-9_]+)"', src)
    if len(ids) < 32:
        raise SystemExit(f"Expected >= 32 map ids in MapLayouts.kt, found {len(ids)}")
    return ids


def collect_expected_assets(root: Path = ROOT) -> set[str]:
    expected = {
        "assets/fusion-pixel.ttf",
        "assets/art/fonts/Hud.otf",
        "assets/art/fonts/Hud-LICENSE.txt",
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

    # Content JSONs (including staging.json, weather.json, lang/*.json, packs/**/*.json)
    for rel in REQUIRED_CONTENT_JSONS:
        path = root / rel
        if not path.is_file():
            raise SystemExit(f"Missing required content file in repo: {rel}")
        json.loads(path.read_text(encoding="utf-8"))
        expected.add(f"assets/{rel}")
    for json_file in (root / "content").rglob("*.json"):
        if any(part.startswith(".") for part in json_file.relative_to(root).parts):
            continue
        expected.add(f"assets/{json_file.relative_to(root).as_posix()}")

    # Packed edition actors, frames, and HD portraits
    index_data = json.loads((root / "art/edition/packed/index.json").read_text(encoding="utf-8"))
    actors = index_data.get("actors", {})
    for frame_file in index_data.get("frames", {}).keys():
        expected.add(f"assets/art/edition/packed/{frame_file}.png")
    for actor in actors.values():
        img = actor.get("image")
        if img:
            hd_rel = f"art/hd/{img}.png"
            if not (root / hd_rel).is_file():
                raise SystemExit(f"Missing actor HD portrait in repo: {hd_rel}")
            expected.add(f"assets/{hd_rel}")

    # Active Boss portraits by actual runtime reference (ArtBook.bosses + Story/AiBosses foes)
    wired_bosses = parse_wired_boss_ids(root)
    runtime_foes = parse_runtime_boss_foes(root)
    for foe in sorted(runtime_foes):
        if foe not in actors and foe not in wired_bosses:
            raise SystemExit(
                f"Runtime boss foe '{foe}' is neither in packed actors nor wired in ArtBook.bosses"
            )
    for boss in wired_bosses:
        boss_rel = f"art/hd/boss_{boss}.png"
        if not (root / boss_rel).is_file():
            raise SystemExit(f"Missing wired boss portrait in repo: {boss_rel}")
        expected.add(f"assets/{boss_rel}")

    # Region & premiere backgrounds present in art/edition/packed/
    for jpg in (root / "art/edition/packed").glob("*.jpg"):
        expected.add(f"assets/art/edition/packed/{jpg.name}")

    # VFX sheets, Energy atlases, Particles/Dust/Runes, and battle body audio
    sheets_lines = [
        line.strip()
        for line in (root / "art/vfx/sheets.txt").read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.strip().startswith("#")
    ]
    for idx, line in enumerate(sheets_lines):
        expected.add(f"assets/art/vfx/sheet{idx}.png")
        for token in line.split():
            expected.add(f"assets/art/audio/battle/body_{token}.wav")

    for atlas in parse_known_energy_atlases(root):
        png_rel = f"art/vfx/{atlas}.png"
        if not (root / png_rel).is_file():
            raise SystemExit(f"Missing EnergyArt atlas PNG in repo: {png_rel}")
        expected.add(f"assets/{png_rel}")
        if atlas != "energy":
            keys_rel = f"art/vfx/{atlas}.keys.txt"
            if not (root / keys_rel).is_file():
                raise SystemExit(f"Missing EnergyArt keys table in repo: {keys_rel}")
            expected.add(f"assets/{keys_rel}")

    for sheet in REQUIRED_VFX_SHEETS:
        for ext in ("png", "keys.txt"):
            rel = f"art/vfx/{sheet}.{ext}"
            if not (root / rel).is_file():
                raise SystemExit(f"Missing VfxAtlas asset in repo: {rel}")
            expected.add(f"assets/{rel}")

    for vfx_file in list((root / "art/vfx").glob("*.png")) + list((root / "art/vfx").glob("*.txt")):
        if not vfx_file.name.startswith("."):
            expected.add(f"assets/{vfx_file.relative_to(root).as_posix()}")

    # Trainer avatar layers present in art/trainer/
    for png in (root / "art/trainer").glob("*.png"):
        expected.add(f"assets/art/trainer/{png.name}")

    # World, night, weather, status icons, UI banners, and any HD-2D assets under art/world/**
    for map_id in parse_world_map_ids(root):
        if not ((root / f"art/world/map/{map_id}.jpg").is_file() or (root / f"art/world/map/{map_id}.png").is_file()):
            raise SystemExit(f"Missing map texture in repo for '{map_id}'")
    for rel in REQUIRED_WORLD_FIXED:
        if not (root / rel).is_file():
            raise SystemExit(f"Missing required world asset in repo: {rel}")
    status_icons = list((root / "art/world/ui/status").glob("status-*.png"))
    if len(status_icons) < 12:
        raise SystemExit(f"Expected >= 12 boss status icons in art/world/ui/status, found {len(status_icons)}")
    for world_file in (root / "art/world").rglob("*"):
        if not world_file.is_file():
            continue
        if any(part.startswith(".") for part in world_file.relative_to(root).parts):
            continue
        expected.add(f"assets/{world_file.relative_to(root).as_posix()}")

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

        # Guard against stale orphaned assets or unwired art/hd/boss_*.png leaking into the APK
        checked_prefixes = ("assets/content/", "assets/art/hd/", "assets/art/world/", "assets/art/vfx/")
        unexpected_assets = sorted(
            n for n in name_set
            if n.startswith(checked_prefixes) and n not in expected
        )
        if unexpected_assets:
            preview = unexpected_assets[:20]
            raise SystemExit(
                f"{apk_path}: found {len(unexpected_assets)} unexpected/unreferenced assets (first 20): {preview}"
            )

    print(
        f"OK: {apk_path} verified ({len(expected)} required entries + opening.mp4 + {len(move_wavs)} move wavs + 16KB-aligned arm64-v8a natives; 0 unexpected assets)"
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
