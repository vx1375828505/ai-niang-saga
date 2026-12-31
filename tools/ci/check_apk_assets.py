"""Fail when files the game opens at startup are missing from the APK."""
import sys
import zipfile

REQUIRED = [
    "assets/fusion-pixel.ttf",
    "assets/content/market.json",
    "assets/content/cards.json",
    "assets/art/fonts/Hud.otf",
    "assets/art/edition/packed/index.json",
    "assets/art/edition/packed/kimi-cast.json",
    "assets/art/audio/theme.mp3",
    "lib/arm64-v8a/libgdx.so",
    "lib/arm64-v8a/libgdx-freetype.so",
    "res/raw/opening.mp4",
]

names = set(zipfile.ZipFile(sys.argv[1]).namelist())
missing = [n for n in REQUIRED if n not in names]
print(f"{len(names)} entries in {sys.argv[1]}")
for n in REQUIRED:
    print(("ok      " if n in names else "MISSING ") + n)
if missing:
    sys.exit(1)
