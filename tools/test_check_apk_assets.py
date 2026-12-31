#!/usr/bin/env python3
"""Regression tests for tools/check_apk_assets.py."""

import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from tools import check_apk_assets


def build_valid_apk(apk_path: Path, expected: set[str], font_bytes: bytes) -> None:
    root = check_apk_assets.ROOT
    with ZipFile(apk_path, "w") as zf:
        for entry in sorted(expected):
            if entry == "assets/fusion-pixel.ttf":
                zf.writestr(entry, font_bytes)
            else:
                zf.writestr(entry, b"stub")
        # Reassemble opening.mp4 bytes to match OPENING_SHA256
        opening_bytes = b"".join(
            p.read_bytes() for p in sorted((root / "art/opening").glob("part*"))
        )
        zf.writestr("res/raw/opening.mp4", opening_bytes)

        # Minimal valid ELF64 little-endian binary with one 16KB-aligned PT_LOAD header
        elf = bytearray(64 + 56)
        elf[0:4] = b"\x7fELF"
        elf[4] = 2  # 64-bit
        elf[5] = 1  # little-endian
        elf[32:40] = (64).to_bytes(8, "little")  # e_phoff
        elf[54:56] = (56).to_bytes(2, "little")  # e_phentsize
        elf[56:58] = (1).to_bytes(2, "little")   # e_phnum
        elf[64:68] = (1).to_bytes(4, "little")   # PT_LOAD
        elf[64 + 48:64 + 56] = (16384).to_bytes(8, "little")  # p_align
        zf.writestr("lib/arm64-v8a/libgdx.so", bytes(elf))
        zf.writestr("lib/arm64-v8a/libgdx-freetype.so", bytes(elf))

        for i in range(43):
            zf.writestr(f"assets/art/audio/battle/move_{i:02d}.wav", b"RIFF")


class CheckApkAssetsTest(unittest.TestCase):
    def setUp(self) -> None:
        self.expected = check_apk_assets.collect_expected_assets()
        self.font_bytes = (check_apk_assets.ROOT / "fusion-pixel.ttf").read_bytes()

    def test_required_assets_collected(self) -> None:
        for req in (
            "assets/content/staging.json",
            "assets/content/weather.json",
            "assets/art/vfx/energy.png",
            "assets/art/vfx/energy4.png",
            "assets/art/vfx/particles.png",
            "assets/art/vfx/dust.png",
            "assets/art/vfx/runes.png",
            "assets/art/world/map/plaza.jpg",
            "assets/art/world/night/night-streetlight.png",
            "assets/art/world/weather/rain.png",
            "assets/art/world/ui/status/status-awaken.png",
            "assets/art/hd/boss_altman.png",
        ):
            self.assertIn(req, self.expected)
        self.assertNotIn("assets/art/hd/boss_amodei.png", self.expected)

    def test_valid_apk_passes_and_missing_or_unexpected_fail(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            td_path = Path(td)
            valid_apk = td_path / "valid.apk"
            build_valid_apk(valid_apk, self.expected, self.font_bytes)
            check_apk_assets.verify_apk(valid_apk, self.expected, self.font_bytes)

            # Missing staging.json must fail
            missing_apk = td_path / "missing.apk"
            build_valid_apk(
                missing_apk,
                self.expected - {"assets/content/staging.json"},
                self.font_bytes,
            )
            with self.assertRaises(SystemExit):
                check_apk_assets.verify_apk(missing_apk, self.expected, self.font_bytes)

            # Leaking unwired boss_amodei.png must fail
            leaked_boss_apk = td_path / "leaked_boss.apk"
            build_valid_apk(
                leaked_boss_apk,
                self.expected | {"assets/art/hd/boss_amodei.png"},
                self.font_bytes,
            )
            with self.assertRaises(SystemExit):
                check_apk_assets.verify_apk(leaked_boss_apk, self.expected, self.font_bytes)

            # Stale orphaned world asset must fail
            stale_world_apk = td_path / "stale_world.apk"
            build_valid_apk(
                stale_world_apk,
                self.expected | {"assets/art/world/stale_old.png"},
                self.font_bytes,
            )
            with self.assertRaises(SystemExit):
                check_apk_assets.verify_apk(stale_world_apk, self.expected, self.font_bytes)


if __name__ == "__main__":
    unittest.main()
